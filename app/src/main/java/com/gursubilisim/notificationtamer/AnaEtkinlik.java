package com.gursubilisim.notificationtamer;

import android.app.Activity;
import android.app.AlertDialog;
import android.net.Uri;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.AdapterView;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Ayar ekranı. Tüm durum sistem sürecindeki kancada tutulur; ekran her komutta sıralı yayın
 * gönderir ve kancanın döndürdüğü durumla kendini yeniden çizer.
 */
public class AnaEtkinlik extends Activity {

    private static final Locale TURKCE = new Locale("tr", "TR");

    /** Yalnızca modül yanıt vermediğinde ya da sürüm uyuşmadığında görünen uyarı. */
    private TextView uyariMetni;
    private TextView sekmeKorunan;
    private TextView sekmeSilinen;
    private View korunanBolumu;
    private View silinenBolumu;
    private LinearLayout korunanlarKutusu;
    private LinearLayout kayitlarKutusu;
    /** Kancanın son bildirdiği durum; günlük penceresi ve yeniden çizim bundan. */
    private Bundle sonDurum;
    private EditText aramaKutusu;
    private Spinner siralamaSecici;
    private Spinner filtreSecici;
    private SharedPreferences gorunumAyarlari;
    /** Ayrıntısı açık kartlar (paket adları); yeniden çizimde korunur. */
    private final Set<String> acikKartlar = new HashSet<>();
    private final Map<String, String> etiketOnbellegi = new java.util.HashMap<>();

    // Korunanlar listesinin son çizimde kullanılan verisi; arama ve filtre değişince yeniden çizilir.
    private Set<String> sonGirdiler = new HashSet<>();
    private Map<String, List<String>> sonPaketKanallari = new TreeMap<>();
    private Bundle sonSistemKanallari;
    private Set<String> sonYukluOlmayanlar = new HashSet<>();

    private static final String[] SIRALAMALAR = {
            "Sıra: ada göre", "Sıra: paket adına göre", "Sıra: önce yüklü olanlar"};
    private static final String[] FILTRELER = {
            "Filtre: tümü", "Filtre: silmeyi engelle açık", "Filtre: kanal koruması olanlar",
            "Filtre: yüklü olmayanlar"};

    private static final int MENU_YENILE = 1;
    private static final int MENU_EKLE = 2;
    private static final int MENU_DISA = 3;
    private static final int MENU_ICE = 4;
    private static final int MENU_GUNLUK = 5;
    private static final int MENU_TEMA = 6;
    private static final int MENU_HAKKINDA = 7;
    /** Korunanlar listesinde kartı olan paketler; Silinen listesindeki düğme için. */
    private Set<String> korunanPaketler = new HashSet<>();
    /** Kancanın son bildirdiği korunanlar listesi; dışa aktarılan bu. */
    private String[] sonKorunanlar;

    private static final int ISTEK_DISA_AKTAR = 1;
    private static final int ISTEK_ICE_AKTAR = 2;

    @Override
    protected void onCreate(Bundle kayitliDurum) {
        Tema.temayiSec(this);
        super.onCreate(kayitliDurum);

        gorunumAyarlari = getSharedPreferences("gorunum", MODE_PRIVATE);
        int bosluk = dp(16);

        // Kök: sekme çubuğu ve uyarı sabit, içerik kayar.
        LinearLayout kok = new LinearLayout(this);
        kok.setOrientation(LinearLayout.VERTICAL);
        kok.setFitsSystemWindows(true);

        // Sekme satırı: üst barla aynı renkte başlık bloğunun alt kısmı. Üst barla arasında ve iki
        // sekme arasında ince çizgi; seçili ve seçili olmayan sekmenin zemini farklı tonda.
        LinearLayout baslikAlti = new LinearLayout(this);
        baslikAlti.setOrientation(LinearLayout.VERTICAL);
        baslikAlti.setBackground(Tema.baslikZemini());
        View ustCizgi = new View(this);
        ustCizgi.setBackgroundColor(Tema.cizgiRengi());
        baslikAlti.addView(ustCizgi, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        LinearLayout sekmeler = new LinearLayout(this);
        sekmeler.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable ayrac = new GradientDrawable();
        ayrac.setColor(Tema.cizgiRengi());
        ayrac.setSize(dp(1), 1);
        sekmeler.setDividerDrawable(ayrac);
        sekmeler.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
        sekmeKorunan = sekme("Korunanlar");
        sekmeSilinen = sekme("Silinen bildirimler");
        sekmeler.addView(sekmeKorunan, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        sekmeler.addView(sekmeSilinen, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        baslikAlti.addView(sekmeler);
        kok.addView(baslikAlti);

        uyariMetni = new TextView(this);
        uyariMetni.setPadding(bosluk, dp(8), bosluk, dp(8));
        uyariMetni.setVisibility(View.GONE);
        kok.addView(uyariMetni);

        ScrollView kaydirma = new ScrollView(this);
        kok.addView(kaydirma, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout icerik = new LinearLayout(this);
        icerik.setOrientation(LinearLayout.VERTICAL);
        icerik.setPadding(bosluk, dp(8), bosluk, bosluk);
        kaydirma.addView(icerik);

        // ---- Korunanlar sekmesi
        LinearLayout korunan = new LinearLayout(this);
        korunan.setOrientation(LinearLayout.VERTICAL);
        korunanBolumu = korunan;
        icerik.addView(korunan);
        korunan.addView(aciklama("Kalıcı bildirimler: uygulamanın kalıcı bildirimleri kaydırılamaz. "
                + "Kanal: o kanaldaki her bildirim kalıcı yapılır, kaydırılamaz ve dokununca kapanmaz. "
                + "Silmeyi engelle: uygulama korunan bildirimini kendisi kaldıramaz, yalnızca "
                + "güncelleyebilir. Ayrıntılar için uygulamanın adına dokunun."));

        // Arama ve filtre çubuğu: yalnızca bu listenin görünümünü değiştirir.
        aramaKutusu = new EditText(this);
        aramaKutusu.setHint("Ara: ad, paket ya da kanal");
        aramaKutusu.setSingleLine(true);
        aramaKutusu.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            @Override public void onTextChanged(CharSequence c, int a, int b, int d) {}
            @Override public void afterTextChanged(Editable e) { korunanlariCiz(); }
        });
        korunan.addView(aramaKutusu);
        LinearLayout secimler = new LinearLayout(this);
        secimler.setOrientation(LinearLayout.HORIZONTAL);
        siralamaSecici = secici(SIRALAMALAR, "siralama");
        filtreSecici = secici(FILTRELER, "filtre");
        secimler.addView(siralamaSecici, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        secimler.addView(filtreSecici, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        korunan.addView(secimler);

        korunanlarKutusu = new LinearLayout(this);
        korunanlarKutusu.setOrientation(LinearLayout.VERTICAL);
        korunan.addView(korunanlarKutusu);

        // ---- Silinen bildirimler sekmesi
        LinearLayout silinen = new LinearLayout(this);
        silinen.setOrientation(LinearLayout.VERTICAL);
        silinenBolumu = silinen;
        icerik.addView(silinen);
        silinen.addView(aciklama("Yeniden eskiye. Kaydırılanlar ve korunan uygulamaların kendi sildiği "
                + "kalıcı bildirimler. Geri getir, bildirimi uygulamanın kendi adıyla ve sessizce "
                + "yeniden gösterir. Hafif kopyalar bildirim geçmişinden gelir; büyük simge ve özel "
                + "görünüm içermez. Geri getirilen kayıt listede kalır."));
        kayitlarKutusu = new LinearLayout(this);
        kayitlarKutusu.setOrientation(LinearLayout.VERTICAL);
        silinen.addView(kayitlarKutusu);

        setContentView(kok);
        Tema.pencereyiBoya(this);
        setTitle(Tema.renkliYazi(getString(R.string.uygulama_adi), Tema.kartYazisi()));
        Tema.boya(kok);
        sekmeSec(gorunumAyarlari.getInt("sekme", 0));
        durumYaz("Modüle soruluyor…", null);
    }

    /** Sekme başlığı: dokununca o sekmeye geçer. */
    private TextView sekme(String yazi) {
        TextView t = new TextView(this);
        t.setText(yazi);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setPadding(dp(8), dp(12), dp(8), dp(12));
        t.setOnClickListener(v -> sekmeSec(v == sekmeKorunan ? 0 : 1));
        return t;
    }

    /** 0: Korunanlar, 1: Silinen bildirimler. Seçili sekme kalın ve altı çizili; seçim saklanır. */
    private void sekmeSec(int sira) {
        boolean korunan = sira == 0;
        korunanBolumu.setVisibility(korunan ? View.VISIBLE : View.GONE);
        silinenBolumu.setVisibility(korunan ? View.GONE : View.VISIBLE);
        for (TextView t : new TextView[] {sekmeKorunan, sekmeSilinen}) {
            boolean secili = (t == sekmeKorunan) == korunan;
            t.setTypeface(secili ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            // Saydamlık yalnızca yazıda; zemin tonu iki sekmede ayrı kalsın.
            t.setTextColor(secili ? Tema.kartVurgusu() : Tema.saydam(Tema.kartYazisi(), 0xA0));
            t.setBackgroundColor(Tema.sekmeRengi(secili));
            t.setPaintFlags(secili ? (t.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG)
                    : (t.getPaintFlags() & ~android.graphics.Paint.UNDERLINE_TEXT_FLAG));
        }
        gorunumAyarlari.edit().putInt("sekme", sira).apply();
    }

    /**
     * Modülün durumu üst barda, başlığın altında yazar. uyari null değilse içeriğin üstünde
     * ayrıca açıklama gösterilir (yanıt yok, sürüm uyuşmuyor).
     */
    private void durumYaz(String altBaslik, String uyari) {
        if (getActionBar() != null) {
            getActionBar().setSubtitle(Tema.renkliYazi(altBaslik,
                    Tema.saydam(Tema.kartYazisi(), 0xB0)));
        }
        uyariMetni.setText(uyari == null ? "" : uyari);
        uyariMetni.setVisibility(uyari == null ? View.GONE : View.VISIBLE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        komutGonder(Ortak.KOMUT_DURUM, null, null);
    }

    // ---------------------------------------------------------------- üst bar menüsü

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, MENU_YENILE, 0, "Yenile").setIcon(android.R.drawable.ic_menu_rotate)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        menu.add(0, MENU_EKLE, 1, "Uygulama ekle").setIcon(android.R.drawable.ic_menu_add)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        menu.add(0, MENU_DISA, 2, "Dışa aktar");
        menu.add(0, MENU_ICE, 3, "İçe aktar");
        menu.add(0, MENU_TEMA, 4, "Tema");
        menu.add(0, MENU_GUNLUK, 5, "Günlük ve kancalar");
        menu.add(0, MENU_HAKKINDA, 6, "Hakkında");
        for (int i = 0; i < menu.size(); i++) {
            if (menu.getItem(i).getIcon() != null) {
                menu.getItem(i).getIcon().mutate().setTint(Tema.kartYazisi());
            }
        }
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem oge) {
        switch (oge.getItemId()) {
            case MENU_YENILE: komutGonder(Ortak.KOMUT_DURUM, null, null); return true;
            case MENU_EKLE: uygulamaSec(); return true;
            case MENU_DISA: disaAktarBaslat(); return true;
            case MENU_ICE: iceAktarBaslat(); return true;
            case MENU_GUNLUK: gunluguGoster(); return true;
            case MENU_TEMA: temaPenceresi(); return true;
            case MENU_HAKKINDA: hakkindaGoster(); return true;
            default: return super.onOptionsItemSelected(oge);
        }
    }

    // ---------------------------------------------------------------- tema

    /**
     * Görünüm (sistemi izle / açık / koyu) ve renk kaynağı (sistem / özel). Özel renklerde koyu ve
     * açık görünüm için ayrı paletler; her palette vurgu, arka plan, kart ve metin. Uygula ayarları
     * kaydeder ve ekranı yeniden kurar.
     */
    private void temaPenceresi() {
        int[] mod = {Tema.mod(this)};
        int[] kaynak = {Tema.kaynak(this)};
        int[][] paletler = {Tema.ozelPalet(this, true), Tema.ozelPalet(this, false)};
        View[][] ornekler = new View[2][4];
        TextView[][] kodlar = new TextView[2][4];

        LinearLayout kok = new LinearLayout(this);
        kok.setOrientation(LinearLayout.VERTICAL);
        kok.setPadding(dp(20), dp(8), dp(20), dp(8));

        kok.addView(baslik("Görünüm"));
        android.widget.RadioGroup modlar = new android.widget.RadioGroup(this);
        String[] modYazilari = {"Sistemi izle", "Açık", "Koyu"};
        for (int i = 0; i < 3; i++) {
            android.widget.RadioButton rb = new android.widget.RadioButton(this);
            rb.setId(View.generateViewId());
            rb.setText(modYazilari[i]);
            rb.setTag(i);
            modlar.addView(rb);
            if (i == mod[0]) rb.setChecked(true);
        }
        modlar.setOnCheckedChangeListener((g, kimlik) -> {
            View rb = g.findViewById(kimlik);
            if (rb != null) mod[0] = (Integer) rb.getTag();
        });
        kok.addView(modlar);

        kok.addView(baslik("Renkler"));
        android.widget.RadioGroup kaynaklar = new android.widget.RadioGroup(this);
        String[] kaynakYazilari = {Build.VERSION.SDK_INT >= 31
                ? "Sistem renkleri (duvar kâğıdından)" : "Varsayılan renkler", "Özel renkler"};
        for (int i = 0; i < 2; i++) {
            android.widget.RadioButton rb = new android.widget.RadioButton(this);
            rb.setId(View.generateViewId());
            rb.setText(kaynakYazilari[i]);
            rb.setTag(i);
            kaynaklar.addView(rb);
            if (i == kaynak[0]) rb.setChecked(true);
        }
        kok.addView(kaynaklar);

        LinearLayout ozel = new LinearLayout(this);
        ozel.setOrientation(LinearLayout.VERTICAL);
        ozel.setVisibility(kaynak[0] == Tema.KAYNAK_OZEL ? View.VISIBLE : View.GONE);
        kok.addView(ozel);
        kaynaklar.setOnCheckedChangeListener((g, kimlik) -> {
            View rb = g.findViewById(kimlik);
            if (rb != null) kaynak[0] = (Integer) rb.getTag();
            ozel.setVisibility(kaynak[0] == Tema.KAYNAK_OZEL ? View.VISIBLE : View.GONE);
        });

        String[] paletAdlari = {"Koyu görünüm paleti", "Açık görünüm paleti"};
        for (int p = 0; p < 2; p++) {
            int pSira = p;
            TextView pb = new TextView(this);
            pb.setText(paletAdlari[p]);
            pb.setTypeface(Typeface.DEFAULT_BOLD);
            pb.setPadding(0, dp(12), 0, dp(4));
            ozel.addView(pb);
            for (int rol = 0; rol < 4; rol++) {
                int rSira = rol;
                LinearLayout satirG = new LinearLayout(this);
                satirG.setOrientation(LinearLayout.HORIZONTAL);
                satirG.setGravity(Gravity.CENTER_VERTICAL);
                satirG.setPadding(0, dp(6), 0, dp(6));
                View ornek = new View(this);
                ornekler[p][rol] = ornek;
                satirG.addView(ornek, new LinearLayout.LayoutParams(dp(32), dp(32)));
                TextView ad = new TextView(this);
                ad.setText(Tema.ROL_ADLARI[rol]);
                ad.setPadding(dp(12), 0, 0, 0);
                satirG.addView(ad, new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                TextView kod = new TextView(this);
                kod.setTypeface(Typeface.MONOSPACE);
                kodlar[p][rol] = kod;
                satirG.addView(kod);
                satirG.setOnClickListener(v -> renkSec(paletler[pSira][rSira], yeni -> {
                    paletler[pSira][rSira] = yeni;
                    ornegiGuncelle(ornekler[pSira][rSira], kodlar[pSira][rSira], yeni);
                }));
                ozel.addView(satirG);
                ornegiGuncelle(ornek, kod, paletler[p][rol]);
            }
            // Varsayılan: sistem renkleri ve #4F88A3 arka plan. Sistem: arka plan dahil sistem paleti.
            LinearLayout dugmeler = new LinearLayout(this);
            dugmeler.setOrientation(LinearLayout.HORIZONTAL);
            String[] sifirlaYazilari = {"Varsayılana dön", Build.VERSION.SDK_INT >= 31
                    ? "Sistem renkleri" : "Yedek renkler"};
            for (int k = 0; k < 2; k++) {
                boolean varsayilan = k == 0;
                Button sifirla = new Button(this);
                sifirla.setText(sifirlaYazilari[k]);
                sifirla.setOnClickListener(v -> {
                    int[] taban = varsayilan ? Tema.varsayilanPalet(this, pSira == 0)
                            : Tema.sistemPaleti(this, pSira == 0);
                    for (int rol = 0; rol < 4; rol++) {
                        paletler[pSira][rol] = taban[rol];
                        ornegiGuncelle(ornekler[pSira][rol], kodlar[pSira][rol], taban[rol]);
                    }
                });
                dugmeler.addView(sifirla, new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            }
            ozel.addView(dugmeler);
        }

        ScrollView kaydirma = new ScrollView(this);
        kaydirma.addView(kok);
        new AlertDialog.Builder(this)
                .setTitle("Tema")
                .setView(kaydirma)
                .setPositiveButton("Uygula", (d, w) -> {
                    SharedPreferences.Editor e = Tema.ayarlar(this).edit()
                            .putInt("mod", mod[0]).putInt("kaynak", kaynak[0]);
                    for (int p = 0; p < 2; p++) {
                        for (int rol = 0; rol < 4; rol++) {
                            e.putInt(Tema.anahtar(p == 0, rol), paletler[p][rol]);
                        }
                    }
                    e.apply();
                    recreate();
                })
                .setNegativeButton("Vazgeç", null)
                .show();
    }

    private void ornegiGuncelle(View ornek, TextView kod, int renk) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(renk);
        d.setCornerRadius(dp(6));
        d.setStroke(dp(1), 0x80808080);
        ornek.setBackground(d);
        kod.setText(String.format(Locale.ROOT, "#%06X", renk & 0xFFFFFF));
    }

    /** Renk seçici: önizleme, #RRGGBB kodu, kırmızı/yeşil/mavi kaydırıcıları ve hazır renkler. */
    private void renkSec(int baslangic, java.util.function.IntConsumer sonra) {
        int[] secili = {baslangic | 0xFF000000};
        boolean[] guncelleniyor = {false};

        LinearLayout kok = new LinearLayout(this);
        kok.setOrientation(LinearLayout.VERTICAL);
        kok.setPadding(dp(20), dp(8), dp(20), dp(8));
        View onizleme = new View(this);
        kok.addView(onizleme, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48)));
        EditText kod = new EditText(this);
        kod.setSingleLine(true);
        kod.setTypeface(Typeface.MONOSPACE);
        kok.addView(kod);
        android.widget.SeekBar[] kaydiricilar = new android.widget.SeekBar[3];
        String[] kanalAdlari = {"Kırmızı", "Yeşil", "Mavi"};
        for (int i = 0; i < 3; i++) {
            TextView t = new TextView(this);
            t.setText(kanalAdlari[i]);
            t.setPadding(0, dp(8), 0, 0);
            kok.addView(t);
            android.widget.SeekBar sb = new android.widget.SeekBar(this);
            sb.setMax(255);
            kaydiricilar[i] = sb;
            kok.addView(sb);
        }
        // Kayıtlı renkler: hazır renklerin üstünde; + seçili rengi ekler, basılı tutmak siler.
        TextView kayitliBaslik = new TextView(this);
        kayitliBaslik.setText("Kayıtlı renkler (eklemek için +, silmek için basılı tut)");
        kayitliBaslik.setAlpha(0.75f);
        kayitliBaslik.setPadding(0, dp(12), 0, 0);
        kok.addView(kayitliBaslik);
        LinearLayout kayitliKutu = new LinearLayout(this);
        kayitliKutu.setOrientation(LinearLayout.VERTICAL);
        kok.addView(kayitliKutu);
        TextView hazirBaslik = new TextView(this);
        hazirBaslik.setText("Hazır renkler");
        hazirBaslik.setAlpha(0.75f);
        hazirBaslik.setPadding(0, dp(12), 0, 0);
        kok.addView(hazirBaslik);
        int[] hazir = {0xFF2E5E4E, 0xFF7FC8B2, 0xFF1E88E5, 0xFF90CAF9, 0xFF8E24AA, 0xFFCE93D8,
                0xFFE53935, 0xFFEF9A9A, 0xFFFB8C00, 0xFFFFCC80, 0xFF121212, 0xFFFFFFFF};
        LinearLayout hazirSatir = null;
        for (int i = 0; i < hazir.length; i++) {
            if (i % 6 == 0) {
                hazirSatir = new LinearLayout(this);
                hazirSatir.setOrientation(LinearLayout.HORIZONTAL);
                hazirSatir.setPadding(0, dp(8), 0, 0);
                kok.addView(hazirSatir);
            }
            View v = new View(this);
            GradientDrawable d = new GradientDrawable();
            d.setColor(hazir[i]);
            d.setCornerRadius(dp(6));
            d.setStroke(dp(1), 0x80808080);
            v.setBackground(d);
            LinearLayout.LayoutParams yer = new LinearLayout.LayoutParams(0, dp(32), 1f);
            yer.setMargins(dp(3), 0, dp(3), 0);
            int renk = hazir[i];
            v.setTag(renk);
            hazirSatir.addView(v, yer);
        }

        Runnable goster = () -> {
            guncelleniyor[0] = true;
            onizleme.setBackgroundColor(secili[0]);
            String yeniKod = String.format(Locale.ROOT, "#%06X", secili[0] & 0xFFFFFF);
            if (!kod.getText().toString().equalsIgnoreCase(yeniKod)) kod.setText(yeniKod);
            kaydiricilar[0].setProgress(Color.red(secili[0]));
            kaydiricilar[1].setProgress(Color.green(secili[0]));
            kaydiricilar[2].setProgress(Color.blue(secili[0]));
            guncelleniyor[0] = false;
        };
        for (int i = 0; i < kok.getChildCount(); i++) {
            View c = kok.getChildAt(i);
            if (c instanceof LinearLayout) {
                LinearLayout sat = (LinearLayout) c;
                for (int j = 0; j < sat.getChildCount(); j++) {
                    View v = sat.getChildAt(j);
                    if (v.getTag() instanceof Integer) {
                        v.setOnClickListener(x -> {
                            secili[0] = (Integer) x.getTag();
                            goster.run();
                        });
                    }
                }
            }
        }
        android.widget.SeekBar.OnSeekBarChangeListener dinleyici =
                new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(android.widget.SeekBar sb, int deger, boolean kullanici) {
                if (guncelleniyor[0] || !kullanici) return;
                secili[0] = Color.rgb(kaydiricilar[0].getProgress(),
                        kaydiricilar[1].getProgress(), kaydiricilar[2].getProgress());
                goster.run();
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar sb) {}
            @Override public void onStopTrackingTouch(android.widget.SeekBar sb) {}
        };
        for (android.widget.SeekBar sb : kaydiricilar) sb.setOnSeekBarChangeListener(dinleyici);
        Runnable[] kayitlilariCiz = new Runnable[1];
        kayitlilariCiz[0] = () -> {
            kayitliKutu.removeAllViews();
            List<Integer> kayitli = Tema.kayitliRenkler(this);
            int toplam = kayitli.size() + (kayitli.size() < Tema.KAYITLI_EN_FAZLA ? 1 : 0);
            LinearLayout sat = null;
            for (int i = 0; i < toplam; i++) {
                if (i % 6 == 0) {
                    sat = new LinearLayout(this);
                    sat.setOrientation(LinearLayout.HORIZONTAL);
                    sat.setPadding(0, dp(8), 0, 0);
                    kayitliKutu.addView(sat);
                }
                LinearLayout.LayoutParams yer = new LinearLayout.LayoutParams(0, dp(32), 1f);
                yer.setMargins(dp(3), 0, dp(3), 0);
                GradientDrawable d = new GradientDrawable();
                d.setCornerRadius(dp(6));
                d.setStroke(dp(1), 0x80808080);
                if (i < kayitli.size()) {
                    int renk = kayitli.get(i);
                    View v = new View(this);
                    d.setColor(renk);
                    v.setBackground(d);
                    v.setOnClickListener(x -> {
                        secili[0] = renk;
                        goster.run();
                    });
                    v.setOnLongClickListener(x -> {
                        List<Integer> l = Tema.kayitliRenkler(this);
                        l.remove(Integer.valueOf(renk));
                        Tema.kayitliRenkleriYaz(this, l);
                        Toast.makeText(this, String.format(Locale.ROOT, "#%06X silindi",
                                renk & 0xFFFFFF), Toast.LENGTH_SHORT).show();
                        kayitlilariCiz[0].run();
                        return true;
                    });
                    sat.addView(v, yer);
                } else {
                    TextView ekle = new TextView(this);
                    ekle.setText("+");
                    ekle.setGravity(Gravity.CENTER);
                    ekle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
                    d.setColor(0x00000000);
                    ekle.setBackground(d);
                    ekle.setOnClickListener(x -> {
                        List<Integer> l = Tema.kayitliRenkler(this);
                        if (l.contains(secili[0])) {
                            Toast.makeText(this, "Bu renk zaten kayıtlı", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        l.add(secili[0]);
                        Tema.kayitliRenkleriYaz(this, l);
                        kayitlilariCiz[0].run();
                    });
                    sat.addView(ekle, yer);
                }
            }
        };
        kayitlilariCiz[0].run();
        kod.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            @Override public void onTextChanged(CharSequence c, int a, int b, int d) {}
            @Override
            public void afterTextChanged(Editable e) {
                if (guncelleniyor[0]) return;
                String t = e.toString().trim();
                if (!t.matches("#?[0-9A-Fa-f]{6}")) return;
                secili[0] = 0xFF000000 | Integer.parseInt(t.replace("#", ""), 16);
                goster.run();
            }
        });
        goster.run();

        ScrollView kaydirma = new ScrollView(this);
        kaydirma.addView(kok);
        new AlertDialog.Builder(this)
                .setTitle("Renk seç")
                .setView(kaydirma)
                .setPositiveButton("Tamam", (d, w) -> sonra.accept(secili[0]))
                .setNegativeButton("Vazgeç", null)
                .show();
    }

    /** Sürüm, geliştirici, lisans. */
    private void hakkindaGoster() {
        String surum = "?";
        try {
            surum = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException ignored) {
        }
        TextView t = new TextView(this);
        t.setPadding(dp(24), dp(16), dp(24), dp(8));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setText("Sürüm " + surum + " (kanca sürümü " + Ortak.SURUM + ")\n\n"
                + "Gürsu Bilişim\nhttps://gursubilisim.com\n\n"
                + "Kaynak kodu\nhttps://github.com/Gursu-Bilisim/NotificationTamer\n\n"
                + "Lisans: GNU Genel Kamu Lisansı sürüm 3 (GPL-3.0). Bu program özgür yazılımdır; "
                + "lisansın koşulları altında dağıtabilir ve değiştirebilirsiniz. Hiçbir garanti "
                + "verilmez.\nhttps://www.gnu.org/licenses/gpl-3.0.html");
        android.text.util.Linkify.addLinks(t, android.text.util.Linkify.WEB_URLS);
        t.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        ScrollView k = new ScrollView(this);
        k.addView(t);
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.uygulama_adi))
                .setView(k)
                .setPositiveButton("Kapat", null)
                .show();
    }

    /** Kancalar ve günlük ayrı pencerede; Kopyala ikisini panoya alır. */
    private void gunluguGoster() {
        StringBuilder metin = new StringBuilder();
        if (sonDurum == null) {
            metin.append("Modül yanıt vermiyor.");
        } else {
            metin.append("Kancalar\n").append(sonDurum.getString(Ortak.YANIT_KANCALAR, ""))
                    .append("\n\nGünlük (yeniden eskiye)\n");
            String[] gunluk = sonDurum.getStringArray(Ortak.YANIT_GUNLUK);
            if (gunluk != null) {
                for (int i = gunluk.length - 1; i >= 0; i--) metin.append(gunluk[i]).append('\n');
            }
        }
        TextView t = new TextView(this);
        t.setText(metin);
        t.setTypeface(Typeface.MONOSPACE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        t.setTextIsSelectable(true);
        t.setPadding(dp(16), dp(8), dp(16), dp(8));
        ScrollView k = new ScrollView(this);
        k.addView(t);
        String kopya = metin.toString();
        new AlertDialog.Builder(this)
                .setTitle("Günlük ve kancalar")
                .setView(k)
                .setNeutralButton("Kopyala", (p, w) -> {
                    android.content.ClipboardManager pano =
                            getSystemService(android.content.ClipboardManager.class);
                    pano.setPrimaryClip(android.content.ClipData.newPlainText("Günlük", kopya));
                    Toast.makeText(this, "Panoya kopyalandı", Toast.LENGTH_SHORT).show();
                })
                .setPositiveButton("Kapat", null)
                .show();
    }

    /** Seçimi görünüm ayarlarında saklanan açılır liste; değişince korunanlar yeniden çizilir. */
    private Spinner secici(String[] secenekler, String ayarAdi) {
        Spinner sp = new Spinner(this);
        // Seçili öğe ve açılan liste temanın metin rengiyle.
        ArrayAdapter<String> u = new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_item, secenekler) {
            @Override
            public View getView(int konum, View eski, android.view.ViewGroup ust) {
                View g = super.getView(konum, eski, ust);
                if (g instanceof TextView) ((TextView) g).setTextColor(Tema.zeminYazisi());
                return g;
            }

            @Override
            public View getDropDownView(int konum, View eski, android.view.ViewGroup ust) {
                View g = super.getDropDownView(konum, eski, ust);
                if (g instanceof TextView) ((TextView) g).setTextColor(Tema.renk(Tema.METIN));
                return g;
            }
        };
        u.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(u);
        int kayitli = gorunumAyarlari.getInt(ayarAdi, 0);
        if (kayitli >= 0 && kayitli < secenekler.length) sp.setSelection(kayitli);
        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> ust, View g, int konum, long kimlik) {
                gorunumAyarlari.edit().putInt(ayarAdi, konum).apply();
                korunanlariCiz();
            }
            @Override public void onNothingSelected(AdapterView<?> ust) {}
        });
        return sp;
    }

    // ---------------------------------------------------------------- kancayla konuşma

    private void komutGonder(String komut, String ekAdi, String ekDegeri) {
        Intent niyet = new Intent(komut);
        niyet.setPackage("android");
        if (ekAdi != null) niyet.putExtra(ekAdi, ekDegeri);
        sendOrderedBroadcast(niyet, null, new BroadcastReceiver() {
            @Override
            public void onReceive(Context baglam, Intent i) {
                int kod = getResultCode();
                String ileti = getResultData();
                Bundle durum = getResultExtras(false);
                if (kod == 0 || durum == null) {
                    yanitYok();
                    return;
                }
                if (!Ortak.KOMUT_DURUM.equals(komut) && ileti != null) {
                    Toast.makeText(AnaEtkinlik.this, ileti, Toast.LENGTH_LONG).show();
                }
                ciz(durum);
            }
        }, new Handler(Looper.getMainLooper()), 0, null, null);
    }

    private void yanitYok() {
        durumYaz("Modül yanıt vermiyor", "Modül yanıt vermiyor. LSPosed'de Notification Tamer'ı "
                + "etkinleştirin, kapsamda Sistem Çerçevesi seçili olsun, sonra telefonu yeniden "
                + "başlatın.");
        sekmeKorunan.setText("Korunanlar");
        sekmeSilinen.setText("Silinen bildirimler");
        korunanlarKutusu.removeAllViews();
        kayitlarKutusu.removeAllViews();
        sonDurum = null;
    }

    // ---------------------------------------------------------------- çizim

    private void ciz(Bundle d) {
        int surum = d.getInt(Ortak.YANIT_SURUM);
        if (surum == Ortak.SURUM) {
            durumYaz("Modül etkin (sürüm " + surum + ")", null);
        } else {
            durumYaz("Sürüm farklı: kanca " + surum + ", uygulama " + Ortak.SURUM,
                    "Modül etkin ama kancanın sürümü (" + surum + ") uygulamanınkinden ("
                            + Ortak.SURUM + ") farklı. Telefonu yeniden başlatın.");
        }

        PackageManager pm = getPackageManager();

        sonDurum = d;
        String[] korunanlar = d.getStringArray(Ortak.YANIT_KORUNANLAR);
        sonKorunanlar = korunanlar;
        Set<String> girdiler = new HashSet<>();
        if (korunanlar != null) java.util.Collections.addAll(girdiler, korunanlar);
        // Girdileri pakete göre topla: "paket", "paket/kanal", "silinemez:paket".
        Map<String, List<String>> paketKanallari = new TreeMap<>();
        for (String g : girdiler) {
            String p = g.startsWith(Ortak.ONEK_SILINEMEZ)
                    ? g.substring(Ortak.ONEK_SILINEMEZ.length()) : g;
            int bolu = p.indexOf('/');
            String paketAdi = bolu < 0 ? p : p.substring(0, bolu);
            List<String> kl = paketKanallari.computeIfAbsent(paketAdi, x -> new ArrayList<>());
            if (bolu >= 0 && !g.startsWith(Ortak.ONEK_SILINEMEZ)) kl.add(p.substring(bolu + 1));
        }
        Bundle sistemKanallari = d.getBundle(Ortak.YANIT_KANALLAR);
        Set<String> yukluOlmayanlar = new HashSet<>();
        String[] yo = sistemKanallari == null ? null
                : sistemKanallari.getStringArray(Ortak.YANIT_YUKLU_OLMAYANLAR);
        if (yo != null) java.util.Collections.addAll(yukluOlmayanlar, yo);
        korunanPaketler = new HashSet<>(paketKanallari.keySet());
        sonGirdiler = girdiler;
        sonPaketKanallari = paketKanallari;
        sonSistemKanallari = sistemKanallari;
        sonYukluOlmayanlar = yukluOlmayanlar;
        etiketOnbellegi.clear();
        korunanlariCiz();

        kayitlarKutusu.removeAllViews();
        String[] kimlik = d.getStringArray(Ortak.YANIT_KAYIT_KIMLIK);
        String[] paket = d.getStringArray(Ortak.YANIT_KAYIT_PAKET);
        String[] baslik = d.getStringArray(Ortak.YANIT_KAYIT_BASLIK);
        String[] metin = d.getStringArray(Ortak.YANIT_KAYIT_METIN);
        String[] kanal = d.getStringArray(Ortak.YANIT_KAYIT_KANAL);
        int[] neden = d.getIntArray(Ortak.YANIT_KAYIT_NEDEN);
        long[] zaman = d.getLongArray(Ortak.YANIT_KAYIT_ZAMAN);
        boolean[] hafif = d.getBooleanArray(Ortak.YANIT_KAYIT_HAFIF);
        boolean[] kalici = d.getBooleanArray(Ortak.YANIT_KAYIT_KALICI);
        sekmeSilinen.setText("Silinen bildirimler (" + (kimlik == null ? 0 : kimlik.length) + ")");
        if (kimlik == null || kimlik.length == 0) {
            kayitlarKutusu.addView(aciklama("Kayıt yok."));
        } else {
            SimpleDateFormat bicim = new SimpleDateFormat("dd.MM HH:mm", TURKCE);
            for (int i = 0; i < kimlik.length; i++) {
                StringBuilder sb = new StringBuilder();
                sb.append(etiket(pm, paket[i])).append("  ·  ")
                        .append(bicim.format(new Date(zaman[i])));
                if (neden != null) sb.append("  ·  ").append(nedenYazisi(neden[i]));
                if (kalici[i]) sb.append("  ·  kalıcı");
                if (hafif[i]) sb.append("  ·  hafif kopya");
                if (!baslik[i].isEmpty()) sb.append('\n').append(baslik[i]);
                if (!metin[i].isEmpty()) sb.append('\n').append(metin[i]);
                String k = kimlik[i];
                if (kanal != null && kanal[i] != null) sb.append("\nkanal: ").append(kanal[i]);
                String kayitPaketi = paket[i];
                if (korunanPaketler.contains(kayitPaketi)) {
                    kayitlarKutusu.addView(satir(sb.toString(), "Geri getir",
                            v -> komutGonder(Ortak.KOMUT_GERI_GETIR, Ortak.EK_KIMLIK, k)));
                } else {
                    kayitlarKutusu.addView(satir(sb.toString(), "Geri getir",
                            v -> komutGonder(Ortak.KOMUT_GERI_GETIR, Ortak.EK_KIMLIK, k),
                            "Uygulamayı koru",
                            v -> komutGonder(Ortak.KOMUT_KORUNAN_EKLE, Ortak.EK_PAKET, kayitPaketi)));
                }
            }
        }
        Tema.boya(kayitlarKutusu);

    }

    /**
     * Korunanlar listesini arama, filtre ve sıralamaya göre çizer. Yalnızca görünümü değiştirir;
     * arama ad, paket adı ve kanal adları ile kimliklerinde geçer.
     */
    private void korunanlariCiz() {
        if (korunanlarKutusu == null || siralamaSecici == null || filtreSecici == null) return;
        korunanlarKutusu.removeAllViews();
        PackageManager pm = getPackageManager();
        String aranan = aramaKutusu.getText().toString().trim().toLowerCase(TURKCE);
        int filtre = filtreSecici.getSelectedItemPosition();
        int siralama = siralamaSecici.getSelectedItemPosition();

        List<String> gorunen = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : sonPaketKanallari.entrySet()) {
            String paketAdi = e.getKey();
            boolean yukluDegil = sonYukluOlmayanlar.contains(paketAdi);
            boolean silinemez = sonGirdiler.contains(Ortak.ONEK_SILINEMEZ + paketAdi);
            if (filtre == 1 && !silinemez) continue;
            if (filtre == 2 && e.getValue().isEmpty()) continue;
            if (filtre == 3 && !yukluDegil) continue;
            if (!aranan.isEmpty() && !aramaUyuyor(pm, paketAdi, e.getValue(), aranan)) continue;
            gorunen.add(paketAdi);
        }
        Collator karsilastirici = Collator.getInstance(TURKCE);
        java.util.Comparator<String> adaGore = (a, b) -> karsilastirici.compare(
                kartAdi(pm, a), kartAdi(pm, b));
        if (siralama == 1) {
            gorunen.sort(String::compareTo);
        } else if (siralama == 2) {
            gorunen.sort((a, b) -> {
                boolean ya = sonYukluOlmayanlar.contains(a), yb = sonYukluOlmayanlar.contains(b);
                return ya != yb ? (ya ? 1 : -1) : adaGore.compare(a, b);
            });
        } else {
            gorunen.sort(adaGore);
        }

        int toplam = sonPaketKanallari.size();
        sekmeKorunan.setText("Korunanlar (" + (gorunen.size() == toplam
                ? String.valueOf(toplam) : gorunen.size() + " / " + toplam) + ")");
        if (toplam == 0) {
            korunanlarKutusu.addView(aciklama("Liste boş. Üst bardaki + ile uygulama ekleyin."));
        } else if (gorunen.isEmpty()) {
            korunanlarKutusu.addView(aciklama("Aramaya ya da filtreye uyan uygulama yok."));
        }
        for (String paketAdi : gorunen) {
            LinearLayout.LayoutParams yer = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            yer.bottomMargin = dp(8);
            korunanlarKutusu.addView(paketKarti(pm, paketAdi, sonPaketKanallari.get(paketAdi),
                    sonGirdiler, sonSistemKanallari == null ? null
                            : sonSistemKanallari.getStringArray(paketAdi),
                    sonYukluOlmayanlar.contains(paketAdi)), yer);
        }
        Tema.boya(korunanlarKutusu);
    }

    /** Kartta görünen ad; yüklü değilse paket adı. Etiketler önbellekte. */
    private String kartAdi(PackageManager pm, String paketAdi) {
        if (sonYukluOlmayanlar.contains(paketAdi)) return paketAdi;
        String e = etiketOnbellegi.get(paketAdi);
        if (e == null) {
            e = etiket(pm, paketAdi);
            etiketOnbellegi.put(paketAdi, e);
        }
        return e;
    }

    private boolean aramaUyuyor(PackageManager pm, String paketAdi, List<String> korunanKanallar,
            String aranan) {
        if (kartAdi(pm, paketAdi).toLowerCase(TURKCE).contains(aranan)) return true;
        if (paketAdi.toLowerCase(Locale.ROOT).contains(aranan)) return true;
        for (String k : korunanKanallar) {
            if (k.toLowerCase(TURKCE).contains(aranan)) return true;
        }
        String[] kanallar = sonSistemKanallari == null ? null
                : sonSistemKanallari.getStringArray(paketAdi);
        if (kanallar != null) {
            for (String k : kanallar) {
                if (k.toLowerCase(TURKCE).contains(aranan)) return true;
            }
        }
        return false;
    }

    /** Kapalı kartta adın altında görünen tek satırlık özet. */
    private String kartOzeti(String paketAdi, List<String> korunanKanallar, String[] sistemKanallari,
            boolean yukluDegil) {
        List<String> parcalar = new ArrayList<>();
        if (yukluDegil) parcalar.add("yüklü değil");
        if (sonGirdiler.contains(paketAdi)) parcalar.add("kalıcı");
        for (String kimlik : korunanKanallar) {
            String ad = kimlik;
            if (sistemKanallari != null) {
                for (String k : sistemKanallari) {
                    int ayrac = k.indexOf('\n');
                    if (ayrac > 0 && k.substring(0, ayrac).equals(kimlik)) {
                        ad = k.substring(ayrac + 1);
                        break;
                    }
                }
            }
            parcalar.add("kanal: " + ad);
        }
        if (sonGirdiler.contains(Ortak.ONEK_SILINEMEZ + paketAdi)) parcalar.add("silme engelli");
        return parcalar.isEmpty() ? "ayar yok" : android.text.TextUtils.join("  ·  ", parcalar);
    }

    /**
     * Bir paketin tüm ayarları tek kartta: kalıcı bildirimler, her kanal, silmeyi engelle,
     * Başlat ve Listeden çıkar.
     */
    private LinearLayout paketKarti(PackageManager pm, String paketAdi, List<String> korunanKanallar,
            Set<String> girdiler, String[] sistemKanallari, boolean yukluDegil) {
        LinearLayout kart = new LinearLayout(this);
        kart.setOrientation(LinearLayout.VERTICAL);
        kart.setPadding(dp(12), dp(10), dp(12), dp(10));
        kart.setBackground(Tema.kartArkaPlani(this));

        boolean acik = acikKartlar.contains(paketAdi);
        TextView ad = new TextView(this);
        ad.setText((acik ? "▾ " : "▸ ") + kartAdi(pm, paketAdi)
                + (yukluDegil ? "" : "\n" + paketAdi));
        ad.setTypeface(Typeface.DEFAULT_BOLD);
        kart.addView(ad);
        TextView ozet = new TextView(this);
        ozet.setText(kartOzeti(paketAdi, korunanKanallar, sistemKanallari, yukluDegil));
        ozet.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        ozet.setAlpha(0.75f);
        kart.addView(ozet);

        // Ayrıntılar: anahtarlar ve düğmeler. Ada ya da özete dokununca açılır, kapanır.
        LinearLayout detay = new LinearLayout(this);
        detay.setOrientation(LinearLayout.VERTICAL);
        detay.setVisibility(acik ? View.VISIBLE : View.GONE);
        View.OnClickListener ac = v -> {
            if (acikKartlar.remove(paketAdi)) {
                detay.setVisibility(View.GONE);
                ad.setText("▸" + ad.getText().toString().substring(1));
            } else {
                acikKartlar.add(paketAdi);
                detay.setVisibility(View.VISIBLE);
                ad.setText("▾" + ad.getText().toString().substring(1));
            }
        };
        ad.setOnClickListener(ac);
        ozet.setOnClickListener(ac);
        if (yukluDegil) {
            detay.addView(aciklama("Bu cihazda yüklü değil; kurulunca koruma çalışır."));
        }

        detay.addView(anahtar("Kalıcı bildirimler", girdiler.contains(paketAdi), paketAdi));

        // Kanallar: sistemin bildirdiği kanallar ve listede olup artık sistemde görünmeyenler.
        // Sistemden gelen her öğe "kimlik\nad" biçiminde.
        List<String[]> kanallar = new ArrayList<>();
        Set<String> gorulen = new HashSet<>();
        if (sistemKanallari != null) {
            for (String k : sistemKanallari) {
                int ayrac = k.indexOf('\n');
                String kimlik = ayrac < 0 ? k : k.substring(0, ayrac);
                String kAd = ayrac < 0 ? k : k.substring(ayrac + 1);
                kanallar.add(new String[] {kimlik, kAd});
                gorulen.add(kimlik);
            }
        }
        for (String kimlik : korunanKanallar) {
            if (gorulen.add(kimlik)) kanallar.add(new String[] {kimlik, kimlik});
        }
        for (String[] k : kanallar) {
            String girdi = paketAdi + "/" + k[0];
            String yazi = "Kanal: " + k[1] + (k[1].equals(k[0]) ? "" : " (" + k[0] + ")");
            detay.addView(anahtar(yazi, girdiler.contains(girdi), girdi));
        }

        detay.addView(anahtar("Silmeyi engelle",
                girdiler.contains(Ortak.ONEK_SILINEMEZ + paketAdi), Ortak.ONEK_SILINEMEZ + paketAdi));

        Button son = new Button(this);
        son.setText("Son bildirimi geri getir");
        son.setOnClickListener(v -> komutGonder(Ortak.KOMUT_SON_BILDIRIM, Ortak.EK_PAKET, paketAdi));
        son.setEnabled(!yukluDegil);
        detay.addView(son);

        LinearLayout dugmeler = new LinearLayout(this);
        dugmeler.setOrientation(LinearLayout.HORIZONTAL);
        Button baslat = new Button(this);
        baslat.setText("Başlat");
        baslat.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Başlat: " + kartAdi(pm, paketAdi))
                .setMessage("Uygulama zorla durdurulacak, sonra ona telefon yeni açılmış gibi "
                        + "açılış yayını (BOOT_COMPLETED) gönderilecek. Kaydedilmemiş verisi "
                        + "varsa kaybolabilir.")
                .setPositiveButton("Başlat",
                        (p, w) -> komutGonder(Ortak.KOMUT_BASLAT, Ortak.EK_PAKET, paketAdi))
                .setNegativeButton("Vazgeç", null)
                .show());
        baslat.setEnabled(!yukluDegil);
        dugmeler.addView(baslat);
        Button cikar = new Button(this);
        cikar.setText("Listeden çıkar");
        cikar.setOnClickListener(v -> komutGonder(Ortak.KOMUT_PAKETI_CIKAR, Ortak.EK_PAKET, paketAdi));
        dugmeler.addView(cikar);
        detay.addView(dugmeler);
        kart.addView(detay);
        return kart;
    }

    /** Açık/kapalı anahtar; değişince girdi korunanlara eklenir ya da çıkarılır. */
    private Switch anahtar(String yazi, boolean acik, String girdi) {
        Switch s = new Switch(this);
        s.setText(yazi);
        s.setChecked(acik);
        s.setPadding(0, dp(4), 0, dp(4));
        s.setOnCheckedChangeListener((dugme, yeni) -> komutGonder(
                yeni ? Ortak.KOMUT_KORUNAN_EKLE : Ortak.KOMUT_KORUNAN_CIKAR, Ortak.EK_PAKET, girdi));
        return s;
    }

    /** NotificationListenerService.REASON_* kodunun kısa Türkçe karşılığı. */
    private static String nedenYazisi(int neden) {
        switch (neden) {
            case 2: return "kaydırıldı";
            case 3: return "tümünü temizle";
            case 8: return "uygulama sildi";
            case 9: return "uygulama tümünü sildi";
            default: return "silindi (" + neden + ")";
        }
    }

    // ---------------------------------------------------------------- dışa ve içe aktarma
    //
    // Dosya biçimi: düz metin, satır başına bir girdi ("paket", "paket/kanal", "silinemez:paket").
    // "#" ile başlayan satırlar açıklamadır. Dosya sistemin dosya seçicisiyle (SAF) seçilir;
    // uygulamanın depolama izni yok, yalnızca seçilen dosyaya erişir.

    private void disaAktarBaslat() {
        if (sonKorunanlar == null) {
            Toast.makeText(this, "Modül yanıt vermiyor, dışa aktarılacak liste yok",
                    Toast.LENGTH_LONG).show();
            return;
        }
        Intent niyet = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TITLE, "notificationtamer-korunanlar.txt");
        startActivityForResult(niyet, ISTEK_DISA_AKTAR);
    }

    private void iceAktarBaslat() {
        Intent niyet = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("text/*");
        startActivityForResult(niyet, ISTEK_ICE_AKTAR);
    }

    @Override
    protected void onActivityResult(int istek, int sonuc, Intent veri) {
        super.onActivityResult(istek, sonuc, veri);
        if (sonuc != RESULT_OK || veri == null || veri.getData() == null) return;
        Uri adres = veri.getData();
        if (istek == ISTEK_DISA_AKTAR) disaAktar(adres);
        else if (istek == ISTEK_ICE_AKTAR) iceAktarOnayla(adres);
    }

    private void disaAktar(Uri adres) {
        StringBuilder sb = new StringBuilder();
        sb.append("# Notification Tamer korunanlar listesi\n");
        sb.append("# ").append(new SimpleDateFormat("dd.MM.yyyy HH:mm", TURKCE).format(new Date()))
                .append(", ").append(android.os.Build.MANUFACTURER).append(' ')
                .append(android.os.Build.MODEL).append(", Android ")
                .append(android.os.Build.VERSION.RELEASE).append('\n');
        sb.append("# Satır başına bir girdi: paket, paket/kanal ya da silinemez:paket\n");
        String[] sirali = sonKorunanlar.clone();
        java.util.Arrays.sort(sirali);
        for (String g : sirali) sb.append(g).append('\n');
        try (java.io.OutputStream cikis = getContentResolver().openOutputStream(adres, "wt")) {
            cikis.write(sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            Toast.makeText(this, sirali.length + " girdi dışa aktarıldı", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Dışa aktarılamadı: " + e, Toast.LENGTH_LONG).show();
        }
    }

    private void iceAktarOnayla(Uri adres) {
        List<String> girdiler = new ArrayList<>();
        int gecersiz = 0;
        try (java.io.BufferedReader okuyucu = new java.io.BufferedReader(
                new java.io.InputStreamReader(getContentResolver().openInputStream(adres),
                        java.nio.charset.StandardCharsets.UTF_8))) {
            String satir;
            while ((satir = okuyucu.readLine()) != null) {
                String t = satir.trim();
                if (t.isEmpty() || t.startsWith("#")) continue;
                if (Ortak.gecerliGirdi(t)) girdiler.add(t); else gecersiz++;
            }
        } catch (Exception e) {
            Toast.makeText(this, "Dosya okunamadı: " + e, Toast.LENGTH_LONG).show();
            return;
        }
        if (girdiler.isEmpty()) {
            Toast.makeText(this, "Dosyada geçerli girdi yok", Toast.LENGTH_LONG).show();
            return;
        }
        String[] dizi = girdiler.toArray(new String[0]);
        int gecersizSayisi = gecersiz;
        yukluUygulamalariIste(yukluler -> iceAktarOzeti(dizi, gecersizSayisi, yukluler));
    }

    private static final int KIP_BIRLESTIR = 0;
    private static final int KIP_ESLESTIR = 1;
    private static final int KIP_DEGISTIR = 2;

    /**
     * İçe aktarma önizlemesi. Üstte kip seçilir, altında o kipin yapacağı değişiklikler satır
     * satır listelenir; her satır işaretlenerek ya da işareti kaldırılarak uygulanır ya da atlanır.
     *   Birleştir: dosyadaki girdiler eklenir, hiçbir şey çıkarılmaz.
     *   Eşleştir: dosyada geçen uygulamaların ayarları dosyadakiyle aynı yapılır (o uygulamanın
     *       dosyada olmayan girdileri çıkarılır); dosyada geçmeyen uygulamalara dokunulmaz.
     *   Değiştir: liste dosyadakiyle aynı olur.
     * Pencere yalnızca Uygula ya da Vazgeç ile kapanır.
     */
    private void iceAktarOzeti(String[] dizi, int gecersiz, List<UygulamaOgesi> yukluler) {
        if (sonKorunanlar == null) {
            Toast.makeText(this, "Modül yanıt vermiyor, içe aktarılamaz", Toast.LENGTH_LONG).show();
            return;
        }
        Set<String> yukluPaketler = new HashSet<>();
        for (UygulamaOgesi o : yukluler) yukluPaketler.add(o.paket);
        java.util.TreeSet<String> dosya = new java.util.TreeSet<>(java.util.Arrays.asList(dizi));
        java.util.TreeSet<String> mevcut =
                new java.util.TreeSet<>(java.util.Arrays.asList(sonKorunanlar));
        Set<String> dosyaPaketleri = new HashSet<>();
        for (String g : dosya) dosyaPaketleri.add(Ortak.girdiPaketi(g));

        LinearLayout kok = new LinearLayout(this);
        kok.setOrientation(LinearLayout.VERTICAL);
        kok.setPadding(dp(20), dp(8), dp(20), 0);

        TextView bilgi = new TextView(this);
        bilgi.setText("Dosyada " + dosya.size() + " girdi"
                + (gecersiz > 0 ? ", " + gecersiz + " geçersiz satır atlandı" : "")
                + ". Listede şu an " + mevcut.size() + " girdi var.");
        kok.addView(bilgi);

        android.widget.RadioGroup kipler = new android.widget.RadioGroup(this);
        kipler.setPadding(0, dp(8), 0, dp(4));
        String[][] kipYazilari = {
                {"Birleştir", "dosyadakiler eklenir, hiçbir şey çıkarılmaz"},
                {"Eşleştir", "dosyadaki uygulamaların ayarları dosyadakiyle aynı olur, diğer uygulamalara dokunulmaz"},
                {"Değiştir", "liste dosyadakiyle aynı olur"}};
        for (int i = 0; i < kipYazilari.length; i++) {
            android.widget.RadioButton r = new android.widget.RadioButton(this);
            r.setId(View.generateViewId());
            r.setTag(i);
            r.setText(kipYazilari[i][0] + ": " + kipYazilari[i][1]);
            kipler.addView(r);
            if (i == KIP_BIRLESTIR) r.setChecked(true);
        }
        kok.addView(kipler);

        TextView degisiklikBasligi = new TextView(this);
        degisiklikBasligi.setTypeface(Typeface.DEFAULT_BOLD);
        degisiklikBasligi.setPadding(0, dp(8), 0, dp(4));
        kok.addView(degisiklikBasligi);
        LinearLayout degisiklikler = new LinearLayout(this);
        degisiklikler.setOrientation(LinearLayout.VERTICAL);
        kok.addView(degisiklikler);

        ScrollView kaydirma = new ScrollView(this);
        kaydirma.addView(kok);

        // Her satır: işaret kutusu; etiketi girdiyi taşır. Ekleme mi çıkarma mı, ayrı listelerde.
        List<android.widget.CheckBox> eklemeKutulari = new ArrayList<>();
        List<android.widget.CheckBox> cikarmaKutulari = new ArrayList<>();

        AlertDialog pencere = new AlertDialog.Builder(this)
                .setTitle("İçe aktar")
                .setView(kaydirma)
                .setCancelable(false)
                .setPositiveButton("Uygula", null)
                .setNegativeButton("Vazgeç", (p, w) -> Toast.makeText(this,
                        "İçe aktarma iptal edildi", Toast.LENGTH_SHORT).show())
                .create();
        pencere.setCanceledOnTouchOutside(false);

        Runnable listeyiCiz = () -> {
            int kip = KIP_BIRLESTIR;
            View secili = kipler.findViewById(kipler.getCheckedRadioButtonId());
            if (secili != null && secili.getTag() instanceof Integer) kip = (Integer) secili.getTag();
            java.util.TreeSet<String> ekle = new java.util.TreeSet<>(dosya);
            ekle.removeAll(mevcut);
            java.util.TreeSet<String> cikar = new java.util.TreeSet<>();
            if (kip != KIP_BIRLESTIR) {
                for (String g : mevcut) {
                    if (dosya.contains(g)) continue;
                    if (kip == KIP_DEGISTIR || dosyaPaketleri.contains(Ortak.girdiPaketi(g))) {
                        cikar.add(g);
                    }
                }
            }
            degisiklikler.removeAllViews();
            eklemeKutulari.clear();
            cikarmaKutulari.clear();
            if (ekle.isEmpty() && cikar.isEmpty()) {
                degisiklikBasligi.setText("Değişiklik yok");
            } else {
                degisiklikBasligi.setText("Yapılacak değişiklikler (" + (ekle.size() + cikar.size())
                        + "). Uygulanmasını istemediğin satırın işaretini kaldır.");
            }
            for (String g : ekle) {
                android.widget.CheckBox k = new android.widget.CheckBox(this);
                k.setText("Ekle: " + g + (yukluPaketler.contains(Ortak.girdiPaketi(g))
                        ? "" : "  (yüklü değil)"));
                k.setTag(g);
                k.setChecked(true);
                degisiklikler.addView(k);
                eklemeKutulari.add(k);
            }
            for (String g : cikar) {
                android.widget.CheckBox k = new android.widget.CheckBox(this);
                k.setText("Çıkar: " + g);
                k.setTag(g);
                k.setChecked(true);
                degisiklikler.addView(k);
                cikarmaKutulari.add(k);
            }
            android.widget.Button uygula = pencere.getButton(AlertDialog.BUTTON_POSITIVE);
            if (uygula != null) uygula.setEnabled(!ekle.isEmpty() || !cikar.isEmpty());
        };
        kipler.setOnCheckedChangeListener((grup, kimlik) -> listeyiCiz.run());

        pencere.setOnShowListener(d -> {
            listeyiCiz.run();
            pencere.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                List<String> ekle = new ArrayList<>(), cikar = new ArrayList<>();
                for (android.widget.CheckBox k : eklemeKutulari) {
                    if (k.isChecked()) ekle.add((String) k.getTag());
                }
                for (android.widget.CheckBox k : cikarmaKutulari) {
                    if (k.isChecked()) cikar.add((String) k.getTag());
                }
                if (ekle.isEmpty() && cikar.isEmpty()) {
                    Toast.makeText(this, "Seçili değişiklik yok", Toast.LENGTH_SHORT).show();
                    return;
                }
                pencere.dismiss();
                iceAktarGonder(ekle.toArray(new String[0]), cikar.toArray(new String[0]));
            });
        });
        pencere.show();
    }

    private void iceAktarGonder(String[] eklenecek, String[] cikarilacak) {
        Intent niyet = new Intent(Ortak.KOMUT_ICE_AKTAR);
        niyet.setPackage("android");
        niyet.putExtra(Ortak.EK_EKLENECEK, eklenecek);
        niyet.putExtra(Ortak.EK_CIKARILACAK, cikarilacak);
        sendOrderedBroadcast(niyet, null, new BroadcastReceiver() {
            @Override
            public void onReceive(Context baglam, Intent i) {
                Bundle durum = getResultExtras(false);
                if (getResultCode() == 0 || durum == null) {
                    yanitYok();
                    return;
                }
                String ileti = getResultData();
                if (ileti != null) {
                    Toast.makeText(AnaEtkinlik.this, ileti, Toast.LENGTH_LONG).show();
                }
                ciz(durum);
            }
        }, new Handler(Looper.getMainLooper()), 0, null, null);
    }

    // ---------------------------------------------------------------- uygulama seçimi

    private static final class UygulamaOgesi {
        final String etiket;
        final String paket;

        UygulamaOgesi(String etiket, String paket) {
            this.etiket = etiket;
            this.paket = paket;
        }

        @Override
        public String toString() {
            return etiket + "\n" + paket;
        }
    }

    /**
     * Uygulama listesini sistem sürecindeki kancadan ister (Hide My Applist gibi gizleyiciler
     * o listeyi etkilemez). Kanca yanıt vermezse bu uygulamanın gördüğü listeye düşer.
     */
    private void uygulamaSec() {
        yukluUygulamalariIste(this::uygulamaSeciciGoster);
    }

    private void yukluUygulamalariIste(java.util.function.Consumer<List<UygulamaOgesi>> sonra) {
        Intent niyet = new Intent(Ortak.KOMUT_UYGULAMALAR);
        niyet.setPackage("android");
        sendOrderedBroadcast(niyet, null, new BroadcastReceiver() {
            @Override
            public void onReceive(Context baglam, Intent i) {
                Bundle durum = getResultExtras(false);
                String[] liste = durum == null ? null
                        : durum.getStringArray(Ortak.YANIT_UYGULAMALAR);
                List<UygulamaOgesi> tumu = new ArrayList<>();
                if (liste != null) {
                    for (String o : liste) {
                        int ayrac = o.indexOf('\n');
                        tumu.add(ayrac < 0 ? new UygulamaOgesi(o, o)
                                : new UygulamaOgesi(o.substring(ayrac + 1), o.substring(0, ayrac)));
                    }
                } else {
                    PackageManager pm = getPackageManager();
                    for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
                        tumu.add(new UygulamaOgesi(String.valueOf(ai.loadLabel(pm)), ai.packageName));
                    }
                }
                sonra.accept(tumu);
            }
        }, new Handler(Looper.getMainLooper()), 0, null, null);
    }

    private void uygulamaSeciciGoster(List<UygulamaOgesi> tumu) {
        Collator karsilastirici = Collator.getInstance(TURKCE);
        tumu.sort((a, b) -> karsilastirici.compare(a.etiket, b.etiket));

        LinearLayout kutu = new LinearLayout(this);
        kutu.setOrientation(LinearLayout.VERTICAL);
        kutu.setPadding(dp(16), dp(8), dp(16), 0);
        EditText arama = new EditText(this);
        arama.setHint("Ad ya da paket adı");
        arama.setSingleLine(true);
        kutu.addView(arama);
        ListView liste = new ListView(this);
        ArrayAdapter<UygulamaOgesi> uyarlayici =
                new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>(tumu));
        liste.setAdapter(uyarlayici);
        kutu.addView(liste, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(400)));

        AlertDialog pencere = new AlertDialog.Builder(this)
                .setTitle("Korunacak uygulama")
                .setView(kutu)
                .setNegativeButton("Vazgeç", null)
                .create();

        arama.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override
            public void afterTextChanged(Editable s) {
                String aranan = s.toString().trim().toLowerCase(TURKCE);
                uyarlayici.clear();
                for (UygulamaOgesi o : tumu) {
                    if (aranan.isEmpty() || o.etiket.toLowerCase(TURKCE).contains(aranan)
                            || o.paket.toLowerCase(Locale.ROOT).contains(aranan)) {
                        uyarlayici.add(o);
                    }
                }
            }
        });
        liste.setOnItemClickListener((ebeveyn, gorunum, konum, kimlik) -> {
            UygulamaOgesi o = uyarlayici.getItem(konum);
            pencere.dismiss();
            if (o != null) komutGonder(Ortak.KOMUT_KORUNAN_EKLE, Ortak.EK_PAKET, o.paket);
        });
        pencere.show();
    }

    // ---------------------------------------------------------------- görünüm yardımcıları

    private TextView baslik(String metin) {
        TextView t = new TextView(this);
        t.setText(metin);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(20), 0, dp(4));
        return t;
    }

    private TextView aciklama(String metin) {
        TextView t = new TextView(this);
        t.setText(metin);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        t.setAlpha(0.75f);
        t.setPadding(0, 0, 0, dp(6));
        return t;
    }

    private LinearLayout satir(String metin, String dugmeMetni, View.OnClickListener tiklama) {
        return satir(metin, dugmeMetni, tiklama, null, null);
    }

    private LinearLayout satir(String metin, String dugmeMetni, View.OnClickListener tiklama,
            String ikinciMetin, View.OnClickListener ikinciTiklama) {
        LinearLayout s = new LinearLayout(this);
        s.setOrientation(LinearLayout.HORIZONTAL);
        s.setGravity(Gravity.CENTER_VERTICAL);
        s.setPadding(dp(12), dp(8), dp(8), dp(8));
        s.setBackground(Tema.kartArkaPlani(this));
        LinearLayout.LayoutParams yer = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        yer.bottomMargin = dp(8);
        s.setLayoutParams(yer);
        TextView t = new TextView(this);
        t.setText(metin);
        s.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Button b = new Button(this);
        b.setText(dugmeMetni);
        b.setOnClickListener(tiklama);
        if (ikinciMetin == null) {
            s.addView(b);
            return s;
        }
        // İki düğme alt alta, metnin sağında.
        LinearLayout dugmeler = new LinearLayout(this);
        dugmeler.setOrientation(LinearLayout.VERTICAL);
        dugmeler.addView(b);
        Button b2 = new Button(this);
        b2.setText(ikinciMetin);
        b2.setOnClickListener(ikinciTiklama);
        dugmeler.addView(b2);
        s.addView(dugmeler);
        return s;
    }

    private static String etiket(PackageManager pm, String paket) {
        try {
            return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(paket, 0)));
        } catch (PackageManager.NameNotFoundException e) {
            return paket;
        }
    }

    private int dp(int deger) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, deger,
                getResources().getDisplayMetrics()));
    }
}
