package cl.ucn.disc.arqsist.library;
import cl.ucn.disc.arqsist.library.dao.BookDao;
import cl.ucn.disc.arqsist.library.db.Database;
import cl.ucn.disc.arqsist.library.model.Book;
import cl.ucn.disc.arqsist.library.service.BookService;
import cl.ucn.disc.arqsist.library.service.Page;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BookPaginationTest {
    private BookService bookService;

    @BeforeEach
    void setUp() throws Exception {
        Database db = new Database("jdbc:sqlite::memory:");
        bookService = new BookService(new BookDao(db.connectionSource()));
        for (int i = 1; i <= 25; i++) {
            bookService.create(new Book("Book " + i, "Author " + i, String.format("%013d", i), 3));
        }
    }

    @Test
    void returnsRequestedPageSizeAndOrder() {
        Page<Book> first = bookService.listPage(1, 20);
        assertEquals(20, first.items().size());
        assertEquals(1, first.page());
        assertEquals(20, first.size());
        assertEquals(25, first.total());
        assertEquals(1, first.items().get(0).getId());
        assertEquals(20, first.items().get(19).getId());
        Page<Book> second = bookService.listPage(2, 10);
        assertEquals(10, second.items().size());
        assertEquals(11, second.items().get(0).getId());
        assertEquals(20, second.items().get(9).getId());
    }

    @Test
    void returnsEmptyItemsPastLastPageWithTrueTotal() {
        Page<Book> pastEnd = bookService.listPage(1000, 100);
        assertTrue(pastEnd.items().isEmpty());
        assertEquals(25, pastEnd.total());
    }

    @Test
    void rejectsInvalidPageOrSize() {
        assertThrows(IllegalArgumentException.class, () -> bookService.listPage(0, 20));
        assertThrows(IllegalArgumentException.class, () -> bookService.listPage(1, 0));
        assertThrows(IllegalArgumentException.class, () -> bookService.listPage(1, 101));
    }
}
