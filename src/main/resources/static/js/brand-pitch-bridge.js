(function () {
    'use strict';

    const root = document.getElementById('brand-pitch-root');
    if (!root) return;

    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
    const inr = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');
    const isEventDashboard = window.location.pathname.includes('events') || Boolean(document.getElementById('org-brand-videos-showcase'));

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

    let orgCompanyInfo = { company_name: '', email: '' };

    root.innerHTML = `
        <div class="panel-card">
<<<<<<< Updated upstream
            <div class="panel-header">
                <h2 style="margin:0;">Brand Companies</h2>
=======
            <div class="panel-header" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
                <div>
                    <h2 style="margin:0;">Brand Sponsorships &amp; Ad Campaigns</h2>
                    <span class="brand-subtitle">Browse open brand campaigns, or publish your upcoming events seeking 4-tier Brand sponsorships.</span>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;">
                    <button type="button" id="bp-refresh-btn" class="btn-sm btn-secondary">Refresh Campaigns</button>
                    ${isEventDashboard ? '<button type="button" id="bp-post-sponsor-event-btn" class="btn-sm btn-primary">+ Post Sponsor Event</button>' : ''}
                </div>
>>>>>>> Stashed changes
            </div>
            <div id="bp-status" style="display:none;padding:10px 14px;border-radius:10px;margin:12px 0;font-weight:600;font-size:13px;"></div>
            <div id="bp-brands-list" style="display:grid;grid-template-columns:repeat(auto-fill,minmax(260px,1fr));gap:14px;margin-top:14px;"></div>
        </div>
        ${isEventDashboard ? `
        <div class="panel-card" style="margin-top:18px;">
            <div class="panel-header" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;">
                <div>
                    <h2 style="margin:0;">My Published Sponsor Events &amp; Brand Applications</h2>
                    <span class="brand-subtitle">Manage your published 4-tier sponsor events, review incoming Brand applications with attached Promotional Videos &amp; Logos, track 50/50 INR payments, and upload Execution Proof.</span>
                </div>
                <button type="button" id="bp-refresh-sponsor-btn" class="btn-sm btn-secondary">Refresh Sponsor Events</button>
            </div>
            <div id="bp-my-sponsor-events" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(280px,1fr));gap:12px;margin:14px 0;"></div>
            <div id="bp-spn-notifications" style="margin:12px 0;"></div>
            <div style="margin:16px 0;">
                <h3 style="margin:0 0 8px;font-size:15px;">Open Brand Sponsorship Offers (Brands Seeking Events)</h3>
                <div id="bp-open-brand-offers" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(280px,1fr));gap:12px;"></div>
            </div>
            <div style="margin:18px 0;">
                <h3 style="margin:0 0 8px;font-size:15px;">Brand Contracts (Review &amp; Upload Signed PDF)</h3>
                <div id="bp-brand-contracts-list" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(280px,1fr));gap:12px;"></div>
            </div>
            <div class="table-wrap">
                <table class="data-table">
                    <thead>
                        <tr>
                            <th>Ref Code</th>
                            <th>Brand Partner &amp; Assets</th>
                            <th>Event &amp; Dates</th>
                            <th>Tier &amp; Deliverables</th>
                            <th>50/50 Payment / Barter</th>
                            <th>Execution Proof</th>
                            <th>Actions</th>
                        </tr>
                    </thead>
                    <tbody id="bp-sponsor-apps-tbody"></tbody>
                </table>
            </div>
        </div>

        <div id="bp-post-event-modal" class="ew-modal-backdrop" hidden>
            <div class="ew-modal-card" style="max-width:740px;width:95%;max-height:90vh;overflow-y:auto;">
                <div class="panel-header">
                    <div>
                        <h3 style="margin:0;">+ Post Sponsor Event</h3>
                        <span class="brand-subtitle">Publish an upcoming event for Brands to sponsor in the Brand Dashboard.</span>
                    </div>
                    <button type="button" id="bp-post-event-close" class="btn-sm btn-secondary">Close</button>
                </div>
                <form id="bp-post-event-form" class="form-grid" style="margin-top:12px;">
                    <div class="field-group"><label>Event Company Name</label><input type="text" id="bp-org-company" readonly style="background:#f1f5f9;"></div>
                    <div class="field-group"><label>Event Company Email</label><input type="email" id="bp-org-email" readonly style="background:#f1f5f9;"></div>
                    <div class="field-group"><label for="bp-ev-title">Event Title *</label><input type="text" id="bp-ev-title" placeholder="e.g., Bengaluru Tech &amp; Music Summit" required></div>
                    <div class="field-group"><label for="bp-ev-cat">Category *</label>
                        <select id="bp-ev-cat" required>
                            <option value="Wedding">Wedding</option>
                            <option value="Concert">Concert</option>
                            <option value="Expo">Expo</option>
                            <option value="Tech Summit">Tech Summit</option>
                            <option value="College Fest">College Fest</option>
                            <option value="Lifestyle Show">Lifestyle Show</option>
                        </select>
                    </div>
                    <div class="field-group"><label for="bp-ev-city">City *</label><input type="text" id="bp-ev-city" placeholder="e.g., Bengaluru" required></div>
                    <div class="field-group"><label for="bp-ev-venue">Venue / Locality *</label><input type="text" id="bp-ev-venue" placeholder="e.g., Palace Grounds, Sadashivanagar" required></div>
                    <div class="field-group"><label for="bp-ev-start">Start Date *</label><input type="date" id="bp-ev-start" required></div>
                    <div class="field-group"><label for="bp-ev-end">End Date *</label><input type="date" id="bp-ev-end" required></div>
                    <div class="field-group"><label for="bp-ev-footfall">Expected Footfall *</label><input type="number" id="bp-ev-footfall" min="50" value="3000" required></div>
                    <div class="field-group" style="grid-column:1/-1;"><label for="bp-ev-desc">Event Highlights</label><textarea id="bp-ev-desc" rows="2" placeholder="LED walls, stage branding, VIP lounge, audience demographics..."></textarea></div>
                    <div style="grid-column:1/-1;">
                        <h4 style="margin:6px 0 10px;">4 Sponsorship Tiers</h4>
                        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:10px;">
                            ${DEFAULT_TIERS.map((t, i) => `
                                <div style="border:1px solid #e2e8f0;border-radius:12px;padding:12px;background:#f8fafc;">
                                    <label style="display:flex;align-items:center;gap:8px;font-weight:700;margin-bottom:8px;cursor:pointer;">
                                        <input type="checkbox" class="bp-tier-en" data-idx="${i}" checked>
                                        <span>${esc(t.tierName)}</span>
                                    </label>
                                    <div class="field-group" style="margin-bottom:6px;">
                                        <label style="font-size:11.5px;">Rate / Value (INR ₹)</label>
                                        <input type="number" class="bp-tier-rate" data-idx="${i}" min="0" value="${t.rateInr}">
                                    </div>
                                    <div class="field-group">
                                        <label style="font-size:11.5px;">Deliverables</label>
                                        <textarea class="bp-tier-deliv" data-idx="${i}" rows="2">${esc(t.deliverables)}</textarea>
                                    </div>
                                </div>
                            `).join('')}
                        </div>
                    </div>
                    <div style="grid-column:1/-1;display:flex;justify-content:flex-end;gap:8px;margin-top:8px;">
                        <button type="submit" class="btn-sm btn-primary">Publish Sponsor Event</button>
                    </div>
                </form>
            </div>
        </div>

        <div id="bp-proof-modal" class="ew-modal-backdrop" hidden>
            <div class="ew-modal-card" style="max-width:500px;">
                <div class="panel-header">
                    <h3 style="margin:0;">Upload Execution Proof</h3>
                    <button type="button" id="bp-proof-close" class="btn-sm btn-secondary">Close</button>
                </div>
                <form id="bp-proof-form" style="display:flex;flex-direction:column;gap:12px;margin-top:10px;">
                    <input type="hidden" id="bp-proof-ref">
                    <div id="bp-proof-meta" style="font-size:13px;color:#475569;"></div>
                    <div class="field-group"><label for="bp-proof-files">Photos / Videos (LED wall, stage logo, booth) *</label><input type="file" id="bp-proof-files" accept="image/*,video/*" multiple required></div>
                    <div class="field-group"><label for="bp-proof-notes">Notes</label><textarea id="bp-proof-notes" rows="2" placeholder="Promotional video played on main LED screen..."></textarea></div>
                    <div style="display:flex;justify-content:flex-end;">
                        <button type="submit" class="btn-sm btn-primary">Upload Proof &amp; Notify Brand</button>
                    </div>
                </form>
            </div>
        </div>
        ` : ''}
    `;

    function showStatus(msg, isErr) {
        const box = document.getElementById('bp-status');
        if (!box) return;
        box.textContent = msg;
        box.style.display = 'block';
        box.style.background = isErr ? '#fee2e2' : '#dcfce7';
        box.style.color = isErr ? '#991b1b' : '#166534';
        setTimeout(() => { box.style.display = 'none'; }, 4500);
    }

<<<<<<< Updated upstream
    function openBrandProfileModal(b) {
        const modal = document.getElementById('org-modal');
        const titleEl = document.getElementById('org-modal-title');
        const bodyEl = document.getElementById('org-modal-body');
        if (!modal || !titleEl || !bodyEl) return;
        titleEl.textContent = `${b.brandName || 'Brand Company'} — Company Profile`;
        bodyEl.innerHTML = `
            <div style="display:grid;gap:10px;">
                <div style="display:flex;align-items:center;gap:12px;">
                    ${b.logoUrl ? `<img src="${esc(b.logoUrl)}" alt="${esc(b.brandName)}" style="width:52px;height:52px;border-radius:12px;object-fit:cover;border:1px solid #e2e8f0;">` : `<div style="width:52px;height:52px;border-radius:12px;background:#1e1b4b;color:#fff;display:grid;place-items:center;font-weight:800;font-size:1.1rem;">${esc((b.brandName || 'B').slice(0, 2).toUpperCase())}</div>`}
                    <div>
                        <strong style="font-size:1.05rem;">${esc(b.brandName || 'Brand Company')}</strong>
                        <div class="brand-subtitle">${esc(b.companyName || '')}${b.industry ? ` • ${esc(b.industry)}` : ''}</div>
                    </div>
                </div>
                <div style="font-size:13px;color:#475569;">📍 ${esc(b.location || 'India')} • Open Campaigns: <strong>${Number(b.activeCampaignsCount || 0)}</strong></div>
                ${b.about ? `<p style="margin:0;font-size:13.5px;color:#334155;line-height:1.5;">${esc(b.about)}</p>` : ''}
                ${(b.email || b.website || b.instagram) ? `<div style="font-size:12.5px;color:#475569;">
                    ${b.email ? `✉ ${esc(b.email)} ` : ''}
                    ${b.instagram ? `• IG: ${esc(b.instagram)} ` : ''}
                    ${b.website ? `• <a href="${esc(b.website)}" target="_blank" rel="noopener">Website ↗</a>` : ''}
                </div>` : ''}
                <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:8px;">
                    <button type="button" id="bp-prof-close" class="btn-sm btn-secondary">Close</button>
                    ${b.brandId ? (b.alreadyRequested
                        ? '<button type="button" class="btn-sm btn-secondary" disabled>Request Sent ✓</button>'
                        : `<button type="button" id="bp-prof-send-req" class="btn-sm btn-primary">Send Request</button>`) : ''}
                </div>
            </div>
        `;
        modal.hidden = false;
        document.getElementById('bp-prof-close')?.addEventListener('click', () => { modal.hidden = true; });
        document.getElementById('bp-prof-send-req')?.addEventListener('click', async (ev) => {
            const btn = ev.currentTarget;
            const title = window.prompt('Proposal / Event Title for ' + b.brandName + ':', 'Product Promotion at Our Event');
            if (title === null) return;
            const quoteStr = window.prompt('Enter your Proposed Quote (₹ INR):', '25000');
            if (quoteStr === null) return;
            const portfolioUrl = window.prompt('Enter your Portfolio / Event Deck URL:', 'https://entertainmentworld.in/portfolio');
            if (portfolioUrl === null) return;
            const pitchMessage = window.prompt('Short collaboration message for ' + b.brandName + ':', 'We would like to promote your brand products at our upcoming event.');
            if (pitchMessage === null) return;
            btn.disabled = true;
            try {
                const r = await fetch('/api/workflow/brand-companies/' + b.brandId + '/request', {
                    method: 'POST',
                    credentials: 'same-origin',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        title: title.trim(),
                        quoteInr: Number(quoteStr || 0),
                        portfolioUrl: portfolioUrl.trim(),
                        pitchMessage: pitchMessage.trim()
                    })
                });
                const data = await r.json().catch(() => ({}));
                if (!r.ok) throw new Error(data.message || 'Request failed');
                modal.hidden = true;
                b.alreadyRequested = true;
                showStatus(data.message || 'Request sent to Brand Company!');
            } catch (err) {
                btn.disabled = false;
                showStatus(err.message, true);
            }
        });
    }

    async function loadRegisteredBrands() {
        const box = document.getElementById('bp-brands-list');
        if (!box) return;
        box.innerHTML = '<p class="brand-subtitle">Loading brand companies...</p>';
=======
    async function loadOrganizerCompanyInfo() {
        if (!isEventDashboard) return;
        try {
            const res = await fetch('/api/organizer/profile', { credentials: 'same-origin' });
            if (res.ok) {
                const p = await res.json();
                orgCompanyInfo.company_name = p.companyName || p.organizationName || p.fullName || 'Entertainment World';
                orgCompanyInfo.email = p.email || '';
            }
        } catch (_) {}
    }

    async function loadBrandCampaigns() {
        const list = document.getElementById('bp-list');
        if (!list) return;
        list.innerHTML = '<p class="brand-subtitle">Loading brand campaigns...</p>';
>>>>>>> Stashed changes
        try {
            let items = [];
            const res = await fetch('/api/workflow/brand-companies', { credentials: 'same-origin' });
            if (res.ok) {
                items = await res.json();
            } else {
                const dirRes = await fetch('/api/platform/directory?role=BRAND', { credentials: 'same-origin' });
                if (!dirRes.ok) throw new Error('Could not load brand companies (' + res.status + ')');
                const dirRows = await dirRes.json();
                items = (Array.isArray(dirRows) ? dirRows : []).map(d => ({
                    brandId: d.id,
                    brandName: d.organizationName || d.fullName || 'Brand Company',
                    companyName: d.fullName || '',
                    industry: d.professionalCategory || 'Brand Partner',
                    location: d.city || 'India',
                    about: d.bio || '',
                    email: d.email || ''
                }));
            }
            if (!items.length) {
                box.innerHTML = '<p class="brand-subtitle">No registered brand companies yet.</p>';
                return;
            }
            box.innerHTML = items.map((b, idx) => `
                <article class="bp-brand-card" data-brand-idx="${idx}" style="background:#ffffff;border:1px solid #e2e8f0;border-radius:14px;padding:16px;display:flex;flex-direction:column;gap:6px;cursor:pointer;">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                        <span class="module-tag">${esc(b.industry || 'Brand Partner')}</span>
                        <span style="font-size:12px;color:#64748b;">${esc(b.location || 'India')}</span>
                    </div>
                    <h3 style="margin:2px 0 0;font-size:16px;color:#0f172a;">${esc(b.brandName || 'Brand')}</h3>
                    ${b.companyName && b.companyName !== b.brandName ? `<div style="font-size:12.5px;color:#475569;">${esc(b.companyName)}</div>` : ''}
                    ${b.about ? `<p style="margin:0;font-size:12.5px;color:#64748b;line-height:1.45;">${esc(b.about)}</p>` : ''}
                </article>
            `).join('');

            box.querySelectorAll('.bp-brand-card').forEach(card => {
                card.addEventListener('click', () => {
                    const b = items[Number(card.dataset.brandIdx)];
                    if (b) openBrandProfileModal(b);
                });
            });
        } catch (err) {
            box.innerHTML = `<p class="brand-subtitle">${esc(err.message)}</p>`;
        }
    }

<<<<<<< Updated upstream
    document.querySelectorAll('[data-view="brand-campaigns"]').forEach(btn => {
        btn.addEventListener('click', loadRegisteredBrands);
    });
    window.addEventListener('ew:events-sync', (ev) => {
        if (ev?.detail?.view === 'brand-campaigns') loadRegisteredBrands();
    });
    loadRegisteredBrands();
=======
    async function loadMySponsorEventsAndApps() {
        if (!isEventDashboard) return;
        const evBox = document.getElementById('bp-my-sponsor-events');
        const notifBox = document.getElementById('bp-spn-notifications');
        const offersBox = document.getElementById('bp-open-brand-offers');
        const contractsBox = document.getElementById('bp-brand-contracts-list');
        const tbody = document.getElementById('bp-sponsor-apps-tbody');
        try {
            const [oppsRes, appsRes, offersRes, notifRes, ctRes] = await Promise.all([
                fetch('/api/organizer/sponsorships/opportunities', { credentials: 'same-origin' }),
                fetch('/api/organizer/sponsorships/applications', { credentials: 'same-origin' }),
                fetch('/api/organizer/sponsorships/brand-offers', { credentials: 'same-origin' }),
                fetch('/api/organizer/sponsorships/notifications', { credentials: 'same-origin' }),
                fetch('/api/organizer/brand-contracts', { credentials: 'same-origin' })
            ]);
            const opps = oppsRes.ok ? await oppsRes.json() : [];
            const apps = appsRes.ok ? await appsRes.json() : [];
            const openOffers = offersRes.ok ? await offersRes.json() : [];
            const notifs = notifRes.ok ? await notifRes.json() : [];
            const brandContracts = ctRes.ok ? await ctRes.json() : [];

            if (contractsBox) {
                contractsBox.innerHTML = brandContracts.length ? brandContracts.map(c => `
                    <article style="border:1px solid #c7d2fe;border-radius:12px;padding:12px;background:#eef2ff;">
                        <div style="display:flex;justify-content:space-between;align-items:center;">
                            <span class="module-tag">${esc(c.contractCode)}</span>
                            <span style="font-size:11px;font-weight:700;color:#3730a3;">${esc(c.partyType)} · ${esc(c.status)}</span>
                        </div>
                        <h4 style="margin:6px 0 3px;">${esc(c.title)}</h4>
                        <div style="font-size:12px;color:#475569;">From: <strong>${esc(c.brandName)}</strong> &bull; ${inr(c.paymentAmount)}</div>
                        ${c.eventName ? `<div style="font-size:11.5px;color:#334155;">Event: ${esc(c.eventName)}${c.scopeOrTier ? ' (' + esc(c.scopeOrTier) + ')' : ''}</div>` : ''}
                        <div style="margin-top:8px;display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
                            ${c.signedPdfUrl ? `<a href="${esc(c.signedPdfUrl)}" target="_blank" class="btn-sm btn-secondary">View Signed PDF</a>` : `
                                <input type="file" accept=".pdf,application/pdf" class="bp-ct-pdf-file" data-cid="${c.id}" style="font-size:11px;max-width:170px;">
                                <button type="button" class="btn-sm btn-primary bp-ct-upload-pdf" data-cid="${c.id}">Upload Signed PDF</button>
                            `}
                        </div>
                    </article>
                `).join('') : '<p class="brand-subtitle">No Brand contracts assigned yet.</p>';
            }

            if (notifBox) {
                notifBox.innerHTML = notifs.length ? `
                    <div style="border:1px solid #fde68a;background:#fffbeb;border-radius:12px;padding:12px;">
                        <strong style="font-size:13px;color:#92400e;">🔔 Brand Sponsorship Alerts (${notifs.length})</strong>
                        <div style="display:flex;flex-direction:column;gap:6px;margin-top:8px;">
                            ${notifs.slice(0, 5).map(n => `
                                <div style="font-size:12.5px;color:#78350f;padding:6px 8px;background:#fff;border-radius:8px;border:1px solid #fef3c7;">
                                    <strong>${esc(n.title)}:</strong> ${esc(n.message)}
                                </div>
                            `).join('')}
                        </div>
                    </div>
                ` : '';
            }

            if (offersBox) {
                offersBox.innerHTML = openOffers.length ? openOffers.map(o => `
                    <article style="border:1px solid #fecdd3;border-radius:12px;padding:12px;background:#fff1f2;">
                        <div style="display:flex;justify-content:space-between;align-items:center;">
                            <span class="module-tag">${esc(o.referenceCode)}</span>
                            <span style="font-size:11.5px;color:#be123c;font-weight:700;">${esc(o.selectedTier)} · ${inr(o.tierRateInr)}</span>
                        </div>
                        <h4 style="margin:6px 0 3px;">${esc(o.brand_company_name)}</h4>
                        <div style="font-size:12px;color:#475569;">${esc(o.brand_email)}</div>
                        <div style="font-size:12px;color:#334155;margin-top:4px;">Seeking: <strong>${esc(o.eventCategory || '')}</strong> in <strong>${esc(o.eventCity || '')}</strong></div>
                        <div style="font-size:11.5px;color:#64748b;">Min Footfall: ${Number(o.expectedFootfall || 0).toLocaleString('en-IN')}</div>
                        <div style="font-size:11.5px;color:#475569;margin-top:4px;">${esc(o.tierDeliverables || '')}</div>
                        <button type="button" class="btn-sm btn-primary bp-claim-offer-btn" data-ref="${esc(o.referenceCode)}" data-budget="${o.tierRateInr || 0}" style="margin-top:8px;">Pitch / Claim Sponsorship</button>
                    </article>
                `).join('') : '<p class="brand-subtitle">No open Brand Sponsorship Offers right now.</p>';
            }

            if (evBox) {
                evBox.innerHTML = opps.length ? opps.map(o => `
                    <article style="border:1px solid #e2e8f0;border-radius:12px;padding:12px;background:#fff;">
                        <div style="display:flex;justify-content:space-between;align-items:center;">
                            <span class="module-tag">${esc(o.opportunityCode)}</span>
                            <span style="font-size:11.5px;color:#047857;font-weight:700;">${esc(o.status)}</span>
                        </div>
                        <h4 style="margin:6px 0 3px;">${esc(o.eventTitle)}</h4>
                        <div style="font-size:12px;color:#475569;">${esc(o.category)} &bull; ${esc(o.city)}${o.venueLocality ? ' (' + esc(o.venueLocality) + ')' : ''}</div>
                        <div style="font-size:11.5px;color:#64748b;">${esc(o.startDate || '')} → ${esc(o.endDate || '')} &bull; Footfall: ${Number(o.expectedFootfall || 0).toLocaleString('en-IN')}</div>
                        <div style="margin-top:6px;display:flex;flex-wrap:wrap;gap:4px;">
                            ${(o.tiers || []).map(t => `<span style="font-size:11px;padding:2px 7px;border-radius:999px;background:#fff1f2;color:#be123c;font-weight:600;">${esc(t.tierName)}: ${inr(t.rateInr)}</span>`).join('')}
                        </div>
                    </article>
                `).join('') : '<p class="brand-subtitle">No sponsor events posted yet. Click "+ Post Sponsor Event" above.</p>';
            }

            if (tbody) {
                tbody.innerHTML = apps.length ? apps.map(a => {
                    const vids = Array.isArray(a.attachedPromoVideos) ? a.attachedPromoVideos : [];
                    const proofs = Array.isArray(a.proofFiles) ? a.proofFiles : [];
                    let actions = '';
                    if (a.status === 'APPLIED' || a.status === 'NEGOTIATING') {
                        actions = `
                            <button type="button" class="btn-sm btn-primary bp-spn-accept" data-ref="${esc(a.referenceCode)}">Accept</button>
                            <button type="button" class="btn-sm btn-secondary bp-spn-decline" data-ref="${esc(a.referenceCode)}">Decline</button>
                        `;
                    } else if (a.status === 'ADVANCE_PAID' || a.status === 'DISPATCH_CONFIRMED' || a.status === 'PROOF_UPLOADED') {
                        actions = `<button type="button" class="btn-sm btn-primary bp-spn-proof" data-ref="${esc(a.referenceCode)}" data-brand="${esc(a.brand_company_name)}" data-event="${esc(a.eventTitle)}">Upload Execution Proof</button>`;
                    } else {
                        actions = `<span style="font-size:12px;color:#64748b;">${esc(a.status)}</span>`;
                    }
                    return `
                        <tr>
                            <td><strong>${esc(a.referenceCode)}</strong><div style="font-size:11px;color:#64748b;">${esc(a.status)}</div></td>
                            <td>
                                <div style="display:flex;align-items:center;gap:6px;">
                                    ${a.brandLogoUrl ? `<img src="${esc(a.brandLogoUrl)}" alt="" style="width:24px;height:24px;border-radius:4px;object-fit:cover;">` : ''}
                                    <div><strong>${esc(a.brand_company_name)}</strong><div style="font-size:11px;color:#64748b;">${esc(a.brand_email)}</div></div>
                                </div>
                                ${vids.map(v => `<div style="font-size:11px;color:#be123c;">🎬 ${esc(v.title || 'Promo Video')}</div>`).join('')}
                            </td>
                            <td><div>${esc(a.eventTitle)}</div><div style="font-size:11px;color:#64748b;">${esc(a.eventStartDate || '')}</div></td>
                            <td><strong>${esc(a.selectedTier)}</strong> (${inr(a.totalAmountInr != null ? a.totalAmountInr : a.tierRateInr)})${a.customDeliverableNotes ? `<div style="font-size:11px;color:#9a3412;">${esc(a.customDeliverableNotes)}</div>` : ''}</td>
                            <td><strong>${esc(a.paymentStatus)}</strong></td>
                            <td>${proofs.length ? proofs.map(p => `<a href="${esc(p.fileUrl)}" target="_blank" style="display:block;font-size:11px;color:#be123c;">${esc(p.fileName)}</a>`).join('') : '<span style="font-size:11.5px;color:#94a3b8;">Pending</span>'}</td>
                            <td style="display:flex;gap:6px;flex-wrap:wrap;">${actions}</td>
                        </tr>
                    `;
                }).join('') : '<tr><td colspan="7" style="text-align:center;color:#64748b;">No incoming Brand sponsorship applications yet.</td></tr>';
            }
        } catch (err) {
            if (tbody) tbody.innerHTML = `<tr><td colspan="7" style="color:#b91c1c;">${esc(err.message)}</td></tr>`;
        }
    }

    if (isEventDashboard) {
        document.getElementById('bp-post-sponsor-event-btn')?.addEventListener('click', async () => {
            if (!orgCompanyInfo.email) await loadOrganizerCompanyInfo();
            document.getElementById('bp-org-company').value = orgCompanyInfo.company_name;
            document.getElementById('bp-org-email').value = orgCompanyInfo.email;
            document.getElementById('bp-post-event-modal').hidden = false;
        });

        document.getElementById('bp-post-event-close')?.addEventListener('click', () => {
            document.getElementById('bp-post-event-modal').hidden = true;
        });

        document.getElementById('bp-post-event-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const tiers = DEFAULT_TIERS.map((t, idx) => ({
                tierName: t.tierName,
                enabled: Boolean(document.querySelector(`.bp-tier-en[data-idx="${idx}"]`)?.checked),
                rateType: t.rateType,
                rateInr: Number(document.querySelector(`.bp-tier-rate[data-idx="${idx}"]`)?.value || 0),
                deliverables: document.querySelector(`.bp-tier-deliv[data-idx="${idx}"]`)?.value || t.deliverables
            }));
            try {
                const res = await fetch('/api/organizer/sponsorships/opportunities', {
                    method: 'POST',
                    credentials: 'same-origin',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        eventTitle: document.getElementById('bp-ev-title').value.trim(),
                        category: document.getElementById('bp-ev-cat').value,
                        city: document.getElementById('bp-ev-city').value.trim(),
                        venueLocality: document.getElementById('bp-ev-venue').value.trim(),
                        startDate: document.getElementById('bp-ev-start').value,
                        endDate: document.getElementById('bp-ev-end').value,
                        expectedFootfall: Number(document.getElementById('bp-ev-footfall').value || 1000),
                        description: document.getElementById('bp-ev-desc').value.trim(),
                        tiers
                    })
                });
                const data = await res.json().catch(() => ({}));
                if (!res.ok) throw new Error(data.message || 'Failed to publish sponsor event');
                document.getElementById('bp-post-event-modal').hidden = true;
                document.getElementById('bp-post-event-form').reset();
                showStatus(`Published Sponsor Event ${data.opportunityCode}! Now live on Brand Dashboard.`);
                await loadMySponsorEventsAndApps();
            } catch (err) {
                showStatus(err.message, true);
            }
        });

        document.getElementById('bp-proof-close')?.addEventListener('click', () => {
            document.getElementById('bp-proof-modal').hidden = true;
        });

        document.getElementById('bp-proof-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const ref = document.getElementById('bp-proof-ref').value;
            const files = document.getElementById('bp-proof-files').files;
            if (!files.length) return;
            const fd = new FormData();
            for (const f of files) fd.append('files', f);
            fd.append('proofNotes', document.getElementById('bp-proof-notes').value.trim());
            try {
                const res = await fetch(`/api/organizer/sponsorships/applications/${encodeURIComponent(ref)}/proof`, {
                    method: 'POST',
                    credentials: 'same-origin',
                    body: fd
                });
                const data = await res.json().catch(() => ({}));
                if (!res.ok) throw new Error(data.message || 'Proof upload failed');
                document.getElementById('bp-proof-modal').hidden = true;
                document.getElementById('bp-proof-form').reset();
                showStatus(`Execution Proof uploaded for ${ref}!`);
                await loadMySponsorEventsAndApps();
            } catch (err) { showStatus(err.message, true); }
        });

        root.addEventListener('click', async (e) => {
            const pdfBtn = e.target.closest('.bp-ct-upload-pdf');
            if (pdfBtn) {
                const cid = pdfBtn.dataset.cid;
                const fileInput = root.querySelector(`.bp-ct-pdf-file[data-cid="${cid}"]`);
                const file = fileInput?.files?.[0];
                if (!file) { showStatus('Please select a PDF file first.', true); return; }
                const fd = new FormData();
                fd.append('file', file);
                const r = await fetch(`/api/organizer/brand-contracts/${cid}/upload-signed-pdf`, { method: 'POST', credentials: 'same-origin', body: fd });
                if (r.ok) { showStatus('Signed PDF uploaded & contract activated!'); loadMySponsorEventsAndApps(); }
                else { showStatus('Failed to upload signed PDF.', true); }
                return;
            }
            const claimBtn = e.target.closest('.bp-claim-offer-btn');
            if (claimBtn) {
                const evTitle = window.prompt('Enter your Event Title for this Brand Sponsorship Offer:', 'Bengaluru Live Fest 2026');
                if (evTitle === null) return;
                const agreedStr = window.prompt('Enter Agreed Sponsorship Amount (INR ₹):', String(claimBtn.dataset.budget || '150000'));
                if (agreedStr === null) return;
                const res = await fetch(`/api/organizer/sponsorships/offers/${encodeURIComponent(claimBtn.dataset.ref)}/pitch`, {
                    method: 'POST',
                    credentials: 'same-origin',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ eventTitle: evTitle.trim(), agreedAmountInr: Number(agreedStr || 0) })
                });
                if (res.ok) {
                    showStatus(`Claimed Sponsorship Offer ${claimBtn.dataset.ref}! Brand notified to pay 50% advance.`);
                    loadMySponsorEventsAndApps();
                }
                return;
            }
            const acceptBtn = e.target.closest('.bp-spn-accept');
            if (acceptBtn) {
                const res = await fetch(`/api/organizer/sponsorships/applications/${encodeURIComponent(acceptBtn.dataset.ref)}/accept`, { method: 'POST', credentials: 'same-origin' });
                if (res.ok) { showStatus(`Accepted ${acceptBtn.dataset.ref}!`); loadMySponsorEventsAndApps(); }
                return;
            }
            const declineBtn = e.target.closest('.bp-spn-decline');
            if (declineBtn) {
                const res = await fetch(`/api/organizer/sponsorships/applications/${encodeURIComponent(declineBtn.dataset.ref)}/decline`, { method: 'POST', credentials: 'same-origin' });
                if (res.ok) { showStatus(`Declined ${declineBtn.dataset.ref}.`); loadMySponsorEventsAndApps(); }
                return;
            }
            const proofBtn = e.target.closest('.bp-spn-proof');
            if (proofBtn) {
                document.getElementById('bp-proof-ref').value = proofBtn.dataset.ref;
                document.getElementById('bp-proof-meta').textContent = `${proofBtn.dataset.ref} — ${proofBtn.dataset.brand} (${proofBtn.dataset.event})`;
                document.getElementById('bp-proof-modal').hidden = false;
            }
        });

        document.getElementById('bp-refresh-sponsor-btn')?.addEventListener('click', loadMySponsorEventsAndApps);
        loadOrganizerCompanyInfo();
        loadMySponsorEventsAndApps();
        setInterval(() => {
            if (!document.hidden) loadMySponsorEventsAndApps();
        }, 10000);
    }

    document.getElementById('bp-refresh-btn')?.addEventListener('click', loadBrandCampaigns);
    document.querySelectorAll('[data-view="brand-campaigns"]').forEach(btn => {
        btn.addEventListener('click', () => {
            loadBrandCampaigns();
            loadMySponsorEventsAndApps();
        });
    });
    window.addEventListener('ew:events-sync', (ev) => {
        if (ev?.detail?.view === 'brand-campaigns') {
            loadBrandCampaigns();
            loadMySponsorEventsAndApps();
        }
    });
    loadBrandCampaigns();

    if (window.EWBrandFollow && typeof window.EWBrandFollow.mountBrandVideosShowcase === 'function') {
        if (document.getElementById('org-brand-videos-showcase')) {
            window.EWBrandFollow.mountBrandVideosShowcase('org-brand-videos-showcase', { prioritizeFollowed: false });
        }
        if (document.getElementById('vendor-brand-videos-showcase')) {
            window.EWBrandFollow.mountBrandVideosShowcase('vendor-brand-videos-showcase', { prioritizeFollowed: false });
        }
    }
>>>>>>> Stashed changes
})();
