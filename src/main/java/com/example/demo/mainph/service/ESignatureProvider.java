package com.example.demo.mainph.service;

/**
 * Replaceable e-signature provider interface.
 * Default implementation runs in TEST_MODE; swap bean for DocuSign/SignDesk/Leegality in production.
 */
public interface ESignatureProvider {

    record SignatureResult(String providerName, String referenceId, String documentHash) {}

    String providerName();

    SignatureResult sign(Long dealId, int versionNumber, Long signerUserId, String signerRole, String documentHash);
}
