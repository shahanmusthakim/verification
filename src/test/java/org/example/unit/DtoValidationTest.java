package org.example.unit;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.example.CreateBookRequest;
import org.example.ReserveBookRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("unit")
@DisplayName("Unit: CreateBookRequest & ReserveBookRequest Bean Validation")
class DtoValidationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        validatorFactory.close();
    }

    @ParameterizedTest(name = "{index}: isbn={0}, name={1}, author={2}, pages={3} -> valid={4}")
    @CsvSource({
            "978-0132350884, Clean Code, Robert C. Martin, 464, true",
            "'', Clean Code, Robert C. Martin, 464, false",
            "978-0132350884, ' ', Robert C. Martin, 464, false",
            "978-0132350884, Clean Code, '', 464, false",
            "978-0132350884, Clean Code, Robert C. Martin, 0, false",
            "978-0132350884, Clean Code, Robert C. Martin, -10, false"
    })
    @DisplayName("CreateBookRequest enforces @NotBlank and @Positive constraints")
    void createBookRequest_beanValidation(
            String isbn,
            String name,
            String author,
            Integer pages,
            boolean expectedValid
    ) {
        CreateBookRequest request = CreateBookRequest.builder()
                .isbn(isbn)
                .name(name)
                .author(author)
                .numberOfPages(pages)
                .build();

        Set<ConstraintViolation<CreateBookRequest>> violations = validator.validate(request);
        assertEquals(expectedValid, violations.isEmpty());
    }

    @Test
    @DisplayName("CreateBookRequest rejects null numberOfPages with @NotNull message")
    void createBookRequest_nullPages_reportsViolation() {
        CreateBookRequest request = CreateBookRequest.builder()
                .isbn("978-0132350884")
                .name("Clean Code")
                .author("Robert C. Martin")
                .numberOfPages(null)
                .build();

        Set<ConstraintViolation<CreateBookRequest>> violations = validator.validate(request);
        assertFalse(violations.isEmpty());
        assertTrue(violations.stream()
                .anyMatch(v -> "Number of pages is required".equals(v.getMessage())));
    }

    @ParameterizedTest(name = "{index}: blank username=\"{0}\" fails @NotBlank")
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    @DisplayName("ReserveBookRequest rejects null and blank usernames")
    void reserveBookRequest_blankUsername_failsValidation(String username) {
        ReserveBookRequest request = ReserveBookRequest.builder().username(username).build();

        Set<ConstraintViolation<ReserveBookRequest>> violations = validator.validate(request);
        assertFalse(violations.isEmpty());
        assertTrue(violations.stream()
                .anyMatch(v -> "Username is required".equals(v.getMessage())));
    }

    @Test
    @DisplayName("ReserveBookRequest accepts non-blank username")
    void reserveBookRequest_validUsername_passesValidation() {
        ReserveBookRequest request = ReserveBookRequest.builder().username("alice").build();
        assertTrue(validator.validate(request).isEmpty());
    }
}
