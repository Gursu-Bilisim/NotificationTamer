package de.robv.android.xposed.callbacks;

/** Derleme amaçlı taslak; gerçeğini çerçeve sağlar. */
public abstract class XC_LoadPackage {
    public static final class LoadPackageParam {
        public String packageName;
        public String processName;
        public ClassLoader classLoader;
        public boolean isFirstApplication;
    }
}
