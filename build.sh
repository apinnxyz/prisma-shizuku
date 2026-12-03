#!/usr/bin/env bash
# Butuh: JDK 17+, apktool 2.9+, Android SDK (platforms/android-35, build-tools 35)
# Pakai: ANDROID_HOME=~/Android/Sdk ./build.sh PrismaShizuku_13_6_0.apk
set -euo pipefail
APK="$1"; W=work; rm -rf $W && mkdir -p $W/cls $W/dex $W/src
AJAR="$ANDROID_HOME/platforms/android-35/android.jar"
BT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)

# 1) Siapkan kunci penandatanganan LEBIH DULU, supaya sidik jarinya bisa
#    disuntikkan ke IntegrityGuard sebelum kode dikompilasi.
[ -f my.keystore ] || keytool -genkeypair -keystore my.keystore -alias prisma -keyalg RSA \
    -keysize 2048 -validity 10000 -storepass prisma123 -keypass prisma123 -dname "CN=Prisma"
KTOUT=$(keytool -list -v -keystore my.keystore -storepass prisma123 -alias prisma)
# JDK 17+: "Certificate fingerprint (SHA-256): AA:BB:..."
# JDK lama: "Certificate fingerprints:" lalu baris "	 SHA256: AA:BB:..."
FP=$(echo "$KTOUT" | grep -i "SHA-256\|SHA256" | grep -o '\([0-9A-Fa-f]\{2\}:\)\{10,\}[0-9A-Fa-f]\{2\}' \
    | head -1 | tr -d ':' | tr 'A-F' 'a-f')
[ -n "$FP" ] || { echo "Gagal membaca sidik jari sertifikat" >&2; exit 1; }
echo "Sidik jari sertifikat: $FP"

# 2) Salin source, lalu suntikkan sidik jari ke salinan IntegrityGuard.java.
cp *.java $W/src/
sed -i "s/__EXPECTED_HASH__/$FP/" $W/src/IntegrityGuard.java

apktool d -s -f "$APK" -o $W/app
javac -source 8 -target 8 -cp "$AJAR" -d $W/cls $W/src/*.java
"$BT/d8" --min-api 24 --lib "$AJAR" --output $W/dex $(find $W/cls -name '*.class')
python3 patch_manifest.py $W/app/AndroidManifest.xml
apktool b $W/app -o $W/unsigned.apk
# tambahkan dex splash sebagai classesN.dex (dex asli tidak disentuh)
N=$(unzip -l $W/unsigned.apk | grep -c -E ' classes[0-9]*\.dex$'); N=$((N+1))
mkdir -p $W/inj && cp $W/dex/classes.dex $W/inj/classes$N.dex
(cd $W/inj && zip -q ../unsigned.apk classes$N.dex)
"$BT/zipalign" -f -p 4 $W/unsigned.apk $W/aligned.apk
"$BT/apksigner" sign --ks my.keystore --ks-pass pass:prisma123 --key-pass pass:prisma123 --out PrismaShizuku_splash.apk $W/aligned.apk
"$BT/apksigner" verify -v PrismaShizuku_splash.apk
echo "Selesai: PrismaShizuku_splash.apk (sidik jari tertanam: $FP)"
