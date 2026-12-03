#include <jni.h>
#include <dlfcn.h>
#include <cstdint>
#include <mutex>
#include "audio_engine.h"

namespace {
void* g_library = nullptr;
std::mutex g_mutex;

template <typename T>
T symbol(const char* name) {
    return reinterpret_cast<T>(dlsym(g_library, name));
}

bool loadEngine() {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_library) return true;
    // The Gradle project dependency packages this shared library in the APK.
    g_library = dlopen("libmatrix_audio.so", RTLD_NOW | RTLD_LOCAL);
    return g_library != nullptr;
}

struct Api {
    decltype(&ae_engine_create) create;
    decltype(&ae_engine_destroy) destroy;
    decltype(&ae_engine_play_fd) playFd;
    decltype(&ae_engine_pause) pause;
    decltype(&ae_engine_resume) resume;
    decltype(&ae_engine_stop) stop;
    decltype(&ae_engine_state) state;
    decltype(&ae_engine_duration_ms) duration;
    decltype(&ae_engine_position_ms) position;
};

bool getApi(Api& a) {
    if (!loadEngine()) return false;
    a.create = symbol<decltype(a.create)>("ae_engine_create");
    a.destroy = symbol<decltype(a.destroy)>("ae_engine_destroy");
    a.playFd = symbol<decltype(a.playFd)>("ae_engine_play_fd");
    a.pause = symbol<decltype(a.pause)>("ae_engine_pause");
    a.resume = symbol<decltype(a.resume)>("ae_engine_resume");
    a.stop = symbol<decltype(a.stop)>("ae_engine_stop");
    a.state = symbol<decltype(a.state)>("ae_engine_state");
    a.duration = symbol<decltype(a.duration)>("ae_engine_duration_ms");
    a.position = symbol<decltype(a.position)>("ae_engine_position_ms");
    return a.create && a.destroy && a.playFd && a.pause && a.resume &&
           a.stop && a.state && a.duration && a.position;
}
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_ourplayer_audio_AudioEngineController_nativeCreate(JNIEnv*, jobject) {
    Api a{};
    if (!getApi(a)) return 0;
    return reinterpret_cast<jlong>(a.create());
}

extern "C" JNIEXPORT void JNICALL
Java_com_ourplayer_audio_AudioEngineController_nativeDestroy(JNIEnv*, jobject, jlong handle) {
    Api a{};
    if (!handle || !getApi(a)) return;
    a.destroy(reinterpret_cast<ae_engine*>(handle));
}

extern "C" JNIEXPORT jint JNICALL
Java_com_ourplayer_audio_AudioEngineController_nativePlayFd(
        JNIEnv*, jobject, jlong handle, jint fd, jlong offset, jlong length) {
    Api a{};
    if (!handle || !getApi(a)) return AE_ERR_STATE;
    return static_cast<jint>(a.playFd(reinterpret_cast<ae_engine*>(handle),
                                      fd, offset, length));
}

extern "C" JNIEXPORT jint JNICALL
Java_com_ourplayer_audio_AudioEngineController_nativePause(JNIEnv*, jobject, jlong handle) {
    Api a{};
    return handle && getApi(a) ? static_cast<jint>(a.pause(reinterpret_cast<ae_engine*>(handle))) : AE_ERR_STATE;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_ourplayer_audio_AudioEngineController_nativeResume(JNIEnv*, jobject, jlong handle) {
    Api a{};
    return handle && getApi(a) ? static_cast<jint>(a.resume(reinterpret_cast<ae_engine*>(handle))) : AE_ERR_STATE;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_ourplayer_audio_AudioEngineController_nativeStop(JNIEnv*, jobject, jlong handle) {
    Api a{};
    return handle && getApi(a) ? static_cast<jint>(a.stop(reinterpret_cast<ae_engine*>(handle))) : AE_ERR_STATE;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_ourplayer_audio_AudioEngineController_nativeState(JNIEnv*, jobject, jlong handle) {
    Api a{};
    return handle && getApi(a) ? static_cast<jint>(a.state(reinterpret_cast<ae_engine*>(handle))) : AE_STATE_IDLE;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_ourplayer_audio_AudioEngineController_nativeSetMaxxBass(
        JNIEnv*, jobject, jlong handle, jfloat crossover, jfloat originalDb,
        jfloat harmonicsDb, jfloat decayDb, jfloat ratio, jfloat responseMs,
        jint hpfMode, jfloat protectHz, jfloat outputDb, jboolean enabled) {
    Api a{};
    if (!handle || !getApi(a)) return AE_ERR_STATE;
    using SetFx = ae_result (*)(ae_engine*, const ae_maxxbass_params*);
    auto setFx = symbol<SetFx>("ae_engine_set_maxxbass");
    if (!setFx) return AE_ERR_UNSUPPORTED;
    ae_maxxbass_params p{};
    p.crossover_hz = crossover; p.original_db = originalDb;
    p.harmonics_db = harmonicsDb; p.decay_db = decayDb;
    p.ratio = ratio; p.response_ms = responseMs;
    p.harmonics_hpf_mode = hpfMode; p.sub_protect_hz = protectHz;
    p.output_db = outputDb; p.enabled = enabled ? 1 : 0;
    return static_cast<jint>(setFx(reinterpret_cast<ae_engine*>(handle), &p));
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_ourplayer_audio_AudioEngineController_nativeDuration(JNIEnv*, jobject, jlong handle) {
    Api a{};
    return handle && getApi(a) ? static_cast<jlong>(a.duration(reinterpret_cast<ae_engine*>(handle))) : -1;
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_ourplayer_audio_AudioEngineController_nativePosition(JNIEnv*, jobject, jlong handle) {
    Api a{};
    return handle && getApi(a) ? static_cast<jlong>(a.position(reinterpret_cast<ae_engine*>(handle))) : 0;
}
