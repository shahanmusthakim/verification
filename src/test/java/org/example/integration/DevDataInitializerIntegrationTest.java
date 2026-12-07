package org.example.integration;

import org.example.BookService;
import org.example.DevDataInitializer;
import org.example.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("integration")
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:devinitdb;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@DisplayName("Integration: DevDataInitializer (dev profile)")
class DevDataInitializerIntegrationTest {

    @Autowired
    private DevDataInitializer devDataInitializer;

    @Autowired
    private BookService bookService;

    @Autowired
    private UserService userService;

    @Test
    @DisplayName("Dev profile seeds 2 users and 5 books idempotently")
    void devProfile_seedsSampleDataIdempotently() {
        assertEquals(2L, userService.countUsers());
        assertEquals(5L, bookService.countBooks());

        // Running again must not duplicate seeded rows
        devDataInitializer.run();

        assertEquals(2L, userService.countUsers());
        assertEquals(5L, bookService.countBooks());
    }
}
