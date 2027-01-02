/* Brand Dashboard -> Promotion -> Production House Sponsorship Workflow
 * Uses the exact same .bph-root color room/tokens (#be123c / #B81D24 crimson accents, clean white cards, rounded pills).
 */
(function () {
  'use strict';

  const FORMATS = ['Feature Film', 'Web Series', 'Reality Show', 'Music Video'];
  const INTEGRATION_TYPES = ['Hero Product Usage', 'Background Prop/Logo', 'Verbal Mention', 'Co-Branded Promotion'];
  const DEAL_TRACKER_STEPS = [
    ['REQUEST_SENT', 'Request / Pitch'],
    ['PENDING_AGREEMENT', 'Agreement'],
    ['PENDING_PAYMENT', 'Milestone Payment'],
    ['ACTIVE_WORK', 'In Production'],
    ['DRAFT_SUBMITTED', 'Deliverable Review'],
    ['DEMO_SUBMITTED', 'Demo Sent for Approval'],
    ['DEMO_APPROVED', 'Demo Approved'],
    ['CHANGES_REQUESTED', 'Changes Requested'],
    ['COMPLETED', 'Completed']
  ];

  const state = {
    brandId: null,
    tab: 'deals', // deals | explore | briefs | prm-agreements
    dealFilter: 'ALL', // ALL | PENDING | CHANGES_REQUESTED | COMPLETED
    createOpen: false,
    createMenuOpen: false,
    createMode: 'sponsorship', // sponsorship | brief
    opportunities: [],
    briefs: [],
    deals: [],
    prmAgreements: [],
    payments: [],
    filters: { format: 'ALL', genre: 'ALL', language: 'ALL', releaseWindow: '', maxBudget: '' }
  };

  const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const money = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');

  function toast(msg) {
    let el = document.getElementById('bph-toast');
    if (!el) {
      el = document.createElement('div');
      el.id = 'bph-toast';
      el.className = 'bph-toast';
      document.body.appendChild(el);
    }
    el.textContent = msg;
    el.hidden = false;
    clearTimeout(el._t);
    el._t = setTimeout(() => { el.hidden = true; }, 3400);
  }

  function statusPill(status) {
    const u = String(status || '').toUpperCase();
    if (['COMPLETED', 'APPROVED', 'ACCEPTED', 'PAID', 'CONFIRMED', 'BARTER_ACTIVE'].includes(u)) return 'bph-pill bph-pill-green';
    if (['DECLINED', 'CANCELLED', 'REVISION_REQUESTED', 'CLOSED'].includes(u)) return 'bph-pill bph-pill-red';
    if (['PENDING_AGREEMENT', 'PENDING_PAYMENT', 'OFFLINE_PROOF_SUBMITTED', 'DRAFT_SUBMITTED', 'FINAL_PAYMENT_PENDING'].includes(u)) return 'bph-pill bph-pill-amber';
    return 'bph-pill';
  }

  function stepIndex(status) {
    const u = String(status || '').toUpperCase();
    if (u === 'REQUEST_SENT' || u === 'PITCH_ACCEPTED') return 0;
    if (u === 'PENDING_AGREEMENT') return 1;
    if (u === 'PENDING_PAYMENT' || u === 'OFFLINE_PROOF_SUBMITTED') return 2;
    if (u === 'ACTIVE_WORK' || u === 'BARTER_ACTIVE' || u === 'REVISION_REQUESTED') return 3;
    if (u === 'DRAFT_SUBMITTED' || u === 'FINAL_PAYMENT_PENDING') return 4;
    if (u === 'COMPLETED') return 5;
    return 0;
  }

  async function api(path, opts = {}) {
    const jwt = sessionStorage.getItem('ew_brand_jwt');
    const hdrs = {
      'Content-Type': 'application/json',
      'X-EW-Portal-Role': 'BRAND',
      ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}),
      ...(opts.headers || {})
    };
    const r = await fetch(`/api/v1/brand/${state.brandId}${path}`, {
      credentials: 'same-origin',
      ...opts,
      headers: hdrs
    });
    if (!r.ok) {
      let msg = `Request failed (${r.status})`;
      try { const d = await r.json(); msg = d.detail || d.message || d.error || msg; } catch (_) {}
      throw new Error(msg);
    }
    return r.status === 204 ? null : r.json();
  }

  async function uploadReceiptFile(file) {
    const jwt = sessionStorage.getItem('ew_brand_jwt');
    const fd = new FormData();
    fd.append('file', file);
    const r = await fetch(`/api/v1/brand/${state.brandId}/sponsorship-upload`, {
      method: 'POST',
      credentials: 'same-origin',
      headers: { 'X-EW-Portal-Role': 'BRAND', ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}) },
      body: fd
    });
    if (!r.ok) throw new Error('Receipt upload failed');
    const d = await r.json();
    return d.url || '';
  }

  function closeModal() {
    document.getElementById('spn-brand-modal')?.remove();
  }

  function openModal(html) {
    closeModal();
    const bg = document.createElement('div');
    bg.id = 'spn-brand-modal';
    bg.className = 'bph-modal-bg';
    bg.innerHTML = `<div class="bph-root bph-modal">${html}</div>`;
    bg.addEventListener('click', (e) => { if (e.target === bg) closeModal(); });
    document.body.appendChild(bg);
    bg.querySelectorAll('[data-spn-close]').forEach((b) => b.addEventListener('click', closeModal));
  }

  function downloadGstInvoice(deal, payment) {
    const html = `<!doctype html><html><head><meta charset="utf-8"><title>GST Invoice ${esc(payment.invoiceNumber)}</title>
<style>body{font-family:Arial,sans-serif;max-width:780px;margin:28px auto;padding:0 18px;color:#0f172a;line-height:1.55}h1{color:#be123c;border-bottom:2px solid #be123c;padding-bottom:8px}.box{background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:14px;margin:14px 0}table{width:100%;border-collapse:collapse;margin-top:10px}th,td{padding:10px;border-bottom:1px solid #e2e8f0;text-align:left}.right{text-align:right}.total{font-size:1.1rem;font-weight:800;color:#be123c}</style></head><body>
<h1>Entertainment World™ — Tax Invoice (GST)</h1>
<div class="box"><b>Invoice No:</b> ${esc(payment.invoiceNumber)}<br><b>Date:</b> ${esc(payment.paymentDate || '')}<br><b>Mode:</b> ${esc(payment.paymentMode)} &bull; <b>Ref/UTR:</b> ${esc(payment.transactionRef || '—')}<br><b>Status:</b> ${esc(payment.status)}</div>
<div class="box"><b>Billed To (Brand):</b> ${esc(deal.brandName)}<br><b>Production House:</b> ${esc(deal.productionHouseName)}<br><b>Project:</b> ${esc(deal.projectTitle)} (${esc(deal.sponsorshipTier)})</div>
<table><thead><tr><th>Description</th><th class="right">Amount (₹)</th></tr></thead><tbody>
<tr><td>Sponsorship Milestone — ${esc(payment.milestoneType)} (50%)</td><td class="right">${money(payment.baseAmount)}</td></tr>
<tr><td>GST @ 18%</td><td class="right">${money(payment.gstAmount)}</td></tr>
<tr><td class="total">Total Paid</td><td class="right total">${money(payment.totalAmount)}</td></tr>
</tbody></table></body></html>`;
    const blob = new Blob([html], { type: 'text/html;charset=utf-8' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = `GST-Invoice-${payment.invoiceNumber || deal.id}.html`;
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 1000);
  }

  async function loadAll() {
    const qs = new URLSearchParams();
    if (state.filters.format && state.filters.format !== 'ALL') qs.set('format', state.filters.format);
    if (state.filters.genre && state.filters.genre !== 'ALL') qs.set('genre', state.filters.genre);
    if (state.filters.language && state.filters.language !== 'ALL') qs.set('language', state.filters.language);
    if (state.filters.releaseWindow) qs.set('releaseWindow', state.filters.releaseWindow);
    if (state.filters.maxBudget) qs.set('maxBudget', state.filters.maxBudget);

    state.transactions = [];
    const [opps, briefs, deals, pays, txns, prmList] = await Promise.all([
      api(`/sponsorship-opportunities${qs.toString() ? '?' + qs.toString() : ''}`).catch(() => []),
      api('/sponsorship-briefs').catch(() => []),
      api('/sponsorship-deals').catch(() => []),
      api('/sponsorship-payments').catch(() => []),
      api('/transactions').catch(() => []),
      window.EW_BRAND_PRM_AGREEMENTS ? window.EW_BRAND_PRM_AGREEMENTS.fetchList(state.brandId) : Promise.resolve([])
    ]);
    state.opportunities = Array.isArray(opps) ? opps : [];
    state.briefs = Array.isArray(briefs) ? briefs : [];
    state.deals = Array.isArray(deals) ? deals : [];
    state.payments = Array.isArray(pays) ? pays : [];
    state.transactions = Array.isArray(txns) ? txns : [];
    state.prmAgreements = Array.isArray(prmList) ? prmList : [];
    render();
  }

  // ==================== TAB 1: EXPLORE STUDIO PROJECTS ====================

  function renderProjectCard(p, highlight = false) {
    const tiers = Array.isArray(p.availableTiers) && p.availableTiers.length ? p.availableTiers : ['Title Sponsor', 'In-Scene Placement', 'Barter'];
    const hasDeal = p.dealStatus && p.dealStatus !== 'NONE';
    return `
      <article class="bph-card spn-proj-card ${highlight ? 'spn-matched-card' : ''}">
        ${p.posterUrl ? `<img class="spn-poster" src="${esc(p.posterUrl)}" alt="${esc(p.projectTitle)}">` : `<div class="spn-poster spn-poster-placeholder">🎬 ${esc(p.projectType)}</div>`}
        <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;margin-top:10px;">
          <div>
            <h4 style="margin:0;font-size:1rem;font-weight:800;">${esc(p.projectTitle)}</h4>
            <div style="font-size:0.78rem;color:var(--bph-muted);margin-top:2px;">
              ${esc(p.productionHouseName)} ${p.verified ? '<span class="spn-verified">✔ Verified</span>' : ''}
            </div>
          </div>
          ${p.matched ? `<span class="spn-match-badge">Matched ${esc(p.matchScore)}%</span>` : `<span class="bph-pill">${esc(p.projectType)}</span>`}
        </div>
        <div class="bph-chips" style="margin:10px 0;">
          <span class="bph-chip">${esc(p.projectType)}</span>
          <span class="bph-chip">${esc(p.genre)}</span>
          <span class="bph-chip">${esc(p.projectLanguage)}</span>
          <span class="bph-chip">${esc(p.expectedTimeline)}</span>
        </div>
        <div style="font-size:0.78rem;color:var(--bph-muted);margin-bottom:6px;"><strong>OTT / Distribution:</strong> ${esc(p.ottDistribution || 'Open')}</div>
        <div style="font-size:0.78rem;margin-bottom:8px;"><strong>Available Tiers:</strong> ${tiers.map((t) => esc(t)).join(' · ')}</div>
        ${(p.matchReasons || []).length ? `<div class="spn-reasons">${p.matchReasons.slice(0, 2).map((r) => `<span>✦ ${esc(r)}</span>`).join('')}</div>` : ''}
        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-top:12px;padding-top:10px;border-top:1px solid var(--bph-border);">
          <div>
            <div style="font-size:0.68rem;text-transform:uppercase;color:var(--bph-muted);font-weight:700;">Starting Budget</div>
            <div style="font-size:0.98rem;font-weight:800;">${money(p.minBudget || p.sponsorshipTargetBudget)}</div>
          </div>
          ${hasDeal
            ? `<span class="${statusPill(p.dealStatus)}">${esc(String(p.dealStatus).replace(/_/g, ' '))}</span>`
            : `<button type="button" class="bph-btn" data-spn-sponsor="${p.id}">Sponsor Project</button>`}
        </div>
      </article>`;
  }

  function renderExploreTab() {
    const recommended = state.opportunities.filter((p) => p.matched);
    return `
      ${recommended.length ? `
      <section class="spn-rec-strip">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;flex-wrap:wrap;gap:8px;">
          <div>
            <h3 style="margin:0;font-size:1.02rem;color:var(--bph-accent);">★ Recommended for Your Brand</h3>
            <p style="margin:2px 0 0;font-size:0.78rem;color:var(--bph-muted);">Auto-matched studio projects (score ≥ 70%) based on your brand profile, audience, language &amp; budget.</p>
          </div>
          <span class="spn-match-badge">${recommended.length} Matches</span>
        </div>
        <div class="bph-cards-grid">${recommended.slice(0, 3).map((p) => renderProjectCard(p, true)).join('')}</div>
      </section>` : ''}

      <div class="bph-filters spn-filter-bar">
        <select id="spn-f-format" class="bph-select">
          <option value="ALL">All Formats</option>
          ${FORMATS.map((f) => `<option value="${esc(f)}" ${state.filters.format === f ? 'selected' : ''}>${esc(f)}</option>`).join('')}
        </select>
        <select id="spn-f-genre" class="bph-select">
          <option value="ALL">All Genres</option>
          ${['Drama', 'Action', 'Comedy', 'Thriller', 'Romance', 'Sci-Fi', 'Documentary'].map((g) => `<option value="${g}" ${state.filters.genre === g ? 'selected' : ''}>${g}</option>`).join('')}
        </select>
        <select id="spn-f-lang" class="bph-select">
          <option value="ALL">All Languages</option>
          ${['Hindi', 'English', 'Kannada', 'Telugu', 'Tamil', 'Malayalam', 'Marathi', 'Pan-India'].map((l) => `<option value="${l}" ${state.filters.language === l ? 'selected' : ''}>${l}</option>`).join('')}
        </select>
        <input id="spn-f-window" class="bph-input" placeholder="Release Window (e.g. Q4 2026)" value="${esc(state.filters.releaseWindow)}">
        <input id="spn-f-budget" type="number" class="bph-input" placeholder="Max Budget (₹)" value="${esc(state.filters.maxBudget)}">
        <button type="button" class="bph-btn" id="spn-f-apply">Filter</button>
      </div>

      ${state.opportunities.length
        ? `<div class="bph-cards-grid">${state.opportunities.map((p) => renderProjectCard(p, false)).join('')}</div>`
        : `<div class="bph-card" style="text-align:center;padding:34px;color:var(--bph-muted);"><h4 style="margin:0 0 6px;color:var(--bph-text);">No studio projects open for sponsorship yet</h4><p style="margin:0;">Post a sponsorship requirement so Production Houses can pitch their upcoming projects directly to you.</p></div>`}
    `;
  }

  // ==================== TAB 2: MY SPONSORSHIP BRIEFS ====================

  function renderBriefsTab() {
    if (!state.briefs.length) {
      return `<div class="bph-card" style="text-align:center;padding:34px;color:var(--bph-muted);">
        <h4 style="margin:0 0 6px;color:var(--bph-text);">No sponsorship briefs posted yet</h4>
        <p style="margin:0 0 12px;">Post a requirement and receive customized integration pitches from verified Production Houses.</p>
        <button type="button" class="bph-btn" data-spn-post-brief>+ Post Sponsorship Requirement</button>
      </div>`;
    }
    return `<div class="bph-cards-grid">${state.briefs.map((b) => `
      <article class="bph-card">
        <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;">
          <div>
            <h4 style="margin:0;font-size:1rem;font-weight:800;">${esc(b.title)}</h4>
            <div style="font-size:0.78rem;color:var(--bph-muted);margin-top:2px;">Product: <strong>${esc(b.productName)}</strong></div>
          </div>
          <span class="${statusPill(b.status)}">${esc(b.status)}</span>
        </div>
        <div class="bph-chips" style="margin:10px 0;">
          ${b.targetFormats ? `<span class="bph-chip">${esc(b.targetFormats)}</span>` : ''}
          <span class="bph-chip">${esc(b.integrationType || 'Integration')}</span>
          <span class="bph-chip">${esc(String(b.dealType || 'CASH').replace(/_/g, ' '))}</span>
        </div>
        <p style="font-size:0.82rem;color:var(--bph-text);margin:6px 0 10px;">${esc(b.description || '—')}</p>
        <div style="font-size:0.78rem;color:var(--bph-muted);">
          Budget: <strong>${money(b.budgetMin)} – ${money(b.budgetMax)}</strong>
          ${b.targetLanguages ? ` · ${esc(b.targetLanguages)}` : ''}
          ${b.productShippingRequired ? ' · 📦 Shipping Required' : ''}
        </div>
        <div class="bph-actions" style="margin-top:12px;">
          <button type="button" class="bph-btn" data-spn-view-pitches="${b.id}">View Pitches (${Number(b.pitchCount || 0)})</button>
        </div>
      </article>`).join('')}</div>`;
  }

  // ==================== TAB 3: ACTIVE DEALS & PAYMENTS ====================

  function dealCategory(d) {
    const u = String(d.status || '').toUpperCase();
    if (u === 'COMPLETED') return 'COMPLETED';
    if (u === 'CHANGES_REQUESTED' || u === 'REVISION_REQUESTED' || (d.revisionFeedback && !d.deliverableApproved)) return 'CHANGES_REQUESTED';
    return 'PENDING';
  }

  function fmtActivityDate(val) {
    if (!val) return 'Just now';
    try {
      const dt = new Date(val);
      if (isNaN(dt.getTime())) return String(val).slice(0, 16);
      return dt.toLocaleString('en-IN', { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' });
    } catch (_) {
      return String(val).slice(0, 16);
    }
  }

  function buildRecentActivities(d) {
    const items = [];
    if (d.createdAt || d.updatedAt) {
      items.push({
        type: 'info',
        title: 'Sponsorship Request Created',
        detail: `${d.projectTitle || 'Studio Project'} (${d.sponsorshipTier || 'Standard'}) sent to ${d.productionHouseName || 'Production House'}.`,
        time: d.createdAt || d.updatedAt
      });
    } else {
      items.push({
        type: 'info',
        title: 'Sponsorship Request Created',
        detail: `${d.projectTitle || 'Studio Project'} (${d.sponsorshipTier || 'Standard'}) sent to ${d.productionHouseName || 'Production House'}.`,
        time: ''
      });
    }
    if (d.brandSigned) {
      items.push({
        type: 'done',
        title: 'Brand Signed Digital Agreement',
        detail: `Signed by ${d.brandSignedBy || 'Authorized Signatory'}.`,
        time: d.brandSignedAt || ''
      });
    }
    if (d.phSigned) {
      items.push({
        type: 'done',
        title: 'Studio Signed Digital Agreement',
        detail: `Signed by ${d.phSignedBy || d.productionHouseName || 'Production House'}.`,
        time: d.phSignedAt || ''
      });
    }
    if (d.brandAdVideoUrl || d.brandPosterUrl || d.brandPromoGuidelines) {
      const parts = [];
      if (d.brandAdVideoUrl) parts.push('Ad Video');
      if (d.brandPosterUrl) parts.push('Poster/Logo');
      if (d.brandPromoGuidelines) parts.push('Guidelines');
      items.push({
        type: 'done',
        title: 'Brand Promotional Assets Sent',
        detail: `Shared ${parts.join(', ')} with ${d.productionHouseName || 'Studio'}.`,
        time: d.brandAssetsUpdatedAt || d.updatedAt || ''
      });
    }
    (d.payments || []).forEach((p) => {
      const isDone = ['PAID', 'CONFIRMED', 'VERIFIED', 'APPROVED'].includes(String(p.status || '').toUpperCase());
      items.push({
        type: isDone ? 'done' : 'warn',
        title: `${p.milestoneType || 'Milestone'} Payment (${money(p.totalAmount)})`,
        detail: `${p.paymentMode || 'ONLINE'} · Status: ${p.status === 'CASH_CONFIRMATION_PENDING' ? 'Awaiting PH Confirmation' : (p.status || 'PENDING')}`,
        time: p.paymentDate || p.createdAt || ''
      });
    });
    if (d.demoUrl || d.draftMediaUrl) {
      items.push({
        type: 'info',
        title: 'Studio Uploaded Deliverable / Demo',
        detail: d.draftNotes ? String(d.draftNotes).slice(0, 90) : 'Rough cut / proof submitted for brand review.',
        time: d.draftSubmittedAt || d.updatedAt || ''
      });
    }
    if (d.revisionFeedback && !d.deliverableApproved) {
      items.push({
        type: 'warn',
        title: 'Changes Requested by Brand',
        detail: String(d.revisionFeedback).slice(0, 110),
        time: d.revisionRequestedAt || d.updatedAt || ''
      });
    }
    if (d.deliverableApproved) {
      items.push({
        type: 'done',
        title: 'Deliverable Approved',
        detail: 'Brand approved the submitted demo / deliverable.',
        time: d.deliverableApprovedAt || d.updatedAt || ''
      });
    }
    if (String(d.status || '').toUpperCase() === 'COMPLETED') {
      items.push({
        type: 'done',
        title: 'Deal Completed',
        detail: 'All milestones, assets, and deliverables are settled.',
        time: d.updatedAt || ''
      });
    }
    return items.reverse();
  }

  function renderDealsFilterBar() {
    const allCount = state.deals.length;
    const pendingCount = state.deals.filter((d) => dealCategory(d) === 'PENDING').length;
    const changesCount = state.deals.filter((d) => dealCategory(d) === 'CHANGES_REQUESTED').length;
    const completedCount = state.deals.filter((d) => dealCategory(d) === 'COMPLETED').length;
    const tabs = [
      ['ALL', 'All', allCount],
      ['PENDING', 'Pending', pendingCount],
      ['CHANGES_REQUESTED', 'Changes Requested', changesCount],
      ['COMPLETED', 'Completed', completedCount]
    ];
    return `
      <div class="spn-status-filter-bar" role="tablist" aria-label="Filter sponsorship deals by status">
        ${tabs.map(([key, label, cnt]) => `
          <button type="button" role="tab" aria-selected="${state.dealFilter === key}" class="spn-filter-pill ${state.dealFilter === key ? 'active' : ''}" data-spn-deal-filter="${key}">
            <span>${esc(label)}</span>
            <span class="spn-fp-count">${cnt}</span>
          </button>`).join('')}
      </div>`;
  }

  function renderDealsTab() {
    const filteredDeals = state.dealFilter === 'ALL'
      ? state.deals
      : state.deals.filter((d) => dealCategory(d) === state.dealFilter);

    const filterBar = renderDealsFilterBar();

    if (!state.deals.length) {
      return `${filterBar}<div class="bph-card" style="text-align:center;padding:34px;color:var(--bph-muted);">
        <h4 style="margin:0 0 6px;color:var(--bph-text);">No active sponsorship deals yet</h4>
        <p style="margin:0 0 12px;">Click <strong>+ Create New</strong> above to launch a sponsorship deal or post a requirement for verified studios.</p>
        <button type="button" class="bph-btn-crimson" data-spn-open-inline="sponsorship">+ Create New Sponsorship</button>
      </div>` + renderTransactionHistory();
    }

    if (!filteredDeals.length) {
      return `${filterBar}<div class="bph-card" style="text-align:center;padding:28px;color:var(--bph-muted);">
        <h4 style="margin:0 0 6px;color:var(--bph-text);">No deals match "${esc(state.dealFilter.replace(/_/g, ' '))}"</h4>
        <p style="margin:0 0 10px;">Switch filters or click <strong>+ Create New</strong> to start a new sponsorship deal.</p>
        <button type="button" class="bph-btn bph-btn-ghost" data-spn-deal-filter="ALL">Show All Deals</button>
      </div>` + renderTransactionHistory();
    }

    return filterBar + filteredDeals.map((d) => {
      const idx = stepIndex(d.status);
      const bothSigned = d.brandSigned && d.phSigned;
      const isBarter = Number(d.baseAmount || 0) <= 0;
      const halfTotal = Number(d.milestoneTotalWithGst || 0);
      const offlinePending = (d.payments || []).some((p) => p.status === 'OFFLINE_PROOF_SUBMITTED' || p.status === 'CASH_CONFIRMATION_PENDING');
      const cashPending = d.status === 'CASH_CONFIRMATION_PENDING' || (d.payments || []).some((p) => p.status === 'CASH_CONFIRMATION_PENDING');
      const activities = buildRecentActivities(d);

      return `
        <article class="bph-card">
          <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;flex-wrap:wrap;">
            <div>
              <h3 style="margin:0;font-size:1.06rem;font-weight:800;">${esc(d.projectTitle)}</h3>
              <div style="font-size:0.8rem;color:var(--bph-muted);margin-top:2px;">
                ${esc(d.productionHouseName)} &bull; ${esc(d.sponsorshipTier)} &bull; ${esc(String(d.dealType || 'CASH').replace(/_/g, ' '))} &bull; Release: ${esc(d.releaseWindow || 'TBD')}
              </div>
            </div>
            <span class="${statusPill(d.status)}">${cashPending ? 'Waiting for Production House Cash Confirmation' : esc(String(d.status || '').replace(/_/g, ' '))}</span>
          </div>

          <div class="bph-stepper" style="margin:12px 0;">
            ${DEAL_TRACKER_STEPS.map(([code, label], i) => {
              const cls = i < idx ? 'bph-step done' : (i === idx ? 'bph-step current' : 'bph-step');
              return `<span class="${cls}">${esc(label)}</span>`;
            }).join('')}
          </div>

          <div class="bph-grid-3" style="margin:12px 0;">
            <div class="spn-step-box">
              <div class="spn-step-num">Step 1 · Digital Agreement</div>
              <div style="font-size:0.8rem;margin:6px 0;">
                Brand: <strong>${d.brandSigned ? '✔ Signed' : 'Pending'}</strong><br>
                Studio: <strong>${d.phSigned ? '✔ Signed' : 'Pending'}</strong>
              </div>
              <button type="button" class="bph-btn ${d.brandSigned ? 'bph-btn-ghost' : ''}" data-spn-sign="${d.id}">
                ${d.brandSigned ? 'View Deal Memo' : 'Review & Sign Agreement'}
              </button>
            </div>

            <div class="spn-step-box">
              <div class="spn-step-num">Step 2 · Milestone Payment (50/50 + 18% GST)</div>
              <div style="font-size:0.8rem;margin:6px 0;">
                ${isBarter
                  ? `<strong>Barter Deal (₹0 Cash)</strong><br>Status: ${bothSigned ? 'BARTER_ACTIVE' : 'Locked until dual sign-off'}`
                  : `Total + GST: <strong>${money(d.totalAmountWithGst)}</strong><br>
                     Advance (50%): <strong>${d.advancePaid ? '✔ Paid' : (offlinePending ? 'Proof Submitted' : money(halfTotal))}</strong><br>
                     Final (50%): <strong>${d.finalPaid ? '✔ Paid' : (d.deliverableApproved ? money(halfTotal) : 'Locked')}</strong>`}
              </div>
              ${!isBarter && bothSigned && !d.advancePaid && !offlinePending
                ? `<button type="button" class="bph-btn" data-spn-pay="${d.id}" data-spn-ms="ADVANCE">Pay 50% Advance</button>`
                : (!isBarter && bothSigned && d.advancePaid && d.deliverableApproved && !d.finalPaid && !offlinePending
                    ? `<button type="button" class="bph-btn" data-spn-pay="${d.id}" data-spn-ms="FINAL">Pay Final 50% Balance</button>`
                    : `<span style="font-size:0.74rem;color:var(--bph-muted);">${!bothSigned ? '🔒 Locked until both parties sign' : (offlinePending ? '⏳ Awaiting Studio confirmation' : '')}</span>`)}
            </div>

            <div class="spn-step-box">
              <div class="spn-step-num">Step 3 · Deliverable Review</div>
              <div style="font-size:0.8rem;margin:6px 0;">
                ${(() => {
                  const raw = String(d.demoUrl || d.draftMediaUrl || '').trim();
                  if (!raw) {
                    return d.deliverableApproved ? '✔ Demo / Deliverable Approved' : 'Awaiting studio rough cut / proof upload';
                  }
                  const norm = /^(https?:\/\/|\/|blob:|data:)/i.test(raw) ? raw : 'https://' + raw;
                  const isVid = d.demoType === 'VIDEO_FILE' || /\.(mp4|mov|webm)(\?|$)/i.test(norm) || norm.startsWith('/uploads/');
                  return `${isVid
                    ? `<video src="${esc(norm)}" controls preload="metadata" style="width:100%;max-height:170px;border-radius:8px;background:#000;margin-bottom:6px;display:block;"></video>
                       <a href="${esc(norm)}" download="demo-video.mp4" target="_blank" rel="noopener noreferrer" class="bph-btn bph-btn-ghost" style="display:inline-flex;align-items:center;gap:6px;padding:5px 11px;font-size:0.75rem;text-decoration:none;margin-bottom:4px;">⬇ Download Demo</a>`
                    : `<a href="${esc(norm)}" target="_blank" rel="noopener noreferrer" class="bph-btn bph-btn-ghost" style="display:inline-flex;align-items:center;gap:6px;padding:6px 12px;font-size:0.78rem;text-decoration:none;">Watch Demo / View Proof ↗</a>`}
                    ${d.draftNotes ? `<div style="margin-top:6px;color:var(--bph-muted);">${esc(d.draftNotes)}</div>` : ''}`;
                })()}
                ${d.deliverableApproved ? `<div style="margin-top:6px;color:#15803d;font-weight:700;">✔ Demo / Deliverable Approved</div>` : ''}
                ${d.revisionFeedback && !d.deliverableApproved ? `<div style="margin-top:6px;padding:6px 8px;border-radius:6px;background:#fef2f2;color:#991b1b;font-size:0.75rem;"><strong>Changes Requested:</strong> ${esc(d.revisionFeedback)}</div>` : ''}
              </div>
              ${(d.demoUrl || d.draftMediaUrl) && !d.deliverableApproved
                ? `<div class="bph-actions" style="margin-top:6px;display:flex;gap:6px;flex-wrap:wrap;">
                     <button type="button" class="bph-btn" data-spn-approve="${d.id}">Approve Demo / Deliverable</button>
                     <button type="button" class="bph-btn bph-btn-ghost" data-spn-revise-toggle="${d.id}">Request Changes</button>
                   </div>
                   <div id="spn-revise-box-${d.id}" hidden style="margin-top:8px;display:grid;gap:6px;">
                     <textarea id="spn-revise-txt-${d.id}" class="bph-input" rows="2" placeholder="Describe the revisions needed for the Production House...">${esc(d.revisionFeedback || '')}</textarea>
                     <div style="display:flex;gap:6px;">
                       <button type="button" class="bph-btn" style="padding:5px 10px;font-size:0.75rem;" data-spn-revise-send="${d.id}">Send Feedback</button>
                       <button type="button" class="bph-btn bph-btn-ghost" style="padding:5px 10px;font-size:0.75rem;" data-spn-revise-cancel="${d.id}">Cancel</button>
                     </div>
                   </div>`
                : ''}
            </div>
          </div>

          ${(d.payments || []).length ? `
          <div style="margin-top:10px;padding-top:10px;border-top:1px solid var(--bph-border);display:flex;flex-wrap:wrap;gap:8px;align-items:center;">
            <span style="font-size:0.74rem;font-weight:800;color:var(--bph-muted);text-transform:uppercase;">Invoices &amp; Receipts:</span>
            ${d.payments.map((pay) => `
              <button type="button" class="bph-btn bph-btn-ghost" style="padding:5px 10px;font-size:0.75rem;" data-spn-inv-deal="${d.id}" data-spn-inv-id="${pay.id}">
                ⬇ ${esc(pay.milestoneType)} · ${money(pay.totalAmount)} (${esc(pay.paymentMode)} · ${pay.status === 'CASH_CONFIRMATION_PENDING' ? 'Waiting for PH Confirmation' : esc(pay.status)})
              </button>`).join('')}
          </div>` : ''}

          <div class="spn-step-box" style="margin-top:12px;background:rgba(255,255,255,0.75);">
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:8px;">
              <div class="spn-step-num" style="margin:0;">Brand Promotional Assets (Ad / Poster / Materials)</div>
              ${(d.brandAdVideoUrl || d.brandPosterUrl || d.brandPromoGuidelines)
                ? `<span class="bph-pill bph-pill-green" style="font-size:0.7rem;">✔ Sent to Studio</span>`
                : `<span class="bph-pill bph-pill-amber" style="font-size:0.7rem;">Upload Assets for Studio</span>`}
            </div>
            ${(d.brandAdVideoUrl || d.brandPosterUrl || d.brandPromoGuidelines) ? `
            <div class="bph-grid-2" style="gap:10px;margin-bottom:10px;">
              ${d.brandAdVideoUrl ? (() => {
                const raw = String(d.brandAdVideoUrl).trim();
                const norm = /^(https?:\/\/|\/|blob:|data:)/i.test(raw) ? raw : 'https://' + raw;
                const isVid = /\.(mp4|mov|webm)(\?|$)/i.test(norm) || norm.startsWith('/uploads/');
                return `<div style="padding:8px;border-radius:8px;border:1px solid var(--bph-border);background:#fff;font-size:0.76rem;">
                  <div style="font-weight:700;margin-bottom:4px;">Current Brand Ad Video</div>
                  ${isVid ? `<video src="${esc(norm)}" controls preload="metadata" style="width:100%;max-height:130px;border-radius:6px;background:#000;display:block;margin-bottom:4px;"></video>` : ''}
                  <a href="${esc(norm)}" target="_blank" rel="noopener noreferrer" style="color:var(--bph-accent);font-weight:700;word-break:break-all;">Open Brand Ad ↗</a>
                </div>`;
              })() : ''}
              ${d.brandPosterUrl ? (() => {
                const raw = String(d.brandPosterUrl).trim();
                const norm = /^(https?:\/\/|\/|blob:|data:)/i.test(raw) ? raw : 'https://' + raw;
                return `<div style="padding:8px;border-radius:8px;border:1px solid var(--bph-border);background:#fff;font-size:0.76rem;">
                  <div style="font-weight:700;margin-bottom:4px;">Current Brand Poster / Logo</div>
                  <img src="${esc(norm)}" alt="Brand Poster" onerror="this.style.display='none'" style="width:100%;max-height:130px;object-fit:contain;border-radius:6px;background:#f8fafc;display:block;margin-bottom:4px;">
                  <a href="${esc(norm)}" target="_blank" rel="noopener noreferrer" style="color:var(--bph-accent);font-weight:700;word-break:break-all;">Open Poster / Logo ↗</a>
                </div>`;
              })() : ''}
            </div>
            ${d.brandPromoGuidelines ? `<div style="margin-bottom:10px;padding:7px 10px;border-radius:8px;background:#f8fafc;border:1px solid var(--bph-border);font-size:0.78rem;"><strong>Promotional Guidelines / Material Dispatch Note:</strong> ${esc(d.brandPromoGuidelines)}</div>` : ''}` : ''}

            <form class="spn-brand-assets-form" data-deal-id="${d.id}" style="display:grid;gap:8px;">
              <div class="bph-grid-2" style="gap:10px;">
                <div class="bph-field" style="margin:0;">
                  <label style="font-size:0.74rem;font-weight:700;">Brand Ad Video (MP4/URL)</label>
                  <input type="text" name="brandAdVideoUrl" class="bph-input" value="${esc(d.brandAdVideoUrl || '')}" placeholder="https://... (Ad video URL)">
                  <input type="file" name="brandAdVideoFile" class="bph-input spn-asset-vid-file" accept="video/mp4,video/webm,video/quicktime" style="margin-top:4px;font-size:0.74rem;">
                </div>
                <div class="bph-field" style="margin:0;">
                  <label style="font-size:0.74rem;font-weight:700;">Brand Poster / Logo Image (PNG/JPG/URL)</label>
                  <input type="text" name="brandPosterUrl" class="bph-input" value="${esc(d.brandPosterUrl || '')}" placeholder="https://... (Poster or logo URL)">
                  <input type="file" name="brandPosterFile" class="bph-input spn-asset-img-file" accept="image/png,image/jpeg,image/webp,image/*" style="margin-top:4px;font-size:0.74rem;">
                </div>
              </div>
              <div class="bph-field" style="margin:0;">
                <label style="font-size:0.74rem;font-weight:700;">Promotional Guidelines / Material Dispatch Note</label>
                <textarea name="brandPromoGuidelines" class="bph-textarea" rows="2" placeholder="Logo placement rules, tagline, hashtags, courier/material dispatch details...">${esc(d.brandPromoGuidelines || '')}</textarea>
              </div>
              <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap;">
                <button type="submit" class="bph-btn" style="padding:6px 14px;font-size:0.78rem;">Save &amp; Send Assets to Production House</button>
                <span class="spn-assets-status" style="font-size:0.74rem;color:var(--bph-muted);"></span>
              </div>
            </form>
          </div>

          <div class="spn-activity-log">
            <div class="spn-activity-log-title">
              <span>Recent Activities</span>
              <span>${activities.length} event${activities.length === 1 ? '' : 's'}</span>
            </div>
            <ul class="spn-activity-list">
              ${activities.map((ev) => `
                <li class="spn-activity-item is-${ev.type}">
                  <div class="spn-activity-text">
                    <strong>${esc(ev.title)}:</strong> ${esc(ev.detail)}
                  </div>
                  <span class="spn-activity-time">${esc(fmtActivityDate(ev.time))}</span>
                </li>`).join('')}
            </ul>
          </div>
        </article>`;
    }).join('') + renderTransactionHistory();
  }

  function renderTransactionHistory() {
    const txns = state.transactions || [];
    return `
      <div class="bph-card" style="margin-top:16px;">
        <h3 style="margin:0 0 10px;font-size:1rem;">Payment &amp; Transaction History (${txns.length})</h3>
        ${txns.length ? `<div style="overflow-x:auto;">
          <table style="width:100%;border-collapse:collapse;font-size:0.8rem;">
            <thead>
              <tr style="text-align:left;border-bottom:1px solid var(--bph-border);color:var(--bph-muted);">
                <th style="padding:8px;">Invoice / Ref #</th>
                <th style="padding:8px;">Project &amp; Production House</th>
                <th style="padding:8px;">Milestone</th>
                <th style="padding:8px;">Mode</th>
                <th style="padding:8px;">Base + GST</th>
                <th style="padding:8px;">Total Paid</th>
                <th style="padding:8px;">Date</th>
                <th style="padding:8px;">Status</th>
                <th style="padding:8px;">Action</th>
              </tr>
            </thead>
            <tbody>
              ${txns.map((t) => `
                <tr style="border-bottom:1px solid var(--bph-border);">
                  <td style="padding:8px;"><strong>${esc(t.invoiceNumber || t.transactionId)}</strong><br><code style="font-size:0.72rem;color:var(--bph-muted);">${esc(t.referenceNumber || '—')}</code></td>
                  <td style="padding:8px;"><strong>${esc(t.projectTitle)}</strong><br><span style="color:var(--bph-muted);font-size:0.74rem;">${esc(t.counterpartyName || t.productionHouseName || '')}</span></td>
                  <td style="padding:8px;">${esc(t.milestoneType)}</td>
                  <td style="padding:8px;">${esc(t.paymentMode)}</td>
                  <td style="padding:8px;">${money(t.baseAmount)} + ${money(t.gstAmount)}</td>
                  <td style="padding:8px;"><strong>${money(t.totalAmount)}</strong></td>
                  <td style="padding:8px;">${esc(String(t.confirmedAt || '').slice(0, 10))}</td>
                  <td style="padding:8px;"><span class="bph-pill bph-pill-green">${t.mutualCashConfirmed ? 'Mutual Cash Confirmed' : esc(t.status || 'CONFIRMED')}</span></td>
                  <td style="padding:8px;"><button type="button" class="bph-btn bph-btn-ghost" style="padding:4px 9px;font-size:0.72rem;" data-spn-txn-inv="${esc(t.invoiceNumber || '')}" data-spn-txn-deal="${t.dealId}">View GST Invoice</button></td>
                </tr>`).join('')}
            </tbody>
          </table>
        </div>` : '<div style="padding:16px;text-align:center;color:var(--bph-muted);font-size:0.84rem;">No confirmed sponsorship payments yet.</div>'}
      </div>`;
  }

  // ==================== MODALS ====================

  function openSponsorProjectModal(p) {
    const tiers = Array.isArray(p.availableTiers) && p.availableTiers.length ? p.availableTiers : ['Title Sponsor', 'In-Scene Placement', 'Barter'];
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <h3 style="margin:0;">Sponsor Project — ${esc(p.projectTitle)}</h3>
        <button type="button" class="bph-btn bph-btn-ghost" data-spn-close>Close</button>
      </div>
      <form id="spn-req-form">
        <div class="bph-grid-2">
          <div class="bph-field">
            <label>Sponsorship Tier *</label>
            <select name="sponsorshipTier" class="bph-select" required>
              ${tiers.map((t) => `<option value="${esc(t)}">${esc(t)}</option>`).join('')}
            </select>
          </div>
          <div class="bph-field">
            <label>Deal Type *</label>
            <select name="dealType" class="bph-select" required>
              <option value="CASH">Cash</option>
              <option value="BARTER">Product Barter</option>
              <option value="CASH_AND_BARTER">Cash + Barter</option>
            </select>
          </div>
        </div>
        <div class="bph-field">
          <label>Proposed Budget (₹)</label>
          <input name="proposedBudget" type="number" class="bph-input" value="${esc(p.minBudget || '')}" placeholder="e.g. 250000">
        </div>
        <div class="bph-field">
          <label>Product Details *</label>
          <input name="productDetails" class="bph-input" required placeholder="e.g. Flagship Smartwatch Pro X (launching Q4)">
        </div>
        <div class="bph-field">
          <label>Integration Notes</label>
          <textarea name="integrationNotes" class="bph-textarea" placeholder="Preferred scenes, hero usage, logo visibility, exclusivity..."></textarea>
        </div>
        <div style="margin:10px 0;padding:10px 12px;border-radius:10px;border:1px dashed var(--bph-border);background:rgba(190,18,60,0.03);display:grid;gap:8px;">
          <div style="font-size:0.78rem;font-weight:800;color:var(--bph-accent);">Brand Promotional Assets (Ad / Poster / Materials)</div>
          <div class="bph-grid-2" style="gap:8px;">
            <div class="bph-field" style="margin:0;">
              <label style="font-size:0.74rem;">Brand Ad Video (MP4/URL)</label>
              <input name="brandAdVideoUrl" class="bph-input" placeholder="https://... (optional)">
              <input id="spn-req-ad-vid-file" type="file" class="bph-input" accept="video/mp4,video/webm,video/quicktime" style="margin-top:4px;font-size:0.74rem;">
            </div>
            <div class="bph-field" style="margin:0;">
              <label style="font-size:0.74rem;">Brand Poster / Logo (PNG/JPG/URL)</label>
              <input name="brandPosterUrl" class="bph-input" placeholder="https://... (optional)">
              <input id="spn-req-poster-file" type="file" class="bph-input" accept="image/png,image/jpeg,image/webp,image/*" style="margin-top:4px;font-size:0.74rem;">
            </div>
          </div>
          <div class="bph-field" style="margin:0;">
            <label style="font-size:0.74rem;">Promotional Guidelines / Material Dispatch Note</label>
            <textarea name="brandPromoGuidelines" class="bph-textarea" rows="2" placeholder="Logo guidelines, tagline, product dispatch instructions..."></textarea>
          </div>
        </div>
        <div class="bph-actions">
          <button type="submit" class="bph-btn">Send Sponsorship Request</button>
          <button type="button" class="bph-btn bph-btn-ghost" data-spn-close>Cancel</button>
        </div>
      </form>
    `);
    document.getElementById('spn-req-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      const submitBtn = e.target.querySelector('button[type="submit"]');
      try {
        if (submitBtn) { submitBtn.disabled = true; submitBtn.textContent = 'Sending...'; }
        let brandAdVideoUrl = String(fd.get('brandAdVideoUrl') || '').trim();
        let brandPosterUrl = String(fd.get('brandPosterUrl') || '').trim();
        const vidFile = document.getElementById('spn-req-ad-vid-file')?.files?.[0];
        const imgFile = document.getElementById('spn-req-poster-file')?.files?.[0];
        if (vidFile) brandAdVideoUrl = await uploadReceiptFile(vidFile);
        if (imgFile) brandPosterUrl = await uploadReceiptFile(imgFile);
        await api('/sponsorship-requests', {
          method: 'POST',
          body: JSON.stringify({
            projectId: p.id,
            sponsorshipTier: fd.get('sponsorshipTier'),
            dealType: fd.get('dealType'),
            proposedBudget: fd.get('proposedBudget') || 0,
            productDetails: fd.get('productDetails'),
            integrationNotes: fd.get('integrationNotes'),
            brandAdVideoUrl,
            brandPosterUrl,
            brandPromoGuidelines: String(fd.get('brandPromoGuidelines') || '').trim()
          })
        });
        try { localStorage.setItem('ew_sponsorship_sync', JSON.stringify({ action: 'BRAND_ASSETS_SENT', at: Date.now() })); } catch (_) {}
        toast('Sponsorship request & brand assets sent to Production House!');
        closeModal();
        state.tab = 'deals';
        await loadAll();
      } catch (err) {
        toast(err.message);
        if (submitBtn) { submitBtn.disabled = false; submitBtn.textContent = 'Send Sponsorship Request'; }
      }
    });
  }

  function openPostBriefModal() {
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <h3 style="margin:0;">+ Post Sponsorship Requirement</h3>
        <button type="button" class="bph-btn bph-btn-ghost" data-spn-close>Close</button>
      </div>
      <form id="spn-brief-form">
        <div class="bph-grid-2">
          <div class="bph-field"><label>Campaign / Brief Title *</label><input name="title" class="bph-input" required placeholder="e.g. Festive Launch Film Integration"></div>
          <div class="bph-field"><label>Product Name *</label><input name="productName" class="bph-input" required placeholder="e.g. NovaPhone 12"></div>
        </div>
        <div class="bph-field">
          <label>Target Content Formats (Multi-select)</label>
          <div class="bph-chips">
            ${FORMATS.map((f) => `<label class="bph-chip bph-chip-toggle"><input type="checkbox" name="targetFormats" value="${esc(f)}" checked> ${esc(f)}</label>`).join('')}
          </div>
        </div>
        <div class="bph-grid-2">
          <div class="bph-field">
            <label>Desired Integration Type</label>
            <select name="integrationType" class="bph-select">
              ${INTEGRATION_TYPES.map((t) => `<option value="${esc(t)}">${esc(t)}</option>`).join('')}
            </select>
          </div>
          <div class="bph-field">
            <label>Deal Type</label>
            <select name="dealType" class="bph-select">
              <option value="CASH">Cash</option>
              <option value="BARTER">Barter</option>
              <option value="CASH_AND_BARTER">Cash + Barter</option>
            </select>
          </div>
        </div>
        <div class="bph-grid-2">
          <div class="bph-field"><label>Target Audience</label><input name="targetAudience" class="bph-input" placeholder="e.g. Gen-Z &amp; Tech Enthusiasts (18–32)"></div>
          <div class="bph-field"><label>Languages</label><input name="targetLanguages" class="bph-input" placeholder="e.g. Hindi, English, Kannada"></div>
        </div>
        <div class="bph-grid-2">
          <div class="bph-field"><label>Release Window (From)</label><input name="releaseFrom" type="date" class="bph-input"></div>
          <div class="bph-field"><label>Release Window (To)</label><input name="releaseTo" type="date" class="bph-input"></div>
        </div>
        <div class="bph-grid-2">
          <div class="bph-field"><label>Budget Min (₹)</label><input name="budgetMin" type="number" class="bph-input" placeholder="e.g. 100000"></div>
          <div class="bph-field"><label>Budget Max (₹)</label><input name="budgetMax" type="number" class="bph-input" placeholder="e.g. 500000"></div>
        </div>
        <div class="bph-field"><label>Brief Description</label><textarea name="description" class="bph-textarea" placeholder="Describe brand goals, integration guidelines, exclusivity expectations..."></textarea></div>
        <div class="bph-field">
          <label style="display:flex;align-items:center;gap:8px;cursor:pointer;">
            <input type="checkbox" name="productShippingRequired" value="true"> Product Shipping Required (Yes/No)
          </label>
        </div>
        <div class="bph-actions">
          <button type="submit" class="bph-btn">Publish Requirement</button>
          <button type="button" class="bph-btn bph-btn-ghost" data-spn-close>Cancel</button>
        </div>
      </form>
    `);
    document.getElementById('spn-brief-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      try {
        await api('/sponsorship-briefs', {
          method: 'POST',
          body: JSON.stringify({
            title: fd.get('title'),
            productName: fd.get('productName'),
            targetFormats: fd.getAll('targetFormats'),
            integrationType: fd.get('integrationType'),
            dealType: fd.get('dealType'),
            targetAudience: fd.get('targetAudience'),
            targetLanguages: fd.get('targetLanguages'),
            releaseFrom: fd.get('releaseFrom') || null,
            releaseTo: fd.get('releaseTo') || null,
            budgetMin: fd.get('budgetMin') || 0,
            budgetMax: fd.get('budgetMax') || 0,
            description: fd.get('description'),
            productShippingRequired: fd.get('productShippingRequired') === 'true'
          })
        });
        toast('Sponsorship brief published!');
        closeModal();
        state.tab = 'briefs';
        await loadAll();
      } catch (err) { toast(err.message); }
    });
  }

  function openViewPitchesModal(brief) {
    const pitches = brief.pitches || [];
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <h3 style="margin:0;">Incoming Pitches — ${esc(brief.title)}</h3>
        <button type="button" class="bph-btn bph-btn-ghost" data-spn-close>Close</button>
      </div>
      ${pitches.length ? pitches.map((p) => `
        <div class="bph-card" style="margin-bottom:10px;">
          <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;">
            <div>
              <strong>${esc(p.projectTitle)}</strong>
              <div style="font-size:0.78rem;color:var(--bph-muted);">${esc(p.productionHouseName)} &bull; ${esc(p.sponsorshipTier)} &bull; Screen time: ${esc(p.screenTime || 'TBD')}</div>
            </div>
            <span class="${statusPill(p.status)}">${esc(p.status)}</span>
          </div>
          <p style="font-size:0.84rem;margin:8px 0;">${esc(p.integrationIdea || '—')}</p>
          <div style="font-size:0.78rem;color:var(--bph-muted);">
            OTT / Release Plan: <strong>${esc(p.releasePlan || 'TBD')}</strong>
            ${p.pitchDeckUrl ? ` · <a href="${esc(p.pitchDeckUrl)}" target="_blank" rel="noopener" style="color:var(--bph-accent);font-weight:700;">View Pitch Deck ↗</a>` : ''}
          </div>
          <div style="display:flex;justify-content:space-between;align-items:center;margin-top:10px;">
            <strong style="font-size:0.98rem;">Quoted: ${money(p.quotedPrice)}</strong>
            ${p.status === 'PENDING' ? `
              <div class="bph-actions" style="margin:0;">
                <button type="button" class="bph-btn" data-spn-accept-pitch="${p.id}">Accept Pitch</button>
                <button type="button" class="bph-btn bph-btn-danger" data-spn-decline-pitch="${p.id}">Decline</button>
              </div>` : ''}
          </div>
        </div>`).join('') : '<div style="padding:24px;text-align:center;color:var(--bph-muted);">No studio pitches received for this brief yet.</div>'}
    `);
    document.querySelectorAll('[data-spn-accept-pitch]').forEach((b) => b.addEventListener('click', async () => {
      try {
        await api(`/pitches/${b.dataset.spnAcceptPitch}/accept`, { method: 'PATCH' });
        toast('Pitch accepted! Deal moved to Active Deals & Payments.');
        closeModal();
        state.tab = 'deals';
        await loadAll();
      } catch (err) { toast(err.message); }
    }));
    document.querySelectorAll('[data-spn-decline-pitch]').forEach((b) => b.addEventListener('click', async () => {
      try {
        await api(`/pitches/${b.dataset.spnDeclinePitch}/decline`, { method: 'PATCH' });
        toast('Pitch declined.');
        closeModal();
        await loadAll();
      } catch (err) { toast(err.message); }
    }));
  }

  function openSignDealModal(deal) {
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <h3 style="margin:0;">Digital Agreement — ${esc(deal.projectTitle)}</h3>
        <button type="button" class="bph-btn bph-btn-ghost" data-spn-close>Close</button>
      </div>
      <div class="bph-agr-section">
        <h5>Standard Sponsorship Deal Memo</h5>
        <p style="white-space:pre-line;font-size:0.84rem;margin:0;">${esc(deal.dealMemoText)}</p>
      </div>
      <div class="bph-grid-2" style="margin-top:12px;">
        <div class="bph-agr-section"><h5>Brand</h5><p>${deal.brandSigned ? '✔ Signed by ' + esc(deal.brandSignedBy) : 'Pending your signature'}</p></div>
        <div class="bph-agr-section"><h5>Production House</h5><p>${(deal.phSigned || deal.draftMediaUrl) ? '✓ Signed by ' + esc(deal.phSignedBy || deal.productionHouseName || 'Production House') : 'Pending studio signature'}</p></div>
      </div>
      ${!deal.brandSigned ? `
      <form id="spn-sign-form" style="margin-top:12px;">
        <div class="bph-field"><label>Typed Full Legal Name (E-Signature) *</label><input name="signatureName" class="bph-input" required placeholder="Enter authorized signatory name"></div>
        <div class="bph-actions">
          <button type="submit" class="bph-btn">Review &amp; Sign Agreement</button>
        </div>
      </form>` : ''}
    `);
    document.getElementById('spn-sign-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      try {
        await api(`/deals/${deal.id}/sign`, { method: 'POST', body: JSON.stringify({ signatureName: fd.get('signatureName') }) });
        toast('Agreement signed! Payments unlock once both parties have signed.');
        closeModal();
        await loadAll();
      } catch (err) { toast(err.message); }
    });
  }

  function openPaymentModal(deal, milestoneType) {
    const baseAmt = Number(deal.milestoneBaseAmount || 0);
    const gstAmt = Number(deal.milestoneGstAmount || 0);
    const totalAmt = Number(deal.milestoneTotalWithGst || 0);
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <h3 style="margin:0;">${esc(milestoneType)} Milestone Payment — ${esc(deal.projectTitle)}</h3>
        <button type="button" class="bph-btn bph-btn-ghost" data-spn-close>Close</button>
      </div>
      <div class="bph-agr-section" style="margin-bottom:12px;">
        <div>50% Milestone Base: <strong>${money(baseAmt)}</strong></div>
        <div>GST (18%): <strong>${money(gstAmt)}</strong></div>
        <div style="font-size:1.05rem;font-weight:800;color:var(--bph-accent);margin-top:4px;">Total Payable: ${money(totalAmt)}</div>
      </div>
      <div class="bph-subtabs" style="margin-bottom:12px;">
        <button type="button" class="bph-tab active" data-spn-paymode="online">Online Payment (Razorpay)</button>
        <button type="button" class="bph-tab" data-spn-paymode="offline">Offline Payment (NEFT / RTGS / Cheque)</button>
      </div>
      <div id="spn-pay-online">
        <p style="font-size:0.84rem;color:var(--bph-muted);">Instant checkout with auto-calculated 18% GST and immediate GST invoice generation.</p>
        <button type="button" class="bph-btn" id="spn-rzp-btn">Pay ${money(totalAmt)} Online Now</button>
      </div>
      <form id="spn-pay-offline" hidden>
        <div class="bph-field">
          <label>Offline Method *</label>
          <select name="offlineMethod" id="spn-offline-method" class="bph-select" required>
            <option value="NEFT_RTGS" selected>NEFT / RTGS / IMPS</option>
            <option value="UPI">UPI Transfer</option>
            <option value="CHEQUE">Cheque</option>
            <option value="CASH">Cash</option>
          </select>
        </div>
        <div id="spn-escrow-box" class="bph-agr-section" style="margin-bottom:10px;font-size:0.8rem;">
          <strong>Entertainment World™ Escrow Bank Instructions:</strong><br>
          Account: Entertainment World Escrow Pvt Ltd &bull; A/C: 50200099118822 &bull; IFSC: HDFC0000240 (NEFT / RTGS / IMPS / Cheque)
        </div>
        <div id="spn-cash-269st-note" hidden style="margin-bottom:10px;padding:9px 11px;border-radius:10px;background:rgba(245,158,11,0.14);border:1px solid rgba(245,158,11,0.45);color:#92400e;font-size:0.78rem;font-weight:600;">
          Note: Under Indian Income Tax rules (Section 269ST), cash transactions of ₹2,00,000 or more are restricted for B2B settlements.
        </div>
        <div class="bph-grid-2">
          <div class="bph-field"><label id="spn-ref-label">Transaction Reference / UTR Number *</label><input name="transactionRef" id="spn-ref-input" class="bph-input" required placeholder="e.g., HDFCR52026122412345678"></div>
          <div class="bph-field"><label>Payment Date *</label><input name="paymentDate" type="date" class="bph-input" required value="${new Date().toISOString().slice(0, 10)}"></div>
        </div>
        <div class="bph-grid-2">
          <div class="bph-field"><label>Amount Paid (₹) *</label><input name="amountPaid" type="number" class="bph-input" required value="${Math.round(totalAmt)}"></div>
          <div class="bph-field"><label id="spn-receipt-label">Upload Receipt (optional)</label><input id="spn-receipt-file" type="file" class="bph-input" accept="image/*,.pdf"></div>
        </div>
        <div id="spn-cash-confirm-wrap" hidden class="bph-field" style="margin-top:6px;">
          <label style="display:flex;align-items:flex-start;gap:8px;cursor:pointer;color:var(--bph-text);font-size:0.8rem;">
            <input type="checkbox" id="spn-cash-handover-chk" style="margin-top:2px;accent-color:var(--bph-accent);">
            <span>I confirm that the above cash amount has been handed over to the Production House.</span>
          </label>
        </div>
        <div class="bph-actions"><button type="submit" id="spn-offline-submit-btn" class="bph-btn">Submit Offline Proof</button></div>
      </form>
    `);

    document.querySelectorAll('[data-spn-paymode]').forEach((btn) => btn.addEventListener('click', () => {
      document.querySelectorAll('[data-spn-paymode]').forEach((x) => x.classList.toggle('active', x === btn));
      const mode = btn.dataset.spnPaymode;
      document.getElementById('spn-pay-online').hidden = mode !== 'online';
      document.getElementById('spn-pay-offline').hidden = mode !== 'offline';
    }));

    document.getElementById('spn-rzp-btn')?.addEventListener('click', async () => {
      const completeOnline = async (ref) => {
        await api(`/deals/${deal.id}/payments/online`, {
          method: 'POST',
          body: JSON.stringify({ milestoneType, paymentRef: ref })
        });
        toast(`Online payment verified (${ref})! GST Invoice generated.`);
        closeModal();
        await loadAll();
        window.ewBrandBilling?.load?.();
      };
      if (window.EWRazorpay && typeof window.EWRazorpay.checkout === 'function') {
        try {
          await window.EWRazorpay.checkout({
            amount: Math.max(1, Math.round(totalAmt)),
            currency: 'INR',
            moduleType: 'BPH_SPONSORSHIP',
            referenceId: Number(deal.id),
            description: `${milestoneType} Sponsorship Milestone — ${deal.projectTitle}`,
            onSuccess: async (res) => completeOnline(res?.paymentId || res?.razorpayPaymentId || ('RZP-SPN-' + Date.now()))
          });
        } catch (err) {
          if (!err?.cancelled) toast(err?.message || 'Online payment failed.');
        }
      } else {
        try { await completeOnline('RZP-SPN-' + Date.now()); } catch (err) { toast(err.message); }
      }
    });

    const methodSel = document.getElementById('spn-offline-method');
    const escrowBox = document.getElementById('spn-escrow-box');
    const refLabel = document.getElementById('spn-ref-label');
    const refInput = document.getElementById('spn-ref-input');
    const receiptLabel = document.getElementById('spn-receipt-label');
    const receiptInp = document.getElementById('spn-receipt-file');
    const cashNote = document.getElementById('spn-cash-269st-note');
    const syncOfflineMethodUI = () => {
      const m = methodSel?.value || 'NEFT_RTGS';
      if (escrowBox) escrowBox.hidden = (m === 'CASH');
      if (cashNote) cashNote.hidden = !(m === 'CASH' && totalAmt >= 200000);
      if (m === 'NEFT_RTGS') {
        if (refLabel) refLabel.textContent = 'Transaction Reference / UTR Number *';
        if (refInput) refInput.placeholder = 'e.g., HDFCR52026122412345678';
      } else if (m === 'UPI') {
        if (refLabel) refLabel.textContent = 'UPI Reference ID / RRN *';
        if (refInput) refInput.placeholder = 'e.g., 12-digit UPI Ref No.';
      } else if (m === 'CHEQUE') {
        if (refLabel) refLabel.textContent = 'Cheque Number *';
        if (refInput) refInput.placeholder = 'e.g., 6-digit Cheque Number';
      } else if (m === 'CASH') {
        if (refLabel) refLabel.textContent = 'Cash Receipt / Voucher Number (Optional)';
        if (refInput) { refInput.placeholder = 'Auto-generated if left blank (e.g., CASH-2026-001)'; refInput.required = false; }
      }
      if (m !== 'CASH' && refInput) refInput.required = true;
      if (receiptLabel) receiptLabel.textContent = (m === 'CASH') ? 'Upload Signed Cash Voucher / Receipt (Optional)' : 'Upload Receipt (optional)';
      if (receiptInp) receiptInp.required = false;
      const cashWrap = document.getElementById('spn-cash-confirm-wrap');
      const cashChk = document.getElementById('spn-cash-handover-chk');
      const subBtn = document.getElementById('spn-offline-submit-btn');
      if (cashWrap) cashWrap.hidden = (m !== 'CASH');
      if (cashChk) cashChk.required = (m === 'CASH');
      if (subBtn) subBtn.textContent = (m === 'CASH') ? 'Confirm Cash Paid' : 'Submit Offline Proof';
    };
    methodSel?.addEventListener('change', syncOfflineMethodUI);
    syncOfflineMethodUI();

    document.getElementById('spn-pay-offline')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      const offlineMethod = fd.get('offlineMethod') || 'NEFT_RTGS';
      let receiptUrl = '';
      const fileInp = document.getElementById('spn-receipt-file');
      if (offlineMethod === 'CASH' && !document.getElementById('spn-cash-handover-chk')?.checked) {
        toast('Please check the cash handover confirmation box first.');
        return;
      }
      if (fileInp?.files?.[0]) {
        try { receiptUrl = await uploadReceiptFile(fileInp.files[0]); } catch (err) { toast(err.message); return; }
      }
      try {
        const refVal = fd.get('transactionRef');
        await api(`/deals/${deal.id}/payments/offline`, {
          method: 'POST',
          body: JSON.stringify({
            milestoneType,
            offlineMethod,
            transactionRef: refVal,
            referenceNumber: refVal,
            paymentDate: fd.get('paymentDate'),
            amountPaid: fd.get('amountPaid'),
            receiptUrl
          })
        });
        toast('Offline payment proof submitted! Awaiting Production House confirmation.');
        closeModal();
        await loadAll();
      } catch (err) { toast(err.message); }
    });
  }

  // ==================== INLINE CREATION FORM PANEL ====================

  function renderInlineCreateForm() {
    const oppOptions = state.opportunities.map((p) => {
      const label = `${p.projectTitle || 'Untitled Project'} — ${p.productionHouseName || 'Studio'} (${money(p.minBudget || p.sponsorshipTargetBudget || 0)})`;
      return `<option value="${p.id}" data-budget="${esc(p.minBudget || p.sponsorshipTargetBudget || '')}">${esc(label)}</option>`;
    }).join('');
    const defaultBudget = Number(state.opportunities[0]?.minBudget || state.opportunities[0]?.sponsorshipTargetBudget || 100000);
    const defaultGst = Math.round(defaultBudget * 0.18);
    const defaultTotal = defaultBudget + defaultGst;
    const defaultHalf = Math.round(defaultTotal / 2);

    return `
      <div id="spn-inline-create-panel" class="spn-inline-form-panel" ${state.createOpen ? '' : 'hidden'}>
        <div class="spn-inline-form-head">
          <div>
            <h3>${state.createMode === 'brief' ? 'Post Sponsorship Requirement Brief' : 'Create New Production Sponsorship'}</h3>
          </div>
          <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap;">
            <div class="spn-form-mode-tabs" role="tablist">
              <button type="button" class="spn-form-mode-tab ${state.createMode === 'sponsorship' ? 'active' : ''}" data-spn-form-mode="sponsorship">Direct Sponsorship Deal</button>
              <button type="button" class="spn-form-mode-tab ${state.createMode === 'brief' ? 'active' : ''}" data-spn-form-mode="brief">Post Brief for Pitches</button>
            </div>
            <button type="button" class="bph-btn bph-btn-ghost" style="padding:5px 10px;font-size:0.76rem;" data-spn-inline-cancel>✕ Close</button>
          </div>
        </div>

        ${state.createMode === 'sponsorship' ? `
          <form id="spn-inline-deal-form">
            <div class="bph-grid-2">
              <div class="bph-field">
                <label>Project / Studio *</label>
                <select name="projectId" id="spn-inline-proj" class="bph-select" required>
                  ${oppOptions || '<option value="">No open studio projects available</option>'}
                </select>
              </div>
              <div class="bph-field">
                <label>Sponsorship Tier *</label>
                <select name="sponsorshipTier" class="bph-select" required>
                  <option value="Title Sponsor">Title Sponsor</option>
                  <option value="Co-Presenter">Co-Presenter</option>
                  <option value="In-Scene Placement" selected>In-Scene Placement</option>
                  <option value="Barter">Barter</option>
                </select>
              </div>
            </div>
            <div class="bph-grid-3">
              <div class="bph-field">
                <label>Deal Type *</label>
                <select name="dealType" id="spn-inline-deal-type" class="bph-select" required>
                  <option value="CASH">Cash</option>
                  <option value="BARTER">Product Barter</option>
                  <option value="CASH_AND_BARTER">Cash + Barter</option>
                </select>
              </div>
              <div class="bph-field">
                <label>Proposed Budget (₹) *</label>
                <input name="proposedBudget" id="spn-inline-budget" type="number" min="0" step="1" class="bph-input" value="${defaultBudget}" placeholder="e.g. 250000">
              </div>
              <div class="bph-field">
                <label>Product / Brand Highlight *</label>
                <input name="productDetails" class="bph-input" required placeholder="e.g. Flagship Smartwatch Pro X">
              </div>
            </div>

            <div id="spn-inline-gst-box" class="spn-gst-box">
              <div class="spn-gst-item"><span>Base Budget</span><strong id="spn-gst-base">${money(defaultBudget)}</strong></div>
              <div class="spn-gst-item"><span>GST @ 18%</span><strong id="spn-gst-tax">${money(defaultGst)}</strong></div>
              <div class="spn-gst-item is-total"><span>Total Payable (incl. GST)</span><strong id="spn-gst-total">${money(defaultTotal)}</strong></div>
              <div class="spn-gst-item"><span>50% Advance / Final</span><strong id="spn-gst-half">${money(defaultHalf)}</strong></div>
            </div>

            <div class="spn-upload-group">
              <div class="spn-upload-group-title">Brand Promotional Assets (Optional)</div>
              <div class="bph-grid-2" style="gap:10px;">
                <div class="bph-field" style="margin:0;">
                  <label>Brand Ad Video (MP4 / URL)</label>
                  <input name="brandAdVideoUrl" class="bph-input" placeholder="https://... (Ad video URL)">
                  <input id="spn-inline-vid-file" type="file" class="bph-input" accept="video/mp4,video/webm,video/quicktime" style="margin-top:4px;font-size:0.74rem;">
                </div>
                <div class="bph-field" style="margin:0;">
                  <label>Brand Poster / Logo (PNG / JPG / URL)</label>
                  <input name="brandPosterUrl" class="bph-input" placeholder="https://... (Poster or logo URL)">
                  <input id="spn-inline-img-file" type="file" class="bph-input" accept="image/png,image/jpeg,image/webp,image/*" style="margin-top:4px;font-size:0.74rem;">
                </div>
              </div>
            </div>

            <div class="bph-grid-2">
              <div class="bph-field">
                <label>Deal Memo / Integration Terms</label>
                <textarea name="integrationNotes" class="bph-textarea" rows="2" placeholder="Scene placement terms, screen time, exclusivity, release commitments..."></textarea>
              </div>
              <div class="bph-field">
                <label>Promotional Guidelines / Dispatch Note</label>
                <textarea name="brandPromoGuidelines" class="bph-textarea" rows="2" placeholder="Logo rules, tagline, hashtags, product shipping details..."></textarea>
              </div>
            </div>

            <div class="bph-actions" style="margin-top:6px;">
              <button type="submit" class="bph-btn-crimson" ${state.opportunities.length ? '' : 'disabled'}>Submit Sponsorship Request</button>
              <button type="button" class="bph-btn bph-btn-ghost" data-spn-inline-cancel>Cancel</button>
            </div>
          </form>
        ` : `
          <form id="spn-inline-brief-form">
            <div class="bph-grid-2">
              <div class="bph-field"><label>Campaign / Brief Title *</label><input name="title" class="bph-input" required placeholder="e.g. Festive Launch Film Integration"></div>
              <div class="bph-field"><label>Product Name *</label><input name="productName" class="bph-input" required placeholder="e.g. NovaPhone 12"></div>
            </div>
            <div class="bph-field">
              <label>Target Content Formats (Multi-select)</label>
              <div class="bph-chips">
                ${FORMATS.map((f) => `<label class="bph-chip bph-chip-toggle"><input type="checkbox" name="targetFormats" value="${esc(f)}" checked> ${esc(f)}</label>`).join('')}
              </div>
            </div>
            <div class="bph-grid-3">
              <div class="bph-field">
                <label>Desired Integration Type</label>
                <select name="integrationType" class="bph-select">
                  ${INTEGRATION_TYPES.map((t) => `<option value="${esc(t)}">${esc(t)}</option>`).join('')}
                </select>
              </div>
              <div class="bph-field">
                <label>Budget Min (₹)</label>
                <input name="budgetMin" type="number" class="bph-input" placeholder="e.g. 100000">
              </div>
              <div class="bph-field">
                <label>Budget Max (₹)</label>
                <input name="budgetMax" type="number" class="bph-input" placeholder="e.g. 500000">
              </div>
            </div>
            <div class="bph-field"><label>Brief Description &amp; Deal Memo Terms</label><textarea name="description" class="bph-textarea" rows="2" placeholder="Describe brand goals, integration guidelines, exclusivity expectations..."></textarea></div>
            <div class="bph-actions" style="margin-top:6px;">
              <button type="submit" class="bph-btn-crimson">Publish Requirement Brief</button>
              <button type="button" class="bph-btn bph-btn-ghost" data-spn-inline-cancel>Cancel</button>
            </div>
          </form>
        `}
      </div>
    `;
  }

  // ==================== RENDER ====================

  function render() {
    const root = document.getElementById('bph-brand-root');
    if (!root) return;
    const totalPitches = state.briefs.reduce((acc, b) => acc + Number(b.pitchCount || 0), 0);
    const activeCount = state.deals.length;

    root.innerHTML = `
      <div class="bph-section-header-card">
        <div class="bph-section-header-top">
          <div class="bph-section-header-left">
            <div class="bph-section-title-row">
              <h2>Production Sponsorships</h2>
              <span class="bph-section-count-badge">${activeCount}</span>
            </div>
            <p class="bph-section-subtitle">Create new sponsorships, launch ad campaigns, and manage active studio deals</p>
          </div>
        </div>
        <div class="bph-subtabs bph-header-subtabs">
          <button type="button" class="bph-tab ${state.tab === 'deals' ? 'active' : ''}" data-spn-tab="deals">
            Active Deals &amp; Payments ${state.deals.length ? `<span class="bph-badge">${state.deals.length}</span>` : ''}
          </button>
          <button type="button" class="bph-tab ${state.tab === 'explore' ? 'active' : ''}" data-spn-tab="explore">
            Explore Studio Projects ${state.opportunities.length ? `<span class="bph-badge">${state.opportunities.length}</span>` : ''}
          </button>
          <button type="button" class="bph-tab ${state.tab === 'briefs' ? 'active' : ''}" data-spn-tab="briefs">
            My Sponsorship Briefs ${totalPitches ? `<span class="bph-badge">${totalPitches}</span>` : ''}
          </button>
          <button type="button" class="bph-tab ${state.tab === 'prm-agreements' ? 'active' : ''}" data-spn-tab="prm-agreements">
            Promotion Agreements <span class="bph-badge">${state.prmAgreements.length}</span>
          </button>
        </div>
      </div>

      ${renderInlineCreateForm()}

      ${state.tab === 'explore' ? renderExploreTab() : (state.tab === 'briefs' ? renderBriefsTab() : (state.tab === 'prm-agreements' ? (window.EW_BRAND_PRM_AGREEMENTS ? window.EW_BRAND_PRM_AGREEMENTS.renderHtml(state.prmAgreements) : '<div class="bph-card">Loading Promotion Agreements...</div>') : renderDealsTab()))}
    `;

    // Quick-create dropdown toggle
    const createBtn = root.querySelector('#spn-create-new-btn');
    const createMenu = root.querySelector('#spn-create-menu');
    createBtn?.addEventListener('click', (e) => {
      e.stopPropagation();
      state.createMenuOpen = !state.createMenuOpen;
      if (createMenu) createMenu.hidden = !state.createMenuOpen;
      createBtn.setAttribute('aria-expanded', String(state.createMenuOpen));
    });

    root.querySelectorAll('[data-spn-quick]').forEach((item) => {
      item.addEventListener('click', (e) => {
        e.stopPropagation();
        const act = item.dataset.spnQuick;
        state.createMenuOpen = false;
        if (act === 'sponsorship' || act === 'brief') {
          state.createMode = act;
          state.createOpen = true;
          render();
          root.querySelector('#spn-inline-create-panel')?.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
        } else if (act === 'ad-pipeline') {
          window.setPage?.('ad-pipeline');
        } else if (act === 'campaign') {
          window.setPage?.('campaigns');
          window.setCampaignsView?.('create');
          window.resetCampaignEdit?.();
        } else if (act === 'influencer') {
          window.setPage?.('onsite-projects');
        }
      });
    });

    root.querySelectorAll('[data-spn-open-inline]').forEach((b) => b.addEventListener('click', () => {
      state.createMode = b.dataset.spnOpenInline || 'sponsorship';
      state.createOpen = true;
      render();
      root.querySelector('#spn-inline-create-panel')?.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    }));

    root.querySelectorAll('[data-spn-form-mode]').forEach((b) => b.addEventListener('click', () => {
      state.createMode = b.dataset.spnFormMode;
      render();
    }));

    root.querySelectorAll('[data-spn-inline-cancel]').forEach((b) => b.addEventListener('click', () => {
      state.createOpen = false;
      render();
    }));

    // Live GST calculation in inline sponsorship form
    const projSel = root.querySelector('#spn-inline-proj');
    const budgetInp = root.querySelector('#spn-inline-budget');
    const dealTypeSel = root.querySelector('#spn-inline-deal-type');
    const syncGstPreview = () => {
      const isBarter = (dealTypeSel?.value || '') === 'BARTER';
      const base = isBarter ? 0 : Math.max(0, Number(budgetInp?.value || 0));
      const gst = Math.round(base * 0.18);
      const total = base + gst;
      const half = Math.round(total / 2);
      const bEl = root.querySelector('#spn-gst-base');
      const gEl = root.querySelector('#spn-gst-tax');
      const tEl = root.querySelector('#spn-gst-total');
      const hEl = root.querySelector('#spn-gst-half');
      if (bEl) bEl.textContent = money(base);
      if (gEl) gEl.textContent = money(gst);
      if (tEl) tEl.textContent = money(total);
      if (hEl) hEl.textContent = money(half);
    };
    projSel?.addEventListener('change', () => {
      const opt = projSel.options[projSel.selectedIndex];
      const b = opt?.dataset?.budget;
      if (b && budgetInp) { budgetInp.value = b; syncGstPreview(); }
    });
    budgetInp?.addEventListener('input', syncGstPreview);
    dealTypeSel?.addEventListener('change', syncGstPreview);

    // Inline Direct Sponsorship Deal submit -> close form & prepend to activities below
    root.querySelector('#spn-inline-deal-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      const submitBtn = e.target.querySelector('button[type="submit"]');
      const projectId = fd.get('projectId');
      const proj = state.opportunities.find((x) => String(x.id) === String(projectId));
      try {
        if (submitBtn) { submitBtn.disabled = true; submitBtn.textContent = 'Submitting...'; }
        let brandAdVideoUrl = String(fd.get('brandAdVideoUrl') || '').trim();
        let brandPosterUrl = String(fd.get('brandPosterUrl') || '').trim();
        const vidFile = root.querySelector('#spn-inline-vid-file')?.files?.[0];
        const imgFile = root.querySelector('#spn-inline-img-file')?.files?.[0];
        if (vidFile) brandAdVideoUrl = await uploadReceiptFile(vidFile);
        if (imgFile) brandPosterUrl = await uploadReceiptFile(imgFile);

        const baseAmount = fd.get('dealType') === 'BARTER' ? 0 : Math.max(0, Number(fd.get('proposedBudget') || 0));
        const gst = Math.round(baseAmount * 0.18);
        const totalWithGst = baseAmount + gst;

        const created = await api('/sponsorship-requests', {
          method: 'POST',
          body: JSON.stringify({
            projectId,
            sponsorshipTier: fd.get('sponsorshipTier'),
            dealType: fd.get('dealType'),
            proposedBudget: baseAmount,
            productDetails: fd.get('productDetails'),
            integrationNotes: fd.get('integrationNotes'),
            brandAdVideoUrl,
            brandPosterUrl,
            brandPromoGuidelines: String(fd.get('brandPromoGuidelines') || '').trim()
          })
        });

        const optimisticDeal = {
          id: created?.id || Date.now(),
          projectTitle: proj?.projectTitle || created?.projectTitle || 'New Sponsorship Project',
          productionHouseName: proj?.productionHouseName || created?.productionHouseName || 'Production House',
          sponsorshipTier: fd.get('sponsorshipTier'),
          dealType: fd.get('dealType'),
          releaseWindow: proj?.expectedTimeline || 'TBD',
          status: created?.status || 'REQUEST_SENT',
          baseAmount,
          totalAmountWithGst: totalWithGst,
          milestoneTotalWithGst: Math.round(totalWithGst / 2),
          brandSigned: false,
          phSigned: false,
          advancePaid: false,
          finalPaid: false,
          deliverableApproved: false,
          payments: [],
          brandAdVideoUrl,
          brandPosterUrl,
          brandPromoGuidelines: String(fd.get('brandPromoGuidelines') || '').trim(),
          createdAt: new Date().toISOString(),
          ...(created && typeof created === 'object' ? created : {})
        };
        state.deals = [optimisticDeal, ...state.deals.filter((x) => String(x.id) !== String(optimisticDeal.id))];
        state.createOpen = false;
        state.tab = 'deals';
        state.dealFilter = 'ALL';
        try { localStorage.setItem('ew_sponsorship_sync', JSON.stringify({ action: 'BRAND_ASSETS_SENT', at: Date.now() })); } catch (_) {}
        toast('Sponsorship request submitted and added to your activities!');
        render();
        await loadAll();
      } catch (err) {
        toast(err.message);
        if (submitBtn) { submitBtn.disabled = false; submitBtn.textContent = 'Submit Sponsorship Request'; }
      }
    });

    // Inline Brief submit
    root.querySelector('#spn-inline-brief-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      const submitBtn = e.target.querySelector('button[type="submit"]');
      try {
        if (submitBtn) { submitBtn.disabled = true; submitBtn.textContent = 'Publishing...'; }
        const created = await api('/sponsorship-briefs', {
          method: 'POST',
          body: JSON.stringify({
            title: fd.get('title'),
            productName: fd.get('productName'),
            targetFormats: fd.getAll('targetFormats'),
            integrationType: fd.get('integrationType'),
            budgetMin: fd.get('budgetMin') || 0,
            budgetMax: fd.get('budgetMax') || 0,
            description: fd.get('description')
          })
        });
        if (created && typeof created === 'object') {
          state.briefs = [created, ...state.briefs];
        }
        state.createOpen = false;
        state.tab = 'briefs';
        toast('Sponsorship brief published!');
        render();
        await loadAll();
      } catch (err) {
        toast(err.message);
        if (submitBtn) { submitBtn.disabled = false; submitBtn.textContent = 'Publish Requirement Brief'; }
      }
    });

    root.querySelectorAll('[data-spn-deal-filter]').forEach((b) => b.addEventListener('click', () => {
      state.dealFilter = b.dataset.spnDealFilter;
      render();
    }));

    root.querySelectorAll('[data-spn-tab]').forEach((b) => b.addEventListener('click', () => {
      state.tab = b.dataset.spnTab;
      render();
    }));
    root.querySelectorAll('[data-spn-post-brief]').forEach((b) => b.addEventListener('click', () => {
      state.createMode = 'brief';
      state.createOpen = true;
      render();
      root.querySelector('#spn-inline-create-panel')?.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    }));
    root.querySelector('#spn-f-apply')?.addEventListener('click', () => {
      state.filters.format = root.querySelector('#spn-f-format').value;
      state.filters.genre = root.querySelector('#spn-f-genre').value;
      state.filters.language = root.querySelector('#spn-f-lang').value;
      state.filters.releaseWindow = root.querySelector('#spn-f-window').value.trim();
      state.filters.maxBudget = root.querySelector('#spn-f-budget').value.trim();
      loadAll();
    });
    root.querySelectorAll('[data-spn-sponsor]').forEach((b) => b.addEventListener('click', () => {
      const p = state.opportunities.find((x) => String(x.id) === b.dataset.spnSponsor);
      if (p) openSponsorProjectModal(p);
    }));
    root.querySelectorAll('[data-spn-view-pitches]').forEach((b) => b.addEventListener('click', () => {
      const brief = state.briefs.find((x) => String(x.id) === b.dataset.spnViewPitches);
      if (brief) openViewPitchesModal(brief);
    }));
    root.querySelectorAll('[data-spn-sign]').forEach((b) => b.addEventListener('click', () => {
      const deal = state.deals.find((x) => String(x.id) === b.dataset.spnSign);
      if (deal) openSignDealModal(deal);
    }));
    root.querySelectorAll('[data-spn-pay]').forEach((b) => b.addEventListener('click', () => {
      const deal = state.deals.find((x) => String(x.id) === b.dataset.spnPay);
      if (deal) openPaymentModal(deal, b.dataset.spnMs || 'ADVANCE');
    }));
    root.querySelectorAll('[data-spn-approve]').forEach((b) => b.addEventListener('click', async () => {
      b.disabled = true;
      try {
        await api(`/deals/${b.dataset.spnApprove}/deliverable/approve`, { method: 'POST' });
        try { localStorage.setItem('ew_sponsorship_sync', JSON.stringify({ dealId: b.dataset.spnApprove, action: 'DELIVERABLE_APPROVED', at: Date.now() })); } catch (_) {}
        toast('Demo / Deliverable approved! Final 50% milestone payment unlocked and synced to Production House.');
        await loadAll();
      } catch (err) { toast(err.message); b.disabled = false; }
    }));
    root.querySelectorAll('[data-spn-revise-toggle]').forEach((b) => b.addEventListener('click', () => {
      const box = root.querySelector(`#spn-revise-box-${b.dataset.spnReviseToggle}`);
      if (box) box.hidden = !box.hidden;
    }));
    root.querySelectorAll('[data-spn-revise-cancel]').forEach((b) => b.addEventListener('click', () => {
      const box = root.querySelector(`#spn-revise-box-${b.dataset.spnReviseCancel}`);
      if (box) box.hidden = true;
    }));
    root.querySelectorAll('[data-spn-revise-send]').forEach((b) => b.addEventListener('click', async () => {
      const id = b.dataset.spnReviseSend;
      const txt = root.querySelector(`#spn-revise-txt-${id}`);
      const fb = (txt?.value || '').trim();
      if (!fb) { toast('Please enter revision feedback before sending.'); txt?.focus(); return; }
      b.disabled = true;
      try {
        await api(`/deals/${id}/deliverable/revision`, { method: 'POST', body: JSON.stringify({ feedback: fb }) });
        try { localStorage.setItem('ew_sponsorship_sync', JSON.stringify({ dealId: id, action: 'REVISION_REQUESTED', feedback: fb, at: Date.now() })); } catch (_) {}
        toast('Changes requested and synced back to the Production House.');
        await loadAll();
      } catch (err) { toast(err.message); b.disabled = false; }
    }));
    root.querySelectorAll('.spn-brand-assets-form').forEach((form) => {
      form.addEventListener('submit', async (e) => {
        e.preventDefault();
        const dealId = form.dataset.dealId;
        const fd = new FormData(form);
        const btn = form.querySelector('button[type="submit"]');
        const statusEl = form.querySelector('.spn-assets-status');
        try {
          if (btn) { btn.disabled = true; btn.textContent = 'Uploading & Saving...'; }
          let brandAdVideoUrl = String(fd.get('brandAdVideoUrl') || '').trim();
          let brandPosterUrl = String(fd.get('brandPosterUrl') || '').trim();
          const vidFile = form.querySelector('.spn-asset-vid-file')?.files?.[0];
          const imgFile = form.querySelector('.spn-asset-img-file')?.files?.[0];
          if (vidFile) {
            if (statusEl) statusEl.textContent = 'Uploading Ad Video...';
            brandAdVideoUrl = await uploadReceiptFile(vidFile);
          }
          if (imgFile) {
            if (statusEl) statusEl.textContent = 'Uploading Poster / Logo...';
            brandPosterUrl = await uploadReceiptFile(imgFile);
          }
          await api(`/deals/${dealId}/brand-assets`, {
            method: 'POST',
            body: JSON.stringify({
              brandAdVideoUrl,
              brandPosterUrl,
              brandPromoGuidelines: String(fd.get('brandPromoGuidelines') || '').trim()
            })
          });
          try { localStorage.setItem('ew_sponsorship_sync', JSON.stringify({ dealId, action: 'BRAND_ASSETS_UPDATED', at: Date.now() })); } catch (_) {}
          toast('Brand Promotional Assets saved & synced to Production House!');
          await loadAll();
        } catch (err) {
          toast(err.message);
          if (statusEl) statusEl.textContent = '';
          if (btn) { btn.disabled = false; btn.textContent = 'Save & Send Assets to Production House'; }
        }
      });
    });
    root.querySelectorAll('[data-spn-inv-id]').forEach((b) => b.addEventListener('click', () => {
      const deal = state.deals.find((x) => String(x.id) === b.dataset.spnInvDeal);
      const pay = deal?.payments?.find((x) => String(x.id) === b.dataset.spnInvId);
      if (deal && pay) downloadGstInvoice(deal, pay);
    }));
    root.querySelectorAll('[data-spn-txn-inv]').forEach((b) => b.addEventListener('click', () => {
      const deal = state.deals.find((x) => String(x.id) === b.dataset.spnTxnDeal);
      const pay = deal?.payments?.find((x) => x.invoiceNumber === b.dataset.spnTxnInv);
      if (deal && pay) downloadGstInvoice(deal, pay);
    }));
    if (state.tab === 'prm-agreements' && window.EW_BRAND_PRM_AGREEMENTS) {
      window.EW_BRAND_PRM_AGREEMENTS.bindEvents(root, state.brandId, loadAll);
    }
  }

  document.addEventListener('click', (e) => {
    if (!state.createMenuOpen) return;
    if (e.target.closest?.('.spn-create-dropdown')) return;
    state.createMenuOpen = false;
    const m = document.getElementById('spn-create-menu');
    if (m) m.hidden = true;
    document.getElementById('spn-create-new-btn')?.setAttribute('aria-expanded', 'false');
  });

  window.addEventListener('storage', (e) => {
    if (e.key === 'ew_sponsorship_sync' && document.getElementById('bph-brand-root')) {
      loadAll();
    }
  });

  window.EW_BRAND_SPONSORSHIP = {
    render(brandId, defaultTab) {
      state.brandId = brandId || window.brandId || 1;
      if (defaultTab) state.tab = defaultTab;
      loadAll();
    },
    openCreate(mode) {
      state.createMode = mode || 'sponsorship';
      state.createOpen = true;
      state.createMenuOpen = false;
      state.tab = 'deals';
      if (state.opportunities.length || state.deals.length) {
        render();
        document.getElementById('spn-inline-create-panel')?.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
      } else {
        loadAll();
      }
    },
    toggleCreate(mode) {
      state.createMode = mode || 'sponsorship';
      state.createOpen = !state.createOpen;
      state.createMenuOpen = false;
      state.tab = 'deals';
      if (state.opportunities.length || state.deals.length) {
        render();
        if (state.createOpen) {
          document.getElementById('spn-inline-create-panel')?.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
        }
      } else {
        loadAll();
      }
    }
  };
})();
