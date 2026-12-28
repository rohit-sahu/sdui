# ADR-0008: Decision tables are versioned by key

Status: Proposed (implemented, unverified). Gap: A2.

## Context
Flowable keeps a running process instance on the BPMN version it started with. A DMN is different: DmnVersioningTest showed that a journey
that was already running used a DMN deployed after it started (it was routed by the new rules). So a DMN change affected journeys in flight.

## Decision
- A decision key (the `<decision id>` in a DMN file) is frozen once released. The file is never edited.
- To change routing: copy the file to a new name, give the decision a new id (`loanRouting_v2`), and edit the copy.
  Then change the BPMN so its business rule task references the new key. That creates a new BPMN version.
  Journeys already running stay on the old BPMN version, and therefore on the old key. New journeys use the new key.
- `dmn-manifest.json` lists every released DMN with its decision id and a SHA-256 of the file. `DmnImmutabilityTest` fails when a listed file
  changes, when a file is missing or unlisted, when two files share a decision id, or when a BPMN references an unknown decision.

## How to release a routing change
1. `cp dmn/loan-routing.dmn dmn/loan-routing-v2.dmn`, change `<decision id="loanRouting">` to `loanRouting_v2` (also change the `definitions id`), edit the rules.
2. In the BPMN, change `decisionTableReferenceKey` to `loanRouting_v2`.
3. Run the test, copy the suggested line from its failure message into `dmn-manifest.json`, run it again.
4. Deploy. Old journeys keep `loanRouting`, new ones use `loanRouting_v2`.

## Consequences
- Old DMN files stay in the repository for as long as a journey on an older BPMN version can still be running.
- A bug in a released decision is NOT fixed for running journeys by editing it. That needs a deliberate migration of those journeys.
- This relies on Flowable keeping running instances on their BPMN version. That is standard Flowable behaviour, but no test in this
  repository proves it yet. Write one the first time a DMN is released as v2.
- Not covered: DMN input names are not checked against the process variables, and the same problem applies to any other config that
  is read at run time and not pinned (product routing variables, data sources: see ADR-0002).

## Alternatives considered
- Bind each journey to the DMN deployment it started with. I did not verify that Flowable can do this, so I did not rely on it.
- Keep the same key and migrate journeys on every change: more moving parts than a new key.
