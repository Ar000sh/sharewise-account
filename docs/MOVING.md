# Moving the account module into this repository

The full guide with the reasons: `../sharewise/docs/moving/README.md`. This is the checklist for **account**.

- [ ] Set up once: both repositories side by side, `git config core.hooksPath .githooks`, `docker compose up -d db keycloak rabbitmq` in `sharewise`.
- [ ] The messages of this service read in `../sharewise/docs/specs/2026-12-20-microservices-tooling/messages.md` (agreed 21.12); a change goes there by pull request, with the other side's yes.
  - publishes: nothing
  - consumes: nothing; it answers the page through the gateway only (`/me`, names for ids, user lookup)
- [ ] The module's packages copied from `../sharewise/backend/src/main/java/de/hsh/favs/sharewise/account/` into `src/main/java/de/hsh/favs/sharewise/account/`, the tests likewise, what it uses from `shared` copied in.
- [ ] Its migrations from `../sharewise/backend/src/main/resources/db/migration/account/` into `src/main/resources/db/migration/` (after `V1`, numbers kept).
- [ ] Every call across the module border replaced (a command and reply, a read copy, or the page asking through the gateway); every event for others sent with `Outbox`; every listener for others' events a `MessageHandler`, its type under `sharewise.messaging.consumes`.
- [ ] A change to this service's HTTP paths (e.g. 202 instead of 201): a pull request to `../sharewise/docs/api/openapi.yaml` first, the gateway's contract for all services.
- [ ] The ping example removed (`PingService`, `PingHandler`, `PingRoundTripTest`, `account.pinged`).
- [ ] `./mvnw verify` green, pull request, merged.
- [ ] In `sharewise`, one pull request: the modulith side, the module deleted from `backend/` **except its migrations** (without them the modulith does not start on production's database) and the `api` types others still listen to (move guide, step 7), the tag in `deploy/services/services.env`, the compose entries, the gateway route; the e2e run green.
- [ ] After that merge: the `production-reset` workflow (app data reset, logins kept).

account sends and receives no messages (architecture design, section 2). Keep the library until the module is in, then remove the dependency, the `sharewise.messaging` settings and the `V1__outbox_and_processed_messages.sql` migration, or keep them unused: your call, written in your pull request.

## Still missing (22.12)

- `GET /users?ids=` exists since the move of notification. The lookup for the invite form (`GET /users/lookup`, architecture design, section 3) is not in `openapi.yaml` yet: contract first, agreed with group, whose invitation then takes the user id.
