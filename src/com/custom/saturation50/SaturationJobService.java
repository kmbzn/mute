package com.custom.saturation50;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import rikka.shizuku.Shizuku;

/**
 * BOOT_JOB runs once Wi-Fi is up after boot, APPROVAL_JOB when wireless debugging gets allowed on a new
 * Wi-Fi. Both start Shizuku and end when the settings are applied. If Wi-Fi drops or the system stops
 * BOOT_JOB first, it runs again on the next suitable Wi-Fi.
 *
 * While BOOT_JOB is unfinished, every unlock tries again. That repeats the system's "allow wireless
 * debugging" prompt if it was missed or declined. All callbacks run on the main thread.
 */
public class SaturationJobService extends JobService {
    private final Map<Integer, Consumer<Boolean>> waiters = new HashMap<>();
    private BroadcastReceiver unlockReceiver;

    @Override
    public boolean onStartJob(JobParameters params) {
        int id = params.getJobId();
        boolean approval = id == ShizukuStarter.APPROVAL_JOB_ID;
        if (approval && !Shizuku.pingBinder() && !ShizukuStarter.isAdbWifiOn(this)) {
            ShizukuStarter.awaitApproval(this);
            return false;
        }

        Consumer<Boolean> waiter = ok -> {
            if (cleanUp(id)) jobFinished(params, !ok && !approval);
        };
        waiters.put(id, waiter);
        SaturationHelper.addWaiter(waiter);
        if (Shizuku.pingBinder()) {
            SaturationHelper.applyAsync(this, null);
            return true;
        }

        String network = String.valueOf(params.getNetwork());
        if (!approval) {
            unlockReceiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    startShizuku(ShizukuStarter.Reason.UNLOCK, network);
                }
            };
            registerReceiver(unlockReceiver, new IntentFilter(Intent.ACTION_USER_PRESENT));
        }
        startShizuku(approval ? ShizukuStarter.Reason.APPROVED : ShizukuStarter.Reason.WIFI, network);
        return true;
    }

    private void startShizuku(ShizukuStarter.Reason reason, String network) {
        Context app = getApplicationContext();
        new Thread(() -> ShizukuStarter.start(app, reason, network), "sat50-start").start();
    }

    private boolean cleanUp(int id) {
        Consumer<Boolean> waiter = waiters.remove(id);
        if (waiter == null) return false;
        SaturationHelper.removeWaiter(waiter);
        if (id == BootReceiver.BOOT_JOB_ID && unlockReceiver != null) {
            unregisterReceiver(unlockReceiver);
            unlockReceiver = null;
        }
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        cleanUp(params.getJobId());
        return params.getJobId() == BootReceiver.BOOT_JOB_ID;
    }

    @Override
    public void onNetworkChanged(JobParameters params) {
        // Losing the Wi-Fi stops the job; nothing to do for changes within the same connection.
    }
}
