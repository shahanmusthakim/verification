package org.example;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
@Profile("dev")
@RequiredArgsConstructor
@Slf4j
public class DevDataInitializer implements CommandLineRunner {

    private final BookService bookService;
    private final UserService userService;

    @Override
    public void run(String... args) {
        if (userService.countUsers() == 0) {
            List<CreateUserRequest> sampleUsers = List.of(
                    CreateUserRequest.builder()
                            .username("alice")
                            .firstName("Alice")
                            .lastName("Smith")
                            .phoneNumber("+1-555-010-1001")
                            .email("alice@example.com")
                            .build(),
                    CreateUserRequest.builder()
                            .username("bob")
                            .firstName("Bob")
                            .lastName("Johnson")
                            .phoneNumber("+1-555-010-1002")
                            .email("bob@example.com")
                            .build()
            );
            sampleUsers.forEach(userService::registerUser);
        }

        if (bookService.countBooks() == 0) {
            List<CreateBookRequest> sampleBooks = List.of(
                    CreateBookRequest.builder()
                            .isbn("978-0132350884")
                            .name("Clean Code")
                            .author("Robert C. Martin")
                            .description("A handbook of agile software craftsmanship.")
                            .publishDate(LocalDate.of(2008, 8, 1))
                            .numberOfPages(464)
                            .build(),
                    CreateBookRequest.builder()
                            .isbn("978-0134685991")
                            .name("Effective Java")
                            .author("Joshua Bloch")
                            .description("Best practices for the Java platform.")
                            .publishDate(LocalDate.of(2018, 1, 6))
                            .numberOfPages(412)
                            .build(),
                    CreateBookRequest.builder()
                            .isbn("978-0201633610")
                            .name("Design Patterns")
                            .author("Erich Gamma, Richard Helm, Ralph Johnson, John Vlissides")
                            .description("Elements of reusable object-oriented software.")
                            .publishDate(LocalDate.of(1994, 10, 31))
                            .numberOfPages(395)
                            .build(),
                    CreateBookRequest.builder()
                            .isbn("978-0134757599")
                            .name("Refactoring")
                            .author("Martin Fowler")
                            .description("Improving the design of existing code.")
                            .publishDate(LocalDate.of(2018, 11, 20))
                            .numberOfPages(448)
                            .build(),
                    CreateBookRequest.builder()
                            .isbn("978-0135957059")
                            .name("The Pragmatic Programmer")
                            .author("David Thomas, Andrew Hunt")
                            .description("Your journey to mastery, 20th anniversary edition.")
                            .publishDate(LocalDate.of(2019, 9, 13))
                            .numberOfPages(352)
                            .build()
            );
            sampleBooks.forEach(bookService::registerBook);
        }

        log.info("Dev profile initialized with {} books and {} users",
                bookService.countBooks(), userService.countUsers());
    }
}
