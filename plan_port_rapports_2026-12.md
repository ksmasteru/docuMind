# Plan: bring the December report changes to the report platform (branch `rapports`)

The user asked (2026-12-03) that the server, which runs `rapports`, gets all the new report changes made in
`~/Desktop/documind` (branch `test`, uncommitted):

1. **Report improvements** of the meetings of 30/11–02/12 (`plan_ameliorations_rapports_2026-12.md`): forms' new
   labels and mandatory fields, one value / NA per measure, renaming and adding parts, PDF changes (title, reference,
   reception merged, shaft sheet first, page breaks), the shaft-measure bug, the PDF name, the manager filling the
   « Informations générales » at assignment, the manager editing a report into a new version.
2. **The list of pumps** (`plan_liste_pompes.md`): PHOVA's 371 pumps offered for « Fabricant » / « Type », what the
   manager enters added to it.
3. The HSE forms (`forms/hse/`) were already copied here.

## How

`documind`'s uncommitted work also holds features the report platform doesn't have (clients, stock, registry…),
so whole files can't be copied. Instead, every edit made for 1 and 2 is replayed, in order, from the session's
record: each one is an exact text replacement that fails if the text isn't found.

- Replayed first on a scratch copy of this folder; the edits that don't apply are ported by hand.
- The files created by this work are copied as they are in `documind` (EditReport.jsx, ManagedReport,
  EditableReport, PrefillTest, the pump-list classes, `catalog/pompes.csv`, the SQL migration, the e2e script…).
- The V2 form files live in `forms/workshop/` here (at the repo root in `documind`).
- Server steps: `scripts/reports_improvements_2026-12.sql` in `init-server.sh` (step 7d), SERVER_SETUP.md notes.

## Steps

- [x] Replay on a scratch copy; list what didn't apply: 8 of ~60 edits (the anchors on the drawn signatures,
      which aren't here; `AssignTask.jsx`'s header; `CheckListTemplateService`'s access rule)
- [x] Port by hand what didn't apply: `ExpertiseReportV2` (reception, no signatures), `CheckListSubmission`,
      `TaskEvent.edited`, `ReportVerification`, `mayOpen` (a manager opens any form), `AssignTask.jsx` (3-way merge
      with `?for=task` and the optional equipment), the edit flow without signatures
- [x] Copy into this folder (52 files, none changed here meanwhile); `plan_rapports_new_changes.md` updated;
      `init-server.sh`: the improvements are step 7d (two « 7c » before, on `test` too: fixed there as well)
- [x] Backend: compile, full test suite: 125 run, all pass but `BackendApplicationTests` (needs Postgres, as before)
- [x] Frontend: eslint on the 8 changed files clean, `vite build` OK
- [x] End to end on a throwaway database with `APP_EDITION=rapports` (03/12): `scripts/e2e-report-improvements.mjs`
      **48 passed, 0 failed** (its form path and `?for=task` adapted here), `scripts/e2e-reports.mjs` **24 passed,
      0 failed, 1 skipped** (the second-manager check); `scripts/reports_improvements_2026-12.sql` runs on this
      branch's schema (nothing to change on forms already new)
- [x] SERVER_SETUP.md: « The list of pumps » and « Report improvements » (step 7d) under « Deploying an update »

## Not included

- Committing and pushing (when the user asks), and running the update on the server.
