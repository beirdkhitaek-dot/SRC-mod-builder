package com.chukl.recorder.encode;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** 16-bit PCM WAV, header patched on close. */
public final class WavWriter {
    private final RandomAccessFile f;
    private long data;

    public WavWriter(File file, int rate, int channels) throws IOException {
        f = new RandomAccessFile(file, "rw");
        f.setLength(0);
        ByteBuffer b = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes()).putInt(0).put("WAVE".getBytes()).put("fmt ".getBytes()).putInt(16)
            .putShort((short) 1).putShort((short) channels).putInt(rate).putInt(rate * channels * 2)
            .putShort((short) (channels * 2)).putShort((short) 16).put("data".getBytes()).putInt(0);
        f.write(b.array());
    }

    public synchronized void write(byte[] pcm, int len) {
        try { f.write(pcm, 0, len); data += len; } catch (IOException ignored) { }
    }

    public synchronized void close() {
        try {
            f.seek(4); f.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt((int) (36 + data)).array());
            f.seek(40); f.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt((int) data).array());
            f.close();
        } catch (IOException ignored) { }
    }
}
