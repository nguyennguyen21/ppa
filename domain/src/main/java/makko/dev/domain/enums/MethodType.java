package makko.dev.domain.enums;

public enum MethodType {
    TF_IDF("TF-IDF"),
    N_GRAM("N-GRAM"),
    DAMERAU("DAMERAU"),
    AST("AST"),
    FINGERPRINT("FINGERPRINT"),
    COMPOSITE("COMPOSITE"),
    FEATURE_BASED("FEATURE_BASED");

    private final String dbValue;

    MethodType(String dbValue) {
        this.dbValue = dbValue;
    }

    public String getDbValue() {
        return dbValue;
    }
}
