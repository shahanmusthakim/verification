package org.example.assertions;

import org.example.Book;
import org.example.BookResponse;
import org.example.BookStatus;
import org.example.LibraryUser;
import org.example.UserResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;
import static org.junit.jupiter.api.Assertions.assertLinesMatch;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("assertions")
@DisplayName("Stage 1: Domain & DTO Assertions")
class BookAssertionsTest {

        @Nested
        @DisplayName("Book entity and DTO field assertions")
        class BookFieldAndMappingTests {

                @Test
                @DisplayName("assertAll verifies every field of a newly built Book at once")
                void bookBuilder_allFieldsSet_matchesEveryFieldInGroupedAssertion() {
                        LocalDate publishDate = LocalDate.of(2008, 8, 1);
                        Book book = Book.builder()
                                        .isbn("978-0132350884")
                                        .name("Clean Code")
                                        .author("Robert C. Martin")
                                        .status(BookStatus.AVAILABLE)
                                        .borrowedBy(null)
                                        .description("A handbook of agile software craftsmanship.")
                                        .publishDate(publishDate)
                                        .numberOfPages(464)
                                        .build();

                        assertAll("Clean Code entity fields",
                                        () -> assertEquals("978-0132350884", book.getIsbn()),
                                        () -> assertEquals("Clean Code", book.getName()),
                                        () -> assertEquals("Robert C. Martin", book.getAuthor()),
                                        () -> assertSame(BookStatus.AVAILABLE, book.getStatus()),
                                        () -> assertNull(book.getBorrowedBy()),
                                        () -> assertNotNull(book.getDescription()),
                                        () -> assertEquals(publishDate, book.getPublishDate()),
                                        () -> assertEquals(464, book.getNumberOfPages()));
                }

                @Test
                @DisplayName("BookResponse.from maps Book and UserResponse.from maps LibraryUser accurately")
                void responseMapping_bookAndUserEntities_mapAllFieldsAndUseLazyMessage() {
                        Book newBook = Book.builder()
                                        .isbn("978-0134685991")
                                        .name("Effective Java")
                                        .author("Joshua Bloch")
                                        .numberOfPages(412)
                                        .build();

                        BookResponse bookResponse = BookResponse.from(newBook);
                        assertEquals(BookStatus.AVAILABLE, bookResponse.status(),
                                        () -> "Expected new book '" + bookResponse.name()
                                                        + "' to default to AVAILABLE");
                        assertNull(bookResponse.borrowedBy());
                        assertNotEquals(BookStatus.BORROWED, bookResponse.status());
                        assertTrue(bookResponse.numberOfPages() > 0);
                        assertFalse(bookResponse.name().isBlank());

                        LibraryUser alice = LibraryUser.builder()
                                        .id(1L)
                                        .username("alice")
                                        .firstName("Alice")
                                        .lastName("Smith")
                                        .phoneNumber("+1-555-010-1001")
                                        .email("alice@example.com")
                                        .libraryScore(3)
                                        .build();

                        UserResponse userResponse = UserResponse.from(alice);
                        assertEquals("alice", userResponse.username());
                        assertEquals(3, userResponse.libraryScore());
                }

                @Test
                @DisplayName("assertSame matches enum singletons while assertNotSame distinguishes separate Book objects")
                void identityVsEquality_enumAndBooks_distinguishSameReferenceFromSeparateObjects() {
                        Book firstCopy = Book.builder()
                                        .isbn("978-0132350884")
                                        .name("Clean Code")
                                        .author("Robert C. Martin")
                                        .status(BookStatus.AVAILABLE)
                                        .numberOfPages(464)
                                        .build();
                        Book secondCopy = Book.builder()
                                        .isbn("978-0132350884")
                                        .name("Clean Code")
                                        .author("Robert C. Martin")
                                        .status(BookStatus.AVAILABLE)
                                        .numberOfPages(464)
                                        .build();

                        assertSame(BookStatus.AVAILABLE, firstCopy.getStatus());
                        assertSame(firstCopy.getStatus(), secondCopy.getStatus());
                        assertNotSame(firstCopy, secondCopy);
                        assertEquals(BookResponse.from(firstCopy), BookResponse.from(secondCopy));
                }
        }

        @Nested
        @DisplayName("Collection, line-matching, and performance assertions")
        class CollectionAndPerformanceTests {

                @Test
                @DisplayName("assertArrayEquals verifies BookStatus.values order and assertIterableEquals checks ISBN list")
                void collections_bookStatusesAndIsbnList_matchExpectedOrder() {
                        BookStatus[] expectedStatuses = { BookStatus.AVAILABLE, BookStatus.BORROWED };
                        assertArrayEquals(expectedStatuses, BookStatus.values());

                        List<Book> books = List.of(
                                        Book.builder().isbn("978-0132350884").name("Clean Code")
                                                        .author("Robert C. Martin").numberOfPages(464).build(),
                                        Book.builder().isbn("978-0134685991").name("Effective Java")
                                                        .author("Joshua Bloch").numberOfPages(412).build());

                        List<String> expectedIsbns = List.of("978-0132350884", "978-0134685991");
                        List<String> actualIsbns = books.stream().map(BookResponse::from).map(BookResponse::isbn)
                                        .toList();
                        assertIterableEquals(expectedIsbns, actualIsbns);
                }

                @Test
                @DisplayName("assertLinesMatch verifies book title lines including a regex pattern line")
                void bookTitles_listWithEditionNote_matchesExactAndRegexLines() {
                        List<String> expectedPatterns = List.of(
                                        "Clean Code",
                                        "Effective Java",
                                        "Refactoring \\(\\d+nd Edition\\)");
                        List<String> actualTitles = List.of(
                                        "Clean Code",
                                        "Effective Java",
                                        "Refactoring (2nd Edition)");

                        assertLinesMatch(expectedPatterns, actualTitles);
                }

                @Test
                @DisplayName("assertTimeout confirms mapping 1000 Book objects to BookResponse finishes under 500 ms")
                void mapToBookResponse_oneThousandBooks_completesWithinTimeout() {
                        List<Book> thousandBooks = new ArrayList<>(1000);
                        for (int i = 1; i <= 1000; i++) {
                                thousandBooks.add(Book.builder()
                                                .isbn("978-000000" + i)
                                                .name("Catalog Book " + i)
                                                .author("Author " + i)
                                                .status(BookStatus.AVAILABLE)
                                                .numberOfPages(200 + (i % 300))
                                                .build());
                        }

                        List<BookResponse> mapped = assertTimeout(Duration.ofMillis(500),
                                        () -> thousandBooks.stream().map(BookResponse::from).toList());
                        assertEquals(1000, mapped.size());
                }

        }
}
