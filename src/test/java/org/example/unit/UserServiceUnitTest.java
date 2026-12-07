package org.example.unit;

import org.example.CreateUserRequest;
import org.example.DuplicateResourceException;
import org.example.LibraryUser;
import org.example.LibraryUserRepository;
import org.example.UserNotFoundException;
import org.example.UserResponse;
import org.example.UserService;
import org.example.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("unit")
@ExtendWith(MockitoExtension.class)
@DisplayName("Unit: UserService Business Logic")
class UserServiceUnitTest {

    @Mock
    private LibraryUserRepository userRepository;

    @InjectMocks
    private UserService userService;

    @Test
    @DisplayName("registerUser trims user fields and initializes libraryScore to 0")
    void registerUser_validRequest_trimsAndSavesUser() {
        CreateUserRequest request = CreateUserRequest.builder()
                .username("  alice  ")
                .firstName("  Alice  ")
                .lastName("  Smith  ")
                .phoneNumber("  +1-555-010-1001  ")
                .email("  alice@example.com  ")
                .build();

        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.save(any(LibraryUser.class))).thenAnswer(inv -> {
            LibraryUser u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });

        UserResponse response = userService.registerUser(request);

        ArgumentCaptor<LibraryUser> captor = ArgumentCaptor.forClass(LibraryUser.class);
        verify(userRepository).save(captor.capture());
        LibraryUser saved = captor.getValue();

        assertEquals("alice", saved.getUsername());
        assertEquals("Alice", saved.getFirstName());
        assertEquals("Smith", saved.getLastName());
        assertEquals("+1-555-010-1001", saved.getPhoneNumber());
        assertEquals("alice@example.com", saved.getEmail());
        assertEquals(0, saved.getLibraryScore());
        assertEquals(1L, response.id());
    }

    @Test
    @DisplayName("registerUser throws DuplicateResourceException when username already exists")
    void registerUser_duplicateUsername_throwsDuplicateResourceException() {
        CreateUserRequest request = CreateUserRequest.builder()
                .username("alice")
                .firstName("Alice")
                .lastName("Smith")
                .phoneNumber("+1-555-010-1001")
                .email("alice@example.com")
                .build();

        when(userRepository.existsByUsername("alice")).thenReturn(true);

        DuplicateResourceException ex = assertThrows(
                DuplicateResourceException.class,
                () -> userService.registerUser(request));

        assertEquals("User already exists with username: alice", ex.getMessage());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("registerUser throws ValidationException when request is null")
    void registerUser_nullRequest_throwsValidationException() {
        ValidationException ex = assertThrows(
                ValidationException.class,
                () -> userService.registerUser(null));

        assertEquals("User registration request must not be null", ex.getMessage());
    }

    @Test
    @DisplayName("getUserByUsername trims input, returns user, and rejects missing or blank usernames")
    void getUserByUsername_foundMissingAndBlank() {
        LibraryUser alice = LibraryUser.builder()
                .id(1L)
                .username("alice")
                .firstName("Alice")
                .lastName("Smith")
                .phoneNumber("+1-555-010-1001")
                .email("alice@example.com")
                .libraryScore(2)
                .build();

        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));
        when(userRepository.findByUsername("missing")).thenReturn(Optional.empty());

        UserResponse found = userService.getUserByUsername("  alice  ");
        assertEquals("alice", found.username());
        assertEquals(2, found.libraryScore());

        assertThrows(UserNotFoundException.class, () -> userService.getUserByUsername("missing"));
        assertThrows(ValidationException.class, () -> userService.getUserByUsername("   "));
    }

    @Test
    @DisplayName("getAllUsers and countUsers delegate to LibraryUserRepository")
    void getAllUsersAndCount_delegateToRepository() {
        LibraryUser alice = LibraryUser.builder()
                .id(1L).username("alice").firstName("Alice").lastName("Smith")
                .phoneNumber("+1-555-010-1001").email("alice@example.com").libraryScore(1).build();
        LibraryUser bob = LibraryUser.builder()
                .id(2L).username("bob").firstName("Bob").lastName("Johnson")
                .phoneNumber("+1-555-010-1002").email("bob@example.com").libraryScore(0).build();

        when(userRepository.findAllByOrderByUsernameAsc()).thenReturn(List.of(alice, bob));
        when(userRepository.count()).thenReturn(2L);

        List<UserResponse> users = userService.getAllUsers();
        assertEquals(List.of("alice", "bob"), users.stream().map(UserResponse::username).toList());
        assertEquals(2L, userService.countUsers());
    }
}
