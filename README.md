# Bauchgefühl

Android-Prototyp für ein Ernährungs- und Beschwerdetagebuch. Ab Android 9 mit aktuellem Android System WebView. Die Bedienoberfläche ist auf Deutsch.

**Sicherheitshinweis** Version 0.3.0 wurde nach einer Meldung von Google Play Protect zurückgezogen. Die Ursache ist noch ungeklärt. Die Testversion 0.3.1 enthält keinen APK-Installer mehr. Play Protect aktiviert lassen und bei einer Warnung die Installation abbrechen.

## Updates

Die App prüft beim Start das neueste reguläre Release über die GitHub-API. Dadurch erhält GitHub Verbindungsdaten wie die IP-Adresse. Das Tagebuch bleibt lokal. In den Einstellungen lässt sich die Suche manuell starten. Die App kann die Versionshinweise im Browser öffnen. Sie lädt keine Installationspakete herunter und fordert keine Installation an.

## Ausprobieren

1. Vor dem Test ein verschlüsseltes Backup anlegen und die vorhandene App nicht deinstallieren. Die signierte Vorschau-APK auf dem Android-Gerät öffnen.
2. Im Tagebuch den Tag wählen. Über „Mahlzeit“ die Systemkamera starten, ein Foto auswählen oder Zutaten durch Kommas getrennt eingeben. Die Uhrzeit ist änderbar.
3. Optional unter „Einstellungen“ OpenAI, Gemini oder Claude wählen, den API-Schlüssel eintragen und „Modelle laden“ antippen. Gespeicherte Schlüssel werden beim Öffnen der Einstellungen für die Modellabfrage verwendet. Die API-Liste ist keine Garantie für Bildunterstützung oder Kontingent. Alternativ die Modell-ID von Hand eintragen. Das Modell muss Bilder unterstützen. Eine Chat-Mitgliedschaft ersetzt den API-Zugang nicht.
4. „Foto mit … analysieren“ sendet das Foto, den Gerichtsnamen, die Zutaten, Antworten und den Kommentar sofort an den gewählten Anbieter. Über „Refine“ Fragen beantworten und Korrekturen senden. Bei Erfolg werden die Zutaten sofort aktualisiert. Bestehende Einträge werden dabei inklusive weiterer Änderungen gespeichert. Neue Mahlzeiten bleiben bis zum Speichern ein Entwurf. Bei Überlastung (503 oder 529) versucht die App es bis zu zweimal erneut.
5. Über „Beschwerde“ Art, Stärke von 1 bis 10, Beginn, optionale Dauer in Stunden und Minuten und Notizen speichern. Über die Monatsansicht im Kalender findest du Tage mit Beschwerden. Nach dem Speichern kannst du Mahlzeiten mit weniger als zwei Zutaten aus den vorherigen 24 Stunden konkretisieren. „Zutaten vollständig“ beendet den Hinweis.
6. Unter „Muster“ eine Beschwerde und das Zeitfenster auswählen. Eigene oder von der KI vorgeschlagene Verdachtsfälle lassen sich bearbeiten und speichern. Die KI erhält nach Freigabe nur Zeit, Gericht, Zutaten, Beschwerdeart, Dauer und Stärke aus dem gewählten Zeitraum.
7. „CSV speichern“ exportiert alle Einträge mit UTF-8-BOM und Semikolon. Die ID verbindet mehrere Zutaten derselben Mahlzeit. Für die Anzahl von Mahlzeiten eindeutige IDs zählen. Zeitangaben enthalten UTC und ursprüngliche Ortszeit. Die unverschlüsselte CSV enthält sensible Freitexte. Einen vertrauenswürdigen Speicherort wählen.

## Rezepte und persönliche Vorschläge

Unter „Rezepte“ oder aus einer Mahlzeit heraus ein Rezept anlegen. Über das Auswahlfeld „Rezept“ lassen sich Gericht und Zutaten direkt in die Mahlzeit übernehmen. Änderungen der übernommenen Zutaten gelten nur für diesen Eintrag. „Ohne Rezept“ löst die Verknüpfung und behält die Zutaten bei.

Bei der Fotoanalyse gleicht die App den erkannten Gerichtsnamen, alternative Bezeichnungen und Zutaten lokal mit den Rezepten ab. Die Rezeptdatenbank wird dafür nicht an den KI-Anbieter übertragen. Bereits ausgewählte Zutaten sind Teil der Fotoanfrage. Bei Gleichstand wird kein Rezept automatisch ausgewählt. Ab 0.3.3 sind auch bestehende Rezepte standardmäßig für den Abgleich aktiviert. Die Option lässt sich pro Rezept abschalten.

Eine manuelle Rezeptwahl hat Vorrang vor der automatischen Fotozuordnung. „Refine“ schreibt Korrekturen direkt in die Mahlzeit, ohne die ursprüngliche Rezeptvorlage zu ändern.

Die App vergleicht den erkannten Gerichtsnamen und die erkannte Zutatenliste lokal mit früheren Mahlzeiten. Bei mindestens zwei gleichen gespeicherten Varianten und mehr als 50 Prozent der passenden Einträge schlägt sie die häufigste Zutatenliste vor. Das ist keine visuelle Ähnlichkeitssuche. Automatisch zugeordnete Rezepte haben Vorrang. Den Abgleich mit der Historie kannst du in den Einstellungen deaktivieren.

## Backup und Wiederherstellung

In „Einstellungen“ ein Backup erstellen, ein eigenes Passwort mit mindestens 12 Zeichen zweimal eingeben und einen Speicherort außerhalb des App-Speichers wählen. Für einen Gerätewechsel die Datei mit der Endung `.bgbackup` auf das Zielgerät übertragen. Passwort getrennt aufbewahren. Ohne Passwort gibt es keine Wiederherstellung.

„Backup wiederherstellen“ prüft Passwort, Datenstruktur und Fotos vor der Bestätigung. Beim Bestätigen werden Tagebuch, Fotos, Rezepte und Einstellungen vollständig ersetzt. Vorher ggf. eine Sicherung des Zielgeräts erstellen. Vorhandene API-Schlüssel bleiben auf dem Gerät. Auf einem neuen Gerät die Schlüssel neu hinterlegen.

Format BG01 mit 32 Byte Zufallssalz pro Archiv, PBKDF2-HMAC-SHA256 mit 600.000 Iterationen und AES-256-GCM je Datensatz. Maximal 16 MiB pro Datensatz (Tagebuch oder einzelne Fotokopie). Für den Import muss Platz für die neuen Fotos neben den vorhandenen verfügbar sein.

## Grenzen

Die Auswertung zählt Mahlzeiten mit mindestens einer nachfolgenden Beschwerde im gewählten Zeitraum. Beispiel für 6 Stunden ab 12 Uhr ist nach 12 Uhr bis einschließlich 18 Uhr. Unvollständige Zeitfenster und reine Fotoeinträge ohne Zutaten werden ausgelassen. Die Vergleichsgruppe umfasst Mahlzeiten ohne die jeweilige Zutat. Fehlende Einträge, unterschiedliche Schreibweisen, überlappende Zeitfenster und gemeinsam gegessene Zutaten können Ergebnisse verfälschen. Keine Diagnose. KI-Ergebnisse können falsch sein.

## Datenschutz und Betrieb

- Die lokale WebView lädt gebündelte Dateien. KI-Anfragen gehen direkt an feste HTTPS-Endpunkte ohne Weiterleitungen. Die Modellabfrage enthält den Schlüssel und keine Tagebuchdaten. Die Updateprüfung verwendet separate Verbindungen zu GitHub.
- Einträge in einer atomar aktualisierten JSON-Datei, Fotos und benutzereigene Schlüssel separat. AES-GCM mit Android Keystore im privaten Speicher der App. Die App hat keine eigene PIN. Wer das entsperrte Gerät bedienen kann, kann die Daten lesen und Schlüssel verwenden.
- Pro Mahlzeit eine neu kodierte JPEG-Kopie mit maximal 1800 Pixeln Kantenlänge. Ausgewählte Originale bleiben am ursprünglichen Speicherort. Neue Aufnahmen werden im App-Cache zwischengespeichert und die temporäre Datei nach dem Import entfernt. Bilder können selbst identifizierende Details enthalten.
- Deinstallation oder Löschen der App-Daten entfernt das Tagebuch. Keine Wiederherstellung aus CSV. Vor Deinstallation oder Gerätewechsel ein verschlüsseltes Backup anlegen.
- Die Vorschau ist lokal mit dem Android-Entwicklungsschlüssel signiert. Für Updates denselben Schlüssel und dieselbe Paket-ID verwenden. Keine Vorschau im Store veröffentlichen.
- Vor einem Store-Release insbesondere Schlüsselverwaltung, Kostenlimits, Datenschutz, medizinische Zweckbestimmung, Release-Signatur und Migration prüfen. Keinen gemeinsamen Anbieterschlüssel in die App aufnehmen. Für einen eigenen Dienst serverseitige Schlüsselverwaltung und Authentifizierung einplanen.

## Entwicklung

Projektordner in Android Studio öffnen. Android SDK 36, Build Tools 36.0.0 und JDK von Android Studio verwenden. Der Wrapper lädt Gradle 9.6.0. Tests benötigen Node.js 22.

```powershell
.\gradlew.bat assemblePreview
node --test tests/logic.test.js
javac -encoding UTF-8 -d build/archive-test src/main/java/app/bauchgefuehl/diary/Archive.java tests/ArchiveTest.java src/main/java/app/bauchgefuehl/diary/Version.java tests/VersionTest.java
java -cp build/archive-test app.bauchgefuehl.diary.VersionTest
java -cp build/archive-test app.bauchgefuehl.diary.ArchiveTest
```

Die APK liegt unter `build/outputs/apk/preview/`. Keine Schlüssel, echten Tagebuchdaten, privaten Bilder, Exporte oder Signaturdateien in Git oder Issues ablegen.

## Schnittstellen

[OpenAI Bildverarbeitung](https://developers.openai.com/api/docs/guides/images-vision) · [Gemini Bilder](https://ai.google.dev/gemini-api/docs/image-understanding) · [Claude Vision](https://platform.claude.com/docs/en/build-with-claude/vision) · [Android Keystore](https://developer.android.com/privacy-and-security/keystore)

