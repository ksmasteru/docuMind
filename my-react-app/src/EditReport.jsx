// The manager rewrites a report he reviews (« Modifier le rapport », meeting of 02/12/2026), opened from the
// report's page as /review/:id/modifier?taskId=…&title=…
//
//   stored   ← GET  /api/v1/submissions/{id}/edit          (every answer as stored, the added and renamed parts)
//   report   ← GET  /api/v1/submissions/{id}                (who wrote it)
//   template ← GET  /api/v1/forms/inspectionForm/{form}     (its questions)
//   save     → POST /api/v1/submissions/{id}/edit           (ReportWizard in edit mode: a new version)
//
// The same form as the technician's, filled with his values. Saving makes a new version of the report: the
// technician's stays as it was, the PDF is made from the new one. The page then opens the new version.
import Layout from "./Layout";
import { useEffect, useState } from "react";
import { Link, useNavigate, useParams, useSearchParams } from "react-router-dom";
import { apiClient } from "./apiClient";
import { ErrorBanner } from "./managerUi";
import { serverMessage } from "./managerUtils";
import ReportWizard from "./ReportWizard";

const EditReport = () => {
    const { id } = useParams();
    const [searchParams] = useSearchParams();
    const navigate = useNavigate();
    const [loaded, setLoaded] = useState(null);   // { stored, template, author }
    const [error, setError] = useState(null);
    const [attempt, setAttempt] = useState(0);
    const back = `/review/${id}?${searchParams.toString()}`;

    useEffect(() => {
        let cancelled = false;
        const load = async () => {
            try {
                const [{ data: stored }, { data: report }] = await Promise.all([
                    apiClient.get(`/api/v1/submissions/${id}/edit`),
                    apiClient.get(`/api/v1/submissions/${id}`),
                ]);
                const { data: template } = await apiClient.get(`/api/v1/forms/inspectionForm/${stored.templateId}`);
                if (!cancelled) { setLoaded({ stored, template, author: report.inspector }); setError(null); }
            }
            catch (err) {
                console.log("Error while loading the report to edit", err);
                if (!cancelled) setError(serverMessage(err, "Le rapport n'a pas pu être chargé. Vérifiez votre connexion et réessayez."));
            }
        };
        load();
        return () => { cancelled = true; };
    }, [id, attempt]);

    // the new version saved: its page, where the PDF is made from it
    const onSubmitted = (data) => {
        const params = new URLSearchParams(searchParams);
        navigate(`/review/${data.id}?${params.toString()}`, { state: { notice: "Nouvelle version du rapport enregistrée." } });
    };

    return (
    <Layout active="review">
        <Link to={back} className="text-sm text-slate-500 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100">
            ← Retour au rapport
        </Link>
        <div className="mt-4">
            {error && <ErrorBanner message={error} onRetry={() => { setError(null); setAttempt((n) => n + 1); }} />}
            {!error && !loaded && <p className="text-sm text-slate-500 dark:text-slate-400">Chargement du rapport…</p>}
            {loaded && (
                <ReportWizard template={loaded.template} taskId={loaded.stored.taskId} initialEquipment={loaded.stored.equipment ?? ""}
                    edit={{ submissionId: id, stored: loaded.stored, author: loaded.author }} onSubmitted={onSubmitted} />
            )}
        </div>
    </Layout>);
};

export default EditReport;
