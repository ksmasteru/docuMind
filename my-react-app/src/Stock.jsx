// « Magasin » (/magasin): the spare parts' store (StockService on the backend). The storekeeper creates
// parts, receives them and counts them; the Chef de projet reads it (he picks parts in the devis from it).
// Each part: on hand, reserved by interventions (their accepted devis), available = on hand − reserved, and
// « stock bas » once available is at its minimum or under. ?piece=ID opens a part (the low-stock
// notification links here).
//
//   parts     ← GET  /api/v1/stock/parts[?inactive=true]
//   create    → POST /api/v1/stock/parts                 (PartForm, initialQuantity → a receipt « Stock initial »)
//   change    → PUT  /api/v1/stock/parts/:id
//   receive   → POST /api/v1/stock/parts/:id/receipt     ({ quantity, comment })
//   count     → POST /api/v1/stock/parts/:id/count       ({ counted, comment }: an inventory)
//   history   ← GET  /api/v1/stock/parts/:id/movements
import { useEffect, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { ClipboardList, History, PackagePlus, Pencil, Plus, Search, Warehouse } from "lucide-react";
import Layout from "./Layout";
import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";
import { apiClient } from "./apiClient";
import { useAuth } from "./AuthContext";
import { Card, EmptyState, ErrorBanner, ListSkeleton, Notice, PageHeader } from "./managerUi";
import { formatDateTime, serverMessage } from "./managerUtils";
import { errorLines, fieldClass, orNull, useList } from "./registry";

const STOCK_EDITORS = ["STOREKEEPER", "ADMIN"];
const MOVEMENT_LABEL = { RECEIPT: "Réception", ISSUE: "Sortie", ADJUSTMENT: "Inventaire" };

// "1 234,50 MAD"
const money = new Intl.NumberFormat("fr-MA", { style: "currency", currency: "MAD" });
// a typed price ("12,5", "1 200") as "12.50", null if it isn't one
const priceOf = (text) => {
    const clean = String(text ?? "").replace(/\s/g, "").replace(",", ".");
    return /^\d+(\.\d{1,2})?$/.test(clean) ? Number(clean).toFixed(2) : null;
};

const Problems = ({ lines }) => lines.length > 0 && (
    <div role="alert" className="rounded-sm border border-crit/30 bg-crit/10 px-3 py-2 text-sm text-crit sm:col-span-2">
        {lines.map((p) => <p key={p}>{p}</p>)}
    </div>
);

// creating a part (editing null) or changing one
function PartForm({ editing, onSaved, onCancel }) {
    const [form, setForm] = useState({
        reference: editing?.reference ?? "", designation: editing?.designation ?? "", unit: editing?.unit ?? "pièce",
        minQuantity: String(editing?.minQuantity ?? 0), location: editing?.location ?? "",
        unitPrice: editing?.unitPrice != null ? Number(editing.unitPrice).toFixed(2).replace(".", ",") : "", initialQuantity: "0",
    });
    const [busy, setBusy] = useState(false);
    const [problems, setProblems] = useState([]);
    const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }));

    const submit = async (e) => {
        e.preventDefault();
        if (form.unitPrice.trim() && priceOf(form.unitPrice) === null) return setProblems(["Le prix unitaire est un montant en MAD (ex. 1250,50)."]);
        setBusy(true);
        setProblems([]);
        const body = {
            reference: form.reference.trim(), designation: form.designation.trim(), unit: orNull(form.unit),
            minQuantity: Number(form.minQuantity) || 0, location: orNull(form.location),
            unitPrice: form.unitPrice.trim() ? priceOf(form.unitPrice) : null,
            initialQuantity: editing ? null : Number(form.initialQuantity) || 0,
            active: editing ? editing.active : true,
        };
        try {
            const { data } = editing
                ? await apiClient.put(`/api/v1/stock/parts/${editing.id}`, body)
                : await apiClient.post("/api/v1/stock/parts", body);
            onSaved(data);
        }
        catch (err) {
            setProblems(errorLines(err, "La pièce n'a pas pu être enregistrée. Vérifiez votre connexion et réessayez."));
        }
        finally {
            setBusy(false);
        }
        return undefined;
    };

    const field = (key, label, props = {}) => (
        <label className="block text-sm font-medium text-foreground">{label}
            <input value={form[key]} onChange={set(key)} disabled={busy} className={fieldClass} {...props} />
        </label>
    );
    return (
        <form onSubmit={submit} noValidate className="grid gap-3 sm:grid-cols-2">
            {field("reference", "Référence *", { placeholder: "6309-2RS", autoComplete: "off" })}
            {field("designation", "Désignation *", { placeholder: "Roulement 6309" })}
            {field("unit", "Unité", { placeholder: "pièce, m, kg, jeu" })}
            {field("location", "Emplacement", { placeholder: "Rayon B, étagère 3" })}
            {field("minQuantity", "Seuil minimum", { type: "number", min: 0, step: 1, inputMode: "numeric" })}
            {field("unitPrice", "Prix unitaire HT (MAD)", { inputMode: "decimal", placeholder: "1250,50" })}
            {!editing && field("initialQuantity", "Quantité en stock aujourd'hui", { type: "number", min: 0, step: 1, inputMode: "numeric" })}
            <Problems lines={problems} />
            <div className="flex justify-end gap-2 sm:col-span-2">
                <Button type="button" variant="ghost" onClick={onCancel} disabled={busy}>Annuler</Button>
                <Button type="submit" disabled={busy || !form.reference.trim() || !form.designation.trim()}>{busy ? "Enregistrement…" : editing ? "Enregistrer" : "Créer la pièce"}</Button>
            </div>
        </form>
    );
}

// a receipt ("receipt") or an inventory count ("count") of one part
function QuantityForm({ part, kind, onSaved, onCancel }) {
    const receipt = kind === "receipt";
    const [quantity, setQuantity] = useState(receipt ? "" : String(part.quantityOnHand));
    const [comment, setComment] = useState("");
    const [busy, setBusy] = useState(false);
    const [problems, setProblems] = useState([]);

    const submit = async (e) => {
        e.preventDefault();
        setBusy(true);
        setProblems([]);
        try {
            const { data } = receipt
                ? await apiClient.post(`/api/v1/stock/parts/${part.id}/receipt`, { quantity: Number(quantity), comment: orNull(comment) })
                : await apiClient.post(`/api/v1/stock/parts/${part.id}/count`, { counted: Number(quantity), comment: comment.trim() });
            onSaved(data, receipt ? `${quantity} × ${part.reference} réceptionné${Number(quantity) > 1 ? "s" : ""}.` : `Stock de ${part.reference} corrigé : ${data.quantityOnHand}.`);
        }
        catch (err) {
            setProblems(errorLines(err, "Le mouvement n'a pas pu être enregistré."));
        }
        finally {
            setBusy(false);
        }
    };

    const valid = receipt ? Number(quantity) >= 1 : quantity.trim() !== "" && Number(quantity) >= 0 && comment.trim() !== "";
    return (
        <form onSubmit={submit} noValidate className="grid gap-3 sm:grid-cols-[10rem_1fr]">
            <label className="block text-sm font-medium text-foreground">{receipt ? "Quantité reçue" : "Quantité comptée"}
                <input type="number" min={receipt ? 1 : 0} step={1} inputMode="numeric" value={quantity} onChange={(e) => setQuantity(e.target.value)}
                    disabled={busy} className={`${fieldClass} tabular-nums`} />
            </label>
            <label className="block text-sm font-medium text-foreground">{receipt ? "Bon de livraison, fournisseur…" : "Pourquoi ? *"}
                <input value={comment} onChange={(e) => setComment(e.target.value)} disabled={busy}
                    placeholder={receipt ? "BL 2026-1143" : "Inventaire de fin de mois, casse…"} className={fieldClass} />
            </label>
            {!receipt && <p className="text-xs text-muted-foreground sm:col-span-2">Le comptage remplace la quantité en stock ({part.quantityOnHand}) ; la différence est gardée dans l'historique.</p>}
            <Problems lines={problems} />
            <div className="flex justify-end gap-2 sm:col-span-2">
                <Button type="button" variant="ghost" onClick={onCancel} disabled={busy}>Annuler</Button>
                <Button type="submit" disabled={busy || !valid}>{busy ? "Enregistrement…" : receipt ? "Réceptionner" : "Corriger le stock"}</Button>
            </div>
        </form>
    );
}

function Movements({ part }) {
    const [rows, setRows] = useState(null);
    const [error, setError] = useState(false);
    useEffect(() => {
        let cancelled = false;
        apiClient.get(`/api/v1/stock/parts/${part.id}/movements`)
            .then(({ data }) => !cancelled && setRows(data))
            .catch(() => !cancelled && setError(true));
        return () => { cancelled = true; };
    }, [part.id, part.quantityOnHand]);
    if (error) return <p className="text-sm text-crit">L'historique n'a pas pu être chargé.</p>;
    if (!rows) return <p className="text-sm text-muted-foreground">Chargement…</p>;
    if (rows.length === 0) return <p className="text-sm text-muted-foreground">Aucun mouvement pour l'instant.</p>;
    return (
        <ol className="divide-y divide-border text-sm">
            {rows.map((m) => (
                <li key={m.id} className="flex flex-wrap items-baseline gap-x-3 gap-y-0.5 py-2">
                    <span className="w-28 shrink-0 text-xs text-subtle">{formatDateTime(m.occurredAt)}</span>
                    <span className="w-24 shrink-0 font-medium text-foreground">{MOVEMENT_LABEL[m.type] ?? m.type}</span>
                    <span className={cn("w-14 shrink-0 text-right font-data tabular-nums", m.quantity < 0 ? "text-crit" : "text-ok")}>{m.quantity > 0 ? `+${m.quantity}` : m.quantity}</span>
                    <span className="w-16 shrink-0 font-data text-xs tabular-nums text-muted-foreground">→ {m.quantityAfter}</span>
                    <span className="min-w-0 flex-1 text-muted-foreground">
                        {/* a taking out names its intervention; the others their comment */}
                        {m.interventionId
                            ? <Link to={`/atelier/${m.interventionId}`} className="text-primary hover:underline">{m.interventionNumber ?? "Intervention"}</Link>
                            : m.comment}
                        <span className="text-subtle"> · {m.actorEmail}</span>
                    </span>
                </li>
            ))}
        </ol>
    );
}

export default function Stock() {
    const { user } = useAuth();
    const canEdit = STOCK_EDITORS.includes(user?.role);
    const [searchParams, setSearchParams] = useSearchParams();
    const [inactive, setInactive] = useState(false);
    const { data: parts, error, reload } = useList(`/api/v1/stock/parts${inactive ? "?inactive=true" : ""}`);
    const [query, setQuery] = useState("");
    const [lowOnly, setLowOnly] = useState(false);
    const [creating, setCreating] = useState(false);
    const [panel, setPanel] = useState(null); // receipt | count | edit | history, of the open part
    const [notice, setNotice] = useState(null);
    const open = searchParams.get("piece");

    const select = (id, what = null) => { setPanel(what); setSearchParams(id ? { piece: id } : {}); };
    const done = (part, message) => { reload(); setNotice(message); setPanel(null); setCreating(false); setSearchParams({ piece: part.id }); };

    const q = query.trim().toLowerCase();
    const shown = (parts ?? []).filter((p) => (!lowOnly || p.low)
        && (!q || [p.reference, p.designation, p.location].some((v) => v?.toLowerCase().includes(q))));
    const lowCount = (parts ?? []).filter((p) => p.low && p.active).length;

    return (
        <Layout active="stock" wide>
            <div className="flex flex-wrap items-end justify-between gap-3">
                <PageHeader title="Magasin" subtitle="Les pièces de rechange : en stock, réservées par les devis acceptés, disponibles." />
                {canEdit && !creating && <Button onClick={() => { setCreating(true); select(null); }}><Plus aria-hidden="true" /> Nouvelle pièce</Button>}
            </div>
            {notice && <Notice>{notice}</Notice>}

            {creating && (
                <Card title="Nouvelle pièce" className="mt-6">
                    <PartForm editing={null} onCancel={() => setCreating(false)} onSaved={(p) => done(p, `${p.reference} créée.`)} />
                </Card>
            )}

            <div className="mt-6 flex flex-wrap items-center gap-3">
                <label className="relative min-w-0 flex-1">
                    <span className="sr-only">Rechercher une pièce</span>
                    <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-subtle" aria-hidden="true" />
                    <input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Référence, désignation, emplacement…"
                        className={`${fieldClass} mt-0 pl-9`} />
                </label>
                <label className="flex items-center gap-2 text-sm text-muted-foreground">
                    <input type="checkbox" checked={lowOnly} onChange={(e) => setLowOnly(e.target.checked)} className="size-4 accent-primary" />
                    Stock bas{lowCount > 0 && <span className="rounded-sm bg-warn/15 px-1.5 font-data text-[10px] font-semibold text-warn">{lowCount}</span>}
                </label>
                <label className="flex items-center gap-2 text-sm text-muted-foreground">
                    <input type="checkbox" checked={inactive} onChange={(e) => setInactive(e.target.checked)} className="size-4 accent-primary" />
                    Pièces retirées
                </label>
            </div>

            <div className="mt-4">
                {error && <ErrorBanner message={serverMessage(error, "Le magasin n'a pas pu être chargé.")} onRetry={reload} />}
                {!error && parts === null && <ListSkeleton />}
                {parts?.length === 0 && (
                    <EmptyState icon={<Warehouse className="size-5" />} title="Aucune pièce au magasin"
                        hint={canEdit ? "Créez les pièces avec « Nouvelle pièce » : le Chef de projet les choisit ensuite dans ses devis." : "Le magasinier enregistre les pièces."} />
                )}
                {parts?.length > 0 && shown.length === 0 && <p className="text-sm text-muted-foreground">Aucune pièce ne correspond.</p>}
                {shown.length > 0 && (
                    <ul className="space-y-2">
                        {/* the column titles, from sm up */}
                        <li aria-hidden="true" className="hidden grid-cols-[8rem_1fr_5rem_5rem_6rem] gap-3 px-4 font-data text-[10px] uppercase tracking-[0.14em] text-subtle sm:grid">
                            <span>Référence</span><span>Désignation</span><span className="text-right">En stock</span><span className="text-right">Réservé</span><span className="text-right">Disponible</span>
                        </li>
                        {shown.map((p) => {
                            const isOpen = open === p.id;
                            return (
                                <li key={p.id} className={cn("rounded-md border bg-card", isOpen ? "border-input" : "border-border", !p.active && "opacity-70")}>
                                    <button type="button" onClick={() => select(isOpen ? null : p.id)} aria-expanded={isOpen}
                                        className="grid w-full grid-cols-[1fr_auto] items-center gap-x-3 gap-y-1 px-4 py-3 text-left outline-none hover:bg-accent/40 focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-ring sm:grid-cols-[8rem_1fr_5rem_5rem_6rem]">
                                        <span className="font-data text-sm font-semibold text-foreground">{p.reference}</span>
                                        <span className="order-3 col-span-2 min-w-0 truncate text-sm text-foreground sm:order-none sm:col-span-1">
                                            {p.designation}{p.location && <span className="text-muted-foreground"> · {p.location}</span>}
                                        </span>
                                        <span className="hidden text-right font-data text-sm tabular-nums text-muted-foreground sm:block">{p.quantityOnHand}</span>
                                        <span className="hidden text-right font-data text-sm tabular-nums text-muted-foreground sm:block">{p.reserved}</span>
                                        <span className={cn("text-right font-data text-sm font-semibold tabular-nums", p.low ? "text-warn" : "text-foreground")}>
                                            {p.available} <span className="font-normal text-muted-foreground">{p.unit}</span>
                                            {p.low && <span className="ml-1 rounded-sm bg-warn/15 px-1 text-[10px] uppercase">bas</span>}
                                        </span>
                                    </button>
                                    {isOpen && (
                                        <div className="border-t border-border px-4 pb-4 pt-3">
                                            <p className="text-sm text-muted-foreground">
                                                {p.quantityOnHand} en stock · {p.reserved} réservé{p.reserved > 1 ? "s" : ""} par des devis acceptés · seuil {p.minQuantity}
                                                {p.unitPrice != null && ` · ${money.format(Number(p.unitPrice))} HT`}
                                            </p>
                                            <div className="mt-3 flex flex-wrap gap-2">
                                                {canEdit && <>
                                                    <Button size="sm" variant={panel === "receipt" ? "default" : "outline"} onClick={() => setPanel("receipt")}><PackagePlus aria-hidden="true" /> Réception</Button>
                                                    <Button size="sm" variant={panel === "count" ? "default" : "outline"} onClick={() => setPanel("count")}><ClipboardList aria-hidden="true" /> Inventaire</Button>
                                                    <Button size="sm" variant={panel === "edit" ? "default" : "outline"} onClick={() => setPanel("edit")}><Pencil aria-hidden="true" /> Modifier</Button>
                                                </>}
                                                <Button size="sm" variant={panel === "history" ? "default" : "outline"} onClick={() => setPanel("history")}><History aria-hidden="true" /> Historique</Button>
                                            </div>
                                            <div className="mt-4">
                                                {(panel === "receipt" || panel === "count") && (
                                                    <QuantityForm key={panel} part={p} kind={panel} onCancel={() => setPanel(null)} onSaved={done} />
                                                )}
                                                {panel === "edit" && (
                                                    <>
                                                        <PartForm editing={p} onCancel={() => setPanel(null)} onSaved={(saved) => done(saved, `${saved.reference} enregistrée.`)} />
                                                        <button type="button" className="mt-3 text-sm text-muted-foreground underline hover:text-foreground"
                                                            onClick={() => apiClient.put(`/api/v1/stock/parts/${p.id}`, { ...p, active: !p.active })
                                                                .then(({ data }) => done(data, data.active ? `${data.reference} remise au catalogue.` : `${data.reference} retirée : elle n'est plus proposée dans les devis.`))
                                                                .catch((err) => setNotice(serverMessage(err, "La pièce n'a pas pu être modifiée.")))}>
                                                            {p.active ? "Retirer cette pièce du catalogue" : "Remettre cette pièce au catalogue"}
                                                        </button>
                                                    </>
                                                )}
                                                {panel === "history" && <Movements part={p} />}
                                            </div>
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
