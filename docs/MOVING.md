# Moving the account module into this repository

The full guide with the reasons: `../sharewise/docs/moving/README.md`. This is the checklist for **account**.

- [x] Set up once: both repositories side by side, `git config core.hooksPath .githooks`, `docker compose up -d db keycloak` in `sharewise` (account needs no RabbitMQ).
- [x] The messages of this service read in `../sharewise/docs/specs/2026-12-20-microservices-tooling/messages.md` (agreed 21.12); a change goes there by pull request, with the other side's yes.
  - publishes: nothing
  - consumes: nothing; it answers the page through the gateway only (`/me`, names for ids, user lookup)
- [x] The module's packages copied from `../sharewise/backend/src/main/java/de/hsh/favs/sharewise/account/` into `src/main/java/de/hsh/favs/sharewise/account/`, the tests likewise, what it uses from `shared` copied in.
- [x] Clean baseline migration `V101__accounts.sql` created in `src/main/resources/db/migration/` (instead of copying modulith `V101`–`V106`, because `V105` references `event_publication` and other modules' tables).
- [x] Cross-module boundaries cleaned up: no `UserProfiles` port, no `isActive()` check (blocking belongs to Keycloak), `JwtCallerConverter` does not touch the database (only `GET /me` creates accounts), and `ProblemAdvice` handles `DomainException` and `MissingServletRequestParameterException`.
- [x] HTTP contract change (`GET /users/lookup?q=`): merged in `../sharewise/docs/api/openapi.yaml` (PR #41 and PR #42), returning `UserSummary` (never `email`) or `404 ACCOUNT_NOT_FOUND`.
- [x] The ping example and unused messaging/RabbitMQ infrastructure removed (`PingService`, `PingHandler`, `PingRoundTripTest`, `account.pinged`, `sharewise-messaging`, `V1__outbox_and_processed_messages.sql`).
- [x] `./mvnw verify` green (86/86 passed locally 22.12), pull request #3 merged (`6bbc4f4`).
- [x] In `sharewise`, pull request #42 merged (`efc2f36`, 23.12): modulith decoupled (root `SecurityConfig` + slim `JwtCallerConverter`), `account/` deleted from `backend/` **except its migrations** (`V101`–`V106`), `ACCOUNT_TAG` in `deploy/services/services.env`, compose entries, gateway route (`ACCOUNT_URL`), e2e run green.
- [x] Move design and plan recorded in `../sharewise/docs/specs/2026-12-23-move-account/`.
- [ ] After deploy: run the `production-reset` workflow on `sharewise` `main` (app data reset, logins kept).

`account` sends and receives no messages (architecture design, section 2), so it runs without RabbitMQ and `sharewise-messaging`. Any signed-in user can perform an exact username/email lookup via `GET /users/lookup?q=` (same accepted trade-off as `GET /users?ids=`).
