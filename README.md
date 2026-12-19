# LouderNews – Lautstärke-Booster für Android

Kleine App, die die Lautstärke **über das normale Maximum hinaus** anhebt und
Sprache verständlicher macht. Für jede App lässt sich eine eigene Verstärkung
einstellen (z. B. Nachrichten-App +10 dB, Musik-App gar nicht).

## Installieren

1. APK aus dem letzten Lauf von **Actions → Build APK** (Artefakt `loudernews-apk`)
   oder aus `HiDrive\Sync\Android\loudernews` aufs Handy laden und öffnen.
2. „LouderNews“ öffnen, **Verstärker an** einschalten, Benachrichtigungen erlauben.
3. **Nutzungszugriff erlauben** tippen und „LouderNews“ freigeben
   (nötig für die Einstellung pro App).

## Bedienung

- **Standard für alle Apps**: gilt überall, wo nichts Eigenes eingestellt ist.
- **Einzelne Apps**: Regler ganz links = „wie Standard“, sonst eigene Verstärkung.
- **Sprache deutlicher**: senkt Bass/Brummen ab und hebt den Sprachbereich
  (1–8 kHz) an, pro App einzeln schaltbar. Hilft oft mehr als reine Lautstärke.
- Benachrichtigung zeigt, welche App gerade wie stark verstärkt wird, und hat
  einen „Ausschalten“-Knopf.

Tipp: Erst die normale Lautstärke ganz hochdrehen, dann mit LouderNews nachhelfen.
+6 dB klingt etwa doppelt so laut; ab ~+10 dB kann ein kleiner Lautsprecher
verzerren. Mit Kopfhörern vorsichtig sein.

## Wie es funktioniert (und Grenzen)

Android erlaubt normalen Apps **nicht**, den Ton einer *anderen* App direkt zu
verändern. LouderNews hat deshalb zwei Wege:

**1. Pro-App-Modus (empfohlen, einmalige Freischaltung)**

Ohne PC: Die App [Shizuku](https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api)
installieren, Entwickleroptionen einschalten, Shizuku über „kabelloses Debugging“
starten und in LouderNews auf „Mit Shizuku freischalten“ tippen. Danach kann
Shizuku wieder weg, die Freigabe bleibt.

Mit PC:

```
adb shell pm grant de.olidoh.loudernews android.permission.DUMP
```

Damit darf LouderNews den System-Dump des Audio-Dienstes lesen und findet so die
Audio-Sitzung jeder App, die gerade Ton abspielt (z. B. Signal-Sprachnachrichten).
An diese Sitzung hängt es eigene Effekte (`LoudnessEnhancer` + `DynamicsProcessing`
mit Sprach-EQ und Limiter). So arbeiten auch Wavelet und RootlessJamesDSP.
Die Berechtigung bleibt nach Neustarts und Updates erhalten (nur nach
Deinstallation neu erteilen). Apps, die ihre Sitzung verbergen (z. B. YouTube),
lassen sich so nicht erreichen.

**2. Notlösung ohne ADB**

Effekte auf der globalen Ausgabe (Session 0) und Stärke je nach Vordergrund-App
(braucht „Nutzungszugriff“). Google hat das als veraltet markiert, viele aktuelle
Geräte ignorieren es einfach: dann passiert beim Verschieben der Regler nichts.

## Bauen und signieren

Jeder Push auf `main` baut per GitHub Actions Debug- und Release-APK.
Die Release-APK wird signiert, wenn die Repository-Secrets `KEYSTORE_BASE64`,
`KEYSTORE_PASSWORD`, `KEY_ALIAS` und `KEY_PASSWORD` gesetzt sind (wie bei den
anderen Apps). Lokal: `keystore.properties` neben `settings.gradle.kts` anlegen,
der Schlüssel liegt in `HiDrive\Sync\Schluessel\loudernews` (nie im Repo).
