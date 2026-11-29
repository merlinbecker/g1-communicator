// JNI-Brücke zu liblc3: ein Decoder je Aufnahme, Frame für Frame, mit Packet Loss Concealment.
// Aufbau angelehnt an EvenDemoApp (android/app/src/main/cpp/liblc3.cpp), eigener Code (MIT).
#include <jni.h>
#include <stdlib.h>
#include <string.h>
#include "lc3.h"

typedef struct {
    int dt_us;
    int sr_hz;
    int samples;
    lc3_decoder_t decoder;
    void *mem;
} g1_decoder;

JNIEXPORT jlong JNICALL
Java_de_pocketconcierge_g1_audio_Lc3Native_create(JNIEnv *env, jclass clazz, jint dt_us, jint sr_hz) {
    (void) env; (void) clazz;
    unsigned size = lc3_decoder_size(dt_us, sr_hz);
    int samples = lc3_frame_samples(dt_us, sr_hz);
    if (size == 0 || samples <= 0) return 0;
    g1_decoder *d = (g1_decoder *) calloc(1, sizeof(g1_decoder));
    if (!d) return 0;
    d->mem = malloc(size);
    if (!d->mem) { free(d); return 0; }
    d->dt_us = dt_us;
    d->sr_hz = sr_hz;
    d->samples = samples;
    d->decoder = lc3_setup_decoder(dt_us, sr_hz, 0, d->mem);
    if (!d->decoder) { free(d->mem); free(d); return 0; }
    return (jlong) (intptr_t) d;
}

JNIEXPORT jint JNICALL
Java_de_pocketconcierge_g1_audio_Lc3Native_samplesPerFrame(JNIEnv *env, jclass clazz, jlong handle) {
    (void) env; (void) clazz;
    g1_decoder *d = (g1_decoder *) (intptr_t) handle;
    return d ? d->samples : 0;
}

// frame == null: verlorener Frame, liblc3 füllt ihn per PLC. Rückgabe: 0 ok, 1 PLC, < 0 Fehler.
JNIEXPORT jint JNICALL
Java_de_pocketconcierge_g1_audio_Lc3Native_decode(JNIEnv *env, jclass clazz, jlong handle,
                                                  jbyteArray frame, jshortArray out) {
    (void) clazz;
    g1_decoder *d = (g1_decoder *) (intptr_t) handle;
    if (!d || !out || (*env)->GetArrayLength(env, out) < d->samples) return -10;
    jshort *pcm = (*env)->GetShortArrayElements(env, out, NULL);
    int ret;
    if (frame) {
        jsize len = (*env)->GetArrayLength(env, frame);
        jbyte *bytes = (*env)->GetByteArrayElements(env, frame, NULL);
        ret = lc3_decode(d->decoder, bytes, len, LC3_PCM_FORMAT_S16, pcm, 1);
        (*env)->ReleaseByteArrayElements(env, frame, bytes, JNI_ABORT);
    } else {
        ret = lc3_decode(d->decoder, NULL, 0, LC3_PCM_FORMAT_S16, pcm, 1);
    }
    (*env)->ReleaseShortArrayElements(env, out, pcm, 0);
    return ret;
}

JNIEXPORT void JNICALL
Java_de_pocketconcierge_g1_audio_Lc3Native_free(JNIEnv *env, jclass clazz, jlong handle) {
    (void) env; (void) clazz;
    g1_decoder *d = (g1_decoder *) (intptr_t) handle;
    if (!d) return;
    free(d->mem);
    free(d);
}
