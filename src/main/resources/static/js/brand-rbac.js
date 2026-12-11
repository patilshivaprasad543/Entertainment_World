(() => {
    if (window.__ewBrandRbacInit) return;
    window.__ewBrandRbacInit = true;

    let me = null;
    let cachedCampaigns = [];

    const MODULES = [
        { key: 'CAMPAIGN_POST', label: 'Campaign Post' },
        { key: 'FIND_CREATORS', label: 'Find Creators' },
        { key: 'CONTRACTS', label: 'Contract with Professional' },
        { key: 'CONTENT_APPROVALS', label: 'Content Approvals' },
        { key: 'ANALYTICS', label: 'Analytics & Insights' },
        { key: 'BILLING_GST', label: 'Billing & GST Invoices' }
    ];

    const ROLE_PRESETS = [
        { code: 'ADMIN', label: 'Owner / Admin (max 2)' },
        { code: 'CAMPAIGN_MANAGER', label: 'Campaign Manager' },
        { code: 'APPROVER', label: 'Legal & Contract Approver' },
        { code: 'FINANCE_MANAGER', label: 'Finance & GST Manager' },
        { code: 'VIEWER', label: 'Read-Only Client / Viewer' },
        { code: 'EDITOR', label: 'Editor' },
        { code: 'TALENT_SCOUT', label: 'Talent Scout' },
        { code: 'CONTENT_REVIEWER', label: 'Content Reviewer' }
    ];

    const ROLE_WORK_DESC = {
        ADMIN: 'Full View, Create-Edit & Approve across all modules, Team Seats, and Settings (max 2).',
        CAMPAIGN_MANAGER: 'Create-Edit Campaign Post, Brand Direct Hire, Messages, My Invitations & Product Logistics.',
        APPROVER: 'View, Create-Edit & Approve Contract with Professional, Usage Rights & Dispute Mediation.',
        FINANCE_MANAGER: 'View, Create-Edit & Approve Billing & GST Invoices, Escrow & Milestone Payouts.',
        TALENT_SCOUT: 'View & Create-Edit Find Creators, Wishlisted, Creator Squads & My Invitations.',
        CONTENT_REVIEWER: 'View & Approve Content Approval & Deliverable Tracker and Campaign Moodboards.',
        EDITOR: 'View & Create-Edit Promotional Videos, Campaign Drafts & Brand Profile/Media Kit.',
        VIEWER: 'Strictly View-Only access to assigned campaigns, approved deliverables & Analytics.'
    };

    function esc(v) {
        return String(v ?? '').replace(/[&<>"']/g, (m) => ({
            '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
        }[m]));
    }

    async function api(url, opts = {}) {
        const jwt = sessionStorage.getItem('ew_brand_jwt');
        const headers = Object.assign({}, opts.headers || {});
        if (jwt && !headers.Authorization) {
            headers.Authorization = `Bearer ${jwt}`;
        }
        const res = await fetch(url, { credentials: 'same-origin', ...opts, headers });
        const data = await res.json().catch(() => ({}));
        if (!res.ok) {
            throw new Error(data.message || data.error || `Request failed (${res.status})`);
        }
        return data;
    }

    function roleLabel(role) {
        const found = ROLE_PRESETS.find((r) => r.code === role);
        return found ? found.label : role;
    }

    function roleColor(role) {
        switch (role) {
            case 'ADMIN': return { bg: 'rgba(99,102,241,0.16)', fg: '#4338ca', border: 'rgba(99,102,241,0.45)' };
            case 'EDITOR': return { bg: 'rgba(16,185,129,0.16)', fg: '#047857', border: 'rgba(16,185,129,0.45)' };
            case 'APPROVER': return { bg: 'rgba(245,158,11,0.16)', fg: '#b45309', border: 'rgba(245,158,11,0.45)' };
            case 'CAMPAIGN_MANAGER': return { bg: 'rgba(14,165,233,0.16)', fg: '#0369a1', border: 'rgba(14,165,233,0.45)' };
            case 'FINANCE_MANAGER': return { bg: 'rgba(168,85,247,0.16)', fg: '#7e22ce', border: 'rgba(168,85,247,0.45)' };
            case 'TALENT_SCOUT': return { bg: 'rgba(236,72,153,0.16)', fg: '#be185d', border: 'rgba(236,72,153,0.45)' };
            case 'CONTENT_REVIEWER': return { bg: 'rgba(249,115,22,0.16)', fg: '#c2410c', border: 'rgba(249,115,22,0.45)' };
            default: return { bg: 'rgba(148,163,184,0.18)', fg: '#475569', border: 'rgba(148,163,184,0.45)' };
        }
    }

    function defaultPermsForRole(role) {
        const m = {};
        MODULES.forEach((mod) => { m[mod.key] = { view: false, edit: false, approve: false }; });
        if (role === 'ADMIN') {
            MODULES.forEach((mod) => { m[mod.key] = { view: true, edit: true, approve: true }; });
        } else if (role === 'CAMPAIGN_MANAGER') {
            m.CAMPAIGN_POST = { view: true, edit: true, approve: true };
            m.FIND_CREATORS = { view: true, edit: true, approve: false };
            m.CONTRACTS = { view: true, edit: false, approve: false };
            m.CONTENT_APPROVALS = { view: true, edit: true, approve: false };
            m.ANALYTICS = { view: true, edit: false, approve: false };
        } else if (role === 'EDITOR') {
            m.CAMPAIGN_POST = { view: true, edit: true, approve: false };
            m.CONTENT_APPROVALS = { view: true, edit: false, approve: false };
            m.ANALYTICS = { view: true, edit: false, approve: false };
        } else if (role === 'APPROVER') {
            m.CAMPAIGN_POST = { view: true, edit: false, approve: false };
            m.FIND_CREATORS = { view: true, edit: false, approve: false };
            m.CONTRACTS = { view: true, edit: true, approve: true };
            m.CONTENT_APPROVALS = { view: true, edit: false, approve: false };
            m.ANALYTICS = { view: true, edit: false, approve: false };
        } else if (role === 'FINANCE_MANAGER') {
            m.CAMPAIGN_POST = { view: true, edit: false, approve: false };
            m.CONTRACTS = { view: true, edit: false, approve: false };
            m.ANALYTICS = { view: true, edit: false, approve: false };
            m.BILLING_GST = { view: true, edit: true, approve: true };
        } else if (role === 'TALENT_SCOUT') {
            m.CAMPAIGN_POST = { view: true, edit: false, approve: false };
            m.FIND_CREATORS = { view: true, edit: true, approve: false };
            m.ANALYTICS = { view: true, edit: false, approve: false };
        } else if (role === 'CONTENT_REVIEWER') {
            m.CAMPAIGN_POST = { view: true, edit: false, approve: false };
            m.CONTENT_APPROVALS = { view: true, edit: true, approve: true };
            m.ANALYTICS = { view: true, edit: false, approve: false };
        } else {
            m.CAMPAIGN_POST = { view: true, edit: false, approve: false };
            m.CONTENT_APPROVALS = { view: true, edit: false, approve: false };
            m.ANALYTICS = { view: true, edit: false, approve: false };
        }
        return m;
    }

    function renderPermissionMatrixHtml(prefix, perms) {
        return `<table style="width:100%;border-collapse:collapse;font-size:12px;margin-top:8px">
            <thead>
                <tr style="border-bottom:1px solid rgba(148,163,184,0.25);text-align:left">
                    <th style="padding:6px">Module</th>
                    <th style="padding:6px;text-align:center">View</th>
                    <th style="padding:6px;text-align:center">Create / Edit</th>
                    <th style="padding:6px;text-align:center">Approve</th>
                </tr>
            </thead>
            <tbody>
                ${MODULES.map((mod) => {
                    const p = (perms && perms[mod.key]) || { view: false, edit: false, approve: false };
                    return `<tr style="border-bottom:1px solid rgba(148,163,184,0.12)">
                        <td style="padding:6px;font-weight:600">${esc(mod.label)}</td>
                        <td style="padding:6px;text-align:center"><input type="checkbox" data-perm="${prefix}" data-mod="${mod.key}" data-act="view" ${p.view ? 'checked' : ''} style="width:auto"></td>
                        <td style="padding:6px;text-align:center"><input type="checkbox" data-perm="${prefix}" data-mod="${mod.key}" data-act="edit" ${p.edit ? 'checked' : ''} style="width:auto"></td>
                        <td style="padding:6px;text-align:center"><input type="checkbox" data-perm="${prefix}" data-mod="${mod.key}" data-act="approve" ${p.approve ? 'checked' : ''} style="width:auto"></td>
                    </tr>`;
                }).join('')}
            </tbody>
        </table>`;
    }

    function readPermissionMatrix(container, prefix) {
        const out = {};
        MODULES.forEach((mod) => {
            out[mod.key] = {
                view: Boolean(container.querySelector(`[data-perm="${prefix}"][data-mod="${mod.key}"][data-act="view"]`)?.checked),
                edit: Boolean(container.querySelector(`[data-perm="${prefix}"][data-mod="${mod.key}"][data-act="edit"]`)?.checked),
                approve: Boolean(container.querySelector(`[data-perm="${prefix}"][data-mod="${mod.key}"][data-act="approve"]`)?.checked)
            };
        });
        return out;
    }

    function applyPermissionMatrix(container, prefix, perms) {
        MODULES.forEach((mod) => {
            const p = (perms && perms[mod.key]) || { view: false, edit: false, approve: false };
            ['view', 'edit', 'approve'].forEach((act) => {
                const chk = container.querySelector(`[data-perm="${prefix}"][data-mod="${mod.key}"][data-act="${act}"]`);
                if (chk) chk.checked = Boolean(p[act]);
            });
        });
    }

    function applyUiGuardrails(role) {
        const perms = me?.permissions || defaultPermsForRole(role);
        window.__ewPerms = perms;
        const isAdmin = role === 'ADMIN';
        const isViewer = role === 'VIEWER';

        const hideSelectors = [];
        if (!isAdmin) {
            hideSelectors.push('#editCompanyNav', '.brand-pass-pill');
        }
        if (perms.BILLING_GST && !perms.BILLING_GST.view) {
            hideSelectors.push('[data-page="billing"]');
        }
        if (perms.CONTRACTS && !perms.CONTRACTS.view) {
            hideSelectors.push('[data-page="contracts"]');
        }
        if (perms.FIND_CREATORS && !perms.FIND_CREATORS.view) {
            hideSelectors.push('[data-page="talents"]', '[data-page="wishlist"]', '[data-page="team-builder"]', '[data-page="invitations"]');
        }
        if (perms.ANALYTICS && !perms.ANALYTICS.view) {
            hideSelectors.push('[data-page="analytics"]');
        }
        if (perms.CAMPAIGN_POST && !perms.CAMPAIGN_POST.view) {
            hideSelectors.push('[data-page="campaigns"]', '[data-page="direct-hire"]', '[data-page="promo-videos"]');
        }
        if (!isAdmin) {
            hideSelectors.push('[data-page="subscription"]');
        }
        if (isViewer || role === 'APPROVER' || role === 'FINANCE_MANAGER' || role === 'CONTENT_REVIEWER' || role === 'EDITOR') {
            hideSelectors.push('[data-page="messages"]');
        }
        hideSelectors.forEach((sel) => {
            document.querySelectorAll(sel).forEach((el) => { el.style.display = 'none'; });
        });
        if (perms.CONTRACTS && !perms.CONTRACTS.edit) {
            document.querySelectorAll('#openContractEditorBtn, #contractEditorForm button[type="submit"], [data-ct-edit], [data-ct-send], [data-ct-countersign]').forEach((el) => {
                el.disabled = true;
                el.style.display = 'none';
            });
        }
        if (perms.BILLING_GST && !perms.BILLING_GST.edit) {
            document.querySelectorAll('#bfHeaderPayBtn, #bfQaPayMilestone, #bfPayCreatorForm button[type="submit"]').forEach((el) => {
                el.disabled = true;
                el.style.display = 'none';
            });
        }

        const header = document.querySelector('header.top');
        const c = roleColor(role);
        if (header && !document.getElementById('ew-rbac-badge')) {
            const badge = document.createElement('span');
            badge.id = 'ew-rbac-badge';
            badge.style.cssText = `display:inline-flex;align-items:center;gap:6px;padding:5px 11px;border-radius:999px;font-size:12px;font-weight:700;background:${c.bg};color:${c.fg};border:1px solid ${c.border};margin-left:10px;`;
            badge.textContent = `Role: ${roleLabel(role)}`;
            (header.querySelector('div') || header).appendChild(badge);
        }
        const heroRoleBadge = document.getElementById('ovHeroRoleBadge');
        if (heroRoleBadge) {
            heroRoleBadge.textContent = `Role: ${roleLabel(role)}`;
        }
        if (me?.campaignScope === 'ASSIGNED') {
            const main = document.getElementById('workspaceMain');
            if (main && !document.getElementById('ew-scope-banner')) {
                const sb = document.createElement('div');
                sb.id = 'ew-scope-banner';
                sb.style.cssText = 'margin:8px 0 12px;padding:9px 14px;border-radius:10px;background:#eff6ff;border:1px solid #bfdbfe;color:#1e3a8a;font-size:12.5px;font-weight:600;';
                sb.textContent = `Campaign Scope: Assigned Campaigns Only (${me.assignedCampaignIds || 'None assigned'})`;
                header?.insertAdjacentElement('afterend', sb);
            }
        }

        if (!isAdmin) {
            const companySection = document.querySelector('[data-section="company"], #page-company');
            if (companySection) {
                companySection.querySelectorAll('button[type="submit"], input, select, textarea').forEach((el) => {
                    el.disabled = true;
                });
            }
            const subSec = document.getElementById('page-subscription');
            if (subSec && !document.getElementById('ew-sub-readonly-note')) {
                const note = document.createElement('div');
                note.id = 'ew-sub-readonly-note';
                note.style.cssText = 'margin:0 0 14px;padding:10px 14px;border-radius:10px;background:#fef3c7;border:1px solid #fde68a;color:#92400e;font-size:12.5px;font-weight:600;';
                note.textContent = 'Read-Only View: Workspace subscription tier and upgrades are managed by your Brand Admin.';
                subSec.prepend(note);
                subSec.querySelectorAll('button').forEach((b) => { b.disabled = true; b.style.opacity = '0.55'; });
            }
            const teamSec = document.getElementById('page-team-seats');
            if (teamSec && !document.getElementById('ew-team-readonly-note')) {
                const note = document.createElement('div');
                note.id = 'ew-team-readonly-note';
                note.style.cssText = 'margin:0 0 14px;padding:10px 14px;border-radius:10px;background:#eff6ff;border:1px solid #bfdbfe;color:#1e3a8a;font-size:12.5px;font-weight:600;';
                note.textContent = 'Your Team View (Read-Only): You can view your own team details here. Only the Workspace Admin sees all teams and manages invites/roles.';
                teamSec.prepend(note);
                const seatForm = document.getElementById('teamSeatForm');
                if (seatForm) seatForm.style.display = 'none';
            }
        }
        if (perms.CAMPAIGN_POST && !perms.CAMPAIGN_POST.edit) {
            document.querySelectorAll('#headerNewCampaignBtn, #postCampaign, #campaignForm, #campaignForm button[type="submit"], #dhNewCampaignBtn, #dhNewCampaignPostBtn, #brandVideoForm, [data-del-video], [data-edit-campaign]').forEach((el) => {
                if (el.tagName === 'FORM') {
                    el.style.display = 'none';
                } else {
                    el.disabled = true;
                    el.style.display = 'none';
                }
            });
        }
        if (perms.BILLING_GST && !perms.BILLING_GST.view) {
            document.querySelectorAll('[data-page="billing"], #page-billing, #invoiceForm, #ovWalletBalance').forEach((el) => {
                el.style.display = 'none';
            });
        }
        if (isAdmin) {
            const legacyH = document.getElementById('legacyTeamRosterHeading');
            const legacyR = document.getElementById('teamSeatResults');
            const legacySum = document.querySelector('#page-team-seats .team-summary');
            if (legacyH) legacyH.style.display = 'none';
            if (legacyR) legacyR.style.display = 'none';
            if (legacySum) legacySum.style.display = 'none';
        }
    }

    async function renderPinnedSopChecklist() {
        if (!me) return;
        try {
            const rule = await api(`/api/v1/brand/${me.brandId}/sop-rules`);
            const text = String(rule.pinnedSopChecklist || '').trim();
            const targets = ['page-campaigns', 'page-contracts'];
            targets.forEach((secId) => {
                const sec = document.getElementById(secId);
                if (!sec) return;
                const bannerId = `ew-pinned-sop-${secId}`;
                let banner = document.getElementById(bannerId);
                if (!text && !rule.requireFinancialApproval && !rule.requireTwoStepContentSignOff) {
                    if (banner) banner.remove();
                    return;
                }
                if (!banner) {
                    banner = document.createElement('div');
                    banner.id = bannerId;
                    banner.style.cssText = 'margin:0 0 16px;padding:12px 14px;border-radius:12px;background:#fffbeb;border:1px solid #fde68a;color:#78350f;font-size:12.5px;line-height:1.5;';
                    sec.prepend(banner);
                }
                const rulesSummary = [
                    rule.requireFinancialApproval ? `Financial Approval > ₹${Number(rule.financialApprovalThresholdInr || 0).toLocaleString('en-IN')}` : null,
                    rule.requireTwoStepContentSignOff ? '2-Step Content Sign-Off (Manager + Brand Admin)' : null
                ].filter(Boolean).join(' · ');
                banner.innerHTML = `<div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap">
                    <strong>📌 Pinned Team SOP Checklist</strong>
                    ${rulesSummary ? `<span style="font-size:11px;font-weight:700;color:#92400e">${esc(rulesSummary)}</span>` : ''}
                </div>${text ? `<div style="margin-top:4px;white-space:pre-line">${esc(text)}</div>` : ''}`;
            });
        } catch {}
    }

    function workflowStatusBadge(status) {
        const s = String(status || 'DRAFT').toUpperCase();
        const map = { DRAFT: '#64748b', IN_REVIEW: '#d97706', CHANGES_REQUESTED: '#dc2626', APPROVED: '#0284c7', LIVE: '#16a34a', COMPLETED_PAID: '#7c3aed' };
        const color = map[s] || '#475569';
        return `<span style="display:inline-block;padding:3px 9px;border-radius:999px;font-size:11px;font-weight:700;background:${color}22;color:${color};border:1px solid ${color}66;">${esc(s)}</span>`;
    }

    async function renderCampaignWorkflowPanel() {
        const container = document.getElementById('page-campaigns');
        if (!container || !me) return;

        let panel = document.getElementById('ew-campaign-workflow-panel');
        if (!panel) {
            panel = document.createElement('div');
            panel.id = 'ew-campaign-workflow-panel';
            panel.style.cssText = 'margin:18px 0;padding:18px;border-radius:16px;background:rgba(255,255,255,0.88);border:1px solid #e2e8f0;color:#0f172a;box-shadow:0 6px 20px rgba(15,23,42,0.06);';
            container.prepend(panel);
        }

        panel.innerHTML = `<div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
            <div>
                <h3 style="margin:0;font-size:16px;color:#0b132b;">Campaign Approval Workflow</h3>
                <div style="font-size:12px;color:#475569;">Draft (Editor) → In Review (Approver) → Changes Requested / Approved → Live (Admin) → Completed / Paid (Admin / Finance)</div>
            </div>
            <button type="button" id="ew-wf-refresh" style="padding:6px 12px;border-radius:8px;border:1px solid #cbd5e1;background:#ffffff;color:#0b132b;cursor:pointer;font-size:12px;font-weight:600;">Refresh</button>
        </div>
        <div id="ew-wf-list" style="display:grid;gap:10px;">Loading campaigns...</div>`;
        document.getElementById('ew-wf-refresh')?.addEventListener('click', renderCampaignWorkflowPanel);

        try {
            const list = await api(`/api/v1/brand/${me.brandId}/campaigns`);
            const listEl = document.getElementById('ew-wf-list');
            if (!list.length) {
                listEl.innerHTML = '<div style="font-size:13px;color:#94a3b8;">No campaigns visible under your current scope.</div>';
                return;
            }
            const role = me.workspaceRole;
            listEl.innerHTML = list.map((c) => {
                const st = String(c.status || 'DRAFT').toUpperCase();
                const btns = [];
                if ((st === 'DRAFT' || st === 'CHANGES_REQUESTED') && (role === 'EDITOR' || role === 'CAMPAIGN_MANAGER' || role === 'ADMIN')) {
                    btns.push(`<button data-wf-action="submit-review" data-id="${c.id}" style="padding:6px 11px;border-radius:8px;border:none;background:#f59e0b;color:#0f172a;font-weight:700;font-size:12px;cursor:pointer;">Submit for Review</button>`);
                }
                if (st === 'IN_REVIEW' && (role === 'APPROVER' || role === 'CONTENT_REVIEWER' || role === 'ADMIN')) {
                    btns.push(`<button data-wf-action="request-changes" data-id="${c.id}" style="padding:6px 11px;border-radius:8px;border:1px solid #ef4444;background:transparent;color:#fca5a5;font-weight:600;font-size:12px;cursor:pointer;">Request Changes</button>`);
                    if (role === 'APPROVER' || role === 'ADMIN') {
                        btns.push(`<button data-wf-action="approve" data-id="${c.id}" style="padding:6px 11px;border-radius:8px;border:none;background:#0ea5e9;color:#fff;font-weight:700;font-size:12px;cursor:pointer;">Approve</button>`);
                    }
                }
                if (st === 'APPROVED' && role === 'ADMIN') {
                    btns.push(`<button data-wf-action="publish" data-id="${c.id}" style="padding:6px 11px;border-radius:8px;border:none;background:#16a34a;color:#fff;font-weight:700;font-size:12px;cursor:pointer;">Final Publish (Live)</button>`);
                }
                if ((st === 'LIVE' || st === 'ACCEPTING_APPLICATIONS') && (role === 'ADMIN' || role === 'FINANCE_MANAGER')) {
                    btns.push(`<button data-wf-action="release-payout" data-id="${c.id}" style="padding:6px 11px;border-radius:8px;border:none;background:#7c3aed;color:#fff;font-weight:700;font-size:12px;cursor:pointer;">Release Payout</button>`);
                }
                return `<div style="padding:12px 14px;border-radius:10px;background:rgba(30,41,59,0.75);border:1px solid rgba(148,163,184,0.18);display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;">
                    <div>
                        <div style="font-weight:700;font-size:14px;">${esc(c.title || 'Untitled Campaign')} ${workflowStatusBadge(st)}</div>
                        <div style="font-size:12px;color:#94a3b8;margin-top:4px;">Budget/Talent: ₹${esc(c.budgetPerTalent || 0)} • ${esc(c.shootCity || 'Remote')}</div>
                    </div>
                    <div style="display:flex;gap:8px;flex-wrap:wrap;">${btns.join('') || '<span style="font-size:11px;color:#64748b;">No workflow actions for your role</span>'}</div>
                </div>`;
            }).join('');

            listEl.querySelectorAll('[data-wf-action]').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    const id = btn.getAttribute('data-id');
                    const action = btn.getAttribute('data-wf-action');
                    let body;
                    if (action === 'request-changes') {
                        const notes = prompt('Enter revision notes:');
                        if (notes === null) return;
                        body = JSON.stringify({ notes });
                    }
                    try {
                        await api(`/api/v1/brand/${me.brandId}/campaigns/${id}/${action}`, {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body
                        });
                        renderCampaignWorkflowPanel();
                    } catch (err) { alert(err.message); }
                });
            });
        } catch (err) {
            const listEl = document.getElementById('ew-wf-list');
            if (listEl) listEl.innerHTML = `<div style="color:#f87171;font-size:13px;">${esc(err.message)}</div>`;
        }
    }

    async function loadAuditLogsIntoPanel(panel) {
        const q = panel.querySelector('#ew-audit-q')?.value.trim() || '';
        const action = panel.querySelector('#ew-audit-action')?.value || '';
        const actor = panel.querySelector('#ew-audit-actor')?.value.trim() || '';
        const from = panel.querySelector('#ew-audit-from')?.value || '';
        const to = panel.querySelector('#ew-audit-to')?.value || '';
        const params = new URLSearchParams();
        if (q) params.set('q', q);
        if (action && action !== 'ALL') params.set('action', action);
        if (actor) params.set('actor', actor);
        if (from) params.set('from', from);
        if (to) params.set('to', to);

        const logs = await api(`/api/v1/brand/${me.brandId}/audit-logs?${params.toString()}`);
        const auditEl = panel.querySelector('#ew-audit-table');
        if (!auditEl) return;
        auditEl.innerHTML = logs.length ? logs.map((l) => `
            <div style="padding:8px 10px;border-bottom:1px solid rgba(148,163,184,0.14);font-size:12px;color:#e2e8f0;display:flex;justify-content:space-between;gap:10px;flex-wrap:wrap;">
                <div>
                    <span style="padding:2px 7px;border-radius:999px;background:rgba(99,102,241,0.22);color:#c7d2fe;font-weight:700;font-size:10.5px;">${esc(l.action)}</span>
                    <span style="margin-left:6px;font-weight:600;">${esc(l.actorEmail)}</span>
                    <span style="margin-left:4px;font-size:11px;color:#94a3b8;">[${esc(l.actorRole)}]</span>
                    <div style="margin-top:3px;color:#cbd5e1;">${esc(l.details)}</div>
                </div>
                <div style="color:#94a3b8;font-size:11px;white-space:nowrap;">${esc(String(l.createdAt || '').replace('T', ' ').slice(0, 19))}</div>
            </div>
        `).join('') : '<div style="padding:12px;font-size:12px;color:#94a3b8;">No audit events matched these filters.</div>';
    }

    async function renderAdminGovernancePanel() {
        if (!me || me.workspaceRole !== 'ADMIN') return;
        const container = document.getElementById('page-team-seats');
        if (!container) return;

        let panel = document.getElementById('ew-admin-governance-panel');
        if (!panel) {
            panel = document.createElement('div');
            panel.id = 'ew-admin-governance-panel';
            panel.style.cssText = 'margin-bottom:20px;padding:22px;border-radius:16px;background:#ffffff;border:1px solid #e8e2d9;color:#141219;box-shadow:0 8px 24px rgba(20,18,25,0.06);';
            container.prepend(panel);
        }

        try {
            const [summary, campaigns] = await Promise.all([
                api(`/api/v1/brand/${me.brandId}/team-summary`),
                api(`/api/v1/brand/${me.brandId}/campaigns`).catch(() => [])
            ]);
            cachedCampaigns = Array.isArray(campaigns) ? campaigns : [];
            const members = summary.members || [];
            const sop = summary.sopRules || {};

            const campCheckboxesHtml = (prefix, selectedIdsRaw) => {
                const selectedSet = new Set(String(selectedIdsRaw || '').split(',').map((x) => x.trim()).filter(Boolean));
                if (!cachedCampaigns.length) return '<div style="font-size:11.5px;color:#94a3b8">No campaigns created yet.</div>';
                return cachedCampaigns.map((c) => `
                    <label style="display:inline-flex;align-items:center;gap:5px;margin-right:10px;font-size:12px;cursor:pointer">
                        <input type="checkbox" data-camp-assign="${prefix}" value="${c.id}" ${selectedSet.has(String(c.id)) ? 'checked' : ''} style="width:auto"> ${esc(c.title)}
                    </label>
                `).join('');
            };

            panel.innerHTML = `
                <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:14px;">
                    <div>
                        <h3 style="margin:0;font-size:18px;color:#141219;">Team Invites</h3>
                        <div style="font-size:12.5px;color:#6b7280;margin-top:3px;">
                            Teams Created: <strong style="color:#141219;">${summary.teamsUsed ?? 0} of ${summary.maxTeamsLimit ?? 1}</strong> · Seats Used: <strong style="color:#141219;">${summary.seatsUsed} of ${summary.seatsLimit}</strong> · Admin Seats: ${summary.adminSeatsUsed}/${summary.maxAdminSeats}
                        </div>
                    </div>
                </div>

                <!-- 1. Group / Team Invite & Direct Login Credential Setup -->
                <form id="ew-invite-form" style="padding:16px;border-radius:12px;background:#faf7f2;border:1px solid #e8e2d9;margin-bottom:16px;">
                    <div style="display:flex;gap:14px;align-items:center;flex-wrap:wrap;margin-bottom:10px;padding-bottom:8px;border-bottom:1px solid #e8e2d9;">
                        <span style="font-size:12px;font-weight:700;color:#4b5563;">Provisioning Mode:</span>
                        <label style="display:inline-flex;align-items:center;gap:6px;font-size:12.5px;color:#141219;cursor:pointer;">
                            <input type="radio" name="ew-prov-mode" value="CREDENTIALS" checked style="width:auto"> Create Direct Team Credentials (Group Email + Password)
                        </label>
                        <label style="display:inline-flex;align-items:center;gap:6px;font-size:12.5px;color:#141219;cursor:pointer;">
                            <input type="radio" name="ew-prov-mode" value="INVITE" style="width:auto"> Send Group Invite Link
                        </label>
                    </div>
                    <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(170px,1fr));gap:10px;">
                        <input id="ew-invite-email" type="email" required placeholder="Group / Team Email * (e.g. casting-team@brand.com)" style="padding:8px 10px;border-radius:8px;border:1px solid #d6d3d1;background:#ffffff;color:#141219;">
                        <input id="ew-invite-name" type="text" required placeholder="Team / Group Name * (e.g. Casting Team)" style="padding:8px 10px;border-radius:8px;border:1px solid #d6d3d1;background:#ffffff;color:#141219;">
                        <select id="ew-invite-scope" style="padding:8px 10px;border-radius:8px;border:1px solid #d6d3d1;background:#ffffff;color:#141219;">
                            <option value="ALL">All Workspace Campaigns</option>
                            <option value="ASSIGNED">Assigned Campaigns Only</option>
                        </select>
                        <input id="ew-invite-expiry" type="date" title="Optional Access Expiry Date" style="padding:8px 10px;border-radius:8px;border:1px solid #d6d3d1;background:#ffffff;color:#141219;">
                    </div>
                    <div id="ew-roles-picker" style="margin-top:10px;padding:10px 12px;border-radius:8px;background:#ffffff;border:1px solid #e8e2d9;">
                        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
                            <span style="font-size:12px;font-weight:700;color:#141219;">Select Team Roles (up to ${summary.seatsLimit || 6} roles for your plan):</span>
                            <span id="ew-roles-count" style="font-size:11.5px;font-weight:700;color:#be123c;">1 / ${summary.seatsLimit || 6} selected</span>
                        </div>
                        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:6px 12px;">
                            ${ROLE_PRESETS.map((r) => `
                                <label style="display:flex;align-items:center;gap:7px;font-size:12.5px;color:#141219;cursor:pointer;">
                                    <input type="checkbox" class="ew-role-chk" value="${r.code}" ${r.code === 'CAMPAIGN_MANAGER' ? 'checked' : ''} style="width:auto;accent-color:#be123c;">
                                    <span>${esc(r.label)}</span>
                                </label>
                            `).join('')}
                        </div>
                    </div>
                    <div id="ew-cred-password-wrap" style="margin-top:10px;display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
                        <input id="ew-cred-password" type="text" placeholder="Assign Team Password (min 6 chars, or leave blank + Auto-Generate)" style="flex:1;min-width:240px;padding:8px 10px;border-radius:8px;border:1px solid #d6d3d1;background:#ffffff;color:#141219;">
                        <label style="display:inline-flex;align-items:center;gap:5px;font-size:12px;color:#4b5563;cursor:pointer;">
                            <input id="ew-cred-autogen" type="checkbox" style="width:auto"> Auto-generate strong password
                        </label>
                    </div>
                    <div id="ew-invite-campaigns-wrap" hidden style="margin-top:10px;padding:8px 10px;border-radius:8px;background:#ffffff;border:1px solid #e8e2d9;">
                        <div style="font-size:11.5px;font-weight:700;color:#6b7280;margin-bottom:4px;">Assign Specific Campaigns:</div>
                        ${campCheckboxesHtml('inv', '')}
                    </div>
                    <details style="margin-top:10px;padding:8px 10px;border-radius:8px;background:#ffffff;border:1px solid #e8e2d9;">
                        <summary style="cursor:pointer;font-size:12.5px;font-weight:700;color:#374151;">⚙ Customize Module Permissions Matrix (View / Create-Edit / Approve)</summary>
                        ${renderPermissionMatrixHtml('inv', defaultPermsForRole('CAMPAIGN_MANAGER'))}
                    </details>
                    <div style="margin-top:12px;display:flex;justify-content:flex-end;">
                        ${(() => {
                            const seatLimitHit = (summary.seatsUsed ?? 0) >= (summary.seatsLimit ?? 1);
                            const teamLimitHit = (summary.teamsUsed ?? 0) >= (summary.maxTeamsLimit ?? 1);
                            const limitHit = seatLimitHit || teamLimitHit;
                            const label = seatLimitHit
                                ? `Seat Limit Reached (${summary.seatsUsed ?? 0}/${summary.seatsLimit ?? 1})`
                                : (teamLimitHit ? `Team Limit Reached (${summary.maxTeamsLimit ?? 1} max)` : 'Create Login Credentials');
                            return `<button id="ew-prov-submit-btn" type="submit" ${limitHit ? 'disabled' : ''} style="padding:9px 16px;border-radius:8px;border:none;background:${limitHit ? '#9ca3af' : '#be123c'};color:#fff;font-weight:700;cursor:${limitHit ? 'not-allowed' : 'pointer'};">${label}</button>`;
                        })()}
                    </div>
                </form>
                <div id="ew-invite-result" style="display:none;margin-bottom:14px;padding:10px 12px;border-radius:8px;background:#ecfdf5;border:1px solid #a7f3d0;color:#065f46;font-size:12px;"></div>

                <!-- 2. All Teams Roster (Click Team Name to view roles & work) -->
                <div style="font-size:13px;font-weight:700;color:#141219;margin-bottom:6px;">All Workspace Teams (${members.length}) — Click a team name to view roles &amp; work</div>
                <div id="ew-team-table">
                    ${members.map((m) => {
                        const rolesList = String(m.allowedRoles || m.role || 'VIEWER').split(',').map((x) => x.trim()).filter(Boolean);
                        return `
                        <div style="padding:11px 12px;border-bottom:1px solid #e8e2d9;font-size:13px;">
                            <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;">
                                <div>
                                    <button type="button" data-toggle-team="${m.id}" style="background:none;border:none;padding:0;font:inherit;font-weight:700;color:#be123c;cursor:pointer;text-decoration:underline;">${esc(m.fullName || m.email)}</button>
                                    <span style="color:#6b7280;margin-left:6px;">(${esc(m.email)})</span>
                                    <span style="margin-left:6px;font-size:11px;padding:2px 7px;border-radius:999px;background:#f3f4f6;color:#374151;">${esc(m.status)}</span>
                                    ${m.isOwner ? '<span style="margin-left:5px;font-size:11px;padding:2px 7px;border-radius:999px;background:#be123c;color:#fff;">Owner</span>' : ''}
                                    <span style="margin-left:5px;font-size:11px;padding:2px 7px;border-radius:999px;background:#eff6ff;color:#1d4ed8;">${rolesList.length} role${rolesList.length > 1 ? 's' : ''}</span>
                                </div>
                                ${['REVOKED', 'CANCELLED'].includes(String(m.status).toUpperCase()) ? '' : `
                                <div style="display:flex;gap:6px;align-items:center;flex-wrap:wrap;">
                                    <select data-role-member="${m.id}" ${m.isOwner ? 'disabled title="Workspace Owner role cannot be downgraded"' : ''} style="padding:4px 8px;border-radius:6px;background:#ffffff;color:#141219;border:1px solid #d6d3d1;font-size:12px;">
                                        ${ROLE_PRESETS.map((r) => `<option value="${r.code}" ${m.role === r.code ? 'selected' : ''}>${esc(r.label)}</option>`).join('')}
                                    </select>
                                    <button type="button" data-edit-member="${m.id}" style="padding:4px 9px;border-radius:6px;border:1px solid #d6d3d1;background:#ffffff;color:#374151;font-size:12px;cursor:pointer;">Permissions / Scope</button>
                                    ${m.status === 'PENDING' ? `
                                        <button type="button" data-resend-invite="${m.id}" style="padding:4px 9px;border-radius:6px;border:1px solid #0284c7;background:#ffffff;color:#0284c7;font-size:12px;cursor:pointer;">Resend</button>
                                        <button type="button" data-cancel-invite="${m.id}" style="padding:4px 9px;border-radius:6px;border:1px solid #d97706;background:#ffffff;color:#d97706;font-size:12px;cursor:pointer;">Cancel Invite</button>
                                    ` : ''}
                                    ${!m.isOwner ? `<button type="button" data-revoke-member="${m.id}" style="padding:4px 9px;border-radius:6px;border:1px solid #dc2626;background:#ffffff;color:#dc2626;font-size:12px;cursor:pointer;">Revoke</button>` : ''}
                                </div>`}
                            </div>
                            <div id="ew-team-details-${m.id}" hidden style="margin-top:10px;padding:12px;border-radius:10px;background:#faf7f2;border:1px solid #e8e2d9;">
                                <div style="font-size:12.5px;margin-bottom:6px;"><strong>Team Name:</strong> ${esc(m.fullName || 'Workspace Team')} &nbsp;·&nbsp; <strong>Group Email:</strong> ${esc(m.email)}</div>
                                <div style="font-size:12px;font-weight:700;color:#374151;margin-bottom:4px;">Enabled Roles &amp; Work They Are Doing:</div>
                                <ul style="margin:0;padding-left:18px;font-size:12px;color:#4b5563;line-height:1.55;">
                                    ${rolesList.map((rc) => `<li><strong>${esc(roleLabel(rc))}:</strong> ${esc(ROLE_WORK_DESC[rc] || 'Workspace collaboration')}</li>`).join('')}
                                </ul>
                            </div>
                            <div id="ew-edit-drawer-${m.id}" hidden style="margin-top:10px;padding:10px;border-radius:10px;background:#faf7f2;border:1px solid #e8e2d9;">
                                <div style="display:flex;gap:10px;flex-wrap:wrap;align-items:center;margin-bottom:8px;">
                                    <label style="font-size:12px;color:#374151;">Campaign Scope:
                                        <select data-edit-scope="${m.id}" style="padding:4px 8px;border-radius:6px;background:#ffffff;color:#141219;border:1px solid #d6d3d1;margin-left:4px;">
                                            <option value="ALL" ${m.campaignScope !== 'ASSIGNED' ? 'selected' : ''}>All Workspace Campaigns</option>
                                            <option value="ASSIGNED" ${m.campaignScope === 'ASSIGNED' ? 'selected' : ''}>Assigned Campaigns Only</option>
                                        </select>
                                    </label>
                                    <label style="font-size:12px;color:#374151;">Access Expiry:
                                        <input type="date" data-edit-expiry="${m.id}" value="${m.accessExpiresAt ? esc(String(m.accessExpiresAt).slice(0, 10)) : ''}" style="padding:4px 8px;border-radius:6px;background:#ffffff;color:#141219;border:1px solid #d6d3d1;margin-left:4px;">
                                    </label>
                                </div>
                                <div data-edit-camps-wrap="${m.id}" ${m.campaignScope === 'ASSIGNED' ? '' : 'hidden'} style="margin-bottom:8px;">
                                    ${campCheckboxesHtml('edit-' + m.id, m.assignedCampaignIds)}
                                </div>
                                ${renderPermissionMatrixHtml('edit-' + m.id, m.permissions)}
                                <div style="margin-top:8px;display:flex;gap:8px;justify-content:flex-end;">
                                    <button type="button" data-save-perms="${m.id}" style="padding:6px 12px;border-radius:8px;border:none;background:#be123c;color:#fff;font-weight:700;font-size:12px;cursor:pointer;">Save Permissions &amp; Scope</button>
                                </div>
                            </div>
                        </div>
                    `; }).join('')}
                </div>
            `;

            const maxRoles = Number(summary.seatsLimit || 6);
            function syncRoleCheckboxes() {
                const chks = [...panel.querySelectorAll('.ew-role-chk')];
                const checked = chks.filter((c) => c.checked);
                const countEl = panel.querySelector('#ew-roles-count');
                if (countEl) countEl.textContent = `${checked.length} / ${maxRoles} selected`;
                chks.forEach((c) => {
                    c.disabled = !c.checked && checked.length >= maxRoles;
                });
                if (checked.length > 0) {
                    applyPermissionMatrix(panel, 'inv', defaultPermsForRole(checked[0].value));
                }
            }
            panel.querySelectorAll('.ew-role-chk').forEach((chk) => {
                chk.addEventListener('change', syncRoleCheckboxes);
            });
            syncRoleCheckboxes();

            panel.querySelectorAll('[data-toggle-team]').forEach((btn) => {
                btn.addEventListener('click', () => {
                    const det = panel.querySelector(`#ew-team-details-${btn.dataset.toggleTeam}`);
                    if (det) det.hidden = !det.hidden;
                });
            });
            panel.querySelector('#ew-invite-scope')?.addEventListener('change', (e) => {
                const wrap = panel.querySelector('#ew-invite-campaigns-wrap');
                if (wrap) wrap.hidden = e.target.value !== 'ASSIGNED';
            });

            panel.querySelectorAll('input[name="ew-prov-mode"]').forEach((rad) => {
                rad.addEventListener('change', () => {
                    const isCred = rad.value === 'CREDENTIALS' && rad.checked;
                    const pwWrap = panel.querySelector('#ew-cred-password-wrap');
                    const subBtn = panel.querySelector('#ew-prov-submit-btn');
                    if (pwWrap) pwWrap.style.display = isCred ? 'flex' : 'none';
                    if (subBtn) subBtn.textContent = isCred ? 'Create Login Credentials' : 'Send Workspace Invite';
                });
            });

            panel.querySelector('#ew-invite-form')?.addEventListener('submit', async (e) => {
                e.preventDefault();
                const resBox = panel.querySelector('#ew-invite-result');
                resBox.style.display = 'none';
                const scope = panel.querySelector('#ew-invite-scope').value;
                const assignedIds = [...panel.querySelectorAll('[data-camp-assign="inv"]:checked')].map((x) => x.value).join(',');
                const mode = panel.querySelector('input[name="ew-prov-mode"]:checked')?.value || 'CREDENTIALS';
                const selectedRoles = [...panel.querySelectorAll('.ew-role-chk:checked')].map((x) => x.value);
                if (!selectedRoles.length) {
                    alert('Please select at least 1 role for this team.');
                    return;
                }
                const basePayload = {
                    email: panel.querySelector('#ew-invite-email').value.trim(),
                    fullName: panel.querySelector('#ew-invite-name').value.trim(),
                    role: selectedRoles[0],
                    roles: selectedRoles,
                    campaignScope: scope,
                    assignedCampaignIds: scope === 'ASSIGNED' ? assignedIds : '',
                    accessExpiresAt: panel.querySelector('#ew-invite-expiry').value || '',
                    permissions: readPermissionMatrix(panel, 'inv')
                };
                try {
                    if (mode === 'CREDENTIALS') {
                        const rawPw = panel.querySelector('#ew-cred-password')?.value || '';
                        const autogen = Boolean(panel.querySelector('#ew-cred-autogen')?.checked) || !rawPw;
                        const resp = await api(`/api/v1/brand/${me.brandId}/team-credentials`, {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({
                                ...basePayload,
                                password: rawPw,
                                generatePassword: autogen
                            })
                        });
                        const loginLink = `${window.location.origin}${resp.loginUrl || '/brands-login.html'}`;
                        resBox.innerHTML = `Team Member Credentials Active! Email: <code>${esc(resp.email)}</code> · Password: <code style="user-select:all;">${esc(resp.generatedPassword)}</code> · Role: <strong>${esc(resp.workspaceRole)}</strong> · Sign in at <a href="${esc(loginLink)}" target="_blank" style="color:#5b21b6;font-weight:700;">${esc(loginLink)}</a>`;
                        resBox.style.display = 'block';
                        setTimeout(() => renderAdminGovernancePanel(), 2500);
                    } else {
                        const resp = await api(`/api/v1/brand/${me.brandId}/team-invites`, {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify(basePayload)
                        });
                        const fullUrl = `${window.location.origin}${resp.inviteUrl}`;
                        resBox.innerHTML = `Invite created! Share link: <code style="user-select:all;">${esc(fullUrl)}</code>`;
                        resBox.style.display = 'block';
                        setTimeout(() => renderAdminGovernancePanel(), 1500);
                    }
                } catch (err) { alert(err.message); }
            });

            panel.querySelectorAll('[data-role-member]').forEach((sel) => {
                sel.addEventListener('change', async () => {
                    try {
                        await api(`/api/v1/brand/${me.brandId}/team-members/${sel.dataset.roleMember}/role`, {
                            method: 'PATCH',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ role: sel.value })
                        });
                        renderAdminGovernancePanel();
                    } catch (err) { alert(err.message); renderAdminGovernancePanel(); }
                });
            });

            panel.querySelectorAll('[data-edit-member]').forEach((btn) => {
                btn.addEventListener('click', () => {
                    const dr = panel.querySelector(`#ew-edit-drawer-${btn.dataset.editMember}`);
                    if (dr) dr.hidden = !dr.hidden;
                });
            });
            panel.querySelectorAll('[data-edit-scope]').forEach((sel) => {
                sel.addEventListener('change', () => {
                    const w = panel.querySelector(`[data-edit-camps-wrap="${sel.dataset.editScope}"]`);
                    if (w) w.hidden = sel.value !== 'ASSIGNED';
                });
            });
            panel.querySelectorAll('[data-save-perms]').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    const mid = btn.dataset.savePerms;
                    const scope = panel.querySelector(`[data-edit-scope="${mid}"]`)?.value || 'ALL';
                    const expiry = panel.querySelector(`[data-edit-expiry="${mid}"]`)?.value || '';
                    const assignedIds = [...panel.querySelectorAll(`[data-camp-assign="edit-${mid}"]:checked`)].map((x) => x.value).join(',');
                    try {
                        await api(`/api/v1/brand/${me.brandId}/team-members/${mid}/permissions`, {
                            method: 'PUT',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({
                                permissions: readPermissionMatrix(panel, 'edit-' + mid),
                                campaignScope: scope,
                                assignedCampaignIds: scope === 'ASSIGNED' ? assignedIds : '',
                                accessExpiresAt: expiry
                            })
                        });
                        renderAdminGovernancePanel();
                    } catch (err) { alert(err.message); }
                });
            });

            panel.querySelectorAll('[data-resend-invite]').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    try {
                        const r = await api(`/api/v1/brand/${me.brandId}/team-invites/${btn.dataset.resendInvite}/resend`, { method: 'POST' });
                        alert('Invite resent! Link: ' + window.location.origin + r.inviteUrl);
                        renderAdminGovernancePanel();
                    } catch (err) { alert(err.message); }
                });
            });
            panel.querySelectorAll('[data-cancel-invite]').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    if (!confirm('Cancel this pending invite?')) return;
                    try {
                        await api(`/api/v1/brand/${me.brandId}/team-invites/${btn.dataset.cancelInvite}/cancel`, { method: 'DELETE' });
                        renderAdminGovernancePanel();
                    } catch (err) { alert(err.message); }
                });
            });
            panel.querySelectorAll('[data-revoke-member]').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    if (!confirm('Revoke this member’s workspace access?')) return;
                    try {
                        await api(`/api/v1/brand/${me.brandId}/team-members/${btn.dataset.revokeMember}`, { method: 'DELETE' });
                        renderAdminGovernancePanel();
                    } catch (err) { alert(err.message); }
                });
            });

            panel.querySelector('#ew-sop-rules-form')?.addEventListener('submit', async (e) => {
                e.preventDefault();
                const msg = panel.querySelector('#ew-sop-msg');
                msg.textContent = 'Saving SOP rules...';
                try {
                    await api(`/api/v1/brand/${me.brandId}/sop-rules`, {
                        method: 'PUT',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({
                            requireFinancialApproval: panel.querySelector('#ew-sop-fin-chk').checked,
                            financialApprovalThresholdInr: Number(panel.querySelector('#ew-sop-fin-amt').value || 50000),
                            requireTwoStepContentSignOff: panel.querySelector('#ew-sop-2step-chk').checked,
                            pinnedSopChecklist: panel.querySelector('#ew-sop-checklist').value.trim()
                        })
                    });
                    msg.textContent = '✓ SOP rules saved & synced!';
                    renderPinnedSopChecklist();
                    loadAuditLogsIntoPanel(panel);
                } catch (err) { msg.textContent = err.message; }
            });

            panel.querySelector('#ew-audit-filter-btn')?.addEventListener('click', () => loadAuditLogsIntoPanel(panel));
            panel.querySelector('#ew-audit-export-btn')?.addEventListener('click', () => {
                const params = new URLSearchParams();
                const q = panel.querySelector('#ew-audit-q')?.value.trim() || '';
                const action = panel.querySelector('#ew-audit-action')?.value || '';
                const actor = panel.querySelector('#ew-audit-actor')?.value.trim() || '';
                const from = panel.querySelector('#ew-audit-from')?.value || '';
                const to = panel.querySelector('#ew-audit-to')?.value || '';
                if (q) params.set('q', q);
                if (action && action !== 'ALL') params.set('action', action);
                if (actor) params.set('actor', actor);
                if (from) params.set('from', from);
                if (to) params.set('to', to);
                window.location.href = `/api/v1/brand/${me.brandId}/audit-logs/export?${params.toString()}`;
            });

            // Team Invites panel ready
        } catch (err) {
            panel.innerHTML = `<div style="color:#dc2626;font-size:13px;">${esc(err.message)}</div>`;
        }
    }

    window.__ewRenderTeamInvites = () => {
        if (me?.workspaceRole === 'ADMIN') {
            renderAdminGovernancePanel();
        }
    };

    async function boot() {
        try {
            me = await api('/api/v1/brand/me');
            applyUiGuardrails(me.workspaceRole || 'VIEWER');
            document.addEventListener('click', (e) => {
                if (e.target.closest('.nav[data-page], .module-card[data-page]')) {
                    setTimeout(() => applyUiGuardrails(me?.workspaceRole || 'VIEWER'), 80);
                }
            });
            renderPinnedSopChecklist();
            renderCampaignWorkflowPanel();
            if (me.workspaceRole === 'ADMIN') {
                renderAdminGovernancePanel();
            }
        } catch {}
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', boot);
    } else {
        setTimeout(boot, 250);
    }
})();
