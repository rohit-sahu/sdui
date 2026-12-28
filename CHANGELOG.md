# Changelog

All notable changes. Gap ids refer to sdui-docs/KNOWN_GAPS.md. Nothing here is verified until CI is green.

## Unreleased

- Baseline: Maven wrapper, CI, Java 21 (V4, V11 to V13, O1).
- Config checks at startup, rule registry, fail-closed unknown rules (B6, B17, R2).
- Screen config pinned per journey (B1). Outcome, ERROR status and failed-job detection (B5, B7, B8).
- Validation: date and format checks, API option checks, capability negotiation (R3 to R5, R9, F1).
- Client: timeouts and GET retry, currency decimals, accessible error links (F9, F10, A3, F5).
- Security: rate limiting, hardening headers, secret guard, correlation id (S3, S9, S8, S13).
