package com.custom.saturation50;

import android.app.job.JobParameters;
import android.app.job.JobService;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import rikka.shizuku.Shizuku;

/**
 * BOOT_JOB runs once Wi-Fi is up after boot, APPROVAL_JOB when wireless debugging gets allowed on a new
 * Wi-Fi. Both start Shizuku and end when the settings are applied. If Wi-Fi drops or the system stops
 * BOOT_JOB first, it runs again on the next suitable Wi-Fi.
 */
public class SaturationJobService extends JobService {
    private final Map<Integer, Shizuku.OnBinderReceivedListener> listeners = new ConcurrentHashMap<>();

    @Override
    public boolean onStartJob(JobParameters params) {
        int id = params.getJobId();
        if (id == ShizukuStarter.APPROVAL_JOB_ID && !Shizuku.pingBinder() && !ShizukuStarter.isAdbWifiOn(this)) {
            ShizukuStarter.awaitApproval(this);
            return false;
        }
        Shizuku.OnBinderReceivedListener listener = () -> SaturationHelper.applyAsync(this, ok -> {
            if (removeListener(id)) jobFinished(params, !ok && id == BootReceiver.BOOT_JOB_ID);
        });
        listeners.put(id, listener);
        Shizuku.addBinderReceivedListenerSticky(listener);
        String network = String.valueOf(params.getNetwork());
        new Thread(() -> ShizukuStarter.start(this, network), "sat50-start").start();
        return true;
    }

    private boolean removeListener(int id) {
        Shizuku.OnBinderReceivedListener listener = listeners.remove(id);
        return listener != null && Shizuku.removeBinderReceivedListener(listener);
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        removeListener(params.getJobId());
        return params.getJobId() == BootReceiver.BOOT_JOB_ID;
    }

    @Override
    public void onNetworkChanged(JobParameters params) {
        // Losing the Wi-Fi stops the job; nothing to do for changes within the same connection.
    }
}
