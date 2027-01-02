/* Brand Dashboard -> Split Incoming Alerts (Top Header Bell Drawer) & Outbound My Invitations (Left Sidebar)
 * Keeps Incoming and Outbound strictly separated using Entertainment World white & #B81D24 crimson design system.
 */
(function () {
  'use strict';

  const state = {
    brandId: null,
    alerts: [],
    unreadCount: 0,
    alertFilter: 'ALL',
    invitations: [],
    invModule: 'ALL',
    invStatus: 'ALL'
  };

  const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const money = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');
  const fmtDate = (raw) => {
    if (!raw) return '—';
    const d = new Date(String(raw).replace(' ', 'T'));
    if (Number.isNaN(d.getTime())) return String(raw).slice(0, 10);
    return d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
  };

  function isHomePage() {
    const p = location.pathname.toLowerCase();
    return p === '/' || p === '/index.html' || p === '/home';
  }

  function getBid() {
    return state.brandId || window.brandId || Number(sessionStorage.getItem('ew_brand_id') || 0) || 1;
  }

  async function detectBrandSessionOnHome() {
    const cached = Number(sessionStorage.getItem('ew_brand_id') || 0);
    if (cached) { state.brandId = cached; return true; }
    try {
      const r = await fetch('/api/v1/brand/me', { credentials: 'same-origin' });
      if (r.ok) {
        const d = await r.json();
        const id = d?.brandId || d?.id || d?.brand?.id;
        if (id) { state.brandId = Number(id); sessionStorage.setItem('ew_brand_id', String(id)); return true; }
      }
    } catch (_) {}
    return Boolean(sessionStorage.getItem('ew_brand_jwt'));
  }

  async function api(path, opts = {}) {
    const jwt = sessionStorage.getItem('ew_brand_jwt');
    const r = await fetch(`/api/v1/brand/${getBid()}${path}`, {
      credentials: 'same-origin',
      headers: {
        'Content-Type': 'application/json',
        'X-EW-Portal-Role': 'BRAND',
        ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}),
        ...(opts.headers || {})
      },
      ...opts
    });
    if (!r.ok) throw new Error(`HTTP ${r.status}`);
    return r.status === 204 ? null : r.json();
  }

  // ==================== 1. TOP HEADER BELL & SLIDE-OVER DRAWER ====================

  function injectBellButton() {
    if (document.getElementById('ew-brand-bell-btn')) return;
    const contactLink = Array.from(document.querySelectorAll('header a, nav a')).find(
      (a) => a.textContent.trim().toLowerCase() === 'contact'
    );
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.id = 'ew-brand-bell-btn';
    btn.title = 'Alerts & Requests';
    btn.style.cssText = 'position:relative;display:inline-flex;align-items:center;justify-content:center;width:38px;height:38px;border-radius:999px;border:1px solid #e2e8f0;background:#ffffff;color:#0f172a;cursor:pointer;margin-left:10px;box-shadow:0 2px 8px rgba(15,23,42,0.06);flex-shrink:0;';
    btn.innerHTML = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"></path><path d="M13.73 21a2 2 0 0 1-3.46 0"></path></svg><span id="ew-brand-bell-badge" hidden style="position:absolute;top:-4px;right:-4px;min-width:18px;height:18px;padding:0 5px;border-radius:999px;background:#B81D24;color:#ffffff;font-size:10px;font-weight:800;display:inline-flex;align-items:center;justify-content:center;border:2px solid #fff;">0</span>`;
    btn.addEventListener('click', openAlertsDrawer);

    if (contactLink && contactLink.parentElement) {
      const li = contactLink.parentElement.tagName === 'LI' ? contactLink.parentElement : contactLink;
      li.insertAdjacentElement('afterend', btn);
    } else {
      const userBox = document.querySelector('header.top .user');
      if (userBox) userBox.prepend(btn);
    }
  }

  function updateBellBadge() {
    const badge = document.getElementById('ew-brand-bell-badge');
    if (badge) {
      badge.textContent = String(state.unreadCount || 0);
      badge.hidden = !state.unreadCount;
    }
    const heroAlerts = document.getElementById('ovHeroFollowers');
    if (heroAlerts) heroAlerts.textContent = String(state.unreadCount || 0);
  }

  function readStoreKey() { return `ew_brand_read_alerts_${getBid()}`; }
  function loadLocalReadSet() {
    try { return new Set(JSON.parse(localStorage.getItem(readStoreKey()) || '[]')); } catch (_) { return new Set(); }
  }
  function saveLocalReadSet(set) {
    try { localStorage.setItem(readStoreKey(), JSON.stringify(Array.from(set))); } catch (_) {}
  }

  async function refreshAlerts() {
    try {
      const localRead = loadLocalReadSet();
      const [res, adReqs, spnDeals, evEnqs] = await Promise.all([
        api('/alerts').catch(() => ({ items: [] })),
        api('/ad-pipeline/requests').catch(() => []),
        api('/sponsorship-deals').catch(() => []),
        api('/events-venues/enquiries').catch(() => [])
      ]);

      const merged = [];
      const seen = new Set();
      const pushItem = (item) => {
        if (!item || !item.id || seen.has(item.id)) return;
        seen.add(item.id);
        merged.push({ ...item, read: Boolean(item.read) || localRead.has(item.id) });
      };

      (Array.isArray(res?.items) ? res.items : []).forEach(pushItem);

      (Array.isArray(adReqs) ? adReqs : []).forEach((r) => {
        const st = String(r.status || '').toUpperCase();
        if (st === 'APPROVED_AWAITING_PAYMENT' || st === 'QUOTE_SENT') {
          pushItem({
            id: `ad-approved-${r.id}`,
            module: 'ADS',
            moduleLabel: 'Ad Approved',
            message: `Homepage/OTT Ad "${r.campaignTitle}" is approved — payment pending (₹${Number(r.totalFeeInr || 0).toLocaleString('en-IN')}).`,
            targetPage: 'ad-pipeline',
            targetTab: '',
            createdAt: r.quotedAt || r.updatedAt || r.createdAt
          });
        } else if (st === 'REJECTED') {
          pushItem({
            id: `ad-rejected-${r.id}`,
            module: 'ADS',
            moduleLabel: 'Ad Update',
            message: `Ad "${r.campaignTitle}" was rejected${r.rejectionReason ? ': ' + r.rejectionReason : '.'}`,
            targetPage: 'ad-pipeline',
            targetTab: '',
            createdAt: r.updatedAt || r.createdAt
          });
        }
      });

      (Array.isArray(spnDeals) ? spnDeals : []).forEach((d) => {
        if (d.draftMediaUrl && !d.deliverableApproved) {
          pushItem({
            id: `spn-demo-${d.id}-${d.draftSubmittedAt || ''}`,
            module: 'SPONSORSHIPS',
            moduleLabel: 'Demo Submitted',
            message: `${d.productionHouseName || 'Production House'} uploaded a demo / rough cut for "${d.projectTitle}" — ready for review.`,
            targetPage: 'ph-promotion',
            targetTab: 'deals',
            createdAt: d.draftSubmittedAt || d.updatedAt || d.createdAt
          });
        }
        if (d.phSigned && !d.brandSigned) {
          pushItem({
            id: `spn-sign-${d.id}`,
            module: 'SPONSORSHIPS',
            moduleLabel: 'Agreement Signed',
            message: `${d.phSignedBy || d.productionHouseName || 'Studio'} signed the Digital Agreement for "${d.projectTitle}".`,
            targetPage: 'ph-promotion',
            targetTab: 'deals',
            createdAt: d.phSignedAt || d.updatedAt || d.createdAt
          });
        }
      });

      (Array.isArray(evEnqs) ? evEnqs : []).forEach((e) => {
        const st = String(e.status || '').toUpperCase();
        if (st.includes('QUOTE') || st.includes('APPROV') || st.includes('ACCEPT')) {
          pushItem({
            id: `ev-enq-${e.enquiryCode}-${st}`,
            module: 'EVENTS',
            moduleLabel: st.includes('QUOTE') ? 'Event Offer' : 'Event Approved',
            message: `${e.company_name || 'Event Company'} updated "${e.enquiryCode}" to ${e.status}${e.quoteAmount ? ` (₹${Number(e.quoteAmount).toLocaleString('en-IN')})` : ''}.`,
            targetPage: 'events-venues',
            targetTab: '',
            createdAt: e.updatedAt || e.createdAt
          });
        }
      });

      merged.sort((a, b) => String(b.createdAt || '').localeCompare(String(a.createdAt || '')));
      state.alerts = merged;
      state.unreadCount = state.alerts.filter((a) => !a.read).length;
      updateBellBadge();
    } catch (_) {}
  }

  function closeAlertsDrawer() {
    document.getElementById('ew-alerts-drawer-bg')?.remove();
  }

  async function openAlertsDrawer() {
    state.alertFilter = 'ALL';
    await refreshAlerts();
    closeAlertsDrawer();
    const bg = document.createElement('div');
    bg.id = 'ew-alerts-drawer-bg';
    bg.style.cssText = 'position:fixed;inset:0;background:rgba(15,23,42,0.42);z-index:9999;display:flex;justify-content:flex-end;';
    bg.addEventListener('click', (e) => { if (e.target === bg) closeAlertsDrawer(); });

    const panel = document.createElement('aside');
    panel.style.cssText = 'width:min(420px,95vw);height:100%;background:#ffffff;box-shadow:-12px 0 36px rgba(15,23,42,0.16);display:flex;flex-direction:column;';
    bg.appendChild(panel);
    document.body.appendChild(bg);

    const draw = () => {
      const filtered = state.alerts.filter((a) => state.alertFilter === 'ALL' || a.module === state.alertFilter);
      panel.innerHTML = `
        <div style="padding:18px 20px;border-bottom:1px solid #e2e8f0;display:flex;justify-content:space-between;align-items:center;gap:8px;">
          <div>
            <h3 style="margin:0;font-size:1.05rem;color:#0f172a;">Alerts &amp; Requests</h3>
            <div style="font-size:0.75rem;color:#64748b;">${state.unreadCount} unread incoming alerts</div>
          </div>
          <div style="display:flex;gap:8px;align-items:center;">
            <button type="button" id="ew-alerts-readall" style="padding:6px 10px;border-radius:999px;border:1px solid #e2e8f0;background:#fff1f2;color:#B81D24;font-size:0.72rem;font-weight:700;cursor:pointer;">Mark all as read</button>
            <button type="button" id="ew-alerts-close" style="border:0;background:transparent;font-size:1.2rem;cursor:pointer;color:#64748b;">✕</button>
          </div>
        </div>
        <div style="padding:10px 16px;border-bottom:1px solid #e2e8f0;display:flex;gap:6px;flex-wrap:wrap;">
          ${[['ALL', 'All'], ['ADS', 'Ads'], ['SPONSORSHIPS', 'Sponsorships'], ['INFLUENCERS', 'Influencers'], ['EVENTS', 'Events'], ['PAYMENTS', 'Payments']].map(([k, lbl]) => `
            <button type="button" data-af="${k}" style="padding:5px 11px;border-radius:999px;border:1px solid ${state.alertFilter === k ? '#B81D24' : '#e2e8f0'};background:${state.alertFilter === k ? '#B81D24' : '#f8fafc'};color:${state.alertFilter === k ? '#ffffff' : '#334155'};font-size:0.74rem;font-weight:700;cursor:pointer;">${lbl}</button>`).join('')}
        </div>
        <div style="flex:1;overflow-y:auto;padding:12px 16px;display:flex;flex-direction:column;gap:8px;">
          ${filtered.length ? filtered.map((a) => `
            <button type="button" data-alert-id="${esc(a.id)}" data-page="${esc(a.targetPage || 'ph-promotion')}" data-tab="${esc(a.targetTab || '')}" style="text-align:left;padding:12px;border-radius:12px;border:1px solid ${a.read ? '#e2e8f0' : 'rgba(184,29,36,0.35)'};background:${a.read ? '#ffffff' : '#fff1f2'};cursor:pointer;display:block;width:100%;">
              <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;margin-bottom:4px;">
                <span style="font-size:0.68rem;font-weight:800;text-transform:uppercase;color:#B81D24;background:rgba(184,29,36,0.1);padding:2px 8px;border-radius:999px;">${esc(a.moduleLabel)}</span>
                <span style="font-size:0.7rem;color:#64748b;">${fmtDate(a.createdAt)}${a.read ? '' : ' <strong style="color:#B81D24;">●</strong>'}</span>
              </div>
              <div style="font-size:0.82rem;color:#0f172a;line-height:1.4;">${esc(a.message)}</div>
            </button>`).join('') : '<div style="text-align:center;color:#64748b;padding:36px 12px;font-size:0.84rem;">No incoming alerts in this category.</div>'}
        </div>
        ${isHomePage() ? `<div style="padding:12px 16px;border-top:1px solid #e2e8f0;background:#f8fafc;"><a href="/brand/dashboard" style="display:flex;align-items:center;justify-content:center;padding:10px 14px;border-radius:10px;background:#B81D24;color:#ffffff;font-weight:700;font-size:0.84rem;text-decoration:none;">Go to Dashboard &rarr;</a></div>` : ''}`;

      panel.querySelector('#ew-alerts-close')?.addEventListener('click', closeAlertsDrawer);
      panel.querySelectorAll('[data-af]').forEach((b) => b.addEventListener('click', () => { state.alertFilter = b.dataset.af; draw(); }));
      panel.querySelector('#ew-alerts-readall')?.addEventListener('click', () => {
        const ids = state.alerts.map((x) => x.id);
        const localRead = loadLocalReadSet();
        ids.forEach((id) => localRead.add(id));
        saveLocalReadSet(localRead);
        state.alerts.forEach((x) => { x.read = true; });
        state.unreadCount = 0;
        updateBellBadge();
        draw();
        api('/alerts/read-all', { method: 'PATCH', body: JSON.stringify({ ids }) }).catch(() => {});
      });
      panel.querySelectorAll('[data-alert-id]').forEach((b) => b.addEventListener('click', () => {
        const id = b.dataset.alertId;
        const localRead = loadLocalReadSet();
        localRead.add(id);
        saveLocalReadSet(localRead);
        const hit = state.alerts.find((x) => x.id === id);
        if (hit && !hit.read) { hit.read = true; state.unreadCount = Math.max(0, state.unreadCount - 1); updateBellBadge(); }
        api(`/alerts/${encodeURIComponent(id)}/read`, { method: 'PATCH' }).catch(() => {});
        closeAlertsDrawer();
        if (isHomePage()) {
          sessionStorage.setItem('ew_brand_deep_link', JSON.stringify({ page: b.dataset.page, tab: b.dataset.tab || '' }));
          location.href = '/brand/dashboard';
          return;
        }
        if (typeof window.setPage === 'function') window.setPage(b.dataset.page);
        if (b.dataset.page === 'ph-promotion' && b.dataset.tab && window.EW_BRAND_SPONSORSHIP?.render) {
          window.EW_BRAND_SPONSORSHIP.render(getBid(), b.dataset.tab);
        }
      }));
    };
    draw();
  }

  // ==================== 2. LEFT SIDEBAR: MY INVITATIONS (SENT HISTORY) ====================

  function updateSentBadge() {
    const el = document.getElementById('sidebarMyInvitationsCount');
    if (el) el.textContent = String(state.invitations.length || 0);
  }

  async function loadMyInvitationsPage(brandId) {
    if (brandId) state.brandId = brandId;
    const root = document.getElementById('brand-my-invitations-root');
    if (!root) return;
    try {
      const list = await api('/my-invitations');
      state.invitations = Array.isArray(list) ? list : [];
      updateSentBadge();
    } catch (_) {
      state.invitations = [];
    }

    const draw = () => {
      const rows = state.invitations.filter((r) =>
        (state.invModule === 'ALL' || r.module === state.invModule) &&
        (state.invStatus === 'ALL' || r.status === state.invStatus)
      );

      const pill = (s) => {
        const u = String(s || '').toUpperCase();
        if (u === 'ACCEPTED') return 'bph-pill bph-pill-green';
        if (u === 'DECLINED') return 'bph-pill bph-pill-red';
        if (u === 'NEGOTIATING') return 'bph-pill bph-pill-amber';
        return 'bph-pill';
      };

      root.innerHTML = `
        <div class="bph-header">
          <div>
            <h2>My Invitations <span style="font-size:0.9rem;color:var(--bph-muted);font-weight:600;">(Sent History)</span></h2>
            <p>Track all outbound Studio Sponsorship requests, Influencer invitations, and Event enquiries sent by your brand.</p>
          </div>
          <span class="bph-pill">${state.invitations.length} Total Sent</span>
        </div>

        <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;margin-bottom:14px;">
          <div class="bph-subtabs" style="margin:0;border:0;padding:0;">
            ${[['ALL', 'All Sent'], ['SPONSORSHIPS', 'Studio Sponsorships'], ['INFLUENCERS', 'Influencer Invites'], ['EVENTS', 'Event Invites']].map(([k, lbl]) => `
              <button type="button" class="bph-tab ${state.invModule === k ? 'active' : ''}" data-inv-mod="${k}">${lbl}</button>`).join('')}
          </div>
          <select id="ew-inv-status-sel" class="bph-select" style="width:auto;min-width:150px;">
            ${[['ALL', 'All Statuses'], ['PENDING', 'Pending'], ['NEGOTIATING', 'Negotiating'], ['ACCEPTED', 'Accepted'], ['DECLINED', 'Declined']].map(([k, lbl]) => `
              <option value="${k}" ${state.invStatus === k ? 'selected' : ''}>${lbl}</option>`).join('')}
          </select>
        </div>

        <div class="bph-card" style="padding:0;overflow:hidden;">
          ${rows.length ? `<div style="overflow-x:auto;">
            <table style="width:100%;border-collapse:collapse;font-size:0.84rem;">
              <thead>
                <tr style="text-align:left;background:#f8fafc;border-bottom:1px solid #e2e8f0;color:#64748b;font-size:0.74rem;text-transform:uppercase;">
                  <th style="padding:12px 14px;">Recipient</th>
                  <th style="padding:12px 14px;">Project / Campaign Title</th>
                  <th style="padding:12px 14px;">Module Type</th>
                  <th style="padding:12px 14px;">Offer / Budget</th>
                  <th style="padding:12px 14px;">Date Sent</th>
                  <th style="padding:12px 14px;">Status</th>
                  <th style="padding:12px 14px;">Action</th>
                </tr>
              </thead>
              <tbody>
                ${rows.map((r) => `
                  <tr style="border-bottom:1px solid #f1f5f9;">
                    <td style="padding:12px 14px;"><strong>${esc(r.recipient)}</strong></td>
                    <td style="padding:12px 14px;">${esc(r.title)}</td>
                    <td style="padding:12px 14px;"><span class="bph-chip">${esc(r.moduleLabel)}</span></td>
                    <td style="padding:12px 14px;"><strong>${money(r.budget)}</strong></td>
                    <td style="padding:12px 14px;color:#64748b;">${fmtDate(r.dateSent)}</td>
                    <td style="padding:12px 14px;"><span class="${pill(r.status)}">${esc(r.status)}</span></td>
                    <td style="padding:12px 14px;"><button type="button" class="bph-btn bph-btn-ghost" style="padding:5px 10px;font-size:0.75rem;" data-inv-open="${esc(r.targetPage)}" data-inv-tab="${esc(r.targetTab || '')}">View Details</button></td>
                  </tr>`).join('')}
              </tbody>
            </table>
          </div>` : '<div style="padding:36px;text-align:center;color:#64748b;">No outbound invitations match your current filter.</div>'}
        </div>`;

      root.querySelectorAll('[data-inv-mod]').forEach((b) => b.addEventListener('click', () => { state.invModule = b.dataset.invMod; draw(); }));
      root.querySelector('#ew-inv-status-sel')?.addEventListener('change', (e) => { state.invStatus = e.target.value; draw(); });
      root.querySelectorAll('[data-inv-open]').forEach((b) => b.addEventListener('click', () => {
        if (typeof window.setPage === 'function') window.setPage(b.dataset.invOpen);
        if (b.dataset.invOpen === 'ph-promotion' && b.dataset.invTab && window.EW_BRAND_SPONSORSHIP?.render) {
          window.EW_BRAND_SPONSORSHIP.render(getBid(), b.dataset.invTab);
        }
      }));
    };
    draw();
  }

  window.EW_BRAND_INBOX = {
    renderMyInvitations: loadMyInvitationsPage,
    refreshAlerts,
    openAlertsDrawer
  };

  const boot = async () => {
    if (isHomePage()) {
      const ok = await detectBrandSessionOnHome();
      if (!ok) return; // keep Bell hidden for logged-out guest visitors
      injectBellButton();
      refreshAlerts();
      return;
    }
    injectBellButton();
    setTimeout(() => { injectBellButton(); refreshAlerts(); }, 900);
    setTimeout(() => {
      injectBellButton();
      api('/my-invitations').then((list) => { state.invitations = Array.isArray(list) ? list : []; updateSentBadge(); }).catch(() => {});
      // Handle deep-link from Home Page Bell drawer
      try {
        const raw = sessionStorage.getItem('ew_brand_deep_link');
        if (raw) {
          const dl = JSON.parse(raw);
          sessionStorage.removeItem('ew_brand_deep_link');
          if (dl.page && typeof window.setPage === 'function') window.setPage(dl.page);
          if (dl.page === 'ph-promotion' && dl.tab && window.EW_BRAND_SPONSORSHIP?.render) {
            window.EW_BRAND_SPONSORSHIP.render(getBid(), dl.tab);
          }
        }
      } catch (_) {}
    }, 1500);
  };
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot);
  else boot();
})();
