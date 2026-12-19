# Notification Tamer yayın imza anahtarı (IMZA_ANAHTARI.bat çalıştırır).
#
# Anahtar dosyası yoksa (ilk kurulum):
#   proje klasöründe notificationtamer-release.jks oluşturur, 32 karakterlik rastgele parola üretir,
#   parolayı bu bilgisayarın kullanıcı ortam değişkenine yazar ve parola yöneticisi ile GitHub Secrets
#   için gereken değerleri sırayla panoya kopyalar. Parola ekrana yazılmaz.
# Anahtar dosyası varsa (yeni, sıfırlanmış ya da ikinci bilgisayar):
#   yeni anahtar oluşturmaz; parolayı sorar, dosyayı açtığını denetler ve ortam değişkenine yazar.
#
# Var olan anahtar dosyasının üzerine hiçbir durumda yazmaz. ~/.ssh ve başka anahtarlara dokunmaz.

$ErrorActionPreference = 'Stop'
$proje = $PSScriptRoot
$dosya = Join-Path $proje 'notificationtamer-release.jks'
$takmaAd = 'notificationtamer'
$degisken = 'NOTIFICATIONTAMER_SIGNING_PASSWORD'

function KeytoolBul {
    $adaylar = @()
    if ($env:ProgramFiles) { $adaylar += Join-Path $env:ProgramFiles 'Android\Android Studio\jbr\bin\keytool.exe' }
    if ($env:JAVA_HOME) { $adaylar += Join-Path $env:JAVA_HOME 'bin\keytool.exe' }
    foreach ($a in $adaylar) { if (Test-Path $a) { return $a } }
    $k = Get-Command keytool.exe -ErrorAction SilentlyContinue
    if ($k) { return $k.Source }
    throw 'keytool bulunamadı. Android Studio kurulu olmalı ya da JAVA_HOME bir JDK klasörünü göstermeli.'
}

function Bekle([string]$ileti) {
    Write-Host ''
    Write-Host $ileti -ForegroundColor Yellow
    [void](Read-Host 'Tamamlayınca Enter')
}

$keytool = KeytoolBul

if (Test-Path $dosya) {
    Write-Host "Anahtar dosyası bulundu: $dosya"
    Write-Host 'Yeni anahtar oluşturulmayacak. Bu bilgisayarda imzalı derleme için parolayı parola yöneticinden yapıştır.'
    $guvenli = Read-Host 'Parola' -AsSecureString
    $isaretci = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($guvenli)
    $parola = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($isaretci)
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($isaretci)
    $env:NT_DENEME = $parola
    & $keytool -list -keystore $dosya -storepass:env NT_DENEME -alias $takmaAd | Out-Null
    $kod = $LASTEXITCODE
    Remove-Item Env:NT_DENEME
    if ($kod -ne 0) { throw 'Parola anahtar dosyasını açmadı. Hiçbir şey değiştirilmedi.' }
    [Environment]::SetEnvironmentVariable($degisken, $parola, 'User')
    Write-Host ''
    Write-Host 'Parola doğru. Bu bilgisayarın kullanıcı ortam değişkenine yazıldı.' -ForegroundColor Green
    Write-Host 'Bundan sonra yeni açılan pencerelerde DERLE.bat imzalı yayın sürümü derler.'
    exit 0
}

Write-Host 'Yeni yayın imza anahtarı oluşturulacak:'
Write-Host "  $dosya"
Write-Host 'Bu anahtar bundan sonraki bütün sürümleri imzalayacak. Kaybolursa aynı paket adıyla güncelleme yayınlanamaz.'
$onay = Read-Host 'Devam etmek için EVET yaz'
if ($onay -cne 'EVET') { Write-Host 'Vazgeçildi.'; exit 1 }

# Karıştırılabilecek karakterler (I, O, l, 0, 1) yok: 57 karakter. 228 = 57 x 4, eşit dağılım için
# 228 ve üstü baytlar atlanır.
$harfler = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789'
$rastgele = [Security.Cryptography.RandomNumberGenerator]::Create()
$bayt = New-Object byte[] 1
$parola = ''
while ($parola.Length -lt 32) {
    $rastgele.GetBytes($bayt)
    if ($bayt[0] -lt 228) { $parola += $harfler[$bayt[0] % 57] }
}

$env:NT_PAROLA = $parola
& $keytool -genkeypair -keystore $dosya -storetype PKCS12 -alias $takmaAd -keyalg RSA -keysize 4096 `
    -validity 18250 -dname 'CN=Gursu Bilisim, O=Gursu Bilisim, C=TR' `
    -storepass:env NT_PAROLA -keypass:env NT_PAROLA
$kod = $LASTEXITCODE
Remove-Item Env:NT_PAROLA
if ($kod -ne 0 -or -not (Test-Path $dosya)) { throw 'Anahtar oluşturulamadı.' }
[Environment]::SetEnvironmentVariable($degisken, $parola, 'User')

Write-Host ''
Write-Host 'Anahtar oluşturuldu (RSA 4096, 50 yıl geçerli). Parola bu bilgisayarın ortam değişkenine yazıldı.' -ForegroundColor Green
Write-Host 'Şimdi üç değer sırayla panoya kopyalanacak. Parola ekranda gösterilmez.'

Set-Clipboard -Value $parola
Bekle ('1/3  Parola panoda. Parola yöneticinde yeni kayıt aç ve yapıştır.' + [Environment]::NewLine +
       '     Kayıt adı önerisi: Notification Tamer imza anahtarı (takma ad: notificationtamer)')

Set-Clipboard -Value ([Convert]::ToBase64String([IO.File]::ReadAllBytes($dosya)))
Bekle ('2/3  Anahtar dosyası (base64) panoda. GitHub: Gursu-Bilisim/NotificationTamer > Settings >' + [Environment]::NewLine +
       '     Secrets and variables > Actions > New repository secret' + [Environment]::NewLine +
       '     Name: SIGNING_KEYSTORE_BASE64    Secret: yapıştır, Add secret')

Set-Clipboard -Value $parola
Bekle ('3/3  Parola yeniden panoda. Aynı yerde ikinci secret:' + [Environment]::NewLine +
       '     Name: SIGNING_PASSWORD    Secret: yapıştır, Add secret')

Set-Clipboard -Value ' '
Write-Host ''
Write-Host 'Pano temizlendi.' -ForegroundColor Green
Write-Host 'Windows pano geçmişi (Win+V) açıksa oradaki parola ve anahtar kayıtlarını da sil.'
Write-Host 'Son adım: anahtar dosyasının bir kopyasını Proton Drive dışında da sakla (USB bellek, harici disk):'
Write-Host "  $dosya"
