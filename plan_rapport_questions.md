# Plan: PDF « questions / réponses attendues » of every report

Goal (2026-11-27): a coworker checks, report by report, every question the technician is asked and
the answer expected. Content only, no screenshots, plain layout.

## Decisions
- **Which reports**: the 12 active forms of the rapports platform (local rapports DB = the JSON files, same
  question counts): the 3 « Rapport d'expertise V2 » (démontage, montage, complet), the assembly report
  RASSN-02, and the 8 quality forms (4 control sheets, 4 quality cases). Not the v1 forms or the
  pont-roulant checklist (not on the platform).
- **Source**: the JSON files that init-server.sh loads (`rapport_v2_*.json`, `forms/workshop/`,
  `forms/quality/`), plus what the wizard adds on top (`reportV2.js`, `expertiseComplet.js`,
  `ReportWizard.jsx`): suggested values, imposed formats, mandatory fields, « + Ajouter une pièce »,
  « Remarques générales ».
- **Language**: French, like the forms.
- **Output**: one PDF with every report (`rapport_questions/questions_reponses_rapports.pdf`) and one PDF
  per report in `rapport_questions/par_rapport/`.

## Steps
- [x] Find the reports and their questions (JSON + wizard rules)
- [x] Write `rapport_questions/generer_questions.py` (reportlab, like `rapport_ecrans/generer_rapport.py`)
- [x] Generate the PDFs, check page count and that every question of every form is in them
      (53 pages, 487 questions, none missing)
- [x] Read a few pages back to check the wording (cover, expertise, RASSN-02 checklist, usinage, NC)

## Regenerate
reportlab isn't installed on this Mac's Pythons: `python3 -m venv venv && venv/bin/pip install reportlab`, then

    venv/bin/python rapport_questions/generer_questions.py

## Open points
- Readers are shown only where the form JSON lists `readRoles` (RASSN-02, quality forms); the 3 expertise
  V2 forms don't define them.
- The format hints (`FIELD_FORMATS` in reportV2.js) are looked up by label, so RASSN-02 « N° d'opération »
  and « Type » also show the expertise examples (WO-RO-055xxx, OTC125-43 imposed). The PDF shows what the
  app does; the coworker may flag it.
