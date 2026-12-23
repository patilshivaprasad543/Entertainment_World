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
        const isTeamSeatsPage = document.getElementById('page-team-seats') && !document.getElementById('page-team-seats').hidden;
        const existingRbacBadge = document.getElementById('ew-rbac-badge');
        if (!isTeamSeatsPage) {
            if (existingRbacBadge) existingRbacBadge.remove();
        } else if (header && !existingRbacBadge) {
            const c = roleColor(role);
            const badge = document.createElement('span');
            badge.id = 'ew-rbac-badge';
            badge.style.cssText = 'display:inline-flex;align-items:center;gap:6px;padding:4px 12px;border-radius:999px;font-size:12px;font-weight:800;background:linear-gradient(135deg,#fef3c7,#fde68a);color:#78350f;border:1px solid #f59e0b;margin-left:10px;';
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
                sb.style.cssText = 'margin:8px 0 12px;padding:9px 14px;border-radius:10px;background:#fdf3e7;border:1px solid rgba(139,26,26,0.22);border-left:4px solid #b91c1c;color:#6e1111;font-size:12.5px;font-weight:700;';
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
            const targets = ['page-contracts'];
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

        const existingPanel = document.getElementById('ew-admin-governance-panel');
        if (existingPanel) existingPanel.remove();

        try {
            const summary = await api(`/api/v1/brand/${me.brandId}/team-summary`);
            const seatUsageEl = document.getElementById('seatUsage');
            if (seatUsageEl) {
                seatUsageEl.innerHTML = `Teams Created: <strong>${summary.teamsUsed ?? 0} of ${summary.maxTeamsLimit ?? 1}</strong> · Seats Used: <strong>${summary.seatsUsed} of ${summary.seatsLimit}</strong> · Admin Seats: <strong>${summary.adminSeatsUsed}/${summary.maxAdminSeats}</strong>`;
            }
        } catch (err) {
            console.warn('Could not load team summary:', err.message);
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
                if (e.target.closest('.nav[data-nav-group], .nav[data-page], .subtab-pill[data-page], .module-card[data-page], [data-page]')) {
                    setTimeout(() => applyUiGuardrails(me?.workspaceRole || 'VIEWER'), 80);
                }
            });
            renderPinnedSopChecklist();
            document.getElementById('ew-campaign-workflow-panel')?.remove();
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
