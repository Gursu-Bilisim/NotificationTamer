package com.gursubilisim.notificationtamer;

/** Uygulama ile sistem sürecindeki kanca arasındaki ortak adlar. */
final class Ortak {
    private Ortak() {}

    /** Kancanın sürümü; uygulama ile kanca uyuşmazsa ekranda görünür. */
    static final int SURUM = 19;

    /** Komut yayınlarını göndermek için gereken imza izni. */
    static final String IZIN = "com.gursubilisim.notificationtamer.permission.COMMAND";

    // Komutlar (sıralı yayın, hedef paket "android")
    static final String KOMUT_DURUM = "com.gursubilisim.notificationtamer.DURUM";
    static final String KOMUT_KORUNAN_EKLE = "com.gursubilisim.notificationtamer.KORUNAN_EKLE";
    static final String KOMUT_KORUNAN_CIKAR = "com.gursubilisim.notificationtamer.KORUNAN_CIKAR";
    static final String KOMUT_GERI_GETIR = "com.gursubilisim.notificationtamer.GERI_GETIR";
    static final String KOMUT_BASLAT = "com.gursubilisim.notificationtamer.BASLAT";
    static final String KOMUT_SON_BILDIRIM = "com.gursubilisim.notificationtamer.SON_BILDIRIM";
    static final String KOMUT_UYGULAMALAR = "com.gursubilisim.notificationtamer.UYGULAMALAR";
    static final String KOMUT_ICE_AKTAR = "com.gursubilisim.notificationtamer.ICE_AKTAR";
    static final String KOMUT_PAKETI_CIKAR = "com.gursubilisim.notificationtamer.PAKETI_CIKAR";

    // Komut ekleri
    static final String EK_PAKET = "paket";
    static final String EK_KIMLIK = "kimlik";
    /** İçe aktarmada eklenecek ve çıkarılacak girdiler (String[]); kullanıcının onayladıkları. */
    static final String EK_EKLENECEK = "eklenecek";
    static final String EK_CIKARILACAK = "cikarilacak";

    /** Girdinin ait olduğu paket: "paket", "paket/kanal" ve "silinemez:paket" için "paket". */
    static String girdiPaketi(String g) {
        String p = g.startsWith(ONEK_SILINEMEZ) ? g.substring(ONEK_SILINEMEZ.length()) : g;
        int bolu = p.indexOf('/');
        return bolu < 0 ? p : p.substring(0, bolu);
    }

    /**
     * Korunanlar listesindeki geçerli bir girdi: "paket", "paket/kanal" ya da "silinemez:paket".
     * Paket adı Android kuralına uyar; kanal kimliği boşluk ve satır sonu dışında serbest.
     */
    static boolean gecerliGirdi(String g) {
        if (g == null) return false;
        String p = g.startsWith(ONEK_SILINEMEZ) ? g.substring(ONEK_SILINEMEZ.length()) : g;
        int bolu = p.indexOf('/');
        String paket = bolu < 0 ? p : p.substring(0, bolu);
        if (g.startsWith(ONEK_SILINEMEZ) && bolu >= 0) return false;
        if (!paket.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)*")) return false;
        if (bolu >= 0) {
            String kanal = p.substring(bolu + 1);
            return !kanal.isEmpty() && !kanal.matches(".*\\s.*");
        }
        return true;
    }

    /** Korunanlar listesinde uygulamanın kendi silmesini engelleyen girdinin öneki. */
    static final String ONEK_SILINEMEZ = "silinemez:";

    // Durum yanıtının ekleri
    static final String YANIT_SURUM = "surum";
    static final String YANIT_KANCALAR = "kancalar";
    static final String YANIT_KORUNANLAR = "korunanlar";
    /** true: liste bu açılışta okunamadı, değişiklikler kaydedilmiyor. */
    static final String YANIT_LISTE_KILITLI = "liste_kilitli";
    static final String YANIT_KAYIT_KIMLIK = "kayit_kimlik";
    static final String YANIT_KAYIT_PAKET = "kayit_paket";
    static final String YANIT_KAYIT_BASLIK = "kayit_baslik";
    static final String YANIT_KAYIT_METIN = "kayit_metin";
    static final String YANIT_KAYIT_KANAL = "kayit_kanal";
    static final String YANIT_KAYIT_NEDEN = "kayit_neden";
    /** Paket adı -> o paketin kanalları ("kimlik\nad"). */
    static final String YANIT_KANALLAR = "kanallar";
    /** Yüklü uygulamalar ("paket\netiket"), sistem sürecinden; uygulama gizleyicilerden etkilenmez. */
    static final String YANIT_UYGULAMALAR = "uygulamalar";
    /** Korunanlarda olup bu cihazda yüklü olmayan paketler. */
    static final String YANIT_YUKLU_OLMAYANLAR = "yuklu_olmayanlar";
    static final String YANIT_KAYIT_ZAMAN = "kayit_zaman";
    static final String YANIT_KAYIT_HAFIF = "kayit_hafif";
    static final String YANIT_KAYIT_KALICI = "kayit_kalici";
    static final String YANIT_GUNLUK = "gunluk";

    /**
     * Komut sonuçları dilden bağımsız gönderilir: SONUC_ONEKI, kod, sonra her değer için AYRAC ve değer.
     * Uygulama bunu kendi dilindeki metne çevirir (AnaEtkinlik.sonucYazisi). Önekle başlamayan sonuç
     * (beklenmeyen hata) olduğu gibi gösterilir.
     */
    static final char SONUC_ONEKI = '\u001E';
    static final char AYRAC = '\u001F';
    /** Değer: yeniden gönderilen bildirim sayısı. */
    static final String S_YENIDEN_GONDERILDI = "resent";
    static final String S_SILME_ENGELLENDI = "delete_blocked";
    static final String S_SILME_SERBEST = "delete_allowed";
    /** Değerler: eklenen, çıkarılan, geçersiz, yeniden gönderilen. */
    static final String S_ICE_AKTARILDI = "imported";
    static final String S_YUKLU_DEGIL = "not_installed";
    static final String S_BASLATILDI = "started";
    static final String S_ALICI_YOK = "no_receiver";
    /** Değer: hata. */
    static final String S_BASLATILAMADI = "start_failed";
    static final String S_GERI_GETIRILEMEDI = "restore_failed";
    /** Değer: bildirimin başlığı (boş olabilir). */
    static final String S_GERI_GETIRILDI = "restored";
    static final String S_SAKLI_YOK = "nothing_saved";
    /** Değer: yeniden gönderilen bildirim sayısı. */
    static final String S_CIKARILDI = "removed";
    static final String S_KAYIT_YOK = "record_not_found";
    /** Liste açılışta okunamadı; değişiklik yapılmadı. */
    static final String S_LISTE_KILITLI = "list_locked";

    static String sonuc(String kod, Object... degerler) {
        StringBuilder b = new StringBuilder().append(SONUC_ONEKI).append(kod);
        for (Object d : degerler) b.append(AYRAC).append(d);
        return b.toString();
    }

    /** Kanca yanıt verdiğinde sonuç kodu; yanıt yoksa 0 kalır. */
    static final int SONUC_TAMAM = 1;
    static final int SONUC_HATA = 2;
}
