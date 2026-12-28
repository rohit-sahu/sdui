# SDUI Platform (server-driven UI)

A generic React renderer that draws screens described by backend JSON.
The backend (Flowable BPMN + DMN) decides the next page, validation rules and options.

## Run

```bash
pnpm install
pnpm dev            # http://localhost:5173  (mock API, no backend needed)
pnpm typecheck
pnpm test
