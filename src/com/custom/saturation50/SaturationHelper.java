package com.custom.saturation50;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import moe.shizuku.server.IRemoteProcess;
import moe.shizuku.server.IShizukuService;
import rikka.shizuku.Shizuku;

public final class SaturationHelper {
    static final String ADB_WIFI = "adb_wifi_enabled";
    private static final String TAG = "Saturation50";

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final List<Consumer<Boolean>> WAITING = new ArrayList<>();
    private static boolean queued = false;

    // Saturation goes last and only after every mute step succeeded, so 50% on screen means the mute
    // was applied. If any step fails, saturation returns to 100.
    private static final String APPLY_SCRIPT =
        "{ appops set com.motorola.camera3 PLAY_AUDIO ignore"
        + " && appops set com.android.systemui PLAY_AUDIO ignore"
        + " && app_process -Djava.class.path=\"$0\" / com.custom.saturation50.ShellRunner"
        + " && cmd color_display set-saturation 50; }"
        + " || { cmd color_display set-saturation 100; exit 1; }; "
        // Detached, because Shizuku kills the processes of an app when that app's process ends.
        // The pattern is anchored so that it matches old watchers, even starting ones, but not this shell.
        + "pkill -f '^(setsid )?(app_process .*)?sat50_watch'; "
        + "setsid app_process -Djava.class.path=\"$0\" / --nice-name=sat50_watch"
        + " com.custom.saturation50.AudioWatcher </dev/null >/dev/null 2>&1 & exit 0";

    private static int run(IShizukuService service, String... cmd) throws Exception {
        IRemoteProcess proc = service.newProcess(cmd, null, null);
        try {
            return proc.waitFor();
        } finally {
            proc.destroy();
        }
    }

    /** The waiter is told the result of the next apply that finishes, on the main thread. */
    static void addWaiter(Consumer<Boolean> waiter) {
        synchronized (WAITING) {
            WAITING.add(waiter);
        }
    }

    static void removeWaiter(Consumer<Boolean> waiter) {
        synchronized (WAITING) {
            WAITING.remove(waiter);
        }
    }

    /** Applies everything in the background; requests made before it starts share one run. */
    public static void applyAsync(Context ctx, Consumer<Boolean> done) {
        synchronized (WAITING) {
            if (done != null) WAITING.add(done);
            if (queued) return;
            queued = true;
        }
        Context app = ctx.getApplicationContext();
        EXECUTOR.execute(() -> {
            synchronized (WAITING) {
                queued = false;
            }
            boolean ok = applyAll(app);
            if (ok) disableAdbWifi(app);
            List<Consumer<Boolean>> callbacks;
            synchronized (WAITING) {
                callbacks = new ArrayList<>(WAITING);
                WAITING.clear();
            }
            Handler main = new Handler(Looper.getMainLooper());
            for (Consumer<Boolean> callback : callbacks) main.post(() -> callback.accept(ok));
        });
    }

    private static void disableAdbWifi(Context ctx) {
        try {
            if (Settings.Global.getInt(ctx.getContentResolver(), ADB_WIFI, 0) != 0) {
                Settings.Global.putInt(ctx.getContentResolver(), ADB_WIFI, 0);
            }
            Log.w(TAG, "Wireless debugging off");
        } catch (Throwable t) {
            Log.e(TAG, "Could not turn off wireless debugging", t);
        }
    }

    /** Applies mute and saturation as one unit. Returns true only if both were applied. */
    private static boolean applyAll(Context ctx) {
        try {
            if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
            IBinder binder = Shizuku.getBinder();
            if (binder == null) return false;
            IShizukuService service = IShizukuService.Stub.asInterface(binder);

            int code = run(service, "sh", "-c", APPLY_SCRIPT, ctx.getApplicationInfo().sourceDir);
            Log.w(TAG, "mute + saturation 50 exit=" + code);
            return code == 0;
        } catch (Throwable t) {
            Log.e(TAG, "Failed to apply settings", t);
            return false;
        }
    }
}
