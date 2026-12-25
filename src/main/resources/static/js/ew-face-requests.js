(function () {
  'use strict';

  const st = {
    requests: [],
    selectedId: null,
    searchActors: [],
    statusFilter: 'ALL',
    activeSubTab: 'overview', // overview | casting-call | find-talent | applications | auditions | shortlist | confirmed | finance | messages
    selectedArtistIds: new Set(),
    inboxFilter: 'ALL',
    inboxType: 'ALL',
    inboxSearch: '',
    inboxActiveReqId: null,
    inboxActiveArtistId: null
  };

  function esc(v) { return window.EW ? EW.esc(v) : String(v ?? '').replace(/[&<>"']/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m])); }
  function toast(msg, isErr) { window.EW?.toast ? EW.toast(msg, isErr ? 'error' : 'success') : alert(msg); }
  function fmtTs(ts) { return ts ? String(ts).replace('T', ' ').slice(0, 16) : ''; }
  function inr(v) { return '₹' + Number(v || 0).toLocaleString('en-IN'); }

  function ensureStyles() {
    if (document.getElementById('fr-cc-styles')) return;
    const s = document.createElement('style');
    s.id = 'fr-cc-styles';
    s.textContent = `
      .fr-cc-wrap { display:flex; flex-direction:column; gap:16px; padding-bottom:84px; color:#1c100f; }
      .fr-cc-strip { display:grid; grid-template-columns:repeat(auto-fill, minmax(270px, 1fr)); gap:12px; }
      .fr-cc-req-pill { padding:12px 14px; border-radius:14px; border:1px solid rgba(139,26,26,0.22); background:#fffdf9; color:#1c100f; cursor:pointer; transition:all .16s ease; box-shadow:0 4px 12px rgba(139,26,26,0.06); }
      .fr-cc-req-pill:hover { border-color:#b91c1c; background:#fdf3e7; transform:translateY(-1px); }
      .fr-cc-req-pill.active { border-color:#b91c1c; border-left:4px solid #b91c1c; background:linear-gradient(135deg, #fffdf9 0%, #fee2e2 100%); box-shadow:0 8px 20px rgba(139,26,26,0.12); }
      .fr-cc-tabs { display:flex; flex-wrap:wrap; gap:8px; padding:10px 14px; background:#f9ebe0; border:1px solid rgba(139,26,26,0.22); border-radius:14px; }
      .fr-cc-tab { border:1px solid rgba(139,26,26,0.22); background:#fffdf9; color:#6e1111; border-radius:999px; padding:7px 13px; font-size:0.8rem; font-weight:700; cursor:pointer; transition:all .14s ease; }
      .fr-cc-tab:hover { border-color:#b91c1c; background:#fee2e2; color:#5e0b0b; }
      .fr-cc-tab.active { background:#b91c1c; color:#ffffff; border-color:#8b1a1a; box-shadow:0 3px 10px rgba(139,26,26,0.22); }
      .fr-cc-search-row { display:grid; grid-template-columns:repeat(auto-fit, minmax(150px, 1fr)); gap:10px; margin-bottom:14px; align-items:end; }
      .fr-cc-steps-grid { display:grid; grid-template-columns:repeat(4, 1fr); gap:10px; }
      .fr-cc-modal-bg { position:fixed; inset:0; background:rgba(28,16,15,0.48); backdrop-filter:blur(4px); z-index:420; display:none; align-items:center; justify-content:center; padding:16px; }
      .fr-cc-modal-bg.open { display:flex; }
      .fr-cc-modal { width:100%; max-width:960px; max-height:90vh; overflow-y:auto; background:#fffdf9; color:#1c100f; border:1px solid rgba(139,26,26,0.24); border-top:4px solid #b91c1c; border-radius:18px; padding:22px; box-shadow:0 24px 60px rgba(94,11,11,0.24); }
      .fr-cc-info-box { padding:14px; border:1px solid rgba(139,26,26,0.18); border-radius:12px; background:#fdf3e7; color:#1c100f; }
      .fr-cc-kv { display:grid; grid-template-columns:repeat(auto-fit, minmax(180px, 1fr)); gap:8px; font-size:0.81rem; margin-top:8px; color:#3d2422; }
      @media (max-width: 1120px) { .fr-cc-steps-grid { grid-template-columns:repeat(2, 1fr); } }
      @media (max-width: 760px) { .fr-cc-steps-grid { grid-template-columns:1fr; } }
    `;
    document.head.appendChild(s);
  }

  async function render() {
    ensureStyles();
    const main = document.getElementById('dash-view') || document.getElementById('main-content');
    if (!main) return;
    main.innerHTML = '<div class="card" style="padding:28px;">Loading Production Face Requests...</div>';
    try {
      const list = await EW.api('/api/dashboard/face-requests?status=' + encodeURIComponent(st.statusFilter));
      st.requests = list || [];
      if (!st.requests.length) {
        st.selectedId = null;
      } else if (!st.selectedId || !st.requests.some(r => r.id === st.selectedId)) {
        st.selectedId = st.requests[0].id;
      }
      const activeReq = st.requests.find(r => r.id === st.selectedId) || st.requests[0] || null;

      main.innerHTML = `<div class="fr-cc-wrap">
        <div class="card" style="padding:18px 20px;">
          <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
            <div>
              <h2 style="margin:0 0 4px;">Production Face Requests</h2>
              <p style="margin:0;color:var(--text-muted);font-size:0.86rem;">Accept requests, publish public Casting Calls, invite or review applicants, run auditions, share shortlists, confirm bookings &amp; manage escrow payouts.</p>
            </div>
            <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
              <select id="fr-cc-filter" class="form-select" style="width:auto;min-width:170px;">
                <option value="ALL" ${st.statusFilter === 'ALL' ? 'selected' : ''}>All Statuses</option>
                <option value="SENT" ${st.statusFilter === 'SENT' ? 'selected' : ''}>Sent (New)</option>
                <option value="ACCEPTED" ${st.statusFilter === 'ACCEPTED' ? 'selected' : ''}>Accepted</option>
                <option value="CASTING_CALL_LIVE" ${st.statusFilter === 'CASTING_CALL_LIVE' ? 'selected' : ''}>Casting Call Live</option>
                <option value="AUDITIONS_IN_PROGRESS" ${st.statusFilter === 'AUDITIONS_IN_PROGRESS' ? 'selected' : ''}>Auditions In Progress</option>
                <option value="PROFILES_SHARED" ${st.statusFilter === 'PROFILES_SHARED' ? 'selected' : ''}>Profiles Shared</option>
                <option value="CONFIRMATION_SENT" ${st.statusFilter === 'CONFIRMATION_SENT' ? 'selected' : ''}>Confirmed by Production</option>
                <option value="BOOKING_IN_PROGRESS" ${st.statusFilter === 'BOOKING_IN_PROGRESS' ? 'selected' : ''}>Booking In Progress</option>
                <option value="COMPLETED" ${st.statusFilter === 'COMPLETED' ? 'selected' : ''}>Completed</option>
                <option value="REJECTED" ${st.statusFilter === 'REJECTED' ? 'selected' : ''}>Rejected</option>
              </select>
              <button type="button" class="btn btn-outline-dark btn-sm" onclick="window.EW_FACE_REQUESTS.render()">↻ Refresh</button>
            </div>
          </div>
          ${st.requests.length ? `
            <div style="display:flex;justify-content:space-between;align-items:center;margin-top:12px;font-size:0.8rem;color:#94a3b8;">
              <span>Showing <strong style="color:#f8fafc;">${st.requests.length}</strong> incoming request(s) · Click any card to view full movie &amp; company pop-up</span>
            </div>
            <div class="fr-cc-strip" style="margin-top:10px;">
              ${st.requests.map(r => {
                const t = r.tracking || {};
                const pct = Number(t.progressPercent || 0);
                const isAct = activeReq && activeReq.id === r.id;
                return `
                <div onclick="window.EW_FACE_REQUESTS.select(${r.id}, true)" class="fr-cc-req-pill ${isAct ? 'active' : ''}">
                  <div style="display:flex;justify-content:space-between;gap:6px;align-items:center;">
                    <strong style="font-size:0.95rem;color:#f8fafc;">${esc(r.projectName)}</strong>
                    <span class="badge ${EW.badgeClass(r.status)}">${esc(r.status)}</span>
                  </div>
                  <div style="font-size:0.77rem;color:var(--text-muted);margin-top:4px;">
                    <strong>${esc(r.productionHouseName)}</strong> ${r.productionHouseVerified ? '✓' : ''} · ${esc(r.projectType)} · ${esc(r.requestCode)}
                  </div>
                  <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;margin-top:7px;font-size:0.7rem;">
                    <span style="padding:2px 7px;border-radius:999px;background:${r.castingViewed ? 'rgba(16,185,129,0.16);color:#6ee7b7' : 'rgba(245,158,11,0.16);color:#fcd34d'};font-weight:700;">${r.castingViewed ? '👁 Seen' : 'New'}</span>
                    ${r.castingCallStatus ? `<span style="padding:2px 7px;border-radius:999px;background:rgba(59,130,246,0.16);color:#93c5fd;font-weight:700;">📢 Call: ${esc(r.castingCallStatus)}</span>` : ''}
                    <span style="margin-left:auto;font-weight:800;color:#34d399;">${pct}%</span>
                  </div>
                  <div style="height:4px;background:rgba(255,255,255,0.08);border-radius:999px;overflow:hidden;margin-top:6px;">
                    <div style="width:${pct}%;height:100%;background:linear-gradient(90deg,#10b981,#38bdf8);"></div>
                  </div>
                </div>`;
              }).join('')}
            </div>` : ''}
        </div>
        ${st.requests.length ? '<div id="fr-cc-detail" style="width:100%;"></div>' : '<div class="card" style="padding:36px;text-align:center;">No Production Face Requests matching this filter yet.</div>'}
        <div id="fr-cc-review-modal" class="fr-cc-modal-bg" role="dialog" aria-modal="true" onclick="if(event.target===this) window.EW_FACE_REQUESTS.closeReviewModal();">
          <div class="fr-cc-modal" id="fr-cc-review-modal-body"></div>
        </div>
      </div>`;

      document.getElementById('fr-cc-filter')?.addEventListener('change', (e) => {
        st.statusFilter = e.target.value;
        st.selectedId = null;
        render();
      });

      if (activeReq) await renderRequestDetail(activeReq);
    } catch (err) {
      main.innerHTML = `<div class="card" style="padding:24px;color:#fca5a5;">Failed to load Face Requests: ${esc(err.message)}</div>`;
    }
  }

  function renderCcTrackerHtml(r) {
    const t = r.tracking || {};
    const steps = t.steps || [];
    const timeline = t.timeline || [];
    const pct = Number(t.progressPercent || 0);
    const panelId = `fr-cc-tracker-body-${r.id}`;
    const btnId = `fr-cc-tracker-btn-${r.id}`;
    return `
      <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
        <div>
          <h4 style="margin:0;">📍 Live Tracking Shared with ${esc(r.productionHouseName)}</h4>
          <small style="color:var(--text-muted);">${esc(t.currentHeadline || r.status)} · <strong style="color:#34d399;">${pct}% Complete</strong></small>
        </div>
        <button type="button" id="${btnId}" class="btn btn-outline-dark btn-sm"
          onclick="const el=document.getElementById('${panelId}');const open=el.style.display==='none';el.style.display=open?'block':'none';this.textContent=open?'Hide Tracking ▲':'Show Tracking ▼';">Show Tracking ▼</button>
      </div>
      <div id="${panelId}" style="display:none;margin-top:12px;">
        <div style="height:6px;background:rgba(255,255,255,0.08);border-radius:999px;overflow:hidden;margin-bottom:10px;">
          <div style="width:${pct}%;height:100%;background:linear-gradient(90deg,#10b981,#38bdf8);"></div>
        </div>
        <div style="padding:8px 11px;border-radius:9px;background:rgba(59,130,246,0.12);border:1px solid rgba(96,165,250,0.3);font-size:0.81rem;margin-bottom:10px;">
          <strong style="color:#93c5fd;">Next Action (Casting Studio):</strong> ${esc(t.nextActionForCc || '—')}
          <div style="color:var(--text-muted);font-size:0.77rem;margin-top:2px;"><strong>Production House Next Step:</strong> ${esc(t.nextActionForPh || '—')}</div>
        </div>
        <div class="fr-cc-steps-grid">
          ${steps.map((s, idx) => {
            const u = String(s.state || 'PENDING').toUpperCase();
            const icon = u === 'DONE' ? '✓' : (u === 'PARTIAL' || u === 'CURRENT' ? '●' : (u === 'REJECTED' || u === 'CANCELLED' ? '✕' : '○'));
            const col = u === 'DONE' ? '#34d399' : (u === 'PARTIAL' || u === 'CURRENT' ? '#60a5fa' : (u === 'REJECTED' || u === 'CANCELLED' ? '#f87171' : '#94a3b8'));
            return `
              <div style="padding:9px 11px;border-radius:10px;background:rgba(15,23,42,0.55);border:1px solid ${u === 'DONE' ? 'rgba(52,211,153,0.4)' : 'var(--border-light)'};font-size:0.76rem;">
                <div style="font-weight:800;color:${col};">${icon} ${idx + 1}. ${esc(s.label)}</div>
                <div style="color:var(--text-muted);margin-top:3px;line-height:1.35;">${esc(s.detail || '')}</div>
                ${s.timestamp ? `<div style="color:var(--text-muted);font-size:0.69rem;margin-top:3px;">${esc(fmtTs(s.timestamp))}</div>` : ''}
              </div>`;
          }).join('')}
        </div>
        ${timeline.length ? `
          <details style="margin-top:8px;">
            <summary style="cursor:pointer;font-size:0.76rem;color:#93c5fd;font-weight:700;">Activity Timeline (${timeline.length})</summary>
            <div style="margin-top:6px;display:grid;gap:4px;">
              ${timeline.map(ev => `<div style="font-size:0.74rem;padding:5px 8px;border:1px solid var(--border-light);border-radius:7px;"><strong>${esc(ev.actor)}</strong> · ${esc(ev.summary)} <span style="float:right;color:var(--text-muted);">${esc(fmtTs(ev.at))}</span></div>`).join('')}
            </div>
          </details>` : ''}
      </div>`;
  }

  async function renderRequestDetail(r) {
    const detail = document.getElementById('fr-cc-detail');
    if (!detail) return;
    if (!r.castingViewed) {
      try {
        const updated = await EW.api(`/api/dashboard/face-requests/${r.id}/viewed`, { method: 'POST' });
        if (updated && updated.id) {
          r = updated;
          const idx = st.requests.findIndex(x => x.id === r.id);
          if (idx >= 0) st.requests[idx] = r;
        }
      } catch (_) {}
    }

    const isSent = r.status === 'SENT';
    const isRejected = r.status === 'REJECTED';
    const chars = r.characters || [];
    const auditions = r.auditions || [];
    const invites = r.invites || [];
    const apps = r.applications || [];
    const shortlists = r.shortlistedProfiles || [];
    const confirmations = r.confirmations || [];
    const offers = r.bookingOffers || [];
    const post = r.castingCallPost || null;

    if ((isSent || isRejected) && !['overview', 'finance', 'messages'].includes(st.activeSubTab)) {
      st.activeSubTab = 'overview';
    }
    const tab = st.activeSubTab || 'overview';
    const refMeta = r.referenceFilesMeta || (r.referenceFiles || []).map((u, i) => ({ url: u, name: 'Ref #' + (i + 1), visibility: 'PRIVATE_SELECTED_ONLY' }));

    detail.innerHTML = `
      <div class="card" style="padding:20px;margin-bottom:14px;">
        <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:12px;">
          <div>
            <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
              <h3 style="margin:0;font-size:1.25rem;">${esc(r.projectName)} <span style="font-size:0.84rem;color:var(--text-muted);font-weight:600;">(${esc(r.requestCode)})</span></h3>
              <span class="badge ${EW.badgeClass(r.status)}">${esc(r.status)}</span>
              ${r.castingViewed ? '<span style="padding:3px 9px;border-radius:999px;background:rgba(16,185,129,0.16);color:#6ee7b7;font-size:0.74rem;font-weight:700;">👁 Viewed Shared with PC</span>' : ''}
            </div>
            <div style="font-size:0.84rem;color:var(--text-muted);margin-top:5px;">
              Production Company: <strong>${esc(r.productionHouseName)}</strong> (${esc(r.productionHouseCity || '')}) ${r.productionHouseVerified ? '<span style="color:#34d399;font-weight:700;">✓ Verified PC</span>' : ''}
              ${r.language ? ` · Language: <strong>${esc(r.language)}</strong>` : ''}
              ${r.shootLocation ? ` · Shoot Location: <strong>${esc(r.shootLocation)}</strong>` : ''}
            </div>
            <div style="font-size:0.8rem;color:var(--text-muted);margin-top:3px;">
              Auditions: ${esc(r.auditionStartDate || 'TBD')} – ${esc(r.auditionEndDate || 'TBD')} &nbsp;·&nbsp; Shoot: ${esc(r.shootStartDate || 'TBD')} – ${esc(r.shootEndDate || 'TBD')}
            </div>
            ${r.synopsis ? `<p style="font-size:0.84rem;margin:7px 0 0;color:#e2e8f0;"><strong>Synopsis:</strong> ${esc(r.synopsis)}</p>` : ''}
            ${r.notes ? `<p style="font-size:0.83rem;margin:5px 0 0;"><strong>Notes:</strong> ${esc(r.notes)}</p>` : ''}
            ${refMeta.length ? `<div style="margin-top:8px;display:flex;gap:8px;flex-wrap:wrap;">${refMeta.map(rf => `<a href="${esc(rf.url)}" target="_blank" rel="noopener noreferrer" class="btn btn-outline-dark btn-sm">📎 ${esc(rf.name)} (${rf.visibility === 'PUBLIC' ? 'Public' : 'Confidential'})</a>`).join('')}</div>` : ''}
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="button" class="btn btn-outline-dark btn-sm" onclick="window.EW_FACE_REQUESTS.openReviewModal(${r.id})">📋 Project &amp; Company Info Pop-up</button>
            ${r.linkedProjectId ? `<button type="button" class="btn btn-outline-dark btn-sm" onclick="window.switchSection('projects', ${r.linkedProjectId})">📁 Open in Casting Projects</button>` : ''}
            ${isSent ? `
              <button type="button" class="btn btn-primary btn-sm" onclick="window.EW_FACE_REQUESTS.openReviewModal(${r.id})">✓ Review &amp; Accept Request</button>
              <button type="button" class="btn btn-outline-dark btn-sm" style="color:#f87171;" onclick="window.EW_FACE_REQUESTS.respond(${r.id}, 'REJECT')">✕ Reject (Reason)</button>
            ` : (!isRejected && r.status !== 'COMPLETED' ? `<button type="button" class="btn btn-outline-dark btn-sm" onclick="window.EW_FACE_REQUESTS.complete(${r.id})">✓ Mark Completed</button>` : '')}
          </div>
        </div>
      </div>

      <div style="display:flex;gap:8px;flex-wrap:wrap;margin:12px 0;">
        <button type="button" class="btn ${tab === 'overview' ? 'btn-primary' : 'btn-outline-dark'} btn-sm" onclick="window.EW_FACE_REQUESTS.setTab('overview')">📋 Request Details</button>
        <button type="button" class="btn ${tab === 'messages' ? 'btn-primary' : 'btn-outline-dark'} btn-sm" onclick="window.EW_FACE_REQUESTS.setTab('messages')">💬 Message Production Co.</button>
        ${!isSent && !isRejected ? `
          <button type="button" class="btn btn-outline-dark btn-sm" onclick="switchSection('projects', ${r.linkedProjectId || 'null'})">📁 Open Casting Project →</button>
          <button type="button" class="btn btn-outline-dark btn-sm" onclick="switchSection('send-to-production', ${r.id})">📤 Send to Production (${shortlists.length})</button>
          <button type="button" class="btn btn-outline-dark btn-sm" onclick="switchSection('confirmed-by-production', ${r.id})">✓ Confirmed (${confirmations.length})</button>
          <button type="button" class="btn btn-outline-dark btn-sm" onclick="switchSection('bookings-payments', ${r.id})">💳 Bookings &amp; Payments (${offers.length})</button>
        ` : ''}
      </div>

      ${tab === 'messages' ? '<div id="fr-cc-req-chat-box"></div>' : renderSubOverview(r, chars, isSent, isRejected)}`;

    if (tab === 'messages') {
      await renderInlineChat(r, document.getElementById('fr-cc-req-chat-box'));
    }
  }

  function buildProjectAndCompanyHtml(r) {
    const ap = r.aboutProject || {};
    const ac = r.aboutCompany || {};
    const past = ac.pastProjects || [];
    const refs = ap.referenceFilesMeta || r.referenceFilesMeta || [];
    return `
      <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(300px,1fr));gap:14px;">
        <div class="fr-cc-info-box">
          <h4 style="margin:0 0 8px;color:#34d399;">🎬 About Project / Movie</h4>
          <div style="font-size:0.95rem;font-weight:800;">${esc(ap.projectName || r.projectName)} <span class="badge ${EW.badgeClass(r.status)}">${esc(r.projectType)}</span></div>
          ${ap.logline ? `<p style="font-size:0.82rem;color:#fde68a;margin:6px 0 0;">"${esc(ap.logline)}"</p>` : ''}
          ${(ap.synopsis || r.synopsis) ? `<p style="font-size:0.83rem;color:#e2e8f0;margin:6px 0 0;line-height:1.45;"><strong>Synopsis:</strong> ${esc(ap.synopsis || r.synopsis)}</p>` : ''}
          ${ap.projectDetails ? `<p style="font-size:0.81rem;color:#cbd5e1;margin:6px 0 0;line-height:1.45;"><strong>Full Details:</strong> ${esc(ap.projectDetails)}</p>` : ''}
          <div class="fr-cc-kv">
            <div><span style="color:#94a3b8;">Language:</span> <strong>${esc(ap.language || r.language || '—')}</strong></div>
            <div><span style="color:#94a3b8;">Shoot Location:</span> <strong>${esc(ap.shootLocation || r.shootLocation || '—')}</strong></div>
            ${ap.genre ? `<div><span style="color:#94a3b8;">Genre:</span> <strong>${esc(ap.genre)}</strong></div>` : ''}
            ${ap.productionStage ? `<div><span style="color:#94a3b8;">Stage:</span> <strong>${esc(ap.productionStage)}</strong></div>` : ''}
            ${ap.directorName ? `<div><span style="color:#94a3b8;">Director:</span> <strong>${esc(ap.directorName)}</strong></div>` : ''}
            ${ap.producerName ? `<div><span style="color:#94a3b8;">Producer:</span> <strong>${esc(ap.producerName)}</strong></div>` : ''}
            ${ap.totalEstimatedBudget ? `<div><span style="color:#94a3b8;">Project Budget:</span> <strong>${inr(ap.totalEstimatedBudget)}</strong></div>` : ''}
            <div><span style="color:#94a3b8;">Audition Window:</span> <strong>${esc(r.auditionStartDate || 'TBD')} – ${esc(r.auditionEndDate || 'TBD')}</strong></div>
            <div><span style="color:#94a3b8;">Shoot Dates:</span> <strong>${esc(r.shootStartDate || 'TBD')} – ${esc(r.shootEndDate || 'TBD')}</strong></div>
            <div><span style="color:#94a3b8;">Faces Needed:</span> <strong>${ap.totalFacesNeeded || (r.characters || []).length}</strong></div>
          </div>
          ${(ap.notes || r.notes) ? `<div style="margin-top:8px;font-size:0.81rem;color:#cbd5e1;"><strong>Producer Notes:</strong> ${esc(ap.notes || r.notes)}</div>` : ''}
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:8px;">
            ${ap.posterUrl ? `<a href="${esc(ap.posterUrl)}" target="_blank" class="btn btn-outline-dark btn-sm">🖼 Poster ↗</a>` : ''}
            ${ap.trailerUrl ? `<a href="${esc(ap.trailerUrl)}" target="_blank" class="btn btn-outline-dark btn-sm">▶ Trailer ↗</a>` : ''}
            ${refs.map(rf => `<a href="${esc(rf.url)}" target="_blank" class="btn btn-outline-dark btn-sm">📎 ${esc(rf.name)}</a>`).join('')}
          </div>
        </div>

        <div class="fr-cc-info-box">
          <h4 style="margin:0 0 8px;color:#38bdf8;">🏢 About Production Company</h4>
          <div style="display:flex;align-items:center;gap:10px;">
            ${ac.logoUrl ? `<img src="${esc(ac.logoUrl)}" alt="${esc(ac.companyName || r.productionHouseName)}" style="width:48px;height:48px;border-radius:10px;object-fit:cover;">` : ''}
            <div>
              <div style="font-size:0.98rem;font-weight:800;">${esc(ac.companyName || r.productionHouseName)} ${ac.verifiedBadge || r.productionHouseVerified ? '<span style="color:#34d399;font-size:0.78rem;">✓ Verified</span>' : ''}</div>
              <div style="font-size:0.78rem;color:#94a3b8;">${esc(ac.companyType || 'Production House')}${ac.yearEstablished ? ` · Est. ${ac.yearEstablished} (${ac.experienceYears} yrs)` : ''}</div>
            </div>
          </div>
          ${ac.description ? `<p style="font-size:0.82rem;color:#cbd5e1;margin:8px 0 0;line-height:1.45;">${esc(ac.description)}</p>` : ''}
          <div class="fr-cc-kv">
            <div><span style="color:#94a3b8;">Location:</span> <strong>${esc([ac.city || r.productionHouseCity, ac.state].filter(Boolean).join(', ') || '—')}</strong></div>
            ${ac.registeredOfficeAddress ? `<div><span style="color:#94a3b8;">Office:</span> <strong>${esc(ac.registeredOfficeAddress)}</strong></div>` : ''}
            ${ac.contactPersonName ? `<div><span style="color:#94a3b8;">Contact Person:</span> <strong>${esc(ac.contactPersonName)}${ac.contactPersonDesignation ? ' (' + esc(ac.contactPersonDesignation) + ')' : ''}</strong></div>` : ''}
            ${ac.officialEmail ? `<div><span style="color:#94a3b8;">Email:</span> <strong>${esc(ac.officialEmail)}</strong></div>` : ''}
            ${ac.phoneNumber ? `<div><span style="color:#94a3b8;">Phone:</span> <strong>${esc(ac.phoneNumber)}</strong></div>` : ''}
            ${ac.whatsappNumber ? `<div><span style="color:#94a3b8;">WhatsApp:</span> <strong>${esc(ac.whatsappNumber)}</strong></div>` : ''}
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:8px;">
            ${ac.websiteUrl ? `<a href="${esc(ac.websiteUrl)}" target="_blank" class="btn btn-outline-dark btn-sm">🌐 Website ↗</a>` : ''}
            ${ac.instagramUrl ? `<a href="${esc(ac.instagramUrl)}" target="_blank" class="btn btn-outline-dark btn-sm">Instagram ↗</a>` : ''}
            ${ac.youtubeUrl ? `<a href="${esc(ac.youtubeUrl)}" target="_blank" class="btn btn-outline-dark btn-sm">YouTube ↗</a>` : ''}
            ${ac.linkedinUrl ? `<a href="${esc(ac.linkedinUrl)}" target="_blank" class="btn btn-outline-dark btn-sm">LinkedIn ↗</a>` : ''}
          </div>
          ${past.length ? `
            <div style="margin-top:10px;border-top:1px solid rgba(255,255,255,0.08);padding-top:8px;">
              <strong style="font-size:0.79rem;color:#fde68a;">Past Projects / Credits (${past.length})</strong>
              <div style="display:grid;gap:4px;margin-top:4px;">
                ${past.map(pp => `<div style="font-size:0.77rem;"><strong>${esc(pp.projectName)}</strong> (${esc(pp.projectType)}, ${esc(pp.releaseYear)}) — ${esc(pp.roleDescription)} ${pp.projectLink ? `<a href="${esc(pp.projectLink)}" target="_blank" style="color:#34d399;">Link ↗</a>` : ''}</div>`).join('')}
              </div>
            </div>` : (ac.sampleWorkNote ? `<div style="margin-top:8px;font-size:0.78rem;color:#cbd5e1;"><strong>Sample Work:</strong> ${esc(ac.sampleWorkNote)}</div>` : '')}
        </div>
      </div>`;
  }

  function renderSubOverview(r, chars, isSent, isRejected) {
    return `
      <div style="margin-bottom:16px;">${buildProjectAndCompanyHtml(r)}</div>
      <div class="card" style="padding:18px;margin-bottom:16px;">${renderCcTrackerHtml(r)}</div>
      <div class="card" style="padding:18px;">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:12px;">
          <h4 style="margin:0;">Characters Requested (${chars.length})</h4>
          ${!isSent && !isRejected ? `
            <div style="display:flex;gap:8px;flex-wrap:wrap;">
              <button type="button" class="btn btn-primary btn-sm" onclick="switchSection('projects', ${r.linkedProjectId || 'null'})">📁 Manage in Casting Projects</button>
              <button type="button" class="btn btn-outline-dark btn-sm" onclick="switchSection('requests-sent')">📤 Requests Sent &rarr;</button>
            </div>` : ''}
        </div>
        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:12px;">
          ${chars.map(c => `
            <div style="padding:14px;border:1px solid var(--border-light);border-radius:12px;background:rgba(15,23,42,0.5);">
              <strong>${esc(c.name)}</strong> <span style="font-size:0.78rem;color:var(--text-muted);">(${c.actorsNeeded} faces)</span>
              <div style="font-size:0.8rem;color:var(--text-muted);margin-top:4px;">${esc(c.gender)}, Age ${c.ageMin}-${c.ageMax} · ${esc(c.language || r.language || 'Any')}</div>
              ${c.roleDescription ? `<div style="font-size:0.78rem;margin-top:4px;">${esc(c.roleDescription)}</div>` : ''}
              <div style="font-size:0.78rem;margin-top:5px;">Skills: ${esc(c.lookOrSkills || '—')}</div>
              <div style="font-size:0.82rem;margin-top:4px;color:#34d399;font-weight:700;">Budget: ${c.budgetPerActor ? inr(c.budgetPerActor) : 'Negotiable'}</div>
            </div>
          `).join('')}
        </div>
      </div>`;
  }

  function renderSubCastingCall(r, post) {
    const publicUrl = `${window.location.origin}/casting-calls.html?companyId=${r.castingCompanyId}`;
    return `
      <div class="card" style="padding:20px;">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:12px;">
          <div>
            <h4 style="margin:0;">2. Public Casting Call Post</h4>
            <small style="color:var(--text-muted);">Confidential budgets, actor fees, and private script attachments are automatically stripped from public views.</small>
          </div>
          ${post ? `<span class="badge ${EW.badgeClass(post.status === 'LIVE' ? 'APPROVED' : post.status)}">Status: ${esc(post.status)} (${esc(post.postCode)})</span>` : '<span class="badge badge-neutral">Not Created Yet</span>'}
        </div>
        <div class="fr-cc-search-row" style="grid-template-columns:1fr 1fr;">
          <div><label class="form-label">Public Post Title</label><input id="cc-post-title" class="form-control" value="${esc(post?.title || r.projectName)}"></div>
          <div><label class="form-label">Audition City / Venue</label><input id="cc-post-audloc" class="form-control" value="${esc(post?.auditionLocation || r.shootLocation || '')}" placeholder="e.g., Mumbai / Online Self-Tape"></div>
          <div style="grid-column:1/-1;"><label class="form-label">Public Synopsis</label><textarea id="cc-post-syn" rows="2" class="form-textarea">${esc(post?.synopsis || r.synopsis || '')}</textarea></div>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:8px;">
          <button type="button" class="btn btn-outline-dark btn-sm" onclick="window.EW_FACE_REQUESTS.saveCastingCall(${r.id}, false)">💾 Save Draft</button>
          <button type="button" class="btn btn-primary btn-sm" onclick="window.EW_FACE_REQUESTS.saveCastingCall(${r.id}, true)">📢 Publish LIVE</button>
          ${post && post.status === 'LIVE' ? `<button type="button" class="btn btn-outline-dark btn-sm" onclick="window.EW_FACE_REQUESTS.setCastingCallStatus(${r.id}, 'PAUSED')">⏸ Pause</button>` : ''}
          ${post && post.status !== 'CLOSED' ? `<button type="button" class="btn btn-outline-dark btn-sm" style="color:#f87171;" onclick="window.EW_FACE_REQUESTS.setCastingCallStatus(${r.id}, 'CLOSED')">🔒 Close Applications</button>` : ''}
          <a href="/casting-calls.html?companyId=${r.castingCompanyId}" target="_blank" class="btn btn-outline-dark btn-sm" style="text-decoration:none;">🌐 Preview Public Page ↗</a>
          <button type="button" class="btn btn-outline-dark btn-sm" onclick="navigator.clipboard?.writeText('${esc(publicUrl)}');alert('Public Casting Calls link copied!');">📋 Copy Public URL</button>
        </div>
      </div>`;
  }

  function renderSubFindTalent(r, chars, invites) {
    return `
      <div class="card" style="padding:20px;margin-bottom:14px;">
        <h4 style="margin:0 0 12px;">3a. Find Professionals &amp; Send Batch Audition Requests</h4>
        <div class="fr-cc-search-row">
          <div><label class="form-label">Character</label><select id="fr-search-char" class="form-select">${chars.map(c => `<option value="${c.id}">${esc(c.name)} (${esc(c.gender)}, ${c.ageMin}-${c.ageMax})</option>`).join('')}</select></div>
          <div><label class="form-label">Gender</label><select id="fr-search-gender" class="form-select"><option value="">Character Default</option><option value="Any">Any</option><option value="Male">Male</option><option value="Female">Female</option></select></div>
          <div><label class="form-label">Skills / Look / Name</label><input id="fr-search-q" class="form-control" placeholder="e.g., Action, Stunts"></div>
          <div><label class="form-label">Language</label><input id="fr-search-lang" class="form-control" placeholder="e.g., Hindi"></div>
          <div><label class="form-label">City</label><input id="fr-search-city" class="form-control" placeholder="e.g., Mumbai"></div>
          <button type="button" class="btn btn-primary btn-sm" onclick="window.EW_FACE_REQUESTS.searchActors(${r.id})">🔍 Search</button>
        </div>
        <div id="fr-batch-bar" style="display:none;padding:10px 12px;border:1px solid rgba(52,211,153,0.4);border-radius:10px;margin-bottom:12px;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
          <span><strong id="fr-batch-count">0</strong> selected</span>
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
            <select id="fr-batch-mode" class="form-select" style="width:auto;"><option value="SELF_TAPE">Self-Tape (Free)</option><option value="IN_PERSON">In-Person</option></select>
            <input id="fr-batch-msg" class="form-control" style="width:240px;" placeholder="Audition brief / note (optional)">
            <button type="button" class="btn btn-primary btn-sm" onclick="window.EW_FACE_REQUESTS.sendBatchInvites(${r.id})">✉ Send Audition Requests</button>
          </div>
        </div>
        <div id="fr-actor-results" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:12px;"></div>
      </div>

      <div class="card" style="padding:20px;">
        <h4 style="margin:0 0 12px;">3b. Audition Invites Tracker (${invites.length})</h4>
        ${invites.length ? invites.map(i => `
          <div style="padding:10px 12px;border:1px solid var(--border-light);border-radius:10px;margin-bottom:8px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;align-items:center;">
            <div>
              <strong>${esc(i.artistName)}</strong> &rarr; <span>${esc(i.characterName)}</span>
              <span class="badge ${EW.badgeClass(i.status)}">${esc(i.status)}</span>
              <div style="font-size:0.78rem;color:var(--text-muted);">${esc(i.auditionMode)} · ${esc(i.scheduledDate || '')} ${esc(i.scheduledTime || '')}</div>
              ${i.declineReason ? `<div style="font-size:0.76rem;color:#fca5a5;">Decline Reason: ${esc(i.declineReason)}</div>` : ''}
            </div>
            ${i.selfTapeVideoUrl ? `<a href="${esc(i.selfTapeVideoUrl)}" target="_blank" class="btn btn-outline-dark btn-sm">🎥 Self-Tape ↗</a>` : ''}
          </div>
        `).join('') : '<p style="margin:0;color:var(--text-muted);font-size:0.84rem;">No audition invites sent yet. Zero fee is charged to actors.</p>'}
      </div>`;
  }

  function renderSubApplications(r, chars, apps) {
    return `
      <div class="card" style="padding:20px;">
        <h4 style="margin:0 0 12px;">4. Public Casting Call Applications (${apps.length})</h4>
        ${apps.length ? apps.map(ap => `
          <div style="padding:12px 14px;border:1px solid var(--border-light);border-radius:12px;margin-bottom:10px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:10px;align-items:center;">
            <div style="display:flex;gap:10px;align-items:center;">
              <img src="${esc(ap.photoUrl || '/images/talent-actor.jpg')}" alt="${esc(ap.artistName)}" style="width:48px;height:48px;border-radius:10px;object-fit:cover;">
              <div>
                <strong>${esc(ap.artistName)}</strong> · Applied for <em>${esc(ap.characterName)}</em>
                <span class="badge ${EW.badgeClass(ap.status)}">${esc(ap.status)}</span>
                <div style="font-size:0.78rem;color:var(--text-muted);">${esc(ap.artistGender || '')}, ${ap.artistAge || '—'} yrs · ${esc(ap.artistCity || '')}</div>
                ${ap.coverMessage ? `<div style="font-size:0.78rem;margin-top:3px;">"${esc(ap.coverMessage)}"</div>` : ''}
                ${ap.showreelUrl ? `<a href="${esc(ap.showreelUrl)}" target="_blank" style="font-size:0.76rem;color:#34d399;">🎬 Showreel ↗</a>` : ''}
              </div>
            </div>
            <div style="display:flex;gap:6px;flex-wrap:wrap;">
              ${ap.status === 'APPLIED' ? `
                <button type="button" class="btn btn-primary btn-sm" onclick="window.EW_FACE_REQUESTS.reviewApp(${r.id}, ${ap.id}, 'SHORTLIST_FOR_AUDITION')">✓ Shortlist for Audition</button>
                <button type="button" class="btn btn-outline-dark btn-sm" style="color:#f87171;" onclick="window.EW_FACE_REQUESTS.reviewApp(${r.id}, ${ap.id}, 'DECLINE')">✕ Decline</button>
              ` : ''}
            </div>
          </div>
        `).join('') : '<p style="margin:0;color:var(--text-muted);font-size:0.84rem;">No professionals have applied via the public Casting Call post yet.</p>'}
      </div>`;
  }

  function renderSubAuditions(r, auditions) {
    return `
      <div class="card" style="padding:20px;">
        <h4 style="margin:0 0 12px;">5. Auditions &amp; Evaluations (${auditions.length})</h4>
        ${auditions.length ? auditions.map(a => `
          <div style="padding:12px 14px;border:1px solid var(--border-light);border-radius:12px;margin-bottom:10px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:10px;align-items:center;">
            <div>
              <strong>${esc(a.artistName)}</strong> &rarr; <span>${esc(a.characterName)}</span>
              <span class="badge ${EW.badgeClass(a.status)}">${esc(a.status)}</span>
              <div style="font-size:0.78rem;color:var(--text-muted);">${esc(a.auditionMode)} · ${esc(a.scheduledDate || '')} ${esc(a.scheduledTime || '')} · Rating: ${a.rating ? a.rating + '/5' : 'Unrated'}</div>
              ${a.notes ? `<div style="font-size:0.78rem;margin-top:3px;">Note: ${esc(a.notes)}</div>` : ''}
              ${a.selfTapeVideoUrl ? `<a href="${esc(a.selfTapeVideoUrl)}" target="_blank" rel="noopener noreferrer" style="font-size:0.78rem;color:#34d399;">🎥 View Self-Tape / Audition ↗</a>` : ''}
            </div>
            <div style="display:flex;gap:6px;flex-wrap:wrap;">
              <button type="button" class="btn btn-outline-dark btn-sm" onclick="window.EW_FACE_REQUESTS.recordResult(${r.id}, ${a.id})">📝 Rate &amp; Complete</button>
              <button type="button" class="btn btn-primary btn-sm" onclick="window.EW_FACE_REQUESTS.shortlist(${r.id}, ${a.characterId}, ${a.artistId}, ${a.id})">★ Shortlist</button>
            </div>
          </div>
        `).join('') : '<p style="font-size:0.84rem;color:var(--text-muted);margin:0;">Invite actors or shortlist applicants to begin auditions.</p>'}
      </div>`;
  }

  function renderSubShortlist(r, auditions, shortlists) {
    const completedAuds = auditions.filter(a => String(a.status || '').toUpperCase() === 'COMPLETED').length;
    const hasShared = (shortlists || []).some(sp => sp.sharedWithProductionHouse === true)
      || ['PROFILES_SHARED', 'CONFIRMATION_SENT', 'BOOKING_IN_PROGRESS', 'COMPLETED'].includes(String(r.status || '').toUpperCase());
    const unlocked = completedAuds > 0 || hasShared;
    const statusText = hasShared
      ? '✓ Audition verified & sent to Production — you can also send more profiles anytime.'
      : (completedAuds > 0
        ? `✓ ${completedAuds} completed audition(s) verified — ready to send.`
        : '⚠ Complete at least 1 audition before Send to Production unlocks (enforced on server).');
    return `
      <div class="card" style="padding:20px;">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:12px;">
          <div>
            <h4 style="margin:0;">6. Send Shortlisted Profiles to Production (${shortlists.length})</h4>
            <small style="color:${unlocked ? '#6ee7b7' : '#fcd34d'};">${statusText}</small>
          </div>
          ${shortlists.length ? `<button type="button" class="btn btn-primary btn-sm" ${!unlocked ? 'disabled title="Complete at least 1 audition first"' : ''} onclick="window.EW_FACE_REQUESTS.shareSelected(${r.id})">📤 ${hasShared ? 'Send More / Update' : 'Send to Production'}</button>` : ''}
        </div>
        ${shortlists.length ? shortlists.map(sp => `
          <label style="display:flex;justify-content:space-between;align-items:center;gap:10px;padding:12px;border:1px solid var(--border-light);border-radius:12px;margin-bottom:8px;cursor:pointer;">
            <div style="display:flex;align-items:center;gap:10px;">
              <input type="checkbox" class="fr-share-cb" value="${sp.id}" ${sp.sharedWithProductionHouse ? 'checked' : ''}>
              <div>
                <strong>${esc(sp.actorName)}</strong> · For <em>${esc(sp.characterName)}</em>
                <div style="font-size:0.78rem;color:var(--text-muted);">${esc(sp.castingNotes || '')} · Shared: <strong>${sp.sharedWithProductionHouse ? 'Yes' : 'No'}</strong> · PC Decision: <span class="badge ${EW.badgeClass(sp.phDecision)}">${esc(sp.phDecision)}</span></div>
              </div>
            </div>
          </label>
        `).join('') : '<p style="font-size:0.84rem;color:var(--text-muted);margin:0;">Shortlist evaluated actors from Auditions first.</p>'}
      </div>`;
  }

  function renderSubConfirmed(r, confirmations, offers) {
    const spById = new Map((r.shortlistedProfiles || []).map(sp => [Number(sp.id), sp]));
    return `
      <div class="card" style="padding:20px;">
        <h4 style="margin:0 0 6px;">7. Confirmed by Production (${confirmations.length})</h4>
        <p style="font-size:0.82rem;color:var(--text-muted);margin:0 0 12px;">After receiving your fee, ask each confirmed actor for permission to share their contact details with the Production Company. Production pays actors directly.</p>
        ${confirmations.length ? confirmations.map(c => {
          const sp = spById.get(Number(c.shortlistedProfileId)) || {};
          const consentSt = String(sp.consentStatus || c.consentStatus || 'NOT_REQUESTED').toUpperCase();
          const released = Boolean(sp.contactReleased || c.contactReleased);
          let badgeText = 'Consent Not Asked';
          let badgeCls = 'badge-neutral';
          if (released) { badgeText = '✓ Contact Released to PC'; badgeCls = 'badge-approved'; }
          else if (consentSt === 'ALLOWED') { badgeText = '✓ Actor Allowed'; badgeCls = 'badge-approved'; }
          else if (consentSt === 'REQUESTED') { badgeText = '⏳ Awaiting Actor Permission'; badgeCls = 'badge-pending'; }
          else if (consentSt === 'DECLINED') { badgeText = '✕ Actor Declined'; badgeCls = 'badge-rejected'; }
          return `
          <div style="padding:12px 14px;border:1px solid var(--border-light);border-radius:12px;margin-bottom:10px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:10px;align-items:center;">
            <div>
              <strong>${esc(c.actorName)}</strong> · Role: <strong>${esc(c.characterName)}</strong>
              <span class="badge ${EW.badgeClass(c.status)}">${esc(c.status)}</span>
              <span class="badge ${badgeCls}">${esc(badgeText)}</span>
              <div style="font-size:0.78rem;color:var(--text-muted);margin-top:4px;">
                ${released
                  ? 'Contact details are now unlocked for Production Company. Actor pays/offer handled directly by PC.'
                  : (consentSt === 'REQUESTED'
                      ? 'Waiting for actor to click Allow or Decline in their dashboard.'
                      : 'Ask the actor for permission before releasing their contact details to the Production Company.')}
              </div>
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;">
              ${released
                ? `<span class="badge badge-approved">Shared with PC ✓</span>`
                : (consentSt === 'NOT_REQUESTED'
                    ? `<button type="button" class="btn btn-primary btn-sm" onclick="window.EW_FACE_REQUESTS.askActorPermission(${c.shortlistedProfileId})">🔐 Ask Actor Permission</button>`
                    : `<button type="button" class="btn btn-outline-dark btn-sm" disabled>${consentSt === 'REQUESTED' ? '⏳ Permission Sent' : esc(consentSt)}</button>`)}
            </div>
          </div>`;
        }).join('') : '<p style="margin:0;color:var(--text-muted);font-size:0.84rem;">Production Company has not sent its Confirmed Actors list yet.</p>'}
      </div>`;
  }

  function renderSubBookingsAndFinance(r, offers) {
    return `
      <div class="card" style="padding:20px;margin-bottom:14px;">
        <h4 style="margin:0 0 10px;">8a. Booking Offers Status (${offers.length})</h4>
        ${offers.length ? offers.map(o => `
          <div style="padding:10px 12px;border:1px solid var(--border-light);border-radius:10px;margin-bottom:8px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;align-items:center;">
            <div>
              <strong>${esc(o.actorName)}</strong> · ${esc(o.roleName)}
              <span class="badge ${EW.badgeClass(o.status === 'CONFIRMED' ? 'APPROVED' : o.status)}">${esc(o.status)}</span>
              <div style="font-size:0.78rem;color:var(--text-muted);">Total Fee: ${inr(o.totalFeeAmount)} · Advance: ${inr(o.advanceAmount)} · Shoot: ${esc(o.shootStartDate || '—')} to ${esc(o.shootEndDate || '—')}</div>
            </div>
          </div>
        `).join('') : '<p style="margin:0;color:var(--text-muted);font-size:0.84rem;">Send Booking Offers from Tab 7 once Production confirms actors.</p>'}
      </div>
      <div id="fr-cc-finance-box"></div>`;
  }

  async function renderInlineChat(r, host) {
    if (!host) return;
    const msgs = await EW.api(`/api/dashboard/face-requests/${r.id}/messages`).catch(() => []);
    const readOnly = ['COMPLETED', 'CANCELLED'].includes(String(r.status || '').toUpperCase());
    host.innerHTML = `
      <div class="card" style="padding:20px;">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
          <h4 style="margin:0;">💬 Messages with ${esc(r.productionHouseName)}</h4>
          ${readOnly ? '<span class="badge badge-neutral">🔒 Read-Only</span>' : '<button type="button" class="btn btn-outline-dark btn-sm" onclick="switchSection(\'face-messages\')">Open Full Inbox &rarr;</button>'}
        </div>
        <div style="max-height:320px;overflow-y:auto;padding:12px;border:1px solid var(--border-light);border-radius:12px;margin-bottom:12px;">
          ${msgs.length ? msgs.map(m => `
            <div style="margin-bottom:8px;padding:9px 12px;border-radius:10px;background:${m.systemMessage ? 'rgba(245,158,11,0.12)' : 'rgba(148,163,184,0.1)'};">
              <div style="display:flex;justify-content:space-between;font-size:0.74rem;color:var(--text-muted);">
                <span><strong>${esc(m.senderName)}</strong> (${esc(m.senderRole)})${m.linkedCharacterName ? ' · ' + esc(m.linkedCharacterName) : ''}</span>
                <span>${esc(fmtTs(m.sentAt))} ${m.readAt ? '· Read ✓' : ''}</span>
              </div>
              <div style="font-size:0.85rem;margin-top:3px;">${esc(m.body)}</div>
              ${m.attachmentUrl ? `<a href="${esc(m.attachmentUrl)}" target="_blank" style="font-size:0.76rem;color:#34d399;">📎 ${esc(m.attachmentName || 'Attachment')} ↗</a>` : ''}
            </div>
          `).join('') : '<p style="font-size:0.84rem;color:var(--text-muted);margin:0;">No messages yet.</p>'}
        </div>
        ${!readOnly ? `
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
            <input id="fr-cc-msg-inp" class="form-control" style="flex:1;min-width:180px;" placeholder="Message Production House...">
            <input id="fr-cc-msg-file" type="file" accept=".pdf,.jpg,.jpeg,.png,.mp4,.webm,.mov" style="font-size:0.76rem;max-width:200px;">
            <button type="button" class="btn btn-primary btn-sm" onclick="window.EW_FACE_REQUESTS.sendMessage(${r.id})">Send</button>
          </div>` : ''}
      </div>`;
  }

  async function renderCcMessagesHub() {
    ensureStyles();
    const main = document.getElementById('dash-view') || document.getElementById('main-content');
    if (!main) return;
    main.innerHTML = '<div class="card" style="padding:28px;">Loading Messages Inbox...</div>';
    const inbox = await EW.api(`/api/dashboard/messages/inbox?q=${encodeURIComponent(st.inboxSearch)}&status=${encodeURIComponent(st.inboxFilter)}&threadType=${encodeURIComponent(st.inboxType)}`);
    const threads = inbox.threads || [];
    if (!threads.length) {
      main.innerHTML = '<div class="card" style="padding:28px;"><h4>Messages Inbox</h4><p style="color:var(--text-muted);margin:0;">No Production Company or Actor threads yet.</p></div>';
      return;
    }
    const chosen = threads.find(t => t.faceRequestId === st.inboxActiveReqId && (t.artistId || null) === (st.inboxActiveArtistId || null)) || threads[0];
    st.inboxActiveReqId = chosen.faceRequestId;
    st.inboxActiveArtistId = chosen.artistId || null;

    const qs = chosen.artistId ? `?artistId=${chosen.artistId}` : '';
    const msgs = await EW.api(`/api/dashboard/face-requests/${chosen.faceRequestId}/messages${qs}`);

    main.innerHTML = `<div class="fr-cc-wrap">
      <div class="card" style="padding:18px;">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;">
          <div><h2 style="margin:0;">Messages Hub (Unread: ${inbox.unreadTotal || 0})</h2><small style="color:var(--text-muted);">Production Company threads + private Actor audition/booking threads</small></div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <input id="cc-inb-q" class="form-control" style="width:180px;" placeholder="Search..." value="${esc(st.inboxSearch)}">
            <select id="cc-inb-type" class="form-select" style="width:auto;"><option value="ALL" ${st.inboxType === 'ALL' ? 'selected' : ''}>All Counterparties</option><option value="PC_CC" ${st.inboxType === 'PC_CC' ? 'selected' : ''}>Production Companies</option><option value="CC_ACTOR" ${st.inboxType === 'CC_ACTOR' ? 'selected' : ''}>Actors / Professionals</option></select>
            <button type="button" class="btn btn-outline-dark btn-sm" id="cc-inb-go">Filter</button>
          </div>
        </div>
      </div>
      <div style="display:grid;grid-template-columns:1fr 1.6fr;gap:14px;">
        <div class="card" style="padding:14px;">
          ${threads.map(t => {
            const act = t.faceRequestId === chosen.faceRequestId && (t.artistId || null) === (chosen.artistId || null);
            return `<div onclick="window.EW_FACE_REQUESTS.openInboxThread(${t.faceRequestId}, ${t.artistId || 'null'})" class="fr-cc-req-pill ${act ? 'active' : ''}" style="margin-bottom:8px;">
              <div style="display:flex;justify-content:space-between;gap:6px;"><strong>${esc(t.counterpartyName)}</strong>${t.unreadCount > 0 ? `<span class="badge badge-approved">${t.unreadCount}</span>` : ''}</div>
              <div style="font-size:0.75rem;color:var(--text-muted);">${esc(t.projectName)} · ${t.threadType === 'CC_ACTOR' ? 'Actor Chat' : 'Production Co.'}</div>
              <div style="font-size:0.74rem;margin-top:3px;">${esc(t.lastMessagePreview || '')}</div>
            </div>`;
          }).join('')}
        </div>
        <div class="card" style="padding:18px;display:flex;flex-direction:column;gap:10px;">
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <h4 style="margin:0;">${esc(chosen.counterpartyName)} — ${esc(chosen.projectName)}</h4>
            ${chosen.readOnly ? '<span class="badge badge-neutral">🔒 Read-Only (' + esc(chosen.requestStatus) + ')</span>' : ''}
          </div>
          <div style="max-height:360px;overflow-y:auto;padding:12px;border:1px solid var(--border-light);border-radius:12px;">
            ${msgs.map(m => `
              <div style="margin-bottom:8px;padding:8px 10px;border-radius:10px;background:${m.systemMessage ? 'rgba(245,158,11,0.12)' : 'rgba(148,163,184,0.1)'};">
                <div style="display:flex;justify-content:space-between;font-size:0.74rem;color:var(--text-muted);">
                  <span><strong>${esc(m.senderName)}</strong> (${esc(m.senderRole)})</span>
                  <span>${esc(fmtTs(m.sentAt))} ${m.readAt ? '· Read ✓' : ''}</span>
                </div>
                <div style="font-size:0.85rem;margin-top:3px;">${esc(m.body)}</div>
                ${m.attachmentUrl ? `<a href="${esc(m.attachmentUrl)}" target="_blank" style="font-size:0.76rem;color:#34d399;">📎 ${esc(m.attachmentName || 'Attachment')} ↗</a>` : ''}
              </div>
            `).join('') || '<p style="color:var(--text-muted);">No messages yet.</p>'}
          </div>
          ${!chosen.readOnly ? `
            <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
              <input id="cc-inb-msg" class="form-control" style="flex:1;min-width:180px;" placeholder="Write message...">
              <input id="cc-inb-file" type="file" accept=".pdf,.jpg,.jpeg,.png,.mp4,.webm,.mov" style="font-size:0.76rem;max-width:200px;">
              <button type="button" class="btn btn-primary btn-sm" onclick="window.EW_FACE_REQUESTS.sendInboxMsg(${chosen.faceRequestId}, ${chosen.artistId || 'null'})">Send</button>
            </div>` : ''}
        </div>
      </div>
    </div>`;

    document.getElementById('cc-inb-go')?.addEventListener('click', () => {
      st.inboxSearch = document.getElementById('cc-inb-q')?.value || '';
      st.inboxType = document.getElementById('cc-inb-type')?.value || 'ALL';
      renderCcMessagesHub();
    });
  }

  async function searchActors(reqId) {
    const charId = document.getElementById('fr-search-char')?.value || '';
    const gender = document.getElementById('fr-search-gender')?.value || '';
    const q = document.getElementById('fr-search-q')?.value.trim() || '';
    const language = document.getElementById('fr-search-lang')?.value.trim() || '';
    const city = document.getElementById('fr-search-city')?.value.trim() || '';
    const qs = new URLSearchParams({ characterId: charId, gender, q, language, city });
    const list = await EW.api(`/api/dashboard/face-requests/${reqId}/actors/search?` + qs.toString());
    st.searchActors = list || [];
    st.selectedArtistIds = new Set();
    const box = document.getElementById('fr-actor-results');
    if (!box) return;
    box.innerHTML = st.searchActors.length ? st.searchActors.map(a => `
      <div style="padding:12px;border:1px solid var(--border-light);border-radius:10px;">
        <label style="display:flex;align-items:center;gap:8px;cursor:pointer;">
          <input type="checkbox" class="fr-actor-chk" value="${a.id}" onchange="window.EW_FACE_REQUESTS.toggleActorSelect(${a.id}, this.checked)">
          <strong>${esc(a.fullName)}</strong> ${a.profileVerified ? '✓' : ''}
        </label>
        <div style="font-size:0.78rem;color:var(--text-muted);margin-top:3px;">${esc(a.gender)}, ${a.age} yrs · ${esc(a.city || '')} · ${esc(a.languages || '')}</div>
        <div style="font-size:0.76rem;margin:4px 0 8px;">${esc(a.skills || a.category || '')}</div>
        <div style="display:flex;gap:6px;flex-wrap:wrap;">
          <button type="button" class="btn btn-primary btn-sm" onclick="window.EW_FACE_REQUESTS.invite(${reqId}, ${Number(charId)}, ${a.id}, 'SELF_TAPE')">Invite Self-Tape</button>
          <button type="button" class="btn btn-outline-dark btn-sm" onclick="window.EW_FACE_REQUESTS.invite(${reqId}, ${Number(charId)}, ${a.id}, 'IN_PERSON')">Invite In-Person</button>
        </div>
      </div>
    `).join('') : '<p style="font-size:0.84rem;color:var(--text-muted);">No actors matched the criteria.</p>';
  }

  function openReviewModal(reqId) {
    const r = st.requests.find(x => x.id === reqId);
    if (!r) return;
    const modal = document.getElementById('fr-cc-review-modal');
    const body = document.getElementById('fr-cc-review-modal-body');
    if (!modal || !body) return;
    const isSent = r.status === 'SENT';
    const chars = r.characters || [];
    body.innerHTML = `
      <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;margin-bottom:14px;">
        <div>
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
            <h3 style="margin:0;font-size:1.3rem;">${esc(r.projectName)}</h3>
            <span class="badge ${EW.badgeClass(r.status)}">${esc(r.status)}</span>
            <span style="font-size:0.8rem;color:#94a3b8;">${esc(r.requestCode)}</span>
          </div>
          <div style="font-size:0.82rem;color:#94a3b8;margin-top:3px;">Review full project &amp; production company details before accepting or declining</div>
        </div>
        <button type="button" class="btn btn-outline-dark btn-sm" onclick="window.EW_FACE_REQUESTS.closeReviewModal()">✕ Close</button>
      </div>
      ${buildProjectAndCompanyHtml(r)}
      <div class="fr-cc-info-box" style="margin-top:14px;">
        <h4 style="margin:0 0 8px;color:#fbbf24;">🎭 Characters Requested (${chars.length})</h4>
        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:10px;">
          ${chars.map(c => `
            <div style="padding:10px 12px;border:1px solid rgba(255,255,255,0.08);border-radius:10px;background:rgba(7,11,22,0.7);">
              <strong>${esc(c.name)}</strong> <small style="color:#94a3b8;">(${c.actorsNeeded} face${c.actorsNeeded > 1 ? 's' : ''})</small>
              <div style="font-size:0.78rem;color:#cbd5e1;margin-top:3px;">${esc(c.gender)}, Age ${c.ageMin}-${c.ageMax} · ${esc(c.language || r.language || 'Any')}</div>
              ${c.roleDescription ? `<div style="font-size:0.77rem;color:#94a3b8;margin-top:3px;">${esc(c.roleDescription)}</div>` : ''}
              ${c.lookOrSkills ? `<div style="font-size:0.77rem;margin-top:3px;">Skills: ${esc(c.lookOrSkills)}</div>` : ''}
              <div style="font-size:0.8rem;color:#34d399;font-weight:700;margin-top:4px;">Budget: ${c.budgetPerActor ? inr(c.budgetPerActor) : 'Negotiable'}</div>
            </div>
          `).join('')}
        </div>
      </div>
      ${isSent ? `
        <div style="margin-top:16px;padding-top:14px;border-top:1px solid rgba(255,255,255,0.12);display:flex;flex-direction:column;gap:10px;">
          <div>
            <label class="form-label" style="font-size:0.78rem;color:#94a3b8;">Rejection Reason (required only if declining)</label>
            <input id="fr-modal-reject-reason" class="form-control" placeholder="Optional reason if declining request...">
          </div>
          <div style="display:flex;justify-content:flex-end;gap:10px;flex-wrap:wrap;">
            <button type="button" class="btn btn-outline-dark btn-sm" style="color:#f87171;" onclick="window.EW_FACE_REQUESTS.respondFromModal(${r.id}, 'REJECT')">✕ Reject Request</button>
            <button type="button" class="btn btn-primary btn-sm" onclick="window.EW_FACE_REQUESTS.respondFromModal(${r.id}, 'ACCEPT')">✓ Accept Request</button>
          </div>
        </div>` : `
        <div style="margin-top:14px;display:flex;justify-content:flex-end;gap:8px;flex-wrap:wrap;">
          ${r.status !== 'REJECTED' ? `<button type="button" class="btn btn-primary btn-sm" onclick="window.EW_FACE_REQUESTS.closeReviewModal();window.EW_FACE_REQUESTS.setTab('casting-call')">📢 Casting Call &rarr;</button>` : ''}
          <button type="button" class="btn btn-outline-dark btn-sm" onclick="window.EW_FACE_REQUESTS.closeReviewModal()">Done</button>
        </div>`}`;
    modal.classList.add('open');
  }

  window.EW_FACE_REQUESTS = {
    render,
    renderMessagesHub: renderCcMessagesHub,
    select: async (id, showPopup) => {
      st.selectedId = id;
      await render();
      if (showPopup) openReviewModal(id);
    },
    openReviewModal,
    closeReviewModal: () => { document.getElementById('fr-cc-review-modal')?.classList.remove('open'); },
    respondFromModal: async (id, action) => {
      const reason = document.getElementById('fr-modal-reject-reason')?.value.trim() || '';
      if (action === 'REJECT' && !reason) { toast('Please enter a reason to reject.', true); return; }
      await EW.api(`/api/dashboard/face-requests/${id}/respond`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ action, reason })
      });
      document.getElementById('fr-cc-review-modal')?.classList.remove('open');
      toast('Face Request ' + action + 'ED');
      window.refreshDashboardOverview?.().catch(() => {});
      await render();
    },
    openTab: async (reqId, tab) => {
      if (reqId) st.selectedId = Number(reqId);
      if (tab) st.activeSubTab = tab;
      if (window.switchSection) {
        await window.switchSection('face-requests');
      } else {
        await render();
      }
    },
    setTab: (tab) => { st.activeSubTab = tab; render(); },
    toggleActorSelect: (id, checked) => {
      if (checked) st.selectedArtistIds.add(id); else st.selectedArtistIds.delete(id);
      const bar = document.getElementById('fr-batch-bar');
      const cnt = document.getElementById('fr-batch-count');
      if (cnt) cnt.textContent = String(st.selectedArtistIds.size);
      if (bar) bar.style.display = st.selectedArtistIds.size > 0 ? 'flex' : 'none';
    },
    sendBatchInvites: async (reqId) => {
      const charId = Number(document.getElementById('fr-search-char')?.value);
      const auditionMode = document.getElementById('fr-batch-mode')?.value || 'SELF_TAPE';
      const inviteMessage = document.getElementById('fr-batch-msg')?.value.trim() || '';
      await EW.api(`/api/dashboard/face-requests/${reqId}/auditions/invite-batch`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ characterId: charId, artistIds: Array.from(st.selectedArtistIds), auditionMode, inviteMessage })
      });
      toast('Audition requests sent!');
      await render();
    },
    saveCastingCall: async (reqId, publishNow) => {
      await EW.api(`/api/dashboard/face-requests/${reqId}/casting-call`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          title: document.getElementById('cc-post-title')?.value,
          auditionLocation: document.getElementById('cc-post-audloc')?.value,
          synopsis: document.getElementById('cc-post-syn')?.value,
          publishNow
        })
      });
      toast(publishNow ? 'Casting Call published LIVE!' : 'Casting Call draft saved!');
      window.refreshDashboardOverview?.().catch(() => {});
      await render();
    },
    setCastingCallStatus: async (reqId, status) => {
      await EW.api(`/api/dashboard/face-requests/${reqId}/casting-call/status`, {
        method: 'PATCH', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ status })
      });
      toast('Casting Call marked ' + status);
      window.refreshDashboardOverview?.().catch(() => {});
      await render();
    },
    reviewApp: async (reqId, appId, action) => {
      const notes = prompt('Casting note for applicant:', '') || '';
      await EW.api(`/api/dashboard/face-requests/${reqId}/applications/${appId}/review`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ action, notes })
      });
      toast('Application updated: ' + action);
      await render();
    },
    respond: async (id, action) => {
      const reason = action === 'REJECT' ? (prompt('Required reason for rejecting Face Request:', '') || '') : '';
      if (action === 'REJECT' && !reason.trim()) { toast('Rejection reason is required.', true); return; }
      await EW.api(`/api/dashboard/face-requests/${id}/respond`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ action, reason })
      });
      toast('Face Request ' + action + 'ED');
      window.refreshDashboardOverview?.().catch(() => {});
      await render();
    },
    searchActors,
    invite: async (reqId, characterId, artistId, auditionMode) => {
      await EW.api(`/api/dashboard/face-requests/${reqId}/auditions/invite-batch`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ characterId, artistIds: [artistId], auditionMode })
      });
      toast('Actor invited (Zero fee)!');
      await render();
    },
    recordResult: async (reqId, auditionId) => {
      const rating = prompt('Audition rating (1-5):', '5');
      if (rating === null) return;
      const notes = prompt('Evaluation notes:', 'Strong screen presence.');
      const selfTapeVideoUrl = prompt('Audition video / Self-tape URL (optional):', '') || '';
      await EW.api(`/api/dashboard/face-requests/${reqId}/auditions/${auditionId}/result`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ rating: Number(rating || 5), notes: notes || '', status: 'COMPLETED', selfTapeVideoUrl })
      });
      toast('Audition completed & rated!');
      await render();
    },
    shortlist: async (reqId, characterId, artistId, auditionId) => {
      const castingNotes = prompt('Note for Production Company:', 'Top performer matching character brief.');
      if (castingNotes === null) return;
      await EW.api(`/api/dashboard/face-requests/${reqId}/shortlist`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ characterId, artistId, auditionId, castingNotes })
      });
      toast('Actor shortlisted!');
      await render();
    },
    shareSelected: async (reqId) => {
      const ids = Array.from(document.querySelectorAll('.fr-share-cb:checked')).map(cb => Number(cb.value));
      if (!ids.length) { toast('Select at least one shortlisted profile.', true); return; }
      await EW.api(`/api/dashboard/face-requests/${reqId}/share`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ shortlistIds: ids })
      });
      toast('Shortlisted profiles sent to Production!');
      await render();
    },
    askActorPermission: async (shortlistedProfileId) => {
      if (!confirm('Ask this actor: "Allow sharing your contact details with the Production Company?"')) return;
      try {
        await EW.api(`/api/casting/contact-release/${shortlistedProfileId}/request-consent`, { method: 'POST' });
        toast('Permission request sent to actor! Contact details will be released automatically once they Allow (after fee is paid).');
        await render();
      } catch (err) { toast(err.message || 'Unable to send permission request.', true); }
    },
    sendBookingOffer: async (reqId, spId, roleName, defaultAdv) => {
      const totalFee = prompt('Total Actor Fee (INR) for ' + roleName + ':', String(defaultAdv * 2));
      if (!totalFee) return;
      const advance = prompt('Advance Amount (INR):', String(defaultAdv));
      if (!advance) return;
      const termsNote = prompt('Booking terms / shoot notes:', 'Zero fee policy. Advance escrow-backed.') || '';
      await EW.api(`/api/dashboard/face-requests/${reqId}/booking-offers`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ shortlistedProfileId: spId, roleName, totalFeeAmount: totalFee, advanceAmount: advance, termsNote })
      });
      toast('Booking Offer sent to confirmed candidate!');
      await render();
    },
    complete: async (reqId) => {
      await EW.api(`/api/dashboard/face-requests/${reqId}/complete`, { method: 'POST' });
      toast('Face Request marked Completed!');
      window.refreshDashboardOverview?.().catch(() => {});
      await render();
    },
    sendMessage: async (reqId) => {
      const inp = document.getElementById('fr-cc-msg-inp');
      const file = document.getElementById('fr-cc-msg-file')?.files?.[0];
      const body = inp?.value.trim() || '';
      if (!body && !file) return;
      const fd = new FormData();
      fd.append('body', body);
      if (file) fd.append('attachmentFile', file);
      await EW.api(`/api/dashboard/face-requests/${reqId}/messages`, { method: 'POST', body: fd });
      await render();
    },
    openInboxThread: (reqId, artistId) => { st.inboxActiveReqId = reqId; st.inboxActiveArtistId = artistId; renderCcMessagesHub(); },
    sendInboxMsg: async (reqId, artistId) => {
      const body = document.getElementById('cc-inb-msg')?.value.trim() || '';
      const file = document.getElementById('cc-inb-file')?.files?.[0];
      if (!body && !file) return;
      const fd = new FormData();
      fd.append('body', body);
      if (artistId) fd.append('artistId', artistId);
      if (file) fd.append('attachmentFile', file);
      await EW.api(`/api/dashboard/face-requests/${reqId}/messages`, { method: 'POST', body: fd });
      await renderCcMessagesHub();
    },

    // ==================== STANDALONE CC SUB-MODULE: SEND TO PRODUCTION ====================
    renderSendToProductionHub: async (filterReqId) => {
      ensureStyles();
      const main = document.getElementById('dash-view');
      if (!main) return;
      main.innerHTML = '<div class="card" style="padding:28px;">Loading Send to Production...</div>';
      const list = (await EW.api('/api/dashboard/face-requests?status=ALL')) || [];
      st.requests = list;
      const active = list.filter(r => !['SENT', 'REJECTED'].includes(String(r.status || '').toUpperCase()));
      const selectedReq = filterReqId ? active.find(r => Number(r.id) === Number(filterReqId)) : null;
      const shown = selectedReq ? [selectedReq] : active;
      const nonEmpty = selectedReq ? shown : shown.filter(r => (r.shortlistedProfiles || []).length > 0);
      main.innerHTML = `
        <div class="fr-cc-wrap">
          <div class="card" style="padding:18px 20px;">
            <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
              <div>
                <h2 style="margin:0 0 4px;">Send to Production</h2>
                <p style="margin:0;color:var(--text-muted);font-size:0.86rem;">Shortlisted artists shared (or ready to share) with Production Companies. Track Sent, Confirmed, On Hold, or Rejected status and Send More.</p>
              </div>
              <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
                <div style="display:inline-flex;gap:4px;padding:3px;border:1px solid #E5E7EB;border-radius:10px;background:#F9FAFB;">
                  <button type="button" class="btn btn-outline-dark btn-sm" style="padding:5px 12px;font-size:0.78rem;border-color:transparent !important;" onclick="switchSection('selection')">Shortlist</button>
                  <button type="button" class="btn btn-primary btn-sm" style="padding:5px 12px;font-size:0.78rem;" onclick="switchSection('send-to-production')">Send to Production</button>
                </div>
                <select class="form-select" style="width:auto;min-width:210px;" onchange="window.EW_FACE_REQUESTS.renderSendToProductionHub(this.value || null)">
                  <option value="">All Accepted Projects (${active.length})</option>
                  ${active.map(r => `<option value="${r.id}" ${selectedReq && selectedReq.id === r.id ? 'selected' : ''}>${esc(r.projectName)} (${esc(r.productionHouseName)}) — ${(r.shortlistedProfiles || []).length}</option>`).join('')}
                </select>
              </div>
            </div>
          </div>
          ${nonEmpty.length ? nonEmpty.map(r => `
            <div style="margin-bottom:8px;">
              <div style="font-size:0.82rem;color:#34d399;font-weight:700;margin-bottom:6px;">🎬 ${esc(r.projectName)} — ${esc(r.productionHouseName)}</div>
              ${renderSubShortlist(r, r.auditions || [], r.shortlistedProfiles || [])}
            </div>`).join('')
            : '<div class="card" style="padding:24px;color:var(--text-muted);">No shortlisted profiles ready to send yet. Shortlist evaluated actors from Auditions first.</div>'}
        </div>`;
    },

    // ==================== STANDALONE CC SUB-MODULE: CONFIRMED BY PRODUCTION ====================
    renderConfirmedByProductionHub: async (filterReqId) => {
      ensureStyles();
      const main = document.getElementById('dash-view');
      if (!main) return;
      main.innerHTML = '<div class="card" style="padding:28px;">Loading Confirmed by Production...</div>';
      const list = (await EW.api('/api/dashboard/face-requests?status=ALL')) || [];
      st.requests = list;
      const active = list.filter(r => !['SENT', 'REJECTED'].includes(String(r.status || '').toUpperCase()));
      const selectedReq = filterReqId ? active.find(r => Number(r.id) === Number(filterReqId)) : null;
      const shown = selectedReq ? [selectedReq] : active;
      const nonEmptyConfirmed = selectedReq ? shown : shown.filter(r => (r.confirmations || []).length > 0);
      main.innerHTML = `
        <div class="fr-cc-wrap">
          <div class="card" style="padding:18px 20px;">
            <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
              <div>
                <h2 style="margin:0 0 4px;">Confirmed by Production</h2>
                <p style="margin:0;color:var(--text-muted);font-size:0.86rem;">Only artists confirmed by the Production Company appear here. Send Booking Offers with role, dates, fee &amp; advance.</p>
              </div>
              <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
                <div style="display:inline-flex;gap:4px;padding:3px;border:1px solid #E5E7EB;border-radius:10px;background:#F9FAFB;">
                  <button type="button" class="btn btn-primary btn-sm" style="padding:5px 12px;font-size:0.78rem;" onclick="switchSection('confirmed-by-production')">Confirmed</button>
                  <button type="button" class="btn btn-outline-dark btn-sm" style="padding:5px 12px;font-size:0.78rem;border-color:transparent !important;" onclick="switchSection('bookings-payments')">Bookings &amp; Payments</button>
                </div>
                <select class="form-select" style="width:auto;min-width:210px;" onchange="window.EW_FACE_REQUESTS.renderConfirmedByProductionHub(this.value || null)">
                  <option value="">All Accepted Projects (${active.length})</option>
                  ${active.map(r => `<option value="${r.id}" ${selectedReq && selectedReq.id === r.id ? 'selected' : ''}>${esc(r.projectName)} (${esc(r.productionHouseName)}) — ${(r.confirmations || []).length}</option>`).join('')}
                </select>
              </div>
            </div>
          </div>
          ${nonEmptyConfirmed.length ? nonEmptyConfirmed.map(r => `
            <div style="margin-bottom:8px;">
              <div style="font-size:0.82rem;color:#34d399;font-weight:700;margin-bottom:6px;">🎬 ${esc(r.projectName)} — ${esc(r.productionHouseName)}</div>
              ${renderSubConfirmed(r, r.confirmations || [], r.bookingOffers || [])}
            </div>`).join('')
            : '<div class="card" style="padding:24px;color:var(--text-muted);">No confirmed candidates from Production Companies yet.</div>'}
        </div>`;
    },

    // ==================== STANDALONE CC SUB-MODULE: BOOKINGS & PAYMENTS ====================
    renderBookingsAndPaymentsHub: async (filterReqId) => {
      ensureStyles();
      const main = document.getElementById('dash-view');
      if (!main) return;
      main.innerHTML = '<div class="card" style="padding:28px;">Loading Bookings &amp; Payments...</div>';
      const list = (await EW.api('/api/dashboard/face-requests?status=ALL')) || [];
      st.requests = list;
      const active = list.filter(r => !['SENT', 'REJECTED'].includes(String(r.status || '').toUpperCase()));
      const selectedReq = (filterReqId ? active.find(r => Number(r.id) === Number(filterReqId)) : null) || active[0] || null;
      main.innerHTML = `
        <div class="fr-cc-wrap">
          <div class="card" style="padding:18px 20px;">
            <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
              <div>
                <h2 style="margin:0 0 4px;">Bookings &amp; Payments</h2>
                <p style="margin:0;color:var(--text-muted);font-size:0.86rem;">Manage Booking Offers (Offer Sent, Accepted, Advance Paid, Confirmed), Agreements, Razorpay payments, ledger &amp; invoices.</p>
              </div>
              <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
                <div style="display:inline-flex;gap:4px;padding:3px;border:1px solid #E5E7EB;border-radius:10px;background:#F9FAFB;">
                  <button type="button" class="btn btn-outline-dark btn-sm" style="padding:5px 12px;font-size:0.78rem;border-color:transparent !important;" onclick="switchSection('confirmed-by-production')">Confirmed</button>
                  <button type="button" class="btn btn-primary btn-sm" style="padding:5px 12px;font-size:0.78rem;" onclick="switchSection('bookings-payments')">Bookings &amp; Payments</button>
                </div>
                <select class="form-select" style="width:auto;min-width:220px;" onchange="window.EW_FACE_REQUESTS.renderBookingsAndPaymentsHub(this.value || null)">
                  ${active.map(r => `<option value="${r.id}" ${selectedReq && selectedReq.id === r.id ? 'selected' : ''}>${esc(r.projectName)} (${esc(r.productionHouseName)})</option>`).join('')}
                </select>
              </div>
            </div>
          </div>
          ${selectedReq ? renderSubBookingsAndFinance(selectedReq, selectedReq.bookingOffers || [])
            : '<div class="card" style="padding:24px;color:var(--text-muted);">No accepted Face Request projects yet.</div>'}
        </div>`;
      if (selectedReq && window.EW_FACE_FINANCE) {
        window.EW_FACE_FINANCE.renderFinancePanel(selectedReq.id);
      }
    }
  };
})();
