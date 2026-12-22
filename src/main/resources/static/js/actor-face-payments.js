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
  async function api(url, opts) {
    const res = await fetch(url, { credentials: 'same-origin', ...(opts || {}) });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.message || data.error || 'Request failed');
    return data;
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
      const target = document.getElementById('opportunities-list');
      if (target && target.parentElement) target.parentElement.insertBefore(box, target);
      else oppPanel.appendChild(box);
    }
    try {
      const [calls, ws, wish] = await Promise.all([
        api('/api/professionals/workspace/casting-calls'),
        api('/api/professionals/workspace/face-requests').catch(() => ({ applications: [] })),
        api('/api/platform/wishlist').catch(() => [])
      ]);
      localState.calls = calls || [];
      localState.wishKeys = new Set((wish || []).map(w => `${String(w.itemType || '')}:${String(w.targetId || '')}`));
      const appliedCharKeys = new Set((ws.applications || []).map(a => `${a.castingCallPostId}:${a.characterId || ''}`));
      box.innerHTML = `
        <div class="ew-panel" style="padding:18px;border:1px solid rgba(52,211,153,0.28);">
          <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:10px;">
            <div>
              <h3 style="margin:0;">🎬 Face Request Casting Calls (${(calls || []).length})</h3>
              <p class="ew-app-meta" style="margin:3px 0 0;">No fee is charged to actors. Report anyone asking for money.</p>
            </div>
            <a href="/casting-calls.html" target="_blank" class="ew-btn ew-btn-outline ew-btn-xs" style="text-decoration:none;">Public Board ↗</a>
          </div>
          ${(calls || []).length ? `<div class="ew-grid-2">
            ${calls.map(c => {
              const saved = localState.wishKeys.has(`FACE_CALL:${c.id}`);
              return `
              <div style="padding:14px;border:1px solid rgba(255,255,255,0.1);border-radius:14px;">
                <div style="display:flex;justify-content:space-between;gap:6px;align-items:flex-start;">
                  <div>
                    <strong style="font-size:1.02rem;">${esc(c.title)}</strong>
                    <div class="ew-app-meta">${esc(c.castingCompanyName)}${c.castingCompanyVerified ? ' ✓' : ''} · ${esc(c.castingCompanyCity || '')} · Production: ${esc(c.productionHouseName)} ${c.productionHouseVerified ? '✓ Verified' : ''}</div>
                  </div>
                  <span class="ew-badge accepted">${esc(c.projectType)}</span>
                </div>
                ${c.synopsis ? `<div class="ew-app-meta" style="margin:6px 0;">${esc(c.synopsis)}</div>` : ''}
                <div style="display:flex;flex-direction:column;gap:6px;margin-top:8px;">
                  ${(c.characters || []).map(ch => {
                    const already = appliedCharKeys.has(`${c.id}:${ch.id}`);
                    return `<div style="display:flex;justify-content:space-between;align-items:center;gap:6px;font-size:0.78rem;padding:6px 8px;border-radius:8px;background:rgba(255,255,255,0.03);">
                      <span><strong>${esc(ch.name)}</strong> (${esc(ch.gender)}, ${ch.ageMin}-${ch.ageMax})</span>
                      ${already ? '<span class="ew-badge accepted">Applied ✓</span>' : `<button type="button" class="ew-btn ew-btn-primary ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.applyCall(${c.id}, ${ch.id}, '${esc(ch.name)}')">Apply Free</button>`}
                    </div>`;
                  }).join('')}
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:10px;">
                  <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="window.ACTOR_FACE_PAYMENTS.openCallBrief(${c.id})">View Brief</button>
                  ${c.castingCompanyId ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="window.ACTOR_FACE_PAYMENTS.openStudio(${c.castingCompanyId}, ${c.productionHouseId || 'null'})">Studio Profile</button>` : ''}
                  <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" ${saved ? 'disabled' : ''} onclick="window.ACTOR_FACE_PAYMENTS.saveToWishlist('FACE_CALL', ${c.id}, '${esc(c.title)}', '${esc(c.castingCompanyName + ' • ' + (c.shootLocation || c.castingCompanyCity || 'India'))}')">${saved ? 'Saved in Wishlist ✓' : 'Save to Wishlist'}</button>
                </div>
              </div>`;
            }).join('')}
          </div>` : '<p class="ew-app-meta" style="margin:0;">No active Face Request Casting Calls right now.</p>'}
        </div>`;
    } catch (_) {}
  }

  // 2. Audition Invites + CC-Actor Chat inside [data-view-panel="audition-invitations"]
  async function renderFaceAuditionInvitesAndMessages() {
    const audPanel = document.querySelector('[data-view-panel="audition-invitations"]');
    if (!audPanel) return;
    let box = document.getElementById('actor-face-audition-invites-box');
    if (!box) {
      box = document.createElement('div');
      box.id = 'actor-face-audition-invites-box';
      box.style.marginBottom = '18px';
      const target = document.getElementById('audition-invitations-list');
      if (target && target.parentElement) target.parentElement.insertBefore(box, target);
      else audPanel.appendChild(box);
    }
    try {
      const [ws, inbox, wish] = await Promise.all([
        api('/api/professionals/workspace/face-requests'),
        api('/api/professionals/workspace/messages/inbox').catch(() => ({ threads: [] })),
        api('/api/platform/wishlist').catch(() => [])
      ]);
      const invites = ws.invites || [];
      localState.invites = invites;
      localState.wishKeys = new Set((wish || []).map(w => `${String(w.itemType || '')}:${String(w.targetId || '')}`));
      const threads = inbox.threads || [];
      box.innerHTML = `
        <div class="ew-panel" style="padding:18px;border:1px solid rgba(56,189,248,0.28);margin-bottom:14px;">
          <h3 style="margin:0 0 8px;">🎭 Face Request Audition Invites (${invites.length})</h3>
          ${invites.length ? invites.map(i => {
            const saved = localState.wishKeys.has(`FACE_INVITE:${i.id}`);
            return `
            <div style="padding:12px 14px;border:1px solid rgba(255,255,255,0.12);border-radius:12px;margin-bottom:8px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;align-items:center;">
              <div>
                <strong>${esc(i.projectName)}</strong> — Character: <strong>${esc(i.characterName)}</strong>
                <span class="ew-badge ${i.status === 'ACCEPTED' ? 'accepted' : 'neutral'}">${esc(i.status)}</span>
                <div class="ew-app-meta">Casting Studio: ${esc(i.castingCompanyName)}${i.castingCompanyVerified ? ' ✓' : ''} · Production: ${esc(i.productionHouseName || '')} · ${esc(i.auditionMode)} · ${esc(i.scheduledDate || '')} ${esc(i.scheduledTime || '')}</div>
                ${i.characterBriefSnapshot ? `<div class="ew-app-meta">${esc(i.characterBriefSnapshot)}</div>` : ''}
                ${i.selfTapeVideoUrl ? `<a href="${esc(i.selfTapeVideoUrl)}" target="_blank" style="font-size:0.78rem;color:#34d399;">🎥 Self-Tape Uploaded ↗</a>` : ''}
              </div>
              <div style="display:flex;gap:6px;flex-wrap:wrap;">
                <button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.openInviteBrief(${i.id})">View Brief</button>
                ${i.castingCompanyId ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.openStudio(${i.castingCompanyId}, ${i.productionHouseId || 'null'})">Studio Profile</button>` : ''}
                <button type="button" class="ew-btn ew-btn-outline ew-btn-xs" ${saved ? 'disabled' : ''} onclick="window.ACTOR_FACE_PAYMENTS.saveToWishlist('FACE_INVITE', ${i.id}, '${esc(i.projectName + ' — ' + i.characterName)}', '${esc(i.castingCompanyName)}')">${saved ? 'Saved in Wishlist ✓' : 'Save to Wishlist'}</button>
                <button type="button" class="ew-btn ew-btn-primary ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.respondInvite(${i.id}, 'ACCEPT')">✓ ${i.auditionMode === 'SELF_TAPE' ? 'Accept &amp; Submit Self-Tape' : 'Accept Slot'}</button>
                ${i.status === 'INVITED' ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.respondInvite(${i.id}, 'DECLINE')">✕ Decline</button>` : ''}
                <button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.openCcChat(${i.faceRequestId}, '${esc(i.castingCompanyName)}')">💬 Message Studio</button>
              </div>
            </div>`;
          }).join('') : '<p class="ew-app-meta" style="margin:0;">No Face Request audition invites received yet.</p>'}
        </div>
        ${threads.length ? `
          <div class="ew-panel" style="padding:16px;border:1px solid rgba(167,139,250,0.28);">
            <h4 style="margin:0 0 8px;">💬 Messages with Casting Companies (${threads.length})</h4>
            <div style="display:flex;gap:8px;flex-wrap:wrap;">
              ${threads.map(t => `<button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.openCcChat(${t.faceRequestId}, '${esc(t.counterpartyName)}')">💬 ${esc(t.projectName)} (${esc(t.counterpartyName)})${t.unreadCount > 0 ? ' · ' + t.unreadCount + ' new' : ''}</button>`).join('')}
            </div>
            <div id="actor-cc-chat-box" style="margin-top:10px;"></div>
          </div>` : ''}`;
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
      box.style.marginBottom = '18px';
      const listEl = document.getElementById('my-payments-list');
      if (listEl && listEl.parentElement) listEl.parentElement.insertBefore(box, listEl);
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
        <div class="ew-panel" style="padding:18px;margin-bottom:14px;border:1px solid rgba(52,211,153,0.3);">
          <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:10px;">
            <div>
              <h3 style="margin:0;">Face Request Bookings, Advances &amp; Payout Account (AES-256 Encrypted)</h3>
              <p class="ew-app-meta" style="margin:3px 0 0;">Zero fee for actors · View booking fee, advance amounts, TDS deducted, Payment Advice PDFs, and confirm receipt.</p>
            </div>
            <span class="ew-badge ${pp.verified ? 'accepted' : 'neutral'}">${pp.verified ? '✓ Payout Profile Verified' : 'Setup Payout Details'}</span>
          </div>

          <form id="actor-payout-profile-form" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(170px,1fr));gap:10px;padding:12px;border-radius:10px;background:rgba(255,255,255,0.03);margin-bottom:12px;">
            <div>
              <label style="font-size:0.75rem;display:block;margin-bottom:4px;">Preferred Mode</label>
              <select name="preferredMode" class="ew-select">
                <option value="BANK" ${pp.preferredMode === 'BANK' ? 'selected' : ''}>Bank Account (NEFT/IMPS)</option>
                <option value="UPI" ${pp.preferredMode === 'UPI' ? 'selected' : ''}>UPI ID</option>
              </select>
            </div>
            <div><label style="font-size:0.75rem;display:block;margin-bottom:4px;">Account Holder Name</label><input name="accountHolderName" class="ew-input" value="${esc(pp.accountHolderName || pp.actorName || '')}"></div>
            <div><label style="font-size:0.75rem;display:block;margin-bottom:4px;">Bank Name</label><input name="bankName" class="ew-input" value="${esc(pp.bankName || '')}" placeholder="e.g., HDFC Bank"></div>
            <div><label style="font-size:0.75rem;display:block;margin-bottom:4px;">Bank Account (${esc(pp.maskedAccount || 'Not set')})</label><input name="accountNumber" class="ew-input" placeholder="Enter to set/update"></div>
            <div><label style="font-size:0.75rem;display:block;margin-bottom:4px;">IFSC Code</label><input name="ifscCode" class="ew-input" value="${esc(pp.ifscCode || '')}" placeholder="HDFC0001234"></div>
            <div><label style="font-size:0.75rem;display:block;margin-bottom:4px;">UPI ID (${esc(pp.maskedUpi || 'Optional')})</label><input name="upiId" class="ew-input" placeholder="name@upi"></div>
            <div><label style="font-size:0.75rem;display:block;margin-bottom:4px;">PAN for TDS (${esc(pp.maskedPan || 'Optional')})</label><input name="panNumber" class="ew-input" placeholder="ABCDE1234F" maxlength="10"></div>
            <div style="display:flex;align-items:flex-end;">
              <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm" style="width:100%;">🔒 Save &amp; Verify</button>
            </div>
          </form>

          ${fullOffers.length ? `
            <h4 style="margin:8px 0;">Booking Offers (${fullOffers.length})</h4>
            <div style="display:grid;gap:8px;margin-bottom:12px;">
              ${fullOffers.map(o => `
                <div style="padding:10px 12px;border:1px solid rgba(255,255,255,0.12);border-radius:10px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;align-items:center;">
                  <div>
                    <strong>${esc(o.projectName)}</strong> (${esc(o.requestCode)}) — Role: <strong>${esc(o.roleName)}</strong>
                    <div class="ew-app-meta">Studio: ${esc(o.castingCompanyName)} · Total Fee: <strong>${inr(o.totalFeeAmount)}</strong> · Advance: <strong>${inr(o.advanceAmount)}</strong> · Shoot: ${esc(o.shootStartDate || '—')} to ${esc(o.shootEndDate || '—')}</div>
                  </div>
                  <div style="display:flex;gap:6px;align-items:center;">
                    ${o.status === 'OFFER_SENT' ? `
                      <button type="button" class="ew-btn ew-btn-primary ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.respondNewOffer(${o.id}, 'ACCEPT')">✓ Accept Booking</button>
                      <button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.respondNewOffer(${o.id}, 'DECLINE')">✕ Decline</button>
                    ` : `<span class="ew-badge ${o.status === 'CONFIRMED' || o.status === 'ACCEPTED' ? 'accepted' : 'neutral'}">${esc(o.status)}</span>`}
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.openCcChat(${o.faceRequestId}, '${esc(o.castingCompanyName)}')">💬 Chat Studio</button>
                  </div>
                </div>
              `).join('')}
            </div>` : (legacyOffers.length ? `
            <h4 style="margin:8px 0;">Booking Offers from Face Requests (${legacyOffers.length})</h4>
            <div style="display:grid;gap:8px;margin-bottom:12px;">
              ${legacyOffers.map(o => `
                <div style="padding:10px 12px;border:1px solid rgba(255,255,255,0.12);border-radius:10px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;align-items:center;">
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

          <h4 style="margin:8px 0;">Face Request Advance Payments (${pays.length})</h4>
          ${pays.length ? pays.map(p => `
            <div style="padding:10px 12px;border:1px solid rgba(255,255,255,0.12);border-radius:10px;margin-bottom:8px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;align-items:center;">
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
          `).join('') : '<p class="ew-app-meta" style="margin:0;">No Face Request actor advances scheduled yet.</p>'}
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
        reason = prompt('Optional reason for declining:', '') || '';
      } else {
        selfTapeVideoUrl = prompt('Self-tape video URL (optional if in-person or uploading later):', '') || '';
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
      let box = document.getElementById('actor-cc-chat-box');
      if (!box) {
        alert(msgs.map(m => `${m.senderName}: ${m.body}`).join('\n') || 'No messages yet.');
        return;
      }
      box.innerHTML = `
        <div style="padding:12px;border:1px solid rgba(255,255,255,0.12);border-radius:10px;background:rgba(15,23,42,0.5);">
          <strong style="font-size:0.86rem;">Studio Chat: ${esc(studioName)}</strong>
          <div style="max-height:200px;overflow-y:auto;margin:8px 0;">
            ${msgs.map(m => `<div style="font-size:0.8rem;margin-bottom:5px;"><strong>${esc(m.senderName)}:</strong> ${esc(m.body)}</div>`).join('') || 'No messages yet.'}
          </div>
          <div style="display:flex;gap:8px;">
            <input id="actor-cc-msg-inp" class="ew-input" placeholder="Message Casting Company...">
            <button type="button" class="ew-btn ew-btn-primary ew-btn-xs" onclick="window.ACTOR_FACE_PAYMENTS.sendCcMsg(${faceRequestId}, '${esc(studioName)}')">Send</button>
          </div>
        </div>`;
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

  document.addEventListener('DOMContentLoaded', () => {
    window.ACTOR_FACE_PAYMENTS.refresh();
    document.querySelectorAll('[data-view], [data-goto-view]').forEach(btn => {
      btn.addEventListener('click', () => setTimeout(() => window.ACTOR_FACE_PAYMENTS.refresh(), 160));
    });
  });
})();
