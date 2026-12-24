/* Brand Dashboard -> Promotion (Brand <-> Production House Collaboration) */
(function () {
  'use strict';

  const PLATFORMS = ['Instagram', 'YouTube', 'TV', 'Print', 'OOH'];
  const DELIVERABLES = ['Video Ad', 'Reel', 'Photoshoot', 'Poster', 'Product Shoot'];
  const STATUS_STEPS = [
    ['DRAFT', 'Draft'],
    ['PUBLISHED', 'Published / Pitched'],
    ['PROPOSAL_RECEIVED', 'Proposal Received'],
    ['SHORTLISTED', 'Shortlisted'],
    ['IN_NEGOTIATION', 'In Negotiation'],
    ['AGREEMENT_SIGNED', 'Agreement Signed'],
    ['ADVANCE_PAID', 'Advance Paid'],
    ['IN_PRODUCTION', 'In Production'],
    ['DRAFT_REVIEW', 'Draft Review'],
    ['FINAL_DELIVERY', 'Final Delivery'],
    ['COMPLETED', 'Completed']
  ];

  const state = {
    brandId: null,
    tab: 'post-request',
    editingId: null,
    summary: {},
    requests: [],
    productionHouses: [],
    invitations: [],
    proposals: [],
    pitches: [],
    productionProjects: [],
    sponsorshipOffers: [],
    agreements: [],
    payments: [],
    notifications: [],
    filters: { platform: 'ALL', city: '', budgetMax: '', deadlineBefore: '', status: 'ALL' },
    uploadedImages: []
  };

  const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const money = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');
  const pillClass = (s) => {
    const u = String(s || '').toUpperCase();
    if (['COMPLETED', 'SIGNED', 'RELEASED', 'ACCEPTED', 'APPROVED', 'FINAL_DELIVERED'].includes(u)) return 'bph-pill bph-pill-green';
    if (['CANCELLED', 'DECLINED', 'DISPUTED', 'CHANGES_REQUESTED'].includes(u)) return 'bph-pill bph-pill-red';
    if (['SHORTLISTED', 'IN_NEGOTIATION', 'PARTIALLY_ACCEPTED', 'COUNTER_OFFERED', 'DRAFT_REVIEW', 'PENDING_ACCEPTANCE'].includes(u)) return 'bph-pill bph-pill-amber';
    return 'bph-pill';
  };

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

  async function api(path, opts = {}) {
    const jwt = sessionStorage.getItem('ew_brand_jwt');
    const hdrs = {
      'Content-Type': 'application/json',
      'X-EW-Portal-Role': 'BRAND',
      ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}),
      ...(opts.headers || {})
    };
    const r = await fetch(`/api/v1/brand/${state.brandId}/bph${path}`, {
      credentials: 'same-origin',
      ...opts,
      headers: hdrs
    });
    if (!r.ok) {
      let msg = 'Request failed (' + r.status + ')';
      try { const d = await r.json(); msg = d.detail || d.message || d.error || msg; } catch (_) {}
      throw new Error(msg);
    }
    return r.status === 204 ? null : r.json();
  }

  async function uploadFile(file) {
    const jwt = sessionStorage.getItem('ew_brand_jwt');
    const fd = new FormData();
    fd.append('file', file);
    const r = await fetch(`/api/v1/brand/${state.brandId}/bph/upload`, {
      method: 'POST',
      credentials: 'same-origin',
      headers: { 'X-EW-Portal-Role': 'BRAND', ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}) },
      body: fd
    });
    if (!r.ok) throw new Error('Upload failed');
    const data = await r.json();
    return data.url;
  }

  function renderStepper(status, stageIndex) {
    if (status === 'CANCELLED' || status === 'DISPUTED') {
      return `<div class="bph-stepper"><span class="${pillClass(status)}">${esc(status)}</span></div>`;
    }
    const idx = Number(stageIndex ?? 0);
    return `<div class="bph-stepper">${STATUS_STEPS.map(([code, label], i) => {
      const cls = i < idx ? 'bph-step done' : (i === idx ? 'bph-step current' : 'bph-step');
      return `<span class="${cls}">${esc(label)}</span>`;
    }).join('')}</div>`;
  }

  function downloadAgreementHtml(agr) {
    const brandSigHtml = agr.brandSignatureData ? `<br><img src="${agr.brandSignatureData}" alt="Brand Signature" style="max-height:60px;margin-top:4px;border:1px solid #cbd5e1;border-radius:6px;background:#fff;padding:3px;">` : '';
    const phSigHtml = agr.phSignatureData ? `<br><img src="${agr.phSignatureData}" alt="Production House Signature" style="max-height:60px;margin-top:4px;border:1px solid #cbd5e1;border-radius:6px;background:#fff;padding:3px;">` : '';
    const html = `<!doctype html><html><head><meta charset="utf-8"><title>Agreement v${agr.version} - ${esc(agr.productName || 'Promotion Request')}</title>
<style>body{font-family:Arial,sans-serif;max-width:840px;margin:28px auto;padding:0 18px;color:#0f172a;line-height:1.55}h1{border-bottom:2px solid #be123c;padding-bottom:8px}section{margin:16px 0;padding:12px;background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px}h3{margin:0 0 6px;color:#be123c}.meta{font-size:13px;color:#475569;margin-bottom:14px}</style></head><body>
<h1>Digital Product Promotion Agreement (v${agr.version})</h1>
<div class="meta">Promotion Request #${agr.requestId} &bull; Status: <b>${esc(agr.status)}</b> &bull; Total Price: <b>${money(agr.totalPrice)}</b><br>
Brand Acceptance: ${agr.brandAccepted ? 'E-Signed by ' + esc(agr.brandSignatureName || agr.brandAcceptedBy) + ' on ' + esc(agr.brandAcceptedAt) + brandSigHtml : 'Pending'}<br>
Production House Acceptance: ${agr.phAccepted ? 'E-Signed by ' + esc(agr.phSignatureName || agr.phAcceptedBy) + ' on ' + esc(agr.phAcceptedAt) + phSigHtml : 'Pending'}</div>
<section><h3>1. Brand and Production House Details</h3><p>${esc(agr.brandAndPhDetails).replace(/\n/g, '<br>')}</p></section>
<section><h3>2. Final Deliverables and Specifications</h3><p>${esc(agr.deliverablesAndSpecs).replace(/\n/g, '<br>')}</p></section>
<section><h3>3. Timeline and Milestones</h3><p>${esc(agr.timelineAndMilestones).replace(/\n/g, '<br>')}</p></section>
<section><h3>4. Total Price and Payment Schedule</h3><p>${esc(agr.priceAndPaymentSchedule).replace(/\n/g, '<br>')}</p></section>
<section><h3>5. Number of Revisions Included</h3><p>${esc(agr.revisionTerms).replace(/\n/g, '<br>')}</p></section>
<section><h3>6. Usage Rights, Ownership and Territory</h3><p>${esc(agr.usageRightsOwnershipTerritory).replace(/\n/g, '<br>')}</p></section>
<section><h3>7. Cancellation, Delay and Refund Terms</h3><p>${esc(agr.cancellationDelayRefundTerms).replace(/\n/g, '<br>')}</p></section>
<section><h3>8. Dispute-Handling Terms</h3><p>${esc(agr.disputeHandlingTerms).replace(/\n/g, '<br>')}</p></section>
</body></html>`;
    const blob = new Blob([html], { type: 'text/html;charset=utf-8' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = `promotion-agreement-req-${agr.requestId}-v${agr.version}.html`;
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 1000);
  }

  function closeModal() {
    document.getElementById('bph-brand-modal')?.remove();
  }

  function openModal(html) {
    closeModal();
    const bg = document.createElement('div');
    bg.id = 'bph-brand-modal';
    bg.className = 'bph-modal-bg';
    bg.innerHTML = `<div class="bph-root bph-modal">${html}</div>`;
    bg.addEventListener('click', (e) => { if (e.target === bg) closeModal(); });
    document.body.appendChild(bg);
    bg.querySelectorAll('[data-bph-close]').forEach((b) => b.addEventListener('click', closeModal));
  }

  async function openChatModal(requestId, title) {
    const msgs = await api(`/requests/${requestId}/messages`);
    const renderMsgs = (list) => list.length
      ? list.map((m) => {
          const cls = m.senderRole === 'SYSTEM' ? 'bph-msg system' : (m.senderRole === 'BRAND' ? 'bph-msg me' : 'bph-msg');
          return `<div class="${cls}"><strong>${esc(m.senderName || m.senderRole)}:</strong> ${esc(m.body)}</div>`;
        }).join('')
      : '<div style="text-align:center;color:#64748b;padding:24px;">No messages yet. Start the conversation!</div>';

    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;margin-bottom:12px;">
        <h3 style="margin:0;">Chat — ${esc(title || ('Request #' + requestId))}</h3>
        <button type="button" class="bph-btn bph-btn-ghost" data-bph-close>Close</button>
      </div>
      <div id="bph-chat-log" class="bph-chat-log">${renderMsgs(msgs)}</div>
      <form id="bph-chat-form" style="display:flex;gap:8px;">
        <input id="bph-chat-input" class="bph-input" placeholder="Write a message..." required>
        <button type="submit" class="bph-btn">Send</button>
      </form>
    `);
    const log = document.getElementById('bph-chat-log');
    if (log) log.scrollTop = log.scrollHeight;
    document.getElementById('bph-chat-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const inp = document.getElementById('bph-chat-input');
      const body = inp.value.trim();
      if (!body) return;
      await api(`/requests/${requestId}/messages`, { method: 'POST', body: JSON.stringify({ body }) });
      inp.value = '';
      const updated = await api(`/requests/${requestId}/messages`);
      log.innerHTML = renderMsgs(updated);
      log.scrollTop = log.scrollHeight;
    });
  }

  function initSignaturePad(canvas) {
    if (!canvas) return { isEmpty: () => true, toDataURL: () => '', clear: () => {} };
    const ctx = canvas.getContext('2d');
    ctx.lineWidth = 2.2;
    ctx.lineCap = 'round';
    ctx.strokeStyle = '#0f172a';
    let drawing = false;
    let hasInk = false;
    const pos = (e) => {
      const r = canvas.getBoundingClientRect();
      const pt = e.touches ? e.touches[0] : e;
      return { x: (pt.clientX - r.left) * (canvas.width / r.width), y: (pt.clientY - r.top) * (canvas.height / r.height) };
    };
    const start = (e) => { e.preventDefault(); drawing = true; const p = pos(e); ctx.beginPath(); ctx.moveTo(p.x, p.y); };
    const move = (e) => { if (!drawing) return; e.preventDefault(); const p = pos(e); ctx.lineTo(p.x, p.y); ctx.stroke(); hasInk = true; };
    const end = () => { drawing = false; };
    canvas.addEventListener('mousedown', start); canvas.addEventListener('mousemove', move); window.addEventListener('mouseup', end);
    canvas.addEventListener('touchstart', start, { passive: false }); canvas.addEventListener('touchmove', move, { passive: false }); window.addEventListener('touchend', end);
    return {
      isEmpty: () => !hasInk,
      toDataURL: () => hasInk ? canvas.toDataURL('image/png') : '',
      clear: () => { ctx.clearRect(0, 0, canvas.width, canvas.height); hasInk = false; }
    };
  }

  async function payAdvanceWithRazorpay(requestId, amountInr, productName) {
    const amt = Math.max(1, Math.round(Number(amountInr || 0)));
    if (!window.EWRazorpay || typeof window.EWRazorpay.checkout !== 'function') {
      toast('Razorpay checkout script is not loaded. Refresh and try again.');
      return;
    }
    try {
      await window.EWRazorpay.checkout({
        amount: amt,
        currency: 'INR',
        moduleType: 'BPH_ADVANCE',
        referenceId: Number(requestId),
        description: `Advance Milestone (30%) — ${productName || ('Promotion Request #' + requestId)}`,
        onSuccess: async (verifyRes) => {
          const payRef = verifyRes?.paymentId || verifyRes?.razorpayPaymentId || ('RZP-' + Date.now());
          await api(`/requests/${requestId}/advance/pay`, {
            method: 'POST',
            body: JSON.stringify({ paymentRef: payRef })
          });
          toast(`Razorpay payment verified (${payRef})! Status: Advance Paid.`);
          closeModal();
          await loadAndRender();
        }
      });
    } catch (err) {
      if (!err?.cancelled) toast(err?.message || 'Razorpay payment failed.');
    }
  }

  async function openAgreementModal(requestId) {
    const detail = await api(`/requests/${requestId}`);
    const versions = detail.agreementVersions || [];
    if (!versions.length) {
      toast('Agreement will be auto-generated once a proposal is accepted.');
      return;
    }
    const agr = versions[0];
    const advAmt = Math.round(Number(agr.totalPrice || detail.agreedAmount || 0) * 0.30);
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;margin-bottom:12px;">
        <div>
          <h3 style="margin:0;">Digital Agreement — ${esc(detail.productName)} (v${agr.version})</h3>
          <span class="${pillClass(agr.status)}">${esc(agr.status.replace(/_/g, ' '))}</span>
        </div>
        <div class="bph-actions" style="margin:0;">
          <button type="button" class="bph-btn bph-btn-ghost" id="bph-agr-dl">Download</button>
          <button type="button" class="bph-btn bph-btn-ghost" data-bph-close>Close</button>
        </div>
      </div>
      <div class="bph-agr-section"><h5>1. Brand and Production House Details</h5><p>${esc(agr.brandAndPhDetails)}</p></div>
      <div class="bph-agr-section"><h5>2. Final Deliverables and Specifications</h5><p>${esc(agr.deliverablesAndSpecs)}</p></div>
      <div class="bph-agr-section"><h5>3. Timeline and Milestones</h5><p>${esc(agr.timelineAndMilestones)}</p></div>
      <div class="bph-agr-section"><h5>4. Total Price and Payment Schedule</h5><p>${esc(agr.priceAndPaymentSchedule)}</p></div>
      <div class="bph-agr-section"><h5>5. Number of Revisions Included</h5><p>${esc(agr.revisionTerms)}</p></div>
      <div class="bph-agr-section"><h5>6. Usage Rights, Ownership and Territory</h5><p>${esc(agr.usageRightsOwnershipTerritory)}</p></div>
      <div class="bph-agr-section"><h5>7. Cancellation, Delay and Refund Terms</h5><p>${esc(agr.cancellationDelayRefundTerms)}</p></div>
      <div class="bph-agr-section"><h5>8. Dispute-Handling Terms</h5><p>${esc(agr.disputeHandlingTerms)}</p></div>
      <div class="bph-grid-2" style="margin-top:12px;">
        <div class="bph-agr-section">
          <h5>Brand E-Signature</h5>
          <p>${agr.brandAccepted ? 'Signed by ' + esc(agr.brandSignatureName || agr.brandAcceptedBy) + '\n' + esc(agr.brandAcceptedAt) : 'Pending your e-signature'}</p>
          ${agr.brandSignatureData ? `<img class="bph-esig-preview" src="${agr.brandSignatureData}" alt="Brand Signature">` : ''}
        </div>
        <div class="bph-agr-section">
          <h5>Production House E-Signature</h5>
          <p>${agr.phAccepted ? 'Signed by ' + esc(agr.phSignatureName || agr.phAcceptedBy) + '\n' + esc(agr.phAcceptedAt) : 'Pending Production House e-signature'}</p>
          ${agr.phSignatureData ? `<img class="bph-esig-preview" src="${agr.phSignatureData}" alt="Production House Signature">` : ''}
        </div>
      </div>
      ${!agr.brandAccepted ? `
      <div class="bph-esig-box">
        <h5>Sign Agreement Electronically</h5>
        <div class="bph-field">
          <label>Typed Full Legal Name *</label>
          <input id="bph-sig-name" class="bph-input" placeholder="Enter your full name to e-sign" required>
        </div>
        <div class="bph-field">
          <label>Draw Signature (optional)</label>
          <canvas id="bph-sig-canvas" class="bph-esig-canvas" width="440" height="120"></canvas>
          <div class="bph-actions" style="margin-top:6px;">
            <button type="button" class="bph-btn bph-btn-ghost" id="bph-sig-clear">Clear Signature</button>
          </div>
        </div>
      </div>` : ''}
      ${versions.length > 1 ? `<div style="font-size:0.78rem;color:#64748b;margin-top:8px;">Version history: ${versions.map((v) => 'v' + v.version + ' (' + esc(v.status) + ')').join(' · ')}</div>` : ''}
      <div class="bph-actions">
        ${!agr.brandAccepted ? `<button type="button" class="bph-btn" id="bph-agr-accept">Accept &amp; E-Sign Agreement</button>` : ''}
        ${agr.brandAccepted && agr.phAccepted && detail.status === 'AGREEMENT_SIGNED' ? `<button type="button" class="bph-btn bph-btn-rzp" id="bph-agr-pay">Pay Advance with Razorpay (${money(advAmt)})</button>` : ''}
      </div>
    `);
    const pad = initSignaturePad(document.getElementById('bph-sig-canvas'));
    document.getElementById('bph-sig-clear')?.addEventListener('click', () => pad.clear());
    document.getElementById('bph-agr-dl')?.addEventListener('click', () => downloadAgreementHtml({ ...agr, productName: detail.productName }));
    document.getElementById('bph-agr-accept')?.addEventListener('click', async () => {
      const sigName = document.getElementById('bph-sig-name')?.value.trim() || '';
      if (!sigName) { toast('Please enter your full name to e-sign the agreement.'); return; }
      await api(`/requests/${requestId}/agreement/accept`, {
        method: 'POST',
        body: JSON.stringify({ signatureName: sigName, signatureData: pad.isEmpty() ? null : pad.toDataURL() })
      });
      toast('Agreement e-signed and accepted.');
      closeModal();
      await loadAndRender();
    });
    document.getElementById('bph-agr-pay')?.addEventListener('click', () => payAdvanceWithRazorpay(requestId, advAmt, detail.productName));
  }

  async function openNotificationsModal() {
    const list = await api('/notifications');
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <h3 style="margin:0;">Promotion Notifications</h3>
        <div class="bph-actions" style="margin:0;">
          <button type="button" class="bph-btn bph-btn-ghost" id="bph-notif-read">Mark all read</button>
          <button type="button" class="bph-btn bph-btn-ghost" data-bph-close>Close</button>
        </div>
      </div>
      ${list.length ? list.map((n) => `<div class="bph-agr-section" style="opacity:${n.isRead ? 0.72 : 1}"><h5>${esc(n.title)}</h5><p>${esc(n.body)}</p></div>`).join('') : '<div class="bph-empty"><h4>No notifications yet</h4><p>Status updates, proposals, and agreement alerts appear here.</p></div>'}
    `);
    document.getElementById('bph-notif-read')?.addEventListener('click', async () => {
      await api('/notifications/read', { method: 'POST' });
      toast('Notifications marked read.');
      closeModal();
      await loadAndRender();
    });
  }

  function renderFilterBar() {
    const f = state.filters;
    return `
      <div class="bph-filters">
        <div class="bph-field"><label>Platform</label>
          <select id="bph-f-plat" class="bph-select">
            <option value="ALL">All Platforms</option>
            ${PLATFORMS.map((p) => `<option value="${p}" ${f.platform === p ? 'selected' : ''}>${p}</option>`).join('')}
          </select>
        </div>
        <div class="bph-field"><label>City</label><input id="bph-f-city" class="bph-input" value="${esc(f.city)}" placeholder="e.g. Mumbai"></div>
        <div class="bph-field"><label>Max Budget (₹)</label><input id="bph-f-budget" class="bph-input" type="number" value="${esc(f.budgetMax)}" placeholder="Any"></div>
        <div class="bph-field"><label>Deadline Before</label><input id="bph-f-deadline" class="bph-input" type="date" value="${esc(f.deadlineBefore)}"></div>
        <div class="bph-field"><label>Status</label>
          <select id="bph-f-status" class="bph-select">
            <option value="ALL">All Statuses</option>
            ${STATUS_STEPS.map(([c, l]) => `<option value="${c}" ${f.status === c ? 'selected' : ''}>${l}</option>`).join('')}
            <option value="CANCELLED" ${f.status === 'CANCELLED' ? 'selected' : ''}>Cancelled</option>
            <option value="DISPUTED" ${f.status === 'DISPUTED' ? 'selected' : ''}>Disputed</option>
          </select>
        </div>
        <div class="bph-field"><button type="button" class="bph-btn" id="bph-f-apply">Apply Filters</button></div>
      </div>`;
  }

  function renderPostRequestTab() {
    const editing = state.editingId ? state.requests.find((r) => r.id === state.editingId) : null;
    const selPlats = new Set(editing?.platforms || ['Instagram', 'YouTube']);
    const selDelivs = new Set(editing?.deliverables || ['Video Ad', 'Reel']);
    const imgs = state.uploadedImages.length ? state.uploadedImages : (editing?.productImages || []);

    return `
      <div class="bph-card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;flex-wrap:wrap;gap:8px;">
          <h3 style="margin:0;">${editing ? 'Edit Promotion Request #' + editing.id : 'Create Promotion Request'}</h3>
          ${editing ? `<button type="button" class="bph-btn bph-btn-ghost" id="bph-cancel-edit">New Request</button>` : ''}
        </div>
        <form id="bph-req-form">
          <div class="bph-grid-2">
            <div class="bph-field"><label>Product Name *</label><input name="productName" class="bph-input" required value="${esc(editing?.productName || '')}" placeholder="e.g. GlowSerum Vitamin C"></div>
            <div class="bph-field"><label>Brand Name</label><input name="brandName" class="bph-input" value="${esc(editing?.brandName || '')}" placeholder="Your brand name"></div>
            <div class="bph-field"><label>Target Audience</label><input name="targetAudience" class="bph-input" value="${esc(editing?.targetAudience || '')}" placeholder="e.g. Women 20-35, urban India"></div>
            <div class="bph-field"><label>City</label><input name="city" class="bph-input" value="${esc(editing?.city || '')}" placeholder="e.g. Bengaluru"></div>
            <div class="bph-field"><label>Budget Min (₹)</label><input name="budgetMin" type="number" class="bph-input" value="${esc(editing?.budgetMin ?? '')}" placeholder="50000"></div>
            <div class="bph-field"><label>Budget Max (₹)</label><input name="budgetMax" type="number" class="bph-input" value="${esc(editing?.budgetMax ?? '')}" placeholder="200000"></div>
            <div class="bph-field"><label>Deadline</label><input name="deadline" type="date" class="bph-input" value="${esc(editing?.deadline || '')}"></div>
            <div class="bph-field"><label>Reference Links (comma separated)</label><input name="referenceLinks" class="bph-input" value="${esc((editing?.referenceLinks || []).join(', '))}" placeholder="https://..."></div>
          </div>
          <div class="bph-field"><label>Key Message</label><textarea name="keyMessage" class="bph-textarea" placeholder="Core product message and value proposition...">${esc(editing?.keyMessage || '')}</textarea></div>
          <div class="bph-field">
            <label>Platforms</label>
            <div class="bph-chips">
              ${PLATFORMS.map((p) => `<label class="bph-chip bph-chip-toggle"><input type="checkbox" name="platforms" value="${p}" ${selPlats.has(p) ? 'checked' : ''}>${p}</label>`).join('')}
            </div>
          </div>
          <div class="bph-field">
            <label>Required Deliverables</label>
            <div class="bph-chips">
              ${DELIVERABLES.map((d) => `<label class="bph-chip bph-chip-toggle"><input type="checkbox" name="deliverables" value="${d}" ${selDelivs.has(d) ? 'checked' : ''}>${d}</label>`).join('')}
            </div>
          </div>
          <div class="bph-field">
            <label>Product Images (upload or paste URL)</label>
            <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
              <input id="bph-img-file" type="file" accept="image/*" class="bph-input" style="max-width:260px;">
              <input id="bph-img-url" class="bph-input" style="flex:1;min-width:180px;" placeholder="Or paste image URL and click Add">
              <button type="button" class="bph-btn bph-btn-ghost" id="bph-img-add">Add URL</button>
            </div>
            <div id="bph-img-preview" class="bph-img-strip">${imgs.map((u) => `<img src="${esc(u)}" alt="Product">`).join('')}</div>
          </div>
          <div class="bph-field"><label>Notes</label><textarea name="notes" class="bph-textarea" placeholder="Any extra instructions for production houses...">${esc(editing?.notes || '')}</textarea></div>
          <div class="bph-actions">
            <button type="submit" data-publish="false" class="bph-btn bph-btn-ghost">Save as Draft</button>
            <button type="submit" data-publish="true" class="bph-btn">Publish to Marketplace</button>
          </div>
        </form>
      </div>

      <h3 style="margin:18px 0 10px;">Your Promotion Requests</h3>
      ${renderFilterBar()}
      ${state.requests.length ? `<div class="bph-cards-grid">${state.requests.map((r) => `
        <div class="bph-card" style="margin:0;">
          <div style="display:flex;justify-content:space-between;gap:8px;align-items:flex-start;">
            <div>
              <strong>${esc(r.productName)}</strong>
              <div style="font-size:0.78rem;color:#64748b;">#${r.id} · ${esc(r.city || 'Any city')} · ${esc(r.budgetRangeLabel || 'Open budget')}</div>
            </div>
            <span class="${pillClass(r.status)}">${esc(r.statusLabel)}</span>
          </div>
          <div class="bph-chips" style="margin-top:8px;">
            ${(r.platforms || []).map((p) => `<span class="bph-chip">${esc(p)}</span>`).join('')}
          </div>
          <div style="font-size:0.78rem;color:#64748b;margin-top:8px;">Deliverables: ${esc((r.deliverables || []).join(', ') || '—')} · Proposals: <b>${r.proposalCount || 0}</b></div>
          <div class="bph-actions">
            ${r.stageIndex < 5 ? `<button type="button" class="bph-btn bph-btn-ghost" data-edit="${r.id}">Edit</button>` : ''}
            ${r.status === 'DRAFT' ? `<button type="button" class="bph-btn" data-pub="${r.id}">Publish</button>` : ''}
            <button type="button" class="bph-btn bph-btn-ghost" data-chat="${r.id}" data-title="${esc(r.productName)}">Chat ${r.unreadCount ? `(${r.unreadCount})` : ''}</button>
          </div>
        </div>`).join('')}</div>` : '<div class="bph-empty"><h4>No Promotion Requests yet</h4><p>Create your first product Promotion Request above to publish or invite production houses.</p></div>'}
    `;
  }

  function renderInviteTab() {
    const openReqs = state.requests.filter((r) => r.stageIndex < 5 && r.status !== 'CANCELLED');
    return `
      <div class="bph-card">
        <div class="bph-filters" style="margin-bottom:0;">
          <div class="bph-field"><label>Search Production Houses</label><input id="bph-ph-q" class="bph-input" placeholder="Name or specialty"></div>
          <div class="bph-field"><label>City</label><input id="bph-ph-city" class="bph-input" placeholder="e.g. Mumbai"></div>
          <div class="bph-field"><button type="button" class="bph-btn" id="bph-ph-search">Search</button></div>
        </div>
      </div>
      ${state.productionHouses.length ? `<div class="bph-cards-grid">${state.productionHouses.map((ph) => `
        <div class="bph-card" style="margin:0;">
          <div style="display:flex;justify-content:space-between;gap:8px;">
            <div>
              <strong>${esc(ph.companyName)}</strong>
              <div style="font-size:0.78rem;color:#64748b;">${esc(ph.city || '')}${ph.state ? ', ' + esc(ph.state) : ''} · ${esc(ph.companyType || 'Studio')}</div>
            </div>
            ${ph.verifiedBadge ? '<span class="bph-pill bph-pill-green">Verified</span>' : ''}
          </div>
          <p style="font-size:0.82rem;color:#64748b;margin:8px 0;">${esc((ph.description || 'Registered production house ready for brand product promotions.').slice(0, 140))}</p>
          <div style="font-size:0.76rem;color:#64748b;">Portfolio items: <b>${ph.portfolioCount || 0}</b></div>
          ${openReqs.length ? `
          <div class="bph-actions" style="flex-direction:column;align-items:stretch;">
            <select class="bph-select" data-inv-req="${ph.id}">
              ${openReqs.map((r) => `<option value="${r.id}">#${r.id} — ${esc(r.productName)}</option>`).join('')}
            </select>
            <button type="button" class="bph-btn" data-invite-ph="${ph.id}">Send Invitation</button>
          </div>` : `<div style="font-size:0.76rem;color:#b45309;margin-top:8px;">Create a Promotion Request first to invite.</div>`}
        </div>`).join('')}</div>` : '<div class="bph-empty"><h4>No production houses found</h4><p>Try clearing filters to browse all registered production houses.</p></div>'}
    `;
  }

  function renderProposalsTab() {
    if (!state.proposals.length) {
      return '<div class="bph-empty"><h4>No proposals received yet</h4><p>Publish a Promotion Request or invite production houses to start comparing proposals.</p></div>';
    }
    return `
      <div class="bph-card bph-table-wrap">
        <table class="bph-table">
          <thead><tr><th>Product / Request</th><th>Production House</th><th>Concept</th><th>Quotation &amp; Terms</th><th>Status</th><th>Actions</th></tr></thead>
          <tbody>
            ${state.proposals.map((p) => `
              <tr>
                <td><strong>${esc(p.productName || 'Request #' + p.requestId)}</strong><div style="font-size:0.75rem;color:#64748b;">${esc(p.city || '')}</div></td>
                <td><strong>${esc(p.productionHouseName)}</strong><div style="font-size:0.75rem;color:#64748b;">${esc(p.teamDetails || '')}</div></td>
                <td style="max-width:240px;">${esc(p.conceptDescription)}</td>
                <td>
                  <strong>${money(p.quotation)}</strong>
                  ${p.counterQuotation ? `<div style="font-size:0.74rem;color:#b45309;">Counter: ${money(p.counterQuotation)}</div>` : ''}
                  <div style="font-size:0.74rem;color:#64748b;">Timeline: ${esc(p.timeline || '—')} · Revisions: ${p.revisionsIncluded ?? 2}</div>
                  ${p.validityDate ? `<div style="font-size:0.72rem;color:#64748b;">Valid till ${esc(p.validityDate)}</div>` : ''}
                </td>
                <td><span class="${pillClass(p.status)}">${esc(p.status.replace(/_/g, ' '))}</span></td>
                <td>
                  <div class="bph-actions" style="margin:0;">
                    <button type="button" class="bph-btn bph-btn-ghost" data-chat="${p.requestId}" data-title="${esc(p.productName)}">Chat</button>
                    ${!['ACCEPTED', 'DECLINED'].includes(p.status) ? `
                      <button type="button" class="bph-btn bph-btn-warn" data-prop-act="SHORTLIST" data-prop-id="${p.id}">Shortlist</button>
                      <button type="button" class="bph-btn bph-btn-ghost" data-prop-act="COUNTER" data-prop-id="${p.id}">Counter</button>
                      <button type="button" class="bph-btn" data-prop-act="ACCEPT" data-prop-id="${p.id}">Accept</button>
                      <button type="button" class="bph-btn bph-btn-danger" data-prop-act="DECLINE" data-prop-id="${p.id}">Decline</button>
                    ` : ''}
                  </div>
                </td>
              </tr>`).join('')}
          </tbody>
        </table>
      </div>`;
  }

  function openOfferSponsorshipModal(proj) {
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;margin-bottom:12px;">
        <h3 style="margin:0;">Offer Sponsorship — ${esc(proj.projectTitle)}</h3>
        <button type="button" class="bph-btn bph-btn-ghost" data-bph-close>Close</button>
      </div>
      <div style="font-size:0.82rem;color:#64748b;margin-bottom:12px;">
        Production House: <strong>${esc(proj.productionHouseName)}</strong> · ${esc(proj.projectType || 'Movie')} · ${esc(proj.projectLanguage || '')}
        ${proj.productPlacementOpportunity ? `<div style="margin-top:6px;">Placement Opportunity: ${esc(proj.productPlacementOpportunity)}</div>` : ''}
      </div>
      <form id="bph-offer-spons-form">
        <div class="bph-grid-2">
          <div class="bph-field">
            <label>Sponsorship Tier</label>
            <select name="sponsorshipTier" class="bph-select">
              ${['Title Sponsor', 'Associate Sponsor', 'Product Placement', 'Co-Branding'].map((t) => `<option value="${t}" ${proj.sponsorshipTier === t ? 'selected' : ''}>${t}</option>`).join('')}
            </select>
          </div>
          <div class="bph-field">
            <label>Sponsorship Amount (₹) *</label>
            <input name="offeredAmount" type="number" min="1" required class="bph-input" value="${esc(proj.sponsorshipTargetBudget ?? '')}" placeholder="e.g., 500000">
          </div>
        </div>
        <div class="bph-field">
          <label>Product Promotion Brief *</label>
          <textarea name="promotionBrief" required class="bph-textarea" placeholder="Describe your product, brand placement expectations, key scenes, and promotional tie-in..."></textarea>
        </div>
        <div class="bph-actions">
          <button type="submit" class="bph-btn">Send Sponsorship Offer</button>
        </div>
      </form>
    `);
    document.getElementById('bph-offer-spons-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      try {
        await api(`/production-projects/${proj.id}/offer`, {
          method: 'POST',
          body: JSON.stringify({
            sponsorshipTier: fd.get('sponsorshipTier'),
            offeredAmount: fd.get('offeredAmount'),
            promotionBrief: fd.get('promotionBrief')
          })
        });
        toast('Sponsorship offer sent! Status: PENDING.');
        closeModal();
        await loadAndRender();
      } catch (err) { toast(err.message); }
    });
  }

  function renderProductionProjectsTab() {
    const directPitches = (state.sponsorshipOffers || []).filter((o) => o.initiatedBy === 'PRODUCTION_HOUSE');
    return `
      ${directPitches.length ? `
        <div class="bph-card" style="border-color:rgba(245,158,11,0.4);">
          <h3 style="margin:0 0 10px;">Direct Sponsorship Pitches Sent to You (${directPitches.length})</h3>
          <div class="bph-cards-grid">
            ${directPitches.map((o) => `
              <div class="bph-card" style="margin:0;">
                <div style="display:flex;justify-content:space-between;gap:8px;">
                  <div>
                    <strong>${esc(o.projectTitle)}</strong>
                    <div style="font-size:0.78rem;color:#64748b;">From: ${esc(o.productionHouseName)} · ${esc(o.sponsorshipTier || 'Sponsor')}</div>
                  </div>
                  <span class="${pillClass(o.status)}">${esc(o.status)}</span>
                </div>
                <p style="font-size:0.82rem;margin:8px 0;">${esc(o.promotionBrief || '')}</p>
                <div style="font-size:0.8rem;">Target Budget: <strong>${money(o.offeredAmount)}</strong></div>
                ${o.status === 'PENDING' ? `
                  <div class="bph-actions">
                    <button type="button" class="bph-btn" data-spo-brand-act="ACCEPT" data-spo-id="${o.id}">Accept Pitch</button>
                    <button type="button" class="bph-btn bph-btn-danger" data-spo-brand-act="DECLINE" data-spo-id="${o.id}">Decline</button>
                  </div>` : ''}
              </div>`).join('')}
          </div>
        </div>` : ''}

      <h3 style="margin:6px 0 10px;">Upcoming Movie Projects Open for Sponsorship</h3>
      ${state.productionProjects.length ? `<div class="bph-cards-grid">${state.productionProjects.map((p) => `
        <div class="bph-card" style="margin:0;">
          ${p.posterUrl ? `<img src="${esc(p.posterUrl)}" alt="${esc(p.projectTitle)}" style="width:100%;height:150px;object-fit:cover;border-radius:10px;margin-bottom:10px;">` : ''}
          <div style="display:flex;justify-content:space-between;gap:8px;align-items:flex-start;">
            <div>
              <strong>${esc(p.projectTitle)}</strong>
              <div style="font-size:0.78rem;color:#64748b;">${esc(p.productionHouseName)} · ${esc(p.projectType || 'Movie')} · ${esc(p.genre || '')} · ${esc(p.projectLanguage || '')}</div>
            </div>
            ${p.offerStatus && p.offerStatus !== 'NONE' ? `<span class="${pillClass(p.offerStatus)}">${esc(p.offerStatus)}</span>` : `<span class="bph-pill bph-pill-amber">${esc(p.sponsorshipTier || 'Sponsor')}</span>`}
          </div>
          <p style="font-size:0.82rem;margin:8px 0;color:#475569;">${esc(p.productPlacementOpportunity || p.logline || 'Upcoming production open for brand sponsorship.')}</p>
          <div style="font-size:0.8rem;">
            Target Budget: <strong>${p.sponsorshipTargetBudget ? money(p.sponsorshipTargetBudget) : 'Open'}</strong>
            ${p.expectedTimeline ? ` · ${esc(p.expectedTimeline)}` : ''}
          </div>
          <div class="bph-actions">
            ${p.offerStatus === 'ACCEPTED'
              ? `<span class="bph-pill bph-pill-green">Sponsorship Accepted (${money(p.offerAmount)})</span>`
              : p.offerStatus === 'PENDING' && p.offerInitiatedBy === 'BRAND'
                ? `<span class="bph-pill bph-pill-amber">Offer Pending (${money(p.offerAmount)})</span>`
                : `<button type="button" class="bph-btn" data-offer-proj="${p.id}">Offer Sponsorship</button>`}
          </div>
        </div>`).join('')}</div>` : '<div class="bph-empty"><h4>No upcoming projects published for sponsorship yet</h4><p>Production Houses can publish upcoming movie projects or pitch your brand directly from My Movie Projects.</p></div>'}
    `;
  }

  function renderPitchesTab() {
    if (!state.pitches.length) {
      return '<div class="bph-empty"><h4>No incoming pitches yet</h4><p>Production houses can send product promotion pitches directly to your brand here.</p></div>';
    }
    return `<div class="bph-cards-grid">${state.pitches.map((p) => `
      <div class="bph-card" style="margin:0;">
        <div style="display:flex;justify-content:space-between;gap:8px;">
          <div>
            <strong>${esc(p.productName)}</strong>
            <div style="font-size:0.78rem;color:#64748b;">From: ${esc(p.productionHouseName)} · ${esc(p.city || '')}</div>
          </div>
          <span class="${pillClass(p.status)}">${esc(p.status.replace(/_/g, ' '))}</span>
        </div>
        <p style="font-size:0.83rem;margin:8px 0;">${esc(p.conceptDescription || p.keyMessage || '')}</p>
        <div style="font-size:0.8rem;">Proposed Budget: <strong>${money(p.proposedBudget)}</strong>${p.counterOfferBudget ? ` · Counter: <strong>${money(p.counterOfferBudget)}</strong>` : ''}</div>
        <div class="bph-chips" style="margin-top:8px;">${(p.platforms || []).map((x) => `<span class="bph-chip">${esc(x)}</span>`).join('')}</div>
        <div class="bph-actions">
          ${p.convertedRequestId ? `<button type="button" class="bph-btn bph-btn-ghost" data-agr="${p.convertedRequestId}">Open Agreement (#${p.convertedRequestId})</button>` : ''}
          ${['SUBMITTED', 'COUNTER_OFFERED'].includes(p.status) ? `
            <button type="button" class="bph-btn" data-pitch-act="ACCEPT" data-pitch-id="${p.id}">Accept → Create Request</button>
            <button type="button" class="bph-btn bph-btn-warn" data-pitch-act="COUNTER" data-pitch-id="${p.id}">Counter-Offer</button>
            <button type="button" class="bph-btn bph-btn-danger" data-pitch-act="DECLINE" data-pitch-id="${p.id}">Decline</button>
          ` : ''}
        </div>
      </div>`).join('')}</div>`;
  }

  function renderActiveTab() {
    const active = state.requests.filter((r) => r.acceptedProductionHouseId || r.stageIndex >= 4);
    if (!active.length) {
      return '<div class="bph-empty"><h4>No active promotions yet</h4><p>Accept a proposal or incoming pitch to start the agreement and production workflow.</p></div>';
    }
    return active.map((r) => `
      <div class="bph-card">
        <div style="display:flex;justify-content:space-between;gap:10px;flex-wrap:wrap;align-items:flex-start;">
          <div>
            <h3 style="margin:0;">${esc(r.productName)} <span style="font-size:0.82rem;color:#64748b;font-weight:500;">#${r.id}</span></h3>
            <div style="font-size:0.8rem;color:#64748b;margin-top:3px;">
              Production House: <strong>${esc(r.acceptedProductionHouseName || '—')}</strong> ·
              Agreed: <strong>${money(r.agreedAmount || r.budgetMax)}</strong> ·
              Initiated by: ${esc(r.initiatedBy)}
            </div>
          </div>
          <span class="${pillClass(r.status)}">${esc(r.statusLabel)}</span>
        </div>
        ${renderStepper(r.status, r.stageIndex)}
        <div class="bph-actions">
          <button type="button" class="bph-btn bph-btn-ghost" data-agr="${r.id}">View Agreement</button>
          ${r.status === 'AGREEMENT_SIGNED' ? `<button type="button" class="bph-btn bph-btn-rzp" data-pay-adv="${r.id}" data-pay-amt="${Math.round(Number(r.agreedAmount || r.budgetMax || 0) * 0.30)}" data-pay-name="${esc(r.productName)}">Pay Advance with Razorpay (30%)</button>` : ''}
          <button type="button" class="bph-btn bph-btn-ghost" data-chat="${r.id}" data-title="${esc(r.productName)}">Chat ${r.unreadCount ? `(${r.unreadCount})` : ''}</button>
          ${r.status === 'COMPLETED' ? `<button type="button" class="bph-btn" data-rate="${r.id}">Rate Production House</button>` : ''}
          ${!['COMPLETED', 'CANCELLED'].includes(r.status) ? `
            <button type="button" class="bph-btn bph-btn-warn" data-special="DISPUTE" data-req="${r.id}">Dispute</button>
            <button type="button" class="bph-btn bph-btn-danger" data-special="CANCEL" data-req="${r.id}">Cancel</button>
          ` : ''}
        </div>
      </div>`).join('');
  }

  function renderAgreementsTab() {
    if (!state.agreements.length) {
      return '<div class="bph-empty"><h4>No agreements generated yet</h4><p>Once you accept a proposal or pitch, a complete 8-section digital agreement is auto-generated here.</p></div>';
    }
    return `<div class="bph-cards-grid">${state.agreements.map((a) => `
      <div class="bph-card" style="margin:0;">
        <div style="display:flex;justify-content:space-between;gap:8px;">
          <div>
            <strong>${esc(a.productName)} (v${a.version})</strong>
            <div style="font-size:0.78rem;color:#64748b;">${esc(a.productionHouseName || '—')} · ${money(a.totalPrice)}</div>
          </div>
          <span class="${pillClass(a.status)}">${esc(a.status.replace(/_/g, ' '))}</span>
        </div>
        <div style="font-size:0.78rem;margin-top:8px;">
          Brand: <b>${a.brandAccepted ? 'Accepted' : 'Pending'}</b> ·
          Production House: <b>${a.phAccepted ? 'Accepted' : 'Pending'}</b>
        </div>
        <div class="bph-actions">
          <button type="button" class="bph-btn" data-agr="${a.requestId}">${a.brandAccepted ? 'View Agreement' : 'Review & Accept'}</button>
          <button type="button" class="bph-btn bph-btn-ghost" data-agr-dl-id="${a.id}">Download</button>
        </div>
      </div>`).join('')}</div>`;
  }

  async function payMilestoneWithRazorpay(milestoneId, amountInr, label) {
    const amt = Math.max(1, Math.round(Number(amountInr || 0)));
    if (!window.EWRazorpay || typeof window.EWRazorpay.checkout !== 'function') {
      toast('Razorpay checkout script is not loaded. Refresh and try again.');
      return;
    }
    try {
      await window.EWRazorpay.checkout({
        amount: amt,
        currency: 'INR',
        moduleType: 'BPH_MILESTONE',
        referenceId: Number(milestoneId),
        description: label || `Milestone Payment #${milestoneId}`,
        onSuccess: async (verifyRes) => {
          const payRef = verifyRes?.paymentId || verifyRes?.razorpayPaymentId || ('RZP-MS-' + Date.now());
          await api(`/milestones/${milestoneId}/APPROVE`, {
            method: 'POST',
            body: JSON.stringify({ feedback: 'Approved and paid via Razorpay.', paymentRef: payRef })
          });
          toast(`Razorpay payment verified (${payRef})! Milestone approved & released.`);
          await loadAndRender();
        }
      });
    } catch (err) {
      if (!err?.cancelled) toast(err?.message || 'Razorpay payment failed.');
    }
  }

  function openFilePreviewModal(url, label) {
    const cleanUrl = String(url || '').trim();
    if (!cleanUrl) return;
    const lower = cleanUrl.split('?')[0].toLowerCase();
    let previewHtml = '';
    if (/\.(png|jpe?g|gif|webp|svg|bmp)$/.test(lower)) {
      previewHtml = `<img src="${esc(cleanUrl)}" alt="${esc(label)}" style="max-width:100%;max-height:70vh;border-radius:10px;display:block;margin:0 auto;">`;
    } else if (/\.(mp4|webm|ogg|mov|m4v)$/.test(lower)) {
      previewHtml = `<video src="${esc(cleanUrl)}" controls autoplay style="width:100%;max-height:70vh;border-radius:10px;background:#000;"></video>`;
    } else if (/\.pdf$/.test(lower)) {
      previewHtml = `<iframe src="${esc(cleanUrl)}" title="${esc(label)}" style="width:100%;height:70vh;border:1px solid #e2e8f0;border-radius:10px;background:#fff;"></iframe>`;
    } else {
      previewHtml = `<iframe src="${esc(cleanUrl)}" title="${esc(label)}" style="width:100%;height:65vh;border:1px solid #e2e8f0;border-radius:10px;background:#fff;"></iframe>
        <div style="font-size:0.78rem;color:#64748b;margin-top:8px;text-align:center;">If this external link blocks embedded viewing, click <b>Open in New Tab</b> below.</div>`;
    }
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;margin-bottom:12px;">
        <h3 style="margin:0;">${esc(label || 'Preview Deliverable')}</h3>
        <div class="bph-actions" style="margin:0;">
          <a class="bph-btn bph-btn-ghost" href="${esc(cleanUrl)}" target="_blank" rel="noopener">Open in New Tab</a>
          <a class="bph-btn" href="${esc(cleanUrl)}" download target="_blank" rel="noopener">Download</a>
          <button type="button" class="bph-btn bph-btn-ghost" data-bph-close>Close</button>
        </div>
      </div>
      <div>${previewHtml}</div>
    `);
  }

  function renderDeliveredWorkTab() {
    const items = state.payments.filter((m) => !m.advanceMilestone);
    if (!items.length) {
      return '<div class="bph-empty"><h4>No deliverables yet</h4><p>Uploaded milestone drafts and final files from production houses will appear here for review.</p></div>';
    }
    return items.map((m) => `
      <div class="bph-card">
        <div style="display:flex;justify-content:space-between;gap:8px;flex-wrap:wrap;">
          <div>
            <strong>${esc(m.productName)} — ${esc(m.title)}</strong>
            <div style="font-size:0.78rem;color:#64748b;">${esc(m.productionHouseName || '—')} · ${money(m.amount)} (${m.percentage}%) · Revisions used: ${m.revisionCount || 0}</div>
          </div>
          <span class="${pillClass(m.status)}">${esc(m.status.replace(/_/g, ' '))}</span>
        </div>
        ${m.draftUrl ? `
          <div style="margin-top:10px;display:flex;align-items:center;gap:8px;flex-wrap:wrap;font-size:0.82rem;">
            <strong>Draft:</strong>
            <button type="button" class="bph-btn bph-btn-ghost" data-preview-url="${esc(m.draftUrl)}" data-preview-label="${esc(m.productName + ' — ' + m.title + ' (Draft)')}">View</button>
            <a class="bph-btn bph-btn-ghost" href="${esc(m.draftUrl)}" download target="_blank" rel="noopener">Download</a>
            ${m.draftNotes ? `<span style="color:#64748b;">${esc(m.draftNotes)}</span>` : ''}
          </div>` : ''}
        ${m.finalFileUrl ? `
          <div style="margin-top:8px;display:flex;align-items:center;gap:8px;flex-wrap:wrap;font-size:0.82rem;">
            <strong>Final File:</strong>
            <button type="button" class="bph-btn" data-preview-url="${esc(m.finalFileUrl)}" data-preview-label="${esc(m.productName + ' — ' + m.title + ' (Final)')}">View</button>
            <a class="bph-btn bph-btn-ghost" href="${esc(m.finalFileUrl)}" download target="_blank" rel="noopener">Download</a>
            ${m.finalNotes ? `<span style="color:#64748b;">${esc(m.finalNotes)}</span>` : ''}
          </div>` : ''}
        ${m.brandFeedback ? `<div style="margin-top:6px;font-size:0.8rem;color:#64748b;">Feedback: ${esc(m.brandFeedback)}</div>` : ''}
        ${['DRAFT_SUBMITTED', 'FINAL_DELIVERED'].includes(m.status) ? `
          <div class="bph-actions">
            <button type="button" class="bph-btn bph-btn-rzp" data-ms-rzp="${m.id}" data-ms-amt="${Math.round(Number(m.amount || 0))}" data-ms-label="${esc(m.productName + ' — ' + m.title)}">Approve &amp; Pay with Razorpay (${money(m.amount)})</button>
            <button type="button" class="bph-btn bph-btn-warn" data-ms-act="REQUEST_CHANGES" data-ms-id="${m.id}">Request Changes</button>
          </div>` : ''}
      </div>`).join('');
  }

  function renderPaymentsTab() {
    if (!state.payments.length) {
      return '<div class="bph-empty"><h4>No milestone payments yet</h4><p>Milestone schedules are auto-generated from each accepted proposal.</p></div>';
    }
    return `
      <div class="bph-card bph-table-wrap">
        <table class="bph-table">
          <thead><tr><th>Product</th><th>Production House</th><th>Milestone</th><th>Amount</th><th>Status</th><th>Ref</th><th>Action</th></tr></thead>
          <tbody>
            ${state.payments.map((m) => `
              <tr>
                <td>${esc(m.productName)}</td>
                <td>${esc(m.productionHouseName || '—')}</td>
                <td>${esc(m.title)} (${m.percentage}%)</td>
                <td><strong>${money(m.amount)}</strong></td>
                <td><span class="${pillClass(m.status)}">${esc(m.status.replace(/_/g, ' '))}</span></td>
                <td>${esc(m.paymentRef || '—')}</td>
                <td>
                  ${m.advanceMilestone && m.status === 'PENDING' && m.requestStatus === 'AGREEMENT_SIGNED'
                    ? `<button type="button" class="bph-btn bph-btn-rzp" data-pay-adv="${m.requestId}" data-pay-amt="${Math.round(Number(m.amount || 0))}" data-pay-name="${esc(m.productName)}">Pay with Razorpay</button>`
                    : (!m.advanceMilestone && ['DRAFT_SUBMITTED', 'FINAL_DELIVERED'].includes(m.status)
                        ? `<button type="button" class="bph-btn bph-btn-rzp" data-ms-rzp="${m.id}" data-ms-amt="${Math.round(Number(m.amount || 0))}" data-ms-label="${esc(m.productName + ' — ' + m.title)}">Pay with Razorpay</button>`
                        : '—')}
                </td>
              </tr>`).join('')}
          </tbody>
        </table>
      </div>`;
  }

  async function loadTabData() {
    const [summary, offers] = await Promise.all([
      api('/summary').catch(() => ({})),
      api('/sponsorship-offers').catch(() => [])
    ]);
    state.summary = summary;
    state.sponsorshipOffers = Array.isArray(offers) ? offers : [];
    const q = new URLSearchParams();
    Object.entries(state.filters).forEach(([k, v]) => { if (v && v !== 'ALL') q.set(k, v); });
    const qs = q.toString() ? '?' + q.toString() : '';

    if (['post-request', 'active', 'invite'].includes(state.tab)) {
      state.requests = await api('/requests' + qs).catch(() => []);
    }
    if (state.tab === 'invite') {
      const phQ = document.getElementById('bph-ph-q')?.value || '';
      const phC = document.getElementById('bph-ph-city')?.value || '';
      state.productionHouses = await api(`/production-houses?q=${encodeURIComponent(phQ)}&city=${encodeURIComponent(phC)}`).catch(() => []);
    }
    if (state.tab === 'proposals') state.proposals = await api('/proposals').catch(() => []);
    if (state.tab === 'pitches') state.pitches = await api('/pitches').catch(() => []);
    if (state.tab === 'production-projects') {
      state.productionProjects = await api('/production-projects').catch(() => []);
    }
    if (state.tab === 'agreements') state.agreements = await api('/agreements').catch(() => []);
    if (['delivered', 'payments'].includes(state.tab)) state.payments = await api('/payments').catch(() => []);
  }

  function renderBody() {
    switch (state.tab) {
      case 'post-request': return renderPostRequestTab();
      case 'invite': return renderInviteTab();
      case 'proposals': return renderProposalsTab();
      case 'pitches': return renderPitchesTab();
      case 'production-projects': return renderProductionProjectsTab();
      case 'active': return renderActiveTab();
      case 'agreements': return renderAgreementsTab();
      case 'delivered': return renderDeliveredWorkTab();
      case 'payments': return renderPaymentsTab();
      default: return renderPostRequestTab();
    }
  }

  async function loadAndRender() {
    const root = document.getElementById('bph-brand-root');
    if (!root || !state.brandId) return;
    await loadTabData();
    const s = state.summary || {};
    const tabs = [
      ['post-request', 'Post Request', null],
      ['invite', 'Invite Production House', null],
      ['proposals', 'Proposals', s.proposals || 0],
      ['pitches', 'Pitches', s.pendingPitches || 0],
      ['production-projects', 'Production Projects', (state.sponsorshipOffers || []).filter((o) => o.initiatedBy === 'PRODUCTION_HOUSE' && o.status === 'PENDING').length],
      ['active', 'Active Promotions', s.activePromotions || 0],
      ['agreements', 'Agreements', s.pendingAgreements || 0],
      ['delivered', 'Delivered Work', null],
      ['payments', 'Payments', null]
    ];

    root.innerHTML = `
      <div class="bph-header">
        <div>
          <h2>Promotion — Production House Collaboration</h2>
          <p>One product, one production house, one set of deliverables — from brief and auto-generated agreement to final delivery.</p>
        </div>
        <button type="button" class="bph-btn bph-btn-ghost" id="bph-notif-btn">
          Notifications ${s.unreadNotifications ? `<span class="bph-badge">${s.unreadNotifications}</span>` : ''}
        </button>
      </div>
      <div class="bph-kpis">
        <div class="bph-kpi"><div class="bph-kpi-label">Promotion Requests</div><div class="bph-kpi-val">${s.totalRequests || 0}</div></div>
        <div class="bph-kpi"><div class="bph-kpi-label">Proposals</div><div class="bph-kpi-val">${s.proposals || 0}</div></div>
        <div class="bph-kpi"><div class="bph-kpi-label">Incoming Pitches</div><div class="bph-kpi-val">${s.pendingPitches || 0}</div></div>
        <div class="bph-kpi"><div class="bph-kpi-label">Pending Agreements</div><div class="bph-kpi-val">${s.pendingAgreements || 0}</div></div>
      </div>
      <div class="bph-subtabs">
        ${tabs.map(([id, label, badge]) => `
          <button type="button" class="bph-tab ${state.tab === id ? 'active' : ''}" data-bph-tab="${id}">
            ${esc(label)}${badge ? ` <span class="bph-badge">${badge}</span>` : ''}
          </button>`).join('')}
      </div>
      ${renderBody()}
    `;

    bindEvents(root);
  }

  function bindEvents(root) {
    root.querySelectorAll('[data-bph-tab]').forEach((b) => b.addEventListener('click', () => {
      state.tab = b.dataset.bphTab;
      loadAndRender();
    }));
    root.querySelector('#bph-notif-btn')?.addEventListener('click', openNotificationsModal);
    root.querySelector('#bph-cancel-edit')?.addEventListener('click', () => { state.editingId = null; state.uploadedImages = []; loadAndRender(); });

    root.querySelector('#bph-f-apply')?.addEventListener('click', () => {
      state.filters.platform = root.querySelector('#bph-f-plat').value;
      state.filters.city = root.querySelector('#bph-f-city').value.trim();
      state.filters.budgetMax = root.querySelector('#bph-f-budget').value.trim();
      state.filters.deadlineBefore = root.querySelector('#bph-f-deadline').value;
      state.filters.status = root.querySelector('#bph-f-status').value;
      loadAndRender();
    });

    root.querySelector('#bph-img-file')?.addEventListener('change', async (e) => {
      const file = e.target.files?.[0];
      if (!file) return;
      try {
        const url = await uploadFile(file);
        state.uploadedImages.push(url);
        const prev = root.querySelector('#bph-img-preview');
        if (prev) prev.innerHTML = state.uploadedImages.map((u) => `<img src="${esc(u)}" alt="Product">`).join('');
        toast('Image uploaded.');
      } catch (err) { toast(err.message); }
    });
    root.querySelector('#bph-img-add')?.addEventListener('click', () => {
      const inp = root.querySelector('#bph-img-url');
      const u = inp?.value.trim();
      if (!u) return;
      state.uploadedImages.push(u);
      inp.value = '';
      const prev = root.querySelector('#bph-img-preview');
      if (prev) prev.innerHTML = state.uploadedImages.map((x) => `<img src="${esc(x)}" alt="Product">`).join('');
    });

    let submitPublish = false;
    root.querySelectorAll('#bph-req-form button[type="submit"]').forEach((btn) => {
      btn.addEventListener('click', () => { submitPublish = btn.dataset.publish === 'true'; });
    });
    root.querySelector('#bph-req-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      const body = {
        productName: fd.get('productName'),
        brandName: fd.get('brandName'),
        targetAudience: fd.get('targetAudience'),
        city: fd.get('city'),
        budgetMin: fd.get('budgetMin') || null,
        budgetMax: fd.get('budgetMax') || null,
        deadline: fd.get('deadline') || null,
        keyMessage: fd.get('keyMessage'),
        notes: fd.get('notes'),
        platforms: fd.getAll('platforms'),
        deliverables: fd.getAll('deliverables'),
        referenceLinks: String(fd.get('referenceLinks') || '').split(',').map((s) => s.trim()).filter(Boolean),
        productImages: state.uploadedImages.length ? state.uploadedImages : undefined,
        publish: submitPublish
      };
      try {
        if (state.editingId) {
          await api(`/requests/${state.editingId}`, { method: 'PUT', body: JSON.stringify(body) });
          toast('Promotion Request updated.');
        } else {
          await api('/requests', { method: 'POST', body: JSON.stringify(body) });
          toast(submitPublish ? 'Published to marketplace!' : 'Saved as draft.');
        }
        state.editingId = null;
        state.uploadedImages = [];
        await loadAndRender();
      } catch (err) { toast(err.message); }
    });

    root.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', () => {
      state.editingId = Number(b.dataset.edit);
      const existing = state.requests.find((r) => r.id === state.editingId);
      state.uploadedImages = existing?.productImages ? [...existing.productImages] : [];
      loadAndRender();
      window.scrollTo({ top: 0, behavior: 'smooth' });
    }));

    root.querySelectorAll('[data-pub]').forEach((b) => b.addEventListener('click', async () => {
      try { await api(`/requests/${b.dataset.pub}/publish`, { method: 'POST' }); toast('Published to marketplace.'); await loadAndRender(); }
      catch (err) { toast(err.message); }
    }));

    root.querySelector('#bph-ph-search')?.addEventListener('click', loadAndRender);
    root.querySelectorAll('[data-invite-ph]').forEach((b) => b.addEventListener('click', async () => {
      const phId = Number(b.dataset.invitePh);
      const sel = root.querySelector(`[data-inv-req="${phId}"]`);
      const reqId = Number(sel?.value);
      if (!reqId) return;
      try {
        await api(`/requests/${reqId}/invite`, { method: 'POST', body: JSON.stringify({ productionHouseId: phId, message: 'We would love to collaborate on this product promotion.' }) });
        toast('Invitation sent.');
      } catch (err) { toast(err.message); }
    }));

    root.querySelectorAll('[data-prop-act]').forEach((b) => b.addEventListener('click', async () => {
      const act = b.dataset.propAct;
      const id = b.dataset.propId;
      let body = {};
      if (act === 'COUNTER') {
        const amt = prompt('Enter counter-offer quotation (₹):');
        if (!amt) return;
        const note = prompt('Optional note to production house:') || '';
        body = { counterQuotation: Number(amt), counterNote: note };
      }
      try {
        await api(`/proposals/${id}/${act}`, { method: 'POST', body: JSON.stringify(body) });
        toast(act === 'ACCEPT' ? 'Proposal accepted! Digital agreement auto-generated.' : 'Updated proposal.');
        if (act === 'ACCEPT') state.tab = 'agreements';
        await loadAndRender();
      } catch (err) { toast(err.message); }
    }));

    root.querySelectorAll('[data-pitch-act]').forEach((b) => b.addEventListener('click', async () => {
      const act = b.dataset.pitchAct;
      const id = b.dataset.pitchId;
      let body = {};
      if (act === 'COUNTER') {
        const amt = prompt('Enter counter-offer budget (₹):');
        if (!amt) return;
        const note = prompt('Counter-offer notes:') || '';
        body = { counterOfferBudget: Number(amt), counterOfferNotes: note };
      }
      try {
        const res = await api(`/pitches/${id}/${act}`, { method: 'POST', body: JSON.stringify(body) });
        toast(act === 'ACCEPT' ? 'Pitch accepted and converted into a Promotion Request!' : 'Pitch updated.');
        if (act === 'ACCEPT' && res.convertedRequestId) state.tab = 'agreements';
        await loadAndRender();
      } catch (err) { toast(err.message); }
    }));

    root.querySelectorAll('[data-agr]').forEach((b) => b.addEventListener('click', () => openAgreementModal(b.dataset.agr)));
    root.querySelectorAll('[data-agr-dl-id]').forEach((b) => b.addEventListener('click', () => {
      const agr = state.agreements.find((x) => String(x.id) === b.dataset.agrDlId);
      if (agr) downloadAgreementHtml(agr);
    }));

    root.querySelectorAll('[data-pay-adv]').forEach((b) => b.addEventListener('click', () => {
      payAdvanceWithRazorpay(b.dataset.payAdv, b.dataset.payAmt, b.dataset.payName);
    }));

    root.querySelectorAll('[data-ms-rzp]').forEach((b) => b.addEventListener('click', () => {
      payMilestoneWithRazorpay(b.dataset.msRzp, b.dataset.msAmt, b.dataset.msLabel);
    }));
    root.querySelectorAll('[data-ms-act]').forEach((b) => b.addEventListener('click', async () => {
      const act = b.dataset.msAct;
      let feedback = '';
      if (act === 'REQUEST_CHANGES') {
        feedback = prompt('Enter comments describing the changes needed:');
        if (!feedback) return;
      }
      try {
        await api(`/milestones/${b.dataset.msId}/${act}`, { method: 'POST', body: JSON.stringify({ feedback }) });
        toast(act === 'APPROVE' ? 'Approved and milestone payment released!' : 'Changes requested with comments.');
        await loadAndRender();
      } catch (err) { toast(err.message); }
    }));

    root.querySelectorAll('[data-special]').forEach((b) => b.addEventListener('click', async () => {
      const act = b.dataset.special;
      const reason = prompt(`Reason to ${act.toLowerCase()} this Promotion Request:`) || '';
      if (act === 'DISPUTE' && !reason) return;
      try {
        await api(`/requests/${b.dataset.req}/status/${act}`, { method: 'POST', body: JSON.stringify({ reason }) });
        toast(`Status updated to ${act}.`);
        await loadAndRender();
      } catch (err) { toast(err.message); }
    }));

    root.querySelectorAll('[data-rate]').forEach((b) => b.addEventListener('click', async () => {
      const rating = prompt('Rate the Production House (1 to 5):', '5');
      if (!rating) return;
      const comment = prompt('Share your review:') || '';
      try {
        await api(`/requests/${b.dataset.rate}/review`, { method: 'POST', body: JSON.stringify({ rating: Number(rating), comment }) });
        toast('Thank you for rating!');
      } catch (err) { toast(err.message); }
    }));

    root.querySelectorAll('[data-chat]').forEach((b) => b.addEventListener('click', () => openChatModal(b.dataset.chat, b.dataset.title)));
    root.querySelectorAll('[data-preview-url]').forEach((b) => b.addEventListener('click', () => openFilePreviewModal(b.dataset.previewUrl, b.dataset.previewLabel)));
    root.querySelectorAll('[data-offer-proj]').forEach((b) => b.addEventListener('click', () => {
      const proj = state.productionProjects.find((p) => String(p.id) === b.dataset.offerProj);
      if (proj) openOfferSponsorshipModal(proj);
    }));
    root.querySelectorAll('[data-spo-brand-act]').forEach((b) => b.addEventListener('click', async () => {
      try {
        await api(`/sponsorship-offers/${b.dataset.spoId}/${b.dataset.spoBrandAct}`, { method: 'POST' });
        toast(b.dataset.spoBrandAct === 'ACCEPT' ? 'Sponsorship pitch accepted!' : 'Sponsorship pitch declined.');
        await loadAndRender();
      } catch (err) { toast(err.message); }
    }));
  }

  window.EW_BPH_BRAND = {
    render(brandId, defaultTab) {
      state.brandId = brandId || window.brandId || 1;
      if (defaultTab) state.tab = defaultTab;
      loadAndRender();
    }
  };
})();
