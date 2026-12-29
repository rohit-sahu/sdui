package com.sdui.platform.vault;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.springframework.stereotype.Component;

/** S5: applied with @Convert on the columns that hold personal data. Not auto-applied. */
@Converter
@Component
public class EncryptedStringConverter implements AttributeConverter<String, String> {

    private final DataCipher cipher;

    public EncryptedStringConverter(DataCipher cipher) {
        this.cipher = cipher;
    }

    @Override
    public String convertToDatabaseColumn(String attribute) {
        return cipher.encrypt(attribute);
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        return cipher.decrypt(dbData);
    }
}
