# Software Verification & Testing — VIVA Guide

This guide documents every test stage built for the **Library Management System** (`org.example`). All tests are plain JUnit 5 + Mockito (no Spring context, no database server, fast execution).

## Stage Progress

| Stage | Topic | Tag / Package | Status |
|---|---|---|---|
| Stage 1 | Assertions & JUnit 5 Lifecycle | `@Tag("assertions")` / `org.example.assertions` | Done |
| Stage 2 | Parameterized Tests | `@Tag("parameterized")` / `org.example.parameterized` | Pending |
| Stage 3 | Mockito (Mocks, Stubs, Spies, Captors) | `@Tag("mockito")` / `org.example.mockito` | Pending |
| Stage 4 | Black-Box Testing (EP, BVA, Decision Table, State Transition) | `@Tag("blackbox")` / `org.example.blackbox` | Pending |
| Stage 5 | White-Box Testing (CFG, Cyclomatic Complexity, MC/DC, Coverage) | `@Tag("whitebox")` / `org.example.whitebox` | Pending |
| Stage 6 | Final Package, Bug Reports & Top 30 VIVA Q&A | `docs/bug-reports.md`, `docs/VIVA_GUIDE.md` | Pending |

---

## Stage 1 – Assertions & JUnit 5 Lifecycle

### 1. What This Test Type Is
Assertion tests are the most fundamental building blocks of automated Java unit testing. They verify that a small, isolated piece of code (such as an entity builder, a DTO mapper, or a service guard clause) produces the exact expected value, state, reference identity, timing, or exception when called with known inputs. JUnit 5 executes each test inside a structured lifecycle (`@BeforeAll`, `@BeforeEach`, `@Test`, `@AfterEach`, `@AfterAll`) so setup and cleanup are repeatable and isolated. By using descriptive assertion helpers like `assertAll`, `assertThrows`, and `assertLinesMatch`, failures pinpoint the exact broken requirement in milliseconds without starting Spring or a database.

### 2. Where the Tests Are

| Test class | Test method (or group) | Which project class/method it tests | Technique/feature used | What it proves |
|---|---|---|---|---|
| `AssertionsLifecycleTest` | `lifecycleBook_firstTest_startsAvailableAndIncrementsSharedCounter`, `lifecycleBook_secondTest_receivesFreshBookFixture` | `Book` builder & setters | `@TestInstance(PER_CLASS)`, `@BeforeAll`, `@BeforeEach`, `@AfterEach`, `@AfterAll` | `@BeforeAll` and `@AfterAll` run once on a single shared instance, while `@BeforeEach` resets mutable fixture state between tests |
| `PerMethodLifecycleTest` | `perMethodLifecycle_firstBookTest_startsWithFreshCounter`, `perMethodLifecycle_secondBookTest_getsNewInstanceWithCounterReset` | `Book` builder | Default `PER_METHOD` lifecycle, instance counter, static `@AfterAll` | JUnit creates a separate class instance per `@Test` method so instance fields never leak across tests |
| `BookAssertionsTest` | `BookFieldAndMappingTests` (`@Nested`) | `Book`, `BookStatus`, `LibraryUser`, `BookResponse.from`, `UserResponse.from` | `assertAll`, `assertEquals` + lambda message supplier, `assertNotEquals`, `assertNull`, `assertNotNull`, `assertTrue`, `assertFalse`, `assertSame`, `assertNotSame` | All 8 `Book` fields and 7 `LibraryUser` fields map properly; enum constants share identity (`assertSame`) while distinct copies do not (`assertNotSame`) |
| `BookAssertionsTest` | `CollectionAndPerformanceTests` (`@Nested`) | `BookStatus.values()`, `BookResponse.from` | `assertArrayEquals`, `assertIterableEquals`, `assertLinesMatch` (with regex), `assertTimeout` | Status enum order is preserved, ISBN lists match order, title lines match exact + regex patterns, and 1000 mappings complete in < 500 ms |
| `ServiceAssertionsTest` | `registerBookAndUser_invalidInputs_throwValidationExceptionWithMessage` | `BookService.registerBook`, `UserService.registerUser` | `assertThrows` (lambda + exact message), `assertInstanceOf`, `assertTrue` | Null requests, zero pages, and invalid email fail fast with `ValidationException` before touching any repository |
| `ServiceAssertionsTest` | `reserveBook_blankUsername_triggersValidationExceptionBeforeFailGuard` | `BookService.reserveBook` | `fail()` inside `try/catch`, `assertEquals` | Blank username triggers `ValidationException` before execution ever reaches `fail()` |
| `ServiceAssertionsTest` | `customExceptionsAndValidDtos_constructed_preserveMessagesAndDoNotThrow` | `CreateBookRequest`, `CreateUserRequest`, all 5 custom exceptions | `assertDoesNotThrow`, `assertThrows`, `assertInstanceOf`, `assertEquals` | Valid DTO builders never throw, and all 5 custom exceptions retain their messages |

**`PER_METHOD` vs `PER_CLASS` Lifecycle Comparison:**
- **`PER_METHOD` (default in JUnit 5):** JUnit constructs a brand-new instance of the test class before each `@Test` method. Instance fields start fresh every time, preventing accidental shared-state bugs. `@BeforeAll` and `@AfterAll` must be `static`.
- **`PER_CLASS` (`@TestInstance(Lifecycle.PER_CLASS)`):** JUnit constructs the test class only once and runs all `@Test` methods on that same object. `@BeforeAll` and `@AfterAll` can be non-static, and you can share expensive setup (like reading a large fixture), though `@BeforeEach` should still reset mutable state.

### 3. How to Run Only This Stage
- **Command:** `mvn test -Dgroups=assertions`
- **Full test + coverage HTML:** `mvn clean test` -> open `target/site/jacoco/index.html`
- **Surefire XML/text reports:** `target/surefire-reports/`
- **Latest run result:** `Tests run: 13, Failures: 0, Errors: 0, Skipped: 0`.

### 4. Five Most Important Points to Say in the VIVA
1. **`assertEquals` vs `assertSame`:** `assertEquals` checks logical value equality using `.equals()`, whereas `assertSame` checks memory reference identity using `==` (for example, `BookStatus.AVAILABLE` enum singleton vs two distinct `Book` objects).
2. **`assertAll` vs separate assertions:** Separate assertions stop at the first failure, hiding later bugs; `assertAll` runs every lambda inside it and reports all failing fields together in one failure report.
3. **Why `assertThrows` takes a lambda:** Passing `() -> bookService.registerBook(null)` delays execution so JUnit can invoke the call inside a `try/catch` block, verify the expected exception type, and return the caught exception for message/type assertions.
4. **Why `PER_METHOD` is JUnit 5's default:** Creating a new test class instance per test method guarantees test independence (one test's instance fields cannot corrupt another test).
5. **Lazy message suppliers (`() -> "..."`):** Passing a lambda instead of a plain `String` avoids building expensive error strings unless the assertion actually fails.

### 5. Five Likely Examiner Questions with Model Answers
1. **Q:** Why did you pass `null` repositories into `BookService` and `UserService` in `ServiceAssertionsTest`?  
   **A:** Only to test early guard-clause checks (like `registerBook(null)`, blank ISBN, or invalid email format) that throw `ValidationException` before the code ever calls `bookRepository` or `userRepository`. Anything that reaches a repository requires Mockito (Stage 3).
2. **Q:** What is the execution order of `@BeforeAll`, `@BeforeEach`, `@Test`, `@AfterEach`, and `@AfterAll`?  
   **A:** `@BeforeAll` runs once first, then `@BeforeEach -> @Test -> @AfterEach` repeats for every test method, and finally `@AfterAll` runs once at the end. `AssertionsLifecycleTest` prints this exact sequence to the console.
3. **Q:** How does `assertLinesMatch` differ from `assertIterableEquals`?  
   **A:** `assertIterableEquals` requires exact equality (`.equals()`) for every element in order, whereas `assertLinesMatch` compares `List<String>` and treats expected strings as regular expressions (e.g., `"Refactoring \\(\\d+nd Edition\\)"`) as well as supporting fast-forward markers.
4. **Q:** Why is `fail()` used inside a `try/catch` block when `assertThrows` already exists?  
   **A:** `assertThrows` is cleaner in modern JUnit 5, while `try { riskyCall(); fail("..."); } catch (ExpectedEx e) { ... }` is the classic pattern showing explicitly that reaching the line after `riskyCall()` is a test failure.
5. **Q:** When would you use `@Disabled` instead of deleting a test?  
   **A:** Only temporarily when a feature is unfinished or an environment dependency is unavailable, and always with a clear reason string (`@Disabled("reason")`) so the team sees why it was skipped in reports rather than silently losing test coverage.

---

## Stage 2 – Parameterized Tests

*To be filled in Stage 2.*

---

## Stage 3 – Mockito

*To be filled in Stage 3.*

---

## Stage 4 – Black-Box Testing

*To be filled in Stage 4.*

---

## Stage 5 – White-Box Testing

*To be filled in Stage 5.*

---

## Stage 6 – Final Summary & Top 30 VIVA Questions

*To be filled in Stage 6.*
