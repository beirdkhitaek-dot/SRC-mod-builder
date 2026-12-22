package dev.ferroe.spotify;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fallback when Windows SMTC has no Spotify session (common with Store Spotify).
 * Reads the local player state file for a track URI, then resolves title/artist via oEmbed.
 */
final class SpotifyLocalFallback {
   private static final Pattern TRACK_URI = Pattern.compile("spotify:track:([a-zA-Z0-9]{22})");
   private static final Pattern TRACK_PAGE_ARTIST = Pattern.compile(
         "(?is)song and lyrics by\\s+(.+?)\\s*\\|\\s*Spotify");
   private static final Pattern TRACK_JSON_ARTIST = Pattern.compile(
         "(?is)\"artists\"\\s*:\\s*\\[\\s*\\{.{0,400}?\"name\"\\s*:\\s*\"([^\"]+)\"");
   private static final Pattern TRACK_DURATION_MS = Pattern.compile("\"duration_ms\"\\s*:\\s*(\\d+)");
   private static final Pattern TRACK_DURATION_ALT = Pattern.compile(
         "(?i)\"duration\"\\s*:\\s*(\\d{4,7})|durationMs\\\\?\":\\s*(\\d{4,7})|\"length\"\\s*:\\s*(\\d{4,7})");
   private static final HttpClient HTTP = HttpClient.newBuilder()
         .connectTimeout(Duration.ofSeconds(4))
         .followRedirects(HttpClient.Redirect.NORMAL)
         .build();

   private Path stateFile;
   private String lastTrackId = "";
   private String lastTitle = "";
   private String lastArtist = "";
   private long lastDurMs;
   private long lastMetaMs;
   private long lastScanMs;
   private long playAnchorNanos;
   private long playAnchorPosMs;
   private boolean playing = true;

   long knownDurationMs() {
      return lastDurMs;
   }

   void setPlaying(boolean playing) {
      if (this.playing == playing) {
         return;
      }
      // Freeze / resume timeline at current live position.
      long live = livePosMs();
      this.playAnchorPosMs = live;
      this.playAnchorNanos = System.nanoTime();
      this.playing = playing;
   }

   void seekTo(long ms) {
      if (lastDurMs <= 0L) {
         return;
      }
      long clamped = Math.max(0L, Math.min(ms, lastDurMs));
      this.playAnchorPosMs = clamped;
      this.playAnchorNanos = System.nanoTime();
   }

   private long livePosMs() {
      if (!playing || lastDurMs <= 0L || playAnchorNanos <= 0L) {
         return playAnchorPosMs;
      }
      long elapsed = (System.nanoTime() - playAnchorNanos) / 1_000_000L;
      return Math.min(playAnchorPosMs + elapsed, lastDurMs);
   }

   SpotifyState poll(Path artPath) {
      long now = System.currentTimeMillis();
      if (now - lastScanMs < 900L) {
         if (!lastTrackId.isEmpty() && !lastTitle.isBlank()) {
            return snapshot();
         }
         return null;
      }
      lastScanMs = now;

      if (!spotifyRunning()) {
         clear();
         return null;
      }

      Optional<Path> file = resolveStateFile();
      if (file.isEmpty()) {
         return null;
      }
      String trackId;
      try {
         byte[] bytes = Files.readAllBytes(file.get());
         String ascii = new String(bytes, StandardCharsets.ISO_8859_1);
         Matcher m = TRACK_URI.matcher(ascii);
         if (!m.find()) {
            return null;
         }
         trackId = m.group(1);
      } catch (Exception e) {
         return null;
      }

      if (!trackId.equals(lastTrackId) || now - lastMetaMs > 120_000L || lastTitle.isBlank()) {
         boolean wasNew = !trackId.equals(lastTrackId);
         if (!fetchMeta(trackId, artPath) && lastTitle.isBlank()) {
            return null;
         }
         if (wasNew) {
            playAnchorNanos = System.nanoTime();
            playAnchorPosMs = 0L;
            playing = true;
         }
      }
      return snapshot();
   }

   private SpotifyState snapshot() {
      return new SpotifyState(true, lastTitle, lastArtist, playAnchorPosMs, lastDurMs, playing,
            lastDurMs > 0L, 0, -1,
            playAnchorNanos > 0L ? playAnchorNanos : System.nanoTime());
   }

   private void clear() {
      lastTrackId = "";
      lastTitle = "";
      lastArtist = "";
      lastDurMs = 0L;
      playAnchorNanos = 0L;
      playAnchorPosMs = 0L;
      playing = true;
   }

   private boolean fetchMeta(String trackId, Path artPath) {
      try {
         HttpRequest req = HttpRequest.newBuilder()
               .uri(URI.create("https://open.spotify.com/oembed?url=https://open.spotify.com/track/" + trackId))
               .timeout(Duration.ofSeconds(5))
               .header("User-Agent", "FerroeClient-SpotifyHUD")
               .GET()
               .build();
         HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
         if (res.statusCode() < 200 || res.statusCode() >= 300) {
            return false;
         }
         JsonObject json = JsonParser.parseString(res.body()).getAsJsonObject();
         String title = json.has("title") ? json.get("title").getAsString() : "";
         if (title == null || title.isBlank()) {
            return false;
         }

         PageMeta page = fetchPageMeta(trackId);
         String artist = page.artist();
         if (artist.isBlank()) {
            int sep = title.indexOf(" · ");
            if (sep > 0) {
               artist = title.substring(sep + 3).trim();
               title = title.substring(0, sep).trim();
            }
         }

         lastTrackId = trackId;
         lastTitle = title;
         lastArtist = artist;
         if (page.durationMs() > 0L) {
            lastDurMs = page.durationMs();
         } else if (lastDurMs <= 0L) {
            long embedDur = fetchEmbedDuration(trackId);
            if (embedDur > 0L) {
               lastDurMs = embedDur;
            }
         }
         lastMetaMs = System.currentTimeMillis();

         if (artPath != null && json.has("thumbnail_url")) {
            String thumb = json.get("thumbnail_url").getAsString();
            if (thumb != null && !thumb.isBlank()) {
               downloadArt(thumb, artPath);
            }
         }
         return true;
      } catch (Exception e) {
         return false;
      }
   }

   private record PageMeta(String artist, long durationMs) {
      static PageMeta empty() {
         return new PageMeta("", 0L);
      }
   }

   private static PageMeta fetchPageMeta(String trackId) {
      try {
         HttpRequest req = HttpRequest.newBuilder()
               .uri(URI.create("https://open.spotify.com/track/" + trackId))
               .timeout(Duration.ofSeconds(5))
               .header("User-Agent", "Mozilla/5.0 FerroeClient-SpotifyHUD")
               .GET()
               .build();
         HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
         if (res.statusCode() < 200 || res.statusCode() >= 300) {
            return PageMeta.empty();
         }
         String body = res.body();
         String artist = "";
         Matcher m = TRACK_PAGE_ARTIST.matcher(body);
         if (m.find()) {
            artist = decodeHtml(m.group(1).trim());
         } else {
            m = TRACK_JSON_ARTIST.matcher(body);
            if (m.find()) {
               artist = decodeHtml(m.group(1).trim());
            }
         }
         long dur = 0L;
         m = TRACK_DURATION_MS.matcher(body);
         if (m.find()) {
            try {
               dur = Long.parseLong(m.group(1));
            } catch (NumberFormatException ignored) {
            }
         }
         if (dur <= 0L) {
            m = TRACK_DURATION_ALT.matcher(body);
            if (m.find()) {
               for (int g = 1; g <= m.groupCount(); g++) {
                  String part = m.group(g);
                  if (part == null || part.isBlank()) {
                     continue;
                  }
                  try {
                     long v = Long.parseLong(part);
                     if (v >= 1000L && v < 3_600_000L) {
                        dur = v;
                        break;
                     }
                  } catch (NumberFormatException ignored) {
                  }
               }
            }
         }
         return new PageMeta(artist, dur);
      } catch (Exception ignored) {
         return PageMeta.empty();
      }
   }

   private static long fetchEmbedDuration(String trackId) {
      try {
         HttpRequest req = HttpRequest.newBuilder()
               .uri(URI.create("https://open.spotify.com/embed/track/" + trackId))
               .timeout(Duration.ofSeconds(5))
               .header("User-Agent", "Mozilla/5.0 FerroeClient-SpotifyHUD")
               .GET()
               .build();
         HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
         if (res.statusCode() < 200 || res.statusCode() >= 300) {
            return 0L;
         }
         Matcher m = TRACK_DURATION_MS.matcher(res.body());
         if (m.find()) {
            return Long.parseLong(m.group(1));
         }
         m = TRACK_DURATION_ALT.matcher(res.body());
         if (m.find()) {
            for (int g = 1; g <= m.groupCount(); g++) {
               String part = m.group(g);
               if (part == null) {
                  continue;
               }
               long v = Long.parseLong(part);
               if (v >= 1000L && v < 3_600_000L) {
                  return v;
               }
            }
         }
      } catch (Exception ignored) {
      }
      return 0L;
   }

   private static String decodeHtml(String s) {
      return s.replace("&amp;", "&").replace("&#39;", "'").replace("&quot;", "\"").replace("\\u0026", "&");
   }

   private static void downloadArt(String url, Path artPath) {
      try {
         HttpRequest req = HttpRequest.newBuilder()
               .uri(URI.create(url))
               .timeout(Duration.ofSeconds(5))
               .header("User-Agent", "FerroeClient-SpotifyHUD")
               .GET()
               .build();
         HttpResponse<byte[]> res = HTTP.send(req, HttpResponse.BodyHandlers.ofByteArray());
         if (res.statusCode() >= 200 && res.statusCode() < 300 && res.body() != null && res.body().length > 0
               && res.body().length < 2_000_000) {
            Files.write(artPath, res.body());
         }
      } catch (Exception ignored) {
      }
   }

   private Optional<Path> resolveStateFile() {
      if (stateFile != null && Files.isRegularFile(stateFile)) {
         return Optional.of(stateFile);
      }
      String local = System.getenv("LOCALAPPDATA");
      if (local == null || local.isBlank()) {
         return Optional.empty();
      }
      Path storeUsers = Path.of(local, "Packages", "SpotifyAB.SpotifyMusic_zpdnekdrzrea0", "LocalState", "Spotify", "Users");
      Path desktopUsers = Path.of(local, "Spotify", "Users");
      Optional<Path> found = newestPlayerState(storeUsers);
      if (found.isEmpty()) {
         found = newestPlayerState(desktopUsers);
      }
      found.ifPresent(p -> stateFile = p);
      return found;
   }

   private static Optional<Path> newestPlayerState(Path usersDir) {
      if (!Files.isDirectory(usersDir)) {
         return Optional.empty();
      }
      Path best = null;
      long bestM = -1L;
      try (DirectoryStream<Path> users = Files.newDirectoryStream(usersDir)) {
         for (Path user : users) {
            if (!Files.isDirectory(user)) {
               continue;
            }
            Path[] candidates = {
                  user.resolve("list_player_mft_state"),
                  user.resolve("context_player_state_restore"),
                  user.resolve("list_player_play_request")
            };
            for (Path c : candidates) {
               if (!Files.isRegularFile(c)) {
                  continue;
               }
               long m = Files.getLastModifiedTime(c).toMillis();
               if (m > bestM) {
                  bestM = m;
                  best = c;
               }
            }
         }
      } catch (Exception ignored) {
      }
      return Optional.ofNullable(best);
   }

   private static boolean spotifyRunning() {
      try {
         return ProcessHandle.allProcesses().anyMatch(p ->
               p.info().command().map(cmd -> {
                  String lower = cmd.toLowerCase(Locale.ROOT);
                  return lower.endsWith("spotify.exe") || lower.contains("\\spotify.exe");
               }).orElse(false));
      } catch (Exception e) {
         return false;
      }
   }
}
