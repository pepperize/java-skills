---
name: java-testing-style
description: Use when testing or verifying Java changes, including TDD, unit and integration test coverage, Spring Boot test slices, Maven or Gradle verification, and architecture checks after production changes.
---

# Java Testing Style

## Default Heuristics

- Prefer FIRST: Fast, Isolated, Repeatable, Self-Verifying, and Timely.
- Prefer OTAO: one test covers one behavior and ideally has one reason to fail. Multiple assertions are fine when they verify that same behavior.
- Name unit tests `given{SomeCondition}_should{ExpectedResult}`.
- Name the observed value `actual`.
- Keep assertions simple and readable.
- Do not add tests for unchanged existing behavior solely because an acceptance criterion mentions it. Test the regression risk introduced by the change at the boundary where the new composition occurs, and rely on existing collaborator contracts unless those contracts or their integration changed.

## Choose The Assertion API

- Follow an explicit user direction or the project's documented assertion convention.
- Otherwise, inspect representative tests in the relevant module and test source sets. Use the API consistently used by most test classes in scope, including for custom assertions. Check imports and assertion calls rather than counting individual assertions. An AssertJ dependency on the classpath does not establish adoption.
- In a fresh project or when neither API predominates, default to JUnit Jupiter assertions from `org.junit.jupiter.api.Assertions`.
- Use the selected convention in new and changed assertions. Avoid mixing assertion APIs within new tests unless the project has a reason to do so. Do not migrate unrelated tests.

## Test Subjects, Class Names, And Boundaries

- Before editing a test, identify the production class under test and the boundary it actually exercises. Apply this check even to mechanical updates such as changed assertions, response paths, or call signatures. Classify the test by the operation it invokes and the behavior it verifies, not by the existing class name. Direct repository calls used to arrange or inspect data do not make a controller test a repository test.
- If the test belongs at another boundary, move the affected scenario to its owning test class when the move is within scope. Renaming a class that mixes boundaries does not fix ownership. If moving the scenario would require unrelated changes, make only the necessary compatibility edit and report the inherited mismatch and the correct home for the scenario.
- Name test classes exactly `<ProductionClassName>Test` for unit tests and `<ProductionClassName>IT` for integration tests. The prefix must identify the production class under test; do not substitute a feature, workflow, or scenario name or append one before the suffix. Put scenarios in test method names or nested classes.
- In request/response applications, place integration tests at controller and repository boundaries. Test intermediate layers, including application services, use cases, and orchestration classes, with unit tests and mocked collaborators.
- Exercise request-level transaction behavior, including rollback across multiple repositories, through controller integration tests. Exercise queries, ORM mappings, cascades, constraints, and optimistic locking through repository integration tests.
- A service coordinating database changes does not justify a service integration test. Choose the test boundary from the production responsibility before choosing Spring or Testcontainers; using infrastructure does not justify the boundary.

## Unit Tests

- Default to London-style unit tests for application services, use cases, orchestration classes, ports, and clients.
- Prefer `@ExtendWith(MockitoExtension.class)`, `@Mock` fields for shared collaborators, and `@InjectMocks` for the SUT as the standard unit-test setup. These annotations bring clarity by making collaborators and the subject under test immediately identifiable without manual wiring.
- Prefer mocking all collaborators, including simple configuration holders, to keep the SUT declarative with `@InjectMocks`.
- Reserve explicit SUT construction, such as a `getSut()` helper, for the uncommon case where an unmocked collaborator needs to be injected. Do not use it as the default when annotations can express the setup.
- Avoid `@BeforeEach` methods that only wire dependencies into the SUT.
- Use real collaborators only when they are intentionally part of the behavior under test and do not turn the test into a boundary integration test.
- Prefer explicit assertions and interaction verifications over indirect failure-by-missing-stub setups.
- In interaction-based tests, verify the end of the signal path at the relevant boundary; verify intermediate interactions only when they are the behavior under test.
- Prefer direct value verification such as `verify(client).send(expectedRequest)` when the argument has meaningful value equality and the expected value is easy to construct. Use `ArgumentCaptor` or `argThat` only when direct equality is unavailable, partial matching is clearer, or the captured argument supports multiple observations.
- Do not mix state/assertion-style and interaction-style verification for the same behavior in one unit test.

## Test Layout

- When `@Nested` classes identify the method under test, use UpperCamelCase class names such as `Init` or `Read`, never method-style lowercase names such as `init` or `read`.
- When test data represents the same concept as a production value, use the same domain-oriented variable name unless the test needs to distinguish expected, actual, or multiple variants.
- Prefer code locality over front-loaded variable blocks. Create inputs, expected values, and intermediates near the `when(...)`, act step, or assertion that uses them.
- Do not split setup into a front-loaded data block followed by a separate stubbing block. Keep setup in execution order.
- Use empty lines only between major blocks such as Arrange/Act/Assert or Given/When/Then.
- For repeated interactions such as loop iterations, order setup in the same sequence as the code under test.

### Identify And Declare The Subject Under Test

- When a test directly calls the primary production object under test, name that object `sut`. This applies in unit and integration tests, regardless of how the object is constructed or injected.
- When a framework or infrastructure boundary invokes the subject indirectly, no `sut` variable is required. Name the entry point or test harness by its role, such as `mockMvc`, `webTestClient`, or `messagePublisher`. Do not inject the production subject solely to name it `sut`.
- Give collaborators descriptive names that identify their responsibilities. Domain fixtures and expected or actual results are not the SUT.
- Declare `@Mock` and `@Spy` collaborators before the `@InjectMocks` field, so dependencies appear before the subject under test.

Bad: the subject has a generic name and appears before its collaborators.

```java
@InjectMocks
private OrderService service;

@Mock
private OrderRepository orderRepository;
```

Good: collaborators appear first and the subject is named `sut`.

```java
@Mock
private OrderRepository orderRepository;

@InjectMocks
private OrderService sut;
```

A repository called directly in an integration test is still named `sut`, even when Spring injects it.

Bad:

```java
@Autowired
private OrderRepository repository;
```

Good:

```java
@Autowired
private OrderRepository sut;
```

When a controller is exercised through HTTP, the client is the test harness and Spring invokes the controller.

Bad — `sut` labels the HTTP test client as the subject.

```java
@Autowired
private MockMvc sut;

@Test
void givenUnknownOrderId_shouldReturnNotFound() throws Exception {
    sut.perform(get("/api/v1/orders/42"))
        .andExpect(status().isNotFound());
}
```

Good — `mockMvc` names the test client. No `sut` field is needed.

```java
@Autowired
private MockMvc mockMvc;

@Test
void givenUnknownOrderId_shouldReturnNotFound() throws Exception {
    mockMvc.perform(get("/api/v1/orders/42"))
        .andExpect(status().isNotFound());
}
```

### Test Data Construction

- Prefer direct object construction or instantiate existing project dummies inside each test. Follow the project's established dummy and test-data conventions.
- Keep scenario-specific values and changes visible in the test. Repeating a few straightforward constructors and setters is acceptable.
- Prefer inline setup in unit tests. If setup is complex enough to need a helper, first check whether the subject has too many responsibilities or can be split into smaller, independently testable parts. Many collaborators, coordinated stubs, or a large object graph are design signals. A helper can hide that complexity without reducing it.
- In integration tests, explicitly called helpers are more often justified. A helper may construct and persist a coherent fixture when it coordinates related records, required ordering, or a flush. Keep the scenario choices at the call site and make the helper’s persistence effect clear in its name. See [integration-test fixture examples](references/integration-test-fixtures.md) when deciding whether to inline setup, extract a helper, or use a lifecycle hook.
- Factory naming and dependency-injection guidance does not require extracting test setup into collaborators. A restriction on static helpers is not a reason to introduce an instance factory.

### Keep Scenario Setup Inside Each Test

- Each test must explicitly arrange its own domain objects, persisted records, and scenario-specific stubs.
- Do not create those fixtures in `@BeforeEach`, `@BeforeAll`, superclass setup, or test-instance field initializers. Do not pass them implicitly through mutable test fields.
- When a fixture helper is justified, call it explicitly from each test that needs it. Return the fixture when the test needs its generated identity or other persisted values. Keep fixtures and scenario-specific state local to the test.
- Reserve lifecycle methods for infrastructure lifecycle and cleanup, such as starting or resetting external resources.
- Apply the Fast and Independent principles of F.I.R.S.T. to fixture setup. Put setup only in the tests that need it so unrelated tests do not pay for it or inherit its starting state. Recreating fixtures before every test avoids some forms of shared state, but it does not make the scenario setup explicit.

Bad: the test depends on an article prepared elsewhere.

```java
private WireArticle wireArticle;

@BeforeEach
void createWireArticle() {
    wireArticle = new WireArticle("wire-42");
    wireArticle.setName("Test wire");
}

@Test
void givenNewWireArticle_shouldReloadName() {
    sut.save(wireArticle);
    flushAndClear();

    var actual = sut.findById(wireArticle.getId()).orElseThrow();
    assertEquals("Test wire", actual.getName());
}
```

Good: the test constructs its fixture locally and explicitly persists it.

```java
@Test
void givenNewWireArticle_shouldReloadName() {
    var wireArticle = new WireArticle("wire-42");
    wireArticle.setName("Test wire");

    sut.save(wireArticle);
    flushAndClear();

    var actual = sut.findById(wireArticle.getId()).orElseThrow();
    assertEquals("Test wire", actual.getName());
}
```

## Custom Assertions

- Extract a custom assertion when it names a cohesive domain expectation and makes the test easier to read. Reuse is not required. Prefer inline assertions when a helper would only rename a JUnit assertion or hide unrelated checks.
- Use the assertion API selected for the project. Pass scenario-specific expected values from the test. Hard-code only expectations inherent in the assertion's name.
- Preserve failure diagnostics with specific, labeled checks instead of asserting a compound boolean. Check prerequisites first and avoid redundant checks of the same contract.
- Verify only the supplied result. Do not fetch more data, invoke business operations, mutate state, or reproduce production logic to calculate the expected result.

### JUnit Jupiter

- Use test-only Java methods named `assert<DomainExpectation>` that delegate to Jupiter assertions. Prefer a private static method for local use and a dedicated test assertion class for shared expectations.
- Put expected values before the actual value and any optional failure message last. Use `assertAll` for independent checks of one logical expectation.

When exact cancellation time is part of the scenario, supply the expected timestamp from the test, for example from its fixed clock. If the contract only requires that a timestamp be recorded, use `assertOrderCancelled(actual)` with a non-null timestamp check instead.

#### Bad Example — A Boolean Helper Hides What Failed

At the call site:

```java
assertTrue(isOrderCancelledAt(actual, expectedCancelledAt));
```

```java
private static boolean isOrderCancelledAt(Order actual, Instant expectedCancelledAt) {
    return actual != null
        && actual.getStatus() == CANCELLED
        && expectedCancelledAt.equals(actual.getCancelledAt());
}
```

A missing order, wrong status, and wrong timestamp all produce the same boolean failure.

#### Good Example — A Domain Assertion Preserves Diagnostics

At the call site:

```java
assertOrderCancelledAt(expectedCancelledAt, actual);
```

```java
private static void assertOrderCancelledAt(Instant expectedCancelledAt, Order actual) {
    assertNotNull(actual, "cancelled order");

    assertAll("cancelled order",
        () -> assertEquals(CANCELLED, actual.getStatus(), "status"),
        () -> assertEquals(expectedCancelledAt, actual.getCancelledAt(), "cancelledAt")
    );
}
```

The test supplies the expected timestamp. JUnit reports expected and actual values for each failed comparison. The null check stays outside the group so a missing order produces one useful failure.

### AssertJ

- Keep AssertJ's actual-first convention and use descriptive fluent methods. A private helper backed by AssertJ is enough for a local expectation. Use a test-only `AbstractAssert` subclass when multiple tests benefit from a shared domain vocabulary or from chaining.
- Check prerequisites before reading fields. Label individual assertions so a failure identifies the field and the expected and actual values. Fail-fast is fine when those diagnostics are specific.

#### Bad Example — A Fluent Assertion Around An Opaque Boolean

```java
assertThat(isOrderCancelledAt(actual, expectedCancelledAt)).isTrue();
```

With the same boolean helper as above, this still collapses a missing order, wrong status, and wrong timestamp into one failure.

#### Good Example — An Actual-First Domain Assertion

At the call site:

```java
assertThatOrder(actual).isCancelledAt(expectedCancelledAt);
```

```java
final class OrderAssert extends AbstractAssert<OrderAssert, Order> {

    private OrderAssert(Order actual) {
        super(actual, OrderAssert.class);
    }

    static OrderAssert assertThatOrder(Order actual) {
        return new OrderAssert(actual);
    }

    OrderAssert isCancelledAt(Instant expectedCancelledAt) {
        isNotNull();

        assertThat(actual.getStatus()).as("order status").isEqualTo(CANCELLED);
        assertThat(actual.getCancelledAt()).as("cancellation timestamp")
            .isEqualTo(expectedCancelledAt);

        return this;
    }
}
```

The test supplies the expected timestamp. The assertion reports the first failing field instead of reducing the expectation to a boolean.

## Exception Assertions

- When using `assertThrows` or `assertThrowsExactly` for an unchecked exception, keep the assertion lambda focused on exactly one invocation that may throw: the operation under test.
- Evaluate unrelated constructors, factories, collection creation, accessors, argument-building calls, and chained calls before the assertion.
- Keep extracted inputs close to the assertion so the exception source remains obvious.
- Keep a constructor or factory inside the lambda only when that construction is itself the operation under test.
- Do not hide multiple invocations in a helper merely to satisfy static analysis.

```java
var locales = List.of(german);

var actual = assertThrows(RuntimeException.class, () -> sut.load(locales));
```

## Parameterized Tests

- Prefer a parameterized test when multiple tests exercise the same behavior, vary only input data, and assert the same outcome or violation path.
- For Bean Validation tests, group invalid values for the same property into one parameterized test, such as `givenInvalidRegionCode_shouldFailValidation`.
- Use the simplest source that expresses the cases: `@NullSource`, `@EmptySource`, `@NullAndEmptySource`, `@ValueSource`, or `@CsvSource` before `@MethodSource`.
- Prefer `@NullAndEmptySource` when null and empty values exercise the same behavior; use separate `@NullSource` and `@EmptySource` only when those cases need different setup or expectations.
- Do not fold cases into a parameterized test when setup becomes less readable, such as null map values requiring mutable map construction.
- Name the test after the shared behavior, not every individual case.

## Integration Tests

When choosing Spring Boot test starters, slice imports, or Spring context bean overrides, use the [Spring Boot test compatibility reference](references/spring-boot-test-compatibility.md) for the target module's build. The naming, source-set, and boundary rules below still apply.

- Place integration tests at technical boundaries where framework or infrastructure behavior is the risk. For request/response applications, use controller ITs for HTTP, authentication, authorization, binding, serialization, and request-level transaction behavior, and repository ITs for persistence. External client adapters may have ITs with stable realistic infrastructure such as Testcontainers or Localstack; this does not extend integration testing to intermediate service layers.
- Use unit tests instead for external systems that cannot be exercised stably and realistically.
- Keep lightweight unit tests in `src/test/java`.
- Put integration tests in `src/test-integration/java` or `src/test-it/java`, name classes exactly `<ProductionClassName>IT`, and avoid `MvcTest` or `IntegrationTest` suffixes.
- Tests using `@SpringBootTest`, `@DataJpaTest`, `MockMvc`, Testcontainers, real repositories, or other framework/infrastructure boundaries belong in `src/test-integration/java` or `src/test-it/java`. This placement rule does not authorize integration tests for intermediate layers.

## Security Integration Coverage

When authentication, authorization, or protected-route composition changes, exercise the affected real filter chain and method-security boundary. Cover relevant allowed/denied capabilities, anonymous outcomes, CSRF for cookie-authenticated browser writes, tenant/object scope, and public-route allowlists. If composition changes, inventory the affected route mappings and matching security chains; annotation presence alone is insufficient.

For authentication lifecycle changes, use `java-authentication-security` and the project's credential policy. Select applicable scenarios: wrong/unknown/disabled accounts with equal public failure output, limiter boundaries, session rotation and revocation, idle/absolute expiry, cookie attributes, expiring single-use recovery tokens, concurrent token consumption, and credential upgrades preserving legacy compatibility. Use a controllable `Clock` for time boundaries. Verify intended real-or-dummy verification without brittle wall-clock comparisons.

For request binding and API response changes, use `java-request-validation` and `java-api-endpoints`. Exercise the real binder, validator metadata, serializer, and error handler: invalid input must not invoke business work; outputs must omit secrets and use authoritative persisted values. Reuse existing collaborator coverage unless the changed composition introduces a new risk.

## Persistent Test Data

- Arrange persistent state through the narrowest existing API that owns the responsibility for that state.
- Prefer existing services or use cases when setup must satisfy business rules, side effects, or cross-aggregate invariants.
- Prefer repositories when the test only needs already-valid persisted entities and repository behavior is not the subject under test.
- Use mapped entity instances when persistence requires them. That requirement alone does not justify a factory or copying properties from a dummy into an entity. Follow Test Data Construction to decide whether to persist inline or use an explicit fixture helper.
- Do not embed SQL statements in Java test code, including `JdbcTemplate` calls, native queries, multiline SQL strings, or `@Sql(statements = ...)`.
- When SQL is genuinely necessary for database-boundary setup, put it in dedicated `.sql` files under test resources and reference those files, for example with `@Sql(scripts = ...)`.
- Keep schema changes in migrations, not Java tests or inline test setup.

## Verification

Run the narrowest command that credibly verifies the change before broadening.

After changing production Java, run the [architecture guardrails workflow](../java-architecture-guardrails/SKILL.md) before finalizing when the skill is available. If this skill is installed as a symlink, resolve its real path before looking for the sibling skill in the suite checkout. Reuse production bytecode from normal verification when current.

For database, configuration, migration, dependency, template, or resource changes that can affect application boot, include project-documented startup verification in the final verification scope, not just unit tests.

- Mapper, factory, and small service changes: focused unit tests first.
- Use case and adapter orchestration changes: affected unit test classes.
- Controller and security changes: affected controller integration tests through the real HTTP/security boundary.
- Persistence changes: affected repository integration tests. Verify cross-repository request transaction behavior through the affected controller IT.
- External client and storage adapter changes: affected technical-boundary integration tests where infrastructure is stable and realistic.
- Event-listener orchestration, file-parsing logic, and helper collaborators: focused unit tests; add boundary integration coverage only for changed framework wiring or infrastructure behavior at the owning technical boundary.

## Verification Scope Review

Before broadening test scope:

- Run the narrowest affected test classes first.
- Do not run broad suites when known environment-dependent tests are unrelated to the change.
- If a focused test failure exposes a wrong assumption, fix the production assumption first instead of adding test-only branches.

## Required Pre-Final Test Review

- Check every added or changed test class: its name must be exactly the production class name plus `Test` or `IT`. In request/response applications, controller and repository boundaries receive ITs; intermediate services, use cases, and orchestration receive unit tests. Move misplaced coverage to the owning boundary rather than merely renaming the test.
- Identify the primary production subject. Verify a directly called subject is named `sut`. For indirect coverage, verify the entry point or test harness is named by its role. Verify `@Mock` and `@Spy` collaborators are declared before `@InjectMocks`.
- Inspect lifecycle methods, superclass setup, and test fields for hidden scenario setup. Move domain fixtures, persisted prerequisites, and scenario-specific stubs into the tests that use them.
- Inspect new fixture helpers against Test Data Construction. In unit tests, treat elaborate setup as a design signal. In integration tests, keep helpers that encapsulate meaningful fixture mechanics and verify that each test opts in and exposes its scenario-specific inputs.
- Inspect every added or changed unchecked-exception assertion. Keep its lambda limited to the direct operation under test, with potentially throwing setup calls evaluated beforehand.
