# Mahlzeit für Android bauen

Du benötigst JDK 17, Android SDK Platform 37.0 und Android SDK Build Tools 36.0.0.
Setze `ANDROID_HOME` auf das SDK-Verzeichnis. Führe die Befehle im Projektstamm aus.
Der Gradle-Wrapper lädt beim ersten Aufruf Gradle und die benötigten Abhängigkeiten.

## Debug-App und Tests

```sh
./gradlew testDebugUnitTest checkFdroidMetadata assembleDebug
```

Die APK liegt unter `build/outputs/apk/debug/Mensaplan-debug.apk`.
Der technische Dateiname bleibt für den bisherigen F-Droid-Downloadpfad bei `Mensaplan`. Der App-Name ist seit Version 1.1.0 „Mahlzeit“. Die Paket-ID bleibt `org.mensaplan.app`.
Für Gerätetests einen leeren Testemulator starten und mit `adb devices` prüfen,
dass nur dieser Emulator verbunden ist. Dann die Tests ausführen.

```sh
./gradlew connectedDebugAndroidTest
```

## GitHub Actions

[Android CI](https://github.com/MadEyez/mensaplan-android/actions/workflows/ci.yml)
führt bei jedem Push auf `main` und bei Pull Requests mit JDK 17 folgende Aufgaben aus.

```sh
./gradlew --continue check lintRelease checkFdroidMetadata assembleDebug
```

Der Lauf stellt Test- und Lintberichte sowie bei Erfolg die Debug-APK sieben Tage
lang bereit. Die CI benötigt keinen Release-Schlüssel.

`--publish` prüft vor dem Build und vor der Veröffentlichung den neuesten
Push-Lauf von `ci.yml` für den konkreten Commit auf `main`. Nur ein erfolgreicher
Abschluss erlaubt die Veröffentlichung. Bei laufender CI den Abschluss abwarten,
bei Fehlern die Berichte prüfen und nach erfolgreichem Lauf erneut starten.
Die GitHub CLI benötigt Lesezugriff auf Actions. Lokale Builds und `--sign`
bleiben unabhängig von GitHub Actions.

## Reproduzierbaren Build prüfen

Unter Linux im sauberen Git-Arbeitsverzeichnis den gewünschten Commit auschecken
und das Prüfskript ohne Argumente starten. Dafür ist kein Signaturschlüssel nötig.

```sh
./scripts/release.sh
```

Das Skript baut denselben Commit zweimal in getrennten temporären Verzeichnissen,
führt Tests und Lint aus und prüft die F-Droid-Metadaten. Es vergleicht die
unsignierten APKs byteweise und prüft Paketnamen und Version. Bei Erfolg gibt es
den Commit und die SHA-256-Prüfsumme der unsignierten APK aus. Die temporären
Builds werden anschließend gelöscht.

Die signierte APK einer Veröffentlichung hat durch die Signatur eine andere Prüfsumme.

## Lokal veröffentlichen

Ohne Argument prüft `./scripts/release.sh` nur den Build. Mit `--sign` signiert
es zusätzlich lokal und legt die APK unter `build/distributions/` ab.

**`./scripts/release.sh --publish` signiert und veröffentlicht direkt auf
GitHub** (MadEyez/mensaplan-android). Dafür müssen `KEYSTORE` und `ANDROID_HOME`
gesetzt, curl installiert und die GitHub CLI mit Schreibzugriff angemeldet sein
(`gh auth login --hostname github.com`). Das Schlüsselpasswort lokal eingeben.

Vorher Version und Versionscode erhöhen, die Fastlane-Änderungstexte für
de-DE und en-US ergänzen und den geprüften Commit auf main pushen.
Der Arbeitsbaum muss sauber und der neue Tag lokal und auf GitHub frei sein.
Ein separater Aufruf mit `--sign` ist überflüssig. Eine bereits vorhandene
APK muss bytegleich mit der frisch signierten Datei sein.

Für GitHub gehört zusätzlich eine Datei `releases/X.Y.Z.md` in den Release-Commit.
Sie enthält die ausführlichen deutschen Änderungen als Markdown-Liste mit
fettgedruckten Kurzbeschreibungen wie in [1.2.5](releases/1.2.5.md).
Bei fehlender oder leerer Datei bricht `--publish` vor dem Build ab.
Die kurzen Fastlane-Texte bleiben für F-Droid bestimmt.

Das Skript ergänzt die Überschrift „Neu in Mahlzeit X.Y.Z“ und den Abschnitt
„Installation“ mit Paketdaten, APK-Dateinamen und beiden SHA-256-Werten.
Es lädt nur die APK hoch. Danach prüft es den Tag und den
öffentlichen Download. Bei Fehlern nach Beginn des Uploads zuerst auf GitHub
Release, Entwürfe und Tag prüfen. Eine Veröffentlichung wird bei einem
Prüffehler nicht automatisch zurückgenommen.
