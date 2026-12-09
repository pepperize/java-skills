# One platform rule, from agent guidance to CI

Acme's Contacts service uses its platform team's `AcmeProblemFactory` for request errors. The shared [request-validation skill](../../java-request-validation/SKILL.md) already says to reuse existing error handling. The service's [AGENTS.md](AGENTS.md) names the factory and tells the agent what to do if another module's starter version does not provide it. No fork of the public skill is needed.

The [factory](src/main/java/com/acme/platform/web/AcmeProblemFactory.java) stands in for a private starter. It is included as source so the example builds without private dependencies. The service wires that factory in its application configuration.

## HTTP contract

`POST /api/contacts/validation` accepts a JSON contact with a non-blank `displayName`. It only validates the payload and does not create a contact.

| Input | Response |
| --- | --- |
| Valid contact | `204 No Content` |
| Missing or blank display name | `400 application/problem+json`, code `CONTACT_VALIDATION_FAILED` |
| Unreadable JSON body | `400 application/problem+json`, code `REQUEST_BODY_UNREADABLE` |

Both error responses use the problem type `https://acme.example/problems/invalid-request`. Clients can branch on `code` without parsing error messages.

## See what the checks prove

From this directory, run `mvn verify` with JDK 21.

- The [ArchUnit check](src/test/java/com/acme/contacts/web/ProblemDetailFactoryPolicyTest.java) rejects direct calls to the specified Spring factory methods from service web code. It checks production classes and exercises the same rule against deliberate bypasses in test code. It does not ban use of the `ProblemDetail` type or check the shape of the response.
- The [MVC test](src/test-integration/java/com/acme/contacts/web/ContactValidationControllerIT.java) starts the application context and checks binding, Bean Validation, the real error advice and factory, and the serialized HTTP response.

To try the instructions with an agent, open this directory and ask it to add a maximum length for `displayName` while keeping the published 400 contract. A compatible change uses Bean Validation and the existing error path, extends the MVC coverage, and leaves the platform factory and public skill unchanged.
