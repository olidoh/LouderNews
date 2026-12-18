# Hinweise für Claude

Android-App „LouderNews“ (Kotlin, Paket `de.olidoh.loudernews`): Lautstärke-Booster über das normale Maximum hinaus, Verstärkung pro App, Option „Sprache deutlicher“.
Vorbild für Stil und Aufbau: olidoh/modplayer.

- Lokal liegt der Klon in `HiDrive\Sync\Android\LouderNews`, der Schlüssel in `HiDrive\Sync\Schluessel\loudernews`.
- Veröffentlichung intern (Intune / Managed Google Play): `docs/Veroeffentlichung.md`. Nur über den Workflow `release-intern.yml`; Tags und Releases legt der Workflow an.
- Niemals ändern: `applicationId`, `signingConfigs`, `PACKAGE_NAME` und `EXPECTED_CERT_SHA256` im Workflow.
- Niemals lesen, ausgeben oder committen: `keystore.properties`, `*.jks`, Dienstkonto-JSON. Das Repo ist öffentlich.
- Schlägt die Signaturprüfung fehl: abbrechen und dem Nutzer melden, nichts „reparieren“. Play App Signing nicht einschalten.
- `gh workflow run` geht nicht (GraphQL gesperrt), REST nutzen.
- Die alten APKs im Projektordner (`LouderNews-intern-*.apk`) nicht committen.
- Bringt eine Version neue Android-Berechtigungen mit: Nutzer daran erinnern, die App in Managed Google Play neu zu genehmigen.
