# Plan: the pump list (brands and types) in the expertise report

Started 3 December 2026. Source: `~/Desktop/documind-rapports/liste_des_pompes.xlsx` (Mohammed Zaref's list, sheet
« Liste des pompes »: 371 rows, « Marque de pompe » / « Type de pompe »). Decision 19 of the meeting of 30/11: the pump
type and its manufacturer are chosen in a search field, from the list provided, which may include other
manufacturers' pumps.

What the user asked: the list is the **starting point** of the manufacturers and pump types offered when the manager
fills the report's « Informations générales » (when he sends the task); **a new manufacturer or type he enters is added
to the list**.

## Design

- **A table, `pump_catalog`**: one row per manufacturer + type, where it comes from (`LISTE_PHOVA` for the spreadsheet,
  `MANAGER` for one he added), who added it and when. A key in lower case, spaces collapsed, makes « FLOWSERVE » and
  « Flowserve » one manufacturer, and the same type written twice one row.
- **The spreadsheet, as a file of the backend** (`backend/src/main/resources/catalog/pompes.csv`, made from the
  xlsx): loaded when the backend starts, adding only the rows it doesn't have yet. Safe on every start, never removes
  what managers added; no manual step on the server.
- **Manufacturers' spelling**: one per manufacturer, the list's most used one (« FLOWSERVE », « SULZER »,
  « Sulzer / Ensival »…); a new one keeps the manager's spelling.
- **Types are kept as written**: « LC250-430 », « LC250/430 » and « LC250_430 » stay three rows (they may be different
  references; merging them is PHOVA's call).
- **`GET /api/v1/pump-catalog`**: the manufacturers and the types (each with its manufacturer), for any signed-in user.
- **Learning**: when the manager sends an expertise report with « Fabricant » and/or « Type » filled in
  (TaskService.createNewTask), a pair the list doesn't know is added (source `MANAGER`). Only the manager's entries
  update the list.
- **The manager's form** (`AssignTask.jsx`): « Fabricant » and « Type » become search fields fed by the list. The types
  shown follow the manufacturer chosen; choosing a type fills in its manufacturer when it has only one. A value the
  list doesn't have is accepted and said so: « Nouveau : sera ajouté à la liste ».
- **The technician's form** (`ReportWizard.jsx`): when the manager left them blank, the same two fields offer the same
  list (read only: the technician's entries don't update it). The « Type » format tidy-up (OTC125-43) no longer
  changes a type the list has.

## Steps

- [x] `pompes.csv` from the xlsx (brands normalised, exact duplicates removed), counts checked
- [x] Entity, repository, `PumpCatalogService` (list, learn, load at start), endpoint
- [x] `TaskService.createNewTask`: the manager's new manufacturer / type go into the list
- [x] `AssignTask.jsx`: search fields for « Fabricant » and « Type »
- [x] `ReportWizard.jsx`: the same list for the technician when the manager left them blank
- [x] Tests: the loading (idempotent, case-insensitive), the learning, the endpoint; front build + lint
- [x] e2e: the list offered, a new type added by the manager, offered next time
- [x] SERVER_SETUP.md: the list loads itself at start; how to give PHOVA's next version of it

## Not included

- The sheet « liste des fluides » (8 fluids) — same mechanism, ready to add if wanted.
- Cleaning the list's notation variants (« / », « - », « _ ») — PHOVA's call.
