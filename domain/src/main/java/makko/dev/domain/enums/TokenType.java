
package makko.dev.domain.enums;

public enum TokenType {

    // Special tokens
    TOKEN_EOF(0),

    // Preprocessor directives
    PREPROCESSOR(258),

    // Identifiers and literals
    IDENTIFIER(259),
    NUMBER(260),
    CHAR_LITERAL(261),
    STRING_LITERAL(262),
    TYPEDEF_NAME(263),

    // Storage class specifiers
    TYPEDEF(264),
    EXTERN(265),
    STATIC(266),
    AUTO(267),
    REGISTER(268),

    // Type specifiers
    VOID(269),
    CHAR(270),
    SHORT(271),
    INT(272),
    LONG(273),
    FLOAT(274),
    DOUBLE(275),
    SIGNED(276),
    UNSIGNED(277),
    BOOL(278),
    STRUCT(279),
    UNION(280),
    ENUM(281),

    // Type qualifiers
    CONST(282),
    RESTRICT(283),
    VOLATILE(284),

    // Function specifiers and other keywords
    INLINE(285),
    NORETURN(286),
    ALIGNAS(287),
    SIZEOF(288),
    ELLIPSIS(289),

    // Parentheses, brackets, and braces
    LPAREN(290),
    RPAREN(291),
    LSQBRACKET(292),
    RSQBRACKET(293),
    LBRACE(294),
    RBRACE(295),

    // Punctuation and separators
    SEMICOLON(296),
    COMMA(297),
    COLON(298),
    DOT(299),
    ARROW(300),
    QUESTION(301),

    // Assignment operators
    ASSIGN(302),
    PLUS_ASSIGN(303),
    MINUS_ASSIGN(304),
    MUL_ASSIGN(305),
    DIV_ASSIGN(306),
    MOD_ASSIGN(307),
    SHIFT_LEFT_ASSIGN(308),
    SHIFT_RIGHT_ASSIGN(309),
    BIT_AND_ASSIGN(310),
    BIT_XOR_ASSIGN(311),
    BIT_OR_ASSIGN(312),

    // Logical and bitwise operators
    OR(313),
    AND(314),
    BIT_OR(315),
    BIT_AND(316),
    BIT_XOR(317),
    XOR(318),
    NOT(319),
    BIT_NOT(320),

    // Relational operators
    EQUAL(321),
    NOT_EQUAL(322),
    LESS(323),
    GREATER(324),
    LESS_EQUAL(325),
    GREATER_EQUAL(326),

    // Shift operators
    SHIFT_LEFT(327),
    SHIFT_RIGHT(328),

    // Arithmetic operators
    PLUS(329),
    MINUS(330),
    MULTIPLY(331),
    DIVIDE(332),
    MODULO(333),

    // Control flow
    IF(334),
    ELSE(335),
    WHILE(336),
    GOTO(337),
    BREAK(338),
    CONTINUE(339),
    FOR(340),
    SWITCH(341),
    CASE(342),
    DEFAULT(343),
    DO(344),

    // Increment/decrement and return
    INCREMENT(345),
    DECREMENT(346),
    RETURN(347),

    // Generic token categories for C/C++ lexer
    KEYWORD(348),
    OPERATOR(349),
    UNKNOWN(350);

    private final int bisonCode;

    TokenType(int bisonCode) {
        this.bisonCode = bisonCode;
    }

    public int getBisonCode() {
        return bisonCode;
    }
}
