(() => {
    'use strict';

    const $ = (sel, root = document) => root.querySelector(sel);
    const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));
    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
    const money = (v) => '₹' + Number(v || 0).toLocaleString('en-IN', { maximumFractionDigits: 2 });
    const fmtDate = (raw) => {
        if (!raw) return 'TBD';
        const d = new Date(String(raw).replace(' ', 'T'));
        return Number.isNaN(d.getTime()) ? String(raw).slice(0, 10) : d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
    };

    async function api(url, opts = {}) {
        const jwt = sessionStorage.getItem('ew_pro_jwt') || sessionStorage.getItem('ew_actor_jwt') || sessionStorage.getItem('ew_jwt') || '';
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
        activeTab: 'discover', // discover | applications | active | payouts
        q: '',
        category: 'ALL',
        executionMode: 'ALL',
        compensationType: 'ALL',
        sort: 'LATEST',
        summary: { openCampaigns: 0, appliedAndInReview: 0, activeCollaborations: 0, totalEarned: 0 },
        campaigns: [],
        applications: [],
        payouts: [],
        drawerAppId: null
    };

    function showToast(msg, isErr = false) {
        const el = $('#cbc-toast');
        if (!el) return;
        el.textContent = msg;
        el.style.display = 'block';
        el.style.background = isErr ? 'rgba(220, 38, 38, 0.24)' : 'rgba(16, 185, 129, 0.22)';
        el.style.color = isErr ? '#fecaca' : '#a7f3d0';
        el.style.border = `1px solid ${isErr ? 'rgba(252, 165, 165, 0.45)' : 'rgba(110, 231, 183, 0.45)'}`;
        clearTimeout(el._t);
        el._t = setTimeout(() => { el.style.display = 'none'; }, 4000);
    }

    function ensureStyles() {
        if (document.getElementById('cbc-styles')) return;
        const st = document.createElement('style');
        st.id = 'cbc-styles';
        st.textContent = `
            .cbc-wrap{margin-bottom:22px}
            .cbc-kpis{display:grid;grid-template-columns:repeat(auto-fit,minmax(175px,1fr));gap:12px;margin-bottom:16px}
            .cbc-kpi{background:rgba(24,9,12,0.62);border:1px solid rgba(255,214,170,0.22);border-top:3px solid #dc2626;border-radius:14px;padding:14px 16px;color:#fff}
            .cbc-kpi-lbl{font-size:11px;font-weight:700;text-transform:uppercase;letter-spacing:.05em;color:#fde68a}
            .cbc-kpi-val{font-size:24px;font-weight:800;margin-top:4px}
            .cbc-tabs{display:flex;gap:8px;flex-wrap:wrap;margin-bottom:14px;padding-bottom:10px;border-bottom:1px solid rgba(255,214,170,0.20)}
            .cbc-tab{border:1px solid rgba(255,214,170,0.24);background:rgba(24,9,12,0.56);color:#f3dcd4;padding:8px 15px;border-radius:999px;font-size:13px;font-weight:700;cursor:pointer}
            .cbc-tab.active{background:linear-gradient(135deg,#dc2626,#991b1b);color:#fff;border-color:rgba(255,214,170,0.45)}
            .cbc-filters{display:grid;grid-template-columns:2fr repeat(4,1fr);gap:10px;margin-bottom:16px}
            .cbc-filters input,.cbc-filters select{padding:9px 11px;border-radius:10px;border:1px solid rgba(255,214,170,0.24);background:rgba(12,4,6,0.75);color:#fff7ed;font-size:13px}
            .cbc-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(310px,1fr));gap:16px}
            .cbc-card{background:rgba(24,9,12,0.62);border:1px solid rgba(255,214,170,0.22);border-radius:14px;overflow:hidden;display:flex;flex-direction:column;color:#f3e6e0}
            .cbc-cover{height:150px;background:linear-gradient(135deg,#4c1130,#18090c);position:relative;overflow:hidden}
            .cbc-cover img{width:100%;height:100%;object-fit:cover;display:block}
            .cbc-card-body{padding:14px 16px;display:flex;flex-direction:column;gap:8px;flex:1}
            .cbc-pill{display:inline-flex;align-items:center;padding:3px 9px;border-radius:999px;font-size:11px;font-weight:700;background:rgba(255,255,255,0.10);color:#fff7ed;border:1px solid rgba(255,214,170,0.22)}
            .cbc-modal-bg{position:fixed;inset:0;background:rgba(10,3,5,0.78);backdrop-filter:blur(6px);z-index:9997;display:flex;align-items:center;justify-content:center;padding:16px}
            .cbc-modal-bg[hidden]{display:none}
            .cbc-modal{background:#18090c;border:1px solid rgba(255,214,170,0.28);border-top:3px solid #dc2626;border-radius:16px;width:min(720px,100%);max-height:90vh;overflow-y:auto;padding:22px;color:#f3e6e0}
            .cbc-drawer{position:fixed;top:0;right:0;bottom:0;width:min(460px,100vw);background:#18090c;border-left:1px solid rgba(255,214,170,0.28);z-index:9998;display:flex;flex-direction:column;padding:20px;color:#f3e6e0;box-shadow:-20px 0 50px rgba(0,0,0,0.65)}
            .cbc-drawer[hidden]{display:none}
            .cbc-step{padding:12px;border-radius:10px;background:rgba(255,255,255,0.04);border:1px solid rgba(255,214,170,0.18);display:grid;gap:8px}
            @media(max-width:900px){.cbc-filters{grid-template-columns:1fr 1fr}}
            @media(max-width:560px){.cbc-filters{grid-template-columns:1fr}}
        `;
        document.head.appendChild(st);
    }

    function statusBadge(st) {
        const s = String(st || '').toUpperCase();
        const styles = {
            APPLIED: 'background:rgba(59,130,246,0.22);color:#bfdbfe;border-color:rgba(147,197,253,0.4);',
            SHORTLISTED: 'background:rgba(245,158,11,0.22);color:#fde68a;border-color:rgba(253,230,138,0.4);',
            NEGOTIATING: 'background:rgba(168,85,247,0.24);color:#e9d5ff;border-color:rgba(216,180,254,0.4);',
            ACCEPTED: 'background:rgba(16,185,129,0.22);color:#6ee7b7;border-color:rgba(110,231,183,0.4);',
            REJECTED: 'background:rgba(220,38,38,0.24);color:#fecaca;border-color:rgba(252,165,165,0.4);',
            PENDING_REVIEW: 'background:rgba(245,158,11,0.22);color:#fde68a;border-color:rgba(253,230,138,0.4);',
            CHANGES_REQUESTED: 'background:rgba(249,115,22,0.24);color:#fed7aa;border-color:rgba(253,186,116,0.45);',
            APPROVED: 'background:rgba(16,185,129,0.22);color:#6ee7b7;border-color:rgba(110,231,183,0.4);',
            PAID: 'background:rgba(16,185,129,0.28);color:#a7f3d0;border-color:rgba(52,211,153,0.48);',
            PROCESSING: 'background:rgba(59,130,246,0.22);color:#bfdbfe;border-color:rgba(147,197,253,0.4);',
            PENDING: 'background:rgba(245,158,11,0.22);color:#fde68a;border-color:rgba(253,230,138,0.4);'
        };
        return `<span class="cbc-pill" style="${styles[s] || ''}">${esc(s.replaceAll('_', ' '))}</span>`;
    }

    function renderShell() {
        ensureStyles();
        const root = document.getElementById('creator-brand-campaigns-root');
        if (!root || root.dataset.init === '1') return;
        root.dataset.init = '1';
        root.className = 'panel-card cbc-wrap';
        root.innerHTML = `
            <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:14px;">
                <div>
                    <h2 style="margin:0;">Creator Brand Campaigns</h2>
                    <span style="font-size:0.88rem;color:#fde68a;">Discover open brand campaigns, negotiate rates, sign agreements, submit drafts, and track payouts</span>
                </div>
                <button type="button" id="cbc-refresh-btn" class="ew-btn ew-btn-outline ew-btn-sm">↻ Refresh Campaigns</button>
            </div>
            <div id="cbc-toast" style="display:none;padding:10px 14px;border-radius:10px;margin-bottom:12px;font-size:13px;font-weight:700;"></div>
            <div id="cbc-kpis" class="cbc-kpis"></div>
            <div class="cbc-tabs">
                <button type="button" class="cbc-tab active" data-cbc-tab="discover">Discover Campaigns</button>
                <button type="button" class="cbc-tab" data-cbc-tab="applications">My Applications</button>
                <button type="button" class="cbc-tab" data-cbc-tab="active">Active Work &amp; Submissions</button>
                <button type="button" class="cbc-tab" data-cbc-tab="payouts">Completed &amp; Payouts</button>
            </div>
            <div id="cbc-tab-body"></div>

            <div id="cbc-modal-bg" class="cbc-modal-bg" hidden>
                <div class="cbc-modal">
                    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
                        <h3 id="cbc-modal-title" style="margin:0;">Campaign</h3>
                        <button type="button" id="cbc-modal-close" class="ew-btn ew-btn-outline ew-btn-sm">✕</button>
                    </div>
                    <div id="cbc-modal-body"></div>
                </div>
            </div>

            <aside id="cbc-drawer" class="cbc-drawer" hidden>
                <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;padding-bottom:10px;border-bottom:1px solid rgba(255,214,170,0.20);">
                    <h3 id="cbc-drawer-title" style="margin:0;">Negotiation &amp; Messages</h3>
                    <button type="button" id="cbc-drawer-close" class="ew-btn ew-btn-outline ew-btn-sm">✕</button>
                </div>
                <div id="cbc-drawer-msgs" style="flex:1;overflow-y:auto;display:flex;flex-direction:column;gap:10px;padding-right:4px;"></div>
                <div id="cbc-drawer-foot" style="margin-top:12px;padding-top:12px;border-top:1px solid rgba(255,214,170,0.20);display:grid;gap:8px;"></div>
            </aside>
        `;

        $('#cbc-refresh-btn').onclick = loadAll;
        $('#cbc-modal-close').onclick = () => { $('#cbc-modal-bg').hidden = true; };
        $('#cbc-drawer-close').onclick = () => { $('#cbc-drawer').hidden = true; state.drawerAppId = null; };
        $$('.cbc-tab', root).forEach((btn) => {
            btn.onclick = () => {
                state.activeTab = btn.dataset.cbcTab;
                $$('.cbc-tab', root).forEach((b) => b.classList.toggle('active', b === btn));
                renderTab();
            };
        });
    }

    function renderKpis() {
        const box = $('#cbc-kpis');
        if (!box) return;
        const s = state.summary || {};
        const cards = [
            ['Open Campaigns', s.openCampaigns || 0, '#ffffff'],
            ['Applied & In Review', s.appliedAndInReview || 0, '#fde68a'],
            ['Active Collaborations', s.activeCollaborations || 0, '#6ee7b7'],
            ['Total Earned', money(s.totalEarned || 0), '#93c5fd']
        ];
        box.innerHTML = cards.map(([lbl, val, col]) => `
            <div class="cbc-kpi">
                <div class="cbc-kpi-lbl">${esc(lbl)}</div>
                <div class="cbc-kpi-val" style="color:${col}">${esc(val)}</div>
            </div>
        `).join('');
    }

    function renderTab() {
        const body = $('#cbc-tab-body');
        if (!body) return;
        if (state.activeTab === 'discover') renderDiscoverTab(body);
        else if (state.activeTab === 'applications') renderApplicationsTab(body);
        else if (state.activeTab === 'active') renderActiveWorkTab(body);
        else if (state.activeTab === 'payouts') renderPayoutsTab(body);
    }

    function renderDiscoverTab(body) {
        body.innerHTML = `
            <div class="cbc-filters">
                <input id="cbc-q" type="search" value="${esc(state.q)}" placeholder="Search brand, title, city...">
                <select id="cbc-cat">
                    <option value="ALL">All Categories</option>
                    <option value="SKINCARE">Skincare</option>
                    <option value="TECH">Tech</option>
                    <option value="FASHION">Fashion</option>
                    <option value="FOOD_BEV">Food &amp; Beverage</option>
                    <option value="FITNESS">Fitness</option>
                    <option value="LIFESTYLE">Lifestyle</option>
                </select>
                <select id="cbc-mode">
                    <option value="ALL">All Modes</option>
                    <option value="CREATOR_SENDS_VIDEO">Creator Sends Video</option>
                    <option value="ON_LOCATION_SHOOT">On-Location Shoot</option>
                    <option value="HYBRID">Hybrid</option>
                    <option value="LIVE_EVENT">Live Event</option>
                    <option value="OTHERS">Others</option>
                </select>
                <select id="cbc-comp">
                    <option value="ALL">All Compensation</option>
                    <option value="FIXED_FEE">Fixed Fee</option>
                    <option value="BARTER">Barter</option>
                    <option value="HYBRID">Hybrid</option>
                </select>
                <select id="cbc-sort">
                    <option value="LATEST">Latest</option>
                    <option value="BUDGET_DESC">Highest Budget</option>
                    <option value="BUDGET_ASC">Lowest Budget</option>
                    <option value="DEADLINE">Soonest Deadline</option>
                </select>
            </div>
            <div id="cbc-discover-grid" class="cbc-grid"></div>
        `;
        $('#cbc-cat', body).value = state.category;
        $('#cbc-mode', body).value = state.executionMode;
        $('#cbc-comp', body).value = state.compensationType;
        $('#cbc-sort', body).value = state.sort;

        const reloadDiscover = async () => {
            state.q = $('#cbc-q', body).value;
            state.category = $('#cbc-cat', body).value;
            state.executionMode = $('#cbc-mode', body).value;
            state.compensationType = $('#cbc-comp', body).value;
            state.sort = $('#cbc-sort', body).value;
            const params = new URLSearchParams({
                q: state.q, category: state.category, executionMode: state.executionMode,
                compensationType: state.compensationType, sort: state.sort
            });
            state.campaigns = await api(`/api/creator/campaigns/discover?${params.toString()}`).catch(() => []);
            drawDiscoverCards();
        };

        $('#cbc-q', body).oninput = reloadDiscover;
        $('#cbc-cat', body).onchange = reloadDiscover;
        $('#cbc-mode', body).onchange = reloadDiscover;
        $('#cbc-comp', body).onchange = reloadDiscover;
        $('#cbc-sort', body).onchange = reloadDiscover;

        const drawDiscoverCards = () => {
            const grid = $('#cbc-discover-grid', body);
            if (!state.campaigns.length) {
                grid.innerHTML = '<div class="ew-empty" style="grid-column:1/-1;">No open campaigns match your filters.</div>';
                return;
            }
            grid.innerHTML = state.campaigns.map((c) => {
                if (window.EWCampaignCardRenderer && (c.backgroundValue || c.backgroundImageUrl || c.layoutTemplate)) {
                    const delivs = Array.isArray(c.deliverables) ? c.deliverables.join(', ') : (c.deliverables || '');
                    const actionsHtml = `<div style="display:flex;gap:8px;flex-wrap:wrap;">
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm cbc-view-brief" data-id="${c.id}" style="background:rgba(255,255,255,0.88);color:#0f172a;border:1px solid rgba(15,23,42,0.14);">View Brief</button>
                        ${c.hasApplied
                            ? '<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" disabled>✓ Applied</button>'
                            : `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm cbc-open-apply" data-id="${c.id}">Apply Now</button>`}
                    </div>`;
                    return window.EWCampaignCardRenderer.render({ ...c, deliverables: delivs, budgetPerTalent: c.budgetAmount ?? c.budgetPerTalent ?? 0 }, false, { actionsHtml });
                }
                const delivs = Array.isArray(c.deliverables) ? c.deliverables : [];
                return `
                    <article class="cbc-card">
                        <div class="cbc-cover">
                            ${c.coverImageUrl ? `<img src="${esc(c.coverImageUrl)}" alt="${esc(c.title)}" onerror="this.remove()">` : ''}
                        </div>
                        <div class="cbc-card-body">
                            <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;flex-wrap:wrap;">
                                <span class="cbc-pill" style="background:rgba(245,158,11,0.22);color:#fde68a;">${esc(c.brandName || 'Brand')}</span>
                                <span class="cbc-pill">${esc(String(c.executionMode || '').replaceAll('_', ' '))}</span>
                            </div>
                            <h3 style="margin:2px 0 0;font-size:15.5px;color:#fff;">${esc(c.title)}</h3>
                            <div style="font-size:12.5px;color:#e6cdc3;">
                                ${esc(c.category || 'Campaign')} &bull; ${esc(c.locationCity || 'Remote')} &bull; Deadline: <b>${fmtDate(c.deadline)}</b>
                            </div>
                            <div style="font-size:13.5px;font-weight:700;color:#6ee7b7;">
                                ${c.compensationType === 'BARTER' ? 'Product Barter' : money(c.budgetAmount)} ${c.isNegotiable ? '<span style="font-size:11.5px;color:#fde68a;">(Negotiable)</span>' : ''}
                            </div>
                            ${delivs.length ? `<div style="display:flex;gap:5px;flex-wrap:wrap;">${delivs.map((d) => `<span class="cbc-pill">${esc(d)}</span>`).join('')}</div>` : ''}
                            <div style="display:flex;gap:8px;margin-top:auto;padding-top:10px;">
                                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm cbc-view-brief" data-id="${c.id}">View Brief</button>
                                ${c.hasApplied
                                    ? '<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" disabled>✓ Applied</button>'
                                    : `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm cbc-open-apply" data-id="${c.id}">Apply</button>`}
                            </div>
                        </div>
                    </article>
                `;
            }).join('');

            $$('.cbc-view-brief', grid).forEach((b) => b.onclick = () => openBriefModal(b.dataset.id));
            $$('.cbc-open-apply', grid).forEach((b) => b.onclick = () => openApplyModal(b.dataset.id));
        };
        drawDiscoverCards();
    }

    async function openBriefModal(campaignId) {
        const c = await api(`/api/creator/campaigns/${campaignId}`);
        $('#cbc-modal-title').textContent = c.title || 'Campaign Brief';
        const g = c.guidelines || {};
        const delivs = Array.isArray(c.deliverables) ? c.deliverables : [];
        $('#cbc-modal-body').innerHTML = `
            <div style="display:grid;gap:10px;font-size:13.5px;">
                <div><strong>Brand:</strong> ${esc(c.brandName)} &bull; <strong>Mode:</strong> ${esc(c.executionMode)} &bull; <strong>City:</strong> ${esc(c.locationCity || 'Remote')}</div>
                <div style="padding:10px;border-radius:10px;background:rgba(255,255,255,0.05);border:1px solid rgba(255,214,170,0.18);">
                    <strong>Exact Venue Address:</strong>
                    ${c.exactVenueAddress ? `<span style="color:#6ee7b7;">${esc(c.exactVenueAddress)}</span>` : '<span style="color:#fde68a;">🔒 Unlocked after your application is ACCEPTED</span>'}
                </div>
                <div><strong>Description:</strong><p style="margin:4px 0 0;color:#f3dcd4;">${esc(c.description || '')}</p></div>
                ${delivs.length ? `<div><strong>Deliverables:</strong> ${delivs.map((d) => `<span class="cbc-pill">${esc(d)}</span>`).join(' ')}</div>` : ''}
                ${g.talkingPoints ? `<div><strong>Talking Points:</strong> ${esc(g.talkingPoints)}</div>` : ''}
                ${g.dosAndDonts ? `<div><strong>Dos &amp; Don'ts:</strong> ${esc(g.dosAndDonts)}</div>` : ''}
                ${g.hashtags ? `<div style="color:#93c5fd;"><strong>Hashtags:</strong> ${esc(g.hashtags)}</div>` : ''}
            </div>
        `;
        $('#cbc-modal-bg').hidden = false;
    }

    function openApplyModal(campaignId) {
        const c = state.campaigns.find((x) => String(x.id) === String(campaignId));
        if (!c) return;
        $('#cbc-modal-title').textContent = `Apply — ${c.title}`;
        $('#cbc-modal-body').innerHTML = `
            <form id="cbc-apply-form" style="display:grid;gap:12px;">
                <label style="display:grid;gap:4px;font-size:12.5px;font-weight:700;color:#fde68a;">Pitch Message *
                    <textarea name="pitchMessage" rows="3" required placeholder="Share why you're a great fit and your content angle..." style="padding:9px;border-radius:9px;border:1px solid rgba(255,214,170,0.24);background:#120406;color:#fff;"></textarea>
                </label>
                <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
                    <label style="display:grid;gap:4px;font-size:12.5px;font-weight:700;color:#fde68a;">Proposed Rate (₹)
                        <input id="cbc-rate-inp" name="proposedRate" type="number" min="0" step="1" value="${Number(c.budgetAmount || 0)}" ${c.isNegotiable ? '' : 'readonly'} style="padding:9px;border-radius:9px;border:1px solid rgba(255,214,170,0.24);background:#120406;color:#fff;">
                    </label>
                    <label style="display:flex;align-items:center;gap:8px;font-size:13px;font-weight:700;color:#fff;margin-top:20px;">
                        <input id="cbc-gst-chk" name="gstApplicable" type="checkbox"> Add 18% GST
                    </label>
                </div>
                <div id="cbc-gst-preview" style="font-size:13px;color:#6ee7b7;font-weight:700;">Total Payable: ${money(c.budgetAmount || 0)}</div>
                <label style="display:grid;gap:4px;font-size:12.5px;font-weight:700;color:#fde68a;">Portfolio Links (comma-separated URLs)
                    <input name="portfolioLinks" placeholder="https://instagram.com/reel/..., https://youtube.com/..." style="padding:9px;border-radius:9px;border:1px solid rgba(255,214,170,0.24);background:#120406;color:#fff;">
                </label>
                <div style="display:flex;justify-content:flex-end;gap:8px;">
                    <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">Submit Application</button>
                </div>
            </form>
        `;
        const recalc = () => {
            const rate = Number($('#cbc-rate-inp').value || 0);
            const gst = $('#cbc-gst-chk').checked ? rate * 0.18 : 0;
            $('#cbc-gst-preview').textContent = `Total Payable: ${money(rate + gst)}${gst > 0 ? ` (Base ${money(rate)} + 18% GST ${money(gst)})` : ''}`;
        };
        $('#cbc-rate-inp').oninput = recalc;
        $('#cbc-gst-chk').onchange = recalc;
        $('#cbc-apply-form').onsubmit = async (e) => {
            e.preventDefault();
            const fd = new FormData(e.currentTarget);
            const links = String(fd.get('portfolioLinks') || '').split(',').map((s) => s.trim()).filter(Boolean);
            try {
                await api(`/api/creator/campaigns/${campaignId}/apply`, {
                    method: 'POST',
                    body: JSON.stringify({
                        pitchMessage: fd.get('pitchMessage'),
                        proposedRate: Number(fd.get('proposedRate') || 0),
                        gstApplicable: $('#cbc-gst-chk').checked,
                        portfolioLinks: links
                    })
                });
                $('#cbc-modal-bg').hidden = true;
                showToast('Application submitted!');
                await loadAll();
            } catch (err) {
                showToast(err.message, true);
            }
        };
        $('#cbc-modal-bg').hidden = false;
    }

    function renderApplicationsTab(body) {
        if (!state.applications.length) {
            body.innerHTML = '<div class="ew-empty">No applications yet. Discover campaigns and apply!</div>';
            return;
        }
        body.innerHTML = `<div style="display:grid;gap:12px;">${state.applications.map((a) => {
            const c = a.campaign || {};
            return `
                <article class="cbc-card" style="padding:14px 16px;">
                    <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:10px;flex-wrap:wrap;">
                        <div>
                            <div style="display:flex;gap:6px;align-items:center;flex-wrap:wrap;margin-bottom:4px;">
                                ${statusBadge(a.status)}
                                <span class="cbc-pill">${esc(c.brandName || 'Brand')}</span>
                            </div>
                            <strong style="font-size:15px;color:#fff;">${esc(c.title || ('Campaign #' + a.campaignId))}</strong>
                            <div style="font-size:13px;color:#e6cdc3;margin-top:4px;">
                                Quote: <b>${money(a.proposedRate)}</b> ${a.gstApplicable ? `(+ 18% GST = <b>${money(a.totalPayable)}</b>)` : ''} &bull; Applied ${fmtDate(a.createdAt)}
                            </div>
                            ${a.brandFeedbackNote ? `<div style="font-size:12.5px;color:#fde68a;margin-top:4px;"><b>Brand Note:</b> ${esc(a.brandFeedbackNote)}</div>` : ''}
                        </div>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm cbc-open-drawer" data-id="${a.id}">Negotiation &amp; Messages (${(a.messages || []).length})</button>
                    </div>
                </article>
            `;
        }).join('')}</div>`;
        $$('.cbc-open-drawer', body).forEach((b) => b.onclick = () => openNegotiationDrawer(b.dataset.id));
    }

    function openNegotiationDrawer(appId) {
        const app = state.applications.find((x) => String(x.id) === String(appId));
        if (!app) return;
        state.drawerAppId = app.id;
        $('#cbc-drawer-title').textContent = `Negotiation — ${app.campaign?.title || ('App #' + app.id)}`;
        const msgs = Array.isArray(app.messages) ? app.messages : [];
        const hasPendingBrandOffer = msgs.some((m) => m.senderRole === 'BRAND' && m.offerStatus === 'PENDING' && m.counterOfferAmount != null);
        $('#cbc-drawer-msgs').innerHTML = msgs.length ? msgs.map((m) => {
            const isMe = m.senderRole === 'CREATOR';
            return `
                <div style="align-self:${isMe ? 'flex-end' : 'flex-start'};max-width:85%;padding:10px 12px;border-radius:10px;background:${isMe ? '#991b1b' : 'rgba(255,255,255,0.08)'};font-size:13px;">
                    <div style="font-size:11px;font-weight:700;color:#fde68a;margin-bottom:3px;">${esc(m.senderRole)} &bull; ${fmtDate(m.createdAt)}</div>
                    <div>${esc(m.messageText)}</div>
                    ${m.counterOfferAmount != null ? `<div style="margin-top:4px;font-weight:800;color:#6ee7b7;">Counter-Offer: ${money(m.counterOfferAmount)} (${esc(m.offerStatus)})</div>` : ''}
                </div>
            `;
        }).join('') : '<div class="ew-empty">No negotiation messages yet.</div>';

        $('#cbc-drawer-foot').innerHTML = `
            ${hasPendingBrandOffer ? `<button type="button" id="cbc-accept-offer-btn" class="ew-btn ew-btn-primary ew-btn-sm">✓ Accept Brand Offer</button>` : ''}
            <form id="cbc-msg-form" style="display:grid;gap:8px;">
                <input id="cbc-msg-text" required placeholder="Type a reply..." style="padding:9px;border-radius:9px;border:1px solid rgba(255,214,170,0.24);background:#120406;color:#fff;">
                <button type="submit" class="ew-btn ew-btn-outline ew-btn-sm">Send Reply</button>
            </form>
        `;
        $('#cbc-accept-offer-btn')?.addEventListener('click', async () => {
            try {
                await api(`/api/creator/applications/${app.id}/messages`, { method: 'POST', body: JSON.stringify({ action: 'ACCEPT_OFFER' }) });
                showToast('Offer accepted! Campaign moved to Active Work.');
                await loadAll();
                openNegotiationDrawer(app.id);
            } catch (err) { showToast(err.message, true); }
        });
        $('#cbc-msg-form').onsubmit = async (e) => {
            e.preventDefault();
            try {
                await api(`/api/creator/applications/${app.id}/messages`, {
                    method: 'POST',
                    body: JSON.stringify({ messageText: $('#cbc-msg-text').value.trim() })
                });
                await loadAll();
                openNegotiationDrawer(app.id);
            } catch (err) { showToast(err.message, true); }
        };
        $('#cbc-drawer').hidden = false;
    }

    function renderActiveWorkTab(body) {
        const active = state.applications.filter((a) => String(a.status).toUpperCase() === 'ACCEPTED');
        if (!active.length) {
            body.innerHTML = '<div class="ew-empty">No accepted campaigns yet.</div>';
            return;
        }
        body.innerHTML = `<div style="display:grid;gap:14px;">${active.map((a) => {
            const c = a.campaign || {};
            const signed = Boolean(a.agreementSignedAt);
            const sub = a.latestSubmission || null;
            const revStatus = sub ? String(sub.reviewStatus || '').toUpperCase() : 'NONE';
            const canUpload = signed && revStatus !== 'APPROVED';
            const canSubmitLive = sub && revStatus === 'APPROVED' && !sub.livePostUrl;
            return `
                <article class="cbc-card" style="padding:16px;gap:12px;">
                    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
                        <div>
                            <strong style="font-size:15.5px;color:#fff;">${esc(c.title || ('Campaign #' + a.campaignId))}</strong>
                            <div style="font-size:12.5px;color:#fde68a;">${esc(c.brandName || 'Brand')} &bull; Total Payable: ${money(a.totalPayable)}</div>
                            ${c.exactVenueAddress ? `<div style="font-size:12.5px;color:#6ee7b7;margin-top:2px;">📍 Venue: ${esc(c.exactVenueAddress)}</div>` : ''}
                        </div>
                        ${statusBadge(a.status)}
                    </div>

                    <div class="cbc-step">
                        <div style="display:flex;justify-content:space-between;align-items:center;">
                            <strong>1. Sign Digital Agreement</strong>
                            ${signed ? '<span class="cbc-pill" style="background:rgba(16,185,129,0.22);color:#6ee7b7;">✓ Signed</span>' : `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm cbc-sign-btn" data-id="${a.id}">Sign Agreement</button>`}
                        </div>
                    </div>

                    <div class="cbc-step">
                        <div style="display:flex;justify-content:space-between;align-items:center;">
                            <strong>2. Upload Draft Video / Link &amp; Caption</strong>
                            ${sub ? statusBadge(revStatus) : '<span class="cbc-pill">Not Submitted</span>'}
                        </div>
                        ${sub?.draftMediaUrl ? `<div style="font-size:12.5px;">Draft: <a href="${esc(sub.draftMediaUrl)}" target="_blank" rel="noopener" style="color:#93c5fd;">${esc(sub.draftMediaUrl)} ↗</a></div>` : ''}
                        ${(revStatus === 'CHANGES_REQUESTED' && sub?.revisionNotes) ? `<div style="padding:8px 10px;border-radius:8px;background:rgba(220,38,38,0.22);color:#fecaca;font-size:12.5px;"><b>Revision Notes:</b> ${esc(sub.revisionNotes)}</div>` : ''}
                        ${canUpload ? `
                            <form class="cbc-draft-form" data-id="${a.id}" style="display:grid;gap:8px;">
                                <input name="draftMediaUrl" type="url" required value="${esc(sub?.draftMediaUrl || '')}" placeholder="Draft media URL (Drive / YouTube / MP4)..." style="padding:8px;border-radius:8px;border:1px solid rgba(255,214,170,0.24);background:#120406;color:#fff;">
                                <input name="captionText" value="${esc(sub?.captionText || '')}" placeholder="Post caption..." style="padding:8px;border-radius:8px;border:1px solid rgba(255,214,170,0.24);background:#120406;color:#fff;">
                                <div style="display:flex;justify-content:flex-end;">
                                    <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">${revStatus === 'CHANGES_REQUESTED' ? 'Re-upload Draft' : 'Submit Draft'}</button>
                                </div>
                            </form>
                        ` : (!signed ? '<div style="font-size:12px;color:#e6cdc3;">Sign the digital agreement first to unlock draft upload.</div>' : '')}
                    </div>

                    <div class="cbc-step">
                        <div style="display:flex;justify-content:space-between;align-items:center;">
                            <strong>3. Submit Live Post URL</strong>
                            ${sub?.livePostUrl ? '<span class="cbc-pill" style="background:rgba(16,185,129,0.22);color:#6ee7b7;">✓ Live Submitted</span>' : ''}
                        </div>
                        ${sub?.livePostUrl ? `<div style="font-size:12.5px;"><a href="${esc(sub.livePostUrl)}" target="_blank" rel="noopener" style="color:#6ee7b7;">${esc(sub.livePostUrl)} ↗</a></div>` : ''}
                        ${canSubmitLive ? `
                            <form class="cbc-live-form" data-sub-id="${sub.id}" style="display:flex;gap:8px;flex-wrap:wrap;">
                                <input name="livePostUrl" type="url" required placeholder="Paste live post URL (https://...)" style="flex:1;min-width:200px;padding:8px;border-radius:8px;border:1px solid rgba(255,214,170,0.24);background:#120406;color:#fff;">
                                <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">Submit Live Link</button>
                            </form>
                        ` : (!sub?.livePostUrl ? '<div style="font-size:12px;color:#e6cdc3;">Unlocked once draft is APPROVED by the brand.</div>' : '')}
                    </div>
                </article>
            `;
        }).join('')}</div>`;

        $$('.cbc-sign-btn', body).forEach((b) => b.onclick = async () => {
            try {
                await api(`/api/creator/applications/${b.dataset.id}/sign-agreement`, { method: 'POST', body: '{}' });
                showToast('Agreement signed!');
                await loadAll();
            } catch (err) { showToast(err.message, true); }
        });
        $$('.cbc-draft-form', body).forEach((f) => f.onsubmit = async (e) => {
            e.preventDefault();
            try {
                await api(`/api/creator/applications/${f.dataset.id}/submissions`, {
                    method: 'POST',
                    body: JSON.stringify({
                        draftMediaUrl: f.elements.draftMediaUrl.value.trim(),
                        captionText: f.elements.captionText.value.trim()
                    })
                });
                showToast('Draft submitted for brand review!');
                await loadAll();
            } catch (err) { showToast(err.message, true); }
        });
        $$('.cbc-live-form', body).forEach((f) => f.onsubmit = async (e) => {
            e.preventDefault();
            try {
                await api(`/api/creator/submissions/${f.dataset.subId}/live-link`, {
                    method: 'POST',
                    body: JSON.stringify({ livePostUrl: f.elements.livePostUrl.value.trim() })
                });
                showToast('Live link submitted & payout invoice generated!');
                await loadAll();
            } catch (err) { showToast(err.message, true); }
        });
    }

    function renderPayoutsTab(body) {
        if (!state.payouts.length) {
            body.innerHTML = '<div class="ew-empty">No payouts yet. Submit a live post URL on an approved campaign to generate a payout.</div>';
            return;
        }
        body.innerHTML = `<div style="display:grid;gap:12px;">${state.payouts.map((p) => `
            <article class="cbc-card" style="padding:14px 16px;">
                <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;">
                    <div>
                        <div style="display:flex;gap:6px;align-items:center;margin-bottom:4px;">
                            ${statusBadge(p.paymentStatus)}
                            <span class="cbc-pill">${esc(p.invoiceNumber)}</span>
                        </div>
                        <strong style="font-size:15px;color:#fff;">${esc(p.campaignTitle || ('Application #' + p.applicationId))}</strong>
                        <div style="font-size:13px;color:#e6cdc3;margin-top:3px;">
                            Net Payout: <b style="color:#6ee7b7;">${money(p.netPayoutAmount)}</b> (Base ${money(p.baseAmount)} + GST ${money(p.gstAmount)})
                            ${p.transactionRefId ? ` &bull; TXN: <code>${esc(p.transactionRefId)}</code>` : ''}
                        </div>
                        ${p.livePostUrl ? `<div style="font-size:12px;margin-top:4px;"><a href="${esc(p.livePostUrl)}" target="_blank" rel="noopener" style="color:#93c5fd;">Verified Live Post ↗</a></div>` : ''}
                    </div>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm cbc-dl-inv" data-id="${p.id}">Download Invoice</button>
                </div>
            </article>
        `).join('')}</div>`;
        $$('.cbc-dl-inv', body).forEach((b) => b.onclick = () => {
            const p = state.payouts.find((x) => String(x.id) === String(b.dataset.id));
            if (!p) return;
            const html = `<!doctype html><html><body style="font-family:Arial,sans-serif;max-width:680px;margin:30px auto;"><h1>CREATOR CAMPAIGN INVOICE</h1><p><strong>Invoice:</strong> ${esc(p.invoiceNumber)}<br><strong>Campaign:</strong> ${esc(p.campaignTitle || '')}<br><strong>Status:</strong> ${esc(p.paymentStatus)}<br><strong>Transaction Ref:</strong> ${esc(p.transactionRefId || 'Pending')}</p><hr><p>Base Fee: ${money(p.baseAmount)}<br>GST (18%): ${money(p.gstAmount)}<br><strong>Total Net Payout: ${money(p.netPayoutAmount)}</strong></p></body></html>`;
            const blob = new Blob([html], { type: 'text/html' });
            const url = URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = url;
            a.download = `${p.invoiceNumber || 'invoice'}.html`;
            a.click();
            URL.revokeObjectURL(url);
        });
    }

    async function loadAll() {
        try {
            renderShell();
            const [summary, campaigns, applications, payouts] = await Promise.all([
                api('/api/creator/campaigns/summary').catch(() => ({})),
                api('/api/creator/campaigns/discover').catch(() => []),
                api('/api/creator/applications').catch(() => []),
                api('/api/creator/payouts').catch(() => [])
            ]);
            state.summary = summary || {};
            state.campaigns = Array.isArray(campaigns) ? campaigns : [];
            state.applications = Array.isArray(applications) ? applications : [];
            state.payouts = Array.isArray(payouts) ? payouts : [];
            renderKpis();
            renderTab();
        } catch (err) {
            console.warn('CreatorBrandCampaigns:', err.message);
        }
    }

    document.addEventListener('DOMContentLoaded', () => {
        renderShell();
        loadAll();
    });
})();
