# Plan: report improvements from the meetings of 30/11, 01/12 and 02/12/2026

Started 2 December 2026. Source: the three comptes rendus in `~/Desktop/presentation/`
(30/11 & 01/12, Mohammed Zaref 02/12, suivi 02/12). Scope asked by the user: the improvements to the forms and
PDFs that need neither the mechanical-part report nor the ordre de fabrication, **without the task model**.

**Status (03/12/2026): done and checked, waiting for the user's word to commit.** Unit tests, the PDF tests, the full
backend suite (only `BackendApplicationTests`, which needs a Postgres, fails as before) and two end-to-end runs through
the API on a throwaway database all pass; see « Where it stopped » for the details.

Answers (02/12):
1. PDF name: a field next to the report's title, for the manager, to name the downloadable PDF → **D1**.
2. NA: on **every measure** (geometric and dimensional) → A6 widened.
3. Reference: at the **top of the page** (every page, cover included) → B2.
4. « Pièces à changer » replaces the **whole « Synthèse des pièces » section** → A7 widened.

## What changes

### A. Expertise form (what the technician fills)

| # | Change | Source |
|---|---|---|
| A1 | « Matricule » becomes « Matricule / N° de série »; « N° de commande » becomes « N° de commande / OT ». The dictation help keeps working; a dictated N° de commande / OT keeps its letters (today digits only, so « WO-RO-055214 » would lose them) | CR 30/11 #17, #18 |
| A2 | « Matricule / N° de série » and « Fabricant » are mandatory: the wizard won't send without them and points to the page; the server refuses too | CR 30/11 #16 |
| A3 | Rename a part: a pencil on each part page of « Inspection des pièces » to change its name (e.g. « Corps de pompe » → « Corps de volute »); the PDF uses the new name | Zaref #5 |
| A4 | Add a part: « + Ajouter une pièce » already exists in « Inspection des pièces »; made easier to find (at the end of each part page, not only in the page list) | Zaref #6 |
| A5 | Geometric checks: one value per check, labelled « Valeur max » (no more several readings and an average) | Zaref #7, #8 |
| A6 | « NA » (non applicable) button on geometric checks: counts as answered, printed « NA » | Zaref #9 |
| A7 | « Synthèse des pièces : Tableau récapitulatif » becomes « Pièces à changer » | Zaref #10 |

Dimensional checks (J, X, J5–J8, C1–C5) stay as they are: the meeting spoke of the geometric checks only.

### B. Expertise PDF

| # | Change | Source |
|---|---|---|
| B1 | Title « Rapport d'expertise pompe » on the cover and in the header (the kind — démontage / montage / complet — stays as a small line under it) | Zaref #12 |
| B2 | Reference at the top of the page: the header already shows « Réf. … » on every page but the cover; the cover gets it at the top too | Zaref #11 |
| B3 | « Pompe à la réception » (chapter « Pompe réceptionnée ») merged into « Identification »: its photo, anomalies and comment appear there; chapters renumbered | Zaref #13 |
| B4 | Part cards: the « Non constatés » line and the « Non renseigné(s) » mentions removed | Zaref #14 |
| B5 | No « pièce ajoutée » mark; a renamed or added part shows under its name like the others | Zaref #15 |
| B6 | A short chapter (one text field, a few photos) no longer starts a new page: it follows the previous one | Zaref #16 |
| B7 | Geometric table: one « Valeur max » column, « NA » where marked; old reports with several readings print as before | Zaref #7–#9 |

### C. Assembly report (RASSN-02)

| # | Change | Source |
|---|---|---|
| C1 | The « Pompe assemblée » photo becomes the last step of the form | CR 01/12 #1 |

### D. PDF name (answer 1)

| # | Change |
|---|---|
| D1 | On the page where the manager reviews a report, a « Nom du PDF » field next to the title (the reference by default). The download uses that name; it is kept with the report |

### E. Manager fills the « Informations générales », the technician the rest (added 02/12)

- When the manager assigns an expertise report to a technician, he fills the « Informations générales » page
  there (client, matricule, fabricant, n° de commande / OT…). They are kept with the task.
- The technician's form opens with them filled in and **read-only**; he fills the rest. The mandatory check (A2)
  applies to the manager's step.
- Not the task model: assignment, reassignment and statuses stay as they are today.

### F. Manager edits the report, then downloads the PDF of the new values (added 02/12)

- On the review page, « Modifier le rapport » opens the same form, filled with the technician's values.
- Saving makes a **new version** of the report (version 2, 3…): the technician's version is never overwritten and
  stays linked (as decided on 01/12 for non-conforming reports). The PDF shows « Modifié par <manager> » and the
  version number in the traceability block.
- The manager can download the PDF of the latest version at any time, during the review and after validation.

### G. Shaft first in the PDF (added 02/12)

- In « Contrôles dimensionnels », the shaft drawing and its measures (J5–J8, C1–C5) come before the pump section
  drawing (J, X).

### H. Bug: shaft measures sometimes missing from the report (added 02/12)

Found in the form, not the PDF (`ReportV2Fields.jsx`, `MeasureField`; `reportV2.js`, `requestBody`):
1. A value typed in the measure box is only kept after « Ajouter une prise » or Enter. Typed, then the next page
   or « Envoyer »: the value is lost, and the measure is missing from the report.
2. A value that isn't read as a number (« 0.05mm », « ,05 », a letter O for a zero) stays in the list in red but
   is dropped when the report is sent.

Fix: a typed value is kept as soon as the field is left (and before changing page or sending); the form refuses
to send while a measure holds a value that isn't a number, and goes to it. With A5 (one value per geometric
check), those checks become a single field with no « Ajouter » step.

### I. Getting it to the server

- The forms already on the server are changed by a SQL script (labels, options, order of the steps), added to
  `scripts/init-server.sh` and `SERVER_SETUP.md`; the JSON files in the repo are updated for new installs.
- Existing reports: renamed fields show their new name when the PDF is generated again; measures with several
  readings keep them.

## Not included

| Left out | Why |
|---|---|
| Task order and free reassignment of the report (Zaref #1) | Task model, excluded (#2 and #3 are now in E and F) |
| Pause / reassignment, timer, helpers, accident, task history (CR 01/12 #5–#9) | Task model |
| Separate mechanical report, ordre de fabrication and its parts list, Odoo; adding parts to the assembly report (CR 01/12 #3); starting from another report (#2) | Need the mechanical report and the ordre de fabrication (Ilham, this week) |
| Pump search box (#19), pumped-fluid list, tolerances shown to the technician (#22) | Need Mohammed Zaref's lists (this week) |
| Reference format (#4), shafts per model (#21), shaft drawings (#23), report per pump model (#20) | Need a decision or data first |
| Owner per pump, traceability, non-conformity reports (#10–#15) | Not form or PDF changes |

## Questions before starting (answered 02/12, see the top)

1. **PDF name chosen by the manager (Zaref #4):** include a simple version (a name field when the PDF is
   downloaded, the reference by default), or leave it with the task model?
2. **NA:** on every geometric check, or only some (which)?
3. **Reference at the top (B2):** is adding it to the top of the cover what was meant?
4. **« Pièces à changer »:** rename only the table (« Synthèse des pièces : Pièces à changer ») or the whole
   « Synthèse des pièces » section?

## Steps (once approved)

- [x] SQL script for the server's forms + JSON files (A1, A5–A7, C1): `scripts/reports_improvements_2026-12.sql`,
      `rapport_v2_*.json`, `forms/workshop/RASSN-02_rapport_assemblage_pompe.json`. Tested twice on a throwaway
      Postgres 14: first run changes what it should, second changes nothing, other forms untouched, EDITED insertable
- [x] Wizard: labels and formats (A1), mandatory fields (A2), rename a part (A3), add-a-part button (A4),
      single « Valeur max » + NA (A5, A6) — `ReportWizard.jsx` (PartName, checks before sending), `ReportV2Fields.jsx`
      (MeasureField), `reportV2.js` (readingOf, workOrder, partKeyOf/partNameOf, measureProblems, requiredMissing)
- [x] Server: mandatory check, measure with one value or NA, part names — `StructuredAnswers` (required, na,
      normalizePartNames/renamed), `SubmissionService` (fillAnswers helper, withPrefill, required check), entity
      columns `part_names`, `pdf_name`, `edited_by`, `previous_submission_id`, `task.prefill`
- [x] PDF: title and reference (B1, B2), reception merged into identification (B3), cards (B4, B5), page breaks
      (B6), geometric table (B7) — `ExpertiseReportV2` (reception, compact, singleValue, na), templates
- [x] Bug H: keep a typed measure on leaving the field; block sending on a non-number, go to it
- [x] PDF: shaft sheet before the pump section (G) — `ExpertiseReportV2.shaftFirst`
- [x] PDF name field on the review page, used by the download (D1) — `GET /submissions/{id}/manage`,
      `PUT /submissions/{id}/pdf-name`, `ReviewReport.jsx` (PdfName); default « Rapport d'expertise pompe - <équipement> - <date> »
- [x] Manager fills « Informations générales » at assignment, read-only for the technician (E) — `AssignTask.jsx`
      (IdentityFields), `TaskCreationDto.prefill`, `TaskService.normalizePrefill`, `GET /task/{id}/prefill`
- [x] Manager edits → new linked version, PDF of the latest version downloadable any time (F) —
      `GET/POST /submissions/{id}/edit`, `EditReport.jsx` (route /review/:id/modifier), `TaskService.recordEdit`,
      new event type EDITED (an edit of a validated report validates the new version), « Modifié par » on the PDF
- [x] Tests: `ExpertiseReportPdfTest` updated + new `rendersTheWorkshopsChanges` (single value, NA, shaft first,
      no « pièce ajoutée »); full suite 115/116 (only `BackendApplicationTests`, needs Postgres); front build +
      eslint clean on the changed files
- [x] Check: generated reports looked at page by page (`backend/target/pdf-preview/expertise-v2*.png`)
- [x] init-server.sh (step 7d) + SERVER_SETUP.md (« Report improvements ») + `forms/server_db_check.sql` (EDITED)

## Where it stopped (to resume)

- [x] Unit tests for the new rules (03/12): `StructuredAnswersTest` (+4: NA, `required`, part renames refused /
      accepted, labels renamed) and `PrefillTest` (only the « Informations générales », TEXT/DATE, expertise forms)
- [x] Tried in the running app (03/12), on a throwaway Postgres + Redis in Docker (ports 55432 / 56379, removed
      after) and the backend on port 18080: `scripts/e2e-report-improvements.mjs` — **43 passed, 0 failed**
      (forms' new shape, the manager's general information imposed, mandatory fields, one value / NA, renamed part,
      PDF name and download, the manager's version before and after validation, technicians refused).
      The existing `scripts/e2e-reports.mjs` still passes (24 passed, 0 failed, 1 skipped) once its expertise report
      fills the two mandatory fields. The live PDF of a version 3 was looked at page by page
- [ ] Commit, when the user asks

Found on the way, not fixed (to ask): on a task that isn't a workshop intervention, the PDF's cover and its
« Vérifié par » box say « En attente de validation » even once validated, while the validation block below says
« Validé par … » (`ExpertiseDossierService.traceOf` only reads the reviewer from intervention events).

## Decisions taken while coding

- « Synthèse des pièces » → the section is « Pièces à changer »; its table keeps the label « Tableau récapitulatif ».
- NA on every measure (geometric and dimensional); the geometric checks only take one value (`maxReadings: 1`).
- A manager may load any form's questions (`CheckListTemplateService.getInspectionForm`): needed to fill the general
  information and to edit an assembly report, whose form is for technicians.
- The verification fingerprint covers the renamed parts and the editor only when present: reports already printed
  still check as authentic.
- Page 1's « Non inspectées » line is kept; « Non constatés », « Non renseigné(s) » and « pièce ajoutée » are gone.
- A manager's version keeps the technician as author (and his signature); « Envoyé le » is the edit's date.
- A wrong « Informations générales » field sent with a task is a bad request (400), not a conflict (409).
