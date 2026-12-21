# Notification Tamer

Gürsu Bilişim (https://gursubilisim.com). Kaynak: https://github.com/Gursu-Bilisim/NotificationTamer.
Lisans: GPL-3.0 (`LICENSE`). 0.18 ve öncesinde adı Bildirim Koruyucu,
paketi `tr.kerem.bildirimkoruyucu` idi.

LSPosed modülü. Android 14'ten beri kalıcı (ongoing) bildirimler sağa kaydırılarak kaldırılabiliyor.
Kaldırılan bildirim, uygulama onu yeniden göndermedikçe geri gelmiyor. Brevent gibi bazı
uygulamalar kapatılıp açıldığında bile bildirimi yeniden göndermiyor. Modül iki iş yapar:

1. **Koruma.** Seçilen uygulamaların kalıcı bildirimlerine sistem `FLAG_NO_DISMISS` bayrağını koyar.
   Kalıcı sayılan: `FLAG_ONGOING_EVENT`, `FLAG_FOREGROUND_SERVICE` ya da `FLAG_NO_CLEAR` taşıyan bildirim.
   Ön plan hizmeti bildirimleri çoğunlukla yalnızca son ikisini taşır (sistem FGS bildirimine `FLAG_NO_CLEAR` ekler).
   Kanal korumasında (`paket/kanal` girdisi) o kanaldaki her bildirime `FLAG_ONGOING_EVENT` ve `FLAG_NO_CLEAR`
   konur, `FLAG_AUTO_CANCEL` kaldırılır: bildirim kaydırılamaz ve dokununca kapanmaz. Uygulamanın kendi
   güncellemesi ve silmesi engellenmez; sunucu durunca uygulama bildirimi kaldırabilir.
   Silmeyi engelle (`silinemez:paket` girdisi) seçilirse uygulamanın korunan bildirimlerini kendisinin
   kaldırması da engellenir (8 APP_CANCEL, 9 APP_CANCEL_ALL). Uygulama bildirimi yine güncelleyebilir.
   Aynı kanalda daha yeni korunan bildirim varsa eskinin silinmesine izin verilir; kanalda son durum kalır.
   Bedeli: uygulama durduğunda bildirim son durumu göstermeye devam eder.
   SystemUI bu bayraklı bildirimin kaydırılmasına izin vermez, sistem de kaydırma isteğini reddeder.
   Medya ve arama bildirimleri Android 14 ve sonrasında zaten bu bayrağı alıyor; modül aynı yolu
   seçilen paketlere açar.
2. **Geri getirme.** Kaydırılan ya da Tümünü temizle ile silinen bildirimin tam kopyası saklanır.
   Ekranda Geri getir'e basınca kopya, uygulamanın kendi paketi ve uid'iyle yeniden kuyruğa alınır.
   Bildirim uygulamanın adıyla, düğmeleri ve dokunma eylemiyle, ses ve titreşim olmadan geri gelir.
   Uygulama yeniden başlatılmaz. Kalıcı bir bildirim geri getirilirken `FLAG_ONGOING_EVENT` ve `FLAG_NO_CLEAR`
   konur, `FLAG_AUTO_CANCEL` kaldırılır. Böylece hizmet artık bildirime bağlı olmasa da kopya dokununca kapanmaz.

Hedef: Android 16 (LineageOS 23) ve Android 17 (BaikalOS; kaynak olarak LineageOS lineage-24.0) denendi.
0.11.0 ile Android 11 (lineage-18.1 kaynağına göre) eklendi; Android 9 ve 10 için de yollar var ama denenmedi.
APK yalnızca Java içerir, 32 ve 64 bit cihazlarda aynı APK çalışır (cihazda LSPosed gerekir).

Sürüm farkları:

| Konu | Android 9, 10 | Android 11 | Android 14+ |
|---|---|---|---|
| Kalıcı bildirim kaydırılabilir mi | Hayır | Hayır | Evet (koruma bunun için) |
| `NotificationRecord` bildirimi | `sbn` alanı | `getSbn()` | `getSbn()` |
| `enqueueNotificationInternal` | 8 parametre (sessiz yok, `FLAG_ONLY_ALERT_ONCE` konur) | 9 (postSilently) | 11 |
| `fixNotification` | 9'da yok, 10'da 3 parametre | 5 parametre | 8 parametre |
| `canBeNonDismissible` | yok | yok | var |
| Uygulama silmesi | `CancelNotificationRunnable.mMustNotHaveFlags` (10); 9'da adsız Runnable, engelleme çalışmaz | `mMustNotHaveFlags` | 16: `mMustNotHaveFlags`, 17: `mFlagChecker` |
| Bildirim geçmişi | nedensiz, atlanır | `mBuffer`, kilit arşivin kendisi | `mBufferLock` |

Eski sürümlerde `FLAG_NO_DISMISS` (0x2000) yok; modül bu biti yalnızca kendi işareti olarak kullanır.

## Kurulum

1. APK'yı derleyin (aşağıda) ve telefona kurun.
2. LSPosed > Modüller > Notification Tamer: etkinleştirin, kapsamda **Sistem Çerçevesi** seçili olsun. LSPosed 2.x
   ve Vector 2.1+ kapsamı modülün kendi listesinden (`system`) alır ve değiştirilmesine izin vermez.
3. Telefonu yeniden başlatın. Kancalar system_server açılırken kurulur; uygulamayı açıp kapatmak yetmez.
4. Notification Tamer'ı açın. Üst barda "Modül etkin (sürüm 17)" yazmalı.
5. Uygulama ekle ile korunacak uygulamayı seçin. O anda gösterilen kalıcı bildirimleri sessizce
   yeniden gönderilir ve bayrağı alır; kaydırmayı deneyerek doğrulayın.

Bildirim Koruyucu'dan (0.18 ve öncesi) geçiş: paket adı değiştiği için Android yeni sürümü ayrı bir uygulama
sayar. Önce Dışa aktar ile listeyi yedekleyin, Bildirim Koruyucu'yu kaldırın, Notification Tamer'ı kurup
LSPosed'de etkinleştirin ve yeniden başlatın. İki modül aynı anda etkin kalmamalı. Kanca ilk açılışta eski
liste dosyasını okuyup yenisine yazar; tema ayarları ve kayıtlı renkler uygulamanın kendi verisinde olduğu
için taşınmaz.

## Ekran

- **Üst bar:** başlığın altında modülün durumu ("Modül etkin (sürüm 17)"; yanıt yoksa ya da sürüm uyuşmuyorsa
  ayrıca içeriğin üstünde açıklama). Altında iki sekme: Korunanlar ve Silinen bildirimler (sayılarıyla; son
  seçilen sekme saklanır). Yenile ve Uygulama ekle (+) simgeleri; menüde (⋮) Dışa aktar, İçe aktar, Tema, Günlük ve kancalar, Hakkında.
  Günlük penceresinde Kopyala düğmesi kancaların durumunu ve günlüğü panoya alır.
- **Tema (menüde):** görünüm (sistemi izle, açık, koyu) ve renkler. İlk kurulumda özel renkler seçilidir:
  sistem renkleri (Android 12 ve sonrasında duvar kâğıdından türeyen Material You paleti; daha eskilerde simgedeki
  yeşil üzerine sabit palet), arka plan ise iki görünümde de #4F88A3, koyu görünümde kart #121212. Tamamen sistem renkleri için Renkler altında
  "Sistem renkleri" seçilir. Özel renklerde koyu ve açık görünüm için ayrı paletler: vurgu, arka plan, kart, metin.
  Her rengi kod (#RRGGBB), kaydırıcılar, kayıtlı renkler ya da hazır renklerle seçersin. Kayıtlı renkler satırına
  + ile seçili renk eklenir (en çok 12), basılı tutunca silinir. "Varsayılana dön" ve "Sistem renkleri" düğmeleri
  paleti bu ikisinden birine döndürür. Durum çubuğu, üst bar ve sekme satırı kart renginde tek başlık bloğudur;
  yazıları ve simgeleri kartlardaki gibi metin rengindedir. Üst bar ile sekmeler arasında ve iki sekme arasında ince
  çizgi var; sekme zemini kart renginin metin rengine doğru kaydırılmış tonu, seçili sekmede daha belirgin. Arka planın üstündeki yazılar (arama, açılır listeler,
  açıklamalar) metin rengiyle 4.5:1 karşıtlık sağlanmıyorsa beyaz ya da koyu gri yazılır.
  Özel renkler ana ekrana uygulanır; diyaloglar yalnızca açık/koyu görünümü izler.
- **Arama, sıralama, filtre:** korunanlar listesinin üstünde. Arama ad, paket adı ve kanal adları ile
  kimliklerinde geçer. Sıralama: ada göre, paket adına göre, önce yüklü olanlar. Filtre: tümü, silmeyi
  engelle açık, kanal koruması olanlar, yüklü olmayanlar. Sıralama ve filtre seçimi saklanır. Yalnızca
  görünümü değiştirir; başlıkta görünen ve toplam sayı yazar.
- **Korunan uygulamalar:** her uygulama için tek kart. Kapalıyken ad ve tek satırlık özet görünür (örneğin
  "kanal: server · silme engelli"); ada dokununca ayrıntılar açılır. Anahtarlar: Kalıcı bildirimler, uygulamanın her
  bildirim kanalı (sistemden okunur), Silmeyi engelle. Düğmeler: Başlat (onay sorar: uygulamayı zorla
  durdurur, sonra LOCKED_BOOT_COMPLETED ve BOOT_COMPLETED yayınlarını yalnızca ona gönderir; telefon yeni
  açılmış gibi), Son bildirimi geri getir (silinen en yeni kalıcı bildirimi), Listeden çıkar. Uygulama ekle karta Kalıcı bildirimler açık olarak ekler. Çıkarılan uygulamanın kalıcı
  bildirimleri de yeniden gönderilir ve bayrak kalkar.
- **Dışa aktar / İçe aktar:** korunanlar listesi düz metin dosyasına yazılır ya da ondan okunur (sistemin
  dosya seçicisiyle; depolama izni gerekmez). Satır başına bir girdi, `#` ile başlayan satırlar açıklama.
  İçe aktarırken önizleme penceresi açılır: üstte kip seçilir, altında o kipin yapacağı değişiklikler
  ("Ekle: …", "Çıkar: …") satır satır listelenir. Uygulanmasını istemediğin satırın işaretini kaldırırsın.
  Pencere yalnızca Uygula ya da Vazgeç ile kapanır; Vazgeç "İçe aktarma iptal edildi" der.
  - Birleştir: dosyadakiler eklenir, hiçbir şey çıkarılmaz (bir ayarı açabilir, kapatamaz).
  - Eşleştir: dosyada geçen uygulamaların ayarları dosyadakiyle aynı olur; o uygulamanın dosyada olmayan
    girdileri çıkarılır. Dosyada geçmeyen uygulamalara dokunulmaz. Cihazlar arasında ayar taşımak için.
  - Değiştir: liste dosyadakiyle aynı olur.
  Yüklü olmayan uygulamaların girdileri "(yüklü değil)" diye işaretlenir ve eklenir. Geçersiz satırlar
  (paket adı kuralına uymayan) atlanır.
- **Silinen bildirimler:** yeniden eskiye, en çok 50 kayıt. Paket korunmuyorsa kayıtta Uygulamayı koru düğmesi
  çıkar; bildirimi gönderen paketi (uygulamanın kendisi olmayabilir) doğrudan ekler. Kaydırılanlar, Tümünü temizle ile silinenler ve
  korunan uygulamaların başka bir nedenle (uygulamanın kendisi, zorla durdurma) silinen kalıcı bildirimleri.
  Her kayıtta silinme nedeni yazar. Geri getirilen kayıt listede kalır.
  Hafif kopya yazanlar modülden değil sistemin bildirim geçmişinden gelir (Ayarlar > Bildirimler >
  Bildirim geçmişi açıksa). Bu kopyalarda büyük simge ve özel görünüm yoktur. Modül kurulmadan
  önce kaydırılan bir bildirime yalnızca bu yoldan ulaşılabilir.
- **Dil (menüde):** sistem dili ya da çevirisi olan dillerden biri; dil adları kendi dillerinde yazar. Android 13
  ve sonrasında seçim sistemin uygulama dili ayarına yazılır (Ayarlar > Uygulamalar > Notification Tamer > Dil
  bölümünde de görünür); daha eskilerde uygulamanın ayarlarında saklanır. Kaynak dil İngilizce: çevirisi olmayan
  dizeler İngilizce görünür. Sağdan sola yazılan diller için düzen aynalanır.
- **Hakkında (menüde):** sürüm, kanca sürümü, Gürsu Bilişim ve GitHub deposu bağlantıları, lisans.
- **Günlük ve kancalar (menüde):** her kancanın kurulup kurulmadığı (✓ / ✗) ve kancalanan metodun parametre
  sayısı; altında son 200 olay. Aynı satırlar LSPosed günlüğünde `NotificationTamer:` önekiyle de var.
  Günlük ve kanca özeti arayüz dilinden bağımsız olarak İngilizcedir; hata raporlarını herkes okuyabilsin diye.

## Çeviriler

- `app/src/main/res/values/strings.xml`: kaynak dil (İngilizce).
- `app/src/main/res/values-<dil>/strings.xml`: her çeviri (`values-tr` Türkçe). Weblate yeni dilleri bu biçimde ekler.
- Dil menüsündeki liste derlemede bu klasörlerden çıkarılır (`BuildConfig.DILLER`); Android 13+ dil ayarı listesi de
  (`generateLocaleConfig`). Yeni çeviri dosyası kod değişikliği gerektirmez.
- Kanca, komut sonuçlarını metin olarak değil kod olarak döndürür (`Ortak.sonuc`); uygulama bunları seçili dilde yazar.
- Dışa aktarılan liste dosyasının açıklama satırları her zaman İngilizcedir (dosya cihazlar arasında taşınır).
- Çevirmen yönergesi ve çeviri lisansı (GPL-3.0-only): `TRANSLATING.md` (İngilizce; Weblate proje ayarlarındaki
  "Translation instructions" alanında da aynı metin).

## Kancalar

Modülün iki girişi var, kanca mantığı (`SistemKancasi`) ikisinde ortak:

| Giriş | Çerçeve | Nasıl bulunur | Kapsam |
|---|---|---|---|
| `ModernGiris` (libxposed API, en az 101, hedef 102) | LSPosed 2.x, Vector 2.1 ve sonrası | `META-INF/xposed/java_init.list`, `module.prop`, `scope.list` | `system` (system_server) |
| `EskiGiris` (eski Xposed API 82) | LSPosed 1.9.2, Vector 2.0 ve öncesi, libxposed'i bilmeyen çerçeveler | `assets/xposed_init`, manifestteki `xposed*` meta verileri | `android` (Sistem Çerçevesi) |

Yeni çerçeveler `java_init.list` varken eski girişi kullanmaz. İkisi birden yüklenirse ilk çalışan
`com.gursubilisim.notificationtamer.hooked` sistem özelliğini koyar, ikincisi kancaları yeniden kurmaz. Kullanılan
çerçeve Günlük ve kancalar penceresinin ilk satırında ("Framework: …") ve LSPosed günlüğünde yazar.

`Kanca` sınıfı çerçeveden bağımsız ara katman (kancala, önce/sonra işleyicisi, çağrı durumu); `Yansima` eski API'deki
XposedHelpers'ın kullanılan kısmının karşılığı (yeni API bu yardımcıları sağlamıyor).

Kancalananlar, hepsi `com.android.server.notification.NotificationManagerService` üzerinde:

| Metot | İş |
|---|---|
| `fixNotification` (çıkış) | Korunan paketin kalıcı (ONGOING, FGS ya da NO_CLEAR) bildirimine `FLAG_NO_DISMISS` (0x2000) ekler; korunan paketin kendi gönderdiği bildirimleri günlüğe yazar |
| `canBeNonDismissible` (çıkış) | Korunan paket için `true` döndürür. Önceden derlenmiş kodda bu küçük özel metot `fixNotification` içine gömülmüş olabilir; o durumda kancası çağrılmaz, ilk kanca işi görür |
| `cancelNotificationLocked` (giriş, en çok parametreli biçim) | Neden `REASON_CANCEL` (2) ya da `REASON_CANCEL_ALL` (3) ise bildirimin kopyasını saklar; korunan paketin başka nedenle silinen bildirimini neden koduyla günlüğe yazar |
| `CancelNotificationRunnable.run` (giriş) ve `cancelAllNotificationsInt` (8 parametre, giriş) | Neden 8 ya da 9 ve paket `silinemez:` girdisindeyse `mustNotHaveFlags`'e `FLAG_NO_DISMISS` ekler; sistem silerken bu bayraklı bildirimi atlar. İlk sürümde 13 parametreli `cancelNotification` kancalanmıştı; BaikalOS'ta hiç çağrılmadı (kısa biçimin içine gömülmüş olmalı) |
| `onBootPhase` (çıkış) | Aşama 600'de (üçüncü taraf uygulamalar başlayabilir) komut alıcısını kaydeder |

Geri getirme `enqueueNotificationInternal`'ın `postSilently` parametreli biçimini çağırır
(pkg, opPkg, uid, pid, tag, id, notification, userId, postSilently, byForegroundService, isAppProvided).
Ön plan hizmeti hâlâ çalışıyorsa ActivityManager bildirimi yine o hizmete bağlar.

## Uygulama ile kanca arasındaki bağlantı

Durum system_server içinde tutulur. Uygulama `android` paketine sıralı yayın gönderir, kanca sonucu
yayının sonuç verisine yazar. Alıcı `com.gursubilisim.notificationtamer.permission.COMMAND` iznini ister; izin imza
düzeyinde olduğu için başka bir uygulama komut gönderemez. Yanıt gelmezse ekranda "Modül yanıt
vermiyor" yazar.

Korunanlar listesi `/data/system/notificationtamer/protected.list` dosyasında, satır başına bir girdi:
`paket`, `paket/kanal` ya da `silinemez:paket`. Kaydırılan bildirim kopyaları yalnızca bellekte; yeniden başlatınca
silinir, çünkü içlerindeki PendingIntent'ler de yeniden başlatmada geçersiz olur.

Listenin bir kopyası aynı klasörde `protected_backup.list` dosyasında tutulur; her açılışta ve her değişiklikte
yazılır. Adı `.bak` ile bitmez, çünkü AtomicFile `<ad>.bak` dosyasını kendi yarım kalmış yazmasının yedeği sayar ve
okurken ana dosyanın yerine koyar. Ana dosya yoksa ya da okunamazsa liste yedekten yüklenir ve ana dosya yeniden
yazılır. İkisi de okunamazsa liste o açılış boyunca kilitlenir: değişiklikler kaydedilmez, uygulama uyarı gösterir.
Böylece boş başlayan bellekteki liste kayıtlı dosyanın üstüne yazılmaz.

Klasör ve `.list` uzantısı 0.21.2'de geldi. 0.19.0 ile 0.21.1 arasında liste `/data/system/notificationtamer_protected.txt`
dosyasındaydı. bramble'da kalmış eski bir FDE.AI (FeraVolt) sürümü açılıştan birkaç dakika sonra `rm -Rf /data/{...,system/*.{log,txt},...}`
çalıştırıyor ve `/data/system` altındaki bütün `.txt` dosyalarını siliyordu; liste ve yedeği bir sonraki açılışta boş
geliyordu. FDE.AI'ın yeni sürümleri bu temizliği yapmıyor; diğer cihazlarda sorun bu yüzden görülmedi. Sileni, açılışta `/data/system`'ı `inotifyd` ile izleyip silme anındaki süreç listesini kaydeden bir betikle
bulduk. Yeni dosya yoksa kanca sırayla eski `.txt` dosyasını, eski `.txt` yedeğini ve 0.18 ve öncesinin
`/data/system/bildirimkoruyucu_korunanlar.txt` dosyasını dener; ilk okunanı yeni yere yazar ve iki `.txt` dosyasını
siler (Bildirim Koruyucu dosyası yerinde kalır).

## Sınırlar

- Yalnızca kalıcı bildirimler (ONGOING, FGS ya da NO_CLEAR) korunur.
  Sıradan bildirimler kaydırılabilir kalır, ama kaydırılınca geri getirme listesine düşer.
- Kaydırma uygulamaya `deleteIntent` gönderir. Bazı uygulamalar buna hizmeti durdurarak yanıt verir;
  bu durumda geri getirilen bildirim çalışmayan bir hizmeti gösterir. Koruma bu sorunu doğurmaz.
- Telefonun yeniden başlatılmasından önce kaydırılan bildirim geri getirilemez.
- Kancalar gizli API kullanır. Başka bir Android sürümünde metot adları ya da parametreleri
  değişmişse Kancalar bölümünde ✗ görünür.

## Derleme

İki yol:

- **Windows'ta:** [Android Studio](https://developer.android.com/studio) kurulu olmalı (JDK ve SDK
  onunla gelir; ilk açılışta SDK kurulumunu tamamlayın). `DERLE.bat` dosyasını çift tıklayın.
  Çıktı klasörde `NotificationTamer.apk` olarak durur. Android Studio'da klasörü açıp Build > Build
  APK(s) de aynı işi yapar.
- **GitHub'da:** klasörü bir depoya gönderin. `.github/workflows/derle.yml` her gönderimde APK'yı
  derler; Actions sekmesinde çalışmanın altındaki `NotificationTamer-apk` dosyasını indirin.

Yayın anahtarı kurulu değilse APK hata ayıklama anahtarıyla imzalanır. Bu anahtar her bilgisayarda farklıdır;
başka bir bilgisayarda ya da GitHub Actions'ta derlenen sürümü kurmak için önce eskisini kaldırmak gerekir.
Kalıcı anahtar için "İmza ve yayın" bölümüne bakın.

Gradle 9.6.0 wrapper ile `services.gradle.org` adresinden indirilir. İndirme çalışmazsa `gradle-9.6.0-bin.zip`
dosyasını `gradle\wrapper` klasörüne koyun; `DERLE.bat` onu Gradle önbelleğine (`%USERPROFILE%\.gradle\wrapper\dists`)
kopyalar. Zip depoya girmez (`.gitignore`).

Araçlar: Gradle 9.6.0, Android Gradle eklentisi 9.5.3, derleme SDK'sı API 35. Gradle'ı Android Studio 2026.2 ile gelen
JDK (Java 25) çalıştırır; `DERLE.bat` önce onu, sonra `JAVA_HOME`'u dener ve Java 17 ya da sonrasını kabul eder.

Bağımlılıklar, yalnızca derleme için (APK'ya girmez, telefonda çerçeve sağlar):
- `io.github.libxposed:api:102.0.0` (Maven Central, Apache 2.0).
- Eski Xposed API 82: depodaki `eski-xposed-api` modülü, kullanılan sınıfların imzalarından oluşan taslak.
  api.xposed.info'ya bağımlılık yok.

## İmza ve yayın

Yayın sürümleri tek bir anahtarla imzalanır; aynı anahtarla imzalı APK'lar birbirinin üzerine kurulur. Anahtar
kaybolursa aynı paket adıyla güncelleme yayınlanamaz.

Nerede ne durur:

| Ne | Nerede | Not |
|---|---|---|
| `notificationtamer-release.jks` | Proje klasörü (Proton Drive) ve Proton Drive dışında bir yedek (USB bellek, harici disk) | Depoya girmez (`.gitignore`) |
| Parola | Parola yöneticisi | Dosyadan ayrı tutulur; ekrana yazılmaz |
| Parola, bu bilgisayar için | `NOTIFICATIONTAMER_SIGNING_PASSWORD` kullanıcı ortam değişkeni | Bilgisayara özel; parola yöneticisinden yeniden kurulur |
| GitHub kopyası | Depo > Settings > Secrets and variables > Actions: `SIGNING_KEYSTORE_BASE64`, `SIGNING_PASSWORD` | Geri okunamaz, yalnızca değiştirilebilir |

İlk kurulum (bir kez): `IMZA_ANAHTARI.bat`. Anahtarı oluşturur (RSA 4096, 50 yıl, takma ad `notificationtamer`),
32 karakterlik rastgele parola üretir, parolayı ortam değişkenine yazar ve sırayla panoya kopyalar: parola
(parola yöneticisi için), base64 anahtar ve parola (GitHub Secrets için). Sonunda panoyu temizler. Var olan
anahtar dosyasının üzerine hiçbir durumda yazmaz.

Yeni, sıfırlanmış ya da ikinci bilgisayar:

1. Android Studio'yu kurun (DERLE.bat ve `keytool` için).
2. Proje klasörünü Proton Drive'dan eşitleyin ya da `notificationtamer-release.jks` dosyasını yedekten proje
   klasörüne kopyalayın.
3. `IMZA_ANAHTARI.bat` çalıştırın. Dosyayı bulunca yeni anahtar oluşturmaz, parolayı sorar; parola yöneticisinden
   yapıştırın. Parola dosyayı açarsa ortam değişkenine yazılır, açmazsa hiçbir şey değişmez.
4. Yeni bir pencerede `DERLE.bat`: "İmza: yayin anahtari" yazmalı.

GitHub tarafı bilgisayardan bağımsızdır; Secrets değişmedikçe yeniden kurulmaz.

Derleme:

- `DERLE.bat`: anahtar dosyası ve ortam değişkeni varsa imzalı yayın sürümü (`assembleRelease`), yoksa hata
  ayıklama sürümü. Hangisi olduğunu ekrana yazar.
- GitHub, her gönderimde: hata ayıklama APK'sı (Actions sekmesinde, her çalıştırmada farklı anahtar) ve imzasız
  yayın derlemesi (yalnızca yayın lint denetimi için).
- Yayın: GitHub'da Actions > Yayın > Run workflow. `yayin.yml` `versionName`'i okur, `v<versionName>` etiketini ve
  sürümü oluşturur, imzalı APK'yı ekler. Notlar `CHANGELOG.md`'deki o sürümün bölümünden (İngilizce), kurulum metni
  `.github/surum-notu.md`'den gelir; sonuna imza sertifikasının SHA-256 özeti eklenir. Run workflow
  penceresindeki "Ön sürüm" kutusu işaretlenirse sürüm pre-release olur; varsayılan normal sürümdür. Aynı sürüm zaten yayındaysa ya da `CHANGELOG.md`'de bölümü yoksa iş akışı durur. Releases > Draft
  a new release ile elle oluşturulan sürüme de (etiket `v<versionName>`) APK eklenir.
- Yayın derlemesinde lint `MissingTranslation`, `MissingQuantity` ve `ExpiredTargetSdkVersion` denetimlerini
  atlar: yarım çeviriler derlemeyi durdurmaz, Play'in hedef API kuralı bu uygulamaya uygulanmaz.

## Dağıtım

Plan (20.12.2026), sırasıyla:

| Kanal | Nasıl | Koşul ya da engel | Durum |
|---|---|---|---|
| GitHub Releases | Actions > Yayın > Run workflow | Yok | v0.21.2 yayında (normal sürümler 0.21.0 ve sonrası; v0.20.0 ön sürüm) |
| LSPosed modül deposu (Xposed-Modules-Repo) | `[submission] com.gursubilisim.notificationtamer` başlıklı issue | gursubilisim.com DNS'ine `lsposed-modules-repo-verification=<GitHub kullanıcı adı>` TXT kaydı. Bot ayrı bir depo açar: kaynak kod yok, SUMMARY ve README var, her sürüm APK ekli olarak orada da yayınlanır (etiket `sürüm kodu-sürüm adı`, ör. `23-0.21.0`; `v` önekli etiket sürüm kodunu bozar). Açıklama ve web sitesi tarayıcıdan girilir, Claude oraya yazamaz. Güncellemeler 3 iş günü içinde görünür | Depo açıldı; 23-0.21.0 ve 25-0.21.2 yayında |
| IzzyOnDroid | Codeberg IzzyOnDroid/repodata, issue şablonu | Bizim imzalı APK'larımızı dağıtır, ilk eklemede imzayı kaydeder; son 12 ayda güncellenmiş olmalı | Bekliyor |
| OpenAPK | github.com/mobilenetworkltd/openapk, depoyu belirten issue | GitHub'ın "en son sürüm" bilgisi ön sürümleri saymaz | Başvurulabilir (v0.21.0 normal sürüm) |
| F-Droid | Kaynaktan derleme başvurusu | Bağımlılık engeli 0.21.0'da kalktı (libxposed Maven Central'dan, eski API depodaki taslaktan). F-Droid kendi anahtarıyla imzalar; aynı imza için yeniden üretilebilir derleme gerekir | Hazırlık gerekiyor |
| Weblate (çeviri) | Hosted Weblate, Libre plan | Onay listesinde en az 3 ay aktif geliştirme koşulu var; onaylanmayan proje 14 gün sonra kaldırılır. Reddedilirse Mart 2027'de aynı ayarlarla yeniden kurulur; o zamana kadar çeviriler GitHub pull request'iyle | Onay bekliyor |

## Klasör yapısı

- `app/src/main/java/com/gursubilisim/notificationtamer/SistemKancasi.java`: system_server kancaları.
- `…/ModernGiris.java`, `…/EskiGiris.java`: libxposed ve eski API girişleri; `…/Kanca.java`, `…/Yansima.java`: ara katman ve yansıma.
- `app/src/main/resources/META-INF/xposed/`: libxposed girişi, sürüm ve kapsam bilgisi.
- `eski-xposed-api/`: eski Xposed API'sinin derleme amaçlı taslağı.
- `app/src/main/java/com/gursubilisim/notificationtamer/AnaEtkinlik.java`: ayar ekranı.
- `app/src/main/java/com/gursubilisim/notificationtamer/Tema.java`: renkler.
- `app/src/main/java/com/gursubilisim/notificationtamer/Ortak.java`: komut ve ek adları.
- `LICENSE`: GPL-3.0 metni.
- `IMZA_ANAHTARI.bat`, `imza-anahtari.ps1`: yayın anahtarı kurulumu.
- `.github/workflows/derle.yml`: her gönderimde derleme; `yayin.yml`: tek tıkla imzalı sürüm.
- `CHANGELOG.md`: sürüm notları (İngilizce, GitHub Releases için).
- `app/src/main/assets/xposed_init`: eski API girişinin sınıfı.

## Durum (16.12.2026)

- 0.1.0 derlendi ve iki telefonda (LineageOS ve BaikalOS) kuruldu. Brevent'in bildirimi ikisinde de
  kaydırılabildi: koruma koşulu yalnızca `FLAG_ONGOING_EVENT` arıyordu, ön plan hizmeti bildirimi bu bayrağı
  taşımıyor olmalı. Geri getirilen kopya dokununca kapanıyordu. LineageOS'ta kopyada altyazı da yoktu.
- 0.2.0: koruma koşulu FGS ve NO_CLEAR'ı da kapsıyor; kalıcı bildirim kalıcı olarak geri getiriliyor; kaydırma
  ve geri getirmede bayraklar, özel görünümler ve metin alanları günlüğe yazılıyor (LineageOS altyazısı için).
- 0.2.0 ile LineageOS'ta altyazı geri geldi. Geri getirilen kopya, uygulama açılınca yine kayboluyor.
- 0.3.0: geri getirilen kayıt listede kalıyor. Korunan paketin silinen bildirimleri neden koduyla
  (8 APP_CANCEL: uygulamanın kendisi, 10 LISTENER_CANCEL: bir bildirim dinleyicisi) ve uygulamanın kendi
  gönderdikleri günlüğe yazılıyor; kaybolmanın kaynağı bundan anlaşılacak.
- 0.3.0 günlüğü: Brevent sunucu başlarken "Starting Brevent server" bildirimini ön plan hizmetiyle (kalıcı)
  gösteriyor, sunucu çalışınca onu kendisi siliyor (8 APP_CANCEL) ve aynı kimlikle (59526, kanal `server`)
  "Brevent server is working" bildirimini sıradan, dokununca kapanan (`0x10 AUTO_CANCEL`) bir bildirim olarak
  gönderiyor. Geri getirilen kopya dokununca 1 CLICK ile silindi. Bildirim tasarım gereği kalıcı değil.
- 0.4.0: kanal koruması (`me.piebridge.brevent/server`). Brevent bildirimi sabitlendi.
- 0.5.0: uygulamaya özel Silmeyi engelle seçeneği.
- 0.6.0: uygulama başına tek kart (anahtarlar ve Başlat). Uygulamanın kendi sildiği kalıcı bildirim de
  listeye düşüyor, uygulama açılınca silinen bildirim geri getirilebiliyor. Başlat'ın Brevent bildirimini
  geri getirip getirmediği, Brevent'in açılış alıcısının bildirim gönderip göndermesine bağlı; denenecek.
- 0.6.0 BaikalOS günlüğü: Silmeyi engelle açıkken Brevent'in silmeleri (8 APP_CANCEL) engellenmedi, kanca
  hiç çağrılmadı. Bildirime dokununca Brevent açılıyor ve bildirimi kendisi siliyor. Başlat: iki açılış
  alıcısı (BreventDirectBootReceiver, BreventBootReceiver) yayını aldı ama Brevent bildirim göndermedi;
  sunucu ayrı süreç olduğu için çalışmayı sürdürüyor. LineageOS'ta aynı kanca (13 parametreli
  cancelNotification) çalışıyordu; gömülme ROM derlemesine göre değişiyor olmalı.
- 0.7.0: tek bildirim silme kancası CancelNotificationRunnable.run'a taşındı; kartta Son bildirimi geri getir;
  grup özetleri (neden 16 ile düşen sistem özeti) artık saklanmıyor.
- 0.7.0 sonuç: LineageOS (Android 16) Silmeyi engelle çalışıyor. BaikalOS (Android 17) çalışmıyor: Android 17'de
  CancelNotificationRunnable'ın int mMustNotHaveFlags alanı kalktı, yerine FlagChecker (gizli, tek metotlu
  arayüz) türünde mFlagChecker geldi (LineageOS lineage-24.0 kaynağı). Kanca alanı bulamayınca hata verip
  susuyordu.
- 0.8.0: Android 17'de mFlagChecker, FLAG_NO_DISMISS taşıyan bildirimi reddeden bir vekille (Proxy) sarılıyor;
  Android 16 yolu aynen duruyor. Engelleme başarısız olursa günlüğe nedeni yazılıyor.
- 0.8.0 sonuç: BaikalOS'ta da Silmeyi engelle çalışıyor. Yan etki: Brevent her durumu ayrı kimlikle gönderiyor
  (59526 working/starting, 59528 not started) ve eskisini silerek değiştiriyor; engelleme eskiyi de tuttuğu
  için "not started" ile "working" birlikte kaldı.
- 0.9.0: uygulama korunan bir bildirimi silerken aynı kanalda daha sonra gönderilmiş başka korunan bildirim
  varsa silmeye izin veriliyor; yalnızca kanalın en yeni bildirimi korunuyor. Ekranda olmayan kimliklerin
  silinmesi artık günlüğe yazılmıyor.
- 0.9.0 sonuç (LineageOS): "not started" yine kaldı. Brevent yeni durumu (59526 working) gönderip hemen eskisini
  (59528) siliyor; bildirim asistanı açıkken sistem gönderimi 200 ms geciktiriyor, silme ise hemen çalışıyor.
  Silme anında yeni durum henüz gösterilen listede değil, kuyrukta (mEnqueuedNotifications) olduğu için eski
  durum en yeni sanılıp korundu.
- 0.10.0: daha yeni bildirim aranırken kuyruktakiler de sayılıyor.
- 0.10.0 sonuç: LineageOS ve BaikalOS'ta sorun kalmadı.
- 0.11.0: Android 11 desteği (en düşük sürüm API 28). Android 11'de denenecek.
- 0.11.0 (BaikalOS): Skvalex Call Recorder (`org.skvalex.cr`, sistem uygulaması) uygulama seçicide çıkmadı.
  Uygulama seçici listeyi uygulamanın kendi paket yöneticisinden alıyordu; telefonlardaki Hide My Applist
  gibi gizleyiciler bu listeyi kısıtlayabilir. Günlük, CPU ve pil ölçer gibi her saniye güncellenen korunan
  bildirimlerle birkaç dakikada doluyordu.
- 0.12.0: uygulama listesi sistem sürecinden alınıyor (yanıt yoksa eskisi gibi uygulamanın kendi listesi).
  Silinen bildirimler listesinde korunmayan paket için Uygulamayı koru düğmesi. "Uygulama gönderdi" yalnızca
  bir bildirimin bayrakları ya da kanalı değişince yazılıyor.
- 0.13.0: korunanlar listesini dışa ve içe aktarma.
- 0.14.0: yüklü olmayan uygulamaların girdileri listede kalır (karar: tut ve işaretle). Kartta "bu cihazda yüklü
  değil" yazar, Başlat ve Son bildirimi geri getir kapalıdır, günlüğe "Kanallar okunamadı" yazılmaz. Uygulama
  kurulunca koruma kendiliğinden çalışır. İçe aktarma özeti yüklü olmayan paketleri ayrıca listeler.
- 0.15.0: içe aktarma önizlemesi (değişiklikler satır satır, tek tek atlanabilir); Eşleştir kipi; pencere
  dışına dokunarak kapanmaz, Vazgeç bildirir. Kanca artık onaylanmış ekleme ve çıkarma listesini alıyor.
- 0.16.0: üst bar ve menü; korunanlar listesinde arama, sıralama, filtre; kartlar katlanır; günlük menüde.
  Yalnızca uygulama ekranı değişti, kanca aynı (sürüm 15 kalır, yeniden başlatma gerekmez).
- 0.16.0 ilk derleme: `ciz` metodu düzenlemede iki kez yazılmıştı (derleme hatası), düzeltildi.
- 0.17.0: Korunanlar ve Silinen bildirimler iki sekme; modül durumu üst barda başlığın altında.
- 0.18.0: tema (görünüm ve renk seçimi); kartlar yuvarlak köşeli ve kart renginde.
- 0.18.1: varsayılan arka plan #4F88A3; renk seçicide kayıtlı renkler satırı; arka plan üstündeki yazılar için karşıtlık denetimi.
- 0.19.0: ad Notification Tamer, paket `com.gursubilisim.notificationtamer`, komut izni ve liste dosyası yeni adlarla
  (eski liste ilk açılışta taşınır); kanca sürümü 16; GPL-3.0 lisansı; Hakkında penceresi. Durum çubuğu, üst bar
  ve sekmeler kart renginde başlık bloğu; sekmeler ayrı tonlarda, aralarında ve üst barla aralarında çizgi.
- 0.19.1: koyu görünümün varsayılan kart rengi #121212.
- 0.20.0: çoklu dil altyapısı. Bütün arayüz metinleri kaynak dosyalarında (İngilizce kaynak, Türkçe çeviri);
  menüde Dil; Android 13+ sistem uygulama dili ayarı; sağdan sola dil desteği; kanca günlüğü İngilizce; kanca
  sonuçları dilden bağımsız kodlarla. Dışa aktarma dosyasının adı `notificationtamer-list.txt`. Kanca sürümü 17 (sonuç kodları ve İngilizce günlük için yeniden başlatma gerekir).
- 0.20.0 sonrası: yayın imzası (IMZA_ANAHTARI.bat, imzalı DERLE.bat, GitHub Releases iş akışı).
- 0.21.0: libxposed API 102 (en az 101) girişi; eski API 82 girişi yedek olarak kaldı; kanca sürümü 18.
- 0.21.1: korunanlar listesinin yedek dosyası; okunamayan açılışta liste kilidi ve uyarı; kanca sürümü 19.
- 0.21.2: liste `/data/system/notificationtamer/` klasörüne, `.list` uzantısıyla taşındı (FDE.AI `.txt` dosyalarını siliyordu); anahtarlar kartı yerinde güncelliyor; kanca sürümü 20.
- Kanal korumasından çıkarılan kanaldaki gösterilen bildirim, uygulama onu yeniden gönderene kadar kalıcı kalır.

- İlk derleme denemesi Gradle 8.14.3 ile Java 25 üzerinde düştü (sınıf dosyası sürümü 69). Araçlar Gradle 9.6.0 ve
  Android Gradle eklentisi 9.5.3'e yükseltildi.
- 0.1.0 bu ortamda derlenmedi (Android SDK yok); yalnızca Java sözdizimi denetlendi. Kancaların
  hedeflediği metotlar LineageOS `lineage-23.0` dalındaki `NotificationManagerService.java` ve
  `ActiveServices.java` kaynağından alındı.
- Brevent'in bildirimi kalıcı olarak işaretli mi, henüz bilinmiyor. Değilse koruma ona uygulanmaz,
  yalnızca geri getirme çalışır. `adb shell dumpsys notification --noredact` çıktısında Brevent
  kaydının `flags=` değeri bunu gösterir (0x2 biti kalıcı demek).

## Lisans

Copyright (C) 2026 Gürsu Bilişim

Bu program özgür yazılımdır: Free Software Foundation tarafından yayımlanan GNU Genel Kamu Lisansı'nın
3. sürümü koşulları altında dağıtabilir ve değiştirebilirsiniz. Program faydalı olacağı umuduyla dağıtılır,
ancak HİÇBİR GARANTİSİ YOKTUR. Ayrıntılar için `LICENSE` dosyasına ya da https://www.gnu.org/licenses/gpl-3.0.html
adresine bakın.
