package book;

import author.Author;
import category.Category;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookMapperTest {

    private final BookMapper mapper = new BookMapper();

    @Test
    void toViewDtoMapsBookFieldsAuthorsAndCategories() {
        Author author1 = new Author(1, "Ursula", "Le Guin", "American", LocalDate.of(1929, 10, 21));
        Author author2 = new Author(2, "Neil", "Gaiman", "British", LocalDate.of(1960, 11, 10));
        Category cat1 = new Category(1, "Fantasy", "Fantasy fiction");
        Category cat2 = new Category(2, "Classic", "Classic literature");

        Book book = new Book(
                "A Wizard of Earthsea",
                7,
                "978-0-547-72202-3",
                1968,
                5,
                3,
                "A young mage learns balance.",
                "English",
                205,
                List.of(author1, author2),
                List.of(cat1, cat2)
        );

        BookDetailDTO dto = mapper.toViewDTO(book);

        assertEquals(7, dto.getId());
        assertEquals("A Wizard of Earthsea", dto.getTitle());
        assertEquals("978-0-547-72202-3", dto.getIsbn());
        assertEquals(1968, dto.getYearPublished());
        assertEquals(3, dto.getAvailableCopies());
        assertEquals("A young mage learns balance.", dto.getSummary());
        assertEquals("English", dto.getLang());
        assertEquals(205, dto.getPageCount());
        assertEquals(List.of("Ursula Le Guin", "Neil Gaiman"), dto.getAuthorNames());
        assertEquals(List.of("Fantasy", "Classic"), dto.getCategoryNames());
    }

    @Test
    void toManageDtoIncludesTotalCopies() {
        Book book = new Book(
                "Clean Code",
                12,
                "978-0-132-35088-4",
                2008,
                4,
                1,
                "Handbook of agile software craftsmanship.",
                "English",
                464,
                List.of(new Author(3, "Robert", "Martin", "American", null)),
                List.of(new Category(4, "Programming", "Software development"))
        );

        BookManageDTO dto = mapper.toManageDTO(book);

        assertEquals(12, dto.getId());
        assertEquals("Clean Code", dto.getTitle());
        assertEquals(1, dto.getAvailableCopies());
        assertEquals(4, dto.getTotalCopies());
        assertEquals(List.of("Robert Martin"), dto.getAuthorNames());
        assertEquals(List.of("Programming"), dto.getCategoryNames());
    }

    @Test
    void toEntityInitializesAvailableCopiesEqualToTotalCopies() {
        BookCreateDTO createDto = new BookCreateDTO();
        createDto.setTitle("Effective Java");
        createDto.setIsbn("978-0-134-68599-1");
        createDto.setYearPublished(2018);
        createDto.setTotalCopies(6);
        createDto.setSummary("Best practices for the Java platform.");
        createDto.setLanguage("English");
        createDto.setPageCount(416);

        Book entity = mapper.toEntity(createDto);

        assertEquals("Effective Java", entity.getTitle());
        assertEquals("978-0-134-68599-1", entity.getIsbn());
        assertEquals(2018, entity.getYearPublished());
        assertEquals(6, entity.getTotalCopies());
        assertEquals(6, entity.getAvailableCopies());
        assertEquals("Best practices for the Java platform.", entity.getSummary());
        assertEquals("English", entity.getLang());
        assertEquals(416, entity.getPageCount());
        assertTrue(entity.getAuthors().isEmpty());
        assertTrue(entity.getCategories().isEmpty());
    }
}
