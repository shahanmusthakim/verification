package org.example.integration;

import org.example.Book;
import org.example.BookRepository;
import org.example.BookStatus;
import org.example.LibraryUser;
import org.example.LibraryUserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("integration")
@DataJpaTest
@ActiveProfiles("test")
@DisplayName("Integration: JPA Repository Slice Tests (H2)")
class RepositoryIntegrationTest {

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private LibraryUserRepository userRepository;

    @Nested
    @DisplayName("BookRepository Queries & Atomic Updates")
    class BookRepositoryTests {

        @Test
        @DisplayName("searchByNameOrAuthor matches case-insensitively across title and author sorted by name")
        void searchByNameOrAuthor_matchesTitleAndAuthorCaseInsensitively() {
            bookRepository.saveAllAndFlush(List.of(
                    book("978-0134757599", "Refactoring", "Martin Fowler", BookStatus.AVAILABLE, null),
                    book("978-0132350884", "Clean Code", "Robert C. Martin", BookStatus.AVAILABLE, null),
                    book("978-0134685991", "Effective Java", "Joshua Bloch", BookStatus.BORROWED, "alice")
            ));

            List<Book> martinMatches = bookRepository.searchByNameOrAuthor("mArTiN");
            assertEquals(List.of("Clean Code", "Refactoring"),
                    martinMatches.stream().map(Book::getName).toList());

            List<Book> titleMatches = bookRepository.searchByNameOrAuthor("effective");
            assertEquals(1, titleMatches.size());
            assertEquals("978-0134685991", titleMatches.get(0).getIsbn());
        }

        @Test
        @DisplayName("status, borrower, and count queries return expected subsets")
        void statusAndBorrowerQueries_returnExpectedBooksAndCounts() {
            bookRepository.saveAllAndFlush(List.of(
                    book("978-0132350884", "Clean Code", "Robert C. Martin", BookStatus.AVAILABLE, null),
                    book("978-0134685991", "Effective Java", "Joshua Bloch", BookStatus.BORROWED, "alice"),
                    book("978-0321146533", "Test Driven Development", "Kent Beck", BookStatus.BORROWED, "bob")
            ));

            assertEquals(1L, bookRepository.countByStatus(BookStatus.AVAILABLE));
            assertEquals(2L, bookRepository.countByStatus(BookStatus.BORROWED));
            assertEquals(List.of("Effective Java"),
                    bookRepository.findByBorrowedByOrderByNameAsc("alice").stream().map(Book::getName).toList());
            assertEquals(List.of("Effective Java", "Test Driven Development"),
                    bookRepository.findByStatusOrderByNameAsc(BookStatus.BORROWED).stream().map(Book::getName).toList());
        }

        @Test
        @DisplayName("reserveIfAvailable and returnIfBorrowed perform atomic state transitions")
        void atomicReserveAndReturn_updateRowsConditionallyAndClearPersistenceContext() {
            bookRepository.saveAndFlush(
                    book("978-0132350884", "Clean Code", "Robert C. Martin", BookStatus.AVAILABLE, null));

            int firstReserve = bookRepository.reserveIfAvailable("978-0132350884", "alice");
            assertEquals(1, firstReserve);

            // Second reserve on same book must affect 0 rows
            int secondReserve = bookRepository.reserveIfAvailable("978-0132350884", "bob");
            assertEquals(0, secondReserve);

            Book reserved = bookRepository.findById("978-0132350884").orElseThrow();
            assertEquals(BookStatus.BORROWED, reserved.getStatus());
            assertEquals("alice", reserved.getBorrowedBy());

            int returnedRows = bookRepository.returnIfBorrowed("978-0132350884");
            assertEquals(1, returnedRows);

            // Second return on already available book must affect 0 rows
            assertEquals(0, bookRepository.returnIfBorrowed("978-0132350884"));

            Book returned = bookRepository.findById("978-0132350884").orElseThrow();
            assertEquals(BookStatus.AVAILABLE, returned.getStatus());
            assertNull(returned.getBorrowedBy());
        }
    }

    @Nested
    @DisplayName("LibraryUserRepository Queries & Constraints")
    class UserRepositoryTests {

        @Test
        @DisplayName("incrementLibraryScore atomically increments score and findAll orders by username")
        void incrementLibraryScoreAndFindAll_workAgainstH2() {
            userRepository.saveAllAndFlush(List.of(
                    user("bob", "Bob", "Johnson"),
                    user("alice", "Alice", "Smith")
            ));

            assertTrue(userRepository.existsByUsername("alice"));
            assertFalse(userRepository.existsByUsername("charlie"));

            int updated = userRepository.incrementLibraryScore("alice");
            assertEquals(1, updated);

            LibraryUser alice = userRepository.findByUsername("alice").orElseThrow();
            assertEquals(1, alice.getLibraryScore());

            assertEquals(List.of("alice", "bob"),
                    userRepository.findAllByOrderByUsernameAsc().stream().map(LibraryUser::getUsername).toList());
        }

        @Test
        @DisplayName("saving duplicate username violates unique column constraint")
        void duplicateUsername_throwsDataIntegrityViolationException() {
            userRepository.saveAndFlush(user("alice", "Alice", "Smith"));

            assertThrows(DataIntegrityViolationException.class,
                    () -> userRepository.saveAndFlush(user("alice", "Alicia", "Jones")));
        }
    }

    private Book book(String isbn, String name, String author, BookStatus status, String borrowedBy) {
        return Book.builder()
                .isbn(isbn)
                .name(name)
                .author(author)
                .status(status)
                .borrowedBy(borrowedBy)
                .publishDate(LocalDate.of(2008, 8, 1))
                .numberOfPages(400)
                .build();
    }

    private LibraryUser user(String username, String firstName, String lastName) {
        return LibraryUser.builder()
                .username(username)
                .firstName(firstName)
                .lastName(lastName)
                .phoneNumber("+1-555-010-1001")
                .email(username + "@example.com")
                .libraryScore(0)
                .build();
    }
}
