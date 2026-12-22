# sharewise-account

The **account** service of ShareWise ("shared expenses made simple"), moved out of the modulith in [`Ar000sh/sharewise`](https://github.com/Ar000sh/sharewise). Port **8081**, database `sharewise_account`, image `ghcr.io/ar000sh/sharewise-account`.

Until the cutover in `sharewise` is merged, this service runs standalone with its own database and HTTP endpoints (`/me`, `PATCH /me`, `/users?ids=`, `/users/lookup?q=`). It sends and receives no RabbitMQ messages. How it fits into the move: [`docs/MOVING.md`](docs/MOVING.md).

## Set up

```sh
# next to the sharewise repository: CLAUDE.md and the docs read ../sharewise
git clone https://github.com/Ar000sh/sharewise.git
git clone https://github.com/Ar000sh/sharewise-account.git
cd sharewise-account && git config core.hooksPath .githooks
cd ../sharewise && docker compose up -d db keycloak
```

## Commands

```sh
./mvnw verify              # all tests (Docker must run), formatter, layer rules
./mvnw spring-javaformat:apply
./mvnw spring-boot:run     # on port 8081, against the local Postgres and Keycloak
```
