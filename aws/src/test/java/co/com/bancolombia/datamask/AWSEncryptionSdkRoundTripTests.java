package co.com.bancolombia.datamask;

import co.com.bancolombia.datamask.aws.cipher.AWSEncryptionSdkCipher;
import co.com.bancolombia.datamask.aws.cipher.AWSEncryptionSdkDecipher;
import co.com.bancolombia.datamask.exceptions.DataMaskException;
import com.amazonaws.encryptionsdk.AwsCrypto;
import com.amazonaws.encryptionsdk.CommitmentPolicy;
import com.amazonaws.encryptionsdk.CryptoAlgorithm;
import com.amazonaws.encryptionsdk.exception.AwsCryptoException;
import com.amazonaws.encryptionsdk.jce.JceMasterKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Uses a real {@link AwsCrypto} and key, configured as in {@code AwsConfiguration}, instead of mocks.
 */
class AWSEncryptionSdkRoundTripTests {

    private static final String NON_ASCII = "José Núñez 1017123456 ñÑ € 日本";

    private final AwsCrypto awsCrypto = AwsCrypto.builder()
            .withCommitmentPolicy(CommitmentPolicy.ForbidEncryptAllowDecrypt)
            .withEncryptionAlgorithm(CryptoAlgorithm.ALG_AES_256_GCM_IV12_TAG16_HKDF_SHA256)
            .build();
    private final JceMasterKey masterKey = masterKey(randomKey());
    private final AWSEncryptionSdkCipher cipher = new AWSEncryptionSdkCipher(awsCrypto, masterKey);
    private final AWSEncryptionSdkDecipher lenient = new AWSEncryptionSdkDecipher(awsCrypto, masterKey);
    private final AWSEncryptionSdkDecipher strict = new AWSEncryptionSdkDecipher(awsCrypto, masterKey, true);

    @Test
    void shouldRoundTripNonAsciiTextInBothModes() {
        String encrypted = cipher.cipher(NON_ASCII);

        assertThat(lenient.decipher(encrypted)).isEqualTo(NON_ASCII);
        assertThat(strict.decipher(encrypted)).isEqualTo(NON_ASCII);
        assertThat(lenient.decipher(cipher.cipher(""))).isEmpty();
    }

    @Test
    void shouldEncryptTheUtf8BytesWhateverTheDefaultCharset() {
        byte[] encrypted = Base64.getDecoder().decode(cipher.cipher(NON_ASCII));

        assertThat(awsCrypto.decryptData(masterKey, encrypted).getResult())
                .isEqualTo(NON_ASCII.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void shouldDecipherTheUtf8BytesWhateverTheDefaultCharset() {
        byte[] encrypted = awsCrypto.encryptData(masterKey, NON_ASCII.getBytes(StandardCharsets.UTF_8)).getResult();

        assertThat(lenient.decipher(Base64.getEncoder().encodeToString(encrypted))).isEqualTo(NON_ASCII);
    }

    @Test
    void shouldReturnNullByDefaultWhenTheCiphertextIsTampered() {
        assertThat(lenient.decipher(tampered(cipher.cipher(NON_ASCII)))).isNull();
    }

    @Test
    void shouldReturnNullByDefaultWithAnotherKey() {
        String encryptedWithAnotherKey = new AWSEncryptionSdkCipher(awsCrypto, masterKey(randomKey()))
                .cipher(NON_ASCII);

        assertThat(lenient.decipher(encryptedWithAnotherKey)).isNull();
    }

    @Test
    void shouldReturnNullByDefaultForAnEmptyValue() {
        assertThat(lenient.decipher("")).isNull();
    }

    @Test
    void shouldKeepTheDefaultBehaviorForInvalidBase64AndNull() {
        assertThatThrownBy(() -> lenient.decipher("not-base64!!")).isExactlyInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> lenient.decipher(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldFailInStrictModeWhenTheCiphertextIsTampered() {
        String tampered = tampered(cipher.cipher(NON_ASCII));

        assertThatThrownBy(() -> strict.decipher(tampered))
                .isExactlyInstanceOf(DataMaskException.class)
                .hasMessage("Could not decipher the value")
                .hasCauseInstanceOf(AwsCryptoException.class);
    }

    @Test
    void shouldFailInStrictModeWithAnotherKey() {
        String encryptedWithAnotherKey = new AWSEncryptionSdkCipher(awsCrypto, masterKey(randomKey()))
                .cipher(NON_ASCII);

        assertThatThrownBy(() -> strict.decipher(encryptedWithAnotherKey))
                .isExactlyInstanceOf(DataMaskException.class)
                .hasCauseInstanceOf(AwsCryptoException.class);
    }

    @Test
    void shouldFailInStrictModeWhenTheCiphertextIsTruncated() {
        byte[] encrypted = Base64.getDecoder().decode(cipher.cipher(NON_ASCII));
        String truncated = Base64.getEncoder().encodeToString(Arrays.copyOf(encrypted, encrypted.length / 2));

        assertThatThrownBy(() -> strict.decipher(truncated)).isExactlyInstanceOf(DataMaskException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-base64!!", "José", "a"})
    void shouldFailInStrictModeForInvalidBase64WithoutEchoingTheValue(String value) {
        assertThatThrownBy(() -> strict.decipher(value))
                .isExactlyInstanceOf(DataMaskException.class)
                .hasMessage("The value to decipher is not valid Base64")
                .hasCauseInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "AAAA", "abc"})
    void shouldFailInStrictModeForValuesThatAreNotCiphertexts(String value) {
        assertThatThrownBy(() -> strict.decipher(value))
                .isExactlyInstanceOf(DataMaskException.class)
                .hasMessage("Could not decipher the value");
    }

    @Test
    void shouldFailInStrictModeForNull() {
        assertThatThrownBy(() -> strict.decipher(null))
                .isExactlyInstanceOf(DataMaskException.class)
                .hasMessage("There is no value to decipher");
    }

    private static String tampered(String encrypted) {
        byte[] bytes = Base64.getDecoder().decode(encrypted);
        bytes[bytes.length - 1] ^= 0x01;
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static byte[] randomKey() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return key;
    }

    private static JceMasterKey masterKey(byte[] key) {
        return JceMasterKey.getInstance(new SecretKeySpec(key, "AES"), "default_context", "", "AES/GCM/NoPadding");
    }
}
