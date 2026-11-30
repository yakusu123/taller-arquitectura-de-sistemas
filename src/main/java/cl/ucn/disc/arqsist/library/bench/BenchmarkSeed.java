package cl.ucn.disc.arqsist.library.bench;
import cl.ucn.disc.arqsist.library.dao.BookDao;
import cl.ucn.disc.arqsist.library.dao.LoanDao;
import cl.ucn.disc.arqsist.library.dao.MemberDao;
import cl.ucn.disc.arqsist.library.dao.ReservationDao;
import cl.ucn.disc.arqsist.library.db.Database;
import cl.ucn.disc.arqsist.library.model.Book;
import cl.ucn.disc.arqsist.library.model.Loan;
import cl.ucn.disc.arqsist.library.model.Member;
import cl.ucn.disc.arqsist.library.model.Reservation;
import com.j256.ormlite.misc.TransactionManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class BenchmarkSeed {
    private static final String DB_FILE = "database-bench.db";
    private static final String JDBC_URL = "jdbc:sqlite:" + DB_FILE;
    private static final int BOOKS = 10_000;
    private static final int MEMBERS = 1_000;
    private static final int LOANS = 5_000;
    private static final int OVERDUE = 1_000;
    private static final int RESERVATIONS = 1_000;

    private BenchmarkSeed() {
    }

    public static void main(String[] args) throws Exception {
        Files.deleteIfExists(Path.of(DB_FILE));
        Files.deleteIfExists(Path.of(DB_FILE + "-wal"));
        Files.deleteIfExists(Path.of(DB_FILE + "-shm"));
        Database db = new Database(JDBC_URL);
        BookDao bookDao = new BookDao(db.connectionSource());
        MemberDao memberDao = new MemberDao(db.connectionSource());
        LoanDao loanDao = new LoanDao(db.connectionSource());
        ReservationDao reservationDao = new ReservationDao(db.connectionSource());

        LocalDate today = LocalDate.now();

        TransactionManager.callInTransaction(db.connectionSource(), () -> {
            List<Book> books = new ArrayList<>(BOOKS);
            for (int i = 1; i <= BOOKS; i++) {
                Book book = new Book("Book " + i, "Author " + (i % 100),
                        String.format("%013d", i), 3);
                bookDao.create(book);
                books.add(book);
            }

            List<Member> members = new ArrayList<>(MEMBERS);
            for (int i = 1; i <= MEMBERS; i++) {
                Member member = new Member("Member " + i, "member" + i + "@example.com");
                memberDao.create(member);
                members.add(member);
            }

            for (int i = 0; i < LOANS; i++) {
                LocalDate dueDate = i < OVERDUE ? today.minusDays(5) : today.plusDays(10);
                loanDao.create(new Loan(members.get(i % MEMBERS), books.get(i % BOOKS),
                        today.minusDays(20), dueDate));
            }

            for (int i = 0; i < RESERVATIONS; i++) {
                reservationDao.create(new Reservation(members.get(i % MEMBERS),
                        books.get(i % BOOKS), today.minusDays(1)));
            }

            return null;
        });

        Files.createDirectories(Path.of("docs/bench"));
        StringBuilder csv = new StringBuilder("bookId\n");
        for (int i = 1; i <= BOOKS; i++) {
            csv.append(i).append('\n');
        }
        Files.writeString(Path.of("docs/bench/book-ids.csv"), csv.toString());

        System.out.println("benchmark database ready: " + BOOKS + " books, "
                + MEMBERS + " members, " + LOANS + " loans, "
                + RESERVATIONS + " reservations");
    }
}
