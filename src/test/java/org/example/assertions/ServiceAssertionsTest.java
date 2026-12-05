package org.example.assertions;

import org.example.BookNotAvailableException;
import org.example.BookNotFoundException;
import org.example.BookService;
import org.example.CreateBookRequest;
import org.example.CreateUserRequest;
import org.example.DuplicateResourceException;
import org.example.UserNotFoundException;
import org.example.UserService;
import org.example.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Demonstrates exception, type, fail-guard, and non-throwing assertions on
 * {@link BookService}, {@link UserService} (guard clauses before any repository
 * call),
 * and the five custom domain exceptions.
 */
@Tag("assertions")
@DisplayName("Stage 1: Service Guard-Clause & Exception Assertions")
class ServiceAssertionsTest {

    private final BookService bookService = new BookService(null, null);
    private final UserService userService = new UserService(null);

    @Test
    @DisplayName("BookService and UserService throw ValidationException with exact messages on invalid inputs")
    void registerBookAndUser_invalidInputs_throwValidationExceptionWithMessage() {
        ValidationException nullBookEx = assertThrows(
                ValidationException.class,
                () -> bookService.registerBook(null));
        assertEquals("Book registration request must not be null", nullBookEx.getMessage());
        assertInstanceOf(RuntimeException.class, nullBookEx);

        CreateBookRequest zeroPagesBook = CreateBookRequest.builder()
                .isbn("978-0132350884")
                .name("Clean Code")
                .author("Robert C. Martin")
                .numberOfPages(0)
                .build();
        ValidationException pagesEx = assertThrows(
                ValidationException.class,
                () -> bookService.registerBook(zeroPagesBook));
        assertEquals("Number of pages must be greater than 0", pagesEx.getMessage());

        CreateUserRequest badEmailUser = CreateUserRequest.builder()
                .username("alice")
                .firstName("Alice")
                .lastName("Smith")
                .phoneNumber("+1-555-010-1001")
                .email("alice-without-at.com")
                .build();
        ValidationException emailEx = assertThrows(
                ValidationException.class,
                () -> userService.registerUser(badEmailUser));
        assertTrue(emailEx.getMessage().startsWith("Invalid email format:"));
    }

    @Test
    @DisplayName("reserveBook with blank username throws ValidationException before reaching fail()")
    void reserveBook_blankUsername_triggersValidationExceptionBeforeFailGuard() {
        // VIVA: fail() inside try/catch ensures the test fails immediately if the
        // expected exception is NOT thrown.
        try {
            bookService.reserveBook("978-0132350884", "   ");
            fail("This line must not be reached because blank username must throw ValidationException");
        } catch (ValidationException expected) {
            assertEquals("Username must not be blank", expected.getMessage());
        }
    }

    @Test
    @DisplayName("Valid request DTOs do not throw and all five custom exceptions preserve their messages")
    void customExceptionsAndValidDtos_constructed_preserveMessagesAndDoNotThrow() {
        assertDoesNotThrow(() -> CreateBookRequest.builder()
                .isbn("978-0132350884")
                .name("Clean Code")
                .author("Robert C. Martin")
                .numberOfPages(464)
                .build());

        assertDoesNotThrow(() -> CreateUserRequest.builder()
                .username("alice")
                .firstName("Alice")
                .lastName("Smith")
                .phoneNumber("+1-555-010-1001")
                .email("alice@example.com")
                .build());

        BookNotFoundException bookNotFound = assertThrows(BookNotFoundException.class, () -> {
            throw new BookNotFoundException("Book not found with ISBN: 978-0132350884");
        });
        assertInstanceOf(BookNotFoundException.class, bookNotFound);
        assertEquals("Book not found with ISBN: 978-0132350884", bookNotFound.getMessage());

        UserNotFoundException userNotFound = assertThrows(UserNotFoundException.class, () -> {
            throw new UserNotFoundException("User not found: alice");
        });
        assertEquals("User not found: alice", userNotFound.getMessage());

        BookNotAvailableException notAvailable = assertThrows(BookNotAvailableException.class, () -> {
            throw new BookNotAvailableException("Book is already borrowed");
        });
        assertEquals("Book is already borrowed", notAvailable.getMessage());

        DuplicateResourceException duplicate = assertThrows(DuplicateResourceException.class, () -> {
            throw new DuplicateResourceException("Book already exists");
        });
        assertEquals("Book already exists", duplicate.getMessage());

        ValidationException validation = assertThrows(ValidationException.class, () -> {
            throw new ValidationException("ISBN must not be blank");
        });
        assertEquals("ISBN must not be blank", validation.getMessage());
    }
}
