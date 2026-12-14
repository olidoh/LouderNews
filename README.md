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
  (1–8 kHz) an. Hilft oft mehr als reine Lautstärke.
- Benachrichtigung zeigt, welche App gerade wie stark verstärkt wird, und hat
  einen „Ausschalten“-Knopf.

Tipp: Erst die normale Lautstärke ganz hochdrehen, dann mit LouderNews nachhelfen.
+6 dB klingt etwa doppelt so laut; ab ~+10 dB kann ein kleiner Lautsprecher
verzerren. Mit Kopfhörern vorsichtig sein.

## Wie es funktioniert (und Grenzen)

Android erlaubt normalen Apps **nicht**, den Ton einer *anderen* App direkt zu
verändern. LouderNews verwendet deshalb einen Umweg:

- Die Effekte (`LoudnessEnhancer` + `DynamicsProcessing` mit Limiter) hängen an
  der **globalen Audioausgabe** (Session 0). Das nutzen auch bekannte
  Equalizer-Apps; Google hat es als „veraltet“ markiert, es funktioniert aber
  auf den meisten Geräten noch. Zeigt die App „Problem: …“, unterstützt das
  Gerät es nicht.
- „Pro App“ heißt: LouderNews erkennt (über den Nutzungszugriff), welche App im
  Vordergrund ist, und stellt sekundenschnell die passende Verstärkung ein.
  Wechselt man zum Startbildschirm, bleibt die Einstellung der letzten App aktiv
  (damit z. B. ein Podcast im Hintergrund laut bleibt).
- Laufen zwei Apps gleichzeitig mit Ton, gilt die Einstellung der App im
  Vordergrund für beide.
- Telefonate und Sprachnachrichten über die Hörmuschel laufen teils über einen
  anderen Audioweg und werden je nach Gerät nicht verstärkt.

## Bauen und signieren

Jeder Push auf `main` baut per GitHub Actions Debug- und Release-APK.
Die Release-APK wird signiert, wenn die Repository-Secrets `KEYSTORE_BASE64`,
`KEYSTORE_PASSWORD`, `KEY_ALIAS` und `KEY_PASSWORD` gesetzt sind (wie bei den
anderen Apps). Lokal: `keystore.properties` neben `settings.gradle.kts` anlegen,
der Schlüssel liegt in `HiDrive\Sync\Schluessel\loudernews` (nie im Repo).
