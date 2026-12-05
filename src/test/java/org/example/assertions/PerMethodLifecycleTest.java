package org.example.assertions;

import org.example.Book;
import org.example.BookStatus;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("assertions")
@DisplayName("Stage 1: Default PER_METHOD Lifecycle Proof")
class PerMethodLifecycleTest {

    private static int totalInstancesCreated = 0;
    private int perInstanceCounter = 0;

    PerMethodLifecycleTest() {
        totalInstancesCreated++;
        System.out.println("[PER_METHOD] Constructor called -> totalInstancesCreated=" + totalInstancesCreated
                + " (instance hash=" + System.identityHashCode(this) + ")");
    }

    @BeforeEach
    void logBeforeEach() {
        System.out.println("[PER_METHOD] @BeforeEach on instance hash=" + System.identityHashCode(this));
    }

    @Test
    @DisplayName("First test sees perInstanceCounter start at 0 and reach 1")
    void perMethodLifecycle_firstBookTest_startsWithFreshCounter() {
        Book cleanCode = Book.builder()
                .isbn("978-0132350884")
                .name("Clean Code")
                .author("Robert C. Martin")
                .status(BookStatus.AVAILABLE)
                .numberOfPages(464)
                .build();

        perInstanceCounter++;
        assertEquals("Clean Code", cleanCode.getName());
        assertEquals(1, perInstanceCounter);
    }

    @Test
    @DisplayName("Second test runs on a separate instance and also sees perInstanceCounter equal 1")
    void perMethodLifecycle_secondBookTest_getsNewInstanceWithCounterReset() {
        Book effectiveJava = Book.builder()
                .isbn("978-0134685991")
                .name("Effective Java")
                .author("Joshua Bloch")
                .status(BookStatus.AVAILABLE)
                .numberOfPages(412)
                .build();

        perInstanceCounter++;
        assertEquals("Effective Java", effectiveJava.getName());
        assertEquals(1, perInstanceCounter);
    }

    @AfterAll
    static void logTotalInstancesCreated() {
        System.out.println("[PER_METHOD] @AfterAll -> total instances created = " + totalInstancesCreated);
    }
}
