# Datenschutz in Mahlzeit

Mahlzeit ist eine unabhängige, inoffizielle App für meinIBS.

## Offline-Demo

Die Demo benötigt keine Anmeldung und sendet keine Daten an meinIBS. Die Konten Mia und Ben, Beispielpläne, Buchungen, Preise, Guthaben, Archiv, Widget-Vorschau, Favoriten, Symbole, Filter, Demo-PIN, Berechtigungen und das in der Demo gewählte Design bleiben im Arbeitsspeicher. Zurücksetzen oder Beenden verwirft diese Änderungen. Die App merkt sich lokal, welche Anleitungen du geschlossen hast, auch die der Demo.

Der simulierte Archivimport ergänzt nur das gewählte Demokonto. Die Demo ändert weder den echten Schülermodus noch echte Konten oder Widgets. Sie registriert kein Widget-Konto. Ein aktiver Schülermodus auf dem Gerät beschränkt auch die Demo.

## Datenübertragung

Im Echtbetrieb kommuniziert die App über HTTPS direkt mit meinIBS. Zur Anmeldung sendet sie den eingegebenen Benutzernamen und das Passwort. Danach verwendet sie ein Sitzungstoken. Beim Abruf übermittelt sie die Kalenderwoche, bei einer bestätigten Änderung das Datum und die gewählte Menülinie. Der Dienst verarbeitet diese Anfragen nach seinen eigenen Bedingungen.

Es gibt keinen eigenen Vermittlungsserver, keine Werbung, keine Analyse- oder Absturzmeldedienste und keine Kontakt- oder Standortabfragen.

## Auf dem Gerät

Wochenpläne einschließlich Buchungsstatus, Menüangaben, Guthaben und Abrufzeit, Importfortschritt, Filter einschließlich der gewählten Wochentage, lokale Anzeigenamen, Bewertungen und Symbole werden pro Anmeldekennung im privaten App-Speicher abgelegt. Die Zuordnung erfolgt über einen Hash der Kennung. Diese lokalen Einstellungen und Pläne sind nicht zusätzlich von der App verschlüsselt. Der zuletzt gespeicherte Plan kann auch nach Prozessende offline sichtbar sein.

Sitzungstoken und der vom Portal übermittelte Vorname bleiben im Arbeitsspeicher. Nur wenn du „Angemeldet bleiben“ aktivierst, speichert die App Benutzername und Passwort mit AES-GCM verschlüsselt. Der Schlüssel liegt im Android Keystore. So kann die App die Sitzung beim Laden von Daten erneuern. Bestellaktionen werden nicht automatisch wiederholt. App-Daten sind von Android-Backups ausgeschlossen.

Bei vorübergehenden Störungen bleiben die gespeicherten Zugangsdaten erhalten. Lehnt meinIBS die gespeicherten Zugangsdaten bei der Anmeldung ausdrücklich ab, entfernt die App sie für dieses Konto. Bei unvollständigen Antworten speichert die App im Wochenplan auch den bisherigen Abrufzeitpunkt übernommener Tage und kennzeichnet ungeklärte Änderungen.

Für die Kontoauswahl der Widgets speichert die App lokale Kontokennungen als Hash und die Zuordnung zum jeweiligen Widget. Beim Entfernen eines Widgets wird seine Zuordnung gelöscht. Wer den Startbildschirm sieht, kann den Anzeigenamen, Gerichte, Symbole und den Bestellstatus lesen. Die App übergibt die Anzeige an den Android-Launcher. Das Widget selbst stellt keine Verbindung zu meinIBS her. Es zeigt keine Preise, Guthaben oder freien Portalhinweise. Im Schülermodus bleiben andere Konten ausgeblendet.

Für ein Beispielwidget speichert die App nur die Auswahl Mia oder Ben zur Widget-ID. Es zeigt feste Beispieldaten, auch nach dem Ende der Demo. Änderungen aus der laufenden Demo werden nicht übernommen.

Außerhalb der Demo gilt die Auswahl von Hell, Dunkel oder Systemstandard für alle Konten auf dem Gerät. Die App speichert die automatisch zugewiesene oder selbst gewählte Farbe und Form lokal unter dem Hash der Kontokennung. Beim Abmelden gibt sie die Kombination wieder frei.

Wenn der Schülermodus aktiv ist, sperrt sich das Kontomenü beim Verlassen der App wieder. Die App speichert die Anzahl falscher PIN-Eingaben und das Ende der Wartezeit sowie die Android-Startnummer lokal. Die Wartezeit läuft unabhängig von der Uhrzeit. Nach einem Geräteneustart wird die verbleibende Zeit einmal anhand der Systemzeit geschätzt und auf die jeweilige Sperrdauer begrenzt. Eine richtige PIN setzt beides zurück. Die PIN für den Schülermodus wird separat mit AES-GCM und einem Schlüssel im Android Keystore verschlüsselt. PIN, Modus und lokale Freigaben bleiben beim Abmelden erhalten und werden nicht an meinIBS gesendet. Die Freigaben gelten für alle Konten auf dem Gerät und bleiben bei einer PIN-Änderung erhalten. Die Preisansicht im Elternmodus wird pro Konto gespeichert. Angezeigt werden nur die von meinIBS für das jeweilige Gericht gelieferten Preise. Im Schülermodus sind Essenspreise und Guthaben zunächst verborgen und lassen sich unabhängig voneinander freigeben. Ausblenden entfernt die Beträge nicht aus dem gespeicherten Wochenplan.

Wer Zugriff auf das entsperrte Gerät hat, kann angemeldete Konten verwenden und im Rahmen der freigegebenen Rechte oder bei ausgeschaltetem Schülermodus verbindliche Änderungen vornehmen. Aktiviere die automatische Anmeldung nur auf deinem persönlichen Gerät.

## Löschen

- „Automatische Anmeldung deaktivieren“ entfernt die gespeicherten Zugangsdaten des Kontos. Die aktuelle Sitzung bleibt aktiv.
- „Aktives Konto abmelden“ beendet die Sitzung und entfernt die gespeicherten Anmeldedaten. Die zusätzliche Löschoption entfernt auch den lokalen Plan, das Archiv und die Einstellungen dieses Kontos.
- „Alle Konten abmelden“ beendet alle Sitzungen und entfernt die gespeicherten Anmeldedaten. Lokale Archive bleiben erhalten.
- Über die Android-App-Einstellungen kannst du den gesamten lokalen Speicher von Mahlzeit löschen.

Keine dieser Aktionen storniert eine Bestellung oder löscht Daten beim Portal. Teile bei Fehlermeldungen keine Anmeldedaten, Portalantworten oder Screenshots mit persönlichen Angaben.
