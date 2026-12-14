(function () {
    'use strict';

    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;').replace(/'/g, '&#39;');

    async function api(url, opts) {
        const res = await fetch(url, Object.assign({
            credentials: 'same-origin',
            headers: { 'Content-Type': 'application/json' }
        }, opts || {}));
        const text = await res.text();
        let data = null;
        try { data = text ? JSON.parse(text) : null; } catch (_) { data = text; }
        if (!res.ok) {
            const msg = (data && (data.message || data.error)) || ('Request failed (' + res.status + ')');
            throw new Error(msg);
        }
        return data;
    }

    function showToast(msg, isErr) {
        const banner = document.getElementById('org-banner');
        if (!banner) return;
        banner.textContent = msg;
        banner.className = 'status-banner ' + (isErr ? 'error' : 'success');
        banner.hidden = false;
        setTimeout(() => { banner.hidden = true; }, 4500);
    }

    function ensureContainers() {
        const bookingsSection = document.getElementById('view-prof-bookings');
        if (!bookingsSection || document.getElementById('org-phase6-opp-panel')) return;

        const oppCard = document.createElement('div');
        oppCard.id = 'org-phase6-opp-panel';
        oppCard.className = 'panel-card';
        oppCard.innerHTML = `
            <div class="panel-header">
                <div>
                    <h2>Publish Event Opportunity for Professionals</h2>
                    <span class="brand-subtitle">Open roles to Actors, Singers, Dancers, Musicians, Anchors, Photographers &amp; Crew</span>
                </div>
                <button type="button" id="org-p6-refresh-btn" class="btn-sm btn-secondary">Refresh All</button>
            </div>
            <form id="org-p6-opp-form" class="form-grid" style="margin-bottom:1rem;">
                <div class="field-group"><label for="p6-opp-event">Event *</label><select id="p6-opp-event" required></select></div>
                <div class="field-group"><label for="p6-opp-title">Role / Opportunity Title *</label><input type="text" id="p6-opp-title" placeholder="e.g., Lead Anchor / Live Singer" required></div>
                <div class="field-group"><label for="p6-opp-cat">Category *</label><select id="p6-opp-cat" required>
                    <option>Actor</option><option>Anchor</option><option>Singer</option><option>Musician</option>
                    <option>Dancer</option><option>DJ</option><option>Photographer</option><option>Videographer</option>
                    <option>Makeup Artist</option><option>Influencer</option><option>Director</option>
                </select></div>
                <div class="field-group"><label for="p6-opp-skills">Required Skills</label><input type="text" id="p6-opp-skills" placeholder="Stage hosting, bilingual, live vocals"></div>
                <div class="field-group"><label for="p6-opp-city">City</label><input type="text" id="p6-opp-city" placeholder="Hyderabad"></div>
                <div class="field-group"><label for="p6-opp-bmin">Min Budget (₹)</label><input type="number" id="p6-opp-bmin" min="0" value="15000"></div>
                <div class="field-group"><label for="p6-opp-bmax">Max Budget (₹)</label><input type="number" id="p6-opp-bmax" min="0" value="40000"></div>
                <div class="field-group"><label for="p6-opp-deadline">Application Deadline</label><input type="date" id="p6-opp-deadline"></div>
                <div class="field-group" style="grid-column:1/-1;"><label for="p6-opp-desc">Description</label><input type="text" id="p6-opp-desc" placeholder="Call time, dress code, deliverables..."></div>
                <div style="display:flex;align-items:flex-end;"><button type="submit" class="btn-sm btn-primary">Publish Opportunity</button></div>
            </form>
            <div class="table-wrap">
                <table class="data-table">
                    <thead><tr><th>Code</th><th>Event</th><th>Title</th><th>Category</th><th>Budget</th><th>Apps</th><th>Status</th><th>Action</th></tr></thead>
                    <tbody id="org-p6-opp-tbody"></tbody>
                </table>
            </div>
        `;
        bookingsSection.appendChild(oppCard);

        const appsCard = document.createElement('div');
        appsCard.id = 'org-phase6-apps-panel';
        appsCard.className = 'panel-card';
        appsCard.innerHTML = `
            <div class="panel-header">
                <h2>Professional Applications to Event Opportunities</h2>
                <span class="brand-subtitle">Shortlist, Select (auto-creates confirmed booking &amp; budget item), or Reject</span>
            </div>
            <div class="table-wrap">
                <table class="data-table">
                    <thead><tr><th>Code</th><th>Opportunity</th><th>Professional</th><th>Category</th><th>Proposed Fee</th><th>Status</th><th>Actions</th></tr></thead>
                    <tbody id="org-p6-apps-tbody"></tbody>
                </table>
            </div>
        `;
        bookingsSection.appendChild(appsCard);

        const lifecycleCard = document.createElement('div');
        lifecycleCard.id = 'org-phase6-lifecycle-panel';
        lifecycleCard.className = 'panel-card';
        lifecycleCard.innerHTML = `
            <div class="panel-header">
                <h2>Booking Contracts &amp; Lifecycle Actions</h2>
                <span class="brand-subtitle">Accept counteroffers, issue Event Contracts + Payment Records, or complete/cancel bookings</span>
            </div>
            <div class="table-wrap">
                <table class="data-table">
                    <thead><tr><th>Booking</th><th>Event</th><th>Professional</th><th>Offered / Counter</th><th>Status</th><th>Phase 6 Actions</th></tr></thead>
                    <tbody id="org-p6-bookings-tbody"></tbody>
                </table>
            </div>
        `;
        bookingsSection.appendChild(lifecycleCard);

        const paymentsCard = document.createElement('div');
        paymentsCard.id = 'org-phase6-payments-panel';
        paymentsCard.className = 'panel-card';
        paymentsCard.innerHTML = `
            <div class="panel-header">
                <div>
                    <h2>Event Professionals &amp; Agreements — Contract &amp; Payment Ledger</h2>
                    <span class="brand-subtitle" id="p6-pay-summary">Paid: ₹0 • Pending: ₹0 • Total: ₹0</span>
                </div>
            </div>
            <div id="org-p6-agreements-cards" style="display:grid;gap:12px;margin-bottom:16px;"></div>
            <form id="org-p6-pay-form" class="form-grid" style="margin-bottom:1rem;">
                <div class="field-group"><label for="p6-pay-booking">Booking / Professional *</label><select id="p6-pay-booking" required></select></div>
                <div class="field-group"><label for="p6-pay-title">Fee Title *</label><input type="text" id="p6-pay-title" placeholder="e.g. Appearance Fee / 50% Advance" required></div>
                <div class="field-group"><label for="p6-pay-amount">Amount (₹) *</label><input type="number" id="p6-pay-amount" min="1" step="0.01" required></div>
                <div class="field-group"><label for="p6-pay-status">Payment Type / Status</label>
                    <select id="p6-pay-status">
                        <option value="PENDING">PENDING (Due)</option>
                        <option value="ADVANCE_PAID">ADVANCE PAID (Booking Advance)</option>
                        <option value="PARTIALLY_PAID">PARTIALLY PAID (Installment)</option>
                        <option value="PAID">PAID (Full Payment)</option>
                    </select>
                </div>
                <div class="field-group"><label for="p6-pay-method">Payment Method</label>
                    <select id="p6-pay-method">
                        <option value="UPI">UPI</option>
                        <option value="BANK_TRANSFER">BANK_TRANSFER</option>
                        <option value="RAZORPAY">RAZORPAY</option>
                        <option value="CASH">CASH</option>
                    </select>
                </div>
                <div class="field-group"><label for="p6-pay-date">Payment Date</label><input type="date" id="p6-pay-date" value="${new Date().toISOString().slice(0, 10)}"></div>
                <div class="field-group" style="grid-column:span 2;"><label for="p6-pay-notes">Notes</label><input type="text" id="p6-pay-notes" placeholder="Optional UTR, milestone, or settlement notes..."></div>
                <div style="display:flex;align-items:flex-end;"><button type="submit" class="btn-sm btn-primary">Log / Save Payment</button></div>
            </form>
            <div class="table-wrap">
                <table class="data-table">
                    <thead><tr><th>Ref</th><th>Event &amp; Professional</th><th>Title / Notes</th><th>Amount</th><th>Method &amp; Date</th><th>Status</th><th>Actions</th></tr></thead>
                    <tbody id="org-p6-payments-tbody"></tbody>
                </table>
            </div>
        `;
        bookingsSection.appendChild(paymentsCard);

        document.getElementById('org-p6-refresh-btn').addEventListener('click', loadAll);
        document.getElementById('org-p6-opp-form').addEventListener('submit', handleCreateOpportunity);
        document.getElementById('org-p6-pay-form').addEventListener('submit', handleCreateEventPayment);
        document.getElementById('p6-pay-booking').addEventListener('change', (ev) => {
            const opt = ev.target.selectedOptions[0];
            if (!opt) return;
            const amtEl = document.getElementById('p6-pay-amount');
            const titleEl = document.getElementById('p6-pay-title');
            if (amtEl && opt.dataset.fee) {
                amtEl.value = opt.dataset.fee;
                amtEl.max = opt.dataset.fee;
            }
            if (titleEl && !titleEl.value.trim() && opt.dataset.eventName) {
                titleEl.value = `Event Fee — ${opt.dataset.eventName}`;
            }
        });
        document.getElementById('p6-pay-amount').addEventListener('input', (ev) => {
            const maxVal = Number(ev.target.max || 0);
            if (maxVal > 0 && Number(ev.target.value || 0) > maxVal) {
                ev.target.value = String(maxVal);
                showToast(`Amount cannot exceed remaining balance (₹${maxVal.toLocaleString('en-IN')}).`, true);
            }
        });
    }

    async function loadEventsDropdown() {
        const sel = document.getElementById('p6-opp-event');
        if (!sel) return;
        const events = await api('/api/events');
        if (!Array.isArray(events) || events.length === 0) {
            sel.innerHTML = '<option value="">Create an Event first</option>';
            return;
        }
        sel.innerHTML = events.map(e =>
            `<option value="${e.id}">${esc(e.eventName)} (${esc(e.eventDate)})</option>`
        ).join('');
    }

    async function handleCreateOpportunity(e) {
        e.preventDefault();
        try {
            const payload = {
                eventId: Number(document.getElementById('p6-opp-event').value),
                title: document.getElementById('p6-opp-title').value,
                requiredCategory: document.getElementById('p6-opp-cat').value,
                requiredSkills: document.getElementById('p6-opp-skills').value,
                city: document.getElementById('p6-opp-city').value,
                budgetMin: Number(document.getElementById('p6-opp-bmin').value || 0),
                budgetMax: Number(document.getElementById('p6-opp-bmax').value || 0),
                applicationDeadline: document.getElementById('p6-opp-deadline').value || null,
                description: document.getElementById('p6-opp-desc').value,
                status: 'PUBLISHED'
            };
            await api('/api/organizer/events/opportunities', { method: 'POST', body: JSON.stringify(payload) });
            showToast('Event opportunity published to matching professionals!');
            document.getElementById('p6-opp-title').value = '';
            document.getElementById('p6-opp-desc').value = '';
            await loadAll();
        } catch (err) {
            showToast(err.message, true);
        }
    }

    async function loadOpportunities() {
        const tbody = document.getElementById('org-p6-opp-tbody');
        if (!tbody) return;
        const rows = await api('/api/organizer/events/opportunities');
        if (!rows || rows.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;">No event opportunities published yet.</td></tr>';
            return;
        }
        tbody.innerHTML = rows.map(o => `
            <tr>
                <td><strong>${esc(o.opportunityCode)}</strong></td>
                <td>${esc(o.eventName)}</td>
                <td>${esc(o.title)}</td>
                <td>${esc(o.requiredCategory)}</td>
                <td>₹${esc(o.budgetMin)} - ₹${esc(o.budgetMax)}</td>
                <td>${esc(o.applicationCount)}</td>
                <td><span class="pill pill-${esc(o.status)}">${esc(o.status)}</span></td>
                <td>
                    ${o.status === 'PUBLISHED' ? `<button type="button" class="btn-sm btn-secondary p6-opp-status" data-id="${o.id}" data-status="CLOSED">Close</button>` : ''}
                    ${o.status === 'CLOSED' ? `<button type="button" class="btn-sm btn-primary p6-opp-status" data-id="${o.id}" data-status="PUBLISHED">Reopen</button>` : ''}
                </td>
            </tr>
        `).join('');

        tbody.querySelectorAll('.p6-opp-status').forEach(btn => {
            btn.addEventListener('click', async () => {
                try {
                    await api(`/api/organizer/events/opportunities/${btn.dataset.id}/status`, {
                        method: 'PATCH',
                        body: JSON.stringify({ status: btn.dataset.status })
                    });
                    showToast('Opportunity status updated.');
                    await loadAll();
                } catch (err) { showToast(err.message, true); }
            });
        });
    }

    async function loadApplications() {
        const tbody = document.getElementById('org-p6-apps-tbody');
        if (!tbody) return;
        const rows = await api('/api/organizer/events/applications');
        if (!rows || rows.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;">No professional applications received yet.</td></tr>';
            return;
        }
        tbody.innerHTML = rows.map(a => `
            <tr>
                <td><strong>${esc(a.applicationCode)}</strong></td>
                <td>${esc(a.opportunityTitle)}<br><small>${esc(a.eventName)}</small></td>
                <td>${esc(a.professionalName)}<br><small>${esc(a.professionalCity || '')}</small></td>
                <td>${esc(a.professionalCategory || a.requiredCategory)}</td>
                <td>₹${esc(a.proposedFee)}</td>
                <td><span class="pill pill-${esc(a.status)}">${esc(a.status)}</span></td>
                <td style="display:flex;gap:0.35rem;flex-wrap:wrap;">
                    ${a.status === 'APPLIED' ? `<button type="button" class="btn-sm btn-secondary p6-app-act" data-id="${a.id}" data-status="SHORTLISTED">Shortlist</button>` : ''}
                    ${(a.status === 'APPLIED' || a.status === 'SHORTLISTED') ? `<button type="button" class="btn-sm btn-primary p6-app-act" data-id="${a.id}" data-status="SELECTED" data-fee="${a.proposedFee}">Select &amp; Book</button>` : ''}
                    ${(a.status === 'APPLIED' || a.status === 'SHORTLISTED') ? `<button type="button" class="btn-sm btn-danger p6-app-act" data-id="${a.id}" data-status="REJECTED">Reject</button>` : ''}
                    ${a.professionalId ? `<button type="button" class="btn-sm btn-secondary p6-connect" data-ew-connect-user="${a.professionalId}">🤝 Mutual Connect</button>` : ''}
                </td>
            </tr>
        `).join('');

        tbody.querySelectorAll('.p6-connect').forEach(btn => {
            btn.addEventListener('click', () => {
                window.EWWorkflowChat?.mutualConnect({ targetUserId: Number(btn.dataset.ewConnectUser) }, btn);
            });
        });

        tbody.querySelectorAll('.p6-app-act').forEach(btn => {
            btn.addEventListener('click', async () => {
                try {
                    const body = { status: btn.dataset.status, createSchedule: true };
                    if (btn.dataset.fee) body.agreedFee = Number(btn.dataset.fee);
                    await api(`/api/organizer/events/applications/${btn.dataset.id}/status`, {
                        method: 'PATCH',
                        body: JSON.stringify(body)
                    });
                    showToast(`Application updated to ${btn.dataset.status}.`);
                    await loadAll();
                } catch (err) { showToast(err.message, true); }
            });
        });
    }

    async function loadBookingsLifecycle() {
        const tbody = document.getElementById('org-p6-bookings-tbody');
        if (!tbody) return;
        const rows = await api('/api/organizer/bookings');
        if (!rows || rows.length === 0) {
            tbody.innerHTML = '<tr><td colspan="6" style="text-align:center;">No professional bookings yet.</td></tr>';
            return;
        }
        tbody.innerHTML = rows.map(b => `
            <tr>
                <td><strong>${esc(b.bookingCode)}</strong></td>
                <td>${esc(b.eventName)}<br><small>${esc(b.eventDate)}</small></td>
                <td>${esc(b.professionalName)}<br><small>${esc(b.requiredCategory)}</small></td>
                <td>₹${esc(b.offeredFee)}${b.counterOfferFee ? ` / Counter: ₹${esc(b.counterOfferFee)}` : ''}${b.paymentStatus ? `<br><small class="pill">${esc(b.paymentStatus)}</small>` : ''}</td>
                <td><span class="pill pill-${esc(b.status)}">${esc(b.status)}</span></td>
                <td style="display:flex;gap:0.35rem;flex-wrap:wrap;">
                    ${b.status === 'COUNTEROFFER' ? `<button type="button" class="btn-sm btn-primary p6-bk-act" data-id="${b.id}" data-act="ACCEPT_COUNTEROFFER">Accept Counter</button>` : ''}
                    ${(b.status === 'PENDING' || b.status === 'ACCEPTED') ? `<button type="button" class="btn-sm btn-primary p6-bk-act" data-id="${b.id}" data-act="CONFIRM">Confirm</button>` : ''}
                    ${b.status === 'CONFIRMED' ? `<button type="button" class="btn-sm btn-secondary" disabled style="background:#dcfce7;color:#166534;border-color:#86efac;font-weight:700;cursor:default;">✓ Confirmed</button>` : ''}
                    ${(b.status === 'ACCEPTED' || b.status === 'CONFIRMED') && !b.platformContractStatus && !b.contractStatus ? `<button type="button" class="btn-sm btn-primary p6-bk-contract" data-id="${b.id}">📄 Create Agreement</button>` : ''}
                    ${b.platformContractStatus ? `<span class="pill" style="background:${b.platformContractSigned ? '#dcfce7;color:#166534' : '#fef3c7;color:#92400e'};">${b.platformContractSigned ? '✍ Agreement Signed' : '📄 Agreement Sent'}</span>` : ''}
                    ${(b.contractStatus || b.platformContractStatus) && b.paymentStatus !== 'PAID' ? `<button type="button" class="btn-sm btn-primary p6-bk-pay-link" data-bk-id="${b.id}">Log / Pay Fee →</button>` : ''}
                    ${b.paymentStatus === 'PAID' ? `<span class="pill" style="background:#dcfce7;color:#166534;border-color:#86efac;">✓ Paid${b.paymentMode && b.paymentMode !== 'MANUAL_RECORD' ? ' (' + esc(b.paymentMode) + ')' : ''}</span>` : ''}
                    ${b.status === 'CONFIRMED' ? `<button type="button" class="btn-sm btn-secondary p6-bk-act" data-id="${b.id}" data-act="COMPLETE">Complete</button>` : ''}
                    ${(b.status === 'PENDING' || b.status === 'ACCEPTED' || b.status === 'CONFIRMED' || b.status === 'COUNTEROFFER') ? `<button type="button" class="btn-sm btn-danger p6-bk-act" data-id="${b.id}" data-act="CANCEL">Cancel</button>` : ''}
                    ${b.professionalId ? `<button type="button" class="btn-sm btn-secondary p6-connect" data-ew-connect-user="${b.professionalId}">🤝 Mutual Connect</button>` : ''}
                </td>
            </tr>
        `).join('');

        tbody.querySelectorAll('.p6-connect').forEach(btn => {
            btn.addEventListener('click', () => {
                window.EWWorkflowChat?.mutualConnect({ targetUserId: Number(btn.dataset.ewConnectUser) }, btn);
            });
        });

        tbody.querySelectorAll('.p6-bk-act').forEach(btn => {
            btn.addEventListener('click', async () => {
                try {
                    await api(`/api/organizer/events/bookings/${btn.dataset.id}/lifecycle`, {
                        method: 'PATCH',
                        body: JSON.stringify({ action: btn.dataset.act })
                    });
                    showToast(`Booking action ${btn.dataset.act} completed.`);
                    await loadAll();
                } catch (err) { showToast(err.message, true); }
            });
        });

        tbody.querySelectorAll('.p6-bk-pay-link').forEach(btn => {
            btn.addEventListener('click', () => {
                const panel = document.getElementById('org-phase6-payments-panel');
                const sel = document.getElementById('p6-pay-booking');
                if (sel && btn.dataset.bkId) {
                    sel.value = btn.dataset.bkId;
                    sel.dispatchEvent(new Event('change'));
                }
                if (panel) panel.scrollIntoView({ behavior: 'smooth', block: 'start' });
            });
        });

        tbody.querySelectorAll('.p6-bk-contract').forEach(btn => {
            btn.addEventListener('click', async () => {
                const bk = rows.find(r => String(r.id) === String(btn.dataset.id));
                if (bk && typeof window.EWOpenEventAgreementModal === 'function') {
                    window.EWOpenEventAgreementModal(bk);
                    return;
                }
                try {
                    await api(`/api/organizer/events/bookings/${btn.dataset.id}/contract`, {
                        method: 'POST',
                        body: JSON.stringify({ createPaymentRecord: true })
                    });
                    showToast('Event Professional Contract & Pending Payment record issued!');
                    await loadAll();
                } catch (err) { showToast(err.message, true); }
            });
        });
    }

    async function handleCreateEventPayment(e) {
        e.preventDefault();
        const bookingId = document.getElementById('p6-pay-booking')?.value;
        const title = document.getElementById('p6-pay-title')?.value?.trim();
        const amountInr = Number(document.getElementById('p6-pay-amount')?.value || 0);
        const paymentStatus = document.getElementById('p6-pay-status')?.value || 'PENDING';
        const paymentMethod = document.getElementById('p6-pay-method')?.value || 'UPI';
        const paymentDate = document.getElementById('p6-pay-date')?.value || '';
        const notes = document.getElementById('p6-pay-notes')?.value?.trim() || '';
        if (!bookingId || !title || amountInr <= 0) {
            showToast('Select a booking/professional and enter a valid title and amount.', true);
            return;
        }
        try {
            await api('/api/organizer/events/payments', {
                method: 'POST',
                body: JSON.stringify({ bookingId: Number(bookingId), title, amountInr, paymentStatus, paymentMethod, paymentDate, notes })
            });
            showToast('Event professional payment logged!');
            document.getElementById('p6-pay-title').value = '';
            document.getElementById('p6-pay-notes').value = '';
            await loadEventPayments();
            await loadBookingsLifecycle();
        } catch (err) {
            showToast(err.message, true);
        }
    }

    async function loadEventPayments() {
        const tbody = document.getElementById('org-p6-payments-tbody');
        const sumEl = document.getElementById('p6-pay-summary');
        const sel = document.getElementById('p6-pay-booking');
        if (!tbody) return;
        try {
            const data = await api('/api/organizer/events/payments');
            const rows = data?.payments || [];
            const s = data?.summary || {};
            const bookings = data?.bookings || [];
            const agreements = data?.agreements || bookings;

            if (sumEl) {
                sumEl.textContent = `Paid: ₹${Number(s.paidInr || 0).toLocaleString('en-IN')} • Pending: ₹${Number(s.pendingInr || 0).toLocaleString('en-IN')} • Total: ₹${Number(s.totalInr || 0).toLocaleString('en-IN')}`;
            }

            const cardsBox = document.getElementById('org-p6-agreements-cards');
            if (cardsBox) {
                cardsBox.innerHTML = agreements.length ? agreements.map(a => `
                    <div style="border:1px solid #e2e8f0;border-radius:12px;padding:12px 14px;background:#fff;">
                        <div style="display:grid;grid-template-columns:1.1fr 1fr 1fr;gap:12px;align-items:start;">
                            <div>
                                <div style="font-weight:700;font-size:0.95rem;">${esc(a.professionalName)}</div>
                                <div style="font-size:0.8rem;color:#64748b;">${esc(a.eventName)} · ${esc(a.bookingCode)} · ${esc(a.requiredCategory || 'Professional')}</div>
                                <div style="margin-top:4px;"><span class="pill pill-${esc(a.status)}">${esc(a.status)}</span></div>
                            </div>
                            <div style="background:#f8fafc;padding:8px 10px;border-radius:8px;border:1px solid #e2e8f0;font-size:0.8rem;">
                                <div style="font-weight:700;margin-bottom:4px;">Agreement &amp; Contract</div>
                                <div>${a.contractStatus ? `${esc(a.contractNumber || 'Contract')} <span class="pill pill-${esc(a.contractStatus)}">${esc(a.contractStatus)}</span>` : '<span style="color:#b45309;">Contract not issued yet</span>'}</div>
                                ${a.contractSigned
                                    ? `<div style="color:#0d7f44;font-weight:700;margin-top:4px;">✍ Signed by ${esc(a.professionalName)}${a.signedAt ? ` (${esc(String(a.signedAt).replace('T', ' ').slice(0, 16))})` : ''}</div>`
                                    : `<div style="color:#b45309;font-weight:600;margin-top:4px;">🔒 Awaiting professional signature before payment</div>`}
                            </div>
                            <div style="background:#fff;padding:8px 10px;border-radius:8px;border:1px solid #e2e8f0;font-size:0.8rem;">
                                <div style="font-weight:700;margin-bottom:4px;">Compensation Ledger</div>
                                <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:6px;text-align:center;">
                                    <div style="background:#f8fafc;padding:4px;border-radius:6px;"><div style="font-size:0.65rem;color:#64748b;">CONTRACT</div><strong>₹${Number(a.contractedInr || 0).toLocaleString('en-IN')}</strong></div>
                                    <div style="background:#ecfdf5;padding:4px;border-radius:6px;"><div style="font-size:0.65rem;color:#065f46;">PAID</div><strong style="color:#0d7f44;">₹${Number(a.paidInr || 0).toLocaleString('en-IN')}</strong></div>
                                    <div style="background:#fef3c7;padding:4px;border-radius:6px;"><div style="font-size:0.65rem;color:#92400e;">PENDING</div><strong style="color:#b45309;">₹${Number(a.pendingInr || 0).toLocaleString('en-IN')}</strong></div>
                                </div>
                                <div style="margin-top:8px;display:flex;gap:6px;flex-wrap:wrap;">
                                    ${a.contractSigned
                                        ? (Number(a.contractedInr || 0) > 0 && Number(a.pendingInr || 0) <= 0 && Number(a.paidInr || 0) > 0
                                            ? `<span class="pill" style="background:#dcfce7;color:#166534;font-weight:700;">✓ Contract Fully Paid</span>`
                                            : `<button type="button" class="btn-sm btn-primary p6-ag-pay" data-bk="${a.bookingId}">${Number(a.paidInr || 0) > 0 && Number(a.pendingInr || 0) > 0 ? `💳 Pay Remaining (₹${Number(a.pendingInr).toLocaleString('en-IN')})` : '💳 Log / Pay Fee'}</button>`)
                                        : (!a.contractStatus
                                            ? `<button type="button" class="btn-sm btn-secondary p6-ag-issue" data-bk="${a.bookingId}">📄 Issue Contract First</button>`
                                            : `<span class="pill" style="background:#fef3c7;color:#92400e;">🔒 Sign Contract First</span>`)}
                                </div>
                            </div>
                        </div>
                    </div>
                `).join('') : '<div style="color:#64748b;font-size:0.88rem;">No confirmed professional agreements yet.</div>';

                cardsBox.querySelectorAll('.p6-ag-pay').forEach(btn => {
                    btn.addEventListener('click', () => {
                        if (sel) {
                            sel.value = btn.dataset.bk;
                            sel.dispatchEvent(new Event('change'));
                        }
                        document.getElementById('p6-pay-title')?.focus();
                    });
                });
                cardsBox.querySelectorAll('.p6-ag-issue').forEach(btn => {
                    btn.addEventListener('click', async () => {
                        try {
                            await api(`/api/organizer/events/bookings/${btn.dataset.bk}/contract`, {
                                method: 'POST',
                                body: JSON.stringify({ createPaymentRecord: true })
                            });
                            showToast('Contract issued! Payment unlocks once the professional signs it.');
                            await loadAll();
                        } catch (err) { showToast(err.message, true); }
                    });
                });
            }

            if (sel) {
                const prevVal = sel.value;
                sel.innerHTML = bookings.length
                    ? `<option value="">-- Select Signed-Contract Booking / Professional --</option>` + bookings.map(b => {
                        const isFullySettled = Number(b.contractedInr || 0) > 0 && Number(b.pendingInr || 0) <= 0 && Number(b.paidInr || 0) > 0;
                        const tag = !b.contractSigned ? ' [🔒 Sign Contract First]' : (isFullySettled ? ' [✓ Fully Paid]' : '');
                        return `<option value="${b.bookingId}" ${(!b.contractSigned || isFullySettled) ? 'disabled' : ''} data-fee="${esc(b.pendingInr > 0 ? b.pendingInr : (b.agreedFee || 0))}" data-event-name="${esc(b.eventName)}">${esc(b.professionalName)} — ${esc(b.eventName)} (${esc(b.bookingCode)} · ₹${Number(b.agreedFee || 0).toLocaleString('en-IN')})${tag}</option>`;
                    }).join('')
                    : '<option value="">No confirmed professional bookings yet</option>';
                if (prevVal) sel.value = prevVal;
            }

            if (!rows.length) {
                tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;color:#64748b;">No professional fee payments logged yet.</td></tr>';
                return;
            }
            tbody.innerHTML = rows.map(p => {
                const st = String(p.paymentStatus || 'PENDING').toUpperCase();
                const isPaid = st === 'PAID';
                const paidAmt = Number(p.paidAmount || 0);
                const advAmt = Number(p.advanceAmount || 0);
                const pendingAmt = Number(p.pendingAmount ?? p.totalAmount ?? 0);
                const stLabel = st === 'ADVANCE_PAID' ? 'ADVANCE PAYMENT' : st.replace(/_/g, ' ');
                return `
                <tr>
                    <td><strong>${esc(p.transactionReference || ('EVT-' + p.id))}</strong></td>
                    <td>${esc(p.eventName || 'Event')}<br><small>${esc(p.professionalName || 'Professional')}</small></td>
                    <td>${esc(p.title || 'Event Fee')}</td>
                    <td><strong>₹${Number(p.totalAmount || 0).toLocaleString('en-IN')}</strong>${advAmt > 0 ? `<br><small style="color:#1d4ed8;font-weight:700;">Advance Paid: ₹${advAmt.toLocaleString('en-IN')}</small>` : ''}<br><small style="color:#0d7f44;">Paid: ₹${paidAmt.toLocaleString('en-IN')}</small>${pendingAmt > 0 ? `<br><small style="color:#b45309;font-weight:700;">Remaining: ₹${pendingAmt.toLocaleString('en-IN')}</small>` : ''}</td>
                    <td>${esc(p.paymentMethod || 'UPI')}<br><small>${esc(p.paymentDate || '')}</small></td>
                    <td><span class="pill pill-${esc(st)}">${esc(stLabel)}</span></td>
                    <td style="display:flex;gap:0.35rem;flex-wrap:wrap;">
                        ${!isPaid && p.contractSigned ? `<button type="button" class="btn-sm btn-primary p6-pay-mark" data-id="${p.id}">${paidAmt > 0 ? 'Mark Remaining Paid' : 'Mark Paid'}</button>` : ''}
                        ${!isPaid && p.contractSigned && window.EWRazorpay && pendingAmt > 0 ? `<button type="button" class="btn-sm btn-secondary p6-pay-rzp" data-id="${p.id}">${paidAmt > 0 ? `Pay Remaining (₹${pendingAmt.toLocaleString('en-IN')})` : `Pay via Razorpay (₹${pendingAmt.toLocaleString('en-IN')})`}</button>` : ''}
                        ${!isPaid && !p.contractSigned ? `<span class="pill" style="background:#fef3c7;color:#92400e;">🔒 Sign Contract First</span>` : ''}
                        <button type="button" class="btn-sm btn-danger p6-pay-del" data-id="${p.id}">Delete</button>
                    </td>
                </tr>`;
            }).join('');

            const openOrgProPayModal = (p) => {
                if (!p) return;
                const total = Math.max(0, Number(p.totalAmount || 0));
                const alreadyPaid = Math.max(0, Number(p.paidAmount || 0));
                const remaining = Math.max(0, Number(p.pendingAmount ?? (total - alreadyPaid)));
                if (remaining <= 0) {
                    showToast('This payment is already settled in full.');
                    return;
                }
                const suggestedAdv = Math.min(remaining, Math.max(1, Math.round(total * 0.3)));
                let modal = document.getElementById('p6-pro-pay-modal');
                if (!modal) {
                    modal = document.createElement('div');
                    modal.id = 'p6-pro-pay-modal';
                    modal.style.cssText = 'position:fixed;inset:0;z-index:9990;background:rgba(15,23,42,0.58);display:flex;align-items:center;justify-content:center;padding:16px;';
                    document.body.appendChild(modal);
                }
                modal.hidden = false;
                modal.style.display = 'flex';
                modal.innerHTML = `
                    <div style="background:#fff;border-radius:16px;width:min(100%,520px);max-height:90vh;overflow-y:auto;padding:22px;box-shadow:0 24px 60px rgba(15,23,42,0.28);color:#0f172a;">
                        <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;margin-bottom:12px;">
                            <div>
                                <h3 style="margin:0;font-size:1.1rem;font-weight:800;">${alreadyPaid > 0 ? `Pay Remaining — ${esc(p.professionalName || 'Professional')}` : `Pay Professional — ${esc(p.professionalName || 'Professional')}`}</h3>
                                <div style="font-size:0.82rem;color:#64748b;">${esc(p.eventName || 'Event')} • ${esc(p.title || 'Event Fee')}</div>
                            </div>
                            <button type="button" id="p6-pm-close" style="border:none;background:#f1f5f9;border-radius:8px;padding:6px 10px;cursor:pointer;font-weight:700;">✕</button>
                        </div>
                        <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:10px 12px;margin-bottom:12px;font-size:0.84rem;display:grid;grid-template-columns:repeat(3,1fr);gap:8px;text-align:center;">
                            <div><span style="color:#64748b;">Total Fee</span><br><strong>₹${total.toLocaleString('en-IN')}</strong></div>
                            <div><span style="color:#065f46;">Paid</span><br><strong style="color:#0d7f44;">₹${alreadyPaid.toLocaleString('en-IN')}</strong></div>
                            <div><span style="color:#92400e;">Remaining</span><br><strong style="color:#b45309;">₹${remaining.toLocaleString('en-IN')}</strong></div>
                        </div>
                        <form id="p6-pm-form" style="display:grid;gap:10px;">
                            <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
                                <label style="display:grid;gap:4px;font-size:0.82rem;font-weight:600;">Payment Type *
                                    <select id="p6-pm-type" style="padding:8px 10px;border:1px solid #cbd5e1;border-radius:8px;" required>
                                        <option value="FULL">${alreadyPaid > 0 ? `Pay Remaining Balance (₹${remaining.toLocaleString('en-IN')})` : 'Full Payment (100%)'}</option>
                                        ${alreadyPaid === 0 ? '<option value="ADVANCE">Advance Payment (Upfront)</option>' : ''}
                                        <option value="PARTIAL">Partial / Milestone Payment</option>
                                    </select>
                                </label>
                                <label style="display:grid;gap:4px;font-size:0.82rem;font-weight:600;">Amount to Pay Now (₹) *
                                    <input type="number" id="p6-pm-amt" min="1" max="${remaining}" step="0.01" required value="${remaining}" readonly style="padding:8px 10px;border:1px solid #cbd5e1;border-radius:8px;background:#f1f5f9;">
                                </label>
                            </div>
                            <div style="background:#faf7f2;border:1px solid #e5ddd3;border-radius:10px;padding:10px 12px;font-size:0.84rem;display:grid;gap:4px;">
                                <div style="display:flex;justify-content:space-between;"><span>Base Fee:</span><strong id="p6-pm-gst-base">₹${remaining.toLocaleString('en-IN')}</strong></div>
                                <div style="display:flex;justify-content:space-between;"><span>GST (18% on Total ₹${total.toLocaleString('en-IN')}):</span><strong id="p6-pm-gst-tax">${alreadyPaid > 0 ? '₹0 (Already Paid)' : `₹${Number((total * 0.18).toFixed(2)).toLocaleString('en-IN')}`}</strong></div>
                                <div style="display:flex;justify-content:space-between;border-top:1px solid #e5ddd3;padding-top:4px;font-size:0.92rem;color:#be123c;"><span>Total Payable (incl. GST):</span><strong id="p6-pm-gst-tot">₹${Number((remaining + (alreadyPaid > 0 ? 0 : total * 0.18)).toFixed(2)).toLocaleString('en-IN')}</strong></div>
                            </div>
                            <div id="p6-pm-nonref-warn" style="background:#fffbeb;border:1px solid #f59e0b;color:#92400e;border-radius:10px;padding:10px 12px;font-size:0.82rem;font-weight:600;line-height:1.45;" hidden>
                                ⚠️ <strong>Non-Refundable Warning:</strong> If this event is cancelled, the advance or partial payment will <strong>not</strong> be returned/refunded.
                            </div>
                            <div id="p6-pm-err" style="color:#b91c1c;font-size:0.82rem;min-height:16px;"></div>
                            <div style="display:flex;justify-content:flex-end;gap:8px;">
                                <button type="button" id="p6-pm-cancel" class="btn-sm btn-secondary">Cancel</button>
                                <button type="submit" id="p6-pm-submit" class="btn-sm btn-primary">Proceed to Pay via Razorpay →</button>
                            </div>
                        </form>
                    </div>`;

                const closeModal = () => { modal.hidden = true; modal.style.display = 'none'; };
                modal.querySelector('#p6-pm-close')?.addEventListener('click', closeModal);
                modal.querySelector('#p6-pm-cancel')?.addEventListener('click', closeModal);

                const typeSel = modal.querySelector('#p6-pm-type');
                const amtInput = modal.querySelector('#p6-pm-amt');
                const warnEl = modal.querySelector('#p6-pm-nonref-warn');
                const errEl = modal.querySelector('#p6-pm-err');
                const toggleWarn = () => {
                    if (!warnEl) return;
                    const t = typeSel?.value || 'FULL';
                    warnEl.hidden = (t !== 'ADVANCE' && t !== 'PARTIAL');
                };
                toggleWarn();
                const updateGst = () => {
                    const base = Math.max(0, Number(amtInput?.value || 0));
                    const gst = alreadyPaid > 0 ? 0 : Number((total * 0.18).toFixed(2));
                    const tot = Number((base + gst).toFixed(2));
                    const bEl = modal.querySelector('#p6-pm-gst-base');
                    const tEl = modal.querySelector('#p6-pm-gst-tax');
                    const totEl = modal.querySelector('#p6-pm-gst-tot');
                    if (bEl) bEl.textContent = `₹${base.toLocaleString('en-IN')}`;
                    if (tEl) tEl.textContent = alreadyPaid > 0 ? '₹0 (Already Paid)' : `₹${gst.toLocaleString('en-IN')}`;
                    if (totEl) totEl.textContent = `₹${tot.toLocaleString('en-IN')}`;
                };
                typeSel?.addEventListener('change', () => {
                    if (!amtInput) return;
                    if (typeSel.value === 'FULL') {
                        amtInput.value = String(remaining);
                        amtInput.readOnly = true;
                        amtInput.style.background = '#f1f5f9';
                    } else {
                        amtInput.readOnly = false;
                        amtInput.style.background = '';
                        amtInput.value = typeSel.value === 'ADVANCE'
                            ? String(suggestedAdv)
                            : String(Math.max(1, Math.round(remaining / 2)));
                    }
                    toggleWarn();
                    updateGst();
                });
                amtInput?.addEventListener('input', () => {
                    const val = Number(amtInput.value || 0);
                    if (val > remaining) {
                        amtInput.value = String(remaining);
                        if (errEl) errEl.textContent = `Amount cannot exceed remaining balance (₹${remaining.toLocaleString('en-IN')}).`;
                    } else if (errEl) {
                        errEl.textContent = '';
                    }
                    toggleWarn();
                    updateGst();
                });
                modal.querySelector('#p6-pm-form')?.addEventListener('submit', (e) => {
                    e.preventDefault();
                    if (errEl) errEl.textContent = '';
                    const payType = typeSel?.value || 'FULL';
                    const payAmt = Number(amtInput?.value || 0);
                    if (!Number.isFinite(payAmt) || payAmt <= 0 || payAmt > remaining) {
                        if (errEl) errEl.textContent = `Enter a valid amount between ₹1 and ₹${remaining.toLocaleString('en-IN')}.`;
                        return;
                    }
                    const gstTax = alreadyPaid > 0 ? 0 : Number((total * 0.18).toFixed(2));
                    const gstTotal = Number((payAmt + gstTax).toFixed(2));
                    const submitBtn = modal.querySelector('#p6-pm-submit');
                    closeModal();
                    window.EWRazorpay.checkout({
                        amount: gstTotal,
                        currency: 'INR',
                        receipt: `evt_pro_${p.id}`,
                        description: `${payType === 'ADVANCE' ? 'Advance' : (payType === 'PARTIAL' ? 'Partial' : 'Full')} Payout${gstTax > 0 ? ' (incl. 18% GST)' : ''}: ${p.title || 'Event Fee'}`,
                        buttonEl: submitBtn,
                        metadata: {
                            moduleType: 'EVENT_PRO_PAYMENT',
                            paymentRecordId: Number(p.id),
                            paymentType: payType,
                            baseAmount: payAmt,
                            gstAmount: gstTax
                        },
                        onVerified: async (verifyRes) => {
                            await api(`/api/organizer/events/payments/${p.id}`, {
                                method: 'PUT',
                                body: JSON.stringify({
                                    incremental: true,
                                    paidAmount: payAmt,
                                    paymentType: payType,
                                    paymentMethod: 'RAZORPAY',
                                    razorpayPaymentId: verifyRes?.paymentId || ''
                                })
                            });
                            showToast('Razorpay payment verified and professional notified!');
                            await loadEventPayments();
                            await loadBookingsLifecycle();
                        },
                        onFailed: (err) => showToast(err?.message || 'Razorpay payment failed.', true)
                    });
                });
            };

            tbody.querySelectorAll('.p6-pay-mark').forEach(btn => {
                btn.addEventListener('click', async () => {
                    try {
                        await api(`/api/organizer/events/payments/${btn.dataset.id}`, {
                            method: 'PUT',
                            body: JSON.stringify({ paymentStatus: 'PAID' })
                        });
                        showToast('Payment marked as PAID and professional notified.');
                        await loadEventPayments();
                        await loadBookingsLifecycle();
                    } catch (err) { showToast(err.message, true); }
                });
            });

            tbody.querySelectorAll('.p6-pay-rzp').forEach(btn => {
                btn.addEventListener('click', () => {
                    const p = rows.find(x => String(x.id) === String(btn.dataset.id));
                    openOrgProPayModal(p);
                });
            });

            tbody.querySelectorAll('.p6-pay-del').forEach(btn => {
                btn.addEventListener('click', async () => {
                    if (!confirm('Delete this payment record?')) return;
                    try {
                        await api(`/api/organizer/events/payments/${btn.dataset.id}`, { method: 'DELETE' });
                        showToast('Payment record deleted.');
                        await loadEventPayments();
                    } catch (err) { showToast(err.message, true); }
                });
            });
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="7" style="color:#b91c1c;">Could not load payments: ${esc(err.message)}</td></tr>`;
        }
    }

    async function loadAll() {
        try {
            ensureContainers();
            await loadEventsDropdown();
            await Promise.all([loadOpportunities(), loadApplications(), loadBookingsLifecycle(), loadEventPayments()]);
        } catch (err) {
            console.warn('Phase 6 organizer bridge error:', err.message);
        }
    }

    document.addEventListener('DOMContentLoaded', () => {
        ensureContainers();
        setTimeout(loadAll, 500);
        document.querySelectorAll('[data-view="prof-bookings"]').forEach(el => {
            el.addEventListener('click', () => setTimeout(loadAll, 150));
        });
        window.addEventListener('ew:events-sync', (ev) => {
            if (ev?.detail?.view === 'prof-bookings') loadAll();
        });
        window.addEventListener('ew:organizer-payment-updated', () => {
            loadBookingsLifecycle();
        });
    });
})();
