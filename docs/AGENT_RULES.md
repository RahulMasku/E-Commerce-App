# Project rules for every task in this repo

Source of truth: `docs/requirements/admin-customer-spec.md`. Before each stage, read the spec sections it names.

## Scope
- Extend the existing application. Never rebuild from scratch, never change the tech stack, never replace working features.
- Follow existing conventions: folder/package structure, naming, migration tool, auth mechanism, API response format, error format, Docker setup.
- Work on ONE stage at a time. Do not start the next stage until I ask.

## Data and security
- No business data hardcoded in the frontend: products, categories, locations, prices, stock, statuses, counts. Everything comes from APIs.
- Every admin endpoint is protected on the BACKEND by a role check, deny by default. Frontend guards are only for UX.
- Stock status is calculated only in the backend, in one shared service. Nothing else decides availability.
- Use DTOs for every response. Never return password hashes, tokens, reset codes or internal-only fields.
- Every customer request for profile, address, cart or order data must pass an ownership check.
- Money is a decimal type, never a float.
- Schema changes only through new migrations. Never edit an applied migration. Never rely on ORM auto-sync to change the schema.

## Quality gate after EVERY stage (do all of these before you report)
1. Lint and type-check.
2. Run the full backend and frontend test suites. Don't skip, delete or weaken failing tests; fix the cause.
3. Rebuild and start the affected Docker services; run the migrations.
4. Call the new or changed APIs (curl or tests) and show the results for the success, 401, 403 and validation cases.
5. Open the affected pages in the browser as CUSTOMER and as ADMIN, in dark and light theme, at desktop and mobile widths, and capture screenshots.
6. Confirm the existing features still work.
7. Update `docs/IMPLEMENTATION_LOG.md` with: stage, files created, files modified, migrations, endpoints, routes, tests, commands run, decisions made, known issues.
8. End with a short report: what changed, test results, anything I need to check.

## Decisions
- When something is ambiguous, pick the option that fits the existing architecture, write it in the log under Decisions, and continue.
- Ask me first only if a change could delete data, break existing functionality, or needs a new paid service or dependency.

## UI
- Every screen follows `docs/DESIGN_SYSTEM.md` (created in Prompt 2): design tokens and shared components only, no one-off colors or inline styles.
- Every data view has loading (skeleton), empty, and error-with-retry states.
