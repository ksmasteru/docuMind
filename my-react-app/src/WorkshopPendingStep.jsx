// Steps 12–14, each on its own page (/atelier/:id/etape/:slug), opened once the step is taken
// (WorkshopIntervention.jsx's "Prendre en charge" leads here); "Valider" passes the intervention on.
//   12 Disponibilité PDR (Chef de projet)   the parts the intervention holds against the store: what is short.
//                                           It can be validated anyway (parts may be on order)
//   13 Sortie des pièces (Magasinier)       the same list; "Valider" takes them out of the store, refused
//                                           while one is short (StockService.issueFor)
//   14 Contrôle qualité PDR (Quality)       its work is still to come
//   → 15 Autoriser montage (Pumps Maintenance Lead)
//
//   details ← GET  /api/v1/interventions/:id          (availableActions, quoteId)
//   parts   ← GET  /api/v1/stock/interventions/:id    (steps 12–13: { parts, outsideStock, shortage })
//   take    → POST /api/v1/interventions/:id/actions  ({ action: TAKE }), if the page is opened before taking it
//   valider → POST /api/v1/interventions/:id/actions  ({ action: VALIDATE })
import Layout from "./Layout";
import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { Hourglass, Warehouse } from "lucide-react";
import { apiClient } from "./apiClient";
import { Card, ErrorBanner, ListSkeleton } from "./managerUi";
import { serverMessage } from "./managerUtils";
import { UrgentBadge } from "./Workshop";
import { PENDING_STEPS, ROLE_LABEL, STEP_STATUS, stepLabel } from "./workshopUtils";

const WorkshopPendingStep = () => {
    const { id, slug } = useParams();
    // the step this page is for
    const [code, page] = Object.entries(PENDING_STEPS).find(([, p]) => p.slug === slug) ?? [null, null];
    const navigate = useNavigate();
    const [details, setDetails] = useState(null); // null = still loading
    const [parts, setParts] = useState(null);     // steps 12–13: what the intervention holds; null = loading
    const [partsError, setPartsError] = useState(null);
    const [loadError, setLoadError] = useState(null);
    const [attempt, setAttempt] = useState(0);
    const [busy, setBusy] = useState(false);
    const [actionError, setActionError] = useState(null);

    // attempt: bumped by Retry, and once the step is taken
    useEffect(() => {
        const load = async () => {
            try {
                const { data } = await apiClient.get(`/api/v1/interventions/${id}`);
                setLoadError(null);
                setDetails(data);
            }
            catch (err) {
                console.log("Error while fetching the intervention", err);
                setLoadError(serverMessage(err, "L'intervention n'a pas pu être chargée. Vérifiez votre connexion et réessayez."));
            }
        };
        load();
    }, [id, attempt]);

    useEffect(() => {
        if (!page?.stock) return undefined;
        let cancelled = false;
        apiClient.get(`/api/v1/stock/interventions/${id}`)
            .then(({ data }) => { if (!cancelled) { setParts(data); setPartsError(null); } })
            .catch((err) => !cancelled && setPartsError(serverMessage(err, "Les pièces n'ont pas pu être chargées.")));
        return () => { cancelled = true; };
    }, [id, attempt, page?.stock]);

    const run = async (action, done) => {
        setBusy(true);
        setActionError(null);
        try {
            await apiClient.post(`/api/v1/interventions/${id}/actions`, { action, comment: null });
            done();
        }
        catch (err) {
            console.log(`Error on ${action}`, err);
            setActionError(serverMessage(err, "L'action n'a pas pu être enregistrée. Vérifiez votre connexion et réessayez."));
        }
        finally {
            setBusy(false);
        }
    };

    const take = () => run("TAKE", () => setAttempt((n) => n + 1));

    // back to the queue: the intervention has left the Chef de projet's steps
    const validate = () => run("VALIDATE", () => {
        const next = details.nextStep;
        navigate("/atelier", { state: { notice:
            `${details.number} validée. Elle passe à l'étape ${stepLabel(next)} (${ROLE_LABEL[next.role] ?? next.role}).` } });
    });

    const backLink = (
        <Link to={`/atelier/${id}`} className="text-sm text-slate-500 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100">
            ← {details?.number ?? "Intervention"}
        </Link>
    );

    if (details === null) {
        return (
        <Layout active="workshop">
            {backLink}
            <div className="mt-4">{loadError ? <ErrorBanner message={loadError} onRetry={() => setAttempt((n) => n + 1)} /> : <ListSkeleton />}</div>
        </Layout>)
    }

    const actions = details.availableActions ?? [];
    const onThisStep = code !== null && details.currentStep.code === code;
    // step 13 can't take out what the store doesn't have (the server refuses it too)
    const blocked = page?.stock === "issue" && !!parts?.shortage;
    const stepStatus = STEP_STATUS[details.stepStatus];

    return (
    <Layout active="workshop">
        {backLink}

        <header className="mt-4">
            <h1 className="text-xl font-semibold text-slate-900 dark:text-slate-100">{page?.title ?? "Étape"}</h1>
            <p className="mt-1 flex flex-wrap items-center gap-2 text-sm text-slate-500 dark:text-slate-400">
                {details.number} · {details.equipmentId} · {stepLabel(details.currentStep)}
                {details.urgent && <UrgentBadge />}
                <span className={`rounded-full px-2 py-0.5 text-xs font-semibold ${stepStatus?.style}`}>{stepStatus?.label}</span>
            </p>
        </header>

        <div className="mt-6 space-y-6">
            <Card title={page?.card ?? "Étape"}
                subtitle={page?.stock === "issue" ? "Valider sort ces pièces du magasin : le stock baisse d'autant."
                    : page?.stock === "check" ? "Les pièces réservées par le devis accepté, face au stock du magasin." : null}>
                {page?.stock ? (
                    <StepParts parts={parts} error={partsError} issue={page.stock === "issue"} id={id} quoteId={details.quoteId} />
                ) : (
                <div className="flex flex-col items-center px-4 py-8 text-center">
                    <span className="flex h-12 w-12 items-center justify-center rounded-full bg-[#1A75BC]/10 text-[#1A75BC] dark:bg-[#5BC6E8]/15 dark:text-[#5BC6E8]">
                        <Hourglass className="h-6 w-6" aria-hidden="true" />
                    </span>
                    <p className="mt-3 font-medium text-slate-900 dark:text-slate-100">Bientôt disponible</p>
                    <p className="mt-1 max-w-md text-sm text-slate-500 dark:text-slate-400">
                        {page?.soon} En attendant, validez cette étape pour transmettre l'intervention {page?.to}.
                    </p>
                    {details.quoteId && (
                        <Link to={`/atelier/${id}/devis/${details.quoteId}`}
                            className="mt-4 text-sm font-medium text-[#1A75BC] hover:underline dark:text-[#5BC6E8]">
                            Voir les pièces du devis
                        </Link>
                    )}
                </div>
                )}

                {actionError && (
                    <p className="mt-2 rounded-xl border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700 dark:border-red-900 dark:bg-red-950 dark:text-red-300">
                        {actionError}
                    </p>
                )}

                <div className="mt-4 flex flex-wrap items-center justify-end gap-3 border-t border-slate-200 pt-4 dark:border-slate-700">
                    {!onThisStep && (
                        <p className="text-sm text-slate-500 dark:text-slate-400">Cette intervention n'est plus à cette étape.</p>
                    )}
                    {onThisStep && actions.includes("TAKE") && (
                        <button type="button" onClick={take} disabled={busy}
                            className="rounded-lg bg-[#1A75BC] px-4 py-2 text-sm font-medium text-white transition hover:bg-[#0F2A49] disabled:opacity-50">
                            Prendre en charge
                        </button>
                    )}
                    {onThisStep && actions.includes("VALIDATE") && blocked && (
                        <p className="text-sm text-amber-700 dark:text-amber-400">Des pièces manquent : réceptionnez-les au Magasin pour pouvoir les sortir.</p>
                    )}
                    {onThisStep && actions.includes("VALIDATE") && (
                        <button type="button" onClick={validate} disabled={busy || blocked}
                            className="rounded-lg bg-emerald-600 px-4 py-2 text-sm font-medium text-white transition hover:bg-emerald-700 disabled:opacity-50">
                            {busy ? "Validation…" : "Valider"}
                        </button>
                    )}
                    {onThisStep && actions.length === 0 && (
                        <p className="text-sm text-slate-500 dark:text-slate-400">
                            Seul le {ROLE_LABEL[details.currentStep.role] ?? details.currentStep.role} qui a pris cette étape en charge peut la valider.
                        </p>
                    )}
                </div>
            </Card>
        </div>
    </Layout>)
}

// steps 12–13: each part the intervention holds against the store, then the devis' lines typed freely
const PART_STATUS = { PLANNED: "Pas encore réservée", RESERVED: "Réservée", ISSUED: "Sortie", RELEASED: "Rendue" };

const StepParts = ({ parts, error, issue, id, quoteId }) => {
    if (error) return <p role="alert" className="text-sm text-red-700 dark:text-red-300">{error}</p>;
    if (!parts) return <p className="text-sm text-slate-500 dark:text-slate-400">Chargement des pièces…</p>;
    const none = parts.parts.length === 0;
    return (
        <div className="space-y-4">
            {none ? (
                <div className="flex flex-col items-center px-4 py-6 text-center">
                    <span className="flex h-10 w-10 items-center justify-center rounded-full bg-[#1A75BC]/10 text-[#1A75BC] dark:bg-[#5BC6E8]/15 dark:text-[#5BC6E8]">
                        <Warehouse className="h-5 w-5" aria-hidden="true" />
                    </span>
                    <p className="mt-2 text-sm text-slate-600 dark:text-slate-300">
                        Aucune pièce du magasin dans le devis{parts.outsideStock.length ? " : ses lignes sont saisies librement, à préparer à la main." : "."}
                    </p>
                </div>
            ) : (
                <ul className="divide-y divide-slate-100 dark:divide-slate-700">
                    {parts.parts.map((p) => (
                        <li key={p.partId} className="flex flex-wrap items-baseline gap-x-3 gap-y-1 py-2.5 text-sm">
                            <span className="w-24 shrink-0 font-mono text-xs font-semibold text-slate-700 dark:text-slate-200">{p.reference}</span>
                            <span className="min-w-0 flex-1 text-slate-800 dark:text-slate-200">
                                {p.designation}
                                {p.location && <span className="text-slate-500 dark:text-slate-400"> · {p.location}</span>}
                            </span>
                            <span className="tabular-nums text-slate-800 dark:text-slate-200">{p.quantity} {p.unit}</span>
                            <span className={`tabular-nums ${p.isShort ? "font-semibold text-red-700 dark:text-red-400" : "text-slate-500 dark:text-slate-400"}`}>
                                {p.onHand} en stock{p.isShort ? ` · manque ${p.quantity - p.onHand}` : ""}
                            </span>
                            {p.reservedElsewhere > 0 && <span className="text-xs text-slate-500 dark:text-slate-400">{p.reservedElsewhere} réservée{p.reservedElsewhere > 1 ? "s" : ""} ailleurs</span>}
                            <span className="rounded-full bg-slate-100 px-2 py-0.5 text-xs text-slate-600 dark:bg-slate-700 dark:text-slate-300">{PART_STATUS[p.status] ?? p.status}</span>
                        </li>
                    ))}
                </ul>
            )}
            {parts.shortage && (
                <p className="rounded-xl border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-800 dark:border-amber-900 dark:bg-amber-950 dark:text-amber-300">
                    {issue ? "Le stock ne couvre pas toutes les pièces : la sortie sera possible une fois les pièces réceptionnées."
                        : "Le stock ne couvre pas toutes les pièces. Vous pouvez valider (pièces en commande) : le magasinier ne pourra les sortir qu'une fois réceptionnées."}
                </p>
            )}
            {parts.outsideStock.length > 0 && !none && (
                <div>
                    <p className="text-xs font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400">Hors magasin (saisies librement)</p>
                    <ul className="mt-1 text-sm text-slate-700 dark:text-slate-300">
                        {parts.outsideStock.map((l, i) => <li key={i}>{l.quantity} × {l.designation}</li>)}
                    </ul>
                </div>
            )}
            <div className="flex flex-wrap gap-4 text-sm">
                {quoteId && <Link to={`/atelier/${id}/devis/${quoteId}`} className="font-medium text-[#1A75BC] hover:underline dark:text-[#5BC6E8]">Voir le devis</Link>}
                <Link to="/magasin" className="font-medium text-[#1A75BC] hover:underline dark:text-[#5BC6E8]">Ouvrir le Magasin</Link>
            </div>
        </div>
    );
};

export default WorkshopPendingStep;
