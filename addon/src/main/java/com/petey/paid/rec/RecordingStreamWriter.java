package com.petey.paid.rec;

import java.io.BufferedOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;
import java.util.zip.Deflater;

final class RecordingStreamWriter {
   private static final byte[] STREAM_MAGIC = new byte[]{68, 76, 50, 83};
   private final Path outputPath;
   private final int streamKind;
   private final ConcurrentLinkedQueue queue = new ConcurrentLinkedQueue();
   private final AtomicLong queuedBytes = new AtomicLong();
   private final AtomicLong recordCount = new AtomicLong();
   private final AtomicLong droppedCount = new AtomicLong();
   private final AtomicLong rawBytes = new AtomicLong();
   private final AtomicLong fileBytes = new AtomicLong();
   private volatile boolean running = true;
   private volatile IOException ioError;
   private final Thread writerThread;

   RecordingStreamWriter(Path var1, int var2, String var3) {
      this.outputPath = var1;
      this.streamKind = var2;
      this.writerThread = new Thread(this::writerLoop, var3);
      this.writerThread.setDaemon(true);
      this.writerThread.start();
   }

   void enqueue(byte[] var1) {
      if (this.running) {
         if (this.queuedBytes.get() > 268435456L) {
            this.droppedCount.incrementAndGet();
         } else {
            this.queue.add(var1);
            this.queuedBytes.addAndGet(var1.length);
            this.recordCount.incrementAndGet();
         }
      }
   }

   private void writerLoop() {
      byte[] var1 = new byte[1114112];
      byte[] var2 = new byte[var1.length + var1.length / 100 + 1024];
      Deflater var3 = new Deflater(6);
      int var4 = 0;
      long var5 = System.nanoTime();

      try (BufferedOutputStream var7 = new BufferedOutputStream(new FileOutputStream(this.outputPath.toFile()), 262144)) {
         var7.write(STREAM_MAGIC);
         var7.write(1);
         var7.write(this.streamKind);
         var7.write(0);
         var7.write(0);
         this.fileBytes.addAndGet(8L);
         var7.flush();

         while (true) {
            byte[] var8 = (byte[])this.queue.poll();
            if (var8 == null) {
               if (!this.running && this.queue.isEmpty()) {
                  if (var4 > 0) {
                     this.flushBlock(var7, var3, var1, var4, var2);
                  }

                  var7.flush();
                  break;
               }

               if (var4 > 0 && System.nanoTime() - var5 > 1000000000L) {
                  var4 = this.flushBlock(var7, var3, var1, var4, var2);
                  var5 = System.nanoTime();
               }

               LockSupport.parkNanos(2000000L);
            } else {
               this.queuedBytes.addAndGet(-var8.length);
               int var9 = BinaryEncodingUtil.varIntSize(var8.length) + var8.length;
               if (var4 + var9 > var1.length) {
                  var4 = this.flushBlock(var7, var3, var1, var4, var2);
                  var5 = System.nanoTime();
                  if (var9 > var1.length) {
                     var1 = new byte[var9 + 65536];
                     var2 = new byte[var1.length + var1.length / 100 + 1024];
                  }
               }

               var4 = BinaryEncodingUtil.writeVarInt(var1, var4, var8.length);
               System.arraycopy(var8, 0, var1, var4, var8.length);
               var4 += var8.length;
               this.rawBytes.addAndGet(var8.length);
               if (var4 >= 1048576) {
                  var4 = this.flushBlock(var7, var3, var1, var4, var2);
                  var5 = System.nanoTime();
               }
            }
         }
      } catch (IOException var17) {
         this.ioError = var17;
      } finally {
         var3.end();
      }
   }

   private int flushBlock(OutputStream var1, Deflater var2, byte[] var3, int var4, byte[] var5) throws IOException {
      var2.reset();
      var2.setInput(var3, 0, var4);
      var2.finish();
      int var6 = 0;

      while (!var2.finished() && var6 < var5.length) {
         var6 += var2.deflate(var5, var6, var5.length - var6);
      }

      byte[] var7 = new byte[9];
      BinaryEncodingUtil.writeIntLE(var7, 0, var4);
      if (!var2.finished()) {
         BinaryEncodingUtil.writeIntLE(var7, 4, var4);
         var7[8] = 0;
         var1.write(var7);
         var1.write(var3, 0, var4);
         this.fileBytes.addAndGet(9L + var4);
      } else {
         BinaryEncodingUtil.writeIntLE(var7, 4, var6);
         var7[8] = 2;
         var1.write(var7);
         var1.write(var5, 0, var6);
         this.fileBytes.addAndGet(9L + var6);
      }

      var1.flush();
      return 0;
   }

   void close() {
      this.running = false;
      LockSupport.unpark(this.writerThread);

      try {
         this.writerThread.join(120000L);
      } catch (InterruptedException var2) {
         Thread.currentThread().interrupt();
      }
   }

   long getRecordCount() {
      return this.recordCount.get();
   }

   long getDroppedCount() {
      return this.droppedCount.get();
   }

   long getRawBytes() {
      return this.rawBytes.get();
   }

   long getFileBytes() {
      return this.fileBytes.get();
   }

   IOException getIoError() {
      return this.ioError;
   }
}
