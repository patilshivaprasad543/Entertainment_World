(function () {
    'use strict';

    const ROOT_ID = 'brand-ad-pipeline-root';
    const RATE_STORAGE_KEY = 'ew_ad_rate_card';
    let currentBrandId = 1;
    let liveRateCard = null;
    let pollTimer = null;
    let syncWired = false;
    let activePriceUpdater = null;

    const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[c]));
    const inr = (v) => '₹' + Number(v || 0).toLocaleString('en-IN', { maximumFractionDigits: 2 });

    const BILLING_MODEL_LABELS = {
        RUN_TIME_DAYS: 'By Run-Time (₹ / day)',
        TIME_SHIFT: 'By Time Shift (₹ / shift)',
        VIEWS_CPM: 'By Views (₹ / 1,000 Views)',
        CLICKS_CPC: 'By Clicks (₹ / click)',
        FULL_DAY_RUN: 'By Run-Time (₹ / day)',
        TIME_SHIFT_SLOT: 'By Time Shift (₹ / shift)',
        IMPRESSION_CPM: 'By Views (₹ / 1,000 Views)'
    };

    const TIME_SHIFT_META = [
        { key: 'MORNING', label: 'Morning Shift (6:00 AM – 12:00 PM)', type: 'std' },
        { key: 'AFTERNOON', label: 'Afternoon Shift (12:00 PM – 6:00 PM)', type: 'std' },
        { key: 'EVENING_PRIME', label: 'Evening Prime Shift (6:00 PM – 12:00 AM)', type: 'prime' },
        { key: 'NIGHT', label: 'Night Shift (12:00 AM – 6:00 AM)', type: 'std' }
    ];

    function toNumOrNull(v) {
        if (v === null || v === undefined || v === '') return null;
        const n = Number(v);
        return Number.isFinite(n) && n > 0 ? n : null;
    }

    function normalizeRateCard(rc) {
        if (!rc || typeof rc !== 'object') return null;
        return {
            heroTopDaily: toNumOrNull(rc.heroTopDaily ?? rc.heroTopPerDay),
            heroTopStdShift: toNumOrNull(rc.heroTopStdShift),
            heroTopPrimeShift: toNumOrNull(rc.heroTopPrimeShift),
            heroTopCpm: toNumOrNull(rc.heroTopCpm ?? rc.heroTopPer1kViews),
            heroTopCpc: toNumOrNull(rc.heroTopCpc ?? rc.heroTopPerClick),
            midPageDaily: toNumOrNull(rc.midPageDaily ?? rc.midPagePerDay),
            midPageStdShift: toNumOrNull(rc.midPageStdShift),
            midPagePrimeShift: toNumOrNull(rc.midPagePrimeShift),
            midPageCpm: toNumOrNull(rc.midPageCpm ?? rc.midPagePer1kViews),
            midPageCpc: toNumOrNull(rc.midPageCpc ?? rc.midPagePerClick),
            ottPreRollDaily: toNumOrNull(rc.ottPreRollDaily ?? rc.ottPreRollPerDay),
            ottPreRollCpm: toNumOrNull(rc.ottPreRollCpm ?? rc.ottPreRollPer1kViews),
            ottPreRollCpc: toNumOrNull(rc.ottPreRollCpc ?? rc.ottPreRollPerClick),
            ottMidRollDaily: toNumOrNull(rc.ottMidRollDaily ?? rc.ottMidRollPerDay),
            ottMidRollCpm: toNumOrNull(rc.ottMidRollCpm ?? rc.ottMidRollPer1kViews),
            ottMidRollCpc: toNumOrNull(rc.ottMidRollCpc ?? rc.ottMidRollPerClick),
            updatedBy: rc.updatedBy || null,
            updatedAt: rc.updatedAt || null
        };
    }

    function readCachedRateCard() {
        try {
            const raw = localStorage.getItem(RATE_STORAGE_KEY);
            return raw ? normalizeRateCard(JSON.parse(raw)) : null;
        } catch (_) {
            return null;
        }
    }

    async function fetchLiveRateCard() {
        const res = await fetch('/api/ads/rate-card', { cache: 'no-store', credentials: 'same-origin' });
        if (!res.ok) throw new Error('Could not load live ad rate card');
        const norm = normalizeRateCard(await res.json());
        if (norm) {
            liveRateCard = norm;
            try { localStorage.setItem(RATE_STORAGE_KEY, JSON.stringify(norm)); } catch (_) {}
            if (typeof activePriceUpdater === 'function') activePriceUpdater();
        }
        return norm;
    }

    function brandHeaders(isJson = true) {
        const jwt = sessionStorage.getItem('ew_brand_jwt') || localStorage.getItem('ew_brand_jwt') || '';
        const h = { 'X-EW-Portal-Role': 'BRAND' };
        if (isJson) h['Content-Type'] = 'application/json';
        if (jwt) h.Authorization = 'Bearer ' + jwt;
        return h;
    }

    async function api(path, opts = {}, isJson = true) {
        const res = await fetch(`/api/v1/brand/${currentBrandId}${path}`, {
            credentials: 'same-origin',
            ...opts,
            headers: { ...brandHeaders(isJson), ...(opts.headers || {}) }
        });
        if (!res.ok) {
            let msg = 'Request failed (' + res.status + ')';
            try { const d = await res.json(); msg = d.message || d.detail || d.error || msg; } catch (_) {}
            throw new Error(msg);
        }
        return res.json();
    }

    function statusBadge(st) {
        const s = String(st || '').toUpperCase();
        const map = {
            PENDING_APPROVAL: ['#fef3c7', '#92400e', 'Pending Admin Approval'],
            PENDING_ADMIN_APPROVAL: ['#fef3c7', '#92400e', 'Pending Admin Approval'],
            APPROVED_AWAITING_PAYMENT: ['#dbeafe', '#1d4ed8', 'Approved – Payment Pending'],
            QUOTE_SENT: ['#dbeafe', '#1d4ed8', 'Approved – Payment Pending'],
            PAID_AND_LIVE: ['#dcfce7', '#166534', 'Paid & Live'],
            LIVE: ['#dcfce7', '#166534', 'Paid & Live'],
            PAUSED: ['#e2e8f0', '#334155', 'Paused'],
            REJECTED: ['#fee2e2', '#991b1b', 'Rejected'],
            EXPIRED: ['#ffedd5', '#9a3412', 'Expired'],
            COMPLETED: ['#f1f5f9', '#475569', 'Completed']
        };
        const [bg, fg, label] = map[s] || ['#f1f5f9', '#475569', s];
        return `<span style="display:inline-block;padding:3px 10px;border-radius:999px;font-size:11px;font-weight:700;background:${bg};color:${fg};white-space:nowrap;">${esc(label)}</span>`;
    }

    function downloadAdGstInvoice(r) {
        const base = Number(r.baseAmountInr ?? r.adminQuotedPriceInr ?? 0);
        const gst = Number(r.gstAmountInr ?? (Math.round(base * 0.18 * 100) / 100));
        const total = Number(r.totalFeeInr ?? (base + gst));
        const invNo = 'EW-AD-INV-' + String(r.requestCode || r.id || '001');
        if (window.EWInvoicePdf && typeof window.EWInvoicePdf.download === 'function') {
            window.EWInvoicePdf.download({
                invoiceNumber: invNo,
                status: 'PAID',
                createdAt: r.paidAt || r.createdAt || new Date().toISOString(),
                billedToName: r.brandCompanyName || 'Brand Partner',
                billedToEmail: r.brandEmail || '',
                billedToGstin: r.brandGstin || '',
                description: `${r.campaignTitle || 'Homepage / OTT Ad'} (${r.adChannel} · ${slotLabel(r.placementSlot)})`,
                paymentReference: r.razorpayPaymentId || r.requestCode || '',
                subtotal: base,
                gstAmount: gst,
                totalAmount: total,
                tdsAmount: 0
            });
            return;
        }
        const win = window.open('', '_blank', 'width=760,height=900');
        if (!win) return;
        win.document.write(`<!doctype html><html><head><title>GST Tax Invoice ${esc(invNo)}</title></head><body style="font-family:system-ui,sans-serif;padding:32px;color:#0f172a;">
            <h2>Entertainment World — GST Tax Invoice</h2>
            <p><b>Invoice No:</b> ${esc(invNo)}<br><b>Campaign:</b> ${esc(r.campaignTitle)} (${esc(r.requestCode)})<br><b>Brand:</b> ${esc(r.brandCompanyName)} (${esc(r.brandEmail || '-')})<br><b>Brand GSTIN:</b> ${esc(r.brandGstin || 'Unregistered')}<br><b>Razorpay Payment ID:</b> ${esc(r.razorpayPaymentId || '-')}<br><b>Paid At:</b> ${esc(r.paidAt || '-')}</p>
            <hr><table style="width:100%;border-collapse:collapse;margin-top:14px;">
                <tr><th style="text-align:left;padding:8px;border-bottom:1px solid #cbd5e1;">Description</th><th style="text-align:right;padding:8px;border-bottom:1px solid #cbd5e1;">Amount (₹)</th></tr>
                <tr><td style="padding:8px;">Base Subtotal (${esc(r.adChannel)} · ${esc(slotLabel(r.placementSlot))})</td><td style="text-align:right;padding:8px;">${inr(base)}</td></tr>
                <tr><td style="padding:8px;">GST (18%)</td><td style="text-align:right;padding:8px;">${inr(gst)}</td></tr>
                <tr><td style="padding:10px 8px;font-weight:800;border-top:2px solid #0f172a;">Total Payable (incl. 18% GST)</td><td style="text-align:right;padding:10px 8px;font-weight:800;border-top:2px solid #0f172a;">${inr(total)}</td></tr>
            </table>
            <p style="margin-top:24px;font-size:12px;color:#64748b;">Computer-generated GST Tax Invoice.</p>
            <script>window.print();<\/script></body></html>`);
        win.document.close();
    }

    function logToBillingHistory(r) {
        try {
            const key = 'ew_brand_ad_billing_history';
            const list = JSON.parse(localStorage.getItem(key) || '[]');
            const entry = {
                requestCode: r.requestCode,
                campaignTitle: r.campaignTitle,
                baseAmount: Number(r.baseAmountInr ?? r.adminQuotedPriceInr ?? 0),
                gstAmount: Number(r.gstAmountInr ?? 0),
                totalPayable: Number(r.totalFeeInr ?? 0),
                brandGstin: r.brandGstin || '',
                razorpayPaymentId: r.razorpayPaymentId || '',
                razorpayOrderId: r.razorpayOrderId || '',
                paidAt: r.paidAt || new Date().toISOString()
            };
            const filtered = list.filter((x) => x.requestCode !== entry.requestCode);
            filtered.unshift(entry);
            localStorage.setItem(key, JSON.stringify(filtered));
        } catch (_) {}
    }

    function getLoggedInBrandMeta(req) {
        const nameEl = document.getElementById('sidebarBrandName');
        const name = (nameEl && nameEl.textContent.trim()) || req.brandCompanyName || 'Brand';
        const email = req.brandEmail || '';
        return { name, email };
    }

    function openLocalRazorpayFallback({ amountInr, title, brandName, brandEmail }) {
        return new Promise((resolve, reject) => {
            const overlay = document.createElement('div');
            overlay.style.cssText = 'position:fixed;inset:0;z-index:999999;background:rgba(15,23,42,.62);backdrop-filter:blur(4px);display:flex;align-items:center;justify-content:center;padding:16px;';
            overlay.innerHTML = `
                <div style="background:#fff;border-radius:16px;max-width:410px;width:100%;padding:22px;box-shadow:0 24px 60px rgba(15,23,42,.35);font-family:system-ui,sans-serif;">
                    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
                        <strong style="font-size:16px;color:#0f172a;">Razorpay Test Checkout</strong>
                        <button type="button" data-rzp-x style="border:0;background:transparent;font-size:20px;cursor:pointer;">&times;</button>
                    </div>
                    <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:12px;padding:12px;margin-bottom:14px;">
                        <div style="font-size:12px;color:#64748b;">${esc(title)}</div>
                        <div style="font-size:24px;font-weight:800;color:#0f172a;margin-top:4px;">${inr(amountInr)}</div>
                        <div style="font-size:11.5px;color:#475569;margin-top:4px;">${esc(brandName)} ${brandEmail ? '· ' + esc(brandEmail) : ''}</div>
                    </div>
                    <button type="button" data-rzp-pay style="width:100%;padding:11px;border:0;border-radius:10px;background:#2563eb;color:#fff;font-size:14px;font-weight:800;cursor:pointer;">Complete Test Payment (${inr(amountInr)})</button>
                </div>`;
            document.body.appendChild(overlay);
            overlay.querySelector('[data-rzp-x]').onclick = () => { overlay.remove(); reject({ cancelled: true }); };
            overlay.querySelector('[data-rzp-pay]').onclick = () => {
                overlay.remove();
                resolve({
                    razorpay_payment_id: 'pay_test_' + Math.random().toString(36).slice(2, 12).toUpperCase(),
                    razorpay_order_id: 'order_test_' + Math.random().toString(36).slice(2, 10).toUpperCase()
                });
            };
        });
    }

    function slotLabel(slot) {
        return ({
            HERO_TOP_BANNER: 'Hero Top Banner',
            MID_PAGE_SPOTLIGHT: 'Mid-Page Spotlight',
            PRE_ROLL: 'OTT Pre-Roll (15s/30s)',
            MID_ROLL: 'OTT Mid-Roll Video'
        })[slot] || slot;
    }

    function daysBetweenInclusive(startStr, endStr) {
        if (!startStr || !endStr) return 1;
        const s = new Date(startStr + 'T00:00:00');
        const e = new Date(endStr + 'T00:00:00');
        const diff = Math.round((e - s) / 86400000) + 1;
        return diff > 0 ? diff : 1;
    }

    function getHomepageRates(slot) {
        if (!liveRateCard) return {};
        return slot === 'HERO_TOP_BANNER'
            ? {
                daily: liveRateCard.heroTopDaily,
                stdShift: liveRateCard.heroTopStdShift,
                primeShift: liveRateCard.heroTopPrimeShift,
                cpm: liveRateCard.heroTopCpm,
                cpc: liveRateCard.heroTopCpc
            }
            : {
                daily: liveRateCard.midPageDaily,
                stdShift: liveRateCard.midPageStdShift,
                primeShift: liveRateCard.midPagePrimeShift,
                cpm: liveRateCard.midPageCpm,
                cpc: liveRateCard.midPageCpc
            };
    }

    function getOttRates(slot) {
        if (!liveRateCard) return {};
        return slot === 'PRE_ROLL'
            ? {
                daily: liveRateCard.ottPreRollDaily,
                cpm: liveRateCard.ottPreRollCpm,
                cpc: liveRateCard.ottPreRollCpc
            }
            : {
                daily: liveRateCard.ottMidRollDaily,
                cpm: liveRateCard.ottMidRollCpm,
                cpc: liveRateCard.ottMidRollCpc
            };
    }

    function quotaProgressText(r) {
        const model = r.billingModel;
        if (model === 'VIEWS_CPM' || model === 'IMPRESSION_CPM') {
            const target = Number(r.targetImpressions || r.quantity || 0);
            const pct = target > 0 ? Math.min(100, Math.round(((r.impressions || 0) / target) * 100)) : 0;
            return `${Number(r.impressions || 0).toLocaleString('en-IN')} / ${target.toLocaleString('en-IN')} views (${pct}%)`;
        }
        if (model === 'CLICKS_CPC') {
            const target = Number(r.quantity || 0);
            const pct = target > 0 ? Math.min(100, Math.round(((r.clicks || 0) / target) * 100)) : 0;
            return `${Number(r.clicks || 0).toLocaleString('en-IN')} / ${target.toLocaleString('en-IN')} clicks (${pct}%)`;
        }
        const shifts = r.preferredTimeShift ? `<div class="muted" style="font-size:11px;">Shifts: ${esc(r.preferredTimeShift.replaceAll('_', ' '))}</div>` : '';
        return `${r.quantity || 1} day${r.quantity === 1 ? '' : 's'} (${esc(r.startDate || '-')} → ${esc(r.endDate || '-')})${shifts}`;
    }

    function wireRealtimeSync() {
        if (syncWired) return;
        syncWired = true;
        window.addEventListener('storage', (e) => {
            if (e.key === 'ew_ad_approval_sync') {
                const sec = document.getElementById('page-ad-pipeline');
                if (sec && !sec.hidden) render(currentBrandId);
                return;
            }
            if (e.key === RATE_STORAGE_KEY && e.newValue) {
                try {
                    const norm = normalizeRateCard(JSON.parse(e.newValue));
                    if (norm) {
                        liveRateCard = norm;
                        if (typeof activePriceUpdater === 'function') activePriceUpdater();
                    }
                } catch (_) {}
            }
        });
        window.addEventListener('focus', () => fetchLiveRateCard().catch(() => {}));
        document.addEventListener('visibilitychange', () => {
            if (document.visibilityState === 'visible') fetchLiveRateCard().catch(() => {});
        });
        if (!pollTimer) {
            pollTimer = setInterval(() => {
                const sec = document.getElementById('page-ad-pipeline');
                if (document.visibilityState === 'visible' && sec && !sec.hidden) {
                    fetchLiveRateCard().catch(() => {});
                }
            }, 10000);
        }
    }

    async function render(brandId) {
        currentBrandId = Number(brandId || window.brandId || 1);
        wireRealtimeSync();
        const root = document.getElementById(ROOT_ID);
        if (!root) return;
        root.innerHTML = `<div class="card" style="padding:22px;color:#64748b;">Loading Homepage &amp; OTT Ad Pipeline &amp; live Admin Rate Card...</div>`;
        try {
            const [rc, kpis, requests] = await Promise.all([
                fetchLiveRateCard().catch(() => readCachedRateCard()),
                api('/ad-pipeline/kpis'),
                api('/ad-pipeline/requests')
            ]);
            liveRateCard = rc || readCachedRateCard();
            draw(root, kpis, requests);
        } catch (err) {
            root.innerHTML = `<div class="card" style="padding:22px;color:#b91c1c;background:#fef2f2;">Could not load Homepage &amp; OTT Ads: ${esc(err.message)}</div>`;
        }
    }

    function draw(root, kpis, requests) {
        const today = new Date().toISOString().slice(0, 10);
        const remPct = Math.max(0, Math.min(100, Number(kpis.remainingQuotaPercent || 0)));

        root.innerHTML = `
            <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(210px,1fr));gap:14px;margin-bottom:20px;">
                <article class="card" style="padding:18px;margin:0;">
                    <div class="muted" style="font-size:12px;font-weight:700;text-transform:uppercase;letter-spacing:.04em;">Total Impressions / Views</div>
                    <div style="font-size:28px;font-weight:800;color:#0f172a;margin-top:6px;">${Number(kpis.totalImpressions || 0).toLocaleString('en-IN')}</div>
                    <div class="muted" style="font-size:12px;margin-top:4px;">${Number(kpis.liveCount || 0)} live · ${Number(kpis.pendingCount || 0)} pending · ${Number(kpis.quoteSentCount || 0)} quoted</div>
                </article>
                <article class="card" style="padding:18px;margin:0;">
                    <div class="muted" style="font-size:12px;font-weight:700;text-transform:uppercase;letter-spacing:.04em;">Completed OTT Views &amp; Watch Rate</div>
                    <div style="font-size:28px;font-weight:800;color:#1d4ed8;margin-top:6px;">${Number(kpis.totalCompletedViews || 0).toLocaleString('en-IN')}</div>
                    <div class="muted" style="font-size:12px;margin-top:4px;">Watch Rate: <b>${Number(kpis.watchRatePercent || 0).toFixed(1)}%</b></div>
                </article>
                <article class="card" style="padding:18px;margin:0;">
                    <div class="muted" style="font-size:12px;font-weight:700;text-transform:uppercase;letter-spacing:.04em;">Total CTA Clicks &amp; CTR</div>
                    <div style="font-size:28px;font-weight:800;color:#be123c;margin-top:6px;">${Number(kpis.totalClicks || 0).toLocaleString('en-IN')}</div>
                    <div class="muted" style="font-size:12px;margin-top:4px;">CTR: <b>${Number(kpis.ctrPercent || 0).toFixed(1)}%</b></div>
                </article>
                <article class="card" style="padding:18px;margin:0;">
                    <div class="muted" style="font-size:12px;font-weight:700;text-transform:uppercase;letter-spacing:.04em;">Remaining Ad Quota</div>
                    <div style="font-size:28px;font-weight:800;color:#15803d;margin-top:6px;">${remPct.toFixed(1)}%</div>
                    <div style="height:8px;background:#e2e8f0;border-radius:999px;overflow:hidden;margin:8px 0 4px;">
                        <div style="height:100%;width:${remPct}%;background:linear-gradient(90deg,#16a34a,#22c55e);border-radius:999px;"></div>
                    </div>
                    <div class="muted" style="font-size:11.5px;">${Number(kpis.activeQuotaRemaining || 0).toLocaleString('en-IN')} / ${Number(kpis.activeQuotaTotal || 0).toLocaleString('en-IN')} active units left</div>
                </article>
            </div>

            <div id="bap-create-form-card" class="card" style="padding:20px;margin-bottom:20px;" hidden>
                <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;margin-bottom:14px;">
                    <div>
                        <h2 style="margin:0 0 4px;font-size:18px;">Request Homepage or OTT Streaming Ad</h2>
                        <p class="sub" style="margin:0;">All pricing is pulled strictly from the Super Admin's saved Rate Card in real time.</p>
                    </div>
                    <div style="display:flex;align-items:center;gap:8px;">
                        <span style="font-size:11px;font-weight:700;padding:4px 10px;border-radius:999px;background:#dcfce7;color:#166534;">● Live Rate Sync</span>
                        <button type="button" class="button secondary" style="padding:6px 12px;font-size:12px;" onclick="document.getElementById('bap-create-form-card').hidden=true;">✕ Close</button>
                    </div>
                </div>
                <form id="brand-ad-req-form" style="display:grid;gap:14px;">
                    <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:12px;">
                        <label class="field">Campaign Title *
                            <input id="bap-title" type="text" placeholder="e.g., Festive Mega Sale Banner" required>
                        </label>
                        <label class="field">Ad Channel *
                            <select id="bap-channel">
                                <option value="HOMEPAGE">Homepage Banner (index.html)</option>
                                <option value="OTT">OTT Streaming Video</option>
                            </select>
                        </label>
                        <label class="field">Placement Slot *
                            <select id="bap-slot">
                                <option value="HERO_TOP_BANNER">Hero Top Banner</option>
                                <option value="MID_PAGE_SPOTLIGHT">Mid-Page Spotlight</option>
                            </select>
                        </label>
                        <label class="field">Billing Model *
                            <select id="bap-billing"></select>
                        </label>
                    </div>

                    <div id="bap-shift-panel" hidden style="padding:12px 14px;border-radius:12px;background:#f8fafc;border:1px solid #cbd5e1;">
                        <div style="font-size:12px;font-weight:800;color:#334155;margin-bottom:8px;">Select Time Shifts (sum of selected shift rates × days)</div>
                        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:8px;">
                            ${TIME_SHIFT_META.map((s) => `
                                <label style="display:flex;align-items:center;gap:8px;font-size:12.5px;color:#0f172a;cursor:pointer;">
                                    <input type="checkbox" class="bap-shift-chk" value="${s.key}" data-shift-type="${s.type}">
                                    <span>${esc(s.label)}</span>
                                    <b class="bap-shift-rate-lbl" data-rate-for="${s.key}" style="margin-left:auto;color:#be123c;font-size:12px;">—</b>
                                </label>
                            `).join('')}
                        </div>
                    </div>

                    <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(180px,1fr));gap:12px;align-items:end;">
                        <label class="field" id="bap-dates-start-wrap">Start Date
                            <input id="bap-start" type="date" value="${today}" min="${today}">
                        </label>
                        <label class="field" id="bap-dates-end-wrap">End Date
                            <input id="bap-end" type="date" value="${today}" min="${today}">
                        </label>
                        <label class="field" id="bap-views-wrap" hidden>Target Views (min 100) *
                            <input id="bap-views" type="number" min="100" step="100" placeholder="e.g. 5000">
                        </label>
                        <label class="field" id="bap-clicks-wrap" hidden>Target Clicks (min 1) *
                            <input id="bap-clicks" type="number" min="1" step="1" placeholder="e.g. 100">
                        </label>
                        <label class="field" id="bap-dur-wrap" hidden>Video Duration
                            <select id="bap-duration">
                                <option value="15">15 Seconds</option>
                                <option value="30">30 Seconds</option>
                            </select>
                        </label>
                        <div style="background:#fff1f2;border:1px solid #fecdd3;border-radius:12px;padding:10px 14px;">
                            <div style="font-size:11px;font-weight:800;color:#9f1239;text-transform:uppercase;">ESTIMATED TOTAL (INCL. 18% GST)</div>
                            <div id="bap-total-fee" style="font-size:20px;font-weight:800;color:#be123c;margin-top:2px;">—</div>
                            <div id="bap-rate-note" style="font-size:11.5px;color:#64748b;">—</div>
                            <div id="bap-gst-breakdown" style="font-size:11px;color:#475569;margin-top:3px;"></div>
                        </div>
                    </div>

                    <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:12px;">
                        <label class="field">Creative URL (Banner Image or MP4 Video) *
                            <input id="bap-media-url" type="text" placeholder="https://... or upload below" required>
                        </label>
                        <label class="field">Or Upload Creative File (Image / MP4)
                            <input id="bap-media-file" type="file" accept="image/*,video/mp4">
                            <span id="bap-upload-status" class="muted" style="font-size:11.5px;"></span>
                        </label>
                    </div>

                    <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:12px;">
                        <label class="field">CTA Button Text
                            <input id="bap-cta" type="text" value="Visit Brand / Shop Now" placeholder="Shop Now">
                        </label>
                        <label class="field">Destination URL (https://...) *
                            <input id="bap-dest" type="url" placeholder="https://yourbrand.com/offer" required>
                        </label>
                    </div>

                    <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;">
                        <span id="bap-submit-msg" style="font-size:13px;font-weight:700;"></span>
                        <button type="submit" class="button" id="bap-submit-btn">Submit for Admin Approval</button>
                    </div>
                </form>
            </div>

            <div class="card" style="padding:20px;">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;margin-bottom:14px;">
                    <h2 style="margin:0;font-size:18px;">My Ad Requests &amp; Live Campaigns</h2>
                    <button type="button" class="button secondary" id="bap-refresh-btn" style="padding:6px 12px;font-size:12.5px;">↻ Refresh Metrics</button>
                </div>
                ${requests.length === 0 ? `<div class="empty">No Homepage or OTT ad requests yet. Submit your first campaign above!</div>` : `
                <div style="overflow-x:auto;">
                    <table style="width:100%;border-collapse:collapse;font-size:13px;">
                        <thead>
                            <tr style="border-bottom:2px solid #e2e8f0;text-align:left;color:#475569;">
                                <th style="padding:10px 8px;">Campaign</th>
                                <th style="padding:10px 8px;">Placement</th>
                                <th style="padding:10px 8px;">Delivered vs. Quota</th>
                                <th style="padding:10px 8px;">Performance</th>
                                <th style="padding:10px 8px;">Quoted Rate / Total</th>
                                <th style="padding:10px 8px;">Status</th>
                                <th style="padding:10px 8px;">Actions</th>
                            </tr>
                        </thead>
                        <tbody>
                            ${requests.map((r) => {
                                const ctr = r.impressions > 0 ? ((r.clicks * 100) / r.impressions).toFixed(1) : '0.0';
                                return `
                                <tr style="border-bottom:1px solid #f1f5f9;">
                                    <td style="padding:10px 8px;">
                                        <b>${esc(r.campaignTitle)}</b>
                                        <div class="muted" style="font-size:11px;font-family:monospace;">${esc(r.requestCode)}</div>
                                    </td>
                                    <td style="padding:10px 8px;">${esc(r.adChannel)}<div class="muted" style="font-size:11.5px;">${esc(slotLabel(r.placementSlot))}</div><div class="muted" style="font-size:11px;">${esc(BILLING_MODEL_LABELS[r.billingModel] || r.billingModel)}</div></td>
                                    <td style="padding:10px 8px;">${quotaProgressText(r)}</td>
                                    <td style="padding:10px 8px;">
                                        <div><b>${Number(r.impressions || 0).toLocaleString('en-IN')}</b> imp · <b>${Number(r.clicks || 0).toLocaleString('en-IN')}</b> clicks (${ctr}% CTR)</div>
                                        ${r.adChannel === 'OTT' ? `<div class="muted" style="font-size:11.5px;">${Number(r.completedViews || 0).toLocaleString('en-IN')} completed views</div>` : ''}
                                    </td>
                                    <td style="padding:10px 8px;">
                                        <div style="font-weight:800;color:#0f172a;">${inr(r.totalFeeInr || 0)}</div>
                                        <div class="muted" style="font-size:11px;">Base ${inr(r.baseAmountInr ?? r.adminQuotedPriceInr ?? 0)} + 18% GST ${inr(r.gstAmountInr || 0)}</div>
                                        ${r.razorpayPaymentId ? `<div class="muted" style="font-size:10.5px;font-family:monospace;">${esc(r.razorpayPaymentId)}</div>` : ''}
                                    </td>
                                    <td style="padding:10px 8px;">
                                        ${statusBadge(r.status)}
                                        ${r.rejectionReason ? `<div style="font-size:11px;color:#b91c1c;margin-top:4px;max-width:200px;">${esc(r.rejectionReason)}</div>` : ''}
                                    </td>
                                    <td style="padding:10px 8px;display:flex;gap:6px;flex-wrap:wrap;">
                                        ${(r.status === 'APPROVED_AWAITING_PAYMENT' || r.status === 'QUOTE_SENT') ? `<button type="button" class="button" style="padding:6px 12px;font-size:12px;background:#2563eb;" data-bap-pay="${r.id}">Pay ${inr(r.totalFeeInr || 0)} via Razorpay</button>` : ''}
                                        ${(r.status === 'PAID_AND_LIVE' || r.status === 'LIVE') ? `<button type="button" class="button secondary" style="padding:5px 10px;font-size:12px;" data-bap-invoice="${r.id}">Download GST Invoice</button><button type="button" class="button secondary" style="padding:5px 10px;font-size:12px;" data-bap-pause="${r.id}">Pause</button>` : ''}
                                        ${r.status === 'PAUSED' ? `<button type="button" class="button" style="padding:5px 10px;font-size:12px;" data-bap-resume="${r.id}">Resume</button>` : ''}
                                        ${(r.status === 'COMPLETED' || r.status === 'EXPIRED') ? `<button type="button" class="button" style="padding:5px 12px;font-size:12px;background:#0f172a;" data-bap-renew="${r.id}">↻ Renew Ad</button>` : ''}
                                    </td>
                                </tr>`;
                            }).join('')}
                        </tbody>
                    </table>
                </div>`}
            </div>
        `;

        const chSel = root.querySelector('#bap-channel');
        const slSel = root.querySelector('#bap-slot');
        const blSel = root.querySelector('#bap-billing');
        const sInp = root.querySelector('#bap-start');
        const eInp = root.querySelector('#bap-end');
        const viewsInp = root.querySelector('#bap-views');
        const clicksInp = root.querySelector('#bap-clicks');
        const submitBtn = root.querySelector('#bap-submit-btn');

        function syncChannelOptions() {
            if (chSel.value === 'HOMEPAGE') {
                slSel.innerHTML = `<option value="HERO_TOP_BANNER">Hero Top Banner</option><option value="MID_PAGE_SPOTLIGHT">Mid-Page Spotlight</option>`;
                root.querySelector('#bap-dur-wrap').hidden = true;
            } else {
                slSel.innerHTML = `<option value="PRE_ROLL">Pre-Roll Video Ad (15s/30s)</option><option value="MID_ROLL">Mid-Roll Video Ad</option>`;
                root.querySelector('#bap-dur-wrap').hidden = false;
            }
            blSel.innerHTML = `
                <option value="VIEWS_CPM">By Views (₹ / 1,000 Views)</option>
                <option value="CLICKS_CPC">By Clicks (₹ / click)</option>
            `;
            syncBillingInputs();
        }

        function syncBillingInputs() {
            const bl = blSel.value;
            const isViews = bl === 'VIEWS_CPM';
            const isClicks = bl === 'CLICKS_CPC';

            root.querySelector('#bap-dates-start-wrap').hidden = false;
            root.querySelector('#bap-dates-end-wrap').hidden = false;
            sInp.required = true;
            eInp.required = true;
            root.querySelector('#bap-shift-panel').hidden = true;
            root.querySelector('#bap-views-wrap').hidden = !isViews;
            root.querySelector('#bap-clicks-wrap').hidden = !isClicks;
            viewsInp.required = isViews;
            clicksInp.required = isClicks;
            updatePrice();
        }

        function getSelectedShifts() {
            return Array.from(root.querySelectorAll('.bap-shift-chk:checked')).map((c) => c.value);
        }

        function updateShiftLabels() {
            const hp = getHomepageRates(slSel.value);
            TIME_SHIFT_META.forEach((s) => {
                const el = root.querySelector(`[data-rate-for="${s.key}"]`);
                if (!el) return;
                const r = s.type === 'prime' ? hp.primeShift : hp.stdShift;
                el.textContent = r ? `${inr(r)} / shift` : 'Not set';
            });
        }

        function applyTotalWithGst(baseAmount, breakdownNote) {
            const totalEl = root.querySelector('#bap-total-fee');
            const noteEl = root.querySelector('#bap-rate-note');
            const gstEl = root.querySelector('#bap-gst-breakdown');
            const gstAmount = Math.round(baseAmount * 0.18 * 100) / 100;
            const totalPayable = Math.round((baseAmount + gstAmount) * 100) / 100;
            if (totalEl) totalEl.textContent = inr(totalPayable);
            if (noteEl) noteEl.textContent = breakdownNote;
            if (gstEl) gstEl.textContent = `Base ${inr(baseAmount)} + 18% GST ${inr(gstAmount)}`;
            if (submitBtn) submitBtn.disabled = false;
        }

        function setNotConfigured(msg) {
            const totalEl = root.querySelector('#bap-total-fee');
            const noteEl = root.querySelector('#bap-rate-note');
            const gstEl = root.querySelector('#bap-gst-breakdown');
            if (totalEl) totalEl.textContent = 'Rate not configured by Admin yet';
            if (noteEl) noteEl.textContent = msg || 'Waiting for Admin to save this rate.';
            if (gstEl) gstEl.textContent = '';
            if (submitBtn) submitBtn.disabled = true;
        }

        function updatePrice() {
            updateShiftLabels();
            const totalEl = root.querySelector('#bap-total-fee');
            const noteEl = root.querySelector('#bap-rate-note');
            const gstEl = root.querySelector('#bap-gst-breakdown');
            if (!totalEl || !noteEl) return;

            const ch = chSel.value;
            const sl = slSel.value;
            const bl = blSel.value;
            const rates = ch === 'HOMEPAGE' ? getHomepageRates(sl) : getOttRates(sl);

            if (bl === 'RUN_TIME_DAYS') {
                if (!rates.daily) return setNotConfigured('Daily rate not configured for this slot.');
                const days = daysBetweenInclusive(sInp.value, eInp.value);
                return applyTotalWithGst(rates.daily * days, `${inr(rates.daily)} / day × ${days} day${days === 1 ? '' : 's'}`);
            }

            if (bl === 'TIME_SHIFT') {
                const selected = getSelectedShifts();
                if (!selected.length) {
                    totalEl.textContent = 'Select at least 1 shift';
                    noteEl.textContent = 'Choose one or more time shifts above.';
                    if (gstEl) gstEl.textContent = '';
                    if (submitBtn) submitBtn.disabled = true;
                    return;
                }
                let shiftSum = 0;
                for (const key of selected) {
                    const r = key === 'EVENING_PRIME' ? rates.primeShift : rates.stdShift;
                    if (!r) return setNotConfigured(`Rate not configured for ${key.replace('_', ' ')} shift.`);
                    shiftSum += r;
                }
                const days = daysBetweenInclusive(sInp.value, eInp.value);
                return applyTotalWithGst(shiftSum * days, `${inr(shiftSum)} / day (${selected.length} shift${selected.length === 1 ? '' : 's'}) × ${days} day${days === 1 ? '' : 's'}`);
            }

            if (bl === 'VIEWS_CPM') {
                if (!rates.cpm) return setNotConfigured('CPM rate (₹ / 1,000 Views) not configured for this slot.');
                const views = Math.max(0, Number(viewsInp.value || 0));
                if (views < 100) {
                    totalEl.textContent = 'Enter min 100 views';
                    noteEl.textContent = `${inr(rates.cpm)} / 1,000 views`;
                    if (gstEl) gstEl.textContent = '';
                    if (submitBtn) submitBtn.disabled = true;
                    return;
                }
                return applyTotalWithGst((views / 1000) * rates.cpm, `(${views.toLocaleString('en-IN')} / 1,000) × ${inr(rates.cpm)}`);
            }

            if (bl === 'CLICKS_CPC') {
                if (!rates.cpc) return setNotConfigured('CPC rate (₹ / click) not configured for this slot.');
                const clicks = Math.max(0, Number(clicksInp.value || 0));
                if (clicks < 1) {
                    totalEl.textContent = 'Enter min 1 click';
                    noteEl.textContent = `${inr(rates.cpc)} / click`;
                    if (gstEl) gstEl.textContent = '';
                    if (submitBtn) submitBtn.disabled = true;
                    return;
                }
                return applyTotalWithGst(clicks * rates.cpc, `${clicks.toLocaleString('en-IN')} click${clicks === 1 ? '' : 's'} × ${inr(rates.cpc)}`);
            }
        }

        activePriceUpdater = updatePrice;
        chSel.addEventListener('change', syncChannelOptions);
        slSel.addEventListener('change', updatePrice);
        blSel.addEventListener('change', syncBillingInputs);
        sInp.addEventListener('change', updatePrice);
        eInp.addEventListener('change', updatePrice);
        viewsInp.addEventListener('input', updatePrice);
        clicksInp.addEventListener('input', updatePrice);
        root.querySelectorAll('.bap-shift-chk').forEach((chk) => chk.addEventListener('change', updatePrice));
        syncChannelOptions();

        function checkVideoDuration(src, isObjectUrl = false) {
            return new Promise((resolve) => {
                const vid = document.createElement('video');
                vid.preload = 'metadata';
                vid.onloadedmetadata = () => {
                    const dur = Number(vid.duration || 0);
                    if (isObjectUrl) URL.revokeObjectURL(src);
                    resolve(dur);
                };
                vid.onerror = () => {
                    if (isObjectUrl) URL.revokeObjectURL(src);
                    resolve(0);
                };
                vid.src = src;
            });
        }

        let videoTooLongError = '';

        root.querySelector('#bap-media-file').addEventListener('change', async (e) => {
            const file = e.target.files?.[0];
            if (!file) return;
            const st = root.querySelector('#bap-upload-status');
            videoTooLongError = '';
            if (file.type.startsWith('video/') || /\.(mp4|mov|webm)$/i.test(file.name)) {
                st.style.color = '#475569';
                st.textContent = 'Checking video duration...';
                const objUrl = URL.createObjectURL(file);
                const dur = await checkVideoDuration(objUrl, true);
                if (dur > 30) {
                    const sec = Math.round(dur);
                    videoTooLongError = `Video must be 30 seconds or less (your video is ${sec}s). Please upload a shorter clip.`;
                    st.style.color = '#b91c1c';
                    st.textContent = videoTooLongError;
                    e.target.value = '';
                    submitBtn.disabled = true;
                    return;
                }
            }
            st.style.color = '#475569';
            st.textContent = 'Uploading...';
            try {
                const fd = new FormData();
                fd.append('file', file);
                const res = await api('/ad-pipeline/upload', { method: 'POST', body: fd }, false);
                root.querySelector('#bap-media-url').value = res.url;
                st.style.color = '#15803d';
                st.textContent = '✓ Uploaded: ' + res.fileName;
                updatePrice();
            } catch (err) {
                st.style.color = '#b91c1c';
                st.textContent = 'Upload failed: ' + err.message;
            }
        });

        root.querySelector('#brand-ad-req-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            const msg = root.querySelector('#bap-submit-msg');
            if (videoTooLongError) {
                msg.style.color = '#b91c1c';
                msg.textContent = videoTooLongError;
                return;
            }
            const mediaUrlVal = root.querySelector('#bap-media-url').value.trim();
            if (chSel.value === 'OTT' || /\.(mp4|mov|webm)(\?|$)/i.test(mediaUrlVal)) {
                const dur = await checkVideoDuration(mediaUrlVal, false);
                if (dur > 30) {
                    const errTxt = `Video must be 30 seconds or less (your video is ${Math.round(dur)}s). Please upload a shorter clip.`;
                    msg.style.color = '#b91c1c';
                    msg.textContent = errTxt;
                    return;
                }
            }
            if (!sInp.value || !eInp.value) {
                msg.style.color = '#b91c1c';
                msg.textContent = 'Please select both Start Date and End Date.';
                return;
            }
            if (eInp.value < sInp.value) {
                msg.style.color = '#b91c1c';
                msg.textContent = 'End Date cannot be before Start Date.';
                return;
            }
            submitBtn.disabled = true;
            msg.style.color = '#475569';
            msg.textContent = 'Submitting...';
            try {
                const bl = blSel.value;
                const payload = {
                    campaignTitle: root.querySelector('#bap-title').value.trim(),
                    adChannel: chSel.value,
                    placementSlot: slSel.value,
                    billingModel: bl,
                    preferredTimeShift: null,
                    startDate: sInp.value,
                    endDate: eInp.value,
                    targetImpressions: bl === 'VIEWS_CPM' ? Number(viewsInp.value || 0) : null,
                    quantity: bl === 'VIEWS_CPM' ? Number(viewsInp.value || 0) : Number(clicksInp.value || 0),
                    durationSeconds: chSel.value === 'OTT' ? Number(root.querySelector('#bap-duration').value) : null,
                    mediaUrl: mediaUrlVal,
                    ctaText: root.querySelector('#bap-cta').value.trim() || 'Visit Brand / Shop Now',
                    destinationUrl: root.querySelector('#bap-dest').value.trim()
                };
                await api('/ad-pipeline/requests', { method: 'POST', body: JSON.stringify(payload) });
                msg.style.color = '#15803d';
                msg.textContent = '✓ Submitted with live Rate Card snapshot! Waiting for Admin approval.';
                setTimeout(() => render(currentBrandId), 800);
            } catch (err) {
                msg.style.color = '#b91c1c';
                msg.textContent = err.message;
                submitBtn.disabled = false;
            }
        });

        root.querySelectorAll('[data-bap-renew]').forEach((b) => {
            b.addEventListener('click', () => {
                const req = requests.find((x) => String(x.id) === String(b.dataset.bapRenew));
                if (!req) return;
                const overlay = document.createElement('div');
                overlay.style.cssText = 'position:fixed;inset:0;z-index:99999;background:rgba(15,23,42,.55);display:flex;align-items:center;justify-content:center;padding:16px;';
                const defBm = req.billingModel === 'CLICKS_CPC' ? 'CLICKS_CPC' : 'VIEWS_CPM';
                overlay.innerHTML = `
                    <div style="background:#fff;border-radius:16px;max-width:440px;width:100%;padding:22px;box-shadow:0 24px 60px rgba(15,23,42,.3);">
                        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
                            <h3 style="margin:0;font-size:17px;">Renew Ad — ${esc(req.campaignTitle)}</h3>
                            <button type="button" data-rn-close style="border:0;background:transparent;font-size:20px;cursor:pointer;">&times;</button>
                        </div>
                        <p class="muted" style="font-size:12.5px;margin:0 0 12px;">Existing creative pre-filled (<b>${esc(req.adChannel)} · ${esc(slotLabel(req.placementSlot))}</b>). Pick new dates &amp; target to resubmit to Admin.</p>
                        <form id="bap-renew-form" style="display:grid;gap:10px;">
                            <label class="field">Billing Model
                                <select name="billingModel">
                                    <option value="VIEWS_CPM" ${defBm === 'VIEWS_CPM' ? 'selected' : ''}>By Views (₹ / 1,000 Views)</option>
                                    <option value="CLICKS_CPC" ${defBm === 'CLICKS_CPC' ? 'selected' : ''}>By Clicks (₹ / click)</option>
                                </select>
                            </label>
                            <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
                                <label class="field">New Start Date *<input type="date" name="startDate" value="${today}" min="${today}" required></label>
                                <label class="field">New End Date *<input type="date" name="endDate" value="${today}" min="${today}" required></label>
                            </div>
                            <label class="field">Target Views / Clicks *<input type="number" name="quantity" min="${defBm === 'VIEWS_CPM' ? 100 : 1}" value="${defBm === 'VIEWS_CPM' ? Math.max(100, Number(req.targetImpressions || req.quantity || 1000)) : Math.max(1, Number(req.quantity || 100))}" required></label>
                            <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:6px;">
                                <button type="button" class="button secondary" data-rn-close>Cancel</button>
                                <button type="submit" class="button">Resubmit for Approval</button>
                            </div>
                        </form>
                    </div>`;
                document.body.appendChild(overlay);
                overlay.querySelectorAll('[data-rn-close]').forEach((x) => x.addEventListener('click', () => overlay.remove()));
                overlay.querySelector('#bap-renew-form').addEventListener('submit', async (e) => {
                    e.preventDefault();
                    const fd = new FormData(e.target);
                    try {
                        await api(`/ad-pipeline/requests/${req.id}/renew`, {
                            method: 'POST',
                            body: JSON.stringify({
                                billingModel: fd.get('billingModel'),
                                startDate: fd.get('startDate'),
                                endDate: fd.get('endDate'),
                                quantity: Number(fd.get('quantity'))
                            })
                        });
                        overlay.remove();
                        render(currentBrandId);
                    } catch (err) {
                        alert('Renewal failed: ' + err.message);
                    }
                });
            });
        });

        root.querySelector('#bap-refresh-btn')?.addEventListener('click', () => render(currentBrandId));

        root.querySelectorAll('[data-bap-invoice]').forEach((b) => {
            b.addEventListener('click', () => {
                const req = requests.find((x) => String(x.id) === String(b.dataset.bapInvoice));
                if (req) downloadAdGstInvoice(req);
            });
        });

        root.querySelectorAll('[data-bap-pay]').forEach((b) => {
            b.addEventListener('click', async () => {
                const req = requests.find((x) => String(x.id) === String(b.dataset.bapPay));
                if (!req) return;
                const baseAmount = Number(req.baseAmountInr ?? req.adminQuotedPriceInr ?? 0);
                const meta = getLoggedInBrandMeta(req);
                b.disabled = true;
                try {
                    if (typeof window.initiateBrandRazorpayPayment === 'function') {
                        await window.initiateBrandRazorpayPayment({
                            moduleName: 'Homepage & OTT Ads',
                            referenceId: req.requestCode || String(req.id),
                            installmentLabel: 'Full Payment (100%)',
                            baseAmount,
                            gstRate: 0.18,
                            brandName: meta.name,
                            brandEmail: meta.email,
                            brandGstin: req.brandGstin || '',
                            buttonEl: b,
                            metadata: { brandId: currentBrandId, adRequestId: req.id },
                            onSuccess: async (record) => {
                                const updated = await api(`/ad-pipeline/requests/${req.id}/razorpay-confirm`, {
                                    method: 'POST',
                                    body: JSON.stringify({
                                        razorpay_payment_id: record.razorpay_payment_id,
                                        razorpay_order_id: record.razorpay_order_id
                                    })
                                });
                                logToBillingHistory(updated);
                                render(currentBrandId);
                            }
                        });
                    } else {
                        const payResult = await openLocalRazorpayFallback({
                            amountInr: Number(req.totalFeeInr || 0),
                            title: `${req.campaignTitle} (incl. 18% GST)`,
                            brandName: meta.name,
                            brandEmail: meta.email
                        });
                        const updated = await api(`/ad-pipeline/requests/${req.id}/razorpay-confirm`, {
                            method: 'POST',
                            body: JSON.stringify(payResult)
                        });
                        logToBillingHistory(updated);
                        render(currentBrandId);
                    }
                } catch (err) {
                    if (!(err && err.cancelled)) alert('Payment failed: ' + (err.message || err));
                    b.disabled = false;
                }
            });
        });

        root.querySelectorAll('[data-bap-pause]').forEach((b) => {
            b.addEventListener('click', async () => {
                b.disabled = true;
                try {
                    await api(`/ad-pipeline/requests/${b.dataset.bapPause}/pause`, { method: 'POST' });
                    render(currentBrandId);
                } catch (err) { alert(err.message); b.disabled = false; }
            });
        });

        root.querySelectorAll('[data-bap-resume]').forEach((b) => {
            b.addEventListener('click', async () => {
                b.disabled = true;
                try {
                    await api(`/ad-pipeline/requests/${b.dataset.bapResume}/resume`, { method: 'POST' });
                    render(currentBrandId);
                } catch (err) { alert(err.message); b.disabled = false; }
            });
        });
    }

    wireRealtimeSync();
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', () => fetchLiveRateCard().catch(() => {}));
    } else {
        fetchLiveRateCard().catch(() => {});
    }

    function toggleCreate() {
        const card = document.getElementById('bap-create-form-card');
        if (!card) return;
        card.hidden = !card.hidden;
        if (!card.hidden) card.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }

    window.EW_BRAND_AD_PIPELINE = { render, refreshRateCard: fetchLiveRateCard, toggleCreate };
})();
