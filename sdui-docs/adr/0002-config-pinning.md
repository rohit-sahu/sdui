# ADR-0002: Pin each journey to the screen configuration it started with

Status: Proposed (implemented for screens only). Gap: B1.

## Context
Screen JSON ships inside the jar. A deploy that changes a screen changed it for journeys already in progress,
and could break validation or the data they had already saved.

## Decision
At journey start the screen JSON is snapshotted into a bundle, keyed by the SHA-256 of its content and stored in
`sdui_config_bundle`. The hash is stored on the journey (`config_version`). Screens are read from that bundle.
Journeys with no hash use the live catalog.

## Consequences
- A screen change applies to NEW journeys only. Docs that say "takes effect immediately" are wrong for running journeys.
- Old bundles stay in the database until a retention job removes them (O4).
- Not pinned yet: `product.json` and routing variables, DMN (A2), data sources, rule names.
- Removing a screen from the jar does not break running journeys, but BPMN still needs the matching `formKey`.

## Alternatives considered
- Keep the last N jars running side by side: simple, but costs infrastructure and does not help rollback of data.
- Store config only in the database and edit it live: removes the deploy, but needs an editor, review and audit (O9, O10).
