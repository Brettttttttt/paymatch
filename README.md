# PayMatch

PayMatch checks whether a business was paid correctly. It compares invoices with a bank statement, suggests which payment belongs to which invoice, and shows the money nobody can explain.

**Status:** version 1 is in progress. The engine works: it imports invoices and bank statements, suggests matches, and records decisions safely. Login, screens, and a live demo come next.

## Run the tests

You need Java 25 and Docker.

    ./mvnw verify

## Run it locally

    docker compose up -d --wait
    ./mvnw spring-boot:run

Then open http://localhost:8080/actuator/health. It should say `UP`.

The passwords in `compose.yaml` are for local development only.

## Design

- [Version 1 scope and design](docs/design/paymatch-v1.md)
- [Decisions](docs/decisions)
