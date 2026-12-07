package org.example.integration;

import org.example.BookRepository;
import org.example.LibraryUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:webe2edb;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Integration: Full-Stack Thymeleaf Web UI Workflow")
class WebEndToEndIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private LibraryUserRepository userRepository;

    @BeforeEach
    void cleanDatabase() {
        bookRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("HTML workflow: register user -> add book -> reserve -> return -> verify profile score & dashboard")
    void fullHtmlWebFlow_persistsAcrossPagesAndUpdatesDashboard() throws Exception {
        // 1. Dashboard starts empty
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalBooks", 0L))
                .andExpect(model().attribute("totalUsers", 0L));

        // 2. Register user via HTML form
        mockMvc.perform(post("/users/register")
                        .param("username", "alice")
                        .param("firstName", "Alice")
                        .param("lastName", "Smith")
                        .param("phoneNumber", "+1-555-010-1001")
                        .param("email", "alice@example.com"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/users/profile?username=alice"))
                .andExpect(flash().attributeExists("successMessage"));

        // 3. Add book via HTML form
        mockMvc.perform(post("/books/add")
                        .param("isbn", "978-0132350884")
                        .param("name", "Clean Code")
                        .param("author", "Robert C. Martin")
                        .param("numberOfPages", "464"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/books"))
                .andExpect(flash().attributeExists("successMessage"));

        // 4. Book appears in catalog as AVAILABLE
        mockMvc.perform(get("/books").param("query", "clean"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Clean Code")))
                .andExpect(content().string(containsString("AVAILABLE")));

        // 5. Reserve book via HTML form
        mockMvc.perform(post("/books/reserve")
                        .param("isbn", "978-0132350884")
                        .param("username", "alice"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/books"));

        // 6. User profile shows borrowed book and score 0
        mockMvc.perform(get("/users/profile").param("username", "alice"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Alice Smith")))
                .andExpect(content().string(containsString("Clean Code")))
                .andExpect(content().string(containsString(
                        "id=\"profile-library-score\" class=\"fs-4 fw-bold font-serif\">0</div>")));

        // 7. Return book via HTML form
        mockMvc.perform(post("/books/return").param("isbn", "978-0132350884"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/books"));

        // 8. Profile now shows score 1 and no active borrowed books
        mockMvc.perform(get("/users/alice"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "id=\"profile-library-score\" class=\"fs-4 fw-bold font-serif\">1</div>")))
                .andExpect(content().string(containsString("This reader has no active borrowed books.")));

        // 9. Dashboard reflects final persisted counts
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalBooks", 1L))
                .andExpect(model().attribute("availableBooks", 1L))
                .andExpect(model().attribute("borrowedBooks", 0L))
                .andExpect(model().attribute("totalUsers", 1L));
    }
}
