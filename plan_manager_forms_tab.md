# Plan: no « Formulaires » for the manager

Asked on 2026-11-23. On the manager's account, `/forms` is still the page from before the roles existed (the
dropdown and the old filling layout). A manager orders and reviews reports; he has no report to fill.

**Decision:** the link goes from the manager's sidebar. Nothing else changes:
- The other roles keep « Formulaires » (technicians and the workshop roles).
- The page itself stays. A manager who types `/forms` still reaches it: MANAGER isn't one of the roles kept to
  their own pages (`LOCKED_ROLES`).
- What he loses: raising a non-conformité, a réclamation or a dérogation from that page (MANAGER is in those
  forms' `fillRoles`). Proposed next, if wanted: a « Signaler » button in « Fiches qualité » to start one.

## Steps
- [x] `my-react-app/src/roleTabs.js`: take `forms` out of `ROLE_TABS.MANAGER`
- [x] lint `roleTabs.js`, build the web app
