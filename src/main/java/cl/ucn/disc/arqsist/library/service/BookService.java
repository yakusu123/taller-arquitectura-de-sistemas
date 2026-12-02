package cl.ucn.disc.arqsist.library.service;

import cl.ucn.disc.arqsist.library.dao.BookDao;
import cl.ucn.disc.arqsist.library.model.Book;

import java.util.List;

public final class BookService {

    private final BookDao dao;

    public BookService(BookDao dao) {
        this.dao = dao;
    }

    public List<Book> listAll() {
        return dao.findAll();
    }

    public Page<Book> listPage(int page, int size) {
        if (page < 1) {
            throw new IllegalArgumentException("page must be >= 1");
        }
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("size must be between 1 and 100");
        }
        long total = dao.count();
        long offset = (long) (page - 1) * size;
        return new Page<>(dao.listPage(offset, size), page, size, total);
    }

    public Book findById(int id) {
        return dao.findById(id);
    }

    public Book create(Book book) {
        book.setAvailableCopies(book.getTotalCopies());
        dao.create(book);
        return book;
    }

    public void borrow(int bookId) {
        Book book = dao.findById(bookId);
        if (book.getAvailableCopies() <= 0) {
            throw new IllegalStateException("No available copies to borrow");
        }
        book.setAvailableCopies(book.getAvailableCopies() - 1);
        dao.update(book);
    }

    public void returnCopy(int bookId) {
        Book book = dao.findById(bookId);
        if (book.getAvailableCopies() >= book.getTotalCopies()) {
            throw new IllegalStateException("All copies are already returned");
        }
        book.setAvailableCopies(book.getAvailableCopies() + 1);
        dao.update(book);
    }
}
