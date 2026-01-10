package com.coder.filepush;

import java.security.cert.X509Certificate;
import java.util.Date;

/**
 * DTO for certificate information.
 */
public record CertificateInfo(
    String alias,
    String subject,
    String issuer,
    Date notBefore,
    Date notAfter,
    String keyUsage,
    String thumbprint,
    X509Certificate certificate
) {
    public boolean isSigningCert() {
        return keyUsage != null && keyUsage.contains("DigitalSignature");
    }

    public boolean isEncryptionCert() {
        return keyUsage != null && (keyUsage.contains("KeyEncipherment") || keyUsage.contains("DataEncipherment"));
    }

    public boolean isExpired() {
        return notAfter != null && notAfter.before(new Date());
    }

    @Override
    public String toString() {
        return subject + " (" + keyUsage + ")";
    }
}
