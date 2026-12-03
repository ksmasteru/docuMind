// « Équipements » (/equipements): the registered pumps (Pump on the backend, RegistryService), with their
// client, serial number, site and running hours. The manager, Sales, the Pumps Maintenance Lead and admins
// register and change them; the Chef de projet reads them. ?pompe=CODE opens that pump's form.
// The manager's own pump page (/pumps) shows the same record in its « Fiche » tab, beside the live data.
//
//   pumps   ← GET /api/v1/pumps
//   clients ← GET /api/v1/clients     (the filter)
import { useState } from "react";
import { useSearchParams } from "react-router-dom";
import { Cog, Pencil, Plus, Search } from "lucide-react";
import Layout from "./Layout";
import { Button } from "@/components/ui/button";
import { useAuth } from "./AuthContext";
import { Card, EmptyState, ErrorBanner, ListSkeleton, Notice, PageHeader } from "./managerUi";
import { serverMessage } from "./managerUtils";
import { PUMP_EDITORS, fieldClass, useList } from "./registry";
import { PumpFacts, PumpForm } from "./PumpRecord";

export default function Equipments() {
    const { user } = useAuth();
    const canEdit = PUMP_EDITORS.includes(user?.role);
    const [searchParams, setSearchParams] = useSearchParams();
    const { data: pumps, error, reload } = useList("/api/v1/pumps");
    const { data: clients } = useList("/api/v1/clients");
    const [query, setQuery] = useState("");
    const [clientId, setClientId] = useState("");
    const [creating, setCreating] = useState(false);
    const [notice, setNotice] = useState(null);
    const open = searchParams.get("pompe");
    const [editing, setEditing] = useState(false);

    const select = (code) => { setEditing(false); setSearchParams(code ? { pompe: code } : {}); };
    const q = query.trim().toUpperCase();
    const shown = (pumps ?? []).filter((p) => (!clientId || p.clientId === clientId)
        && (!q || [p.id, p.serialNumber, p.clientName, p.site].some((v) => v?.toUpperCase().includes(q))));
    const saved = (pump, what) => { reload(); setNotice(`${pump.id} ${what}.`); setCreating(false); setEditing(false); setSearchParams({ pompe: pump.id }); };

    return (
        <Layout active="equipments" wide>
            <div className="flex flex-wrap items-end justify-between gap-3">
                <PageHeader title="Équipements" subtitle="Les pompes enregistrées : leur client, leur n° de série, leur site et leurs heures de marche." />
                {canEdit && !creating && <Button onClick={() => { setCreating(true); select(null); }}><Plus aria-hidden="true" /> Enregistrer une pompe</Button>}
            </div>
            {notice && <Notice>{notice}</Notice>}

            {creating && (
                <Card title="Nouvelle pompe" className="mt-6">
                    <PumpForm editing={null} onCancel={() => setCreating(false)} onSaved={(p) => saved(p, "enregistrée")} />
                </Card>
            )}

            <div className="mt-6 flex flex-wrap items-center gap-3">
                <label className="relative min-w-0 flex-1">
                    <span className="sr-only">Rechercher une pompe</span>
                    <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-subtle" aria-hidden="true" />
                    <input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Code, n° de série, client, site…"
                        className={`${fieldClass} mt-0 pl-9`} />
                </label>
                <select value={clientId} onChange={(e) => setClientId(e.target.value)} aria-label="Filtrer par client"
                    className={`${fieldClass} mt-0 w-auto min-w-48`}>
                    <option value="">Tous les clients</option>
                    {(clients ?? []).map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
                </select>
            </div>

            <div className="mt-4">
                {error && <ErrorBanner message={serverMessage(error, "Les pompes n'ont pas pu être chargées.")} onRetry={reload} />}
                {!error && pumps === null && <ListSkeleton />}
                {pumps?.length === 0 && (
                    <EmptyState icon={<Cog className="size-5" />} title="Aucune pompe enregistrée"
                        hint="Une pompe s'enregistre sous le code des alertes et des tâches (ex. PHB3-J-07)." />
                )}
                {pumps?.length > 0 && shown.length === 0 && <p className="text-sm text-muted-foreground">Aucune pompe ne correspond.</p>}
                {shown.length > 0 && (
                    <ul className="space-y-2">
                        {shown.map((p) => {
                            const isOpen = open === p.id;
                            return (
                                <li key={p.id} className={`rounded-md border bg-card ${isOpen ? "border-input" : "border-border"}`}>
                                    <button type="button" onClick={() => select(isOpen ? null : p.id)} aria-expanded={isOpen}
                                        className="flex w-full flex-wrap items-center gap-x-4 gap-y-1 px-4 py-3 text-left outline-none hover:bg-accent/40 focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-ring">
                                        <span className="w-32 shrink-0 font-data text-sm font-semibold text-foreground">{p.id}</span>
                                        <span className="text-sm text-muted-foreground">{p.model ?? "Modèle ?"}</span>
                                        <span className="min-w-0 flex-1 truncate text-sm text-foreground">{p.clientName ?? "Sans client"}</span>
                                        <span className="text-sm text-muted-foreground">{p.site ?? ""}</span>
                                    </button>
                                    {isOpen && (
                                        <div className="border-t border-border px-4 pb-4 pt-3">
                                            {editing ? (
                                                <PumpForm editing={p} onCancel={() => setEditing(false)} onSaved={(saved2) => saved(saved2, "enregistrée")} />
                                            ) : (
                                                <>
                                                    <PumpFacts pump={p} />
                                                    {canEdit && (
                                                        <Button variant="outline" size="sm" className="mt-4" onClick={() => setEditing(true)}>
                                                            <Pencil aria-hidden="true" /> Modifier
                                                        </Button>
                                                    )}
                                                </>
                                            )}
                                        </div>
                                    )}
                                </li>
                            );
                        })}
                    </ul>
                )}
            </div>
        </Layout>
    );
}
