// A registered pump (Pump on the backend, RegistryService): its form, used to register one or change it
// (Equipments.jsx, the manager's pump page), and the « Fiche » tab of the manager's pump page.
// The code (« PHB3-J-07 ») is the one the alerts and tasks use; it is set once, when the pump is registered.
//
//   pump    ← GET  /api/v1/pumps/:code     (404: nobody registered it yet)
//   create  → POST /api/v1/pumps           (PumpForm → the pump)
//   change  → PUT  /api/v1/pumps/:code
import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { Pencil, Plus } from "lucide-react";
import { Button } from "@/components/ui/button";
import { apiClient } from "./apiClient";
import { useAuth } from "./AuthContext";
import { PUMP_EDITORS, PUMP_MODELS, areaClass, errorLines, fieldClass, orNull, useList } from "./registry";
import { formatDay } from "./managerUtils";

const formOf = (pump) => ({
    id: pump?.id ?? "",
    model: pump?.model ?? "",
    serialNumber: pump?.serialNumber ?? "",
    site: pump?.site ?? "",
    clientId: pump?.clientId ?? "",
    installedOn: pump?.installedOn ?? "",
    runningHours: pump?.runningHours ?? "",
    notes: pump?.notes ?? "",
});

const Label = ({ text, children, className = "" }) => (
    <label className={`block text-sm font-medium text-foreground ${className}`}>{text}{children}</label>
);

// editing: the pump as saved (null to register a new one); preset: the fields a new one starts with
export function PumpForm({ editing, preset, onSaved, onCancel }) {
    const { data: clients } = useList("/api/v1/clients");
    const [form, setForm] = useState(formOf(editing ?? preset));
    const [busy, setBusy] = useState(false);
    const [problems, setProblems] = useState([]);
    const set = (key) => (e) => setForm((f) => ({ ...f, [key]: key === "id" ? e.target.value.toUpperCase() : e.target.value }));

    const submit = async (e) => {
        e.preventDefault();
        setBusy(true);
        setProblems([]);
        const hours = String(form.runningHours).trim();
        const body = {
            id: form.id.trim(),
            model: form.model || null,
            serialNumber: orNull(form.serialNumber),
            site: orNull(form.site),
            clientId: form.clientId || null,
            installedOn: form.installedOn || null,
            runningHours: hours === "" ? null : Number(hours),
            notes: orNull(form.notes),
        };
        try {
            const { data } = editing
                ? await apiClient.put(`/api/v1/pumps/${encodeURIComponent(editing.id)}`, body)
                : await apiClient.post("/api/v1/pumps", body);
            onSaved(data);
        }
        catch (err) {
            setProblems(errorLines(err, "La pompe n'a pas pu être enregistrée. Vérifiez votre connexion et réessayez."));
        }
        finally {
            setBusy(false);
        }
    };

    return (
        <form onSubmit={submit} noValidate className="grid gap-3 sm:grid-cols-2">
            {!editing && (
                <Label text="Code équipement *" className="sm:col-span-2">
                    <input value={form.id} onChange={set("id")} disabled={busy} placeholder="ex. PHB3-J-07" autoComplete="off" className={fieldClass} />
                    <span className="mt-1 block text-xs font-normal text-muted-foreground">Le code des alertes et des tâches. Il ne se change plus ensuite.</span>
                </Label>
            )}
            <Label text="Modèle">
                <select value={form.model} onChange={set("model")} disabled={busy} className={fieldClass}>
                    <option value="">—</option>
                    {PUMP_MODELS.map((m) => <option key={m} value={m}>{m}</option>)}
                </select>
            </Label>
            <Label text="N° de série">
                <input value={form.serialNumber} onChange={set("serialNumber")} disabled={busy} autoComplete="off" className={fieldClass} />
            </Label>
            <Label text="Client">
                <select value={form.clientId} onChange={set("clientId")} disabled={busy || clients === null} className={fieldClass}>
                    <option value="">{clients === null ? "Chargement…" : "— Aucun —"}</option>
                    {(clients ?? []).map((c) => <option key={c.id} value={c.id}>{c.name} · {c.number}</option>)}
                </select>
            </Label>
            <Label text="Site">
                <input value={form.site} onChange={set("site")} disabled={busy} placeholder="Jorf, Safi…" className={fieldClass} />
            </Label>
            <Label text="Mise en service">
                <input type="date" value={form.installedOn} onChange={set("installedOn")} disabled={busy} className={fieldClass} />
            </Label>
            <Label text="Heures de marche">
                <input type="number" inputMode="numeric" min={0} step={1} value={form.runningHours} onChange={set("runningHours")} disabled={busy} className={`${fieldClass} tabular-nums`} />
            </Label>
            <Label text="Notes" className="sm:col-span-2">
                <textarea value={form.notes} onChange={set("notes")} disabled={busy} rows={2} className={areaClass} />
            </Label>
            {problems.length > 0 && (
                <div role="alert" className="rounded-sm border border-crit/30 bg-crit/10 px-3 py-2 text-sm text-crit sm:col-span-2">
                    {problems.map((p) => <p key={p}>{p}</p>)}
                </div>
            )}
            <div className="flex justify-end gap-2 sm:col-span-2">
                {onCancel && <Button type="button" variant="ghost" onClick={onCancel} disabled={busy}>Annuler</Button>}
                <Button type="submit" disabled={busy || (!editing && !form.id.trim())}>{busy ? "Enregistrement…" : editing ? "Enregistrer" : "Enregistrer la pompe"}</Button>
            </div>
        </form>
    );
}

// the facts of a registered pump
export function PumpFacts({ pump, clientLink = true }) {
    const facts = [
        ["Modèle", pump.model],
        ["N° de série", pump.serialNumber],
        ["Client", pump.clientName ? (clientLink ? <Link to={`/clients/${pump.clientId}`} className="text-primary hover:underline">{pump.clientName}</Link> : pump.clientName) : null],
        ["N° client", pump.clientNumber],
        ["Site", pump.site],
        ["Mise en service", pump.installedOn ? formatDay(pump.installedOn) : null],
        ["Heures de marche", pump.runningHours != null ? `${pump.runningHours.toLocaleString("fr-FR")} h` : null],
    ];
    return (
        <dl className="grid gap-x-6 gap-y-3 text-sm sm:grid-cols-2">
            {facts.map(([label, value]) => (
                <div key={label}>
                    <dt className="text-xs font-medium text-muted-foreground">{label}</dt>
                    <dd className="mt-0.5 text-foreground">{value || "—"}</dd>
                </div>
            ))}
            {pump.notes && (
                <div className="sm:col-span-2">
                    <dt className="text-xs font-medium text-muted-foreground">Notes</dt>
                    <dd className="mt-0.5 whitespace-pre-line text-foreground">{pump.notes}</dd>
                </div>
            )}
        </dl>
    );
}

// the manager's pump page, « Fiche » tab: what is registered about the pump of the twin; a pump
// nobody registered yet can be, its code, model and site filled in from the twin
export function PumpRecordPanel({ pump }) {
    const { user } = useAuth();
    const canEdit = PUMP_EDITORS.includes(user?.role);
    const [record, setRecord] = useState(undefined); // undefined: loading, null: not registered
    const [error, setError] = useState(null);
    const [editing, setEditing] = useState(false);

    useEffect(() => {
        let cancelled = false;
        apiClient.get(`/api/v1/pumps/${encodeURIComponent(pump.pumpId)}`)
            .then(({ data }) => !cancelled && setRecord(data))
            .catch((err) => {
                if (cancelled) return;
                if (err.response?.status === 404) setRecord(null);
                else setError("La fiche n'a pas pu être chargée. Vérifiez votre connexion et réessayez.");
            });
        return () => { cancelled = true; };
    }, [pump.pumpId]);

    if (error) return <p role="alert" className="text-sm text-crit">{error}</p>;
    if (record === undefined) return <p className="text-sm text-muted-foreground">Chargement de la fiche…</p>;

    if (editing)
        return (
            <PumpForm editing={record} preset={{ id: pump.pumpId, model: pump.model, site: pump.siteName }}
                onSaved={(saved) => { setRecord(saved); setEditing(false); }} onCancel={() => setEditing(false)} />
        );

    if (record === null)
        return (
            <div className="flex flex-col items-center px-4 py-10 text-center">
                <p className="text-sm font-medium text-foreground">{pump.pumpId} n'est pas encore enregistrée</p>
                <p className="mt-1 max-w-md text-sm text-muted-foreground">
                    Sa fiche garde son client, son n° de série, sa mise en service et ses heures de marche. Les demandes d'atelier la reprennent.
                </p>
                {canEdit && <Button className="mt-4" onClick={() => setEditing(true)}><Plus aria-hidden="true" /> Enregistrer cette pompe</Button>}
            </div>
        );

    return (
        <div>
            <div className="mb-4 flex items-center justify-between gap-2">
                <p className="text-sm font-semibold text-foreground">Fiche de {record.id}</p>
                {canEdit && <Button variant="outline" size="sm" onClick={() => setEditing(true)}><Pencil aria-hidden="true" /> Modifier</Button>}
            </div>
            <PumpFacts pump={record} />
        </div>
    );
}
