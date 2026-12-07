# Library Management System — Testing Overview

This repository contains the **Library Management System** (`org.example:LibraryManagementSystem`, Java 21, Spring Boot 3.5.16) along with a multi-layered JUnit 5 unit and integration test suite under `src/test/`.

For a detailed explanation of **why each testing layer exists**, **what bugs it catches**, and **line-by-line code walkthroughs**, see [`TESTING.md`](TESTING.md).

## Test Stack & Maven Configuration

Configured in [`pom.xml`](pom.xml):

- **Test Framework**: JUnit 5 (via `spring-boot-starter-test`)
- **Mocking**: Mockito (`@ExtendWith(MockitoExtension.class)` and Spring Boot `@MockitoBean`)
- **Bean Validation**: Jakarta Bean Validation (`ValidatorFactory` / `Validator`)
- **Integration Testing**: `@DataJpaTest` (H2 in PostgreSQL mode), `@WebMvcTest` (`MockMvc`), and `@SpringBootTest`
- **Code Coverage**: JaCoCo (`0.8.16`), with `prepare-agent`, `report` (`test` phase), and `check` (`verify` phase requiring minimum `0.85` bundle line coverage)
- **Test Filtering (`maven-surefire-plugin`)**:
  - Default `test.excludedGroups` property is `known-bug`
  - A `bugs` Maven profile (`-Pbugs`) runs tests tagged with `known-bug`

---

## Summary of Testing Performed

| Stage | `@Tag` | Package | Scope |
| --- | --- | --- | --- |
| Stage 1 | `assertions` | `org.example.assertions` | JUnit 5 assertions, `@Nested` grouping, guard-clause exceptions, and `PER_CLASS` vs `PER_METHOD` lifecycles |
| Stage 2 | `parameterized` | `org.example.parameterized` | Data-driven tests (`@ValueSource`, `@NullSource`, `@EmptySource`, `@NullAndEmptySource`, `@EnumSource`, `@CsvSource`, `@CsvFileSource`, `@MethodSource`) |
| Stage 3 | `unit` | `org.example.unit` | Complete Mockito unit tests for `BookService` / `UserService` and Jakarta Bean Validation for `CreateBookRequest` / `ReserveBookRequest` |
| Stage 4 | `integration` | `org.example.integration` | `@DataJpaTest` repositories, `@WebMvcTest` REST & Thymeleaf controllers, `@SpringBootTest` full lifecycle, concurrency race-condition test, and `dev` data initialization |

### Test Classes Inventory

- **Assertions & Lifecycle (`org.example.assertions`)**:
  - [`BookAssertionsTest.java`](src/test/java/org/example/assertions/BookAssertionsTest.java)
  - [`ServiceAssertionsTest.java`](src/test/java/org/example/assertions/ServiceAssertionsTest.java)
  - [`AssertionsLifecycleTest.java`](src/test/java/org/example/assertions/AssertionsLifecycleTest.java)
  - [`PerMethodLifecycleTest.java`](src/test/java/org/example/assertions/PerMethodLifecycleTest.java)
- **Parameterized (`org.example.parameterized`)**:
  - [`BookParameterizedTest.java`](src/test/java/org/example/parameterized/BookParameterizedTest.java)
  - [`BookRequestTestData.java`](src/test/java/org/example/parameterized/BookRequestTestData.java)
  - [`UserParameterizedTest.java`](src/test/java/org/example/parameterized/UserParameterizedTest.java)
- **Unit (`org.example.unit`)**:
  - [`BookServiceUnitTest.java`](src/test/java/org/example/unit/BookServiceUnitTest.java)
  - [`UserServiceUnitTest.java`](src/test/java/org/example/unit/UserServiceUnitTest.java)
  - [`DtoValidationTest.java`](src/test/java/org/example/unit/DtoValidationTest.java)
  - [`DynamicAndRepeatedTest.java`](src/test/java/org/example/unit/DynamicAndRepeatedTest.java)
- **Integration (`org.example.integration`)**:
  - [`RepositoryIntegrationTest.java`](src/test/java/org/example/integration/RepositoryIntegrationTest.java)
  - [`RestApiIntegrationTest.java`](src/test/java/org/example/integration/RestApiIntegrationTest.java)
  - [`WebControllerIntegrationTest.java`](src/test/java/org/example/integration/WebControllerIntegrationTest.java)
  - [`LibraryEndToEndIntegrationTest.java`](src/test/java/org/example/integration/LibraryEndToEndIntegrationTest.java)
  - [`WebEndToEndIntegrationTest.java`](src/test/java/org/example/integration/WebEndToEndIntegrationTest.java)
  - [`DevDataInitializerIntegrationTest.java`](src/test/java/org/example/integration/DevDataInitializerIntegrationTest.java)
- **Test Resources**:
  - [`src/test/resources/books.csv`](src/test/resources/books.csv)
  - [`src/test/resources/users.csv`](src/test/resources/users.csv)

---

## Running the Tests

Run the full test suite (excludes `known-bug` and generates a JaCoCo coverage report in `target/site/jacoco/index.html`):

```bash
mvn test
```

Run a specific stage by JUnit tag:

```bash
mvn test -Dgroups=assertions
mvn test -Dgroups=parameterized
mvn test -Dgroups=unit
mvn test -Dgroups=integration
```

Run tests in the `bugs` profile (`known-bug` group):

```bash
mvn test -Pbugs
```

Run the full verification build (runs all tests, generates the JaCoCo report, and enforces the `0.85` minimum line coverage gate):

```bash
mvn verify
```

Latest verified `mvn clean verify` run: **135 tests run, 0 failures, 0 errors, 0 skipped** (`jacoco:check` passed).
