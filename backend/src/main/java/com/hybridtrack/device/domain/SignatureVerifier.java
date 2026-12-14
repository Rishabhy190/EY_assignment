package com.hybridtrack.device.domain;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * Verifies ECDSA P-256 / SHA-256 signatures produced by the browser's WebCrypto API.
 *
 * <p>WebCrypto emits signatures in IEEE P1363 format (raw {@code r || s}, 64 bytes) rather than the
 * DER encoding Java uses by default, hence {@code SHA256withECDSAinP1363Format}. Public keys arrive
 * as base64 SPKI, which is exactly what {@code crypto.subtle.exportKey("spki", ...)} produces.
 */
public final class SignatureVerifier {

    private static final String ALGORITHM = "SHA256withECDSAinP1363Format";

    private SignatureVerifier() {
    }

    /** Parses and validates a base64 SPKI public key; only EC P-256 keys are accepted. */
    public static PublicKey parsePublicKey(String base64Spki) {
        try {
            byte[] der = Base64.getDecoder().decode(base64Spki);
            PublicKey key = KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(der));
            if (!(key instanceof ECPublicKey ec) || ec.getParams().getCurve().getField().getFieldSize() != 256) {
                throw new IllegalArgumentException("Only EC P-256 keys are accepted");
            }
            return key;
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid public key", e);
        }
    }

    /** True only if {@code base64Signature} is a valid signature of {@code payload} by the given key. */
    public static boolean verify(String base64Spki, byte[] payload, String base64Signature) {
        if (base64Signature == null || base64Signature.isBlank()) {
            return false;
        }
        try {
            Signature verifier = Signature.getInstance(ALGORITHM);
            verifier.initVerify(parsePublicKey(base64Spki));
            verifier.update(payload);
            return verifier.verify(Base64.getDecoder().decode(base64Signature));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            return false;
        }
    }
}
