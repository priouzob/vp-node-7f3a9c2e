param(
    [string]$Owner = "priouzob",
    [string]$RepoName = "vp-node-7f3a9c2e",
    [ValidateSet("private", "public")]
    [string]$Visibility = "public",
    [string]$UpdaterReadToken = ""
)

$ErrorActionPreference = "Stop"
$projRoot = Split-Path -Parent $PSScriptRoot
Set-Location $projRoot

if ([string]::IsNullOrWhiteSpace($RepoName)) {
    $rand = -join ((48..57 + 97..122) | Get-Random -Count 8 | ForEach-Object { [char]$_ })
    $RepoName = "vp-core-$rand"
}

Write-Host "=== Configuration GitHub VitalPulse ===" -ForegroundColor Cyan
Write-Host "Compte     : $Owner"
Write-Host "Dépôt      : $RepoName ($Visibility)"

$secretDir = Join-Path $projRoot "release_secrets"
New-Item -ItemType Directory -Force -Path $secretDir | Out-Null
$jksPath = Join-Path $secretDir "vitalpulse-release.jks"
$passFile = Join-Path $secretDir "keystore-password.txt"

if (!(Test-Path $jksPath)) {
    $pass = -join ((48..57 + 65..90 + 97..122) | Get-Random -Count 24 | ForEach-Object { [char]$_ })
    Set-Content -Path $passFile -Value $pass -NoNewline
    keytool -genkeypair -v `
        -keystore $jksPath `
        -storepass $pass `
        -keypass $pass `
        -alias "vitalpulse" `
        -keyalg RSA `
        -keysize 2048 `
        -validity 10000 `
        -dname "CN=VitalPulse, OU=Personal, O=VitalPulse, L=Paris, S=IDF, C=FR"
    Write-Host "Keystore persistant créé dans release_secrets/ (ignoré par git)." -ForegroundColor Green
} else {
    $pass = Get-Content -Path $passFile -Raw
}

if (!(Test-Path ".git")) {
    git init -b main
}
if (git status --porcelain) {
    git add .
    git commit -m "Initial VitalPulse release with GitHub push auto-updater" -q
}

gh auth status 2>$null
if ($LASTEXITCODE -ne 0) {
    Write-Host "Connexion GitHub CLI requise. Ouverture de la connexion navigateur..." -ForegroundColor Yellow
    gh auth login --hostname github.com --git-protocol https --web
    if ($LASTEXITCODE -ne 0) {
        Write-Host "Connexion annulée ou échouée. Lancez manuellement : gh auth login" -ForegroundColor Red
        exit 1
    }
}

$fullRepo = "$Owner/$RepoName"
$prevPref = $ErrorActionPreference
$ErrorActionPreference = "Continue"
gh repo view $fullRepo 2>$null | Out-Null
$repoExists = ($LASTEXITCODE -eq 0)
$ErrorActionPreference = $prevPref
if (-not $repoExists) {
    $visFlag = if ($Visibility -eq "private") { "--private" } else { "--public" }
    gh repo create $fullRepo $visFlag --source=. --remote=origin
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
} else {
    git remote remove origin 2>$null
    git remote add origin "https://github.com/$fullRepo.git"
}

$b64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes($jksPath))
$b64 | gh secret set ANDROID_KEYSTORE_BASE64 --repo $fullRepo
$pass | gh secret set KEYSTORE_PASSWORD --repo $fullRepo
"vitalpulse" | gh secret set KEY_ALIAS --repo $fullRepo
$pass | gh secret set KEY_PASSWORD --repo $fullRepo

if (![string]::IsNullOrWhiteSpace($UpdaterReadToken)) {
    $UpdaterReadToken | gh secret set UPDATER_READ_TOKEN --repo $fullRepo
    Write-Host "Secret UPDATER_READ_TOKEN configuré pour les builds privés." -ForegroundColor Green
}

git push -u origin main

Write-Host "Dépôt prêt ! Chaque 'git push' sur main compilera et publiera un APK signé." -ForegroundColor Green
