package author;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AuthorValidatorTest {

    @Test
    void validateIdAcceptsPositiveInteger() {
        assertDoesNotThrow(() -> AuthorValidator.validateId(1));
        assertDoesNotThrow(() -> AuthorValidator.validateId(42));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -100})
    void validateIdRejectsNonPositiveValues(int invalidId) {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> AuthorValidator.validateId(invalidId)
        );
        assertEquals("Invalid author id.", ex.getMessage());
    }

    @Test
    void validateIdRejectsNull() {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> AuthorValidator.validateId(null)
        );
        assertEquals("Invalid author id.", ex.getMessage());
    }

    @Test
    void validateAuthorAcceptsValidAuthor() {
        Author author = new Author(1, "Astrid", "Lindgren", "Swedish", LocalDate.of(1907, 11, 14));
        assertDoesNotThrow(() -> AuthorValidator.validateAuthor(author));
    }

    @Test
    void validateAuthorRejectsNullAuthor() {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> AuthorValidator.validateAuthor(null)
        );
        assertEquals("Author cannot be null.", ex.getMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n"})
    void validateAuthorRejectsMissingFirstName(String invalidFirstName) {
        Author author = new Author(1, invalidFirstName, "Lindgren", "Swedish", null);
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> AuthorValidator.validateAuthor(author)
        );
        assertEquals("First name cannot be empty.", ex.getMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    void validateAuthorRejectsMissingLastName(String invalidLastName) {
        Author author = new Author(1, "Astrid", invalidLastName, "Swedish", null);
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> AuthorValidator.validateAuthor(author)
        );
        assertEquals("Last name cannot be empty.", ex.getMessage());
    }

    @Test
    void validateSearchKeywordAcceptsNonBlankKeyword() {
        assertDoesNotThrow(() -> AuthorValidator.validateSearchKeyword("Swedish"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\n"})
    void validateSearchKeywordRejectsBlankKeyword(String keyword) {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> AuthorValidator.validateSearchKeyword(keyword)
        );
        assertEquals("Search keyword cannot be empty.", ex.getMessage());
    }
}
