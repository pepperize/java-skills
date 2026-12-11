# Validation of Resolved Arguments

These Spring MVC examples assume a configured Jakarta Validation provider and existing MVC validation advice. A direct parameter constraint invokes method validation. An input DTO can carry field constraints and class-level constraints, with `@Valid` triggering validation at the binding boundary.

## A computed limit on a Spring Data Pageable

An orders endpoint accepts Spring Data's usual pagination normalization. Its persistence adapter also requires the effective offset to be below `Integer.MAX_VALUE`.

Good. Keep the resolved `Pageable` and declare the constraint on it. Spring calculates the effective page and size before the validator reads the offset.

```java
@GetMapping("/orders")
public OrderPage listOrders(@MaxPageOffset Pageable pageable) {
    return orderService.list(pageable);
}
```

Declare `@MaxPageOffset` as a runtime parameter constraint with Jakarta's `@Constraint`. Its `ConstraintValidator<MaxPageOffset, Pageable>` checks the effective offset on paged values. Keep the validator side-effect-free and let the existing MVC advice render validation failures.

Bad. The controller body checks the same input rule and constructs the HTTP error itself.

```java
@GetMapping("/orders")
public OrderPage listOrders(Pageable pageable) {
    if (pageable.getOffset() >= Integer.MAX_VALUE) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page offset is out of range");
    }
    return orderService.list(pageable);
}
```

## A cross-field rule on an input DTO

An event search accepts an optional start and end. When both are present, the end must be at or after the start. Only this endpoint uses that rule.

Good. Declare the input-only relationship on the DTO and let MVC validate it during binding.

```java
@ChronologicalDateRange
public record EventSearchRequest(LocalDate start, LocalDate end) {}

@GetMapping("/events")
public List<EventDto> findEvents(@Valid @ModelAttribute EventSearchRequest request) {
    return eventService.find(request);
}
```

The class-level validator compares the two dates when both are present. Presence constraints, if required by the endpoint, are separate. A rule that depends on stored event state belongs with the application or domain operation that reads that state.

Bad. Binding succeeds and the controller body performs the input-only check itself, even though Bean Validation can express it.

```java
@GetMapping("/events")
public List<EventDto> findEvents(@ModelAttribute EventSearchRequest request) {
    if (request.start() != null && request.end() != null && request.end().isBefore(request.start())) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End precedes start");
    }
    return eventService.find(request);
}
```

For both patterns, exercise the real MVC binding and error advice. Verify that accepted inputs reach the service and that an invalid argument produces the established validation response without invoking the service.
