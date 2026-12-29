/* Correct replacement for sun.awt.CGraphicsDevice.nativeGetScaleFactor(int).
 *
 * SPSS 26's Java 8 finds the NSScreen by comparing the display ID with
 * [NSScreenNumber pointerValue]. Current macOS no longer returns the ID there, so nothing
 * matches and Java always reports 1.0. Here the scale comes straight from CoreGraphics.
 */
#include <CoreGraphics/CoreGraphics.h>

/* The few JNI pieces needed, so no JDK headers are required to build. The slot numbers are
 * fixed by the JNI specification. */
typedef unsigned char jboolean; typedef int jint; typedef double jdouble;
typedef void *jclass;
typedef const void *const *JNIEnv;
typedef struct { const char *name, *signature; void *fn; } JNINativeMethod;
enum { SLOT_ExceptionClear = 17, SLOT_RegisterNatives = 215 };

static jdouble scale_factor(JNIEnv *env, jclass cls, jint display) {
    (void)env; (void)cls;
    jdouble scale = 1.0;
    CGDisplayModeRef mode = CGDisplayCopyDisplayMode((CGDirectDisplayID)display);
    if (mode) {
        size_t points = CGDisplayModeGetWidth(mode), pixels = CGDisplayModeGetPixelWidth(mode);
        if (points > 0 && pixels >= 2 * points) scale = 2.0;  /* Java 8 handles whole numbers only */
        CGDisplayModeRelease(mode);
    }
    return scale;
}

__attribute__((visibility("default"))) jboolean Java_spsshidpi_Agent_installScale(JNIEnv *env, jclass cls, jclass device) {
    (void)cls;
    JNINativeMethod m = {"nativeGetScaleFactor", "(I)D", (void *)scale_factor};
    jint (*registerNatives)(JNIEnv *, jclass, const JNINativeMethod *, jint) = (*env)[SLOT_RegisterNatives];
    void (*exceptionClear)(JNIEnv *) = (*env)[SLOT_ExceptionClear];
    if (registerNatives(env, device, &m, 1) != 0) { exceptionClear(env); return 0; }
    return 1;
}
