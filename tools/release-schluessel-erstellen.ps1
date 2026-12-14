# Erstellt den Release-Signaturschluessel fuer LouderNews und die Datei keystore.properties.
# Im eigenen Terminal ausfuehren; die Passwoerter tippen Sie selbst ein (sie werden nicht angezeigt).
# Vorlage: easyTDD\tools\release-schluessel-erstellen.ps1
#
# WICHTIG: Schluesseldatei UND Passwort sicher aufbewahren (z. B. Passwortmanager + Kopie auf einem
# zweiten Datentraeger). Ohne diesen Schluessel kann die App in Intune / Google Play nicht mehr
# aktualisiert werden.

$ErrorActionPreference = 'Stop'
# keytool suchen: PATH, JAVA_HOME, installierte JDKs (Adoptium, Microsoft, Oracle, Zulu), Android Studio
function Finde-Keytool {
    $cmd = Get-Command keytool.exe -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    if ($env:JAVA_HOME) {
        $k = Join-Path $env:JAVA_HOME 'bin\keytool.exe'
        if (Test-Path $k) { return $k }
    }
    $wurzeln = @(
        "$env:ProgramFiles\Eclipse Adoptium", "$env:ProgramFiles\Microsoft", "$env:ProgramFiles\Java",
        "$env:ProgramFiles\Zulu", "$env:ProgramFiles\Android\Android Studio",
        "$env:LOCALAPPDATA\Programs\Android Studio", "$env:ProgramFiles\JetBrains"
    )
    foreach ($w in $wurzeln) {
        if (-not (Test-Path $w)) { continue }
        $k = Get-ChildItem -Path $w -Filter keytool.exe -Recurse -ErrorAction SilentlyContinue |
            Sort-Object FullName -Descending | Select-Object -First 1
        if ($k) { return $k.FullName }
    }
    return $null
}
$keytool  = Finde-Keytool
$projekt  = Split-Path -Parent $PSScriptRoot
# Alle Schluessel liegen zentral in HiDrive\Sync\Schluessel (Projekt liegt in HiDrive\Sync\Android\LouderNews)
$ordner   = Join-Path (Split-Path -Parent (Split-Path -Parent $projekt)) 'Schluessel\loudernews'
$schluessel = Join-Path $ordner 'loudernews-release.jks'
$eigenschaften = Join-Path $projekt 'keystore.properties'

if (-not $keytool) {
    throw "keytool nicht gefunden. Bitte ein JDK installieren, z. B.: winget install EclipseAdoptium.Temurin.17.JDK  (danach ein neues Terminal oeffnen)"
}
Write-Host "keytool: $keytool"
if (Test-Path $schluessel) { throw "Es gibt bereits einen Schluessel: $schluessel  (nicht ueberschreiben!)" }
New-Item -ItemType Directory -Force $ordner | Out-Null

function Klartext([Security.SecureString]$s) {
    [Runtime.InteropServices.Marshal]::PtrToStringBSTR([Runtime.InteropServices.Marshal]::SecureStringToBSTR($s))
}
$p1 = Klartext (Read-Host 'Neues Passwort fuer den Schluessel (mind. 8 Zeichen)' -AsSecureString)
$p2 = Klartext (Read-Host 'Passwort wiederholen' -AsSecureString)
if ($p1 -ne $p2) { throw 'Die Passwoerter stimmen nicht ueberein.' }
if ($p1.Length -lt 8) { throw 'Das Passwort ist zu kurz.' }
if ($p1 -match '[^\x21-\x7E]' -or $p1.Contains('"')) { throw 'Bitte keine Umlaute, Leerzeichen oder Anfuehrungszeichen im Passwort verwenden.' }
$p1Datei = $p1.Replace('\', '\\')

& $keytool -genkeypair -keystore $schluessel -storetype PKCS12 -alias loudernews -keyalg RSA -keysize 4096 `
    -validity 10000 -storepass $p1 -keypass $p1 -dname 'CN=LouderNews, O=olidoh, C=DE'
if ($LASTEXITCODE -ne 0) { throw 'keytool ist fehlgeschlagen.' }

# Relativ zum Projektordner, damit keystore.properties auf jedem Rechner (anderer Benutzername) passt
$pfad = '../../Schluessel/loudernews/loudernews-release.jks'
@"
# Release-Signatur fuer LouderNews - NICHT ins Git (steht in .gitignore)
storeFile=$pfad
storePassword=$p1Datei
keyAlias=loudernews
keyPassword=$p1Datei
"@ | Set-Content -Path $eigenschaften -Encoding ASCII

$zert = New-Object Security.Cryptography.X509Certificates.X509Certificate2($schluessel, $p1)
# Fuer den Workflow (EXPECTED_CERT_SHA256): SHA-256 des Zertifikats, klein, ohne Doppelpunkte
$sha256 = -join ([Security.Cryptography.SHA256]::Create().ComputeHash($zert.RawData) | ForEach-Object { $_.ToString('x2') })
# Fuer Entra (falls benoetigt): SHA-1 des Zertifikats, Base64
$hash = [Convert]::ToBase64String([Security.Cryptography.SHA1]::Create().ComputeHash($zert.RawData))
$p1 = $null; $p2 = $null; $p1Datei = $null

Write-Host ''
Write-Host "Schluessel erstellt:     $schluessel"
Write-Host "keystore.properties:     $eigenschaften"
Write-Host "EXPECTED_CERT_SHA256:    $sha256"
Write-Host "Signatur-Hash (Entra):   $hash"
Write-Host ''
Write-Host 'Bitte jetzt Schluesseldatei und Passwort sicher sichern.'
