# Library Management System — Testing Overview

This repository contains the **Library Management System** (`org.example:LibraryManagementSystem`, Java 21, Spring Boot 3.5.16) along with a structured JUnit 5 test suite organized into two stages under `src/test/`.

## Test Stack & Maven Configuration

Configured in [`pom.xml`](pom.xml):

- **Test Framework**: JUnit 5 (via `spring-boot-starter-test`)
- **Mocking**: Mockito (for isolating `BookService` and `UserService` from `BookRepository` and `LibraryUserRepository`)
- **Bean Validation**: Jakarta Bean Validation (`ValidatorFactory` / `Validator`)
- **Code Coverage**: JaCoCo (`0.8.16`), with `prepare-agent` and `report` bound to the Maven `test` phase
- **Test Filtering (`maven-surefire-plugin`)**:
  - Default `test.excludedGroups` property is `known-bug`
  - A `bugs` Maven profile (`-Pbugs`) runs tests tagged with `known-bug`

---

## Summary of Testing Performed

All tests currently in the repository are **unit and DTO validation tests** (no Spring Boot application context or database is started during test execution). They are grouped into two JUnit `@Tag` categories:

| Stage | Tag | Package | Focus |
| --- | --- | --- | --- |
| Stage 1 | `assertions` | `org.example.assertions` | JUnit 5 assertions, nested test grouping, exception/guard-clause checks, and `PER_CLASS` vs `PER_METHOD` test lifecycles |
| Stage 2 | `parameterized` | `org.example.parameterized` | Data-driven parameterized tests using JUnit 5 argument sources, Mockito repository mocks, CSV fixtures, and Jakarta Bean Validation |

---

### Stage 1: Assertions & Test Lifecycle (`@Tag("assertions")`)

Located in `src/test/java/org/example/assertions/`:

1. **[`BookAssertionsTest.java`](src/test/java/org/example/assertions/BookAssertionsTest.java)** — Domain entity & DTO assertions organized with `@Nested` test classes:
   - **`BookFieldAndMappingTests`**:
     - Verifies all `Book` builder fields in a single grouped assertion (`assertAll`, `assertEquals`, `assertSame`, `assertNull`, `assertNotNull`).
     - Verifies `BookResponse.from(Book)` and `UserResponse.from(LibraryUser)` mapping accuracy, default `AVAILABLE` status, and lazy failure message lambdas (`assertEquals`, `assertNotEquals`, `assertNull`, `assertTrue`, `assertFalse`).
     - Distinguishes enum singleton identity (`assertSame`) from distinct `Book` object instances (`assertNotSame`) that map to equal `BookResponse` records (`assertEquals`).
   - **`CollectionAndPerformanceTests`**:
     - Verifies `BookStatus.values()` array order (`assertArrayEquals`) and mapped ISBN lists (`assertIterableEquals`).
     - Verifies exact and regex-based title matching (`assertLinesMatch`).
     - Verifies mapping 1,000 `Book` instances to `BookResponse` completes within 500 ms (`assertTimeout`).

2. **[`ServiceAssertionsTest.java`](src/test/java/org/example/assertions/ServiceAssertionsTest.java)** — Service guard clauses & custom exceptions:
   - Instantiates `BookService(null, null)` and `UserService(null)` to test validation guard clauses executed before any repository interaction.
   - Verifies `ValidationException` types and exact messages for `null` book requests, zero-page books, and malformed user emails (`assertThrows`, `assertEquals`, `assertInstanceOf`, `assertTrue`).
   - Uses an explicit `fail(...)` guard to prove `BookService.reserveBook` throws `ValidationException` on blank usernames before reaching the subsequent line.
   - Confirms valid `CreateBookRequest` and `CreateUserRequest` builds succeed (`assertDoesNotThrow`) and tests all five custom domain exceptions (`BookNotFoundException`, `UserNotFoundException`, `BookNotAvailableException`, `DuplicateResourceException`, `ValidationException`) preserve their messages.

3. **[`AssertionsLifecycleTest.java`](src/test/java/org/example/assertions/AssertionsLifecycleTest.java)** — `PER_CLASS` lifecycle verification:
   - Annotated with `@TestInstance(TestInstance.Lifecycle.PER_CLASS)` and `@TestMethodOrder(MethodOrderer.OrderAnnotation.class)`.
   - Uses `@BeforeAll`, `@BeforeEach`, `@Order(1)`, `@Order(2)`, `@AfterEach`, and `@AfterAll` to verify that one test instance is shared across tests (same `System.identityHashCode(this)`) while `@BeforeEach` resets the `Book` fixture back to `AVAILABLE` between ordered tests.

4. **[`PerMethodLifecycleTest.java`](src/test/java/org/example/assertions/PerMethodLifecycleTest.java)** — Default `PER_METHOD` lifecycle proof:
   - Verifies JUnit 5 creates a separate test class instance for each `@Test` method: an instance-level `perInstanceCounter` starts at `0` and reaches `1` in each test, while a `static` counter tracks total constructor invocations.

---

### Stage 2: Parameterized Tests (`@Tag("parameterized")`)

Located in `src/test/java/org/example/parameterized/` with CSV fixtures in `src/test/resources/`:

1. **[`BookParameterizedTest.java`](src/test/java/org/example/parameterized/BookParameterizedTest.java)** — Parameterized testing of `BookService`:
   - `@ValueSource(ints = {-5, -1, 0})`: Rejects non-positive page counts in `registerBook`.
   - `@ValueSource(strings = {"", " ", "\t"})`: Rejects blank `isbn`, `name`, and `author` fields in `registerBook`.
   - `@NullSource`: Rejects `null` requests in `registerBook`.
   - `@EmptySource`: Confirms `searchBooks("")` delegates to mocked `BookRepository.findAllByOrderByNameAsc()`.
   - `@NullAndEmptySource`: Rejects `null` and empty ISBNs in `getBookByIsbn`.
   - `@EnumSource(BookStatus.class)`: Tests `getBooksByStatus` across all `BookStatus` values (`AVAILABLE`, `BORROWED`) with mocked `BookRepository`.
   - `@CsvFileSource(resources = "/books.csv", numLinesToSkip = 1)`: Registers 10 valid books from [`books.csv`](src/test/resources/books.csv) using mocked `BookRepository`, verifying `AVAILABLE` status and `null` borrower.
   - `@MethodSource("sameClassBookRequestCases")`: Runs valid and invalid `CreateBookRequest` cases from a static `Stream<Arguments>` provider in the same class.
   - `@MethodSource("org.example.parameterized.BookRequestTestData#externalBookRequestCases")`: Runs valid and invalid `CreateBookRequest` cases from [`BookRequestTestData.java`](src/test/java/org/example/parameterized/BookRequestTestData.java).

2. **[`UserParameterizedTest.java`](src/test/java/org/example/parameterized/UserParameterizedTest.java)** — Parameterized testing of `UserService` & Bean Validation:
   - Sets up and closes a Jakarta `ValidatorFactory` / `Validator` in `@BeforeAll` and `@AfterAll`.
   - `@ValueSource(strings = {"", " ", "\t"})`: Rejects blank `username`, `firstName`, and `lastName` in `UserService.registerUser`.
   - `@CsvSource` (service layer): Tests 6 valid and invalid `(phoneNumber, email)` combinations against `UserService.registerUser` (mocking `LibraryUserRepository` for valid cases and asserting `ValidationException` for invalid cases).
   - `@CsvSource` (DTO Bean Validation): Validates `@Pattern` and `@Email` annotations directly on `CreateUserRequest` across 6 combinations using Jakarta `Validator`.
   - `@CsvFileSource(resources = "/users.csv", numLinesToSkip = 1)`: Registers 10 valid users from [`users.csv`](src/test/resources/users.csv) using mocked `LibraryUserRepository`, verifying `username` and initial `libraryScore` of `0`.

---

## Test Fixtures & Supporting Files

- [`src/test/resources/books.csv`](src/test/resources/books.csv) — 10 sample book records (`isbn`, `name`, `author`, `description`, `publishDate`, `numberOfPages`)
- [`src/test/resources/users.csv`](src/test/resources/users.csv) — 10 sample user records (`username`, `firstName`, `lastName`, `phoneNumber`, `email`)
- [`src/test/java/org/example/parameterized/BookRequestTestData.java`](src/test/java/org/example/parameterized/BookRequestTestData.java) — External `@MethodSource` factory providing `CreateBookRequest` test cases

---

## Running the Tests

Run the default test suite (excludes `known-bug` and generates a JaCoCo coverage report in `target/site/jacoco`):

```bash
mvn test
```

Run a specific stage by JUnit tag:

```bash
mvn test -Dgroups=assertions
mvn test -Dgroups=parameterized
```

Run tests in the `bugs` profile (`known-bug` group):

```bash
mvn test -Pbugs
```
