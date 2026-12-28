/* Production House Dashboard -> Brand Promotions (Brand <-> Production House Collaboration) */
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
    tab: 'find-requests',
    summary: {},
    brands: [],
    requests: [],
    pitches: [],
    proposals: [],
    sponsorshipOffers: [],
    activeWork: [],
    agreements: [],
    prmAgreements: [],
    payments: [],
    portfolio: [],
    filters: { platform: 'ALL', city: '', budgetMin: '', budgetMax: '', deadlineBefore: '' }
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
    const jwt = sessionStorage.getItem('ew_ph_jwt') || sessionStorage.getItem('ew_jwt') || '';
    const hdrs = {
      'Content-Type': 'application/json',
      'X-EW-Portal-Role': 'PRODUCTION_HOUSE',
      ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}),
      ...(opts.headers || {})
    };
    const r = await fetch(`/api/production-house/bph${path}`, {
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
    const fd = new FormData();
    fd.append('file', file);
    const r = await fetch('/api/production-house/bph/upload', {
      method: 'POST',
      credentials: 'same-origin',
      headers: { 'X-EW-Portal-Role': 'PRODUCTION_HOUSE' },
      body: fd
    });
    if (!r.ok) throw new Error('File upload failed');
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
<style>body{font-family:Arial,sans-serif;max-width:840px;margin:28px auto;padding:0 18px;color:#0f172a;line-height:1.55}h1{border-bottom:2px solid #10b981;padding-bottom:8px}section{margin:16px 0;padding:12px;background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px}h3{margin:0 0 6px;color:#047857}.meta{font-size:13px;color:#475569;margin-bottom:14px}</style></head><body>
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
    document.getElementById('bph-ph-modal')?.remove();
  }

  function openModal(html) {
    closeModal();
    const bg = document.createElement('div');
    bg.id = 'bph-ph-modal';
    bg.className = 'bph-modal-bg';
    bg.innerHTML = `<div class="bph-root bph-modal" data-bph-theme="dark">${html}</div>`;
    bg.addEventListener('click', (e) => { if (e.target === bg) closeModal(); });
    document.body.appendChild(bg);
    bg.querySelectorAll('[data-bph-close]').forEach((b) => b.addEventListener('click', closeModal));
  }

  async function openChatModal(requestId, title) {
    const msgs = await api(`/requests/${requestId}/messages`);
    const renderMsgs = (list) => list.length
      ? list.map((m) => {
          const cls = m.senderRole === 'SYSTEM' ? 'bph-msg system' : (m.senderRole === 'PRODUCTION_HOUSE' ? 'bph-msg me' : 'bph-msg');
          return `<div class="${cls}"><strong>${esc(m.senderName || m.senderRole)}:</strong> ${esc(m.body)}</div>`;
        }).join('')
      : '<div style="text-align:center;color:#94a3b8;padding:24px;">No messages yet. Start the conversation!</div>';

    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;margin-bottom:12px;">
        <h3 style="margin:0;">Chat — ${esc(title || ('Request #' + requestId))}</h3>
        <button type="button" class="bph-btn bph-btn-ghost" data-bph-close>Close</button>
      </div>
      <div id="bph-ph-chat-log" class="bph-chat-log">${renderMsgs(msgs)}</div>
      <form id="bph-ph-chat-form" style="display:flex;gap:8px;">
        <input id="bph-ph-chat-input" class="bph-input" placeholder="Write a message to the brand..." required>
        <button type="submit" class="bph-btn">Send</button>
      </form>
    `);
    const log = document.getElementById('bph-ph-chat-log');
    if (log) log.scrollTop = log.scrollHeight;
    document.getElementById('bph-ph-chat-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const inp = document.getElementById('bph-ph-chat-input');
      const body = inp.value.trim();
      if (!body) return;
      await api(`/requests/${requestId}/messages`, { method: 'POST', body: JSON.stringify({ body }) });
      inp.value = '';
      const updated = await api(`/requests/${requestId}/messages`);
      log.innerHTML = renderMsgs(updated);
      log.scrollTop = log.scrollHeight;
    });
  }

  function openProposalModal(reqObj) {
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <h3 style="margin:0;">Submit Proposal — ${esc(reqObj.productName)}</h3>
        <button type="button" class="bph-btn bph-btn-ghost" data-bph-close>Close</button>
      </div>
      <form id="bph-prop-form">
        <div class="bph-field"><label>Concept Description *</label><textarea name="conceptDescription" class="bph-textarea" required placeholder="Describe your creative concept, treatment, and approach..."></textarea></div>
        <div class="bph-grid-2">
          <div class="bph-field"><label>Quotation (₹) *</label><input name="quotation" type="number" class="bph-input" required placeholder="125000"></div>
          <div class="bph-field"><label>Timeline</label><input name="timeline" class="bph-input" placeholder="e.g. 3 weeks from advance"></div>
          <div class="bph-field"><label>Revisions Included</label><input name="revisionsIncluded" type="number" class="bph-input" value="2" min="0"></div>
          <div class="bph-field"><label>Validity Date</label><input name="validityDate" type="date" class="bph-input"></div>
        </div>
        <div class="bph-field"><label>Team Details</label><input name="teamDetails" class="bph-input" placeholder="Director, DoP, Editor, Colorist..."></div>
        <div class="bph-field"><label>Past Work Links (comma separated)</label><input name="pastWorkLinks" class="bph-input" placeholder="https://vimeo.com/..., https://youtube.com/..."></div>
        <div class="bph-actions">
          <button type="submit" class="bph-btn">Submit Proposal</button>
        </div>
      </form>
    `);
    document.getElementById('bph-prop-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      const body = {
        conceptDescription: fd.get('conceptDescription'),
        quotation: fd.get('quotation'),
        timeline: fd.get('timeline'),
        teamDetails: fd.get('teamDetails'),
        revisionsIncluded: fd.get('revisionsIncluded'),
        validityDate: fd.get('validityDate') || null,
        pastWorkLinks: String(fd.get('pastWorkLinks') || '').split(',').map((s) => s.trim()).filter(Boolean)
      };
      try {
        await api(`/requests/${reqObj.id}/proposals`, { method: 'POST', body: JSON.stringify(body) });
        toast('Proposal submitted!');
        closeModal();
        state.tab = 'my-proposals';
        await loadAndRender();
      } catch (err) { toast(err.message); }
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

  async function openAgreementModal(requestId) {
    const detail = await api(`/requests/${requestId}`);
    const versions = detail.agreementVersions || [];
    if (!versions.length) {
      toast('Agreement will appear once your proposal is accepted.');
      return;
    }
    const agr = versions[0];
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;margin-bottom:12px;">
        <div>
          <h3 style="margin:0;">Digital Agreement — ${esc(detail.productName)} (v${agr.version})</h3>
          <span class="${pillClass(agr.status)}">${esc(agr.status.replace(/_/g, ' '))}</span>
        </div>
        <div class="bph-actions" style="margin:0;">
          <button type="button" class="bph-btn bph-btn-ghost" id="bph-ph-agr-dl">Download</button>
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
          <p>${agr.brandAccepted ? 'Signed by ' + esc(agr.brandSignatureName || agr.brandAcceptedBy) + '\n' + esc(agr.brandAcceptedAt) : 'Pending Brand e-signature'}</p>
          ${agr.brandSignatureData ? `<img class="bph-esig-preview" src="${agr.brandSignatureData}" alt="Brand Signature">` : ''}
        </div>
        <div class="bph-agr-section">
          <h5>Production House E-Signature</h5>
          <p>${agr.phAccepted ? 'Signed by ' + esc(agr.phSignatureName || agr.phAcceptedBy) + '\n' + esc(agr.phAcceptedAt) : 'Pending your e-signature'}</p>
          ${agr.phSignatureData ? `<img class="bph-esig-preview" src="${agr.phSignatureData}" alt="Production House Signature">` : ''}
        </div>
      </div>
      ${!agr.phAccepted ? `
      <div class="bph-esig-box">
        <h5>Sign Agreement Electronically</h5>
        <div class="bph-field">
          <label>Typed Full Legal Name *</label>
          <input id="bph-ph-sig-name" class="bph-input" placeholder="Enter your authorized signatory name" required>
        </div>
        <div class="bph-field">
          <label>Draw Signature (optional)</label>
          <canvas id="bph-ph-sig-canvas" class="bph-esig-canvas" width="440" height="120"></canvas>
          <div class="bph-actions" style="margin-top:6px;">
            <button type="button" class="bph-btn bph-btn-ghost" id="bph-ph-sig-clear">Clear Signature</button>
          </div>
        </div>
      </div>` : ''}
      ${versions.length > 1 ? `<div style="font-size:0.78rem;color:#94a3b8;margin-top:8px;">Version history: ${versions.map((v) => 'v' + v.version + ' (' + esc(v.status) + ')').join(' · ')}</div>` : ''}
      <div class="bph-actions">
        ${!agr.phAccepted ? `<button type="button" class="bph-btn" id="bph-ph-agr-accept">Accept &amp; E-Sign Agreement</button>` : ''}
      </div>
    `);
    const pad = initSignaturePad(document.getElementById('bph-ph-sig-canvas'));
    document.getElementById('bph-ph-sig-clear')?.addEventListener('click', () => pad.clear());
    document.getElementById('bph-ph-agr-dl')?.addEventListener('click', () => downloadAgreementHtml({ ...agr, productName: detail.productName }));
    document.getElementById('bph-ph-agr-accept')?.addEventListener('click', async () => {
      const sigName = document.getElementById('bph-ph-sig-name')?.value.trim() || '';
      if (!sigName) { toast('Please enter your full name to e-sign the agreement.'); return; }
      await api(`/requests/${requestId}/agreement/accept`, {
        method: 'POST',
        body: JSON.stringify({ signatureName: sigName, signatureData: pad.isEmpty() ? null : pad.toDataURL() })
      });
      toast('Agreement e-signed and accepted!');
      closeModal();
      await loadAndRender();
    });
  }

  async function openNotificationsModal() {
    const list = await api('/notifications');
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <h3 style="margin:0;">Brand Promotion Notifications</h3>
        <div class="bph-actions" style="margin:0;">
          <button type="button" class="bph-btn bph-btn-ghost" id="bph-ph-notif-read">Mark all read</button>
          <button type="button" class="bph-btn bph-btn-ghost" data-bph-close>Close</button>
        </div>
      </div>
      ${list.length ? list.map((n) => `<div class="bph-agr-section" style="opacity:${n.isRead ? 0.7 : 1}"><h5>${esc(n.title)}</h5><p>${esc(n.body)}</p></div>`).join('') : '<div class="bph-empty"><h4>No notifications yet</h4><p>Invitations, acceptances, and payment releases appear here.</p></div>'}
    `);
    document.getElementById('bph-ph-notif-read')?.addEventListener('click', async () => {
      await api('/notifications/read', { method: 'POST' });
      toast('Notifications marked read.');
      closeModal();
      await loadAndRender();
    });
  }

  function renderFindRequestsTab() {
    const f = state.filters;
    return `
      <div class="bph-card">
        <div class="bph-filters" style="margin-bottom:0;">
          <div class="bph-field"><label>Platform</label>
            <select id="bph-ph-f-plat" class="bph-select">
              <option value="ALL">All Platforms</option>
              ${PLATFORMS.map((p) => `<option value="${p}" ${f.platform === p ? 'selected' : ''}>${p}</option>`).join('')}
            </select>
          </div>
          <div class="bph-field"><label>City</label><input id="bph-ph-f-city" class="bph-input" value="${esc(f.city)}" placeholder="e.g. Mumbai"></div>
          <div class="bph-field"><label>Min Budget (₹)</label><input id="bph-ph-f-bmin" type="number" class="bph-input" value="${esc(f.budgetMin)}" placeholder="0"></div>
          <div class="bph-field"><label>Max Budget (₹)</label><input id="bph-ph-f-bmax" type="number" class="bph-input" value="${esc(f.budgetMax)}" placeholder="Any"></div>
          <div class="bph-field"><label>Deadline Before</label><input id="bph-ph-f-dl" type="date" class="bph-input" value="${esc(f.deadlineBefore)}"></div>
          <div class="bph-field"><button type="button" class="bph-btn" id="bph-ph-f-apply">Filter</button></div>
        </div>
      </div>
      ${state.requests.length ? `<div class="bph-cards-grid">${state.requests.map((r) => `
        <div class="bph-card" style="margin:0;">
          <div style="display:flex;justify-content:space-between;gap:8px;align-items:flex-start;">
            <div>
              <strong>${esc(r.productName)}</strong>
              <div style="font-size:0.78rem;color:#94a3b8;">${esc(r.brandName)} · ${esc(r.city || 'Any city')}</div>
            </div>
            ${r.invited ? '<span class="bph-pill bph-pill-amber">Invited</span>' : `<span class="${pillClass(r.status)}">${esc(r.statusLabel)}</span>`}
          </div>
          <p style="font-size:0.82rem;margin:8px 0;">${esc(r.keyMessage || r.notes || 'Open product Promotion Request.')}</p>
          <div style="font-size:0.8rem;">Budget: <strong>${esc(r.budgetRangeLabel || 'Open budget')}</strong>${r.deadline ? ` · Deadline: ${esc(r.deadline)}` : ''}</div>
          <div class="bph-chips" style="margin-top:8px;">
            ${(r.platforms || []).map((p) => `<span class="bph-chip">${esc(p)}</span>`).join('')}
            ${(r.deliverables || []).map((d) => `<span class="bph-chip">${esc(d)}</span>`).join('')}
          </div>
          <div class="bph-actions">
            <button type="button" class="bph-btn" data-propose="${r.id}">${r.alreadyProposed ? 'Update Proposal' : 'Submit Proposal'}</button>
            <button type="button" class="bph-btn bph-btn-ghost" data-chat="${r.id}" data-title="${esc(r.productName)}">Chat</button>
          </div>
        </div>`).join('')}</div>` : '<div class="bph-empty"><h4>No published Promotion Requests match</h4><p>Adjust your filters or pitch a brand directly from the My Pitches tab.</p></div>'}
    `;
  }

  function renderMyPitchesTab() {
    return `
      <div class="bph-card">
        <h3 style="margin:0 0 10px;">Send a Pitch to a Brand</h3>
        <form id="bph-pitch-form">
          <div class="bph-grid-2">
            <div class="bph-field"><label>Select Brand *</label>
              <select name="brandId" class="bph-select" required>
                <option value="">Choose a brand...</option>
                ${state.brands.map((b) => `<option value="${b.id}">${esc(b.brandName)}${b.industryCategory ? ' (' + esc(b.industryCategory) + ')' : ''}</option>`).join('')}
              </select>
            </div>
            <div class="bph-field"><label>Product Name *</label><input name="productName" class="bph-input" required placeholder="e.g. Summer Skincare Line"></div>
            <div class="bph-field"><label>Proposed Budget (₹)</label><input name="proposedBudget" type="number" class="bph-input" placeholder="150000"></div>
            <div class="bph-field"><label>City</label><input name="city" class="bph-input" placeholder="e.g. Mumbai"></div>
            <div class="bph-field"><label>Timeline</label><input name="timeline" class="bph-input" placeholder="e.g. 3 weeks"></div>
            <div class="bph-field"><label>Revisions Included</label><input name="revisionsIncluded" type="number" class="bph-input" value="2" min="0"></div>
          </div>
          <div class="bph-field"><label>Concept Description *</label><textarea name="conceptDescription" class="bph-textarea" required placeholder="Pitch your product promotion concept..."></textarea></div>
          <div class="bph-field"><label>Platforms</label><div class="bph-chips">${PLATFORMS.map((p) => `<label class="bph-chip bph-chip-toggle"><input type="checkbox" name="platforms" value="${p}">${p}</label>`).join('')}</div></div>
          <div class="bph-field"><label>Deliverables</label><div class="bph-chips">${DELIVERABLES.map((d) => `<label class="bph-chip bph-chip-toggle"><input type="checkbox" name="deliverables" value="${d}">${d}</label>`).join('')}</div></div>
          <div class="bph-field"><label>Past Work Links (comma separated)</label><input name="pastWorkLinks" class="bph-input" placeholder="https://..."></div>
          <div class="bph-actions"><button type="submit" class="bph-btn">Send Pitch</button></div>
        </form>
      </div>
      <h3 style="margin:16px 0 10px;">My Submitted Pitches</h3>
      ${renderProjectSponsorshipPitches()}
      ${state.pitches.length ? `<div class="bph-cards-grid">${state.pitches.map((p) => `
        <div class="bph-card" style="margin:0;">
          <div style="display:flex;justify-content:space-between;gap:8px;">
            <div><strong>${esc(p.productName)}</strong><div style="font-size:0.78rem;color:#94a3b8;">To: ${esc(p.brandName)}</div></div>
            <span class="${pillClass(p.status)}">${esc(p.status.replace(/_/g, ' '))}</span>
          </div>
          <p style="font-size:0.82rem;margin:8px 0;">${esc(p.conceptDescription || '')}</p>
          <div style="font-size:0.8rem;">Proposed: <strong>${money(p.proposedBudget)}</strong>${p.counterOfferBudget ? ` · Brand Counter: <strong>${money(p.counterOfferBudget)}</strong>` : ''}</div>
          ${p.counterOfferNotes ? `<div style="font-size:0.78rem;color:#fcd34d;margin-top:4px;">Counter note: ${esc(p.counterOfferNotes)}</div>` : ''}
          ${p.convertedRequestId ? `<div class="bph-actions"><button type="button" class="bph-btn" data-agr="${p.convertedRequestId}">Open Agreement (#${p.convertedRequestId})</button></div>` : ''}
        </div>`).join('')}</div>` : '<div class="bph-empty"><h4>No pitches sent yet</h4><p>Use the form above to pitch a product promotion idea directly to any brand.</p></div>'}
    `;
  }

  function renderProjectSponsorshipPitches() {
    const outbound = (state.sponsorshipOffers || []).filter((o) => o.initiatedBy === 'PRODUCTION_HOUSE');
    if (!outbound.length) return '';
    return `
      <div style="margin-bottom:14px;">
        <div style="font-size:0.78rem;font-weight:800;text-transform:uppercase;letter-spacing:0.05em;color:#fbbf24;margin-bottom:8px;">Upcoming Movie Project Sponsorship Pitches (${outbound.length})</div>
        <div class="bph-cards-grid">
          ${outbound.map((o) => `
            <div class="bph-card" style="margin:0;border-color:rgba(251,191,36,0.35);">
              <div style="display:flex;justify-content:space-between;gap:8px;">
                <div><strong>${esc(o.projectTitle)}</strong><div style="font-size:0.78rem;color:#94a3b8;">Pitched to: ${esc(o.brandName)} · ${esc(o.sponsorshipTier || 'Sponsor')}</div></div>
                <span class="${pillClass(o.status)}">${esc(o.status)}</span>
              </div>
              <p style="font-size:0.82rem;margin:8px 0;">${esc(o.promotionBrief || 'Product placement & sponsorship opportunity.')}</p>
              <div style="font-size:0.8rem;">Target Budget: <strong>${money(o.offeredAmount)}</strong></div>
            </div>`).join('')}
        </div>
      </div>`;
  }

  function renderIncomingSponsorshipOffers() {
    const inbound = (state.sponsorshipOffers || []).filter((o) => o.initiatedBy === 'BRAND');
    if (!inbound.length) return '';
    return `
      <div class="bph-card" style="border-color:rgba(52,211,153,0.4);">
        <h3 style="margin:0 0 10px;color:#34d399;">Incoming Brand Sponsorship Offers (${inbound.length})</h3>
        <div class="bph-cards-grid">
          ${inbound.map((o) => `
            <div class="bph-card" style="margin:0;">
              <div style="display:flex;justify-content:space-between;gap:8px;">
                <div><strong>${esc(o.projectTitle)}</strong><div style="font-size:0.78rem;color:#94a3b8;">Brand: ${esc(o.brandName)} · ${esc(o.sponsorshipTier || 'Sponsor')}</div></div>
                <span class="${pillClass(o.status)}">${esc(o.status)}</span>
              </div>
              <p style="font-size:0.82rem;margin:8px 0;">${esc(o.promotionBrief || 'Product promotion offer.')}</p>
              <div style="font-size:0.8rem;">Offered Amount: <strong>${money(o.offeredAmount)}</strong></div>
              ${o.status === 'PENDING' ? `
                <div class="bph-actions">
                  <button type="button" class="bph-btn" data-spo-act="ACCEPT" data-spo-id="${o.id}">Accept Offer</button>
                  <button type="button" class="bph-btn bph-btn-danger" data-spo-act="DECLINE" data-spo-id="${o.id}">Decline</button>
                </div>` : ''}
            </div>`).join('')}
        </div>
      </div>`;
  }

  function renderMyProposalsTab() {
    const incomingHtml = renderIncomingSponsorshipOffers();
    if (!state.proposals.length && !incomingHtml) {
      return '<div class="bph-empty"><h4>No proposals submitted yet</h4><p>Browse Find Requests and submit a proposal to start collaborating.</p></div>';
    }
    if (!state.proposals.length) {
      return incomingHtml;
    }
    return `
      ${incomingHtml}
      <div class="bph-card bph-table-wrap">
        <table class="bph-table">
          <thead><tr><th>Product</th><th>Brand</th><th>Quotation</th><th>Timeline</th><th>Status</th><th>Actions</th></tr></thead>
          <tbody>
            ${state.proposals.map((p) => `
              <tr>
                <td><strong>${esc(p.productName || 'Request #' + p.requestId)}</strong></td>
                <td>${esc(p.brandName || '—')}</td>
                <td>${money(p.quotation)}${p.counterQuotation ? `<div style="font-size:0.74rem;color:#fcd34d;">Counter: ${money(p.counterQuotation)}</div>` : ''}</td>
                <td>${esc(p.timeline || '—')}</td>
                <td><span class="${pillClass(p.status)}">${esc(p.status.replace(/_/g, ' '))}</span></td>
                <td>
                  <div class="bph-actions" style="margin:0;">
                    <button type="button" class="bph-btn bph-btn-ghost" data-chat="${p.requestId}" data-title="${esc(p.productName)}">Chat</button>
                    ${p.status === 'ACCEPTED' ? `<button type="button" class="bph-btn" data-agr="${p.requestId}">Agreement</button>` : ''}
                  </div>
                </td>
              </tr>`).join('')}
          </tbody>
        </table>
      </div>`;
  }

  function renderAcceptedSponsorships() {
    const accepted = (state.sponsorshipOffers || []).filter((o) => o.status === 'ACCEPTED');
    if (!accepted.length) return '';
    return `
      <div class="bph-card" style="border-color:rgba(16,185,129,0.45);">
        <h3 style="margin:0 0 10px;color:#34d399;">Accepted Brand Sponsorship Deals (${accepted.length})</h3>
        <div class="bph-cards-grid">
          ${accepted.map((o) => `
            <div class="bph-card" style="margin:0;">
              <div style="display:flex;justify-content:space-between;gap:8px;">
                <div><strong>${esc(o.projectTitle)}</strong><div style="font-size:0.78rem;color:#94a3b8;">Brand: ${esc(o.brandName)} · ${esc(o.sponsorshipTier || 'Sponsor')}</div></div>
                <span class="bph-pill bph-pill-green">ACCEPTED</span>
              </div>
              <p style="font-size:0.82rem;margin:8px 0;">${esc(o.promotionBrief || 'Accepted sponsorship deal.')}</p>
              <div style="font-size:0.8rem;">Deal Value: <strong>${money(o.offeredAmount)}</strong> · Initiated by: ${esc(o.initiatedBy === 'BRAND' ? 'Brand' : 'Production House')}</div>
            </div>`).join('')}
        </div>
      </div>`;
  }

  function renderActiveWorkTab() {
    const acceptedHtml = renderAcceptedSponsorships();
    if (!state.activeWork.length && !acceptedHtml) {
      return '<div class="bph-empty"><h4>No active brand work yet</h4><p>Once a brand accepts your proposal, pitch, or sponsorship deal, it appears here.</p></div>';
    }
    return acceptedHtml + state.activeWork.map((r) => `
      <div class="bph-card">
        <div style="display:flex;justify-content:space-between;gap:10px;flex-wrap:wrap;align-items:flex-start;">
          <div>
            <h3 style="margin:0;">${esc(r.productName)} <span style="font-size:0.82rem;color:#94a3b8;font-weight:500;">#${r.id}</span></h3>
            <div style="font-size:0.8rem;color:#94a3b8;margin-top:3px;">Brand: <strong>${esc(r.brandName)}</strong> · Agreed: <strong>${money(r.agreedAmount)}</strong></div>
          </div>
          <span class="${pillClass(r.status)}">${esc(r.statusLabel)}</span>
        </div>
        ${renderStepper(r.status, r.stageIndex)}
        <div class="bph-actions">
          <button type="button" class="bph-btn bph-btn-ghost" data-agr="${r.id}">${r.agreementAcceptedByPh ? 'View Agreement' : 'Review & Accept Agreement'}</button>
          ${r.status === 'ADVANCE_PAID' ? `<button type="button" class="bph-btn" data-start-prod="${r.id}">Start Production</button>` : ''}
          <button type="button" class="bph-btn bph-btn-ghost" data-chat="${r.id}" data-title="${esc(r.productName)}">Chat ${r.unreadCount ? `(${r.unreadCount})` : ''}</button>
          ${r.status === 'COMPLETED' ? `<button type="button" class="bph-btn" data-rate="${r.id}">Rate Brand</button>` : ''}
          ${!['COMPLETED', 'CANCELLED'].includes(r.status) ? `<button type="button" class="bph-btn bph-btn-warn" data-special="DISPUTE" data-req="${r.id}">Dispute</button>` : ''}
        </div>
      </div>`).join('');
  }

  function renderAgreementsTab() {
    if (!state.agreements.length) {
      return '<div class="bph-empty"><h4>No agreements yet</h4><p>Digital agreements are auto-generated as soon as a brand accepts your proposal or pitch.</p></div>';
    }
    return `<div class="bph-cards-grid">${state.agreements.map((a) => `
      <div class="bph-card" style="margin:0;">
        <div style="display:flex;justify-content:space-between;gap:8px;">
          <div><strong>${esc(a.productName)} (v${a.version})</strong><div style="font-size:0.78rem;color:#94a3b8;">${esc(a.brandName)} · ${money(a.totalPrice)}</div></div>
          <span class="${pillClass(a.status)}">${esc(a.status.replace(/_/g, ' '))}</span>
        </div>
        <div style="font-size:0.78rem;margin-top:8px;">Brand: <b>${a.brandAccepted ? 'Accepted' : 'Pending'}</b> · You: <b>${a.phAccepted ? 'Accepted' : 'Pending'}</b></div>
        <div class="bph-actions">
          <button type="button" class="bph-btn" data-agr="${a.requestId}">${a.phAccepted ? 'View Agreement' : 'Accept Agreement'}</button>
          <button type="button" class="bph-btn bph-btn-ghost" data-agr-dl-id="${a.id}">Download</button>
        </div>
      </div>`).join('')}</div>`;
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
      previewHtml = `<iframe src="${esc(cleanUrl)}" title="${esc(label)}" style="width:100%;height:70vh;border:1px solid rgba(148,163,184,0.28);border-radius:10px;background:#fff;"></iframe>`;
    } else {
      previewHtml = `<iframe src="${esc(cleanUrl)}" title="${esc(label)}" style="width:100%;height:65vh;border:1px solid rgba(148,163,184,0.28);border-radius:10px;background:#fff;"></iframe>
        <div style="font-size:0.78rem;color:#94a3b8;margin-top:8px;text-align:center;">If this external link blocks embedded viewing, click <b>Open in New Tab</b> below.</div>`;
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

  function renderDeliverablesTab() {
    const items = state.payments.filter((m) => !m.advanceMilestone);
    if (!items.length) {
      return '<div class="bph-empty"><h4>No milestone deliverables yet</h4><p>Deliverable milestones appear once an agreement is generated for your accepted work.</p></div>';
    }
    return items.map((m) => `
      <div class="bph-card">
        <div style="display:flex;justify-content:space-between;gap:8px;flex-wrap:wrap;">
          <div>
            <strong>${esc(m.productName)} — ${esc(m.title)}</strong>
            <div style="font-size:0.78rem;color:#94a3b8;">${esc(m.brandName)} · ${money(m.amount)} (${m.percentage}%) · Request: ${esc(m.requestStatusLabel)}</div>
          </div>
          <span class="${pillClass(m.status)}">${esc(m.status.replace(/_/g, ' '))}</span>
        </div>
        ${m.brandFeedback ? `<div style="margin-top:6px;font-size:0.8rem;color:#fcd34d;">Brand Feedback: ${esc(m.brandFeedback)}</div>` : ''}
        ${m.draftUrl ? `<div style="margin-top:8px;display:flex;align-items:center;gap:8px;flex-wrap:wrap;font-size:0.8rem;"><strong>Current Draft:</strong> <button type="button" class="bph-btn bph-btn-ghost" data-preview-url="${esc(m.draftUrl)}" data-preview-label="${esc(m.productName + ' — ' + m.title + ' (Draft)')}">View</button> <a class="bph-btn bph-btn-ghost" href="${esc(m.draftUrl)}" download target="_blank" rel="noopener">Download</a></div>` : ''}
        ${m.finalFileUrl ? `<div style="margin-top:6px;display:flex;align-items:center;gap:8px;flex-wrap:wrap;font-size:0.8rem;"><strong>Final File:</strong> <button type="button" class="bph-btn" data-preview-url="${esc(m.finalFileUrl)}" data-preview-label="${esc(m.productName + ' — ' + m.title + ' (Final)')}">View</button> <a class="bph-btn bph-btn-ghost" href="${esc(m.finalFileUrl)}" download target="_blank" rel="noopener">Download</a></div>` : ''}
        ${['ADVANCE_PAID', 'IN_PRODUCTION', 'DRAFT_REVIEW', 'FINAL_DELIVERY'].includes(m.requestStatus) && m.status !== 'RELEASED' ? `
          <div class="bph-actions" style="flex-wrap:wrap;">
            <input type="file" data-file-ms="${m.id}" class="bph-input" style="max-width:220px;">
            <input type="text" data-url-ms="${m.id}" class="bph-input" style="flex:1;min-width:180px;" placeholder="Or paste deliverable link (Drive/Vimeo/URL)">
            <button type="button" class="bph-btn bph-btn-ghost" data-upload-ms="${m.id}" data-final="false">Upload Draft</button>
            <button type="button" class="bph-btn" data-upload-ms="${m.id}" data-final="true">Upload Final File</button>
          </div>` : (m.status !== 'RELEASED' ? `<div style="font-size:0.76rem;color:#94a3b8;margin-top:8px;">Waiting for Agreement Signed and Advance Paid before uploads unlock.</div>` : '')}
      </div>`).join('');
  }

  function renderPaymentsTab() {
    return `
      ${state.payments.length ? `
      <div class="bph-card bph-table-wrap">
        <table class="bph-table">
          <thead><tr><th>Product</th><th>Brand</th><th>Milestone</th><th>Amount</th><th>Status</th><th>Ref</th></tr></thead>
          <tbody>
            ${state.payments.map((m) => `
              <tr>
                <td>${esc(m.productName)}</td>
                <td>${esc(m.brandName)}</td>
                <td>${esc(m.title)} (${m.percentage}%)</td>
                <td><strong>${money(m.amount)}</strong></td>
                <td><span class="${pillClass(m.status)}">${esc(m.status.replace(/_/g, ' '))}</span></td>
                <td>${esc(m.paymentRef || '—')}</td>
              </tr>`).join('')}
          </tbody>
        </table>
      </div>` : '<div class="bph-empty"><h4>No milestone payments yet</h4><p>Payments and release history appear here after your proposals are accepted.</p></div>'}
      <h3 style="margin:18px 0 10px;">Completed Portfolio</h3>
      ${state.portfolio.length ? `<div class="bph-cards-grid">${state.portfolio.map((p) => `
        <div class="bph-card" style="margin:0;">
          <strong>${esc(p.productName)}</strong>
          <div style="font-size:0.78rem;color:#94a3b8;">Brand: ${esc(p.brandName)}</div>
          <div class="bph-chips" style="margin-top:8px;">${(p.deliverables || []).map((d) => `<span class="bph-chip">${esc(d)}</span>`).join('')}</div>
          ${p.finalFileUrl ? `<div style="margin-top:8px;font-size:0.8rem;"><a href="${esc(p.finalFileUrl)}" target="_blank" style="color:#34d399;">View Final Work</a></div>` : ''}
        </div>`).join('')}</div>` : '<div class="bph-empty"><h4>No portfolio items yet</h4><p>Finished Promotion Requests are automatically saved here upon completion.</p></div>'}
    `;
  }

  async function loadTabData() {
    const [summary, offers, prmList] = await Promise.all([
      api('/summary').catch(() => ({})),
      api('/sponsorship-offers').catch(() => []),
      window.EW_PH_PRM_AGREEMENTS ? window.EW_PH_PRM_AGREEMENTS.fetchList() : Promise.resolve([])
    ]);
    state.summary = summary;
    state.sponsorshipOffers = Array.isArray(offers) ? offers : [];
    state.prmAgreements = Array.isArray(prmList) ? prmList : [];
    if (state.tab === 'find-requests') {
      const q = new URLSearchParams();
      Object.entries(state.filters).forEach(([k, v]) => { if (v && v !== 'ALL') q.set(k, v); });
      state.requests = await api('/requests' + (q.toString() ? '?' + q.toString() : '')).catch(() => []);
    }
    if (state.tab === 'my-pitches') {
      const [brands, pitches] = await Promise.all([
        api('/brands').catch(() => []),
        api('/pitches').catch(() => [])
      ]);
      state.brands = brands;
      state.pitches = pitches;
    }
    if (state.tab === 'my-proposals') {
      state.proposals = await api('/proposals').catch(() => []);
    }
    if (state.tab === 'active-work') state.activeWork = await api('/active-work').catch(() => []);
    if (state.tab === 'agreements') state.agreements = await api('/agreements').catch(() => []);
    if (['deliverables', 'payments'].includes(state.tab)) {
      state.payments = await api('/payments').catch(() => []);
      if (state.tab === 'payments') state.portfolio = await api('/portfolio').catch(() => []);
    }
  }

  function renderBody() {
    switch (state.tab) {
      case 'find-requests': return renderFindRequestsTab();
      case 'my-pitches': return renderMyPitchesTab();
      case 'my-proposals': return renderMyProposalsTab();
      case 'active-work': return renderActiveWorkTab();
      case 'agreements': return renderAgreementsTab();
      case 'promotion-agreements': return window.EW_PH_PRM_AGREEMENTS ? window.EW_PH_PRM_AGREEMENTS.renderHtml(state.prmAgreements) : '<div class="bph-card">Promotion Agreements module loading...</div>';
      case 'deliverables': return renderDeliverablesTab();
      case 'payments': return renderPaymentsTab();
      default: return renderFindRequestsTab();
    }
  }

  async function loadAndRender() {
    const root = document.getElementById('bph-ph-root');
    if (!root) return;
    await loadTabData();
    const s = state.summary || {};
    const allOffers = state.sponsorshipOffers || [];
    const pendingInboundOffers = allOffers.filter((o) => o.initiatedBy === 'BRAND' && o.status === 'PENDING').length;
    const outboundPitches = allOffers.filter((o) => o.initiatedBy === 'PRODUCTION_HOUSE').length;
    const acceptedDeals = allOffers.filter((o) => o.status === 'ACCEPTED').length;
    const totalInvites = (s.openInvites || 0) + pendingInboundOffers;
    const totalPitches = (s.myPitches || 0) + outboundPitches;
    const totalProposals = (s.myProposals || 0) + allOffers.filter((o) => o.initiatedBy === 'BRAND').length;
    const totalActive = (s.activeWork || 0) + acceptedDeals;
    const tabs = [
      ['find-requests', 'Find Requests', totalInvites],
      ['my-pitches', 'My Pitches', totalPitches],
      ['my-proposals', 'My Proposals', totalProposals],
      ['active-work', 'Active Work', totalActive],
      ['agreements', 'Agreements', s.pendingAgreements || 0],
      ['promotion-agreements', 'Promotion Agreements', state.prmAgreements.length || 0],
      ['deliverables', 'Deliverables', null],
      ['payments', 'Payments', null]
    ];

    root.innerHTML = `
      <div class="bph-header">
        <div>
          <h2>Brand Promotions</h2>
          <p>Discover brand Promotion Requests, send pitches, manage upcoming movie sponsorships, accept agreements, and track payments.</p>
        </div>
        <button type="button" class="bph-btn bph-btn-ghost" id="bph-ph-notif-btn">
          Notifications ${s.unreadNotifications ? `<span class="bph-badge">${s.unreadNotifications}</span>` : ''}
        </button>
      </div>
      <div class="bph-kpis">
        <div class="bph-kpi"><div class="bph-kpi-label">Invitations</div><div class="bph-kpi-val">${totalInvites}</div></div>
        <div class="bph-kpi"><div class="bph-kpi-label">My Proposals</div><div class="bph-kpi-val">${totalProposals}</div></div>
        <div class="bph-kpi"><div class="bph-kpi-label">Active Work</div><div class="bph-kpi-val">${totalActive}</div></div>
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
    if (state.tab === 'promotion-agreements' && window.EW_PH_PRM_AGREEMENTS) {
      window.EW_PH_PRM_AGREEMENTS.bindEvents(root, loadAndRender);
    }
  }

  function bindEvents(root) {
    root.querySelectorAll('[data-bph-tab]').forEach((b) => b.addEventListener('click', () => { state.tab = b.dataset.bphTab; loadAndRender(); }));
    root.querySelector('#bph-ph-notif-btn')?.addEventListener('click', openNotificationsModal);

    root.querySelector('#bph-ph-f-apply')?.addEventListener('click', () => {
      state.filters.platform = root.querySelector('#bph-ph-f-plat').value;
      state.filters.city = root.querySelector('#bph-ph-f-city').value.trim();
      state.filters.budgetMin = root.querySelector('#bph-ph-f-bmin').value.trim();
      state.filters.budgetMax = root.querySelector('#bph-ph-f-bmax').value.trim();
      state.filters.deadlineBefore = root.querySelector('#bph-ph-f-dl').value;
      loadAndRender();
    });

    root.querySelectorAll('[data-propose]').forEach((b) => b.addEventListener('click', () => {
      const reqObj = state.requests.find((r) => String(r.id) === b.dataset.propose);
      if (reqObj) openProposalModal(reqObj);
    }));

    root.querySelector('#bph-pitch-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      const body = {
        brandId: fd.get('brandId'),
        productName: fd.get('productName'),
        proposedBudget: fd.get('proposedBudget') || null,
        city: fd.get('city'),
        timeline: fd.get('timeline'),
        revisionsIncluded: fd.get('revisionsIncluded'),
        conceptDescription: fd.get('conceptDescription'),
        platforms: fd.getAll('platforms'),
        deliverables: fd.getAll('deliverables'),
        pastWorkLinks: String(fd.get('pastWorkLinks') || '').split(',').map((s) => s.trim()).filter(Boolean)
      };
      try {
        await api('/pitches', { method: 'POST', body: JSON.stringify(body) });
        toast('Pitch sent to brand!');
        await loadAndRender();
      } catch (err) { toast(err.message); }
    });

    root.querySelectorAll('[data-agr]').forEach((b) => b.addEventListener('click', () => openAgreementModal(b.dataset.agr)));
    root.querySelectorAll('[data-agr-dl-id]').forEach((b) => b.addEventListener('click', () => {
      const agr = state.agreements.find((x) => String(x.id) === b.dataset.agrDlId);
      if (agr) downloadAgreementHtml(agr);
    }));

    root.querySelectorAll('[data-start-prod]').forEach((b) => b.addEventListener('click', async () => {
      try { await api(`/requests/${b.dataset.startProd}/start-production`, { method: 'POST' }); toast('Status updated to In Production.'); await loadAndRender(); }
      catch (err) { toast(err.message); }
    }));

    root.querySelectorAll('[data-upload-ms]').forEach((b) => b.addEventListener('click', async () => {
      const msId = b.dataset.uploadMs;
      const isFinal = b.dataset.final === 'true';
      const fileInp = root.querySelector(`[data-file-ms="${msId}"]`);
      const urlInp = root.querySelector(`[data-url-ms="${msId}"]`);
      let fileUrl = urlInp?.value.trim() || '';
      try {
        if (fileInp?.files?.[0]) {
          fileUrl = await uploadFile(fileInp.files[0]);
        }
        if (!fileUrl) { toast('Please upload a file or paste a URL.'); return; }
        const notes = prompt(isFinal ? 'Final delivery notes (optional):' : 'Draft notes (optional):') || '';
        await api(`/milestones/${msId}/upload`, { method: 'POST', body: JSON.stringify({ fileUrl, notes, isFinal }) });
        toast(isFinal ? 'Final files delivered!' : 'Draft uploaded for Brand review.');
        await loadAndRender();
      } catch (err) { toast(err.message); }
    }));

    root.querySelectorAll('[data-special]').forEach((b) => b.addEventListener('click', async () => {
      const reason = prompt('Describe the dispute reason:');
      if (!reason) return;
      try { await api(`/requests/${b.dataset.req}/status/DISPUTE`, { method: 'POST', body: JSON.stringify({ reason }) }); toast('Marked as Disputed.'); await loadAndRender(); }
      catch (err) { toast(err.message); }
    }));

    root.querySelectorAll('[data-rate]').forEach((b) => b.addEventListener('click', async () => {
      const rating = prompt('Rate the Brand (1 to 5):', '5');
      if (!rating) return;
      const comment = prompt('Share your review:') || '';
      try { await api(`/requests/${b.dataset.rate}/review`, { method: 'POST', body: JSON.stringify({ rating: Number(rating), comment }) }); toast('Thank you for rating!'); }
      catch (err) { toast(err.message); }
    }));

    root.querySelectorAll('[data-chat]').forEach((b) => b.addEventListener('click', () => openChatModal(b.dataset.chat, b.dataset.title)));
    root.querySelectorAll('[data-preview-url]').forEach((b) => b.addEventListener('click', () => openFilePreviewModal(b.dataset.previewUrl, b.dataset.previewLabel)));
    root.querySelectorAll('[data-spo-act]').forEach((b) => b.addEventListener('click', async () => {
      try {
        await api(`/sponsorship-offers/${b.dataset.spoId}/${b.dataset.spoAct}`, { method: 'POST' });
        toast(b.dataset.spoAct === 'ACCEPT' ? 'Sponsorship offer accepted!' : 'Sponsorship offer declined.');
        await loadAndRender();
      } catch (err) { toast(err.message); }
    }));
  }

  window.EW_BPH_PH = {
    render(container) {
      if (container) {
        container.innerHTML = '<div id="bph-ph-root" class="bph-root" data-bph-theme="dark">Loading Brand Promotions...</div>';
      }
      loadAndRender();
    }
  };
})();
