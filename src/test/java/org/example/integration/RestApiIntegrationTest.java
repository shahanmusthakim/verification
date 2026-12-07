package org.example.integration;

import org.example.BookNotAvailableException;
import org.example.BookNotFoundException;
import org.example.BookResponse;
import org.example.BookRestController;
import org.example.BookService;
import org.example.BookStatus;
import org.example.DuplicateResourceException;
import org.example.UserNotFoundException;
import org.example.UserResponse;
import org.example.UserRestController;
import org.example.UserService;
import org.example.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
@WebMvcTest(controllers = {BookRestController.class, UserRestController.class})
@ActiveProfiles("test")
@DisplayName("Integration: REST API & GlobalExceptionHandler Slice Tests")
class RestApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookService bookService;

    @MockitoBean
    private UserService userService;

    @Nested
    @DisplayName("/api/books endpoints")
    class BookApiTests {

        @Test
        @DisplayName("POST /api/books returns 201 Created with BookResponse JSON")
        void registerBook_validPayload_returns201() throws Exception {
            BookResponse response = new BookResponse(
                    "978-0132350884", "Clean Code", "Robert C. Martin",
                    BookStatus.AVAILABLE, null, "Agile handbook", LocalDate.of(2008, 8, 1), 464);
            when(bookService.registerBook(any())).thenReturn(response);

            mockMvc.perform(post("/api/books")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "isbn": "978-0132350884",
                                      "name": "Clean Code",
                                      "author": "Robert C. Martin",
                                      "description": "Agile handbook",
                                      "publishDate": "2008-08-01",
                                      "numberOfPages": 464
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.isbn").value("978-0132350884"))
                    .andExpect(jsonPath("$.status").value("AVAILABLE"));
        }

        @Test
        @DisplayName("POST /api/books with invalid DTO returns 400 ApiErrorResponse")
        void registerBook_invalidBeanValidation_returns400() throws Exception {
            mockMvc.perform(post("/api/books")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "isbn": "",
                                      "name": "Clean Code",
                                      "author": "Robert C. Martin",
                                      "numberOfPages": 0
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.path").value("/api/books"))
                    .andExpect(jsonPath("$.message", containsString("isbn")));
        }

        @Test
        @DisplayName("POST /api/books with malformed JSON returns 400 ApiErrorResponse")
        void registerBook_malformedJson_returns400() throws Exception {
            mockMvc.perform(post("/api/books")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{not-valid-json"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").value("Malformed JSON request or invalid field format"));
        }

        @Test
        @DisplayName("POST /api/books with duplicate ISBN returns 409 Conflict")
        void registerBook_duplicateIsbn_returns409() throws Exception {
            when(bookService.registerBook(any()))
                    .thenThrow(new DuplicateResourceException("Book already exists with ISBN: 978-0132350884"));

            mockMvc.perform(post("/api/books")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "isbn": "978-0132350884",
                                      "name": "Clean Code",
                                      "author": "Robert C. Martin",
                                      "numberOfPages": 464
                                    }
                                    """))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status").value(409))
                    .andExpect(jsonPath("$.message").value("Book already exists with ISBN: 978-0132350884"));
        }

        @Test
        @DisplayName("GET /api/books/{isbn} returns 200 when found and 404 when missing")
        void getBookByIsbn_foundAndNotFound() throws Exception {
            when(bookService.getBookByIsbn("978-0132350884")).thenReturn(new BookResponse(
                    "978-0132350884", "Clean Code", "Robert C. Martin",
                    BookStatus.AVAILABLE, null, null, null, 464));
            when(bookService.getBookByIsbn("missing"))
                    .thenThrow(new BookNotFoundException("Book not found with ISBN: missing"));

            mockMvc.perform(get("/api/books/978-0132350884"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Clean Code"));

            mockMvc.perform(get("/api/books/missing"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.path").value("/api/books/missing"));
        }

        @Test
        @DisplayName("GET /api/books?query=... returns matching BookResponse array")
        void searchBooks_returnsMatchingList() throws Exception {
            when(bookService.searchBooks("clean")).thenReturn(List.of(new BookResponse(
                    "978-0132350884", "Clean Code", "Robert C. Martin",
                    BookStatus.AVAILABLE, null, null, null, 464)));

            mockMvc.perform(get("/api/books").param("query", "clean"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].isbn").value("978-0132350884"));
        }

        @Test
        @DisplayName("POST /api/books/{isbn}/reserve handles success, validation, and conflict")
        void reserveBook_successValidationAndConflict() throws Exception {
            when(bookService.reserveBook("978-0132350884", "alice")).thenReturn(new BookResponse(
                    "978-0132350884", "Clean Code", "Robert C. Martin",
                    BookStatus.BORROWED, "alice", null, null, 464));
            when(bookService.reserveBook("978-0132350884", "bob"))
                    .thenThrow(new BookNotAvailableException("Book with ISBN 978-0132350884 is already borrowed"));

            mockMvc.perform(post("/api/books/978-0132350884/reserve")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\": \"alice\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("BORROWED"))
                    .andExpect(jsonPath("$.borrowedBy").value("alice"));

            mockMvc.perform(post("/api/books/978-0132350884/reserve")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\": \"\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));

            mockMvc.perform(post("/api/books/978-0132350884/reserve")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\": \"bob\"}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status").value(409));
        }

        @Test
        @DisplayName("POST /api/books/{isbn}/return returns 200 OK")
        void returnBook_returns200() throws Exception {
            when(bookService.returnBook("978-0132350884")).thenReturn(new BookResponse(
                    "978-0132350884", "Clean Code", "Robert C. Martin",
                    BookStatus.AVAILABLE, null, null, null, 464));

            mockMvc.perform(post("/api/books/978-0132350884/return"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("AVAILABLE"));
        }
    }

    @Nested
    @DisplayName("/api/users endpoints")
    class UserApiTests {

        @Test
        @DisplayName("POST /api/users returns 201 Created on valid payload and 400 on invalid email/phone")
        void registerUser_validAndInvalid() throws Exception {
            when(userService.registerUser(any())).thenReturn(new UserResponse(
                    1L, "alice", "Alice", "Smith", "+1-555-010-1001", "alice@example.com", 0));

            mockMvc.perform(post("/api/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "username": "alice",
                                      "firstName": "Alice",
                                      "lastName": "Smith",
                                      "phoneNumber": "+1-555-010-1001",
                                      "email": "alice@example.com"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.username").value("alice"))
                    .andExpect(jsonPath("$.libraryScore").value(0));

            mockMvc.perform(post("/api/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "username": "alice",
                                      "firstName": "Alice",
                                      "lastName": "Smith",
                                      "phoneNumber": "bad",
                                      "email": "invalid-email"
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));
        }

        @Test
        @DisplayName("GET /api/users/{username} returns 200 when found and 404 when missing")
        void getUserProfile_foundAndNotFound() throws Exception {
            when(userService.getUserByUsername("alice")).thenReturn(new UserResponse(
                    1L, "alice", "Alice", "Smith", "+1-555-010-1001", "alice@example.com", 3));
            when(userService.getUserByUsername("ghost"))
                    .thenThrow(new UserNotFoundException("User not found: ghost"));

            mockMvc.perform(get("/api/users/alice"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.libraryScore").value(3));

            mockMvc.perform(get("/api/users/ghost"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.message").value("User not found: ghost"));
        }

        @Test
        @DisplayName("GlobalExceptionHandler maps DataIntegrityViolation, ValidationException, and unexpected errors")
        void globalExceptionHandler_remainingStatusMappings() throws Exception {
            when(userService.registerUser(any()))
                    .thenThrow(new DataIntegrityViolationException("unique constraint"));

            mockMvc.perform(post("/api/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "username": "alice",
                                      "firstName": "Alice",
                                      "lastName": "Smith",
                                      "phoneNumber": "+1-555-010-1001",
                                      "email": "alice@example.com"
                                    }
                                    """))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status").value(409))
                    .andExpect(jsonPath("$.message").value("Resource already exists or violates constraints"));

            when(bookService.getBookByIsbn("bad"))
                    .thenThrow(new ValidationException("ISBN must not be blank"));
            mockMvc.perform(get("/api/books/bad"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").value("ISBN must not be blank"));

            when(bookService.getBookByIsbn("boom"))
                    .thenThrow(new RuntimeException("database down"));
            mockMvc.perform(get("/api/books/boom"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.status").value(500))
                    .andExpect(jsonPath("$.message").value("An unexpected internal error occurred"));
        }
    }
}
