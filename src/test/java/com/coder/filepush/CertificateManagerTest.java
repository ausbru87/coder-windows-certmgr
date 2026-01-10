package com.coder.filepush;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for CertificateManager.
 * Note: Most tests require Windows and test certificates installed.
 * Run scripts/create-test-certs.ps1 first.
 */
class CertificateManagerTest {

    private CertificateManager manager;

    @BeforeEach
    void setUp() {
        manager = new CertificateManager();
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void testListWindowsCertificates() throws Exception {
        manager.loadWindowsStore();
        List<CertificateInfo> certs = manager.listCertificates();
        
        assertNotNull(certs);
        // Should have at least some certs in Windows store
        // (test certs or system certs)
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void testFindSigningCertificate() throws Exception {
        manager.loadWindowsStore();
        List<CertificateInfo> signingCerts = manager.findSigningCertificates();
        
        assertNotNull(signingCerts);
        // If test certs are installed, should find "Test Signing Cert"
        boolean hasTestCert = signingCerts.stream()
            .anyMatch(c -> c.subject().contains("Test Signing Cert"));
        
        if (!signingCerts.isEmpty()) {
            // Verify all returned certs are actually signing certs
            for (CertificateInfo cert : signingCerts) {
                assertTrue(cert.isSigningCert(), 
                    "Certificate should be signing cert: " + cert.subject());
            }
        }
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void testFindEncryptionCertificate() throws Exception {
        manager.loadWindowsStore();
        List<CertificateInfo> encryptionCerts = manager.findEncryptionCertificates();
        
        assertNotNull(encryptionCerts);
        // If test certs are installed, should find "Test Encryption Cert"
        
        if (!encryptionCerts.isEmpty()) {
            // Verify all returned certs are actually encryption certs
            for (CertificateInfo cert : encryptionCerts) {
                assertTrue(cert.isEncryptionCert(), 
                    "Certificate should be encryption cert: " + cert.subject());
            }
        }
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void testExportCertificateToP12() throws Exception {
        manager.loadWindowsStore();
        List<CertificateInfo> certs = manager.listCertificates();
        
        // Skip if no test certs installed
        CertificateInfo testCert = certs.stream()
            .filter(c -> c.subject().contains("Test Signing Cert"))
            .findFirst()
            .orElse(null);
        
        if (testCert != null) {
            // Use the PIN that was set when creating test certs
            char[] pin = "test1234".toCharArray();
            byte[] p12Data = manager.exportToPkcs12(testCert.alias(), pin);
            
            assertNotNull(p12Data);
            assertTrue(p12Data.length > 0, "PKCS12 data should not be empty");
        }
    }

    @Test
    void testCertificateInfoIsSigningCert() {
        // Test the DTO logic without Windows dependency
        CertificateInfo signingCert = new CertificateInfo(
            "alias", "CN=Test", "CN=Issuer", null, null,
            "DigitalSignature", "ABC123", null
        );
        
        assertTrue(signingCert.isSigningCert());
        assertFalse(signingCert.isEncryptionCert());
    }

    @Test
    void testCertificateInfoIsEncryptionCert() {
        CertificateInfo encryptionCert = new CertificateInfo(
            "alias", "CN=Test", "CN=Issuer", null, null,
            "KeyEncipherment, DataEncipherment", "ABC123", null
        );
        
        assertFalse(encryptionCert.isSigningCert());
        assertTrue(encryptionCert.isEncryptionCert());
    }
}
