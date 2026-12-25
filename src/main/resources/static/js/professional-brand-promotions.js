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

    async function rawApi(url, opts = {}) {
        const jwt = sessionStorage.getItem('ew_pro_jwt') || sessionStorage.getItem('ew_actor_jwt') || sessionStorage.getItem('ew_jwt') || '';
        const isForm = opts.body instanceof FormData;
        const headers = Object.assign(
            isForm ? {} : { 'Content-Type': 'application/json' },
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

    async function api(path, opts = {}) {
        return rawApi(BASE + path, opts);
    }

    const state = {
        activeTab: 'posts', // posts | invitations | requests | calendar | handles | analytics | earnings
        statusFilter: 'ALL',
        platformFilter: 'ALL',
        invStatus: 'All',
        invCategory: 'ALL',
        invSearch: '',
        calMode: 'MONTH', // MONTH | WEEK
        calDate: new Date(),
        calPlatform: 'ALL',
        summary: {},
        requests: [],
        campaigns: [],
        promotions: [],
        handles: [],
        analytics: null,
        earnings: null
    };

    const STATUS_META = {
        DRAFT: { label: 'Draft', bg: '#f3e8e6', fg: '#5c3a36', bd: 'rgba(139, 26, 26, 0.22)' },
        PENDING: { label: 'Pending Review', bg: '#fef3c7', fg: '#92400e', bd: '#f59e0b' },
        SHORTLISTED: { label: 'Shortlisted', bg: '#fef3c7', fg: '#92400e', bd: '#f59e0b' },
        ACCEPTED: { label: 'Accepted', bg: '#dcfce7', fg: '#166534', bd: '#86efac' },
        HIRED: { label: 'Hired', bg: '#fee2e2', fg: '#991b1b', bd: '#fca5a5' },
        STARTED: { label: 'Promotion Started', bg: '#fee2e2', fg: '#991b1b', bd: '#fca5a5' },
        DECLINED: { label: 'Declined', bg: '#f3e8e6', fg: '#6b4440', bd: 'rgba(139, 26, 26, 0.20)' },
        PENDING_APPROVAL: { label: 'Pending Approval', bg: '#fef3c7', fg: '#92400e', bd: '#f59e0b' },
        CHANGES_REQUESTED: { label: 'Changes Requested', bg: '#ffedd5', fg: '#9a3412', bd: '#fb923c' },
        APPROVED: { label: 'Approved', bg: '#dcfce7', fg: '#166534', bd: '#86efac' },
        SCHEDULED: { label: 'Scheduled', bg: '#dbeafe', fg: '#1e40af', bd: '#93c5fd' },
        PUBLISHED: { label: 'Published', bg: '#dcfce7', fg: '#166534', bd: '#4ade80' },
        REJECTED: { label: 'Rejected', bg: '#fee2e2', fg: '#991b1b', bd: '#fca5a5' },
        COMPLETED: { label: 'Completed', bg: '#ede9fe', fg: '#5b21b6', bd: '#c4b5fd' }
    };

    function statusBadge(st) {
        const key = String(st || 'DRAFT').toUpperCase();
        const m = STATUS_META[key] || { label: key.replaceAll('_', ' '), bg: '#f3e8e6', fg: '#5c3a36', bd: 'rgba(139, 26, 26, 0.22)' };
        return `<span class="ibp-status-badge" style="display:inline-flex;align-items:center;padding:3px 9px;border-radius:999px;font-size:11px;font-weight:800;white-space:nowrap;background:${m.bg};color:${m.fg};border:1px solid ${m.bd}">${esc(m.label)}</span>`;
    }

    function showToast(msg, isErr = false) {
        const el = $('#ibp-toast');
        if (!el) return;
        el.textContent = msg;
        el.style.display = 'block';
        el.style.background = isErr ? '#fee2e2' : '#dcfce7';
        el.style.color = isErr ? '#991b1b' : '#166534';
        el.style.border = `1px solid ${isErr ? '#fca5a5' : '#86efac'}`;
        clearTimeout(el._t);
        el._t = setTimeout(() => { el.style.display = 'none'; }, 4200);
    }

    function ensureStyles() {
        if (document.getElementById('ibp-styles')) return;
        const st = document.createElement('style');
        st.id = 'ibp-styles';
        st.textContent = `
            .ibp-kpi-grid{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:12px;margin-bottom:14px}
            @media(max-width:860px){.ibp-kpi-grid{grid-template-columns:repeat(2,minmax(0,1fr))}}
            .ibp-kpi-card{background:#fffdf9;border:1px solid rgba(139,26,26,0.20);border-top:3px solid #b91c1c;border-radius:14px;padding:14px 16px;box-shadow:0 4px 12px rgba(139,26,26,0.06);transition:transform .14s ease,border-color .14s ease}
            .ibp-kpi-card:hover{transform:translateY(-1px);border-color:rgba(185,28,28,0.40)}
            .ibp-kpi-label{font-size:11px;font-weight:700;text-transform:uppercase;letter-spacing:.04em;color:#7c5652}
            .ibp-kpi-val{font-size:24px;font-weight:800;color:#6e1111;margin-top:4px}
            .ibp-tabs{display:flex;gap:6px;flex-wrap:wrap;margin-bottom:14px;padding:5px;background:#f9ebe0;border:1px solid rgba(139,26,26,0.18);border-radius:12px;width:fit-content;max-width:100%}
            .ibp-tab{border:0;background:transparent;color:#3d2422;padding:7px 12px;border-radius:8px;font-size:12.5px;font-weight:700;cursor:pointer;transition:background .14s ease,color .14s ease}
            .ibp-tab:hover{background:#fee2e2;color:#6e1111}
            .ibp-tab.active{background:#b91c1c;color:#ffffff;box-shadow:0 3px 10px rgba(139,26,26,0.22)}
            .ibp-card-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(300px,1fr));gap:14px}
            .ibp-card{background:#fffdf9;border:1px solid rgba(139,26,26,0.20);border-top:3px solid #b91c1c;border-radius:14px;overflow:hidden;display:flex;flex-direction:column;color:#1c100f;box-shadow:0 4px 12px rgba(139,26,26,0.06)}
            .ibp-card.is-boosted{border:1.5px solid #f59e0b;background:#fffbeb}
            .ibp-thumb{width:100%;height:165px;background:#f9ebe0;border-bottom:1px solid rgba(139,26,26,0.14);position:relative;overflow:hidden;display:flex;align-items:center;justify-content:center;color:#5c3a36}
            .ibp-thumb img,.ibp-thumb video{width:100%;height:100%;object-fit:cover}
            .ibp-card-body{padding:14px 16px;display:flex;flex-direction:column;gap:8px;flex:1;min-width:0;overflow-wrap:anywhere}
            .ibp-pill{display:inline-flex;align-items:center;padding:3px 9px;border-radius:999px;font-size:11px;font-weight:700;background:#fdf3e7;color:#6e1111;border:1px solid rgba(139,26,26,0.20)}
            .ibp-surface-box{background:#fffdf9;border:1px solid rgba(139,26,26,0.20);border-top:3px solid #b91c1c;border-radius:14px;padding:16px;color:#1c100f;box-shadow:0 4px 12px rgba(139,26,26,0.06)}
            .ibp-plat-subbox{padding:12px;background:#fffdf9;border:1px solid rgba(139,26,26,0.20);border-radius:10px}
            .ibp-plat-pill{display:inline-flex;align-items:center;gap:7px;padding:7px 13px;border-radius:999px;background:#fffdf9;border:1px solid rgba(139,26,26,0.24);font-weight:700;font-size:12.5px;color:#4a2c2a;cursor:pointer;transition:background .15s ease,border-color .15s ease,color .15s ease}
            .ibp-plat-pill input[type="checkbox"]{margin:0;accent-color:#b91c1c;cursor:pointer}
            .ibp-plat-pill:hover{border-color:#b91c1c;color:#8b1a1a}
            .ibp-plat-pill:has(input:checked){background:#fee2e2;border-color:#b91c1c;color:#8b1a1a}
            .ibp-modal-overlay{position:fixed;inset:0;background:rgba(45,24,22,0.56);backdrop-filter:blur(5px);-webkit-backdrop-filter:blur(5px);z-index:9995;display:flex;align-items:center;justify-content:center;padding:16px}
            .ibp-modal-overlay[hidden]{display:none}
            .ibp-modal{background:#fffdf9;border:1px solid rgba(139,26,26,0.22);border-top:4px solid #b91c1c;border-radius:16px;width:min(820px,100%);max-height:90vh;overflow-y:auto;padding:22px;color:#4a2c2a;box-shadow:0 24px 60px rgba(94,11,11,0.26)}
            .ibp-form-grid{display:grid;grid-template-columns:1fr 1fr;gap:12px}
            .ibp-form-grid .full{grid-column:1 / -1}
            .ibp-field{display:flex;flex-direction:column;gap:5px;font-size:12.5px;font-weight:700;color:#8b1a1a}
            .ibp-field input,.ibp-field select,.ibp-field textarea{padding:9px 11px;border:1px solid rgba(139,26,26,0.24);border-radius:9px;font-size:13px;font-family:inherit;font-weight:500;color:#1c100f;background:#ffffff}
            .ibp-cal-shell{padding:16px}
            .ibp-cal-toolbar{display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;margin-bottom:14px;padding-bottom:12px;border-bottom:1px solid rgba(139,26,26,0.14)}
            .ibp-cal-nav{display:flex;align-items:center;gap:8px;flex-wrap:wrap}
            .ibp-cal-month-label{min-width:158px;text-align:center;font-size:16px;font-weight:800;color:#6e1111}
            .ibp-cal-controls{display:flex;align-items:center;gap:10px;flex-wrap:wrap}
            .ibp-cal-select{padding:7px 12px;border:1px solid rgba(139,26,26,0.24);border-radius:9px;font-size:12.5px;font-weight:600;background:#ffffff;color:#1c100f;cursor:pointer}
            .ibp-cal-select:focus{outline:none;border-color:#b91c1c;box-shadow:0 0 0 2px rgba(185,28,28,0.14)}
            .ibp-cal-legend{display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:12px}
            .ibp-cal-legend-items{display:flex;align-items:center;gap:8px;flex-wrap:wrap}
            .ibp-cal-legend-pill{display:inline-flex;align-items:center;gap:6px;padding:4px 10px;border-radius:999px;font-size:11.5px;font-weight:700;background:#fdf3e7;border:1px solid rgba(139,26,26,0.18);color:#3d2422}
            .ibp-cal-dot{width:8px;height:8px;border-radius:50%;flex:none}
            .ibp-cal-dot.is-scheduled{background:#2563eb}
            .ibp-cal-dot.is-published{background:#16a34a}
            .ibp-cal-dot.is-today{background:#d97706}
            .ibp-cal-summary{font-size:12px;font-weight:700;color:#6e1111}
            .ibp-cal-scroll{overflow-x:auto;-webkit-overflow-scrolling:touch;padding-bottom:4px}
            .ibp-cal-board{min-width:640px}
            .ibp-cal-weekdays,.ibp-cal-grid{display:grid;grid-template-columns:repeat(7,minmax(0,1fr));gap:6px}
            .ibp-cal-weekdays{margin-bottom:6px}
            .ibp-cal-weekday{padding:7px 4px;border-radius:8px;background:#f9ebe0;border:1px solid rgba(139,26,26,0.14);text-align:center;font-size:11px;font-weight:800;text-transform:uppercase;letter-spacing:.05em;color:#6e1111}
            .ibp-cal-weekday.is-weekend{background:#fee2e2;color:#991b1b}
            .ibp-cal-cell{min-height:100px;min-width:0;overflow:hidden;background:#fffdf9;border:1px solid rgba(139,26,26,0.16);border-radius:10px;padding:8px;font-size:11.5px;display:flex;flex-direction:column;gap:5px;color:#1c100f;transition:border-color .14s ease,background .14s ease}
            .ibp-cal-cell:not(.is-empty):hover{border-color:#b91c1c;background:#fdf3e7}
            .ibp-cal-cell.is-weekend:not(.is-empty){background:#fdf8f3}
            .ibp-cal-cell.is-today{border-color:#d97706;box-shadow:inset 0 2.5px 0 0 #d97706;background:#fffbeb}
            .ibp-cal-cell.is-empty{background:#faf5f0;border-color:rgba(139,26,26,0.08);min-height:100px}
            .ibp-cal-cell-head{display:flex;align-items:center;justify-content:space-between;gap:4px}
            .ibp-cal-day-num{display:inline-flex;align-items:center;justify-content:center;min-width:22px;height:22px;padding:0 5px;border-radius:999px;font-size:11.5px;font-weight:800;color:#6e1111}
            .ibp-cal-cell.is-today .ibp-cal-day-num{background:#d97706;color:#ffffff}
            .ibp-cal-day-count{font-size:10px;font-weight:800;padding:1px 6px;border-radius:999px;background:#fee2e2;color:#991b1b;border:1px solid rgba(185,28,28,0.20)}
            .ibp-cal-ev-list{display:flex;flex-direction:column;gap:4px;min-width:0}
            .ibp-cal-ev{display:flex;align-items:center;gap:5px;width:100%;min-width:0;padding:4px 7px;border-radius:6px;font-size:11px;font-weight:700;cursor:pointer;border:1px solid transparent}
            .ibp-cal-ev:hover,.ibp-cal-ev:focus-visible{filter:brightness(0.96);outline:none}
            .ibp-cal-ev.is-scheduled{background:#dbeafe;color:#1e40af;border-color:#1d4ed8;border-left:3px solid #2563eb}
            .ibp-cal-ev.is-published{background:#dcfce7;color:#166534;border-color:#86efac;border-left:3px solid #16a34a}
            .ibp-cal-ev-time{font-size:10px;font-weight:800;opacity:0.9;flex:none}
            .ibp-cal-ev-title{overflow:hidden;text-overflow:ellipsis;white-space:nowrap;flex:1;min-width:0}
            .ibp-cal-empty-note{margin-top:12px;padding:10px 14px;border-radius:10px;background:#fdf3e7;border:1px dashed rgba(139,26,26,0.24);font-size:12.5px;color:#5c3a36;text-align:center}
            .ibp-warn-banner{padding:10px 12px;border-radius:10px;background:#fef3c7;border:1px solid #f59e0b;border-left:4px solid #d97706;color:#92400e;font-size:12.5px}
            @media(max-width:720px){.ibp-form-grid{grid-template-columns:1fr}.ibp-cal-shell{padding:12px}.ibp-cal-toolbar{flex-direction:column;align-items:stretch}.ibp-cal-nav{justify-content:space-between}.ibp-cal-controls{justify-content:space-between}.ibp-cal-select{width:100%}}
        `;
        document.head.appendChild(st);
    }

    function renderShell() {
        ensureStyles();
        const root = $('#influencer-brand-promotions-root');
        if (!root || root.dataset.init === '1') return;
        root.dataset.init = '1';
        root.innerHTML = `
            <div class="ew-page-header" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;margin-bottom:14px">
                <div>
                    <h1 style="margin:0">Brand Promotions</h1>
                    <p class="ew-page-subtitle" style="margin:4px 0 0">Manage brand invitations, requests, posts, calendar &amp; earnings.</p>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap">
                    <button type="button" id="ibp-refresh-btn" class="ew-btn ew-btn-outline ew-btn-sm">↻ Refresh</button>
                    <button type="button" id="ibp-new-btn" class="ew-btn ew-btn-primary ew-btn-sm">+ New Promotion</button>
                </div>
            </div>
            <div id="ibp-toast" style="display:none;padding:10px 14px;border-radius:10px;margin-bottom:14px;font-size:13px;font-weight:700"></div>
            <div id="ibp-plan-banner" class="ew-plan-quota-banner" hidden style="margin-bottom:14px;"></div>
            <div id="ibp-kpis" class="ibp-kpi-grid"></div>
            <div class="ibp-tabs" role="tablist">
                <button type="button" class="ibp-tab active" data-ibp-tab="posts">Posts</button>
                <button type="button" class="ibp-tab" data-ibp-tab="invitations">Invitations <span id="ibp-inv-tab-count"></span></button>
                <button type="button" class="ibp-tab" data-ibp-tab="requests">Requests <span id="ibp-req-tab-count"></span></button>
                <button type="button" class="ibp-tab" data-ibp-tab="calendar">Calendar</button>
                <button type="button" class="ibp-tab" data-ibp-tab="handles">Handles</button>
                <button type="button" class="ibp-tab" data-ibp-tab="analytics">Analytics</button>
                <button type="button" class="ibp-tab" data-ibp-tab="brand-videos">Videos</button>
                <button type="button" class="ibp-tab" data-ibp-tab="earnings">Earnings</button>
            </div>
            <div id="ibp-tab-body"></div>

            <!-- Add/Edit Promotion Modal -->
            <div id="ibp-promo-modal" class="ibp-modal-overlay" hidden>
                <div class="ibp-modal">
                    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px">
                        <h2 id="ibp-modal-title" style="margin:0">Add Promotional Post</h2>
                        <button type="button" id="ibp-modal-close" class="ew-btn ew-btn-outline ew-btn-sm">✕</button>
                    </div>
                    <div id="ibp-modal-feedback" class="ibp-warn-banner" hidden style="margin-bottom:14px;"></div>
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
                                <span id="ibp-media-status" style="font-size:11.5px;color:#6b4440"></span>
                            </div>
                            <div class="ibp-field">
                                <span>Custom Thumbnail (JPG, PNG)</span>
                                <input id="ibp-thumb-file" type="file" accept=".jpg,.jpeg,.png,.webp">
                                <input name="thumbnailUrl" placeholder="Or paste thumbnail URL" style="margin-top:4px">
                                <span id="ibp-thumb-status" style="font-size:11.5px;color:#6b4440"></span>
                            </div>
                            <div id="ibp-media-preview-box" class="full" hidden style="background:#f9ebe0;border:1px solid rgba(139,26,26,0.20);border-radius:10px;padding:10px;text-align:center"></div>

                            <label class="ibp-field full">Caption
                                <textarea name="caption" rows="2" placeholder="Write post caption..."></textarea>
                            </label>
                            <label class="ibp-field">Hashtags
                                <input name="hashtags" placeholder="#BrandCollab #Ad #Sponsored">
                            </label>
                            <label class="ibp-field">Schedule Date &amp; Time (optional)
                                <input name="scheduledAt" type="datetime-local">
                            </label>

                            <div class="ibp-field full" style="border:1px solid rgba(139,26,26,0.20);border-radius:12px;padding:14px;background:#f9ebe0">
                                <span style="margin-bottom:8px;color:#8b1a1a">Multi-Platform Distribution</span>
                                <div style="display:flex;gap:10px;flex-wrap:wrap;margin-bottom:10px">
                                    <label class="ibp-plat-pill"><input type="checkbox" class="ibp-plat-cb" value="instagram"> Instagram</label>
                                    <label class="ibp-plat-pill"><input type="checkbox" class="ibp-plat-cb" value="youtube"> YouTube</label>
                                    <label class="ibp-plat-pill"><input type="checkbox" class="ibp-plat-cb" value="facebook"> Facebook</label>
                                    <label class="ibp-plat-pill"><input type="checkbox" class="ibp-plat-cb" value="linkedin"> LinkedIn</label>
                                    <label class="ibp-plat-pill"><input type="checkbox" class="ibp-plat-cb" value="other"> Other</label>
                                </div>
                                <div id="ibp-plat-fields" style="display:grid;gap:10px"></div>
                            </div>
                        </div>
                        <div style="display:flex;justify-content:flex-end;gap:10px;flex-wrap:wrap;margin-top:16px">
                            <button type="button" id="ibp-save-draft-btn" class="ew-btn ew-btn-outline ew-btn-sm">Save as Draft</button>
                            <button type="button" id="ibp-submit-approval-btn" class="ew-btn ew-btn-primary ew-btn-sm">Submit for Brand Approval</button>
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
        $('#ibp-new-btn').onclick = () => {
            const pu = state.summary?.planUsage || window.EWProPlanSync?.getLimits?.();
            if (pu && Number(pu.promotionsLimit) >= 0 && Number(pu.promotionsUsed || 0) >= Number(pu.promotionsLimit)) {
                showToast(`Monthly promotions limit reached (${pu.promotionsUsed}/${pu.promotionsLimit}) on ${pu.planName || 'Free'}. Upgrade in Plans & Billing.`, true);
                return;
            }
            openPromoModal(null);
        };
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
        const pu = s.planUsage || window.EWProPlanSync?.getLimits?.();
        const planBanner = $('#ibp-plan-banner');
        const newBtn = $('#ibp-new-btn');
        if (pu && planBanner) {
            const pUsed = Number(pu.promotionsUsed || 0);
            const pLim = Number(pu.promotionsLimit ?? 2);
            const atCap = pLim >= 0 && pUsed >= pLim;
            planBanner.innerHTML = `
                <div class="ew-plan-banner-text">
                    <strong>${esc(pu.planName || 'Plan')}:</strong>
                    <span>${pLim < 0 ? `${pUsed} promotions used this month (Unlimited ★)` : `${pUsed} / ${pLim} monthly promotions used`}</span>
                    ${atCap ? '<span>&mdash; Monthly quota reached! Upgrade to add or accept more promotions.</span>' : ''}
                </div>
                ${(atCap || String(pu.tier || '').toUpperCase() !== 'PRO') ? '<button type="button" class="ew-btn ew-btn-outline ew-btn-xs" data-goto-view="plans">Upgrade Plan →</button>' : ''}`;
            planBanner.classList.toggle('is-limit-hit', atCap);
            planBanner.hidden = false;
            if (newBtn) newBtn.textContent = atCap ? '🔒 Quota Full — Upgrade' : '+ Add New Promotion';
        }
        const reqs = Array.isArray(state.requests) ? state.requests : [];
        const pendingReqCount = reqs.filter(r => String(r.status || '').toUpperCase() === 'REQUEST_SENT').length;
        const tabCnt = $('#ibp-req-tab-count');
        if (tabCnt) {
            tabCnt.textContent = reqs.length ? `(${pendingReqCount ? `${pendingReqCount} new / ` : ''}${reqs.length})` : '';
        }
        const onsiteInvs = window.EW_ONSITE_INF?.getItems?.() || [];
        const pendingInvCount = onsiteInvs.filter(i => ['SENT', 'VIEWED', 'SCHEDULED', 'NO_REPLY'].includes(String(i.status || '').toUpperCase())).length;
        const totalInvCount = onsiteInvs.length;
        const invCountEl = $('#ibp-inv-tab-count');
        if (invCountEl) {
            invCountEl.textContent = totalInvCount ? `(${pendingInvCount ? `${pendingInvCount} active / ` : ''}${totalInvCount})` : '';
        }
        const navBadge = document.getElementById('brand-promo-nav-badge');
        if (navBadge) {
            const totalPending = pendingReqCount + pendingInvCount;
            navBadge.textContent = String(totalPending);
            navBadge.hidden = totalPending === 0;
        }
        if (!box) return;
        const cards = [
            ['Invites & Requests', pendingInvCount + pendingReqCount || totalInvCount + reqs.length, '#6e1111', 'invitations'],
            ['My Posts', s.totalPromotions || 0, '#6e1111', 'posts'],
            ['Scheduled', s.scheduledPosts || 0, '#1d4ed8', 'calendar'],
            ['Published', s.publishedPromotions || 0, '#166534', 'posts']
        ];
        box.innerHTML = cards.map(([label, val, col, jumpTab]) => `
            <div class="ibp-kpi-card" data-ibp-kpi-jump="${jumpTab}" style="cursor:pointer;">
                <div class="ibp-kpi-label">${esc(label)}</div>
                <div class="ibp-kpi-val" style="color:${col}">${Number(val)}</div>
            </div>
        `).join('');
        $$('[data-ibp-kpi-jump]', box).forEach(el => {
            el.onclick = () => {
                const tabBtn = $(`.ibp-tab[data-ibp-tab="${el.dataset.ibpKpiJump}"]`);
                tabBtn?.click();
            };
        });
    }

    function renderActiveTab() {
        const body = $('#ibp-tab-body');
        if (!body) return;
        if (state.activeTab === 'posts') renderPostsTab(body);
        else if (state.activeTab === 'invitations') renderInvitationsTab(body);
        else if (state.activeTab === 'requests') renderRequestsTab(body);
        else if (state.activeTab === 'calendar') renderCalendarTab(body);
        else if (state.activeTab === 'handles') renderHandlesTab(body);
        else if (state.activeTab === 'analytics') renderAnalyticsTab(body);
        else if (state.activeTab === 'brand-videos') renderBrandVideosTab(body);
        else if (state.activeTab === 'earnings') renderEarningsTab(body);
    }

    async function renderBrandVideosTab(body) {
        body.innerHTML = '<div id="ibp-brand-videos-list" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:14px;"><div class="ew-empty">Loading brand promotional videos...</div></div>';
        if (window.EWBrandFollow && typeof window.EWBrandFollow.mountBrandVideosShowcase === 'function') {
            await window.EWBrandFollow.mountBrandVideosShowcase('ibp-brand-videos-list', { prioritizeFollowed: true });
            return;
        }
        try {
            const rows = await rawApi('/api/public/brand-videos');
            const box = document.getElementById('ibp-brand-videos-list');
            if (!box) return;
            if (!Array.isArray(rows) || !rows.length) {
                box.innerHTML = '<div class="ew-empty" style="grid-column:1/-1;">No brand promotional videos published yet.</div>';
                return;
            }
            box.innerHTML = rows.map(v => `
                <div class="ibp-card" style="padding:14px;">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                        <strong>${esc(v.title)}</strong>
                        <span style="font-size:0.75rem;color:#6e1111;font-weight:700;">${esc(v.brandName || 'Brand')}</span>
                    </div>
                    <div style="font-size:0.78rem;color:#5c3a36;margin-top:2px;">${esc(v.category || 'Brand Promo')}</div>
                    ${v.description ? `<p style="font-size:0.83rem;color:#5c3a36;margin:6px 0 0;">${esc(v.description)}</p>` : ''}
                    ${v.videoUrl ? `<video controls preload="metadata" style="width:100%;max-height:220px;border-radius:8px;background:#000;margin-top:8px;" src="${esc(v.videoUrl)}"></video>` : ''}
                </div>
            `).join('');
        } catch (err) {
            body.innerHTML = `<div class="ew-empty">${esc(err.message)}</div>`;
        }
    }

    function renderInvitationsTab(body) {
        const statuses = ['All', 'Pending', 'Accepted', 'On-site', 'Remote', 'Hybrid'];
        state.invMode = state.invMode || 'All';
        body.innerHTML = `
            <div class="ew-toolbar" style="margin-bottom:10px;">
                <input id="ibp-inv-search" class="ew-input ew-search-input" type="search" value="${esc(state.invSearch)}" placeholder="Search brand, project, city, or deliverables...">
                <select id="ibp-inv-cat" class="ew-select" aria-label="Filter by collaboration category">
                    <option value="ALL">All Categories</option>
                    <option value="PRODUCT_LAUNCH">Product Launch</option>
                    <option value="PRODUCT_REVIEW">Product Review / Unboxing</option>
                    <option value="EVENT_APPEARANCE">Event Appearance</option>
                    <option value="BRAND_COMMERCIAL">Brand Commercial / Ad Shoot</option>
                    <option value="GIVEAWAY_FESTIVE">Giveaway / Festive Campaign</option>
                    <option value="BRAND_AMBASSADORSHIP">Brand Ambassadorship</option>
                </select>
            </div>
            <div class="ew-chip-row" style="margin-bottom:14px;">
                ${statuses.map(st => {
                    const isActive = (['On-site', 'Remote', 'Hybrid'].includes(st) ? state.invMode === st : (state.invStatus === st && state.invMode === 'All'));
                    return `<button type="button" class="ew-chip ${isActive ? 'active' : ''}" data-ibp-inv-pill="${st}">${st}</button>`;
                }).join('')}
            </div>
            <div id="ibp-onsite-invitations-grid" class="ew-grid-2" style="margin-bottom:14px;"></div>
        `;
        const catSel = $('#ibp-inv-cat', body);
        if (catSel) {
            catSel.value = state.invCategory || 'ALL';
            catSel.onchange = () => {
                state.invCategory = catSel.value;
                drawInvGrid();
            };
        }
        const searchEl = $('#ibp-inv-search', body);
        if (searchEl) {
            searchEl.oninput = () => {
                state.invSearch = searchEl.value;
                drawInvGrid();
            };
        }
        $$('[data-ibp-inv-pill]', body).forEach(btn => {
            btn.onclick = () => {
                const val = btn.dataset.ibpInvPill;
                if (['On-site', 'Remote', 'Hybrid'].includes(val)) {
                    state.invMode = val;
                    state.invStatus = 'All';
                } else {
                    state.invMode = 'All';
                    state.invStatus = val;
                }
                $$('[data-ibp-inv-pill]', body).forEach(b => {
                    const v = b.dataset.ibpInvPill;
                    const active = ['On-site', 'Remote', 'Hybrid'].includes(v) ? state.invMode === v : (state.invStatus === v && state.invMode === 'All');
                    b.classList.toggle('active', active);
                });
                drawInvGrid();
            };
        });
        async function drawInvGrid() {
            const onsGrid = $('#ibp-onsite-invitations-grid', body);
            if (window.EW_ONSITE_INF?.refresh && onsGrid) {
                await window.EW_ONSITE_INF.refresh();
                window.EW_ONSITE_INF.renderCardsInto(onsGrid, {
                    status: state.invStatus,
                    mode: state.invMode,
                    category: state.invCategory,
                    search: state.invSearch
                });
            }
        }
        window.__ewRefreshBrandPromoKpis = renderKpis;
        drawInvGrid();
    }

    function renderRequestsTab(body) {
        const rows = Array.isArray(state.requests) ? state.requests : [];
        if (!rows.length) {
            body.innerHTML = '<div class="ew-empty">No direct promotion requests received from Brands yet. When a Brand invites you from Brand Promotions, it appears here so you can Accept and link your promotional post.</div>';
            return;
        }
        body.innerHTML = `
            <div style="margin-bottom:12px;font-size:13px;color:#5c3a36;">
                Accept a Brand promotion request below to unlock linked promotional post creation, submit drafts directly, or open <strong>+ Create Linked Promo Post</strong> for multi-platform scheduling &amp; metrics.
            </div>
            <div style="display:grid;gap:12px;">
                ${rows.map(r => {
                    const st = String(r.status || 'REQUEST_SENT').toUpperCase();
                    const paySt = String(r.paymentStatus || 'UNPAID').toUpperCase();
                    const payPillStyle = paySt === 'RELEASED'
                        ? 'background:#dcfce7;color:#166534;border-color:#86efac;'
                        : (paySt === 'ESCROW_FUNDED'
                            ? 'background:#dbeafe;color:#1e40af;border-color:#93c5fd;'
                            : 'background:#fdf3e7;color:#1c100f;border-color:rgba(139,26,26,0.20);');
                    return `
                    <article class="ibp-card ${r.isBoosted ? 'is-boosted' : ''}" data-ibp-req-id="${esc(r.id)}" style="padding:16px;">
                        <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:10px;">
                            <div style="min-width:220px;flex:1;">
                                <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;margin-bottom:6px;">
                                    ${r.isBoosted ? '<span class="ibp-pill" style="background:#fef3c7;color:#92400e;border-color:#f59e0b;font-weight:800;">★ URGENT FEATURED</span>' : ''}
                                    <span class="ibp-pill">${esc(st.replace(/_/g, ' '))}</span>
                                    <span class="ibp-pill" style="${payPillStyle}">${esc(paySt.replace(/_/g, ' '))}</span>
                                </div>
                                <strong style="font-size:15.5px;color:#6e1111;">${esc(r.campaignTitle)}</strong>
                                <span style="color:#6e1111;font-size:13px;"> &mdash; ${esc(r.brandName || 'Brand Partner')} (${esc(r.requestCode || '')})</span>
                                <div style="font-size:13px;color:#3d2422;margin-top:5px;">
                                    Deliverables: <b>${esc(r.deliverables)}</b> &bull; Offer: <b>${money(r.offerAmount)}</b> (${esc(r.offerType || '')})${r.targetLanguage ? ` &bull; ${esc(r.targetLanguage)}` : ''}
                                </div>
                                ${r.customBrief ? `<div style="font-size:12.5px;color:#5c3a36;margin-top:4px;">${esc(r.customBrief)}</div>` : ''}
                                ${r.mandatoryHashtags ? `<div style="font-size:12.5px;color:#b91c1c;margin-top:3px;"><b>Hashtags:</b> ${esc(r.mandatoryHashtags)}</div>` : ''}
                                ${r.revisionNotes ? `<div style="font-size:12.5px;color:#991b1b;margin-top:3px;"><b>Revision Note:</b> ${esc(r.revisionNotes)}</div>` : ''}
                                ${r.mediaKitUrl ? `<div style="font-size:12.5px;margin-top:4px;"><a href="${esc(r.mediaKitUrl)}" target="_blank" rel="noopener noreferrer">Open Media Kit / Brief ↗</a></div>` : ''}
                                ${r.draftUrl ? `<div style="font-size:12.5px;margin-top:3px;"><b>Draft Link:</b> <a href="${esc(r.draftUrl)}" target="_blank" rel="noopener noreferrer">${esc(r.draftUrl)} ↗</a></div>` : ''}
                                ${r.livePostUrl ? `<div style="font-size:12.5px;margin-top:3px;"><b>Live Post:</b> <a href="${esc(r.livePostUrl)}" target="_blank" rel="noopener noreferrer">${esc(r.livePostUrl)} ↗</a></div>` : ''}
                                ${r.contractExpiryDate ? `<div style="font-size:12.5px;margin-top:3px;"><b>Contract Expiry:</b> ${esc(r.contractExpiryDate)} ${r.contractExpired ? '<span style="color:#166534;font-weight:700;">(Expired · Delete Unlocked)</span>' : '<span style="color:#6e1111;font-weight:700;">(Active)</span>'}</div>` : ''}
                            </div>
                            <div style="display:flex;gap:8px;flex-wrap:wrap;">
                                ${st === 'REQUEST_SENT' ? `
                                    <button type="button" class="ew-btn ew-btn-primary ew-btn-sm ibp-req-resp" data-id="${r.id}" data-act="ACCEPT">Accept Request</button>
                                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm ibp-req-resp" style="border-color:#fca5a5;color:#b91c1c;" data-id="${r.id}" data-act="DECLINE">Decline</button>
                                ` : ''}
                                ${['ACCEPTED', 'CHANGES_REQUESTED', 'DRAFT_SUBMITTED', 'APPROVED_LIVE'].includes(st) ? `
                                    <button type="button" class="ew-btn ew-btn-primary ew-btn-sm ibp-req-new-post" data-id="${r.id}" data-title="${esc(r.campaignTitle || '')}" data-hashtags="${esc(r.mandatoryHashtags || '')}">+ Create Linked Promo Post</button>
                                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm ibp-req-sub" data-id="${r.id}" data-cur="${esc(r.draftUrl || '')}">Submit Direct Link</button>
                                ` : ''}
                                ${(r.draftUrl || r.livePostUrl) ? (r.canDeleteVideo
                                    ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm ibp-req-del" style="border-color:#fca5a5;color:#b91c1c;" data-id="${r.id}">Delete Promotion Video</button>`
                                    : `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" disabled>${esc(r.contractExpiryDate ? 'Delete Locked until ' + r.contractExpiryDate : 'Delete Locked (No Expiry)')}</button>`) : ''}
                            </div>
                        </div>
                    </article>`;
                }).join('')}
            </div>
        `;

        $$('.ibp-req-resp', body).forEach(btn => {
            btn.onclick = async () => {
                btn.disabled = true;
                try {
                    await rawApi(`/api/professional/brand-promotions/${btn.dataset.id}/respond`, {
                        method: 'POST',
                        body: JSON.stringify({ action: btn.dataset.act })
                    });
                    showToast(`Brand promotion request ${btn.dataset.act.toLowerCase()}ed.`);
                    await loadAll();
                    window.EWProPlanSync?.refresh?.();
                } catch (err) {
                    btn.disabled = false;
                    showToast(err.message, true);
                    if (/limit|upgrade|plan/i.test(err?.message || '')) window.EWProPlanSync?.handlePlanError?.(err);
                }
            };
        });

        $$('.ibp-req-new-post', body).forEach(btn => {
            btn.onclick = () => {
                openPromoModal(null, `PROMO_REQ:${btn.dataset.id}`, {
                    title: btn.dataset.title ? `${btn.dataset.title} — Promo Post` : '',
                    hashtags: btn.dataset.hashtags || ''
                });
            };
        });

        $$('.ibp-req-sub', body).forEach(btn => {
            btn.onclick = async () => {
                const draftUrl = prompt('Paste your Draft Video / Post Link:', btn.dataset.cur || 'https://drive.google.com/...');
                if (draftUrl === null) return;
                const livePostUrl = prompt('Live Post URL (optional if still in draft):', '') || '';
                try {
                    await rawApi(`/api/professional/brand-promotions/${btn.dataset.id}/submit-deliverable`, {
                        method: 'POST',
                        body: JSON.stringify({ draftUrl: draftUrl.trim(), livePostUrl: livePostUrl.trim() })
                    });
                    showToast('Brand promotion deliverable link submitted!');
                    await loadAll();
                } catch (err) { showToast(err.message, true); }
            };
        });

        $$('.ibp-req-del', body).forEach(btn => {
            btn.onclick = async () => {
                if (!confirm('Delete your promotion video link(s) for this expired contract?')) return;
                btn.disabled = true;
                try {
                    await rawApi(`/api/professional/brand-promotions/${btn.dataset.id}/video`, { method: 'DELETE' });
                    showToast('Promotion video removed.');
                    await loadAll();
                } catch (err) {
                    btn.disabled = false;
                    showToast(err.message, true);
                }
            };
        });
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
                <select id="ibp-pf-filter" style="padding:7px 10px;border:1px solid rgba(139,26,26,0.20);border-radius:8px;font-size:12.5px;background:#f9ebe0;color:#1c100f">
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
                            <div style="font-size:12.5px;color:#5c3a36">
                                <strong>${esc(p.brandName || 'Independent')}</strong> · ${esc(p.campaignName || 'Unlinked Promotion')}
                            </div>
                            <div style="display:flex;gap:5px;flex-wrap:wrap">
                                <span class="ibp-pill">${esc(p.category || 'Brand Reel')}</span>
                                ${plats.map(pl => `<span class="ibp-pill" style="background:#dbeafe;color:#1e40af;border-color:#93c5fd">${esc(pl)}</span>`).join('')}
                            </div>
                            <div style="font-size:12px;color:#5c3a36">
                                Uploaded: ${fmtDate(p.createdAt)} ${p.scheduledAt ? `· Scheduled: <b>${fmtDateTime(p.scheduledAt)}</b>` : ''}
                            </div>
                            ${p.livePostUrl ? `<div style="font-size:12px"><a href="${esc(p.livePostUrl)}" target="_blank" rel="noopener" style="color:#6e1111;font-weight:700">Live Post URL ↗</a></div>` : ''}
                            ${showFeedbackBox ? `<div class="ibp-warn-banner" style="margin-top:4px"><strong>Brand Requested Changes:</strong> ${esc(feedback)}</div>` : ''}
                            <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:auto;padding-top:8px;border-top:1px dashed rgba(139,26,26,0.20)">
                                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-ibp-preview="${p.id}">Preview</button>
                                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-ibp-edit="${p.id}">Edit</button>
                                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-ibp-history="${p.id}">History</button>
                                ${p.status === 'DRAFT' || p.status === 'CHANGES_REQUESTED' ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-ibp-submit="${p.id}">${p.status === 'CHANGES_REQUESTED' ? 'Resubmit' : 'Submit'}</button>` : ''}
                                ${p.status !== 'PUBLISHED' && p.status !== 'COMPLETED' ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-ibp-publish="${p.id}">Mark Published</button>` : ''}
                                ${p.status === 'PUBLISHED' || p.status === 'COMPLETED' ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-ibp-metrics="${p.id}">Metrics</button>` : ''}
                                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" style="border-color:#fca5a5;color:#b91c1c" data-ibp-del="${p.id}">Delete</button>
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
                return `<div data-plat-box="instagram" class="ibp-plat-subbox">
                    <strong style="font-size:12.5px;color:#be185d">Instagram</strong>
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
                return `<div data-plat-box="youtube" class="ibp-plat-subbox">
                    <strong style="font-size:12.5px;color:#b91c1c">YouTube</strong>
                    <div class="ibp-form-grid" style="margin-top:6px">
                        <label class="ibp-field">Channel Name<input data-pf="channelName" value="${esc(cur.channelName || '')}" placeholder="Channel name"></label>
                        <label class="ibp-field">Video Title<input data-pf="videoTitle" value="${esc(cur.videoTitle || '')}" placeholder="YouTube video title"></label>
                        <label class="ibp-field">Video URL<input data-pf="videoUrl" value="${esc(cur.videoUrl || '')}" placeholder="https://youtube.com/watch?v=..."></label>
                        <label class="ibp-field">Description<input data-pf="description" value="${esc(cur.description || '')}" placeholder="Video description"></label>
                    </div>
                </div>`;
            }
            const label = pl.charAt(0).toUpperCase() + pl.slice(1);
            return `<div data-plat-box="${pl}" class="ibp-plat-subbox">
                <strong style="font-size:12.5px;color:#1d4ed8">${label}</strong>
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

    function openPromoModal(p, prefillCampaignKey = null, defaults = null) {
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
        } else if (prefillCampaignKey) {
            sel.value = prefillCampaignKey;
            sel.dispatchEvent(new Event('change'));
            if (defaults?.title) form.elements.title.value = defaults.title;
            if (defaults?.hashtags) form.elements.hashtags.value = defaults.hashtags;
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
            ${p.brandFeedback ? `<div class="ibp-warn-banner" style="margin-bottom:12px;font-size:13px"><strong>Brand Feedback:</strong> ${esc(p.brandFeedback)}</div>` : ''}
            <div style="display:grid;gap:8px;max-height:300px;overflow-y:auto">
                ${hist.length ? hist.slice().reverse().map(h => `
                    <div style="padding:10px;border:1px solid rgba(139,26,26,0.20);background:#fdf3e7;border-radius:10px;font-size:12.5px">
                        <div style="display:flex;justify-content:space-between;gap:8px">
                            <strong>${esc(String(h.status || '').replaceAll('_', ' '))}</strong>
                            <span style="color:#6e1111">${fmtDateTime(h.timestamp)}</span>
                        </div>
                        <div style="margin-top:4px">${esc(h.note || '')}</div>
                        <div style="font-size:11.5px;color:#5c3a36;margin-top:2px">By: ${esc(h.actor || 'System')}</div>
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
            <div style="margin-bottom:10px"><span class="ibp-pill" style="background:#fef3c7;color:#92400e;border-color:#f59e0b">Self-Reported Metrics</span></div>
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
        const now = new Date();
        const todayStr = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
        const monthPrefix = `${year}-${String(month + 1).padStart(2, '0')}`;

        const calEvents = (state.promotions || []).filter(p => {
            const st = String(p.status || '').toUpperCase();
            if (st !== 'SCHEDULED' && st !== 'PUBLISHED') return false;
            if (state.calPlatform !== 'ALL' && !(p.enabledPlatforms || []).includes(state.calPlatform)) return false;
            return Boolean(p.scheduledAt || p.publishedAt);
        });

        const monthEvents = calEvents.filter(ev => String(ev.scheduledAt || ev.publishedAt).slice(0, 7) === monthPrefix);
        const schedCount = monthEvents.filter(ev => String(ev.status || '').toUpperCase() === 'SCHEDULED').length;
        const pubCount = monthEvents.filter(ev => String(ev.status || '').toUpperCase() === 'PUBLISHED').length;

        const fmtShortTime = (raw) => {
            if (!raw || String(raw).length < 16) return '';
            const d = new Date(String(raw).replace(' ', 'T'));
            if (Number.isNaN(d.getTime())) return '';
            return d.toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit', hour12: true });
        };

        const dayCells = [];
        for (let i = 0; i < firstDow; i++) {
            dayCells.push('<div class="ibp-cal-cell is-empty" aria-hidden="true"></div>');
        }
        for (let d = 1; d <= daysInMonth; d++) {
            const dateStr = `${year}-${String(month + 1).padStart(2, '0')}-${String(d).padStart(2, '0')}`;
            const dow = (firstDow + d - 1) % 7;
            const isWeekend = dow === 0 || dow === 6;
            const isToday = dateStr === todayStr;
            const dayEvs = calEvents.filter(ev => String(ev.scheduledAt || ev.publishedAt).slice(0, 10) === dateStr);
            const cellCls = ['ibp-cal-cell', isWeekend ? 'is-weekend' : '', isToday ? 'is-today' : ''].filter(Boolean).join(' ');
            dayCells.push(`<div class="${cellCls}">
                <div class="ibp-cal-cell-head">
                    <span class="ibp-cal-day-num">${d}</span>
                    ${dayEvs.length ? `<span class="ibp-cal-day-count">${dayEvs.length}</span>` : ''}
                </div>
                <div class="ibp-cal-ev-list">
                    ${dayEvs.map(ev => {
                        const isPub = String(ev.status || '').toUpperCase() === 'PUBLISHED';
                        const timeLabel = fmtShortTime(ev.scheduledAt || ev.publishedAt);
                        return `<div class="ibp-cal-ev ${isPub ? 'is-published' : 'is-scheduled'}" role="button" tabindex="0" data-cal-ev="${ev.id}" title="${esc(ev.title)}${timeLabel ? ' • ' + esc(timeLabel) : ''} (${esc(ev.status)})">
                            ${timeLabel ? `<span class="ibp-cal-ev-time">${esc(timeLabel)}</span>` : ''}
                            <span class="ibp-cal-ev-title">${esc(ev.title)}</span>
                        </div>`;
                    }).join('')}
                </div>
            </div>`);
        }
        const trailingEmpty = (7 - ((firstDow + daysInMonth) % 7)) % 7;
        for (let i = 0; i < trailingEmpty; i++) {
            dayCells.push('<div class="ibp-cal-cell is-empty" aria-hidden="true"></div>');
        }

        const monthLabel = base.toLocaleDateString('en-US', { month: 'long', year: 'numeric' });
        body.innerHTML = `
            <div class="ibp-surface-box ibp-cal-shell">
                <div class="ibp-cal-toolbar">
                    <div class="ibp-cal-nav">
                        <button type="button" id="ibp-cal-prev" class="ew-btn ew-btn-outline ew-btn-sm" aria-label="Previous month">&larr;</button>
                        <strong class="ibp-cal-month-label">${esc(monthLabel)}</strong>
                        <button type="button" id="ibp-cal-next" class="ew-btn ew-btn-outline ew-btn-sm" aria-label="Next month">&rarr;</button>
                        <button type="button" id="ibp-cal-today" class="ew-btn ew-btn-outline ew-btn-sm">Today</button>
                    </div>
                    <div class="ibp-cal-controls">
                        <select id="ibp-cal-pf" class="ibp-cal-select" aria-label="Filter calendar by platform">
                            <option value="ALL" ${state.calPlatform === 'ALL' ? 'selected' : ''}>All Platforms</option>
                            <option value="INSTAGRAM" ${state.calPlatform === 'INSTAGRAM' ? 'selected' : ''}>Instagram</option>
                            <option value="YOUTUBE" ${state.calPlatform === 'YOUTUBE' ? 'selected' : ''}>YouTube</option>
                            <option value="FACEBOOK" ${state.calPlatform === 'FACEBOOK' ? 'selected' : ''}>Facebook</option>
                            <option value="LINKEDIN" ${state.calPlatform === 'LINKEDIN' ? 'selected' : ''}>LinkedIn</option>
                            <option value="OTHER" ${state.calPlatform === 'OTHER' ? 'selected' : ''}>Other</option>
                        </select>
                    </div>
                </div>
                <div class="ibp-cal-legend">
                    <div class="ibp-cal-legend-items">
                        <span class="ibp-cal-legend-pill"><span class="ibp-cal-dot is-scheduled"></span> Scheduled</span>
                        <span class="ibp-cal-legend-pill"><span class="ibp-cal-dot is-published"></span> Published</span>
                        <span class="ibp-cal-legend-pill"><span class="ibp-cal-dot is-today"></span> Today</span>
                    </div>
                    <div class="ibp-cal-summary">${schedCount} Scheduled &bull; ${pubCount} Published</div>
                </div>
                <div class="ibp-cal-scroll">
                    <div class="ibp-cal-board">
                        <div class="ibp-cal-weekdays">
                            <div class="ibp-cal-weekday is-weekend">Sun</div>
                            <div class="ibp-cal-weekday">Mon</div>
                            <div class="ibp-cal-weekday">Tue</div>
                            <div class="ibp-cal-weekday">Wed</div>
                            <div class="ibp-cal-weekday">Thu</div>
                            <div class="ibp-cal-weekday">Fri</div>
                            <div class="ibp-cal-weekday is-weekend">Sat</div>
                        </div>
                        <div class="ibp-cal-grid">${dayCells.join('')}</div>
                    </div>
                </div>
                ${monthEvents.length === 0 ? `<div class="ibp-cal-empty-note">No scheduled or published promotions in ${esc(monthLabel)}${state.calPlatform !== 'ALL' ? ' for ' + esc(state.calPlatform) : ''}. Schedule an approved post or click <strong>+ Add New Promotion</strong>.</div>` : ''}
            </div>
        `;
        $('#ibp-cal-prev', body).onclick = () => { state.calDate = new Date(year, month - 1, 1); renderCalendarTab(body); };
        $('#ibp-cal-next', body).onclick = () => { state.calDate = new Date(year, month + 1, 1); renderCalendarTab(body); };
        $('#ibp-cal-today', body).onclick = () => { state.calDate = new Date(); renderCalendarTab(body); };
        $('#ibp-cal-pf', body).onchange = (e) => { state.calPlatform = e.target.value; renderCalendarTab(body); };
        $$('[data-cal-ev]', body).forEach(el => {
            const openEv = () => {
                const p = state.promotions.find(x => String(x.id) === el.dataset.calEv);
                if (p) openScheduleRescheduleModal(p);
            };
            el.onclick = openEv;
            el.onkeydown = (e) => {
                if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault();
                    openEv();
                }
            };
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
            <div class="ibp-surface-box" style="margin-bottom:16px">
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
                            <span class="ibp-pill" style="background:${h.verificationStatus === 'VERIFIED' ? '#dcfce7' : '#fef3c7'};color:${h.verificationStatus === 'VERIFIED' ? '#166534' : '#92400e'};border-color:${h.verificationStatus === 'VERIFIED' ? '#86efac' : '#f59e0b'}">${esc(String(h.verificationStatus).replaceAll('_', ' '))}</span>
                        </div>
                        <div style="font-size:12.5px;color:#5c3a36;margin-top:6px">Followers: <strong>${Number(h.followerCount || 0).toLocaleString('en-IN')}</strong></div>
                        ${h.profileUrl ? `<div style="font-size:12px;margin-top:4px"><a href="${esc(h.profileUrl)}" target="_blank" rel="noopener">Open Profile ↗</a></div>` : ''}
                        <div style="margin-top:10px"><button type="button" class="ew-btn ew-btn-outline ew-btn-sm" style="border-color:#fca5a5;color:#b91c1c" data-ibp-del-handle="${h.id}">Remove</button></div>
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
            <div style="margin-bottom:12px"><span class="ibp-pill" style="background:#fef3c7;color:#92400e;border-color:#f59e0b">Metrics Source: Self-Reported (Manual Updates)</span></div>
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
                <div class="ibp-surface-box">
                    <h3 style="margin:0 0 10px">Monthly Performance (Views)</h3>
                    ${monthly.length ? monthly.map(m => `
                        <div style="margin-bottom:8px;font-size:12.5px">
                            <div style="display:flex;justify-content:space-between"><span>${esc(m.month)}</span><strong>${Number(m.views || 0).toLocaleString('en-IN')} views</strong></div>
                            <div style="height:8px;background:#fdf3e7;border-radius:999px;overflow:hidden;margin-top:3px"><div style="height:100%;width:${Math.round((Number(m.views || 0) / maxViews) * 100)}%;background:linear-gradient(90deg,#dc2626,#f59e0b)"></div></div>
                        </div>
                    `).join('') : '<div class="ew-empty">Publish posts and log metrics to see monthly trends.</div>'}
                </div>
                <div class="ibp-surface-box">
                    <h3 style="margin:0 0 10px">Platform-wise Engagement</h3>
                    ${platforms.map(p => `
                        <div style="margin-bottom:8px;font-size:12.5px">
                            <div style="display:flex;justify-content:space-between"><span>${esc(p.platform)} (${p.posts || 0} posts)</span><strong>${Number(p.engagement || 0).toLocaleString('en-IN')}</strong></div>
                            <div style="height:8px;background:#fdf3e7;border-radius:999px;overflow:hidden;margin-top:3px"><div style="height:100%;width:${Math.round((Number(p.engagement || 0) / maxPlatEng) * 100)}%;background:linear-gradient(90deg,#3b82f6,#60a5fa)"></div></div>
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
                <div class="ibp-kpi-card"><div class="ibp-kpi-label">Pending Escrow / Payouts</div><div class="ibp-kpi-val" style="color:#6e1111">${money(e.pendingEscrow)}</div></div>
                <div class="ibp-kpi-card"><div class="ibp-kpi-label">Completed Payments</div><div class="ibp-kpi-val" style="color:#166534">${money(e.completedPayments)}</div></div>
            </div>
            <div class="ibp-surface-box" style="overflow-x:auto">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;margin-bottom:10px">
                    <h3 style="margin:0">Promotion &amp; Campaign Transactions</h3>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-goto-view="my-payments">Open Unified Ledger (My Payments) &rarr;</button>
                </div>
                ${txs.length ? `<table class="ibp-tx-table" style="width:100%;border-collapse:collapse;font-size:13px">
                    <thead><tr style="border-bottom:1px solid rgba(139,26,26,0.20);text-align:left;color:#6e1111;font-size:11.5px;text-transform:uppercase">
                        <th style="padding:8px">Reference</th><th style="padding:8px">Brand</th><th style="padding:8px">Campaign</th>
                        <th style="padding:8px">Amount</th><th style="padding:8px">Status</th><th style="padding:8px">Date</th>
                    </tr></thead>
                    <tbody>${txs.map(t => `<tr style="border-bottom:1px solid rgba(139,26,26,0.14)">
                        <td style="padding:9px 8px"><code style="color:#6e1111">${esc(t.reference)}</code></td>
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
            const [summary, campaigns, promotions, handles, analytics, earnings, requests] = await Promise.all([
                api('/summary').catch(() => state.summary || {}),
                api('/campaigns').catch(() => state.campaigns || []),
                api('').catch(() => state.promotions || []),
                api('/handles').catch(() => state.handles || []),
                api('/analytics').catch(() => state.analytics || {}),
                api('/earnings').catch(() => state.earnings || {}),
                rawApi('/api/professional/brand-promotions').catch(() => state.requests || []),
                window.EW_ONSITE_INF?.refresh?.().catch(() => [])
            ]);
            state.summary = summary || {};
            state.campaigns = Array.isArray(campaigns) ? campaigns : [];
            state.promotions = Array.isArray(promotions) ? promotions : [];
            state.handles = Array.isArray(handles) ? handles : [];
            state.analytics = analytics || {};
            state.earnings = earnings || {};
            state.requests = Array.isArray(requests) ? requests : [];
            renderKpis();
            renderActiveTab();
            window.EWProPlanSync?.refresh?.();
        } catch (err) {
            showToast(err.message || 'Could not load Brand Promotions.', true);
        }
    }

    window.EWInfluencerPromotions = {
        load: loadAll,
        onBrandInvitationsUpdated: () => {
            if ($('#influencer-brand-promotions-root')?.dataset.init === '1') {
                renderKpis();
                if (state.activeTab === 'invitations') renderActiveTab();
            }
        },
        openInvitationsTab: async () => {
            state.activeTab = 'invitations';
            renderShell();
            $$('.ibp-tab').forEach(b => b.classList.toggle('active', b.dataset.ibpTab === 'invitations'));
            await loadAll();
            $$('.ibp-tab').forEach(b => b.classList.toggle('active', b.dataset.ibpTab === 'invitations'));
        },
        openRequestsTab: async () => {
            state.activeTab = 'requests';
            await loadAll();
            $$('.ibp-tab').forEach(b => b.classList.toggle('active', b.dataset.ibpTab === 'requests'));
        },
        openRequest: async (refId, notif) => {
            state.activeTab = 'requests';
            renderShell();
            await loadAll();
            $$('.ibp-tab').forEach(b => b.classList.toggle('active', b.dataset.ibpTab === 'requests'));
            const msg = String(notif?.message || notif?.title || '');
            const code = (msg.match(/\b(BPR-[A-Z0-9]+)\b/i) || [])[1] || '';
            const quoted = (msg.match(/["“']([^"“']{3,90})["”']/) || [])[1] || '';
            const cards = Array.from(document.querySelectorAll('#ibp-tab-body [data-ibp-req-id]'));
            const match = (refId ? cards.find((c) => c.dataset.ibpReqId === String(refId)) : null)
                || (code ? cards.find((c) => c.textContent.toLowerCase().includes(code.toLowerCase())) : null)
                || (quoted ? cards.find((c) => c.textContent.toLowerCase().includes(quoted.toLowerCase())) : null)
                || cards[0];
            if (match && window.EWHighlightElement) window.EWHighlightElement(match);
        }
    };

    const bindTriggers = () => {
        document.querySelectorAll('[data-view="brand-promotions"], [data-goto-view="brand-promotions"]').forEach(el => {
            el.addEventListener('click', () => { setTimeout(loadAll, 50); });
        });
    };
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', bindTriggers);
    else bindTriggers();
})();
