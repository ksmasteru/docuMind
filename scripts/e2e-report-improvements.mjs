#!/usr/bin/env node
// The report improvements of the meetings of 30/11–02/12/2026 (plan_ameliorations_rapports_2026-12.md), end to end
// through the API: the manager fills an expertise report's « Informations générales » when he sends it, the
// technician's report (mandatory fields, one value per geometric check, NA, a renamed part), the PDF's name, the
// manager's own version of the report before and after validating it, the forms' new shape, the list of pumps.
//
//   BASE_URL=http://localhost:8080 MANAGER_EMAIL=manager@phova.com MANAGER_PASSWORD=… node scripts/e2e-report-improvements.mjs
//
// On an empty test database, ADMIN_KEY (the backend's) lets it create the admin, the manager and the forms itself:
//   BASE_URL=http://localhost:18080 ADMIN_KEY=… node scripts/e2e-report-improvements.mjs
//
// IT WRITES TEST DATA: a technician account (e2e.…@test.local), tasks and reports. Run it against a test server or
// a copy of the database, never the production one. Node 18 or later, no dependency.
// Exit code: 0 when every check passes, 1 otherwise.
import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";

const BASE = (process.env.BASE_URL ?? "http://localhost:8080").replace(/\/$/, "");
const ROOT = fileURLToPath(new URL("..", import.meta.url));
const stamp = Date.now().toString(36);
const today = new Date().toISOString().slice(0, 10);

let pass = 0, fail = 0;
const ok = (cond, what, extra = "") => { if (cond) { pass++; console.log("  ✓", what); } else { fail++; console.log("  ✗", what, extra); } };
const section = (title) => console.log(`\n${title}`);

const call = async (token, method, path, body) => {
  const r = await fetch(BASE + path, {
    method,
    headers: { "Content-Type": "application/json", ...(token && { Authorization: `Bearer ${token}` }) },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const type = r.headers.get("content-type") ?? "";
  if (type.includes("pdf")) return { status: r.status, pdf: Buffer.from(await r.arrayBuffer()), disposition: r.headers.get("content-disposition") ?? "" };
  const text = await r.text();
  let data; try { data = JSON.parse(text); } catch { data = text; }
  return { status: r.status, data };
};
const login = async (email, password) => (await call(null, "POST", "/api/auth/login", { email, password })).data?.accessToken;
const msg = (r) => (typeof r.data === "object" && r.data ? r.data.message ?? r.data.error ?? JSON.stringify(r.data).slice(0, 200) : String(r.data).slice(0, 200));

// a small valid PNG, as a photo
const png = async () => {
  const { deflateSync } = await import("node:zlib");
  const table = Array.from({ length: 256 }, (_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
  const crc = (buf) => { let c = 0xffffffff; for (const b of buf) c = table[(c ^ b) & 0xff] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
  const chunk = (type, data) => { const len = Buffer.alloc(4); len.writeUInt32BE(data.length); const body = Buffer.concat([Buffer.from(type), data]); const sum = Buffer.alloc(4); sum.writeUInt32BE(crc(body)); return Buffer.concat([len, body, sum]); };
  const size = 64, row = Buffer.concat([Buffer.from([0]), Buffer.alloc(size * 3, 0x88)]);
  const header = Buffer.alloc(13); header.writeUInt32BE(size, 0); header.writeUInt32BE(size, 4); header[8] = 8; header[9] = 2;
  return Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]), chunk("IHDR", header),
    chunk("IDAT", deflateSync(Buffer.concat(Array.from({ length: size }, () => row)))), chunk("IEND", Buffer.alloc(0))]);
};
const upload = async (token, equipment) => {
  const form = new FormData();
  form.append("image", new Blob([await png()], { type: "image/png" }), "photo.png");
  form.append("equipementId", equipment);
  const r = await fetch(BASE + "/api/v1/images", { method: "POST", headers: { Authorization: `Bearer ${token}` }, body: form });
  return (await r.json()).imageId;
};

// ------------------------------------------------------------------------------------------------
section("0. Accounts and forms");
let MANAGER = process.env.MANAGER_EMAIL, MANAGER_PASSWORD = process.env.MANAGER_PASSWORD;
if (process.env.ADMIN_KEY && !MANAGER) {
  // an empty test database: the admin, a manager and the forms, as scripts/init-server.sh would
  const admin = { email: `admin.${stamp}@test.local`, password: "admin-mdp-123" };
  let r = await call(null, "POST", "/api/auth/register-admin", { admin_key: process.env.ADMIN_KEY, name: "Admin", ...admin });
  ok(r.status === 200, "the admin is created", `${r.status} ${msg(r)}`);
  const A = await login(admin.email, admin.password);
  MANAGER = `manager.${stamp}@test.local`; MANAGER_PASSWORD = "manager-mdp-123";
  // an account with its role: the admin's endpoint scripts/init-server.sh uses
  r = await call(A, "POST", "/api/auth/register_manager", { name: "Responsable atelier", email: MANAGER, password: MANAGER_PASSWORD, role: "MANAGER" });
  ok(r.status === 200, "a manager is created", `${r.status} ${msg(r)}`);
  for (const file of ["forms/workshop/rapport_v2_complet.json", "forms/workshop/RASSN-02_rapport_assemblage_pompe.json"]) {
    r = await call(A, "POST", "/api/v1/forms/", JSON.parse(readFileSync(ROOT + file, "utf8")));
    ok(r.status === 201 || r.status === 409, `form ${file}`, `${r.status} ${msg(r)}`);
  }
}
if (!MANAGER || !MANAGER_PASSWORD) {
  console.error("MANAGER_EMAIL and MANAGER_PASSWORD are required, or ADMIN_KEY on an empty test database (see the top of this file).");
  process.exit(2);
}
const M = await login(MANAGER, MANAGER_PASSWORD);
ok(!!M, "the manager signs in");
if (!M) process.exit(1);
const tech = { firstName: "Élodie", lastName: `Essai ${stamp}`, worksite: "Safi", email: `e2e.${stamp}@test.local`, password: "premier-mdp-1" };
let r = await call(M, "POST", "/api/v1/team/technicians", tech);
const T = await login(tech.email, tech.password);
ok(r.status === 201 && !!T, "a technician of his team", `${r.status} ${msg(r)}`);
const tech2 = { ...tech, firstName: "Bilal", email: `e2e2.${stamp}@test.local` };
await call(M, "POST", "/api/v1/team/technicians", tech2);
const T2 = await login(tech2.email, tech2.password);

r = await call(M, "GET", "/api/v1/forms/options?for=task"); // the report platform's « a manager assigns any report »
const forms = r.data?.FormItem ?? [];
const expertiseForm = forms.find((f) => f.title === "Rapport d'expertise V2 (complet)") ?? forms.find((f) => /Rapport d'expertise V2/i.test(f.title));
const assemblyForm = forms.find((f) => /^Rapport d'assemblage pompe/i.test(f.title));
ok(!!expertiseForm, "an expertise report is offered to the manager", forms.map((f) => f.title).join(" | "));
if (!expertiseForm) { console.log(`\n${pass} passed, ${fail} failed`); process.exit(1); }

// ------------------------------------------------------------------------------------------------
section("1. The forms' new shape");
const template = (await call(M, "GET", `/api/v1/forms/inspectionForm/${expertiseForm.id}`)).data;
const Q = (label) => template.questions.find((q) => q.labelFr === label);
const matricule = Q("Informations générales : Matricule / N° de série");
const fabricant = Q("Informations générales : Fabricant");
const commande = Q("Informations générales : N° de commande / OT");
const client = Q("Informations générales : Client");
const equipmentQ = template.questions.find((q) => q.options?.meta === "equipment");
const dateQ = template.questions.find((q) => q.options?.meta === "inspectionDate");
ok(!!matricule && matricule.options?.required === true, "« Matricule / N° de série », mandatory");
ok(fabricant?.options?.required === true, "« Fabricant », mandatory");
ok(!!commande, "« N° de commande / OT »");
const geometric = template.questions.filter((q) => q.answerType === "MEASURE" && q.labelFr.startsWith("Contrôles géométriques > "));
ok(geometric.length > 0 && geometric.every((q) => q.options?.maxReadings === 1), "every geometric check takes one value", `${geometric.length}`);
ok(template.questions.some((q) => q.labelFr.startsWith("Pièces à changer : ")) && !template.questions.some((q) => q.labelFr.startsWith("Synthèse des pièces")),
  "« Synthèse des pièces » is « Pièces à changer »");
if (assemblyForm) {
  const assembly = (await call(M, "GET", `/api/v1/forms/inspectionForm/${assemblyForm.id}`)).data;
  const last = [...assembly.questions].sort((a, b) => a.position - b.position).slice(-2).map((q) => q.labelFr);
  ok(last.every((l) => l.startsWith("Pompe assemblée : ")), "the assembly report ends with the assembled pump's photo", last.join(" | "));
}

// ------------------------------------------------------------------------------------------------
section("2. The manager fills the « Informations générales » when he sends the task");
const PUMP = `E2E-${stamp}`.toUpperCase();
const order = (prefill) => ({ title: `E2E expertise ${stamp}`, taskType: "CORRECTIVE", priority: "NORMAL", templateId: template.id,
  technicianEmail: tech.email, equipmentId: PUMP, instructions: null, dueDate: null, prefill });
const partComment = template.questions.find((q) => q.labelFr.startsWith("Inspection des pièces > ") && q.answerType === "TEXT");
r = await call(M, "POST", "/api/v1/task/new", order({ [partComment.id]: "pas une info générale" }));
ok(r.status === 400, "a part's field is refused", `${r.status} ${msg(r)}`);
const prefill = { [client.id]: "OCP S.A", [matricule.id]: "11251130", [fabricant.id]: "FLOWSERVE", [commande.id]: "WO-RO-055214", [equipmentQ.id]: PUMP };
r = await call(M, "POST", "/api/v1/task/new", order(prefill));
const taskId = r.data?.id;
ok(r.status === 201 && !!taskId, "the task is sent with them", `${r.status} ${msg(r)}`);
r = await call(T, "GET", `/api/v1/task/${taskId}/prefill`);
ok(r.status === 200 && r.data[matricule.id] === "11251130" && r.data[commande.id] === "WO-RO-055214", "the technician gets them", JSON.stringify(r.data));
r = await call(T2, "GET", `/api/v1/task/${taskId}/prefill`);
ok(r.status === 403, "another technician doesn't", `${r.status}`);

// ------------------------------------------------------------------------------------------------
section("3. The technician's report");
await call(T, "POST", `/api/v1/task/${taskId}/start`);
const photo = await upload(T, PUMP);
const corps = template.questions.find((q) => q.labelFr === "Inspection des pièces > Corps de pompe : Photos");
const [geo1, geo2] = geometric;
const dimensional = template.questions.find((q) => q.answerType === "MEASURE" && q.labelFr.startsWith("Contrôles dimensionnels > ") && q.labelFr.endsWith(" : X"));
const values = (extra = {}) => template.questions.map((q) => {
  const v = { [client.id]: "Client tapé par le technicien", [dateQ.id]: today, [equipmentQ.id]: PUMP,
    [corps.id]: JSON.stringify([{ imageId: photo, title: "Vue d'ensemble", comment: "" }]),
    [geo1.id]: JSON.stringify({ readings: [0.12] }), [geo2.id]: JSON.stringify({ readings: [], na: true }),
    [dimensional.id]: JSON.stringify({ readings: [], na: true }), ...extra }[q.id];
  return { itemId: q.id, value: v ?? "", comment: null };
});
const body = (extra = {}, more = {}) => ({ templateId: template.id, taskId, equipment: PUMP, inspectionDate: today, remarks: null,
  answers: values(extra), extraParts: [], partNames: { "Inspection des pièces > Corps de pompe": "Corps de volute" }, ...more });

r = await call(T, "POST", "/api/v1/submissions", body({ [geo1.id]: JSON.stringify({ readings: [0.12, 0.13] }) }));
ok(r.status === 400, "two values for a geometric check are refused", `${r.status} ${msg(r)}`);
r = await call(T, "POST", "/api/v1/submissions", body({ [geo2.id]: JSON.stringify({ readings: [0.1], na: true }) }));
ok(r.status === 400, "a value and NA at once are refused", `${r.status} ${msg(r)}`);
r = await call(T, "POST", "/api/v1/submissions", body({}, { partNames: { "Inspection des pièces > Pièce inconnue": "x" } }));
ok(r.status === 400, "renaming a part the form doesn't have is refused", `${r.status} ${msg(r)}`);
r = await call(T, "POST", "/api/v1/submissions", { ...body({ [matricule.id]: "", [fabricant.id]: "" }), taskId: undefined });
ok(r.status >= 400 && /obligatoire/.test(msg(r)), "outside a task, a blank « Matricule / N° de série » is refused", `${r.status} ${msg(r)}`);
// within the task the manager's values are imposed, whatever was sent for them
r = await call(T, "POST", "/api/v1/submissions", body({ [matricule.id]: "", [fabricant.id]: "" }));
const v1 = r.data?.id;
ok(r.status === 201 && !!v1, "the report is sent", `${r.status} ${msg(r)}`);

r = await call(M, "GET", `/api/v1/submissions/${v1}`);
const row = (report, label) => report.answers.find((a) => a.labelFr === label);
ok(row(r.data, "Informations générales : Client")?.value === "OCP S.A", "the manager's client, not the one the technician typed",
  row(r.data, "Informations générales : Client")?.value);
ok(row(r.data, "Informations générales : Matricule / N° de série")?.value === "11251130", "the manager's matricule");
ok(r.data.answers.some((a) => a.labelFr === "Inspection des pièces > Corps de volute : Photos"), "the part shows under its new name");
ok(r.data.answers.find((a) => a.labelFr === geo2.labelFr)?.value === "NA", "the measure marked NA reads « NA »");

// ------------------------------------------------------------------------------------------------
section("4. The PDF's name");
r = await call(M, "GET", `/api/v1/submissions/${v1}/manage`);
ok(r.status === 200 && r.data.manager && r.data.editable && /^Rapport d'expertise pompe - /.test(r.data.defaultPdfName),
  "the manager may name it and rewrite the report; a default name", JSON.stringify(r.data));
r = await call(T, "PUT", `/api/v1/submissions/${v1}/pdf-name`, { name: "pirate" });
ok(r.status === 403, "the technician may not name it", `${r.status}`);
r = await call(M, "PUT", `/api/v1/submissions/${v1}/pdf-name`, { name: "Expertise pompe Safi / client.pdf" });
ok(r.status === 200 && r.data.pdfName === "Expertise pompe Safi client", "the manager names it (no « / », no « .pdf »)", JSON.stringify(r.data));
r = await call(M, "GET", `/api/v1/submissions/${v1}/pdf`);
ok(r.status === 200 && r.pdf?.length > 1000 && /Expertise%20pompe%20Safi%20client\.pdf/.test(r.disposition), "the PDF downloads under that name", r.disposition);

// ------------------------------------------------------------------------------------------------
section("5. The manager's version, before and after validating it");
r = await call(T, "GET", `/api/v1/submissions/${v1}/edit`);
ok(r.status === 403, "the technician can't rewrite it", `${r.status}`);
r = await call(M, "GET", `/api/v1/submissions/${v1}/edit`);
ok(r.status === 200 && r.data.partNames?.["Inspection des pièces > Corps de pompe"] === "Corps de volute", "the manager gets it as stored", `${r.status}`);
const stored = r.data;
const editBody = (changes) => ({ templateId: template.id, equipment: PUMP, inspectionDate: today, remarks: "Revu par le manager",
  answers: stored.answers.map((a) => ({ itemId: a.itemId, value: changes[a.itemId] ?? a.value ?? "", comment: a.comment })),
  extraParts: [], partNames: stored.partNames });
r = await call(M, "POST", `/api/v1/submissions/${v1}/edit`, editBody({ [geo1.id]: JSON.stringify({ readings: [0.09] }) }));
const v2 = r.data?.id;
ok(r.status === 201 && v2 && v2 !== v1, "a new version is saved", `${r.status} ${msg(r)}`);
r = await call(M, "GET", `/api/v1/submissions/${v1}/manage`);
ok(r.data?.editable === false && /plus récente/.test(r.data?.notEditable ?? ""), "the technician's version can't be rewritten any more", JSON.stringify(r.data));
r = await call(M, "GET", `/api/v1/submissions/${v2}/manage`);
ok(r.data?.editedBy && r.data?.pdfName === "Expertise pompe Safi client", "the new one says who wrote it, and keeps the PDF's name", JSON.stringify(r.data));
r = await call(M, "GET", `/api/v1/submissions/${v1}`);
ok(r.data.answers.find((a) => a.labelFr === geo1.labelFr)?.value?.startsWith("0,12"), "the technician's version is unchanged");
r = await call(M, "GET", `/api/v1/submissions/${v2}`);
ok(r.data.answers.find((a) => a.labelFr === geo1.labelFr)?.value?.startsWith("0,09") && r.data.inspector === `${tech.firstName} ${tech.lastName}`,
  "the new one has the manager's value, still written by the technician", `${r.data.inspector}`);
ok(r.data.review?.state === "PENDING" && r.data.review.trail.some((s) => s.what === "Rapport modifié par le manager"),
  "it waits for validation; the history says the manager rewrote it", JSON.stringify(r.data.review?.trail?.map((s) => s.what)));

r = await call(M, "POST", `/api/v1/task/${taskId}/approve`);
ok(r.status < 300, "the manager validates it", `${r.status} ${msg(r)}`);
r = await call(M, "POST", `/api/v1/submissions/${v2}/edit`, editBody({ [geo1.id]: JSON.stringify({ readings: [0.08] }) }));
const v3 = r.data?.id;
ok(r.status === 201 && !!v3, "rewritten again after validation", `${r.status} ${msg(r)}`);
r = await call(M, "GET", `/api/v1/submissions/${v3}`);
ok(r.data.review?.state === "APPROVED" && r.data.review.trail.some((s) => s.what === "Rapport modifié et validé par le manager"),
  "the version written after validation is validated by that edit", JSON.stringify(r.data.review));
r = await call(M, "GET", `/api/v1/submissions/${v3}/pdf`);
ok(r.status === 200 && r.pdf?.length > 1000, "its PDF can be downloaded any time");
r = await call(T, "POST", `/api/v1/submissions/${v3}/edit`, editBody({}));
ok(r.status === 403, "a technician can't write a version", `${r.status}`);

// ------------------------------------------------------------------------------------------------
section("6. The list of pumps (liste_des_pompes.xlsx): offered, and what the manager enters added to it");
r = await call(T, "GET", "/api/v1/pump-catalog");
ok(r.status === 200 && r.data.pumps?.length >= 371 && r.data.pumps.some((p) => p.manufacturer === "FLOWSERVE" && p.type === "LC250-430")
  && !r.data.manufacturers.includes("Flowserve"), "PHOVA's list is offered, one spelling per manufacturer", `${r.status} ${r.data?.pumps?.length}`);
const before = r.data.pumps.length;
const newType = `E2E-${stamp}`.toUpperCase();
const typeQ = Q("Informations générales : Type");
r = await call(M, "POST", "/api/v1/task/new", { ...order({ [fabricant.id]: "Flowserve", [typeQ.id]: newType }), title: `E2E liste ${stamp}` });
ok(r.status === 201, "a task with a type the list doesn't have", `${r.status} ${msg(r)}`);
const pumpTask = r.data?.id;
r = await call(M, "GET", "/api/v1/pump-catalog");
ok(r.data.pumps.some((p) => p.manufacturer === "FLOWSERVE" && p.type === newType) && r.data.pumps.length === before + 1,
  "it is in the list now, under the list's spelling of the manufacturer", `${r.data.pumps.length} vs ${before}`);
r = await call(M, "POST", "/api/v1/task/new", { ...order({ [fabricant.id]: "FLOWSERVE", [typeQ.id]: newType.toLowerCase() }), title: `E2E liste bis ${stamp}` });
const again = r.data?.id;
r = await call(M, "GET", "/api/v1/pump-catalog");
ok(r.data.pumps.length === before + 1, "entered again, whatever its case: not twice");
const maker = `Fabricant E2E ${stamp}`;
r = await call(M, "POST", "/api/v1/task/new", { ...order({ [fabricant.id]: maker }), title: `E2E fabricant ${stamp}` });
const makerTask = r.data?.id;
r = await call(M, "GET", "/api/v1/pump-catalog");
ok(r.data.manufacturers.includes(maker) && r.data.pumps.length === before + 1, "a new manufacturer alone joins the manufacturers", JSON.stringify(r.data.manufacturers.slice(-3)));
for (const t of [pumpTask, again, makerTask].filter(Boolean)) await call(M, "POST", `/api/v1/task/${t}/cancel`, { comment: "Fin du test." });

console.log(`\n${pass} passed, ${fail} failed`);
console.log(`(last version: ${v3})`);
process.exit(fail ? 1 : 0);
