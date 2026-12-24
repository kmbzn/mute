package com.custom.saturation50;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Stores Shizuku's automation token. Only adb shell can send this (see the manifest permission). */
public class TokenReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String token = intent.getStringExtra("token");
        if (token == null || token.isEmpty()) return;
        ShizukuStarter.saveToken(context, token);
        setResultCode(1);
    }
}
