# 3D-Druck Studio – Android

Capacitor-Projekt um die Web-App (`www/index.html`). Speichern läuft nativ über das Android-Teilen-Menü (Dateien, Drive, Slicer-App).

## APK bauen – Variante A: GitHub (ohne Installation)
1. Diesen Ordner als eigenes GitHub-Repo hochladen (Inhalt des Ordners = Repo-Root).
2. Tab *Actions* → „APK bauen“ → Run workflow.
3. Fertig: unter *Artifacts* `druck-studio-apk` herunterladen, entpacken, `app-debug.apk` aufs Handy kopieren und installieren (Einstellung „Unbekannte Apps installieren“ erlauben).

## Variante B: lokal
Voraussetzung: Node 20, Android Studio (oder JDK 17 + Android SDK).
```
npm ci
npx cap sync android
cd android && ./gradlew assembleDebug
```
APK: `android/app/build/outputs/apk/debug/app-debug.apk`

Web-App ändern: `www/index.html` bearbeiten, dann `npx cap sync android` und neu bauen.
