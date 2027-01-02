# Zu Mahlzeit beitragen

Issues, code comments and pull requests are welcome in English or German. Please [report security vulnerabilities privately](SECURITY.md).

## Pull Requests

1. Erstelle auf GitHub einen Fork und lege für deine Änderung einen Branch ausgehend von `main` an. Größere Vorschläge kannst du vorab in einem öffentlichen Issue besprechen. Sicherheitslücken meldest du vertraulich. [Öffentliche Issues](https://github.com/MadEyez/Mahlzeit/issues) · [Vertraulicher Meldeweg](SECURITY.md)
2. Halte die Änderung auf das konkrete Anliegen beschränkt. Wenn sich die Bedienung ändert, aktualisiere die betroffenen Anleitungen. Führe die passenden Tests und Android Lint aus. [Bauanleitung und Testbefehle](BUILD.md)
3. Öffne einen Pull Request gegen `MadEyez/Mahlzeit:main`. Beschreibe das Ziel, bei Fehlerkorrekturen die Schritte zum Nachvollziehen und bei sichtbaren Änderungen das neue Verhalten. Nenne die ausgeführten Prüfungen und deren Ergebnisse. Verlinke ein zugehöriges Issue, falls vorhanden.
4. Die GitHub-CI prüft den Pull Request. Sieh dir fehlgeschlagene Prüfungen an und ergänze Korrekturen im selben Branch. Die Projektpflege prüft die Änderung vor dem Zusammenführen.

## Tests

Ergänze für wesentliche neue Funktionen automatisierte Tests. Bei einer Fehlerkorrektur füge nach Möglichkeit einen Regressionstest hinzu, der den Fehler vor der Korrektur zeigt. Nutze JVM-Tests für Logik und Parser. Verwende Gerätetests, wenn die Prüfung Android-Speicher, Widgets oder die Oberfläche benötigt. [Beispiel mit JVM- und Android-Regressionstests](https://github.com/MadEyez/Mahlzeit/commit/9bcddd2a2e7dfe461130c95f6345f5da8aa3fc0d)

Führe bei Änderungen an Anmeldung, Schülermodus, Widgets oder Buchungen die betroffenen Gerätetests auf einem separaten, leeren AOSP-Emulator aus. Verwende die Offline-Demo, synthetische Konten und nachgebildete Portalantworten. Für JVM-Tests der Portal-Schnittstelle steht MockWebServer bereit. Lass echte Kontodaten und Schlüssel aus Tests, Logs und Screenshots weg.

## Lizenz

Deine Beiträge zu Mahlzeit stehen unter der Projektlizenz [GPL-3.0-or-later](LICENSE). Verwende fremden Code oder andere fremde Inhalte nur, wenn du sie unter einer kompatiblen Lizenz beitragen darfst. Gib Quelle und Lizenz im Pull Request an und erhalte die vorhandenen Lizenzhinweise. [Hinweise zu externen Komponenten](NOTICE.md)
