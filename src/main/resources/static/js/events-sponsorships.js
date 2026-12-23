(() => {
    'use strict';

    const root = document.getElementById('org-sponsorship-root');
    if (!root) return;

    const DEFAULT_TIERS = [
        {
            tierName: 'Title Sponsor',
            rateType: 'INR',
            rateInr: 250000,
            deliverables: 'Event naming rights, main stage branding, continuous Promotional Video loop on main LED wall, speaking slot'
        },
        {
            tierName: 'Gold Sponsor',
            rateType: 'INR',
            rateInr: 125000,
            deliverables: 'Stage wing/banner branding, Promotional Video playback during breaks, exhibition stall, VIP passes'
        },
        {
            tierName: 'Booth Partner',
            rateType: 'INR',
            rateInr: 50000,
            deliverables: '10x10 ft physical kiosk/stall for product sampling, live demos, and lead collection'
        },
        {
            tierName: 'Product Barter',
            rateType: 'Product Barter Value',
            rateInr: 30000,
            deliverables: 'Non-cash sponsorship where the Brand supplies free products/gift hampers in exchange for logo placement and shoutouts'
        }
    ];

    const CATEGORY_OPTIONS = [
        'Music & Live Concert',
        'Tech & Startup Expo',
        'Fashion & Lifestyle Pop-Up',
        'Film & Cultural Festival',
        'Corporate Summit',
        'College & Youth Fest',
        'Exhibition & Trade Show',
        'Award Function',
        'Wedding & Social Gala'
    ];

    const STATUS_META = {
        APPLIED: { label: 'Collaborate Request (Pending Review)', bg: '#fef3c7', color: '#92400e' },
        NEGOTIATING: { label: 'Counter-Offer / Negotiating', bg: '#ffedd5', color: '#9a3412' },
        ACCEPTED: { label: 'Accepted — Awaiting Brand Payment / Dispatch', bg: '#dbeafe', color: '#1e40af' },
        ADVANCE_PAID: { label: 'Advance Paid — Ready for Proof Upload', bg: '#dcfce7', color: '#166534' },
        DISPATCH_CONFIRMED: { label: 'Barter Dispatched — Ready for Proof Upload', bg: '#dcfce7', color: '#166534' },
        PROOF_UPLOADED: { label: 'Proof Uploaded — Awaiting Brand Completion', bg: '#e0f2fe', color: '#0369a1' },
        COMPLETED: { label: 'Completed', bg: '#dcfce7', color: '#166534' },
        DECLINED: { label: 'Declined', bg: '#fee2e2', color: '#991b1b' },
        OPEN_OFFER: { label: 'Open Brand Offer', bg: '#eef2ff', color: '#3730a3' }
    };

    const state = {
        events: [],
        opportunities: [],
        applications: [],
        brandOffers: [],
        loading: false
    };

    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');

    const inr = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');

    async function api(url, opts = {}) {
        const res = await fetch(url, {
            credentials: 'same-origin',
            ...opts
        });
        const text = await res.text();
        let data = null;
        try { data = text ? JSON.parse(text) : null; } catch (_) { data = text; }
        if (!res.ok) throw new Error((data && (data.message || data.error || data.detail)) || ('Request failed (' + res.status + ')'));
        return data;
    }

    function showToast(msg, isErr) {
        const box = document.getElementById('org-spn-toast');
        if (!box) return;
        box.textContent = msg;
        box.style.display = 'block';
        box.style.background = isErr ? '#fee2e2' : '#dcfce7';
        box.style.color = isErr ? '#991b1b' : '#166534';
        clearTimeout(box._t);
        box._t = setTimeout(() => { box.style.display = 'none'; }, 5000);
    }

    function updateBadges(apps) {
        const rows = Array.isArray(apps) ? apps : [];
        const pendingCount = rows.filter(a => ['APPLIED', 'NEGOTIATING'].includes(String(a.status || '').toUpperCase())).length;
        const activeCount = rows.filter(a => !['DECLINED', 'OPEN_OFFER'].includes(String(a.status || '').toUpperCase())).length;
        const badge = document.getElementById('org-spn-badge');
        if (badge) {
            badge.textContent = String(pendingCount);
            badge.hidden = pendingCount <= 0;
        }
        const kpi = document.getElementById('k-brand-collabs');
        if (kpi) kpi.textContent = String(activeCount);
    }

    function mapEventTypeToCategory(evType) {
        const raw = String(evType || '').trim().toLowerCase();
        if (!raw) return CATEGORY_OPTIONS[0];
        if (raw.includes('concert') || raw.includes('music')) return 'Music & Live Concert';
        if (raw.includes('product') || raw.includes('corporate')) return 'Corporate Summit';
        if (raw.includes('exhibition')) return 'Exhibition & Trade Show';
        if (raw.includes('fashion')) return 'Fashion & Lifestyle Pop-Up';
        if (raw.includes('award') || raw.includes('film')) return 'Award Function';
        if (raw.includes('college')) return 'College & Youth Fest';
        if (raw.includes('wedding') || raw.includes('party')) return 'Wedding & Social Gala';
        return CATEGORY_OPTIONS.find(c => c.toLowerCase() === raw) || CATEGORY_OPTIONS[0];
    }

    function prefillFromEvent(ev) {
        if (!ev) return;
        const setVal = (id, val) => {
            const el = document.getElementById(id);
            if (el) el.value = val != null ? String(val) : '';
        };
        const picker = document.getElementById('org-spn-event-picker');
        if (picker && ev.id) picker.value = String(ev.id);

        setVal('spn-title', ev.eventName || ev.eventTitle || '');
        setVal('spn-category', mapEventTypeToCategory(ev.eventType || ev.category));
        setVal('spn-city', ev.city || '');
        setVal('spn-venue', [ev.area, ev.address].filter(Boolean).join(', ') || ev.venueLocality || '');
        setVal('spn-footfall', ev.expectedGuests || ev.expectedFootfall || 500);
        const start = ev.eventDate || ev.startDate || '';
        setVal('spn-start', start);
        setVal('spn-end', ev.endDate || start);

        const descParts = [ev.description, ev.requirements].filter(Boolean);
        setVal('spn-desc', descParts.join(' — '));

        const formCard = document.getElementById('org-spn-publish-card');
        if (formCard) {
            formCard.open = true;
            formCard.scrollIntoView({ behavior: 'smooth', block: 'start' });
        }
        showToast(`Loaded "${ev.eventName || ev.eventTitle}"! Set your 4 sponsorship tiers below and click Publish Sponsorship Opportunity so Brands can Collaborate.`);
    }

    root.innerHTML = `
        <div id="org-spn-toast" style="display:none;padding:10px 14px;border-radius:10px;margin-bottom:14px;font-weight:600;font-size:13px;"></div>

        <div id="org-spn-alerts" style="margin-bottom:14px;"></div>

        <details id="org-spn-publish-card" class="panel-card" style="margin-bottom:18px;" open>
            <summary class="panel-header" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;cursor:pointer;list-style:none;">
                <div>
                    <h2 style="margin:0;">Publish Sponsorship Opportunity (Send to Brand Dashboard)</h2>
                    <span class="brand-subtitle">Load one of your Created Events or enter details below. Once published, it appears under Brand Dashboard &rarr; Sponsor Events with a Collaborate button.</span>
                </div>
                <button type="button" id="org-spn-refresh-btn" class="btn-sm btn-secondary">Refresh All</button>
            </summary>

            <form id="org-spn-form" class="form-grid" style="margin-top:14px;">
                <div class="field-group" style="grid-column:1/-1;background:#eff6ff;border:1px solid #bfdbfe;border-radius:10px;padding:10px 12px;">
                    <label for="org-spn-event-picker" style="color:#1e3a8a;">Auto-Fill from My Created Event (Optional)</label>
                    <select id="org-spn-event-picker">
                        <option value="">— Select one of your Created Events to auto-fill —</option>
                    </select>
                </div>
                <div class="field-group"><label for="spn-title">Event Title *</label><input type="text" id="spn-title" placeholder="e.g., Bengaluru Indie Music &amp; Lifestyle Fest" required></div>
                <div class="field-group"><label for="spn-category">Category *</label>
                    <select id="spn-category" required>
                        ${CATEGORY_OPTIONS.map(c => `<option value="${esc(c)}">${esc(c)}</option>`).join('')}
                    </select>
                </div>
                <div class="field-group"><label for="spn-city">City *</label><input type="text" id="spn-city" placeholder="e.g., Bengaluru" required></div>
                <div class="field-group"><label for="spn-venue">Venue / Locality</label><input type="text" id="spn-venue" placeholder="e.g., Hitex Exhibition Center, Madhapur"></div>
                <div class="field-group"><label for="spn-footfall">Expected Footfall *</label><input type="number" id="spn-footfall" min="50" value="2500" required></div>
                <div class="field-group"><label for="spn-start">Start Date *</label><input type="date" id="spn-start" required></div>
                <div class="field-group"><label for="spn-end">End Date *</label><input type="date" id="spn-end" required></div>
                <div class="field-group" style="grid-column:1/-1;"><label for="spn-desc">Event Overview &amp; Audience Profile</label><textarea id="spn-desc" rows="2" placeholder="Describe stage LED walls, audience demographics, VIP hospitality, and brand integration highlights..."></textarea></div>

                <div style="grid-column:1/-1;margin-top:6px;">
                    <h3 style="margin:0 0 10px;font-size:15px;">Configure Up to 4 Sponsorship Tiers</h3>
                    <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:12px;">
                        ${DEFAULT_TIERS.map((t, idx) => `
                            <div style="border:1px solid #e2e8f0;border-radius:12px;padding:12px;background:#f8fafc;">
                                <label style="display:flex;align-items:center;gap:8px;font-weight:700;margin-bottom:8px;cursor:pointer;">
                                    <input type="checkbox" class="spn-tier-enable" data-idx="${idx}" checked>
                                    <span>${esc(t.tierName)}</span>
                                </label>
                                <div class="field-group" style="margin-bottom:8px;">
                                    <label style="font-size:11.5px;">Rate Type</label>
                                    <select class="spn-tier-ratetype" data-idx="${idx}">
                                        <option value="INR" ${t.rateType === 'INR' ? 'selected' : ''}>INR (₹)</option>
                                        <option value="Product Barter Value" ${t.rateType === 'Product Barter Value' ? 'selected' : ''}>Product Barter Value (₹ eq.)</option>
                                    </select>
                                </div>
                                <div class="field-group" style="margin-bottom:8px;">
                                    <label style="font-size:11.5px;">Rate / Value (₹)</label>
                                    <input type="number" class="spn-tier-rate" data-idx="${idx}" min="0" value="${t.rateInr}">
                                </div>
                                <div class="field-group">
                                    <label style="font-size:11.5px;">Deliverables Checklist</label>
                                    <textarea class="spn-tier-deliv" data-idx="${idx}" rows="3">${esc(t.deliverables)}</textarea>
                                </div>
                            </div>
                        `).join('')}
                    </div>
                </div>
                <div style="grid-column:1/-1;display:flex;justify-content:flex-end;margin-top:8px;">
                    <button type="submit" class="btn-sm btn-primary">Publish Sponsorship Opportunity to Brands</button>
                </div>
            </form>
        </details>

        <div class="panel-card" style="margin-bottom:18px;">
            <div class="panel-header" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
                <div>
                    <h2 style="margin:0;">Brand Sponsorship Applications &amp; Collaborations</h2>
                    <span class="brand-subtitle">When a Brand clicks Collaborate or Negotiate on your event, it appears here live. Accept to unlock Brand 50% advance / barter dispatch, then upload Proof of Execution.</span>
                </div>
                <button type="button" id="org-spn-refresh-apps-btn" class="btn-sm btn-secondary">Sync Now</button>
            </div>
            <div class="table-wrap" style="margin-top:12px;">
                <table class="data-table">
                    <thead>
                        <tr>
                            <th>Ref Code</th>
                            <th>Brand Partner &amp; Assets</th>
                            <th>Event &amp; Dates</th>
                            <th>Tier, Value &amp; Notes</th>
                            <th>Payment / Barter</th>
                            <th>Proof of Execution</th>
                            <th>Rating</th>
                            <th>Actions</th>
                        </tr>
                    </thead>
                    <tbody id="org-spn-apps-tbody"></tbody>
                </table>
            </div>
        </div>

        <div class="panel-card" style="margin-bottom:18px;">
            <div class="panel-header">
                <h2 style="margin:0;">My Published Sponsorship Opportunities</h2>
            </div>
            <div id="org-spn-opps-list" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(290px,1fr));gap:12px;margin-top:12px;"></div>
        </div>

        <div class="panel-card">
            <div class="panel-header">
                <div>
                    <h2 style="margin:0;">Open Brand Sponsorship Offers (Brands Seeking Events)</h2>
                    <span class="brand-subtitle">Brands looking to sponsor upcoming events. Pitch your event to lock the sponsorship directly.</span>
                </div>
            </div>
            <div id="org-spn-brand-offers" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(290px,1fr));gap:12px;margin-top:12px;"></div>
        </div>

        <div id="org-proof-modal" class="ew-modal-backdrop" hidden>
            <div class="ew-modal-card" style="max-width:520px;">
                <div class="panel-header">
                    <h3 style="margin:0;">Upload Proof of Sponsorship</h3>
                    <button type="button" id="org-proof-close" class="btn-sm btn-secondary">Close</button>
                </div>
                <form id="org-proof-form" style="display:flex;flex-direction:column;gap:12px;margin-top:10px;">
                    <input type="hidden" id="org-proof-ref">
                    <div id="org-proof-meta" style="font-size:13px;color:#475569;"></div>
                    <div class="field-group">
                        <label for="org-proof-files">Upload Event Photos / Videos (LED wall, stage logo, booth setup) *</label>
                        <input type="file" id="org-proof-files" accept="image/*,video/*" multiple required>
                    </div>
                    <div class="field-group">
                        <label for="org-proof-notes">Execution Notes</label>
                        <textarea id="org-proof-notes" rows="2" placeholder="e.g., Promotional video played 18 times on main LED wall; 10x10 booth active at Gate 2."></textarea>
                    </div>
                    <div style="display:flex;justify-content:flex-end;gap:8px;">
                        <button type="submit" class="btn-sm btn-primary">Upload Proof &amp; Notify Brand</button>
                    </div>
                </form>
            </div>
        </div>

        <div id="org-pitch-modal" class="ew-modal-backdrop" hidden>
            <div class="ew-modal-card" style="max-width:500px;">
                <div class="panel-header">
                    <h3 style="margin:0;">Pitch Event to Brand Offer</h3>
                    <button type="button" id="org-pitch-close" class="btn-sm btn-secondary">Close</button>
                </div>
                <form id="org-pitch-form" style="display:flex;flex-direction:column;gap:12px;margin-top:10px;">
                    <input type="hidden" id="org-pitch-ref">
                    <div id="org-pitch-meta" style="font-size:13px;color:#475569;"></div>
                    <div class="field-group">
                        <label for="org-pitch-event-select">Pick One of Your Events (Optional)</label>
                        <select id="org-pitch-event-select">
                            <option value="">— Type a custom event title below —</option>
                        </select>
                    </div>
                    <div class="field-group">
                        <label for="org-pitch-title">Event Title to Pitch *</label>
                        <input type="text" id="org-pitch-title" placeholder="e.g., Hyderabad Film &amp; Music Night" required>
                    </div>
                    <div class="field-group">
                        <label for="org-pitch-amount">Agreed Sponsorship Amount / Barter Value (₹) *</label>
                        <input type="number" id="org-pitch-amount" min="0" required>
                    </div>
                    <div style="display:flex;justify-content:flex-end;gap:8px;">
                        <button type="submit" class="btn-sm btn-primary">Submit Event Pitch</button>
                    </div>
                </form>
            </div>
        </div>
    `;

    function renderEventPickers() {
        const events = state.events || [];
        const activeEvents = events.filter(e => !['CANCELLED'].includes(String(e.status || '').toUpperCase()));
        const mainPicker = document.getElementById('org-spn-event-picker');
        if (mainPicker) {
            const cur = mainPicker.value;
            mainPicker.innerHTML = '<option value="">— Select one of your Created Events to auto-fill —</option>' +
                activeEvents.map(ev => `<option value="${ev.id}">${esc(ev.eventName)} (${esc(ev.city)} · ${esc(ev.eventDate)} · ${esc(ev.status)})</option>`).join('');
            if (cur) mainPicker.value = cur;
        }
        const pitchPicker = document.getElementById('org-pitch-event-select');
        if (pitchPicker) {
            const curP = pitchPicker.value;
            pitchPicker.innerHTML = '<option value="">— Type a custom event title below —</option>' +
                activeEvents.map(ev => `<option value="${ev.id}">${esc(ev.eventName)} (${esc(ev.city)} · ${esc(ev.eventDate)})</option>`).join('');
            if (curP) pitchPicker.value = curP;
        }
    }

    async function loadCreatedEvents() {
        try {
            const list = await api('/api/events');
            state.events = Array.isArray(list) ? list : [];
            renderEventPickers();
        } catch (_) {}
    }

    async function loadAlerts() {
        const box = document.getElementById('org-spn-alerts');
        if (!box) return;
        try {
            const list = await api('/api/organizer/sponsorships/notifications');
            const items = Array.isArray(list) ? list : [];
            if (!items.length) {
                box.innerHTML = '';
                return;
            }
            box.innerHTML = `
                <div style="background:#fffbeb;border:1px solid #fde68a;border-radius:12px;padding:10px 14px;display:grid;gap:6px;">
                    <strong style="font-size:13px;color:#92400e;">Recent Brand Sponsorship Activity</strong>
                    ${items.slice(0, 4).map(n => `
                        <div style="font-size:12.5px;color:#78350f;">
                            <strong>${esc(n.title || 'Update')}:</strong> ${esc(n.message || '')}
                        </div>
                    `).join('')}
                </div>
            `;
        } catch (_) {}
    }

    async function loadOpportunities() {
        const box = document.getElementById('org-spn-opps-list');
        if (!box) return;
        try {
            const list = await api('/api/organizer/sponsorships/opportunities');
            state.opportunities = Array.isArray(list) ? list : [];
            if (!state.opportunities.length) {
                box.innerHTML = '<p class="brand-subtitle">No sponsorship opportunities published yet. Select a Created Event above or fill in details to publish to Brand Dashboard.</p>';
                return;
            }
            const appCounts = {};
            (state.applications || []).forEach(a => {
                if (a.opportunityCode) appCounts[a.opportunityCode] = (appCounts[a.opportunityCode] || 0) + 1;
            });
            box.innerHTML = state.opportunities.map(o => {
                const cnt = appCounts[o.opportunityCode] || 0;
                return `
                    <article style="border:1px solid #e2e8f0;border-radius:14px;padding:14px;background:#fff;">
                        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                            <span class="module-tag">${esc(o.opportunityCode)}</span>
                            <div style="display:flex;gap:6px;align-items:center;">
                                ${cnt > 0 ? `<span style="font-size:11px;padding:2px 8px;border-radius:999px;background:#fef3c7;color:#92400e;font-weight:700;">${cnt} Brand Response${cnt > 1 ? 's' : ''}</span>` : ''}
                                <span style="font-size:12px;color:#047857;font-weight:700;">${esc(o.status)}</span>
                            </div>
                        </div>
                        <h3 style="margin:8px 0 4px;font-size:15.5px;">${esc(o.eventTitle)}</h3>
                        <div style="font-size:12.5px;color:#475569;">${esc(o.category)} &bull; ${esc(o.city)}${o.venueLocality ? ' (' + esc(o.venueLocality) + ')' : ''} &bull; Footfall: ${Number(o.expectedFootfall || 0).toLocaleString('en-IN')}</div>
                        <div style="font-size:12px;color:#64748b;margin-top:3px;">${esc(o.startDate || 'TBD')} to ${esc(o.endDate || 'TBD')}</div>
                        <div style="margin-top:8px;display:flex;flex-wrap:wrap;gap:6px;">
                            ${(o.tiers || []).map(t => `<span style="font-size:11.5px;padding:3px 8px;border-radius:999px;background:#fff1f2;color:#be123c;font-weight:600;">${esc(t.tierName)}: ${inr(t.rateInr)}</span>`).join('')}
                        </div>
                    </article>
                `;
            }).join('');
        } catch (err) {
            box.innerHTML = `<p class="brand-subtitle">${esc(err.message)}</p>`;
        }
    }

    async function loadApplications() {
        const tbody = document.getElementById('org-spn-apps-tbody');
        if (!tbody) return;
        try {
            const rows = await api('/api/organizer/sponsorships/applications');
            state.applications = Array.isArray(rows) ? rows : [];
            updateBadges(state.applications);
            if (!state.applications.length) {
                tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;color:#64748b;padding:18px;">No Brand collaboration or sponsorship applications received yet. Once a Brand clicks Collaborate or Negotiate in Brand Dashboard &rarr; Sponsor Events, it appears here automatically.</td></tr>';
                return;
            }
            tbody.innerHTML = state.applications.map(a => {
                const stUpper = String(a.status || '').toUpperCase();
                const stMeta = STATUS_META[stUpper] || { label: stUpper, bg: '#f1f5f9', color: '#334155' };
                const isBarter = a.selectedTier === 'Product Barter';
                const proofs = Array.isArray(a.proofFiles) ? a.proofFiles : [];
                const videos = Array.isArray(a.attachedPromoVideos) ? a.attachedPromoVideos : [];

                let actions = '';
                if (stUpper === 'APPLIED' || stUpper === 'NEGOTIATING') {
                    actions = `
                        <button type="button" class="btn-sm btn-primary org-spn-accept" data-ref="${esc(a.referenceCode)}">✓ Accept</button>
                        <button type="button" class="btn-sm btn-danger org-spn-decline" data-ref="${esc(a.referenceCode)}">✕ Decline</button>
                    `;
                } else if ((!isBarter && (stUpper === 'ADVANCE_PAID' || stUpper === 'PROOF_UPLOADED' || stUpper === 'ACCEPTED'))
                    || (isBarter && (stUpper === 'DISPATCH_CONFIRMED' || stUpper === 'PROOF_UPLOADED'))) {
                    const proofDisabled = !isBarter && stUpper === 'ACCEPTED';
                    actions = proofDisabled
                        ? '<span style="font-size:11.5px;color:#1e40af;font-weight:600;">Waiting for Brand 50% Advance</span>'
                        : `<button type="button" class="btn-sm btn-primary org-spn-proof" data-ref="${esc(a.referenceCode)}" data-brand="${esc(a.brand_company_name)}" data-event="${esc(a.eventTitle)}">Upload Proof</button>`;
                } else if (isBarter && stUpper === 'ACCEPTED') {
                    actions = '<span style="font-size:11.5px;color:#1e40af;font-weight:600;">Waiting for Brand Barter Dispatch</span>';
                } else {
                    actions = `<span style="font-size:12px;color:#64748b;font-weight:600;">${esc(stMeta.label)}</span>`;
                }

                return `
                    <tr>
                        <td>
                            <strong>${esc(a.referenceCode)}</strong>
                            <div style="margin-top:4px;"><span style="display:inline-block;padding:3px 8px;border-radius:999px;font-size:11px;font-weight:700;background:${stMeta.bg};color:${stMeta.color};">${esc(stMeta.label)}</span></div>
                        </td>
                        <td>
                            <div style="display:flex;align-items:center;gap:8px;">
                                ${a.brandLogoUrl ? `<img src="${esc(a.brandLogoUrl)}" alt="${esc(a.brand_company_name)}" style="width:28px;height:28px;border-radius:6px;object-fit:cover;border:1px solid #e2e8f0;">` : ''}
                                <div>
                                    <strong>${esc(a.brand_company_name)}</strong>
                                    <div style="font-size:11.5px;color:#64748b;">${esc(a.brand_email)}</div>
                                </div>
                            </div>
                            ${videos.length ? `<div style="margin-top:4px;display:flex;flex-direction:column;gap:2px;">${videos.map(v => `<a href="${esc(v.videoUrl || '#')}" target="_blank" rel="noopener" style="font-size:11px;color:#be123c;text-decoration:underline;">🎬 ${esc(v.title || 'Promo Video')}</a>`).join('')}</div>` : ''}
                        </td>
                        <td>
                            <div><strong>${esc(a.eventTitle)}</strong></div>
                            <div style="font-size:11.5px;color:#64748b;">${esc(a.eventCity || '')} ${a.eventStartDate ? '· ' + esc(a.eventStartDate) : ''}${a.eventEndDate ? ' → ' + esc(a.eventEndDate) : ''}</div>
                        </td>
                        <td>
                            <strong>${esc(a.selectedTier)}</strong> (${inr(a.tierRateInr)})
                            ${a.tierDeliverables ? `<div style="font-size:11.5px;color:#475569;max-width:220px;">${esc(a.tierDeliverables)}</div>` : ''}
                            ${a.customDeliverableNotes ? `<div style="margin-top:4px;font-size:11.5px;color:#9a3412;background:#fff7ed;padding:4px 7px;border-radius:6px;"><strong>Brand Note:</strong> ${esc(a.customDeliverableNotes)}</div>` : ''}
                        </td>
                        <td>
                            <div><strong>${esc(a.paymentStatus)}</strong></div>
                            ${isBarter
                                ? (a.barterTrackingNumber || a.barterDispatchNote ? `<div style="font-size:11px;color:#475569;">${a.barterTrackingNumber ? 'Tracking: ' + esc(a.barterTrackingNumber) : ''} ${a.barterDispatchNote ? '· ' + esc(a.barterDispatchNote) : ''}</div>` : '')
                                : `<div style="font-size:11px;color:#475569;">Adv: ${inr(a.advancePaidInr)} / Bal: ${inr(a.balancePaidInr)}</div>`}
                        </td>
                        <td>
                            ${proofs.length
                                ? proofs.map(p => `<a href="${esc(p.fileUrl)}" target="_blank" rel="noopener" style="display:block;font-size:11.5px;color:#be123c;text-decoration:underline;">${esc(p.fileName || 'View Proof')}</a>`).join('')
                                : '<span style="font-size:12px;color:#94a3b8;">Pending</span>'}
                        </td>
                        <td>${a.rating ? `${a.rating} ★${a.feedback ? `<div style="font-size:11px;color:#475569;">${esc(a.feedback)}</div>` : ''}` : '—'}</td>
                        <td><div style="display:flex;gap:6px;flex-wrap:wrap;">${actions}</div></td>
                    </tr>
                `;
            }).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="8" style="color:#b91c1c;">${esc(err.message)}</td></tr>`;
        }
    }

    async function loadBrandOffers() {
        const box = document.getElementById('org-spn-brand-offers');
        if (!box) return;
        try {
            const list = await api('/api/organizer/sponsorships/brand-offers');
            state.brandOffers = Array.isArray(list) ? list : [];
            if (!state.brandOffers.length) {
                box.innerHTML = '<p class="brand-subtitle">No open Brand sponsorship offers posted right now.</p>';
                return;
            }
            box.innerHTML = state.brandOffers.map(o => `
                <article style="border:1px solid #e2e8f0;border-radius:14px;padding:14px;background:#fff;display:flex;flex-direction:column;gap:8px;">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                        <span class="module-tag">${esc(o.referenceCode)}</span>
                        <span style="font-size:12px;font-weight:700;color:#be123c;">${esc(o.selectedTier)} · ${inr(o.totalAmountInr || o.tierRateInr)}</span>
                    </div>
                    <h3 style="margin:2px 0 0;font-size:15.5px;">${esc(o.brand_company_name)}</h3>
                    <div style="font-size:12.5px;color:#475569;">Seeking: <strong>${esc(o.eventCategory || o.eventTitle)}</strong> in <strong>${esc(o.eventCity)}</strong></div>
                    ${o.tierDeliverables ? `<div style="font-size:12px;color:#64748b;">${esc(o.tierDeliverables)}</div>` : ''}
                    <div style="margin-top:auto;padding-top:6px;">
                        <button type="button" class="btn-sm btn-primary org-pitch-offer-btn" data-ref="${esc(o.referenceCode)}" data-amt="${Number(o.totalAmountInr || o.tierRateInr || 0)}" data-brand="${esc(o.brand_company_name)}">Pitch My Event</button>
                    </div>
                </article>
            `).join('');
        } catch (err) {
            box.innerHTML = `<p class="brand-subtitle">${esc(err.message)}</p>`;
        }
    }

    async function reload({ silent = false } = {}) {
        if (state.loading) return;
        state.loading = true;
        try {
            await loadApplications();
            await Promise.all([
                loadOpportunities(),
                loadBrandOffers(),
                loadAlerts(),
                silent ? Promise.resolve() : loadCreatedEvents()
            ]);
            if (silent && !state.events.length) await loadCreatedEvents();
        } finally {
            state.loading = false;
        }
    }

    document.getElementById('org-spn-event-picker')?.addEventListener('change', (e) => {
        const id = Number(e.target.value || 0);
        if (!id) return;
        const ev = state.events.find(x => Number(x.id) === id);
        if (ev) prefillFromEvent(ev);
    });

    document.getElementById('org-pitch-event-select')?.addEventListener('change', (e) => {
        const id = Number(e.target.value || 0);
        const ev = state.events.find(x => Number(x.id) === id);
        if (ev) {
            document.getElementById('org-pitch-title').value = ev.eventName || '';
        }
    });

    document.getElementById('org-spn-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const tiers = DEFAULT_TIERS.map((t, idx) => {
            const enabled = document.querySelector(`.spn-tier-enable[data-idx="${idx}"]`)?.checked;
            const rateType = document.querySelector(`.spn-tier-ratetype[data-idx="${idx}"]`)?.value || t.rateType;
            const rateInr = Number(document.querySelector(`.spn-tier-rate[data-idx="${idx}"]`)?.value || 0);
            const deliverables = document.querySelector(`.spn-tier-deliv[data-idx="${idx}"]`)?.value || t.deliverables;
            return { tierName: t.tierName, enabled, rateType, rateInr, deliverables };
        });
        try {
            const created = await api('/api/organizer/sponsorships/opportunities', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    eventTitle: document.getElementById('spn-title').value.trim(),
                    category: document.getElementById('spn-category').value,
                    city: document.getElementById('spn-city').value.trim(),
                    venueLocality: document.getElementById('spn-venue')?.value.trim() || '',
                    expectedFootfall: Number(document.getElementById('spn-footfall').value || 1000),
                    startDate: document.getElementById('spn-start').value,
                    endDate: document.getElementById('spn-end').value,
                    description: document.getElementById('spn-desc').value.trim(),
                    tiers
                })
            });
            showToast(`Published Sponsorship Opportunity ${created.opportunityCode}! It is now live in Brand Dashboard → Sponsor Events.`);
            document.getElementById('org-spn-form').reset();
            await reload();
        } catch (err) {
            showToast(err.message, true);
        }
    });

    root.addEventListener('click', async (e) => {
        const acceptBtn = e.target.closest('.org-spn-accept');
        if (acceptBtn) {
            try {
                await api(`/api/organizer/sponsorships/applications/${encodeURIComponent(acceptBtn.dataset.ref)}/accept`, { method: 'POST' });
                showToast(`Accepted ${acceptBtn.dataset.ref}! Brand notified in Sponsor Events to pay 50% advance / dispatch products.`);
                await reload();
            } catch (err) { showToast(err.message, true); }
            return;
        }
        const declineBtn = e.target.closest('.org-spn-decline');
        if (declineBtn) {
            try {
                await api(`/api/organizer/sponsorships/applications/${encodeURIComponent(declineBtn.dataset.ref)}/decline`, { method: 'POST' });
                showToast(`Declined ${declineBtn.dataset.ref}.`);
                await reload();
            } catch (err) { showToast(err.message, true); }
            return;
        }
        const proofBtn = e.target.closest('.org-spn-proof');
        if (proofBtn) {
            document.getElementById('org-proof-ref').value = proofBtn.dataset.ref;
            document.getElementById('org-proof-meta').textContent = `${proofBtn.dataset.ref} — ${proofBtn.dataset.brand} (${proofBtn.dataset.event})`;
            document.getElementById('org-proof-modal').hidden = false;
            return;
        }
        const pitchBtn = e.target.closest('.org-pitch-offer-btn');
        if (pitchBtn) {
            document.getElementById('org-pitch-ref').value = pitchBtn.dataset.ref;
            document.getElementById('org-pitch-meta').textContent = `Pitching to ${pitchBtn.dataset.brand} (${pitchBtn.dataset.ref})`;
            document.getElementById('org-pitch-amount').value = pitchBtn.dataset.amt || 0;
            renderEventPickers();
            document.getElementById('org-pitch-modal').hidden = false;
        }
    });

    document.getElementById('org-proof-close')?.addEventListener('click', () => {
        document.getElementById('org-proof-modal').hidden = true;
    });
    document.getElementById('org-pitch-close')?.addEventListener('click', () => {
        document.getElementById('org-pitch-modal').hidden = true;
    });

    document.getElementById('org-proof-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const ref = document.getElementById('org-proof-ref').value;
        const filesInput = document.getElementById('org-proof-files');
        const notes = document.getElementById('org-proof-notes').value.trim();
        if (!filesInput.files.length) return;
        const fd = new FormData();
        for (const f of filesInput.files) fd.append('files', f);
        fd.append('proofNotes', notes);
        try {
            await api(`/api/organizer/sponsorships/applications/${encodeURIComponent(ref)}/proof`, {
                method: 'POST',
                body: fd
            });
            document.getElementById('org-proof-modal').hidden = true;
            document.getElementById('org-proof-form').reset();
            showToast(`Proof uploaded for ${ref}! Brand notified.`);
            await reload();
        } catch (err) {
            showToast(err.message, true);
        }
    });

    document.getElementById('org-pitch-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const ref = document.getElementById('org-pitch-ref').value;
        const eventTitle = document.getElementById('org-pitch-title').value.trim();
        const agreedAmountInr = Number(document.getElementById('org-pitch-amount').value || 0);
        try {
            await api(`/api/organizer/sponsorships/offers/${encodeURIComponent(ref)}/pitch`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ eventTitle, agreedAmountInr })
            });
            document.getElementById('org-pitch-modal').hidden = true;
            document.getElementById('org-pitch-form').reset();
            showToast(`Pitched "${eventTitle}" for Offer ${ref}! Brand notified.`);
            await reload();
        } catch (err) {
            showToast(err.message, true);
        }
    });

    document.getElementById('org-spn-refresh-btn')?.addEventListener('click', (e) => {
        e.preventDefault();
        reload();
    });
    document.getElementById('org-spn-refresh-apps-btn')?.addEventListener('click', () => reload());

    window.EWEventsSponsorships = {
        reload,
        prefillFromEvent
    };

    reload();
})();
