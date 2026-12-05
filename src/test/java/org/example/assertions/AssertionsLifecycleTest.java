package org.example.assertions;

import org.example.Book;
import org.example.BookStatus;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("assertions")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Stage 1: PER_CLASS Lifecycle Hook Order")
class AssertionsLifecycleTest {

    private Book sharedCatalogBook;
    private boolean beforeAllExecuted = false;
    private int beforeAllInstanceHash;
    private int testsExecutedOnSameInstance = 0;

    @BeforeAll
    void setUpOnceBeforeAllTests() {

        beforeAllExecuted = true;
        beforeAllInstanceHash = System.identityHashCode(this);
        System.out.println("[PER_CLASS] 1. @BeforeAll - runs once before all tests (instance hash="
                + beforeAllInstanceHash + ")");
    }

    @BeforeEach
    void setUpBeforeEachTest() {
        System.out.println("[PER_CLASS] 2. @BeforeEach - preparing fresh Book fixture");
        sharedCatalogBook = Book.builder()
                .isbn("978-0132350884")
                .name("Clean Code")
                .author("Robert C. Martin")
                .status(BookStatus.AVAILABLE)
                .borrowedBy(null)
                .publishDate(LocalDate.of(2008, 8, 1))
                .numberOfPages(464)
                .build();
    }

    @Test
    @Order(1)
    @DisplayName("Book fixture starts AVAILABLE before first test mutates it")
    void lifecycleBook_firstTest_startsAvailableAndIncrementsSharedCounter() {
        System.out.println("[PER_CLASS] 3a. @Test 1 running (instance hash=" + System.identityHashCode(this) + ")");
        testsExecutedOnSameInstance++;
        assertTrue(beforeAllExecuted);
        assertEquals(beforeAllInstanceHash, System.identityHashCode(this));
        assertEquals(BookStatus.AVAILABLE, sharedCatalogBook.getStatus());

        sharedCatalogBook.setStatus(BookStatus.BORROWED);
        sharedCatalogBook.setBorrowedBy("alice");
    }

    @Test
    @Order(2)
    @DisplayName("BeforeEach resets Book fixture even though PER_CLASS reuses the same test instance")
    void lifecycleBook_secondTest_receivesFreshBookFixture() {
        System.out.println("[PER_CLASS] 3b. @Test 2 running (instance hash=" + System.identityHashCode(this) + ")");
        testsExecutedOnSameInstance++;
        assertTrue(beforeAllExecuted);
        assertEquals(beforeAllInstanceHash, System.identityHashCode(this));
        assertEquals(BookStatus.AVAILABLE, sharedCatalogBook.getStatus());
        assertNull(sharedCatalogBook.getBorrowedBy());
    }

    @AfterEach
    void cleanUpAfterEachTest() {
        System.out.println("[PER_CLASS] 4. @AfterEach - clearing Book fixture reference");
        sharedCatalogBook = null;
    }

    @AfterAll
    void tearDownOnceAfterAllTests() {
        System.out.println("[PER_CLASS] 5. @AfterAll - total tests run on this single instance: "
                + testsExecutedOnSameInstance);
    }
}
