// A manager fills a task order for one technician and sends it, the mobile app's assign screen.
// Opened from the Technicians page as /assign/:email?name=…&equipement=…, the email identifying the
// technician on the backend; equipement is set when the order was started from a pump, and alerte
// when it answers an alert case: the case then records the order, and the page goes back to it.
//
//   templates ← GET  /api/v1/forms/options?for=task   (every active form: a manager assigns any report; the task
//                                                       lets the technician fill it, whatever roles the form names)
//   questions ← GET  /api/v1/forms/inspectionForm/:id    (an expertise report: its « Informations générales »)
//   pumps     ← GET  /api/v1/pump-catalog                (the manufacturers and types offered; a new one the manager
//                                                         enters is added to the list when the task is sent)
//   send      → POST /api/v1/task/new        (TaskCreationDto → { id }; the manager comes from the token)
//
// An expertise report (« Rapport d'expertise V2 … »): the manager fills its « Informations générales » here (meeting
// of 02/12/2026); they go with the task (prefill) and the technician's form shows them read-only.
import Layout from "./Layout";
import { useEffect, useState } from "react";
import { Link, useNavigate, useParams, useSearchParams } from "react-router-dom";
import { apiClient } from "./apiClient";
import { acceptRequest, linkOrder } from "./alertStore";
import { PRIORITY_LABEL, PRIORITY_STYLE, TASK_TYPES, localIso, serverMessage } from "./managerUtils";
import { RAPPORTS } from "./edition";
import { formatOf, metaQuestion, optionsOf, splitLabel, suggestionsOf } from "./reportV2";
import { SearchField } from "./ReportV2Fields";
import {
    MANUFACTURER_LABEL, TYPE_LABEL, forgetPumpCatalog, isNewManufacturer, isNewType, loadPumpCatalog,
    manufacturerOfType, manufacturerOptions, typeOptions,
} from "./pumpCatalog";

// the expertise reports, whose « Informations générales » the manager fills in (StructuredAnswers.V2_PREFIX)
const isExpertise = (title) => !!title?.trim().toLowerCase().startsWith("rapport d'expertise v2");
const IDENTITY = "Informations générales";

// TaskPriority on the backend, NORMAL being its default
const PRIORITIES = ["LOW", "NORMAL", "HIGH", "URGENT"];

// ChecklistType badges, same wording and colours as the Forms page
const TEMPLATE_TYPES = {
    INSPECTION: { label: "Inspection", style: "bg-[#1A75BC]/10 text-[#1A75BC] dark:bg-[#5BC6E8]/15 dark:text-[#5BC6E8]" },
    PERMIT: { label: "Permis", style: "bg-amber-100 text-amber-800 dark:bg-amber-900/40 dark:text-amber-300" },
};

const inputClass =
    "mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 outline-none transition focus:border-[#1A75BC] focus:ring-2 focus:ring-[#1A75BC]/20 disabled:opacity-60 dark:border-slate-600 dark:bg-slate-900 dark:text-slate-100";

const AssignTask = () => {
    const { email: technicianEmail } = useParams();
    const [searchParams] = useSearchParams();
    const name = searchParams.get("name");
    const alertNumber = Number(searchParams.get("alerte")) || null;
    // ?retour=/technicians/<id>: opened from a technician's page (TechnicianProfile.jsx), the way back
    // goes there. Only that form of path is followed, so the link can't send the manager elsewhere.
    // From an alert (?alerte=), the way back is the alert
    const back = alertNumber ? `/alerts/${alertNumber}`
        : /^\/technicians\/[\w-]+$/.test(searchParams.get("retour") ?? "") ? searchParams.get("retour") : "/technicians";
    // ?demande=<id>: the manager accepts a technician's request to intervene on an alert (AlertDetail.jsx).
    // Sending the form accepts it: the server creates the task for him and links it to the alert
    const requestId = searchParams.get("demande");
    const navigate = useNavigate();

    const [title, setTitle] = useState(searchParams.get("titre") ?? "");
    const [taskType, setTaskType] = useState(null);
    const [priority, setPriority] = useState("NORMAL");
    const [templates, setTemplates] = useState(null); // null while loading
    const [attempt, setAttempt] = useState(0);
    const [templatesError, setTemplatesError] = useState(false);
    const [templateId, setTemplateId] = useState(null);
    const [equipmentId, setEquipmentId] = useState(searchParams.get("equipement") ?? "");
    const [dueDate, setDueDate] = useState(""); // "YYYY-MM-DD", or "" for no deadline
    const [instructions, setInstructions] = useState(searchParams.get("consignes") ?? "");
    const [sending, setSending] = useState(false);
    const [errors, setErrors] = useState([]);
    // an expertise report: its « Informations générales » questions, and what the manager typed (id → value)
    const [identity, setIdentity] = useState(null);     // null: none to fill (another form, or loading)
    const [identityError, setIdentityError] = useState(false);
    const [prefill, setPrefill] = useState({});
    // the list of manufacturers and pump types (pumpCatalog.js); null until loaded, or when it couldn't be
    const [catalog, setCatalog] = useState(null);

    const chosen = templates?.find((t) => t.id === templateId) ?? null;
    // another report chosen: what was typed for the previous one goes
    const chooseTemplate = (id) => {
        setTemplateId(id);
        setIdentity(null);
        setIdentityError(false);
        setPrefill({});
    };
    // the expertise report chosen: its questions, once
    useEffect(() => {
        if (!chosen || !isExpertise(chosen.title)) return;
        let cancelled = false;
        const load = async () => {
            try {
                const { data } = await apiClient.get(`/api/v1/forms/inspectionForm/${chosen.id}`);
                if (cancelled) return;
                const questions = (data.questions ?? []).filter((q) => splitLabel(q.labelFr).rubrique === IDENTITY
                    && (q.answerType === "TEXT" || q.answerType === "DATE")).sort((a, b) => a.position - b.position);
                setIdentity({ questions, equipment: metaQuestion(data.questions ?? [], "equipment") });
                loadPumpCatalog().then((list) => { if (!cancelled) setCatalog(list); })
                    .catch((err) => console.log("the pump list couldn't be loaded", err));
            }
            catch (err) {
                console.log("Error while fetching the form's questions", err);
                if (!cancelled) setIdentityError(true);
            }
        };
        load();
        return () => { cancelled = true; };
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [chosen?.id]);
    // the mandatory ones left blank (« Matricule / N° de série », « Fabricant »)
    const identityMissing = (identity?.questions ?? []).filter((q) => optionsOf(q).required && q.id !== identity.equipment?.id
        && !(prefill[q.id] ?? "").trim());

    // only active templates come back, so anything listed can be sent
    // attempt: bumped by Retry to run this again
    useEffect(() => {
        const loadTemplates = async () => {
            try {
                const { data } = await apiClient.get("/api/v1/forms/options", { params: { for: "task" } });
                setTemplatesError(false);
                setTemplates([...(data.FormItem ?? [])].sort((a, b) => a.title.localeCompare(b.title)));
            }
            catch (err) {
                console.log("Error while fetching checklists", err);
                setTemplatesError(true);
                setTemplates([]);
            }
        };
        loadTemplates();
    }, [attempt]);

    const retryTemplates = () => {
        setTemplates(null);
        setAttempt((n) => n + 1);
    };

    // the fields TaskCreationDto refuses when missing, plus the checklist: optional
    // on the server, but every order sent from here comes with one
    // on the report platform a task needn't be about one equipment (edition.js)
    const ready = title.trim() !== "" && taskType !== null && templateId !== null && (RAPPORTS || equipmentId.trim() !== "")
        && identityMissing.length === 0;

    const submit = async (e) => {
        e.preventDefault();
        setSending(true);
        setErrors([]);
        try {
            const task = {
                title: title.trim(),
                taskType,
                priority,
                templateId,
                technicianEmail,
                equipmentId: equipmentId.trim(),
                instructions: instructions.trim() || null,
                dueDate: dueDate || null,
                // an expertise report: what the manager filled in, the equipment's question with the task's equipment
                ...(identity ? { prefill: Object.fromEntries([
                    ...Object.entries(prefill).filter(([, v]) => v?.trim()).map(([id, v]) => [id, v.trim()]),
                    ...(identity.equipment ? [[identity.equipment.id, equipmentId.trim()]] : []),
                ]) } : {}),
            };
            if (requestId) {
                await acceptRequest(requestId, task);
                const notice = `Demande acceptée : « ${title.trim()} » a été envoyée à ${name || technicianEmail}.`;
                navigate(back, { state: { notice } });
                return;
            }
            const { data } = await apiClient.post("/api/v1/task/new", task);
            // a manufacturer or a type the list didn't have is in it now: the next form loads it again
            forgetPumpCatalog();
            const notice = `« ${title.trim()} » a été envoyée à ${name || technicianEmail}.`;
            if (alertNumber) {
                linkOrder(alertNumber, { taskId: data?.id, title: title.trim(), technicianEmail })
                    .catch((err) => console.log("the order was created but not linked to the alert", err));
                navigate(`/alerts/${alertNumber}?vue=ordres`, { state: { notice } });
            }
            else navigate(back, { state: { notice } });
        }
        catch (err) {
            console.log("Error while creating task", err);
            const fieldErrors = err.response?.data?.errors ? Object.values(err.response.data.errors) : [];
            setErrors(fieldErrors.length ? fieldErrors : [serverMessage(err, "La tâche n'a pas pu être envoyée. Vérifiez votre connexion et réessayez.")]);
            setSending(false);
        }
    };

    return (
    <Layout active="technicians">
        <Link to={back} className="text-sm text-slate-500 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100">
            {alertNumber ? `← Alerte #${alertNumber}`
                : back === "/technicians" ? "← Techniciens" : `← ${name ? `Fiche de ${name}` : "Fiche du technicien"}`}
        </Link>

        <header className="mt-4">
            <h1 className="text-xl font-semibold text-slate-900 dark:text-slate-100">Nouvelle tâche</h1>
            <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">
                Pour <span className="font-medium text-slate-700 dark:text-slate-200">{name || technicianEmail}</span>
                {name && <> · {technicianEmail}</>}
            </p>
        </header>

        <form onSubmit={submit} className="mt-6 space-y-5 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm dark:border-slate-700 dark:bg-slate-800">
            <Field label="Titre" required>
                <input value={title} onChange={(e) => setTitle(e.target.value)} disabled={sending}
                    placeholder="ex. Remplacer la garniture de la pompe P2" className={inputClass} />
            </Field>

            <Field label="Type d'intervention" required>
                <Chips options={TASK_TYPES} value={taskType} onChange={setTaskType} disabled={sending} />
            </Field>

            <Field label="Priorité">
                <Chips
                    options={PRIORITIES.map((p) => ({ value: p, label: PRIORITY_LABEL[p], selectedStyle: PRIORITY_STYLE[p] }))}
                    value={priority} onChange={setPriority} disabled={sending} />
            </Field>

            <Field label="Rapport à remplir" required>
                <TemplatePicker templates={templates} error={templatesError} value={templateId}
                    onChange={chooseTemplate} onRetry={retryTemplates} disabled={sending} />
            </Field>

            <Field label={RAPPORTS ? "Équipement (facultatif)" : "Équipement"} required={!RAPPORTS}>
                <input value={equipmentId} onChange={(e) => setEquipmentId(e.target.value.toUpperCase())} disabled={sending}
                    placeholder="ex. MP1" autoComplete="off" className={inputClass} />
            </Field>

            {identityError && (
                <p className="text-sm text-red-700 dark:text-red-300">Les informations générales du rapport n'ont pas pu être chargées.</p>
            )}
            {identity && (
                <IdentityFields questions={identity.questions} equipment={identity.equipment} equipmentId={equipmentId} catalog={catalog}
                    values={prefill} onChange={(id, value) => setPrefill((p) => ({ ...p, [id]: value }))} disabled={sending} />
            )}

            <Field label="Échéance">
                <div className="flex items-center gap-2">
                    <input type="date" value={dueDate} min={localIso(new Date())} onChange={(e) => setDueDate(e.target.value)}
                        disabled={sending} className={`${inputClass} max-w-xs`} />
                    {dueDate && (
                        <button type="button" onClick={() => setDueDate("")} disabled={sending}
                            className="mt-1 text-sm text-slate-500 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100">
                            Effacer
                        </button>
                    )}
                </div>
            </Field>

            <Field label="Instructions">
                <textarea value={instructions} onChange={(e) => setInstructions(e.target.value)} disabled={sending} rows={4}
                    placeholder="Ce que le technicien doit savoir avant d'aller sur site" className={inputClass} />
            </Field>

            {errors.length > 0 && (
                <div className="rounded-xl border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700 dark:border-red-900 dark:bg-red-950 dark:text-red-300">
                    {errors.map((message) => <p key={message}>{message}</p>)}
                </div>
            )}

            <div className="flex items-center justify-end gap-3 border-t border-slate-200 pt-4 dark:border-slate-700">
                {!ready && <p className="text-sm text-slate-500 dark:text-slate-400">
                    {identityMissing.length
                        ? `À remplir : ${identityMissing.map((q) => splitLabel(q.labelFr).field).join(", ")}.`
                        : RAPPORTS ? "Le titre, le type et le rapport sont obligatoires."
                        : "Le titre, le type, la checklist et l'équipement sont obligatoires."}
                </p>}
                <button type="submit" disabled={!ready || sending}
                    className="rounded-lg bg-[#1A75BC] px-4 py-2 text-sm font-medium text-white transition hover:bg-[#0F2A49] disabled:opacity-50">
                    {sending ? "Envoi…" : "Assigner la tâche"}
                </button>
            </div>
        </form>
    </Layout>)
}

// An expertise report's « Informations générales », filled in by the manager: grouped as in the form, the usual values
// offered, the equipment's question taken from the task's « Équipement ». The technician sees them read-only
// « Fabricant » and « Type » come from the list of pumps (pumpCatalog.js): the types follow the manufacturer chosen,
// a type picked fills in its manufacturer, and a value the list doesn't have is added to it when the task is sent
const IdentityFields = ({ questions, equipment, equipmentId, values, onChange, disabled, catalog }) => {
    const manufacturerQ = questions.find((q) => q.labelFr === MANUFACTURER_LABEL);
    const manufacturer = manufacturerQ ? values[manufacturerQ.id] ?? "" : "";
    const groups = [];
    questions.forEach((q) => {
        const name = optionsOf(q).group ?? "Informations";
        let g = groups.find((x) => x.name === name);
        if (!g) { g = { name, questions: [] }; groups.push(g); }
        g.questions.push(q);
    });
    return (
    <div>
        <p className="text-sm font-medium text-slate-700 dark:text-slate-300">Informations générales du rapport</p>
        <p className="mt-0.5 text-xs text-slate-500 dark:text-slate-400">
            Remplies ici, elles s'affichent dans le rapport du technicien, en lecture seule. Ce que vous laissez vide, il le remplit.
        </p>
        <div className="mt-2 space-y-3">
            {groups.map((g) => (
                <fieldset key={g.name} className="rounded-xl border border-slate-200 p-3 dark:border-slate-700">
                    <legend className="px-1 text-xs font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400">{g.name}</legend>
                    <div className="grid gap-3 sm:grid-cols-2">
                        {g.questions.map((q) => {
                            const { field } = splitLabel(q.labelFr);
                            const options = optionsOf(q);
                            const format = formatOf(q);
                            const suggestions = suggestionsOf(q) ?? [];
                            // the manufacturer and the type: searched in the list of pumps
                            if (catalog && (q.labelFr === MANUFACTURER_LABEL || q.labelFr === TYPE_LABEL)) {
                                const isType = q.labelFr === TYPE_LABEL;
                                const value = values[q.id] ?? "";
                                const added = isType ? isNewType(catalog, manufacturer, value) : isNewManufacturer(catalog, value);
                                return (
                                    <div key={q.id} className="block text-sm text-slate-600 dark:text-slate-300">
                                        <p className="mb-1">{field} {options.required && <span className="text-red-600 dark:text-red-400">*</span>}</p>
                                        <SearchField value={value} disabled={disabled} label={field} maxShown={12}
                                            options={isType ? typeOptions(catalog, manufacturer) : manufacturerOptions(catalog)}
                                            placeholder={isType ? "Cherchez un type…" : "Cherchez un fabricant…"}
                                            onChange={(update) => {
                                                const next = update(value);
                                                onChange(q.id, next);
                                                // a type the list gives one manufacturer: that manufacturer, when none is chosen
                                                const maker = isType && manufacturerQ && !manufacturer.trim() ? manufacturerOfType(catalog, next) : null;
                                                if (maker) onChange(manufacturerQ.id, maker);
                                            }} />
                                        {added && <span className="mt-0.5 block text-xs text-[#1A75BC] dark:text-[#5BC6E8]">Nouveau : sera ajouté à la liste des pompes</span>}
                                    </div>
                                );
                            }
                            if (q.id === equipment?.id)
                                return (
                                    <label key={q.id} className="block text-sm text-slate-600 dark:text-slate-300">{field}
                                        <input value={equipmentId} disabled className={inputClass} />
                                        <span className="text-xs text-slate-500 dark:text-slate-400">= le champ « Équipement »</span>
                                    </label>
                                );
                            return (
                                <label key={q.id} className="block text-sm text-slate-600 dark:text-slate-300">
                                    {field} {options.required && <span className="text-red-600 dark:text-red-400">*</span>}
                                    <input type={q.answerType === "DATE" ? "date" : "text"} value={values[q.id] ?? ""} disabled={disabled}
                                        list={suggestions.length ? `assign-${q.id}` : undefined}
                                        onChange={(e) => onChange(q.id, e.target.value)}
                                        onBlur={format && (values[q.id] ?? "").trim() ? () => onChange(q.id, format.tidy(values[q.id]).trim()) : undefined}
                                        placeholder={format ? `ex. ${format.example}` : ""} className={inputClass} />
                                    {suggestions.length > 0 && (
                                        <datalist id={`assign-${q.id}`}>{suggestions.map((v) => <option key={v} value={v} />)}</datalist>
                                    )}
                                </label>
                            );
                        })}
                    </div>
                </fieldset>
            ))}
        </div>
    </div>);
};

const Field = ({ label, required, children }) => (
    <div>
        <p className="text-sm font-medium text-slate-700 dark:text-slate-300">
            {label} {required && <span className="text-red-600 dark:text-red-400">*</span>}
        </p>
        {children}
    </div>
);

// one choice out of a few; the selected chip takes the option's colour
export const Chips = ({ options, value, onChange, disabled }) => (
    <div role="radiogroup" className="mt-1.5 flex flex-wrap gap-2">
        {options.map((option) => {
            const selected = value === option.value;
            return (
            <button key={option.value} type="button" role="radio" aria-checked={selected} disabled={disabled}
                onClick={() => onChange(option.value)}
                className={`rounded-full border px-3 py-1 text-sm transition disabled:opacity-60 ${
                    selected
                        ? `border-transparent font-semibold ${option.selectedStyle ?? "bg-[#1A75BC]/10 text-[#1A75BC] dark:bg-[#5BC6E8]/15 dark:text-[#5BC6E8]"}`
                        : "border-slate-300 text-slate-600 hover:bg-slate-100 dark:border-slate-600 dark:text-slate-300 dark:hover:bg-slate-700"
                }`}>
                {option.label}
            </button>)
        })}
    </div>
);

// The active checklist templates as radio rows. Loading, a failed load (with retry) and
// "none active" each get their own line instead of the list.
export const TemplatePicker = ({ templates, error, value, onChange, onRetry, disabled }) => {
    const stateLine = "mt-1.5 text-sm text-slate-500 dark:text-slate-400";

    if (templates === null) return <p className={stateLine}>Chargement des checklists…</p>;

    if (error)
        return (
            <p className="mt-1.5 text-sm text-red-700 dark:text-red-300">
                Les checklists n'ont pas pu être chargées.{" "}
                <button type="button" onClick={onRetry} className="font-medium underline hover:no-underline">Réessayer</button>
            </p>
        );

    if (templates.length === 0) return <p className={stateLine}>Aucune checklist active pour le moment.</p>;

    return (
    <div role="radiogroup" className="mt-1.5 divide-y divide-slate-200 overflow-hidden rounded-lg border border-slate-300 dark:divide-slate-700 dark:border-slate-600">
        {templates.map((template) => {
            const selected = value === template.id;
            const type = TEMPLATE_TYPES[template.type];
            return (
            <label key={template.id}
                className={`flex cursor-pointer items-center gap-3 px-3 py-2 text-sm transition ${
                    selected ? "bg-[#1A75BC]/10 dark:bg-[#5BC6E8]/10" : "hover:bg-slate-50 dark:hover:bg-slate-700/50"
                }`}>
                <input type="radio" name="template" checked={selected} disabled={disabled}
                    onChange={() => onChange(template.id)} className="accent-[#1A75BC]" />
                <span className="flex-1 text-slate-800 dark:text-slate-200">{template.title}</span>
                {type && <span className={`shrink-0 rounded-full px-2 py-0.5 text-xs font-semibold ${type.style}`}>{type.label}</span>}
            </label>)
        })}
    </div>);
};

export default AssignTask;
