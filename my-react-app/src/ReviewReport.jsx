// A sent report, read by the manager who created its task. Opened from the Review page as
// /review/:submissionId?taskId=…&title=…, the mobile app's review screen.
//
//   report  ← GET  /api/v1/submissions/{id}          (SubmissionReport, the PDF's data)
//   pdf     ← GET  /api/v1/submissions/{id}/preview  (one base64 PNG per page)
//           ← GET  /api/v1/submissions/{id}/pdf      (the file, for the download button)
//   approve → POST /api/v1/task/{taskId}/approve     (SUBMITTED -> APPROVED; { comment }: what is done about
//                                                     a non-conforming report, « Suite donnée », required for one)
//   return  → POST /api/v1/task/{taskId}/return      (SUBMITTED -> RETURNED, with a comment)
//   manage  ← GET  /api/v1/submissions/{id}/manage   (for a manager: the PDF's name, « Modifier le rapport » offered or not)
//           → PUT  /api/v1/submissions/{id}/pdf-name (the name he gives the downloadable PDF, next to the title)
//   edit    → /review/{id}/modifier                  (EditReport.jsx: a new version of the report, made by the manager)
//
// Laid out like the sheet the technician filled, but nothing here can be changed. After a
// decision the page goes back to the Review list, where the task is gone.
// report.review says what became of it (validated by whom and when, sent back, still waiting) and
// holds the task's history: both are shown to whoever reads the report, the technician included.
import Layout from "./Layout";
import { useEffect, useState } from "react";
import { Link, useNavigate, useParams, useSearchParams } from "react-router-dom";
import { Pencil } from "lucide-react";
import { apiClient } from "./apiClient";
import { ErrorBanner, SectionLabel } from "./managerUi";
import { buttonBase, serverMessage } from "./managerUtils";

const STATUS_INFO = {
    CONFORME:     { label: "Conforme",      style: "border-emerald-200 bg-emerald-50 text-emerald-800 dark:border-emerald-900 dark:bg-emerald-950 dark:text-emerald-300" },
    NON_CONFORME: { label: "Non conforme",  style: "border-red-200 bg-red-50 text-red-700 dark:border-red-900 dark:bg-red-950 dark:text-red-300" },
};

// the server stores Bon / Mauvais in lowercase
const choiceOf = (value) => {
    const v = value?.trim().toLowerCase();
    return v === "bon" || v === "mauvais" ? v : null;
};

const cardClass = "rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-700 dark:bg-slate-800";

const ReviewReport = () => {
    const { id } = useParams();
    const [searchParams] = useSearchParams();
    const taskId = searchParams.get("taskId");
    const title = searchParams.get("title");
    const navigate = useNavigate();

    // the manager's decision, on the task (SUBMITTED -> APPROVED / RETURNED)
    const send = async (action, comment) => {
        await apiClient.post(`/api/v1/task/${taskId}/${action}`, comment ? { comment } : undefined);
        navigate("/review", { state: { notice: `${action === "approve" ? "Rapport approuvé" : "Rapport renvoyé"} : « ${title} ».` } });
    };

    return (
    <Layout active="review">
        <Link to="/review" className="text-sm text-slate-500 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100">
            ← Rapports à valider
        </Link>

        <div className="mt-4">
            <ReportView submissionId={id}>
                {/* decided on only while it waits: another manager may have validated it meanwhile */}
                {(report) => taskId && (!report.review || report.review.state === "PENDING") && (
                    <ReviewDecision send={send} followUpRequired={report.status === "NON_CONFORME"}
                        confirmText={`Approuver le rapport ? La tâche « ${title || report.title} » sera clôturée.`} />
                )}
            </ReportView>
        </div>
    </Layout>)
}

// One sent report, read-only: its facts, every answer, the remarks and the PDF. Also the
// Workshop Lead's review step (WorkshopReport.jsx). children(report): what goes under it, the decision.
export const ReportView = ({ submissionId, children }) => {
    const [report, setReport] = useState(null);
    const [attempt, setAttempt] = useState(0);
    const [loadError, setLoadError] = useState(null);
    // what a manager may do with it (its PDF's name, « Modifier le rapport »); null while loading or refused
    const [manage, setManage] = useState(null);
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();

    useEffect(() => {
        let cancelled = false;
        const load = async () => {
            try {
                const { data } = await apiClient.get(`/api/v1/submissions/${submissionId}/manage`);
                if (!cancelled) setManage(data);
            }
            catch (err) {
                console.log("Error while fetching what the manager may do", err);
            }
        };
        load();
        return () => { cancelled = true; };
    }, [submissionId]);

    // attempt: bumped by Retry to run this again
    useEffect(() => {
        const loadReport = async () => {
            try {
                const { data } = await apiClient.get(`/api/v1/submissions/${submissionId}`);
                setLoadError(null);
                setReport(data);
            }
            catch (err) {
                console.log("Error while fetching the report", err);
                setLoadError(serverMessage(err, "Le rapport n'a pas pu être chargé. Vérifiez votre connexion et réessayez."));
            }
        };
        loadReport();
    }, [submissionId, attempt]);

    const onRetry = () => {
        setLoadError(null);
        setAttempt((n) => n + 1);
    };

    if (!report)
        return loadError ? <ErrorBanner message={loadError} onRetry={onRetry} />
            : <p className="text-sm text-slate-500 dark:text-slate-400">Chargement du rapport…</p>;

    return (
    <div className="space-y-3">
        <header className="mb-5">
            <div className="flex items-center gap-2 text-xs">
                <span className="rounded-full bg-[#1A75BC]/10 px-2 py-0.5 font-semibold text-[#1A75BC] dark:bg-[#5BC6E8]/15 dark:text-[#5BC6E8]">
                    {report.type}
                </span>
                <span className="text-slate-500 dark:text-slate-400">v{report.version}</span>
            </div>
            <div className="mt-2 flex flex-wrap items-start justify-between gap-3">
                <h1 className="text-xl font-semibold text-slate-900 dark:text-slate-100">{report.title}</h1>
                {/* the manager names the PDF he downloads (meeting of 02/12/2026) */}
                {manage?.manager && <PdfName submissionId={submissionId} manage={manage} onSaved={(pdfName) => setManage((m) => ({ ...m, pdfName }))} />}
            </div>
            {manage?.editedBy && (
                <p className="mt-1 text-sm text-amber-800 dark:text-amber-300">Version modifiée par {manage.editedBy}, à partir de celle du technicien.</p>
            )}
            {report.instructions && (
                <p className="mt-1 whitespace-pre-line text-sm text-slate-500 dark:text-slate-400">{report.instructions}</p>
            )}
            {/* the manager rewrites the report: a new version, the PDF made from it */}
            {manage?.manager && (manage.editable ? (
                <button type="button"
                    onClick={() => navigate(`/review/${submissionId}/modifier?${new URLSearchParams({
                        ...(manage.taskId ? { taskId: manage.taskId } : {}),
                        ...(searchParams.get("title") ? { title: searchParams.get("title") } : {}),
                    })}`)}
                    className={`${buttonBase} mt-3 inline-flex items-center gap-1.5 border border-[#1A75BC] text-[#1A75BC] hover:bg-[#1A75BC]/10 dark:border-[#5BC6E8] dark:text-[#5BC6E8]`}>
                    <Pencil className="h-4 w-4" aria-hidden="true" /> Modifier le rapport
                </button>
            ) : manage.notEditable && (
                <p className="mt-2 text-xs text-slate-500 dark:text-slate-400">{manage.notEditable}</p>
            ))}
        </header>

        <dl className={`${cardClass} grid grid-cols-2 gap-x-4 gap-y-3`}>
            <Fact label="Emplacement" value={report.equipment} />
            <Fact label="Date d'inspection" value={report.inspectionDate} />
            <Fact label="Technicien" value={report.inspector} />
            <Fact label="Envoyé le" value={report.submittedAt} />
        </dl>

        {STATUS_INFO[report.status] && (
            <p className={`rounded-2xl border px-4 py-2.5 text-sm font-semibold ${STATUS_INFO[report.status].style}`}>
                {STATUS_INFO[report.status].label}
            </p>
        )}

        <ReviewState review={report.review} />

        {(report.answers ?? []).map((row) => <AnswerRow key={row.position} row={row} />)}

        {/* v2: the parts the technician added (« + Ajouter une pièce ») */}
        {(report.extraParts ?? []).map((part, i) => (
            <div key={`extra-${i}`} className={cardClass}>
                <p className="text-sm font-medium text-slate-900 dark:text-slate-100">Pièce ajoutée : {part.name}</p>
                <div className="mt-3 space-y-2 text-sm text-slate-700 dark:text-slate-200">
                    <Gallery photos={part.photos} captions={part.captions} label={part.name} />
                    {part.findings && <p><span className="text-slate-500 dark:text-slate-400">Constats : </span>{part.findings}</p>}
                    {part.comment && <p className="whitespace-pre-line"><span className="text-slate-500 dark:text-slate-400">Commentaire : </span>{part.comment}</p>}
                    {part.recommendation && <p><span className="text-slate-500 dark:text-slate-400">Recommandation : </span>{part.recommendation}</p>}
                </div>
            </div>
        ))}

        <div className={cardClass}>
            <SectionLabel>Remarques</SectionLabel>
            <p className={`mt-1 whitespace-pre-line text-sm ${report.remarks ? "text-slate-700 dark:text-slate-200" : "italic text-slate-400"}`}>
                {report.remarks || "Aucune remarque."}
            </p>
        </div>

        <ReportPdf submissionId={submissionId} fileName={manage ? `${manage.pdfName || manage.defaultPdfName}.pdf` : null} />

        <Trail review={report.review} />

        {children?.(report)}
    </div>)
};

// what became of the report: validated (by whom, when, what is done about a non-conformity), sent back
// (what to redo), or still waiting. Nothing for a report that answers no task
const REVIEW_STATE = {
    APPROVED: "border-emerald-200 bg-emerald-50 text-emerald-900 dark:border-emerald-900 dark:bg-emerald-950 dark:text-emerald-200",
    PENDING:  "border-sky-200 bg-sky-50 text-sky-900 dark:border-sky-900 dark:bg-sky-950 dark:text-sky-200",
    RETURNED: "border-orange-200 bg-orange-50 text-orange-900 dark:border-orange-900 dark:bg-orange-950 dark:text-orange-200",
    REJECTED: "border-red-200 bg-red-50 text-red-800 dark:border-red-900 dark:bg-red-950 dark:text-red-200",
};

const ReviewState = ({ review }) => {
    if (!review?.state || !REVIEW_STATE[review.state]) return null;
    const by = review.reviewer ? `par ${review.reviewer} le ${review.reviewedAt}` : "";
    return (
        <div className={`rounded-2xl border px-4 py-2.5 text-sm ${REVIEW_STATE[review.state]}`} role="status">
            <p className="font-semibold">
                {review.state === "APPROVED" && `Validé ${by}`}
                {review.state === "PENDING" && "En attente de validation"}
                {review.state === "RETURNED" && `Renvoyé pour correction ${by}`}
                {review.state === "REJECTED" && `Rejeté ${by}`}
            </p>
            {review.comment && (
                <p className="mt-1 whitespace-pre-line">
                    <span className="font-medium">{review.state === "APPROVED" ? "Suite donnée : " : "Demande : "}</span>{review.comment}
                </p>
            )}
            {review.state === "RETURNED" && <p className="mt-1 text-xs opacity-80">Cette version a été remplacée, ou le sera, par un rapport corrigé.</p>}
        </div>
    );
};

// the task's history: sent, accepted, report sent, sent back (with the comment), sent again, validated
const Trail = ({ review }) => {
    if (!review?.trail?.length) return null;
    return (
        <div className={cardClass}>
            <SectionLabel>Historique</SectionLabel>
            <ol className="mt-2 space-y-2">
                {review.trail.map((step, i) => (
                    <li key={i} className="border-l-2 border-slate-200 pl-3 text-sm dark:border-slate-600">
                        <p className="text-slate-800 dark:text-slate-100">
                            <span className="font-medium">{step.what}</span>
                            <span className="text-slate-500 dark:text-slate-400"> · {step.by} · {step.at}</span>
                        </p>
                        {step.comment && <p className="mt-0.5 whitespace-pre-line text-slate-600 dark:text-slate-300">« {step.comment} »</p>}
                    </li>
                ))}
            </ol>
        </div>
    );
};

const Fact = ({ label, value }) => (
    <div>
        <dt className="text-xs font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400">{label}</dt>
        <dd className="mt-0.5 text-sm text-slate-800 dark:text-slate-200">{value || "—"}</dd>
    </div>
);

// One answered question. The report carries no answer type, so it's read from the value:
// a photo, Bon / Mauvais, or typed text. A photo answer whose image couldn't be read has
// neither value nor photo.
const AnswerRow = ({ row }) => {
    const choice = choiceOf(row.value);

    return (
    <div className={`${cardClass} ${choice === "mauvais" ? "border-l-4 border-l-red-500" : ""}`}>
        <div className="flex items-start gap-3">
            <span className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-slate-100 text-xs font-semibold text-slate-600 dark:bg-slate-700 dark:text-slate-300">
                {row.position}
            </span>
            <div className="min-w-0 flex-1">
                <p className="text-sm font-medium text-slate-900 dark:text-slate-100">{row.labelFr}</p>
                {row.labelAr && <p dir="rtl" className="mt-0.5 text-sm text-slate-500 dark:text-slate-400">{row.labelAr}</p>}
                {row.critical && <p className="mt-0.5 text-xs font-semibold text-orange-700 dark:text-orange-400">⚠ Critique</p>}
            </div>
        </div>

        <div className="mt-3 pl-9">
            {row.photos?.length > 1 || row.captions?.some((c) => c.title || c.comment) ? (
                <Gallery photos={row.photos} captions={row.captions} label={`point ${row.position}`} />
            ) : row.photo ? (
                <img src={row.photo} alt={`Photo du point ${row.position}`}
                    className="max-h-80 rounded-lg border border-slate-200 object-contain dark:border-slate-700" />
            ) : row.answerType === "MEASURE" && row.data?.readings?.length > 0 ? (
                <Readings data={row.data} />
            ) : row.answerType === "PARTS_SUMMARY" && row.data ? (
                <SummaryTable rows={row.data.rows ?? []} />
            ) : choice ? (
                <div className="flex gap-2">
                    <ChoiceDisplay label="Bon" good selected={choice === "bon"} />
                    <ChoiceDisplay label="Mauvais" selected={choice === "mauvais"} />
                </div>
            ) : row.value ? (
                <p className="whitespace-pre-line text-sm text-slate-700 dark:text-slate-200">{row.value}</p>
            ) : (
                <p className="text-sm italic text-slate-400">{row.answerType === "IMAGE" ? "Photo indisponible" : "Non renseigné"}</p>
            )}

            {row.comment && (
                <div className="mt-3">
                    <SectionLabel>Commentaire</SectionLabel>
                    <p className="mt-1 whitespace-pre-line text-sm text-slate-700 dark:text-slate-200">{row.comment}</p>
                </div>
            )}
        </div>
    </div>)
};

// v2: several photos, each with its title and comment
const Gallery = ({ photos = [], captions = [], label }) => photos.length === 0 ? null : (
    <div className={`grid gap-2 ${photos.length === 1 ? "grid-cols-1 sm:grid-cols-2" : "grid-cols-2 sm:grid-cols-3"}`}>
        {photos.map((src, i) => (
            <figure key={i} className="overflow-hidden rounded-lg border border-slate-200 dark:border-slate-700">
                <img src={src} alt={captions[i]?.title || `Photo ${i + 1} : ${label}`} className="h-36 w-full object-cover" />
                {(captions[i]?.title || captions[i]?.comment) && (
                    <figcaption className="px-2 py-1.5 text-xs">
                        {captions[i]?.title && <span className="block font-medium text-slate-800 dark:text-slate-100">{captions[i].title}</span>}
                        {captions[i]?.comment && <span className="block text-slate-500 dark:text-slate-400">{captions[i].comment}</span>}
                    </figcaption>
                )}
            </figure>
        ))}
    </div>
);

const fr = (n) => (n === null || n === undefined ? "—" : String(n).replace(".", ","));

// v2: every reading of a measure, and their average
const Readings = ({ data }) => {
    const unit = data.unit ? ` ${data.unit}` : "";
    return (
        <table className="text-sm">
            <tbody className="divide-y divide-slate-100 dark:divide-slate-700">
                {(data.readings ?? []).map((r, i) => (
                    <tr key={i}><td className="py-0.5 pr-4 text-slate-500 dark:text-slate-400">Prise {i + 1}</td><td className="tabular-nums text-slate-800 dark:text-slate-200">{fr(r)}{unit}</td></tr>
                ))}
                <tr className="font-medium"><td className="py-1 pr-4 text-slate-700 dark:text-slate-200">Moyenne</td>
                    <td className={`tabular-nums ${data.out ? "text-red-700 dark:text-red-300" : "text-slate-900 dark:text-slate-100"}`}>
                        {fr(data.average)}{data.average !== null ? unit : ""}
                        {data.out && <span className="ml-2 rounded-full bg-red-50 px-2 py-0.5 text-xs font-semibold text-red-700 dark:bg-red-950 dark:text-red-300">Hors tolérance</span>}
                    </td></tr>
            </tbody>
        </table>
    );
};

// v2: the parts summary, the technical recommendation apart from the client's decision
const SummaryTable = ({ rows }) => (
    <div className="overflow-x-auto">
        <table className="w-full min-w-[36rem] text-left text-sm">
            <thead className="text-xs uppercase tracking-wide text-slate-500 dark:text-slate-400">
                <tr>{["Qté", "Pièce", "Code", "Recommandation", "Décision client", "Remarque"].map((h) => <th key={h} className="py-1 pr-3 font-semibold">{h}</th>)}</tr>
            </thead>
            <tbody className="divide-y divide-slate-100 text-slate-800 dark:divide-slate-700 dark:text-slate-200">
                {rows.map((r, i) => (
                    <tr key={i}>
                        <td className="py-1 pr-3 tabular-nums">{r.quantity ?? "—"}</td>
                        <td className="py-1 pr-3">{r.description}</td>
                        <td className="py-1 pr-3">{r.code ?? "—"}</td>
                        <td className="py-1 pr-3">{r.recommendation ?? "—"}</td>
                        <td className="py-1 pr-3">{r.decision ?? "—"}</td>
                        <td className="py-1 pr-3">{r.remark ?? "—"}</td>
                    </tr>
                ))}
            </tbody>
        </table>
    </div>
);

// the sheet's Bon / Mauvais button, as a picture of the answer: nothing to press
const ChoiceDisplay = ({ label, good, selected }) => {
    const on = good
        ? "border-emerald-300 bg-emerald-50 text-emerald-800 dark:border-emerald-800 dark:bg-emerald-950 dark:text-emerald-300"
        : "border-red-300 bg-red-50 text-red-700 dark:border-red-800 dark:bg-red-950 dark:text-red-300";
    return (
        <span className={`rounded-full border px-3 py-1 text-sm ${
            selected ? `font-semibold ${on}` : "border-slate-200 text-slate-400 dark:border-slate-700 dark:text-slate-500"
        }`}>
            {good ? "✓" : "✕"} {label}
        </span>
    );
};

// The PDF the server builds from the same report, shown as page images, plus a download.
// fileName: the name the manager gave the PDF (or its default one); else the server's
const ReportPdf = ({ submissionId, fileName = null }) => {
    const [pages, setPages] = useState(null); // base64 PNGs; null while loading
    const [attempt, setAttempt] = useState(0);
    const [previewError, setPreviewError] = useState(false);
    const [downloading, setDownloading] = useState(false);
    const [downloadError, setDownloadError] = useState(false);

    // attempt: bumped by Retry to run this again
    useEffect(() => {
        const loadPreview = async () => {
            try {
                const { data } = await apiClient.get(`/api/v1/submissions/${submissionId}/preview`);
                setPreviewError(false);
                if (data.pages?.length) setPages(data.pages);
                else setPreviewError(true);
            }
            catch (err) {
                console.log("Error while fetching the report preview", err);
                setPreviewError(true);
            }
        };
        loadPreview();
    }, [submissionId, attempt]);

    const retryPreview = () => {
        setPreviewError(false);
        setPages(null);
        setAttempt((n) => n + 1);
    };

    const download = async () => {
        setDownloading(true);
        setDownloadError(false);
        try {
            const response = await apiClient.get(`/api/v1/submissions/${submissionId}/pdf`, { responseType: "blob" });
            // the server's name ("checklist-MP1-12-10-2026.pdf"), when CORS lets the header through
            const disposition = response.headers["content-disposition"] ?? "";
            const utf8 = disposition.match(/filename\*=UTF-8''([^;]+)/i)?.[1];
            const name = fileName ?? (utf8 ? decodeURIComponent(utf8) : null)
                ?? disposition.match(/filename="([^"]+)"/)?.[1] ?? `checklist-${submissionId}.pdf`;
            const url = URL.createObjectURL(response.data);
            const a = document.createElement("a");
            a.href = url;
            a.download = name;
            a.click();
            URL.revokeObjectURL(url);
        }
        catch (err) {
            console.log("Error while downloading the report", err);
            setDownloadError(true);
        }
        finally {
            setDownloading(false);
        }
    };

    return (
    <div className={cardClass}>
        <div className="flex items-center justify-between gap-3">
            <SectionLabel>Rapport PDF</SectionLabel>
            <button type="button" onClick={download} disabled={downloading}
                className={`${buttonBase} border border-slate-300 text-slate-700 hover:bg-slate-100 dark:border-slate-600 dark:text-slate-200 dark:hover:bg-slate-700`}>
                {downloading ? "Téléchargement…" : "Télécharger le PDF"}
            </button>
        </div>
        {downloadError && <p className="mt-2 text-sm text-red-700 dark:text-red-300">Le téléchargement a échoué. Réessayez.</p>}

        {pages === null && !previewError && (
            <p className="mt-3 text-sm text-slate-500 dark:text-slate-400">Génération du rapport…</p>
        )}

        {previewError && (
            <div className="mt-3"><ErrorBanner message="L'aperçu n'a pas pu être chargé." onRetry={retryPreview} /></div>
        )}

        {pages?.map((page, i) => (
            <img key={i} src={`data:image/png;base64,${page}`} alt={`Page ${i + 1} du rapport`}
                className="mt-3 w-full rounded-lg border border-slate-200 bg-white dark:border-slate-700" />
        ))}
    </div>)
};

// The name of the downloadable PDF, next to the report's title: the manager's, or the default one shown as a hint.
// Saved with the report (PUT /api/v1/submissions/{id}/pdf-name); blank goes back to the default one
const PdfName = ({ submissionId, manage, onSaved }) => {
    const [name, setName] = useState(manage.pdfName ?? "");
    const [state, setState] = useState("idle"); // idle | saving | saved | error
    const changed = name.trim() !== (manage.pdfName ?? "");
    const save = async () => {
        setState("saving");
        try {
            const { data } = await apiClient.put(`/api/v1/submissions/${submissionId}/pdf-name`, { name: name.trim() });
            const saved = name.trim() ? data.pdfName : "";
            setName(saved);
            onSaved(saved || null);
            setState("saved");
        }
        catch (err) {
            console.log("Error while naming the PDF", err);
            setState("error");
        }
    };
    return (
        <div className="w-full max-w-sm">
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400" htmlFor="pdf-name">Nom du PDF</label>
            <div className="mt-1 flex items-center gap-2">
                <input id="pdf-name" value={name} maxLength={150} onChange={(e) => { setName(e.target.value); setState("idle"); }}
                    onKeyDown={(e) => { if (e.key === "Enter" && changed) save(); }}
                    placeholder={manage.defaultPdfName}
                    className="min-w-0 flex-1 rounded-lg border border-slate-300 bg-white px-2 py-1.5 text-sm text-slate-900 dark:border-slate-600 dark:bg-slate-900 dark:text-slate-100" />
                <span className="text-sm text-slate-500 dark:text-slate-400">.pdf</span>
                <button type="button" onClick={save} disabled={!changed || state === "saving"}
                    className={`${buttonBase} bg-[#1A75BC] text-white hover:bg-[#0F2A49]`}>
                    {state === "saving" ? "…" : "Enregistrer"}
                </button>
            </div>
            {state === "saved" && <p className="mt-1 text-xs text-emerald-700 dark:text-emerald-400">Nom enregistré : le PDF se télécharge sous ce nom.</p>}
            {state === "error" && <p className="mt-1 text-xs text-red-700 dark:text-red-300">Le nom n'a pas pu être enregistré. Réessayez.</p>}
        </div>
    );
};

// Approve, or send back with what to redo. send(action, comment): "approve" | "return", resolves
// once done (the caller navigates away), throws to show the server's refusal here.
// confirmText: asked before approving, which closes the task for good.
// followUpRequired: the report is non-conforming, so validating it asks what is done about it
// (« Suite donnée »), kept with the validation and printed on the report
export const ReviewDecision = ({ send, confirmText, approveLabel = "Approuver", followUpRequired = false }) => {
    const [returning, setReturning] = useState(false);
    const [following, setFollowing] = useState(false);
    const [followUp, setFollowUp] = useState("");
    const [comment, setComment] = useState("");
    const [sending, setSending] = useState(null); // 'approve' | 'return' | null
    const [error, setError] = useState("");

    const run = async (action) => {
        setSending(action);
        setError("");
        try {
            await send(action, action === "return" ? comment.trim() : followUp.trim() || null);
        }
        catch (err) {
            console.log(`Error while trying to ${action} the report`, err);
            setError(serverMessage(err, "La décision n'a pas pu être envoyée. Réessayez."));
            setSending(null);
        }
    };

    const approve = () => {
        if (followUpRequired) setFollowing(true);
        else if (window.confirm(confirmText)) run("approve");
    };

    const busy = sending !== null;

    return (
    <div className={cardClass}>
        <SectionLabel>Décision</SectionLabel>

        {following ? (
        <div className="mt-3 space-y-2">
            <label className="block text-sm text-slate-600 dark:text-slate-300">
                Ce rapport est non conforme. Suite donnée <span className="text-red-600 dark:text-red-400">*</span>
                <textarea value={followUp} onChange={(e) => setFollowUp(e.target.value)} disabled={busy} rows={3}
                    placeholder="Ex. : ordre de travail créé pour remplacer le câble ; équipement consigné en attendant."
                    className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-2 py-1.5 text-sm text-slate-900 dark:border-slate-600 dark:bg-slate-900 dark:text-slate-100" />
            </label>
            <p className="text-xs text-slate-500 dark:text-slate-400">Enregistrée avec votre validation et imprimée sur le rapport.</p>
            <div className="flex justify-end gap-2">
                <button type="button" disabled={busy} onClick={() => setFollowing(false)}
                    className={`${buttonBase} text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-700`}>
                    Annuler
                </button>
                <button type="button" disabled={busy || !followUp.trim()} onClick={() => run("approve")}
                    className={`${buttonBase} bg-emerald-600 text-white hover:bg-emerald-700`}>
                    {sending === "approve" ? "Envoi…" : approveLabel}
                </button>
            </div>
        </div>
        ) : !returning ? (
        <div className="mt-3 flex justify-end gap-2">
            <button type="button" disabled={busy} onClick={() => setReturning(true)}
                className={`${buttonBase} border border-red-300 text-red-700 hover:bg-red-50 dark:border-red-800 dark:text-red-300 dark:hover:bg-red-950`}>
                Renvoyer
            </button>
            <button type="button" disabled={busy} onClick={approve}
                className={`${buttonBase} bg-emerald-600 text-white hover:bg-emerald-700`}>
                {sending === "approve" ? "Envoi…" : approveLabel}
            </button>
        </div>
        ) : (
        <div className="mt-3 space-y-2">
            <label className="block text-sm text-slate-600 dark:text-slate-300">
                À corriger <span className="text-red-600 dark:text-red-400">*</span>
                <textarea value={comment} onChange={(e) => setComment(e.target.value)} disabled={busy} rows={3}
                    placeholder="Ce que le technicien doit refaire"
                    className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-2 py-1.5 text-sm text-slate-900 dark:border-slate-600 dark:bg-slate-900 dark:text-slate-100" />
            </label>
            <div className="flex justify-end gap-2">
                <button type="button" disabled={busy} onClick={() => setReturning(false)}
                    className={`${buttonBase} text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-700`}>
                    Annuler
                </button>
                <button type="button" disabled={busy || !comment.trim()} onClick={() => run("return")}
                    className={`${buttonBase} bg-red-600 text-white hover:bg-red-700`}>
                    {sending === "return" ? "Renvoi…" : "Confirmer le renvoi"}
                </button>
            </div>
        </div>
        )}

        {error && <p className="mt-2 text-sm text-red-700 dark:text-red-300">{error}</p>}
    </div>)
};

export default ReviewReport;
