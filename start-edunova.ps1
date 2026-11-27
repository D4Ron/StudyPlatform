<#
  EduNova+ : démarrage complet en local (démonstration / soutenance)
  ====================================================================

  Lancement
    Double-cliquez sur start-edunova.cmd (dans ce dossier), ou dans PowerShell :
        .\start-edunova.ps1              démarre tout
        .\start-edunova.ps1 -SkipBuild   plus rapide quand le code serveur n'a pas changé
        .\start-edunova.ps1 -Stop        arrête serveur, web et page Moodle (la base reste)
        .\start-edunova.ps1 -Mobile      lance aussi l'émulateur Android avec l'application

  Accès rapide sans connexion (version locale uniquement)
    http://localhost:4200/acces/etudiant     espace étudiant (compte démo)
    http://localhost:4200/acces/enseignant   espace enseignant (compte démo, avec une classe)
    Sur l'écran de connexion : Ctrl+Alt+E (étudiant) ou Ctrl+Alt+P (enseignant).
    Mobile : bouton « Entrer en mode démo » sur l'écran d'accueil.

  Ce que le script fait, dans l'ordre
    1. Docker Desktop, puis la base PostgreSQL (conteneur « edunova-db »).
    2. Le serveur (backend Spring Boot), en mode démo, dans sa propre fenêtre.
       Port 8080, ou 8081 si un autre programme occupe déjà 8080.
    3. L'application web (Angular), dans sa propre fenêtre : http://localhost:4200
    4. La copie du cours Moodle avec EduNova+ intégré : http://localhost:5500
    5. Affiche l'adresse à saisir dans l'application mobile.

  Application mobile (téléphone sur le même Wi-Fi que l'ordinateur)
    Dans l'application, écran d'accueil, en bas : « Serveur : … ».
    Saisissez l'adresse affichée à la fin du script, par exemple 192.168.1.20:8080,
    puis « Tester et utiliser ». Si le téléphone ne trouve pas le serveur :
      - les deux appareils doivent être sur le même réseau (pas un Wi-Fi « invité ») ;
      - le pare-feu Windows doit autoriser le port : le script tente d'ajouter la règle,
        ce qui demande de lancer PowerShell en administrateur une première fois ;
      - sur un réseau qui isole les appareils, utilisez le partage de connexion du
        téléphone et connectez l'ordinateur dessus.

  Pour tout arrêter : fermez les fenêtres « EduNova » ouvertes par le script,
  ou lancez .\start-edunova.ps1 -Stop.

  Prérequis (déjà installés sur cet ordinateur) : Docker Desktop, Java 17, Node.js,
  Python 3. La génération par IA utilise la clé CLAUDE_API_KEY des variables
  d'environnement Windows ; sans crédit, tout le reste fonctionne.
#>
param(
    [switch]$SkipBuild,
    [switch]$Stop,
    [switch]$Mobile
)

# Not 'Stop': Windows PowerShell 5.1 turns any stderr line from docker or maven into a
# terminating error. Failures are checked explicitly below instead.
$ErrorActionPreference = 'Continue'

$Backend = $PSScriptRoot
$Web     = 'C:\Angularv2\studyplatform-web'
$LmsDemo = Join-Path $Backend 'tools\lms-demo'
$Logs    = Join-Path $env:TEMP 'edunova'
New-Item -ItemType Directory -Force $Logs | Out-Null

function Write-Step($text) { Write-Host "`n== $text" -ForegroundColor Cyan }
function Write-Ok($text)   { Write-Host "   $text" -ForegroundColor Green }
function Write-Warn2($text){ Write-Host "   $text" -ForegroundColor Yellow }

# Processes this script starts, recognised by their command line.
$Patterns = @{
    'Serveur'  = 'StudyPlatformApplication|studyplatform\\app.*spring-boot:run'
    'Web'      = 'studyplatform-web.*ng(\.js)? serve|ng\.js.*serve.*studyplatform-web'
    'Moodle'   = 'http\.server 5500'
}

function Get-EduNovaProcesses {
    Get-CimInstance Win32_Process |
        Where-Object { $cl = $_.CommandLine; $cl -and ($Patterns.Values | Where-Object { $cl -match $_ }) }
}

if ($Stop) {
    Write-Step 'Arrêt'
    $found = Get-EduNovaProcesses
    foreach ($p in $found) {
        try { Stop-Process -Id $p.ProcessId -Force -ErrorAction Stop; Write-Ok "arrêté : $($p.Name) ($($p.ProcessId))" } catch {}
    }
    if (-not $found) { Write-Ok 'rien à arrêter' }
    Write-Host '   La base de données (edunova-db) reste allumée ; « docker stop edunova-db » pour l''arrêter.'
    return
}

function Test-Port([int]$port) {
    [bool](Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue)
}

function Get-PortOwner([int]$port) {
    $c = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($c) { (Get-CimInstance Win32_Process -Filter "ProcessId=$($c.OwningProcess)").CommandLine }
}

function Wait-Http([string]$url, [int]$seconds, [string]$what) {
    $deadline = (Get-Date).AddSeconds($seconds)
    while ((Get-Date) -lt $deadline) {
        try {
            Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 3 | Out-Null
            return $true
        } catch {
            if ($_.Exception.Response) { return $true }   # it answered, even with an error code
            Start-Sleep -Seconds 2
        }
    }
    Write-Warn2 "$what ne répond pas après $seconds s. Regardez sa fenêtre pour l'erreur."
    return $false
}

# Opens a titled PowerShell window running $script, so each part keeps its own log.
function Start-Window([string]$title, [string]$script) {
    $full = "`$Host.UI.RawUI.WindowTitle = 'EduNova - $title'; " + $script
    $encoded = [Convert]::ToBase64String([Text.Encoding]::Unicode.GetBytes($full))
    Start-Process powershell -ArgumentList '-NoExit', '-ExecutionPolicy', 'Bypass', '-EncodedCommand', $encoded | Out-Null
}

# ── 1. Docker and the database ───────────────────────────────────────────
Write-Step '1/5  Base de données'

$dbUrl = [Environment]::GetEnvironmentVariable('SPRING_DATASOURCE_URL', 'User')
if (-not $dbUrl) { $dbUrl = 'jdbc:postgresql://localhost:55432/studyplatform' }
$dbPort = if ($dbUrl -match ':(\d+)/') { [int]$Matches[1] } else { 55432 }

docker info *> $null
if ($LASTEXITCODE -ne 0) {
    Write-Host '   Démarrage de Docker Desktop…'
    Start-Process 'C:\Program Files\Docker\Docker\Docker Desktop.exe'
    # Docker Desktop sometimes exits on its own while starting; launch it again if it does.
    $deadline = (Get-Date).AddMinutes(4)
    do {
        Start-Sleep -Seconds 5
        if (-not (Get-Process 'Docker Desktop' -ErrorAction SilentlyContinue)) {
            Start-Process 'C:\Program Files\Docker\Docker\Docker Desktop.exe'
        }
        docker info *> $null
    } until ($LASTEXITCODE -eq 0 -or (Get-Date) -gt $deadline)
    if ($LASTEXITCODE -ne 0) { throw 'Docker Desktop ne démarre pas. Ouvrez-le à la main, puis relancez ce script.' }
}
Write-Ok 'Docker est prêt'

$exists = docker ps -a --filter 'name=^edunova-db$' --format '{{.Names}}'
if (-not $exists) {
    Write-Host "   Création de la base (première fois) sur le port $dbPort…"
    docker run -d --name edunova-db -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=studyplatform `
        -p "${dbPort}:5432" --restart unless-stopped postgres:16 | Out-Null
} else {
    docker start edunova-db | Out-Null
}
$deadline = (Get-Date).AddSeconds(60)
do { Start-Sleep -Seconds 2; docker exec edunova-db pg_isready -q *> $null } until ($LASTEXITCODE -eq 0 -or (Get-Date) -gt $deadline)
if ($LASTEXITCODE -ne 0) { throw 'La base ne répond pas. « docker logs edunova-db » pour voir pourquoi.' }
Write-Ok "PostgreSQL prêt (port $dbPort)"

# ── 2. The backend ───────────────────────────────────────────────────────
Write-Step '2/5  Serveur (backend)'

$apiPort = $null
foreach ($candidate in 8080, 8081, 8082) {
    $owner = Get-PortOwner $candidate
    if (-not $owner) { $apiPort = $candidate; $startBackend = $true; break }
    if ($owner -match 'StudyPlatformApplication|study-platform') {
        $apiPort = $candidate; $startBackend = $false
        Write-Ok "déjà lancé sur le port $candidate"
        break
    }
    Write-Warn2 "port $candidate occupé par un autre programme, on essaie le suivant"
}
if (-not $apiPort) { throw 'Les ports 8080 à 8082 sont tous occupés.' }

if ($startBackend) {
    if (-not $SkipBuild) {
        Write-Host '   Compilation des modules (1 à 2 minutes ; -SkipBuild pour passer cette étape)…'
        Push-Location $Backend
        & .\mvnw.cmd -q install -DskipTests
        $built = $LASTEXITCODE
        Pop-Location
        if ($built -ne 0) { throw 'La compilation du serveur a échoué (voir ci-dessus).' }
    }
    Start-Window 'Serveur' @"
`$env:DEMO_MODE = 'true'
`$env:SPRING_DATASOURCE_URL = '$dbUrl'
# Read the AI keys from Windows each time: a window opened before a setx still holds the old values.
foreach (`$k in 'CLAUDE_API_KEY', 'GEMINI_API_KEY') { `$v = [Environment]::GetEnvironmentVariable(`$k, 'User'); if (`$v) { Set-Item "env:`$k" `$v } }
Set-Location '$Backend\app'
& ..\mvnw.cmd spring-boot:run '-Dspring-boot.run.arguments=--server.port=$apiPort'
"@
    Write-Host "   Démarrage sur le port $apiPort (fenêtre « EduNova - Serveur »)…"
}
if (Wait-Http "http://localhost:$apiPort/api/auth/providers" 240 'Le serveur') {
    Write-Ok "serveur prêt : http://localhost:$apiPort"
}

# Phones reach the backend directly, so Windows Firewall has to let the port in.
$ruleName = "EduNova serveur $apiPort"
if (-not (Get-NetFirewallRule -DisplayName $ruleName -ErrorAction SilentlyContinue)) {
    try {
        New-NetFirewallRule -DisplayName $ruleName -Direction Inbound -Protocol TCP `
            -LocalPort $apiPort -Action Allow -Profile Any -ErrorAction Stop | Out-Null
        Write-Ok "pare-feu : port $apiPort autorisé"
    } catch {
        Write-Warn2 "pare-feu : impossible d'ouvrir le port $apiPort sans droits administrateur."
        Write-Warn2 "Pour le téléphone, lancez une fois PowerShell en administrateur et tapez :"
        Write-Warn2 "  New-NetFirewallRule -DisplayName '$ruleName' -Direction Inbound -Protocol TCP -LocalPort $apiPort -Action Allow -Profile Any"
    }
}

# ── 3. The web app ───────────────────────────────────────────────────────
Write-Step '3/5  Application web'

# The web app calls /api on its own address; the dev server forwards it to the backend.
$proxyFile = Join-Path $Logs 'proxy.json'
@"
{
  "/api": { "target": "http://localhost:$apiPort", "secure": false, "changeOrigin": true },
  "/ws":  { "target": "http://localhost:$apiPort", "secure": false, "changeOrigin": true, "ws": true }
}
"@ | Set-Content -Encoding ascii $proxyFile

$webOwner = Get-PortOwner 4200
if ($webOwner) {
    Write-Warn2 'le port 4200 est déjà utilisé : on suppose que c''est l''application web.'
    Write-Warn2 "si elle ne parle pas au serveur, fermez-la et relancez ce script (le serveur est sur $apiPort)."
} else {
    if (-not (Test-Path (Join-Path $Web 'node_modules'))) {
        Write-Host '   Installation des dépendances web (première fois)…'
        Push-Location $Web; npm install; Pop-Location
    }
    Start-Window 'Web' @"
Set-Location '$Web'
npx ng serve --proxy-config '$proxyFile'
"@
    Write-Host '   Démarrage (fenêtre « EduNova - Web »)…'
}
if (Wait-Http 'http://localhost:4200' 180 "L'application web") { Write-Ok 'web prête : http://localhost:4200' }

# ── 4. The Moodle course copy ────────────────────────────────────────────
Write-Step '4/5  Cours Moodle de démonstration'
if (Test-Port 5500) {
    Write-Ok 'déjà lancé : http://localhost:5500'
} else {
    $python = (Get-Command python -ErrorAction SilentlyContinue).Source
    if (-not $python) { $python = 'C:\Python313\python.exe' }
    Start-Window 'Cours Moodle' "& '$python' -m http.server 5500 --directory '$LmsDemo'"
    if (Wait-Http 'http://localhost:5500' 30 'La page Moodle') { Write-Ok 'prêt : http://localhost:5500' }
}

# ── Demo class: the demo teacher's dashboard needs a class with a student in it ──
try {
    $api = "http://localhost:$apiPort/api"
    $teacher = Invoke-RestMethod -Method Post -Uri "$api/auth/demo?role=teacher"
    $student = Invoke-RestMethod -Method Post -Uri "$api/auth/demo?role=student"
    $th = @{ Authorization = "Bearer $($teacher.accessToken)" }
    # An empty JSON list comes back as $null in Windows PowerShell, and @($null) has one item.
    $groups = Invoke-RestMethod -Uri "$api/groups" -Headers $th
    if (-not $groups -or @($groups).Count -eq 0) {
        $body = @{ name = 'Licence 3 — CSC 360'; description = 'Classe de démonstration' } | ConvertTo-Json
        $g = Invoke-RestMethod -Method Post -Uri "$api/groups" -Headers $th -ContentType 'application/json; charset=utf-8' -Body ([Text.Encoding]::UTF8.GetBytes($body))
        $join = @{ inviteCode = $g.inviteCode } | ConvertTo-Json
        Invoke-RestMethod -Method Post -Uri "$api/groups/join" -Headers @{ Authorization = "Bearer $($student.accessToken)" } -ContentType 'application/json' -Body $join | Out-Null
        Write-Ok 'classe de démonstration créée (enseignant + étudiant démo)'
    }
} catch {
    Write-Warn2 "comptes de démo non préparés : $($_.Exception.Message)"
}

# ── Optional: the mobile app in the Android emulator ──
if ($Mobile) {
    Write-Step 'Mobile  Émulateur Android'
    $sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
    $adb = Join-Path $sdk 'platform-tools\adb.exe'
    $emulator = Join-Path $sdk 'emulator\emulator.exe'
    $apk = 'C:\Users\Ron4e\AndroidStudioProjects\StudyPlatform\androidApp\build\outputs\apk\debug\androidApp-debug.apk'
    if (-not (Test-Path $emulator) -or -not (Test-Path $apk)) {
        Write-Warn2 "émulateur ou APK introuvable ($apk)"
    } else {
        $running = (& $adb devices) -match 'emulator-\d+\s+device'
        if (-not $running) {
            Start-Process $emulator -ArgumentList '-avd', 'edunova_demo', '-no-snapshot-save' | Out-Null
            Write-Host '   Démarrage de l''émulateur (1 à 2 minutes)…'
            & $adb wait-for-device | Out-Null
            $deadline = (Get-Date).AddMinutes(4)
            do { Start-Sleep -Seconds 3; $boot = (& $adb shell getprop sys.boot_completed 2>$null) } until ($boot -match '1' -or (Get-Date) -gt $deadline)
        }
        & $adb install -r $apk | Out-Null
        # Start from the welcome screen every time: an old session or server choice left
        # on the emulator would otherwise open the app offline.
        & $adb shell pm clear tg.edunova.app | Out-Null
        # The emulator build calls its own localhost:8080; forward that to the backend,
        # whichever port it got on this laptop.
        & $adb reverse tcp:8080 "tcp:$apiPort" | Out-Null
        & $adb shell monkey -p tg.edunova.app -c android.intent.category.LAUNCHER 1 *> $null
        Write-Ok 'application lancée dans l''émulateur (serveur : ce PC, automatique)'
    }
}

# ── 5. Addresses ─────────────────────────────────────────────────────────
Write-Step '5/5  Adresses'

# The address other devices on this network can reach: the adapter with a default gateway.
$lan = Get-NetIPConfiguration |
    Where-Object { $_.IPv4DefaultGateway -and $_.NetAdapter.Status -eq 'Up' } |
    ForEach-Object { $_.IPv4Address.IPAddress } |
    Where-Object { $_ -notlike '169.254.*' } |
    Select-Object -First 1

Write-Host ''
Write-Host '   Sur cet ordinateur' -ForegroundColor White
Write-Host "     Application web .............. http://localhost:4200"
Write-Host "     Cours Moodle + EduNova+ ....... http://localhost:5500"
Write-Host "     Serveur (API) ................. http://localhost:$apiPort   (documentation : /swagger-ui.html)"
Write-Host ''
Write-Host '   Application mobile (même Wi-Fi)' -ForegroundColor White
if ($lan) {
    Write-Host "     Adresse du serveur à saisir :  " -NoNewline
    Write-Host "${lan}:$apiPort" -ForegroundColor Green
    Write-Host "     (écran d'accueil de l'app > « Serveur : … » en bas > Tester et utiliser)"
} else {
    Write-Warn2 'aucun réseau Wi-Fi ou câble détecté : connectez l''ordinateur au même réseau que le téléphone.'
}
Write-Host ''
Write-Host '   Accès rapide (sans connexion)' -ForegroundColor White
Write-Host '     Étudiant ..................... http://localhost:4200/acces/etudiant   (ou Ctrl+Alt+E sur l''écran de connexion)'
Write-Host '     Enseignant ................... http://localhost:4200/acces/enseignant (ou Ctrl+Alt+P)'
Write-Host '     Mobile ....................... « Entrer en mode démo » sur l''écran d''accueil de l''app'
if (-not $Mobile) { Write-Host '     Mobile sur cet écran ......... relancez avec -Mobile pour ouvrir l''émulateur Android' }
Write-Host '   Codes de vérification par e-mail : affichés dans la fenêtre « EduNova - Serveur ».'
Write-Host '   Tout arrêter : fermez les fenêtres EduNova, ou .\start-edunova.ps1 -Stop'
Write-Host ''

Start-Process 'http://localhost:4200'
