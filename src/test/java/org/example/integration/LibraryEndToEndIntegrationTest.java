package org.example.integration;

import org.example.BookNotAvailableException;
import org.example.BookRepository;
import org.example.BookService;
import org.example.BookStatus;
import org.example.CreateBookRequest;
import org.example.CreateUserRequest;
import org.example.LibraryUserRepository;
import org.example.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:e2edb;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Integration: Full-Stack End-to-End & Concurrency Tests")
class LibraryEndToEndIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookService bookService;

    @Autowired
    private UserService userService;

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
    @DisplayName("Full REST lifecycle: register user & book -> reserve -> reject duplicate reserve -> return -> score +1")
    void fullCirculationLifecycle_updatesStatusAndLibraryScore() throws Exception {
        // 1. Register user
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
                .andExpect(jsonPath("$.libraryScore").value(0));

        // 2. Register book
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
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("AVAILABLE"));

        // 3. Reserve book
        mockMvc.perform(post("/api/books/978-0132350884/reserve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"alice\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BORROWED"))
                .andExpect(jsonPath("$.borrowedBy").value("alice"));

        // 4. Attempting a second reservation fails with 409 Conflict
        mockMvc.perform(post("/api/books/978-0132350884/reserve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"alice\"}"))
                .andExpect(status().isConflict());

        // 5. Return book
        mockMvc.perform(post("/api/books/978-0132350884/return"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.borrowedBy").doesNotExist());

        // 6. Verify user's libraryScore incremented to 1
        mockMvc.perform(get("/api/users/alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.libraryScore").value(1));
    }

    @Test
    @DisplayName("Concurrent reservations on the same book succeed for exactly one caller")
    void concurrentReserveBook_onlyOneThreadSucceeds() throws Exception {
        int threads = 5;
        for (int i = 1; i <= threads; i++) {
            userService.registerUser(CreateUserRequest.builder()
                    .username("reader" + i)
                    .firstName("Reader")
                    .lastName("Num" + i)
                    .phoneNumber("+1-555-010-100" + i)
                    .email("reader" + i + "@example.com")
                    .build());
        }
        bookService.registerBook(CreateBookRequest.builder()
                .isbn("978-0134685991")
                .name("Effective Java")
                .author("Joshua Bloch")
                .numberOfPages(412)
                .build());

        CountDownLatch readyLatch = new CountDownLatch(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger conflictCount = new AtomicInteger();

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 1; i <= threads; i++) {
                String username = "reader" + i;
                futures.add(pool.submit(() -> {
                    readyLatch.countDown();
                    startLatch.await();
                    try {
                        bookService.reserveBook("978-0134685991", username);
                        successCount.incrementAndGet();
                    } catch (BookNotAvailableException ex) {
                        conflictCount.incrementAndGet();
                    }
                    return null;
                }));
            }

            readyLatch.await();
            startLatch.countDown();
            for (Future<?> future : futures) {
                future.get();
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(1, successCount.get());
        assertEquals(threads - 1, conflictCount.get());
        assertEquals(BookStatus.BORROWED, bookService.getBookByIsbn("978-0134685991").status());
    }
}
