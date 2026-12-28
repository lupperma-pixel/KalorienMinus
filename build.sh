#!/bin/bash
set -e
export PATH="$PWD/android-15:$PATH"
mkdir -p out
aapt2 compile --dir res -o resources.zip
aapt2 link -I android-35/android.jar --manifest AndroidManifest.xml -A assets -o raw.apk resources.zip
java -jar ecj.zip -proc:none -source 1.8 -target 1.8 -nowarn -cp android-35/android.jar:core.jar -d out Main.java
(cd out && zip -qr ../app.jar de)
d8 --min-api 26 --lib android-35/android.jar app.jar core.jar
zip -q raw.apk classes.dex
zipalign -f 4 raw.apk aligned.apk
apksigner sign --ks release.p12 --ks-pass file:pass.txt --out KalorienMinus.apk aligned.apk
apksigner verify --verbose KalorienMinus.apk
