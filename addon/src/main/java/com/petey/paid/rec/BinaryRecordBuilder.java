package com.petey.paid.rec;

import java.nio.charset.StandardCharsets;

final class BinaryRecordBuilder {
   private byte[] buffer = new byte[512];
   private int length;

   private void ensureCapacity(int var1) {
      if (this.length + var1 > this.buffer.length) {
         int var2 = this.buffer.length;

         while (var2 < this.length + var1) {
            var2 <<= 1;
         }

         byte[] var3 = new byte[var2];
         System.arraycopy(this.buffer, 0, var3, 0, this.length);
         this.buffer = var3;
      }
   }

   BinaryRecordBuilder begin(int var1, long var2, long var4, long var6, int var8) {
      this.length = 0;
      this.ensureCapacity(29);
      this.buffer[this.length++] = (byte)var1;
      BinaryEncodingUtil.writeLongLE(this.buffer, this.length, var2);
      this.length += 8;
      BinaryEncodingUtil.writeLongLE(this.buffer, this.length, var4);
      this.length += 8;
      BinaryEncodingUtil.writeLongLE(this.buffer, this.length, var6);
      this.length += 8;
      BinaryEncodingUtil.writeIntLE(this.buffer, this.length, var8);
      this.length += 4;
      return this;
   }

   BinaryRecordBuilder putByte(int var1) {
      this.ensureCapacity(1);
      this.buffer[this.length++] = (byte)var1;
      return this;
   }

   BinaryRecordBuilder putIntLE(int var1) {
      this.ensureCapacity(4);
      BinaryEncodingUtil.writeIntLE(this.buffer, this.length, var1);
      this.length += 4;
      return this;
   }

   BinaryRecordBuilder putLongLE(long var1) {
      this.ensureCapacity(8);
      BinaryEncodingUtil.writeLongLE(this.buffer, this.length, var1);
      this.length += 8;
      return this;
   }

   BinaryRecordBuilder putFloatLE(float var1) {
      return this.putIntLE(Float.floatToRawIntBits(var1));
   }

   BinaryRecordBuilder putDoubleLE(double var1) {
      return this.putLongLE(Double.doubleToRawLongBits(var1));
   }

   BinaryRecordBuilder putUtf8String(String var1) {
      return var1 == null ? this.putIntLE(-1) : this.putLengthPrefixedBytes(var1.getBytes(StandardCharsets.UTF_8));
   }

   BinaryRecordBuilder putLengthPrefixedBytes(byte[] var1) {
      if (var1 == null) {
         return this.putIntLE(-1);
      } else {
         this.putIntLE(var1.length);
         this.ensureCapacity(var1.length);
         System.arraycopy(var1, 0, this.buffer, this.length, var1.length);
         this.length += var1.length;
         return this;
      }
   }

   byte[] toByteArray() {
      byte[] var1 = new byte[this.length];
      System.arraycopy(this.buffer, 0, var1, 0, this.length);
      return var1;
   }
}
