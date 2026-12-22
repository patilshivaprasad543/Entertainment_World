(() => {
    'use strict';

    const state = {
        loaded: false,
        loading: false,
        activeTab: 'explore', // explore | upcoming | tickets
        events: [],
        bookings: [],
        profile: {},
        eventPassUsed: 0,
        eventPassLimit: 0,
        eventPriorityLevel: 'LOCKED',
        eventPriorityLabel: 'Upgrade Required'
    };

    const $ = (sel) => document.querySelector(sel);
    const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[c]));

    function showToast(msg) {
        const el = document.getElementById('ew-toast');
        if (el) {
            el.textContent = msg;
            el.hidden = false;
            el.classList.add('show');
            clearTimeout(window.__pepToastTimer);
            window.__pepToastTimer = setTimeout(() => {
                el.classList.remove('show');
                el.hidden = true;
            }, 3600);
        } else {
            window.alert(msg);
        }
    }

    async function assertPassSessionRole() {
        const res = await fetch('/api/auth/session', { credentials: 'same-origin', cache: 'no-store' });
        if (!res.ok) {
            throw new Error('Your login session expired. Please sign in as Professional again.');
        }
        const sessionUser = await res.json().catch(() => null);
        const role = String(sessionUser?.role || '').trim().toUpperCase();
        if (role && role !== 'USER' && role !== 'ACTOR' && role !== 'INFLUENCER') {
            throw new Error(`Your browser session switched to ${sessionUser?.displayName || role} in another tab. Sign in as Professional again to book event passes (or use an Incognito window for multiple portals).`);
        }
        return sessionUser;
    }

    async function api(url, opts) {
        const res = await fetch(url, Object.assign({ credentials: 'same-origin', cache: 'no-store' }, opts));
        if (res.status === 401) {
            window.location.href = document.body?.dataset?.login || '/unified-login.html';
            throw new Error('Authentication required');
        }
        const text = await res.text();
        let data = {};
        try { data = text ? JSON.parse(text) : {}; } catch { data = { message: text }; }
        if (res.status === 403) {
            const msg = String(data.message || data.error || '');
            if (/access denied for role|suspended|waiting for admin approval|rejected by admin|please sign in/i.test(msg)) {
                throw new Error(`${msg}. If another tab signed into another portal (e.g. Event Management), sign in here as Professional again or use an Incognito window.`);
            }
            throw new Error(msg || 'Action restricted by your current plan.');
        }
        if (!res.ok) {
            throw new Error(data.message || data.error || `Request failed (${res.status})`);
        }
        return data;
    }

    function openPlansView() {
        if (typeof window.__ewSwitchProView === 'function') {
            window.__ewSwitchProView('plans');
        } else {
            document.querySelector('.ew-nav-item[data-view="plans"]')?.click();
        }
    }

    function ensureModalRoot() {
        let modal = document.getElementById('pep-book-modal');
        if (modal) return modal;
        modal = document.createElement('div');
        modal.id = 'pep-book-modal';
        modal.hidden = true;
        modal.style.cssText = 'position:fixed;inset:0;z-index:10050;background:rgba(45,24,22,0.58);backdrop-filter:blur(4px);display:flex;align-items:center;justify-content:center;padding:16px;';
        modal.innerHTML = `
            <div style="width:min(560px,100%);max-height:90vh;overflow-y:auto;background:#fffdf9;color:#4a2c2a;border:1px solid rgba(139,26,26,0.22);border-top:4px solid #b91c1c;border-radius:16px;box-shadow:0 24px 60px rgba(94,11,11,0.26);">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;padding:16px 20px;background:#f9ebe0;border-bottom:1px solid rgba(139,26,26,0.16);">
                    <h3 id="pep-modal-title" style="margin:0;color:#8b1a1a;font-size:1.05rem;">Book Event Pass</h3>
                    <button type="button" id="pep-modal-close" style="width:32px;height:32px;border-radius:8px;border:1px solid rgba(139,26,26,0.22);background:#fffdf9;color:#8b1a1a;font-size:1.25rem;cursor:pointer;">&times;</button>
                </div>
                <div id="pep-modal-body" style="padding:18px 20px;"></div>
            </div>
        `;
        document.body.appendChild(modal);
        modal.querySelector('#pep-modal-close').addEventListener('click', () => { modal.hidden = true; });
        modal.addEventListener('click', (e) => { if (e.target === modal) modal.hidden = true; });
        return modal;
    }

    function openBookingModal(ev, triggerBtn) {
        const remPasses = Number(ev.passesRemaining ?? 0);
        const planRemaining = Math.max(0, Number(state.eventPassLimit || 0) - Number(state.eventPassUsed || 0));
        if (planRemaining <= 0) {
            showToast(`Your plan event pass quota is full (${state.eventPassUsed}/${state.eventPassLimit}). Upgrade to Pro or cancel an unused pass.`);
            return;
        }
        if (remPasses <= 0) {
            showToast('All passes for this event are currently sold out.');
            return;
        }
        const modal = ensureModalRoot();
        const titleEl = modal.querySelector('#pep-modal-title');
        const bodyEl = modal.querySelector('#pep-modal-body');
        const unitPrice = Number(ev.price || 0);
        const maxGuests = Math.max(1, Math.min(remPasses, planRemaining, 10));
        const p = state.profile || {};

        titleEl.textContent = `Book Pass — ${ev.title}`;
        bodyEl.innerHTML = `
            <div style="padding:12px 14px;background:#f9ebe0;border:1px solid rgba(139,26,26,0.16);border-radius:10px;margin-bottom:14px;font-size:0.86rem;line-height:1.5;">
                <strong style="color:#8b1a1a;display:block;font-size:0.96rem;">${esc(ev.title)}</strong>
                <div>${esc(ev.date || 'TBA')} &bull; ${esc(ev.time || 'TBA')}</div>
                <div>${esc(ev.venue || ev.city || 'Venue TBA')} &bull; Host: ${esc(ev.organizer || 'Organizer')}</div>
                <div style="margin-top:4px;font-weight:700;color:#8b1a1a;">
                    ${unitPrice > 0 ? `₹${unitPrice.toLocaleString('en-IN')} per pass` : 'Free Entry Pass'} &bull; ${remPasses} remaining
                </div>
            </div>
            <form id="pep-book-form" style="display:grid;gap:12px;">
                <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
                    <label style="display:grid;gap:5px;font-size:0.82rem;font-weight:700;color:#5e0b0b;">
                        Number of Passes
                        <input id="pep-guest-count" type="number" min="1" max="${maxGuests}" value="1" class="ew-input" required>
                    </label>
                    <label style="display:grid;gap:5px;font-size:0.82rem;font-weight:700;color:#5e0b0b;">
                        Total Payable
                        <div id="pep-total-display" style="padding:9px 12px;border-radius:8px;background:#fee2e2;color:#8b1a1a;font-weight:800;">
                            ${unitPrice > 0 ? `₹${unitPrice.toLocaleString('en-IN')}` : 'Free'}
                        </div>
                    </label>
                </div>
                <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
                    <label style="display:grid;gap:5px;font-size:0.82rem;font-weight:700;color:#5e0b0b;">
                        Attendee Name *
                        <input id="pep-att-name" type="text" class="ew-input" value="${esc(p.fullName || '')}" required>
                    </label>
                    <label style="display:grid;gap:5px;font-size:0.82rem;font-weight:700;color:#5e0b0b;">
                        Phone
                        <input id="pep-att-phone" type="tel" class="ew-input" value="${esc(p.phone || '')}" placeholder="Contact number">
                    </label>
                </div>
                <label style="display:grid;gap:5px;font-size:0.82rem;font-weight:700;color:#5e0b0b;">
                    Email
                    <input id="pep-att-email" type="email" class="ew-input" value="${esc(p.email || '')}" placeholder="Email for ticket">
                </label>
                <label style="display:grid;gap:5px;font-size:0.82rem;font-weight:700;color:#5e0b0b;">
                    Notes (Optional)
                    <textarea id="pep-att-note" rows="2" class="ew-textarea" placeholder="Seat preference or arrival note"></textarea>
                </label>
                <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:4px;">
                    <button type="button" id="pep-cancel-btn" class="ew-btn ew-btn-outline ew-btn-sm">Cancel</button>
                    <button type="submit" id="pep-confirm-btn" class="ew-btn ew-btn-primary ew-btn-sm">
                        ${unitPrice > 0 ? `Pay ₹${unitPrice.toLocaleString('en-IN')} &amp; Confirm Pass` : 'Confirm Free Pass'}
                    </button>
                </div>
            </form>
        `;
        modal.hidden = false;

        const countInput = bodyEl.querySelector('#pep-guest-count');
        const totalEl = bodyEl.querySelector('#pep-total-display');
        const confirmBtn = bodyEl.querySelector('#pep-confirm-btn');
        const updateTotal = () => {
            const g = Math.max(1, Math.min(maxGuests, parseInt(countInput.value, 10) || 1));
            const total = unitPrice > 0 ? unitPrice * g : 0;
            totalEl.textContent = total > 0 ? `₹${total.toLocaleString('en-IN')}` : 'Free';
            confirmBtn.textContent = total > 0 ? `Pay ₹${total.toLocaleString('en-IN')} & Confirm Pass` : 'Confirm Free Pass';
        };
        countInput.addEventListener('input', updateTotal);
        bodyEl.querySelector('#pep-cancel-btn').addEventListener('click', () => { modal.hidden = true; });

        bodyEl.querySelector('#pep-book-form').addEventListener('submit', async (formEv) => {
            formEv.preventDefault();
            const guestCount = Math.max(1, Math.min(maxGuests, parseInt(countInput.value, 10) || 1));
            const name = bodyEl.querySelector('#pep-att-name').value.trim();
            const phone = bodyEl.querySelector('#pep-att-phone').value.trim();
            const email = bodyEl.querySelector('#pep-att-email').value.trim();
            const note = bodyEl.querySelector('#pep-att-note').value.trim();
            if (!name) return showToast('Please enter attendee name.');

            const notesSummary = [
                `Guests: ${guestCount}`,
                `Attendee: ${name}`,
                phone ? `Phone: ${phone}` : '',
                email ? `Email: ${email}` : '',
                note ? `Note: ${note}` : ''
            ].filter(Boolean).join(' | ');

            const totalAmount = unitPrice > 0 ? unitPrice * guestCount : 0;
            modal.hidden = true;
            try {
                await assertPassSessionRole();
                if (totalAmount > 0) {
                    if (!window.EWRazorpay) {
                        throw new Error('Razorpay checkout script is not loaded.');
                    }
                    await window.EWRazorpay.checkout({
                        amount: totalAmount,
                        currency: 'INR',
                        receipt: `evt_pass_${ev.id}`,
                        description: `Event Pass (${guestCount}): ${ev.title}`,
                        buttonEl: triggerBtn,
                        metadata: {
                            moduleType: 'EVENT_PASS',
                            targetId: ev.id,
                            title: ev.title,
                            venueOrHost: `${ev.venue || ev.city || ''} (${ev.organizer || ''})`.trim(),
                            scheduledSlot: `${ev.date || ''} ${ev.time || ''}`.trim(),
                            guestCount,
                            notes: notesSummary
                        }
                    });
                    showToast(`Payment verified & ${guestCount} Event Pass(es) confirmed!`);
                } else {
                    await api('/api/users/dashboard/bookings', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({
                            bookingType: 'EVENT_PASS',
                            targetId: ev.id,
                            title: ev.title,
                            venueOrHost: `${ev.venue || ev.city || ''} (${ev.organizer || ''})`.trim(),
                            scheduledSlot: `${ev.date || ''} ${ev.time || ''}`.trim(),
                            guestCount,
                            amount: 0,
                            notes: notesSummary
                        })
                    });
                    showToast(`${guestCount} free Event Pass(es) confirmed!`);
                }
                state.activeTab = 'tickets';
                await load();
            } catch (err) {
                if (err && err.cancelled) return;
                showToast(err.message || 'Unable to complete booking.');
            }
        });
    }

    function openTicketPrintWindow(b) {
        const win = window.open('', '_blank', 'width=720,height=640');
        if (!win) {
            showToast('Popup blocked — please allow popups to print your pass.');
            return;
        }
        const html = `<!doctype html><html><head><meta charset="utf-8"><title>Event Pass ${esc(b.ticketCode || b.bookingCode)}</title>
        <style>
            body{font-family:'Segoe UI',Arial,sans-serif;background:#fdf3e7;color:#4a2c2a;padding:36px;margin:0}
            .ticket{max-width:600px;margin:0 auto;background:#fffdf9;border:2px solid #8b1a1a;border-radius:18px;overflow:hidden;box-shadow:0 16px 40px rgba(94,11,11,0.16)}
            .hdr{background:linear-gradient(135deg,#5e0b0b,#b91c1c);color:#fff;padding:24px 28px}
            .hdr small{letter-spacing:0.14em;text-transform:uppercase;color:#fde68a;font-weight:700}
            .hdr h1{margin:6px 0 0;font-size:1.5rem}
            .body{padding:24px 28px;display:grid;gap:14px}
            .row{display:flex;justify-content:space-between;border-bottom:1px dashed rgba(139,26,26,0.25);padding-bottom:10px;gap:12px}
            .lbl{font-size:0.78rem;text-transform:uppercase;color:#6b4440;font-weight:700}
            .val{font-weight:700;color:#8b1a1a;text-align:right}
            .code{background:#f9ebe0;border:1px solid rgba(139,26,26,0.25);border-radius:12px;padding:14px;text-align:center;font-size:1.35rem;font-weight:800;letter-spacing:0.12em;color:#8b1a1a}
            @media print{body{background:#fff;padding:0}.ticket{box-shadow:none}}
        </style></head><body>
        <div class="ticket">
            <div class="hdr"><small>Entertainment World &bull; Digital Event Pass</small><h1>${esc(b.title)}</h1></div>
            <div class="body">
                <div class="code">${esc(b.ticketCode || b.bookingCode)}</div>
                <div class="row"><span class="lbl">Booking Code</span><span class="val">${esc(b.bookingCode)}</span></div>
                <div class="row"><span class="lbl">Venue &amp; Host</span><span class="val">${esc(b.venueOrHost || 'TBA')}</span></div>
                <div class="row"><span class="lbl">Schedule</span><span class="val">${esc(b.scheduledSlot || 'TBA')}</span></div>
                <div class="row"><span class="lbl">Access Tier</span><span class="val">${esc(b.priorityLabel || b.priorityLevel || 'Standard')}</span></div>
                <div class="row"><span class="lbl">Amount Paid</span><span class="val">${Number(b.amount || 0) > 0 ? '₹' + Number(b.amount).toLocaleString('en-IN') : 'Free Pass'}</span></div>
                <div class="row"><span class="lbl">Status</span><span class="val">${esc(b.status)}</span></div>
                <div style="font-size:0.82rem;color:#6b4440">${esc(b.notes || '')}</div>
            </div>
        </div>
        <script>setTimeout(()=>window.print(),300);</script>
        </body></html>`;
        win.document.open();
        win.document.write(html);
        win.document.close();
    }

    function render() {
        const quotaEl = $('#pep-quota-banner');
        const gridEl = $('#pep-events-grid');
        const ticketsBadge = $('#pep-tickets-count');
        if (!gridEl) return;

        const isLocked = state.eventPriorityLevel === 'LOCKED' || Number(state.eventPassLimit || 0) <= 0;
        const hasPriority = state.eventPriorityLevel === 'VIP_PRIORITY' || state.eventPriorityLevel === 'EARLY_ACCESS';
        const ticketBookings = state.bookings.filter((b) => String(b.bookingType || '').toUpperCase() === 'EVENT_PASS');
        const activeTickets = ticketBookings.filter((b) => b.status !== 'CANCELLED_REFUNDED');
        if (ticketsBadge) ticketsBadge.textContent = String(activeTickets.length);

        const navBadge = $('#pep-nav-badge');
        if (navBadge) {
            navBadge.textContent = String(activeTickets.length);
            navBadge.hidden = activeTickets.length === 0;
        }

        if (quotaEl) {
            quotaEl.innerHTML = `
                <div class="ew-panel" style="display:flex;justify-content:space-between;align-items:center;gap:14px;flex-wrap:wrap;padding:14px 18px;background:#f9ebe0;border:1px solid rgba(139,26,26,0.22);border-left:4px solid #b91c1c;margin-bottom:14px;">
                    <div>
                        <strong style="color:#8b1a1a;">Event Pass Quota: ${state.eventPassUsed} / ${state.eventPassLimit} Passes Used</strong>
                        <div style="font-size:0.84rem;color:#6b4440;margin-top:2px;">
                            Access Level: <strong style="color:#8b1a1a;">${esc(state.eventPriorityLabel)}</strong>
                            ${isLocked ? ' — Upgrade to Professional Premium (10 passes) or Pro (15 VIP passes) to book event passes.' : ''}
                        </div>
                    </div>
                    ${isLocked ? '<button type="button" id="pep-upgrade-btn" class="ew-btn ew-btn-primary ew-btn-sm">Upgrade Plan &rarr;</button>' : ''}
                </div>
            `;
            quotaEl.querySelector('#pep-upgrade-btn')?.addEventListener('click', openPlansView);
        }

        document.querySelectorAll('#pep-subtabs [data-pep-tab]').forEach((btn) => {
            btn.classList.toggle('active', btn.dataset.pepTab === state.activeTab);
        });

        const q = ($('#pep-search-input')?.value || '').trim().toLowerCase();

        if (state.activeTab === 'tickets') {
            const list = ticketBookings.filter((b) => !q || `${b.title} ${b.ticketCode} ${b.bookingCode} ${b.venueOrHost}`.toLowerCase().includes(q));
            if (!list.length) {
                gridEl.innerHTML = '<div class="ew-panel" style="grid-column:1/-1;text-align:center;padding:28px;color:#6b4440;">No event passes booked yet. Browse <strong>Explore Events</strong> to book your first pass!</div>';
                return;
            }
            gridEl.innerHTML = list.map((b) => {
                const cancelled = b.status === 'CANCELLED_REFUNDED';
                return `
                    <article class="ew-panel" style="display:grid;gap:10px;padding:16px;">
                        <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;">
                            <div>
                                <div style="font-size:0.75rem;font-weight:700;color:#b91c1c;letter-spacing:0.06em;">${esc(b.ticketCode || b.bookingCode)}</div>
                                <h3 style="margin:3px 0 0;color:#8b1a1a;">${esc(b.title)}</h3>
                            </div>
                            <span class="ew-badge ${cancelled ? 'rejected' : 'shortlisted'}">${esc(b.status)}</span>
                        </div>
                        <div style="font-size:0.84rem;color:#6b4440;line-height:1.5;">
                            <div><strong>Venue:</strong> ${esc(b.venueOrHost || 'TBA')}</div>
                            <div><strong>When:</strong> ${esc(b.scheduledSlot || 'TBA')}</div>
                            <div><strong>Amount:</strong> ${Number(b.amount || 0) > 0 ? `₹${Number(b.amount).toLocaleString('en-IN')}` : 'Free Pass'} &bull; <strong>Tier:</strong> ${esc(b.priorityLabel || b.priorityLevel || 'Standard')}</div>
                            ${b.notes ? `<div>${esc(b.notes)}</div>` : ''}
                        </div>
                        <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:4px;">
                            <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-pep-print="${b.id}">View / Print Pass</button>
                            ${!cancelled ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-pep-cancel="${b.id}">Cancel Pass</button>` : ''}
                        </div>
                    </article>
                `;
            }).join('');
            return;
        }

        const today = new Date().toISOString().slice(0, 10);
        const list = state.events.filter((e) => {
            if (state.activeTab === 'upcoming' && e.date && e.date < today) return false;
            if (!q) return true;
            return `${e.title} ${e.venue} ${e.city} ${e.organizer} ${e.eventType}`.toLowerCase().includes(q);
        });

        if (!list.length) {
            gridEl.innerHTML = '<div class="ew-panel" style="grid-column:1/-1;text-align:center;padding:28px;color:#6b4440;">No events with published passes found right now.</div>';
            return;
        }

        gridEl.innerHTML = list.map((e) => {
            const cover = (Array.isArray(e.photos) && e.photos[0]) || e.imageUrl || '';
            const thumbStyle = cover
                ? `background:linear-gradient(180deg,rgba(94,11,11,0.18),rgba(45,24,22,0.72)),url('${esc(cover)}') center/cover no-repeat;`
                : `background:linear-gradient(135deg,#5e0b0b,#b91c1c);`;
            const rem = Number(e.passesRemaining ?? 0);
            const soldOut = rem <= 0;
            const priorityOnly = Boolean(e.priorityOnlyWindow);
            const priceVal = Number(e.price || 0);
            const badgeText = soldOut
                ? 'Sold Out'
                : priorityOnly
                    ? `Priority Window (${rem} left)`
                    : hasPriority
                        ? `${state.eventPriorityLevel === 'VIP_PRIORITY' ? 'VIP Priority' : 'Early Access'}`
                        : `${rem} passes left`;
            let actionBtn = '';
            if (soldOut) {
                actionBtn = '<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" disabled>Sold Out</button>';
            } else if (isLocked) {
                actionBtn = '<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-pep-upgrade="1">Upgrade Plan to Book</button>';
            } else if (priorityOnly && !hasPriority) {
                actionBtn = '<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-pep-upgrade="1">Priority Window — Upgrade</button>';
            } else {
                actionBtn = `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-pep-book="${e.id}">${hasPriority ? 'Priority Book Pass' : 'Book Event Pass'}</button>`;
            }
            return `
                <article class="ew-panel" style="padding:0;overflow:hidden;display:flex;flex-direction:column;">
                    <div style="height:140px;padding:12px;display:flex;justify-content:space-between;align-items:flex-start;color:#fff;${thumbStyle}">
                        <span style="padding:4px 10px;border-radius:999px;font-size:11px;font-weight:700;background:rgba(255,253,249,0.92);color:#8b1a1a;">${esc(e.eventType || 'Live Event')}</span>
                        <span style="padding:4px 10px;border-radius:999px;font-size:11px;font-weight:700;background:${soldOut ? '#fee2e2' : '#fef3c7'};color:${soldOut ? '#991b1b' : '#92400e'};">${esc(badgeText)}</span>
                    </div>
                    <div style="padding:14px 16px;display:flex;flex-direction:column;gap:8px;flex:1;">
                        <h3 style="margin:0;color:#8b1a1a;font-size:1.02rem;">${esc(e.title)}</h3>
                        <div style="font-size:0.84rem;color:#6b4440;line-height:1.45;">
                            <div><strong>${esc(e.date || 'TBA')}</strong> &bull; ${esc(e.time || 'TBA')}</div>
                            <div>${esc(e.venue || e.city || 'Venue TBA')}</div>
                            <div>Host: ${esc(e.organizer || 'Event Organizer')}</div>
                        </div>
                        <div style="margin-top:auto;padding-top:10px;border-top:1px solid rgba(139,26,26,0.12);display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                            <strong style="color:#8b1a1a;font-size:0.96rem;">${priceVal > 0 ? `₹${priceVal.toLocaleString('en-IN')}` : 'Free'}</strong>
                            <div style="display:flex;gap:6px;align-items:center;">
                                ${e.mapLink ? `<a href="${esc(e.mapLink)}" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-outline ew-btn-sm">Map</a>` : ''}
                                ${actionBtn}
                            </div>
                        </div>
                    </div>
                </article>
            `;
        }).join('');
    }

    async function load() {
        if (state.loading) return;
        state.loading = true;
        try {
            const data = await api('/api/users/dashboard/overview');
            state.events = Array.isArray(data.events) ? data.events : [];
            state.bookings = Array.isArray(data.bookings) ? data.bookings : [];
            state.profile = data.profile || {};
            state.eventPassUsed = Number(data.eventPassUsed || 0);
            state.eventPassLimit = Number(data.eventPassLimit || 0);
            state.eventPriorityLevel = String(data.eventPriorityLevel || 'LOCKED').toUpperCase();
            state.eventPriorityLabel = data.eventPriorityLabel || 'Upgrade Required';
            state.loaded = true;
            render();
        } catch (err) {
            const gridEl = $('#pep-events-grid');
            if (gridEl) {
                gridEl.innerHTML = `<div class="ew-panel" style="grid-column:1/-1;color:#991b1b;">Unable to load events &amp; passes: ${esc(err.message)}</div>`;
            }
        } finally {
            state.loading = false;
        }
    }

    function bindEvents() {
        const panel = document.querySelector('[data-view-panel="buy-event-passes"]');
        if (!panel || panel.dataset.pepBound) return;
        panel.dataset.pepBound = '1';

        panel.addEventListener('click', async (e) => {
            const tabBtn = e.target.closest('[data-pep-tab]');
            if (tabBtn) {
                state.activeTab = tabBtn.dataset.pepTab;
                render();
                return;
            }
            if (e.target.closest('[data-pep-upgrade]')) {
                openPlansView();
                return;
            }
            const bookBtn = e.target.closest('[data-pep-book]');
            if (bookBtn) {
                const ev = state.events.find((item) => String(item.id) === String(bookBtn.dataset.pepBook));
                if (ev) openBookingModal(ev, bookBtn);
                return;
            }
            const printBtn = e.target.closest('[data-pep-print]');
            if (printBtn) {
                const b = state.bookings.find((item) => String(item.id) === String(printBtn.dataset.pepPrint));
                if (b) openTicketPrintWindow(b);
                return;
            }
            const cancelBtn = e.target.closest('[data-pep-cancel]');
            if (cancelBtn) {
                if (!window.confirm('Cancel this event pass booking?')) return;
                try {
                    await api(`/api/users/dashboard/bookings/${cancelBtn.dataset.pepCancel}/cancel`, { method: 'POST' });
                    showToast('Event pass cancelled.');
                    await load();
                } catch (err) {
                    showToast(err.message || 'Could not cancel booking.');
                }
            }
        });

        panel.querySelector('#pep-search-input')?.addEventListener('input', render);
        panel.querySelector('#pep-refresh-btn')?.addEventListener('click', load);
    }

    window.EWProEventPasses = { load, render };
    window.addEventListener('ew:subscription-changed', () => { load().catch(() => {}); });

    function init() {
        bindEvents();
        load();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();
