(function () {
  'use strict';

  const state = {
    section: 'overview',
    overview: null,
    ph: null,
    castingCompanies: [],
    faceRequests: [],
    shortlisted: [],
    notifications: [],
    activeReqChatId: null,
    myProjects: [],
    projectFilter: 'ALL',
    invTab: 'projects',
    invProjects: [],
    invPitchProfile: null,
    invFundraisingReqs: [],
    invInvestors: [],
    invRequests: [],
    invDeals: [],
    invTransactions: [],
    invCapTable: null,
    invPayouts: []
  };

  function esc(v) {
    return window.EW ? EW.esc(v) : String(v ?? '').replace(/[&<>"']/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
  }
  function toast(msg, isErr) {
    if (window.EW?.toast) EW.toast(msg, isErr);
    else alert(msg);
  }
  async function api(url, opts) {
    if (window.EW?.api) return EW.api(url, opts);
    const res = await fetch(url, { credentials: 'same-origin', ...(opts || {}) });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.message || data.error || 'Request failed');
    return data;
  }
  function inr(v) {
    return '₹' + Number(v || 0).toLocaleString('en-IN');
  }
  function isApproved() {
    const ph = state.ph;
    return ph && String(ph.verificationStatus || '').toUpperCase() === 'APPROVED' && !ph.suspended;
  }
  function statusPillClass(st) {
    const s = String(st || '').toUpperCase();
    if (['APPROVED', 'SELECTED', 'ACCEPTED', 'COMPLETED', 'FUNDED', 'PAID_OUT'].includes(s)) return 'ph-pill-green';
    if (['REJECTED', 'SUSPENDED', 'DECLINED'].includes(s)) return 'ph-pill-red';
    if (['PROFILES_SHARED', 'AUDITIONS_IN_PROGRESS', 'UNDER_REVIEW', 'NDA_SIGNED'].includes(s)) return 'ph-pill-blue';
    return 'ph-pill-amber';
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
  document.getElementById('ph-modal-bg')?.addEventListener('click', (e) => {
    if (e.target.id === 'ph-modal-bg') closeModal();
  });

  // Mobile sidebar drawer
  const sidebar = document.getElementById('ph-sidebar');
  const backdrop = document.getElementById('ph-backdrop');
  function closeDrawer() { sidebar?.classList.remove('open'); backdrop?.classList.remove('open'); }
  document.getElementById('ph-menu-btn')?.addEventListener('click', () => {
    sidebar?.classList.toggle('open');
    backdrop?.classList.toggle('open');
  });
  backdrop?.addEventListener('click', closeDrawer);
  document.getElementById('ph-logout-btn')?.addEventListener('click', async () => {
    await fetch('/api/auth/logout', { method: 'POST', credentials: 'same-origin' }).catch(() => {});
    window.location.href = '/production-house-login.html';
  });

  document.querySelectorAll('.ph-nav-btn[data-sec]').forEach((btn) => {
    btn.addEventListener('click', () => switchSection(btn.dataset.sec));
  });

  async function refreshOverview() {
    const ov = await api('/api/production-house/overview');
    state.overview = ov;
    state.ph = ov.productionHouse || {};
    const ph = state.ph;
    const k = ov.kpis || {};
    const verified = isApproved();

    const hdrName = document.getElementById('hdr-ph-name');
    const hdrSub = document.getElementById('hdr-ph-sub');
    const hdrPill = document.getElementById('hdr-verify-pill');
    if (hdrName) hdrName.textContent = ph.companyName || 'Production House';
    if (hdrSub) hdrSub.textContent = `${ph.companyType || ''} · ${ph.city || ''}, ${ph.state || ''}`;
    if (hdrPill) {
      if (ph.suspended) {
        hdrPill.style.display = 'inline-flex';
        hdrPill.className = 'ph-verified-subtle';
        hdrPill.textContent = 'Suspended';
      } else if (ph.verifiedBadge || verified) {
        hdrPill.style.display = 'inline-flex';
        hdrPill.className = 'ph-verified-subtle is-verified';
        hdrPill.textContent = 'Verified';
      } else {
        const disp = String(ph.verificationStatus || 'PENDING').replace(/_/g, ' ');
        hdrPill.style.display = 'inline-flex';
        hdrPill.className = 'ph-verified-subtle';
        hdrPill.textContent = disp.charAt(0).toUpperCase() + disp.slice(1).toLowerCase();
      }
    }

    const reqCount = (ov.recentRequests || []).length;
    document.getElementById('badge-projects').textContent = k.myMovieProjects ?? 0;
    document.getElementById('badge-requests').textContent = k.activeProjects ?? reqCount ?? 0;
    document.getElementById('badge-shortlisted').textContent = k.shortlistedProfilesReceived ?? 0;
    document.getElementById('badge-confirmed').textContent = k.confirmedActors ?? 0;
    document.getElementById('badge-notifs').textContent = k.unreadNotifications ?? 0;
    document.getElementById('hdr-notif-cnt').textContent = k.unreadNotifications ?? 0;
    const lockProj = document.getElementById('nav-lock-proj');
    if (lockProj) lockProj.style.display = verified ? 'none' : 'inline-block';
    const lockReq = document.getElementById('nav-lock-req');
    if (lockReq) lockReq.style.display = verified ? 'none' : 'inline-block';
    const lockInv = document.getElementById('nav-lock-inv');
    if (lockInv) lockInv.style.display = verified ? 'none' : 'inline-block';
    const lockEv = document.getElementById('nav-lock-ev');
    if (lockEv) lockEv.style.display = verified ? 'none' : 'inline-block';
    const isMainPh = Boolean(ph.mainProductionHouse);
    const backAdmin = document.getElementById('hdr-back-admin');
    if (backAdmin) backAdmin.style.display = isMainPh ? 'inline-flex' : 'none';
    const navInv = document.getElementById('nav-main-ph-investors');
    if (navInv) navInv.style.display = isMainPh ? 'flex' : 'none';
    const navPipe = document.getElementById('nav-main-ph-pipeline');
    if (navPipe) navPipe.style.display = isMainPh ? 'flex' : 'none';
    document.querySelectorAll('[data-sec="subscription"], #ph-menu-subscription-item').forEach((el) => {
      el.style.display = isMainPh ? 'none' : '';
    });
    window.dispatchEvent(new CustomEvent('ph:overview-loaded', { detail: ov }));
  }

  async function switchSection(sec) {
    state.section = sec;
    const activeNavSec = sec === 'confirmed' ? 'shortlisted' : sec;
    document.querySelectorAll('.ph-nav-btn[data-sec]').forEach((b) => b.classList.toggle('active', b.dataset.sec === activeNavSec));
    if (['subscription', 'messages', 'notifications'].includes(sec) && typeof window.togglePhSidebarMore === 'function') {
      window.togglePhSidebarMore(true);
    }
    closeDrawer();
    const root = document.getElementById('ph-view-root');
    if (!root) return;
    root.innerHTML = '<div class="ph-card">Loading...</div>';
    try {
      await refreshOverview();
      const isMainPh = Boolean(state.ph?.mainProductionHouse);
      if (!isMainPh && window.PH_SUB?.fetchSummary) await window.PH_SUB.fetchSummary();
      if (sec === 'subscription') {
        if (isMainPh) {
          root.innerHTML = '<div class="ph-card"><strong>Owner Access:</strong> The Main Production House is owned by the platform Admin — no subscription pass is required.</div>';
        } else if (window.PH_SUB) {
          await window.PH_SUB.render(root);
        }
      }
      else if (sec === 'overview') await renderOverview(root);
      else if (sec === 'my-projects') await renderMyProjects(root);
      else if (sec === 'create-project') {
        if (!isMainPh && window.PH_SUB && !window.PH_SUB.hasActivePass()) {
          root.innerHTML = window.PH_SUB.buildLockBannerHtml();
        } else {
          await renderCreateProject(root);
        }
      }
      else if (sec === 'casting-companies') await renderCastingCompanies(root);
      else if (sec === 'create-request') {
        if (!isMainPh && window.PH_SUB && !window.PH_SUB.hasActivePass()) {
          root.innerHTML = window.PH_SUB.buildLockBannerHtml();
        } else {
          await renderCreateRequest(root);
        }
      }
      else if (sec === 'face-requests') await renderFaceRequests(root);
      else if (sec === 'investors-funding') {
        if (state.ph?.mainProductionHouse && window.PH_NEW) {
          await window.PH_NEW.renderInvestorsFunding(root);
        } else {
          root.innerHTML = '<div class="ph-card" style="color:#991B1B;"><strong>403 Access Restricted:</strong> Investor features are available exclusively to the Main Production House (Admin).</div>';
        }
      }
      else if (sec === 'deal-pipeline') {
        if (state.ph?.mainProductionHouse && window.ADM_MPH_DEALS) {
          root.innerHTML = '<div id="adm-main-ph-root"></div>';
          await window.ADM_MPH_DEALS.renderAdminDealsPanel();
        } else {
          root.innerHTML = '<div class="ph-card" style="color:#991B1B;"><strong>403 Access Restricted:</strong> Investor Deal Pipeline is available exclusively to the Main Production House (Admin).</div>';
        }
      }
      else if (sec === 'investments') {
        root.innerHTML = '<div class="ph-card" style="color:#991B1B;"><strong>403 Access Restricted:</strong> Investor features are available exclusively to the Main Production House (Admin).</div>';
      }
      else if (sec === 'story-pitches' && window.PH_NEW) await window.PH_NEW.renderStoryPitches(root);
      else if (sec === 'explore-actors' && window.PH_NEW) await window.PH_NEW.renderExploreActors(root);
      else if (sec === 'shortlisted') await renderShortlisted(root, false);
      else if (sec === 'confirmed') await renderShortlisted(root, true);
      else if (sec === 'production-schedule') await renderPcSchedule(root);
      else if (sec === 'budget') await renderPcBudget(root);
      else if (sec === 'cast-board') await renderPcCastBoard(root);
      else if (sec === 'brand-promotions' && window.EW_BPH_PH) window.EW_BPH_PH.render(root);
      else if (sec === 'movie-promotions') await renderPcMoviePromotions(root);
      else if (sec === 'movies-reels') await renderPcMoviesReels(root);
      else if (sec === 'transaction-history' && window.PH_FINANCE) await window.PH_FINANCE.renderTransactionHistory(root);
      else if (sec === 'event-coordination' && window.EW_CASTING_MODULES) {
        configureSharedCoordModules();
        await window.EW_CASTING_MODULES.renderEventCoordination();
      }
      else if (sec === 'messages') await renderMessages(root);
      else if (sec === 'notifications') await renderNotifications(root);
    } catch (err) {
      root.innerHTML = `<div class="ph-card" style="border-color:rgba(248,113,113,0.45);color:#fecaca;"><strong>Error:</strong> ${esc(err.message)}</div>`;
    }
  }

  // ==================== MOVED SUB-MODULES (STRICTLY SCOPED TO PRODUCTION COMPANY) ====================
  async function renderPcSchedule(root) {
    const [data, contacts, offers] = await Promise.all([
      api('/api/production-house/tools/schedule'),
      api('/api/ph/contact-release/released-contacts').catch(() => []),
      api('/api/ph/contact-release/offers').catch(() => [])
    ]);
    const projs = data.projects || [];
    const items = data.items || [];
    const actorsWithOffers = (contacts || []).map(c => {
      const accepted = (offers || []).find(o => Number(o.shortlistedProfileId) === Number(c.shortlistedProfileId) && o.status === 'ACCEPTED');
      return { ...c, acceptedOfferId: accepted ? accepted.id : null };
    });
    const selectableActors = actorsWithOffers.filter(a => a.acceptedOfferId != null);
    root.innerHTML = `
      <div class="ph-card">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:6px;">
          <h2 style="margin:0;">Production Schedule</h2>
          <button type="button" class="ph-btn-outline" onclick="window.PH.switchSection('my-actors')">&larr; Back to My Actors</button>
        </div>
        <p style="margin:0 0 14px;font-size:0.84rem;color:#94a3b8;">Manage shoot dates, call times, locations, and scenes — and optionally send the call sheet directly to selected actors from My Actors.</p>
        <form id="pc-sched-form" class="ph-grid-3" style="margin-bottom:14px;">
          <div><label class="ph-lbl">Project</label><select name="projectId" class="ph-select" required>${projs.map(p => `<option value="${p.id}">${esc(p.projectTitle)}</option>`).join('')}</select></div>
          <div><label class="ph-lbl">Shoot Date</label><input type="date" name="scheduleDate" class="ph-input" required></div>
          <div><label class="ph-lbl">Scene Title</label><input name="sceneTitle" class="ph-input" placeholder="e.g., Climax Scene" required></div>
          <div><label class="ph-lbl">Location</label><input name="locationName" class="ph-input" placeholder="City / Studio" required></div>
          <div><label class="ph-lbl">Call Time</label><input name="callTime" class="ph-input" value="07:00 AM"></div>
          <div><label class="ph-lbl">Wrap Time</label><input name="wrapTime" class="ph-input" value="07:00 PM"></div>
          <div class="ph-sched-pick-box" style="grid-column:1/-1;">
            <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:8px;">
              <label class="ph-lbl" style="margin:0;color:#4a1414;">🎭 Send Call Sheet to My Actors (Optional)</label>
              ${selectableActors.length ? `
                <div style="display:flex;gap:6px;">
                  <button type="button" class="ph-btn-outline" style="padding:4px 10px;font-size:0.74rem;" onclick="document.querySelectorAll('.pc-sched-actor-cb').forEach(cb=>cb.checked=true)">Select All (${selectableActors.length})</button>
                  <button type="button" class="ph-btn-outline" style="padding:4px 10px;font-size:0.74rem;" onclick="document.querySelectorAll('.pc-sched-actor-cb').forEach(cb=>cb.checked=false)">Clear</button>
                </div>` : ''}
            </div>
            ${selectableActors.length ? `
              <div style="display:grid;grid-template-columns:repeat(auto-fill,minmax(220px,1fr));gap:8px;">
                ${selectableActors.map(a => `
                  <label class="ph-sched-actor-item">
                    <input type="checkbox" class="pc-sched-actor-cb" value="${a.acceptedOfferId}" data-actor-name="${esc(a.actorName)}">
                    <span><strong>${esc(a.actorName)}</strong><br><span style="font-size:0.73rem;color:#6e5250;">${esc(a.projectName || '')} · ${esc(a.characterName || 'Role')}</span></span>
                  </label>`).join('')}
              </div>`
              : `<div style="font-size:0.8rem;color:#6e5250;">No actors with an accepted offer yet. Once an actor accepts an offer in <strong>My Actors (Contacts)</strong>, they will appear here to receive call sheets.</div>`}
          </div>
          <div style="grid-column:1/-1;"><button type="submit" class="ph-btn" ${projs.length ? '' : 'disabled'}>📤 Post Schedule</button></div>
        </form>
        <div style="display:grid;gap:8px;">
          ${items.length ? items.map(s => `
            <div style="padding:10px 12px;border:1px solid rgba(255,255,255,0.1);border-radius:10px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;align-items:center;">
              <div><strong>${esc(s.sceneTitle)}</strong> · ${esc(s.projectTitle)} <div style="font-size:0.78rem;color:#94a3b8;">${esc(s.scheduleDate || '')} · ${esc(s.callTime)} - ${esc(s.wrapTime)} · ${esc(s.locationName)}</div></div>
              <div style="display:flex;gap:8px;align-items:center;"><span class="ph-pill ph-pill-blue">${esc(s.status)}</span><button type="button" class="ph-btn-danger" onclick="window.PH.deleteToolItem('schedule', ${s.id})">Delete</button></div>
            </div>`).join('') : '<p style="margin:0;color:#94a3b8;">No shoot schedule items yet.</p>'}
        </div>
      </div>`;
    document.getElementById('pc-sched-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = Object.fromEntries(new FormData(e.target).entries());
      const checked = Array.from(document.querySelectorAll('.pc-sched-actor-cb:checked'));
      if (!checked.length) {
        await api('/api/production-house/tools/schedule', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(fd) });
        toast('Schedule posted!');
        await switchSection('production-schedule');
        return;
      }
      let sentCount = 0;
      let skippedMsgs = [];
      for (const cb of checked) {
        try {
          await api('/api/ph/contact-release/schedules', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              offerLetterId: Number(cb.value),
              shootDate: fd.scheduleDate,
              callTime: fd.callTime || '07:00 AM',
              location: fd.locationName,
              notes: fd.sceneTitle ? `Scene: ${fd.sceneTitle}` : ''
            })
          });
          sentCount++;
        } catch (err) {
          skippedMsgs.push(`${cb.dataset.actorName}: ${err.message}`);
        }
      }
      if (sentCount > 0) toast(`Schedule posted & sent to ${sentCount} actor(s) for confirmation!`);
      if (skippedMsgs.length) toast(`Note: ${skippedMsgs.join(' | ')}`, true);
      await switchSection('production-schedule');
    });
  }

  async function renderPcBudget(root) {
    const data = await api('/api/production-house/tools/budget');
    const projs = data.projects || [];
    const items = data.items || [];
    const totalAlloc = items.reduce((a, b) => a + Number(b.allocatedAmount || 0), 0);
    const totalSpent = items.reduce((a, b) => a + Number(b.spentAmount || 0), 0);
    root.innerHTML = `
      <div class="ph-card">
        <h2 style="margin:0 0 6px;">Project Budget Management</h2>
        <p style="margin:0 0 12px;font-size:0.84rem;color:#94a3b8;">Allocated: <strong>${inr(totalAlloc)}</strong> · Spent: <strong>${inr(totalSpent)}</strong></p>
        <form id="pc-budget-form" class="ph-grid-3" style="margin-bottom:14px;">
          <div><label class="ph-lbl">Project</label><select name="projectId" class="ph-select" required>${projs.map(p => `<option value="${p.id}">${esc(p.projectTitle)}</option>`).join('')}</select></div>
          <div><label class="ph-lbl">Category</label><select name="category" class="ph-select"><option>Cast</option><option>Crew</option><option>Locations</option><option>Equipment</option><option>Post-Production</option><option>Marketing</option></select></div>
          <div><label class="ph-lbl">Line Item</label><input name="lineItemTitle" class="ph-input" required placeholder="e.g., Camera Unit"></div>
          <div><label class="ph-lbl">Allocated (INR)</label><input type="number" step="0.01" name="allocatedAmount" class="ph-input" required></div>
          <div><label class="ph-lbl">Spent (INR)</label><input type="number" step="0.01" name="spentAmount" class="ph-input" value="0"></div>
          <div style="display:flex;align-items:flex-end;"><button type="submit" class="ph-btn" ${projs.length ? '' : 'disabled'}>+ Add Budget Line</button></div>
        </form>
        <div style="display:grid;gap:8px;">
          ${items.length ? items.map(b => `
            <div style="padding:10px 12px;border:1px solid rgba(255,255,255,0.1);border-radius:10px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;align-items:center;">
              <div><strong>${esc(b.lineItemTitle)}</strong> (${esc(b.category)}) · ${esc(b.projectTitle)}<div style="font-size:0.78rem;color:#94a3b8;">Allocated: ${inr(b.allocatedAmount)} · Spent: ${inr(b.spentAmount)}</div></div>
              <button type="button" class="ph-btn-danger" onclick="window.PH.deleteToolItem('budget', ${b.id})">Delete</button>
            </div>`).join('') : '<p style="margin:0;color:#94a3b8;">No budget line items yet.</p>'}
        </div>
      </div>`;
    document.getElementById('pc-budget-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = Object.fromEntries(new FormData(e.target).entries());
      await api('/api/production-house/tools/budget', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(fd) });
      toast('Budget line added');
      await switchSection('budget');
    });
  }

  async function renderPcCastBoard(root) {
    const data = await api('/api/production-house/tools/cast-board');
    const projs = data.projects || [];
    const roles = data.roles || [];
    root.innerHTML = `
      <div class="ph-card">
        <h2 style="margin:0 0 6px;">Cast Board (Roles)</h2>
        <p style="margin:0 0 14px;font-size:0.84rem;color:#94a3b8;">Define character requirements feeding your Face Requests and public Casting Calls.</p>
        <form id="pc-role-form" class="ph-grid-3" style="margin-bottom:14px;">
          <div><label class="ph-lbl">Project</label><select name="projectId" class="ph-select" required>${projs.map(p => `<option value="${p.id}">${esc(p.projectTitle)}</option>`).join('')}</select></div>
          <div><label class="ph-lbl">Character Name</label><input name="characterName" class="ph-input" required></div>
          <div><label class="ph-lbl">Gender</label><select name="gender" class="ph-select"><option>Any</option><option>Male</option><option>Female</option></select></div>
          <div><label class="ph-lbl">Age Min</label><input type="number" name="ageMin" class="ph-input" value="18"></div>
          <div><label class="ph-lbl">Age Max</label><input type="number" name="ageMax" class="ph-input" value="40"></div>
          <div><label class="ph-lbl">Languages</label><input name="languagesRequired" class="ph-input" placeholder="Hindi, Kannada"></div>
          <div style="grid-column:1/-1;"><button type="submit" class="ph-btn" ${projs.length ? '' : 'disabled'}>+ Add Character Role</button></div>
        </form>
        <div style="display:grid;gap:8px;">
          ${roles.length ? roles.map(r => `
            <div style="padding:10px 12px;border:1px solid rgba(255,255,255,0.1);border-radius:10px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;align-items:center;">
              <div><strong>${esc(r.characterName)}</strong> · ${esc(r.projectTitle)}<div style="font-size:0.78rem;color:#94a3b8;">${esc(r.gender)}, Age ${r.ageMin}-${r.ageMax} · ${esc(r.languagesRequired || 'Any')}</div></div>
              <span class="ph-pill ph-pill-green">${esc(r.status || 'OPEN')}</span>
            </div>`).join('') : '<p style="margin:0;color:#94a3b8;">No roles added yet.</p>'}
        </div>
      </div>`;
    document.getElementById('pc-role-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = Object.fromEntries(new FormData(e.target).entries());
      await api('/api/production-house/tools/cast-board', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(fd) });
      toast('Role added to Cast Board');
      await switchSection('cast-board');
    });
  }

  async function renderPcMoviePromotions(root) {
    if (window.EW_AUTO_PROMO && typeof window.EW_AUTO_PROMO.renderProductionHouse === 'function') {
      await window.EW_AUTO_PROMO.renderProductionHouse(root);
      return;
    }
    const data = await api('/api/production-house/tools/movie-promotions');
    const projs = data.projects || [];
    const camps = data.campaigns || [];
    root.innerHTML = `
      <div class="ph-card">
        <h2 style="margin:0 0 6px;">Movie Promotion / Influencer</h2>
        <p style="margin:0 0 14px;font-size:0.84rem;color:#94a3b8;">Launch influencer promotion campaigns exclusively for your Production Company movies.</p>
        <form id="pc-promo-form" class="ph-grid-3" style="margin-bottom:14px;">
          <div><label class="ph-lbl">Project</label><select name="projectId" class="ph-select">${projs.map(p => `<option value="${p.id}">${esc(p.projectTitle)}</option>`).join('')}</select></div>
          <div><label class="ph-lbl">Movie / Campaign Title</label><input name="movieTitle" class="ph-input" required></div>
          <div><label class="ph-lbl">Deliverable</label><select name="deliverableType" class="ph-select"><option>Instagram Reel</option><option>YouTube Short</option><option>Trailer Reaction</option><option>Story Shoutout</option></select></div>
          <div><label class="ph-lbl">Budget / Influencer (INR)</label><input type="number" name="budgetPerInfluencer" class="ph-input" value="15000"></div>
          <div><label class="ph-lbl">Language</label><input name="targetLanguage" class="ph-input" value="Hindi"></div>
          <div><label class="ph-lbl">Region</label><input name="targetRegion" class="ph-input" value="Pan India"></div>
          <div style="grid-column:1/-1;"><button type="submit" class="ph-btn">+ Create Promotion Campaign</button></div>
        </form>
        <div style="display:grid;gap:8px;">
          ${camps.length ? camps.map(c => `
            <div style="padding:10px 12px;border:1px solid rgba(255,255,255,0.1);border-radius:10px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;align-items:center;">
              <div><strong>${esc(c.movieTitle)}</strong> (${esc(c.campaignCode)})<div style="font-size:0.78rem;color:#94a3b8;">${esc(c.deliverableType)} · ${inr(c.budgetPerInfluencer)} · ${esc(c.targetLanguage)}</div></div>
              <span class="ph-pill ph-pill-green">${esc(c.status)}</span>
            </div>`).join('') : '<p style="margin:0;color:#94a3b8;">No promotion campaigns yet.</p>'}
        </div>
      </div>`;
    document.getElementById('pc-promo-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = Object.fromEntries(new FormData(e.target).entries());
      await api('/api/production-house/tools/movie-promotions', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(fd) });
      toast('Promotion campaign created');
      await switchSection('movie-promotions');
    });
  }

  async function renderPcMoviesReels(root) {
    const reels = (await api('/api/production-house/tools/movies-reels')) || [];
    const fmtSize = (bytes) => {
      const b = Number(bytes || 0);
      if (!b) return '';
      if (b >= 1024 * 1024 * 1024) return (b / (1024 * 1024 * 1024)).toFixed(2) + ' GB';
      return (b / (1024 * 1024)).toFixed(1) + ' MB';
    };
    root.innerHTML = `
      <div class="ph-card">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:14px;">
          <div>
            <h2 style="margin:0 0 3px;">Movies &amp; Reels (${reels.length})</h2>
            <p style="margin:0;font-size:0.84rem;color:#6B7280;">Upload full movies, trailers, teasers, or showreels with details about your movie.</p>
          </div>
          <button type="button" id="pc-reel-toggle-btn" class="ph-btn" onclick="const f=document.getElementById('pc-reel-form');const open=f.style.display==='none';f.style.display=open?'grid':'none';this.textContent=open?'Hide Form':'+ Add Movie / Reel';">+ Add Movie / Reel</button>
        </div>
        <form id="pc-reel-form" class="ph-grid-2" style="display:none;margin-bottom:16px;padding:16px;border:1px solid #E5E7EB;border-radius:12px;background:#F9FAFB;">
          <div>
            <label class="ph-lbl">Movie / Reel Title *</label>
            <input name="title" class="ph-input" required placeholder="e.g. Official Full Movie / Teaser">
          </div>
          <div>
            <label class="ph-lbl">Category</label>
            <select name="category" class="ph-select">
              <option value="Full Movie">Full Movie</option>
              <option value="Trailer">Trailer</option>
              <option value="Teaser">Teaser</option>
              <option value="Showreel">Showreel</option>
              <option value="Behind The Scenes">Behind The Scenes</option>
            </select>
          </div>
          <div>
            <label class="ph-lbl">Release Year (Optional)</label>
            <input name="releaseYear" type="number" min="1900" max="2035" class="ph-input" placeholder="e.g. 2026">
          </div>
          <div>
            <label class="ph-lbl">Genre (Optional)</label>
            <input name="genre" class="ph-input" placeholder="e.g. Action, Drama, Thriller">
          </div>
          <div>
            <label class="ph-lbl">Upload Large Movie / Video File (MP4, MOV, MKV, WebM — up to 1.5 GB)</label>
            <input id="pc-reel-video-file" name="videoFile" type="file" accept="video/*,.mp4,.mov,.mkv,.webm,.avi" class="ph-input">
          </div>
          <div>
            <label class="ph-lbl">OR Video URL (Optional if file uploaded)</label>
            <input name="videoUrl" class="ph-input" placeholder="https://youtube.com/... or direct link">
          </div>
          <div style="grid-column:1/-1;">
            <label class="ph-lbl">Poster / Thumbnail Image (Optional)</label>
            <input name="posterFile" type="file" accept="image/*" class="ph-input">
          </div>
          <div style="grid-column:1/-1;">
            <label class="ph-lbl">About Movie / Description *</label>
            <textarea name="description" class="ph-textarea" rows="3" required placeholder="Write about the movie storyline, cast, director, language, runtime, and highlights..."></textarea>
          </div>
          <div id="pc-reel-progress-wrap" style="display:none;grid-column:1/-1;">
            <div style="display:flex;justify-content:space-between;font-size:0.78rem;color:#374151;margin-bottom:4px;">
              <span id="pc-reel-progress-text">Uploading...</span>
              <span id="pc-reel-progress-pct">0%</span>
            </div>
            <div style="width:100%;height:8px;background:#E5E7EB;border-radius:999px;overflow:hidden;">
              <div id="pc-reel-progress-bar" style="width:0%;height:100%;background:#8B1A1A;transition:width 0.15s ease;"></div>
            </div>
          </div>
          <div style="grid-column:1/-1;display:flex;justify-content:flex-end;gap:8px;">
            <button type="button" class="ph-btn-outline" onclick="document.getElementById('pc-reel-form').style.display='none';document.getElementById('pc-reel-toggle-btn').textContent='+ Add Movie / Reel';">Cancel</button>
            <button type="submit" id="pc-reel-submit-btn" class="ph-btn">+ Upload / Add Movie &amp; Reel</button>
          </div>
        </form>
        <div style="display:grid;gap:10px;">
          ${reels.length ? reels.map(r => `
            <div style="padding:12px 14px;border:1px solid #E5E7EB;border-radius:12px;background:#FFFFFF;display:flex;justify-content:space-between;flex-wrap:wrap;gap:12px;align-items:flex-start;">
              <div style="display:flex;gap:12px;align-items:flex-start;flex:1;min-width:240px;">
                ${r.posterUrl ? `<img src="${esc(r.posterUrl)}" alt="${esc(r.title)}" style="width:72px;height:96px;border-radius:8px;object-fit:cover;border:1px solid #E5E7EB;flex-shrink:0;">` : ''}
                <div style="flex:1;min-width:0;">
                  <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                    <strong style="font-size:0.96rem;color:#111827;">${esc(r.title)}</strong>
                    <span class="ph-pill ph-pill-blue">${esc(r.category || 'Movie')}</span>
                    ${r.releaseYear ? `<span class="ph-pill">${esc(r.releaseYear)}</span>` : ''}
                    ${r.genre ? `<span class="ph-pill">${esc(r.genre)}</span>` : ''}
                    ${r.fileSizeBytes ? `<span class="ph-pill ph-pill-green">${fmtSize(r.fileSizeBytes)}</span>` : ''}
                  </div>
                  ${r.description ? `<p style="margin:6px 0;font-size:0.83rem;color:#374151;line-height:1.5;">${esc(r.description)}</p>` : ''}
                  ${r.uploadedFile && r.videoUrl
                    ? `<video controls preload="metadata" style="width:100%;max-width:420px;max-height:240px;border-radius:8px;margin-top:6px;background:#111827;" src="${esc(r.videoUrl)}"></video>`
                    : `<div style="font-size:0.8rem;margin-top:4px;"><a href="${esc(r.videoUrl)}" target="_blank" rel="noopener noreferrer" style="color:#8B1A1A;font-weight:600;">${esc(r.videoUrl)} ↗</a></div>`}
                </div>
              </div>
              <button type="button" class="ph-btn-danger" onclick="window.PH.deleteMovieReel('${esc(r.id)}')">Delete</button>
            </div>`).join('') : '<p style="margin:0;color:#6B7280;font-size:0.85rem;">No movies or reels added yet.</p>'}
        </div>
      </div>`;

    document.getElementById('pc-reel-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const form = e.target;
      const fd = new FormData(form);
      const videoFile = fd.get('videoFile');
      const hasFile = videoFile && videoFile.size > 0;
      const videoUrl = String(fd.get('videoUrl') || '').trim();
      if (!hasFile && !videoUrl) {
        toast('Please upload a movie/video file or enter a Video URL.', true);
        return;
      }

      const btn = document.getElementById('pc-reel-submit-btn');
      const pWrap = document.getElementById('pc-reel-progress-wrap');
      const pBar = document.getElementById('pc-reel-progress-bar');
      const pPct = document.getElementById('pc-reel-progress-pct');
      const pTxt = document.getElementById('pc-reel-progress-text');

      if (btn) { btn.disabled = true; btn.textContent = hasFile ? 'Uploading...' : 'Saving...'; }
      if (pWrap && hasFile) pWrap.style.display = 'block';

      try {
        await new Promise((resolve, reject) => {
          const xhr = new XMLHttpRequest();
          xhr.open('POST', '/api/production-house/tools/movies-reels/upload', true);
          xhr.withCredentials = true;
          xhr.upload.onprogress = (ev) => {
            if (!ev.lengthComputable) return;
            const pct = Math.round((ev.loaded / ev.total) * 100);
            if (pBar) pBar.style.width = pct + '%';
            if (pPct) pPct.textContent = pct + '%';
            if (pTxt) pTxt.textContent = `Uploading ${(ev.loaded / (1024 * 1024)).toFixed(1)} MB / ${(ev.total / (1024 * 1024)).toFixed(1)} MB`;
          };
          xhr.onload = () => {
            if (xhr.status >= 200 && xhr.status < 300) resolve();
            else {
              let msg = 'Upload failed';
              try { msg = JSON.parse(xhr.responseText)?.message || msg; } catch (_) {}
              reject(new Error(msg));
            }
          };
          xhr.onerror = () => reject(new Error('Network error while uploading movie file.'));
          xhr.send(fd);
        });
        toast('Movie / reel saved successfully!');
        await switchSection('movies-reels');
      } catch (err) {
        toast(err.message || 'Failed to upload movie.', true);
        if (btn) { btn.disabled = false; btn.textContent = '+ Upload / Add Movie & Reel'; }
        if (pWrap) pWrap.style.display = 'none';
      }
    });
  }

  window.PH = window.PH || {};
  window.PH.deleteToolItem = async (tool, id) => {
    await api(`/api/production-house/tools/${tool}/${id}`, { method: 'DELETE' });
    toast('Deleted');
    await switchSection(tool === 'schedule' ? 'production-schedule' : 'budget');
  };
  window.PH.deleteMovieReel = async (itemId) => {
    await api(`/api/production-house/tools/movies-reels/${encodeURIComponent(itemId)}`, { method: 'DELETE' });
    toast('Removed');
    await switchSection('movies-reels');
  };

  window.closeArtistModal = () => {
    document.getElementById('artist-modal')?.classList.remove('open');
  };
  document.getElementById('artist-modal')?.addEventListener('click', (e) => {
    if (e.target && e.target.id === 'artist-modal') window.closeArtistModal();
  });

  if (!window.EW_OPS) {
    window.EW_OPS = {
      opBadge: (val) => {
        const v = String(val || '').toLowerCase();
        if (['selected', 'completed', 'signed', 'confirmed', 'offer_accepted', 'reimbursed', 'verified', 'accepted', 'committed', 'paid'].includes(v)) return 'badge-approved';
        if (['cancelled', 'terminated', 'closed', 'declined', 'rejected', 'offer_declined'].includes(v)) return 'badge-rejected';
        return 'badge-pending';
      }
    };
  }

  function configureSharedCoordModules() {
    if (!window.EW_CASTING_MODULES?.configure) return;
    window.EW_CASTING_MODULES.configure({
      containerId: 'ph-view-root',
      apiPrefix: '/api/production-house',
      projectsUrl: '/api/production-house/projects',
      topBannerHtml: () => (!isApproved() ? renderVerificationBanner() : ''),
      requireApproved: () => isApproved()
    });
  }

  function renderVerificationBanner() {
    const ph = state.ph || {};
    const st = String(ph.verificationStatus || 'PENDING').toUpperCase();
    if (ph.suspended) {
      return `<div class="ph-card" style="border-color:rgba(248,113,113,0.55);background:rgba(127,29,29,0.35);">
        <h3 style="margin:0 0 6px;color:#fecaca;">Account Suspended</h3>
        <p style="margin:0;font-size:0.88rem;">Your Production House account is currently suspended. Reason: ${esc(ph.rejectionReason || ph.adminNote || 'Contact support.')}</p>
      </div>`;
    }
    if (st === 'APPROVED') {
      return '';
    }
    if (st === 'REJECTED' || st === 'NEED_MORE_INFO') {
      const isNeedInfo = st === 'NEED_MORE_INFO';
      return `<div class="ph-card" style="border-color:#FCD34D !important;background:#FFFBEB !important;">
        <span class="ph-pill ${isNeedInfo ? 'ph-pill-amber' : 'ph-pill-red'}">${isNeedInfo ? 'More Info Required' : 'Application Rejected'}</span>
        <h3 style="margin:8px 0 4px;">${isNeedInfo ? 'Admin Requested Additional Details' : 'Verification Rejected — Edit &amp; Resubmit'}</h3>
        <p style="margin:0 0 10px;font-size:0.86rem;color:#374151;"><strong>Admin Note / Reason:</strong> ${esc(ph.rejectionReason || ph.adminNote || 'Please review your company documents and proof of work.')}</p>
        <p style="margin:0 0 12px;font-size:0.82rem;color:#6B7280;">Face Request creation remains locked until Admin approves your updated application.</p>
        <button type="button" class="ph-btn" onclick="window.PH.openResubmitModal()">Edit Details &amp; Resubmit Application</button>
      </div>`;
    }
    return `<div class="ph-card" style="border-color:#FDE68A !important;background:#FFFBEB !important;">
      <span class="ph-pill ph-pill-amber">${esc(st.replace(/_/g, ' '))}</span>
      <h3 style="margin:8px 0 4px;">Verification in Progress</h3>
      <p style="margin:0 0 10px;font-size:0.85rem;color:#374151;">Our Admin team is verifying your registration documents and project links. While verification is pending, you can browse verified Casting Companies, but <strong>Create Face Request</strong> is locked until approval.</p>
      <button type="button" class="ph-btn-outline" onclick="window.PH.openResubmitModal()">Update Submitted Details</button>
    </div>`;
  }

  function renderOverview(root) {
    const ov = state.overview || {};
    const k = ov.kpis || {};
    const ph = state.ph || {};
    const recent = ov.recentRequests || [];
    const pinIcon = `<svg style="width:14px;height:14px;flex-shrink:0;color:#6B7280;" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"></path><circle cx="12" cy="10" r="3"></circle></svg>`;
    const plusIcon = `<svg style="width:15px;height:15px;flex-shrink:0;" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><line x1="12" y1="5" x2="12" y2="19"></line><line x1="5" y1="12" x2="19" y2="12"></line></svg>`;
    const eyeIcon = `<svg style="width:12px;height:12px;flex-shrink:0;" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"></path><circle cx="12" cy="12" r="3"></circle></svg>`;
    const clockIcon = `<svg style="width:12px;height:12px;flex-shrink:0;" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="10"></circle><polyline points="12 6 12 12 16 14"></polyline></svg>`;

    root.innerHTML = `
      ${renderVerificationBanner()}

      <!-- Clean Overview Profile Card -->
      <div class="ph-card" style="padding:24px;">
        <div style="display:flex;gap:20px;align-items:center;justify-content:space-between;flex-wrap:wrap;">
          <div style="display:flex;gap:18px;align-items:center;flex-wrap:wrap;min-width:260px;flex:1;">
            <img src="${esc(ph.logoUrl || '/images/studio-galaxy-stage.jpg')}" alt="${esc(ph.companyName || 'Company Logo')}" style="width:76px;height:76px;border-radius:14px;object-fit:cover;border:1px solid #E5E7EB;background:#F3F4F6;flex-shrink:0;">
            <div style="min-width:200px;flex:1;">
              <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap;">
                <h1 style="margin:0;font-size:1.45rem;font-weight:700;color:#111827;letter-spacing:-0.01em;">${esc(ph.companyName || 'Production House')}</h1>
                ${ph.verifiedBadge || isApproved()
                  ? '<span class="ph-verified-subtle is-verified">Verified</span>'
                  : `<span class="ph-verified-subtle">${esc((ph.verificationStatus || 'PENDING').replace(/_/g, ' '))}</span>`}
              </div>
              <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;font-size:0.86rem;color:#6B7280;margin:5px 0 12px;">
                <span>${esc(ph.companyType || 'Production House')}</span>
                <span>&middot;</span>
                <span style="display:inline-flex;align-items:center;gap:4px;">${pinIcon} ${esc(ph.city || '')}${ph.state ? ', ' + esc(ph.state) : ''}</span>
              </div>
              <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;font-size:0.82rem;">
                <button type="button" onclick="window.PH.openFollowersModal('followers')" style="background:#F9FAFB;border:1px solid #E5E7EB;border-radius:8px;padding:4px 11px;color:#374151;cursor:pointer;font-weight:500;">
                  <strong style="color:#111827;">${Number(ph.followersCount ?? 0)}</strong> Followers
                </button>
                <button type="button" onclick="window.PH.openFollowersModal('following')" style="background:#F9FAFB;border:1px solid #E5E7EB;border-radius:8px;padding:4px 11px;color:#374151;cursor:pointer;font-weight:500;">
                  <strong style="color:#111827;">${Number(ph.followingCount ?? 0)}</strong> Following
                </button>
                <button type="button" onclick="window.PH.openFollowersModal('requests')" style="background:#F9FAFB;border:1px solid #E5E7EB;border-radius:8px;padding:4px 11px;color:#374151;cursor:pointer;font-weight:500;">
                  <strong style="color:#111827;">${Number(ph.followRequestsCount ?? 0)}</strong> Requests
                </button>
              </div>
            </div>
          </div>
          <div style="display:flex;gap:10px;flex-wrap:wrap;align-items:center;">
            <button type="button" class="ph-btn" ${isApproved() ? '' : 'disabled'} onclick="window.PH.switchSection('create-project')">
              ${plusIcon}
              <span>Create New Project</span>
            </button>
            <button type="button" class="ph-btn-outline" ${isApproved() ? '' : 'disabled'} onclick="window.PH.switchSection('create-request')">
              ${plusIcon}
              <span>Create Face Request</span>
            </button>
          </div>
        </div>
      </div>
      ${window.PH_SUB ? window.PH_SUB.buildLockBannerHtml() : ''}

      <!-- 4 Uniform Clickable KPI Cards -->
      <div class="ph-kpi-grid">
        <div class="ph-kpi-card" role="button" tabindex="0" onclick="window.PH.switchSection('my-projects')" onkeydown="if(event.key==='Enter'||event.key===' ')window.PH.switchSection('my-projects')">
          <div class="ph-kpi-label">My Movie Projects</div>
          <div class="ph-kpi-value">${k.myMovieProjects ?? 0}</div>
          <div class="ph-kpi-sub">View all projects</div>
        </div>
        <div class="ph-kpi-card" role="button" tabindex="0" onclick="window.PH.switchSection('face-requests')" onkeydown="if(event.key==='Enter'||event.key===' ')window.PH.switchSection('face-requests')">
          <div class="ph-kpi-label">Active Face Requests</div>
          <div class="ph-kpi-value">${k.activeProjects ?? 0}</div>
          <div class="ph-kpi-sub">${k.pendingRequests ?? 0} sent</div>
        </div>
        <div class="ph-kpi-card" role="button" tabindex="0" onclick="window.PH.switchSection('shortlisted')" onkeydown="if(event.key==='Enter'||event.key===' ')window.PH.switchSection('shortlisted')">
          <div class="ph-kpi-label">Shortlisted Profiles Received</div>
          <div class="ph-kpi-value">${k.shortlistedProfilesReceived ?? 0}</div>
          <div class="ph-kpi-sub">Review candidates</div>
        </div>
        <div class="ph-kpi-card" role="button" tabindex="0" onclick="window.PH.switchSection('confirmed')" onkeydown="if(event.key==='Enter'||event.key===' ')window.PH.switchSection('confirmed')">
          <div class="ph-kpi-label">Confirmed Actors</div>
          <div class="ph-kpi-value">${k.confirmedActors ?? 0}</div>
          <div class="ph-kpi-sub">View confirmed cast</div>
        </div>
      </div>

      <div class="ph-grid-2">
        <div class="ph-card">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
            <h3 style="margin:0;font-size:0.98rem;font-weight:700;">Recent Face Requests</h3>
            <button type="button" class="ph-btn-outline" style="padding:5px 12px;font-size:0.78rem;" onclick="window.PH.switchSection('face-requests')">View All</button>
          </div>
          ${recent.length ? recent.map(r => {
            const t = r.tracking || {};
            const pct = Number(t.progressPercent || 0);
            const viewed = Boolean(r.castingViewed || t.castingViewed);
            const agrSt = String(r.agreementStatus || 'PENDING');
            return `
            <div style="padding:12px;border:1px solid #E5E7EB;border-radius:10px;margin-bottom:9px;cursor:pointer;background:#FFFFFF;" onclick="window.PH.switchSection('face-requests')">
              <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                <strong style="color:#111827;font-size:0.9rem;">${esc(r.projectName)}</strong>
                <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                  <span class="ph-pill ${viewed ? 'ph-pill-green' : 'ph-pill-amber'}">${viewed ? eyeIcon + ' Seen' : clockIcon + ' Unseen'}</span>
                  <span class="ph-pill ${agrSt === 'BOTH_ACCEPTED' ? 'ph-pill-green' : (agrSt === 'CC_ACCEPTED' ? 'ph-pill-blue' : 'ph-pill-amber')}">${agrSt === 'BOTH_ACCEPTED' ? 'Terms: Accepted' : (agrSt === 'CC_ACCEPTED' ? 'Terms: CC Accepted' : (agrSt === 'PH_ACCEPTED' ? 'Terms: You Accepted' : 'Terms Pending'))}</span>
                  <span class="ph-pill ${statusPillClass(r.status)}">${esc(r.status)}</span>
                </div>
              </div>
              <div style="font-size:0.78rem;color:#6B7280;margin-top:5px;">${esc(r.requestCode)} &middot; ${esc(r.castingCompanyName)} &middot; <strong style="color:#374151;">${pct}% complete</strong></div>
              ${t.currentHeadline ? `<div style="font-size:0.78rem;color:#374151;margin-top:4px;">${esc(t.currentHeadline)}</div>` : ''}
            </div>`;
          }).join('') : '<p style="font-size:0.85rem;color:#6B7280;margin:0;">No Face Requests yet.</p>'}
        </div>

        <div class="ph-card">
          <h3 style="margin:0 0 12px;font-size:0.98rem;font-weight:700;">Company Summary</h3>
          <div style="font-size:0.84rem;color:#374151;line-height:1.75;">
            <div><strong style="color:#111827;">Company:</strong> ${esc(ph.companyName)} (${esc(ph.companyType)})</div>
            <div><strong style="color:#111827;">Established:</strong> ${esc(ph.yearEstablished)}</div>
            <div><strong style="color:#111827;">Location:</strong> ${esc(ph.registeredOfficeAddress)}, ${esc(ph.city)}, ${esc(ph.state)}</div>
            <div><strong style="color:#111827;">Contact Person:</strong> ${esc(ph.contactPersonName)} (${esc(ph.contactPersonDesignation)})</div>
            <div style="margin-top:4px;"><strong style="color:#111827;">No-Fee Policy:</strong> <span class="ph-pill ph-pill-green">Signed — Zero Actor Fee</span></div>
            <div style="margin-top:10px;font-size:0.78rem;color:#6B7280;">Contact email and phone can be managed in <strong>Edit Profile</strong> from the top-right account menu.</div>
          </div>
        </div>
      </div>`;
  }

  window.PH = window.PH || {};
  window.PH.switchSection = switchSection;
  window.PH.refreshActiveSection = () => switchSection(state.section || 'overview');
  window.PH.openVerificationStatusModal = () => {
    const ph = state.ph || {};
    const st = String(ph.verificationStatus || 'PENDING').toUpperCase();
    const isVer = isApproved();
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px;">
        <h3 style="margin:0;">Verification Status</h3>
        <button type="button" class="ph-btn-outline" onclick="window.PH.closeModal()">Close</button>
      </div>
      <div style="padding:16px;border:1px solid #E5E7EB;border-radius:12px;background:#F9FAFB;margin-bottom:14px;">
        <div style="display:flex;align-items:center;gap:10px;margin-bottom:8px;">
          <span class="ph-pill ${statusPillClass(ph.suspended ? 'SUSPENDED' : st)}">${esc((ph.suspended ? 'SUSPENDED' : st).replace(/_/g, ' '))}</span>
          ${isVer ? '<span style="font-size:0.84rem;color:#065F46;font-weight:600;">All workspace tools are unlocked.</span>' : ''}
        </div>
        <div style="font-size:0.85rem;color:#374151;line-height:1.6;">
          <div><strong>Company:</strong> ${esc(ph.companyName || '—')}</div>
          <div><strong>Registration:</strong> ${esc(ph.companyType || '—')} &middot; Est. ${esc(ph.yearEstablished || '—')}</div>
          <div><strong>Location:</strong> ${esc(ph.city || '')}${ph.state ? ', ' + esc(ph.state) : ''}</div>
          ${ph.rejectionReason || ph.adminNote ? `<div style="margin-top:8px;color:#991B1B;"><strong>Admin Note:</strong> ${esc(ph.rejectionReason || ph.adminNote)}</div>` : ''}
        </div>
      </div>
      <div style="display:flex;justify-content:flex-end;gap:8px;">
        ${!isVer ? '<button type="button" class="ph-btn" onclick="window.PH.openResubmitModal()">Edit &amp; Resubmit Details</button>' : ''}
        <button type="button" class="ph-btn-outline" onclick="window.PH.closeModal()">Done</button>
      </div>
    `);
  };
  window.PH.toggleApprovedBanner = (show) => {
    const storeKey = 'ph_show_approved_banner_' + (state.ph?.id || '0');
    localStorage.setItem(storeKey, show ? 'true' : 'false');
    if (state.section === 'overview') {
      const root = document.getElementById('ph-view-root');
      if (root) renderOverview(root);
    }
  };

  window.PH.openResubmitModal = () => {
    const ph = state.ph || {};
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px;">
        <h3 style="margin:0;">Edit &amp; Resubmit Production House Application</h3>
        <button type="button" class="ph-btn-outline" onclick="window.PH.closeModal()">✕ Close</button>
      </div>
      <form id="ph-resubmit-form" class="ph-grid-2">
        <div><label class="ph-lbl">Company Name</label><input name="companyName" class="ph-input" value="${esc(ph.companyName || '')}"></div>
        <div><label class="ph-lbl">Company Type</label>
          <select name="companyType" class="ph-select">
            ${['Private Limited', 'LLP', 'Partnership', 'Proprietorship'].map(t => `<option value="${t}" ${ph.companyType === t ? 'selected' : ''}>${t}</option>`).join('')}
          </select>
        </div>
        <div><label class="ph-lbl">City</label><input name="city" class="ph-input" value="${esc(ph.city || '')}"></div>
        <div><label class="ph-lbl">State</label><input name="state" class="ph-input" value="${esc(ph.state || '')}"></div>
        <div style="grid-column:1/-1;"><label class="ph-lbl">Registered Office Address</label><input name="registeredOfficeAddress" class="ph-input" value="${esc(ph.registeredOfficeAddress || '')}"></div>
        <div><label class="ph-lbl">Phone Number</label><input name="phoneNumber" class="ph-input" value="${esc(ph.phoneNumber || '')}"></div>
        <div><label class="ph-lbl">WhatsApp Number</label><input name="whatsappNumber" class="ph-input" value="${esc(ph.whatsappNumber || '')}"></div>
        <div><label class="ph-lbl">Contact Person Name</label><input name="contactPersonName" class="ph-input" value="${esc(ph.contactPersonName || '')}"></div>
        <div><label class="ph-lbl">Designation</label><input name="contactPersonDesignation" class="ph-input" value="${esc(ph.contactPersonDesignation || '')}"></div>
        <div><label class="ph-lbl">Update Reg. Certificate (PDF/JPG/PNG, opt)</label><input type="file" name="companyRegCert" class="ph-input" accept=".pdf,.jpg,.jpeg,.png"></div>
        <div><label class="ph-lbl">Update GST / PAN (PDF/JPG/PNG, opt)</label><input type="file" name="gstOrPan" class="ph-input" accept=".pdf,.jpg,.jpeg,.png"></div>
        <div style="grid-column:1/-1;"><label class="ph-lbl">Studio Note / Clarification for Admin</label><textarea name="description" rows="2" class="ph-textarea">${esc(ph.description || '')}</textarea></div>
        <div style="grid-column:1/-1;display:flex;justify-content:flex-end;gap:10px;">
          <button type="button" class="ph-btn-outline" onclick="window.PH.closeModal()">Cancel</button>
          <button type="submit" class="ph-btn">Save &amp; Resubmit for Review</button>
        </div>
      </form>
    `);
    document.getElementById('ph-resubmit-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        const fd = new FormData(ev.target);
        await api('/api/auth/production-house/resubmit', { method: 'POST', body: fd });
        closeModal();
        toast('Application updated and resubmitted for Admin review!');
        await switchSection('overview');
      } catch (err) {
        toast(err.message, true);
      }
    });
  };
  window.PH.closeModal = closeModal;
  window.PH.openModal = openModal;

  window.PH.openEditProfileModal = () => {
    const ph = state.ph || {};
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px;">
        <h3 style="margin:0;">✏️ Edit Production House Profile</h3>
        <button type="button" class="ph-btn-outline" onclick="window.PH.closeModal()">✕ Close</button>
      </div>
      <form id="ph-edit-profile-form" class="ph-grid-2">
        <div><label class="ph-lbl">Production House Name</label><input name="companyName" class="ph-input" value="${esc(ph.companyName || '')}"></div>
        <div><label class="ph-lbl">Upload Company Logo (PNG/JPG)</label><input type="file" name="logoFile" accept="image/*" class="ph-input"></div>
        <div><label class="ph-lbl">City</label><input name="city" class="ph-input" value="${esc(ph.city || '')}"></div>
        <div><label class="ph-lbl">State</label><input name="state" class="ph-input" value="${esc(ph.state || '')}"></div>
        <div><label class="ph-lbl">Official Phone</label><input name="phoneNumber" class="ph-input" value="${esc(ph.phoneNumber || '')}"></div>
        <div><label class="ph-lbl">WhatsApp Number</label><input name="whatsappNumber" class="ph-input" value="${esc(ph.whatsappNumber || '')}"></div>
        <div><label class="ph-lbl">Contact Person</label><input name="contactPersonName" class="ph-input" value="${esc(ph.contactPersonName || '')}"></div>
        <div><label class="ph-lbl">Designation</label><input name="contactPersonDesignation" class="ph-input" value="${esc(ph.contactPersonDesignation || '')}"></div>
        <div><label class="ph-lbl">Website URL</label><input name="websiteUrl" class="ph-input" value="${esc(ph.websiteUrl || '')}"></div>
        <div><label class="ph-lbl">Instagram URL</label><input name="instagramUrl" class="ph-input" value="${esc(ph.instagramUrl || '')}"></div>
        <div><label class="ph-lbl">YouTube URL</label><input name="youtubeUrl" class="ph-input" value="${esc(ph.youtubeUrl || '')}"></div>
        <div><label class="ph-lbl">LinkedIn URL</label><input name="linkedinUrl" class="ph-input" value="${esc(ph.linkedinUrl || '')}"></div>
        <div><label class="ph-lbl">GSTIN (Optional, for Tax Invoices)</label><input name="gstin" class="ph-input" maxlength="15" value="${esc(ph.gstin || '')}" placeholder="29ABCDE1234F1Z5"></div>
        <div><label class="ph-lbl">PAN Number (Optional)</label><input name="panNumber" class="ph-input" maxlength="10" value="${esc(ph.panNumber || '')}" placeholder="ABCDE1234F"></div>
        <div style="grid-column:1/-1;"><label class="ph-lbl">Company Bio / Description</label><textarea name="description" rows="3" class="ph-textarea">${esc(ph.description || '')}</textarea></div>
        <div style="grid-column:1/-1;display:flex;justify-content:flex-end;gap:8px;">
          <button type="button" class="ph-btn-outline" onclick="window.PH.closeModal()">Cancel</button>
          <button type="submit" class="ph-btn">Save Profile</button>
        </div>
      </form>
    `);
    document.getElementById('ph-edit-profile-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        await api('/api/production-house/profile', { method: 'POST', body: new FormData(ev.target) });
        closeModal();
        toast('Production House profile updated!');
        await switchSection('overview');
      } catch (err) { toast(err.message, true); }
    });
  };

  window.PH.openFollowersModal = async (tab) => {
    const data = await api('/api/production-house/followers');
    const activeTab = tab || 'followers';
    const renderRows = () => {
      if (activeTab === 'followers') {
        return (data.followers || []).map(u => `<div style="padding:10px;border:1px solid rgba(255,255,255,0.1);border-radius:10px;margin-bottom:8px;"><strong>${esc(u.name)}</strong> <small style="color:#94a3b8;">(${esc(u.role)}${u.city ? ' · ' + esc(u.city) : ''})</small></div>`).join('') || '<p style="color:#94a3b8;">No followers yet.</p>';
      }
      if (activeTab === 'following') {
        return (data.following || []).map(u => `<div style="padding:10px;border:1px solid rgba(255,255,255,0.1);border-radius:10px;margin-bottom:8px;"><strong>${esc(u.name)}</strong> <small style="color:#94a3b8;">(${esc(u.role)}${u.city ? ' · ' + esc(u.city) : ''})</small></div>`).join('') || '<p style="color:#94a3b8;">Not following anyone yet.</p>';
      }
      return (data.incomingRequests || []).map(u => `
        <div style="padding:10px;border:1px solid rgba(255,255,255,0.1);border-radius:10px;margin-bottom:8px;display:flex;justify-content:space-between;align-items:center;gap:10px;">
          <div><strong>${esc(u.name)}</strong> <small style="color:#94a3b8;">(${esc(u.role)}${u.city ? ' · ' + esc(u.city) : ''})</small></div>
          <div style="display:flex;gap:6px;">
            <button type="button" class="ph-btn" onclick="window.PH.respondFollow(${u.requestId}, 'ACCEPT')">Accept</button>
            <button type="button" class="ph-btn-danger" onclick="window.PH.respondFollow(${u.requestId}, 'DECLINE')">Decline</button>
          </div>
        </div>
      `).join('') || '<p style="color:#94a3b8;">No pending connection requests.</p>';
    };
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <h3 style="margin:0;">Production House Network</h3>
        <button type="button" class="ph-btn-outline" onclick="window.PH.closeModal()">✕ Close</button>
      </div>
      <div class="ph-tabs">
        <button type="button" class="ph-tab ${activeTab === 'followers' ? 'active' : ''}" onclick="window.PH.openFollowersModal('followers')">Followers (${data.followersCount || 0})</button>
        <button type="button" class="ph-tab ${activeTab === 'following' ? 'active' : ''}" onclick="window.PH.openFollowersModal('following')">Following (${data.followingCount || 0})</button>
        <button type="button" class="ph-tab ${activeTab === 'requests' ? 'active' : ''}" onclick="window.PH.openFollowersModal('requests')">Requests (${data.requestsCount || 0})</button>
      </div>
      <div>${renderRows()}</div>
    `);
  };

  window.PH.respondFollow = async (reqId, action) => {
    await api(`/api/production-house/followers/requests/${reqId}/respond`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ action })
    });
    toast('Request ' + action.toLowerCase() + 'ed.');
    await refreshOverview();
    await window.PH.openFollowersModal('requests');
  };

  window.PH.openReelsModal = () => {
    const reels = state.ph?.showreels || [];
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <h3 style="margin:0;">🎬 Movies &amp; Reels Showcase (${reels.length})</h3>
        <button type="button" class="ph-btn-outline" onclick="window.PH.closeModal()">✕ Close</button>
      </div>
      <form id="ph-reel-form" class="ph-grid-2" style="margin-bottom:16px;padding-bottom:14px;border-bottom:1px solid rgba(255,255,255,0.1);">
        <div><label class="ph-lbl">Title *</label><input name="title" class="ph-input" required placeholder="e.g., Horizon Official Teaser"></div>
        <div><label class="ph-lbl">Category</label><select name="category" class="ph-select"><option>Movie Teaser</option><option>Feature Trailer</option><option>Behind The Scenes</option><option>Studio Showreel</option></select></div>
        <div><label class="ph-lbl">Video URL (or upload file right)</label><input name="videoUrl" class="ph-input" placeholder="https://youtube.com/..."></div>
        <div><label class="ph-lbl">Upload Video File (MP4/MOV)</label><input type="file" name="videoFile" accept="video/*" class="ph-input"></div>
        <div style="grid-column:1/-1;"><label class="ph-lbl">Description</label><input name="description" class="ph-input" placeholder="Cast/crew highlights or premiere details..."></div>
        <div style="grid-column:1/-1;display:flex;justify-content:flex-end;">
          <button type="submit" class="ph-btn">+ Upload Movie / Reel</button>
        </div>
      </form>
      <div>
        ${reels.length ? reels.map((r, i) => `
          <div style="padding:10px;border:1px solid rgba(255,255,255,0.1);border-radius:10px;margin-bottom:8px;display:flex;justify-content:space-between;align-items:center;gap:10px;">
            <div>
              <strong>${esc(r.title)}</strong> <span class="ph-pill ph-pill-blue">${esc(r.category)}</span>
              ${r.description ? `<div style="font-size:0.78rem;color:#94a3b8;margin-top:3px;">${esc(r.description)}</div>` : ''}
              <a href="${esc(r.videoUrl)}" target="_blank" rel="noopener noreferrer" style="font-size:0.8rem;color:#34d399;">Watch / Preview ↗</a>
            </div>
            <button type="button" class="ph-btn-danger" onclick="window.PH.deleteReel(${i})">Delete</button>
          </div>
        `).join('') : '<p style="color:#94a3b8;">No Movies or Reels uploaded yet.</p>'}
      </div>
    `);
    document.getElementById('ph-reel-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        await api('/api/production-house/reels', { method: 'POST', body: new FormData(ev.target) });
        toast('Movie / Reel added!');
        await refreshOverview();
        window.PH.openReelsModal();
      } catch (err) { toast(err.message, true); }
    });
  };

  window.PH.deleteReel = async (idx) => {
    await api(`/api/production-house/reels/${idx}`, { method: 'DELETE' });
    toast('Reel removed.');
    await refreshOverview();
    window.PH.openReelsModal();
  };

  // ==================== MY MOVIE PROJECTS & CREATE NEW PROJECT ====================
  async function renderMyProjects(root) {
    const list = await api('/api/production-house/projects');
    state.myProjects = list || [];
    const verified = isApproved();
    const filterStatus = state.projectFilter || 'ALL';
    const filtered = state.myProjects.filter(p => filterStatus === 'ALL' || String(p.status || 'ACTIVE').toUpperCase() === filterStatus);

    root.innerHTML = `
      ${!verified ? renderVerificationBanner() : ''}
      <div class="ph-card">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
          <div>
            <h2 style="margin:0 0 4px;">My Movie Projects (${state.myProjects.length})</h2>
            <p style="margin:0;font-size:0.84rem;color:#94a3b8;">Manage your production slate, edit project details, raise capital from Investors, or send Face Requests to Casting Companies.</p>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
            <select id="ph-proj-filter" class="ph-select" style="width:auto;">
              <option value="ALL" ${filterStatus === 'ALL' ? 'selected' : ''}>All Projects</option>
              <option value="ACTIVE" ${filterStatus === 'ACTIVE' ? 'selected' : ''}>Active</option>
              <option value="PAUSED" ${filterStatus === 'PAUSED' ? 'selected' : ''}>Paused</option>
              <option value="CLOSED" ${filterStatus === 'CLOSED' ? 'selected' : ''}>Closed</option>
              <option value="COMPLETED" ${filterStatus === 'COMPLETED' ? 'selected' : ''}>Completed</option>
            </select>
            ${verified ? `<button type="button" class="ph-btn" onclick="window.PH.switchSection('create-project')">+ Create New Project</button>` : ''}
          </div>
        </div>
      </div>

      ${filtered.length ? filtered.map(p => {
        const st = String(p.status || 'ACTIVE').toUpperCase();
        const frSt = String(p.fundraisingApprovalStatus || 'DRAFT').toUpperCase();
        return `
        <div class="ph-card">
          <div class="ph-grid-split">
            <div>
              <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;margin-bottom:8px;">
                <span class="ph-pill ${statusPillClass(st)}">${esc(st)}</span>
                <span class="ph-pill ph-pill-blue">${esc(p.projectType)}</span>
                ${p.projectLanguage ? `<span class="ph-pill ph-pill-amber">${esc(p.projectLanguage)}</span>` : ''}
                ${p.genre ? `<span class="ph-pill ph-pill-amber">${esc(p.genre)}</span>` : ''}
                ${p.productionStage ? `<span class="ph-pill ph-pill-blue">${esc(p.productionStage)}</span>` : ''}
                <span class="ph-pill ${frSt === 'APPROVED' ? 'ph-pill-green' : frSt === 'REJECTED' ? 'ph-pill-red' : 'ph-pill-amber'}">Fundraising: ${esc(frSt)}</span>
                ${p.openForInvestment ? `<span class="ph-pill ph-pill-green">Investor Live · ${inr(p.alreadyRaisedAmount)} / ${inr(p.fundingGoal)}</span>` : ''}
              </div>
              <h3 style="margin:0 0 6px;font-size:1.3rem;">${esc(p.projectTitle)}</h3>
              <div style="font-size:0.8rem;color:#94a3b8;margin-bottom:8px;">
                Shoot: ${esc(p.shootingStartDate || 'TBD')} &nbsp;|&nbsp; Timeline: ${esc(p.expectedTimeline || 'TBD')}
                ${Number(p.totalEstimatedBudget || 0) > 0 ? ` &nbsp;|&nbsp; Est. Budget: <strong style="color:#f8fafc;">${inr(p.totalEstimatedBudget)}</strong>` : ''}
              </div>
              ${p.logline ? `<p style="font-size:0.86rem;color:#e2e8f0;margin:0 0 6px;"><strong>Synopsis:</strong> ${esc(p.logline)}</p>` : ''}
              ${p.projectDetails ? `<p style="font-size:0.84rem;color:#cbd5e1;margin:0 0 8px;">${esc(p.projectDetails)}</p>` : ''}
              <div style="font-size:0.82rem;color:#94a3b8;">
                Banner: <strong style="color:#f8fafc;">${esc(p.productionHouseName || state.ph?.companyName)}</strong>
                ${p.directorName ? ` · Director: <strong style="color:#f8fafc;">${esc(p.directorName)}</strong>` : ''}
                ${p.producerName ? ` · Producer: <strong style="color:#f8fafc;">${esc(p.producerName)}</strong>` : ''}
              </div>
            </div>
            <div style="border-left:1px solid rgba(255,255,255,0.1);padding-left:14px;">
              ${p.posterUrl ? `<img src="${esc(p.posterUrl)}" alt="${esc(p.projectTitle)}" style="width:100%;max-height:140px;object-fit:cover;border-radius:12px;margin-bottom:8px;">` : ''}
              <div style="font-size:0.82rem;color:#cbd5e1;">
                <div><strong>Funding Goal:</strong> ${inr(p.fundingGoal)}</div>
                <div><strong>Raised:</strong> ${inr(p.alreadyRaisedAmount)}</div>
                ${p.expectedReturns ? `<div style="margin-top:4px;"><strong>Returns:</strong> ${esc(p.expectedReturns)}</div>` : ''}
              </div>
            </div>
          </div>

          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:14px;padding-top:12px;border-top:1px solid rgba(255,255,255,0.08);">
            ${verified ? `
              <button type="button" class="ph-btn" onclick="window.PH.requestFacesForProject(${p.id})">🎭 Request Faces from Casting Co.</button>
              <button type="button" class="ph-btn-outline" onclick="window.PH.openShortlistedArtistModal(${p.id})">View</button>
              <button type="button" class="ph-btn-outline" onclick="window.PH.openEditProject(${p.id})">✏️ Edit</button>
              ${st === 'ACTIVE'
                ? `<button type="button" class="ph-btn-outline" onclick="window.PH.setProjectStatus(${p.id}, 'PAUSED')">⏸ Pause</button>`
                : `<button type="button" class="ph-btn-outline" onclick="window.PH.setProjectStatus(${p.id}, 'ACTIVE')">▶ Activate</button>`}
              ${st !== 'COMPLETED' ? `<button type="button" class="ph-btn-outline" onclick="window.PH.setProjectStatus(${p.id}, 'COMPLETED')">✓ Mark Completed</button>` : ''}
              <button type="button" class="ph-btn-danger" style="margin-left:auto;" onclick="window.PH.deleteProject(${p.id})">🗑 Delete</button>
            ` : '<span class="ph-pill ph-pill-amber">🔒 Approval required for project actions</span>'}
          </div>
        </div>`;
      }).join('') : '<div class="ph-card">No Movie Projects yet. Click <strong>+ Create New Project</strong> to add your first production.</div>'}`;

    document.getElementById('ph-proj-filter')?.addEventListener('change', (ev) => {
      state.projectFilter = ev.target.value;
      renderMyProjects(root);
    });
  }

  window.PH.setProjectStatus = async (id, status) => {
    await api(`/api/production-house/projects/${id}/status`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ status })
    });
    toast('Project status updated to ' + status);
    await switchSection('my-projects');
  };

  window.PH.deleteProject = async (id) => {
    if (!confirm('Delete this Production Project?')) return;
    await api(`/api/production-house/projects/${id}`, { method: 'DELETE' });
    toast('Project deleted.');
    await switchSection('my-projects');
  };

  window.PH.openEditProject = async (id) => {
    const p = state.myProjects.find(x => x.id === id);
    if (!p) return;
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <h3 style="margin:0;">Edit Project — ${esc(p.projectTitle)}</h3>
        <button type="button" class="ph-btn-outline" onclick="window.PH.closeModal()">✕ Close</button>
      </div>
      <form id="ph-edit-proj-form" class="ph-grid-2">
        <div style="grid-column:1/-1;"><label class="ph-lbl">Project Title *</label><input name="projectTitle" class="ph-input" required value="${esc(p.projectTitle || '')}"></div>
        <div><label class="ph-lbl">Project Type</label>
          <select name="projectType" class="ph-select">
            ${['Movie', 'Feature Film', 'Short Film', 'Web Series', 'Ad / Commercial', 'Documentary'].map(t => `<option ${p.projectType === t ? 'selected' : ''}>${t}</option>`).join('')}
          </select>
        </div>
        <div><label class="ph-lbl">Genre / Category</label><input name="genre" class="ph-input" value="${esc(p.genre || '')}"></div>
        <div><label class="ph-lbl">Director Name</label><input name="directorName" class="ph-input" value="${esc(p.directorName || '')}"></div>
        <div><label class="ph-lbl">Producer Name</label><input name="producerName" class="ph-input" value="${esc(p.producerName || '')}"></div>
        <div><label class="ph-lbl">Language</label><input name="projectLanguage" class="ph-input" value="${esc(p.projectLanguage || '')}"></div>
        <div><label class="ph-lbl">Production Stage</label>
          <select name="productionStage" class="ph-select">
            ${['Pre-production', 'Casting Open', 'Production', 'Post-production'].map(s => `<option ${p.productionStage === s ? 'selected' : ''}>${s}</option>`).join('')}
          </select>
        </div>
        <div><label class="ph-lbl">Total Estimated Budget (INR)</label><input type="number" min="0" name="totalEstimatedBudget" class="ph-input" value="${Number(p.totalEstimatedBudget || 0)}"></div>
        <div><label class="ph-lbl">Funding Goal (INR)</label><input type="number" min="0" name="fundingGoal" class="ph-input" value="${Number(p.fundingGoal || 0)}"></div>
        <div><label class="ph-lbl">Expected Returns / Terms</label><input name="expectedReturns" class="ph-input" value="${esc(p.expectedReturns || '')}"></div>
        <div><label class="ph-lbl">Shooting Start Date</label><input type="date" name="shootingStartDate" class="ph-input" value="${esc(p.shootingStartDate || '')}"></div>
        <div style="grid-column:1/-1;"><label class="ph-lbl">Storyline / Synopsis</label><textarea name="logline" rows="2" class="ph-textarea">${esc(p.logline || '')}</textarea></div>
        <div style="grid-column:1/-1;"><label class="ph-lbl">Project Description</label><textarea name="projectDetails" rows="3" class="ph-textarea">${esc(p.projectDetails || '')}</textarea></div>
        <div style="grid-column:1/-1;margin-top:4px;">
          <label style="display:flex;align-items:center;gap:10px;padding:10px 12px;border-radius:10px;border:1px solid rgba(184,29,36,0.45);background:rgba(184,29,36,0.08);cursor:pointer;font-size:0.86rem;font-weight:700;color:#fca5a5;">
            <input type="checkbox" id="ph-ep-enable-sponsorship" ${p.openForBrandSponsorship ? 'checked' : ''} style="width:16px;height:16px;accent-color:#B81D24;cursor:pointer;">
            <span>Open for Brand Sponsorship</span>
          </label>
        </div>
        <div id="ph-ep-sponsorship-box" style="display:${p.openForBrandSponsorship ? 'block' : 'none'};grid-column:1/-1;padding:12px 14px;border-radius:12px;border:1px solid rgba(184,29,36,0.35);background:rgba(184,29,36,0.06);">
          <div class="ph-grid-2">
            <div><label class="ph-lbl">Sponsorship Tier</label>
              <select name="sponsorshipTier" class="ph-select">
                ${['Title Sponsor', 'In-Scene Product Placement', 'Barter / Prop Supply', 'Associate Sponsor', 'Co-Branding'].map(t => `<option value="${t}" ${p.sponsorshipTier === t ? 'selected' : ''}>${t}</option>`).join('')}
              </select>
            </div>
            <div><label class="ph-lbl">Starting Budget (₹)</label><input type="number" min="0" name="sponsorshipTargetBudget" class="ph-input" value="${Number(p.sponsorshipTargetBudget || 0)}"></div>
            <div><label class="ph-lbl">Attached OTT / Distribution</label><input name="ottDistribution" class="ph-input" value="${esc(p.proposedTerms || '')}" placeholder="Netflix, Prime Video, JioCinema, Theatrical"></div>
            <div><label class="ph-lbl">Expected Release Window</label><input name="expectedTimeline" class="ph-input" value="${esc(p.expectedTimeline || '')}" placeholder="e.g., Q4 2026 / Diwali 2026"></div>
            <div style="grid-column:1/-1;"><label class="ph-lbl">Seeking Categories &amp; Placement Notes</label><textarea name="productPlacementOpportunity" rows="2" class="ph-textarea">${esc(p.productPlacementOpportunity || '')}</textarea></div>
          </div>
        </div>
        <div style="grid-column:1/-1;display:flex;justify-content:flex-end;gap:8px;">
          <button type="button" class="ph-btn-outline" onclick="window.PH.closeModal()">Cancel</button>
          <button type="submit" class="ph-btn">Save Changes</button>
        </div>
      </form>
    `);
    const epToggle = document.getElementById('ph-ep-enable-sponsorship');
    const epBox = document.getElementById('ph-ep-sponsorship-box');
    if (epToggle && epBox) {
      epToggle.addEventListener('change', () => { epBox.style.display = epToggle.checked ? 'block' : 'none'; });
    }
    document.getElementById('ph-edit-proj-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const payload = Object.fromEntries(new FormData(ev.target).entries());
      const spOn = Boolean(document.getElementById('ph-ep-enable-sponsorship')?.checked);
      payload.openForBrandSponsorship = spOn;
      payload.proposedTerms = payload.ottDistribution || payload.expectedReturns || '';
      await api(`/api/production-house/projects/${id}`, {
        method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload)
      });
      closeModal();
      toast(spOn ? 'Project updated & published for Brand Sponsorship!' : 'Project updated!');
      await switchSection('my-projects');
    });
  };

  window.PH.requestFacesForProject = async (projId) => {
    const p = state.myProjects.find(x => x.id === projId);
    state._preselectedProject = p || null;
    await switchSection('create-request');
  };

  async function renderCreateProject(root) {
    if (!isApproved()) {
      root.innerHTML = `${renderVerificationBanner()}
        <div class="ph-card">
          <h3 style="margin:0 0 6px;">🔒 Create New Project Locked</h3>
          <p style="margin:0;font-size:0.88rem;color:#cbd5e1;">Only <strong>Approved &amp; Verified</strong> Production Houses can create Movie Projects.</p>
        </div>`;
      return;
    }

    const [recentProjects, sponsorshipBrands] = await Promise.all([
      state.myProjects.length ? Promise.resolve(state.myProjects) : api('/api/production-house/projects'),
      api('/api/production-house/bph/brands').catch(() => [])
    ]);
    state.myProjects = recentProjects || [];

    root.innerHTML = `
      <div class="ph-grid-split">
        <div class="ph-card">
          <h2 style="margin:0 0 4px;">Create New Project</h2>
          <p style="margin:0 0 16px;font-size:0.85rem;color:#94a3b8;">Publish a Film, Web Series, Short Film, or Commercial under your Production House, send Face Requests to Casting Companies, and optionally submit for Investor fundraising.</p>
          <form id="ph-create-project-form" class="ph-grid-2">
            <div style="grid-column:1/-1;"><label class="ph-lbl">Project Title *</label><input name="projectTitle" class="ph-input" required placeholder="e.g., Horizon Rising"></div>
            <div><label class="ph-lbl">Project Type *</label>
              <select name="projectType" class="ph-select">
                <option value="Movie">Movie</option>
                <option value="Feature Film">Feature Film</option>
                <option value="Short Film">Short Film</option>
                <option value="Web Series">Web Series</option>
                <option value="Ad / Commercial">Ad / Commercial</option>
                <option value="Documentary">Documentary</option>
              </select>
            </div>
            <div><label class="ph-lbl">Movie Category / Genre *</label>
              <select name="genre" id="ph-cp-genre" class="ph-select">
                <option>Action</option><option>Drama</option><option>Comedy</option><option>Thriller</option>
                <option>Crime</option><option>Romance</option><option>Horror</option><option>Sci-Fi</option>
                <option>Mystery</option><option>Family</option><option>Historical</option><option>Other</option>
              </select>
            </div>
            <div><label class="ph-lbl">Director Name</label><input name="directorName" class="ph-input" placeholder="e.g., R. Narayan"></div>
            <div><label class="ph-lbl">Producer Name</label><input name="producerName" class="ph-input" placeholder="e.g., A. Deshmukh" value="${esc(state.ph?.contactPersonName || '')}"></div>
            <div><label class="ph-lbl">Total Estimated Budget (INR)</label><input type="number" min="0" name="totalEstimatedBudget" class="ph-input" placeholder="e.g., 25000000"></div>
            <div><label class="ph-lbl">Project Language *</label><input name="projectLanguage" class="ph-input" required value="Hindi" placeholder="e.g., Hindi, Kannada, Telugu"></div>
            <div><label class="ph-lbl">Production Stage</label>
              <select name="productionStage" class="ph-select">
                <option value="Pre-production">Pre-production</option>
                <option value="Casting Open">Casting Open</option>
                <option value="Production">Production</option>
                <option value="Post-production">Post-production</option>
              </select>
            </div>
            <div><label class="ph-lbl">Expected Shoot Start Date</label><input type="date" name="shootingStartDate" class="ph-input"></div>
            <div><label class="ph-lbl">Release / Production Timeline</label><input name="expectedTimeline" class="ph-input" placeholder="e.g., Q4 2026 OTT + Theatrical"></div>
            <div><label class="ph-lbl">Poster Image Upload (optional)</label><input type="file" name="posterFile" accept=".jpg,.jpeg,.png,.webp,image/*" class="ph-input"></div>
            <div style="grid-column:1/-1;"><label class="ph-lbl">Storyline / Synopsis (Narrative arc)</label><textarea name="logline" rows="3" class="ph-textarea" placeholder="Full storyline, key themes, and cinematic tone..."></textarea></div>
            <div style="grid-column:1/-1;"><label class="ph-lbl">Project Description *</label><textarea name="projectDetails" rows="3" required class="ph-textarea" placeholder="Describe story premise, production scale, shooting schedule, and key highlights..."></textarea></div>

            <div style="grid-column:1/-1;margin-top:4px;">
              <label style="display:flex;align-items:center;gap:10px;padding:11px 14px;border-radius:12px;border:1px solid rgba(251,191,36,0.35);background:rgba(245,158,11,0.06);cursor:pointer;font-size:0.88rem;font-weight:700;color:#92400e;">
                <input type="checkbox" id="ph-cp-enable-sponsorship" style="width:16px;height:16px;accent-color:#B81D24;cursor:pointer;">
                <span>Open for Brand Sponsorship</span>
              </label>
            </div>

            <div id="ph-cp-sponsorship-box" style="display:none;grid-column:1/-1;padding:12px 14px;border-radius:12px;border:1px solid rgba(251,191,36,0.35);background:rgba(245,158,11,0.08);">
              <strong style="color:#fbbf24;font-size:0.88rem;">Brand Sponsorship Settings</strong>
              <div class="ph-grid-2" style="margin-top:10px;">
                <div style="grid-column:1/-1;">
                  <label class="ph-lbl">Seeking Brand Categories</label>
                  <div style="display:flex;flex-wrap:wrap;gap:8px;font-size:0.78rem;">
                    ${['Tech/Electronics', 'Automobiles', 'FMCG/Beverages', 'Fashion/Apparel', 'FinTech', 'Lifestyle', 'Beauty'].map(c => `<label style="display:inline-flex;align-items:center;gap:5px;padding:4px 9px;border-radius:999px;border:1px solid rgba(255,255,255,0.16);cursor:pointer;"><input type="checkbox" name="seekingCategories" value="${c}" style="accent-color:#B81D24;"> ${c}</label>`).join('')}
                  </div>
                </div>
                <div style="grid-column:1/-1;">
                  <label class="ph-lbl">Target Audience</label>
                  <div style="display:flex;flex-wrap:wrap;gap:8px;font-size:0.78rem;">
                    ${['Gen-Z', 'Youth 18–35', 'Families', 'Working Professionals', 'Mass Audience'].map(a => `<label style="display:inline-flex;align-items:center;gap:5px;padding:4px 9px;border-radius:999px;border:1px solid rgba(255,255,255,0.16);cursor:pointer;"><input type="checkbox" name="spnTargetAudience" value="${a}" style="accent-color:#B81D24;"> ${a}</label>`).join('')}
                  </div>
                </div>
                <div>
                  <label class="ph-lbl">Attached OTT / Distribution Partner</label>
                  <select name="ottDistribution" class="ph-select">
                    <option value="In Talks">In Talks</option>
                    <option value="Netflix">Netflix</option>
                    <option value="Prime Video">Prime Video</option>
                    <option value="JioCinema">JioCinema</option>
                    <option value="Theatrical">Theatrical</option>
                    <option value="Theatrical + OTT">Theatrical + OTT</option>
                  </select>
                </div>
                <div>
                  <label class="ph-lbl">Expected Release Window</label>
                  <input name="spnReleaseWindow" class="ph-input" placeholder="e.g., Q4 2026 / Diwali 2026">
                </div>
                <div>
                  <label class="ph-lbl">Available Sponsorship Tier</label>
                  <select name="sponsorshipTier" class="ph-select">
                    <option value="Title Sponsor">Title Sponsor</option>
                    <option value="In-Scene Product Placement" selected>In-Scene Product Placement</option>
                    <option value="Barter / Prop Supply">Barter / Prop Supply</option>
                    <option value="Associate Sponsor">Associate Sponsor</option>
                    <option value="Co-Branding">Co-Branding</option>
                  </select>
                </div>
                <div>
                  <label class="ph-lbl">Starting Sponsorship Budget (₹)</label>
                  <input type="number" min="0" name="sponsorshipTargetBudget" class="ph-input" placeholder="e.g., 500000">
                </div>
                <div style="grid-column:1/-1;">
                  <label class="ph-lbl">Product Placement Opportunity</label>
                  <textarea name="productPlacementOpportunity" rows="2" class="ph-textarea" placeholder="Describe in-film visibility, hero product scenes, logo placements, or digital tie-ins..."></textarea>
                </div>
                <div style="grid-column:1/-1;">
                  <label class="ph-lbl">Pitch Specific Brand (Optional)</label>
                  <select name="pitchedBrandId" id="ph-cp-pitch-brand" class="ph-select">
                    <option value="">— Do not pitch a specific brand (publish to all brands) —</option>
                    ${(sponsorshipBrands || []).map((b) => `<option value="${b.id}" data-name="${esc(b.brandName)}">${esc(b.brandName)}${b.industryCategory ? ' (' + esc(b.industryCategory) + ')' : ''}</option>`).join('')}
                  </select>
                </div>
              </div>
            </div>

            <div style="grid-column:1/-1;display:flex;justify-content:flex-end;gap:10px;">
              <button type="button" class="ph-btn-outline" onclick="window.PH.switchSection('my-projects')">Cancel</button>
              <button type="submit" id="ph-cp-submit" class="ph-btn">Publish Movie Project &rarr;</button>
            </div>
          </form>
        </div>

        <div class="ph-card" style="position:sticky;top:86px;">
          <h3 style="margin:0 0 12px;">Posted Projects</h3>
          ${state.myProjects.length ? state.myProjects.map(p => `
            <div style="padding:10px 12px;border:1px solid rgba(255,255,255,0.1);border-radius:12px;margin-bottom:10px;cursor:pointer;" onclick="window.PH.switchSection('my-projects')">
              <strong style="font-size:0.9rem;">${esc(p.projectTitle)}</strong>
              <div style="font-size:0.76rem;color:#94a3b8;margin-top:2px;">${esc(p.projectType)} · ${esc(p.projectLanguage || '')} · ${esc(p.status || 'ACTIVE')}</div>
            </div>
          `).join('') : '<p style="font-size:0.84rem;color:#94a3b8;">No posted projects yet.</p>'}
        </div>
      </div>`;

    const sponsToggle = document.getElementById('ph-cp-enable-sponsorship');
    const sponsBox = document.getElementById('ph-cp-sponsorship-box');
    if (sponsToggle && sponsBox) {
      sponsToggle.addEventListener('change', () => {
        sponsBox.style.display = sponsToggle.checked ? 'block' : 'none';
      });
    }

    document.getElementById('ph-create-project-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const btn = document.getElementById('ph-cp-submit');
      btn.disabled = true;
      btn.textContent = 'Publishing...';
      try {
        const fd = new FormData(ev.target);
        fd.set('proposedTerms', fd.get('expectedReturns') || '');
        const sponsorshipEnabled = Boolean(document.getElementById('ph-cp-enable-sponsorship')?.checked);
        let pitchedBrandId = '';
        if (sponsorshipEnabled) {
          fd.set('openForBrandSponsorship', 'true');
          const cats = fd.getAll('seekingCategories').filter(Boolean);
          const auds = fd.getAll('spnTargetAudience').filter(Boolean);
          const ott = fd.get('ottDistribution');
          const relWin = fd.get('spnReleaseWindow');
          if (ott) fd.set('proposedTerms', ott);
          if (relWin) fd.set('expectedTimeline', relWin);
          const baseNotes = fd.get('productPlacementOpportunity') || '';
          const metaParts = [];
          if (cats.length) metaParts.push('Seeking: ' + cats.join(', '));
          if (auds.length) metaParts.push('Audience: ' + auds.join(', '));
          if (metaParts.length) fd.set('productPlacementOpportunity', (metaParts.join(' | ') + (baseNotes ? '\n' + baseNotes : '')).trim());
          const brandSel = document.getElementById('ph-cp-pitch-brand');
          pitchedBrandId = brandSel?.value || '';
          const pitchedBrandName = brandSel?.selectedOptions?.[0]?.dataset?.name || '';
          if (pitchedBrandName) fd.set('pitchedBrandName', pitchedBrandName);
        } else {
          fd.set('openForBrandSponsorship', 'false');
          fd.delete('sponsorshipTier');
          fd.delete('sponsorshipTargetBudget');
          fd.delete('productPlacementOpportunity');
          fd.delete('pitchedBrandId');
          fd.delete('pitchedBrandName');
        }
        const savedProj = await api('/api/production-house/projects', { method: 'POST', body: fd });
        if (sponsorshipEnabled && pitchedBrandId && savedProj?.id) {
          await api(`/api/production-house/bph/projects/${savedProj.id}/pitch-brand`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              brandId: Number(pitchedBrandId),
              sponsorshipTier: fd.get('sponsorshipTier') || 'Associate Sponsor',
              offeredAmount: fd.get('sponsorshipTargetBudget') || 0,
              promotionBrief: fd.get('productPlacementOpportunity') || fd.get('logline') || ''
            })
          }).catch(() => {});
          toast('Movie Project published & sponsorship request sent to Brand Dashboard → Promotion!');
        } else if (sponsorshipEnabled) {
          toast('Movie Project published & open for Brand Sponsorship in Brand Dashboard → Promotion!');
        } else {
          toast('Movie Project created in Production House Dashboard!');
        }
        await switchSection('my-projects');
      } catch (err) {
        toast(err.message, true);
        btn.disabled = false;
        btn.textContent = 'Publish Movie Project →';
      }
    });
  }

  // ==================== FIND CASTING COMPANIES ====================
  async function renderCastingCompanies(root) {
    root.innerHTML = `
      <div class="ph-card">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:14px;">
          <div>
            <h2 style="margin:0 0 4px;">Find Verified Casting Companies</h2>
            <p style="margin:0;font-size:0.84rem;color:#94a3b8;">Search casting partners by city, language, experience, and work type (Film, Web Series, Ads).</p>
          </div>
          <div style="display:flex;gap:8px;align-items:center;">
            ${!isApproved() ? '<span class="ph-pill ph-pill-amber">🔒 Approval required to send Face Requests</span>' : ''}
            <button type="button" class="ph-btn-outline"
              onclick="const p=document.getElementById('ph-cc-filter-panel');const open=p.style.display==='none';p.style.display=open?'grid':'none';this.textContent=open?'Hide Filter ▲':'Filter ▼';">Filter ▼</button>
          </div>
        </div>
        <div id="ph-cc-filter-panel" class="ph-grid-3" style="display:none;margin-bottom:4px;">
          <input id="cc-q" class="ph-input" placeholder="Search company name, keyword...">
          <input id="cc-city" class="ph-input" placeholder="City / State (e.g., Mumbai)">
          <input id="cc-lang" class="ph-input" placeholder="Language (e.g., Hindi, Telugu)">
          <input id="cc-exp" type="number" min="0" class="ph-input" placeholder="Min experience (years)">
          <select id="cc-work" class="ph-select">
            <option value="">All Work Types</option>
            <option value="Film">Film</option>
            <option value="Web Series">Web Series</option>
            <option value="Ad">Ads &amp; Commercials</option>
          </select>
          <button type="button" id="cc-filter-btn" class="ph-btn">Search Casting Companies</button>
        </div>
      </div>
      <div id="cc-list" class="ph-grid-2"></div>`;

    async function loadCompanies() {
      const qs = new URLSearchParams({
        q: document.getElementById('cc-q').value.trim(),
        city: document.getElementById('cc-city').value.trim(),
        language: document.getElementById('cc-lang').value.trim(),
        minExperienceYears: document.getElementById('cc-exp').value.trim(),
        workType: document.getElementById('cc-work').value.trim()
      });
      const list = await api('/api/production-house/casting-companies?' + qs.toString());
      state.castingCompanies = list || [];
      const el = document.getElementById('cc-list');
      if (!list.length) {
        el.innerHTML = '<div class="ph-card">No matching verified Casting Companies found.</div>';
        return;
      }
      const canSend = isApproved();
      el.innerHTML = list.map(c => {
        const rawLogo = String(c.companyLogoPath || c.logoUrl || '').trim();
        const logoSrc = rawLogo ? (rawLogo.startsWith('http') || rawLogo.startsWith('/') ? rawLogo : '/' + rawLogo) : '';
        const initial = esc((c.companyName || 'C').charAt(0).toUpperCase());
        return `
        <div class="ph-card" style="margin-bottom:0;display:flex;flex-direction:column;justify-content:space-between;gap:12px;">
          <div>
            <div style="display:flex;align-items:center;gap:12px;">
              ${logoSrc
                ? `<img src="${esc(logoSrc)}" alt="${esc(c.companyName)}" style="width:52px;height:52px;border-radius:12px;object-fit:cover;border:1px solid rgba(52,211,153,0.4);flex-shrink:0;" onerror="this.style.display='none';this.nextElementSibling.style.display='flex';"><div style="display:none;width:52px;height:52px;border-radius:12px;background:rgba(16,185,129,0.18);border:1px solid rgba(52,211,153,0.35);align-items:center;justify-content:center;font-weight:900;font-size:1.25rem;color:#34d399;flex-shrink:0;">${initial}</div>`
                : `<div style="display:flex;width:52px;height:52px;border-radius:12px;background:rgba(16,185,129,0.18);border:1px solid rgba(52,211,153,0.35);align-items:center;justify-content:center;font-weight:900;font-size:1.25rem;color:#34d399;flex-shrink:0;">${initial}</div>`}
              <div style="min-width:0;">
                <h3 style="margin:0 0 4px;">${esc(c.companyName)} ${c.verifiedBadge ? '<span class="ph-pill ph-pill-green">✓ Verified</span>' : ''}</h3>
                <div style="font-size:0.8rem;color:#94a3b8;">${esc(c.organizationType)} · ${esc(c.city || '')}${c.state ? ', ' + esc(c.state) : ''} ${c.experienceYears ? '· ' + c.experienceYears + ' yrs exp' : ''}</div>
              </div>
            </div>
            <p style="font-size:0.84rem;color:#cbd5e1;margin:10px 0 8px;">${esc(c.companyDescription || 'Full-service casting studio.')}</p>
            <div style="font-size:0.78rem;color:#94a3b8;"><strong>Work Types:</strong> ${esc(c.projectTypesInterest)}</div>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="button" class="ph-btn-outline" onclick="window.PH.viewCastingCompany(${c.id})">View Profile</button>
            <button type="button" class="ph-btn" ${canSend ? '' : 'disabled title="Verification approval required"'} onclick="window.PH.startFaceRequestFor(${c.id})">
              ${canSend ? 'Send Requirement →' : '🔒 Locked Until Approved'}
            </button>
          </div>
        </div>`;
      }).join('');
    }
    document.getElementById('cc-filter-btn')?.addEventListener('click', loadCompanies);
    await loadCompanies();
  }

  window.PH.viewCastingCompany = async (id) => {
    const c = await api('/api/production-house/casting-companies/' + id);
    const canSend = isApproved();
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <h3 style="margin:0;">${esc(c.companyName)} ${c.verifiedBadge ? '<span class="ph-pill ph-pill-green">✓ Verified</span>' : ''}</h3>
        <button type="button" class="ph-btn-outline" onclick="window.PH.closeModal()">✕ Close</button>
      </div>
      <div style="font-size:0.86rem;color:#cbd5e1;line-height:1.7;">
        <div><strong>Representative:</strong> ${esc(c.representativeName || '—')}</div>
        <div><strong>City / State:</strong> ${esc(c.city || '')}, ${esc(c.state || '')} ${esc(c.country || '')}</div>
        <div><strong>Experience:</strong> ${c.experienceYears ? c.experienceYears + ' years (Est. ' + c.yearEstablished + ')' : '—'}</div>
        <div><strong>Work Types:</strong> ${esc(c.projectTypesInterest)}</div>
        <div><strong>Talent Focus:</strong> ${esc(c.talentSought)}</div>
        ${c.website ? `<div><strong>Website:</strong> <a href="${esc(c.website)}" target="_blank" rel="noopener noreferrer" style="color:#34d399;">${esc(c.website)}</a></div>` : ''}
        <p style="margin-top:10px;">${esc(c.companyDescription || '')}</p>
      </div>
      <div style="display:flex;justify-content:flex-end;gap:10px;margin-top:16px;">
        <button type="button" class="ph-btn" ${canSend ? '' : 'disabled'} onclick="window.PH.closeModal();window.PH.startFaceRequestFor(${c.id})">
          ${canSend ? 'Send Face Requirement →' : '🔒 Locked Until Approved'}
        </button>
      </div>
    `);
  };

  window.PH.startFaceRequestFor = async (ccId) => {
    state._preselectedCompanyId = ccId;
    await switchSection('create-request');
  };

  // ==================== CREATE FACE REQUEST (APPROVED ONLY) ====================
  async function renderCreateRequest(root) {
    if (!isApproved()) {
      root.innerHTML = `${renderVerificationBanner()}
        <div class="ph-card">
          <h3 style="margin:0 0 6px;">🔒 Face Request Option Locked</h3>
          <p style="margin:0;font-size:0.88rem;color:#cbd5e1;">Only <strong>Approved &amp; Verified</strong> Production Houses can send Face Requests to Casting Companies. Both UI and server block requests until Admin approves your application.</p>
        </div>`;
      return;
    }

    const companies = state.castingCompanies.length
      ? state.castingCompanies
      : await api('/api/production-house/casting-companies');
    state.castingCompanies = companies;
    const myProjects = (state.myProjects && state.myProjects.length)
      ? state.myProjects
      : await api('/api/production-house/projects').catch(() => []);
    state.myProjects = myProjects || [];
    const preId = state._preselectedCompanyId;
    const preProj = state._preselectedProject;
    state._preselectedProject = null;
    const selectedProjTitle = preProj?.projectTitle || '';

    state.msgFilter = state.msgFilter || 'ALL';
    state.msgSearch = state.msgSearch || '';

    root.innerHTML = `
      <div class="ph-card">
        <h2 style="margin:0 0 6px;">Create Face Request</h2>
        <p style="margin:0 0 16px;font-size:0.86rem;color:#94a3b8;">Define full movie details &amp; character briefs and send to one or multiple Casting Companies. Zero actor fee applies to every casting call.</p>
        <form id="ph-face-req-form">
          <div class="ph-grid-2" style="margin-bottom:16px;">
            <div>
              <label class="ph-lbl">Project Name *</label>
              ${state.myProjects.length ? `
                <select id="fr-proj-select" class="ph-select" required>
                  <option value="">-- Select Existing Project --</option>
                  ${state.myProjects.map(p => `<option value="${esc(p.projectTitle)}" data-id="${esc(p.id)}" ${selectedProjTitle === p.projectTitle ? 'selected' : ''}>${esc(p.projectTitle)}${p.projectType ? ' (' + esc(p.projectType) + ')' : ''}</option>`).join('')}
                  <option value="__CUSTOM__">+ Enter New Project Name</option>
                </select>
                <input id="fr-proj-name" class="ph-input" required value="${esc(selectedProjTitle)}" placeholder="Enter new project name..." style="margin-top:6px;display:${selectedProjTitle && !state.myProjects.some(p => p.projectTitle === selectedProjTitle) ? 'block' : 'none'};">
              ` : `<input id="fr-proj-name" class="ph-input" required value="${esc(selectedProjTitle)}" placeholder="e.g., Monsoon Chronicles">`}
            </div>
            <div>
              <label class="ph-lbl">Project Type *</label>
              <select id="fr-proj-type" class="ph-select" required>
                <option value="Film" ${preProj && /film|movie/i.test(preProj.projectType) ? 'selected' : ''}>Feature Film</option>
                <option value="Web Series" ${preProj && /series/i.test(preProj.projectType) ? 'selected' : ''}>Web Series</option>
                <option value="Ad" ${preProj && /ad|commercial/i.test(preProj.projectType) ? 'selected' : ''}>Ad / Commercial</option>
              </select>
            </div>
            <div><label class="ph-lbl">Primary Language *</label><input id="fr-language" class="ph-input" value="${esc(preProj?.projectLanguage || 'Hindi')}" placeholder="e.g., Hindi, Tamil, Kannada"></div>
            <div><label class="ph-lbl">Shoot Location</label><input id="fr-shoot-location" class="ph-input" placeholder="e.g., Mumbai, Maharashtra"></div>
            <div><label class="ph-lbl">Audition Start Date</label><input id="fr-aud-start" type="date" class="ph-input"></div>
            <div><label class="ph-lbl">Audition End Date</label><input id="fr-aud-end" type="date" class="ph-input"></div>
            <div><label class="ph-lbl">Shoot Start Date</label><input id="fr-shoot-start" type="date" class="ph-input"></div>
            <div><label class="ph-lbl">Shoot End Date</label><input id="fr-shoot-end" type="date" class="ph-input"></div>
            <div style="grid-column:1/-1;">
              <label class="ph-lbl">Movie Synopsis / Storyline</label>
              <textarea id="fr-synopsis" rows="2" class="ph-textarea" placeholder="Brief synopsis for the Casting Company and public Casting Call post...">${esc(preProj?.logline || '')}</textarea>
            </div>
            <div>
              <label class="ph-lbl">Optional Reference Images / Script Pages (multiple allowed)</label>
              <input id="fr-ref-files" type="file" multiple accept=".pdf,.jpg,.jpeg,.png,.doc,.docx" class="ph-input">
            </div>
            <div>
              <label class="ph-lbl">Reference &amp; Script Visibility</label>
              <select id="fr-ref-vis" class="ph-select">
                <option value="PRIVATE_SELECTED_ONLY" selected>🔒 Confidential, shared only with selected actors / Casting Company</option>
                <option value="PUBLIC">🌐 Share publicly on Casting Call page</option>
              </select>
            </div>
            <div style="grid-column:1/-1;">
              <label class="ph-lbl">Brief Notes to Casting Company</label>
              <textarea id="fr-notes" rows="2" class="ph-textarea" placeholder="Tone, shoot city, union/non-union preferences..."></textarea>
            </div>
          </div>

          <div style="display:flex;justify-content:space-between;align-items:center;margin:18px 0 10px;">
            <h3 style="margin:0;color:#34d399;">Characters Needed</h3>
            <button type="button" id="fr-add-char" class="ph-btn-outline">+ Add Character</button>
          </div>
          <div id="fr-chars-wrap"></div>

          <div style="margin:18px 0 10px;">
            <h3 style="margin:0 0 8px;color:#34d399;">Select Casting Company / Companies *</h3>
            <div class="ph-grid-2">
              ${companies.map(c => `
                <label style="display:flex;align-items:center;gap:10px;padding:10px 12px;border:1px solid rgba(255,255,255,0.12);border-radius:10px;cursor:pointer;">
                  <input type="checkbox" class="fr-cc-chk" value="${c.id}" ${preId === c.id ? 'checked' : ''}>
                  <span><strong>${esc(c.companyName)}</strong> <small style="color:#94a3b8;">(${esc(c.city || 'India')})</small></span>
                </label>
              `).join('') || '<p style="color:#fca5a5;">No approved Casting Companies available yet.</p>'}
            </div>
          </div>

          <div style="display:flex;justify-content:flex-end;margin-top:20px;">
            <button type="submit" id="fr-submit-btn" class="ph-btn">Send Face Request &rarr;</button>
          </div>
        </form>
      </div>`;

    const charsWrap = document.getElementById('fr-chars-wrap');
    function addCharRow() {
      const idx = charsWrap.querySelectorAll('.fr-char-row').length + 1;
      const box = document.createElement('div');
      box.className = 'ph-card fr-char-row';
      box.style.background = 'rgba(7,11,22,0.75)';
      box.innerHTML = `
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
          <strong style="color:#fbbf24;">Character #${idx}</strong>
          ${idx > 1 ? '<button type="button" class="ph-btn-danger rm-char">Remove</button>' : ''}
        </div>
        <div class="ph-grid-3">
          <div><label class="ph-lbl">Character Name *</label><input class="ph-input ch-name" required placeholder="e.g., Inspector Kabir"></div>
          <div><label class="ph-lbl">Gender</label>
            <select class="ph-select ch-gender"><option value="Any">Any</option><option value="Male">Male</option><option value="Female">Female</option><option value="Other">Other</option></select>
          </div>
          <div><label class="ph-lbl">Faces Needed</label><input type="number" min="1" value="1" class="ph-input ch-cnt"></div>
          <div><label class="ph-lbl">Age Min</label><input type="number" min="1" max="100" value="20" class="ph-input ch-amin"></div>
          <div><label class="ph-lbl">Age Max</label><input type="number" min="1" max="100" value="35" class="ph-input ch-amax"></div>
          <div><label class="ph-lbl">Budget per Actor (INR)</label><input type="number" min="0" class="ph-input ch-budget" placeholder="e.g., 50000"></div>
          <div><label class="ph-lbl">Language(s)</label><input class="ph-input ch-lang" placeholder="Hindi, English"></div>
          <div style="grid-column:span 2;"><label class="ph-lbl">Look or Skills Needed</label><input class="ph-input ch-skills" placeholder="Athletic, horseback riding, theatre background"></div>
          <div style="grid-column:1/-1;"><label class="ph-lbl">Role Description</label><textarea rows="2" class="ph-textarea ch-desc" placeholder="Arc, screen time, emotional range..."></textarea></div>
        </div>`;
      box.querySelector('.rm-char')?.addEventListener('click', () => box.remove());
      charsWrap.appendChild(box);
    }
    addCharRow();
    document.getElementById('fr-add-char')?.addEventListener('click', addCharRow);

    const projSel = document.getElementById('fr-proj-select');
    const projNameInp = document.getElementById('fr-proj-name');
    if (projSel && projNameInp) {
      const applySelectedProject = (title) => {
        const proj = state.myProjects.find(p => String(p.projectTitle || '') === String(title || ''));
        if (!proj) return;
        const typeSel = document.getElementById('fr-proj-type');
        if (typeSel && proj.projectType) {
          if (/series/i.test(proj.projectType)) typeSel.value = 'Web Series';
          else if (/ad|commercial/i.test(proj.projectType)) typeSel.value = 'Ad';
          else typeSel.value = 'Film';
        }
        const langInp = document.getElementById('fr-language');
        if (langInp && proj.projectLanguage) langInp.value = proj.projectLanguage;
        const shootStartInp = document.getElementById('fr-shoot-start');
        if (shootStartInp && proj.shootingStartDate) shootStartInp.value = String(proj.shootingStartDate).slice(0, 10);
        const synInp = document.getElementById('fr-synopsis');
        if (synInp) synInp.value = proj.logline || proj.projectDetails || synInp.value || '';
        const notesInp = document.getElementById('fr-notes');
        if (notesInp && !notesInp.value) {
          const parts = [];
          if (proj.directorName) parts.push('Director: ' + proj.directorName);
          if (proj.producerName) parts.push('Producer: ' + proj.producerName);
          if (proj.genre) parts.push('Genre: ' + proj.genre);
          if (proj.expectedTimeline) parts.push('Timeline: ' + proj.expectedTimeline);
          if (parts.length) notesInp.value = parts.join(' · ');
        }
      };
      if (projSel.value && projSel.value !== '__CUSTOM__') {
        applySelectedProject(projSel.value);
      }
      projSel.addEventListener('change', () => {
        if (projSel.value === '__CUSTOM__') {
          projNameInp.value = '';
          projNameInp.style.display = 'block';
          projNameInp.focus();
          return;
        }
        projNameInp.style.display = 'none';
        projNameInp.value = projSel.value;
        if (projSel.value) applySelectedProject(projSel.value);
      });
    }

    document.getElementById('ph-face-req-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const ccIds = Array.from(document.querySelectorAll('.fr-cc-chk:checked')).map(cb => Number(cb.value));
      if (!ccIds.length) { toast('Select at least one Casting Company.', true); return; }
      const characters = Array.from(document.querySelectorAll('.fr-char-row')).map(r => ({
        name: r.querySelector('.ch-name').value.trim(),
        gender: r.querySelector('.ch-gender').value,
        actorsNeeded: Number(r.querySelector('.ch-cnt').value || 1),
        ageMin: Number(r.querySelector('.ch-amin').value || 18),
        ageMax: Number(r.querySelector('.ch-amax').value || 45),
        budgetPerActor: r.querySelector('.ch-budget').value ? Number(r.querySelector('.ch-budget').value) : null,
        language: r.querySelector('.ch-lang').value.trim(),
        lookOrSkills: r.querySelector('.ch-skills').value.trim(),
        roleDescription: r.querySelector('.ch-desc').value.trim()
      }));

      const fd = new FormData();
      fd.set('projectName', document.getElementById('fr-proj-name').value.trim());
      fd.set('projectType', document.getElementById('fr-proj-type').value);
      fd.set('synopsis', document.getElementById('fr-synopsis')?.value.trim() || '');
      fd.set('language', document.getElementById('fr-language')?.value.trim() || '');
      fd.set('shootLocation', document.getElementById('fr-shoot-location')?.value.trim() || '');
      fd.set('referenceVisibility', document.getElementById('fr-ref-vis')?.value || 'PRIVATE_SELECTED_ONLY');
      fd.set('auditionStartDate', document.getElementById('fr-aud-start').value);
      fd.set('auditionEndDate', document.getElementById('fr-aud-end').value);
      fd.set('shootStartDate', document.getElementById('fr-shoot-start').value);
      fd.set('shootEndDate', document.getElementById('fr-shoot-end').value);
      fd.set('notes', document.getElementById('fr-notes').value.trim());
      fd.set('castingCompanyIds', JSON.stringify(ccIds));
      fd.set('charactersJson', JSON.stringify(characters));
      const files = document.getElementById('fr-ref-files')?.files || [];
      for (const f of files) fd.append('referenceFiles', f);

      const btn = document.getElementById('fr-submit-btn');
      btn.disabled = true;
      btn.textContent = 'Sending...';
      try {
        await api('/api/production-house/face-requests', { method: 'POST', body: fd });
        state._preselectedCompanyId = null;
        toast('Face Request sent successfully!');
        await switchSection('face-requests');
      } catch (err) {
        toast(err.message, true);
        btn.disabled = false;
        btn.textContent = 'Send Face Request →';
      }
    });
  }

  // ==================== LIVE REQUEST TRACKING HELPERS ====================
  function fmtTrackTs(ts) {
    if (!ts) return '';
    return String(ts).replace('T', ' ').slice(0, 16);
  }

  function stepColors(st) {
    const u = String(st || 'PENDING').toUpperCase();
    if (u === 'DONE') return { icon: '✓', bg: 'rgba(16,185,129,0.14)', border: 'rgba(52,211,153,0.45)', color: '#6ee7b7' };
    if (u === 'PARTIAL' || u === 'CURRENT') return { icon: '●', bg: 'rgba(59,130,246,0.15)', border: 'rgba(96,165,250,0.5)', color: '#93c5fd' };
    if (u === 'REJECTED' || u === 'CANCELLED') return { icon: '✕', bg: 'rgba(239,68,68,0.15)', border: 'rgba(248,113,113,0.45)', color: '#fecaca' };
    return { icon: '○', bg: 'rgba(15,23,42,0.55)', border: 'rgba(255,255,255,0.08)', color: '#94a3b8' };
  }

  function renderPhTrackerHtml(r) {
    const t = r.tracking || {};
    const steps = t.steps || [];
    const timeline = t.timeline || [];
    const pct = Number(t.progressPercent || 0);
    const viewed = Boolean(r.castingViewed || t.castingViewed);
    const ccAcceptedReq = r.status !== 'SENT' && r.status !== 'REJECTED' && r.status !== 'CANCELLED';
    const agrSt = String(r.agreementStatus || 'PENDING');
    const needPhAgree = ccAcceptedReq && Boolean(r.agreementCcAccepted || t.agreementCcAccepted) && !(r.agreementPhAccepted || t.agreementPhAccepted);
    const needPay = ['SENT', 'PENDING', 'FAILED'].includes(String(r.paymentRequestStatus || '').toUpperCase());

    return `
      <details class="ph-live-tracker" style="margin-top:14px;border:1px solid rgba(52,211,153,0.28);border-radius:12px;background:rgba(15,23,42,0.72);">
        <summary style="cursor:pointer;list-style:none;padding:10px 14px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
            <strong style="font-size:0.86rem;color:#f8fafc;">📍 Live Status &amp; Studio Tracking</strong>
            <span class="ph-pill ${ccAcceptedReq ? 'ph-pill-green' : (r.status === 'REJECTED' ? 'ph-pill-red' : 'ph-pill-amber')}">${ccAcceptedReq ? '✓ Request Accepted' : (r.status === 'REJECTED' ? '✕ Request Declined' : '⏳ Awaiting Studio Accept')}</span>
            <span style="font-size:0.78rem;font-weight:800;color:#34d399;">${pct}% Complete</span>
          </div>
          <span class="ph-pill ph-pill-blue" style="font-size:0.72rem;">Show / Hide Tracker ▾</span>
        </summary>
        <div style="padding:0 14px 14px 14px;border-top:1px solid rgba(52,211,153,0.16);margin-top:2px;padding-top:12px;">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:8px;">
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
            <span class="ph-pill ${viewed ? 'ph-pill-green' : 'ph-pill-amber'}">${viewed ? '👁 Seen by Casting Studio' + (r.castingViewedAt ? ' · ' + esc(fmtTrackTs(r.castingViewedAt)) : '') : '⏳ Not Viewed by Studio Yet'}</span>
            <span class="ph-pill ${agrSt === 'BOTH_ACCEPTED' ? 'ph-pill-green' : (agrSt === 'CC_ACCEPTED' || agrSt === 'PH_ACCEPTED' ? 'ph-pill-blue' : 'ph-pill-amber')}">${agrSt === 'BOTH_ACCEPTED' ? '✓ Payment Terms Agreed by Both' : (agrSt === 'CC_ACCEPTED' ? '✓ CC Accepted Payment Terms (Your Turn!)' : (agrSt === 'PH_ACCEPTED' ? '✓ You Accepted Payment Terms' : 'Payment Terms Pending'))}</span>
          </div>
        </div>

        <div style="height:6px;background:rgba(255,255,255,0.08);border-radius:999px;overflow:hidden;margin-bottom:10px;">
          <div style="width:${pct}%;height:100%;background:linear-gradient(90deg,#10b981,#38bdf8);transition:width .3s ease;"></div>
        </div>

        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;padding:9px 11px;border-radius:9px;background:rgba(59,130,246,0.1);border:1px solid rgba(96,165,250,0.25);margin-bottom:10px;font-size:0.81rem;">
          <div>
            <div><strong style="color:#f8fafc;">What’s Happening:</strong> <span style="color:#e2e8f0;">${esc(t.currentHeadline || r.status)}</span></div>
            <div style="color:#fde68a;margin-top:2px;"><strong>Next Step for You:</strong> ${esc(t.nextActionForPh || '—')}</div>
          </div>
          ${needPhAgree ? `<button type="button" class="ph-btn" onclick="window.PH_FINANCE?.openFaceRequestFinance(${r.id}, 'agreement')">✓ Review &amp; Accept Payment Terms</button>` : ''}
          ${needPay ? `<button type="button" class="ph-btn" onclick="window.PH_FINANCE?.openFaceRequestFinance(${r.id}, 'payment')">💳 Pay Payment Request Now</button>` : ''}
        </div>

        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(160px,1fr));gap:8px;">
          ${steps.map((s, idx) => {
            const c = stepColors(s.state);
            return `
              <div style="padding:8px 10px;border-radius:9px;background:${c.bg};border:1px solid ${c.border};font-size:0.75rem;">
                <div style="display:flex;align-items:center;gap:5px;font-weight:800;color:${c.color};">
                  <span>${c.icon}</span>
                  <span>${idx + 1}. ${esc(s.label)}</span>
                </div>
                <div style="color:#cbd5e1;margin-top:3px;line-height:1.35;">${esc(s.detail || '')}</div>
                ${s.timestamp ? `<div style="color:#94a3b8;font-size:0.69rem;margin-top:3px;">${esc(fmtTrackTs(s.timestamp))}</div>` : ''}
              </div>`;
          }).join('')}
        </div>

        ${timeline.length ? `
          <details style="margin-top:9px;">
            <summary style="cursor:pointer;font-size:0.77rem;color:#93c5fd;font-weight:700;">View Activity &amp; Timestamp Log (${timeline.length})</summary>
            <div style="margin-top:6px;display:grid;gap:4px;">
              ${timeline.map(ev => `
                <div style="font-size:0.74rem;padding:5px 8px;border-radius:7px;background:rgba(15,23,42,0.5);border:1px solid rgba(255,255,255,0.06);">
                  <strong style="color:#e2e8f0;">${esc(ev.actor)}</strong> · <span style="color:#cbd5e1;">${esc(ev.summary)}</span>
                  <span style="color:#94a3b8;float:right;">${esc(fmtTrackTs(ev.at))}</span>
                </div>
              `).join('')}
            </div>
          </details>` : ''}
        </div>
      </details>`;
  }

  // ==================== MY FACE REQUESTS ====================
  async function renderFaceRequests(root) {
    const reqs = await api('/api/production-house/face-requests');
    state.faceRequests = reqs || [];
    root.innerHTML = `
      <div class="ph-card">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;">
          <div>
            <h2 style="margin:0 0 4px;">My Face Requests &amp; Live Tracking</h2>
            <p style="margin:0;font-size:0.84rem;color:#94a3b8;">Track live whether the Casting Company viewed, accepted, or signed Payment Terms &rarr; Auditions &rarr; Profiles Shared &rarr; Escrow &rarr; Completed.</p>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="button" class="ph-btn-outline" onclick="window.PH.refreshActiveSection()">↻ Refresh Tracking</button>
            ${isApproved() ? '<button type="button" class="ph-btn" onclick="window.PH.switchSection(\'create-request\')">+ New Face Request</button>' : ''}
          </div>
        </div>
      </div>
      ${reqs.length ? reqs.map(r => `
        <div class="ph-card">
          <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:10px;">
            <div>
              <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                <h3 style="margin:0;">${esc(r.projectName)}</h3>
                <span class="ph-pill ${statusPillClass(r.status)}">${esc(r.status)}</span>
              </div>
              <div style="font-size:0.8rem;color:#94a3b8;margin-top:4px;">
                ${esc(r.requestCode)} · ${esc(r.projectType)} · Casting Company: <strong>${esc(r.castingCompanyName)}</strong> (${esc(r.castingCompanyCity || '')})
              </div>
              <div style="font-size:0.78rem;color:#94a3b8;margin-top:2px;">
                Auditions: ${esc(r.auditionStartDate || '—')} to ${esc(r.auditionEndDate || '—')} · Shoot: ${esc(r.shootStartDate || '—')} to ${esc(r.shootEndDate || '—')}
              </div>
              ${r.rejectionReason ? `<div style="font-size:0.82rem;color:#fecaca;margin-top:6px;">Rejection Reason: ${esc(r.rejectionReason)}</div>` : ''}
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;">
              <button type="button" class="ph-btn" onclick="window.PH_FINANCE?.openFaceRequestFinance(${r.id}, 'payment')">💳 Payments &amp; Agreement</button>
              <button type="button" class="ph-btn-outline" onclick="window.PH.openChatForRequest(${r.id})">💬 Messages</button>
              ${r.sharedProfilesCount ? `<button type="button" class="ph-btn" onclick="window.PH.switchSection('shortlisted')">Review Profiles (${r.sharedProfilesCount})</button>` : ''}
              ${(isApproved() && r.status !== 'COMPLETED' && r.status !== 'REJECTED' && r.status !== 'CANCELLED') ? `
                <button type="button" class="ph-btn-amber" onclick="window.PH.reqMore(${r.id})">Request More Profiles</button>
                <button type="button" class="ph-btn-outline" onclick="window.PH.markCompleted(${r.id})">✓ Mark Completed</button>
              ` : ''}
            </div>
          </div>

          ${renderPhTrackerHtml(r)}

          <div style="margin-top:12px;display:flex;gap:8px;flex-wrap:wrap;">
            ${(r.characters || []).map(ch => `
              <div style="padding:7px 11px;border-radius:10px;background:rgba(30,41,59,0.65);border:1px solid rgba(255,255,255,0.08);font-size:0.78rem;">
                <strong>${esc(ch.name)}</strong> (${esc(ch.gender)}, ${ch.ageMin}-${ch.ageMax} yrs · ${ch.actorsNeeded} face${ch.actorsNeeded > 1 ? 's' : ''})
                ${ch.budgetPerActor ? ' · ' + inr(ch.budgetPerActor) : ''}
              </div>
            `).join('')}
          </div>
        </div>
      `).join('') : '<div class="ph-card">You have not created any Face Requests yet.</div>'}`;
  }

  window.PH.reqMore = async (id) => {
    const note = prompt('Optional note on what additional faces/skills you need:', 'Please share more shortlisted profiles matching the age range.');
    if (note === null) return;
    await api(`/api/production-house/face-requests/${id}/request-more`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ note })
    });
    toast('Requested more profiles from Casting Company.');
    await switchSection('face-requests');
  };

  window.PH.markCompleted = async (id) => {
    await api(`/api/production-house/face-requests/${id}/complete`, { method: 'POST' });
    toast('Face Request marked Completed!');
    await switchSection('face-requests');
  };

  // ==================== SHORTLISTED PROFILES, CONFIRMED ACTORS & BOOKED ACTORS ====================
  async function renderShortlisted(root, confirmedOnly) {
    const [all, reqs] = await Promise.all([
      api('/api/production-house/shortlisted-profiles'),
      api('/api/production-house/face-requests')
    ]);
    state.shortlisted = all || [];
    state.faceRequests = reqs || [];
    const isConfirmedLike = (sp) => {
      const dec = String(sp.phDecision || '').toUpperCase();
      const bk = String(sp.bookingStatus || '').toUpperCase();
      return dec === 'SELECTED' || Boolean(sp.contactReleased) || ['OFFER_SENT', 'OFFER_ACCEPTED', 'ADVANCE_PAID', 'CONFIRMED'].includes(bk);
    };
    const shortlistCount = all.filter(sp => !isConfirmedLike(sp)).length;
    const confirmedCount = all.filter(isConfirmedLike).length;
    const baseList = confirmedOnly ? all.filter(isConfirmedLike) : all.filter(sp => !isConfirmedLike(sp));
    const badgeShort = document.getElementById('badge-shortlisted');
    const badgeConf = document.getElementById('badge-confirmed');
    if (badgeShort) badgeShort.textContent = String(shortlistCount);
    if (badgeConf) badgeConf.textContent = String(confirmedCount);
    const movieNames = Array.from(new Set(baseList.map(sp => sp.projectName).filter(Boolean)));
    const filterKey = confirmedOnly ? 'confirmedMovieFilter' : 'shortlistedMovieFilter';
    const selectedMovie = state[filterKey] || 'ALL';
    const list = selectedMovie === 'ALL' ? baseList : baseList.filter(sp => sp.projectName === selectedMovie);

    // Group by Project + Character
    const groups = new Map();
    list.forEach(sp => {
      const key = `${sp.projectName} — ${sp.characterName}`;
      if (!groups.has(key)) groups.set(key, []);
      groups.get(key).push(sp);
    });

    // Confirmed requests that can be sent to Casting Company
    const confirmableReqs = (reqs || []).filter(r =>
      (selectedMovie === 'ALL' || r.projectName === selectedMovie) &&
      (r.shortlistedProfiles || []).some(sp => String(sp.phDecision || '').toUpperCase() === 'SELECTED')
    );

    const bookedOffers = (reqs || []).flatMap(r => (r.bookingOffers || []).map(o => ({ ...o, projectName: r.projectName, requestCode: r.requestCode, castingCompanyName: r.castingCompanyName })));

    root.innerHTML = `
      <div class="ph-card">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
          <div>
            <h2 style="margin:0 0 4px;">${confirmedOnly ? 'Confirmed &amp; Booked Actors' : 'Shortlisted Profiles'}</h2>
            <p style="margin:0;font-size:0.84rem;color:#6B7280;">${confirmedOnly ? 'Confirmed actors are automatically sent to the Casting Company. Use Agreement &amp; Pay Fee on each profile below.' : 'Review shared profiles only — full actor database &amp; direct actor contact remain private to Casting Companies.'}</p>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
            <div style="display:inline-flex;gap:6px;padding:4px;border:1px solid #E5E7EB;border-radius:10px;background:#F9FAFB;">
              <button type="button" class="${!confirmedOnly ? 'ph-btn' : 'ph-btn-outline'}" style="padding:6px 12px;font-size:0.8rem;border-radius:7px;" onclick="window.PH.switchSection('shortlisted')">Shortlisted (${shortlistCount})</button>
              <button type="button" class="${confirmedOnly ? 'ph-btn' : 'ph-btn-outline'}" style="padding:6px 12px;font-size:0.8rem;border-radius:7px;" onclick="window.PH.switchSection('confirmed')">Confirmed Actors (${confirmedCount})</button>
            </div>
            <select class="ph-select" style="width:auto;min-width:170px;" onchange="window.PH.filterMovieList('${filterKey}', this.value)">
              <option value="ALL" ${selectedMovie === 'ALL' ? 'selected' : ''}>All Movies (${baseList.length})</option>
              ${movieNames.map(name => `<option value="${esc(name)}" ${selectedMovie === name ? 'selected' : ''}>${esc(name)} (${baseList.filter(sp => sp.projectName === name).length})</option>`).join('')}
            </select>
          </div>
        </div>
      </div>
      ${list.length ? Array.from(groups.entries()).map(([groupLabel, items]) => `
        <div class="ph-card">
          <h3 style="margin:0 0 12px;color:#34d399;">${esc(groupLabel)} (${items.length})</h3>
          <div class="ph-grid-2">
            ${items.map(sp => {
              const ap = sp.artistProfile || {};
              const posts = Array.isArray(sp.artistPosts) ? sp.artistPosts : [];
              const works = Array.isArray(sp.previousWorks) ? sp.previousWorks : [];
              const badges = [
                ap.profileVerified || ap.verificationStatus === 'APPROVED' ? '<span class="ph-pill ph-pill-green">✓ Verified Artist</span>' : '',
                ap.showcaseBadge ? '<span class="ph-pill ph-pill-blue">★ Showcase</span>' : '',
                ap.platinumTier ? '<span class="ph-pill ph-pill-amber">Platinum</span>' : '',
                ap.risingStar ? '<span class="ph-pill ph-pill-blue">Rising Star</span>' : '',
                ap.auditionRating ? `<span class="ph-pill ph-pill-amber">★ ${esc(ap.auditionRating)}/5 Audition</span>` : ''
              ].filter(Boolean).join('');
              const phys = [ap.height ? `Height: ${ap.height}` : '', ap.complexion ? `Look: ${ap.complexion}` : ''].filter(Boolean).join(' · ');
              return `
              <div style="border:1px solid rgba(255,255,255,0.1);border-radius:14px;padding:14px;background:rgba(7,11,22,0.72);">
                <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:10px;">
                  <div style="display:flex;gap:10px;align-items:center;">
                    <img src="${esc(sp.avatarUrl || '/images/talent-actor.jpg')}" alt="${esc(sp.actorName)}" style="width:54px;height:54px;border-radius:12px;object-fit:cover;">
                    <div>
                      <strong style="font-size:0.98rem;">${esc(sp.actorName)}</strong>
                      <div style="font-size:0.78rem;color:#94a3b8;">${esc(ap.category || 'Artist')}${ap.experienceCategory ? ` · ${esc(ap.experienceCategory)}` : ''}</div>
                      <div style="font-size:0.78rem;color:#94a3b8;">${esc(sp.gender || '')}, ${esc(sp.age || '—')} yrs · ${esc(sp.city || '')}</div>
                      <div style="font-size:0.76rem;color:#cbd5e1;">Languages: ${esc(sp.languages || '—')}</div>
                    </div>
                  </div>
                  <div style="display:flex;flex-direction:column;align-items:flex-end;gap:4px;">
                    <span class="ph-pill ${statusPillClass(sp.phDecision)}">${esc(sp.phDecision)}</span>
                    ${sp.confirmationSent ? '<span class="ph-pill ph-pill-green">✓ Sent to CC</span>' : ''}
                    ${sp.bookingStatus && sp.bookingStatus !== 'NONE' ? `<span class="ph-pill ph-pill-blue">${esc(sp.bookingStatus)}</span>` : ''}
                  </div>
                </div>
                ${badges ? `<div style="display:flex;gap:5px;flex-wrap:wrap;margin-top:8px;">${badges}</div>` : ''}
                <div style="font-size:0.82rem;color:#cbd5e1;margin:10px 0;display:grid;gap:4px;">
                  ${ap.bio ? `<div style="color:#e2e8f0;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden;"><strong>Bio:</strong> ${esc(ap.bio)}</div>` : ''}
                  <div><strong>Skills:</strong> ${esc(sp.skills || ap.expertise || '—')}</div>
                  ${phys ? `<div style="font-size:0.77rem;color:#94a3b8;">${esc(phys)}</div>` : ''}
                  <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:2px;">
                    <span style="font-size:0.75rem;padding:2px 8px;border-radius:999px;background:rgba(56,189,248,0.12);border:1px solid rgba(56,189,248,0.28);color:#7dd3fc;">🎬 ${posts.length} Posts &amp; Reels</span>
                    <span style="font-size:0.75rem;padding:2px 8px;border-radius:999px;background:rgba(16,185,129,0.12);border:1px solid rgba(16,185,129,0.28);color:#6ee7b7;">🏆 ${works.length} Previous Works</span>
                    ${ap.availabilityLabel ? `<span style="font-size:0.75rem;padding:2px 8px;border-radius:999px;background:rgba(255,255,255,0.06);color:#cbd5e1;">📅 ${esc(ap.availabilityLabel)}</span>` : ''}
                  </div>
                  <div><strong>Casting Company Note:</strong> ${esc(sp.castingNotes || 'Recommended by ' + sp.castingCompanyName)}</div>
                  ${sp.phNotes ? `<div style="color:#fde68a;"><strong>Your Note:</strong> ${esc(sp.phNotes)}</div>` : ''}
                </div>
                ${confirmedOnly && isApproved() ? (() => {
                  const parentFr = (reqs || []).find(r => r.id === sp.faceRequestId);
                  const prStatus = String(parentFr?.paymentStatus || sp.paymentStatus || '').toUpperCase();
                  const bk = String(sp.bookingStatus || '').toUpperCase();
                  const consent = String(sp.consentStatus || '').toUpperCase();
                  const feePaid = ['PAID', 'FUNDS_CONFIRMED', 'OFFLINE_PENDING_APPROVAL', 'PARTIALLY_REFUNDED', 'REFUNDED'].includes(prStatus) || sp.contactReleasePaymentId != null;
                  const contactLocked = Boolean(sp.contactReleased) || consent === 'ALLOWED' || ['OFFER_SENT', 'OFFER_ACCEPTED', 'ADVANCE_PAID', 'CONFIRMED', 'COMPLETED'].includes(bk) || feePaid;
                  return `<div style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:10px;">
                    <button type="button" class="ph-btn-outline" style="border-color:rgba(56,189,248,0.45);color:#7dd3fc;" onclick="window.PH.openShortlistedArtistModal(${sp.id}, true)">👤 View Full Profile, Posts &amp; Works</button>
                    ${sp.showreelUrl ? `<a href="${esc(sp.showreelUrl)}" target="_blank" rel="noopener noreferrer" class="ph-btn-outline" style="text-decoration:none;">🎬 Showreel ↗</a>` : ''}
                    ${sp.auditionVideoUrl ? `<a href="${esc(sp.auditionVideoUrl)}" target="_blank" rel="noopener noreferrer" class="ph-btn-outline" style="text-decoration:none;">🎥 Audition Video ↗</a>` : ''}
                    ${sp.faceRequestId ? `<button type="button" class="ph-btn" onclick="window.PH_FINANCE?.openFaceRequestFinance(${sp.faceRequestId}, 'agreement')">💳 Agreement &amp; Pay Fee</button>` : ''}
                    ${contactLocked
                      ? `<span class="ph-badge ph-badge-emerald" style="align-self:center;padding:5px 10px;">🔒 ${sp.contactReleased ? 'Contact Released — Locked' : 'Fee Paid — Locked'}</span>`
                      : `<button type="button" class="ph-btn-danger" onclick="window.PH.revertToShortlist(${sp.id}, '${esc(sp.actorName)}')">↩ Move Back to Shortlist</button>`}
                  </div>`;
                })() : `<div style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:10px;">
                  <button type="button" class="ph-btn-outline" style="border-color:rgba(56,189,248,0.45);color:#7dd3fc;" onclick="window.PH.openShortlistedArtistModal(${sp.id}, ${confirmedOnly ? 'true' : 'false'})">👤 View Full Profile, Posts &amp; Works</button>
                  ${sp.showreelUrl ? `<a href="${esc(sp.showreelUrl)}" target="_blank" rel="noopener noreferrer" class="ph-btn-outline" style="text-decoration:none;">🎬 Showreel ↗</a>` : ''}
                  ${sp.auditionVideoUrl ? `<a href="${esc(sp.auditionVideoUrl)}" target="_blank" rel="noopener noreferrer" class="ph-btn-outline" style="text-decoration:none;">🎥 Audition Video ↗</a>` : ''}
                </div>`}
                ${!confirmedOnly && isApproved() ? `
                  <div style="display:flex;gap:6px;flex-wrap:wrap;">
                    <button type="button" class="ph-btn" onclick="window.PH.decideProfile(${sp.id}, 'SELECT')">✓ Confirm</button>
                    <button type="button" class="ph-btn-amber" onclick="window.PH.decideProfile(${sp.id}, 'HOLD')">⏸ Hold</button>
                    <button type="button" class="ph-btn-danger" onclick="window.PH.decideProfile(${sp.id}, 'REJECT')">✕ Reject</button>
                    <button type="button" class="ph-btn-outline" onclick="window.PH.decideProfile(${sp.id}, 'REQUEST_MORE')">+ More Profiles</button>
                  </div>` : ''}
              </div>
            `;
            }).join('')}
          </div>
        </div>
      `).join('') : `<div class="ph-card">${confirmedOnly ? 'No actors selected/confirmed yet.' : 'No shortlisted profiles have been shared by Casting Companies yet.'}</div>`}
      ${confirmedOnly ? `
        <div class="ph-card">
          <h3 style="margin:0 0 10px;color:#38bdf8;">Booked Actors &amp; Booking Status (${bookedOffers.length})</h3>
          ${bookedOffers.length ? `
            <div style="display:grid;gap:8px;">
              ${bookedOffers.map(o => `
                <div style="padding:10px 12px;border:1px solid rgba(255,255,255,0.1);border-radius:10px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;align-items:center;">
                  <div>
                    <strong>${esc(o.actorName)}</strong> — ${esc(o.roleName)} <small style="color:#94a3b8;">(${esc(o.projectName)} · via ${esc(o.castingCompanyName)})</small>
                    <div style="font-size:0.78rem;color:#94a3b8;">Fee: ${inr(o.totalFeeAmount)} · Advance: ${inr(o.advanceAmount)} · Shoot: ${esc(o.shootStartDate || '—')} to ${esc(o.shootEndDate || '—')}</div>
                  </div>
                  <span class="ph-pill ${statusPillClass(o.status === 'CONFIRMED' ? 'COMPLETED' : o.status)}">${esc(o.status)}</span>
                </div>
              `).join('')}
            </div>` : '<p style="margin:0;font-size:0.84rem;color:#94a3b8;">No Booking Offers issued by Casting Company yet.</p>'}
        </div>` : ''}`;
  }

  window.PH.revertToShortlist = async (spId, actorName) => {
    if (!confirm(`Move ${actorName || 'this actor'} back to Shortlisted Profiles? This removes the confirmation from Casting Company as well.`)) return;
    try {
      await api(`/api/ph/contact-release/confirmed/${spId}/revert`, { method: 'POST' });
      toast(`${actorName || 'Actor'} moved back to Shortlisted Profiles!`);
      await window.PH.refreshActiveSection();
    } catch (err) { toast(err.message || 'Unable to move actor back to shortlist.', true); }
  };
  window.PH.sendConfirmedList = async (faceRequestId) => {
    try {
      await api(`/api/production-house/face-requests/${faceRequestId}/confirmed-list`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({})
      });
      toast('Confirmed Actors list sent to Casting Company!');
      await switchSection('confirmed');
    } catch (err) {
      toast(err.message, true);
    }
  };

  window.PH.openShortlistedArtistModal = (spId, confirmedOnly) => {
    const sp = (state.shortlisted || []).find(item => Number(item.id) === Number(spId));
    if (!sp) {
      toast('Artist profile details not loaded yet.', true);
      return;
    }
    const ap = sp.artistProfile || {};
    const posts = Array.isArray(sp.artistPosts) ? sp.artistPosts : [];
    const works = Array.isArray(sp.previousWorks) ? sp.previousWorks : [];
    const isDirectVideo = (url) => /\.(mp4|webm|mov|m4v)(\?|$)/i.test(String(url || '')) || String(url || '').startsWith('/uploads/');
    const tierBadges = [
      ap.profileVerified || ap.verificationStatus === 'APPROVED' ? '<span class="ph-pill ph-pill-green">✓ Verified Artist</span>' : '',
      ap.showcaseBadge ? '<span class="ph-pill ph-pill-blue">★ Showcase</span>' : '',
      ap.platinumTier ? '<span class="ph-pill ph-pill-amber">Platinum</span>' : '',
      ap.featuredTier ? '<span class="ph-pill ph-pill-blue">Featured</span>' : '',
      ap.risingStar ? '<span class="ph-pill ph-pill-blue">Rising Star</span>' : '',
      ap.availabilityLabel ? `<span class="ph-pill ph-pill-green">${esc(ap.availabilityLabel)}</span>` : ''
    ].filter(Boolean).join('');

    const attrRow = (label, val) => val
      ? `<div style="padding:8px 10px;border-radius:10px;background:rgba(255,255,255,0.03);border:1px solid rgba(255,255,255,0.08);">
           <div style="font-size:0.72rem;color:#94a3b8;text-transform:uppercase;letter-spacing:0.04em;">${esc(label)}</div>
           <div style="font-size:0.84rem;color:#f1f5f9;margin-top:2px;">${esc(val)}</div>
         </div>` : '';

    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;margin-bottom:14px;">
        <div style="display:flex;gap:12px;align-items:center;">
          <img src="${esc(sp.avatarUrl || '/images/talent-actor.jpg')}" alt="${esc(sp.actorName)}" style="width:72px;height:72px;border-radius:14px;object-fit:cover;border:1px solid rgba(255,255,255,0.16);">
          <div>
            <h3 style="margin:0 0 4px;">${esc(sp.actorName)}</h3>
            <div style="font-size:0.82rem;color:#cbd5e1;">
              ${esc(ap.category || 'Artist')}${ap.secondaryRoles ? ` · ${esc(ap.secondaryRoles)}` : ''} · ${esc(sp.gender || '')}, ${esc(sp.age || '—')} yrs · ${esc(sp.city || '')}
            </div>
            <div style="font-size:0.78rem;color:#94a3b8;margin-top:2px;">
              For <strong>${esc(sp.projectName)}</strong> — Character: <strong>${esc(sp.characterName)}</strong> · Shared by ${esc(sp.castingCompanyName)}
            </div>
            ${tierBadges ? `<div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:6px;">${tierBadges}</div>` : ''}
          </div>
        </div>
        <button type="button" class="ph-btn-outline" onclick="window.PH.closeModal()">✕ Close</button>
      </div>

      <div style="padding:8px 12px;border-radius:10px;background:rgba(56,189,248,0.08);border:1px solid rgba(56,189,248,0.22);font-size:0.78rem;color:#bae6fd;margin-bottom:14px;">
        🔒 Privacy Policy: Full portfolio, posts, and credits are shared for casting evaluation. Direct actor contact (phone &amp; email) remains with ${esc(sp.castingCompanyName)}.
      </div>

      <div style="display:grid;gap:14px;">
        <div style="border:1px solid rgba(255,255,255,0.1);border-radius:12px;padding:12px;background:rgba(7,11,22,0.6);">
          <h4 style="margin:0 0 8px;color:#34d399;">1. Artist Profile &amp; Attributes</h4>
          ${ap.bio ? `<p style="margin:0 0 10px;font-size:0.85rem;color:#e2e8f0;line-height:1.5;">${esc(ap.bio)}</p>` : '<p style="margin:0 0 10px;font-size:0.82rem;color:#94a3b8;">No bio written by artist yet.</p>'}
          <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(175px,1fr));gap:8px;">
            ${attrRow('Category', ap.category)}
            ${attrRow('Experience Level', ap.experienceCategory)}
            ${attrRow('Expertise / Specialization', ap.expertise)}
            ${attrRow('Skills', sp.skills)}
            ${attrRow('Languages', sp.languages)}
            ${attrRow('Agency / Representation', ap.agencyName || 'Independent / Direct')}
            ${attrRow('Height / Weight', [ap.height, ap.weight].filter(Boolean).join(' · '))}
            ${attrRow('Eye / Hair / Look', [ap.eyeColor, ap.hairColor, ap.complexion].filter(Boolean).join(' · '))}
            ${attrRow('Tags / Keywords', ap.keywords)}
          </div>
          ${(ap.portfolioUrl || sp.showreelUrl) ? `
            <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:10px;">
              ${ap.portfolioUrl ? `<a href="${esc(ap.portfolioUrl)}" target="_blank" rel="noopener noreferrer" class="ph-btn-outline" style="text-decoration:none;">🌐 Portfolio Link ↗</a>` : ''}
              ${sp.showreelUrl ? `<a href="${esc(sp.showreelUrl)}" target="_blank" rel="noopener noreferrer" class="ph-btn-outline" style="text-decoration:none;">🎬 Main Showreel ↗</a>` : ''}
              ${sp.auditionVideoUrl ? `<a href="${esc(sp.auditionVideoUrl)}" target="_blank" rel="noopener noreferrer" class="ph-btn-outline" style="text-decoration:none;">🎥 Audition Video ↗</a>` : ''}
            </div>` : ''}
        </div>

        <div style="border:1px solid rgba(255,255,255,0.1);border-radius:12px;padding:12px;background:rgba(7,11,22,0.6);">
          <h4 style="margin:0 0 8px;color:#fbbf24;">2. Casting Company &amp; Audition Assessment</h4>
          <div style="font-size:0.84rem;color:#e2e8f0;display:grid;gap:6px;">
            <div><strong>Casting Studio Note:</strong> ${esc(sp.castingNotes || 'Recommended by ' + sp.castingCompanyName)}</div>
            ${(ap.auditionRating || ap.auditionMode || ap.auditionNotes) ? `
              <div style="padding:8px 10px;border-radius:8px;background:rgba(251,191,36,0.08);border:1px solid rgba(251,191,36,0.2);">
                <div><strong>Audition Evaluation:</strong> ${ap.auditionRating ? `★ ${esc(ap.auditionRating)}/5` : 'Evaluated'} ${ap.auditionMode ? `(${esc(ap.auditionMode)})` : ''} ${ap.auditionStatus ? `· ${esc(ap.auditionStatus)}` : ''}</div>
                ${ap.auditionNotes ? `<div style="margin-top:3px;color:#fde68a;">${esc(ap.auditionNotes)}</div>` : ''}
              </div>` : ''}
            ${sp.auditionVideoUrl && isDirectVideo(sp.auditionVideoUrl) ? `
              <video controls preload="metadata" style="width:100%;max-height:240px;border-radius:10px;margin-top:4px;background:#000;" src="${esc(sp.auditionVideoUrl)}"></video>` : ''}
            ${sp.phNotes ? `<div style="color:#fde68a;"><strong>Your Decision Note:</strong> ${esc(sp.phNotes)}</div>` : ''}
          </div>
        </div>

        <div style="border:1px solid rgba(255,255,255,0.1);border-radius:12px;padding:12px;background:rgba(7,11,22,0.6);">
          <h4 style="margin:0 0 8px;color:#7dd3fc;">3. Artist Posts, Videos &amp; Reels (${posts.length})</h4>
          ${posts.length ? `
            <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:10px;">
              ${posts.map(post => `
                <div style="padding:10px;border-radius:10px;border:1px solid rgba(255,255,255,0.09);background:rgba(255,255,255,0.02);display:grid;gap:6px;">
                  <div style="display:flex;justify-content:space-between;gap:6px;align-items:flex-start;">
                    <strong style="font-size:0.86rem;">${esc(post.title || 'Uploaded Reel')}</strong>
                    <span class="ph-pill ph-pill-blue">${esc(post.videoType || post.category || 'POST')}</span>
                  </div>
                  <div style="font-size:0.75rem;color:#94a3b8;">
                    ${[post.category, post.durationLabel, post.uploadedAt].filter(Boolean).map(esc).join(' · ') || 'Portfolio Upload'}
                  </div>
                  ${post.description ? `<div style="font-size:0.8rem;color:#cbd5e1;">${esc(post.description)}</div>` : ''}
                  ${post.videoUrl ? (isDirectVideo(post.videoUrl)
                    ? `<video controls preload="metadata" style="width:100%;max-height:170px;border-radius:8px;background:#000;" src="${esc(post.videoUrl)}"></video>`
                    : `<a href="${esc(post.videoUrl)}" target="_blank" rel="noopener noreferrer" class="ph-btn-outline" style="text-decoration:none;justify-self:start;">▶ Watch Video / Post ↗</a>`)
                  : ''}
                </div>
              `).join('')}
            </div>` : '<p style="margin:0;font-size:0.82rem;color:#94a3b8;">No uploaded posts or portfolio reels yet.</p>'}
        </div>

        <div style="border:1px solid rgba(255,255,255,0.1);border-radius:12px;padding:12px;background:rgba(7,11,22,0.6);">
          <h4 style="margin:0 0 8px;color:#6ee7b7;">4. Previous Works &amp; Credits (${works.length})</h4>
          ${works.length ? `
            <div style="display:grid;gap:8px;">
              ${works.map(w => `
                <div style="padding:10px 12px;border-radius:10px;border:1px solid rgba(255,255,255,0.08);background:rgba(255,255,255,0.02);display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;align-items:center;">
                  <div>
                    <strong style="font-size:0.86rem;">${esc(w.title || 'Project Credit')}</strong>
                    ${w.projectType ? `<small style="color:#94a3b8;"> (${esc(w.projectType)})</small>` : ''}
                    <div style="font-size:0.78rem;color:#cbd5e1;">
                      Role: <strong>${esc(w.roleName || 'Artist')}</strong>
                      ${w.productionHouseName ? ` · Production: ${esc(w.productionHouseName)}` : ''}
                      ${w.studioName ? ` · Studio/Venue: ${esc(w.studioName)}` : ''}
                      ${w.date ? ` · ${esc(w.date)}` : ''}
                    </div>
                  </div>
                  <span class="ph-pill ph-pill-green">${esc(w.status || 'CREDIT')}</span>
                </div>
              `).join('')}
            </div>` : '<p style="margin:0;font-size:0.82rem;color:#94a3b8;">No prior platform project credits recorded yet.</p>'}
        </div>
      </div>

      ${!confirmedOnly && isApproved() ? `
        <div style="display:flex;gap:8px;flex-wrap:wrap;justify-content:flex-end;margin-top:16px;padding-top:12px;border-top:1px solid rgba(255,255,255,0.1);">
          <button type="button" class="ph-btn" onclick="window.PH.decideProfile(${sp.id}, 'SELECT')">✓ Confirm Actor</button>
          <button type="button" class="ph-btn-amber" onclick="window.PH.decideProfile(${sp.id}, 'HOLD')">⏸ Hold</button>
          <button type="button" class="ph-btn-danger" onclick="window.PH.decideProfile(${sp.id}, 'REJECT')">✕ Reject</button>
          <button type="button" class="ph-btn-outline" onclick="window.PH.decideProfile(${sp.id}, 'REQUEST_MORE')">+ Request More</button>
        </div>` : ''}
    `);
  };

  window.PH.decideProfile = async (spId, decision) => {
    const note = decision === 'REJECT' || decision === 'REQUEST_MORE'
      ? (prompt('Optional note for Casting Company:', '') || '') : '';
    try {
      await api(`/api/production-house/shortlisted-profiles/${spId}/decision`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ decision, note })
      });
      closeModal();
      toast('Profile decision updated: ' + decision);
      await switchSection(state.section);
    } catch (err) {
      toast(err.message, true);
    }
  };

  // ==================== RAISE FUNDS & INVESTORS (APPROVED PRODUCTION HOUSES ONLY) ====================
  async function renderInvestments(root) {
    if (!isApproved()) {
      root.innerHTML = `${renderVerificationBanner()}
        <div class="ph-card">
          <h3 style="margin:0 0 6px;">🔒 Fundraising &amp; Investor Tools Locked</h3>
          <p style="margin:0;font-size:0.88rem;color:#cbd5e1;">Only <strong>Approved &amp; Verified Production Houses</strong> can create production fundraising rounds, upload Section 42 / PAS-4 compliance decks, and pitch Investors.</p>
        </div>`;
      return;
    }

    const [projects, pitchProfile, fundReqs, investors, requests, deals, txns, capTable, payouts] = await Promise.all([
      api('/api/production-house/investments/projects'),
      api('/api/production-house/investments/pitch-profile'),
      api('/api/production-house/investments/fundraising-requests'),
      api('/api/production-house/investments/investors'),
      api('/api/production-house/investments/requests'),
      api('/api/production-house/investments/deals'),
      api('/api/production-house/investments/escrow-transactions'),
      api('/api/production-house/investments/cap-table'),
      api('/api/production-house/investments/payouts')
    ]);
    state.invProjects = projects || [];
    state.invPitchProfile = pitchProfile || {};
    state.invFundraisingReqs = fundReqs || [];
    state.invInvestors = investors || [];
    state.invRequests = requests || [];
    state.invDeals = deals || [];
    state.invTransactions = txns || [];
    state.invCapTable = capTable || {};
    state.invPayouts = payouts || [];

    const tabs = [
      ['projects', `Production Projects (${state.invProjects.length})`],
      ['compliance', `Section 42 Pitch Profile (${esc(state.invPitchProfile.adminApprovalStatus || state.invPitchProfile.approvalStatus || 'NOT_SUBMITTED')})`],
      ['fundraising', `Admin Approvals (${state.invFundraisingReqs.length})`],
      ['investors', `Find Investors (${state.invInvestors.length})`],
      ['requests', `Requests & Pitches (${state.invRequests.length})`],
      ['deals', `Deal Rooms (${state.invDeals.length})`],
      ['ledger', 'Escrow, Cap Table & Payouts']
    ];

    root.innerHTML = `
      <div class="ph-card">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:12px;">
          <div>
            <h2 style="margin:0 0 4px;">Raise Funds &amp; Investor Relations</h2>
            <p style="margin:0;font-size:0.84rem;color:#94a3b8;">Exclusive Production House capital raising — submit production slates for Admin clearance, fulfill Section 42 PAS-4 compliance, pitch verified investors, and manage Escrow Deal Rooms.</p>
          </div>
          <span class="ph-pill ph-pill-green">✓ Verified Producer Capital Access</span>
        </div>
        <div class="ph-tabs">
          ${tabs.map(([k, lbl]) => `<button type="button" class="ph-tab ${state.invTab === k ? 'active' : ''}" data-inv-tab="${k}">${lbl}</button>`).join('')}
        </div>
      </div>
      <div id="ph-inv-body"></div>`;

    root.querySelectorAll('.ph-tab[data-inv-tab]').forEach(btn => {
      btn.addEventListener('click', () => {
        state.invTab = btn.dataset.invTab;
        renderInvestments(root);
      });
    });

    const body = document.getElementById('ph-inv-body');
    if (state.invTab === 'projects') renderInvProjects(body);
    else if (state.invTab === 'compliance') renderInvCompliance(body);
    else if (state.invTab === 'fundraising') renderInvFundraising(body);
    else if (state.invTab === 'investors') renderInvDirectory(body);
    else if (state.invTab === 'requests') renderInvRequests(body);
    else if (state.invTab === 'deals') renderInvDeals(body);
    else renderInvLedger(body);
  }

  function renderInvProjects(body) {
    body.innerHTML = `
      <div class="ph-grid-2">
        <div class="ph-card">
          <h3 style="margin:0 0 12px;">Create Film / Series Production Project</h3>
          <form id="ph-inv-proj-form" style="display:flex;flex-direction:column;gap:10px;">
            <div><label class="ph-lbl">Project Title *</label><input name="projectTitle" class="ph-input" required placeholder="e.g., Horizon Rising"></div>
            <div class="ph-grid-2">
              <div><label class="ph-lbl">Type</label><select name="projectType" class="ph-select"><option>Feature Film</option><option>Web Series</option><option>Documentary</option></select></div>
              <div><label class="ph-lbl">Genre</label><input name="genre" class="ph-input" value="Thriller"></div>
              <div><label class="ph-lbl">Language</label><input name="projectLanguage" class="ph-input" value="Hindi"></div>
              <div><label class="ph-lbl">Production Stage</label><select name="productionStage" class="ph-select"><option>Pre-production</option><option>Casting Open</option><option>Production</option><option>Post-production</option></select></div>
              <div><label class="ph-lbl">Total Budget (INR)</label><input type="number" min="0" name="totalEstimatedBudget" class="ph-input" value="10000000"></div>
              <div><label class="ph-lbl">Funding Goal (INR)</label><input type="number" min="1" name="fundingGoal" class="ph-input" required value="5000000"></div>
            </div>
            <div><label class="ph-lbl">Expected Returns / Terms</label><input name="expectedReturns" class="ph-input" placeholder="e.g., 18% Equity + Priority OTT Recoupment"></div>
            <div><label class="ph-lbl">Logline / Investment Hook</label><textarea name="logline" rows="2" class="ph-textarea" placeholder="Commercial positioning, distribution plan..."></textarea></div>
            <button type="submit" class="ph-btn">Create Production Project</button>
          </form>
        </div>
        <div class="ph-card">
          <h3 style="margin:0 0 12px;">Your Fundraising Projects</h3>
          ${state.invProjects.length ? state.invProjects.map(p => `
            <div style="border:1px solid rgba(255,255,255,0.1);border-radius:12px;padding:12px;margin-bottom:10px;">
              <div style="display:flex;justify-content:space-between;align-items:center;">
                <strong>${esc(p.projectTitle)}</strong>
                <span class="ph-pill ${statusPillClass(p.fundraisingApprovalStatus)}">${esc(p.fundraisingApprovalStatus)}</span>
              </div>
              <div style="font-size:0.78rem;color:#94a3b8;margin:4px 0;">${esc(p.projectType)} · ${esc(p.genre)} · Goal: ${inr(p.fundingGoal)} · Raised: ${inr(p.amountRaised)}</div>
              <button type="button" class="ph-btn-amber" onclick="window.PH.submitProjectForAdminApproval(${p.id}, ${Number(p.fundingGoal || 0)})">Submit for Admin Fundraising Approval</button>
            </div>
          `).join('') : '<p style="color:#94a3b8;">No production fundraising projects created yet.</p>'}
        </div>
      </div>`;

    document.getElementById('ph-inv-proj-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        const fd = new FormData(ev.target);
        const payload = Object.fromEntries(fd.entries());
        payload.proposedTerms = payload.expectedReturns || 'Equity / Revenue Share';
        await api('/api/production-house/investments/projects', {
          method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload)
        });
        toast('Production project created!');
        await switchSection('investments');
      } catch (err) { toast(err.message, true); }
    });
  }

  window.PH.submitProjectForAdminApproval = async (projectId, defaultAmt) => {
    const amt = prompt('Enter Required Investment Amount (INR):', String(defaultAmt || 5000000));
    if (!amt) return;
    try {
      await api('/api/production-house/investments/fundraising-requests', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          projectId,
          requiredInvestmentAmount: Number(amt),
          investmentPurpose: 'Film production, cast & distribution print',
          investmentVisibility: 'PUBLIC'
        })
      });
      toast('Submitted to Super Admin for Fundraising approval!');
      await switchSection('investments');
    } catch (err) { toast(err.message, true); }
  };

  function renderInvCompliance(body) {
    const p = state.invPitchProfile || {};
    const st = p.adminApprovalStatus || p.approvalStatus || 'NOT_SUBMITTED';
    body.innerHTML = `
      <div class="ph-card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
          <h3 style="margin:0;">Section 42 PAS-4 &amp; Pitch Profile Compliance</h3>
          <span class="ph-pill ${statusPillClass(st)}">${esc(st)}</span>
        </div>
        <form id="ph-pitch-profile-form" class="ph-grid-2">
          <div><label class="ph-lbl">Financial Year</label><input name="financialYear" class="ph-input" value="${esc(p.financialYear || 'FY 2026-27')}"></div>
          <div><label class="ph-lbl">Linked Production Project (optional)</label>
            <select name="projectId" class="ph-select">
              <option value="">All Production Projects</option>
              ${state.invProjects.map(pr => `<option value="${pr.id}" ${p.projectId === pr.id ? 'selected' : ''}>${esc(pr.projectTitle)}</option>`).join('')}
            </select>
          </div>
          <div><label class="ph-lbl">Certificate of Incorporation URL *</label><input id="pp-cert-url" name="incorporationCertificateUrl" class="ph-input" required value="${esc(p.incorporationCertificateUrl || '')}" placeholder="Upload below or paste URL"></div>
          <div><label class="ph-lbl">Upload Incorporation Cert</label><input type="file" id="pp-cert-file" class="ph-input"></div>
          <div><label class="ph-lbl">Registered Valuer Report URL *</label><input id="pp-val-url" name="registeredValuerReportUrl" class="ph-input" required value="${esc(p.registeredValuerReportUrl || '')}" placeholder="Upload below or paste URL"></div>
          <div><label class="ph-lbl">Upload Valuer Report</label><input type="file" id="pp-val-file" class="ph-input"></div>
          <div><label class="ph-lbl">Board Resolution URL *</label><input id="pp-board-url" name="boardResolutionUrl" class="ph-input" required value="${esc(p.boardResolutionUrl || '')}" placeholder="Upload below or paste URL"></div>
          <div><label class="ph-lbl">Upload Board Resolution</label><input type="file" id="pp-board-file" class="ph-input"></div>
          <div style="grid-column:1/-1;display:flex;justify-content:flex-end;">
            <button type="submit" class="ph-btn">Submit Section 42 Certificates to Admin</button>
          </div>
        </form>
      </div>`;

    const bindUpload = (fileId, targetId, docType) => {
      document.getElementById(fileId)?.addEventListener('change', async (ev) => {
        const f = ev.target.files?.[0];
        if (!f) return;
        const fd = new FormData();
        fd.set('file', f);
        fd.set('docType', docType);
        const res = await api('/api/production-house/investments/compliance-upload', { method: 'POST', body: fd });
        document.getElementById(targetId).value = res.url || '';
        toast('Uploaded ' + docType + ' file.');
      });
    };
    bindUpload('pp-cert-file', 'pp-cert-url', 'INCORPORATION_CERTIFICATE');
    bindUpload('pp-val-file', 'pp-val-url', 'VALUER_REPORT');
    bindUpload('pp-board-file', 'pp-board-url', 'BOARD_RESOLUTION');

    document.getElementById('ph-pitch-profile-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        const payload = Object.fromEntries(new FormData(ev.target).entries());
        if (!payload.projectId) delete payload.projectId;
        await api('/api/production-house/investments/pitch-profile', {
          method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload)
        });
        toast('Section 42 Pitch Profile submitted for Super Admin approval!');
        await switchSection('investments');
      } catch (err) { toast(err.message, true); }
    });
  }

  function renderInvFundraising(body) {
    body.innerHTML = `<div class="ph-card"><h3 style="margin:0 0 12px;">Admin Fundraising Clearance History</h3>
      ${state.invFundraisingReqs.length ? state.invFundraisingReqs.map(r => `
        <div style="padding:10px;border:1px solid rgba(255,255,255,0.1);border-radius:10px;margin-bottom:8px;">
          <div style="display:flex;justify-content:space-between;">
            <strong>${esc(r.projectTitle)}</strong>
            <span class="ph-pill ${statusPillClass(r.status)}">${esc(r.status)}</span>
          </div>
          <div style="font-size:0.8rem;color:#94a3b8;margin-top:4px;">Target: ${inr(r.requiredInvestmentAmount)} · Visibility: ${esc(r.investmentVisibility)} ${r.adminReviewNote ? '· Admin Note: ' + esc(r.adminReviewNote) : ''}</div>
        </div>
      `).join('') : '<p style="color:#94a3b8;">No fundraising requests submitted yet.</p>'}</div>`;
  }

  function renderInvDirectory(body) {
    const approvedProjects = state.invProjects.filter(p => String(p.fundraisingApprovalStatus || '').toUpperCase() === 'APPROVED');
    body.innerHTML = `
      <div class="ph-card">
        <h3 style="margin:0 0 6px;">Discover Verified Investors</h3>
        <p style="font-size:0.82rem;color:#94a3b8;margin:0 0 12px;">Send direct pitches from your Admin-approved fundraising projects.</p>
        <div class="ph-grid-2">
          ${state.invInvestors.length ? state.invInvestors.map(inv => `
            <div style="border:1px solid rgba(255,255,255,0.1);border-radius:12px;padding:12px;background:rgba(7,11,22,0.7);">
              <div style="display:flex;justify-content:space-between;">
                <strong>${esc(inv.investorName || inv.firmName)}</strong>
                ${inv.featured ? '<span class="ph-pill ph-pill-amber">★ Featured</span>' : ''}
              </div>
              <div style="font-size:0.78rem;color:#94a3b8;margin:4px 0;">${esc(inv.firmName || 'Angel Investor')} · ${esc(inv.city || '')} · ${esc(inv.investmentModel || 'Equity')}</div>
              <div style="font-size:0.78rem;color:#cbd5e1;margin-bottom:8px;">Ticket: ${inr(inv.minTicketInr)} – ${inr(inv.maxTicketInr)} · Genres: ${esc(inv.preferredGenres || 'All')}</div>
              ${approvedProjects.length ? `<button type="button" class="ph-btn" onclick="window.PH.openPitchInvestor(${inv.investorUserId}, '${esc(inv.investorName || inv.firmName)}')">Send Direct Pitch</button>` : '<span class="ph-pill ph-pill-amber">Approve a Fundraising Project First</span>'}
            </div>
          `).join('') : '<p style="color:#94a3b8;">No verified investors found yet.</p>'}
        </div>
      </div>`;
  }

  window.PH.openPitchInvestor = (investorUserId, investorName) => {
    const approvedProjects = state.invProjects.filter(p => String(p.fundraisingApprovalStatus || '').toUpperCase() === 'APPROVED');
    openModal(`
      <h3 style="margin:0 0 12px;">Pitch ${esc(investorName)}</h3>
      <form id="ph-direct-pitch-form" style="display:flex;flex-direction:column;gap:10px;">
        <div><label class="ph-lbl">Select Approved Project</label>
          <select name="projectId" class="ph-select">${approvedProjects.map(p => `<option value="${p.id}">${esc(p.projectTitle)} (Goal ${inr(p.fundingGoal)})</option>`).join('')}</select>
        </div>
        <div><label class="ph-lbl">Ask Amount (INR)</label><input type="number" min="1" name="askAmount" class="ph-input" required value="2500000"></div>
        <div><label class="ph-lbl">Proposed Terms</label><input name="proposedTerms" class="ph-input" required value="15% Equity Share + Priority Recoupment"></div>
        <div><label class="ph-lbl">Pitch Message</label><textarea name="pitchMessage" rows="3" class="ph-textarea" required>We invite you to evaluate our approved production slate and enter our Deal Room.</textarea></div>
        <div style="display:flex;justify-content:flex-end;gap:8px;">
          <button type="button" class="ph-btn-outline" onclick="window.PH.closeModal()">Cancel</button>
          <button type="submit" class="ph-btn">Send Pitch &rarr;</button>
        </div>
      </form>
    `);
    document.getElementById('ph-direct-pitch-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        const payload = Object.fromEntries(new FormData(ev.target).entries());
        payload.investorUserId = investorUserId;
        await api('/api/production-house/investments/requests', {
          method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload)
        });
        closeModal();
        toast('Direct pitch sent to ' + investorName + '!');
        await switchSection('investments');
      } catch (err) { toast(err.message, true); }
    });
  };

  function renderInvRequests(body) {
    body.innerHTML = `<div class="ph-card"><h3 style="margin:0 0 12px;">Investment Requests &amp; Direct Pitches</h3>
      ${state.invRequests.length ? state.invRequests.map(r => `
        <div style="border:1px solid rgba(255,255,255,0.1);border-radius:12px;padding:12px;margin-bottom:10px;">
          <div style="display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;">
            <div><strong>${esc(r.projectTitle)}</strong> · Investor: <strong>${esc(r.investorName || 'Investor')}</strong></div>
            <span class="ph-pill ${statusPillClass(r.status)}">${esc(r.status)}</span>
          </div>
          <div style="font-size:0.8rem;color:#94a3b8;margin:4px 0;">Ask / Offer: ${inr(r.askAmount)} · Terms: ${esc(r.proposedTerms)}</div>
          <p style="font-size:0.82rem;margin:6px 0;">${esc(r.pitchMessage)}</p>
          ${r.status === 'PENDING' ? `
            <div style="display:flex;gap:8px;flex-wrap:wrap;">
              <button type="button" class="ph-btn" onclick="window.PH.respondInvReq(${r.id}, 'ACCEPT')">✓ Accept &amp; Open Deal Room</button>
              <button type="button" class="ph-btn-danger" onclick="window.PH.respondInvReq(${r.id}, 'REJECT')">✕ Decline</button>
            </div>` : ''}
        </div>
      `).join('') : '<p style="color:#94a3b8;">No investment requests yet.</p>'}</div>`;
  }

  window.PH.respondInvReq = async (id, action) => {
    try {
      await api(`/api/production-house/investments/requests/${id}/respond`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ action, note: action === 'ACCEPT' ? 'Deal Room opened by Production House.' : 'Declined.' })
      });
      toast('Investment request updated.');
      await switchSection('investments');
    } catch (err) { toast(err.message, true); }
  };

  function renderInvDeals(body) {
    body.innerHTML = `<div class="ph-card"><h3 style="margin:0 0 12px;">Active Deal Rooms &amp; Escrow Closing</h3>
      ${state.invDeals.length ? state.invDeals.map(d => `
        <div style="border:1px solid rgba(52,211,153,0.28);border-radius:14px;padding:14px;margin-bottom:12px;background:rgba(7,11,22,0.72);">
          <div style="display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;">
            <div>
              <strong style="font-size:1rem;">${esc(d.projectTitle)} (${esc(d.dealCode)})</strong>
              <div style="font-size:0.8rem;color:#94a3b8;">Investor: ${esc(d.investorName)} · Committed: ${inr(d.committedAmount)} · Escrow Stage: <strong>${esc(d.escrowStatus)}</strong></div>
            </div>
            <span class="ph-pill ${statusPillClass(d.stage)}">${esc(d.stage)}</span>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:12px;">
            <button type="button" class="ph-btn-outline" onclick="window.PH.sendTermSheet(${d.id})">✍ Send Digital Term Sheet</button>
            <button type="button" class="ph-btn-amber" onclick="window.PH.confirmEscrow(${d.id})">✓ Confirm Escrow Funds Received</button>
            <button type="button" class="ph-btn" onclick="window.PH.recordPayout(${d.id})">💰 Distribute ROI Payout</button>
            <button type="button" class="ph-btn-outline" onclick="window.PH.msgDeal(${d.id})">💬 Send Deal Room Message</button>
          </div>
        </div>
      `).join('') : '<p style="color:#94a3b8;">No active Deal Rooms yet.</p>'}</div>`;
  }

  window.PH.sendTermSheet = async (dealId) => {
    const share = prompt('Equity / Revenue Share %:', '12');
    if (share === null) return;
    await api(`/api/production-house/investments/deals/${dealId}/term-sheet`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        termSheetTitle: 'Film Production Equity & Recoupment Term Sheet',
        equityOrSharePercent: share,
        summaryTerms: `${share}% Equity / Priority OTT & Theatrical Recoupment`
      })
    });
    toast('Digital Term Sheet sent to Investor!');
    await switchSection('investments');
  };

  window.PH.confirmEscrow = async (dealId) => {
    await api(`/api/production-house/investments/deals/${dealId}/confirm-receipt`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ utrReference: 'UTR-' + Date.now() })
    });
    toast('Escrow receipt confirmed and project funded balance updated!');
    await switchSection('investments');
  };

  window.PH.recordPayout = async (dealId) => {
    const amt = prompt('Investor Payout Amount (INR):', '500000');
    if (!amt) return;
    await api(`/api/production-house/investments/deals/${dealId}/payouts`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ investorPayoutInr: Number(amt), revenueSource: 'OTT_STREAMING' })
    });
    toast('ROI Payout logged and investor notified!');
    await switchSection('investments');
  };

  window.PH.msgDeal = async (dealId) => {
    const body = prompt('Enter Deal Room message for investor:');
    if (!body) return;
    await api(`/api/production-house/investments/deals/${dealId}/messages`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ body })
    });
    toast('Deal Room message posted!');
  };

  function renderInvLedger(body) {
    const cap = state.invCapTable || {};
    const entries = cap.capTableEntries || [];
    body.innerHTML = `
      <div class="ph-card">
        <h3 style="margin:0 0 10px;">Cap Table Summary — Total Funded: ${inr(cap.totalFundedAmount)}</h3>
        <div style="overflow-x:auto;">
          <table class="ph-table">
            <thead><tr><th>Project</th><th>Investor</th><th>Amount</th><th>Ownership %</th><th>Stage</th></tr></thead>
            <tbody>${entries.map(e => `<tr><td>${esc(e.projectTitle)}</td><td>${esc(e.investorName)}</td><td>${inr(e.committedAmount)}</td><td>${esc(e.equityOrSharePercent || '—')}%</td><td>${esc(e.stage)}</td></tr>`).join('') || '<tr><td colspan="5">No cap table entries yet.</td></tr>'}</tbody>
          </table>
        </div>
      </div>
      <div class="ph-card">
        <h3 style="margin:0 0 10px;">Escrow Transactions (${state.invTransactions.length})</h3>
        <div style="overflow-x:auto;">
          <table class="ph-table">
            <thead><tr><th>Ref</th><th>Project</th><th>Type</th><th>Amount</th><th>Status</th></tr></thead>
            <tbody>${state.invTransactions.map(t => `<tr><td>${esc(t.transactionCode)}</td><td>${esc(t.projectTitle)}</td><td>${esc(t.moduleType)}</td><td>${inr(t.amountInr)}</td><td>${esc(t.status)}</td></tr>`).join('') || '<tr><td colspan="5">No escrow transactions yet.</td></tr>'}</tbody>
          </table>
        </div>
      </div>`;
  }

  // ==================== MESSAGES & NOTIFICATIONS ====================
  window.PH.filterMovieList = (filterKey, value) => {
    state[filterKey] = value || 'ALL';
    const root = document.getElementById('ph-content') || document.querySelector('.ph-content');
    if (root) renderShortlisted(root, filterKey === 'confirmedMovieFilter');
  };
  window.PH.openChatForRequest = async (reqId) => {
    state.activeReqChatId = reqId;
    await switchSection('messages');
  };

  async function renderMessages(root) {
    const [inbox, reqs] = await Promise.all([
      api(`/api/production-house/messages/inbox?q=${encodeURIComponent(state.msgSearch || '')}&status=${encodeURIComponent(state.msgFilter || 'ALL')}`),
      api('/api/production-house/face-requests')
    ]);
    state.faceRequests = reqs || [];
    const threads = inbox.threads || [];
    if (!threads.length && !(reqs || []).length) {
      root.innerHTML = '<div class="ph-card">No Face Request message threads yet.</div>';
      return;
    }
    const activeId = state.activeReqChatId && threads.some(t => t.faceRequestId === state.activeReqChatId)
      ? state.activeReqChatId
      : (threads[0]?.faceRequestId || reqs[0]?.id);
    state.activeReqChatId = activeId;
    const activeThread = threads.find(t => t.faceRequestId === activeId) || {};
    const activeReq = reqs.find(r => r.id === activeId) || {};
    const msgs = activeId ? await api(`/api/production-house/face-requests/${activeId}/messages`) : [];
    const chars = activeReq.characters || [];
    const isReadOnly = Boolean(activeThread.readOnly || ['COMPLETED', 'CANCELLED'].includes(String(activeReq.status || '').toUpperCase()));

    root.innerHTML = `
      <div class="ph-card" style="margin-bottom:14px;">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;">
          <div>
            <h2 style="margin:0;">Messages — Casting Company Threads</h2>
            <small style="color:#94a3b8;">Unread: <strong>${inbox.unreadTotal || 0}</strong> · Actors are contacted only by Casting Companies</small>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <input id="ph-msg-search" class="ph-input" style="width:200px;" placeholder="Search project / studio..." value="${esc(state.msgSearch || '')}">
            <select id="ph-msg-status" class="ph-select" style="width:auto;">
              <option value="ALL" ${state.msgFilter === 'ALL' ? 'selected' : ''}>All Statuses</option>
              <option value="SENT" ${state.msgFilter === 'SENT' ? 'selected' : ''}>Sent</option>
              <option value="ACCEPTED" ${state.msgFilter === 'ACCEPTED' ? 'selected' : ''}>Accepted</option>
              <option value="CASTING_CALL_LIVE" ${state.msgFilter === 'CASTING_CALL_LIVE' ? 'selected' : ''}>Casting Call Live</option>
              <option value="PROFILES_SHARED" ${state.msgFilter === 'PROFILES_SHARED' ? 'selected' : ''}>Profiles Shared</option>
              <option value="BOOKING_IN_PROGRESS" ${state.msgFilter === 'BOOKING_IN_PROGRESS' ? 'selected' : ''}>Booking In Progress</option>
              <option value="COMPLETED" ${state.msgFilter === 'COMPLETED' ? 'selected' : ''}>Completed</option>
            </select>
            <button type="button" id="ph-msg-filter-btn" class="ph-btn-outline">Filter</button>
          </div>
        </div>
      </div>
      <div class="ph-grid-2" style="align-items:start;">
        <div class="ph-card">
          <h3 style="margin:0 0 10px;">Inbox (${threads.length})</h3>
          ${threads.length ? threads.map(t => `
            <button type="button" class="ph-nav-btn ${t.faceRequestId === activeId ? 'active' : ''}" onclick="window.PH.openChatForRequest(${t.faceRequestId})" style="flex-direction:column;align-items:stretch;gap:3px;margin-bottom:6px;">
              <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;">
                <strong>${esc(t.projectName)}</strong>
                <div style="display:flex;gap:5px;align-items:center;">
                  ${t.unreadCount > 0 ? `<span class="ph-pill ph-pill-green">${t.unreadCount} new</span>` : ''}
                  <span class="ph-pill ${statusPillClass(t.requestStatus)}">${esc(t.requestStatus)}</span>
                </div>
              </div>
              <div style="font-size:0.75rem;color:#94a3b8;text-align:left;">Studio: ${esc(t.counterpartyName)} · ${esc(t.lastMessagePreview || '')}</div>
            </button>
          `).join('') : '<p style="color:#94a3b8;">No matching threads.</p>'}
        </div>
        <div class="ph-card" style="display:flex;flex-direction:column;gap:10px;">
          <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:6px;">
            <h3 style="margin:0;">${esc(activeReq.projectName || 'Thread #' + activeId)} — ${esc(activeReq.castingCompanyName || 'Casting Company')}</h3>
            ${isReadOnly ? '<span class="ph-pill ph-pill-amber">🔒 Read-Only (' + esc(activeReq.status) + ')</span>' : ''}
          </div>
          <div style="max-height:360px;overflow-y:auto;padding:10px;background:rgba(7,11,22,0.7);border-radius:12px;display:flex;flex-direction:column;gap:8px;">
            ${msgs.length ? msgs.map(m => `
              <div style="padding:8px 12px;border-radius:10px;background:${m.systemMessage ? 'rgba(245,158,11,0.12)' : (m.senderRole === 'PRODUCTION_HOUSE' ? 'rgba(16,185,129,0.16)' : 'rgba(59,130,246,0.16)')};border:1px solid rgba(255,255,255,0.06);">
                <div style="display:flex;justify-content:space-between;gap:8px;font-size:0.73rem;color:#94a3b8;">
                  <span><strong>${esc(m.senderName)}</strong> (${esc(m.senderRole)})${m.linkedCharacterName ? ` · Char: <strong>${esc(m.linkedCharacterName)}</strong>` : ''}${m.linkedPaymentCode ? ` · Pay: <strong>${esc(m.linkedPaymentCode)}</strong>` : ''}</span>
                  <span>${esc(fmtTrackTs(m.sentAt))} ${m.readAt ? '· Read ✓' : ''}</span>
                </div>
                <div style="font-size:0.86rem;margin-top:3px;">${esc(m.body)}</div>
                ${m.attachmentUrl ? `<div style="margin-top:5px;"><a href="${esc(m.attachmentUrl)}" target="_blank" rel="noopener noreferrer" style="font-size:0.78rem;color:#34d399;">📎 ${esc(m.attachmentName || 'Attachment')} (${esc(m.attachmentType || 'FILE')}) ↗</a></div>` : ''}
                ${m.videoLink && m.videoLink !== m.attachmentUrl ? `<div style="margin-top:5px;"><a href="${esc(m.videoLink)}" target="_blank" rel="noopener noreferrer" style="font-size:0.78rem;color:#93c5fd;">🎥 Video Link ↗</a></div>` : ''}
              </div>
            `).join('') : '<p style="color:#94a3b8;font-size:0.84rem;">No messages yet. Start coordinating with the Casting Company.</p>'}
          </div>
          ${!isReadOnly ? `
            <form id="ph-msg-form" style="display:flex;flex-direction:column;gap:8px;">
              <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">
                <select id="ph-msg-char" class="ph-select">
                  <option value="">Link character (optional)</option>
                  ${chars.map(c => `<option value="${c.id}">${esc(c.name)}</option>`).join('')}
                </select>
                <input id="ph-msg-video" class="ph-input" placeholder="Video URL link (optional)">
              </div>
              <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
                <input id="ph-msg-inp" class="ph-input" style="flex:1;min-width:180px;" placeholder="Message the Casting Company...">
                <input id="ph-msg-file" type="file" accept=".pdf,.jpg,.jpeg,.png,.mp4,.webm,.mov" style="font-size:0.76rem;max-width:200px;">
                <button type="submit" class="ph-btn">Send</button>
              </div>
            </form>` : '<div style="font-size:0.8rem;color:#94a3b8;">This thread is read-only after completion or cancellation.</div>'}
        </div>
      </div>`;

    document.getElementById('ph-msg-filter-btn')?.addEventListener('click', () => {
      state.msgSearch = document.getElementById('ph-msg-search')?.value || '';
      state.msgFilter = document.getElementById('ph-msg-status')?.value || 'ALL';
      renderMessages(root);
    });

    document.getElementById('ph-msg-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const body = document.getElementById('ph-msg-inp')?.value.trim() || '';
      const videoLink = document.getElementById('ph-msg-video')?.value.trim() || '';
      const charId = document.getElementById('ph-msg-char')?.value || '';
      const fileInp = document.getElementById('ph-msg-file');
      const file = fileInp?.files?.[0];
      if (!body && !file && !videoLink) return;

      const fd = new FormData();
      fd.append('body', body);
      if (videoLink) fd.append('videoLink', videoLink);
      if (charId) fd.append('characterId', charId);
      if (file) fd.append('attachmentFile', file);
      await api(`/api/production-house/face-requests/${activeId}/messages`, { method: 'POST', body: fd });
      await renderMessages(root);
    });
  }

  async function renderNotifications(root) {
    const list = await api('/api/production-house/notifications');
    state.notifications = list || [];
    root.innerHTML = `
      <div class="ph-card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
          <h2 style="margin:0;">Notifications</h2>
          <button type="button" id="ph-read-all" class="ph-btn-outline">Mark All Read</button>
        </div>
        ${list.length ? list.map(n => `
          <div style="padding:10px 12px;border:1px solid rgba(255,255,255,0.09);border-radius:10px;margin-bottom:8px;opacity:${n.readFlag ? 0.72 : 1};">
            <div style="display:flex;justify-content:space-between;gap:8px;">
              <strong>${esc(n.title)}</strong>
              <small style="color:#94a3b8;">${esc(n.type)}</small>
            </div>
            <div style="font-size:0.84rem;color:#cbd5e1;margin-top:4px;">${esc(n.message)}</div>
          </div>
        `).join('') : '<p style="color:#94a3b8;">No notifications yet.</p>'}
      </div>`;
    document.getElementById('ph-read-all')?.addEventListener('click', async () => {
      await api('/api/production-house/notifications/read-all', { method: 'POST' });
      await switchSection('notifications');
    });
  }

  // Initial load + 15s live polling
  switchSection('overview');
  setInterval(() => {
    refreshOverview().catch(() => {});
    const modalOpen = document.getElementById('ph-modal-bg')?.classList.contains('open');
    const isTyping = ['INPUT', 'TEXTAREA', 'SELECT'].includes(document.activeElement?.tagName || '');
    if (document.visibilityState === 'visible' && !modalOpen && !isTyping && state.section === 'face-requests') {
      const root = document.getElementById('ph-view-root');
      if (root) renderFaceRequests(root).catch(() => {});
    }
  }, 15000);
})();
