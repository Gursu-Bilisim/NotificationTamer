@echo off
setlocal
chcp 65001 >nul
cd /d "%~dp0"

rem Gradle 9.6 en az Java 17 ister. Android Studio 2026.2 ile gelen JDK Java 25.
rem Once Android Studio ile gelen JDK, sonra JAVA_HOME denenir; surumu uygun olan secilir.
set "SECILEN="
set "SECILEN_SURUM="
call :dene "%ProgramFiles%\Android\Android Studio\jbr"
if not defined SECILEN if defined JAVA_HOME call :dene "%JAVA_HOME%"
if defined SECILEN goto java_tamam
echo Uygun Java bulunamadi. Gradle 9.6 icin en az Java 17 gerekir.
if defined JAVA_HOME echo JAVA_HOME: %JAVA_HOME% - surum %SON_SURUM%
echo Android Studio kurun ya da JAVA_HOME'u Java 17 ya da sonrasi bir JDK'ya yonlendirin.
pause
exit /b 1

:java_tamam
set "JAVA_HOME=%SECILEN%"
echo Kullanilan Java: %JAVA_HOME% - surum %SECILEN_SURUM%

if not defined ANDROID_HOME (
    if exist "%LOCALAPPDATA%\Android\Sdk\platforms" set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
)
if not defined ANDROID_HOME (
    echo Android SDK bulunamadi. Android Studio'yu bir kez acip SDK kurulumunu tamamlayin.
    pause
    exit /b 1
)
echo Kullanilan SDK: %ANDROID_HOME%

rem local.properties yolu ters bolu yerine duz bolu ister.
set "SDK_YOLU=%ANDROID_HOME:\=/%"
> local.properties echo sdk.dir=%SDK_YOLU%

rem Gradle bu adresten indirilir (gradle-wrapper.properties). Indirme calismiyorsa zip dosyasini
rem gradle\wrapper klasorune koyun: asagida Gradle onbellegine kopyalanir, indirme gerekmez.
rem Klasor adi indirme adresinin MD5 ozetinden turetilir; adres degisirse bu da degismeli.
set "GRADLE_ZIP=gradle\wrapper\gradle-9.6.0-bin.zip"
set "GRADLE_EV=%USERPROFILE%\.gradle"
if defined GRADLE_USER_HOME set "GRADLE_EV=%GRADLE_USER_HOME%"
set "GRADLE_HEDEF=%GRADLE_EV%\wrapper\dists\gradle-9.6.0-bin\42k10rwplmzkhuboz9kdazi7s"
if exist "%GRADLE_ZIP%" if not exist "%GRADLE_HEDEF%\gradle-9.6.0-bin.zip" (
    mkdir "%GRADLE_HEDEF%" 2>nul
    copy /y "%GRADLE_ZIP%" "%GRADLE_HEDEF%\gradle-9.6.0-bin.zip" >nul
    echo Yerel Gradle zip dosyasi onbellege kopyalandi.
)

rem Yayin anahtari (notificationtamer-release.jks) ve parolasi (NOTIFICATIONTAMER_SIGNING_PASSWORD)
rem varsa imzali yayin surumu derlenir; GitHub Releases'tan kurulanla ayni anahtar, birbirinin uzerine
rem kurulur. Yoksa hata ayiklama anahtariyla. Anahtar ve parola kurulumu: IMZA_ANAHTARI.bat
set "GOREV=assembleDebug"
set "CIKTI=app\build\outputs\apk\debug\app-debug.apk"
set "IMZA=hata ayiklama anahtari"
if exist "notificationtamer-release.jks" if defined NOTIFICATIONTAMER_SIGNING_PASSWORD (
    set "GOREV=assembleRelease"
    set "CIKTI=app\build\outputs\apk\release\app-release.apk"
    set "IMZA=yayin anahtari"
)
echo Imza: %IMZA%

call gradlew.bat %GOREV%
if errorlevel 1 (
    echo.
    echo Derleme basarisiz. Hata yukarida.
    pause
    exit /b 1
)

copy /y "%CIKTI%" "NotificationTamer.apk" >nul
echo.
echo Hazir (%IMZA%): %CD%\NotificationTamer.apk
pause
exit /b 0

rem ---- :dene <jdk klasoru> ----------------------------------------------
rem java -version ciktisinin ilk satiri: openjdk version "21.0.8" 2025-07-15
:dene
if not exist "%~1\bin\java.exe" exit /b 0
set "SURUM="
for /f "tokens=3" %%v in ('call "%~1\bin\java.exe" -version 2^>^&1') do (
    if not defined SURUM set "SURUM=%%~v"
)
if not defined SURUM exit /b 0
set "SON_SURUM=%SURUM%"
set "ANA="
for /f "delims=." %%m in ("%SURUM%") do set "ANA=%%m"
if not defined ANA exit /b 0
if %ANA% GEQ 17 (
    set "SECILEN=%~1"
    set "SECILEN_SURUM=%SURUM%"
)
exit /b 0
