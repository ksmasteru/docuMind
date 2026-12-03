// The request's client (WorkshopRequest.jsx, WorkshopIntervention.jsx at step 1): one of the registered
// clients, a new one created here (its number and name), or a name typed as before. When the clients
// can't be read, the field is a plain text input.
//
//   value:    { clientId, client }   clientId null for a typed name
//   onChange: ({ clientId, client }) => …
//   create  → POST /api/v1/clients   ({ number, name } → the client, picked at once)
import { useState } from "react";
import { apiClient } from "./apiClient";
import { errorLines, useList } from "./registry";
import { inputClass } from "./workshopUtils";

const NEW = "__new";
const TYPED = "__typed";

export default function ClientPicker({ value, onChange, disabled }) {
    const { data: clients, error, reload } = useList("/api/v1/clients");
    // a typed name (no clientId) shows the text input
    const [mode, setMode] = useState(value.clientId ? "pick" : value.client ? "typed" : "pick");
    const [draft, setDraft] = useState({ number: "", name: "" });
    const [busy, setBusy] = useState(false);
    const [problems, setProblems] = useState([]);

    if (error)
        return <input value={value.client ?? ""} onChange={(e) => onChange({ clientId: null, client: e.target.value })}
            disabled={disabled} placeholder="ex. OCP Jorf Lasfar" className={inputClass} />;

    const selected = clients?.find((c) => c.id === value.clientId);
    const choose = (e) => {
        const v = e.target.value;
        setProblems([]);
        if (v === NEW) { setMode("new"); return; }
        if (v === TYPED) { setMode("typed"); onChange({ clientId: null, client: "" }); return; }
        setMode("pick");
        const c = clients?.find((x) => x.id === v);
        onChange(c ? { clientId: c.id, client: c.name } : { clientId: null, client: "" });
    };

    const create = async () => {
        setBusy(true);
        setProblems([]);
        try {
            const { data } = await apiClient.post("/api/v1/clients", { number: draft.number.trim(), name: draft.name.trim() });
            reload();
            setMode("pick");
            setDraft({ number: "", name: "" });
            onChange({ clientId: data.id, client: data.name });
        }
        catch (err) {
            setProblems(errorLines(err, "Le client n'a pas pu être créé."));
        }
        finally {
            setBusy(false);
        }
    };

    const selectValue = mode === "new" ? NEW : mode === "typed" ? TYPED : (value.clientId ?? "");
    return (
        <div className="space-y-2">
            <select value={selectValue} onChange={choose} disabled={disabled || clients === null} className={inputClass}>
                <option value="">{clients === null ? "Chargement des clients…" : "— Choisir un client —"}</option>
                {(clients ?? []).map((c) => <option key={c.id} value={c.id}>{c.name} · {c.number}</option>)}
                <option value={NEW}>+ Nouveau client…</option>
                <option value={TYPED}>Autre : saisir un nom</option>
            </select>

            {selected && <p className="text-xs text-slate-500 dark:text-slate-400">N° client {selected.number}{selected.contactName ? ` · ${selected.contactName}` : ""}{selected.phone ? ` · ${selected.phone}` : ""}</p>}

            {mode === "typed" && (
                <input value={value.client ?? ""} onChange={(e) => onChange({ clientId: null, client: e.target.value })}
                    disabled={disabled} placeholder="Nom du client, sans fiche" className={inputClass} />
            )}

            {mode === "new" && (
                <div className="grid gap-2 rounded-lg border border-slate-200 p-3 sm:grid-cols-[9rem_1fr_auto] sm:items-end dark:border-slate-700">
                    <label className="text-xs font-medium text-slate-600 dark:text-slate-300">N° client
                        <input value={draft.number} onChange={(e) => setDraft((d) => ({ ...d, number: e.target.value }))}
                            disabled={busy} placeholder="CL-0042" className={inputClass} />
                    </label>
                    <label className="text-xs font-medium text-slate-600 dark:text-slate-300">Nom
                        <input value={draft.name} onChange={(e) => setDraft((d) => ({ ...d, name: e.target.value }))}
                            disabled={busy} placeholder="OCP Jorf Lasfar" className={inputClass} />
                    </label>
                    <button type="button" onClick={create} disabled={busy || !draft.number.trim() || !draft.name.trim()}
                        className="h-[38px] rounded-lg bg-[#1A75BC] px-3 text-sm font-medium text-white transition hover:bg-[#0F2A49] disabled:opacity-50">
                        {busy ? "Création…" : "Créer"}
                    </button>
                    {problems.length > 0 && <p className="text-sm text-red-700 sm:col-span-3 dark:text-red-300">{problems.join(" ")}</p>}
                </div>
            )}
        </div>
    );
}
