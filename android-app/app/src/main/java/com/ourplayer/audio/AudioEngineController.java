package com.ourplayer.audio;

public final class AudioEngineController {
    static {
        System.loadLibrary("matrix_audio");
        System.loadLibrary("player_jni");
    }

    private long handle;

    public synchronized boolean create() {
        if (handle != 0) return true;
        handle = nativeCreate();
        return handle != 0;
    }

    public synchronized int playFd(int fd, long offset, long length) {
        if (!create()) return 6;
        return nativePlayFd(handle, fd, offset, length);
    }

    public synchronized int pause() { return handle == 0 ? 6 : nativePause(handle); }
    public synchronized int resume() { return handle == 0 ? 6 : nativeResume(handle); }
    public synchronized int stop() { return handle == 0 ? 6 : nativeStop(handle); }
    public synchronized int setMaxxBass(float crossover, float originalDb, float harmonicsDb,
            float decayDb, float ratio, float responseMs, int hpfMode,
            float protectHz, float outputDb, boolean enabled) {
        return handle == 0 ? 6 : nativeSetMaxxBass(handle, crossover, originalDb,
                harmonicsDb, decayDb, ratio, responseMs, hpfMode, protectHz, outputDb, enabled);
    }
    public synchronized int state() { return handle == 0 ? 0 : nativeState(handle); }
    public synchronized long duration() { return handle == 0 ? -1 : nativeDuration(handle); }
    public synchronized long position() { return handle == 0 ? 0 : nativePosition(handle); }

    public synchronized void release() {
        if (handle != 0) {
            nativeStop(handle);
            nativeDestroy(handle);
            handle = 0;
        }
    }

    private native long nativeCreate();
    private native void nativeDestroy(long handle);
    private native int nativePlayFd(long handle, int fd, long offset, long length);
    private native int nativePause(long handle);
    private native int nativeResume(long handle);
    private native int nativeStop(long handle);
    private native int nativeSetMaxxBass(long handle, float crossover, float originalDb,
            float harmonicsDb, float decayDb, float ratio, float responseMs,
            int hpfMode, float protectHz, float outputDb, boolean enabled);
    private native int nativeState(long handle);
    private native long nativeDuration(long handle);
    private native long nativePosition(long handle);
}
