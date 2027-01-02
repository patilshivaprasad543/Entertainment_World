(function () {
  'use strict';

  const st = {
    invTab: 'browse',
    invFilters: { q: '', genre: '', city: '', minTicket: '', maxTicket: '' },
    investors: [],
    invConnections: [],
    myProjects: [],
    storyPitches: [],
    actorTab: 'explore',
    actorFilters: { q: '', roleType: '', minAge: '', maxAge: '', language: '', location: '', experience: '', verified: false },
    actors: [],
    actorConnections: []
  };

  function esc(v) {
    return String(v ?? '').replace(/[&<>"']/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
  }
  function toast(msg, isErr) {
    if (window.EW?.toast) return EW.toast(msg, isErr);
    alert(msg);
  }
  function inr(v) {
    const n = Number(v || 0);
    if (!Number.isFinite(n) || n <= 0) return '—';
    return '₹' + n.toLocaleString('en-IN');
  }
  function fmtDate(dt) {
    if (!dt) return '';
    try { return new Date(dt).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' }); }
    catch (_) { return String(dt); }
  }
  async function api(url, opts) {
    const headers = { ...(opts?.headers || {}) };
    if (String(url).startsWith('/api/admin/') && !headers['X-EW-Portal-Role']) {
      headers['X-EW-Portal-Role'] = 'ADMIN';
    }
    if (opts?.body && typeof opts.body === 'string' && !headers['Content-Type']) {
      headers['Content-Type'] = 'application/json';
    }
    const res = await fetch(url, { credentials: 'same-origin', ...opts, headers });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.message || data.error || 'Request failed');
    return data;
  }
  function openModal(html) {
    const bg = document.getElementById('ph-modal-bg');
    const body = document.getElementById('ph-modal-body');
    if (body) body.innerHTML = html;
    if (bg) bg.classList.add('open');
  }
  function closeModal() {
    document.getElementById('ph-modal-bg')?.classList.remove('open');
  }
  function closeBtn() {
    return `<button type="button" class="ph-btn-outline" style="padding:5px 12px;font-size:0.78rem;" onclick="document.getElementById('ph-modal-bg').classList.remove('open')">Close</button>`;
  }
  function statusPill(status) {
    const s = String(status || '').toUpperCase();
    if (['ACCEPTED', 'COMPLETED', 'HIRED', 'SHORTLISTED'].includes(s)) return 'ph-pill-green';
    if (['DECLINED', 'REJECTED'].includes(s)) return 'ph-pill-red';
    if (['AUDITION_SCHEDULED'].includes(s)) return 'ph-pill-blue';
    return 'ph-pill-amber';
  }
  function invStatusLabel(s) {
    const u = String(s || '').toUpperCase();
    if (u === 'REQUESTED') return 'Requested';
    if (u === 'ACCEPTED') return 'Accepted / In Discussion';
    if (u === 'COMPLETED') return 'Completed';
    if (u === 'DECLINED') return 'Declined';
    return s || 'Requested';
  }

  // ==================== 1. INVESTORS / FUNDING (CONNECTION ONLY) ====================

  async function renderInvestorsFunding(root) {
    const [projects, connections, mainPhDeals] = await Promise.all([
      api('/api/production-house/projects').catch(() => []),
      api('/api/production-house/investor-connections').catch(() => []),
      api('/api/admin/main-ph/deals').catch(() => [])
    ]);
    st.myProjects = Array.isArray(projects) ? projects : [];
    st.invConnections = (Array.isArray(connections) ? connections : [])
      .filter(c => c.direction === 'INVESTOR_TO_PH');
    const allDeals = Array.isArray(mainPhDeals) ? mainPhDeals : [];
    const pendingDeals = allDeals.filter(d => d.status === 'REQUESTED');
    const acceptedDeals = allDeals.filter(d => d.status !== 'REQUESTED' && d.status !== 'REJECTED');
    const showChats = st.invTab === 'chats' || st.invTab === 'pipeline';
    const activeDeals = showChats ? acceptedDeals : pendingDeals;

    const badge = document.getElementById('badge-inv-conn');
    if (badge) badge.textContent = String(pendingDeals.length + st.invConnections.filter(c => c.status === 'REQUESTED').length);

    root.innerHTML = `
      <div class="ph-card" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
        <div>
          <h2 style="margin:0 0 4px;">Investors / Funding</h2>
          <p class="dash-sub">Review investor &amp; company details, accept requests, and chat directly (with file sharing) inside Entertainment World.</p>
        </div>
        <div class="ph-tabs" style="margin:0;">
          <button type="button" class="ph-tab ${!showChats ? 'active' : ''}" onclick="window.PH_NEW.setInvTab('incoming')">Pending Requests (${pendingDeals.length + st.invConnections.length})</button>
          <button type="button" class="ph-tab ${showChats ? 'active' : ''}" onclick="window.PH_NEW.setInvTab('chats')">Accepted &amp; Chats (${acceptedDeals.length})</button>
        </div>
      </div>

      ${activeDeals.map(d => `
        <div class="ph-card">
          <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:12px;">
            <div style="flex:1;min-width:240px;">
              <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
                <strong style="font-size:0.98rem;">${esc(d.investorName || 'Investor')}</strong>
                <span style="font-size:0.8rem;color:#6B7280;">· ${esc(d.dealCode || 'Deal #' + d.id)}</span>
                <span class="ph-pill ${d.status === 'REQUESTED' ? 'ph-pill-amber' : 'ph-pill-green'}">${d.status === 'REQUESTED' ? 'Pending Review' : 'Chat Active'}</span>
                ${d.investorKycStatus === 'APPROVED' ? `<span class="ph-pill ph-pill-green">KYB Verified</span>` : ''}
                ${Number(d.investorPreviousDealsCount || 0) > 0 ? `<span class="ph-pill ph-pill-blue">${Number(d.investorPreviousDealsCount)} prev request${Number(d.investorPreviousDealsCount) === 1 ? '' : 's'}</span>` : ''}
              </div>
              <div style="margin-top:4px;font-size:0.8rem;color:#4B5563;">
                ${esc(d.investorCompanyName || d.investorFirmName || 'Independent Investor')}${d.investorCity ? ' · ' + esc(d.investorCity) : ''}${d.investorModel ? ' · ' + esc(d.investorModel) : ''}${(Number(d.investorMinTicket || 0) > 0 || Number(d.investorMaxTicket || 0) > 0) ? ` · Ticket: ${inr(d.investorMinTicket)} – ${inr(d.investorMaxTicket)}` : ''}
              </div>
              <div style="margin-top:5px;font-size:0.84rem;color:#8B1A1A;font-weight:600;">
                ${d.projectTitle ? `Movie: ${esc(d.projectTitle)} · ` : ''}Amount: ${inr(d.agreedInvestmentAmount || d.requestedAmount)}
              </div>
              ${(d.reqMovieType || d.reqLanguage || d.reqTimeline) ? `
                <div style="margin-top:4px;font-size:0.8rem;color:#4B5563;">
                  ${d.reqMovieType ? `Type: <strong>${esc(d.reqMovieType)}</strong>` : ''}
                  ${d.reqLanguage ? ` · Language: <strong>${esc(d.reqLanguage)}</strong>` : ''}
                  ${d.reqTimeline ? ` · Timeline: <strong>${esc(d.reqTimeline)}</strong>` : ''}
                </div>` : ''}
              ${d.investorMessage ? `<p style="margin:6px 0 0;font-size:0.84rem;color:#374151;background:#FAF7F4;padding:8px 10px;border-radius:8px;border:1px solid #EFE5DA;">${esc(d.investorMessage)}</p>` : ''}
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
              ${window.ADM_MPH_DEALS ? `
                <button type="button" class="ph-btn-outline" onclick="window.ADM_MPH_DEALS.openInvestorDossier(${d.id}, 'about')">About Investor</button>
              ` : ''}
              ${d.status === 'REQUESTED' && window.ADM_MPH_DEALS ? `
                <button type="button" class="ph-btn" style="background:#075E54;border-color:#075E54;" onclick="window.ADM_MPH_DEALS.approve(${d.id}, true)">Accept &amp; Chat</button>
                <button type="button" class="ph-btn-danger" onclick="window.ADM_MPH_DEALS.decline(${d.id})">Decline</button>
              ` : ''}
              ${d.status !== 'REQUESTED' && d.status !== 'REJECTED' && window.ADM_MPH_DEALS ? `
                <button type="button" class="ph-btn" style="background:#8B1A1A;border-color:#8B1A1A;" onclick="window.ADM_MPH_DEALS.openSendStory(${d.id})">Send Story</button>
                <button type="button" class="ph-btn" style="background:#075E54;border-color:#075E54;" onclick="window.ADM_MPH_DEALS.openDeal(${d.id})">Open Chat</button>
              ` : ''}
            </div>
          </div>
        </div>
      `).join('')}

      ${!showChats ? st.invConnections.map(c => `
        <div class="ph-card">
          <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:12px;">
            <div style="flex:1;min-width:240px;">
              <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
                <strong style="font-size:0.98rem;">${esc(c.investorName || 'Investor')}</strong>
                ${c.investorFirmName ? `<span style="font-size:0.8rem;color:#6B7280;">${esc(c.investorFirmName)}</span>` : ''}
                <span class="ph-pill ${statusPill(c.status)}">${esc(invStatusLabel(c.status))}</span>
              </div>
              ${c.message ? `<p style="margin:6px 0 0;font-size:0.84rem;color:#374151;">${esc(c.message)}</p>` : ''}
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;">
              ${c.status === 'REQUESTED' ? `
                <button type="button" class="ph-btn" onclick="window.PH_NEW.respondInvConn(${c.id}, 'ACCEPT')">Accept &amp; Discuss</button>
                <button type="button" class="ph-btn-danger" onclick="window.PH_NEW.respondInvConn(${c.id}, 'DECLINE')">Decline</button>
              ` : ''}
              ${(c.status === 'ACCEPTED' || c.status === 'COMPLETED') ? `
                <button type="button" class="ph-btn-outline" onclick="window.PH_NEW.openInvChat(${c.id}, '${esc(c.investorName || 'Investor')}', '${esc(c.status)}')">Open Chat</button>
              ` : ''}
            </div>
          </div>
        </div>
      `).join('') : ''}

      ${!activeDeals.length && (showChats || !st.invConnections.length) ? `<div class="ph-card" style="text-align:center;color:#6B7280;padding:32px;">${showChats ? 'No accepted chats yet. Accept a pending request to start chatting &amp; sharing files.' : 'No pending investor requests yet.'}</div>` : ''}
    `;
  }

  // ==================== 2. STORY PITCHES INBOX ====================

  async function renderStoryPitches(root) {
    st.storyPitches = await api('/api/production-house/story-pitches').catch(() => []);
    const badge = document.getElementById('badge-story-pitches');
    if (badge) badge.textContent = String(st.storyPitches.length);

    root.innerHTML = `
      <div class="ph-card" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
        <div>
          <h2 style="margin:0 0 4px;">Story Pitches</h2>
          <p class="dash-sub">Review incoming script pitches from writers. Accept &amp; Talk to unlock a direct discussion thread.</p>
        </div>
        <button type="button" class="ph-btn-outline" onclick="window.PH_NEW.refreshStoryPitches()">Refresh</button>
      </div>
      ${st.storyPitches.length ? st.storyPitches.map(p => `
        <div class="ph-card">
          <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:12px;">
            <div style="flex:1;min-width:260px;">
              <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
                <strong style="font-size:1.02rem;">${esc(p.workingTitle)}</strong>
                <span class="ph-pill ${statusPill(p.status)}">${esc(p.status)}</span>
                <span class="ph-pill ph-pill-blue">${esc(p.genre)}</span>
                <span class="ph-pill ph-pill-blue">${esc(p.language)}</span>
              </div>
              <div style="margin-top:4px;font-size:0.81rem;color:#6B7280;">
                By <strong>${esc(p.writerName || 'Writer')}</strong> · Submitted ${esc(fmtDate(p.submittedAt))}
              </div>
              <p style="margin:8px 0 4px;font-size:0.86rem;color:#111827;"><strong>Logline:</strong> ${esc(p.logline)}</p>
              ${p.shortSynopsis ? `<p style="margin:4px 0;font-size:0.83rem;color:#374151;">${esc(p.shortSynopsis)}</p>` : ''}
              ${p.pitchDeckUrl ? `<a class="ph-btn-outline" style="margin-top:6px;text-decoration:none;display:inline-flex;padding:5px 10px;font-size:0.76rem;" target="_blank" href="${esc(p.pitchDeckUrl)}">Download Pitch Deck (${esc(p.pitchDeckFileName || 'PDF')})</a>` : ''}
              ${p.declineNote ? `<div style="margin-top:6px;font-size:0.8rem;color:#6B7280;">Decline note: ${esc(p.declineNote)}</div>` : ''}
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;">
              ${p.status === 'SUBMITTED' ? `
                <button type="button" class="ph-btn" onclick="window.PH_NEW.respondPitch(${p.id}, 'ACCEPT')">Accept &amp; Talk</button>
                <button type="button" class="ph-btn-danger" onclick="window.PH_NEW.respondPitch(${p.id}, 'DECLINE')">Decline</button>
              ` : ''}
              ${p.status === 'ACCEPTED' ? `
                <button type="button" class="ph-btn" onclick="window.PH_NEW.openPitchChat(${p.id}, '${esc(p.writerName || 'Writer')}', '${esc(p.workingTitle)}')">Open Chat</button>
              ` : ''}
            </div>
          </div>
        </div>
      `).join('') : `<div class="ph-card" style="text-align:center;color:#6B7280;padding:34px;">No story pitches received yet.</div>`}
    `;
  }

  // ==================== 3. EXPLORE ACTORS, AUDITION & HIRE ====================

  async function renderExploreActors(root) {
    const [projects, conns] = await Promise.all([
      api('/api/production-house/projects').catch(() => []),
      api('/api/production-house/actor-connections').catch(() => [])
    ]);
    st.myProjects = Array.isArray(projects) ? projects : [];
    st.actorConnections = Array.isArray(conns) ? conns : [];

    if (st.actorTab === 'explore') {
      const f = st.actorFilters;
      const p = new URLSearchParams();
      if (f.q) p.set('q', f.q);
      if (f.roleType) p.set('roleType', f.roleType);
      if (f.minAge) p.set('minAge', f.minAge);
      if (f.maxAge) p.set('maxAge', f.maxAge);
      if (f.language) p.set('language', f.language);
      if (f.location) p.set('location', f.location);
      if (f.experience) p.set('experience', f.experience);
      if (f.verified) p.set('verified', 'true');
      st.actors = await api('/api/production-house/actor-connections/actors?' + p.toString()).catch(() => []);
    }

    const confirmedCount = st.actorConnections.filter(c => c.status === 'HIRED').length;

    root.innerHTML = `
      <div class="ph-card" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
        <div>
          <h2 style="margin:0 0 4px;">Explore Actors</h2>
          <p class="dash-sub">Send connection requests, schedule auditions (online split-screen or studio slot), and shortlist or hire directly.</p>
        </div>
        <div class="ph-tabs" style="margin:0;align-items:center;">
          <button type="button" class="ph-tab ${st.actorTab === 'explore' ? 'active' : ''}" onclick="window.PH_NEW.setActorTab('explore')">Browse Actors</button>
          <button type="button" class="ph-tab ${st.actorTab === 'pipeline' ? 'active' : ''}" onclick="window.PH_NEW.setActorTab('pipeline')">Requests &amp; Auditions (${st.actorConnections.length})</button>
          <button type="button" class="ph-tab ${st.actorTab === 'confirmed' ? 'active' : ''}" onclick="window.PH_NEW.setActorTab('confirmed')">Confirmed Actors (${confirmedCount})</button>
          ${st.actorTab === 'explore' ? `
            <button type="button" id="act-filter-toggle-btn" class="ph-btn-outline" title="Toggle Filters" aria-label="Toggle Filters" onclick="const p=document.getElementById('act-filter-panel');if(p){p.style.display=p.style.display==='none'?'block':'none';}" style="padding:7px 11px;border-radius:999px;gap:5px;">
              <svg style="width:15px;height:15px;" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><polygon points="22 3 2 3 10 12.46 10 19 14 21 14 12.46 22 3"></polygon></svg>
              <span>Filter</span>
            </button>
          ` : ''}
        </div>
      </div>

      ${st.actorTab === 'explore' ? `
        <div id="act-filter-panel" class="ph-card" style="display:none;">
          <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(135px,1fr));gap:10px;align-items:end;">
            <div><label class="ph-lbl">Search</label><input id="act-f-q" class="ph-input" placeholder="Name, skills..." value="${esc(st.actorFilters.q)}"></div>
            <div><label class="ph-lbl">Role Type</label><input id="act-f-role" class="ph-input" placeholder="Lead, Character..." value="${esc(st.actorFilters.roleType)}"></div>
            <div><label class="ph-lbl">Min Age</label><input id="act-f-minage" type="number" class="ph-input" value="${esc(st.actorFilters.minAge)}"></div>
            <div><label class="ph-lbl">Max Age</label><input id="act-f-maxage" type="number" class="ph-input" value="${esc(st.actorFilters.maxAge)}"></div>
            <div><label class="ph-lbl">Language</label><input id="act-f-lang" class="ph-input" placeholder="Hindi, Tamil..." value="${esc(st.actorFilters.language)}"></div>
            <div><label class="ph-lbl">Location</label><input id="act-f-loc" class="ph-input" placeholder="Mumbai, Delhi..." value="${esc(st.actorFilters.location)}"></div>
            <div><label class="ph-lbl">Experience</label><input id="act-f-exp" class="ph-input" placeholder="Beginner, Pro..." value="${esc(st.actorFilters.experience)}"></div>
            <label style="display:flex;align-items:center;gap:6px;font-size:0.82rem;font-weight:600;padding-bottom:8px;cursor:pointer;">
              <input id="act-f-ver" type="checkbox" ${st.actorFilters.verified ? 'checked' : ''}> Verified Only
            </label>
            <button type="button" class="ph-btn" onclick="window.PH_NEW.applyActorFilters()">Apply</button>
          </div>
        </div>
        ${st.actors.length ? `
          <div class="artists-grid">
            ${st.actors.map((a, idx) => `
              <div class="artist-card">
                <div class="artist-cover-strip">
                  <span style="font-size:0.7rem;font-weight:600;color:#6B7280;">${esc(a.expertise || 'Actor')}</span>
                  <div class="artist-cover-badges">
                    ${a.verified ? '<span class="verified-corner">Verified</span>' : ''}
                  </div>
                </div>
                <div class="artist-identity-row">
                  <div class="artist-avatar-frame">
                    ${a.avatarUrl ? `<img src="${esc(a.avatarUrl)}" alt="${esc(a.fullName)}">` : `<div style="width:100%;height:100%;display:flex;align-items:center;justify-content:center;font-weight:700;color:#6B7280;">${esc((a.fullName || 'A')[0])}</div>`}
                  </div>
                  <div class="artist-identity-meta">
                    <div class="artist-name-link">${esc(a.fullName)}</div>
                    <div class="artist-role-sub">${esc(a.category || 'Actor')} · ${esc(a.age ? a.age + ' yrs' : '')}</div>
                  </div>
                </div>
                <div class="artist-body">
                  <div class="artist-facts-row">
                    ${a.city ? `<span class="artist-fact-pill">${esc(a.city)}</span>` : ''}
                    ${a.languages ? `<span class="artist-fact-pill">${esc(a.languages)}</span>` : ''}
                  </div>
                  <p style="margin:0;font-size:0.79rem;color:#4B5563;flex:1;">${esc((a.bio || '').slice(0, 120))}</p>
                  <button type="button" class="btn-primary" style="width:100%;" onclick="window.PH_NEW.openActorConnectModal(${idx})">Send Connection Request</button>
                </div>
              </div>
            `).join('')}
          </div>
        ` : `<div class="ph-card" style="text-align:center;color:#6B7280;padding:34px;">No actor profiles match your filters.</div>`}
      ` : renderActorPipeline(st.actorTab === 'confirmed')}
    `;
  }

  function renderActorPipeline(onlyConfirmed) {
    const list = onlyConfirmed ? st.actorConnections.filter(c => c.status === 'HIRED') : st.actorConnections;
    if (!list.length) {
      return `<div class="ph-card" style="text-align:center;color:#6B7280;padding:34px;">${onlyConfirmed ? 'No confirmed actors yet. Hire an actor after reviewing their audition.' : 'No connection requests sent yet.'}</div>`;
    }
    return list.map(c => `
      <div class="ph-card">
        <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:12px;">
          <div style="flex:1;min-width:250px;">
            <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
              <strong style="font-size:1rem;">${esc(c.actorName)}</strong>
              <span class="ph-pill ${statusPill(c.status)}">${esc(c.status.replace(/_/g, ' '))}</span>
              <span class="ph-pill ph-pill-blue">${esc(c.roleName)}${c.projectTitle ? ' · ' + esc(c.projectTitle) : ''}</span>
            </div>
            <div style="margin-top:4px;font-size:0.8rem;color:#6B7280;">
              ${esc(c.actorCategory || '')}${c.actorAge ? ' · ' + c.actorAge + ' yrs' : ''}${c.actorCity ? ' · ' + esc(c.actorCity) : ''}${c.actorLanguages ? ' · ' + esc(c.actorLanguages) : ''}
            </div>
            ${c.auditionDateTime || c.auditionMode ? `
              <div style="margin-top:8px;padding:9px 12px;border-radius:9px;background:#F9FAFB;border:1px solid #E5E7EB;font-size:0.81rem;">
                <strong>Audition:</strong> ${esc(c.auditionMode === 'STUDIO_SLOT' ? 'Studio Slot' : 'Online Split-Screen')}
                ${c.auditionDateTime ? ' · ' + esc(fmtDate(c.auditionDateTime)) : ''}
                ${c.auditionLocationOrLink ? `<div><strong>Venue / Link:</strong> ${esc(c.auditionLocationOrLink)}</div>` : ''}
                ${c.scriptInstructions ? `<div><strong>Script Instructions:</strong> ${esc(c.scriptInstructions)}</div>` : ''}
              </div>
            ` : ''}
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            ${['ACCEPTED', 'AUDITION_SCHEDULED'].includes(c.status) ? `
              <button type="button" class="ph-btn-outline" onclick="window.PH_NEW.openScheduleAuditionModal(${c.id}, '${esc(c.actorName)}')">Schedule Audition</button>
            ` : ''}
            ${['ACCEPTED', 'AUDITION_SCHEDULED'].includes(c.status) ? `
              <button type="button" class="ph-btn-amber" onclick="window.PH_NEW.actorDecision(${c.id}, 'SHORTLIST')">Shortlist</button>
              <button type="button" class="ph-btn" onclick="window.PH_NEW.actorDecision(${c.id}, 'HIRE')">Hire</button>
            ` : ''}
            ${c.status === 'SHORTLISTED' ? `
              <button type="button" class="ph-btn" onclick="window.PH_NEW.actorDecision(${c.id}, 'HIRE')">Hire</button>
            ` : ''}
            ${c.status === 'HIRED' ? `<span class="ph-pill ph-pill-green">Confirmed Actor</span>` : ''}
          </div>
        </div>
      </div>
    `).join('');
  }

  // ==================== PUBLIC API ====================

  window.PH_NEW = {
    renderInvestorsFunding,
    renderStoryPitches,
    renderExploreActors,
    setInvTab(t) { st.invTab = t; renderInvestorsFunding(document.getElementById('ph-view-root')); },
    applyInvFilters() {
      st.invFilters.q = document.getElementById('ph-inv-q')?.value || '';
      st.invFilters.genre = document.getElementById('ph-inv-genre')?.value || '';
      st.invFilters.city = document.getElementById('ph-inv-city')?.value || '';
      st.invFilters.minTicket = document.getElementById('ph-inv-min')?.value || '';
      st.invFilters.maxTicket = document.getElementById('ph-inv-max')?.value || '';
      renderInvestorsFunding(document.getElementById('ph-view-root'));
    },
    openPitchInvestorModal(idx) {
      const inv = st.investors[idx];
      if (!inv) return;
      openModal(`
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
          <h3 style="margin:0;">Send Pitch / Connection Request</h3>${closeBtn()}
        </div>
        <div style="margin-bottom:12px;font-size:0.86rem;color:#374151;">To: <strong>${esc(inv.investorName)}</strong>${inv.firmName ? ' (' + esc(inv.firmName) + ')' : ''}</div>
        <form id="ph-inv-pitch-form" style="display:grid;gap:12px;">
          <div>
            <label class="ph-lbl">Link Movie Project</label>
            <select class="ph-select" name="productionProjectId">
              <option value="">General Studio Introduction</option>
              ${st.myProjects.map(p => `<option value="${p.id}">${esc(p.projectTitle || p.title)}</option>`).join('')}
            </select>
          </div>
          <div>
            <label class="ph-lbl">Pitch / Introduction Message</label>
            <textarea class="ph-textarea" rows="3" name="message" placeholder="Briefly describe your project and why you'd like to connect..."></textarea>
          </div>
          <div style="display:flex;justify-content:flex-end;gap:8px;">
            <button type="button" class="ph-btn-outline" onclick="document.getElementById('ph-modal-bg').classList.remove('open')">Cancel</button>
            <button type="submit" class="ph-btn">Send Request</button>
          </div>
        </form>
      `);
      document.getElementById('ph-inv-pitch-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const fd = new FormData(e.target);
        try {
          await api('/api/production-house/investor-connections', {
            method: 'POST',
            body: JSON.stringify({
              investorUserId: inv.investorUserId,
              productionProjectId: fd.get('productionProjectId') || null,
              message: fd.get('message') || ''
            })
          });
          closeModal();
          toast('Pitch connection request sent!');
          st.invTab = 'connections';
          renderInvestorsFunding(document.getElementById('ph-view-root'));
        } catch (err) { toast(err.message, true); }
      });
    },
    async respondInvConn(id, action) {
      const note = action === 'DECLINE' ? (prompt('Optional polite note:') || '') : '';
      try {
        await api(`/api/production-house/investor-connections/${id}/respond`, { method: 'POST', body: JSON.stringify({ action, note }) });
        toast(action === 'ACCEPT' ? 'Accepted! Chat is now unlocked.' : 'Request declined.');
        renderInvestorsFunding(document.getElementById('ph-view-root'));
      } catch (err) { toast(err.message, true); }
    },
    async completeInvConn(id) {
      if (!confirm('Mark this connection complete to proceed offline?')) return;
      try {
        await api(`/api/production-house/investor-connections/${id}/complete`, { method: 'POST' });
        toast('Marked as complete.');
        renderInvestorsFunding(document.getElementById('ph-view-root'));
      } catch (err) { toast(err.message, true); }
    },
    async openInvChat(id, partnerName, status) {
      const msgs = await api(`/api/production-house/investor-connections/${id}/messages`).catch(() => []);
      const writable = String(status).toUpperCase() === 'ACCEPTED';
      openModal(`
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
          <h3 style="margin:0;">Discussion with ${esc(partnerName)}</h3>${closeBtn()}
        </div>
        <div style="border:1px solid #E5E7EB;border-radius:10px;background:#F9FAFB;padding:12px;max-height:280px;overflow-y:auto;display:flex;flex-direction:column;gap:8px;">
          ${msgs.length ? msgs.map(m => `
            <div style="padding:8px 12px;border-radius:10px;max-width:82%;font-size:0.84rem;${m.senderRole === 'PRODUCTION_HOUSE' ? 'align-self:flex-end;background:#FEF2F2;border:1px solid rgba(139,26,26,0.22);' : 'background:#FFFFFF;border:1px solid #E5E7EB;'}">
              <div style="font-size:0.72rem;color:#6B7280;font-weight:600;">${esc(m.senderName || m.senderRole)}</div>
              <div>${esc(m.messageText)}</div>
            </div>
          `).join('') : '<div style="color:#6B7280;text-align:center;padding:16px;font-size:0.83rem;">No messages yet.</div>'}
        </div>
        ${writable ? `
          <form id="ph-inv-chat-form" style="display:flex;gap:8px;margin-top:12px;">
            <input class="ph-input" name="messageText" placeholder="Write a message..." required>
            <button type="submit" class="ph-btn">Send</button>
          </form>
        ` : `<div style="margin-top:10px;font-size:0.8rem;color:#6B7280;">Discussion completed (read-only).</div>`}
      `);
      document.getElementById('ph-inv-chat-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const text = e.target.querySelector('input[name="messageText"]')?.value?.trim();
        if (!text) return;
        try {
          await api(`/api/production-house/investor-connections/${id}/messages`, { method: 'POST', body: JSON.stringify({ messageText: text }) });
          window.PH_NEW.openInvChat(id, partnerName, status);
        } catch (err) { toast(err.message, true); }
      });
    },
    refreshStoryPitches() { renderStoryPitches(document.getElementById('ph-view-root')); },
    async respondPitch(id, action) {
      const declineNote = action === 'DECLINE' ? (prompt('Optional polite note for the writer:') || '') : '';
      try {
        await api(`/api/production-house/story-pitches/${id}/respond`, { method: 'POST', body: JSON.stringify({ action, declineNote }) });
        toast(action === 'ACCEPT' ? 'Accepted! Chat with the writer is now unlocked.' : 'Story pitch declined.');
        renderStoryPitches(document.getElementById('ph-view-root'));
      } catch (err) { toast(err.message, true); }
    },
    async openPitchChat(id, writerName, title) {
      const msgs = await api(`/api/production-house/story-pitches/${id}/messages`).catch(() => []);
      openModal(`
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
          <h3 style="margin:0;">${esc(title)} — ${esc(writerName)}</h3>${closeBtn()}
        </div>
        <div style="border:1px solid #E5E7EB;border-radius:10px;background:#F9FAFB;padding:12px;max-height:280px;overflow-y:auto;display:flex;flex-direction:column;gap:8px;">
          ${msgs.length ? msgs.map(m => `
            <div style="padding:8px 12px;border-radius:10px;max-width:82%;font-size:0.84rem;${m.senderRole === 'PRODUCTION_HOUSE' ? 'align-self:flex-end;background:#FEF2F2;border:1px solid rgba(139,26,26,0.22);' : 'background:#FFFFFF;border:1px solid #E5E7EB;'}">
              <div style="font-size:0.72rem;color:#6B7280;font-weight:600;">${esc(m.senderName || m.senderRole)}</div>
              <div>${esc(m.messageText)}</div>
            </div>
          `).join('') : '<div style="color:#6B7280;text-align:center;padding:16px;font-size:0.83rem;">No messages yet. Start the discussion with the writer.</div>'}
        </div>
        <form id="ph-pitch-chat-form" style="display:flex;gap:8px;margin-top:12px;">
          <input class="ph-input" name="messageText" placeholder="Write a message..." required>
          <button type="submit" class="ph-btn">Send</button>
        </form>
      `);
      document.getElementById('ph-pitch-chat-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const text = e.target.querySelector('input[name="messageText"]')?.value?.trim();
        if (!text) return;
        try {
          await api(`/api/production-house/story-pitches/${id}/messages`, { method: 'POST', body: JSON.stringify({ messageText: text }) });
          window.PH_NEW.openPitchChat(id, writerName, title);
        } catch (err) { toast(err.message, true); }
      });
    },
    setActorTab(t) { st.actorTab = t; renderExploreActors(document.getElementById('ph-view-root')); },
    applyActorFilters() {
      st.actorFilters.q = document.getElementById('act-f-q')?.value || '';
      st.actorFilters.roleType = document.getElementById('act-f-role')?.value || '';
      st.actorFilters.minAge = document.getElementById('act-f-minage')?.value || '';
      st.actorFilters.maxAge = document.getElementById('act-f-maxage')?.value || '';
      st.actorFilters.language = document.getElementById('act-f-lang')?.value || '';
      st.actorFilters.location = document.getElementById('act-f-loc')?.value || '';
      st.actorFilters.experience = document.getElementById('act-f-exp')?.value || '';
      st.actorFilters.verified = Boolean(document.getElementById('act-f-ver')?.checked);
      renderExploreActors(document.getElementById('ph-view-root'));
    },
    openActorConnectModal(idx) {
      const a = st.actors[idx];
      if (!a) return;
      openModal(`
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
          <h3 style="margin:0;">Send Connection Request</h3>${closeBtn()}
        </div>
        <div style="margin-bottom:12px;font-size:0.86rem;">Actor: <strong>${esc(a.fullName)}</strong> (${esc(a.category || 'Actor')})</div>
        <form id="ph-act-conn-form" style="display:grid;gap:12px;">
          <div>
            <label class="ph-lbl">Movie Project</label>
            <select class="ph-select" name="productionProjectId">
              <option value="">Select project (optional)</option>
              ${st.myProjects.map(p => `<option value="${p.id}">${esc(p.projectTitle || p.title)}</option>`).join('')}
            </select>
          </div>
          <div>
            <label class="ph-lbl">Target Role *</label>
            <input class="ph-input" name="roleName" placeholder="e.g. Lead Protagonist, Supporting Friend" required>
          </div>
          <div>
            <label class="ph-lbl">Short Message (optional)</label>
            <textarea class="ph-textarea" rows="3" name="message" placeholder="Share a quick note about the role..."></textarea>
          </div>
          <div style="display:flex;justify-content:flex-end;gap:8px;">
            <button type="button" class="ph-btn-outline" onclick="document.getElementById('ph-modal-bg').classList.remove('open')">Cancel</button>
            <button type="submit" class="ph-btn">Send Connection Request</button>
          </div>
        </form>
      `);
      document.getElementById('ph-act-conn-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const fd = new FormData(e.target);
        try {
          await api('/api/production-house/actor-connections', {
            method: 'POST',
            body: JSON.stringify({
              artistId: a.id,
              productionProjectId: fd.get('productionProjectId') || null,
              roleName: fd.get('roleName'),
              message: fd.get('message') || ''
            })
          });
          closeModal();
          toast('Connection request sent to ' + a.fullName);
          st.actorTab = 'pipeline';
          renderExploreActors(document.getElementById('ph-view-root'));
        } catch (err) { toast(err.message, true); }
      });
    },
    openScheduleAuditionModal(id, actorName) {
      openModal(`
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
          <h3 style="margin:0;">Schedule Audition — ${esc(actorName)}</h3>${closeBtn()}
        </div>
        <form id="ph-act-aud-form" style="display:grid;gap:12px;">
          <div>
            <label class="ph-lbl">Audition Format</label>
            <select class="ph-select" name="auditionMode">
              <option value="ONLINE_SPLIT_SCREEN">Online Split-Screen Audition</option>
              <option value="STUDIO_SLOT">Studio Slot</option>
            </select>
          </div>
          <div>
            <label class="ph-lbl">Date &amp; Time</label>
            <input type="datetime-local" class="ph-input" name="auditionDateTime" required>
          </div>
          <div>
            <label class="ph-lbl">Meeting Link or Studio Address</label>
            <input class="ph-input" name="auditionLocationOrLink" placeholder="https://... or Studio address">
          </div>
          <div>
            <label class="ph-lbl">Script / Audition Instructions</label>
            <textarea class="ph-textarea" rows="3" name="scriptInstructions" placeholder="Paste scene dialogue or instructions for the actor..."></textarea>
          </div>
          <div style="display:flex;justify-content:flex-end;gap:8px;">
            <button type="button" class="ph-btn-outline" onclick="document.getElementById('ph-modal-bg').classList.remove('open')">Cancel</button>
            <button type="submit" class="ph-btn">Send Audition Invite</button>
          </div>
        </form>
      `);
      document.getElementById('ph-act-aud-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const fd = new FormData(e.target);
        try {
          await api(`/api/production-house/actor-connections/${id}/audition`, {
            method: 'POST',
            body: JSON.stringify({
              auditionMode: fd.get('auditionMode'),
              auditionDateTime: fd.get('auditionDateTime'),
              auditionLocationOrLink: fd.get('auditionLocationOrLink'),
              scriptInstructions: fd.get('scriptInstructions')
            })
          });
          closeModal();
          toast('Audition scheduled and instructions sent!');
          renderExploreActors(document.getElementById('ph-view-root'));
        } catch (err) { toast(err.message, true); }
      });
    },
    async actorDecision(id, decision) {
      const label = decision === 'HIRE' ? 'hire this actor and move them to Confirmed Actors' : 'shortlist this actor';
      if (!confirm(`Confirm you want to ${label}?`)) return;
      try {
        await api(`/api/production-house/actor-connections/${id}/decision`, {
          method: 'POST',
          body: JSON.stringify({ decision })
        });
        toast(decision === 'HIRE' ? 'Actor hired and moved to Confirmed Actors!' : 'Actor shortlisted.');
        if (decision === 'HIRE') st.actorTab = 'confirmed';
        renderExploreActors(document.getElementById('ph-view-root'));
      } catch (err) { toast(err.message, true); }
    }
  };
})();
