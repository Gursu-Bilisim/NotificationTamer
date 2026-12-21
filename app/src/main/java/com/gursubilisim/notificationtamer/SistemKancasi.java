package com.gursubilisim.notificationtamer;

import android.app.Notification;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.service.notification.StatusBarNotification;
import android.util.AtomicFile;
import android.util.Pair;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;


/**
 * system_server içinde çalışan kancalar (LSPosed kapsamı: Sistem Çerçevesi).
 *
 * Android 16 (LineageOS 23) NotificationManagerService üzerinde dört kanca:
 * 1. fixNotification ve canBeNonDismissible: korunan paketlerin kalıcı (FLAG_ONGOING_EVENT)
 *    bildirimlerine FLAG_NO_DISMISS koyar. SystemUI bu bayraklı bildirimin kaydırılmasına izin
 *    vermez, onNotificationClear da onu iptal etmez. canBeNonDismissible küçük bir özel metot
 *    olduğu için önceden derlenmiş kodda fixNotification içine gömülmüş olabilir; kancası o
 *    durumda çağrılmaz. Bu yüzden bayrak fixNotification çıkışında da konur.
 * 2. cancelNotificationLocked: kullanıcının kaydırdığı (REASON_CANCEL) ya da "Tümünü temizle"
 *    ile sildiği (REASON_CANCEL_ALL) bildirimin tam kopyasını saklar.
 * 3. onBootPhase: komut alıcısını kaydeder.
 *
 * Geri getirme, saklanan kopyayı enqueueNotificationInternal ile uygulamanın kendi paketi ve
 * uid'iyle yeniden kuyruğa alır. Uygulama yeniden başlatılmaz.
 */
final class SistemKancasi {
    private SistemKancasi() {
    }

    /**
     * Kancalar kurulunca süreç genelinde konan işaret. İki giriş (ModernGiris, EskiGiris) ayrı
     * sınıf yükleyicilerinde olabilir; sistem özelliği hepsinde ortak, böylece kancalar bir kez kurulur.
     */
    private static final String KURULDU_OZELLIGI = "com.gursubilisim.notificationtamer.hooked";

    /** Kancaları kuran çerçeve bağlantısı; günlük de buradan çerçeveye yazılır. */
    private static volatile Kanca.Kancaci kancaci;

    private static final String NMS_SINIFI =
            "com.android.server.notification.NotificationManagerService";
    private static final String KAYIT_SINIFI =
            "com.android.server.notification.NotificationRecord";

    // NotificationListenerService.REASON_* (herkese açık sabitler)
    private static final int NEDEN_KAYDIRMA = 2;      // REASON_CANCEL
    private static final int NEDEN_TUMUNU_SIL = 3;    // REASON_CANCEL_ALL
    private static final int NEDEN_TIKLAMA = 1;       // REASON_CLICK
    private static final int NEDEN_UYGULAMA_SILDI = 8;          // REASON_APP_CANCEL
    private static final int NEDEN_UYGULAMA_HEPSINI_SILDI = 9;  // REASON_APP_CANCEL_ALL
    /** Korunanlar dosyasında uygulamanın kendi silmesini engelleyen girdinin öneki. */
    private static final String ONEK_SILINEMEZ = "silinemez:";

    // Notification.FLAG_NO_DISMISS gizli bir sabit; değeri Android 14'ten beri 0x2000.
    private static final int BAYRAK_KAYDIRILAMAZ = 0x00002000;
    // Notification.FLAG_AUTOGROUP_SUMMARY gizli; sistemin kendi oluşturduğu grup özeti.
    private static final int BAYRAK_OTOMATIK_GRUP_OZETI = 0x00000400;

    // SystemService.PHASE_THIRD_PARTY_APPS_CAN_START
    private static final int ASAMA_UCUNCU_TARAF = 600;

    private static final int AZAMI_KAYIT = 50;
    private static final int AZAMI_GUNLUK = 200;

    /**
     * Liste ve yedeği kendi klasöründe, ".list" uzantılı. Bazı root "optimizasyon" araçları açılışta
     * /data/system/*.txt ve *.log dosyalarını siliyor (bramble'da FDE.AI); 0.21.1'e kadarki .txt
     * dosyaları bu yüzden kayboluyordu.
     */
    private static final File KLASOR = new File("/data/system/notificationtamer");
    private static final File KORUNANLAR_DOSYASI = new File(KLASOR, "protected.list");
    /** 0.19.0 - 0.21.1 dosyaları; yeni dosya yoksa okunup taşınır, sonra silinir. */
    private static final File TXT_DOSYASI = new File("/data/system/notificationtamer_protected.txt");
    private static final File TXT_YEDEGI =
            new File("/data/system/notificationtamer_protected_backup.txt");
    /** 0.18 ve öncesinin (Bildirim Koruyucu) dosyası; yeni dosya yoksa bir kez okunup taşınır, silinmez. */
    private static final File ESKI_KORUNANLAR_DOSYASI =
            new File("/data/system/bildirimkoruyucu_korunanlar.txt");
    /**
     * Listenin kopyası: her başarılı okumada ve her kayıtta yazılır. Ana dosya yoksa ya da okunamazsa buradan okunur.
     * Adı ".bak" ile bitmemeli: AtomicFile "<ad>.bak" dosyasını kendi yarım kalmış yazmasının yedeği sayar.
     */
    private static final File YEDEK_DOSYASI = new File(KLASOR, "protected_backup.list");

    // Durum (system_server ömrü boyunca)
    private static volatile Object nms;
    private static Method kuyrugaAlMetodu;
    /** Bulunan enqueueNotificationInternal biçiminin parametre sayısı: 11, 10, 9 ya da 8. */
    private static int kuyrukBicimi;
    private static boolean aliciKayitli;
    private static boolean korunanlarYuklendi;
    /** Liste bu açılışta ne ana dosyadan ne yedekten okunabildi: dosyaların üstüne yazılmaz. */
    private static volatile boolean listeKilitli;
    private static long sonrakiKimlik = 1;

    private static final Set<String> korunanlar = new TreeSet<>();
    /** Kuyruğa almayı modül yaptığında true; fixNotification kancası uygulamanın gönderdiklerini ayırır. */
    private static final ThreadLocal<Boolean> bizGonderiyoruz = new ThreadLocal<>();
    /** Korunan paketlerin son gönderdiği bildirimin imzası (bayraklar, kanal); günlük için. */
    private static final java.util.Map<String, String> sonGonderimler = new java.util.HashMap<>();
    private static final LinkedList<Kayit> kayitlar = new LinkedList<>();
    private static final LinkedList<String> gunluk = new LinkedList<>();
    private static final StringBuilder kancaOzeti = new StringBuilder();

    /** Kaydırılmış bir bildirimin saklanan kopyası. */
    private static final class Kayit {
        final String kimlik;
        final StatusBarNotification sbn;
        final long zaman;
        final boolean hafif;
        final int neden;

        Kayit(String kimlik, StatusBarNotification sbn, long zaman, boolean hafif, int neden) {
            this.kimlik = kimlik;
            this.sbn = sbn;
            this.zaman = zaman;
            this.hafif = hafif;
            this.neden = neden;
        }
    }

    /** system_server açılırken girişlerden biri çağırır. */
    static void kur(ClassLoader yukleyici, Kanca.Kancaci k) {
        synchronized (System.class) {
            String onceki = System.getProperty(KURULDU_OZELLIGI);
            if (onceki != null) {
                k.gunluk("Hooks already installed through " + onceki + "; skipping " + k.cerceve());
                return;
            }
            System.setProperty(KURULDU_OZELLIGI, k.cerceve());
        }
        kancaci = k;
        synchronized (kancaOzeti) {
            kancaOzeti.append("Framework: ").append(k.cerceve());
        }
        Class<?> nmsSinifi;
        try {
            nmsSinifi = Yansima.sinif(NMS_SINIFI, yukleyici);
        } catch (Throwable t) {
            yaz("NotificationManagerService not found: " + t);
            return;
        }
        yaz("Loaded into system_server, version " + Ortak.SURUM + ", " + k.cerceve());

        kancaDuzelt(nmsSinifi);
        kancaKaydirilamaz(nmsSinifi);
        kancaIptal(nmsSinifi, yukleyici);
        kancaUygulamaSilmesi(nmsSinifi);
        kancaAcilis(nmsSinifi);
        kuyrugaAlMetodunuBul(nmsSinifi);
    }

    // ---------------------------------------------------------------- kancalar

    /** fixNotification(Notification notification, String pkg, ...) çıkışında bayrağı koyar. */
    private static void kancaDuzelt(Class<?> nmsSinifi) {
        try {
            int s = hepsiniKancala(nmsSinifi,
                    "fixNotification", new Kanca.Isleyici() {
                        @Override
                        void sonra(Kanca.Cagri param) {
                            if (param.hata != null || param.arg.length < 2) return;
                            if (!(param.arg[0] instanceof Notification)
                                    || !(param.arg[1] instanceof String)) return;
                            Notification n = (Notification) param.arg[0];
                            String paket = (String) param.arg[1];
                            if (!korunuyorMu(paket)) return;
                            boolean kanalKorunuyor = kanalKorunuyorMu(paket, n.getChannelId());
                            if (kanalKorunuyor) {
                                // Korunan kanaldaki her bildirim kalıcı yapılır: kaydırılamaz,
                                // dokununca kapanmaz. Uygulama yine güncelleyebilir ve silebilir.
                                n.flags |= Notification.FLAG_ONGOING_EVENT
                                        | Notification.FLAG_NO_CLEAR;
                                n.flags &= ~Notification.FLAG_AUTO_CANCEL;
                            }
                            if (kaliciMi(n.flags)
                                    && (kanalKorunuyor || paketKorunuyorMu(paket))) {
                                n.flags |= BAYRAK_KAYDIRILAMAZ;
                            }
                            if (!Boolean.TRUE.equals(bizGonderiyoruz.get())) {
                                Object id = param.arg.length > 3 ? param.arg[3] : "?";
                                Object etiket = param.arg.length > 2 ? param.arg[2] : null;
                                // Sık güncellenen bildirimler (CPU, pil ölçerleri) günlüğü
                                // doldurmasın: yalnızca bayraklar ya da kanal değişince yaz.
                                String anahtar = paket + "|" + etiket + "|" + id;
                                String imza = n.flags + "|" + n.getChannelId();
                                String onceki;
                                synchronized (sonGonderimler) {
                                    onceki = sonGonderimler.put(anahtar, imza);
                                }
                                if (!imza.equals(onceki)) {
                                    yaz("App posted: " + paket + " id=" + id + " "
                                            + ozetle(n));
                                }
                            }
                        }
                    });
            ozet("fixNotification", s);
        } catch (Throwable t) {
            ozet("fixNotification", 0);
            yaz("fixNotification hook failed: " + t);
        }
    }

    private static void kancaKaydirilamaz(Class<?> nmsSinifi) {
        try {
            int s = hepsiniKancala(nmsSinifi,
                    "canBeNonDismissible", new Kanca.Isleyici() {
                        @Override
                        void sonra(Kanca.Cagri param) {
                            if (param.hata != null || Boolean.TRUE.equals(param.sonuc)) {
                                return;
                            }
                            Object ilk = param.arg.length > 0 ? param.arg[0] : null;
                            if (!(ilk instanceof ApplicationInfo)) {
                                return;
                            }
                            String paket = ((ApplicationInfo) ilk).packageName;
                            if (paketKorunuyorMu(paket)) {
                                param.sonucAyarla(true);
                            }
                        }
                    });
            if (s == 0 && android.os.Build.VERSION.SDK_INT < 34) {
                synchronized (kancaOzeti) {
                    if (kancaOzeti.length() > 0) kancaOzeti.append('\n');
                    kancaOzeti.append("– canBeNonDismissible (absent before Android 14, not needed)");
                }
            } else {
                ozet("canBeNonDismissible", s);
            }
        } catch (Throwable t) {
            ozet("canBeNonDismissible", 0);
            yaz("canBeNonDismissible hook failed: " + t);
        }
    }

    /**
     * cancelNotificationLocked'ın iki biçimi var; kısa olan uzun olanı çağırır. Yalnızca en çok
     * parametreli olanı kancalanır, böylece her iptal bir kez yakalanır. Beklenen biçim:
     * (NotificationRecord r, boolean sendDelete, int reason, ...).
     */
    private static void kancaIptal(Class<?> nmsSinifi, ClassLoader yukleyici) {
        try {
            Class<?> kayitSinifi = Yansima.sinif(KAYIT_SINIFI, yukleyici);
            Method secilen = null;
            for (Method m : nmsSinifi.getDeclaredMethods()) {
                if (!m.getName().equals("cancelNotificationLocked")) continue;
                Class<?>[] p = m.getParameterTypes();
                if (p.length < 3 || p[0] != kayitSinifi || p[1] != boolean.class
                        || p[2] != int.class) continue;
                if (secilen == null || p.length > secilen.getParameterTypes().length) {
                    secilen = m;
                }
            }
            if (secilen == null) {
                ozet("cancelNotificationLocked", 0);
                yaz("cancelNotificationLocked not found in the expected form");
                return;
            }
            kancaci.kancala(secilen, new Kanca.Isleyici() {
                @Override
                void once(Kanca.Cagri param) {
                    int neden = (Integer) param.arg[2];
                    try {
                        StatusBarNotification sbn = (StatusBarNotification)
                                sbnAl(param.arg[0]);
                        if (neden == NEDEN_KAYDIRMA || neden == NEDEN_TUMUNU_SIL) {
                            kaydet(sbn.clone(), neden);
                        } else if (korunuyorMu(sbn.getPackageName())) {
                            Notification bil = sbn.getNotification();
                            boolean ozetBildirim = (bil.flags & (Notification.FLAG_GROUP_SUMMARY
                                    | BAYRAK_OTOMATIK_GRUP_OZETI)) != 0;
                            if (neden != NEDEN_TIKLAMA && !ozetBildirim && (kaliciMi(bil.flags)
                                    || kanalKorunuyorMu(sbn.getPackageName(), bil.getChannelId()))) {
                                // Uygulamanın kendi sildiği kalıcı bildirim de geri getirilebilsin.
                                kaydet(sbn.clone(), neden);
                            } else {
                                yaz("Removed (reason " + nedenAdi(neden) + "): "
                                        + sbn.getPackageName() + " id=" + sbn.getId() + " "
                                        + ozetle(bil));
                            }
                        }
                    } catch (Throwable t) {
                        yaz("Could not process removed notification: " + t);
                    }
                }
            });
            ozet("cancelNotificationLocked/" + secilen.getParameterTypes().length, 1);
        } catch (Throwable t) {
            ozet("cancelNotificationLocked", 0);
            yaz("cancelNotificationLocked hook failed: " + t);
        }
    }

    /**
     * Uygulamanın kendi silmesini engelleme ("silinemez:paket" girdisi).
     *
     * Uygulama bildirimini silince sistem iki yoldan birinden geçer:
     *   Tek bildirim (neden REASON_APP_CANCEL, 8): cancelNotification(...) bir
     *       CancelNotificationRunnable oluşturur, iş işleyicide (Handler) run() ile yapılır.
     *       cancelNotification'ın kısa biçimi uzununu çağırıyor ve uzun biçim önceden derlenmiş
     *       kodda kısanın içine gömülebiliyor (BaikalOS'ta kanca hiç çağrılmadı). Bu yüzden
     *       kanca run() üzerinde: Runnable arayüzüyle çağrıldığı için gömülmez. Nesnenin
     *       mMustNotHaveFlags alanı değiştirilir.
     *   Tümü (neden REASON_APP_CANCEL_ALL, 9): cancelAllNotificationsInt(callingUid, callingPid,
     *       pkg, channelId, mustHaveFlags, mustNotHaveFlags, userId, reason) parametresi.
     * İkisinde de mustNotHaveFlags'e FLAG_NO_DISMISS eklenir. Sistem silmeyi gerçekte yaparken bu
     * bayrağı taşıyan bildirimi atlar. Bu bayrağı yalnızca korunan bildirimler (bir de medya ve
     * arama bildirimleri) taşıdığı için uygulamanın diğer bildirimleri normal silinir.
     * Sistem FGS bildirimlerini cancelAll'a karşı aynı yolla korur.
     */
    private static void kancaUygulamaSilmesi(Class<?> nmsSinifi) {
        // Tek bildirim: CancelNotificationRunnable.run()
        try {
            Class<?> isSinifi = Yansima.sinif(
                    NMS_SINIFI + "$CancelNotificationRunnable", nmsSinifi.getClassLoader());
            Method calistir = isSinifi.getDeclaredMethod("run");
            kancaci.kancala(calistir, new Kanca.Isleyici() {
                @Override
                void once(Kanca.Cagri param) {
                    Object is = param.nesne;
                    int neden = Yansima.tamsayiAlani(is, "mReason");
                    if (neden != NEDEN_UYGULAMA_SILDI && neden != NEDEN_UYGULAMA_HEPSINI_SILDI) {
                        return;
                    }
                    String paket = (String) Yansima.nesneAlani(is, "mPkg");
                    if (!silinemezMi(paket)) return;
                    int id = Yansima.tamsayiAlani(is, "mId");
                    String etiket = (String) Yansima.nesneAlani(is, "mTag");
                    int durum = silmeDurumu(paket, etiket, id);
                    if (durum == SILME_HEDEF_YOK) return;
                    if (durum == SILME_KANALDA_BASKASI_VAR) {
                        yaz("App removal allowed, a newer protected notification exists in the "
                                + "same channel: " + paket + " id=" + id);
                        return;
                    }
                    try {
                        if (!silmeKosulunuDaralt(is)) return;
                    } catch (Throwable t) {
                        yaz("Could not block app removal (" + paket + "): " + t);
                        return;
                    }
                    yaz("App removal blocked (reason " + nedenAdi(neden)
                            + "): " + paket + " id=" + id);
                }
            });
            ozet("CancelNotificationRunnable.run", 1);
        } catch (Throwable t) {
            ozet("CancelNotificationRunnable.run", 0);
            yaz("CancelNotificationRunnable.run hook failed: " + t);
        }

        // Tümü: cancelAllNotificationsInt
        int kurulan = 0;
        for (Method m : nmsSinifi.getDeclaredMethods()) {
            Class<?>[] p = m.getParameterTypes();
            final int paketSira, bayrakSira, nedenSira, kimlikSira;
            if (m.getName().equals("cancelAllNotificationsInt") && p.length == 8
                    && p[2] == String.class && p[5] == int.class && p[7] == int.class) {
                paketSira = 2; bayrakSira = 5; nedenSira = 7; kimlikSira = -1;
            } else {
                continue;
            }
            try {
                kancaci.kancala(m, new Kanca.Isleyici() {
                    @Override
                    void once(Kanca.Cagri param) {
                        int neden = (Integer) param.arg[nedenSira];
                        if (neden != NEDEN_UYGULAMA_SILDI && neden != NEDEN_UYGULAMA_HEPSINI_SILDI) {
                            return;
                        }
                        String paket = (String) param.arg[paketSira];
                        if (!silinemezMi(paket)) return;
                        param.arg[bayrakSira] = (Integer) param.arg[bayrakSira]
                                | BAYRAK_KAYDIRILAMAZ;
                        yaz("App removal blocked (reason "
                                + nedenAdi(neden) + "): " + paket
                                + (kimlikSira >= 0 ? " id=" + param.arg[kimlikSira] : " all"));
                    }
                });
                kurulan++;
                ozet(m.getName() + "/" + p.length, 1);
            } catch (Throwable t) {
                yaz(m.getName() + " hook failed: " + t);
            }
        }
        if (kurulan == 0) {
            ozet("cancelAllNotificationsInt", 0);
            yaz("cancelAllNotificationsInt not found in the expected form");
        }
    }

    private static final int SILME_HEDEF_YOK = 0;
    private static final int SILME_ENGELLE = 1;
    private static final int SILME_KANALDA_BASKASI_VAR = 2;

    /**
     * Uygulamanın tek bildirim silmesi için karar.
     * SILME_HEDEF_YOK: silinmek istenen bildirim yok ya da korunmuyor (FLAG_NO_DISMISS yok).
     * SILME_KANALDA_BASKASI_VAR: aynı paketin aynı kanalında daha sonra gönderilmiş başka bir
     *     korunan bildirim var (gösterilen ya da gönderilmek üzere kuyrukta); silinen eski durum demek (Brevent "not started" -> "working").
     *     Silmeye izin verilir, böylece kanalda yalnızca son durum kalır.
     * SILME_ENGELLE: kanaldaki en yeni korunan bildirim; silme engellenir. Brevent açılınca
     *     bütün kimliklerini sırayla siliyor; en yeni olan bu yüzden kalır, eskiler gider.
     * Karar run() içinde, silme gerçekten yapılmadan hemen önce verildiği için o anki listeye göre.
     */
    private static int silmeDurumu(String paket, String etiket, int id) {
        if (nms == null) return SILME_HEDEF_YOK;
        Object kilit = Yansima.nesneAlani(nms, "mNotificationLock");
        synchronized (kilit) {
            List<?> etkinler = (List<?>) Yansima.nesneAlani(nms, "mNotificationList");
            StatusBarNotification hedef = null;
            for (Object r : etkinler) {
                StatusBarNotification sbn =
                        (StatusBarNotification) sbnAl(r);
                if (paket.equals(sbn.getPackageName()) && sbn.getId() == id
                        && java.util.Objects.equals(etiket, sbn.getTag())) {
                    hedef = sbn;
                    break;
                }
            }
            if (hedef == null
                    || (hedef.getNotification().flags & BAYRAK_KAYDIRILAMAZ) == 0) {
                return SILME_HEDEF_YOK;
            }
            String kanal = hedef.getNotification().getChannelId();
            long hedefZamani = hedef.getPostTime();
            // Daha yeni bildirim henüz kuyrukta olabilir: bildirim asistanı açıkken sistem gönderimi
            // 200 ms geciktirir (DELAY_FOR_ASSISTANT_TIME), silme ise hemen çalışır. Brevent yeni
            // durumu gönderip hemen eskisini sildiğinde yeni durum o an mEnqueuedNotifications'ta.
            List<Object> adaylar = new ArrayList<>(etkinler);
            Object kuyruk = Yansima.nesneAlani(nms, "mEnqueuedNotifications");
            if (kuyruk instanceof List) adaylar.addAll((List<?>) kuyruk);
            for (Object r : adaylar) {
                StatusBarNotification sbn =
                        (StatusBarNotification) sbnAl(r);
                if (!paket.equals(sbn.getPackageName())) continue;
                // Hedefin kendisi ya da kuyruktaki güncellemesi sayılmaz.
                if (sbn.getId() == id && java.util.Objects.equals(etiket, sbn.getTag())) continue;
                Notification bil = sbn.getNotification();
                if ((bil.flags & BAYRAK_KAYDIRILAMAZ) != 0
                        && java.util.Objects.equals(kanal, bil.getChannelId())
                        && sbn.getPostTime() > hedefZamani) {
                    return SILME_KANALDA_BASKASI_VAR;
                }
            }
            return SILME_ENGELLE;
        }
    }

    /**
     * CancelNotificationRunnable'ın silme koşuluna "FLAG_NO_DISMISS taşımasın" ekler.
     * Android 16: koşul int mMustNotHaveFlags alanında; bayrak eklenir.
     * Android 17: alan kaldırıldı, yerine FlagChecker (apply(int flags) ile tek metotlu gizli
     * arayüz) türünde mFlagChecker geldi. Özgün denetleyici, önce FLAG_NO_DISMISS'e bakan bir
     * vekille (Proxy) sarılır. Koşul zaten varsa false döner (günlüğe yazılmaz).
     */
    private static boolean silmeKosulunuDaralt(Object is) throws Exception {
        java.lang.reflect.Field alan = Yansima.alanVarsa(is.getClass(),
                "mMustNotHaveFlags");
        if (alan != null) {
            int bayraklar = Yansima.tamsayiAlani(is, "mMustNotHaveFlags");
            if ((bayraklar & BAYRAK_KAYDIRILAMAZ) != 0) return false;
            Yansima.tamsayiAlaniYaz(is, "mMustNotHaveFlags", bayraklar | BAYRAK_KAYDIRILAMAZ);
            return true;
        }
        java.lang.reflect.Field denetleyiciAlani = Yansima.alan(is.getClass(),
                "mFlagChecker");
        Object ozgun = denetleyiciAlani.get(is);
        if (ozgun != null && java.lang.reflect.Proxy.isProxyClass(ozgun.getClass())) return false;
        Class<?> arayuz = denetleyiciAlani.getType();
        Object vekil = java.lang.reflect.Proxy.newProxyInstance(arayuz.getClassLoader(),
                new Class<?>[] {arayuz}, (nesne, metot, argumanlar) -> {
                    switch (metot.getName()) {
                        case "apply": {
                            int bayraklar = (Integer) argumanlar[0];
                            if ((bayraklar & BAYRAK_KAYDIRILAMAZ) != 0) return false;
                            if (ozgun == null) return true;
                            return metot.invoke(ozgun, argumanlar);
                        }
                        case "hashCode": return System.identityHashCode(nesne);
                        case "equals": return nesne == argumanlar[0];
                        case "toString": return "NotificationTamer.FlagChecker";
                        default: return metot.invoke(ozgun, argumanlar);
                    }
                });
        denetleyiciAlani.set(is, vekil);
        return true;
    }

    private static void kancaAcilis(Class<?> nmsSinifi) {
        try {
            int s = hepsiniKancala(nmsSinifi, "onBootPhase",
                    new Kanca.Isleyici() {
                        @Override
                        void sonra(Kanca.Cagri param) {
                            if (param.hata != null) return;
                            nms = param.nesne;
                            int asama = (Integer) param.arg[0];
                            if (asama >= ASAMA_UCUNCU_TARAF) {
                                aliciyiKaydet();
                            }
                        }
                    });
            ozet("onBootPhase", s);
        } catch (Throwable t) {
            ozet("onBootPhase", 0);
            yaz("onBootPhase hook failed: " + t);
        }
    }

    /**
     * Tercih: sessiz parametreli biçim (pkg, opPkg, uid, pid, tag, id, notification, userId,
     * postSilently, byForegroundService, isAppProvided). Geri getirilen bildirim ses ve titreşim
     * yapmaz. Yoksa postSilently olmayan biçim.
     */
    /**
     * enqueueNotificationInternal biçimleri (parametre sayısı):
     *   11: pkg, opPkg, uid, pid, tag, id, notification, userId, postSilently,
     *       byForegroundService, isAppProvided                       (Android 16, 17)
     *   10: ... userId, byForegroundService, isAppProvided           (Android 16, sessiz değil)
     *    9: ... userId, postSilently                                  (Android 11)
     *    8: ... userId                                                (Android 9, 10)
     * Sessiz biçim yoksa bildirime FLAG_ONLY_ALERT_ONCE konur.
     */
    private static void kuyrugaAlMetodunuBul(Class<?> nmsSinifi) {
        Class<?>[] temel = {String.class, String.class, int.class, int.class, String.class,
                int.class, Notification.class, int.class};
        Class<?>[][] ekler = {
                {boolean.class, boolean.class, boolean.class},
                {boolean.class, boolean.class},
                {boolean.class},
                {}};
        Method m = null;
        for (Class<?>[] ek : ekler) {
            Class<?>[] tur = new Class<?>[temel.length + ek.length];
            System.arraycopy(temel, 0, tur, 0, temel.length);
            System.arraycopy(ek, 0, tur, temel.length, ek.length);
            m = Yansima.metotTamVarsa(nmsSinifi, "enqueueNotificationInternal", tur);
            if (m != null) {
                kuyrukBicimi = tur.length;
                break;
            }
        }
        kuyrugaAlMetodu = m;
        if (m == null) {
            ozet("enqueueNotificationInternal", 0);
            yaz("enqueueNotificationInternal not found; restore will not work");
        } else {
            ozet("enqueueNotificationInternal/" + kuyrukBicimi, 1);
        }
    }

    // ---------------------------------------------------------------- komut alıcısı

    private static synchronized void aliciyiKaydet() {
        if (aliciKayitli || nms == null) return;
        try {
            Context baglam = (Context) Yansima.cagir(nms, "getContext");
            HandlerThread is = new HandlerThread("NotificationTamer");
            is.start();
            IntentFilter filtre = new IntentFilter();
            filtre.addAction(Ortak.KOMUT_DURUM);
            filtre.addAction(Ortak.KOMUT_KORUNAN_EKLE);
            filtre.addAction(Ortak.KOMUT_KORUNAN_CIKAR);
            filtre.addAction(Ortak.KOMUT_GERI_GETIR);
            filtre.addAction(Ortak.KOMUT_BASLAT);
            filtre.addAction(Ortak.KOMUT_SON_BILDIRIM);
            filtre.addAction(Ortak.KOMUT_UYGULAMALAR);
            filtre.addAction(Ortak.KOMUT_ICE_AKTAR);
            filtre.addAction(Ortak.KOMUT_PAKETI_CIKAR);
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                baglam.registerReceiver(new KomutAlicisi(), filtre, Ortak.IZIN,
                        new Handler(is.getLooper()), Context.RECEIVER_EXPORTED);
            } else {
                baglam.registerReceiver(new KomutAlicisi(), filtre, Ortak.IZIN,
                        new Handler(is.getLooper()));
            }
            aliciKayitli = true;
            yaz("Command receiver registered");
        } catch (Throwable t) {
            yaz("Could not register command receiver: " + t);
        }
    }

    private static final class KomutAlicisi extends BroadcastReceiver {
        @Override
        public void onReceive(Context baglam, Intent niyet) {
            String komut = niyet.getAction();
            String paket = niyet.getStringExtra(Ortak.EK_PAKET);
            try {
                boolean silinemezGirdisi = paket != null && paket.startsWith(ONEK_SILINEMEZ);
                boolean listeyiDegistirir = Ortak.KOMUT_KORUNAN_EKLE.equals(komut)
                        || Ortak.KOMUT_KORUNAN_CIKAR.equals(komut)
                        || Ortak.KOMUT_ICE_AKTAR.equals(komut)
                        || Ortak.KOMUT_PAKETI_CIKAR.equals(komut);
                if (listeyiDegistirir && listeKilitliMi()) {
                    setResultData(Ortak.sonuc(Ortak.S_LISTE_KILITLI));
                } else if (Ortak.KOMUT_KORUNAN_EKLE.equals(komut) && bosDegil(paket)) {
                    korunanDegistir(paket, true);
                    setResultData(silinemezGirdisi
                            ? Ortak.sonuc(Ortak.S_SILME_ENGELLENDI)
                            : Ortak.sonuc(Ortak.S_YENIDEN_GONDERILDI, yenidenGonder(paket)));
                } else if (Ortak.KOMUT_KORUNAN_CIKAR.equals(komut) && bosDegil(paket)) {
                    korunanDegistir(paket, false);
                    setResultData(silinemezGirdisi
                            ? Ortak.sonuc(Ortak.S_SILME_SERBEST)
                            : Ortak.sonuc(Ortak.S_YENIDEN_GONDERILDI, yenidenGonder(paket)));
                } else if (Ortak.KOMUT_ICE_AKTAR.equals(komut)) {
                    setResultData(iceAktar(niyet.getStringArrayExtra(Ortak.EK_EKLENECEK),
                            niyet.getStringArrayExtra(Ortak.EK_CIKARILACAK)));
                } else if (Ortak.KOMUT_SON_BILDIRIM.equals(komut) && bosDegil(paket)) {
                    setResultData(sonBildirimiGeriGetir(paket));
                } else if (Ortak.KOMUT_BASLAT.equals(komut) && bosDegil(paket)) {
                    setResultData(baslat(baglam, paket));
                } else if (Ortak.KOMUT_PAKETI_CIKAR.equals(komut) && bosDegil(paket)) {
                    setResultData(paketiCikar(paket));
                } else if (Ortak.KOMUT_GERI_GETIR.equals(komut)) {
                    setResultData(geriGetir(niyet.getStringExtra(Ortak.EK_KIMLIK)));
                }
                Bundle yanit = durumPaketi();
                if (Ortak.KOMUT_UYGULAMALAR.equals(komut)) {
                    yanit.putStringArray(Ortak.YANIT_UYGULAMALAR, uygulamaListesi(baglam));
                }
                setResultExtras(yanit);
                setResultCode(Ortak.SONUC_TAMAM);
            } catch (Throwable t) {
                yaz("Command " + komut + " failed: " + t);
                setResultData(String.valueOf(t));
                setResultCode(Ortak.SONUC_HATA);
            }
        }
    }

    // ---------------------------------------------------------------- korunan paketler

    /*
     * Korunanlar listesinde iki tür girdi var:
     *   "paket"        : paketin kalıcı (ONGOING, FGS ya da NO_CLEAR) bildirimleri kaydırılamaz.
     *   "paket/kanal"  : o kanaldaki her bildirim kalıcı yapılır ve kaydırılamaz.
     * Paket adında "/" olamaz; girdi ilk "/" işaretinden bölünür.
     */

    /** Paket için herhangi bir girdi (paket ya da paket/kanal) var mı. */
    private static boolean korunuyorMu(String paket) {
        if (paket == null) return false;
        synchronized (korunanlar) {
            if (!korunanlarYuklendi) korunanlariYukle();
            if (korunanlar.contains(paket)) return true;
            String onek = paket + "/";
            for (String g : korunanlar) {
                if (g.startsWith(onek)) return true;
            }
            return false;
        }
    }

    private static boolean silinemezMi(String paket) {
        if (paket == null) return false;
        synchronized (korunanlar) {
            if (!korunanlarYuklendi) korunanlariYukle();
            return korunanlar.contains(ONEK_SILINEMEZ + paket);
        }
    }

    private static boolean paketKorunuyorMu(String paket) {
        synchronized (korunanlar) {
            if (!korunanlarYuklendi) korunanlariYukle();
            return korunanlar.contains(paket);
        }
    }

    private static boolean kanalKorunuyorMu(String paket, String kanal) {
        if (paket == null || kanal == null) return false;
        synchronized (korunanlar) {
            if (!korunanlarYuklendi) korunanlariYukle();
            return korunanlar.contains(paket + "/" + kanal);
        }
    }

    private static void korunanDegistir(String paket, boolean ekle) {
        synchronized (korunanlar) {
            if (!korunanlarYuklendi) korunanlariYukle();
            if (listeKilitli) {
                yaz("Protected list is locked, change ignored: " + paket);
                return;
            }
            boolean degisti = ekle ? korunanlar.add(paket) : korunanlar.remove(paket);
            if (degisti) {
                korunanlariKaydet();
                yaz((ekle ? "Added to protected: " : "Removed from protected: ") + paket);
            }
        }
    }

    /**
     * İçe aktarma: uygulama dosyayı okuyup kullanıcıya değişiklikleri gösterir, kullanıcının
     * onayladığı eklemeler ve çıkarmalar buraya gelir. Geçersiz girdiler atlanır. Dosya bir kez
     * yazılır; değişen paket ve kanalların gösterilen bildirimleri yeniden gönderilir.
     */
    private static String iceAktar(String[] eklenecek, String[] cikarilacak) {
        List<String> eklenen = new ArrayList<>(), cikarilan = new ArrayList<>();
        int gecersiz = 0;
        synchronized (korunanlar) {
            if (!korunanlarYuklendi) korunanlariYukle();
            if (cikarilacak != null) {
                for (String g : cikarilacak) {
                    if (g != null && korunanlar.remove(g.trim())) cikarilan.add(g.trim());
                }
            }
            if (eklenecek != null) {
                for (String g : eklenecek) {
                    String t = g == null ? "" : g.trim();
                    if (!Ortak.gecerliGirdi(t)) {
                        gecersiz++;
                        continue;
                    }
                    if (korunanlar.add(t)) eklenen.add(t);
                }
            }
            if (!eklenen.isEmpty() || !cikarilan.isEmpty()) korunanlariKaydet();
        }
        yaz("Imported: " + eklenen.size() + " added " + eklenen + ", " + cikarilan.size()
                + " removed " + cikarilan + (gecersiz > 0 ? ", " + gecersiz + " invalid skipped" : ""));
        int gonderilen = 0;
        List<String> degisen = new ArrayList<>(eklenen);
        degisen.addAll(cikarilan);
        for (String g : degisen) {
            if (!g.startsWith(ONEK_SILINEMEZ)) gonderilen += yenidenGonder(g);
        }
        return Ortak.sonuc(Ortak.S_ICE_AKTARILDI, eklenen.size(), cikarilan.size(), gecersiz, gonderilen);
    }

    /** korunanlar kilidi tutulurken çağrılır. */
    private static void korunanlariYukle() {
        korunanlarYuklendi = true;
        if (dosyaVar(KORUNANLAR_DOSYASI)) {
            try {
                korunanlar.addAll(dosyaOku(KORUNANLAR_DOSYASI));
                yaz("Protected list loaded: " + korunanlar);
                yedekYaz();
                return;
            } catch (Throwable t) {
                yaz("Could not read protected list file: " + t);
            }
            if (yedektenYukle()) {
                korunanlariKaydet();
                return;
            }
            listeKilitli = true;
            yaz("Protected list locked for this boot: changes are not saved so the file is not"
                    + " overwritten. Reboot the phone.");
            return;
        }
        if (!dosyaVar(YEDEK_DOSYASI)) {
            // Eski konumlar, yeniden eskiye. Bildirim Koruyucu dosyası yerinde bırakılır.
            for (File eski : new File[] {TXT_DOSYASI, TXT_YEDEGI, ESKI_KORUNANLAR_DOSYASI}) {
                if (!dosyaVar(eski)) continue;
                List<String> okunan;
                try {
                    okunan = dosyaOku(eski);
                } catch (Throwable t) {
                    yaz("Could not read old protected list file " + eski + ": " + t);
                    continue;
                }
                korunanlar.addAll(okunan);
                korunanlariKaydet();
                yaz("Old list moved from " + eski + " to " + KORUNANLAR_DOSYASI + ": " + korunanlar);
                if (KORUNANLAR_DOSYASI.exists()) {
                    for (File txt : new File[] {TXT_DOSYASI, TXT_YEDEGI}) {
                        new AtomicFile(txt).delete();
                    }
                }
                return;
            }
        }
        if (dosyaVar(YEDEK_DOSYASI)) {
            yaz("Protected list file " + KORUNANLAR_DOSYASI + " is missing");
            if (yedektenYukle()) {
                korunanlariKaydet();
            } else {
                listeKilitli = true;
                yaz("Protected list locked for this boot. Reboot the phone.");
            }
        }
    }

    /** AtomicFile yarım kalmış yazmada ana dosyayı "<ad>.bak" olarak bırakabilir; okurken onu geri koyar. */
    private static boolean dosyaVar(File f) {
        return f.exists() || new File(f.getPath() + ".bak").exists();
    }

    private static List<String> dosyaOku(File f) throws java.io.IOException {
        List<String> liste = new ArrayList<>();
        try (FileInputStream g = new AtomicFile(f).openRead()) {
            java.io.ByteArrayOutputStream tampon = new java.io.ByteArrayOutputStream();
            byte[] parca = new byte[4096];
            int okunan;
            while ((okunan = g.read(parca)) > 0) tampon.write(parca, 0, okunan);
            for (String satir : new String(tampon.toByteArray(), StandardCharsets.UTF_8).split("\n")) {
                String p = satir.trim();
                if (!p.isEmpty()) liste.add(p);
            }
        }
        return liste;
    }

    /** korunanlar kilidi tutulurken çağrılır. */
    private static boolean yedektenYukle() {
        if (!dosyaVar(YEDEK_DOSYASI)) {
            yaz("No backup of the protected list");
            return false;
        }
        try {
            List<String> yedek = dosyaOku(YEDEK_DOSYASI);
            korunanlar.addAll(yedek);
            yaz("Protected list restored from backup " + YEDEK_DOSYASI + ": " + korunanlar);
            return true;
        } catch (Throwable t) {
            yaz("Could not read backup of the protected list: " + t);
            return false;
        }
    }

    /** korunanlar kilidi tutulurken çağrılır. */
    private static void yedekYaz() {
        if (!dosyaYaz(YEDEK_DOSYASI)) yaz("Could not write backup of the protected list");
    }

    /** korunanlar kilidi tutulurken çağrılır. */
    private static void korunanlariKaydet() {
        if (listeKilitli) return;
        if (!dosyaYaz(KORUNANLAR_DOSYASI)) {
            yaz("Could not write protected list file");
            return;
        }
        yedekYaz();
    }

    /** korunanlar kilidi tutulurken çağrılır. */
    private static boolean dosyaYaz(File f) {
        AtomicFile dosya = new AtomicFile(f);
        FileOutputStream c = null;
        try {
            File klasor = f.getParentFile();
            if (klasor != null && !klasor.isDirectory() && !klasor.mkdirs()) {
                throw new java.io.IOException("Could not create " + klasor);
            }
            c = dosya.startWrite();
            StringBuilder sb = new StringBuilder();
            for (String p : korunanlar) sb.append(p).append('\n');
            c.write(sb.toString().getBytes(StandardCharsets.UTF_8));
            dosya.finishWrite(c);
            return true;
        } catch (Throwable t) {
            if (c != null) dosya.failWrite(c);
            yaz("Write failed for " + f + ": " + t);
            return false;
        }
    }

    /** Listeyi yükler; bu açılışta okunamadıysa true. */
    private static boolean listeKilitliMi() {
        synchronized (korunanlar) {
            if (!korunanlarYuklendi) korunanlariYukle();
            return listeKilitli;
        }
    }

    /**
     * Paketin şu an gösterilen kalıcı bildirimlerini aynı kimlikle yeniden kuyruğa alır.
     * Sistem bayrakları yeniden hesaplar: korunan pakette FLAG_NO_DISMISS eklenir,
     * korumadan çıkarılan pakette kaldırılır.
     */
    private static int yenidenGonder(String girdi) {
        int bolu = girdi.indexOf('/');
        String paket = bolu < 0 ? girdi : girdi.substring(0, bolu);
        String kanal = bolu < 0 ? null : girdi.substring(bolu + 1);
        List<StatusBarNotification> liste = new ArrayList<>();
        Object kilit = Yansima.nesneAlani(nms, "mNotificationLock");
        synchronized (kilit) {
            List<?> etkinler = (List<?>) Yansima.nesneAlani(nms, "mNotificationList");
            for (Object r : etkinler) {
                StatusBarNotification sbn =
                        (StatusBarNotification) sbnAl(r);
                Notification bil = sbn.getNotification();
                boolean uygun = kanal == null ? kaliciMi(bil.flags)
                        : kanal.equals(bil.getChannelId());
                if (paket.equals(sbn.getPackageName()) && uygun) {
                    liste.add(sbn.clone());
                }
            }
        }
        int sayi = 0;
        for (StatusBarNotification sbn : liste) {
            if (kuyrugaAl(sbn, false)) sayi++;
        }
        return sayi;
    }

    // ---------------------------------------------------------------- başlat, çıkar, kanallar

    /**
     * Uygulamayı zorla durdurur ve ona açılış yayınlarını (LOCKED_BOOT_COMPLETED, BOOT_COMPLETED)
     * gönderir; telefon yeni açılmış gibi. Zorla durdurma uygulamanın bildirimlerini de siler.
     * Uygulamanın başka uid ile çalışan süreçleri (Brevent sunucusu gibi) bundan etkilenmez.
     */
    private static String baslat(Context baglam, String paket) {
        try {
            baglam.getPackageManager().getApplicationInfo(paket, 0);
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return Ortak.sonuc(Ortak.S_YUKLU_DEGIL);
        }
        try {
            android.app.ActivityManager am = baglam.getSystemService(android.app.ActivityManager.class);
            Yansima.cagir(am, "forceStopPackage", paket);
            yaz("Start: " + paket + " force stopped");
            android.content.pm.PackageManager pm = baglam.getPackageManager();
            int uid = pm.getApplicationInfo(paket, 0).uid;
            android.os.UserHandle kullanici = android.os.UserHandle.getUserHandleForUid(uid);
            int alici = 0;
            for (String eylem : new String[] {Intent.ACTION_LOCKED_BOOT_COMPLETED,
                    Intent.ACTION_BOOT_COMPLETED}) {
                Intent niyet = new Intent(eylem).setPackage(paket)
                        .addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES
                                | Intent.FLAG_RECEIVER_FOREGROUND);
                List<android.content.pm.ResolveInfo> alicilar =
                        pm.queryBroadcastReceivers(niyet, 0);
                StringBuilder adlar = new StringBuilder();
                for (android.content.pm.ResolveInfo ri : alicilar) {
                    if (ri.activityInfo != null) adlar.append(' ').append(ri.activityInfo.name);
                }
                alici += alicilar.size();
                baglam.sendBroadcastAsUser(niyet, kullanici);
                yaz("Start: " + eylem.substring(eylem.lastIndexOf('.') + 1) + " sent, "
                        + alicilar.size() + " receiver(s)" + adlar);
            }
            return Ortak.sonuc(alici > 0 ? Ortak.S_BASLATILDI : Ortak.S_ALICI_YOK);
        } catch (Throwable t) {
            yaz("Start failed (" + paket + "): " + t);
            return Ortak.sonuc(Ortak.S_BASLATILAMADI, t);
        }
    }

    /**
     * Paketin silinen bildirimlerinden en yenisini geri getirir: kalıcı olan ya da korunan bir
     * kanalda bulunan, grup özeti olmayan. Aynı kimlikli eski kopyalar atlanır.
     */
    private static String sonBildirimiGeriGetir(String paket) {
        for (Kayit k : tumKayitlar()) {
            if (!paket.equals(k.sbn.getPackageName())) continue;
            Notification bil = k.sbn.getNotification();
            if ((bil.flags & (Notification.FLAG_GROUP_SUMMARY | BAYRAK_OTOMATIK_GRUP_OZETI)) != 0) {
                continue;
            }
            boolean kanalda = kanalKorunuyorMu(paket, bil.getChannelId());
            if (!kaliciMi(bil.flags) && !kanalda) continue;
            if (!kuyrugaAl(k.sbn, kaliciMi(bil.flags))) return Ortak.sonuc(Ortak.S_GERI_GETIRILEMEDI);
            yaz("Last notification restored: " + paket + " id=" + k.sbn.getId()
                    + (k.hafif ? " (light copy)" : ""));
            return Ortak.sonuc(Ortak.S_GERI_GETIRILDI, metinAl(bil.extras, Notification.EXTRA_TITLE));
        }
        return Ortak.sonuc(Ortak.S_SAKLI_YOK);
    }

    /**
     * Yüklü bütün uygulamalar, sistem sürecinin paket yöneticisinden. Uygulama tarafındaki liste
     * Hide My Applist gibi gizleyicilerden etkilenebilir; buradaki etkilenmez.
     */
    private static String[] uygulamaListesi(Context baglam) {
        android.content.pm.PackageManager pm = baglam.getPackageManager();
        List<android.content.pm.ApplicationInfo> uygulamalar = pm.getInstalledApplications(0);
        String[] sonuc = new String[uygulamalar.size()];
        for (int i = 0; i < sonuc.length; i++) {
            android.content.pm.ApplicationInfo ai = uygulamalar.get(i);
            CharSequence etiket;
            try {
                etiket = ai.loadLabel(pm);
            } catch (Throwable t) {
                etiket = ai.packageName;
            }
            sonuc[i] = ai.packageName + "\n" + etiket;
        }
        return sonuc;
    }

    /** Paketin tüm girdilerini (paket, paket/kanal, silinemez:paket) çıkarır. */
    private static String paketiCikar(String paket) {
        List<String> silinecek = new ArrayList<>();
        synchronized (korunanlar) {
            if (!korunanlarYuklendi) korunanlariYukle();
            for (String g : korunanlar) {
                if (g.equals(paket) || g.startsWith(paket + "/")
                        || g.equals(ONEK_SILINEMEZ + paket)) {
                    silinecek.add(g);
                }
            }
        }
        for (String g : silinecek) korunanDegistir(g, false);
        // Kalıcı bildirimlerdeki FLAG_NO_DISMISS kalksın diye yeniden gönder.
        int sayi = yenidenGonder(paket);
        return Ortak.sonuc(Ortak.S_CIKARILDI, sayi);
    }

    /** Korunan her paketin bildirim kanalları: paket -> ["kimlik\nad", ...]. */
    private static Bundle kanalPaketi() {
        Bundle b = new Bundle();
        if (nms == null) return b;
        Set<String> paketler = new TreeSet<>();
        synchronized (korunanlar) {
            if (!korunanlarYuklendi) korunanlariYukle();
            for (String g : korunanlar) {
                String p = g.startsWith(ONEK_SILINEMEZ) ? g.substring(ONEK_SILINEMEZ.length()) : g;
                int bolu = p.indexOf('/');
                paketler.add(bolu < 0 ? p : p.substring(0, bolu));
            }
        }
        try {
            Context baglam = (Context) Yansima.cagir(nms, "getContext");
            Object servis = Yansima.nesneAlani(nms, "mService");
            List<String> yukluOlmayanlar = new ArrayList<>();
            for (String paket : paketler) {
                int uid;
                try {
                    uid = baglam.getPackageManager().getApplicationInfo(paket, 0).uid;
                } catch (android.content.pm.PackageManager.NameNotFoundException e) {
                    // Yüklü değil: girdi bekler, uygulama kurulunca koruma kendiliğinden çalışır.
                    yukluOlmayanlar.add(paket);
                    continue;
                }
                try {
                    Object dilim = Yansima.cagir(servis,
                            "getNotificationChannelsForPackage", paket, uid, false);
                    List<?> liste = (List<?>) Yansima.cagir(dilim, "getList");
                    List<String> ogeler = new ArrayList<>();
                    for (Object o : liste) {
                        android.app.NotificationChannel k = (android.app.NotificationChannel) o;
                        ogeler.add(k.getId() + "\n" + k.getName());
                    }
                    b.putStringArray(paket, ogeler.toArray(new String[0]));
                } catch (Throwable t) {
                    yaz("Could not read channels (" + paket + "): " + t);
                }
            }
            b.putStringArray(Ortak.YANIT_YUKLU_OLMAYANLAR, yukluOlmayanlar.toArray(new String[0]));
        } catch (Throwable t) {
            yaz("Could not read channels: " + t);
        }
        return b;
    }

    // ---------------------------------------------------------------- kaydırılanlar

    private static void kaydet(StatusBarNotification sbn, int neden) {
        synchronized (kayitlar) {
            if (kayitlar.size() >= AZAMI_KAYIT) kayitlar.removeFirst();
            kayitlar.addLast(new Kayit("t" + (sonrakiKimlik++), sbn,
                    System.currentTimeMillis(), false, neden));
        }
        yaz((neden == NEDEN_KAYDIRMA ? "Swiped: "
                : neden == NEDEN_TUMUNU_SIL ? "Clear all: "
                : "Saved (reason " + nedenAdi(neden) + "): ")
                + sbn.getPackageName() + " id=" + sbn.getId()
                + (sbn.getTag() != null ? " tag=" + sbn.getTag() : "")
                + " " + ozetle(sbn.getNotification()));
    }

    /**
     * Modülün sakladıkları ve sistemin bildirim geçmişi arşivindeki kaydırılmışlar, yeniden
     * eskiye. Arşiv yalnızca Ayarlar'da bildirim geçmişi açıksa tutulur ve büyük simge ile
     * özel görünümleri çıkarılmış hafif kopyalardır. Modül kurulmadan önce kaydırılanlara
     * yalnızca oradan ulaşılabilir.
     */
    private static List<Kayit> tumKayitlar() {
        List<Kayit> sonuc = new ArrayList<>();
        Set<String> gorulen = new LinkedHashSet<>();
        synchronized (kayitlar) {
            Iterator<Kayit> it = kayitlar.descendingIterator();
            while (it.hasNext()) {
                Kayit k = it.next();
                sonuc.add(k);
                gorulen.add(k.sbn.getKey() + "@" + k.sbn.getPostTime());
            }
        }
        if (nms == null) return sonuc;
        try {
            Object arsiv = Yansima.nesneAlani(nms, "mArchive");
            // Android 16: ayrı mBufferLock nesnesi; daha eskilerde sistem arşivin kendisiyle kilitler.
            Object kilit = Yansima.alanVarsa(arsiv.getClass(), "mBufferLock") != null
                    ? Yansima.nesneAlani(arsiv, "mBufferLock") : arsiv;
            List<Pair<?, ?>> kopya = new ArrayList<>();
            synchronized (kilit) {
                java.util.Deque<?> tampon =
                        (java.util.Deque<?>) Yansima.nesneAlani(arsiv, "mBuffer");
                Iterator<?> it = tampon.descendingIterator();
                while (it.hasNext()) {
                    Object o = it.next();
                    // Android 9 ve 10 arşivi silinme nedenini tutmaz (öğe doğrudan bildirim); atlanır.
                    if (o instanceof Pair) kopya.add((Pair<?, ?>) o);
                }
            }
            for (Pair<?, ?> p : kopya) {
                StatusBarNotification sbn = (StatusBarNotification) p.first;
                int neden = (Integer) p.second;
                if (neden != NEDEN_KAYDIRMA && neden != NEDEN_TUMUNU_SIL) continue;
                String anahtar = sbn.getKey() + "@" + sbn.getPostTime();
                if (!gorulen.add(anahtar)) continue;
                sonuc.add(new Kayit("a" + anahtar, sbn, sbn.getPostTime(), true, neden));
            }
        } catch (Throwable t) {
            yaz("Could not read notification history: " + t);
        }
        return sonuc;
    }

    private static String geriGetir(String kimlik) {
        if (kimlik == null) return Ortak.sonuc(Ortak.S_KAYIT_YOK);
        Kayit bulunan = null;
        for (Kayit k : tumKayitlar()) {
            if (k.kimlik.equals(kimlik)) {
                bulunan = k;
                break;
            }
        }
        if (bulunan == null) return Ortak.sonuc(Ortak.S_KAYIT_YOK);
        if (!kuyrugaAl(bulunan.sbn, kaliciMi(bulunan.sbn.getNotification().flags))) {
            return Ortak.sonuc(Ortak.S_GERI_GETIRILEMEDI);
        }
        yaz("Restored: " + bulunan.sbn.getPackageName() + " id=" + bulunan.sbn.getId()
                + (bulunan.hafif ? " (light copy)" : ""));
        return Ortak.sonuc(Ortak.S_GERI_GETIRILDI, "");
    }

    /**
     * Bildirimi uygulamanın kendi paketi ve uid'iyle, sessizce yeniden kuyruğa alır.
     *
     * kaliciYap: kalıcı bir bildirim geri getirilirken FLAG_ONGOING_EVENT ve FLAG_NO_CLEAR konur,
     * FLAG_AUTO_CANCEL kaldırılır. Ön plan hizmeti bildiriminde kalıcılık uygulamanın koyduğu
     * bayraktan değil FLAG_FOREGROUND_SERVICE'ten gelir; hizmet artık o bildirime bağlı değilse
     * sistem bu bayrağı siler ve kopya sıradan, dokununca kapanan bir bildirime döner.
     */
    private static boolean kuyrugaAl(StatusBarNotification sbn, boolean kaliciYap) {
        if (nms == null || kuyrugaAlMetodu == null) {
            yaz("Cannot enqueue: service or method missing");
            return false;
        }
        Notification n = sbn.getNotification().clone();
        if (kaliciYap) {
            n.flags |= Notification.FLAG_ONGOING_EVENT | Notification.FLAG_NO_CLEAR;
            n.flags &= ~Notification.FLAG_AUTO_CANCEL;
        }
        yaz("Enqueuing: " + sbn.getPackageName() + " " + ozetle(n));
        bizGonderiyoruz.set(true);
        try {
            Object[] temel = {sbn.getPackageName(), sbn.getOpPkg(), sbn.getUid(), ilkPid(sbn),
                    sbn.getTag(), sbn.getId(), n, sbn.getUserId()};
            Object[] ek;
            switch (kuyrukBicimi) {
                case 11: ek = new Object[] {true /* postSilently */,
                        false /* byForegroundService */, true /* isAppProvided */}; break;
                case 10: ek = new Object[] {false /* byForegroundService */,
                        true /* isAppProvided */}; break;
                case 9: ek = new Object[] {true /* postSilently */}; break;
                default: ek = new Object[0]; break;
            }
            if (kuyrukBicimi == 10 || kuyrukBicimi == 8) {
                n.flags |= Notification.FLAG_ONLY_ALERT_ONCE;
            }
            Object[] argumanlar = new Object[temel.length + ek.length];
            System.arraycopy(temel, 0, argumanlar, 0, temel.length);
            System.arraycopy(ek, 0, argumanlar, temel.length, ek.length);
            kuyrugaAlMetodu.invoke(nms, argumanlar);
            return true;
        } catch (java.lang.reflect.InvocationTargetException e) {
            yaz("Enqueue error (" + sbn.getPackageName() + "): " + e.getCause());
        } catch (Throwable t) {
            yaz("Enqueue error (" + sbn.getPackageName() + "): " + t);
        } finally {
            bizGonderiyoruz.set(false);
        }
        return false;
    }

    /**
     * NotificationListenerService.REASON_* kodları. Yalnızca emin olunanlar adlandırıldı;
     * diğerleri sayı olarak yazılır.
     */
    private static String nedenAdi(int neden) {
        switch (neden) {
            case 1: return "1 CLICK";
            case 2: return "2 CANCEL";
            case 3: return "3 CANCEL_ALL";
            case 8: return "8 APP_CANCEL";
            case 9: return "9 APP_CANCEL_ALL";
            case 10: return "10 LISTENER_CANCEL";
            case 11: return "11 LISTENER_CANCEL_ALL";
            default: return String.valueOf(neden);
        }
    }

    /** NotificationRecord'un bildirimi: Android 11 ve sonrası getSbn(), 9 ve 10'da sbn alanı. */
    private static StatusBarNotification sbnAl(Object kayit) {
        try {
            return (StatusBarNotification) Yansima.cagir(kayit, "getSbn");
        } catch (NoSuchMethodError e) {
            return (StatusBarNotification) Yansima.nesneAlani(kayit, "sbn");
        }
    }

    /** StatusBarNotification.getInitialPid() gizli API; uygulama SDK'sında yok, yansımayla okunur. */
    private static int ilkPid(StatusBarNotification sbn) {
        try {
            return (Integer) Yansima.cagir(sbn, "getInitialPid");
        } catch (Throwable t) {
            return 0;
        }
    }

    /**
     * Kalıcı sayılan bildirim: uygulamanın kalıcı işaretlediği (FLAG_ONGOING_EVENT) ya da bir ön
     * plan hizmetine bağlı olan (FLAG_FOREGROUND_SERVICE; sistem buna FLAG_NO_CLEAR ekler).
     * Ön plan hizmeti bildirimleri çoğunlukla FLAG_ONGOING_EVENT taşımaz.
     */
    private static boolean kaliciMi(int bayraklar) {
        return (bayraklar & (Notification.FLAG_ONGOING_EVENT | Notification.FLAG_FOREGROUND_SERVICE
                | Notification.FLAG_NO_CLEAR)) != 0;
    }

    /** Günlük için: bayraklar, özel görünümler ve metin alanları. */
    private static String ozetle(Notification n) {
        StringBuilder sb = new StringBuilder();
        sb.append("flags=0x").append(Integer.toHexString(n.flags)).append(" [");
        if ((n.flags & Notification.FLAG_ONGOING_EVENT) != 0) sb.append(" ONGOING");
        if ((n.flags & Notification.FLAG_NO_CLEAR) != 0) sb.append(" NO_CLEAR");
        if ((n.flags & Notification.FLAG_FOREGROUND_SERVICE) != 0) sb.append(" FGS");
        if ((n.flags & Notification.FLAG_AUTO_CANCEL) != 0) sb.append(" AUTO_CANCEL");
        if ((n.flags & BAYRAK_KAYDIRILAMAZ) != 0) sb.append(" NO_DISMISS");
        sb.append(" ]");
        sb.append(" channel=").append(n.getChannelId());
        sb.append(" contentView=").append(n.contentView != null ? "yes" : "no");
        sb.append(" bigContentView=").append(n.bigContentView != null ? "yes" : "no");
        Bundle e = n.extras;
        if (e != null) {
            sb.append(" title=\"").append(metinAl(e, Notification.EXTRA_TITLE)).append('"');
            sb.append(" text=\"").append(metinAl(e, Notification.EXTRA_TEXT)).append('"');
            sb.append(" subText=\"").append(metinAl(e, Notification.EXTRA_SUB_TEXT)).append('"');
            String sablon = e.getString(Notification.EXTRA_TEMPLATE);
            if (sablon != null) sb.append(" template=").append(sablon);
        }
        return sb.toString();
    }

    // ---------------------------------------------------------------- durum yanıtı

    private static Bundle durumPaketi() {
        Bundle b = new Bundle();
        b.putInt(Ortak.YANIT_SURUM, Ortak.SURUM);
        synchronized (kancaOzeti) {
            b.putString(Ortak.YANIT_KANCALAR, kancaOzeti.toString());
        }
        synchronized (korunanlar) {
            if (!korunanlarYuklendi) korunanlariYukle();
            b.putStringArray(Ortak.YANIT_KORUNANLAR, korunanlar.toArray(new String[0]));
            b.putBoolean(Ortak.YANIT_LISTE_KILITLI, listeKilitli);
        }
        List<Kayit> liste = tumKayitlar();
        int n = liste.size();
        String[] kimlik = new String[n], paket = new String[n], baslik = new String[n],
                metin = new String[n], kanal = new String[n];
        long[] zaman = new long[n];
        boolean[] hafif = new boolean[n], kalici = new boolean[n];
        int[] nedenler = new int[n];
        for (int i = 0; i < n; i++) {
            Kayit k = liste.get(i);
            Notification bil = k.sbn.getNotification();
            kimlik[i] = k.kimlik;
            paket[i] = k.sbn.getPackageName();
            baslik[i] = metinAl(bil.extras, Notification.EXTRA_TITLE);
            metin[i] = metinAl(bil.extras, Notification.EXTRA_TEXT);
            kanal[i] = bil.getChannelId();
            zaman[i] = k.zaman;
            hafif[i] = k.hafif;
            nedenler[i] = k.neden;
            kalici[i] = kaliciMi(bil.flags);
        }
        b.putStringArray(Ortak.YANIT_KAYIT_KIMLIK, kimlik);
        b.putStringArray(Ortak.YANIT_KAYIT_PAKET, paket);
        b.putStringArray(Ortak.YANIT_KAYIT_BASLIK, baslik);
        b.putStringArray(Ortak.YANIT_KAYIT_METIN, metin);
        b.putStringArray(Ortak.YANIT_KAYIT_KANAL, kanal);
        b.putLongArray(Ortak.YANIT_KAYIT_ZAMAN, zaman);
        b.putBooleanArray(Ortak.YANIT_KAYIT_HAFIF, hafif);
        b.putBooleanArray(Ortak.YANIT_KAYIT_KALICI, kalici);
        b.putIntArray(Ortak.YANIT_KAYIT_NEDEN, nedenler);
        b.putBundle(Ortak.YANIT_KANALLAR, kanalPaketi());
        synchronized (gunluk) {
            b.putStringArray(Ortak.YANIT_GUNLUK, gunluk.toArray(new String[0]));
        }
        return b;
    }

    private static String metinAl(Bundle ekler, String anahtar) {
        if (ekler == null) return "";
        CharSequence cs = ekler.getCharSequence(anahtar);
        return cs == null ? "" : cs.toString();
    }

    // ---------------------------------------------------------------- yardımcılar

    /** Sınıfta bu adla tanımlı bütün metotları kancalar; kancalanan sayısını döndürür. */
    private static int hepsiniKancala(Class<?> sinif, String ad, Kanca.Isleyici isleyici)
            throws Throwable {
        int sayi = 0;
        for (Method m : sinif.getDeclaredMethods()) {
            if (!m.getName().equals(ad)) continue;
            kancaci.kancala(m, isleyici);
            sayi++;
        }
        return sayi;
    }

    private static boolean bosDegil(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private static void ozet(String kanca, int sayi) {
        synchronized (kancaOzeti) {
            if (kancaOzeti.length() > 0) kancaOzeti.append('\n');
            kancaOzeti.append(sayi > 0 ? "✓ " : "✗ ").append(kanca);
            if (sayi > 1) kancaOzeti.append(" (").append(sayi).append(" methods)");
        }
    }

    private static void yaz(String ileti) {
        Kanca.Kancaci k = kancaci;
        if (k != null) k.gunluk(ileti);
        String satir = new SimpleDateFormat("dd.MM HH:mm:ss", Locale.ROOT).format(new Date())
                + "  " + ileti;
        synchronized (gunluk) {
            if (gunluk.size() >= AZAMI_GUNLUK) gunluk.removeFirst();
            gunluk.addLast(satir);
        }
    }
}
