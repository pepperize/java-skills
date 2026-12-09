# Report refresh endpoint

The existing report controller is mapped to `/api/v1/reports`, and its endpoints already use `@PathVariable @Positive Long id`.

```java
@PreAuthorize("hasAuthority('REPORT_REFRESH')")
@PostMapping("/{id}/refresh")
@ApiResponse(responseCode = "409", description = "The report is locked")
public ReportRefreshResult refreshReport(@PathVariable @Positive Long id) {
    return reportRefreshRestService.refresh(id);
}
```

- **Binding.** Reuse the neighboring endpoints' binding. Add custom binding only when an explicit API or compatibility requirement calls for behavior the standard binding cannot provide.
- **Failures.** At an endpoint-only milestone, mock the REST service in MVC tests and verify that invalid requests never invoke it. When refresh is implemented, translate the documented `ReportLockedException` into a 409 `ProblemDetailException` in the REST-facing service, preserving the cause. Let unexpected failures propagate.
- **OpenAPI.** Document why this operation can return 409. Reuse shared OpenAPI definitions for standard responses where available, and declare any additional responses required by the endpoint contract.
