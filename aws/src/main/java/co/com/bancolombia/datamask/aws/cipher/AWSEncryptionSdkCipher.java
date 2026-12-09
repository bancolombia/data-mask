package co.com.bancolombia.datamask.aws.cipher;

import co.com.bancolombia.datamask.cipher.DataCipher;
import com.amazonaws.encryptionsdk.AwsCrypto;
import com.amazonaws.encryptionsdk.jce.JceMasterKey;
import lombok.RequiredArgsConstructor;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

@RequiredArgsConstructor
public class AWSEncryptionSdkCipher implements DataCipher {

    private final AwsCrypto awsCrypto;
    private final JceMasterKey masterKeyProvider;

    /**
     * Encrypts the UTF-8 bytes of {@code inputData}, whatever the default charset of the JVM, and returns them as
     * Base64.
     */
    @Override
    public String cipher(String inputData) {
        var cipherText = awsCrypto.encryptData(masterKeyProvider, inputData.getBytes(StandardCharsets.UTF_8))
                .getResult();
        return Base64.getEncoder().encodeToString(cipherText);
    }

}
