# Makes the private signing key for FB Auto on this PC and helps you save it in GitHub.
# Windows: right-click this file, then choose "Run with PowerShell".
# Nothing is sent anywhere by this script: you paste the two secrets into GitHub yourself.
# Running it again never replaces an existing key: it only repeats the copy steps.
param(
    [string]$Folder = (Join-Path ([Environment]::GetFolderPath('MyDocuments')) 'FB Auto signing key'),
    [switch]$KeyOnly   # make the key, skip the GitHub steps
)
$ErrorActionPreference = 'Stop'
$secretsPage = 'https://github.com/digitalrandom2/FB-Auto-Extensions/settings/secrets/actions/new'

function New-Password {
    # 40 random letters and digits (64 characters to pick from, so every one is equally likely)
    $chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789AB'
    $bytes = New-Object byte[] 40
    $random = [Security.Cryptography.RandomNumberGenerator]::Create()
    $random.GetBytes($bytes)
    $random.Dispose()
    -join ($bytes | ForEach-Object { $chars[$_ % 64] })
}

function Copy-Secret([int]$Number, [string]$Name, [string]$Value) {
    Write-Host ''
    Write-Host "SECRET $Number of 2" -ForegroundColor Cyan
    Set-Clipboard -Value $Name
    Start-Process $secretsPage
    Write-Host "  1. Your browser opens GitHub's 'New secret' page. Sign in if it asks."
    Write-Host "  2. Click the Name box and press Ctrl+V. It must say: $Name"
    Read-Host '  3. Then come back here and press Enter' | Out-Null
    Set-Clipboard -Value $Value
    Write-Host '  4. Click the big Secret box and press Ctrl+V, then click "Add secret".'
    Read-Host '  5. Then come back here and press Enter' | Out-Null
    Set-Clipboard -Value ' '
}

try {
    $keyFile = Join-Path $Folder 'fbauto-signing.p12'
    $passwordFile = Join-Path $Folder 'password.txt'

    if ((Test-Path -LiteralPath $keyFile) -and (Test-Path -LiteralPath $passwordFile)) {
        Write-Host 'You already have a key. Using it again.'
    } elseif ((Test-Path -LiteralPath $keyFile) -or (Test-Path -LiteralPath $passwordFile)) {
        throw "Only half of the key is in '$Folder'. Restore it from your backup, or move that folder away to start over."
    } else {
        Write-Host 'Making your private key...'
        New-Item -ItemType Directory -Force -Path $Folder | Out-Null
        $password = New-Password
        $cert = New-SelfSignedCertificate -Type Custom -Subject 'CN=FB Auto, O=Digital Random' `
            -KeyAlgorithm RSA -KeyLength 4096 -HashAlgorithm SHA256 -KeyUsage DigitalSignature `
            -KeyExportPolicy Exportable -CertStoreLocation 'Cert:\CurrentUser\My' -NotAfter (Get-Date).AddYears(30)
        try {
            $secure = ConvertTo-SecureString $password -AsPlainText -Force
            Set-Content -LiteralPath $passwordFile -Value $password -Encoding Ascii -NoNewline
            Export-PfxCertificate -Cert $cert -FilePath $keyFile -Password $secure | Out-Null
        } finally {
            Remove-Item -LiteralPath "Cert:\CurrentUser\My\$($cert.Thumbprint)" -DeleteKey
        }
    }

    $password = (Get-Content -LiteralPath $passwordFile -Raw).Trim()
    # Opens the file with the password, so a broken key is found now and not in GitHub.
    $check = New-Object Security.Cryptography.X509Certificates.X509Certificate2($keyFile, $password)
    if (-not $check.HasPrivateKey) { throw 'The key file has no private key in it.' }
    $check.Dispose()
    Write-Host "Your key is in: $Folder" -ForegroundColor Green

    if (-not $KeyOnly) {
        Copy-Secret 1 'FBAUTO_KEYSTORE_BASE64' ([Convert]::ToBase64String([IO.File]::ReadAllBytes($keyFile)))
        Copy-Secret 2 'FBAUTO_KEYSTORE_PASSWORD' $password
        Write-Host ''
        Write-Host 'Done. Now copy the key folder to a USB stick or another private place.' -ForegroundColor Green
        Write-Host 'Never share it, never upload it to GitHub, and never send it in a chat.'
        Start-Process explorer.exe "`"$Folder`""
        Read-Host 'Press Enter to close' | Out-Null
    }
} catch {
    Write-Host ''
    Write-Host "It did not work: $_" -ForegroundColor Red
    if ($KeyOnly) { exit 1 }
    Read-Host 'Press Enter to close' | Out-Null
    exit 1
}
