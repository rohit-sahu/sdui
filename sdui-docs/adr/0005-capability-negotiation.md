# ADR-0005: Capability negotiation

Status: Proposed (server half implemented). Gaps: F1, I10.

## Context
The client renders nothing for a component type it does not know, but the server still enforces that field's `required`
rule. A user could be stuck on an error for a field they cannot see.

## Decision
- The client sends the component types it can render in `X-SDUI-Capabilities` (it already did).
- With the header, the server removes unknown OPTIONAL components (and with them their validations) from the screen,
  and validates submits and drafts against that same adapted screen.
- An unknown component that is required, or contains a required one, makes the server answer `426 CLIENT_UPDATE_REQUIRED`.
- Without the header nothing changes.

## Consequences
- Removing an optional component also stops storing its value from that client.
- A client that never sends the header keeps the old behaviour (F1 remains for it).
- The client shows its generic error for 426. A dedicated "please update" message is still open.
- Only component types are negotiated, not attributes or rule operators.
