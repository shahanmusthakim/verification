package org.example.unit;

import org.example.Book;
import org.example.BookResponse;
import org.example.BookService;
import org.example.BookStatus;
import org.example.CreateBookRequest;
import org.example.ValidationException;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

@Tag("unit")
@DisplayName("Unit: Dynamic, Repeated & Conditional Assumption Tests")
class DynamicAndRepeatedTest {

    private final BookService guardBookService = new BookService(null, null);

    @TestFactory
    @DisplayName("DynamicTest factory generates blank-field validation cases at runtime")
    Stream<DynamicTest> blankFieldCases_generatedDynamically_throwValidationException() {
        record InvalidCase(String label, CreateBookRequest request) {
        }

        List<InvalidCase> cases = List.of(
                new InvalidCase("null ISBN", CreateBookRequest.builder()
                        .isbn(null).name("Clean Code").author("Robert C. Martin").numberOfPages(464).build()),
                new InvalidCase("whitespace name", CreateBookRequest.builder()
                        .isbn("978-0132350884").name("   ").author("Robert C. Martin").numberOfPages(464).build()),
                new InvalidCase("empty author", CreateBookRequest.builder()
                        .isbn("978-0132350884").name("Clean Code").author("").numberOfPages(464).build()),
                new InvalidCase("negative pages", CreateBookRequest.builder()
                        .isbn("978-0132350884").name("Clean Code").author("Robert C. Martin").numberOfPages(-1).build())
        );

        return cases.stream().map(c -> dynamicTest(
                "Rejects " + c.label(),
                () -> assertThrows(ValidationException.class, () -> guardBookService.registerBook(c.request()))
        ));
    }

    @RepeatedTest(value = 3, name = "{displayName} (repetition {currentRepetition}/{totalRepetitions})")
    @DisplayName("BookResponse.from mapping is deterministic across repeated runs")
    void bookResponseMapping_repeatedRuns_remainsDeterministic(RepetitionInfo repetitionInfo) {
        Book book = Book.builder()
                .isbn("978-0132350884")
                .name("Clean Code")
                .author("Robert C. Martin")
                .status(BookStatus.AVAILABLE)
                .numberOfPages(464)
                .build();

        BookResponse mapped = BookResponse.from(book);
        assertEquals(3, repetitionInfo.getTotalRepetitions());
        assertEquals("978-0132350884", mapped.isbn());
        assertEquals(BookStatus.AVAILABLE, mapped.status());
    }

    @Test
    @DisplayName("Assumptions guard executes checks only when precondition holds")
    void assumptions_preconditionMet_verifiesBookMapping() {
        String javaVersion = System.getProperty("java.specification.version");
        Assumptions.assumeTrue(javaVersion != null && Integer.parseInt(javaVersion) >= 21,
                "Requires Java 21+ runtime");

        Book book = Book.builder()
                .isbn("978-0134685991")
                .name("Effective Java")
                .author("Joshua Bloch")
                .numberOfPages(412)
                .build();

        assertEquals("Effective Java", BookResponse.from(book).name());
    }
}
