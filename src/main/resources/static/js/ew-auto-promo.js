(function () {
  'use strict';

  const STAGES = [
    'Teaser Launch',
    'Trailer Launch',
    'Song Launch',
    'Audio Launch',
    'Pre-Release Event',
    'Movie Release',
    'Success Meet',
    'OTT Release'
  ];

  const st = {
    phTab: 'posts',       // posts | incoming | confirmed
    profTab: 'published', // published | confirmed
    dealSubTab: {},       // appId -> 'agreement' | 'payment'
    phPosts: [],
    phIncoming: [],
    phConfirmed: [],
    profPublished: [],
    profConfirmed: [],
    openChatIds: {},
    showCreateForm: false,
    phRoot: null,
    profRoot: null
  };

  function esc(v) {
    return String(v ?? '').replace(/[&<>"']/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
  }
  function inr(v) {
    return '₹' + Number(v || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }
  function fmtTs(ts) {
    return ts ? String(ts).replace('T', ' ').slice(0, 16) : '—';
  }
  function toast(msg, isErr) {
    if (window.EW?.toast) EW.toast(msg, isErr ? 'error' : 'success');
    else alert(msg);
  }
  async function api(url, opts) {
    const res = await fetch(url, { credentials: 'same-origin', ...(opts || {}) });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.message || data.error || 'Request failed');
    return data;
  }

  function ensureRazorpaySdk() {
    return new Promise((resolve, reject) => {
      if (window.Razorpay) return resolve();
      const existing = document.querySelector('script[src*="checkout.razorpay.com"]');
      if (existing) {
        existing.addEventListener('load', () => resolve());
        existing.addEventListener('error', () => reject(new Error('Unable to load Razorpay Checkout SDK.')));
        return;
      }
      const s = document.createElement('script');
      s.src = 'https://checkout.razorpay.com/v1/checkout.js';
      s.onload = () => resolve();
      s.onerror = () => reject(new Error('Unable to load Razorpay Checkout SDK.'));
      document.head.appendChild(s);
    });
  }

  function injectStyles() {
    if (document.getElementById('ew-ap-styles')) return;
    const style = document.createElement('style');
    style.id = 'ew-ap-styles';
    style.textContent = `
      .ap-wrap { display:flex; flex-direction:column; gap:14px; color:#111827; font-family:Inter, 'Plus Jakarta Sans', system-ui, sans-serif; }
      .ap-card { background:#FFFFFF; border:1px solid #E5E7EB; border-radius:14px; padding:18px 20px; box-shadow:0 1px 3px rgba(17,24,39,0.05); }
      .ap-tabs { display:flex; gap:18px; flex-wrap:wrap; border-bottom:1px solid #E5E7EB; margin-bottom:4px; }
      .ap-tab { background:transparent; border:none; border-bottom:2px solid transparent; padding:9px 2px; margin-bottom:-1px; font-size:0.85rem; font-weight:500; color:#6B7280; cursor:pointer; }
      .ap-tab:hover { color:#111827; }
      .ap-tab.active { color:#8B1A1A; border-bottom-color:#8B1A1A; font-weight:700; }
      .ap-grid-2 { display:grid; grid-template-columns:repeat(2, minmax(0, 1fr)); gap:12px; }
      .ap-grid-3 { display:grid; grid-template-columns:repeat(3, minmax(0, 1fr)); gap:12px; }
      @media (max-width: 780px) { .ap-grid-2, .ap-grid-3 { grid-template-columns:1fr; } }
      .ap-lbl { display:block; font-size:0.76rem; font-weight:600; color:#374151; margin-bottom:4px; }
      .ap-in, .ap-sel, .ap-ta { width:100%; padding:8.5px 11px; border:1px solid #D1D5DB; border-radius:9px; background:#FFFFFF; color:#111827; font-size:0.84rem; box-sizing:border-box; }
      .ap-in:focus, .ap-sel:focus, .ap-ta:focus { outline:none; border-color:#8B1A1A; box-shadow:0 0 0 3px rgba(139,26,26,0.08); }
      .ap-btn { display:inline-flex; align-items:center; justify-content:center; gap:6px; padding:8px 14px; border-radius:9px; border:1px solid #8B1A1A; background:#8B1A1A; color:#FFFFFF; font-size:0.82rem; font-weight:600; cursor:pointer; }
      .ap-btn:hover:not(:disabled) { background:#741515; }
      .ap-btn:disabled { opacity:0.5; cursor:not-allowed; }
      .ap-btn-out { display:inline-flex; align-items:center; justify-content:center; gap:6px; padding:7px 13px; border-radius:9px; border:1px solid #D1D5DB; background:#FFFFFF; color:#374151; font-size:0.8rem; font-weight:600; cursor:pointer; }
      .ap-btn-out:hover:not(:disabled) { background:#F3F4F6; color:#111827; }
      .ap-btn-danger { display:inline-flex; align-items:center; gap:6px; padding:7px 13px; border-radius:9px; border:1px solid #FECACA; background:#FEF2F2; color:#991B1B; font-size:0.8rem; font-weight:600; cursor:pointer; }
      .ap-pill { display:inline-flex; align-items:center; gap:4px; padding:2px 9px; border-radius:999px; font-size:0.71rem; font-weight:600; border:1px solid #E5E7EB; background:#F3F4F6; color:#374151; }
      .ap-pill-ok { background:#ECFDF5; color:#065F46; border-color:#A7F3D0; }
      .ap-pill-warn { background:#FFFBEB; color:#92400E; border-color:#FDE68A; }
      .ap-pill-err { background:#FEF2F2; color:#991B1B; border-color:#FECACA; }
      .ap-stepper { display:grid; grid-template-columns:repeat(4, minmax(0,1fr)); gap:6px; margin:10px 0 14px; }
      @media (max-width: 640px) { .ap-stepper { grid-template-columns:repeat(2, minmax(0,1fr)); } }
      .ap-step { padding:7px 8px; border-radius:8px; border:1px solid #E5E7EB; background:#F9FAFB; color:#6B7280; font-size:0.72rem; font-weight:600; text-align:center; }
      .ap-step.done { background:#ECFDF5; color:#065F46; border-color:#A7F3D0; }
      .ap-step.active { background:#8B1A1A; color:#FFFFFF; border-color:#8B1A1A; }
      .ap-chat-box { border:1px solid #E5E7EB; border-radius:10px; background:#F9FAFB; padding:10px 12px; margin-top:10px; }
      .ap-chat-list { max-height:190px; overflow-y:auto; display:flex; flex-direction:column; gap:6px; margin-bottom:8px; }
      .ap-msg { padding:6px 10px; border-radius:8px; font-size:0.8rem; background:#FFFFFF; border:1px solid #E5E7EB; }
      .ap-msg.mine { background:#FEF2F2; border-color:#FECACA; align-self:flex-end; }
      .ap-poster { width:100%; max-width:110px; height:120px; border-radius:10px; object-fit:cover; border:1px solid #E5E7EB; background:#F3F4F6; flex-shrink:0; }
    `;
    document.head.appendChild(style);
  }

  function paymentStepIndex(status) {
    const s = String(status || 'NEGOTIATING').toUpperCase();
    if (s === 'RELEASED_PAID') return 3;
    if (s === 'FUNDED_ESCROW') return 2;
    if (s === 'AGREED') return 1;
    return 0;
  }

  function renderStepper(status) {
    const steps = ['Negotiating', 'Agreed', 'Funded / In Escrow', 'Released / Paid'];
    const idx = paymentStepIndex(status);
    return `<div class="ap-stepper">${steps.map((lbl, i) => `
      <div class="ap-step ${i < idx ? 'done' : (i === idx ? 'active' : '')}">${esc(lbl)}</div>`).join('')}</div>`;
  }

  // ==================== SHARED CHAT LOADER ====================

  async function loadThread(appId, threadType, hostId) {
    const el = document.getElementById(hostId);
    if (!el) return;
    el.innerHTML = '<div style="font-size:0.78rem;color:#6B7280;">Loading messages...</div>';
    try {
      const msgs = await api(`/api/promo-posts/applications/${appId}/messages?threadType=${encodeURIComponent(threadType)}`);
      const myRole = st.isPhContext ? 'PRODUCTION_HOUSE' : 'PROFESSIONAL';
      el.innerHTML = msgs.length
        ? msgs.map(m => `
          <div class="ap-msg ${m.senderRole === myRole ? 'mine' : ''}">
            <div style="display:flex;justify-content:space-between;gap:10px;font-size:0.71rem;color:#6B7280;">
              <strong>${esc(m.senderName)}</strong><span>${esc(fmtTs(m.sentAt))}</span>
            </div>
            <div style="margin-top:2px;color:#111827;">${esc(m.body)}</div>
          </div>`).join('')
        : '<div style="font-size:0.78rem;color:#6B7280;">No messages yet. Start the conversation below.</div>';
      el.scrollTop = el.scrollHeight;
    } catch (err) {
      el.innerHTML = `<div style="font-size:0.78rem;color:#991B1B;">${esc(err.message)}</div>`;
    }
  }

  async function sendThreadMessage(appId, threadType, inputId, listId) {
    const inp = document.getElementById(inputId);
    const body = inp?.value?.trim();
    if (!body) return;
    try {
      await api(`/api/promo-posts/applications/${appId}/messages`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ threadType, body })
      });
      if (inp) inp.value = '';
      await loadThread(appId, threadType, listId);
    } catch (err) { toast(err.message, true); }
  }

  // ==================== SHARED CONFIRMED DEAL WORKSPACE ====================

  function renderConfirmedCard(app, isPh) {
    const agr = app.agreement || {};
    const pay = app.payment || {};
    const sub = st.dealSubTab[app.id] || 'agreement';
    const agrSigned = String(agr.status || '').toUpperCase() === 'SIGNED';
    const payStatus = String(pay.status || 'NEGOTIATING').toUpperCase();
    const mySigned = isPh ? Boolean(agr.phSigned) : Boolean(agr.professionalSigned);
    const payBtnDisabled = !(agrSigned && payStatus === 'AGREED');

    return `
      <div class="ap-card">
        <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:12px;">
          <div style="display:flex;gap:12px;align-items:flex-start;flex:1;min-width:240px;">
            ${app.posterUrl ? `<img class="ap-poster" src="${esc(app.posterUrl)}" alt="${esc(app.movieTitle)}">` : ''}
            <div>
              <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                <strong style="font-size:1.02rem;color:#111827;">${esc(app.movieTitle)}</strong>
                <span class="ap-pill">${esc(app.promotionStage)}</span>
                <span class="ap-pill ap-pill-ok">Confirmed</span>
              </div>
              <div style="font-size:0.82rem;color:#6B7280;margin-top:4px;">
                ${isPh ? `Creator: <strong style="color:#111827;">${esc(app.professionalName)}</strong> (${esc(app.professionalRole)})` : `Production House: <strong style="color:#111827;">${esc(app.productionHouseName)}</strong>`}
              </div>
              <div style="font-size:0.78rem;color:#6B7280;margin-top:3px;">
                ${app.eventDate ? esc(app.eventDate) : 'Date TBD'}${app.eventTime ? ' · ' + esc(app.eventTime) : ''}${app.venue ? ' · ' + esc(app.venue) : ''}
              </div>
            </div>
          </div>
          <div style="display:inline-flex;gap:4px;padding:3px;border:1px solid #E5E7EB;border-radius:10px;background:#F9FAFB;">
            <button type="button" class="${sub === 'agreement' ? 'ap-btn' : 'ap-btn-out'}" style="padding:5px 12px;font-size:0.78rem;border-color:${sub === 'agreement' ? '#8B1A1A' : 'transparent'};" onclick="window.EW_AUTO_PROMO.setDealTab(${app.id}, 'agreement', ${isPh})">Agreement</button>
            <button type="button" class="${sub === 'payment' ? 'ap-btn' : 'ap-btn-out'}" style="padding:5px 12px;font-size:0.78rem;border-color:${sub === 'payment' ? '#8B1A1A' : 'transparent'};" onclick="window.EW_AUTO_PROMO.setDealTab(${app.id}, 'payment', ${isPh})">Payment &amp; Escrow</button>
          </div>
        </div>

        ${sub === 'agreement' ? `
          <div style="margin-top:14px;padding:14px;border:1px solid #E5E7EB;border-radius:12px;background:#F9FAFB;">
            <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:8px;">
              <strong style="font-size:0.9rem;">Digital Promotion Agreement</strong>
              <span class="ap-pill ${agrSigned ? 'ap-pill-ok' : 'ap-pill-warn'}">${esc(String(agr.status || 'PENDING').replace(/_/g, ' '))}</span>
            </div>
            <p style="font-size:0.82rem;color:#374151;margin:0 0 8px;line-height:1.55;">${esc(agr.summaryText || '')}</p>
            <div style="font-size:0.8rem;color:#374151;display:grid;gap:4px;margin-bottom:12px;">
              <div><strong>Stage:</strong> ${esc(agr.promotionStage || app.promotionStage)}</div>
              <div><strong>Schedule:</strong> ${esc(agr.eventDate || 'TBD')} ${esc(agr.eventTime || '')} · ${esc(agr.venue || 'TBD')}</div>
              <div><strong>Deliverables:</strong> ${esc(agr.deliverables || app.deliverables || 'As discussed')}</div>
            </div>
            <div class="ap-grid-2" style="margin-bottom:12px;">
              <div style="padding:10px;border:1px solid #E5E7EB;border-radius:9px;background:#FFFFFF;font-size:0.78rem;">
                <strong>Production House Signature:</strong><br>
                ${agr.phSigned ? `<span style="color:#065F46;font-weight:600;">Signed by ${esc(agr.phSignedByName)} · ${esc(fmtTs(agr.phSignedAt))}</span>` : '<span style="color:#92400E;">Pending</span>'}
              </div>
              <div style="padding:10px;border:1px solid #E5E7EB;border-radius:9px;background:#FFFFFF;font-size:0.78rem;">
                <strong>Professional Signature:</strong><br>
                ${agr.professionalSigned ? `<span style="color:#065F46;font-weight:600;">Signed by ${esc(agr.professionalSignedByName)} · ${esc(fmtTs(agr.professionalSignedAt))}</span>` : '<span style="color:#92400E;">Pending</span>'}
              </div>
            </div>
            ${mySigned
              ? '<div style="font-size:0.8rem;color:#065F46;font-weight:600;">You have signed this agreement.</div>'
              : `<button type="button" class="ap-btn" onclick="window.EW_AUTO_PROMO.signAgreement(${app.id}, ${isPh})">Sign Digital Agreement</button>`}
          </div>
        ` : `
          <div style="margin-top:14px;">
            ${renderStepper(payStatus)}
            <div class="ap-grid-2" style="margin-bottom:12px;">
              <div style="padding:12px;border:1px solid #E5E7EB;border-radius:10px;background:#F9FAFB;font-size:0.82rem;">
                <div><strong>Agreed Fee:</strong> ${Number(pay.agreedAmountInr || 0) > 0 ? inr(pay.agreedAmountInr) : 'Not locked yet'}</div>
                <div><strong>Status:</strong> <span class="ap-pill ${payStatus === 'RELEASED_PAID' || payStatus === 'FUNDED_ESCROW' ? 'ap-pill-ok' : (payStatus === 'FAILED' ? 'ap-pill-err' : 'ap-pill-warn')}">${esc(payStatus.replace(/_/g, ' '))}</span></div>
                ${pay.razorpayOrderId ? `<div style="margin-top:4px;font-size:0.74rem;color:#6B7280;">Order ID: <code>${esc(pay.razorpayOrderId)}</code></div>` : ''}
                ${pay.razorpayPaymentId ? `<div style="font-size:0.74rem;color:#6B7280;">Payment ID: <code>${esc(pay.razorpayPaymentId)}</code></div>` : ''}
                ${pay.fundedAt ? `<div style="font-size:0.74rem;color:#6B7280;">Funded: ${esc(fmtTs(pay.fundedAt))}</div>` : ''}
                ${pay.releasedAt ? `<div style="font-size:0.74rem;color:#065F46;font-weight:600;">Released: ${esc(fmtTs(pay.releasedAt))}</div>` : ''}
              </div>
              <div style="padding:12px;border:1px solid #E5E7EB;border-radius:10px;background:#FFFFFF;display:flex;flex-direction:column;gap:8px;justify-content:center;">
                ${isPh ? `
                  ${['NEGOTIATING', 'AGREED', 'FAILED'].includes(payStatus) ? `
                    <div style="display:flex;gap:6px;align-items:center;">
                      <input type="number" min="1" step="1" id="ap-fee-in-${app.id}" class="ap-in" placeholder="Fee (INR)" value="${Number(pay.agreedAmountInr || 0) > 0 ? pay.agreedAmountInr : ''}">
                      <button type="button" class="ap-btn-out" onclick="window.EW_AUTO_PROMO.lockFee(${app.id})">Lock Fee</button>
                    </div>
                    <button type="button" class="ap-btn" ${payBtnDisabled ? 'disabled' : ''} onclick="window.EW_AUTO_PROMO.fundRazorpay(${app.id})">Fund via Razorpay</button>
                    ${payBtnDisabled ? '<div style="font-size:0.72rem;color:#6B7280;">Requires signed Agreement and locked Fee.</div>' : ''}
                  ` : ''}
                  ${payStatus === 'FUNDED_ESCROW' ? `
                    ${pay.proofUrl ? `<div style="font-size:0.78rem;">Live Proof: <a href="${esc(pay.proofUrl)}" target="_blank" rel="noopener noreferrer" style="color:#8B1A1A;font-weight:600;">Open Post / Reel ↗</a></div>` : '<div style="font-size:0.78rem;color:#6B7280;">Waiting for creator to submit live proof URL.</div>'}
                    <button type="button" class="ap-btn" onclick="window.EW_AUTO_PROMO.releasePayout(${app.id})">Approve &amp; Release Payout</button>
                  ` : ''}
                  ${payStatus === 'RELEASED_PAID' ? '<div style="font-size:0.82rem;color:#065F46;font-weight:600;">Payout Released / Paid ✓</div>' : ''}
                ` : `
                  ${payStatus === 'FUNDED_ESCROW' ? `
                    <label class="ap-lbl" style="margin:0;">Submit Live Promotion Proof Link (Reel / Post URL)</label>
                    <div style="display:flex;gap:6px;">
                      <input id="ap-proof-in-${app.id}" class="ap-in" placeholder="https://instagram.com/reel/..." value="${esc(pay.proofUrl || '')}">
                      <button type="button" class="ap-btn" onclick="window.EW_AUTO_PROMO.submitProof(${app.id})">Submit</button>
                    </div>
                  ` : payStatus === 'RELEASED_PAID' ? '<div style="font-size:0.82rem;color:#065F46;font-weight:600;">Payment Released / Paid ✓</div>'
                    : '<div style="font-size:0.8rem;color:#6B7280;">Escrow funding opens once the Agreement is signed and fee is locked.</div>'}
                `}
              </div>
            </div>

            <div class="ap-chat-box">
              <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px;">
                <strong style="font-size:0.8rem;">Deal Talk Thread (Fee Negotiation)</strong>
                <button type="button" class="ap-btn-out" style="padding:3px 9px;font-size:0.72rem;" onclick="window.EW_AUTO_PROMO.loadThread(${app.id}, 'DEAL_TALK', 'ap-deal-msgs-${app.id}')">Refresh</button>
              </div>
              <div class="ap-chat-list" id="ap-deal-msgs-${app.id}"><div style="font-size:0.76rem;color:#6B7280;">Click Refresh to load messages.</div></div>
              <div style="display:flex;gap:6px;">
                <input id="ap-deal-in-${app.id}" class="ap-in" placeholder="Discuss promotion fee, deliverables, timelines...">
                <button type="button" class="ap-btn" onclick="window.EW_AUTO_PROMO.sendMsg(${app.id}, 'DEAL_TALK', 'ap-deal-in-${app.id}', 'ap-deal-msgs-${app.id}')">Send</button>
              </div>
            </div>
          </div>
        `}
      </div>`;
  }

  // ==================== PRODUCTION HOUSE WORKSPACE ====================

  async function renderProductionHouse(root) {
    injectStyles();
    st.isPhContext = true;
    st.phRoot = root;
    root.innerHTML = '<div class="ap-card">Loading Movie Promotions...</div>';
    try {
      const [posts, incoming, confirmed] = await Promise.all([
        api('/api/production-house/promo-posts'),
        api('/api/production-house/promo-posts/incoming-requests'),
        api('/api/production-house/promo-posts/confirmed')
      ]);
      st.phPosts = posts || [];
      st.phIncoming = incoming || [];
      st.phConfirmed = confirmed || [];
      paintPh();
    } catch (err) {
      root.innerHTML = `<div class="ap-card" style="color:#991B1B;">${esc(err.message)}</div>`;
    }
  }

  function paintPh() {
    const root = st.phRoot;
    if (!root) return;
    const pendingApps = st.phIncoming.filter(a => a.status === 'APPLIED');
    root.innerHTML = `
      <div class="ap-wrap">
        <div class="ap-card" style="padding:16px 20px;">
          <h2 style="margin:0 0 3px;font-size:1.3rem;">Movie Promotion / Influencer</h2>
          <p style="margin:0;font-size:0.84rem;color:#6B7280;">Privacy-safe auto-matching: publish your campaign requirements and only creators who apply are shown.</p>
        </div>

        <div class="ap-tabs" role="tablist">
          <button type="button" class="ap-tab ${st.phTab === 'posts' ? 'active' : ''}" onclick="window.EW_AUTO_PROMO.setPhTab('posts')">Published Posts (${st.phPosts.length})</button>
          <button type="button" class="ap-tab ${st.phTab === 'incoming' ? 'active' : ''}" onclick="window.EW_AUTO_PROMO.setPhTab('incoming')">Incoming Requests (${pendingApps.length})</button>
          <button type="button" class="ap-tab ${st.phTab === 'confirmed' ? 'active' : ''}" onclick="window.EW_AUTO_PROMO.setPhTab('confirmed')">Confirmed Promotions (${st.phConfirmed.length})</button>
        </div>

        ${st.phTab === 'posts' ? `
          <div class="ap-card" id="ap-create-post-card" style="display:${st.showCreateForm ? 'block' : 'none'};">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
              <h3 style="margin:0;font-size:1rem;">Create Promotion Post</h3>
              <button type="button" class="ap-btn-out" style="padding:5px 12px;font-size:0.78rem;" onclick="window.EW_AUTO_PROMO.toggleCreateForm(false)">Cancel</button>
            </div>
            <form id="ap-create-post-form" class="ap-grid-2">
              <div><label class="ap-lbl">Movie Title *</label><input name="movieTitle" class="ap-in" required placeholder="e.g. Rolex 5"></div>
              <div><label class="ap-lbl">Promotion Stage *</label>
                <select name="promotionStage" class="ap-sel">${STAGES.map(s => `<option value="${s}">${s}</option>`).join('')}</select>
              </div>
              <div><label class="ap-lbl">Poster Upload</label><input type="file" name="poster" class="ap-in" accept="image/*"></div>
              <div><label class="ap-lbl">Event Photos Upload</label><input type="file" name="eventPhotos" class="ap-in" accept="image/*" multiple></div>
              <div><label class="ap-lbl">Release / Event Date</label><input type="date" name="eventDate" class="ap-in"></div>
              <div><label class="ap-lbl">Time</label><input type="time" name="eventTime" class="ap-in"></div>
              <div style="grid-column:1/-1;"><label class="ap-lbl">Venue / Platform</label><input name="venue" class="ap-in" placeholder="e.g. Bengaluru / Instagram & YouTube"></div>
              <div style="grid-column:1/-1;"><label class="ap-lbl">Promotion Description / Deliverables *</label><textarea name="description" class="ap-ta" rows="2" required placeholder="1 Instagram Reel + 2 Story shoutouts mentioning release date..."></textarea></div>
              <div style="grid-column:1/-1;border-top:1px solid #E5E7EB;padding-top:10px;font-size:0.78rem;font-weight:700;color:#374151;">Minimum Creator Requirements (Auto-Match Engine)</div>
              <div class="ap-grid-3" style="grid-column:1/-1;">
                <div><label class="ap-lbl">Minimum Followers</label><input type="number" name="minFollowers" min="0" value="0" class="ap-in"></div>
                <div><label class="ap-lbl">Minimum Avg Likes</label><input type="number" name="minAvgLikes" min="0" value="0" class="ap-in"></div>
                <div><label class="ap-lbl">Minimum Posts</label><input type="number" name="minPosts" min="0" value="0" class="ap-in"></div>
              </div>
              <div><label class="ap-lbl">Language (Optional)</label><input name="targetLanguage" class="ap-in" placeholder="e.g. Kannada, Hindi"></div>
              <div><label class="ap-lbl">Role Filter</label>
                <select name="targetRole" class="ap-sel">
                  <option value="ALL">All (Actor &amp; Influencer)</option>
                  <option value="INFLUENCER">Influencers Only</option>
                  <option value="ACTOR">Actors Only</option>
                </select>
              </div>
              <div style="grid-column:1/-1;display:flex;justify-content:flex-end;margin-top:4px;">
                <button type="submit" class="ap-btn">Publish Post &amp; Auto-Match</button>
              </div>
            </form>
          </div>

          <div class="ap-card">
            <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:12px;">
              <h3 style="margin:0;font-size:1rem;">Published Posts (${st.phPosts.length})</h3>
              <button type="button" class="ap-btn" onclick="window.EW_AUTO_PROMO.toggleCreateForm()">${st.showCreateForm ? 'Hide Form' : '+ Create Promotion Post'}</button>
            </div>
            <div style="display:flex;flex-direction:column;gap:10px;">
              ${st.phPosts.length ? st.phPosts.map(p => `
                <div style="display:flex;gap:12px;padding:12px;border:1px solid #E5E7EB;border-radius:12px;flex-wrap:wrap;align-items:center;justify-content:space-between;">
                  <div style="display:flex;gap:12px;align-items:center;flex:1;min-width:240px;">
                    ${p.posterUrl ? `<img class="ap-poster" src="${esc(p.posterUrl)}" alt="${esc(p.movieTitle)}">` : ''}
                    <div>
                      <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                        <strong>${esc(p.movieTitle)}</strong>
                        <span class="ap-pill">${esc(p.promotionStage)}</span>
                        <span class="ap-pill ${p.status === 'PUBLISHED' ? 'ap-pill-ok' : 'ap-pill-warn'}">${esc(p.status)}</span>
                      </div>
                      <div style="font-size:0.78rem;color:#6B7280;margin-top:4px;">${esc(p.eventDate || 'Date TBD')} ${esc(p.eventTime || '')} · ${esc(p.venue || 'Online')}</div>
                      <div style="font-size:0.76rem;color:#374151;margin-top:4px;">
                        Min: ${Number(p.minFollowers || 0).toLocaleString('en-IN')} followers · ${p.minAvgLikes || 0} avg likes · ${p.minPosts || 0} posts ${p.targetLanguage ? '· ' + esc(p.targetLanguage) : ''}
                      </div>
                      <div style="display:flex;gap:6px;margin-top:6px;">
                        <span class="ap-pill ap-pill-ok">${p.matchedCount || 0} Auto-Matched</span>
                        <span class="ap-pill">${p.applicationsCount || 0} Applied</span>
                      </div>
                    </div>
                  </div>
                  <div style="display:flex;gap:6px;">
                    <button type="button" class="ap-btn-out" onclick="window.EW_AUTO_PROMO.togglePostStatus(${p.id}, '${p.status === 'PUBLISHED' ? 'PAUSED' : 'PUBLISHED'}')">${p.status === 'PUBLISHED' ? 'Pause' : 'Resume'}</button>
                    <button type="button" class="ap-btn-danger" onclick="window.EW_AUTO_PROMO.togglePostStatus(${p.id}, 'CLOSED')">Close</button>
                  </div>
                </div>`).join('') : '<div style="font-size:0.84rem;color:#6B7280;">No promotion posts published yet.</div>'}
            </div>
          </div>
        ` : ''}

        ${st.phTab === 'incoming' ? `
          <div style="display:flex;flex-direction:column;gap:12px;">
            ${st.phIncoming.length ? st.phIncoming.map(a => `
              <div class="ap-card">
                <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:10px;">
                  <div>
                    <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                      <strong style="font-size:1rem;">${esc(a.professionalName)}</strong>
                      <span class="ap-pill">${esc(a.professionalRole)}</span>
                      <span class="ap-pill ${a.status === 'CONFIRMED' ? 'ap-pill-ok' : (a.status === 'DECLINED' ? 'ap-pill-err' : 'ap-pill-warn')}">${esc(a.status)}</span>
                    </div>
                    <div style="font-size:0.8rem;color:#6B7280;margin-top:3px;">
                      Applied for <strong>${esc(a.movieTitle)}</strong> (${esc(a.promotionStage)}) · ${Number(a.followersCount || 0).toLocaleString('en-IN')} followers · ${a.avgLikes || 0} avg likes · ${esc(a.professionalCity || 'India')}
                    </div>
                    ${a.pitchNote ? `<div style="font-size:0.82rem;color:#374151;margin-top:6px;"><strong>Pitch:</strong> ${esc(a.pitchNote)}</div>` : ''}
                  </div>
                  <div style="display:flex;gap:6px;flex-wrap:wrap;">
                    <button type="button" class="ap-btn-out" onclick="window.EW_AUTO_PROMO.toggleDiscussion(${a.id})">Discussion / Chat</button>
                    ${a.status === 'APPLIED' ? `
                      <button type="button" class="ap-btn" onclick="window.EW_AUTO_PROMO.confirmApp(${a.id})">Confirm</button>
                      <button type="button" class="ap-btn-danger" onclick="window.EW_AUTO_PROMO.declineApp(${a.id})">Decline</button>
                    ` : ''}
                  </div>
                </div>
                <div id="ap-disc-wrap-${a.id}" class="ap-chat-box" style="display:${st.openChatIds[a.id] ? 'block' : 'none'};">
                  <div class="ap-chat-list" id="ap-disc-msgs-${a.id}"></div>
                  <div style="display:flex;gap:6px;">
                    <input id="ap-disc-in-${a.id}" class="ap-in" placeholder="Discuss expectations before confirming...">
                    <button type="button" class="ap-btn" onclick="window.EW_AUTO_PROMO.sendMsg(${a.id}, 'DISCUSSION', 'ap-disc-in-${a.id}', 'ap-disc-msgs-${a.id}')">Send</button>
                  </div>
                </div>
              </div>`).join('') : '<div class="ap-card" style="color:#6B7280;font-size:0.85rem;">No incoming applications yet. Only creators who explicitly apply to your published posts appear here.</div>'}
          </div>
        ` : ''}

        ${st.phTab === 'confirmed' ? `
          <div style="display:flex;flex-direction:column;gap:12px;">
            ${st.phConfirmed.length ? st.phConfirmed.map(a => renderConfirmedCard(a, true)).join('')
              : '<div class="ap-card" style="color:#6B7280;font-size:0.85rem;">No confirmed promotions yet. Confirm an applicant in Incoming Requests to unlock Agreement &amp; Razorpay Escrow.</div>'}
          </div>
        ` : ''}
      </div>`;

    document.getElementById('ap-create-post-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const btn = ev.target.querySelector('button[type="submit"]');
      if (btn) { btn.disabled = true; btn.textContent = 'Publishing...'; }
      try {
        const fd = new FormData(ev.target);
        const created = await api('/api/production-house/promo-posts', { method: 'POST', body: fd });
        toast(`Published! Auto-matched ${created.matchedCount || 0} eligible creator(s).`);
        st.showCreateForm = false;
        await renderProductionHouse(root);
      } catch (err) {
        toast(err.message, true);
        if (btn) { btn.disabled = false; btn.textContent = 'Publish Post & Auto-Match'; }
      }
    });

    if (st.phTab === 'confirmed') {
      st.phConfirmed.forEach(a => {
        if ((st.dealSubTab[a.id] || 'agreement') === 'payment') {
          loadThread(a.id, 'DEAL_TALK', `ap-deal-msgs-${a.id}`);
        }
      });
    }
  }

  // ==================== PROFESSIONAL DASHBOARD VIEWS ====================

  async function renderProfessional(root, tab) {
    injectStyles();
    st.isPhContext = false;
    st.profRoot = root;
    if (tab) st.profTab = tab;
    root.innerHTML = '<div class="ap-card">Loading Movie Promotion Requests...</div>';
    try {
      const [pub, conf] = await Promise.all([
        api('/api/professional/promo-posts/published'),
        api('/api/professional/promo-posts/confirmed')
      ]);
      st.profPublished = pub || [];
      st.profConfirmed = conf || [];
      paintProf();
    } catch (err) {
      root.innerHTML = `<div class="ap-card" style="color:#991B1B;">${esc(err.message)}</div>`;
    }
  }

  function paintProf() {
    const root = st.profRoot;
    if (!root) return;
    root.innerHTML = `
      <div class="ap-wrap">
        <div class="ap-card" style="padding:16px 20px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
          <div>
            <h2 style="margin:0 0 3px;font-size:1.3rem;">Movie Promotion Requests</h2>
            <p style="margin:0;font-size:0.84rem;color:#6B7280;">Auto-matched campaigns from verified Production Houses with Digital Agreement &amp; Razorpay Escrow.</p>
          </div>
          <div style="display:inline-flex;gap:4px;padding:3px;border:1px solid #E5E7EB;border-radius:10px;background:#F9FAFB;">
            <button type="button" class="${st.profTab === 'published' ? 'ap-btn' : 'ap-btn-out'}" style="border-color:${st.profTab === 'published' ? '#8B1A1A' : 'transparent'};" onclick="window.EW_AUTO_PROMO.setProfTab('published')">Published Requests (${st.profPublished.length})</button>
            <button type="button" class="${st.profTab === 'confirmed' ? 'ap-btn' : 'ap-btn-out'}" style="border-color:${st.profTab === 'confirmed' ? '#8B1A1A' : 'transparent'};" onclick="window.EW_AUTO_PROMO.setProfTab('confirmed')">Confirmed Promotions (${st.profConfirmed.length})</button>
          </div>
        </div>

        ${st.profTab === 'published' ? `
          <div style="display:flex;flex-direction:column;gap:12px;">
            ${st.profPublished.length ? st.profPublished.map(p => `
              <div class="ap-card">
                <div style="display:flex;gap:14px;flex-wrap:wrap;justify-content:space-between;align-items:flex-start;">
                  <div style="display:flex;gap:12px;flex:1;min-width:240px;">
                    ${p.posterUrl ? `<img class="ap-poster" src="${esc(p.posterUrl)}" alt="${esc(p.movieTitle)}">` : ''}
                    <div>
                      <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                        <strong style="font-size:1.02rem;">${esc(p.movieTitle)}</strong>
                        <span class="ap-pill">${esc(p.promotionStage)}</span>
                        ${p.applied ? `<span class="ap-pill ap-pill-ok">${esc(p.applicationStatus || 'APPLIED')}</span>` : ''}
                      </div>
                      <div style="font-size:0.8rem;color:#6B7280;margin-top:3px;">By ${esc(p.productionHouseName)} · ${esc(p.eventDate || 'Date TBD')} ${esc(p.eventTime || '')} · ${esc(p.venue || 'Online')}</div>
                      <p style="font-size:0.83rem;color:#374151;margin:6px 0 0;">${esc(p.description || '')}</p>
                    </div>
                  </div>
                  <div style="display:flex;flex-direction:column;gap:6px;min-width:200px;">
                    ${p.applied ? `
                      ${p.applicationId ? `<button type="button" class="ap-btn-out" onclick="window.EW_AUTO_PROMO.toggleDiscussion(${p.applicationId})">Discussion / Chat</button>` : ''}
                      ${p.applicationStatus === 'CONFIRMED' ? `<button type="button" class="ap-btn" onclick="window.EW_AUTO_PROMO.setProfTab('confirmed')">Open Agreement &amp; Payment →</button>` : '<span class="ap-pill ap-pill-ok" style="justify-content:center;">Application Sent</span>'}
                    ` : `
                      <input id="ap-pitch-${p.id}" class="ap-in" placeholder="Optional short pitch / note...">
                      <button type="button" class="ap-btn" onclick="window.EW_AUTO_PROMO.applyPost(${p.id})">Apply / Send Request</button>
                    `}
                  </div>
                </div>
                ${p.applicationId ? `
                  <div id="ap-disc-wrap-${p.applicationId}" class="ap-chat-box" style="display:${st.openChatIds[p.applicationId] ? 'block' : 'none'};">
                    <div class="ap-chat-list" id="ap-disc-msgs-${p.applicationId}"></div>
                    <div style="display:flex;gap:6px;">
                      <input id="ap-disc-in-${p.applicationId}" class="ap-in" placeholder="Reply to the Production House...">
                      <button type="button" class="ap-btn" onclick="window.EW_AUTO_PROMO.sendMsg(${p.applicationId}, 'DISCUSSION', 'ap-disc-in-${p.applicationId}', 'ap-disc-msgs-${p.applicationId}')">Send</button>
                    </div>
                  </div>` : ''}
              </div>`).join('') : '<div class="ap-card" style="color:#6B7280;font-size:0.85rem;">No matched promotion requests yet. New campaigns matching your profile stats will appear here automatically.</div>'}
          </div>
        ` : `
          <div style="display:flex;flex-direction:column;gap:12px;">
            ${st.profConfirmed.length ? st.profConfirmed.map(a => renderConfirmedCard(a, false)).join('')
              : '<div class="ap-card" style="color:#6B7280;font-size:0.85rem;">No confirmed promotions yet. Once a Production House confirms your application, the Agreement &amp; Razorpay Escrow workspace appears here.</div>'}
          </div>
        `}
      </div>`;

    if (st.profTab === 'confirmed') {
      st.profConfirmed.forEach(a => {
        if ((st.dealSubTab[a.id] || 'agreement') === 'payment') {
          loadThread(a.id, 'DEAL_TALK', `ap-deal-msgs-${a.id}`);
        }
      });
    }
  }

  // ==================== PUBLIC ACTIONS ====================

  window.EW_AUTO_PROMO = {
    renderProductionHouse,
    renderProfessionalPublished: (root) => renderProfessional(root, 'published'),
    renderProfessionalConfirmed: (root) => renderProfessional(root, 'confirmed'),
    setPhTab: (t) => { st.phTab = t; paintPh(); },
    toggleCreateForm: (force) => {
      st.showCreateForm = typeof force === 'boolean' ? force : !st.showCreateForm;
      paintPh();
    },
    setProfTab: (t) => { st.profTab = t; paintProf(); },
    setDealTab: (appId, t, isPh) => {
      st.dealSubTab[appId] = t;
      if (isPh) paintPh(); else paintProf();
    },
    togglePostStatus: async (postId, status) => {
      try {
        await api(`/api/production-house/promo-posts/${postId}/status`, {
          method: 'PATCH', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ status })
        });
        toast(`Post status updated to ${status}.`);
        await renderProductionHouse(st.phRoot);
      } catch (err) { toast(err.message, true); }
    },
    applyPost: async (postId) => {
      const pitch = document.getElementById(`ap-pitch-${postId}`)?.value?.trim() || '';
      try {
        await api(`/api/professional/promo-posts/${postId}/apply`, {
          method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ pitchNote: pitch })
        });
        toast('Application sent!');
        await renderProfessional(st.profRoot, 'published');
      } catch (err) { toast(err.message, true); }
    },
    confirmApp: async (appId) => {
      try {
        await api(`/api/production-house/promo-posts/applications/${appId}/confirm`, { method: 'POST' });
        toast('Confirmed! Agreement & Razorpay Escrow workspace unlocked.');
        st.phTab = 'confirmed';
        await renderProductionHouse(st.phRoot);
      } catch (err) { toast(err.message, true); }
    },
    declineApp: async (appId) => {
      if (!confirm('Decline this application?')) return;
      try {
        await api(`/api/production-house/promo-posts/applications/${appId}/decline`, { method: 'POST' });
        toast('Application declined.');
        await renderProductionHouse(st.phRoot);
      } catch (err) { toast(err.message, true); }
    },
    toggleDiscussion: (appId) => {
      const wrap = document.getElementById(`ap-disc-wrap-${appId}`);
      if (!wrap) return;
      const open = wrap.style.display === 'none';
      wrap.style.display = open ? 'block' : 'none';
      st.openChatIds[appId] = open;
      if (open) loadThread(appId, 'DISCUSSION', `ap-disc-msgs-${appId}`);
    },
    loadThread,
    sendMsg: sendThreadMessage,
    signAgreement: async (appId, isPh) => {
      try {
        await api(`/api/promo-posts/applications/${appId}/sign-agreement`, { method: 'POST' });
        toast('Digital Agreement signed!');
        if (isPh) await renderProductionHouse(st.phRoot);
        else await renderProfessional(st.profRoot, 'confirmed');
      } catch (err) { toast(err.message, true); }
    },
    lockFee: async (appId) => {
      const amt = Number(document.getElementById(`ap-fee-in-${appId}`)?.value || 0);
      if (!amt || amt <= 0) { toast('Enter a valid amount in INR.', true); return; }
      try {
        await api(`/api/production-house/promo-posts/applications/${appId}/lock-fee`, {
          method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ amountInr: amt })
        });
        toast(`Agreed fee locked at ${inr(amt)}.`);
        await renderProductionHouse(st.phRoot);
      } catch (err) { toast(err.message, true); }
    },
    fundRazorpay: async (appId) => {
      try {
        await ensureRazorpaySdk();
        const order = await api(`/api/production-house/promo-posts/applications/${appId}/razorpay-order`, { method: 'POST' });
        const rzp = new window.Razorpay({
          key: order.keyId,
          amount: order.amountInPaise,
          currency: order.currency || 'INR',
          order_id: order.orderId,
          name: 'Entertainment World',
          description: `Movie Promotion Escrow (#${appId})`,
          handler: async (resp) => {
            try {
              await api(`/api/production-house/promo-posts/applications/${appId}/verify-payment`, {
                method: 'POST', headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                  razorpay_order_id: resp.razorpay_order_id,
                  razorpay_payment_id: resp.razorpay_payment_id,
                  razorpay_signature: resp.razorpay_signature
                })
              });
              toast('Payment verified! Funds held in Escrow.');
              await renderProductionHouse(st.phRoot);
            } catch (verErr) { toast(verErr.message, true); }
          },
          theme: { color: '#8B1A1A' }
        });
        rzp.open();
      } catch (err) { toast(err.message, true); }
    },
    submitProof: async (appId) => {
      const url = document.getElementById(`ap-proof-in-${appId}`)?.value?.trim() || '';
      if (!url) { toast('Please enter a valid Reel/Post URL.', true); return; }
      try {
        await api(`/api/professional/promo-posts/applications/${appId}/submit-proof`, {
          method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ proofUrl: url })
        });
        toast('Live promotion proof link submitted!');
        await renderProfessional(st.profRoot, 'confirmed');
      } catch (err) { toast(err.message, true); }
    },
    releasePayout: async (appId) => {
      if (!confirm('Approve promotion proof and release payout?')) return;
      try {
        await api(`/api/production-house/promo-posts/applications/${appId}/release-payout`, { method: 'POST' });
        toast('Payout released and marked Paid!');
        await renderProductionHouse(st.phRoot);
      } catch (err) { toast(err.message, true); }
    }
  };
})();
