#!/usr/bin/env bash
# Butuh: JDK 17+, apktool 2.9+, Android SDK (platforms/android-35, build-tools 35), 
# Pakai: ANDROID_HOME=~/Android/Sdk ./build.sh PrismaShizuku_13_6_0.apk
set -euo pipefail
APK="$1"; W=work; rm -rf $W && mkdir -p $W/cls $W/dex
AJAR="$ANDROID_HOME/platforms/android-35/android.jar"
BT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)

apktool d -s -f "$APK" -o $W/app
javac -source 8 -target 8 -cp "$AJAR" -d $W/cls SplashActivity.java TweaksActivity.java
"$BT/d8" --min-api 24 --lib "$AJAR" --output $W/dex $(find $W/cls -name '*.class')
python3 patch_manifest.py $W/app/AndroidManifest.xml
apktool b $W/app -o $W/unsigned.apk
# tambahkan dex splash sebagai classesN.dex (dex asli tidak disentuh)
N=$(unzip -l $W/unsigned.apk | grep -c -E ' classes[0-9]*\.dex$'); N=$((N+1))
mkdir -p $W/inj && cp $W/dex/classes.dex $W/inj/classes$N.dex
(cd $W/inj && zip -q ../unsigned.apk classes$N.dex)
"$BT/zipalign" -f -p 4 $W/unsigned.apk $W/aligned.apk
[ -f my.keystore ] || keytool -genkeypair -keystore my.keystore -alias prisma -keyalg RSA -keysize 2048 -validity 10000 -storepass prisma123 -keypass prisma123 -dname "CN=Prisma"
"$BT/apksigner" sign --ks my.keystore --ks-pass pass:prisma123 --key-pass pass:prisma123 --out PrismaShizuku_splash.apk $W/aligned.apk
"$BT/apksigner" verify -v PrismaShizuku_splash.apk
echo "Selesai: PrismaShizuku_splash.apk"
