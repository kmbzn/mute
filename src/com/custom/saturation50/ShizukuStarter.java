package com.custom.saturation50;

import android.app.KeyguardManager;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.Settings;
import android.util.Log;

import rikka.shizuku.Shizuku;

/**
 * Gets Shizuku running over wireless debugging. Its start then triggers the apply (SaturationApp).
 *
 * On a Wi-Fi network the user has not approved, the system answers "on" by setting the value back to
 * off and showing its prompt; approving sets it to on. APPROVAL_JOB is woken by exactly that change.
 */
final class ShizukuStarter {
    enum Reason { WIFI, APPROVED, UNLOCK }

    static final int APPROVAL_JOB_ID = 5052;
    static final String SHIZUKU = "moe.shizuku.privileged.api";

    private static final String TAG = "Saturation50";
    private static final String PREFS = "shizuku";
    private static final String KEY_TOKEN = "token";
    private static final String KEY_ANNOUNCED_BOOT = "announced_boot";
    private static final String KEY_ASKED_NETWORK = "asked_network";
    // Not a wait for readiness: the system must see each change before the next, or it ignores both.
    private static final long TOGGLE_GAP_MS = 600L;

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static void saveToken(Context ctx, String token) {
        prefs(ctx).edit().putString(KEY_TOKEN, token).commit();
    }

    static boolean isAdbWifiOn(Context ctx) {
        return Settings.Global.getInt(ctx.getContentResolver(), SaturationHelper.ADB_WIFI, 0) != 0;
    }

    private static boolean isLocked(Context ctx) {
        return ctx.getSystemService(KeyguardManager.class).isKeyguardLocked();
    }

    /** Sets the value and reports whether the system kept it. */
    private static boolean setAdbWifi(Context ctx, boolean on) throws InterruptedException {
        Settings.Global.putInt(ctx.getContentResolver(), SaturationHelper.ADB_WIFI, on ? 1 : 0);
        Thread.sleep(TOGGLE_GAP_MS);
        return isAdbWifiOn(ctx) == on;
    }

    /**
     * @param network identifies the current Wi-Fi connection. When the job runs again on the same one
     *                it asks again if the phone is in use (an unlock may have been missed while the
     *                system had the job stopped); if locked, the coming unlock asks instead.
     */
    static synchronized void start(Context ctx, Reason reason, String network) {
        try {
            if (Shizuku.pingBinder()) return;
            int boot = Settings.Global.getInt(ctx.getContentResolver(), Settings.Global.BOOT_COUNT, 0);
            String connection = boot + ":" + network;

            if (!isAdbWifiOn(ctx)) {
                if (reason != Reason.UNLOCK && isLocked(ctx) && connection.equals(prefs(ctx).getString(KEY_ASKED_NETWORK, null))) {
                    awaitApproval(ctx);
                    return;
                }
                if (!setAdbWifi(ctx, true)) {
                    prefs(ctx).edit().putString(KEY_ASKED_NETWORK, connection).commit();
                    awaitApproval(ctx);
                    return;
                }
            }

            // Allowed, so the pending wake-up for that is not needed (unless this is it).
            if (reason != Reason.APPROVED) {
                ctx.getSystemService(JobScheduler.class).cancel(APPROVAL_JOB_ID);
            }

            // Enabling wireless debugging for the first time after a boot also starts mdnsd, and that
            // first port announcement gets lost: Shizuku would search forever. Announce it again.
            if (prefs(ctx).getInt(KEY_ANNOUNCED_BOOT, -1) != boot) {
                if (Shizuku.pingBinder()) return;
                prefs(ctx).edit().putInt(KEY_ANNOUNCED_BOOT, boot).commit();
                setAdbWifi(ctx, false);
                // Shizuku may have started meanwhile; do not leave wireless debugging on behind it.
                if (Shizuku.pingBinder()) return;
                if (reason == Reason.WIFI) {
                    // It was accepted without a prompt just now, so it will be again: no need to check.
                    Settings.Global.putInt(ctx.getContentResolver(), SaturationHelper.ADB_WIFI, 1);
                } else if (!setAdbWifi(ctx, true)) {
                    // Approved without "always allow": the system asks once more.
                    awaitApproval(ctx);
                    return;
                }
            }
            if (!Shizuku.pingBinder()) sendStart(ctx);
        } catch (Throwable t) {
            Log.e(TAG, "Could not start Shizuku", t);
        }
    }

    /** Shizuku's own boot start can be far back in the boot broadcast queue; this one is not. */
    private static void sendStart(Context ctx) {
        String token = prefs(ctx).getString(KEY_TOKEN, null);
        if (token == null) {
            Log.w(TAG, "No Shizuku token; waiting for its own start");
            return;
        }
        ctx.sendBroadcast(new Intent(SHIZUKU + ".START")
            .setPackage(SHIZUKU)
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            .putExtra("auth", token));
        Log.w(TAG, "Asked Shizuku to start");
    }

    static void awaitApproval(Context ctx) {
        Uri uri = Settings.Global.getUriFor(SaturationHelper.ADB_WIFI);
        ctx.getSystemService(JobScheduler.class).schedule(
            new JobInfo.Builder(APPROVAL_JOB_ID, new ComponentName(ctx, SaturationJobService.class))
                .addTriggerContentUri(new JobInfo.TriggerContentUri(uri, 0))
                .setTriggerContentUpdateDelay(0)
                .setTriggerContentMaxDelay(0)
                .build());
        Log.w(TAG, "Waiting for wireless debugging to be allowed on this Wi-Fi");
    }

    private ShizukuStarter() {}
}
