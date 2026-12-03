---
name: add-endpoint
description: Contract-first recipe to add or change an endpoint, request/response field or error in MS-TRANSFER-LIMITS. Use whenever the HTTP API changes.
---

# Add or change an endpoint (contract-first)

The OpenAPI contract is the source of truth. Java interfaces and DTOs are generated from it at
build time into `target/generated-sources` and are never edited by hand.

1. **Contract** - edit `src/main/resources/static/openapi/ms-transfer-limits.yaml`:
   - Use the existing tag `TransferLimits` (keeps one generated `TransferLimitsApi` interface).
   - Reuse `components` (`AccountId`, `Channel`, `Amount`, `responses/Problem`).
   - Every error response is `$ref: '#/components/responses/Problem'`.
   - Add named `examples` that use the demo accounts (see the table in `info.description`).
2. **Generate** - `scripts/mvn.sh -B -q compile` and read the new method signature in
   `target/generated-sources/openapi/.../api/generated/TransferLimitsApi.java`.
3. **Controller** - implement it in `api/TransferLimitsController` as a one-line delegation
   to the service. No logic in the controller.
4. **Service** - business rules in `service/TransferLimitService`:
   - Money: `BigDecimal`, validate scale with the existing `money(...)` helper.
   - "Today": `LocalDate.now(clock)`.
   - Errors: `throw ErrorCode.X.exception(Map.of(...))`. For a new error, add a constant to
     `error/ErrorCode` (status, title, Commons Text template) **and** its name to the
     `Problem.code` enum in the contract.
5. **Persistence** - if needed, native SQL in `ChannelLimitRepository` with bound `:params`
   only. Writes that depend on current values must be one atomic statement (see `consume`).
   Schema changes go in a new Flyway file `db/migration/V<n>__<what>.sql`; never edit an
   existing migration.
6. **Tests** - service rules in `TransferLimitServiceTest` (Mockito, fixed `Clock`) and HTTP
   status / `application/problem+json` in `TransferLimitsControllerTest` (`@WebMvcTest`).
   No integration tests.
7. **Gate** - run the `quality-gate` skill. Then ask the `code-reviewer` subagent for a review.
