# ADR-0007: Authentication and journey ownership

Status: Proposed (implemented, unverified). Gaps: S1, S2, V7, part of F11.

## Context
A journey id was the only key to a journey, and `GET /current` gave a fresh step token to anyone who had it.

## Decision
- Users sign in with OIDC against a self-hosted Keycloak (authorization code with PKCE, public client `sdui-web`).
- The backend is an OAuth2 resource server. It checks signature, issuer, expiry and the audience `sdui-api`.
- Every journey stores the token's `sub` as `owner_sub`. All journey endpoints load the journey through `JourneyStore.requireOwned`.
  Another user's journey, an unowned journey and an unknown id all return the same 404.
- Flowable delegates and async jobs keep using `JourneyStore.require`: they run without a signed-in user.
- Reference data (`/products`, `/datasources`) and health stay public. All other paths are denied.
- CSRF protection is off: the API is stateless and uses a bearer header, no cookies.
- There are no anonymous journeys (decision D-1 A).

## Consequences
- Journeys created before this change have no owner and cannot be opened. Delete them or assign an owner with SQL.
- Tokens are kept in sessionStorage by the browser app, readable by any script on the page. The CSP is the main defence. A backend-for-frontend with
  an httpOnly cookie would remove that exposure (S15).
- There are no roles yet. Admin and support endpoints (B10) need role claims and a decision on how they are mapped.
- The step token is still needed: it protects against replay and double submit, which ownership does not.
- When Keycloak is unreachable, token validation fails with 401 and nobody can use the API.
