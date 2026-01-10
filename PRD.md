# Product Requirements Document: Coder Windows Certificate Manager

## Overview

### Problem Statement
Developers using Windows workstations need to use their Windows-stored certificates (signing, encryption) on remote Linux Coder workspaces. Manually exporting certificates, transferring them securely, and installing them on Linux is tedious and error-prone.

### Solution
A simple GUI application that allows Windows users to select certificates from the Windows Certificate Store and securely push them to their Coder workspaces with one click.

## Target Users

- **Primary**: Developers on Windows 10/11 who use Coder remote workspaces
- **Use Cases**:
  - Code signing with certificates stored in Windows
  - S/MIME email encryption on Linux workspaces
  - Git commit signing with personal certificates
  - TLS client authentication

## Features

### Implemented (v1.0)

| Feature | Description |
|---------|-------------|
| Windows Cert Store Access | Browse certificates from Windows-MY store |
| Certificate Filtering | Separate views for signing vs encryption certificates |
| Workspace Selection | Dropdown listing all available Coder workspaces |
| Secure Export | Export certificates as PKCS12 with PIN protection |
| Remote Push | Transfer via `coder ssh` with base64 encoding |
| Integrity Verification | SHA-256 checksum verification after transfer |
| Permission Hardening | Sets 600 permissions on remote certificate files |
| Login Validation | Checks Coder authentication on startup |
| Debug Mode | Verbose output for troubleshooting |

### Security Controls

- Certificates exported with user-provided PIN
- Private keys never stored in plaintext
- Remote files created with restrictive permissions (600)
- Checksum verification ensures integrity
- No credentials stored by application

## User Flows

### Primary Flow: Push Certificates

```
1. Launch application
2. [Auto] Verify Coder CLI installed
3. [Auto] Verify user logged in to Coder
4. [Auto] Load workspaces and certificates
5. Select target workspace
6. Select signing certificate (optional)
7. Select encryption certificate (optional)
8. Click "Push Certificates"
9. Enter PIN/password in dialog
10. [Auto] Export certs as PKCS12
11. [Auto] Create ~/.pki directory on workspace
12. [Auto] Push certificates via SSH
13. [Auto] Set permissions to 600
14. [Auto] Verify checksums
15. Display success/failure results
```

### Error Flow: Not Logged In

```
1. Launch application
2. [Auto] Detect not logged in
3. Display error: "Not logged in to Coder. Please run: coder login <url>"
4. Disable push functionality
```

## Technical Requirements

### Platform
- Windows 10/11 (x64)
- Java 17+ (LTS recommended)
- Apache Maven 3.6+

### Dependencies
- JavaFX 21 (UI framework)
- Coder CLI (installed and in PATH)
- PowerShell (for certificate export)

### Remote Requirements
- Linux workspace with:
  - `base64` command
  - `sha256sum` command
  - `mkdir`, `chmod` commands

### Architecture

```
┌─────────────────────────────────────────────────────┐
│                    JavaFX GUI                       │
│                  MainController                     │
└──────────────┬─────────────────────┬───────────────┘
               │                     │
┌──────────────▼──────────┐ ┌───────▼────────────────┐
│   CertificateManager    │ │   CertificatePusher    │
│                         │ │                        │
│ - Load Windows Store    │ │ - Create remote dirs   │
│ - Find signing certs    │ │ - Push via SSH         │
│ - Find encryption certs │ │ - Set permissions      │
│ - Export to PKCS12      │ │ - Verify checksums     │
└──────────────┬──────────┘ └───────┬────────────────┘
               │                    │
┌──────────────▼──────────┐ ┌───────▼────────────────┐
│  Windows Cert Store     │ │   CoderCliExecutor     │
│  (Windows-MY KeyStore)  │ │                        │
└─────────────────────────┘ │ - coder list           │
                            │ - coder ssh            │
                            │ - coder whoami         │
                            └───────┬────────────────┘
                                    │
                            ┌───────▼────────────────┐
                            │     CommandRunner      │
                            │   (ProcessBuilder)     │
                            └────────────────────────┘
```

## Security Considerations

### Certificate Handling
- Uses Windows CryptoAPI via `Windows-MY` KeyStore provider
- PowerShell `Export-PfxCertificate` handles CNG keys properly
- Temporary PFX files deleted immediately after use

### Transport Security
- Certificates transferred via `coder ssh` (encrypted tunnel)
- Base64 encoding for binary safety, not security
- Checksum verification detects tampering/corruption

### Remote Storage
- Certificates stored in `~/.pki/` (user-owned)
- File permissions set to 600 (owner read/write only)
- PKCS12 password protection for at-rest encryption

### Limitations
- PIN entered via standard text dialog (not masked)
- No certificate chain validation
- No revocation checking

## Future Enhancements

### Near-term
- [ ] Password field masking in PIN dialog
- [ ] "Verify Installation" button to check remote certs
- [ ] Certificate details view (expiry, issuer, etc.)
- [ ] Remember last selected workspace

### Medium-term
- [ ] Import certificates from Linux to Windows
- [ ] NSS database integration for Firefox/Chrome
- [ ] GPG key management
- [ ] Multiple workspace push

### Long-term
- [ ] Certificate renewal notifications
- [ ] Integration with enterprise PKI
- [ ] MacOS support

## Success Metrics

- Certificate push completes with checksum verification
- User can use pushed certificates for signing/encryption on Linux
- No plaintext private keys exposed in logs or temp files

## Version History

| Version | Date | Changes |
|---------|------|---------|
| 1.0 | 2026-01 | Initial release with push functionality |
