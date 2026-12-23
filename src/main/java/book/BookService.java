package book;

import author.Author;
import author.AuthorRepository;
import base.BaseRepository;
import base.BaseService;
import category.Category;
import category.CategoryRepository;
import member.Member;

import java.sql.SQLException;
import java.util.Collections;
import java.util.List;

public class BookService extends BaseService<Book, Integer> {

    private final CategoryRepository categoryRepository;
    private final BookRepository bookRepository;
    private final BookMapper bookMapper;

    public BookService() {
        AuthorRepository authorRepository = new AuthorRepository();
        CategoryRepository categoryRepo = new CategoryRepository();
        this.categoryRepository = categoryRepo;
        this.bookRepository = new BookRepository(authorRepository, categoryRepo);
        this.bookMapper = new BookMapper();
    }

    public BookService(BookRepository bookRepository, CategoryRepository categoryRepository, BookMapper bookMapper) {
        this.bookRepository = bookRepository;
        this.categoryRepository = categoryRepository;
        this.bookMapper = bookMapper;
    }

    @Override
    protected BaseRepository<Book, Integer> getRepository() {
        return bookRepository;
    }

    // Reader

    public List<BookDetailDTO> getAllBooksForReader() throws SQLException {
        return bookRepository.getAll().stream().map(bookMapper::toViewDTO).toList();
    }

    public List<BookDetailDTO> search(String keyword) throws SQLException {
        if (keyword == null || keyword.isBlank()) {
            return Collections.emptyList();
        }
        String term = "%" + keyword.trim() + "%";
        return bookRepository.search(term)
                .stream()
                .map(bookMapper::toViewDTO)
                .toList();
    }

    public boolean hasRemovedBookMatch(String keyword) throws SQLException {
        if (keyword == null || keyword.isBlank()) {
            return false;
        }
        String term = "%" + keyword.trim() + "%";
        return bookRepository.hasInactiveMatch(term);
    }

    // Librarian

    public List<BookManageDTO> getAllBooksForAdmin(Member currentMember) throws SQLException {
        validateLibrarianAccess(currentMember);
        return bookRepository.getAll().stream().map(bookMapper::toManageDTO).toList();
    }

    public List<BookManageDTO> adminSearch(Member currentMember, String keyword) throws SQLException {
        validateLibrarianAccess(currentMember);
        if (keyword == null || keyword.isBlank()) {
            return Collections.emptyList();
        }
        String term = "%" + keyword.trim() + "%";
        return bookRepository.search(term)
                .stream()
                .map(bookMapper::toManageDTO)
                .toList();
    }

    private BookManageDTO getBookManageById(Member currentMember, Integer bookId) throws SQLException {
        return getAllBooksForAdmin(currentMember).stream()
                .filter(b -> b.getId() == bookId)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Book not found."));
    }

    public String removeBookCopy(Member currentMember, Integer bookId) throws SQLException {
        validateLibrarianAccess(currentMember);
        if (bookId == null || bookId <= 0) {
            throw new IllegalArgumentException("Invalid book id.");
        }
        BookManageDTO before = getBookManageById(currentMember, bookId);
        if (before.getAvailableCopies() <= 0) {
            throw new IllegalArgumentException("Cannot remove copy: no removable copies available.");
        }

        boolean removed = bookRepository.reduceBookCopy(bookId);
        if (!removed) {
            throw new IllegalArgumentException("Book not found or no available copies to remove.");
        }

        BookManageDTO after = getBookManageById(currentMember, bookId);
        return "One book copy removed! Total copies: " + before.getTotalCopies() +
                " -> " + after.getTotalCopies()
                + ", Available copies: " + before.getAvailableCopies() + " -> " + after.getAvailableCopies();
    }

    public void deleteBook(Member currentMember, Integer bookId) throws SQLException {
        validateLibrarianAccess(currentMember);
        if (bookId == null || bookId <= 0) {
            throw new IllegalArgumentException("Invalid book id.");
        }
        if (bookRepository.isBookOnLoan(bookId)) {
            throw new IllegalArgumentException("Book is currently on loan.");
        }
        bookRepository.deleteById(bookId);
    }

    public List<Category> getAllCategories() throws SQLException {
        return categoryRepository.getAll();
    }

    public void addBook(Member currentMember, BookCreateDTO dto) throws SQLException {
        validateLibrarianAccess(currentMember);
        validateCreateDto(dto);
        ensureCatExists(dto.getCategoryId());

        Book book = bookMapper.toEntity(dto);

        Author author = new Author();
        author.setFirstName(dto.getAuthorFirstName().trim());
        author.setLastName(dto.getAuthorLastName().trim());

        Category cat = new Category();
        cat.setId(dto.getCategoryId());

        book.getAuthors().add(author);
        book.getCategories().add(cat);

        bookRepository.save(book);
    }

    private void validateCreateDto(BookCreateDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("Book data is required.");
        }
        if (dto.getTitle() == null || dto.getTitle().isBlank()) {
            throw new IllegalArgumentException("Title is required.");
        }
        if (dto.getIsbn() == null || dto.getIsbn().isBlank()) {
            throw new IllegalArgumentException("ISBN is required.");
        }
        if (dto.getYearPublished() < 0) {
            throw new IllegalArgumentException("Invalid year.");
        }
        if (dto.getTotalCopies() < 1) {
            throw new IllegalArgumentException("Total copies must be at least 1");
        }
        if (dto.getAuthorFirstName() == null || dto.getAuthorFirstName().isBlank()) {
            throw new IllegalArgumentException("Author first name is required.");
        }
        if (dto.getAuthorLastName() == null || dto.getAuthorLastName().isBlank()) {
            throw new IllegalArgumentException("Author last name is required.");
        }
    }

    private void ensureCatExists(int categoryId) throws SQLException {
        if (categoryRepository.getById(categoryId).isEmpty()) {
            throw new IllegalArgumentException("Category does not exist.");
        }
    }
}
