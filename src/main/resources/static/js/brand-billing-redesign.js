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

    function getBrandProfileMeta() {
        const f = $('#companyForm');
        const brandName = (f?.elements?.brandName?.value || $('#brandLabel')?.textContent || 'Brand Workspace').trim();
        const legalName = (f?.elements?.legalEntityName?.value || brandName).trim();
        const gstin = (f?.elements?.gstin?.value || '').trim();
        const billingAddress = (f?.elements?.billingAddress?.value || f?.elements?.permanentAddress?.value || '').trim();
        return { brandName, legalName, gstin, billingAddress };
    }

    async function apiFetch(url, opts = {}) {
        const jwt = sessionStorage.getItem('ew_brand_jwt');
        const res = await fetch(url, {
            cache: 'no-store',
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
        activeTab: 'invoices',
        searchQuery: '',
        txFilters: { idQuery: '', type: 'ALL', campaign: 'ALL', from: '', to: '' },
        chartMonths: 6,
        invoices: [],
        contracts: [],
        paymentsOverview: {},
        razorpayHistory: [],
        pendingCampaigns: [],
        promoInvoices: [],
        talents: [],
        creatorAnnualTotals: new Map(),
        ledgerRows: { invoices: [], transactions: [], receipts: [] }
    };

    function getCreditNotesKey() {
        return `ew_brand_credit_notes_${getBrandId()}`;
    }

    function loadCreditNotes() {
        try {
            const raw = localStorage.getItem(getCreditNotesKey());
            const parsed = raw ? JSON.parse(raw) : [];
            return Array.isArray(parsed) ? parsed : [];
        } catch (_) {
            return [];
        }
    }

    function saveCreditNote(cn) {
        const list = loadCreditNotes();
        list.unshift(cn);
        localStorage.setItem(getCreditNotesKey(), JSON.stringify(list));
    }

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

    function normalizeStatus(status) {
        const st = String(status || 'PENDING').toUpperCase();
        if (['PAID', 'COMPLETED', 'SETTLED', 'VERIFIED', 'CAPTURED', 'RELEASED', 'ACTIVE', 'COUNTERSIGNED', 'BRAND_COUNTERSIGNED', 'SIGNED'].includes(st)) {
            return 'Completed';
        }
        if (['FAILED', 'CANCELLED', 'DECLINED', 'ERROR'].includes(st)) {
            return 'Failed';
        }
        return 'Pending';
    }

    function statusPillHtml(status) {
        const norm = normalizeStatus(status);
        if (norm === 'Completed') return `<span class="bf-status-pill bf-st-paid">● Completed</span>`;
        if (norm === 'Failed') return `<span class="bf-status-pill bf-st-failed">● Failed</span>`;
        return `<span class="bf-status-pill bf-st-pending">● Pending</span>`;
    }

    function buildUnifiedData() {
        const brandId = getBrandId();
        const ov = state.paymentsOverview || {};
        const payments = Array.isArray(ov.payments) ? ov.payments : [];
        const contracts = Array.isArray(state.contracts) ? state.contracts : [];
        const invoices = Array.isArray(state.invoices) ? state.invoices : [];
        const rzpRows = Array.isArray(state.razorpayHistory) ? state.razorpayHistory : [];
        const pendingCamps = Array.isArray(state.pendingCampaigns) ? state.pendingCampaigns : [];
        const promoInvoices = Array.isArray(state.promoInvoices) ? state.promoInvoices : [];
        const bphPayments = Array.isArray(state.bphPayments) ? state.bphPayments : [];
        const sponsorshipTxns = Array.isArray(state.sponsorshipTxns) ? state.sponsorshipTxns : [];
        const onsiteTxns = Array.isArray(state.onsiteTxns) ? state.onsiteTxns : [];
        const creditNotes = loadCreditNotes();

        // 1. Annual payout per creator (to enforce <= ₹30,000 TDS = ₹0 rule)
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

        const invoiceList = [];
        const txList = [];
        const receiptList = [];
        const seenInvCodes = new Set();
        const seenTxIds = new Set();

        const pushTx = (tx) => {
            const key = String(tx.txId || '').toUpperCase();
            if (key && seenTxIds.has(key)) return;
            if (key) seenTxIds.add(key);
            txList.push(tx);
            if (normalizeStatus(tx.status) === 'Completed' && Number(tx.amount || 0) > 0) {
                receiptList.push({
                    receiptNo: tx.receiptNo || `RCPT-${String(tx.txId || tx.rawId || receiptList.length + 1).slice(-8).toUpperCase()}`,
                    txId: tx.txId,
                    counterparty: tx.counterparty || 'Entertainment World',
                    purpose: tx.description,
                    dateRaw: tx.dateRaw,
                    dateLabel: tx.dateLabel,
                    amount: Number(tx.amount || 0),
                    status: tx.status,
                    chargeType: tx.chargeType,
                    campaignName: tx.campaignName,
                    invoiceRef: tx.invoiceRef,
                    paymentRef: tx.paymentRef,
                    baseAmount: tx.baseAmount,
                    gstAmount: tx.gstAmount,
                    tdsAmount: tx.tdsAmount,
                    discount: tx.discount || 0,
                    rawObj: tx.rawObj
                });
            }
        };

        // 2. Formal Brand Invoices (/api/v1/brand/{id}/invoices)
        invoices.forEach((inv) => {
            const code = inv.invoiceNumber || `INV-${inv.id}`;
            seenInvCodes.add(String(code).toUpperCase());
            const sub = Number(inv.subtotal || 0);
            const gst = Number(inv.gstAmount || 0);
            const discount = Number(inv.discountAmount || 0);
            const creatorName = inv.counterpartyName || inv.creatorName || inv.professionalName || 'Brand Service / Platform';
            const annual = annualByCreator.get(creatorName.toLowerCase()) || sub;
            const tds = annual <= 30000 ? 0 : Number(inv.tdsAmount ?? (sub * 0.10));
            const total = Math.max(0, Math.round((sub - discount + gst - tds) * 100) / 100);
            const rawDate = inv.createdAt || inv.updatedAt || '';
            const status = inv.status || 'PENDING';
            const desc = inv.description || 'Platform Service / Campaign Charge';
            const cnMatch = creditNotes.find((cn) => String(cn.invoiceId) === String(code));

            // Tax Invoice Rule: ONLY when amount > ₹0 AND tax (GST) is applicable (gst > 0)
            if (total > 0 && gst > 0) {
                invoiceList.push({
                    id: code,
                    rawId: inv.id,
                    source: 'invoice',
                    chargeType: 'BRAND_INVOICE',
                    counterparty: creatorName,
                    description: desc,
                    campaignName: inv.campaignTitle || '',
                    baseAmount: sub,
                    discount,
                    gstAmount: gst,
                    tdsAmount: tds,
                    amount: total,
                    status,
                    readOnly: true,
                    creditNoteRef: cnMatch ? cnMatch.creditNoteNo : '',
                    dateRaw: rawDate,
                    dateLabel: fmtDate(rawDate),
                    paymentRef: inv.razorpayPaymentId || code,
                    rawObj: inv
                });
            }

            pushTx({
                txId: inv.razorpayPaymentId || code,
                rawId: inv.id,
                source: 'invoice',
                chargeType: 'BRAND_INVOICE',
                type: 'Campaign Payment',
                counterparty: creatorName,
                description: desc,
                campaignName: inv.campaignTitle || '',
                invoiceRef: (total > 0 && gst > 0) ? code : '',
                paymentRef: inv.razorpayPaymentId || code,
                baseAmount: sub,
                discount,
                gstAmount: gst,
                tdsAmount: tds,
                amount: total,
                status,
                dateRaw: rawDate,
                dateLabel: fmtDate(rawDate),
                rawObj: inv
            });
        });

        // 3. Brand Promotion Invoices
        promoInvoices.forEach((pi) => {
            const code = String(pi.invoiceNumber || `INV-BP-${pi.id || '0'}`).toUpperCase();
            if (seenInvCodes.has(code)) return;
            seenInvCodes.add(code);
            const base = Number(pi.baseAmount || 0);
            const gst = Number(pi.gstAmount || 0);
            const total = Number(pi.totalPaid || (base + gst));
            const rawDate = pi.paymentDate || '';
            const status = pi.status || 'PAID';
            const cnMatch = creditNotes.find((cn) => String(cn.invoiceId) === String(code));

            if (total > 0 && gst > 0) {
                invoiceList.push({
                    id: code,
                    rawId: code,
                    source: 'promo_invoice',
                    chargeType: 'CAMPAIGN_PAYMENT',
                    counterparty: pi.creatorName || 'Creator Promotion',
                    description: pi.promotionTitle || 'Brand Promotion Campaign',
                    campaignName: pi.promotionTitle || '',
                    baseAmount: base,
                    discount: 0,
                    gstAmount: gst,
                    tdsAmount: 0,
                    amount: total,
                    status,
                    readOnly: true,
                    creditNoteRef: cnMatch ? cnMatch.creditNoteNo : '',
                    dateRaw: rawDate,
                    dateLabel: fmtDate(rawDate),
                    paymentRef: pi.razorpayPaymentId || code,
                    rawObj: pi
                });
            }

            pushTx({
                txId: pi.razorpayPaymentId || code,
                rawId: code,
                source: 'promo_invoice',
                chargeType: gst > 0 ? 'CAMPAIGN_PAYMENT' : 'BRAND_INVITATION_PAYOUT',
                type: gst > 0 ? 'Campaign Payment' : 'Payout',
                counterparty: pi.creatorName || 'Creator',
                description: pi.promotionTitle || 'Brand Promotion Payout',
                campaignName: pi.promotionTitle || '',
                invoiceRef: (total > 0 && gst > 0) ? code : '',
                paymentRef: pi.razorpayPaymentId || code,
                baseAmount: base,
                discount: 0,
                gstAmount: gst,
                tdsAmount: 0,
                amount: total,
                status,
                dateRaw: rawDate,
                dateLabel: fmtDate(rawDate),
                rawObj: pi
            });
        });

        // 3b. Brand <-> Production House Promotion Milestone Payments
        bphPayments.forEach((bp) => {
            if (String(bp.status || '').toUpperCase() !== 'RELEASED') return;
            const ref = String(bp.paymentRef || `BPH-MS-${bp.id}`).toUpperCase();
            const amt = Number(bp.amount || 0);
            if (amt <= 0) return;
            const rawDate = bp.paymentReleasedAt || bp.approvedAt || '';
            const desc = `${bp.productName || 'Promotion Request'} — ${bp.title || 'Milestone'}`;

            if (!seenInvCodes.has(ref)) {
                seenInvCodes.add(ref);
                invoiceList.push({
                    id: ref,
                    rawId: ref,
                    source: 'bph_payment',
                    chargeType: 'PRODUCTION_HOUSE_PAYMENT',
                    counterparty: bp.productionHouseName || 'Production House',
                    description: desc,
                    campaignName: bp.productName || '',
                    baseAmount: amt,
                    discount: 0,
                    gstAmount: 0,
                    tdsAmount: 0,
                    amount: amt,
                    status: 'PAID',
                    readOnly: true,
                    creditNoteRef: '',
                    dateRaw: rawDate,
                    dateLabel: fmtDate(rawDate),
                    paymentRef: ref,
                    rawObj: bp
                });
            }

            pushTx({
                txId: ref,
                rawId: ref,
                source: 'bph_payment',
                chargeType: 'PRODUCTION_HOUSE_PAYMENT',
                type: 'Promotion Milestone',
                counterparty: bp.productionHouseName || 'Production House',
                description: desc,
                campaignName: bp.productName || '',
                invoiceRef: ref,
                paymentRef: ref,
                baseAmount: amt,
                discount: 0,
                gstAmount: 0,
                tdsAmount: 0,
                amount: amt,
                status: 'PAID',
                dateRaw: rawDate,
                dateLabel: fmtDate(rawDate),
                rawObj: bp
            });
        });

        // 3c. Production House Sponsorship Milestone Payments (Online & Mutual-Confirmed Offline/Cash)
        try {
            sponsorshipTxns.forEach((st) => {
                if (!st) return;
                const amt = Number(st.totalAmount || 0);
                if (amt <= 0) return;
                const rawId = st.id || st.dealId || Date.now();
                const invNo = String(st.invoiceNumber || `INV-SP-${rawId}`).toUpperCase();
                const rcptNo = `RCPT-SP-${rawId}`;
                const refNo = String(st.referenceNumber || st.transactionId || invNo);
                const rawDate = st.confirmedAt || '';
                const milestoneLabel = String(st.milestoneType || '').toUpperCase().includes('FINAL')
                    ? 'Final 50% Sponsorship' : 'Advance 50% Sponsorship';
                const desc = `${st.projectTitle || 'Studio Project'} — ${milestoneLabel}`;
                const counterparty = st.counterpartyName || st.productionHouseName || 'Production House';
                const modeLabel = st.paymentMode || 'ONLINE';
                const baseAmt = Number(st.baseAmount || 0);
                const gstAmt = Number(st.gstAmount || 0);

                if (!seenInvCodes.has(invNo)) {
                    seenInvCodes.add(invNo);
                    invoiceList.push({
                        id: invNo,
                        rawId: invNo,
                        source: 'sponsorship_payment',
                        chargeType: 'PRODUCTION_HOUSE_SPONSORSHIP',
                        counterparty,
                        description: desc,
                        campaignName: st.projectTitle || '',
                        baseAmount: baseAmt,
                        discount: 0,
                        gstAmount: gstAmt,
                        tdsAmount: 0,
                        amount: amt,
                        status: 'PAID',
                        readOnly: true,
                        creditNoteRef: '',
                        dateRaw: rawDate,
                        dateLabel: fmtDate(rawDate),
                        paymentRef: refNo,
                        rawObj: st
                    });
                }

                pushTx({
                    receiptNo: rcptNo,
                    txId: refNo,
                    rawId: rcptNo,
                    source: 'sponsorship_payment',
                    chargeType: 'PRODUCTION_HOUSE_SPONSORSHIP',
                    type: `Sponsorship (${modeLabel})`,
                    counterparty,
                    description: desc,
                    campaignName: st.projectTitle || '',
                    invoiceRef: invNo,
                    paymentRef: refNo,
                    baseAmount: baseAmt,
                    discount: 0,
                    gstAmount: gstAmt,
                    tdsAmount: 0,
                    amount: amt,
                    status: 'PAID',
                    dateRaw: rawDate,
                    dateLabel: fmtDate(rawDate),
                    rawObj: st
                });
            });
        } catch (err) {
            console.warn('Sponsorship billing merge skipped:', err);
        }

        // 3d. Influencer Project Payouts (Online & Mutual-Confirmed Offline)
        try {
            onsiteTxns.forEach((ot) => {
                if (!ot) return;
                const amt = Number(ot.amount || 0);
                if (amt <= 0) return;
                const invNo = String(ot.invoiceNumber || `INV-INF-${ot.id}`).toUpperCase();
                const rcptNo = String(ot.receiptNumber || `RCPT-INF-${ot.id}`);
                const refNo = String(ot.transactionId || invNo);
                const rawDate = ot.date || '';
                const desc = ot.purpose || 'Influencer Project Payout';
                const counterparty = ot.counterpartyName || 'Influencer';
                const modeLabel = ot.paymentMode || 'RAZORPAY';
                const baseAmt = Number(ot.baseAmount || amt);
                const gstAmt = Number(ot.gstAmount || 0);

                if (!seenInvCodes.has(invNo)) {
                    seenInvCodes.add(invNo);
                    invoiceList.push({
                        id: invNo,
                        rawId: invNo,
                        source: 'onsite_influencer_payment',
                        chargeType: 'INFLUENCER_PROJECT_PAYOUT',
                        counterparty,
                        description: desc,
                        campaignName: '',
                        baseAmount: baseAmt,
                        discount: 0,
                        gstAmount: gstAmt,
                        tdsAmount: 0,
                        amount: amt,
                        status: 'PAID',
                        readOnly: true,
                        creditNoteRef: '',
                        dateRaw: rawDate,
                        dateLabel: fmtDate(rawDate),
                        paymentRef: refNo,
                        rawObj: ot
                    });
                }

                pushTx({
                    receiptNo: rcptNo,
                    txId: refNo,
                    rawId: rcptNo,
                    source: 'onsite_influencer_payment',
                    chargeType: 'INFLUENCER_PROJECT_PAYOUT',
                    type: `Influencer (${modeLabel})`,
                    counterparty,
                    description: desc,
                    campaignName: '',
                    invoiceRef: invNo,
                    paymentRef: refNo,
                    baseAmount: baseAmt,
                    discount: 0,
                    gstAmount: gstAmt,
                    tdsAmount: 0,
                    amount: amt,
                    status: 'PAID',
                    dateRaw: rawDate,
                    dateLabel: fmtDate(rawDate),
                    rawObj: ot
                });
            });
        } catch (err) {
            console.warn('Influencer billing merge skipped:', err);
        }

        // 4. Razorpay / Subscription & Platform Charges (ONLY verified/successful payments enter Payment Records)
        rzpRows.forEach((r) => {
            const rawSt = String(r.status || '').toUpperCase();
            if (!['PAID', 'CAPTURED', 'VERIFIED', 'SETTLED', 'COMPLETED'].includes(rawSt)) return;
            const mod = String(r.moduleType || '').toUpperCase();
            const desc = r.description || r.receipt || mod.replace(/_/g, ' ') || 'Platform Payment';
            const isSub = mod === 'BRAND_SUBSCRIPTION' || desc.toLowerCase().includes('subscription');
            const isPayout = mod === 'BRAND_INVITATION_PAYOUT' || mod === 'BRAND_PRO_PAYMENT' || desc.toLowerCase().includes('payout');
            const isRefund = mod.includes('REFUND') || desc.toLowerCase().includes('refund');
            const txId = r.razorpayPaymentId || r.internalTxnRef || r.paymentId || `TXN-${r.id}`;
            const total = Number(r.amountInr ?? r.amount ?? (r.amountPaise ? Number(r.amountPaise) / 100 : 0));
            const hasGst = !isPayout && !isRefund && total > 0 && (isSub || mod === 'BRAND_INVOICE' || Number(r.gstAmount || 0) > 0);
            const base = hasGst ? (Number(r.gstAmount || 0) > 0 ? Math.max(0, total - Number(r.gstAmount)) : Math.round((total / 1.18) * 100) / 100) : total;
            const gst = hasGst ? (Number(r.gstAmount || 0) > 0 ? Number(r.gstAmount) : Math.round((total - base) * 100) / 100) : 0;
            const rawDate = r.verifiedAt || r.createdAt || r.paymentDate || '';
            const status = r.status || 'PAID';
            const invNo = isSub ? ('EW-SUB-' + String(txId).slice(-8).toUpperCase()) : (r.invoiceNumber || `INV-RZP-${r.id}`);
            const cnMatch = creditNotes.find((cn) => String(cn.invoiceId) === String(invNo));

            if (hasGst && total > 0 && gst > 0 && !seenInvCodes.has(invNo.toUpperCase())) {
                seenInvCodes.add(invNo.toUpperCase());
                invoiceList.push({
                    id: invNo,
                    rawId: r.id,
                    source: isSub ? 'subscription' : 'razorpay_invoice',
                    chargeType: isSub ? 'BRAND_SUBSCRIPTION' : 'CAMPAIGN_PAYMENT',
                    counterparty: desc,
                    description: isSub ? 'Subscription & Platform Access' : desc,
                    campaignName: r.campaignTitle || '',
                    baseAmount: base,
                    discount: 0,
                    gstAmount: gst,
                    tdsAmount: 0,
                    amount: total,
                    status,
                    readOnly: true,
                    creditNoteRef: cnMatch ? cnMatch.creditNoteNo : '',
                    dateRaw: rawDate,
                    dateLabel: fmtDate(rawDate),
                    paymentRef: txId,
                    rawObj: r
                });
            }

            pushTx({
                txId,
                rawId: r.id,
                source: 'razorpay',
                chargeType: isSub ? 'BRAND_SUBSCRIPTION' : (isPayout ? 'BRAND_INVITATION_PAYOUT' : (isRefund ? 'REFUND' : 'CAMPAIGN_PAYMENT')),
                type: isSub ? 'Subscription' : (isPayout ? 'Payout' : (isRefund ? 'Refund' : 'Campaign Payment')),
                counterparty: r.counterpartyName || (isSub ? 'Entertainment World' : 'Creator / Platform'),
                description: desc,
                campaignName: r.campaignTitle || '',
                invoiceRef: (hasGst && total > 0 && gst > 0) ? invNo : '',
                paymentRef: txId,
                baseAmount: base,
                discount: 0,
                gstAmount: gst,
                tdsAmount: 0,
                amount: total,
                status,
                dateRaw: rawDate,
                dateLabel: fmtDate(rawDate),
                rawObj: r
            });
        });

        // 5. Creator Milestone Payouts (Transaction History & Receipts — NOT Tax Invoices unless GST applies)
        payments.forEach((p) => {
            const stUpper = String(p.paymentStatus || '').toUpperCase();
            if (Number(p.paidAmount || 0) <= 0 && !['PAID', 'ADVANCE_PAID', 'PARTIALLY_PAID'].includes(stUpper)) return;
            const codeMatch = String(`${p.title || ''} ${p.description || ''}`).toUpperCase().match(/EW-CON-\d+/);
            const txId = p.transactionReference || p.invoiceNumber || `PAY-${p.id}`;
            const base = Number(p.paidAmount || p.totalAmount || p.amountInr || 0);
            const gst = Number(p.gstAmount || 0);
            const name = p.professionalName || 'Creator';
            const annual = annualByCreator.get(name.toLowerCase()) || annualByCreator.get('id:' + p.professionalId) || base;
            const tds = annual <= 30000 ? 0 : Math.round(base * 0.10 * 100) / 100;
            const rawDate = p.paymentDateTime || p.paymentDate || p.createdAt || '';
            const total = Number(p.totalAmount || p.amountInr || base);
            const status = p.paymentStatus || 'PENDING';

            if (total > 0 && gst > 0 && !seenInvCodes.has(String(txId).toUpperCase())) {
                seenInvCodes.add(String(txId).toUpperCase());
                invoiceList.push({
                    id: txId,
                    rawId: p.id,
                    source: 'pro_payment',
                    chargeType: 'BRAND_INVITATION_PAYOUT',
                    counterparty: name,
                    description: p.title || 'Creator Milestone',
                    campaignName: codeMatch ? codeMatch[0] : (p.campaignTitle || ''),
                    baseAmount: base,
                    discount: 0,
                    gstAmount: gst,
                    tdsAmount: tds,
                    amount: total,
                    status,
                    readOnly: true,
                    creditNoteRef: '',
                    dateRaw: rawDate,
                    dateLabel: fmtDate(rawDate),
                    paymentRef: txId,
                    rawObj: p
                });
            }

            pushTx({
                txId,
                rawId: p.id,
                source: 'pro_payment',
                chargeType: 'BRAND_INVITATION_PAYOUT',
                type: 'Payout',
                counterparty: name,
                description: p.title || 'Creator Milestone Payout',
                campaignName: codeMatch ? codeMatch[0] : (p.campaignTitle || ''),
                invoiceRef: (total > 0 && gst > 0) ? txId : '',
                paymentRef: txId,
                baseAmount: base,
                discount: 0,
                gstAmount: gst,
                tdsAmount: tds,
                amount: total,
                status,
                dateRaw: rawDate,
                dateLabel: fmtDate(rawDate),
                rawObj: p
            });
        });

        // 6. Pending Campaign Escrows (shown in Transaction History as Pending Campaign Payment)
        pendingCamps.forEach((camp) => {
            const total = Number(camp.totalEscrowAmount || 0);
            const base = Math.round((total / 1.18) * 100) / 100;
            const gst = Math.round((total - base) * 100) / 100;
            const rawDate = camp.createdAt || new Date().toISOString();
            pushTx({
                txId: `ESC-${camp.id}`,
                rawId: camp.id,
                source: 'milestone',
                chargeType: 'CAMPAIGN_PAYMENT',
                type: 'Campaign Payment',
                counterparty: camp.title || `Campaign #${camp.id}`,
                description: `Pending Escrow — ${camp.title || 'Campaign #' + camp.id}`,
                campaignName: camp.title || `Campaign #${camp.id}`,
                invoiceRef: '',
                paymentRef: `ESC-${camp.id}`,
                baseAmount: base,
                discount: 0,
                gstAmount: gst,
                tdsAmount: 0,
                amount: total,
                status: 'PENDING',
                dateRaw: rawDate,
                dateLabel: fmtDate(rawDate),
                rawObj: camp
            });
        });

        // 7. Credit Notes (in Transaction History as Credit)
        creditNotes.forEach((cn) => {
            pushTx({
                txId: cn.creditNoteNo,
                rawId: cn.creditNoteNo,
                source: 'credit_note',
                chargeType: 'CREDIT_NOTE',
                type: 'Credit',
                counterparty: cn.counterparty || 'Brand Credit Adjustment',
                description: `Credit Note for ${cn.invoiceId}: ${cn.reason}`,
                campaignName: '',
                invoiceRef: cn.invoiceId,
                paymentRef: cn.creditNoteNo,
                baseAmount: Number(cn.amount || 0),
                discount: 0,
                gstAmount: 0,
                tdsAmount: 0,
                amount: Number(cn.amount || 0),
                status: 'COMPLETED',
                dateRaw: cn.createdAt,
                dateLabel: fmtDate(cn.createdAt),
                rawObj: cn
            });
        });

        invoiceList.sort((a, b) => parseDateMs(b.dateRaw) - parseDateMs(a.dateRaw));
        txList.sort((a, b) => parseDateMs(b.dateRaw) - parseDateMs(a.dateRaw));
        receiptList.sort((a, b) => parseDateMs(b.dateRaw) - parseDateMs(a.dateRaw));

        state.ledgerRows = {
            invoices: invoiceList,
            transactions: txList,
            receipts: receiptList
        };

        populateCampaignFilter(txList);
    }

    function populateCampaignFilter(txList) {
        const sel = $('#bfTxCampaignFilter');
        if (!sel) return;
        const prev = sel.value || 'ALL';
        const names = Array.from(new Set(txList.map((t) => String(t.campaignName || '').trim()).filter(Boolean))).sort();
        sel.innerHTML = ['<option value="ALL">All Campaigns</option>', ...names.map((n) => `<option value="${esc(n)}">${esc(n)}</option>`)].join('');
        sel.value = names.includes(prev) ? prev : 'ALL';
    }

    function renderKPIs() {
        const contracts = state.contracts || [];
        const txRows = state.ledgerRows.transactions || [];
        const invRows = state.ledgerRows.invoices || [];

        const totalPaidOut = txRows
            .filter((r) => normalizeStatus(r.status) === 'Completed' && r.type !== 'Credit' && r.type !== 'Refund')
            .reduce((s, r) => s + Number(r.amount || 0), 0);

        const now = new Date();
        const curYm = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`;
        const prevDate = new Date(now.getFullYear(), now.getMonth() - 1, 1);
        const prevYm = `${prevDate.getFullYear()}-${String(prevDate.getMonth() + 1).padStart(2, '0')}`;
        let curMonthPaid = 0;
        let prevMonthPaid = 0;
        txRows.forEach((r) => {
            if (normalizeStatus(r.status) !== 'Completed') return;
            const ms = parseDateMs(r.dateRaw);
            if (!ms) return;
            const d = new Date(ms);
            const ym = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
            if (ym === curYm) curMonthPaid += Number(r.amount || 0);
            if (ym === prevYm) prevMonthPaid += Number(r.amount || 0);
        });
        const pctTrend = prevMonthPaid > 0 ? Math.round(((curMonthPaid - prevMonthPaid) / prevMonthPaid) * 100) : (curMonthPaid > 0 ? 100 : 0);

        const pendingRows = txRows.filter((r) => normalizeStatus(r.status) === 'Pending');
        const pendingAmt = pendingRows.reduce((s, r) => s + Number(r.amount || 0), 0);

        const activeContracts = contracts.filter((c) => {
            const st = String(c.status || '').toUpperCase();
            return st === 'ACTIVE' || st === 'BRAND_COUNTERSIGNED' || Boolean(c.brandCountersigned);
        });

        const totalGstItc = invRows
            .filter((r) => normalizeStatus(r.status) === 'Completed')
            .reduce((s, r) => s + Number(r.gstAmount || 0), 0);

        const totalTds = txRows
            .filter((r) => normalizeStatus(r.status) === 'Completed')
            .reduce((s, r) => s + Number(r.tdsAmount || 0), 0);

        if ($('#bfKpiPaidOut')) $('#bfKpiPaidOut').textContent = inr(totalPaidOut);
        if ($('#bfKpiPaidTrend')) {
            const sign = pctTrend >= 0 ? '+' : '';
            $('#bfKpiPaidTrend').innerHTML = `<span class="bf-trend-pill">${sign}${pctTrend}% vs last mo</span><span>This mo: ${inr(curMonthPaid)}</span>`;
        }
        if ($('#bfKpiPendingCount')) $('#bfKpiPendingCount').textContent = String(pendingRows.length);
        if ($('#bfKpiPendingAmt')) $('#bfKpiPendingAmt').textContent = `${inr(pendingAmt)} awaiting settlement`;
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

        state.ledgerRows.transactions.forEach((r) => {
            if (normalizeStatus(r.status) !== 'Completed') return;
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
        const events = state.ledgerRows.transactions.slice(0, 8).map((tx) => ({
            icon: tx.type === 'Subscription' ? '✦' : (tx.type === 'Credit' ? '↩' : (tx.type === 'Payout' ? '💸' : '🧾')),
            title: `${tx.txId} — ${tx.counterparty}`,
            meta: `${tx.type} • ${inr(tx.amount)} • ${tx.dateLabel}`,
            status: tx.status
        }));
        box.innerHTML = events.length ? events.map((ev) => `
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
        `).join('') : '<div class="muted" style="font-size:13px;padding:14px 0">No recent billing or transaction activity yet.</div>';
    }

    function getFilteredTransactions() {
        const q = (state.searchQuery || '').trim().toLowerCase();
        const { idQuery, type, campaign, from, to } = state.txFilters;
        const idQ = (idQuery || '').trim().toLowerCase();
        const fromMs = from ? new Date(from + 'T00:00:00').getTime() : 0;
        const toMs = to ? new Date(to + 'T23:59:59').getTime() : 0;

        return state.ledgerRows.transactions.filter((tx) => {
            if (q && !`${tx.txId} ${tx.counterparty} ${tx.description} ${tx.type} ${tx.campaignName} ${tx.status}`.toLowerCase().includes(q)) return false;
            if (idQ && !String(tx.txId || '').toLowerCase().includes(idQ)) return false;
            if (type && type !== 'ALL' && tx.type !== type) return false;
            if (campaign && campaign !== 'ALL' && tx.campaignName !== campaign) return false;
            const ms = parseDateMs(tx.dateRaw);
            if (fromMs && ms && ms < fromMs) return false;
            if (toMs && ms && ms > toMs) return false;
            return true;
        });
    }

    function renderLedgerTable() {
        const thead = $('#bfLedgerHead');
        const tbody = $('#bfLedgerBody');
        const filterBar = $('#bfTxFilterBar');
        if (!thead || !tbody) return;

        const tab = state.activeTab || 'invoices';
        const q = (state.searchQuery || '').trim().toLowerCase();

        if ($('#bfTabCountInvoices')) $('#bfTabCountInvoices').textContent = `(${state.ledgerRows.invoices.length})`;
        if ($('#bfTabCountTx')) $('#bfTabCountTx').textContent = `(${state.ledgerRows.transactions.length})`;
        if ($('#bfTabCountReceipts')) $('#bfTabCountReceipts').textContent = `(${state.ledgerRows.receipts.length})`;

        if (filterBar) filterBar.hidden = tab !== 'transactions';

        if (tab === 'invoices') {
            thead.innerHTML = `<tr>
                <th>Invoice #</th>
                <th>Billed To / Charge</th>
                <th>Tax Breakdown</th>
                <th>Status</th>
                <th>Date</th>
                <th>Total</th>
                <th style="text-align:right">Action</th>
            </tr>`;

            const rows = state.ledgerRows.invoices.filter((r) => !q || `${r.id} ${r.counterparty} ${r.description} ${r.status}`.toLowerCase().includes(q));
            if (!rows.length) {
                tbody.innerHTML = `<tr><td colspan="7"><div class="bf-empty-state"><strong>No tax invoices issued yet</strong>Formal GST tax invoices appear here only for actual billable charges above ₹0 where tax applies.</div></td></tr>`;
                return;
            }
            tbody.innerHTML = rows.map((r, idx) => {
                const isPending = normalizeStatus(r.status) === 'Pending' && r.source === 'invoice';
                return `
                    <tr>
                        <td>
                            <div style="font-weight:800;color:#0f172a">${esc(r.id)}</div>
                            <div style="font-size:11px;color:#64748b">Read-Only${r.creditNoteRef ? ` · CN: ${esc(r.creditNoteRef)}` : ''}</div>
                        </td>
                        <td>
                            <strong>${esc(r.counterparty)}</strong>
                            <div style="font-size:11.5px;color:#64748b">${esc(r.description)}</div>
                        </td>
                        <td>
                            <span class="bf-tax-pill bf-tax-gst">GST ${inr(r.gstAmount)}</span>
                            <div style="font-size:11px;color:#64748b;margin-top:2px">Subtotal ${inr(r.baseAmount)}</div>
                        </td>
                        <td>${statusPillHtml(r.status)}</td>
                        <td style="white-space:nowrap">${esc(r.dateLabel)}</td>
                        <td><strong>${inr(r.amount)}</strong></td>
                        <td style="text-align:right;white-space:nowrap">
                            ${isPending ? `<button type="button" class="bf-pay-btn" data-bf-pay="${idx}">Pay Now</button>` : ''}
                            <button type="button" class="bf-dl-btn" data-bf-dl-inv="${idx}">⬇ Invoice PDF</button>
                            ${!isPending ? `<button type="button" class="bf-dl-btn" data-bf-cn="${idx}" title="Issued invoices are read-only; issue a credit note for corrections">Credit Note</button>` : ''}
                        </td>
                    </tr>`;
            }).join('');

            tbody.querySelectorAll('[data-bf-dl-inv]').forEach((btn) => {
                btn.onclick = () => downloadInvoicePdf(rows[Number(btn.dataset.bfDlInv)]);
            });
            tbody.querySelectorAll('[data-bf-pay]').forEach((btn) => {
                btn.onclick = () => payPendingRow(rows[Number(btn.dataset.bfPay)], btn);
            });
            tbody.querySelectorAll('[data-bf-cn]').forEach((btn) => {
                btn.onclick = () => openCreditNoteModal(rows[Number(btn.dataset.bfCn)]);
            });
            return;
        }

        if (tab === 'transactions') {
            thead.innerHTML = `<tr>
                <th>Date</th>
                <th>Transaction ID</th>
                <th>Type</th>
                <th>Description</th>
                <th>Amount</th>
                <th>Status</th>
            </tr>`;

            const rows = getFilteredTransactions();
            if (!rows.length) {
                tbody.innerHTML = `<tr><td colspan="6"><div class="bf-empty-state"><strong>No matching transactions</strong>Try adjusting your date range, type filter, or Transaction ID search.</div></td></tr>`;
                return;
            }
            tbody.innerHTML = rows.map((tx, idx) => `
                <tr class="bf-tx-row" data-bf-tx-row="${idx}" title="Click to view linked campaign, invoice & payment reference">
                    <td style="white-space:nowrap">${esc(tx.dateLabel)}</td>
                    <td style="font-weight:800;color:#0f172a">${esc(tx.txId)}</td>
                    <td><span class="bf-type-pill">${esc(tx.type)}</span></td>
                    <td>
                        <strong>${esc(tx.counterparty)}</strong>
                        <div style="font-size:11.5px;color:#64748b">${esc(tx.description)}</div>
                    </td>
                    <td><strong>${inr(tx.amount)}</strong></td>
                    <td>${statusPillHtml(tx.status)}</td>
                </tr>
            `).join('');

            tbody.querySelectorAll('[data-bf-tx-row]').forEach((tr) => {
                tr.onclick = () => openTxDetailModal(rows[Number(tr.dataset.bfTxRow)]);
            });
            return;
        }

        // Payment Receipts tab
        thead.innerHTML = `<tr>
            <th>Receipt #</th>
            <th>Transaction ID</th>
            <th>Paid To / Counterparty</th>
            <th>Purpose</th>
            <th>Date</th>
            <th>Amount</th>
            <th style="text-align:right">Action</th>
        </tr>`;

        const rows = state.ledgerRows.receipts.filter((r) => !q || `${r.receiptNo} ${r.txId} ${r.counterparty} ${r.purpose}`.toLowerCase().includes(q));
        if (!rows.length) {
            tbody.innerHTML = `<tr><td colspan="7"><div class="bf-empty-state"><strong>No payment receipts yet</strong>Proof-of-payment receipts are generated automatically for completed transactions.</div></td></tr>`;
            return;
        }
        tbody.innerHTML = rows.map((r, idx) => `
            <tr>
                <td style="font-weight:800;color:#0f172a">${esc(r.receiptNo)}</td>
                <td>${esc(r.txId)}</td>
                <td><strong>${esc(r.counterparty)}</strong></td>
                <td style="font-size:12.5px;color:#475569">${esc(r.purpose)}</td>
                <td style="white-space:nowrap">${esc(r.dateLabel)}</td>
                <td><strong>${inr(r.amount)}</strong></td>
                <td style="text-align:right;white-space:nowrap">
                    <button type="button" class="bf-dl-btn" data-bf-dl-rcpt="${idx}">⬇ Receipt PDF</button>
                </td>
            </tr>
        `).join('');

        tbody.querySelectorAll('[data-bf-dl-rcpt]').forEach((btn) => {
            btn.onclick = () => downloadReceiptPdf(rows[Number(btn.dataset.bfDlRcpt)]);
        });
    }

    function downloadInvoicePdf(row) {
        if (!row || !window.EWInvoicePdf?.download) return;
        const meta = getBrandProfileMeta();
        const isTaxable = Number(row.amount || 0) > 0 && Number(row.gstAmount || 0) > 0;
        window.EWInvoicePdf.download({
            invoiceNumber: row.id,
            docTypeLabel: isTaxable ? (normalizeStatus(row.status) === 'Completed' ? 'Tax Invoice' : 'Proforma Invoice') : (Number(row.amount || 0) <= 0 ? 'Transaction Summary' : 'Payment Confirmation'),
            moduleType: row.chargeType,
            title: row.description,
            customerName: row.counterparty,
            brandName: meta.legalName || meta.brandName,
            brandGstin: meta.gstin || 'Unregistered',
            billedToAddress: meta.billingAddress,
            campaignName: row.campaignName,
            status: row.status,
            subtotal: row.baseAmount,
            discount: row.discount || 0,
            gstAmount: row.gstAmount,
            tdsAmount: row.tdsAmount || 0,
            totalAmount: row.amount,
            createdAt: row.dateRaw,
            paymentReference: row.paymentRef || row.id,
            creditNoteRef: row.creditNoteRef || '',
            readOnly: true
        });
    }

    function downloadReceiptPdf(rcpt) {
        if (!rcpt || !window.EWInvoicePdf?.download) return;
        const meta = getBrandProfileMeta();
        window.EWInvoicePdf.download({
            invoiceNumber: rcpt.receiptNo,
            docTypeLabel: 'Payment Receipt',
            moduleType: rcpt.chargeType,
            title: rcpt.purpose,
            customerName: rcpt.counterparty,
            brandName: meta.legalName || meta.brandName,
            brandGstin: meta.gstin || 'Unregistered',
            billedToAddress: meta.billingAddress,
            campaignName: rcpt.campaignName,
            status: 'COMPLETED',
            subtotal: rcpt.baseAmount || rcpt.amount,
            discount: rcpt.discount || 0,
            gstAmount: rcpt.gstAmount || 0,
            tdsAmount: rcpt.tdsAmount || 0,
            totalAmount: rcpt.amount,
            createdAt: rcpt.dateRaw,
            paymentReference: rcpt.paymentRef || rcpt.txId
        });
    }

    function openTxDetailModal(tx) {
        const modal = $('#bfTxDetailModal');
        const body = $('#bfTxModalBody');
        const dlBtn = $('#bfTxModalDownloadBtn');
        if (!modal || !body || !tx) return;

        const isTaxableInvoice = Number(tx.amount || 0) > 0 && Number(tx.gstAmount || 0) > 0 && Boolean(tx.invoiceRef);
        const docLabel = isTaxableInvoice
            ? 'Download Tax Invoice PDF'
            : (Number(tx.amount || 0) <= 0 ? 'Download Transaction Summary PDF' : 'Download Payment Confirmation PDF');

        body.innerHTML = `
            <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;background:#f8fafc;border:1px solid #e2e8f0;border-radius:12px;padding:12px">
                <div><span style="font-size:11px;color:#64748b;display:block">TRANSACTION ID</span><strong>${esc(tx.txId)}</strong></div>
                <div><span style="font-size:11px;color:#64748b;display:block">DATE</span><strong>${esc(tx.dateLabel)}</strong></div>
                <div><span style="font-size:11px;color:#64748b;display:block">TYPE</span><span class="bf-type-pill">${esc(tx.type)}</span></div>
                <div><span style="font-size:11px;color:#64748b;display:block">STATUS</span>${statusPillHtml(tx.status)}</div>
            </div>
            <div style="border:1px solid #e2e8f0;border-radius:12px;padding:12px;display:grid;gap:6px">
                <div><span style="color:#64748b">Counterparty:</span> <strong>${esc(tx.counterparty)}</strong></div>
                <div><span style="color:#64748b">Description:</span> ${esc(tx.description)}</div>
                <div><span style="color:#64748b">Linked Campaign:</span> <strong>${esc(tx.campaignName || '—')}</strong></div>
                <div><span style="color:#64748b">Linked Invoice #:</span> <strong>${esc(tx.invoiceRef || 'Not applicable (Non-GST / Payout)')}</strong></div>
                <div><span style="color:#64748b">Payment Reference:</span> <strong>${esc(tx.paymentRef || tx.txId)}</strong></div>
            </div>
            <div style="border:1px solid #e2e8f0;border-radius:12px;padding:12px;display:grid;gap:4px;background:#f8fafc">
                <div style="display:flex;justify-content:space-between"><span>Subtotal</span><strong>${inr(tx.baseAmount)}</strong></div>
                ${tx.discount > 0 ? `<div style="display:flex;justify-content:space-between"><span>Discount</span><strong>-${inr(tx.discount)}</strong></div>` : ''}
                <div style="display:flex;justify-content:space-between"><span>Tax (GST)</span><strong>${inr(tx.gstAmount)}</strong></div>
                ${tx.tdsAmount > 0 ? `<div style="display:flex;justify-content:space-between"><span>TDS</span><strong>-${inr(tx.tdsAmount)}</strong></div>` : ''}
                <div style="display:flex;justify-content:space-between;border-top:1px solid #cbd5e1;padding-top:6px;margin-top:4px;font-size:15px"><strong>Total</strong><strong style="color:#0d4a4c">${inr(tx.amount)}</strong></div>
            </div>
        `;

        if (dlBtn) {
            dlBtn.textContent = `⬇ ${docLabel}`;
            dlBtn.onclick = () => {
                downloadInvoicePdf({
                    ...tx,
                    id: tx.invoiceRef || tx.txId
                });
            };
        }
        modal.hidden = false;
    }

    function closeTxDetailModal() {
        const modal = $('#bfTxDetailModal');
        if (modal) modal.hidden = true;
    }

    function openCreditNoteModal(invRow) {
        const modal = $('#bfCreditNoteModal');
        if (!modal || !invRow) return;
        $('#bfCnInvoiceId').value = invRow.id;
        $('#bfCnInvoiceLabel').textContent = `${invRow.id} — ${invRow.counterparty}`;
        $('#bfCnOrigTotal').textContent = inr(invRow.amount);
        $('#bfCnAmount').max = String(invRow.amount || '');
        $('#bfCnAmount').value = '';
        $('#bfCnReason').value = '';
        modal.hidden = false;
    }

    function closeCreditNoteModal() {
        const modal = $('#bfCreditNoteModal');
        if (modal) modal.hidden = true;
    }

    function handleCreditNoteSubmit(e) {
        e.preventDefault();
        const invoiceId = $('#bfCnInvoiceId')?.value || '';
        const amount = Number($('#bfCnAmount')?.value || 0);
        const reason = ($('#bfCnReason')?.value || '').trim();
        if (!invoiceId || amount <= 0 || !reason) return;
        const cnNo = `CN-${Date.now().toString().slice(-6)}`;
        const invRow = state.ledgerRows.invoices.find((r) => r.id === invoiceId);
        saveCreditNote({
            creditNoteNo: cnNo,
            invoiceId,
            counterparty: invRow?.counterparty || 'Brand Adjustment',
            amount,
            reason,
            createdAt: new Date().toISOString()
        });
        closeCreditNoteModal();
        buildUnifiedData();
        renderKPIs();
        renderRecentActivity();
        renderLedgerTable();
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
                    description: 'Brand Invoice ' + row.id,
                    buttonEl: btn,
                    metadata: { moduleType: 'BRAND_INVOICE', brandId, invoiceId: row.rawId }
                });
            }
            await loadAllBillingData();
            window.loadPastCollaborators?.();
        } catch (err) {
            if (!err?.cancelled) alert('Payment failed: ' + err.message);
        } finally {
            btn.disabled = false;
        }
    }

    function downloadCsv(filename, header, rows) {
        const csvLines = [
            header.join(','),
            ...rows.map((cols) => cols.map((v) => `"${String(v ?? '').replace(/"/g, '""')}"`).join(','))
        ];
        const blob = new Blob([csvLines.join('\n')], { type: 'text/csv;charset=utf-8;' });
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = filename;
        document.body.appendChild(a);
        a.click();
        a.remove();
        URL.revokeObjectURL(url);
    }

    function exportGstItcCsv() {
        const rows = state.ledgerRows.invoices;
        downloadCsv(
            `EW-GST-ITC-Sheet-${new Date().toISOString().slice(0, 10)}.csv`,
            ['Invoice #', 'Counterparty', 'Description', 'Status', 'Date', 'Subtotal (INR)', 'Discount (INR)', 'GST (INR)', 'TDS (INR)', 'Total (INR)', 'Credit Note'],
            rows.map((r) => [
                r.id, r.counterparty, r.description, normalizeStatus(r.status), r.dateLabel,
                Number(r.baseAmount || 0).toFixed(2), Number(r.discount || 0).toFixed(2),
                Number(r.gstAmount || 0).toFixed(2), Number(r.tdsAmount || 0).toFixed(2),
                Number(r.amount || 0).toFixed(2), r.creditNoteRef || ''
            ])
        );
    }

    function exportTransactionsCsv() {
        const rows = getFilteredTransactions();
        downloadCsv(
            `EW-Transactions-${new Date().toISOString().slice(0, 10)}.csv`,
            ['Date', 'Transaction ID', 'Type', 'Counterparty', 'Description', 'Campaign', 'Invoice Ref', 'Amount (INR)', 'Status'],
            rows.map((tx) => [
                tx.dateLabel, tx.txId, tx.type, tx.counterparty, tx.description,
                tx.campaignName || '', tx.invoiceRef || '', Number(tx.amount || 0).toFixed(2), normalizeStatus(tx.status)
            ])
        );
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
            const gstLabel = gst > 0 ? `18% GST: ${inr(gst)}` : 'Non-GST Payout';
            const tdsLabel = tds > 0 ? `10% TDS: ${inr(tds)}` : 'TDS: ₹0 (≤ ₹30,000/yr)';
            const notes = `${gstLabel} · ${tdsLabel} · Net: ${inr(total)}`;

            let rzpPaymentId = '';
            if (method === 'RAZORPAY') {
                if (!window.EWRazorpay) {
                    throw new Error('Razorpay Checkout utility is not loaded.');
                }
                const verifyRes = await window.EWRazorpay.checkout({
                    amount: total,
                    currency: 'INR',
                    receipt: `creator_ms_${Date.now()}`,
                    description: `${title} — ${creatorName}`,
                    buttonEl: submitBtn,
                    metadata: { moduleType: 'BRAND_PRO_PAYMENT', brandId: getBrandId(), receiverId: Number(creatorId), gstAmount: gst }
                });
                if (!verifyRes || !verifyRes.verified || !verifyRes.paymentId) {
                    throw new Error('Razorpay payment was not verified. No payment record was added.');
                }
                rzpPaymentId = verifyRes.paymentId;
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
                    notes: rzpPaymentId ? `${notes} [Razorpay: ${rzpPaymentId}]` : notes
                })
            });

            if (statusEl) statusEl.textContent = 'Payout recorded & receipt generated.';
            $('#bfPayCreatorForm')?.reset();
            await loadAllBillingData();
            window.loadPastCollaborators?.();
            setTimeout(closePayCreatorModal, 700);
        } catch (err) {
            if (!err?.cancelled && statusEl) statusEl.textContent = 'Error: ' + err.message;
        } finally {
            submitBtn.disabled = false;
        }
    }

    async function loadAllBillingData() {
        const brandId = getBrandId();
        const [invoices, overview, contractsRes, rzpHistory, camps, talents, promoInvoices, bphPayments, sponsorshipTxns, onsiteTxns] = await Promise.all([
            apiFetch(`/api/v1/brand/${brandId}/invoices`).catch(() => []),
            apiFetch('/api/v1/brand/payments/overview').catch(() => ({})),
            apiFetch(`/api/v1/brand/${brandId}/contracts?status=ALL&q=`).catch(() => ({ contracts: [] })),
            apiFetch('/api/payments/my').catch(() => []),
            apiFetch(`/api/v1/brand/${brandId}/direct-hire/campaigns`).catch(() => []),
            apiFetch(`/api/v1/brand/${brandId}/talents`).catch(() => []),
            apiFetch(`/api/v1/brand/${brandId}/promotions/invoices`).catch(() => []),
            apiFetch(`/api/v1/brand/${brandId}/bph/payments`).catch(() => []),
            apiFetch(`/api/v1/brand/${brandId}/sponsorship-transactions`).catch(() => []),
            apiFetch(`/api/v1/influencer-projects/brand/${brandId}/confirmed-transactions`).catch(() => [])
        ]);

        state.invoices = Array.isArray(invoices) ? invoices : [];
        state.paymentsOverview = overview || {};
        state.contracts = Array.isArray(contractsRes?.contracts) ? contractsRes.contracts : (Array.isArray(contractsRes) ? contractsRes : []);
        state.razorpayHistory = Array.isArray(rzpHistory) ? rzpHistory : [];
        state.pendingCampaigns = (Array.isArray(camps) ? camps : []).filter((c) => !c.escrowFunded && c.status === 'READY_FOR_ESCROW' && Number(c.totalEscrowAmount || 0) > 0);
        state.talents = Array.isArray(talents) ? talents : [];
        state.promoInvoices = Array.isArray(promoInvoices) ? promoInvoices : [];
        state.bphPayments = Array.isArray(bphPayments) ? bphPayments : [];
        state.sponsorshipTxns = Array.isArray(sponsorshipTxns) ? sponsorshipTxns : [];
        state.onsiteTxns = Array.isArray(onsiteTxns) ? onsiteTxns : [];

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

        $('#bfTxIdSearch')?.addEventListener('input', (e) => {
            state.txFilters.idQuery = e.target.value || '';
            renderLedgerTable();
        });
        $('#bfTxTypeFilter')?.addEventListener('change', (e) => {
            state.txFilters.type = e.target.value || 'ALL';
            renderLedgerTable();
        });
        $('#bfTxCampaignFilter')?.addEventListener('change', (e) => {
            state.txFilters.campaign = e.target.value || 'ALL';
            renderLedgerTable();
        });
        $('#bfTxDateFrom')?.addEventListener('change', (e) => {
            state.txFilters.from = e.target.value || '';
            renderLedgerTable();
        });
        $('#bfTxDateTo')?.addEventListener('change', (e) => {
            state.txFilters.to = e.target.value || '';
            renderLedgerTable();
        });
        $('#bfTxResetBtn')?.addEventListener('click', () => {
            state.txFilters = { idQuery: '', type: 'ALL', campaign: 'ALL', from: '', to: '' };
            if ($('#bfTxIdSearch')) $('#bfTxIdSearch').value = '';
            if ($('#bfTxTypeFilter')) $('#bfTxTypeFilter').value = 'ALL';
            if ($('#bfTxCampaignFilter')) $('#bfTxCampaignFilter').value = 'ALL';
            if ($('#bfTxDateFrom')) $('#bfTxDateFrom').value = '';
            if ($('#bfTxDateTo')) $('#bfTxDateTo').value = '';
            renderLedgerTable();
        });
        $('#bfTxExportBtn')?.addEventListener('click', exportTransactionsCsv);
        $('#bfQaExportTx')?.addEventListener('click', exportTransactionsCsv);

        $('#bfChartRange')?.addEventListener('change', (e) => {
            state.chartMonths = Number(e.target.value || 6);
            renderMonthlyChart();
        });

        $$('.bf-pill-tab').forEach((tab) => {
            tab.addEventListener('click', () => {
                $$('.bf-pill-tab').forEach((t) => t.classList.remove('active'));
                tab.classList.add('active');
                state.activeTab = tab.dataset.bfTab || 'invoices';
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

        $('#bfTxModalClose')?.addEventListener('click', closeTxDetailModal);
        $('#bfTxModalDoneBtn')?.addEventListener('click', closeTxDetailModal);
        $('#bfCnModalClose')?.addEventListener('click', closeCreditNoteModal);
        $('#bfCnCancel')?.addEventListener('click', closeCreditNoteModal);
        $('#bfCreditNoteForm')?.addEventListener('submit', handleCreditNoteSubmit);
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
