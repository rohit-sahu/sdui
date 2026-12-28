# ADR-0003: Rules for service tasks (integrations)

Status: Proposed. Gaps: B4, B5, B7, B14 (B14 is NOT closed by this ADR).

## Context
A submit runs in one database transaction that includes service tasks. Back does not undo a service task, so it runs again
going forward. A failed synchronous task rolls back the whole submit. A failed async task used to leave the user polling forever.

## Decisions
1. **Idempotent by input.** A delegate that calls an outside system wraps the call in `StepResultStore.getOrCompute(journeyId,
   activityId, input, work)`. The same input reuses the stored result. A changed input runs the call again.
2. **Slow or unreliable systems run async.** Set `flowable:async="true"` on the task and a `failedJobRetryTimeCycle`.
   The user sees `PROCESSING`. After the retries are used up the job is dead-lettered and the journey becomes `ERROR`
   (`FailedJobDetector`). The client stops polling after 60 s.
3. **Every outside call has a timeout.** No HTTP client without a connect and read timeout. Resilience4j (retry, circuit breaker)
   comes with the first real connector (B11).
4. **Outcome.** A process reports how it ended through its end event id. Add the id to `OutcomeResolver`.

## Not done yet
- No shipped task is async, so the PROCESSING and ERROR path has only a detector test, not an end-to-end one (B14 stays open).
- No retry tool for a dead-lettered journey. Support uses SQL until B10 exists, and must also reset `sdui_journey.status`.
- Concurrent first runs of one step collide on the primary key of `sdui_step_result`.
