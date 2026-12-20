# sharewise-account (the account service)

The **account** service of ShareWise. It is one of five services the modulith in `Ar000sh/sharewise` is split into (FAVS, Hochschule Hannover, WS 26/27). This repository is cloned **next to** `sharewise`: everything shared is read from `../sharewise/`, never copied here.

## What this service is

| | |
|---|---|
| Owns | Account, display name, username |
| Publishes | nothing |
| Consumes | nothing; it answers the page through the gateway only (`/me`, names for ids, user lookup) |
| Port | 8081 (fixed: local, CI, production) |
| Database | `sharewise_account`, its own; no other service reads it |

account sends and receives no messages (architecture design, section 2). Keep the library until the module is in, then remove the dependency, the `sharewise.messaging` settings and the `V1__outbox_and_processed_messages.sql` migration, or keep them unused: your call, written in your pull request.

## Read first
1. `../sharewise/docs/moving/README.md`: how a module moves into its service, the rules, the traps. This repository's checklist: `docs/MOVING.md`.
2. `../sharewise/docs/specs/2026-12-06-microservices-architecture/design.md`: the target (sections 2 to 6 for this service).
3. `../sharewise/docs/specs/2026-12-20-microservices-tooling/messages.md`: the messages and their fields. A change there is a pull request in `sharewise`, agreed with the other side first.

## Sources of truth, in this order (as in `sharewise`)
1. The domain diagram `../sharewise/docs/domain/ShareWise_Domain_Model.drawio` decides the names.
2. This service's `openapi.yaml` (once the module is in) decides its HTTP interface; it changes first, in its own commit.
3. `../sharewise/docs/conventions/` decides everything else (layers, naming, tests, code style). There is no copy here; a rule changes there.
4. Business rules R1 to R18, L1 to L6: `../sharewise/docs/domain/ShareWise_Requirements.md`. Code and Javadoc cite them: `(R4)`.

## How we work
- **Explain the why** and say what comes from the lecture slides and what is our choice (the project is presented and defended).
- **Messages only through the library** (`messaging/` in `sharewise`): send with `Outbox` inside the transaction of the data, receive with one `MessageHandler` per type and version in `application`. Never read another service's database.
- **Gates are not optional.** `git config core.hooksPath .githooks` once per clone; never use `--no-verify`.
- **Branches** `feature/`, `fix/`, `refactor/`, `chore/`; `main` only by pull request with a green `verify` check, merged with a merge commit. Commits `<type>(<scope>): <subject>`, one concern each, trailer `Co-Authored-By: Claude <model> <noreply@anthropic.com>` naming the model.
- **A release** of this service is a pull request in `sharewise` that changes its tag in `deploy/app/services.env`; the e2e run there must stay green.
- **Keep line endings** (the edit tools, not `sed -i`).

## Commands
`./mvnw verify` (Docker must run) · `./mvnw spring-javaformat:apply` · `./mvnw spring-boot:run`
