package makko.dev.infrastructure.persistence.converter;

import makko.dev.domain.enums.MethodType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = false)
public class MethodTypeConverter implements AttributeConverter<MethodType, String> {

    @Override
    public String convertToDatabaseColumn(MethodType attribute) {
        return attribute == null ? null : attribute.getDbValue();
    }

    @Override
    public MethodType convertToEntityAttribute(String dbData) {
        if (dbData == null) return null;
        for (MethodType mt : MethodType.values()) {
            if (mt.getDbValue().equals(dbData)) return mt;
        }
        throw new IllegalArgumentException("Unknown MethodType: " + dbData);
    }
}