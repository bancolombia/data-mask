package co.com.bancolombia.datamask.aws.cipher;

import co.com.bancolombia.datamask.cipher.DataDecipher;
import co.com.bancolombia.datamask.exceptions.DataMaskException;
import com.amazonaws.encryptionsdk.AwsCrypto;
import com.amazonaws.encryptionsdk.exception.AwsCryptoException;
import com.amazonaws.encryptionsdk.jce.JceMasterKey;
import lombok.extern.java.Log;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Deciphers values written by {@link AWSEncryptionSdkCipher} and returns them as UTF-8 text.
 * <p>
 * By default, a value that cannot be deciphered (wrong key, tampered or corrupted ciphertext) is logged and returned
 * as {@code null}, so the field is read as {@code null}. With {@code failOnError}, every failure, including a value
 * that is not valid Base64 or a {@code null} value, throws a {@link DataMaskException} instead. The exception message
 * never contains the value.
 */
@Log
public class AWSEncryptionSdkDecipher implements DataDecipher {

    private final AwsCrypto awsCrypto;
    private final JceMasterKey masterKeyProvider;
    private final boolean failOnError;

    /**
     * Returns {@code null} when a value cannot be deciphered, as in previous versions.
     */
    public AWSEncryptionSdkDecipher(AwsCrypto awsCrypto, JceMasterKey masterKeyProvider) {
        this(awsCrypto, masterKeyProvider, false);
    }

    /**
     * @param failOnError {@code true} to throw a {@link DataMaskException} when a value cannot be decoded or
     *                    deciphered; {@code false} to return {@code null}, as in previous versions
     */
    public AWSEncryptionSdkDecipher(AwsCrypto awsCrypto, JceMasterKey masterKeyProvider, boolean failOnError) {
        this.awsCrypto = awsCrypto;
        this.masterKeyProvider = masterKeyProvider;
        this.failOnError = failOnError;
    }

    @Override
    public String decipher(String inputCipherData) {
        return failOnError ? decipherOrFail(inputCipherData) : decipherOrNull(inputCipherData);
    }

    private String decipherOrNull(String inputCipherData) {
        var decodedCipherData = Base64.getDecoder().decode(inputCipherData);
        try {
            return decrypt(decodedCipherData);
        } catch (AwsCryptoException e) {
            log.severe("Could not decipher a value, returning null: " + e);
            return null;
        }
    }

    private String decipherOrFail(String inputCipherData) {
        if (inputCipherData == null) {
            throw new DataMaskException("There is no value to decipher", null);
        }
        byte[] decodedCipherData;
        try {
            decodedCipherData = Base64.getDecoder().decode(inputCipherData);
        } catch (IllegalArgumentException e) {
            throw new DataMaskException("The value to decipher is not valid Base64", e);
        }
        try {
            return decrypt(decodedCipherData);
        } catch (RuntimeException e) {
            throw new DataMaskException("Could not decipher the value", e);
        }
    }

    private String decrypt(byte[] decodedCipherData) {
        return new String(awsCrypto.decryptData(masterKeyProvider, decodedCipherData).getResult(),
                StandardCharsets.UTF_8);
    }

}
