# Datenschutzerklärung für LouderNews

Stand: 17. Dezember 2026

LouderNews ist eine Android-App, die die Lautstärke anderer Apps über das normale
Maximum hinaus anhebt und Sprache verständlicher macht. Diese Erklärung beschreibt,
welche Daten die App verarbeitet.

## Kurz gesagt

- LouderNews **erhebt keine personenbezogenen Daten** und **gibt keine Daten an Dritte weiter**.
- Die App hat **keine Internet-Berechtigung** und kann daher keine Daten senden.
- Es gibt **kein Konto**, keine Werbung, keine Analyse- oder Tracking-Dienste.
- Alles, was die App verarbeitet, bleibt **auf deinem Gerät**.

## Was auf dem Gerät gespeichert wird

Die App speichert nur ihre eigenen Einstellungen im privaten App-Speicher:

- ob der Verstärker eingeschaltet ist,
- die Standard-Verstärkung für alle Apps,
- pro App die gewählte Verstärkung und ob „Sprache deutlicher“ aktiv ist
  (dazu wird der Paketname der jeweiligen App gespeichert).

Diese Daten verlassen das Gerät nicht durch LouderNews. Wenn du die
Android-Datensicherung deines Geräts (z. B. Google-Backup) nutzt, kann Android diese
Einstellungen zusammen mit deinen übrigen App-Daten sichern. Das steuerst du in den
Android-Einstellungen; LouderNews selbst hat darauf keinen Zugriff.

Beim Deinstallieren der App werden alle Einstellungen gelöscht. Du kannst sie
auch jederzeit über *Einstellungen › Apps › LouderNews › Speicher › Daten löschen*
entfernen.

## Berechtigungen und wofür sie dienen

| Berechtigung | Zweck |
|---|---|
| **Nutzungszugriff** (`PACKAGE_USAGE_STATS`) | Erkennt, welche App gerade im Vordergrund ist, damit deren eigene Verstärkung gilt. Ausgewertet wird nur der Paketname der aktuellen App, sofort und ohne Speicherung eines Verlaufs. |
| **DUMP** (einmalig per ADB oder über die App Shizuku freigegeben) | Liest aus dem System-Audiodienst, welche App gerade über welche Audio-Sitzung Ton abspielt, damit genau diese Sitzung verstärkt werden kann. Es werden nur Sitzungsnummer und App-Zuordnung genutzt; die kurzlebige Zwischendatei liegt im privaten Cache der App und wird bei jedem Durchlauf überschrieben. Der Inhalt der Wiedergabe (Ton, Titel o. Ä.) wird nicht gelesen oder aufgezeichnet. |
| **Shizuku** (optional) | Nur zum Freischalten der DUMP-Berechtigung ohne PC. Es werden darüber keine Daten übertragen. |
| **Liste installierter Apps** | Zeigt startbare Apps an, damit du pro App eine Verstärkung einstellen kannst. Die Liste wird nur auf dem Gerät angezeigt. |
| **Audio-Einstellungen ändern** (`MODIFY_AUDIO_SETTINGS`) | Wendet Verstärkung und Sprachfilter auf die Audio-Sitzungen an. |
| **Vordergrunddienst** und **Benachrichtigungen** | Hält die Verstärkung im Hintergrund aktiv und zeigt in einer dauerhaften Benachrichtigung, welche App gerade wie stark verstärkt wird (mit Ausschalt-Knopf). |
| **Start nach dem Hochfahren** | Schaltet den Verstärker nach einem Neustart wieder ein, wenn er vorher aktiv war. |

LouderNews nimmt keinen Ton auf und nutzt kein Mikrofon.

## Links zu anderen Diensten

In der App-Liste kann ein Tipp eine App im Google Play Store öffnen. Dabei gelten
die Datenschutzbestimmungen von Google; LouderNews überträgt dabei selbst nichts.

## Änderungen

Ändert sich etwas an der Datenverarbeitung (z. B. durch neue Funktionen), wird diese
Erklärung angepasst. Die jeweils aktuelle Fassung steht unter dieser Adresse.

## Kontakt

Fragen zum Datenschutz kannst du über die
[Issues dieses Projekts auf GitHub](https://github.com/olidoh/loudernews/issues) stellen.
