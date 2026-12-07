package org.example.integration;

import org.example.BookNotAvailableException;
import org.example.BookNotFoundException;
import org.example.BookResponse;
import org.example.BookService;
import org.example.BookStatus;
import org.example.CreateBookRequest;
import org.example.CreateUserRequest;
import org.example.DuplicateResourceException;
import org.example.LibraryWebController;
import org.example.UserNotFoundException;
import org.example.UserResponse;
import org.example.UserService;
import org.example.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@Tag("integration")
@WebMvcTest(controllers = LibraryWebController.class)
@ActiveProfiles("test")
@DisplayName("Integration: Thymeleaf LibraryWebController Slice Tests")
class WebControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookService bookService;

    @MockitoBean
    private UserService userService;

    @Test
    @DisplayName("GET / renders index view with catalog and reader statistics")
    void home_rendersStats() throws Exception {
        when(bookService.countBooks()).thenReturn(5L);
        when(bookService.countByStatus(BookStatus.AVAILABLE)).thenReturn(3L);
        when(bookService.countByStatus(BookStatus.BORROWED)).thenReturn(2L);
        when(userService.countUsers()).thenReturn(4L);

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(model().attribute("totalBooks", 5L))
                .andExpect(model().attribute("availableBooks", 3L))
                .andExpect(model().attribute("borrowedBooks", 2L))
                .andExpect(model().attribute("totalUsers", 4L))
                .andExpect(content().string(containsString("Central Library")));
    }

    @Test
    @DisplayName("GET /books renders books view with search results")
    void listBooks_rendersBooks() throws Exception {
        when(bookService.searchBooks("clean")).thenReturn(List.of(new BookResponse(
                "978-0132350884", "Clean Code", "Robert C. Martin",
                BookStatus.AVAILABLE, null, null, null, 464)));

        mockMvc.perform(get("/books").param("query", "clean"))
                .andExpect(status().isOk())
                .andExpect(view().name("books"))
                .andExpect(model().attribute("query", "clean"))
                .andExpect(content().string(containsString("Clean Code")));
    }

    @Test
    @DisplayName("POST /books/add redirects on valid book and stays on add-book view on error")
    void addBook_validAndInvalidSubmissions() throws Exception {
        when(bookService.registerBook(any())).thenReturn(new BookResponse(
                "978-0132350884", "Clean Code", "Robert C. Martin",
                BookStatus.AVAILABLE, null, null, null, 464));

        mockMvc.perform(post("/books/add")
                        .param("isbn", "978-0132350884")
                        .param("name", "Clean Code")
                        .param("author", "Robert C. Martin")
                        .param("numberOfPages", "464"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/books"))
                .andExpect(flash().attributeExists("successMessage"));

        mockMvc.perform(post("/books/add")
                        .param("isbn", "")
                        .param("name", "")
                        .param("author", "")
                        .param("numberOfPages", "0"))
                .andExpect(status().isOk())
                .andExpect(view().name("add-book"))
                .andExpect(model().attributeExists("errorMessage"));

        when(bookService.registerBook(any()))
                .thenThrow(new DuplicateResourceException("Book already exists"));
        mockMvc.perform(post("/books/add")
                        .param("isbn", "978-0132350884")
                        .param("name", "Clean Code")
                        .param("author", "Robert C. Martin")
                        .param("numberOfPages", "464"))
                .andExpect(status().isOk())
                .andExpect(view().name("add-book"))
                .andExpect(model().attribute("errorMessage", "Book already exists"));
    }

    @Test
    @DisplayName("POST /books/reserve and /books/return handle success and domain exceptions in HTML views")
    void reserveAndReturn_webFlows() throws Exception {
        when(bookService.reserveBook("978-0132350884", "alice")).thenReturn(new BookResponse(
                "978-0132350884", "Clean Code", "Robert C. Martin",
                BookStatus.BORROWED, "alice", null, null, 464));

        mockMvc.perform(post("/books/reserve")
                        .param("isbn", "978-0132350884")
                        .param("username", "alice"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/books"))
                .andExpect(flash().attributeExists("successMessage"));

        when(bookService.reserveBook("978-0132350884", "bob"))
                .thenThrow(new BookNotAvailableException("Already borrowed"));
        when(bookService.getBooksByStatus(BookStatus.AVAILABLE)).thenReturn(List.of());

        mockMvc.perform(post("/books/reserve")
                        .param("isbn", "978-0132350884")
                        .param("username", "bob"))
                .andExpect(status().isOk())
                .andExpect(view().name("reserve-book"))
                .andExpect(model().attribute("errorMessage", "Already borrowed"));

        when(bookService.returnBook("missing"))
                .thenThrow(new BookNotFoundException("Book not found"));
        when(bookService.getBooksByStatus(BookStatus.BORROWED)).thenReturn(List.of());

        mockMvc.perform(post("/books/return").param("isbn", "missing"))
                .andExpect(status().isOk())
                .andExpect(view().name("return-book"))
                .andExpect(model().attribute("errorMessage", "Book not found"));
    }

    @Test
    @DisplayName("POST /users/register and GET /users/profile handle registration and profile lookup")
    void userRegistrationAndProfile_webFlows() throws Exception {
        when(userService.registerUser(any())).thenReturn(new UserResponse(
                1L, "alice", "Alice", "Smith", "+1-555-010-1001", "alice@example.com", 0));

        mockMvc.perform(post("/users/register")
                        .param("username", "alice")
                        .param("firstName", "Alice")
                        .param("lastName", "Smith")
                        .param("phoneNumber", "+1-555-010-1001")
                        .param("email", "alice@example.com"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/users/profile?username=alice"))
                .andExpect(flash().attributeExists("successMessage"));

        UserResponse alice = new UserResponse(
                1L, "alice", "Alice", "Smith", "+1-555-010-1001", "alice@example.com", 2);
        when(userService.getAllUsers()).thenReturn(List.of(alice));
        when(userService.getUserByUsername("alice")).thenReturn(alice);
        when(bookService.getBooksByBorrower("alice")).thenReturn(List.of());
        when(userService.getUserByUsername("ghost"))
                .thenThrow(new UserNotFoundException("User not found: ghost"));

        mockMvc.perform(get("/users/alice"))
                .andExpect(status().isOk())
                .andExpect(view().name("user-profile"))
                .andExpect(model().attribute("userProfile", alice))
                .andExpect(content().string(containsString("Alice Smith")));

        mockMvc.perform(get("/users/profile").param("username", "ghost"))
                .andExpect(status().isOk())
                .andExpect(view().name("user-profile"))
                .andExpect(model().attribute("errorMessage", "User not found: ghost"));

        mockMvc.perform(get("/users/profile"))
                .andExpect(status().isOk())
                .andExpect(view().name("user-profile"))
                .andExpect(model().attribute("searchedUsername", ""))
                .andExpect(model().attributeDoesNotExist("userProfile"));
    }

    @Test
    @DisplayName("GET form views (/books/add, /books/reserve, /books/return, /users/register) render expected models")
    void getFormRoutes_renderViewsAndAttributes() throws Exception {
        when(bookService.getBooksByStatus(BookStatus.AVAILABLE)).thenReturn(List.of());
        when(bookService.getBooksByStatus(BookStatus.BORROWED)).thenReturn(List.of());

        mockMvc.perform(get("/books/add"))
                .andExpect(status().isOk())
                .andExpect(view().name("add-book"))
                .andExpect(model().attributeExists("bookForm"));

        mockMvc.perform(get("/books/add").flashAttr("bookForm", new CreateBookRequest()))
                .andExpect(status().isOk())
                .andExpect(view().name("add-book"));

        mockMvc.perform(get("/books/reserve").param("isbn", "978-0132350884").param("username", "alice"))
                .andExpect(status().isOk())
                .andExpect(view().name("reserve-book"))
                .andExpect(model().attribute("isbn", "978-0132350884"))
                .andExpect(model().attribute("username", "alice"))
                .andExpect(model().attributeExists("availableBooks"));

        mockMvc.perform(get("/books/return").param("isbn", "978-0132350884"))
                .andExpect(status().isOk())
                .andExpect(view().name("return-book"))
                .andExpect(model().attribute("isbn", "978-0132350884"))
                .andExpect(model().attributeExists("borrowedBooks"));

        mockMvc.perform(get("/users/register"))
                .andExpect(status().isOk())
                .andExpect(view().name("register-user"))
                .andExpect(model().attributeExists("userForm"));

        mockMvc.perform(get("/users/register").flashAttr("userForm", new CreateUserRequest()))
                .andExpect(status().isOk())
                .andExpect(view().name("register-user"));
    }

    @Test
    @DisplayName("POST /books/return success and POST /users/register validation/duplicate errors")
    void remainingPostBranches_handleRedirectsAndErrors() throws Exception {
        when(bookService.returnBook("978-0132350884")).thenReturn(new BookResponse(
                "978-0132350884", "Clean Code", "Robert C. Martin",
                BookStatus.AVAILABLE, null, null, null, 464));

        mockMvc.perform(post("/books/return").param("isbn", "978-0132350884"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/books"))
                .andExpect(flash().attributeExists("successMessage"));

        mockMvc.perform(post("/users/register")
                        .param("username", "")
                        .param("firstName", "")
                        .param("lastName", "")
                        .param("phoneNumber", "bad")
                        .param("email", "bad"))
                .andExpect(status().isOk())
                .andExpect(view().name("register-user"))
                .andExpect(model().attribute("errorMessage", "Please correct the highlighted user fields."));

        when(userService.registerUser(any()))
                .thenThrow(new ValidationException("Invalid email format"));
        mockMvc.perform(post("/users/register")
                        .param("username", "alice")
                        .param("firstName", "Alice")
                        .param("lastName", "Smith")
                        .param("phoneNumber", "+1-555-010-1001")
                        .param("email", "alice@example.com"))
                .andExpect(status().isOk())
                .andExpect(view().name("register-user"))
                .andExpect(model().attribute("errorMessage", "Invalid email format"));
    }
}
