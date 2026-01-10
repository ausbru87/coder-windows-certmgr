# Remove test certificates created by create-test-certs.ps1

$certs = Get-ChildItem Cert:\CurrentUser\My | 
    Where-Object { $_.Subject -match "Test (Signing|Encryption) Cert" }

if ($certs.Count -eq 0) {
    Write-Host "No test certificates found to remove."
} else {
    $certs | ForEach-Object {
        Write-Host "Removing: $($_.Thumbprint) - $($_.Subject)"
        $_ | Remove-Item
    }
    Write-Host "Removed $($certs.Count) test certificate(s)."
}
