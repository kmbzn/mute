package com.custom.saturation50;

import java.lang.reflect.Method;

public final class ShellRunner {
    private static final int FOR_SYSTEM = 4;
    private static final int FORCE_NONE = 0;

    static boolean mute() throws Exception {
        Class<?> audioSystem = Class.forName("android.media.AudioSystem");
        Method setForceUse = audioSystem.getMethod("setForceUse", int.class, int.class);
        Method getForceUse = audioSystem.getMethod("getForceUse", int.class);
        int status = (Integer) setForceUse.invoke(null, FOR_SYSTEM, FORCE_NONE);
        int actual = (Integer) getForceUse.invoke(null, FOR_SYSTEM);
        System.out.println("setForceUse(4,0)=" + status + " getForceUse(4)=" + actual);
        return status == 0 && actual == FORCE_NONE;
    }

    public static void main(String[] args) {
        try {
            System.exit(mute() ? 0 : 1);
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(2);
        }
    }
}
