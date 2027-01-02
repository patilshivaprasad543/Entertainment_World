package com.example.demo.mainph.service;

import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Test-mode e-signature provider for development and automated testing.
 */
@Component
public class TestModeESignatureProvider implements ESignatureProvider {

    @Override
    public String providerName() {
        return "TEST_MODE";
    }

    @Override
    public SignatureResult sign(Long dealId, int versionNumber, Long signerUserId, String signerRole, String documentHash) {
        String ref = "TEST-ESIG-D" + dealId + "-V" + versionNumber + "-" + signerRole + "-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return new SignatureResult(providerName(), ref, documentHash);
    }
}
