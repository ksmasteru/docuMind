# Plan: the three problems seen while preparing the manager presentation

Asked on 2026-11-24 (« fix all of these points »).

## 1. The manager can assign any report

Today the « Rapport à remplir » list of a new order (`AssignTask.jsx` → `GET /api/v1/forms/options`) holds only the
forms the **manager's** role may fill (`CheckListTemplate.canFill`), so the assembly report RASSN-02 (filled by
technicians and Quality) never shows. And a form outside the technician's roles would then be refused to him when he
opens it (`getInspectionForm`, 404) and when he sends it (`SubmissionService.checkCanFill`, 403).

- [x] Backend: `GET /api/v1/forms/options?assign=true`: every active form, for the roles that assign tasks (MANAGER,
      ADMIN); other roles, or without the flag: unchanged (the forms they may fill)
- [x] Backend: a technician may open and send a form his own task asks for, whatever its fill roles: `getInspectionForm`
      and `checkCanFill` also accept a task assigned to him with that form (not cancelled or declined)
- [x] Frontend: `AssignTask.jsx` asks for `?assign=true`
- [x] Tests: options for a manager with / without the flag; opening a form through an assigned task; sending it

## 2. The « Documents » search lags one character behind

`SearchPage.jsx` sends `fullUrl` from the state, which still holds the previous text when the request goes out.

- [x] Build the URL from the text being searched, inside the debounce; pass the abort signal to the request

## 3. The generated PDF has a blank page before « 03 – Contrôles dimensionnels »

Seen on the montage report (expertise V2): page 6 empty, page 7 only the section heading, its table on page 8.

- [x] Find the page-break rule that causes it in the report templates, fix it, check the PDF of the same report again
      Cause: the chapter heading and the first card were wrapped in one keep-together block (`expertise/parts.html`);
      the « Arbre et palier » card being nearly a page tall, heading + card fit on no page: the renderer pushed the
      block once (blank page), then the card away from its heading. Under a chapter heading (always at a page top)
      the first block is no longer kept whole: it starts below the heading and goes on over the next page; each
      block of a card (a comment's title with its text) stays whole. Report 2b9e48a7: 13 → 12 pages, 03 on p. 6.

## Checks

- [x] `mvn test`, `vite build`, lint; the three fixes seen in the running app
      112 tests, only `BackendApplicationTests` errors (needs Docker's postgres host, as before); vite build ok;
      SearchPage keeps its 4 old lint errors (unused imports, setState in the effect), none added. Live: the
      manager's order form lists 14 forms instead of 9, with « Rapport d'assemblage pompe ».
