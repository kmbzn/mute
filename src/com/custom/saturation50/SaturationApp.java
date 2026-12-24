package com.custom.saturation50;

import android.app.Application;

import rikka.shizuku.Shizuku;

/**
 * Shizuku's server starts this process and hands over its binder as soon as it comes up, so
 * "Shizuku started" is itself the trigger: nothing here waits or polls.
 */
public class SaturationApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Shizuku.addBinderReceivedListenerSticky(() -> SaturationHelper.applyAsync(this, null));
    }
}
