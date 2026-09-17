package D.A.P.ERP.utils;

import D.A.P.ERP.config.AuthProperties;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Encrypts the JWT before it is sent to the client, so token claims cannot be read.
 * Uses AES-GCM with a random IV per token; output is URL-safe Base64 of IV + ciphertext.
 */
@Component
public class EncoderDecoder {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;

    private final SecretKey secretKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public EncoderDecoder(AuthProperties authProperties) {
        this.secretKey = new SecretKeySpec(Base64.getDecoder().decode(authProperties.tokenEncryptionKey()), "AES");
    }

    public String encryptUsingSecretKey(String plainText) {
        try {
            byte[] iv = new byte[IV_LENGTH];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

            byte[] output = ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array();
            return Base64.getUrlEncoder().withoutPadding().encodeToString(output);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not encrypt token", e);
        }
    }

    /**
     * @throws IllegalArgumentException if the text is not a token encrypted with this key
     */
    public String decryptUsingSecretKey(String encryptedText) {
        try {
            byte[] input = Base64.getUrlDecoder().decode(encryptedText);
            if (input.length <= IV_LENGTH) {
                throw new IllegalArgumentException("Encrypted token is too short");
            }

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(TAG_LENGTH_BITS, input, 0, IV_LENGTH));
            byte[] decrypted = cipher.doFinal(input, IV_LENGTH, input.length - IV_LENGTH);

            return new String(decrypted, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Could not decrypt token", e);
        }
    }
}
