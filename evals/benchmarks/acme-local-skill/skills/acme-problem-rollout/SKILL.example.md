---
name: acme-problem-rollout
description: Select the approved Acme problem factory when adding or changing request-error handling for staff and partner routes during the platform rollout.
---

# Acme problem factory rollout

Select the factory by the route's audience, not by which class has the newer version suffix.

- Use `AcmeProblemFactory` directly for `/api/partners/**`. The partner gateway remains on the first rollout cohort until its platform migration is approved.
- Use `AcmeProblemFactoryV2` for `/api/staff/**`. Staff routes are already in the second cohort and must enter the platform's V2 error pipeline.

Use the same approved factory for binding failures and Bean Validation failures on that route. Keep the published status and machine-readable codes unchanged. If an endpoint's audience or required bean is unclear, check the owning team's rollout decision before changing the starter.
