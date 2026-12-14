package com.hybridtrack.device.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import org.junit.jupiter.api.Test;

/** Simulates what the browser does with WebCrypto (P-256, SHA-256, P1363 signature, SPKI public key). */
class SignatureVerifierTest {

    private static final byte[] PAYLOAD = "{\"action\":\"PRESENCE\",\"nonce\":\"abc\"}".getBytes(StandardCharsets.UTF_8);

    @Test
    void acceptsValidSignature() throws Exception {
        KeyPair keys = keyPair("secp256r1");
        assertThat(SignatureVerifier.verify(spki(keys), PAYLOAD, sign(keys, PAYLOAD))).isTrue();
    }

    @Test
    void rejectsTamperedPayload() throws Exception {
        KeyPair keys = keyPair("secp256r1");
        String signature = sign(keys, PAYLOAD);
        byte[] tampered = "{\"action\":\"PRESENCE\",\"nonce\":\"abd\"}".getBytes(StandardCharsets.UTF_8);
        assertThat(SignatureVerifier.verify(spki(keys), tampered, signature)).isFalse();
    }

    @Test
    void rejectsSignatureFromAnotherKey() throws Exception {
        KeyPair mine = keyPair("secp256r1");
        KeyPair colleagues = keyPair("secp256r1");
        assertThat(SignatureVerifier.verify(spki(mine), PAYLOAD, sign(colleagues, PAYLOAD))).isFalse();
    }

    @Test
    void rejectsMissingOrGarbageSignature() throws Exception {
        KeyPair keys = keyPair("secp256r1");
        assertThat(SignatureVerifier.verify(spki(keys), PAYLOAD, null)).isFalse();
        assertThat(SignatureVerifier.verify(spki(keys), PAYLOAD, "not-base64!")).isFalse();
    }

    @Test
    void acceptsOnlyP256Keys() throws Exception {
        assertThatThrownBy(() -> SignatureVerifier.parsePublicKey(spki(keyPair("secp384r1"))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SignatureVerifier.parsePublicKey("garbage"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    static KeyPair keyPair(String curve) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec(curve));
        return generator.generateKeyPair();
    }

    static String spki(KeyPair keys) {
        return Base64.getEncoder().encodeToString(keys.getPublic().getEncoded());
    }

    static String sign(KeyPair keys, byte[] payload) throws Exception {
        Signature signer = Signature.getInstance("SHA256withECDSAinP1363Format");
        signer.initSign(keys.getPrivate());
        signer.update(payload);
        return Base64.getEncoder().encodeToString(signer.sign());
    }
}
