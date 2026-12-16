(() => {
    'use strict';

    const $ = (sel, root = document) => root.querySelector(sel);
    const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));
    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
    const money = (v) => '₹' + Number(v || 0).toLocaleString('en-IN', { maximumFractionDigits: 0 });
    const fmtDate = (raw) => {
        if (!raw) return 'TBD';
        const d = new Date(String(raw).replace(' ', 'T'));
        return Number.isNaN(d.getTime()) ? String(raw).slice(0, 10) : d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
    };

    async function api(url, opts = {}) {
        const jwt = sessionStorage.getItem('ew_brand_jwt') || sessionStorage.getItem('ew_jwt') || '';
        const headers = Object.assign(
            { 'Content-Type': 'application/json' },
            jwt ? { Authorization: 'Bearer ' + jwt } : {},
            opts.headers || {}
        );
        const res = await fetch(url, Object.assign({ credentials: 'same-origin' }, opts, { headers }));
        const text = await res.text();
        let data = null;
        try { data = text ? JSON.parse(text) : null; } catch (_) { data = text; }
        if (!res.ok) throw new Error((data && (data.message || data.error)) || `Request failed (${res.status})`);
        return data;
    }

    const state = {
        brandId: 1,
        brandName: 'Your Brand',
        brandLogo: '',
        currentPage: 'direct-hire',
        activeTab: 'ALL', // ALL | ACTIVE | APPLICATIONS | SHORTLISTED | SELECTED | COMPLETED
        search: '',
        category: 'ALL',
        location: 'ALL',
        budgetRange: 'ALL',
        campaignType: 'ALL',
        deadlineWindow: 'ALL',
        appCampaignFilter: 'ALL',
        campaigns: [],
        applications: [],
        submissions: [],
        payouts: [],
        modalStep: 1,
        editingId: null
    };

    function ensureStyles() {
        if (document.getElementById('bcm-styles')) return;
        const st = document.createElement('style');
        st.id = 'bcm-styles';
        st.textContent = `
            .bcm-shell{--lav-bg:#f6f3ff;--lav-soft:#ede9fe;--lav-bd:#ddd6fe;--purp:#7c3aed;--purp-dark:#5b21b6;--ink:#1e1b4b;--muted:#64748b;display:grid;gap:18px;color:var(--ink)}
            .bcm-hero{background:linear-gradient(135deg,#ffffff 0%,var(--lav-bg) 100%);border:1px solid var(--lav-bd);border-radius:18px;padding:22px 24px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:14px;box-shadow:0 6px 22px rgba(124,58,237,0.08)}
            .bcm-hero h1{margin:0;font-size:26px;font-weight:800;color:var(--ink);letter-spacing:-0.02em}
            .bcm-hero p{margin:4px 0 0;font-size:13.5px;color:var(--muted)}
            .bcm-btn-primary{background:linear-gradient(135deg,#7c3aed,#5b21b6);color:#fff;border:none;border-radius:11px;min-height:40px;padding:0 18px;font-size:13px;font-weight:700;cursor:pointer;display:inline-flex;align-items:center;gap:7px;box-shadow:0 6px 16px rgba(109,40,217,0.24);transition:transform .14s ease,box-shadow .14s ease}
            .bcm-btn-primary:hover{transform:translateY(-1px);box-shadow:0 8px 20px rgba(109,40,217,0.32)}
            .bcm-btn-sec{background:#fff;color:var(--purp-dark);border:1px solid var(--lav-bd);border-radius:10px;min-height:36px;padding:0 13px;font-size:12.5px;font-weight:700;cursor:pointer;display:inline-flex;align-items:center;justify-content:center;gap:6px;transition:background .14s ease,border-color .14s ease}
            .bcm-btn-sec:hover{background:var(--lav-bg);border-color:#c4b5fd}
            .bcm-tabs{display:flex;gap:8px;flex-wrap:wrap;background:#fff;border:1px solid var(--lav-bd);border-radius:14px;padding:8px}
            .bcm-tab{border:1px solid transparent;background:transparent;color:var(--muted);padding:8px 14px;border-radius:10px;font-size:13px;font-weight:700;cursor:pointer;display:inline-flex;align-items:center;gap:7px;transition:all .15s ease}
            .bcm-tab:hover{background:var(--lav-bg);color:var(--purp-dark)}
            .bcm-tab.active{background:var(--purp);color:#fff;box-shadow:0 4px 12px rgba(124,58,237,0.25)}
            .bcm-tab-cnt{background:rgba(124,58,237,0.12);color:var(--purp-dark);padding:2px 7px;border-radius:999px;font-size:11px;font-weight:800}
            .bcm-tab.active .bcm-tab-cnt{background:rgba(255,255,255,0.24);color:#fff}
            .bcm-filters{background:#fff;border:1px solid var(--lav-bd);border-radius:14px;padding:14px;display:grid;grid-template-columns:1.6fr repeat(5,1fr) auto;gap:10px;align-items:center}
            .bcm-filters input,.bcm-filters select{width:100%;box-sizing:border-box;height:38px;padding:0 11px;border-radius:9px;border:1px solid #e2e8f0;background:#faf8ff;color:var(--ink);font-size:12.5px;font-family:inherit}
            .bcm-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(340px,1fr));gap:16px;align-items:stretch}
            .bcm-card{background:#fff;border:1px solid var(--lav-bd);border-radius:16px;padding:18px 20px;display:flex;flex-direction:column;gap:12px;box-shadow:0 4px 16px rgba(30,27,75,0.04);transition:transform .16s ease,box-shadow .16s ease,border-color .16s ease}
            .bcm-card:hover{transform:translateY(-2px);border-color:#c4b5fd;box-shadow:0 10px 26px rgba(109,40,217,0.10)}
            .bcm-card-head{display:flex;justify-content:space-between;align-items:flex-start;gap:10px}
            .bcm-brand-row{display:flex;align-items:center;gap:10px;min-width:0}
            .bcm-logo{width:40px;height:40px;border-radius:11px;background:var(--lav-soft);color:var(--purp-dark);font-weight:800;font-size:14px;display:grid;place-items:center;overflow:hidden;flex-shrink:0;border:1px solid var(--lav-bd)}
            .bcm-logo img{width:100%;height:100%;object-fit:cover}
            .bcm-badge{display:inline-flex;align-items:center;height:24px;padding:0 10px;border-radius:999px;font-size:11px;font-weight:800;white-space:nowrap}
            .bcm-badge-open{background:#dcfce7;color:#166534}
            .bcm-badge-paused{background:#fef3c7;color:#92400e}
            .bcm-badge-closed{background:#f1f5f9;color:#475569}
            .bcm-badge-completed{background:var(--lav-soft);color:var(--purp-dark)}
            .bcm-badge-type{background:#f3e8ff;color:#6b21a8;border:1px solid #e9d5ff}
            .bcm-meta-grid{display:grid;grid-template-columns:1fr 1fr;gap:8px 12px;padding:11px 12px;border-radius:12px;background:#faf8ff;border:1px solid #ede9fe;font-size:12.5px;color:#334155}
            .bcm-actions{margin-top:auto;padding-top:12px;border-top:1px solid #f1f5f9;display:flex;flex-wrap:wrap;gap:7px;align-items:center}
            .bcm-actions .bcm-btn-sec{min-height:33px;padding:0 11px;font-size:12px}
            .bcm-modal-bg{position:fixed;inset:0;background:rgba(15,10,36,0.62);backdrop-filter:blur(5px);z-index:9997;display:flex;align-items:center;justify-content:center;padding:18px}
            .bcm-modal-bg[hidden]{display:none}
            .bcm-modal{background:#fff;border:1px solid var(--lav-bd);border-radius:18px;width:min(760px,100%);max-height:90vh;overflow-y:auto;padding:24px;color:var(--ink);box-shadow:0 28px 70px rgba(30,27,75,0.28)}
            .bcm-stepper{display:grid;grid-template-columns:repeat(4,1fr);gap:8px;margin:14px 0 18px}
            .bcm-step-pill{padding:8px 10px;border-radius:10px;font-size:12px;font-weight:700;text-align:center;background:#f8fafc;color:var(--muted);border:1px solid #e2e8f0}
            .bcm-step-pill.active{background:var(--lav-soft);color:var(--purp-dark);border-color:#c4b5fd}
            .bcm-step-pill.done{background:#dcfce7;color:#166534;border-color:#bbf7d0}
            .bcm-form-grid{display:grid;grid-template-columns:1fr 1fr;gap:12px}
            .bcm-form-grid .full{grid-column:1/-1}
            .bcm-field{display:flex;flex-direction:column;gap:5px;font-size:12.5px;font-weight:700;color:#334155}
            .bcm-field input,.bcm-field select,.bcm-field textarea{padding:9px 11px;border-radius:9px;border:1px solid #cbd5e1;background:#faf8ff;color:var(--ink);font-size:13px;font-family:inherit}
            .bcm-empty{background:#fff;border:1px dashed var(--lav-bd);border-radius:16px;padding:34px;text-align:center;color:var(--muted)}
            @media(max-width:1100px){.bcm-filters{grid-template-columns:1fr 1fr 1fr}}
            @media(max-width:680px){.bcm-filters,.bcm-form-grid,.bcm-stepper,.bcm-meta-grid{grid-template-columns:1fr}}
        `;
        document.head.appendChild(st);
    }

    function normalizeType(raw) {
        const s = String(raw || '').toUpperCase();
        if (s.includes('ON_LOCATION') || s.includes('OFFLINE') || s.includes('SITE') || s.includes('LIVE_EVENT')) return 'Offline Shoot';
        if (s.includes('HYBRID')) return 'Hybrid';
        return 'Online Promotion';
    }

    function statusBadgeHtml(stRaw) {
        const st = String(stRaw || 'OPEN').toUpperCase();
        const cls = (st === 'OPEN' || st === 'PUBLISHED' || st === 'ACTIVE') ? 'bcm-badge-open'
            : (st === 'PAUSED' ? 'bcm-badge-paused' : (st === 'COMPLETED' ? 'bcm-badge-completed' : 'bcm-badge-closed'));
        const lbl = st === 'PUBLISHED' ? 'OPEN' : st;
        return `<span class="bcm-badge ${cls}">${esc(lbl)}</span>`;
    }

    let activeRoot = null;

    function getActiveRoot(targetPage) {
        if (targetPage === 'direct-hire') {
            return document.getElementById('dh-brand-campaigns-marketplace-root');
        }
        const page = document.getElementById('page-campaigns');
        if (!page) return null;
        if (!page.querySelector('#brand-campaigns-marketplace-root')) {
            page.innerHTML = `<div id="brand-campaigns-marketplace-root"></div>`;
        }
        return page.querySelector('#brand-campaigns-marketplace-root');
    }

    function renderShell(targetPage = 'direct-hire') {
        ensureStyles();
        const root = getActiveRoot(targetPage);
        if (!root) return null;
        activeRoot = root;
        if (root.dataset.bcmInit === '1') return root;
        root.dataset.bcmInit = '1';
        root.className = 'bcm-shell';
        root.innerHTML = `
            <div class="bcm-hero">
                <div>
                    <div style="font-size:11px;font-weight:800;letter-spacing:.14em;color:#7c3aed;text-transform:uppercase;margin-bottom:4px;">CAMPAIGN MARKETPLACE</div>
                    <h1>Brand Campaigns</h1>
                    <p>Post campaign opportunities and find the best creators and talent.</p>
                </div>
                <div style="display:flex;gap:10px;align-items:center;flex-wrap:wrap;">
                    <button type="button" id="bcm-refresh-btn" class="bcm-btn-sec">↻ Refresh</button>
                    <button type="button" id="bcm-create-btn" class="bcm-btn-primary">+ Create Campaign</button>
                </div>
            </div>

            <div id="bcm-tabs" class="bcm-tabs"></div>

            <div id="bcm-filters-bar" class="bcm-filters">
                <input id="bcm-search" type="search" placeholder="Search by campaign name...">
                <select id="bcm-cat">
                    <option value="ALL">All Categories</option>
                    <option value="SKINCARE">Skincare</option>
                    <option value="TECH">Tech</option>
                    <option value="FASHION">Fashion</option>
                    <option value="FOOD_BEV">Food &amp; Beverage</option>
                    <option value="FITNESS">Fitness</option>
                    <option value="LIFESTYLE">Lifestyle</option>
                    <option value="Advertisement">Advertisement</option>
                    <option value="Product launch">Product launch</option>
                </select>
                <select id="bcm-loc"><option value="ALL">All Locations</option></select>
                <select id="bcm-budget">
                    <option value="ALL">All Budgets (₹)</option>
                    <option value="UNDER_15K">Under ₹15,000</option>
                    <option value="15K_35K">₹15,000 – ₹35,000</option>
                    <option value="ABOVE_35K">₹35,000+</option>
                </select>
                <select id="bcm-type">
                    <option value="ALL">All Campaign Types</option>
                    <option value="Online Promotion">Online Promotion</option>
                    <option value="Offline Shoot">Offline Shoot</option>
                    <option value="Hybrid">Hybrid</option>
                </select>
                <select id="bcm-deadline">
                    <option value="ALL">Any Deadline</option>
                    <option value="7">Next 7 Days</option>
                    <option value="15">Next 15 Days</option>
                    <option value="30">Next 30 Days</option>
                </select>
                <button type="button" id="bcm-clear-filters" class="bcm-btn-sec">Clear Filters</button>
            </div>

            <div id="bcm-body"></div>

            <div id="bcm-modal-bg" class="bcm-modal-bg" hidden>
                <div class="bcm-modal">
                    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
                        <h2 id="bcm-modal-title" style="margin:0;font-size:20px;">Campaign</h2>
                        <button type="button" id="bcm-modal-close" class="bcm-btn-sec">✕</button>
                    </div>
                    <div id="bcm-modal-body"></div>
                </div>
            </div>
        `;

        $('#bcm-refresh-btn', root).onclick = loadAll;
        $('#bcm-create-btn', root).onclick = () => openCampaignWizard(null);
        $('#bcm-modal-close', root).onclick = () => { $('#bcm-modal-bg', root).hidden = true; };
        $('#bcm-clear-filters', root).onclick = () => {
            state.search = '';
            state.category = 'ALL';
            state.location = 'ALL';
            state.budgetRange = 'ALL';
            state.campaignType = 'ALL';
            state.deadlineWindow = 'ALL';
            state.appCampaignFilter = 'ALL';
            $('#bcm-search', root).value = '';
            $('#bcm-cat', root).value = 'ALL';
            $('#bcm-loc', root).value = 'ALL';
            $('#bcm-budget', root).value = 'ALL';
            $('#bcm-type', root).value = 'ALL';
            $('#bcm-deadline', root).value = 'ALL';
            renderView();
        };

        $('#bcm-search', root).oninput = (e) => { state.search = e.target.value; renderView(); };
        $('#bcm-cat', root).onchange = (e) => { state.category = e.target.value; renderView(); };
        $('#bcm-loc', root).onchange = (e) => { state.location = e.target.value; renderView(); };
        $('#bcm-budget', root).onchange = (e) => { state.budgetRange = e.target.value; renderView(); };
        $('#bcm-type', root).onchange = (e) => { state.campaignType = e.target.value; renderView(); };
        $('#bcm-deadline', root).onchange = (e) => { state.deadlineWindow = e.target.value; renderView(); };
    }

    function mergeCampaigns(brandCamps, creatorCamps) {
        const byKey = new Map();
        const appCounts = new Map();
        state.applications.forEach((a) => {
            appCounts.set(String(a.campaignId), (appCounts.get(String(a.campaignId)) || 0) + 1);
        });

        (Array.isArray(creatorCamps) ? creatorCamps : []).forEach((c) => {
            const k = 'cc-' + c.id;
            byKey.set(k, {
                id: c.id,
                source: 'creator_campaign',
                title: c.title,
                brandName: c.brandName || state.brandName,
                description: c.description || '',
                category: c.category || 'LIFESTYLE',
                campaignTypeLabel: normalizeType(c.executionMode),
                executionMode: c.executionMode || 'CREATOR_SENDS_VIDEO',
                requiredTalentType: 'Creator / Influencer',
                creatorsNeeded: 1,
                location: c.locationCity || 'Remote',
                shootDate: c.deadline ? String(c.deadline).slice(0, 10) : '',
                reportingTime: '10:00 AM',
                budgetMin: Number(c.budgetAmount || 0),
                budgetMax: Number(c.budgetAmount || 0),
                deadline: c.deadline || '',
                applicationsCount: appCounts.get(String(c.id)) || 0,
                status: String(c.status || 'OPEN').toUpperCase(),
                deliverables: Array.isArray(c.deliverables) ? c.deliverables.join(', ') : '',
                raw: c
            });
        });

        (Array.isArray(brandCamps) ? brandCamps : []).forEach((c) => {
            const k = 'bc-' + c.id;
            byKey.set(k, {
                id: c.id,
                source: 'brand_campaign',
                title: c.title,
                brandName: state.brandName,
                description: c.brief || c.description || '',
                category: c.shootType || 'Campaign',
                campaignTypeLabel: normalizeType(c.executionMode || c.shootType),
                executionMode: c.executionMode || 'Creator Sends Video (Remote / UGC)',
                requiredTalentType: c.professionalTypes || 'All Professionals',
                creatorsNeeded: Number(c.creatorsNeeded || 1),
                location: c.shootCity || c.location || 'Remote',
                shootDate: c.startDate || '',
                reportingTime: c.reportingTime || '10:00 AM',
                budgetMin: Number(c.budgetMin || c.budgetPerTalent || 0),
                budgetMax: Number(c.budgetMax || c.budgetPerTalent || 0),
                deadline: c.endDate || c.startDate || '',
                applicationsCount: Number(c.applicationsCount || 0),
                status: String(c.status || 'OPEN').toUpperCase(),
                deliverables: c.deliverables || '',
                raw: c
            });
        });

        return Array.from(byKey.values());
    }

    function renderTabs() {
        const tabsEl = $('#bcm-tabs', activeRoot || document);
        if (!tabsEl) return;
        const activeCount = state.campaigns.filter((c) => ['OPEN', 'PUBLISHED', 'ACTIVE', 'IN_PROGRESS'].includes(c.status)).length;
        const completedCount = state.campaigns.filter((c) => c.status === 'COMPLETED').length;
        const appTotal = state.applications.length;
        const shortCount = state.applications.filter((a) => String(a.status).toUpperCase() === 'SHORTLISTED').length;
        const selCount = state.applications.filter((a) => ['ACCEPTED', 'SELECTED'].includes(String(a.status).toUpperCase())).length;

        const defs = [
            ['ALL', 'All Campaigns', state.campaigns.length],
            ['ACTIVE', 'Active', activeCount],
            ['APPLICATIONS', 'Applications', appTotal],
            ['SHORTLISTED', 'Shortlisted', shortCount],
            ['SELECTED', 'Selected', selCount],
            ['COMPLETED', 'Completed', completedCount]
        ];
        tabsEl.innerHTML = defs.map(([key, lbl, cnt]) => `
            <button type="button" class="bcm-tab ${state.activeTab === key ? 'active' : ''}" data-bcm-tab="${key}">
                <span>${esc(lbl)}</span>
                <span class="bcm-tab-cnt">${cnt}</span>
            </button>
        `).join('');
        $$('[data-bcm-tab]', tabsEl).forEach((b) => {
            b.onclick = () => {
                state.activeTab = b.dataset.bcmTab;
                if (state.activeTab !== 'APPLICATIONS') state.appCampaignFilter = 'ALL';
                renderTabs();
                renderView();
            };
        });
    }

    function renderLocationOptions() {
        const sel = $('#bcm-loc', activeRoot || document);
        if (!sel) return;
        const locs = Array.from(new Set(state.campaigns.map((c) => c.location).filter(Boolean))).sort();
        const cur = state.location;
        sel.innerHTML = `<option value="ALL">All Locations</option>` + locs.map((l) => `<option value="${esc(l)}">${esc(l)}</option>`).join('');
        sel.value = locs.includes(cur) ? cur : 'ALL';
    }

    function filterCampaigns() {
        const now = Date.now();
        return state.campaigns.filter((c) => {
            if (state.activeTab === 'ACTIVE' && !['OPEN', 'PUBLISHED', 'ACTIVE', 'IN_PROGRESS'].includes(c.status)) return false;
            if (state.activeTab === 'COMPLETED' && c.status !== 'COMPLETED') return false;
            if (state.search && !c.title.toLowerCase().includes(state.search.trim().toLowerCase())) return false;
            if (state.category !== 'ALL' && String(c.category).toUpperCase() !== String(state.category).toUpperCase()) return false;
            if (state.location !== 'ALL' && c.location !== state.location) return false;
            if (state.campaignType !== 'ALL' && c.campaignTypeLabel !== state.campaignType) return false;
            if (state.budgetRange === 'UNDER_15K' && c.budgetMax >= 15000) return false;
            if (state.budgetRange === '15K_35K' && (c.budgetMax < 15000 || c.budgetMin > 35000)) return false;
            if (state.budgetRange === 'ABOVE_35K' && c.budgetMax < 35000) return false;
            if (state.deadlineWindow !== 'ALL' && c.deadline) {
                const days = Number(state.deadlineWindow);
                const dMs = new Date(String(c.deadline).replace(' ', 'T')).getTime();
                if (!Number.isNaN(dMs) && dMs > now + days * 86400000) return false;
            }
            return true;
        });
    }

    function renderView() {
        const body = $('#bcm-body', activeRoot || document);
        const filterBar = $('#bcm-filters-bar', activeRoot || document);
        if (!body) return;

        const isAppTab = ['APPLICATIONS', 'SHORTLISTED', 'SELECTED'].includes(state.activeTab);
        if (filterBar) filterBar.style.display = isAppTab ? 'none' : 'grid';

        if (isAppTab) {
            renderApplicationsView(body);
            return;
        }

        const list = filterCampaigns();
        if (!list.length) {
            body.innerHTML = `<div class="bcm-empty">No campaigns match the current tab or filters. Click <strong>+ Create Campaign</strong> to launch one.</div>`;
            return;
        }

        const initials = (state.brandName || 'B').split(/\s+/).filter(Boolean).slice(0, 2).map((w) => w[0].toUpperCase()).join('');
        body.innerHTML = `<div class="bcm-grid">${list.map((c) => {
            const isOffline = c.campaignTypeLabel === 'Offline Shoot' || c.campaignTypeLabel === 'Hybrid';
            const budgetText = (c.budgetMin === c.budgetMax)
                ? (c.budgetMax > 0 ? money(c.budgetMax) : 'Product Barter')
                : `${money(c.budgetMin)} – ${money(c.budgetMax)}`;
            const isPaused = c.status === 'PAUSED';
            const isClosed = c.status === 'CLOSED' || c.status === 'COMPLETED';
            return `
                <article class="bcm-card">
                    <div class="bcm-card-head">
                        <div class="bcm-brand-row">
                            <div class="bcm-logo">${state.brandLogo ? `<img src="${esc(state.brandLogo)}" alt="${esc(c.brandName)}">` : esc(initials)}</div>
                            <div style="min-width:0;">
                                <div style="font-size:12px;font-weight:700;color:#6d28d9;">${esc(c.brandName)}</div>
                                <h3 style="margin:2px 0 0;font-size:16px;font-weight:800;color:#1e1b4b;">${esc(c.title)}</h3>
                            </div>
                        </div>
                        ${statusBadgeHtml(c.status)}
                    </div>

                    <div style="display:flex;gap:6px;flex-wrap:wrap;">
                        <span class="bcm-badge bcm-badge-type">${esc(c.campaignTypeLabel)}</span>
                        <span class="bcm-badge" style="background:#f8fafc;color:#475569;border:1px solid #e2e8f0;">${esc(c.category)}</span>
                        <span class="bcm-badge" style="background:#f5f3ff;color:#5b21b6;">${c.applicationsCount} Applications</span>
                    </div>

                    <p style="margin:0;font-size:13px;line-height:1.5;color:#475569;">${esc(c.description.length > 130 ? c.description.slice(0, 130) + '…' : (c.description || 'Campaign collaboration brief'))}</p>

                    <div class="bcm-meta-grid">
                        <div><span style="color:#64748b;">Talent Needed:</span><br><b>${c.creatorsNeeded} ${esc(c.requiredTalentType)}</b></div>
                        <div><span style="color:#64748b;">Budget Range:</span><br><b style="color:#5b21b6;">${esc(budgetText)}</b></div>
                        ${isOffline ? `<div><span style="color:#64748b;">Shoot Location:</span><br><b>${esc(c.location)}</b></div>` : `<div><span style="color:#64748b;">Location:</span><br><b>${esc(c.location)}</b></div>`}
                        <div><span style="color:#64748b;">Shoot Date / Time:</span><br><b>${c.shootDate ? fmtDate(c.shootDate) : 'Flexible'} · ${esc(c.reportingTime)}</b></div>
                        <div style="grid-column:1/-1;"><span style="color:#64748b;">Application Deadline:</span> <b>${fmtDate(c.deadline)}</b></div>
                    </div>

                    <div class="bcm-actions">
                        <button type="button" class="bcm-btn-sec bcm-act-details" data-src="${c.source}" data-id="${c.id}">View Details</button>
                        <button type="button" class="bcm-btn-sec bcm-act-applicants" data-src="${c.source}" data-id="${c.id}">View Applicants</button>
                        <button type="button" class="bcm-btn-sec bcm-act-track" data-src="${c.source}" data-id="${c.id}">Track Campaign</button>
                        <button type="button" class="bcm-btn-sec bcm-act-edit" data-src="${c.source}" data-id="${c.id}">Edit Campaign</button>
                        ${!isClosed ? `<button type="button" class="bcm-btn-sec bcm-act-pause" data-src="${c.source}" data-id="${c.id}">${isPaused ? 'Resume' : 'Pause Campaign'}</button>` : ''}
                        ${!isClosed ? `<button type="button" class="bcm-btn-sec bcm-act-close" style="color:#be123c;" data-src="${c.source}" data-id="${c.id}">Close Campaign</button>` : ''}
                    </div>
                </article>
            `;
        }).join('')}</div>`;

        $$('.bcm-act-details', body).forEach((b) => b.onclick = () => openDetailsModal(b.dataset.src, b.dataset.id));
        $$('.bcm-act-applicants', body).forEach((b) => b.onclick = () => {
            state.appCampaignFilter = b.dataset.id;
            state.activeTab = 'APPLICATIONS';
            renderTabs();
            renderView();
        });
        $$('.bcm-act-track', body).forEach((b) => b.onclick = () => openTrackModal(b.dataset.id));
        $$('.bcm-act-edit', body).forEach((b) => b.onclick = () => {
            const c = state.campaigns.find((x) => x.source === b.dataset.src && String(x.id) === String(b.dataset.id));
            if (c) openCampaignWizard(c);
        });
        $$('.bcm-act-pause', body).forEach((b) => b.onclick = () => updateCampaignStatus(b.dataset.src, b.dataset.id, b.textContent.includes('Resume') ? 'PUBLISHED' : 'PAUSED'));
        $$('.bcm-act-close', body).forEach((b) => b.onclick = () => updateCampaignStatus(b.dataset.src, b.dataset.id, 'CLOSED'));
    }

    function renderApplicationsView(body) {
        let rows = state.applications.slice();
        if (state.activeTab === 'SHORTLISTED') rows = rows.filter((a) => String(a.status).toUpperCase() === 'SHORTLISTED');
        if (state.activeTab === 'SELECTED') rows = rows.filter((a) => ['ACCEPTED', 'SELECTED'].includes(String(a.status).toUpperCase()));
        if (state.appCampaignFilter !== 'ALL') rows = rows.filter((a) => String(a.campaignId) === String(state.appCampaignFilter));

        if (!rows.length) {
            body.innerHTML = `<div class="bcm-empty">No applications in this view yet.</div>`;
            return;
        }
        body.innerHTML = `<div style="display:grid;gap:12px;">${rows.map((a) => {
            const st = String(a.status || 'APPLIED').toUpperCase();
            return `
                <article class="bcm-card">
                    <div class="bcm-card-head">
                        <div>
                            <strong style="font-size:15.5px;">${esc(a.creatorName || ('Creator #' + a.creatorId))}</strong>
                            <div style="font-size:12.5px;color:#64748b;margin-top:2px;">Campaign: <b>${esc(a.campaign?.title || ('#' + a.campaignId))}</b> &bull; Quote: <b style="color:#5b21b6;">${money(a.totalPayable || a.proposedRate)}</b></div>
                        </div>
                        <span class="bcm-badge bcm-badge-type">${esc(st)}</span>
                    </div>
                    ${a.pitchMessage ? `<p style="margin:0;font-size:13px;color:#334155;">${esc(a.pitchMessage)}</p>` : ''}
                    <div class="bcm-actions">
                        ${st !== 'SHORTLISTED' && st !== 'ACCEPTED' ? `<button type="button" class="bcm-btn-sec bcm-app-st" data-id="${a.id}" data-st="SHORTLISTED">Shortlist</button>` : ''}
                        ${st !== 'ACCEPTED' ? `<button type="button" class="bcm-btn-sec bcm-app-neg" data-id="${a.id}">Counter-Offer</button>` : ''}
                        ${st !== 'ACCEPTED' ? `<button type="button" class="bcm-btn-primary bcm-app-st" style="min-height:33px;padding:0 13px;font-size:12px;" data-id="${a.id}" data-st="ACCEPTED">Select &amp; Accept</button>` : ''}
                        ${st !== 'REJECTED' && st !== 'ACCEPTED' ? `<button type="button" class="bcm-btn-sec bcm-app-st" style="color:#be123c;" data-id="${a.id}" data-st="REJECTED">Reject</button>` : ''}
                    </div>
                </article>
            `;
        }).join('')}</div>`;

        $$('.bcm-app-st', body).forEach((b) => b.onclick = async () => {
            await api(`/api/brand/applications/${b.dataset.id}/status`, { method: 'PATCH', body: JSON.stringify({ status: b.dataset.st }) });
            await loadAll();
        });
        $$('.bcm-app-neg', body).forEach((b) => b.onclick = async () => {
            const amt = prompt('Enter counter-offer amount (INR):', '25000');
            if (!amt) return;
            const note = prompt('Optional note for creator:', 'Can we lock at this rate?') || '';
            await api(`/api/brand/applications/${b.dataset.id}/status`, {
                method: 'PATCH',
                body: JSON.stringify({ status: 'NEGOTIATING', counterOfferAmount: Number(amt), brandFeedbackNote: note })
            });
            await loadAll();
        });
    }

    function openDetailsModal(src, id) {
        const ctx = activeRoot || document;
        const c = state.campaigns.find((x) => x.source === src && String(x.id) === String(id));
        if (!c) return;
        $('#bcm-modal-title', ctx).textContent = c.title;
        $('#bcm-modal-body', ctx).innerHTML = `
            <div style="display:grid;gap:10px;font-size:13.5px;">
                <div><strong>Brand:</strong> ${esc(c.brandName)} &bull; <strong>Type:</strong> ${esc(c.campaignTypeLabel)} &bull; <strong>Status:</strong> ${esc(c.status)}</div>
                <div><strong>Description:</strong><p style="margin:4px 0 0;color:#475569;">${esc(c.description || '—')}</p></div>
                <div><strong>Talent Required:</strong> ${c.creatorsNeeded} ${esc(c.requiredTalentType)}</div>
                <div><strong>Location:</strong> ${esc(c.location)} &bull; <strong>Shoot Date:</strong> ${fmtDate(c.shootDate)} (${esc(c.reportingTime)})</div>
                <div><strong>Budget Range:</strong> ${money(c.budgetMin)} – ${money(c.budgetMax)}</div>
                <div><strong>Deliverables:</strong> ${esc(c.deliverables || '—')}</div>
            </div>
        `;
        $('#bcm-modal-bg', ctx).hidden = false;
    }

    function openTrackModal(campId) {
        const ctx = activeRoot || document;
        const subs = state.submissions.filter((s) => String(s.campaignId) === String(campId));
        $('#bcm-modal-title', ctx).textContent = 'Track Campaign Submissions';
        $('#bcm-modal-body', ctx).innerHTML = subs.length ? `<div style="display:grid;gap:12px;">${subs.map((s) => `
            <div style="padding:12px;border-radius:12px;border:1px solid #ddd6fe;background:#faf8ff;">
                <div style="display:flex;justify-content:space-between;align-items:center;">
                    <strong>Submission #${s.id}</strong>
                    <span class="bcm-badge bcm-badge-type">${esc(s.reviewStatus)}</span>
                </div>
                <div style="margin-top:6px;font-size:13px;">Draft: <a href="${esc(s.draftMediaUrl)}" target="_blank" rel="noopener">${esc(s.draftMediaUrl)} ↗</a></div>
                ${s.captionText ? `<div style="font-size:12.5px;color:#475569;margin-top:4px;">${esc(s.captionText)}</div>` : ''}
                ${s.livePostUrl ? `<div style="font-size:12.5px;margin-top:4px;color:#166534;">Live Post: <a href="${esc(s.livePostUrl)}" target="_blank" rel="noopener">${esc(s.livePostUrl)} ↗</a></div>` : ''}
                ${s.reviewStatus !== 'APPROVED' ? `
                    <div style="display:flex;gap:8px;margin-top:10px;">
                        <button type="button" class="bcm-btn-primary bcm-sub-rev" style="min-height:32px;padding:0 12px;font-size:12px;" data-id="${s.id}" data-st="APPROVED">✓ Approve</button>
                        <button type="button" class="bcm-btn-sec bcm-sub-rev" data-id="${s.id}" data-st="CHANGES_REQUESTED">✎ Request Changes</button>
                    </div>
                ` : ''}
            </div>
        `).join('')}</div>` : '<div class="bcm-empty">No draft submissions uploaded for this campaign yet.</div>';
        $$('.bcm-sub-rev', $('#bcm-modal-body', ctx)).forEach((b) => b.onclick = async () => {
            const notes = b.dataset.st === 'CHANGES_REQUESTED' ? (prompt('Revision notes:', 'Please refine the intro hook.') || '') : '';
            await api(`/api/brand/submissions/${b.dataset.id}/review`, {
                method: 'PATCH',
                body: JSON.stringify({ reviewStatus: b.dataset.st, revisionNotes: notes })
            });
            $('#bcm-modal-bg', ctx).hidden = true;
            await loadAll();
        });
        $('#bcm-modal-bg', ctx).hidden = false;
    }

    async function updateCampaignStatus(src, id, status) {
        if (src === 'brand_campaign') {
            const c = state.campaigns.find((x) => x.source === src && String(x.id) === String(id))?.raw || {};
            await api(`/api/v1/brand/${state.brandId}/campaigns/${id}`, {
                method: 'PUT',
                body: JSON.stringify(Object.assign({}, c, { status }))
            });
        }
        await loadAll();
    }

    function openCampaignWizard(existing) {
        const ctx = activeRoot || document;
        state.editingId = existing ? existing.id : null;
        state.modalStep = 1;
        const r = existing?.raw || {};
        $('#bcm-modal-title', ctx).textContent = existing ? `Edit Campaign — ${existing.title}` : 'Create Brand Campaign';
        $('#bcm-modal-body', ctx).innerHTML = `
            <div class="bcm-stepper">
                <div class="bcm-step-pill active" data-sp="1">1. Basic Info</div>
                <div class="bcm-step-pill" data-sp="2">2. Talent</div>
                <div class="bcm-step-pill" data-sp="3">3. Shoot Details</div>
                <div class="bcm-step-pill" data-sp="4">4. Budget &amp; Deliverables</div>
            </div>
            <form id="bcm-wizard-form">
                <div data-step="1" class="bcm-form-grid">
                    <label class="bcm-field full">Campaign Title *<input name="title" required value="${esc(existing?.title || '')}" placeholder="e.g. Monsoon Glow Creator Campaign"></label>
                    <label class="bcm-field">Brand Name<input name="brandName" value="${esc(existing?.brandName || state.brandName)}"></label>
                    <label class="bcm-field">Campaign Category<select name="shootType"><option>Advertisement</option><option>Product launch</option><option>Photo shoot</option><option>Video campaign</option><option>UGC collaboration</option><option>SKINCARE</option><option>TECH</option><option>FASHION</option></select></label>
                    <label class="bcm-field full">Campaign Type<select name="executionMode"><option value="Creator Sends Video (Remote / UGC)">Online Promotion</option><option value="Creator Comes to Location (On-Site Shoot)">Offline Shoot</option><option value="Hybrid (On-Site Shoot + Remote Video Delivery)">Hybrid</option></select></label>
                    <label class="bcm-field full">Campaign Description *<textarea name="brief" rows="3" required placeholder="Describe campaign goals, story, and audience...">${esc(existing?.description || '')}</textarea></label>
                </div>
                <div data-step="2" class="bcm-form-grid" hidden>
                    <label class="bcm-field">Required Talent Type<select name="professionalTypes"><option>Influencer</option><option>Actor</option><option>Model</option><option>Creator</option></select></label>
                    <label class="bcm-field">Number of Creators Required<input name="creatorsNeeded" type="number" min="1" value="${esc(r.creatorsNeeded || 2)}"></label>
                    <label class="bcm-field full">Required Skills / Experience<input name="skillsRequired" value="${esc(r.skillsRequired || '')}" placeholder="e.g. On-camera confidence, skincare storytelling"></label>
                    <label class="bcm-field">Age &amp; Gender (where relevant)<input name="ageGender" value="${esc(r.ageGender || '')}" placeholder="e.g. 20-32, Any"></label>
                    <label class="bcm-field">Portfolio Requirements<input name="applicationInstructions" value="${esc(r.applicationInstructions || '')}" placeholder="e.g. 2 recent Reels + media kit"></label>
                </div>
                <div data-step="3" class="bcm-form-grid" hidden>
                    <label class="bcm-field">Shoot Location<input name="shootCity" value="${esc(existing?.location || '')}" placeholder="City or Remote"></label>
                    <label class="bcm-field">Shoot Date<input name="startDate" type="date" value="${esc(r.startDate || '')}"></label>
                    <label class="bcm-field">Reporting Time<input name="reportingTime" value="${esc(r.reportingTime || '10:00 AM')}"></label>
                    <label class="bcm-field">Expected Duration<input name="contractDuration" value="${esc(r.contractDuration || '1 Day / 2 Weeks')}"></label>
                    <label class="bcm-field">Travel Allowance<select name="travelAllowance"><option value="Included">Included</option><option value="Reimbursed">Reimbursed</option><option value="Not Applicable (Remote)">Not Applicable (Remote)</option></select></label>
                    <label class="bcm-field">Accommodation Availability<select name="accommodation"><option value="Provided for outstation">Provided for outstation</option><option value="Not Provided">Not Provided</option></select></label>
                </div>
                <div data-step="4" class="bcm-form-grid" hidden>
                    <label class="bcm-field">Minimum Budget (₹)<input name="budgetMin" type="number" min="0" value="${esc(existing?.budgetMin || 15000)}"></label>
                    <label class="bcm-field">Maximum Budget (₹)<input name="budgetPerTalent" type="number" min="0" required value="${esc(existing?.budgetMax || 25000)}"></label>
                    <label class="bcm-field full">Deliverables Required *<input name="deliverables" required value="${esc(existing?.deliverables || '1 Reel, 3 Stories')}"></label>
                    <label class="bcm-field">Payment Terms<select name="paymentTerms"><option value="50% Advance, 50% On Approval">50% Advance, 50% On Approval</option><option value="100% Escrow On Completion">100% Escrow On Completion</option><option value="Product Barter">Product Barter</option></select></label>
                    <label class="bcm-field">Content Usage<select name="contentUsage"><option value="Organic + Paid Ads (6 Months)">Organic + Paid Ads (6 Months)</option><option value="Organic Only (Perpetual)">Organic Only (Perpetual)</option><option value="12 Months Commercial Rights">12 Months Commercial Rights</option></select></label>
                    <label class="bcm-field full">Application Deadline<input name="endDate" type="date" value="${esc(r.endDate || '')}"></label>
                </div>
                <div style="display:flex;justify-content:space-between;align-items:center;margin-top:18px;padding-top:14px;border-top:1px solid #ede9fe;">
                    <button type="button" id="bcm-wiz-prev" class="bcm-btn-sec" hidden>← Back</button>
                    <div style="display:flex;gap:8px;margin-left:auto;">
                        <button type="button" id="bcm-wiz-next" class="bcm-btn-primary">Next Step →</button>
                        <button type="submit" id="bcm-wiz-submit" class="bcm-btn-primary" hidden>${existing ? 'Save Campaign' : 'Publish Campaign'}</button>
                    </div>
                </div>
            </form>
        `;

        const syncStep = () => {
            $$('[data-step]', $('#bcm-modal-body', ctx)).forEach((el) => { el.hidden = Number(el.dataset.step) !== state.modalStep; });
            $$('[data-sp]', $('#bcm-modal-body', ctx)).forEach((p) => {
                const n = Number(p.dataset.sp);
                p.classList.toggle('active', n === state.modalStep);
                p.classList.toggle('done', n < state.modalStep);
            });
            $('#bcm-wiz-prev', ctx).hidden = state.modalStep === 1;
            $('#bcm-wiz-next', ctx).hidden = state.modalStep === 4;
            $('#bcm-wiz-submit', ctx).hidden = state.modalStep !== 4;
        };
        $('#bcm-wiz-prev', ctx).onclick = () => { if (state.modalStep > 1) { state.modalStep--; syncStep(); } };
        $('#bcm-wiz-next', ctx).onclick = () => { if (state.modalStep < 4) { state.modalStep++; syncStep(); } };
        $('#bcm-wizard-form', ctx).onsubmit = async (e) => {
            e.preventDefault();
            const data = Object.fromEntries(new FormData(e.currentTarget).entries());
            data.budgetPerTalent = Number(data.budgetPerTalent || data.budgetMin || 0);
            data.budgetMin = Number(data.budgetMin || data.budgetPerTalent || 0);
            data.status = 'PUBLISHED';
            await api(state.editingId ? `/api/v1/brand/${state.brandId}/campaigns/${state.editingId}` : `/api/v1/brand/${state.brandId}/campaigns`, {
                method: state.editingId ? 'PUT' : 'POST',
                body: JSON.stringify(data)
            });
            $('#bcm-modal-bg', ctx).hidden = true;
            await loadAll();
        };
        $('#bcm-modal-bg', ctx).hidden = false;
    }

    async function loadAll(targetPage) {
        if (targetPage) state.currentPage = targetPage;
        const root = renderShell(state.currentPage || 'direct-hire');
        if (!root) return;
        state.brandId = Number(window.ewBrandPortal?.getBrandId?.() || window.brandId || 1);
        state.brandName = document.getElementById('brandLabel')?.textContent?.trim() || 'Your Brand';
        const [brandCamps, creatorWs] = await Promise.all([
            api(`/api/v1/brand/${state.brandId}/campaigns`).catch(() => []),
            api('/api/brand/creator-campaigns').catch(() => ({ campaigns: [], applications: [], submissions: [], payouts: [] }))
        ]);
        state.applications = Array.isArray(creatorWs?.applications) ? creatorWs.applications : [];
        state.submissions = Array.isArray(creatorWs?.submissions) ? creatorWs.submissions : [];
        state.payouts = Array.isArray(creatorWs?.payouts) ? creatorWs.payouts : [];
        state.campaigns = mergeCampaigns(brandCamps, creatorWs?.campaigns);
        renderTabs();
        renderLocationOptions();
        renderView();
    }

    window.EW_BRAND_CAMPAIGNS_UI = { load: loadAll };
    document.addEventListener('DOMContentLoaded', () => {
        renderShell('direct-hire');
    });
})();
