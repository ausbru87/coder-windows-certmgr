package com.coder.filepush;

import java.io.ByteArrayOutputStream;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

/**
 * Manages access to Windows Certificate Store.
 */
public class CertificateManager {

    private KeyStore windowsKeyStore;

    /**
     * Load the Windows-MY certificate store.
     */
    public void loadWindowsStore() throws Exception {
        windowsKeyStore = KeyStore.getInstance("Windows-MY");
        windowsKeyStore.load(null, null);
    }

    /**
     * List all certificates in the Windows store.
     */
    public List<CertificateInfo> listCertificates() throws Exception {
        if (windowsKeyStore == null) {
            loadWindowsStore();
        }

        List<CertificateInfo> certs = new ArrayList<>();
        Enumeration<String> aliases = windowsKeyStore.aliases();

        while (aliases.hasMoreElements()) {
            String alias = aliases.nextElement();
            Certificate cert = windowsKeyStore.getCertificate(alias);
            
            if (cert instanceof X509Certificate x509) {
                certs.add(createCertificateInfo(alias, x509));
            }
        }
        return certs;
    }

    /**
     * Find signing certificates (DigitalSignature key usage).
     */
    public List<CertificateInfo> findSigningCertificates() throws Exception {
        return listCertificates().stream()
            .filter(CertificateInfo::isSigningCert)
            .toList();
    }

    /**
     * Find encryption certificates (KeyEncipherment key usage).
     */
    public List<CertificateInfo> findEncryptionCertificates() throws Exception {
        return listCertificates().stream()
            .filter(CertificateInfo::isEncryptionCert)
            .toList();
    }

    /**
     * Export a certificate and its private key to PKCS12 format.
     * The PIN is used to unlock the private key from Windows store.
     * Uses PowerShell to handle Windows CNG keys properly.
     */
    public byte[] exportToPkcs12(String alias, char[] pin) throws Exception {
        if (windowsKeyStore == null) {
            loadWindowsStore();
        }

        // Get certificate thumbprint
        Certificate cert = windowsKeyStore.getCertificate(alias);
        if (cert == null) {
            throw new IllegalStateException("Certificate not found: " + alias);
        }
        String thumbprint = calculateThumbprint((X509Certificate) cert);

        // Use PowerShell to export - it handles CNG keys properly
        java.nio.file.Path tempFile = java.nio.file.Files.createTempFile("cert-export-", ".pfx");
        try {
            String password = new String(pin);
            String script = String.format(
                "$cert = Get-ChildItem -Path Cert:\\CurrentUser\\My\\%s; " +
                "$pwd = ConvertTo-SecureString -String '%s' -Force -AsPlainText; " +
                "Export-PfxCertificate -Cert $cert -FilePath '%s' -Password $pwd",
                thumbprint, password, tempFile.toString().replace("\\", "\\\\")
            );

            ProcessBuilder pb = new ProcessBuilder("powershell", "-Command", script);
            pb.redirectErrorStream(true);
            Process process = pb.start();
            
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                String error = new String(process.getInputStream().readAllBytes());
                throw new IllegalStateException("Failed to export certificate: " + error);
            }

            return java.nio.file.Files.readAllBytes(tempFile);
        } finally {
            java.nio.file.Files.deleteIfExists(tempFile);
        }
    }

    /**
     * Export a certificate and its private key to PKCS12 format with a password.
     * Uses PowerShell to handle Windows CNG keys properly.
     */
    public byte[] exportToPkcs12WithPassword(String alias, char[] pin, char[] exportPassword) throws Exception {
        // For now, just use the same export with PIN as password
        // The exported PFX will be protected by the PIN
        return exportToPkcs12(alias, pin);
    }

    /**
     * Create CertificateInfo from X509Certificate.
     */
    private CertificateInfo createCertificateInfo(String alias, X509Certificate cert) throws Exception {
        String keyUsage = parseKeyUsage(cert.getKeyUsage());
        String thumbprint = calculateThumbprint(cert);

        return new CertificateInfo(
            alias,
            cert.getSubjectX500Principal().getName(),
            cert.getIssuerX500Principal().getName(),
            cert.getNotBefore(),
            cert.getNotAfter(),
            keyUsage,
            thumbprint,
            cert
        );
    }

    /**
     * Parse key usage bits into readable string.
     */
    private String parseKeyUsage(boolean[] keyUsage) {
        if (keyUsage == null) return "Unknown";

        List<String> usages = new ArrayList<>();
        String[] usageNames = {
            "DigitalSignature", "NonRepudiation", "KeyEncipherment",
            "DataEncipherment", "KeyAgreement", "KeyCertSign",
            "CRLSign", "EncipherOnly", "DecipherOnly"
        };

        for (int i = 0; i < keyUsage.length && i < usageNames.length; i++) {
            if (keyUsage[i]) {
                usages.add(usageNames[i]);
            }
        }
        return usages.isEmpty() ? "None" : String.join(", ", usages);
    }

    /**
     * Calculate SHA-1 thumbprint of certificate.
     */
    private String calculateThumbprint(X509Certificate cert) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-1");
        byte[] digest = md.digest(cert.getEncoded());
        StringBuilder hex = new StringBuilder();
        for (byte b : digest) {
            hex.append(String.format("%02X", b));
        }
        return hex.toString();
    }
}
