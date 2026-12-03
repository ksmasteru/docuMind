// "Mon compte", for every role (the person icon in the header): who the session belongs to,
// "Changer mon mot de passe", and his drawn signature. A technician's account is created by his manager,
// who sets the first password; choosing his own here is what makes his reports' signature his alone.
// The drawn signature is stamped on the reports he sends and the ones he validates; drawing a new one
// never changes what he already signed (SignatureService on the backend).
//
//   account   ← GET    /api/v1/users/me              { name, firstName, lastName, email, role, worksite,
//                                                     passwordSetBySelf, passwordSetAt, hasSignature }
//   change    → POST   /api/v1/users/me/password     { currentPassword, newPassword } → the account
//   signature ← GET    /api/v1/users/me/signature    (the PNG; 204: none)
//   draw      → PUT    /api/v1/users/me/signature    { image: "data:image/png;base64,…" } → the account
//   remove    → DELETE /api/v1/users/me/signature    → the account
import { useEffect, useRef, useState } from "react";
import { CheckCircle2, Eraser, KeyRound, PenLine } from "lucide-react";
import SignaturePad from "./SignaturePad";
import Layout from "./Layout";
import { Button } from "@/components/ui/button";
import { apiClient } from "./apiClient";
import { ErrorBanner, ListSkeleton } from "./managerUi";
import { formatDay, localIso, serverMessage } from "./managerUtils";
import { MicroLabel } from "./dashboard/primitives";
import { ROLE_LABEL } from "./workshopUtils";

const MIN_PASSWORD = 8;
const fieldClass = "mt-1.5 h-10 w-full rounded-sm border border-input bg-background px-3 text-sm text-foreground outline-none transition-colors focus-visible:border-ring focus-visible:ring-2 focus-visible:ring-ring/30";
const dayOf = (instant) => (instant ? formatDay(localIso(new Date(instant))) : null);

const Fact = ({ label, children }) => (
    <div className="flex justify-between gap-4 py-2 text-sm">
        <dt className="text-muted-foreground">{label}</dt>
        <dd className="text-right font-medium text-foreground">{children}</dd>
    </div>
);

function PasswordForm({ onChanged }) {
    const [form, setForm] = useState({ current: "", next: "", again: "" });
    const [shown, setShown] = useState(false);
    const [sending, setSending] = useState(false);
    const [error, setError] = useState(null);
    const [done, setDone] = useState(false);
    const set = (key) => (event) => { setForm((f) => ({ ...f, [key]: event.target.value })); setDone(false); };

    const submit = async (event) => {
        event.preventDefault();
        setError(null);
        if (!form.current) return setError("Saisissez votre mot de passe actuel.");
        if (form.next.length < MIN_PASSWORD) return setError(`Le nouveau mot de passe doit faire au moins ${MIN_PASSWORD} caractères.`);
        if (form.next !== form.again) return setError("Les deux saisies du nouveau mot de passe sont différentes.");
        setSending(true);
        try {
            const { data } = await apiClient.post("/api/v1/users/me/password", { currentPassword: form.current, newPassword: form.next });
            setForm({ current: "", next: "", again: "" });
            setDone(true);
            onChanged(data);
        }
        catch (err) {
            const fields = err.response?.data?.errors;
            setError(fields && Object.keys(fields).length ? Object.values(fields).join(" ") : serverMessage(err, "Le mot de passe n'a pas pu être changé. Réessayez."));
        }
        finally {
            setSending(false);
        }
        return undefined;
    };

    const type = shown ? "text" : "password";
    return (
        <form onSubmit={submit} noValidate className="space-y-3">
            <label className="block text-sm font-medium text-foreground">Mot de passe actuel
                <input type={type} className={fieldClass} value={form.current} onChange={set("current")} autoComplete="current-password" />
            </label>
            <label className="block text-sm font-medium text-foreground">Nouveau mot de passe
                <input type={type} className={fieldClass} value={form.next} onChange={set("next")} autoComplete="new-password" />
                <span className="mt-1 block text-xs font-normal text-muted-foreground">{MIN_PASSWORD} caractères minimum.</span>
            </label>
            <label className="block text-sm font-medium text-foreground">Nouveau mot de passe, encore
                <input type={type} className={fieldClass} value={form.again} onChange={set("again")} autoComplete="new-password" />
            </label>
            <label className="flex items-center gap-2 text-sm text-muted-foreground">
                <input type="checkbox" checked={shown} onChange={(e) => setShown(e.target.checked)} className="size-4 accent-primary" /> Afficher les mots de passe
            </label>
            {error && <p role="alert" className="rounded-sm border border-crit/30 bg-crit/10 px-3 py-2 text-sm text-crit">{error}</p>}
            {done && <p role="status" className="flex items-center gap-2 text-sm text-ok"><CheckCircle2 className="size-4" aria-hidden="true" /> Votre mot de passe est changé.</p>}
            <Button type="submit" disabled={sending}><KeyRound aria-hidden="true" /> {sending ? "Changement…" : "Changer mon mot de passe"}</Button>
        </form>
    );
}

// the signature he signs with: the current one, a pad to draw a new one
function SignatureSection({ account, onChanged }) {
    const [image, setImage] = useState(null);   // the current signature's object URL, null without one
    const [drawing, setDrawing] = useState(false);
    const [inked, setInked] = useState(false);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState(null);
    const [done, setDone] = useState(null);
    const pad = useRef(null);
    // without a signature, an image loaded before is not shown
    const shown = account.hasSignature ? image : null;

    // the current signature, again after each change (hasSignature)
    useEffect(() => {
        let cancelled = false;
        let url = null;
        if (!account.hasSignature) return undefined;
        apiClient.get("/api/v1/users/me/signature", { responseType: "blob" })
            .then((res) => {
                if (cancelled || res.status === 204) return;
                url = URL.createObjectURL(res.data);
                setImage(url);
            })
            .catch(() => !cancelled && setError("Votre signature n'a pas pu être chargée."));
        return () => { cancelled = true; if (url) URL.revokeObjectURL(url); };
    }, [account.hasSignature, account.signatureVersion]);

    const save = async () => {
        const dataUrl = pad.current?.toDataUrl();
        if (!dataUrl) return setError("Dessinez votre signature avant d'enregistrer.");
        setBusy(true);
        setError(null);
        try {
            const { data } = await apiClient.put("/api/v1/users/me/signature", { image: dataUrl });
            setDrawing(false);
            setInked(false);
            setDone("Votre signature est enregistrée. Elle figurera sur les rapports que vous enverrez ou validerez.");
            // a new drawing over an old one: hasSignature stays true, the version makes the image reload
            onChanged({ ...data, signatureVersion: (account.signatureVersion ?? 0) + 1 });
        }
        catch (err) {
            setError(serverMessage(err, "La signature n'a pas pu être enregistrée. Réessayez."));
        }
        finally {
            setBusy(false);
        }
        return undefined;
    };

    const remove = async () => {
        setBusy(true);
        setError(null);
        try {
            const { data } = await apiClient.delete("/api/v1/users/me/signature");
            setDone("Signature retirée : vos prochains rapports n'en porteront pas. Ceux déjà signés gardent la leur.");
            onChanged(data);
        }
        catch (err) {
            setError(serverMessage(err, "La signature n'a pas pu être retirée. Réessayez."));
        }
        finally {
            setBusy(false);
        }
    };

    return (
        <section className="rounded-md border border-border bg-card px-4 py-3 lg:col-span-2" aria-labelledby="signature">
            <h2 id="signature" className="text-sm font-semibold text-foreground">Signature</h2>
            <p className="mb-3 mt-1 text-xs text-muted-foreground">
                Elle est apposée sur les rapports que vous envoyez et sur ceux que vous validez. En dessiner une nouvelle ne change pas les rapports déjà signés.
            </p>

            {!drawing && (
                <div className="flex flex-wrap items-center gap-4">
                    {shown ? (
                        <img src={shown} alt="Votre signature" className="h-20 max-w-xs rounded-sm border border-border bg-white object-contain p-2" />
                    ) : (
                        <p className="text-sm text-muted-foreground">Vous n'avez pas encore de signature : vos rapports portent votre nom et la date seulement.</p>
                    )}
                    <div className="flex gap-2">
                        <Button onClick={() => { setDrawing(true); setDone(null); setError(null); }} disabled={busy}>
                            <PenLine aria-hidden="true" /> {shown ? "Dessiner une nouvelle signature" : "Dessiner ma signature"}
                        </Button>
                        {shown && <Button variant="ghost" onClick={remove} disabled={busy}>Retirer</Button>}
                    </div>
                </div>
            )}

            {drawing && (
                <div className="max-w-xl space-y-3">
                    <SignaturePad ref={pad} onInk={setInked} disabled={busy} />
                    <div className="flex flex-wrap justify-end gap-2">
                        <Button variant="ghost" onClick={() => { setDrawing(false); setInked(false); }} disabled={busy}>Annuler</Button>
                        <Button variant="outline" onClick={() => pad.current?.clear()} disabled={busy || !inked}><Eraser aria-hidden="true" /> Effacer</Button>
                        <Button onClick={save} disabled={busy || !inked}>{busy ? "Enregistrement…" : "Enregistrer"}</Button>
                    </div>
                </div>
            )}

            {error && <p role="alert" className="mt-3 rounded-sm border border-crit/30 bg-crit/10 px-3 py-2 text-sm text-crit">{error}</p>}
            {done && <p role="status" className="mt-3 flex items-center gap-2 text-sm text-ok"><CheckCircle2 className="size-4" aria-hidden="true" /> {done}</p>}
        </section>
    );
}

export default function Account() {
    const [account, setAccount] = useState(null);
    const [error, setError] = useState(null);
    const [attempt, setAttempt] = useState(0);

    // attempt: bumped by Retry to run this again
    useEffect(() => {
        let cancelled = false;
        apiClient.get("/api/v1/users/me")
            .then(({ data }) => { if (!cancelled) { setAccount(data); setError(null); } })
            .catch((err) => !cancelled && setError(serverMessage(err, "Votre compte n'a pas pu être chargé. Vérifiez votre connexion et réessayez.")));
        return () => { cancelled = true; };
    }, [attempt]);

    const passwordNote = !account ? null
        : account.passwordSetBySelf == null ? "Vous utilisez un mot de passe donné à la création du compte : choisissez le vôtre."
        : account.passwordSetBySelf ? `Vous avez choisi ce mot de passe le ${dayOf(account.passwordSetAt)}.`
        : `Ce mot de passe a été défini par un responsable le ${dayOf(account.passwordSetAt)} : choisissez le vôtre, pour que vos validations et vos rapports soient signés de vous seul.`;

    return (
        <Layout active="account">
            <MicroLabel>Mon compte</MicroLabel>
            <h1 className="mt-1 text-xl font-semibold tracking-tight text-foreground">{account?.name ?? "Mon compte"}</h1>

            <div className="mt-4">
                {error && <ErrorBanner message={error} onRetry={() => { setError(null); setAttempt((n) => n + 1); }} />}
                {!account && !error && <ListSkeleton />}
                {account && (
                    <div className="grid gap-4 lg:grid-cols-2">
                        <section className="rounded-md border border-border bg-card px-4 py-3" aria-labelledby="identity">
                            <h2 id="identity" className="text-sm font-semibold text-foreground">Identité</h2>
                            <dl className="mt-1 divide-y divide-border">
                                <Fact label="Nom">{account.name}</Fact>
                                <Fact label="E-mail">{account.email}</Fact>
                                <Fact label="Rôle">{ROLE_LABEL[account.role] ?? (account.role === "USER" ? "Technicien" : account.role)}</Fact>
                                {account.worksite && <Fact label="Site">{account.worksite}</Fact>}
                            </dl>
                            <p className="mt-2 text-xs text-muted-foreground">
                                {account.role === "USER"
                                    ? "Vos rapports sont signés de ce nom. S'il est faux, demandez à votre manager de le corriger."
                                    : "Vos validations sont enregistrées sous ce nom."}
                            </p>
                        </section>

                        <section className="rounded-md border border-border bg-card px-4 py-3" aria-labelledby="password">
                            <h2 id="password" className="text-sm font-semibold text-foreground">Mot de passe</h2>
                            <p className="mb-3 mt-1 text-xs text-muted-foreground">{passwordNote}</p>
                            <PasswordForm onChanged={(data) => setAccount((a) => ({ ...data, signatureVersion: a?.signatureVersion }))} />
                        </section>

                        <SignatureSection account={account}
                            onChanged={(data) => setAccount((a) => ({ ...data, signatureVersion: data.signatureVersion ?? a?.signatureVersion }))} />
                    </div>
                )}
            </div>
        </Layout>
    );
}
