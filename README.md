# KalorienMinus

[Android-APK herunterladen](https://github.com/lupperma-pixel/KalorienMinus/releases/latest/download/KalorienMinus.apk)

Ab Android 8. Gewicht, Kalorien und Eiweiß werden lokal gespeichert. Produktsuche und unbekannte Barcodes gehen an Open Food Facts (ODbL). Kameraerkennung mit ZXing 3.5.3 (Apache 2.0).

## Updates

Unter Profil → Softwareupdate die aktuelle APK herunterladen und installieren. Die bisherige App installiert lassen.

## Build

Linux, JDK 21, Android-Plattform 35 unter android-35, Build Tools 35.0.0 unter android-15, ECJ 3.38 als ecj.zip und ZXing core 3.5.3 als core.jar. Lokal mit bash build.sh signieren. release.p12 und pass.txt bleiben privat. GitHub Actions baut den Quellcode, prüft die Signatur und Ressourcen der lokal signierten APK in dist und veröffentlicht neue Versionen.
