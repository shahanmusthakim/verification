package org.example.parameterized;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.example.CreateUserRequest;
import org.example.LibraryUser;
import org.example.LibraryUserRepository;
import org.example.UserResponse;
import org.example.UserService;
import org.example.ValidationException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Parameterized tests for {@link UserService} and {@link CreateUserRequest} Bean Validation
 * using @ValueSource, @CsvSource, and @CsvFileSource.
 */
@Tag("parameterized")
@DisplayName("Stage 2: UserService & User DTO Parameterized Tests")
class UserParameterizedTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    private final UserService guardUserService = new UserService(null);

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        validatorFactory.close();
    }

    @ParameterizedTest(name = "{index}: blank=\"{0}\" throws ValidationException")
    @ValueSource(strings = {"", " ", "\t"})
    @DisplayName("registerUser rejects blank username, firstName, and lastName via @ValueSource")
    void registerUser_blankRequiredFields_throwsValidationException(String blankValue) {
        CreateUserRequest blankUsername = CreateUserRequest.builder()
                .username(blankValue).firstName("Alice").lastName("Smith")
                .phoneNumber("+1-555-010-1001").email("alice@example.com").build();
        CreateUserRequest blankFirstName = CreateUserRequest.builder()
                .username("alice").firstName(blankValue).lastName("Smith")
                .phoneNumber("+1-555-010-1001").email("alice@example.com").build();
        CreateUserRequest blankLastName = CreateUserRequest.builder()
                .username("alice").firstName("Alice").lastName(blankValue)
                .phoneNumber("+1-555-010-1001").email("alice@example.com").build();

        assertThrows(ValidationException.class, () -> guardUserService.registerUser(blankUsername));
        assertThrows(ValidationException.class, () -> guardUserService.registerUser(blankFirstName));
        assertThrows(ValidationException.class, () -> guardUserService.registerUser(blankLastName));
    }

    @ParameterizedTest(name = "{index}: phone={0}, email={1} -> valid={2}")
    @CsvSource({
            "+1-555-010-1001, alice@example.com, true",
            "1234567, bob.johnson@library.org, true",
            "+1 (555) 123-4567, charlie+tag@uni.edu, true",
            "123456, alice@example.com, false",
            "555-CALL-ME, alice@example.com, false",
            "+1-555-010-1001, alice.example.com, false"
    })
    @DisplayName("UserService.registerUser validates phone and email table via @CsvSource")
    void registerUser_phoneAndEmailCsv_matchesExpectedValidity(
            String phoneNumber,
            String email,
            boolean expectedValid
    ) {
        // VIVA: @CsvSource runs multiple input combinations + expected result from a compact inline table.
        CreateUserRequest request = CreateUserRequest.builder()
                .username("alice")
                .firstName("Alice")
                .lastName("Smith")
                .phoneNumber(phoneNumber)
                .email(email)
                .build();

        if (expectedValid) {
            LibraryUserRepository userRepo = mock(LibraryUserRepository.class);
            UserService service = new UserService(userRepo);
            when(userRepo.existsByUsername("alice")).thenReturn(false);
            when(userRepo.save(any(LibraryUser.class))).thenAnswer(inv -> inv.getArgument(0));

            UserResponse response = service.registerUser(request);
            assertEquals("alice", response.username());
            assertEquals(0, response.libraryScore());
        } else {
            assertThrows(ValidationException.class, () -> guardUserService.registerUser(request));
        }
    }

    @ParameterizedTest(name = "{index}: dto phone={0}, email={1} -> valid={2}")
    @CsvSource({
            "+1-555-010-1001, alice@example.com, true",
            "1234567, diana@library.org, true",
            "+44 20 7946 0958, edward@mail.co.uk, true",
            "12345, alice@example.com, false",
            "abc-12345, alice@example.com, false",
            "+1-555-010-1001, missing-at.com, false"
    })
    @DisplayName("CreateUserRequest Bean Validation annotations match phone and email @CsvSource table")
    void validateCreateUserRequest_phoneAndEmailCsv_matchesValidator(
            String phoneNumber,
            String email,
            boolean expectedValid
    ) {
        // VIVA: Jakarta Validator checks @Pattern and @Email on CreateUserRequest without starting Spring.
        CreateUserRequest request = CreateUserRequest.builder()
                .username("alice")
                .firstName("Alice")
                .lastName("Smith")
                .phoneNumber(phoneNumber)
                .email(email)
                .build();

        Set<ConstraintViolation<CreateUserRequest>> violations = validator.validate(request);
        assertEquals(expectedValid, violations.isEmpty());
    }

    @ParameterizedTest(name = "{index}: CSV username={0}")
    @CsvFileSource(resources = "/users.csv", numLinesToSkip = 1)
    @DisplayName("registerUser accepts all valid users loaded from users.csv via @CsvFileSource")
    void registerUser_validCsvRows_savesUserWithZeroScore(
            String username,
            String firstName,
            String lastName,
            String phoneNumber,
            String email
    ) {
        LibraryUserRepository userRepo = mock(LibraryUserRepository.class);
        UserService service = new UserService(userRepo);
        when(userRepo.existsByUsername(username)).thenReturn(false);
        when(userRepo.save(any(LibraryUser.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateUserRequest request = CreateUserRequest.builder()
                .username(username)
                .firstName(firstName)
                .lastName(lastName)
                .phoneNumber(phoneNumber)
                .email(email)
                .build();

        UserResponse response = service.registerUser(request);

        assertEquals(username, response.username());
        assertEquals(0, response.libraryScore());
    }
}
