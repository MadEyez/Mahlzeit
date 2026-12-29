# Mahlzeit

[![Android CI](https://img.shields.io/github/actions/workflow/status/MadEyez/mensaplan-android/ci.yml?branch=main&event=push&label=Android%20CI)](https://github.com/MadEyez/mensaplan-android/actions/workflows/ci.yml)
[![GitHub Release](https://img.shields.io/github/v/release/MadEyez/mensaplan-android?label=GitHub)](https://github.com/MadEyez/mensaplan-android/releases/latest)
[![F-Droid](https://img.shields.io/f-droid/v/org.mensaplan.app?label=F-Droid)](https://f-droid.org/packages/org.mensaplan.app/)
[![Lizenz](https://img.shields.io/github/license/MadEyez/mensaplan-android?label=Lizenz)](LICENSE)

**Wochenplan, Bestellungen und Guthaben für meinIBS auf Android** (ab Android 8.0). Mahlzeit ist eine inoffizielle Open-Source-App. Sie wird unabhängig vom Betreiber von meinIBS entwickelt und verbindet sich direkt über HTTPS mit dem Portal. Es gibt keinen eigenen Server, keine Werbung und keine Tracker.

**Ohne Konto ausprobieren** – Tippe über den Anmeldefeldern auf „Offline-Demo ansehen“. Bestellungen für Mia und Ben sind simuliert und kostenlos.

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
- **Offline-Demo & Anleitung** – Mia und Ben haben eigene Buchungen, Preise, Guthaben, Favoriten, Symbole und Filter. Bestelle, buche um oder storniere in zwei Beispielwochen. Nach der Bestätigung ändert sich das fiktive Guthaben um den Preis oder die Differenz. Zwei Archivwochen sind nur zum Ansehen da. Beide Widget-Vorschauen laufen in der App. Die Demo legt keine echten Widgets an und verändert keine bestehenden.
- **Schülermodus ausprobieren** – Die Demo-PIN und ihre Rechte gelten nur für Mia und Ben. Ein aktiver Schülermodus auf dem Gerät hat Vorrang. Beim Zurücksetzen oder Beenden der Demo werden auch PIN, Rechte und Demo-Design verworfen. Ein zuvor gespeicherter Offline-Plan ist über „Zurück zum Plan“ wieder erreichbar.

## Hinweise

- **Unabhängiger Client** – Mahlzeit verwendet die interne Schnittstelle von meinIBS. Der Funktionsumfang hängt von deiner Einrichtung ab. Änderungen am Portal können die App beeinträchtigen.
- **Bilder und Menükennzeichen** – Mahlzeit entstand anhand einer einzelnen Mensa. Bei regionalen Gerichtsnamen kann die Bildauswahl danebenliegen. Je nach Einrichtung können Kürzel für Fisch, Fleisch oder vegetarische Gerichte anders verwendet werden. Die App wertet nur erkannte Kürzel im Menütitel als Kennzeichen aus. Ein fehlendes Symbol schließt keine Zutat aus. Prüfe Zutaten und Allergene im Original bei meinIBS und frage bei Unklarheiten deine Mensa.
- **Lokal gespeichert:** Bewertungen, eigene Symbole, Filter und Archiv bleiben auf dem Gerät. Bei „Status unklar“ nach einer Änderung zuerst im Portal prüfen, bevor erneut gebucht wird.
- **Umbenennung:** Mensaplan heißt jetzt **Mahlzeit**; bei regulären Updates bleiben Konten und Einstellungen erhalten.

## Entwicklung

Mit JDK 17/21, Android SDK Platform 37.0, Build Tools 36.0.0 und gesetztem `ANDROID_HOME`:

```sh
./gradlew testDebugUnitTest checkFdroidMetadata assembleDebug
```

Details zu Gerätetests und reproduzierbaren Builds stehen in [BUILD.md](BUILD.md).

## Gerichtssymbole verbessern

Die App wählt das Bild lokal anhand des Menütitels und zeigt im Auswahl-Dialog passende Vorschläge sowie eine Suche über alle Motive. Ein selbst gewähltes Symbol hat Vorrang und lässt sich auf Wunsch auch für ähnliche Beilagen-Varianten desselben Hauptgerichts merken. Mit „Automatisch“ aktivierst du wieder die Erkennung.

Für regionale Namen gibt es [Testbeispiele](src/test/resources/regional-dishes.tsv). Ergänze pro Zeile den Symbolschlüssel aus [Dish.kt](src/main/java/org/mensaplan/app/Dish.kt), einen Tabulator und einen anonymisierten Menütitel. Prüfe bei neuen Regeln auch eine andere Beilage und einen ähnlich benannten Gegenfall. Die Beispiele laufen mit `./gradlew testDebugUnitTest`.

## Lizenz

Quellcode, Menüillustrationen und App-Symbol stehen unter [GPL-3.0-or-later](LICENSE), ohne Gewährleistung. Externe Komponenten sind in [NOTICE.md](NOTICE.md) aufgeführt.
