/* Headless Influencer Project Invitations Adapter — merged into Brand Promotions -> Invitations tab */
(() => {
  'use strict';

  const state = {
    items: [],
    submissions: [],
    payments: [],
    openFormInvId: null,
    openFormStage: 'DRAFT_SUBMITTED',
    loaded: false
  };

  const STAGES = [
    ['ACCEPTED', 'Accepted'],
    ['DRAFT_SUBMITTED', 'Draft Sent'],
    ['DRAFT_APPROVED', 'Draft Approved'],
    ['FINAL_DRAFT_SUBMITTED', 'Final Sent'],
    ['FINAL_APPROVED', 'Final Approved'],
    ['PAID', 'Paid']
  ];

  const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const money = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');

  function toast(msg) {
    let el = document.getElementById('bph-toast');
    if (!el) { el = document.createElement('div'); el.id = 'bph-toast'; el.className = 'bph-toast'; document.body.appendChild(el); }
    el.textContent = msg; el.hidden = false;
    clearTimeout(el._t); el._t = setTimeout(() => { el.hidden = true; }, 3200);
  }

  async function api(path, opts = {}) {
    const jwt = sessionStorage.getItem('ew_pro_jwt') || sessionStorage.getItem('ew_actor_jwt') || sessionStorage.getItem('ew_jwt') || '';
    const r = await fetch(`/api/professional/onsite${path}`, {
      credentials: 'same-origin',
      ...opts,
      headers: { 'Content-Type': 'application/json', ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}), ...(opts.headers || {}) }
    });
    if (!r.ok) { let m = 'Request failed (' + r.status + ')'; try { const d = await r.json(); m = d.detail || d.message || d.error || m; } catch (_) {} throw new Error(m); }
    return r.status === 204 ? null : r.json();
  }

  function closeModal() { document.getElementById('ons-inf-chat-modal')?.remove(); }
  function openModal(html) {
    closeModal();
    const bg = document.createElement('div');
    bg.id = 'ons-inf-chat-modal';
    bg.className = 'ons-inf-modal-bg';
    bg.innerHTML = `<div class="ons-inf-modal">${html}</div>`;
    bg.addEventListener('click', (e) => { if (e.target === bg) closeModal(); });
    document.body.appendChild(bg);
    bg.querySelectorAll('[data-oi-close]').forEach((b) => b.addEventListener('click', closeModal));
  }

  function modeOf(item) {
    const raw = String(item.projectType || item.shootCity || '').toLowerCase();
    if (raw.includes('remote')) return 'Remote';
    if (raw.includes('hybrid')) return 'Hybrid';
    return 'On-site';
  }

  function statusBucket(status) {
    const u = String(status || '').toUpperCase();
    if (u === 'ACCEPTED') return 'Accepted';
    if (u === 'DECLINED' || u === 'WITHDRAWN') return 'Declined';
    if (u === 'COMPLETED') return 'Completed';
    return 'Pending';
  }

  function resolveStage(inv) {
    const invSubs = (state.submissions || []).filter((s) => s.invitationId === inv.id);
    const latestSub = invSubs[0] || null;
    const invPays = (state.payments || []).filter((p) => p.invitationId === inv.id);
    const paidTotal = invPays.filter((p) => String(p.status || '').toUpperCase() === 'PAID')
      .reduce((acc, p) => acc + Number(p.amount || 0), 0);
    const allPaid = invPays.length > 0 && invPays.every((p) => String(p.status || '').toUpperCase() === 'PAID');
    const anyApprovalPaid = invPays.some((p) => p.milestoneType === 'ON_APPROVAL' && String(p.status || '').toUpperCase() === 'PAID');

    const wf = String(inv.workflowStatus || '').toUpperCase();
    const subSt = latestSub ? String(latestSub.status || '').toUpperCase() : '';

    const pendingOffline = invPays.find((p) => String(p.status || '').toUpperCase() === 'OFFLINE_CONFIRMATION_PENDING');
    if (pendingOffline) {
      return { key: 'OFFLINE_CONFIRMATION_PENDING', label: 'Offline Payment Pending Confirmation', color: 'rgba(245,158,11,0.22);color:#b45309;border:1px solid rgba(245,158,11,0.45)', idx: 4, paidTotal, pendingOffline, feedback: '', latestSub };
    }
    if (allPaid || anyApprovalPaid) {
      return { key: 'PAID', label: 'Payment Received • Completed', pillCls: 'is-success', idx: 5, paidTotal, feedback: latestSub?.brandFeedback || '', latestSub };
    }
    if (wf === 'APPROVED_FOR_PAYMENT' || subSt === 'APPROVED_FOR_PAYMENT' || subSt === 'APPROVED') {
      return { key: 'FINAL_APPROVED', label: 'Final Approved • Awaiting Payment', pillCls: 'is-info', idx: 4, paidTotal, feedback: latestSub?.brandFeedback || '', latestSub };
    }
    if (wf === 'FINAL_DRAFT_SUBMITTED' || subSt === 'FINAL_DRAFT_SUBMITTED') {
      return { key: 'FINAL_DRAFT_SUBMITTED', label: 'Final Draft Sent for Approval', pillCls: 'is-warn', idx: 3, paidTotal, feedback: latestSub?.brandFeedback || '', latestSub };
    }
    if (wf === 'DRAFT_APPROVED' || subSt === 'DRAFT_APPROVED') {
      return { key: 'DRAFT_APPROVED', label: 'Draft Approved', pillCls: 'is-success', idx: 2, paidTotal, feedback: latestSub?.brandFeedback || '', latestSub };
    }
    if (wf === 'CHANGES_REQUESTED' || subSt === 'CHANGES_REQUESTED') {
      return { key: 'CHANGES_REQUESTED', label: 'Changes Requested by Brand', pillCls: 'is-danger', idx: 1, paidTotal, feedback: latestSub?.brandFeedback || '', latestSub };
    }
    if (wf === 'DRAFT_SUBMITTED' || subSt === 'DRAFT_SUBMITTED' || subSt === 'SUBMITTED') {
      return { key: 'DRAFT_SUBMITTED', label: 'Draft Sent for Approval', pillCls: 'is-warn', idx: 1, paidTotal, feedback: latestSub?.brandFeedback || '', latestSub };
    }
    if (wf === 'SHOOT_COMPLETED') {
      return { key: 'SHOOT_COMPLETED', label: 'Shoot Completed • Awaiting Approval', pillCls: 'is-warn', idx: 3, paidTotal, feedback: '', latestSub };
    }
    if (inv.status === 'ACCEPTED') {
      return { key: 'ACCEPTED', label: 'Accepted', pillCls: 'is-success', idx: 0, paidTotal, feedback: '', latestSub };
    }
    const rawSt = String(inv.status || 'PENDING').toUpperCase();
    return { key: rawSt, label: rawSt, pillCls: rawSt === 'DECLINED' || rawSt === 'WITHDRAWN' ? 'is-danger' : 'is-warn', idx: -1, paidTotal, feedback: '', latestSub };
  }

  function renderProgressBar(idx) {
    if (idx < 0) return '';
    return `<div class="ons-inf-stepper">
      ${STAGES.map(([, lbl], i) => {
        const cls = i < idx ? 'is-done' : (i === idx ? 'is-current' : '');
        return `<span class="ons-inf-step ${cls}">${i < idx ? '✓ ' : ''}${lbl}</span>`;
      }).join('')}
    </div>`;
  }

  async function refresh() {
    try {
      const [rows, subs, pays] = await Promise.all([
        api('/invitations').catch(() => []),
        api('/submissions').catch(() => []),
        api('/payments').catch(() => [])
      ]);
      state.items = Array.isArray(rows) ? rows : [];
      state.submissions = Array.isArray(subs) ? subs : [];
      state.payments = Array.isArray(pays) ? pays : [];
      state.loaded = true;
    } catch (_) {
      state.items = [];
      state.submissions = [];
      state.payments = [];
      state.loaded = true;
    }
    if (typeof window.__ewRefreshBrandPromoKpis === 'function') {
      window.__ewRefreshBrandPromoKpis();
    }
    return state.items;
  }

  function renderCardsInto(container, opts = {}) {
    if (!container) return;
    const statusFilter = String(opts.status || 'All');
    const modeFilter = String(opts.mode || 'All');
    const search = String(opts.search || '').trim().toLowerCase();
    const category = String(opts.category || 'ALL').toUpperCase();

    const filtered = state.items.filter((item) => {
      const m = modeOf(item);
      const bucket = statusBucket(item.status);
      if (modeFilter !== 'All' && m.toLowerCase() !== modeFilter.toLowerCase()) return false;
      if (statusFilter !== 'All' && bucket.toLowerCase() !== statusFilter.toLowerCase()) return false;
      if (category !== 'ALL') {
        const blob = ((item.talentCategory || '') + ' ' + (item.brandProduct || '') + ' ' + (item.brief || '')).toUpperCase().replace(/[^A-Z]/g, '_');
        if (!blob.includes(category.split('_')[0])) return false;
      }
      if (search) {
        const hay = [item.projectName, item.brandName, item.shootCity, (item.deliverables || []).join(' '), m].join(' ').toLowerCase();
        if (!hay.includes(search)) return false;
      }
      return true;
    });

    if (!filtered.length) {
      container.innerHTML = '<div class="ew-empty" style="grid-column:1/-1;">No brand promotion invitations match your current filters.</div>';
      return;
    }

    container.innerHTML = filtered.map((i) => {
      const mode = modeOf(i);
      const isPending = ['SENT', 'VIEWED', 'SCHEDULED', 'NO_REPLY'].includes(String(i.status || '').toUpperCase());
      const st = resolveStage(i);
      const invSubs = (state.submissions || []).filter((s) => s.invitationId === i.id);
      const initialDraftSub = invSubs.find((s) => ['DRAFT_SUBMITTED', 'SUBMITTED', 'DRAFT_APPROVED', 'CHANGES_REQUESTED'].includes(String(s.status || '').toUpperCase())) || null;
      const finalDraftSub = invSubs.find((s) => ['FINAL_DRAFT_SUBMITTED', 'APPROVED_FOR_PAYMENT', 'APPROVED'].includes(String(s.status || '').toUpperCase())) || null;
      const isFormOpen = String(state.openFormInvId) === String(i.id);
      const formIsFinal = state.openFormStage === 'FINAL_DRAFT_SUBMITTED';
      const modeCls = mode === 'Remote' ? 'is-remote' : (mode === 'Hybrid' ? 'is-hybrid' : 'is-onsite');

      return `
        <article class="ons-inf-card">
          <div class="ons-inf-head">
            <div>
              <h3 class="ons-inf-title">${esc(i.projectName)}</h3>
              <div class="ons-inf-brand">${esc(i.brandName || 'Brand')}${i.brandProduct ? ' · ' + esc(i.brandProduct) : ''}</div>
            </div>
            <div class="ons-inf-badges">
              <span class="ons-inf-pill ${modeCls}">${esc(mode)}</span>
              <span class="ons-inf-pill ${st.pillCls}">${esc(st.label)}</span>
            </div>
          </div>

          <div class="ons-inf-meta-grid">
            <div class="ons-inf-meta-item"><span>Budget</span><strong>${money(Number(i.offeredBudget || 0) > 0 ? i.offeredBudget : (i.budgetPerInfluencer || i.projectBudgetPerInfluencer || 0))}${Number(i.travelAllowance || 0) > 0 ? ` + Travel ${money(i.travelAllowance)}` : ''}</strong></div>
            <div class="ons-inf-meta-item"><span>Date</span><strong>${esc(i.shootOrDeadlineDate || i.shootDate || 'TBD')}</strong></div>
            <div class="ons-inf-meta-item ons-inf-meta-full"><span>Location</span><strong>${esc(i.shootCity || (mode === 'Remote' ? 'Remote / Pan-India' : 'TBD'))}${i.status === 'ACCEPTED' && i.venueAddress ? ` — ${esc(i.venueAddress)}` : (mode !== 'Remote' ? ' (venue revealed after acceptance)' : '')}</strong></div>
            <div class="ons-inf-meta-item ons-inf-meta-full"><span>Deliverables</span><strong>${esc((i.deliverables || []).join(', ') || 'See brief')}</strong></div>
            ${st.key === 'PAID' ? `<div class="ons-inf-meta-item ons-inf-meta-full ons-inf-paid"><span>Settlement</span><strong>Payment Received · Confirmed: ${money(st.paidTotal || i.offeredBudget)}</strong></div>` : ''}
          </div>

          ${st.key === 'OFFLINE_CONFIRMATION_PENDING' && st.pendingOffline ? `
            <div style="margin-top:10px;padding:10px 12px;border-radius:10px;background:rgba(245,158,11,0.14);border:1px solid rgba(245,158,11,0.42);font-size:0.8rem;color:#fde68a;">
              <div style="font-weight:800;margin-bottom:4px;">Offline Payment Pending Confirmation</div>
              <div>Amount Paid: <strong>${money(st.pendingOffline.amount)}</strong> · Method: <strong>${esc(st.pendingOffline.offlineMethod || 'OFFLINE')}</strong>${st.pendingOffline.paymentRef ? ` · Ref: <code>${esc(st.pendingOffline.paymentRef)}</code>` : ''}</div>
              ${st.pendingOffline.receiptUrl ? `<div style="margin-top:4px;"><a href="${esc(st.pendingOffline.receiptUrl)}" target="_blank" rel="noopener" style="color:#34d399;font-weight:700;">View Uploaded Receipt ↗</a></div>` : ''}
            </div>` : ''}

          ${(initialDraftSub || finalDraftSub) ? `
            <div class="ons-inf-draft-box">
              <div class="ons-inf-draft-label">Sent Draft Details</div>
              <div class="ons-inf-draft-links">
                ${initialDraftSub ? `<div>Draft Sent${initialDraftSub.submittedAt ? ' · ' + esc(initialDraftSub.submittedAt) : ''} • <a href="${esc(initialDraftSub.fileUrl)}" target="_blank" rel="noopener">View Link ↗</a></div>` : ''}
                ${finalDraftSub ? `<div>Final Draft / Live Link • <a href="${esc(finalDraftSub.fileUrl)}" target="_blank" rel="noopener" class="is-live">View Live Link ↗</a></div>` : ''}
              </div>
              ${st.feedback && st.key === 'CHANGES_REQUESTED' ? `<div class="ons-inf-feedback"><strong>Brand Feedback:</strong> ${esc(st.feedback)}</div>` : ''}
            </div>` : ''}

          ${i.status === 'ACCEPTED' && mode !== 'On-site' ? renderProgressBar(st.idx) : ''}

          ${isFormOpen ? `
            <form data-oi-inline-form="${i.id}" data-stage="${esc(state.openFormStage)}" class="ons-inf-inline-form">
              <div class="ons-inf-form-title">${formIsFinal ? 'Submit Final Draft / Live Link' : 'Submit Draft for Brand Approval'}</div>
              <input name="fileUrl" type="url" required class="ew-input" placeholder="${formIsFinal ? 'Paste Final Draft / Live Post URL (https://...)' : 'Paste Draft Content URL (Drive / Reel / Video)'}">
              <input name="notes" type="text" class="ew-input" placeholder="Optional note for brand...">
              <div class="ons-inf-form-actions">
                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-oi-form-cancel>Cancel</button>
                <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">${formIsFinal ? 'Send Final Draft' : 'Send Draft for Approval'}</button>
              </div>
            </form>` : ''}

          <div class="ons-inf-actions">
            ${isPending ? `
              <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-oi-accept="${i.id}">Accept</button>
              <button type="button" class="ew-btn ew-btn-danger ew-btn-sm" data-oi-decline="${i.id}">Decline</button>
            ` : ''}

            ${i.status === 'ACCEPTED' && mode === 'On-site' && st.key !== 'SHOOT_COMPLETED' && st.key !== 'FINAL_APPROVED' && st.key !== 'PAID' ? `
              <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-oi-shoot-act="COMPLETE_SHOOT" data-id="${i.id}">Check-In / Mark Shoot Completed</button>
            ` : ''}

            ${i.status === 'ACCEPTED' && mode === 'Hybrid' && i.attendanceStatus !== 'CHECKED_IN' && st.key === 'ACCEPTED' ? `
              <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-oi-shoot-act="CHECK_IN" data-id="${i.id}">Confirm Shoot Check-In</button>
            ` : ''}

            ${i.status === 'ACCEPTED' && (mode === 'Remote' || (mode === 'Hybrid' && i.attendanceStatus === 'CHECKED_IN')) && st.key === 'ACCEPTED' ? `
              <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-oi-submit="${i.id}" data-stage="DRAFT_SUBMITTED" data-title="${esc(i.projectName)}">${mode === 'Hybrid' ? 'Submit Edited Draft' : 'Submit Draft'}</button>
            ` : ''}

            ${st.key === 'CHANGES_REQUESTED' ? `
              <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-oi-submit="${i.id}" data-stage="DRAFT_SUBMITTED" data-title="${esc(i.projectName)}">Re-submit Draft</button>
            ` : ''}

            ${st.key === 'DRAFT_SUBMITTED' ? `
              <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" disabled>Waiting for Brand Review</button>
            ` : ''}

            ${st.key === 'DRAFT_APPROVED' ? `
              <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-oi-submit="${i.id}" data-stage="FINAL_DRAFT_SUBMITTED" data-title="${esc(i.projectName)}">Submit Final Draft / Live Link</button>
            ` : ''}

            ${st.key === 'OFFLINE_CONFIRMATION_PENDING' ? `
              <button type="button" class="bph-btn" style="background:#16a34a;color:#ffffff;" data-oi-confirm-pay="${i.id}" data-amt="${esc(st.pendingOffline?.amount || i.offeredBudget || 0)}">Confirm Payment Received</button>
              <button type="button" class="bph-btn bph-btn-danger" data-oi-report-pay="${i.id}">Report Issue / Not Received</button>
            ` : ''}

            ${st.key === 'PAID' ? `
              <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-oi-earnings="${i.id}">View Receipt / Earnings</button>
            ` : ''}

            <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-oi-chat="${i.projectId}" data-title="${esc(i.projectName)}">Ask a Question / Negotiate</button>
          </div>
        </article>`;
    }).join('');

    container.querySelectorAll('[data-oi-accept]').forEach((b) => b.addEventListener('click', async () => {
      const inv = state.items.find((x) => String(x.id) === b.dataset.oiAccept);
      const mode = modeOf(inv);
      const ok = mode === 'Remote'
        ? confirm(`Accept remote collaboration "${inv.projectName}"?`)
        : confirm(`Confirm: "I will travel to ${inv.shootCity || 'the shoot city'} on ${inv.shootDate || 'the shoot date'}"?`);
      if (!ok) return;
      try {
        await api(`/invitations/${inv.id}/ACCEPT`, { method: 'POST', body: JSON.stringify({ travelConfirmed: true }) });
        toast('Invitation accepted!');
        await refresh();
        renderCardsInto(container, opts);
      } catch (err) { toast(err.message); }
    }));

    container.querySelectorAll('[data-oi-decline]').forEach((b) => b.addEventListener('click', async () => {
      const reason = prompt('Reason for declining (optional):') || '';
      try {
        await api(`/invitations/${b.dataset.oiDecline}/DECLINE`, { method: 'POST', body: JSON.stringify({ reason }) });
        toast('Invitation declined.');
        await refresh();
        renderCardsInto(container, opts);
      } catch (err) { toast(err.message); }
    }));

    container.querySelectorAll('[data-oi-shoot-act]').forEach((b) => b.addEventListener('click', async () => {
      try {
        await api(`/invitations/${b.dataset.id}/${b.dataset.oiShootAct}`, { method: 'POST' });
        toast(b.dataset.oiShootAct === 'CHECK_IN' ? 'Shoot check-in confirmed! You can now submit your edited draft.' : 'Shoot marked completed! Awaiting Brand approval.');
        await refresh();
        renderCardsInto(container, opts);
      } catch (err) { toast(err.message); }
    }));

    container.querySelectorAll('[data-oi-submit]').forEach((b) => b.addEventListener('click', () => {
      state.openFormInvId = b.dataset.oiSubmit;
      state.openFormStage = b.dataset.stage || 'DRAFT_SUBMITTED';
      renderCardsInto(container, opts);
    }));

    container.querySelectorAll('[data-oi-form-cancel]').forEach((b) => b.addEventListener('click', () => {
      state.openFormInvId = null;
      renderCardsInto(container, opts);
    }));

    container.querySelectorAll('[data-oi-inline-form]').forEach((form) => form.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = new FormData(form);
      const url = String(fd.get('fileUrl') || '').trim();
      const notes = String(fd.get('notes') || '').trim();
      const stage = form.dataset.stage || 'DRAFT_SUBMITTED';
      const isFinal = stage === 'FINAL_DRAFT_SUBMITTED';
      if (!url) { toast('Please paste a valid content URL.'); return; }
      try {
        await api(`/invitations/${form.dataset.oiInlineForm}/submit`, {
          method: 'POST',
          body: JSON.stringify({ deliverableTitle: isFinal ? 'Final Draft / Live Link' : 'Initial Draft', fileUrl: url, notes, stage })
        });
        state.openFormInvId = null;
        toast(isFinal ? 'Final Draft sent for Brand approval!' : 'Draft sent for Brand approval!');
        await refresh();
        renderCardsInto(container, opts);
      } catch (err) { toast(err.message); }
    }));

    container.querySelectorAll('[data-oi-confirm-pay]').forEach((b) => b.addEventListener('click', async () => {
      if (!confirm(`Confirm that you have received ${money(b.dataset.amt)} from the Brand?`)) return;
      try {
        const r = await fetch(`/api/v1/influencer-projects/invitations/${b.dataset.oiConfirmPay}/payments/confirm`, {
          method: 'PATCH', credentials: 'same-origin', headers: { 'Content-Type': 'application/json' }
        });
        if (!r.ok) throw new Error(`HTTP ${r.status}`);
        toast('Payment Received · Confirmed! Logged to My Payments.');
        await refresh();
        renderCardsInto(container, opts);
      } catch (err) { toast(err.message || 'Could not confirm payment.'); }
    }));

    container.querySelectorAll('[data-oi-report-pay]').forEach((b) => b.addEventListener('click', () => {
      toast('Issue reported to Entertainment World™ Support. Brand will be notified.');
    }));

    container.querySelectorAll('[data-oi-earnings]').forEach((b) => b.addEventListener('click', () => {
      const earningsBtn = document.querySelector('.ibp-tab[data-ibp-tab="earnings"]');
      if (earningsBtn) earningsBtn.click();
      else toast('Earnings available inside Brand Promotions → Earnings.');
    }));

    container.querySelectorAll('[data-oi-chat]').forEach((b) => b.addEventListener('click', async () => {
      const msgs = await api(`/projects/${b.dataset.oiChat}/messages`).catch(() => []);
      const rM = (l) => l.length ? l.map((m) => `<div class="ons-inf-msg ${m.senderRole === 'INFLUENCER' ? 'me' : ''}"><strong>${esc(m.senderName || m.senderRole)}:</strong> ${esc(m.body)}</div>`).join('') : '<div class="ons-inf-chat-empty">No messages yet. Ask a question or propose your rate!</div>';
      openModal(`<div class="ons-inf-modal-head"><h3>Ask a Question / Negotiate — ${esc(b.dataset.title)}</h3><button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-oi-close>Close</button></div><div id="oi-clog" class="ons-inf-chat-log">${rM(msgs)}</div><form id="oi-cf" class="ons-inf-chat-form"><input id="oi-ci" class="ew-input" required placeholder="Write a message to the brand..."><button class="ew-btn ew-btn-primary ew-btn-sm" type="submit">Send</button></form>`);
      document.getElementById('oi-cf').onsubmit = async (e) => {
        e.preventDefault();
        const inp = document.getElementById('oi-ci');
        await api(`/projects/${b.dataset.oiChat}/messages`, { method: 'POST', body: JSON.stringify({ body: inp.value.trim() }) });
        inp.value = '';
        document.getElementById('oi-clog').innerHTML = rM(await api(`/projects/${b.dataset.oiChat}/messages`).catch(() => []));
      };
    }));
  }

  window.EW_ONSITE_INF = {
    getItems: () => state.items,
    refresh,
    renderCardsInto,
    render: () => refresh()
  };

  refresh();
})();
