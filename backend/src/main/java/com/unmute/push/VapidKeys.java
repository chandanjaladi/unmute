package com.unmute.push;

import com.unmute.model.AppSetting;
import com.unmute.repository.AppSettingRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.security.KeyPair;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;

/**
 * The app's VAPID key pair, which identifies it to push services. Taken from
 * {@code unmute.push.public-key} and {@code unmute.push.private-key} (base64url raw keys) when set;
 * otherwise made once and kept in the database, because changing keys would break every subscription.
 */
@Component
public class VapidKeys {

    /** Name of the stored public key. */
    static final String PUBLIC = "vapid.public";
    /** Name of the stored private key. */
    static final String PRIVATE = "vapid.private";

    /** Where generated keys are kept. */
    private final AppSettingRepository settings;
    /** The configured public key, or blank. */
    private final String configuredPublic;
    /** The configured private key, or blank. */
    private final String configuredPrivate;
    /** The key pair, loaded on first use. */
    private volatile KeyPair keys;

    /**
     * Creates the holder.
     *
     * @param settings          where generated keys are kept
     * @param configuredPublic  {@code unmute.push.public-key}, or blank to use stored or new keys
     * @param configuredPrivate {@code unmute.push.private-key}, or blank to use stored or new keys
     */
    public VapidKeys(AppSettingRepository settings,
                     @Value("${unmute.push.public-key:}") String configuredPublic,
                     @Value("${unmute.push.private-key:}") String configuredPrivate) {
        this.settings = settings;
        this.configuredPublic = configuredPublic;
        this.configuredPrivate = configuredPrivate;
    }

    /**
     * The key pair: configured, stored, or newly made and stored.
     *
     * @return the key pair
     */
    @Transactional
    public synchronized KeyPair keyPair() {
        if (keys == null) {
            if (!configuredPublic.isBlank() && !configuredPrivate.isBlank()) {
                keys = WebPushCrypto.keyPairFromRaw(WebPushCrypto.decode(configuredPublic),
                        WebPushCrypto.decode(configuredPrivate));
            } else {
                var pub = settings.findById(PUBLIC);
                var priv = settings.findById(PRIVATE);
                if (pub.isPresent() && priv.isPresent()) {
                    keys = WebPushCrypto.keyPairFromRaw(WebPushCrypto.decode(pub.get().getValue()),
                            WebPushCrypto.decode(priv.get().getValue()));
                } else {
                    keys = WebPushCrypto.newKeyPair();
                    settings.save(new AppSetting(PUBLIC, publicKeyOf(keys)));
                    settings.save(new AppSetting(PRIVATE,
                            WebPushCrypto.b64(WebPushCrypto.rawPrivateKey((ECPrivateKey) keys.getPrivate()))));
                }
            }
        }
        return keys;
    }

    /**
     * The public key as browsers need it to subscribe ({@code applicationServerKey}).
     *
     * @return the 65-byte public key, base64url
     */
    public String publicKey() {
        return publicKeyOf(keyPair());
    }

    /**
     * A key pair's public key, base64url.
     *
     * @param pair the key pair
     * @return its public key
     */
    private static String publicKeyOf(KeyPair pair) {
        return WebPushCrypto.b64(WebPushCrypto.rawPublicKey((ECPublicKey) pair.getPublic()));
    }
}
