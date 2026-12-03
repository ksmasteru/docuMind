// Which pages each role sees, the web side of the mobile app's constants/role-tabs.ts
// (UserRole on the backend: USER = technician). The links show in this order, and the first
// one is where the app opens after login.
//
// For most roles this only hides links: a hidden page can still be opened by its URL, so the
// backend has to refuse what a role may not do. Technicians and the workshop roles (LOCKED_ROLES) are also kept to
// their own pages: App.jsx's ProtectedRoute sends any other URL back to their home page.
import { Activity, Bell, Building2, ClipboardCheck, Cog, Siren, ClipboardList, Cpu, FileCheck, FileSearch, FileUp, House, ScrollText, LayoutDashboard, ListChecks, MessageSquareText, ShieldCheck, Users, Warehouse, Wrench } from "lucide-react";

// keyed by the `active` value each page passes to <Layout>
// soon: shown in the sidebar as a coming page, not a link
export const NAV_LINKS = {
  dashboard:   { to: "/dashboard",    label: "Tableau de bord", icon: LayoutDashboard },
  pumps:       { to: "/pumps",        label: "Pompes",          icon: Cpu },
  alerts:      { to: "/alerts",       label: "Alertes",         icon: Bell },
  search:      { to: "/documents",    label: "Documents",       icon: FileSearch },
  upload:      { to: "/upload",       label: "Importer",        icon: FileUp },
  // every pump model's spec sheet, kept up to date by the admin (SpecSheets.jsx, plan_pump_manuals.md §7)
  specs:       { to: "/fiches",       label: "Fiches techniques", icon: ScrollText },
  ask:         { to: "/ask",          label: "Assistant",       icon: MessageSquareText },
  tasks:       { to: "/tasks",        label: "Tâches",          icon: ListChecks },
  forms:       { to: "/forms",        label: "Formulaires",     icon: ClipboardCheck },
  technicians: { to: "/technicians",  label: "Techniciens",     icon: Users },
  review:      { to: "/review",       label: "Revue",           icon: ShieldCheck },
  orders:      { to: "/orders",       label: "Ordres",          icon: ClipboardList },
  workshop:    { to: "/atelier",      label: "Atelier",         icon: Wrench },
  followup:    { to: "/suivi",        label: "Suivi",           icon: Activity },
  // the quality forms sent, for the roles their forms let read them, and each person's own (ControlSheets.jsx)
  controls:    { to: "/controles",    label: "Fiches qualité",  icon: FileCheck },
  home:        { to: "/accueil",      label: "Accueil",         icon: House },
  // the technician's alerts: his site's, to check on the spot, and the faults he reports (FieldAlerts.jsx)
  fieldAlerts: { to: "/terrain",      label: "Alertes",         icon: Siren },
  // the registered clients and pumps (Clients.jsx, Equipments.jsx), and the spare parts (Stock.jsx)
  clients:     { to: "/clients",      label: "Clients",         icon: Building2 },
  equipments:  { to: "/equipements",  label: "Équipements",     icon: Cog },
  stock:       { to: "/magasin",      label: "Magasin",         icon: Warehouse },
};

export const ROLE_TABS = {
  // no « Formulaires »: a manager orders and reviews reports, he has none to fill (plan_manager_forms_tab.md)
  MANAGER: ["dashboard", "pumps", "equipments", "alerts", "clients", "technicians", "orders", "review", "controls", "search", "specs", "ask"],
  ADMIN: ["upload", "search", "specs", "ask"],
  // technicians fill in forms, follow their tasks and look things up in the manuals
  // and check the alerts of their site, or report a fault the twin did not see
  USER: ["forms", "tasks", "fieldAlerts", "controls", "ask", "search", "specs"],
  // the workshop loop (fix_workshop.md): each role works its steps from its queue (Atelier). Every
  // PHOVA role also fills the quality forms (non-conformité, réclamations, dérogation) and finds them,
  // and what their role may read, in Fiches qualité
  // Sales keeps the clients, and registers the pumps they send
  SALES: ["workshop", "clients", "equipments", "forms", "controls"],
  BUSINESS_OPS: ["workshop", "forms", "controls"],
  CONTRACT_ADMIN: ["workshop", "forms", "controls"],
  // they also follow the interventions they worked on (Suivi), like the manager's Ordres
  // the Chef de projet reads the pumps and the spare parts he puts in the devis
  PROJECT_LEAD: ["workshop", "followup", "equipments", "stock", "forms", "controls", "specs"],
  WORKSHOP_LEAD: ["workshop", "followup", "equipments", "forms", "controls", "specs"],
  HSE: ["workshop", "forms", "controls"],
  // the storekeeper keeps the spare parts (Magasin) and takes them out at step 13
  STOREKEEPER: ["workshop", "stock", "forms", "controls"],
  // Quality also fills the control sheets (Formulaires) and reads every one sent (Contrôles)
  QUALITY: ["workshop", "forms", "controls"],
  BILLING: ["workshop", "forms", "controls"],
};

// the workshop roles, kept to their own pages like technicians
const WORKSHOP_ROLES = ["SALES", "BUSINESS_OPS", "CONTRACT_ADMIN", "PROJECT_LEAD", "WORKSHOP_LEAD", "HSE", "STOREKEEPER", "QUALITY", "BILLING"];

// the roles that get the intranet's sidebar; the others keep the top bar
export const SIDEBAR_ROLES = ["MANAGER"];

// how the sidebar groups a role's links; a link outside every section is left out
export const NAV_SECTIONS = [
  { title: "Vue d'ensemble", pages: ["dashboard"] },
  { title: "Parc",           pages: ["pumps", "equipments", "alerts"] },
  { title: "Clients",        pages: ["clients"] },
  { title: "Maintenance",    pages: ["technicians", "orders", "review", "tasks", "forms"] },
  { title: "Qualité",        pages: ["controls"] },
  { title: "Documentation",  pages: ["search", "specs", "ask", "upload"] },
];

// an unknown role gets the technician's links, the smallest set
export const tabsFor = (role) => ROLE_TABS[role] ?? ROLE_TABS.USER;

// roles that may only open their own pages (an old bookmark to /documents goes home instead)
export const LOCKED_ROLES = ["USER", ...WORKSHOP_ROLES];

// whether `role` may be on `path`: one of its links, or a page under one ("/forms/…").
// "Mon compte" (/compte) is everyone's: it has no link in the tabs, only the header's icon
export const canOpen = (role, path) =>
  !LOCKED_ROLES.includes(role) || path === "/compte" ||
  tabsFor(role).some((page) => {
    const to = NAV_LINKS[page].to;
    return to && (path === to || path.startsWith(`${to}/`));
  });

export const homeFor = (role) => NAV_LINKS[tabsFor(role).find((page) => NAV_LINKS[page].to)].to;
