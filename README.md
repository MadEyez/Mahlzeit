<p align="center">
  <img src="docs/readme/mahlzeit.png" width="100%" alt="Mahlzeit! – Dein Schulessen mit meinIBS. Kostenlos für Android. Beispiel für den Wochenplan mit gebuchter Gemüse-Lasagne.">
</p>

<h1 align="center">Mahlzeit für Android</h1>

<p align="center">
  <strong>Ab Android 8.0 · Kostenlos · Werbefrei · Open Source</strong><br>
  Wochenplan ansehen, Schulessen bestellen und das Guthaben für jedes Kind im Blick behalten.
</p>

<p align="center">
  <a href="https://f-droid.org/de/packages/org.mensaplan.app/"><img src="docs/readme/f-droid.svg" width="248" alt="Mahlzeit auf F-Droid öffnen"></a>
  <a href="https://github.com/MadEyez/mensaplan-android/releases/latest"><img src="docs/readme/github.svg" width="248" alt="Neueste Version mit APK auf GitHub öffnen"></a>
</p>

<p align="center">
  <a href="#installation">Installation</a> ·
  <a href="#offline-demo">Offline-Demo</a> ·
  <a href="#ansichten">Ansichten</a> ·
  <a href="#hilfe">Hilfe</a> ·
  <a href="#teilen">Teilen</a> ·
  <a href="PRIVACY.md">Datenschutz</a>
</p>

Mahlzeit ist eine **unabhängige, inoffizielle App** für Schulen, die meinIBS nutzen. Für echte Bestellungen brauchst du den Zugang deiner Einrichtung. Die App verbindet sich direkt über HTTPS mit meinIBS. Es gibt keinen eigenen Kontoserver und keine Tracker.

## Installation

Du kannst Mahlzeit über **F-Droid** installieren oder die signierte APK bei der neuesten Veröffentlichung auf **GitHub** unter „Assets“ herunterladen. Beide Wege funktionieren ohne Google Play Store.

<details>
<summary><strong>Was ist F-Droid und warum brauche ich keinen Play Store?</strong></summary>

F-Droid ist ein unabhängiger App-Store für Android. Du kannst Mahlzeit dort direkt installieren und wirst über Updates informiert. Dafür brauchst du weder ein Google-Konto noch ein Konto bei F-Droid. Für echte Bestellungen brauchst du weiterhin den meinIBS-Zugang deiner Einrichtung.

Im offiziellen F-Droid-Katalog findest du ausschließlich freie, quelloffene Apps. Die Auswahl ist kleiner als im Google Play Store. Neue Versionen können etwas später erscheinen als auf GitHub.

Wenn du mehr über F-Droid erfahren möchtest, findest du hier unabhängige Informationen.

- [Verbraucherzentrale – Apps und Datenschutz](https://www.verbraucherzentrale.de/wissen/digitale-welt/mobilfunk-und-festnetz/apps-und-datenschutz-so-schuetzen-sie-ihre-persoenlichen-daten-6431)
- [Silver Tipps – F-Droid einfach erklärt](https://www.silver-tipps.de/f-droid-freie-apps-fuer-android-smartphones/)
- [Mobilsicher – F-Droid im Vergleich zum Play Store](https://mobilsicher.de/ratgeber/verbraucherfreundlich-f-droid) (Stand Januar 2024)

</details>

<details>
<summary><strong>Über F-Droid installieren</strong> · Schritt für Schritt</summary>

1. Öffne [f-droid.org](https://f-droid.org/de/) auf deinem Android-Handy und wähle **F-Droid herunterladen**. Wenn du F-Droid schon hast, gehe direkt zu Schritt 3.
2. Öffne die Datei. Erlaube dem Browser bei Bedarf die Installation aus dieser Quelle. Installiere F-Droid und entziehe dem Browser danach die Freigabe wieder.
3. Starte F-Droid und warte, bis der Katalog geladen ist. Suche nach **Mahlzeit** für meinIBS oder öffne den [Eintrag von Mahlzeit](https://f-droid.org/de/packages/org.mensaplan.app/).
4. Tippe in F-Droid auf **Installieren**. Falls Android nachfragt, erlaube F-Droid, Apps zu installieren. Dafür braucht F-Droid eine eigene Freigabe.

F-Droid kann Updates automatisch installieren. Je nach Gerät und Einstellungen musst du sie bestätigen.

</details>

<details>
<summary><strong>APK von GitHub installieren</strong> · Ohne weiteren App-Store</summary>

1. Öffne die [neueste Veröffentlichung](https://github.com/MadEyez/mensaplan-android/releases/latest). Tippe unter **Assets** auf die Datei mit der Endung `.apk`. Der Dateiname beginnt mit `Mensaplan-`, weil die App früher Mensaplan hieß.
2. Öffne die heruntergeladene Datei. Wenn Android nachfragt, erlaube dem Browser oder der Dateien-App die Installation aus dieser Quelle.
3. Bestätige **Installieren** und entziehe der verwendeten App anschließend die Freigabe wieder.

In den Release-Hinweisen findest du die Änderungen und die SHA-256-Prüfsummen für APK und Signaturzertifikat.

**Updates** lädst du selbst über denselben Link. Installiere die neue APK über die bisherige Version. Bei einem regulären Update bleiben Konten und Einstellungen erhalten.

</details>

Bei einer Sicherheitswarnung lies vor dem Installieren die [Hinweise unter Hilfe](#hilfe).

## Offline-Demo

Öffne Mahlzeit und tippe auf **Offline-Demo ansehen**. Ab Version 1.3.0 steht die Schaltfläche über den Anmeldefeldern. Dafür brauchst du weder ein Konto noch Internetzugang. Die Demo sendet keine Bestellungen an deine Mensa.

Mit **Mia und Ben** kannst du ab Version 1.3.0 in zwei Beispielwochen kostenlos bestellen, umbuchen und stornieren. Nach der Bestätigung ändert sich das Beispielguthaben um den Preis oder die Differenz. Unter **Schülermodus** kannst du mit einer Demo-PIN etwa nur Umbuchungen erlauben. Unter **Widgets** siehst du die Änderungen in beiden Vorschauen.

<details>
<summary>Was bleibt nach der Demo gespeichert?</summary>

Mia und Ben haben eigene Preise, Buchungen, Favoriten, Symbole und Filter. Die Demo-PIN und ihre Freigaben gelten nur für diese beiden Konten. Zwei frühere Wochen kannst du im Archiv nachlesen. Beim Zurücksetzen oder Beenden verwirft die Demo alle Änderungen einschließlich Demo-PIN, Rechten und Design. Die App merkt sich, welche Anleitungen du geschlossen hast.

Ein bereits aktiver Schülermodus gilt auch in der Demo. Echte Konten und Widgets bleiben unverändert. Über **Zurück zum Plan** erreichst du deinen zuvor gespeicherten Offline-Plan.

</details>

## Ansichten

Alle Bilder zeigen Beispieldaten. Tippe auf ein Bild, um es zu vergrößern.

<p align="center">
  <a href="fastlane/metadata/android/de-DE/images/phoneScreenshots/1.png"><img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/1.png" width="31%" alt="Heute-Karte mit gebuchter Gemüse-Lasagne und Preis für die Umbuchung"></a>
  <a href="fastlane/metadata/android/de-DE/images/phoneScreenshots/6.png"><img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/6.png" width="31%" alt="Widgets für mehrere Beispielkonten in drei Farben"></a>
  <a href="fastlane/metadata/android/de-DE/images/phoneScreenshots/2.png"><img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/2.png" width="31%" alt="Freigaben im Schülermodus für Umbuchungen, Preise und Guthaben"></a>
</p>

<details>
<summary>Weitere Bilder zu Bestellungen, Konten, Filtern und Gerichtssymbolen</summary>

<p align="center">
  <a href="fastlane/metadata/android/de-DE/images/phoneScreenshots/8.png"><img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/8.png" width="31%" alt="Bestellung mit Preis und Menükennzeichen vor dem Bestätigen"></a>
  <a href="fastlane/metadata/android/de-DE/images/phoneScreenshots/7.png"><img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/7.png" width="31%" alt="Kontomenü mit Farben und Formen"></a>
  <a href="fastlane/metadata/android/de-DE/images/phoneScreenshots/5.png"><img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/5.png" width="31%" alt="Nur gebuchte Gerichte im dunklen Design"></a>
  <a href="fastlane/metadata/android/de-DE/images/phoneScreenshots/3.png"><img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/3.png" width="31%" alt="Auswahl der Gerichtssymbole"></a>
  <a href="fastlane/metadata/android/de-DE/images/phoneScreenshots/4.png"><img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/4.png" width="31%" alt="Auswahl der Wochentage"></a>
</p>

</details>

## Funktionen

- **Wochenplan und Heute-Karte** – Wechsle die Woche per Wischgeste oder Pfeiltaste. Die Heute-Karte trägt die Kontofarbe. Wähle die Wochentage pro Konto und blende mit „Nur gebucht“ offene Gerichte aus. Der Kreispfeil aktualisiert den Plan. Daneben stehen Datum und Uhrzeit des letzten Abrufs.
- **Bestellen, umbuchen und stornieren** – Prüfe Konto, Datum und Gericht. Erst wenn du bestätigst, wird die Änderung verbindlich. Bei aktivierter Preisanzeige erscheint der von meinIBS gelieferte Preis auf „Bestellen“ und „Umbuchen“, neben „Gebucht“ und im Bestätigungsdialog.
- **Schülermodus mit PIN** – Lege für alle Konten dieser Installation fest, ob dein Kind bestellen, umbuchen oder stornieren darf. Preise und Guthaben gibst du getrennt frei. Auch Bewertungen, Symbole und Design lassen sich steuern. Die fünfstellige PIN schützt das Kontomenü nach jedem App-Wechsel.
- **Mehrere Kinder** – Vergib eigene Anzeigenamen. Die App kennzeichnet den Anfangsbuchstaben automatisch mit einer Farbe und Form. Unter **Konto → Einstellungen → Kontofarbe** wählst du Denim (Kreis), Petrol (abgerundetes Quadrat) oder Pflaume (Blatt). Mehrere Konten dürfen dieselbe Farbe haben. Die Widgets übernehmen die Auswahl.
- **Widgets** – „Heute“ und „Heute und morgen“ zeigen gespeicherte Gerichte und Buchungen ohne Preise oder Guthaben. Wähle pro Widget das Konto und passe die Größe auf dem Startbildschirm an. Je nach Platz stehen Kontokürzel, Gericht und Bild neben- oder untereinander.
- **Gerichtsbilder und Bewertungen** – Wähle aus 67 eigenen 3D-Motiven und bewerte das Essen mit Herz oder Daumen runter. Tippe unten links auf die Tierköpfe oder den Keimling, um die Menükennzeichen der Mensa zu lesen. Sie bleiben beim Bildwechsel erhalten.
- **Offline-Archiv** – Importiere vergangene Wochen und lies sie später ohne Internet. Ab 48 Stunden warnt Mahlzeit vor veralteten Plänen.

## Hilfe

<details>
<summary>Warum sieht meine App anders aus als auf den Bildern?</summary>

Neue Versionen erscheinen zuerst auf GitHub. Bis F-Droid sie bereitstellt, können dort zum Beispiel einige Gerichtsbilder oder Funktionen der Demo fehlen. Welche Preise und Funktionen verfügbar sind, hängt auch von deiner Einrichtung ab.

</details>

<details>
<summary><strong>Android zeigt eine Warnung. Was soll ich tun?</strong></summary>

Prüfe, ob du die Datei selbst von [F-Droid](https://f-droid.org/de/) oder den [Mahlzeit-Releases auf GitHub](https://github.com/MadEyez/mensaplan-android/releases/latest) geladen hast. Wenn du unsicher bist, brich ab. **Warnt Play Protect ausdrücklich vor einer schädlichen App, brich die Installation ab und lass den Schutz eingeschaltet.** [Mehr zu Play Protect](https://support.google.com/googleplay/answer/2812853?hl=de)

„Aus dieser Quelle zulassen“ betrifft die Berechtigung zum Installieren. Du kannst sie für den Browser unter **Einstellungen → Apps → Spezieller App-Zugriff → Unbekannte Apps installieren** wieder ausschalten.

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

Benutzername und Passwort gehen direkt an meinIBS. Nur bei **Angemeldet bleiben** speichert Mahlzeit sie verschlüsselt auf dem Gerät. Der Schlüssel liegt im Android Keystore. Die App kann dich dann schon beim Start automatisch anmelden.

Pläne bleiben auch ohne automatische Anmeldung lokal gespeichert. Das gilt ebenfalls für Bewertungen, eigene Symbole, Filter und Archiv. In der [Datenschutzerklärung](PRIVACY.md) steht, wie du die Daten löschst.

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
<summary>Gibt es Mahlzeit für iPhone oder iPad?</summary>

Mahlzeit gibt es nur für Android. Öffne das meinIBS-Portal deiner Einrichtung in Safari und wähle im Teilen-Menü **Zum Home-Bildschirm**.

</details>

## Projekt und Kontakt

Ich entwickle Mahlzeit als privates Open-Source-Projekt, damit du auch bei mehreren Kindern den Überblick über das Schulessen behältst. Auf GitHub findest du mich als [MadEyez](https://github.com/MadEyez).

Mahlzeit ist unabhängig von meinIBS, Schulen und Caterern. Bei Fragen zu deinem Konto, der Abrechnung oder dem Essen hilft dir deine Einrichtung.

Du hast eine Frage zur App oder einen Fehler gefunden? Schreib mir über [GitHub Issues](https://github.com/MadEyez/mensaplan-android/issues). Beiträge sind öffentlich. Bitte lass Namen, Zugangsdaten, Portalantworten und persönliche Screenshots weg.

## Teilen

<p align="center">
  <a href="https://github.com/MadEyez/mensaplan-android/blob/main/README.md"><img src="docs/readme/qr.svg" width="196" alt="QR-Code zur Installationsanleitung im GitHub-Repository"></a><br>
  <a href="https://github.com/MadEyez/mensaplan-android/blob/main/README.md"><strong>Anleitung öffnen und Link weitergeben</strong></a> ·
  <a href="docs/readme/qr.svg">QR-Code als SVG</a>
</p>

## Entwicklung

[![Android CI](https://img.shields.io/github/actions/workflow/status/MadEyez/mensaplan-android/ci.yml?branch=main&event=push&label=Android%20CI)](https://github.com/MadEyez/mensaplan-android/actions/workflows/ci.yml)
[![GitHub Release](https://img.shields.io/github/v/release/MadEyez/mensaplan-android?label=GitHub)](https://github.com/MadEyez/mensaplan-android/releases/latest)
[![F-Droid](https://img.shields.io/f-droid/v/org.mensaplan.app?label=F-Droid)](https://f-droid.org/packages/org.mensaplan.app/)
[![Lizenz](https://img.shields.io/github/license/MadEyez/mensaplan-android?label=Lizenz)](LICENSE)

[Änderungen](fastlane/metadata/android/de-DE/changelogs/) · [Bauanleitung](BUILD.md) · [Lizenz](LICENSE)

<details>
<summary>Neue Funktionen im Entwicklungsstand</summary>

Die folgenden Funktionen gehören zum Entwicklungsstand und können in veröffentlichten Versionen noch fehlen.

- **Demo-Archiv** – Über **Archiv → Import testen** kannst du pro Konto bis zu zwei weitere Wochen hinzufügen. Du kannst den Import anhalten und fortsetzen. Alle Archivwochen sind schreibgeschützt.
- **Beispielwidgets** – Ohne eingerichtetes Konto und bei ausgeschaltetem Schülermodus kannst du unter **Widgets → Mahlzeit** für beide Größen „Demo · Mia“ oder „Demo · Ben“ auswählen. Die Beispieldaten sind fest. Nach einer Anmeldung kannst du ein eigenes Konto zuordnen oder das Widget entfernen.
- **Datenschutz** – Der vollständige Text ist vor der Anmeldung und am Ende des Wochenplans über **Datenschutz** erreichbar.

</details>

Mit JDK 17/21, Android SDK Platform 37.0, Build Tools 36.0.0 und gesetztem `ANDROID_HOME` kannst du die App lokal bauen.

```sh
./gradlew testDebugUnitTest checkFdroidMetadata assembleDebug
```

Details zu Gerätetests und reproduzierbaren Builds stehen in [BUILD.md](BUILD.md).

## Gerichtssymbole verbessern

Die App wählt das Bild lokal anhand des Menütitels und zeigt im Auswahl-Dialog passende Vorschläge sowie eine Suche über alle 67 Motive. Ein selbst gewähltes Symbol hat Vorrang und lässt sich auf Wunsch auch für ähnliche Beilagen-Varianten desselben Hauptgerichts merken. Mit „Automatisch“ aktivierst du wieder die Erkennung.

Für regionale Namen gibt es [Testbeispiele](src/test/resources/regional-dishes.tsv). Ergänze pro Zeile den Symbolschlüssel aus [Dish.kt](src/main/java/org/mensaplan/app/Dish.kt), einen Tabulator und einen anonymisierten Menütitel. Prüfe bei neuen Regeln auch eine andere Beilage und einen ähnlich benannten Gegenfall. Die Beispiele laufen mit `./gradlew testDebugUnitTest`.

## Lizenz

Quellcode, Menüillustrationen und App-Symbol stehen unter [GPL-3.0-or-later](LICENSE), ohne Gewährleistung. Externe Komponenten sind in [NOTICE.md](NOTICE.md) aufgeführt.
