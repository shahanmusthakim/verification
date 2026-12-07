package org.example.parameterized;

import org.example.Book;
import org.example.BookRepository;
import org.example.BookResponse;
import org.example.BookService;
import org.example.BookStatus;
import org.example.CreateBookRequest;
import org.example.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.EmptySource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Tag("parameterized")
@DisplayName("Stage 2: BookService Parameterized Tests")
class BookParameterizedTest {

        private final BookService guardBookService = new BookService(null, null);

        @ParameterizedTest(name = "{index}: pages={0} throws ValidationException")
        @ValueSource(ints = { -5, -1, 0 })
        @DisplayName("registerBook rejects non-positive page counts via @ValueSource(ints)")
        void registerBook_invalidPages_throwsValidationException(int invalidPages) {
                CreateBookRequest request = CreateBookRequest.builder()
                                .isbn("978-0132350884")
                                .name("Clean Code")
                                .author("Robert C. Martin")
                                .numberOfPages(invalidPages)
                                .build();

                assertThrows(ValidationException.class, () -> guardBookService.registerBook(request));
        }

        @ParameterizedTest(name = "{index}: blank=\"{0}\" throws ValidationException")
        @ValueSource(strings = { "", " ", "\t" })
        @DisplayName("registerBook rejects blank isbn, name, and author via @ValueSource(strings)")
        void registerBook_blankRequiredFields_throwsValidationException(String blankValue) {
                CreateBookRequest blankIsbn = CreateBookRequest.builder()
                                .isbn(blankValue).name("Clean Code").author("Robert C. Martin").numberOfPages(464)
                                .build();
                CreateBookRequest blankName = CreateBookRequest.builder()
                                .isbn("978-0132350884").name(blankValue).author("Robert C. Martin").numberOfPages(464)
                                .build();
                CreateBookRequest blankAuthor = CreateBookRequest.builder()
                                .isbn("978-0132350884").name("Clean Code").author(blankValue).numberOfPages(464)
                                .build();

                assertThrows(ValidationException.class, () -> guardBookService.registerBook(blankIsbn));
                assertThrows(ValidationException.class, () -> guardBookService.registerBook(blankName));
                assertThrows(ValidationException.class, () -> guardBookService.registerBook(blankAuthor));
        }

        @ParameterizedTest(name = "{index}: null request throws ValidationException")
        @NullSource
        @DisplayName("registerBook rejects null request via @NullSource")
        void registerBook_nullRequest_throwsValidationException(CreateBookRequest nullRequest) {
                assertThrows(ValidationException.class, () -> guardBookService.registerBook(nullRequest));
        }

        @ParameterizedTest(name = "{index}: empty query=\"{0}\" returns all books")
        @EmptySource
        @DisplayName("searchBooks with empty string calls findAllByOrderByNameAsc via @EmptySource")
        void searchBooks_emptyQuery_callsFindAll(String emptyQuery) {
                BookRepository bookRepo = mock(BookRepository.class);
                BookService service = new BookService(bookRepo, null);
                Book cleanCode = Book.builder()
                                .isbn("978-0132350884")
                                .name("Clean Code")
                                .author("Robert C. Martin")
                                .status(BookStatus.AVAILABLE)
                                .numberOfPages(464)
                                .build();
                when(bookRepo.findAllByOrderByNameAsc()).thenReturn(List.of(cleanCode));

                List<BookResponse> result = service.searchBooks(emptyQuery);

                assertEquals(1, result.size());
                assertEquals("Clean Code", result.get(0).name());
        }

        @ParameterizedTest(name = "{index}: isbn={0} throws ValidationException")
        @NullAndEmptySource
        @DisplayName("getBookByIsbn rejects null and empty ISBN via @NullAndEmptySource")
        void getBookByIsbn_nullOrEmpty_throwsValidationException(String invalidIsbn) {
                assertThrows(ValidationException.class, () -> guardBookService.getBookByIsbn(invalidIsbn));
        }

        @ParameterizedTest(name = "{index}: status={0}")
        @EnumSource(BookStatus.class)
        @DisplayName("getBooksByStatus handles every BookStatus enum value via @EnumSource")
        void getBooksByStatus_allStatuses_returnsMatchingStatus(BookStatus status) {
                BookRepository bookRepo = mock(BookRepository.class);
                BookService service = new BookService(bookRepo, null);
                Book book = Book.builder()
                                .isbn("978-0132350884")
                                .name("Clean Code")
                                .author("Robert C. Martin")
                                .status(status)
                                .borrowedBy(status == BookStatus.BORROWED ? "alice" : null)
                                .numberOfPages(464)
                                .build();
                when(bookRepo.findByStatusOrderByNameAsc(status)).thenReturn(List.of(book));

                List<BookResponse> results = service.getBooksByStatus(status);

                assertEquals(1, results.size());
                assertEquals(status, results.get(0).status());
        }

        @ParameterizedTest(name = "{index}: CSV book isbn={0}, name={1}")
        @CsvFileSource(resources = "/books.csv", numLinesToSkip = 1)
        @DisplayName("registerBook accepts all valid books loaded from books.csv via @CsvFileSource")
        void registerBook_validCsvRows_savesAvailableBook(
                        String isbn,
                        String name,
                        String author,
                        String description,
                        LocalDate publishDate,
                        Integer numberOfPages) {
                BookRepository bookRepo = mock(BookRepository.class);
                BookService service = new BookService(bookRepo, null);
                when(bookRepo.existsById(isbn)).thenReturn(false);
                when(bookRepo.save(any(Book.class))).thenAnswer(inv -> inv.getArgument(0));

                CreateBookRequest request = CreateBookRequest.builder()
                                .isbn(isbn)
                                .name(name)
                                .author(author)
                                .description(description)
                                .publishDate(publishDate)
                                .numberOfPages(numberOfPages)
                                .build();

                BookResponse response = service.registerBook(request);

                assertEquals(isbn, response.isbn());
                assertEquals(name, response.name());
                assertEquals(BookStatus.AVAILABLE, response.status());
                assertNull(response.borrowedBy());
        }

        @ParameterizedTest(name = "{index}: {0} -> valid={2}")
        @MethodSource("sameClassBookRequestCases")
        @DisplayName("registerBook matches expected outcome using same-class @MethodSource")
        void registerBook_sameClassMethodSource_matchesExpectedOutcome(
                        String caseDescription,
                        CreateBookRequest request,
                        boolean shouldSucceed) {
                assertBookRequestOutcome(request, shouldSucceed);
        }

        static Stream<Arguments> sameClassBookRequestCases() {
                return Stream.of(
                                Arguments.of("valid book Clean Code",
                                                CreateBookRequest.builder()
                                                                .isbn("978-0132350884")
                                                                .name("Clean Code")
                                                                .author("Robert C. Martin")
                                                                .numberOfPages(464)
                                                                .build(),
                                                true),
                                Arguments.of("valid book with 1 page",
                                                CreateBookRequest.builder()
                                                                .isbn("978-0134685991")
                                                                .name("Effective Java")
                                                                .author("Joshua Bloch")
                                                                .numberOfPages(1)
                                                                .build(),
                                                true),
                                Arguments.of("invalid book with blank ISBN",
                                                CreateBookRequest.builder()
                                                                .isbn(" ")
                                                                .name("Refactoring")
                                                                .author("Martin Fowler")
                                                                .numberOfPages(448)
                                                                .build(),
                                                false));
        }

        @ParameterizedTest(name = "{index}: {0} -> valid={2}")
        @MethodSource("org.example.parameterized.BookRequestTestData#externalBookRequestCases")
        @DisplayName("registerBook matches expected outcome using external @MethodSource")
        void registerBook_externalMethodSource_matchesExpectedOutcome(
                        String caseDescription,
                        CreateBookRequest request,
                        boolean shouldSucceed) {
                assertBookRequestOutcome(request, shouldSucceed);
        }

        private void assertBookRequestOutcome(CreateBookRequest request, boolean shouldSucceed) {
                if (shouldSucceed) {
                        BookRepository bookRepo = mock(BookRepository.class);
                        BookService service = new BookService(bookRepo, null);
                        when(bookRepo.existsById(request.getIsbn().trim())).thenReturn(false);
                        when(bookRepo.save(any(Book.class))).thenAnswer(inv -> inv.getArgument(0));

                        BookResponse response = service.registerBook(request);
                        assertEquals(BookStatus.AVAILABLE, response.status());
                        assertEquals(request.getIsbn().trim(), response.isbn());
                } else {
                        assertThrows(ValidationException.class, () -> guardBookService.registerBook(request));
                }
        }
}
