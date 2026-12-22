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

  // Contact Release: Dedicated Professional Hub — My Productions, Profiles, Offer Letters, 25% Advance Payments, Shoot Schedule & Direct PC Chat
  async function renderContactReleaseActorPanel() {
    const dedicatedRoot = document.getElementById('pro-my-productions-root');
    const fallbackParent = document.querySelector('[data-view-panel="home"]') || document.querySelector('[data-view-panel="opportunities"]') || document.querySelector('[data-view-panel="audition-invitations"]') || document.body;
    const targetRoot = dedicatedRoot || (() => {
      let box = document.getElementById('actor-contact-release-box');
      if (!box) {
        box = document.createElement('div');
        box.id = 'actor-contact-release-box';
        box.style.marginBottom = '18px';
        fallbackParent.prepend(box);
      }
      return box;
    })();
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
  });
})();
