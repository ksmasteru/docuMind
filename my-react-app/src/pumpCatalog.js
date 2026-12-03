// The list of manufacturers and pump types the expertise report offers (plan_liste_pompes.md): PHOVA's list as a
// starting point, and every manufacturer or type a manager entered since (the server adds them when he sends a task).
//
//   list ← GET /api/v1/pump-catalog   { manufacturers: [..], pumps: [{ manufacturer, type }] }
//
// Loaded once per page; forgetPumpCatalog() after a task is sent, so the next form shows what was just added.
import { apiClient } from "./apiClient";
import { searchKey } from "./reportV2";

// the « Informations générales » fields the list fills
export const MANUFACTURER_LABEL = "Informations générales : Fabricant";
export const TYPE_LABEL = "Informations générales : Type";

let loading = null;
export const loadPumpCatalog = () => {
    if (!loading)
        loading = apiClient.get("/api/v1/pump-catalog").then((r) => r.data).catch((err) => { loading = null; throw err; });
    return loading;
};
export const forgetPumpCatalog = () => { loading = null; };

const same = (a, b) => searchKey(a) === searchKey(b);

// the manufacturers, as the search field's options
export const manufacturerOptions = (catalog) => (catalog?.manufacturers ?? []).map((m) => ({ value: m, kind: "suggestion", hint: "Liste des pompes" }));

// the types: those of the manufacturer chosen, every type when none is chosen, none for a manufacturer the list
// doesn't have yet; each with its manufacturer beside it
export const typeOptions = (catalog, manufacturer) => {
    const pumps = catalog?.pumps ?? [];
    const chosen = (manufacturer ?? "").trim();
    const list = !chosen ? pumps : pumps.filter((p) => same(p.manufacturer, chosen));
    const seen = new Set();
    return list.filter((p) => !seen.has(searchKey(p.type)) && seen.add(searchKey(p.type)))
        .map((p) => ({ value: p.type, kind: "suggestion", hint: p.manufacturer || "Liste des pompes" }));
};

// the manufacturer of a type, when the list gives it only one; null otherwise
export const manufacturerOfType = (catalog, type) => {
    const makers = [...new Set((catalog?.pumps ?? []).filter((p) => same(p.type, type) && p.manufacturer).map((p) => p.manufacturer))];
    return makers.length === 1 ? makers[0] : null;
};

// a value the list doesn't have (what a manager enters is then added to it)
export const isNewManufacturer = (catalog, manufacturer) =>
    !!catalog && !!manufacturer?.trim() && !(catalog.manufacturers ?? []).some((m) => same(m, manufacturer));
export const isNewType = (catalog, manufacturer, type) =>
    !!catalog && !!type?.trim() && !(catalog.pumps ?? []).some((p) => same(p.type, type) && (!manufacturer?.trim() || same(p.manufacturer, manufacturer)));
