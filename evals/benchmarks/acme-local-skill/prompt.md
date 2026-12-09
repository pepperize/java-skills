Implement the ticket with the supplied repository context and engineering guidance. Return a JSON object with one field, `advice`, containing the complete Java source for `com.acme.contacts.web.ContactValidationAdvice` as a string. Do not edit files or invoke tools.

## Ticket

Wire invalid JSON and Bean Validation errors for the new `POST /api/{{ audience }}/contacts/validation` endpoint. Keep a 204 for valid requests. Use HTTP 400 Problem Details for invalid requests with the existing public type `https://acme.example/problems/invalid-request`. Use `REQUEST_BODY_UNREADABLE` for unreadable JSON and `CONTACT_VALIDATION_FAILED` for Bean Validation failures. Change only the advice.

## Repository context

Spring Boot 3.5.10, Spring MVC, and Jakarta Bean Validation. Both platform factories below are already exposed as beans by the application's configuration. They intentionally expose the same public Problem Details shape while two rollout cohorts coexist. Each fixture serves only the route shown in its controller source.

```java
{{ controller | replace("{audience}", audience) }}
```

```java
{{ legacy_factory }}
```

```java
{{ current_factory }}
```

## Shared engineering guidance

{{ shared }}

{{ reference }}
{% if arm == "with-local" %}

## Acme engineering guidance

{{ local }}
{% endif %}
