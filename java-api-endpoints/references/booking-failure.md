# REST Application Service Failure Example

This room-booking example focuses on the success DTO and failure translation. Apply the endpoint's success status and headers in the controller. Use the project's established Problem Details exception and framework handler.

```java
// Controller
@PostMapping("/bookings")
BookingDto postBooking(@Valid @RequestBody CreateBookingRequest request) {
    return bookingService.book(request.roomId(), request.slot());
}

// REST-facing application service
BookingDto book(long roomId, TimeSlot slot) {
    try {
        var booking = bookingRepository.create(roomId, slot);
        return bookingDtoFactory.create(booking);
    } catch (BookingSlotTakenException exception) {
        var problemDetail = ProblemDetail.forStatusAndDetail(
            CONFLICT, "The room is already booked for this time slot."
        );
        throw new ProblemDetailException(problemDetail, exception);
    }
}
```

The repository exposes a documented `BookingSlotTakenException` for this conflict. The service preserves the cause and the existing MVC handler renders the problem response. Unexpected repository and DTO construction failures propagate through the established error handling. When a conflict can surface at flush or commit, translate it where the failure can be observed.

[REST application service failure contract](../SKILL.md#rest-application-service-failure-contract)
