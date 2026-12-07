package com.unmute.push;

import org.junit.jupiter.api.Test;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.util.Arrays;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks the Web Push cryptography by playing the browser's part: decrypting a message the way RFC 8291
 * says a browser does, and verifying the VAPID signature with the app's public key.
 */
class WebPushCryptoTests {

    /** Creates the test class; JUnit does this. */
    WebPushCryptoTests() {
    }

    /**
     * A message encrypted for a browser can be decrypted by that browser.
     *
     * @throws Exception if the cryptography fails
     */
    @Test
    void aBrowserCanDecryptWhatWasEncryptedForIt() throws Exception {
        KeyPair browser = WebPushCrypto.newKeyPair();
        byte[] authSecret = new byte[16];
        new java.security.SecureRandom().nextBytes(authSecret);
        byte[] salt = new byte[16];
        new java.security.SecureRandom().nextBytes(salt);
        String uaPublic = WebPushCrypto.b64(WebPushCrypto.rawPublicKey((ECPublicKey) browser.getPublic()));
        byte[] message = "{\"title\":\"Asha asked for you\"}".getBytes(StandardCharsets.UTF_8);

        byte[] body = WebPushCrypto.encrypt(message, uaPublic, WebPushCrypto.b64(authSecret), salt,
                WebPushCrypto.newKeyPair());

        assertThat(decrypt(body, browser, authSecret)).isEqualTo(message);
    }

    /**
     * The VAPID token is a valid ES256 JWT signed by the app's key.
     *
     * @throws Exception if the cryptography fails
     */
    @Test
    void theVapidTokenVerifiesWithThePublicKey() throws Exception {
        KeyPair app = WebPushCrypto.newKeyPair();
        String token = WebPushCrypto.vapidToken("https://fcm.googleapis.com", "mailto:a@example.test", 1_900_000_000L,
                app.getPrivate());
        String[] parts = token.split("\\.");
        assertThat(parts).hasSize(3);
        assertThat(new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8))
                .contains("\"aud\":\"https://fcm.googleapis.com\"");

        byte[] raw = Base64.getUrlDecoder().decode(parts[2]);
        assertThat(raw).hasSize(64);
        Signature verifier = Signature.getInstance("SHA256withECDSAinP1363Format");
        verifier.initVerify(app.getPublic());
        verifier.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
        assertThat(verifier.verify(raw)).isTrue();
    }

    /** Keys survive being written as raw bytes and read back. */
    @Test
    void keysRoundTripThroughRawBytes() {
        KeyPair pair = WebPushCrypto.newKeyPair();
        byte[] pub = WebPushCrypto.rawPublicKey((ECPublicKey) pair.getPublic());
        byte[] priv = WebPushCrypto.rawPrivateKey((java.security.interfaces.ECPrivateKey) pair.getPrivate());
        KeyPair again = WebPushCrypto.keyPairFromRaw(pub, priv);
        assertThat(WebPushCrypto.rawPublicKey((ECPublicKey) again.getPublic())).isEqualTo(pub);
        assertThat(pub).hasSize(65);
        assertThat(priv).hasSize(32);
    }

    /**
     * Decrypts a Web Push body the way a browser does (RFC 8291), independently of the code under test
     * where it can be: the header is parsed here and the keys derived step by step.
     *
     * @param body       the encrypted body
     * @param browser    the browser's key pair
     * @param authSecret the browser's auth secret
     * @return the message
     * @throws Exception if decryption fails, which means the encryption is wrong
     */
    private static byte[] decrypt(byte[] body, KeyPair browser, byte[] authSecret) throws Exception {
        ByteBuffer in = ByteBuffer.wrap(body);
        byte[] salt = new byte[16];
        in.get(salt);
        int recordSize = in.getInt();
        assertThat(recordSize).isEqualTo(4096);
        byte[] asPublic = new byte[in.get() & 0xff];
        in.get(asPublic);
        byte[] ciphertext = new byte[in.remaining()];
        in.get(ciphertext);

        KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
        agreement.init(browser.getPrivate());
        agreement.doPhase(WebPushCrypto.publicKeyFromRaw(asPublic), true);
        byte[] ecdh = agreement.generateSecret();
        byte[] uaPublic = WebPushCrypto.rawPublicKey((ECPublicKey) browser.getPublic());

        byte[] keyInfo = WebPushCrypto.concat("WebPush: info".getBytes(StandardCharsets.US_ASCII), new byte[]{0},
                uaPublic, asPublic);
        byte[] ikm = WebPushCrypto.hkdf(authSecret, ecdh, keyInfo, 32);
        byte[] cek = WebPushCrypto.hkdf(salt, ikm, "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII), 16);
        byte[] nonce = WebPushCrypto.hkdf(salt, ikm, "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), 12);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
        byte[] padded = cipher.doFinal(ciphertext);
        // The last record ends with the 0x02 delimiter (then optional zero padding).
        int end = padded.length - 1;
        while (padded[end] == 0) {
            end--;
        }
        assertThat(padded[end]).isEqualTo((byte) 2);
        assertThat(new BigInteger(1, asPublic).signum()).isPositive();
        return Arrays.copyOf(padded, end);
    }
}
