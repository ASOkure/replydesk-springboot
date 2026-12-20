# ReplyDesk (Spring Boot): handover notes

Port of the Node app in ASOkure/replydesk (live at app.mantletechsolutions.com). The Node app stays live and untouched until this one passes the same tests and a copy of live data. Plan: https://claude.ai/artifact/2p72qQmtFMJPEfJB3kYcCu

## Stack
Java 21, Spring Boot 4.2, Maven (the owner builds with Maven; use the wrapper), PostgreSQL with Flyway, plain JDBC (`JdbcClient`, no JPA), no Spring Security. React + Vite dashboard comes in phase 4 under `frontend/`. `widget.js`, `chat.html`, `chat.js` stay plain files.

## Commands
- `./mvnw test` (Windows: `mvnw.cmd test`). Needs Docker: Testcontainers starts PostgreSQL. JAVA_HOME must point to Java 21.
- `./mvnw spring-boot:run` (needs a PostgreSQL; see application.yml for the env vars)

## Rules that must survive (same as the Node app)
1. Every owner query is limited to the logged-in user's business. Another business's record returns 404. Owner repositories are `@OwnerScoped` and every public method takes a `BusinessId` (ArchitectureTest).
2. An AI answer is shown only if at least one quote really appears in the documents. Otherwise it counts as not answered.
3. If the AI service fails, fall back to text search.
4. Save an enquiry before calling the AI, so a customer is never lost.
5. Nothing goes to a customer without the owner's approval. At most two follow-ups.
6. A double click must not send twice. A failed email keeps the reply and says it was not sent.
7. When a trial ends, answers pause but enquiries are still saved.
8. Stripe webhooks: check the signature, apply each event once, and never let an old subscription downgrade a one-off buyer.
9. Monthly and trial use our AI key. One-off buyers use their own, stored encrypted.
10. Customer and document text is untrusted: show it as text, never as HTML.

Keep the URLs (`/api/...`, `/chat/{key}`, `/widget.js`, `/stripe/webhook`) and JSON shapes exactly as in Node, so widgets on customers' sites keep working. Keep password hashes (scrypt) and sealed AI keys (AES-256-GCM, IV+tag+ciphertext) byte-compatible: NodeCompatibilityTest checks values made by the Node code.

## Tests
`src/test` ports every Node test as an HTTP-level test against a real server and PostgreSQL. `support/Fakes` stands in for the AI service (`ClaudeTransport`, `AiAccount`) and email (`Mailer`). Production uses `SdkClaudeTransport` (official Anthropic Java SDK, 30 s timeout, no retries), `MailConfig` (SMTP_URL + MAIL_FROM, as Node) and `StripeClient` (raw HTTP, same parameters as Node; webhook signature checked in `StripeSignature`). Never commit secrets or `.env`.

## State
- Phases 1 to 3 done (2026-12-20): skeleton and schema; core server; AI answers and drafts with the quote check and search fallback, SMTP email, Stripe checkout, portal and webhook. All 39 tests pass.
- The Node dashboard files are served from `src/main/resources/static` until the React app in phase 4.
- `SearchParityTest` compares the Java search with output from the Node code (`node-search-parity.json`). If search.js changes in Node, regenerate that file.
- Still to do for the phase 3 gate: a live check from the owner's PC with the Claude API, IONOS email and the Stripe sandbox.
- Next: phase 4, React + Vite dashboard and a staging deploy with a copy of live data.
