package com.custom.saturation50;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    public static final int BOOT_JOB_ID = 5050;

    @Override
    public void onReceive(Context context, Intent intent) {
        // After an app update there is nothing to do: this broadcast started the new process, to which
        // Shizuku hands its binder.
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        context.getSystemService(JobScheduler.class).schedule(
            new JobInfo.Builder(BOOT_JOB_ID, new ComponentName(context, SaturationJobService.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED)
                .setExpedited(true)
                .build());
    }
}
