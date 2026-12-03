# Plan: notifications, pump & client records, spare-parts stock, signatures

Features 1, 3, 4 and 6 of [planned_features.md](planned_features.md), asked on 2026-11-21.
Built in that order: the stock's low-stock warning uses the notifications.

**Decisions (user, 2026-11-21):**
- Signatures: each person draws theirs once in « Mon compte ». It is stamped on every report they send
  or approve. Changing it later never changes a report already signed.
- Stock: step 12 « Disponibilité PDR » shows what is short but can be validated. Step 13
  « Sortie des pièces » can't be validated until stock covers every reserved part.
- E-mail: built, but off until an SMTP account is set in `.env`. In-app notifications work at once.

**Out of scope here:** push notifications on the phone (the mobile app isn't in this repo; it can call
the same API later), signatures on the check reports (levée de doute), the quote statuses SENT / ACCEPTED
(still never set, as before).

---

## 1. Notifications

### Design
- **`Notification`** (table `notification`): one row per recipient.
  - Fields: `recipientEmail`, `kind` (TASK, REVIEW, WORKSHOP, STOCK, INFO), `title`, `body`, `link` (the web
    page to open), `createdAt`, `readAt`.
  - A role's queue (« étape 13 à traiter ») goes to every user of that role, so each person keeps their own
    read state.
- **Where they come from:** the task and intervention history rows (`TaskEvent`, `InterventionEvent`) that
  every action already writes.
  - Each row is published as a Spring event when it is saved (`@DomainEvents`).
  - `NotificationService` turns each one into notifications after the action's transaction commits
    (`@TransactionalEventListener(AFTER_COMMIT)`, in a new transaction). A failed notification can never
    undo the user's action, and `TaskService` / `InterventionService` need no new calls.
- **Who gets what:**

  | Event | Recipient |
  |---|---|
  | task created by someone else (order, check, workshop task) | the technician |
  | technician starts a check himself | his manager |
  | task given to another technician | the new technician |
  | task declined / blocked (field tasks) | the manager |
  | report sent (field tasks) | the manager (review); a check report: the alert |
  | report approved / sent back / rejected, task cancelled | the technician |
  | intervention reaches a step « À traiter » or « À corriger » | every user of the step's role, except who did it |
  | intervention finished or cancelled | who launched it (manager or Sales) |
  | part falls to its minimum (feature 4) | every STOREKEEPER |

  A workshop task's declined / sent events are not sent twice: the intervention's own event already reaches
  the Workshop Lead's queue.
- **E-mail:** `NotificationMailer` sends each notification by e-mail, in the background, only when
  `SPRING_MAIL_HOST` is set (Spring Boot then creates the mail sender). The link in the e-mail is
  `FRONT_END_URL` + the page. The mail health check is turned off so a down SMTP server never makes
  `/actuator/health` (used by init-server.sh) fail.
- **API:**
  - `GET /api/v1/notifications` returns the caller's 50 newest.
  - `GET /api/v1/notifications/unread-count`.
  - `POST /api/v1/notifications/{id}/read` and `POST /api/v1/notifications/read-all`.
- **Web:** a bell in both headers (TopBar and the manager's AppShell, next to the alerts bell) with the
  unread count, read every 30 s and when the tab comes back. It opens a list; clicking a line marks it read
  and opens its page.

### Steps
- [x] `pom.xml`: spring-boot-starter-mail
- [x] `model/Notification.java`, `model/enums/NotificationKind.java`, `repository/NotificationRepository.java`
- [x] `@DomainEvents` on `TaskEvent` and `InterventionEvent`
- [x] `services/NotificationService.java` (the rules above), `services/NotificationMailer.java`
- [x] `controller/NotificationController.java`
- [x] `application.properties`: mail defaults, `management.health.mail.enabled=false`
- [x] web: `notifications.js` (polling hook), `NotificationBell.jsx`, in `Layout.jsx` and `AppShell.jsx`

## 3. Pump and client records

### Design
- **`Client`** (table `client`):
  - Fields: `number` (the « numéro client », typed by Sales, unique), `name`, `contactName`, `phone`,
    `email`, `address`, `notes`, `active`.
  - Created and changed by SALES, MANAGER and ADMIN. A client is archived (`active = false`), never deleted.
- **`Pump`** (table `pump`): its id is the equipment code everyone already types (`PHB3-J-07`), so alerts,
  tasks and interventions already point to it by that code.
  - Fields: `model` (PumpType), `serialNumber`, `site`, `clientId`, `installedOn`, `runningHours`, `notes`.
  - Created and changed by MANAGER, ADMIN, SALES and WORKSHOP_LEAD; read by everyone signed in.
- **The link is soft:** a task or intervention may still name an unregistered code, because the simulated
  twin's pumps aren't registered. Each picker offers the registered ones first.
- **Intervention:**
  - New `clientId` column. When Sales picks a client, `client` gets its name, so the reports and the dossier
    keep working as before.
  - A manager sending a registered pump to the workshop: its client is filled in for Sales.
  - Step 1 still needs a client name, as before (à valider: require a registered client?).
- **The dossier's cover** lists « N° client ».
- **API:**
  - `GET/POST /api/v1/clients`, `GET/PUT /api/v1/clients/{id}`. The GET by id returns the client with its
    pumps and its interventions.
  - `GET/POST /api/v1/pumps`, `GET/PUT /api/v1/pumps/{id}`. The existing `/history` is unchanged.
- **Web:**
  - New pages « Clients » (`/clients`, `/clients/:id`) and « Équipements » (`/equipements`).
  - A « Fiche » tab on the manager's pump page.
  - A client picker and a pump list on the workshop request (new request, step 1).
  - Roles: SALES gets Clients + Équipements, MANAGER gets both in the sidebar, WORKSHOP_LEAD and
    PROJECT_LEAD get Équipements.

### Steps
- [x] `model/Client.java`, `model/Pump.java`, repositories, DTOs
- [x] `services/RegistryService.java`, `controller/ClientController.java`, `PumpController` extended
- [x] `Intervention.clientId`, creation / request DTOs, `InterventionDetails` (clientId, clientNumber)
- [x] dossier cover: « N° client »
- [x] web: `registry.js`, `Clients.jsx`, `Equipments.jsx`, the pump page's « Fiche » tab, client picker in
      `WorkshopRequest.jsx` and `WorkshopIntervention.jsx`, `roleTabs.js`, `App.jsx`

## 4. Spare-parts stock

### Design
- **`SparePart`** (table `spare_part`):
  - Fields: `reference` (unique), `designation`, `unit`, `quantityOnHand`, `minQuantity`, `location`,
    `unitPrice` (fills the devis), `active`.
- **`StockReservation`**: the parts an intervention holds, with a status of RESERVED, ISSUED or RELEASED.
- **`StockMovement`**: every change to what is on hand, never edited.
  - Types: RECEIPT (in), ISSUE (out for an intervention), ADJUSTMENT (inventory count).
  - Each row records the quantity before and after.
- **The devis:** a line may name a part of the catalogue (`QuoteLine.partId`). The Chef de projet picks it
  from a list on the devis page, and its price fills the line when the line has none. A line without a part
  stays free text, outside the stock.
- **In the loop** (`InterventionService.perform`):
  - **Step 11 « Accord client sur devis » validated:** the devis' catalogue lines are reserved.
  - **Step 12 « Disponibilité PDR »:** the page lists each reserved part: needed, on hand, reserved by other
    interventions, short. It can be validated even when short.
  - **Step 13 « Sortie des pièces »:** validating it takes the parts out: on hand goes down, an ISSUE
    movement is written, and the reservation becomes ISSUED. It is refused (409, listing what's short) while
    a reserved part has less on hand than needed.
  - **Intervention cancelled:** its reservations are released.
- **Low stock:** when available (on hand − reserved) drops to the minimum or below, every STOREKEEPER is
  notified. Only on the crossing, not on each movement under it.
- **Who:**
  - STOREKEEPER creates parts, receives stock and counts it (adjustments); ADMIN can too.
  - Every staff role except technicians reads the catalogue.
- **API:**
  - `GET/POST /api/v1/stock/parts`, `PUT /api/v1/stock/parts/{id}`.
  - `POST /api/v1/stock/parts/{id}/receipt`, `POST /api/v1/stock/parts/{id}/count` (an inventory count).
  - `GET /api/v1/stock/parts/{id}/movements`.
  - `GET /api/v1/stock/interventions/{id}`: what an intervention holds, for steps 12–13.
- **Web:**
  - A new page « Magasin » (`/magasin`): the catalogue, receipts, counts and history.
  - The STOREKEEPER and PROJECT_LEAD get the tab; the Chef de projet's is read-only.
  - Steps 12 and 13 show the parts instead of « Bientôt disponible ».

### Steps
- [x] `model/SparePart.java`, `StockReservation.java`, `StockMovement.java`, their enums and repositories
- [x] `QuoteLine.partId`, `QuoteLinesDto.Line.partId`, `QuoteDetails.Line` (partId, reference)
- [x] `services/StockService.java`, `controller/StockController.java`
- [x] hooks in `InterventionService.perform` (steps 11, 13, cancel)
- [x] web: `Stock.jsx`, the devis' part picker, the parts panel on steps 12–13 (`WorkshopPendingStep.jsx`)

## 6. Signatures

### Design
- **`UserSignature`** (table `user_signature`): one row per signature a person drew. The row is never
  changed; a new drawing adds a new row.
  - Fields: PNG image, its SHA-256, the date.
  - `User.signatureId` points to the current one.
- **Stamped when the act happens**, so a later drawing never changes an older report:
  - **Report sent:** `CheckListSubmission.authorSignatureId`.
  - **Report approved:** `TaskEvent.signatureId` on the APPROVED row, by the manager or by the Workshop Lead
    at step 9 / 17.
  - **Workshop step validated:** `InterventionEvent.signatureId` on every VALIDATE row. The dossier reads the
    Responsable atelier's and the Chef de projet's from there.
- **Fingerprint (QR code):**
  - A signed report's fingerprint also covers its signature's SHA-256.
  - A report without one is fingerprinted exactly as before, so every report already printed still checks
    as authentic.
- **The PDFs:**
  - Checklist « Visa » box, and the control sheet's « Date & signature » box: the author's signature (the
    reviewer's in the Visa box once the report is validated).
  - v2 expertise / assembly report: « Rédigé par » and « Vérifié par » / « Validation qualité ».
  - Dossier: each « Validation du dossier » box.
  - Without a signature, the box stays as today: name and date.
- **API:**
  - `GET /api/v1/users/me/signature` returns the PNG, or 204 when there is none.
  - `PUT /api/v1/users/me/signature` takes `{ image: "data:image/png;base64,…" }`: a PNG of 200 kB at most.
  - `DELETE /api/v1/users/me/signature`: reports already signed keep theirs.
  - `GET /api/v1/users/me` gains `hasSignature`.
- **Web:** « Mon compte » gets a « Signature » section: the current signature, a pad to draw a new one (mouse,
  finger or stylus), Effacer and Enregistrer.

### Steps
- [x] `model/UserSignature.java`, repository, `services/SignatureService.java`
- [x] `User.signatureId`, `CheckListSubmission.authorSignatureId`, `TaskEvent.signatureId`,
      `InterventionEvent.signatureId`
- [x] stamping: `SubmissionService` (send), `TaskService.approve`, `InterventionService.perform` (VALIDATE)
- [x] `ReportVerification.fingerprint`: the signature's hash when there is one
- [x] PDF data: `SubmissionReport.Signatures`, `ExpertiseReportV2.signatures`, `ExpertiseDossier.Signature.image`
- [x] templates: `submission-report.html`, `control-sheet.html`, `expertise/parts.html`, `expertise-dossier.html`
- [x] `UserController`: the three endpoints, `hasSignature`
- [x] web: `SignaturePad.jsx`, the « Signature » section of `Account.jsx`

## Server

Nothing to run by hand: Hibernate creates the new tables and the new (nullable) columns.
- [x] `forms/server_db_check.sql`: the new enum columns (notification.kind, stock_*.type / status)
- [x] `.env.server.example` + `SERVER_SETUP.md`: the optional `SPRING_MAIL_*` and `MAIL_FROM` keys,
      commented out (Spring Boot switches the mail sender on for a blank `SPRING_MAIL_HOST` too)
- [x] `scripts/init-server.sh`: nothing required (e-mail is optional). Its header now says where to switch
      it on.

## Tests
- [x] unit tests (JUnit, no database, like the existing ones):
  - the fingerprint is unchanged without a signature and changes with one;
  - the signature PNG check;
  - the notification rules;
  - the stock rules (reserve, issue refused when short, release, low-stock crossing);
  - the four PDFs rendered signed and unsigned (SignedPdfTest, previews in backend/target/pdf-preview/).
- [x] `./mvnw test`: 53 tests pass (1 skipped, the RAG eval). `BackendApplicationTests` needs the
      stack's Postgres and Redis: run without them, the whole context builds and only the startup cache
      reset fails on Redis
- [x] `npm run build` in `my-react-app` passes; `npm run lint` shows no new errors
- [ ] **Not done here:** a run of the whole stack. Docker isn't running on this Mac, so the pages and the
      database changes haven't been tried live.
      2026-11-25: §1 (notifications) checked live through the API, 42 / 42, with three fixes to the messages
      (`plan_notifications_both.md`); clients and pumps, stock and signatures still not tried live.

## Notes after building (2026-11-21)

- **Signature size in the PHOVA-design PDFs:** the v2 report's and the dossier's boxes leave 5 mm above the
  « Signature » line, and « Vérifié par » fills its 22 mm text area, so a drawn signature is 4.4 mm tall
  there. A taller signature needs a taller box in the design (`expertise/parts.html`, `.tbox`): à valider.
- **Step 1 still accepts a typed client name** (no registered client): à valider whether to require one.
- **`ExpertiseReportPdfTest`** builds a dossier signature with three values: the record keeps that constructor.
