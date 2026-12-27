# ForumHub

A Java REST API for course discussions. Members can browse topics, but only the original author can edit or delete one. Creating a topic and its course is a single database transaction.

**Try this first** — Register two accounts, create a topic as the first user, attempt to edit it as the second, then read it back. Expect `403` and the original content. The [HTTP integration suite](src/test/java/com/alura/forumhub/ForumHubIT.java) exercises this scenario against MySQL.

## Project Background

Gustavo Brian originally built ForumHub for the Oracle Next Education (ONE) challenge from Oracle and Alura. The December 2026 portfolio revision kept the Portuguese routes and domain names, tightened ownership checks and added MySQL integration tests for topic creation and failed edits. The API is intended for local evaluation.

## Run locally

Start at the repository root with JDK 21, Maven 3.9.12, MySQL 8.4 and Bash. The compiler targets Java 17. The documented validation runtime is JDK 21. OpenSSL is used only to generate a fresh local signing key.

Use a dedicated local MySQL instance. Provision two empty schemas and separate, non-administrator accounts. For a new, disposable MySQL 8.4 instance, a database administrator can run the following once in a private client. Store the two generated passwords separately. Do not paste them into issues or source files.

```sql
CREATE DATABASE forumhub;
CREATE DATABASE forumhub_test;
CREATE USER 'forumhub'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
CREATE USER 'forumhub_test'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES ON forumhub.* TO 'forumhub'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES ON forumhub_test.* TO 'forumhub_test'@'localhost';
```

Use the account host appropriate to your isolated instance. Flyway creates its history table and applies the original [V1 migration](src/main/resources/db/migration/V1__init.sql). Hibernate validates the result. Do not point either connection at a production database.

```bash
export DB_URL='jdbc:mysql://127.0.0.1:3306/forumhub'
export DB_USER=forumhub
read -rsp 'Local database password: ' DB_PASSWORD && echo
export DB_PASSWORD
export JWT_SECRET="$(openssl rand -hex 32)"
mvn -B -ntp package
java -jar target/forumhub-1.0.0.jar
```

The app binds to `127.0.0.1:8080` unless `SERVER_ADDRESS` or `SERVER_PORT` is set. Adjust the database port in `DB_URL` if necessary. Spring reads environment variables directly. No .env loader is required. Keep the same secret during a session. Restarting with a different key invalidates existing tokens.

Open [Swagger UI](http://127.0.0.1:8080/swagger-ui/index.html) or read [the generated OpenAPI contract](http://127.0.0.1:8080/v3/api-docs). Stop the app with Ctrl+C. The database persists. In the same shell, use `unset DB_PASSWORD JWT_SECRET TEST_DB_PASSWORD` when finished.

## Explore the API

1. In Swagger UI, call `POST /auth/register` with `nome`, `email` and `senha`. Use a synthetic address such as `author@example.test` and a unique, disposable password of at least six characters and at most 72 UTF-8 bytes. Expect `201`.
2. Submit the same `email` and `senha` to `POST /auth/login`. Use the returned token in **Authorize** without the Bearer prefix. For other clients, send `Authorization: Bearer <token>`. Tokens expire after one hour. Never share the token.
3. Call `POST /topicos` with the following body. The response includes the author, course, creation time, topic ID and a relative `Location` header.

```json
{
  "titulo": "When does a transaction roll back?",
  "mensagem": "What happens if the second insert fails?",
  "nomeCurso": "Spring Boot"
}
```

4. Read the returned location. Switch to a second registered account and try `PUT` with `{"titulo":"Different title"}`. Confirm the forbidden response and unchanged record. Switch back to the author to edit or delete it.

| Route | Success | Behavior |
|---|---|---|
| POST /auth/register | 201 | Duplicate email yields 409. |
| POST /auth/login | 200 | Invalid credentials yield 401. |
| GET /topicos | 200 | Optional `curso` filter, zero-based `page`, `size` from 1 to 100, default 10. Newest first, then descending ID. |
| POST /topicos | 201 | Title ≤ 100, message ≤ 500 and course name ≤ 50. All required and nonblank. |
| GET /topicos/{id} | 200 | Any authenticated member can read a topic. |
| PUT /topicos/{id} | 200 | Author only. Supply a title, a message or both. Missing or null fields retain their values. Blank text is rejected. |
| DELETE /topicos/{id} | 204 | Author only. The course remains available. |

All topic routes require authentication. Errors use HTTP status codes and problem details. Invalid input returns 400, missing or invalid authentication 401, forbidden changes 403, missing topics 404 and conflicting writes 409. List responses expose `content`, `number`, `size`, `totalElements`, `totalPages`, `first` and `last`. Consumers of the old raw Spring page, error format or tokens must adapt and log in again.

## Verify

```bash
mvn -B -ntp test
export TEST_DB_PORT=3306
read -rsp 'Disposable test database password: ' TEST_DB_PASSWORD && echo
export TEST_DB_PASSWORD
mvn -B -ntp -DfailIfNoTests=true verify
mvn -B -ntp com.github.spotbugs:spotbugs-maven-plugin:4.10.5.0:check -Dspotbugs.threshold=High
```

`test` runs unit tests without a database. `verify` also starts a real HTTP server on a random port and runs Failsafe against `forumhub_test` on loopback, with its own account of the same name and an ephemeral signing key. The test password is required. The suite creates synthetic rows with unique identifiers and leaves them in that disposable schema. Inspect the counts under `target/surefire-reports` and `target/failsafe-reports`. A package build alone does not prove integration success.

The [CI definition](.github/workflows/ci.yml) provisions MySQL on an ephemeral runner, runs verification and checks high-priority SpotBugs findings. It does not deploy or publish artifacts.

## Design and limits

Spring MVC validates requests, Spring Security resolves the bearer identity, and the topic service checks ownership before mutation. Repositories persist the changes through JPA. The database enforces unique course names and user emails. An overlapping first insertion can produce a conflict. Fetch the current state before retrying.

This exercise does not include password recovery, refresh tokens, individual token revocation, rate limiting, moderation or protection against lost edits by two sessions of the same author. It assumes explicit bearer headers rather than cookie authentication. Keep it local. A hosted deployment needs a separate security review, including TLS, database privileges, abuse controls, documentation access and key management. Never reuse earlier example configuration.

## Credits and reuse

Original educational work by Gustavo Brian for the ONE / Alura challenge. The portfolio revision was prepared with AI assistance. This repository presents the educational solution for review. No open-source license is granted here. Third-party dependencies remain subject to their own terms. Contact the author before reusing or redistributing the project.
