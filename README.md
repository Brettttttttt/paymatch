# PayMatch

PayMatch checks whether a business was paid correctly. It compares invoices with a bank statement, suggests which payment belongs to which invoice, and shows the money nobody can explain.

**[Try the live demo](https://paymatch.47-130-254-54.sslip.io)**. It needs no sign-up, uses made-up data, and is deleted after 24 hours.

![A payment of RM700.00 lying on top of its RM1,200.00 invoice, which leaves RM500.00 still owed](docs/images/review.png)

## Run the tests

You need Java 25 and Docker.

    ./mvnw verify

The website has its own quick tests, and a browser test that follows the whole demo. The browser test needs Node.js 22, Google Chrome, and the steps under "Run it locally" up to the packaging step.

    cd frontend
    npm test
    npm run demo-test

## Run it locally

    docker compose up -d --wait
    (cd frontend && npm ci && npm run build)
    ./mvnw -DskipTests package
    java -jar target/paymatch-0.0.1-SNAPSHOT.jar

Open http://localhost:8080 and choose "Try the demo". While changing the website, `npm run dev` in `frontend` shows each edit at once.

The passwords in `compose.yaml` are for local development only.

## Create an account

Sign-up is closed, so accounts are made from the command line. The password needs at least 12 characters.

    ./mvnw -DskipTests package
    PAYMATCH_NEWACCOUNT_PASSWORD='choose a long password' java -jar target/paymatch-0.0.1-SNAPSHOT.jar \
        --server.port=0 --paymatch.new-account.email=you@example.com "--paymatch.new-account.workspace=Your business"

## How a release works

1. A pull request is merged into `main`.
2. GitHub runs the Java tests, the website and browser tests, and a rehearsal of the live setup.
3. If all of them pass, GitHub builds one image, named after the commit, and asks the server to release it.
4. The server backs up the database, starts the new version, and waits until it is healthy.
5. If the new version does not start, the server goes back to the previous one.

[Running the live server](docs/live-server.md) explains setup, backups, and what to do when something is wrong.

## Design

- [Version 1 scope and design](docs/design/paymatch-v1.md)
- [Decisions](docs/decisions)
