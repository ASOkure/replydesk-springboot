# ReplyDesk (Spring Boot)

ReplyDesk answers customers' questions from a business's own documents and drafts replies for the owner to approve. This repository is the Java 21 / Spring Boot / PostgreSQL version of the Node app, built in five phases (see CLAUDE.md).

## Run the tests
You need Java 21 and Docker running.

    ./mvnw test           # macOS / Linux
    mvnw.cmd test         # Windows

## Status
Phase 3 of 5 done: the server, AI answers, email and payments are built and all tests pass. Next is the React dashboard (phase 4).
