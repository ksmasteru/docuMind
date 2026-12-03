# Plan: the HSE forms (pont roulant, gerbeur, meuleuse, permis de feu, SOR) as form files

The user's request (2026-12-03): get back the JSON of the old documind checklists (pont roulant, permis de feu) so they
can be pushed to the server. They were created through the API into a database that no longer exists (no JSON in the
repo or in Postman). So they are rebuilt from PHOVA's five paper sheets the user gave:

- `Checklist pont roulant S02. 2026.pdf` (16 points, FR + AR, Bon / Mauvais)
- `Checklist gerbeur S01. 2026.pdf` (15 points, C / NC)
- `Checklist meuleuse S01. 2026.pdf` (6 points A–F, C / NC)
- `Permis de feu 04.09.26.pdf` (formulaire de permis travail par point chaud, version 0-2 du 15/10/24)
- `SOR ARMOIRE DES OUTILS.pdf` (Safety Observation Report, filled example)

## Design

- **Folder `forms/hse/`**, next to `forms/quality/` and `forms/workshop/`. `scripts/init-server.sh` step 7 posts it
  like the others; `scripts/create-form.sh` posts one file. A title already active on the server is left alone (409).
- **The three equipment checklists stay the original checklist kind** (no `layout`, `BON_MAUVAIS`), like the old
  pont roulant: the white A4 sheet screen (InspectionForm.jsx), the PDF that copies the paper checklist
  (submission-report.html), every point must be answered, a critical « Mauvais » needs a comment and makes the report
  non conforme. One report per day (the paper's Monday–Friday columns are five reports). The sheet's own fields
  give « Emplacement / équipement » (MP1, M01) and the date; the inspector is the account that sends it.
  - Pont roulant: title « Checklist du pont roulant » (the old one's), FR + AR labels from the sheet; critical =
    the old proposal: 3 linguet, 4 câble, 5 moufle/crochet, 9 arrêt d'urgence, 11 freins, 12 fin de course levage,
    15 réducteur/limiteur/anticollision.
  - Gerbeur: critical = fourches (état, fixation), chaînes, protecteurs, élévation, frein, arrêt d'urgence.
  - Meuleuse: critical = alimentation, disque fixé, spécifications du disque, garde protecteur, interrupteur.
  - Assumption: the gerbeur and meuleuse sheets say C / NC; the app's buttons say Bon / Mauvais (same meaning).
  - The critical lists are a proposal: PHOVA's HSE should confirm them (as already said for the pont roulant).
- **Permis de feu and SOR use the section wizard** (`layout: CONTROL_SHEET`), because they need choices and photos:
  sections, single / multiple choices, mandatory fields, and they work as tickets (« Fiches en cours »): opened,
  saved, finished later (the SOR's « Clôture » comes after the actions).
  - Permis de feu: `type: PERMIT`; Identification, Nature du travail & moyens, Dangers, EPI, the 11 prevention
    measures (Oui / Non appliqué, each mandatory), Commentaires, Délivrance (names + dates of the demandeur, chef
    d'atelier / représentant PHOVA, représentant HSE). « Non appliqué » is not a non-conformity: on the filled sheet
    it marks a measure that doesn't apply (poste à souder à la terre while working with a chalumeau). Emergency
    number 3355 in the instructions. The app's signature is the sender's; the other two sign on paper for now
    (no co-signature flow in the app).
  - SOR: Observation (équipe / visiteur, lieu, date, heure, observateur, type), description + photos avant,
    mesures prises + photos après, causes, actions supplémentaires, Clôture (actions jugées, observations,
    responsable, date). « Actions insuffisantes » is critical: it needs a comment and the SOR is non conforme.
- **Roles.** The server is the « rapports » edition (ADMIN, MANAGER, USER only), so every form is filled by USER and
  MANAGER at least; on the full platform HSE and WORKSHOP_LEAD too (SOR: every staff role, like the NC sheet).
  Read-all: HSE and WORKSHOP_LEAD.

## Steps

- [x] Five JSON files in `forms/hse/` (Python script, labels checked ≤ 255 characters)
- [x] `FormFilesTest`: reads `forms/hse/` too; a test for the HSE forms (checklists all Bon / Mauvais with their
      critical points, the permis a PERMIT, the wizard forms have their equipment and date fields)
- [x] `init-server.sh` step 7 and `create-form.sh`: `forms/hse/*.json`; SERVER_SETUP.md note
- [x] The same files in `~/Desktop/documind-rapports` (the branch the server runs), with its step 7
- [x] Backend tests run (124/125; `BackendApplicationTests` needs Postgres, as before; rapports: FormFilesTest 3/3)

## Not included

- A co-signature flow for the permit (HSE / chef d'atelier signing in the app), a validity period for the permit.
- The machine drawings of the paper sheets (crane, gerbeur, meuleuse).
