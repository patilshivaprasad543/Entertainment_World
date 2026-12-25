/* Entertainment World — Brand Promotion Dashboard: Contracts & Payments Module
   Unified view of ALL Brand Contracts, Online (Razorpay) & Mutual Cash Paid settlements,
   Payment Records, Razorpay Transactions, and GST/TDS Invoices inside Brand Promotion. */
(() => {
  'use strict';

  const state = {
    brandId: null,
    tab: 'contracts', // 'contracts' | 'payments' | 'invoices'
    ctFilter: 'ALL',
    ctType: 'ALL',
    ctSearch: '',
    payFilter: 'ALL',
    paySearch: '',
    invSearch: '',
    contracts: [],
    paymentsOverview: {},
    razorpayTx: [],
    invoices: [],
    promoInvoices: [],
    bphPayments: [],
    loaded: false,
  };

  const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  }[c]));

  const money = (v) => {
    const n = Number(v || 0);
    return '₹' + n.toLocaleString('en-IN', {
      minimumFractionDigits: n % 1 !== 0 ? 2 : 0,
      maximumFractionDigits: 2
    });
  };

  function fmtDate(raw) {
    if (!raw) return '—';
    const d = new Date(String(raw).replace(' ', 'T'));
    if (Number.isNaN(d.getTime())) return String(raw).slice(0, 10);
    return d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
  }

  function getBrandId() {
    return state.brandId || (window.ewBrandPortal?.getBrandId ? window.ewBrandPortal.getBrandId() : 1);
  }

  async function apiFetch(url, opts = {}) {
    const jwt = sessionStorage.getItem('ew_brand_jwt');
    const res = await fetch(url, {
      credentials: 'same-origin',
      ...opts,
      headers: {
        ...(opts.body instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
        'X-EW-Portal-Role': 'BRAND',
        ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}),
        ...(opts.headers || {})
      }
    });
    if (!res.ok) {
      let msg = `Request failed (${res.status})`;
      try {
        const d = await res.json();
        msg = d.detail || d.message || d.error || msg;
      } catch (_) {}
      throw new Error(msg);
    }
    if (res.status === 204) return null;
    return res.json();
  }

  function ensureStyles() {
    if (document.getElementById('bpcp-styles')) return;
    const st = document.createElement('style');
    st.id = 'bpcp-styles';
    st.textContent = `
      .bpcp-head{display:flex;justify-content:space-between;align-items:flex-end;flex-wrap:wrap;gap:14px;margin-bottom:18px}
      .bpcp-kpis{display:grid;grid-template-columns:repeat(auto-fit,minmax(175px,1fr));gap:12px;margin-bottom:18px}
      .bpcp-kpi{background:#fff;border:1px solid #e7e5e4;border-top:3px solid #be123c;border-radius:14px;padding:14px 16px;text-align:left;cursor:pointer;box-shadow:0 4px 14px rgba(15,23,42,0.04);transition:transform .14s ease,border-color .14s ease}
      .bpcp-kpi:hover{transform:translateY(-1px);border-color:#be123c}
      .bpcp-kpi-lbl{font-size:11px;font-weight:800;letter-spacing:.05em;text-transform:uppercase;color:#64748b}
      .bpcp-kpi-val{font-size:22px;font-weight:800;color:#0f172a;margin-top:4px}
      .bpcp-kpi-sub{font-size:11.5px;color:#64748b;margin-top:2px}
      .bpcp-tabs{display:flex;gap:8px;flex-wrap:wrap;margin-bottom:14px;border-bottom:1px solid #e7e5e4;padding-bottom:10px}
      .bpcp-tab{border:1px solid #e2e8f0;background:#fff;color:#334155;padding:8px 14px;border-radius:999px;font-size:13px;font-weight:700;cursor:pointer}
      .bpcp-tab.is-active{background:#be123c;color:#fff;border-color:#be123c}
      .bpcp-toolbar{display:flex;gap:10px;flex-wrap:wrap;align-items:center;justify-content:space-between;margin-bottom:14px}
      .bpcp-chips{display:flex;gap:6px;flex-wrap:wrap}
      .bpcp-chip{border:1px solid #e2e8f0;background:#f8fafc;color:#334155;padding:5px 11px;border-radius:999px;font-size:12px;font-weight:700;cursor:pointer}
      .bpcp-chip.is-active{background:#0f172a;color:#fff;border-color:#0f172a}
      .bpcp-search-row{display:flex;gap:8px;flex-wrap:wrap;align-items:center}
      .bpcp-input,.bpcp-select{padding:8px 11px;border:1px solid #d6d3d1;border-radius:10px;font-size:13px;font-family:inherit;background:#fff;color:#0f172a}
      .bpcp-input{min-width:220px}
      .bpcp-card{background:#fff;border:1px solid #e7e5e4;border-radius:14px;overflow-x:auto;box-shadow:0 4px 16px rgba(15,23,42,0.04)}
      .bpcp-table{width:100%;border-collapse:collapse;font-size:13px;min-width:860px}
      .bpcp-table th{background:#f8fafc;color:#475569;font-size:11px;font-weight:800;text-transform:uppercase;letter-spacing:.04em;text-align:left;padding:11px 12px;border-bottom:1px solid #e2e8f0;white-space:nowrap}
      .bpcp-table td{padding:11px 12px;border-bottom:1px solid #f1f5f9;vertical-align:top;color:#0f172a}
      .bpcp-table tr:last-child td{border-bottom:0}
      .bpcp-pill{display:inline-flex;align-items:center;gap:4px;padding:3px 9px;border-radius:999px;font-size:11px;font-weight:800;white-space:nowrap}
      .bpcp-pill-green{background:#dcfce7;color:#166534;border:1px solid #86efac}
      .bpcp-pill-amber{background:#fef3c7;color:#92400e;border:1px solid #fcd34d}
      .bpcp-pill-blue{background:#dbeafe;color:#1e40af;border:1px solid #93c5fd}
      .bpcp-pill-red{background:#fee2e2;color:#991b1b;border:1px solid #fca5a5}
      .bpcp-pill-gray{background:#f1f5f9;color:#475569;border:1px solid #cbd5e1}
      .bpcp-actions{display:flex;gap:6px;flex-wrap:wrap}
      .bpcp-empty{padding:36px 20px;text-align:center;color:#64748b;font-size:13.5px}
      .bpcp-toast{position:fixed;bottom:24px;right:24px;z-index:99999;padding:12px 18px;border-radius:12px;font-weight:700;font-size:13px;color:#fff;box-shadow:0 12px 28px rgba(15,23,42,.28)}
    `;
    document.head.appendChild(st);
  }

  function showToast(msg, isErr = false) {
    const el = document.createElement('div');
    el.className = 'bpcp-toast';
    el.style.background = isErr ? '#b91c1c' : '#047857';
    el.textContent = msg;
    document.body.appendChild(el);
    setTimeout(() => el.remove(), 3800);
  }

  function rootEl() {
    return document.getElementById('promo-contracts-payments-root');
  }

  function enrichContracts() {
    const payRows = Array.isArray(state.paymentsOverview?.payments) ? state.paymentsOverview.payments : [];
    const paidByCode = new Map();
    const totalByCode = new Map();
    const rzpFullByCode = new Map();
    const cashFullByCode = new Map();
    const openRecByCode = new Map();

    payRows.forEach((pr) => {
      const pd = Number(pr.paidAmount || 0);
      const tot = Number(pr.totalAmount || 0);
      const st = String(pr.paymentStatus || '').toUpperCase();
      const method = String(pr.paymentMethod || '').toUpperCase();
      const text = `${pr.title || ''} ${pr.description || ''}`;
      const match = text.toUpperCase().match(/EW-CON-\d+/);
      if (!match) return;
      const code = match[0];
      paidByCode.set(code, (paidByCode.get(code) || 0) + pd);
      if (tot > (totalByCode.get(code) || 0)) totalByCode.set(code, tot);
      if (st === 'PAID' && method === 'RAZORPAY' && /\[Razorpay:\s*pay_/i.test(text) && pd > 0) rzpFullByCode.set(code, true);
      if (st === 'PAID' && method === 'CASH' && pd > 0) cashFullByCode.set(code, true);
      if (st !== 'PAID' && Number(pr.pendingAmount || 0) > 0 && !openRecByCode.has(code)) openRecByCode.set(code, pr);
    });

    return (state.contracts || []).map((c) => {
      const code = String(c.contractCode || '').trim().toUpperCase();
      const openRec = code ? openRecByCode.get(code) : null;
      const total = Number(c.paymentAmount || 0) > 0
        ? Number(c.paymentAmount)
        : (Number(openRec?.totalAmount || 0) || (code ? (totalByCode.get(code) || 0) : 0));
      const paid = Math.max(Number(c.paidAmount || 0), code ? (paidByCode.get(code) || 0) : 0);
      const remaining = c.remainingAmount != null && Number(c.paidAmount || 0) >= (code ? (paidByCode.get(code) || 0) : 0)
        ? Math.max(0, Number(c.remainingAmount))
        : (openRec && openRec.pendingAmount != null ? Math.max(0, Number(openRec.pendingAmount)) : Math.max(0, total - paid));
      const rzpPaid = Boolean(c.settledRazorpayPaymentId && c.fullyPaid) || (code && Boolean(rzpFullByCode.get(code)));
      const cashPaid = Boolean(c.cashPaidByBrand && c.cashPaidByProfessional && c.fullyPaid) || (code && Boolean(cashFullByCode.get(code)));
      const fullyPaid = Boolean(c.fullyPaid) || (paid > 0 && remaining === 0 && (rzpPaid || cashPaid));
      return { raw: c, total, paid, remaining, rzpPaid, cashPaid, fullyPaid };
    });
  }

  function buildUnifiedPayments() {
    const out = [];
    const seen = new Set();
    const push = (row) => {
      const k = String(row.refKey || '').toUpperCase();
      if (k && seen.has(k)) return;
      if (k) seen.add(k);
      out.push(row);
    };

    const payRows = Array.isArray(state.paymentsOverview?.payments) ? state.paymentsOverview.payments : [];
    payRows.forEach((p) => {
      const st = String(p.paymentStatus || 'PENDING').toUpperCase();
      const method = String(p.paymentMethod || 'MANUAL').toUpperCase();
      const paid = Number(p.paidAmount || 0);
      const total = Number(p.totalAmount || 0);
      const pending = Number(p.pendingAmount != null ? p.pendingAmount : Math.max(0, total - paid));
      const desc = p.description || p.title || 'Payment Record';
      if (method === 'RAZORPAY' && paid <= 0 && !/pay_[A-Za-z0-9]+/i.test(`${p.transactionReference || ''} ${desc}`)) {
        return;
      }
      const ref = p.transactionReference || p.razorpayPaymentId || `PAY-${p.id}`;
      push({
        refKey: ref,
        ref,
        counterparty: p.professionalName || p.receiverName || 'Creator / Professional',
        source: String(p.relatedModule || 'BRAND_PAYMENT').replace(/_/g, ' '),
        description: desc,
        method,
        total,
        paid,
        pending,
        status: st,
        date: p.paymentDate || p.createdAt || '',
      });
    });

    (state.razorpayTx || []).forEach((tx) => {
      const st = String(tx.status || '').toUpperCase();
      if (st !== 'PAID' && st !== 'CAPTURED' && st !== 'FAILED') return;
      const ref = tx.razorpayPaymentId || tx.razorpayOrderId || `RZP-${tx.id}`;
      const amt = Number(tx.amountInr != null ? tx.amountInr : (Number(tx.amountPaise || 0) / 100));
      push({
        refKey: ref,
        ref,
        counterparty: tx.counterpartyName || tx.notes || 'Razorpay Checkout',
        source: String(tx.moduleType || tx.purpose || 'RAZORPAY').replace(/_/g, ' '),
        description: tx.description || tx.purpose || 'Online Razorpay Payment',
        method: 'RAZORPAY',
        total: amt,
        paid: st === 'FAILED' ? 0 : amt,
        pending: st === 'FAILED' ? amt : 0,
        status: st === 'CAPTURED' ? 'PAID' : st,
        date: tx.paidAt || tx.createdAt || '',
      });
    });

    (state.promoInvoices || []).forEach((pi) => {
      const ref = pi.razorpayPaymentId || pi.invoiceNumber || `PROMO-${pi.id}`;
      const amt = Number(pi.totalAmount || pi.amount || 0);
      const st = String(pi.status || 'PAID').toUpperCase();
      push({
        refKey: ref,
        ref,
        counterparty: pi.creatorName || pi.brandName || 'Brand Promotion',
        source: 'BRAND PROMOTION',
        description: pi.description || pi.campaignTitle || 'Brand Promotion Payment',
        method: String(pi.paymentMethod || 'RAZORPAY').toUpperCase(),
        total: amt,
        paid: st === 'PAID' || st === 'COMPLETED' ? amt : 0,
        pending: st === 'PAID' || st === 'COMPLETED' ? 0 : amt,
        status: st,
        date: pi.createdAt || pi.date || '',
      });
    });

    (state.bphPayments || []).forEach((bp) => {
      const ref = bp.razorpayPaymentId || bp.reference || `BPH-${bp.id}`;
      const amt = Number(bp.amount || bp.totalAmount || 0);
      const st = String(bp.status || bp.paymentStatus || 'COMPLETED').toUpperCase();
      push({
        refKey: ref,
        ref,
        counterparty: bp.productionHouseName || 'Production House',
        source: 'PH PROMOTION',
        description: bp.title || bp.description || 'Production House Promotion',
        method: String(bp.paymentMethod || 'RAZORPAY').toUpperCase(),
        total: amt,
        paid: st === 'PAID' || st === 'COMPLETED' ? amt : 0,
        pending: st === 'PAID' || st === 'COMPLETED' ? 0 : amt,
        status: st,
        date: bp.createdAt || bp.paidAt || '',
      });
    });

    out.sort((a, b) => String(b.date || '').localeCompare(String(a.date || '')));
    return out;
  }

  function buildUnifiedInvoices() {
    const out = [];
    const seen = new Set();
    const push = (inv) => {
      const k = String(inv.invoiceNumber || '').toUpperCase();
      if (k && seen.has(k)) return;
      if (k) seen.add(k);
      out.push(inv);
    };
    (state.invoices || []).forEach((i) => push({
      id: i.id,
      invoiceNumber: i.invoiceNumber || `INV-${i.id}`,
      description: i.counterpartyName || i.description || 'Brand Workspace Invoice',
      subtotal: Number(i.subtotal || 0),
      gst: Number(i.gstAmount || 0),
      tds: Number(i.tdsAmount || 0),
      total: Number(i.totalAmount || 0),
      status: String(i.status || 'PENDING').toUpperCase(),
      date: i.createdAt || '',
      raw: i,
    }));
    (state.promoInvoices || []).forEach((i) => push({
      id: i.id,
      invoiceNumber: i.invoiceNumber || `INV-BPR-${i.id}`,
      description: i.campaignTitle || i.description || 'Brand Promotion Invoice',
      subtotal: Number(i.subtotal || i.amount || 0),
      gst: Number(i.gstAmount || 0),
      tds: Number(i.tdsAmount || 0),
      total: Number(i.totalAmount || i.amount || 0),
      status: String(i.status || 'PAID').toUpperCase(),
      date: i.createdAt || '',
      raw: i,
    }));
    out.sort((a, b) => String(b.date || '').localeCompare(String(a.date || '')));
    return out;
  }

  function statusPill(st) {
    const s = String(st || '').toUpperCase();
    if (['PAID', 'COMPLETED', 'SETTLED', 'ACTIVE', 'RELEASED'].includes(s)) return `<span class="bpcp-pill bpcp-pill-green">${esc(s.replace(/_/g, ' '))}</span>`;
    if (['PROFESSIONAL_SIGNED', 'ADVANCE_PAID'].includes(s)) return `<span class="bpcp-pill bpcp-pill-blue">${esc(s.replace(/_/g, ' '))}</span>`;
    if (['PENDING', 'PENDING_SIGNATURE', 'PARTIALLY_PAID', 'UNPAID', 'CHANGES_REQUESTED'].includes(s)) return `<span class="bpcp-pill bpcp-pill-amber">${esc(s.replace(/_/g, ' '))}</span>`;
    if (['FAILED', 'CANCELLED', 'REJECTED', 'EXPIRED', 'DISPUTED'].includes(s)) return `<span class="bpcp-pill bpcp-pill-red">${esc(s.replace(/_/g, ' '))}</span>`;
    return `<span class="bpcp-pill bpcp-pill-gray">${esc(s.replace(/_/g, ' ') || 'DRAFT')}</span>`;
  }

  function updateBadges(contractsCount) {
    const el = document.getElementById('sidebarPromoContractsPayCount');
    if (el) el.textContent = String(contractsCount);
    const subBadge = document.querySelector('#workspaceSubTabs [data-page="promo-contracts-payments"] .subtab-badge');
    if (subBadge) subBadge.textContent = String(contractsCount);
  }

  function isCampaignPostContract(c) {
    const tpl = String(c?.templateType || '').toUpperCase();
    const scope = String(c?.scopeOfWork || '');
    const title = String(c?.title || '');
    return tpl === 'BRAND_COLLABORATION' || /^Campaign #\d+/i.test(scope) || /collaboration agreement/i.test(title);
  }

  function renderContractsTab(enriched) {
    const q = state.ctSearch.trim().toLowerCase();
    const filtered = enriched.filter(({ raw: c, fullyPaid }) => {
      const st = String(c.status || '').toUpperCase();
      const pt = String(c.partyType || c.contractType || 'PROFESSIONAL').toUpperCase();
      const isCampPost = isCampaignPostContract(c);
      if (state.ctType !== 'ALL') {
        if (state.ctType === 'CAMPAIGN_POST') {
          if (!isCampPost) return false;
        } else if (state.ctType === 'EVENT_PRODUCTION') {
          if (pt !== 'EVENT_PRODUCTION' && pt !== 'EVENT_MANAGEMENT') return false;
        } else if (pt !== state.ctType) return false;
      }
      if (state.ctFilter === 'SETTLED' && !fullyPaid) return false;
      else if (state.ctFilter === 'UNPAID' && (fullyPaid || !['ACTIVE', 'COMPLETED', 'DISPUTED'].includes(st))) return false;
      else if (state.ctFilter === 'AWAITING_SIG' && !['PENDING_SIGNATURE', 'PROFESSIONAL_SIGNED'].includes(st)) return false;
      else if (state.ctFilter === 'PENDING' && st !== 'PENDING_SIGNATURE') return false;
      else if (['DRAFT', 'PROFESSIONAL_SIGNED', 'ACTIVE', 'CANCELLED'].includes(state.ctFilter) && st !== state.ctFilter) return false;
      if (!q) return true;
      return `${c.contractCode || ''} ${c.title || ''} ${c.professionalName || ''} ${c.professionalEmail || ''} ${c.eventName || ''}`.toLowerCase().includes(q);
    });

    const chipDefs = [
      ['ALL', 'All'], ['PENDING', 'Pending Sign'], ['PROFESSIONAL_SIGNED', 'Ready to Countersign'],
      ['ACTIVE', 'Active'], ['UNPAID', 'Active Unpaid'], ['SETTLED', 'Settled / Paid'], ['DRAFT', 'Draft'], ['CANCELLED', 'Cancelled']
    ];

    const rowsHtml = filtered.length ? filtered.map(({ raw: c, total, paid, remaining, rzpPaid, cashPaid, fullyPaid }) => {
      const st = String(c.status || '').toUpperCase();
      const isCampPost = isCampaignPostContract(c);
      const typeLabel = isCampPost ? 'CAMPAIGN POST' : String(c.partyType || c.contractType || 'PROFESSIONAL').replace(/_/g, ' ');
      let settleHtml = '<span class="bpcp-pill bpcp-pill-gray">Unpaid</span>';
      if (fullyPaid) {
        const tag = (cashPaid || String(c.paymentMethodChosen || '').toUpperCase() === 'CASH') ? 'Cash · Mutual' : 'Online · Razorpay';
        settleHtml = `<span class="bpcp-pill bpcp-pill-green">✓ Paid (${tag})</span>`;
      } else if (c.cashPaidByBrand && !c.cashPaidByProfessional) {
        settleHtml = `<span class="bpcp-pill bpcp-pill-amber">⏳ Cash: Awaiting Pro</span>`;
      } else if (c.cashPaidByProfessional && !c.cashPaidByBrand) {
        settleHtml = `<span class="bpcp-pill bpcp-pill-blue">Cash: Pro Confirmed</span>`;
      } else if (paid > 0 && remaining > 0) {
        settleHtml = `<span class="bpcp-pill bpcp-pill-amber">Partial (${money(remaining)} left)</span>`;
      }

      const actions = [];
      if (st === 'DRAFT' || st === 'CHANGES_REQUESTED') {
        actions.push(`<button type="button" class="button secondary bpcp-ct-edit" data-id="${c.id}" style="padding:5px 9px;font-size:11.5px">Edit</button>`);
        actions.push(`<button type="button" class="button bpcp-ct-send" data-id="${c.id}" style="padding:5px 9px;font-size:11.5px">Send</button>`);
      }
      if (st === 'PROFESSIONAL_SIGNED') {
        actions.push(`<button type="button" class="button bpcp-ct-countersign" data-id="${c.id}" style="padding:5px 9px;font-size:11.5px">Countersign</button>`);
      }
      if (!fullyPaid && ['ACTIVE', 'COMPLETED', 'DISPUTED'].includes(st)) {
        const rem = remaining > 0 ? remaining : total;
        actions.push(`<button type="button" class="button bpcp-ct-pay" data-id="${c.id}" data-rem="${rem}" data-paid="${paid}" style="padding:5px 9px;font-size:11.5px">💳 Razorpay</button>`);
        if (!(c.cashPaidByBrand && !c.cashPaidByProfessional)) {
          actions.push(`<button type="button" class="button secondary bpcp-ct-cash" data-id="${c.id}" data-rem="${rem}" style="padding:5px 9px;font-size:11.5px;border-color:#15803d;color:#15803d;background:#f0fdf4">💵 ${c.cashPaidByProfessional ? 'Confirm Cash Paid' : 'Cash Paid'}</button>`);
        }
      }
      actions.push(`<button type="button" class="button secondary bpcp-ct-view" data-id="${c.id}" style="padding:5px 9px;font-size:11.5px">View</button>`);
      const pdfUrl = c.signedPdfUrl || `/api/v1/brand/${getBrandId()}/contracts/${c.id}/pdf`;
      actions.push(`<a class="button secondary" style="padding:5px 9px;font-size:11.5px;text-decoration:none" href="${esc(pdfUrl)}" target="_blank" download="contract-${esc(c.contractCode || c.id)}.pdf">PDF</a>`);

      return `
        <tr>
          <td>
            <div style="font-size:11px;font-weight:800;color:#64748b">${esc(c.contractCode || ('#' + c.id))} · ${esc(typeLabel)}</div>
            <div style="font-weight:700;margin-top:2px">${esc(c.title || 'Agreement')}</div>
          </td>
          <td>
            <strong>${esc(c.professionalName || 'Counterparty')}</strong>
            <div style="font-size:11.5px;color:#64748b">${esc(c.professionalEmail || '')}</div>
          </td>
          <td style="white-space:nowrap">${esc(c.startDate || 'TBD')} → ${esc(c.endDate || 'TBD')}</td>
          <td>
            <strong>${money(total)}</strong>
            ${paid > 0 ? `<div style="font-size:11px;color:#15803d;font-weight:700">Paid: ${money(paid)}</div>` : ''}
            ${!fullyPaid && paid > 0 && remaining > 0 ? `<div style="font-size:11px;color:#b45309;font-weight:700">Due: ${money(remaining)}</div>` : ''}
          </td>
          <td>${statusPill(st)}<div style="margin-top:5px">${settleHtml}</div></td>
          <td><div class="bpcp-actions">${actions.join('')}</div></td>
        </tr>`;
    }).join('') : `<tr><td colspan="6" class="bpcp-empty">No contracts match this view. Click <strong>+ Create New Contract</strong> to add one.</td></tr>`;

    return `
      <div class="bpcp-toolbar">
        <div class="bpcp-chips">
          ${chipDefs.map(([k, l]) => `<button type="button" class="bpcp-chip ${state.ctFilter === k ? 'is-active' : ''}" data-bpcp-ctf="${k}">${l}</button>`).join('')}
        </div>
        <div class="bpcp-search-row">
          <select id="bpcp-ct-type" class="bpcp-select" aria-label="Contract type">
            <option value="ALL" ${state.ctType === 'ALL' ? 'selected' : ''}>All Types</option>
            <option value="CAMPAIGN_POST" ${state.ctType === 'CAMPAIGN_POST' ? 'selected' : ''}>Campaign Post Agreements</option>
            <option value="PROFESSIONAL" ${state.ctType === 'PROFESSIONAL' ? 'selected' : ''}>Professional</option>
            <option value="EVENT_PRODUCTION" ${state.ctType === 'EVENT_PRODUCTION' ? 'selected' : ''}>Event Management</option>
            <option value="EVENT_SPONSORSHIP" ${state.ctType === 'EVENT_SPONSORSHIP' ? 'selected' : ''}>Event Sponsorship</option>
          </select>
          <input id="bpcp-ct-search" class="bpcp-input" type="search" value="${esc(state.ctSearch)}" placeholder="Search code, title, creator...">
        </div>
      </div>
      <div class="bpcp-card">
        <table class="bpcp-table">
          <thead><tr><th>Contract</th><th>Counterparty</th><th>Dates</th><th>Amount</th><th>Status &amp; Settlement</th><th>Actions</th></tr></thead>
          <tbody>${rowsHtml}</tbody>
        </table>
      </div>`;
  }

  function renderPaymentsTab(payments) {
    const q = state.paySearch.trim().toLowerCase();
    const filtered = payments.filter((p) => {
      const st = String(p.status || '').toUpperCase();
      const method = String(p.method || '').toUpperCase();
      const src = String(p.source || '').toUpperCase();
      if (state.payFilter === 'COMPLETED' && !['PAID', 'COMPLETED', 'SETTLED', 'RELEASED'].includes(st)) return false;
      if (state.payFilter === 'PENDING' && ['PAID', 'COMPLETED', 'SETTLED', 'RELEASED', 'FAILED'].includes(st)) return false;
      if (state.payFilter === 'RAZORPAY' && !method.includes('RAZORPAY')) return false;
      if (state.payFilter === 'CASH' && !method.includes('CASH')) return false;
      if (state.payFilter === 'PROMO' && !src.includes('PROMO')) return false;
      if (!q) return true;
      return `${p.ref} ${p.counterparty} ${p.source} ${p.description} ${p.method}`.toLowerCase().includes(q);
    });

    const chipDefs = [
      ['ALL', 'All Payments'], ['COMPLETED', 'Completed'], ['PENDING', 'Pending'],
      ['RAZORPAY', 'Online (Razorpay)'], ['CASH', 'Cash Paid'], ['PROMO', 'Brand Promotions']
    ];

    const rowsHtml = filtered.length ? filtered.map((p) => `
      <tr>
        <td><code style="font-size:11.5px;color:#be123c">${esc(p.ref)}</code></td>
        <td><strong>${esc(p.counterparty)}</strong></td>
        <td><span class="bpcp-pill bpcp-pill-gray">${esc(p.source)}</span></td>
        <td>${esc(p.description)}</td>
        <td>${esc(p.method.replace(/_/g, ' '))}</td>
        <td>
          <strong>${money(p.total)}</strong>
          ${p.paid > 0 ? `<div style="font-size:11px;color:#15803d;font-weight:700">Paid: ${money(p.paid)}</div>` : ''}
          ${p.pending > 0 ? `<div style="font-size:11px;color:#b45309;font-weight:700">Pending: ${money(p.pending)}</div>` : ''}
        </td>
        <td>${statusPill(p.status)}</td>
        <td style="white-space:nowrap">${esc(fmtDate(p.date))}</td>
      </tr>`).join('') : `<tr><td colspan="8" class="bpcp-empty">No payments recorded for this filter yet.</td></tr>`;

    return `
      <div class="bpcp-toolbar">
        <div class="bpcp-chips">
          ${chipDefs.map(([k, l]) => `<button type="button" class="bpcp-chip ${state.payFilter === k ? 'is-active' : ''}" data-bpcp-pf="${k}">${l}</button>`).join('')}
        </div>
        <div class="bpcp-search-row">
          <input id="bpcp-pay-search" class="bpcp-input" type="search" value="${esc(state.paySearch)}" placeholder="Search ref, creator, campaign...">
          <button type="button" class="button secondary" id="bpcp-open-billing" style="padding:7px 12px;font-size:12px">Full Billing &amp; GST →</button>
        </div>
      </div>
      <div class="bpcp-card">
        <table class="bpcp-table">
          <thead><tr><th>Reference</th><th>Counterparty</th><th>Source</th><th>Description</th><th>Method</th><th>Amount</th><th>Status</th><th>Date</th></tr></thead>
          <tbody>${rowsHtml}</tbody>
        </table>
      </div>`;
  }

  function renderInvoicesTab(invoices) {
    const q = state.invSearch.trim().toLowerCase();
    const filtered = invoices.filter((i) => !q || `${i.invoiceNumber} ${i.description}`.toLowerCase().includes(q));
    const rowsHtml = filtered.length ? filtered.map((i) => `
      <tr>
        <td><strong>${esc(i.invoiceNumber)}</strong></td>
        <td>${esc(i.description)}</td>
        <td>${money(i.subtotal)}</td>
        <td>${money(i.gst)}</td>
        <td>${money(i.tds)}</td>
        <td><strong>${money(i.total)}</strong></td>
        <td>${statusPill(i.status)}</td>
        <td style="white-space:nowrap">${esc(fmtDate(i.date))}</td>
        <td><button type="button" class="button secondary bpcp-inv-open" style="padding:5px 10px;font-size:11.5px">View in Billing →</button></td>
      </tr>`).join('') : `<tr><td colspan="9" class="bpcp-empty">No invoices generated yet.</td></tr>`;

    return `
      <div class="bpcp-toolbar">
        <div style="font-size:13px;color:#64748b">All formal GST/TDS invoices &amp; Brand Promotion invoices.</div>
        <input id="bpcp-inv-search" class="bpcp-input" type="search" value="${esc(state.invSearch)}" placeholder="Search invoice #, description...">
      </div>
      <div class="bpcp-card">
        <table class="bpcp-table">
          <thead><tr><th>Invoice #</th><th>Description</th><th>Subtotal</th><th>GST</th><th>TDS</th><th>Total</th><th>Status</th><th>Date</th><th>Action</th></tr></thead>
          <tbody>${rowsHtml}</tbody>
        </table>
      </div>`;
  }

  function render() {
    ensureStyles();
    const root = rootEl();
    if (!root) return;

    const enrichedContracts = enrichContracts();
    const payments = buildUnifiedPayments();
    const invoices = buildUnifiedInvoices();

    const awaitingSig = enrichedContracts.filter((x) => ['PENDING_SIGNATURE', 'PROFESSIONAL_SIGNED'].includes(String(x.raw.status || '').toUpperCase())).length;
    const totalPaid = payments.filter((p) => ['PAID', 'COMPLETED', 'SETTLED', 'RELEASED'].includes(String(p.status || '').toUpperCase()))
      .reduce((acc, p) => acc + Number(p.paid || 0), 0);
    const remainingDue = enrichedContracts.filter((x) => !x.fullyPaid && ['ACTIVE', 'COMPLETED', 'DISPUTED'].includes(String(x.raw.status || '').toUpperCase()))
      .reduce((acc, x) => acc + Number(x.remaining || 0), 0);

    updateBadges(enrichedContracts.length);

    root.innerHTML = `
      <div class="bpcp-head">
        <div>
          <div class="eyebrow">BRAND PROMOTION · AGREEMENTS &amp; LEDGER</div>
          <h1 class="title" style="margin:2px 0 4px">Contracts &amp; Payments</h1>
          <p class="sub" style="margin:0">All brand contracts, mutual signatures, Razorpay online payments, mutual Cash Paid confirmations, payment records, and invoices.</p>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap">
          <button type="button" class="button secondary" id="bpcp-refresh">↻ Refresh</button>
          <button type="button" class="button" id="bpcp-new-contract">+ Create New Contract</button>
        </div>
      </div>

      <div class="bpcp-kpis">
        <button type="button" class="bpcp-kpi" data-bpcp-jump="contracts:ALL">
          <div class="bpcp-kpi-lbl">Total Contracts</div>
          <div class="bpcp-kpi-val">${enrichedContracts.length}</div>
          <div class="bpcp-kpi-sub">${enrichedContracts.filter((x) => x.raw.status === 'ACTIVE').length} active</div>
        </button>
        <button type="button" class="bpcp-kpi" data-bpcp-jump="contracts:AWAITING_SIG">
          <div class="bpcp-kpi-lbl">Awaiting Signature</div>
          <div class="bpcp-kpi-val" style="color:#d97706">${awaitingSig}</div>
          <div class="bpcp-kpi-sub">Pending or ready to countersign</div>
        </button>
        <button type="button" class="bpcp-kpi" data-bpcp-jump="payments:COMPLETED">
          <div class="bpcp-kpi-lbl">Total Paid</div>
          <div class="bpcp-kpi-val" style="color:#15803d">${money(totalPaid)}</div>
          <div class="bpcp-kpi-sub">Verified online &amp; cash</div>
        </button>
        <button type="button" class="bpcp-kpi" data-bpcp-jump="contracts:UNPAID">
          <div class="bpcp-kpi-lbl">Remaining Due</div>
          <div class="bpcp-kpi-val" style="color:#be123c">${money(remainingDue)}</div>
          <div class="bpcp-kpi-sub">On active agreements</div>
        </button>
        <button type="button" class="bpcp-kpi" data-bpcp-jump="invoices:ALL">
          <div class="bpcp-kpi-lbl">Invoices</div>
          <div class="bpcp-kpi-val">${invoices.length}</div>
          <div class="bpcp-kpi-sub">GST &amp; promo invoices</div>
        </button>
      </div>

      <div class="bpcp-tabs" role="tablist">
        <button type="button" class="bpcp-tab ${state.tab === 'contracts' ? 'is-active' : ''}" data-bpcp-tab="contracts">All Contracts (${enrichedContracts.length})</button>
        <button type="button" class="bpcp-tab ${state.tab === 'payments' ? 'is-active' : ''}" data-bpcp-tab="payments">All Payments (${payments.length})</button>
        <button type="button" class="bpcp-tab ${state.tab === 'invoices' ? 'is-active' : ''}" data-bpcp-tab="invoices">Invoices (${invoices.length})</button>
      </div>

      <div>
        ${state.tab === 'contracts' ? renderContractsTab(enrichedContracts)
          : (state.tab === 'payments' ? renderPaymentsTab(payments) : renderInvoicesTab(invoices))}
      </div>`;

    const byId = new Map(enrichedContracts.map((x) => [String(x.raw.id), x.raw]));

    root.querySelector('#bpcp-refresh')?.addEventListener('click', () => load(getBrandId()));
    root.querySelector('#bpcp-new-contract')?.addEventListener('click', () => {
      if (typeof window.openContractModal === 'function') window.openContractModal(null);
      else if (typeof window.setPage === 'function') window.setPage('contracts');
    });
    root.querySelectorAll('[data-bpcp-tab]').forEach((b) => {
      b.onclick = () => { state.tab = b.dataset.bpcpTab; render(); };
    });
    root.querySelectorAll('[data-bpcp-jump]').forEach((b) => {
      b.onclick = () => {
        const [t, f] = b.dataset.bpcpJump.split(':');
        state.tab = t;
        if (t === 'contracts') state.ctFilter = f;
        if (t === 'payments') state.payFilter = f;
        render();
      };
    });
    root.querySelectorAll('[data-bpcp-ctf]').forEach((b) => {
      b.onclick = () => { state.ctFilter = b.dataset.bpcpCtf; render(); };
    });
    root.querySelector('#bpcp-ct-type')?.addEventListener('change', (e) => { state.ctType = e.target.value; render(); });
    const ctSearch = root.querySelector('#bpcp-ct-search');
    if (ctSearch) {
      ctSearch.oninput = (e) => {
        state.ctSearch = e.target.value;
        const pos = e.target.selectionStart;
        render();
        const next = root.querySelector('#bpcp-ct-search');
        if (next) { next.focus(); try { next.setSelectionRange(pos, pos); } catch (_) {} }
      };
    }
    root.querySelectorAll('[data-bpcp-pf]').forEach((b) => {
      b.onclick = () => { state.payFilter = b.dataset.bpcpPf; render(); };
    });
    const paySearch = root.querySelector('#bpcp-pay-search');
    if (paySearch) {
      paySearch.oninput = (e) => {
        state.paySearch = e.target.value;
        const pos = e.target.selectionStart;
        render();
        const next = root.querySelector('#bpcp-pay-search');
        if (next) { next.focus(); try { next.setSelectionRange(pos, pos); } catch (_) {} }
      };
    }
    const invSearch = root.querySelector('#bpcp-inv-search');
    if (invSearch) {
      invSearch.oninput = (e) => {
        state.invSearch = e.target.value;
        const pos = e.target.selectionStart;
        render();
        const next = root.querySelector('#bpcp-inv-search');
        if (next) { next.focus(); try { next.setSelectionRange(pos, pos); } catch (_) {} }
      };
    }
    root.querySelector('#bpcp-open-billing')?.addEventListener('click', () => {
      if (typeof window.setPage === 'function') window.setPage('billing');
    });
    root.querySelectorAll('.bpcp-inv-open').forEach((b) => {
      b.onclick = () => { if (typeof window.setPage === 'function') window.setPage('billing'); };
    });

    root.querySelectorAll('.bpcp-ct-view').forEach((b) => {
      b.onclick = () => {
        const c = byId.get(b.dataset.id);
        if (c && typeof window.openContractDetail === 'function') window.openContractDetail(c);
      };
    });
    root.querySelectorAll('.bpcp-ct-edit').forEach((b) => {
      b.onclick = () => {
        const c = byId.get(b.dataset.id);
        if (c && typeof window.openContractModal === 'function') window.openContractModal(c);
      };
    });
    root.querySelectorAll('.bpcp-ct-send').forEach((b) => {
      b.onclick = async () => {
        b.disabled = true;
        try {
          await apiFetch(`/api/v1/brand/${getBrandId()}/contracts/${b.dataset.id}/send`, { method: 'POST' });
          showToast('Contract sent for signature.');
          await load(getBrandId());
        } catch (err) { showToast(err.message, true); b.disabled = false; }
      };
    });
    root.querySelectorAll('.bpcp-ct-countersign').forEach((b) => {
      b.onclick = async () => {
        b.disabled = true;
        try {
          await apiFetch(`/api/v1/brand/${getBrandId()}/contracts/${b.dataset.id}/countersign`, { method: 'POST', body: JSON.stringify({}) });
          showToast('Contract countersigned & active! Payment options unlocked.');
          await load(getBrandId());
        } catch (err) { showToast(err.message, true); b.disabled = false; }
      };
    });
    root.querySelectorAll('.bpcp-ct-pay').forEach((b) => {
      b.onclick = () => {
        const c = byId.get(b.dataset.id);
        if (c && typeof window.openContractPaymentModal === 'function') {
          window.openContractPaymentModal(c, Number(b.dataset.rem || 0), Number(b.dataset.paid || 0));
        }
      };
    });
    root.querySelectorAll('.bpcp-ct-cash').forEach((b) => {
      b.onclick = () => {
        const c = byId.get(b.dataset.id);
        if (c && typeof window.openContractCashPaidModal === 'function') {
          window.openContractCashPaidModal(c, Number(b.dataset.rem || 0));
        }
      };
    });
  }

  async function load(brandId) {
    if (brandId) state.brandId = brandId;
    const bid = getBrandId();
    ensureStyles();
    const root = rootEl();
    if (root && !state.loaded) {
      root.innerHTML = '<div class="bpcp-empty">Loading all contracts and payments...</div>';
    }
    try {
      const [ctRes, payOv, rzpRes, invRes, promoInvRes, bphRes] = await Promise.all([
        apiFetch(`/api/v1/brand/${bid}/contracts?status=ALL&q=`),
        apiFetch('/api/v1/brand/payments/overview').catch(() => ({})),
        apiFetch('/api/payments/my').catch(() => []),
        apiFetch(`/api/v1/brand/${bid}/invoices`).catch(() => []),
        apiFetch(`/api/v1/brand/${bid}/promotions/invoices`).catch(() => []),
        apiFetch(`/api/v1/brand/${bid}/bph/payments`).catch(() => [])
      ]);
      state.contracts = Array.isArray(ctRes?.contracts) ? ctRes.contracts : (Array.isArray(ctRes) ? ctRes : []);
      state.paymentsOverview = payOv || {};
      state.razorpayTx = Array.isArray(rzpRes) ? rzpRes : [];
      state.invoices = Array.isArray(invRes) ? invRes : [];
      state.promoInvoices = Array.isArray(promoInvRes) ? promoInvRes : [];
      state.bphPayments = Array.isArray(bphRes) ? bphRes : [];
      state.loaded = true;
      render();
    } catch (err) {
      if (root) root.innerHTML = `<div class="bpcp-empty"><strong>Could not load Contracts &amp; Payments</strong><p>${esc(err.message)}</p></div>`;
    }
  }

  window.EW_PROMO_CONTRACTS_PAYMENTS = { load, render };
})();
