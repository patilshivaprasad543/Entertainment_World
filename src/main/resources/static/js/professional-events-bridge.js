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
        box.style.background = isErr ? 'rgba(220, 38, 38, 0.24)' : 'rgba(16, 185, 129, 0.22)';
        box.style.color = isErr ? '#fecaca' : '#a7f3d0';
        box.style.border = `1px solid ${isErr ? 'rgba(252, 165, 165, 0.45)' : 'rgba(110, 231, 183, 0.45)'}`;
        setTimeout(() => { box.style.display = 'none'; }, 4500);
    }

    function renderPanelShell() {
        const root = document.getElementById('pro-live-events-panel');
        if (!root || root.dataset.initialized === '1') return;
        root.dataset.initialized = '1';
        root.innerHTML = `
            <div class="ew-panel" style="padding:18px;">
                <div class="ew-bridge-head">
                    <div>
                        <h2 class="ew-section-title" style="margin:0;">Discover Open Event Opportunities</h2>
                        <span class="ew-bridge-sub">Apply directly to Event Organizer roles (Event Assignments live in Schedule, Applications in My Applications, Agreements in Contracts, and Payouts in My Payments)</span>
                    </div>
                    <button type="button" id="pro-ev-refresh-btn" class="ew-btn ew-btn-outline ew-btn-sm">Refresh Events</button>
                </div>
                <div id="pro-events-status" style="display:none;padding:0.65rem 0.9rem;border-radius:8px;margin:0.75rem 0;font-weight:600;"></div>
                <div id="pro-ev-kpis" class="ew-inv-summary-strip" style="margin:0.85rem 0;"></div>

                <div style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:14px;">
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-goto-view="applications">My Applications &amp; History &rarr;</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-goto-view="my-schedule">My Schedule &amp; Call Times &rarr;</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-goto-view="event-contracts">Event Contracts &rarr;</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-goto-view="my-payments">My Payments &rarr;</button>
                </div>

                <div class="ew-toolbar">
                    <input type="text" id="pro-ev-q" class="ew-input ew-search-input" placeholder="Search role, event, skills...">
                    <input type="text" id="pro-ev-city" class="ew-input" placeholder="City" style="max-width:150px;">
                    <button type="button" id="pro-ev-search-btn" class="ew-btn ew-btn-primary ew-btn-sm">Filter Roles</button>
                </div>
                <div id="pro-ev-opps-list" class="ew-grid-2"></div>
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
            <div class="ew-inv-stat">
                <div class="ew-inv-stat-val">${esc(v)}</div>
                <div class="ew-inv-stat-lbl">${esc(k)}</div>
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
            container.innerHTML = '<div class="ew-panel"><p class="ew-app-meta" style="margin:0;">No matching open event opportunities right now.</p></div>';
            return;
        }
        container.innerHTML = rows.map(o => {
            const photos = Array.isArray(o.photos) && o.photos.length ? o.photos : (o.imageUrl ? [o.imageUrl] : []);
            return `
            <article class="ew-panel ew-opp-card">
                ${photos[0] ? `<div style="display:flex;gap:6px;overflow-x:auto;margin-bottom:8px;">${photos.slice(0, 4).map(u => `<img src="${esc(u)}" alt="${esc(o.eventName)}" style="width:76px;height:56px;object-fit:cover;border-radius:8px;">`).join('')}</div>` : ''}
                <div style="display:flex;justify-content:space-between;gap:8px;align-items:start;">
                    <strong>${esc(o.title)}</strong>
                    <span class="ew-badge pending">${esc(o.requiredCategory)}</span>
                </div>
                <div class="ew-app-meta" style="margin:6px 0;">
                    ${esc(o.eventName)} &bull; ${esc(o.city)} &bull; ${esc(o.eventDate)}<br>
                    Organizer: ${esc(o.organizerName)} &bull; Budget: ₹${esc(o.budgetMin)} - ₹${esc(o.budgetMax)}
                </div>
                ${o.description ? `<p class="ew-app-meta" style="margin:4px 0 8px;">${esc(o.description)}</p>` : ''}
                <div style="margin-top:auto;">
                    ${o.alreadyApplied
                        ? `<span class="ew-badge shortlisted">Applied (${esc(o.myApplicationStatus)})</span>`
                        : `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm pro-ev-apply-btn" data-id="${o.id}" data-fee="${o.budgetMin}">Apply Now</button>`}
                </div>
            </article>`; }).join('');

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
                    window.EWProPlanSync?.refresh?.();
                } catch (err) {
                    showMsg(err.message, true);
                    if (/limit|upgrade|plan/i.test(err?.message || '')) window.EWProPlanSync?.handlePlanError?.(err);
                }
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
                companyLogoPath: c.companyLogoPath || c.firstPartyLogoUrl || '',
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
        const contracts = await api('/api/professional/events/contracts').catch((err) => {
            console.warn('Could not load event contracts:', err?.message || err);
            return [];
        });
        syncEventContractsToUnifiedStore(contracts);
    }

    async function loadAll() {
        try {
            renderPanelShell();
            await Promise.all([
                loadSummary(),
                loadOpportunities(),
                loadAssignmentsAndContracts()
            ]);
        } catch (err) {
            console.warn('Phase 6 professional events bridge error:', err.message);
        }
    }

    window.__ewReloadEventContracts = loadAssignmentsAndContracts;

    function initProEventsBridge() {
        renderPanelShell();
        loadAssignmentsAndContracts();
        setTimeout(loadAll, 500);
    }
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', initProEventsBridge);
    } else {
        initProEventsBridge();
    }
})();
