(function () {
    'use strict';

    const ROOT_ID = 'adm-ad-pipeline-root';
    const RATE_STORAGE_KEY = 'ew_ad_rate_card';
    let currentFilter = 'ALL';
    let initialized = false;

    const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[c]));
    const inr = (v) => '₹' + Number(v || 0).toLocaleString('en-IN', { maximumFractionDigits: 2 });
    const valAttr = (v) => (v === null || v === undefined || v === '' || Number.isNaN(Number(v))) ? '' : String(v);

    const BILLING_MODEL_LABELS = {
        RUN_TIME_DAYS: 'By Run-Time (₹ / day)',
        TIME_SHIFT: 'By Time Shift (₹ / shift)',
        VIEWS_CPM: 'By Views (₹ / 1,000 Views)',
        CLICKS_CPC: 'By Clicks (₹ / click)',
        FULL_DAY_RUN: 'By Run-Time (₹ / day)',
        TIME_SHIFT_SLOT: 'By Time Shift (₹ / shift)',
        IMPRESSION_CPM: 'By Views (₹ / 1,000 Views)'
    };

    const TIME_SHIFT_LABELS = {
        MORNING: 'Morning (6 AM – 12 PM)',
        AFTERNOON: 'Afternoon (12 PM – 6 PM)',
        EVENING_PRIME: 'Evening Prime (6 PM – 12 AM)',
        NIGHT: 'Night (12 AM – 6 AM)'
    };

    function adminHeaders() {
        const jwt = sessionStorage.getItem('ew_admin_jwt') || localStorage.getItem('ew_admin_jwt') || '';
        const h = { 'Content-Type': 'application/json', 'X-EW-Portal-Role': 'ADMIN' };
        if (jwt) h.Authorization = 'Bearer ' + jwt;
        return h;
    }

    async function api(url, opts = {}) {
        const res = await fetch(url, { credentials: 'same-origin', ...opts, headers: { ...adminHeaders(), ...(opts.headers || {}) } });
        if (!res.ok) {
            let msg = 'Request failed (' + res.status + ')';
            try { const d = await res.json(); msg = d.message || d.detail || d.error || msg; } catch (_) {}
            throw new Error(msg);
        }
        return res.json();
    }

    function showToast(msg) {
        let t = document.getElementById('ew-toast');
        if (!t) {
            t = document.createElement('div');
            t.style.cssText = 'position:fixed;bottom:20px;right:20px;z-index:9999;background:#0f172a;color:#fff;padding:12px 18px;border-radius:10px;font-size:13px;font-weight:700;box-shadow:0 10px 30px rgba(0,0,0,.25);';
            document.body.appendChild(t);
        }
        t.textContent = msg;
        t.hidden = false;
        setTimeout(() => { t.hidden = true; }, 3500);
    }

    function parseSavedVal(v) {
        if (v === null || v === undefined || v === '') return null;
        const n = Number(v);
        return Number.isFinite(n) ? n : null;
    }

    function mirrorRateCard(rc) {
        try {
            const payload = {
                heroTopDaily: parseSavedVal(rc.heroTopDaily ?? rc.heroTopPerDay),
                heroTopStdShift: parseSavedVal(rc.heroTopStdShift),
                heroTopPrimeShift: parseSavedVal(rc.heroTopPrimeShift),
                heroTopCpm: parseSavedVal(rc.heroTopCpm ?? rc.heroTopPer1kViews),
                heroTopCpc: parseSavedVal(rc.heroTopCpc ?? rc.heroTopPerClick),
                midPageDaily: parseSavedVal(rc.midPageDaily ?? rc.midPagePerDay),
                midPageStdShift: parseSavedVal(rc.midPageStdShift),
                midPagePrimeShift: parseSavedVal(rc.midPagePrimeShift),
                midPageCpm: parseSavedVal(rc.midPageCpm ?? rc.midPagePer1kViews),
                midPageCpc: parseSavedVal(rc.midPageCpc ?? rc.midPagePerClick),
                ottPreRollDaily: parseSavedVal(rc.ottPreRollDaily ?? rc.ottPreRollPerDay),
                ottPreRollCpm: parseSavedVal(rc.ottPreRollCpm ?? rc.ottPreRollPer1kViews),
                ottPreRollCpc: parseSavedVal(rc.ottPreRollCpc ?? rc.ottPreRollPerClick),
                ottMidRollDaily: parseSavedVal(rc.ottMidRollDaily ?? rc.ottMidRollPerDay),
                ottMidRollCpm: parseSavedVal(rc.ottMidRollCpm ?? rc.ottMidRollPer1kViews),
                ottMidRollCpc: parseSavedVal(rc.ottMidRollCpc ?? rc.ottMidRollPerClick),
                updatedBy: rc.updatedBy || null,
                updatedAt: rc.updatedAt || new Date().toISOString()
            };
            localStorage.setItem(RATE_STORAGE_KEY, JSON.stringify(payload));
        } catch (_) {}
    }

    function statusBadge(st) {
        const s = String(st || '').toUpperCase();
        const map = {
            PENDING_APPROVAL: ['#fef3c7', '#92400e', 'Pending Approval'],
            PENDING_ADMIN_APPROVAL: ['#fef3c7', '#92400e', 'Pending Approval'],
            APPROVED_AWAITING_PAYMENT: ['#dbeafe', '#1d4ed8', 'Approved – Awaiting Payment'],
            QUOTE_SENT: ['#dbeafe', '#1d4ed8', 'Approved – Awaiting Payment'],
            PAID_AND_LIVE: ['#dcfce7', '#166534', 'LIVE'],
            LIVE: ['#dcfce7', '#166534', 'LIVE'],
            PAUSED: ['#e2e8f0', '#334155', 'Paused'],
            REJECTED: ['#fee2e2', '#991b1b', 'Rejected'],
            EXPIRED: ['#ffedd5', '#9a3412', 'Expired'],
            COMPLETED: ['#f1f5f9', '#475569', 'Completed']
        };
        const [bg, fg, label] = map[s] || ['#f1f5f9', '#475569', s];
        return `<span style="display:inline-block;padding:3px 9px;border-radius:999px;font-size:11px;font-weight:700;background:${bg};color:${fg};">${esc(label)}</span>`;
    }

    function slotLabel(slot) {
        return ({
            HERO_TOP_BANNER: 'Hero Top Banner',
            MID_PAGE_SPOTLIGHT: 'Mid-Page Spotlight',
            PRE_ROLL: 'OTT Pre-Roll Video',
            MID_ROLL: 'OTT Mid-Roll Video'
        })[slot] || slot;
    }

    function formatShifts(raw) {
        if (!raw) return '';
        return String(raw).split(',').map((s) => TIME_SHIFT_LABELS[s.trim()] || s.trim()).filter(Boolean).join(', ');
    }

    function brandInitials(name) {
        const parts = String(name || 'B').trim().split(/\s+/).filter(Boolean);
        return ((parts[0]?.[0] || 'B') + (parts[1]?.[0] || '')).toUpperCase();
    }

    function renderBrandAvatar(req, size = 26) {
        const logo = esc(req.brandLogoUrl || '');
        const init = esc(brandInitials(req.brandCompanyName));
        if (logo) {
            return `<img src="${logo}" alt="${esc(req.brandCompanyName || 'Brand')}" style="width:${size}px;height:${size}px;border-radius:999px;object-fit:cover;border:1px solid #cbd5e1;background:#fff;flex-shrink:0;" onerror="this.style.display='none';this.nextElementSibling.style.display='inline-flex';"><span style="display:none;width:${size}px;height:${size}px;border-radius:999px;background:#be123c;color:#fff;font-size:${Math.max(10, Math.round(size * 0.4))}px;font-weight:800;align-items:center;justify-content:center;flex-shrink:0;">${init}</span>`;
        }
        return `<span style="display:inline-flex;width:${size}px;height:${size}px;border-radius:999px;background:#be123c;color:#fff;font-size:${Math.max(10, Math.round(size * 0.4))}px;font-weight:800;align-items:center;justify-content:center;flex-shrink:0;">${init}</span>`;
    }

    function renderBannerFallbackBox(req) {
        const logo = esc(req.brandLogoUrl || '');
        const init = esc(brandInitials(req.brandCompanyName));
        return `<div class="adm-ad-logo-fallback" style="display:none;width:100%;height:130px;border-radius:10px;border:1px dashed #cbd5e1;background:linear-gradient(135deg,#f8fafc,#eef2ff);flex-direction:column;align-items:center;justify-content:center;gap:6px;padding:10px;box-sizing:border-box;">
            ${logo
                ? `<img src="${logo}" alt="Brand Logo" style="max-width:72px;max-height:72px;border-radius:12px;object-fit:contain;background:#fff;padding:4px;border:1px solid #e2e8f0;" onerror="this.style.display='none';">`
                : `<div style="width:52px;height:52px;border-radius:12px;background:#be123c;color:#fff;font-size:18px;font-weight:800;display:flex;align-items:center;justify-content:center;">${init}</div>`}
            <span style="font-size:10.5px;font-weight:800;color:#475569;background:#fff;border:1px solid #cbd5e1;padding:2px 8px;border-radius:999px;text-transform:uppercase;letter-spacing:.04em;">Brand Logo</span>
        </div>`;
    }

    function isLikelyVideoUrl(url, channel) {
        if (channel === 'OTT') return true;
        return /\.(mp4|mov|webm|m4v)(\?|$)/i.test(String(url || ''));
    }

    function renderCreativePreview(req) {
        const rawUrl = String(req.mediaUrl || '').trim();
        const url = esc(rawUrl);
        const isVid = isLikelyVideoUrl(rawUrl, req.adChannel);
        const looksLikePageUrl = /pinterest\.com\/pin|pin\.it|instagram\.com\/p\/|facebook\.com\//i.test(rawUrl);
        const bannerInner = (!rawUrl || isVid || looksLikePageUrl)
            ? renderBannerFallbackBox(req).replace('display:none;', 'display:flex;')
            : `<a href="${url}" target="_blank" rel="noopener noreferrer" style="display:block;">
                   <img src="${url}" alt="Banner preview" style="width:100%;height:130px;object-fit:cover;border-radius:10px;border:1px solid #e2e8f0;display:block;background:#f8fafc;" onerror="this.parentElement.style.display='none';this.parentElement.nextElementSibling.style.display='flex';">
               </a>${renderBannerFallbackBox(req)}`;

        const videoInner = isVid && rawUrl
            ? `<video src="${url}" controls preload="metadata" style="width:100%;height:130px;border-radius:10px;background:#000;display:block;object-fit:contain;"></video>
               <button type="button" class="ew-btn ew-btn-outline ew-btn-sm adm-ad-dl-video" data-video-url="${url}" data-video-name="${esc((req.requestCode || 'ad-creative') + '.mp4')}" style="margin-top:6px;width:100%;justify-content:center;font-size:11.5px;">⬇ Download Video</button>`
            : `<div style="width:100%;height:130px;border-radius:10px;border:1px dashed #cbd5e1;background:#f8fafc;display:flex;align-items:center;justify-content:center;font-size:11.5px;color:#64748b;text-align:center;padding:8px;box-sizing:border-box;">No video file attached</div>`;

        return `
            <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;min-width:0;">
                <div style="min-width:0;">
                    <div style="font-size:10.5px;font-weight:800;color:#64748b;text-transform:uppercase;margin-bottom:4px;">Banner Preview</div>
                    ${bannerInner}
                </div>
                <div style="min-width:0;">
                    <div style="font-size:10.5px;font-weight:800;color:#64748b;text-transform:uppercase;margin-bottom:4px;">Video Preview</div>
                    ${videoInner}
                </div>
            </div>`;
    }

    async function downloadVideoFile(url, fileName, btn) {
        const orig = btn.textContent;
        btn.disabled = true;
        btn.textContent = 'Downloading...';
        try {
            const res = await fetch(url);
            if (!res.ok) throw new Error('Direct fetch failed');
            const blob = await res.blob();
            const blobUrl = URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = blobUrl;
            a.download = fileName || 'ad-creative.mp4';
            document.body.appendChild(a);
            a.click();
            a.remove();
            setTimeout(() => URL.revokeObjectURL(blobUrl), 2000);
        } catch (_) {
            const a = document.createElement('a');
            a.href = url;
            a.download = fileName || 'ad-creative.mp4';
            a.target = '_blank';
            a.rel = 'noopener noreferrer';
            document.body.appendChild(a);
            a.click();
            a.remove();
        } finally {
            btn.disabled = false;
            btn.textContent = orig;
        }
    }

    function rateInput(label, name, val) {
        return `<label style="display:grid;gap:4px;font-size:12px;font-weight:700;color:#334155;">${label}
            <input name="${name}" type="number" step="0.01" min="0" value="${esc(valAttr(val))}" placeholder="Enter rate ₹" class="ew-input">
        </label>`;
    }

    async function loadAll() {
        const root = document.getElementById(ROOT_ID);
        if (!root) return;
        try {
            const [overview, rateCard, requests] = await Promise.all([
                api('/api/admin/ad-pipeline/overview'),
                api('/api/ads/rate-card'),
                api('/api/admin/ad-pipeline/requests?status=' + encodeURIComponent(currentFilter))
            ]);
            let merged = rateCard;
            try {
                const cached = JSON.parse(localStorage.getItem(RATE_STORAGE_KEY) || 'null');
                if (cached && (!rateCard.updatedAt || (cached.updatedAt && cached.updatedAt > rateCard.updatedAt))) {
                    merged = cached;
                }
            } catch (_) {}
            if (rateCard && rateCard.updatedAt) mirrorRateCard(rateCard);
            const badge = document.getElementById('admin-ad-pipeline-badge');
            if (badge) badge.textContent = String(overview.pendingCount || 0);
            render(root, overview, merged || {}, requests);
        } catch (err) {
            root.innerHTML = `<div style="padding:18px;border-radius:12px;background:#fef2f2;color:#991b1b;border:1px solid #fecaca;">Could not load Ad Pipeline: ${esc(err.message)}</div>`;
        }
    }

    function render(root, ov, rc, requests) {
        const kpiCard = (label, val, sub, color) => `
            <div style="background:#fff;border:1px solid #e2e8f0;border-radius:14px;padding:16px;box-shadow:0 1px 3px rgba(15,23,42,.04);">
                <div style="font-size:12px;font-weight:700;color:#64748b;text-transform:uppercase;letter-spacing:.04em;">${label}</div>
                <div style="font-size:26px;font-weight:800;color:${color};margin-top:6px;">${val}</div>
                <div style="font-size:12px;color:#64748b;margin-top:2px;">${sub}</div>
            </div>`;

        root.innerHTML = `
            <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(190px,1fr));gap:14px;margin-bottom:20px;">
                ${kpiCard('Pending Review', ov.pendingCount || 0, `${ov.quoteSentCount || 0} quote sent (awaiting pay)`, '#b45309')}
                ${kpiCard('Active Live Ads', ov.liveCount || 0, `${ov.pausedCount || 0} paused · ${ov.completedCount || 0} completed`, '#15803d')}
                ${kpiCard('Total Impressions', Number(ov.totalImpressions || 0).toLocaleString('en-IN'), `${Number(ov.totalCompletedViews || 0).toLocaleString('en-IN')} completed OTT views`, '#1d4ed8')}
                ${kpiCard('Total Ad Clicks', Number(ov.totalClicks || 0).toLocaleString('en-IN'), `Quoted/Booked: ${inr(ov.estimatedRevenueInr || 0)}`, '#be123c')}
            </div>

            <div style="background:#fff;border:1px solid #e2e8f0;border-radius:16px;padding:20px;margin-bottom:22px;box-shadow:0 2px 8px rgba(15,23,42,.04);">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;margin-bottom:14px;">
                    <div>
                        <h2 style="margin:0;font-size:18px;color:#0f172a;">Ad Pricing &amp; Rate Card Settings (INR ₹)</h2>
                        <p style="margin:4px 0 0;font-size:13px;color:#64748b;">No default prices are hardcoded. Every saved rate syncs live to the Brand Dashboard. Last updated by: <b id="adm-rc-updated-by">${esc(rc.updatedBy || 'Not configured yet')}</b></p>
                    </div>
                    <span id="adm-rc-status" style="font-size:12.5px;font-weight:700;color:#15803d;"></span>
                </div>
                <form id="adm-rc-form" style="display:grid;gap:18px;">
                    <div style="padding:14px;border-radius:12px;background:#fff1f2;border:1px solid #fecdd3;">
                        <div style="font-size:13.5px;font-weight:800;color:#be123c;margin-bottom:10px;">Homepage Ad Zones — Hero Top Banner</div>
                        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(190px,1fr));gap:12px;">
                            ${rateInput('By Views (₹ / 1,000 CPM)', 'heroTopCpm', rc.heroTopCpm ?? rc.heroTopPer1kViews)}
                            ${rateInput('By Clicks (₹ / click)', 'heroTopCpc', rc.heroTopCpc ?? rc.heroTopPerClick)}
                        </div>
                    </div>

                    <div style="padding:14px;border-radius:12px;background:#fdf4ff;border:1px solid #f0abfc;">
                        <div style="font-size:13.5px;font-weight:800;color:#86198f;margin-bottom:10px;">Homepage Ad Zones — Mid-Page Spotlight</div>
                        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(190px,1fr));gap:12px;">
                            ${rateInput('By Views (₹ / 1,000 CPM)', 'midPageCpm', rc.midPageCpm ?? rc.midPagePer1kViews)}
                            ${rateInput('By Clicks (₹ / click)', 'midPageCpc', rc.midPageCpc ?? rc.midPagePerClick)}
                        </div>
                    </div>

                    <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(280px,1fr));gap:14px;">
                        <div style="padding:14px;border-radius:12px;background:#eff6ff;border:1px solid #bfdbfe;">
                            <div style="font-size:13.5px;font-weight:800;color:#1d4ed8;margin-bottom:10px;">OTT Pre-Roll Video Ad (15s / 30s)</div>
                            <div style="display:grid;gap:10px;">
                                ${rateInput('By Views (₹ / 1,000 CPM)', 'ottPreRollCpm', rc.ottPreRollCpm ?? rc.ottPreRollPer1kViews)}
                                ${rateInput('By Clicks (₹ / click)', 'ottPreRollCpc', rc.ottPreRollCpc ?? rc.ottPreRollPerClick)}
                            </div>
                        </div>
                        <div style="padding:14px;border-radius:12px;background:#f5f3ff;border:1px solid #ddd6fe;">
                            <div style="font-size:13.5px;font-weight:800;color:#6d28d9;margin-bottom:10px;">OTT Mid-Roll Video Ad</div>
                            <div style="display:grid;gap:10px;">
                                ${rateInput('By Views (₹ / 1,000 CPM)', 'ottMidRollCpm', rc.ottMidRollCpm ?? rc.ottMidRollPer1kViews)}
                                ${rateInput('By Clicks (₹ / click)', 'ottMidRollCpc', rc.ottMidRollCpc ?? rc.ottMidRollPerClick)}
                            </div>
                        </div>
                    </div>

                    <div style="display:flex;justify-content:flex-end;">
                        <button type="submit" class="ew-btn ew-btn-primary">Save Rate Card Settings</button>
                    </div>
                </form>
            </div>

            <div style="background:#fff;border:1px solid #e2e8f0;border-radius:16px;padding:20px;box-shadow:0 2px 8px rgba(15,23,42,.04);">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;margin-bottom:14px;">
                    <div>
                        <h2 style="margin:0;font-size:18px;color:#0f172a;">Admin Ad Approval Queue &amp; Live Monitor</h2>
                        <p style="margin:4px 0 0;font-size:13px;color:#64748b;">Preview brand creatives, billing model, selected shifts/targets, and locked Estimated Total (₹).</p>
                    </div>
                    <div style="display:flex;gap:6px;flex-wrap:wrap;">
                        ${[
                            ['ALL', 'All'],
                            ['PENDING_APPROVAL', 'Pending'],
                            ['APPROVED_AWAITING_PAYMENT', 'Awaiting Pay'],
                            ['PAID_AND_LIVE', 'Live'],
                            ['PAUSED', 'Paused'],
                            ['REJECTED', 'Rejected'],
                            ['EXPIRED', 'Expired'],
                            ['COMPLETED', 'Completed']
                        ].map(([st, lbl]) => `
                            <button type="button" class="ew-btn ew-btn-sm ${currentFilter === st ? 'ew-btn-primary' : 'ew-btn-outline'}" data-ad-filter="${st}">
                                ${lbl}
                            </button>
                        `).join('')}
                    </div>
                </div>
                ${requests.length === 0 ? `<div style="padding:28px;text-align:center;color:#64748b;background:#f8fafc;border-radius:12px;">No ad requests in this filter.</div>` : `
                <div style="display:grid;gap:14px;">
                    ${requests.map((r) => {
                        const existingPrice = r.baseAmountInr != null ? Number(r.baseAmountInr) : (r.adminQuotedPriceInr != null ? Number(r.adminQuotedPriceInr) : '');
                        const isApproved = r.status === 'APPROVED_AWAITING_PAYMENT' || r.status === 'QUOTE_SENT' || r.status === 'PAID_AND_LIVE' || r.status === 'LIVE';
                        const canQuote = r.status === 'PENDING_APPROVAL' || r.status === 'PENDING_ADMIN_APPROVAL';
                        return `
                        <article style="border:1px solid #e2e8f0;border-radius:16px;padding:18px;background:#fff;display:grid;gap:14px;box-shadow:0 2px 8px rgba(15,23,42,.04);">
                            <div>${renderCreativePreview(r)}</div>
                            <div style="display:grid;grid-template-columns:minmax(0,1fr) 270px;gap:16px;align-items:start;border-top:1px solid #f1f5f9;padding-top:14px;">
                            <div style="min-width:0;">
                                <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:6px;">
                                    <span style="font-size:11px;font-weight:800;color:#64748b;font-family:monospace;">${esc(r.requestCode)}</span>
                                    ${statusBadge(r.status)}
                                    <span style="font-size:11px;font-weight:700;padding:2px 8px;border-radius:6px;background:#f1f5f9;color:#0f172a;">${esc(r.adChannel)} · ${esc(slotLabel(r.placementSlot))}</span>
                                </div>
                                <h3 style="margin:0 0 6px;font-size:16.5px;color:#0f172a;">${esc(r.campaignTitle)}</h3>
                                <div style="font-size:12.5px;color:#475569;margin-bottom:8px;display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                                    ${renderBrandAvatar(r, 26)}
                                    <span>Brand: <b>${esc(r.brandCompanyName || 'Brand')}</b> (${esc(r.brandEmail || '-')})</span>
                                </div>
                                ${(r.brandAbout || r.brandIndustry) ? `
                                <div style="margin:0 0 10px;padding:9px 12px;border-radius:10px;background:#f8fafc;border:1px solid #e2e8f0;font-size:12px;color:#334155;line-height:1.45;">
                                    <b style="color:#0f172a;">About Company:</b>
                                    ${r.brandIndustry ? `<span style="display:inline-block;margin-left:4px;padding:2px 8px;border-radius:999px;background:#eef2ff;color:#3730a3;font-size:10.5px;font-weight:700;">${esc(r.brandIndustry)}</span>` : ''}
                                    ${r.brandAbout ? `<div style="margin-top:4px;">${esc(r.brandAbout)}</div>` : ''}
                                </div>` : ''}
                                <div style="font-size:12.5px;color:#334155;display:grid;gap:4px;margin-bottom:8px;">
                                    <div>Billing Model: <b>${esc(BILLING_MODEL_LABELS[r.billingModel] || r.billingModel)}</b></div>
                                    ${r.preferredTimeShift ? `<div>Selected Time Shifts: <b>${esc(formatShifts(r.preferredTimeShift))}</b></div>` : ''}
                                    ${(r.billingModel === 'VIEWS_CPM' || r.billingModel === 'IMPRESSION_CPM') ? `<div>Target Views: <b>${Number(r.targetImpressions || r.quantity || 0).toLocaleString('en-IN')}</b></div>` : ''}
                                    ${r.billingModel === 'CLICKS_CPC' ? `<div>Target Clicks: <b>${Number(r.quantity || 0).toLocaleString('en-IN')}</b></div>` : ''}
                                    ${r.startDate ? `<div>Dates: <b>${esc(r.startDate)} → ${esc(r.endDate || r.startDate)}</b></div>` : ''}
                                    <div>Total Payable (incl. 18% GST): <b style="color:#be123c;">${inr(r.totalFeeInr || 0)}</b> <span style="color:#64748b;font-size:11.5px;">(Base ${inr(r.baseAmountInr ?? r.adminQuotedPriceInr ?? 0)} + GST ${inr(r.gstAmountInr || 0)})</span></div>
                                    ${r.razorpayPaymentId ? `<div>Razorpay Payment ID: <b style="font-family:monospace;color:#15803d;">${esc(r.razorpayPaymentId)}</b></div>` : ''}
                                </div>
                                <div style="font-size:12px;color:#475569;display:flex;gap:14px;flex-wrap:wrap;overflow-wrap:anywhere;">
                                    <span>CTA: <b>${esc(r.ctaText)}</b></span>
                                    <span>URL: <a href="${esc(r.destinationUrl)}" target="_blank" rel="noopener noreferrer" style="color:#2563eb;overflow-wrap:anywhere;">${esc(r.destinationUrl)}</a></span>
                                </div>
                                <div style="margin-top:10px;font-size:12px;color:#0f172a;background:#f8fafc;padding:6px 12px;border-radius:8px;display:inline-flex;gap:14px;flex-wrap:wrap;border:1px solid #e2e8f0;">
                                    <span>Impressions: <b>${Number(r.impressions || 0).toLocaleString('en-IN')}</b></span>
                                    <span>Completed Views: <b>${Number(r.completedViews || 0).toLocaleString('en-IN')}</b></span>
                                    <span>Clicks: <b>${Number(r.clicks || 0).toLocaleString('en-IN')}</b></span>
                                </div>
                                ${r.rejectionReason ? `<div style="margin-top:8px;font-size:12px;color:#991b1b;background:#fef2f2;padding:6px 10px;border-radius:8px;"><b>Rejection Reason:</b> ${esc(r.rejectionReason)}</div>` : ''}
                            </div>
                            <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:12px;padding:14px;display:grid;gap:8px;">
                                ${canQuote ? `
                                    <label style="display:grid;gap:4px;font-size:12px;font-weight:700;color:#334155;">Approved Campaign Price (₹)
                                        <input type="number" step="0.01" min="0.01" class="ew-input" data-quote-price="${r.id}" value="${esc(existingPrice)}" placeholder="Enter price ₹">
                                    </label>
                                    <label style="display:flex;align-items:center;gap:6px;font-size:12px;color:#334155;cursor:pointer;">
                                        <input type="checkbox" data-quote-gst="${r.id}" checked> Include 18% GST
                                    </label>
                                    <div style="font-size:12px;color:#0f172a;background:#fff;border:1px solid #e2e8f0;border-radius:8px;padding:7px 9px;">
                                        Total Payable: <b style="color:#be123c;" data-quote-total="${r.id}">${inr(r.totalFeeInr || 0)}</b>
                                    </div>
                                    <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-ad-approve="${r.id}" data-fallback-base="${esc(existingPrice || 0)}" style="justify-content:center;">✓ Approve</button>
                                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" style="color:#b91c1c;border-color:#fca5a5;justify-content:center;" data-ad-reject="${r.id}">✕ Reject (Reason)</button>
                                ` : `
                                    <div style="font-size:12px;color:#475569;">Final Campaign Price</div>
                                    <div style="font-size:20px;font-weight:800;color:#0f172a;">${r.totalFeeInr > 0 ? inr(r.totalFeeInr) : '—'}</div>
                                    ${r.includeGst ? `<div style="font-size:11px;color:#64748b;">Includes 18% GST (${inr(r.gstAmountInr || 0)})</div>` : ''}
                                    ${isApproved ? `<div style="margin-top:4px;padding:9px 12px;border-radius:10px;background:#dcfce7;color:#166534;font-size:13px;font-weight:800;text-align:center;border:1px solid #86efac;">✓ Approved</div>` : ''}
                                    ${(!isApproved && r.status !== 'REJECTED' && r.status !== 'COMPLETED' && r.status !== 'EXPIRED') ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" style="color:#b91c1c;border-color:#fca5a5;justify-content:center;" data-ad-reject="${r.id}">✕ Reject (Reason)</button>` : ''}
                                `}
                            </div>
                            </div>
                        </article>`;
                    }).join('')}
                </div>`}
            </div>
        `;

        root.querySelector('#adm-rc-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const fd = new FormData(e.target);
            const payload = {};
            fd.forEach((v, k) => {
                payload[k] = String(v).trim() === '' ? null : Number(v);
            });
            const stEl = root.querySelector('#adm-rc-status');
            try {
                const saved = await api('/api/ads/rate-card', { method: 'POST', body: JSON.stringify(payload) });
                mirrorRateCard(saved);
                if (stEl) {
                    stEl.style.color = '#15803d';
                    stEl.textContent = '✓ Rate card saved & synced live!';
                    setTimeout(() => { if (stEl) stEl.textContent = ''; }, 4000);
                }
                const byEl = root.querySelector('#adm-rc-updated-by');
                if (byEl) byEl.textContent = saved.updatedBy || 'Admin';
                showToast('Ad Rate Card saved & synced to Brand Dashboard');
            } catch (err) {
                if (stEl) { stEl.style.color = '#b91c1c'; stEl.textContent = err.message; }
            }
        });

        root.querySelectorAll('.adm-ad-dl-video').forEach((btn) => {
            btn.addEventListener('click', () => downloadVideoFile(btn.dataset.videoUrl, btn.dataset.videoName, btn));
        });

        root.querySelectorAll('[data-quote-price]').forEach((inp) => {
            const id = inp.dataset.quotePrice;
            const gstChk = root.querySelector(`[data-quote-gst="${id}"]`);
            const totalEl = root.querySelector(`[data-quote-total="${id}"]`);
            const calc = () => {
                const base = Math.max(0, Number(inp.value || 0));
                const total = gstChk && gstChk.checked ? base * 1.18 : base;
                if (totalEl) totalEl.textContent = inr(total);
            };
            inp.addEventListener('input', calc);
            if (gstChk) gstChk.addEventListener('change', calc);
            calc();
        });

        root.querySelectorAll('[data-ad-filter]').forEach((btn) => {
            btn.addEventListener('click', () => {
                currentFilter = btn.dataset.adFilter;
                loadAll();
            });
        });

        root.querySelectorAll('[data-ad-approve]').forEach((btn) => {
            btn.addEventListener('click', async () => {
                const id = btn.dataset.adApprove;
                const priceInp = root.querySelector(`[data-quote-price="${id}"]`);
                const gstChk = root.querySelector(`[data-quote-gst="${id}"]`);
                const quotedPriceInr = Number(priceInp?.value || btn.dataset.fallbackBase || 0);
                if (!quotedPriceInr || quotedPriceInr <= 0) {
                    alert('Please enter a valid Approved Campaign Price (₹).');
                    priceInp?.focus();
                    return;
                }
                const origTxt = btn.textContent;
                btn.disabled = true;
                btn.textContent = 'Approving...';
                try {
                    await api(`/api/admin/ad-pipeline/requests/${id}/approve`, {
                        method: 'POST',
                        body: JSON.stringify({
                            quotedPriceInr,
                            includeGst: gstChk ? Boolean(gstChk.checked) : true
                        })
                    });
                    try { localStorage.setItem('ew_ad_approval_sync', JSON.stringify({ requestId: id, status: 'APPROVED_AWAITING_PAYMENT', at: Date.now() })); } catch (_) {}
                    showToast('✓ Approved! Status updated on Brand Dashboard.');
                    await loadAll();
                } catch (err) {
                    alert('Approve for Payment failed: ' + err.message);
                    btn.disabled = false;
                    btn.textContent = origTxt;
                }
            });
        });

        root.querySelectorAll('[data-ad-reject]').forEach((btn) => {
            btn.addEventListener('click', async () => {
                const reason = window.prompt('Enter rejection reason for this ad request:');
                if (!reason || !reason.trim()) return;
                btn.disabled = true;
                try {
                    await api(`/api/admin/ad-pipeline/requests/${btn.dataset.adReject}/reject`, {
                        method: 'POST',
                        body: JSON.stringify({ reason: reason.trim() })
                    });
                    loadAll();
                } catch (err) {
                    alert('Reject failed: ' + err.message);
                    btn.disabled = false;
                }
            });
        });
    }

    function init() {
        if (initialized) return;
        initialized = true;
        document.addEventListener('click', (e) => {
            if (e.target.closest('[data-view="ad-pipeline"], [data-goto-view="ad-pipeline"]')) {
                loadAll();
            }
        });
        document.getElementById('adm-ad-refresh')?.addEventListener('click', loadAll);
        api('/api/admin/ad-pipeline/overview').then((ov) => {
            const b = document.getElementById('admin-ad-pipeline-badge');
            if (b) b.textContent = String(ov.pendingCount || 0);
        }).catch(() => {});
    }

    window.EW_ADMIN_AD_PIPELINE = { load: loadAll };
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();
