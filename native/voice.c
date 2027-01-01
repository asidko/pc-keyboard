// PC Keyboard. GPL v3, see LICENSE. Between Voice.java and the library tinyasr (native/tinyasr, Apache License 2.0).
#define _GNU_SOURCE
#include <jni.h>
#include <sched.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "tinyasr/include/tinyasr.h"

#define NATIVE(type, name) JNIEXPORT type JNICALL Java_org_pckeyboard_ime_Voice_##name

// The fast cores, as tinyasr.h advises: mixing them with slow ones is slower than the fast ones alone.
static int pin_to_big_cores(void) {
    int cap[CPU_SETSIZE], n = 0, max = 0, big = 0;
    for (; n < CPU_SETSIZE; n++) {
        char path[64];
        snprintf(path, sizeof path, "/sys/devices/system/cpu/cpu%d/cpu_capacity", n);
        FILE *f = fopen(path, "r");
        if (!f) break;
        if (fscanf(f, "%d", &cap[n]) != 1) cap[n] = 0;
        fclose(f);
        if (cap[n] > max) max = cap[n];
    }
    cpu_set_t set;
    CPU_ZERO(&set);
    for (int i = 0; i < n; i++) if (max > 0 && cap[i] * 10 >= max * 9) { CPU_SET(i, &set); big++; }
    if (big > 0) sched_setaffinity(0, sizeof set, &set);
    return big;
}

static void fail(JNIEnv *env, const char *why) {
    (*env)->ThrowNew(env, (*env)->FindClass(env, "java/io/IOException"), why);
}

// As bytes: NewStringUTF wants a UTF-8 of its own.
static jbyteArray bytes(JNIEnv *env, const char *text) {
    jsize n = text ? (jsize) strlen(text) : 0;
    jbyteArray out = (*env)->NewByteArray(env, n);
    if (out && n) (*env)->SetByteArrayRegion(env, out, 0, n, (const jbyte *) text);
    return out;
}

NATIVE(jint, version)(JNIEnv *env, jclass c) { return (jint) tinyasr_version(); }

// On the thread that makes all the other calls, too.
NATIVE(jlong, load)(JNIEnv *env, jclass c, jstring model, jstring vad) {
    char err[512] = "";
    const char *a = (*env)->GetStringUTFChars(env, model, NULL), *b = (*env)->GetStringUTFChars(env, vad, NULL);
    tinyasr_models *m = a && b ? tinyasr_load_file(a, b, err, sizeof err) : NULL;
    if (a) (*env)->ReleaseStringUTFChars(env, model, a);
    if (b) (*env)->ReleaseStringUTFChars(env, vad, b);
    if (!m) { fail(env, err); return 0; }
    int big = pin_to_big_cores();
    tinyasr_set_threads(m, big > 0 ? (big < 4 ? big : 4) : 1);
    return (jlong) (intptr_t) m;
}

NATIVE(void, unload)(JNIEnv *env, jclass c, jlong m) { tinyasr_free((tinyasr_models *) (intptr_t) m); }

NATIVE(jlong, begin)(JNIEnv *env, jclass c, jlong m, jstring language) {
    char err[512] = "";
    const char *l = (*env)->GetStringUTFChars(env, language, NULL);
    tinyasr_session *s = l ? tinyasr_session_new((tinyasr_models *) (intptr_t) m, l, NULL, 0, 0, err, sizeof err) : NULL;
    if (l) (*env)->ReleaseStringUTFChars(env, language, l);
    if (!s) fail(env, err);
    return (jlong) (intptr_t) s;
}

NATIVE(jbyteArray, push)(JNIEnv *env, jclass c, jlong s, jfloatArray pcm, jint n) {
    if (n < 0 || n > (*env)->GetArrayLength(env, pcm)) return bytes(env, NULL);
    jfloat *data = (*env)->GetFloatArrayElements(env, pcm, NULL);
    if (!data) return NULL;
    const char *events = tinyasr_session_push((tinyasr_session *) (intptr_t) s, data, (size_t) n);
    (*env)->ReleaseFloatArrayElements(env, pcm, data, JNI_ABORT);
    return bytes(env, events);
}

NATIVE(jbyteArray, finish)(JNIEnv *env, jclass c, jlong s) { return bytes(env, tinyasr_session_finish((tinyasr_session *) (intptr_t) s)); }

NATIVE(void, end)(JNIEnv *env, jclass c, jlong s) { tinyasr_session_free((tinyasr_session *) (intptr_t) s); }
