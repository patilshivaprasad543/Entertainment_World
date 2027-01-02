(function () {
  'use strict';

  const st = {
    actorReqs: [],
    phHouses: [],
    myPitches: [],
    writerTab: 'browse',
    writerQ: ''
  };

  function esc(v) {
    return String(v ?? '').replace(/[&<>"']/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
  }
  function fmtDate(dt) {
    if (!dt) return '';
    try { return new Date(dt).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' }); }
    catch (_) { return String(dt); }
  }
  function toast(msg, isErr) {
    let el = document.getElementById('ew-pro-conn-toast');
    if (!el) {
      el = document.createElement('div');
      el.id = 'ew-pro-conn-toast';
      el.style.cssText = 'position:fixed;right:20px;bottom:20px;z-index:9999;padding:10px 16px;border-radius:10px;font-weight:600;font-size:0.84rem;color:#fff;box-shadow:0 10px 25px rgba(0,0,0,0.2);';
      document.body.appendChild(el);
    }
    el.textContent = msg;
    el.style.background = isErr ? '#991B1B' : '#065F46';
    el.style.display = 'block';
    setTimeout(() => { el.style.display = 'none'; }, 3200);
  }
  async function api(url, opts) {
    const headers = { ...(opts?.headers || {}) };
    if (opts?.body && typeof opts.body === 'string' && !headers['Content-Type']) {
      headers['Content-Type'] = 'application/json';
    }
    const res = await fetch(url, { credentials: 'same-origin', ...opts, headers });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.message || data.error || 'Request failed');
    return data;
  }
  function pillStyle(status) {
    const s = String(status || '').toUpperCase();
    if (['ACCEPTED', 'HIRED', 'SHORTLISTED'].includes(s)) return 'background:#ECFDF5;color:#065F46;border:1px solid #A7F3D0;';
    if (['DECLINED', 'REJECTED'].includes(s)) return 'background:#FEF2F2;color:#991B1B;border:1px solid #FECACA;';
    if (['AUDITION_SCHEDULED'].includes(s)) return 'background:#EFF6FF;color:#1D4ED8;border:1px solid #BFDBFE;';
    return 'background:#FFFBEB;color:#92400E;border:1px solid #FDE68A;';
  }
  function ensureModal(html) {
    let bg = document.getElementById('ew-pro-conn-modal');
    if (!bg) {
      bg = document.createElement('div');
      bg.id = 'ew-pro-conn-modal';
      bg.style.cssText = 'position:fixed;inset:0;background:rgba(17,24,39,0.52);z-index:9990;display:flex;align-items:center;justify-content:center;padding:16px;';
      bg.addEventListener('click', (e) => { if (e.target === bg) bg.remove(); });
      document.body.appendChild(bg);
    }
    bg.innerHTML = `<div style="width:100%;max-width:600px;max-height:90vh;overflow-y:auto;background:#fff;color:#111827;border-radius:16px;padding:22px 24px;box-shadow:0 24px 60px rgba(0,0,0,0.25);">${html}</div>`;
  }
  function closeModal() {
    document.getElementById('ew-pro-conn-modal')?.remove();
  }

  // ==================== 1. ACTOR CONNECTION REQUESTS ====================

  async function renderActorRequests() {
    const root = document.getElementById('pro-ph-actor-requests-root');
    if (!root) return;
    root.innerHTML = '<div class="ew-panel">Loading Production House connection requests...</div>';
    try {
      st.actorReqs = await api('/api/actor/connections').catch(() => []);
      const badge = document.getElementById('ph-actor-req-badge');
      if (badge) {
        const pending = st.actorReqs.filter(r => r.status === 'REQUESTED').length;
        badge.textContent = String(pending);
        badge.hidden = pending === 0;
      }
      root.innerHTML = `
        <div class="ew-page-header" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
          <div>
            <h1 style="margin:0 0 4px;">Production House Requests</h1>
            <p class="ew-page-subtitle" style="margin:0;">Direct role invitations, audition schedules, and hiring status from verified Production Houses.</p>
          </div>
          <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="window.PRO_PH.renderActorRequests()">Refresh</button>
        </div>
        ${st.actorReqs.length ? st.actorReqs.map(r => `
          <div class="ew-panel" style="margin-bottom:14px;">
            <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:12px;">
              <div style="flex:1;min-width:250px;">
                <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
                  <strong style="font-size:1rem;">${esc(r.productionHouseName || 'Production House')}</strong>
                  <span style="padding:2px 9px;border-radius:999px;font-size:0.72rem;font-weight:600;${pillStyle(r.status)}">${esc(String(r.status || '').replace(/_/g, ' '))}</span>
                </div>
                <div style="margin-top:4px;font-size:0.86rem;font-weight:600;color:#8B1A1A;">
                  Role: ${esc(r.roleName)}${r.projectTitle ? ' · Project: ' + esc(r.projectTitle) : ''}
                </div>
                ${r.message ? `<p style="margin:6px 0 0;font-size:0.84rem;color:#374151;">${esc(r.message)}</p>` : ''}
                ${r.auditionMode || r.auditionDateTime ? `
                  <div style="margin-top:10px;padding:10px 12px;border-radius:10px;background:#F9FAFB;border:1px solid #E5E7EB;font-size:0.82rem;">
                    <strong>Audition Scheduled:</strong> ${esc(r.auditionMode === 'STUDIO_SLOT' ? 'Studio Slot' : 'Online Split-Screen')}
                    ${r.auditionDateTime ? ' · ' + esc(fmtDate(r.auditionDateTime)) : ''}
                    ${r.auditionLocationOrLink ? `<div><strong>Venue / Link:</strong> ${esc(r.auditionLocationOrLink)}</div>` : ''}
                    ${r.scriptInstructions ? `<div><strong>Script Instructions:</strong> ${esc(r.scriptInstructions)}</div>` : ''}
                  </div>
                ` : ''}
              </div>
              <div style="display:flex;gap:8px;flex-wrap:wrap;">
                ${r.status === 'REQUESTED' ? `
                  <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" onclick="window.PRO_PH.respondActorReq(${r.id}, 'ACCEPT')">Accept</button>
                  <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="window.PRO_PH.respondActorReq(${r.id}, 'DECLINE')">Decline</button>
                ` : ''}
                ${r.status === 'HIRED' ? `<span style="padding:4px 10px;border-radius:999px;font-size:0.75rem;font-weight:700;background:#ECFDF5;color:#065F46;border:1px solid #A7F3D0;">Confirmed / Hired</span>` : ''}
              </div>
            </div>
          </div>
        `).join('') : `<div class="ew-panel" style="text-align:center;padding:34px;color:#6B7280;">No direct connection requests from Production Houses yet.</div>`}
      `;
    } catch (err) {
      root.innerHTML = `<div class="ew-panel" style="color:#991B1B;">${esc(err.message)}</div>`;
    }
  }

  // ==================== 2. STORY WRITER: PITCH TO PRODUCTION HOUSES ====================

  async function renderStoryPitchView() {
    const root = document.getElementById('pro-story-pitch-houses-root');
    if (!root) return;
    root.innerHTML = '<div class="ew-panel">Loading Pitch to Production Houses...</div>';
    try {
      const [houses, pitches, actorReqs] = await Promise.all([
        api('/api/writer/story-pitches/production-houses?q=' + encodeURIComponent(st.writerQ || '')).catch(() => []),
        api('/api/writer/story-pitches').catch(() => []),
        api('/api/actor/connections').catch(() => [])
      ]);
      st.phHouses = Array.isArray(houses) ? houses : [];
      st.myPitches = Array.isArray(pitches) ? pitches : [];
      st.actorReqs = Array.isArray(actorReqs) ? actorReqs : [];
      const badge = document.getElementById('ph-actor-req-badge');
      if (badge) {
        const pending = st.actorReqs.filter(r => r.status === 'REQUESTED').length;
        badge.textContent = String(pending);
        badge.hidden = pending === 0;
      }

      root.innerHTML = `
        <div class="ew-page-header" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
          <div>
            <h1 style="margin:0 0 4px;">Pitch to Production Houses</h1>
            <p class="ew-page-subtitle" style="margin:0;">Browse verified Production Houses, submit story concepts, and manage incoming Production House requests.</p>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="button" class="ew-btn ${st.writerTab === 'browse' ? 'ew-btn-primary' : 'ew-btn-outline'} ew-btn-sm" onclick="window.PRO_PH.setWriterTab('browse')">Production Houses</button>
            <button type="button" class="ew-btn ${st.writerTab === 'mine' ? 'ew-btn-primary' : 'ew-btn-outline'} ew-btn-sm" onclick="window.PRO_PH.setWriterTab('mine')">My Story Pitches (${st.myPitches.length})</button>
            <button type="button" class="ew-btn ${st.writerTab === 'incoming' ? 'ew-btn-primary' : 'ew-btn-outline'} ew-btn-sm" onclick="window.PRO_PH.setWriterTab('incoming')">Production House Requests (${st.actorReqs.length})</button>
          </div>
        </div>

        ${st.writerTab === 'incoming' ? `
          ${st.actorReqs.length ? st.actorReqs.map(r => `
            <div class="ew-panel" style="margin-bottom:14px;">
              <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:12px;">
                <div style="flex:1;min-width:250px;">
                  <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
                    <strong style="font-size:1rem;">${esc(r.productionHouseName || 'Production House')}</strong>
                    <span style="padding:2px 9px;border-radius:999px;font-size:0.72rem;font-weight:600;${pillStyle(r.status)}">${esc(String(r.status || '').replace(/_/g, ' '))}</span>
                  </div>
                  <div style="margin-top:4px;font-size:0.86rem;font-weight:600;color:#8B1A1A;">
                    Role: ${esc(r.roleName)}${r.projectTitle ? ' · Project: ' + esc(r.projectTitle) : ''}
                  </div>
                  ${r.message ? `<p style="margin:6px 0 0;font-size:0.84rem;color:#374151;">${esc(r.message)}</p>` : ''}
                  ${r.auditionMode || r.auditionDateTime ? `
                    <div style="margin-top:10px;padding:10px 12px;border-radius:10px;background:#F9FAFB;border:1px solid #E5E7EB;font-size:0.82rem;">
                      <strong>Audition Scheduled:</strong> ${esc(r.auditionMode === 'STUDIO_SLOT' ? 'Studio Slot' : 'Online Split-Screen')}
                      ${r.auditionDateTime ? ' · ' + esc(fmtDate(r.auditionDateTime)) : ''}
                      ${r.auditionLocationOrLink ? `<div><strong>Venue / Link:</strong> ${esc(r.auditionLocationOrLink)}</div>` : ''}
                      ${r.scriptInstructions ? `<div><strong>Script Instructions:</strong> ${esc(r.scriptInstructions)}</div>` : ''}
                    </div>
                  ` : ''}
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;">
                  ${r.status === 'REQUESTED' ? `
                    <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" onclick="window.PRO_PH.respondActorReq(${r.id}, 'ACCEPT')">Accept</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="window.PRO_PH.respondActorReq(${r.id}, 'DECLINE')">Decline</button>
                  ` : ''}
                  ${r.status === 'HIRED' ? `<span style="padding:4px 10px;border-radius:999px;font-size:0.75rem;font-weight:700;background:#ECFDF5;color:#065F46;border:1px solid #A7F3D0;">Confirmed / Hired</span>` : ''}
                </div>
              </div>
            </div>
          `).join('') : `<div class="ew-panel" style="text-align:center;padding:34px;color:#6B7280;">No direct connection requests from Production Houses yet.</div>`}
        ` : st.writerTab === 'browse' ? `
          <div class="ew-panel" style="display:flex;gap:10px;align-items:center;margin-bottom:14px;">
            <input id="writer-ph-q" class="ew-input" placeholder="Search verified production houses by name or city..." value="${esc(st.writerQ)}">
            <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" onclick="window.PRO_PH.searchPh()">Search</button>
          </div>
          ${st.phHouses.length ? `
            <div style="display:grid;grid-template-columns:repeat(auto-fill,minmax(280px,1fr));gap:14px;">
              ${st.phHouses.map((ph, idx) => {
                const isMain = Boolean(ph.mainProductionHouse);
                return `
                <div class="ew-panel" style="display:flex;flex-direction:column;gap:8px;margin:0;${isMain ? 'border:1.5px solid #8B1A1A;box-shadow:0 4px 16px rgba(139,26,26,0.10);background:linear-gradient(180deg,#FEF2F2 0%,#FFFFFF 48%);' : ''}">
                  <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:10px;">
                    <div style="min-width:0;flex:1;">
                      <strong style="font-size:0.98rem;display:block;line-height:1.25;">${esc(ph.companyName)}</strong>
                      <div style="font-size:0.77rem;color:${isMain ? '#8B1A1A' : '#6B7280'};font-weight:${isMain ? '600' : '400'};margin-top:2px;">
                        ${isMain ? 'Platform Owner · Official Main Studio' : 'Registered Production House'}
                      </div>
                      <div style="font-size:0.78rem;color:#6B7280;margin-top:1px;">${esc(ph.companyType || '')}${ph.city ? ' · ' + esc(ph.city) : ''}</div>
                    </div>
                    <div style="display:flex;flex-direction:column;align-items:flex-end;gap:4px;flex-shrink:0;">
                      ${isMain ? `<span style="padding:2px 9px;border-radius:999px;font-size:0.68rem;font-weight:700;background:#8B1A1A;color:#FFFFFF;white-space:nowrap;letter-spacing:0.02em;">&#9733; Official Owner</span>` : ''}
                      <span style="padding:2px 9px;border-radius:999px;font-size:0.68rem;font-weight:700;background:#ECFDF5;color:#065F46;border:1px solid #A7F3D0;white-space:nowrap;">Verified</span>
                    </div>
                  </div>
                  <p style="margin:2px 0 6px;font-size:0.82rem;color:#374151;flex:1;">${esc(ph.description || 'Verified production house accepting story concepts.')}</p>
                  <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" onclick="window.PRO_PH.openPitchModal(${idx})">Send Story Request</button>
                </div>`;
              }).join('')}
            </div>
          ` : `<div class="ew-panel" style="text-align:center;padding:34px;color:#6B7280;">No verified Production Houses found.</div>`}
        ` : `
          ${st.myPitches.length ? st.myPitches.map(p => `
            <div class="ew-panel" style="margin-bottom:14px;">
              <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:12px;">
                <div style="flex:1;min-width:250px;">
                  <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
                    <strong style="font-size:1rem;">${esc(p.workingTitle)}</strong>
                    <span style="padding:2px 9px;border-radius:999px;font-size:0.72rem;font-weight:600;${pillStyle(p.status)}">${esc(p.status)}</span>
                    <span style="font-size:0.76rem;color:#6B7280;">${esc(p.genre)} · ${esc(p.language)}</span>
                  </div>
                  <div style="margin-top:4px;font-size:0.8rem;color:#6B7280;">To: <strong>${esc(p.productionHouseName || 'Production House')}</strong> · Submitted ${esc(fmtDate(p.submittedAt))}</div>
                  <p style="margin:6px 0 2px;font-size:0.84rem;"><strong>Logline:</strong> ${esc(p.logline)}</p>
                  ${p.declineNote ? `<div style="margin-top:4px;font-size:0.8rem;color:#991B1B;">Note: ${esc(p.declineNote)}</div>` : ''}
                </div>
                <div>
                  ${p.status === 'ACCEPTED' ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" onclick="window.PRO_PH.openPitchChat(${p.id}, '${esc(p.productionHouseName || 'Production House')}', '${esc(p.workingTitle)}')">Open Chat</button>` : ''}
                </div>
              </div>
            </div>
          `).join('') : `<div class="ew-panel" style="text-align:center;padding:34px;color:#6B7280;">You have not submitted any story pitches yet.</div>`}
        `}
      `;
    } catch (err) {
      root.innerHTML = `<div class="ew-panel" style="color:#991B1B;">${esc(err.message)}</div>`;
    }
  }

  window.PRO_PH = {
    renderActorRequests,
    renderStoryPitchView,
    async respondActorReq(id, action) {
      const note = action === 'DECLINE' ? (prompt('Optional note:') || '') : '';
      try {
        await api(`/api/actor/connections/${id}/respond`, { method: 'POST', body: JSON.stringify({ action, note }) });
        toast(action === 'ACCEPT' ? 'Connection accepted!' : 'Request declined.');
        if (st.writerTab === 'incoming') renderStoryPitchView();
        else renderActorRequests();
      } catch (err) { toast(err.message, true); }
    },
    setWriterTab(t) { st.writerTab = t; renderStoryPitchView(); },
    searchPh() { st.writerQ = document.getElementById('writer-ph-q')?.value || ''; renderStoryPitchView(); },
    openPitchModal(idx) {
      const ph = st.phHouses[idx];
      if (!ph) return;
      ensureModal(`
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
          <h3 style="margin:0;">Send Story Request — ${esc(ph.companyName)}</h3>
          <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="document.getElementById('ew-pro-conn-modal').remove()">Close</button>
        </div>
        <form id="ew-story-pitch-form" style="display:grid;gap:11px;">
          <div><label style="font-size:0.78rem;font-weight:600;display:block;margin-bottom:4px;">Working Title *</label><input name="workingTitle" required style="width:100%;padding:8px 11px;border:1px solid #D1D5DB;border-radius:8px;"></div>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
            <div><label style="font-size:0.78rem;font-weight:600;display:block;margin-bottom:4px;">Genre *</label><input name="genre" placeholder="Drama, Thriller..." required style="width:100%;padding:8px 11px;border:1px solid #D1D5DB;border-radius:8px;"></div>
            <div><label style="font-size:0.78rem;font-weight:600;display:block;margin-bottom:4px;">Language *</label><input name="language" placeholder="Hindi, Tamil..." required style="width:100%;padding:8px 11px;border:1px solid #D1D5DB;border-radius:8px;"></div>
          </div>
          <div><label style="font-size:0.78rem;font-weight:600;display:block;margin-bottom:4px;">Logline (1–2 lines) *</label><textarea name="logline" rows="2" required style="width:100%;padding:8px 11px;border:1px solid #D1D5DB;border-radius:8px;"></textarea></div>
          <div><label style="font-size:0.78rem;font-weight:600;display:block;margin-bottom:4px;">Short Synopsis</label><textarea name="shortSynopsis" rows="3" style="width:100%;padding:8px 11px;border:1px solid #D1D5DB;border-radius:8px;"></textarea></div>
          <div><label style="font-size:0.78rem;font-weight:600;display:block;margin-bottom:4px;">Pitch Deck / Treatment PDF (optional)</label><input type="file" name="pitchDeckFile" accept=".pdf,application/pdf" style="width:100%;font-size:0.82rem;"></div>
          <div style="font-size:0.76rem;color:#6B7280;">Automatically stamped with submission date &amp; time on our server.</div>
          <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:4px;">
            <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="document.getElementById('ew-pro-conn-modal').remove()">Cancel</button>
            <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">Submit Story Pitch</button>
          </div>
        </form>
      `);
      document.getElementById('ew-story-pitch-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const fd = new FormData(e.target);
        fd.append('productionHouseId', ph.id);
        try {
          const res = await fetch('/api/writer/story-pitches', { method: 'POST', credentials: 'same-origin', body: fd });
          const data = await res.json().catch(() => ({}));
          if (!res.ok) throw new Error(data.message || data.error || 'Submission failed');
          closeModal();
          toast('Story pitch submitted!');
          st.writerTab = 'mine';
          renderStoryPitchView();
        } catch (err) { toast(err.message, true); }
      });
    },
    async openPitchChat(id, phName, title) {
      const msgs = await api(`/api/writer/story-pitches/${id}/messages`).catch(() => []);
      ensureModal(`
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
          <h3 style="margin:0;">${esc(title)} — ${esc(phName)}</h3>
          <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="document.getElementById('ew-pro-conn-modal').remove()">Close</button>
        </div>
        <div style="border:1px solid #E5E7EB;border-radius:10px;background:#F9FAFB;padding:12px;max-height:280px;overflow-y:auto;display:flex;flex-direction:column;gap:8px;">
          ${msgs.length ? msgs.map(m => `
            <div style="padding:8px 12px;border-radius:10px;max-width:82%;font-size:0.84rem;${m.senderRole === 'WRITER' ? 'align-self:flex-end;background:#FEF2F2;border:1px solid rgba(139,26,26,0.22);' : 'background:#FFFFFF;border:1px solid #E5E7EB;'}">
              <div style="font-size:0.72rem;color:#6B7280;font-weight:600;">${esc(m.senderName || m.senderRole)}</div>
              <div>${esc(m.messageText)}</div>
            </div>
          `).join('') : '<div style="color:#6B7280;text-align:center;padding:16px;font-size:0.83rem;">No messages yet. Say hello to the production house!</div>'}
        </div>
        <form id="ew-writer-chat-form" style="display:flex;gap:8px;margin-top:12px;">
          <input name="messageText" placeholder="Write a message..." required style="flex:1;padding:8px 11px;border:1px solid #D1D5DB;border-radius:8px;">
          <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">Send</button>
        </form>
      `);
      document.getElementById('ew-writer-chat-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const text = e.target.querySelector('input[name="messageText"]')?.value?.trim();
        if (!text) return;
        try {
          await api(`/api/writer/story-pitches/${id}/messages`, { method: 'POST', body: JSON.stringify({ messageText: text }) });
          window.PRO_PH.openPitchChat(id, phName, title);
        } catch (err) { toast(err.message, true); }
      });
    }
  };

  document.addEventListener('click', (e) => {
    const btn = e.target?.closest?.('[data-view], [data-goto-view]');
    if (!btn) return;
    const view = btn.dataset.view || btn.dataset.gotoView;
    if (view === 'ph-actor-requests') setTimeout(renderActorRequests, 30);
    if (view === 'story-pitch-houses') setTimeout(renderStoryPitchView, 30);
  });
})();
