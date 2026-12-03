# Plan: designed PDF of the compte rendu (expertise + assemblage)

Started 1 December 2026. The Claude Doc export of « Compte rendu — Réunions rapports d'expertise et d'assemblage
pompe » is plain. Goal: the same content as a polished PDF, in the style of the PV of 23/11
(`~/Desktop/presentation/PV_Suivi_Digitalisation_Rapports_Service_23-11-2026.pdf`) and PHOVA's palette
(`plan_report_phova_style.md`).

## Design decisions

- **Layout from the PV of 23/11:** kicker, big title, info band, numbered sections « 01 / … », dark table
  headers, footer « Compte rendu de réunion • 01.12.2026 » with page numbers.
- **PHOVA palette and fonts:** navy `#1c2345`, light blue `#25a7e0`, tiles `#f0fafe`, grey `#848484`;
  Poppins (bundled in `backend/src/main/resources/fonts`) for titles, Arial for text; PHOVA logo from
  `static/report/phova-logo.png`.
- **Content:** exactly the doc's content, no additions. The info band shows the two meetings (no participants,
  removed earlier). Teams are shown as small tags in the action table (Service, Manufacturing, Hicham).
- **Diagrams:** the two doc diagrams (circuit OF → rapport global, cycle de vie d'une tâche) redrawn as inline SVG
  in the same colours.
- **Rendering:** HTML in the session scratchpad, printed to A4 PDF with headless Chrome (`@page` margin boxes for
  page numbers). Output: `~/Desktop/presentation/Compte rendu — Rapports d'expertise et d'assemblage pompe.pdf`.
  The old plain export stays until the user says to delete it.

## Steps

- [x] Write the HTML (cover band, synthèse with key figures, points principaux + circuit, plan d'actions,
      décisions retenues + cycle de vie)
- [x] Print to PDF with headless Chrome
- [x] Render the pages to PNG and check them (overflow, page breaks, fonts)
- [x] Adjust and re-print: removed a forced page break (left page 2 nearly empty), widened the theme column
      (« NON-CONFORMITÉ » wrapped), tighter table rows, expertise table kept on one page → 4 pages

## Result (1 December 2026)

`~/Desktop/presentation/Compte rendu — Rapports d'expertise et d'assemblage pompe.pdf`, 4 pages A4:
1. header, 01 Réunions (two meeting cards + prochaine revue), 02 Synthèse (key figures 2 · 3 · 9 · 23),
   03 Points principaux (three cards);
2. circuit diagram, 04 Plan d'actions (two groups, team tags), start of 05;
3. décisions 4–15 (15 highlighted « Point important »), cycle de vie diagram;
4. rapport d'expertise, décisions 16–23 (20 tagged « À l'essai »).

## Reusable kit (2 December 2026)

The user asked to keep this design for every future report. Saved as `~/Desktop/presentation/design-phova/`:

- [x] `phova-report.css`: the design, with the fixes above, footer text and fonts as placeholders
- [x] `skeleton.html`: a starter page with every component (info cards, key figures, numbered cards, diagram,
      action table with groups and tags, decision table with « Point important » and « À l'essai »)
- [x] `examples/compte-rendu-30-11-et-01-12-2026.html`: this compte rendu as the worked example
- [x] `build.py` (+ `pages.js`): inlines CSS, Poppins and logo, prints A4 with Chrome, `--pages` saves PNGs
- [x] `assets/`: Poppins Regular/SemiBold/Bold + OFL licence, PHOVA logo
- [x] `README.md`: how to use, palette, rules learned
- [x] Test: the example rebuilds to the same 4-page PDF (same size; only the timestamp differs); the skeleton
      renders on 2 pages
- [x] Memory note so future sessions use the kit for reports

## Note

The designed PDF is a snapshot: later edits to the Claude Doc don't flow into it; re-run the print after changes.
