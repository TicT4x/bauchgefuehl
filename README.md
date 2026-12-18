# Bauchgefühl

Privater Android-Prototyp für ein Ernährungs- und Beschwerdetagebuch. Ab Android 9 mit aktuellem Android System WebView. Die Bedienoberfläche ist auf Deutsch.

## Ausprobieren

1. Die signierte Vorschau-APK auf dem Android-Gerät öffnen. Bei Bedarf die Installation aus der gewählten Quelle einmalig erlauben.
2. Im Tagebuch den Tag wählen. Über „Mahlzeit“ ein Foto aus dem Android-Dateidialog wählen oder Zutaten durch Kommas getrennt eingeben. Die Uhrzeit ist änderbar.
3. Optional unter „Einstellungen“ OpenAI, Gemini oder Claude und die Modell-ID wählen. Einen eigenen API-Schlüssel direkt am Gerät eintragen. Das Modell muss Bilder unterstützen. Eine Chat-Mitgliedschaft ersetzt den API-Zugang nicht.
4. Über „Foto mit … analysieren“ die Vorschau kontrollieren und den Versand bestätigen. Rückfragen beantworten und erneut analysieren oder die Zutaten direkt ändern. Die letzte KI-Erkennung bleibt separat sichtbar. Erneute Analysen ergänzen die Liste. Falsche Zutaten vor dem Speichern entfernen.
5. Über „Beschwerde“ Art, Stärke von 1 bis 10, Zeit und Notizen speichern. Einträge zum Bearbeiten oder Löschen antippen.
6. Unter „Muster“ eine Beschwerde und das Zeitfenster auswählen. Eigene oder von der KI vorgeschlagene Verdachtsfälle lassen sich bearbeiten und speichern. Die KI erhält nach Freigabe nur Zeit, Zutaten, Beschwerdeart und Stärke aus dem gewählten Zeitraum.
7. „CSV speichern“ exportiert alle Einträge mit UTF-8-BOM und Semikolon. Die ID verbindet mehrere Zutaten derselben Mahlzeit. Für die Anzahl von Mahlzeiten eindeutige IDs zählen. Zeitangaben enthalten UTC und ursprüngliche Ortszeit. Die unverschlüsselte CSV enthält sensible Freitexte. Einen vertrauenswürdigen Speicherort wählen.

## Grenzen

Die Auswertung zählt Mahlzeiten mit mindestens einer nachfolgenden Beschwerde im gewählten Zeitraum. Beispiel für 6 Stunden ab 12 Uhr ist nach 12 Uhr bis einschließlich 18 Uhr. Unvollständige Zeitfenster und reine Fotoeinträge ohne Zutaten werden ausgelassen. Die Vergleichsgruppe umfasst Mahlzeiten ohne die jeweilige Zutat. Fehlende Einträge, unterschiedliche Schreibweisen, überlappende Zeitfenster und gemeinsam gegessene Zutaten können Ergebnisse verfälschen. Keine Diagnose. KI-Ergebnisse können falsch sein.

## Datenschutz und Betrieb

- Kein eigener Server, Tracking oder automatischer Upload. Die lokale WebView lädt nur gebündelte Dateien. Die Android-Schicht sendet bestätigte Anfragen an feste HTTPS-Endpunkte ohne Weiterleitungen.
- Einträge in einer atomar aktualisierten JSON-Datei, Fotos und benutzereigene Schlüssel separat. AES-GCM mit Android Keystore im privaten Speicher der App. Die App hat keine eigene PIN. Wer das entsperrte Gerät bedienen kann, kann die Daten lesen und Schlüssel verwenden.
- Pro Mahlzeit eine neu kodierte JPEG-Kopie mit maximal 1800 Pixeln Kantenlänge. Die Originaldatei bleibt am ursprünglichen Speicherort. Bilder können selbst identifizierende Details enthalten.
- Deinstallation oder Löschen der App-Daten entfernt das Tagebuch. Keine Wiederherstellung aus CSV. Vor längerem Einsatz ist ein verschlüsseltes Backup mit Fotos und Import sinnvoll.
- Die Vorschau ist lokal mit dem Android-Entwicklungsschlüssel signiert. Für Updates denselben Schlüssel und dieselbe Paket-ID verwenden. Keine Vorschau im Store veröffentlichen.
- Vor öffentlicher Verteilung insbesondere Schlüsselverwaltung, Kostenlimits, Datenschutz, medizinische Zweckbestimmung, Release-Signatur und Migration prüfen. Keinen gemeinsamen Anbieterschlüssel in die App aufnehmen. Für einen eigenen Dienst serverseitige Schlüsselverwaltung und Authentifizierung einplanen.

## Entwicklung

Projektordner in Android Studio öffnen. Android SDK 36, Build Tools 36.0.0 und JDK von Android Studio verwenden. Der Wrapper lädt Gradle 9.6.0. Tests benötigen Node.js 22.

```powershell
.\gradlew.bat assemblePreview
node --test tests/logic.test.js
```

Die APK liegt unter `build/outputs/apk/preview/`. Keine Schlüssel, echten Tagebuchdaten, privaten Bilder, Exporte oder Signaturdateien in Git oder Issues ablegen.

## Schnittstellen

[OpenAI Bildverarbeitung](https://developers.openai.com/api/docs/guides/images-vision) · [Gemini Bilder](https://ai.google.dev/gemini-api/docs/image-understanding) · [Claude Vision](https://platform.claude.com/docs/en/build-with-claude/vision) · [Android Keystore](https://developer.android.com/privacy-and-security/keystore)

