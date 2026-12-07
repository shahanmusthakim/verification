package org.example.mockito;

import org.example.Book;
import org.example.BookRepository;
import org.example.BookResponse;
import org.example.BookService;
import org.example.BookStatus;
import org.example.CreateUserRequest;
import org.example.DuplicateResourceException;
import org.example.LibraryUser;
import org.example.LibraryUserRepository;
import org.example.UserResponse;
import org.example.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("mockito")
@ExtendWith(MockitoExtension.class)
@DisplayName("Stage 3: Mockito Service Tests")
class LibraryMockitoTest {

    @Mock
    private BookRepository bookRepository;

    @Mock
    private LibraryUserRepository userRepository;

    @InjectMocks
    private BookService bookService;

    @InjectMocks
    private UserService userService;

    @Captor
    private ArgumentCaptor<LibraryUser> userCaptor;

    @Test
    @DisplayName("BookService reserve and return lifecycle verifies stubs, mocks, and call order")
    void bookService_reserveAndReturnLifecycle_verifiesStubsMocksAndOrder() {
        Book borrowedBook = Book.builder()
                .isbn("978-0132350884")
                .name("Clean Code")
                .author("Robert C. Martin")
                .status(BookStatus.BORROWED)
                .borrowedBy("alice")
                .numberOfPages(464)
                .build();
        Book availableBook = Book.builder()
                .isbn("978-0132350884")
                .name("Clean Code")
                .author("Robert C. Martin")
                .status(BookStatus.AVAILABLE)
                .borrowedBy(null)
                .numberOfPages(464)
                .build();

        when(userRepository.existsByUsername("alice")).thenReturn(true);
        when(bookRepository.reserveIfAvailable(eq("978-0132350884"), eq("alice"))).thenReturn(1);
        when(bookRepository.findById("978-0132350884"))
                .thenReturn(Optional.of(borrowedBook))
                .thenReturn(Optional.of(borrowedBook))
                .thenReturn(Optional.of(availableBook));
        when(bookRepository.returnIfBorrowed("978-0132350884")).thenReturn(1);
        when(userRepository.incrementLibraryScore("alice")).thenReturn(1);

        BookResponse reserved = bookService.reserveBook("978-0132350884", "alice");
        BookResponse returned = bookService.returnBook("978-0132350884");

        assertEquals(BookStatus.BORROWED, reserved.status());
        assertEquals("alice", reserved.borrowedBy());
        assertEquals(BookStatus.AVAILABLE, returned.status());
        assertNull(returned.borrowedBy());

        InOrder inOrder = inOrder(userRepository, bookRepository);
        inOrder.verify(userRepository).existsByUsername("alice");
        inOrder.verify(bookRepository).reserveIfAvailable("978-0132350884", "alice");
        inOrder.verify(bookRepository).returnIfBorrowed("978-0132350884");
        inOrder.verify(userRepository, times(1)).incrementLibraryScore("alice");
        verify(bookRepository, never()).save(any(Book.class));
    }

    @Test
    @DisplayName("UserService registerUser captures saved entity on success and never saves duplicate username")
    void userService_registerAndDuplicate_usesCaptorBddAndVerifyNever() {
        CreateUserRequest validUser = CreateUserRequest.builder()
                .username("alice")
                .firstName("Alice")
                .lastName("Smith")
                .phoneNumber("+1-555-010-1001")
                .email("alice@example.com")
                .build();
        given(userRepository.existsByUsername("alice")).willReturn(false);
        given(userRepository.save(any(LibraryUser.class))).willAnswer(inv -> inv.getArgument(0));

        UserResponse created = userService.registerUser(validUser);

        then(userRepository).should(times(1)).save(userCaptor.capture());
        assertEquals("alice", userCaptor.getValue().getUsername());
        assertEquals(0, userCaptor.getValue().getLibraryScore());
        assertEquals(0, created.libraryScore());

        CreateUserRequest duplicateUser = CreateUserRequest.builder()
                .username("bob")
                .firstName("Bob")
                .lastName("Johnson")
                .phoneNumber("+1-555-010-1002")
                .email("bob@example.com")
                .build();
        given(userRepository.existsByUsername("bob")).willReturn(true);

        assertThrows(DuplicateResourceException.class, () -> userService.registerUser(duplicateUser));
        verify(userRepository, times(1)).save(any(LibraryUser.class));
    }
}
