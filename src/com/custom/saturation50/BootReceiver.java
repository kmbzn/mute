package com.custom.saturation50;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

import rikka.shizuku.Shizuku;

public class BootReceiver extends BroadcastReceiver {
    public static final int BOOT_JOB_ID = 5050;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            context.getSystemService(JobScheduler.class).schedule(
                new JobInfo.Builder(BOOT_JOB_ID, new ComponentName(context, SaturationJobService.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED)
                    .setExpedited(true)
                    .build());
        } else if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) {
            // Nothing to do: this started the new process, to which Shizuku hands its binder.
        } else if (Shizuku.pingBinder()) {
            // SIM/carrier change. If this broadcast just started the process, the binder
            // is not here yet; its arrival triggers the apply in SaturationApp instead.
            PendingResult result = goAsync();
            SaturationHelper.applyAsync(context.getApplicationContext(), ok -> result.finish());
        }
    }
}
