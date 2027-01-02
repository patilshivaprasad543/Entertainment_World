/* Brand Dashboard -> Influencer Projects (On-site Ad Shoot) */
(() => {
  'use strict';

  const PLATFORMS = ['Instagram', 'YouTube', 'Facebook', 'Shorts', 'Snapchat'];
  const DELIVERABLES = ['Reel', 'Story', 'Post', 'Review', 'Behind the Scenes'];
  const CATEGORIES = ['Fashion', 'Beauty', 'Lifestyle', 'Food', 'Tech', 'Fitness', 'Travel', 'Parenting'];
  const COLLAB_CATEGORIES = ['Product Launch', 'Product Review / Unboxing', 'Event Appearance / Coverage', 'Brand Commercial / Ad Shoot', 'Giveaway / Festive', 'Brand Ambassadorship', 'Other'];
  const PROJECT_TYPES = ['On-site', 'Remote', 'Hybrid'];
  const GENDERS = ['Male', 'Female', 'Other'];

  const state = {
    brandId: null,
    tab: 'invitations',
    editingId: null,
    selectedProjectId: null,
    selectedInfluencers: new Set(),
    projects: [],
    influencers: [],
    wishlistIds: new Set(),
    invitations: [],
    agreements: [],
    submissions: [],
    payments: [],
    analytics: {},
    listFilters: { projectType: 'ALL', collabCategory: 'ALL' },
    filters: { q: '', sourceTab: 'ALL', creatorSource: 'ALL', platform: 'ALL', gender: 'ALL', niche: '', city: '', followerMin: '', followerMax: '', followerPreset: '', language: '', showreel: 'ALL', workAge: 'ALL', sortBy: 'FOLLOWERS' }
  };

  const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const money = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');
  const pill = (s) => {
    const u = String(s || '').toUpperCase();
    if (['ACCEPTED', 'SIGNED', 'APPROVED', 'PAID', 'COMPLETED', 'CHECKED_IN'].includes(u)) return 'bph-pill bph-pill-green';
    if (['DECLINED', 'CANCELLED', 'NO_SHOW', 'FAILED', 'WITHDRAWN', 'CHANGES_REQUESTED'].includes(u)) return 'bph-pill bph-pill-red';
    if (['SENT', 'VIEWED', 'SCHEDULED', 'PARTIALLY_ACCEPTED', 'PENDING', 'SUBMITTED', 'UNDER_REVIEW', 'LATE'].includes(u)) return 'bph-pill bph-pill-amber';
    return 'bph-pill';
  };

  function toast(msg) {
    let el = document.getElementById('bph-toast');
    if (!el) { el = document.createElement('div'); el.id = 'bph-toast'; el.className = 'bph-toast'; document.body.appendChild(el); }
    el.textContent = msg; el.hidden = false;
    clearTimeout(el._t); el._t = setTimeout(() => { el.hidden = true; }, 3200);
  }

  async function api(path, opts = {}) {
    const jwt = sessionStorage.getItem('ew_brand_jwt');
    const r = await fetch(`/api/v1/brand/${state.brandId}/onsite${path}`, {
      credentials: 'same-origin',
      ...opts,
      headers: { 'Content-Type': 'application/json', 'X-EW-Portal-Role': 'BRAND', ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}), ...(opts.headers || {}) }
    });
    if (!r.ok) { let m = 'Request failed (' + r.status + ')'; try { const d = await r.json(); m = d.detail || d.message || d.error || m; } catch (_) {} throw new Error(m); }
    return r.status === 204 ? null : r.json();
  }

  function closeModal() { document.getElementById('ons-modal')?.remove(); }
  function openModal(html) {
    closeModal();
    const bg = document.createElement('div');
    bg.id = 'ons-modal'; bg.className = 'bph-modal-bg';
    bg.innerHTML = `<div class="bph-root bph-modal">${html}</div>`;
    bg.addEventListener('click', (e) => { if (e.target === bg) closeModal(); });
    document.body.appendChild(bg);
    bg.querySelectorAll('[data-ons-close]').forEach((b) => b.addEventListener('click', closeModal));
  }

  function initSigPad(canvas) {
    if (!canvas) return { isEmpty: () => true, toDataURL: () => '', clear: () => {} };
    const ctx = canvas.getContext('2d'); ctx.lineWidth = 2.2; ctx.lineCap = 'round'; ctx.strokeStyle = '#0f172a';
    let down = false, ink = false;
    const pt = (e) => { const r = canvas.getBoundingClientRect(); const p = e.touches ? e.touches[0] : e; return { x: (p.clientX - r.left) * (canvas.width / r.width), y: (p.clientY - r.top) * (canvas.height / r.height) }; };
    canvas.addEventListener('mousedown', (e) => { down = true; const p = pt(e); ctx.beginPath(); ctx.moveTo(p.x, p.y); });
    canvas.addEventListener('mousemove', (e) => { if (!down) return; const p = pt(e); ctx.lineTo(p.x, p.y); ctx.stroke(); ink = true; });
    window.addEventListener('mouseup', () => { down = false; });
    return { isEmpty: () => !ink, toDataURL: () => ink ? canvas.toDataURL('image/png') : '', clear: () => { ctx.clearRect(0, 0, canvas.width, canvas.height); ink = false; } };
  }

  async function openChat(projectId, title, isAnnouncement) {
    const msgs = await api(`/projects/${projectId}/messages`);
    const renderM = (list) => list.length ? list.map((m) => `<div class="bph-msg ${m.senderRole === 'BRAND' ? 'me' : (m.senderRole === 'SYSTEM' ? 'system' : '')}"><strong>${m.announcement ? '📢 ' : ''}${esc(m.senderName || m.senderRole)}:</strong> ${esc(m.body)}</div>`).join('') : '<div style="text-align:center;color:#64748b;padding:20px;">No messages yet.</div>';
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;"><h3 style="margin:0;">${isAnnouncement ? 'Team Announcement' : 'Project Team Chat'} — ${esc(title)}</h3><button class="bph-btn bph-btn-ghost" data-ons-close>Close</button></div>
      <div id="ons-chat-log" class="bph-chat-log">${renderM(msgs)}</div>
      <form id="ons-chat-form" style="display:flex;gap:8px;"><input id="ons-chat-inp" class="bph-input" required placeholder="${isAnnouncement ? 'Broadcast announcement to all accepted influencers...' : 'Write a message...'}"><button class="bph-btn" type="submit">Send</button></form>
    `);
    const log = document.getElementById('ons-chat-log'); log.scrollTop = log.scrollHeight;
    document.getElementById('ons-chat-form').onsubmit = async (e) => {
      e.preventDefault();
      const inp = document.getElementById('ons-chat-inp');
      await api(`/projects/${projectId}/messages`, { method: 'POST', body: JSON.stringify({ body: inp.value.trim(), announcement: !!isAnnouncement }) });
      inp.value = '';
      log.innerHTML = renderM(await api(`/projects/${projectId}/messages`));
      log.scrollTop = log.scrollHeight;
    };
  }

  function renderTypeAndCategoryFilterRows(showGender) {
    const lf = state.listFilters;
    return `
      <div class="bph-card" style="padding:12px 14px;margin-bottom:12px;">
        <div style="font-size:0.72rem;font-weight:800;text-transform:uppercase;color:#64748b;margin-bottom:6px;">Project Type</div>
        <div class="bph-chips" style="margin-bottom:10px;">
          ${['ALL', ...PROJECT_TYPES].map((t) => `<button type="button" class="bph-chip bph-chip-toggle" style="${lf.projectType === t ? 'background:var(--bph-accent);color:#fff;border-color:transparent;' : ''}" data-ons-ltype="${t}">${t === 'ALL' ? 'All Types' : t}</button>`).join('')}
        </div>
        <div style="font-size:0.72rem;font-weight:800;text-transform:uppercase;color:#64748b;margin-bottom:6px;">Collaboration Category</div>
        <div class="bph-chips">
          ${['ALL', ...COLLAB_CATEGORIES].map((c) => `<button type="button" class="bph-chip bph-chip-toggle" style="${lf.collabCategory === c ? 'background:var(--bph-accent);color:#fff;border-color:transparent;' : ''}" data-ons-lcat="${esc(c)}">${c === 'ALL' ? 'All Categories' : esc(c)}</button>`).join('')}
        </div>
        ${showGender ? `
          <div style="font-size:0.72rem;font-weight:800;text-transform:uppercase;color:#64748b;margin:10px 0 6px;">Gender Filter</div>
          <div class="bph-chips">
            ${[['ALL', 'All'], ['Female', 'Female'], ['Male', 'Male'], ['Other', 'Non-Binary / Other']].map(([val, lbl]) => `<button type="button" class="bph-chip bph-chip-toggle" style="${state.filters.gender === val ? 'background:var(--bph-accent);color:#fff;border-color:transparent;' : ''}" data-ons-fgen="${val}">${lbl}</button>`).join('')}
          </div>` : ''}
      </div>`;
  }

  function filterProjectsByTopPills(list) {
    const lf = state.listFilters;
    return list.filter((p) => {
      if (lf.projectType !== 'ALL' && !String(p.projectType || 'On-site').toLowerCase().includes(lf.projectType.toLowerCase())) return false;
      if (lf.collabCategory !== 'ALL' && !(p.categories || []).some((c) => String(c).toLowerCase() === lf.collabCategory.toLowerCase()) && String(p.objective || '').toLowerCase() !== lf.collabCategory.toLowerCase()) return false;
      return true;
    });
  }

  function renderCreateTab() {
    const ed = state.editingId ? state.projects.find((p) => p.id === state.editingId) : null;
    const plats = new Set(ed?.platforms || ['Instagram']);
    const delivs = new Set(ed?.deliverables || ['Reel', 'Story']);
    const cats = new Set(ed?.categories || []);
    const gens = new Set(ed?.genderRequirement || []);
    const curType = ed?.projectType && PROJECT_TYPES.includes(ed.projectType) ? ed.projectType : 'On-site';
    const curCollab = COLLAB_CATEGORIES.find((c) => cats.has(c)) || ed?.objective || '';
    const filteredProjects = filterProjectsByTopPills(state.projects);
    return `
      <div class="bph-card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
          <h3 style="margin:0;">${ed ? 'Edit Influencer Project #' + ed.id : 'Create Influencer Project'}</h3>
          ${ed ? '<button class="bph-btn bph-btn-ghost" id="ons-new-btn">New Project</button>' : ''}
        </div>
        <form id="ons-proj-form">
          <div class="bph-field">
            <label>Project Type *</label>
            <div class="bph-chips" id="ons-type-pills">
              ${PROJECT_TYPES.map((t) => `<label class="bph-chip bph-chip-toggle" style="${curType === t ? 'background:var(--bph-accent-soft);border-color:var(--bph-accent);' : ''}"><input type="radio" name="projectType" value="${t}" ${curType === t ? 'checked' : ''}>${t}</label>`).join('')}
            </div>
          </div>
          <div class="bph-field">
            <label>Collaboration Category *</label>
            <div class="bph-chips">
              ${COLLAB_CATEGORIES.map((c) => `<label class="bph-chip bph-chip-toggle"><input type="radio" name="collabCategory" value="${esc(c)}" ${curCollab === c ? 'checked' : ''}>${esc(c)}</label>`).join('')}
            </div>
          </div>
          <div class="bph-grid-3">
            <div class="bph-field"><label>Project Name *</label><input name="projectName" class="bph-input" required value="${esc(ed?.projectName || '')}" placeholder="e.g. Festive Launch Collaboration"></div>
            <div class="bph-field"><label>Brand / Product</label><input name="brandProduct" class="bph-input" value="${esc(ed?.brandProduct || '')}" placeholder="Product name"></div>
            <div class="bph-field" id="ons-city-wrap"><label id="ons-city-lbl">${curType === 'Remote' ? 'City' : 'Shoot City *'}</label><input name="shootCity" id="ons-city-inp" class="bph-input" value="${esc(ed?.shootCity || (curType === 'Remote' ? 'Remote / Pan-India' : ''))}" placeholder="e.g. Mumbai"></div>
            <div class="bph-field" id="ons-venue-wrap" style="${curType === 'Remote' ? 'display:none;' : ''}"><label id="ons-venue-lbl">${curType === 'Hybrid' ? 'Optional Meetup / Shoot Venue' : 'Venue / Address (hidden until accepted) *'}</label><input name="venueAddress" id="ons-venue-inp" class="bph-input" value="${esc(ed?.venueAddress || '')}" placeholder="Studio address"></div>
            <div class="bph-field" id="ons-ship-wrap" style="${curType === 'Remote' ? '' : 'display:none;'}"><label>Product Shipping Required?</label><select name="productShipping" class="bph-select"><option value="No">No</option><option value="Yes">Yes — Ship Product to Influencer</option></select></div>
            <div class="bph-field" id="ons-hybrid-note-wrap" style="${curType === 'Hybrid' ? '' : 'display:none;'}"><label>Remote Deliverables Note</label><input name="remoteNote" class="bph-input" placeholder="e.g. 2 Instagram Reels posted after event"></div>
            <div class="bph-field" id="ons-shootdate-wrap"><label id="ons-shootdate-lbl">${curType === 'Remote' ? 'Final Post / Go-Live Date *' : (curType === 'Hybrid' ? 'Shoot / Meetup Date *' : 'Shoot Date *')}</label><input name="shootDate" type="date" class="bph-input" required value="${esc(ed?.shootDate || '')}"></div>
            <div class="bph-field" id="ons-draftdate-wrap" style="${curType === 'On-site' ? 'display:none;' : ''}"><label>Draft Submission Deadline</label><input name="draftDeadline" type="date" class="bph-input" value="${esc(ed?.inviteDeadline || '')}"></div>
            <div class="bph-field" id="ons-finaldate-wrap" style="${curType === 'Hybrid' ? '' : 'display:none;'}"><label>Final Post / Go-Live Date</label><input name="finalPostDate" type="date" class="bph-input" value="${esc(ed?.shootEndDate || '')}"></div>
            <div class="bph-field" id="ons-timeslot-wrap" style="${curType === 'Remote' ? 'display:none;' : ''}"><label>Time Slot</label><input name="timeSlot" class="bph-input" value="${esc(ed?.timeSlot || '')}" placeholder="e.g. 9:00 AM - 6:00 PM"></div>
            <div class="bph-field" id="ons-duration-wrap" style="${curType === 'Remote' ? 'display:none;' : ''}"><label>Shoot Duration</label><input name="shootDuration" class="bph-input" value="${esc(ed?.shootDuration || '')}" placeholder="e.g. 8 hours"></div>
            <div class="bph-field" id="ons-days-wrap" style="${curType === 'Remote' ? 'display:none;' : ''}"><label>Shoot Days</label><input name="shootDays" type="number" min="1" class="bph-input" value="${esc(ed?.shootDays || 1)}"></div>
            <div class="bph-field" id="ons-reporting-wrap" style="${curType === 'Remote' ? 'display:none;' : ''}"><label>Reporting Time</label><input name="reportingTime" class="bph-input" value="${esc(ed?.reportingTime || '')}" placeholder="e.g. 8:30 AM"></div>
            <div class="bph-field"><label>Budget / Influencer (₹)</label><input name="budgetPerInfluencer" id="ons-budget-per" type="number" min="0" class="bph-input" value="${esc(ed?.budgetPerInfluencer || '')}"></div>
            <div class="bph-field"><label>Number of Influencers *</label><input name="numberOfInfluencers" id="ons-num-inf" type="number" min="1" required class="bph-input" value="${esc(ed?.numberOfInfluencers || ed?.maxInfluencers || 1)}"></div>
            <div class="bph-field"><label>Total Budget (₹)</label><input name="totalBudget" id="ons-total-budget" type="number" class="bph-input" readonly style="background:var(--bph-bg-soft);font-weight:700;" value="${esc(ed?.totalBudget || '')}"></div>
            <div class="bph-field" id="ons-travel-wrap" style="${curType === 'Remote' ? 'display:none;' : ''}"><label>Travel Allowance (₹)</label><input name="travelAllowance" type="number" class="bph-input" value="${esc(ed?.travelAllowance || 0)}"></div>
            <div class="bph-field"><label>On-site Contact Person</label><input name="contactPerson" class="bph-input" value="${esc(ed?.contactPerson || '')}"></div>
            <div class="bph-field"><label>Contact Phone</label><input name="contactPhone" class="bph-input" value="${esc(ed?.contactPhone || '')}"></div>
            <div class="bph-field"><label>Invite Deadline</label><input name="inviteDeadline" type="date" class="bph-input" value="${esc(ed?.inviteDeadline || '')}"></div>
          </div>
          <div class="bph-grid-2">
            <div class="bph-field"><label>Objective</label><input name="objective" class="bph-input" value="${esc(ed?.objective || '')}" placeholder="Launch awareness, ad film, etc."></div>
            <div class="bph-field"><label>Languages (comma separated)</label><input name="languages" class="bph-input" value="${esc((ed?.languages || []).join(', '))}" placeholder="Hindi, English"></div>
          </div>
          <div class="bph-field"><label>Brief</label><textarea name="brief" class="bph-textarea" placeholder="Creative brief for on-site ad shoot...">${esc(ed?.brief || '')}</textarea></div>
          <div class="bph-grid-2">
            <div class="bph-field"><label>Platforms</label><div class="bph-chips">${PLATFORMS.map((x) => `<label class="bph-chip bph-chip-toggle"><input type="checkbox" name="platforms" value="${x}" ${plats.has(x) ? 'checked' : ''}>${x}</label>`).join('')}</div></div>
            <div class="bph-field"><label>Deliverables</label><div class="bph-chips">${DELIVERABLES.map((x) => `<label class="bph-chip bph-chip-toggle"><input type="checkbox" name="deliverables" value="${x}" ${delivs.has(x) ? 'checked' : ''}>${x}</label>`).join('')}</div></div>
            <div class="bph-field"><label>Target Categories</label><div class="bph-chips">${CATEGORIES.map((x) => `<label class="bph-chip bph-chip-toggle"><input type="checkbox" name="categories" value="${x}" ${cats.has(x) ? 'checked' : ''}>${x}</label>`).join('')}</div></div>
            <div class="bph-field"><label>Gender Requirement</label><div class="bph-chips">${GENDERS.map((x) => `<label class="bph-chip bph-chip-toggle"><input type="checkbox" name="genderRequirement" value="${x}" ${gens.has(x) ? 'checked' : ''}>${x}</label>`).join('')}</div></div>
          </div>
          <div class="bph-chips" id="ons-perks-wrap" style="margin:8px 0;${curType === 'Remote' ? 'display:none;' : ''}">
            <label class="bph-chip bph-chip-toggle"><input type="checkbox" name="travelStayCovered" ${ed?.travelStayCovered ? 'checked' : ''}>Travel &amp; Stay Covered</label>
            <label class="bph-chip bph-chip-toggle"><input type="checkbox" name="wardrobeMakeupProvided" ${ed?.wardrobeMakeupProvided ? 'checked' : ''}>Wardrobe / Makeup Provided</label>
          </div>
          <div class="bph-field"><label>Notes / Reference Links</label><input name="notes" class="bph-input" value="${esc(ed?.notes || '')}" placeholder="Additional shoot instructions"></div>
          <div class="bph-actions">
            <button type="submit" data-pub="false" data-invite-after="false" class="bph-btn bph-btn-ghost">Save as Draft</button>
            <button type="submit" data-pub="true" data-invite-after="false" class="bph-btn">Publish Project</button>
            <button type="submit" data-pub="true" data-invite-after="true" class="bph-btn" style="background:#0f172a;color:#ffffff;">Publish &amp; Invite Influencers</button>
          </div>
        </form>
      </div>
      <h3 style="margin:16px 0 10px;">Your Influencer Projects (${filteredProjects.length})</h3>
      ${renderTypeAndCategoryFilterRows(false)}
      ${filteredProjects.length ? `<div class="bph-cards-grid">${filteredProjects.map((p) => `
        <div class="bph-card" style="margin:0;">
          <div style="display:flex;justify-content:space-between;gap:8px;">
            <div><strong>${esc(p.projectName)}</strong><div style="font-size:0.78rem;color:#64748b;">${esc(p.shootCity || '')} · ${esc(p.shootDate || 'TBD')}</div></div>
            <span class="${pill(p.status)}">${esc(p.statusLabel)}</span>
          </div>
          <div style="font-size:0.8rem;margin-top:6px;">Budget/Influencer: <strong>${money(p.budgetPerInfluencer)}</strong> · <strong>${Number(p.acceptedCount || 0)} / ${Number(p.numberOfInfluencers || p.maxInfluencers || 1)} Influencers Hired</strong> · Invites: <strong>${p.inviteCount || 0}</strong></div>
          <div class="bph-actions">
            <button class="bph-btn bph-btn-ghost" data-ons-edit="${p.id}">Edit</button>
            <button class="bph-btn bph-btn-ghost" data-ons-dup="${p.id}">Duplicate</button>
            <button class="bph-btn" data-ons-goto-inv="${p.id}">Invite Influencers</button>
            <button class="bph-btn bph-btn-danger" data-ons-arch="${p.id}">Archive</button>
          </div>
        </div>`).join('')}</div>` : '<div class="bph-empty"><h4>No On-site Projects yet</h4><p>Create your first on-site ad shoot project above.</p></div>'}
    `;
  }

  function renderInviteTab() {
    if (!state.projects.length) return '<div class="bph-empty"><h4>Create a project first</h4><p>Go to Create Project to set up your influencer project before inviting creators.</p></div>';
    if (!state.selectedProjectId) state.selectedProjectId = state.projects[0].id;
    const f = state.filters;
    const ddStyle = 'width:100%;height:42px;padding:0 12px;border-radius:12px;border:1px solid #e2e8f0;background:#fff;color:#0f172a;font-size:0.86rem;box-sizing:border-box;';
    const pillStyle = (active) => active
      ? 'padding:8px 16px;border-radius:999px;border:none;background:#e11d48;color:#fff;font-weight:700;font-size:0.83rem;cursor:pointer;'
      : 'padding:8px 16px;border-radius:999px;border:1px solid #e2e8f0;background:#fff;color:#334155;font-weight:600;font-size:0.83rem;cursor:pointer;';
    const sourceTabs = [
      ['ALL', 'All Influencers'],
      ['WISHLISTED', 'Wishlisted Creators'],
      ['UGC', 'Influencers / UGC'],
      ['ACTORS', 'Actors / Models']
    ];
    const followerOpts = [
      ['', 'Any followers', '', ''],
      ['NANO', 'Nano (1K–10K)', '1000', '10000'],
      ['MICRO', 'Micro (10K–50K)', '10000', '50000'],
      ['MID', 'Mid (50K–500K)', '50000', '500000'],
      ['MACRO', 'Macro (500K–1M)', '500000', '1000000'],
      ['MEGA', 'Mega (1M+)', '1000000', '']
    ];
    return `
      <div class="bph-card" style="padding:18px;">
        <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;margin-bottom:14px;">
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            ${sourceTabs.map(([k, lbl]) => `<button type="button" style="${pillStyle(f.sourceTab === k)}" data-ons-src="${k}">${lbl}</button>`).join('')}
          </div>
          <select id="ons-inv-proj" style="min-width:240px;height:38px;padding:0 12px;border-radius:12px;border:1px solid #e2e8f0;background:#fff;color:#0f172a;font-size:0.84rem;">
            ${state.projects.map((p) => `<option value="${p.id}" ${p.id === state.selectedProjectId ? 'selected' : ''}>${esc(p.projectName)} (${esc(p.projectType || 'On-site')})</option>`).join('')}
          </select>
        </div>

        <div style="font-size:0.95rem;font-weight:800;color:#0f172a;margin-bottom:10px;">Find the right talent</div>

        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(170px,1fr));gap:10px;margin-bottom:10px;">
          <input id="ons-f-q" style="${ddStyle}" value="${esc(f.q)}" placeholder="Search creators or actors...">
          <select id="ons-f-gen" style="${ddStyle}">
            <option value="ALL" ${f.gender === 'ALL' ? 'selected' : ''}>All Genders</option>
            <option value="Male" ${f.gender === 'Male' ? 'selected' : ''}>Male</option>
            <option value="Female" ${f.gender === 'Female' ? 'selected' : ''}>Female</option>
            <option value="BOTH" ${f.gender === 'BOTH' ? 'selected' : ''}>Both</option>
            <option value="Child" ${f.gender === 'Child' ? 'selected' : ''}>Child</option>
            <option value="Other" ${f.gender === 'Other' ? 'selected' : ''}>Other</option>
          </select>
          <select id="ons-f-niche" style="${ddStyle}">
            <option value="">All creator niches</option>
            ${CATEGORIES.map((c) => `<option value="${c}" ${f.niche === c ? 'selected' : ''}>${c}</option>`).join('')}
          </select>
          <input id="ons-f-city" style="${ddStyle}" value="${esc(f.city)}" placeholder="All locations">
          <select id="ons-f-plat" style="${ddStyle}">
            <option value="ALL" ${f.platform === 'ALL' ? 'selected' : ''}>All platforms</option>
            <option value="Instagram" ${f.platform === 'Instagram' ? 'selected' : ''}>Instagram</option>
            <option value="YouTube" ${f.platform === 'YouTube' ? 'selected' : ''}>YouTube</option>
            <option value="Both" ${f.platform === 'Both' ? 'selected' : ''}>Both (IG + YT)</option>
          </select>
        </div>

        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(170px,1fr));gap:10px;margin-bottom:14px;">
          <select id="ons-f-fpreset" style="${ddStyle}">
            ${followerOpts.map(([k, lbl, mn, mx]) => `<option value="${k}" data-mn="${mn}" data-mx="${mx}" ${f.followerPreset === k ? 'selected' : ''}>${lbl}</option>`).join('')}
          </select>
          <input id="ons-f-lang" style="${ddStyle}" value="${esc(f.language)}" placeholder="All languages">
          <select id="ons-f-reel" style="${ddStyle}">
            <option value="ALL" ${f.showreel === 'ALL' ? 'selected' : ''}>Any showreel</option>
            <option value="YES" ${f.showreel === 'YES' ? 'selected' : ''}>With showreel</option>
          </select>
          <select id="ons-f-age" style="${ddStyle}">
            <option value="ALL" ${f.workAge === 'ALL' ? 'selected' : ''}>All work ages</option>
            <option value="18-25" ${f.workAge === '18-25' ? 'selected' : ''}>18–25</option>
            <option value="25-35" ${f.workAge === '25-35' ? 'selected' : ''}>25–35</option>
            <option value="35+" ${f.workAge === '35+' ? 'selected' : ''}>35+</option>
          </select>
          <select id="ons-f-csrc" style="${ddStyle}">
            <option value="ALL" ${f.creatorSource === 'ALL' ? 'selected' : ''}>All Creators</option>
            <option value="WISHLISTED" ${f.creatorSource === 'WISHLISTED' ? 'selected' : ''}>Wishlisted Only</option>
          </select>
        </div>

        <div style="display:flex;align-items:center;gap:14px;flex-wrap:wrap;justify-content:space-between;">
          <div style="display:flex;align-items:center;gap:14px;flex-wrap:wrap;">
            <button type="button" id="ons-f-apply" style="height:40px;padding:0 22px;border-radius:12px;border:none;background:linear-gradient(135deg,#e11d48,#f43f5e);color:#fff;font-weight:800;font-size:0.86rem;cursor:pointer;box-shadow:0 4px 12px rgba(225,29,72,0.28);">Search talent (${state.influencers.length})</button>
            <button type="button" id="ons-f-reset" style="background:none;border:none;color:#64748b;font-weight:600;font-size:0.84rem;text-decoration:underline;cursor:pointer;">Reset</button>
          </div>
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
            <button type="button" class="bph-btn bph-btn-ghost" id="ons-sel-all">Select All</button>
            <button type="button" class="bph-btn bph-btn-ghost" id="ons-sel-clear">Clear</button>
            <button type="button" class="bph-btn" id="ons-bulk-send">Send Project Request (${state.selectedInfluencers.size})</button>
          </div>
        </div>
      </div>
      ${state.influencers.length ? `<div class="bph-cards-grid">${state.influencers.map((t) => `
        <div class="bph-card" style="margin:0;">
          <label style="display:flex;gap:10px;align-items:flex-start;cursor:pointer;">
            <input type="checkbox" data-ons-pick="${t.id}" ${state.selectedInfluencers.has(t.id) ? 'checked' : ''} ${t.alreadyInvited ? 'disabled' : ''}>
            <div style="flex:1;">
              <strong>${esc(t.fullName)}</strong> ${t.verified ? '<span class="bph-pill bph-pill-green">Verified</span>' : ''}
              <div style="font-size:0.78rem;color:#64748b;">${esc(t.category || 'Creator')} · ${esc(t.gender || '')} · ${esc(t.city || '')}</div>
              <div style="font-size:0.78rem;margin-top:4px;">Followers: <strong>${Number(t.followerCount || 0).toLocaleString('en-IN')}</strong> · Rate: <strong>${money(t.baseRate)}</strong> · ★ ${Number(t.averageRating || 0).toFixed(1)}</div>
              <div class="bph-chips" style="margin-top:6px;">
                <span class="bph-chip">Available</span><span class="bph-chip">Travel-Ready</span>
                ${t.alreadyInvited ? '<span class="bph-pill bph-pill-amber">Already Invited</span>' : ''}
              </div>
            </div>
          </label>
        </div>`).join('')}</div>` : '<div class="bph-empty"><h4>No influencers match</h4><p>Adjust filters to see more profiles.</p></div>'}
    `;
  }

  function renderInvitationsTab() {
    const allowedIds = new Set(filterProjectsByTopPills(state.projects).map((p) => p.id));
    const list = state.invitations.filter((i) => allowedIds.has(i.projectId));
    const rows = list.length ? `<div class="bph-card bph-table-wrap"><table class="bph-table"><thead><tr><th>Project</th><th>Influencer</th><th>Details</th><th>Status</th><th>Workflow / Attendance</th><th>Actions</th></tr></thead><tbody>
      ${list.map((i) => {
        const isOnSite = String(i.projectType || '').toUpperCase().includes('ON_SITE') || String(i.projectType || '').toUpperCase().includes('ON-SITE');
        const wf = String(i.workflowStatus || i.attendanceStatus || '').toUpperCase();
        const proj = state.projects.find((x) => x.id === i.projectId);
        const displayBudget = Number(i.offeredBudget || 0) > 0 ? Number(i.offeredBudget) : Number(proj?.budgetPerInfluencer || 0);
        const matchPay = state.payments.find((p) => p.invitationId === i.id && p.status !== 'PAID');
        const payAmt = displayBudget > 0 ? displayBudget : Number(matchPay?.amount || 0);
        return `<tr>
        <td><strong>${esc(i.projectName)}</strong><div style="font-size:0.74rem;color:#64748b;">${esc(i.projectType || 'ON_SITE')} · ${esc(i.shootCity || '')} · ${esc(i.shootDate || '')}</div></td>
        <td><strong>${esc(i.talentName)}</strong><div style="font-size:0.74rem;color:#64748b;">${esc(i.talentCategory || '')} · ${esc(i.talentCity || '')}</div></td>
        <td>${money(displayBudget)}${i.travelConfirmed ? '<div style="font-size:0.72rem;color:#047857;">Travel confirmed</div>' : ''}</td>
        <td><span class="${pill(i.status)}">${esc(i.status)}</span></td>
        <td><span class="${pill(wf || i.attendanceStatus)}">${esc(wf || i.attendanceStatus)}</span></td>
        <td><div class="bph-actions" style="margin:0;">
          ${isOnSite && i.status === 'ACCEPTED' && wf !== 'APPROVED_FOR_PAYMENT' && wf !== 'OFFLINE_CONFIRMATION_PENDING' && wf !== 'PAID' ? `<button class="bph-btn" data-ons-inv-act="APPROVE_SHOOT" data-id="${i.id}">Approve Shoot Completion</button>` : ''}
          ${wf === 'OFFLINE_CONFIRMATION_PENDING' ? `<span class="bph-pill bph-pill-amber">Waiting for Influencer Confirmation</span>` : (wf === 'PAID' ? `<span class="bph-pill bph-pill-green">PAID (Confirmed)</span>` : (wf === 'APPROVED_FOR_PAYMENT' && (matchPay || payAmt > 0) ? `<button class="bph-btn" data-ons-pay="${matchPay?.id || 0}" data-inv-id="${i.id}" data-amt="${Math.round(payAmt)}" data-lbl="${esc(i.projectName + ' — ' + i.talentName)}">Pay Influencer (${money(payAmt)})</button>` : ''))}
          ${i.status !== 'ACCEPTED' ? `<button class="bph-btn bph-btn-ghost" data-ons-inv-act="RESEND" data-id="${i.id}">Resend</button>` : ''}
        </div></td>
      </tr>`;
      }).join('')}</tbody></table></div>` : '<div class="bph-empty"><h4>No invitations match filters</h4><p>Select influencers in Invite Influencers and send a bulk invitation.</p></div>';
    return renderTypeAndCategoryFilterRows(false) + rows;
  }

  function renderScheduleTab() {
    const accepted = state.invitations.filter((i) => i.status === 'ACCEPTED');
    const isActiveTab = state.tab === 'active';
    const projs = filterProjectsByTopPills(state.projects).filter((p) => {
      if (!isActiveTab) return true;
      return accepted.some((i) => i.projectId === p.id);
    });
    if (isActiveTab && !projs.length) {
      return renderTypeAndCategoryFilterRows(false) + '<div class="bph-empty"><h4>No active collaborations yet</h4><p>Once an influencer accepts an invitation, their project automatically appears here with live drafts and payment actions.</p></div>';
    }
    return `
      ${renderTypeAndCategoryFilterRows(false)}
      ${projs.length ? `<div class="bph-cards-grid">${projs.map((p) => {
        const team = accepted.filter((i) => i.projectId === p.id);
        const mode = String(p.projectType || 'ON_SITE').toUpperCase();
        const isRemote = mode.includes('REMOTE');
        const dateLine = isRemote
          ? `Draft Due: ${esc(p.draftDeadline || p.inviteDeadline || 'TBD')} · Go-Live: ${esc(p.finalPostDate || p.shootDate || 'TBD')}`
          : `Shoot: ${esc(p.shootDate || 'TBD')} · ${esc(p.timeSlot || '')} · Reporting: ${esc(p.reportingTime || 'TBD')}`;
        const teamHtml = team.map((inv) => {
          const invSubs = (state.submissions || []).filter((s) => s.invitationId === inv.id);
          const latest = invSubs[0] || null;
          const st = String(latest?.status || inv.workflowStatus || inv.attendanceStatus || '').toUpperCase();
          const matchPay = (state.payments || []).find((pay) => pay.invitationId === inv.id && pay.milestoneType === 'ON_APPROVAL' && pay.status !== 'PAID')
            || (state.payments || []).find((pay) => pay.invitationId === inv.id && pay.status !== 'PAID');
          return `
            <div style="margin-top:8px;padding:9px 10px;border-radius:10px;background:#f8fafc;border:1px solid #e2e8f0;font-size:0.78rem;">
              <div style="display:flex;justify-content:space-between;gap:6px;align-items:center;">
                <strong>${esc(inv.talentName)}</strong>
                <span class="${pill(st)}">${esc(st === 'APPROVED_FOR_PAYMENT' ? 'Approved • Ready for Payment' : st.replace(/_/g, ' '))}</span>
              </div>
              ${latest ? `<div style="margin-top:4px;"><a href="${esc(latest.fileUrl)}" target="_blank" rel="noopener" style="color:#be123c;font-weight:700;">View ${esc(latest.deliverableTitle)} (v${latest.version})</a></div>` : ''}
              <div class="bph-actions" style="margin-top:6px;">
                ${latest && (st === 'DRAFT_SUBMITTED' || st === 'SUBMITTED') ? `<button class="bph-btn" data-ons-sub="APPROVE_DRAFT" data-id="${latest.id}">Approve Draft</button><button class="bph-btn bph-btn-warn" data-ons-sub="REQUEST_CHANGES" data-id="${latest.id}">Request Changes</button>` : ''}
                ${latest && st === 'FINAL_DRAFT_SUBMITTED' ? `<button class="bph-btn" data-ons-sub="APPROVE_FINAL" data-id="${latest.id}">Approve Final Draft</button><button class="bph-btn bph-btn-warn" data-ons-sub="REQUEST_CHANGES" data-id="${latest.id}">Request Changes</button>` : ''}
                ${mode.includes('ON_SITE') && st !== 'APPROVED_FOR_PAYMENT' && st !== 'APPROVED' ? `<button class="bph-btn" data-ons-inv-act="APPROVE_SHOOT" data-id="${inv.id}">Approve Shoot Completion</button>` : ''}
                ${st === 'OFFLINE_CONFIRMATION_PENDING' ? `<span class="bph-pill bph-pill-amber">Waiting for Influencer Confirmation</span>` : ((st === 'APPROVED_FOR_PAYMENT' || st === 'APPROVED') && matchPay ? `<button class="bph-btn" data-ons-pay="${matchPay.id}" data-inv-id="${inv.id}" data-amt="${Math.round(Number(matchPay.amount || 0))}" data-lbl="${esc(p.projectName + ' — ' + inv.talentName)}">Pay Influencer (${money(matchPay.amount)})</button>` : '')}
              </div>
            </div>`;
        }).join('');
        return `<div class="bph-card" style="margin:0;">
          <div style="display:flex;justify-content:space-between;gap:8px;align-items:flex-start;">
            <strong>${esc(p.projectName)}</strong>
            <span class="${pill(p.status)}">${esc(mode.replace('_', '-'))}</span>
          </div>
          <div style="font-size:0.8rem;color:#64748b;margin-top:4px;">📅 ${dateLine}</div>
          <div style="font-size:0.8rem;margin-top:4px;">${isRemote ? 'Remote Work' : `Venue: ${esc(p.venueAddress || 'TBD')}`} · Accepted Team: <strong>${team.length}</strong></div>
          ${teamHtml}
          <div class="bph-actions">
            <button class="bph-btn bph-btn-ghost" data-ons-chat="${p.id}" data-title="${esc(p.projectName)}" data-ann="false">Team Chat</button>
            <button class="bph-btn" data-ons-chat="${p.id}" data-title="${esc(p.projectName)}" data-ann="true">Announce</button>
            <button class="bph-btn bph-btn-warn" data-ons-resched="${p.id}">Reschedule</button>
          </div>
        </div>`;
      }).join('')}</div>` : '<div class="bph-empty"><h4>No shoots scheduled yet</h4></div>'}
    `;
  }

  function renderAgreementsTab() {
    if (!state.agreements.length) return '<div class="bph-empty"><h4>No agreements yet</h4><p>Agreements are auto-generated once an influencer accepts an invitation.</p></div>';
    return `<div class="bph-cards-grid">${state.agreements.map((a) => `
      <div class="bph-card" style="margin:0;">
        <div style="display:flex;justify-content:space-between;"><strong>${esc(a.projectName)}</strong><span class="${pill(a.status)}">${esc(a.status)}</span></div>
        <div style="font-size:0.8rem;margin-top:6px;">Budget: <strong>${money(a.totalBudget)}</strong> · Brand: <b>${a.brandAccepted ? 'Signed' : 'Pending'}</b> · Influencer: <b>${a.talentAccepted ? 'Signed' : 'Pending'}</b></div>
        <div class="bph-actions"><button class="bph-btn" data-ons-agr="${a.id}">${a.brandAccepted ? 'View Agreement' : 'Review & E-Sign'}</button></div>
      </div>`).join('')}</div>`;
  }

  function renderSubmissionsTab() {
    if (!state.submissions.length) return '<div class="bph-empty"><h4>No submissions yet</h4><p>Influencers upload drafts and final links here for your review.</p></div>';
    return state.submissions.map((s) => {
      const st = String(s.status || '').toUpperCase();
      const isInitialDraft = st === 'DRAFT_SUBMITTED' || st === 'SUBMITTED';
      const isFinalDraft = st === 'FINAL_DRAFT_SUBMITTED';
      const matchPay = state.payments.find((p) => p.invitationId === s.invitationId && p.milestoneType === 'ON_APPROVAL' && p.status !== 'PAID')
        || state.payments.find((p) => p.invitationId === s.invitationId && p.status !== 'PAID');
      return `
      <div class="bph-card">
        <div style="display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;">
          <div><strong>${esc(s.projectName)} — ${esc(s.deliverableTitle)} (v${s.version})</strong><div style="font-size:0.78rem;color:#64748b;">By ${esc(s.talentName)} · Revisions: ${s.revisionCount || 0}</div></div>
          <span class="${pill(st)}">${esc(st.replace(/_/g, ' '))}</span>
        </div>
        <div style="margin-top:8px;"><a class="bph-btn bph-btn-ghost" href="${esc(s.fileUrl)}" target="_blank" rel="noopener">View / Open Submission</a></div>
        ${s.brandFeedback ? `<div style="font-size:0.8rem;color:#64748b;margin-top:6px;">Feedback: ${esc(s.brandFeedback)}</div>` : ''}
        <div class="bph-actions">
          ${isInitialDraft ? `
            <button class="bph-btn" data-ons-sub="APPROVE_DRAFT" data-id="${s.id}">Approve Draft</button>
            <button class="bph-btn bph-btn-warn" data-ons-sub="REQUEST_CHANGES" data-id="${s.id}">Request Changes</button>
          ` : ''}
          ${isFinalDraft ? `
            <button class="bph-btn" data-ons-sub="APPROVE_FINAL" data-id="${s.id}">Approve Final Draft</button>
            <button class="bph-btn bph-btn-warn" data-ons-sub="REQUEST_CHANGES" data-id="${s.id}">Request Changes</button>
          ` : ''}
          ${(st === 'APPROVED' || st === 'APPROVED_FOR_PAYMENT') && matchPay ? `
            <button class="bph-btn" data-ons-pay="${matchPay.id}" data-inv-id="${s.invitationId || ''}" data-amt="${Math.round(Number(matchPay.amount || 0))}" data-lbl="${esc(s.projectName + ' — ' + s.deliverableTitle)}">Pay Influencer (${money(matchPay.amount)})</button>
          ` : ''}
          ${(st === 'APPROVED' || st === 'APPROVED_FOR_PAYMENT') && !matchPay ? `<span class="bph-pill bph-pill-green">Approved for Payment · Paid</span>` : ''}
        </div>
      </div>`;
    }).join('');
  }

  function renderPaymentsTab() {
    if (!state.payments.length) return '<div class="bph-empty"><h4>No payments yet</h4><p>Milestone payments appear once an influencer accepts an invitation.</p></div>';
    return `<div class="bph-card bph-table-wrap"><table class="bph-table"><thead><tr><th>Project</th><th>Influencer</th><th>Milestone</th><th>Amount</th><th>Status</th><th>Ref</th><th>Action</th></tr></thead><tbody>
      ${state.payments.map((p) => `<tr>
        <td>${esc(p.projectName)}</td><td>${esc(p.talentName)}</td><td>${esc(p.milestoneType)}</td><td><strong>${money(p.amount)}</strong></td>
        <td><span class="${pill(p.status)}">${esc(p.status)}</span></td><td>${esc(p.paymentRef || '—')}</td>
        <td>${p.status === 'OFFLINE_CONFIRMATION_PENDING' ? `<span class="bph-pill bph-pill-amber">Waiting for Influencer Confirmation</span>` : (p.status !== 'PAID' ? `<button class="bph-btn" data-ons-pay="${p.id}" data-inv-id="${p.invitationId || ''}" data-amt="${Math.round(Number(p.amount || 0))}" data-lbl="${esc(p.projectName + ' — ' + p.talentName)}">Pay Influencer (${money(p.amount)})</button>` : '<span class="bph-pill bph-pill-green">PAID</span>')}</td>
      </tr>`).join('')}</tbody></table></div>`;
  }

  function renderAnalyticsTab() {
    const a = state.analytics || {};
    return `
      <div class="bph-kpis">
        <div class="bph-kpi"><div class="bph-kpi-label">Invites Sent</div><div class="bph-kpi-val">${a.invitesSent || 0}</div></div>
        <div class="bph-kpi"><div class="bph-kpi-label">Accepted</div><div class="bph-kpi-val">${a.accepted || 0}</div></div>
        <div class="bph-kpi"><div class="bph-kpi-label">Acceptance Rate</div><div class="bph-kpi-val">${a.acceptanceRate || 0}%</div></div>
        <div class="bph-kpi"><div class="bph-kpi-label">Total Reach Est.</div><div class="bph-kpi-val">${Number(a.totalReachEstimate || 0).toLocaleString('en-IN')}</div></div>
        <div class="bph-kpi"><div class="bph-kpi-label">Total Paid</div><div class="bph-kpi-val">${money(a.totalSpendPaid)}</div></div>
        <div class="bph-kpi"><div class="bph-kpi-label">Cost / Influencer</div><div class="bph-kpi-val">${money(a.costPerInfluencer)}</div></div>
      </div>
      <div class="bph-actions"><button class="bph-btn bph-btn-ghost" id="ons-csv-btn">Export CSV</button></div>
    `;
  }

  async function loadTab() {
    state.projects = await api('/projects').catch(() => []);
    if (state.tab === 'invite') {
      const pid = state.selectedProjectId || (state.projects[0]?.id ?? '');
      const f = state.filters;
      const genderParam = f.gender === 'BOTH' ? 'Male,Female' : (f.gender && f.gender !== 'ALL' ? f.gender : '');
      const qs = new URLSearchParams({
        ...(pid ? { projectId: pid } : {}),
        q: f.q,
        categories: f.niche || '',
        genders: genderParam,
        city: f.city,
        language: f.language,
        followerMin: f.followerMin,
        followerMax: f.followerMax,
        sortBy: f.sortBy
      });
      const jwt = sessionStorage.getItem('ew_brand_jwt');
      const [rows, wl] = await Promise.all([
        api('/influencers?' + qs.toString()).catch(() => []),
        fetch(`/api/v1/brand/${state.brandId}/wishlist`, { credentials: 'same-origin', headers: { 'X-EW-Portal-Role': 'BRAND', ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}) } })
          .then((r) => r.ok ? r.json() : []).catch(() => [])
      ]);
      const wlIds = new Set((Array.isArray(wl) ? wl : []).map((w) => Number(w.talentId ?? w.talent?.id ?? w.id)).filter(Boolean));
      state.wishlistIds = wlIds;
      let filtered = Array.isArray(rows) ? rows : [];
      if (f.sourceTab === 'WISHLISTED' || f.creatorSource === 'WISHLISTED') {
        filtered = filtered.filter((t) => wlIds.has(Number(t.id)));
      } else if (f.sourceTab === 'UGC') {
        filtered = filtered.filter((t) => /influencer|ugc|creator/i.test(`${t.category || ''} ${t.specialty || ''}`));
      } else if (f.sourceTab === 'ACTORS') {
        filtered = filtered.filter((t) => /actor|model/i.test(`${t.category || ''} ${t.specialty || ''}`));
      }
      state.influencers = filtered;
    }
    if (['invitations', 'schedule', 'active'].includes(state.tab)) {
      const [invs, subs, pays] = await Promise.all([
        api('/invitations').catch(() => []),
        api('/submissions').catch(() => []),
        api('/payments').catch(() => [])
      ]);
      state.invitations = invs;
      state.submissions = subs;
      state.payments = pays;
    }
    if (state.tab === 'agreements') state.agreements = await api('/agreements').catch(() => []);
    if (state.tab === 'submissions') {
      const [subs, pays] = await Promise.all([api('/submissions').catch(() => []), api('/payments').catch(() => [])]);
      state.submissions = subs;
      state.payments = pays;
    }
    if (state.tab === 'payments') state.payments = await api('/payments').catch(() => []);
    if (state.tab === 'analytics') state.analytics = await api('/analytics').catch(() => ({}));
  }

  async function renderAll() {
    const root = document.getElementById('ons-brand-root');
    if (!root || !state.brandId) return;
    await loadTab();
    const agrCount = (state.agreements || []).length;
    const tabs = [
      ['invitations', 'Projects & Invites'],
      ['schedule', 'Active Work & Submissions'],
      ['agreements', `Agreements${agrCount ? ` (${agrCount})` : ''}`],
      ['payments', 'Payments']
    ];
    const renderActiveCombined = () => renderScheduleTab() + '<div style="margin-top:16px;">' + renderSubmissionsTab() + '</div>';
    const body = {
      create: renderCreateTab,
      invite: renderInviteTab,
      invitations: renderInvitationsTab,
      schedule: renderActiveCombined,
      active: renderActiveCombined,
      agreements: renderAgreementsTab,
      submissions: renderActiveCombined,
      payments: renderPaymentsTab
    }[state.tab] || renderInvitationsTab;

    const activePill = (state.tab === 'create' || state.tab === 'invite') ? 'invitations' : (state.tab === 'active' || state.tab === 'submissions' ? 'schedule' : state.tab);

    root.innerHTML = `
      <div class="bph-section-header-card">
        <div class="bph-section-header-top">
          <div class="bph-section-header-left">
            <div class="bph-section-title-row">
              <h2>Influencer Projects</h2>
            </div>
            <p class="bph-section-subtitle">Manage On-site, Remote &amp; Hybrid collaborations, invitations, agreements &amp; payouts.</p>
          </div>
        </div>
        <div class="bph-subtabs bph-header-subtabs">${tabs.map(([id, lbl]) => `<button type="button" class="bph-tab ${activePill === id ? 'active' : ''}" data-ons-tab="${id}">${lbl}</button>`).join('')}</div>
      </div>
      ${body()}
    `;

    root.querySelector('#ons-open-create-btn')?.addEventListener('click', () => { state.editingId = null; state.tab = 'create'; renderAll(); });

    root.querySelectorAll('[data-ons-tab]').forEach((b) => b.addEventListener('click', () => { state.tab = b.dataset.onsTab; renderAll(); }));
    root.querySelector('#ons-new-btn')?.addEventListener('click', () => { state.editingId = null; renderAll(); });

    root.querySelectorAll('[data-ons-ltype]').forEach((b) => b.addEventListener('click', () => { state.listFilters.projectType = b.dataset.onsLtype; renderAll(); }));
    root.querySelectorAll('[data-ons-lcat]').forEach((b) => b.addEventListener('click', () => { state.listFilters.collabCategory = b.dataset.onsLcat; renderAll(); }));
    root.querySelectorAll('[data-ons-fgen]').forEach((b) => b.addEventListener('click', () => { state.filters.gender = b.dataset.onsFgen; renderAll(); }));

    root.querySelectorAll('input[name="projectType"]').forEach((r) => r.addEventListener('change', () => {
      const mode = r.value;
      const show = (id, vis) => { const el = root.querySelector(id); if (el) el.style.display = vis ? '' : 'none'; };
      const venueLbl = root.querySelector('#ons-venue-lbl');
      const cityLbl = root.querySelector('#ons-city-lbl');
      const cityInp = root.querySelector('#ons-city-inp');
      const shootLbl = root.querySelector('#ons-shootdate-lbl');
      if (mode === 'Remote') {
        show('#ons-venue-wrap', false); show('#ons-ship-wrap', true); show('#ons-hybrid-note-wrap', false);
        show('#ons-draftdate-wrap', true); show('#ons-finaldate-wrap', false);
        show('#ons-timeslot-wrap', false); show('#ons-duration-wrap', false); show('#ons-days-wrap', false); show('#ons-reporting-wrap', false); show('#ons-travel-wrap', false); show('#ons-perks-wrap', false);
        if (cityLbl) cityLbl.textContent = 'City';
        if (cityInp && !cityInp.value) cityInp.value = 'Remote / Pan-India';
        if (shootLbl) shootLbl.textContent = 'Final Post / Go-Live Date *';
      } else if (mode === 'Hybrid') {
        show('#ons-venue-wrap', true); show('#ons-ship-wrap', false); show('#ons-hybrid-note-wrap', true);
        show('#ons-draftdate-wrap', true); show('#ons-finaldate-wrap', true);
        show('#ons-timeslot-wrap', true); show('#ons-duration-wrap', true); show('#ons-days-wrap', true); show('#ons-reporting-wrap', true); show('#ons-travel-wrap', true); show('#ons-perks-wrap', true);
        if (venueLbl) venueLbl.textContent = 'Optional Meetup / Shoot Venue';
        if (cityLbl) cityLbl.textContent = 'City *';
        if (shootLbl) shootLbl.textContent = 'Shoot / Meetup Date *';
      } else {
        show('#ons-venue-wrap', true); show('#ons-ship-wrap', false); show('#ons-hybrid-note-wrap', false);
        show('#ons-draftdate-wrap', false); show('#ons-finaldate-wrap', false);
        show('#ons-timeslot-wrap', true); show('#ons-duration-wrap', true); show('#ons-days-wrap', true); show('#ons-reporting-wrap', true); show('#ons-travel-wrap', true); show('#ons-perks-wrap', true);
        if (venueLbl) venueLbl.textContent = 'Venue / Address (hidden until accepted) *';
        if (cityLbl) cityLbl.textContent = 'Shoot City *';
        if (shootLbl) shootLbl.textContent = 'Shoot Date *';
      }
    }));

    let pub = false;
    let inviteAfter = false;
    root.querySelectorAll('#ons-proj-form button[type="submit"]').forEach((b) => b.addEventListener('click', () => {
      pub = b.dataset.pub === 'true';
      inviteAfter = b.dataset.inviteAfter === 'true';
    }));
    root.querySelector('#ons-proj-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      const selectedCollab = fd.get('collabCategory') || '';
      const catArr = fd.getAll('categories');
      if (selectedCollab && !catArr.includes(selectedCollab)) catArr.unshift(selectedCollab);
      const mode = fd.get('projectType') || 'On-site';
      const notesExtra = [
        fd.get('notes') || '',
        mode === 'Remote' ? `Product Shipping Required: ${fd.get('productShipping') || 'No'}` : '',
        mode === 'Hybrid' && fd.get('remoteNote') ? `Remote Deliverables: ${fd.get('remoteNote')}` : ''
      ].filter(Boolean).join(' | ');
      const payload = {
        projectName: fd.get('projectName'), brandProduct: fd.get('brandProduct'), objective: selectedCollab || fd.get('objective'), brief: fd.get('brief'),
        projectType: mode,
        shootCity: mode === 'Remote' ? (fd.get('shootCity') || 'Remote / Pan-India') : fd.get('shootCity'),
        venueAddress: mode === 'Remote' ? '' : fd.get('venueAddress'),
        shootDate: fd.get('shootDate'), timeSlot: fd.get('timeSlot'),
        shootDuration: fd.get('shootDuration'), shootDays: fd.get('shootDays'), reportingTime: fd.get('reportingTime'),
        budgetPerInfluencer: fd.get('budgetPerInfluencer'),
        numberOfInfluencers: Number(fd.get('numberOfInfluencers') || 1),
        maxInfluencers: Number(fd.get('numberOfInfluencers') || 1),
        totalBudget: Number(fd.get('budgetPerInfluencer') || 0) * Math.max(1, Number(fd.get('numberOfInfluencers') || 1)),
        travelAllowance: fd.get('travelAllowance'),
        contactPerson: fd.get('contactPerson'), contactPhone: fd.get('contactPhone'), inviteDeadline: fd.get('inviteDeadline'),
        followerMin: null, followerMax: null,
        languages: fd.get('languages'), notes: notesExtra,
        platforms: fd.getAll('platforms'), deliverables: fd.getAll('deliverables'), categories: catArr, genderRequirement: fd.getAll('genderRequirement'),
        travelStayCovered: fd.has('travelStayCovered'), wardrobeMakeupProvided: fd.has('wardrobeMakeupProvided'), publish: pub
      };
      try {
        if (state.editingId) {
          const updatedId = state.editingId;
          await api(`/projects/${updatedId}`, { method: 'PUT', body: JSON.stringify(payload) });
          state.editingId = null;
          if (inviteAfter) {
            state.selectedProjectId = updatedId;
            state.filters.platform = (payload.platforms || []).length === 1 ? payload.platforms[0] : 'ALL';
            state.filters.niche = (payload.categories || []).length ? payload.categories[0] : '';
            state.filters.language = payload.languages || '';
            const gList = payload.genderRequirement || [];
            state.filters.gender = (gList.includes('Male') && gList.includes('Female')) ? 'BOTH' : (gList.length === 1 ? gList[0] : 'ALL');
            state.tab = 'invite';
            toast(`Project updated! Select up to ${payload.numberOfInfluencers || 1} Influencers to invite.`);
          } else {
            toast(pub ? 'Project updated & published!' : 'Project updated.');
          }
        } else {
          const created = await api('/projects', { method: 'POST', body: JSON.stringify(payload) });
          state.editingId = null;
          if (inviteAfter && created?.id) {
            state.selectedProjectId = created.id;
            state.filters.platform = (payload.platforms || []).length === 1 ? payload.platforms[0] : 'ALL';
            state.filters.niche = (payload.categories || []).length ? payload.categories[0] : '';
            state.filters.language = payload.languages || '';
            const gList = payload.genderRequirement || [];
            if (gList.includes('Male') && gList.includes('Female')) state.filters.gender = 'BOTH';
            else if (gList.length === 1) state.filters.gender = gList[0];
            else state.filters.gender = 'ALL';
            state.tab = 'invite';
            toast(`Project published! Select up to ${payload.numberOfInfluencers || 1} Influencers to invite.`);
          } else {
            toast(pub ? 'Project published!' : 'Saved as draft.');
          }
        }
        await renderAll();
      } catch (err) { toast(err.message); }
    });

    root.querySelectorAll('[data-ons-edit]').forEach((b) => b.addEventListener('click', () => { state.editingId = Number(b.dataset.onsEdit); renderAll(); window.scrollTo({ top: 0, behavior: 'smooth' }); }));
    root.querySelectorAll('[data-ons-dup]').forEach((b) => b.addEventListener('click', async () => { await api(`/projects/${b.dataset.onsDup}/duplicate`, { method: 'POST' }); toast('Project duplicated.'); renderAll(); }));
    root.querySelectorAll('[data-ons-arch]').forEach((b) => b.addEventListener('click', async () => { await api(`/projects/${b.dataset.onsArch}/archive`, { method: 'POST' }); toast('Project archived.'); renderAll(); }));
    root.querySelectorAll('[data-ons-goto-inv]').forEach((b) => b.addEventListener('click', () => { state.selectedProjectId = Number(b.dataset.onsGotoInv); state.tab = 'invite'; renderAll(); }));

    root.querySelector('#ons-inv-proj')?.addEventListener('change', (e) => { state.selectedProjectId = Number(e.target.value); state.selectedInfluencers.clear(); renderAll(); });
    root.querySelectorAll('[data-ons-src]').forEach((b) => b.addEventListener('click', () => {
      state.filters.sourceTab = b.dataset.onsSrc;
      state.filters.creatorSource = b.dataset.onsSrc === 'WISHLISTED' ? 'WISHLISTED' : 'ALL';
      renderAll();
    }));
    root.querySelector('#ons-f-apply')?.addEventListener('click', () => {
      state.filters.q = root.querySelector('#ons-f-q')?.value.trim() || '';
      state.filters.gender = root.querySelector('#ons-f-gen')?.value || 'ALL';
      state.filters.niche = root.querySelector('#ons-f-niche')?.value || '';
      state.filters.city = root.querySelector('#ons-f-city')?.value.trim() || '';
      state.filters.platform = root.querySelector('#ons-f-plat')?.value || 'ALL';
      state.filters.language = root.querySelector('#ons-f-lang')?.value.trim() || '';
      state.filters.showreel = root.querySelector('#ons-f-reel')?.value || 'ALL';
      state.filters.workAge = root.querySelector('#ons-f-age')?.value || 'ALL';
      state.filters.creatorSource = root.querySelector('#ons-f-csrc')?.value || 'ALL';
      if (state.filters.creatorSource === 'WISHLISTED') state.filters.sourceTab = 'WISHLISTED';
      const fSel = root.querySelector('#ons-f-fpreset');
      if (fSel) {
        state.filters.followerPreset = fSel.value;
        state.filters.followerMin = fSel.selectedOptions?.[0]?.dataset?.mn || '';
        state.filters.followerMax = fSel.selectedOptions?.[0]?.dataset?.mx || '';
      }
      renderAll();
    });
    root.querySelector('#ons-f-reset')?.addEventListener('click', () => {
      state.filters = { q: '', sourceTab: 'ALL', creatorSource: 'ALL', platform: 'ALL', gender: 'ALL', niche: '', city: '', followerMin: '', followerMax: '', followerPreset: '', language: '', showreel: 'ALL', workAge: 'ALL', sortBy: 'FOLLOWERS' };
      renderAll();
    });
    root.querySelectorAll('[data-ons-fpreset]').forEach((btn) => btn.addEventListener('click', () => {
      state.filters.followerPreset = btn.dataset.onsFpreset;
      state.filters.followerMin = btn.dataset.fmin || '';
      state.filters.followerMax = btn.dataset.fmax || '';
      renderAll();
    }));
    root.querySelectorAll('[data-ons-pick]').forEach((cb) => cb.addEventListener('change', () => {
      const id = Number(cb.dataset.onsPick);
      if (cb.checked) state.selectedInfluencers.add(id); else state.selectedInfluencers.delete(id);
      const btn = root.querySelector('#ons-bulk-send'); if (btn) btn.textContent = `Send Project Request (${state.selectedInfluencers.size})`;
    }));
    root.querySelector('#ons-sel-all')?.addEventListener('click', () => { state.influencers.filter((i) => !i.alreadyInvited).forEach((i) => state.selectedInfluencers.add(i.id)); renderAll(); });
    root.querySelector('#ons-sel-clear')?.addEventListener('click', () => { state.selectedInfluencers.clear(); renderAll(); });
    root.querySelector('#ons-bulk-send')?.addEventListener('click', async () => {
      if (!state.selectedInfluencers.size) { toast('Select at least one influencer.'); return; }
      const msg = prompt('Custom invitation message:', 'We would love to invite you to our on-site ad shoot!') || '';
      const res = await api(`/projects/${state.selectedProjectId}/invite-bulk`, { method: 'POST', body: JSON.stringify({ talentIds: [...state.selectedInfluencers], customMessage: msg }) });
      state.selectedInfluencers.clear();
      toast(`Sent ${res.sent} invitation(s)!`);
      state.tab = 'invitations';
      renderAll();
    });

    root.querySelectorAll('[data-ons-inv-act]').forEach((b) => b.addEventListener('click', async () => {
      await api(`/invitations/${b.dataset.id}/${b.dataset.onsInvAct}`, { method: 'POST' });
      toast('Invitation updated.'); renderAll();
    }));
    root.querySelectorAll('[data-ons-chat]').forEach((b) => b.addEventListener('click', () => openChat(b.dataset.onsChat, b.dataset.title, b.dataset.ann === 'true')));
    root.querySelectorAll('[data-ons-resched]').forEach((b) => b.addEventListener('click', async () => {
      const newDate = prompt('New shoot date (YYYY-MM-DD):'); if (!newDate) return;
      const timeSlot = prompt('New time slot (optional):') || '';
      await api(`/projects/${b.dataset.onsResched}/reschedule`, { method: 'POST', body: JSON.stringify({ shootDate: newDate, timeSlot }) });
      toast('Shoot rescheduled & team notified.'); renderAll();
    }));
    root.querySelectorAll('[data-ons-agr]').forEach((b) => b.addEventListener('click', () => {
      const a = state.agreements.find((x) => String(x.id) === b.dataset.onsAgr); if (!a) return;
      openModal(`
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;"><h3 style="margin:0;">Agreement — ${esc(a.projectName)}</h3><button class="bph-btn bph-btn-ghost" data-ons-close>Close</button></div>
        <div class="bph-agr-section"><h5>Scope</h5><p>${esc(a.scopeText)}</p></div>
        <div class="bph-agr-section"><h5>Deliverables</h5><p>${esc(a.deliverablesText)}</p></div>
        <div class="bph-agr-section"><h5>Schedule &amp; Travel</h5><p>${esc(a.scheduleAndTravelText)}</p></div>
        <div class="bph-agr-section"><h5>Usage Rights</h5><p>${esc(a.usageRightsText)}</p></div>
        <div class="bph-agr-section"><h5>Cancellation Terms</h5><p>${esc(a.cancellationTermsText)}</p></div>
        ${!a.brandAccepted ? `<div class="bph-esig-box"><h5>E-Sign Agreement</h5><input id="ons-sig-name" class="bph-input" placeholder="Typed legal name" style="margin-bottom:8px;"><canvas id="ons-sig-cv" class="bph-esig-canvas" width="440" height="110"></canvas><button type="button" class="bph-btn bph-btn-ghost" id="ons-sig-clr" style="margin-top:6px;">Clear</button></div><div class="bph-actions"><button type="button" class="bph-btn" id="ons-agr-ok">Accept &amp; E-Sign</button></div>` : ''}
      `);
      const pad = initSigPad(document.getElementById('ons-sig-cv'));
      document.getElementById('ons-sig-clr')?.addEventListener('click', () => pad.clear());
      document.getElementById('ons-agr-ok')?.addEventListener('click', async () => {
        const name = document.getElementById('ons-sig-name')?.value.trim(); if (!name) { toast('Enter your legal name.'); return; }
        await api(`/agreements/${a.id}/accept`, { method: 'POST', body: JSON.stringify({ signatureName: name, signatureData: pad.isEmpty() ? null : pad.toDataURL() }) });
        toast('Agreement e-signed.'); closeModal(); renderAll();
      });
    }));
    root.querySelectorAll('[data-ons-sub]').forEach((b) => b.addEventListener('click', async () => {
      const act = b.dataset.onsSub; let fb = '';
      if (act === 'REQUEST_CHANGES') { fb = prompt('Feedback comments:'); if (!fb) return; }
      await api(`/submissions/${b.dataset.id}/${act}`, { method: 'POST', body: JSON.stringify({ feedback: fb, usageRightsConfirmed: true }) });
      toast(act === 'APPROVE_FINAL' ? 'Final Draft approved! Ready to pay via Razorpay.' : (act === 'APPROVE_DRAFT' ? 'Draft approved! Influencer can now submit Final Draft.' : 'Changes requested.'));
      renderAll();
    }));
    root.querySelectorAll('[data-ons-pay]').forEach((b) => b.addEventListener('click', () => {
      const payId = b.dataset.onsPay;
      const invId = b.dataset.invId || '';
      const amt = Math.max(1, Number(b.dataset.amt || 1));
      const lbl = b.dataset.lbl || 'Influencer Payout';
      const bg = document.createElement('div');
      bg.id = 'ons-mode-modal-bg';
      bg.className = 'bph-modal-bg';
      bg.innerHTML = `<div class="bph-root bph-modal">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
          <h3 style="margin:0;">Select Payment Mode</h3>
          <button type="button" class="bph-btn bph-btn-ghost" id="ons-mm-close">Close</button>
        </div>
        <div class="bph-agr-section" style="margin-bottom:12px;font-size:0.86rem;">
          <div><strong>${esc(lbl)}</strong></div>
          <div style="margin-top:4px;">Payable Amount: <strong style="color:#B81D24;font-size:1.05rem;">${money(amt)}</strong></div>
        </div>
        <div class="bph-subtabs" style="margin-bottom:12px;">
          <button type="button" class="bph-tab active" data-mm-tab="online">Online Payment (Razorpay)</button>
          <button type="button" class="bph-tab" data-mm-tab="offline">Offline Payment (Cash / UPI / Bank)</button>
        </div>
        <div id="ons-mm-online">
          <p style="font-size:0.82rem;color:#64748b;">Instant checkout via Razorpay. Automatically marks PAID and updates payment history on both dashboards.</p>
          <button type="button" class="bph-btn" id="ons-mm-rzp-btn">Proceed with Razorpay (${money(amt)})</button>
        </div>
        <form id="ons-mm-offline" hidden>
          <div class="bph-field"><label>Offline Method *</label>
            <select name="offlineMethod" class="bph-select" required>
              <option value="CASH">Cash (On-Site Handover)</option>
              <option value="UPI">UPI Transfer</option>
              <option value="BANK_TRANSFER">Bank Transfer</option>
            </select>
          </div>
          <div class="bph-grid-2">
            <div class="bph-field"><label>Payment Date *</label><input name="paymentDate" type="date" class="bph-input" required value="${new Date().toISOString().slice(0, 10)}"></div>
            <div class="bph-field"><label>Amount Paid (₹) *</label><input name="amount" type="number" class="bph-input" required value="${amt}"></div>
          </div>
          <div class="bph-field"><label>Voucher / Reference Number (Optional)</label><input name="referenceNumber" class="bph-input" placeholder="Auto-generated if left blank"></div>
          <div class="bph-field">
            <label style="display:flex;gap:8px;align-items:flex-start;cursor:pointer;font-size:0.8rem;color:var(--bph-text);">
              <input type="checkbox" id="ons-mm-chk" required style="margin-top:2px;accent-color:#B81D24;">
              <span>I confirm that I have paid this amount to the influencer.</span>
            </label>
          </div>
          <button type="submit" class="bph-btn">Submit Offline Confirmation</button>
        </form>
      </div>`;
      document.body.appendChild(bg);
      bg.querySelector('#ons-mm-close')?.addEventListener('click', () => bg.remove());
      bg.querySelectorAll('[data-mm-tab]').forEach((t) => t.addEventListener('click', () => {
        bg.querySelectorAll('[data-mm-tab]').forEach((x) => x.classList.toggle('active', x === t));
        bg.querySelector('#ons-mm-online').hidden = t.dataset.mmTab !== 'online';
        bg.querySelector('#ons-mm-offline').hidden = t.dataset.mmTab !== 'offline';
      }));
      bg.querySelector('#ons-mm-rzp-btn')?.addEventListener('click', async () => {
        bg.remove();
        if (window.EWRazorpay?.checkout) {
          await window.EWRazorpay.checkout({ amount: amt, moduleType: 'ONSITE_MILESTONE', referenceId: Number(payId), description: lbl, onSuccess: async (vr) => { await api(`/payments/${payId}/mark-paid`, { method: 'POST', body: JSON.stringify({ paymentRef: vr?.paymentId || '' }) }); toast('Paid via Razorpay!'); renderAll(); window.ewBrandBilling?.load?.(); } }).catch(() => {});
        } else {
          await api(`/payments/${payId}/mark-paid`, { method: 'POST', body: JSON.stringify({}) }); toast('Marked paid.'); renderAll();
        }
      });
      bg.querySelector('#ons-mm-offline')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const fd = new FormData(e.target);
        const url = invId
          ? `/api/v1/influencer-projects/invitations/${invId}/payments/offline`
          : `/api/v1/influencer-projects/${state.selectedProjectId || 0}/influencers/0/payments/offline`;
        await fetch(url, {
          method: 'POST', credentials: 'same-origin', headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            offlineMethod: fd.get('offlineMethod'),
            paymentDate: fd.get('paymentDate'),
            amount: Number(fd.get('amount') || amt),
            referenceNumber: fd.get('referenceNumber') || ''
          })
        });
        bg.remove();
        toast('Offline payment submitted! Waiting for Influencer confirmation.');
        renderAll();
      });
    }));
    root.querySelector('#ons-csv-btn')?.addEventListener('click', () => {
      const a = state.analytics || {};
      const csv = `Metric,Value\nInvites Sent,${a.invitesSent || 0}\nAccepted,${a.accepted || 0}\nDeclined,${a.declined || 0}\nAcceptance Rate,${a.acceptanceRate || 0}%\nTotal Reach,${a.totalReachEstimate || 0}\nTotal Paid,${a.totalSpendPaid || 0}\nCost Per Influencer,${a.costPerInfluencer || 0}`;
      const el = document.createElement('a'); el.href = URL.createObjectURL(new Blob([csv], { type: 'text/csv' })); el.download = 'onsite-project-analytics.csv'; el.click();
    });
  }

  window.EW_ONSITE_BRAND = {
    render(brandId) {
      state.brandId = brandId || window.brandId || 1;
      renderAll();
      if (!window.__onsBrandSyncTimer) {
        window.__onsBrandSyncTimer = setInterval(() => {
          const sec = document.getElementById('page-onsite-projects');
          if (sec && !sec.hidden && ['invitations', 'active', 'schedule', 'submissions', 'payments'].includes(state.tab)) {
            renderAll();
          }
        }, 12000);
      }
    },
    toggleCreate() {
      if (state.tab === 'create') {
        state.tab = 'invitations';
      } else {
        state.editingId = null;
        state.tab = 'create';
      }
      renderAll();
    },
    openPayInfluencerModal(projectId, talentId, talentName, baseFee, travelAmt) {
      const base = Number(baseFee || 0) + Number(travelAmt || 0);
      const gst = Math.round(base * 0.18);
      const total = base + gst;
      const bg = document.createElement('div');
      bg.id = 'ons-pay-modal-bg';
      bg.className = 'bph-modal-bg';
      bg.innerHTML = `<div class="bph-root bph-modal">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
          <h3 style="margin:0;">Pay Influencer — ${esc(talentName || 'Creator')}</h3>
          <button type="button" class="bph-btn bph-btn-ghost" id="ons-pay-close">Close</button>
        </div>
        <div class="bph-agr-section" style="margin-bottom:10px;font-size:0.84rem;">
          Fee + Travel: <strong>${money(base)}</strong> · GST (18%): <strong>${money(gst)}</strong> · Total: <strong style="color:#B81D24;">${money(total)}</strong>
        </div>
        <div class="bph-subtabs" style="margin-bottom:10px;">
          <button type="button" class="bph-tab active" data-opm="online">Online Payment (Razorpay)</button>
          <button type="button" class="bph-tab" data-opm="offline">Offline Payment (Cash / UPI / Bank)</button>
        </div>
        <div id="ons-pm-online">
          <button type="button" class="bph-btn" id="ons-pay-online-btn">Pay ${money(total)} Online Now</button>
        </div>
        <form id="ons-pm-offline" hidden>
          <div class="bph-field"><label>Offline Method *</label>
            <select name="offlineMethod" class="bph-select" required>
              <option value="CASH">Cash (On-Site Handover)</option>
              <option value="UPI">UPI Transfer</option>
              <option value="BANK_TRANSFER">Bank Transfer (NEFT/IMPS)</option>
            </select>
          </div>
          <div class="bph-field"><label>Reference / Voucher Number (Optional)</label><input name="referenceNumber" class="bph-input" placeholder="Auto-generated if blank"></div>
          <div class="bph-field">
            <label style="display:flex;gap:8px;align-items:flex-start;cursor:pointer;font-size:0.8rem;color:var(--bph-text);">
              <input type="checkbox" id="ons-pay-chk" required style="margin-top:2px;accent-color:#B81D24;">
              <span>I confirm that I have paid the above amount to the influencer.</span>
            </label>
          </div>
          <button type="submit" class="bph-btn">Confirm Payment Sent</button>
        </form>
      </div>`;
      document.body.appendChild(bg);
      bg.querySelector('#ons-pay-close')?.addEventListener('click', () => bg.remove());
      bg.querySelectorAll('[data-opm]').forEach((b) => b.addEventListener('click', () => {
        bg.querySelectorAll('[data-opm]').forEach((x) => x.classList.toggle('active', x === b));
        bg.querySelector('#ons-pm-online').hidden = b.dataset.opm !== 'online';
        bg.querySelector('#ons-pm-offline').hidden = b.dataset.opm !== 'offline';
      }));
      bg.querySelector('#ons-pay-online-btn')?.addEventListener('click', async () => {
        await fetch(`/api/v1/influencer-projects/${projectId}/influencers/${talentId}/payments/online`, {
          method: 'POST', credentials: 'same-origin', headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ amount: total, talentName, brandId: state.brandId })
        });
        toast('Online payment marked PAID!'); bg.remove(); renderAll();
      });
      bg.querySelector('#ons-pm-offline')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const fd = new FormData(e.target);
        await fetch(`/api/v1/influencer-projects/${projectId}/influencers/${talentId}/payments/offline`, {
          method: 'POST', credentials: 'same-origin', headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ offlineMethod: fd.get('offlineMethod'), referenceNumber: fd.get('referenceNumber'), amount: total, talentName, brandId: state.brandId })
        });
        toast('Offline payment sent! Waiting for influencer confirmation.'); bg.remove(); renderAll();
      });
    }
  };

  // Live auto-calculation of Total Budget = Budget / Influencer * Number of Influencers
  document.addEventListener('input', (e) => {
    if (e.target?.id === 'ons-budget-per' || e.target?.id === 'ons-num-inf') {
      const bp = Number(document.getElementById('ons-budget-per')?.value || 0);
      const n = Math.max(1, Number(document.getElementById('ons-num-inf')?.value || 1));
      const tot = document.getElementById('ons-total-budget');
      if (tot) tot.value = bp > 0 ? String(bp * n) : '';
    }
  });
})();
