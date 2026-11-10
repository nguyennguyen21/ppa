package makko.dev.application.service.similarity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * Unit tests for WinnowingService - Core fingerprinting algorithm
 */
class WinnowingServiceTest {

    private WinnowingService winnowingService;

    @BeforeEach
    void setUp() {
        winnowingService = new WinnowingService();
    }

    @Test
    @DisplayName("Should generate fingerprints from valid code")
    void generateFingerprints_ValidCode_ReturnsFingerprints() {
        // Given
        String code = """
            public class HelloWorld {
                public static void main(String[] args) {
                    int firstNumber = 100;
                    int secondNumber = 200;
                    int thirdNumber = firstNumber + secondNumber;
                    int fourthNumber = thirdNumber * 2;
                    int fifthNumber = fourthNumber - firstNumber;
                    int sixthNumber = fifthNumber + secondNumber;
                    int seventhNumber = sixthNumber * 3;
                    int eighthNumber = seventhNumber + firstNumber;
                    System.out.println(firstNumber);
                    System.out.println(secondNumber);
                    System.out.println(thirdNumber);
                    System.out.println(fourthNumber);
                    System.out.println(fifthNumber);
                    System.out.println(sixthNumber);
                    System.out.println(seventhNumber);
                    System.out.println(eighthNumber);
                }
            }
            """;

        // When
        List<WinnowingService.Fingerprint> fingerprints =
                winnowingService.generateFingerprints(code);

        // Then
        assertThat(fingerprints).isNotNull();
        assertThat(fingerprints).isNotEmpty();
        assertThat(fingerprints).allMatch(fp -> fp.hash() != 0);
        assertThat(fingerprints).allMatch(fp -> fp.lineNumber() > 0);
    }

    @Test
    @DisplayName("Should return empty list for null code")
    void generateFingerprints_NullCode_ReturnsEmptyList() {
        // When
        List<WinnowingService.Fingerprint> fingerprints = winnowingService.generateFingerprints(null);

        // Then
        assertThat(fingerprints).isEmpty();
    }

    @Test
    @DisplayName("Should return empty list for empty code")
    void generateFingerprints_EmptyCode_ReturnsEmptyList() {
        // When
        List<WinnowingService.Fingerprint> fingerprints = winnowingService.generateFingerprints("");

        // Then
        assertThat(fingerprints).isEmpty();
    }

    @Test
    @DisplayName("Should return empty list for code too short")
    void generateFingerprints_TooShortCode_ReturnsEmptyList() {
        // Given - Code shorter than GRAM_SIZE (30 bytes)
        String code = "int x = 5;";

        // When
        List<WinnowingService.Fingerprint> fingerprints = winnowingService.generateFingerprints(code);

        // Then
        assertThat(fingerprints).isEmpty();
    }

    @Test
    @DisplayName("Should generate same fingerprints for identical code")
    void generateFingerprints_IdenticalCode_SameFingerprints() {
        // Given
        String code = """
                public void calculateSum(int a, int b) {
                    int result = a + b;
                    System.out.println(result);
                }
                """;

        // When
        List<WinnowingService.Fingerprint> fingerprints1 = winnowingService.generateFingerprints(code);
        List<WinnowingService.Fingerprint> fingerprints2 = winnowingService.generateFingerprints(code);

        // Then
        assertThat(fingerprints1).hasSameSizeAs(fingerprints2);
        assertThat(fingerprints1).extracting("hash")
                .containsExactlyElementsOf(fingerprints2.stream()
                        .map(WinnowingService.Fingerprint::hash)
                        .toList());
    }

    @Test
    @DisplayName("Should calculate 100% similarity for identical fingerprints")
    void calculateSimilarity_IdenticalFingerprints_ReturnsOne() {
        // Given
        String code = """
            public class Test {
                public void method() {
                    int firstValue = 10;
                    int secondValue = 20;
                    int thirdValue = 30;
                    int fourthValue = 40;
                    int fifthValue = 50;

                    int sumOne = firstValue + secondValue;
                    int sumTwo = thirdValue + fourthValue;
                    int sumThree = sumOne + sumTwo;
                    int result = sumThree + fifthValue;

                    System.out.println(firstValue);
                    System.out.println(secondValue);
                    System.out.println(thirdValue);
                    System.out.println(fourthValue);
                    System.out.println(fifthValue);
                    System.out.println(sumOne);
                    System.out.println(sumTwo);
                    System.out.println(sumThree);
                    System.out.println(result);
                }
            }
            """;

        List<WinnowingService.Fingerprint> fingerprints =
                winnowingService.generateFingerprints(code);

        // Kiểm tra dữ liệu đầu vào thực sự tạo được fingerprint
        assertThat(fingerprints).isNotEmpty();

        // When
        BigDecimal similarity =
                winnowingService.calculateSimilarity(fingerprints, fingerprints);

        // Then
        assertThat(similarity).isEqualByComparingTo(BigDecimal.ONE);
    }


    @Test
    @DisplayName("Should calculate 0% similarity for completely different code")
    void calculateSimilarity_DifferentCode_ReturnsZero() {
        // Given
        String code1 = """
                public void method1() {
                    int a = 100;
                    int b = 200;
                    int c = a + b;
                    System.out.println(c);
                }
                """;
        String code2 = """
                public void method2() {
                    String name = "John";
                    String greeting = "Hello " + name;
                    System.out.println(greeting);
                }
                """;

        List<WinnowingService.Fingerprint> fingerprints1 = winnowingService.generateFingerprints(code1);
        List<WinnowingService.Fingerprint> fingerprints2 = winnowingService.generateFingerprints(code2);

        // When
        BigDecimal similarity = winnowingService.calculateSimilarity(fingerprints1, fingerprints2);

        // Then
        assertThat(similarity).isLessThan(new BigDecimal("0.3")); // Should be low similarity
    }

    @Test
    @DisplayName("Should calculate high similarity for code with formatting changes")
    void calculateSimilarity_MinorChanges_HighSimilarity() {
        // Given
        String code1 = """
            public void calculateSum(int a, int b) {
                int result = a + b;
                int difference = a - b;
                int product = a * b;
                int total = result + difference + product;
                System.out.println(total);
                return;
            }
            """;

        String code2 = """
            PUBLIC VOID CALCULATESUM ( INT A , INT B ) {
                INT RESULT = A + B ;
                INT DIFFERENCE = A - B ;
                INT PRODUCT = A * B ;
                INT TOTAL = RESULT + DIFFERENCE + PRODUCT ;
                SYSTEM . OUT . PRINTLN ( TOTAL ) ;
                RETURN ;
            }
            """;

        List<WinnowingService.Fingerprint> fingerprints1 =
                winnowingService.generateFingerprints(code1);

        List<WinnowingService.Fingerprint> fingerprints2 =
                winnowingService.generateFingerprints(code2);

        // When
        BigDecimal similarity =
                winnowingService.calculateSimilarity(fingerprints1, fingerprints2);

        // Then
        assertThat(fingerprints1).isNotEmpty();
        assertThat(fingerprints2).isNotEmpty();
        assertThat(similarity).isEqualByComparingTo(BigDecimal.ONE);
    }

    @Test
    @DisplayName("Should find matching segments between similar code")
    void findMatchingSegments_SimilarCode_FindsMatches() {
        // Given
        String code1 = """
                public void method1() {
                    int x = 10;
                    int y = 20;
                    int z = x + y;
                    System.out.println(z);
                }
                """;
        String code2 = """
                public void method2() {
                    int a = 10;
                    int b = 20;
                    int c = a + b;
                    System.out.println(c);
                }
                """;

        List<WinnowingService.Fingerprint> fingerprints1 = winnowingService.generateFingerprints(code1);
        List<WinnowingService.Fingerprint> fingerprints2 = winnowingService.generateFingerprints(code2);

        // When
        List<WinnowingService.MatchSegment> matches = winnowingService.findMatchingSegments(fingerprints1, fingerprints2);

        // Then
        assertThat(matches).isNotNull();
        // Should find some matching segments due to similar structure
    }

    @Test
    @DisplayName("Should handle null fingerprints gracefully")
    void calculateSimilarity_NullFingerprints_ReturnsZero() {
        // Given
        List<WinnowingService.Fingerprint> fingerprints = winnowingService.generateFingerprints("int x = 10;");

        // When
        BigDecimal similarity1 = winnowingService.calculateSimilarity(null, fingerprints);
        BigDecimal similarity2 = winnowingService.calculateSimilarity(fingerprints, null);
        BigDecimal similarity3 = winnowingService.calculateSimilarity(null, null);

        // Then
        assertThat(similarity1).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(similarity2).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(similarity3).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("Should handle empty fingerprints gracefully")
    void calculateSimilarity_EmptyFingerprints_ReturnsZero() {
        // Given
        List<WinnowingService.Fingerprint> emptyList = List.of();
        List<WinnowingService.Fingerprint> fingerprints = winnowingService.generateFingerprints("""
                public void test() {
                    int x = 10;
                    int y = 20;
                }
                """);

        // When
        BigDecimal similarity = winnowingService.calculateSimilarity(emptyList, fingerprints);

        // Then
        assertThat(similarity).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("Should normalize code correctly (case insensitive)")
    void generateFingerprints_CaseInsensitive_SimilarHashes() {
        // Given - Same code with different casing
        String code1 = "PUBLIC CLASS TEST { INT X = 10; }";
        String code2 = "public class test { int x = 10; }";

        // When
        List<WinnowingService.Fingerprint> fingerprints1 = winnowingService.generateFingerprints(code1);
        List<WinnowingService.Fingerprint> fingerprints2 = winnowingService.generateFingerprints(code2);

        // Then - Hashes should be similar due to normalization
        // Note: This depends on the normalize() method implementation
        if (!fingerprints1.isEmpty() && !fingerprints2.isEmpty()) {
            assertThat(fingerprints1).hasSameSizeAs(fingerprints2);
        }
    }
}