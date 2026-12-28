# Glossary

| Term | Meaning |
|---|---|
| **SDUI** | Server-driven UI. The backend sends JSON that describes the screen, and the frontend draws it. |
| **Journey** | One user's pass through a product flow (for example one loan application). A row in `sdui_journey`. |
| **Product** | A configured offering (`PERSONAL_LOAN`, `AUTO_LOAN`): a process key, routing variables and optional screen overrides. |
| **Screen** | The JSON description of one step. One Flowable user task shows one screen. |
| **Component** | One element in a screen (`text`, `dropdown`, `section`, `repeater` ...). Defined by `type`. |
| **Registry** | The frontend map from component `type` to React component. `registerComponent` adds to it. |
| **Renderer** | The frontend code (`DynamicComponent`, `ScreenRenderer`) that turns screen JSON into UI. |
| **Host app** | The thin application (`journey-web`) that mounts `JourneyContainer` and supplies the API client, product and messages. |
| **Bind** | The data path a component reads and writes, for example `applicant.address.city`. |
| **Shared screen** | A screen in `shared/screens/` used by every product unless overridden. |
| **Override** | A screen file in a product folder that replaces the shared one for that product. |
| **Data source** | A list of options for a choice component. Static, from the API (`datasources/*.json`), or from form data. |
| **JsonLogic** | A JSON format for rules (`{"==":[{"var":"a"},1]}`). Evaluated by both frontend and backend. |
| **Custom operator** | A JsonLogic operator we add (`emi`, `ageFrom` ...). It must exist on both engines. |
| **Rule vector** | A shared test case (rule, data, expected result) used to prove both engines agree. |
| **Computed field** | A field whose value comes from a `computed` rule. Recalculated by the server. |
| **Whitelist** | The server keeps only the visible, bound fields of the current screen from a submit. |
| **Sanitiser** | `ScreenSanitizer`: turns untrusted submit data into trusted candidate data. |
| **Step token** | Signed token bound to journey and task. Sent as `X-Step-Token` on every mutating call. |
| **Stale step** | A request for a task that is no longer the active one. Answered with 409. |
| **Task / user task** | A BPMN element that waits for a person. In this platform, one screen. |
| **Service task** | A BPMN element that runs backend code (a Spring bean) without a screen. |
| **Gateway** | A BPMN branching point. Here, an exclusive gateway that follows `nextStep`. |
| **BPMN** | The standard notation Flowable runs for processes. |
| **DMN** | The standard decision-table notation. Used for routing such as `loan-routing.dmn`. |
| **Flowable** | The open-source process and decision engine embedded in the backend. |
| **Form key** | A user task's `flowable:formKey`: the id of the screen to show. |
| **Routing variable** | A small Flowable variable (for example `selfEmployed`) computed from journey data for gateways and DMN. |
| **Process version pinning** | A running process instance stays on the BPMN version it started with. |
| **History list** | `history_json`: the user tasks already completed. Used for Back. |
| **Change activity state** | The Flowable operation that moves a running instance to another task. Used for Back. |
| **Async validator** | A remote check by bean name, run on blur and again on submit. |
| **PROCESSING** | Journey status meaning "no screen yet, poll again" (an async job is running). |
| **Mock mode** | The frontend running against an in-memory API client with no backend. |
| **Design tokens** | CSS variables in `tokens.css` for colour, spacing, radius and font. |
| **Capability** | A component type the client can render. Sent as `X-SDUI-Capabilities`. The backend removes optional components the client cannot render and answers 426 when a required one is missing (F1). |
| **Escape hatch** | Registering a custom component for a one-off need instead of extending the core. |
| **ADR** | Architecture decision record. |
| **P0 / P1 / P2** | Backlog priority: before real users, product quality, growth. |
