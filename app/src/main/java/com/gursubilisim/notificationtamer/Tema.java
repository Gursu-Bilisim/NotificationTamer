package com.gursubilisim.notificationtamer;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

/**
 * Uygulamanın renkleri.
 *
 * Görünüm (açık/koyu): sistemi izle, her zaman açık ya da her zaman koyu.
 * Renk kaynağı:
 *   Sistem: Android 12 ve sonrasında duvar kâğıdından türeyen Material You paleti
 *           (system_accent1, system_neutral1/2). Daha eski sürümlerde sabit yedek palet.
 *   Özel:   kullanıcının seçtiği iki palet, biri koyu görünüm, biri açık görünüm için.
 *           İlk kurulumda kaynak budur: sistem paleti, arka plan #4F88A3 ile (iki görünümde de),
 *           böylece kartlar arka plandan ayrışır.
 * Arka planın üstündeki yazılar (başlık, sekmeler, arama, açılır listeler) karşıtlık
 * yetmiyorsa metin rengi yerine beyaz ya da koyu gri ile yazılır; kartların içi metin rengindedir.
 * Her palette dört rol var: vurgu, arka plan, kart ve metin. İkincil metin, metin renginin
 * saydamlığıyla elde edilir.
 *
 * Görünümler kodla kurulduğu için renkler sonradan, görünüm ağacı dolaşılarak boyanır (boya).
 */
final class Tema {
    private Tema() {}

    static final int MOD_SISTEM = 0, MOD_ACIK = 1, MOD_KOYU = 2;
    static final int KAYNAK_SISTEM = 0, KAYNAK_OZEL = 1;

    static final String[] ROL_ADLARI = {"Vurgu", "Arka plan", "Kart", "Metin"};
    static final int VURGU = 0, ARKA_PLAN = 1, KART = 2, METIN = 3;

    private static final String AYARLAR = "tema";
    private static final String KAYITLI_RENKLER = "kayitli_renkler";
    static final int KAYITLI_EN_FAZLA = 12;

    /** İlk kurulumdaki arka plan; koyu ve açık görünümde aynı. */
    static final int VARSAYILAN_ARKA_PLAN = 0xFF4F88A3;
    /** İlk kurulumdaki koyu görünüm kart rengi. */
    static final int VARSAYILAN_KOYU_KART = 0xFF121212;

    // Yedek paletler (Android 11 ve öncesi, sistem kaynağı seçiliyken). Simgedeki yeşil üzerine.
    private static final int[] YEDEK_KOYU = {0xFF7FC8B2, 0xFF121614, 0xFF1D2422, 0xFFE3E8E5};
    private static final int[] YEDEK_ACIK = {0xFF2E5E4E, 0xFFF7FAF8, 0xFFE4EDE9, 0xFF161D1A};

    /** Bu açılışta geçerli palet ve koyu mu; etkinlik oluşturulurken hesaplanır. */
    private static int[] palet = YEDEK_KOYU;
    private static boolean koyu = true;

    static SharedPreferences ayarlar(Context c) {
        return c.getSharedPreferences(AYARLAR, Context.MODE_PRIVATE);
    }

    static int mod(Context c) {
        return ayarlar(c).getInt("mod", MOD_SISTEM);
    }

    static int kaynak(Context c) {
        return ayarlar(c).getInt("kaynak", KAYNAK_OZEL);
    }

    /**
     * super.onCreate'ten önce çağrılır: açık/koyu temayı seçer ve paleti hesaplar.
     * Diyaloglar bu temadan açık ya da koyu görünümü alır; özel renkler diyaloglara uygulanmaz.
     */
    static void temayiSec(Activity e) {
        int mod = mod(e);
        if (mod == MOD_ACIK) {
            e.setTheme(android.R.style.Theme_DeviceDefault_Light);
        } else if (mod == MOD_KOYU) {
            e.setTheme(android.R.style.Theme_DeviceDefault);
        } else if (Build.VERSION.SDK_INT >= 29) {
            e.setTheme(android.R.style.Theme_DeviceDefault_DayNight);
        } else {
            e.setTheme(android.R.style.Theme_DeviceDefault);
        }
        koyu = koyuMu(e, mod);
        palet = kaynak(e) == KAYNAK_OZEL ? ozelPalet(e, koyu) : sistemPaleti(e, koyu);
    }

    private static boolean koyuMu(Context c, int mod) {
        if (mod == MOD_ACIK) return false;
        if (mod == MOD_KOYU) return true;
        if (Build.VERSION.SDK_INT < 29) return true;
        int gece = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return gece == Configuration.UI_MODE_NIGHT_YES;
    }

    /** Sistemin Material You paleti; Android 11 ve öncesinde yedek palet. */
    static int[] sistemPaleti(Context c, boolean koyuPalet) {
        if (Build.VERSION.SDK_INT < 31) return (koyuPalet ? YEDEK_KOYU : YEDEK_ACIK).clone();
        if (koyuPalet) {
            return new int[] {
                    c.getColor(android.R.color.system_accent1_200),
                    c.getColor(android.R.color.system_neutral1_900),
                    c.getColor(android.R.color.system_neutral2_800),
                    c.getColor(android.R.color.system_neutral1_50)};
        }
        return new int[] {
                c.getColor(android.R.color.system_accent1_600),
                c.getColor(android.R.color.system_neutral1_10),
                c.getColor(android.R.color.system_accent2_100),
                c.getColor(android.R.color.system_neutral1_900)};
    }

    /** İlk kurulum paleti: sistem paleti, arka plan VARSAYILAN_ARKA_PLAN, koyu görünümde kart #121212. */
    static int[] varsayilanPalet(Context c, boolean koyuPalet) {
        int[] p = sistemPaleti(c, koyuPalet);
        p[ARKA_PLAN] = VARSAYILAN_ARKA_PLAN;
        if (koyuPalet) p[KART] = VARSAYILAN_KOYU_KART;
        return p;
    }

    /** Kullanıcının kaydettiği palet; kayıt yoksa varsayılan paletten başlar. */
    static int[] ozelPalet(Context c, boolean koyuPalet) {
        int[] taban = varsayilanPalet(c, koyuPalet);
        SharedPreferences a = ayarlar(c);
        int[] sonuc = new int[4];
        for (int i = 0; i < 4; i++) {
            sonuc[i] = a.getInt(anahtar(koyuPalet, i), taban[i]);
        }
        return sonuc;
    }

    static String anahtar(boolean koyuPalet, int rol) {
        return (koyuPalet ? "koyu_" : "acik_") + rol;
    }

    static int renk(int rol) {
        return palet[rol];
    }

    static boolean koyu() {
        return koyu;
    }

    /** Ana rengin saydamlığı değiştirilmiş hâli (0-255). */
    static int saydam(int renk, int alfa) {
        return (renk & 0x00FFFFFF) | (alfa << 24);
    }

    /** Göreli parlaklık (WCAG 2): 0 siyah, 1 beyaz. */
    static double parlaklik(int renk) {
        double[] k = {Color.red(renk) / 255.0, Color.green(renk) / 255.0, Color.blue(renk) / 255.0};
        for (int i = 0; i < 3; i++) {
            k[i] = k[i] <= 0.03928 ? k[i] / 12.92 : Math.pow((k[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * k[0] + 0.7152 * k[1] + 0.0722 * k[2];
    }

    /** İki renk arasındaki karşıtlık oranı (WCAG 2): 1 ile 21 arası. */
    static double karsitlik(int a, int b) {
        double pa = parlaklik(a), pb = parlaklik(b);
        return (Math.max(pa, pb) + 0.05) / (Math.min(pa, pb) + 0.05);
    }

    /** Zemin üstünde beyaz ile koyu griden okunaklı olanı. */
    static int okunakli(int zemin) {
        return karsitlik(0xFFFFFFFF, zemin) >= karsitlik(0xFF111111, zemin) ? 0xFFFFFFFF : 0xFF111111;
    }

    /** Vurgu renginin üstünde okunacak yazı rengi. */
    static int vurguUstu() {
        return okunakli(renk(VURGU));
    }

    /** Arka planın üstündeki yazı: metin rengi 4.5:1 karşıtlığa ulaşıyorsa o, yoksa beyaz ya da koyu gri. */
    static int zeminYazisi() {
        int z = renk(ARKA_PLAN), m = renk(METIN);
        return karsitlik(m, z) >= 4.5 ? m : okunakli(z);
    }

    /** Arka planın üstündeki vurgu (seçili sekme, alt çizgiler): vurgu 3:1'e ulaşmıyorsa zemin yazısı. */
    static int zeminVurgusu() {
        int z = renk(ARKA_PLAN), v = renk(VURGU);
        return karsitlik(v, z) >= 3.0 ? v : zeminYazisi();
    }

    /** Kart rengindeki başlık bloğunun (üst bar, sekmeler) yazısı ve simgeleri. */
    static int kartYazisi() {
        int k = renk(KART), m = renk(METIN);
        return karsitlik(m, k) >= 4.5 ? m : okunakli(k);
    }

    /** Başlık bloğunda seçili sekme: vurgu kart üstünde 3:1'e ulaşmıyorsa kart yazısı. */
    static int kartVurgusu() {
        int k = renk(KART), v = renk(VURGU);
        return karsitlik(v, k) >= 3.0 ? v : kartYazisi();
    }

    /** Başlık bloğunun zemini: kart renginde, köşesiz. KartZemini olduğu için boya() içini kart gibi boyar. */
    static GradientDrawable baslikZemini() {
        GradientDrawable d = new KartZemini();
        d.setColor(renk(KART));
        return d;
    }

    /** İki rengin karışımı: oran 0 ise a, 1 ise b. */
    static int karisim(int a, int b, float oran) {
        float k = 1f - oran;
        return Color.rgb(
                Math.round(Color.red(a) * k + Color.red(b) * oran),
                Math.round(Color.green(a) * k + Color.green(b) * oran),
                Math.round(Color.blue(a) * k + Color.blue(b) * oran));
    }

    /** Sekme zemini: kart rengi, kart yazısına doğru kaydırılmış; seçili sekmede daha belirgin. */
    static int sekmeRengi(boolean secili) {
        return karisim(renk(KART), kartYazisi(), secili ? 0.20f : 0.07f);
    }

    /** Başlık bloğundaki ayırma çizgileri (üst bar ile sekmeler, iki sekme arası). */
    static int cizgiRengi() {
        return saydam(kartYazisi(), 0x55);
    }

    /** Renk seçicide kaydedilen renkler, eklenme sırasıyla. */
    static java.util.List<Integer> kayitliRenkler(Context c) {
        java.util.List<Integer> l = new java.util.ArrayList<>();
        for (String p : ayarlar(c).getString(KAYITLI_RENKLER, "").split(",")) {
            if (p.matches("[0-9A-Fa-f]{6}")) l.add(0xFF000000 | Integer.parseInt(p, 16));
        }
        return l;
    }

    static void kayitliRenkleriYaz(Context c, java.util.List<Integer> l) {
        StringBuilder b = new StringBuilder();
        for (int r : l) {
            if (b.length() > 0) b.append(',');
            b.append(String.format(java.util.Locale.ROOT, "%06X", r & 0xFFFFFF));
        }
        ayarlar(c).edit().putString(KAYITLI_RENKLER, b.toString()).apply();
    }

    /**
     * Pencere arka planı ve gezinme çubuğu arka plan renginde; durum çubuğu ve üst bar kart renginde,
     * altlarındaki sekme satırıyla birlikte tek başlık bloğu olur.
     */
    static void pencereyiBoya(Activity e) {
        e.getWindow().setBackgroundDrawable(new ColorDrawable(renk(ARKA_PLAN)));
        e.getWindow().setStatusBarColor(renk(KART));
        e.getWindow().setNavigationBarColor(renk(ARKA_PLAN));
        View dekor = e.getWindow().getDecorView();
        int bayrak = dekor.getSystemUiVisibility();
        // Simgeler zemine göre: üstte kart yazısı, altta zemin yazısı açıksa açık simgeler.
        if (parlaklik(kartYazisi()) > 0.5) {
            bayrak &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        } else {
            bayrak |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        }
        if (parlaklik(zeminYazisi()) > 0.5) {
            bayrak &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        } else {
            bayrak |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        dekor.setSystemUiVisibility(bayrak);
        if (e.getActionBar() != null) {
            e.getActionBar().setBackgroundDrawable(new ColorDrawable(renk(KART)));
            e.getActionBar().setElevation(0);
        }
    }

    /** Üst bar başlığı ve alt başlığı için renkli yazı. */
    static CharSequence renkliYazi(CharSequence yazi, int renk) {
        if (yazi == null) return null;
        SpannableString s = new SpannableString(yazi);
        s.setSpan(new ForegroundColorSpan(renk), 0, s.length(), Spanned.SPAN_INCLUSIVE_INCLUSIVE);
        return s;
    }

    /** Kart zemini; boya() bunu görünce içini metin rengiyle boyar. */
    static final class KartZemini extends GradientDrawable {}

    /** Kart arka planı: yuvarlak köşeli, kart renginde. */
    static GradientDrawable kartArkaPlani(Context c) {
        GradientDrawable d = new KartZemini();
        d.setColor(renk(KART));
        d.setCornerRadius(12 * c.getResources().getDisplayMetrics().density);
        return d;
    }

    /**
     * Görünüm ağacını dolaşıp renkleri uygular. Yeni görünüm eklendikten sonra yeniden çağrılabilir.
     * Saydamlığı ayarlanmış (ikincil) metinler setAlpha ile kurulduğu için renk aynen verilir.
     */
    static void boya(View v) {
        boya(v, zeminYazisi(), zeminVurgusu());
    }

    private static void boya(View v, int metin, int vurgu) {
        if (v.getBackground() instanceof KartZemini) {
            metin = renk(METIN);
            vurgu = renk(VURGU);
        }
        if (v instanceof Switch) {
            Switch s = (Switch) v;
            s.setTextColor(metin);
            int[][] durumlar = {{android.R.attr.state_checked}, {}};
            s.setThumbTintList(new ColorStateList(durumlar,
                    new int[] {vurgu, saydam(metin, 0xB0)}));
            s.setTrackTintList(new ColorStateList(durumlar,
                    new int[] {saydam(vurgu, 0x80), saydam(metin, 0x40)}));
        } else if (v instanceof CompoundButton) {
            CompoundButton c = (CompoundButton) v;
            c.setTextColor(metin);
            c.setButtonTintList(new ColorStateList(
                    new int[][] {{android.R.attr.state_checked}, {}},
                    new int[] {vurgu, saydam(metin, 0xB0)}));
        } else if (v instanceof Button) {
            Button b = (Button) v;
            b.setBackgroundTintList(new ColorStateList(
                    new int[][] {{-android.R.attr.state_enabled}, {}},
                    new int[] {saydam(vurgu, 0x40), vurgu}));
            b.setTextColor(new ColorStateList(
                    new int[][] {{-android.R.attr.state_enabled}, {}},
                    new int[] {saydam(vurguUstu(), 0x80), vurguUstu()}));
        } else if (v instanceof EditText) {
            EditText e = (EditText) v;
            e.setTextColor(metin);
            e.setHintTextColor(saydam(metin, 0x90));
            e.setBackgroundTintList(ColorStateList.valueOf(vurgu));
        } else if (v instanceof Spinner) {
            Spinner s = (Spinner) v;
            s.setBackgroundTintList(ColorStateList.valueOf(vurgu));
            s.setPopupBackgroundDrawable(new ColorDrawable(renk(KART)));
        } else if (v instanceof TextView) {
            ((TextView) v).setTextColor(metin);
        }
        if (v instanceof ViewGroup && !(v instanceof Spinner)) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) boya(g.getChildAt(i), metin, vurgu);
        }
    }
}
