# Mahlzeit für Android bauen

Du benötigst JDK 17, Android SDK Platform 37.2 und Android SDK Build Tools 36.0.0.
Setze `ANDROID_HOME` auf das SDK-Verzeichnis. Führe die Befehle im Projektstamm aus.
Der Wrapper lädt beim ersten Aufruf Gradle. Die Abhängigkeiten lädt Gradle, sobald eine Aufgabe sie benötigt.

## Debug-App und Tests

Für Build und Tests brauchst du weder ein meinIBS-Konto noch einen Release-Schlüssel. Die Tests verwenden Demo-Daten, synthetische Konten und nachgebildete Portalantworten.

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

### TLS für den Portalzugriff prüfen

`./gradlew testDebugUnitTest --tests '*PortalTlsTest'` prüft die Verbindung mit einem lokalen MockWebServer und zur Laufzeit erzeugten Testzertifikaten. Dabei wird keine Verbindung zu meinIBS aufgebaut. Die zusätzliche Bibliothek `okhttp-tls` wird nur für JVM-Tests benötigt.

Bei Änderungen an OkHttp oder der TLS-Konfiguration prüfe auch die [Vorgaben für den Portalzugriff](src/main/java/org/mensaplan/app/Portal.kt) und die [Prüfung der Zertifikatskette](src/main/java/org/mensaplan/app/PortalTls.kt). Die Prüfungen für Hostnamen und Vertrauenskette müssen aktiv bleiben. Bei einem abgelehnten Zertifikat darf der Testserver keine Anmeldedaten erhalten.

## Statische Analyse

Führe Android Lint für beide Build-Varianten aus. Die HTML- und XML-Berichte liegen unter `build/reports/` und heißen `lint-results-debug.*` und `lint-results-release.*`. [Android Lint](https://developer.android.com/studio/write/lint)

```sh
./gradlew lintDebug lintRelease
```

## GitHub Actions

[Android CI](https://github.com/MadEyez/Mahlzeit/actions/workflows/ci.yml)
prüft bei jedem Push auf `main` und bei Pull Requests direkt nach dem Checkout die eingecheckte `gradle-wrapper.jar` mit der [Wrapper-Validierung von Gradle](https://github.com/gradle/actions/blob/main/docs/wrapper-validation.md). Nur bei erfolgreicher Prüfung startet der Build mit JDK 17.

```sh
./gradlew --continue check lintRelease checkFdroidMetadata assembleDebug
```

`check` umfasst die JVM-Tests, `lintDebug`, `checkFdroidMetadata` und `checkReleaseDependencies`. `lintRelease` prüft zusätzlich die Release-Variante. Gerätetests laufen separat.

Das CI-Artefakt `pruefberichte` enthält die erzeugten Test- und Lintberichte sowie `release-dependencies.txt`. Bei Erfolg steht auch die Debug-APK bereit. Die Aufbewahrungsfrist beträgt jeweils sieben Tage.

`--publish` prüft vor dem Build und vor der Veröffentlichung den neuesten
Push-Lauf von `ci.yml` für den konkreten Commit auf `main`. Nur ein erfolgreicher
Abschluss erlaubt die Veröffentlichung. Bei laufender CI den Abschluss abwarten,
bei Fehlern die Berichte prüfen und nach erfolgreichem Lauf erneut starten.
Die GitHub CLI benötigt Lesezugriff auf Actions. Lokale Builds und `--sign`
bleiben unabhängig von GitHub Actions.

## Abhängigkeiten aktualisieren

[Dependabot](.github/dependabot.yml) bündelt monatliche Versionsvorschläge für GitHub Actions und Gradle in getrennten Pull Requests. Prüfe die Änderungen und die CI-Ergebnisse vor dem Zusammenführen manuell. Bewerte Sicherheitswarnungen zeitnah, unabhängig vom monatlichen Termin.

- Gleiche bei jeder Action die vollständige Commit-SHA mit dem Release-Tag im offiziellen Repository ab. Behalte die Version als Kommentar neben der SHA in [ci.yml](.github/workflows/ci.yml).
- Vergleiche bei jedem Wrapper-Update vor dem ersten lokalen Build beide SHA-256-Werte mit den [offiziellen Gradle-Prüfsummen](https://gradle.org/release-checksums/). Die Ausgabe von `sha256sum gradle/wrapper/gradle-wrapper.jar` muss zu „Wrapper JAR“ passen. In [gradle-wrapper.properties](gradle/wrapper/gradle-wrapper.properties) muss `distributionSha256Sum` zur Prüfsumme des in `distributionUrl` angegebenen ZIP-Archivs passen.

### Laufzeitbibliotheken abgleichen

Führe bei jedem Bibliotheksupdate den Abgleich auch lokal aus. Gradle vergleicht [DEPENDENCIES.txt](DEPENDENCIES.txt) mit den tatsächlich aufgelösten Artefakten des `releaseRuntimeClasspath`. Die Liste enthält jede direkte und transitive Bibliothek einmal. Der Abhängigkeitsbaum zeigt zusätzlich, warum Gradle eine bestimmte Version gewählt hat.

```sh
./gradlew checkReleaseDependencies
./gradlew dependencies --configuration releaseRuntimeClasspath
git diff --no-index DEPENDENCIES.txt build/reports/release-dependencies.txt
```

Ändert ein Dependabot-Pull-Request die aufgelösten Laufzeitbibliotheken, schlägt die Prüfung zunächst fehl, weil Dependabot `DEPENDENCIES.txt` nicht mitführt. Die aktualisierte Liste steht auch bei Abweichungen im CI-Artefakt `pruefberichte` und nach dem lokalen Lauf unter `build/reports/release-dependencies.txt`.

Prüfe die Änderungen und die Lizenzen in [NOTICE.md](NOTICE.md) und [LICENSES](LICENSES/). Übernimm die geprüfte Liste mit `cp build/reports/release-dependencies.txt DEPENDENCIES.txt` und wiederhole `./gradlew checkReleaseDependencies`.

## Berechtigungen der Release-Variante

Prüfe nach Änderungen an Manifest oder Bibliotheken auch die Einträge, die Android aus den Bibliotheken übernimmt.

```sh
./gradlew processReleaseManifest
manifest=build/intermediates/merged_manifests/release/processReleaseManifest/AndroidManifest.xml
grep -A2 -E '<(uses-)?permission|android:permission=' "$manifest"
```

Bei 1.4.1 (36) enthält das zusammengeführte Manifest zwei `uses-permission`-Einträge. Ihre Herkunft steht in `build/outputs/logs/manifest-merger-release-report.txt`.

- `android.permission.INTERNET` stammt aus dem [App-Manifest](src/main/AndroidManifest.xml). Mahlzeit verbindet sich per HTTPS direkt mit meinIBS, um dich anzumelden, Wochenpläne und Archivdaten abzurufen und Bestellungen, Umbuchungen oder Stornos zu übermitteln. Die [Offline-Demo](PRIVACY.md#offline-demo) braucht keine Verbindung.
- AndroidX Core deklariert und verwendet `org.mensaplan.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` für dynamisch registrierte, nicht exportierte Broadcast-Empfänger. Die Schutzstufe [`signature`](https://developer.android.com/guide/topics/manifest/permission-element#plevel) beschränkt die Berechtigung auf Apps mit demselben Signaturzertifikat.

`android.permission.DUMP` steht am `ProfileInstallReceiver` von AndroidX. [Diese Bedingung](https://developer.android.com/guide/topics/manifest/receiver-element#prmsn) gilt für den Absender eines Broadcasts. Mahlzeit fordert `DUMP` selbst nicht an.

## GitHub-APK prüfen

Lade für dieses Beispiel [Mensaplan-1.4.1.apk](https://github.com/MadEyez/Mahlzeit/releases/download/v1.4.1/Mensaplan-1.4.1.apk) herunter. Führe im Downloadverzeichnis die folgenden Befehle aus und vergleiche die Ergebnisse mit den [Release-Hinweisen zu 1.4.1](https://github.com/MadEyez/Mahlzeit/releases/tag/v1.4.1).

```sh
apk=Mensaplan-1.4.1.apk
tools="$ANDROID_HOME/build-tools/36.0.0"
sha256sum "$apk"
"$tools/apksigner" verify --verbose --print-certs "$apk"
"$tools/aapt" dump permissions "$apk"
```

| Prüfung | Erwarteter SHA-256-Wert für 1.4.1 |
|---|---|
| Signierte APK | `0be66b84768b8c9b008b4a69787d94bb4b4be85cc16f33a889dc7796cfc9de10` |
| Signaturzertifikat (`Signer #1 certificate SHA-256 digest`) | `ef465b73ed9beac8cd5ff4b3d40a4902b60a8f44e147e3f161d5d851ebbbc415` |

Der Datei-Hash gilt genau für diesen Download. [`apksigner`](https://developer.android.com/tools/apksigner) muss die Signatur erfolgreich prüfen (`Verifies`) und genau einen Signierer mit dem angegebenen Zertifikatsfingerabdruck ausweisen. Brich die Installation bei Abweichungen ab. Mit `aapt` kannst du die angeforderten Berechtigungen mit dem Manifest oben vergleichen.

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

**Lokaler Doppelbuild.** Am 02.01.2027 erzeugte das Skript für [v1.4.1](https://github.com/MadEyez/Mahlzeit/commit/fc3d9e1c65cae4bd566e39905f6d4732d9033719) mit Temurin 17 zwei bytegleiche unsignierte APKs mit SHA-256 `b9608d284cc6d47d15d05aa12a55de4bfb36793c5ea03df67e080b15fe8bddb9`. Die Signatur ändert die Prüfsumme der veröffentlichten Datei.

**Unabhängiger Nachbau.** Das [F-Droid-Bauprotokoll für 1.3.0 (34)](https://f-droid.org/repo/org.mensaplan.app_34.log.gz) bestätigt den erfolgreichen [Vergleich des Nachbaus](https://f-droid.org/docs/Reproducible_Builds/) mit der GitHub-APK vom Tag `v1.3.0`. Dieser Nachweis gilt nur für diese Version. Prüfe bei weiteren Versionen den [Buildstatus](https://f-droid.org/repo/status/build.json) und den [Katalog](https://f-droid.org/packages/org.mensaplan.app/). Ersetze für das zugehörige Protokoll die `34` im Dateinamen durch den jeweiligen Versionscode.

## Lokal veröffentlichen

Ohne Argument prüft `./scripts/release.sh` nur den Build. Mit `--sign` signiert
es zusätzlich lokal und legt die APK unter `build/distributions/` ab.

**`./scripts/release.sh --publish` signiert und veröffentlicht direkt auf
GitHub** (MadEyez/Mahlzeit). Dafür müssen `KEYSTORE` und `ANDROID_HOME`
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
