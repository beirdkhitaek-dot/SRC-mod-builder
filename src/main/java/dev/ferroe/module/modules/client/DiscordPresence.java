package dev.ferroe.module.modules.client;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import dev.ferroe.FerroeClient;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.lang.management.ManagementFactory;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.Channels;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * Discord Rich Presence IPC — daemon write loop + read thread for READY/PING.
 * Presence is keyed by Minecraft's PID; last accepted SET_ACTIVITY for that PID wins.
 */
public final class DiscordPresence {
   public static final String DEFAULT_CLIENT_ID = "1483212216949014672";

   private static final int OP_HANDSHAKE = 0;
   private static final int OP_FRAME = 1;
   private static final int OP_CLOSE = 2;
   private static final int OP_PING = 3;
   private static final int OP_PONG = 4;

   private final AtomicReference<ActivityPayload> pending = new AtomicReference<>(ActivityPayload.empty());
   private volatile boolean running;
   private volatile Thread thread;

   public void start(String clientId, Supplier<ActivityPayload> supplier) {
      stop();
      running = true;
      Thread t = new Thread(() -> runLoop(clientId, supplier), "ferroclient-discord-ipc");
      t.setDaemon(true);
      thread = t;
      t.start();
   }

   public void stop() {
      running = false;
      Thread t = thread;
      thread = null;
      if (t != null) {
         t.interrupt();
      }
   }

   public void refresh(ActivityPayload payload) {
      pending.set(payload != null ? payload : ActivityPayload.empty());
   }

   private void runLoop(String clientId, Supplier<ActivityPayload> supplier) {
      IpcConnection connection = null;
      ActivityPayload lastSent = null;
      long lastPushMs = 0L;
      AtomicBoolean ready = new AtomicBoolean(false);
      Thread reader = null;

      while (running && !Thread.currentThread().isInterrupted()) {
         try {
            if (connection == null || !connection.isOpen()) {
               stopReader(reader);
               ready.set(false);
               closeQuietly(connection);
               connection = connect();
               if (connection == null) {
                  sleep(4000L);
                  continue;
               }
               handshake(connection, clientId);
               reader = startReader(connection, ready);
               long waitDeadline = System.currentTimeMillis() + 4000L;
               while (running && connection.isOpen() && !ready.get()
                     && System.currentTimeMillis() < waitDeadline) {
                  sleep(40L);
               }
               if (!ready.get()) {
                  // Discord often accepts SET_ACTIVITY even without DISPATCH; still try.
                  FerroeClient.LOGGER.debug("Discord IPC: no READY yet, pushing anyway");
               }
               lastSent = null;
               lastPushMs = 0L;
            }

            if (!connection.isOpen()) {
               connection = null;
               continue;
            }

            ActivityPayload next = pending.get();
            if (next == null || next.isEmpty()) {
               next = supplier != null ? supplier.get() : ActivityPayload.empty();
            }
            long now = System.currentTimeMillis();
            boolean dirty = lastSent == null || !next.equals(lastSent);
            boolean reaffirm = now - lastPushMs >= 2500L;
            if ((dirty || reaffirm) && !next.isEmpty()) {
               sendActivity(connection, next);
               lastSent = next;
               lastPushMs = now;
            }
            sleep(600L);
         } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            break;
         } catch (Exception e) {
            FerroeClient.LOGGER.debug("Discord IPC loop error: {}", e.toString());
            stopReader(reader);
            reader = null;
            ready.set(false);
            closeQuietly(connection);
            connection = null;
            try {
               sleep(4000L);
            } catch (InterruptedException ie) {
               Thread.currentThread().interrupt();
               break;
            }
         }
      }

      try {
         if (connection != null && connection.isOpen()) {
            sendActivity(connection, ActivityPayload.empty());
         }
      } catch (Exception ignored) {
      }
      stopReader(reader);
      closeQuietly(connection);
   }

   private Thread startReader(IpcConnection connection, AtomicBoolean ready) {
      Thread t = new Thread(() -> {
         while (running && connection.isOpen() && !Thread.currentThread().isInterrupted()) {
            try {
               Frame frame = connection.readFrame();
               if (frame == null) {
                  connection.markClosed();
                  break;
               }
               if (frame.opcode == OP_PING) {
                  connection.write(OP_PONG, frame.json == null || frame.json.isBlank() ? "{}" : frame.json);
                  continue;
               }
               if (frame.opcode == OP_CLOSE) {
                  connection.markClosed();
                  break;
               }
               if (frame.opcode == OP_FRAME && frame.json != null) {
                  String body = frame.json;
                  if (body.contains("\"evt\":\"READY\"") || body.contains("\"cmd\":\"DISPATCH\"")) {
                     ready.set(true);
                  }
               }
            } catch (Exception e) {
               connection.markClosed();
               break;
            }
         }
      }, "ferroclient-discord-ipc-read");
      t.setDaemon(true);
      t.start();
      return t;
   }

   private static void stopReader(Thread reader) {
      if (reader != null) {
         reader.interrupt();
      }
   }

   private static void handshake(IpcConnection conn, String clientId) throws IOException {
      JsonObject payload = new JsonObject();
      payload.addProperty("v", 1);
      payload.addProperty("client_id", sanitizeClientId(clientId));
      payload.addProperty("nonce", UUID.randomUUID().toString());
      conn.write(OP_HANDSHAKE, payload.toString());
   }

   private static void sendActivity(IpcConnection conn, ActivityPayload payload) {
      if (conn == null || !conn.isOpen()) {
         return;
      }
      try {
         JsonObject activityJson = payload.toJson();
         JsonObject args = new JsonObject();
         args.addProperty("pid", minecraftPid());
         if (activityJson == null) {
            args.add("activity", JsonNull.INSTANCE);
         } else {
            args.add("activity", activityJson);
         }
         JsonObject frame = new JsonObject();
         frame.addProperty("cmd", "SET_ACTIVITY");
         frame.add("args", args);
         frame.addProperty("nonce", UUID.randomUUID().toString());
         conn.write(OP_FRAME, frame.toString());
      } catch (Exception e) {
         FerroeClient.LOGGER.debug("Discord SET_ACTIVITY failed: {}", e.toString());
         conn.markClosed();
      }
   }

   private static int minecraftPid() {
      try {
         String name = ManagementFactory.getRuntimeMXBean().getName();
         int at = name.indexOf('@');
         if (at > 0) {
            return Integer.parseInt(name.substring(0, at));
         }
      } catch (Exception ignored) {
      }
      return (int) ProcessHandle.current().pid();
   }

   private static IpcConnection connect() {
      for (int i = 0; i < 10; i++) {
         try {
            IpcConnection conn = openPipe(i);
            if (conn != null && conn.isOpen()) {
               return conn;
            }
         } catch (Exception ignored) {
         }
      }
      return null;
   }

   private static IpcConnection openPipe(int index) throws IOException {
      String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
      if (os.contains("win")) {
         try {
            return new IpcConnection(new RandomAccessFile("\\\\.\\pipe\\discord-ipc-" + index, "rw"));
         } catch (IOException first) {
            return new IpcConnection(new RandomAccessFile("\\\\?\\pipe\\discord-ipc-" + index, "rw"));
         }
      }
      Path socketPath = resolveUnixSocket(index);
      if (socketPath == null) {
         return null;
      }
      SocketChannel channel = SocketChannel.open(StandardProtocolFamily.UNIX);
      channel.configureBlocking(true);
      channel.connect(UnixDomainSocketAddress.of(socketPath));
      return new IpcConnection(channel);
   }

   private static Path resolveUnixSocket(int index) {
      String runtime = System.getenv("XDG_RUNTIME_DIR");
      if (runtime != null && !runtime.isEmpty()) {
         Path p = Path.of(runtime, "discord-ipc-" + index);
         if (Files.exists(p)) {
            return p;
         }
      }
      String uid = System.getenv("UID");
      if (uid != null && !uid.isEmpty()) {
         Path p = Path.of("/run/user/" + uid, "discord-ipc-" + index);
         if (Files.exists(p)) {
            return p;
         }
      }
      Path tmp = Path.of("/tmp/discord-ipc-" + index);
      return Files.exists(tmp) ? tmp : null;
   }

   private static String sanitizeClientId(String clientId) {
      if (clientId == null || clientId.isBlank() || DEFAULT_CLIENT_ID.equals(clientId)) {
         return DEFAULT_CLIENT_ID;
      }
      return clientId.trim();
   }

   private static void closeQuietly(IpcConnection conn) {
      if (conn != null) {
         try {
            conn.close();
         } catch (Exception ignored) {
         }
      }
   }

   private static void sleep(long ms) throws InterruptedException {
      Thread.sleep(ms);
   }

   public record ActivityPayload(String details, String state, String largeImage, String largeText, Long startEpochSec) {
      public static ActivityPayload empty() {
         return new ActivityPayload(null, null, null, null, null);
      }

      public static ActivityPayload playing(String details, String state, long startEpochSec) {
         return new ActivityPayload(details, state, null, null, startEpochSec);
      }

      public boolean isEmpty() {
         return (details == null || details.isBlank()) && (state == null || state.isBlank());
      }

      public JsonObject toJson() {
         if (isEmpty()) {
            return null;
         }
         JsonObject activity = new JsonObject();
         if (details != null && !details.isBlank()) {
            activity.addProperty("details", details);
         }
         if (state != null && !state.isBlank()) {
            activity.addProperty("state", state);
         }
         activity.addProperty("type", 0);
         if (startEpochSec != null && startEpochSec > 0L) {
            JsonObject timestamps = new JsonObject();
            timestamps.addProperty("start", startEpochSec);
            activity.add("timestamps", timestamps);
         }
         if (largeImage != null && !largeImage.isBlank()) {
            JsonObject assets = new JsonObject();
            assets.addProperty("large_image", largeImage);
            if (largeText != null && !largeText.isBlank()) {
               assets.addProperty("large_text", largeText);
            }
            activity.add("assets", assets);
         }
         return activity;
      }
   }

   private record Frame(int opcode, String json) {}

   private static final class IpcConnection implements AutoCloseable {
      private final RandomAccessFile pipe;
      private final SocketChannel channel;
      private final OutputStream out;
      private volatile boolean open = true;

      IpcConnection(RandomAccessFile pipe) throws IOException {
         this.pipe = pipe;
         this.channel = null;
         this.out = new FileOutputStream(pipe.getFD());
      }

      IpcConnection(SocketChannel channel) throws IOException {
         this.pipe = null;
         this.channel = channel;
         this.out = Channels.newOutputStream(channel);
      }

      boolean isOpen() {
         return open;
      }

      void markClosed() {
         open = false;
      }

      synchronized void write(int opcode, String json) throws IOException {
         byte[] data = json.getBytes(StandardCharsets.UTF_8);
         ByteBuffer header = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
         header.putInt(opcode);
         header.putInt(data.length);
         out.write(header.array());
         out.write(data);
         out.flush();
      }

      Frame readFrame() throws IOException {
         byte[] headerBytes = new byte[8];
         readFully(headerBytes);
         ByteBuffer header = ByteBuffer.wrap(headerBytes).order(ByteOrder.LITTLE_ENDIAN);
         int opcode = header.getInt();
         int len = header.getInt();
         if (len < 0 || len > 1 << 20) {
            throw new IOException("bad discord frame length " + len);
         }
         if (len == 0) {
            return new Frame(opcode, "");
         }
         byte[] body = new byte[len];
         readFully(body);
         return new Frame(opcode, new String(body, StandardCharsets.UTF_8));
      }

      private void readFully(byte[] buf) throws IOException {
         int off = 0;
         while (off < buf.length) {
            int n;
            if (pipe != null) {
               n = pipe.read(buf, off, buf.length - off);
            } else {
               ByteBuffer bb = ByteBuffer.wrap(buf, off, buf.length - off);
               n = channel.read(bb);
            }
            if (n < 0) {
               throw new IOException("discord pipe closed");
            }
            off += n;
         }
      }

      @Override
      public void close() throws IOException {
         open = false;
         try {
            out.close();
         } catch (Exception ignored) {
         }
         if (pipe != null) {
            pipe.close();
         }
         if (channel != null) {
            channel.close();
         }
      }
   }
}
