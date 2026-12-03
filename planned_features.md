# Planned features

The gaps found on 2026-11-21 by reading the code, in priority order. Add new entries at the top of their
section. When an entry is done, mark it **done** with the date instead of deleting it.

**Already in place (2026-11-21):**
- The assistant over the manuals, which records the technician's verdict on each answer.
- Alerts with the on-site check (levée de doute).
- Tasks with timing, and the technician profile.
- The 20-step workshop loop.
- Expertise and assembly reports as PDFs, checked by QR code.
- Quality forms as tickets that can be finished later.
- Quotes, and the database backup script.

## Before the 30 Nov 2026 delivery

- **Restrict form creation to admins.** `makeNewForm` (`POST /api/v1/forms/NewForm`) in
  [CheckListController.java](backend/src/main/java/com/docuMind/backend/controller/CheckListController.java) has no
  `@PreAuthorize`, so any logged-in user, technicians included, can create forms. `@EnableMethodSecurity` is now on
  `SecurityConfig`, so the delete-user half of the [TODO_LATER.md](TODO_LATER.md) note is fixed. Only this half is
  still open.
  - Fix: add `@PreAuthorize("hasRole('ADMIN')")` on `makeNewForm`.
  - Check: a form posted as an admin gets 201, as a technician 403.
- **Open items from [toAdd.md](toAdd.md)** (not checked again on 2026-11-21):
  - « Générer le dossier final » shows for PROJECT_LEAD before the intervention reaches the DOSSIER_FINAL step.
  - Clicking a task should open its own page, showing only the actions of the viewer's role.
  - On « envoyer en atelier », Sales enters the client number, and it is added to the dossier.

## Next features, in order

1. **Notifications.** **Built 2026-11-21**, not yet tried on the live stack ([plan](plan_notifications_registry_stock_signatures.md)). There are none in the code: no email, push, SSE or WebSocket. In the workshop loop each of the
   20 steps passes to another role, and a step waits until that person opens their Atelier page.
   - First: an unread count per role in the app, and an email when a step lands in a role's queue.
   - Then: push notifications on the phone for technicians (new task, alert to check on site).
   - Also asked in toAdd.md, for every role (technicien, sales, etc).
2. **Planned (preventive) maintenance.** `TaskType.PREVENTIVE` exists, but nothing creates tasks on a schedule: there
   is no `@Scheduled` job in the backend. Planned maintenance is one of the features the team agreed on 2026-10-16.
   - A maintenance plan per pump, every N days or N running hours, with the checklist to use.
   - A daily job that creates the tasks, plus an alert when a planned task is overdue.
3. **Pump and client records.** **Built 2026-11-21**, not yet tried on the live stack ([plan](plan_notifications_registry_stock_signatures.md)). `PumpModel` holds only an id, a type and its manuals, and a task's `equipmentId` is
   free text. There is no client entity.
   - Pump: serial number, site (Jorf / Safi), client, running hours, installation date.
   - Client: number, name, contacts, sites.
   - Interventions, quotes, complaints and certificates point to a real pump and client, so the pump history and
     a client's file come from the data.
4. **Spare-parts stock.** **Built 2026-11-21**, not yet tried on the live stack ([plan](plan_notifications_registry_stock_signatures.md)). The STOREKEEPER's « Sortie des pièces » step and the PROJECT_LEAD's « Disponibilité PDR »
   step are only Valider / Refuser. Neither has stock data behind it.
   - Parts with quantities in stock.
   - Parts reserved against the quote's lines when the client accepts the quote, and taken out at
     « Sortie des pièces ».
   - A warning when a part runs low.
5. **Maintenance KPIs from data already stored.** `TaskEvent` and `InterventionEvent` are timestamped, so these can be
   computed without new data entry:
   - Mean time to repair, and mean time between failures, per pump and per pump model.
   - Time spent in each workshop step and with each role, to show where the loop gets stuck.
   - The dashboard's KPI row (`KpiRail` in [Overview.jsx](my-react-app/src/dashboard/Overview.jsx)) reads mostly
     from the fleet simulator today.
6. **Signatures on the PDFs.** **Built 2026-11-21**, not yet tried on the live stack ([plan](plan_notifications_registry_stock_signatures.md)). The « Visa » / « Date et signature » boxes are empty. Sign when a report is sent and
   when it is approved, and include the signatures in the report's fingerprint. Needed before clients receive
   certificates (also in [improve_forms.md](improve_forms.md)).
7. **Filling forms offline.** Drafts are saved on the server, so a technician needs a connection on site. An
   installable web app (PWA) could keep the form and its photos on the phone and send them when the connection is
   back (also in improve_forms.md).

## Later (already tracked elsewhere)

- **A form builder** for managers, to replace the Postman POST and manual SQL `UPDATE` (improve_forms.md).
- **The quality case workflow** for NC, customer and supplier complaints and derogations: numbered cases with
  status, history and linked cases (improve_forms.md).
- **Phase B of the assistant's feedback loop:** technicians' corrections, once approved by an expert, become chunks
  the assistant can retrieve ([FEEDBACK.md](FEEDBACK.md)). Phase A, capturing the verdicts, is done.
- **Live pump data** in place of [fleetSimulator.js](my-react-app/src/fleetSimulator.js). It depends on the sensor
  data (WS2). The simulator already uses the reading format proposed for the twin, so only its data source should
  change.

## Tests

The backend has 9 test files and the frontend none. Add one end-to-end test that walks an intervention through
all 20 workshop steps, from COMPLETER_DEMANDE to FACTURATION, including one Renvoyer and one Refuser. The loop is
the part most likely to break as it changes.
