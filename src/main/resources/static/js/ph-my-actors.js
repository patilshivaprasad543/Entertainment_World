(function () {
  'use strict';

  const st = { contacts: [], offers: [], payments: [], schedules: [], chatOpenSpId: null, offerModalContact: null, movieFilter: 'ALL' };

  function esc(v) { return String(v ?? '').replace(/[&<>"']/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m])); }
  function inr(v) { return '₹' + Number(v || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 }); }
  function toast(msg, isErr) {
    if (window.PH?.toast) return window.PH.toast(msg, isErr);
    const el = document.getElementById('ph-toast');
    if (el) { el.textContent = msg; el.style.background = isErr ? '#991b1b' : '#065f46'; el.style.display = 'block'; setTimeout(() => { el.style.display = 'none'; }, 3600); }
    else alert(msg);
  }
  async function api(url, opts) {
    const res = await fetch(url, { credentials: 'same-origin', ...(opts || {}) });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.message || data.error || 'Request failed');
    return data;
  }

  async function renderMyActorsSection() {
    const content = document.getElementById('ph-content') || document.querySelector('.ph-content');
    if (!content) return;
    content.innerHTML = '<div class="ph-card">Loading My Actors (Released Contacts)...</div>';
    try {
      const [contacts, offers, payments, schedules] = await Promise.all([
        api('/api/ph/contact-release/released-contacts').catch(() => []),
        api('/api/ph/contact-release/offers').catch(() => []),
        api('/api/ph/contact-release/direct-payments').catch(() => []),
        api('/api/ph/contact-release/schedules').catch(() => [])
      ]);
      st.contacts = contacts || [];
      st.offers = offers || [];
      st.payments = payments || [];
      st.schedules = schedules || [];

      const badge = document.getElementById('badge-my-actors');
      if (badge) badge.textContent = String(st.contacts.length);

      const movieNames = Array.from(new Set(st.contacts.map(c => c.projectName).filter(Boolean)));
      const selMovie = st.movieFilter || 'ALL';
      const visibleContacts = selMovie === 'ALL' ? st.contacts : st.contacts.filter(c => c.projectName === selMovie);

      content.innerHTML = `
        <div class="ph-card" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
          <div>
            <h2 style="margin:0 0 4px;">🎭 My Actors (Released Contacts)</h2>
            <p class="dash-sub" style="margin:0;">Direct contacts unlocked after fee payment &amp; actor consent — chat, send offers, pay, and schedule shoots.</p>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
            <button type="button" class="ph-btn-outline" onclick="window.PH.switchSection('production-schedule')">📅 Production Schedule</button>
            <select class="ph-select" style="width:auto;min-width:190px;" onchange="window.PH_MY_ACTORS.setMovieFilter(this.value)">
              <option value="ALL" ${selMovie === 'ALL' ? 'selected' : ''}>All Movies (${st.contacts.length})</option>
              ${movieNames.map(name => `<option value="${esc(name)}" ${selMovie === name ? 'selected' : ''}>${esc(name)} (${st.contacts.filter(c => c.projectName === name).length})</option>`).join('')}
            </select>
            <button type="button" class="ph-btn-outline" onclick="window.PH_MY_ACTORS.render()">↻ Refresh</button>
          </div>
        </div>
        ${visibleContacts.length ? visibleContacts.map(c => renderActorCard(c)).join('') : `
          <div class="ph-card" style="text-align:center;padding:34px;">
            <h3 style="margin:0 0 6px;">${selMovie === 'ALL' ? 'No Released Contacts Yet' : 'No Released Contacts for ' + esc(selMovie)}</h3>
            <p class="dash-sub">Once you pay the Casting Company fee and the confirmed actor clicks <strong>Allow</strong>, their full profile, phone number, and email will appear here automatically.</p>
          </div>
        `}
        <div id="ph-my-actors-modal-host"></div>
      `;
    } catch (err) {
      content.innerHTML = `<div class="ph-card" style="color:#fca5a5;">${esc(err.message)}</div>`;
    }
  }

  function renderActorCard(c) {
    const actorOffers = st.offers.filter(o => Number(o.shortlistedProfileId) === Number(c.shortlistedProfileId));
    const latestOffer = actorOffers[0] || null;
    const actorPayments = st.payments.filter(p => latestOffer && Number(p.offerLetterId) === Number(latestOffer.id));
    const advancePaid = actorPayments.find(p => String(p.paymentStage).toUpperCase() === 'ADVANCE');
    const balancePaid = actorPayments.find(p => String(p.paymentStage).toUpperCase() === 'BALANCE');
    const actorSchedules = st.schedules.filter(s => Number(s.shortlistedProfileId) === Number(c.shortlistedProfileId));
    const acceptedOffer = actorOffers.find(o => o.status === 'ACCEPTED') || null;
    const salary = Number((acceptedOffer || latestOffer)?.totalFeeAmount || 0);
    const adv25 = Number((acceptedOffer || latestOffer)?.advanceAmount || (salary * 0.25));
    const remainingBalance = Math.max(0, salary - Number(advancePaid?.grossAmount || adv25));

    return `
      <div class="ph-card" style="border-color:rgba(52,211,153,0.34);">
        <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:14px;">
          <div style="display:flex;gap:14px;align-items:flex-start;flex:1 1 360px;min-width:0;">
            ${c.avatarUrl ? `<img src="${esc(c.avatarUrl)}" alt="${esc(c.actorName)}" style="width:68px;height:68px;border-radius:14px;object-fit:cover;border:1px solid rgba(52,211,153,0.45);flex-shrink:0;">`
              : `<div style="width:68px;height:68px;border-radius:14px;background:rgba(16,185,129,0.18);display:flex;align-items:center;justify-content:center;font-weight:900;font-size:1.4rem;color:#34d399;">${esc((c.actorName || 'A')[0])}</div>`}
            <div style="min-width:0;">
              <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
                <strong style="font-size:1.12rem;color:#f8fafc;">${esc(c.actorName)}</strong>
                <span class="ph-pill ph-pill-green">✓ Contact Unlocked</span>
                <span class="ph-pill ph-pill-blue">${esc(c.projectName)} · ${esc(c.characterName)}</span>
              </div>
              <div style="margin-top:6px;display:flex;gap:14px;flex-wrap:wrap;font-size:0.86rem;color:#34d399;font-weight:700;">
                <span>📞 ${esc(c.phone || 'Not provided')}</span>
                <span>✉️ ${esc(c.email || 'Not provided')}</span>
                ${c.city ? `<span style="color:#cbd5e1;font-weight:600;">📍 ${esc(c.city)}</span>` : ''}
              </div>
              <div style="margin-top:5px;font-size:0.8rem;color:#94a3b8;">
                ${esc(c.category || 'Actor')} ${c.gender ? '· ' + esc(c.gender) : ''} ${c.age ? '· ' + c.age + ' yrs' : ''} ${c.languages ? '· ' + esc(c.languages) : ''}
              </div>
              ${c.skills ? `<div style="margin-top:3px;font-size:0.79rem;color:#cbd5e1;"><strong>Skills:</strong> ${esc(c.skills)}</div>` : ''}
              ${c.bio ? `<div style="margin-top:3px;font-size:0.79rem;color:#94a3b8;">${esc(c.bio)}</div>` : ''}
              <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:7px;">
                ${c.showreelUrl ? `<a class="ph-btn-outline" style="text-decoration:none;padding:4px 9px;font-size:0.74rem;" target="_blank" href="${esc(c.showreelUrl)}">🎬 Showreel ↗</a>` : ''}
                ${c.auditionVideoUrl ? `<a class="ph-btn-outline" style="text-decoration:none;padding:4px 9px;font-size:0.74rem;" target="_blank" href="${esc(c.auditionVideoUrl)}">🎥 Audition Tape ↗</a>` : ''}
              </div>
            </div>
          </div>

          <div style="display:flex;flex-direction:column;gap:8px;min-width:190px;">
            ${!latestOffer ? `
              <button type="button" class="ph-btn" onclick="window.PH_MY_ACTORS.openOfferModal(${c.shortlistedProfileId})">
                📄 Send Offer Letter
              </button>` : ''}
            <button type="button" class="ph-btn" onclick="window.PH_MY_ACTORS.toggleChat(${c.shortlistedProfileId}, '${esc(c.actorName)}')">
              💬 Chat with Actor
            </button>
            ${acceptedOffer && !advancePaid ? `
              <button type="button" class="ph-btn-amber" onclick="window.PH_MY_ACTORS.openAdvanceModal(${acceptedOffer.id}, ${salary}, ${adv25}, '${esc(c.actorName)}', 'ADVANCE')">
                💳 Pay 25% Advance (${inr(adv25)})
              </button>` : ''}
            ${acceptedOffer && advancePaid && !balancePaid && remainingBalance > 0 ? `
              <button type="button" class="ph-btn-amber" onclick="window.PH_MY_ACTORS.openAdvanceModal(${acceptedOffer.id}, ${salary}, ${remainingBalance}, '${esc(c.actorName)}', 'BALANCE')">
                💳 Pay Balance (${inr(remainingBalance)})
              </button>` : ''}
            ${advancePaid ? `
              <button type="button" class="ph-btn-outline" onclick="window.PH_MY_ACTORS.openScheduleModal(${acceptedOffer.id}, '${esc(c.actorName)}', '${esc(acceptedOffer.shootStartDate || '')}', '${esc(acceptedOffer.shootLocation || c.city || '')}', '${esc(acceptedOffer.callTime || '07:00 AM')}')">
                Schedule Shoot Date
              </button>` : ''}
            ${acceptedOffer ? `
              <button type="button" class="ph-btn-outline" onclick="window.PH_MY_ACTORS.openExtraPaymentModal(${acceptedOffer.id}, '${esc(c.actorName)}')">
                + Send Extra Payment
              </button>` : ''}
          </div>
        </div>

        ${(actorOffers.length || actorPayments.length || actorSchedules.length) ? `
          <div style="margin-top:14px;padding-top:12px;border-top:1px solid rgba(139,26,26,0.12);display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
            <button type="button" class="ph-btn-outline" style="padding:6px 14px;font-size:0.78rem;"
              onclick="const b=document.getElementById('ph-actor-more-${c.shortlistedProfileId}');const open=b.style.display==='none';b.style.display=open?'block':'none';this.textContent=open?'Hide ▲':'More ▾ (${actorOffers.length} Offer${actorOffers.length === 1 ? '' : 's'} · ${actorPayments.length} Payment${actorPayments.length === 1 ? '' : 's'} · ${actorSchedules.length} Shoot${actorSchedules.length === 1 ? '' : 's'})';">
              More ▾ (${actorOffers.length} Offer${actorOffers.length === 1 ? '' : 's'} · ${actorPayments.length} Payment${actorPayments.length === 1 ? '' : 's'} · ${actorSchedules.length} Shoot${actorSchedules.length === 1 ? '' : 's'})
            </button>
            <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
              ${acceptedOffer ? `<span class="ph-pill ph-pill-green">Offer Accepted</span>` : (latestOffer ? `<span class="ph-pill ph-pill-amber">Offer ${esc(latestOffer.status)}</span>` : '')}
              ${balancePaid ? `<span class="ph-pill ph-pill-green">Paid in Full</span>` : (advancePaid ? `<span class="ph-pill ph-pill-amber">Advance Paid</span>` : '')}
              ${actorSchedules.length ? `<span class="ph-pill ph-pill-blue">Shoot Scheduled</span>` : ''}
            </div>
          </div>
          <div id="ph-actor-more-${c.shortlistedProfileId}" style="display:none;">
            ${latestOffer ? `
              <div style="margin-top:10px;display:flex;justify-content:flex-start;">
                <button type="button" class="ph-btn" style="padding:6px 12px;font-size:0.78rem;" onclick="window.PH_MY_ACTORS.openOfferModal(${c.shortlistedProfileId})">
                  📄 Send New Offer / Revise
                </button>
              </div>` : ''}` : ''}

        ${actorOffers.length ? `
          <div style="margin-top:12px;padding-top:10px;border-top:1px solid rgba(255,255,255,0.08);">
            <strong style="font-size:0.82rem;color:#cbd5e1;">Offer Letters (${actorOffers.length})</strong>
            ${actorOffers.map(o => `
              <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-top:6px;padding:8px 10px;border-radius:10px;background:rgba(7,11,22,0.65);border:1px solid rgba(255,255,255,0.07);font-size:0.8rem;">
                <div>
                  <strong>${esc(o.offerNumber)} v${o.version}</strong> · Salary: <strong>${inr(o.totalFeeAmount)}</strong> · Advance (25%): <strong style="color:#fde68a;">${inr(o.advanceAmount)}</strong>
                  <span class="ph-pill ${o.status === 'ACCEPTED' ? 'ph-pill-green' : (o.status === 'DECLINED' ? 'ph-pill-red' : 'ph-pill-amber')}">${esc(o.status)}</span>
                  ${o.actorComment ? `<div style="color:#93c5fd;margin-top:2px;">Actor note: ${esc(o.actorComment)}</div>` : ''}
                </div>
                <a class="ph-btn-outline" style="text-decoration:none;padding:4px 9px;font-size:0.74rem;" href="/api/ph/contact-release/offers/${o.id}/pdf">⬇ Offer PDF</a>
              </div>
            `).join('')}
          </div>` : ''}

        ${actorPayments.length ? `
          <div style="margin-top:10px;padding-top:10px;border-top:1px solid rgba(255,255,255,0.08);">
            <strong style="font-size:0.82rem;color:#cbd5e1;">Direct Payments Sent (${actorPayments.length})</strong>
            ${actorPayments.map(p => `
              <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-top:6px;padding:8px 10px;border-radius:10px;background:#F9FAFB;border:1px solid #E5E7EB;font-size:0.8rem;">
                <div>
                  <strong>${esc(p.paymentCode)} (${esc(p.paymentStage)})</strong> · Gross ${inr(p.grossAmount)}${Number(p.tdsAmount || 0) > 0 ? ` · TDS ${inr(p.tdsAmount)}` : ''} · Net Paid <strong style="color:#065F46;">${inr(p.paidAmount)}</strong> (${esc(p.paymentMethod)} · Ref: ${esc(p.referenceId || '-')})
                  ${p.notes ? `<div style="color:#6B7280;margin-top:2px;font-size:0.76rem;">${esc(p.notes)}</div>` : ''}
                </div>
                <span class="ph-pill ${p.actorConfirmationStatus === 'RECEIVED' ? 'ph-pill-green' : 'ph-pill-amber'}">${esc(p.actorConfirmationStatus === 'RECEIVED' ? 'Actor Confirmed Received ✓' : p.status)}</span>
              </div>
            `).join('')}
          </div>` : ''}

        ${actorSchedules.length ? `
          <div style="margin-top:10px;padding-top:10px;border-top:1px solid rgba(255,255,255,0.08);">
            <strong style="font-size:0.82rem;color:#cbd5e1;">Shoot Call Sheets (${actorSchedules.length})</strong>
            ${actorSchedules.map(s => `
              <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-top:6px;padding:8px 10px;border-radius:10px;background:rgba(59,130,246,0.08);border:1px solid rgba(96,165,250,0.25);font-size:0.8rem;">
                <div>📅 <strong>${esc(s.shootDate)}</strong> @ ${esc(s.callTime)} · ${esc(s.location)} <span class="ph-pill ph-pill-blue">${esc(s.attendanceStatus)} · ${esc(s.bookingStage)}</span>
                  ${s.actorConfirmedSchedule ? '<span class="ph-pill ph-pill-green">Actor Confirmed ✓</span>' : '<span class="ph-pill ph-pill-amber">Awaiting Actor Confirm</span>'}</div>
                <div style="display:flex;gap:6px;">
                  ${['JOINED', 'ABSENT'].includes(String(s.attendanceStatus || '').toUpperCase())
                    ? ''
                    : `<button type="button" class="ph-btn-outline" style="padding:4px 8px;font-size:0.72rem;" onclick="window.PH_MY_ACTORS.markAtt(${s.id}, 'JOINED', 'SHOOTING')">✓ Joined</button>
                       <button type="button" class="ph-btn-outline" style="padding:4px 8px;font-size:0.72rem;" onclick="window.PH_MY_ACTORS.markAtt(${s.id}, 'ABSENT', 'SCHEDULED')">✕ Absent</button>`}
                </div>
              </div>
            `).join('')}
          </div>` : ''}

        ${(actorOffers.length || actorPayments.length || actorSchedules.length) ? `</div>` : ''}

        <div id="ph-direct-chat-${c.shortlistedProfileId}" style="margin-top:10px;display:none;"></div>
      </div>`;
  }

  function openOfferModal(spId) {
    const c = st.contacts.find(x => Number(x.shortlistedProfileId) === Number(spId));
    if (!c) return;
    const host = document.getElementById('ph-my-actors-modal-host');
    const defShoot = new Date(Date.now() + 10 * 86400000).toISOString().slice(0, 10);
    const defValid = new Date(Date.now() + 5 * 86400000).toISOString().slice(0, 10);
    const defBal = new Date(Date.now() + 25 * 86400000).toISOString().slice(0, 10);
    host.innerHTML = `
      <div class="ph-modal-bg open" id="ph-offer-modal-bg">
        <div class="ph-modal">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
            <h3 style="margin:0;">📄 Send Offer Letter — ${esc(c.actorName)}</h3>
            <button type="button" class="ph-btn-outline" onclick="document.getElementById('ph-offer-modal-bg').remove()">✕</button>
          </div>
          <form id="ph-offer-form" class="ph-grid-2">
            <div><label class="ph-lbl">Project</label><input class="ph-input" value="${esc(c.projectName)}" readonly></div>
            <div><label class="ph-lbl">Character / Role</label><input class="ph-input" value="${esc(c.characterName)}" readonly></div>
            <div><label class="ph-lbl">Offer Type</label>
              <select name="offerType" class="ph-select">
                <option value="PER_PROJECT">Per Project (Total Salary)</option>
                <option value="DAY_RATE">Day Rate</option>
                <option value="PER_EPISODE">Per Episode</option>
              </select>
            </div>
            <div><label class="ph-lbl">Total Salary / Fee (INR) *</label><input id="ph-off-salary" name="feeAmount" type="number" min="1" step="1" class="ph-input" required placeholder="e.g. 50000"></div>
            <div><label class="ph-lbl">Advance % (Default 25%)</label><input id="ph-off-adv-pct" name="advancePercent" type="number" min="1" max="100" step="1" class="ph-input" value="25"></div>
            <div><label class="ph-lbl">Advance Amount (Auto 25%)</label><input id="ph-off-adv-amt" name="advanceAmount" type="number" step="0.01" class="ph-input" readonly></div>
            <div><label class="ph-lbl">Shoot Start Date</label><input name="shootStartDate" type="date" class="ph-input" value="${defShoot}"></div>
            <div><label class="ph-lbl">Balance Due Date</label><input name="balanceDueDate" type="date" class="ph-input" value="${defBal}"></div>
            <div><label class="ph-lbl">Shoot Location</label><input name="shootLocation" class="ph-input" value="${esc(c.city || '')}" placeholder="Studio / City"></div>
            <div><label class="ph-lbl">Call Time</label><input name="callTime" class="ph-input" value="07:00 AM"></div>
            <div><label class="ph-lbl">Offer Valid Until</label><input name="validUntil" type="date" class="ph-input" value="${defValid}"></div>
            <div><label class="ph-lbl">Working Hours</label><input name="workingHours" class="ph-input" value="12 hours shift"></div>
            <div style="grid-column:1/-1;"><label class="ph-lbl">Notes / Terms</label><textarea name="notes" class="ph-textarea" rows="2" placeholder="Travel, food, overtime, credit & confidentiality terms..."></textarea></div>
            <div style="grid-column:1/-1;display:flex;justify-content:flex-end;gap:8px;margin-top:6px;">
              <button type="button" class="ph-btn-outline" onclick="document.getElementById('ph-offer-modal-bg').remove()">Cancel</button>
              <button type="submit" class="ph-btn">📨 Send Offer Letter to Actor</button>
            </div>
          </form>
        </div>
      </div>`;

    const salEl = document.getElementById('ph-off-salary');
    const pctEl = document.getElementById('ph-off-adv-pct');
    const amtEl = document.getElementById('ph-off-adv-amt');
    const recalc = () => {
      const s = Number(salEl.value || 0);
      const p = Number(pctEl.value || 25);
      amtEl.value = s > 0 ? (s * p / 100).toFixed(2) : '';
    };
    salEl.addEventListener('input', recalc);
    pctEl.addEventListener('input', recalc);

    document.getElementById('ph-offer-form').addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const body = Object.fromEntries(new FormData(ev.target).entries());
      body.shortlistedProfileId = spId;
      body.unitCount = 1;
      try {
        await api('/api/ph/contact-release/offers?sendNow=true', {
          method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body)
        });
        toast(`Offer Letter sent to ${c.actorName}!`);
        document.getElementById('ph-offer-modal-bg')?.remove();
        await renderMyActorsSection();
      } catch (err) { toast(err.message, true); }
    });
  }

  function openAdvanceModal(offerId, salary, payAmt, actorName, stage = 'ADVANCE') {
    const isBalance = String(stage || 'ADVANCE').toUpperCase() === 'BALANCE';
    const stageLabel = isBalance ? 'Balance Payment' : '25% Advance';
    const host = document.getElementById('ph-my-actors-modal-host');
    const today = new Date().toISOString().slice(0, 10);
    host.innerHTML = `
      <div class="ph-modal-bg open" id="ph-adv-modal-bg">
        <div class="ph-modal" style="max-width:540px;">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
            <h3 style="margin:0;">💳 Pay ${stageLabel} — ${esc(actorName)}</h3>
            <button type="button" class="ph-btn-outline" onclick="document.getElementById('ph-adv-modal-bg').remove()">✕</button>
          </div>
          <div style="font-size:0.84rem;margin-bottom:12px;">
            Offer Salary: <strong>${inr(salary)}</strong> · ${stageLabel}: <strong style="color:#8b1a1a;">${inr(payAmt)}</strong> <small>(TDS deducted automatically per Admin tax settings)</small>
          </div>
          <div style="padding:12px;border:1px solid rgba(139,26,26,0.2);border-radius:12px;margin-bottom:14px;background:#fdf6ec;">
            <div style="font-size:0.82rem;margin-bottom:8px;"><strong>Recommended: Pay Online with Razorpay</strong> (UPI, Cards, NetBanking, Wallets)</div>
            <button type="button" id="ph-rzp-actor-pay-btn" class="ph-btn" style="width:100%;padding:11px 16px;">💳 Pay ${inr(payAmt)} via Razorpay</button>
            <div style="font-size:0.72rem;color:#6e5250;margin-top:6px;">Note: Collected via existing Razorpay Checkout; automated direct bank payouts require RazorpayX/Route.</div>
          </div>
          <div style="font-size:0.78rem;font-weight:800;color:#6e5250;margin-bottom:6px;text-transform:uppercase;letter-spacing:0.04em;">Or Record Offline Payment (UPI / NEFT / Cheque)</div>
          <form id="ph-adv-form" class="ph-grid-2">
            <div><label class="ph-lbl">Gross Amount (INR)</label><input name="grossAmount" type="number" step="0.01" class="ph-input" value="${Number(payAmt).toFixed(2)}" required></div>
            <div><label class="ph-lbl">Payment Method</label>
              <select name="paymentMethod" class="ph-select">
                <option value="UPI">UPI</option>
                <option value="NEFT">NEFT</option>
                <option value="IMPS">IMPS</option>
                <option value="RTGS">RTGS</option>
                <option value="CHEQUE">Cheque</option>
              </select>
            </div>
            <div><label class="ph-lbl">Payment Date</label><input name="paymentDate" type="date" class="ph-input" value="${today}" required></div>
            <div><label class="ph-lbl">UTR / Reference ID *</label><input name="referenceId" class="ph-input" required placeholder="e.g. UPI12345678"></div>
            <div style="grid-column:1/-1;"><label class="ph-lbl">Notes</label><input name="notes" class="ph-input" placeholder="${stageLabel} as per accepted offer letter"></div>
            <div style="grid-column:1/-1;display:flex;justify-content:flex-end;gap:8px;margin-top:6px;">
              <button type="button" class="ph-btn-outline" onclick="document.getElementById('ph-adv-modal-bg').remove()">Cancel</button>
              <button type="submit" class="ph-btn-outline">✓ Record Offline ${stageLabel}</button>
            </div>
          </form>
        </div>
      </div>`;

    document.getElementById('ph-rzp-actor-pay-btn')?.addEventListener('click', async () => {
      if (!window.EWRazorpay) { toast('Razorpay checkout library not loaded.', true); return; }
      const grossAmt = Number(document.querySelector('#ph-adv-form input[name="grossAmount"]')?.value || payAmt);
      try {
        await window.EWRazorpay.checkout({
          amount: grossAmt,
          currency: 'INR',
          description: `${stageLabel} — ${actorName}`,
          metadata: { moduleType: 'GENERAL', offerLetterId: offerId, paymentStage: isBalance ? 'BALANCE' : 'ADVANCE' },
          onSuccess: async (resp) => {
            const payId = resp?.razorpay_payment_id || resp?.paymentId || ('RZP-' + Date.now());
            await api('/api/ph/contact-release/direct-payments', {
              method: 'POST', headers: { 'Content-Type': 'application/json' },
              body: JSON.stringify({
                offerLetterId: offerId,
                paymentStage: isBalance ? 'BALANCE' : 'ADVANCE',
                grossAmount: grossAmt,
                paymentMethod: 'RAZORPAY',
                paymentDate: today,
                referenceId: payId,
                notes: `${stageLabel} paid via Razorpay (${payId})`,
                autoAcceptAgreement: true
              })
            });
            toast(`${stageLabel} paid via Razorpay for ${actorName}!`);
            document.getElementById('ph-adv-modal-bg')?.remove();
            await renderMyActorsSection();
          },
          onFailure: () => { toast('Razorpay payment cancelled or failed.', true); }
        });
      } catch (err) {
        if (!err || !err.cancelled) toast(err?.message || 'Razorpay payment failed.', true);
      }
    });

    document.getElementById('ph-adv-form').addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const body = Object.fromEntries(new FormData(ev.target).entries());
      body.offerLetterId = offerId;
      body.paymentStage = isBalance ? 'BALANCE' : 'ADVANCE';
      body.autoAcceptAgreement = true;
      try {
        await api('/api/ph/contact-release/direct-payments', {
          method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body)
        });
        toast(`${stageLabel} recorded for ${actorName}!`);
        document.getElementById('ph-adv-modal-bg')?.remove();
        await renderMyActorsSection();
      } catch (err) { toast(err.message, true); }
    });
  }

  function openExtraPaymentModal(offerId, actorName) {
    const host = document.getElementById('ph-my-actors-modal-host');
    const today = new Date().toISOString().slice(0, 10);
    host.innerHTML = `
      <div class="ph-modal-bg open" id="ph-extra-modal-bg">
        <div class="ph-modal" style="max-width:540px;">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
            <h3 style="margin:0;">Send Extra Payment — ${esc(actorName)}</h3>
            <button type="button" class="ph-btn-outline" onclick="document.getElementById('ph-extra-modal-bg').remove()">✕</button>
          </div>
          <p style="font-size:0.83rem;color:#6B7280;margin:0 0 12px;">
            Send additional money separate from the offer letter salary (bonus, travel, food, overtime, reimbursement, or extra shoot day).
          </p>
          <div class="ph-grid-2" style="margin-bottom:12px;">
            <div>
              <label class="ph-lbl">Reason / Category *</label>
              <select id="ph-extra-reason" class="ph-select">
                <option value="Bonus">Bonus</option>
                <option value="Travel / Conveyance Allowance">Travel / Conveyance Allowance</option>
                <option value="Food / Accommodation Allowance">Food / Accommodation Allowance</option>
                <option value="Overtime / Extra Shift">Overtime / Extra Shift</option>
                <option value="Costume / Props Reimbursement">Costume / Props Reimbursement</option>
                <option value="Extra Shoot Day">Extra Shoot Day</option>
                <option value="Other">Other</option>
              </select>
            </div>
            <div>
              <label class="ph-lbl">Extra Amount (INR) *</label>
              <input id="ph-extra-amt" type="number" min="1" step="0.01" class="ph-input" placeholder="e.g. 5000" required>
            </div>
            <div style="grid-column:1/-1;">
              <label class="ph-lbl">Note (Visible to Actor)</label>
              <input id="ph-extra-note" class="ph-input" placeholder="e.g. Flight reimbursement or overtime for night shoot">
            </div>
          </div>
          <div style="padding:12px;border:1px solid #E5E7EB;border-radius:12px;margin-bottom:14px;background:#F9FAFB;">
            <div style="font-size:0.82rem;margin-bottom:8px;"><strong>Recommended: Pay Online with Razorpay</strong> (UPI, Cards, NetBanking, Wallets)</div>
            <button type="button" id="ph-rzp-extra-pay-btn" class="ph-btn" style="width:100%;padding:10px 16px;">Pay Extra Amount via Razorpay</button>
          </div>
          <div style="font-size:0.76rem;font-weight:700;color:#6B7280;margin-bottom:6px;text-transform:uppercase;letter-spacing:0.04em;">Or Record Offline Payment (UPI / NEFT / Cheque)</div>
          <form id="ph-extra-form" class="ph-grid-2">
            <div><label class="ph-lbl">Payment Method</label>
              <select name="paymentMethod" class="ph-select">
                <option value="UPI">UPI</option>
                <option value="NEFT">NEFT</option>
                <option value="IMPS">IMPS</option>
                <option value="RTGS">RTGS</option>
                <option value="CHEQUE">Cheque</option>
              </select>
            </div>
            <div><label class="ph-lbl">Payment Date</label><input name="paymentDate" type="date" class="ph-input" value="${today}" required></div>
            <div style="grid-column:1/-1;"><label class="ph-lbl">UTR / Reference ID *</label><input name="referenceId" class="ph-input" required placeholder="e.g. UPI12345678"></div>
            <div style="grid-column:1/-1;display:flex;justify-content:flex-end;gap:8px;margin-top:6px;">
              <button type="button" class="ph-btn-outline" onclick="document.getElementById('ph-extra-modal-bg').remove()">Cancel</button>
              <button type="submit" class="ph-btn-outline">Record Offline Extra Payment</button>
            </div>
          </form>
        </div>
      </div>`;

    const buildNote = (extraRef) => {
      const reason = document.getElementById('ph-extra-reason')?.value || 'Extra Payment';
      const note = document.getElementById('ph-extra-note')?.value?.trim() || '';
      return `${reason}${note ? ' — ' + note : ''}${extraRef ? ' (' + extraRef + ')' : ''}`;
    };

    document.getElementById('ph-rzp-extra-pay-btn')?.addEventListener('click', async () => {
      if (!window.EWRazorpay) { toast('Razorpay checkout library not loaded.', true); return; }
      const amt = Number(document.getElementById('ph-extra-amt')?.value || 0);
      if (!amt || amt <= 0) { toast('Please enter an amount greater than 0.', true); return; }
      const reason = document.getElementById('ph-extra-reason')?.value || 'Extra Payment';
      try {
        await window.EWRazorpay.checkout({
          amount: amt,
          currency: 'INR',
          description: `Extra Payment (${reason}) — ${actorName}`,
          metadata: { moduleType: 'GENERAL', offerLetterId: offerId, paymentStage: 'EXTRA', reason },
          onSuccess: async (resp) => {
            const payId = resp?.razorpay_payment_id || resp?.paymentId || ('RZP-' + Date.now());
            await api('/api/ph/contact-release/direct-payments', {
              method: 'POST', headers: { 'Content-Type': 'application/json' },
              body: JSON.stringify({
                offerLetterId: offerId,
                paymentStage: 'EXTRA',
                grossAmount: amt,
                paymentMethod: 'RAZORPAY',
                paymentDate: today,
                referenceId: payId,
                notes: buildNote('Razorpay ' + payId),
                autoAcceptAgreement: true
              })
            });
            toast(`Extra payment of ${inr(amt)} sent via Razorpay to ${actorName}!`);
            document.getElementById('ph-extra-modal-bg')?.remove();
            await renderMyActorsSection();
          },
          onFailure: () => { toast('Razorpay payment cancelled or failed.', true); }
        });
      } catch (err) {
        if (!err || !err.cancelled) toast(err?.message || 'Razorpay payment failed.', true);
      }
    });

    document.getElementById('ph-extra-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const amt = Number(document.getElementById('ph-extra-amt')?.value || 0);
      if (!amt || amt <= 0) { toast('Please enter an amount greater than 0.', true); return; }
      const body = Object.fromEntries(new FormData(ev.target).entries());
      body.offerLetterId = offerId;
      body.paymentStage = 'EXTRA';
      body.grossAmount = amt;
      body.notes = buildNote();
      body.autoAcceptAgreement = true;
      try {
        await api('/api/ph/contact-release/direct-payments', {
          method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body)
        });
        toast(`Extra payment of ${inr(amt)} recorded for ${actorName}!`);
        document.getElementById('ph-extra-modal-bg')?.remove();
        await renderMyActorsSection();
      } catch (err) { toast(err.message, true); }
    });
  }

  function openScheduleModal(offerId, actorName, defDate, defLoc, defTime) {
    const host = document.getElementById('ph-my-actors-modal-host');
    const dateVal = defDate || new Date(Date.now() + 7 * 86400000).toISOString().slice(0, 10);
    host.innerHTML = `
      <div class="ph-modal-bg open" id="ph-sched-modal-bg">
        <div class="ph-modal" style="max-width:480px;">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
            <h3 style="margin:0;">📅 Schedule Shoot — ${esc(actorName)}</h3>
            <button type="button" class="ph-btn-outline" onclick="document.getElementById('ph-sched-modal-bg').remove()">✕</button>
          </div>
          <form id="ph-sched-form" class="ph-grid-2">
            <div><label class="ph-lbl">Shoot Date *</label><input name="shootDate" type="date" class="ph-input" value="${esc(dateVal)}" required></div>
            <div><label class="ph-lbl">Call Time *</label><input name="callTime" class="ph-input" value="${esc(defTime || '07:00 AM')}" required></div>
            <div style="grid-column:1/-1;"><label class="ph-lbl">Location / Studio *</label><input name="location" class="ph-input" value="${esc(defLoc)}" required placeholder="Film City / Studio"></div>
            <div style="grid-column:1/-1;"><label class="ph-lbl">Call Sheet Notes</label><input name="notes" class="ph-input" placeholder="Costume fitting, reporting desk..."></div>
            <div style="grid-column:1/-1;display:flex;justify-content:flex-end;gap:8px;margin-top:6px;">
              <button type="button" class="ph-btn-outline" onclick="document.getElementById('ph-sched-modal-bg').remove()">Cancel</button>
              <button type="submit" class="ph-btn">✓ Send Shoot Schedule</button>
            </div>
          </form>
        </div>
      </div>`;
    document.getElementById('ph-sched-form').addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const body = Object.fromEntries(new FormData(ev.target).entries());
      body.offerLetterId = offerId;
      try {
        await api('/api/ph/contact-release/schedules', {
          method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body)
        });
        toast(`Shoot schedule sent to ${actorName}!`);
        document.getElementById('ph-sched-modal-bg')?.remove();
        await renderMyActorsSection();
      } catch (err) { toast(err.message, true); }
    });
  }

  async function toggleChat(spId, actorName) {
    const box = document.getElementById(`ph-direct-chat-${spId}`);
    if (!box) return;
    if (box.style.display === 'block' && !box.dataset.force) { box.style.display = 'none'; return; }
    delete box.dataset.force;
    box.style.display = 'block';
    const msgs = await api(`/api/ph/contact-release/chat/${spId}`).catch(() => []);
    box.innerHTML = `
      <div style="padding:12px;border-radius:12px;background:rgba(7,11,22,0.85);border:1px solid rgba(52,211,153,0.3);">
        <strong style="font-size:0.84rem;">💬 Direct Chat with ${esc(actorName)}</strong>
        <div style="max-height:200px;overflow-y:auto;margin:8px 0;display:grid;gap:5px;">
          ${msgs.length ? msgs.map(m => `<div style="font-size:0.8rem;padding:6px 8px;border-radius:8px;background:${m.senderRole === 'PRODUCTION_HOUSE' ? 'rgba(16,185,129,0.16)' : 'rgba(255,255,255,0.06)'};"><strong>${esc(m.senderName)}:</strong> ${esc(m.body)} <small style="color:#94a3b8;float:right;">${esc(String(m.sentAt || '').replace('T', ' ').slice(0, 16))}</small></div>`).join('') : '<div style="font-size:0.8rem;color:#94a3b8;">No messages yet. Say hello directly!</div>'}
        </div>
        <div style="display:flex;gap:8px;">
          <input id="ph-direct-msg-${spId}" class="ph-input" placeholder="Message ${esc(actorName)} directly...">
          <button type="button" class="ph-btn" onclick="window.PH_MY_ACTORS.sendChat(${spId}, '${esc(actorName)}')">Send</button>
        </div>
      </div>`;
  }

  async function sendChat(spId, actorName) {
    const inp = document.getElementById(`ph-direct-msg-${spId}`);
    const body = inp?.value.trim();
    if (!body) return;
    try {
      await api(`/api/ph/contact-release/chat/${spId}`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ body })
      });
      const box = document.getElementById(`ph-direct-chat-${spId}`);
      if (box) box.dataset.force = '1';
      await toggleChat(spId, actorName);
    } catch (err) { toast(err.message, true); }
  }

  async function markAtt(id, attendanceStatus, bookingStage) {
    try {
      await api(`/api/ph/contact-release/schedules/${id}/attendance`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ attendanceStatus, bookingStage })
      });
      toast('Attendance updated: ' + attendanceStatus);
      await renderMyActorsSection();
    } catch (err) { toast(err.message, true); }
  }

  window.PH_MY_ACTORS = { render: renderMyActorsSection, setMovieFilter: (val) => { st.movieFilter = val || 'ALL'; renderMyActorsSection(); }, openOfferModal, openAdvanceModal, openExtraPaymentModal, openScheduleModal, toggleChat, sendChat, markAtt };

  document.addEventListener('DOMContentLoaded', () => {
    const navBtn = document.querySelector('.ph-nav-btn[data-sec="my-actors"]');
    if (navBtn) {
      navBtn.addEventListener('click', (e) => {
        e.preventDefault();
        e.stopPropagation();
        document.querySelectorAll('.ph-nav-btn').forEach(b => b.classList.remove('active'));
        navBtn.classList.add('active');
        document.getElementById('ph-sidebar')?.classList.remove('open');
        document.getElementById('ph-backdrop')?.classList.remove('open');
        renderMyActorsSection();
      }, true);
    }
    let myActorsBadgeLoaded = false;
    window.addEventListener('ph:overview-loaded', (ev) => {
      const ph = ev?.detail?.productionHouse;
      const isVerified = ph && String(ph.verificationStatus || '').toUpperCase() === 'APPROVED' && !ph.suspended;
      if (!isVerified || myActorsBadgeLoaded) return;
      myActorsBadgeLoaded = true;
      api('/api/ph/contact-release/released-contacts').then(list => {
        const badge = document.getElementById('badge-my-actors');
        if (badge && Array.isArray(list)) badge.textContent = String(list.length);
      }).catch(() => {});
    });
  });
})();
