/* Entertainment World — Professional Dashboard: Brand Promotion Posts Module
   Lets Professionals browse ALL Brand Promotion Posts, send promotion requests,
   and track Accept / Decline / Promotion Started status. Clean Cream & Crimson UI. */
(() => {
  'use strict';

  const state = {
    tab: 'posts', // 'posts' | 'requests'
    typeFilter: 'ALL', // 'ALL' | 'CAMPAIGN' | 'PROMO'
    posts: [],
    myRequests: [],
    q: '',
    category: 'ALL',
    loaded: false,
    activePost: null,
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
    const h = { 'Content-Type': 'application/json', 'X-EW-Portal-Role': 'ACTOR' };
    try {
      const jwt = sessionStorage.getItem('ew_pro_jwt') || sessionStorage.getItem('ew_jwt');
      if (jwt) h.Authorization = 'Bearer ' + jwt;
    } catch {}
    return h;
  }

  async function api(url, opts = {}) {
    const r = await fetch(url, { credentials: 'same-origin', ...opts, headers: { ...authHeaders(), ...(opts.headers || {}) } });
    if (!r.ok) {
      let msg = 'Request failed (' + r.status + ')';
      try { const d = await r.json(); msg = d.detail || d.message || d.error || msg; } catch {}
      throw new Error(msg);
    }
    if (r.status === 204) return null;
    return r.json();
  }

  function toast(msg) {
    if (typeof window.showToast === 'function') {
      window.showToast(msg);
      return;
    }
    const el = document.getElementById('ew-toast');
    if (el) {
      el.textContent = msg;
      el.hidden = false;
      setTimeout(() => { el.hidden = true; }, 3200);
    }
  }

  function statusBadge(status) {
    const s = String(status || '').toUpperCase();
    const map = {
      PENDING: ['bpp-pill--amber', 'Pending Review'],
      SHORTLISTED: ['bpp-pill--amber', 'Shortlisted'],
      ACCEPTED: ['bpp-pill--green', 'Accepted'],
      HIRED: ['bpp-pill--crimson', 'Hired — Agreement Active'],
      STARTED: ['bpp-pill--crimson', 'Promotion Started'],
      COMPLETED: ['bpp-pill--green', 'Completed ✓'],
      DECLINED: ['bpp-pill--muted', 'Declined'],
      CANCELLED: ['bpp-pill--muted', 'Cancelled'],
      ACTIVE: ['bpp-pill--green', 'Active'],
    };
    const [cls, label] = map[s] || ['bpp-pill--muted', s || 'Active'];
    return `<span class="bpp-pill ${cls}">${esc(label)}</span>`;
  }

  function contractChipHtml(req) {
    if (!req || !req.contractCode) return '';
    const st = String(req.contractStatus || '').replaceAll('_', ' ');
    const pay = String(req.paymentSettlementStatus || '').replaceAll('_', ' ');
    return `<span class="bpp-chip">📄 ${esc(req.contractCode)}${st ? ' · ' + esc(st) : ''}${pay ? ' · ' + esc(pay) : ''}</span>`;
  }

  function rootEl() {
    return document.getElementById('pro-brand-promo-posts-root');
  }

  function updateSidebarBadge() {
    const badge = document.getElementById('brand-promo-posts-nav-badge');
    if (!badge) return;
    const count = state.posts.filter((p) => !p.myRequest).length;
    badge.textContent = String(count);
    badge.hidden = count <= 0;
  }

  function categoriesList() {
    const set = new Set(['ALL']);
    state.posts.forEach((p) => { if (p.category) set.add(p.category); });
    return Array.from(set);
  }

  function isCampaignPost(p) {
    const src = String(p?.postSource || '').toUpperCase();
    return src === 'CAMPAIGN' || src === 'CREATOR_CAMPAIGN' || src === 'BRAND_CAMPAIGN' || src === 'ONSITE_PROJECT' || p?.postTypeLabel === 'Campaign Post';
  }

  function filteredPosts() {
    const ql = state.q.trim().toLowerCase();
    const cat = state.category;
    return state.posts.filter((p) => {
      if (state.typeFilter === 'CAMPAIGN' && !isCampaignPost(p)) return false;
      if (state.typeFilter === 'PROMO' && isCampaignPost(p)) return false;
      if (cat !== 'ALL' && String(p.category || '').toLowerCase() !== cat.toLowerCase()) return false;
      if (!ql) return true;
      return [p.title, p.description, p.brandName, p.category, p.location, p.offerCode, p.deliverables]
        .join(' ').toLowerCase().includes(ql);
    });
  }

  function renderPostCard(p) {
    const req = p.myRequest;
    const isCamp = isCampaignPost(p);
    const customBg = (p.backgroundType === 'color' || p.backgroundType === 'gradient') && p.backgroundValue
      ? `style="background:${esc(p.backgroundValue)};color:#fff;"`
      : '';
    const mediaHtml = p.imageUrl
      ? `<img class="bpp-card-img" src="${esc(p.imageUrl)}" alt="${esc(p.title)}" onerror="this.style.display='none'">`
      : (p.videoUrl
        ? `<div class="bpp-card-media-placeholder"><span>🎥 Video Promotion</span></div>`
        : (isCamp
          ? `<div class="bpp-card-media-placeholder" ${customBg}><span>🎯 ${esc(p.category || 'Campaign Post')}</span></div>`
          : `<div class="bpp-card-media-placeholder"><span>📣 ${esc(p.category || 'Brand Promotion')}</span></div>`));
    const logoHtml = p.brandLogoUrl
      ? `<img class="bpp-brand-logo" src="${esc(p.brandLogoUrl)}" alt="${esc(p.brandName)}" onerror="this.style.display='none'">`
      : `<span class="bpp-brand-avatar">${esc((p.brandName || 'B').slice(0, 2).toUpperCase())}</span>`;

    let actionHtml = '';
    const reqUpper = String(req?.status || '').toUpperCase();
    if (!req || reqUpper === 'DECLINED') {
      actionHtml = `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm bpp-send-btn" data-src="${esc(p.postSource)}" data-id="${esc(p.postId)}">${req ? 'Send New Request' : 'Send Request'}</button>`;
    } else if (reqUpper === 'CANCELLED') {
      actionHtml = `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" disabled>Cancelled</button>`;
    } else if (reqUpper === 'COMPLETED') {
      actionHtml = (isCamp && req.contractId)
        ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm bpp-open-contract" data-contract-id="${esc(req.contractId)}" data-goto-view="contracts">View Contract ✓</button>`
        : `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" disabled>Completed ✓</button>`;
    } else if (reqUpper === 'STARTED' || reqUpper === 'HIRED') {
      actionHtml = isCamp
        ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm bpp-open-contract" data-contract-id="${esc(req.contractId || '')}" data-goto-view="contracts">Open Contract →</button>`
        : `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-goto-view="brand-promotions">Open Brand Promotions →</button>`;
    } else {
      actionHtml = `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" disabled>${reqUpper === 'ACCEPTED' ? 'Accepted ✓' : (reqUpper === 'SHORTLISTED' ? 'Shortlisted ✓' : 'Request Sent')}</button>`;
    }

    return `
      <article class="bpp-card">
        <div class="bpp-card-media">
          ${mediaHtml}
          <span class="bpp-media-cat">${esc(p.postTypeLabel === 'Campaign Post' ? '🎯 Campaign Post' : (p.category || 'Promotion'))}</span>
        </div>
        <div class="bpp-card-body">
          <div class="bpp-brand-row">
            ${logoHtml}
            <div class="bpp-brand-meta">
              <strong>${esc(p.brandName || 'Brand Partner')}</strong>
              <span>${esc(p.location || 'Pan India / Remote')}${p.createdAt ? ' • ' + esc(fmtDate(p.createdAt)) : ''}</span>
            </div>
            ${req ? statusBadge(req.status) : statusBadge('ACTIVE')}
          </div>
          <h3 class="bpp-card-title">${esc(p.title || 'Brand Promotion')}</h3>
          <p class="bpp-card-desc">${esc(p.description || 'Explore this brand promotion post and send your collaboration request.')}</p>
          <div class="bpp-chips">
            ${p.budgetAmount && Number(p.budgetAmount) > 0 ? `<span class="bpp-chip">💰 Budget: ₹${Number(p.budgetAmount).toLocaleString('en-IN')}</span>` : ''}
            ${p.deliverables ? `<span class="bpp-chip">🎬 ${esc(p.deliverables)}</span>` : ''}
            ${p.offerCode ? `<span class="bpp-chip">🏷 Code: ${esc(p.offerCode)}</span>` : ''}
            ${p.platforms ? `<span class="bpp-chip">📱 ${esc(p.platforms)}</span>` : ''}
            ${p.endDate ? `<span class="bpp-chip">⏳ Till ${esc(fmtDate(p.endDate))}</span>` : ''}
            ${p.targetGender === 'FEMALE' ? `<span class="bpp-chip">♀ Female Only</span>` : (p.targetGender === 'MALE' ? `<span class="bpp-chip">♂ Male Only</span>` : (p.targetGender === 'OTHER' ? `<span class="bpp-chip">⚧ Other / Non-Binary</span>` : ''))}
            ${contractChipHtml(req)}
          </div>
          ${req && req.brandNote ? `<div class="bpp-note"><strong>Brand Note:</strong> ${esc(req.brandNote)}</div>` : ''}
          <div class="bpp-card-foot">
            ${actionHtml}
            ${p.websiteUrl ? `<a class="ew-btn ew-btn-outline ew-btn-sm" href="${esc(p.websiteUrl)}" target="_blank" rel="noopener">View Post ↗</a>` : ''}
          </div>
        </div>
      </article>`;
  }

  function renderRequestRow(r) {
    const isCamp = isCampaignPost(r);
    const st = String(r.status || '').toUpperCase();
    let footBtn = '';
    if (st === 'STARTED' || st === 'HIRED' || st === 'COMPLETED') {
      footBtn = isCamp
        ? `<div class="bpp-card-foot" style="margin-top:10px;">
            <button type="button" class="ew-btn ${st === 'COMPLETED' ? 'ew-btn-outline' : 'ew-btn-primary'} ew-btn-sm bpp-open-contract" data-contract-id="${esc(r.contractId || '')}" data-goto-view="contracts">${st === 'COMPLETED' ? 'View Completed Contract ✓' : 'Open Contract &amp; Deliverables →'}</button>
          </div>`
        : (st === 'COMPLETED' ? '' : `
          <div class="bpp-card-foot" style="margin-top:10px;">
            <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-goto-view="brand-promotions">🚀 Open Brand Promotions Workflow →</button>
          </div>`);
    }
    return `
      <article class="bpp-req-card" data-bpp-req-id="${esc(r.id)}" data-bpp-post-id="${esc(r.promoPostId || '')}">
        <div class="bpp-req-head">
          <div>
            <div class="bpp-req-eyebrow">${isCamp ? '🎯 Campaign Post' : '📣 Promo Post'} • ${esc(r.brandName || 'Brand Partner')} • ${esc(fmtDate(r.createdAt))}</div>
            <h3 class="bpp-card-title" style="margin:2px 0 4px;">${esc(r.postTitle)}</h3>
          </div>
          ${statusBadge(r.status)}
        </div>
        <p class="bpp-card-desc" style="margin:6px 0;">${esc(r.message)}</p>
        <div class="bpp-chips">
          <span class="bpp-chip">🎬 ${esc(r.deliverables || 'Instagram Reel')}</span>
          <span class="bpp-chip">💰 ${esc(fmtMoney(r.proposedAmount))}</span>
          ${contractChipHtml(r)}
          ${r.portfolioUrl ? `<a class="bpp-chip" href="${esc(r.portfolioUrl)}" target="_blank" rel="noopener">Portfolio ↗</a>` : ''}
        </div>
        ${r.brandNote ? `<div class="bpp-note"><strong>Brand Response:</strong> ${esc(r.brandNote)}</div>` : ''}
        ${footBtn}
      </article>`;
  }

  function render() {
    const root = rootEl();
    if (!root) return;
    const cats = categoriesList();
    const posts = filteredPosts();
    const campaignCnt = state.posts.filter(isCampaignPost).length;
    const promoCnt = state.posts.length - campaignCnt;
    const pendingCnt = state.myRequests.filter((r) => String(r.status || '').toUpperCase() === 'PENDING').length;
    const acceptedCnt = state.myRequests.filter((r) => ['SHORTLISTED', 'ACCEPTED', 'HIRED', 'STARTED', 'COMPLETED'].includes(String(r.status || '').toUpperCase())).length;

    root.innerHTML = `
      <div class="ew-page-header">
        <div>
          <span class="ew-pay-eyebrow">Brand Collaborations &bull; Direct Requests</span>
          <h1>Brand Promotion Posts</h1>
          <p class="ew-page-subtitle">Browse all active brand promotion &amp; campaign posts and send collaboration requests directly to brands.</p>
        </div>
        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" id="bpp-refresh-btn">↻ Refresh</button>
      </div>

      <div class="bpp-stats">
        <div class="bpp-stat"><strong>${state.posts.length}</strong><span>All Active Posts</span></div>
        <div class="bpp-stat"><strong>${campaignCnt}</strong><span>Campaign Posts</span></div>
        <div class="bpp-stat"><strong>${promoCnt}</strong><span>Promo Posts</span></div>
        <div class="bpp-stat"><strong>${state.myRequests.length}</strong><span>My Requests (${pendingCnt} Pending · ${acceptedCnt} Accepted)</span></div>
      </div>

      <div class="bpp-toolbar">
        <div class="ew-subtabs" role="tablist">
          <button type="button" class="ew-subtab ${state.tab === 'posts' && state.typeFilter === 'ALL' ? 'active' : ''}" data-bpp-tab="posts" data-bpp-type="ALL">All Posts (${state.posts.length})</button>
          <button type="button" class="ew-subtab ${state.tab === 'posts' && state.typeFilter === 'CAMPAIGN' ? 'active' : ''}" data-bpp-tab="posts" data-bpp-type="CAMPAIGN">Campaign Posts (${campaignCnt})</button>
          <button type="button" class="ew-subtab ${state.tab === 'posts' && state.typeFilter === 'PROMO' ? 'active' : ''}" data-bpp-tab="posts" data-bpp-type="PROMO">Promo Posts (${promoCnt})</button>
          <button type="button" class="ew-subtab ${state.tab === 'requests' ? 'active' : ''}" data-bpp-tab="requests">My Requests (${state.myRequests.length})</button>
        </div>
        ${state.tab === 'posts' ? `
          <div class="bpp-filters">
            <input id="bpp-search" class="ew-input ew-search-input" type="search" value="${esc(state.q)}" placeholder="Search brand, title, city, or offer...">
            <select id="bpp-cat" class="ew-select" aria-label="Category">
              ${cats.map((c) => `<option value="${esc(c)}" ${c === state.category ? 'selected' : ''}>${c === 'ALL' ? 'All Categories' : esc(c)}</option>`).join('')}
            </select>
          </div>` : ''}
      </div>

      ${state.tab === 'posts'
        ? (posts.length
            ? `<div class="bpp-grid">${posts.map(renderPostCard).join('')}</div>`
            : `<div class="bpp-empty"><strong>No brand promotion posts found</strong><p>When brands publish promotion posts, they will appear here automatically.</p></div>`)
        : (state.myRequests.length
            ? `<div class="bpp-req-list">${state.myRequests.map(renderRequestRow).join('')}</div>`
            : `<div class="bpp-empty"><strong>No requests sent yet</strong><p>Open All Posts and click Send Request on any promotion post to pitch to the brand.</p></div>`)
      }
      <div id="bpp-modal-host"></div>`;

    root.querySelector('#bpp-refresh-btn')?.addEventListener('click', () => load(true));
    root.querySelectorAll('[data-bpp-tab]').forEach((b) => {
      b.addEventListener('click', () => {
        state.tab = b.dataset.bppTab;
        if (b.dataset.bppType) state.typeFilter = b.dataset.bppType;
        render();
      });
    });
    const searchEl = root.querySelector('#bpp-search');
    if (searchEl) {
      searchEl.addEventListener('input', (e) => {
        state.q = e.target.value;
        const pos = e.target.selectionStart;
        render();
        const next = root.querySelector('#bpp-search');
        if (next) { next.focus(); try { next.setSelectionRange(pos, pos); } catch {} }
      });
    }
    root.querySelector('#bpp-cat')?.addEventListener('change', (e) => { state.category = e.target.value; render(); });
    root.querySelectorAll('.bpp-send-btn').forEach((b) => {
      b.addEventListener('click', () => {
        const post = state.posts.find((p) => p.postSource === b.dataset.src && String(p.postId) === String(b.dataset.id));
        if (post) openRequestModal(post);
      });
    });
    root.querySelectorAll('.bpp-open-contract').forEach((b) => {
      b.addEventListener('click', () => {
        const cid = b.dataset.contractId || '';
        setTimeout(() => {
          if (cid && typeof window.ewProBrandContracts?.open === 'function') {
            window.ewProBrandContracts.open(Number(cid));
          } else if (typeof window.ewProBrandContracts?.load === 'function') {
            window.ewProBrandContracts.load(true);
          }
        }, 160);
      });
    });
  }

  function openRequestModal(post) {
    const host = document.getElementById('bpp-modal-host');
    if (!host) return;
    host.innerHTML = `
      <div class="bpp-modal-backdrop" id="bpp-modal-bg">
        <div class="bpp-modal" role="dialog" aria-modal="true" aria-labelledby="bpp-modal-title">
          <div class="bpp-modal-head">
            <div>
              <div class="bpp-req-eyebrow">${esc(post.brandName || 'Brand Partner')}</div>
              <h2 id="bpp-modal-title" style="margin:2px 0 0;font-size:1.15rem;color:#6e1111;">Send Brand Promotion Request</h2>
            </div>
            <button type="button" class="bpp-modal-close" id="bpp-modal-close" aria-label="Close">&times;</button>
          </div>
          <div class="bpp-modal-sub">Post: <strong>${esc(post.title)}</strong></div>
          <form id="bpp-req-form" class="bpp-form">
            <label>Pitch Message *
              <textarea id="bpp-msg" class="ew-textarea" rows="4" required placeholder="Share why you're a great fit, your audience niche, and how you'll promote this post..."></textarea>
            </label>
            <div class="bpp-form-2">
              <label>Deliverables
                <input id="bpp-deliv" class="ew-input" type="text" value="${esc(post.deliverables || 'Instagram Reel & Story')}" placeholder="e.g., 1 Reel + 2 Stories">
              </label>
              <label>Proposed Fee (₹)
                <input id="bpp-amt" class="ew-input" type="number" min="0" step="100" value="${Number(post.budgetAmount || 0)}" placeholder="0 for Barter / Negotiable">
              </label>
            </div>
            <label>Portfolio / Reel Link (optional)
              <input id="bpp-port" class="ew-input" type="url" placeholder="https://instagram.com/...">
            </label>
            <div class="bpp-modal-actions">
              <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" id="bpp-modal-cancel">Cancel</button>
              <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm" id="bpp-modal-submit">Send Request</button>
            </div>
          </form>
        </div>
      </div>`;

    const close = () => { host.innerHTML = ''; };
    host.querySelector('#bpp-modal-close')?.addEventListener('click', close);
    host.querySelector('#bpp-modal-cancel')?.addEventListener('click', close);
    host.querySelector('#bpp-modal-bg')?.addEventListener('click', (e) => { if (e.target.id === 'bpp-modal-bg') close(); });
    host.querySelector('#bpp-req-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const btn = host.querySelector('#bpp-modal-submit');
      if (btn) { btn.disabled = true; btn.textContent = 'Sending...'; }
      try {
        await api('/api/professional/brand-promo-posts/request', {
          method: 'POST',
          body: JSON.stringify({
            postSource: post.postSource,
            promoPostId: post.postId,
            message: host.querySelector('#bpp-msg').value.trim(),
            deliverables: host.querySelector('#bpp-deliv').value.trim(),
            proposedAmount: Number(host.querySelector('#bpp-amt').value || 0),
            portfolioUrl: host.querySelector('#bpp-port').value.trim(),
          })
        });
        close();
        toast('Request sent to ' + (post.brandName || 'the brand') + '!');
        await load(true);
        window.EWInfluencerPromotions?.load?.();
      } catch (err) {
        if (btn) { btn.disabled = false; btn.textContent = 'Send Request'; }
        toast(err.message);
      }
    });
  }

  async function load(force = false) {
    if (state.loaded && !force) { render(); return; }
    const root = rootEl();
    if (root && !state.loaded) {
      root.innerHTML = '<div class="bpp-empty"><p>Loading brand promotion posts...</p></div>';
    }
    try {
      let reqLoadErr = null;
      const [posts, reqs] = await Promise.all([
        api('/api/professional/brand-promo-posts'),
        api('/api/professional/brand-promo-posts/my-requests').catch((e) => { reqLoadErr = e; return []; }),
      ]);
      if (reqLoadErr) toast('Could not load your requests: ' + reqLoadErr.message);
      state.posts = Array.isArray(posts) ? posts : [];
      state.myRequests = Array.isArray(reqs) ? reqs : [];
      state.loaded = true;
      updateSidebarBadge();
      render();
    } catch (err) {
      if (root) root.innerHTML = `<div class="bpp-empty"><strong>Could not load posts</strong><p>${esc(err.message)}</p></div>`;
    }
  }

  document.addEventListener('click', (e) => {
    const nav = e.target.closest('[data-view="brand-promo-posts"], [data-goto-view="brand-promo-posts"]');
    if (nav) {
      setTimeout(() => load(true), 40);
    }
  });

  async function openRequest(refId, notif) {
    state.tab = 'requests';
    await load(true);
    const root = rootEl();
    if (!root) return;
    const msg = String(notif?.message || notif?.title || '');
    const quoted = (msg.match(/["“']([^"“']{3,90})["”']/) || [])[1] || '';
    const cards = Array.from(root.querySelectorAll('.bpp-req-card'));
    const match = (refId ? cards.find((c) => c.dataset.bppReqId === String(refId) || c.dataset.bppPostId === String(refId)) : null)
      || (quoted ? cards.find((c) => c.textContent.toLowerCase().includes(quoted.toLowerCase())) : null)
      || cards[0];
    if (match && window.EWHighlightElement) window.EWHighlightElement(match);
  }

  window.EW_PRO_BRAND_PROMO_POSTS = { load, render, openRequest };
  setTimeout(() => { if (document.getElementById('brand-promo-posts-nav-badge')) load(false); }, 600);
})();
