# LouderNews intern veröffentlichen (Managed Google Play / Intune)

Signierte, nicht debugbare APKs entstehen nur über den GitHub-Workflow
**Release intern (Managed Google Play)** (`.github/workflows/release-intern.yml`).
Er baut, prüft Paketname, Version und Signatur und legt das APK als GitHub-Release
`v<versionName>` ab. Mit `upload=true` lädt er es zusätzlich zu Google Play hoch.
Vorlage ist andrec/easyTDD. Das APK aus „APK bauen“ (build.yml) ist nur zum Testen
und wird von Google Play abgelehnt („APK is marked as debuggable“).

## Einmalige Einrichtung

1. **Signaturschlüssel:** `tools\release-schluessel-erstellen.ps1` im eigenen Terminal ausführen.
   Ergebnis: `HiDrive\Sync\Schluessel\loudernews\loudernews-release.jks` und `keystore.properties`
   (nicht im Git). Den ausgegebenen Wert `EXPECTED_CERT_SHA256` im Workflow eintragen – danach nie mehr ändern.
2. **GitHub-Secrets** im Repo `olidoh/LouderNews` (Settings › Secrets and variables › Actions):
   - `KEYSTORE_BASE64` – Inhalt von `loudernews-release.jks` als Base64
     (`[Convert]::ToBase64String([IO.File]::ReadAllBytes("…\loudernews-release.jks")) | Set-Clipboard`)
   - `KEYSTORE_PASSWORD`, `KEY_PASSWORD` – das Passwort aus Schritt 1
   - `KEY_ALIAS` – `loudernews`
3. **Erste Version:** Workflow mit `upload=false` starten, APK aus dem GitHub-Release laden und in
   Intune › Verwaltetes Google Play › Interne App hochladen. Damit ist die private App angelegt.
4. **Optional für automatische Updates:** Google-Cloud-Dienstkonto mit *Google Play Android Developer API*,
   JSON als `HiDrive\Sync\Schluessel\loudernews\loudernews-publish.json`, in der Play Console für die App
   berechtigen, Inhalt als Secret `PLAY_SERVICE_ACCOUNT_JSON`. Danach mit `upload=true` veröffentlichen.

## Neue Version veröffentlichen

1. In `app/build.gradle.kts` `versionCode` erhöhen und `versionName` anpassen, auf `main` pushen.
2. Actions › **Release intern (Managed Google Play)** › Run workflow.
