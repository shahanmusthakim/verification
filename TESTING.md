# Testing Strategy & Code Guide — Library Management System

> **Project**: `org.example:LibraryManagementSystem` (Java 21 · Spring Boot 3.5.16 · H2 · JUnit 5 · Mockito · JaCoCo 0.8.16)  
> **Latest Verified Build (`mvn clean verify`)**: **135 tests passed** (`0` failures, `0` errors, `0` skipped) · **322 / 325 lines covered (99.1%)** · JaCoCo `0.85` gate passed

---

## Table of Contents

1. [At a Glance: Testing Pyramid](#1-at-a-glance-testing-pyramid)
2. [White-Box, Black-Box & Gray-Box Breakdown](#2-white-box-black-box--gray-box-breakdown)
3. [Stage 1 — Assertions & Test Lifecycles (`@Tag("assertions")`)](#3-stage-1--assertions--test-lifecycles-tagassertions)
4. [Stage 2 — Parameterized Data-Driven Tests (`@Tag("parameterized")`)](#4-stage-2--parameterized-data-driven-tests-tagparameterized)
5. [Stage 3 — Service, Validation & Dynamic Unit Tests (`@Tag("unit")`)](#5-stage-3--service-validation--dynamic-unit-tests-tagunit)
6. [Stage 4 — Integration & Concurrency Tests (`@Tag("integration")`)](#6-stage-4--integration--concurrency-tests-tagintegration)
7. [Verified JaCoCo Coverage Report](#7-verified-jacoco-coverage-report)
8. [Live Demo & Command Cheat Sheet](#8-live-demo--command-cheat-sheet)

---

## 1. At a Glance: Testing Pyramid

```mermaid
flowchart TB
    E2E["Stage 4B: Full-Stack E2E and Concurrency (@SpringBootTest) - REST, HTML Web Flow, Race Test, Dev Seed"]
    SLICE["Stage 4A: Spring Slice Tests (@DataJpaTest and @WebMvcTest) - H2 SQL, REST JSON, Thymeleaf Views"]
    UNIT["Stage 3: Isolated Unit and DTO Tests (@Tag unit) - Mockito Logic, Bean Validation, Dynamic and Repeated"]
    PARAM["Stage 2: Parameterized Tests (@Tag parameterized) - Boundaries, Enums, CSVs, MethodSource"]
    BASE["Stage 1: Assertions and Lifecycles (@Tag assertions) - Entity/DTO Mapping, Guard Clauses, Lifecycles"]

    BASE --> PARAM --> UNIT --> SLICE --> E2E
```

### Summary by Stage

| Stage | `@Tag` | Package | Spring / DB? | What It Proves |
| --- | --- | --- | --- | --- |
| **Stage 1** | `assertions` | `org.example.assertions` | No | Core entity/DTO behavior, fast-fail guard clauses, exception types, and JUnit 5 lifecycle isolation |
| **Stage 2** | `parameterized` | `org.example.parameterized` | No | Input boundaries, regex rules, enums, and multi-row CSV/method datasets work uniformly |
| **Stage 3** | `unit` | `org.example.unit` | No | Complete service workflows with Mockito mocks, all request DTO constraints, and dynamic/repeated checks |
| **Stage 4** | `integration` | `org.example.integration` | Yes (H2 / MVC / App) | Real SQL updates, HTTP routing, error JSON, Thymeleaf HTML rendering, full workflows, and thread safety |

---

## 2. White-Box, Black-Box & Gray-Box Breakdown

| Approach | Meaning | How It Is Applied Here | Test Classes |
| --- | --- | --- | --- |
| **White-Box** | Tests know internal classes, mocks, branches, and code coverage | Mocks repositories, captures saved entities (`ArgumentCaptor`), verifies internal method calls/branches (`scoreRows == 0`), checks instance hashes, and measures line/branch coverage via JaCoCo | `BookServiceUnitTest`, `UserServiceUnitTest`, `BookAssertionsTest`, `ServiceAssertionsTest`, `AssertionsLifecycleTest`, `PerMethodLifecycleTest` |
| **Black-Box** | Tests supply inputs and verify outputs/contracts without mocking internals | Tests boundary values (`-5, -1, 0, 1`), invalid/valid CSV & regex tables, Bean Validation constraints, full-stack REST JSON flows, HTML form workflows, and multi-threaded reservation outcomes | `BookParameterizedTest`, `UserParameterizedTest`, `DtoValidationTest`, `DynamicAndRepeatedTest`, `LibraryEndToEndIntegrationTest`, `WebEndToEndIntegrationTest`, `DevDataInitializerIntegrationTest` |
| **Gray-Box** | Tests public endpoints/queries while knowing internal slice boundaries | Drives real HTTP routes (`MockMvc`) with `@MockitoBean` services, or executes repository methods against H2 knowing `@Modifying` SQL update semantics | `RestApiIntegrationTest`, `WebControllerIntegrationTest`, `RepositoryIntegrationTest` |

---

## 3. Stage 1 — Assertions & Test Lifecycles (`@Tag("assertions")`)

Location: `src/test/java/org/example/assertions/`

### 3.1 Domain & DTO Assertions — [`BookAssertionsTest.java`](src/test/java/org/example/assertions/BookAssertionsTest.java)
- **Purpose**: Verify entity builders, DTO mappers, object identity vs. equality, collections, regex line matching, and mapping speed.
- **How it works**:
  - Uses `@Nested` classes (`BookFieldAndMappingTests`, `CollectionAndPerformanceTests`) to organize tests cleanly.
  - `assertAll(...)` checks every `Book` field at once so multiple mismatches report together.
  - `assertSame` confirms enum singletons (`BookStatus.AVAILABLE`), while `assertNotSame` + `assertEquals` proves two separate `Book` instances map to equal `BookResponse` records.
  - `assertArrayEquals`, `assertIterableEquals`, `assertLinesMatch` (with regex), and `assertTimeout(Duration.ofMillis(500), ...)` verify ordering and performance across 1,000 objects.

### 3.2 Service Guard Clauses & Exceptions — [`ServiceAssertionsTest.java`](src/test/java/org/example/assertions/ServiceAssertionsTest.java)
- **Purpose**: Verify invalid arguments fail immediately before touching any repository, and all 5 custom exceptions preserve their messages.
- **How it works**:
  - Constructs `new BookService(null, null)` and `new UserService(null)` — proving guard clauses reject `null` requests, `0` pages, malformed emails, and blank usernames without calling a repository.
  - Uses `assertThrows`, `assertInstanceOf`, `assertDoesNotThrow`, and a `try { ... fail(...); } catch (ValidationException ...)` guard.

### 3.3 JUnit 5 Lifecycle Comparison
- **[`AssertionsLifecycleTest.java`](src/test/java/org/example/assertions/AssertionsLifecycleTest.java) (`PER_CLASS`)**: Uses `@TestInstance(Lifecycle.PER_CLASS)` + `@TestMethodOrder(OrderAnnotation.class)`. `@BeforeAll` and `@AfterAll` run once on the single shared instance (verified via `System.identityHashCode(this)`), while `@BeforeEach` resets `sharedCatalogBook` to `AVAILABLE` between `@Order(1)` and `@Order(2)`.
- **[`PerMethodLifecycleTest.java`](src/test/java/org/example/assertions/PerMethodLifecycleTest.java) (`PER_METHOD`)**: Proves JUnit 5's default creates a fresh instance per `@Test` (`perInstanceCounter` resets to `0` and ends at `1` in each test, while a `static` counter reaches `2`).

---

## 4. Stage 2 — Parameterized Data-Driven Tests (`@Tag("parameterized")`)

Location: `src/test/java/org/example/parameterized/` · Fixtures: [`books.csv`](src/test/resources/books.csv), [`users.csv`](src/test/resources/users.csv)

### 4.1 Book Parameterized Suite — [`BookParameterizedTest.java`](src/test/java/org/example/parameterized/BookParameterizedTest.java)
- **Purpose**: Eliminate duplicate test methods by feeding boundary, null/empty, enum, CSV, and factory inputs into `BookService`.
- **Argument sources used**:
  - `@ValueSource(ints = {-5, -1, 0})` & `@ValueSource(strings = {"", " ", "\t"})` — rejects non-positive pages and blank fields.
  - `@NullSource`, `@EmptySource`, `@NullAndEmptySource` — covers `null` requests, empty search queries, and `null`/empty ISBNs.
  - `@EnumSource(BookStatus.class)` — verifies filtering for every `BookStatus` (`AVAILABLE`, `BORROWED`).
  - `@CsvFileSource(resources = "/books.csv", numLinesToSkip = 1)` — registers 10 sample books against a mocked `BookRepository`.
  - `@MethodSource` — pulls `Stream<Arguments>` both from the same class and externally from [`BookRequestTestData.java`](src/test/java/org/example/parameterized/BookRequestTestData.java).

### 4.2 User Parameterized & Bean Validation Suite — [`UserParameterizedTest.java`](src/test/java/org/example/parameterized/UserParameterizedTest.java)
- **Purpose**: Verify both `UserService.registerUser` validation logic and Jakarta Bean Validation annotations on `CreateUserRequest`.
- **How it works**:
  - `@BeforeAll` / `@AfterAll` manage a Jakarta `ValidatorFactory` / `Validator`.
  - `@CsvSource` checks 6 phone/email combinations against both `UserService.registerUser` and `validator.validate(request)` (`@Pattern`, `@Email`).
  - `@CsvFileSource(resources = "/users.csv", numLinesToSkip = 1)` registers 10 users and asserts `libraryScore == 0`.

---

## 5. Stage 3 — Service, Validation & Dynamic Unit Tests (`@Tag("unit")`)

Location: `src/test/java/org/example/unit/`

### 5.1 Complete Service Business Logic — [`BookServiceUnitTest.java`](src/test/java/org/example/unit/BookServiceUnitTest.java) & [`UserServiceUnitTest.java`](src/test/java/org/example/unit/UserServiceUnitTest.java)
- **Purpose**: Exercise every service branch (happy paths, trimming, duplicates, missing records, and edge cases) in isolation using `@ExtendWith(MockitoExtension.class)`.
- **Code highlight**:
  ```java
  // Verifies reserveBook fails fast on unknown user without calling BookRepository
  when(userRepository.existsByUsername("ghost")).thenReturn(false);
  assertThrows(UserNotFoundException.class,
          () -> bookService.reserveBook("978-0132350884", "ghost"));
  verifyNoInteractions(bookRepository);
  ```
- **Key scenarios covered**:
  - `BookService`: input trimming, blank description → `null` (`ArgumentCaptor`), `DuplicateResourceException`, `reserveBook` (success, missing user, missing book, already borrowed), `returnBook` (success + `incrementLibraryScore`, not borrowed, concurrent `0`-row return, missing borrower `scoreRows == 0`).
  - `UserService`: `null` request, trimming, `DuplicateResourceException`, `getUserByUsername`, `getAllUsers`, `countUsers`.

### 5.2 Remaining Request DTO Validation — [`DtoValidationTest.java`](src/test/java/org/example/unit/DtoValidationTest.java)
- **Purpose**: Verify Jakarta Bean Validation (`@NotBlank`, `@NotNull`, `@Positive`) on `CreateBookRequest` and `ReserveBookRequest` without starting Spring.

### 5.3 Dynamic, Repeated & Conditional Tests — [`DynamicAndRepeatedTest.java`](src/test/java/org/example/unit/DynamicAndRepeatedTest.java)
- **Purpose**: Demonstrate JUnit 5 runtime test generation, repetition stability, and assumption guards:
  - `@TestFactory` (`Stream<DynamicTest>`) generates validation cases dynamically at runtime.
  - `@RepeatedTest(3)` confirms deterministic `BookResponse.from` mapping across repetitions.
  - `Assumptions.assumeTrue(...)` gates execution on Java 21+.

---

## 6. Stage 4 — Integration & Concurrency Tests (`@Tag("integration")`)

Location: `src/test/java/org/example/integration/`

### 6.1 JPA Repository Slice — [`RepositoryIntegrationTest.java`](src/test/java/org/example/integration/RepositoryIntegrationTest.java)
- **Purpose**: Verify custom JPQL queries, sorting, unique DB constraints, and atomic `@Modifying` updates against real H2 SQL (`@DataJpaTest`).
- **Code highlight**:
  ```java
  int firstReserve = bookRepository.reserveIfAvailable("978-0132350884", "alice");
  assertEquals(1, firstReserve);

  int secondReserve = bookRepository.reserveIfAvailable("978-0132350884", "bob");
  assertEquals(0, secondReserve);
  ```
  `@Modifying(clearAutomatically = true, flushAutomatically = true)` ensures subsequent `findById` calls read fresh DB state instead of a stale persistence context.

### 6.2 REST API & Error Handler Slice — [`RestApiIntegrationTest.java`](src/test/java/org/example/integration/RestApiIntegrationTest.java)
- **Purpose**: Test `/api/books` and `/api/users` routing, JSON serialization, `@Valid` errors, and `GlobalExceptionHandler` status-code mapping via `@WebMvcTest` + `MockMvc` + `@MockitoBean`.
- **Mappings verified**: `201 Created`, `200 OK`, `400 Bad Request` (`MethodArgumentNotValidException`, `ValidationException`, malformed JSON), `404 Not Found` (`BookNotFoundException`, `UserNotFoundException`), `409 Conflict` (`DuplicateResourceException`, `BookNotAvailableException`, `DataIntegrityViolationException`), and `500 Internal Server Error`.

### 6.3 Thymeleaf Web Controller Slice — [`WebControllerIntegrationTest.java`](src/test/java/org/example/integration/WebControllerIntegrationTest.java)
- **Purpose**: Test every HTML route (`GET` and `POST`) in `LibraryWebController`, verifying view names, model attributes, validation error re-renders, `302` redirects, and flash messages (`successMessage` / `errorMessage`).

### 6.4 Full-Stack REST & Concurrency E2E — [`LibraryEndToEndIntegrationTest.java`](src/test/java/org/example/integration/LibraryEndToEndIntegrationTest.java)
- **Purpose**: Boot the full application (`@SpringBootTest`, `@AutoConfigureMockMvc`, isolated H2 `e2edb`) to test real multi-step transactions and race conditions.
- **Two key tests**:
  1. **Full Circulation Lifecycle**: `POST /api/users` → `POST /api/books` → `POST /api/books/{isbn}/reserve` → duplicate reserve (`409`) → `POST /api/books/{isbn}/return` → `GET /api/users/{username}` (`libraryScore == 1`).
  2. **5-Thread Concurrency Test**: Uses `ExecutorService` + `CountDownLatch` so 5 threads call `bookService.reserveBook(...)` simultaneously on one `AVAILABLE` book, proving **only 1 succeeds** and **4 receive `BookNotAvailableException`**.

### 6.5 Full-Stack HTML Web UI E2E — [`WebEndToEndIntegrationTest.java`](src/test/java/org/example/integration/WebEndToEndIntegrationTest.java)
- **Purpose**: Exercise the complete Thymeleaf user journey end-to-end against real services and H2 (`webe2edb`):
  `GET /` (`0` counts) → `POST /users/register` → `POST /books/add` → `GET /books?query=clean` → `POST /books/reserve` → `GET /users/profile` (`score=0`) → `POST /books/return` → `GET /users/alice` (`score=1`) → `GET /` (`totalBooks=1`, `availableBooks=1`, `borrowedBooks=0`, `totalUsers=1`).

### 6.6 Dev Profile Seeding — [`DevDataInitializerIntegrationTest.java`](src/test/java/org/example/integration/DevDataInitializerIntegrationTest.java)
- **Purpose**: Boot with the default `dev` profile (isolated H2 `devinitdb`) and verify `DevDataInitializer` seeds 2 users (`alice`, `bob`) and 5 books idempotently.

---

## 7. Verified JaCoCo Coverage Report

From `target/site/jacoco/jacoco.csv` after `mvn clean verify` (`135` tests passed, `jacoco:check` minimum `0.85` met):

| Class | Lines Covered | Methods Covered | Coverage |
| --- | --- | --- | --- |
| `LibraryWebController` | 77 / 77 | 13 / 13 | 100% |
| `BookService` | 74 / 74 | 13 / 15 | 100% lines |
| `DevDataInitializer` | 64 / 64 | 2 / 2 | 100% |
| `UserService` | 38 / 38 | 7 / 7 | 100% |
| `GlobalExceptionHandler` | 26 / 27 | 11 / 11 | 96.3% lines |
| `BookResponse` & `UserResponse` | 19 / 19 | 4 / 4 | 100% |
| `BookRestController` & `UserRestController` | 9 / 9 | 7 / 7 | 100% |
| Custom Exceptions (5) + `BookStatus` + `ApiErrorResponse` | 14 / 14 | 7 / 7 | 100% |
| `LibraryManagementApplication` | 1 / 3 | 1 / 2 | `main()` entry |
| **Total Bundle** | **322 / 325** | **65 / 68** | **99.1% lines** |

---

## 8. Live Demo & Command Cheat Sheet

| Goal | Command |
| --- | --- |
| Run full build, all 135 tests, JaCoCo report & `0.85` gate | `mvn clean verify` |
| Run all default tests + generate JaCoCo report | `mvn test` |
| Run Stage 1 (Assertions & Lifecycles) only | `mvn test -Dgroups=assertions` |
| Run Stage 2 (Parameterized) only | `mvn test -Dgroups=parameterized` |
| Run Stage 3 (Mockito Unit, DTO & Dynamic) only | `mvn test -Dgroups=unit` |
| Run Stage 4 (Repository, MVC, E2E & Concurrency) only | `mvn test -Dgroups=integration` |
| Run `known-bug` regression profile | `mvn test -Pbugs` |
