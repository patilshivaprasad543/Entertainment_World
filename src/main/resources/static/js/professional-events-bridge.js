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

    function showMsg(msg, isErr) {
        const box = document.getElementById('pro-events-status');
        if (!box) return;
        box.textContent = msg;
        box.style.display = 'block';
        box.style.background = isErr ? '#fee2e2' : '#dcfce7';
        box.style.color = isErr ? '#991b1b' : '#166534';
        setTimeout(() => { box.style.display = 'none'; }, 4500);
    }

    function renderPanelShell() {
        const root = document.getElementById('pro-live-events-panel');
        if (!root || root.dataset.initialized === '1') return;
        root.dataset.initialized = '1';
        root.innerHTML = `
            <div class="panel-header" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:0.75rem;">
                <div>
                    <h2 style="margin:0;">Live Event Opportunities, Invitations &amp; Assignments</h2>
                    <span style="font-size:0.88rem;color:#64748b;">Discover Event Management opportunities, respond to invitations, and view event contracts</span>
                </div>
                <button type="button" id="pro-ev-refresh-btn" class="btn-sm btn-secondary">Refresh Events</button>
            </div>
            <div id="pro-events-status" style="display:none;padding:0.65rem 0.9rem;border-radius:8px;margin:0.75rem 0;font-weight:600;"></div>
            <div id="pro-ev-kpis" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(140px,1fr));gap:0.75rem;margin:0.85rem 0;"></div>

            <div style="margin-top:1rem;">
                <h3 style="margin:0 0 0.5rem;">1. Discover Published Event Opportunities</h3>
                <div style="display:flex;gap:0.5rem;flex-wrap:wrap;margin-bottom:0.75rem;">
                    <input type="text" id="pro-ev-q" placeholder="Search role, event, skills..." style="padding:0.45rem 0.65rem;border:1px solid #cbd5e1;border-radius:6px;min-width:200px;">
                    <input type="text" id="pro-ev-city" placeholder="City" style="padding:0.45rem 0.65rem;border:1px solid #cbd5e1;border-radius:6px;width:130px;">
                    <button type="button" id="pro-ev-search-btn" class="btn-sm btn-primary">Filter</button>
                </div>
                <div id="pro-ev-opps-list" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(270px,1fr));gap:0.75rem;"></div>
            </div>

            <div style="margin-top:1.25rem;">
                <h3 style="margin:0 0 0.5rem;">2. Event Invitations &amp; Booking Requests from Organizers</h3>
                <div id="pro-ev-invites-list"></div>
            </div>

            <div style="margin-top:1.25rem;">
                <h3 style="margin:0 0 0.5rem;">3. My Event Applications</h3>
                <div id="pro-ev-apps-list"></div>
            </div>

            <div style="margin-top:1.25rem;">
                <h3 style="margin:0 0 0.5rem;">4. Confirmed Event Assignments, Schedules &amp; Contracts</h3>
                <div id="pro-ev-assignments-list"></div>
            </div>

            <div style="margin-top:1.25rem;">
                <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:0.5rem;margin-bottom:0.5rem;">
                    <h3 style="margin:0;">5. Event Fees &amp; Payments</h3>
                    <span id="pro-ev-payments-summary" style="font-size:0.85rem;color:#64748b;font-weight:600;">Paid: ₹0 • Pending: ₹0</span>
                </div>
                <div id="pro-ev-payments-list"></div>
            </div>
        `;
        document.getElementById('pro-ev-refresh-btn').addEventListener('click', loadAll);
        document.getElementById('pro-ev-search-btn').addEventListener('click', loadOpportunities);
    }

    async function loadSummary() {
        const box = document.getElementById('pro-ev-kpis');
        if (!box) return;
        const s = await api('/api/professional/events/summary');
        const items = [
            ['Open Event Roles', s.openOpportunities],
            ['My Applications', s.myApplications],
            ['Pending Invites', s.pendingInvitations],
            ['Confirmed Events', s.confirmedAssignments],
            ['Event Contracts', s.eventContracts]
        ];
        box.innerHTML = items.map(([k, v]) => `
            <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:0.75rem;">
                <div style="font-size:0.78rem;color:#64748b;">${esc(k)}</div>
                <div style="font-size:1.3rem;font-weight:700;color:#0f172a;">${esc(v)}</div>
            </div>
        `).join('');
    }

    async function loadOpportunities() {
        const container = document.getElementById('pro-ev-opps-list');
        if (!container) return;
        const q = encodeURIComponent(document.getElementById('pro-ev-q')?.value || '');
        const city = encodeURIComponent(document.getElementById('pro-ev-city')?.value || '');
        const rows = await api(`/api/professional/events/opportunities?q=${q}&city=${city}`);
        if (!rows || rows.length === 0) {
            container.innerHTML = '<p style="color:#64748b;">No matching open event opportunities right now.</p>';
            return;
        }
        container.innerHTML = rows.map(o => {
            const photos = Array.isArray(o.photos) && o.photos.length ? o.photos : (o.imageUrl ? [o.imageUrl] : []);
            return `
            <div style="border:1px solid #e2e8f0;border-radius:10px;padding:0.85rem;background:#fff;">
                ${photos[0] ? `<div style="display:flex;gap:6px;overflow-x:auto;margin-bottom:0.5rem;">${photos.slice(0, 4).map(u => `<img src="${esc(u)}" alt="${esc(o.eventName)}" style="width:76px;height:56px;object-fit:cover;border-radius:8px;border:1px solid #e2e8f0;">`).join('')}</div>` : ''}
                <div style="display:flex;justify-content:space-between;gap:0.5rem;align-items:start;">
                    <strong>${esc(o.title)}</strong>
                    <span class="pill pill-${esc(o.status)}">${esc(o.requiredCategory)}</span>
                </div>
                <div style="font-size:0.85rem;color:#475569;margin:0.35rem 0;">
                    ${esc(o.eventName)} &bull; ${esc(o.city)} &bull; ${esc(o.eventDate)}<br>
                    Organizer: ${esc(o.organizerName)} &bull; Budget: ₹${esc(o.budgetMin)} - ₹${esc(o.budgetMax)}
                </div>
                ${o.description ? `<p style="font-size:0.83rem;color:#64748b;margin:0.35rem 0;">${esc(o.description)}</p>` : ''}
                <div style="margin-top:0.5rem;">
                    ${o.alreadyApplied
                        ? `<span style="font-size:0.82rem;font-weight:600;color:#0369a1;">Applied (${esc(o.myApplicationStatus)})</span>`
                        : `<button type="button" class="btn-sm btn-primary pro-ev-apply-btn" data-id="${o.id}" data-fee="${o.budgetMin}">Apply Now</button>`}
                </div>
            </div>`; }).join('');

        container.querySelectorAll('.pro-ev-apply-btn').forEach(btn => {
            btn.addEventListener('click', async () => {
                try {
                    await api(`/api/professional/events/opportunities/${btn.dataset.id}/apply`, {
                        method: 'POST',
                        body: JSON.stringify({
                            proposedFee: Number(btn.dataset.fee || 0),
                            pitchMessage: 'Interested and available for this event engagement.'
                        })
                    });
                    showMsg('Application submitted to Event Organizer!');
                    await loadAll();
                } catch (err) { showMsg(err.message, true); }
            });
        });
    }

    async function loadInvitations() {
        const container = document.getElementById('pro-ev-invites-list');
        if (!container) return;
        const rows = await api('/api/professional/events/invitations');
        if (!rows || rows.length === 0) {
            container.innerHTML = '<p style="color:#64748b;">No direct event invitations yet.</p>';
            return;
        }
        container.innerHTML = `<div class="table-wrap"><table class="data-table">
            <thead><tr><th>Code</th><th>Event</th><th>Organizer</th><th>Date &amp; City</th><th>Fee</th><th>Status</th><th>Actions</th></tr></thead>
            <tbody>${rows.map(b => `<tr>
                <td><strong>${esc(b.bookingCode)}</strong></td>
                <td>${esc(b.eventName)}<br><small>${esc(b.requiredCategory)}</small></td>
                <td>${esc(b.organizerName)}</td>
                <td>${esc(b.eventDate)} &bull; ${esc(b.eventLocation || '')}</td>
                <td>₹${esc(b.offeredFee)}${b.counterOfferFee ? ` (Counter: ₹${esc(b.counterOfferFee)})` : ''}</td>
                <td><span class="pill pill-${esc(b.status)}">${esc(b.status)}</span></td>
                <td style="display:flex;gap:0.35rem;flex-wrap:wrap;">
                    ${b.status === 'PENDING' ? `
                        <button type="button" class="btn-sm btn-primary pro-inv-act" data-id="${b.id}" data-act="ACCEPT">Accept</button>
                        <button type="button" class="btn-sm btn-secondary pro-inv-counter" data-id="${b.id}" data-fee="${b.offeredFee}">Counter</button>
                        <button type="button" class="btn-sm btn-danger pro-inv-act" data-id="${b.id}" data-act="DECLINE">Decline</button>
                    ` : ''}
                </td>
            </tr>`).join('')}</tbody>
        </table></div>`;

        container.querySelectorAll('.pro-inv-act').forEach(btn => {
            btn.addEventListener('click', async () => {
                try {
                    await api(`/api/professional/events/invitations/${btn.dataset.id}/respond`, {
                        method: 'POST',
                        body: JSON.stringify({ action: btn.dataset.act })
                    });
                    showMsg(`Invitation ${btn.dataset.act.toLowerCase()}ed.`);
                    await loadAll();
                } catch (err) { showMsg(err.message, true); }
            });
        });

        container.querySelectorAll('.pro-inv-counter').forEach(btn => {
            btn.addEventListener('click', async () => {
                const raw = window.prompt('Enter your counteroffer fee (₹):', btn.dataset.fee || '20000');
                if (!raw) return;
                try {
                    await api(`/api/professional/events/invitations/${btn.dataset.id}/respond`, {
                        method: 'POST',
                        body: JSON.stringify({ action: 'COUNTEROFFER', counterOfferFee: Number(raw) })
                    });
                    showMsg('Counteroffer sent to Event Organizer.');
                    await loadAll();
                } catch (err) { showMsg(err.message, true); }
            });
        });
    }

    async function loadApplications() {
        const container = document.getElementById('pro-ev-apps-list');
        if (!container) return;
        const rows = await api('/api/professional/events/applications');
        if (!rows || rows.length === 0) {
            container.innerHTML = '<p style="color:#64748b;">You have not applied to any event opportunities yet.</p>';
            return;
        }
        container.innerHTML = `<div class="table-wrap"><table class="data-table">
            <thead><tr><th>Code</th><th>Opportunity</th><th>Event</th><th>Proposed Fee</th><th>Status</th><th>Action</th></tr></thead>
            <tbody>${rows.map(a => `<tr>
                <td><strong>${esc(a.applicationCode)}</strong></td>
                <td>${esc(a.opportunityTitle)}</td>
                <td>${esc(a.eventName)} (${esc(a.eventDate)})</td>
                <td>₹${esc(a.proposedFee)}</td>
                <td><span class="pill pill-${esc(a.status)}">${esc(a.status)}</span></td>
                <td>${(a.status === 'APPLIED' || a.status === 'SHORTLISTED')
                    ? `<button type="button" class="btn-sm btn-danger pro-app-withdraw" data-id="${a.id}">Withdraw</button>` : ''}</td>
            </tr>`).join('')}</tbody>
        </table></div>`;

        container.querySelectorAll('.pro-app-withdraw').forEach(btn => {
            btn.addEventListener('click', async () => {
                try {
                    await api(`/api/professional/events/applications/${btn.dataset.id}/withdraw`, { method: 'POST' });
                    showMsg('Application withdrawn.');
                    await loadAll();
                } catch (err) { showMsg(err.message, true); }
            });
        });
    }

    function syncEventContractsToUnifiedStore(contracts) {
        window.__ewContractsStore = window.__ewContractsStore || { MOVIE: [], EVENT: [], BRAND: [] };
        window.__ewContractsStore.EVENT = (Array.isArray(contracts) ? contracts : []).map((c) => {
            const status = String(c.contractStatus || 'SENT').toUpperCase();
            const isSigned = ['SIGNED', 'ACTIVE', 'COMPLETED', 'ACCEPTED'].includes(status);
            let savedSig = null;
            try { savedSig = JSON.parse(localStorage.getItem(`ew_ev_sig_${c.id}`) || 'null'); } catch (_) { savedSig = null; }
            const dates = [c.startDate, c.endDate].filter(Boolean).join(' → ') || 'As scheduled';
            return {
                source: 'EVENT',
                sourceLabel: '🎭 Event',
                kind: 'EVENT',
                id: c.id,
                title: c.contractNumber || `Event Contract #${c.id}`,
                subtitle: `${c.firstPartyName || 'Event Organizer'} — ${c.serviceDetails || 'Event Attendance Agreement'}`,
                companyName: c.firstPartyName || 'Event Organizer',
                projectTitle: c.serviceDetails || 'Event Attendance Agreement',
                roleName: 'Event Professional',
                paymentTerms: c.contractType || 'Event Performance / Attendance',
                shootingDates: dates,
                actorSignedAt: c.acceptedAt || savedSig?.signedAt || '',
                amount: c.agreedAmount,
                meta: `${c.contractType || 'Event Agreement'} • Event Dates: ${dates}`,
                conditions: c.termsAndConditions || '',
                signedBy: savedSig?.signatureName || (isSigned ? (c.secondPartyName || 'Accepted') : ''),
                signedData: savedSig?.signatureDataUrl || '',
                documentPath: '',
                status,
                isSigned
            };
        });
        window.__ewRenderUnifiedContracts?.();
    }

    async function loadAssignmentsAndContracts() {
        const container = document.getElementById('pro-ev-assignments-list');
        const [assignData, contracts] = await Promise.all([
            container ? api('/api/professional/events/assignments').catch(() => null) : Promise.resolve(null),
            api('/api/professional/events/contracts').catch((err) => {
                console.warn('Could not load event contracts:', err?.message || err);
                return [];
            })
        ]);
        syncEventContractsToUnifiedStore(contracts);

        if (!container) return;
        const bookings = (assignData && assignData.bookings) || [];
        const schedules = (assignData && assignData.schedules) || [];

        let html = '';
        if (bookings.length === 0 && schedules.length === 0 && (!contracts || contracts.length === 0)) {
            container.innerHTML = '<p style="color:#64748b;">No confirmed event assignments or contracts yet.</p>';
            return;
        }
        if (bookings.length > 0) {
            html += `<p style="font-weight:600;margin:0.35rem 0;">Confirmed Bookings (${bookings.length})</p><ul>` +
                bookings.map(b => `<li><strong>${esc(b.bookingCode)}</strong>: ${esc(b.eventName)} (${esc(b.eventDate)}) &mdash; ₹${esc(b.offeredFee)} [${esc(b.status)}]</li>`).join('') +
                '</ul>';
        }
        if (schedules.length > 0) {
            html += `<p style="font-weight:600;margin:0.5rem 0 0.25rem;">Assigned Call-Time Schedules (${schedules.length})</p><ul>` +
                schedules.map(s => `<li>${esc(s.scheduleDate)} (${esc(s.startTime)}-${esc(s.endTime)}): <strong>${esc(s.title)}</strong> &mdash; ${esc(s.eventName)}</li>`).join('') +
                '</ul>';
        }
        if (contracts && contracts.length > 0) {
            html += `<p style="font-weight:600;margin:0.5rem 0 0.25rem;">Event Contracts (${contracts.length})</p><ul>` +
                contracts.map(c => `<li><strong>${esc(c.contractNumber || c.id)}</strong>: ${esc(c.serviceDetails)} &mdash; ₹${esc(c.agreedAmount)} [${esc(c.contractStatus)}]</li>`).join('') +
                '</ul>';
        }
        container.innerHTML = html;
    }

    async function loadEventPayments() {
        const container = document.getElementById('pro-ev-payments-list');
        const sumEl = document.getElementById('pro-ev-payments-summary');
        if (!container) return;
        const rows = await api('/api/professional/events/payments').catch(() => []);
        const list = Array.isArray(rows) ? rows : [];
        const paidTotal = list.reduce((s, p) => s + Number(p.paidAmount || 0), 0);
        const pendingTotal = list.reduce((s, p) => s + Number(p.pendingAmount || 0), 0);
        if (sumEl) {
            sumEl.textContent = `Paid: ₹${paidTotal.toLocaleString('en-IN')} • Pending: ₹${pendingTotal.toLocaleString('en-IN')}`;
        }
        if (!list.length) {
            container.innerHTML = '<p style="color:#64748b;">No event fee payments logged by organizers yet.</p>';
            return;
        }
        container.innerHTML = list.map((p) => {
            const st = String(p.paymentStatus || 'PENDING').toUpperCase();
            const isPaid = st === 'PAID' || st === 'REIMBURSED';
            const rawDt = String(p.paymentDateTime || p.paymentDate || '').trim();
            let dtLabel = rawDt;
            if (rawDt) {
                const d = /^\d{4}-\d{2}-\d{2}$/.test(rawDt) ? new Date(`${rawDt}T00:00:00`) : new Date(rawDt);
                if (!Number.isNaN(d.getTime())) {
                    const datePart = d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
                    dtLabel = /T\d{2}:\d{2}/.test(rawDt)
                        ? `${datePart}, ${d.toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit', hour12: true })}`
                        : datePart;
                }
            }
            return `
            <div style="border:1px solid #e2e8f0;border-radius:10px;padding:0.75rem;margin-bottom:0.55rem;display:flex;justify-content:space-between;align-items:center;gap:0.75rem;flex-wrap:wrap;background:#fff;">
                <div>
                    <strong>${esc(p.title || 'Event Fee')}</strong>
                    <div style="font-size:0.84rem;color:#475569;margin-top:2px;">${esc(p.organizerName || 'Event Organizer')} • ${esc(p.eventName || 'Event')}${dtLabel ? ` • ${esc(dtLabel)}` : ''}</div>
                    <div style="font-size:0.84rem;color:#334155;margin-top:2px;">Amount: <strong>₹${Number(p.amountInr || p.totalAmount || 0).toLocaleString('en-IN')}</strong> (Paid: ₹${Number(p.paidAmount || 0).toLocaleString('en-IN')}) via ${esc(p.paymentMethod || 'UPI')}${p.notes ? ` · ${esc(p.notes)}` : ''}</div>
                </div>
                <span class="ew-badge ${isPaid ? 'accepted' : 'shortlisted'}">${esc(st)}</span>
            </div>`;
        }).join('');
    }

    async function loadAll() {
        try {
            renderPanelShell();
            await Promise.all([
                loadSummary(),
                loadOpportunities(),
                loadInvitations(),
                loadApplications(),
                loadAssignmentsAndContracts(),
                loadEventPayments()
            ]);
        } catch (err) {
            console.warn('Phase 6 professional events bridge error:', err.message);
        }
    }

    window.__ewReloadEventContracts = loadAssignmentsAndContracts;

    document.addEventListener('DOMContentLoaded', () => {
        renderPanelShell();
        loadAssignmentsAndContracts();
        setTimeout(loadAll, 500);
    });
})();
