/**
 * Complete Entertainment World Recruiter Dashboard Controller.
 * Implements all video features: Verified Blue Tick Profile, Post Project + Online Audition Script,
 * Project History + Promote/Social Share, View Applications, Smart Search + Excel Export + Bulk Invite/Tag,
 * My Artists Folders, Recommended Platinum Artists, Get Package (3 Passes), and Transaction History.
 */
(() => {
  let state = {
    overview: null,
    activeSection: 'dashboard',
    selectedArtistIds: new Set(),
    appProjectId: null,
    appTab: 'APPLIED',
    appRole: 'ALL',
    appProfType: 'ALL',
    appQuery: '',
    appSort: 'RELEVANCE',
    appAgeMin: '',
    appAgeMax: '',
    appLanguage: '',
    appLocation: '',
    appExperience: '',
    myFolderId: 0,
    myProfType: 'ALL',
    recTier: 'PLATINUM',
    recProjectId: '',
    recProfType: 'ALL',
    txTab: 'PAYMENTS',
    txViewType: 'ALL',
    txTier: 'ALL',
    txSort: 'RECENT',
    txProfType: 'ALL',
    txPayStatus: 'ALL',
    cachedSearchArtists: [],
    cachedApplications: [],
    knownArtistCities: [],
    searchFiltersOpen: false
  };

  const MOVIE_GENRES = [
    'Action', 'Drama', 'Comedy', 'Action Drama', 'Romantic Comedy', 'Romance',
    'Thriller', 'Crime', 'Horror', 'Sci-Fi', 'Mystery', 'Adventure',
    'Fantasy', 'Family', 'Historical', 'Biography', 'Musical',
    'Documentary', 'Animation', 'Psychological Thriller'
  ];

  const PROFESSIONAL_TYPE_GROUPS = [
    {
      label: 'General',
      options: [
        { value: 'ALL', label: 'All (Actor & Influencer)' },
        { value: 'ACTOR', label: 'All Actors' },
        { value: 'INFLUENCER', label: 'Influencers Only' }
      ]
    },
    {
      label: 'Actor Types & Roles',
      options: [
        { value: 'FRESH_FACE', label: 'Fresh Face / Newcomer' },
        { value: 'SENIOR_ARTIST', label: 'Senior Artist / Veteran' },
        { value: 'LEAD_ACTOR', label: 'Lead Actor / Hero' },
        { value: 'LEAD_ACTRESS', label: 'Lead Actress / Heroine' },
        { value: 'MODEL', label: 'Model / Commercial Face' },
        { value: 'VILLAIN', label: 'Villain / Antagonist' },
        { value: 'COMEDIAN', label: 'Comedian / Comedy Artist' },
        { value: 'SUPPORTING_ACTOR', label: 'Side / Supporting Actor' },
        { value: 'CHARACTER_ARTIST', label: 'Character Artist' },
        { value: 'CHILD_ARTIST', label: 'Child Artist' },
        { value: 'ACTION_ARTIST', label: 'Action / Stunt Artist' },
        { value: 'ROMANTIC_ACTOR', label: 'Romantic / Drama Actor' },
        { value: 'THEATRE_ARTIST', label: 'Theatre / Stage Artist' },
        { value: 'CAMEO_ARTIST', label: 'Cameo / Guest Artist' },
        { value: 'JUNIOR_ARTIST', label: 'Junior / Background Artist' },
        { value: 'VOICE_ARTIST', label: 'Voice-over / Dubbing Artist' },
        { value: 'DANCER', label: 'Dancer / Performer' }
      ]
    }
  ];

  function renderProfessionalTypeOptions(selectedVal = 'ALL') {
    const current = selectedVal || 'ALL';
    return PROFESSIONAL_TYPE_GROUPS.map(group => `
      <optgroup label="${EW.esc(group.label)}">
        ${group.options.map(opt => `<option value="${EW.esc(opt.value)}" ${current === opt.value ? 'selected' : ''}>${EW.esc(opt.label)}</option>`).join('')}
      </optgroup>`).join('');
  }

  function renderTopCategoryOptions(filters = {}) {
    const curCat = String(filters.category || 'All').trim();
    const curType = String(filters.professionalType || 'ALL').trim().toUpperCase();
    const selectedToken = (curCat && curCat !== 'All')
      ? `CAT:${curCat}`
      : (curType && curType !== 'ALL' ? `TYPE:${curType}` : '');

    const roleGroup = PROFESSIONAL_TYPE_GROUPS.find(g => g.label === 'Actor Types & Roles')?.options || [];
    const generalExtras = ['Singer', 'Photographer', 'Musician', 'Writer', 'Stand-up Comedian', 'Filmmaker'];

    return `
      <option value="" ${selectedToken === '' ? 'selected' : ''}>All Categories (Hero, Villain, Lead...)</option>
      <optgroup label="Actor Role Categories">
        ${roleGroup.map(opt => {
          const tok = `TYPE:${opt.value}`;
          return `<option value="${EW.esc(tok)}" ${selectedToken === tok ? 'selected' : ''}>${EW.esc(opt.label)}</option>`;
        }).join('')}
      </optgroup>
      <optgroup label="General &amp; Creative">
        <option value="TYPE:ACTOR" ${selectedToken === 'TYPE:ACTOR' ? 'selected' : ''}>All Actors</option>
        <option value="TYPE:INFLUENCER" ${selectedToken === 'TYPE:INFLUENCER' ? 'selected' : ''}>Influencers Only</option>
        ${generalExtras.map(c => {
          const tok = `CAT:${c}`;
          return `<option value="${EW.esc(tok)}" ${selectedToken === tok ? 'selected' : ''}>${EW.esc(c)}</option>`;
        }).join('')}
      </optgroup>`;
  }

  function parseTopCategoryToken(token) {
    const raw = String(token || '').trim();
    if (raw.startsWith('CAT:')) return { professionalType: 'ALL', category: raw.slice(4) || 'All' };
    if (raw.startsWith('TYPE:')) return { professionalType: raw.slice(5) || 'ALL', category: 'All' };
    return { professionalType: 'ALL', category: 'All' };
  }

  function renderGenreOptions(selectedVal = '', includeOther = false) {
    const list = selectedVal && !MOVIE_GENRES.includes(selectedVal) && selectedVal !== 'Other'
      ? [...MOVIE_GENRES, selectedVal]
      : MOVIE_GENRES;
    return list.map(g => `<option value="${EW.esc(g)}" ${selectedVal === g ? 'selected' : ''}>${EW.esc(g)}</option>`).join('')
      + (includeOther ? `<option value="Other" ${selectedVal === 'Other' ? 'selected' : ''}>Other (Specify)</option>` : '');
  }

  function closeModal(id) {
    document.getElementById(id).classList.remove('open');
  }
  window.closeModal = closeModal;

  function closeArtistModal() {
    const vid = document.querySelector('#am-body video');
    if (vid) vid.pause();
    closeModal('artist-modal');
  }
  window.closeArtistModal = closeArtistModal;

  function parseTeamPerms(tm) {
    if (!tm) return new Set();
    const raw = Array.isArray(tm.permissions) ? tm.permissions : String(tm.permissionsJson || '').split(',');
    return new Set(raw.map(x => String(x || '').trim().toUpperCase()).filter(Boolean));
  }

  function hasTeamPerm(...anyPerms) {
    const scope = window.EW_TEAM_SCOPE;
    if (!scope || !scope.isTeamMember) return true;
    return anyPerms.some(p => scope.perms.has(String(p || '').toUpperCase()));
  }

  function computeAllowedSectionsForTeamMember(tm) {
    if (!tm) return null;
    const perms = parseTeamPerms(tm);
    const has = (...req) => req.some(p => perms.has(p));
    const allowed = new Set(['dashboard', 'projects', 'comms', 'notifications', 'messages']);
    if (has('MANAGE_PROJECTS')) {
      allowed.add('casting-posts');
      allowed.add('company-reviews');
    }
    if (has('VIEW_APPLICATIONS', 'SHORTLIST_ARTISTS', 'SCHEDULE_AUDITIONS')) allowed.add('applications');
    if (has('SHORTLIST_ARTISTS', 'VIEW_APPLICATIONS')) allowed.add('selection');
    if (has('MANAGE_PROJECTS', 'SHORTLIST_ARTISTS', 'VIEW_APPLICATIONS')) allowed.add('cast-board');
    if (has('SCHEDULE_AUDITIONS')) {
      allowed.add('auditions');
      allowed.add('audition-requests');
    }
    if (has('VIEW_APPLICATIONS', 'SHORTLIST_ARTISTS')) allowed.add('audition-requests');
    if (has('VIEW_APPLICATIONS', 'SHORTLIST_ARTISTS', 'VERIFY_ACTORS', 'MANAGE_PROJECTS')) {
      allowed.add('search');
      allowed.add('my-artists');
      allowed.add('recommended');
    }
    if (has('MANAGE_CONTRACTS')) allowed.add('contracts');
    if (has('MANAGE_CONTRACTS', 'SHORTLIST_ARTISTS')) allowed.add('my-cast-actors');
    // event-coordination is restricted to Production Houses only
    allowed.add('face-requests');
    allowed.add('face-messages');
    return allowed;
  }

  function applyTeamMemberUiScope(tm) {
    const isTeamMember = !!tm;
    const perms = parseTeamPerms(tm);
    const allowedSections = computeAllowedSectionsForTeamMember(tm);
    window.EW_TEAM_SCOPE = { isTeamMember, member: tm || null, perms, allowedSections, hasPerm: hasTeamPerm };

    document.querySelectorAll('.side-link[data-sec]').forEach(btn => {
      const sec = btn.dataset.sec;
      const ok = !isTeamMember || (allowedSections && allowedSections.has(sec));
      btn.style.display = ok ? '' : 'none';
    });
    const pkgBtn = document.getElementById('side-package-btn');
    if (pkgBtn) pkgBtn.style.display = isTeamMember ? 'none' : '';

    // Hide empty sidebar section labels when all buttons inside that group are hidden
    document.querySelectorAll('.dash-sidebar .side-group-label').forEach(lbl => {
      let el = lbl.nextElementSibling;
      let anyVisible = false;
      while (el && !el.classList.contains('side-group-label')) {
        if (el.classList.contains('side-link') && el.style.display !== 'none') {
          anyVisible = true;
          break;
        }
        el = el.nextElementSibling;
      }
      lbl.style.display = anyVisible ? '' : 'none';
    });

    // Scope topbar nav links matching switchSection('...')
    document.querySelectorAll('.ew-nav-links a[onclick]').forEach(a => {
      const m = String(a.getAttribute('onclick') || '').match(/switchSection\(['"]([^'"]+)['"]\)/);
      if (m) {
        const ok = !isTeamMember || (allowedSections && allowedSections.has(m[1]));
        a.style.display = ok ? '' : 'none';
      }
    });
  }

  async function refreshOverview() {
    try {
      const ov = await EW.api('/api/dashboard/overview');
      state.overview = ov;
      const c = ov.company;
      const tm = ov.teamMember;
      applyTeamMemberUiScope(tm);
      document.getElementById('hdr-studio-badge').innerHTML = `
        <span style="font-weight:600;color:#111827;">${EW.esc(c.companyName)}</span>
        ${c.verifiedBadge ? '<span class="cc-verified-subtle" title="Verified by Entertainment World">Verified</span>' : ''}
        ${tm ? `<span style="font-size:0.72rem; padding:2px 8px; border-radius:999px; background:#F3F4F6; color:#374151; font-weight:600;">${EW.esc(tm.fullName)}</span>` : ''}`;
      document.getElementById('notif-badge').textContent = ov.unreadNotifications;
      const bOther = document.getElementById('side-badge-other');
      if (bOther) bOther.textContent = ov.unreadNotifications ?? 0;
      const bp = document.getElementById('side-badge-projects');
      const ba = document.getElementById('side-badge-apps');
      const bau = document.getElementById('side-badge-auds');
      const baur = document.getElementById('side-badge-aud-reqs');
      const bfr = document.getElementById('side-badge-face-reqs');
      const br = document.getElementById('side-badge-reels');
      if (bp) bp.textContent = ov.activeProjectsCount ?? 0;
      if (ba) ba.textContent = ov.totalApplicationsCount ?? 0;
      if (bau) bau.textContent = ov.upcomingAuditionsCount ?? 0;
      if (baur) baur.textContent = ov.upcomingAuditionsCount ?? 0;
      if (bfr) bfr.textContent = ov.incomingFaceRequestsCount ?? 0;
      if (br) {
        let reelsCount = 0;
        try { reelsCount = (JSON.parse(c.showreelVideosJson || '[]') || []).length; } catch (_) {}
        br.textContent = reelsCount;
      }
      const pkgLabel = document.getElementById('side-package-label');
      const pkgBadge = document.getElementById('side-package-badge');
      const activePlanTierBadge = document.getElementById('side-active-plan-tier');
      if (pkgLabel) pkgLabel.textContent = 'Subscription';
      if (pkgBadge) pkgBadge.style.display = 'none';
      if (activePlanTierBadge) activePlanTierBadge.style.display = 'none';
      renderNotificationsDropdown();
      renderPassGateBanner();
      return ov;
    } catch (err) {
      if (err.status === 401) window.location.href = '/login.html';
      else if (err.status === 403) window.location.href = '/company-status.html';
      else if (err.status === 402) window.openPassRequiredModal?.(err.message);
      else EW.toast(err.message, 'error');
      throw err;
    }
  }
  window.refreshDashboardOverview = refreshOverview;

  window.EW_HAS_ACTIVE_PASS = () => {
    const c = state.overview && state.overview.company;
    return Boolean(c && c.subscriptionActive && c.hasActivePass !== false);
  };

  window.openPassRequiredModal = (customMsg) => {
    const msg = customMsg || 'Take a subscription pass inside your dashboard to unblur actors, watch actor reels/portfolios, and send requests.';
    const titleEl = document.getElementById('am-title');
    const bodyEl = document.getElementById('am-body');
    const modalEl = document.getElementById('artist-modal');
    if (!titleEl || !bodyEl || !modalEl) {
      window.location.href = '/passes.html';
      return;
    }
    titleEl.textContent = 'Subscription Pass Required';
    bodyEl.innerHTML = `
      <div style="text-align:center; padding:18px 10px;">
        <div style="font-size:2.4rem; margin-bottom:10px;">🔒</div>
        <h3 style="margin-bottom:8px;">Unlock Actors &amp; Send Requests</h3>
        <p style="color:var(--text-muted); max-width:480px; margin:0 auto 18px; font-size:0.92rem;">${EW.esc(msg)}</p>
        <div style="display:flex; justify-content:center; gap:10px; flex-wrap:wrap;">
          <button type="button" onclick="closeArtistModal(); switchSection('active-plan');" class="btn btn-primary">Choose Pass in Dashboard →</button>
          <a href="/passes.html" class="btn btn-outline-dark">Compare All Passes →</a>
          <button type="button" onclick="closeArtistModal()" class="btn btn-outline-dark">Continue Previewing</button>
        </div>
      </div>`;
    modalEl.classList.add('open');
  };

  function guardPassAction(msg) {
    if (window.EW_HAS_ACTIVE_PASS()) return true;
    window.openPassRequiredModal(msg);
    return false;
  }

  function renderPassGateBanner() {
    const banner = document.getElementById('ew-casting-pass-banner');
    if (!banner) return;
    if (!state.overview || window.EW_HAS_ACTIVE_PASS()) {
      banner.innerHTML = '';
      banner.setAttribute('hidden', 'hidden');
      return;
    }
    banner.removeAttribute('hidden');
    banner.innerHTML = `
      <div class="ew-pass-banner">
        <div style="max-width:740px;">
          <div style="font-size:0.72rem; letter-spacing:0.08em; text-transform:uppercase; color:var(--gold); font-weight:800;">🔒 SUBSCRIPTION PASS REQUIRED TO UNLOCK TALENT &amp; REQUESTS</div>
          <div style="font-size:1rem; font-weight:800; margin-top:3px;">Take a Subscription Pass to View Actors, Watch Reels &amp; Send Requests</div>
          <div style="font-size:0.84rem; color:rgba(255,255,255,0.82); margin-top:2px;">You can explore your Casting Dashboard freely. Actors remain blurred and watching actors or sending requests is locked until you take a pass.</div>
        </div>
        <a href="/passes.html" class="btn btn-primary btn-sm" style="white-space:nowrap;">Take Subscription Pass →</a>
      </div>`;
  }

  function applyCastingPassGates() {
    renderPassGateBanner();
    if (!state.overview || window.EW_HAS_ACTIVE_PASS()) return;
    const view = document.getElementById('dash-view');
    if (!view) return;
    const sec = state.activeSection || '';

    const blurBox = (el, label = 'Actor Locked · Take Pass', compact = false) => {
      if (!el || el.dataset.ewPassGated === '1') return;
      el.dataset.ewPassGated = '1';
      el.classList.add('ew-pass-blur-card');
      const wrap = document.createElement('div');
      wrap.className = 'ew-pass-blur-inner';
      while (el.firstChild) wrap.appendChild(el.firstChild);
      el.appendChild(wrap);
      const ov = document.createElement('div');
      ov.className = 'ew-pass-lock-overlay';
      ov.style.padding = compact ? '6px 10px' : '14px';
      ov.innerHTML = compact
        ? `<span style="font-size:0.78rem; font-weight:800;">🔒 ${EW.esc(label)}</span>`
        : `<span style="font-size:1.35rem;">🔒</span><strong style="margin-top:4px; font-size:0.9rem;">${EW.esc(label)}</strong><span style="font-size:0.76rem; opacity:0.9; margin:4px 0 8px;">Take a pass to watch actors or send requests</span><a href="/passes.html" class="btn btn-primary btn-sm" onclick="event.stopPropagation()">Take Pass →</a>`;
      ov.addEventListener('click', (e) => {
        if (e.target.closest('a')) return;
        e.preventDefault();
        e.stopPropagation();
        window.openPassRequiredModal();
      });
      el.appendChild(ov);
    };

    view.querySelectorAll('.artist-card:not([data-ew-pass-gated])').forEach(el => blurBox(el, 'Actor Locked · Take Pass'));
    view.querySelectorAll('.cb-actor-chip:not([data-ew-pass-gated]), .cb-cand-card:not([data-ew-pass-gated])')
      .forEach(el => blurBox(el, 'Take Pass to Assign', true));

    if (['auditions', 'audition-requests', 'selection', 'my-cast-actors', 'messages', 'contracts', 'movie-promotions', 'investors'].includes(sec)) {
      view.querySelectorAll('table tbody tr:not([data-ew-pass-gated])').forEach(tr => {
        if (tr.querySelector('td[colspan]')) return;
        tr.dataset.ewPassGated = '1';
        tr.querySelectorAll('td').forEach(td => td.classList.add('ew-pass-blur-inner'));
        tr.style.cursor = 'pointer';
        tr.title = 'Take a subscription pass to unlock';
        tr.addEventListener('click', (ev) => {
          ev.preventDefault();
          ev.stopPropagation();
          window.openPassRequiredModal();
        }, true);
      });
    }
    if (sec === 'auditions') {
      view.querySelectorAll('#dash-view > div > .card:not([data-ew-pass-gated])').forEach(el => {
        if (el.querySelector('img')) blurBox(el, 'Audition Locked · Take Pass');
      });
    }
    if (sec === 'investors') {
      view.querySelectorAll('#inv-dir-grid > .card:not([data-ew-pass-gated]), #inv-dir-grid > div:not([data-ew-pass-gated])').forEach(el => {
        if (el.querySelector('button[onclick*="openPitchInvestorModal"]')) blurBox(el, 'Investor Locked · Take Pass');
      });
    }
  }

  let _ewBlurScheduled = false;
  if (typeof MutationObserver !== 'undefined') {
    const dv = document.getElementById('dash-view');
    if (dv) {
      new MutationObserver(() => {
        if (_ewBlurScheduled) return;
        _ewBlurScheduled = true;
        requestAnimationFrame(() => {
          _ewBlurScheduled = false;
          applyCastingPassGates();
        });
      }).observe(dv, { childList: true, subtree: true });
    }
  }

  function renderNotificationsDropdown() {
    const notifs = (state.overview && state.overview.notifications) || [];
    const panel = document.getElementById('notif-panel');
    panel.innerHTML = `
      <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:10px;">
        <strong>Notifications</strong>
        <button type="button" onclick="markAllRead()" class="btn btn-outline-dark btn-sm" style="padding:3px 9px; font-size:0.72rem;">Mark read</button>
      </div>
      ${notifs.length ? notifs.map((n, idx) => `
        <div class="ew-cc-notif-item" data-notif-idx="${idx}" title="Click to open" style="padding:9px; border-radius:10px; margin-bottom:6px; cursor:pointer; background:${n.readFlag ? '#fdf3e7' : '#fee2e2'}; border:1px solid rgba(139,26,26,0.16); font-size:0.82rem;">
          <div style="font-weight:700; color:#6e1111;">${EW.esc(n.title)}</div>
          <div style="color:#1c100f;">${EW.esc(n.message)}</div>
          <div style="font-size:0.72rem; color:#b91c1c; font-weight:700; margin-top:3px;">Open &rarr;</div>
        </div>`).join('') : '<div style="color:var(--text-muted); font-size:0.84rem;">No notifications yet.</div>'}`;
    panel.querySelectorAll('.ew-cc-notif-item[data-notif-idx]').forEach((el) => {
      el.addEventListener('click', () => {
        const item = notifs[Number(el.dataset.notifIdx)];
        panel.classList.remove('open');
        if (window.EWNotifNavigate && item) window.EWNotifNavigate(item);
      });
    });
  }

  window.toggleNotifications = (ev) => {
    if (ev && typeof ev.stopPropagation === 'function') ev.stopPropagation();
    const panel = document.getElementById('notif-panel');
    if (!panel) return;
    const willOpen = !panel.classList.contains('open');
    if (willOpen && window.EWPlatformHub && typeof window.EWPlatformHub.minimize === 'function') {
      window.EWPlatformHub.minimize();
    }
    panel.classList.toggle('open', willOpen);
  };

  if (!window.__ewNotifOutsideBound) {
    window.__ewNotifOutsideBound = true;
    document.addEventListener('click', (ev) => {
      const panel = document.getElementById('notif-panel');
      if (panel && panel.classList.contains('open') && !ev.target.closest('.notif-wrap')) {
        panel.classList.remove('open');
      }
    });
  }

  window.markAllRead = async () => {
    await EW.api('/api/dashboard/notifications/read-all', { method: 'POST' });
    await refreshOverview();
  };

  function showDashLoading(label = 'Loading section...') {
    document.getElementById('dash-view').innerHTML = `
      <div class="card" style="padding:48px; text-align:center;">
        <div class="ew-spinner" style="margin:0 auto 12px;"></div>
        <div style="font-weight:700; color:var(--text-muted);">${EW.esc(label)}</div>
      </div>`;
  }

  function getPlanCaps() {
    const c = (state.overview && state.overview.company) || {};
    return c.planCapabilities || {};
  }

  function showDashError(title, err) {
    const msg = (err && err.message) ? err.message : 'Something went wrong while loading this section.';
    EW.toast(msg, 'error');
    const isUpgrade = err && err.status === 402;
    document.getElementById('dash-view').innerHTML = `
      <div class="card" style="padding:36px; text-align:center;">
        <div style="font-size:2rem; margin-bottom:8px;">${isUpgrade ? '🔒' : '⚠️'}</div>
        <h3 style="margin-bottom:6px;">${EW.esc(isUpgrade ? 'Subscription Pass Upgrade Required' : title)}</h3>
        <p style="margin:0 auto 16px; max-width:500px; color:var(--text-muted); font-size:0.9rem;">${EW.esc(msg)}</p>
        <div style="display:flex; justify-content:center; gap:10px; flex-wrap:wrap;">
          ${isUpgrade ? `<a href="/passes.html" class="btn btn-primary btn-sm">Upgrade Subscription Pass (-10% vs Market) →</a>` : ''}
          <button type="button" class="btn ${isUpgrade ? 'btn-outline-dark' : 'btn-primary'} btn-sm" onclick="switchSection('${isUpgrade ? 'dashboard' : EW.esc(state.activeSection || 'dashboard')}')">${isUpgrade ? 'Back to Overview' : 'Retry'}</button>
        </div>
      </div>`;
  }

  window.switchSection = async (sec, param = null) => {
    if (window.EW_TEAM_SCOPE?.isTeamMember && window.EW_TEAM_SCOPE.allowedSections && !window.EW_TEAM_SCOPE.allowedSections.has(sec)) {
      document.getElementById('dash-view').innerHTML = `
        <div class="card" style="padding:36px; text-align:center;">
          <h3>Access Restricted for Your Team Role</h3>
          <p style="color:var(--text-muted); max-width:520px; margin:8px auto 16px;">Your Casting Company Manager has scoped your login to specific projects and permissions. Contact your Studio Manager if you need access to this section.</p>
          <button type="button" class="btn btn-primary btn-sm" onclick="switchSection('dashboard')">Back to Overview</button>
        </div>`;
      return;
    }
    const scrollRightPaneTop = () => {
      const mainPane = document.querySelector('.dash-main');
      if (mainPane && mainPane.scrollTop > 0) mainPane.scrollTop = 0;
      if (window.scrollY > 0) window.scrollTo(0, 0);
    };
    // Redirect old/merged route aliases to new canonical section names
    const ALIASES = {
      'applications': 'requests-received',
      'audition-requests': 'auditions',
      'requests-sent': 'auditions',
      'search': 'explore-artist',
      'contracts': 'my-cast-actors',
      'face-messages': 'other',
      'notifications': 'other',
      'comms': 'other',
      'team': 'other',
      'settings': 'other'
    };
    let subParam = param;
    if (sec === 'contracts') subParam = 'agreements';
    else if (sec === 'notifications') subParam = 'notifications';
    else if (sec === 'comms' || sec === 'face-messages') subParam = 'comms';
    else if (sec === 'team') subParam = 'team';
    else if (sec === 'settings') subParam = 'settings';
    if (ALIASES[sec]) {
      sec = ALIASES[sec];
      param = subParam;
    }

    state.activeSection = sec;
    state.selectedArtistIds.clear();
    const activeNavSec = sec === 'send-to-production'
      ? 'selection'
      : (sec === 'bookings-payments'
        ? 'confirmed-by-production'
        : (sec === 'other' && ['notifications', 'comms', 'team', 'settings'].includes(param) ? param : sec));
    document.querySelectorAll('.side-link').forEach(b => b.classList.toggle('active', b.dataset.sec === activeNavSec));
    document.querySelectorAll('.ew-nav-links a[data-nav-sec]').forEach(a => a.classList.toggle('active', a.dataset.navSec === activeNavSec));
    if (['company-reviews', 'reports', 'active-plan', 'other', 'notifications', 'comms', 'team', 'settings'].includes(activeNavSec) && typeof window.toggleCcSidebarMore === 'function') {
      window.toggleCcSidebarMore(true);
    }
    scrollRightPaneTop();
    try {
      const MOVED_TO_PC = new Set(['cast-board', 'production-schedule', 'budget', 'movie-promotions', 'casting-posts', 'movies-reels', 'event-coordination']);
      if (MOVED_TO_PC.has(sec)) {
        EW.toast('This module has moved to the Production Company dashboard.', 'error');
        document.getElementById('dash-view').innerHTML = `
          <div class="card" style="padding:36px; text-align:center;">
            <h3 style="margin:0 0 8px;">Moved to Production Company Dashboard</h3>
            <p style="color:var(--text-muted); margin:0 0 16px;">This tool is now managed directly by Production Companies in their dashboard. Your existing records remain preserved.</p>
            <button type="button" class="btn btn-primary btn-sm" onclick="switchSection('projects')">Go to Casting Projects</button>
          </div>`;
      }
      else if (sec === 'dashboard') await renderDashboardHome();
      else if (sec === 'projects') await renderProjects('ALL', '', param);
      else if (sec === 'post-project') {
        EW.toast('Casting Companies cannot create movie projects. Projects are received when you accept a Face Request.', 'error');
        await renderProjects('ALL', '', null);
      }
      else if (sec === 'requests-received') await renderApplications();
      else if (sec === 'auditions') await EW_OPS.renderAuditions();
      else if (sec === 'requests-sent') { if (window.EW_OPS?.filterAuditions) window.EW_OPS.filterAuditions('source', 'SENT_BY_CC'); else await EW_OPS.renderAuditions(); }
      else if (sec === 'selection') await EW_OPS.renderSelectionPipeline();
      else if (sec === 'send-to-production') await window.EW_FACE_REQUESTS.renderSendToProductionHub(param);
      else if (sec === 'confirmed-by-production') await window.EW_FACE_REQUESTS.renderConfirmedByProductionHub(param);
      else if (sec === 'bookings-payments') await window.EW_FACE_REQUESTS.renderBookingsAndPaymentsHub(param);
      else if (sec === 'my-artists') await renderMyArtists();
      else if (sec === 'explore-artist') await renderSearchArtists();
      else if (sec === 'recommended') await renderRecommended();

      else if (sec === 'messages') await renderOtherHub('comms');
      else if (sec === 'face-requests') await window.EW_FACE_REQUESTS.render(param);
      else if (sec === 'company-reviews') await window.EW_CASTING_REVIEWS.render();
      else if (sec === 'reports') await EW_OPS.renderReports();
      else if (sec === 'other') await renderOtherHub(param || 'notifications');
      else if (sec === 'my-cast-actors') await EW_OPS.renderMyCastActorsHub(param);
      else if (sec === 'active-plan') await renderActivePlanSection();
      else if (sec === 'transactions') await renderTransactions();
    } catch (err) {
      showDashError('Unable to Load Section', err);
    }
    applyCastingPassGates();
    scrollRightPaneTop();
  };

  // ==================== OTHER HUB (Notifications, Communication Center, Team, Settings) ====================
  let otherActiveTab = 'notifications';
  async function renderOtherHub(activeTab) {
    otherActiveTab = ['notifications', 'comms', 'team', 'settings'].includes(activeTab) ? activeTab : 'notifications';
    const root = document.getElementById('dash-view');
    if (!root) return;
    if (otherActiveTab === 'notifications') {
      await window.EW_CASTING_MODULES.renderNotificationsCenter();
    } else if (otherActiveTab === 'comms') {
      await window.EW_CASTING_MODULES.renderCommunicationCenter();
    } else if (otherActiveTab === 'team') {
      await EW_OPS.renderTeam();
    } else if (otherActiveTab === 'settings') {
      await window.EW_CASTING_MODULES.renderSettingsSection();
    }
    if (otherActiveTab === 'comms') {
      const frBar = document.createElement('div');
      frBar.className = 'card';
      frBar.style.cssText = 'padding:12px 16px; margin-bottom:14px; display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:8px;';
      frBar.innerHTML = `
        <span style="font-size:0.86rem; font-weight:700;">Looking for Production Face Request message threads?</span>
        <button type="button" class="btn btn-outline-dark btn-sm" onclick="window.EW_FACE_REQUESTS.renderMessagesHub()">Open Face Request Message Threads →</button>`;
      if (root.firstElementChild) root.insertBefore(frBar, root.firstElementChild);
      else root.appendChild(frBar);
    }
  }

  // ================= 1. DASHBOARD OVERVIEW + KPIs + CHARTS =================
  async function renderDashboardHome() {
    const ov = await refreshOverview();
    const c = ov.company;
    let videos = [];
    let photos = [];
    try { videos = JSON.parse(c.showreelVideosJson || '[]'); } catch (_) {}
    try { photos = JSON.parse(c.portfolioPhotosJson || '[]'); } catch (_) {}

    const chartMonths = (ov.chartData && ov.chartData.monthlyActivity) || [];
    const maxVal = Math.max(1, ...chartMonths.map(m => Math.max(m.applications || 0, m.auditions || 0)));
    const statusMap = (ov.chartData && ov.chartData.applicationsByStatus) || {};
    const totalStatusApps = Math.max(1, ov.totalApplicationsCount || 1);
    const activities = ov.recentActivities || [];

    const docLinks = [
      ['GST Certificate', c.gstCertificatePath, c.gstNumber],
      ['Company Registration', c.companyRegistrationCertificatePath, null],
      ['PAN Document', c.panDocumentPath, c.panNumber],
      ['Business Address Proof', c.businessAddressProofPath, null],
      ['Authorization Letter', c.authorizationLetterPath, null]
    ];

    const latestUpdateText = ov.notifications.length
      ? `${ov.notifications[0].title || ''} — ${ov.notifications[0].message || ''}`
      : 'Welcome to your Entertainment World Casting Dashboard!';
    let isLatestHidden = false;
    try { isLatestHidden = sessionStorage.getItem('ew_hidden_latest_update') === latestUpdateText; } catch (_) {}
    window.hideLatestUpdateBanner = () => {
      const banner = document.getElementById('ew-latest-update-banner');
      const restore = document.getElementById('ew-show-latest-update-wrap');
      if (banner) {
        try { sessionStorage.setItem('ew_hidden_latest_update', banner.dataset.updateKey || latestUpdateText); } catch (_) {}
        banner.setAttribute('hidden', 'hidden');
      }
      if (restore) restore.removeAttribute('hidden');
    };
    window.showLatestUpdateBanner = () => {
      const banner = document.getElementById('ew-latest-update-banner');
      const restore = document.getElementById('ew-show-latest-update-wrap');
      try { sessionStorage.removeItem('ew_hidden_latest_update'); } catch (_) {}
      if (banner) banner.removeAttribute('hidden');
      if (restore) restore.setAttribute('hidden', 'hidden');
    };

    const root = document.getElementById('dash-view');
    const pinSvg = `<svg style="width:14px;height:14px;flex-shrink:0;color:#6B7280;" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"></path><circle cx="12" cy="10" r="3"></circle></svg>`;
    const bellSvg = `<svg style="width:14px;height:14px;flex-shrink:0;color:#6B7280;" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9"></path><path d="M13.73 21a2 2 0 0 1-3.46 0"></path></svg>`;
    const roleLabel = (!c.organizationType || /^production house$/i.test(String(c.organizationType).trim()))
      ? 'Casting Company'
      : c.organizationType;
    const rawCity = String(c.city || '').trim();
    const displayCity = /^beng?l[uo]re?$/i.test(rawCity) || /^bangl?ore$/i.test(rawCity) ? 'Bengaluru' : rawCity;
    const recentActivity = (ov.notifications || []).slice(0, 4);
    const recentProjs = (ov.recentProjects || []).slice(0, 4);

    root.innerHTML = `
      <div id="ew-latest-update-banner" data-update-key="${EW.esc(latestUpdateText)}" class="card" style="padding:11px 16px; margin-bottom:16px; display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px; background:#FFFFFF !important; border:1px solid #E5E7EB !important; border-top:1px solid #E5E7EB !important;" ${isLatestHidden ? 'hidden' : ''}>
        <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;font-size:0.83rem;color:#374151;">
          ${bellSvg}
          <strong style="color:#111827;">Latest Update:</strong>
          <span>${EW.esc(latestUpdateText)}</span>
          ${/face request/i.test(latestUpdateText) ? `<button type="button" onclick="switchSection('face-requests')" class="btn btn-outline-dark btn-sm" style="margin-left:4px;padding:3px 10px;font-size:0.74rem;">Open Face Request →</button>` : ''}
        </div>
        <div style="display:flex; align-items:center; gap:8px; flex-wrap:wrap;">
          ${c.subscriptionActive
            ? `<span class="badge badge-paid" style="cursor:pointer;" onclick="switchSection('active-plan')" title="View Subscription Pass &amp; Quotas">${EW.esc(c.activePassName || 'Active Pass')} · Expires ${EW.esc(c.subscriptionExpiry || '—')}</span>`
            : `<a href="/passes.html" class="btn btn-primary btn-sm" style="padding:4px 10px; font-size:0.74rem;">Take Subscription Pass</a>`}
          <button type="button" onclick="hideLatestUpdateBanner()" class="btn btn-outline-dark btn-sm" style="padding:4px 10px; font-size:0.74rem;" title="Dismiss update banner">Dismiss &times;</button>
        </div>
      </div>

      <div class="profile-hero" style="align-items:center; border:1px solid #E5E7EB !important; border-top:1px solid #E5E7EB !important;">
        <div style="display:flex; gap:18px; align-items:center; flex:1; min-width:260px; flex-wrap:wrap;">
          <img src="${EW.safeImg(c.companyLogoPath, c.companyName)}" alt="Company Logo" class="profile-logo">
          <div style="flex:1; min-width:200px;">
            <div style="display:flex; align-items:center; gap:10px; flex-wrap:wrap;">
              <h1 style="font-size:1.45rem; font-weight:700; color:#111827; margin:0; letter-spacing:-0.01em;">${EW.esc(c.companyName)}</h1>
              ${c.verifiedBadge ? '<span class="cc-verified-subtle" title="Verified by Entertainment World">Verified</span>' : ''}
              <span id="ew-show-latest-update-wrap" ${isLatestHidden ? '' : 'hidden'}>
                <button type="button" onclick="showLatestUpdateBanner()" class="btn btn-outline-dark btn-sm" style="padding:2px 9px; font-size:0.72rem; border-radius:999px;" title="Show Latest Update banner">Show Update</button>
              </span>
            </div>
            <div style="display:flex; align-items:center; gap:6px; flex-wrap:wrap; color:#6B7280; font-size:0.86rem; margin:5px 0 12px;">
              <span>${EW.esc(roleLabel)}</span>
              <span>&middot;</span>
              <span style="display:inline-flex; align-items:center; gap:4px;">${pinSvg} ${EW.esc(displayCity)}${c.state ? ', ' + EW.esc(c.state) : ''}</span>
            </div>
            <div style="display:flex; gap:8px; flex-wrap:wrap; align-items:center; font-size:0.82rem;">
              <button type="button" onclick="openFollowersModal('followers')" title="View followers list">
                <strong>${Number(c.followersCount ?? 0)}</strong> Followers
              </button>
              <button type="button" onclick="openFollowersModal('following')" title="View studio following list">
                <strong>${Number(c.followingCount ?? 0)}</strong> Following
              </button>
              <button type="button" onclick="openFollowersModal('requests')" title="Accept or decline incoming follow requests">
                <strong>${Number(c.followRequestsCount ?? 0)}</strong> Requests
              </button>
              <span style="color:#6B7280; padding:0 4px;"><strong style="color:#111827;">${ov.activeProjectsCount}</strong> Active projects</span>
              <span style="color:#6B7280; padding:0 4px;"><strong style="color:#111827;">${ov.profilesViewedCount ?? 0}</strong> Profiles viewed</span>
            </div>
          </div>
        </div>
        <div style="display:flex; gap:10px; flex-wrap:wrap; align-items:center;">
          ${hasTeamPerm('SCHEDULE_AUDITIONS') ? `<button type="button" onclick="EW_OPS.openScheduleAuditionModal()" class="btn btn-primary btn-sm">+ Schedule Audition</button>` : ''}
          <button type="button" onclick="switchSection('face-requests')" class="btn btn-outline-dark btn-sm">Incoming Face Requests (${ov.incomingFaceRequestsCount ?? 0})</button>
        </div>
      </div>

      ${ov.teamMember ? `
        <div class="card" style="padding:14px 18px; margin-bottom:16px; border:1px solid #E5E7EB !important; border-left:3px solid #8B1A1A !important;">
          <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:8px;">
            <div style="font-size:0.86rem; color:#374151;">
              <strong style="color:#111827;">Team Member Access:</strong> ${EW.esc(ov.teamMember.fullName)} · <span class="badge badge-neutral">${EW.esc(ov.teamMember.roleTitle)}</span>
              <span style="margin-left:8px; font-size:0.82rem; color:#6B7280;">Assigned Projects: <strong>${EW.esc(ov.teamMember.assignedProjectNames || 'None assigned yet')}</strong></span>
            </div>
            <div style="display:flex; gap:6px; flex-wrap:wrap;">
              ${(ov.teamMember.permissions || []).map(p => `<span class="badge badge-approved" style="font-size:0.7rem;">${EW.esc(p)}</span>`).join('') || '<span class="badge badge-pending">Read-Only</span>'}
            </div>
          </div>
        </div>` : ''}

      <div class="kpi-grid" style="grid-template-columns:repeat(4, minmax(0,1fr)); gap:14px; margin-bottom:18px;">
        <div class="kpi-card" style="cursor:pointer; border:1px solid #E5E7EB !important; border-top:1px solid #E5E7EB !important;" onclick="switchSection('projects')">
          <div class="kpi-label">Active Cast Boards</div>
          <div class="kpi-val mono">${ov.activeProjectsCount ?? 0}</div>
          <div class="kpi-sub">${ov.totalProjectsCount ?? 0} total briefs</div>
        </div>
        <div class="kpi-card" style="cursor:pointer; border:1px solid #E5E7EB !important; border-top:1px solid #E5E7EB !important;" onclick="switchSection('requests-received')">
          <div class="kpi-label">Total Applications</div>
          <div class="kpi-val mono">${ov.totalApplicationsCount ?? 0}</div>
          <div class="kpi-sub">${ov.totalActorsCount ?? 0} registered artists</div>
        </div>
        <div class="kpi-card" style="cursor:pointer; border:1px solid #E5E7EB !important; border-top:1px solid #E5E7EB !important;" onclick="switchSection('selection')">
          <div class="kpi-label">Shortlisted Artists</div>
          <div class="kpi-val mono">${ov.shortlistedCount ?? 0}</div>
          <div class="kpi-sub">${ov.selectedCount ?? 0} selected · ${ov.activeContractsCount ?? 0} contracts</div>
        </div>
        <div class="kpi-card" style="cursor:pointer; border:1px solid #E5E7EB !important; border-top:1px solid #E5E7EB !important;" onclick="switchSection('auditions')">
          <div class="kpi-label">Upcoming Auditions</div>
          <div class="kpi-val mono">${ov.upcomingAuditionsCount ?? 0}</div>
          <div class="kpi-sub">Online &amp; studio slots</div>
        </div>
      </div>

      <div style="display:grid; grid-template-columns:repeat(2, minmax(0,1fr)); gap:16px; margin-bottom:18px;">
        <div class="card" style="padding:18px 20px; border:1px solid #E5E7EB !important; border-top:1px solid #E5E7EB !important;">
          <div style="display:flex; justify-content:space-between; align-items:center; gap:8px; margin-bottom:12px;">
            <h3 style="margin:0; font-size:0.98rem; color:#111827;">Upcoming Auditions</h3>
            <div style="display:flex; gap:6px; align-items:center;">
              ${hasTeamPerm('SCHEDULE_AUDITIONS') ? `<button type="button" onclick="EW_OPS.openScheduleAuditionModal()" class="btn btn-outline-dark btn-sm" style="padding:4px 10px; font-size:0.74rem;">+ Schedule</button>` : ''}
              <button type="button" onclick="switchSection('auditions')" class="btn btn-outline-dark btn-sm" style="padding:4px 10px; font-size:0.74rem;">View All</button>
            </div>
          </div>
          ${Number(ov.upcomingAuditionsCount || 0) > 0 ? `
            <div style="display:flex; flex-direction:column; gap:8px;">
              ${recentProjs.slice(0, 3).map(p => `
                <div style="padding:10px 12px; border:1px solid #E5E7EB; border-radius:10px; display:flex; justify-content:space-between; align-items:center; gap:8px; cursor:pointer;" onclick="switchSection('auditions')">
                  <div style="min-width:0;">
                    <div style="font-weight:600; font-size:0.86rem; color:#111827; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">${EW.esc(p.projectTitle)}</div>
                    <div style="font-size:0.75rem; color:#6B7280;">${EW.esc(p.category || 'Casting')} · ${EW.esc(p.location || displayCity)}</div>
                  </div>
                  <span class="badge badge-neutral" style="font-size:0.7rem;">Review</span>
                </div>`).join('')}
            </div>` : `
            <div style="padding:20px 14px; border:1px dashed #E5E7EB; border-radius:10px; text-align:center; background:#F9FAFB;">
              <div style="font-size:0.86rem; color:#374151; font-weight:600; margin-bottom:4px;">No upcoming auditions scheduled</div>
              <div style="font-size:0.78rem; color:#6B7280; margin-bottom:10px;">Schedule an audition slot to evaluate shortlisted talent.</div>
              ${hasTeamPerm('SCHEDULE_AUDITIONS') ? `<button type="button" onclick="EW_OPS.openScheduleAuditionModal()" class="btn btn-primary btn-sm">+ Schedule Audition</button>` : ''}
            </div>`}
        </div>

        <div class="card" style="padding:18px 20px; border:1px solid #E5E7EB !important; border-top:1px solid #E5E7EB !important;">
          <div style="display:flex; justify-content:space-between; align-items:center; gap:8px; margin-bottom:12px;">
            <h3 style="margin:0; font-size:0.98rem; color:#111827;">Recent Applications &amp; Activity</h3>
            <button type="button" onclick="switchSection('requests-received')" class="btn btn-outline-dark btn-sm" style="padding:4px 10px; font-size:0.74rem;">Open Inbox</button>
          </div>
          ${recentActivity.length ? `
            <div style="display:flex; flex-direction:column; gap:8px;">
              ${recentActivity.map(n => `
                <div style="padding:10px 12px; border:1px solid #E5E7EB; border-radius:10px; cursor:pointer;" onclick="switchSection(${/face request/i.test(n.title || '') ? "'face-requests'" : "'requests-received'"})">
                  <div style="font-weight:600; font-size:0.84rem; color:#111827;">${EW.esc(n.title || 'Activity Update')}</div>
                  <div style="font-size:0.76rem; color:#6B7280; margin-top:2px; display:-webkit-box; -webkit-line-clamp:1; -webkit-box-orient:vertical; overflow:hidden;">${EW.esc(n.message || '')}</div>
                </div>`).join('')}
            </div>` : `
            <div style="padding:20px 14px; border:1px dashed #E5E7EB; border-radius:10px; text-align:center; background:#F9FAFB;">
              <div style="font-size:0.86rem; color:#374151; font-weight:600; margin-bottom:4px;">All caught up</div>
              <div style="font-size:0.78rem; color:#6B7280;">New artist applications and face request updates will appear here.</div>
            </div>`}
        </div>
      </div>

      <div style="display:grid; grid-template-columns:1.1fr 0.9fr 1fr; gap:18px; margin-bottom:20px;">
        <div class="card" style="padding:20px;">
          <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:10px;">
            <h3 style="font-size:1.02rem;">6-Month Casting Activity</h3>
            <span style="font-size:0.74rem; color:var(--text-muted); font-weight:700;">Apps vs Auditions</span>
          </div>
          <div style="display:grid; grid-template-columns:repeat(${chartMonths.length || 6}, 1fr); gap:8px; align-items:end; height:150px;">
            ${chartMonths.map(m => {
              const appH = Math.max(8, Math.round(((m.applications || 0) / maxVal) * 105));
              const audH = Math.max(8, Math.round(((m.auditions || 0) / maxVal) * 105));
              return `
                <div style="text-align:center;">
                  <div style="display:flex; gap:3px; justify-content:center; align-items:flex-end; height:112px;">
                    <div title="${m.applications} Applications" style="width:14px; height:${appH}px; background:var(--crimson); border-radius:4px 4px 0 0;"></div>
                    <div title="${m.auditions} Auditions" style="width:14px; height:${audH}px; background:var(--bg-obsidian); border-radius:4px 4px 0 0;"></div>
                  </div>
                  <div style="font-size:0.7rem; font-weight:700; margin-top:4px;">${EW.esc(m.label)}</div>
                </div>`;
            }).join('')}
          </div>
        </div>

        <div class="card" style="padding:20px;">
          <h3 style="font-size:1.02rem; margin-bottom:10px;">Pipeline Funnel</h3>
          <div style="display:flex; flex-direction:column; gap:8px;">
            ${['APPLIED', 'SHORTLISTED', 'INVITED', 'SELECTED', 'REJECTED'].map(k => {
              const cnt = statusMap[k] || 0;
              const pct = Math.round((cnt / totalStatusApps) * 100);
              return `
                <div>
                  <div style="display:flex; justify-content:space-between; font-size:0.78rem; font-weight:700;">
                    <span>${k}</span><span class="mono">${cnt}</span>
                  </div>
                  <div style="height:7px; background:#EAE4D8; border-radius:999px; overflow:hidden; margin-top:2px;">
                    <div style="height:100%; width:${pct}%; background:${k === 'SELECTED' ? '#0D7F44' : k === 'REJECTED' ? '#9B1C1C' : 'var(--crimson)'};"></div>
                  </div>
                </div>`;
            }).join('')}
          </div>
        </div>

        <div class="card" style="padding:20px;">
          <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:10px;">
            <h3 style="font-size:1.02rem;">Recent Activities</h3>
            <button type="button" onclick="switchSection('reports')" class="btn btn-outline-dark btn-sm" style="padding:3px 9px; font-size:0.72rem;">Full Report</button>
          </div>
          <div style="display:flex; flex-direction:column; gap:8px; max-height:175px; overflow-y:auto;">
            ${activities.map(act => `
              <div style="padding:8px 10px; border-radius:10px; background:var(--bg-ivory); font-size:0.8rem;">
                <div style="font-weight:700; color:var(--bg-obsidian);">${EW.esc(act.title)}</div>
                <div style="color:var(--text-muted); font-size:0.74rem;">${EW.esc(act.subtitle)}</div>
              </div>`).join('') || '<p style="color:var(--text-muted); font-size:0.84rem;">No recent activity recorded.</p>'}
          </div>
        </div>
      </div>

      <div class="card" style="padding:22px; margin-bottom:20px;">
        <h3 style="margin-bottom:8px;">Company Profile</h3>
        <p style="margin:0; color:var(--text-body);">${EW.esc(c.companyDescription)}</p>
        <div style="margin-top:12px; display:flex; gap:10px; flex-wrap:wrap; font-size:0.84rem; color:var(--text-muted);">
          <span><strong>Representative:</strong> ${EW.esc(c.representativeName)}</span>
          ${c.website ? `<span>· <strong>Website:</strong> <a href="${EW.esc(c.website)}" target="_blank" style="color:var(--crimson);">${EW.esc(c.website)}</a></span>` : ''}
          ${c.talentSought ? `<span>· <strong>Looking for:</strong> ${EW.esc(c.talentSought)}</span>` : ''}
        </div>
      </div>

      <div class="card" style="padding:20px; margin-bottom:20px;">
        <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px; margin-bottom:12px;">
          <div>
            <h3 style="font-size:1.05rem;">Studio KYC &amp; Document Verification</h3>
            <div style="font-size:0.8rem; color:var(--text-muted);">${c.verifiedBy ? `Verified by ${EW.esc(c.verifiedBy)}` : 'Verification Status'} ${c.verificationDate ? 'on ' + EW.esc(c.verificationDate) : ''}</div>
          </div>
          <div style="display:flex; gap:6px; flex-wrap:wrap;">
            <span class="badge ${EW.badgeClass(c.documentVerification)}">Docs: ${EW.esc(c.documentVerification || 'Pending')}</span>
            <span class="badge ${EW.badgeClass(c.emailVerification)}">Email: ${EW.esc(c.emailVerification || 'Not verified')}</span>
            <span class="badge ${EW.badgeClass(c.mobileVerification)}">Mobile: ${EW.esc(c.mobileVerification || 'Not verified')}</span>
          </div>
        </div>
        <div style="display:grid; grid-template-columns:repeat(5, 1fr); gap:10px;">
          ${docLinks.map(([lbl, path, num]) => `
            <div style="padding:10px 12px; border:1px solid var(--border-light); border-radius:12px; background:var(--bg-ivory); font-size:0.8rem;">
              <div style="font-weight:700; margin-bottom:4px;">${lbl}</div>
              ${num ? `<div class="mono" style="font-size:0.74rem; color:var(--text-muted); margin-bottom:4px;">${EW.esc(num)}</div>` : ''}
              ${path ? `<a href="${EW.esc(path)}" target="_blank" style="color:var(--crimson); font-weight:700; font-size:0.78rem;">View Document ↗</a>` : '<span style="color:var(--text-muted); font-size:0.76rem;">On file / Not uploaded</span>'}
            </div>`).join('')}
        </div>
      </div>

      <div style="display:grid; grid-template-columns: 1.5fr 1fr; gap:20px;">
        <div>
          <div class="card" style="padding:22px; margin-bottom:20px;">
            <div style="display:flex; justify-content:space-between; align-items:center; gap:10px; flex-wrap:wrap; margin-bottom:14px;">
              <div>
                <h3 style="margin-bottom:2px;">Movies, Reels &amp; Showreels</h3>
                <div style="font-size:0.78rem; color:var(--text-muted);">Visible on your studio profile across Professional, Event &amp; Vendor dashboards</div>
              </div>
              <div style="display:flex; align-items:center; gap:8px;">
                <span class="badge badge-neutral">${videos.length} Added</span>
                <button type="button" onclick="switchSection('movies-reels')" class="btn btn-primary btn-sm">+ Add Movies &amp; Reels</button>
              </div>
            </div>
            <div style="display:grid; grid-template-columns:repeat(2, 1fr); gap:12px;">
              ${videos.length ? videos.map((v, idx) => {
                const itemId = v.id || `idx-${idx}`;
                return `
                <div style="border-radius:14px; overflow:hidden; border:1px solid var(--border-light); background:#fff; display:flex; flex-direction:column;">
                  <div style="position:relative; height:128px; background:#14131B; cursor:pointer;" onclick="playVideoModal('${EW.esc(v.url || '')}', '${EW.esc(v.title || '')}', '${EW.esc(v.thumb || '')}', '${EW.esc(v.description || '')}')">
                    ${v.thumb ? `<img src="${EW.esc(v.thumb)}" style="width:100%; height:100%; object-fit:cover; opacity:0.84;">` : ''}
                    <div style="position:absolute; top:8px; left:8px;"><span class="badge badge-showcase" style="font-size:0.68rem;">${EW.esc(v.category || 'Reel')}</span></div>
                    <div style="position:absolute; inset:0; display:grid; place-items:center;"><span style="width:42px; height:42px; border-radius:50%; background:var(--crimson); color:#FFF; display:grid; place-items:center;">▶</span></div>
                  </div>
                  <div style="padding:10px 12px; display:flex; flex-direction:column; gap:4px; flex:1;">
                    <div style="font-weight:700; font-size:0.86rem;">${EW.esc(v.title)}${v.releaseYear ? ` <span style="color:var(--text-muted); font-weight:500;">(${EW.esc(v.releaseYear)})</span>` : ''}</div>
                    ${v.description ? `<div style="font-size:0.78rem; color:var(--text-muted);">${EW.esc(v.description)}</div>` : ''}
                    <div style="display:flex; justify-content:flex-end; margin-top:auto; padding-top:6px;">
                      <button type="button" onclick="removeMovieReel('${EW.esc(itemId)}', false)" class="btn btn-outline-dark btn-sm" style="padding:3px 9px; font-size:0.72rem;">Remove</button>
                    </div>
                  </div>
                </div>`;
              }).join('') : `
                <div style="grid-column:span 2; padding:22px; border:1px dashed var(--border-light); border-radius:14px; text-align:center; background:var(--bg-ivory);">
                  <p style="margin:0 0 10px; color:var(--text-muted);">No movies or reels added yet. Add your productions and reels so actors, event organizers, and vendors can view your portfolio.</p>
                  <button type="button" onclick="switchSection('movies-reels')" class="btn btn-primary btn-sm">+ Add Your First Movie / Reel</button>
                </div>`}
            </div>
          </div>

          <div class="card" style="padding:22px;">
            <h3 style="margin-bottom:14px;">Studio Photos &amp; Posters</h3>
            <div style="display:grid; grid-template-columns:repeat(4, 1fr); gap:10px;">
              ${photos.length ? photos.map(ph => `<img src="${EW.esc(ph)}" style="width:100%; aspect-ratio:1/1; object-fit:cover; border-radius:12px;">`).join('') : '<div style="grid-column:span 4; color:var(--text-muted); font-size:0.85rem;">Upload movie posters or reels to populate your studio gallery.</div>'}
            </div>
          </div>
        </div>

        <div class="card" style="padding:22px;">
          <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:12px;">
            <h3>Casting Projects</h3>
            <button type="button" onclick="switchSection('projects')" class="btn btn-outline-dark btn-sm">View All</button>
          </div>
          ${ov.recentProjects.map(p => `
            <div style="padding:12px; border:1px solid var(--border-light); border-radius:12px; margin-bottom:10px;">
              <div style="display:flex; justify-content:space-between; gap:6px; align-items:center; flex-wrap:wrap;">
                <div style="font-weight:800; font-size:0.92rem;">${EW.esc(p.projectTitle)}</div>
                <div style="display:flex; gap:4px; align-items:center;">
                  <span class="badge ${p.projectSource === 'FACE_REQUEST' || p.sourceFaceRequestId ? 'badge-approved' : 'badge-pending'}" style="font-size:0.62rem;">${p.projectSource === 'FACE_REQUEST' || p.sourceFaceRequestId ? 'From PC' : 'Legacy'}</span>
                  <span class="badge ${EW_OPS.opBadge(p.workflowStatus || p.status)}" style="font-size:0.65rem;">${EW.esc(String(p.workflowStatus || p.status || '').replace(/_/g, ' '))}</span>
                </div>
              </div>
              <div style="font-size:0.78rem; color:var(--text-muted); margin:3px 0 8px;">${p.productionHouseName ? EW.esc(p.productionHouseName) + ' · ' : ''}${p.applicationsCount || 0} Applications</div>
              <div style="display:flex; gap:8px; flex-wrap:wrap;">
                <button type="button" onclick="switchSection('projects')" class="btn btn-dark btn-sm" style="padding:5px 10px; font-size:0.74rem;">Open Project</button>
                <button type="button" onclick="openProjectApplications(${p.id})" class="btn btn-outline-dark btn-sm" style="padding:5px 10px; font-size:0.74rem;">Apps (${p.applicationsCount || 0})</button>
              </div>
            </div>`).join('') || '<p style="color:var(--text-muted);">Accept a Face Request to receive your first working project.</p>'}
        </div>
      </div>`;
  }

  window.openFollowersModal = async (initialTab = 'followers') => {
    const titleEl = document.getElementById('am-title');
    const bodyEl = document.getElementById('am-body');
    const modalEl = document.getElementById('artist-modal');
    if (!modalEl || !titleEl || !bodyEl) return;
    let activeTab = initialTab || 'followers';
    let searchTerm = '';
    titleEl.textContent = 'Studio Network — Requests, Followers & Following';
    bodyEl.innerHTML = '<div style="padding:28px; text-align:center; color:var(--text-muted);">Loading network...</div>';
    modalEl.classList.add('open');

    const loadAndRender = async () => {
      try {
        const data = await EW.api('/api/dashboard/followers');
        const followers = data.followers || [];
        const following = data.following || [];
        const requests = data.incomingRequests || [];
        const discover = data.discover || [];
        const fCount = Number(data.followersCount ?? followers.length);
        const fgCount = Number(data.followingCount ?? following.length);
        const reqCount = Number(data.incomingRequestsCount ?? requests.length);
        titleEl.textContent = `Studio Social Network (${reqCount} Requests · ${fCount} Followers · ${fgCount} Following)`;

        const renderPersonMeta = (p) => `
          <div style="display:flex; align-items:center; gap:12px; min-width:0;">
            <img src="${EW.safeImg(p.profilePhotoUrl, p.fullName)}" alt="${EW.esc(p.fullName)}" style="width:44px; height:44px; border-radius:12px; object-fit:cover; flex-shrink:0;">
            <div style="min-width:0;">
              <div style="display:flex; align-items:center; gap:6px; flex-wrap:wrap;">
                <strong style="font-size:0.94rem;">${EW.esc(p.fullName)}</strong>
                ${p.verified ? '<span class="blue-tick" title="Verified Account">✓</span>' : ''}
                <span class="badge badge-neutral" style="font-size:0.7rem;">${EW.esc(p.roleDisplayName || p.role || 'Member')}</span>
              </div>
              <div style="font-size:0.78rem; color:var(--text-muted); margin-top:2px;">
                ${EW.esc([p.professionalCategory || p.organizationName, p.city].filter(Boolean).join(' · ') || 'Entertainment World Member')}
              </div>
            </div>
          </div>`;

        const draw = () => {
          let content = '';
          if (activeTab === 'requests') {
            content = requests.length ? `
              <div style="display:flex; flex-direction:column; gap:10px; max-height:400px; overflow-y:auto;">
                ${requests.map(r => `
                  <div style="display:flex; justify-content:space-between; align-items:center; gap:12px; padding:10px 12px; border:1px solid #fecdd3; border-radius:12px; background:#fff9fa; flex-wrap:wrap;">
                    ${renderPersonMeta(r)}
                    <div style="display:flex; gap:6px; align-items:center; flex-wrap:wrap;">
                      <span style="font-size:0.74rem; color:var(--text-muted);">${r.requestedAt ? EW.esc(String(r.requestedAt).slice(0, 10)) : ''}</span>
                      <button type="button" class="btn btn-primary btn-sm" data-soc-accept="${r.requestId}">✓ Accept</button>
                      <button type="button" class="btn btn-outline-dark btn-sm" data-soc-decline="${r.requestId}">Decline</button>
                    </div>
                  </div>`).join('')}
              </div>` : `
              <div style="padding:28px; text-align:center; border:1px dashed var(--border-light); border-radius:14px; background:var(--bg-ivory);">
                <div style="font-size:1.8rem; margin-bottom:6px;">📥</div>
                <h4 style="margin:0 0 6px;">No Pending Requests</h4>
                <p style="margin:0; font-size:0.85rem; color:var(--text-muted);">Incoming follow and mutual connection requests from members appear here for you to Accept or Decline.</p>
              </div>`;
          } else if (activeTab === 'following') {
            content = following.length ? `
              <div style="display:flex; flex-direction:column; gap:10px; max-height:400px; overflow-y:auto;">
                ${following.map(f => `
                  <div style="display:flex; justify-content:space-between; align-items:center; gap:12px; padding:10px 12px; border:1px solid var(--border-light); border-radius:12px; background:var(--bg-ivory); flex-wrap:wrap;">
                    ${renderPersonMeta(f)}
                    <div style="display:flex; gap:8px; align-items:center;">
                      ${f.followsMe ? '<span class="badge badge-approved" style="font-size:0.7rem;">Follows You</span>' : ''}
                      <button type="button" class="btn btn-outline-dark btn-sm" data-soc-unfollow="${f.userId}">Unfollow</button>
                    </div>
                  </div>`).join('')}
              </div>` : `
              <div style="padding:28px; text-align:center; border:1px dashed var(--border-light); border-radius:14px; background:var(--bg-ivory);">
                <div style="font-size:1.8rem; margin-bottom:6px;">🤝</div>
                <h4 style="margin:0 0 6px;">Not Following Anyone Yet</h4>
                <p style="margin:0 0 12px; font-size:0.85rem; color:var(--text-muted);">Follow actors, influencers, investors, or other studios from Discover.</p>
                <button type="button" class="btn btn-primary btn-sm" data-soc-tab="discover">Browse Members →</button>
              </div>`;
          } else if (activeTab === 'discover') {
            const q = searchTerm.trim().toLowerCase();
            const list = q ? discover.filter(m =>
              [m.fullName, m.roleDisplayName, m.professionalCategory, m.organizationName, m.city].join(' ').toLowerCase().includes(q)
            ) : discover;
            content = `
              <div style="margin-bottom:10px;">
                <input id="soc-discover-search" class="form-control" placeholder="Search members by name, role, city..." value="${EW.esc(searchTerm)}">
              </div>
              <div style="display:flex; flex-direction:column; gap:10px; max-height:360px; overflow-y:auto;">
                ${list.length ? list.map(m => `
                  <div style="display:flex; justify-content:space-between; align-items:center; gap:12px; padding:10px 12px; border:1px solid var(--border-light); border-radius:12px; background:var(--bg-ivory); flex-wrap:wrap;">
                    ${renderPersonMeta(m)}
                    <div style="display:flex; gap:6px; flex-wrap:wrap;">
                      ${m.iFollow
                        ? `<button type="button" class="btn btn-outline-dark btn-sm" data-soc-unfollow="${m.userId}">✓ Following</button>`
                        : `<button type="button" class="btn btn-primary btn-sm" data-soc-follow="${m.userId}">+ Follow</button>`}
                      ${m.connectionStatus === 'ACCEPTED'
                        ? '<span class="badge badge-approved">Connected</span>'
                        : (m.connectionStatus === 'PENDING'
                          ? '<span class="badge badge-pending">Request Sent</span>'
                          : `<button type="button" class="btn btn-outline-dark btn-sm" data-soc-connect="${m.userId}">Send Request</button>`)}
                    </div>
                  </div>`).join('') : '<div style="padding:20px; text-align:center; color:var(--text-muted);">No matching verified members found.</div>'}
              </div>`;
          } else {
            content = followers.length ? `
              <div style="display:flex; flex-direction:column; gap:10px; max-height:400px; overflow-y:auto;">
                ${followers.map(f => `
                  <div style="display:flex; justify-content:space-between; align-items:center; gap:12px; padding:10px 12px; border:1px solid var(--border-light); border-radius:12px; background:var(--bg-ivory); flex-wrap:wrap;">
                    ${renderPersonMeta(f)}
                    <div style="display:flex; gap:8px; align-items:center;">
                      <span style="font-size:0.74rem; color:var(--text-muted);">${f.followedAt ? `Followed ${EW.esc(String(f.followedAt).slice(0, 10))}` : ''}</span>
                      ${f.iFollow
                        ? `<button type="button" class="btn btn-outline-dark btn-sm" data-soc-unfollow="${f.userId}">✓ Following</button>`
                        : `<button type="button" class="btn btn-primary btn-sm" data-soc-follow="${f.userId}">+ Follow Back</button>`}
                    </div>
                  </div>`).join('')}
              </div>` : `
              <div style="padding:28px; text-align:center; border:1px dashed var(--border-light); border-radius:14px; background:var(--bg-ivory);">
                <div style="font-size:1.8rem; margin-bottom:6px;">👥</div>
                <h4 style="margin:0 0 6px;">No Followers Yet</h4>
                <p style="margin:0; font-size:0.85rem; color:var(--text-muted);">Actors, influencers, and platform members who follow your casting studio will appear here.</p>
              </div>`;
          }

          bodyEl.innerHTML = `
            <div style="display:flex; gap:8px; flex-wrap:wrap; margin-bottom:14px; border-bottom:1px solid var(--border-light); padding-bottom:10px;">
              <button type="button" class="btn ${activeTab === 'requests' ? 'btn-primary' : 'btn-outline-dark'} btn-sm" data-soc-tab="requests">Requests (${reqCount})</button>
              <button type="button" class="btn ${activeTab === 'followers' ? 'btn-primary' : 'btn-outline-dark'} btn-sm" data-soc-tab="followers">Followers (${fCount})</button>
              <button type="button" class="btn ${activeTab === 'following' ? 'btn-primary' : 'btn-outline-dark'} btn-sm" data-soc-tab="following">Following (${fgCount})</button>
              <button type="button" class="btn ${activeTab === 'discover' ? 'btn-primary' : 'btn-outline-dark'} btn-sm" data-soc-tab="discover">+ Discover Members</button>
            </div>
            ${content}
          `;

          bodyEl.querySelectorAll('[data-soc-tab]').forEach(btn => {
            btn.addEventListener('click', () => {
              activeTab = btn.dataset.socTab;
              draw();
            });
          });
          document.getElementById('soc-discover-search')?.addEventListener('input', (ev) => {
            searchTerm = ev.target.value;
            draw();
            const inp = document.getElementById('soc-discover-search');
            if (inp) { inp.focus(); inp.setSelectionRange(searchTerm.length, searchTerm.length); }
          });
          bodyEl.querySelectorAll('[data-soc-accept]').forEach(btn => {
            btn.addEventListener('click', async () => {
              btn.disabled = true;
              try {
                await EW.api(`/api/dashboard/social/requests/${btn.dataset.socAccept}/accept`, { method: 'POST' });
                EW.toast('Request accepted! Member added to Followers & Network.');
                await Promise.all([loadAndRender(), refreshOverview()]);
              } catch (e) { EW.toast(e.message, 'error'); btn.disabled = false; }
            });
          });
          bodyEl.querySelectorAll('[data-soc-decline]').forEach(btn => {
            btn.addEventListener('click', async () => {
              btn.disabled = true;
              try {
                await EW.api(`/api/dashboard/social/requests/${btn.dataset.socDecline}/decline`, { method: 'POST' });
                EW.toast('Request declined.');
                await Promise.all([loadAndRender(), refreshOverview()]);
              } catch (e) { EW.toast(e.message, 'error'); btn.disabled = false; }
            });
          });
          bodyEl.querySelectorAll('[data-soc-follow]').forEach(btn => {
            btn.addEventListener('click', async () => {
              btn.disabled = true;
              try {
                await EW.api(`/api/dashboard/social/follow/${btn.dataset.socFollow}`, { method: 'POST' });
                EW.toast('Now following!');
                await Promise.all([loadAndRender(), refreshOverview()]);
              } catch (e) { EW.toast(e.message, 'error'); btn.disabled = false; }
            });
          });
          bodyEl.querySelectorAll('[data-soc-unfollow]').forEach(btn => {
            btn.addEventListener('click', async () => {
              btn.disabled = true;
              try {
                await EW.api(`/api/dashboard/social/follow/${btn.dataset.socUnfollow}`, { method: 'DELETE' });
                EW.toast('Unfollowed.');
                await Promise.all([loadAndRender(), refreshOverview()]);
              } catch (e) { EW.toast(e.message, 'error'); btn.disabled = false; }
            });
          });
          bodyEl.querySelectorAll('[data-soc-connect]').forEach(btn => {
            btn.addEventListener('click', async () => {
              btn.disabled = true;
              try {
                await EW.api(`/api/dashboard/social/connect/${btn.dataset.socConnect}`, { method: 'POST' });
                EW.toast('Request sent!');
                await Promise.all([loadAndRender(), refreshOverview()]);
              } catch (e) { EW.toast(e.message, 'error'); btn.disabled = false; }
            });
          });
        };

        draw();
      } catch (err) {
        bodyEl.innerHTML = `<div style="padding:20px; color:#9B1C1C;">${EW.esc(err.message || 'Unable to load network.')}</div>`;
      }
    };

    await loadAndRender();
  };

  window.playVideoModal = (url, title, thumb = '', description = '') => {
    if (!guardPassAction('Take a subscription pass to watch actor showreels or audition videos.')) return;
    document.getElementById('am-title').textContent = title || 'Movie / Reel Preview';
    const body = document.getElementById('am-body');
    const safeUrl = String(url || '').trim();
    const isDirectVideo = /\.(mp4|webm|ogg|mov)(\?.*)?$/i.test(safeUrl) || safeUrl.startsWith('/uploads/');
    let html = '';
    if (safeUrl && isDirectVideo) {
      html += `<video controls autoplay style="width:100%; max-height:420px; border-radius:14px; background:#000;" src="${EW.esc(safeUrl)}"></video>`;
    } else if (safeUrl) {
      html += `<div style="padding:18px; border-radius:14px; background:var(--bg-ivory); border:1px solid var(--border-light); margin-bottom:12px;">
        ${thumb ? `<img src="${EW.esc(thumb)}" style="width:100%; max-height:280px; object-fit:cover; border-radius:10px; margin-bottom:10px;">` : ''}
        <a href="${EW.esc(safeUrl)}" target="_blank" rel="noopener noreferrer" class="btn btn-primary btn-sm">Open Movie / Reel Link ↗</a>
      </div>`;
    } else if (thumb) {
      html += `<img src="${EW.esc(thumb)}" style="width:100%; max-height:420px; object-fit:cover; border-radius:14px;">`;
    } else {
      html += `<p style="color:var(--text-muted);">No video or poster media attached for this entry.</p>`;
    }
    if (description) {
      html += `<p style="margin:12px 0 0; color:var(--text-body);">${EW.esc(description)}</p>`;
    }
    body.innerHTML = html;
    document.getElementById('artist-modal').classList.add('open');
  };

  window.removeMovieReel = async (itemId, stayOnMoviesSection = false) => {
    if (!confirm('Remove this movie/reel from your studio profile?')) return;
    try {
      await EW.api(`/api/dashboard/profile/movies-reels/${encodeURIComponent(itemId)}`, { method: 'DELETE' });
      EW.toast('Removed from Studio Profile');
      await refreshOverview();
      if (stayOnMoviesSection || state.activeSection === 'movies-reels') await renderMoviesReels();
      else await renderDashboardHome();
    } catch (err) {
      EW.toast(err.message, 'error');
    }
  };

  async function renderMoviesReels() {
    const [ov, reviewData, viewData] = await Promise.all([
      refreshOverview(),
      EW.api('/api/dashboard/movies-reels/reviews').catch(() => ({ byMovieId: {} })),
      EW.api('/api/dashboard/movies-reels/views').catch(() => ({ byMovieId: {}, totalViews: 0 }))
    ]);
    const c = ov.company;
    const reviewsByMovie = reviewData?.byMovieId || {};
    const viewsByMovie = viewData?.byMovieId || {};
    let items = [];
    try { items = JSON.parse(c.showreelVideosJson || '[]') || []; } catch (_) {}

    window.openStudioMovieReviewsModal = async (itemId, title) => {
      document.getElementById('am-title').textContent = `Ratings & Comments — ${title}`;
      const renderModalBody = (data) => {
        const revs = data?.reviews || [];
        document.getElementById('am-body').innerHTML = `
          <div style="display:flex; justify-content:space-between; align-items:center; padding:10px 14px; background:var(--bg-ivory); border-radius:10px; margin-bottom:12px;">
            <div><strong>Average Rating: ★ ${Number(data?.avgRating || 0).toFixed(1)} / 5</strong> (${data?.ratingCount || 0} ratings)</div>
            <span class="badge badge-neutral">💬 ${data?.commentCount || 0} comments</span>
          </div>
          <div style="max-height:260px; overflow-y:auto; display:grid; gap:8px; margin-bottom:14px;">
            ${revs.length ? revs.map(r => `
              <div style="padding:10px; border:1px solid var(--border-light); border-radius:10px; font-size:0.86rem;">
                <div style="display:flex; justify-content:space-between; gap:8px;">
                  <strong>${EW.esc(r.reviewerName)} <small style="color:var(--text-muted);">(${EW.esc(r.reviewerRole)})</small></strong>
                  ${r.rating ? `<span style="color:#B45309; font-weight:700;">${'★'.repeat(r.rating)} (${r.rating}/5)</span>` : ''}
                </div>
                ${r.commentText ? `<p style="margin:4px 0 0;">${EW.esc(r.commentText)}</p>` : ''}
                <div style="font-size:0.74rem; color:var(--text-muted); margin-top:4px;">${EW.esc(String(r.createdAt || '').replace('T', ' ').slice(0, 16))}</div>
              </div>`).join('') : '<p style="color:var(--text-muted);">No audience ratings or comments received yet for this title.</p>'}
          </div>
          <form id="studio-mv-reply-form" style="display:flex; gap:8px;">
            <input id="studio-mv-reply-inp" class="form-control" required placeholder="Post a studio note or reply to audience comments...">
            <button type="submit" class="btn btn-primary btn-sm">Post</button>
          </form>`;
        document.getElementById('studio-mv-reply-form')?.addEventListener('submit', async (ev) => {
          ev.preventDefault();
          const txt = document.getElementById('studio-mv-reply-inp')?.value.trim();
          if (!txt) return;
          const updated = await EW.api(`/api/movies/${c.id}/${encodeURIComponent(itemId)}/reviews`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ commentText: txt, movieTitle: title })
          });
          renderModalBody(updated);
          renderMoviesReels();
        });
      };
      document.getElementById('am-body').innerHTML = '<p>Loading ratings &amp; comments...</p>';
      document.getElementById('artist-modal').classList.add('open');
      const liveData = await EW.api(`/api/movies/${c.id}/${encodeURIComponent(itemId)}/reviews`).catch(() => ({ avgRating: 0, ratingCount: 0, commentCount: 0, reviews: [] }));
      renderModalBody(liveData);
    };

    const renderReelCards = (list) => list.length ? list.map((v, idx) => {
      const itemId = v.id || `idx-${idx}`;
      const st = reviewsByMovie[itemId] || { avgRating: 0, ratingCount: 0, commentCount: 0 };
      const vw = viewsByMovie[itemId] || { views: 0, uniqueViewers: 0 };
      return `
        <div style="border:1px solid var(--border-light); border-radius:14px; overflow:hidden; display:flex; flex-direction:column;">
          <div style="position:relative; height:148px; background:#14131B; cursor:pointer;" onclick="playVideoModal('${EW.esc(v.url || '')}', '${EW.esc(v.title || '')}', '${EW.esc(v.thumb || '')}', '${EW.esc(v.description || '')}')">
            ${v.thumb ? `<img src="${EW.esc(v.thumb)}" style="width:100%; height:100%; object-fit:cover; opacity:0.84;">` : ''}
            <div style="position:absolute; top:8px; left:8px; display:flex; gap:5px; flex-wrap:wrap;">
              <span class="badge badge-showcase" style="font-size:0.7rem;">${EW.esc(v.category || 'Movie')}</span>
              ${v.genre && v.genre !== v.category ? `<span class="badge badge-approved" style="font-size:0.7rem;">${EW.esc(v.genre)}</span>` : ''}
            </div>
            <div style="position:absolute; inset:0; display:grid; place-items:center;"><span style="width:44px; height:44px; border-radius:50%; background:var(--crimson); color:#FFF; display:grid; place-items:center;">▶</span></div>
          </div>
          <div style="padding:12px; display:flex; flex-direction:column; gap:4px; flex:1;">
            <div style="font-weight:800; font-size:0.92rem;">${EW.esc(v.title)}${v.releaseYear ? ` <span style="font-weight:500; color:var(--text-muted);">(${EW.esc(v.releaseYear)})</span>` : ''}</div>
            <div style="font-size:0.78rem; color:#B45309; font-weight:700;">★ ${Number(st.avgRating || 0).toFixed(1)} (${st.ratingCount || 0} ratings) · <span style="color:var(--text-muted);">💬 ${st.commentCount || 0} comments</span></div>
            <div style="font-size:0.78rem; color:#0f766e; font-weight:700;">👁 ${Number(vw.views || 0)} views (${Number(vw.uniqueViewers || 0)} unique viewers)</div>
            ${v.description ? `<p style="margin:0; font-size:0.8rem; color:var(--text-body);">${EW.esc(v.description)}</p>` : ''}
            <div style="display:flex; justify-content:space-between; align-items:center; gap:6px; flex-wrap:wrap; margin-top:auto; padding-top:8px;">
              <button type="button" onclick="playVideoModal('${EW.esc(v.url || '')}', '${EW.esc(v.title || '')}', '${EW.esc(v.thumb || '')}', '${EW.esc(v.description || '')}')" class="btn btn-dark btn-sm" style="padding:4px 10px; font-size:0.74rem;">Preview</button>
              <button type="button" onclick="openStudioMovieReviewsModal('${EW.esc(itemId)}', '${EW.esc(v.title || '')}')" class="btn btn-outline-dark btn-sm" style="padding:4px 10px; font-size:0.74rem;">★ Ratings (${st.commentCount || 0})</button>
              <button type="button" onclick="removeMovieReel('${EW.esc(itemId)}', true)" class="btn btn-outline-dark btn-sm" style="padding:4px 10px; font-size:0.74rem;">Remove</button>
            </div>
          </div>
        </div>`;
    }).join('') : '<p style="color:var(--text-muted); grid-column:span 2;">No matching movies or reels found.</p>';

    document.getElementById('dash-view').innerHTML = `
      <div class="dash-page-head">
        <div>
          <h2>Add Movies &amp; Reels to Studio Profile</h2>
          <p class="dash-sub">Movies, web series, reels, and showreels added here appear directly on your Casting Profile and across User/Audience, Professional, Event Management, and Vendor dashboards.</p>
        </div>
        <button type="button" onclick="switchSection('dashboard')" class="btn btn-outline-dark btn-sm">Back to Profile</button>
      </div>

      <div style="display:grid; grid-template-columns:1fr 1.45fr; gap:20px; align-items:start;">
        <div class="card" style="padding:24px;">
          <h3 style="margin-bottom:14px;">Upload Movie / Reel</h3>
          <form id="add-movie-reel-form" enctype="multipart/form-data" style="display:flex; flex-direction:column; gap:12px;">
            <div>
              <label class="form-label">Movie / Reel Title <span class="req">*</span></label>
              <input name="title" class="form-control" required placeholder="e.g. Coastal Noir Teaser / Studio Reel">
            </div>
            <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
              <div>
                <label class="form-label">Format <span class="req">*</span></label>
                <select name="category" class="form-select" required>
                  <option value="Movie">Movie</option>
                  <option value="Trailer">Movie Trailer / Teaser</option>
                  <option value="Promotional Video">Promotional Video</option>
                  <option value="Reel">Reel / Short Video</option>
                  <option value="Web Series">Web Series</option>
                  <option value="Ad Film">Ad Film / Commercial</option>
                  <option value="Music Video">Music Video</option>
                  <option value="Showreel">Studio Showreel</option>
                </select>
              </div>
              <div>
                <label class="form-label">Movie Category / Genre <span class="req">*</span></label>
                <select name="genre" id="mr-genre" class="form-select" required onchange="const o = document.getElementById('mr-genre-custom'); if (o) { o.style.display = this.value === 'Other' ? 'block' : 'none'; o.required = this.value === 'Other'; }">
                  ${renderGenreOptions('Action', true)}
                </select>
                <input class="form-control" id="mr-genre-custom" placeholder="Specify custom genre..." style="display:none; margin-top:6px;">
              </div>
            </div>
            <div>
              <label class="form-label">Release Year / Language Tag <span class="opt">(Optional)</span></label>
              <input name="releaseYear" class="form-control" placeholder="e.g. 2026 · Kannada / Hindi">
            </div>
            <div>
              <label class="form-label">Description / Production Credits <span class="opt">(Optional)</span></label>
              <textarea name="description" class="form-textarea" placeholder="Director, cast, synopsis, or highlight notes..."></textarea>
            </div>
            <div>
              <label class="form-label">Upload Video / Reel File <span class="opt">(MP4 / WebM / MOV)</span></label>
              <input type="file" name="videoFile" class="form-control" accept="video/*">
            </div>
            <div>
              <label class="form-label">Or Video / Reel Link <span class="opt">(Optional URL)</span></label>
              <input type="url" name="videoUrl" class="form-control" placeholder="https://youtube.com/... or https://.../video.mp4">
            </div>
            <div>
              <label class="form-label">Poster / Thumbnail Image <span class="opt">(Optional JPG / PNG)</span></label>
              <input type="file" name="posterFile" class="form-control" accept="image/*">
            </div>
            <button type="submit" id="save-reel-btn" class="btn btn-primary" style="margin-top:4px;">Save to Studio Profile →</button>
          </form>
        </div>

        <div class="card" style="padding:24px;">
          <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:8px; margin-bottom:12px;">
            <h3 style="margin:0;">Your Studio Movies &amp; Reels (${items.length})</h3>
            <span class="badge badge-approved">Synced Across Portals</span>
          </div>
          <div style="display:flex; gap:8px; flex-wrap:wrap; margin-bottom:14px;">
            <select id="mr-filter-genre" class="form-select" style="max-width:175px;">
              <option value="">All Movie Genres</option>
              ${renderGenreOptions('', false)}
            </select>
            <select id="mr-filter-cat" class="form-select" style="max-width:165px;">
              <option value="">All Formats</option>
              <option value="Movie">Movie</option>
              <option value="Trailer">Movie Trailer / Teaser</option>
              <option value="Promotional Video">Promotional Video</option>
              <option value="Reel">Reel / Short Video</option>
              <option value="Web Series">Web Series</option>
              <option value="Ad Film">Ad Film / Commercial</option>
              <option value="Music Video">Music Video</option>
              <option value="Showreel">Studio Showreel</option>
            </select>
            <input id="mr-filter-q" class="form-control" style="flex:1; min-width:150px;" placeholder="Filter by title, year or description...">
          </div>
          <div id="mr-cards-grid" style="display:grid; grid-template-columns:repeat(2, 1fr); gap:14px;">
            ${items.length ? renderReelCards(items) : '<p style="color:var(--text-muted); grid-column:span 2;">No movies or reels uploaded yet. Use the form on the left to showcase your movies, commercials, and reels on your studio profile.</p>'}
          </div>
        </div>
      </div>`;

    const applyReelFilters = () => {
      const g = (document.getElementById('mr-filter-genre')?.value || '').toLowerCase();
      const cVal = (document.getElementById('mr-filter-cat')?.value || '').toLowerCase();
      const q = (document.getElementById('mr-filter-q')?.value || '').trim().toLowerCase();
      const filtered = items.filter(v => {
        if (g && !`${v.genre || ''} ${v.description || ''}`.toLowerCase().includes(g)) return false;
        if (cVal && String(v.category || '').toLowerCase() !== cVal) return false;
        if (q && ![v.title, v.genre, v.category, v.releaseYear, v.description].join(' ').toLowerCase().includes(q)) return false;
        return true;
      });
      document.getElementById('mr-cards-grid').innerHTML = renderReelCards(filtered);
    };
    document.getElementById('mr-filter-genre')?.addEventListener('change', applyReelFilters);
    document.getElementById('mr-filter-cat')?.addEventListener('change', applyReelFilters);
    document.getElementById('mr-filter-q')?.addEventListener('input', applyReelFilters);

    document.getElementById('add-movie-reel-form').addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const btn = document.getElementById('save-reel-btn');
      btn.disabled = true;
      btn.textContent = 'Uploading to Profile...';
      try {
        const fd = new FormData(ev.target);
        if (fd.get('genre') === 'Other') {
          const cg = document.getElementById('mr-genre-custom')?.value.trim();
          if (cg) fd.set('genre', cg);
        }
        const res = await EW.api('/api/dashboard/profile/movies-reels', { method: 'POST', body: fd });
        EW.toast(res.message || 'Added to Studio Profile!');
        await refreshOverview();
        await renderMoviesReels();
      } catch (err) {
        EW.toast(err.message, 'error');
        btn.disabled = false;
        btn.textContent = 'Save to Studio Profile →';
      }
    });
  }

  window.openEditProfileModal = () => {
    const c = state.overview.company;
    const prevEl = document.getElementById('ep-logo-preview');
    const fileEl = document.getElementById('ep-logo-file');
    if (prevEl) prevEl.src = EW.safeImg(c.companyLogoPath, c.companyName);
    if (fileEl) fileEl.value = '';
    document.getElementById('ep-rep').value = c.representativeName || '';
    document.getElementById('ep-phone').value = c.contactNumber || '';
    document.getElementById('ep-city').value = c.city || '';
    document.getElementById('ep-web').value = c.website || '';
    document.getElementById('ep-looking').value = c.talentSought || '';
    document.getElementById('ep-desc').value = c.companyDescription || '';
    document.getElementById('edit-profile-modal').classList.add('open');
  };

  document.getElementById('ep-logo-file')?.addEventListener('change', (ev) => {
    const file = ev.target.files?.[0];
    const prevEl = document.getElementById('ep-logo-preview');
    if (file && prevEl) {
      prevEl.src = URL.createObjectURL(file);
    }
  });

  document.getElementById('edit-profile-form').addEventListener('submit', async (ev) => {
    ev.preventDefault();
    try {
      await EW.api('/api/dashboard/profile', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          representativeName: document.getElementById('ep-rep').value,
          contactNumber: document.getElementById('ep-phone').value,
          city: document.getElementById('ep-city').value,
          website: document.getElementById('ep-web').value,
          talentSought: document.getElementById('ep-looking').value,
          companyDescription: document.getElementById('ep-desc').value
        })
      });
      const logoFile = document.getElementById('ep-logo-file')?.files?.[0];
      if (logoFile) {
        const fd = new FormData();
        fd.append('file', logoFile);
        await EW.api('/api/dashboard/profile/logo', { method: 'POST', body: fd });
      }
      closeModal('edit-profile-modal');
      EW.toast('Recruiter profile updated!');
      renderDashboardHome();
    } catch (err) { EW.toast(err.message, 'error'); }
  });

  // ================= 2. PROJECTS COME FROM ACCEPTED FACE REQUESTS =================
  function renderPostProject() {
    renderProjects('ALL', '', null);
  }

  // ================= 3. CASTING PROJECTS & UNIFIED WORKSPACE =================
  let cachedProjects = [];

  async function renderProjects(filter = 'ALL', genreFilter = '', openProjectId = null) {
    showDashLoading('Loading casting projects...');
    try {
      const allProjects = await EW.api(`/api/dashboard/projects?filter=${encodeURIComponent(filter)}`);
      cachedProjects = allProjects;
      if (openProjectId) {
        const match = allProjects.find(x => Number(x.id) === Number(openProjectId));
        if (match) {
          renderProjectWorkspace(match);
          return;
        }
      }
      const gLow = (genreFilter || '').trim().toLowerCase();
      const projects = gLow ? allProjects.filter(p => `${p.genre || ''} ${p.tags || ''}`.toLowerCase().includes(gLow)) : allProjects;
      document.getElementById('dash-view').innerHTML = `
      <div class="dash-page-head">
        <div>
          <h2>Casting Projects (From Production Houses)</h2>
          <p class="dash-sub">Movies belong to Production Houses. Accepting a Face Request creates your working project here; pre-existing studio projects remain preserved with a Legacy tag.</p>
        </div>
        <div style="display:flex; gap:10px; align-items:center; flex-wrap:wrap;">
          <label style="font-size:0.84rem; font-weight:700;">Filter:</label>
          <select id="proj-status-filter" class="form-select" style="width:210px;" onchange="renderProjectsFilter(this.value, document.getElementById('proj-genre-filter')?.value || '')">
            <option value="ALL" ${filter === 'ALL' ? 'selected' : ''}>All Projects (Received + Legacy)</option>
            <option value="FACE_REQUEST" ${filter === 'FACE_REQUEST' ? 'selected' : ''}>From Production House Only</option>
            <option value="LEGACY_CC" ${filter === 'LEGACY_CC' ? 'selected' : ''}>Legacy Projects Only</option>
            <option value="ACTIVE" ${filter === 'ACTIVE' ? 'selected' : ''}>Active / Call Published</option>
            <option value="ACCEPTED" ${filter === 'ACCEPTED' ? 'selected' : ''}>Accepted (Pre-Call)</option>
            <option value="PAUSED" ${filter === 'PAUSED' ? 'selected' : ''}>Paused</option>
            <option value="CLOSED" ${filter === 'CLOSED' ? 'selected' : ''}>Closed</option>
            <option value="COMPLETED" ${filter === 'COMPLETED' ? 'selected' : ''}>Completed</option>
          </select>
          <select id="proj-genre-filter" class="form-select" style="width:165px;" onchange="renderProjectsFilter(document.getElementById('proj-status-filter')?.value || 'ALL', this.value)">
            <option value="">All Movie Genres</option>
            ${renderGenreOptions(genreFilter, false)}
          </select>
          <button type="button" onclick="switchSection('face-requests')" class="btn btn-primary btn-sm">Production Face Requests &rarr;</button>
        </div>
      </div>
      ${projects.map(p => {
        const isFr = p.projectSource === 'FACE_REQUEST' || !!p.sourceFaceRequestId;
        const wfLabel = String(p.workflowStatus || p.status || 'ACCEPTED').replace(/_/g, ' ');
        return `
        <div class="card" style="padding:22px; margin-bottom:16px;">
          <div style="display:grid; grid-template-columns:1.7fr 0.85fr; gap:18px;">
            <div>
              <div style="display:flex; gap:8px; align-items:center; flex-wrap:wrap; margin-bottom:8px;">
                <span class="badge ${isFr ? 'badge-approved' : 'badge-pending'}">${isFr ? 'From Production House' : 'Legacy (created by Casting Company)'}</span>
                <span class="badge ${EW_OPS.opBadge(p.workflowStatus || p.status)}">${EW.esc(wfLabel)}</span>
                <span class="badge badge-neutral">${EW.esc(p.projectType)}</span>
                ${p.projectLanguage ? `<span class="badge badge-neutral">${EW.esc(p.projectLanguage)}</span>` : ''}
                ${p.updatedByProductionNotice ? '<span class="badge badge-showcase">Updated by Production Company</span>' : ''}
              </div>
              <h3 style="font-size:1.3rem; margin-bottom:6px;">${EW.esc(p.projectTitle)}</h3>
              <div style="font-size:0.8rem; color:var(--text-muted); margin-bottom:10px;">
                Received / Posted: ${EW.esc(p.postedDate)} &nbsp;|&nbsp; Auditions: ${EW.esc(p.auditionDate || 'TBD')} &nbsp;|&nbsp; Shoot: ${EW.esc(p.shootingStartDate || 'TBD')}
              </div>
              <p style="font-size:0.9rem; color:var(--text-body); margin-bottom:10px;">${EW.esc(p.projectDetails)}</p>
              <div style="font-size:0.82rem; color:var(--text-muted); margin-bottom:8px;">
                Production Company: ${p.productionHouseId
                  ? `<button type="button" onclick="window.EWCastingShowcase?.openProductionCompanyProfileById(${Number(p.productionHouseId)}, { allowApply: false })" style="background:none;border:none;padding:0;margin:0;color:var(--crimson-dark, #8b1a1a);font-weight:800;font-size:inherit;cursor:pointer;text-decoration:underline;text-underline-offset:2px;" title="View Production Company profile">${EW.esc(p.productionHouseName || 'Production House')}</button>`
                  : `<strong style="color:var(--text-dark);">${EW.esc(p.productionHouseName || 'Production House')}</strong>`}
                ${p.productionHouseVerified ? '<span class="badge badge-approved" style="font-size:0.68rem; margin-left:4px;">✓ Verified PC</span>' : ''}
                · Casting Studio: <strong style="color:var(--text-dark);">${EW.esc(p.castingCompanyName || p.companyName)}</strong>
              </div>
              ${p.castingNotes ? `<div style="font-size:0.8rem; color:#fde68a; background:rgba(251,191,36,0.08); border:1px solid rgba(251,191,36,0.25); padding:6px 10px; border-radius:8px;">Studio Casting Notes: ${EW.esc(p.castingNotes)}</div>` : ''}
            </div>
            <div style="border-left:1px solid var(--border-light); padding-left:18px; font-size:0.85rem; display:flex; flex-direction:column; gap:6px;">
              <strong>Project Pipeline Counts</strong>
              <div style="display:grid; grid-template-columns:1fr 1fr; gap:6px; font-size:0.8rem;">
                <div>Characters: <strong>${p.actingRequirementsCount || 0}</strong></div>
                <div>Invites: <strong>${p.invitesCount || 0}</strong></div>
                <div>Applications: <strong>${p.applicationsCount || 0}</strong></div>
                <div>Shortlisted: <strong>${p.shortlistedCount || 0}</strong></div>
                <div>Bookings: <strong>${p.bookingsCount || 0}</strong></div>
                <div>Location: <strong>${EW.esc(p.location || 'TBD')}</strong></div>
              </div>
            </div>
          </div>
          <div style="display:flex; gap:8px; flex-wrap:wrap; margin-top:16px; padding-top:14px; border-top:1px solid var(--border-light);">
            ${hasTeamPerm('VIEW_APPLICATIONS', 'SHORTLIST_ARTISTS', 'SCHEDULE_AUDITIONS') ? `<button type="button" onclick="openProjectApplications(${p.id})" class="btn btn-dark btn-sm">Applications (${p.applicationsCount || 0})</button>` : ''}
            ${isFr && !['CANCELLED', 'REJECTED'].includes(String(p.workflowStatus || p.status || '').toUpperCase()) && hasTeamPerm('SCHEDULE_AUDITIONS') ? `<button type="button" onclick="EW_OPS.openScheduleAuditionModal('', ${p.id})" class="btn btn-outline-dark btn-sm">+ Send Audition Request</button>` : ''}
            ${isFr && p.sourceFaceRequestId ? (() => {
              const cSt = String(p.castingCallPostStatus || 'DRAFT').toUpperCase();
              if (cSt === 'LIVE') {
                return `<button type="button" onclick="toggleFaceReqCastingCall(${p.sourceFaceRequestId}, 'PAUSED')" title="Click to pause this live casting call" style="display:inline-flex;align-items:center;gap:6px;padding:6px 12px;border-radius:999px;font-size:0.78rem;font-weight:800;color:#065f46;background:rgba(16,185,129,0.16);border:1px solid rgba(5,150,105,0.45);cursor:pointer;"><span style="width:8px;height:8px;border-radius:50%;background:#ef4444;display:inline-block;box-shadow:0 0 6px #ef4444;"></span>Casting Call LIVE</button>`;
              }
              if (cSt === 'PAUSED') {
                return `<button type="button" onclick="toggleFaceReqCastingCall(${p.sourceFaceRequestId}, 'LIVE')" title="Click to resume this casting call LIVE" style="display:inline-flex;align-items:center;gap:6px;padding:6px 12px;border-radius:999px;font-size:0.78rem;font-weight:800;color:#92400e;background:rgba(245,158,11,0.16);border:1px solid rgba(217,119,6,0.45);cursor:pointer;">⏸ Casting Call PAUSED (Click to Go Live)</button>`;
              }
              return `<span style="display:inline-flex;align-items:center;gap:6px;padding:6px 12px;border-radius:999px;font-size:0.78rem;font-weight:700;color:#94a3b8;background:rgba(148,163,184,0.12);border:1px solid rgba(148,163,184,0.3);cursor:default;user-select:none;">Casting Call (${EW.esc(cSt)})</span>`;
            })() : ''}
            ${hasTeamPerm('MANAGE_PROJECTS') ? `<button type="button" onclick="openEditProjectModal(${p.id})" class="btn btn-outline-dark btn-sm">${isFr ? '📝 Casting Notes' : '✏️ Edit Legacy Project'}</button>` : ''}
            ${!isFr && hasTeamPerm('MANAGE_PROJECTS') ? `
              ${p.status === 'ACTIVE'
                ? `<button type="button" onclick="setProjectLifecycleStatus(${p.id}, 'PAUSED')" class="btn btn-outline-dark btn-sm">⏸ Pause</button>`
                : `<button type="button" onclick="setProjectLifecycleStatus(${p.id}, 'ACTIVE')" class="btn btn-outline-dark btn-sm">▶ Publish</button>`}
              ${p.status !== 'CLOSED' ? `<button type="button" onclick="setProjectLifecycleStatus(${p.id}, 'CLOSED')" class="btn btn-outline-dark btn-sm">Close Call</button>` : ''}
            ` : ''}
          </div>
        </div>`;
      }).join('') || '<div class="card" style="padding:36px; text-align:center;"><h3>No Casting Projects Yet</h3><p style="color:var(--text-muted);">Projects appear here automatically when you accept a Production House Face Request.</p><button type="button" class="btn btn-primary btn-sm" onclick="switchSection(\'face-requests\')">Open Production Face Requests &rarr;</button></div>'}`;
    } catch (err) {
      showDashError('Unable to Load Casting Projects', err);
    }
  }
  window.renderProjectsFilter = renderProjects;

  window.toggleFaceReqCastingCall = async (faceRequestId, nextStatus) => {
    const label = nextStatus === 'PAUSED' ? 'pause' : 'resume LIVE';
    if (!confirm(`Are you sure you want to ${label} this Casting Call?`)) return;
    try {
      await EW.api(`/api/dashboard/face-requests/${faceRequestId}/casting-call/status`, {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status: nextStatus })
      });
      EW.toast(nextStatus === 'PAUSED' ? 'Casting Call paused.' : 'Casting Call is now LIVE!');
      await renderProjects();
    } catch (err) {
      EW.toast(err.message || 'Could not update Casting Call status.', 'error');
    }
  };

  window.openProjectWorkspace = async () => {
    switchSection('projects');
  };

  function renderProjectWorkspace(p) {
    const isFr = p.projectSource === 'FACE_REQUEST' || !!p.sourceFaceRequestId;
    const wfLabel = String(p.workflowStatus || p.status || 'ACCEPTED').replace(/_/g, ' ');
    const chars = p.characters || [];
    document.getElementById('dash-view').innerHTML = `
      <div class="dash-page-head">
        <div>
          <div style="display:flex; gap:8px; align-items:center; flex-wrap:wrap; margin-bottom:6px;">
            <button type="button" class="btn btn-outline-dark btn-sm" onclick="switchSection('projects')">&larr; Back to Casting Projects</button>
            <span class="badge ${isFr ? 'badge-approved' : 'badge-pending'}">${isFr ? 'From Production House' : 'Legacy (created by Casting Company)'}</span>
            <span class="badge ${EW_OPS.opBadge(p.workflowStatus || p.status)}">${EW.esc(wfLabel)}</span>
            ${p.updatedByProductionNotice ? '<span class="badge badge-showcase">Updated by Production Company</span>' : ''}
          </div>
          <h2>${EW.esc(p.projectTitle)} <span style="font-size:0.9rem; font-weight:600; color:var(--text-muted);">(${EW.esc(p.projectType)})</span></h2>
          <p class="dash-sub">Production Company: <strong>${EW.esc(p.productionHouseName || 'Production House')}</strong> ${p.productionHouseVerified ? '✓ Verified' : ''} · ${EW.esc(p.location || 'TBD')}</p>
        </div>
        <div style="display:flex; gap:8px; flex-wrap:wrap;">
          ${isFr ? `<button type="button" class="btn btn-primary btn-sm" onclick="EW_OPS.openScheduleAuditionModal('', ${p.id})">+ Send Audition Request</button>` : ''}
        </div>
      </div>

      <div class="card" style="padding:12px 14px; margin-bottom:16px; display:flex; flex-wrap:wrap; gap:8px;">
        <button type="button" class="btn btn-primary btn-sm" onclick="openProjectWorkspace(${p.id})">1. Details (Read-Only)</button>
        ${isFr && p.sourceFaceRequestId ? `<button type="button" class="btn btn-outline-dark btn-sm" onclick="window.EW_FACE_REQUESTS.openTab(${p.sourceFaceRequestId}, 'casting-call')">2. Casting Call Post</button>` : ''}
        <button type="button" class="btn btn-outline-dark btn-sm" onclick="EW_OPS.openProjectReqTracker(${p.id})">3. Audition Requests (${p.invitesCount || 0})</button>
        <button type="button" class="btn btn-outline-dark btn-sm" onclick="openProjectApplications(${p.id})">4. Applications (${p.applicationsCount || 0})</button>
        <button type="button" class="btn btn-outline-dark btn-sm" onclick="EW_OPS.openProjectAuditions(${p.id})">5. Auditions</button>
        <button type="button" class="btn btn-outline-dark btn-sm" onclick="EW_OPS.openProjectSelection(${p.id})">6. Shortlist (${p.shortlistedCount || 0})</button>
        ${isFr && p.sourceFaceRequestId ? `
          <button type="button" class="btn btn-outline-dark btn-sm" onclick="window.EW_FACE_REQUESTS.openTab(${p.sourceFaceRequestId}, 'shortlist')">7. Sent to Production</button>
          <button type="button" class="btn btn-outline-dark btn-sm" onclick="window.EW_FACE_REQUESTS.openTab(${p.sourceFaceRequestId}, 'confirmed')">8. Confirmed Actors</button>
          <button type="button" class="btn btn-outline-dark btn-sm" onclick="window.EW_FACE_REQUESTS.openTab(${p.sourceFaceRequestId}, 'finance')">9. Bookings &amp; Payments (${p.bookingsCount || 0})</button>
          <button type="button" class="btn btn-outline-dark btn-sm" onclick="window.EW_FACE_REQUESTS.openTab(${p.sourceFaceRequestId}, 'messages')">10. Messages</button>
        ` : `<button type="button" class="btn btn-outline-dark btn-sm" onclick="EW_OPS.openProjectMessages(${p.id})">10. Messages</button>`}
      </div>

      <div style="display:grid; grid-template-columns:1.25fr 0.75fr; gap:18px; align-items:start;">
        <div class="card" style="padding:22px;">
          <h3 style="margin:0 0 8px;">Movie Details ${isFr ? '(Read-Only — Owned by Production Company)' : '(Legacy Project)'}</h3>
          <p style="font-size:0.9rem; color:var(--text-body); margin:0 0 12px;">${EW.esc(p.projectDetails || p.storyline || 'No synopsis provided.')}</p>
          <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px; font-size:0.84rem; margin-bottom:16px;">
            <div><span style="color:var(--text-muted);">Language:</span> <strong>${EW.esc(p.projectLanguage || '—')}</strong></div>
            <div><span style="color:var(--text-muted);">Location:</span> <strong>${EW.esc(p.location || '—')}</strong></div>
            <div><span style="color:var(--text-muted);">Audition Dates:</span> <strong>${EW.esc(p.auditionDate || 'TBD')} – ${EW.esc(p.lastDateToApply || 'TBD')}</strong></div>
            <div><span style="color:var(--text-muted);">Shoot Dates:</span> <strong>${EW.esc(p.shootingStartDate || 'TBD')} – ${EW.esc(p.shootingEndDate || 'TBD')}</strong></div>
          </div>

          <h4 style="margin:14px 0 8px;">Characters &amp; Requirements (${chars.length})</h4>
          ${chars.length ? chars.map(ch => `
            <div style="padding:10px 12px; border:1px solid var(--border-light); border-radius:10px; margin-bottom:8px;">
              <div style="display:flex; justify-content:space-between; gap:8px; align-items:center;">
                <strong>${EW.esc(ch.characterName)}</strong>
                <span class="badge badge-neutral">${ch.artistsRequiredCount || 1} needed · ${EW.esc(ch.genderPreference || 'Any')} · Age ${ch.ageMin || 18}-${ch.ageMax || 45}</span>
              </div>
              <div style="font-size:0.8rem; color:var(--text-muted); margin-top:4px;">${EW.esc(ch.description || 'No description')} ${ch.requiredSkills ? `· Skills: ${EW.esc(ch.requiredSkills)}` : ''}</div>
            </div>`).join('') : `<p style="color:var(--text-muted); font-size:0.84rem;">Target role: ${EW.esc(p.targetCategory || 'Actor')} (${EW.esc(p.targetGender || 'Any')}, ${p.ageMin || 18}-${p.ageMax || 45})</p>`}
        </div>

        <div class="card" style="padding:22px;">
          <h3 style="margin:0 0 8px;">Studio Casting Notes</h3>
          <p style="font-size:0.8rem; color:var(--text-muted); margin:0 0 10px;">Your internal studio casting notes (movie details above remain read-only from the Production Company).</p>
          <form id="proj-casting-notes-form" style="display:flex; flex-direction:column; gap:10px;">
            <textarea name="castingNotes" class="form-textarea" rows="5" placeholder="Add internal studio casting notes, shortlist strategy, or venue notes...">${EW.esc(p.castingNotes || '')}</textarea>
            <button type="submit" class="btn btn-primary btn-sm">Save Casting Notes</button>
          </form>
        </div>
      </div>`;

    document.getElementById('proj-casting-notes-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        const notes = ev.target.castingNotes.value;
        await EW.api(`/api/dashboard/projects/${p.id}/casting-notes`, {
          method: 'PATCH',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ castingNotes: notes })
        });
        EW.toast('Casting notes saved!');
        p.castingNotes = notes;
      } catch (err) { EW.toast(err.message, 'error'); }
    });
  }
  window.renderProjectWorkspace = renderProjectWorkspace;

  window.openEditProjectModal = async (pid) => {
    if (!cachedProjects.length) cachedProjects = await EW.api('/api/dashboard/projects?filter=ALL');
    const p = cachedProjects.find(x => Number(x.id) === Number(pid));
    if (!p) return;
    const isFr = p.projectSource === 'FACE_REQUEST' || !!p.sourceFaceRequestId;
    if (isFr) {
      document.getElementById('am-title').textContent = `Studio Casting Notes — ${p.projectTitle}`;
      document.getElementById('am-body').innerHTML = `
        <div class="card" style="padding:12px 14px; margin-bottom:14px; background:rgba(16,185,129,0.08); border:1px solid rgba(16,185,129,0.3); font-size:0.84rem;">
          <strong>Read-Only Production Company Movie:</strong> Movie title, synopsis, language, shoot dates, and characters belong to <strong>${EW.esc(p.productionHouseName || 'Production House')}</strong> and cannot be edited by the Casting Company.
        </div>
        <form id="edit-fr-notes-form" style="display:flex; flex-direction:column; gap:12px;">
          <div>
            <label class="form-label">Studio Casting Notes</label>
            <textarea name="castingNotes" class="form-textarea" rows="4" placeholder="Add internal studio notes or casting instructions...">${EW.esc(p.castingNotes || '')}</textarea>
          </div>
          <div style="display:flex; justify-content:flex-end; gap:10px;">
            <button type="button" onclick="closeArtistModal()" class="btn btn-outline-dark btn-sm">Cancel</button>
            <button type="submit" class="btn btn-primary btn-sm">Save Casting Notes</button>
          </div>
        </form>`;
      document.getElementById('artist-modal').classList.add('open');
      document.getElementById('edit-fr-notes-form').addEventListener('submit', async (ev) => {
        ev.preventDefault();
        try {
          await EW.api(`/api/dashboard/projects/${pid}/casting-notes`, {
            method: 'PATCH',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ castingNotes: ev.target.castingNotes.value })
          });
          closeArtistModal();
          EW.toast('Casting notes updated!');
          renderProjects();
        } catch (err) { EW.toast(err.message, 'error'); }
      });
      return;
    }
    document.getElementById('am-title').textContent = `Edit Legacy Project — ${p.projectTitle}`;
    document.getElementById('am-body').innerHTML = `
      <form id="edit-proj-form" style="display:grid; grid-template-columns:1fr 1fr; gap:12px;">
        <div style="grid-column:span 2;">
          <label class="form-label">Project Title *</label>
          <input name="projectTitle" class="form-control" required value="${EW.esc(p.projectTitle)}">
        </div>
        <div>
          <label class="form-label">Project Type</label>
          <input name="projectType" class="form-control" value="${EW.esc(p.projectType)}">
        </div>
        <div>
          <label class="form-label">Movie Category / Genre</label>
          <select name="genre" class="form-select">
            ${Array.from(new Set(['Action', 'Drama', 'Comedy', 'Action Drama', 'Romantic Comedy', 'Romance', 'Thriller', 'Crime', 'Horror', 'Sci-Fi', 'Mystery', 'Adventure', 'Fantasy', 'Family', 'Historical', 'Biography', 'Musical', 'Documentary', 'Animation', 'Psychological Thriller', ...(p.genre ? [p.genre] : [])])).map(g => `<option value="${EW.esc(g)}" ${p.genre === g ? 'selected' : ''}>${EW.esc(g)}</option>`).join('')}
          </select>
        </div>
        <div>
          <label class="form-label">Project Stage</label>
          <select name="projectStage" class="form-select">
            ${['Pre-production', 'Casting Open', 'Shooting Started', 'Completed', 'Closed'].map(s => `<option ${p.projectStage === s ? 'selected' : ''}>${s}</option>`).join('')}
          </select>
        </div>
        <div>
          <label class="form-label">Required Talent / Role</label>
          <input name="targetCategory" class="form-control" value="${EW.esc(p.targetCategory)}">
        </div>
        <div>
          <label class="form-label">Gender</label>
          <select name="targetGender" class="form-select">
            ${['Any', 'Male', 'Female'].map(g => `<option ${p.targetGender === g ? 'selected' : ''}>${g}</option>`).join('')}
          </select>
        </div>
        <div>
          <label class="form-label">Age Min</label>
          <input type="number" name="ageMin" class="form-control" value="${p.ageMin || 18}">
        </div>
        <div>
          <label class="form-label">Age Max</label>
          <input type="number" name="ageMax" class="form-control" value="${p.ageMax || 35}">
        </div>
        <div>
          <label class="form-label">Experience Level</label>
          <select name="experienceLevel" class="form-select">
            ${['Fresher', 'Experienced', 'Both'].map(e => `<option ${p.experienceLevel === e ? 'selected' : ''}>${e}</option>`).join('')}
          </select>
        </div>
        <div>
          <label class="form-label">Audition Mode</label>
          <select name="auditionType" class="form-select">
            ${['Online', 'Offline'].map(m => `<option ${p.auditionType === m ? 'selected' : ''}>${m}</option>`).join('')}
          </select>
        </div>
        <div>
          <label class="form-label">Shooting Location</label>
          <input name="location" class="form-control" value="${EW.esc(p.location || '')}">
        </div>
        <div>
          <label class="form-label">Budget / Compensation</label>
          <input name="budget" class="form-control" value="${EW.esc(p.budget || '')}">
        </div>
        <div>
          <label class="form-label">Shooting Start Date</label>
          <input type="date" name="shootingStartDate" class="form-control" value="${EW.esc(p.shootingStartDate || '')}">
        </div>
        <div>
          <label class="form-label">Shooting End Date</label>
          <input type="date" name="shootingEndDate" class="form-control" value="${EW.esc(p.shootingEndDate || '')}">
        </div>
        <div>
          <label class="form-label">Audition Date</label>
          <input type="date" name="auditionDate" class="form-control" value="${EW.esc(p.auditionDate || '')}">
        </div>
        <div>
          <label class="form-label">Last Date to Apply</label>
          <input type="date" name="lastDateToApply" class="form-control" value="${EW.esc(p.lastDateToApply || '')}">
        </div>
        <div style="grid-column:span 2;">
          <label class="form-label">Role Requirements &amp; Skills</label>
          <textarea name="roleDescription" class="form-textarea" style="min-height:66px;">${EW.esc(p.roleDescription || '')}</textarea>
        </div>
        <div style="grid-column:span 2;">
          <label class="form-label">Project Description *</label>
          <textarea name="projectDetails" class="form-textarea" required>${EW.esc(p.projectDetails)}</textarea>
        </div>
        <div style="grid-column:span 2; padding:10px 12px; background:#FFFDF8; border:1px solid #EADCC5; border-radius:10px;">
          <label style="display:flex; align-items:center; gap:8px; font-weight:700; cursor:pointer;">
            <input type="checkbox" id="edit-open-inv" name="openForInvestment" value="true" ${p.openForInvestment ? 'checked' : ''}>
            <span>Open for Investment (Auto-publish to Investor Marketplace)</span>
          </label>
        </div>
        <div>
          <label class="form-label">Funding Goal (INR)</label>
          <input type="number" min="0" name="fundingGoal" class="form-control" value="${p.fundingGoal || ''}">
        </div>
        <div>
          <label class="form-label">Production Stage (Funding)</label>
          <select name="productionStage" class="form-select">
            ${['Pre-production', 'Casting Open', 'Production', 'Post-production'].map(s => `<option ${(p.productionStage || p.projectStage) === s ? 'selected' : ''}>${s}</option>`).join('')}
          </select>
        </div>
        <div>
          <label class="form-label">Equity / Rev-Share Terms</label>
          <input name="equityOrRevShareTerms" class="form-control" value="${EW.esc(p.equityOrRevShareTerms || '')}">
        </div>
        <div>
          <label class="form-label">Expected Timeline</label>
          <input name="expectedTimeline" class="form-control" value="${EW.esc(p.expectedTimeline || '')}">
        </div>
        <div style="grid-column:span 2;">
          <label class="form-label">Investor Logline</label>
          <input name="logline" class="form-control" value="${EW.esc(p.logline || '')}">
        </div>
        <div style="grid-column:span 2;">
          <label class="form-label">Pitch Deck URL</label>
          <input type="url" name="pitchDeckUrl" class="form-control" value="${EW.esc(p.pitchDeckUrl || '')}">
        </div>
        <div style="grid-column:span 2; display:flex; justify-content:flex-end; gap:10px;">
          <button type="button" onclick="closeArtistModal()" class="btn btn-outline-dark btn-sm">Cancel</button>
          <button type="submit" class="btn btn-primary">Save Project Changes</button>
        </div>
      </form>`;
    document.getElementById('artist-modal').classList.add('open');

    document.getElementById('edit-proj-form').addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        const fd = new FormData(ev.target);
        const payload = Object.fromEntries(fd.entries());
        payload.openForInvestment = document.getElementById('edit-open-inv')?.checked ? true : false;
        await EW.api(`/api/dashboard/projects/${pid}`, {
          method: 'PUT',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify(payload)
        });
        closeArtistModal();
        EW.toast('Project updated successfully!');
        await refreshOverview();
        renderProjects();
      } catch (err) { EW.toast(err.message, 'error'); }
    });
  };

  window.setProjectLifecycleStatus = async (pid, status) => {
    try {
      const res = await EW.api(`/api/dashboard/projects/${pid}/status`, {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status })
      });
      EW.toast(res.message);
      await refreshOverview();
      renderProjects();
    } catch (err) { EW.toast(err.message, 'error'); }
  };

  window.deleteProjectById = async (pid) => {
    if (!confirm('Delete this casting project and all linked applications?')) return;
    try {
      await EW.api(`/api/dashboard/projects/${pid}`, { method: 'DELETE' });
      EW.toast('Casting project deleted');
      await refreshOverview();
      renderProjects();
    } catch (err) { EW.toast(err.message, 'error'); }
  };

  window.openProjectBriefModal = async (pid) => {
    if (!cachedProjects.length) {
      cachedProjects = await EW.api('/api/dashboard/projects?filter=ALL');
    }
    const p = cachedProjects.find(x => x.id === pid) || (state.overview.recentProjects || []).find(x => x.id === pid);
    if (!p) return;
    let refImgs = [];
    let lookImgs = [];
    try { refImgs = JSON.parse(p.referenceImagePathsJson || '[]'); } catch (_) {}
    try { lookImgs = JSON.parse(p.characterLookPathsJson || '[]'); } catch (_) {}

    const kv = (k, v) => `<div style="padding:8px 10px; background:var(--bg-ivory); border-radius:8px; font-size:0.84rem;"><div style="font-size:0.72rem; color:var(--text-muted); font-weight:700;">${k}</div><strong>${EW.esc(v || '—')}</strong></div>`;
    document.getElementById('am-title').textContent = p.projectTitle;
    document.getElementById('am-body').innerHTML = `
      <div style="display:flex; flex-direction:column; gap:14px;">
        <div style="display:grid; grid-template-columns:1fr 1fr; gap:8px;">
          ${kv('Project Type / Language / Status', `${p.projectType} · ${p.projectLanguage || '—'} · ${p.projectStage || '—'}`)}
          ${kv('Production Banner / Casting Company', `${p.productionHouseName || '—'} / ${p.castingCompanyName || p.companyName}`)}
          ${kv('Required Talent & Count', `${p.targetCategory} (${p.artistsRequiredCount || 1}) · ${p.targetGender} · ${p.ageMin}-${p.ageMax} yrs`)}
          ${kv('Height / Appearance / Experience', `${p.heightRequirement || 'Any'} · ${p.preferredAppearance || '—'} · ${p.experienceLevel || 'Both'}`)}
          ${kv('Character & Role', `${p.characterName ? p.characterName + ' — ' : ''}${p.roleDescription || p.projectDetails}`)}
          ${kv('Shoot & Audition Schedule', `Shoot: ${p.location || '—'} (${p.shootingStartDate || 'TBD'} to ${p.shootingEndDate || 'TBD'}, ${p.shootingDuration || '—'}) | Audition: ${p.auditionType || 'Online'} @ ${p.auditionLocation || '—'} on ${p.auditionDate || 'TBD'}`)}
          ${kv('Availability', p.availabilityRequirements)}
          ${kv('Payment & Logistics', `${p.paymentType || 'Paid'} · ${p.budget || '—'} (${p.paymentBasis || '—'}) | Stay: ${p.accommodationProvided || 'No'}, Food: ${p.foodProvided || 'No'}, Travel: ${p.travelExpensesCovered || 'No'}`)}
          ${kv('Audition Process & Deadline', `${p.auditionProcess || '—'} | Self-Intro Video: ${p.selfIntroVideoRequired || 'Yes'}, Portfolio: ${p.portfolioRequired || 'Yes'} | Apply by: ${p.lastDateToApply || p.expiryDate}`)}
          ${kv('Audition Instructions', p.auditionInstructions)}
          ${kv('Application Requirements', `Photos: ${p.requiredPhotographs || '—'} | Intro: ${p.introVideoRequirement || '—'} | Portfolio: ${p.actingPortfolioRequirement || '—'} | Work Links: ${p.previousWorkLinksReq || '—'} | Contact: ${p.applicantContactReq || '—'} | Extra Docs: ${p.additionalDocumentsReq || 'None'}`)}
          ${kv('Casting Contact Info', `${p.castingDirectorName || '—'} | ${p.contactEmail || '—'} | ${p.contactNumber || '—'} | WhatsApp: ${p.whatsappNumber || '—'} | ${p.websiteOrSocialLinks || '—'}`)}
        </div>
        ${p.auditionScript ? `<div style="padding:12px; background:#FAF7F2; border:1px solid var(--border-light); border-radius:10px; font-size:0.86rem;"><strong>Audition Script / Dialogue:</strong><br>${EW.esc(p.auditionScript)}</div>` : ''}
        <div style="display:flex; gap:10px; flex-wrap:wrap;">
          ${p.projectPosterPath ? `<a href="${EW.esc(p.projectPosterPath)}" target="_blank" class="btn btn-outline-dark btn-sm">Project Poster ↗</a>` : ''}
          ${p.projectPromotionalImagePath ? `<a href="${EW.esc(p.projectPromotionalImagePath)}" target="_blank" class="btn btn-outline-dark btn-sm">Promotional Image ↗</a>` : ''}
          ${p.auditionScriptPdfPath ? `<a href="${EW.esc(p.auditionScriptPdfPath)}" target="_blank" class="btn btn-primary btn-sm">Audition Script PDF ↗</a>` : ''}
        </div>
        ${refImgs.length ? `<div><strong style="font-size:0.85rem;">Reference Images:</strong><div style="display:flex; gap:8px; flex-wrap:wrap; margin-top:6px;">${refImgs.map(u => `<a href="${EW.esc(u)}" target="_blank"><img src="${EW.esc(u)}" style="width:76px; height:76px; object-fit:cover; border-radius:8px;"></a>`).join('')}</div></div>` : ''}
        ${lookImgs.length ? `<div><strong style="font-size:0.85rem;">Character Look References:</strong><div style="display:flex; gap:8px; flex-wrap:wrap; margin-top:6px;">${lookImgs.map(u => `<a href="${EW.esc(u)}" target="_blank"><img src="${EW.esc(u)}" style="width:76px; height:76px; object-fit:cover; border-radius:8px;"></a>`).join('')}</div></div>` : ''}
      </div>`;
    document.getElementById('artist-modal').classList.add('open');
  };

  window.openProjectApplications = (pid) => {
    state.appProjectId = pid;
    switchSection('applications');
  };

  window.promoteProject = async (pid) => {
    try {
      const res = await EW.api(`/api/dashboard/projects/${pid}/promote`, { method: 'POST' });
      EW.toast(res.message);
      await renderProjects();
    } catch (err) {
      EW.toast(err.message, 'error');
      if (err.status === 402 && confirm(`${err.message}\n\nOpen Subscription Passes page to upgrade now?`)) {
        window.location.href = '/passes.html';
      }
    }
  };

  window.openShareModal = (pid, title) => {
    const link = `${window.location.origin}/?casting=${pid}`;
    document.getElementById('share-proj-name').textContent = title;
    document.getElementById('share-link-input').value = link;
    document.getElementById('share-x').href = `https://twitter.com/intent/tweet?text=${encodeURIComponent('Audition open on Entertainment World: ' + title + ' ' + link)}`;
    document.getElementById('share-fb').href = `https://www.facebook.com/sharer/sharer.php?u=${encodeURIComponent(link)}`;
    document.getElementById('share-wa').href = `https://wa.me/?text=${encodeURIComponent('Casting Call on Entertainment World: ' + title + ' ' + link)}`;
    document.getElementById('share-modal').classList.add('open');
  };

  window.copyShareLink = () => {
    const inp = document.getElementById('share-link-input');
    inp.select();
    navigator.clipboard.writeText(inp.value).catch(() => {});
    EW.toast('Casting link copied to clipboard!');
  };

  // ================= 4. VIEW APPLICATIONS + RATINGS + COMMENTS =================
  async function renderApplications() {
    showDashLoading('Loading applicant pipeline...');
    try {
      const qs = new URLSearchParams({
        tab: state.appTab,
        role: state.appRole,
        professionalType: state.appProfType,
        q: state.appQuery,
        sort: state.appSort
      });
      if (state.appProjectId) qs.set('projectId', state.appProjectId);
      if (state.appAgeMin) qs.set('ageMin', state.appAgeMin);
      if (state.appAgeMax) qs.set('ageMax', state.appAgeMax);
      if (state.appLanguage) qs.set('language', state.appLanguage);
      if (state.appLocation) qs.set('location', state.appLocation);
      if (state.appExperience) qs.set('experience', state.appExperience);
      const data = await EW.api(`/api/dashboard/applications?${qs}`);
    const projects = data.projects || [];
    const active = data.activeProject;
    const apps = [...(data.applications || [])].sort((x, y) => {
      const tx = Date.parse(x.appliedAt || x.createdAt || x.updatedAt || '') || 0;
      const ty = Date.parse(y.appliedAt || y.createdAt || y.updatedAt || '') || 0;
      if (ty !== tx) return ty - tx;
      return Number(y.id || 0) - Number(x.id || 0);
    });
    const counts = data.statusCounts || {};
    state.cachedApplications = apps;

    const tabList = ['ALL', 'APPLIED', 'UNDER_REVIEW', 'SHORTLISTED', 'INVITED', 'AUDITION_COMPLETED', 'SELECTED', 'OFFER_SENT', 'OFFER_ACCEPTED', 'CONFIRMED', 'REJECTED', 'BACKUPS'];

    document.getElementById('dash-view').innerHTML = `
      <div>
          <div class="ew-pipeline-banner">
            <div>
              <div class="ew-pipeline-eyebrow">REQUESTS RECEIVED</div>
              <div class="ew-pipeline-title">${active ? EW.esc(active.projectTitle) : 'All Casting Projects'}</div>
            </div>
            <div class="ew-pipeline-actions">
              <button type="button" onclick="switchSection('selection')" class="btn btn-outline-dark btn-sm">Compare / Final Cast</button>
              <button type="button" onclick="downloadSelectedExcel()" class="btn btn-gold btn-sm">Download Excel</button>
              <button type="button" onclick="bulkInviteSelected(${active ? active.id : null})" class="btn btn-primary btn-sm">Invite to Audition</button>
            </div>
          </div>

          <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px; margin-bottom:10px;">
            <div style="display:flex; gap:8px; align-items:center; flex-wrap:wrap;">
              <select class="form-select" style="width:230px;" onchange="selectAppProject(this.value ? Number(this.value) : null)" aria-label="Filter by Casting Project">
                <option value="" ${!active ? 'selected' : ''}>All Casting Projects</option>
                ${projects.map(p => `<option value="${p.id}" ${active && active.id === p.id ? 'selected' : ''}>${EW.esc(p.projectTitle)} (${p.applicationsCount})</option>`).join('')}
              </select>
              <button type="button" class="btn btn-sm ${state.appTab === 'APPLIED' ? 'btn-primary' : 'btn-outline-dark'}" onclick="setAppTab('APPLIED')">Recent Requests (${counts.APPLIED ?? 0})</button>
              <button type="button" class="btn btn-sm ${state.appTab === 'ALL' ? 'btn-primary' : 'btn-outline-dark'}" onclick="setAppTab('ALL')">All Requests (${counts.ALL ?? 0})</button>
            </div>
            <button type="button" class="btn btn-outline-dark btn-sm"
              onclick="const p=document.getElementById('apps-filter-panel');const open=p.style.display==='none';p.style.display=open?'block':'none';this.textContent=open?'Hide Filter ▲':'Filter ▼';">Filter ▼</button>
          </div>
          <div id="apps-filter-panel" class="card" style="display:none; padding:14px 16px; margin-bottom:14px;">
            <div style="display:flex; gap:8px; flex-wrap:wrap; margin-bottom:12px; align-items:center;">
              <input class="form-control" style="max-width:200px;" placeholder="Search actor/influencer..." value="${EW.esc(state.appQuery)}" onchange="setAppQuery(this.value)">
              <select class="form-select" style="width:205px;" onchange="setAppFilter('appProfType', this.value)">
                ${renderProfessionalTypeOptions(state.appProfType)}
              </select>
              <select class="form-select" style="width:165px;" onchange="setAppRole(this.value)">
                <option value="ALL">All Roles</option>
                ${(data.roles || []).map(r => `<option value="${EW.esc(r)}" ${state.appRole === r ? 'selected' : ''}>${EW.esc(r)}</option>`).join('')}
              </select>
              <input type="number" class="form-control" style="width:88px;" placeholder="Age min" value="${EW.esc(state.appAgeMin)}" onchange="setAppFilter('appAgeMin', this.value)">
              <input type="number" class="form-control" style="width:88px;" placeholder="Age max" value="${EW.esc(state.appAgeMax)}" onchange="setAppFilter('appAgeMax', this.value)">
              <input class="form-control" style="max-width:130px;" placeholder="Language..." value="${EW.esc(state.appLanguage)}" onchange="setAppFilter('appLanguage', this.value)">
              <input class="form-control" style="max-width:130px;" placeholder="Location..." value="${EW.esc(state.appLocation)}" onchange="setAppFilter('appLocation', this.value)">
              <select class="form-select" style="width:140px;" onchange="setAppFilter('appExperience', this.value)">
                <option value="">Any Exp</option>
                ${['Fresher', 'Beginner', 'Intermediate', 'Experienced', 'Celebrity'].map(e => `<option value="${e}" ${state.appExperience === e ? 'selected' : ''}>${e}</option>`).join('')}
              </select>
              <select class="form-select" style="width:150px;" onchange="setAppSort(this.value)">
                <option value="RELEVANCE" ${state.appSort === 'RELEVANCE' ? 'selected' : ''}>Sort: Recent</option>
                <option value="POPULAR" ${state.appSort === 'POPULAR' ? 'selected' : ''}>Sort: Most Viewed</option>
              </select>
              <button type="button" class="btn btn-outline-dark btn-sm" onclick="clearAppFilters()">Clear</button>
            </div>
            <div style="display:flex; gap:6px; flex-wrap:wrap;">
              ${tabList.map(t => `
                <button class="btn btn-sm ${state.appTab === t ? 'btn-dark' : 'btn-outline-dark'}" onclick="setAppTab('${t}')">
                  ${t === 'ALL' ? 'ALL' : t.replace(/_/g, ' ').replace(/\b\w/g, c => c)} (${counts[t] ?? 0})
                </button>`).join('')}
            </div>
          </div>

          <div style="display:grid; gap:10px;">
            ${apps.map(item => {
              const a = item.artist || {};
              const st = String(item.status || 'APPLIED').toUpperCase();
              const lockedPre = new Set(['SELECTED', 'OFFER_SENT', 'OFFER_ACCEPTED', 'CONTRACT_SIGNED', 'CONFIRMED']).has(st);
              return `
              <div class="card" style="padding:14px 16px; display:flex; align-items:center; justify-content:space-between; gap:14px; flex-wrap:wrap;">
                <div style="display:flex; align-items:center; gap:12px; min-width:260px; flex:1;">
                  <input type="checkbox" class="artist-check" onchange="toggleArtistCheck(${a.id}, this.checked)" ${state.selectedArtistIds.has(a.id) ? 'checked' : ''} style="flex-shrink:0;">
                  <img src="${EW.safeImg(a.avatarUrl, a.fullName)}" alt="${EW.esc(a.fullName)}" onclick="viewArtistPortfolio(${a.id})" style="width:56px; height:56px; border-radius:12px; object-fit:cover; object-position:center top; cursor:pointer; flex-shrink:0; border:1px solid var(--border-light);">
                  <div style="min-width:0; flex:1;">
                    <div style="display:flex; align-items:center; gap:8px; flex-wrap:wrap;">
                      <strong onclick="viewArtistPortfolio(${a.id})" style="font-size:0.98rem; cursor:pointer; color:#f8fafc;">${EW.esc(a.fullName)}</strong>
                      <span class="badge ${EW.badgeClass(st)}">${EW.esc(st.replace(/_/g, ' '))}</span>
                      <span class="badge badge-neutral">${EW.esc(a.category || 'Actor')}</span>
                      ${a.profileVerified ? '<span class="badge badge-approved">✓ Verified</span>' : ''}
                    </div>
                    <div style="font-size:0.8rem; color:var(--text-muted); margin-top:4px; display:flex; gap:10px; flex-wrap:wrap;">
                      <span>Project: <strong style="color:#e2e8f0;">${EW.esc(item.projectTitle || (active ? active.projectTitle : '—'))}</strong></span>
                      <span>Role: <strong style="color:#34d399;">${EW.esc(item.assignedRole || item.roleName || '—')}</strong></span>
                      <span>${EW.esc(a.city || '—')} · ${a.age || '—'} yrs</span>
                    </div>
                    ${item.internalComment ? `<div style="font-size:0.77rem; color:#cbd5e1; margin-top:3px; font-style:italic;">"${EW.esc(item.internalComment)}"</div>` : ''}
                  </div>
                </div>
                <div style="display:flex; gap:6px; flex-wrap:wrap; align-items:center; justify-content:flex-end;">
                  <button type="button" class="btn btn-primary btn-sm" onclick="EW_OPS.openScheduleAuditionModal(${a.id}, ${item.projectId}, ${item.applicationId}, '${EW.esc(String(item.assignedRole || item.roleName || '').replace(/'/g, ''))}')">🎥 Take Audition</button>
                  <button type="button" class="btn btn-outline-dark btn-sm" onclick="openAppReviewModal(${item.applicationId})">Review / Rate</button>
                  <button type="button" class="btn btn-outline-dark btn-sm" onclick="quickAppStatus(${item.applicationId}, 'SHORTLISTED')" ${lockedPre ? 'disabled' : ''}>Shortlist</button>
                  <button type="button" class="btn btn-dark btn-sm" onclick="quickAppStatus(${item.applicationId}, 'SELECTED')">Select</button>
                  <button type="button" class="btn btn-outline-dark btn-sm" style="color:#f87171;" onclick="quickAppStatus(${item.applicationId}, 'REJECTED')">Reject</button>
                  <button type="button" class="btn btn-outline-dark btn-sm" style="color:#f87171; border-color:rgba(248,113,113,0.4);" onclick="deleteApplicationRow(${item.applicationId}, '${EW.esc(String(a.fullName || 'this artist').replace(/'/g, ''))}')">🗑 Delete</button>
                  <button type="button" class="btn btn-outline-dark btn-sm" onclick="viewArtistPortfolio(${a.id})">Portfolio</button>
                </div>
              </div>`;
            }).join('') || '<div class="card" style="padding:28px; text-align:center;">No applications matched in this tab.</div>'}
          </div>
      </div>`;
    } catch (err) {
      showDashError('Unable to Load Applications', err);
    }
  }

  window.selectAppProject = (pid) => { state.appProjectId = pid; renderApplications(); };
  window.setAppTab = (t) => { state.appTab = t; renderApplications(); };
  window.setAppRole = (r) => { state.appRole = r; renderApplications(); };
  window.setAppQuery = (q) => { state.appQuery = q; renderApplications(); };
  window.setAppSort = (s) => { state.appSort = s; renderApplications(); };
  window.setAppFilter = (key, val) => { state[key] = val; renderApplications(); };
  window.clearAppFilters = () => {
    state.appQuery = '';
    state.appRole = 'ALL';
    state.appProfType = 'ALL';
    state.appTab = 'APPLIED';
    state.appAgeMin = '';
    state.appAgeMax = '';
    state.appLanguage = '';
    state.appLocation = '';
    state.appExperience = '';
    renderApplications();
  };

  window.deleteApplicationRow = async (appId, artistName) => {
    if (!confirm(`Remove ${artistName || 'this application'} permanently?`)) return;
    try {
      await EW.api(`/api/dashboard/applications/${appId}`, { method: 'DELETE' });
      EW.toast(`${artistName || 'Application'} deleted!`);
      await refreshOverview();
      renderApplications();
    } catch (err) { EW.toast(err.message || 'Unable to delete application.', 'error'); }
  };

  window.quickAppStatus = async (appId, status) => {
    if (!guardPassAction('Take a subscription pass before shortlisting, selecting, or responding to applicants.')) return;
    try {
      await EW.api(`/api/dashboard/applications/${appId}/review`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status })
      });
      state.selectedArtistIds.clear();
      EW.toast(`Application updated to ${status}!`);
      await refreshOverview();
      renderApplications();
    } catch (err) { EW.toast(err.message, 'error'); }
  };

  window.openAppReviewModal = (appId) => {
    if (!guardPassAction('Take a subscription pass before reviewing or messaging applicants.')) return;
    const item = (state.cachedApplications || []).find(x => x.applicationId === appId);
    if (!item) return;
    document.getElementById('am-title').textContent = `Review Application — ${item.artist.fullName}`;
    const extraPhotos = Array.isArray(item.additionalPhotos) ? item.additionalPhotos : [];
    document.getElementById('am-body').innerHTML = `
      ${(item.coverMessage || item.portfolioUrl || extraPhotos.length || item.submissionVideoUrl) ? `
        <div style="padding:12px; border-radius:12px; background:var(--bg-ivory); border:1px solid var(--border-light); margin-bottom:14px; font-size:0.84rem;">
          ${item.roleName ? `<div style="margin-bottom:4px;"><strong>Applied Role:</strong> ${EW.esc(item.roleName)}</div>` : ''}
          ${item.coverMessage ? `<div style="margin-bottom:6px;"><strong>Actor Note:</strong> "${EW.esc(item.coverMessage)}"</div>` : ''}
          <div style="display:flex; gap:8px; flex-wrap:wrap; align-items:center;">
            ${item.portfolioUrl ? `<a href="${EW.esc(item.portfolioUrl)}" target="_blank" class="btn btn-outline-dark btn-sm">Submitted Portfolio ↗</a>` : ''}
            ${item.submissionVideoUrl ? `<button type="button" class="btn btn-outline-dark btn-sm" onclick="playVideoModal('${EW.esc(item.submissionVideoUrl)}', '${EW.esc(item.artist.fullName)} — Submission')">▶ Intro / Audition Video</button>` : ''}
            ${extraPhotos.map((ph, idx) => `<a href="${EW.esc(ph)}" target="_blank" class="btn btn-outline-dark btn-sm">Photo #${idx + 1} ↗</a>`).join('')}
          </div>
        </div>` : ''}
      <form id="app-review-form" style="display:grid; grid-template-columns:1fr 1fr; gap:12px;">
        <div>
          <label class="form-label">Decision Status</label>
          <select name="status" class="form-select">
            ${['APPLIED', 'UNDER_REVIEW', 'SHORTLISTED', 'INVITED', 'AUDITION_INVITED', 'AUDITION_COMPLETED', 'SUGGESTED', 'SELECTED', 'OFFER_SENT', 'OFFER_ACCEPTED', 'CONTRACT_SIGNED', 'CONFIRMED', 'REJECTED'].map(s => {
              const curUp = String(item.applicationStatus || '').toUpperCase();
              const lockedSet = new Set(['SELECTED', 'OFFER_SENT', 'OFFER_ACCEPTED', 'CONTRACT_SIGNED', 'CONFIRMED']);
              const preSet = new Set(['APPLIED', 'UNDER_REVIEW', 'SHORTLISTED', 'INVITED', 'AUDITION_INVITED', 'AUDITION_COMPLETED', 'SUGGESTED']);
              const disabledAttr = (lockedSet.has(curUp) && preSet.has(s)) ? 'disabled' : '';
              return `<option value="${s}" ${curUp === s ? 'selected' : ''} ${disabledAttr}>${s}</option>`;
            }).join('')}
          </select>
        </div>
        <div>
          <label class="form-label">Internal Rating (1 to 5)</label>
          <select name="rating" class="form-select">
            <option value="">-- Unrated --</option>
            ${[5, 4, 3, 2, 1].map(r => `<option value="${r}" ${item.rating === r ? 'selected' : ''}>${r} Star${r > 1 ? 's' : ''}</option>`).join('')}
          </select>
        </div>
        <div>
          <label class="form-label">Assigned Character / Role</label>
          <input name="assignedRole" class="form-control" value="${EW.esc(item.assignedRole || item.roleName || '')}">
        </div>
        <div style="display:flex; align-items:flex-end; padding-bottom:8px;">
          <label style="display:flex; align-items:center; gap:8px; font-weight:700; font-size:0.86rem;">
            <input type="checkbox" name="backupCandidate" ${item.backupCandidate ? 'checked' : ''}> Mark as Backup Artist
          </label>
        </div>
        <div style="grid-column:span 2;">
          <label class="form-label">Internal Casting Notes / Comment</label>
          <textarea name="internalComment" class="form-textarea" placeholder="Add private casting panel feedback, chemistry notes, or availability concerns...">${EW.esc(item.internalComment || '')}</textarea>
        </div>
        <div style="grid-column:span 2; display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px;">
          <div style="display:flex; gap:8px; flex-wrap:wrap;">
            <button type="button" class="btn btn-outline-dark btn-sm" onclick="closeArtistModal(); EW_OPS.openScheduleAuditionModal(${item.artist.id}, ${item.projectId}, ${item.applicationId}, '${EW.esc(item.roleName)}')">📅 Schedule Audition</button>
            <button type="button" class="btn btn-dark btn-sm" onclick="closeArtistModal(); EW_OPS.openSendOfferModal({applicationId:${item.applicationId}, artistName:'${EW.esc(item.artist.fullName)}', projectTitle:'${EW.esc(item.assignedRole || item.roleName)}', assignedRole:'${EW.esc(item.assignedRole || item.roleName)}'})">🎁 Send Offer</button>
            <button type="button" class="btn btn-outline-dark btn-sm" onclick="closeArtistModal(); EW_OPS.openMessageModal(${item.artist.id}, ${item.projectId})">✉ Message Artist</button>
          </div>
          <button type="submit" class="btn btn-primary">Save Review &amp; Rating</button>
        </div>
      </form>`;
    document.getElementById('artist-modal').classList.add('open');

    document.getElementById('app-review-form').addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        const fd = new FormData(ev.target);
        await EW.api(`/api/dashboard/applications/${appId}/review`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            status: fd.get('status'),
            rating: fd.get('rating') || null,
            assignedRole: fd.get('assignedRole'),
            internalComment: fd.get('internalComment'),
            backupCandidate: fd.has('backupCandidate')
          })
        });
        closeArtistModal();
        EW.toast('Application review & rating saved!');
        await refreshOverview();
        renderApplications();
      } catch (err) { EW.toast(err.message, 'error'); }
    });
  };

  // ================= 5. SEARCH ARTISTS + ACTOR MANAGEMENT =================
  function collectSearchFormFilters(formEl, overrides = {}) {
    const fd = new FormData(formEl);
    return {
      sortBy: fd.get('sortBy') || 'Relevant',
      professionalType: (overrides.professionalType !== undefined ? overrides.professionalType : fd.get('professionalType')) || 'ALL',
      category: (overrides.category !== undefined ? overrides.category : fd.get('category')) || 'All',
      gender: fd.get('gender') || 'All',
      agency: fd.get('agency') || 'All',
      ageMin: Number(fd.get('ageMin') || 0),
      ageMax: Number(fd.get('ageMax') || 75),
      city: String((overrides.city !== undefined ? overrides.city : fd.get('city')) || '').trim(),
      expertise: fd.get('expertise') || 'All',
      language: String(fd.get('language') || '').trim(),
      skills: String(fd.get('skills') || '').trim(),
      keyword: String((overrides.keyword !== undefined ? overrides.keyword : fd.get('keyword')) || '').trim(),
      videoOnly: fd.has('videoOnly'),
      verifiedOnly: fd.has('verifiedOnly'),
      recordHistory: overrides.recordHistory !== false
    };
  }

  function countActiveAdvancedFilters(f) {
    let n = 0;
    if (f.sortBy && f.sortBy !== 'Relevant') n++;
    if (f.gender && f.gender !== 'All') n++;
    if (f.agency && f.agency !== 'All') n++;
    if (Number(f.ageMin || 0) > 0 || Number(f.ageMax ?? 75) < 75) n++;
    if (f.expertise && f.expertise !== 'All') n++;
    if (String(f.language || '').trim()) n++;
    if (String(f.skills || '').trim()) n++;
    if (f.videoOnly) n++;
    if (f.verifiedOnly) n++;
    return n;
  }

  async function renderSearchArtists(customFilters = null) {
    const filters = customFilters || {
      sortBy: 'Relevant', professionalType: 'ALL', category: 'All', gender: 'All', agency: 'All',
      ageMin: 0, ageMax: 75, city: '', expertise: 'All', language: '', skills: '', keyword: '', videoOnly: false, verifiedOnly: false
    };
    const res = await EW.api('/api/dashboard/artists/search', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(filters)
    });
    state.cachedSearchArtists = res.artists || [];

    const discoveredCities = state.cachedSearchArtists
      .map(a => String(a.city || '').trim())
      .filter(Boolean);
    const mergedCityMap = new Map();
    [...(state.knownArtistCities || []), ...discoveredCities].forEach(c => {
      const k = c.toLowerCase();
      if (!mergedCityMap.has(k)) mergedCityMap.set(k, c);
    });
    state.knownArtistCities = Array.from(mergedCityMap.values()).sort((a, b) => a.localeCompare(b));

    const advCount = countActiveAdvancedFilters(filters);
    const hasTopCategory = Boolean((filters.professionalType && filters.professionalType !== 'ALL') || (filters.category && filters.category !== 'All'));
    const hasAnyFilter = advCount > 0 || hasTopCategory || Boolean(String(filters.keyword || '').trim()) || Boolean(String(filters.city || '').trim());
    const currentCityLc = String(filters.city || '').trim().toLowerCase();

    document.getElementById('dash-view').innerHTML = `
      <div class="ew-directory-wrap">
        <div id="artist-search-topbar" class="card ew-search-topbar">
          <div class="ew-search-field">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <circle cx="11" cy="11" r="8"></circle>
              <line x1="21" y1="21" x2="16.65" y2="16.65"></line>
            </svg>
            <input id="top-artist-keyword" type="search" class="form-control ew-top-input" value="${EW.esc(filters.keyword || '')}" placeholder="Search actors by name, role, skills, keyword...">
          </div>

          <div class="ew-cat-combo">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M4 6h16M4 12h10M4 18h6"></path>
            </svg>
            <select id="top-artist-category" class="form-select ew-cat-select" title="Filter by Actor Category / Role Type">
              ${renderTopCategoryOptions(filters)}
            </select>
          </div>

          <div class="ew-loc-combo">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"></path>
              <circle cx="12" cy="10" r="3"></circle>
            </svg>
            <select id="top-artist-city-pick" class="form-select ew-loc-select" title="Filter by location">
              <option value="">All Locations</option>
              ${state.knownArtistCities.map(c =>
                `<option value="${EW.esc(c)}" ${currentCityLc && c.toLowerCase() === currentCityLc ? 'selected' : ''}>${EW.esc(c)}</option>`
              ).join('')}
            </select>
            <input id="top-artist-city" type="text" class="form-control ew-loc-input" value="${EW.esc(filters.city || '')}" placeholder="Or type city...">
          </div>

          <div class="ew-search-top-actions">
            <button id="top-artist-search-btn" type="button" class="btn btn-primary btn-sm">Search</button>
            <button id="toggle-artist-filters-btn" type="button" class="btn btn-outline-dark btn-sm ew-filter-toggle ${state.searchFiltersOpen || advCount > 0 ? 'is-active' : ''}">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" style="vertical-align:middle; margin-right:5px;"><polygon points="22 3 2 3 10 12.46 10 19 14 21 14 12.46 22 3"></polygon></svg>
              Filters${advCount > 0 ? ` (${advCount})` : ''}
            </button>
            ${hasAnyFilter ? `<button type="button" onclick="renderSearchReset()" class="btn btn-outline-dark btn-sm">Reset</button>` : ''}
          </div>
        </div>

        <form id="artist-search-form" class="card ew-filter-drawer" style="${state.searchFiltersOpen ? '' : 'display:none;'}">
          <input type="hidden" name="professionalType" value="${EW.esc(filters.professionalType || 'ALL')}">
          <input type="hidden" name="category" value="${EW.esc(filters.category || 'All')}">
          <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:14px; gap:12px; flex-wrap:wrap;">
            <div>
              <h3 style="margin:0; font-size:0.98rem;">All Actor Filter Options</h3>
              <span style="font-size:0.78rem; color:var(--text-muted);">Refine talent directory by gender, age range, agency, language, skills &amp; verification.</span>
            </div>
            <button id="close-artist-filters-btn" type="button" class="btn btn-outline-dark btn-sm">Hide Filters</button>
          </div>

          <div class="ew-filter-grid">
            <div>
              <label class="form-label">Sort By</label>
              <select name="sortBy" class="form-select">
                <option ${filters.sortBy === 'Relevant' ? 'selected' : ''}>Relevant</option>
                <option ${filters.sortBy === 'Most Viewed' ? 'selected' : ''}>Most Viewed</option>
                <option ${filters.sortBy === 'Newest' ? 'selected' : ''}>Newest</option>
              </select>
            </div>
            <div>
              <label class="form-label">Gender</label>
              <select name="gender" class="form-select">
                <option ${filters.gender === 'All' ? 'selected' : ''}>All</option>
                <option ${filters.gender === 'Male' ? 'selected' : ''}>Male</option>
                <option ${filters.gender === 'Female' ? 'selected' : ''}>Female</option>
              </select>
            </div>
            <div>
              <label class="form-label">Select an Agency</label>
              <select name="agency" class="form-select">
                <option ${filters.agency === 'All' ? 'selected' : ''}>All</option>
                <option ${filters.agency === 'Entertainment World' ? 'selected' : ''}>Entertainment World</option>
                <option ${filters.agency === 'Partner Studio' ? 'selected' : ''}>Partner Studio</option>
                <option ${filters.agency === 'Independent' ? 'selected' : ''}>Independent</option>
              </select>
            </div>
            <div>
              <label class="form-label">Location</label>
              <input name="city" class="form-control" value="${EW.esc(filters.city || '')}" placeholder="Any (e.g. Mumbai, Bengaluru)">
            </div>
            <div>
              <label class="form-label">Age Range (${filters.ageMin} - ${filters.ageMax})</label>
              <div style="display:grid; grid-template-columns:1fr 1fr; gap:8px;">
                <input type="number" name="ageMin" class="form-control" min="0" max="75" value="${filters.ageMin}">
                <input type="number" name="ageMax" class="form-control" min="0" max="75" value="${filters.ageMax}">
              </div>
            </div>
            <div>
              <label class="form-label">Experience / Expertise</label>
              <select name="expertise" class="form-select">
                <option ${filters.expertise === 'All' ? 'selected' : ''}>All</option>
                <option ${filters.expertise === 'Fresher' ? 'selected' : ''}>Fresher</option>
                <option ${filters.expertise === 'Intermediate' ? 'selected' : ''}>Intermediate</option>
                <option ${filters.expertise === 'Professional' ? 'selected' : ''}>Professional</option>
              </select>
            </div>
            <div>
              <label class="form-label">Language</label>
              <input name="language" class="form-control" value="${EW.esc(filters.language || '')}" placeholder="e.g. Hindi, English">
            </div>
            <div>
              <label class="form-label">Skills</label>
              <input name="skills" class="form-control" value="${EW.esc(filters.skills || '')}" placeholder="e.g. Method Acting, Vocal, Stunts">
            </div>
            <div style="grid-column:span 2;">
              <label class="form-label">Name / Keyword</label>
              <input name="keyword" class="form-control" value="${EW.esc(filters.keyword || '')}" placeholder="e.g. drama, dubbing, lead">
            </div>
          </div>

          <div class="ew-filter-footer">
            <div style="display:flex; gap:18px; flex-wrap:wrap; align-items:center;">
              <label style="display:flex; align-items:center; gap:8px; font-size:0.84rem; font-weight:600; cursor:pointer;">
                <input type="checkbox" name="videoOnly" ${filters.videoOnly ? 'checked' : ''} style="accent-color:var(--lime);"> Only with showreel video
              </label>
              <label style="display:flex; align-items:center; gap:8px; font-size:0.84rem; font-weight:600; cursor:pointer;">
                <input type="checkbox" name="verifiedOnly" ${filters.verifiedOnly ? 'checked' : ''} style="accent-color:var(--lime);"> Only verified actor profiles
              </label>
            </div>
            <div style="display:flex; gap:8px; flex-wrap:wrap;">
              <button type="button" onclick="renderSearchReset()" class="btn btn-outline-dark btn-sm">Reset All</button>
              <button type="submit" class="btn btn-primary btn-sm">Apply Filters</button>
            </div>
          </div>
        </form>

        ${renderBulkActionBar(res.total)}

        <div class="artists-grid">
          ${state.cachedSearchArtists.map(a => renderArtistCard(a)).join('') || '<div class="card" style="grid-column:1 / -1; padding:32px; text-align:center;">No artists matched your search or filters.</div>'}
        </div>
      </div>`;

    const formEl = document.getElementById('artist-search-form');
    const drawerEl = document.getElementById('artist-search-form');
    const toggleBtn = document.getElementById('toggle-artist-filters-btn');
    const closeDrawerBtn = document.getElementById('close-artist-filters-btn');
    const topKwInput = document.getElementById('top-artist-keyword');
    const topCategorySelect = document.getElementById('top-artist-category');
    const topCityInput = document.getElementById('top-artist-city');
    const topCitySelect = document.getElementById('top-artist-city-pick');
    const topSearchBtn = document.getElementById('top-artist-search-btn');

    const syncTopIntoForm = () => {
      if (formEl && topKwInput && formEl.elements.keyword) formEl.elements.keyword.value = topKwInput.value;
      if (formEl && topCityInput && formEl.elements.city) formEl.elements.city.value = topCityInput.value;
      if (formEl && topCategorySelect) {
        const parsed = parseTopCategoryToken(topCategorySelect.value);
        if (formEl.elements.professionalType) formEl.elements.professionalType.value = parsed.professionalType;
        if (formEl.elements.category) formEl.elements.category.value = parsed.category;
      }
    };

    const runTopSearch = () => {
      syncTopIntoForm();
      const parsedCat = parseTopCategoryToken(topCategorySelect ? topCategorySelect.value : '');
      renderSearchArtists(collectSearchFormFilters(formEl, {
        keyword: topKwInput ? topKwInput.value : '',
        city: topCityInput ? topCityInput.value : '',
        professionalType: parsedCat.professionalType,
        category: parsedCat.category,
        recordHistory: true
      }));
    };

    if (toggleBtn && drawerEl) {
      toggleBtn.addEventListener('click', () => {
        state.searchFiltersOpen = !state.searchFiltersOpen;
        drawerEl.style.display = state.searchFiltersOpen ? '' : 'none';
        toggleBtn.classList.toggle('is-active', state.searchFiltersOpen || advCount > 0);
      });
    }
    if (closeDrawerBtn && drawerEl) {
      closeDrawerBtn.addEventListener('click', () => {
        state.searchFiltersOpen = false;
        drawerEl.style.display = 'none';
        if (toggleBtn) toggleBtn.classList.toggle('is-active', advCount > 0);
      });
    }
    if (topSearchBtn) topSearchBtn.addEventListener('click', runTopSearch);
    if (topCategorySelect) {
      topCategorySelect.addEventListener('change', runTopSearch);
    }
    if (topKwInput) {
      topKwInput.addEventListener('input', () => {
        if (formEl?.elements?.keyword) formEl.elements.keyword.value = topKwInput.value;
      });
      topKwInput.addEventListener('keydown', (e) => {
        if (e.key === 'Enter') { e.preventDefault(); runTopSearch(); }
      });
      topKwInput.addEventListener('search', () => {
        if (formEl?.elements?.keyword) formEl.elements.keyword.value = topKwInput.value;
        if (!topKwInput.value) runTopSearch();
      });
    }
    if (topCityInput) {
      topCityInput.addEventListener('input', () => {
        if (formEl?.elements?.city) formEl.elements.city.value = topCityInput.value;
      });
      topCityInput.addEventListener('keydown', (e) => {
        if (e.key === 'Enter') { e.preventDefault(); runTopSearch(); }
      });
    }
    if (formEl?.elements?.keyword) {
      formEl.elements.keyword.addEventListener('input', () => {
        if (topKwInput) topKwInput.value = formEl.elements.keyword.value;
      });
    }
    if (formEl?.elements?.city) {
      formEl.elements.city.addEventListener('input', () => {
        if (topCityInput) topCityInput.value = formEl.elements.city.value;
      });
    }
    if (topCitySelect) {
      topCitySelect.addEventListener('change', () => {
        if (topCityInput) topCityInput.value = topCitySelect.value;
        runTopSearch();
      });
    }

    formEl.addEventListener('submit', (ev) => {
      ev.preventDefault();
      if (topKwInput && formEl.elements.keyword) topKwInput.value = formEl.elements.keyword.value;
      if (topCityInput && formEl.elements.city) topCityInput.value = formEl.elements.city.value;
      renderSearchArtists(collectSearchFormFilters(ev.target, { recordHistory: true }));
    });
  }
  window.renderSearchReset = () => {
    state.searchFiltersOpen = false;
    return renderSearchArtists();
  };

  function renderBulkActionBar(count) {
    return `
      <div class="card" style="padding:12px 16px; margin-bottom:16px; display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px;">
        <div style="display:flex; align-items:center; gap:10px; flex-wrap:wrap;">
          <button type="button" onclick="toggleSelectAllVisible()" class="btn btn-outline-dark btn-sm">SELECT ALL</button>
          <select id="bulk-action-select" class="form-select" style="width:210px; padding:7px 12px;" onchange="handleBulkSelect(this)">
            <option value="">Bulk Actions...</option>
            <option value="INVITE_AUDITION">Invite to Audition</option>
            <option value="DOWNLOAD_EXCEL">Download Excel${getPlanCaps().canExportExcel === false ? ' (Pass 2+)' : ''}</option>
            <option value="TAG_FOLDER">Tag Artists to Folder</option>
            <option value="COMPARE_ACTORS">Compare Selected</option>
          </select>
        </div>
        <div style="font-size:0.86rem; font-weight:700; color:var(--text-muted);">${count} Profiles Found</div>
      </div>`;
  }

  window.toggleSelectAllVisible = () => {
    const checkboxes = document.querySelectorAll('.artist-check');
    const allChecked = checkboxes.length && Array.from(checkboxes).every(cb => cb.checked);
    checkboxes.forEach(cb => {
      cb.checked = !allChecked;
      const id = Number(cb.dataset.id);
      if (cb.checked) state.selectedArtistIds.add(id);
      else state.selectedArtistIds.delete(id);
    });
  };

  window.onArtistCheck = (cb) => {
    const id = Number(cb.dataset.id);
    if (cb.checked) state.selectedArtistIds.add(id);
    else state.selectedArtistIds.delete(id);
  };

  window.handleBulkSelect = async (sel) => {
    const val = sel.value;
    sel.value = '';
    if (!val) return;
    if (val === 'DOWNLOAD_EXCEL') {
      downloadSelectedExcel();
    } else if (val === 'INVITE_AUDITION') {
      await bulkInviteSelected(state.appProjectId);
    } else if (val === 'TAG_FOLDER') {
      await openTagFolderModal();
    } else if (val === 'COMPARE_ACTORS') {
      const ids = Array.from(state.selectedArtistIds).slice(0, 4);
      if (!ids.length) return EW.toast('Select 2 to 4 artists first to compare.', 'error');
      ids.forEach(id => EW_OPS.addCompareId(id));
      switchSection('selection');
    }
  };

  window.downloadSelectedExcel = () => {
    if (getPlanCaps().canExportExcel === false) {
      EW.toast('Bulk Excel export requires Project Promotion Pass or Subscription Pass. Opening passes...', 'error');
      setTimeout(() => { window.location.href = '/passes.html'; }, 800);
      return;
    }
    const ids = Array.from(state.selectedArtistIds).join(',');
    window.location.href = `/api/dashboard/artists/export-excel${ids ? '?ids=' + encodeURIComponent(ids) : ''}`;
    EW.toast('Downloading Excel roster...');
  };

  window.bulkInviteSelected = async (projectId = null) => {
    const ids = Array.from(state.selectedArtistIds);
    if (!ids.length) return EW.toast('Select at least one artist checkbox first.', 'error');
    try {
      const res = await EW.api('/api/dashboard/artists/bulk-action', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ action: 'INVITE_AUDITION', artistIds: ids, projectId })
      });
      state.selectedArtistIds.clear();
      document.querySelectorAll('.artist-select-cb').forEach(cb => { cb.checked = false; });
      EW.toast(res.message);
      await refreshOverview();
    } catch (err) { EW.toast(err.message, 'error'); }
  };

  async function openTagFolderModal() {
    const ids = Array.from(state.selectedArtistIds);
    if (!ids.length) return EW.toast('Select at least one artist checkbox first.', 'error');
    try {
      const data = await EW.api('/api/dashboard/folders');
      document.getElementById('tag-folder-select').innerHTML = data.folders.map(f =>
        `<option value="${f.id}">${EW.esc(f.folderName)} (${f.count})</option>`).join('');
      document.getElementById('tag-folder-modal').classList.add('open');
    } catch (err) { EW.toast(err.message, 'error'); }
  }

  window.confirmTagArtists = async () => {
    try {
      const ids = Array.from(state.selectedArtistIds);
      const folderId = Number(document.getElementById('tag-folder-select').value);
      const res = await EW.api('/api/dashboard/artists/bulk-action', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ action: 'TAG_FOLDER', artistIds: ids, folderId })
      });
      closeModal('tag-folder-modal');
      state.selectedArtistIds.clear();
      document.querySelectorAll('.artist-select-cb').forEach(cb => { cb.checked = false; });
      EW.toast(res.message);
    } catch (err) { EW.toast(err.message, 'error'); }
  };

  // ================= 6. MY ARTISTS (FOLDERS) =================
  async function renderMyArtists(category = 'All', city = '', professionalType = state.myProfType || 'ALL') {
    showDashLoading('Loading saved artist folders...');
    try {
      state.myProfType = professionalType;
      const qs = new URLSearchParams({ folderId: state.myFolderId || 0, category, city, professionalType });
      const data = await EW.api(`/api/dashboard/folders?${qs}`);

    document.getElementById('dash-view').innerHTML = `
      <div style="display:flex; flex-direction:column; gap:14px;">
        <div class="card" style="padding:16px 20px; display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:12px;">
          <div>
            <h2 style="margin:0 0 2px; font-size:1.25rem;">My Saved Artists</h2>
            <p class="dash-sub" style="margin:0;">Manage saved artist folders and send audition requests directly to saved talent.</p>
          </div>
          <div style="display:flex; gap:8px; flex-wrap:wrap;">
            <button type="button" onclick="promptNewFolder()" class="btn btn-primary btn-sm">+ New Folder</button>
            <button type="button" onclick="downloadSelectedExcel()" class="btn btn-outline-dark btn-sm">Download Excel</button>
          </div>
        </div>

        <div class="card" style="padding:12px 16px; display:flex; gap:8px; flex-wrap:wrap; align-items:center;">
          <button type="button" class="btn btn-sm ${state.myFolderId === 0 ? 'btn-primary' : 'btn-outline-dark'}" onclick="selectMyFolder(0)">
            📁 All Artists (${data.totalSaved})
          </button>
          ${data.folders.map(f => `
            <span style="display:inline-flex; align-items:center; gap:2px;">
              <button type="button" class="btn btn-sm ${state.myFolderId === f.id ? 'btn-primary' : 'btn-outline-dark'}" onclick="selectMyFolder(${f.id})">
                📂 ${EW.esc(f.folderName)} (${f.count})
              </button>
              <button type="button" title="Delete folder" onclick="event.stopPropagation(); deleteFolder(${f.id})" style="border:none; background:transparent; cursor:pointer; color:#94a3b8; font-size:0.85rem; padding:2px 4px;">✕</button>
            </span>`).join('')}
        </div>

        <div style="display:flex; justify-content:flex-end;">
          <button type="button" class="btn btn-outline-dark btn-sm"
            onclick="const p=document.getElementById('my-artists-filter-panel');const open=p.style.display==='none';p.style.display=open?'flex':'none';this.textContent=open?'Hide Filter ▲':'Filter ▼';">Filter ▼</button>
        </div>
        <div id="my-artists-filter-panel" class="card" style="display:none; padding:12px 16px; gap:10px; align-items:center; flex-wrap:wrap;">
          <select id="my-prof-filter" class="form-select" style="flex:1; min-width:190px; max-width:240px;">
            ${renderProfessionalTypeOptions(professionalType)}
          </select>
          <select id="my-cat-filter" class="form-select" style="flex:1; min-width:160px; max-width:200px;">
            ${['All', 'Actor', 'Influencer', 'Model', 'Singer', 'Dancer', 'Voice-over Artist', 'Photographer'].map(c =>
              `<option ${category === c ? 'selected' : ''}>${c}</option>`).join('')}
          </select>
          <input id="my-city-filter" class="form-control" style="flex:1; min-width:170px; max-width:220px;" value="${EW.esc(city)}" placeholder="Filter by location...">
          <button type="button" onclick="applyMyArtistsFilter()" class="btn btn-dark btn-sm">Apply Filter</button>
        </div>

        <div style="display:grid; gap:10px;">
          ${(data.artists || []).map(a => `
            <div class="card" style="padding:14px 16px; display:flex; align-items:center; justify-content:space-between; gap:14px; flex-wrap:wrap;">
              <div style="display:flex; align-items:center; gap:12px; min-width:260px; flex:1;">
                <input type="checkbox" class="artist-check" onchange="toggleArtistCheck(${a.id}, this.checked)" ${state.selectedArtistIds.has(a.id) ? 'checked' : ''} style="flex-shrink:0;">
                <img src="${EW.safeImg(a.avatarUrl, a.fullName)}" alt="${EW.esc(a.fullName)}" onclick="viewArtistPortfolio(${a.id})" style="width:56px; height:56px; border-radius:12px; object-fit:cover; object-position:center top; cursor:pointer; flex-shrink:0; border:1px solid var(--border-light);">
                <div style="min-width:0; flex:1;">
                  <div style="display:flex; align-items:center; gap:8px; flex-wrap:wrap;">
                    <strong onclick="viewArtistPortfolio(${a.id})" style="font-size:0.98rem; cursor:pointer; color:#f8fafc;">${EW.esc(a.fullName)}</strong>
                    <span class="badge badge-neutral">${EW.esc(a.category || 'Actor')}</span>
                    ${a.profileVerified ? '<span class="badge badge-approved">✓ Verified</span>' : ''}
                  </div>
                  <div style="font-size:0.8rem; color:var(--text-muted); margin-top:4px; display:flex; gap:10px; flex-wrap:wrap;">
                    <span>📍 ${EW.esc(a.city || '—')}</span>
                    <span>${a.age || '—'} yrs</span>
                    ${a.expertise ? `<span>${EW.esc(a.expertise)}</span>` : ''}
                    ${a.languages ? `<span>${EW.esc(a.languages)}</span>` : ''}
                  </div>
                  ${a.skills ? `<div style="font-size:0.76rem; color:#94a3b8; margin-top:3px;">Skills: ${EW.esc(a.skills)}</div>` : ''}
                </div>
              </div>
              <div style="display:flex; gap:8px; flex-wrap:wrap; align-items:center; justify-content:flex-end;">
                <button type="button" class="btn btn-primary btn-sm" onclick="EW_OPS.openScheduleAuditionModal(${a.id})">+ Send Audition Request</button>
                <button type="button" class="btn btn-outline-dark btn-sm" onclick="viewArtistPortfolio(${a.id})">View Portfolio</button>
              </div>
            </div>`).join('') || '<div class="card" style="padding:28px; text-align:center; color:var(--text-muted);">No saved artists in this folder yet. Save artists from Explore Artist.</div>'}
        </div>
      </div>`;
    } catch (err) {
      showDashError('Unable to Load Saved Artists', err);
    }
  }

  window.selectMyFolder = (fid) => { state.myFolderId = fid; renderMyArtists(); };
  window.applyMyArtistsFilter = () => renderMyArtists(
    document.getElementById('my-cat-filter').value,
    document.getElementById('my-city-filter').value,
    document.getElementById('my-prof-filter')?.value || 'ALL'
  );
  window.promptNewFolder = async () => {
    const name = prompt('Enter new folder name (e.g. Lead Villains):');
    if (!name || !name.trim()) return;
    try {
      await EW.api('/api/dashboard/folders', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ folderName: name.trim() })
      });
      EW.toast('Folder created!');
      renderMyArtists();
    } catch (err) { EW.toast(err.message, 'error'); }
  };
  window.deleteFolder = async (fid) => {
    try {
      await EW.api(`/api/dashboard/folders/${fid}`, { method: 'DELETE' });
      if (state.myFolderId === fid) state.myFolderId = 0;
      EW.toast('Folder removed');
      renderMyArtists();
    } catch (err) { EW.toast(err.message, 'error'); }
  };

  // ================= 7. RECOMMENDED & AI MATCHED ARTISTS =================
  async function renderRecommended() {
    showDashLoading('Finding AI & recommended talent matches...');
    try {
      const qs = new URLSearchParams({ tier: state.recTier, professionalType: state.recProfType });
      if (state.recProjectId) qs.set('projectId', state.recProjectId);
      const data = await EW.api(`/api/dashboard/artists/recommended?${qs}`);
      const r = data.risingStar || {};
    document.getElementById('dash-view').innerHTML = `
      <div class="dash-page-head">
        <div>
          <h2>AI &amp; Recommended Talent Matches</h2>
          <p class="dash-sub">Smart casting recommendations ranked by project criteria, skills, verification &amp; search history.</p>
        </div>
        <div style="display:flex; gap:8px; flex-wrap:wrap; align-items:center;">
          <select class="form-select" style="width:215px;" onchange="setRecProfType(this.value)">
            ${renderProfessionalTypeOptions(state.recProfType)}
          </select>
          <select class="form-select" style="width:200px;" onchange="setRecProject(this.value)">
            <option value="">Match against Latest Project</option>
            ${(data.projects || []).map(p => `<option value="${p.id}" ${String(state.recProjectId || data.activeProjectId || '') === String(p.id) ? 'selected' : ''}>${EW.esc(p.projectTitle)}</option>`).join('')}
          </select>
          <button type="button" onclick="setRecTier('PLATINUM')" class="btn btn-sm ${state.recTier === 'PLATINUM' ? 'btn-dark' : 'btn-outline-dark'}">PLATINUM</button>
          <button type="button" onclick="setRecTier('FEATURED')" class="btn btn-sm ${state.recTier === 'FEATURED' ? 'btn-dark' : 'btn-outline-dark'}">FEATURED</button>
          <button type="button" onclick="setRecTier('AI_MATCH')" class="btn btn-sm ${state.recTier === 'AI_MATCH' ? 'btn-primary' : 'btn-outline-dark'}">✨ AI BEST MATCH${getPlanCaps().canUseAiMatch === false ? ' (Pass 3)' : ''}</button>
        </div>
      </div>

      <div class="split-2">
        ${r.id ? (window.EW_HAS_ACTIVE_PASS() ? `
        <div class="card" style="overflow:hidden;">
          <div style="background:var(--bg-obsidian); color:var(--gold); padding:10px 14px; font-weight:800; font-size:0.8rem; letter-spacing:0.08em;">★ RISING ARTIST</div>
          <img src="${EW.safeImg(r.avatarUrl, r.fullName)}" style="width:100%; aspect-ratio:1/1; object-fit:cover;">
          <div style="padding:16px;">
            <h3 style="color:var(--crimson);">${EW.esc(r.fullName)}</h3>
            <div style="font-size:0.84rem; color:var(--text-muted); margin-bottom:10px;">${EW.esc(r.category)} · ${EW.esc(r.city)}</div>
            <p style="font-size:0.85rem; color:var(--text-body);">${EW.esc(r.bio || '')}</p>
            <button type="button" onclick="viewArtistPortfolio(${r.id})" class="btn btn-primary btn-sm" style="width:100%;">Inspect Portfolio</button>
          </div>
        </div>` : `
        <div class="card ew-pass-blur-card" data-ew-pass-gated="1" style="overflow:hidden;">
          <div class="ew-pass-blur-inner">
            <div style="background:var(--bg-obsidian); color:var(--gold); padding:10px 14px; font-weight:800; font-size:0.8rem; letter-spacing:0.08em;">★ RISING ARTIST</div>
            <img src="${EW.safeImg(r.avatarUrl, r.fullName)}" style="width:100%; aspect-ratio:1/1; object-fit:cover;">
            <div style="padding:16px;"><h3>Locked Talent</h3></div>
          </div>
          <div class="ew-pass-lock-overlay" onclick="openPassRequiredModal('Take a subscription pass to view recommended actors.')">
            <span style="font-size:1.5rem;">🔒</span>
            <strong style="margin-top:6px;">Actor Locked · Take Pass</strong>
            <a href="/passes.html" class="btn btn-primary btn-sm" style="margin-top:8px;" onclick="event.stopPropagation()">Take Pass →</a>
          </div>
        </div>`) : '<div class="card" style="padding:20px;"><p class="text-muted">Recommended talent appears here once professionals register.</p></div>'}

        <div class="artists-grid">
          ${data.artists.length ? data.artists.map(a => renderArtistCard(a)).join('') : '<div class="card" style="padding:20px; grid-column:1 / -1;"><p class="text-muted">No registered professionals available yet.</p></div>'}
        </div>
      </div>`;
    } catch (err) {
      showDashError('Unable to Load Recommended Talent', err);
    }
  }
  window.setRecTier = (t) => { state.recTier = t; renderRecommended(); };
  window.setRecProject = (pid) => { state.recProjectId = pid; renderRecommended(); };
  window.setRecProfType = (pt) => { state.recProfType = pt; renderRecommended(); };

  // ================= 8B. ACTIVE PLAN & ENTITLEMENTS =================
  let activePlanDuration = 3;

  function computeDashPassPrice(pass, months) {
    const baseInr = Number(pass?.basePriceInr || 0);
    const defMonths = Math.max(1, Number(pass?.defaultMonths || 1));
    if (months === defMonths) return baseInr;
    const monthly = baseInr / defMonths;
    const factor = months === 6 ? 0.90 : (months === 12 ? 0.80 : 1.0);
    return Math.round(monthly * months * factor);
  }

  async function renderActivePlanSection() {
    showDashLoading('Loading active plan & entitlements...');
    const [ov, passRes] = await Promise.all([
      refreshOverview(),
      EW.api('/api/subscription/passes', { cache: 'no-store' }).catch(() => ({ passes: [] }))
    ]);
    const c = ov.company || {};
    const caps = c.planCapabilities || {};
    const isTeamMember = Boolean(ov.teamMember);
    const hasPass = Boolean(c.subscriptionActive && c.hasActivePass !== false);
    const tierNum = hasPass ? Number(caps.tierLevel ?? 0) : 0;
    const contactLeft = Number(c.contactViewsRemaining ?? Math.max(0, (c.contactViewsTotal || 0) - (c.contactViewsUsed || 0)));
    const portUnlimited = hasPass && Number(c.portfolioViewsTotal ?? 0) < 0;
    const portLeftLabel = !hasPass
      ? '0 / 0 (Locked)'
      : (portUnlimited ? 'Unlimited' : `${Math.max(0, (c.portfolioViewsTotal || 0) - (c.portfolioViewsUsed || 0))} / ${c.portfolioViewsTotal || 0}`);
    const audLeft = Number(caps.auditionInvitesRemaining ?? Math.max(0, (c.auditionInvitesTotal || 0) - (c.auditionInvitesUsed || 0)));
    const passesList = Array.isArray(passRes?.passes) ? passRes.passes : [];

    const featureRows = [
      ['Artist Contact Unlocks', !!caps.canUnlockContacts, hasPass ? `${contactLeft} remaining of ${c.contactViewsTotal || 0}` : 'Locked · Take a pass'],
      ['Portfolio Views', !!caps.canViewPortfolios, hasPass ? (portUnlimited ? 'Unlimited views' : portLeftLabel) : 'Locked · Take a pass'],
      ['Audition Invites', !!caps.canInviteAudition, hasPass ? (c.auditionInvitesTotal > 0 ? `${audLeft} remaining of ${c.auditionInvitesTotal}` : 'Unlimited / Active') : 'Locked · Take a pass'],
      ['Project Promotion & Spotlight', !!caps.canPromoteProject, hasPass ? `${c.projectPromotionsRemaining ?? 0} remaining${tierNum < 2 ? ' (Pass 2+)' : ''}` : 'Requires Pass 2+'],
      ['Excel Candidate Export', !!caps.canExportExcel, caps.canExportExcel ? 'Unlocked' : 'Requires Pass 2+'],
      ['Recommended Platinum Talent', !!caps.canUseRecommended, caps.canUseRecommended ? 'Unlocked' : 'Requires Pass 2+'],
      ['AI Talent Match Scoring', !!caps.canUseAiMatch, caps.canUseAiMatch ? 'Full AI Match' : 'Requires Pass 3'],
      ['Priority Callback Desk', !!caps.priorityCallback, caps.priorityCallback ? 'Priority Support Active' : 'Requires Pass 3']
    ];

    const renderPassesCards = () => passesList.length ? passesList.map(item => {
      const base = computeDashPassPrice(item, activePlanDuration);
      const gst = base <= 0 ? 0 : Number((base * 0.18).toFixed(2));
      const total = Number((base + gst).toFixed(2));
      const isCurrent = hasPass && c.activePassCode === item.passCode;
      const feats = Array.isArray(item.features) ? item.features : [];
      return `
        <div class="card" style="padding:18px; display:flex; flex-direction:column; justify-content:space-between; border:${item.badgeText ? '2px solid var(--crimson)' : '1px solid var(--border-light)'};">
          <div>
            <div style="display:flex; justify-content:space-between; align-items:center; gap:8px; margin-bottom:6px; flex-wrap:wrap;">
              <strong style="font-size:1.05rem;">${EW.esc(item.passName)}</strong>
              ${isCurrent ? '<span class="badge badge-approved">Current Pass</span>' : (item.badgeText ? `<span class="badge badge-showcase">${EW.esc(item.badgeText)}</span>` : '')}
            </div>
            <p style="font-size:0.8rem; color:var(--text-muted); margin:0 0 10px;">${EW.esc(item.subtitle || '')}</p>
            <div style="margin-bottom:10px;">
              <span style="font-size:1.5rem; font-weight:900; color:var(--crimson);">${EW.formatInr(base)}</span>
              <span style="font-size:0.78rem; color:var(--text-muted);"> / ${activePlanDuration} mo ${base > 0 ? `(+ ₹${gst.toLocaleString('en-IN')} GST)` : '(Free)'}</span>
            </div>
            <div style="font-size:0.78rem; display:grid; gap:4px; margin-bottom:10px; padding:8px 10px; background:var(--bg-ivory); border-radius:10px;">
              <div><strong>Contact Views:</strong> ${EW.esc(item.contactViewsLabel || item.contactViewsLimit)}</div>
              <div><strong>Portfolio Views:</strong> ${EW.esc(item.portfolioViewsLabel || item.portfolioViewsLimit)}</div>
              <div><strong>Audition Invites:</strong> ${EW.esc(item.inviteAuditionLimit)}</div>
              <div><strong>Project Promotions:</strong> ${EW.esc(item.projectPromotionLabel || item.projectPromotionQuota)}</div>
            </div>
            ${feats.length ? `<ul style="margin:0 0 12px; padding-left:18px; font-size:0.78rem; color:var(--text-muted);">${feats.map(f => `<li>${EW.esc(f)}</li>`).join('')}</ul>` : ''}
          </div>
          ${isTeamMember
            ? `<button type="button" class="btn btn-outline-dark btn-sm" disabled title="Only the company owner can purchase passes">Owner Only</button>`
            : `<button type="button" class="btn ${item.badgeText ? 'btn-primary' : 'btn-outline-dark'} btn-sm ew-dash-buy-pass-btn" data-code="${EW.esc(item.passCode)}" data-name="${EW.esc(item.passName)}" data-total="${total}">
                ${total <= 0 ? 'Activate Free Pass →' : (isCurrent ? `Renew (${EW.formatInr(total)} incl. GST) →` : `Pay ${EW.formatInr(total)} & Unlock →`)}
              </button>`}
        </div>`;
    }).join('') : '<div class="card" style="padding:18px; grid-column:1/-1;"><p style="margin:0; color:var(--text-muted);">Open <a href="/passes.html">Subscription Passes</a> to view and purchase passes.</p></div>';

    document.getElementById('dash-view').innerHTML = `
      <div class="dash-page-head">
        <div>
          <h2>Subscription Pass &amp; Quotas</h2>
          <p class="dash-sub">Track your active subscription pass, monthly quota balances, and unlocked studio capabilities.</p>
        </div>
        <div style="display:flex; gap:8px; flex-wrap:wrap; align-items:center;">
          <div style="display:inline-flex; gap:4px; padding:3px; border:1px solid #E5E7EB; border-radius:10px; background:#F9FAFB;">
            <button type="button" class="btn btn-primary btn-sm" style="padding:5px 12px; font-size:0.78rem;" onclick="switchSection('active-plan')">Active Plan &amp; Quotas</button>
            <a href="/passes.html" class="btn btn-outline-dark btn-sm" style="padding:5px 12px; font-size:0.78rem; border-color:transparent !important; text-decoration:none;">Upgrade / Passes</a>
          </div>
          <button type="button" onclick="switchSection('transactions')" class="btn btn-outline-dark btn-sm">Transaction History</button>
        </div>
      </div>

      <div class="card" style="padding:14px 18px; margin-bottom:18px; border-left:4px solid ${hasPass ? 'var(--crimson)' : '#d97706'};">
        <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px; margin-bottom:10px;">
          <div style="display:flex; align-items:center; gap:8px; flex-wrap:wrap;">
            <strong style="font-size:0.95rem;">${hasPass ? `Active Plan Entitlements: ${EW.esc(c.activePassName || 'Subscription Pass')}` : 'No Active Subscription Pass (Preview Mode)'}</strong>
            <span class="badge ${hasPass ? 'badge-approved' : 'badge-rejected'}">${hasPass ? `Tier ${tierNum} Active` : 'Inactive · Tier 0'}</span>
            ${hasPass
              ? `<span class="badge badge-paid">Expires ${EW.esc(c.subscriptionExpiry || '—')}</span>`
              : `<span class="badge badge-pending">Choose a pass below to unlock</span>`}
            ${caps.priorityCallback ? '<span class="badge badge-showcase">✓ Priority Callback Desk</span>' : ''}
          </div>
          <span style="font-size:0.78rem; color:var(--text-muted);">Dashboard features &amp; monthly quotas scale automatically with your active pass</span>
        </div>
        <div style="display:grid; grid-template-columns:repeat(5, minmax(0, 1fr)); gap:10px;">
          <div style="padding:9px 11px; border-radius:10px; background:var(--bg-ivory); border:1px solid var(--border-light);">
            <div style="font-size:0.72rem; color:var(--text-muted); font-weight:700;">CONTACT VIEWS</div>
            <div class="mono" style="font-size:1rem; font-weight:800; color:var(--crimson);">${hasPass ? `${contactLeft} / ${c.contactViewsTotal || 0}` : '0 / 0 (Locked)'}</div>
          </div>
          <div style="padding:9px 11px; border-radius:10px; background:var(--bg-ivory); border:1px solid var(--border-light);">
            <div style="font-size:0.72rem; color:var(--text-muted); font-weight:700;">PORTFOLIO VIEWS</div>
            <div class="mono" style="font-size:1rem; font-weight:800;">${EW.esc(portLeftLabel)}</div>
          </div>
          <div style="padding:9px 11px; border-radius:10px; background:var(--bg-ivory); border:1px solid var(--border-light);">
            <div style="font-size:0.72rem; color:var(--text-muted); font-weight:700;">AUDITION INVITES</div>
            <div class="mono" style="font-size:1rem; font-weight:800;">${hasPass ? (c.auditionInvitesTotal > 0 ? audLeft + ' / ' + c.auditionInvitesTotal : 'Active') : 'Locked'}</div>
          </div>
          <div style="padding:9px 11px; border-radius:10px; background:var(--bg-ivory); border:1px solid var(--border-light);">
            <div style="font-size:0.72rem; color:var(--text-muted); font-weight:700;">PROJECT PROMOTIONS</div>
            <div class="mono" style="font-size:1rem; font-weight:800; color:${caps.canPromoteProject ? '#0D7F44' : 'var(--text-muted)'};">${hasPass ? `${c.projectPromotionsRemaining ?? 0} left ${tierNum < 2 ? '· 🔒 Pass 2+' : ''}` : '🔒 Pass 2+'}</div>
          </div>
          <div style="padding:9px 11px; border-radius:10px; background:var(--bg-ivory); border:1px solid var(--border-light);">
            <div style="font-size:0.72rem; color:var(--text-muted); font-weight:700;">AI MATCH &amp; EXCEL</div>
            <div style="font-size:0.84rem; font-weight:800; color:${caps.canUseAiMatch ? '#0D7F44' : '#B45309'};">
              ${caps.canUseAiMatch ? '✓ Full AI + Excel' : (caps.canUseRecommended ? '✓ Excel · AI Pass 3' : '🔒 Locked')}
            </div>
          </div>
        </div>
      </div>

      <div style="display:grid; grid-template-columns:1fr 1.6fr; gap:18px; align-items:start; margin-bottom:20px;">
        <div class="card" style="padding:20px;">
          <h3 style="margin-bottom:12px;">Pass Summary</h3>
          <div style="display:flex; flex-direction:column; gap:10px; font-size:0.88rem;">
            <div style="display:flex; justify-content:space-between; padding-bottom:8px; border-bottom:1px solid var(--border-light);">
              <span style="color:var(--text-muted);">Active Pass</span>
              <strong>${EW.esc(hasPass ? (c.activePassName || 'Subscription Pass') : 'None (Preview Mode)')}</strong>
            </div>
            <div style="display:flex; justify-content:space-between; padding-bottom:8px; border-bottom:1px solid var(--border-light);">
              <span style="color:var(--text-muted);">Plan Code</span>
              <span class="mono">${EW.esc(hasPass ? (c.activePassCode || 'ACTIVE') : 'NONE')}</span>
            </div>
            <div style="display:flex; justify-content:space-between; padding-bottom:8px; border-bottom:1px solid var(--border-light);">
              <span style="color:var(--text-muted);">Status</span>
              <span class="badge ${hasPass ? 'badge-approved' : 'badge-rejected'}">${hasPass ? 'Active' : 'Inactive'}</span>
            </div>
            <div style="display:flex; justify-content:space-between; padding-bottom:8px; border-bottom:1px solid var(--border-light);">
              <span style="color:var(--text-muted);">Tier Level</span>
              <strong>${hasPass ? `Tier ${tierNum}` : 'Tier 0 (Preview)'}</strong>
            </div>
            <div style="display:flex; justify-content:space-between;">
              <span style="color:var(--text-muted);">Valid Until</span>
              <strong class="mono">${EW.esc(hasPass ? (c.subscriptionExpiry || '—') : '—')}</strong>
            </div>
          </div>
          <div style="margin-top:16px; display:flex; gap:8px; flex-wrap:wrap;">
            <a href="/passes.html" class="btn btn-primary btn-sm" style="flex:1; text-align:center;">Manage / Upgrade Pass →</a>
          </div>
        </div>

        <div class="card" style="padding:20px;">
          <h3 style="margin-bottom:12px;">Unlocked Features &amp; Capabilities</h3>
          <div style="display:grid; grid-template-columns:repeat(2, minmax(0, 1fr)); gap:10px;">
            ${featureRows.map(([label, enabled, detail]) => `
              <div style="padding:11px 13px; border-radius:12px; background:var(--bg-ivory); border:1px solid var(--border-light); display:flex; justify-content:space-between; align-items:center; gap:10px;">
                <div>
                  <div style="font-weight:700; font-size:0.86rem;">${EW.esc(label)}</div>
                  <div style="font-size:0.75rem; color:var(--text-muted); margin-top:2px;">${EW.esc(detail)}</div>
                </div>
                <span class="badge ${enabled ? 'badge-approved' : 'badge-pending'}" style="flex-shrink:0;">${enabled ? '✓ Active' : '🔒 Locked'}</span>
              </div>`).join('')}
          </div>
        </div>
      </div>

      <div class="card" style="padding:20px;">
        <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:12px; margin-bottom:14px;">
          <div>
            <h3 style="margin:0 0 4px;">Available Subscription Passes</h3>
            <p class="dash-sub" style="margin:0;">Select billing duration and activate or upgrade your pass directly.</p>
          </div>
          <div style="display:flex; gap:6px; flex-wrap:wrap;">
            ${[1, 3, 6, 12].map(m => `
              <button type="button" class="btn btn-sm ${activePlanDuration === m ? 'btn-primary' : 'btn-outline-dark'} ew-dash-dur-btn" data-months="${m}">
                ${m === 1 ? '1 Month' : (m === 3 ? '3 Months' : (m === 6 ? '6 Months (10% Off)' : '12 Months (20% Off)'))}
              </button>`).join('')}
          </div>
        </div>
        <div id="ew-dash-passes-grid" style="display:grid; grid-template-columns:repeat(auto-fit, minmax(240px, 1fr)); gap:14px;">
          ${renderPassesCards()}
        </div>
      </div>`;

    document.querySelectorAll('.ew-dash-dur-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        activePlanDuration = Number(btn.dataset.months || 3);
        document.querySelectorAll('.ew-dash-dur-btn').forEach(b => {
          const isAct = Number(b.dataset.months) === activePlanDuration;
          b.classList.toggle('btn-primary', isAct);
          b.classList.toggle('btn-outline-dark', !isAct);
        });
        const grid = document.getElementById('ew-dash-passes-grid');
        if (grid) {
          grid.innerHTML = renderPassesCards();
          bindDashPassButtons();
        }
      });
    });

    function bindDashPassButtons() {
      document.querySelectorAll('.ew-dash-buy-pass-btn').forEach(btn => {
        btn.addEventListener('click', async () => {
          const passCode = btn.dataset.code;
          const passName = btn.dataset.name || passCode;
          const total = Number(btn.dataset.total || 0);
          try {
            if (total <= 0) {
              btn.disabled = true;
              btn.textContent = 'Activating...';
              await EW.api('/api/subscription/checkout', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ passCode, durationMonths: activePlanDuration })
              });
              EW.toast(`${passName} activated!`);
            } else {
              if (!window.EWRazorpay) throw new Error('Razorpay checkout script missing on this page.');
              await window.EWRazorpay.checkout({
                amount: total,
                currency: 'INR',
                receipt: `pass_${passCode}_${activePlanDuration}m`,
                description: `${passName} (${activePlanDuration} mo incl. GST)`,
                portalRole: 'CASTING',
                buttonEl: btn,
                loadingText: 'Opening Razorpay...',
                metadata: {
                  moduleType: 'CASTING_PASS',
                  passCode,
                  durationMonths: activePlanDuration
                },
                prefill: {
                  name: c.companyName || c.representativeName || '',
                  email: c.companyEmail || '',
                  contact: c.contactNumber || ''
                }
              });
              EW.toast(`${passName} activated via Razorpay!`);
            }
            window.dispatchEvent(new CustomEvent('ew:subscription-changed', { detail: { passCode } }));
            await renderActivePlanSection();
          } catch (err) {
            btn.disabled = false;
            if (!err || !err.cancelled) {
              EW.toast((err && err.message) || 'Unable to activate pass.', 'error');
            }
          }
        });
      });
    }
    bindDashPassButtons();
  }

  // ================= 9. TRANSACTION HISTORY =================
  async function renderTransactions() {
    showDashLoading('Loading transaction & activity history...');
    try {
      const qs = new URLSearchParams({
        viewType: state.txViewType || 'ALL',
        tier: state.txTier || 'ALL',
        sort: state.txSort || 'RECENT',
        professionalType: state.txProfType || 'ALL'
      });
      const [data, rzpRows] = await Promise.all([
        EW.api(`/api/dashboard/transactions?${qs}`),
        EW.api('/api/payments/my').catch(() => [])
      ]);
      const c = data.company || {};
      const total = Math.max(1, Number(c.contactViewsTotal || 0));
      const rem = Number(c.contactViewsRemaining ?? 0);
      const pct = Math.min(100, Math.round((rem / total) * 100));
      const portTotal = Number(c.portfolioViewsTotal ?? -1);
      const portUsed = Number(c.portfolioViewsUsed ?? 0);
      const portQuotaLabel = c.portfolioViewsUnlimited || portTotal < 0
        ? `${portUsed} used (Unlimited)`
        : `${Math.max(0, portTotal - portUsed)} / ${portTotal} remaining`;

      const purchases = data.purchaseHistory || [];
      const allRzp = rzpRows || [];
      const rzpFiltered = state.txPayStatus === 'ALL'
        ? allRzp
        : allRzp.filter(r => String(r.status || '').toUpperCase() === state.txPayStatus);
      const totalVerifiedSpend = allRzp
        .filter(r => String(r.status || '').toUpperCase() === 'PAID')
        .reduce((s, r) => s + Number(r.amountInr || 0), 0)
        + purchases.reduce((s, p) => s + Number(p.totalPaidInr || 0), 0);

      const viewedItems = data.viewedItems || [];
      const vc = data.viewCounts || { total: viewedItems.length, contactViews: 0, portfolioViews: 0 };
      const searches = data.searchHistory || [];
      const expenses = data.expensePayments || [];

      const fmtDate = (iso) => {
        if (!iso) return '—';
        return String(iso).replace('T', ' ').slice(0, 16);
      };

      document.getElementById('dash-view').innerHTML = `
        <div class="dash-page-head">
          <div>
            <h2>Transaction &amp; Activity History</h2>
            <p class="dash-sub">Review Razorpay gateway payments, subscription pass invoices, artist contact unlocks, portfolio views, and studio expenses.</p>
          </div>
          <button type="button" onclick="switchSection('active-plan')" class="btn btn-outline-dark btn-sm">← Back to Subscription Pass &amp; Quotas</button>
          <a href="/passes.html" class="btn btn-primary btn-sm">Upgrade / Renew Pass →</a>
        </div>

        <div class="kpi-grid" style="display:grid; grid-template-columns:repeat(4, minmax(0, 1fr)); gap:12px; margin-bottom:18px;">
          <div class="kpi-card">
            <div class="kpi-label">Active Pass</div>
            <div class="kpi-val" style="font-size:1.05rem;">${EW.esc(c.activePassName || 'No Active Pass')}</div>
            <div style="font-size:0.76rem; color:var(--text-muted); margin-top:4px;">${c.subscriptionExpiry ? 'Valid until ' + EW.esc(c.subscriptionExpiry) : 'Inactive'}</div>
          </div>
          <div class="kpi-card">
            <div class="kpi-label">Contact Views Left</div>
            <div class="kpi-val mono">${rem} / ${c.contactViewsTotal || 0}</div>
            <div class="quota-track" style="height:7px; margin:6px 0 0;"><div class="quota-fill" style="width:${pct}%;"></div></div>
          </div>
          <div class="kpi-card">
            <div class="kpi-label">Portfolio Views</div>
            <div class="kpi-val" style="font-size:1.05rem;">${EW.esc(portQuotaLabel)}</div>
            <div style="font-size:0.76rem; color:var(--text-muted); margin-top:4px;">Logged: ${vc.portfolioViews || 0} views · ${vc.contactViews || 0} unlocks</div>
          </div>
          <div class="kpi-card">
            <div class="kpi-label">Total Studio Spend</div>
            <div class="kpi-val mono" style="color:var(--crimson);">${EW.formatInr(totalVerifiedSpend)}</div>
            <div style="font-size:0.76rem; color:var(--text-muted); margin-top:4px;">${allRzp.filter(r => r.status === 'PAID').length} Razorpay + ${purchases.length} pass txns</div>
          </div>
        </div>

        <div style="display:flex; gap:8px; flex-wrap:wrap; margin-bottom:16px;">
          <button type="button" class="btn btn-sm ${state.txTab === 'PAYMENTS' ? 'btn-dark' : 'btn-outline-dark'}" onclick="setTxTab('PAYMENTS')">1. Payments &amp; Invoices (${allRzp.length + purchases.length})</button>
          <button type="button" class="btn btn-sm ${state.txTab === 'VIEWS' ? 'btn-dark' : 'btn-outline-dark'}" onclick="setTxTab('VIEWS')">2. Portfolio &amp; Contact History (${vc.total ?? viewedItems.length})</button>
          <button type="button" class="btn btn-sm ${state.txTab === 'ACTIVITY' ? 'btn-dark' : 'btn-outline-dark'}" onclick="setTxTab('ACTIVITY')">3. Expenses &amp; Search History (${expenses.length + searches.length})</button>
        </div>

        ${state.txTab === 'PAYMENTS' ? `
          <div class="card" style="padding:20px; margin-bottom:18px; overflow-x:auto;">
            <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px; margin-bottom:12px;">
              <div>
                <h3 style="margin:0;">Razorpay Verified Transactions (${rzpFiltered.length})</h3>
                <div style="font-size:0.8rem; color:var(--text-muted);">Subscription passes, movie promo escrows &amp; boosts, spotlight promotions, and studio settlements.</div>
              </div>
              <div style="display:flex; gap:8px; align-items:center; flex-wrap:wrap;">
                <span class="badge badge-approved">HMAC-SHA256 Verified</span>
                <select class="form-select" style="width:165px;" onchange="setTxPayStatus(this.value)">
                  <option value="ALL" ${state.txPayStatus === 'ALL' ? 'selected' : ''}>All Statuses</option>
                  <option value="PAID" ${state.txPayStatus === 'PAID' ? 'selected' : ''}>Paid Only</option>
                  <option value="CREATED" ${state.txPayStatus === 'CREATED' ? 'selected' : ''}>Pending / Created</option>
                  <option value="FAILED" ${state.txPayStatus === 'FAILED' ? 'selected' : ''}>Failed</option>
                  <option value="SIGNATURE_MISMATCH" ${state.txPayStatus === 'SIGNATURE_MISMATCH' ? 'selected' : ''}>Signature Mismatch</option>
                </select>
              </div>
            </div>
            <table class="ew-table">
              <thead>
                <tr><th>Ref</th><th>Date</th><th>Module</th><th>Order ID</th><th>Payment ID</th><th>Amount</th><th>Status</th></tr>
              </thead>
              <tbody>
                ${rzpFiltered.length ? rzpFiltered.map(r => `
                  <tr>
                    <td class="mono"><strong>${EW.esc(r.internalTxnRef)}</strong></td>
                    <td class="mono" style="font-size:0.78rem;">${EW.esc(fmtDate(r.verifiedAt || r.createdAt))}</td>
                    <td><span class="badge badge-neutral">${EW.esc(String(r.moduleType || '').replace(/_/g, ' '))}</span></td>
                    <td class="mono" style="font-size:0.78rem;">${EW.esc(r.razorpayOrderId || '—')}</td>
                    <td class="mono" style="font-size:0.78rem;">${EW.esc(r.razorpayPaymentId || '—')}</td>
                    <td><strong>${EW.formatInr(r.amountInr)}</strong></td>
                    <td>
                      <span class="badge ${r.status === 'PAID' ? 'badge-approved' : (r.status === 'CREATED' ? 'badge-pending' : 'badge-rejected')}">${EW.esc(r.status)}</span>
                      ${r.failureReason ? `<div style="font-size:0.72rem; color:#991b1b; margin-top:2px;">${EW.esc(r.failureReason)}</div>` : ''}
                    </td>
                  </tr>`).join('') : '<tr><td colspan="7" style="padding:18px; text-align:center; color:var(--text-muted);">No Razorpay transactions matched this filter.</td></tr>'}
              </tbody>
            </table>
          </div>

          <div class="card" style="padding:20px; overflow-x:auto;">
            <h3 style="margin-bottom:12px;">Pass Purchase History &amp; Invoices (${purchases.length})</h3>
            <table class="ew-table">
              <thead>
                <tr><th>Transaction Ref</th><th>Pass Name</th><th>Duration</th><th>Total Paid</th><th>Method</th><th>Validity</th><th>Status</th></tr>
              </thead>
              <tbody>
                ${purchases.length ? purchases.map(p => `
                  <tr>
                    <td class="mono">${EW.esc(p.transactionRef)}</td>
                    <td><strong>${EW.esc(p.passName)}</strong></td>
                    <td>${p.durationMonths} mo</td>
                    <td><strong>${EW.formatInr(p.totalPaidInr)}</strong></td>
                    <td>${EW.esc(p.paymentMethod)}</td>
                    <td class="mono" style="font-size:0.8rem;">${EW.esc(p.validFrom)} → ${EW.esc(p.validUntil)}</td>
                    <td><span class="badge badge-paid">${EW.esc(p.paymentStatus)}</span></td>
                  </tr>`).join('') : '<tr><td colspan="7" style="padding:18px; text-align:center; color:var(--text-muted);">No subscription pass purchase invoices recorded yet.</td></tr>'}
              </tbody>
            </table>
          </div>
        ` : ''}

        ${state.txTab === 'VIEWS' ? `
          <div class="card" style="padding:18px; margin-bottom:18px;">
            <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px; margin-bottom:14px;">
              <div style="display:flex; gap:6px; flex-wrap:wrap;">
                <button type="button" class="btn btn-sm ${state.txViewType === 'ALL' ? 'btn-primary' : 'btn-outline-dark'}" onclick="setTxViewType('ALL')">All Views (${vc.total ?? 0})</button>
                <button type="button" class="btn btn-sm ${state.txViewType === 'CONTACT_VIEW' ? 'btn-primary' : 'btn-outline-dark'}" onclick="setTxViewType('CONTACT_VIEW')">Contact Unlocks (${vc.contactViews ?? 0})</button>
                <button type="button" class="btn btn-sm ${state.txViewType === 'PORTFOLIO_VIEW' ? 'btn-primary' : 'btn-outline-dark'}" onclick="setTxViewType('PORTFOLIO_VIEW')">Portfolio Views (${vc.portfolioViews ?? 0})</button>
              </div>
              <div style="display:flex; gap:8px; flex-wrap:wrap; align-items:center;">
                <select class="form-select" style="width:130px;" onchange="setTxTier(this.value)">
                  <option value="ALL" ${state.txTier === 'ALL' ? 'selected' : ''}>All Tiers</option>
                  <option value="PAID" ${state.txTier === 'PAID' ? 'selected' : ''}>Paid Quota</option>
                  <option value="FREE" ${state.txTier === 'FREE' ? 'selected' : ''}>Free</option>
                </select>
                <select class="form-select" style="width:215px;" onchange="setTxProfType(this.value)">
                  ${renderProfessionalTypeOptions(state.txProfType)}
                </select>
                <select class="form-select" style="width:175px;" onchange="setTxSort(this.value)">
                  <option value="RECENT" ${state.txSort === 'RECENT' ? 'selected' : ''}>Sort: Recently viewed</option>
                  <option value="OLDEST" ${state.txSort === 'OLDEST' ? 'selected' : ''}>Sort: Oldest first</option>
                </select>
              </div>
            </div>

            ${viewedItems.length ? `
              <div style="overflow-x:auto;">
                <table class="ew-table">
                  <thead><tr><th>Viewed At</th><th>Action</th><th>Tier</th><th>Professional</th><th>Type</th><th>City</th><th>Quick Actions</th></tr></thead>
                  <tbody>
                    ${viewedItems.map(item => {
                      const a = item.artist || {};
                      const isUnlock = item.viewType === 'CONTACT_VIEW';
                      return `
                        <tr>
                          <td class="mono" style="font-size:0.78rem;">${EW.esc(fmtDate(item.viewedAt))}</td>
                          <td><span class="badge ${isUnlock ? 'badge-approved' : 'badge-neutral'}">${isUnlock ? 'Contact Unlocked' : 'Portfolio Viewed'}</span></td>
                          <td><span class="badge badge-neutral">${EW.esc(item.tierType || 'PAID')}</span></td>
                          <td><strong style="cursor:pointer; color:var(--crimson-dark);" onclick="viewArtistPortfolio(${a.id})">${EW.esc(a.fullName || 'Professional')}</strong></td>
                          <td>${a.professionalType === 'INFLUENCER' ? 'Influencer' : 'Actor'} · ${EW.esc(a.category || '')}</td>
                          <td>${EW.esc(a.city || '—')}</td>
                          <td style="display:flex; gap:6px; flex-wrap:wrap;">
                            <button type="button" class="btn btn-outline-dark btn-sm" onclick="viewArtistPortfolio(${a.id})">Portfolio</button>
                            <button type="button" class="btn btn-outline-dark btn-sm" onclick="unlockArtistContact(${a.id})">${a.contactUnlocked ? '✓ Contact' : 'Unlock'}</button>
                          </td>
                        </tr>`;
                    }).join('')}
                  </tbody>
                </table>
              </div>` : '<div style="padding:22px; text-align:center; color:var(--text-muted);">No portfolio views or contact unlocks matched this filter yet.</div>'}
          </div>

          ${viewedItems.length ? `
            <div class="artists-grid">
              ${viewedItems.map(item => renderArtistCard(item.artist)).join('')}
            </div>` : ''}
        ` : ''}

        ${state.txTab === 'ACTIVITY' ? `
          <div style="display:grid; gap:18px;">
            <div class="card" style="padding:20px; overflow-x:auto;">
              <h3 style="margin-bottom:12px;">Production Expenses &amp; Artist Payout History (${expenses.length})</h3>
              <table class="ew-table">
                <thead><tr><th>Date</th><th>Title</th><th>Category</th><th>Amount</th><th>Method</th><th>Status</th></tr></thead>
                <tbody>
                  ${expenses.length ? expenses.map(ex => `
                    <tr>
                      <td class="mono" style="font-size:0.8rem;">${EW.esc(ex.expenseDate || '—')}</td>
                      <td><strong>${EW.esc(ex.title)}</strong></td>
                      <td>${EW.esc(ex.category || 'Production')}</td>
                      <td><strong>${EW.formatInr(ex.amountInr)}</strong></td>
                      <td>${EW.esc(ex.paymentMethod || '—')}</td>
                      <td><span class="badge ${EW_OPS.opBadge(ex.paymentStatus)}">${EW.esc(ex.paymentStatus)}</span></td>
                    </tr>`).join('') : '<tr><td colspan="6" style="padding:18px; text-align:center; color:var(--text-muted);">No production expenses or artist payouts recorded yet.</td></tr>'}
                </tbody>
              </table>
            </div>

            <div class="card" style="padding:20px; overflow-x:auto;">
              <h3 style="margin-bottom:12px;">Recent Talent Search History (${searches.length})</h3>
              <table class="ew-table">
                <thead><tr><th>Searched At</th><th>Category</th><th>City</th><th>Keyword</th><th>Action</th></tr></thead>
                <tbody>
                  ${searches.length ? searches.map(s => `
                    <tr>
                      <td class="mono" style="font-size:0.78rem;">${EW.esc(fmtDate(s.searchedAt))}</td>
                      <td>${EW.esc(s.category || 'All')}</td>
                      <td>${EW.esc(s.city || 'Any')}</td>
                      <td>${EW.esc(s.keyword || '—')}</td>
                      <td><button type="button" class="btn btn-outline-dark btn-sm" onclick="reRunSearchHistory('${EW.esc(s.category || 'All')}', '${EW.esc(s.city || '')}', '${EW.esc(s.keyword || '')}')">Search Again →</button></td>
                    </tr>`).join('') : '<tr><td colspan="5" style="padding:18px; text-align:center; color:var(--text-muted);">No recent talent searches logged yet.</td></tr>'}
                </tbody>
              </table>
            </div>
          </div>
        ` : ''}
      `;
    } catch (err) {
      showDashError('Unable to Load Transaction History', err);
    }
  }

  window.setTxTab = (t) => { state.txTab = t; renderTransactions(); };
  window.setTxPayStatus = (st) => { state.txPayStatus = st; renderTransactions(); };
  window.setTxViewType = (v) => { state.txViewType = v; renderTransactions(); };
  window.setTxTier = (v) => { state.txTier = v; renderTransactions(); };
  window.setTxSort = (v) => { state.txSort = v; renderTransactions(); };
  window.setTxProfType = (v) => { state.txProfType = v; renderTransactions(); };
  window.reRunSearchHistory = (category, city, keyword) => {
    state.activeSection = 'search';
    document.querySelectorAll('.side-link').forEach(b => b.classList.toggle('active', b.dataset.sec === 'search'));
    renderSearchArtists({
      sortBy: 'Relevant',
      professionalType: 'ALL',
      category: category || 'All',
      gender: 'All',
      agency: 'All',
      ageMin: 0,
      ageMax: 75,
      city: city || '',
      expertise: 'All',
      language: '',
      skills: '',
      keyword: keyword || '',
      videoOnly: false,
      verifiedOnly: false,
      recordHistory: false
    });
  };

  // ================= SHARED ARTIST CARD & MODALS =================
  function renderArtistCard(a, appMeta = null) {
    const checked = state.selectedArtistIds.has(a.id) ? 'checked' : '';
    const skillChips = String(a.skills || '')
      .split(',')
      .map(s => s.trim())
      .filter(Boolean);
    const shownSkills = skillChips.slice(0, 4);
    const extraSkillCount = Math.max(0, skillChips.length - shownSkills.length);

    const innerCard = `
        <div class="artist-cover-strip">
          <label class="artist-check-wrap" title="Select candidate">
            <input type="checkbox" class="artist-check" data-id="${a.id}" ${checked} onchange="onArtistCheck(this)">
          </label>
          <div class="artist-cover-badges">
            <span class="verified-corner" style="background:${a.professionalType === 'INFLUENCER' ? '#7C3AED' : '#1E293B'};">${a.professionalType === 'INFLUENCER' ? 'Influencer' : 'Actor'}</span>
            ${a.hasVideo ? `<button type="button" class="video-pill" onclick="playVideoModal('${EW.esc(a.videoUrl)}', '${EW.esc(a.fullName)} — ${EW.esc(a.videoTitle || 'Audition')}')">▶ Showreel</button>` : ''}
            ${a.matchScore ? `<span class="showcase-ribbon">${a.matchScore}% MATCH</span>` : (a.showcaseBadge ? '<span class="showcase-ribbon">★ SHOWCASE</span>' : '')}
            ${a.profileVerified ? '<span class="verified-corner">✓ Verified</span>' : ''}
          </div>
        </div>

        <div class="artist-identity-row">
          <div class="artist-avatar-frame" onclick="viewArtistPortfolio(${a.id})" title="View full portfolio">
            <img src="${EW.safeImg(a.avatarUrl, a.fullName)}" alt="${EW.esc(a.fullName)}">
          </div>
          <div class="artist-identity-meta">
            <div class="artist-name-link" onclick="viewArtistPortfolio(${a.id})">${EW.esc(a.fullName)}</div>
            <div class="artist-role-sub">${EW.esc(a.secondaryRoles || a.category || 'Performing Artist')}</div>
          </div>
        </div>

        <div class="artist-body">
          <div class="artist-facts-row">
            ${a.city ? `<span class="artist-fact-pill">📍 ${EW.esc(a.city)}</span>` : ''}
            ${a.age ? `<span class="artist-fact-pill">${EW.esc(a.age)} yrs</span>` : ''}
            ${a.expertise ? `<span class="artist-fact-pill">${EW.esc(a.expertise)}</span>` : ''}
          </div>

          ${shownSkills.length ? `
            <div class="artist-skills-row">
              ${shownSkills.map(sk => `<span class="artist-skill-chip">${EW.esc(sk)}</span>`).join('')}
              ${extraSkillCount > 0 ? `<span class="artist-skill-chip">+${extraSkillCount} more</span>` : ''}
            </div>` : ''}

          ${a.matchReasons && a.matchReasons.length ? `<div style="font-size:0.74rem; color:#0D7F44; font-weight:700;">✓ ${EW.esc(a.matchReasons.slice(0, 2).join(' · '))}</div>` : ''}

          ${appMeta ? `
            <div class="artist-app-box">
              <div style="display:flex; gap:6px; flex-wrap:wrap; align-items:center; justify-content:space-between;">
                <div style="display:flex; gap:5px; flex-wrap:wrap; align-items:center;">
                  <span class="badge ${EW_OPS.opBadge(appMeta.applicationStatus)}">${EW.esc(String(appMeta.applicationStatus || '').replace(/_/g, ' '))}</span>
                  ${appMeta.backupCandidate ? '<span class="badge badge-pending">BACKUP</span>' : ''}
                </div>
                ${appMeta.rating ? `<span style="color:#D97706; font-size:0.78rem; font-weight:800;">★ ${appMeta.rating}/5</span>` : ''}
              </div>
              ${appMeta.roleName ? `<div style="font-size:0.76rem; color:var(--crimson-dark); font-weight:700;">Applied Role: ${EW.esc(appMeta.assignedRole || appMeta.roleName)}</div>` : ''}
              ${appMeta.coverMessage ? `<div style="font-size:0.74rem; color:var(--text-body); line-height:1.35;" title="${EW.esc(appMeta.coverMessage)}">"${EW.esc(appMeta.coverMessage.length > 90 ? appMeta.coverMessage.slice(0, 90) + '…' : appMeta.coverMessage)}"</div>` : ''}
              ${appMeta.portfolioUrl ? `<div style="font-size:0.74rem;"><a href="${EW.esc(appMeta.portfolioUrl)}" target="_blank" rel="noopener noreferrer" style="color:var(--crimson); font-weight:700;">External Portfolio ↗</a></div>` : ''}
              ${appMeta.internalComment ? `<div style="font-size:0.74rem; color:var(--text-muted); font-style:italic;">Panel Note: "${EW.esc(appMeta.internalComment)}"</div>` : ''}
            </div>
            <div class="artist-app-actions">
              <button type="button" class="icon-btn" onclick="openAppReviewModal(${appMeta.applicationId})">Review / Rate</button>
              ${['SELECTED', 'OFFER_SENT', 'OFFER_ACCEPTED', 'CONTRACT_SIGNED', 'CONFIRMED'].includes(String(appMeta.applicationStatus || '').toUpperCase())
                ? `<span class="badge badge-approved" style="font-size:0.7rem;">🔒 Locked</span>`
                : `<button type="button" class="icon-btn" onclick="quickAppStatus(${appMeta.applicationId}, 'SHORTLISTED')">Shortlist</button>
                   <button type="button" class="icon-btn" style="color:#0D7F44;" onclick="quickAppStatus(${appMeta.applicationId}, 'SELECTED')">Select</button>`}
              <button type="button" class="icon-btn" onclick="EW_OPS.openSendOfferModal({applicationId:${appMeta.applicationId}, artistName:'${EW.esc(a.fullName)}', assignedRole:'${EW.esc(appMeta.assignedRole || appMeta.roleName || '')}'})">Offer</button>
              <button type="button" class="icon-btn" style="color:#9B1C1C;" onclick="quickAppStatus(${appMeta.applicationId}, 'REJECTED')">Reject</button>
            </div>` : ''}

          <div class="artist-actions">
            <button type="button" class="icon-btn ${a.saved ? 'active' : ''}" onclick="toggleSaveArtist(${a.id}, this)" title="Save to Favorites">♥</button>
            <button type="button" class="icon-btn" onclick="viewArtistPortfolio(${a.id})">View Portfolio</button>
            <button type="button" class="icon-btn ${a.contactUnlocked ? 'active' : ''}" onclick="unlockArtistContact(${a.id})">${a.contactUnlocked ? '✓ Unlocked' : '📞 Contact'}</button>
          </div>
        </div>`;
    if (!window.EW_HAS_ACTIVE_PASS() || a.requiresPass) {
      return `
      <div class="artist-card ew-pass-blur-card" data-ew-pass-gated="1">
        <div class="ew-pass-blur-inner">${innerCard}</div>
        <div class="ew-pass-lock-overlay" onclick="openPassRequiredModal('Take a subscription pass to view actor profiles, watch reels, or send requests.')">
          <span style="font-size:1.5rem;">🔒</span>
          <strong style="margin-top:6px;">Actor Locked · Take Pass</strong>
          <span style="font-size:0.78rem; opacity:0.92; margin:4px 0 10px;">Subscribe to watch actors &amp; send requests</span>
          <a href="/passes.html" class="btn btn-primary btn-sm" onclick="event.stopPropagation()">Take Pass →</a>
        </div>
      </div>`;
    }
    return `
      <div class="artist-card">
        ${innerCard}
      </div>`;
  }

  window.toggleSaveArtist = async (artistId, btn) => {
    if (!guardPassAction('Take a subscription pass to save or shortlist actors.')) return;
    try {
      const res = await EW.api(`/api/dashboard/folders/toggle/${artistId}`, { method: 'POST' });
      btn.classList.toggle('active', res.saved);
      EW.toast(res.saved ? `Saved to ${res.folderName}` : `Removed from ${res.folderName}`);
    } catch (err) { EW.toast(err.message, 'error'); }
  };

  window.viewArtistPortfolio = async (artistId) => {
    if (!guardPassAction('Take a subscription pass to inspect actor portfolios or watch showreels.')) return;
    try {
      const res = await EW.api(`/api/dashboard/artists/${artistId}/view-portfolio`, { method: 'POST' });
      showArtistDetailModal(res.artist);
    } catch (err) {
      if (err.status === 402) window.openPassRequiredModal(err.message);
      else EW.toast(err.message, 'error');
    }
  };

  window.unlockArtistContact = async (artistId) => {
    if (!guardPassAction('Take a subscription pass to unlock actor contacts.')) return;
    try {
      const res = await EW.api(`/api/dashboard/artists/${artistId}/unlock-contact`, { method: 'POST' });
      EW.toast(`Contact unlocked! ${res.company.contactViewsRemaining} views remaining.`);
      showArtistDetailModal(res.artist);
    } catch (err) {
      if (err.status === 402) window.openPassRequiredModal(err.message);
      else EW.toast(err.message, 'error');
    }
  };

  window.verifyArtistProfile = async (artistId, status, notes = null) => {
    if (!guardPassAction('Take a subscription pass before verifying actor profiles.')) return;
    try {
      const noteInput = document.getElementById('artist-verify-notes');
      const finalNotes = notes !== null ? notes : (noteInput ? noteInput.value : '');
      const res = await EW.api(`/api/dashboard/artists/${artistId}/verify`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status, notes: finalNotes })
      });
      EW.toast(res.message);
      await refreshOverview();
      showArtistDetailModal(res.artist);
      if (state.activeSection === 'search') renderSearchArtists();
    } catch (err) { EW.toast(err.message, 'error'); }
  };

  function showArtistDetailModal(a) {
    document.getElementById('am-title').textContent = `${a.fullName} — ${a.category}`;
    document.getElementById('am-body').innerHTML = `
      <div style="display:flex; gap:18px; flex-wrap:wrap; margin-bottom:16px;">
        <img src="${EW.safeImg(a.avatarUrl, a.fullName)}" style="width:140px; height:140px; border-radius:16px; object-fit:cover;">
        <div style="flex:1; min-width:240px;">
          <div style="display:flex; gap:8px; flex-wrap:wrap; margin-bottom:8px;">
            <span class="badge ${EW_OPS.opBadge(a.verificationStatus)}">${a.profileVerified ? '✓ Profile Verified' : 'Verification: ' + EW.esc(a.verificationStatus || 'Pending')}</span>
            ${a.showcaseBadge ? '<span class="badge badge-showcase">SHOWCASE</span>' : ''}
            <span class="badge badge-neutral">${EW.esc(a.expertise)}</span>
            <span class="badge badge-neutral">${EW.esc(a.city)}</span>
          </div>
          <p style="margin:6px 0 8px; font-size:0.9rem;">${EW.esc(a.bio)}</p>
          <div style="font-size:0.84rem; margin-bottom:4px;"><strong>Skills:</strong> ${EW.esc(a.skills || '—')}</div>
          <div style="font-size:0.84rem;"><strong>Languages:</strong> ${EW.esc(a.languages)} · <strong>Agency:</strong> ${EW.esc(a.agencyName)}</div>
          ${a.portfolioUrl ? `<div style="font-size:0.82rem; margin-top:4px;"><a href="${EW.esc(a.portfolioUrl)}" target="_blank" style="color:var(--crimson); font-weight:700;">External Portfolio Reel ↗</a></div>` : ''}
          <div style="margin-top:10px; padding:10px 12px; border-radius:10px; background:var(--bg-ivory); font-size:0.86rem;">
            <div><strong>Email:</strong> <span class="mono">${EW.esc(a.email)}</span></div>
            <div><strong>Phone:</strong> <span class="mono">${EW.esc(a.phone)}</span></div>
            ${a.verificationNotes ? `<div style="font-size:0.78rem; color:var(--text-muted); margin-top:4px;"><strong>Verification Note:</strong> ${EW.esc(a.verificationNotes)}</div>` : ''}
          </div>
          <div style="margin-top:10px;">
            <input id="artist-verify-notes" class="form-control" style="font-size:0.82rem; padding:7px 10px;" value="${EW.esc(a.verificationNotes || 'Identity and portfolio confirmed by Casting Desk')}" placeholder="Verification notes...">
          </div>
          <div style="display:flex; gap:8px; flex-wrap:wrap; margin-top:10px;">
            ${!a.contactUnlocked ? `<button type="button" onclick="unlockArtistContact(${a.id})" class="btn btn-primary btn-sm">Unlock Contact (1 Credit)</button>` : ''}
            <a href="/api/dashboard/artists/${a.id}/portfolio-download" target="_blank" class="btn btn-outline-dark btn-sm">⬇ Download Portfolio (PDF)</a>
            <button type="button" onclick="verifyArtistProfile(${a.id}, 'Verified')" class="btn btn-dark btn-sm">✓ Verify Profile</button>
            <button type="button" onclick="verifyArtistProfile(${a.id}, 'Rejected')" class="btn btn-outline-dark btn-sm">Reject Verification</button>
            <button type="button" onclick="closeArtistModal(); EW_OPS.openScheduleAuditionModal(${a.id})" class="btn btn-outline-dark btn-sm">📅 Schedule Audition</button>
            <button type="button" data-ew-connect-artist="${a.id}" onclick="closeArtistModal(); window.EWWorkflowChat?.mutualConnect({ artistId: ${a.id} }, this)" class="btn btn-outline-dark btn-sm">🤝 Mutual Connect</button>
          </div>
        </div>
      </div>
      <div style="margin:14px 0 16px; padding:12px 14px; border-radius:12px; border:1px solid var(--border-light, #e5e7eb); background:var(--bg-ivory, #faf8f5);">
        <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:8px; margin-bottom:10px;">
          <div>
            <strong style="font-size:0.92rem;">Booking Availability Calendar</strong>
            <div style="font-size:0.8rem; color:var(--text-muted);">${EW.esc(a.availabilityLabel || 'No dates marked in calendar')}</div>
          </div>
          <div style="display:flex; align-items:center; gap:6px;">
            <button type="button" id="am-avail-prev" class="btn btn-outline-dark btn-sm" style="padding:4px 9px;">&larr;</button>
            <strong id="am-avail-month-label" style="font-size:0.84rem; min-width:118px; text-align:center;"></strong>
            <button type="button" id="am-avail-next" class="btn btn-outline-dark btn-sm" style="padding:4px 9px;">&rarr;</button>
          </div>
        </div>
        <div style="display:grid; grid-template-columns:repeat(7,1fr); gap:4px; text-align:center; font-size:0.72rem; font-weight:700; color:var(--text-muted); margin-bottom:4px;">
          <span>Sun</span><span>Mon</span><span>Tue</span><span>Wed</span><span>Thu</span><span>Fri</span><span>Sat</span>
        </div>
        <div id="am-avail-cal-grid" style="display:grid; grid-template-columns:repeat(7,1fr); gap:4px;"></div>
        <div style="display:flex; gap:14px; flex-wrap:wrap; align-items:center; margin-top:10px; font-size:0.76rem; color:var(--text-muted);">
          <span style="display:inline-flex; align-items:center; gap:5px;"><span style="width:10px; height:10px; border-radius:3px; background:#16a34a; display:inline-block;"></span> Available</span>
          <span style="display:inline-flex; align-items:center; gap:5px;"><span style="width:10px; height:10px; border-radius:3px; background:#dc2626; display:inline-block;"></span> Blocked / Booked</span>
          <span id="am-avail-counts" style="margin-left:auto;"></span>
        </div>
      </div>
      ${a.hasVideo && a.videoUrl ? `
        <h4 style="margin-bottom:8px;">Self-Tape Audition: ${EW.esc(a.videoTitle)}</h4>
        <video controls style="width:100%; border-radius:14px; background:#000;" src="${EW.esc(a.videoUrl)}"></video>` : ''}`;

    const calDates = Array.isArray(a.availabilityDates) ? a.availabilityDates : [];
    const byDate = new Map(calDates.map((d) => [d.date, d]));
    let monthOffset = 0;
    const renderArtistModalCalendar = () => {
      const base = new Date();
      base.setDate(1);
      base.setMonth(base.getMonth() + monthOffset);
      const year = base.getFullYear();
      const month = base.getMonth();
      const labelEl = document.getElementById('am-avail-month-label');
      if (labelEl) labelEl.textContent = base.toLocaleString('en-IN', { month: 'long', year: 'numeric' });
      const availCount = calDates.filter((d) => String(d.status || '').toUpperCase() === 'AVAILABLE').length;
      const blockedCount = calDates.filter((d) => String(d.status || '').toUpperCase() !== 'AVAILABLE').length;
      const countsEl = document.getElementById('am-avail-counts');
      if (countsEl) countsEl.textContent = `${availCount} Available • ${blockedCount} Blocked`;

      const grid = document.getElementById('am-avail-cal-grid');
      if (!grid) return;
      grid.innerHTML = '';
      const firstDay = new Date(year, month, 1).getDay();
      const daysInMonth = new Date(year, month + 1, 0).getDate();
      for (let i = 0; i < firstDay; i++) {
        const blank = document.createElement('div');
        grid.appendChild(blank);
      }
      for (let d = 1; d <= daysInMonth; d++) {
        const iso = `${year}-${String(month + 1).padStart(2, '0')}-${String(d).padStart(2, '0')}`;
        const entry = byDate.get(iso);
        const cell = document.createElement('div');
        cell.textContent = String(d);
        let bg = 'rgba(148,163,184,0.12)';
        let color = 'inherit';
        let border = '1px solid transparent';
        if (entry) {
          const isAvail = String(entry.status || '').toUpperCase() === 'AVAILABLE';
          bg = isAvail ? 'rgba(22,163,74,0.16)' : 'rgba(220,38,38,0.16)';
          color = isAvail ? '#15803d' : '#b91c1c';
          border = isAvail ? '1px solid rgba(22,163,74,0.45)' : '1px solid rgba(220,38,38,0.45)';
          cell.title = `${iso}: ${isAvail ? 'Available' : 'Blocked'}${entry.note ? ' — ' + entry.note : ''}`;
        }
        cell.style.cssText = `padding:6px 4px; text-align:center; border-radius:7px; font-size:0.78rem; font-weight:600; background:${bg}; color:${color}; border:${border};`;
        grid.appendChild(cell);
      }
    };
    renderArtistModalCalendar();
    document.getElementById('am-avail-prev')?.addEventListener('click', () => { monthOffset -= 1; renderArtistModalCalendar(); });
    document.getElementById('am-avail-next')?.addEventListener('click', () => { monthOffset += 1; renderArtistModalCalendar(); });

    document.getElementById('artist-modal').classList.add('open');
  }

  // ================= 10. FIND & PITCH INVESTORS + OUTGOING REQUESTS + DEAL ROOM =================
  let preselectedPitchProjectId = null;
  window.openInvestorPitchFromProject = (pid) => {
    preselectedPitchProjectId = pid;
    switchSection('investors');
  };

  async function loadInvestorsList(filters = {}) {
    const qs = new URLSearchParams();
    if (filters.q) qs.set('q', filters.q);
    if (filters.genre) qs.set('genre', filters.genre);
    if (filters.investmentModel) qs.set('investmentModel', filters.investmentModel);
    if (filters.minTicket) qs.set('minTicket', filters.minTicket);
    if (filters.maxTicket) qs.set('maxTicket', filters.maxTicket);
    return EW.api(`/api/dashboard/investments/investors?${qs.toString()}`);
  }

  window.openPitchInvestorModal = async (investorUserId, investorLabel) => {
    if (!guardPassAction('Take a subscription pass before pitching or sending requests to investors.')) return;
    const [allProjects, existingReqs, existingDeals, pitchProfile] = await Promise.all([
      EW.api('/api/dashboard/projects?filter=ALL'),
      EW.api('/api/dashboard/investments/requests').catch(() => []),
      EW.api('/api/dashboard/investments/deals').catch(() => []),
      EW.api('/api/dashboard/investments/pitch-profile').catch(() => ({ adminApprovalStatus: 'PENDING_REVIEW' }))
    ]);
    const isSec42Approved = String(pitchProfile?.adminApprovalStatus || '').toUpperCase() === 'APPROVED';
    if (!isSec42Approved) {
      EW.toast(`Admin approval required for BOTH gates: Your Section 42 Certificates (Step 1) are currently ${String(pitchProfile?.adminApprovalStatus || 'PENDING_REVIEW')}. Wait for Super Admin approval before sending requests to investors.`, 'error');
      return;
    }
    const projects = (allProjects || []).filter(p =>
      String(p.fundraisingApprovalStatus || '').toUpperCase() === 'APPROVED' && p.openForInvestment === true
    );
    if (!projects.length) {
      const pendingNames = (allProjects || [])
        .filter(p => String(p.fundraisingApprovalStatus || '').toUpperCase() === 'PENDING_APPROVAL')
        .map(p => p.projectTitle)
        .filter(Boolean);
      const msg = pendingNames.length
        ? `Project "${pendingNames.join(', ')}" is pending Super Admin approval (Admin -> Fundraising Approvals). Approve it there first so investors can see & receive your pitch.`
        : 'No Admin-approved fundraising projects yet. Submit Step 2 (Fundraising Request) and get Super Admin approval before pitching investors.';
      EW.toast(msg, 'error');
      return;
    }
    const defProj = projects.find(p => Number(p.id) === Number(preselectedPitchProjectId)) || projects[0];
    document.getElementById('am-title').textContent = `Pitch ${investorLabel}`;
    document.getElementById('am-body').innerHTML = `
      <form id="studio-pitch-form" style="display:grid; gap:12px;">
        <div id="sp-duplicate-warn" hidden style="padding:10px 12px; border-radius:10px; background:#fffbeb; border:1px solid #fde68a; color:#92400E; font-size:0.82rem; font-weight:600;"></div>
        <div>
          <label class="form-label">Select Admin-Approved Project *</label>
          <select id="sp-project" class="form-select" required>
            ${projects.map(p => `<option value="${p.id}" ${Number(p.id) === Number(defProj.id) ? 'selected' : ''}>${EW.esc(p.projectTitle)} (${EW.esc(p.projectType)} · Goal: ${EW.formatInr(p.fundingGoal || p.requiredInvestmentAmount || 0)})</option>`).join('')}
          </select>
        </div>
        <div>
          <label class="form-label">Investment Ask Amount (INR) *</label>
          <input id="sp-ask" type="number" min="1" required class="form-control" value="${Number(defProj.fundingGoal || defProj.requiredInvestmentAmount || 500000)}">
        </div>
        <div>
          <label class="form-label">Proposed Equity / Rev-Share Terms *</label>
          <input id="sp-terms" required class="form-control" value="${EW.esc(defProj.expectedReturns || defProj.equityOrRevShareTerms || 'Equity / Revenue Share')}" placeholder="e.g. 12% Equity with streaming recoupment priority">
        </div>
        <div>
          <label class="form-label">Pitch Message *</label>
          <textarea id="sp-msg" rows="4" required class="form-textarea" placeholder="Share script status, cast commitments, distribution plan, and ROI thesis..."></textarea>
        </div>
        <div style="display:flex; justify-content:flex-end; gap:10px;">
          <button type="button" onclick="closeArtistModal()" class="btn btn-outline-dark btn-sm">Cancel</button>
          <button type="submit" class="btn btn-primary">Send Investment Request →</button>
        </div>
      </form>`;
    document.getElementById('artist-modal').classList.add('open');
    const updateDuplicateWarn = (projIdVal) => {
      const box = document.getElementById('sp-duplicate-warn');
      if (!box) return;
      const pid = Number(projIdVal);
      const actDeal = (existingDeals || []).find(d => Number(d.projectId) === pid && Number(d.investorId) === Number(investorUserId));
      const actReq = (existingReqs || []).find(r => Number(r.projectId) === pid && Number(r.investorId) === Number(investorUserId));
      if (actDeal) {
        box.textContent = `Heads up: You already have an Active Deal (${actDeal.dealCode || 'Deal #' + actDeal.dealId} · ${String(actDeal.complianceStatus || actDeal.dealStage || '').replace(/_/g, ' ')}) with ${investorLabel} for this project.`;
        box.hidden = false;
      } else if (actReq) {
        box.textContent = `Heads up: A pitch/request (${actReq.requestCode || 'Request'} · ${actReq.status}) already exists with ${investorLabel} for this project.`;
        box.hidden = false;
      } else {
        box.hidden = true;
      }
    };
    updateDuplicateWarn(defProj.id);
    document.getElementById('sp-project').addEventListener('change', (ev) => {
      const chosen = projects.find(p => Number(p.id) === Number(ev.target.value));
      if (!chosen) return;
      document.getElementById('sp-ask').value = Number(chosen.fundingGoal || chosen.requiredInvestmentAmount || 500000);
      document.getElementById('sp-terms').value = chosen.expectedReturns || chosen.equityOrRevShareTerms || 'Equity / Revenue Share';
      updateDuplicateWarn(chosen.id);
    });
    document.getElementById('studio-pitch-form').addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        await EW.api('/api/dashboard/investments/requests', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            investorUserId,
            projectId: Number(document.getElementById('sp-project').value),
            askAmount: Number(document.getElementById('sp-ask').value),
            proposedTerms: document.getElementById('sp-terms').value,
            pitchMessage: document.getElementById('sp-msg').value
          })
        });
        closeArtistModal();
        EW.toast('Direct investment pitch sent!');
        await renderInvestorsSection();
      } catch (err) { EW.toast(err.message, 'error'); }
    });
  };

  window.openStudioDealRoom = async (dealId, dealLabel) => {
    const [msgs, deals, qas, auditLogs] = await Promise.all([
      EW.api(`/api/dashboard/investments/deals/${dealId}/messages`),
      EW.api('/api/dashboard/investments/deals').catch(() => []),
      EW.api(`/api/dashboard/investments/deals/${dealId}/qa`).catch(() => []),
      EW.api(`/api/dashboard/investments/deals/${dealId}/audit-logs`).catch(() => [])
    ]);
    const deal = (deals || []).find(x => Number(x.dealId) === Number(dealId)) || {};
    const tranches = Array.isArray(deal.tranches) ? deal.tranches : [];
    const payouts = Array.isArray(deal.payouts) ? deal.payouts : [];
    const txs = Array.isArray(deal.transactions) ? deal.transactions : [];
    const rzpPays = Array.isArray(deal.razorpayPayments) ? deal.razorpayPayments : [];
    const tsStatus = String(deal.termSheetStatus || 'NONE').toUpperCase();
    const compSt = String(deal.complianceStatus || 'DEAL_ROOM_UNLOCKED').toUpperCase();
    const curStep = Math.max(1, Math.min(8, Number(deal.stepperStep || 3)));
    const stepLabels = ['1. Pitch Sent', '2. NDA Signed', '3. Deal Room Open', '4. Q&A & Call', '5. Term Sheet', '6. Escrow Transfer', '7. Funds Confirmed', '8. Shares Allotted'];
    const uploadComplianceDoc = async (file, docType) => {
      const fd = new FormData();
      fd.append('file', file);
      fd.append('docType', docType);
      const res = await fetch('/api/dashboard/investments/compliance-upload', { method: 'POST', credentials: 'same-origin', body: fd });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.message || 'Upload failed');
      return data.url;
    };

    document.getElementById('am-title').textContent = `Deal Room — ${dealLabel}`;
    document.getElementById('am-body').innerHTML = `
      <div style="display:grid; gap:14px;">
        <div style="padding:10px; border:1px solid var(--border-light); border-radius:10px; background:#fff;">
          <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:6px; flex-wrap:wrap; gap:6px;">
            <span style="font-size:0.74rem; font-weight:800; color:#475569; text-transform:uppercase;">8-Step Section 42 Deal Compliance Stepper</span>
            <span class="badge ${compSt === 'SHARES_ALLOTTED' ? 'badge-approved' : (compSt === 'WITHDRAWN' || compSt === 'REFUNDED' ? 'badge-rejected' : 'badge-pending')}">${EW.esc(compSt.replace(/_/g, ' '))}</span>
          </div>
          <div style="display:grid; grid-template-columns:repeat(8,minmax(78px,1fr)); gap:4px; overflow-x:auto;">
            ${stepLabels.map((lbl, idx) => {
              const n = idx + 1;
              const bg = n < curStep ? '#ecfdf5' : (n === curStep ? '#be123c' : '#f8fafc');
              const fg = n < curStep ? '#065f46' : (n === curStep ? '#fff' : '#64748b');
              const bd = n < curStep ? '#a7f3d0' : (n === curStep ? '#be123c' : '#e2e8f0');
              return `<div style="padding:4px 5px; border-radius:6px; border:1px solid ${bd}; background:${bg}; color:${fg}; font-size:0.68rem; font-weight:700; text-align:center;">${n < curStep ? '✓ ' : ''}${EW.esc(lbl)}</div>`;
            }).join('')}
          </div>
        </div>

        ${compSt === 'PAYMENT_CONFIRMED' ? `
          <div style="padding:10px 12px; background:#fffbeb; border:1px solid #fde68a; border-radius:10px; color:#92400e; font-size:0.84rem;">
            ⏳ <strong>60-Day Statutory Share Allotment Window: ${Math.max(0, Number(deal.allotmentDaysRemaining || 0))} Days Remaining</strong> (Due ${EW.esc(deal.allotmentDeadlineDate || '')}). Operational funds withdrawal notice locked until PAS-3 &amp; Share Certificate are uploaded.
          </div>` : ''}

        <div style="display:flex; gap:8px; flex-wrap:wrap; align-items:center; padding:10px 12px; background:var(--bg-ivory); border-radius:10px; font-size:0.82rem;">
          <span><strong>Stage:</strong> ${EW.esc(String(deal.dealStage || 'DUE_DILIGENCE').replace(/_/g, ' '))}</span>
          <span>· <strong>Syndicate Funded:</strong> ${EW.formatInr(deal.amountRaised || 0)} / ${EW.formatInr(deal.fundingGoal || 0)} (${Number(deal.coInvestorsCount || 0)} co-investor${Number(deal.coInvestorsCount || 0) === 1 ? '' : 's'})</span>
          <span>· <strong>Realized Payouts:</strong> ${EW.formatInr(deal.actualReturnedAmount || 0)}</span>
        </div>

        <div style="border:1px solid var(--border-light); border-radius:12px; padding:12px;">
          <strong style="display:block; margin-bottom:8px;">Section 42 Offer (PAS-4), Escrow Verification &amp; Share Allotment</strong>
          <div style="display:grid; gap:10px;">
            <form id="studio-pas4-unlock-form" style="display:flex; gap:8px; flex-wrap:wrap; align-items:center;">
              <input id="pas4-url-inp" type="text" class="form-control" style="flex:1; min-width:190px;" value="${EW.esc(deal.pas4OfferLetterUrl || '')}" placeholder="PAS-4 Offer Letter URL (or choose file)">
              <input id="pas4-file-inp" type="file" class="form-control" style="max-width:210px;" accept=".pdf,.png,.jpg,.jpeg">
              <button type="submit" class="btn btn-dark btn-sm">Unlock Deal Room / Issue PAS-4 Offer</button>
            </form>
            <div style="background:#FAF7F2; border-radius:8px; padding:10px 12px; font-size:0.82rem; border:1px solid var(--border-light);">
              <strong style="display:block; margin-bottom:6px;">Escrow Bank Transfers, UTR &amp; Receipt Verification (${txs.length})</strong>
              <div style="overflow-x:auto;">
                <table class="ew-table" style="font-size:0.78rem; margin-bottom:0;">
                  <thead><tr><th>UTR / Ref</th><th>Remitter Bank &amp; IFSC</th><th>Amount</th><th>Receipt PDF / File</th><th>Status</th><th>Action</th></tr></thead>
                  <tbody>
                    ${txs.length ? txs.map(t => `
                      <tr>
                        <td><strong>${EW.esc(t.transactionReferenceUtr)}</strong></td>
                        <td>A/C ****${EW.esc(t.remitterBankAccountLast4)}<br><small class="mono">${EW.esc(t.remitterIfsc)}</small></td>
                        <td><strong>${EW.formatInr(t.amountPaid)}</strong></td>
                        <td>${t.bankReceiptUrl ? `<a href="${EW.esc(t.bankReceiptUrl)}" target="_blank" rel="noopener noreferrer" class="btn btn-outline-dark btn-sm">View / Download Receipt ↗</a>` : '<span style="color:var(--text-muted);">No file</span>'}</td>
                        <td><span class="badge ${t.status === 'CONFIRMED' ? 'badge-approved' : (t.status === 'REFUNDED' ? 'badge-rejected' : 'badge-pending')}">${EW.esc(t.status)}</span></td>
                        <td>${t.status === 'SUBMITTED' ? `<button type="button" class="btn btn-primary btn-sm studio-confirm-receipt-btn" data-confirm-tx-id="${t.id}">Confirm Receipt ✓</button>` : '—'}</td>
                      </tr>`).join('') : '<tr><td colspan="6" style="color:var(--text-muted);">No bank escrow UTR / IFSC / receipt uploaded by investor yet. Once submitted on the Investor Dashboard ("Make Investment Payment (Bank Escrow)"), UTR, IFSC &amp; Receipt appear here for verification.</td></tr>'}
                  </tbody>
                </table>
              </div>
              ${rzpPays.length ? `
                <div style="margin-top:8px; padding-top:8px; border-top:1px dashed var(--border-light);">
                  <strong>Verified Razorpay Online Commitments (${rzpPays.length}):</strong>
                  <div style="display:grid; gap:4px; margin-top:4px;">
                    ${rzpPays.map(rp => `<div><span class="badge badge-approved">${EW.esc(rp.status)}</span> <strong>${EW.formatInr(rp.amountInr)}</strong> · Payment ID <span class="mono">${EW.esc(rp.paymentId)}</span> (${EW.esc(rp.moduleType)})</div>`).join('')}
                  </div>
                </div>` : ''}
            </div>
            ${compSt === 'SHARES_ALLOTTED' ? `
              <div style="padding:8px 10px; background:#ecfdf5; border-radius:8px; color:#065f46; font-size:0.82rem;">
                ✓ <strong>SHARES ALLOTTED</strong> · <a href="${EW.esc(deal.pas3FilingUrl)}" target="_blank" rel="noopener noreferrer">PAS-3 Filing ↗</a> · <a href="${EW.esc(deal.shareCertificateUrl)}" target="_blank" rel="noopener noreferrer">Share Certificate ↗</a>
              </div>` : `
              <form id="studio-allotment-form" style="display:grid; grid-template-columns:1fr 1fr; gap:8px;">
                <input id="allot-pas3-url" type="text" class="form-control" value="${EW.esc(deal.pas3FilingUrl || '')}" placeholder="PAS-3 ROC Filing URL *">
                <input id="allot-pas3-file" type="file" class="form-control" accept=".pdf,.png,.jpg,.jpeg">
                <input id="allot-cert-url" type="text" class="form-control" value="${EW.esc(deal.shareCertificateUrl || '')}" placeholder="Signed Share Certificate URL *">
                <input id="allot-cert-file" type="file" class="form-control" accept=".pdf,.png,.jpg,.jpeg">
                <div style="grid-column:span 2; display:flex; justify-content:space-between; flex-wrap:wrap; gap:8px;">
                  <div style="display:flex; gap:6px; flex-wrap:wrap;">
                    <input id="refund-utr-inp" class="form-control" style="max-width:170px;" placeholder="Refund UTR (if refunding)">
                    <button type="button" id="studio-refund-btn" class="btn btn-outline-dark btn-sm">Mark REFUNDED</button>
                    <button type="button" id="studio-withdraw-btn" class="btn btn-outline-dark btn-sm">Withdraw Deal</button>
                  </div>
                  <button type="submit" class="btn btn-primary btn-sm">Upload Allotment Proof (PAS-3 &amp; Certificate) →</button>
                </div>
              </form>`}
          </div>
        </div>

        <div style="border:1px solid var(--border-light); border-radius:12px; padding:12px;">
          <strong style="display:block; margin-bottom:8px;">In-App Private Q&amp;A &amp; Pitch Call Scheduler (${qas.length})</strong>
          <div style="max-height:150px; overflow-y:auto; padding:8px; background:#FAF7F2; border-radius:8px; margin-bottom:8px; display:grid; gap:6px;">
            ${qas.length ? qas.map(q => `<div style="padding:6px 8px; background:#fff; border-radius:6px; font-size:0.82rem;"><strong>${EW.esc(q.senderName)} <span class="badge badge-neutral">${EW.esc(q.senderRole)}</span></strong>: ${EW.esc(q.messageText)} ${q.meetingDate ? `<div style="color:#047857;font-weight:700;">📅 Call: ${EW.esc(q.meetingDate)} ${EW.esc(q.meetingTime)} ${q.meetingLink ? `<a href="${EW.esc(q.meetingLink)}" target="_blank" rel="noopener noreferrer">Join ↗</a>` : ''}</div>` : ''}</div>`).join('') : '<div style="font-size:0.8rem; color:var(--text-muted);">No Q&amp;A messages or pitch call slots yet.</div>'}
          </div>
          <form id="studio-qa-form" style="display:grid; grid-template-columns:1fr 125px 95px 1fr auto; gap:6px; align-items:center;">
            <input id="sqa-msg" class="form-control" placeholder="Reply to Q&A...">
            <input id="sqa-date" type="date" class="form-control" title="Propose Call Date">
            <input id="sqa-time" class="form-control" placeholder="11:30 AM">
            <input id="sqa-link" type="url" class="form-control" placeholder="Video call link">
            <button type="submit" class="btn btn-primary btn-sm">Send / Schedule</button>
          </form>
        </div>

        <div style="border:1px solid var(--border-light); border-radius:12px; padding:12px;">
          <strong style="display:block; margin-bottom:8px;">Document Access History &amp; Audit Trail (${auditLogs.length})</strong>
          ${auditLogs.length ? `
            <div style="max-height:150px; overflow-y:auto;">
              <table class="ew-table" style="font-size:0.78rem;">
                <thead><tr><th>Investor</th><th>Action</th><th>Document</th><th>IP Address</th><th>Timestamp</th></tr></thead>
                <tbody>
                  ${auditLogs.map(a => `<tr><td>${EW.esc(a.investorName)} ${a.panOrCin ? `(${EW.esc(a.panOrCin)})` : ''}</td><td><span class="badge badge-neutral">${EW.esc(a.actionType)}</span></td><td>${EW.esc(a.documentName || a.documentId)}</td><td class="mono">${EW.esc(a.ipAddress)}</td><td>${EW.esc(String(a.createdAt || '').replace('T', ' ').slice(0, 19))}</td></tr>`).join('')}
                </tbody>
              </table>
            </div>` : '<div style="font-size:0.8rem; color:var(--text-muted);">No watermarked document reads logged yet.</div>'}
        </div>

        <div style="border:1px solid var(--border-light); border-radius:12px; padding:12px;">
          <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:8px;">
            <strong>1. Deal Room Messages (${msgs.length})</strong>
          </div>
          <div id="studio-deal-thread" style="max-height:200px; overflow-y:auto; padding:10px; background:#FAF7F2; border:1px solid var(--border-light); border-radius:10px; margin-bottom:10px;">
            ${msgs.length ? msgs.map(m => `
              <div style="padding:7px 9px; background:#fff; border:1px solid var(--border-light); border-radius:8px; margin-bottom:6px; font-size:0.84rem;">
                <strong>${EW.esc(m.senderName)} <span class="badge badge-neutral">${EW.esc(m.senderRoleLabel)}</span></strong>
                <div style="margin-top:3px;">${EW.esc(m.messageText)}</div>
              </div>`).join('') : '<div style="color:var(--text-muted); font-size:0.84rem;">No notes yet. Send the first message below.</div>'}
          </div>
          <form id="studio-deal-msg-form" style="display:flex; gap:8px;">
            <input id="studio-deal-msg-inp" class="form-control" required placeholder="Reply to investor in Deal Room...">
            <button type="submit" class="btn btn-primary btn-sm">Send</button>
          </form>
        </div>

        <div style="border:1px solid var(--border-light); border-radius:12px; padding:12px;">
          <div style="display:flex; justify-content:space-between; align-items:center; gap:8px; flex-wrap:wrap; margin-bottom:8px;">
            <strong>2. Digital Term Sheet &amp; E-Signature</strong>
            <span class="badge ${tsStatus === 'SIGNED' ? 'badge-approved' : (tsStatus === 'SENT' ? 'badge-pending' : 'badge-neutral')}">${EW.esc(tsStatus)}</span>
          </div>
          ${tsStatus === 'SIGNED' ? `
            <div style="padding:10px; background:#ecfdf5; border-radius:8px; font-size:0.84rem; color:#065f46;">
              ✓ <strong>${EW.esc(deal.termSheetTitle || 'Term Sheet')}</strong> signed by <strong>${EW.esc(deal.termSheetSignedBy)}</strong> on ${EW.esc(String(deal.termSheetSignedAt || '').slice(0, 10))}
              <div style="margin-top:4px;">${EW.esc(deal.agreedTerms || '')}</div>
            </div>` : `
            <form id="studio-termsheet-form" style="display:grid; grid-template-columns:1fr 1fr; gap:8px;">
              <input id="sts-title" class="form-control" required value="${EW.esc(deal.termSheetTitle || 'Co-Production & Equity Term Sheet')}" placeholder="Term Sheet Title">
              <input id="sts-equity" type="number" step="0.5" min="0" max="100" class="form-control" value="${EW.esc(deal.equityOrSharePercent ?? 12)}" placeholder="Equity / Share %">
              <input id="sts-recoup" class="form-control" style="grid-column:span 2;" value="${EW.esc(deal.recoupmentPriority || '1st Priority OTT & Theatrical Recoupment')}" placeholder="Recoupment Priority">
              <input id="sts-notes" class="form-control" style="grid-column:span 2;" value="${EW.esc(deal.termSheetNotes || '')}" placeholder="Lock-in period, credits, board/audit rights...">
              <div style="grid-column:span 2; display:flex; justify-content:flex-end;">
                <button type="submit" class="btn btn-dark btn-sm">${tsStatus === 'SENT' ? 'Update &amp; Resend Term Sheet →' : 'Send Digital Term Sheet for E-Sign →'}</button>
              </div>
            </form>`}
        </div>

        <div style="border:1px solid var(--border-light); border-radius:12px; padding:12px;">
          <strong style="display:block; margin-bottom:8px;">3. Production Milestone Proofs (Razorpay Tranche Releases)</strong>
          ${tranches.length ? `
            <div style="display:grid; gap:6px; margin-bottom:10px; font-size:0.82rem;">
              ${tranches.map(t => `
                <div style="display:flex; justify-content:space-between; align-items:center; gap:8px; padding:6px 8px; background:#FAF7F2; border-radius:8px; flex-wrap:wrap;">
                  <span><strong>${EW.esc(t.trancheId)} (${EW.esc(t.stage)})</strong> · ${EW.formatInr(t.amount)}</span>
                  <span class="badge ${t.status === 'RELEASED' ? 'badge-approved' : (t.status === 'PROOF_SUBMITTED' ? 'badge-pending' : 'badge-neutral')}">${EW.esc(t.status)}</span>
                  ${t.proofUrl ? `<a href="${EW.esc(t.proofUrl)}" target="_blank" rel="noopener noreferrer" style="color:var(--crimson); font-weight:700;">Proof ↗</a>` : ''}
                </div>`).join('')}
            </div>
            <form id="studio-tranche-proof-form" style="display:grid; grid-template-columns:130px 1fr 1fr 1fr auto; gap:8px; align-items:center;">
              <select id="stp-id" class="form-select">
                ${tranches.map(t => `<option value="${EW.esc(t.trancheId)}">${EW.esc(t.trancheId)} (${EW.esc(t.stage)})</option>`).join('')}
              </select>
              <input id="stp-title" class="form-control" required placeholder="Proof title (e.g. Rough Cut Screener)">
              <input id="stp-url" type="text" class="form-control" placeholder="Proof URL or upload file">
              <input id="stp-file" type="file" class="form-control" accept=".pdf,.png,.jpg,.jpeg,.mp4,.mov" title="Upload proof file">
              <button type="submit" class="btn btn-outline-dark btn-sm">Submit Proof</button>
            </form>` : '<div style="font-size:0.82rem; color:var(--text-muted);">Tranches initialize once the investor commits funds.</div>'}
        </div>

        <div style="border:1px solid var(--border-light); border-radius:12px; padding:12px;">
          <strong style="display:block; margin-bottom:8px;">4. ROI &amp; Recoupment Payout Distribution Ledger (${payouts.length})</strong>
          ${payouts.length ? `
            <div style="display:grid; gap:6px; margin-bottom:10px; font-size:0.8rem;">
              ${payouts.map(po => `
                <div style="display:flex; justify-content:space-between; padding:6px 8px; background:#ecfdf5; border-radius:8px;">
                  <span><strong>${EW.esc(po.payoutCode)}</strong> · ${EW.esc(po.revenueSource)} (${EW.esc(po.payoutDate)})</span>
                  <span>Gross ${EW.formatInr(po.grossCollectionInr)} → <strong>Investor Payout ${EW.formatInr(po.investorPayoutInr)}</strong></span>
                </div>`).join('')}
            </div>` : ''}
          <form id="studio-payout-form" style="display:grid; grid-template-columns:150px 1fr 1fr auto; gap:8px; align-items:center;">
            <select id="spo-source" class="form-select">
              <option value="OTT_STREAMING">OTT Streaming</option>
              <option value="THEATRICAL">Theatrical Box Office</option>
              <option value="SATELLITE">Satellite Rights</option>
              <option value="MUSIC_RIGHTS">Music Rights</option>
              <option value="OTHER">Other Revenue</option>
            </select>
            <input id="spo-gross" type="number" min="1" class="form-control" required placeholder="Gross Collection (INR)">
            <input id="spo-payout" type="number" min="1" class="form-control" required placeholder="Investor Payout (INR)">
            <button type="submit" class="btn btn-primary btn-sm">Log ROI Payout</button>
          </form>
        </div>
      </div>`;
    document.getElementById('artist-modal').classList.add('open');

    document.getElementById('studio-deal-msg-form').addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const inp = document.getElementById('studio-deal-msg-inp');
      const txt = inp.value.trim();
      if (!txt) return;
      await EW.api(`/api/dashboard/investments/deals/${dealId}/messages`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ messageText: txt })
      });
      await openStudioDealRoom(dealId, dealLabel);
    });

    document.getElementById('studio-termsheet-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      await EW.api(`/api/dashboard/investments/deals/${dealId}/term-sheet`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          termSheetTitle: document.getElementById('sts-title').value.trim(),
          equityOrSharePercent: Number(document.getElementById('sts-equity').value || 0),
          recoupmentPriority: document.getElementById('sts-recoup').value.trim(),
          termSheetNotes: document.getElementById('sts-notes').value.trim()
        })
      });
      EW.toast('Digital Term Sheet sent to investor for e-signature!');
      await renderInvestorsSection();
      await openStudioDealRoom(dealId, dealLabel);
    });

    document.getElementById('studio-tranche-proof-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const trancheId = document.getElementById('stp-id').value;
      try {
        let proofUrl = document.getElementById('stp-url')?.value.trim() || '';
        const proofFile = document.getElementById('stp-file')?.files?.[0];
        if (proofFile) proofUrl = await uploadComplianceDoc(proofFile, 'tranche-proof');
        await EW.api(`/api/dashboard/investments/deals/${dealId}/tranches/${encodeURIComponent(trancheId)}/submit-proof`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            proofTitle: document.getElementById('stp-title').value.trim(),
            proofUrl
          })
        });
        EW.toast(`Milestone proof submitted for ${trancheId}! Investor notified.`);
        await renderInvestorsSection();
        await openStudioDealRoom(dealId, dealLabel);
      } catch (err) { EW.toast(err.message, 'error'); }
    });

    document.getElementById('studio-payout-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      await EW.api(`/api/dashboard/investments/deals/${dealId}/payouts`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          revenueSource: document.getElementById('spo-source').value,
          grossCollectionInr: Number(document.getElementById('spo-gross').value || 0),
          investorPayoutInr: Number(document.getElementById('spo-payout').value || 0)
        })
      });
      EW.toast('ROI payout recorded & Investor Analytics updated!');
      await renderInvestorsSection();
      await openStudioDealRoom(dealId, dealLabel);
    });

    document.getElementById('studio-pas4-unlock-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        let pas4Url = document.getElementById('pas4-url-inp')?.value.trim() || '';
        const f = document.getElementById('pas4-file-inp')?.files?.[0];
        if (f) pas4Url = await uploadComplianceDoc(f, 'pas4');
        const res = await EW.api(`/api/dashboard/investments/deals/${dealId}/unlock-deal-room`, {
          method: 'POST', headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ pas4OfferLetterUrl: pas4Url, issuePas4Offer: Boolean(pas4Url) })
        });
        EW.toast(`Deal Room unlocked! Section 42 Offerees: ${res.currentOffereesCount}/${res.maxOffereesAllowed}`);
        await renderInvestorsSection();
        await openStudioDealRoom(dealId, dealLabel);
      } catch (err) { EW.toast(err.message, 'error'); }
    });

    document.querySelectorAll('.studio-confirm-receipt-btn').forEach(btn => {
      btn.addEventListener('click', async () => {
        const txId = Number(btn.dataset.confirmTxId || 0) || null;
        try {
          const res = await EW.api(`/api/dashboard/investments/deals/${dealId}/confirm-receipt`, {
            method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(txId ? { txId } : {})
          });
          EW.toast(`Receipt confirmed! 60-Day Allotment Deadline: ${res.allotmentDeadlineDate}`);
          await renderInvestorsSection();
          await openStudioDealRoom(dealId, dealLabel);
        } catch (err) { EW.toast(err.message, 'error'); }
      });
    });

    document.getElementById('studio-allotment-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        let pas3Url = document.getElementById('allot-pas3-url')?.value.trim() || '';
        let certUrl = document.getElementById('allot-cert-url')?.value.trim() || '';
        const f1 = document.getElementById('allot-pas3-file')?.files?.[0];
        const f2 = document.getElementById('allot-cert-file')?.files?.[0];
        if (f1) pas3Url = await uploadComplianceDoc(f1, 'pas3');
        if (f2) certUrl = await uploadComplianceDoc(f2, 'share-certificate');
        await EW.api(`/api/dashboard/investments/deals/${dealId}/allotment-proof`, {
          method: 'POST', headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ pas3FilingUrl: pas3Url, shareCertificateUrl: certUrl })
        });
        EW.toast('Shares Allotted (PAS-3) & Cap Table updated!');
        await renderInvestorsSection();
        await openStudioDealRoom(dealId, dealLabel);
      } catch (err) { EW.toast(err.message, 'error'); }
    });

    document.getElementById('studio-refund-btn')?.addEventListener('click', async () => {
      const utr = document.getElementById('refund-utr-inp')?.value.trim();
      if (!utr) { EW.toast('Enter Refund UTR number first.', 'error'); return; }
      try {
        await EW.api(`/api/dashboard/investments/deals/${dealId}/withdraw-refund`, {
          method: 'POST', headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ action: 'REFUND', refundUtrNumber: utr, reason: 'Escrow refunded by Studio' })
        });
        EW.toast('Deal marked REFUNDED.');
        await renderInvestorsSection();
        await openStudioDealRoom(dealId, dealLabel);
      } catch (err) { EW.toast(err.message, 'error'); }
    });

    document.getElementById('studio-withdraw-btn')?.addEventListener('click', async () => {
      const reason = prompt('Reason for withdrawing deal:', 'Due diligence failed');
      if (reason === null) return;
      try {
        await EW.api(`/api/dashboard/investments/deals/${dealId}/withdraw-refund`, {
          method: 'POST', headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ action: 'WITHDRAW', reason })
        });
        EW.toast('Deal marked WITHDRAWN.');
        await renderInvestorsSection();
        await openStudioDealRoom(dealId, dealLabel);
      } catch (err) { EW.toast(err.message, 'error'); }
    });

    document.getElementById('studio-qa-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        await EW.api(`/api/dashboard/investments/deals/${dealId}/qa`, {
          method: 'POST', headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            messageText: document.getElementById('sqa-msg')?.value.trim() || '',
            meetingDate: document.getElementById('sqa-date')?.value || '',
            meetingTime: document.getElementById('sqa-time')?.value.trim() || '',
            meetingLink: document.getElementById('sqa-link')?.value.trim() || ''
          })
        });
        EW.toast('Q&A / Pitch Call updated!');
        await openStudioDealRoom(dealId, dealLabel);
      } catch (err) { EW.toast(err.message, 'error'); }
    });
  };

  async function renderInvestorsSection() {
    showDashLoading('Loading fundraising workflow & investor directory...');
    const [investors, outgoingRequests, deals, fundraisingRequests, allProjects, pitchProfile, capTable, escrowTxs] = await Promise.all([
      loadInvestorsList({}),
      EW.api('/api/dashboard/investments/requests'),
      EW.api('/api/dashboard/investments/deals'),
      EW.api('/api/dashboard/investments/fundraising-requests'),
      EW.api('/api/dashboard/projects?filter=ALL'),
      EW.api('/api/dashboard/investments/pitch-profile').catch(() => ({ financialYear: '2026-27', currentOffereesCount: 0, maxOffereesAllowed: 200, adminApprovalStatus: 'PENDING_REVIEW' })),
      EW.api('/api/dashboard/investments/cap-table').catch(() => ({ capTableEntries: [], totalAllottedCapital: 0 })),
      EW.api('/api/dashboard/investments/escrow-transactions').catch(() => [])
    ]);
    const externalProjects = (allProjects || []).filter(p => p.requiresExternalInvestment || p.openForInvestment || Number(p.requiredInvestmentAmount || p.fundingGoal || 0) > 0);
    const invProjectOpts = externalProjects.length ? externalProjects : (allProjects || []);
    const selectedFrProj = invProjectOpts.find(x => Number(x.id) === Number(preselectedPitchProjectId)) || invProjectOpts[0] || null;

    const computeInvestorMatch = (inv, proj) => {
      if (!proj) return { score: 0, reasons: [] };
      let score = 40;
      const reasons = [];
      const projGoal = Number(proj.requiredInvestmentAmount || proj.fundingGoal || 0);
      const minT = Number(inv.minTicketSize || 0);
      const maxT = Number(inv.maxTicketSize || 0);
      if (projGoal > 0 && minT <= projGoal && (maxT <= 0 || maxT >= minT)) {
        score += 25;
        reasons.push('Ticket Fit');
      }
      const genresTxt = String(inv.preferredGenres || '').toLowerCase();
      const projTokens = [proj.genre, proj.projectType].filter(Boolean).map(x => String(x).toLowerCase());
      if (!genresTxt || genresTxt.includes('all') || projTokens.some(t => genresTxt.includes(t))) {
        score += 20;
        reasons.push('Genre Fit');
      }
      const model = String(inv.investmentModel || '').toLowerCase();
      const termsTxt = String(proj.expectedReturns || proj.equityOrRevShareTerms || '').toLowerCase();
      if (model && termsTxt && (termsTxt.includes(model) || (model.includes('equity') && termsTxt.includes('eqt')))) {
        score += 15;
        reasons.push(inv.investmentModel);
      }
      return { score: Math.min(99, score), reasons };
    };

    const renderDirectoryCards = (list) => {
      const refProj = (invProjectOpts || []).find(x => String(x.id) === String(document.getElementById('fr-project-id')?.value || selectedFrProj?.id || '')) || selectedFrProj;
      const ranked = (list || []).map(inv => ({ inv, match: computeInvestorMatch(inv, refProj) }))
        .sort((a, b) => b.match.score - a.match.score);
      return ranked.length ? ranked.map(({ inv, match }) => {
        const refProjId = refProj ? Number(refProj.id) : null;
        const activeDeal = refProjId ? (deals || []).find(d => Number(d.projectId) === refProjId && Number(d.investorId) === Number(inv.investorUserId)) : null;
        const activeReq = !activeDeal && refProjId ? (outgoingRequests || []).find(r => Number(r.projectId) === refProjId && Number(r.investorId) === Number(inv.investorUserId)) : null;
        return `
      <div class="card" style="padding:18px; display:flex; flex-direction:column; gap:8px; ${inv.isPromoted ? 'border:2px solid #f59e0b; background:#fffdf7;' : ''}">
        <div style="display:flex; justify-content:space-between; align-items:flex-start; gap:8px; flex-wrap:wrap;">
          <div>
            <strong>${EW.esc(inv.investorName)}</strong>
            ${inv.firmName ? `<div style="font-size:0.82rem; color:var(--text-muted);">${EW.esc(inv.firmName)}</div>` : ''}
          </div>
          <div style="display:flex; gap:4px; flex-wrap:wrap;">
            ${match.score >= 60 ? `<span class="badge badge-approved" title="${EW.esc(match.reasons.join(', '))}">★ ${match.score}% Match</span>` : ''}
            ${inv.isPromoted ? '<span class="badge" style="background:#f59e0b;color:#fff;">★ Promoted</span>' : ''}
            ${inv.subscriptionTier && inv.subscriptionTier !== 'FREE' ? `<span class="badge" style="background:#7c3aed;color:#fff;">${EW.esc(inv.subscriptionTier)}</span>` : ''}
            ${(inv.isVerified || inv.verified) ? '<span class="badge badge-approved">✓ Verified</span>' : '<span class="badge badge-neutral">Registered</span>'}
          </div>
        </div>
        ${activeDeal ? `<div style="font-size:0.76rem; padding:4px 8px; border-radius:6px; background:#ecfdf5; color:#065f46; font-weight:700;">Active Deal on "${EW.esc(refProj.projectTitle)}" (${EW.esc(String(activeDeal.complianceStatus || activeDeal.dealStage || '').replace(/_/g, ' '))})</div>` : (activeReq ? `<div style="font-size:0.76rem; padding:4px 8px; border-radius:6px; background:#fffbeb; color:#92400E; font-weight:700;">Already Pitched "${EW.esc(refProj.projectTitle)}" (${EW.esc(activeReq.status)})</div>` : '')}
        <div style="font-size:0.82rem;"><strong>Model:</strong> ${EW.esc(inv.investmentModel)} · <strong>City:</strong> ${EW.esc(inv.city || 'India')}</div>
        <div style="font-size:0.82rem;"><strong>Ticket Range:</strong> ${EW.formatInr(inv.minTicketSize)} – ${inv.maxTicketSize > 0 ? EW.formatInr(inv.maxTicketSize) : 'Flexible'}</div>
        <div style="font-size:0.82rem; color:var(--text-muted);"><strong>Genres:</strong> ${EW.esc(inv.preferredGenres || 'All')}</div>
        <div style="font-size:0.82rem;">${EW.esc(inv.bio || '')}</div>
        <button type="button" onclick="openPitchInvestorModal(${inv.investorUserId}, '${EW.esc(inv.firmName || inv.investorName)}')" class="btn ${activeDeal || activeReq ? 'btn-outline-dark' : 'btn-primary'} btn-sm" style="margin-top:auto;">${activeDeal ? 'Send Additional Pitch →' : (activeReq ? 'Re-Pitch Investor →' : 'Approach &amp; Pitch Project →')}</button>
      </div>`;
      }).join('') : '<div class="card" style="padding:24px; grid-column:1/-1; text-align:center; color:var(--text-muted);">No registered investors matched your filters yet.</div>';
    };

    const activeTab = state.invSubTab || 'submit';
    const sec42Status = String(pitchProfile?.adminApprovalStatus || 'PENDING_REVIEW').toUpperCase();
    const isSec42Approved = sec42Status === 'APPROVED';
    const hasApprovedFundraisingProject = (invProjectOpts || []).some(p =>
      String(p.fundraisingApprovalStatus || '').toUpperCase() === 'APPROVED' && p.openForInvestment === true
    );
    window.switchInvestorSubTab = (tabKey) => {
      state.invSubTab = tabKey || 'submit';
      document.querySelectorAll('[data-inv-subtab]').forEach(btn => {
        const on = btn.dataset.invSubtab === state.invSubTab;
        btn.classList.toggle('btn-primary', on);
        btn.classList.toggle('btn-outline-dark', !on);
      });
      document.querySelectorAll('[data-inv-subpanel]').forEach(p => {
        p.style.display = p.dataset.invSubpanel === state.invSubTab ? '' : 'none';
      });
      const mainPane = document.querySelector('.dash-main');
      if (mainPane) mainPane.scrollTop = 0;
      window.scrollTo({ top: 0, behavior: 'instant' });
    };

    document.getElementById('dash-view').innerHTML = `
      <div class="dash-page-head">
        <div>
          <h2>Fundraising &amp; Investment Management</h2>
          <p class="dash-sub">Section 42 compliant private placement workflow, Admin KYC approvals, and Deal Rooms.</p>
        </div>
        <div style="display:flex; gap:8px; align-items:center; flex-wrap:wrap;">
          <span class="badge ${Number(pitchProfile.currentOffereesCount || 0) >= Number(pitchProfile.maxOffereesAllowed || 200) ? 'badge-rejected' : 'badge-approved'}" style="padding:7px 12px; font-size:0.82rem;">
            Private Placement Offerees Used: ${Number(pitchProfile.currentOffereesCount || 0)} / ${Number(pitchProfile.maxOffereesAllowed || 200)} (FY ${EW.esc(pitchProfile.financialYear || '2026-27')})
          </span>
          <span class="badge ${pitchProfile.adminApprovalStatus === 'APPROVED' ? 'badge-approved' : (pitchProfile.adminApprovalStatus === 'REJECTED' ? 'badge-rejected' : 'badge-pending')}">
            KYC Profile: ${EW.esc(pitchProfile.adminApprovalStatus || 'PENDING_REVIEW')}
          </span>
        </div>
      </div>

      <div style="display:flex; gap:8px; flex-wrap:wrap; margin-bottom:16px;">
        <button type="button" data-inv-subtab="submit" onclick="switchInvestorSubTab('submit')" class="btn ${activeTab === 'submit' ? 'btn-primary' : 'btn-outline-dark'} btn-sm">1. Submit &amp; Compliance</button>
        <button type="button" data-inv-subtab="directory" onclick="switchInvestorSubTab('directory')" class="btn ${activeTab === 'directory' ? 'btn-primary' : 'btn-outline-dark'} btn-sm">2. Investor Directory (${investors.length})</button>
        <button type="button" data-inv-subtab="requests" onclick="switchInvestorSubTab('requests')" class="btn ${activeTab === 'requests' ? 'btn-primary' : 'btn-outline-dark'} btn-sm">3. Requests (${outgoingRequests.length})</button>
        <button type="button" data-inv-subtab="deals" onclick="switchInvestorSubTab('deals')" class="btn ${activeTab === 'deals' ? 'btn-primary' : 'btn-outline-dark'} btn-sm">4. Deals &amp; Escrow (${deals.length})</button>
        <button type="button" data-inv-subtab="captable" onclick="switchInvestorSubTab('captable')" class="btn ${activeTab === 'captable' ? 'btn-primary' : 'btn-outline-dark'} btn-sm">5. Cap Table (${(capTable.capTableEntries || []).length})</button>
      </div>

      <div data-inv-subpanel="submit" style="${activeTab === 'submit' ? '' : 'display:none;'}">
      <div class="card" style="padding:18px; margin-bottom:18px; border-left:4px solid var(--crimson);">
        <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:8px; margin-bottom:6px;">
          <h3 style="margin:0;">1. Section 42 Pitch Profile Compliance &amp; Valuer Report (Admin Gate)</h3>
          <span class="badge ${isSec42Approved ? 'badge-approved' : (sec42Status === 'REJECTED' ? 'badge-rejected' : 'badge-pending')}">${EW.esc(sec42Status)}</span>
        </div>
        <p style="font-size:0.82rem; color:var(--text-muted); margin-bottom:10px;">Upload Incorporation Certificate, Registered Valuer Report &amp; Board Resolution (Sec. 42) for Super Admin approval (${EW.esc(pitchProfile.adminRemarks || (isSec42Approved ? 'Section 42 documents verified' : 'Awaiting Admin review'))}).</p>
        <form id="sec42-pitch-profile-form" style="display:grid; grid-template-columns:1fr 1fr 1fr; gap:10px;">
          <div>
            <label class="form-label">Incorporation Certificate URL / File *</label>
            <input id="cpp-incorp-url" type="text" class="form-control" value="${EW.esc(pitchProfile.incorporationCertificateUrl || '')}" placeholder="/uploads/... or https://...">
            <input id="cpp-incorp-file" type="file" class="form-control" style="margin-top:4px;" accept=".pdf,.png,.jpg,.jpeg">
          </div>
          <div>
            <label class="form-label">Registered Valuer Report URL / File *</label>
            <input id="cpp-valuer-url" type="text" class="form-control" value="${EW.esc(pitchProfile.registeredValuerReportUrl || '')}" placeholder="/uploads/... or https://...">
            <input id="cpp-valuer-file" type="file" class="form-control" style="margin-top:4px;" accept=".pdf,.png,.jpg,.jpeg">
          </div>
          <div>
            <label class="form-label">Board Resolution (Sec. 42) URL / File *</label>
            <input id="cpp-board-url" type="text" class="form-control" value="${EW.esc(pitchProfile.boardResolutionUrl || '')}" placeholder="/uploads/... or https://...">
            <input id="cpp-board-file" type="file" class="form-control" style="margin-top:4px;" accept=".pdf,.png,.jpg,.jpeg">
          </div>
          <div style="grid-column:span 3; display:flex; justify-content:flex-end;">
            <button type="submit" class="btn btn-dark btn-sm">Save &amp; Submit Pitch Profile for Admin Review →</button>
          </div>
        </form>
      </div>

      <div class="card" style="padding:18px; margin-bottom:18px;">
        <h3 style="margin-bottom:8px;">2. Submit Fundraising Request (Admin Finance Gate)</h3>
        <p style="font-size:0.84rem; color:var(--text-muted); margin-bottom:12px;">Projects can raise funds or send requests to investors ONLY after Super Admin approves BOTH your <strong>1. Section 42 Certificates</strong> and this <strong>2. Fundraising Request</strong>.</p>
        ${invProjectOpts.length ? `
          <div id="fr-status-notice" style="margin-bottom:12px;"></div>
          <form id="submit-fundraising-req-form" style="display:grid; grid-template-columns:1fr 1fr; gap:12px; margin-bottom:16px;">
            <div>
              <label class="form-label">Movie Project *</label>
              <select id="fr-project-id" class="form-select" required>
                ${invProjectOpts.map(p => `<option value="${p.id}" ${selectedFrProj && Number(p.id) === Number(selectedFrProj.id) ? 'selected' : ''}>${EW.esc(p.projectTitle)} (${EW.esc(p.fundraisingApprovalStatus || 'NOT_REQUIRED')})</option>`).join('')}
              </select>
            </div>
            <div>
              <label class="form-label">Required Investment Amount (INR) *</label>
              <input id="fr-req-amt" type="number" min="1" class="form-control" required value="${Number(selectedFrProj?.requiredInvestmentAmount || selectedFrProj?.fundingGoal || 1000000)}">
            </div>
            <div>
              <label class="form-label">Total Project Budget (INR)</label>
              <input id="fr-total-budget" type="number" min="0" class="form-control" value="${Number(selectedFrProj?.totalEstimatedBudget || 0)}">
            </div>
            <div>
              <label class="form-label">Amount Already Raised (INR)</label>
              <input id="fr-raised" type="number" min="0" class="form-control" value="${Number(selectedFrProj?.alreadyRaisedAmount || selectedFrProj?.amountRaised || 0)}">
            </div>
            <div>
              <label class="form-label">Investment Purpose *</label>
              <input id="fr-purpose" class="form-control" required placeholder="e.g. Principal photography &amp; VFX" value="${EW.esc(selectedFrProj?.investmentPurpose || '')}">
            </div>
            <div>
              <label class="form-label">Funding Deadline</label>
              <input id="fr-deadline" type="date" class="form-control" value="${EW.esc(selectedFrProj?.fundingDeadline || '')}">
            </div>
            <div>
              <label class="form-label">Expected Returns / Terms *</label>
              <input id="fr-terms" class="form-control" required placeholder="e.g. 15% Equity + Streaming recoupment priority" value="${EW.esc(selectedFrProj?.expectedReturns || selectedFrProj?.equityOrRevShareTerms || '')}">
            </div>
            <div>
              <label class="form-label">Target Investor (Auto-pitch / Direct Send)</label>
              <select id="fr-target-investor" class="form-select">
                <option value="">All Investors on Marketplace (General Listing)</option>
                ${(investors || []).map(inv => `<option value="${inv.investorUserId}">${EW.esc(inv.investorName)}${inv.firmName ? ` — ${EW.esc(inv.firmName)}` : ''}</option>`).join('')}
              </select>
            </div>
            <div style="grid-column:span 2;">
              <label class="form-label">NDA-Protected Pitch Deck URL or Direct PDF Upload</label>
              <div style="display:flex; gap:8px; flex-wrap:wrap; align-items:center;">
                <input id="fr-pitch-deck" type="text" class="form-control" style="flex:1; min-width:220px;" placeholder="https://... or upload PDF below" value="${EW.esc(selectedFrProj?.pitchDeckUrl || '')}">
                <input id="fr-pitch-deck-file" type="file" class="form-control" style="max-width:240px;" accept=".pdf,.ppt,.pptx,.png,.jpg,.jpeg">
              </div>
              <div id="fr-pitch-deck-status" style="font-size:0.75rem; color:var(--text-muted); margin-top:4px;">Select a PDF deck to upload directly, or paste a Drive/DocSend link.</div>
            </div>
            <div style="grid-column:span 2;">
              <label class="form-label">Investment Proposal / Message to Investor *</label>
              <textarea id="fr-proposal" class="form-textarea" required placeholder="Detailed commercial breakdown, distribution plan &amp; investor security...">${EW.esc(selectedFrProj?.investmentProposal || selectedFrProj?.logline || '')}</textarea>
            </div>
            <label id="fr-resubmit-wrap" style="grid-column:span 2; display:none; align-items:center; gap:8px; font-size:0.84rem; background:#FFFBEB; border:1px solid #FDE68A; color:#92400E; padding:8px 12px; border-radius:10px; cursor:pointer;">
              <input type="checkbox" id="fr-confirm-resubmit">
              <span>Modify &amp; re-submit to Admin (pauses live Investor Marketplace listing until Admin re-approves)</span>
            </label>
            <div style="grid-column:span 2; display:flex; gap:10px; justify-content:space-between; align-items:center; flex-wrap:wrap;">
              <div style="display:flex; gap:8px; flex-wrap:wrap;">
                <button type="button" id="fr-view-budget-btn" class="btn btn-outline-dark btn-sm">View Selected Project Budget Breakdown</button>
                <button type="button" onclick="switchSection('budget')" class="btn btn-outline-dark btn-sm">+ Manage Line-Item Budget</button>
              </div>
              <button type="submit" id="fr-submit-btn" class="btn btn-primary btn-sm">Submit Fundraising Request for Admin Approval →</button>
            </div>
          </form>
          <div id="fr-budget-breakdown-box" style="display:none; padding:12px; background:var(--bg-ivory); border-radius:10px; margin-bottom:14px;"></div>` : '<p style="color:var(--text-muted);">Create a movie project first to submit a fundraising request.</p>'}

        <h4 style="margin-bottom:8px;">Submitted Fundraising Requests (${(fundraisingRequests || []).length})</h4>
        ${(fundraisingRequests || []).length ? `
          <div style="overflow-x:auto;">
            <table class="ew-table">
              <thead><tr><th>Code</th><th>Movie Project</th><th>Requested</th><th>Syndicate Progress</th><th>Studio Traction</th><th>Admin Status</th><th>Admin Remarks</th></tr></thead>
              <tbody>
                ${fundraisingRequests.map(r => {
                  const pct = Number(r.fundingProgressPct || 0);
                  const rd = r.readiness || {};
                  return `
                  <tr>
                    <td class="mono">${EW.esc(r.requestCode || ('FR-' + String(r.id).padStart(5, '0')))}</td>
                    <td>
                      <strong>${EW.esc(r.projectTitle)}</strong>
                      ${r.targetInvestorName ? `<div style="font-size:0.74rem; color:var(--crimson);">Auto-Pitch: ${EW.esc(r.targetInvestorName)}</div>` : ''}
                    </td>
                    <td>${EW.formatInr(r.requiredInvestmentAmount)}</td>
                    <td>
                      <div style="font-size:0.78rem; font-weight:700;">${pct}% · ${EW.formatInr(r.amountRaised || 0)} (${Number(r.syndicateInvestorsCount || 0)} co-investor${Number(r.syndicateInvestorsCount || 0) === 1 ? '' : 's'})</div>
                      <div style="height:6px; background:#e2e8f0; border-radius:999px; overflow:hidden; margin-top:3px;"><div style="width:${pct}%; height:100%; background:${r.isFullyFunded ? '#047857' : 'var(--crimson)'};"></div></div>
                    </td>
                    <td style="font-size:0.78rem;">${Number(rd.confirmedCastCount || 0)} Cast · ${Number(rd.activePromoRequestsCount || 0)} Promos</td>
                    <td><span class="badge ${EW_OPS.opBadge(r.status)}">${EW.esc(r.status)}</span></td>
                    <td>${EW.esc(r.adminRemarks || (r.status === 'PENDING_APPROVAL' ? 'Pending Super Admin Approval (Admin -> Fundraising Approvals)' : 'Awaiting finance team review'))}</td>
                  </tr>`;
                }).join('')}
              </tbody>
            </table>
          </div>` : '<p style="color:var(--text-muted);">No fundraising requests submitted yet.</p>'}
      </div>
      </div>

      <div id="ew-inv-directory-card" data-inv-subpanel="directory" class="card" style="padding:18px; margin-bottom:18px; ${activeTab === 'directory' ? '' : 'display:none;'}">
        <h3 style="margin-bottom:12px;">2. Verified Investor Directory</h3>
        ${(!isSec42Approved || !hasApprovedFundraisingProject) ? `
          <div style="padding:10px 14px; border-radius:10px; background:#FFFBEB; border:1px solid #FDE68A; color:#92400E; font-size:0.84rem; margin-bottom:12px;">
            <strong>⏳ Investor Pitching Locked Until Both Admin Approvals Are Complete:</strong>
            ${!isSec42Approved ? `1. Section 42 Certificates are currently <strong>${EW.esc(sec42Status)}</strong>.` : '1. Section 42 Certificates are <strong>APPROVED</strong>.'}
            ${!hasApprovedFundraisingProject ? ' 2. No project has an <strong>APPROVED</strong> Fundraising Request yet.' : ' 2. Fundraising Request is <strong>APPROVED</strong>.'}
            Once Super Admin approves both, you can raise funds and send requests to investors.
          </div>` : ''}
        <div style="display:grid; grid-template-columns:repeat(auto-fit,minmax(160px,1fr)); gap:10px; margin-bottom:14px;">
          <input id="inv-dir-q" class="form-control" placeholder="Search name, firm, bio...">
          <input id="inv-dir-genre" class="form-control" placeholder="Preferred Genre (e.g. Thriller)">
          <select id="inv-dir-model" class="form-select">
            <option value="">All Models</option>
            <option value="Equity">Equity</option>
            <option value="Revenue Share">Revenue Share</option>
            <option value="Co-Production">Co-Production</option>
            <option value="Debt">Debt</option>
          </select>
          <input id="inv-dir-min" type="number" min="0" class="form-control" placeholder="Min Ticket (INR)">
          <input id="inv-dir-max" type="number" min="0" class="form-control" placeholder="Max Ticket (INR)">
          <button type="button" id="inv-dir-filter-btn" class="btn btn-primary btn-sm">Filter Investors</button>
        </div>
        <div id="inv-dir-grid" style="display:grid; grid-template-columns:repeat(auto-fill,minmax(270px,1fr)); gap:14px;">
          ${renderDirectoryCards(investors)}
        </div>
      </div>

      <div data-inv-subpanel="requests" class="card" style="padding:18px; margin-bottom:18px; ${activeTab === 'requests' ? '' : 'display:none;'}">
        <h3 style="margin-bottom:12px;">3. Investor Funding Requests &amp; Direct Pitches (${outgoingRequests.length})</h3>
        ${outgoingRequests.length ? `
          <div style="overflow-x:auto;">
            <table class="ew-table">
              <thead><tr><th>Code</th><th>Direction &amp; Priority</th><th>Project</th><th>Investor</th><th>Ask Amount</th><th>Status</th><th>Response / Actions</th></tr></thead>
              <tbody>
                ${outgoingRequests.map(r => {
                  const qas = Array.isArray(r.qaMessages) ? r.qaMessages : [];
                  const compSt = String(r.complianceStatus || r.status || '').toUpperCase();
                  const isClosed = ['WITHDRAWN', 'REFUNDED', 'REJECTED', 'SHARES_ALLOTTED', 'PAYMENT_CONFIRMED'].includes(compSt);
                  const latestQa = qas.length ? qas[qas.length - 1] : null;
                  return `
                  <tr style="${r.priorityLevel === 'VIP' ? 'background:#faf5ff;' : (r.priorityLevel === 'HIGH' ? 'background:#fff5f7;' : '')}">
                    <td class="mono">${EW.esc(r.requestCode)}</td>
                    <td>
                      <div style="display:flex;gap:4px;flex-wrap:wrap;align-items:center;">
                        <span class="badge ${r.direction === 'INVESTOR_TO_COMPANY' ? 'badge-approved' : 'badge-neutral'}">${r.direction === 'INVESTOR_TO_COMPANY' ? 'Investor Request' : 'Studio Pitch'}</span>
                        ${r.priorityLevel === 'VIP' ? '<span class="badge" style="background:#7c3aed;color:#fff;">★ VIP PRIORITY</span>' : (r.priorityLevel === 'HIGH' ? '<span class="badge" style="background:#be123c;color:#fff;">★ PRO PRIORITY</span>' : '')}
                      </div>
                    </td>
                    <td><strong>${EW.esc(r.projectTitle)}</strong></td>
                    <td>${EW.esc(r.investorName)} ${r.investorFirm ? `<small>(${EW.esc(r.investorFirm)})</small>` : ''} ${r.investorTier && r.investorTier !== 'FREE' ? `<small style="color:#7c3aed;font-weight:700;">[${EW.esc(r.investorTier)}]</small>` : ''}</td>
                    <td>${EW.formatInr(r.askAmount)}</td>
                    <td><span class="badge ${EW_OPS.opBadge(r.status)}">${EW.esc(r.status)}</span></td>
                    <td>
                      <div style="font-size:0.8rem; margin-bottom:4px;">${EW.esc(r.investorResponseNote || r.proposedTerms || '—')} ${r.complianceStatus ? `<br><span class="badge badge-neutral">${EW.esc(r.complianceStatus)} (Step ${Number(r.stepperStep || 1)}/8)</span>` : ''}</div>
                      ${(r.proposedMeetingDate || r.proposedMeetingLink) ? `<div style="font-size:0.78rem; margin:4px 0; padding:5px 8px; background:#ecfdf5; border:1px solid #a7f3d0; border-radius:6px; color:#065f46;">📅 <strong>Call:</strong> ${EW.esc(r.proposedMeetingDate || '')} ${EW.esc(r.proposedMeetingTime || '')} ${r.proposedMeetingLink ? `· <a href="${EW.esc(r.proposedMeetingLink)}" target="_blank" rel="noopener noreferrer" style="color:#be123c;font-weight:700;">Join Call ↗</a>` : ''}</div>` : ''}
                      ${latestQa ? `<div style="font-size:0.78rem; margin:4px 0; padding:5px 8px; background:#faf8f5; border:1px solid #e7e2d9; border-radius:6px;">💬 <strong>${EW.esc(latestQa.senderName)}:</strong> ${EW.esc(latestQa.messageText)}${qas.length > 1 ? ` <small style="color:#6b7280;">(+${qas.length - 1} earlier)</small>` : ''}</div>` : ''}
                      <div style="display:flex;gap:5px;flex-wrap:wrap;margin-top:4px;">
                        ${r.direction === 'INVESTOR_TO_COMPANY' && ['PENDING', 'REQUEST_SENT', 'VIEWED', 'MORE_INFO_REQUESTED'].includes(String(r.status || '').toUpperCase()) ? `
                          <button type="button" class="btn btn-primary btn-sm" data-cast-req-act="ACCEPT" data-id="${r.requestId}">Accept &amp; Deal Room</button>
                          <button type="button" class="btn btn-outline-dark btn-sm" data-cast-req-act="REQUEST_INFO" data-id="${r.requestId}">Ask Info</button>
                          <button type="button" class="btn btn-outline-dark btn-sm" data-cast-req-act="DECLINE" data-id="${r.requestId}">Decline</button>
                        ` : ''}
                        ${r.dealId ? `<button type="button" onclick="openStudioDealRoom(${r.dealId}, '${EW.esc(r.projectTitle)} · ${EW.esc(r.investorName)}')" class="btn btn-primary btn-sm">Open Deal Room &amp; Q&amp;A (${qas.length})</button>` : ''}
                        ${!isClosed ? `<button type="button" class="btn btn-dark btn-sm" data-unlock-sec42-req="${r.requestId}">Unlock Deal Room (Sec. 42)</button>` : ''}
                      </div>
                    </td>
                  </tr>`;
                }).join('')}
              </tbody>
            </table>
          </div>` : '<p style="color:var(--text-muted);">No investment requests yet.</p>'}
      </div>

      <div data-inv-subpanel="deals" class="card" style="padding:18px; margin-bottom:18px; ${activeTab === 'deals' ? '' : 'display:none;'}">
        <h3 style="margin-bottom:10px;">Submitted Escrow UTRs, IFSC &amp; Receipt Verification Ledger (${(escrowTxs || []).length})</h3>
        <div style="overflow-x:auto; margin-bottom:16px;">
          <table class="ew-table" style="font-size:0.82rem;">
            <thead><tr><th>Project &amp; Investor</th><th>UTR / Reference</th><th>Remitter Bank &amp; IFSC</th><th>Amount (INR)</th><th>Receipt PDF / File</th><th>Status</th><th>Action</th></tr></thead>
            <tbody>
              ${(escrowTxs || []).length ? escrowTxs.map(t => `
                <tr>
                  <td><strong>${EW.esc(t.projectTitle)}</strong><br><small style="color:var(--text-muted);">${EW.esc(t.investorName)}${t.investorFirm ? ` (${EW.esc(t.investorFirm)})` : ''}</small></td>
                  <td class="mono"><strong>${EW.esc(t.transactionReferenceUtr)}</strong></td>
                  <td>A/C ****${EW.esc(t.remitterBankAccountLast4)}<br><small class="mono">${EW.esc(t.remitterIfsc)}</small></td>
                  <td><strong>${EW.formatInr(t.amountPaid)}</strong></td>
                  <td>${t.bankReceiptUrl ? `<a href="${EW.esc(t.bankReceiptUrl)}" target="_blank" rel="noopener noreferrer" class="btn btn-outline-dark btn-sm">View / Download Receipt ↗</a>` : '<span style="color:var(--text-muted);">No file</span>'}</td>
                  <td><span class="badge ${t.status === 'CONFIRMED' ? 'badge-approved' : (t.status === 'REFUNDED' ? 'badge-rejected' : 'badge-pending')}">${EW.esc(t.status)}</span></td>
                  <td>
                    <div style="display:flex; gap:6px; flex-wrap:wrap;">
                      ${t.status === 'SUBMITTED' && t.dealOrReqId ? `<button type="button" class="btn btn-primary btn-sm" data-tab-confirm-tx="${t.id}" data-deal-or-req="${t.dealOrReqId}">Confirm Receipt ✓</button>` : ''}
                      ${t.dealId ? `<button type="button" onclick="openStudioDealRoom(${t.dealId}, '${EW.esc(t.projectTitle)} · ${EW.esc(t.investorName)}')" class="btn btn-outline-dark btn-sm">Open Deal Room</button>` : ''}
                    </div>
                  </td>
                </tr>`).join('') : '<tr><td colspan="7" style="color:var(--text-muted); text-align:center;">No investor bank escrow UTR submissions yet. Once an investor submits UTR, IFSC &amp; receipt, you can verify and confirm funds here.</td></tr>'}
            </tbody>
          </table>
        </div>

        <h3 style="margin-bottom:12px;">4. Active Investor Deals &amp; Deal Rooms (${deals.length})</h3>
        ${deals.length ? `
          <div style="display:grid; gap:10px;">
            ${deals.map(d => {
              const qas = Array.isArray(d.qaMessages) ? d.qaMessages : [];
              const latestQa = qas.length ? qas[qas.length - 1] : null;
              const totalMsgs = Number(d.messagesCount || 0) + qas.length;
              return `
              <div style="padding:12px; border:1px solid var(--border-light); border-radius:12px; display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px;">
                <div style="flex:1; min-width:260px;">
                  <strong>${EW.esc(d.projectTitle)}</strong> — ${EW.esc(d.investorName)} ${d.investorFirm ? `(${EW.esc(d.investorFirm)})` : ''} · <span class="badge badge-neutral">Step ${Number(d.stepperStep || 1)}/8: ${EW.esc(String(d.complianceStatus || d.dealStage || '').replace(/_/g, ' '))}</span>
                  ${d.complianceStatus === 'PAYMENT_CONFIRMED' ? `<div style="font-size:0.78rem;color:#92400e;font-weight:700;margin-top:3px;">⏳ 60-Day Allotment Window: ${Math.max(0, Number(d.allotmentDaysRemaining || 0))} Days Remaining (Due ${EW.esc(d.allotmentDeadlineDate)})</div>` : ''}
                  <div style="font-size:0.82rem; color:var(--text-muted);">Stage: <strong>${EW.esc(String(d.dealStage || '').replace(/_/g, ' '))}</strong> · Committed: <strong>${EW.formatInr(d.committedAmount)}</strong> · Syndicate: <strong>${EW.formatInr(d.amountRaised || 0)}</strong> / ${EW.formatInr(d.fundingGoal)} (${Number(d.coInvestorsCount || 0)} co-investor${Number(d.coInvestorsCount || 0) === 1 ? '' : 's'}) ${d.ndaSigned ? '· <span style="color:#047857;font-weight:700;">✓ NDA Signed</span>' : ''} ${d.termSheetStatus === 'SIGNED' ? '· <span style="color:#6D28D9;font-weight:700;">✍ Term Sheet Signed</span>' : (d.termSheetStatus === 'SENT' ? '· <span style="color:#b45309;font-weight:700;">Term Sheet Sent</span>' : '')} ${Number(d.actualReturnedAmount || 0) > 0 ? `· <span style="color:#047857;font-weight:700;">ROI Paid: ${EW.formatInr(d.actualReturnedAmount)}</span>` : ''}</div>
                  ${(d.proposedMeetingDate || d.proposedMeetingLink) ? `<div style="font-size:0.8rem; margin-top:5px; padding:5px 8px; background:#ecfdf5; border:1px solid #a7f3d0; border-radius:6px; color:#065f46;">📅 <strong>Pitch Call Scheduled:</strong> ${EW.esc(d.proposedMeetingDate || '')} ${EW.esc(d.proposedMeetingTime || '')} ${d.proposedMeetingLink ? `· <a href="${EW.esc(d.proposedMeetingLink)}" target="_blank" rel="noopener noreferrer" style="color:#be123c;font-weight:700;">Join Call ↗</a>` : ''}</div>` : ''}
                  ${latestQa ? `<div style="font-size:0.8rem; margin-top:4px; padding:5px 8px; background:#faf8f5; border:1px solid #e7e2d9; border-radius:6px;">💬 <strong>Latest Q&amp;A (${EW.esc(latestQa.senderName)}):</strong> ${EW.esc(latestQa.messageText)}</div>` : ''}
                  ${Array.isArray(d.tranches) && d.tranches.length ? `
                    <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:6px;">
                      ${d.tranches.map(t => `<span class="badge ${t.status === 'RELEASED' ? 'badge-approved' : (t.status === 'PROOF_SUBMITTED' ? 'badge-pending' : 'badge-neutral')}" style="font-size:0.7rem;">${EW.esc(t.stage)}: ${EW.esc(t.status)}</span>`).join('')}
                    </div>` : ''}
                </div>
                <button type="button" onclick="openStudioDealRoom(${d.dealId}, '${EW.esc(d.projectTitle)} · ${EW.esc(d.investorName)}')" class="btn btn-dark btn-sm">Open Deal Room &amp; Q&amp;A (${totalMsgs})</button>
              </div>`;
            }).join('')}
          </div>` : '<p style="color:var(--text-muted);">No active investor deals yet.</p>'}
      </div>

      <div data-inv-subpanel="captable" class="card" style="padding:18px; ${activeTab === 'captable' ? '' : 'display:none;'}">
        <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:8px; margin-bottom:10px;">
          <h3>5. Live Studio Cap Table &amp; Allotted Securities (${(capTable.capTableEntries || []).length})</h3>
          <div style="display:flex; align-items:center; gap:8px; flex-wrap:wrap;">
            <strong style="color:#047857;">Total Allotted Capital: ${EW.formatInr(capTable.totalAllottedCapital || 0)}</strong>
            ${(capTable.capTableEntries || []).length ? `
              <button type="button" id="cap-table-csv-btn" class="btn btn-outline-dark btn-sm">⬇ Export Cap Table (CSV)</button>
              <button type="button" id="cap-table-pdf-btn" class="btn btn-primary btn-sm">⬇ Cap Table PDF Summary</button>
            ` : ''}
          </div>
        </div>
        ${(capTable.capTableEntries || []).length ? (() => {
          const entries = capTable.capTableEntries || [];
          const totalEqPct = entries.reduce((sum, x) => sum + Number(x.equityOrSharePercent || 0), 0);
          return `
          <div style="padding:10px 12px; background:var(--bg-ivory); border:1px solid var(--border-light); border-radius:10px; margin-bottom:12px;">
            <div style="display:flex; justify-content:space-between; font-size:0.8rem; font-weight:700;">
              <span>Aggregate Allocated Investor Equity</span>
              <span style="color:${totalEqPct > 100 ? '#991b1b' : '#047857'};">${totalEqPct.toFixed(1)}% Allocated</span>
            </div>
            <div style="height:7px; background:#e2e8f0; border-radius:999px; overflow:hidden; margin-top:5px;">
              <div style="width:${Math.min(100, totalEqPct)}%; height:100%; background:${totalEqPct > 100 ? '#dc2626' : '#059669'};"></div>
            </div>
          </div>
          <div style="overflow-x:auto;">
            <table class="ew-table">
              <thead><tr><th>Project</th><th>Shareholder / Investor</th><th>PAN / CIN</th><th>Capital</th><th>Equity %</th><th>Status &amp; PAS-3</th></tr></thead>
              <tbody>
                ${entries.map(c => `
                  <tr>
                    <td><strong>${EW.esc(c.projectTitle)}</strong></td>
                    <td>${EW.esc(c.investorName)} ${c.investorFirm ? `<small>(${EW.esc(c.investorFirm)})</small>` : ''}</td>
                    <td class="mono">${EW.esc(c.panOrCin || '—')}</td>
                    <td><strong>${EW.formatInr(c.committedAmount)}</strong></td>
                    <td>${EW.esc(c.equityOrSharePercent || 0)}%</td>
                    <td><span class="badge ${c.complianceStatus === 'SHARES_ALLOTTED' ? 'badge-approved' : 'badge-pending'}">${EW.esc(c.complianceStatus)}</span> ${c.pas3FilingUrl ? `<a href="${EW.esc(c.pas3FilingUrl)}" target="_blank" rel="noopener noreferrer">PAS-3 ↗</a>` : ''}</td>
                  </tr>`).join('')}
              </tbody>
            </table>
          </div>`;
        })() : '<p style="color:var(--text-muted);">Cap Table entries appear once funds are confirmed and PAS-3 Share Certificates are issued.</p>'}
      </div>`;

    const updateFundraisingProjectBanner = () => {
      const selId = Number(document.getElementById('fr-project-id')?.value || 0);
      const selProj = (invProjectOpts || []).find(x => Number(x.id) === selId) || null;
      const noticeEl = document.getElementById('fr-status-notice');
      const resubmitWrap = document.getElementById('fr-resubmit-wrap');
      const resubmitCb = document.getElementById('fr-confirm-resubmit');
      const submitBtn = document.getElementById('fr-submit-btn');
      const targetInvId = Number(document.getElementById('fr-target-investor')?.value || 0);
      if (!selProj || !noticeEl) return;

      const st = String(selProj.fundraisingApprovalStatus || '').toUpperCase();
      const isApprovedLive = st === 'APPROVED' && selProj.openForInvestment === true;
      const isBothApproved = isApprovedLive && isSec42Approved;
      if (resubmitWrap) resubmitWrap.style.display = isApprovedLive ? 'flex' : 'none';
      if (!isApprovedLive && resubmitCb) resubmitCb.checked = false;

      if (isBothApproved) {
        noticeEl.innerHTML = `
          <div style="padding:10px 14px; border-radius:10px; background:#ECFDF5; border:1px solid #A7F3D0; color:#065F46; font-size:0.84rem; display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:8px;">
            <div><strong>✓ Both Admin Approvals Complete!</strong> Section 42 Certificates &amp; Fundraising Request for "${EW.esc(selProj.projectTitle)}" are Admin-Approved &amp; live on the Investor Dashboard. Select a Target Investor below to send a direct pitch immediately, or browse the Investor Directory.</div>
            <button type="button" class="btn btn-dark btn-sm" onclick="switchInvestorSubTab('directory')">Go to Investor Directory →</button>
          </div>`;
        if (submitBtn) {
          submitBtn.textContent = (resubmitCb?.checked || !targetInvId)
            ? (resubmitCb?.checked ? 'Re-submit Terms for Admin Review →' : 'Select Target Investor to Pitch Now →')
            : 'Send Direct Pitch to Investor Now →';
        }
      } else if (isApprovedLive && !isSec42Approved) {
        noticeEl.innerHTML = `
          <div style="padding:10px 14px; border-radius:10px; background:#FFFBEB; border:1px solid #FDE68A; color:#92400E; font-size:0.84rem;">
            <strong>⏳ Step 1 Section 42 Certificate Approval Pending:</strong> Fundraising Request for "${EW.esc(selProj.projectTitle)}" is approved, but your Section 42 Certificates (Step 1) are currently <strong>${EW.esc(sec42Status)}</strong>. Super Admin must approve BOTH before you can raise funds or send requests to investors.
          </div>`;
        if (submitBtn) {
          submitBtn.textContent = resubmitCb?.checked
            ? 'Re-submit Terms for Admin Review →'
            : 'Awaiting Step 1 Section 42 Certificate Approval';
        }
      } else if (st === 'PENDING_APPROVAL') {
        noticeEl.innerHTML = `
          <div style="padding:10px 14px; border-radius:10px; background:#FFFBEB; border:1px solid #FDE68A; color:#92400E; font-size:0.84rem;">
            <strong>⏳ Pending Super Admin Approval:</strong> "${EW.esc(selProj.projectTitle)}" Fundraising Request is awaiting Admin review${!isSec42Approved ? ` (and Step 1 Section 42 Certificates are currently <strong>${EW.esc(sec42Status)}</strong>)` : ''}. Once Super Admin approves BOTH, you can raise funds and pitch investors.
          </div>`;
        if (submitBtn) submitBtn.textContent = 'Update & Submit Fundraising Request for Admin Approval →';
      } else if (!isSec42Approved) {
        noticeEl.innerHTML = `
          <div style="padding:10px 14px; border-radius:10px; background:#FFFBEB; border:1px solid #FDE68A; color:#92400E; font-size:0.84rem;">
            <strong>ℹ Two-Gate Admin Approval Required:</strong> Submit both <strong>1. Section 42 Certificates</strong> (currently <strong>${EW.esc(sec42Status)}</strong>) and <strong>2. Fundraising Request</strong>. Once Super Admin approves BOTH, you can raise funds or send requests to investors.
          </div>`;
        if (submitBtn) submitBtn.textContent = 'Submit Fundraising Request for Admin Approval →';
      } else {
        noticeEl.innerHTML = '';
        if (submitBtn) submitBtn.textContent = 'Submit Fundraising Request for Admin Approval →';
      }
    };

    document.getElementById('fr-project-id')?.addEventListener('change', (ev) => {
      const selProj = (invProjectOpts || []).find(x => String(x.id) === String(ev.target.value));
      if (!selProj) return;
      document.getElementById('fr-req-amt').value = Number(selProj.requiredInvestmentAmount || selProj.fundingGoal || 1000000);
      document.getElementById('fr-total-budget').value = Number(selProj.totalEstimatedBudget || 0);
      document.getElementById('fr-raised').value = Number(selProj.alreadyRaisedAmount || selProj.amountRaised || 0);
      document.getElementById('fr-purpose').value = selProj.investmentPurpose || '';
      document.getElementById('fr-deadline').value = selProj.fundingDeadline || '';
      document.getElementById('fr-terms').value = selProj.expectedReturns || selProj.equityOrRevShareTerms || '';
      const deckInp = document.getElementById('fr-pitch-deck');
      if (deckInp) deckInp.value = selProj.pitchDeckUrl || '';
      document.getElementById('fr-proposal').value = selProj.investmentProposal || selProj.logline || '';
      updateFundraisingProjectBanner();
    });
    document.getElementById('fr-target-investor')?.addEventListener('change', updateFundraisingProjectBanner);
    document.getElementById('fr-confirm-resubmit')?.addEventListener('change', updateFundraisingProjectBanner);
    updateFundraisingProjectBanner();

    document.getElementById('submit-fundraising-req-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const btn = ev.target.querySelector('button[type="submit"]');
      const origTxt = btn ? btn.textContent : '';
      const projId = Number(document.getElementById('fr-project-id').value);
      const selProj = (invProjectOpts || []).find(x => Number(x.id) === projId);
      const isApprovedLive = selProj && String(selProj.fundraisingApprovalStatus || '').toUpperCase() === 'APPROVED' && selProj.openForInvestment === true;
      const forceResubmit = Boolean(document.getElementById('fr-confirm-resubmit')?.checked);
      const targetInvestorRaw = document.getElementById('fr-target-investor')?.value || '';
      const targetInvestorUserId = targetInvestorRaw ? Number(targetInvestorRaw) : null;

      if (btn) { btn.disabled = true; btn.textContent = 'Submitting...'; }
      try {
        if (isApprovedLive && !forceResubmit) {
          if (!isSec42Approved) {
            EW.toast('Admin must approve BOTH your Section 42 Certificates (Step 1) and Fundraising Request (Step 2) before you can raise funds or send requests to investors.', 'error');
            return;
          }
          if (!targetInvestorUserId) {
            EW.toast('Both approvals are complete! Select an investor in Investor Directory to pitch.', 'info');
            switchInvestorSubTab('directory');
            return;
          }
          await EW.api('/api/dashboard/investments/requests', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              investorUserId: targetInvestorUserId,
              projectId: projId,
              askAmount: Number(document.getElementById('fr-req-amt').value),
              proposedTerms: document.getElementById('fr-terms').value.trim(),
              pitchMessage: document.getElementById('fr-proposal').value.trim()
            })
          });
          EW.toast('Direct investment pitch sent to Investor Dashboard!');
          await renderInvestorsSection();
          return;
        }

        await EW.api('/api/dashboard/investments/fundraising-requests', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            projectId: projId,
            requiresExternalInvestment: true,
            requiredInvestmentAmount: Number(document.getElementById('fr-req-amt').value),
            totalProjectBudget: Number(document.getElementById('fr-total-budget').value || 0),
            alreadyRaisedAmount: Number(document.getElementById('fr-raised').value || 0),
            investmentPurpose: document.getElementById('fr-purpose').value.trim(),
            fundingDeadline: document.getElementById('fr-deadline').value,
            expectedReturns: document.getElementById('fr-terms').value.trim(),
            pitchDeckUrl: (document.getElementById('fr-pitch-deck')?.value || '').trim(),
            investmentProposal: document.getElementById('fr-proposal').value.trim(),
            investmentVisibility: 'PUBLIC',
            targetInvestorUserId
          })
        });
        EW.toast(targetInvestorUserId
          ? 'Submitted for Super Admin approval! Your pitch will auto-send to the selected investor as soon as Admin approves.'
          : 'Fundraising request submitted to Admin Finance Queue!');
        await renderInvestorsSection();
      } catch (err) {
        EW.toast(err.message || 'Unable to submit fundraising request.', 'error');
      } finally {
        if (btn) { btn.disabled = false; btn.textContent = origTxt; }
      }
    });

    document.getElementById('sec42-pitch-profile-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        const upFile = async (inputId, docType) => {
          const f = document.getElementById(inputId)?.files?.[0];
          if (!f) return '';
          const fd = new FormData(); fd.append('file', f); fd.append('docType', docType);
          const r = await fetch('/api/dashboard/investments/compliance-upload', { method: 'POST', credentials: 'same-origin', body: fd });
          const d = await r.json().catch(() => ({}));
          if (!r.ok) throw new Error(d.message || 'Upload failed');
          return d.url || '';
        };
        const incorpUrl = (await upFile('cpp-incorp-file', 'incorporation')) || document.getElementById('cpp-incorp-url')?.value.trim() || '';
        const valuerUrl = (await upFile('cpp-valuer-file', 'valuer-report')) || document.getElementById('cpp-valuer-url')?.value.trim() || '';
        const boardUrl = (await upFile('cpp-board-file', 'board-resolution')) || document.getElementById('cpp-board-url')?.value.trim() || '';
        if (!incorpUrl || !valuerUrl || !boardUrl) {
          EW.toast('Please upload or enter all 3 Section 42 certificates (Incorporation Certificate, Registered Valuer Report, and Board Resolution).', 'error');
          return;
        }
        await EW.api('/api/dashboard/investments/pitch-profile', {
          method: 'POST', headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            projectId: document.getElementById('fr-project-id')?.value || null,
            incorporationCertificateUrl: incorpUrl,
            registeredValuerReportUrl: valuerUrl,
            boardResolutionUrl: boardUrl
          })
        });
        EW.toast('Section 42 Pitch Profile saved & queued for Admin KYC approval!');
        await renderInvestorsSection();
      } catch (err) { EW.toast(err.message, 'error'); }
    });

    document.querySelectorAll('[data-unlock-sec42-req]').forEach(btn => {
      btn.addEventListener('click', async () => {
        try {
          const res = await EW.api(`/api/dashboard/investments/deals/${btn.dataset.unlockSec42Req}/unlock-deal-room`, {
            method: 'POST', headers: { 'Content-Type': 'application/json' }, body: '{}'
          });
          EW.toast(`Deal Room unlocked! Section 42 Offerees Used: ${res.currentOffereesCount} / ${res.maxOffereesAllowed}`);
          await renderInvestorsSection();
        } catch (err) { EW.toast(err.message, 'error'); }
      });
    });

    document.querySelectorAll('[data-cast-req-act]').forEach(btn => {
      btn.addEventListener('click', async () => {
        const action = btn.dataset.castReqAct;
        const id = btn.dataset.id;
        const note = action === 'ACCEPT'
          ? (prompt('Optional welcome note for Investor Deal Room:', 'Welcome! Sharing updated budget & NDA deck in Deal Room.') ?? '')
          : prompt(`Add a note for ${action === 'REQUEST_INFO' ? 'requesting clarification' : 'declining'}:`, '');
        if (note === null && action !== 'ACCEPT') return;
        try {
          await EW.api(`/api/dashboard/investments/requests/${id}/respond`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ action, note: note || '' })
          });
          EW.toast(action === 'ACCEPT' ? 'Investor request accepted & Deal Room opened!' : 'Response sent to Investor.');
          await renderInvestorsSection();
        } catch (err) {
          EW.toast(err.message || 'Unable to respond to investor request.', 'error');
        }
      });
    });

    document.querySelectorAll('[data-tab-confirm-tx]').forEach(btn => {
      btn.addEventListener('click', async () => {
        try {
          const res = await EW.api(`/api/dashboard/investments/deals/${btn.dataset.dealOrReq}/confirm-receipt`, {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ txId: Number(btn.dataset.tabConfirmTx) })
          });
          EW.toast(`Receipt confirmed! 60-Day Allotment Deadline: ${res.allotmentDeadlineDate}`);
          await renderInvestorsSection();
        } catch (err) { EW.toast(err.message, 'error'); }
      });
    });

    document.getElementById('fr-pitch-deck-file')?.addEventListener('change', async (ev) => {
      const f = ev.target.files?.[0];
      if (!f) return;
      const stEl = document.getElementById('fr-pitch-deck-status');
      if (stEl) stEl.textContent = `Uploading ${f.name}...`;
      try {
        const fd = new FormData();
        fd.append('file', f);
        fd.append('docType', 'pitch-deck');
        const res = await fetch('/api/dashboard/investments/compliance-upload', { method: 'POST', credentials: 'same-origin', body: fd });
        const d = await res.json().catch(() => ({}));
        if (!res.ok) throw new Error(d.message || 'Upload failed');
        const deckInp = document.getElementById('fr-pitch-deck');
        if (deckInp) deckInp.value = d.url || '';
        if (stEl) stEl.innerHTML = `Uploaded: <a href="${EW.esc(d.url)}" target="_blank" rel="noopener noreferrer">${EW.esc(d.fileName || f.name)} ↗</a>`;
        EW.toast('Pitch Deck uploaded! Click Submit / Save below to attach to the project.');
      } catch (err) {
        if (stEl) stEl.textContent = err.message || 'Upload failed';
        EW.toast(err.message || 'Pitch Deck upload failed.', 'error');
      }
    });

    document.getElementById('cap-table-csv-btn')?.addEventListener('click', () => {
      const entries = capTable?.capTableEntries || [];
      if (!entries.length) return;
      const escCsv = (v) => `"${String(v ?? '').replace(/"/g, '""')}"`;
      const header = ['Project', 'Shareholder / Investor', 'Firm', 'PAN / CIN', 'Committed Capital (INR)', 'Equity %', 'Compliance Status', 'PAS-3 URL', 'Share Certificate URL'];
      const rows = entries.map(c => [
        c.projectTitle || '', c.investorName || '', c.investorFirm || '', c.panOrCin || '',
        Number(c.committedAmount || 0), Number(c.equityOrSharePercent || 0),
        c.complianceStatus || '', c.pas3FilingUrl || '', c.shareCertificateUrl || ''
      ]);
      const csv = [header, ...rows].map(r => r.map(escCsv).join(',')).join('\r\n');
      const a = document.createElement('a');
      a.href = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8;' }));
      a.download = `Studio_Cap_Table_${new Date().toISOString().slice(0, 10)}.csv`;
      a.click();
      EW.toast('Cap Table CSV downloaded.');
    });

    document.getElementById('cap-table-pdf-btn')?.addEventListener('click', () => {
      const entries = capTable?.capTableEntries || [];
      if (!entries.length) return;
      const html = `<!doctype html><html><head><meta charset="utf-8"><title>Studio Cap Table & Section 42 Register</title>
        <style>body{font-family:Arial,sans-serif;max-width:860px;margin:28px auto;color:#111827;}h1{color:#be123c;margin-bottom:4px;}table{width:100%;border-collapse:collapse;margin-top:16px;font-size:13px;}th,td{border:1px solid #e5e7eb;padding:8px;text-align:left;}th{background:#f8fafc;}</style></head>
        <body><h1>Live Studio Cap Table &amp; Allotted Securities</h1>
        <p>Total Allotted Capital: <strong>${EW.formatInr(capTable.totalAllottedCapital || 0)}</strong> · Generated ${new Date().toISOString().slice(0, 10)}</p>
        <table><thead><tr><th>Project</th><th>Investor</th><th>PAN / CIN</th><th>Capital (INR)</th><th>Equity %</th><th>Status</th></tr></thead>
        <tbody>${entries.map(c => `<tr><td>${EW.esc(c.projectTitle)}</td><td>${EW.esc(c.investorName)}</td><td>${EW.esc(c.panOrCin || '—')}</td><td>${EW.formatInr(c.committedAmount)}</td><td>${EW.esc(c.equityOrSharePercent || 0)}%</td><td>${EW.esc(c.complianceStatus)}</td></tr>`).join('')}</tbody></table>
        <script>window.print();</script></body></html>`;
      const w = window.open('', '_blank');
      if (w) { w.document.write(html); w.document.close(); }
    });

    document.getElementById('fr-view-budget-btn')?.addEventListener('click', async () => {
      const pid = document.getElementById('fr-project-id')?.value;
      if (!pid) return;
      const b = await EW.api(`/api/dashboard/investments/projects/${pid}/budget-breakdown`);
      const box = document.getElementById('fr-budget-breakdown-box');
      box.style.display = 'block';
      box.innerHTML = `
        <div style="font-weight:700; margin-bottom:6px;">${EW.esc(b.projectTitle)} · Estimated Budget: ${EW.formatInr(b.totalEstimatedBudget)} · Planned Items: ${EW.formatInr(b.totalPlanned)} · Actual Spent: ${EW.formatInr(b.totalActualSpent)}</div>
        ${(b.items || []).length ? `<div style="display:grid; gap:4px; font-size:0.82rem;">${b.items.map(i => `<div>${EW.esc(i.category)}: Planned ${EW.formatInr(i.plannedAmount)} / Spent ${EW.formatInr(i.actualSpent)} (${EW.esc(i.paymentStatus)})</div>`).join('')}</div>` : '<div style="font-size:0.82rem; color:var(--text-muted);">No line-item budget entries yet. Add them in Project Budget Management.</div>'}`;
    });

    document.getElementById('inv-dir-filter-btn')?.addEventListener('click', async () => {
      const filtered = await loadInvestorsList({
        q: document.getElementById('inv-dir-q').value.trim(),
        genre: document.getElementById('inv-dir-genre').value.trim(),
        investmentModel: document.getElementById('inv-dir-model').value,
        minTicket: document.getElementById('inv-dir-min').value,
        maxTicket: document.getElementById('inv-dir-max').value
      });
      document.getElementById('inv-dir-grid').innerHTML = renderDirectoryCards(filtered);
    });
  }

  // Init (consume ?sec= once so refreshing always returns to Overview)
  window.addEventListener('ew:subscription-changed', () => {
    refreshOverview().catch(() => {});
  });
  const _initSec = (() => {
    try {
      const sp = new URLSearchParams(window.location.search);
      const s = sp.get('sec');
      if (s) {
        window.history.replaceState({}, '', window.location.pathname);
        return s;
      }
    } catch (_) {}
    return 'dashboard';
  })();
  switchSection(_initSec);
  let _ewSyncBusy = false;
  async function syncActiveCastingView() {
    if (document.visibilityState !== 'visible' || _ewSyncBusy) return;
    _ewSyncBusy = true;
    try {
      await refreshOverview();
      const modalOpen = document.querySelector('#artist-modal.open, #ew-modal.open, .modal.open');
      const isEditing = ['INPUT', 'TEXTAREA', 'SELECT'].includes(document.activeElement?.tagName || '');
      if (modalOpen || isEditing) return;
      const sec = state.activeSection;
      if (sec === 'auditions') await EW_OPS.renderAuditions();
      else if (sec === 'applications') await renderApplications();
      else if (sec === 'selection') await EW_OPS.renderSelectionPipeline();
      else if (sec === 'contracts') await EW_OPS.renderContractsAndExpenses();
      else if (sec === 'movie-promotions' && window.EW_MOVIE_PROMOS?.render) await window.EW_MOVIE_PROMOS.render();
      else if (sec === 'casting-posts' && window.EW_CASTING_POSTS?.reloadPostsOnly) await window.EW_CASTING_POSTS.reloadPostsOnly();
      else if (sec === 'notifications' && window.EW_CASTING_MODULES?.renderNotificationsCenter) await window.EW_CASTING_MODULES.renderNotificationsCenter();
    } catch (_) {
      // ignore background sync errors
    } finally {
      _ewSyncBusy = false;
    }
  }
  setInterval(syncActiveCastingView, 15000);
  window.addEventListener('focus', syncActiveCastingView);
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible') syncActiveCastingView();
  });
})();
