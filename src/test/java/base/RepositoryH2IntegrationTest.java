package base;

import author.Author;
import author.AuthorRepository;
import author.AuthorService;
import book.Book;
import book.BookCreateDTO;
import book.BookDetailDTO;
import book.BookMapper;
import book.BookRepository;
import book.BookService;
import category.CategoryRepository;
import loan.ActiveLoanDto;
import loan.Loan;
import loan.LoanHistoryDto;
import loan.LoanRepository;
import loan.LoanService;
import loan.LoanSummaryDto;
import member.Member;
import member.MemberRepository;
import member.MemberService;
import member.MemberMapper;
import member.PasswordHasher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RepositoryH2IntegrationTest {

    private String jdbcUrl;
    private MemberRepository memberRepository;
    private AuthorRepository authorRepository;
    private CategoryRepository categoryRepository;
    private BookRepository bookRepository;
    private LoanRepository loanRepository;

    @BeforeEach
    void setUp() throws SQLException {
        String dbName = "library_test_" + UUID.randomUUID().toString().replace("-", "");
        jdbcUrl = "jdbc:h2:mem:" + dbName
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
                + ";INIT=CREATE SCHEMA IF NOT EXISTS library\\;SET SCHEMA library";

        BaseRepository.configureConnection(jdbcUrl, "sa", "");

        // Mirror of the table definitions in db/generate-library.sql (keep in sync with schema changes).
        try (Connection connection = DriverManager.getConnection(jdbcUrl, "sa", "");
             Statement stmt = connection.createStatement()) {
            stmt.execute("""
                    CREATE TABLE authors (
                        id INT AUTO_INCREMENT PRIMARY KEY,
                        first_name VARCHAR(100) NOT NULL,
                        last_name VARCHAR(100) NOT NULL,
                        nationality VARCHAR(100),
                        birth_date DATE
                    )
                    """);
            stmt.execute("""
                    CREATE TABLE books (
                        id INT AUTO_INCREMENT PRIMARY KEY,
                        title VARCHAR(255) NOT NULL,
                        isbn VARCHAR(20) NOT NULL UNIQUE,
                        year_published INT,
                        total_copies INT NOT NULL DEFAULT 1,
                        available_copies INT NOT NULL DEFAULT 1,
                        is_active TINYINT DEFAULT 1
                    )
                    """);
            stmt.execute("""
                    CREATE TABLE book_descriptions (
                        book_id INT PRIMARY KEY,
                        summary TEXT,
                        language VARCHAR(50),
                        page_count INT,
                        FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE
                    )
                    """);
            stmt.execute("""
                    CREATE TABLE book_authors (
                        book_id INT NOT NULL,
                        author_id INT NOT NULL,
                        PRIMARY KEY (book_id, author_id),
                        FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE,
                        FOREIGN KEY (author_id) REFERENCES authors(id) ON DELETE CASCADE
                    )
                    """);
            stmt.execute("""
                    CREATE TABLE categories (
                        id INT AUTO_INCREMENT PRIMARY KEY,
                        name VARCHAR(100) NOT NULL,
                        description VARCHAR(255)
                    )
                    """);
            stmt.execute("""
                    CREATE TABLE book_categories (
                        book_id INT NOT NULL,
                        category_id INT NOT NULL,
                        PRIMARY KEY (book_id, category_id),
                        FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE,
                        FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE CASCADE
                    )
                    """);
            stmt.execute("""
                    CREATE TABLE members (
                        id INT AUTO_INCREMENT PRIMARY KEY,
                        first_name VARCHAR(100) NOT NULL,
                        last_name VARCHAR(100) NOT NULL,
                        email VARCHAR(255) NOT NULL UNIQUE,
                        membership_date DATE NOT NULL DEFAULT CURRENT_DATE,
                        membership_type VARCHAR(50) NOT NULL DEFAULT 'standard',
                        status VARCHAR(50) NOT NULL DEFAULT 'active',
                        password VARCHAR(255) NOT NULL DEFAULT 'password',
                        role VARCHAR(50) NOT NULL DEFAULT 'READER'
                    )
                    """);
            stmt.execute("""
                    CREATE TABLE loans (
                        id INT AUTO_INCREMENT PRIMARY KEY,
                        book_id INT NOT NULL,
                        member_id INT,
                        loan_date DATE NOT NULL DEFAULT CURRENT_DATE,
                        due_date DATE NOT NULL,
                        return_date DATE,
                        FOREIGN KEY (book_id) REFERENCES books(id),
                        FOREIGN KEY (member_id) REFERENCES members(id) ON DELETE SET NULL
                    )
                    """);

            stmt.execute("INSERT INTO categories (id, name, description) VALUES (1, 'Science Fiction', 'Sci-fi books')");
            stmt.execute("""
                    INSERT INTO members (id, first_name, last_name, email, membership_date, membership_type, status, password, role)
                    VALUES
                    (1, 'Emma', 'Hill', 'emma.hill88@email.com', '2022-10-14', 'standard', 'active', 'QaMzTpLs', 'LIBRARIAN'),
                    (2, 'Abigail', 'Thomas', 'abigail.thomas4@email.com', '2021-07-30', 'standard', 'active', 'PlMnBcXa', 'READER')
                    """);
        }

        memberRepository = new MemberRepository();
        authorRepository = new AuthorRepository();
        categoryRepository = new CategoryRepository();
        bookRepository = new BookRepository(authorRepository, categoryRepository);
        loanRepository = new LoanRepository();
    }

    @AfterEach
    void tearDown() {
        BaseRepository.resetConnectionConfig();
    }

    @Test
    void legacySeedLoginUpgradesPasswordInDatabaseAndReAuthenticates() throws SQLException {
        LoanService loanService = new LoanService(loanRepository, memberRepository, bookRepository);
        MemberService memberService = new MemberService(memberRepository, loanService, new MemberMapper());

        Optional<Member> firstLogin = memberService.authenticate("emma.hill88@email.com", "QaMzTpLs");
        assertTrue(firstLogin.isPresent());
        assertTrue(PasswordHasher.isHashed(firstLogin.get().getPassword()));

        Member storedInDb = memberRepository.getByEmail("emma.hill88@email.com").orElseThrow();
        assertTrue(PasswordHasher.isHashed(storedInDb.getPassword()));
        assertTrue(PasswordHasher.verify("QaMzTpLs", storedInDb.getPassword()));

        Optional<Member> secondLogin = memberService.authenticate("emma.hill88@email.com", "QaMzTpLs");
        assertTrue(secondLogin.isPresent());
        assertEquals(storedInDb.getPassword(), secondLogin.get().getPassword());
    }

    @Test
    void endToEndBookCreationLoanLifecycleAndSoftDeleteWorkAgainstJdbc() throws SQLException {
        BookService bookService = new BookService(bookRepository, categoryRepository, new BookMapper());
        LoanService loanService = new LoanService(loanRepository, memberRepository, bookRepository);
        AuthorService authorService = new AuthorService(authorRepository);

        Member librarian = memberRepository.getById(1).orElseThrow();
        Member reader = memberRepository.getById(2).orElseThrow();

        BookCreateDTO newBook = new BookCreateDTO();
        newBook.setTitle("The Left Hand of Darkness");
        newBook.setIsbn("978-0-441-47812-5");
        newBook.setYearPublished(1969);
        newBook.setTotalCopies(2);
        newBook.setSummary("Classic Hainish Cycle novel.");
        newBook.setLanguage("English");
        newBook.setPageCount(304);
        newBook.setAuthorFirstName("Ursula");
        newBook.setAuthorLastName("Le Guin");
        newBook.setCategoryId(1);

        bookService.addBook(librarian, newBook);

        List<BookDetailDTO> searchResults = bookService.search("Left Hand");
        assertEquals(1, searchResults.size());
        int bookId = searchResults.getFirst().getId();
        assertEquals(2, searchResults.getFirst().getAvailableCopies());

        List<Author> authors = authorService.searchAuthors("Le Guin");
        assertEquals(1, authors.size());

        loanService.createLoan(reader, reader.getId(), bookId);
        assertEquals(1, bookRepository.getById(bookId).orElseThrow().getAvailableCopies());

        List<LoanSummaryDto> activeLoans = loanService.getActiveLoansByMember(reader, reader.getId());
        assertEquals(1, activeLoans.size());
        int loanId = activeLoans.getFirst().id();
        LocalDate originalDueDate = activeLoans.getFirst().dueDate();

        loanService.extendLoanForMember(reader, loanId);
        LocalDate extendedDueDate = loanService.getActiveLoansByMember(reader, reader.getId()).getFirst().dueDate();
        assertEquals(originalDueDate.plusWeeks(2), extendedDueDate);

        List<ActiveLoanDto> allActive = loanService.getAllActiveLoans(librarian);
        assertEquals(1, allActive.size());
        assertEquals("Abigail Thomas", allActive.getFirst().memberName());

        loanService.returnLoan(librarian, loanId);
        assertEquals(2, bookRepository.getById(bookId).orElseThrow().getAvailableCopies());
        assertTrue(loanService.getActiveLoansByMember(reader, reader.getId()).isEmpty());

        List<LoanHistoryDto> history = loanService.getLoanHistoryByMember(reader, reader.getId());
        assertEquals(1, history.size());
        assertEquals("The Left Hand of Darkness", history.getFirst().bookTitle());

        String copyRemoved = bookService.removeBookCopy(librarian, bookId);
        assertTrue(copyRemoved.contains("Total copies: 2 -> 1"));
        assertTrue(copyRemoved.contains("Available copies: 2 -> 1"));

        bookService.deleteBook(librarian, bookId);
        assertTrue(bookService.search("Left Hand").isEmpty());
        assertTrue(bookService.hasRemovedBookMatch("Left Hand"));
        assertFalse(bookRepository.getById(bookId).isPresent());
    }

    @Test
    void memberRepositoryCrudSearchAndCreateLoanRollbackWorkAgainstJdbc() throws SQLException {
        Member newMember = new Member();
        newMember.setFirstName("Nils");
        newMember.setLastName("Paulsson");
        newMember.setEmail("nils.paulsson@email.com");
        newMember.setPassword(PasswordHasher.hash("MySecret123"));

        memberRepository.save(newMember);

        Member loaded = memberRepository.getByEmail("nils.paulsson@email.com").orElseThrow();
        assertTrue(PasswordHasher.verify("MySecret123", loaded.getPassword()));
        assertEquals(1, memberRepository.search(String.valueOf(loaded.getId())).size());
        assertEquals(1, memberRepository.search("Paulsson").size());

        loaded.setStatus("suspended");
        memberRepository.update(loaded);
        assertEquals("suspended", memberRepository.getById(loaded.getId()).orElseThrow().getStatus());

        memberRepository.deleteById(loaded.getId());
        assertTrue(memberRepository.getById(loaded.getId()).isEmpty());

        // Mirror of the table definitions in db/generate-library.sql (keep in sync with schema changes).
        try (Connection connection = DriverManager.getConnection(jdbcUrl, "sa", "");
             Statement stmt = connection.createStatement()) {
            stmt.execute("""
                    INSERT INTO books (id, title, isbn, year_published, total_copies, available_copies, is_active)
                    VALUES (50, 'Zero Stock Book', '978-0-000-00050-0', 2020, 1, 0, 1)
                    """);
        }

        Loan unavailableLoan = new Loan(50, 2, LocalDate.now(), LocalDate.now().plusWeeks(2));
        assertThrows(
                IllegalStateException.class,
                () -> loanRepository.createLoan(unavailableLoan)
        );
        assertTrue(loanRepository.getActiveLoansByMember(2).isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> bookRepository.update(new Book()));
    }

    @Test
    void schemaScriptWidensMemberPasswordColumnForPbkdf2Hashes() throws IOException {
        String sql = Files.readString(Path.of("db/generate-library.sql"));
        assertTrue(sql.contains("password VARCHAR(255)"));
    }
}
