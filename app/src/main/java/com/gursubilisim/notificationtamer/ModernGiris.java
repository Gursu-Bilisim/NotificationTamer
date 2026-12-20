package com.gursubilisim.notificationtamer;

import android.util.Log;

import java.lang.reflect.Executable;
import java.lang.reflect.Member;

import io.github.libxposed.api.XposedModule;

/**
 * libxposed API 101+ girişi (LSPosed 2.x, Vector 2.1 ve sonrası). Çerçeve bu sınıfı
 * META-INF/xposed/java_init.list'ten bulur; kapsam META-INF/xposed/scope.list'te "system"
 * (system_server). Kanca mantığı SistemKancasi'nda, iki girişte ortak.
 */
public class ModernGiris extends XposedModule {
    private static final String ETIKET = "NotificationTamer";

    @Override
    public void onSystemServerStarting(SystemServerStartingParam param) {
        SistemKancasi.kur(param.getClassLoader(), new Kanca.Kancaci() {
            @Override
            public void kancala(Member hedef, Kanca.Isleyici isleyici) {
                hook((Executable) hedef).intercept(zincir -> {
                    Object[] arg = zincir.getArgs().toArray();
                    Kanca.Cagri c = new Kanca.Cagri(zincir.getThisObject(), arg);
                    isleyici.once(c);
                    if (c.atla) return c.sonuc;
                    try {
                        c.sonuc = zincir.proceed(arg);
                    } catch (Throwable t) {
                        c.hata = t;
                    }
                    isleyici.sonra(c);
                    if (c.hata != null) throw c.hata;
                    return c.sonuc;
                });
            }

            @Override
            public void gunluk(String ileti) {
                log(Log.INFO, ETIKET, ileti);
            }

            @Override
            public String cerceve() {
                return getFrameworkName() + " " + getFrameworkVersion() + " (libxposed API "
                        + getApiVersion() + ")";
            }
        });
    }
}
