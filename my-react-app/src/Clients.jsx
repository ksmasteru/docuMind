// PHOVA's clients (Client on the backend, RegistryService): the list (/clients) and one client's page
// (/clients/:id) with its pumps and its workshop interventions. Sales, the manager and admins create and
// change them; the other PHOVA roles only read. A client is archived, never deleted.
//
//   list    ← GET  /api/v1/clients[?archived=true]
//   client  ← GET  /api/v1/clients/:id           ({ client, pumps, interventions })
//   create  → POST /api/v1/clients               (ClientForm → the client)
//   change  → PUT  /api/v1/clients/:id
import { useEffect, useState } from "react";
import { Link, useLocation, useNavigate, useParams, useSearchParams } from "react-router-dom";
import { Archive, ArchiveRestore, Building2, Pencil, Plus, Search } from "lucide-react";
import Layout from "./Layout";
import { Button } from "@/components/ui/button";
import { apiClient } from "./apiClient";
import { useAuth } from "./AuthContext";
import { Card, EmptyState, ErrorBanner, ListSkeleton, Notice, PageHeader } from "./managerUi";
import { formatDateTime, serverMessage } from "./managerUtils";
import { CLIENT_EDITORS, areaClass, errorLines, fieldClass, orNull, useList } from "./registry";
import { INTERVENTION_STATUS } from "./workshopUtils";
import { PumpFacts } from "./PumpRecord";

const formOf = (client) => ({
    number: client?.number ?? "",
    name: client?.name ?? "",
    contactName: client?.contactName ?? "",
    phone: client?.phone ?? "",
    email: client?.email ?? "",
    address: client?.address ?? "",
    notes: client?.notes ?? "",
});

// editing: the client as saved, null for a new one
export function ClientForm({ editing, onSaved, onCancel }) {
    const [form, setForm] = useState(formOf(editing));
    const [busy, setBusy] = useState(false);
    const [problems, setProblems] = useState([]);
    const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }));

    const submit = async (e) => {
        e.preventDefault();
        setBusy(true);
        setProblems([]);
        const body = {
            number: form.number.trim(), name: form.name.trim(), contactName: orNull(form.contactName),
            phone: orNull(form.phone), email: orNull(form.email), address: orNull(form.address), notes: orNull(form.notes),
            active: editing ? editing.active : true,
        };
        try {
            const { data } = editing
                ? await apiClient.put(`/api/v1/clients/${editing.id}`, body)
                : await apiClient.post("/api/v1/clients", body);
            onSaved(data);
        }
        catch (err) {
            setProblems(errorLines(err, "Le client n'a pas pu être enregistré. Vérifiez votre connexion et réessayez."));
        }
        finally {
            setBusy(false);
        }
    };

    const field = (key, label, props = {}) => (
        <label className="block text-sm font-medium text-foreground">{label}
            <input value={form[key]} onChange={set(key)} disabled={busy} className={fieldClass} {...props} />
        </label>
    );

    return (
        <form onSubmit={submit} noValidate className="grid gap-3 sm:grid-cols-2">
            {field("number", "N° client *", { placeholder: "CL-0042", autoComplete: "off" })}
            {field("name", "Nom *", { placeholder: "OCP Jorf Lasfar" })}
            {field("contactName", "Contact")}
            {field("phone", "Téléphone", { type: "tel", inputMode: "tel" })}
            {field("email", "E-mail", { type: "email", inputMode: "email" })}
            <label className="block text-sm font-medium text-foreground sm:col-span-2">Adresse
                <textarea value={form.address} onChange={set("address")} disabled={busy} rows={2} className={areaClass} />
            </label>
            <label className="block text-sm font-medium text-foreground sm:col-span-2">Notes
                <textarea value={form.notes} onChange={set("notes")} disabled={busy} rows={2} className={areaClass} />
            </label>
            {problems.length > 0 && (
                <div role="alert" className="rounded-sm border border-crit/30 bg-crit/10 px-3 py-2 text-sm text-crit sm:col-span-2">
                    {problems.map((p) => <p key={p}>{p}</p>)}
                </div>
            )}
            <div className="flex justify-end gap-2 sm:col-span-2">
                {onCancel && <Button type="button" variant="ghost" onClick={onCancel} disabled={busy}>Annuler</Button>}
                <Button type="submit" disabled={busy || !form.number.trim() || !form.name.trim()}>{busy ? "Enregistrement…" : editing ? "Enregistrer" : "Créer le client"}</Button>
            </div>
        </form>
    );
}

export default function Clients() {
    const { user } = useAuth();
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();
    const canEdit = CLIENT_EDITORS.includes(user?.role);
    const [archived, setArchived] = useState(false);
    const { data: clients, error, reload } = useList(`/api/v1/clients${archived ? "?archived=true" : ""}`);
    const [query, setQuery] = useState("");
    const [creating, setCreating] = useState(searchParams.get("nouveau") === "1");

    const q = query.trim().toLowerCase();
    const shown = (clients ?? []).filter((c) => !q || [c.name, c.number, c.contactName, c.email].some((v) => v?.toLowerCase().includes(q)));

    return (
        <Layout active="clients" wide>
            <div className="flex flex-wrap items-end justify-between gap-3">
                <PageHeader title="Clients" subtitle="Les clients de PHOVA : leurs pompes et leurs interventions en atelier." />
                {canEdit && !creating && <Button onClick={() => setCreating(true)}><Plus aria-hidden="true" /> Nouveau client</Button>}
            </div>

            {creating && (
                <Card title="Nouveau client" className="mt-6">
                    <ClientForm editing={null} onCancel={() => setCreating(false)}
                        onSaved={(c) => navigate(`/clients/${c.id}`, { state: { notice: `Client ${c.name} créé.` } })} />
                </Card>
            )}

            <div className="mt-6 flex flex-wrap items-center gap-3">
                <label className="relative min-w-0 flex-1">
                    <span className="sr-only">Rechercher un client</span>
                    <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-subtle" aria-hidden="true" />
                    <input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Nom, n° client, contact…"
                        className={`${fieldClass} mt-0 pl-9`} />
                </label>
                <label className="flex items-center gap-2 text-sm text-muted-foreground">
                    <input type="checkbox" checked={archived} onChange={(e) => setArchived(e.target.checked)} className="size-4 accent-primary" />
                    Afficher les archivés
                </label>
            </div>

            <div className="mt-4">
                {error && <ErrorBanner message={serverMessage(error, "Les clients n'ont pas pu être chargés.")} onRetry={reload} />}
                {!error && clients === null && <ListSkeleton />}
                {clients?.length === 0 && (
                    <EmptyState icon={<Building2 className="size-5" />} title="Aucun client pour l'instant"
                        hint={canEdit ? "Créez le premier avec « Nouveau client »." : "Sales enregistre les clients."} />
                )}
                {clients?.length > 0 && shown.length === 0 && <p className="text-sm text-muted-foreground">Aucun client ne correspond à « {query} ».</p>}
                {shown.length > 0 && (
                    <ul className="divide-y divide-border rounded-md border border-border bg-card">
                        {shown.map((c) => (
                            <li key={c.id}>
                                <Link to={`/clients/${c.id}`} className="flex flex-wrap items-center gap-x-4 gap-y-1 px-4 py-3 outline-none hover:bg-accent/60 focus-visible:bg-accent">
                                    <span className="w-24 shrink-0 font-data text-xs text-muted-foreground">{c.number}</span>
                                    <span className="min-w-0 flex-1 font-medium text-foreground">{c.name}</span>
                                    {!c.active && <span className="rounded-sm border border-border px-1.5 font-data text-[10px] uppercase tracking-wider text-subtle">Archivé</span>}
                                    <span className="text-sm text-muted-foreground">{[c.contactName, c.phone].filter(Boolean).join(" · ")}</span>
                                </Link>
                            </li>
                        ))}
                    </ul>
                )}
            </div>
        </Layout>
    );
}

export function ClientDetail() {
    const { id } = useParams();
    const { user } = useAuth();
    const location = useLocation();
    const canEdit = CLIENT_EDITORS.includes(user?.role);
    const [details, setDetails] = useState(null);
    const [error, setError] = useState(null);
    const [attempt, setAttempt] = useState(0);
    const [editing, setEditing] = useState(false);
    const [notice, setNotice] = useState(location.state?.notice ?? null);
    const [busy, setBusy] = useState(false);
    // where a pump opens: the manager's pump page has its live data, the others the list
    const pumpLink = (code) => (user?.role === "MANAGER" ? `/pumps?pompe=${encodeURIComponent(code)}&vue=fiche` : `/equipements?pompe=${encodeURIComponent(code)}`);

    useEffect(() => {
        let cancelled = false;
        apiClient.get(`/api/v1/clients/${id}`)
            .then(({ data }) => { if (!cancelled) { setDetails(data); setError(null); } })
            .catch((err) => !cancelled && setError(serverMessage(err, "Le client n'a pas pu être chargé.")));
        return () => { cancelled = true; };
    }, [id, attempt]);

    const archive = async (active) => {
        setBusy(true);
        try {
            const c = details.client;
            const { data } = await apiClient.put(`/api/v1/clients/${c.id}`, { ...c, active });
            setDetails((d) => ({ ...d, client: data }));
            setNotice(active ? "Client réactivé." : "Client archivé : il n'est plus proposé dans les demandes.");
        }
        catch (err) {
            setError(serverMessage(err, "Le client n'a pas pu être modifié."));
        }
        finally {
            setBusy(false);
        }
    };

    const back = <Link to="/clients" className="text-sm text-muted-foreground hover:text-foreground">← Clients</Link>;
    if (!details)
        return <Layout active="clients" wide>{back}<div className="mt-4">{error ? <ErrorBanner message={error} onRetry={() => setAttempt((n) => n + 1)} /> : <ListSkeleton />}</div></Layout>;

    const { client, pumps, interventions } = details;
    return (
        <Layout active="clients" wide>
            {back}
            <header className="mt-4 flex flex-wrap items-start justify-between gap-3">
                <div>
                    <h1 className="text-xl font-semibold tracking-tight text-foreground">{client.name}</h1>
                    <p className="mt-1 text-sm text-muted-foreground">N° client {client.number}{!client.active && " · archivé"}</p>
                </div>
                {canEdit && !editing && (
                    <div className="flex gap-2">
                        <Button variant="outline" size="sm" onClick={() => setEditing(true)}><Pencil aria-hidden="true" /> Modifier</Button>
                        <Button variant="ghost" size="sm" onClick={() => archive(!client.active)} disabled={busy}>
                            {client.active ? <><Archive aria-hidden="true" /> Archiver</> : <><ArchiveRestore aria-hidden="true" /> Réactiver</>}
                        </Button>
                    </div>
                )}
            </header>
            {notice && <Notice>{notice}</Notice>}
            {error && <div className="mt-4"><ErrorBanner message={error} /></div>}

            <div className="mt-6 grid gap-6 lg:grid-cols-2">
                <Card title="Coordonnées">
                    {editing ? (
                        <ClientForm editing={client} onCancel={() => setEditing(false)}
                            onSaved={(c) => { setDetails((d) => ({ ...d, client: c })); setEditing(false); setNotice("Client enregistré."); }} />
                    ) : (
                        <dl className="grid gap-x-6 gap-y-3 text-sm sm:grid-cols-2">
                            {[["Contact", client.contactName], ["Téléphone", client.phone], ["E-mail", client.email], ["Créé le", formatDateTime(client.createdAt)]].map(([label, value]) => (
                                <div key={label}><dt className="text-xs font-medium text-muted-foreground">{label}</dt><dd className="mt-0.5 text-foreground">{value || "—"}</dd></div>
                            ))}
                            <div className="sm:col-span-2"><dt className="text-xs font-medium text-muted-foreground">Adresse</dt><dd className="mt-0.5 whitespace-pre-line text-foreground">{client.address || "—"}</dd></div>
                            {client.notes && <div className="sm:col-span-2"><dt className="text-xs font-medium text-muted-foreground">Notes</dt><dd className="mt-0.5 whitespace-pre-line text-foreground">{client.notes}</dd></div>}
                        </dl>
                    )}
                </Card>

                <Card title={`Pompes (${pumps.length})`} subtitle="Les pompes enregistrées à son nom (page Équipements).">
                    {pumps.length === 0 ? <p className="text-sm text-muted-foreground">Aucune pompe enregistrée pour ce client.</p> : (
                        <ul className="divide-y divide-border">
                            {pumps.map((p) => (
                                <li key={p.id} className="py-3 first:pt-0 last:pb-0">
                                    <Link to={pumpLink(p.id)} className="font-data text-sm font-semibold text-primary hover:underline">{p.id}</Link>
                                    <div className="mt-2"><PumpFacts pump={p} clientLink={false} /></div>
                                </li>
                            ))}
                        </ul>
                    )}
                </Card>

                <Card title={`Interventions en atelier (${interventions.length})`} className="lg:col-span-2">
                    {interventions.length === 0 ? <p className="text-sm text-muted-foreground">Aucune intervention pour ce client.</p> : (
                        <ul className="divide-y divide-border">
                            {interventions.map((i) => (
                                <li key={i.id} className="flex flex-wrap items-center gap-x-4 gap-y-1 py-2.5 text-sm">
                                    <Link to={`/atelier/${i.id}`} className="font-medium text-primary hover:underline">{i.number ?? "Intervention"}</Link>
                                    <span className="font-data text-xs text-muted-foreground">{i.equipmentId}</span>
                                    <span className="min-w-0 flex-1 text-muted-foreground">
                                        {i.status === "EN_COURS" ? `Étape ${i.stepNumber} · ${i.stepLabel}` : INTERVENTION_STATUS[i.status]?.label}
                                        {i.urgent && " · urgente"}
                                    </span>
                                    <span className="text-xs text-subtle">créée le {formatDateTime(i.createdAt)}</span>
                                </li>
                            ))}
                        </ul>
                    )}
                </Card>
            </div>
        </Layout>
    );
}
