package com.custom.saturation50;

import android.os.Binder;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;
import android.util.Log;

import java.lang.reflect.Method;

/**
 * Shell process that mutes again after the audio server restarts, which brings the forced shutter
 * sound back. AudioService reports the restart after it has restored its own state, so this sleeps
 * until then and never polls.
 */
public final class AudioWatcher {
    private static final String TAG = "Saturation50";
    private static final String DISPATCHER = "android.media.IAudioServerStateDispatcher";
    private static final int DISPATCH_STATE_CHANGE = IBinder.FIRST_CALL_TRANSACTION;

    private static final class Dispatcher extends Binder {
        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (code != DISPATCH_STATE_CHANGE) return super.onTransact(code, data, reply, flags);
            data.enforceInterface(DISPATCHER);
            if (data.readBoolean()) onAudioServerUp();
            return true;
        }
    }

    private static void onAudioServerUp() {
        try {
            boolean muted = ShellRunner.mute();
            Log.w(TAG, "Audio server restarted, muted again: " + muted);
            // Mute and saturation go together: do not keep one without the other.
            if (!muted) {
                Runtime.getRuntime().exec(new String[]{"cmd", "color_display", "set-saturation", "100"}).waitFor();
            }
        } catch (Throwable t) {
            Log.e(TAG, "Could not mute after audio server restart", t);
        }
    }

    public static void main(String[] args) {
        try {
            IBinder audio = (IBinder) Class.forName("android.os.ServiceManager")
                .getMethod("getService", String.class).invoke(null, "audio");
            Object service = Class.forName("android.media.IAudioService$Stub")
                .getMethod("asInterface", IBinder.class).invoke(null, audio);
            Object dispatcher = Class.forName(DISPATCHER + "$Stub")
                .getMethod("asInterface", IBinder.class).invoke(null, new Dispatcher());
            Method register = Class.forName("android.media.IAudioService")
                .getMethod("registerAudioServerStateDispatcher", Class.forName(DISPATCHER));
            // The system itself restarted: the app applies everything again and starts a new watcher.
            audio.linkToDeath(() -> System.exit(0), 0);
            register.invoke(service, dispatcher);
            Log.w(TAG, "Watching for audio server restarts");
            Looper.prepare();
            Looper.loop();
        } catch (Throwable t) {
            Log.e(TAG, "Audio watcher failed", t);
            System.exit(1);
        }
    }

    private AudioWatcher() {}
}
