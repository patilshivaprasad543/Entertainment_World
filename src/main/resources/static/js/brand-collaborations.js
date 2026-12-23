(() => {
    'use strict';

    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
    const money = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');

    const state = {
        filter: 'ALL',
        search: '',
        items: []
    };

    function getBrandId() {
        return window.ewBrandPortal?.getBrandId ? window.ewBrandPortal.getBrandId() : (typeof window.brandId !== 'undefined' ? window.brandId : 1);
    }

    async function api(path, opts = {}) {
        const jwt = sessionStorage.getItem('ew_brand_jwt');
        const res = await fetch(`/api/v1/brand/${getBrandId()}${path}`, {
            credentials: 'same-origin',
            ...opts,
            headers: {
                'Content-Type': 'application/json',
                ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}),
                ...(opts.headers || {})
            }
        });
        if (!res.ok) throw new Error(`Request failed (${res.status})`);
        return res.json();
    }

    function parseSafe(raw) {
        if (!raw) return {};
        if (typeof raw === 'object') return raw;
        try { return JSON.parse(raw); } catch (_) { return {}; }
    }

    function classifyCollabStatus(req, wf) {
        const st = String(req.status || '').toUpperCase();
        if (st === 'CANCELLED' || st === 'WITHDRAWN' || st === 'REJECTED') return 'CANCELLED';
        const payDone = Boolean(wf.payoutReleased) || ['PAID', 'RELEASED'].includes(String(wf.paymentStatus || '').toUpperCase());
        const draftApproved = Boolean(wf.draftApproved) || String(wf.draftStatus || '').toUpperCase() === 'APPROVED';
        const isZeroOrBarter = String(req.paymentStructure || '').toUpperCase() === 'PRODUCT_BARTER' || Number(req.budget || 0) <= 0;
        if (st === 'COMPLETED' || payDone || wf.projectStatus === 'COMPLETED' || (draftApproved && isZeroOrBarter)) return 'COMPLETED';
        const delivs = Array.isArray(wf.deliverableItems) ? wf.deliverableItems : [];
        if (delivs.length && delivs.every(d => ['Approved', 'Completed'].includes(d.status))) return 'ACTIVE';
        if (delivs.some(d => d.status === 'Changes Requested') || String(wf.draftStatus || '').toUpperCase() === 'CHANGES_REQUESTED') {
            return 'REVISION_REQUESTED';
        }
        if (draftApproved) return 'ACTIVE';
        if (delivs.some(d => ['Submitted', 'Under Review'].includes(d.status))
            || ['SUBMITTED', 'DRAFT_SUBMITTED', 'PENDING_APPROVAL'].includes(String(wf.draftStatus || '').toUpperCase())) {
            return 'UNDER_REVIEW';
        }
        if (delivs.some(d => ['Not Started', 'In Progress'].includes(d.status)) || (!delivs.length && !req.draftUrl && !wf.draftUrl)) {
            return 'PENDING_DELIVERIES';
        }
        return 'ACTIVE';
    }

    function getDeliverableProgress(req, wf, catDetails) {
        const items = Array.isArray(wf.deliverableItems) && wf.deliverableItems.length
            ? wf.deliverableItems
            : (Array.isArray(catDetails.deliverableItems) ? catDetails.deliverableItems : []);
        const payDone = Boolean(wf.payoutReleased) || ['PAID', 'RELEASED'].includes(String(wf.paymentStatus || '').toUpperCase());
        const draftApproved = Boolean(wf.draftApproved) || String(wf.draftStatus || '').toUpperCase() === 'APPROVED';
        const isCompleted = String(req.status || '').toUpperCase() === 'COMPLETED' || payDone || draftApproved;
        if (!items.length) {
            const hasDraft = Boolean(req.draftUrl || wf.draftUrl);
            const done = isCompleted ? 1 : 0;
            return { done, total: 1, pct: done ? 100 : (hasDraft ? 50 : 0) };
        }
        if (isCompleted) return { done: items.length, total: items.length, pct: 100 };
        const done = items.filter(d => ['Approved', 'Completed'].includes(d.status)).length;
        return { done, total: items.length, pct: Math.round((done / items.length) * 100) };
    }

    function injectStyles() {
        if (document.getElementById('ewbc-styles')) return;
        const s = document.createElement('style');
        s.id = 'ewbc-styles';
        s.textContent = `
            .ewbc-hdr{display:flex;justify-content:space-between;align-items:flex-end;flex-wrap:wrap;gap:12px;margin-bottom:14px}
            .ewbc-pills{display:flex;gap:8px;flex-wrap:wrap;margin-bottom:14px}
            .ewbc-pill{padding:7px 14px;border-radius:999px;border:1px solid #d6d3cd;background:#fff;color:#334155;font-size:12.5px;font-weight:700;cursor:pointer}
            .ewbc-pill.is-active{background:#be123c;border-color:#be123c;color:#fff}
            .ewbc-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(360px,1fr));gap:16px}
            .ewbc-card{background:#fff;border:1px solid #e7e2da;border-radius:16px;padding:16px;display:flex;flex-direction:column;justify-content:space-between;gap:12px;box-shadow:0 6px 18px rgba(15,23,42,.05)}
            .ewbc-top{display:flex;justify-content:space-between;align-items:flex-start;gap:10px}
            .ewbc-pro{display:flex;align-items:center;gap:10px;min-width:0}
            .ewbc-av{width:46px;height:46px;border-radius:50%;background:#ffe4e6;color:#be123c;font-weight:900;display:grid;place-items:center;overflow:hidden;border:2px solid #fecdd3;flex-shrink:0}
            .ewbc-av img{width:100%;height:100%;object-fit:cover}
            .ewbc-badge{padding:3px 10px;border-radius:999px;font-size:10.5px;font-weight:800;text-transform:uppercase;letter-spacing:.05em;white-space:nowrap}
            .ewbc-badge-ACTIVE{background:#dbeafe;color:#1e40af}
            .ewbc-badge-PENDING_DELIVERIES{background:#f1f5f9;color:#334155}
            .ewbc-badge-UNDER_REVIEW{background:#fef3c7;color:#92400e}
            .ewbc-badge-REVISION_REQUESTED{background:#ffedd5;color:#9a3412}
            .ewbc-badge-COMPLETED{background:#dcfce7;color:#166534}
            .ewbc-badge-CANCELLED{background:#fee2e2;color:#991b1b}
            .ewbc-meta{display:grid;grid-template-columns:1fr 1fr;gap:8px;font-size:12.5px;color:#475569;padding:10px;border-radius:10px;background:#faf8f5;border:1px solid #ece6de}
            .ewbc-meta strong{display:block;font-size:10.5px;color:#64748b;text-transform:uppercase;letter-spacing:.04em}
            .ewbc-bar{height:7px;border-radius:999px;background:#e2e8f0;overflow:hidden}
            .ewbc-bar > div{height:100%;background:linear-gradient(90deg,#be123c,#f97316)}
            @media(max-width:640px){.ewbc-grid{grid-template-columns:1fr}.ewbc-meta{grid-template-columns:1fr}}
        `;
        document.head.appendChild(s);
    }

    function ensureShell() {
        const root = document.getElementById('brand-collaborations-root');
        if (!root) return null;
        if (root.dataset.ewbcInit) return root;
        injectStyles();
        root.dataset.ewbcInit = '1';
        root.innerHTML = `
            <div class="ewbc-hdr">
                <div>
                    <div class="eyebrow">BRAND PROMOTION · COLLABORATIONS</div>
                    <h1 class="title" style="margin:2px 0 4px">Collaborations</h1>
                    <p class="sub" style="margin:0">Central workspace for all accepted influencer and professional collaborations — deliverables, schedule, messages, agreements &amp; payments.</p>
                </div>
                <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap">
                    <input id="ewbc-search" type="search" placeholder="Search project or professional…" style="padding:9px 12px;border:1px solid #d6d3cd;border-radius:10px;font-size:13px;min-width:220px">
                    <button type="button" class="button secondary" id="ewbc-refresh-btn">Refresh</button>
                </div>
            </div>
            <div class="ewbc-pills" id="ewbc-pills">
                ${[['ALL', 'All'], ['ACTIVE', 'Active'], ['PENDING_DELIVERIES', 'Pending Deliveries'], ['UNDER_REVIEW', 'Under Review'], ['REVISION_REQUESTED', 'Revision Requested'], ['COMPLETED', 'Completed'], ['CANCELLED', 'Cancelled']]
                    .map(([k, l]) => `<button type="button" class="ewbc-pill${k === 'ALL' ? ' is-active' : ''}" data-ewbc-filter="${k}">${l}</button>`).join('')}
            </div>
            <div id="ewbc-grid" class="ewbc-grid"></div>
        `;
        root.querySelectorAll('[data-ewbc-filter]').forEach(btn => {
            btn.onclick = () => {
                state.filter = btn.dataset.ewbcFilter;
                root.querySelectorAll('[data-ewbc-filter]').forEach(b => b.classList.toggle('is-active', b === btn));
                renderGrid();
            };
        });
        document.getElementById('ewbc-search')?.addEventListener('input', (e) => {
            state.search = e.target.value.trim().toLowerCase();
            renderGrid();
        });
        document.getElementById('ewbc-refresh-btn')?.addEventListener('click', load);
        return root;
    }

    function renderGrid() {
        const grid = document.getElementById('ewbc-grid');
        if (!grid) return;
        const rows = state.items.filter(item => {
            if (state.filter !== 'ALL' && item.status !== state.filter) return false;
            if (state.search) {
                const hay = `${item.name} ${item.profession} ${item.projectName} ${item.category}`.toLowerCase();
                if (!hay.includes(state.search)) return false;
            }
            return true;
        });

        if (!rows.length) {
            grid.innerHTML = `<div class="empty" style="grid-column:1 / -1;text-align:center;padding:34px 16px">
                <strong>No collaborations in this view yet.</strong>
                <div class="muted" style="margin-top:6px">When a professional accepts your invitation from Discover Talent, it automatically appears here.</div>
            </div>`;
            return;
        }

        grid.innerHTML = rows.map(it => {
            const initials = it.name.slice(0, 2).toUpperCase();
            const label = it.status.replace('_', ' ');
            return `
                <article class="ewbc-card">
                    <div>
                        <div class="ewbc-top">
                            <div class="ewbc-pro">
                                <div class="ewbc-av">${it.avatar ? `<img src="${esc(it.avatar)}" alt="${esc(it.name)}">` : esc(initials)}</div>
                                <div style="min-width:0">
                                    <h3 style="margin:0;font-size:15.5px">${esc(it.name)}</h3>
                                    <div class="muted" style="font-size:12px">${esc(it.profession)}</div>
                                </div>
                            </div>
                            <span class="ewbc-badge ewbc-badge-${esc(it.status)}">${esc(label)}</span>
                        </div>
                        <div style="margin:12px 0 8px">
                            <div style="font-size:15px;font-weight:800;color:#0f172a">${esc(it.projectName)}</div>
                            <div class="muted" style="font-size:12px">${esc(it.category)}</div>
                        </div>
                        <div class="ewbc-meta">
                            <div><strong>Agreed Budget</strong>${it.isBarter ? 'Product Barter' : money(it.agreedBudget)}</div>
                            <div><strong>Dates</strong>${esc(it.datesLabel)}</div>
                        </div>
                        <div style="margin-top:10px">
                            <div style="display:flex;justify-content:space-between;font-size:11.5px;color:#475569;margin-bottom:4px">
                                <span>Deliverable Progress</span><strong>${it.progress.done} / ${it.progress.total} (${it.progress.pct}%)</strong>
                            </div>
                            <div class="ewbc-bar"><div style="width:${it.progress.pct}%"></div></div>
                        </div>
                        ${it.proFeedback ? `<div style="margin-top:10px;padding:8px 10px;border-radius:10px;background:#fffbeb;border:1px solid #fde68a;font-size:12px;color:#92400e"><strong>Professional Feedback:</strong> ${esc(it.proFeedback)}</div>` : ''}
                    </div>
                    <div style="display:flex;gap:8px;flex-wrap:wrap">
                        <button type="button" class="button" style="flex:1" data-ewbc-manage="${esc(it.req.id)}">Manage Collaboration →</button>
                    </div>
                </article>`;
        }).join('');

        grid.querySelectorAll('[data-ewbc-manage]').forEach(btn => {
            btn.onclick = () => {
                const item = state.items.find(x => String(x.req.id) === String(btn.dataset.ewbcManage));
                if (!item) return;
                if (window.EWProjectWorkspace) {
                    window.EWProjectWorkspace.open(item.req, item.talent, item.campaign);
                }
            };
        });
    }

    function syncBadges() {
        const totalNonCancelled = state.items.filter(i => i.status !== 'CANCELLED').length;
        const completedCount = state.items.filter(i => i.status === 'COMPLETED').length;
        window.__ewCollabCount = totalNonCancelled;
        window.__ewPastCollabCount = completedCount;

        const sideCollab = document.getElementById('sidebarCollabsCount');
        if (sideCollab) { sideCollab.textContent = String(totalNonCancelled); sideCollab.hidden = false; }

        const topCollabBadge = document.querySelector('#workspaceSubTabs [data-page="collaborations"] .subtab-badge');
        if (topCollabBadge) topCollabBadge.textContent = String(totalNonCancelled);

        const sidePast = document.getElementById('sidebarPastCollabCount');
        if (sidePast) { sidePast.textContent = String(completedCount); sidePast.hidden = false; }

        const topPastBadge = document.querySelector('#workspaceSubTabs [data-page="past-collaborators"] .subtab-badge');
        if (topPastBadge) topPastBadge.textContent = String(completedCount);
    }

    async function load() {
        ensureShell();
        const grid = document.getElementById('ewbc-grid');
        if (grid) grid.innerHTML = '<div class="empty" style="grid-column:1 / -1">Loading collaborations…</div>';
        try {
            const [reqs, talents, campaigns] = await Promise.all([
                api('/requests'),
                api('/talents').catch(() => []),
                api('/campaigns').catch(() => [])
            ]);
            const tMap = new Map((Array.isArray(talents) ? talents : []).map(t => [String(t.id), t]));
            const cMap = new Map((Array.isArray(campaigns) ? campaigns : []).map(c => [String(c.id), c]));

            const collabStatuses = new Set(['ACCEPTED', 'HIRED_IN_ESCROW', 'COMPLETED', 'IN_PROGRESS', 'DELIVERED', 'PAID', 'CANCELLED']);
            state.items = (Array.isArray(reqs) ? reqs : [])
                .filter(r => collabStatuses.has(String(r.status || '').toUpperCase()))
                .sort((a, b) => {
                    const ta = new Date(a.respondedAt || a.updatedAt || a.sentAt || 0).getTime() || 0;
                    const tb = new Date(b.respondedAt || b.updatedAt || b.sentAt || 0).getTime() || 0;
                    if (tb !== ta) return tb - ta;
                    return Number(b.id || 0) - Number(a.id || 0);
                })
                .map(r => {
                    const wf = parseSafe(r.workflowStateJson);
                    const catDetails = parseSafe(r.categoryDetailsJson);
                    const t = tMap.get(String(r.talentId)) || null;
                    const c = r.campaignId != null ? (cMap.get(String(r.campaignId)) || null) : null;
                    const isBarter = String(r.paymentStructure || '').toUpperCase() === 'PRODUCT_BARTER';
                    const agreedBudget = isBarter ? 0 : (Number(r.negotiatedPrice || 0) > 0 ? Number(r.negotiatedPrice) : Number(r.budget || c?.budgetPerTalent || 0));
                    const start = c?.startDate || catDetails.launchDate || catDetails.workShootDate || (r.respondedAt || r.sentAt || '').slice(0, 10);
                    const end = c?.endDate || catDetails.approvalDeadline || catDetails.reviewDeadline || '';
                    const proFeedback = wf.acceptanceNote || wf.professionalFeedback || wf.creatorNote || r.negotiationNote || '';
                    return {
                        req: r,
                        talent: t,
                        campaign: c,
                        name: t?.fullName || ('Creator #' + r.talentId),
                        avatar: t?.photoUrl || t?.avatarUrl || '',
                        profession: [t?.category, t?.city].filter(Boolean).join(' · ') || 'Professional',
                        projectName: r.campaignTitle || c?.title || 'Brand Collaboration',
                        category: (r.collaborationCategory || 'Collaboration').replaceAll('_', ' '),
                        isBarter,
                        agreedBudget,
                        proFeedback: String(proFeedback || '').trim(),
                        datesLabel: end ? `${start || 'TBD'} → ${end}` : (start || 'Flexible'),
                        progress: getDeliverableProgress(r, wf, catDetails),
                        status: classifyCollabStatus(r, wf)
                    };
                });

            syncBadges();
            renderGrid();
        } catch (err) {
            if (grid) grid.innerHTML = `<div class="empty" style="grid-column:1 / -1;color:#b91c1c">${esc(err.message)}</div>`;
        }
    }

    async function focus(invId) {
        await load();
        const item = state.items.find(x => String(x.req.id) === String(invId));
        if (item && window.EWProjectWorkspace) {
            window.EWProjectWorkspace.open(item.req, item.talent, item.campaign);
        }
    }

    window.EWBrandCollaborations = { load, focus };
})();
