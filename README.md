# Data Masking Utility

[code-of-conduct]: CODE_OF_CONDUCT.md

[contributing]: CONTRIBUTING.md

[encryption_context]: https://aws.amazon.com/blogs/security/how-to-protect-the-integrity-of-your-encrypted-data-by-using-aws-key-management-service-and-encryptioncontext/

![Maven Central Version](https://img.shields.io/maven-central/v/com.github.bancolombia/data-mask-core)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=bancolombia_data-mask&metric=alert_status)](https://sonarcloud.io/dashboard?id=bancolombia_data-mask)
[![Maintainability Rating](https://sonarcloud.io/api/project_badges/measure?project=bancolombia_data-mask&metric=sqale_rating)](https://sonarcloud.io/dashboard?id=bancolombia_data-mask)
[![Reliability Rating](https://sonarcloud.io/api/project_badges/measure?project=bancolombia_data-mask&metric=reliability_rating)](https://sonarcloud.io/dashboard?id=bancolombia_data-mask)
[![Security Rating](https://sonarcloud.io/api/project_badges/measure?project=bancolombia_data-mask&metric=security_rating)](https://sonarcloud.io/dashboard?id=bancolombia_data-mask)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=bancolombia_data-mask&metric=coverage)](https://sonarcloud.io/dashboard?id=bancolombia_data-mask)
[![Bugs](https://sonarcloud.io/api/project_badges/measure?project=bancolombia_data-mask&metric=bugs)](https://sonarcloud.io/dashboard?id=bancolombia_data-mask)
[![Code Smells](https://sonarcloud.io/api/project_badges/measure?project=bancolombia_data-mask&metric=code_smells)](https://sonarcloud.io/dashboard?id=bancolombia_data-mask)
[![Scorecards supply-chain security](https://github.com/bancolombia/data-mask/actions/workflows/scorecards-analysis.yml/badge.svg)](https://github.com/bancolombia/data-mask/actions/workflows/scorecards-analysis.yml)

Utility library to use with Jackson-Databind to provide custom
POJO/JSON serialization and deserialization aiming to protect
sensitive data via masking with additional encrypting-decrypting.

# How to use

| Version | Spring Boot | Jackson | Java | Status     |
|---------|-------------|---------|------|------------|
| 2.x.x   | 4.x.x       | 3.x     | 17+  | Supported  |
| 1.x.x   | 3.x.x       | 2.x     | 17+  | Deprecated |

# Getting Started

Using a customized Object Mapper you can:

- Perform Masking on string members of an object

    - Scenario: masking a credit card number when serializing to json.

      ```java
      public class Customer {     
      
          @Mask(rightVisible=4)
          public String creditCardNumber;
      
      }
      
      Customer c = new Customer();
      c.creditCardNumber = "1111222233334444";
      String json = objectMapper.writeValueAsString(c);
      
      assert json.equals("{ \"creditCardNumber\": \"***************4444\"}")
      ```

- Encrypting:

  Converting string members of an object into a pair of masked an ecrypted values.

    - As an composite String:

      ```java
      public class Customer {     
      
          @Mask(rightVisible=4, queryOnly=false)
          public String creditCardNumber;
      
      }
  
      Customer c = new Customer();
      c.creditCardNumber = "1111222233334444";
      String json = objectMapper.writeValueAsString(c);
      
      assert json.equals("{
        \"creditCardNumber\": \"masked_pair=***************4444|<credit card encrypted value>\"
      }")
      ```

    - Or as Json Object.

      ```java
      public class Customer {     
      
          @Mask(rightVisible=4, queryOnly=false, format=DataMaskingConstants.ENCRYPTION_AS_OBJECT)
          public String creditCardNumber;
      
      }
  
      Customer c = new Customer();
      c.creditCardNumber = "1111222233334444";
      
      String json = objectMapper.writeValueAsString(c);
      
      assert json.equals("{
        \"creditCardNumber\": {
          \"masked\": \"***************4444\",
          \"enc\": \"<credit card encrypted value>\"
        }
      }")
      ```


- Decrypting: Reverting an encrypted string/json input value to its original plain value.

    - Having a JSON with a composite string value:

      ```java
      String json = "{
        \"creditCardNumber\": \"masked_pair=***************4444|<credit card encrypted value>\"
      }";
      
      Customer c = objectMapper.readValue(json, Customer.class);
      
      assert c.creditCardNumber.equals("1111222233334444");
      ```

    - Having a JSON with an Object value:

      ```java
      String json = "{
        \"creditCardNumber\": {
          \"masked": \"***************4444\",
          \"enc": \"<credit card encrypted value>\"
        }
      }";
    
      Customer c = objectMapper.readValue(json, Customer.class);
      
      assert c.creditCardNumber.equals("1111222233334444");
      ```

## Installing

```gradle
implementation 'com.github.bancolombia:data-mask-core:<version>'
```

This library depends on:

- `org.apache.commons:commons-lang3`
- `tools.jackson.core:jackson-databind`

## Using Data-Mask

### A. Implement Cipher and Decipher interfaces

This library defines two interfaces: `DataCipher` and `DataDecipher` which are used in the encryption/decryption
processes.

User of this library must define implementation for both interfaces.

Both implementations must be thread-safe. The `MaskingObjectMapper` shares a single instance of each one across all
the threads that serialize or deserialize with it, so `cipher` and `decipher` are called concurrently. Avoid mutable
state, or protect it, and do not share non-thread-safe objects such as `javax.crypto.Cipher` between calls.

Dummy Example:

```java
var dummyCipher = new DataCipher() {
    @Override
    public String cipher(String plainData) {
        return "the encrypted value";
    }
};

var dummyDecipher = new DataDecipher() {
    @Override
    public String decipher(String encryptedData) {
        return "the plain value";
    }
};

```

### B. Declare the customized Object Mapper.

This library defines a custom `ObjectMapper` in order to provide the masking and unmasking functionality, and takes
as constructor arguments, the implementations of both `DataCipher` and `DataDecipher` interfaces.

```java
    public ObjectMapper objectMapper(DataCipher someCipherImpl, DataDecipher someDecipherImpl) {
    return new MaskingObjectMapper(someCipherImpl, someDecipherImpl);
}
```

### C. Decorate POJOs

Members to be masked/encrypted should be annotated with `@Mask`, eg:

```java

@Data
@AllArgsConstructor
@NoArgsConstructor
public static class Customer {
    private String name;

    @Mask(leftVisible = 3, rightVisible = 4)
    private String email;

    @Mask(rightVisible = 4, queryOnly = TransformationType.ALL, format = DataMaskingConstants.ENCRYPTION_AS_OBJECT)
    private String creditCardNumber;
}
````

`@Mask` can also be placed on a getter or a setter, which is useful when the class has no field to annotate, such as
Kotlin properties (`@get:Mask`) or entity views. Jackson merges the annotations of a property's field, getter, setter
and constructor parameter, so `@Mask` on any of them configures the whole property in both directions, exactly as on
the field: serialization masks the value, and deserialization deciphers it only when `queryOnly` is
`TransformationType.ALL` or `TransformationType.ONLY_CIPHER`. The annotated member must be a `String`, and the method
must be a getter or setter that Jackson uses for the property (for example `getCard()` or `setCard(String)`).
`MaskingObjectMapper` checks this instead of ignoring a misplaced annotation: the first time it serializes a class, it
fails on any `@Mask` method without parameters that is not a getter, and the first time it deserializes one, on any
`@Mask` method with one parameter that is not a setter. A method with the other parameter count is not checked in that
direction, so a misplaced annotation on a class used in only one direction can go undetected.
This check comes from `MaskAccessorModule`: if you build your own mapper with `MaskAnnotationIntrospector` and
`UnmaskAnnotationIntrospector` instead of `MaskingObjectMapper`, register `new MaskAccessorModule()` as well.

__Anotation Properties__

| Attribute    | Default value     | Description                                                                                                                                                                                                                                                                                                                                                                     |
|--------------|-------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| leftVisible  | 0                 | Masking: how many characters should remain visible on left. Example: Hello******                                                                                                                                                                                                                                                                                                |
| rightVisible | 0                 | Masking: how many characters should remain visible on right Example: *****World                                                                                                                                                                                                                                                                                                 |
|              |                   | Values that are not longer than `leftVisible + rightVisible` are masked entirely (`1234` with `leftVisible = 2, rightVisible = 2` is written as `****`), and with `ALL` they are also encrypted. Blank values are written as is.                                                                                                                                                |
| queryOnly    | ONLY_MASK         | `TransformationType.ONLY_MASK`: serialization generates the masked value only, and deserialization leaves the value as is.                                                                                                                                                                                                                                                      |
|              |                   | `TransformationType.ALL`: serialization generates the masked value and the encrypted value, and deserialization deciphers it.                                                                                                                                                                                                                                                   |
|              |                   | `TransformationType.ONLY_CIPHER`: serialization generates the encrypted value only, and deserialization deciphers it.                                                                                                                                                                                                                                                           |
| format       | ENCRYPTION_INLINE | Describes how masked and encrypted data should be serialized. Using `ENCRYPTION_INLINE` means masked and encrypted values together are serialized as string: `masked_pair=<masked_value>\|<encrypted_value>`. The value is split on the last `\|`, so the masked value may contain `\|`, but the encrypted value returned by the `DataCipher` must not (Base64 output is safe). |
|              |                   | Using `ENCRYPTION_AS_OBJECT`, means masked and encrypted values are serialized as a json object, with no restriction on the characters of either value.                                                                                                                                                                                                                         |
| isMultiMask  | false             | `true`: Enhanced the data masking capability to be dynamic using the separator property to identify each word separately and allowing masking each one.  Example: H**** w****<br/> `false`: The dynamic data masking is not allowed and the behavior will be as before  Example: Hello******. <br/> **optional**                                                                | 
| separator    | " "               | With this property you can define the divisor character to use the multimask capability <br/> **optional**                                                                                                                                                                                                                                                                      | 
| isEmail      | false             | `true`: only the part before the last `@` is masked, with `leftVisible` and `rightVisible`, and the domain is kept. Example: `jo*****e@x.com` for `john.doe@x.com` with `leftVisible = 2, rightVisible = 1`. A value without `@` is masked as a whole.                                                                                                                          |

### D. Use Custom ObjectMapper

Use the custom `ObjectMapper`, so, having this example of annotated class:

```java

@Data
@AllArgsConstructor
@NoArgsConstructor
public class Customer {
    private String name;

    @Mask(leftVisible = 3, rightVisible = 4)
    private String email;

    @Mask(rightVisible = 4, queryOnly = TransformationType.ALL, format = DataMaskingConstants.ENCRYPTION_AS_OBJECT)
    private String creditCardNumber;
}
````

__Serializing Process__

An instance of example `Customer` annotated class:

```java
    Customer customer = new Customer("Jhon Doe",
        "jhon.doe123@someservice.com",
        "4444555566665678");
```

Should be serialized as JSON like this:

```java
String json = mapper.writeValueAsString(customer);
```

```json
{
  "name": "Jhon Doe",
  "email": "Jho**************.com",
  "creditCardNumber": {
    "masked": "************5678",
    "enc": "dGhpcyBzaG91bGQgYmUgYW4gZWNyeXB0ZWQgdmFsdWUK"
  }
}
```

__Deserializing Process__

The deserialization process should construct an instance of the example `Customer`
with is `creditCardNumber`property in plain text.

```java
String json = "{\n" +
        "\"name\": \"Jhon Doe\",\n" +
        "\"email\": \"Jho**************.com\",\n" +
        "\"creditCardNumber\": {\n" +
        "\"masked\": \"************5678\",\n" +
        "\"enc\": \"dGhpcyBzaG91bGQgYmUgYW4gZWNyeXB0ZWQgdmFsdWUK\"\n" +
        "}\n" +
        "}";

Customer customer = mapper.readValue(json, Customer.class);

assertEquals("4444555566665678",customer.creditCardNumber());
```

### E. Using library without POJO model

- **Transformation of Json**

The library offers a funtionability for transform JSON without a model known. The transformations supported are
Cyphering, Decyphering and Masking.

**DISCLAIMER**: This require high computer resources because it looping over JSON searching specific fields that we
configurate.

- *How to configure specific field for cypher from JSON?*

![](https://i.imgur.com/cYmrxtI.png)

- *How to configure specific field for masking from JSON?*

![](https://i.imgur.com/7ZYWmPu.png)

- How to decypher a JSON previously cyphered?

![](https://i.imgur.com/insoc94.png)

**1)** Transforming *obj(Any Json)* with specific configuration explained in previos answers

**2)** Getting original *obj* previosly transformed

- Can I use cyphering and masking in only one search?

![](https://i.imgur.com/SeiaFYj.png)

# AWS SDK integration

This library offers a concrete implementation for the `DataCipher` and `DataDecipher` interfaces
called `data-mask-aws` which provides via the **Aws crypto SDK** and Secrets Manager for
the encryption and decryption functionality.

**Cloud Dependencies**:

- Secrets Manager for storing the symmetric key to configure the local AWS Crypto SDK

## Using

```gradle
implementation 'com.github.bancolombia:data-mask-aws:<version>'
```

### Additional configuration

Passed via configuration `application.properties` or `application.yaml`

| Attribute                             | Default value     | Description                                                                                                                                                                                                                                                                                                                      |
|---------------------------------------|-------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| secrets.dataMaskKey                   |                   | Name of the secret that holds the symmetric key in AWS Secrets manager. <br> Encryption key for data-masking should be at least 16 bytes. Other lengths supported                     for AES encryption are 24 and 32 bytes. Any given key greater than 16 bytes, and not multiple of 16,  will be derived from first 16 bytes. |
| dataMask.encryptionContext            | "default_context" | (Optional) The context for additional protection of the encrypted data. See [Usage of Encryption contexts][encryption_context].                                                                                                                                                                                                  |
| dataMask.keyId                        | [blank]           | (Optional) The key Id                                                                                                                                                                                                                                                                                                            |
| dataMask.failOnDecipherError          | false             | (Optional) `true` to throw a `DataMaskException` when a value cannot be deciphered. See [Decryption failures](#decryption-failures).                                                                                                                                                                                            |
| adapters.aws.secrets-manager.region   |                   | (Required) Region for the Secrets Manager service                                                                                                                                                                                                                                                                                           |
| adapters.aws.secrets-manager.endpoint |                   | (Optional) for local dev only                                                                                                                                                                                                                                                                                                    |

### Decryption failures

By default, `AWSEncryptionSdkDecipher` logs a value it cannot decipher (wrong key, tampered or corrupted ciphertext)
and returns `null`, so the field is read as `null` and deserialization goes on. A value that is not valid Base64 throws
an `IllegalArgumentException`.

With `dataMask.failOnDecipherError=true`, or `new AWSEncryptionSdkDecipher(awsCrypto, masterKey, true)`, every failure,
invalid Base64 and `null` values included, throws a `DataMaskException`, so a tampered value never looks like an empty
field. The exception message does not contain the value. Records encrypted with a previous key then fail to
deserialize instead of having that field `null`.

### Character encoding

`AWSEncryptionSdkCipher` encrypts the UTF-8 bytes of the value, and `AWSEncryptionSdkDecipher` reads the deciphered
bytes as UTF-8, whatever the default charset of the JVM. Earlier versions used the default charset, which is UTF-8 on
Java 18 and later, and on most Linux servers with Java 17. Values with non-ASCII characters encrypted with Java 17 in a
JVM whose default charset is not UTF-8 (for example `windows-1252` on Windows, or `US-ASCII` with `LANG=C`) are read
differently: values encrypted with `US-ASCII` already lost those characters when they were encrypted.

### Spring configuration

`AwsAutoConfiguration` is a Spring Boot auto-configuration: adding the dependency and setting `secrets.dataMaskKey`
registers the `DataCipher` and `DataDecipher` beans. Any value of `secrets.dataMaskKey`, `false` included, enables
them. Without `secrets.dataMaskKey`, no bean is registered. A blank
`secrets.dataMaskKey` stops startup when this library's ciphers are created, which is at startup unless
`spring.main.lazy-initialization` is `true` or the application defines its own ciphers. Applications whose base package
is `co.com.bancolombia` also use auto-configuration: neither `AwsAutoConfiguration` nor `AwsConfiguration` has a
stereotype annotation, so component scanning never picks them up, even without the exclude filter of Spring Boot.

- With auto-configuration, `DataCipher` and `DataDecipher` beans defined by the application take precedence over the
  ones of this library. Define both: if the application defines only one of them, this library registers neither,
  since an AWS bean paired with the application one could not read the values written by the other.
- The Secrets Manager client (`secretManagerSyncConnectorForDataMasking`), the `SecretKey`, the `JceMasterKey` and the
  `AwsCrypto` of this library are internal: they are not injected by type into the application, so they don't
  conflict with beans of the same type, and they are created only when this library's ciphers need them. Their bean
  names (`dataMaskEncryptionKey`, `dataMaskMasterKey` and `dataMaskAwsCrypto`) don't clash with application beans.
  To inject one of them, name it with `@Qualifier`, for example `@Qualifier("dataMaskAwsCrypto") AwsCrypto awsCrypto`.

Auto-configuration is the recommended setup, so remove `@Import(AwsConfiguration.class)` if your application has it.
Import it only when auto-configuration is not available, for example in a Spring application without Spring Boot, or
when `AwsAutoConfiguration` is excluded. Importing it works with these differences:

- `secrets.dataMaskKey` is required: startup fails when it is missing.
- If the application also defines a `DataCipher` or `DataDecipher`:
  - In a Spring Boot application, the application beans take precedence as with auto-configuration, wherever the
    import is: this library's ciphers are imported after all the configuration classes of the application, and after
    auto-configuration.
  - Without Spring Boot, `@ConditionalOnMissingBean` is not on the classpath and is ignored, so this library always
    registers its ciphers, and injecting them fails with `NoUniqueBeanDefinitionException`. Define them in the
    application, or import `AwsConfiguration`, not both.

```java
// Not needed in a Spring Boot application: auto-configuration registers the same beans. Use it only when
// auto-configuration is not available.
@Configuration
@Import(AwsConfiguration.class)
public class DataMaskConfig {
}
```

### Use with Spring-Boot

#### Spring Boot 3

Use versions 1.x.x of this library.

Just declare the customized Object Mapper as a Bean, and add **@Primary** annotation to use instead of the default
ObjectMapper.

```java
@Bean
@Primary
public ObjectMapper objectMapper(DataCipher awsCipher, DataDecipher awsDecipher) {
    return new MaskingObjectMapper(awsCipher, awsDecipher);
}
```

Then is all the same as described earlier in this guide in section [C. Decorate-POJOs](#c-decorate-pojos)

You also can use versions 2.x.x of this library. But you need to include the dependency of jackson 3 and use
directly ObjectMapper from jackson 3.

```gradle
implementation 'tools.jackson.core:jackson-databind:3.0.3'
```

```java
tools.jackson.databind.ObjectMapper mapper = new MaskingObjectMapper(awsCipher, awsDecipher);
String maskedJson = mapper.writeValueAsString(model);
```

#### Spring Boot 4

Use versions 2.x.x of this library.

MaskingObjectMapper extends `tools.jackson.databind.json.JsonMapper` (Jackson 3).
Since Spring Boot's `CodecsAutoConfiguration` also declares a `@Primary` bean named `jacksonJsonMapper`
of type `JsonMapper`. We must declare this bean with such a name to avoid a conflict.

```java
@Bean("jacksonJsonMapper")
@Primary
public JsonMapper jacksonJsonMapper(DataCipher awsCipher, DataDecipher awsDecipher) {
    return new MaskingObjectMapper(awsCipher, awsDecipher);
}
```

Then is all the same as described earlier in this guide in section [C. Decorate-POJOs](#c-decorate-pojos)

# Contribute

Please read our [Code of conduct][code-of-conduct] and [Contributing Guide][contributing]. 
