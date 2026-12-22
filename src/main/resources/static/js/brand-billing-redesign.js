(() => {
    'use strict';

    const $ = (sel) => document.querySelector(sel);
    const $$ = (sel) => Array.from(document.querySelectorAll(sel));

    function esc(v) {
        return String(v ?? '')
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function inr(v) {
        const n = Number(v || 0);
        return '₹' + n.toLocaleString('en-IN', {
            minimumFractionDigits: n % 1 !== 0 ? 2 : 0,
            maximumFractionDigits: 2
        });
    }

    function getBrandId() {
        return window.ewBrandPortal?.getBrandId ? window.ewBrandPortal.getBrandId() : 1;
    }

    async function apiFetch(url, opts = {}) {
        const jwt = sessionStorage.getItem('ew_brand_jwt');
        const res = await fetch(url, {
            credentials: 'same-origin',
            ...opts,
            headers: {
                ...(opts.body instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
                ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}),
                ...(opts.headers || {})
            }
        });
        if (!res.ok) {
            const txt = await res.text().catch(() => '');
            let msg = `Request failed (${res.status})`;
            try {
                const j = JSON.parse(txt);
                msg = j.detail || j.message || j.error || msg;
            } catch (_) {}
            throw new Error(msg);
        }
        if (res.status === 204) return null;
        return res.json();
    }

    const state = {
        activeTab: 'creator',
        searchQuery: '',
        chartMonths: 6,
        invoices: [],
        contracts: [],
        paymentsOverview: {},
        razorpayHistory: [],
        pendingCampaigns: [],
        promoInvoices: [],
        talents: [],
        creatorAnnualTotals: new Map(),
        ledgerRows: { creator: [], subscriptions: [], razorpay: [] }
    };

    function parseDateMs(raw) {
        if (!raw) return 0;
        const d = new Date(String(raw).replace(' ', 'T'));
        return Number.isNaN(d.getTime()) ? 0 : d.getTime();
    }

    function fmtDate(raw) {
        if (!raw) return '—';
        const d = new Date(String(raw).replace(' ', 'T'));
        if (Number.isNaN(d.getTime())) return String(raw).slice(0, 10);
        return d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
    }

    function statusPillHtml(status) {
        const st = String(status || 'PENDING').toUpperCase();
        if (['PAID', 'COMPLETED', 'SETTLED', 'VERIFIED', 'CAPTURED', 'RELEASED'].includes(st)) {
            return `<span class="bf-status-pill bf-st-paid">● Paid</span>`;
        }
        if (['ACTIVE', 'COUNTERSIGNED', 'BRAND_COUNTERSIGNED', 'SIGNED'].includes(st)) {
            return `<span class="bf-status-pill bf-st-active">● Active</span>`;
        }
        return `<span class="bf-status-pill bf-st-pending">● Pending</span>`;
    }

    function taxTypePillHtml(isGst) {
        return isGst
            ? `<span class="bf-tax-pill bf-tax-gst">18% GST Invoice</span>`
            : `<span class="bf-tax-pill bf-tax-nongst">Non-GST Voucher</span>`;
    }

    function buildUnifiedData() {
        const brandId = getBrandId();
        const ov = state.paymentsOverview || {};
        const payments = Array.isArray(ov.payments) ? ov.payments : [];
        const agreements = Array.isArray(ov.agreements) ? ov.agreements : [];
        const contracts = Array.isArray(state.contracts) ? state.contracts : [];
        const invoices = Array.isArray(state.invoices) ? state.invoices : [];
        const rzpRows = Array.isArray(state.razorpayHistory) ? state.razorpayHistory : [];
        const pendingCamps = Array.isArray(state.pendingCampaigns) ? state.pendingCampaigns : [];
        const promoInvoices = Array.isArray(state.promoInvoices) ? state.promoInvoices : [];

        // 1. Compute annual payout per creator (to enforce <= ₹30,000 TDS = ₹0 rule)
        const annualByCreator = new Map();
        const addCreatorTotal = (nameOrId, amount) => {
            const key = String(nameOrId || '').trim().toLowerCase();
            if (!key) return;
            annualByCreator.set(key, (annualByCreator.get(key) || 0) + Number(amount || 0));
        };

        payments.forEach((p) => {
            const amt = Number(p.paidAmount || p.totalAmount || 0);
            if (p.professionalId) addCreatorTotal('id:' + p.professionalId, amt);
            if (p.professionalName) addCreatorTotal(p.professionalName, amt);
        });
        contracts.forEach((c) => {
            const amt = Number(c.paymentAmount || c.baseAmount || c.totalAmount || 0);
            if (c.professionalUserId) addCreatorTotal('id:' + c.professionalUserId, amt);
            if (c.professionalName) addCreatorTotal(c.professionalName, amt);
        });
        state.creatorAnnualTotals = annualByCreator;

        // 2. Build Creator Invoices tab rows (syncing invoices + payments + contracts)
        const creatorRows = [];
        const seenCodes = new Set();

        invoices.forEach((inv) => {
            const code = inv.invoiceNumber || `INV-${inv.id}`;
            seenCodes.add(String(code).toUpperCase());
            const sub = Number(inv.subtotal || 0);
            const gst = Number(inv.gstAmount || 0);
            const creatorName = inv.counterpartyName || inv.creatorName || inv.professionalName || 'Creator / Brand Invoice';
            const annual = annualByCreator.get(creatorName.toLowerCase()) || sub;
            const tds = annual <= 30000 ? 0 : Number(inv.tdsAmount ?? (sub * 0.10));
            const total = Math.max(0, Math.round((sub + gst - tds) * 100) / 100);
            const rawDate = inv.createdAt || inv.updatedAt || '';
            creatorRows.push({
                id: code,
                rawId: inv.id,
                source: 'invoice',
                counterparty: creatorName,
                subtitle: inv.description || 'Brand GST Invoice',
                isGst: gst > 0,
                gstAmount: gst,
                tdsAmount: tds,
                baseAmount: sub,
                status: inv.status || 'PENDING',
                dateRaw: rawDate,
                dateLabel: fmtDate(rawDate),
                amount: total,
                rawObj: inv
            });
        });

        payments.forEach((p) => {
            const codeMatch = String(`${p.title || ''} ${p.description || ''}`).toUpperCase().match(/EW-CON-\d+/);
            const code = p.invoiceNumber || (codeMatch ? codeMatch[0] : `PAY-${p.id}`);
            const st = String(p.paymentStatus || 'PENDING').toUpperCase();
            const isPaid = ['PAID', 'ADVANCE_PAID', 'PARTIALLY_PAID'].includes(st);
            const base = Number(p.paidAmount || p.totalAmount || 0);
            const gst = Number(p.gstAmount || 0);
            const name = p.professionalName || 'Creator';
            const annual = annualByCreator.get(name.toLowerCase()) || annualByCreator.get('id:' + p.professionalId) || base;
            const tds = annual <= 30000 ? 0 : Math.round(base * 0.10 * 100) / 100;
            const rawDate = p.paymentDate || p.createdAt || '';
            if (codeMatch) seenCodes.add(codeMatch[0]);
            creatorRows.push({
                id: code,
                rawId: p.id,
                source: 'pro_payment',
                counterparty: name,
                subtitle: p.title || 'Creator Milestone',
                isGst: gst > 0,
                gstAmount: gst,
                tdsAmount: tds,
                baseAmount: base,
                status: isPaid ? 'PAID' : 'PENDING',
                dateRaw: rawDate,
                dateLabel: fmtDate(rawDate),
                amount: Number(p.totalAmount || base),
                rawObj: p
            });
        });

        // Sync countersigned / active contracts (e.g. EW-CON-0029, EW-CON-0002)
        contracts.forEach((c) => {
            const code = String(c.contractCode || `EW-CON-${c.id}`).toUpperCase();
            const st = String(c.status || '').toUpperCase();
            const isCountersigned = c.brandCountersigned || ['ACTIVE', 'COMPLETED', 'PROFESSIONAL_SIGNED'].includes(st);
            const totalRaw = Number(c.paymentAmount || c.totalAmount || 0);
            const gst = Number(c.gstAmount || 0);
            const base = Number(c.baseAmount || c.agreedAmount || (gst > 0 ? Math.max(0, totalRaw - gst) : totalRaw));
            const total = totalRaw > 0 ? totalRaw : (base + gst);
            const name = c.professionalName || c.counterpartyName || 'Creator';
            const annual = annualByCreator.get(name.toLowerCase()) || base;
            const tds = annual <= 30000 ? 0 : Number(c.tdsAmount || 0);
            const rawDate = c.countersignedAt || c.signedAt || c.createdAt || '';
            // Always show active/countersigned contracts if not already represented by a payment
            if (!seenCodes.has(code)) {
                creatorRows.push({
                    id: code,
                    rawId: c.id,
                    source: 'contract',
                    counterparty: name,
                    subtitle: c.title || 'Creator Agreement',
                    isGst: gst > 0,
                    gstAmount: gst,
                    tdsAmount: tds,
                    baseAmount: base,
                    status: isCountersigned ? (st === 'ACTIVE' ? 'ACTIVE' : st) : (st || 'PENDING'),
                    dateRaw: rawDate,
                    dateLabel: fmtDate(rawDate),
                    amount: total,
                    pdfUrl: c.signedPdfUrl || `/api/v1/brand/${brandId}/contracts/${c.id}/pdf`,
                    rawObj: c
                });
            }
        });

        pendingCamps.forEach((camp) => {
            const total = Number(camp.totalEscrowAmount || 0);
            const base = Math.round((total / 1.18) * 100) / 100;
            const gst = Math.round((total - base) * 100) / 100;
            creatorRows.push({
                id: `MSC-${camp.id}`,
                rawId: camp.id,
                source: 'milestone',
                counterparty: camp.title || `Campaign #${camp.id}`,
                subtitle: 'Pending Escrow Milestone',
                isGst: gst > 0,
                gstAmount: gst,
                tdsAmount: 0,
                baseAmount: base,
                status: 'PENDING',
                dateRaw: camp.createdAt || new Date().toISOString(),
                dateLabel: fmtDate(camp.createdAt || new Date().toISOString()),
                amount: total,
                rawObj: camp
            });
        });

        promoInvoices.forEach((pi) => {
            const code = String(pi.invoiceNumber || '').toUpperCase();
            if (code && seenCodes.has(code)) return;
            if (code) seenCodes.add(code);
            const base = Number(pi.baseAmount || 0);
            const gst = Number(pi.gstAmount || 0);
            const total = Number(pi.totalPaid || (base + gst));
            creatorRows.push({
                id: pi.invoiceNumber || 'INV-BP',
                rawId: pi.invoiceNumber,
                source: 'invoice',
                counterparty: pi.creatorName || 'Creator',
                subtitle: `${pi.promotionTitle || 'Brand Promotion'}${pi.razorpayPaymentId ? ' · Razorpay: ' + pi.razorpayPaymentId : ''}`,
                isGst: gst > 0,
                gstAmount: gst,
                tdsAmount: 0,
                baseAmount: base,
                status: pi.status || 'PAID',
                dateRaw: pi.paymentDate || '',
                dateLabel: fmtDate(pi.paymentDate || ''),
                amount: total,
                rawObj: {
                    invoiceNumber: pi.invoiceNumber,
                    counterpartyName: pi.creatorName,
                    description: pi.promotionTitle,
                    subtotal: base,
                    gstAmount: gst,
                    tdsAmount: 0,
                    totalAmount: total,
                    razorpayPaymentId: pi.razorpayPaymentId || '',
                    status: 'PAID',
                    createdAt: pi.paymentDate
                }
            });
        });

        creatorRows.sort((a, b) => parseDateMs(b.dateRaw) - parseDateMs(a.dateRaw));

        // 3. Subscriptions tab
        const subRows = rzpRows
            .filter((r) => String(r.moduleType || '').toUpperCase() === 'BRAND_SUBSCRIPTION' || String(r.description || '').toLowerCase().includes('brand promotion') || String(r.description || '').toLowerCase().includes('subscription'))
            .map((r) => {
                const txId = r.razorpayPaymentId || r.paymentId || `TXN-${r.id}`;
                const total = Number(r.amount || 0);
                const base = Math.round((total / 1.18) * 100) / 100;
                const gst = Math.round((total - base) * 100) / 100;
                return {
                    id: 'EW-SUB-' + String(txId).slice(-8).toUpperCase(),
                    rawId: r.id,
                    source: 'subscription',
                    counterparty: r.description || 'Brand Subscription Plan',
                    subtitle: `Razorpay: ${txId}`,
                    isGst: true,
                    gstAmount: gst,
                    tdsAmount: 0,
                    baseAmount: base,
                    status: r.status || 'PAID',
                    dateRaw: r.createdAt || r.paymentDate || '',
                    dateLabel: fmtDate(r.createdAt || r.paymentDate),
                    amount: total,
                    rawObj: r
                };
            });

        // 4. Razorpay Logs tab
        const rzpLogRows = rzpRows.map((r) => {
            const txId = r.razorpayPaymentId || r.paymentId || `RZP-${r.id}`;
            const total = Number(r.amount || 0);
            const isGst = String(r.moduleType || '').toUpperCase() === 'BRAND_SUBSCRIPTION' || String(r.moduleType || '').toUpperCase() === 'BRAND_INVOICE' || Number(r.gstAmount || 0) > 0;
            const base = isGst ? Math.round((total / 1.18) * 100) / 100 : total;
            const gst = isGst ? Math.round((total - base) * 100) / 100 : 0;
            return {
                id: txId,
                rawId: r.id,
                source: 'razorpay',
                counterparty: r.description || r.moduleType || 'Razorpay Checkout',
                subtitle: r.orderId || r.razorpayOrderId || 'Verified Gateway Log',
                isGst,
                gstAmount: gst,
                tdsAmount: 0,
                baseAmount: base,
                status: r.status || 'PAID',
                dateRaw: r.createdAt || r.paymentDate || '',
                dateLabel: fmtDate(r.createdAt || r.paymentDate),
                amount: total,
                rawObj: r
            };
        });

        state.ledgerRows = {
            creator: creatorRows,
            subscriptions: subRows,
            razorpay: rzpLogRows
        };
    }

    function renderKPIs() {
        const ov = state.paymentsOverview || {};
        const summary = ov.summary || {};
        const contracts = state.contracts || [];
        const creatorRows = state.ledgerRows.creator || [];
        const subRows = state.ledgerRows.subscriptions || [];

        // Total Paid Out
        const paidPro = Number(summary.paidInr || 0);
        const paidInv = creatorRows.filter((r) => r.source === 'invoice' && String(r.status).toUpperCase() === 'PAID').reduce((s, r) => s + Number(r.amount || 0), 0);
        const paidSub = subRows.filter((r) => String(r.status).toUpperCase() === 'PAID').reduce((s, r) => s + Number(r.amount || 0), 0);
        const totalPaidOut = paidPro + paidInv + paidSub;

        // Monthly trend
        const now = new Date();
        const curYm = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`;
        const prevDate = new Date(now.getFullYear(), now.getMonth() - 1, 1);
        const prevYm = `${prevDate.getFullYear()}-${String(prevDate.getMonth() + 1).padStart(2, '0')}`;
        let curMonthPaid = 0;
        let prevMonthPaid = 0;
        [...creatorRows, ...subRows].forEach((r) => {
            if (String(r.status).toUpperCase() !== 'PAID') return;
            const ms = parseDateMs(r.dateRaw);
            if (!ms) return;
            const d = new Date(ms);
            const ym = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
            if (ym === curYm) curMonthPaid += Number(r.amount || 0);
            if (ym === prevYm) prevMonthPaid += Number(r.amount || 0);
        });
        const pctTrend = prevMonthPaid > 0 ? Math.round(((curMonthPaid - prevMonthPaid) / prevMonthPaid) * 100) : (curMonthPaid > 0 ? 100 : 0);

        // Pending Milestones
        const pendingRows = creatorRows.filter((r) => String(r.status).toUpperCase() === 'PENDING');
        const pendingAmt = pendingRows.reduce((s, r) => s + Number(r.amount || 0), 0);

        // Active Contracts (countersigned / active)
        const activeContracts = contracts.filter((c) => {
            const st = String(c.status || '').toUpperCase();
            return st === 'ACTIVE' || st === 'BRAND_COUNTERSIGNED' || Boolean(c.brandCountersigned);
        });

        // Claimable GST (ITC)
        const totalGstItc = [...creatorRows, ...subRows]
            .filter((r) => r.isGst && ['PAID', 'ACTIVE'].includes(String(r.status).toUpperCase()))
            .reduce((s, r) => s + Number(r.gstAmount || 0), 0);

        // TDS Deducted (strictly ₹0 for creators <= ₹30,000 annual total)
        const totalTds = creatorRows
            .filter((r) => ['PAID', 'ACTIVE'].includes(String(r.status).toUpperCase()))
            .reduce((s, r) => s + Number(r.tdsAmount || 0), 0);

        if ($('#bfKpiPaidOut')) $('#bfKpiPaidOut').textContent = inr(totalPaidOut);
        if ($('#bfKpiPaidTrend')) {
            const sign = pctTrend >= 0 ? '+' : '';
            $('#bfKpiPaidTrend').innerHTML = `<span class="bf-trend-pill">${sign}${pctTrend}% vs last mo</span><span>This mo: ${inr(curMonthPaid)}</span>`;
        }
        if ($('#bfKpiPendingCount')) $('#bfKpiPendingCount').textContent = String(pendingRows.length);
        if ($('#bfKpiPendingAmt')) $('#bfKpiPendingAmt').textContent = `${inr(pendingAmt)} awaiting payout`;
        if ($('#bfKpiActiveContracts')) $('#bfKpiActiveContracts').textContent = String(activeContracts.length);
        if ($('#bfKpiActiveSub')) {
            const firstCode = activeContracts[0]?.contractCode ? `Incl. ${esc(activeContracts[0].contractCode)}` : 'Countersigned & active';
            $('#bfKpiActiveSub').textContent = firstCode;
        }
        if ($('#bfKpiGstItc')) $('#bfKpiGstItc').textContent = inr(totalGstItc);
        if ($('#bfKpiTds')) $('#bfKpiTds').textContent = inr(totalTds);
        if ($('#bfKpiTdsSub')) {
            $('#bfKpiTdsSub').textContent = totalTds === 0 ? '₹0 (All creators ≤ ₹30,000/yr)' : '10% TDS (> ₹30,000/yr)';
        }
    }

    function renderMonthlyChart() {
        const box = $('#bfMonthlyChart');
        if (!box) return;
        const monthsCount = Number($('#bfChartRange')?.value || state.chartMonths || 6);
        const now = new Date();
        const buckets = [];
        const bucketMap = new Map();

        for (let i = monthsCount - 1; i >= 0; i--) {
            const d = new Date(now.getFullYear(), now.getMonth() - i, 1);
            const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
            const label = d.toLocaleDateString('en-IN', { month: 'short' });
            const item = { key, label, base: 0, tax: 0 };
            buckets.push(item);
            bucketMap.set(key, item);
        }

        [...state.ledgerRows.creator, ...state.ledgerRows.subscriptions].forEach((r) => {
            const st = String(r.status || '').toUpperCase();
            if (!['PAID', 'ACTIVE'].includes(st)) return;
            const ms = parseDateMs(r.dateRaw);
            if (!ms) return;
            const d = new Date(ms);
            const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
            const b = bucketMap.get(key);
            if (!b) return;
            const tax = Number(r.gstAmount || 0) + Number(r.tdsAmount || 0);
            const base = Math.max(0, Number(r.baseAmount || (Number(r.amount || 0) - tax)));
            b.base += base;
            b.tax += tax;
        });

        const maxVal = Math.max(1000, ...buckets.map((b) => Math.max(b.base, b.tax)));
        box.innerHTML = buckets.map((b) => {
            const baseH = b.base > 0 ? Math.max(8, Math.round((b.base / maxVal) * 155)) : 4;
            const taxH = b.tax > 0 ? Math.max(6, Math.round((b.tax / maxVal) * 155)) : 4;
            return `
                <div class="bf-chart-col" title="${esc(b.label)}: Base ${inr(b.base)} | Taxes/Fees ${inr(b.tax)}">
                    <div class="bf-bar-pair">
                        <div class="bf-bar bf-bar-base" style="height:${baseH}px" title="Creator Base Fee: ${inr(b.base)}"></div>
                        <div class="bf-bar bf-bar-tax" style="height:${taxH}px" title="Taxes / Fees: ${inr(b.tax)}"></div>
                    </div>
                    <div class="bf-bar-label">${esc(b.label)}</div>
                </div>
            `;
        }).join('');
    }

    function renderRecentActivity() {
        const box = $('#bfRecentActivity');
        if (!box) return;
        const events = [];

        (state.contracts || []).forEach((c) => {
            events.push({
                icon: '📜',
                title: `${c.contractCode || 'Contract'} — ${c.professionalName || c.title || 'Creator'}`,
                meta: `Contract ${String(c.status || 'ACTIVE').replace(/_/g, ' ')} • ${fmtDate(c.countersignedAt || c.signedAt || c.createdAt)}`,
                status: ['ACTIVE', 'BRAND_COUNTERSIGNED'].includes(String(c.status || '').toUpperCase()) ? 'ACTIVE' : c.status,
                ms: parseDateMs(c.countersignedAt || c.signedAt || c.createdAt)
            });
        });

        (state.razorpayHistory || []).forEach((r) => {
            const isSub = String(r.moduleType || '').toUpperCase() === 'BRAND_SUBSCRIPTION';
            events.push({
                icon: isSub ? '✦' : '💳',
                title: r.description || (isSub ? 'Subscription Renewal' : 'Razorpay Payment'),
                meta: `${inr(r.amount)} • ${fmtDate(r.createdAt || r.paymentDate)}`,
                status: r.status || 'PAID',
                ms: parseDateMs(r.createdAt || r.paymentDate)
            });
        });

        (state.ledgerRows.creator || []).filter((r) => r.source === 'invoice' || r.source === 'pro_payment').forEach((r) => {
            events.push({
                icon: '🧾',
                title: `${r.id} — ${r.counterparty}`,
                meta: `${inr(r.amount)} • ${r.dateLabel}`,
                status: r.status,
                ms: parseDateMs(r.dateRaw)
            });
        });

        events.sort((a, b) => b.ms - a.ms);
        const top = events.slice(0, 8);
        box.innerHTML = top.length ? top.map((ev) => `
            <div class="bf-feed-item">
                <div class="bf-feed-left">
                    <div class="bf-feed-ico">${ev.icon}</div>
                    <div>
                        <div class="bf-feed-title">${esc(ev.title)}</div>
                        <div class="bf-feed-meta">${esc(ev.meta)}</div>
                    </div>
                </div>
                ${statusPillHtml(ev.status)}
            </div>
        `).join('') : '<div class="muted" style="font-size:13px;padding:14px 0">No recent billing or contract activity yet.</div>';
    }

    function renderLedgerTable() {
        const tbody = $('#bfLedgerBody');
        if (!tbody) return;
        const tab = state.activeTab || 'creator';
        const q = (state.searchQuery || '').trim().toLowerCase();

        if ($('#bfTabCountCreator')) $('#bfTabCountCreator').textContent = `(${state.ledgerRows.creator.length})`;
        if ($('#bfTabCountSub')) $('#bfTabCountSub').textContent = `(${state.ledgerRows.subscriptions.length})`;
        if ($('#bfTabCountRzp')) $('#bfTabCountRzp').textContent = `(${state.ledgerRows.razorpay.length})`;

        const rows = (state.ledgerRows[tab] || []).filter((r) => {
            if (!q) return true;
            return `${r.id} ${r.counterparty} ${r.subtitle} ${r.status}`.toLowerCase().includes(q);
        });

        if (!rows.length) {
            tbody.innerHTML = `<tr><td colspan="7" class="muted" style="text-align:center;padding:24px">No matching records found.</td></tr>`;
            const wrap = tbody.closest('.bf-table-wrap');
            if (wrap) { wrap.style.maxHeight = ''; wrap.style.overflowY = ''; }
            return;
        }

        tbody.innerHTML = rows.map((r, idx) => {
            const isPending = String(r.status || '').toUpperCase() === 'PENDING' && (r.source === 'invoice' || r.source === 'milestone');
            return `
                <tr>
                    <td>
                        <div style="font-weight:800;color:#6e1111">${esc(r.id)}</div>
                        <div style="font-size:11px;color:#5c3a36">${esc(r.subtitle)}</div>
                    </td>
                    <td><strong>${esc(r.counterparty)}</strong></td>
                    <td>${taxTypePillHtml(r.isGst)}</td>
                    <td>${statusPillHtml(r.status)}</td>
                    <td style="white-space:nowrap">${esc(r.dateLabel)}</td>
                    <td><strong>${inr(r.amount)}</strong></td>
                    <td style="text-align:right;white-space:nowrap">
                        ${isPending ? `<button type="button" class="bf-pay-btn" data-bf-pay="${idx}">Pay Now</button>` : ''}
                        <button type="button" class="bf-dl-btn" data-bf-dl="${idx}">⬇ Download PDF</button>
                    </td>
                </tr>
            `;
        }).join('');

        // Show vertical scrollbar after 10 rows with exact measured height
        const wrap = tbody.closest('.bf-table-wrap');
        if (wrap) {
            if (rows.length > 10) {
                requestAnimationFrame(() => {
                    const theadH = wrap.querySelector('thead')?.getBoundingClientRect().height || 40;
                    const trs = Array.from(tbody.querySelectorAll('tr')).slice(0, 10);
                    const rowsH = trs.reduce((sum, tr) => sum + tr.getBoundingClientRect().height, 0);
                    wrap.style.maxHeight = `${Math.ceil(theadH + rowsH + 2)}px`;
                    wrap.style.overflowY = 'auto';
                });
            } else {
                wrap.style.maxHeight = '';
                wrap.style.overflowY = '';
            }
        }

        tbody.querySelectorAll('[data-bf-dl]').forEach((btn) => {
            btn.onclick = () => downloadRowPdf(rows[Number(btn.dataset.bfDl)]);
        });
        tbody.querySelectorAll('[data-bf-pay]').forEach((btn) => {
            btn.onclick = () => payPendingRow(rows[Number(btn.dataset.bfPay)], btn);
        });
    }

    function downloadRowPdf(row) {
        if (!row) return;
        if (row.source === 'contract' && row.pdfUrl) {
            const a = document.createElement('a');
            a.href = row.pdfUrl;
            a.download = `${row.id}.pdf`;
            document.body.appendChild(a);
            a.click();
            a.remove();
            return;
        }
        if (window.EWInvoicePdf && typeof window.EWInvoicePdf.download === 'function') {
            window.EWInvoicePdf.download({
                invoiceNumber: row.id,
                title: `${row.subtitle} — ${row.counterparty}`,
                status: row.status,
                subtotal: row.baseAmount,
                gstAmount: row.gstAmount,
                tdsAmount: row.tdsAmount,
                totalAmount: row.amount,
                createdAt: row.dateRaw,
                paymentReference: row.rawObj?.razorpayPaymentId || row.id
            });
            return;
        }
        if (typeof window.downloadGstInvoice === 'function') {
            window.downloadGstInvoice(row.rawObj || row);
        }
    }

    async function payPendingRow(row, btn) {
        if (!row) return;
        const brandId = getBrandId();
        btn.disabled = true;
        try {
            if (row.source === 'milestone' && typeof window.fundCampaignEscrowAction === 'function') {
                await window.fundCampaignEscrowAction(row.rawId, Number(row.amount || 0), btn);
            } else if (row.source === 'invoice') {
                if (!window.EWRazorpay) throw new Error('Razorpay Checkout utility is not loaded.');
                await window.EWRazorpay.checkout({
                    amount: Number(row.amount || 0),
                    currency: 'INR',
                    receipt: 'brand_inv_' + row.rawId,
                    description: 'Brand Promotion Invoice ' + row.id,
                    buttonEl: btn,
                    metadata: { moduleType: 'BRAND_INVOICE', brandId, invoiceId: row.rawId }
                });
            }
            await loadAllBillingData();
        } catch (err) {
            if (!err?.cancelled) alert('Payment failed: ' + err.message);
        } finally {
            btn.disabled = false;
        }
    }

    function exportGstItcCsv() {
        const rows = [...state.ledgerRows.creator, ...state.ledgerRows.subscriptions].filter((r) => r.isGst);
        const header = ['Invoice #', 'Counterparty', 'Tax Type', 'Status', 'Date', 'Base Fee (INR)', 'GST 18% (INR)', 'TDS (INR)', 'Total (INR)'];
        const csvLines = [
            header.join(','),
            ...rows.map((r) => [
                `"${String(r.id).replace(/"/g, '""')}"`,
                `"${String(r.counterparty).replace(/"/g, '""')}"`,
                '"18% GST Invoice"',
                `"${String(r.status).replace(/"/g, '""')}"`,
                `"${String(r.dateLabel).replace(/"/g, '""')}"`,
                Number(r.baseAmount || 0).toFixed(2),
                Number(r.gstAmount || 0).toFixed(2),
                Number(r.tdsAmount || 0).toFixed(2),
                Number(r.amount || 0).toFixed(2)
            ].join(','))
        ];
        const blob = new Blob([csvLines.join('\n')], { type: 'text/csv;charset=utf-8;' });
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `EW-GST-ITC-Sheet-${new Date().toISOString().slice(0, 10)}.csv`;
        document.body.appendChild(a);
        a.click();
        a.remove();
        URL.revokeObjectURL(url);
    }

    // ── Pay Creator Milestone Modal ──
    function getSelectedCreatorAnnualTotal() {
        const sel = $('#bfModalCreator');
        const opt = sel?.selectedOptions?.[0];
        return Number(opt?.dataset?.annual || 0);
    }

    function updateModalTaxCalc() {
        const base = Math.max(0, Number($('#bfModalBaseFee')?.value || 0));
        const gstOn = Boolean($('#bfModalGstToggle')?.checked);
        const gst = gstOn ? Math.round(base * 0.18 * 100) / 100 : 0;
        const priorAnnual = getSelectedCreatorAnnualTotal();
        const projectedAnnual = priorAnnual + base;
        const tds = projectedAnnual <= 30000 ? 0 : Math.round(base * 0.10 * 100) / 100;
        const total = Math.max(0, Math.round((base + gst - tds) * 100) / 100);

        if ($('#bfCalcBase')) $('#bfCalcBase').textContent = inr(base);
        if ($('#bfCalcGst')) $('#bfCalcGst').textContent = inr(gst);
        if ($('#bfCalcTds')) $('#bfCalcTds').textContent = tds > 0 ? '-' + inr(tds) : '₹0';
        if ($('#bfCalcTdsNote')) {
            $('#bfCalcTdsNote').textContent = projectedAnnual <= 30000
                ? `(Annual ${inr(projectedAnnual)} ≤ ₹30,000 → Exempt)`
                : `(Annual ${inr(projectedAnnual)} > ₹30,000 → 10%)`;
        }
        if ($('#bfCalcTotal')) $('#bfCalcTotal').textContent = inr(total);
        return { base, gst, tds, total };
    }

    function openPayCreatorModal() {
        const modal = $('#bfPayCreatorModal');
        if (!modal) return;
        const creatorSel = $('#bfModalCreator');
        const contractSel = $('#bfModalContract');
        const dateEl = $('#bfModalDate');
        if (dateEl && !dateEl.value) dateEl.value = new Date().toISOString().slice(0, 10);

        const ov = state.paymentsOverview || {};
        const pros = Array.isArray(ov.professionals) ? ov.professionals : [];
        const talents = Array.isArray(state.talents) ? state.talents : [];
        const seenIds = new Set();
        const options = ['<option value="">-- Select Creator --</option>'];

        pros.forEach((p) => {
            const id = String(p.professionalId || '');
            if (!id || seenIds.has(id)) return;
            seenIds.add(id);
            const annual = state.creatorAnnualTotals.get(String(p.professionalName || '').toLowerCase()) || Number(p.paidInr || 0);
            options.push(`<option value="${esc(id)}" data-name="${esc(p.professionalName)}" data-annual="${annual}">${esc(p.professionalName)} (Annual: ${inr(annual)})</option>`);
        });
        talents.forEach((t) => {
            const id = String(t.id || '');
            if (!id || seenIds.has(id)) return;
            seenIds.add(id);
            const annual = state.creatorAnnualTotals.get(String(t.fullName || '').toLowerCase()) || 0;
            options.push(`<option value="${esc(id)}" data-name="${esc(t.fullName)}" data-annual="${annual}">${esc(t.fullName)} (Annual: ${inr(annual)})</option>`);
        });
        if (creatorSel) creatorSel.innerHTML = options.join('');

        if (contractSel) {
            const cOpts = ['<option value="">-- Optional --</option>'];
            (state.contracts || []).forEach((c) => {
                cOpts.push(`<option value="${esc(c.contractCode || c.id)}" data-camp="${esc(c.campaignId || '')}">${esc(c.contractCode || 'CON-' + c.id)} — ${esc(c.professionalName || c.title || '')}</option>`);
            });
            contractSel.innerHTML = cOpts.join('');
        }

        if ($('#bfModalStatus')) $('#bfModalStatus').textContent = '';
        updateModalTaxCalc();
        modal.hidden = false;
    }

    function closePayCreatorModal() {
        const modal = $('#bfPayCreatorModal');
        if (modal) modal.hidden = true;
    }

    async function handlePayCreatorSubmit(e) {
        e.preventDefault();
        const statusEl = $('#bfModalStatus');
        const submitBtn = $('#bfModalSubmit');
        const creatorId = $('#bfModalCreator')?.value;
        const creatorName = $('#bfModalCreator')?.selectedOptions?.[0]?.dataset?.name || 'Creator';
        const contractCode = $('#bfModalContract')?.value || '';
        const titleRaw = $('#bfModalTitle')?.value?.trim();
        const method = $('#bfModalMethod')?.value || 'RAZORPAY';
        const paymentDate = $('#bfModalDate')?.value || new Date().toISOString().slice(0, 10);
        const { base, gst, tds, total } = updateModalTaxCalc();

        if (!creatorId || !titleRaw || base <= 0) {
            if (statusEl) statusEl.textContent = 'Please select a creator and enter a valid milestone title & base fee.';
            return;
        }

        submitBtn.disabled = true;
        if (statusEl) statusEl.textContent = 'Processing milestone payout…';
        try {
            const title = contractCode ? `[${contractCode}] ${titleRaw}` : titleRaw;
            const gstLabel = gst > 0 ? `18% GST: ${inr(gst)}` : 'Non-GST Voucher';
            const tdsLabel = tds > 0 ? `10% TDS: ${inr(tds)}` : 'TDS: ₹0 (≤ ₹30,000/yr)';
            const notes = `${gstLabel} · ${tdsLabel} · Net: ${inr(total)}`;

            if (method === 'RAZORPAY' && window.EWRazorpay) {
                await window.EWRazorpay.checkout({
                    amount: total,
                    currency: 'INR',
                    receipt: `creator_ms_${Date.now()}`,
                    description: `${title} — ${creatorName}`,
                    buttonEl: submitBtn,
                    metadata: { moduleType: 'BRAND_PRO_PAYMENT', brandId: getBrandId(), receiverId: Number(creatorId), gstAmount: gst }
                });
            }

            await apiFetch('/api/v1/brand/payments', {
                method: 'POST',
                body: JSON.stringify({
                    receiverId: Number(creatorId),
                    title,
                    amountInr: total,
                    paymentStatus: 'PAID',
                    paymentMethod: method,
                    paymentDate,
                    notes
                })
            });

            if (statusEl) statusEl.textContent = 'Payout recorded & receipt generated.';
            $('#bfPayCreatorForm')?.reset();
            await loadAllBillingData();
            setTimeout(closePayCreatorModal, 700);
        } catch (err) {
            if (!err?.cancelled && statusEl) statusEl.textContent = 'Error: ' + err.message;
        } finally {
            submitBtn.disabled = false;
        }
    }

    async function loadAllBillingData() {
        const brandId = getBrandId();
        const [invoices, overview, contractsRes, rzpHistory, camps, talents, promoInvoices] = await Promise.all([
            apiFetch(`/api/v1/brand/${brandId}/invoices`).catch(() => []),
            apiFetch('/api/v1/brand/payments/overview').catch(() => ({})),
            apiFetch(`/api/v1/brand/${brandId}/contracts?status=ALL&q=`).catch(() => ({ contracts: [] })),
            apiFetch('/api/payments/my').catch(() => []),
            apiFetch(`/api/v1/brand/${brandId}/direct-hire/campaigns`).catch(() => []),
            apiFetch(`/api/v1/brand/${brandId}/talents`).catch(() => []),
            apiFetch(`/api/v1/brand/${brandId}/promotions/invoices`).catch(() => [])
        ]);

        state.invoices = Array.isArray(invoices) ? invoices : [];
        state.paymentsOverview = overview || {};
        state.contracts = Array.isArray(contractsRes?.contracts) ? contractsRes.contracts : (Array.isArray(contractsRes) ? contractsRes : []);
        state.razorpayHistory = Array.isArray(rzpHistory) ? rzpHistory : [];
        state.pendingCampaigns = (Array.isArray(camps) ? camps : []).filter((c) => !c.escrowFunded && c.status === 'READY_FOR_ESCROW' && Number(c.totalEscrowAmount || 0) > 0);
        state.talents = Array.isArray(talents) ? talents : [];
        state.promoInvoices = Array.isArray(promoInvoices) ? promoInvoices : [];

        buildUnifiedData();
        renderKPIs();
        renderMonthlyChart();
        renderRecentActivity();
        renderLedgerTable();
    }

    function bindEvents() {
        $('#bfSearchInput')?.addEventListener('input', (e) => {
            state.searchQuery = e.target.value || '';
            renderLedgerTable();
        });

        $('#bfChartRange')?.addEventListener('change', (e) => {
            state.chartMonths = Number(e.target.value || 6);
            renderMonthlyChart();
        });

        $$('.bf-pill-tab').forEach((tab) => {
            tab.addEventListener('click', () => {
                $$('.bf-pill-tab').forEach((t) => t.classList.remove('active'));
                tab.classList.add('active');
                state.activeTab = tab.dataset.bfTab || 'creator';
                renderLedgerTable();
            });
        });

        $('#bfHeaderPayBtn')?.addEventListener('click', openPayCreatorModal);
        $('#bfQaPayMilestone')?.addEventListener('click', openPayCreatorModal);
        $('#bfQaCreateContract')?.addEventListener('click', () => {
            if (window.ewBrandPortal?.setPage) window.ewBrandPortal.setPage('contracts');
            setTimeout(() => { $('#openContractEditorBtn')?.click(); }, 150);
        });
        $('#bfQaExportGst')?.addEventListener('click', exportGstItcCsv);
        $('#bfQaManagePlan')?.addEventListener('click', () => {
            if (window.ewBrandPortal?.setPage) window.ewBrandPortal.setPage('subscription');
        });

        $('#bfModalClose')?.addEventListener('click', closePayCreatorModal);
        $('#bfModalCancel')?.addEventListener('click', closePayCreatorModal);
        $('#bfModalCreator')?.addEventListener('change', updateModalTaxCalc);
        $('#bfModalBaseFee')?.addEventListener('input', updateModalTaxCalc);
        $('#bfModalGstToggle')?.addEventListener('change', updateModalTaxCalc);
        $('#bfPayCreatorForm')?.addEventListener('submit', handlePayCreatorSubmit);
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', bindEvents);
    } else {
        bindEvents();
    }

    window.ewBrandBilling = {
        load: loadAllBillingData,
        openPayModal: openPayCreatorModal
    };
})();
