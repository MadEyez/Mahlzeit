<p align="center">
  <img src="docs/readme/mahlzeit.png" width="100%" alt="Mahlzeit! – Dein Schulessen mit meinIBS. Für Android. Beispiel für den Wochenplan mit gebuchter Gemüse-Lasagne.">
</p>

<h1 align="center">Mahlzeit für Android</h1>

<p align="center">
  <strong>Ab Android 8.0 · Kostenlos · Werbefrei · Open Source</strong><br>
  Wochenplan ansehen, Schulessen bestellen und das Guthaben für jedes Kind im Blick behalten.
</p>

<p align="center">
  <a href="https://f-droid.org/de/packages/org.mensaplan.app/"><img src="docs/readme/f-droid.svg" width="248" alt="Mahlzeit auf F-Droid öffnen"></a>
  <a href="https://github.com/MadEyez/Mahlzeit/releases/latest"><img src="docs/readme/github.svg" width="248" alt="Neueste Version mit APK auf GitHub öffnen"></a>
</p>

<p align="center">
  <a href="#installation">Installation</a> ·
  <a href="#offline-demo">Offline-Demo</a> ·
  <a href="#ansichten">Ansichten</a> ·
  <a href="#hilfe">Hilfe</a> ·
  <a href="#teilen">Teilen</a> ·
  <a href="PRIVACY.md">Datenschutz</a>
</p>

Mahlzeit ist eine **unabhängige, inoffizielle App** für Schulen, die meinIBS nutzen. Für Bestellungen brauchst du den Zugang deiner Einrichtung. Die App verbindet sich direkt per HTTPS mit meinIBS, ohne eigenen Kontoserver oder Tracker.

## Installation

Installiere Mahlzeit über **F-Droid** oder lade die APK von **GitHub** herunter. Beide Wege funktionieren ohne Google Play Store.

<details>
<summary><strong>Was ist F-Droid und warum brauche ich keinen Play Store?</strong></summary>

F-Droid ist ein unabhängiger App-Store für freie, quelloffene Android-Apps. Du kannst Mahlzeit dort ohne Google- oder F-Droid-Konto installieren und erhältst Hinweise auf Updates. Neue Versionen erscheinen manchmal später als auf GitHub.

Mehr über F-Droid erfährst du hier.

- [Verbraucherzentrale – Apps und Datenschutz](https://www.verbraucherzentrale.de/wissen/digitale-welt/mobilfunk-und-festnetz/apps-und-datenschutz-so-schuetzen-sie-ihre-persoenlichen-daten-6431)
- [Silver Tipps – F-Droid einfach erklärt](https://www.silver-tipps.de/f-droid-freie-apps-fuer-android-smartphones/)
- [Mobilsicher – F-Droid im Vergleich zum Play Store](https://mobilsicher.de/ratgeber/verbraucherfreundlich-f-droid) (Stand Januar 2024)

</details>

<details>
<summary><strong>Über F-Droid installieren</strong> · Schritt für Schritt</summary>

1. Öffne [f-droid.org](https://f-droid.org/de/) auf deinem Android-Handy und wähle „F-Droid herunterladen“. Wenn du F-Droid schon hast, gehe direkt zu Schritt 3.
2. Öffne die Datei. Erlaube dem Browser bei Bedarf die Installation aus dieser Quelle. Installiere F-Droid und entziehe dem Browser danach die Freigabe wieder.
3. Starte F-Droid und warte, bis der Katalog geladen ist. Suche nach „Mahlzeit“ für meinIBS oder öffne den [Eintrag von Mahlzeit](https://f-droid.org/de/packages/org.mensaplan.app/).
4. Tippe in F-Droid auf „Installieren“. Falls Android nachfragt, erlaube F-Droid, Apps zu installieren. Dafür braucht F-Droid eine eigene Freigabe.

F-Droid kann Updates automatisch installieren. Je nach Gerät und Einstellungen musst du sie bestätigen.

</details>

<details>
<summary><strong>APK von GitHub installieren</strong> · Ohne weiteren App-Store</summary>

1. Öffne die [neueste Veröffentlichung](https://github.com/MadEyez/Mahlzeit/releases/latest). Tippe unter „Assets“ auf die Datei mit der Endung `.apk`. Der Dateiname beginnt mit `Mensaplan-`, weil die App früher Mensaplan hieß.
2. Öffne die heruntergeladene Datei. Wenn Android nachfragt, erlaube dem Browser oder der Dateien-App die Installation aus dieser Quelle.
3. Tippe auf „Installieren“ und entziehe der verwendeten App anschließend die Freigabe wieder.

In den Release-Hinweisen findest du die Änderungen und die SHA-256-Prüfsummen für APK und Signaturzertifikat. Die [Bauanleitung](BUILD.md#github-apk-prüfen) zeigt an einem Beispiel, wie du beide Werte prüfst.

**Updates** lädst du selbst über denselben Link. Installiere die neue APK über die bisherige Version. Bei einem regulären Update bleiben Konten und Einstellungen erhalten.

</details>

Bei einer Sicherheitswarnung lies vor dem Installieren die [Hinweise unter Hilfe](#hilfe).

## Offline-Demo

Tippe über den Anmeldefeldern auf „Offline-Demo ansehen“. Probiere mit Mia und Ben aus, wie du Essen bestellst, umbuchst oder stornierst. Dafür brauchst du weder Konto noch Internet. Die Demo sendet keine Bestellungen an deine Mensa.

Wähle Mia oder Ben und öffne das Menü „Schülermodus“. Dort kannst du die Option „Ohne Sicherheitsabfrage buchen“ ausprobieren. Für den Demo-Schülermodus stellst du die Abfrage unter „Rechte im Schülermodus“ getrennt ein.

<details>
<summary>Wie teste ich Archiv und Widgets?</summary>

Öffne „Archiv“ und tippe auf „Import testen“, um pro Demokonto bis zu zwei weitere Wochen hinzuzufügen. Du kannst den Import anhalten und fortsetzen. Alle Archivwochen sind schreibgeschützt.

Ohne eingerichtetes Konto und bei ausgeschaltetem Schülermodus kannst du auf dem Startbildschirm unter „Widgets“ → „Mahlzeit“ für beide Größen „Demo · Mia“ oder „Demo · Ben“ auswählen. Die Beispieldaten sind fest. Nach der Anmeldung kannst du dem Widget ein eigenes Konto zuordnen oder es entfernen.

</details>

<details>
<summary>Was bleibt nach der Demo gespeichert?</summary>

Beim Beenden oder Zurücksetzen verwirft die App die Beispieldaten und Änderungen wie Demo-PIN, Freigaben und Design. Sie merkt sich, welche Anleitungen du geschlossen hast.

Ein bereits aktiver Schülermodus gilt auch in der Demo. Echte Konten und Widgets bleiben unverändert. Mit „Zurück zum Plan“ öffnest du deinen gespeicherten Offline-Plan.

</details>

## Ansichten

Alle Bilder zeigen Beispieldaten. Tippe auf ein Bild, um es zu vergrößern.

<p align="center">
  <a href="fastlane/metadata/android/de-DE/images/phoneScreenshots/1.png"><img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/1.png" width="31%" alt="Heute-Karte mit gebuchter Gemüse-Lasagne und Preis für die Umbuchung"></a>
  <a href="fastlane/metadata/android/de-DE/images/phoneScreenshots/6.png"><img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/6.png" width="31%" alt="Widgets für mehrere Beispielkonten in drei Farben"></a>
  <a href="fastlane/metadata/android/de-DE/images/phoneScreenshots/2.png"><img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/2.png" width="31%" alt="Rechte im Schülermodus mit separater Option für Buchungen ohne Sicherheitsabfrage"></a>
</p>

<details>
<summary>Weitere Bilder zu Bestellungen, Konten, Filtern und Gerichtssymbolen</summary>

<p align="center">
  <a href="fastlane/metadata/android/de-DE/images/phoneScreenshots/8.png"><img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/8.png" width="31%" alt="Bestellung mit Preis und Menükennzeichen vor dem Bestätigen"></a>
  <a href="fastlane/metadata/android/de-DE/images/phoneScreenshots/7.png"><img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/7.png" width="31%" alt="Kontomenü mit Kontofarbe, Essenspreisen und Sicherheitsabfrage"></a>
  <a href="fastlane/metadata/android/de-DE/images/phoneScreenshots/5.png"><img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/5.png" width="31%" alt="Nur gebuchte Gerichte im dunklen Design"></a>
  <a href="fastlane/metadata/android/de-DE/images/phoneScreenshots/3.png"><img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/3.png" width="31%" alt="Auswahl der Gerichtssymbole"></a>
  <a href="fastlane/metadata/android/de-DE/images/phoneScreenshots/4.png"><img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/4.png" width="31%" alt="Auswahl der Wochentage"></a>
</p>

</details>

## Funktionen

- **Wochenplan** – Sieh auf einen Blick, was es heute gibt. Wähle die Wochentage oder zeige nur gebuchte Gerichte an. Wenn du einen Tag ausblendest, bleiben deine Bestellungen für diesen Tag bestehen.
- **Bestellungen** – Standardmäßig bestätigst du jede Bestellung, Umbuchung und Stornierung. „Änderung bestätigt“ erscheint normalerweise kurz am unteren Bildschirmrand. Wenn du Preise eingeblendet hast und sich ein Menüpreis bei der Nachprüfung geändert hat, bleibt ein Hinweis im Plan sichtbar. Prüfe den Preis im Portal. Die Bestellung ist bestätigt.
- **Sicherheitsabfrage** – Unter „Konto“ → „Einstellungen“ kannst du „Ohne Sicherheitsabfrage buchen“ aktivieren. Dann sind Bestellungen, Umbuchungen und Stornierungen für das aktuelle Konto mit einem Tipp verbindlich. Im Schülermodus bleibt die Abfrage aktiv, bis du sie separat unter „Rechte im Schülermodus“ für alle Konten ausschaltest. Das gibt keine weiteren Aktionen frei.
- **Mehrere Kinder** – Verwalte mehrere Konten mit eigenen Namen, Farben und Widgets.
- **Schülermodus mit PIN** – Lege für alle Konten auf dem Gerät fest, ob dein Kind bestellen, umbuchen oder stornieren darf. Preise und Guthaben gibst du getrennt frei. Im Plan und bei der Bestätigung sieht dein Kind den Anzeigenamen, Vornamen oder ein Kontokürzel. Die Anmeldekennung bleibt verborgen.
- **Widgets** – Sieh auf dem Startbildschirm, was heute und morgen gebucht ist. Ohne Buchung steht bei verfügbaren Gerichten „Keine Bestellung“. Preise und Guthaben bleiben ausgeblendet.
- **Gerichtsbilder und Bewertungen** – Wähle aus 67 Motiven und bewerte die Gerichte.
- **Offline-Archiv** – Lies gespeicherte Pläne ohne Internet. Ab 48 Stunden warnt die App vor veralteten Plänen.

## Hilfe

<details>
<summary>Die Abmeldung konnte nicht vollständig gespeichert werden. Was jetzt?</summary>

Prüfe den freien Speicherplatz und öffne die App erneut. Bis die App die Abmeldung abschließen kann, bleiben der alte Plan und die zugehörigen Widgets gesperrt. Dein Archiv bleibt erhalten, wenn du beim Abmelden keine Löschung gewählt hast.

</details>

<details>
<summary>Warum sieht meine App anders aus als auf den Bildern?</summary>

Neue Versionen erscheinen zuerst auf GitHub. Bei F-Droid können deshalb noch Funktionen fehlen. Welche Preise und Funktionen du siehst, hängt auch von deiner Einrichtung ab.

</details>

<details>
<summary>Android zeigt eine Warnung. Was soll ich tun?</summary>

Prüfe, ob du die Datei selbst von [F-Droid](https://f-droid.org/de/) oder den [Mahlzeit-Releases auf GitHub](https://github.com/MadEyez/Mahlzeit/releases/latest) geladen hast. Wenn du unsicher bist, brich ab. **Warnt Play Protect ausdrücklich vor einer schädlichen App, brich die Installation ab und lass den Schutz eingeschaltet.** [Mehr zu Play Protect](https://support.google.com/googleplay/answer/2812853?hl=de)

„Aus dieser Quelle zulassen“ betrifft die Berechtigung zum Installieren. Du kannst sie für den Browser unter „Einstellungen“ → „Apps“ → „Spezieller App-Zugriff“ → „Unbekannte Apps installieren“ wieder ausschalten.

</details>

<details>
<summary>Samsung oder Family Link blockiert die Installation</summary>

**Samsung Galaxy** – Prüfe unter „Sicherheit und Datenschutz“ die [Automatische Sperre](https://www.samsung.com/de/support/mobile-devices/schutze-dein-galaxy-gerat-mit-der-neuen-automatischen-sperrfunktion/). Sie kann auch spätere Updates verhindern. Falls du die Sperre vorübergehend ausgeschaltet hast, schalte sie nach der Installation wieder ein.

**Family Link** – Prüfe als Elternteil in den Geräteeinstellungen des betreuten Kontos, ob Installationen aus anderen Quellen erlaubt sind. Nimm vorübergehende Freigaben nach der Installation zurück. Richte vor der Übergabe den Schülermodus in Mahlzeit ein.

</details>

<details>
<summary>Warum meldet F-Droid „Unerwünschte Merkmale“?</summary>

Die [Hinweise von F-Droid](https://f-droid.org/de/docs/Anti-Features/) beziehen sich bei Mahlzeit auf die Abhängigkeit von meinIBS. Für echte Pläne und Bestellungen braucht die App genau dieses Portal. Dessen Software ist nicht quelloffen. Die Offline-Demo funktioniert ohne das Portal.

</details>

<details>
<summary>Was passiert mit meinen Zugangsdaten?</summary>

Benutzername und Passwort gehen direkt an meinIBS. Mahlzeit speichert deine Zugangsdaten nur dann verschlüsselt auf dem Gerät, wenn du „Angemeldet bleiben“ aktivierst. Der Schlüssel liegt im Android Keystore. Die App kann dich dann schon beim Start automatisch anmelden.

Pläne bleiben auch ohne automatische Anmeldung lokal gespeichert. Das gilt ebenfalls für Bewertungen, eigene Symbole, Filter und Archiv. In der [Datenschutzerklärung](PRIVACY.md) steht, wie du die Daten löschst. Du kannst sie auch offline lesen, vor der Anmeldung oder am Ende des Wochenplans.

</details>

<details>
<summary>Eine Bestellung hat den Status „unklar“. Was jetzt?</summary>

Prüfe zuerst im meinIBS-Portal, ob die Änderung angekommen ist, bevor du erneut bestellst. Mahlzeit verwendet die interne Schnittstelle von meinIBS. Änderungen am Portal können die App beeinträchtigen. Welche Funktionen verfügbar sind, hängt von deiner Einrichtung ab.

</details>

<details>
<summary>Wie zuverlässig sind die Bilder und Menükennzeichen?</summary>

Mahlzeit entstand anhand einer einzelnen Mensa. Bei regionalen Namen kann das Bild danebenliegen. Die App erkennt bestimmte Kürzel im Menütitel für vegetarisch, Geflügel, Rind, Schwein und Fisch. Andere Mensen können dieselben Kürzel anders verwenden.

**Ein fehlendes Symbol schließt keine Zutat aus.** Prüfe Zutaten und Allergene im Original bei meinIBS oder frage direkt bei deiner Mensa nach.

</details>

<details>
<summary>Warum gibt es Mahlzeit nur für Android?</summary>

Für iPhone und iPad müsste ich eine zweite App entwickeln, testen und pflegen. Unter Android kann ich Mahlzeit über F-Droid und GitHub ohne laufende Veröffentlichungsgebühren anbieten.

In der EU erlaubt Apple neben dem App Store [alternative App-Marktplätze](https://developer.apple.com/support/alternative-app-marketplace-in-the-eu/). Auch dafür bräuchte ich eine Mitgliedschaft im [Apple Developer Program](https://developer.apple.com/de/help/account/membership/program-enrollment/) für derzeit 99 US-Dollar im Jahr. Wegen des Aufwands und der Kosten konzentriere ich mich auf Android.

</details>

## Projekt und Kontakt

Ich bin [MadEyez](https://github.com/MadEyez) und entwickle Mahlzeit als privates Open-Source-Projekt. Bei Fragen zu deinem Konto, zur Abrechnung oder zum Essen hilft dir deine Einrichtung.

Du hast eine Frage zur App oder einen Fehler gefunden? Schreib mir über [GitHub Issues](https://github.com/MadEyez/Mahlzeit/issues). Beiträge sind öffentlich. Lass bitte Namen, Zugangsdaten, Portalantworten und persönliche Screenshots weg.

Eine Sicherheitslücke in Mahlzeit meldest du vertraulich. [Sicherheitsrichtlinie und Meldeweg](SECURITY.md)

## Teilen

Teile diese Anleitung über das Menü deines Browsers. Um sie auf einem anderen Gerät zu öffnen, scanne den QR-Code mit dessen Kamera.

<p align="center">
  <img src="docs/readme/qr.svg" width="196" alt="QR-Code zur Installationsanleitung für Mahlzeit"><br>
  <a href="docs/readme/qr.svg">QR-Code als SVG</a>
</p>

## Entwicklung

[![Android CI](https://img.shields.io/github/actions/workflow/status/MadEyez/Mahlzeit/ci.yml?branch=main&event=push&label=Android%20CI)](https://github.com/MadEyez/Mahlzeit/actions/workflows/ci.yml)
[![GitHub Release](https://img.shields.io/github/v/release/MadEyez/Mahlzeit?label=GitHub)](https://github.com/MadEyez/Mahlzeit/releases/latest)
[![F-Droid](https://img.shields.io/f-droid/v/org.mensaplan.app?label=F-Droid)](https://f-droid.org/packages/org.mensaplan.app/)
[![Lizenz](https://img.shields.io/github/license/MadEyez/Mahlzeit?label=Lizenz)](LICENSE)

[Änderungen](fastlane/metadata/android/de-DE/changelogs/) · [Bauanleitung und Tests](BUILD.md) · [Beiträge](CONTRIBUTING.md) · [Lizenz](LICENSE)

<details>
<summary>Gerichtssymbole verbessern</summary>

Die App wählt das Bild lokal anhand des Menütitels und zeigt im Auswahl-Dialog passende Vorschläge sowie eine Suche über alle 67 Motive. Ein selbst gewähltes Symbol hat Vorrang und lässt sich auf Wunsch auch für ähnliche Beilagen-Varianten desselben Hauptgerichts merken. Mit „Automatisch“ aktivierst du wieder die Erkennung.

Für regionale Namen gibt es [Testbeispiele](src/test/resources/regional-dishes.tsv). Ergänze pro Zeile den Symbolschlüssel aus [Dish.kt](src/main/java/org/mensaplan/app/Dish.kt), einen Tabulator und einen anonymisierten Menütitel. Prüfe bei neuen Regeln auch eine andere Beilage und einen ähnlich benannten Gegenfall. Die Beispiele laufen mit `./gradlew testDebugUnitTest`.

</details>

## Lizenz

Quellcode, Menüillustrationen und App-Symbol stehen unter [GPL-3.0-or-later](LICENSE), ohne Gewährleistung. Externe Komponenten sind in [NOTICE.md](NOTICE.md) aufgeführt.
