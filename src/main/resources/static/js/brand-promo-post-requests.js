/* Entertainment World — Brand Dashboard: Incoming Promo Post Requests
   Lets Brands inspect Professional profiles, Accept or Decline requests,
   and Start the Brand Promotion process directly from accepted requests. */
(() => {
  'use strict';

  const state = {
    brandId: null,
    items: [],
    counts: { total: 0, pending: 0, shortlisted: 0, accepted: 0, started: 0, declined: 0 },
    filter: 'ALL',
  };

  function esc(v) {
    return String(v ?? '').replace(/[&<>"']/g, (c) => ({
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[c]));
  }

  function fmtDate(val) {
    if (!val) return '';
    const d = new Date(val);
    if (Number.isNaN(d.getTime())) return String(val).slice(0, 10);
    return d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
  }

  function fmtMoney(val) {
    const n = Number(val || 0);
    if (!n) return 'Negotiable / Barter';
    return '₹' + n.toLocaleString('en-IN');
  }

  function authHeaders() {
    const h = { 'Content-Type': 'application/json', 'X-EW-Portal-Role': 'BRAND' };
    try {
      const jwt = sessionStorage.getItem('ew_brand_jwt');
      if (jwt) h.Authorization = 'Bearer ' + jwt;
    } catch {}
    return h;
  }

  async function api(path, opts = {}) {
    const r = await fetch(`/api/v1/brand/${state.brandId}${path}`, {
      credentials: 'same-origin',
      ...opts,
      headers: { ...authHeaders(), ...(opts.headers || {}) }
    });
    if (!r.ok) {
      let msg = 'Request failed (' + r.status + ')';
      try { const d = await r.json(); msg = d.detail || d.message || d.error || msg; } catch {}
      throw new Error(msg);
    }
    if (r.status === 204) return null;
    return r.json();
  }

  function toast(msg) {
    if (typeof window.showToast === 'function') { window.showToast(msg); return; }
    const box = document.createElement('div');
    box.className = 'bpp-toast';
    box.textContent = msg;
    document.body.appendChild(box);
    setTimeout(() => box.remove(), 3200);
  }

  function statusBadge(status) {
    const s = String(status || '').toUpperCase();
    const map = {
      PENDING: ['bpp-pill--amber', 'Pending'],
      SHORTLISTED: ['bpp-pill--amber', 'Shortlisted'],
      ACCEPTED: ['bpp-pill--green', 'Accepted'],
      HIRED: ['bpp-pill--crimson', 'Hired'],
      STARTED: ['bpp-pill--crimson', 'Promotion Started'],
      COMPLETED: ['bpp-pill--green', 'Completed ✓'],
      DECLINED: ['bpp-pill--muted', 'Declined'],
      CANCELLED: ['bpp-pill--muted', 'Cancelled'],
    };
    const [cls, label] = map[s] || ['bpp-pill--muted', s];
    return `<span class="bpp-pill ${cls}">${esc(label)}</span>`;
  }

  function rootEl() {
    return document.getElementById('brand-promo-post-requests-root');
  }

  function updateBadges() {
    const badge = document.getElementById('sidebarPromoPostReqCount');
    if (badge) badge.textContent = String(state.counts.pending || 0);
    const subBadge = document.querySelector('#workspaceSubTabs [data-page="promo-post-requests"] .subtab-badge');
    if (subBadge) subBadge.textContent = String(state.counts.pending || 0);
  }

  function renderCard(r) {
    const avatar = r.avatarUrl
      ? `<img class="bpp-pro-avatar" src="${esc(r.avatarUrl)}" alt="${esc(r.professionalName)}" onerror="this.style.display='none'">`
      : `<span class="bpp-brand-avatar" style="width:44px;height:44px;font-size:0.95rem;">${esc((r.professionalName || 'P').slice(0, 2).toUpperCase())}</span>`;
    const st = String(r.status || '').toUpperCase();

    return `
      <article class="bpp-req-card">
        <div class="bpp-req-head">
          <div class="bpp-brand-row">
            ${avatar}
            <div class="bpp-brand-meta">
              <strong>${esc(r.professionalName || 'Professional')} ${r.verified ? '<span style="color:#15803d;">✓</span>' : ''}</strong>
              <span>${esc(r.category || r.professionalRole || 'Creator')}${r.city ? ' • ' + esc(r.city) : ''}${r.followerCount ? ' • ' + Number(r.followerCount).toLocaleString('en-IN') + ' followers' : ''}</span>
            </div>
          </div>
          ${statusBadge(st)}
        </div>

        <div class="bpp-req-post">${r.postSource === 'CAMPAIGN' ? '<span class="bpp-pill" style="margin-right:6px;">Campaign Post</span>' : ''}Promotion Post: <strong>${esc(r.postTitle)}</strong> • ${esc(fmtDate(r.createdAt))}</div>
        <p class="bpp-card-desc">${esc(r.message)}</p>

        <div class="bpp-chips">
          <span class="bpp-chip">🎬 ${esc(r.deliverables || 'Instagram Reel')}</span>
          <span class="bpp-chip">💰 ${esc(fmtMoney(r.proposedAmount))}</span>
          ${r.averageRating ? `<span class="bpp-chip">⭐ ${Number(r.averageRating).toFixed(1)}</span>` : ''}
          ${r.portfolioUrl ? `<a class="bpp-chip" href="${esc(r.portfolioUrl)}" target="_blank" rel="noopener">Portfolio ↗</a>` : ''}
        </div>
        ${r.brandNote ? `<div class="bpp-note"><strong>Your Note:</strong> ${esc(r.brandNote)}</div>` : ''}

        <div class="bpp-card-foot">
          <button type="button" class="bpp-btn-outline bpp-view-profile" data-id="${r.id}">👤 View Profile</button>
          ${st === 'PENDING' ? `
            <button type="button" class="bpp-btn-primary bpp-accept" data-id="${r.id}">✓ Accept</button>
            <button type="button" class="bpp-btn-danger bpp-decline" data-id="${r.id}">✕ Decline</button>` : ''}
          ${st === 'SHORTLISTED' ? `
            <button type="button" class="bpp-btn-primary bpp-accept" data-id="${r.id}">✓ Accept</button>
            <button type="button" class="bpp-btn-primary bpp-start" data-id="${r.id}">🚀 Start Brand Promotion</button>
            <button type="button" class="bpp-btn-danger bpp-decline" data-id="${r.id}">✕ Decline</button>` : ''}
          ${st === 'ACCEPTED' ? `
            <button type="button" class="bpp-btn-primary bpp-start" data-id="${r.id}">🚀 Start Brand Promotion</button>` : ''}
          ${st === 'STARTED' || st === 'HIRED' || st === 'COMPLETED' ? `
            <button type="button" class="bpp-btn-outline bpp-open-workflow">${st === 'COMPLETED' ? 'View Completed →' : 'Open Promotion Workflow →'}</button>` : ''}
        </div>
      </article>`;
  }

  function render() {
    const root = rootEl();
    if (!root) return;
    const c = state.counts || {};
    const filtered = state.filter === 'ALL'
      ? state.items
      : state.items.filter((r) => String(r.status || '').toUpperCase() === state.filter);

    root.innerHTML = `
      <div class="bpp-brand-header">
        <div>
          <span class="ew-pay-eyebrow" style="color:#b91c1c;font-weight:700;font-size:0.75rem;text-transform:uppercase;letter-spacing:0.06em;">Incoming Requests &bull; Brand Promotion Posts</span>
          <h2 style="margin:4px 0 4px;color:#6e1111;">Promo Post Requests</h2>
          <p style="margin:0;color:#5c3a36;font-size:0.9rem;">Inspect professional profiles, accept or decline requests, and start the brand promotion process.</p>
        </div>
        <button type="button" class="bpp-btn-outline" id="bppr-refresh">↻ Refresh</button>
      </div>

      <div class="bpp-stats">
        <div class="bpp-stat"><strong>${c.total || 0}</strong><span>Total Requests</span></div>
        <div class="bpp-stat"><strong>${c.pending || 0}</strong><span>Pending Review</span></div>
        <div class="bpp-stat"><strong>${(c.accepted || 0) + (c.shortlisted || 0) + (c.hired || 0)}</strong><span>Shortlisted / Hired</span></div>
        <div class="bpp-stat"><strong>${(c.started || 0) + (c.completed || 0)}</strong><span>Started / Completed</span></div>
      </div>

      <div class="bpp-filter-chips">
        ${['ALL', 'PENDING', 'SHORTLISTED', 'ACCEPTED', 'HIRED', 'STARTED', 'COMPLETED', 'DECLINED', 'CANCELLED'].map((f) => `
          <button type="button" class="bpp-filter-chip ${state.filter === f ? 'active' : ''}" data-filter="${f}">${f === 'ALL' ? 'All' : f.charAt(0) + f.slice(1).toLowerCase()}</button>
        `).join('')}
      </div>

      ${filtered.length
        ? `<div class="bpp-req-list">${filtered.map(renderCard).join('')}</div>`
        : `<div class="bpp-empty"><strong>No requests in this view</strong><p>When professionals send requests to your published promotion posts, they will appear here.</p></div>`}

      <div id="bppr-modal-host"></div>`;

    root.querySelector('#bppr-refresh')?.addEventListener('click', () => load(state.brandId));
    root.querySelectorAll('[data-filter]').forEach((b) => {
      b.addEventListener('click', () => { state.filter = b.dataset.filter; render(); });
    });
    root.querySelectorAll('.bpp-view-profile').forEach((b) => {
      b.addEventListener('click', () => openProfileModal(b.dataset.id));
    });
    root.querySelectorAll('.bpp-accept').forEach((b) => {
      b.addEventListener('click', () => respond(b.dataset.id, 'ACCEPT'));
    });
    root.querySelectorAll('.bpp-decline').forEach((b) => {
      b.addEventListener('click', () => respond(b.dataset.id, 'DECLINE'));
    });
    root.querySelectorAll('.bpp-start').forEach((b) => {
      b.addEventListener('click', () => openStartModal(b.dataset.id));
    });
    root.querySelectorAll('.bpp-open-workflow').forEach((b) => {
      b.addEventListener('click', () => {
        if (typeof window.setPage === 'function') window.setPage('brand-promotions');
      });
    });
  }

  async function openProfileModal(requestId) {
    const host = document.getElementById('bppr-modal-host');
    if (!host) return;
    host.innerHTML = `<div class="bpp-modal-backdrop"><div class="bpp-modal"><p>Loading professional profile...</p></div></div>`;
    try {
      const p = await api(`/promo-post-requests/${requestId}/profile`);
      const avatar = p.avatarUrl
        ? `<img class="bpp-profile-photo" src="${esc(p.avatarUrl)}" alt="${esc(p.fullName)}" onerror="this.style.display='none'">`
        : `<span class="bpp-brand-avatar" style="width:68px;height:68px;font-size:1.3rem;">${esc((p.fullName || 'P').slice(0, 2).toUpperCase())}</span>`;
      host.innerHTML = `
        <div class="bpp-modal-backdrop" id="bppr-prof-bg">
          <div class="bpp-modal bpp-modal--wide" role="dialog" aria-modal="true">
            <div class="bpp-modal-head">
              <div class="bpp-brand-row" style="gap:14px;">
                ${avatar}
                <div>
                  <h2 style="margin:0;color:#6e1111;">${esc(p.fullName)} ${p.verified ? '<span style="color:#15803d;font-size:0.95rem;">✓ Verified</span>' : ''}</h2>
                  <div style="color:#5c3a36;font-size:0.88rem;margin-top:2px;">${esc(p.category || p.role)}${p.specialty ? ' • ' + esc(p.specialty) : ''}${p.city ? ' • ' + esc(p.city) : ''}</div>
                  <div style="margin-top:6px;">${statusBadge(p.requestStatus)}</div>
                </div>
              </div>
              <button type="button" class="bpp-modal-close" id="bppr-prof-close" aria-label="Close">&times;</button>
            </div>
            <div class="bpp-profile-stats">
              <div><strong>${Number(p.followerCount || 0).toLocaleString('en-IN')}</strong><span>Followers</span></div>
              <div><strong>${p.engagementRate ? Number(p.engagementRate).toFixed(1) + '%' : '—'}</strong><span>Engagement</span></div>
              <div><strong>${p.averageRating ? Number(p.averageRating).toFixed(1) + ' ★' : 'New'}</strong><span>Rating (${p.totalReviews || 0})</span></div>
              <div><strong>${esc(fmtMoney(p.baseRate))}</strong><span>Base Rate</span></div>
            </div>
            <div class="bpp-profile-section">
              <h4>About / Bio</h4>
              <p>${esc(p.bio || 'No bio added yet.')}</p>
            </div>
            <div class="bpp-profile-grid">
              <div><strong>Role:</strong> ${esc(p.role || '—')}</div>
              <div><strong>Gender:</strong> ${esc(p.gender || '—')}</div>
              <div><strong>Experience:</strong> ${esc(p.experience || '—')}</div>
              <div><strong>Languages:</strong> ${esc(p.languages || '—')}</div>
              <div><strong>Email:</strong> ${p.contactUnlocked ? esc(p.email || '—') : '<em>Unlocked after Accept</em>'}</div>
              <div><strong>Phone:</strong> ${p.contactUnlocked ? esc(p.phone || '—') : '<em>Unlocked after Accept</em>'}</div>
            </div>
            <div class="bpp-profile-section" style="margin-top:12px;">
              <h4>Request for "${esc(p.postTitle)}"</h4>
              <p>${esc(p.message || '')}</p>
              <div class="bpp-chips">
                <span class="bpp-chip">🎬 ${esc(p.deliverables || 'Instagram Reel')}</span>
                <span class="bpp-chip">💰 Proposed: ${esc(fmtMoney(p.proposedAmount))}</span>
                ${p.portfolioUrl ? `<a class="bpp-chip" href="${esc(p.portfolioUrl)}" target="_blank" rel="noopener">Portfolio / Reel ↗</a>` : ''}
              </div>
            </div>
            <div class="bpp-modal-actions">
              <button type="button" class="bpp-btn-outline" id="bppr-prof-done">Close</button>
              ${(p.requestStatus === 'PENDING' || p.requestStatus === 'SHORTLISTED') ? `
                <button type="button" class="bpp-btn-danger" id="bppr-prof-decline">✕ Decline</button>
                <button type="button" class="bpp-btn-primary" id="bppr-prof-accept">✓ Accept Request</button>` : ''}
              ${(p.requestStatus === 'ACCEPTED' || p.requestStatus === 'SHORTLISTED') ? `
                <button type="button" class="bpp-btn-primary" id="bppr-prof-start">🚀 Start Brand Promotion</button>` : ''}
            </div>
          </div>
        </div>`;
      const close = () => { host.innerHTML = ''; };
      host.querySelector('#bppr-prof-close')?.addEventListener('click', close);
      host.querySelector('#bppr-prof-done')?.addEventListener('click', close);
      host.querySelector('#bppr-prof-bg')?.addEventListener('click', (e) => { if (e.target.id === 'bppr-prof-bg') close(); });
      host.querySelector('#bppr-prof-accept')?.addEventListener('click', async () => { close(); await respond(requestId, 'ACCEPT'); });
      host.querySelector('#bppr-prof-decline')?.addEventListener('click', async () => { close(); await respond(requestId, 'DECLINE'); });
      host.querySelector('#bppr-prof-start')?.addEventListener('click', () => { close(); openStartModal(requestId); });
    } catch (err) {
      host.innerHTML = '';
      toast(err.message);
    }
  }

  async function respond(requestId, action) {
    let brandNote = '';
    if (action === 'DECLINE') {
      const note = window.prompt('Optional reason for declining this request:', '');
      if (note === null) return;
      brandNote = note.trim();
    } else {
      const note = window.prompt('Optional welcome note to send with acceptance:', '');
      if (note === null) return;
      brandNote = note.trim();
    }
    try {
      await api(`/promo-post-requests/${requestId}/respond`, {
        method: 'POST',
        body: JSON.stringify({ action, brandNote })
      });
      toast(action === 'ACCEPT' ? 'Request accepted! Synced to Campaigns — you can now start the Brand Promotion.' : 'Request declined & synced to Campaigns.');
      if (typeof window.loadCampaigns === 'function') window.loadCampaigns();
      await load(state.brandId);
    } catch (err) {
      toast(err.message);
    }
  }

  function openStartModal(requestId) {
    const r = state.items.find((x) => String(x.id) === String(requestId));
    if (!r) return;
    const host = document.getElementById('bppr-modal-host');
    if (!host) return;
    host.innerHTML = `
      <div class="bpp-modal-backdrop" id="bppr-start-bg">
        <div class="bpp-modal" role="dialog" aria-modal="true">
          <div class="bpp-modal-head">
            <div>
              <div class="bpp-req-eyebrow">${esc(r.professionalName)}</div>
              <h2 style="margin:2px 0 0;color:#6e1111;font-size:1.15rem;">🚀 Start Brand Promotion Process</h2>
            </div>
            <button type="button" class="bpp-modal-close" id="bppr-start-close" aria-label="Close">&times;</button>
          </div>
          <div class="bpp-modal-sub">This creates an active Brand Promotion workflow for <strong>${esc(r.postTitle)}</strong> so deliverables, review, and payment can proceed.</div>
          <form id="bppr-start-form" class="bpp-form">
            <div class="bpp-form-2">
              <label>Deliverables
                <input id="bppr-st-deliv" class="bpp-input" type="text" value="${esc(r.deliverables || 'Instagram Reel & Story')}" required>
              </label>
              <label>Agreed Fee (₹)
                <input id="bppr-st-amt" class="bpp-input" type="number" min="0" step="100" value="${Number(r.proposedAmount || 0)}">
              </label>
            </div>
            <label>Promotion Brief / Instructions
              <textarea id="bppr-st-brief" class="bpp-input" rows="3" placeholder="Hashtags, deadlines, talking points...">${esc(r.message || '')}</textarea>
            </label>
            <div class="bpp-modal-actions">
              <button type="button" class="bpp-btn-outline" id="bppr-start-cancel">Cancel</button>
              <button type="submit" class="bpp-btn-primary" id="bppr-start-go">Start Brand Promotion</button>
            </div>
          </form>
        </div>
      </div>`;
    const close = () => { host.innerHTML = ''; };
    host.querySelector('#bppr-start-close')?.addEventListener('click', close);
    host.querySelector('#bppr-start-cancel')?.addEventListener('click', close);
    host.querySelector('#bppr-start-bg')?.addEventListener('click', (e) => { if (e.target.id === 'bppr-start-bg') close(); });
    host.querySelector('#bppr-start-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const btn = host.querySelector('#bppr-start-go');
      if (btn) { btn.disabled = true; btn.textContent = 'Starting...'; }
      try {
        const res = await api(`/promo-post-requests/${requestId}/start-promotion`, {
          method: 'POST',
          body: JSON.stringify({
            deliverables: host.querySelector('#bppr-st-deliv').value.trim(),
            offerAmount: Number(host.querySelector('#bppr-st-amt').value || 0),
            customBrief: host.querySelector('#bppr-st-brief').value.trim(),
          })
        });
        close();
        toast('Brand Promotion started (' + (res.promotionRequestCode || 'Active') + ') & synced to Campaigns!');
        if (typeof window.loadCampaigns === 'function') window.loadCampaigns();
        if (typeof window.loadContracts === 'function') window.loadContracts().catch(() => {});
        await load(state.brandId);
      } catch (err) {
        if (btn) { btn.disabled = false; btn.textContent = 'Start Brand Promotion'; }
        toast(err.message);
      }
    });
  }

  async function load(brandId) {
    if (!brandId) return;
    state.brandId = brandId;
    const root = rootEl();
    if (root && !state.items.length) {
      root.innerHTML = '<div class="bpp-empty"><p>Loading incoming promo post requests...</p></div>';
    }
    try {
      const res = await api('/promo-post-requests');
      state.items = Array.isArray(res?.items) ? res.items : [];
      state.counts = res?.counts || { total: 0, pending: 0, shortlisted: 0, accepted: 0, started: 0, declined: 0 };
      updateBadges();
      render();
    } catch (err) {
      if (root) root.innerHTML = `<div class="bpp-empty"><strong>Could not load requests</strong><p>${esc(err.message)}</p></div>`;
    }
  }

  window.EW_BRAND_PROMO_POST_REQUESTS = { load, render };
})();
