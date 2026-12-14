(() => {
    'use strict';

    const BASE = '/api/influencer/promotions';
    const $ = (sel, root = document) => root.querySelector(sel);
    const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));

    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;').replace(/'/g, '&#39;');

    const money = (v) => '₹' + Number(v || 0).toLocaleString('en-IN', {
        minimumFractionDigits: Number(v || 0) % 1 !== 0 ? 2 : 0,
        maximumFractionDigits: 2
    });

    const fmtDate = (raw) => {
        if (!raw) return '—';
        const d = new Date(String(raw).replace(' ', 'T'));
        if (Number.isNaN(d.getTime())) return String(raw).slice(0, 10);
        return d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
    };

    const fmtDateTime = (raw) => {
        if (!raw) return '—';
        const d = new Date(String(raw).replace(' ', 'T'));
        if (Number.isNaN(d.getTime())) return String(raw).slice(0, 16);
        return d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' })
            + ' • ' + d.toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit', hour12: true });
    };

    async function api(path, opts = {}) {
        const jwt = sessionStorage.getItem('ew_pro_jwt') || sessionStorage.getItem('ew_actor_jwt') || sessionStorage.getItem('ew_jwt') || '';
        const isForm = opts.body instanceof FormData;
        const headers = Object.assign(
            isForm ? {} : { 'Content-Type': 'application/json' },
            jwt ? { Authorization: 'Bearer ' + jwt } : {},
            opts.headers || {}
        );
        const res = await fetch(BASE + path, Object.assign({ credentials: 'same-origin' }, opts, { headers }));
        const text = await res.text();
        let data = null;
        try { data = text ? JSON.parse(text) : null; } catch (_) { data = text; }
        if (!res.ok) throw new Error((data && (data.message || data.error)) || `Request failed (${res.status})`);
        return data;
    }

    const state = {
        activeTab: 'posts', // posts | calendar | handles | analytics | earnings
        statusFilter: 'ALL',
        platformFilter: 'ALL',
        calMode: 'MONTH', // MONTH | WEEK
        calDate: new Date(),
        calPlatform: 'ALL',
        summary: {},
        campaigns: [],
        promotions: [],
        handles: [],
        analytics: null,
        earnings: null
    };

    const STATUS_META = {
        DRAFT: { label: 'Draft', bg: '#f1f5f9', fg: '#475569' },
        PENDING_APPROVAL: { label: 'Pending Approval', bg: '#fef3c7', fg: '#92400e' },
        CHANGES_REQUESTED: { label: 'Changes Requested', bg: '#ffedd5', fg: '#c2410c' },
        APPROVED: { label: 'Approved', bg: '#dcfce7', fg: '#166534' },
        SCHEDULED: { label: 'Scheduled', bg: '#dbeafe', fg: '#1d4ed8' },
        PUBLISHED: { label: 'Published', bg: '#d1fae5', fg: '#065f46' },
        REJECTED: { label: 'Rejected', bg: '#fee2e2', fg: '#991b1b' },
        COMPLETED: { label: 'Completed', bg: '#ede9fe', fg: '#5b21b6' }
    };

    function statusBadge(st) {
        const key = String(st || 'DRAFT').toUpperCase();
        const m = STATUS_META[key] || { label: key.replaceAll('_', ' '), bg: '#f1f5f9', fg: '#334155' };
        return `<span style="display:inline-flex;align-items:center;padding:4px 10px;border-radius:999px;font-size:11px;font-weight:800;white-space:nowrap;background:${m.bg};color:${m.fg}">${esc(m.label)}</span>`;
    }

    function showToast(msg, isErr = false) {
        const el = $('#ibp-toast');
        if (!el) return;
        el.textContent = msg;
        el.style.display = 'block';
        el.style.background = isErr ? '#fee2e2' : '#dcfce7';
        el.style.color = isErr ? '#991b1b' : '#166534';
        el.style.border = `1px solid ${isErr ? '#fecaca' : '#bbf7d0'}`;
        clearTimeout(el._t);
        el._t = setTimeout(() => { el.style.display = 'none'; }, 4200);
    }

    function ensureStyles() {
        if (document.getElementById('ibp-styles')) return;
        const st = document.createElement('style');
        st.id = 'ibp-styles';
        st.textContent = `
            .ibp-kpi-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(160px,1fr));gap:12px;margin-bottom:18px}
            .ibp-kpi-card{background:#fff;border:1px solid #e2e8f0;border-radius:14px;padding:14px 16px;box-shadow:0 2px 8px rgba(15,23,42,.04)}
            .ibp-kpi-label{font-size:11px;font-weight:700;text-transform:uppercase;letter-spacing:.05em;color:#64748b}
            .ibp-kpi-val{font-size:24px;font-weight:800;color:#0f172a;margin-top:4px}
            .ibp-tabs{display:flex;gap:8px;flex-wrap:wrap;margin-bottom:16px;border-bottom:1px solid #e2e8f0;padding-bottom:10px}
            .ibp-tab{border:1px solid #cbd5e1;background:#fff;color:#334155;padding:8px 14px;border-radius:999px;font-size:13px;font-weight:700;cursor:pointer}
            .ibp-tab.active{background:linear-gradient(135deg,#e11d48,#f97316);color:#fff;border-color:transparent}
            .ibp-card-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(310px,1fr));gap:16px}
            .ibp-card{background:#fff;border:1px solid #e2e8f0;border-radius:14px;overflow:hidden;display:flex;flex-direction:column;box-shadow:0 4px 14px rgba(15,23,42,.04)}
            .ibp-thumb{width:100%;height:170px;background:#0f172a;position:relative;overflow:hidden;display:flex;align-items:center;justify-content:center;color:#94a3b8}
            .ibp-thumb img,.ibp-thumb video{width:100%;height:100%;object-fit:cover}
            .ibp-card-body{padding:14px 16px;display:flex;flex-direction:column;gap:8px;flex:1}
            .ibp-pill{display:inline-flex;align-items:center;padding:3px 9px;border-radius:999px;font-size:11px;font-weight:700;background:#f1f5f9;color:#334155}
            .ibp-modal-overlay{position:fixed;inset:0;background:rgba(15,23,42,.6);z-index:9995;display:flex;align-items:center;justify-content:center;padding:16px}
            .ibp-modal-overlay[hidden]{display:none}
            .ibp-modal{background:#fff;border-radius:16px;width:min(820px,100%);max-height:90vh;overflow-y:auto;padding:22px;box-shadow:0 24px 60px rgba(15,23,42,.3)}
            .ibp-form-grid{display:grid;grid-template-columns:1fr 1fr;gap:12px}
            .ibp-form-grid .full{grid-column:1 / -1}
            .ibp-field{display:flex;flex-direction:column;gap:5px;font-size:12.5px;font-weight:700;color:#334155}
            .ibp-field input,.ibp-field select,.ibp-field textarea{padding:9px 11px;border:1px solid #cbd5e1;border-radius:9px;font-size:13px;font-family:inherit;font-weight:500;color:#0f172a}
            .ibp-cal-grid{display:grid;grid-template-columns:repeat(7,1fr);gap:6px}
            .ibp-cal-cell{min-height:96px;background:#fff;border:1px solid #e2e8f0;border-radius:10px;padding:6px;font-size:11.5px;display:flex;flex-direction:column;gap:4px}
            .ibp-cal-ev{padding:3px 6px;border-radius:6px;font-size:11px;font-weight:700;cursor:pointer;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
            @media(max-width:720px){.ibp-form-grid{grid-template-columns:1fr}.ibp-cal-grid{grid-template-columns:1fr}}
        `;
        document.head.appendChild(st);
    }

    function renderShell() {
        ensureStyles();
        const root = $('#influencer-brand-promotions-root');
        if (!root || root.dataset.init === '1') return;
        root.dataset.init = '1';
        root.innerHTML = `
            <div class="ew-page-header" style="display:flex;justify-content:space-between;align-items:flex-end;flex-wrap:wrap;gap:12px;margin-bottom:16px">
                <div>
                    <h1 style="margin:0">Brand Promotions</h1>
                    <p class="ew-page-subtitle" style="margin:4px 0 0">Upload promotional videos &amp; posts, submit drafts for brand approval, schedule content, and track performance &amp; payouts</p>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap">
                    <button type="button" id="ibp-refresh-btn" class="ew-btn ew-btn-outline ew-btn-sm">Refresh</button>
                    <button type="button" id="ibp-new-btn" class="ew-btn ew-btn-primary ew-btn-sm" style="background:linear-gradient(135deg,#e11d48,#f97316);border:none;color:#fff">+ Add New Promotion</button>
                </div>
            </div>
            <div id="ibp-toast" style="display:none;padding:10px 14px;border-radius:10px;margin-bottom:14px;font-size:13px;font-weight:700"></div>
            <div id="ibp-kpis" class="ibp-kpi-grid"></div>
            <div class="ibp-tabs" role="tablist">
                <button type="button" class="ibp-tab active" data-ibp-tab="posts">My Promotional Posts</button>
                <button type="button" class="ibp-tab" data-ibp-tab="calendar">Content Calendar</button>
                <button type="button" class="ibp-tab" data-ibp-tab="handles">My Social Media Handles</button>
                <button type="button" class="ibp-tab" data-ibp-tab="analytics">Promotion Analytics</button>
                <button type="button" class="ibp-tab" data-ibp-tab="earnings">Payment &amp; Earnings</button>
            </div>
            <div id="ibp-tab-body"></div>

            <!-- Add/Edit Promotion Modal -->
            <div id="ibp-promo-modal" class="ibp-modal-overlay" hidden>
                <div class="ibp-modal">
                    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px">
                        <h2 id="ibp-modal-title" style="margin:0">Add Promotional Post</h2>
                        <button type="button" id="ibp-modal-close" class="ew-btn ew-btn-outline ew-btn-sm">✕</button>
                    </div>
                    <div id="ibp-modal-feedback" hidden style="margin-bottom:14px;padding:10px 12px;border-radius:10px;background:#fffbeb;border:1px solid #fde68a;border-left:4px solid #d97706;color:#92400e;font-size:13px"></div>
                    <form id="ibp-promo-form">
                        <input type="hidden" name="id" value="">
                        <div class="ibp-form-grid">
                            <label class="ibp-field full">Campaign Link
                                <select id="ibp-campaign-link" name="campaignLinkKey"></select>
                            </label>
                            <label class="ibp-field">Brand Name
                                <input name="brandName" placeholder="Auto-filled or enter brand name">
                            </label>
                            <label class="ibp-field">Campaign Name
                                <input name="campaignName" placeholder="Auto-filled or Independent Promotion">
                            </label>
                            <label class="ibp-field">Promotion Title *
                                <input name="title" required placeholder="e.g. Glow Serum Summer Launch Reel">
                            </label>
                            <label class="ibp-field">Promotion Category
                                <select name="category">
                                    <option>Brand Reel</option>
                                    <option>Product Launch</option>
                                    <option>Review &amp; Unboxing</option>
                                    <option>Story Shoutout</option>
                                    <option>Tutorial</option>
                                    <option>Event Coverage</option>
                                    <option>Other</option>
                                </select>
                            </label>
                            <label class="ibp-field full">Campaign Description
                                <textarea name="description" rows="2" placeholder="Deliverables, brief summary, or talking points..."></textarea>
                            </label>

                            <div class="ibp-field">
                                <span>Upload Media (MP4, MOV, JPG, PNG)</span>
                                <input id="ibp-media-file" type="file" accept=".mp4,.mov,.jpg,.jpeg,.png,.webp">
                                <input name="mediaUrl" placeholder="Or paste media URL (https://... or /uploads/...)" style="margin-top:4px">
                                <input type="hidden" name="mediaType" value="VIDEO">
                                <span id="ibp-media-status" style="font-size:11.5px;color:#64748b"></span>
                            </div>
                            <div class="ibp-field">
                                <span>Custom Thumbnail (JPG, PNG)</span>
                                <input id="ibp-thumb-file" type="file" accept=".jpg,.jpeg,.png,.webp">
                                <input name="thumbnailUrl" placeholder="Or paste thumbnail URL" style="margin-top:4px">
                                <span id="ibp-thumb-status" style="font-size:11.5px;color:#64748b"></span>
                            </div>
                            <div id="ibp-media-preview-box" class="full" hidden style="background:#0f172a;border-radius:10px;padding:10px;text-align:center"></div>

                            <label class="ibp-field full">Caption
                                <textarea name="caption" rows="2" placeholder="Write post caption..."></textarea>
                            </label>
                            <label class="ibp-field">Hashtags
                                <input name="hashtags" placeholder="#BrandCollab #Ad #Sponsored">
                            </label>
                            <label class="ibp-field">Schedule Date &amp; Time (optional)
                                <input name="scheduledAt" type="datetime-local">
                            </label>

                            <div class="ibp-field full" style="border:1px solid #e2e8f0;border-radius:12px;padding:12px;background:#f8fafc">
                                <span style="margin-bottom:6px">Multi-Platform Distribution</span>
                                <div style="display:flex;gap:14px;flex-wrap:wrap;margin-bottom:8px">
                                    <label style="display:flex;align-items:center;gap:5px;font-weight:600"><input type="checkbox" class="ibp-plat-cb" value="instagram"> Instagram</label>
                                    <label style="display:flex;align-items:center;gap:5px;font-weight:600"><input type="checkbox" class="ibp-plat-cb" value="youtube"> YouTube</label>
                                    <label style="display:flex;align-items:center;gap:5px;font-weight:600"><input type="checkbox" class="ibp-plat-cb" value="facebook"> Facebook</label>
                                    <label style="display:flex;align-items:center;gap:5px;font-weight:600"><input type="checkbox" class="ibp-plat-cb" value="linkedin"> LinkedIn</label>
                                    <label style="display:flex;align-items:center;gap:5px;font-weight:600"><input type="checkbox" class="ibp-plat-cb" value="other"> Other</label>
                                </div>
                                <div id="ibp-plat-fields" style="display:grid;gap:10px"></div>
                            </div>
                        </div>
                        <div style="display:flex;justify-content:flex-end;gap:10px;flex-wrap:wrap;margin-top:16px">
                            <button type="button" id="ibp-save-draft-btn" class="ew-btn ew-btn-outline ew-btn-sm">Save as Draft</button>
                            <button type="button" id="ibp-submit-approval-btn" class="ew-btn ew-btn-primary ew-btn-sm" style="background:linear-gradient(135deg,#e11d48,#f97316);border:none;color:#fff">Submit for Brand Approval</button>
                        </div>
                    </form>
                </div>
            </div>

            <!-- Generic Detail / Preview / History / Metrics Modal -->
            <div id="ibp-info-modal" class="ibp-modal-overlay" hidden>
                <div class="ibp-modal" style="width:min(640px,100%)">
                    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
                        <h3 id="ibp-info-title" style="margin:0">Details</h3>
                        <button type="button" id="ibp-info-close" class="ew-btn ew-btn-outline ew-btn-sm">✕</button>
                    </div>
                    <div id="ibp-info-body"></div>
                </div>
            </div>
        `;

        $('#ibp-refresh-btn').onclick = loadAll;
        $('#ibp-new-btn').onclick = () => openPromoModal(null);
        $('#ibp-modal-close').onclick = () => { $('#ibp-promo-modal').hidden = true; };
        $('#ibp-info-close').onclick = () => { $('#ibp-info-modal').hidden = true; };
        $$('.ibp-tab', root).forEach(btn => {
            btn.onclick = () => {
                state.activeTab = btn.dataset.ibpTab;
                $$('.ibp-tab', root).forEach(b => b.classList.toggle('active', b === btn));
                renderActiveTab();
            };
        });
        bindPromoModalEvents();
    }

    function renderKpis() {
        const s = state.summary || {};
        const box = $('#ibp-kpis');
        if (!box) return;
        const cards = [
            ['Total Promotions', s.totalPromotions || 0, '#0f172a'],
            ['Draft Promotions', s.draftPromotions || 0, '#475569'],
            ['Scheduled Posts', s.scheduledPosts || 0, '#1d4ed8'],
            ['Published Promotions', s.publishedPromotions || 0, '#059669'],
            ['Pending Brand Approvals', s.pendingApprovals || 0, '#d97706'],
            ['Completed Campaigns', s.completedCampaigns || 0, '#7c3aed']
        ];
        box.innerHTML = cards.map(([label, val, col]) => `
            <div class="ibp-kpi-card">
                <div class="ibp-kpi-label">${esc(label)}</div>
                <div class="ibp-kpi-val" style="color:${col}">${Number(val)}</div>
            </div>
        `).join('');
    }

    function renderActiveTab() {
        const body = $('#ibp-tab-body');
        if (!body) return;
        if (state.activeTab === 'posts') renderPostsTab(body);
        else if (state.activeTab === 'calendar') renderCalendarTab(body);
        else if (state.activeTab === 'handles') renderHandlesTab(body);
        else if (state.activeTab === 'analytics') renderAnalyticsTab(body);
        else if (state.activeTab === 'earnings') renderEarningsTab(body);
    }

    function renderPostsTab(body) {
        const statuses = ['ALL', 'DRAFT', 'PENDING_APPROVAL', 'CHANGES_REQUESTED', 'APPROVED', 'SCHEDULED', 'PUBLISHED', 'REJECTED', 'COMPLETED'];
        const filtered = (state.promotions || []).filter(p => {
            const mSt = state.statusFilter === 'ALL' || String(p.status).toUpperCase() === state.statusFilter;
            const mPf = state.platformFilter === 'ALL' || (Array.isArray(p.enabledPlatforms) && p.enabledPlatforms.includes(state.platformFilter));
            return mSt && mPf;
        });

        body.innerHTML = `
            <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;margin-bottom:14px">
                <div style="display:flex;gap:6px;flex-wrap:wrap">
                    ${statuses.map(st => `<button type="button" class="ew-chip ${state.statusFilter === st ? 'active' : ''}" data-ibp-sf="${st}">${st === 'ALL' ? 'All' : (STATUS_META[st]?.label || st)}</button>`).join('')}
                </div>
                <select id="ibp-pf-filter" style="padding:7px 10px;border:1px solid #cbd5e1;border-radius:8px;font-size:12.5px">
                    <option value="ALL">All Platforms</option>
                    <option value="INSTAGRAM" ${state.platformFilter === 'INSTAGRAM' ? 'selected' : ''}>Instagram</option>
                    <option value="YOUTUBE" ${state.platformFilter === 'YOUTUBE' ? 'selected' : ''}>YouTube</option>
                    <option value="FACEBOOK" ${state.platformFilter === 'FACEBOOK' ? 'selected' : ''}>Facebook</option>
                    <option value="LINKEDIN" ${state.platformFilter === 'LINKEDIN' ? 'selected' : ''}>LinkedIn</option>
                    <option value="OTHER" ${state.platformFilter === 'OTHER' ? 'selected' : ''}>Other</option>
                </select>
            </div>
            ${filtered.length ? `<div class="ibp-card-grid">${filtered.map(p => {
                const plats = Array.isArray(p.enabledPlatforms) ? p.enabledPlatforms : [];
                const stUpper = String(p.status || '').toUpperCase();
                const feedback = p.reviewFeedback || p.brandFeedback || p.latestComment || '';
                const showFeedbackBox = (stUpper === 'CHANGES_REQUESTED' || stUpper === 'REJECTED') && Boolean(feedback);
                const thumbHtml = p.thumbnailUrl
                    ? `<img src="${esc(p.thumbnailUrl)}" alt="${esc(p.title)}">`
                    : (p.mediaUrl && p.mediaType === 'IMAGE'
                        ? `<img src="${esc(p.mediaUrl)}" alt="${esc(p.title)}">`
                        : (p.mediaUrl ? `<video src="${esc(p.mediaUrl)}" muted preload="metadata"></video>` : '<span>No Media Preview</span>'));
                return `
                    <article class="ibp-card">
                        <div class="ibp-thumb">${thumbHtml}</div>
                        <div class="ibp-card-body">
                            <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px">
                                <h3 style="margin:0;font-size:15px">${esc(p.title)}</h3>
                                ${statusBadge(p.status)}
                            </div>
                            <div style="font-size:12.5px;color:#475569">
                                <strong>${esc(p.brandName || 'Independent')}</strong> · ${esc(p.campaignName || 'Unlinked Promotion')}
                            </div>
                            <div style="display:flex;gap:5px;flex-wrap:wrap">
                                <span class="ibp-pill">${esc(p.category || 'Brand Reel')}</span>
                                ${plats.map(pl => `<span class="ibp-pill" style="background:#eff6ff;color:#1d4ed8">${esc(pl)}</span>`).join('')}
                            </div>
                            <div style="font-size:12px;color:#64748b">
                                Uploaded: ${fmtDate(p.createdAt)} ${p.scheduledAt ? `· Scheduled: <b>${fmtDateTime(p.scheduledAt)}</b>` : ''}
                            </div>
                            ${p.livePostUrl ? `<div style="font-size:12px"><a href="${esc(p.livePostUrl)}" target="_blank" rel="noopener" style="color:#e11d48;font-weight:700">Live Post URL ↗</a></div>` : ''}
                            ${showFeedbackBox ? `<div style="padding:10px 12px;border-radius:10px;background:#fffbeb;border:1px solid #fde68a;border-left:4px solid #d97706;color:#92400e;font-size:12.5px;margin-top:4px"><strong>Brand Requested Changes:</strong> ${esc(feedback)}</div>` : ''}
                            <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:auto;padding-top:8px;border-top:1px solid #f1f5f9">
                                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-ibp-preview="${p.id}">Preview</button>
                                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-ibp-edit="${p.id}">Edit</button>
                                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-ibp-history="${p.id}">History</button>
                                ${p.status === 'DRAFT' || p.status === 'CHANGES_REQUESTED' ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-ibp-submit="${p.id}">${p.status === 'CHANGES_REQUESTED' ? 'Resubmit' : 'Submit'}</button>` : ''}
                                ${p.status !== 'PUBLISHED' && p.status !== 'COMPLETED' ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-ibp-publish="${p.id}">Mark Published</button>` : ''}
                                ${p.status === 'PUBLISHED' || p.status === 'COMPLETED' ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-ibp-metrics="${p.id}">Metrics</button>` : ''}
                                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" style="color:#be123c" data-ibp-del="${p.id}">Delete</button>
                            </div>
                        </div>
                    </article>`;
            }).join('')}</div>` : '<div class="ew-empty">No promotional posts match this filter. Click "+ Add New Promotion" to create one.</div>'}
        `;

        $$('[data-ibp-sf]', body).forEach(b => b.onclick = () => { state.statusFilter = b.dataset.ibpSf; renderPostsTab(body); });
        $('#ibp-pf-filter', body)?.addEventListener('change', e => { state.platformFilter = e.target.value; renderPostsTab(body); });
        $$('[data-ibp-edit]', body).forEach(b => b.onclick = () => openPromoModal(state.promotions.find(x => String(x.id) === b.dataset.ibpEdit)));
        $$('[data-ibp-preview]', body).forEach(b => b.onclick = () => openPreviewModal(state.promotions.find(x => String(x.id) === b.dataset.ibpPreview)));
        $$('[data-ibp-history]', body).forEach(b => b.onclick = () => openHistoryModal(state.promotions.find(x => String(x.id) === b.dataset.ibpHistory)));
        $$('[data-ibp-metrics]', body).forEach(b => b.onclick = () => openMetricsModal(state.promotions.find(x => String(x.id) === b.dataset.ibpMetrics)));
        $$('[data-ibp-publish]', body).forEach(b => b.onclick = () => openPublishModal(state.promotions.find(x => String(x.id) === b.dataset.ibpPublish)));
        $$('[data-ibp-submit]', body).forEach(b => b.onclick = async () => {
            try {
                await api(`/${b.dataset.ibpSubmit}/submit`, { method: 'POST', body: JSON.stringify({}) });
                showToast('Submitted for brand approval!');
                await loadAll();
            } catch (e) { showToast(e.message, true); }
        });
        $$('[data-ibp-del]', body).forEach(b => b.onclick = async () => {
            if (!confirm('Delete this promotional post?')) return;
            try {
                await api(`/${b.dataset.ibpDel}`, { method: 'DELETE' });
                showToast('Promotion deleted.');
                await loadAll();
            } catch (e) { showToast(e.message, true); }
        });
    }

    function bindPromoModalEvents() {
        const form = $('#ibp-promo-form');
        if (!form) return;

        $('#ibp-campaign-link')?.addEventListener('change', (e) => {
            const val = e.target.value;
            const found = (state.campaigns || []).find(c => c.key === val);
            if (found) {
                form.elements.brandName.value = found.brandName || '';
                form.elements.campaignName.value = found.campaignName || '';
            } else {
                form.elements.brandName.value = '';
                form.elements.campaignName.value = 'Independent Promotion';
            }
        });

        $$('.ibp-plat-cb', form).forEach(cb => {
            cb.addEventListener('change', () => renderPlatformInputs());
        });

        const uploadFile = async (file, kind, urlInput, statusEl) => {
            if (!file) return;
            statusEl.textContent = 'Uploading...';
            const fd = new FormData();
            fd.append('file', file);
            fd.append('kind', kind);
            try {
                const res = await api('/upload', { method: 'POST', body: fd });
                urlInput.value = res.url;
                if (kind === 'media') form.elements.mediaType.value = res.mediaType || 'VIDEO';
                statusEl.textContent = '✓ Uploaded';
                renderLiveMediaPreview();
            } catch (err) {
                statusEl.textContent = err.message;
            }
        };

        $('#ibp-media-file')?.addEventListener('change', (e) => uploadFile(e.target.files[0], 'media', form.elements.mediaUrl, $('#ibp-media-status')));
        $('#ibp-thumb-file')?.addEventListener('change', (e) => uploadFile(e.target.files[0], 'thumbnail', form.elements.thumbnailUrl, $('#ibp-thumb-status')));
        form.elements.mediaUrl?.addEventListener('input', renderLiveMediaPreview);

        const submitForm = async (targetStatus) => {
            const id = form.elements.id.value;
            const linkVal = $('#ibp-campaign-link').value;
            const linked = (state.campaigns || []).find(c => c.key === linkVal);
            const payload = {
                linkedType: linked ? linked.linkedType : 'INDEPENDENT',
                linkedCampaignId: linked ? linked.linkedCampaignId : null,
                brandId: linked ? linked.brandId : null,
                brandName: form.elements.brandName.value.trim(),
                campaignName: form.elements.campaignName.value.trim(),
                title: form.elements.title.value.trim(),
                category: form.elements.category.value,
                description: form.elements.description.value.trim(),
                mediaUrl: form.elements.mediaUrl.value.trim(),
                mediaType: form.elements.mediaType.value,
                thumbnailUrl: form.elements.thumbnailUrl.value.trim(),
                caption: form.elements.caption.value.trim(),
                hashtags: form.elements.hashtags.value.trim(),
                scheduledAt: form.elements.scheduledAt.value || null,
                platforms: collectPlatformInputs(),
                status: (targetStatus === 'DRAFT' && form.elements.scheduledAt.value) ? 'SCHEDULED' : targetStatus
            };
            if (!payload.title) { showToast('Promotion title is required.', true); return; }
            try {
                await api(id ? `/${id}` : '', { method: id ? 'PUT' : 'POST', body: JSON.stringify(payload) });
                $('#ibp-promo-modal').hidden = true;
                showToast(targetStatus === 'PENDING_APPROVAL' ? 'Submitted for brand approval!' : 'Promotion saved!');
                await loadAll();
            } catch (err) {
                showToast(err.message, true);
            }
        };

        $('#ibp-save-draft-btn').onclick = () => submitForm('DRAFT');
        $('#ibp-submit-approval-btn').onclick = () => submitForm('PENDING_APPROVAL');
    }

    function renderLiveMediaPreview() {
        const form = $('#ibp-promo-form');
        const box = $('#ibp-media-preview-box');
        if (!form || !box) return;
        const url = form.elements.mediaUrl.value.trim();
        if (!url) { box.hidden = true; box.innerHTML = ''; return; }
        box.hidden = false;
        const isImg = /\.(jpg|jpeg|png|webp)(\?|$)/i.test(url) || form.elements.mediaType.value === 'IMAGE';
        box.innerHTML = isImg
            ? `<img src="${esc(url)}" alt="Preview" style="max-height:220px;max-width:100%;border-radius:8px">`
            : `<video src="${esc(url)}" controls style="max-height:220px;max-width:100%;border-radius:8px"></video>`;
    }

    function renderPlatformInputs(existing = {}) {
        const form = $('#ibp-promo-form');
        const box = $('#ibp-plat-fields');
        if (!form || !box) return;
        const selected = $$('.ibp-plat-cb:checked', form).map(c => c.value);
        box.innerHTML = selected.map(pl => {
            const cur = existing[pl] || {};
            if (pl === 'instagram') {
                return `<div data-plat-box="instagram" style="padding:10px;background:#fff;border:1px solid #e2e8f0;border-radius:9px">
                    <strong style="font-size:12px;color:#be123c">Instagram</strong>
                    <div class="ibp-form-grid" style="margin-top:6px">
                        <label class="ibp-field">Handle<input data-pf="handle" value="${esc(cur.handle || '')}" placeholder="@yourhandle"></label>
                        <label class="ibp-field">Post Type<select data-pf="postType">${['Reel', 'Story', 'Feed Post'].map(t => `<option ${cur.postType === t ? 'selected' : ''}>${t}</option>`).join('')}</select></label>
                        <label class="ibp-field">Post URL<input data-pf="postUrl" value="${esc(cur.postUrl || '')}" placeholder="https://instagram.com/reel/..."></label>
                        <label class="ibp-field">Hashtags<input data-pf="hashtags" value="${esc(cur.hashtags || '')}" placeholder="#ad #reel"></label>
                        <label class="ibp-field full">Instagram Caption<input data-pf="caption" value="${esc(cur.caption || '')}" placeholder="Platform-specific caption"></label>
                    </div>
                </div>`;
            }
            if (pl === 'youtube') {
                return `<div data-plat-box="youtube" style="padding:10px;background:#fff;border:1px solid #e2e8f0;border-radius:9px">
                    <strong style="font-size:12px;color:#dc2626">YouTube</strong>
                    <div class="ibp-form-grid" style="margin-top:6px">
                        <label class="ibp-field">Channel Name<input data-pf="channelName" value="${esc(cur.channelName || '')}" placeholder="Channel name"></label>
                        <label class="ibp-field">Video Title<input data-pf="videoTitle" value="${esc(cur.videoTitle || '')}" placeholder="YouTube video title"></label>
                        <label class="ibp-field">Video URL<input data-pf="videoUrl" value="${esc(cur.videoUrl || '')}" placeholder="https://youtube.com/watch?v=..."></label>
                        <label class="ibp-field">Description<input data-pf="description" value="${esc(cur.description || '')}" placeholder="Video description"></label>
                    </div>
                </div>`;
            }
            const label = pl.charAt(0).toUpperCase() + pl.slice(1);
            return `<div data-plat-box="${pl}" style="padding:10px;background:#fff;border:1px solid #e2e8f0;border-radius:9px">
                <strong style="font-size:12px;color:#1d4ed8">${label}</strong>
                <div class="ibp-form-grid" style="margin-top:6px">
                    <label class="ibp-field">Page / Profile Name<input data-pf="pageName" value="${esc(cur.pageName || '')}" placeholder="Page or profile name"></label>
                    <label class="ibp-field">Post Type<input data-pf="postType" value="${esc(cur.postType || '')}" placeholder="Video / Post / Article"></label>
                    <label class="ibp-field full">Post URL<input data-pf="postUrl" value="${esc(cur.postUrl || '')}" placeholder="https://..."></label>
                </div>
            </div>`;
        }).join('');
    }

    function collectPlatformInputs() {
        const form = $('#ibp-promo-form');
        const out = {};
        $$('.ibp-plat-cb', form).forEach(cb => {
            const pl = cb.value;
            const box = $(`[data-plat-box="${pl}"]`, form);
            const obj = { enabled: cb.checked };
            if (box) {
                $$('[data-pf]', box).forEach(inp => { obj[inp.dataset.pf] = inp.value.trim(); });
            }
            out[pl] = obj;
        });
        return out;
    }

    function openPromoModal(p) {
        const form = $('#ibp-promo-form');
        if (!form) return;
        form.reset();
        $('#ibp-media-status').textContent = '';
        $('#ibp-thumb-status').textContent = '';
        $('#ibp-modal-title').textContent = p ? 'Edit Promotional Post' : 'Add New Promotional Post';

        const fbBanner = $('#ibp-modal-feedback');
        if (fbBanner) {
            const stUpper = p ? String(p.status || '').toUpperCase() : '';
            const fbText = p ? (p.reviewFeedback || p.brandFeedback || p.latestComment || '') : '';
            if (p && (stUpper === 'CHANGES_REQUESTED' || stUpper === 'REJECTED') && fbText) {
                fbBanner.innerHTML = `<strong>Brand Requested Changes:</strong> ${esc(fbText)}`;
                fbBanner.hidden = false;
            } else {
                fbBanner.hidden = true;
                fbBanner.innerHTML = '';
            }
        }

        const sel = $('#ibp-campaign-link');
        sel.innerHTML = '<option value="INDEPENDENT">Independent / Unlinked Promotion</option>'
            + (state.campaigns || []).map(c => `<option value="${esc(c.key)}">${esc(c.brandName)} — ${esc(c.campaignName)} (${esc(c.status)})</option>`).join('');

        form.elements.id.value = p ? p.id : '';
        if (p) {
            const match = (state.campaigns || []).find(c => String(c.linkedCampaignId) === String(p.linkedCampaignId) && c.linkedType === p.linkedType);
            sel.value = match ? match.key : 'INDEPENDENT';
            form.elements.brandName.value = p.brandName || '';
            form.elements.campaignName.value = p.campaignName || '';
            form.elements.title.value = p.title || '';
            form.elements.category.value = p.category || 'Brand Reel';
            form.elements.description.value = p.description || '';
            form.elements.mediaUrl.value = p.mediaUrl || '';
            form.elements.mediaType.value = p.mediaType || 'VIDEO';
            form.elements.thumbnailUrl.value = p.thumbnailUrl || '';
            form.elements.caption.value = p.caption || '';
            form.elements.hashtags.value = p.hashtags || '';
            form.elements.scheduledAt.value = p.scheduledAt ? String(p.scheduledAt).slice(0, 16) : '';
        }

        const plats = (p && p.platforms) ? p.platforms : {};
        $$('.ibp-plat-cb', form).forEach(cb => { cb.checked = Boolean(plats[cb.value]?.enabled); });
        renderPlatformInputs(plats);
        renderLiveMediaPreview();
        $('#ibp-promo-modal').hidden = false;
    }

    function openPreviewModal(p) {
        if (!p) return;
        $('#ibp-info-title').textContent = p.title || 'Media Preview';
        const mediaHtml = p.mediaUrl
            ? (p.mediaType === 'IMAGE'
                ? `<img src="${esc(p.mediaUrl)}" style="max-width:100%;max-height:320px;border-radius:10px">`
                : `<video src="${esc(p.mediaUrl)}" controls style="max-width:100%;max-height:320px;border-radius:10px"></video>`)
            : '<div class="ew-empty">No media uploaded yet.</div>';
        $('#ibp-info-body').innerHTML = `
            <div style="text-align:center;margin-bottom:12px">${mediaHtml}</div>
            <p><strong>Brand / Campaign:</strong> ${esc(p.brandName || 'Independent')} · ${esc(p.campaignName || 'Unlinked')}</p>
            ${p.caption ? `<p><strong>Caption:</strong> ${esc(p.caption)}</p>` : ''}
            ${p.hashtags ? `<p style="color:#1d4ed8">${esc(p.hashtags)}</p>` : ''}
            ${p.livePostUrl ? `<p><a href="${esc(p.livePostUrl)}" target="_blank" rel="noopener">Open Live Post ↗</a></p>` : ''}
        `;
        $('#ibp-info-modal').hidden = false;
    }

    function openHistoryModal(p) {
        if (!p) return;
        $('#ibp-info-title').textContent = `Approval Workflow & History — ${p.title}`;
        const hist = Array.isArray(p.history) ? p.history : [];
        $('#ibp-info-body').innerHTML = `
            <div style="margin-bottom:12px">Current Status: ${statusBadge(p.status)}</div>
            ${p.brandFeedback ? `<div style="padding:10px;border-radius:10px;background:#fff7ed;border:1px solid #fed7aa;margin-bottom:12px;font-size:13px"><strong>Brand Feedback:</strong> ${esc(p.brandFeedback)}</div>` : ''}
            <div style="display:grid;gap:8px;max-height:300px;overflow-y:auto">
                ${hist.length ? hist.slice().reverse().map(h => `
                    <div style="padding:10px;border:1px solid #e2e8f0;border-radius:10px;font-size:12.5px">
                        <div style="display:flex;justify-content:space-between;gap:8px">
                            <strong>${esc(String(h.status || '').replaceAll('_', ' '))}</strong>
                            <span style="color:#64748b">${fmtDateTime(h.timestamp)}</span>
                        </div>
                        <div style="margin-top:4px">${esc(h.note || '')}</div>
                        <div style="font-size:11.5px;color:#64748b;margin-top:2px">By: ${esc(h.actor || 'System')}</div>
                    </div>
                `).join('') : '<div class="ew-empty">No history entries yet.</div>'}
            </div>
        `;
        $('#ibp-info-modal').hidden = false;
    }

    function openPublishModal(p) {
        if (!p) return;
        $('#ibp-info-title').textContent = `Mark as Published — ${p.title}`;
        $('#ibp-info-body').innerHTML = `
            <form id="ibp-publish-form" style="display:grid;gap:12px">
                <label class="ibp-field">Live Social Post URL *
                    <input name="livePostUrl" required value="${esc(p.livePostUrl || '')}" placeholder="https://www.instagram.com/reel/...">
                </label>
                <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">Submit Live Post URL &amp; Mark Published</button>
            </form>
        `;
        $('#ibp-publish-form').onsubmit = async (e) => {
            e.preventDefault();
            try {
                await api(`/${p.id}/publish`, { method: 'POST', body: JSON.stringify({ livePostUrl: e.target.livePostUrl.value.trim() }) });
                $('#ibp-info-modal').hidden = true;
                showToast('Post marked as Published!');
                await loadAll();
            } catch (err) { showToast(err.message, true); }
        };
        $('#ibp-info-modal').hidden = false;
    }

    function openMetricsModal(p) {
        if (!p) return;
        $('#ibp-info-title').textContent = `Post Performance — ${p.title}`;
        $('#ibp-info-body').innerHTML = `
            <div style="margin-bottom:10px"><span class="ibp-pill" style="background:#fef3c7;color:#92400e">Self-Reported Metrics</span></div>
            <form id="ibp-metrics-form" class="ibp-form-grid">
                <label class="ibp-field">Views<input name="viewsCount" type="number" min="0" value="${p.viewsCount || 0}"></label>
                <label class="ibp-field">Reach<input name="reachCount" type="number" min="0" value="${p.reachCount || 0}"></label>
                <label class="ibp-field">Likes<input name="likesCount" type="number" min="0" value="${p.likesCount || 0}"></label>
                <label class="ibp-field">Comments<input name="commentsCount" type="number" min="0" value="${p.commentsCount || 0}"></label>
                <label class="ibp-field">Shares<input name="sharesCount" type="number" min="0" value="${p.sharesCount || 0}"></label>
                <div class="full"><button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">Save Self-Reported Metrics</button></div>
            </form>
        `;
        $('#ibp-metrics-form').onsubmit = async (e) => {
            e.preventDefault();
            const fd = Object.fromEntries(new FormData(e.target).entries());
            try {
                await api(`/${p.id}/metrics`, { method: 'PUT', body: JSON.stringify(fd) });
                $('#ibp-info-modal').hidden = true;
                showToast('Metrics updated!');
                await loadAll();
            } catch (err) { showToast(err.message, true); }
        };
        $('#ibp-info-modal').hidden = false;
    }

    function renderCalendarTab(body) {
        const base = new Date(state.calDate.getFullYear(), state.calDate.getMonth(), 1);
        const year = base.getFullYear(), month = base.getMonth();
        const firstDow = base.getDay();
        const daysInMonth = new Date(year, month + 1, 0).getDate();
        const calEvents = (state.promotions || []).filter(p => {
            const st = String(p.status || '').toUpperCase();
            if (st !== 'SCHEDULED' && st !== 'PUBLISHED') return false;
            if (state.calPlatform !== 'ALL' && !(p.enabledPlatforms || []).includes(state.calPlatform)) return false;
            return Boolean(p.scheduledAt || p.publishedAt);
        });

        const dayCells = [];
        for (let i = 0; i < firstDow; i++) dayCells.push('<div class="ibp-cal-cell" style="background:#f8fafc"></div>');
        for (let d = 1; d <= daysInMonth; d++) {
            const dateStr = `${year}-${String(month + 1).padStart(2, '0')}-${String(d).padStart(2, '0')}`;
            const dayEvs = calEvents.filter(ev => String(ev.scheduledAt || ev.publishedAt).slice(0, 10) === dateStr);
            dayCells.push(`<div class="ibp-cal-cell">
                <strong style="font-size:11px;color:#475569">${d}</strong>
                ${dayEvs.map(ev => `<div class="ibp-cal-ev" data-cal-ev="${ev.id}" style="background:${ev.status === 'PUBLISHED' ? '#d1fae5' : '#dbeafe'};color:${ev.status === 'PUBLISHED' ? '#065f46' : '#1d4ed8'}" title="${esc(ev.title)}">${esc(ev.title)}</div>`).join('')}
            </div>`);
        }

        body.innerHTML = `
            <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:12px">
                <div style="display:flex;align-items:center;gap:8px">
                    <button type="button" id="ibp-cal-prev" class="ew-btn ew-btn-outline ew-btn-sm">&larr;</button>
                    <strong>${base.toLocaleDateString('en-US', { month: 'long', year: 'numeric' })}</strong>
                    <button type="button" id="ibp-cal-next" class="ew-btn ew-btn-outline ew-btn-sm">&rarr;</button>
                </div>
                <select id="ibp-cal-pf" style="padding:7px 10px;border:1px solid #cbd5e1;border-radius:8px;font-size:12.5px">
                    <option value="ALL">All Platforms</option>
                    <option value="INSTAGRAM" ${state.calPlatform === 'INSTAGRAM' ? 'selected' : ''}>Instagram</option>
                    <option value="YOUTUBE" ${state.calPlatform === 'YOUTUBE' ? 'selected' : ''}>YouTube</option>
                    <option value="FACEBOOK" ${state.calPlatform === 'FACEBOOK' ? 'selected' : ''}>Facebook</option>
                    <option value="LINKEDIN" ${state.calPlatform === 'LINKEDIN' ? 'selected' : ''}>LinkedIn</option>
                </select>
            </div>
            <div class="ibp-cal-grid" style="margin-bottom:6px;text-align:center;font-weight:700;font-size:11.5px;color:#64748b">
                <div>Sun</div><div>Mon</div><div>Tue</div><div>Wed</div><div>Thu</div><div>Fri</div><div>Sat</div>
            </div>
            <div class="ibp-cal-grid">${dayCells.join('')}</div>
        `;
        $('#ibp-cal-prev', body).onclick = () => { state.calDate = new Date(year, month - 1, 1); renderCalendarTab(body); };
        $('#ibp-cal-next', body).onclick = () => { state.calDate = new Date(year, month + 1, 1); renderCalendarTab(body); };
        $('#ibp-cal-pf', body).onchange = (e) => { state.calPlatform = e.target.value; renderCalendarTab(body); };
        $$('[data-cal-ev]', body).forEach(el => el.onclick = () => {
            const p = state.promotions.find(x => String(x.id) === el.dataset.calEv);
            if (p) openScheduleRescheduleModal(p);
        });
    }

    function openScheduleRescheduleModal(p) {
        $('#ibp-info-title').textContent = `Reschedule / Edit — ${p.title}`;
        $('#ibp-info-body').innerHTML = `
            <form id="ibp-resched-form" style="display:grid;gap:12px">
                <label class="ibp-field">Scheduled Date &amp; Time
                    <input name="scheduledAt" type="datetime-local" required value="${p.scheduledAt ? String(p.scheduledAt).slice(0, 16) : ''}">
                </label>
                <div style="display:flex;gap:8px">
                    <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">Save Schedule</button>
                    <button type="button" id="ibp-resched-edit" class="ew-btn ew-btn-outline ew-btn-sm">Edit Full Post</button>
                </div>
            </form>
        `;
        $('#ibp-resched-form').onsubmit = async (e) => {
            e.preventDefault();
            try {
                await api(`/${p.id}/schedule`, { method: 'POST', body: JSON.stringify({ scheduledAt: e.target.scheduledAt.value }) });
                $('#ibp-info-modal').hidden = true;
                showToast('Schedule updated!');
                await loadAll();
            } catch (err) { showToast(err.message, true); }
        };
        $('#ibp-resched-edit').onclick = () => { $('#ibp-info-modal').hidden = true; openPromoModal(p); };
        $('#ibp-info-modal').hidden = false;
    }

    function renderHandlesTab(body) {
        body.innerHTML = `
            <div style="background:#fff;border:1px solid #e2e8f0;border-radius:14px;padding:16px;margin-bottom:16px">
                <h3 style="margin:0 0 10px">Add Social Media Handle</h3>
                <form id="ibp-handle-form" class="ibp-form-grid">
                    <label class="ibp-field">Platform
                        <select name="platform">
                            <option value="INSTAGRAM">Instagram</option>
                            <option value="YOUTUBE">YouTube</option>
                            <option value="FACEBOOK">Facebook</option>
                            <option value="LINKEDIN">LinkedIn</option>
                            <option value="OTHER">Other</option>
                        </select>
                    </label>
                    <label class="ibp-field">Username / Handle *<input name="username" required placeholder="@yourhandle"></label>
                    <label class="ibp-field">Profile URL<input name="profileUrl" placeholder="https://instagram.com/yourhandle"></label>
                    <label class="ibp-field">Followers / Subscribers<input name="followerCount" type="number" min="0" value="0"></label>
                    <div class="full" style="display:flex;gap:10px;align-items:center;flex-wrap:wrap">
                        <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">Save Handle</button>
                        <button type="button" id="ibp-oauth-hook-btn" class="ew-btn ew-btn-outline ew-btn-sm">Connect via OAuth</button>
                    </div>
                </form>
            </div>
            <div class="ibp-card-grid">
                ${(state.handles || []).length ? state.handles.map(h => `
                    <article class="ibp-card" style="padding:14px 16px">
                        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px">
                            <strong>${esc(h.platform)} · ${esc(h.username)}</strong>
                            <span class="ibp-pill" style="background:${h.verificationStatus === 'VERIFIED' ? '#dcfce7' : '#fef3c7'};color:${h.verificationStatus === 'VERIFIED' ? '#166534' : '#92400e'}">${esc(String(h.verificationStatus).replaceAll('_', ' '))}</span>
                        </div>
                        <div style="font-size:12.5px;color:#475569;margin-top:6px">Followers: <strong>${Number(h.followerCount || 0).toLocaleString('en-IN')}</strong></div>
                        ${h.profileUrl ? `<div style="font-size:12px;margin-top:4px"><a href="${esc(h.profileUrl)}" target="_blank" rel="noopener">Open Profile ↗</a></div>` : ''}
                        <div style="margin-top:10px"><button type="button" class="ew-btn ew-btn-outline ew-btn-sm" style="color:#be123c" data-ibp-del-handle="${h.id}">Remove</button></div>
                    </article>
                `).join('') : '<div class="ew-empty">No social handles added yet.</div>'}
            </div>
        `;
        $('#ibp-handle-form', body).onsubmit = async (e) => {
            e.preventDefault();
            const fd = Object.fromEntries(new FormData(e.target).entries());
            try {
                await api('/handles', { method: 'POST', body: JSON.stringify(fd) });
                showToast('Social handle saved!');
                await loadAll();
            } catch (err) { showToast(err.message, true); }
        };
        $('#ibp-oauth-hook-btn', body).onclick = async () => {
            const pf = $('#ibp-handle-form select[name="platform"]', body)?.value || 'INSTAGRAM';
            try {
                const res = await api(`/handles/oauth-status?platform=${encodeURIComponent(pf)}`);
                showToast(res.message);
            } catch (err) { showToast(err.message, true); }
        };
        $$('[data-ibp-del-handle]', body).forEach(b => b.onclick = async () => {
            try { await api(`/handles/${b.dataset.ibpDelHandle}`, { method: 'DELETE' }); await loadAll(); }
            catch (err) { showToast(err.message, true); }
        });
    }

    function renderAnalyticsTab(body) {
        const a = state.analytics || {};
        const monthly = Array.isArray(a.monthlyPerformance) ? a.monthlyPerformance : [];
        const platforms = Array.isArray(a.platformEngagement) ? a.platformEngagement : [];
        const maxViews = Math.max(1, ...monthly.map(m => Number(m.views || 0)));
        const maxPlatEng = Math.max(1, ...platforms.map(p => Number(p.engagement || 0)));

        body.innerHTML = `
            <div style="margin-bottom:12px"><span class="ibp-pill" style="background:#fef3c7;color:#92400e">Metrics Source: Self-Reported (Manual Updates)</span></div>
            <div class="ibp-kpi-grid">
                <div class="ibp-kpi-card"><div class="ibp-kpi-label">Published Posts</div><div class="ibp-kpi-val">${a.totalPublishedPosts || 0}</div></div>
                <div class="ibp-kpi-card"><div class="ibp-kpi-label">Views</div><div class="ibp-kpi-val">${Number(a.views || 0).toLocaleString('en-IN')}</div></div>
                <div class="ibp-kpi-card"><div class="ibp-kpi-label">Likes</div><div class="ibp-kpi-val">${Number(a.likes || 0).toLocaleString('en-IN')}</div></div>
                <div class="ibp-kpi-card"><div class="ibp-kpi-label">Comments</div><div class="ibp-kpi-val">${Number(a.comments || 0).toLocaleString('en-IN')}</div></div>
                <div class="ibp-kpi-card"><div class="ibp-kpi-label">Shares</div><div class="ibp-kpi-val">${Number(a.shares || 0).toLocaleString('en-IN')}</div></div>
                <div class="ibp-kpi-card"><div class="ibp-kpi-label">Reach</div><div class="ibp-kpi-val">${Number(a.reach || 0).toLocaleString('en-IN')}</div></div>
                <div class="ibp-kpi-card"><div class="ibp-kpi-label">Engagement Rate</div><div class="ibp-kpi-val">${a.engagementRate || 0}%</div></div>
            </div>
            <div class="ibp-form-grid">
                <div style="background:#fff;border:1px solid #e2e8f0;border-radius:14px;padding:16px">
                    <h3 style="margin:0 0 10px">Monthly Performance (Views)</h3>
                    ${monthly.length ? monthly.map(m => `
                        <div style="margin-bottom:8px;font-size:12.5px">
                            <div style="display:flex;justify-content:space-between"><span>${esc(m.month)}</span><strong>${Number(m.views || 0).toLocaleString('en-IN')} views</strong></div>
                            <div style="height:8px;background:#f1f5f9;border-radius:999px;overflow:hidden;margin-top:3px"><div style="height:100%;width:${Math.round((Number(m.views || 0) / maxViews) * 100)}%;background:linear-gradient(90deg,#e11d48,#f97316)"></div></div>
                        </div>
                    `).join('') : '<div class="ew-empty">Publish posts and log metrics to see monthly trends.</div>'}
                </div>
                <div style="background:#fff;border:1px solid #e2e8f0;border-radius:14px;padding:16px">
                    <h3 style="margin:0 0 10px">Platform-wise Engagement</h3>
                    ${platforms.map(p => `
                        <div style="margin-bottom:8px;font-size:12.5px">
                            <div style="display:flex;justify-content:space-between"><span>${esc(p.platform)} (${p.posts || 0} posts)</span><strong>${Number(p.engagement || 0).toLocaleString('en-IN')}</strong></div>
                            <div style="height:8px;background:#f1f5f9;border-radius:999px;overflow:hidden;margin-top:3px"><div style="height:100%;width:${Math.round((Number(p.engagement || 0) / maxPlatEng) * 100)}%;background:#2563eb"></div></div>
                        </div>
                    `).join('')}
                </div>
            </div>
        `;
    }

    function renderEarningsTab(body) {
        const e = state.earnings || {};
        const txs = Array.isArray(e.transactions) ? e.transactions : [];
        body.innerHTML = `
            <div class="ibp-kpi-grid">
                <div class="ibp-kpi-card"><div class="ibp-kpi-label">Total Earnings</div><div class="ibp-kpi-val">${money(e.totalEarnings)}</div></div>
                <div class="ibp-kpi-card"><div class="ibp-kpi-label">Pending Escrow / Payouts</div><div class="ibp-kpi-val" style="color:#d97706">${money(e.pendingEscrow)}</div></div>
                <div class="ibp-kpi-card"><div class="ibp-kpi-label">Completed Payments</div><div class="ibp-kpi-val" style="color:#059669">${money(e.completedPayments)}</div></div>
            </div>
            <div style="background:#fff;border:1px solid #e2e8f0;border-radius:14px;padding:16px;overflow-x:auto">
                <h3 style="margin:0 0 10px">Promotion &amp; Campaign Transactions</h3>
                ${txs.length ? `<table style="width:100%;border-collapse:collapse;font-size:13px">
                    <thead><tr style="border-bottom:1px solid #e2e8f0;text-align:left;color:#64748b;font-size:11.5px;text-transform:uppercase">
                        <th style="padding:8px">Reference</th><th style="padding:8px">Brand</th><th style="padding:8px">Campaign</th>
                        <th style="padding:8px">Amount</th><th style="padding:8px">Status</th><th style="padding:8px">Date</th>
                    </tr></thead>
                    <tbody>${txs.map(t => `<tr style="border-bottom:1px solid #f1f5f9">
                        <td style="padding:9px 8px"><code>${esc(t.reference)}</code></td>
                        <td style="padding:9px 8px"><strong>${esc(t.brandName)}</strong></td>
                        <td style="padding:9px 8px">${esc(t.campaignName)}</td>
                        <td style="padding:9px 8px"><strong>${money(t.amount)}</strong></td>
                        <td style="padding:9px 8px">${statusBadge(t.status)}</td>
                        <td style="padding:9px 8px">${esc(t.date || '—')}</td>
                    </tr>`).join('')}</tbody>
                </table>` : '<div class="ew-empty">No brand promotion payment records yet.</div>'}
            </div>
        `;
    }

    async function loadAll() {
        renderShell();
        try {
            const [summary, campaigns, promotions, handles, analytics, earnings] = await Promise.all([
                api('/summary'),
                api('/campaigns'),
                api(''),
                api('/handles'),
                api('/analytics'),
                api('/earnings')
            ]);
            state.summary = summary || {};
            state.campaigns = Array.isArray(campaigns) ? campaigns : [];
            state.promotions = Array.isArray(promotions) ? promotions : [];
            state.handles = Array.isArray(handles) ? handles : [];
            state.analytics = analytics || {};
            state.earnings = earnings || {};
            renderKpis();
            renderActiveTab();
        } catch (err) {
            showToast(err.message || 'Could not load Brand Promotions.', true);
        }
    }

    const bindTriggers = () => {
        document.querySelectorAll('[data-view="brand-promotions"], [data-goto-view="brand-promotions"]').forEach(el => {
            el.addEventListener('click', () => { setTimeout(loadAll, 50); });
        });
    };
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', bindTriggers);
    else bindTriggers();

    window.EWInfluencerPromotions = { load: loadAll };
})();
