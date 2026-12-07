package org.example.unit;

import org.example.Book;
import org.example.BookNotAvailableException;
import org.example.BookNotFoundException;
import org.example.BookRepository;
import org.example.BookResponse;
import org.example.BookService;
import org.example.BookStatus;
import org.example.CreateBookRequest;
import org.example.DuplicateResourceException;
import org.example.LibraryUserRepository;
import org.example.UserNotFoundException;
import org.example.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@Tag("unit")
@ExtendWith(MockitoExtension.class)
@DisplayName("Unit: BookService Business Logic")
class BookServiceUnitTest {

    @Mock
    private BookRepository bookRepository;

    @Mock
    private LibraryUserRepository userRepository;

    @InjectMocks
    private BookService bookService;

    @Nested
    @DisplayName("registerBook")
    class RegisterBookTests {

        @Test
        @DisplayName("trims fields, defaults status to AVAILABLE, and sets blank description to null")
        void registerBook_trimsInputsAndSavesBook() {
            CreateBookRequest request = CreateBookRequest.builder()
                    .isbn("  978-0132350884  ")
                    .name("  Clean Code  ")
                    .author("  Robert C. Martin  ")
                    .description("   ")
                    .publishDate(LocalDate.of(2008, 8, 1))
                    .numberOfPages(464)
                    .build();

            when(bookRepository.existsById("978-0132350884")).thenReturn(false);
            when(bookRepository.save(any(Book.class))).thenAnswer(inv -> inv.getArgument(0));

            BookResponse response = bookService.registerBook(request);

            ArgumentCaptor<Book> captor = ArgumentCaptor.forClass(Book.class);
            verify(bookRepository).save(captor.capture());
            Book saved = captor.getValue();

            assertEquals("978-0132350884", saved.getIsbn());
            assertEquals("Clean Code", saved.getName());
            assertEquals("Robert C. Martin", saved.getAuthor());
            assertNull(saved.getDescription());
            assertEquals(BookStatus.AVAILABLE, saved.getStatus());
            assertNull(saved.getBorrowedBy());
            assertEquals("978-0132350884", response.isbn());
        }

        @Test
        @DisplayName("throws DuplicateResourceException when ISBN already exists")
        void registerBook_duplicateIsbn_throwsDuplicateResourceException() {
            CreateBookRequest request = CreateBookRequest.builder()
                    .isbn("978-0132350884")
                    .name("Clean Code")
                    .author("Robert C. Martin")
                    .numberOfPages(464)
                    .build();

            when(bookRepository.existsById("978-0132350884")).thenReturn(true);

            DuplicateResourceException ex = assertThrows(
                    DuplicateResourceException.class,
                    () -> bookService.registerBook(request));

            assertEquals("Book already exists with ISBN: 978-0132350884", ex.getMessage());
            verify(bookRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("Catalog Queries & Counts")
    class QueryTests {

        @Test
        @DisplayName("getBookByIsbn trims ISBN and returns mapped response")
        void getBookByIsbn_found_returnsBookResponse() {
            Book book = sampleBook("978-0132350884", BookStatus.AVAILABLE, null);
            when(bookRepository.findById("978-0132350884")).thenReturn(Optional.of(book));

            BookResponse response = bookService.getBookByIsbn(" 978-0132350884 ");

            assertEquals("Clean Code", response.name());
            verify(bookRepository).findById("978-0132350884");
        }

        @Test
        @DisplayName("getBookByIsbn throws BookNotFoundException when missing")
        void getBookByIsbn_missing_throwsBookNotFoundException() {
            when(bookRepository.findById("978-9999999999")).thenReturn(Optional.empty());

            assertThrows(BookNotFoundException.class, () -> bookService.getBookByIsbn("978-9999999999"));
        }

        @Test
        @DisplayName("searchBooks delegates non-blank trimmed query to searchByNameOrAuthor")
        void searchBooks_nonBlankQuery_callsSearchByNameOrAuthor() {
            Book book = sampleBook("978-0132350884", BookStatus.AVAILABLE, null);
            when(bookRepository.searchByNameOrAuthor("clean")).thenReturn(List.of(book));

            List<BookResponse> results = bookService.searchBooks("  clean  ");

            assertEquals(1, results.size());
            verify(bookRepository).searchByNameOrAuthor("clean");
            verify(bookRepository, never()).findAllByOrderByNameAsc();
        }

        @Test
        @DisplayName("searchBooks delegates null query to findAllByOrderByNameAsc")
        void searchBooks_nullQuery_callsFindAll() {
            when(bookRepository.findAllByOrderByNameAsc()).thenReturn(List.of());

            List<BookResponse> results = bookService.searchBooks(null);

            assertEquals(0, results.size());
            verify(bookRepository).findAllByOrderByNameAsc();
        }

        @Test
        @DisplayName("getBooksByBorrower trims username and rejects blank username")
        void getBooksByBorrower_validAndBlankInputs() {
            Book borrowed = sampleBook("978-0132350884", BookStatus.BORROWED, "alice");
            when(bookRepository.findByBorrowedByOrderByNameAsc("alice")).thenReturn(List.of(borrowed));

            List<BookResponse> results = bookService.getBooksByBorrower(" alice ");
            assertEquals(1, results.size());
            assertEquals("alice", results.get(0).borrowedBy());

            assertThrows(ValidationException.class, () -> bookService.getBooksByBorrower("   "));
        }

        @Test
        @DisplayName("countBooks and countByStatus delegate to BookRepository")
        void countMethods_delegateToRepository() {
            when(bookRepository.count()).thenReturn(5L);
            when(bookRepository.countByStatus(BookStatus.AVAILABLE)).thenReturn(3L);

            assertEquals(5L, bookService.countBooks());
            assertEquals(3L, bookService.countByStatus(BookStatus.AVAILABLE));
        }
    }

    @Nested
    @DisplayName("reserveBook")
    class ReserveBookTests {

        @Test
        @DisplayName("reserves available book for existing user")
        void reserveBook_availableBookAndExistingUser_returnsBorrowedBook() {
            Book borrowedBook = sampleBook("978-0132350884", BookStatus.BORROWED, "alice");

            when(userRepository.existsByUsername("alice")).thenReturn(true);
            when(bookRepository.reserveIfAvailable("978-0132350884", "alice")).thenReturn(1);
            when(bookRepository.findById("978-0132350884")).thenReturn(Optional.of(borrowedBook));

            BookResponse response = bookService.reserveBook(" 978-0132350884 ", " alice ");

            assertEquals(BookStatus.BORROWED, response.status());
            assertEquals("alice", response.borrowedBy());
        }

        @Test
        @DisplayName("throws UserNotFoundException without touching BookRepository when user does not exist")
        void reserveBook_unknownUser_throwsUserNotFoundException() {
            when(userRepository.existsByUsername("ghost")).thenReturn(false);

            assertThrows(UserNotFoundException.class,
                    () -> bookService.reserveBook("978-0132350884", "ghost"));

            verifyNoInteractions(bookRepository);
        }

        @Test
        @DisplayName("throws BookNotFoundException when update returns 0 and ISBN does not exist")
        void reserveBook_missingBook_throwsBookNotFoundException() {
            when(userRepository.existsByUsername("alice")).thenReturn(true);
            when(bookRepository.reserveIfAvailable("978-0000000000", "alice")).thenReturn(0);
            when(bookRepository.existsById("978-0000000000")).thenReturn(false);

            assertThrows(BookNotFoundException.class,
                    () -> bookService.reserveBook("978-0000000000", "alice"));
        }

        @Test
        @DisplayName("throws BookNotAvailableException when book exists but is already borrowed")
        void reserveBook_alreadyBorrowed_throwsBookNotAvailableException() {
            when(userRepository.existsByUsername("alice")).thenReturn(true);
            when(bookRepository.reserveIfAvailable("978-0132350884", "alice")).thenReturn(0);
            when(bookRepository.existsById("978-0132350884")).thenReturn(true);

            assertThrows(BookNotAvailableException.class,
                    () -> bookService.reserveBook("978-0132350884", "alice"));
        }
    }

    @Nested
    @DisplayName("returnBook")
    class ReturnBookTests {

        @Test
        @DisplayName("returns borrowed book and increments borrower's libraryScore")
        void returnBook_borrowedBook_marksAvailableAndIncrementsScore() {
            Book borrowed = sampleBook("978-0132350884", BookStatus.BORROWED, "alice");
            Book available = sampleBook("978-0132350884", BookStatus.AVAILABLE, null);

            when(bookRepository.findById("978-0132350884")).thenReturn(Optional.of(borrowed), Optional.of(available));
            when(bookRepository.returnIfBorrowed("978-0132350884")).thenReturn(1);
            when(userRepository.incrementLibraryScore("alice")).thenReturn(1);

            BookResponse response = bookService.returnBook("978-0132350884");

            assertEquals(BookStatus.AVAILABLE, response.status());
            assertNull(response.borrowedBy());
            verify(userRepository).incrementLibraryScore("alice");
        }

        @Test
        @DisplayName("throws BookNotFoundException when ISBN does not exist")
        void returnBook_missingBook_throwsBookNotFoundException() {
            when(bookRepository.findById("978-0000000000")).thenReturn(Optional.empty());

            assertThrows(BookNotFoundException.class, () -> bookService.returnBook("978-0000000000"));
        }

        @Test
        @DisplayName("throws BookNotAvailableException when book is already AVAILABLE")
        void returnBook_notBorrowed_throwsBookNotAvailableException() {
            Book available = sampleBook("978-0132350884", BookStatus.AVAILABLE, null);
            when(bookRepository.findById("978-0132350884")).thenReturn(Optional.of(available));

            assertThrows(BookNotAvailableException.class, () -> bookService.returnBook("978-0132350884"));
            verify(bookRepository, never()).returnIfBorrowed(any());
            verifyNoInteractions(userRepository);
        }

        @Test
        @DisplayName("throws BookNotAvailableException when atomic returnIfBorrowed updates 0 rows")
        void returnBook_concurrentReturnReturnsZero_throwsBookNotAvailableException() {
            Book borrowed = sampleBook("978-0132350884", BookStatus.BORROWED, "alice");
            when(bookRepository.findById("978-0132350884")).thenReturn(Optional.of(borrowed));
            when(bookRepository.returnIfBorrowed("978-0132350884")).thenReturn(0);

            assertThrows(BookNotAvailableException.class, () -> bookService.returnBook("978-0132350884"));
            verifyNoInteractions(userRepository);
        }

        @Test
        @DisplayName("succeeds even if borrower record is missing when incrementing score")
        void returnBook_missingBorrowerScoreRowZero_stillReturnsAvailableBook() {
            Book borrowed = sampleBook("978-0132350884", BookStatus.BORROWED, "deleted-user");
            Book available = sampleBook("978-0132350884", BookStatus.AVAILABLE, null);

            when(bookRepository.findById("978-0132350884")).thenReturn(Optional.of(borrowed), Optional.of(available));
            when(bookRepository.returnIfBorrowed("978-0132350884")).thenReturn(1);
            when(userRepository.incrementLibraryScore("deleted-user")).thenReturn(0);

            BookResponse response = bookService.returnBook("978-0132350884");

            assertEquals(BookStatus.AVAILABLE, response.status());
            verify(userRepository).incrementLibraryScore("deleted-user");
        }
    }

    private Book sampleBook(String isbn, BookStatus status, String borrowedBy) {
        return Book.builder()
                .isbn(isbn)
                .name("Clean Code")
                .author("Robert C. Martin")
                .status(status)
                .borrowedBy(borrowedBy)
                .numberOfPages(464)
                .build();
    }
}
