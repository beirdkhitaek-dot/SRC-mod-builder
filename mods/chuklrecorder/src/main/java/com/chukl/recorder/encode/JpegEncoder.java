package com.chukl.recorder.encode;

import java.io.ByteArrayOutputStream;

/**
 * Small, fast, dependency-free baseline JPEG encoder (4:2:0).
 * Pure Java on purpose: Minecraft on Android (Zalith/Pojav) has no ffmpeg, no x264 and no MediaCodec.
 */
public final class JpegEncoder {
    private static final int[] ZZ = {
        0, 1, 8, 16, 9, 2, 3, 10, 17, 24, 32, 25, 18, 11, 4, 5, 12, 19, 26, 33, 40, 48, 41, 34, 27, 20, 13, 6, 7, 14, 21, 28,
        35, 42, 49, 56, 57, 50, 43, 36, 29, 22, 15, 23, 30, 37, 44, 51, 58, 59, 52, 45, 38, 31, 39, 46, 53, 60, 61, 54, 47, 55, 62, 63};
    private static final int[] QL = {
        16, 11, 10, 16, 24, 40, 51, 61, 12, 12, 14, 19, 26, 58, 60, 55, 14, 13, 16, 24, 40, 57, 69, 56, 14, 17, 22, 29, 51, 87, 80, 62,
        18, 22, 37, 56, 68, 109, 103, 77, 24, 35, 55, 64, 81, 104, 113, 92, 49, 64, 78, 87, 103, 121, 120, 101, 72, 92, 95, 98, 112, 100, 103, 99};
    private static final int[] QC = {
        17, 18, 24, 47, 99, 99, 99, 99, 18, 21, 26, 66, 99, 99, 99, 99, 24, 26, 56, 99, 99, 99, 99, 99, 47, 66, 99, 99, 99, 99, 99, 99,
        99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99};
    private static final int[] DC_BITS = {0, 1, 5, 1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0};
    private static final int[] DC_VALS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11};
    private static final int[] AC_BITS = {0, 2, 1, 3, 3, 2, 4, 3, 5, 5, 4, 4, 0, 0, 1, 0x7d};
    private static final int[] AC_VALS = buildAcVals();

    private static int[] buildAcVals() {
        int[] head = {0x01, 0x02, 0x03, 0x00, 0x04, 0x11, 0x05, 0x12, 0x21, 0x31, 0x41, 0x06, 0x13, 0x51, 0x61, 0x07, 0x22, 0x71, 0x14, 0x32,
            0x81, 0x91, 0xa1, 0x08, 0x23, 0x42, 0xb1, 0xc1, 0x15, 0x52, 0xd1, 0xf0, 0x24, 0x33, 0x62, 0x72, 0x82, 0x09, 0x0a, 0x16, 0x17,
            0x18, 0x19, 0x1a, 0x25, 0x26, 0x27, 0x28, 0x29, 0x2a};
        int[] out = new int[162];
        int n = 0;
        for (int v : head) out[n++] = v;
        // remaining: for each high nibble 3..f, low nibble a-ranges (see JPEG Annex K.3.3.2)
        int[][] ranges = {{0x34, 0x3a}, {0x43, 0x4a}, {0x53, 0x5a}, {0x63, 0x6a}, {0x73, 0x7a}, {0x83, 0x8a}, {0x92, 0x9a},
            {0xa2, 0xaa}, {0xb2, 0xba}, {0xc2, 0xca}, {0xd2, 0xda}, {0xe1, 0xea}, {0xf1, 0xfa}};
        for (int[] r : ranges) for (int v = r[0]; v <= r[1]; v++) out[n++] = v;
        if (n != 162) throw new IllegalStateException("AC table size " + n);
        return out;
    }

    private final int[] dcCode = new int[16], dcLen = new int[16];
    private final int[] acCode = new int[256], acLen = new int[256];
    private final int[] qY = new int[64], qC = new int[64];       // natural order
    private final float[] fqY = new float[64], fqC = new float[64]; // reciprocal, natural order
    private static final float[] COS = new float[64];

    static {
        for (int u = 0; u < 8; u++)
            for (int x = 0; x < 8; x++)
                COS[u * 8 + x] = (float) ((u == 0 ? Math.sqrt(0.125) : 0.5) * Math.cos((2 * x + 1) * u * Math.PI / 16));
    }

    private int quality = -1;
    private final float[] blk = new float[64], tmp = new float[64];
    private final int[] coef = new int[64];
    private int bitBuf, bitCnt;
    private ByteArrayOutputStream out;

    public JpegEncoder() {
        buildHuff(DC_BITS, DC_VALS, dcCode, dcLen);
        buildHuff(AC_BITS, AC_VALS, acCode, acLen);
    }

    private static void buildHuff(int[] bits, int[] vals, int[] code, int[] len) {
        int c = 0, k = 0;
        for (int l = 1; l <= 16; l++) {
            for (int i = 0; i < bits[l - 1]; i++) { code[vals[k]] = c; len[vals[k]] = l; k++; c++; }
            c <<= 1;
        }
    }

    private void setQuality(int q) {
        if (q == quality) return;
        quality = q;
        int s = q < 50 ? 5000 / q : 200 - q * 2;
        for (int i = 0; i < 64; i++) {
            qY[i] = Math.min(255, Math.max(1, (QL[i] * s + 50) / 100));
            qC[i] = Math.min(255, Math.max(1, (QC[i] * s + 50) / 100));
            fqY[i] = 1f / qY[i];
            fqC[i] = 1f / qC[i];
        }
    }

    /** rgb: 0xRRGGBB (alpha ignored), row-major. Returns a complete JPEG file. */
    public byte[] encode(int[] rgb, int w, int h, int q) {
        q = Math.max(10, Math.min(98, q));
        setQuality(q);
        out = new ByteArrayOutputStream(w * h / 6 + 1024);
        bitBuf = 0; bitCnt = 0;
        header(w, h);
        int[] dc = new int[3];
        float[] yb = new float[256], cb = new float[64], cr = new float[64];
        for (int my = 0; my < h; my += 16) {
            for (int mx = 0; mx < w; mx += 16) {
                // gather 16x16 -> Y (256), subsampled Cb/Cr (64)
                for (int y = 0; y < 16; y++) {
                    int sy = Math.min(h - 1, my + y);
                    int row = sy * w;
                    for (int x = 0; x < 16; x++) {
                        int p = rgb[row + Math.min(w - 1, mx + x)];
                        int r = (p >> 16) & 255, g = (p >> 8) & 255, b = p & 255;
                        yb[y * 16 + x] = 0.299f * r + 0.587f * g + 0.114f * b - 128f;
                    }
                }
                for (int y = 0; y < 8; y++) {
                    for (int x = 0; x < 8; x++) {
                        float sr = 0, sg = 0, sb = 0;
                        for (int dy = 0; dy < 2; dy++) {
                            int sy = Math.min(h - 1, my + y * 2 + dy);
                            for (int dx = 0; dx < 2; dx++) {
                                int p = rgb[sy * w + Math.min(w - 1, mx + x * 2 + dx)];
                                sr += (p >> 16) & 255; sg += (p >> 8) & 255; sb += p & 255;
                            }
                        }
                        sr *= 0.25f; sg *= 0.25f; sb *= 0.25f;
                        cb[y * 8 + x] = -0.168736f * sr - 0.331264f * sg + 0.5f * sb;
                        cr[y * 8 + x] = 0.5f * sr - 0.418688f * sg - 0.081312f * sb;
                    }
                }
                for (int by = 0; by < 2; by++)
                    for (int bx = 0; bx < 2; bx++) {
                        for (int y = 0; y < 8; y++) System.arraycopy(yb, (by * 8 + y) * 16 + bx * 8, blk, y * 8, 8);
                        dc[0] = block(dc[0], fqY);
                    }
                System.arraycopy(cb, 0, blk, 0, 64);
                dc[1] = block(dc[1], fqC);
                System.arraycopy(cr, 0, blk, 0, 64);
                dc[2] = block(dc[2], fqC);
            }
        }
        if (bitCnt > 0) putBits(0x7f, 7);
        out.write(0xFF); out.write(0xD9);
        return out.toByteArray();
    }

    private int block(int prevDc, float[] fq) {
        // separable 8x8 DCT
        for (int y = 0; y < 8; y++)
            for (int u = 0; u < 8; u++) {
                float s = 0;
                for (int x = 0; x < 8; x++) s += blk[y * 8 + x] * COS[u * 8 + x];
                tmp[y * 8 + u] = s;
            }
        for (int u = 0; u < 8; u++)
            for (int v = 0; v < 8; v++) {
                float s = 0;
                for (int y = 0; y < 8; y++) s += tmp[y * 8 + u] * COS[v * 8 + y];
                int idx = v * 8 + u;
                float f = s * fq[idx];
                coef[idx] = Math.round(f);
            }
        int d = coef[0] - prevDc;
        int ad = Math.abs(d), cat = 0;
        while (ad > 0) { cat++; ad >>= 1; }
        putBits(dcCode[cat], dcLen[cat]);
        if (cat > 0) putBits(d < 0 ? d - 1 + (1 << cat) : d, cat);
        int run = 0;
        for (int i = 1; i < 64; i++) {
            int v = coef[ZZ[i]];
            if (v == 0) { run++; continue; }
            while (run > 15) { putBits(acCode[0xF0], acLen[0xF0]); run -= 16; }
            int a = Math.abs(v); cat = 0;
            while (a > 0) { cat++; a >>= 1; }
            int sym = (run << 4) | cat;
            putBits(acCode[sym], acLen[sym]);
            putBits(v < 0 ? v - 1 + (1 << cat) : v, cat);
            run = 0;
        }
        if (run > 0) putBits(acCode[0], acLen[0]);
        return coef[0];
    }

    private void putBits(int bits, int n) {
        bitBuf = (bitBuf << n) | (bits & ((1 << n) - 1));
        bitCnt += n;
        while (bitCnt >= 8) {
            int b = (bitBuf >> (bitCnt - 8)) & 0xFF;
            out.write(b);
            if (b == 0xFF) out.write(0);
            bitCnt -= 8;
        }
        bitBuf &= (1 << bitCnt) - 1;
    }

    private void w16(int v) { out.write(v >> 8); out.write(v & 255); }

    private void header(int w, int h) {
        w16(0xFFD8);
        w16(0xFFDB); w16(67); out.write(0);
        for (int i = 0; i < 64; i++) out.write(qY[ZZ[i]]);
        w16(0xFFDB); w16(67); out.write(1);
        for (int i = 0; i < 64; i++) out.write(qC[ZZ[i]]);
        w16(0xFFC0); w16(17); out.write(8); w16(h); w16(w); out.write(3);
        out.write(1); out.write(0x22); out.write(0);
        out.write(2); out.write(0x11); out.write(1);
        out.write(3); out.write(0x11); out.write(1);
        // Huffman tables: luminance tables reused for all components (valid, slightly larger files)
        w16(0xFFC4); w16(19 + DC_VALS.length); out.write(0x00);
        for (int b : DC_BITS) out.write(b);
        for (int v : DC_VALS) out.write(v);
        w16(0xFFC4); w16(19 + AC_VALS.length); out.write(0x10);
        for (int b : AC_BITS) out.write(b);
        for (int v : AC_VALS) out.write(v);
        w16(0xFFDA); w16(12); out.write(3);
        out.write(1); out.write(0x00);
        out.write(2); out.write(0x00);
        out.write(3); out.write(0x00);
        out.write(0); out.write(63); out.write(0);
    }
}
