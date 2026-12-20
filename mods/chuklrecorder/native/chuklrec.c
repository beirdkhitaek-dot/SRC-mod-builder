// Chukl Recorder native helper (Android only).
// Uses the phone's own hardware H.264 + AAC encoders and MP4 writer (NDK MediaCodec/MediaMuxer),
// so recording costs the game almost no CPU and the result is a normal MP4 that social apps accept.
// Java side: com.chukl.recorder.encode.NativeEnc
#define _GNU_SOURCE
#include <jni.h>
#include <android/native_window.h>
#include <android/log.h>
#include <media/NdkMediaCodec.h>
#include <media/NdkMediaFormat.h>
#include <media/NdkMediaMuxer.h>
#include <fcntl.h>
#include <unistd.h>
#include <pthread.h>
#include <sched.h>
#include <sys/resource.h>
#include <sys/syscall.h>
#include <stdint.h>
#include <stdlib.h>
#include <stdarg.h>
#include <string.h>
#include <stdio.h>

#define TAG "ChuklRec"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

static char g_err[256] = "";
static void seterr(const char *fmt, ...) {
    va_list ap; va_start(ap, fmt);
    vsnprintf(g_err, sizeof g_err, fmt, ap);
    va_end(ap);
    LOGE("%s", g_err);
}

typedef struct Pending {
    int64_t pts; uint32_t flags; int32_t size; int track;
    uint8_t *data; struct Pending *next;
} Pending;

typedef struct {
    AMediaCodec *venc, *aenc;
    AMediaMuxer *mux;
    ANativeWindow *win;
    int fd;
    int vtrack, atrack, muxStarted, hasAudio, failed;
    int w, h, sampleRate, channels;
    int64_t startUs, lastV, lastA, audioEndUs;
    int vdone, adone;
    pthread_mutex_t mu;
    Pending *phead, *ptail; size_t pbytes;
} Rec;

static void write_sample(Rec *r, int track, const uint8_t *data, const AMediaCodecBufferInfo *src, int64_t pts) {
    int64_t *last = (track == r->vtrack) ? &r->lastV : &r->lastA;
    if (pts <= *last) pts = *last + 1;     // the MP4 writer wants strictly increasing times
    *last = pts;
    AMediaCodecBufferInfo info = *src;
    info.presentationTimeUs = pts;
    if (r->muxStarted) {
        AMediaMuxer_writeSampleData(r->mux, (size_t)track, data, &info);
    } else if (r->pbytes < (64u << 20)) {  // waiting for the other track's format: keep samples
        Pending *p = (Pending *)calloc(1, sizeof *p);
        if (!p) return;
        p->data = (uint8_t *)malloc((size_t)info.size);
        if (!p->data) { free(p); return; }
        memcpy(p->data, data, (size_t)info.size);
        p->pts = pts; p->flags = info.flags; p->size = info.size; p->track = track;
        if (r->ptail) r->ptail->next = p; else r->phead = p;
        r->ptail = p; r->pbytes += (size_t)info.size;
    }
}

static void try_start_mux(Rec *r) {
    if (r->muxStarted || r->vtrack < 0 || (r->hasAudio && r->atrack < 0)) return;
    if (AMediaMuxer_start(r->mux) != AMEDIA_OK) { seterr("muxer start failed"); r->failed = 1; return; }
    r->muxStarted = 1;
    Pending *p = r->phead;
    while (p) {
        AMediaCodecBufferInfo info; info.offset = 0; info.size = p->size; info.presentationTimeUs = p->pts; info.flags = p->flags;
        AMediaMuxer_writeSampleData(r->mux, (size_t)p->track, p->data, &info);
        Pending *n = p->next; free(p->data); free(p); p = n;
    }
    r->phead = r->ptail = NULL; r->pbytes = 0;
}

static void drain(Rec *r, AMediaCodec *c, int isVideo, int64_t timeoutUs) {
    for (;;) {
        AMediaCodecBufferInfo info;
        ssize_t idx = AMediaCodec_dequeueOutputBuffer(c, &info, timeoutUs);
        if (idx == AMEDIACODEC_INFO_TRY_AGAIN_LATER) break;
        if (idx == AMEDIACODEC_INFO_OUTPUT_FORMAT_CHANGED) {
            AMediaFormat *f = AMediaCodec_getOutputFormat(c);
            ssize_t t = AMediaMuxer_addTrack(r->mux, f);
            AMediaFormat_delete(f);
            if (t < 0) { seterr("addTrack failed (%d)", (int)t); r->failed = 1; break; }
            if (isVideo) r->vtrack = (int)t; else r->atrack = (int)t;
            try_start_mux(r);
            continue;
        }
        if (idx == AMEDIACODEC_INFO_OUTPUT_BUFFERS_CHANGED) continue;
        if (idx < 0) break;
        size_t osz = 0;
        uint8_t *buf = AMediaCodec_getOutputBuffer(c, (size_t)idx, &osz);
        if (buf && info.size > 0 && !(info.flags & AMEDIACODEC_BUFFER_FLAG_CODEC_CONFIG)) {
            int64_t pts = isVideo ? info.presentationTimeUs - r->startUs : info.presentationTimeUs;
            if (pts < 0) pts = 0;
            int track = isVideo ? r->vtrack : r->atrack;
            if (track >= 0) write_sample(r, track, buf + info.offset, &info, pts);
        }
        int eos = (info.flags & AMEDIACODEC_BUFFER_FLAG_END_OF_STREAM) != 0;
        AMediaCodec_releaseOutputBuffer(c, (size_t)idx, false);
        if (eos) { if (isVideo) r->vdone = 1; else r->adone = 1; break; }
        timeoutUs = 0;
    }
}

static void destroy(Rec *r) {
    if (!r) return;
    if (r->venc) { AMediaCodec_stop(r->venc); AMediaCodec_delete(r->venc); }
    if (r->aenc) { AMediaCodec_stop(r->aenc); AMediaCodec_delete(r->aenc); }
    if (r->mux) AMediaMuxer_delete(r->mux);
    if (r->win) ANativeWindow_release(r->win);
    if (r->fd >= 0) close(r->fd);
    Pending *p = r->phead;
    while (p) { Pending *n = p->next; free(p->data); free(p); p = n; }
    pthread_mutex_destroy(&r->mu);
    free(r);
}

JNIEXPORT jint JNICALL Java_com_chukl_recorder_encode_NativeEnc_ping(JNIEnv *env, jclass cls) { (void)env; (void)cls; return 1; }

JNIEXPORT jstring JNICALL Java_com_chukl_recorder_encode_NativeEnc_error(JNIEnv *env, jclass cls) {
    (void)cls; return (*env)->NewStringUTF(env, g_err);
}

JNIEXPORT jlong JNICALL Java_com_chukl_recorder_encode_NativeEnc_start(
        JNIEnv *env, jclass cls, jstring jpath, jint w, jint h, jint fps, jint vbitrate,
        jint sampleRate, jint channels, jlong startUs) {
    (void)cls;
    g_err[0] = 0;
    const char *path = (*env)->GetStringUTFChars(env, jpath, NULL);
    Rec *r = (Rec *)calloc(1, sizeof *r);
    if (!r) { (*env)->ReleaseStringUTFChars(env, jpath, path); return 0; }
    pthread_mutex_init(&r->mu, NULL);
    r->fd = -1; r->vtrack = r->atrack = -1; r->w = w; r->h = h; r->startUs = startUs;
    r->sampleRate = sampleRate; r->channels = channels; r->hasAudio = channels > 0;
    r->fd = open(path, O_CREAT | O_RDWR | O_TRUNC, 0644);
    (*env)->ReleaseStringUTFChars(env, jpath, path);
    if (r->fd < 0) { seterr("cannot open output file"); destroy(r); return 0; }
    r->mux = AMediaMuxer_new(r->fd, AMEDIAMUXER_OUTPUT_FORMAT_MPEG_4);
    if (!r->mux) { seterr("cannot create MP4 writer"); destroy(r); return 0; }

    // ---- video: H.264 from an input surface ----
    AMediaFormat *vf = AMediaFormat_new();
    AMediaFormat_setString(vf, "mime", "video/avc");
    AMediaFormat_setInt32(vf, "width", w);
    AMediaFormat_setInt32(vf, "height", h);
    AMediaFormat_setInt32(vf, "color-format", 0x7F000789);   // COLOR_FormatSurface
    AMediaFormat_setInt32(vf, "bitrate", vbitrate);
    AMediaFormat_setInt32(vf, "frame-rate", fps);
    AMediaFormat_setInt32(vf, "i-frame-interval", 1);
    r->venc = AMediaCodec_createEncoderByType("video/avc");
    if (!r->venc) { AMediaFormat_delete(vf); seterr("no H.264 encoder on this device"); destroy(r); return 0; }
    media_status_t st = AMediaCodec_configure(r->venc, vf, NULL, NULL, AMEDIACODEC_CONFIGURE_FLAG_ENCODE);
    AMediaFormat_delete(vf);
    if (st != AMEDIA_OK) { seterr("video encoder rejected %dx%d (%d)", w, h, (int)st); destroy(r); return 0; }
    if (AMediaCodec_createInputSurface(r->venc, &r->win) != AMEDIA_OK || !r->win) {
        seterr("cannot create encoder surface"); destroy(r); return 0;
    }
    if (AMediaCodec_start(r->venc) != AMEDIA_OK) { seterr("video encoder start failed"); destroy(r); return 0; }
    ANativeWindow_setBuffersGeometry(r->win, 0, 0, WINDOW_FORMAT_RGBA_8888);

    // ---- audio: AAC-LC ----
    if (r->hasAudio) {
        AMediaFormat *af = AMediaFormat_new();
        AMediaFormat_setString(af, "mime", "audio/mp4a-latm");
        AMediaFormat_setInt32(af, "sample-rate", sampleRate);
        AMediaFormat_setInt32(af, "channel-count", channels);
        AMediaFormat_setInt32(af, "bitrate", 128000);
        AMediaFormat_setInt32(af, "aac-profile", 2);          // AAC-LC
        AMediaFormat_setInt32(af, "max-input-size", 16384);
        r->aenc = AMediaCodec_createEncoderByType("audio/mp4a-latm");
        if (!r->aenc) { AMediaFormat_delete(af); seterr("no AAC encoder on this device"); destroy(r); return 0; }
        st = AMediaCodec_configure(r->aenc, af, NULL, NULL, AMEDIACODEC_CONFIGURE_FLAG_ENCODE);
        AMediaFormat_delete(af);
        if (st != AMEDIA_OK) { seterr("AAC encoder rejected settings (%d)", (int)st); destroy(r); return 0; }
        if (AMediaCodec_start(r->aenc) != AMEDIA_OK) { seterr("AAC encoder start failed"); destroy(r); return 0; }
    }

    // ---- prove the surface accepts CPU-written frames before we promise anything ----
    ANativeWindow_Buffer b;
    if (ANativeWindow_lock(r->win, &b, NULL) != 0) { seterr("encoder surface cannot be written by CPU"); destroy(r); return 0; }
    if (b.format != WINDOW_FORMAT_RGBA_8888 && b.format != WINDOW_FORMAT_RGBX_8888) {
        ANativeWindow_unlockAndPost(r->win);
        seterr("unsupported surface pixel format %d", b.format); destroy(r); return 0;
    }
    for (int y = 0; y < b.height; y++) memset((uint8_t *)b.bits + (size_t)y * b.stride * 4, 0, (size_t)b.width * 4);
    ANativeWindow_unlockAndPost(r->win);
    return (jlong)(intptr_t)r;
}

static inline uint32_t avg2(uint32_t x, uint32_t y) { return (x & y) + (((x ^ y) & 0xFEFEFEFEu) >> 1); }
static inline uint32_t swaprb(uint32_t p) { return ((p & 0xFFu) << 16) | (p & 0xFF00u) | ((p >> 16) & 0xFFu); }

// src: GPU pixels (R,G,B,A bytes, rows bottom-up). dst: encoder surface (RGBA, rows top-down).
static void convert(const uint32_t *src, int sw, int sh, uint32_t *dst, int dstStride, int dw, int dh, int swap) {
    const int64_t xstep = ((int64_t)sw << 16) / dw;
    for (int y = 0; y < dh; y++) {
        uint32_t *d = dst + (size_t)y * (size_t)dstStride;
        int sy0 = (int)((int64_t)y * sh / dh);
        int sy1 = sy0 + 1 < sh ? sy0 + 1 : sh - 1;
        const uint32_t *r0 = src + (size_t)(sh - 1 - sy0) * (size_t)sw;
        const uint32_t *r1 = src + (size_t)(sh - 1 - sy1) * (size_t)sw;
        if (sw == dw && sh == dh) {
            if (swap) for (int x = 0; x < dw; x++) d[x] = swaprb(r0[x]) | 0xFF000000u;
            else      for (int x = 0; x < dw; x++) d[x] = r0[x] | 0xFF000000u;
        } else {
            for (int x = 0; x < dw; x++) {
                int sx0 = (int)(((int64_t)x * xstep) >> 16);
                int sx1 = sx0 + 1 < sw ? sx0 + 1 : sw - 1;
                uint32_t p = avg2(avg2(r0[sx0], r0[sx1]), avg2(r1[sx0], r1[sx1]));
                d[x] = (swap ? swaprb(p) : p) | 0xFF000000u;
            }
        }
    }
}

static inline uint32_t mix8(uint32_t a, uint32_t b, uint32_t t) {   // t = 0..256, per-channel a*(256-t)+b*t >> 8
    uint32_t rb = (((a & 0x00FF00FFu) * (256u - t) + (b & 0x00FF00FFu) * t) >> 8) & 0x00FF00FFu;
    uint32_t ag = ((((a >> 8) & 0x00FF00FFu) * (256u - t) + ((b >> 8) & 0x00FF00FFu) * t)) & 0xFF00FF00u;
    return rb | ag;
}

static inline uint32_t sample2(const uint32_t *r0, const uint32_t *r1, int sx0, int sx1) {
    return avg2(avg2(r0[sx0], r0[sx1]), avg2(r1[sx0], r1[sx1]));
}

// Same as convert(), but the picture is a mix of two captured frames (a, b) for in-between video frames.
static void convert_mix(const uint32_t *a, const uint32_t *b, int sw, int sh, uint32_t *dst, int dstStride,
                        int dw, int dh, int swap, uint32_t t) {
    const int64_t xstep = ((int64_t)sw << 16) / dw;
    for (int y = 0; y < dh; y++) {
        uint32_t *d = dst + (size_t)y * (size_t)dstStride;
        int sy0 = (int)((int64_t)y * sh / dh);
        int sy1 = sy0 + 1 < sh ? sy0 + 1 : sh - 1;
        size_t o0 = (size_t)(sh - 1 - sy0) * (size_t)sw, o1 = (size_t)(sh - 1 - sy1) * (size_t)sw;
        for (int x = 0; x < dw; x++) {
            int sx0 = (int)(((int64_t)x * xstep) >> 16);
            int sx1 = sx0 + 1 < sw ? sx0 + 1 : sw - 1;
            uint32_t pa, pb;
            if (sw == dw && sh == dh) { pa = a[o0 + sx0]; pb = b[o0 + sx0]; }
            else { pa = sample2(a + o0, a + o1, sx0, sx1); pb = sample2(b + o0, b + o1, sx0, sx1); }
            uint32_t p = mix8(pa, pb, t);
            d[x] = (swap ? swaprb(p) : p) | 0xFF000000u;
        }
    }
}

JNIEXPORT jboolean JNICALL Java_com_chukl_recorder_encode_NativeEnc_videoBlend(
        JNIEnv *env, jclass cls, jlong h, jintArray rawA, jintArray rawB, jint sw, jint sh, jboolean swap, jint mix) {
    (void)cls;
    Rec *r = (Rec *)(intptr_t)h;
    if (!r || r->failed) return JNI_FALSE;
    pthread_mutex_lock(&r->mu);
    ANativeWindow_Buffer b;
    if (ANativeWindow_lock(r->win, &b, NULL) != 0) { seterr("surface lock failed"); r->failed = 1; pthread_mutex_unlock(&r->mu); return JNI_FALSE; }
    jint *pa = (jint *)(*env)->GetPrimitiveArrayCritical(env, rawA, NULL);
    jint *pb = pa ? (jint *)(*env)->GetPrimitiveArrayCritical(env, rawB, NULL) : NULL;
    if (pa && pb) {
        int dw = b.width < r->w ? b.width : r->w, dh = b.height < r->h ? b.height : r->h;
        convert_mix((const uint32_t *)pa, (const uint32_t *)pb, sw, sh, (uint32_t *)b.bits, b.stride, dw, dh, swap ? 1 : 0,
                    (uint32_t)(mix < 0 ? 0 : mix > 256 ? 256 : mix));
    }
    if (pb) (*env)->ReleasePrimitiveArrayCritical(env, rawB, pb, JNI_ABORT);
    if (pa) (*env)->ReleasePrimitiveArrayCritical(env, rawA, pa, JNI_ABORT);
    ANativeWindow_unlockAndPost(r->win);
    drain(r, r->venc, 1, 0);
    jboolean ok = r->failed ? JNI_FALSE : JNI_TRUE;
    pthread_mutex_unlock(&r->mu);
    return ok;
}

JNIEXPORT jboolean JNICALL Java_com_chukl_recorder_encode_NativeEnc_video(
        JNIEnv *env, jclass cls, jlong h, jintArray raw, jint sw, jint sh, jboolean swap) {
    (void)cls;
    Rec *r = (Rec *)(intptr_t)h;
    if (!r || r->failed) return JNI_FALSE;
    pthread_mutex_lock(&r->mu);
    ANativeWindow_Buffer b;
    if (ANativeWindow_lock(r->win, &b, NULL) != 0) { seterr("surface lock failed"); r->failed = 1; pthread_mutex_unlock(&r->mu); return JNI_FALSE; }
    jint *src = (jint *)(*env)->GetPrimitiveArrayCritical(env, raw, NULL);
    if (src) {
        int dw = b.width < r->w ? b.width : r->w, dh = b.height < r->h ? b.height : r->h;
        convert((const uint32_t *)src, sw, sh, (uint32_t *)b.bits, b.stride, dw, dh, swap ? 1 : 0);
        (*env)->ReleasePrimitiveArrayCritical(env, raw, src, JNI_ABORT);
    }
    ANativeWindow_unlockAndPost(r->win);
    drain(r, r->venc, 1, 0);
    jboolean ok = r->failed ? JNI_FALSE : JNI_TRUE;
    pthread_mutex_unlock(&r->mu);
    return ok;
}

JNIEXPORT jboolean JNICALL Java_com_chukl_recorder_encode_NativeEnc_audio(
        JNIEnv *env, jclass cls, jlong h, jbyteArray pcm, jint len, jlong ptsUs) {
    (void)cls;
    Rec *r = (Rec *)(intptr_t)h;
    if (!r || !r->aenc || r->failed || len <= 0) return JNI_FALSE;
    uint8_t *tmp = (uint8_t *)malloc((size_t)len);
    if (!tmp) return JNI_FALSE;
    (*env)->GetByteArrayRegion(env, pcm, 0, len, (jbyte *)tmp);
    pthread_mutex_lock(&r->mu);
    int frameBytes = r->channels * 2, off = 0, tries = 0;
    while (off < len && tries < 50) {
        ssize_t i = AMediaCodec_dequeueInputBuffer(r->aenc, 10000);
        if (i < 0) { drain(r, r->aenc, 0, 0); drain(r, r->venc, 1, 0); tries++; continue; }
        size_t cap = 0;
        uint8_t *ib = AMediaCodec_getInputBuffer(r->aenc, (size_t)i, &cap);
        size_t n = (size_t)(len - off); if (n > cap) n = cap;
        n -= n % (size_t)frameBytes;
        if (!ib || n == 0) { AMediaCodec_queueInputBuffer(r->aenc, (size_t)i, 0, 0, 0, 0); break; }
        memcpy(ib, tmp + off, n);
        int64_t pts = ptsUs + ((int64_t)(off / frameBytes) * 1000000) / r->sampleRate;
        AMediaCodec_queueInputBuffer(r->aenc, (size_t)i, 0, n, (uint64_t)pts, 0);
        off += (int)n;
        r->audioEndUs = pts + ((int64_t)(n / (size_t)frameBytes) * 1000000) / r->sampleRate;
        drain(r, r->aenc, 0, 0);
    }
    jboolean ok = r->failed ? JNI_FALSE : JNI_TRUE;
    pthread_mutex_unlock(&r->mu);
    free(tmp);
    return ok;
}

JNIEXPORT void JNICALL Java_com_chukl_recorder_encode_NativeEnc_stop(JNIEnv *env, jclass cls, jlong h) {
    (void)env; (void)cls;
    Rec *r = (Rec *)(intptr_t)h;
    if (!r) return;
    pthread_mutex_lock(&r->mu);
    AMediaCodec_signalEndOfInputStream(r->venc);
    if (r->aenc) {
        ssize_t i = AMediaCodec_dequeueInputBuffer(r->aenc, 200000);
        if (i >= 0) AMediaCodec_queueInputBuffer(r->aenc, (size_t)i, 0, 0, (uint64_t)r->audioEndUs, AMEDIACODEC_BUFFER_FLAG_END_OF_STREAM);
        else r->adone = 1;
    }
    for (int k = 0; k < 40 && !(r->vdone && (!r->hasAudio || r->adone)) && !r->failed; k++) {
        drain(r, r->venc, 1, 100000);
        if (r->aenc) drain(r, r->aenc, 0, 100000);
    }
    if (r->muxStarted) AMediaMuxer_stop(r->mux);
    pthread_mutex_unlock(&r->mu);
    destroy(r);
}

// Keep our worker threads off the fast cores the game needs: lower priority + prefer the slow cores.
JNIEXPORT void JNICALL Java_com_chukl_recorder_encode_NativeEnc_tuneThread(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    pid_t tid = (pid_t)syscall(SYS_gettid);
    setpriority(PRIO_PROCESS, (id_t)tid, 10);
    long n = sysconf(_SC_NPROCESSORS_CONF);
    if (n < 2 || n > 32) return;
    long f[32], mx = 0, mn = 1L << 40;
    for (long i = 0; i < n; i++) {
        char p[96]; snprintf(p, sizeof p, "/sys/devices/system/cpu/cpu%ld/cpufreq/cpuinfo_max_freq", i);
        FILE *fp = fopen(p, "r"); f[i] = 0;
        if (fp) { if (fscanf(fp, "%ld", &f[i]) != 1) f[i] = 0; fclose(fp); }
        if (f[i] > mx) mx = f[i];
        if (f[i] > 0 && f[i] < mn) mn = f[i];
    }
    if (mx <= 0 || mx == mn) return;
    cpu_set_t set; CPU_ZERO(&set); int cnt = 0;
    for (long i = 0; i < n; i++) if (f[i] > 0 && f[i] < mx) { CPU_SET((int)i, &set); cnt++; }
    if (cnt > 0) sched_setaffinity(tid, sizeof set, &set);
}
