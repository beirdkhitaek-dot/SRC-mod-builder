package dev.ferroe.spotify;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * SMTC bridge via a temp PowerShell script, with Store-Spotify local-file fallback
 * when Windows exposes no media session.
 */
public final class SpotifyService {
   private static final long SEEK_MIN_INTERVAL_MS = 35L;
   private static final long VOLUME_MIN_INTERVAL_MS = 20L;
   private static final long PLAY_HOLD_MS = 2200L;
   private static final long VOLUME_HOLD_MS = 600L;
   private static final long SEEK_HOLD_MS = 2500L;

   private Path artPath;
   private Path scriptPath;
   private volatile SpotifyState state;
   private Process process;
   private BufferedWriter commandWriter;
   private volatile boolean stopped;
   private int restarts;
   private long lastSeekSentMs;
   private long lastVolumeSentMs;
   private long playHoldUntilMs;
   private boolean playHoldValue;
   private long volumeHoldUntilMs;
   private int volumeHoldValue = -1;
   private long seekHoldUntilMs;
   private long seekHoldPosMs = -1L;
   private long seekHoldNanos;
   private final SpotifyLocalFallback localFallback = new SpotifyLocalFallback();
   private int localArtVersion;
   private long lastLocalPollMs;
   private volatile long lastSmtcActiveMs;

   public SpotifyService() {
      this.state = SpotifyState.INACTIVE;
   }

   public SpotifyState state() {
      return this.state;
   }

   public Path artPath() {
      return this.artPath;
   }

   public void start() {
      if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
         return;
      }
      Thread thread = new Thread(this::runBridge, "ferroclient-spotify-bridge");
      thread.setDaemon(true);
      thread.start();
      Thread fallback = new Thread(this::runLocalFallbackLoop, "ferroclient-spotify-local");
      fallback.setDaemon(true);
      fallback.start();
   }

   public synchronized void stop() {
      this.stopped = true;
      if (this.process != null) {
         this.process.destroy();
      }
      cleanupTemp();
   }

   private void runLocalFallbackLoop() {
      while (!this.stopped) {
         try {
            maybeApplyLocalFallback();
            Thread.sleep(800L);
         } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            break;
         } catch (Exception ignored) {
         }
      }
   }

   private void maybeApplyLocalFallback() {
      // Prefer live SMTC when it recently reported a Spotify session.
      if (System.currentTimeMillis() - this.lastSmtcActiveMs < 2000L) {
         return;
      }
      long now = System.currentTimeMillis();
      if (now - lastLocalPollMs < 700L) {
         return;
      }
      lastLocalPollMs = now;
      if (this.artPath == null) {
         try {
            this.artPath = Files.createTempFile("frn_art_", ".img");
            this.artPath.toFile().deleteOnExit();
         } catch (Exception ignored) {
            return;
         }
      }
      long artBefore = 0L;
      try {
         if (Files.isRegularFile(this.artPath)) {
            artBefore = Files.getLastModifiedTime(this.artPath).toMillis();
         }
      } catch (Exception ignored) {
      }
      SpotifyState local = this.localFallback.poll(this.artPath);
      if (local == null || !local.active()) {
         return;
      }
      int artV = this.localArtVersion;
      try {
         if (Files.isRegularFile(this.artPath)) {
            long artAfter = Files.getLastModifiedTime(this.artPath).toMillis();
            if (artAfter > artBefore) {
               artV = ++this.localArtVersion;
            }
         }
      } catch (Exception ignored) {
      }
      SpotifyState prev = this.state;
      long nowMs = System.currentTimeMillis();
      int keepVol = this.volumeHoldUntilMs > nowMs
            ? this.volumeHoldValue
            : (prev.active() ? prev.volume() : -1);
      boolean keepPlaying;
      if (nowMs < this.playHoldUntilMs) {
         keepPlaying = this.playHoldValue;
      } else if (prev.active() && prev.title().equals(local.title()) && prev.artist().equals(local.artist())) {
         keepPlaying = prev.playing();
         this.localFallback.setPlaying(keepPlaying);
      } else {
         keepPlaying = local.playing();
      }
      long keepPos;
      long keepNanos;
      if (nowMs < this.seekHoldUntilMs && this.seekHoldPosMs >= 0L) {
         keepPos = this.seekHoldPosMs;
         keepNanos = this.seekHoldNanos;
      } else if (prev.active() && prev.title().equals(local.title()) && prev.artist().equals(local.artist())) {
         // Preserve the running timeline clock — do not re-anchor each poll.
         keepPos = prev.posMs();
         keepNanos = prev.receivedNanos();
      } else {
         keepPos = local.posMs();
         keepNanos = local.receivedNanos();
      }
      long dur = local.durMs() > 0L ? local.durMs() : this.localFallback.knownDurationMs();
      boolean canSeek = dur > 0L;
      this.state = new SpotifyState(true, local.title(), local.artist(), keepPos, dur,
            keepPlaying, canSeek, artV, keepVol, keepNanos);
   }

   private void runBridge() {
      while (!this.stopped) {
         try {
            Path script = this.extractScript();
            ProcessBuilder builder = new ProcessBuilder(
                  "powershell.exe", "-NoProfile", "-STA", "-NonInteractive", "-ExecutionPolicy", "Bypass",
                  "-File", script.toString(), this.artPath.toString());
            builder.redirectErrorStream(true);
            synchronized (this) {
               if (this.stopped) {
                  return;
               }
               this.process = builder.start();
               this.commandWriter = new BufferedWriter(
                     new OutputStreamWriter(this.process.getOutputStream(), StandardCharsets.UTF_8));
            }

            try (BufferedReader reader = new BufferedReader(
                  new InputStreamReader(this.process.getInputStream(), StandardCharsets.UTF_8))) {
               String line;
               while ((line = reader.readLine()) != null) {
                  this.parseLine(line.trim());
               }
            }
         } catch (Exception ignored) {
         }

         synchronized (this) {
            this.commandWriter = null;
            this.process = null;
         }
         ++this.restarts;
         try {
            Thread.sleep(Math.min(4000L, 600L + this.restarts * 250L));
         } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            break;
         }
      }
      cleanupTemp();
   }

   private Path extractScript() throws Exception {
      if (this.scriptPath != null) {
         try {
            Files.deleteIfExists(this.scriptPath);
         } catch (Exception ignored) {
         }
      }
      this.scriptPath = Files.createTempFile("frn_smtc_", ".ps1");
      if (this.artPath == null) {
         this.artPath = Files.createTempFile("frn_art_", ".img");
         this.artPath.toFile().deleteOnExit();
      }
      this.scriptPath.toFile().deleteOnExit();

      try (InputStream in = SpotifyService.class.getClassLoader()
            .getResourceAsStream("assets/ferroclient/spotify/smtc_bridge.ps1")) {
         if (in == null) {
            throw new IllegalStateException("bridge script missing from mod resources");
         }
         Files.write(this.scriptPath, in.readAllBytes());
      }
      return this.scriptPath;
   }

   private void cleanupTemp() {
      try {
         if (this.scriptPath != null) {
            Files.deleteIfExists(this.scriptPath);
         }
      } catch (Exception ignored) {
      }
      try {
         if (this.artPath != null) {
            Files.deleteIfExists(this.artPath);
         }
      } catch (Exception ignored) {
      }
   }

   private void parseLine(String line) {
      if (line.isEmpty() || !line.startsWith("{")) {
         return;
      }
      try {
         JsonObject json = JsonParser.parseString(line).getAsJsonObject();
         if (json.has("fatal")) {
            return;
         }
         if (!json.has("active") || !json.get("active").getAsBoolean()) {
            // Keep volume telemetry even when SMTC has no session (local fallback UI).
            if (json.has("vol") && this.state.active()) {
               int vol = json.get("vol").getAsInt();
               if (System.currentTimeMillis() < this.volumeHoldUntilMs) {
                  vol = this.volumeHoldValue;
               }
               SpotifyState s = this.state;
               if (vol >= 0 && vol != s.volume()) {
                  this.state = new SpotifyState(true, s.title(), s.artist(), s.posMs(), s.durMs(), s.playing(),
                        s.canSeek(), s.artVersion(), vol, s.receivedNanos());
               }
            }
            // SMTC lost Spotify — clear only if we were recently on SMTC (keep local fallback).
            if (System.currentTimeMillis() - this.lastSmtcActiveMs < 4000L) {
               this.state = SpotifyState.INACTIVE;
            }
            return;
         }
         this.lastSmtcActiveMs = System.currentTimeMillis();
         long nowMs = this.lastSmtcActiveMs;
         long dur = json.has("durMs") ? json.get("durMs").getAsLong() : 0L;
         if (dur <= 0L) {
            dur = this.localFallback.knownDurationMs();
         }
         boolean playing = json.has("playing") && json.get("playing").getAsBoolean();
         if (nowMs < this.playHoldUntilMs) {
            playing = this.playHoldValue;
         }
         int vol = json.has("vol") ? json.get("vol").getAsInt() : -1;
         if (nowMs < this.volumeHoldUntilMs) {
            vol = this.volumeHoldValue;
         }
         long pos = json.has("posMs") ? json.get("posMs").getAsLong() : 0L;
         long receivedNanos = System.nanoTime();
         if (nowMs < this.seekHoldUntilMs && this.seekHoldPosMs >= 0L) {
            // Keep scrubbed position + original clock so livePosMs stays aligned.
            if (Math.abs(pos - this.seekHoldPosMs) <= 1500L) {
               // SMTC caught up — release hold and trust remote.
               this.seekHoldUntilMs = 0L;
               this.seekHoldPosMs = -1L;
            } else {
               pos = this.seekHoldPosMs;
               receivedNanos = this.seekHoldNanos;
            }
         }
         this.state = new SpotifyState(
               true,
               json.has("title") ? json.get("title").getAsString() : "",
               json.has("artist") ? json.get("artist").getAsString() : "",
               pos,
               dur,
               playing,
               (json.has("canSeek") && json.get("canSeek").getAsBoolean()) || dur > 0L,
               json.has("artV") ? json.get("artV").getAsInt() : 0,
               vol,
               receivedNanos);
      } catch (Exception ignored) {
      }
   }

   private synchronized void send(String command) {
      if (this.commandWriter == null) {
         return;
      }
      try {
         this.commandWriter.write(command);
         this.commandWriter.newLine();
         this.commandWriter.flush();
      } catch (Exception ignored) {
      }
   }

   public void next() {
      this.send("NEXT");
   }

   public void previous() {
      this.send("PREV");
   }

   public void togglePlay() {
      this.send("PLAYPAUSE");
      SpotifyState s = this.state;
      if (s.active()) {
         boolean next = !s.playing();
         this.playHoldValue = next;
         this.playHoldUntilMs = System.currentTimeMillis() + PLAY_HOLD_MS;
         this.localFallback.setPlaying(next);
         this.state = new SpotifyState(true, s.title(), s.artist(), s.livePosMs(), s.durMs(), next,
               s.canSeek() || s.durMs() > 0L, s.artVersion(), s.volume(), System.nanoTime());
      }
   }

   public void seekTo(long ms) {
      this.seekTo(ms, false);
   }

   public void seekTo(long ms, boolean force) {
      SpotifyState s = this.state;
      long dur = s.durMs() > 0L ? s.durMs() : this.localFallback.knownDurationMs();
      if (!s.active() || dur <= 0L) {
         return;
      }
      long clamped = Math.max(0L, Math.min(ms, dur));
      long now = System.currentTimeMillis();
      long nanos = System.nanoTime();
      this.localFallback.seekTo(clamped);
      this.seekHoldPosMs = clamped;
      this.seekHoldNanos = nanos;
      this.seekHoldUntilMs = now + SEEK_HOLD_MS;
      // Always update UI state immediately so the bar/time stay locked to the scrub.
      this.state = new SpotifyState(true, s.title(), s.artist(), clamped, dur, s.playing(),
            true, s.artVersion(), s.volume(), nanos);
      if (!force && now - this.lastSeekSentMs < SEEK_MIN_INTERVAL_MS) {
         return;
      }
      this.lastSeekSentMs = now;
      this.send("SEEK " + clamped);
   }

   public void setVolume(int pct) {
      this.setVolume(pct, false);
   }

   public void setVolume(int pct, boolean force) {
      int v = Math.clamp(pct, 0, 100);
      long now = System.currentTimeMillis();
      this.volumeHoldValue = v;
      this.volumeHoldUntilMs = now + VOLUME_HOLD_MS;
      SpotifyState s = this.state;
      if (s.active()) {
         // Instant UI feedback — never wait on the bridge.
         this.state = new SpotifyState(true, s.title(), s.artist(), s.posMs(), s.durMs(), s.playing(),
               s.canSeek(), s.artVersion(), v, s.receivedNanos());
      }
      if (!force && now - this.lastVolumeSentMs < VOLUME_MIN_INTERVAL_MS) {
         return;
      }
      this.lastVolumeSentMs = now;
      this.send("VOLUME " + v);
   }
}