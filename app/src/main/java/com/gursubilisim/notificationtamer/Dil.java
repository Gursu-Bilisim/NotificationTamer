package com.gursubilisim.notificationtamer;

import android.app.Activity;
import android.app.LocaleManager;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;

import java.util.Locale;

/**
 * Uygulama içi dil seçimi.
 *
 * Android 13 ve sonrasında seçim sistemin uygulama dili ayarına yazılır (LocaleManager); aynı seçim
 * Ayarlar > Uygulamalar > Notification Tamer > Dil bölümünde de görünür ve etkinlik yeniden kurulur.
 * Daha eski sürümlerde seçim uygulamanın ayarlarında saklanır ve her etkinlik açılırken
 * attachBaseContext ile uygulanır. null: sistem dili.
 */
final class Dil {
    private Dil() {}

    private static final String AYARLAR = "dil";
    private static final String ANAHTAR = "etiket";

    static String secili(Context c) {
        if (Build.VERSION.SDK_INT >= 33) {
            LocaleList l = c.getSystemService(LocaleManager.class).getApplicationLocales();
            return l.isEmpty() ? null : l.get(0).toLanguageTag();
        }
        return c.getSharedPreferences(AYARLAR, Context.MODE_PRIVATE).getString(ANAHTAR, null);
    }

    static void sec(Activity e, String etiket) {
        if (Build.VERSION.SDK_INT >= 33) {
            e.getSystemService(LocaleManager.class).setApplicationLocales(etiket == null
                    ? LocaleList.getEmptyLocaleList() : LocaleList.forLanguageTags(etiket));
            return;
        }
        e.getSharedPreferences(AYARLAR, Context.MODE_PRIVATE).edit().putString(ANAHTAR, etiket).apply();
        e.recreate();
    }

    /** Android 12 ve öncesinde seçili dili bağlama uygular; sonrasında sistem yapar. */
    static Context uygula(Context taban) {
        if (Build.VERSION.SDK_INT >= 33) return taban;
        String etiket = taban.getSharedPreferences(AYARLAR, Context.MODE_PRIVATE)
                .getString(ANAHTAR, null);
        if (etiket == null) return taban;
        Locale yerel = Locale.forLanguageTag(etiket);
        Locale.setDefault(yerel);
        Configuration c = new Configuration(taban.getResources().getConfiguration());
        c.setLocale(yerel);
        return taban.createConfigurationContext(c);
    }

    /** Dilin kendi dilindeki adı, ilk harfi büyük: "Türkçe", "English", "Deutsch". */
    static String ad(String etiket) {
        Locale l = Locale.forLanguageTag(etiket);
        String ad = l.getDisplayName(l);
        return ad.isEmpty() ? etiket : ad.substring(0, 1).toUpperCase(l) + ad.substring(1);
    }
}
