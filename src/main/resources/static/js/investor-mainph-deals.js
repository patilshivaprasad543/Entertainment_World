(function () {
  'use strict';

  function esc(v) {
    return String(v ?? '').replace(/[&<>"']/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
  }
  function inr(v) {
    return '₹' + Number(v || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }
  async function api(url, opts) {
    const headers = { ...(opts?.headers || {}) };
    if (opts?.body && typeof opts.body === 'string' && !headers['Content-Type']) headers['Content-Type'] = 'application/json';
    const res = await fetch(url, { credentials: 'same-origin', ...opts, headers });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.message || data.error || 'Request failed');
    return data;
  }
  function toast(msg, err) {
    const el = document.getElementById('inv-toast');
    if (el) {
      el.textContent = msg;
      el.className = 'inv-toast' + (err ? ' err' : '');
      el.hidden = false;
      setTimeout(() => { el.hidden = true; }, 3200);
    } else alert(msg);
  }
  function modal(html) {
    const bg = document.getElementById('inv-modal-bg');
    const body = document.getElementById('inv-modal-body');
    if (body) body.innerHTML = html;
    if (bg) bg.classList.add('open');
  }

  async function renderDealsPanel() {
    const root = document.getElementById('inv-root');
    if (!root) return;
    root.innerHTML = '<div class="inv-card">Loading Main PH investment deals...</div>';
    try {
      const [movies, deals] = await Promise.all([
        api('/api/investor/main-ph/movies').catch(() => []),
        api('/api/investor/main-ph/deals').catch(() => [])
      ]);
      root.innerHTML = `
        <div class="inv-notice">
          <strong>Important:</strong> Entertainment World records payments only and does not hold funds. Film investments carry risk—<strong>returns are never guaranteed</strong> and depend strictly on actual movie receipts and approved deductions.
        </div>
        <div class="inv-card" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;">
          <div>
            <h2 style="margin:0 0 3px;">Main PH Investment Deals</h2>
            <p style="margin:0;color:var(--muted);font-size:0.84rem;">Two ways to start: pick a posted movie or submit your investment requirement. (KYC approval required.)</p>
          </div>
          <button type="button" class="inv-btn" onclick="window.INV_MPH.openRequirementModal()">+ Submit Requirement (Way B)</button>
        </div>

        <div class="inv-card">
          <h3 style="margin:0 0 10px;">Open Movies — Main Production House (Way A)</h3>
          ${movies.length ? `<div class="inv-grid">${movies.map(m => `
            <div class="inv-card" style="margin:0;display:flex;flex-direction:column;gap:6px;">
              <strong>${esc(m.projectTitle)}</strong>
              <div style="font-size:0.8rem;color:var(--muted);">${esc(m.genre || '')} · ${esc(m.language || '')} · ${esc(m.stage || '')}</div>
              <div style="font-size:0.82rem;">Budget: <strong>${inr(m.totalEstimatedBudget)}</strong> · Remaining needed: <strong style="color:var(--crimson);">${inr(m.remainingNeeded)}</strong></div>
              <button type="button" class="inv-btn" onclick="window.INV_MPH.openPostedMovieModal(${m.id}, '${esc(m.projectTitle)}', ${Number(m.remainingNeeded || 0)})">Request Investment</button>
            </div>`).join('')}</div>` : '<div style="color:var(--muted);font-size:0.84rem;">No movies are currently marked Open for Investment by the Main Production House.</div>'}
        </div>

        <div class="inv-card">
          <h3 style="margin:0 0 10px;">My Investment Deals (${deals.length})</h3>
          ${deals.length ? deals.map(d => `
            <div style="border:1px solid var(--border);border-radius:10px;padding:12px;margin-bottom:8px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
              <div>
                <strong>${esc(d.dealCode)}</strong> ${d.projectTitle ? '· ' + esc(d.projectTitle) : ''}
                <span class="inv-pill pill-amber">${esc(d.status)}</span>
                <div style="font-size:0.8rem;color:var(--muted);">Flow: ${esc(d.flowType)} · Amount: ${inr(d.agreedInvestmentAmount || d.requestedAmount)}</div>
              </div>
              <button type="button" class="inv-btn-outline" onclick="window.INV_MPH.openDeal(${d.id})">Open Deal</button>
            </div>`).join('') : '<div style="color:var(--muted);font-size:0.84rem;">No active investment deals yet.</div>'}
        </div>
      `;
    } catch (err) {
      root.innerHTML = `<div class="inv-card" style="color:#991B1B;">${esc(err.message)}</div>`;
    }
  }

  async function openDeal(dealId) {
    const d = await api('/api/investor/main-ph/deals/' + dealId);
    const offers = d.offers || [];
    const versions = d.agreementVersions || [];
    const payments = d.payments || [];
    const payouts = d.payouts || [];
    const messages = d.messages || [];
    const st = d.statement;
    modal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
        <h3 style="margin:0;">${esc(d.dealCode)} — <span class="inv-pill pill-amber">${esc(d.status)}</span></h3>
        <button type="button" class="inv-btn-outline" onclick="document.getElementById('inv-modal-bg').classList.remove('open')">Close</button>
      </div>
      ${offers.length ? `<div style="margin-bottom:12px;"><strong>Private Movie Offers:</strong>${offers.map(o => `
        <div style="border:1px solid var(--border);border-radius:8px;padding:8px;margin-top:6px;font-size:0.82rem;">
          Project #${o.productionProjectId} · Offered: <strong>${inr(o.offeredAmount)}</strong> · Pool: ${o.investorPoolPercent}% · Status: <strong>${esc(o.status)}</strong>
          ${o.status === 'SENT' ? `<div style="display:flex;gap:6px;margin-top:6px;">
            <button type="button" class="inv-btn" onclick="window.INV_MPH.respondOffer(${d.id},${o.id},'ACCEPT')">Accept</button>
            <button type="button" class="inv-btn-outline" onclick="window.INV_MPH.respondOffer(${d.id},${o.id},'CHANGES_REQUESTED')">Ask for Changes</button>
            <button type="button" class="inv-btn-danger" onclick="window.INV_MPH.respondOffer(${d.id},${o.id},'REJECT')">Reject</button>
          </div>` : ''}
        </div>`).join('')}</div>` : ''}
      ${versions.length ? `<div style="margin-bottom:12px;"><strong>Agreement Versions:</strong>${versions.map(v => `
        <div style="border:1px solid var(--border);border-radius:8px;padding:8px;margin-top:6px;font-size:0.82rem;">
          <strong>v${v.versionNumber} — ${esc(v.title)}</strong> · Admin Approved: ${v.adminApproved ? 'Yes' : 'No'} · You Approved: ${v.investorApproved ? 'Yes' : 'No'} · Signed: ${v.signed ? 'Yes' : 'No'}
          <pre style="white-space:pre-wrap;background:#F9FAFB;padding:8px;border-radius:6px;max-height:140px;overflow-y:auto;font-size:0.75rem;">${esc(v.contentBody)}</pre>
          ${!v.signed ? `<div style="display:flex;gap:6px;">
            ${!v.investorApproved ? `<button type="button" class="inv-btn-outline" onclick="window.INV_MPH.approveAgr(${d.id},${v.versionNumber})">Approve v${v.versionNumber}</button>` : ''}
            ${(v.adminApproved && v.investorApproved) ? `<button type="button" class="inv-btn" onclick="window.INV_MPH.signAgr(${d.id},${v.versionNumber})">E-Sign (Test Mode)</button>` : ''}
          </div>` : ''}
        </div>`).join('')}</div>` : ''}
      ${d.status === 'AGREEMENT_SIGNED' ? `
        <form id="inv-mph-pay-form" style="border:1px solid var(--border);border-radius:8px;padding:10px;margin-bottom:12px;display:grid;gap:8px;">
          <strong>Upload Bank Payment Proof (App does not hold funds)</strong>
          <input class="inv-input" name="amount" type="number" step="0.01" value="${esc(d.agreedInvestmentAmount || d.requestedAmount)}" required>
          <input class="inv-input" name="bankReferenceUtr" placeholder="Bank UTR / Reference Number" required>
          <input type="file" name="proofFile" accept=".pdf,.jpg,.jpeg,.png,.webp">
          <button type="submit" class="inv-btn">Submit Payment Proof</button>
        </form>` : ''}
      ${payments.length ? `<div style="margin-bottom:12px;font-size:0.82rem;"><strong>Payments:</strong>${payments.map(p => `
        <div>${inr(p.amount)} · UTR: ${esc(p.bankReferenceUtr)} · <strong>${esc(p.status)}</strong>
        ${p.proofStorageKey ? ` · <a href="/api/main-ph/deals/${d.id}/payments/${p.id}/proof" target="_blank">Download Proof</a>` : ''}</div>`).join('')}</div>` : ''}
      ${st ? `<div style="border:1px solid var(--border);border-radius:8px;padding:10px;margin-bottom:12px;font-size:0.82rem;background:#F9FAFB;">
        <strong>Profit / Loss Statement (${esc(st.outcome)})</strong>
        <div>Budget: ${inr(st.budget)} · Receipts: ${inr(st.receipts)} · Deductions: ${inr(st.deductions)} · Net: ${inr(st.netProfitOrLoss)} · Payout: <strong>${inr(st.payoutAmount)}</strong></div>
        <div style="color:var(--muted);font-size:0.75rem;margin-top:4px;">${esc(st.disclaimer)}</div>
      </div>` : ''}
      ${payouts.map(p => p.status === 'RECORDED' ? `
        <div style="margin-bottom:10px;">
          <button type="button" class="inv-btn" onclick="window.INV_MPH.confirmPayout(${d.id},${p.id})">Confirm Receipt of Payout (${inr(p.payoutAmount)})</button>
        </div>` : '').join('')}
      <div style="border-top:1px solid var(--border);padding-top:10px;">
        <strong>Deal Chat</strong>
        <div class="inv-chat-box" style="margin:6px 0;">${messages.map(m => `<div class="inv-msg ${m.senderRole === 'INVESTOR' ? 'mine' : ''}"><strong>${esc(m.senderName || m.senderRole)}:</strong> ${esc(m.messageText)}</div>`).join('') || '<div style="color:var(--muted);font-size:0.8rem;">No messages yet.</div>'}</div>
        <form id="inv-mph-chat-form" style="display:flex;gap:8px;">
          <input class="inv-input" name="messageText" required placeholder="Message Main PH...">
          <button type="submit" class="inv-btn">Send</button>
        </form>
      </div>
    `);
    document.getElementById('inv-mph-pay-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      try {
        const res = await fetch(`/api/investor/main-ph/deals/${d.id}/payments`, { method: 'POST', credentials: 'same-origin', body: new FormData(e.target) });
        const data = await res.json().catch(() => ({}));
        if (!res.ok) throw new Error(data.message || data.error || 'Upload failed');
        toast('Payment proof uploaded!');
        openDeal(d.id);
      } catch (err) { toast(err.message, true); }
    });
    document.getElementById('inv-mph-chat-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const text = e.target.querySelector('input[name="messageText"]')?.value?.trim();
      if (!text) return;
      await api(`/api/investor/main-ph/deals/${d.id}/messages`, { method: 'POST', body: JSON.stringify({ messageText: text }) });
      openDeal(d.id);
    });
  }

  window.INV_MPH = {
    renderDealsPanel,
    openDeal,
    openPostedMovieModal(projectId, title, maxAmt) {
      modal(`
        <h3 style="margin:0 0 10px;">Request Investment — ${esc(title)}</h3>
        <p style="font-size:0.82rem;color:var(--muted);">Remaining needed: ${inr(maxAmt)}. Returns are not guaranteed.</p>
        <form id="inv-waya-form" style="display:grid;gap:10px;">
          <input class="inv-input" name="amount" type="number" step="0.01" max="${maxAmt}" placeholder="Investment Amount (INR)" required>
          <textarea class="inv-textarea" name="message" rows="3" placeholder="Message to Main Production House..."></textarea>
          <button type="submit" class="inv-btn">Send Request</button>
        </form>`);
      document.getElementById('inv-waya-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const fd = new FormData(e.target);
        try {
          await api('/api/investor/main-ph/deals/posted-movie', { method: 'POST', body: JSON.stringify({ projectId, amount: fd.get('amount'), message: fd.get('message') }) });
          document.getElementById('inv-modal-bg').classList.remove('open');
          toast('Request submitted!');
          renderDealsPanel();
        } catch (err) { toast(err.message, true); }
      });
    },
    openRequirementModal() {
      modal(`
        <h3 style="margin:0 0 10px;">Submit Investment Requirement (Way B)</h3>
        <form id="inv-wayb-form" style="display:grid;gap:9px;">
          <input class="inv-input" name="amount" type="number" step="0.01" placeholder="Investment Amount (INR) *" required>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">
            <input class="inv-input" name="movieType" placeholder="Movie Type (Feature Film, Web Series)">
            <input class="inv-input" name="language" placeholder="Language (Hindi, Telugu...)">
          </div>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">
            <input class="inv-input" name="budgetMin" type="number" placeholder="Min Movie Budget">
            <input class="inv-input" name="budgetMax" type="number" placeholder="Max Movie Budget">
          </div>
          <input class="inv-input" name="timeline" placeholder="Preferred Timeline (e.g. 12 months)">
          <input class="inv-input" name="profitExpectation" placeholder="Profit Expectation (not guaranteed)">
          <textarea class="inv-textarea" name="message" rows="2" placeholder="Additional message..."></textarea>
          <button type="submit" class="inv-btn">Submit Requirement</button>
        </form>`);
      document.getElementById('inv-wayb-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
          await api('/api/investor/main-ph/deals/requirement', { method: 'POST', body: JSON.stringify(Object.fromEntries(new FormData(e.target))) });
          document.getElementById('inv-modal-bg').classList.remove('open');
          toast('Requirement submitted!');
          renderDealsPanel();
        } catch (err) { toast(err.message, true); }
      });
    },
    async respondOffer(dealId, offerId, action) {
      const note = action === 'ACCEPT' ? '' : (prompt('Note / requested changes:') || '');
      try {
        await api(`/api/investor/main-ph/deals/${dealId}/offers/${offerId}/respond`, { method: 'POST', body: JSON.stringify({ action, note }) });
        toast('Offer updated.');
        openDeal(dealId);
      } catch (err) { toast(err.message, true); }
    },
    async approveAgr(dealId, ver) {
      try { await api(`/api/investor/main-ph/deals/${dealId}/agreements/${ver}/approve`, { method: 'POST' }); toast('Approved v' + ver); openDeal(dealId); }
      catch (err) { toast(err.message, true); }
    },
    async signAgr(dealId, ver) {
      try { await api(`/api/investor/main-ph/deals/${dealId}/agreements/${ver}/sign`, { method: 'POST' }); toast('Signed v' + ver); openDeal(dealId); }
      catch (err) { toast(err.message, true); }
    },
    async confirmPayout(dealId, payoutId) {
      try { await api(`/api/investor/main-ph/deals/${dealId}/payouts/${payoutId}/confirm`, { method: 'POST' }); toast('Payout confirmed!'); openDeal(dealId); }
      catch (err) { toast(err.message, true); }
    }
  };

  document.addEventListener('click', (e) => {
    const btn = e.target?.closest?.('[data-sec="main-ph-deals"]');
    if (btn) {
      document.querySelectorAll('.inv-nav-btn[data-sec]').forEach(b => b.classList.toggle('active', b === btn));
      setTimeout(renderDealsPanel, 30);
    }
  });
})();
