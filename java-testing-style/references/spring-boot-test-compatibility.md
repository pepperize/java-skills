# Spring Boot Test Compatibility

Check the target module's effective Boot and Spring Framework versions and test dependencies before using a slice or overriding a bean. Inspect the resolved test classpath when versions are inherited or overridden. Use the table for standard Boot-managed builds and confirm version-sensitive choices against the API docs for the resolved versions.

| Target | `@WebMvcTest` package | `@DataJpaTest` package | Test starter when missing |
| --- | --- | --- | --- |
| Boot 3 | `org.springframework.boot.test.autoconfigure.web.servlet` | `org.springframework.boot.test.autoconfigure.orm.jpa` | `spring-boot-starter-test` as the base |
| Boot 4 | `org.springframework.boot.webmvc.test.autoconfigure` | `org.springframework.boot.data.jpa.test.autoconfigure` | `spring-boot-starter-webmvc-test` for MVC or `spring-boot-starter-data-jpa-test` for JPA. These bring `spring-boot-starter-test` transitively. |

Reuse existing test support when it covers the slice. Add only missing dependencies in the project's configured test scope and use its managed versions. On Boot 4, use `spring-boot-starter-security-test` when Spring Security test support is needed and missing.

## Spring Context Bean Overrides

- **Boot 3.0–3.3, standard managed stack.** Use `@MockBean` or `@SpyBean` from `org.springframework.boot.test.mock.mockito` when the test needs a Spring context bean override.
- **Boot 3.4+ and Boot 4, standard managed stack.** Prefer `@MockitoBean` or `@MockitoSpyBean` from `org.springframework.test.context.bean.override.mockito` for new test code. Boot deprecated its annotations in 3.4 and removed them in 4.0. Use the Framework annotations on the test class or its fields where supported by the resolved Framework version, not in `@Configuration` classes. Leave unrelated legacy tests alone.

These are Spring context overrides. Keep ordinary Mockito `@Mock` and `@Spy` in plain unit tests.

Sources: [Boot 3.5 testing](https://docs.spring.io/spring-boot/3.5/reference/testing/index.html), [Boot 4 migration guide](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide), and [Spring Framework bean overrides](https://docs.spring.io/spring-framework/reference/testing/annotations/integration-spring/annotation-mockitobean.html).
