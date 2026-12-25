package book;

import author.Author;
import category.Category;
import category.CategoryRepository;
import member.Member;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookServiceTest {

    @Mock
    private BookRepository bookRepository;

    @Mock
    private CategoryRepository categoryRepository;

    private BookService bookService;
    private Member librarian;
    private Member reader;

    @BeforeEach
    void setUp() {
        bookService = new BookService(bookRepository, categoryRepository, new BookMapper());
        librarian = new Member(1, "Emma", "Hill", "emma.hill88@email.com",
                LocalDate.of(2022, 10, 14), "standard", "active", "hash", "LIBRARIAN");
        reader = new Member(8, "Abigail", "Thomas", "abigail.thomas4@email.com",
                LocalDate.of(2021, 7, 30), "standard", "active", "hash", "READER");
    }

    @Test
    void readerSearchHandlesBlankKeywordAndWrapsValidTerm() throws SQLException {
        assertTrue(bookService.search(null).isEmpty());
        assertTrue(bookService.search("   ").isEmpty());
        assertFalse(bookService.hasRemovedBookMatch("  "));

        Book sample = sampleBook(1, "Dune", 3, 2);
        when(bookRepository.search("%Dune%")).thenReturn(List.of(sample));
        when(bookRepository.hasInactiveMatch("%Old%")).thenReturn(true);

        List<BookDetailDTO> results = bookService.search("  Dune ");
        assertEquals(1, results.size());
        assertEquals("Dune", results.getFirst().getTitle());
        assertEquals(2, results.getFirst().getAvailableCopies());
        assertTrue(bookService.hasRemovedBookMatch(" Old "));
    }

    @Test
    void adminOperationsEnforceLibrarianRole() throws SQLException {
        BookCreateDTO createDto = validCreateDto();

        assertEquals("User is not authorized.",
                assertThrows(IllegalArgumentException.class, () -> bookService.getAllBooksForAdmin(null)).getMessage());
        assertEquals("Access denied.",
                assertThrows(IllegalArgumentException.class, () -> bookService.getAllBooksForAdmin(reader)).getMessage());
        assertThrows(IllegalArgumentException.class, () -> bookService.adminSearch(reader, "Dune"));
        assertThrows(IllegalArgumentException.class, () -> bookService.addBook(reader, createDto));
        assertThrows(IllegalArgumentException.class, () -> bookService.removeBookCopy(reader, 1));
        assertThrows(IllegalArgumentException.class, () -> bookService.deleteBook(reader, 1));

        verify(bookRepository, never()).save(any());
        verify(bookRepository, never()).reduceBookCopy(anyInt());
        verify(bookRepository, never()).deleteById(anyInt());
    }

    @Test
    void addBookValidatesInputChecksCategoryAndSavesEntityForLibrarian() throws SQLException {
        BookCreateDTO dto = validCreateDto();
        when(categoryRepository.getById(2)).thenReturn(Optional.of(new Category(2, "Sci-Fi", "Science fiction")));

        bookService.addBook(librarian, dto);

        ArgumentCaptor<Book> bookCaptor = ArgumentCaptor.forClass(Book.class);
        verify(bookRepository).save(bookCaptor.capture());

        Book saved = bookCaptor.getValue();
        assertEquals("Dune", saved.getTitle());
        assertEquals(4, saved.getTotalCopies());
        assertEquals(4, saved.getAvailableCopies());
        assertEquals(1, saved.getAuthors().size());
        assertEquals("Frank", saved.getAuthors().getFirst().getFirstName());
        assertEquals("Herbert", saved.getAuthors().getFirst().getLastName());
        assertEquals(1, saved.getCategories().size());
        assertEquals(2, saved.getCategories().getFirst().getId());
    }

    @Test
    void addBookRejectsInvalidInputAndMissingCategory() throws SQLException {
        assertThrows(IllegalArgumentException.class, () -> bookService.addBook(librarian, null));

        BookCreateDTO zeroCopies = validCreateDto();
        zeroCopies.setTotalCopies(0);
        assertEquals("Total copies must be at least 1",
                assertThrows(IllegalArgumentException.class, () -> bookService.addBook(librarian, zeroCopies)).getMessage());

        BookCreateDTO missingAuthor = validCreateDto();
        missingAuthor.setAuthorFirstName("   ");
        assertEquals("Author first name is required.",
                assertThrows(IllegalArgumentException.class, () -> bookService.addBook(librarian, missingAuthor)).getMessage());

        BookCreateDTO unknownCategory = validCreateDto();
        unknownCategory.setCategoryId(99);
        when(categoryRepository.getById(99)).thenReturn(Optional.empty());
        assertEquals("Category does not exist.",
                assertThrows(IllegalArgumentException.class, () -> bookService.addBook(librarian, unknownCategory)).getMessage());
    }

    @Test
    void removeBookCopyRejectsWhenNoAvailableCopiesAndReturnsSummaryOnSuccess() throws SQLException {
        Book noneAvailable = sampleBook(10, "Out of Stock", 2, 0);
        when(bookRepository.getAll()).thenReturn(new ArrayList<>(List.of(noneAvailable)));

        IllegalArgumentException noCopiesEx = assertThrows(
                IllegalArgumentException.class,
                () -> bookService.removeBookCopy(librarian, 10)
        );
        assertEquals("Cannot remove copy: no removable copies available.", noCopiesEx.getMessage());
        verify(bookRepository, never()).reduceBookCopy(10);

        Book before = sampleBook(11, "Available Book", 4, 2);
        Book after = sampleBook(11, "Available Book", 3, 1);
        when(bookRepository.getAll())
                .thenReturn(new ArrayList<>(List.of(before)))
                .thenReturn(new ArrayList<>(List.of(after)));
        when(bookRepository.reduceBookCopy(11)).thenReturn(true);

        String message = bookService.removeBookCopy(librarian, 11);

        assertEquals("One book copy removed! Total copies: 4 -> 3, Available copies: 2 -> 1", message);
        verify(bookRepository).reduceBookCopy(11);
    }

    @Test
    void deleteBookBlocksWhenBookIsOnLoanAndSoftDeletesOtherwise() throws SQLException {
        when(bookRepository.isBookOnLoan(5)).thenReturn(true);

        IllegalArgumentException onLoanEx = assertThrows(
                IllegalArgumentException.class,
                () -> bookService.deleteBook(librarian, 5)
        );
        assertEquals("Book is currently on loan.", onLoanEx.getMessage());
        verify(bookRepository, never()).deleteById(5);

        when(bookRepository.isBookOnLoan(6)).thenReturn(false);
        bookService.deleteBook(librarian, 6);
        verify(bookRepository).deleteById(6);
    }

    @Test
    void librarianViewAndSearchReturnManageDtosAndRejectInvalidIds() throws SQLException {
        Book sample = sampleBook(3, "Hyperion", 5, 2);
        when(bookRepository.getAll()).thenReturn(new ArrayList<>(List.of(sample)));
        when(bookRepository.search("%Hyperion%")).thenReturn(List.of(sample));

        List<BookDetailDTO> readerBooks = bookService.getAllBooksForReader();
        assertEquals(1, readerBooks.size());
        assertEquals(2, readerBooks.getFirst().getAvailableCopies());

        List<BookManageDTO> adminBooks = bookService.getAllBooksForAdmin(librarian);
        assertEquals(1, adminBooks.size());
        assertEquals(5, adminBooks.getFirst().getTotalCopies());

        List<BookManageDTO> adminSearchResults = bookService.adminSearch(librarian, " Hyperion ");
        assertEquals(1, adminSearchResults.size());
        assertEquals(5, adminSearchResults.getFirst().getTotalCopies());
        assertTrue(bookService.adminSearch(librarian, "   ").isEmpty());

        assertThrows(IllegalArgumentException.class, () -> bookService.removeBookCopy(librarian, 0));
        assertThrows(IllegalArgumentException.class, () -> bookService.deleteBook(librarian, null));
    }

    private static Book sampleBook(int id, String title, int totalCopies, int availableCopies) {
        return new Book(
                title,
                id,
                "978-0-000-00000-" + id,
                1999,
                totalCopies,
                availableCopies,
                "Summary",
                "English",
                300,
                List.of(new Author(1, "Frank", "Herbert", "American", null)),
                List.of(new Category(2, "Sci-Fi", "Science fiction"))
        );
    }

    private static BookCreateDTO validCreateDto() {
        BookCreateDTO dto = new BookCreateDTO();
        dto.setTitle("Dune");
        dto.setIsbn("978-0-441-17271-9");
        dto.setYearPublished(1965);
        dto.setTotalCopies(4);
        dto.setSummary("Desert planet epic.");
        dto.setLanguage("English");
        dto.setPageCount(412);
        dto.setAuthorFirstName(" Frank ");
        dto.setAuthorLastName(" Herbert ");
        dto.setCategoryId(2);
        return dto;
    }
}
