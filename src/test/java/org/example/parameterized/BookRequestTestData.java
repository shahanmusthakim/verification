package org.example.parameterized;

import org.example.CreateBookRequest;
import org.junit.jupiter.params.provider.Arguments;

import java.time.LocalDate;
import java.util.stream.Stream;

/**
 * External @MethodSource provider referenced via fully-qualified "class#method" name.
 */
public final class BookRequestTestData {

    private BookRequestTestData() {
    }

    // VIVA: @MethodSource can point to a static factory in another class using "package.ClassName#methodName".
    public static Stream<Arguments> externalBookRequestCases() {
        return Stream.of(
                Arguments.of(
                        "valid book with optional fields omitted",
                        CreateBookRequest.builder()
                                .isbn("978-0321146533")
                                .name("Test Driven Development")
                                .author("Kent Beck")
                                .numberOfPages(240)
                                .build(),
                        true
                ),
                Arguments.of(
                        "valid book with full metadata",
                        CreateBookRequest.builder()
                                .isbn("978-0132350884")
                                .name("Clean Code")
                                .author("Robert C. Martin")
                                .description("Agile software craftsmanship")
                                .publishDate(LocalDate.of(2008, 8, 1))
                                .numberOfPages(464)
                                .build(),
                        true
                ),
                Arguments.of(
                        "invalid book with blank author",
                        CreateBookRequest.builder()
                                .isbn("978-0000000001")
                                .name("Clean Code")
                                .author("   ")
                                .numberOfPages(464)
                                .build(),
                        false
                )
        );
    }
}
