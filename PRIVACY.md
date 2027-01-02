# Datenschutzerklärung für Mahlzeit

Mahlzeit ist eine unabhängige, inoffizielle App für meinIBS. Bitte sende keine Zugangsdaten oder persönlichen Angaben aus dem Portal.

Mahlzeit bietet keine Kontoerstellung an. Für die Verwaltung oder Löschung deines externen Kontos wende dich an deine Einrichtung oder den Portalbetreiber. Der Entwickler der App betreibt keinen eigenen Kontoserver.

## Offline-Demo

Die Demo benötigt keine Anmeldung und sendet keine Daten an meinIBS. Mia und Ben sind erfundene Beispiele. Ihre Pläne, Buchungen, Preise, Guthaben und Archive sowie die Widget-Vorschau, Favoriten, Symbole, Filter, Demo-PIN, Berechtigungen und das Demo-Design bleiben im Arbeitsspeicher. Zurücksetzen oder Beenden verwirft diese Änderungen. Die App merkt sich lokal, welche Anleitungen du geschlossen hast, auch die der Demo.

Der simulierte Archivimport ergänzt nur das gewählte Demokonto. Die Demo ändert weder den echten Schülermodus noch echte Konten oder Widgets. Ein aktiver Schülermodus in dieser Installation beschränkt auch die Demo.

## Was an meinIBS geht

Zur Anmeldung sendet Mahlzeit deinen Benutzernamen und dein Passwort über eine verschlüsselte HTTPS-Verbindung direkt an meinIBS (meinibs.de). Wie bei jedem Internetzugriff sieht der Dienst auch die IP-Adresse der Verbindung. Die App ermittelt daraus keinen Standort.

Danach weist sich die App mit einem Sitzungstoken aus. Zum Laden von Plänen und beim Archivimport fragt sie Jahr und Kalenderwoche ab. Bei einer Bestellung, Umbuchung oder Stornierung sendet sie die Aktion, das Datum und die Menülinie. Standardmäßig bestätigst du das vorher. Ohne Sicherheitsabfrage genügt ein Tipp auf die jeweilige Aktion. Sie prüft den Plan vor und nach der Änderung. Eine Bestellung kann Geld kosten. Die App wiederholt Bestellaktionen nicht automatisch.

meinIBS liefert unter anderem den Vornamen, Menüs, Preise, Hinweise, Bestellstatus und Guthaben. Mahlzeit zeigt dir diese Daten an. Du kannst in der App kein Geld aufladen oder überweisen. Die App sendet keine Guthabenbeträge oder Zahlungsdaten an meinIBS. Für die Verarbeitung und Aufbewahrung im Portal gelten die Bedingungen deiner Einrichtung und von meinIBS.

Mahlzeit nutzt keinen Vermittlungsserver, verkauft keine Daten und enthält keine Werbung, Analyse- oder Absturzmeldedienste. Sie greift weder auf Kontakte noch auf den Standort zu.

## Was auf deinem Gerät bleibt

Sitzungstoken und der vom Portal übermittelte Vorname bleiben im Arbeitsspeicher. Nur mit „Angemeldet bleiben“ speichert die App Benutzername und Passwort mit AES-GCM verschlüsselt. Der Schlüssel liegt im Android Keystore. Beim Laden von Plänen kann die App die Zugangsdaten erneut an meinIBS senden, auch beim App-Start oder Kontowechsel. Aktiviere das nur auf deinem eigenen Gerät.

Bei vorübergehenden Störungen bleiben die gespeicherten Zugangsdaten erhalten. Lehnt meinIBS die automatische Anmeldung wegen ungültiger Zugangsdaten ab, entfernt die App sie für dieses Konto.

Mahlzeit speichert Wochenpläne mit Menüangaben, Hinweisen, Preisen, Guthaben, Bestellstatus und Abrufzeit im privaten App-Speicher. Das gilt auch ohne „Angemeldet bleiben“. Bei unvollständigen Antworten behält sie für übernommene Tage die bisherige Abrufzeit und kennzeichnet ungeklärte Änderungen. Der zuletzt gespeicherte Plan kann nach dem Schließen offline sichtbar bleiben.

Auch Importfortschritt, Wochentage, Filter, lokale Anzeigenamen, Bewertungen, Symbole, Preisansicht und die Sicherheitsabfrage im Elternmodus werden pro Konto gespeichert. Dafür verwendet die App einen Hashwert der Anmeldekennung. Diese Einstellungen und Pläne sind von der App nicht zusätzlich verschlüsselt. Sie bleiben ohne feste Frist gespeichert, bis sie ersetzt oder gelöscht werden. Die App schließt ihre Einstellungen und Pläne von Android-Backups aus.

Hell, Dunkel oder Systemstandard gelten für alle Konten einer Installation. Die App speichert die Farbe und Form pro Konto und gibt die Kombination beim Abmelden wieder frei.

## Widgets auf dem Startbildschirm

Wenn du ein Widget einrichtest, übergibt Mahlzeit deiner Startbildschirm-App (Launcher) auch bei Aktualisierungen die Anzeige mit Gerichten, Symbolen und Bestellstatus. Dazu kommt dein selbst gewählter Anzeigename, sonst der App-Name oder bei mehreren Konten ein Kürzel aus dem Hashwert. Wer den Startbildschirm sieht, kann diese Angaben lesen.

Das Widget zeigt keine Preise, Guthaben oder freien Portalhinweise. Im Schülermodus bleiben andere Konten ausgeblendet. Das Widget selbst liest nur gespeicherte Daten. Wenn du es antippst, kann die geöffnete App den Plan von meinIBS laden.

Mahlzeit speichert die Zuordnung zwischen Widget und Kontohash lokal. Beim Abmelden wird das Konto für Widgets inaktiv. Die Zuordnung kann bei erneuter Anmeldung wieder greifen. Entferne das Widget oder ordne es neu zu, um die bisherige Zuordnung zu löschen.

Für ein Beispielwidget speichert die App nur die Auswahl Mia oder Ben zur Widget-ID. Es zeigt feste Beispieldaten, auch nach dem Ende der Demo. Änderungen aus der laufenden Demo werden nicht übernommen.

## Kinder und Schülermodus

Richte die App mit deinem Kind ein. Wer Zugriff auf das entsperrte Gerät hat, kann angemeldete Konten nutzen. Ohne Schülermodus sind verbindliche Änderungen möglich. Im Schülermodus sind Neubestellungen, Umbuchungen und Stornos zunächst gesperrt. Du kannst sie einzeln erlauben und für die erlaubten Aktionen die Sicherheitsabfrage im Schülermodus geräteweit ausschalten. Anfangs sind Favoriten, Symbole und Erscheinungsbild freigegeben.

Preise und Guthaben sind im Schülermodus zunächst verborgen und lassen sich getrennt freigeben. Ausblenden entfernt die Beträge nicht aus dem gespeicherten Plan. Die App zeigt nur Preise an, die meinIBS für das jeweilige Gericht liefert. Ein Hinweis auf geänderte Menüpreise nach einer bestätigten Buchung erscheint nur bei eingeblendeten Preisen.

Im Schülermodus verwenden Wochenplan, Vorlesefunktion und Buchungsdialog den gewählten Anzeigenamen, den Vornamen oder ein Kürzel aus dem Kontohash. Die App fügt die Anmeldekennung nicht hinzu. Wähle einen eindeutigen Anzeigenamen ohne persönliche Angaben.

Die fünfstellige PIN schützt das Kontomenü. Beim Verlassen der App sperrt es sich im Schülermodus wieder. Die App verschlüsselt die PIN separat mit AES-GCM und einem Schlüssel im Android Keystore. PIN, Modus und Freigaben bleiben beim Abmelden erhalten und werden nicht an meinIBS gesendet. Die Freigaben gelten für alle Konten dieser Installation und bleiben bei einer PIN-Änderung erhalten.

Bei falschen PIN-Eingaben speichert die App die Anzahl der Fehlversuche, das Ende der Wartezeit und die Android-Startnummer lokal. Die Wartezeit läuft unabhängig von der Uhrzeit. Nach einem Neustart schätzt die App die Restzeit einmal anhand der Systemzeit und begrenzt sie auf die jeweilige Sperrdauer. Eine richtige PIN setzt Fehlversuche und Wartezeit zurück.

## Löschen

- „Automatische Anmeldung deaktivieren“ entfernt die gespeicherten Zugangsdaten des Kontos. Die aktuelle Sitzung bleibt aktiv.
- „Aktives Konto abmelden“ beendet die lokale Sitzung und entfernt die gespeicherten Anmeldedaten. Wähle zusätzlich „Auch Pläne und Bewertungen dieses Kontos löschen“, um Plan, Archiv und lokale Kontoeinstellungen zu entfernen.
- „Alle Konten abmelden“ beendet alle lokalen Sitzungen und entfernt die gespeicherten Anmeldedaten. Lokale Archive bleiben erhalten.
- Über die Android-App-Einstellungen kannst du den gesamten lokalen Speicher der jeweiligen Installation löschen, auch PIN und Widget-Zuordnungen.

Beim Abmelden speichert Mahlzeit vorübergehend den Kontohash oder eine Markierung für alle Konten. Damit bleiben abgemeldete Pläne und Widgets auch dann gesperrt, wenn das Speichern der Kontoauswahl fehlschlägt. Beim nächsten Start oder Anmelden versucht die App erneut, die lokale Abmeldung abzuschließen. Danach entfernt sie die Markierung.

Keine dieser Aktionen storniert eine Bestellung oder löscht Daten beim Portal. Teile bei Fehlermeldungen keine Anmeldedaten, Portalantworten oder Screenshots mit persönlichen Angaben.
