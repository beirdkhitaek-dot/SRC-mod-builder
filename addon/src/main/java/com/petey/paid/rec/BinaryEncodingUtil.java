package com.petey.paid.rec;

final class BinaryEncodingUtil {
   private BinaryEncodingUtil() {
   }

   static void writeIntLE(byte[] var0, int var1, int var2) {
      var0[var1] = (byte)var2;
      var0[var1 + 1] = (byte)(var2 >>> 8);
      var0[var1 + 2] = (byte)(var2 >>> 16);
      var0[var1 + 3] = (byte)(var2 >>> 24);
   }

   static void writeLongLE(byte[] var0, int var1, long var2) {
      for (int var4 = 0; var4 < 8; var4++) {
         var0[var1 + var4] = (byte)(var2 >>> 8 * var4);
      }
   }

   static int varIntSize(int var0) {
      if (var0 < 0) {
         return 5;
      } else if (var0 < 128) {
         return 1;
      } else if (var0 < 16384) {
         return 2;
      } else if (var0 < 2097152) {
         return 3;
      } else {
         return var0 < 268435456 ? 4 : 5;
      }
   }

   static int writeVarInt(byte[] var0, int var1, int var2) {
      while ((var2 & -128) != 0) {
         var0[var1++] = (byte)(var2 & 127 | 128);
         var2 >>>= 7;
      }

      var0[var1++] = (byte)var2;
      return var1;
   }
}
