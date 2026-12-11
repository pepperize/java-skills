# Integration-test fixture examples

These HTTP integration-test excerpts assume test-scoped database cleanup. The fixture helper `persistOrderWithLineItem(status)` creates an order and its required line item, persists both, and returns the saved order.

## Bad integration test — scenario fixtures in a lifecycle hook

```java
private Order shippedOrder;

@BeforeEach
void setUp() {
    shippedOrder = persistOrderWithLineItem(OrderStatus.SHIPPED);
}

@Test
void givenShippedOrder_shouldIncludeItInSearchResults() {
    assertEquals(List.of(shippedOrder.getId()), searchOrderIds("SHIPPED"));
}

@Test
void givenInvalidStatus_shouldRejectRequest() throws Exception {
    mockMvc.perform(get("/orders").param("status", "UNKNOWN"))
        .andExpect(status().isBadRequest());
}
```

The invalid-status test pays for database writes it does not need. The search test depends on a fixture set elsewhere. Changing the hook changes both tests' starting state.

## Good integration test — each test chooses its fixtures

```java
@Test
void givenShippedAndPendingOrders_shouldReturnOnlyShippedOrder() {
    var shippedOrder = persistOrderWithLineItem(OrderStatus.SHIPPED);
    persistOrderWithLineItem(OrderStatus.PENDING);

    assertEquals(List.of(shippedOrder.getId()), searchOrderIds("SHIPPED"));
}

@Test
void givenInvalidStatus_shouldRejectRequest() throws Exception {
    mockMvc.perform(get("/orders").param("status", "UNKNOWN"))
        .andExpect(status().isBadRequest());
}
```

The helper owns how an order becomes a valid persisted fixture. The test owns which orders exist and why one matches the filter. The invalid-status test needs no fixture writes.
