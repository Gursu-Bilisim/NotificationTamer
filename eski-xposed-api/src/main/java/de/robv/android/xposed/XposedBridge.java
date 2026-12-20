package de.robv.android.xposed;

import java.lang.reflect.Member;

/** Derleme amaçlı taslak; gerçeğini çerçeve sağlar. */
public final class XposedBridge {
    private XposedBridge() {
    }

    public static int getXposedVersion() {
        throw new UnsupportedOperationException();
    }

    public static void log(String text) {
        throw new UnsupportedOperationException();
    }

    public static XC_MethodHook.Unhook hookMethod(Member hookMethod, XC_MethodHook callback) {
        throw new UnsupportedOperationException();
    }
}
