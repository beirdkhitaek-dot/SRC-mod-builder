package com.chukl.recorder.encode;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Minimal MJPEG AVI muxer. Repeated frames are stored as empty chunks (costs ~16 bytes). */
public final class AviWriter implements Closeable {
    private final RandomAccessFile f;
    private final int w, h, fps;
    private long moviStart;       // position of 'movi' fourcc
    private long moviSizePos, riffSizePos, avihFramesPos, strhLengthPos, strhSugBufPos, avihSugBufPos;
    private int frames;
    private int maxChunk;
    private int[] idxOff = new int[4096], idxSize = new int[4096];
    private long bytes;
    private boolean closed;

    public AviWriter(File file, int w, int h, int fps) throws IOException {
        this.w = w; this.h = h; this.fps = fps;
        File p = file.getParentFile();
        if (p != null) p.mkdirs();
        f = new RandomAccessFile(file, "rw");
        f.setLength(0);
        header();
    }

    private ByteBuffer buf(int n) { return ByteBuffer.allocate(n).order(ByteOrder.LITTLE_ENDIAN); }

    private void fcc(ByteBuffer b, String s) { for (int i = 0; i < 4; i++) b.put((byte) s.charAt(i)); }

    private void header() throws IOException {
        ByteBuffer b = buf(12 + 12 + 8 + 56 + 12 + 8 + 56 + 8 + 40 + 12);
        fcc(b, "RIFF"); riffSizePos = b.position(); b.putInt(0); fcc(b, "AVI ");
        fcc(b, "LIST"); b.putInt(4 + 8 + 56 + 12 + 8 + 56 + 8 + 40); fcc(b, "hdrl");
        fcc(b, "avih"); b.putInt(56);
        b.putInt(1_000_000 / fps); b.putInt(0); b.putInt(0); b.putInt(0x10);
        avihFramesPos = b.position(); b.putInt(0); b.putInt(0); b.putInt(1);
        avihSugBufPos = b.position(); b.putInt(0); b.putInt(w); b.putInt(h);
        b.putInt(0); b.putInt(0); b.putInt(0); b.putInt(0);
        fcc(b, "LIST"); b.putInt(4 + 8 + 56 + 8 + 40); fcc(b, "strl");
        fcc(b, "strh"); b.putInt(56);
        fcc(b, "vids"); fcc(b, "MJPG"); b.putInt(0); b.putInt(0); b.putInt(0);
        b.putInt(1); b.putInt(fps); b.putInt(0);
        strhLengthPos = b.position(); b.putInt(0);
        strhSugBufPos = b.position(); b.putInt(0);
        b.putInt(-1); b.putInt(0); b.putShort((short) 0); b.putShort((short) 0); b.putShort((short) w); b.putShort((short) h);
        fcc(b, "strf"); b.putInt(40);
        b.putInt(40); b.putInt(w); b.putInt(h); b.putShort((short) 1); b.putShort((short) 24);
        fcc(b, "MJPG"); b.putInt(w * h * 3); b.putInt(0); b.putInt(0); b.putInt(0); b.putInt(0);
        fcc(b, "LIST"); moviSizePos = b.position(); b.putInt(0); fcc(b, "movi");
        moviStart = b.position() - 4;
        f.write(b.array(), 0, b.position());
    }

    public synchronized void writeFrame(byte[] jpeg) throws IOException { chunk(jpeg, jpeg.length); }

    /** Repeat the previous frame (keeps real-time speed when the game lags). */
    public synchronized void repeatFrame() throws IOException { chunk(null, 0); }

    private void chunk(byte[] d, int n) throws IOException {
        long pos = f.getFilePointer();
        ByteBuffer b = buf(8);
        fcc(b, "00dc"); b.putInt(n);
        f.write(b.array());
        if (n > 0) { f.write(d, 0, n); if ((n & 1) != 0) f.write(0); }
        if (frames == idxOff.length) { idxOff = java.util.Arrays.copyOf(idxOff, frames * 2); idxSize = java.util.Arrays.copyOf(idxSize, frames * 2); }
        idxOff[frames] = (int) (pos - moviStart);
        idxSize[frames] = n;
        frames++;
        if (n > maxChunk) maxChunk = n;
        bytes += 8 + n + (n & 1);
    }

    public synchronized int frames() { return frames; }
    public synchronized long bytes() { return bytes; }

    @Override
    public synchronized void close() throws IOException {
        if (closed) return;
        closed = true;
        long idxPos = f.getFilePointer();
        ByteBuffer ib = buf(8 + frames * 16);
        fcc(ib, "idx1"); ib.putInt(frames * 16);
        for (int i = 0; i < frames; i++) { fcc(ib, "00dc"); ib.putInt(idxSize[i] > 0 ? 0x10 : 0); ib.putInt(idxOff[i]); ib.putInt(idxSize[i]); }
        f.write(ib.array());
        long end = f.getFilePointer();
        patch(riffSizePos, (int) (end - 8));
        patch(moviSizePos, (int) (idxPos - moviSizePos - 4));
        patch(avihFramesPos, frames);
        patch(strhLengthPos, frames);
        patch(avihSugBufPos, maxChunk);
        patch(strhSugBufPos, maxChunk);
        f.close();
    }

    private void patch(long pos, int v) throws IOException {
        f.seek(pos);
        f.write(buf(4).putInt(v).array());
    }
}
