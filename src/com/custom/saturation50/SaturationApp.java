package com.custom.saturation50;

import android.app.Application;
import android.content.res.Configuration;

import rikka.shizuku.Shizuku;

/**
 * Shizuku's server starts this process and hands over its binder as soon as it comes up, so
 * "Shizuku started" is itself the trigger: nothing here waits or polls.
 */
public class SaturationApp extends Application {
    private int mcc;

    @Override
    public void onCreate() {
        super.onCreate();
        mcc = getResources().getConfiguration().mcc;
        Shizuku.addBinderReceivedListenerSticky(() -> SaturationHelper.applyAsync(this, null));
    }

    @Override
    public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        // A SIM country change is what makes AudioService force the shutter sound again.
        if (config.mcc != mcc) {
            mcc = config.mcc;
            if (Shizuku.pingBinder()) SaturationHelper.applyAsync(this, null);
        }
    }
}
