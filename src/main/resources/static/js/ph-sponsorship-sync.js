/* Production House Dashboard -> Brand Promotions Sponsorship Sync Panel
 * Seamlessly connects with existing Brand Promotions KPI cards & pills and the Brand Dashboard Promotion module.
 * Uses existing .bph-root theme tokens; does not modify other modules or Razorpay.
 */
(function () {
  'use strict';

  const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const money = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');

  async function fetchJson(url, opts = {}) {
    const r = await fetch(url, {
      credentials: 'same-origin',
      headers: { 'Content-Type': 'application/json', 'X-EW-Portal-Role': 'PRODUCTION_HOUSE', ...(opts.headers || {}) },
      ...opts
    });
    if (!r.ok) {
      let msg = `Request failed (${r.status})`;
      try { const d = await r.json(); msg = d.detail || d.message || d.error || msg; } catch (_) {}
      throw new Error(msg);
    }
    return r.status === 204 ? null : r.json();
  }

  const api = (path, opts) => fetchJson(`/api/production-house/sponsorship${path}`, opts);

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
    el._t = setTimeout(() => { el.hidden = true; }, 3200);
  }

  function closeModal() { document.getElementById('ph-spn-modal')?.remove(); }
  function openModal(html) {
    closeModal();
    const bg = document.createElement('div');
    bg.id = 'ph-spn-modal';
    bg.className = 'bph-modal-bg';
    bg.innerHTML = `<div class="bph-root bph-modal">${html}</div>`;
    bg.addEventListener('click', (e) => { if (e.target === bg) closeModal(); });
    document.body.appendChild(bg);
    bg.querySelectorAll('[data-ph-spn-close]').forEach((b) => b.addEventListener('click', closeModal));
  }

  function openSendPitchModal(brief, projects) {
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <h3 style="margin:0;">Send Pitch — ${esc(brief.title)}</h3>
        <button type="button" class="bph-btn bph-btn-ghost" data-ph-spn-close>Close</button>
      </div>
      <form id="ph-spn-pitch-form">
        <div class="bph-field">
          <label>Select Upcoming Studio Project *</label>
          <select name="projectId" id="ph-spn-proj-sel" class="bph-select" required>
            ${projects.length
              ? projects.map((p) => `<option value="${p.id}" data-title="${esc(p.projectTitle)}">${esc(p.projectTitle)} (${esc(p.projectType || 'Film')} · ${esc(p.projectLanguage || '')})</option>`).join('')
              : '<option value="">— No projects yet —</option>'}
          </select>
        </div>
        <div class="bph-field">
          <label>Scene Integration Idea *</label>
          <textarea name="integrationIdea" class="bph-textarea" required placeholder="Describe how the brand/product integrates organically into key scenes..."></textarea>
        </div>
        <div class="bph-grid-2">
          <div class="bph-field"><label>Estimated Screen Time</label><input name="screenTime" class="bph-input" value="30–45 sec" placeholder="e.g. 45 seconds"></div>
          <div class="bph-field"><label>OTT / Release Plan</label><input name="releasePlan" class="bph-input" value="Theatrical + OTT" placeholder="e.g. Netflix / Prime Video Q4"></div>
        </div>
        <div class="bph-grid-2">
          <div class="bph-field"><label>Quoted Price (₹)</label><input name="quotedPrice" type="number" min="0" class="bph-input" value="${esc(brief.budgetMax || brief.budgetMin || 200000)}"></div>
          <div class="bph-field">
            <label>Deal Type</label>
            <select name="dealType" class="bph-select">
              <option value="CASH">Cash</option>
              <option value="BARTER">Barter</option>
              <option value="CASH_AND_BARTER">Cash + Barter</option>
            </select>
          </div>
        </div>
        <div class="bph-field"><label>Pitch Deck URL / PDF Link</label><input name="pitchDeckUrl" class="bph-input" placeholder="https://..."></div>
        <div class="bph-actions">
          <button type="submit" class="bph-btn">Submit Pitch to Brand</button>
          <button type="button" class="bph-btn bph-btn-ghost" data-ph-spn-close>Cancel</button>
        </div>
      </form>
    `);

    document.getElementById('ph-spn-pitch-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      const sel = document.getElementById('ph-spn-proj-sel');
      const projectTitle = sel?.selectedOptions?.[0]?.dataset?.title || 'Upcoming Studio Project';
      try {
        await api(`/briefs/${brief.id}/pitches`, {
          method: 'POST',
          body: JSON.stringify({
            projectId: fd.get('projectId') ? Number(fd.get('projectId')) : null,
            projectTitle,
            integrationIdea: fd.get('integrationIdea'),
            screenTime: fd.get('screenTime'),
            releasePlan: fd.get('releasePlan'),
            quotedPrice: Number(fd.get('quotedPrice') || 0),
            dealType: fd.get('dealType'),
            pitchDeckUrl: fd.get('pitchDeckUrl')
          })
        });
        toast('Pitch submitted to Brand Dashboard → My Sponsorship Briefs!');
        closeModal();
        await renderSyncPanel();
      } catch (err) { toast(err.message); }
    });
  }

  function openAgreementModal(deal) {
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <h3 style="margin:0;">Standard Sponsorship Deal Memo — ${esc(deal.projectTitle)}</h3>
        <button type="button" class="bph-btn bph-btn-ghost" data-ph-spn-close>Close</button>
      </div>
      <div class="bph-agr-section"><p style="white-space:pre-line;font-size:0.84rem;margin:0;">${esc(deal.dealMemoText)}</p></div>
      <div class="bph-grid-2" style="margin-top:12px;">
        <div class="bph-agr-section"><h5>Brand</h5><p>${deal.brandSigned ? '✔ Signed by ' + esc(deal.brandSignedBy) : 'Pending signature'}</p></div>
        <div class="bph-agr-section"><h5>Production House</h5><p>${deal.phSigned ? '✔ Signed by ' + esc(deal.phSignedBy) : 'Pending your signature'}</p></div>
      </div>
      ${!deal.phSigned ? `
      <form id="ph-spn-sign-form" style="margin-top:12px;">
        <div class="bph-field"><label>Authorized Signatory Full Name *</label><input name="signatureName" class="bph-input" required placeholder="Enter full name to digitally sign"></div>
        <div class="bph-actions"><button type="submit" class="bph-btn">Review &amp; Digital Sign</button></div>
      </form>` : ''}
    `);
    document.getElementById('ph-spn-sign-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      try {
        await api(`/deals/${deal.id}/sign`, { method: 'POST', body: JSON.stringify({ signatureName: fd.get('signatureName') }) });
        toast('Deal Memo signed! Milestones unlock once both parties sign.');
        closeModal();
        await renderSyncPanel();
      } catch (err) { toast(err.message); }
    });
  }

  function updateExistingKpiCounters(host, deals) {
    const kpis = host.querySelectorAll('.bph-kpis .bph-kpi-val');
    if (kpis.length < 4) return;
    const reqs = deals.filter((d) => d.status === 'REQUEST_SENT').length;
    const active = deals.filter((d) => ['ACTIVE_WORK', 'BARTER_ACTIVE', 'DRAFT_SUBMITTED', 'REVISION_REQUESTED'].includes(d.status)).length;
    const pendingAgr = deals.filter((d) => d.status === 'PENDING_AGREEMENT' || (!d.phSigned && d.status !== 'DECLINED')).length;
    const addCount = (el, n) => {
      if (!n || el.dataset.spnAdded === String(n)) return;
      const base = parseInt(el.dataset.spnBase || el.textContent || '0', 10) || 0;
      el.dataset.spnBase = String(base);
      el.dataset.spnAdded = String(n);
      el.textContent = String(base + n);
    };
    addCount(kpis[0], reqs);
    addCount(kpis[2], active);
    addCount(kpis[3], pendingAgr);
  }

  async function renderSyncPanel() {
    const host = document.getElementById('bph-ph-root');
    if (!host) return;
    let wrap = document.getElementById('ph-spn-sync-wrap');
    if (!wrap) {
      wrap = document.createElement('section');
      wrap.id = 'ph-spn-sync-wrap';
      wrap.style.marginTop = '20px';
      host.appendChild(wrap);
    }

    const [briefs, deals, projects, txns] = await Promise.all([
      api('/briefs').catch(() => []),
      api('/deals').catch(() => []),
      fetchJson('/api/production-house/projects').catch(() => []),
      fetchJson('/api/v1/production/0/transactions').catch(() => [])
    ]);

    updateExistingKpiCounters(host, Array.isArray(deals) ? deals : []);

    const pendingOffline = [];
    (deals || []).forEach((d) => (d.payments || []).forEach((p) => {
      if (p.status === 'OFFLINE_PROOF_SUBMITTED' || p.status === 'CASH_CONFIRMATION_PENDING') {
        pendingOffline.push({ deal: d, payment: p });
      }
    }));

    wrap.innerHTML = `
      <div class="bph-card">
        <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;margin-bottom:12px;">
          <div>
            <h3 style="margin:0;font-size:1.05rem;">Brand Sponsorship Pipeline</h3>
            <p style="margin:2px 0 0;font-size:0.78rem;color:var(--bph-muted);">Synchronized with Brand Dashboard Promotion (Open Briefs, Sponsorship Requests, Agreements, Deliverables &amp; Offline UTR Proofs).</p>
          </div>
          <button type="button" class="bph-btn bph-btn-ghost" id="ph-spn-refresh">Refresh</button>
        </div>

        ${pendingOffline.length ? `
        <div style="margin-bottom:14px;padding:12px;border-radius:12px;border:1px solid rgba(184,29,36,0.35);background:var(--bph-accent-soft);">
          <strong style="color:var(--bph-accent);font-size:0.86rem;">⚠ Brand Confirmed Cash / Offline Payment — Action Required (${pendingOffline.length})</strong>
          ${pendingOffline.map(({ deal, payment }) => {
            const methodMap = { NEFT_RTGS: 'NEFT/UTR', UPI: 'UPI REF', CHEQUE: 'CHEQUE', CASH: 'CASH RECEIPT' };
            const isCash = String(payment.offlineMethod || '').toUpperCase() === 'CASH';
            const methodBadge = methodMap[String(payment.offlineMethod || 'NEFT_RTGS').toUpperCase()] || esc(payment.offlineMethod || 'OFFLINE');
            return `
            <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;margin-top:8px;padding-top:8px;border-top:1px solid var(--bph-border);font-size:0.8rem;">
              <div>
                <strong>${esc(deal.projectTitle)}</strong> (${esc(deal.brandName)}) — <strong>${money(payment.totalAmount)}</strong> (${esc(payment.milestoneType)})
                <span class="bph-pill bph-pill-amber" style="margin-left:6px;">${methodBadge}</span>
                ${isCash ? '<span class="bph-pill bph-pill-red" style="margin-left:4px;">Brand Confirmed Cash Paid — Waiting for Your Confirmation</span>' : ''}<br>
                ${payment.transactionRef ? `Voucher / Ref: <code>${esc(payment.transactionRef)}</code> · ` : ''}Date: ${esc(payment.paymentDate || '')}
                ${payment.receiptUrl ? ` · <a href="${esc(payment.receiptUrl)}" target="_blank" rel="noopener" style="color:var(--bph-accent-text);font-weight:700;">View Receipt ↗</a>` : ' · <span style="color:var(--bph-muted);">No receipt uploaded</span>'}
              </div>
              <div class="bph-actions" style="margin:0;">
                <button type="button" class="bph-btn" data-ph-confirm-pay="${payment.id}" data-deal="${deal.id}" data-is-cash="${isCash ? '1' : '0'}" data-amt="${esc(payment.totalAmount)}" data-ref="${esc(payment.transactionRef)}">${isCash ? 'Confirm Cash Received' : 'Verify & Confirm Payment'}</button>
                <button type="button" class="bph-btn bph-btn-danger" data-ph-dispute-pay="${payment.id}" data-deal="${deal.id}">Dispute / Not Received</button>
              </div>
            </div>`;
          }).join('')}
        </div>` : ''}

        ${deals.length ? `
        <h4 style="margin:8px 0;font-size:0.84rem;text-transform:uppercase;letter-spacing:0.05em;color:var(--bph-accent-text);">Invitations, Agreements &amp; Active Sponsorships (${deals.length})</h4>
        <div class="bph-cards-grid" style="margin-bottom:16px;">
          ${deals.map((d) => `
            <div class="spn-step-box">
              <div style="display:flex;justify-content:space-between;gap:8px;align-items:flex-start;">
                <div><strong>${esc(d.projectTitle)}</strong><div style="font-size:0.76rem;color:var(--bph-muted);">${esc(d.brandName)} · ${esc(d.sponsorshipTier)} · ${esc(String(d.dealType || '').replace(/_/g, ' '))}</div></div>
                <span class="bph-pill">${esc(String(d.status).replace(/_/g, ' '))}</span>
              </div>
              <div style="font-size:0.78rem;margin:6px 0;">
                Total (incl. 18% GST): <strong>${money(d.totalAmountWithGst)}</strong><br>
                Agreement: Brand <strong>${d.brandSigned ? '✔' : 'Pending'}</strong> · Studio <strong>${d.phSigned ? '✔' : 'Pending'}</strong><br>
                Milestones: Adv <strong>${d.advancePaid ? '✔ Paid' : 'Pending'}</strong> · Final <strong>${d.finalPaid ? '✔ Paid' : 'Pending'}</strong>
              </div>
              <div class="bph-actions" style="margin-top:8px;">
                ${d.status === 'REQUEST_SENT' ? `
                  <button type="button" class="bph-btn" data-ph-deal-act="accept" data-id="${d.id}">Accept Request</button>
                  <button type="button" class="bph-btn bph-btn-danger" data-ph-deal-act="decline" data-id="${d.id}">Decline</button>` : ''}
                ${d.status !== 'DECLINED' && d.status !== 'REQUEST_SENT' ? `
                  <button type="button" class="bph-btn ${d.phSigned ? 'bph-btn-ghost' : ''}" data-ph-open-agr="${d.id}">${d.phSigned ? 'View Deal Memo' : 'Review & Digital Sign'}</button>` : ''}
                ${['ACTIVE_WORK', 'BARTER_ACTIVE', 'REVISION_REQUESTED'].includes(d.status) ? `
                  <button type="button" class="bph-btn" data-ph-submit-draft="${d.id}">Upload Proof / Rough Cut</button>` : ''}
              </div>
            </div>`).join('')}
        </div>` : ''}

        <h4 style="margin:8px 0;font-size:0.84rem;text-transform:uppercase;letter-spacing:0.05em;color:var(--bph-accent-text);">Find Requests — Open Brand Sponsorship Briefs (${briefs.length})</h4>
        ${briefs.length ? `
        <div class="bph-cards-grid">
          ${briefs.map((b) => `
            <div class="spn-step-box">
              <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;">
                <div><strong>${esc(b.title)}</strong><div style="font-size:0.76rem;color:var(--bph-muted);">${esc(b.brandName)} <span class="spn-verified">✔ Verified</span></div></div>
                <span class="spn-match-badge">Matched</span>
              </div>
              <div class="bph-chips" style="margin:8px 0;">
                ${b.targetFormats ? `<span class="bph-chip">${esc(b.targetFormats)}</span>` : ''}
                <span class="bph-chip">${esc(b.integrationType || 'Integration')}</span>
              </div>
              <div style="font-size:0.78rem;margin:4px 0;">${esc(b.description || b.productName || '')}</div>
              <div style="font-size:0.76rem;color:var(--bph-muted);">Budget: <strong>${money(b.budgetMin)} – ${money(b.budgetMax)}</strong>${b.targetLanguages ? ' · ' + esc(b.targetLanguages) : ''}</div>
              <div class="bph-actions" style="margin-top:8px;">
                <button type="button" class="bph-btn" data-ph-pitch-brief="${b.id}">Send Pitch</button>
              </div>
            </div>`).join('')}
        </div>` : '<div style="font-size:0.8rem;color:var(--bph-muted);">No open brand sponsorship briefs posted yet.</div>'}
        ${(txns || []).length ? `
        <div style="margin-top:16px;padding-top:12px;border-top:1px solid var(--bph-border);">
          <h4 style="margin:0 0 8px;font-size:0.84rem;text-transform:uppercase;letter-spacing:0.05em;color:var(--bph-accent-text);">Synchronized Transaction History (${txns.length})</h4>
          <div style="overflow-x:auto;">
            <table style="width:100%;border-collapse:collapse;font-size:0.78rem;">
              <thead><tr style="text-align:left;border-bottom:1px solid var(--bph-border);color:var(--bph-muted);">
                <th style="padding:6px;">Invoice / Txn</th><th style="padding:6px;">Project / Brand</th><th style="padding:6px;">Milestone</th><th style="padding:6px;">Mode &amp; Voucher</th><th style="padding:6px;">Total</th><th style="padding:6px;">Status</th>
              </tr></thead>
              <tbody>
                ${txns.map((t) => `<tr style="border-bottom:1px solid var(--bph-border);">
                  <td style="padding:6px;"><strong>${esc(t.invoiceNumber || t.transactionId)}</strong></td>
                  <td style="padding:6px;">${esc(t.projectTitle)} · ${esc(t.counterpartyName)}</td>
                  <td style="padding:6px;">${esc(t.milestoneType)}</td>
                  <td style="padding:6px;">${esc(t.paymentMode)} <code>${esc(t.referenceNumber || '')}</code></td>
                  <td style="padding:6px;"><strong>${money(t.totalAmount)}</strong></td>
                  <td style="padding:6px;"><span class="bph-pill bph-pill-green">${t.mutualCashConfirmed ? 'CONFIRMED (BOTH PARTIES)' : esc(t.status)}</span></td>
                </tr>`).join('')}
              </tbody>
            </table>
          </div>
        </div>` : ''}
      </div>
    `;

    wrap.querySelector('#ph-spn-refresh')?.addEventListener('click', renderSyncPanel);
    wrap.querySelectorAll('[data-ph-deal-act]').forEach((b) => b.addEventListener('click', async () => {
      try {
        await api(`/deals/${b.dataset.id}/${b.dataset.phDealAct}`, { method: 'POST' });
        toast(`Sponsorship request ${b.dataset.phDealAct}ed.`);
        await renderSyncPanel();
      } catch (err) { toast(err.message); }
    }));
    wrap.querySelectorAll('[data-ph-open-agr]').forEach((b) => b.addEventListener('click', () => {
      const d = (deals || []).find((x) => String(x.id) === b.dataset.phOpenAgr);
      if (d) openAgreementModal(d);
    }));
    wrap.querySelectorAll('[data-ph-confirm-pay]').forEach((b) => b.addEventListener('click', async () => {
      if (b.dataset.isCash === '1') {
        const ok = confirm(`Confirm that you have physically received ${money(b.dataset.amt)} in cash (Voucher: ${b.dataset.ref})? This will lock the record and log it to Transaction History on both dashboards.`);
        if (!ok) return;
      }
      try {
        await api(`/deals/${b.dataset.deal}/payments/${b.dataset.phConfirmPay}/confirm`, { method: 'PATCH' });
        toast(b.dataset.isCash === '1' ? 'Mutual Cash Confirmation complete! Logged to Transaction History.' : 'Offline payment verified & confirmed! Deal moved to Active Work.');
        await renderSyncPanel();
        if (window.PH_FINANCE?.loadTransactionHistory) {
          const txRoot = document.getElementById('ph-section-transactions') || document.querySelector('[data-ph-section="transactions"]');
          if (txRoot && txRoot.offsetParent !== null) window.PH_FINANCE.loadTransactionHistory(txRoot);
        }
      } catch (err) { toast(err.message); }
    }));
    wrap.querySelectorAll('[data-ph-dispute-pay]').forEach((b) => b.addEventListener('click', async () => {
      if (!confirm('Mark this payment proof as Disputed / Not Received?')) return;
      try {
        await api(`/deals/${b.dataset.deal}/payments/${b.dataset.phDisputePay}/dispute`, { method: 'PATCH' });
        toast('Payment marked as DISPUTED.');
        await renderSyncPanel();
      } catch (err) { toast(err.message); }
    }));
    wrap.querySelectorAll('[data-ph-submit-draft]').forEach((b) => b.addEventListener('click', async () => {
      const mediaUrl = prompt('Enter Rough Cut / Scene Integration Proof URL:');
      if (!mediaUrl) return;
      const notes = prompt('Placement notes (timestamps, scenes):') || '';
      try {
        await api(`/deals/${b.dataset.phSubmitDraft}/deliverable/submit`, { method: 'POST', body: JSON.stringify({ mediaUrl, notes }) });
        toast('Deliverable submitted (DRAFT_SUBMITTED) for Brand review!');
        await renderSyncPanel();
      } catch (err) { toast(err.message); }
    }));
    wrap.querySelectorAll('[data-ph-pitch-brief]').forEach((b) => b.addEventListener('click', () => {
      const brief = (briefs || []).find((x) => String(x.id) === b.dataset.phPitchBrief);
      if (brief) openSendPitchModal(brief, Array.isArray(projects) ? projects : []);
    }));
  }

  window.EW_PH_SPONSORSHIP_SYNC = { render: renderSyncPanel };

  const obs = new MutationObserver(() => {
    const host = document.getElementById('bph-ph-root');
    if (host && !document.getElementById('ph-spn-sync-wrap')) renderSyncPanel();
  });
  document.addEventListener('DOMContentLoaded', () => {
    obs.observe(document.body, { childList: true, subtree: true });
    if (document.getElementById('bph-ph-root')) renderSyncPanel();
  });
})();
