# SDUI Platform: Documentation

A **server-driven UI** platform. The backend decides which screen the user sees next, which
components it contains, how every field is validated and which options a dropdown offers.
The React frontend is a generic renderer that draws whatever the backend sends.
Flowable (BPMN + DMN) is the engine that decides the next page.

> **A new product is configuration, not code.** Add a product folder, reuse or override screen JSON,
> and (optionally) a BPMN/DMN. No frontend change is needed.

## Repositories

The documentation refers to two code repositories that sit side by side:

```
sdui/
├── sdui-platform/    FE  React renderer SDK + shared UI kit + sample host app (pnpm monorepo)
├── sdui-backend/     BE  Spring Boot 3.5 + Flowable 7.2 Journey API (Maven)
└── sdui-docs/            this documentation
```

Paths in these docs start with `FE:` (= `sdui-platform/`) or `BE:` (= `sdui-backend/`).
Example: `FE:packages/sdui-react/src/renderer/JourneyContainer.tsx`.

## Document map

| Document | Read it to... |
|---|---|
| [PROJECT_PLAN.md](PROJECT_PLAN.md) | Understand goals, scope, status, timeline, milestones, roadmap and risks |
| [ARCHITECTURE.md](ARCHITECTURE.md) | Understand how the system is built and why |
| [FEATURES.md](FEATURES.md) | See what is implemented, partial or planned |
| [LOCAL_SETUP.md](LOCAL_SETUP.md) | Install tools and run the whole stack on your machine, step by step |
| [RUNNING.md](RUNNING.md) | Day-to-day commands, run modes, ports, environment variables |
| [DEPLOYMENT.md](DEPLOYMENT.md) | Build, containerise and deploy; production checklist |
| [FLOWS.md](FLOWS.md) | See sequence diagrams and step-by-step walkthroughs of every flow |
| [API.md](API.md) | Use the Journey API (endpoints, headers, status codes, examples) |
| [SCREEN_SCHEMA.md](SCREEN_SCHEMA.md) | Write screen JSON: every attribute and component `props` |
| [VALIDATION_AND_RULES.md](VALIDATION_AND_RULES.md) | Write rules and validation (JsonLogic, operators, 4 validation levels) |
| [ADDING_A_PRODUCT.md](ADDING_A_PRODUCT.md) | Onboard a new product with configuration only |
| [ADDING_A_FEATURE.md](ADDING_A_FEATURE.md) | Add a component, rule, validator, action, service task, endpoint or language |
| [TESTING.md](TESTING.md) | Run and write tests; manual API walkthrough with curl |
| [SECURITY.md](SECURITY.md) | Understand the security model, what exists and what is missing |
| [TROUBLESHOOTING.md](TROUBLESHOOTING.md) | Fix common problems |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Branching, commits, reviews, Definition of Done |
| [GLOSSARY.md](GLOSSARY.md) | Look up terms |

## Reading order

| If you are... | Start with |
|---|---|
| New to the project | README, ARCHITECTURE, FEATURES, FLOWS |
| A developer setting up | LOCAL_SETUP, RUNNING, TESTING |
| A frontend developer | ARCHITECTURE (frontend), SCREEN_SCHEMA, ADDING_A_FEATURE |
| A backend developer | ARCHITECTURE (backend), FLOWS, VALIDATION_AND_RULES, API |
| A business analyst / config author | SCREEN_SCHEMA, ADDING_A_PRODUCT, VALIDATION_AND_RULES |
| DevOps | DEPLOYMENT, RUNNING, SECURITY |
| Project / product manager | PROJECT_PLAN, FEATURES |

## Baseline verification checklist

The code in both repositories was produced by generator scripts and had **not been compiled or run**
when this documentation was written. Before building on it, tick these off and record the result:

- [ ] `FE: pnpm install` succeeds
- [ ] `FE: pnpm typecheck` passes (fix any type or import errors first)
- [ ] `FE: pnpm test` passes
- [ ] `FE: pnpm dev` shows the personal-details screen in mock mode
- [ ] `BE: mvn test` passes (this runs a real Flowable process, a real DMN table and the validators)
- [ ] `BE: mvn spring-boot:run` starts on port 8080
- [ ] Full stack: FE with `VITE_USE_MOCK=false` completes a journey against BE (see LOCAL_SETUP, step 6)
- [ ] The shared rule vectors give the same results on the Java and the TypeScript engine (see TESTING)

## Documentation conventions

- Status marks: ✅ implemented, ⚠ partial (see the note), ⏳ planned, not implemented.
- Diagrams are Mermaid and render on GitHub and GitLab, and in most Markdown editors.
- Commands assume macOS or Linux. On Windows use WSL, Git Bash or the PowerShell equivalent.
- Where a document shows an example that does not exist in the generated code (for example a
  Dockerfile), it says so explicitly.
