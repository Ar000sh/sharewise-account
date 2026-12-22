# Moving the account module into this repository

The full guide with the reasons: `../sharewise/docs/moving/README.md`. This is the checklist for **account**.

- [x] Set up once: both repositories side by side, `git config core.hooksPath .githooks`, `docker compose up -d db keycloak` in `sharewise` (account needs no RabbitMQ).
- [x] The messages of this service read in `../sharewise/docs/specs/2026-12-20-microservices-tooling/messages.md` (agreed 21.12); a change goes there by pull request, with the other side's yes.
  - publishes: nothing
  - consumes: nothing; it answers the page through the gateway only (`/me`, names for ids, user lookup)
- [x] The module's packages copied from `../sharewise/backend/src/main/java/de/hsh/favs/sharewise/account/` into `src/main/java/de/hsh/favs/sharewise/account/`, the tests likewise, what it uses from `shared` copied in.
- [x] Clean baseline migration `V101__accounts.sql` created in `src/main/resources/db/migration/` (instead of copying modulith `V101`–`V106`, because `V105` references `event_publication` and other modules' tables).
- [x] Cross-module boundaries cleaned up: no `UserProfiles` port, no `isActive()` check (blocking belongs to Keycloak), `JwtCallerConverter` does not touch the database (only `GET /me` creates accounts), and `ProblemAdvice` handles `DomainException` and `MissingServletRequestParameterException`.
- [x] A change to this service's HTTP paths (`GET /users/lookup`): drafted in `../sharewise/docs/api/openapi.yaml` on branch `feature/account-lookup-contract` (pending review/merge with group).
- [x] The ping example and unused messaging/RabbitMQ infrastructure removed (`PingService`, `PingHandler`, `PingRoundTripTest`, `account.pinged`, `sharewise-messaging`, `V1__outbox_and_processed_messages.sql`).
- [ ] `./mvnw verify` green (86/86 passed locally 22.12), pull request, merged.
- [ ] In `sharewise`, one pull request: the modulith side, the module deleted from `backend/` **except its migrations** (without them the modulith does not start on production's database) and keeping a root `SecurityConfig` + slim `JwtCallerConverter` for the remaining modulith, the tag in `deploy/services/services.env`, the compose entries, the gateway route; the e2e run green.
- [ ] After that merge: the `production-reset` workflow (app data reset, logins kept).

account sends and receives no messages (architecture design, section 2). The messaging library dependency, `sharewise.messaging` / `spring.rabbitmq` settings, `V1__outbox_and_processed_messages.sql`, and RabbitMQ test dependency were removed so account stays independent of RabbitMQ and uses less memory.

## Still missing (22.12)

- `GET /users?ids=` exists since the move of notification. The lookup for the invite form (`GET /users/lookup?q=`) is implemented here, returning `UserSummary` (never `email`) or `404 ACCOUNT_NOT_FOUND`, and drafted in `../sharewise/docs/api/openapi.yaml` on branch `feature/account-lookup-contract` (pending review/merge, agreed with group, whose invitation then takes the user id).
- In `sharewise`, `group` and `settlement` still call `UserProfiles` and `CurrentUser` directly in the modulith; the frontend and modulith must be decoupled (display names via `useUserNames`, invite form via `GET /users/lookup` → `userId`, root `SecurityConfig` in `de.hsh.favs.sharewise`) before `backend/.../account/` can be deleted.
- Note on `GET /users/lookup`: unlike the old `GroupService.inviteMember`, `account` does not know groups, so any signed-in user can perform an exact username/email lookup (same accepted trade-off as `GET /users?ids=`).
