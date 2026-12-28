# ADR-0004: Rate limiting and trusted proxy headers

Status: Proposed. Gap: S3 (partly closed).

## Context
`POST /journeys`, `/validate`, `/documents` and `CALL_API` actions cost storage, compute or money (SMS, email) and had no limit.

## Decision
- A servlet filter (`RateLimitFilter`) applies an in-memory token bucket per client address to those four endpoints.
- It is off by default (development, tests) and on in `application-deployed.yml`.
- In deployed environments `server.forward-headers-strategy=native` makes the client address come from `X-Forwarded-For`
  when the proxy has a private address. nginx sets that header (`sdui-platform/nginx.conf`).

## Consequences
- Limits are per instance. With N instances the effective limit is N times higher. Keep a gateway or ingress limit as well.
- If the proxy does not have a private address, all users share one bucket and legitimate users get 429.
- Users behind one NAT share a bucket until per-user limits exist (needs S1).
- A browser sees the 429 as a network error, because the filter runs before Spring MVC adds CORS headers.
- Memory is bounded softly: idle buckets are dropped once more than 10,000 keys exist.
