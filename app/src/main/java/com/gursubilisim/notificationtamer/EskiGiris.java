package com.gursubilisim.notificationtamer;

import java.lang.reflect.Member;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Eski Xposed API'si (82) girişi: libxposed'i bilmeyen çerçeveler (LSPosed 1.9.2, Vector 2.0 ve
 * öncesi) için. Çerçeve bu sınıfı assets/xposed_init'ten bulur; kapsam "android" (Sistem
 * Çerçevesi). Yeni çerçeveler java_init.list varken bu girişi kullanmaz; ikisi birden yüklenirse
 * SistemKancasi.kur ikincisini atlar.
 */
public class EskiGiris implements IXposedHookLoadPackage {

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"android".equals(lpparam.packageName)) return;
        SistemKancasi.kur(lpparam.classLoader, new Kanca.Kancaci() {
            @Override
            public void kancala(Member hedef, Kanca.Isleyici isleyici) {
                XposedBridge.hookMethod(hedef, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        Kanca.Cagri c = new Kanca.Cagri(param.thisObject, param.args);
                        isleyici.once(c);
                        if (c.atla) param.setResult(c.sonuc);
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        Kanca.Cagri c = new Kanca.Cagri(param.thisObject, param.args);
                        c.sonuc = param.getResult();
                        c.hata = param.getThrowable();
                        isleyici.sonra(c);
                        if (c.sonucDegisti) param.setResult(c.sonuc);
                    }
                });
            }

            @Override
            public void gunluk(String ileti) {
                XposedBridge.log("NotificationTamer: " + ileti);
            }

            @Override
            public String cerceve() {
                return "Xposed API " + XposedBridge.getXposedVersion() + " (legacy)";
            }
        });
    }
}
