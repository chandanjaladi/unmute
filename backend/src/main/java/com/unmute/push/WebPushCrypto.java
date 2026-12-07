package com.unmute.push;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.*;
import java.util.Arrays;
import java.util.Base64;

/**
 * The cryptography Web Push needs, using only the JDK:
 * <ul>
 *   <li>encrypting a message so only one browser can read it (RFC 8291, "aes128gcm");</li>
 *   <li>signing the VAPID token that tells the push service who's sending (RFC 8292, ES256).</li>
 * </ul>
 * All keys are on the P-256 curve.
 */
public final class WebPushCrypto {

    /** Record size written into the message header; one record holds the whole (small) message. */
    private static final int RECORD_SIZE = 4096;

    /** Not instantiable: only static helpers. */
    private WebPushCrypto() {
    }

    /**
     * Makes a new P-256 key pair.
     *
     * @return the key pair
     */
    public static KeyPair newKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec("secp256r1"));
            return generator.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("P-256 is always available", e);
        }
    }

    /**
     * Encrypts a message for one browser (RFC 8291). The result is the request body to send to the
     * browser's push service, with {@code Content-Encoding: aes128gcm}.
     *
     * @param plaintext   the message
     * @param uaPublicB64 the browser's public key ({@code p256dh}), base64url
     * @param authB64     the browser's auth secret, base64url
     * @param salt        16 random bytes; a fresh value for every message
     * @param serverKeys  a fresh P-256 key pair for this message
     * @return the encrypted body: header (salt, record size, server public key) then ciphertext
     */
    public static byte[] encrypt(byte[] plaintext, String uaPublicB64, String authB64, byte[] salt, KeyPair serverKeys) {
        try {
            byte[] uaPublic = decode(uaPublicB64);
            byte[] authSecret = decode(authB64);
            byte[] asPublic = rawPublicKey((ECPublicKey) serverKeys.getPublic());

            KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
            agreement.init(serverKeys.getPrivate());
            agreement.doPhase(publicKeyFromRaw(uaPublic), true);
            byte[] ecdhSecret = agreement.generateSecret();

            // IKM = HKDF(auth_secret, ecdh_secret, "WebPush: info" || 0x00 || ua_public || as_public, 32)
            byte[] keyInfo = concat("WebPush: info".getBytes(StandardCharsets.US_ASCII), new byte[]{0}, uaPublic, asPublic);
            byte[] ikm = hkdf(authSecret, ecdhSecret, keyInfo, 32);
            byte[] cek = hkdf(salt, ikm, concat("Content-Encoding: aes128gcm".getBytes(StandardCharsets.US_ASCII), new byte[]{0}), 16);
            byte[] nonce = hkdf(salt, ikm, concat("Content-Encoding: nonce".getBytes(StandardCharsets.US_ASCII), new byte[]{0}), 12);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
            // The 0x02 delimiter marks the last (and only) record.
            byte[] ciphertext = cipher.doFinal(concat(plaintext, new byte[]{2}));

            ByteBuffer header = ByteBuffer.allocate(16 + 4 + 1 + asPublic.length);
            header.put(salt).putInt(RECORD_SIZE).put((byte) asPublic.length).put(asPublic);
            return concat(header.array(), ciphertext);
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Couldn't encrypt for this browser: " + e.getMessage(), e);
        }
    }

    /**
     * Makes the VAPID token for one push service (RFC 8292): a JWT signed with ES256.
     *
     * @param audience   the push service's origin, such as {@code https://fcm.googleapis.com}
     * @param subject    a contact for the push service, such as {@code mailto:...} or the app's address
     * @param expiresAt  when the token expires, in seconds since 1970 (at most 24 hours ahead)
     * @param privateKey the app's VAPID private key
     * @return the token
     */
    public static String vapidToken(String audience, String subject, long expiresAt, PrivateKey privateKey) {
        String header = b64("{\"typ\":\"JWT\",\"alg\":\"ES256\"}".getBytes(StandardCharsets.UTF_8));
        String claims = b64(("{\"aud\":\"" + audience + "\",\"exp\":" + expiresAt + ",\"sub\":\"" + subject + "\"}")
                .getBytes(StandardCharsets.UTF_8));
        String signingInput = header + "." + claims;
        try {
            Signature signature = Signature.getInstance("SHA256withECDSA");
            signature.initSign(privateKey);
            signature.update(signingInput.getBytes(StandardCharsets.US_ASCII));
            return signingInput + "." + b64(derToRaw(signature.sign()));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Couldn't sign the VAPID token", e);
        }
    }

    /**
     * A public key as the 65 uncompressed bytes browsers and push services use (0x04, x, y).
     *
     * @param key the key
     * @return the bytes
     */
    public static byte[] rawPublicKey(ECPublicKey key) {
        byte[] x = fixed(key.getW().getAffineX(), 32);
        byte[] y = fixed(key.getW().getAffineY(), 32);
        return concat(new byte[]{4}, x, y);
    }

    /**
     * A private key as its 32-byte scalar.
     *
     * @param key the key
     * @return the bytes
     */
    public static byte[] rawPrivateKey(ECPrivateKey key) {
        return fixed(key.getS(), 32);
    }

    /**
     * Rebuilds a key pair from its raw bytes.
     *
     * @param rawPublic  the 65-byte uncompressed public key
     * @param rawPrivate the 32-byte private scalar
     * @return the key pair
     */
    public static KeyPair keyPairFromRaw(byte[] rawPublic, byte[] rawPrivate) {
        try {
            ECParameterSpec params = ((ECPublicKey) newKeyPair().getPublic()).getParams();
            PrivateKey priv = KeyFactory.getInstance("EC")
                    .generatePrivate(new ECPrivateKeySpec(new BigInteger(1, rawPrivate), params));
            return new KeyPair(publicKeyFromRaw(rawPublic), priv);
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Not a valid P-256 key", e);
        }
    }

    /**
     * Rebuilds a public key from its 65 uncompressed bytes.
     *
     * @param raw the bytes (0x04, x, y)
     * @return the key
     * @throws GeneralSecurityException if the bytes aren't a point on P-256
     */
    public static ECPublicKey publicKeyFromRaw(byte[] raw) throws GeneralSecurityException {
        if (raw.length != 65 || raw[0] != 4) {
            throw new InvalidKeySpecException("Expected a 65-byte uncompressed P-256 point");
        }
        ECParameterSpec params = ((ECPublicKey) newKeyPair().getPublic()).getParams();
        ECPoint point = new ECPoint(new BigInteger(1, Arrays.copyOfRange(raw, 1, 33)),
                new BigInteger(1, Arrays.copyOfRange(raw, 33, 65)));
        return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(point, params));
    }

    /**
     * HKDF with SHA-256 (RFC 5869), for outputs up to 32 bytes: extract then one expand step.
     *
     * @param salt   the salt
     * @param ikm    the input key material
     * @param info   the context
     * @param length how many bytes to return, at most 32
     * @return the derived bytes
     * @throws GeneralSecurityException if HMAC-SHA-256 isn't available
     */
    static byte[] hkdf(byte[] salt, byte[] ikm, byte[] info, int length) throws GeneralSecurityException {
        byte[] prk = hmac(salt, ikm);
        return Arrays.copyOf(hmac(prk, concat(info, new byte[]{1})), length);
    }

    /**
     * HMAC-SHA-256.
     *
     * @param key  the key
     * @param data the data
     * @return the 32-byte MAC
     * @throws GeneralSecurityException if HMAC-SHA-256 isn't available
     */
    private static byte[] hmac(byte[] key, byte[] data) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data);
    }

    /**
     * Converts a DER-encoded ECDSA signature (what Java produces) to the 64-byte r||s form JWTs use.
     *
     * @param der the DER signature
     * @return r and s, 32 bytes each
     */
    static byte[] derToRaw(byte[] der) {
        // SEQUENCE { INTEGER r, INTEGER s }
        int offset = 2;
        if ((der[1] & 0xff) > 0x80) {
            offset += (der[1] & 0x7f);
        }
        int rLength = der[offset + 1];
        byte[] r = Arrays.copyOfRange(der, offset + 2, offset + 2 + rLength);
        offset += 2 + rLength;
        int sLength = der[offset + 1];
        byte[] s = Arrays.copyOfRange(der, offset + 2, offset + 2 + sLength);
        return concat(fixed(new BigInteger(1, r), 32), fixed(new BigInteger(1, s), 32));
    }

    /**
     * A non-negative number as exactly {@code length} big-endian bytes.
     *
     * @param value  the number
     * @param length the byte length
     * @return the bytes, left-padded with zeros
     */
    private static byte[] fixed(BigInteger value, int length) {
        byte[] bytes = value.toByteArray();
        if (bytes.length == length) {
            return bytes;
        }
        byte[] out = new byte[length];
        int copy = Math.min(bytes.length, length);
        System.arraycopy(bytes, bytes.length - copy, out, length - copy, copy);
        return out;
    }

    /**
     * Joins byte arrays.
     *
     * @param parts the arrays, in order
     * @return them end to end
     */
    static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            out.writeBytes(part);
        }
        return out.toByteArray();
    }

    /**
     * Base64url without padding, as Web Push uses.
     *
     * @param bytes the bytes
     * @return the text
     */
    public static String b64(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Reads base64url, with or without padding (browsers vary).
     *
     * @param text the text
     * @return the bytes
     */
    public static byte[] decode(String text) {
        return Base64.getUrlDecoder().decode(text.replace('+', '-').replace('/', '_').replace("=", ""));
    }
}
