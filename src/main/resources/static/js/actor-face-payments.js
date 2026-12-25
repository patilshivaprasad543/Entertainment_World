(function () {
  'use strict';

  const localState = {
    calls: [],
    invites: [],
    wishKeys: new Set()
  };

  function esc(v) {
    return String(v ?? '').replace(/[&<>"']/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
  }
  function inr(v) {
    return '₹' + Number(v || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }
  function formatEventTimestamp(raw) {
    if (!raw) return '';
    const s = String(raw).trim();
    if (!s || s === 'Recently' || s === 'Active' || s === '—') return s;
    const hasTime = /T\d{2}:\d{2}|\s\d{2}:\d{2}/.test(s);
    const norm = s.includes(' ') && !s.includes('T') ? s.replace(' ', 'T') : s;
    const d = new Date(norm);
    if (Number.isNaN(d.getTime())) return s;
    if (hasTime) {
      return d.toLocaleString('en-IN', {
        day: '2-digit',
        month: 'short',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
        hour12: true
      });
    }
    return d.toLocaleDateString('en-IN', {
      day: '2-digit',
      month: 'short',
      year: 'numeric'
    });
  }
  function invBadgeClass(st) {
    const s = String(st || '').toUpperCase();
    if (['ACCEPTED', 'CONFIRMED', 'COMPLETED', 'ATTENDED', 'HIRED_IN_ESCROW', 'SELECTED', 'CONTRACT_SIGNED', 'OFFER_ACCEPTED'].includes(s)) return 'accepted';
    if (['REJECTED', 'DECLINED', 'CANCELLED', 'WITHDRAWN', 'OFFER_DECLINED', 'NOT_SELECTED'].includes(s)) return 'rejected';
    if (['NEGOTIATING', 'COUNTEROFFER', 'RESCHEDULED', 'RESCHEDULE_REQUESTED', 'SHORTLISTED', 'BACKUP', 'OFFER_SENT', 'AUDITION_INVITED', 'AUDITION_SCHEDULED'].includes(s)) return 'shortlisted';
    return 'review';
  }
  function formatModeLabel(mode) {
    const m = String(mode || '').trim().toUpperCase();
    if (!m) return 'Audition';
    if (m === 'SELF_TAPE' || m === 'SELF-TAPE') return 'Self-Tape';
    if (m === 'IN_PERSON' || m === 'IN-PERSON') return 'In-Person';
    if (m === 'ONLINE' || m === 'LIVE_VIDEO' || m === 'VIDEO') return 'Online';
    return m.replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, c => c.toUpperCase());
  }
  function tsMillis(raw) {
    if (!raw) return 0;
    const s = String(raw).trim();
    const norm = s.includes(' ') && !s.includes('T') ? s.replace(' ', 'T') : s;
    const t = Date.parse(norm);
    return Number.isNaN(t) ? 0 : t;
  }
  function isHistoryAuditionItem(item) {
    const st = String(item?.status || '').toUpperCase();
    const appSt = String(item?.applicationStatus || '').toUpperCase();
    if (['SELECTED', 'REJECTED', 'AUDITION_COMPLETED', 'CONTRACT_SIGNED', 'COMPLETED', 'HIRED', 'BOOKED'].includes(appSt)) {
      return true;
    }
    return !['SCHEDULED', 'INVITED', 'RESCHEDULED', 'RESCHEDULE_REQUESTED'].includes(st);
  }
  function getActiveAuditionBucket() {
    const activeTab = document.querySelector('[data-audition-bucket].active');
    return activeTab?.dataset?.auditionBucket === 'history' ? 'history' : 'new';
  }
  function updateAuditionBucketCountUi() {
    const reg = window.__ewAuditionBucketCounts?.regular || { newCount: 0, historyCount: 0 };
    const face = window.__ewAuditionBucketCounts?.face || { newCount: 0, historyCount: 0 };
    const nEl = document.getElementById('aud-bucket-new-count');
    const hEl = document.getElementById('aud-bucket-history-count');
    if (nEl) nEl.textContent = String(reg.newCount + face.newCount);
    if (hEl) hEl.textContent = String(reg.historyCount + face.historyCount);
  }
  function getActiveAuditionStatusFilter() {
    const activeChip = document.querySelector('[data-audition-inv-filter].active');
    return activeChip?.dataset?.auditionInvFilter || 'All';
  }
  function renderFaceInviteCards() {
    const box = document.getElementById('actor-face-audition-invites-box');
    if (!box) return;
    const allInv = localState.invites || [];
    let faceNewCount = 0;
    let faceHistoryCount = 0;
    allInv.forEach(i => {
      if (isHistoryAuditionItem(i)) faceHistoryCount++;
      else faceNewCount++;
    });
    window.__ewAuditionBucketCounts = window.__ewAuditionBucketCounts || {};
    window.__ewAuditionBucketCounts.face = { newCount: faceNewCount, historyCount: faceHistoryCount };
    updateAuditionBucketCountUi();
    if (!allInv.length) {
      box.innerHTML = '';
      box.hidden = true;
      return;
    }
    const bucket = getActiveAuditionBucket();
    const q = (document.getElementById('audition-inv-search')?.value || '').trim().toLowerCase();
    const modeFilter = document.getElementById('audition-inv-mode')?.value || 'All';
    const statusFilter = getActiveAuditionStatusFilter();
    const filtered = allInv.filter(i => {
      const isHist = isHistoryAuditionItem(i);
      if (bucket === 'new' && isHist) return false;
      if (bucket === 'history' && !isHist) return false;
      const st = String(i.status || '').toUpperCase();
      const modeLbl = formatModeLabel(i.auditionMode);
      const mQ = !q || [i.projectName, i.castingCompanyName, i.productionHouseName, i.characterName, i.projectType, i.locationOrInstructions, i.inviteMessage].join(' ').toLowerCase().includes(q);
      const mM = modeFilter === 'All'
        || modeLbl.toLowerCase().includes(modeFilter.toLowerCase())
        || String(i.auditionMode || '').toLowerCase().includes(modeFilter.toLowerCase().replaceAll('-', '_'))
        || (modeFilter === 'Live Video' && (modeLbl === 'Online' || st === 'ONLINE'));
      const mS = statusFilter === 'All'
        || (statusFilter === 'Pending' && ['SCHEDULED', 'INVITED'].includes(st))
        || (statusFilter === 'Accepted' && ['CONFIRMED', 'ACCEPTED', 'ATTENDED', 'COMPLETED', 'SUBMITTED'].includes(st))
        || (statusFilter === 'Negotiating' && ['RESCHEDULED', 'RESCHEDULE_REQUESTED'].includes(st))
        || (statusFilter === 'Declined' && ['CANCELLED', 'DECLINED', 'REJECTED', 'NO_RESPONSE'].includes(st));
      return mQ && mM && mS;
    }).sort((a, b) => {
      const diff = tsMillis(b.createdAt || b.updatedAt || b.respondedAt) - tsMillis(a.createdAt || a.updatedAt || a.respondedAt);
      return diff || (Number(b.id || 0) - Number(a.id || 0));
    });
    if (!filtered.length) {
      box.innerHTML = '';
      box.hidden = true;
      return;
    }
    box.hidden = false;
    box.className = 'ew-grid-2';
    box.style.marginBottom = '18px';
    box.innerHTML = filtered.map(i => {
      const saved = localState.wishKeys.has(`FACE_INVITE:${i.id}`);
      const stUpper = String(i.status || 'INVITED').toUpperCase();
      const appSt = String(i.applicationStatus || '').toUpperCase();
      const modeLabel = formatModeLabel(i.auditionMode);
      const isSelfTape = String(i.auditionMode || '').toUpperCase() === 'SELF_TAPE';
      const hasSelfTape = Boolean(i.selfTapeVideoUrl && String(i.selfTapeVideoUrl).trim());
      const loc = String(i.locationOrInstructions || '').trim();
      const isOnlineLink = /^https?:\/\//i.test(loc);
      let cardStateClass = 'is-pending';
      if (appSt === 'SELECTED' || appSt === 'CONFIRMED') cardStateClass = 'is-selected';
      else if (['CANCELLED', 'DECLINED', 'REJECTED', 'NO_RESPONSE'].includes(stUpper) || appSt === 'REJECTED') cardStateClass = 'is-cancelled';
      else if (['CONFIRMED', 'ACCEPTED', 'COMPLETED', 'ATTENDED', 'SUBMITTED'].includes(stUpper)) cardStateClass = 'is-confirmed';
      else if (['RESCHEDULED', 'RESCHEDULE_REQUESTED'].includes(stUpper)) cardStateClass = 'is-rescheduled';

      const decisionLabel = appSt === 'SELECTED' ? '🎉 Selected for Role'
        : appSt === 'SHORTLISTED' ? '★ Shortlisted by Casting Panel'
        : appSt === 'REJECTED' ? 'Not Selected for Role'
        : appSt === 'AUDITION_COMPLETED' ? '✓ Audition Evaluated'
        : '';

      const isRoleSelected = ['SELECTED', 'CONFIRMED', 'CONTRACT_SIGNED', 'COMPLETED', 'HIRED', 'BOOKED'].includes(appSt);
      const canAccept = !isRoleSelected && ['INVITED', 'SCHEDULED'].includes(stUpper);
      const needsSelfTapeOnly = !isRoleSelected && stUpper === 'ACCEPTED' && isSelfTape && !hasSelfTape;
      const receivedTs = i.createdAt || i.respondedAt || i.updatedAt || '';
      const updatedTs = i.updatedAt || i.respondedAt || '';
      const noteText = i.inviteMessage || i.characterBriefSnapshot || '';
      const ratingNum = Number(i.rating || 0);
      const safeRating = ratingNum > 0 ? Math.min(5, Math.max(0, ratingNum)) : 0;

      return `
      <article class="ew-opp-card ew-aud-card ${cardStateClass}">
        <div class="ew-aud-card-top">
          <div class="ew-aud-tags">
            <span class="module-tag">🎬 ${esc(modeLabel)}</span>
            ${i.projectType ? `<span class="ew-aud-type-pill">${esc(i.projectType)}</span>` : ''}
          </div>
          <span class="ew-badge ${invBadgeClass(i.status)}">${esc(String(i.status || 'INVITED').replaceAll('_', ' '))}</span>
        </div>
        <div class="ew-aud-title-block">
          <h3>${esc(i.projectName)}</h3>
          <div class="ew-aud-role">Role: <strong>${esc(i.characterName || 'Cast')}</strong></div>
          ${i.characterBudget != null && Number(i.characterBudget) > 0 ? `<div style="display:inline-flex;align-items:center;gap:5px;margin-top:4px;padding:3px 10px;border-radius:999px;background:#ecfdf5;border:1px solid rgba(5,150,105,0.3);color:#065f46;font-size:0.78rem;font-weight:800;">💰 Actor Payment Budget: ₹${Number(i.characterBudget).toLocaleString('en-IN')}${i.characterBudgetNote ? ' · ' + esc(i.characterBudgetNote) : ''}</div>` : ''}
        </div>
        <div class="ew-aud-meta-grid">
          <div class="ew-aud-meta-item"><span>Studio</span><strong>${esc(i.castingCompanyName || 'Casting Studio')}${i.castingCompanyVerified ? ' ✓' : ''}</strong></div>
          <div class="ew-aud-meta-item"><span>Schedule</span><strong>${esc(i.scheduledDate || 'TBA')} • ${esc(i.scheduledTime || 'TBA')}</strong></div>
          ${receivedTs ? `<div class="ew-aud-meta-item"><span>Invite Received</span><strong>${esc(formatEventTimestamp(receivedTs))}</strong></div>` : ''}
          ${updatedTs && updatedTs !== receivedTs ? `<div class="ew-aud-meta-item"><span>Last Updated</span><strong>${esc(formatEventTimestamp(updatedTs))}</strong></div>` : ''}
          ${loc ? `<div class="ew-aud-meta-item ew-aud-meta-item--full"><span>${isOnlineLink ? 'Meeting Link' : 'Venue'}</span>${isOnlineLink ? `<a class="ew-aud-link" href="${esc(loc)}" target="_blank" rel="noopener">Join Online Audition ↗</a>` : `<strong>${esc(loc)}</strong>`}</div>` : ''}
        </div>
        ${decisionLabel ? `<div class="ew-aud-decision-banner ew-aud-decision-banner--${appSt === 'REJECTED' ? 'rejected' : (appSt === 'SELECTED' ? 'selected' : 'shortlisted')}">${decisionLabel}</div>` : ''}
        ${noteText ? `<p class="ew-app-note ew-aud-note">${esc(noteText)}</p>` : ''}
        ${hasSelfTape ? `<div class="ew-aud-banner ew-aud-banner--tape">✓ Self-Tape Uploaded: <a href="${esc(i.selfTapeVideoUrl)}" target="_blank" rel="noopener">Watch Self-Tape ↗</a></div>` : ''}
        ${(safeRating || i.feedback) ? `<div class="ew-aud-eval">${safeRating ? `<strong>Panel Rating: <span class="ew-aud-stars">${'★'.repeat(safeRating)}${'☆'.repeat(5 - safeRating)}</span> (${safeRating}/5)</strong>` : ''}${i.feedback ? `<div class="ew-aud-feedback">"${esc(i.feedback)}"</div>` : ''}</div>` : ''}
        <div class="ew-aud-actions">
          ${canAccept ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" onclick="window.ACTOR_FACE_PAYMENTS.respondInvite(${i.id}, 'ACCEPT')">${isSelfTape ? 'Accept &amp; Submit Self-Tape' : 'Confirm Slot'}</button>` : ''}
          ${needsSelfTapeOnly ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" onclick="window.ACTOR_FACE_PAYMENTS.respondInvite(${i.id}, 'ACCEPT')">Upload Self-Tape</button>` : ''}
          ${canAccept ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="window.ACTOR_FACE_PAYMENTS.respondInvite(${i.id}, 'DECLINE')">Decline</button>` : ''}
          <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="window.ACTOR_FACE_PAYMENTS.openInviteBrief(${i.id})">View Brief</button>
          ${i.castingCompanyId ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="window.ACTOR_FACE_PAYMENTS.openStudio(${i.castingCompanyId}, ${i.productionHouseId || 'null'})">Studio Profile</button>` : ''}
          <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" ${saved ? 'disabled' : ''} onclick="window.ACTOR_FACE_PAYMENTS.saveToWishlist('FACE_INVITE', ${i.id}, '${esc(i.projectName + ' — ' + i.characterName)}', '${esc(i.castingCompanyName)}')">${saved ? 'Saved ✓' : 'Save to Wishlist'}</button>
        </div>
      </article>`;
    }).join('');
  }
  async function api(url, opts) {
    const res = await fetch(url, { credentials: 'same-origin', ...(opts || {}) });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.message || data.error || 'Request failed');
    return data;
  }

  function getFaceCallActiveState(c) {
    const now = new Date();
    const todayIso = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
    const st = String(c?.status || '').trim().toUpperCase();
    const endRaw = String(c?.auditionEndDate || '').trim();
    const endIso = /^\d{4}-\d{2}-\d{2}/.test(endRaw) ? endRaw.slice(0, 10) : '';
    if (['CLOSED', 'CANCELLED', 'ARCHIVED', 'EXPIRED', 'PAUSED', 'FILLED', 'COMPLETED'].includes(st)) {
      return { active: false, label: st === 'EXPIRED' ? 'Expired' : (st === 'PAUSED' ? 'Paused' : 'Closed'), cls: 'rejected', endIso };
    }
    if (endIso && endIso < todayIso) {
      return { active: false, label: 'Expired', cls: 'rejected', endIso };
    }
    if (endIso) {
      const diffDays = Math.round((Date.parse(`${endIso}T00:00:00`) - Date.parse(`${todayIso}T00:00:00`)) / 86400000);
      if (diffDays >= 0 && diffDays <= 3) {
        return { active: true, label: diffDays === 0 ? 'Closes Today' : 'Closing Soon', cls: 'shortlisted', endIso };
      }
    }
    return { active: true, label: 'Active', cls: 'accepted', endIso };
  }

  function buildFaceCallCardHtml(c, appliedCharKeys, opts) {
    const inWishlist = Boolean(opts && opts.inWishlist);
    const saved = localState.wishKeys.has(`FACE_CALL:${c.id}`);
    const activeState = getFaceCallActiveState(c);
    const postedLbl = c.publishedAt ? formatEventTimestamp(c.publishedAt) : '';
    const endLbl = activeState.endIso ? formatEventTimestamp(activeState.endIso) : '';
    return `
    <article class="ew-opp-card${activeState.active ? '' : ' is-inactive'}">
      <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
        <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;">
          <span class="module-tag">🎬 Face Request • ${esc(c.projectType)}</span>
          <span class="ew-badge ${activeState.cls}">● ${esc(activeState.label)}</span>
        </div>
        ${postedLbl ? `<span class="ew-app-meta">${esc(postedLbl)}</span>` : ''}
      </div>
      <h3>${esc(c.title)}</h3>
      <div class="ew-app-meta">${esc(c.castingCompanyName)}${c.castingCompanyVerified ? ' ✓' : ''}${c.castingCompanyCity ? ` • ${esc(c.castingCompanyCity)}` : ''} • Production: ${esc(c.productionHouseName)}${c.productionHouseVerified ? ' ✓' : ''}${endLbl ? ` • Deadline: ${esc(endLbl)}` : ''}</div>
      ${c.synopsis ? `<p class="ew-app-note">${esc(c.synopsis)}</p>` : ''}
      <div style="display:flex;flex-direction:column;gap:6px;margin-top:4px;">
        ${(c.characters || []).map(ch => {
          const already = appliedCharKeys.has(`${c.id}:${ch.id}`);
          return `<div style="display:flex;justify-content:space-between;align-items:center;gap:6px;font-size:0.8rem;padding:7px 10px;border-radius:10px;background:rgba(255,255,255,0.06);border:1px solid rgba(255,214,170,0.16);">
            <span><strong>${esc(ch.name)}</strong> (${esc(ch.gender)}, ${ch.ageMin}-${ch.ageMax})</span>
            ${already ? '<span class="ew-badge accepted">Applied ✓</span>' : (!activeState.active ? `<span class="ew-badge rejected">${esc(activeState.label)}</span>` : `<button type="button" class="ew-btn ew-btn-primary ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.applyCall(${c.id}, ${ch.id}, '${esc(ch.name)}')">Apply Free</button>`)}
          </div>`;
        }).join('')}
      </div>
      <div class="ew-face-card-actions" style="display:flex;gap:8px;flex-wrap:wrap;margin-top:auto;padding-top:6px;">
        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="window.ACTOR_FACE_PAYMENTS.openCallBrief(${c.id})">View Brief</button>
        ${c.castingCompanyId ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="window.ACTOR_FACE_PAYMENTS.openStudio(${c.castingCompanyId}, ${c.productionHouseId || 'null'})">Studio Profile</button>` : ''}
        ${inWishlist ? '' : `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" ${saved ? 'disabled' : ''} onclick="window.ACTOR_FACE_PAYMENTS.saveToWishlist('FACE_CALL', ${c.id}, '${esc(c.title)}', '${esc(c.castingCompanyName + ' • ' + (c.shootLocation || c.castingCompanyCity || 'India'))}')">${saved ? 'Saved in Wishlist ✓' : 'Save to Wishlist'}</button>`}
      </div>
    </article>`;
  }

  function renderFaceCastingCallCards() {
    const allCalls = localState.calls || [];
    const appliedCharKeys = localState.appliedCharKeys || new Set();
    const gridStyle = 'display:grid;grid-template-columns:repeat(auto-fill,minmax(320px,1fr));gap:16px;';

    const ovBox = document.getElementById('overview-face-casting-calls-box');
    if (ovBox) {
      const topCalls = allCalls.slice(0, 6);
      ovBox.innerHTML = topCalls.length
        ? `<div class="ew-grid-2" style="${gridStyle}">${topCalls.map(c => buildFaceCallCardHtml(c, appliedCharKeys)).join('')}</div>`
        : '<div class="ew-panel"><p class="ew-app-meta" style="margin:0;">No active Face Request Casting Calls right now.</p></div>';
    }

    const box = document.getElementById('actor-face-casting-calls-box');
    if (!box) return;
    const q = (document.getElementById('opp-search')?.value || '').trim().toLowerCase();
    const visibleCalls = !q ? allCalls : allCalls.filter(c => {
      const charText = (c.characters || []).map(ch => `${ch.name || ''} ${ch.gender || ''} ${ch.roleDescription || ''}`).join(' ');
      return [c.title, c.projectType, c.castingCompanyName, c.castingCompanyCity, c.productionHouseName, c.synopsis, c.language, c.shootLocation, charText]
        .join(' ').toLowerCase().includes(q);
    });
    box.innerHTML = `
      <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:12px;">
        <div>
          <h3 style="margin:0;font-size:1.05rem;">🎬 Face Request Casting Calls (${visibleCalls.length})</h3>
          <p class="ew-app-meta" style="margin:2px 0 0;">No fee is charged to actors. Report anyone asking for money.</p>
        </div>
        <a href="/casting-calls.html" target="_blank" class="ew-btn ew-btn-outline ew-btn-xs" style="text-decoration:none;">Public Board ↗</a>
      </div>
      ${visibleCalls.length
        ? `<div class="ew-grid-2" style="${gridStyle}">${visibleCalls.map(c => buildFaceCallCardHtml(c, appliedCharKeys)).join('')}</div>`
        : `<div class="ew-panel"><p class="ew-app-meta" style="margin:0;">${q ? 'No Face Request Casting Calls match your search.' : 'No active Face Request Casting Calls right now.'}</p></div>`}`;
  }

  // 1. Face Request Public Casting Calls inside [data-view-panel="opportunities"]
  async function renderFaceCastingCallsInOpportunities() {
    const oppPanel = document.querySelector('[data-view-panel="opportunities"]');
    if (!oppPanel) return;
    let box = document.getElementById('actor-face-casting-calls-box');
    if (!box) {
      box = document.createElement('div');
      box.id = 'actor-face-casting-calls-box';
      box.style.marginBottom = '18px';
      oppPanel.appendChild(box);
    }
    try {
      const [calls, ws, wish] = await Promise.all([
        api('/api/professionals/workspace/casting-calls'),
        api('/api/professionals/workspace/face-requests').catch(() => ({ applications: [] })),
        api('/api/platform/wishlist').catch(() => [])
      ]);
      const rawCalls = Array.isArray(calls) ? calls : [];
      const seenCallKeys = new Set();
      const uniqueCalls = rawCalls.filter(c => {
        const key = c?.faceRequestId != null ? `fr-${c.faceRequestId}` : `id-${c?.id}`;
        if (seenCallKeys.has(key)) return false;
        seenCallKeys.add(key);
        return true;
      }).sort((a, b) => {
        const diff = tsMillis(b?.publishedAt || b?.auditionStartDate) - tsMillis(a?.publishedAt || a?.auditionStartDate);
        return diff || (Number(b?.id || 0) - Number(a?.id || 0));
      });
      localState.calls = uniqueCalls;
      localState.appliedCharKeys = new Set((ws.applications || []).map(a => `${a.castingCallPostId}:${a.characterId || ''}`));
      window.__ewFaceCallFaceRequestIds = new Set(uniqueCalls.map(c => String(c.faceRequestId || '')).filter(Boolean));
      window.dispatchEvent(new CustomEvent('ew:face-calls-updated'));
      localState.wishKeys = new Set((wish || []).map(w => `${String(w.itemType || '')}:${String(w.targetId || '')}`));
      renderFaceCastingCallCards();
      window.dispatchEvent(new CustomEvent('ew:face-calls-updated'));
    } catch (_) {}
  }

  // 2. Face Request Audition Invites inside [data-view-panel="audition-invitations"]
  async function renderFaceAuditionInvitesAndMessages() {
    const audPanel = document.querySelector('[data-view-panel="audition-invitations"]');
    if (!audPanel) return;
    let box = document.getElementById('actor-face-audition-invites-box');
    if (!box) {
      box = document.createElement('div');
      box.id = 'actor-face-audition-invites-box';
      box.className = 'ew-grid-2';
      box.style.marginBottom = '18px';
      const target = document.getElementById('audition-invitations-list');
      if (target && target.parentElement) target.parentElement.insertBefore(box, target);
      else audPanel.appendChild(box);
    }
    try {
      const [ws, wish] = await Promise.all([
        api('/api/professionals/workspace/face-requests'),
        api('/api/platform/wishlist').catch(() => [])
      ]);
      const invites = ws.invites || [];
      localState.invites = invites;
      localState.wishKeys = new Set((wish || []).map(w => `${String(w.itemType || '')}:${String(w.targetId || '')}`));
      renderFaceInviteCards();
    } catch (_) {}
  }

  // 3. My Bookings, Offers & Advance Payments inside [data-view-panel="my-payments"]
  async function renderActorFacePaymentsSection() {
    const hostPanel = document.querySelector('[data-view-panel="my-payments"]');
    if (!hostPanel) return;
    let box = document.getElementById('actor-face-request-payments-box');
    if (!box) {
      box = document.createElement('div');
      box.id = 'actor-face-request-payments-box';
      box.style.marginTop = '14px';
      const listEl = document.getElementById('my-payments-list');
      if (listEl && listEl.parentElement) listEl.parentElement.appendChild(box);
      else hostPanel.appendChild(box);
    }

    try {
      const [data, ws] = await Promise.all([
        api('/api/professionals/workspace/face-request-payments'),
        api('/api/professionals/workspace/face-requests').catch(() => ({ bookingOffers: [] }))
      ]);
      const pp = data.payoutProfile || {};
      const legacyOffers = data.bookingOffers || [];
      const fullOffers = ws.bookingOffers || [];
      const pays = data.payments || [];

      box.innerHTML = `
        <div class="ew-pay-payout-card">
          ${fullOffers.length ? `
            <h4 class="ew-pay-sub-head">Booking Offers (${fullOffers.length})</h4>
            <div class="ew-pay-offer-list">
              ${fullOffers.map(o => `
                <div class="ew-pay-offer-row">
                  <div>
                    <strong>${esc(o.projectName)}</strong> (${esc(o.requestCode)}) — Role: <strong>${esc(o.roleName)}</strong>
                    <div class="ew-app-meta">Studio: ${esc(o.castingCompanyName)} · Total Fee: <strong>${inr(o.totalFeeAmount)}</strong> · Advance: <strong>${inr(o.advanceAmount)}</strong> · Shoot: ${esc(o.shootStartDate || '—')} to ${esc(o.shootEndDate || '—')}</div>
                  </div>
                  <div style="display:flex;gap:6px;align-items:center;flex-wrap:wrap;">
                    ${o.status === 'OFFER_SENT' ? `
                      <button type="button" class="ew-btn ew-btn-primary ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.respondNewOffer(${o.id}, 'ACCEPT')">✓ Accept Booking</button>
                      <button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.respondNewOffer(${o.id}, 'DECLINE')">✕ Decline</button>
                    ` : `<span class="ew-badge ${o.status === 'CONFIRMED' || o.status === 'ACCEPTED' ? 'accepted' : 'neutral'}">${esc(o.status)}</span>`}
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.openCcChat(${o.faceRequestId}, '${esc(o.castingCompanyName)}')">💬 Chat Studio</button>
                  </div>
                </div>
              `).join('')}
            </div>` : (legacyOffers.length ? `
            <h4 class="ew-pay-sub-head">Booking Offers (${legacyOffers.length})</h4>
            <div class="ew-pay-offer-list">
              ${legacyOffers.map(o => `
                <div class="ew-pay-offer-row">
                  <div>
                    <strong>${esc(o.projectName)}</strong> (${esc(o.requestCode)}) — Role: <strong>${esc(o.characterName)}</strong>
                    <div class="ew-app-meta">Studio: ${esc(o.castingCompanyName)} · Advance: <strong>${inr(o.agreedAdvanceAmount)}</strong> · Booking Status: <strong>${esc(o.bookingStatus)}</strong></div>
                  </div>
                  <div style="display:flex;gap:6px;">
                    ${o.bookingStatus === 'OFFER_SENT' ? `
                      <button type="button" class="ew-btn ew-btn-primary ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.respondOffer(${o.shortlistedProfileId}, 'ACCEPT')">✓ Accept Booking</button>
                      <button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.respondOffer(${o.shortlistedProfileId}, 'DECLINE')">✕ Decline</button>
                    ` : `<span class="ew-badge ${o.bookingStatus === 'CONFIRMED' ? 'accepted' : 'neutral'}">${esc(o.bookingStatus)}</span>`}
                  </div>
                </div>
              `).join('')}
            </div>` : '')}

          ${pays.length ? `
            <h4 class="ew-pay-sub-head">Face Request Advance Payments (${pays.length})</h4>
            <div class="ew-pay-offer-list">
              ${pays.map(p => `
                <div class="ew-pay-offer-row">
                  <div>
                    <strong>${esc(p.projectName || p.paymentCode)}</strong> (${esc(p.characterName)}) · ${esc(p.castingCompanyName || '')}
                    <div class="ew-app-meta">
                      Gross: <strong>${inr(p.grossAmount)}</strong> · TDS (${esc(p.tdsRatePercent)}%): <strong>${inr(p.tdsAmount)}</strong> · Net Paid: <strong>${inr(p.paidAmount || p.netPayableAmount)}</strong>
                      ${p.referenceId ? ' · Ref: ' + esc(p.referenceId) + ' (' + esc(p.paymentMethod) + ')' : ''}
                    </div>
                  </div>
                  <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                    <span class="ew-badge ${p.status === 'RECEIVED_BY_ACTOR' || p.status === 'PAID' ? 'accepted' : 'neutral'}">${esc(p.status)}</span>
                    ${p.adviceId ? `<a class="ew-btn ew-btn-outline ew-btn-xs" style="text-decoration:none;" href="/api/professionals/workspace/face-request-payments/advice/${p.adviceId}/pdf">⬇ Advice PDF</a>` : ''}
                    ${p.receiptFile ? `<a class="ew-btn ew-btn-outline ew-btn-xs" style="text-decoration:none;" target="_blank" href="/api/professionals/workspace/face-request-payments/receipt/${encodeURIComponent(p.receiptFile)}">📎 Receipt</a>` : ''}
                    ${p.status === 'PAID' && p.actorConfirmationStatus === 'PENDING' ? `
                      <button type="button" class="ew-btn ew-btn-primary ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.confirm(${p.id}, true)">✓ Received</button>
                      <button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.confirm(${p.id}, false)">⚠ Not Received</button>
                    ` : ''}
                  </div>
                </div>
              `).join('')}
            </div>` : ''}

          <details class="ew-pay-payout-details">
            <summary>
              <span>Payout Account &amp; Bank Details</span>
              <span class="ew-badge ${pp.verified ? 'accepted' : 'neutral'}">${pp.verified ? '✓ Verified' : 'Setup Details'}</span>
            </summary>
            <form id="actor-payout-profile-form" class="ew-pay-payout-form">
              <div>
                <label>Preferred Mode</label>
                <select name="preferredMode" class="ew-select">
                  <option value="BANK" ${pp.preferredMode === 'BANK' ? 'selected' : ''}>Bank Account (NEFT/IMPS)</option>
                  <option value="UPI" ${pp.preferredMode === 'UPI' ? 'selected' : ''}>UPI ID</option>
                </select>
              </div>
              <div><label>Account Holder Name</label><input name="accountHolderName" class="ew-input" value="${esc(pp.accountHolderName || pp.actorName || '')}"></div>
              <div><label>Bank Name</label><input name="bankName" class="ew-input" value="${esc(pp.bankName || '')}" placeholder="e.g., HDFC Bank"></div>
              <div><label>Bank Account (${esc(pp.maskedAccount || 'Not set')})</label><input name="accountNumber" class="ew-input" placeholder="Enter to set/update"></div>
              <div><label>IFSC Code</label><input name="ifscCode" class="ew-input" value="${esc(pp.ifscCode || '')}" placeholder="HDFC0001234"></div>
              <div><label>UPI ID (${esc(pp.maskedUpi || 'Optional')})</label><input name="upiId" class="ew-input" placeholder="name@upi"></div>
              <div><label>PAN for TDS (${esc(pp.maskedPan || 'Optional')})</label><input name="panNumber" class="ew-input" placeholder="ABCDE1234F" maxlength="10"></div>
              <div style="display:flex;align-items:flex-end;">
                <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm" style="width:100%;">Save &amp; Verify</button>
              </div>
            </form>
          </details>
        </div>`;

      document.getElementById('actor-payout-profile-form')?.addEventListener('submit', async (ev) => {
        ev.preventDefault();
        try {
          await api('/api/professionals/workspace/payout-profile', {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(Object.fromEntries(new FormData(ev.target).entries()))
          });
          alert('Encrypted payout profile saved and verified!');
          await renderActorFacePaymentsSection();
        } catch (err) { alert(err.message); }
      });
    } catch (_) {}
  }

  function showInvModal(badge, title, subtitle, bodyHtml, actionButtons) {
    const modal = document.getElementById('ew-inv-modal');
    if (!modal) return;
    document.getElementById('ew-inv-modal-badge').textContent = badge;
    document.getElementById('ew-inv-modal-title').textContent = title;
    document.getElementById('ew-inv-modal-subtitle').textContent = subtitle;
    const neg = document.getElementById('ew-inv-negotiate-form');
    if (neg) neg.hidden = true;
    document.getElementById('ew-inv-modal-body').innerHTML = bodyHtml;
    const actions = document.getElementById('ew-inv-modal-actions');
    actions.innerHTML = '';
    actionButtons.forEach(btnCfg => {
      const b = document.createElement('button');
      b.type = 'button';
      b.className = btnCfg.className || 'ew-btn ew-btn-outline ew-btn-sm';
      b.textContent = btnCfg.label;
      if (btnCfg.disabled) b.disabled = true;
      b.addEventListener('click', btnCfg.onClick);
      actions.appendChild(b);
    });
    modal.hidden = false;
  }

  window.ACTOR_FACE_PAYMENTS = {
    refresh: () => Promise.all([renderFaceCastingCallsInOpportunities(), renderFaceAuditionInvitesAndMessages(), renderActorFacePaymentsSection()]),
    renderWishlistFaceCallHtml: (itemType, targetId) => {
      const t = String(itemType || '').toUpperCase();
      const idStr = String(targetId ?? '');
      const calls = localState.calls || [];
      const appliedCharKeys = localState.appliedCharKeys || new Set();
      let call = null;
      if (t === 'FACE_CALL') {
        call = calls.find(x => String(x.id) === idStr);
      } else if (t === 'FACE_INVITE') {
        const inv = (localState.invites || []).find(x => String(x.id) === idStr);
        if (inv && inv.faceRequestId != null) {
          call = calls.find(x => String(x.faceRequestId) === String(inv.faceRequestId));
        }
      }
      if (!call) return null;
      return buildFaceCallCardHtml(call, appliedCharKeys, { inWishlist: true });
    },
    openStudio: (castingCompanyId, productionHouseId) => {
      const modal = document.getElementById('ew-inv-modal');
      if (modal) modal.hidden = true;
      if (castingCompanyId && window.EWCastingShowcase?.openStudioProfileById) {
        window.EWCastingShowcase.openStudioProfileById(castingCompanyId, { allowApply: false });
      } else if (productionHouseId && window.EWCastingShowcase?.openProductionCompanyProfileById) {
        window.EWCastingShowcase.openProductionCompanyProfileById(productionHouseId, { allowApply: false });
      }
    },
    openProductionCo: (productionHouseId) => {
      const modal = document.getElementById('ew-inv-modal');
      if (modal) modal.hidden = true;
      if (productionHouseId && window.EWCastingShowcase?.openProductionCompanyProfileById) {
        window.EWCastingShowcase.openProductionCompanyProfileById(productionHouseId, { allowApply: false });
      }
    },
    saveToWishlist: async (itemType, targetId, title, subtitle) => {
      try {
        await api('/api/platform/wishlist', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ itemType, targetId, title, subtitle })
        });
        alert('Saved to Wishlist!');
        await window.ACTOR_FACE_PAYMENTS.refresh();
      } catch (err) {
        alert(err.message);
      }
    },
    openCallBrief: (postId) => {
      const c = localState.calls.find(x => x.id === postId);
      if (!c) return;
      const saved = localState.wishKeys.has(`FACE_CALL:${c.id}`);
      const firstChar = (c.characters || [])[0];
      const bodyHtml = `
        <p>${esc(c.synopsis || 'Verified Face Request casting brief.')}</p>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;font-size:0.86rem;margin-top:10px;">
          <div><strong>Casting Studio:</strong> ${esc(c.castingCompanyName)}${c.castingCompanyVerified ? ' ✓' : ''}</div>
          <div><strong>Production Company:</strong> ${esc(c.productionHouseName)}${c.productionHouseVerified ? ' ✓ Verified' : ''}</div>
          <div><strong>Language:</strong> ${esc(c.language || 'Flexible')}</div>
          <div><strong>Shoot / Audition City:</strong> ${esc(c.auditionLocation || c.shootLocation || c.castingCompanyCity || 'India')}</div>
          <div><strong>Audition Dates:</strong> ${esc(c.auditionStartDate || 'Open')} – ${esc(c.auditionEndDate || 'Ongoing')}</div>
          <div><strong>Actor Fee Policy:</strong> <span style="color:#6ee7b7;">₹0 Fee Charged to Actors</span></div>
        </div>
        ${c.castingCompanyDescription ? `<p style="margin-top:10px;"><strong>About Casting Studio:</strong> ${esc(c.castingCompanyDescription)}</p>` : ''}
        ${c.productionHouseDescription ? `<p><strong>About Production Company:</strong> ${esc(c.productionHouseDescription)}</p>` : ''}
        <h4 style="margin:12px 0 6px;">Characters Needed (${(c.characters || []).length})</h4>
        <div style="display:grid;gap:8px;">
          ${(c.characters || []).map(ch => `
            <div style="padding:9px 11px;border-radius:10px;background:rgba(255,255,255,0.05);border:1px solid rgba(255,255,255,0.1);font-size:0.83rem;">
              <strong>${esc(ch.name)}</strong> (${esc(ch.gender)}, ${ch.ageMin}-${ch.ageMax} yrs · ${esc(ch.language || c.language || 'Any')})
              ${ch.roleDescription ? `<div style="margin-top:3px;">${esc(ch.roleDescription)}</div>` : ''}
              ${ch.lookOrSkills ? `<div style="margin-top:3px;color:#cbd5e1;">Skills: ${esc(ch.lookOrSkills)}</div>` : ''}
            </div>
          `).join('')}
        </div>`;

      const btns = [];
      if (firstChar) {
        btns.push({
          label: `Apply Free (${firstChar.name}) →`,
          className: 'ew-btn ew-btn-primary ew-btn-sm',
          onClick: () => window.ACTOR_FACE_PAYMENTS.applyCall(c.id, firstChar.id, firstChar.name)
        });
      }
      if (c.castingCompanyId) {
        btns.push({
          label: 'Studio Profile',
          className: 'ew-btn ew-btn-outline ew-btn-sm',
          onClick: () => window.ACTOR_FACE_PAYMENTS.openStudio(c.castingCompanyId, c.productionHouseId)
        });
      }
      if (c.productionHouseId) {
        btns.push({
          label: 'Production Company Profile',
          className: 'ew-btn ew-btn-outline ew-btn-sm',
          onClick: () => window.ACTOR_FACE_PAYMENTS.openProductionCo(c.productionHouseId)
        });
      }
      btns.push({
        label: saved ? 'Saved in Wishlist ✓' : 'Save to Wishlist',
        disabled: saved,
        className: 'ew-btn ew-btn-outline ew-btn-sm',
        onClick: () => window.ACTOR_FACE_PAYMENTS.saveToWishlist('FACE_CALL', c.id, c.title, `${c.castingCompanyName} • ${c.productionHouseName}`)
      });
      showInvModal(
        `Face Request Call • ${c.projectType}`,
        c.title,
        `${c.castingCompanyName}${c.castingCompanyVerified ? ' ✓ Verified' : ''} • ${c.productionHouseName}`,
        bodyHtml,
        btns
      );
    },
    openInviteBrief: (inviteId) => {
      const i = localState.invites.find(x => x.id === inviteId);
      if (!i) return;
      const saved = localState.wishKeys.has(`FACE_INVITE:${i.id}`);
      const bodyHtml = `
        <p>${esc(i.characterBriefSnapshot || i.characterDescription || i.synopsis || '')}</p>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;font-size:0.86rem;margin-top:10px;">
          <div><strong>Casting Studio:</strong> ${esc(i.castingCompanyName)}${i.castingCompanyVerified ? ' ✓' : ''}</div>
          <div><strong>Production Company:</strong> ${esc(i.productionHouseName || 'Verified Studio')}${i.productionHouseVerified ? ' ✓ Verified' : ''}</div>
          <div><strong>Character:</strong> ${esc(i.characterName)}</div>
          <div><strong>Mode &amp; Slot:</strong> ${esc(i.auditionMode)} · ${esc(i.scheduledDate || '')} ${esc(i.scheduledTime || '')}</div>
          <div><strong>Language:</strong> ${esc(i.language || 'Flexible')}</div>
          <div><strong>Location / Venue:</strong> ${esc(i.locationOrInstructions || i.shootLocation || 'Self-Tape / Studio')}</div>
        </div>
        ${i.inviteMessage ? `<p style="margin-top:10px;"><strong>Casting Note:</strong> ${esc(i.inviteMessage)}</p>` : ''}`;
      const btns = [
        {
          label: '✓ Accept Invite',
          className: 'ew-btn ew-btn-primary ew-btn-sm',
          onClick: () => {
            document.getElementById('ew-inv-modal').hidden = true;
            window.ACTOR_FACE_PAYMENTS.respondInvite(i.id, 'ACCEPT');
          }
        }
      ];
      if (i.castingCompanyId) {
        btns.push({
          label: 'Studio Profile',
          className: 'ew-btn ew-btn-outline ew-btn-sm',
          onClick: () => window.ACTOR_FACE_PAYMENTS.openStudio(i.castingCompanyId, i.productionHouseId)
        });
      }
      if (i.productionHouseId) {
        btns.push({
          label: 'Production Company Profile',
          className: 'ew-btn ew-btn-outline ew-btn-sm',
          onClick: () => window.ACTOR_FACE_PAYMENTS.openProductionCo(i.productionHouseId)
        });
      }
      btns.push({
        label: saved ? 'Saved in Wishlist ✓' : 'Save to Wishlist',
        disabled: saved,
        className: 'ew-btn ew-btn-outline ew-btn-sm',
        onClick: () => window.ACTOR_FACE_PAYMENTS.saveToWishlist('FACE_INVITE', i.id, `${i.projectName} — ${i.characterName}`, i.castingCompanyName)
      });
      showInvModal(
        `Audition Invite • ${i.projectType || 'Casting'}`,
        `${i.projectName} — ${i.characterName}`,
        `${i.castingCompanyName}${i.castingCompanyVerified ? ' ✓' : ''} • Production: ${i.productionHouseName || ''}`,
        bodyHtml,
        btns
      );
    },
    applyCall: async (postId, characterId, charName) => {
      const coverMessage = prompt('Short intro / application message for ' + charName + ' (zero fee):', 'Excited to audition for ' + charName + '. Profile & showreel attached.');
      if (coverMessage === null) return;
      try {
        await api(`/api/professionals/workspace/casting-calls/${postId}/apply`, {
          method: 'POST', headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ characterId, coverMessage })
        });
        const modal = document.getElementById('ew-inv-modal');
        if (modal) modal.hidden = true;
        alert('Application sent!');
        await renderFaceCastingCallsInOpportunities();
      } catch (err) { alert(err.message); }
    },
    respondInvite: async (inviteId, action) => {
      let reason = '';
      let selfTapeVideoUrl = '';
      if (action === 'DECLINE') {
        const resReason = prompt('Optional reason for declining:', '');
        if (resReason === null) return;
        reason = resReason.trim();
      } else {
        const inv = (localState.invites || []).find(x => String(x.id) === String(inviteId));
        const isSelfTape = String(inv?.auditionMode || '').toUpperCase() === 'SELF_TAPE';
        const resUrl = prompt(
          isSelfTape
            ? 'Self-tape video URL (paste link to accept & submit self-tape):'
            : 'Self-tape video URL (optional if in-person or uploading later):',
          inv?.selfTapeVideoUrl || ''
        );
        if (resUrl === null) return;
        selfTapeVideoUrl = resUrl.trim();
      }
      try {
        await api(`/api/professionals/workspace/audition-invites/${inviteId}/respond`, {
          method: 'POST', headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ action, reason, selfTapeVideoUrl })
        });
        alert('Audition response updated!');
        await renderFaceAuditionInvitesAndMessages();
      } catch (err) { alert(err.message); }
    },
    openCcChat: async (faceRequestId, studioName) => {
      const msgs = await api(`/api/professionals/workspace/face-requests/${faceRequestId}/messages`);
      const bodyHtml = `
        <div style="display:flex;flex-direction:column;gap:10px;">
          <div style="max-height:240px;overflow-y:auto;padding:10px 12px;border:1px solid rgba(139,26,26,0.16);border-radius:10px;background:#fdf8f3;">
            ${msgs.map(m => `<div style="font-size:0.84rem;margin-bottom:6px;"><strong>${esc(m.senderName)}:</strong> ${esc(m.body)}</div>`).join('') || '<p class="ew-app-meta" style="margin:0;">No messages yet.</p>'}
          </div>
          <div style="display:flex;gap:8px;">
            <input id="actor-cc-msg-inp" class="ew-input" placeholder="Message Casting Company...">
            <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" onclick="window.ACTOR_FACE_PAYMENTS.sendCcMsg(${faceRequestId}, '${esc(studioName)}')">Send</button>
          </div>
        </div>`;
      showInvModal('Studio Chat', studioName || 'Casting Company', 'Direct audition thread', bodyHtml, []);
    },
    sendCcMsg: async (faceRequestId, studioName) => {
      const body = document.getElementById('actor-cc-msg-inp')?.value.trim();
      if (!body) return;
      await api(`/api/professionals/workspace/face-requests/${faceRequestId}/messages`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ body })
      });
      await window.ACTOR_FACE_PAYMENTS.openCcChat(faceRequestId, studioName);
    },
    respondNewOffer: async (offerId, action) => {
      try {
        await api(`/api/professionals/workspace/booking-offers/${offerId}/respond`, {
          method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ action })
        });
        alert('Booking Offer ' + action + 'ED!');
        await renderActorFacePaymentsSection();
      } catch (err) { alert(err.message); }
    },
    respondOffer: async (spId, action) => {
      try {
        await api(`/api/professionals/workspace/face-request-offers/${spId}/respond`, {
          method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ action })
        });
        await renderActorFacePaymentsSection();
      } catch (err) { alert(err.message); }
    },
    confirm: async (apId, received) => {
      const note = !received ? (prompt('Describe why advance was not received:', 'Not credited yet') || 'Dispute') : 'Confirmed received';
      try {
        await api(`/api/professionals/workspace/face-request-payments/${apId}/confirm`, {
          method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ received, note })
        });
        await renderActorFacePaymentsSection();
      } catch (err) { alert(err.message); }
    }
  };

  // Contact Release: Dedicated Professional Hub — My Productions, Profiles, Offer Letters, 25% Advance Payments, Shoot Schedule & Direct PC Chat
  async function renderContactReleaseActorPanel() {
    const dedicatedRoot = document.getElementById('pro-my-productions-root');
    if (!dedicatedRoot) return;
    const targetRoot = dedicatedRoot;
    try {
      const [consents, offers, schedules, payments] = await Promise.all([
        api('/api/actor/contact-release/consents').catch(() => []),
        api('/api/actor/contact-release/offers').catch(() => []),
        api('/api/actor/contact-release/schedules').catch(() => []),
        api('/api/actor/contact-release/direct-payments').catch(() => [])
      ]);
      const badgeEl = document.getElementById('my-productions-nav-badge');
      const totalItems = (consents.filter(c => c.status === 'REQUESTED').length) + (offers.filter(o => o.status === 'SENT').length) + (payments.filter(p => p.actorConfirmationStatus !== 'RECEIVED').length);
      if (badgeEl) {
        badgeEl.textContent = String(totalItems || offers.length || consents.length);
        badgeEl.hidden = (consents.length + offers.length + schedules.length + payments.length) === 0;
      }
      if (!consents.length && !offers.length && !schedules.length && !payments.length) {
        targetRoot.innerHTML = dedicatedRoot ? `
          <div class="ew-panel" style="padding:28px;text-align:center;">
            <h3 style="margin:0 0 6px;">🎬 My Productions &amp; Offers</h3>
            <p class="ew-app-meta" style="margin:0;">Once a Casting Company confirms you with a Production House and sends your contact permission request, you'll see the Production Company profile, Offer Letters, 25% advance payments, work schedules, and direct chat here.</p>
          </div>` : '';
        return;
      }
      // Build unique Production Company cards so actor can inspect profile directly
      const prodMap = new Map();
      consents.forEach(c => { if (c.productionHouseId && !prodMap.has(c.productionHouseId)) prodMap.set(c.productionHouseId, { id: c.productionHouseId, name: c.productionHouseName || 'Production House', project: c.projectName }); });
      offers.forEach(o => { if (o.productionHouseId && !prodMap.has(o.productionHouseId)) prodMap.set(o.productionHouseId, { id: o.productionHouseId, name: 'Production House #' + o.productionHouseId, project: o.projectName }); });
      const prodList = Array.from(prodMap.values());

      targetRoot.innerHTML = `
        <div class="ew-panel" style="padding:18px;border:1px solid rgba(52,211,153,0.42);">
          <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:12px;">
            <div>
              <h3 style="margin:0;">🎬 My Productions, Offers, Payments &amp; Work Schedule</h3>
              <p class="ew-app-meta" style="margin:3px 0 0;">View Production Company profiles, accept/reject offers, confirm payments, check shoot schedules, and chat directly. Zero fees charged to actors.</p>
            </div>
            <button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.refreshContactRelease()">↻ Refresh</button>
          </div>

          ${prodList.length ? `<div style="margin-bottom:14px;">
            <strong style="font-size:0.86rem;">🏢 Production Companies (${prodList.length})</strong>
            <div style="display:flex;gap:10px;flex-wrap:wrap;margin-top:6px;">
              ${prodList.map(p => `
                <div style="padding:10px 12px;border:1px solid rgba(52,211,153,0.3);border-radius:12px;display:flex;align-items:center;gap:10px;background:rgba(16,185,129,0.06);">
                  <div>
                    <strong>${esc(p.name)}</strong>
                    <div class="ew-app-meta">Project: ${esc(p.project || '-')}</div>
                  </div>
                  <button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.openProductionCo(${p.id})">View Profile</button>
                </div>
              `).join('')}
            </div>
          </div>` : ''}

          ${consents.length ? `<div style="margin-bottom:12px;">
            <strong style="font-size:0.86rem;">1. Contact Release Consent &amp; Direct Chat (${consents.length})</strong>
            ${consents.map(c => `<div style="padding:10px 12px;border:1px solid rgba(255,255,255,0.12);border-radius:10px;margin-top:6px;">
              <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
                <div><strong>${esc(c.projectName)}</strong> — ${esc(c.characterName)} <span class="ew-badge ${c.status === 'ALLOWED' ? 'accepted' : 'neutral'}">${esc(c.status)}</span>
                <div class="ew-app-meta">${esc(c.productionHouseName)} selected you. ${c.status === 'ALLOWED' ? 'Contact shared — you can now chat directly with Production House!' : 'Allow sharing your contact details?'}</div></div>
                <div style="display:flex;gap:6px;flex-wrap:wrap;">
                  ${c.productionHouseId ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.openProductionCo(${c.productionHouseId})">🏢 Profile</button>` : ''}
                  ${c.status === 'REQUESTED' ? `
                    <button type="button" class="ew-btn ew-btn-primary ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.respondConsent(${c.id}, 'ALLOW')">✓ Allow &amp; Share Contact</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.respondConsent(${c.id}, 'DECLINE')">Decline</button>
                  ` : (c.status === 'ALLOWED' ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.togglePcChat(${c.shortlistedProfileId}, '${esc(c.productionHouseName)}')">💬 Chat with Production</button>` : '')}
                </div>
              </div>
              <div id="actor-pc-chat-${c.shortlistedProfileId}" style="display:none;margin-top:8px;"></div>
            </div>`).join('')}
          </div>` : ''}
          ${offers.length ? `<div style="margin-bottom:12px;">
            <strong style="font-size:0.86rem;">2. Offer Letters (${offers.length})</strong>
            ${offers.map(o => `<div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;padding:10px 12px;border:1px solid rgba(255,255,255,0.12);border-radius:10px;margin-top:6px;">
              <div><strong>${esc(o.offerNumber)} v${o.version}</strong> — ${esc(o.projectName)} (${esc(o.roleName)}) <span class="ew-badge ${o.status === 'ACCEPTED' ? 'accepted' : 'neutral'}">${esc(o.status)}</span>
              <div class="ew-app-meta">Salary: <strong>${inr(o.totalFeeAmount)}</strong> · 25% Advance: <strong>${inr(o.advanceAmount)}</strong> · Shoot: ${esc(o.shootStartDate || '-')} (${esc(o.shootLocation || '-')}) · Valid until: ${esc(o.validUntil || '-')}</div></div>
              <div style="display:flex;gap:6px;flex-wrap:wrap;">
                ${o.productionHouseId ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.openProductionCo(${o.productionHouseId})">🏢 PC Profile</button>` : ''}
                <a class="ew-btn ew-btn-outline ew-btn-xs" style="text-decoration:none;" href="/api/actor/contact-release/offers/${o.id}/pdf">⬇ Offer PDF</a>
                ${o.status === 'SENT' ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.respondOfferLetter(${o.id}, 'ACCEPT')">✓ Accept Offer</button>
                <button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.respondOfferLetter(${o.id}, 'REQUEST_CHANGES')">Request Changes</button>
                <button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.respondOfferLetter(${o.id}, 'DECLINE')">Decline</button>` : ''}
              </div>
            </div>`).join('')}
          </div>` : ''}
          ${payments.length ? `<div style="margin-bottom:12px;">
            <strong style="font-size:0.86rem;">3. Direct Payments Received (${payments.length})</strong>
            ${payments.map(p => `<div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;padding:10px 12px;border:1px solid rgba(52,211,153,0.3);border-radius:10px;margin-top:6px;">
              <div><strong>${esc(p.paymentCode)} (${esc(p.paymentStage)})</strong> · Gross: ${inr(p.grossAmount)} · TDS: ${inr(p.tdsAmount)} · Net Paid: <strong style="color:#34d399;">${inr(p.paidAmount)}</strong>
              <div class="ew-app-meta">${esc(p.paymentMethod || '')} · Ref: ${esc(p.referenceId || '-')} · Date: ${esc(p.paymentDate || '-')}</div></div>
              <div style="display:flex;gap:6px;align-items:center;">
                ${p.actorConfirmationStatus === 'RECEIVED' ? '<span class="ew-badge accepted">Confirmed Received ✓</span>' : `
                  <button type="button" class="ew-btn ew-btn-primary ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.confirmDirectPay(${p.id}, true)">✓ Confirm Received</button>
                  <button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.confirmDirectPay(${p.id}, false)">Not Received</button>`}
              </div>
            </div>`).join('')}
          </div>` : ''}
          ${schedules.length ? `<div>
            <strong style="font-size:0.86rem;">4. Work / Shoot Schedules (${schedules.length})</strong>
            ${schedules.map(s => `<div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;padding:10px 12px;border:1px solid rgba(255,255,255,0.12);border-radius:10px;margin-top:6px;">
              <div><strong>${esc(s.projectName)}</strong> — ${esc(s.roleName)} · ${esc(s.shootDate)} @ ${esc(s.callTime)} (${esc(s.location)})
              <span class="ew-badge neutral">${esc(s.attendanceStatus)} · ${esc(s.bookingStage)}</span></div>
              ${!s.actorConfirmedSchedule ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.confirmSchedule(${s.id})">✓ Confirm Schedule</button>` : '<span class="ew-badge accepted">Confirmed ✓</span>'}
            </div>`).join('')}
          </div>` : ''}
        </div>`;
    } catch (_) {}
  }

  window.ACTOR_FACE_PAYMENTS.refreshContactRelease = renderContactReleaseActorPanel;
  window.ACTOR_FACE_PAYMENTS.confirmDirectPay = async (paymentId, received) => {
    const note = !received ? (prompt('Why was this payment not received?', 'Not credited yet') || 'Not received') : 'Received';
    try {
      await api(`/api/actor/contact-release/direct-payments/${paymentId}/confirm`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ received, note })
      });
      alert(received ? 'Payment confirmed received!' : 'Issue reported to Production House.');
      await renderContactReleaseActorPanel();
    } catch (err) { alert(err.message); }
  };
  window.ACTOR_FACE_PAYMENTS.togglePcChat = async (spId, phName) => {
    const box = document.getElementById(`actor-pc-chat-${spId}`);
    if (!box) return;
    if (box.style.display === 'block' && !box.dataset.force) { box.style.display = 'none'; return; }
    delete box.dataset.force;
    box.style.display = 'block';
    const msgs = await api(`/api/actor/contact-release/chat/${spId}`).catch(() => []);
    box.innerHTML = `
      <div style="padding:10px;border-radius:10px;background:rgba(15,23,42,0.75);border:1px solid rgba(52,211,153,0.28);">
        <strong style="font-size:0.82rem;">💬 Direct Chat with ${esc(phName)}</strong>
        <div style="max-height:180px;overflow-y:auto;margin:6px 0;display:grid;gap:4px;">
          ${msgs.length ? msgs.map(m => `<div style="font-size:0.78rem;padding:5px 7px;border-radius:6px;background:${m.senderRole === 'ACTOR' ? 'rgba(16,185,129,0.16)' : 'rgba(255,255,255,0.06)'};"><strong>${esc(m.senderName)}:</strong> ${esc(m.body)}</div>`).join('') : '<div style="font-size:0.78rem;color:#94a3b8;">No messages yet.</div>'}
        </div>
        <div style="display:flex;gap:6px;">
          <input id="actor-pc-msg-${spId}" class="ew-input" placeholder="Message ${esc(phName)}...">
          <button type="button" class="ew-btn ew-btn-primary ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.sendPcChat(${spId}, '${esc(phName)}')">Send</button>
        </div>
      </div>`;
  };
  window.ACTOR_FACE_PAYMENTS.sendPcChat = async (spId, phName) => {
    const inp = document.getElementById(`actor-pc-msg-${spId}`);
    const body = inp?.value.trim();
    if (!body) return;
    try {
      await api(`/api/actor/contact-release/chat/${spId}`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ body })
      });
      const box = document.getElementById(`actor-pc-chat-${spId}`);
      if (box) box.dataset.force = '1';
      await window.ACTOR_FACE_PAYMENTS.togglePcChat(spId, phName);
    } catch (err) { alert(err.message); }
  };

  window.ACTOR_FACE_PAYMENTS.respondConsent = async (consentId, decision) => {
    const actorNote = decision === 'DECLINE' ? (prompt('Optional reason for declining:', '') || '') : '';
    try {
      await api(`/api/actor/contact-release/consents/${consentId}/respond`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ decision, actorNote })
      });
      alert('Consent updated: ' + decision);
      await renderContactReleaseActorPanel();
    } catch (err) { alert(err.message); }
  };
  window.ACTOR_FACE_PAYMENTS.respondOfferLetter = async (offerId, decision) => {
    const comment = decision === 'REQUEST_CHANGES' ? (prompt('Describe requested changes:', '') || '') : '';
    try {
      await api(`/api/actor/contact-release/offers/${offerId}/respond`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ decision, comment })
      });
      alert('Offer updated: ' + decision);
      await renderContactReleaseActorPanel();
    } catch (err) { alert(err.message); }
  };
  window.ACTOR_FACE_PAYMENTS.confirmSchedule = async (attendanceId) => {
    try {
      await api(`/api/actor/contact-release/schedules/${attendanceId}/confirm`, { method: 'POST' });
      alert('Shoot schedule confirmed!');
      await renderContactReleaseActorPanel();
    } catch (err) { alert(err.message); }
  };

  document.addEventListener('DOMContentLoaded', () => {
    window.ACTOR_FACE_PAYMENTS.refresh();
    renderContactReleaseActorPanel();
    document.querySelectorAll('[data-view], [data-goto-view]').forEach(btn => {
      btn.addEventListener('click', () => setTimeout(() => { window.ACTOR_FACE_PAYMENTS.refresh(); renderContactReleaseActorPanel(); }, 160));
    });
    document.getElementById('opp-search')?.addEventListener('input', renderFaceCastingCallCards);
    document.getElementById('opp-refresh-btn')?.addEventListener('click', () => renderFaceCastingCallsInOpportunities());
    document.getElementById('audition-inv-search')?.addEventListener('input', renderFaceInviteCards);
    document.getElementById('audition-inv-mode')?.addEventListener('change', renderFaceInviteCards);
    document.querySelectorAll('[data-audition-inv-filter]').forEach(chip => {
      chip.addEventListener('click', () => setTimeout(renderFaceInviteCards, 0));
    });
    window.addEventListener('ew:audition-bucket-changed', renderFaceInviteCards);
  });
})();