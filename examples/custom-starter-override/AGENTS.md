# Acme Contacts Service

For changes to HTTP binding, validation, or error responses, apply [java-request-validation](../../java-request-validation/SKILL.md) with the Acme rule below.

- Use the existing `com.acme.platform.web.AcmeProblemFactory` bean to build validation errors. Service web code under `com.acme.contacts.web` must not call Spring’s `ProblemDetail.forStatus` or `ProblemDetail.forStatusAndDetail` directly.
- Check that the target module provides the factory and the operation you need. If either is missing, flag the starter compatibility gap and ask which platform version or existing error path to target. Preserve the published response rather than working around the gap.
- Keep the [published HTTP contract](README.md#http-contract). Run `mvn verify` from this example directory to check the factory boundary and the serialized response.
