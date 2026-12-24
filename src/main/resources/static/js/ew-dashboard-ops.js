/**
 * Casting Company Operational Modules for Entertainment World Dashboard:
 * - Audition Scheduling, Video Reviews, Ratings & Feedback
 * - Actor Side-by-Side Compare, Shortlist, Selection & Backup Pipeline
 * - Communication Center & Notifications History
 * - Casting Analytics Reports + Excel & PDF Downloads
 * - Team Management & Role Permissions
 * - Artist Contracts & Production Expense Tracking
 */
window.EW_OPS = (() => {
  function opBadge(val) {
    const v = String(val || '').toLowerCase();
    if (['selected', 'completed', 'signed', 'confirmed', 'offer_accepted', 'reimbursed', 'verified', 'accepted', 'committed', 'paid'].includes(v)) return 'badge-approved';
    if (['scheduled', 'rescheduled', 'reschedule_requested', 'audition_completed', 'shortlisted', 'offer_sent', 'sent', 'draft', 'in_progress', 'paused', 'more_info_requested', 'due_diligence', 'term_sheet', 'pending', 'advance_paid', 'partially_paid'].includes(v)) return 'badge-pending';
    if (['cancelled', 'terminated', 'closed', 'declined', 'rejected', 'offer_declined'].includes(v)) return 'badge-rejected';
    return EW.badgeClass(val);
  }

  function stars(rating) {
    if (!rating) return '<span style="color:var(--text-muted); font-size:0.78rem;">Not rated</span>';
    const r = Number(rating);
    return `<span style="color:#D97706; font-weight:800;">${'★'.repeat(r)}${'☆'.repeat(5 - r)}</span> <span class="mono" style="font-size:0.78rem;">(${r}/5)</span>`;
  }

  function showLoading(label = 'Loading module data...') {
    document.getElementById('dash-view').innerHTML = `
      <div class="card" style="padding:48px; text-align:center;">
        <div class="ew-spinner" style="margin:0 auto 12px;"></div>
        <div style="font-weight:700; color:var(--text-muted);">${EW.esc(label)}</div>
      </div>`;
  }

  function emptyState(title, subtitle, actionHtml = '') {
    return `
      <div class="card" style="padding:36px; text-align:center;">
        <div style="font-size:1.1rem; font-weight:800; color:var(--bg-obsidian); margin-bottom:6px;">${EW.esc(title)}</div>
        <p style="margin:0 auto 14px; max-width:460px; color:var(--text-muted); font-size:0.88rem;">${EW.esc(subtitle)}</p>
        ${actionHtml}
      </div>`;
  }

  let audState = { projectId: '', status: 'ALL', mode: 'ALL', professionalType: 'ALL', source: 'ALL', data: null };
  let reqState = { projectId: '', tab: 'ALL', professionalType: 'ALL', data: null };
  let selState = { projectId: '', professionalType: 'ALL', view: 'SHORTLISTED', compareIds: [] };
  let msgState = { channel: 'ALL', artistId: '', projectId: '' };
  let teamState = { members: [], projects: [] };
  let finState = { subTab: 'CONTRACTS', contracts: [] };

  // ==================== 5. AUDITION MANAGEMENT ====================
  async function renderAuditions() {
    showLoading('Loading audition schedule...');
    try {
      const qs = new URLSearchParams();
      if (audState.projectId) qs.set('projectId', audState.projectId);
      qs.set('status', audState.status);
      qs.set('mode', audState.mode);
      qs.set('professionalType', audState.professionalType || 'ALL');

      const data = await EW.api(`/api/dashboard/ops/auditions?${qs}`);
      audState.data = data;
      const stats = data.stats || {};
      const allAuds = [...(data.auditions || [])].sort((x, y) => {
        const tx = Date.parse(x.createdAt || x.updatedAt || '') || 0;
        const ty = Date.parse(y.createdAt || y.updatedAt || '') || 0;
        if (ty !== tx) return ty - tx;
        return Number(y.id || 0) - Number(x.id || 0);
      });
      const isFromReceived = (a) => a.sentByCc === false || (a.sentByCc === undefined && a.directApplicationId != null && Number(a.directApplicationId) > 0);
      const sentByCcCount = allAuds.filter(a => !isFromReceived(a)).length;
      const fromReceivedCount = allAuds.filter(isFromReceived).length;
      const src = audState.source || 'ALL';
      const list = src === 'SENT_BY_CC'
        ? allAuds.filter(a => !isFromReceived(a))
        : (src === 'FROM_RECEIVED' ? allAuds.filter(isFromReceived) : allAuds);

      document.getElementById('dash-view').innerHTML = `
        <div class="dash-page-head" style="margin-bottom:10px;">
          <div>
            <h2 style="font-size:1.25rem; margin:0 0 2px;">Auditions &amp; Screen Tests</h2>
            <p class="dash-sub" style="font-size:0.8rem; margin:0;">Filter between requests sent by CC and auditions scheduled from Requests Received.</p>
          </div>
          <div style="display:flex; gap:8px; flex-wrap:wrap; align-items:center;">
            <button type="button" class="btn btn-primary btn-sm" onclick="EW_OPS.openScheduleAuditionModal()">+ Send Audition Request</button>
          </div>
        </div>

        <div class="kpi-grid" style="grid-template-columns:repeat(5, minmax(0,1fr)); gap:8px; margin-bottom:10px;">
          <div class="kpi-card" style="padding:8px 12px; border-radius:10px;"><div class="kpi-label" style="font-size:0.62rem; margin-bottom:2px;">Total</div><div class="kpi-val mono" style="font-size:1.1rem;">${stats.total || 0}</div></div>
          <div class="kpi-card" style="padding:8px 12px; border-radius:10px;"><div class="kpi-label" style="font-size:0.62rem; margin-bottom:2px;">Scheduled</div><div class="kpi-val mono" style="font-size:1.1rem; color:var(--crimson);">${stats.scheduled || 0}</div></div>
          <div class="kpi-card" style="padding:8px 12px; border-radius:10px;"><div class="kpi-label" style="font-size:0.62rem; margin-bottom:2px;">Completed</div><div class="kpi-val mono" style="font-size:1.1rem; color:#0D7F44;">${stats.completed || 0}</div></div>
          <div class="kpi-card" style="padding:8px 12px; border-radius:10px;"><div class="kpi-label" style="font-size:0.62rem; margin-bottom:2px;">Online / Off.</div><div class="kpi-val mono" style="font-size:1.1rem;">${stats.online || 0} / ${stats.offline || 0}</div></div>
          <div class="kpi-card" style="padding:8px 12px; border-radius:10px;"><div class="kpi-label" style="font-size:0.62rem; margin-bottom:2px;">Cancelled</div><div class="kpi-val mono" style="font-size:1.1rem; color:#9B1C1C;">${stats.cancelled || 0}</div></div>
        </div>

        <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px; margin-bottom:10px;">
          <div style="display:flex; gap:8px; flex-wrap:wrap; align-items:center;">
            <select class="form-select" style="width:220px;" onchange="EW_OPS.filterAuditions('projectId', this.value)">
              <option value="">All Casting Projects</option>
              ${(data.projects || []).map(p => `<option value="${p.id}" ${String(audState.projectId) === String(p.id) ? 'selected' : ''}>${EW.esc(p.projectTitle)}</option>`).join('')}
            </select>
            <button type="button" class="btn btn-sm ${src === 'ALL' ? 'btn-primary' : 'btn-outline-dark'}" onclick="EW_OPS.filterAuditions('source', 'ALL')">All (${allAuds.length})</button>
            <button type="button" class="btn btn-sm ${src === 'SENT_BY_CC' ? 'btn-primary' : 'btn-outline-dark'}" onclick="EW_OPS.filterAuditions('source', 'SENT_BY_CC')">Sent by CC (${sentByCcCount})</button>
            <button type="button" class="btn btn-sm ${src === 'FROM_RECEIVED' ? 'btn-primary' : 'btn-outline-dark'}" onclick="EW_OPS.filterAuditions('source', 'FROM_RECEIVED')">From Requests Received (${fromReceivedCount})</button>
          </div>
          <button type="button" class="btn btn-outline-dark btn-sm"
            onclick="const p=document.getElementById('aud-filter-panel');const open=p.style.display==='none';p.style.display=open?'flex':'none';this.textContent=open?'Hide Filter ▲':'Filter ▼';">Filter ▼</button>
        </div>
        <div id="aud-filter-panel" class="card" style="display:none; padding:12px 16px; margin-bottom:12px; gap:10px; flex-wrap:wrap; align-items:center;">
          <select class="form-select" style="width:185px;" onchange="EW_OPS.filterAuditions('status', this.value)">
            ${['ALL', 'SCHEDULED', 'CONFIRMED', 'ACCEPTED', 'RESCHEDULE_REQUESTED', 'RESCHEDULED', 'COMPLETED', 'DECLINED', 'CANCELLED'].map(s => `<option value="${s}" ${audState.status === s ? 'selected' : ''}>Status: ${s}</option>`).join('')}
          </select>
          <select class="form-select" style="width:150px;" onchange="EW_OPS.filterAuditions('mode', this.value)">
            ${['ALL', 'Online', 'Offline'].map(m => `<option value="${m}" ${audState.mode === m ? 'selected' : ''}>Mode: ${m}</option>`).join('')}
          </select>
          <select class="form-select" style="width:185px;" onchange="EW_OPS.filterAuditions('professionalType', this.value)">
            <option value="ALL" ${audState.professionalType === 'ALL' ? 'selected' : ''}>All (Actor &amp; Influencer)</option>
            <option value="ACTOR" ${audState.professionalType === 'ACTOR' ? 'selected' : ''}>Actors Only</option>
            <option value="INFLUENCER" ${audState.professionalType === 'INFLUENCER' ? 'selected' : ''}>Influencers Only</option>
          </select>
        </div>

        ${list.length ? `
          <div style="display:grid; gap:14px;">
            ${list.map(a => `
              <div class="card" style="padding:18px 20px; display:flex; flex-direction:column; gap:14px;">
                <div style="display:flex; justify-content:space-between; align-items:flex-start; gap:16px; flex-wrap:wrap;">
                  <div style="display:flex; gap:14px; align-items:flex-start; flex:1 1 360px; min-width:0;">
                    <img src="${EW.safeImg(a.artistAvatar, a.artistName)}" alt="${EW.esc(a.artistName)}" style="width:62px; height:62px; border-radius:14px; object-fit:cover; object-position:center top; flex-shrink:0;">
                    <div style="flex:1; min-width:0;">
                      <div style="display:flex; gap:7px; align-items:center; flex-wrap:wrap; margin-bottom:5px;">
                        <strong style="font-size:1.02rem; color:var(--head);">${EW.esc(a.artistName)}</strong>
                        <span class="badge badge-neutral">${a.professionalType === 'INFLUENCER' ? 'Influencer' : 'Actor'}</span>
                        <span class="badge badge-neutral">${EW.esc(a.artistCategory)}</span>
                        <span class="badge ${opBadge(a.status)}">${EW.esc(a.status)}</span>
                        <span class="badge badge-neutral">${EW.esc(a.auditionMode)}</span>
                        ${a.applicationStatus ? `<span class="badge ${opBadge(a.applicationStatus)}">Cast: ${EW.esc(a.applicationStatus)}</span>` : ''}
                        ${a.offerStatus ? `<span class="badge ${opBadge(a.offerStatus)}">${EW.esc(a.offerStatus)}</span>` : ''}
                      </div>
                      <div style="font-size:0.84rem; color:var(--text-muted); line-height:1.45;">
                        Project: <strong style="color:var(--ink);">${EW.esc(a.projectTitle)}</strong> · Role: <strong>${EW.esc(a.roleName || 'Candidate')}</strong>
                      </div>
                      <div style="font-size:0.82rem; color:var(--text-body); margin-top:4px; line-height:1.45; overflow-wrap:break-word;">
                        📅 <strong>${EW.esc(a.auditionDate)}</strong> at <strong>${EW.esc(a.auditionTime)}</strong> · 📍 <span style="word-break:break-all;">${EW.esc(a.locationOrLink || '—')}</span>
                      </div>
                      ${a.rescheduleRequestedDate || a.rescheduleReason ? `<div style="font-size:0.78rem; color:#fde68a; background:rgba(251,191,36,0.12); border:1px solid rgba(251,191,36,0.3); padding:4px 8px; border-radius:8px; margin-top:6px; display:inline-block;">🔄 Reschedule Requested: <strong>${EW.esc(a.rescheduleRequestedDate || '')} ${EW.esc(a.rescheduleRequestedTime || '')}</strong> ${a.rescheduleReason ? '— ' + EW.esc(a.rescheduleReason) : ''}</div>` : ''}
                      ${a.feedback ? `<div style="font-size:0.8rem; color:var(--text-muted); margin-top:4px;">Panel note: "${EW.esc(a.feedback)}"</div>` : ''}
                    </div>
                  </div>
                  <div style="text-align:right; flex-shrink:0; min-width:120px;">
                    <div style="margin-bottom:4px;">${stars(a.rating)}</div>
                    <div style="font-size:0.78rem; color:var(--text-muted);">${a.invitationSent ? '✓ Invitation sent' : 'Pending invite'}</div>
                    ${a.createdAt ? `<div style="font-size:0.72rem; color:#94a3b8; margin-top:2px;">Sent: ${EW.esc(String(a.createdAt).replace('T', ' ').slice(0, 16))}</div>` : ''}
                  </div>
                </div>
                <div style="display:flex; gap:8px; flex-wrap:wrap; justify-content:flex-end; padding-top:12px; border-top:1px solid var(--border-light);">
                  ${a.auditionVideoUrl ? `<button type="button" class="btn btn-outline-dark btn-sm" onclick="playVideoModal('${EW.esc(a.auditionVideoUrl)}', '${EW.esc(a.artistName)} — Audition Reel')">▶ Video</button>` : ''}
                  ${a.status !== 'CANCELLED' && a.applicationStatus !== 'SHORTLISTED' && a.applicationStatus !== 'SELECTED' && a.applicationStatus !== 'CONFIRMED' ? `<button type="button" class="btn btn-outline-dark btn-sm" onclick="EW_OPS.quickAuditionDecision(${a.id}, 'SHORTLISTED')">★ Shortlist</button>` : ''}
                  <button type="button" class="btn btn-dark btn-sm" onclick="EW_OPS.openReviewAuditionModal(${a.id})">Review / Reschedule</button>
                  ${['COMPLETED', 'DECLINED', 'RESCHEDULE_REQUESTED'].includes(String(a.status || '').toUpperCase()) && !['SELECTED', 'CONFIRMED', 'OFFER_SENT', 'OFFER_ACCEPTED', 'CONTRACT_SIGNED'].includes(String(a.applicationStatus || '').toUpperCase()) ? `<button type="button" class="btn btn-outline-dark btn-sm" onclick="EW_OPS.openReviewAuditionModal(${a.id}, 'REAUDITION')">🔁 Re-Audition</button>` : ''}
                  ${a.status !== 'CANCELLED' ? `<button type="button" class="btn btn-outline-dark btn-sm" onclick="EW_OPS.quickCancelAudition(${a.id})">Cancel</button>` : ''}
                  <button type="button" class="btn btn-outline-dark btn-sm" style="color:#fda4af;" onclick="EW_OPS.deleteAudition(${a.id})">🗑</button>
                </div>
              </div>`).join('')}
          </div>` : emptyState('No Auditions Found', 'Schedule an online video call or in-person audition to manage slots and record feedback.', '<button type="button" class="btn btn-primary btn-sm" onclick="EW_OPS.openScheduleAuditionModal()">+ Schedule First Audition</button>')}`;
    } catch (err) {
      EW.toast(err.message, 'error');
      document.getElementById('dash-view').innerHTML = emptyState('Unable to Load Auditions', err.message);
    }
  }

  function filterAuditions(key, val) {
    audState[key] = val;
    renderAuditions();
  }

  async function openScheduleAuditionModal(prefillArtistId = '', prefillProjectId = '', prefillAppId = '', prefillRole = '') {
    if (window.EW_HAS_ACTIVE_PASS && !window.EW_HAS_ACTIVE_PASS()) {
      window.openPassRequiredModal?.('Take a subscription pass before scheduling auditions or sending invites.');
      return;
    }
    try {
      const [data, savedData] = await Promise.all([
        EW.api('/api/dashboard/ops/auditions'),
        EW.api('/api/dashboard/folders?folderId=0').catch(() => ({ artists: [] }))
      ]);
      audState.data = data;
      const allProjects = data.projects || [];
      let acceptedProjects = (data.auditionRequestProjects && data.auditionRequestProjects.length)
        ? [...data.auditionRequestProjects]
        : allProjects.filter(p => p.projectSource === 'FACE_REQUEST' || !!p.sourceFaceRequestId);
      if (prefillProjectId && !acceptedProjects.some(p => String(p.id) === String(prefillProjectId))) {
        const legacyMatch = allProjects.find(p => String(p.id) === String(prefillProjectId));
        if (legacyMatch) acceptedProjects.push(legacyMatch);
      }
      const projects = acceptedProjects;
      const rawSaved = savedData.artists || savedData.savedArtists || [];
      const savedIds = new Set(rawSaved.map(a => String(a.id != null ? a.id : (a.artist ? a.artist.id : ''))).filter(Boolean));
      const allArtists = data.artists || [];
      const seenArtistIds = new Set();
      let artists = allArtists.filter(a => {
        const aid = String(a.id);
        if (!savedIds.has(aid) || seenArtistIds.has(aid)) return false;
        seenArtistIds.add(aid);
        return true;
      });
      // Fallback if folder response returns artist objects directly without matching data.artists
      if (!artists.length && rawSaved.length) {
        artists = rawSaved
          .map(x => (x && x.artist ? x.artist : x))
          .filter(a => a && a.id != null && !seenArtistIds.has(String(a.id)) && seenArtistIds.add(String(a.id)));
      }
      // Keep explicitly prefilled applicant selectable when opened directly from Requests Received
      if (prefillArtistId && !artists.some(a => String(a.id) === String(prefillArtistId))) {
        const prefilled = allArtists.find(a => String(a.id) === String(prefillArtistId));
        if (prefilled) artists = [prefilled, ...artists];
      }
      if (!projects.length) {
        EW.toast('Accept a Production House Face Request first before sending an Audition Request.', 'error');
        return;
      }
      const defaultDate = new Date(Date.now() + 2 * 86400000).toISOString().slice(0, 10);
      const selectedProj = projects.find(p => String(p.id) === String(prefillProjectId)) || projects[0];

      document.getElementById('am-title').textContent = 'Schedule Online / Offline Audition Request';
      document.getElementById('am-body').innerHTML = `
        <form id="ops-audition-form" style="display:grid; grid-template-columns:1fr 1fr; gap:12px;">
          <input type="hidden" name="applicationId" value="${EW.esc(prefillAppId)}">
          <div>
            <label class="form-label">Accepted Casting Project *</label>
            <select id="ops-aud-proj-select" name="projectId" class="form-select" required>
              ${projects.map(p => {
                const tag = p.projectSource === 'FACE_REQUEST' || p.sourceFaceRequestId
                  ? (p.productionHouseName ? ` — ${p.productionHouseName}` : ' (Accepted Face Request)')
                  : ' [Legacy]';
                return `<option value="${p.id}" ${String(selectedProj.id) === String(p.id) ? 'selected' : ''}>${EW.esc(p.projectTitle + tag)}</option>`;
              }).join('')}
            </select>
          </div>
          <div style="grid-column:span 2;">
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:6px;">
              <label class="form-label" style="margin:0;">Artists / Actors (My Saved Artists) * <span id="ops-aud-selected-count" style="color:#34d399;font-weight:800;"></span></label>
              <div style="display:flex;gap:6px;">
                <button type="button" id="ops-aud-select-all" class="btn btn-outline-dark btn-xs">Select All</button>
                <button type="button" id="ops-aud-clear-all" class="btn btn-outline-dark btn-xs">Clear</button>
              </div>
            </div>
            <div id="ops-aud-artist-list" style="display:grid;grid-template-columns:repeat(auto-fill,minmax(210px,1fr));gap:6px;max-height:145px;overflow-y:auto;padding:8px;border:1px solid rgba(255,255,255,0.14);border-radius:10px;background:rgba(15,23,42,0.55);">
              ${artists.length
                ? artists.map((a, idx) => {
                    const checked = prefillArtistId ? String(prefillArtistId) === String(a.id) : idx === 0;
                    return `<label style="display:flex;align-items:center;gap:8px;padding:6px 8px;border-radius:8px;border:1px solid ${checked ? 'rgba(52,211,153,0.45)' : 'rgba(255,255,255,0.08)'};background:${checked ? 'rgba(16,185,129,0.12)' : 'rgba(255,255,255,0.02)'};cursor:pointer;font-size:0.82rem;margin:0;">
                      <input type="checkbox" class="ops-aud-artist-cb" value="${a.id}" ${checked ? 'checked' : ''} style="accent-color:#10b981;width:15px;height:15px;">
                      <span style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis;"><strong>${EW.esc(a.fullName)}</strong> <small style="color:#94a3b8;">(${EW.esc(a.category || 'Artist')})</small></span>
                    </label>`;
                  }).join('')
                : '<div style="font-size:0.82rem;color:#94a3b8;">No saved artists yet — save from Explore Artist</div>'}
            </div>
          </div>
          <div>
            <label class="form-label">Character / Role *</label>
            <div id="ops-aud-role-wrap"></div>
          </div>
          <div>
            <label class="form-label">Audition Mode *</label>
            <select name="auditionMode" class="form-select" required>
              <option value="Online">Online (Video Call / Self-Tape)</option>
              <option value="Offline">Offline (Studio In-Person)</option>
            </select>
          </div>
          <div id="ops-aud-char-brief" style="grid-column:span 2; padding:10px 12px; border-radius:10px; background:rgba(16,185,129,0.08); border:1px solid rgba(16,185,129,0.28); font-size:0.82rem; display:none;"></div>
          <div>
            <label class="form-label">Audition Date *</label>
            <input type="date" name="auditionDate" class="form-control" value="${defaultDate}" required>
          </div>
          <div>
            <label class="form-label">Time Slot *</label>
            <input name="auditionTime" class="form-control" value="11:30 AM" required placeholder="e.g. 03:00 PM">
          </div>
          <div style="grid-column:span 2;">
            <label class="form-label">Studio Address or Video Meeting Link</label>
            <input name="locationOrLink" class="form-control" placeholder="Leave blank to auto-generate Entertainment World meeting room or use studio venue">
          </div>
          <div style="grid-column:span 2;">
            <label class="form-label">Audition Invitation Message</label>
            <textarea name="invitationMessage" class="form-textarea" placeholder="Please prepare Scene 2 monologue and arrive 15 mins early..."></textarea>
          </div>
          <div id="ops-aud-calendar-box" style="grid-column:span 2;"></div>
          <div style="grid-column:span 2; display:flex; justify-content:flex-end; gap:10px; margin-top:6px;">
            <button type="button" class="btn btn-outline-dark btn-sm" onclick="closeArtistModal()">Cancel</button>
            <button type="submit" class="btn btn-primary">Schedule &amp; Send Invitation</button>
          </div>
        </form>`;
      document.getElementById('artist-modal').classList.add('open');

      const audProjSelect = document.getElementById('ops-aud-proj-select');
      const audRoleWrap = document.getElementById('ops-aud-role-wrap');
      const audCharBrief = document.getElementById('ops-aud-char-brief');
      const updateProjectCharactersUi = (keepInitialRole = false) => {
        const proj = projects.find(p => String(p.id) === String(audProjSelect?.value));
        const chars = proj?.characters || [];
        const updateCharBriefBox = (roleVal) => {
          const ch = chars.find(c => String(c.characterName || '') === String(roleVal || '')) || chars[0];
          if (!audCharBrief) return;
          if (!ch) { audCharBrief.style.display = 'none'; return; }
          audCharBrief.style.display = 'block';
          audCharBrief.innerHTML = `<strong>${EW.esc(ch.characterName)}</strong> · ${EW.esc(ch.genderPreference || 'Any')} · Age ${ch.ageMin || 18}-${ch.ageMax || 45}${ch.language ? ' · ' + EW.esc(ch.language) : ''} · Needed: ${ch.artistsRequiredCount || 1}`
            + (ch.requiredSkills ? `<div>Skills/Look: ${EW.esc(ch.requiredSkills)}</div>` : '')
            + (ch.description ? `<div style="margin-top:3px;">${EW.esc(ch.description)}</div>` : '');
        };
        if (chars.length) {
          const preferred = keepInitialRole && prefillRole
            ? (chars.find(c => String(c.characterName || '').toLowerCase() === String(prefillRole).toLowerCase())?.characterName || chars[0].characterName)
            : chars[0].characterName;
          audRoleWrap.innerHTML = `<select id="ops-aud-role-select" name="roleName" class="form-select" required>${chars.map(c => `<option value="${EW.esc(c.characterName)}" ${c.characterName === preferred ? 'selected' : ''}>${EW.esc(c.characterName)} (${EW.esc(c.genderPreference || 'Any')}, ${c.ageMin || 18}-${c.ageMax || 45})</option>`).join('')}</select>`;
          updateCharBriefBox(preferred);
          document.getElementById('ops-aud-role-select')?.addEventListener('change', (e) => updateCharBriefBox(e.target.value));
        } else {
          audRoleWrap.innerHTML = `<input name="roleName" class="form-control" value="${EW.esc(keepInitialRole ? prefillRole : '')}" placeholder="e.g. Lead Actor">`;
          if (audCharBrief) audCharBrief.style.display = 'none';
        }
      };
      updateProjectCharactersUi(true);
      audProjSelect?.addEventListener('change', () => updateProjectCharactersUi(false));

      const audArtistBoxes = Array.from(document.querySelectorAll('#ops-aud-artist-list .ops-aud-artist-cb'));
      const audSelCount = document.getElementById('ops-aud-selected-count');
      const audDateInput = document.querySelector('#ops-audition-form input[name="auditionDate"]');
      const audCalBox = document.getElementById('ops-aud-calendar-box');
      let audCalInstance = null;
      const getCheckedArtistIds = () => audArtistBoxes.filter(cb => cb.checked).map(cb => cb.value);
      const syncArtistSelectionUi = (focusArtistId = null) => {
        const ids = getCheckedArtistIds();
        if (audSelCount) audSelCount.textContent = ids.length ? `(${ids.length} selected)` : '(0 selected)';
        audArtistBoxes.forEach(cb => {
          const lbl = cb.closest('label');
          if (!lbl) return;
          lbl.style.borderColor = cb.checked ? 'rgba(52,211,153,0.45)' : 'rgba(255,255,255,0.08)';
          lbl.style.background = cb.checked ? 'rgba(16,185,129,0.12)' : 'rgba(255,255,255,0.02)';
        });
        const submitBtn = document.querySelector('#ops-audition-form button[type="submit"]');
        if (submitBtn) {
          submitBtn.textContent = ids.length > 1
            ? `Schedule & Send Invitations (${ids.length})`
            : 'Schedule & Send Invitation';
        }
        const calArtistId = focusArtistId || ids[0];
        if (!audCalBox || !window.EWAvailabilityCalendar || !calArtistId) return;
        const selectedArtist = artists.find(a => String(a.id) === String(calArtistId));
        const artistLabel = selectedArtist ? `${selectedArtist.fullName} (${selectedArtist.category || 'Artist'})` : 'Artist';
        const calOpts = {
          singleDate: true,
          title: ids.length > 1 ? `Schedule Calendar — ${artistLabel} (+${ids.length - 1} more selected)` : `Schedule Calendar — ${artistLabel}`,
          subtitle: 'Green = Available (click to select Audition / Meeting Date) · Red = Booked / Blocked',
          startInput: audDateInput,
          fetchMonthAvailability: (startIso, endIso) =>
            EW.api(`/api/dashboard/ops/artists/${calArtistId}/availability?start=${startIso}&end=${endIso}`),
          onBlockedClick: (iso) => EW.toast(`${iso} is booked or blocked on ${artistLabel}'s schedule. Choose a green date.`, 'error')
        };
        if (audCalInstance) audCalInstance.refresh(calOpts);
        else audCalInstance = window.EWAvailabilityCalendar.mount(audCalBox, calOpts);
      };
      syncArtistSelectionUi();
      audArtistBoxes.forEach(cb => cb.addEventListener('change', () => syncArtistSelectionUi(cb.checked ? cb.value : null)));
      document.getElementById('ops-aud-select-all')?.addEventListener('click', () => {
        audArtistBoxes.forEach(cb => { cb.checked = true; });
        syncArtistSelectionUi();
      });
      document.getElementById('ops-aud-clear-all')?.addEventListener('click', () => {
        audArtistBoxes.forEach(cb => { cb.checked = false; });
        syncArtistSelectionUi();
      });

      document.getElementById('ops-audition-form').addEventListener('submit', async (ev) => {
        ev.preventDefault();
        const selectedIds = getCheckedArtistIds();
        if (!selectedIds.length) {
          EW.toast('Please select at least one artist from My Saved Artists.', 'error');
          return;
        }
        const basePayload = Object.fromEntries(new FormData(ev.target).entries());
        const submitBtn = ev.target.querySelector('button[type="submit"]');
        if (submitBtn) submitBtn.disabled = true;
        let sentCount = 0;
        const errors = [];
        try {
          for (const artistId of selectedIds) {
            try {
              const payload = { ...basePayload, artistId };
              if (selectedIds.length > 1) delete payload.applicationId;
              await EW.api('/api/dashboard/ops/auditions', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
              });
              sentCount++;
            } catch (err) {
              const artistObj = artists.find(a => String(a.id) === String(artistId));
              errors.push(`${artistObj ? artistObj.fullName : artistId}: ${err.message}`);
            }
          }
          if (sentCount > 0) {
            closeArtistModal();
            if (errors.length) {
              EW.toast(`Sent ${sentCount}/${selectedIds.length} invitations. Failed: ${errors.join('; ')}`, 'error');
            } else {
              EW.toast(sentCount === 1
                ? 'Audition scheduled & invitation sent to artist!'
                : `Audition scheduled & invitations sent to ${sentCount} artists!`);
            }
            if (window.refreshDashboardOverview) await window.refreshDashboardOverview();
            if (document.querySelector('.side-link[data-sec="auditions"]').classList.contains('active')) {
              renderAuditions();
            } else {
              window.switchSection('auditions');
            }
          } else {
            EW.toast(errors.join('; ') || 'Unable to schedule audition.', 'error');
          }
        } finally {
          if (submitBtn) submitBtn.disabled = false;
        }
      });
    } catch (err) {
      EW.toast(err.message, 'error');
    }
  }

  function openReviewAuditionModal(id, presetAction = '') {
    const a = (audState.data?.auditions || reqState.data?.auditions || []).find(x => x.id === id);
    if (!a) return;
    const reqInfo = classifyAuditionRequest(a);
    const todayIso = new Date().toISOString().slice(0, 10);
    const nextSlotDefault = new Date(Date.now() + 2 * 86400000).toISOString().slice(0, 10);
    const defaultDateVal = (presetAction === 'REAUDITION' && (!a.auditionDate || String(a.auditionDate) <= todayIso))
      ? nextSlotDefault
      : (a.rescheduleRequestedDate || a.auditionDate || nextSlotDefault);
    const defaultTimeVal = a.rescheduleRequestedTime || a.auditionTime || '11:00 AM';

    const doneAppStatuses = ['AUDITION_COMPLETED', 'SELECTED', 'OFFER_SENT', 'OFFER_ACCEPTED', 'CONTRACT_SIGNED', 'CONFIRMED', 'REJECTED'];
    const slotDoneInitially = !['RESCHEDULED', 'REAUDITION'].includes(String(presetAction || '').toUpperCase())
      && (['COMPLETED', 'CANCELLED'].includes(String(presetAction || a.status || '').toUpperCase())
        || (!presetAction && doneAppStatuses.includes(String(a.applicationStatus || '').toUpperCase())));

    document.getElementById('am-title').textContent = `Review / Reschedule — ${a.artistName}`;
    document.getElementById('am-body').innerHTML = `
      <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:8px; padding:10px 12px; border-radius:10px; background:rgba(255,255,255,0.04); border:1px solid var(--border-light); margin-bottom:12px;">
        <div style="font-size:0.82rem; color:var(--text-muted);">
          Actor Status: <span class="badge ${reqInfo.badgeCls}">${reqInfo.label}</span>
        </div>
        ${a.applicationStatus ? `<div style="font-size:0.82rem; color:var(--text-muted);">Candidate Stage: <span class="badge ${opBadge(a.applicationStatus)}">${EW.esc(a.applicationStatus)}</span></div>` : ''}
      </div>
      ${(a.rescheduleRequestedDate || a.rescheduleReason) ? `
        <div style="padding:10px 12px; border-radius:10px; background:rgba(251,191,36,0.12); border:1px solid rgba(251,191,36,0.34); color:#fde68a; font-size:0.84rem; margin-bottom:12px;">
          <strong>Actor Reschedule Request:</strong> ${EW.esc(a.rescheduleRequestedDate || 'Flexible Date')} ${EW.esc(a.rescheduleRequestedTime || '')}
          ${a.rescheduleReason ? `<div style="margin-top:3px;">Reason: "${EW.esc(a.rescheduleReason)}"</div>` : ''}
        </div>` : ''}
      <form id="ops-aud-edit-form" style="display:grid; grid-template-columns:1fr 1fr; gap:12px;">
        <div>
          <label class="form-label">Casting Company Action (Slot)</label>
          <select name="status" class="form-select">
            <option value="" ${!presetAction ? 'selected' : ''}>-- Keep Current (${EW.esc(a.status || 'SCHEDULED')}) --</option>
            <option value="COMPLETED" ${presetAction === 'COMPLETED' ? 'selected' : ''}>Audition Completed</option>
            <option value="RESCHEDULED" ${presetAction === 'RESCHEDULED' ? 'selected' : ''}>Reschedule This Slot (New Date/Time)</option>
            <option value="REAUDITION" ${presetAction === 'REAUDITION' ? 'selected' : ''}>🔁 Re-Audition / 2nd Chance (New Invite)</option>
            <option value="CANCELLED" ${presetAction === 'CANCELLED' ? 'selected' : ''}>Cancel Audition</option>
          </select>
        </div>
        <div>
          <label class="form-label">Audition Mode</label>
          <select name="auditionMode" class="form-select">
            ${['Online', 'Offline'].map(m => `<option ${a.auditionMode === m ? 'selected' : ''}>${m}</option>`).join('')}
          </select>
        </div>
        <div>
          <label class="form-label">Date</label>
          <input type="date" name="auditionDate" class="form-control" value="${EW.esc(defaultDateVal)}">
        </div>
        <div>
          <label class="form-label">Time</label>
          <input name="auditionTime" class="form-control" value="${EW.esc(defaultTimeVal)}">
        </div>
        <div id="ops-aud-link-wrap" style="grid-column:span 2;${slotDoneInitially ? ' display:none;' : ''}">
          <label class="form-label">Venue / Meeting Link</label>
          <input name="locationOrLink" class="form-control" value="${EW.esc(a.locationOrLink || '')}">
        </div>
        <div>
          <label class="form-label">Panel Rating (1 to 5)</label>
          <select name="rating" class="form-select">
            <option value="">-- Unrated --</option>
            ${[5, 4, 3, 2, 1].map(r => `<option value="${r}" ${a.rating === r ? 'selected' : ''}>${r} Star${r > 1 ? 's' : ''}</option>`).join('')}
          </select>
        </div>
        <div>
          <label class="form-label">Audition Video URL</label>
          <input name="auditionVideoUrl" class="form-control" value="${EW.esc(a.auditionVideoUrl || '')}">
        </div>
        <div>
          <label class="form-label">Casting Decision (Notify Candidate)</label>
          <select name="candidateDecision" class="form-select">
            <option value="">-- Keep Current (${EW.esc(a.applicationStatus || 'Pending')}) --</option>
            <option value="SHORTLISTED" ${a.applicationStatus === 'SHORTLISTED' && !a.backupCandidate ? 'selected' : ''}>★ Shortlist Candidate</option>
            <option value="REJECTED" ${a.applicationStatus === 'REJECTED' ? 'selected' : ''}>✕ Decline / Reject Candidate</option>
          </select>
        </div>
        <div>
          <label class="form-label">Assigned Character / Role</label>
          <input name="assignedRole" class="form-control" value="${EW.esc(a.assignedRole || a.roleName || '')}">
        </div>
        <div style="grid-column:span 2;">
          <label class="form-label">Casting Director Feedback</label>
          <textarea name="feedback" class="form-textarea">${EW.esc(a.feedback || '')}</textarea>
        </div>
        <div style="grid-column:span 2;">
          <label style="display:flex; align-items:center; gap:8px; font-weight:700; font-size:0.84rem;">
            <input type="checkbox" name="shareEvaluationWithActor" ${a.shareEvaluationWithActor !== false ? 'checked' : ''}> Share rating &amp; evaluation feedback with Actor in their portal
          </label>
        </div>
        <div style="grid-column:span 2; display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px;">
          <span style="font-size:0.78rem; color:var(--text-muted);">Re-Audition sends a fresh 2nd-chance invite; Selecting sends a final selection notice.</span>
          <div style="display:flex; gap:8px; flex-wrap:wrap;">
            <button type="button" id="ops-aud-reaudition-btn" class="btn btn-outline-dark btn-sm">🔁 Re-Audition (2nd Chance)</button>
            <button type="submit" class="btn btn-primary btn-sm">Save Changes</button>
          </div>
        </div>
      </form>`;
    document.getElementById('artist-modal').classList.add('open');

    const slotSelect = document.querySelector('#ops-aud-edit-form select[name="status"]');
    const linkWrap = document.getElementById('ops-aud-link-wrap');
    function syncAuditionLinkVisibility() {
      if (!linkWrap || !slotSelect) return;
      const val = String(slotSelect.value || '').toUpperCase();
      const effective = val || String(a.status || 'SCHEDULED').toUpperCase();
      const appDone = !val && doneAppStatuses.includes(String(a.applicationStatus || '').toUpperCase());
      const hideLink = !['RESCHEDULED', 'REAUDITION'].includes(val)
        && (['COMPLETED', 'CANCELLED'].includes(effective) || appDone);
      linkWrap.style.display = hideLink ? 'none' : '';
    }
    if (slotSelect) {
      slotSelect.addEventListener('change', syncAuditionLinkVisibility);
    }

    async function saveAuditionModalForm(mode = 'save') {
      const formEl = document.getElementById('ops-aud-edit-form');
      const fd = new FormData(formEl);
      const payload = Object.fromEntries(fd.entries());
      payload.shareEvaluationWithActor = fd.has('shareEvaluationWithActor');
      if (!payload.status) delete payload.status;
      if (linkWrap && linkWrap.style.display === 'none' && mode !== 'reaudition' && payload.status !== 'REAUDITION') {
        delete payload.locationOrLink;
      }

      if (mode === 'reaudition' || payload.status === 'REAUDITION') {
        const roleLabel = payload.assignedRole || a.assignedRole || a.roleName || 'Role';
        if (String(a.status || '').toUpperCase() !== 'COMPLETED' && String(a.status || '').toUpperCase() !== 'CANCELLED') {
          await EW.api(`/api/dashboard/ops/auditions/${id}`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              status: 'COMPLETED',
              rating: payload.rating || null,
              feedback: payload.feedback || null,
              shareEvaluationWithActor: payload.shareEvaluationWithActor
            })
          });
        }
        await EW.api('/api/dashboard/ops/auditions', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            projectId: a.projectId,
            artistId: a.artistId,
            applicationId: a.applicationId || '',
            roleName: roleLabel,
            auditionMode: payload.auditionMode || a.auditionMode || 'Online',
            auditionDate: payload.auditionDate || nextSlotDefault,
            auditionTime: payload.auditionTime || '11:00 AM',
            locationOrLink: (linkWrap && linkWrap.style.display === 'none') ? '' : (payload.locationOrLink || ''),
            invitationMessage: `Re-audition / Second Chance round scheduled for '${a.projectTitle || 'Project'}' (${roleLabel}) on ${payload.auditionDate || nextSlotDefault} at ${payload.auditionTime || '11:00 AM'}.${payload.feedback ? ' Note: ' + payload.feedback : ''}`,
            shareEvaluationWithActor: payload.shareEvaluationWithActor
          })
        });
        closeArtistModal();
        EW.toast('Re-audition (2nd Chance) scheduled & notification sent to actor!');
        if (window.refreshDashboardOverview) await window.refreshDashboardOverview();
        if (document.querySelector('.side-link[data-sec="audition-requests"]')?.classList.contains('active')) {
          renderAuditionRequestsTracker();
        } else {
          renderAuditions();
        }
        return;
      }

      if (mode === 'offer' || mode === 'select_notify') {
        payload.status = 'COMPLETED';
        payload.candidateDecision = 'SELECTED';
      }
      const updatedAud = await EW.api(`/api/dashboard/ops/auditions/${id}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      });
      closeArtistModal();
      if (mode === 'offer') {
        EW.toast('Candidate selected & notified! Configure Role Offer below.');
      } else if (mode === 'select_notify' || payload.candidateDecision === 'SELECTED') {
        EW.toast('Candidate selected & notification sent to actor!');
      } else if (payload.status === 'RESCHEDULED') {
        EW.toast('New audition slot sent & actor notified!');
      } else {
        EW.toast('Audition details & candidate decision saved!');
      }
      if (window.refreshDashboardOverview) await window.refreshDashboardOverview();
      if (mode === 'offer' && updatedAud && updatedAud.applicationId) {
        openSendOfferModal({
          applicationId: updatedAud.applicationId,
          artistName: updatedAud.artistName,
          projectTitle: updatedAud.projectTitle,
          assignedRole: updatedAud.assignedRole || updatedAud.roleName
        });
      } else if (document.querySelector('.side-link[data-sec="audition-requests"]')?.classList.contains('active')) {
        renderAuditionRequestsTracker();
      } else {
        renderAuditions();
      }
    }

    document.getElementById('ops-aud-edit-form').addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        await saveAuditionModalForm('save');
      } catch (err) { EW.toast(err.message, 'error'); }
    });
    document.getElementById('ops-aud-reaudition-btn').addEventListener('click', async () => {
      try {
        await saveAuditionModalForm('reaudition');
      } catch (err) { EW.toast(err.message, 'error'); }
    });
    document.getElementById('ops-aud-select-notify-btn').addEventListener('click', async () => {
      try {
        await saveAuditionModalForm('select_notify');
      } catch (err) { EW.toast(err.message, 'error'); }
    });
    document.getElementById('ops-aud-save-offer-btn').addEventListener('click', async () => {
      try {
        await saveAuditionModalForm('offer');
      } catch (err) { EW.toast(err.message, 'error'); }
    });
  }

  async function quickAuditionDecision(id, decision) {
    try {
      await EW.api(`/api/dashboard/ops/auditions/${id}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status: 'COMPLETED', candidateDecision: decision })
      });
      EW.toast(decision === 'SELECTED' ? 'Audition completed & Candidate Selected! You can now send a Role Offer.' : `Candidate marked ${decision}!`);
      if (window.refreshDashboardOverview) await window.refreshDashboardOverview();
      renderAuditions();
    } catch (err) { EW.toast(err.message, 'error'); }
  }

  async function quickCancelAudition(id) {
    try {
      await EW.api(`/api/dashboard/ops/auditions/${id}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status: 'CANCELLED' })
      });
      EW.toast('Audition marked Cancelled');
      if (window.refreshDashboardOverview) await window.refreshDashboardOverview();
      renderAuditions();
    } catch (err) { EW.toast(err.message, 'error'); }
  }

  async function deleteAudition(id) {
    if (!confirm('Remove this audition schedule permanently?')) return;
    try {
      await EW.api(`/api/dashboard/ops/auditions/${id}`, { method: 'DELETE' });
      EW.toast('Audition deleted');
      if (window.refreshDashboardOverview) await window.refreshDashboardOverview();
      renderAuditions();
    } catch (err) { EW.toast(err.message, 'error'); }
  }

  // ==================== 5B. AUDITION REQUESTS & ACCEPTANCE TRACKER ====================
  function classifyAuditionRequest(a) {
    const st = String(a.status || 'SCHEDULED').toUpperCase();
    const appSt = String(a.applicationStatus || '').toUpperCase();
    const isLocked = ['SELECTED', 'OFFER_SENT', 'OFFER_ACCEPTED', 'CONTRACT_SIGNED', 'CONFIRMED'].includes(appSt);
    if (st === 'DECLINED' || st === 'CANCELLED') {
      return {
        bucket: 'DECLINED',
        label: st === 'DECLINED' ? '✕ Declined by Actor' : '✕ Cancelled',
        badgeCls: 'badge-rejected',
        canMarkComplete: false,
        canShortlist: false,
        isShortlisted: false,
        isLocked
      };
    }
    if (st === 'RESCHEDULE_REQUESTED') {
      return {
        bucket: 'RESCHEDULE',
        label: '🔄 Reschedule Requested',
        badgeCls: 'badge-pending',
        canMarkComplete: true,
        canShortlist: !isLocked && appSt !== 'SHORTLISTED',
        isShortlisted: appSt === 'SHORTLISTED',
        isLocked
      };
    }
    if (st === 'COMPLETED') {
      return {
        bucket: 'COMPLETED',
        label: '🎬 Audition Completed',
        badgeCls: 'badge-approved',
        canMarkComplete: false,
        canShortlist: !isLocked && appSt !== 'SHORTLISTED',
        isShortlisted: appSt === 'SHORTLISTED',
        isLocked
      };
    }
    if (st === 'ACCEPTED' || st === 'CONFIRMED') {
      return {
        bucket: 'ACCEPTED',
        label: '✓ Accepted by Actor',
        badgeCls: 'badge-approved',
        canMarkComplete: true,
        canShortlist: !isLocked && appSt !== 'SHORTLISTED',
        isShortlisted: appSt === 'SHORTLISTED',
        isLocked
      };
    }
    return {
      bucket: 'PENDING',
      label: st === 'RESCHEDULED' ? '⏳ Rescheduled · Awaiting Accept' : '⏳ Pending Actor Response',
      badgeCls: 'badge-pending',
      canMarkComplete: true,
      canShortlist: !isLocked && appSt !== 'SHORTLISTED',
      isShortlisted: appSt === 'SHORTLISTED',
      isLocked
    };
  }

  async function renderAuditionRequestsTracker() {
    showLoading('Loading audition requests & actor acceptance status...');
    try {
      const qs = new URLSearchParams();
      if (reqState.projectId) qs.set('projectId', reqState.projectId);
      qs.set('status', 'ALL');
      qs.set('mode', 'ALL');
      qs.set('professionalType', reqState.professionalType || 'ALL');

      const data = await EW.api(`/api/dashboard/ops/auditions?${qs}`);
      reqState.data = data;
      audState.data = data;
      const allReqs = [...(data.auditions || [])].sort((x, y) => {
        const tx = Date.parse(x.createdAt || x.updatedAt || '') || 0;
        const ty = Date.parse(y.createdAt || y.updatedAt || '') || 0;
        if (ty !== tx) return ty - tx;
        return Number(y.id || 0) - Number(x.id || 0);
      });

      const enriched = allReqs.map(a => ({ ...a, _req: classifyAuditionRequest(a) }));
      const countBy = (fn) => enriched.filter(fn).length;
      const totalSent = enriched.length;
      const pendingCount = countBy(x => x._req.bucket === 'PENDING');
      const acceptedCount = countBy(x => x._req.bucket === 'ACCEPTED');
      const rescheduleCount = countBy(x => x._req.bucket === 'RESCHEDULE');
      const declinedCount = countBy(x => x._req.bucket === 'DECLINED');
      const completedCount = countBy(x => x._req.bucket === 'COMPLETED');
      const shortlistedCount = countBy(x => x._req.isShortlisted);

      const badgeEl = document.getElementById('side-badge-aud-reqs');
      if (badgeEl) badgeEl.textContent = String(totalSent);

      const filtered = enriched.filter(x => {
        if (reqState.tab === 'ALL') return true;
        if (reqState.tab === 'SHORTLISTED') return x._req.isShortlisted;
        return x._req.bucket === reqState.tab;
      });

      const tabBtn = (key, label, count) => `
        <button type="button" onclick="EW_OPS.setReqFilter('tab', '${key}')" aria-pressed="${reqState.tab === key ? 'true' : 'false'}">${label} (${count})</button>`;

      document.getElementById('dash-view').innerHTML = `
        <div class="dash-page-head">
          <div>
            <h2>Requests Sent (Audition Requests &amp; Tracker)</h2>
            <p class="dash-sub">Track every request sent to artists from accepted projects, monitor acceptance/decline, mark completed auditions, shortlist, and send to Production.</p>
          </div>
          <div style="display:flex; gap:8px; flex-wrap:wrap; align-items:center;">
            <button type="button" class="btn btn-outline-dark btn-sm" onclick="switchSection('selection')">★ Open Shortlist →</button>
            <button type="button" class="btn btn-primary btn-sm" onclick="EW_OPS.openScheduleAuditionModal()">+ Send Request to Artist</button>
          </div>
        </div>

        <div class="kpi-grid" style="grid-template-columns:repeat(5, minmax(0,1fr)); gap:8px; margin-bottom:12px;">
          <div class="kpi-card" style="padding:8px 12px; border-radius:10px;"><div class="kpi-label" style="font-size:0.64rem; margin-bottom:2px;">Requests Sent</div><div class="kpi-val mono" style="font-size:1.15rem;">${totalSent}</div><div class="kpi-sub" style="font-size:0.66rem; margin-top:2px;">All invites</div></div>
          <div class="kpi-card" style="padding:8px 12px; border-radius:10px;"><div class="kpi-label" style="font-size:0.64rem; margin-bottom:2px;">Pending</div><div class="kpi-val mono" style="font-size:1.15rem; color:#fbbf24;">${pendingCount}</div><div class="kpi-sub" style="font-size:0.66rem; margin-top:2px;">Awaiting accept</div></div>
          <div class="kpi-card" style="padding:8px 12px; border-radius:10px;"><div class="kpi-label" style="font-size:0.64rem; margin-bottom:2px;">Accepted</div><div class="kpi-val mono" style="font-size:1.15rem;">${acceptedCount}</div><div class="kpi-sub" style="font-size:0.66rem; margin-top:2px;">Confirmed</div></div>
          <div class="kpi-card" style="padding:8px 12px; border-radius:10px;"><div class="kpi-label" style="font-size:0.64rem; margin-bottom:2px;">Completed</div><div class="kpi-val mono" style="font-size:1.15rem;">${completedCount}</div><div class="kpi-sub" style="font-size:0.66rem; margin-top:2px;">Ready to shortlist</div></div>
          <div class="kpi-card" style="padding:8px 12px; border-radius:10px;"><div class="kpi-label" style="font-size:0.64rem; margin-bottom:2px;">Shortlisted / Decl.</div><div class="kpi-val mono" style="font-size:1.15rem;">${shortlistedCount} / ${declinedCount + rescheduleCount}</div><div class="kpi-sub" style="font-size:0.66rem; margin-top:2px;">Shortlist / decl.</div></div>
        </div>

        <div style="display:flex; justify-content:flex-end; margin-bottom:10px;">
          <button type="button" class="btn btn-outline-dark btn-sm"
            onclick="const p=document.getElementById('req-sent-filter-panel');const open=p.style.display==='none';p.style.display=open?'flex':'none';this.textContent=open?'Hide Filter ▲':'Filter ▼';">Filter ▼</button>
        </div>
        <div id="req-sent-filter-panel" class="card" style="display:none; padding:14px 18px; margin-bottom:18px; justify-content:space-between; align-items:center; gap:12px; flex-wrap:wrap;">
          <div class="tabs">
            ${tabBtn('ALL', 'All', totalSent)}
            ${tabBtn('PENDING', 'Pending', pendingCount)}
            ${tabBtn('ACCEPTED', 'Accepted', acceptedCount)}
            ${tabBtn('RESCHEDULE', 'Reschedule', rescheduleCount)}
            ${tabBtn('DECLINED', 'Declined', declinedCount)}
            ${tabBtn('COMPLETED', 'Completed', completedCount)}
            ${tabBtn('SHORTLISTED', 'Shortlisted', shortlistedCount)}
          </div>
          <div style="display:flex; gap:10px; flex-wrap:wrap; align-items:center;">
            <select class="form-select" style="width:210px;" onchange="EW_OPS.setReqFilter('projectId', this.value)">
              <option value="">All Casting Projects</option>
              ${(data.projects || []).map(p => `<option value="${p.id}" ${String(reqState.projectId) === String(p.id) ? 'selected' : ''}>${EW.esc(p.projectTitle)}</option>`).join('')}
            </select>
            <select class="form-select" style="width:185px;" onchange="EW_OPS.setReqFilter('professionalType', this.value)">
              <option value="ALL" ${reqState.professionalType === 'ALL' ? 'selected' : ''}>All (Actor &amp; Influencer)</option>
              <option value="ACTOR" ${reqState.professionalType === 'ACTOR' ? 'selected' : ''}>Actors Only</option>
              <option value="INFLUENCER" ${reqState.professionalType === 'INFLUENCER' ? 'selected' : ''}>Influencers Only</option>
            </select>
          </div>
        </div>

        ${filtered.length ? `
          <div style="display:grid; gap:14px;">
            ${filtered.map(a => {
              const r = a._req;
              const appSt = String(a.applicationStatus || '').toUpperCase();
              const roleArgs = JSON.stringify({
                applicationId: a.applicationId,
                projectId: a.projectId,
                artistId: a.artistId,
                artistName: a.artistName,
                projectTitle: a.projectTitle,
                assignedRole: a.assignedRole || a.roleName,
                status: a.applicationStatus
              }).replace(/"/g, '&quot;');
              return `
                <div class="card" style="padding:18px 20px; display:flex; flex-direction:column; gap:14px;">
                  <div style="display:flex; justify-content:space-between; align-items:flex-start; gap:16px; flex-wrap:wrap;">
                    <div style="display:flex; gap:14px; align-items:flex-start; flex:1 1 360px; min-width:0;">
                      <img src="${EW.safeImg(a.artistAvatar, a.artistName)}" alt="${EW.esc(a.artistName)}" style="width:60px; height:60px; border-radius:14px; object-fit:cover; object-position:center top; flex-shrink:0;">
                      <div style="flex:1; min-width:0;">
                        <div style="display:flex; gap:7px; align-items:center; flex-wrap:wrap; margin-bottom:5px;">
                          <strong style="font-size:1.02rem; color:var(--head); cursor:pointer;" onclick="viewArtistPortfolio(${a.artistId})">${EW.esc(a.artistName)}</strong>
                          <span class="badge ${r.badgeCls}">${r.label}</span>
                          <span class="badge badge-neutral">${a.professionalType === 'INFLUENCER' ? 'Influencer' : 'Actor'} · ${EW.esc(a.artistCategory || 'Talent')}</span>
                          ${r.isShortlisted ? '<span class="badge badge-approved">★ Sent to Shortlisted</span>' : ''}
                          ${r.isLocked ? `<span class="badge badge-approved">🔒 Cast: ${EW.esc(appSt)}</span>` : ''}
                        </div>
                        <div style="font-size:0.84rem; color:var(--text-muted); line-height:1.45;">
                          Project: <strong style="color:var(--ink);">${EW.esc(a.projectTitle)}</strong> · Target Role: <strong>${EW.esc(a.assignedRole || a.roleName || 'Candidate')}</strong>
                        </div>
                        <div style="font-size:0.82rem; color:var(--text-body); margin-top:4px; line-height:1.45;">
                          📅 <strong>${EW.esc(a.auditionDate)}</strong> at <strong>${EW.esc(a.auditionTime)}</strong> (${EW.esc(a.auditionMode)}) · 📍 <span style="word-break:break-all;">${EW.esc(a.locationOrLink || '—')}</span>
                        </div>
                        ${a.rescheduleRequestedDate || a.rescheduleReason ? `<div style="font-size:0.78rem; color:#fde68a; background:rgba(251,191,36,0.12); border:1px solid rgba(251,191,36,0.3); padding:4px 8px; border-radius:8px; margin-top:6px; display:inline-block;">🔄 Actor Requested: <strong>${EW.esc(a.rescheduleRequestedDate || 'Flexible')} ${EW.esc(a.rescheduleRequestedTime || '')}</strong> ${a.rescheduleReason ? '— ' + EW.esc(a.rescheduleReason) : ''}</div>` : ''}
                      </div>
                    </div>
                    <div style="text-align:right; flex-shrink:0; min-width:130px;">
                      <div style="margin-bottom:4px;">${stars(a.rating)}</div>
                      <div style="font-size:0.78rem; color:var(--text-muted);">${a.invitationSent ? '✓ Request sent' : 'Scheduled'}</div>
                      ${a.createdAt ? `<div style="font-size:0.72rem; color:#94a3b8; margin-top:2px;">Sent: ${EW.esc(String(a.createdAt).replace('T', ' ').slice(0, 16))}</div>` : ''}
                    </div>
                  </div>
                  <div style="display:flex; gap:8px; flex-wrap:wrap; justify-content:flex-end; padding-top:12px; border-top:1px solid var(--border-light);">
                    ${a.auditionVideoUrl ? `<button type="button" class="btn btn-outline-dark btn-sm" onclick="playVideoModal('${EW.esc(a.auditionVideoUrl)}', '${EW.esc(a.artistName)} — Audition')">▶ Video</button>` : ''}
                    ${r.canMarkComplete ? `<button type="button" class="btn btn-outline-dark btn-sm" onclick="EW_OPS.markAuditionCompleted(${a.id})">✓ Mark Completed</button>` : ''}
                    ${r.canShortlist ? `<button type="button" class="btn btn-primary btn-sm" onclick="EW_OPS.shortlistAndSendToSelection(${a.id}, ${r.bucket === 'COMPLETED'})">${r.bucket === 'COMPLETED' ? '★ Shortlist &amp; Send to Shortlisted →' : '✓ Complete &amp; Shortlist →'}</button>` : ''}
                    ${r.isShortlisted ? `<button type="button" class="btn btn-primary btn-sm" onclick="EW_OPS.openSendToProductionModal(${a.artistId}, '${EW.esc(String(a.artistName || 'Artist').replace(/'/g, ''))}', '${EW.esc(String(a.projectTitle || '').replace(/'/g, ''))}', '${EW.esc(String(a.roleName || '').replace(/'/g, ''))}')">📤 Send to Production</button>` : ''}
                    ${r.isShortlisted ? `<button type="button" class="btn btn-outline-dark btn-sm" onclick="switchSection('selection')">View in Shortlist →</button>` : ''}
                    <button type="button" class="btn btn-dark btn-sm" onclick="EW_OPS.openReviewAuditionModal(${a.id})">Review / Reschedule</button>
                    ${['COMPLETED', 'DECLINED', 'RESCHEDULE_REQUESTED'].includes(String(a.status || '').toUpperCase()) && !r.isLocked ? `<button type="button" class="btn btn-outline-dark btn-sm" onclick="EW_OPS.openReviewAuditionModal(${a.id}, 'REAUDITION')">🔁 Re-Audition</button>` : ''}
                    <button type="button" class="btn btn-outline-dark btn-sm" onclick="EW_OPS.openMessageModal(${a.artistId}, ${a.projectId}, 'AUDITION_UPDATE')">✉ Message</button>
                  </div>
                </div>`;
            }).join('')}
          </div>` : emptyState('No Audition Requests in This Filter', 'Send an audition invite from Talent Applications, Hire Artists, or Schedule Audition to track actor acceptance here.', '<button type="button" class="btn btn-primary btn-sm" onclick="EW_OPS.openScheduleAuditionModal()">+ Send Audition Request</button>')}
      `;
    } catch (err) {
      EW.toast(err.message, 'error');
      document.getElementById('dash-view').innerHTML = emptyState('Unable to Load Audition Requests', err.message);
    }
  }

  function setReqFilter(key, val) {
    reqState[key] = val;
    renderAuditionRequestsTracker();
  }

  async function markAuditionCompleted(audId) {
    try {
      await EW.api(`/api/dashboard/ops/auditions/${audId}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status: 'COMPLETED', candidateDecision: 'AUDITION_COMPLETED' })
      });
      EW.toast('Audition marked Completed! Click "Shortlist & Send to Shortlisted" when ready.');
      if (window.refreshDashboardOverview) await window.refreshDashboardOverview();
      renderAuditionRequestsTracker();
    } catch (err) { EW.toast(err.message, 'error'); }
  }

  async function shortlistAndSendToSelection(audId, alreadyCompleted = false) {
    try {
      await EW.api(`/api/dashboard/ops/auditions/${audId}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status: 'COMPLETED', candidateDecision: 'SHORTLISTED' })
      });
      EW.toast(alreadyCompleted ? 'Actor shortlisted & sent to Shortlisted Artists!' : 'Audition completed, actor shortlisted & sent to Shortlisted Artists!');
      if (window.refreshDashboardOverview) await window.refreshDashboardOverview();
      switchSection('selection');
    } catch (err) { EW.toast(err.message, 'error'); }
  }

  async function openAssignRoleFromShortlist(item) {
    if (!item || !item.projectId) {
      EW.toast('Project details missing for role assignment.', 'error');
      return;
    }
    try {
      const board = await EW.api(`/api/dashboard/projects/${item.projectId}/cast-board`);
      const roles = board.roles || [];
      const curUpper = String(item.status || '').toUpperCase();
      const isLocked = ['SELECTED', 'OFFER_SENT', 'OFFER_ACCEPTED', 'CONTRACT_SIGNED', 'CONFIRMED'].includes(curUpper);

      document.getElementById('am-title').textContent = `Assign Character Role — ${item.artistName || 'Actor'}`;
      document.getElementById('am-body').innerHTML = `
        <form id="ops-assign-role-form" style="display:flex; flex-direction:column; gap:12px;">
          <div style="font-size:0.84rem; color:var(--text-muted);">
            Project: <strong style="color:var(--ink);">${EW.esc(item.projectTitle || '')}</strong> · Current Status: <span class="badge ${opBadge(item.status)}">${EW.esc(item.status || 'SHORTLISTED')}</span>
          </div>
          ${roles.length ? `
            <div>
              <label class="form-label">Select Character Role (Cast Board) *</label>
              <select name="actingRequirementId" class="form-select" required>
                ${roles.map(r => `<option value="${r.id}" ${String(item.assignedRole || '').toLowerCase() === String(r.characterName || '').toLowerCase() ? 'selected' : ''}>${EW.esc(r.characterName)}${r.actorType ? ' (' + EW.esc(r.actorType) + ')' : ''}</option>`).join('')}
              </select>
            </div>
            <div>
              <label class="form-label">Role Slot Stage</label>
              <select name="slotStatus" class="form-select">
                ${isLocked
                  ? `<option value="SELECTED" selected>Cast / Locked (Keep Locked)</option>`
                  : `<option value="SHORTLISTED">Shortlisted for Role</option>
                     <option value="INVITED">In Audition</option>
                     <option value="SELECTED">Lock Cast (Final Selected)</option>`}
              </select>
            </div>
          ` : `
            <div>
              <label class="form-label">Character / Role Name *</label>
              <input name="assignedRole" class="form-control" required value="${EW.esc(item.assignedRole || '')}" placeholder="e.g. Lead Hero, Villain, Comic Sidekick">
            </div>
            <p style="margin:0; font-size:0.78rem; color:var(--text-muted);">No character role cards exist on Cast Board for this project yet — saving updates their assigned role name, or open Cast Board to define role slots.</p>
          `}
          <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:8px; margin-top:4px;">
            <button type="button" class="btn btn-outline-dark btn-sm" onclick="closeArtistModal(); switchSection('cast-board', ${item.projectId})">Open Cast Board →</button>
            <div style="display:flex; gap:8px;">
              <button type="button" class="btn btn-outline-dark btn-sm" onclick="closeArtistModal()">Cancel</button>
              <button type="submit" class="btn btn-primary btn-sm">Save Role Assignment</button>
            </div>
          </div>
        </form>`;
      document.getElementById('artist-modal').classList.add('open');

      document.getElementById('ops-assign-role-form').addEventListener('submit', async (ev) => {
        ev.preventDefault();
        const fd = new FormData(ev.target);
        try {
          if (roles.length) {
            await EW.api(`/api/dashboard/projects/${item.projectId}/cast-board/assign`, {
              method: 'POST',
              headers: { 'Content-Type': 'application/json' },
              body: JSON.stringify({
                applicationId: item.applicationId || null,
                artistId: item.artistId || null,
                actingRequirementId: Number(fd.get('actingRequirementId')),
                slotStatus: fd.get('slotStatus') || 'SHORTLISTED'
              })
            });
          } else {
            await EW.api(`/api/dashboard/applications/${item.applicationId}/review`, {
              method: 'POST',
              headers: { 'Content-Type': 'application/json' },
              body: JSON.stringify({
                assignedRole: fd.get('assignedRole')
              })
            });
          }
          closeArtistModal();
          EW.toast('Character role assigned!');
          if (window.refreshDashboardOverview) await window.refreshDashboardOverview();
          if (document.querySelector('.side-link[data-sec="audition-requests"]')?.classList.contains('active')) {
            renderAuditionRequestsTracker();
          } else {
            renderSelectionPipeline();
          }
        } catch (err) { EW.toast(err.message, 'error'); }
      });
    } catch (err) { EW.toast(err.message, 'error'); }
  }

  // ==================== 6. SHORTLISTING, COMPARE & SELECTION ====================
  async function renderSelectionPipeline() {
    showLoading('Loading shortlist & final cast selection...');
    try {
      const qs = new URLSearchParams();
      if (selState.projectId) qs.set('projectId', selState.projectId);
      qs.set('professionalType', selState.professionalType || 'ALL');
      const cQs = new URLSearchParams();
      if (selState.compareIds.length) cQs.set('artistIds', selState.compareIds.join(','));
      cQs.set('professionalType', selState.professionalType || 'ALL');
      const compareQs = `?${cQs.toString()}`;

      const [summary, compareData] = await Promise.all([
        EW.api(`/api/dashboard/ops/selection/summary?${qs}`),
        EW.api(`/api/dashboard/ops/compare${compareQs}`)
      ]);

      const compared = compareData.compared || [];
      if (!selState.compareIds.length && compared.length) {
        selState.compareIds = compared.map(c => c.id);
      }

      const renderCandidateRow = (it, actionMode) => `
        <div class="card" style="padding:14px 16px; margin-bottom:10px; display:flex; justify-content:space-between; align-items:center; gap:12px; flex-wrap:wrap;">
          <div style="display:flex; gap:12px; align-items:center;">
            <img src="${EW.esc(it.artistAvatar)}" style="width:50px; height:50px; border-radius:12px; object-fit:cover;">
            <div>
              <div style="display:flex; gap:6px; align-items:center; flex-wrap:wrap;">
                <strong style="cursor:pointer; color:var(--crimson-dark);" onclick="viewArtistPortfolio(${it.artistId})">${EW.esc(it.artistName)}</strong>
                <span class="badge badge-neutral" style="font-size:0.65rem; background:${it.professionalType === 'INFLUENCER' ? '#EDE9FE' : '#F1F5F9'}; color:${it.professionalType === 'INFLUENCER' ? '#6D28D9' : '#334155'};">${it.professionalType === 'INFLUENCER' ? 'Influencer' : 'Actor'}</span>
                ${it.profileVerified ? '<span class="badge badge-approved" style="font-size:0.65rem;">✓ Verified</span>' : ''}
                ${it.backupCandidate ? '<span class="badge badge-pending" style="font-size:0.65rem;">BACKUP</span>' : ''}
                ${it.offerStatus ? `<span class="badge ${opBadge(it.offerStatus)}" style="font-size:0.65rem;">${EW.esc(it.offerStatus)}</span>` : ''}
              </div>
              <div style="font-size:0.8rem; color:var(--text-muted);">${EW.esc(it.projectTitle)} · Role: <strong>${EW.esc(it.assignedRole)}</strong> · Status: <strong>${EW.esc(it.status)}</strong></div>
              <div style="font-size:0.78rem; margin-top:2px;">${stars(it.rating)} ${it.internalComment ? `· "${EW.esc(it.internalComment)}"` : ''}</div>
            </div>
          </div>
          <div style="display:flex; gap:6px; flex-wrap:wrap;">
            ${(it.auditionVideoUrl || it.artistVideoUrl) ? `<button type="button" class="btn btn-outline-dark btn-sm" onclick="playVideoModal('${EW.esc(it.auditionVideoUrl || it.artistVideoUrl)}', '${EW.esc(it.artistName)} Showreel')">▶ Reel</button>` : ''}
            <button type="button" class="btn btn-outline-dark btn-sm" onclick="EW_OPS.addCompareId(${it.artistId})">+ Compare</button>
            <button type="button" class="btn btn-primary btn-sm" onclick="EW_OPS.openSendToProductionModal(${it.artistId}, '${EW.esc(String(it.artistName || 'Artist').replace(/'/g, ''))}', '${EW.esc(String(it.projectTitle || '').replace(/'/g, ''))}', '${EW.esc(String(it.assignedRole || '').replace(/'/g, ''))}')">📤 Send to Production</button>
            ${actionMode !== 'confirmed' ? `<button type="button" class="btn btn-outline-dark btn-sm" style="color:#f87171; border-color:rgba(248,113,113,0.4);" onclick="EW_OPS.removeFromShortlist(${it.applicationId}, '${EW.esc(String(it.artistName || 'this artist').replace(/'/g, ''))}')">🗑 Delete</button>` : ''}
          </div>
        </div>`;

      document.getElementById('dash-view').innerHTML = `
        <div class="dash-page-head">
          <div>
            <h2>Shortlist &amp; Send to Production</h2>
            <p class="dash-sub">Compare shortlisted artist profiles side by side, lock roles, and send shortlisted artists to the Production Company for confirmation.</p>
          </div>
          <div style="display:flex; gap:8px; flex-wrap:wrap; align-items:center; width:100%;">
            <select class="form-select" style="width:210px;" onchange="EW_OPS.setSelectionView(this.value)">
              <option value="SHORTLISTED" ${(selState.view || 'SHORTLISTED') === 'SHORTLISTED' ? 'selected' : ''}>View: Shortlisted Only (${(summary.shortlisted || []).length + (summary.invited || []).length})</option>
              <option value="SELECTED" ${selState.view === 'SELECTED' ? 'selected' : ''}>View: Confirmed / Selected (${(summary.confirmed || []).length + (summary.selected || []).length})</option>
              <option value="REJECTED" ${selState.view === 'REJECTED' ? 'selected' : ''}>View: Rejected (${(summary.rejected || []).length})</option>
              <option value="ALL" ${selState.view === 'ALL' ? 'selected' : ''}>View: All Sections</option>
            </select>
            <div style="display:inline-flex; gap:4px; padding:3px; border:1px solid #E5E7EB; border-radius:10px; background:#F9FAFB;">
              <button type="button" class="btn btn-primary btn-sm" style="padding:5px 12px; font-size:0.78rem;" onclick="switchSection('selection')">Shortlist</button>
              <button type="button" class="btn btn-outline-dark btn-sm" style="padding:5px 12px; font-size:0.78rem; border-color:transparent !important;" onclick="switchSection('send-to-production')">Send to Production</button>
            </div>
            <button type="button" class="btn btn-outline-dark btn-sm" style="margin-left:auto; padding:4px 10px; font-size:0.72rem; line-height:1.2;" onclick="const p=document.getElementById('sel-filters-panel');const open=p.style.display==='none';p.style.display=open?'flex':'none';this.textContent=open?'Filters ▲':'Filters ▼';">Filters ▼</button>
          </div>
        </div>

        <div id="sel-filters-panel" class="card" style="display:none; padding:12px 16px; margin-bottom:12px; gap:10px; flex-wrap:wrap; align-items:center;">
          <select class="form-select" style="width:200px;" onchange="EW_OPS.setSelectionProfType(this.value)">
            <option value="ALL" ${selState.professionalType === 'ALL' ? 'selected' : ''}>All (Actor &amp; Influencer)</option>
            <option value="ACTOR" ${selState.professionalType === 'ACTOR' ? 'selected' : ''}>Actors Only</option>
            <option value="INFLUENCER" ${selState.professionalType === 'INFLUENCER' ? 'selected' : ''}>Influencers Only</option>
          </select>
          <select class="form-select" style="width:220px;" onchange="EW_OPS.setSelectionProject(this.value)">
            <option value="">All Casting Projects</option>
            ${(summary.projects || []).map(p => `<option value="${p.id}" ${String(selState.projectId) === String(p.id) ? 'selected' : ''}>${EW.esc(p.projectTitle)}</option>`).join('')}
          </select>
        </div>

        <div id="sel-kpi-grid" style="display:flex; flex-wrap:wrap; gap:8px; margin-bottom:12px; align-items:center;">
          <div style="display:inline-flex; align-items:center; gap:7px; padding:6px 12px; background:#FFFFFF; border:1px solid #E5E7EB; border-radius:999px; font-size:0.76rem; color:#6B7280;">
            <span>Shortlisted</span><strong class="mono" style="color:#111827; font-size:0.84rem;">${(summary.shortlisted || []).length}</strong>
          </div>
          <div style="display:inline-flex; align-items:center; gap:7px; padding:6px 12px; background:#FFFFFF; border:1px solid #E5E7EB; border-radius:999px; font-size:0.76rem; color:#6B7280;">
            <span>Audition Done</span><strong class="mono" style="color:#111827; font-size:0.84rem;">${(summary.auditionCompleted || []).length}</strong>
          </div>
          <div style="display:inline-flex; align-items:center; gap:7px; padding:6px 12px; background:#FFFFFF; border:1px solid #E5E7EB; border-radius:999px; font-size:0.76rem; color:#6B7280;">
            <span>Selected</span><strong class="mono" style="color:#111827; font-size:0.84rem;">${(summary.selected || []).length}</strong>
          </div>
          <div style="display:inline-flex; align-items:center; gap:7px; padding:6px 12px; background:#FFFFFF; border:1px solid #E5E7EB; border-radius:999px; font-size:0.76rem; color:#6B7280;">
            <span>Confirmed</span><strong class="mono" style="color:#111827; font-size:0.84rem;">${(summary.confirmed || []).length}</strong>
          </div>
          <div style="display:inline-flex; align-items:center; gap:7px; padding:6px 12px; background:#FFFFFF; border:1px solid #E5E7EB; border-radius:999px; font-size:0.76rem; color:#6B7280;">
            <span>Backup / Rejected</span><strong class="mono" style="color:#111827; font-size:0.84rem;">${(summary.backups || []).length} / ${(summary.rejected || []).length}</strong>
          </div>
        </div>

        ${(() => {
          const v = selState.view || 'SHORTLISTED';
          const shortlistItems = [...(summary.shortlisted || []), ...(summary.invited || [])];
          const confirmedBlock = `
            <div class="card" style="padding:20px; margin-bottom:14px;">
              <h3 style="margin-bottom:12px;">✅ Confirmed Actors (Offer Accepted + Contract Signed)</h3>
              ${(summary.confirmed || []).map(it => renderCandidateRow(it, 'confirmed')).join('') || '<p style="color:var(--text-muted);">No actor has completed both offer acceptance and contract signing yet.</p>'}
              <h3 style="margin:18px 0 12px;">✓ Final Selected Actors</h3>
              ${(summary.selected || []).map(it => renderCandidateRow(it, 'selected')).join('') || '<p style="color:var(--text-muted);">No final cast selected yet.</p>'}
            </div>`;
          const shortlistBlock = `
            <div class="card" style="padding:20px; margin-bottom:14px;">
              <h3 style="margin-bottom:12px;">★ Shortlisted &amp; Invited Candidates (${shortlistItems.length})</h3>
              ${shortlistItems.map(it => renderCandidateRow(it, 'shortlist')).join('') || '<p style="color:var(--text-muted);">No shortlisted or invited candidates in this filter.</p>'}
              ${(summary.auditionCompleted || []).length ? `
                <h3 style="margin:18px 0 12px;">🎬 Audition Completed (${(summary.auditionCompleted || []).length})</h3>
                ${(summary.auditionCompleted || []).map(it => renderCandidateRow(it, 'audition_completed')).join('')}` : ''}
            </div>`;
          const rejectedBlock = `
            <div class="card" style="padding:20px; margin-bottom:14px;">
              <h3 style="margin-bottom:12px;">✕ Rejected Actors (${(summary.rejected || []).length})</h3>
              ${(summary.rejected || []).map(it => renderCandidateRow(it, 'rejected')).join('') || '<p style="color:var(--text-muted);">No rejected applications.</p>'}
            </div>`;
          if (v === 'SHORTLISTED') return shortlistBlock;
          if (v === 'SELECTED') return confirmedBlock;
          if (v === 'REJECTED') return rejectedBlock;
          return `<div style="display:grid; grid-template-columns:1fr 1fr; gap:18px; margin-bottom:14px;">
            <div>${confirmedBlock}</div>
            <div style="display:flex; flex-direction:column; gap:18px;">${shortlistBlock}${rejectedBlock}</div>
          </div>`;
        })()}

        <div class="card" style="padding:14px 18px; margin-top:6px;">
          <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px;">
            <h3 style="margin:0;">Side-by-Side Actor Profile Comparison (Up to 4) ${compared.length ? `<span style="font-size:0.8rem; color:var(--text-muted); font-weight:600;">(${compared.length} selected)</span>` : ''}</h3>
            <button type="button" class="btn btn-outline-dark btn-sm"
              onclick="const p=document.getElementById('compare-panel-body');const open=p.style.display==='none';p.style.display=open?'block':'none';this.textContent=open?'Hide Comparison ▲':'Show Comparison ▼';">Show Comparison ▼</button>
          </div>
          <div id="compare-panel-body" style="display:none; margin-top:14px;">
            <div style="display:flex; gap:8px; align-items:center; flex-wrap:wrap; margin-bottom:14px;">
              <select id="compare-add-select" class="form-select" style="width:240px;">
                <option value="">+ Add artist to compare...</option>
                ${(compareData.availableArtists || []).map(a => `<option value="${a.id}">${EW.esc(a.fullName)} (${EW.esc(a.category)})</option>`).join('')}
              </select>
              <button type="button" class="btn btn-dark btn-sm" onclick="EW_OPS.addCompareFromDropdown()">Compare</button>
            </div>
            ${compared.length ? `
              <div style="display:grid; grid-template-columns:repeat(${Math.min(4, compared.length)}, 1fr); gap:14px;">
                ${compared.map(c => `
                  <div style="border:1px solid var(--border-light); border-radius:14px; padding:14px; background:var(--bg-ivory); display:flex; flex-direction:column; gap:6px;">
                    <div style="display:flex; justify-content:space-between; align-items:start;">
                      <img src="${EW.safeImg(c.avatarUrl, c.fullName)}" style="width:68px; height:68px; border-radius:12px; object-fit:cover;">
                      <button type="button" class="btn btn-outline-dark btn-sm" style="padding:2px 7px;" onclick="EW_OPS.removeCompareId(${c.id})">✕</button>
                    </div>
                    <strong style="font-size:0.98rem; color:var(--crimson-dark); cursor:pointer;" onclick="viewArtistPortfolio(${c.id})">${EW.esc(c.fullName)}</strong>
                    <div style="font-size:0.78rem; color:var(--text-muted);">${EW.esc(c.category)} · ${c.age} yrs · ${EW.esc(c.city)}</div>
                    <div style="font-size:0.78rem;"><strong>Verification:</strong> <span class="badge ${opBadge(c.verificationStatus)}">${EW.esc(c.verificationStatus)}</span></div>
                    <div style="font-size:0.78rem;"><strong>Panel Avg:</strong> ${c.avgRating ? `<strong class="mono">${c.avgRating}/5 ★</strong>` : '—'}</div>
                    <div style="font-size:0.78rem;"><strong>Experience:</strong> ${EW.esc(c.expertise)}</div>
                    <div style="font-size:0.78rem;"><strong>Languages:</strong> ${EW.esc(c.languages)}</div>
                    <div style="font-size:0.76rem; color:var(--text-muted);"><strong>Skills:</strong> ${EW.esc(c.skills || '—')}</div>
                    <div style="display:flex; gap:6px; margin-top:auto; padding-top:8px;">
                      ${c.hasVideo && c.videoUrl ? `<button type="button" class="btn btn-dark btn-sm" style="flex:1;" onclick="playVideoModal('${EW.esc(c.videoUrl)}', '${EW.esc(c.fullName)} Showreel')">▶ Reel</button>` : ''}
                      <button type="button" class="btn btn-outline-dark btn-sm" onclick="viewArtistPortfolio(${c.id})">Profile</button>
                    </div>
                  </div>`).join('')}
              </div>` : '<p style="color:var(--text-muted);">Select up to 4 candidates from any list below to compare side by side.</p>'}
          </div>
        </div>`;
    } catch (err) {
      EW.toast(err.message, 'error');
      document.getElementById('dash-view').innerHTML = emptyState('Unable to Load Selection Pipeline', err.message);
    }
  }

  function setSelectionProject(val) { selState.projectId = val; renderSelectionPipeline(); }
  function setSelectionView(val) { selState.view = val || 'SHORTLISTED'; renderSelectionPipeline(); }
  function setSelectionProfType(val) { selState.professionalType = val || 'ALL'; selState.compareIds = []; renderSelectionPipeline(); }
  function addCompareId(id) {
    if (!selState.compareIds.includes(id)) {
      if (selState.compareIds.length >= 4) selState.compareIds.shift();
      selState.compareIds.push(id);
    }
    EW.toast('Added to side-by-side comparison');
    renderSelectionPipeline();
  }
  function removeCompareId(id) {
    selState.compareIds = selState.compareIds.filter(x => x !== id);
    renderSelectionPipeline();
  }
  function addCompareFromDropdown() {
    const val = Number(document.getElementById('compare-add-select').value);
    if (val) addCompareId(val);
  }
  async function openSendToProductionModal(artistId, artistName, prefillProjectTitle, prefillRole) {
    try {
      const list = (await EW.api('/api/dashboard/face-requests?status=ALL')) || [];
      const active = list.filter(r => !['SENT', 'REJECTED'].includes(String(r.status || '').toUpperCase()));
      if (!active.length) {
        EW.toast('No accepted Production Company Face Request found. Accept a Face Request first.', 'error');
        return;
      }
      const matchReq = active.find(r => prefillProjectTitle && String(r.projectName || '').toLowerCase() === String(prefillProjectTitle).toLowerCase()) || active[0];
      const renderCharOptions = (reqObj) => {
        const chars = (reqObj && reqObj.characters) ? reqObj.characters : [];
        if (!chars.length) return '<option value="">No characters found</option>';
        return chars.map(c => `<option value="${c.id}" ${prefillRole && String(c.name || '').toLowerCase() === String(prefillRole).toLowerCase() ? 'selected' : ''}>${EW.esc(c.name)} (${EW.esc(c.gender || 'Any')}, ${c.ageMin || 18}-${c.ageMax || 45})</option>`).join('');
      };

      document.getElementById('am-title').textContent = `Send ${artistName || 'Artist'} to Production`;
      document.getElementById('am-body').innerHTML = `
        <form id="send-to-prod-modal-form" style="display:grid; gap:12px;">
          <div>
            <label class="form-label">Select Project Name (Accepted Face Request) *</label>
            <select id="stp-req-select" name="faceRequestId" class="form-select" required>
              ${active.map(r => `<option value="${r.id}" ${r.id === matchReq.id ? 'selected' : ''}>${EW.esc(r.projectName)} — ${EW.esc(r.productionHouseName)} (${EW.esc(r.status)})</option>`).join('')}
            </select>
          </div>
          <div>
            <label class="form-label">Character / Role *</label>
            <select id="stp-char-select" name="characterId" class="form-select" required>
              ${renderCharOptions(matchReq)}
            </select>
          </div>
          <div>
            <label class="form-label">Attach Audition Tape (Video File OR Link)</label>
            <input id="stp-tape-file" type="file" name="auditionTapeFile" accept=".mp4,.webm,.mov,.m4v,video/*" class="form-control" style="margin-bottom:6px;">
            <input id="stp-tape-url" type="url" name="auditionVideoUrl" class="form-control" placeholder="Or paste audition video link (YouTube / Google Drive / MP4 URL)...">
            <small style="color:var(--text-muted); font-size:0.75rem;">Upload MP4/WebM/MOV (max 100 MB) or paste a link so Production can watch the tape before selecting.</small>
          </div>
          <div>
            <label class="form-label">Casting Company Note for Production</label>
            <textarea name="castingNotes" class="form-textarea" rows="2" placeholder="Why this artist fits the character..."></textarea>
          </div>
          <div style="display:flex; justify-content:flex-end; gap:8px; margin-top:4px;">
            <button type="button" class="btn btn-outline-dark btn-sm" onclick="closeArtistModal()">Cancel</button>
            <button type="submit" class="btn btn-primary btn-sm">📤 Send to Production</button>
          </div>
        </form>`;
      document.getElementById('artist-modal').classList.add('open');

      document.getElementById('stp-req-select')?.addEventListener('change', (ev) => {
        const chosen = active.find(r => String(r.id) === String(ev.target.value));
        const charSel = document.getElementById('stp-char-select');
        if (charSel) charSel.innerHTML = renderCharOptions(chosen);
      });

      document.getElementById('send-to-prod-modal-form')?.addEventListener('submit', async (ev) => {
        ev.preventDefault();
        const fd = new FormData(ev.target);
        const reqId = Number(fd.get('faceRequestId'));
        const charId = Number(fd.get('characterId'));
        const note = String(fd.get('castingNotes') || '').trim();
        let auditionVideoUrl = String(fd.get('auditionVideoUrl') || '').trim();
        const tapeFileInput = document.getElementById('stp-tape-file');
        const tapeFile = tapeFileInput && tapeFileInput.files && tapeFileInput.files[0];
        if (!reqId || !charId) {
          EW.toast('Please select both a project and a character.', 'error');
          return;
        }
        const submitBtn = ev.target.querySelector('button[type="submit"]');
        if (submitBtn) submitBtn.disabled = true;
        try {
          if (tapeFile) {
            EW.toast('Uploading audition tape...');
            const upForm = new FormData();
            upForm.append('file', tapeFile);
            const upRes = await fetch('/api/dashboard/face-requests/upload-audition-tape', {
              method: 'POST', credentials: 'same-origin', body: upForm
            });
            const upData = await upRes.json().catch(() => ({}));
            if (!upRes.ok) throw new Error(upData.message || upData.error || 'Failed to upload audition tape.');
            auditionVideoUrl = upData.auditionVideoUrl || '';
          }
          const sl = await EW.api(`/api/dashboard/face-requests/${reqId}/shortlist`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ characterId: charId, artistId, castingNotes: note, auditionVideoUrl })
          });
          if (sl && sl.id) {
            await EW.api(`/api/dashboard/face-requests/${reqId}/share`, {
              method: 'POST',
              headers: { 'Content-Type': 'application/json' },
              body: JSON.stringify({ shortlistIds: [sl.id] })
            });
          }
          closeArtistModal();
          EW.toast(`${artistName || 'Artist'} sent to Production${auditionVideoUrl ? ' with audition tape!' : '!'}`);
          if (window.switchSection) window.switchSection('send-to-production', reqId);
        } catch (err) {
          EW.toast(err.message || 'Unable to send profile to Production.', 'error');
        } finally {
          if (submitBtn) submitBtn.disabled = false;
        }
      });
    } catch (err) {
      EW.toast(err.message || 'Unable to load accepted projects.', 'error');
    }
  }

  async function removeFromShortlist(appId, artistName) {
    if (!confirm(`Remove ${artistName || 'this artist'} permanently?`)) return;
    try {
      await EW.api(`/api/dashboard/applications/${appId}`, { method: 'DELETE' });
      EW.toast(`${artistName || 'Artist'} removed!`);
      await renderSelectionPipeline();
      if (window.refreshDashboardOverview) window.refreshDashboardOverview().catch(() => {});
    } catch (err) {
      EW.toast(err.message || 'Unable to remove entry.', 'error');
    }
  }

  async function updatePipelineStatus(appId, status, backupCandidate) {
    try {
      await EW.api(`/api/dashboard/applications/${appId}/review`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status, backupCandidate })
      });
      EW.toast(backupCandidate ? 'Added to backup actor roster' : `Candidate marked ${status}!`);
      if (window.refreshDashboardOverview) await window.refreshDashboardOverview();
      renderSelectionPipeline();
    } catch (err) { EW.toast(err.message, 'error'); }
  }

  async function openSendOfferModal(item) {
    if (window.EW_HAS_ACTIVE_PASS && !window.EW_HAS_ACTIVE_PASS()) {
      window.openPassRequiredModal?.('Take a subscription pass before sending role offers to actors.');
      return;
    }
    if (!item || !item.applicationId) return EW.toast('Application ID missing for role offer.', 'error');
    let ctx = { availability: [], projectShootingStartDate: '', projectShootingEndDate: '' };
    try {
      ctx = await EW.api(`/api/dashboard/ops/offers/context/${item.applicationId}`);
    } catch (_) {}

    const defStart = item.shootingStartDate || ctx.projectShootingStartDate || '';
    const defEnd = item.shootingEndDate || ctx.projectShootingEndDate || defStart;
    const availMap = new Map((ctx.availability || []).map((a) => [a.date, a]));
    const selectedSet = new Set();
    if (defStart) {
      const endLim = defEnd && defEnd >= defStart ? defEnd : defStart;
      let cur = new Date(`${defStart}T00:00:00`);
      const endD = new Date(`${endLim}T00:00:00`);
      let guard = 0;
      while (cur <= endD && guard < 90) {
        const iso = cur.toISOString().slice(0, 10);
        const av = availMap.get(iso);
        if (!av || av.status === 'AVAILABLE') selectedSet.add(iso);
        cur.setDate(cur.getDate() + 1);
        guard++;
      }
    }

    document.getElementById('am-title').textContent = `Send Formal Role Offer — ${item.artistName || 'Actor'}`;
    document.getElementById('am-body').innerHTML = `
      <form id="ops-send-offer-form" style="display:grid; grid-template-columns:1fr 1fr; gap:12px;">
        <div>
          <label class="form-label">Character / Role Name *</label>
          <input name="roleName" class="form-control" required value="${EW.esc(item.assignedRole || item.roleName || '')}">
        </div>
        <div>
          <label class="form-label">Remuneration (₹) *</label>
          <input type="number" name="remuneration" class="form-control" required value="75000">
        </div>
        <div>
          <label class="form-label">Payment Basis</label>
          <select name="remunerationBasis" class="form-select">
            <option>Per Project</option><option>Per Day</option><option>Fixed Package</option>
          </select>
        </div>
        <div>
          <label class="form-label">Contract Payment Terms</label>
          <input name="paymentTerms" class="form-control" value="50% advance, 50% on wrap">
        </div>
        <div class="ops-shoot-cal-card">
          <div class="ops-cal-head">
            <div>
              <strong class="ops-cal-title">Select Shooting Dates Calendar *</strong>
              <div class="ops-cal-sub">Click dates on the calendar or pick a range. Accepted dates automatically block the artist's calendar.</div>
            </div>
            <div class="ops-cal-nav">
              <button type="button" id="ops-cal-prev" class="btn btn-outline-dark btn-sm ops-cal-nav-btn">◀</button>
              <strong id="ops-cal-month" class="ops-cal-month"></strong>
              <button type="button" id="ops-cal-next" class="btn btn-outline-dark btn-sm ops-cal-nav-btn">▶</button>
            </div>
          </div>
          <div class="ops-cal-legend">
            <span class="ops-legend-pill"><i class="ops-dot is-selected"></i>Selected Shoot</span>
            <span class="ops-legend-pill"><i class="ops-dot is-available"></i>Artist Available</span>
            <span class="ops-legend-pill"><i class="ops-dot is-blocked"></i>Already Blocked</span>
          </div>
          <div id="ops-offer-cal-grid" class="ops-cal-grid"></div>
          <div class="ops-cal-range">
            <div>
              <label class="form-label" style="font-size:0.74rem; margin-bottom:4px;">Quick Range Start</label>
              <input type="date" id="ops-offer-shoot-start" name="shootingStartDate" class="form-control" value="${EW.esc(defStart)}">
            </div>
            <div>
              <label class="form-label" style="font-size:0.74rem; margin-bottom:4px;">Quick Range End</label>
              <input type="date" id="ops-offer-shoot-end" name="shootingEndDate" class="form-control" value="${EW.esc(defEnd)}">
            </div>
            <button type="button" id="ops-apply-range-btn" class="btn btn-outline-dark btn-sm ops-cal-apply-btn">Apply Range</button>
          </div>
          <input type="hidden" id="ops-offer-selected-dates" name="selectedShootingDates">
          <div id="ops-offer-selected-summary" class="ops-cal-summary"></div>
          <input id="ops-offer-shoot-summary" name="shootingDates" type="hidden">
        </div>
        <div style="grid-column:span 2;">
          <label class="form-label">Role Details &amp; Schedule Expectations</label>
          <textarea name="roleDetails" class="form-textarea" rows="2" placeholder="Screen time, costume trials, script table-read notes..."></textarea>
        </div>
        <div style="grid-column:span 2;">
          <label class="form-label">Working Conditions &amp; Call-Sheet Terms</label>
          <textarea name="workingConditions" class="form-textarea" rows="2">Standard 12-hour shift, travel &amp; on-set catering provided by production.</textarea>
        </div>
        <div style="grid-column:span 2;">
          <label class="form-label">Offer Message to Actor</label>
          <input name="offerMessage" class="form-control" value="We are delighted to offer you this role! Accept the offer and sign the agreement to confirm.">
        </div>
        <div style="grid-column:span 2; display:flex; align-items:center; justify-content:space-between; flex-wrap:wrap; gap:10px;">
          <label style="display:flex; align-items:center; gap:8px; font-weight:700; font-size:0.84rem;">
            <input type="checkbox" name="createContract" checked> Auto-attach Signable Agreement
          </label>
          <div style="display:flex; gap:10px;">
            <button type="button" class="btn btn-outline-dark btn-sm" onclick="closeArtistModal()">Cancel</button>
            <button type="submit" class="btn btn-primary">Send Role Offer &amp; Agreement →</button>
          </div>
        </div>
      </form>`;
    document.getElementById('artist-modal').classList.add('open');

    let calMonthOffset = 0;
    if (defStart) {
      const now = new Date();
      const sd = new Date(`${defStart}T00:00:00`);
      if (!Number.isNaN(sd.getTime())) {
        calMonthOffset = (sd.getFullYear() - now.getFullYear()) * 12 + (sd.getMonth() - now.getMonth());
      }
    }

    const startInput = document.getElementById('ops-offer-shoot-start');
    const endInput = document.getElementById('ops-offer-shoot-end');
    const selectedHidden = document.getElementById('ops-offer-selected-dates');
    const summaryInput = document.getElementById('ops-offer-shoot-summary');
    const summaryLabel = document.getElementById('ops-offer-selected-summary');

    function syncSelectedDisplay() {
      const sorted = Array.from(selectedSet).sort();
      if (selectedHidden) selectedHidden.value = sorted.join(',');
      if (sorted.length) {
        if (startInput) startInput.value = sorted[0];
        if (endInput) endInput.value = sorted[sorted.length - 1];
        const txt = sorted.length <= 4 ? sorted.join(', ') : `${sorted[0]} to ${sorted[sorted.length - 1]} (${sorted.length} dates)`;
        if (summaryInput) summaryInput.value = txt;
        if (summaryLabel) summaryLabel.textContent = `Selected (${sorted.length} day${sorted.length === 1 ? '' : 's'}): ${txt}`;
      } else {
        if (summaryInput) summaryInput.value = '';
        if (summaryLabel) summaryLabel.textContent = 'No shooting dates selected yet — click dates on the calendar above.';
      }
      if (summaryLabel) {
        summaryLabel.classList.toggle('has-dates', sorted.length > 0);
      }
    }

    function renderOfferCalendar() {
      const base = new Date();
      base.setDate(1);
      base.setMonth(base.getMonth() + calMonthOffset);
      const y = base.getFullYear();
      const m = base.getMonth();
      const monthEl = document.getElementById('ops-cal-month');
      if (monthEl) monthEl.textContent = base.toLocaleString('en-IN', { month: 'long', year: 'numeric' });

      const grid = document.getElementById('ops-offer-cal-grid');
      if (!grid) return;
      const todayIso = new Date().toISOString().slice(0, 10);
      const firstDay = new Date(y, m, 1).getDay();
      const daysInMonth = new Date(y, m + 1, 0).getDate();
      let html = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']
        .map((w) => `<div class="ops-cal-dow">${w}</div>`).join('');
      for (let i = 0; i < firstDay; i++) html += '<div class="ops-cal-empty"></div>';
      for (let d = 1; d <= daysInMonth; d++) {
        const iso = `${y}-${String(m + 1).padStart(2, '0')}-${String(d).padStart(2, '0')}`;
        const av = availMap.get(iso);
        const isBlocked = av && av.status !== 'AVAILABLE';
        const isAvail = av && av.status === 'AVAILABLE';
        const isSel = selectedSet.has(iso);
        const isPast = iso < todayIso;
        const cls = ['ops-cal-day'];
        if (isBlocked) cls.push('is-blocked');
        else if (isSel) cls.push('is-selected');
        else if (isAvail) cls.push('is-available');
        else if (isPast) cls.push('is-past');
        const tip = isBlocked ? `Blocked: ${av.note || 'Busy'}` : (isAvail ? 'Artist marked Available' : 'Click to select');
        html += `<button type="button" class="${cls.join(' ')}" data-iso="${iso}" ${isBlocked || isPast ? 'disabled' : ''} title="${EW.esc(tip)}">${d}</button>`;
      }
      grid.innerHTML = html;
      grid.querySelectorAll('.ops-cal-day:not([disabled])').forEach((btn) => {
        btn.addEventListener('click', () => {
          const iso = btn.dataset.iso;
          if (selectedSet.has(iso)) selectedSet.delete(iso);
          else selectedSet.add(iso);
          syncSelectedDisplay();
          renderOfferCalendar();
        });
      });
    }

    document.getElementById('ops-cal-prev')?.addEventListener('click', () => { calMonthOffset -= 1; renderOfferCalendar(); });
    document.getElementById('ops-cal-next')?.addEventListener('click', () => { calMonthOffset += 1; renderOfferCalendar(); });
    document.getElementById('ops-apply-range-btn')?.addEventListener('click', () => {
      const s = startInput?.value || '';
      const e = endInput?.value || s;
      if (!s) return EW.toast('Pick a start date first', 'error');
      const endLim = e >= s ? e : s;
      let cur = new Date(`${s}T00:00:00`);
      const endD = new Date(`${endLim}T00:00:00`);
      let guard = 0;
      let skipped = 0;
      while (cur <= endD && guard < 90) {
        const iso = cur.toISOString().slice(0, 10);
        const av = availMap.get(iso);
        if (av && av.status !== 'AVAILABLE') skipped += 1;
        else selectedSet.add(iso);
        cur.setDate(cur.getDate() + 1);
        guard++;
      }
      if (skipped > 0) EW.toast(`Skipped ${skipped} already-blocked artist date(s).`);
      syncSelectedDisplay();
      renderOfferCalendar();
    });

    syncSelectedDisplay();
    renderOfferCalendar();

    document.getElementById('ops-send-offer-form').addEventListener('submit', async (ev) => {
      ev.preventDefault();
      if (!selectedSet.size && !(startInput?.value)) {
        return EW.toast('Please select at least one shooting date on the calendar.', 'error');
      }
      try {
        const fd = new FormData(ev.target);
        const payload = Object.fromEntries(fd.entries());
        payload.applicationId = item.applicationId;
        payload.createContract = fd.has('createContract');
        await EW.api('/api/dashboard/ops/offers', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify(payload)
        });
        closeArtistModal();
        EW.toast('Role offer & shooting dates sent to artist!');
        if (window.refreshDashboardOverview) await window.refreshDashboardOverview();
        if (document.querySelector('[data-nav="selection"].active')) renderSelectionPipeline();
      } catch (err) { EW.toast(err.message, 'error'); }
    });
  }

  // ==================== 7. COMMUNICATION & NOTIFICATIONS ====================
  async function renderMessages() {
    showLoading('Loading messages & notifications...');
    try {
      const qs = new URLSearchParams({ channel: msgState.channel });
      if (msgState.artistId) qs.set('artistId', msgState.artistId);
      if (msgState.projectId) qs.set('projectId', msgState.projectId);
      const data = await EW.api(`/api/dashboard/ops/messages?${qs}`);

      document.getElementById('dash-view').innerHTML = `
        <div class="dash-page-head">
          <div>
            <h2>Communication &amp; Notifications</h2>
            <p class="dash-sub">Send direct messages, audition invitations, and selection or rejection notices with full audit history.</p>
          </div>
          <button type="button" class="btn btn-outline-dark btn-sm" onclick="markAllRead()">Mark ${data.unreadNotifications || 0} Notifications Read</button>
        </div>

        <div style="display:grid; grid-template-columns:1fr 1.4fr; gap:20px; align-items:start;">
          <div class="card" style="padding:22px;">
            <h3 style="margin-bottom:14px;">Compose Artist Message / Notice</h3>
            <form id="ops-msg-form" style="display:flex; flex-direction:column; gap:10px;">
              <div>
                <label class="form-label">Recipient Artist *</label>
                <select name="artistId" class="form-select" required>
                  ${(data.artists || []).map(a => `<option value="${a.id}">${EW.esc(a.fullName)} (${EW.esc(a.category)})</option>`).join('')}
                </select>
              </div>
              <div>
                <label class="form-label">Related Casting Project</label>
                <select name="projectId" class="form-select">
                  <option value="">General Studio Communication</option>
                  ${(data.projects || []).map(p => `<option value="${p.id}">${EW.esc(p.projectTitle)}</option>`).join('')}
                </select>
              </div>
              <div>
                <label class="form-label">Notice / Message Type *</label>
                <select name="channel" class="form-select" required>
                  <option value="PORTAL_MESSAGE">Direct Portal Message</option>
                  <option value="AUDITION_INVITE">Audition Invitation</option>
                  <option value="SELECTION_NOTICE">Selection Confirmation</option>
                  <option value="REJECTION_NOTICE">Polite Rejection Notice</option>
                </select>
              </div>
              <div>
                <label class="form-label">Subject *</label>
                <input name="subject" class="form-control" required placeholder="e.g. Callback Invitation for Screen Test">
              </div>
              <div>
                <label class="form-label">Message Body *</label>
                <textarea name="messageBody" class="form-textarea" required placeholder="Write clear instructions, dates, or decision feedback..."></textarea>
              </div>
              <div>
                <label class="form-label">Attach Script / Image / Call Sheet (Optional)</label>
                <input type="file" id="ops-msg-file" class="form-control" accept="image/*,.pdf,.doc,.docx">
              </div>
              <button type="submit" class="btn btn-primary">Send Communication →</button>
            </form>
          </div>

          <div>
            <div class="card" style="padding:18px; margin-bottom:16px;">
              <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px; margin-bottom:12px;">
                <h3>Communication History (${(data.messages || []).length})</h3>
                <div style="display:flex; gap:8px; flex-wrap:wrap;">
                  <select class="form-select" style="width:190px;" onchange="EW_OPS.setMessageProject(this.value)">
                    <option value="">All Projects</option>
                    ${(data.projects || []).map(p => `<option value="${p.id}" ${String(msgState.projectId) === String(p.id) ? 'selected' : ''}>${EW.esc(p.projectTitle)}</option>`).join('')}
                  </select>
                  <select class="form-select" style="width:190px;" onchange="EW_OPS.filterMessages(this.value)">
                    ${['ALL', 'PORTAL_MESSAGE', 'AUDITION_INVITE', 'SELECTION_NOTICE', 'REJECTION_NOTICE'].map(ch =>
                      `<option value="${ch}" ${msgState.channel === ch ? 'selected' : ''}>${ch}</option>`).join('')}
                  </select>
                </div>
              </div>
              ${(data.messages || []).map(m => `
                <div style="padding:12px; border:1px solid var(--border-light); border-radius:12px; margin-bottom:10px; background:${m.senderRole === 'ACTOR' ? '#FFFBF0' : '#FFF'};">
                  <div style="display:flex; justify-content:space-between; align-items:center; gap:8px; margin-bottom:4px;">
                    <strong>${EW.esc(m.artistName)} <span style="font-weight:400; color:var(--text-muted);">(${EW.esc(m.projectTitle)})</span></strong>
                    <div style="display:flex; gap:6px; align-items:center;">
                      <span class="badge ${m.senderRole === 'ACTOR' ? 'badge-pending' : 'badge-approved'}">${m.senderRole === 'ACTOR' ? 'Actor Reply' : 'Studio Sent'}</span>
                      <span class="badge badge-neutral">${EW.esc(m.channel)}</span>
                    </div>
                  </div>
                  <div style="font-weight:700; font-size:0.88rem; color:var(--crimson-dark);">${EW.esc(m.subject)}</div>
                  <p style="margin:4px 0; font-size:0.84rem; color:var(--text-body);">${EW.esc(m.messageBody)}</p>
                  ${m.attachmentUrl ? `<div style="margin:4px 0;"><a href="${EW.esc(m.attachmentUrl)}" target="_blank" class="btn btn-outline-dark btn-sm">📎 ${EW.esc(m.attachmentName || 'Attachment')} ↗</a></div>` : ''}
                  <div style="font-size:0.74rem; color:var(--text-muted);">Sent by ${EW.esc(m.senderName)} · ${EW.esc(String(m.sentAt || '').replace('T', ' ').slice(0, 16))}</div>
                </div>`).join('') || '<p style="color:var(--text-muted);">No communication history in this filter yet.</p>'}
            </div>
          </div>
        </div>`;

      document.getElementById('ops-msg-form').addEventListener('submit', async (ev) => {
        ev.preventDefault();
        try {
          const fd = new FormData(ev.target);
          const payload = Object.fromEntries(fd.entries());
          const fileInput = document.getElementById('ops-msg-file');
          if (fileInput && fileInput.files && fileInput.files[0]) {
            const up = new FormData();
            up.append('file', fileInput.files[0]);
            const uploaded = await EW.api('/api/dashboard/ops/messages/attachment', { method: 'POST', body: up });
            payload.attachmentUrl = uploaded.fileUrl;
            payload.attachmentName = uploaded.fileName;
          }
          await EW.api('/api/dashboard/ops/messages', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
          });
          EW.toast('Message & notification sent!');
          await window.refreshDashboardOverview();
          renderMessages();
        } catch (err) { EW.toast(err.message, 'error'); }
      });
    } catch (err) {
      EW.toast(err.message, 'error');
      document.getElementById('dash-view').innerHTML = emptyState('Unable to Load Messages', err.message);
    }
  }

  function filterMessages(ch) { msgState.channel = ch; renderMessages(); }
  function setMessageProject(pid) { msgState.projectId = pid; renderMessages(); }
  function openProjectReqTracker(pid) { audState.projectId = String(pid || ''); audState.source = 'SENT_BY_CC'; switchSection('auditions'); }
  function openProjectAuditions(pid) { audState.projectId = String(pid || ''); switchSection('auditions'); }
  function openProjectSelection(pid) { selState.projectId = String(pid || ''); switchSection('selection'); }
  function openProjectMessages(pid) { msgState.projectId = String(pid || ''); switchSection('messages'); }

  async function openMessageModal(artistId, projectId = '', defaultChannel = 'PORTAL_MESSAGE') {
    if (window.EW_HAS_ACTIVE_PASS && !window.EW_HAS_ACTIVE_PASS()) {
      window.openPassRequiredModal?.('Take a subscription pass before messaging actors.');
      return;
    }
    try {
      const ov = await EW.api('/api/dashboard/ops/messages');
      const artist = (ov.artists || []).find(a => a.id === artistId);
      document.getElementById('am-title').textContent = `Message ${artist ? artist.fullName : 'Artist'}`;
      document.getElementById('am-body').innerHTML = `
        <form id="quick-msg-form" style="display:flex; flex-direction:column; gap:10px;">
          <input type="hidden" name="artistId" value="${artistId}">
          <input type="hidden" name="projectId" value="${EW.esc(projectId)}">
          <div>
            <label class="form-label">Channel</label>
            <select name="channel" class="form-select">
              ${['PORTAL_MESSAGE', 'AUDITION_INVITE', 'SELECTION_NOTICE', 'REJECTION_NOTICE'].map(ch =>
                `<option value="${ch}" ${defaultChannel === ch ? 'selected' : ''}>${ch}</option>`).join('')}
            </select>
          </div>
          <div>
            <label class="form-label">Subject *</label>
            <input name="subject" class="form-control" required value="Casting Update from Studio">
          </div>
          <div>
            <label class="form-label">Message *</label>
            <textarea name="messageBody" class="form-textarea" required placeholder="Enter details for the artist..."></textarea>
          </div>
          <div style="display:flex; justify-content:flex-end; gap:8px;">
            <button type="button" class="btn btn-outline-dark btn-sm" onclick="closeArtistModal()">Cancel</button>
            <button type="submit" class="btn btn-primary btn-sm">Send Now</button>
          </div>
        </form>`;
      document.getElementById('artist-modal').classList.add('open');
      document.getElementById('quick-msg-form').addEventListener('submit', async (ev) => {
        ev.preventDefault();
        try {
          const fd = new FormData(ev.target);
          await EW.api('/api/dashboard/ops/messages', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(Object.fromEntries(fd.entries()))
          });
          closeArtistModal();
          EW.toast('Message sent to artist!');
          if (window.refreshDashboardOverview) await window.refreshDashboardOverview();
        } catch (err) { EW.toast(err.message, 'error'); }
      });
    } catch (err) { EW.toast(err.message, 'error'); }
  }

  // ==================== 8. REPORTS & ANALYTICS ====================
  async function renderReports() {
    showLoading('Compiling MySQL casting analytics & reports...');
    try {
      const r = await EW.api('/api/dashboard/ops/reports');
      const act = r.actorReport || {};
      const aud = r.auditionReport || {};
      const fin = r.financialSummary || {};
      const months = r.monthlyActivity || [];
      const maxM = Math.max(1, ...months.map(m => Math.max(m.applications || 0, m.auditions || 0)));

      document.getElementById('dash-view').innerHTML = `
        <div class="dash-page-head">
          <div>
            <h2>Casting Reports &amp; Analytics</h2>
            <p class="dash-sub">Live database insights across registered talent, projects, auditions, selections, and expenses.</p>
          </div>
          <div style="display:flex; gap:10px; flex-wrap:wrap;">
            <a href="/api/dashboard/ops/reports/export-excel" class="btn btn-outline-dark btn-sm">⬇ Export Excel (.xls)</a>
            <a href="/api/dashboard/ops/reports/export-pdf" class="btn btn-primary btn-sm">⬇ Export PDF Report</a>
          </div>
        </div>

        <div class="kpi-grid" style="grid-template-columns:repeat(4, 1fr); margin-bottom:20px;">
          <div class="kpi-card">
            <div class="kpi-label">Registered / Verified Actors</div>
            <div class="kpi-val mono">${act.totalActors || 0} <span style="font-size:0.9rem; color:#0D7F44;">(${act.verifiedActors || 0} ✓)</span></div>
            <div class="kpi-sub">${act.withVideo || 0} with video showreels</div>
          </div>
          <div class="kpi-card">
            <div class="kpi-label">Audition Completion</div>
            <div class="kpi-val mono">${aud.completed || 0} / ${aud.total || 0}</div>
            <div class="kpi-sub">Avg Rating: ${aud.averageRating || 0} ★ · ${aud.online || 0} Online</div>
          </div>
          <div class="kpi-card">
            <div class="kpi-label">Selected / Shortlisted Placements</div>
            <div class="kpi-val mono">${(r.selectionReport || []).length}</div>
            <div class="kpi-sub">${fin.activeContractsCount || 0} active artist contracts</div>
          </div>
          <div class="kpi-card">
            <div class="kpi-label">Committed Casting Spend</div>
            <div class="kpi-val mono" style="color:var(--crimson);">${EW.formatInr(fin.committedCompensationInr || 0)}</div>
            <div class="kpi-sub">Paid Expenses: ${EW.formatInr(fin.expensesPaidInr || 0)}</div>
          </div>
        </div>

        <div style="display:grid; grid-template-columns:1.25fr 1fr; gap:18px; margin-bottom:20px;">
          <div class="card" style="padding:20px;">
            <h3 style="margin-bottom:14px;">Monthly Activity Chart (Applications vs Auditions)</h3>
            <div style="display:grid; grid-template-columns:repeat(${months.length || 6}, 1fr); gap:10px; align-items:end; height:170px; padding-top:16px;">
              ${months.map(m => {
                const appH = Math.max(8, Math.round(((m.applications || 0) / maxM) * 115));
                const audH = Math.max(8, Math.round(((m.auditions || 0) / maxM) * 115));
                return `
                  <div style="text-align:center;">
                    <div style="display:flex; gap:4px; justify-content:center; align-items:flex-end; height:125px;">
                      <div title="${m.applications} Applications" style="width:16px; height:${appH}px; background:var(--crimson); border-radius:6px 6px 0 0;"></div>
                      <div title="${m.auditions} Auditions" style="width:16px; height:${audH}px; background:var(--bg-obsidian); border-radius:6px 6px 0 0;"></div>
                    </div>
                    <div style="font-size:0.72rem; font-weight:700; margin-top:6px;">${EW.esc(m.month)}</div>
                    <div style="font-size:0.68rem; color:var(--text-muted);">${m.applications}A / ${m.auditions}Au</div>
                  </div>`;
              }).join('')}
            </div>
          </div>

          <div class="card" style="padding:20px;">
            <h3 style="margin-bottom:12px;">Actors by Category</h3>
            <div style="display:flex; flex-direction:column; gap:8px;">
              ${Object.entries(act.byCategory || {}).map(([cat, cnt]) => {
                const pct = Math.min(100, Math.round((cnt / Math.max(1, act.totalActors)) * 100));
                return `
                  <div>
                    <div style="display:flex; justify-content:space-between; font-size:0.82rem; font-weight:700;">
                      <span>${EW.esc(cat)}</span><span class="mono">${cnt}</span>
                    </div>
                    <div style="height:8px; background:#EAE4D8; border-radius:999px; overflow:hidden; margin-top:3px;">
                      <div style="height:100%; width:${pct}%; background:var(--crimson);"></div>
                    </div>
                  </div>`;
              }).join('')}
            </div>
          </div>
        </div>

        <div class="card" style="padding:20px; margin-bottom:20px; overflow-x:auto;">
          <h3 style="margin-bottom:12px;">Project-Wise Application Report</h3>
          <table class="ew-table">
            <thead><tr><th>Project Title</th><th>Status</th><th>Category</th><th>Total</th><th>Applied</th><th>Shortlisted</th><th>Invited</th><th>Selected</th><th>Backups</th><th>Rejected</th></tr></thead>
            <tbody>
              ${(r.projectReport || []).map(p => `
                <tr>
                  <td><strong>${EW.esc(p.projectTitle)}</strong></td>
                  <td><span class="badge ${opBadge(p.status)}">${EW.esc(p.status)}</span></td>
                  <td>${EW.esc(p.targetCategory)}</td>
                  <td class="mono"><strong>${p.totalApplications}</strong></td>
                  <td class="mono">${p.applied}</td>
                  <td class="mono">${p.shortlisted}</td>
                  <td class="mono">${p.invited}</td>
                  <td class="mono" style="color:#0D7F44; font-weight:800;">${p.selected}</td>
                  <td class="mono">${p.backups}</td>
                  <td class="mono">${p.rejected}</td>
                </tr>`).join('') || '<tr><td colspan="10" style="text-align:center; color:var(--text-muted);">No casting projects recorded.</td></tr>'}
            </tbody>
          </table>
        </div>

        <div class="card" style="padding:20px; overflow-x:auto;">
          <h3 style="margin-bottom:12px;">Actor Selection &amp; Shortlist Report</h3>
          <table class="ew-table">
            <thead><tr><th>Artist</th><th>Project</th><th>Assigned Role</th><th>Status</th><th>Backup</th><th>Rating</th></tr></thead>
            <tbody>
              ${(r.selectionReport || []).map(s => `
                <tr>
                  <td><strong>${EW.esc(s.artistName)}</strong></td>
                  <td>${EW.esc(s.projectTitle)}</td>
                  <td>${EW.esc(s.assignedRole)}</td>
                  <td><span class="badge ${opBadge(s.status)}">${EW.esc(s.status)}</span></td>
                  <td>${s.backupCandidate ? 'Yes' : 'No'}</td>
                  <td>${stars(s.rating)}</td>
                </tr>`).join('') || '<tr><td colspan="6" style="text-align:center; color:var(--text-muted);">No shortlisted or selected actors yet.</td></tr>'}
            </tbody>
          </table>
        </div>`;
    } catch (err) {
      EW.toast(err.message, 'error');
      document.getElementById('dash-view').innerHTML = emptyState('Unable to Load Reports', err.message);
    }
  }

  // ==================== 9. TEAM MANAGEMENT ====================
  const TEAM_PERMISSIONS = [
    { code: 'VIEW_APPLICATIONS', label: 'VIEW APPLICATIONS' },
    { code: 'SHORTLIST_ARTISTS', label: 'SHORTLIST ARTISTS' },
    { code: 'SCHEDULE_AUDITIONS', label: 'SCHEDULE AUDITIONS' },
    { code: 'MANAGE_PROJECTS', label: 'MANAGE PROJECTS' },
    { code: 'VERIFY_ACTORS', label: 'VERIFY ACTORS' },
    { code: 'MANAGE_CONTRACTS', label: 'MANAGE CONTRACTS' },
    { code: 'EVENT_MODULE', label: 'EVENT MODULE' },
    { code: 'INVESTOR_MODULE', label: 'INVESTOR MODULE' }
  ];

  function renderTeamPermissionCheckboxes(cssClass, selectedSet) {
    return TEAM_PERMISSIONS.map(({ code, label }) => {
      const checked = selectedSet
        ? selectedSet.has(code)
        : (code === 'VIEW_APPLICATIONS' || code === 'SHORTLIST_ARTISTS');
      return `<label style="display:flex; align-items:center; gap:6px;"><input type="checkbox" class="${cssClass}" value="${code}" ${checked ? 'checked' : ''}> ${label}</label>`;
    }).join('');
  }

  async function renderTeam() {
    showLoading('Loading casting team members...');
    try {
      const data = await EW.api('/api/dashboard/ops/team');
      const members = data.members || [];
      const projects = data.projects || [];
      teamState = { members, projects };

      document.getElementById('dash-view').innerHTML = `
        <div class="dash-page-head">
          <div>
            <h2>Casting Team Management</h2>
            <p class="dash-sub">Add casting assistants and coordinators, assign them to specific projects, and configure permissions.</p>
          </div>
        </div>

        <div style="display:grid; grid-template-columns:1fr 1.45fr; gap:20px; align-items:start;">
          <div class="card" style="padding:22px;">
            <h3 style="margin-bottom:14px;">+ Add Team Member</h3>
            <form id="ops-team-form" style="display:flex; flex-direction:column; gap:10px;">
              <div>
                <label class="form-label">Full Name *</label>
                <input name="fullName" class="form-control" required placeholder="e.g. Rhea Deshmukh">
              </div>
              <div>
                <label class="form-label">Official Email *</label>
                <input type="email" name="email" class="form-control" required placeholder="rhea@studio.in">
              </div>
              <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
                <div>
                  <label class="form-label">Login ID</label>
                  <input name="loginId" class="form-control" placeholder="Defaults to email if blank">
                </div>
                <div>
                  <label class="form-label">Login Password *</label>
                  <input type="password" name="password" class="form-control" required minlength="6" placeholder="Min 6 characters">
                </div>
              </div>
              <div>
                <label class="form-label">Mobile Number</label>
                <input name="phone" class="form-control" placeholder="+91 98200 11223">
              </div>
              <div>
                <label class="form-label">Role *</label>
                <select name="roleTitle" class="form-select">
                  <option>Casting Coordinator</option>
                  <option>Casting Assistant</option>
                  <option>Casting Director</option>
                  <option>Talent Scout</option>
                </select>
              </div>
              <div>
                <label class="form-label">Assign Casting Projects</label>
                <div style="max-height:110px; overflow-y:auto; border:1px solid var(--border-light); border-radius:10px; padding:8px;">
                  ${projects.map(p => `
                    <label style="display:flex; align-items:center; gap:8px; font-size:0.82rem; padding:3px 0;">
                      <input type="checkbox" class="tm-proj-cb" value="${p.id}"> ${EW.esc(p.projectTitle)}
                    </label>`).join('') || '<span style="font-size:0.8rem; color:var(--text-muted);">No projects available</span>'}
                </div>
              </div>
              <div>
                <label class="form-label">Permissions</label>
                <div style="display:grid; grid-template-columns:1fr 1fr; gap:4px; font-size:0.78rem;">
                  ${renderTeamPermissionCheckboxes('tm-perm-cb', null)}
                </div>
              </div>
              <button type="submit" class="btn btn-primary" style="margin-top:6px;">Add Team Member</button>
            </form>
          </div>

          <div class="card" style="padding:20px;">
            <h3 style="margin-bottom:6px;">Active Casting Team (${members.length})</h3>
            <p style="font-size:0.8rem; color:var(--text-muted); margin:0 0 14px;">
              Team members can sign in at <a href="/login.html" target="_blank" style="color:var(--crimson); font-weight:700; text-decoration:underline;">/login.html</a> using their <strong>Login ID</strong> (or Official Email) and Password.
            </p>
            ${members.map(m => `
              <div style="padding:14px; border:1px solid var(--border-light); border-radius:14px; margin-bottom:12px;">
                <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:8px;">
                  <div>
                    <strong style="font-size:0.98rem;">${EW.esc(m.fullName)}</strong>
                    <span class="badge badge-neutral" style="margin-left:6px;">${EW.esc(m.roleTitle)}</span>
                    <span class="badge ${m.active ? 'badge-approved' : 'badge-rejected'}" style="margin-left:4px;">${m.active ? 'Active' : 'Disabled'}</span>
                    <span class="badge ${m.hasCredentials ? 'badge-approved' : 'badge-pending'}" style="margin-left:4px;">${m.hasCredentials ? 'Login Enabled ✓' : 'Password Not Set'}</span>
                  </div>
                  <div style="display:flex; gap:8px;">
                    <button type="button" class="btn btn-dark btn-sm" onclick="EW_OPS.openEditTeamModal(${m.id})">Edit / Assign</button>
                    <button type="button" class="btn btn-outline-dark btn-sm" onclick="EW_OPS.toggleTeamActive(${m.id}, ${!m.active})">${m.active ? 'Disable' : 'Activate'}</button>
                    <button type="button" class="btn btn-outline-dark btn-sm" style="color:#9B1C1C;" onclick="EW_OPS.deleteTeamMember(${m.id})">Remove</button>
                  </div>
                </div>
                <div style="font-size:0.82rem; color:var(--text-muted); margin-top:4px;">✉️ ${EW.esc(m.email)} ${m.phone ? '· 📞 ' + EW.esc(m.phone) : ''}</div>
                <div style="font-size:0.8rem; color:var(--text-primary); margin-top:4px;">
                  🔑 <strong>Login ID:</strong> <code style="background:#F3F4F6; padding:2px 6px; border-radius:6px;">${EW.esc(m.loginId || m.email)}</code>
                  ${!m.hasCredentials ? '<span style="color:#B45309; font-weight:600; margin-left:6px;">Click "Edit / Assign" to set a login password.</span>' : ''}
                </div>
                <div style="font-size:0.8rem; margin-top:6px;"><strong>Projects:</strong> ${EW.esc(m.assignedProjectNames || 'No projects assigned (restricted)')}</div>
                <div style="display:flex; gap:6px; flex-wrap:wrap; margin-top:6px;">
                  ${String(m.permissionsJson || '').split(',').filter(Boolean).map(p => `<span class="badge badge-neutral" style="font-size:0.68rem;">${EW.esc(p)}</span>`).join('')}
                </div>
              </div>`).join('') || '<p style="color:var(--text-muted);">No team members added yet.</p>'}
          </div>
        </div>`;

      document.getElementById('ops-team-form').addEventListener('submit', async (ev) => {
        ev.preventDefault();
        try {
          const fd = new FormData(ev.target);
          const projectIds = Array.from(document.querySelectorAll('.tm-proj-cb:checked')).map(cb => cb.value).join(',');
          const perms = Array.from(document.querySelectorAll('.tm-perm-cb:checked')).map(cb => cb.value).join(',');
          await EW.api('/api/dashboard/ops/team', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              fullName: fd.get('fullName'),
              email: fd.get('email'),
              loginId: fd.get('loginId'),
              password: fd.get('password'),
              phone: fd.get('phone'),
              roleTitle: fd.get('roleTitle'),
              assignedProjectIds: projectIds,
              permissionsJson: perms
            })
          });
          EW.toast('Team member added with login credentials!');
          if (window.refreshDashboardOverview) await window.refreshDashboardOverview();
          renderTeam();
        } catch (err) { EW.toast(err.message, 'error'); }
      });
    } catch (err) {
      EW.toast(err.message, 'error');
      document.getElementById('dash-view').innerHTML = emptyState('Unable to Load Team', err.message);
    }
  }

  function openEditTeamModal(id) {
    const m = (teamState.members || []).find(x => x.id === id);
    if (!m) return;
    const assignedSet = new Set(String(m.assignedProjectIds || '').split(',').map(s => s.trim()).filter(Boolean));
    const permSet = new Set(String(m.permissionsJson || '').split(',').map(s => s.trim()).filter(Boolean));
    document.getElementById('am-title').textContent = `Edit Team Member — ${m.fullName}`;
    document.getElementById('am-body').innerHTML = `
      <form id="ops-team-edit-form" style="display:flex; flex-direction:column; gap:12px;">
        <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
          <div>
            <label class="form-label">Full Name *</label>
            <input name="fullName" class="form-control" required value="${EW.esc(m.fullName)}">
          </div>
          <div>
            <label class="form-label">Role *</label>
            <select name="roleTitle" class="form-select">
              ${['Casting Coordinator', 'Casting Assistant', 'Casting Director', 'Talent Scout'].map(r => `<option ${m.roleTitle === r ? 'selected' : ''}>${r}</option>`).join('')}
            </select>
          </div>
          <div>
            <label class="form-label">Email</label>
            <input type="email" name="email" class="form-control" required value="${EW.esc(m.email)}">
          </div>
          <div>
            <label class="form-label">Phone</label>
            <input name="phone" class="form-control" value="${EW.esc(m.phone || '')}">
          </div>
          <div>
            <label class="form-label">Login ID</label>
            <input name="loginId" class="form-control" value="${EW.esc(m.loginId || m.email || '')}" placeholder="Login ID for /login.html">
          </div>
          <div>
            <label class="form-label">${m.hasCredentials ? 'Reset Password (optional)' : 'Set Login Password *'}</label>
            <input type="password" name="password" class="form-control" ${m.hasCredentials ? '' : 'required'} minlength="6" placeholder="${m.hasCredentials ? 'Leave blank to keep existing' : 'Min 6 characters'}">
          </div>
        </div>
        <div>
          <label class="form-label">Assign Projects</label>
          <div style="max-height:110px; overflow-y:auto; border:1px solid var(--border-light); border-radius:10px; padding:8px;">
            ${(teamState.projects || []).map(p => `
              <label style="display:flex; align-items:center; gap:8px; font-size:0.82rem; padding:3px 0;">
                <input type="checkbox" class="tme-proj-cb" value="${p.id}" ${assignedSet.has(String(p.id)) ? 'checked' : ''}> ${EW.esc(p.projectTitle)}
              </label>`).join('') || '<span style="font-size:0.8rem; color:var(--text-muted);">No projects available</span>'}
          </div>
        </div>
        <div>
          <label class="form-label">Permissions</label>
          <div style="display:grid; grid-template-columns:1fr 1fr; gap:6px; font-size:0.8rem;">
            ${renderTeamPermissionCheckboxes('tme-perm-cb', permSet)}
          </div>
        </div>
        <div style="display:flex; justify-content:flex-end; gap:10px;">
          <button type="button" class="btn btn-outline-dark btn-sm" onclick="closeArtistModal()">Cancel</button>
          <button type="submit" class="btn btn-primary">Save Team Updates</button>
        </div>
      </form>`;
    document.getElementById('artist-modal').classList.add('open');

    document.getElementById('ops-team-edit-form').addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        const fd = new FormData(ev.target);
        const projectIds = Array.from(document.querySelectorAll('.tme-proj-cb:checked')).map(cb => cb.value).join(',');
        const perms = Array.from(document.querySelectorAll('.tme-perm-cb:checked')).map(cb => cb.value).join(',');
        await EW.api(`/api/dashboard/ops/team/${id}`, {
          method: 'PUT',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            fullName: fd.get('fullName'),
            email: fd.get('email'),
            loginId: fd.get('loginId'),
            password: fd.get('password'),
            phone: fd.get('phone'),
            roleTitle: fd.get('roleTitle'),
            assignedProjectIds: projectIds,
            permissionsJson: perms
          })
        });
        closeArtistModal();
        EW.toast('Team member updated!');
        renderTeam();
      } catch (err) { EW.toast(err.message, 'error'); }
    });
  }

  async function toggleTeamActive(id, nextState) {
    try {
      await EW.api(`/api/dashboard/ops/team/${id}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ active: nextState })
      });
      EW.toast(nextState ? 'Team member activated' : 'Team member disabled');
      renderTeam();
    } catch (err) { EW.toast(err.message, 'error'); }
  }

  async function deleteTeamMember(id) {
    if (!confirm('Remove this team member from your casting workspace?')) return;
    try {
      await EW.api(`/api/dashboard/ops/team/${id}`, { method: 'DELETE' });
      EW.toast('Team member removed');
      if (window.refreshDashboardOverview) await window.refreshDashboardOverview();
      renderTeam();
    } catch (err) { EW.toast(err.message, 'error'); }
  }

  // ==================== 10. CONTRACTS & EXPENSE TRACKING ====================
  async function renderContractsAndExpenses() {
    showLoading('Loading contracts and casting financials...');
    try {
      const [conData, expData, offerData] = await Promise.all([
        EW.api('/api/dashboard/ops/contracts'),
        EW.api('/api/dashboard/ops/expenses'),
        EW.api('/api/dashboard/ops/offers')
      ]);
      const contracts = conData.contracts || [];
      finState.contracts = contracts;
      const expenses = expData.expenses || [];
      const offers = offerData.offers || [];
      const sum = expData.summary || {};

      document.getElementById('dash-view').innerHTML = `
        <div class="dash-page-head">
          <div>
            <h2>Contracts, Payments &amp; Expense Tracking</h2>
            <p class="dash-sub">Manage signed talent agreements and track production fees, audition venue costs, and payouts.</p>
          </div>
          <div style="display:flex; gap:8px;">
            <button type="button" class="btn btn-sm ${finState.subTab === 'CONTRACTS' ? 'btn-dark' : 'btn-outline-dark'}" onclick="EW_OPS.setFinTab('CONTRACTS')">Artist Contracts (${contracts.length})</button>
            <button type="button" class="btn btn-sm ${finState.subTab === 'EXPENSES' ? 'btn-dark' : 'btn-outline-dark'}" onclick="EW_OPS.setFinTab('EXPENSES')">Payments &amp; Expenses (${expenses.length})</button>
          </div>
        </div>

        <div class="kpi-grid" style="grid-template-columns:repeat(4, 1fr); margin-bottom:20px;">
          <div class="kpi-card"><div class="kpi-label">Active / Total Contracts</div><div class="kpi-val mono">${contracts.length}</div></div>
          <div class="kpi-card"><div class="kpi-label">Expenses Paid</div><div class="kpi-val mono" style="color:#0D7F44;">${EW.formatInr(sum.paidInr || 0)}</div></div>
          <div class="kpi-card"><div class="kpi-label">Pending Artist Payouts</div><div class="kpi-val mono" style="color:var(--crimson);">${EW.formatInr(sum.pendingInr || 0)}</div></div>
          <div class="kpi-card"><div class="kpi-label">Platform Pass Spend</div><div class="kpi-val mono">${EW.formatInr(sum.subscriptionPaidInr || 0)}</div></div>
        </div>

        ${finState.subTab === 'CONTRACTS' ? `
          <div style="display:grid; grid-template-columns:0.95fr 1.5fr; gap:20px; align-items:start;">
            <div class="card" style="padding:20px;">
              <h3 style="margin-bottom:12px;">+ Issue Artist Contract</h3>
              <form id="ops-contract-form" enctype="multipart/form-data" style="display:flex; flex-direction:column; gap:10px;">
                <div>
                  <label class="form-label">Contract Title *</label>
                  <input name="contractTitle" class="form-control" required placeholder="e.g. Lead Actor Agreement">
                </div>
                <div>
                  <label class="form-label">Project *</label>
                  <select name="projectId" class="form-select" required>
                    ${(conData.projects || []).map(p => `<option value="${p.id}">${EW.esc(p.projectTitle)}</option>`).join('')}
                  </select>
                </div>
                <div>
                  <label class="form-label">Artist *</label>
                  <select name="artistId" id="ops-contract-artist-select" class="form-select" required>
                    ${(conData.artists || []).map(a => `<option value="${a.id}">${EW.esc(a.fullName)} (${EW.esc(a.category)})</option>`).join('')}
                  </select>
                </div>
                <div style="display:grid; grid-template-columns:1fr 1fr; gap:8px;">
                  <div>
                    <label class="form-label">Compensation (₹) *</label>
                    <input type="number" name="compensationAmount" class="form-control" value="75000" required>
                  </div>
                  <div>
                    <label class="form-label">Initial Status</label>
                    <select name="contractStatus" class="form-select">
                      <option value="SENT" selected>SENT</option><option value="DRAFT">DRAFT</option><option value="SIGNED">SIGNED</option><option value="ACTIVE">ACTIVE</option>
                    </select>
                  </div>
                </div>
                <div>
                  <label class="form-label">Payment Terms</label>
                  <input name="paymentTerms" class="form-control" value="50% advance, 50% on wrap">
                </div>
                <div style="padding:12px; border:1px solid #e2e8f0; border-radius:12px; background:#f8fafc;">
                  <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:6px; margin-bottom:6px;">
                    <div>
                      <label class="form-label" style="margin:0;">Shooting Dates (Artist Calendar) *</label>
                      <div style="font-size:0.72rem; color:var(--text-muted);">Check blocked vs available dates. Signing by the professional auto-blocks selected dates.</div>
                    </div>
                    <div style="display:flex; gap:4px; align-items:center;">
                      <button type="button" id="ops-con-cal-prev" class="btn btn-outline-dark btn-sm" style="padding:2px 8px;">◀</button>
                      <strong id="ops-con-cal-month" style="min-width:110px; text-align:center; font-size:0.78rem;"></strong>
                      <button type="button" id="ops-con-cal-next" class="btn btn-outline-dark btn-sm" style="padding:2px 8px;">▶</button>
                    </div>
                  </div>
                  <div style="display:flex; gap:8px; flex-wrap:wrap; align-items:center; margin-bottom:6px; font-size:0.7rem;">
                    <span style="display:inline-flex;align-items:center;gap:4px;"><span style="width:9px;height:9px;border-radius:2px;background:#be123c;display:inline-block;"></span>Selected</span>
                    <span style="display:inline-flex;align-items:center;gap:4px;"><span style="width:9px;height:9px;border-radius:2px;background:#dcfce7;border:1px solid #86efac;display:inline-block;"></span>Available</span>
                    <span style="display:inline-flex;align-items:center;gap:4px;"><span style="width:9px;height:9px;border-radius:2px;background:#fee2e2;border:1px solid #fca5a5;display:inline-block;"></span>Blocked</span>
                  </div>
                  <div id="ops-con-cal-grid" style="display:grid; grid-template-columns:repeat(7, 1fr); gap:3px; margin-bottom:8px;"></div>
                  <div style="display:grid; grid-template-columns:1fr 1fr auto; gap:6px; align-items:end;">
                    <div>
                      <label class="form-label" style="font-size:0.7rem; margin-bottom:2px;">From</label>
                      <input type="date" id="ops-con-start" class="form-control" style="padding:5px 7px; font-size:0.78rem;">
                    </div>
                    <div>
                      <label class="form-label" style="font-size:0.7rem; margin-bottom:2px;">To</label>
                      <input type="date" id="ops-con-end" class="form-control" style="padding:5px 7px; font-size:0.78rem;">
                    </div>
                    <button type="button" id="ops-con-apply-range" class="btn btn-outline-dark btn-sm" style="padding:6px 10px; font-size:0.74rem;">Apply</button>
                  </div>
                  <input type="hidden" id="ops-con-selected-dates" name="selectedShootingDates">
                  <input id="ops-con-shooting-summary" name="shootingDates" type="hidden">
                  <div id="ops-con-selected-label" style="margin-top:6px; font-size:0.74rem; color:#0f172a; font-weight:600;">No shooting dates selected yet — click dates on the calendar above.</div>
                </div>
                <div>
                  <label class="form-label">Working Conditions</label>
                  <textarea name="workingConditions" class="form-textarea" rows="2" placeholder="Call-sheet hours, travel, safety terms..."></textarea>
                </div>
                <div>
                  <label class="form-label">Attach Agreement PDF (Optional)</label>
                  <input type="file" name="document" class="form-control" accept=".pdf,.doc,.docx,image/*">
                </div>
                <button type="submit" class="btn btn-primary">Create Contract</button>
              </form>
            </div>
            <div class="card" style="padding:20px;">
              <h3 style="margin-bottom:12px;">Managed Contracts (${contracts.length})</h3>
              ${contracts.map(c => `
                <div style="padding:14px; border:1px solid var(--border-light); border-radius:14px; margin-bottom:10px;">
                  <div style="display:flex; justify-content:space-between; align-items:center; gap:8px; flex-wrap:wrap;">
                    <strong>${EW.esc(c.contractTitle)}</strong>
                    <span class="badge ${opBadge(c.contractStatus)}">${EW.esc(c.contractStatus)}</span>
                  </div>
                  <div style="font-size:0.82rem; color:var(--text-muted); margin:4px 0;">
                    ${EW.esc(c.artistName)} · ${EW.esc(c.projectTitle)} · Fee: <strong style="color:var(--crimson-dark);">${EW.formatInr(c.compensationAmount)}</strong>
                  </div>
                  <div style="font-size:0.78rem; color:var(--text-body); margin-bottom:4px;">Terms: ${EW.esc(c.paymentTerms)}${c.shootingDates ? ` · Dates: ${EW.esc(c.shootingDates)}` : ''}</div>
                  ${c.workingConditions ? `<div style="font-size:0.76rem; color:var(--text-muted); margin-bottom:4px;">Conditions: ${EW.esc(c.workingConditions)}</div>` : ''}
                  ${c.actorSignatureName ? `<div style="font-size:0.76rem; color:#0D7F44; font-weight:700; margin-bottom:6px;">✍ Signed by ${EW.esc(c.actorSignatureName)} (${EW.esc(String(c.actorSignedAt || '').replace('T', ' ').slice(0, 16))})</div>` : ''}
                  ${c.actorSignatureData ? `<div style="margin-bottom:8px;"><img src="${EW.esc(c.actorSignatureData)}" alt="Artist digital signature" style="max-height:48px; border:1px solid #e2e8f0; border-radius:6px; background:#fff; padding:4px;"></div>` : ''}
                  <div style="display:flex; gap:8px; flex-wrap:wrap;">
                    <button type="button" class="btn btn-outline-dark btn-sm" onclick="EW_OPS.downloadContractPdf(${c.id})">⬇ Download PDF</button>
                    ${c.documentPath ? `<a href="${EW.esc(c.documentPath)}" target="_blank" class="btn btn-outline-dark btn-sm">Document ↗</a>` : ''}
                    <select class="form-select" style="width:140px; padding:4px 8px; font-size:0.78rem;" onchange="EW_OPS.updateContractStatus(${c.id}, this.value)">
                      ${['DRAFT', 'SENT', 'SIGNED', 'ACTIVE', 'COMPLETED', 'TERMINATED'].map(st => `<option ${c.contractStatus === st ? 'selected' : ''}>${st}</option>`).join('')}
                    </select>
                    <button type="button" class="btn btn-outline-dark btn-sm" style="color:#9B1C1C;" onclick="EW_OPS.deleteContract(${c.id})">Delete</button>
                  </div>
                </div>`).join('') || '<p style="color:var(--text-muted);">No contracts issued yet.</p>'}
              <h3 style="margin:18px 0 12px;">Role Offers Tracker (${offers.length})</h3>
              ${offers.map(o => `
                <div style="padding:12px; border:1px solid var(--border-light); border-radius:12px; margin-bottom:8px;">
                  <div style="display:flex; justify-content:space-between; align-items:center; gap:8px; flex-wrap:wrap;">
                    <strong>${EW.esc(o.artistName)} — ${EW.esc(o.roleName)}</strong>
                    <span class="badge ${opBadge(o.status)}">${EW.esc(o.status)}</span>
                  </div>
                  <div style="font-size:0.78rem; color:var(--text-muted); margin-top:4px;">
                    ${EW.esc(o.projectTitle)} · ${EW.formatInr(o.remuneration)} (${EW.esc(o.remunerationBasis)}) · Shoot: ${EW.esc(o.shootingDates || 'TBD')}
                    ${o.contractStatus ? ` · Contract: <strong>${EW.esc(o.contractStatus)}</strong>` : ''}
                  </div>
                  ${o.actorNote ? `<div style="font-size:0.76rem; color:var(--text-body); margin-top:4px;">Actor Note: "${EW.esc(o.actorNote)}"</div>` : ''}
                </div>`).join('') || '<p style="color:var(--text-muted);">No role offers sent yet. Send one from Selection Pipeline or Applications.</p>'}
            </div>
          </div>
        ` : `
          <div style="display:grid; grid-template-columns:0.95fr 1.5fr; gap:20px; align-items:start;">
            <div class="card" style="padding:20px;">
              <h3 style="margin-bottom:12px;">+ Log Payment / Expense</h3>
              <form id="ops-expense-form" style="display:flex; flex-direction:column; gap:10px;">
                <div>
                  <label class="form-label">Expense Title *</label>
                  <input name="title" class="form-control" required placeholder="e.g. Callback Audition Hall Booking">
                </div>
                <div style="display:grid; grid-template-columns:1fr 1fr; gap:8px;">
                  <div>
                    <label class="form-label">Category</label>
                    <select name="category" class="form-select">
                      <option value="ARTIST_FEE">Artist Fee</option>
                      <option value="AUDITION_VENUE">Audition Venue</option>
                      <option value="TRAVEL_FOOD">Travel &amp; Food</option>
                      <option value="PROMOTION">Promotion</option>
                      <option value="CREW_MISC">Crew / Misc</option>
                    </select>
                  </div>
                  <div>
                    <label class="form-label">Amount (₹) *</label>
                    <input type="number" name="amountInr" class="form-control" min="1" step="0.01" required value="15000">
                  </div>
                </div>
                <div style="display:grid; grid-template-columns:1fr 1fr; gap:8px;">
                  <div>
                    <label class="form-label">Project</label>
                    <select name="projectId" class="form-select">
                      <option value="">General Studio</option>
                      ${(expData.projects || []).map(p => `<option value="${p.id}">${EW.esc(p.projectTitle)}</option>`).join('')}
                    </select>
                  </div>
                  <div>
                    <label class="form-label">Artist (Optional)</label>
                    <select name="artistId" class="form-select">
                      <option value="">General / Non-Artist</option>
                      ${(expData.artists || []).map(a => `<option value="${a.id}">${EW.esc(a.fullName)} (${EW.esc(a.category)})</option>`).join('')}
                    </select>
                  </div>
                </div>
                <div style="display:grid; grid-template-columns:1fr 1fr; gap:8px;">
                  <div>
                    <label class="form-label">Status</label>
                    <select name="paymentStatus" class="form-select">
                      <option value="PENDING">PENDING</option>
                      <option value="ADVANCE_PAID">ADVANCE PAID</option>
                      <option value="PARTIALLY_PAID">PARTIALLY PAID</option>
                      <option value="PAID">PAID (Full)</option>
                      <option value="REIMBURSED">REIMBURSED</option>
                    </select>
                  </div>
                  <div>
                    <label class="form-label">Payment Method</label>
                    <select name="paymentMethod" class="form-select">
                      <option value="RAZORPAY">Razorpay Online</option><option>UPI</option><option>NEFT</option><option>Bank Transfer</option><option>Card</option>
                    </select>
                  </div>
                </div>
                <button type="submit" class="btn btn-primary">Pay via Razorpay →</button>
              </form>
            </div>
            <div class="card" style="padding:20px; overflow-x:auto;">
              <h3 style="margin-bottom:12px;">Expense Ledger</h3>
              <table class="ew-table">
                <thead><tr><th>Date</th><th>Title &amp; Category</th><th>Project</th><th>Amount</th><th>Status</th><th>Action</th></tr></thead>
                <tbody>
                  ${expenses.map(e => `
                    <tr>
                      <td class="mono">${EW.esc(e.expenseDate)}</td>
                      <td><strong>${EW.esc(e.title)}</strong><div style="font-size:0.74rem; color:var(--text-muted);">${EW.esc(e.category)} · ${EW.esc(e.paymentMethod)}</div></td>
                      <td>${EW.esc(e.projectTitle)}</td>
                      <td class="mono"><strong>${EW.formatInr(e.amountInr)}</strong></td>
                      <td><span class="badge ${opBadge(e.paymentStatus)}">${EW.esc(e.paymentStatus)}</span></td>
                      <td>
                        <div style="display:flex; gap:6px;">
                          ${e.paymentStatus === 'PENDING' ? `<button type="button" class="btn btn-primary btn-sm" onclick="EW_OPS.payExpenseRazorpay(${e.id}, ${Number(e.amountInr || 0)}, '${EW.esc(e.title)}', this)">Pay via Razorpay</button>` : ''}
                          <button type="button" class="btn btn-outline-dark btn-sm" style="color:#9B1C1C;" onclick="EW_OPS.deleteExpense(${e.id})">🗑</button>
                        </div>
                      </td>
                    </tr>`).join('') || '<tr><td colspan="6" style="text-align:center; color:var(--text-muted);">No expenses recorded yet.</td></tr>'}
                </tbody>
              </table>
            </div>
          </div>
        `}`;

      const conForm = document.getElementById('ops-contract-form');
      if (conForm) {
        let conCalMonthOffset = 0;
        let conAvailMap = new Map();
        const conSelectedSet = new Set();
        const conArtistSel = document.getElementById('ops-contract-artist-select');
        const conStartIn = document.getElementById('ops-con-start');
        const conEndIn = document.getElementById('ops-con-end');
        const conHiddenSel = document.getElementById('ops-con-selected-dates');
        const conHiddenSummary = document.getElementById('ops-con-shooting-summary');
        const conSummaryLabel = document.getElementById('ops-con-selected-label');

        const syncConSelected = () => {
          const sorted = Array.from(conSelectedSet).sort();
          if (conHiddenSel) conHiddenSel.value = sorted.join(',');
          if (sorted.length) {
            if (conStartIn) conStartIn.value = sorted[0];
            if (conEndIn) conEndIn.value = sorted[sorted.length - 1];
            const txt = sorted.length <= 4 ? sorted.join(', ') : `${sorted[0]} to ${sorted[sorted.length - 1]} (${sorted.length} dates)`;
            if (conHiddenSummary) conHiddenSummary.value = txt;
            if (conSummaryLabel) conSummaryLabel.textContent = `Selected (${sorted.length} day${sorted.length === 1 ? '' : 's'}): ${txt}`;
          } else {
            if (conHiddenSummary) conHiddenSummary.value = '';
            if (conSummaryLabel) conSummaryLabel.textContent = 'No shooting dates selected yet — click dates on the calendar above.';
          }
        };

        const renderConCalendar = () => {
          const base = new Date();
          base.setDate(1);
          base.setMonth(base.getMonth() + conCalMonthOffset);
          const y = base.getFullYear();
          const m = base.getMonth();
          const monthEl = document.getElementById('ops-con-cal-month');
          if (monthEl) monthEl.textContent = base.toLocaleString('en-IN', { month: 'long', year: 'numeric' });
          const grid = document.getElementById('ops-con-cal-grid');
          if (!grid) return;
          const todayIso = new Date().toISOString().slice(0, 10);
          const firstDay = new Date(y, m, 1).getDay();
          const daysInMonth = new Date(y, m + 1, 0).getDate();
          let html = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']
            .map((w) => `<div style="text-align:center;font-size:0.66rem;font-weight:700;color:#64748b;padding:2px 0;">${w}</div>`).join('');
          for (let i = 0; i < firstDay; i++) html += '<div></div>';
          for (let d = 1; d <= daysInMonth; d++) {
            const iso = `${y}-${String(m + 1).padStart(2, '0')}-${String(d).padStart(2, '0')}`;
            const av = conAvailMap.get(iso);
            const isBlocked = av && av.status !== 'AVAILABLE';
            const isAvail = av && av.status === 'AVAILABLE';
            const isSel = conSelectedSet.has(iso);
            const isPast = iso < todayIso;
            let bg = '#ffffff', color = '#0f172a', border = '#cbd5e1', cursor = 'pointer';
            if (isBlocked) { bg = '#fee2e2'; color = '#991b1b'; border = '#fca5a5'; cursor = 'not-allowed'; }
            else if (isSel) { bg = '#be123c'; color = '#ffffff'; border = '#9f1239'; }
            else if (isAvail) { bg = '#dcfce7'; color = '#166534'; border = '#86efac'; }
            else if (isPast) { bg = '#f1f5f9'; color = '#94a3b8'; border = '#e2e8f0'; cursor = 'not-allowed'; }
            const tip = isBlocked ? `Blocked: ${av.note || 'Busy'}` : (isAvail ? 'Artist marked Available' : 'Click to select');
            html += `<button type="button" class="ops-con-cal-day" data-iso="${iso}" ${isBlocked || isPast ? 'disabled' : ''} title="${EW.esc(tip)}" style="padding:5px 2px;border-radius:6px;border:1px solid ${border};background:${bg};color:${color};font-size:0.74rem;font-weight:700;cursor:${cursor};">${d}</button>`;
          }
          grid.innerHTML = html;
          grid.querySelectorAll('.ops-con-cal-day:not([disabled])').forEach((btn) => {
            btn.addEventListener('click', () => {
              const iso = btn.dataset.iso;
              if (conSelectedSet.has(iso)) conSelectedSet.delete(iso);
              else conSelectedSet.add(iso);
              syncConSelected();
              renderConCalendar();
            });
          });
        };

        const loadArtistCalForContract = async (artistId) => {
          conSelectedSet.clear();
          conAvailMap = new Map();
          if (artistId) {
            try {
              const res = await EW.api(`/api/dashboard/ops/artists/${artistId}/availability`);
              conAvailMap = new Map((res.availability || []).map((a) => [a.date, a]));
            } catch (_) {}
          }
          syncConSelected();
          renderConCalendar();
        };

        conArtistSel?.addEventListener('change', () => loadArtistCalForContract(conArtistSel.value));
        document.getElementById('ops-con-cal-prev')?.addEventListener('click', () => { conCalMonthOffset -= 1; renderConCalendar(); });
        document.getElementById('ops-con-cal-next')?.addEventListener('click', () => { conCalMonthOffset += 1; renderConCalendar(); });
        document.getElementById('ops-con-apply-range')?.addEventListener('click', () => {
          const s = conStartIn?.value || '';
          const e = conEndIn?.value || s;
          if (!s) return EW.toast('Pick a start date first', 'error');
          const endLim = e >= s ? e : s;
          let cur = new Date(`${s}T00:00:00`);
          const endD = new Date(`${endLim}T00:00:00`);
          let guard = 0, skipped = 0;
          while (cur <= endD && guard < 90) {
            const iso = cur.toISOString().slice(0, 10);
            const av = conAvailMap.get(iso);
            if (av && av.status !== 'AVAILABLE') skipped += 1;
            else conSelectedSet.add(iso);
            cur.setDate(cur.getDate() + 1);
            guard++;
          }
          if (skipped > 0) EW.toast(`Skipped ${skipped} already-blocked artist date(s).`);
          syncConSelected();
          renderConCalendar();
        });

        loadArtistCalForContract(conArtistSel?.value);

        conForm.addEventListener('submit', async (ev) => {
          ev.preventDefault();
          if (!conSelectedSet.size) {
            return EW.toast('Please select at least one available shooting date on the artist calendar.', 'error');
          }
          try {
            const fd = new FormData(ev.target);
            await EW.api('/api/dashboard/ops/contracts', { method: 'POST', body: fd });
            EW.toast('Contract saved!');
            if (window.refreshDashboardOverview) await window.refreshDashboardOverview();
            renderContractsAndExpenses();
          } catch (err) { EW.toast(err.message, 'error'); }
        });
      }
      const expForm = document.getElementById('ops-expense-form');
      if (expForm) {
        bindExpenseRazorpaySync(expForm, 'Record Expense', true);
        expForm.addEventListener('submit', async (ev) => {
          ev.preventDefault();
          try {
            const fd = new FormData(ev.target);
            const ok = await submitExpenseWithOptionalRazorpay(Object.fromEntries(fd.entries()));
            if (!ok) return;
            renderContractsAndExpenses();
          } catch (err) { EW.toast(err.message, 'error'); }
        });
      }
    } catch (err) {
      EW.toast(err.message, 'error');
      document.getElementById('dash-view').innerHTML = emptyState('Unable to Load Contracts & Expenses', err.message);
    }
  }

  function downloadContractPdf(id) {
    const c = (finState.contracts || []).find((x) => String(x.id) === String(id));
    if (!c) return EW.toast('Contract details not found.', 'error');
    const payload = {
      source: 'MOVIE',
      sourceLabel: '🎬 Movie / Casting Agreement',
      id: c.id,
      title: c.contractTitle || 'Artist Agreement',
      subtitle: `${c.artistName || 'Artist'} — ${c.projectTitle || 'Casting Project'}`,
      companyName: c.companyName || 'Casting Production',
      projectTitle: c.projectTitle || 'Casting Project',
      roleName: c.roleName || 'Artist',
      paymentTerms: c.paymentTerms || 'Standard terms',
      shootingDates: c.shootingDates || (c.startDate ? `${c.startDate}${c.endDate ? ' to ' + c.endDate : ''}` : 'TBD'),
      amount: c.compensationAmount,
      conditions: c.workingConditions || c.notes || '',
      signedBy: c.actorSignatureName || '',
      signedData: c.actorSignatureData || '',
      actorSignedAt: c.actorSignedAt || '',
      status: c.contractStatus || 'SENT'
    };
    if (window.EWInvoicePdf?.downloadSignedContract) {
      window.EWInvoicePdf.downloadSignedContract(payload);
    } else {
      window.print();
    }
  }

  function setFinTab(tab) { finState.subTab = tab; renderContractsAndExpenses(); }
  async function updateContractStatus(id, contractStatus) {
    try {
      await EW.api(`/api/dashboard/ops/contracts/${id}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ contractStatus })
      });
      EW.toast(contractStatus === 'SENT' ? 'Contract sent to professional!' : `Contract marked ${contractStatus}`);
      if (window.refreshDashboardOverview) await window.refreshDashboardOverview();
      renderContractsAndExpenses();
    } catch (err) { EW.toast(err.message, 'error'); }
  }
  async function deleteContract(id) {
    if (!confirm('Delete this contract?')) return;
    try {
      await EW.api(`/api/dashboard/ops/contracts/${id}`, { method: 'DELETE' });
      EW.toast('Contract deleted');
      if (window.refreshDashboardOverview) await window.refreshDashboardOverview();
      renderContractsAndExpenses();
    } catch (err) { EW.toast(err.message, 'error'); }
  }
  function bindExpenseRazorpaySync(formEl, defaultSubmitLabel, allowReimbursed = false) {
    if (!formEl) return;
    const methodSel = formEl.querySelector('[name="paymentMethod"]');
    const statusSel = formEl.querySelector('[name="paymentStatus"]');
    const submitBtn = formEl.querySelector('button[type="submit"]');
    if (!methodSel || !statusSel) return;

    const sync = () => {
      const isRzp = String(methodSel.value || '').toUpperCase() === 'RAZORPAY';
      const prevVal = statusSel.value;
      if (isRzp) {
        statusSel.innerHTML = `
          <option value="PAY_NOW">Pay Now via Razorpay Checkout</option>
          <option value="PENDING">Pending (Pay via Razorpay later)</option>`;
        statusSel.value = prevVal === 'PENDING' ? 'PENDING' : 'PAY_NOW';
      } else {
        statusSel.innerHTML = `
          <option value="PAID">Mark Paid (Offline Transfer)</option>
          <option value="PENDING">Pending (Pay via Razorpay later)</option>
          ${allowReimbursed ? '<option value="REIMBURSED">Reimbursed</option>' : ''}`;
        if (['PAID', 'PENDING', 'REIMBURSED'].includes(prevVal) && !(prevVal === 'REIMBURSED' && !allowReimbursed)) {
          statusSel.value = prevVal;
        } else {
          statusSel.value = allowReimbursed ? 'PENDING' : 'PAID';
        }
      }
      if (submitBtn) {
        submitBtn.textContent = (isRzp && statusSel.value === 'PAY_NOW')
          ? 'Pay via Razorpay →'
          : defaultSubmitLabel;
      }
    };

    methodSel.addEventListener('change', sync);
    statusSel.addEventListener('change', () => {
      if (submitBtn) {
        const isRzp = String(methodSel.value || '').toUpperCase() === 'RAZORPAY';
        submitBtn.textContent = (isRzp && statusSel.value === 'PAY_NOW')
          ? 'Pay via Razorpay →'
          : defaultSubmitLabel;
      }
    });
    sync();
  }

  async function payExpenseRazorpay(id, amountInr, title, buttonEl, targetStatus = 'PAID', extraMeta = {}) {
    try {
      const amt = Number(amountInr || 0);
      if (!Number.isFinite(amt) || amt < 1) {
        EW.toast('Payment amount must be at least ₹1 to pay via Razorpay.', 'error');
        return;
      }
      if (!window.EWRazorpay) {
        throw new Error('Razorpay Checkout utility is not loaded.');
      }
      const safeButtonEl = (buttonEl && buttonEl !== document.body && buttonEl !== document.documentElement && buttonEl.tagName !== 'BODY')
        ? buttonEl
        : null;
      await window.EWRazorpay.checkout({
        amount: amt,
        currency: 'INR',
        receipt: `cast_exp_${id}`,
        description: `Production Expense: ${title || 'Payout'}`,
        buttonEl: safeButtonEl,
        metadata: {
          moduleType: 'CASTING_EXPENSE',
          expenseId: id,
          targetStatus: targetStatus || 'PAID',
          ...extraMeta
        }
      });
      EW.toast('Expense paid & verified via Razorpay!');
      if (window.refreshDashboardOverview) await window.refreshDashboardOverview();
      if (document.querySelector('.side-link.active')?.dataset?.sec === 'my-cast-actors') {
        await renderMyCastActorsHub();
      } else {
        renderContractsAndExpenses();
      }
    } catch (err) {
      if (err && err.cancelled) {
        EW.toast('Razorpay payment cancelled. Entry kept as PENDING — click Pay Now to retry.', 'info');
        return;
      }
      EW.toast(err.message, 'error');
    }
  }
  async function markExpensePaid(id) {
    try {
      await EW.api(`/api/dashboard/ops/expenses/${id}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ paymentStatus: 'PAID' })
      });
      EW.toast('Expense marked Paid!');
      if (document.querySelector('.side-link.active')?.dataset?.sec === 'my-cast-actors') {
        await renderMyCastActorsHub();
      } else {
        renderContractsAndExpenses();
      }
    } catch (err) { EW.toast(err.message, 'error'); }
  }
  async function deleteExpense(id) {
    if (!confirm('Delete this expense entry?')) return;
    try {
      await EW.api(`/api/dashboard/ops/expenses/${id}`, { method: 'DELETE' });
      EW.toast('Expense removed');
      renderContractsAndExpenses();
    } catch (err) { EW.toast(err.message, 'error'); }
  }

  let castHubState = { projectId: '', stage: 'ALL', professionalType: 'ALL', q: '', tab: 'actors' };

  async function renderMyCastActorsHub(initialTab) {
    if (initialTab === 'agreements' || initialTab === 'actors') {
      castHubState.tab = initialTab;
    }
    if (castHubState.tab === 'agreements') {
      await renderContractsAndExpenses();
      const root = document.getElementById('dash-view');
      if (root) {
        const tabsBar = `
          <div class="card" style="padding:12px 18px; margin-bottom:16px; display:flex; align-items:center; justify-content:space-between; flex-wrap:wrap; gap:10px;">
            <strong>My Actors — Unified Actors &amp; Artist Agreements</strong>
            <div style="display:flex; gap:8px; flex-wrap:wrap;">
              <button type="button" class="btn btn-outline-dark btn-sm" onclick="EW_OPS.setCastHubTab('actors')">👥 My Actors</button>
              <button type="button" class="btn btn-primary btn-sm" onclick="EW_OPS.setCastHubTab('agreements')">📄 Artist Agreements</button>
            </div>
          </div>`;
        root.innerHTML = tabsBar + root.innerHTML;
      }
      return;
    }
    showLoading('Loading your actors dossier, contracts & payment ledger...');
    try {
      const qs = new URLSearchParams({ stage: castHubState.stage, professionalType: castHubState.professionalType || 'ALL', q: castHubState.q });
      if (castHubState.projectId) qs.set('projectId', castHubState.projectId);
      const data = await EW.api(`/api/dashboard/ops/cast-actors-hub?${qs}`);
      const actors = data.actors || [];
      const sum = data.summary || {};

      document.getElementById('dash-view').innerHTML = `
        <div class="card" style="padding:12px 18px; margin-bottom:16px; display:flex; align-items:center; justify-content:space-between; flex-wrap:wrap; gap:10px;">
          <strong>My Actors — Unified Actors &amp; Artist Agreements</strong>
          <div style="display:flex; gap:8px; flex-wrap:wrap;">
            <button type="button" class="btn btn-primary btn-sm" onclick="EW_OPS.setCastHubTab('actors')">👥 My Actors</button>
            <button type="button" class="btn btn-outline-dark btn-sm" onclick="EW_OPS.setCastHubTab('agreements')">📄 Artist Agreements</button>
          </div>
        </div>
        <div class="dash-page-head">
          <div>
            <h2>My Actors — Profiles, Agreements &amp; Payments</h2>
            <p class="dash-sub">Complete sub-dashboard for every actor across your movies: audition scores, role offers, signed agreements, shoot schedules &amp; full payment history.</p>
          </div>
          <div style="display:flex; gap:8px; flex-wrap:wrap;">
            <button type="button" class="btn btn-outline-dark btn-sm" onclick="switchSection('auditions')">🎥 Auditions</button>
            <button type="button" class="btn btn-dark btn-sm" onclick="EW_OPS.setCastHubTab('agreements')">📄 Artist Agreements</button>
          </div>
        </div>

        <div class="kpi-grid" style="grid-template-columns:repeat(5, 1fr); margin-bottom:20px;">
          <div class="kpi-card"><div class="kpi-label">Total Studio Actors</div><div class="kpi-val mono">${sum.totalActors || 0}</div></div>
          <div class="kpi-card"><div class="kpi-label">Selected / Pipeline</div><div class="kpi-val mono" style="color:var(--crimson);">${sum.selectedCount || 0}</div></div>
          <div class="kpi-card"><div class="kpi-label">Confirmed (Signed)</div><div class="kpi-val mono" style="color:#0D7F44;">${sum.confirmedCount || 0}</div></div>
          <div class="kpi-card"><div class="kpi-label">Total Paid to Actors</div><div class="kpi-val mono" style="color:#0D7F44;">${EW.formatInr(sum.totalPaidInr || 0)}</div></div>
          <div class="kpi-card"><div class="kpi-label">Pending Actor Payouts</div><div class="kpi-val mono" style="color:#B45309;">${EW.formatInr(sum.totalPendingInr || 0)}</div></div>
        </div>

        <div style="display:flex; justify-content:flex-end; margin-bottom:10px;">
          <button type="button" class="btn btn-outline-dark btn-sm"
            onclick="const p=document.getElementById('cast-hub-filter-panel');const open=p.style.display==='none';p.style.display=open?'flex':'none';this.textContent=open?'Hide Filter ▲':'Filter ▼';">Filter ▼</button>
        </div>
        <div id="cast-hub-filter-panel" class="card" style="display:none; padding:14px 18px; margin-bottom:18px; gap:10px; flex-wrap:wrap; align-items:center;">
          <input class="form-control" style="max-width:240px;" placeholder="Search actor, influencer, role..." value="${EW.esc(castHubState.q)}" onchange="EW_OPS.setCastHubFilter('q', this.value)">
          <select class="form-select" style="width:190px;" onchange="EW_OPS.setCastHubFilter('professionalType', this.value)">
            <option value="ALL" ${castHubState.professionalType === 'ALL' ? 'selected' : ''}>All (Actor &amp; Influencer)</option>
            <option value="ACTOR" ${castHubState.professionalType === 'ACTOR' ? 'selected' : ''}>Actors Only</option>
            <option value="INFLUENCER" ${castHubState.professionalType === 'INFLUENCER' ? 'selected' : ''}>Influencers Only</option>
          </select>
          <select class="form-select" style="width:220px;" onchange="EW_OPS.setCastHubFilter('projectId', this.value)">
            <option value="">All Movie Projects</option>
            ${(data.projects || []).map(p => `<option value="${p.id}" ${String(castHubState.projectId) === String(p.id) ? 'selected' : ''}>${EW.esc(p.projectTitle)}</option>`).join('')}
          </select>
          <select class="form-select" style="width:190px;" onchange="EW_OPS.setCastHubFilter('stage', this.value)">
            ${['ALL', 'CONFIRMED', 'OFFER_ACCEPTED', 'OFFER_SENT', 'SELECTED', 'AUDITION_COMPLETED', 'SHORTLISTED', 'BACKUP', 'REJECTED'].map(s =>
              `<option value="${s}" ${castHubState.stage === s ? 'selected' : ''}>Stage: ${s.replace(/_/g, ' ')}</option>`).join('')}
          </select>
          <button type="button" class="btn btn-outline-dark btn-sm" onclick="EW_OPS.setCastHubFilter('reset', '')">Reset</button>
        </div>

        ${actors.length ? `<div style="display:grid; gap:16px;">${actors.map(a => `
          <div class="card" style="padding:20px;">
            <div style="display:grid; grid-template-columns:1.35fr 1.15fr 1fr; gap:18px; align-items:start;">
              <div>
                <div style="display:flex; gap:14px; align-items:flex-start;">
                  <img src="${EW.safeImg(a.avatarUrl, a.fullName)}" style="width:72px; height:72px; border-radius:16px; object-fit:cover;">
                  <div style="min-width:0;">
                    <div style="display:flex; gap:6px; align-items:center; flex-wrap:wrap; margin-bottom:4px;">
                      <strong style="font-size:1.08rem; color:var(--crimson-dark); cursor:pointer;" onclick="viewArtistPortfolio(${a.artistId})">${EW.esc(a.fullName)}</strong>
                      <span class="badge badge-neutral" style="background:${a.professionalType === 'INFLUENCER' ? '#EDE9FE' : '#F1F5F9'}; color:${a.professionalType === 'INFLUENCER' ? '#6D28D9' : '#334155'};">${a.professionalType === 'INFLUENCER' ? 'Influencer' : 'Actor'}</span>
                      ${a.profileVerified ? '<span class="badge badge-approved">✓ Verified</span>' : ''}
                      <span class="badge ${opBadge(a.pipelineStage)}">${EW.esc(a.pipelineStage)}</span>
                      ${a.backupCandidate ? '<span class="badge badge-pending">BACKUP</span>' : ''}
                    </div>
                    <div style="font-size:0.84rem; font-weight:700; color:var(--text-dark);">
                      ${EW.esc(a.projectTitle)} · Role: <span style="color:var(--crimson);">${EW.esc(a.roleName || a.category)}</span>
                    </div>
                    <div style="font-size:0.8rem; color:var(--text-muted); margin-top:3px;">
                      ${EW.esc(a.category)} · ${a.age || '—'} yrs · ${EW.esc(a.city || 'India')} · ${EW.esc(a.expertise || 'Actor')}
                    </div>
                    <div style="font-size:0.78rem; color:var(--text-body); margin-top:4px;">
                      <strong>Languages:</strong> ${EW.esc(a.languages || '—')} · <strong>Agency:</strong> ${EW.esc(a.agencyName || 'Independent')}
                    </div>
                    <div style="font-size:0.78rem; color:var(--text-body); margin-top:2px;">
                      <strong>Contact:</strong> <span class="mono">${EW.esc(a.email || '—')}</span> · <span class="mono">${EW.esc(a.phone || '—')}</span>
                    </div>
                    ${a.skills ? `<div style="font-size:0.76rem; color:var(--text-muted); margin-top:3px;"><strong>Skills:</strong> ${EW.esc(a.skills)}</div>` : ''}
                  </div>
                </div>
              </div>

              <div style="background:var(--bg-ivory); padding:12px 14px; border-radius:12px; border:1px solid var(--border-light); font-size:0.81rem;">
                <div style="font-weight:800; color:var(--text-dark); margin-bottom:6px;">Audition, Offer &amp; Contract</div>
                <div><strong>Audition:</strong> ${a.auditionStatus ? `<span class="badge ${opBadge(a.auditionStatus)}">${EW.esc(a.auditionStatus)}</span> ${EW.esc(a.auditionDate || '')}` : 'Not scheduled yet'} ${a.auditionRating ? `· ${stars(a.auditionRating)}` : ''}</div>
                ${a.auditionFeedback ? `<div style="color:var(--text-muted); margin-top:3px;">Panel Note: "${EW.esc(a.auditionFeedback)}"</div>` : ''}
                <div style="margin-top:6px;"><strong>Role Offer:</strong> ${a.offerStatus ? `<span class="badge ${opBadge(a.offerStatus)}">${EW.esc(a.offerStatus)}</span> (${EW.formatInr(a.remuneration || 0)} ${EW.esc(a.remunerationBasis || '')})` : 'No offer sent yet'}</div>
                ${a.shootingDates ? `<div style="margin-top:3px;"><strong>Shoot Dates:</strong> ${EW.esc(a.shootingDates)}</div>` : ''}
                ${a.workingConditions ? `<div style="color:var(--text-muted); margin-top:2px;"><strong>Terms:</strong> ${EW.esc(a.workingConditions)}</div>` : ''}
                <div style="margin-top:6px;"><strong>Agreement:</strong> ${a.contractTitle ? `${EW.esc(a.contractTitle)} <span class="badge ${opBadge(a.contractStatus)}">${EW.esc(a.contractStatus)}</span>` : 'Pending contract'}</div>
                ${a.actorSignatureName ? `<div style="color:#0D7F44; font-weight:700; margin-top:2px;">✍ Signed by ${EW.esc(a.actorSignatureName)} (${EW.esc(String(a.actorSignedAt || '').replace('T', ' ').slice(0, 16))})</div>` : ''}
                ${(a.shootSchedules || []).length ? `<div style="margin-top:6px;"><strong>Call Sheets:</strong> ${(a.shootSchedules || []).map(s => `<span class="badge badge-neutral">${EW.esc(s.scheduleDate)} · ${EW.esc(s.sceneTitle)}</span>`).join(' ')}</div>` : ''}
              </div>

              <div style="background:#FFF; padding:12px 14px; border-radius:12px; border:1px solid var(--border-light); font-size:0.81rem;">
                <div style="font-weight:800; color:var(--text-dark); margin-bottom:6px;">Payments &amp; Compensation Ledger</div>
                <div style="display:grid; grid-template-columns:repeat(3, 1fr); gap:6px; text-align:center; margin-bottom:8px;">
                  <div style="background:var(--bg-ivory); padding:6px; border-radius:8px;"><div style="font-size:0.68rem; color:var(--text-muted);">CONTRACT</div><strong class="mono">${EW.formatInr(a.contractedInr || 0)}</strong></div>
                  <div style="background:#ECFDF5; padding:6px; border-radius:8px;"><div style="font-size:0.68rem; color:#065F46;">PAID</div><strong class="mono" style="color:#0D7F44;">${EW.formatInr(a.paidInr || 0)}</strong></div>
                  <div style="background:#FEF3C7; padding:6px; border-radius:8px;"><div style="font-size:0.68rem; color:#92400E;">PENDING</div><strong class="mono" style="color:#B45309;">${EW.formatInr(a.pendingInr || 0)}</strong></div>
                </div>
                ${a.paymentTerms ? `<div style="font-size:0.75rem; color:var(--text-muted); margin-bottom:6px;">Terms: ${EW.esc(a.paymentTerms)}</div>` : ''}
                ${(a.payments || []).length ? (a.payments || []).slice(0, 4).map(p => `
                  <div style="display:flex; justify-content:space-between; align-items:center; gap:6px; padding:5px 0; border-top:1px solid var(--border-light);">
                    <div><strong>${EW.formatInr(p.amountInr)}</strong> · ${EW.esc(p.title)} <span class="badge ${opBadge(p.paymentStatus)}">${EW.esc(p.paymentStatus)}</span></div>
                    ${p.paymentStatus === 'PENDING' ? `<button type="button" class="btn btn-primary btn-sm" style="padding:2px 8px; font-size:0.72rem;" onclick="EW_OPS.payExpenseRazorpay(${p.id}, ${Number(p.amountInr || 0)}, '${EW.esc(p.title)}', this)">Pay Now</button>` : ''}
                  </div>`).join('') : '<div style="font-size:0.76rem; color:var(--text-muted);">No payments logged for this actor yet.</div>'}
              </div>
            </div>

            <div style="display:flex; gap:8px; flex-wrap:wrap; margin-top:14px; padding-top:12px; border-top:1px solid var(--border-light);">
              ${Number(a.pendingInr || 0) === 0 && Number(a.paidInr || 0) > 0
                ? `<span class="badge badge-approved">✓ Fully Paid</span>`
                : `<button type="button" class="btn btn-primary btn-sm" onclick="EW_OPS.openActorPaymentModal(${JSON.stringify({artistId: a.artistId, fullName: a.fullName, projectId: a.projectId, projectTitle: a.projectTitle, contractedInr: a.contractedInr, paidInr: a.paidInr, pendingInr: a.pendingInr}).replace(/"/g, '&quot;')})">${Number(a.paidInr || 0) > 0 && Number(a.pendingInr || 0) > 0 ? `💳 Pay Remaining (${EW.formatInr(a.pendingInr)})` : '💳 Log / Pay Actor Fee'}</button>`}
              ${a.applicationId && a.pipelineStage !== 'SELECTED' && a.pipelineStage !== 'CONFIRMED' ? `<button type="button" class="btn btn-dark btn-sm" onclick="EW_OPS.updatePipelineStatus(${a.applicationId}, 'SELECTED', false).then(() => EW_OPS.renderMyCastActorsHub())">✓ Select Candidate</button>` : ''}
              ${a.applicationId && a.pipelineStage !== 'CONFIRMED' ? `<button type="button" class="btn btn-outline-dark btn-sm" onclick="EW_OPS.openSendOfferModal({applicationId:${a.applicationId}, artistName:'${EW.esc(a.fullName)}', projectTitle:'${EW.esc(a.projectTitle)}', assignedRole:'${EW.esc(a.roleName)}'})">🎁 ${a.offerId ? 'Update Role Offer' : 'Send Role Offer'}</button>` : ''}
              <button type="button" data-ew-connect-artist="${a.artistId}" class="btn btn-outline-dark btn-sm" onclick="window.EWWorkflowChat?.mutualConnect({ artistId: ${a.artistId} }, this)">🤝 Mutual Connect</button>
              <button type="button" class="btn btn-outline-dark btn-sm" onclick="viewArtistPortfolio(${a.artistId})">Full Profile</button>
              ${(a.auditionVideoUrl || a.videoUrl) ? `<button type="button" class="btn btn-outline-dark btn-sm" onclick="playVideoModal('${EW.esc(a.auditionVideoUrl || a.videoUrl)}', '${EW.esc(a.fullName)} — Audition / Reel')">▶ Watch Video</button>` : ''}
              <a href="/api/dashboard/artists/${a.artistId}/portfolio-download" class="btn btn-outline-dark btn-sm">📄 Portfolio PDF</a>
              ${a.contractDocumentPath ? `<a href="${EW.esc(a.contractDocumentPath)}" target="_blank" class="btn btn-outline-dark btn-sm">Contract Doc ↗</a>` : ''}
            </div>
          </div>`).join('')}</div>` : emptyState('No Actors Found in Roster', 'Actors who apply, audition, receive offers, or sign agreements will appear here with complete profile and payment tracking.')}`;
    } catch (err) {
      EW.toast(err.message, 'error');
      document.getElementById('dash-view').innerHTML = emptyState('Unable to Load Actors Hub', err.message);
    }
  }

  function setCastHubTab(tab) {
    castHubState.tab = tab === 'agreements' ? 'agreements' : 'actors';
    renderMyCastActorsHub();
  }

  function setCastHubFilter(key, val) {
    if (key === 'reset') {
      castHubState = { projectId: '', stage: 'ALL', professionalType: 'ALL', q: '', tab: 'actors' };
    } else {
      castHubState[key] = val;
    }
    renderMyCastActorsHub();
  }

  function openActorPaymentModal(actor) {
    const defaultAmt = Number(actor.pendingInr || 25000) > 0 ? Number(actor.pendingInr) : 25000;
    const paidSoFar = Number(actor.paidInr || 0);
    const contracted = Number(actor.contractedInr || 0);
    const remaining = Number(actor.pendingInr || 0);
    const summaryBanner = (contracted > 0 || paidSoFar > 0)
      ? `<div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:10px 12px;margin-bottom:12px;display:grid;grid-template-columns:repeat(3,1fr);gap:8px;text-align:center;font-size:0.8rem;">
          <div><span style="color:var(--text-muted);">Contract</span><br><strong class="mono">${EW.formatInr(contracted)}</strong></div>
          <div><span style="color:#065f46;">Paid</span><br><strong class="mono" style="color:#0d7f44;">${EW.formatInr(paidSoFar)}</strong></div>
          <div><span style="color:#92400e;">Remaining</span><br><strong class="mono" style="color:#b45309;">${EW.formatInr(remaining)}</strong></div>
        </div>`
      : '';
    document.getElementById('am-title').textContent = paidSoFar > 0 && remaining > 0
      ? `Pay Remaining (${EW.formatInr(remaining)}) — ${actor.fullName}`
      : `Pay / Log Actor Fee — ${actor.fullName}`;
    document.getElementById('am-body').innerHTML = `
      ${summaryBanner}
      <form id="ops-actor-pay-form" style="display:grid; grid-template-columns:1fr 1fr; gap:12px;">
        <div style="grid-column:span 2;">
          <label class="form-label">Payment Description *</label>
          <input name="title" class="form-control" required value="Artist Fee — ${EW.esc(actor.fullName)} (${EW.esc(actor.projectTitle || 'Studio')})">
        </div>
        <div>
          <label class="form-label">Amount (₹) *</label>
          <input type="number" name="amountInr" id="ops-actor-amt-input" class="form-control" min="1" ${contracted > 0 ? `max="${remaining}"` : ''} step="0.01" required value="${defaultAmt}" ${contracted > 0 ? 'readonly style="background:#f1f5f9;"' : ''}>
        </div>
        <div>
          <label class="form-label">Category</label>
          <select name="category" class="form-select">
            <option value="ARTIST_FEE">Artist Fee</option>
            <option value="TRAVEL_FOOD">Travel &amp; Accommodation</option>
            <option value="CREW_MISC">Advance / Bonus</option>
          </select>
        </div>
        <div>
          <label class="form-label">Payment Method</label>
          <select name="paymentMethod" class="form-select">
            <option value="RAZORPAY">Razorpay Online</option>
            <option value="UPI">UPI</option>
            <option value="NEFT">NEFT / IMPS</option>
            <option value="Bank Transfer">Bank Transfer</option>
          </select>
        </div>
        <div>
          <label class="form-label">Payment Status</label>
          <select name="paymentStatus" class="form-select">
            <option value="PAID">${paidSoFar > 0 ? `Pay Remaining (${EW.formatInr(remaining)})` : 'PAID (Full Payment)'}</option>
            ${paidSoFar === 0 ? '<option value="ADVANCE_PAID">ADVANCE PAID (Upfront Advance)</option>' : ''}
            <option value="PARTIALLY_PAID">PARTIALLY PAID (Milestone)</option>
            <option value="PENDING">Pending (Pay via Razorpay next)</option>
          </select>
        </div>
        <div id="ops-actor-gst-box" style="grid-column:span 2;background:#faf7f2;border:1px solid #e5ddd3;border-radius:10px;padding:10px 12px;font-size:0.82rem;display:grid;gap:4px;">
          <div style="display:flex;justify-content:space-between;"><span>Base Fee:</span><strong id="ops-actor-gst-base">${EW.formatInr(defaultAmt)}</strong></div>
          <div style="display:flex;justify-content:space-between;"><span>GST (18% on Total ${EW.formatInr(contracted > 0 ? contracted : defaultAmt)}):</span><strong id="ops-actor-gst-tax">${paidSoFar > 0 ? '₹0 (Already Paid)' : EW.formatInr(Number(((contracted > 0 ? contracted : defaultAmt) * 0.18).toFixed(2)))}</strong></div>
          <div style="display:flex;justify-content:space-between;border-top:1px solid #e5ddd3;padding-top:4px;font-size:0.9rem;color:#be123c;"><span>Total Payable (incl. GST):</span><strong id="ops-actor-gst-tot">${EW.formatInr(Number((defaultAmt + (paidSoFar > 0 ? 0 : (contracted > 0 ? contracted : defaultAmt) * 0.18)).toFixed(2)))}</strong></div>
        </div>
        <div style="grid-column:span 2;">
          <label class="form-label">Reference / Notes</label>
          <textarea name="notes" class="form-textarea" rows="2" placeholder="Transaction ID, milestone (e.g. 50% advance), or shoot day reference..."></textarea>
        </div>
        <div style="grid-column:span 2; display:flex; justify-content:flex-end; gap:10px;">
          <button type="button" class="btn btn-outline-dark btn-sm" onclick="closeArtistModal()">Cancel</button>
          <button type="submit" class="btn btn-primary">Pay via Razorpay →</button>
        </div>
      </form>`;
    document.getElementById('artist-modal').classList.add('open');

    const actorAmtEl = document.getElementById('ops-actor-amt-input');
    const actorStEl = document.querySelector('#ops-actor-pay-form select[name="paymentStatus"]');
    const updateActorGst = () => {
      const base = Math.max(0, Number(actorAmtEl?.value || 0));
      const gstBase = contracted > 0 ? contracted : base;
      const gst = paidSoFar > 0 ? 0 : Number((gstBase * 0.18).toFixed(2));
      const tot = Number((base + gst).toFixed(2));
      const bEl = document.getElementById('ops-actor-gst-base');
      const tEl = document.getElementById('ops-actor-gst-tax');
      const totEl = document.getElementById('ops-actor-gst-tot');
      if (bEl) bEl.textContent = EW.formatInr(base);
      if (tEl) tEl.textContent = paidSoFar > 0 ? '₹0 (Already Paid)' : EW.formatInr(gst);
      if (totEl) totEl.textContent = EW.formatInr(tot);
    };
    const syncActorAmt = () => {
      if (!actorAmtEl || !actorStEl || contracted <= 0) { updateActorGst(); return; }
      if (actorStEl.value === 'PAID') {
        actorAmtEl.value = String(remaining);
        actorAmtEl.readOnly = true;
        actorAmtEl.style.background = '#f1f5f9';
      } else {
        actorAmtEl.readOnly = false;
        actorAmtEl.style.background = '';
        if (Number(actorAmtEl.value || 0) > remaining) actorAmtEl.value = String(remaining);
      }
      updateActorGst();
    };
    actorStEl?.addEventListener('change', syncActorAmt);
    actorAmtEl?.addEventListener('input', () => {
      if (contracted > 0 && Number(actorAmtEl.value || 0) > remaining) {
        actorAmtEl.value = String(remaining);
        EW.toast(`Amount cannot exceed remaining balance (${EW.formatInr(remaining)}).`, 'error');
      }
      updateActorGst();
    });

    document.getElementById('ops-actor-pay-form').addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        const fd = new FormData(ev.target);
        const payload = Object.fromEntries(fd.entries());
        payload.artistId = actor.artistId;
        if (actor.projectId) payload.projectId = actor.projectId;
        const basePay = Number(payload.amountInr || 0);
        if (contracted > 0 && basePay > remaining) {
          EW.toast(`Amount (₹${basePay.toLocaleString('en-IN')}) exceeds the remaining contract balance (${EW.formatInr(remaining)}).`, 'error');
          return;
        }
        const desiredStatus = String(payload.paymentStatus || 'PAID').toUpperCase();
        const useRazorpay = String(payload.paymentMethod || '').toUpperCase() === 'RAZORPAY';
        if (useRazorpay) {
          payload.paymentStatus = 'PENDING';
        }
        const created = await EW.api('/api/dashboard/ops/expenses', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify(payload)
        });
        closeArtistModal();
        if (useRazorpay && created && created.id) {
          const gstBase = contracted > 0 ? contracted : basePay;
          const gstTax = paidSoFar > 0 ? 0 : Number((gstBase * 0.18).toFixed(2));
          const gstTotal = Number((basePay + gstTax).toFixed(2));
          await payExpenseRazorpay(
            created.id,
            gstTotal,
            `${payload.title}${gstTax > 0 ? ' (incl. 18% GST)' : ''}`,
            document.body,
            desiredStatus === 'PENDING' ? 'PAID' : desiredStatus,
            { baseAmount: basePay, gstAmount: gstTax }
          );
        } else {
          EW.toast('Actor payment entry recorded!');
        }
        if (window.refreshDashboardOverview) await window.refreshDashboardOverview();
        renderMyCastActorsHub();
      } catch (err) { EW.toast(err.message, 'error'); }
    });
  }

  return {
    opBadge,
    stars,
    renderAuditions,
    filterAuditions,
    renderAuditionRequestsTracker,
    setReqFilter,
    markAuditionCompleted,
    shortlistAndSendToSelection,
    openAssignRoleFromShortlist,
    openScheduleAuditionModal,
    openReviewAuditionModal,
    quickAuditionDecision,
    quickCancelAudition,
    deleteAudition,
    renderMyCastActorsHub,
    setCastHubFilter,
    setCastHubTab,
    openActorPaymentModal,
    renderSelectionPipeline,
    setSelectionProject,
    setSelectionView,
    setSelectionProfType,
    addCompareId,
    removeCompareId,
    addCompareFromDropdown,
    updatePipelineStatus,
    removeFromShortlist,
    openSendToProductionModal,
    openSendOfferModal,
    renderMessages,
    filterMessages,
    setMessageProject,
    openProjectReqTracker,
    openProjectAuditions,
    openProjectSelection,
    openProjectMessages,
    openMessageModal,
    renderReports,
    renderTeam,
    openEditTeamModal,
    toggleTeamActive,
    deleteTeamMember,
    renderContractsAndExpenses,
    downloadContractPdf,
    setFinTab,
    updateContractStatus,
    deleteContract,
    markExpensePaid,
    payExpenseRazorpay,
    deleteExpense
  };
})();
