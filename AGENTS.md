# ForumHub maintenance

Read the applicable instructions before editing. The local portfolio standards, edition 1.0, use profile PER-04 and modules JAV, SQL and API. When available, read the standards index, universal rules, agent protocol, qualification process and publication checklist. If unavailable, report the gap and do not certify conformance.

- Verify branch, revision and tracked and untracked changes. Preserve the owner's work, original history and ONE / Alura attribution. Keep changes focused on the forum API.
- Start with README.md and pom.xml. Keep the Portuguese API names. Update the generated OpenAPI annotations and integration checks together with any HTTP contract change.
- Keep authorization on the server and transactions around related writes. Do not edit applied Flyway migrations. For schema changes add a migration and verify both fresh setup and upgrade.
- Use only disposable, local synthetic data. Do not print environment variables, tokens, passwords or raw request bodies. Never use old configuration values. Inspect scripts before running them.
- Run `mvn -B -ntp test` for unit behavior. With the isolated MySQL account configured as documented, run `mvn -B -ntp -DfailIfNoTests=true verify`. Confirm nonzero counts in both test reports. Follow README.md for SpotBugs. Report skipped checks explicitly.
- Review the actual diff, new files, provenance, security and dependencies. Record the revision, results, gaps and next action. Use focused Conventional Commits if authorized.
- Never change licensing, publish, push, rewrite history, alter visibility, install system packages, disclose private information, rotate credentials or perform destructive actions without explicit authorization. A passing build does not grant approval.
