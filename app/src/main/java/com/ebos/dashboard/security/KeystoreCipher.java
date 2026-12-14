package com.ebos.dashboard.security;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * AES-256-GCM with a key that never leaves the Android Keystore (hardware-backed where the
 * device has it). Output layout: [1 byte IV length][IV][ciphertext+tag].
 */
public final class KeystoreCipher {

    public static final class SecureStorageException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public SecureStorageException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    private static final String PROVIDER = "AndroidKeyStore";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int TAG_BITS = 128;

    private final String alias;

    public KeystoreCipher(String alias) {
        this.alias = alias;
    }

    public byte[] encrypt(byte[] plain) {
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key());
            byte[] iv = cipher.getIV();
            byte[] ct = cipher.doFinal(plain);
            return ByteBuffer.allocate(1 + iv.length + ct.length)
                    .put((byte) iv.length).put(iv).put(ct).array();
        } catch (Exception e) {
            throw new SecureStorageException("Encryption failed", e);
        }
    }

    public byte[] decrypt(byte[] blob) {
        try {
            ByteBuffer buf = ByteBuffer.wrap(blob);
            int ivLen = buf.get() & 0xFF;
            byte[] iv = new byte[ivLen];
            buf.get(iv);
            byte[] ct = new byte[buf.remaining()];
            buf.get(ct);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, iv));
            return cipher.doFinal(ct);
        } catch (Exception e) {
            throw new SecureStorageException("Decryption failed (key missing or data corrupt)", e);
        }
    }

    private synchronized SecretKey key() throws GeneralSecurityException, java.io.IOException {
        KeyStore ks = KeyStore.getInstance(PROVIDER);
        ks.load(null);
        if (!ks.containsAlias(alias)) {
            KeyGenerator gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER);
            gen.init(new KeyGenParameterSpec.Builder(alias,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build());
            return gen.generateKey();
        }
        return (SecretKey) ks.getKey(alias, null);
    }

    /** Deletes the key. Anything encrypted with it becomes unreadable. */
    public void deleteKey() {
        try {
            KeyStore ks = KeyStore.getInstance(PROVIDER);
            ks.load(null);
            if (ks.containsAlias(alias)) {
                ks.deleteEntry(alias);
            }
        } catch (Exception ignored) {
            // nothing more can be done
        }
    }
}
