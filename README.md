# Mahlzeit

[![Android CI](https://github.com/MadEyez/mensaplan-android/actions/workflows/ci.yml/badge.svg?branch=main&event=push)](https://github.com/MadEyez/mensaplan-android/actions/workflows/ci.yml)

**Wochenplan, Bestellungen und Guthaben für meinIBS auf Android** (ab Android 8.0). Unabhängiger Open-Source-Client — verbindet sich direkt über HTTPS mit meinIBS, ohne eigenen Server, Werbung oder Tracker.

[Datenschutz](PRIVACY.md) · [Änderungen](fastlane/metadata/android/de-DE/changelogs/) · [Bauanleitung](BUILD.md) · [Lizenz](LICENSE)

## Ansichten (Beispieldaten)

<p>
  <img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/1.png" width="30%" alt="Heute-Karte in Denim mit gebuchter Gemüse-Lasagne und Preis auf dem Umbuchen-Button">
  <img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/2.png" width="30%" alt="Schülermodus mit Umbuchungen und Preisen ohne Guthaben">
  <img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/3.png" width="30%" alt="Symbole für Gerichte auswählen">
  <img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/4.png" width="30%" alt="Auswahl der Wochentage">
  <img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/5.png" width="30%" alt="Nur gebuchte Gerichte im dunklen Design mit Petrol">
  <img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/6.png" width="30%" alt="Widget-Vorschau für drei Beispielkonten in Denim, Petrol und Pflaume">
  <img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/7.png" width="30%" alt="Kontomenü mit Vorschau aller drei Kontofarben und ausgewähltem Pflaumenblatt">
  <img src="fastlane/metadata/android/de-DE/images/phoneScreenshots/8.png" width="30%" alt="Bestellung vor dem Absenden mit Preis und Kennzeichen für Rind und Schwein prüfen">
</p>

## Funktionen

- **Wochenplan & Heute-Karte:** Aktuelle Woche per Wischen oder Pfeilen durchblättern, mit Heute-Karte in der Kontofarbe, Wochentagsfilter pro Konto und „Nur gebucht“. Der Kreispfeil bei den Filtern lädt die Woche neu. Daneben stehen Datum und Uhrzeit des letzten Abrufs.
- **Bestellen, umbuchen & stornieren:** Bei aktivierter Preisanzeige steht der verfügbare Preis direkt auf „Bestellen“ und „Umbuchen“ oder neben „Gebucht“. Verbindliche Änderungen erst nach ausdrücklicher Bestätigung mit Konto, Datum, Gericht und — sofern meinIBS ihn liefert — dem Essenspreis.
- **Gerichte auf einen Blick:** Wähle aus 67 eigenen 3D-Motiven und bewerte Gerichte mit Herz oder Daumen runter. Tippe auf die Tierköpfe oder den Keimling unten links, um die Menükennzeichen deiner Mensa zu lesen (*Vegetarisch, Geflügel, Rind, Schwein, Fisch*). Die Kennzeichen bleiben bei einem Bildwechsel erhalten.
- **Startbildschirm-Widgets:** Zwei größenveränderbare Widgets (*Heute* und *Heute und morgen*) mit eigener Kontoauswahl — zeigen gespeicherte Gerichte und den Buchungsstatus ohne Preise oder Guthaben. Je nach Größe stehen Kontokürzel, Gericht und Bild nebeneinander oder untereinander.
- **Schülermodus mit PIN:** Fünfstellige PIN (sperrt das Kontomenü beim Verlassen der App wieder) und einzeln schaltbare Rechte für Neubestellen, Umbuchen, Stornieren, Preise, Guthaben, Bewertungen, Symbole und Design.
- **Mehrere Konten & Offline-Archiv:** Farbe und Form des Anfangsbuchstabens helfen dir, deine Konten zu unterscheiden. Die App vergibt automatisch Denim (Kreis), Petrol (abgerundetes Quadrat) und Pflaume (Blatt). Unter **Konto → Einstellungen → Kontofarbe** kannst du die Kombination pro Konto ändern. Die Widgets übernehmen die Auswahl. Mehrere Konten können dieselbe Farbe verwenden. Du kannst eigene Anzeigenamen vergeben, die Anmeldung über den Android Keystore speichern und vergangene Wochen importieren. Ab 48 Stunden warnt die App vor alten Daten.
- **Offline-Demo & Anleitung:** Zwei erfundene Beispielwochen direkt von der Startseite ohne Anmeldung ausprobieren. Der Kreispfeil lädt die Beispielwoche lokal neu. Eine integrierte Schritt-für-Schritt-Tour erklärt die Bedienung in der App.

## Hinweise

- **Inoffizieller Client:** Mahlzeit nutzt die interne Schnittstelle von meinIBS; Funktionsumfang und Menükennzeichen hängen von der jeweiligen Einrichtung ab.
- **Lokal gespeichert:** Bewertungen, eigene Symbole, Filter und Archiv bleiben auf dem Gerät. Bei „Status unklar“ nach einer Änderung zuerst im Portal prüfen, bevor erneut gebucht wird.
- **Umbenennung:** Mensaplan heißt jetzt **Mahlzeit**; bei regulären Updates bleiben Konten und Einstellungen erhalten.

## Entwicklung

Mit JDK 17/21, Android SDK Platform 35, Build Tools 35.0.0 und gesetztem `ANDROID_HOME`:

```sh
./gradlew testDebugUnitTest checkFdroidMetadata assembleDebug
```

Details zu Gerätetests und reproduzierbaren Builds stehen in [BUILD.md](BUILD.md).

## Gerichtssymbole verbessern

Die App wählt das Bild lokal anhand des Menütitels und zeigt im Auswahl-Dialog passende Vorschläge sowie eine Suche über alle Motive. Ein selbst gewähltes Symbol hat Vorrang und lässt sich auf Wunsch auch für ähnliche Beilagen-Varianten desselben Hauptgerichts merken. Mit „Automatisch“ aktivierst du wieder die Erkennung.

Für regionale Namen gibt es [Testbeispiele](src/test/resources/regional-dishes.tsv). Ergänze pro Zeile den Symbolschlüssel aus [Dish.kt](src/main/java/org/mensaplan/app/Dish.kt), einen Tabulator und einen anonymisierten Menütitel. Prüfe bei neuen Regeln auch eine andere Beilage und einen ähnlich benannten Gegenfall. Die Beispiele laufen mit `./gradlew testDebugUnitTest`.

## Lizenz

Quellcode, Menüillustrationen und App-Symbol stehen unter [GPL-3.0-or-later](LICENSE), ohne Gewährleistung. Externe Komponenten sind in [NOTICE.md](NOTICE.md) aufgeführt.
