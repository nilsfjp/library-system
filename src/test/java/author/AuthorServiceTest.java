package author;

import member.Member;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthorServiceTest {

    @Mock
    private AuthorRepository authorRepository;

    private AuthorService authorService;
    private Member librarian;
    private Member reader;

    @BeforeEach
    void setUp() {
        authorService = new AuthorService(authorRepository);
        librarian = new Member(1, "Emma", "Hill", "emma@email.com",
                LocalDate.of(2022, 10, 14), "standard", "active", "hash", "LIBRARIAN");
        reader = new Member(8, "Abigail", "Thomas", "abigail@email.com",
                LocalDate.of(2021, 7, 30), "standard", "active", "hash", "READER");
    }

    @Test
    void createUpdateAndDeleteAuthorEnforceLibrarianRole() throws SQLException {
        Author author = new Author(1, "Astrid", "Lindgren", "Swedish", LocalDate.of(1907, 11, 14));

        assertThrows(IllegalArgumentException.class, () -> authorService.createAuthor(null, author));
        assertThrows(IllegalArgumentException.class, () -> authorService.createAuthor(reader, author));
        assertThrows(IllegalArgumentException.class, () -> authorService.updateAuthor(null, author));
        assertThrows(IllegalArgumentException.class, () -> authorService.updateAuthor(reader, author));
        assertThrows(IllegalArgumentException.class, () -> authorService.deleteAuthor(null, 1));
        assertThrows(IllegalArgumentException.class, () -> authorService.deleteAuthor(reader, 1));

        verify(authorRepository, never()).save(author);
        verify(authorRepository, never()).update(author);
        verify(authorRepository, never()).deleteById(1);
    }

    @Test
    void createAuthorPersistsAndReturnsReloadedAuthorForLibrarian() throws SQLException {
        Author author = new Author(null, "Astrid", "Lindgren", "Swedish", LocalDate.of(1907, 11, 14));
        Author saved = new Author(10, "Astrid", "Lindgren", "Swedish", LocalDate.of(1907, 11, 14));

        doAnswer(invocation -> {
            Author arg = invocation.getArgument(0);
            arg.setId(10);
            return null;
        }).when(authorRepository).save(author);
        when(authorRepository.getById(10)).thenReturn(Optional.of(saved));

        Optional<Author> result = authorService.createAuthor(librarian, author);

        assertTrue(result.isPresent());
        assertEquals(10, result.get().getId());
        assertEquals("Astrid", result.get().getFirstName());
    }

    @Test
    void updateAndDeleteAuthorReturnEmptyOrFalseWhenNotFound() throws SQLException {
        Author missing = new Author(99, "Missing", "Author", "Swedish", null);
        when(authorRepository.getById(99)).thenReturn(Optional.empty());

        assertTrue(authorService.updateAuthor(librarian, missing).isEmpty());
        assertFalse(authorService.deleteAuthor(librarian, 99));
        verify(authorRepository, never()).update(missing);
        verify(authorRepository, never()).deleteById(99);
    }

    @Test
    void deleteAuthorRemovesExistingAuthorForLibrarian() throws SQLException {
        Author existing = new Author(5, "Selma", "Lagerlof", "Swedish", LocalDate.of(1858, 11, 20));
        when(authorRepository.getById(5)).thenReturn(Optional.of(existing));

        assertTrue(authorService.deleteAuthor(librarian, 5));
        verify(authorRepository).deleteById(5);
    }

    @Test
    void searchAuthorsTrimsKeyword() throws SQLException {
        Author existing = new Author(5, "Selma", "Lagerlof", "Swedish", LocalDate.of(1858, 11, 20));
        when(authorRepository.search("Selma")).thenReturn(List.of(existing));

        List<Author> results = authorService.searchAuthors("  Selma  ");

        assertEquals(1, results.size());
        assertEquals("Lagerlof", results.getFirst().getLastName());
    }
}
