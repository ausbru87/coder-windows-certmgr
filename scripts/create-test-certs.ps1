# Create self-signed test certificates for development/testing
# These certs require a PIN to access the private key

param(
    [string]$Pin = "test1234"
)

$securePin = ConvertTo-SecureString -String $Pin -Force -AsPlainText

# Create Signing Certificate with PIN protection
$signingCert = New-SelfSignedCertificate `
    -Subject "CN=Test Signing Cert" `
    -KeyUsage DigitalSignature `
    -KeyAlgorithm RSA `
    -KeyLength 2048 `
    -CertStoreLocation "Cert:\CurrentUser\My" `
    -NotAfter (Get-Date).AddYears(1) `
    -KeyExportPolicy Exportable

# Create Encryption Certificate with PIN protection
$encryptionCert = New-SelfSignedCertificate `
    -Subject "CN=Test Encryption Cert" `
    -KeyUsage KeyEncipherment, DataEncipherment `
    -KeyAlgorithm RSA `
    -KeyLength 2048 `
    -CertStoreLocation "Cert:\CurrentUser\My" `
    -NotAfter (Get-Date).AddYears(1) `
    -KeyExportPolicy Exportable

# Export to PFX with PIN, then re-import with PIN protection
$tempPath = [System.IO.Path]::GetTempPath()

# Re-export and import signing cert with PIN
$signingPfx = Join-Path $tempPath "signing-temp.pfx"
Export-PfxCertificate -Cert $signingCert -FilePath $signingPfx -Password $securePin | Out-Null
Remove-Item -Path $signingCert.PSPath
$signingCert = Import-PfxCertificate -FilePath $signingPfx -CertStoreLocation "Cert:\CurrentUser\My" -Password $securePin -Exportable
Remove-Item $signingPfx

# Re-export and import encryption cert with PIN
$encryptionPfx = Join-Path $tempPath "encryption-temp.pfx"
Export-PfxCertificate -Cert $encryptionCert -FilePath $encryptionPfx -Password $securePin | Out-Null
Remove-Item -Path $encryptionCert.PSPath
$encryptionCert = Import-PfxCertificate -FilePath $encryptionPfx -CertStoreLocation "Cert:\CurrentUser\My" -Password $securePin -Exportable
Remove-Item $encryptionPfx

Write-Host "Created test certificates with PIN protection:"
Write-Host "  Signing:    $($signingCert.Thumbprint) - $($signingCert.Subject)"
Write-Host "  Encryption: $($encryptionCert.Thumbprint) - $($encryptionCert.Subject)"
Write-Host ""
Write-Host "PIN: $Pin"
Write-Host ""
Write-Host "View in cert store: certmgr.msc"
