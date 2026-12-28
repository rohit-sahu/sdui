# Contributing

## 1. Repositories and layout

| Repository | Content | Language |
|---|---|---|
| `sdui-platform` | Renderer SDK, UI kit, host app | TypeScript, React |
| `sdui-backend` | Journey API, Flowable, configuration | Java 17 |
| `sdui-docs` | This documentation | Markdown |

Configuration (screens, products, BPMN, DMN) lives in the **backend** repository under `src/main/resources`.

## 2. Workflow

1. Create a branch from `main`: `feature/<short-name>`, `fix/<short-name>` or `docs/<short-name>`.
2. Make small changes. Run the checks below before pushing.
3. Open a pull request with a clear description, linked issue and the checklist.
4. A change touching the screen contract (`types.ts`, `Dto.java`, validation or rule semantics) needs a reviewer from **both** frontend and backend.
5. Squash-merge when checks pass and approvals are in. Delete the branch.

```bash
cd sdui-platform && pnpm typecheck && pnpm test
cd sdui-backend  && mvn test
```

## 3. Commit messages

Use Conventional Commits: `type(scope): summary`.

| Type | Use |
|---|---|
| `feat` | New capability |
| `fix` | Bug fix |
| `docs` | Documentation only |
| `refactor` | No behaviour change |
| `test` | Tests only |
| `chore` | Build, tooling, dependencies |

Examples: `feat(validation): add noSpaces rule`, `fix(upload): reject empty files`, `docs(flows): add back navigation diagram`.

## 4. Code guidelines

**Frontend**

- Plain TypeScript with strict mode. No `any` unless the contract is genuinely dynamic (screen JSON values).
- Components receive everything through `RendererProps`. Do not read the form store inside leaf components unless needed.
- No hardcoded colours or text. Use `tokens.css` variables and `t(...)`.
- Keep components accessible: label, `aria-invalid`, `aria-describedby`, visible focus, keyboard use.
- No new dependency without a short reason in the pull request (size, licence, maintenance).

**Backend**

- Package by feature as in ARCHITECTURE. Controllers are thin. Business logic is in services with `@Transactional` on service methods, never controllers.
- Never return entities from the API. Use records in `Dto`.
- Treat every request value as untrusted. Add checks in `ScreenSanitizer` and `ServerValidator`, not in controllers.
- Delegates must be idempotent and must not keep large data in process variables.
- Database changes only through Flyway migrations. Never edit an applied migration.
- No secrets, tokens or personal data in logs.

**Configuration**

- Stable `bind` paths. Keep screens backward compatible while journeys are in progress.
- Text through keys with a `default`.
- Run `mvn test` after every change. `ConfigLintTest` is the first line of defence.

## 5. Pull request checklist

- [ ] Describes the change and why
- [ ] Frontend `pnpm typecheck` and `pnpm test` pass, backend `mvn test` passes
- [ ] Tests added or updated (including a shared rule vector for any rule or operator change)
- [ ] Contract changes made on both sides, and documented
- [ ] Anything affecting stored or validated data is enforced on the server
- [ ] Accessible, themed, translatable (for UI changes)
- [ ] Docs updated in `sdui-docs`
- [ ] No secrets or personal data. No unrelated formatting changes.
- [ ] Backward compatible, or a migration plan is written down

## 6. Reviewing

- Check the **server-side** enforcement first for any change that takes user input.
- Ask for a test that fails without the change.
- For screen JSON, open it in the app and walk the change, including the error and back paths.
- Look for rule drift: is the same logic on both engines?

## 7. Decisions (ADRs)

Record significant decisions in `sdui-docs/adr/NNNN-title.md`: context, decision, consequences. Examples worth recording: authentication
approach, screen version pinning, object storage for uploads, state management change, Flowable upgrade.

## 8. Versioning and releases

- Semantic versioning per repository. Bump the version in `pom.xml` and `package.json`.
- Tag releases (`v0.2.0`) and keep a short changelog in the pull request descriptions or a `CHANGELOG.md`.
- Release procedure and rollback: [DEPLOYMENT](DEPLOYMENT.md) section 9.

## 9. Definition of Done

See [PROJECT_PLAN](PROJECT_PLAN.md) section 10. In short: reviewed, all tests green, configuration lint green, documented,
secure by default, accessible, and no new unchecked input.
