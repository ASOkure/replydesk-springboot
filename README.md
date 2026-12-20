# ReplyDesk (Spring Boot)

ReplyDesk answers customers' questions from a business's own documents and drafts replies for the owner to approve. This repository is the Java 21 / Spring Boot / PostgreSQL version of the Node app, built in five phases (see CLAUDE.md).

## Run the tests
You need Java 21 and Docker running.

    ./gradlew test        # macOS / Linux
    gradlew.bat test      # Windows

## Status
Phase 2 of 5 done: the core server works with search-only answers. AI, email and payments come in phase 3, so their 5 tests still fail.
