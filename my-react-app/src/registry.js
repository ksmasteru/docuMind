// The registered clients and pumps (RegistryService on the backend): what their pages and pickers share.
//
//   clients ← GET /api/v1/clients        (every PHOVA role but technicians)
//   pumps   ← GET /api/v1/pumps          (everyone signed in)
import { useCallback, useEffect, useState } from "react";
import { apiClient } from "./apiClient";
import { NOMINAL_FLOW } from "./fleetSimulator";

// PumpType on the backend
export const PUMP_MODELS = Object.keys(NOMINAL_FLOW);

// who may create and change them (the backend refuses the others)
export const CLIENT_EDITORS = ["SALES", "MANAGER", "ADMIN"];
export const PUMP_EDITORS = ["MANAGER", "ADMIN", "SALES", "WORKSHOP_LEAD"];

export const fieldClass = "mt-1.5 h-10 w-full rounded-sm border border-input bg-background px-3 text-sm text-foreground outline-none transition-colors focus-visible:border-ring focus-visible:ring-2 focus-visible:ring-ring/30 disabled:opacity-60";
export const areaClass = "mt-1.5 w-full rounded-sm border border-input bg-background px-3 py-2 text-sm text-foreground outline-none transition-colors focus-visible:border-ring focus-visible:ring-2 focus-visible:ring-ring/30 disabled:opacity-60";

// a list read once, and again on reload(): { data (null while loading), error, reload }
export function useList(url) {
    const [state, setState] = useState({ data: null, error: null });
    const [attempt, setAttempt] = useState(0);
    useEffect(() => {
        let cancelled = false;
        apiClient.get(url)
            .then(({ data }) => !cancelled && setState({ data, error: null }))
            .catch((err) => !cancelled && setState({ data: null, error: err }));
        return () => { cancelled = true; };
    }, [url, attempt]);
    const reload = useCallback(() => setAttempt((n) => n + 1), []);
    return { ...state, reload };
}

// a blank field is sent as null
export const orNull = (text) => (text == null || String(text).trim() === "" ? null : String(text).trim());

// the server's field errors, else its message, else the fallback: a list of lines to show
export const errorLines = (err, fallback) => {
    const fields = err?.response?.data?.errors;
    if (fields && Object.keys(fields).length) return Object.values(fields);
    return [err?.response?.data?.message || fallback];
};
