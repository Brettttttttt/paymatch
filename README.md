# PayMatch

PayMatch checks whether a business was paid correctly. It compares invoices with a bank statement, suggests which payment belongs to which invoice, and shows the money nobody can explain.

**Status:** version 1 is in progress. The engine, login, and API work. The screens come next, then a live demo.

## Run the tests

You need Java 25 and Docker.

    ./mvnw verify

## Run it locally

    docker compose up -d --wait
    ./mvnw spring-boot:run

Then open http://localhost:8080/actuator/health. It should say `UP`.

The passwords in `compose.yaml` are for local development only.

## Create an account

Sign-up is closed, so accounts are made from the command line. The password needs at least 12 characters.

    ./mvnw -DskipTests package
    PAYMATCH_NEWACCOUNT_PASSWORD='choose a long password' java -jar target/paymatch-0.0.1-SNAPSHOT.jar \
        --server.port=0 --paymatch.new-account.email=you@example.com "--paymatch.new-account.workspace=Your business"

## Design

- [Version 1 scope and design](docs/design/paymatch-v1.md)
- [Decisions](docs/decisions)
