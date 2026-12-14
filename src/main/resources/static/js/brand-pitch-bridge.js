(function () {
    'use strict';
    const root = document.getElementById('brand-pitch-root');
    if (!root) return;
    const isEventDashboard = window.location.pathname.includes('events') || Boolean(document.getElementById('org-brand-videos-showcase'));
    if (isEventDashboard) {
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

    const STATIC_BRAND_COMPANIES = [
        {
            brandId: 1,
            brandName: 'Nova Pulse Beverages',
            companyName: 'Nova Consumer Products Pvt Ltd',
            industry: 'Food & Beverage',
            location: 'Mumbai',
            activeCampaignsCount: 3,
            about: 'Title sponsorships, VIP lounge hydration bars, and live concert sampling booths.',
            email: 'partnerships@novapulse.in',
            instagram: '@novapulse.in',
            website: 'https://novapulse.in'
        },
        {
            brandId: 2,
            brandName: 'Aether Audio & Acoustics',
            companyName: 'Aether Electronics India',
            industry: 'Consumer Tech',
            location: 'Bengaluru',
            activeCampaignsCount: 2,
            about: 'Stage audio experiential zones, creator lounges, and headphone demo pods.',
            email: 'events@aetheraudio.in',
            instagram: '@aetheraudio',
            website: 'https://aetheraudio.in'
        },
        {
            brandId: 3,
            brandName: 'KalaVastra Couture',
            companyName: 'KalaVastra Lifestyle Ltd',
            industry: 'Fashion & Apparel',
            location: 'New Delhi',
            activeCampaignsCount: 4,
            about: 'Red-carpet styling, award night wardrobe partnerships, and influencer gifting suites.',
            email: 'collab@kalavastra.com',
            instagram: '@kalavastra.official',
            website: 'https://kalavastra.com'
        },
        {
            brandId: 4,
            brandName: 'VoltDrive Mobility',
            companyName: 'VoltDrive EV Motors',
            industry: 'Automotive',
            location: 'Pune',
            activeCampaignsCount: 2,
            about: 'VIP fleet shuttles, outdoor festival display pavilions, and test-drive activations.',
            email: 'brand@voltdrive.in',
            instagram: '@voltdrive.ev',
            website: 'https://voltdrive.in'
        },
        {
            brandId: 5,
            brandName: 'Lumina Skincare',
            companyName: 'Lumina Botanics Pvt Ltd',
            industry: 'Beauty & Wellness',
            location: 'Hyderabad',
            activeCampaignsCount: 3,
            about: 'Backstage green-room hampers, college fest pop-up studios, and creator kits.',
            email: 'marketing@luminabotanics.in',
            instagram: '@luminabotanics',
            website: 'https://luminabotanics.in'
        },
        {
            brandId: 6,
            brandName: 'CineStream Play',
            companyName: 'CineStream Digital Media',
            industry: 'Entertainment & OTT',
            location: 'Chennai',
            activeCampaignsCount: 5,
            about: 'Premiere nights, fan-fest zones, and co-branded live event digital streams.',
            email: 'events@cinestream.tv',
            instagram: '@cinestream.tv',
            website: 'https://cinestream.tv'
        }
    ];

    root.innerHTML = `
        <div class="panel-card">
            <div class="panel-header" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
                <div>
                    <h2 style="margin:0;">Brand Companies &amp; Sponsorships</h2>
                    <span class="brand-subtitle">Browse brand companies, or publish your upcoming events seeking 4-tier Brand sponsorships.</span>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;">
                    <button type="button" id="bp-refresh-btn" class="btn-sm btn-secondary">Refresh</button>
                    ${isEventDashboard ? '<button type="button" id="bp-post-sponsor-event-btn" class="btn-sm btn-primary">+ Post Sponsor Event</button>' : ''}
                </div>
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

    function openBrandProfileModal(b) {
        const modal = document.getElementById('org-modal');
        const titleEl = document.getElementById('org-modal-title');
        const bodyEl = document.getElementById('org-modal-body');
        if (!modal || !titleEl || !bodyEl) return;
        titleEl.textContent = `${b.brandName || 'Brand Company'} — Company Profile`;
        bodyEl.innerHTML = `
            <div style="display:grid;gap:10px;">
                <div style="display:flex;align-items:center;gap:12px;">
                    <div style="width:52px;height:52px;border-radius:12px;background:#1e1b4b;color:#fff;display:grid;place-items:center;font-weight:800;font-size:1.1rem;">${esc((b.brandName || 'B').slice(0, 2).toUpperCase())}</div>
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
                    ${b.alreadyRequested
                        ? '<button type="button" class="btn-sm btn-secondary" disabled>Interest Noted ✓</button>'
                        : '<button type="button" id="bp-prof-send-req" class="btn-sm btn-primary">Note Sponsorship Interest</button>'}
                </div>
            </div>
        `;
        modal.hidden = false;
        document.getElementById('bp-prof-close')?.addEventListener('click', () => { modal.hidden = true; });
        document.getElementById('bp-prof-send-req')?.addEventListener('click', () => {
            b.alreadyRequested = true;
            modal.hidden = true;
            showStatus(`Sponsorship interest noted for ${b.brandName} (Static mode).`);
        });
    }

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

    async function loadRegisteredBrands() {
        const box = document.getElementById('bp-brands-list');
        if (!box) return;
        const items = STATIC_BRAND_COMPANIES;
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
    }

    document.getElementById('bp-refresh-btn')?.addEventListener('click', loadRegisteredBrands);
    document.querySelectorAll('[data-view="brand-campaigns"]').forEach(btn => {
        btn.addEventListener('click', () => {
            loadRegisteredBrands();
            if (typeof loadMySponsorEventsAndApps === 'function') loadMySponsorEventsAndApps();
        });
    });
    window.addEventListener('ew:events-sync', (ev) => {
        if (ev?.detail?.view === 'brand-campaigns') {
            loadRegisteredBrands();
            if (typeof loadMySponsorEventsAndApps === 'function') loadMySponsorEventsAndApps();
        }
    });
    loadRegisteredBrands();

    if (window.EWBrandFollow && typeof window.EWBrandFollow.mountBrandVideosShowcase === 'function') {
        if (document.getElementById('org-brand-videos-showcase')) {
            window.EWBrandFollow.mountBrandVideosShowcase('org-brand-videos-showcase', { prioritizeFollowed: false });
        }
        if (document.getElementById('vendor-brand-videos-showcase')) {
            window.EWBrandFollow.mountBrandVideosShowcase('vendor-brand-videos-showcase', { prioritizeFollowed: false });
        }
    }
})();

    } else {
(function () {
    'use strict';

    const root = document.getElementById('brand-pitch-root');
    if (!root) return;

    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
    const inr = (v) => 'â‚¹' + Number(v || 0).toLocaleString('en-IN');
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

    const STATIC_BRAND_COMPANIES = [
        {
            brandId: 1,
            brandName: 'Nova Pulse Beverages',
            companyName: 'Nova Consumer Products Pvt Ltd',
            industry: 'Food & Beverage',
            location: 'Mumbai',
            activeCampaignsCount: 3,
            about: 'Title sponsorships, VIP lounge hydration bars, and live concert sampling booths.',
            email: 'partnerships@novapulse.in',
            instagram: '@novapulse.in',
            website: 'https://novapulse.in'
        },
        {
            brandId: 2,
            brandName: 'Aether Audio & Acoustics',
            companyName: 'Aether Electronics India',
            industry: 'Consumer Tech',
            location: 'Bengaluru',
            activeCampaignsCount: 2,
            about: 'Stage audio experiential zones, creator lounges, and headphone demo pods.',
            email: 'events@aetheraudio.in',
            instagram: '@aetheraudio',
            website: 'https://aetheraudio.in'
        },
        {
            brandId: 3,
            brandName: 'KalaVastra Couture',
            companyName: 'KalaVastra Lifestyle Ltd',
            industry: 'Fashion & Apparel',
            location: 'New Delhi',
            activeCampaignsCount: 4,
            about: 'Red-carpet styling, award night wardrobe partnerships, and influencer gifting suites.',
            email: 'collab@kalavastra.com',
            instagram: '@kalavastra.official',
            website: 'https://kalavastra.com'
        },
        {
            brandId: 4,
            brandName: 'VoltDrive Mobility',
            companyName: 'VoltDrive EV Motors',
            industry: 'Automotive',
            location: 'Pune',
            activeCampaignsCount: 2,
            about: 'VIP fleet shuttles, outdoor festival display pavilions, and test-drive activations.',
            email: 'brand@voltdrive.in',
            instagram: '@voltdrive.ev',
            website: 'https://voltdrive.in'
        },
        {
            brandId: 5,
            brandName: 'Lumina Skincare',
            companyName: 'Lumina Botanics Pvt Ltd',
            industry: 'Beauty & Wellness',
            location: 'Hyderabad',
            activeCampaignsCount: 3,
            about: 'Backstage green-room hampers, college fest pop-up studios, and creator kits.',
            email: 'marketing@luminabotanics.in',
            instagram: '@luminabotanics',
            website: 'https://luminabotanics.in'
        },
        {
            brandId: 6,
            brandName: 'CineStream Play',
            companyName: 'CineStream Digital Media',
            industry: 'Entertainment & OTT',
            location: 'Chennai',
            activeCampaignsCount: 5,
            about: 'Premiere nights, fan-fest zones, and co-branded live event digital streams.',
            email: 'events@cinestream.tv',
            instagram: '@cinestream.tv',
            website: 'https://cinestream.tv'
        }
    ];

    root.innerHTML = `
        <div class="panel-card">
            <div class="panel-header" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
                <div>
<<<<<<< C:\Users\YVS PRASAD\.gemini\antigravity\brain\b4957e9b-3f2c-41ff-a333-1f434768127f\scratch\local_overlap\brand-pitch-bridge.js.ours
                    <h2 style="margin:0;">Brand Sponsorships &amp; Ad Campaigns</h2>
                    <span class="brand-subtitle">Browse open brand campaigns, submit pitches, and track Brand review statuses.</span>
=======
                    <h2 style="margin:0;">Brand Companies &amp; Sponsorships</h2>
                    <span class="brand-subtitle">Browse brand companies, or publish your upcoming events seeking 4-tier Brand sponsorships.</span>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;">
                    <button type="button" id="bp-refresh-btn" class="btn-sm btn-secondary">Refresh</button>
                    ${isEventDashboard ? '<button type="button" id="bp-post-sponsor-event-btn" class="btn-sm btn-primary">+ Post Sponsor Event</button>' : ''}
>>>>>>> C:\Users\YVS PRASAD\.gemini\antigravity\brain\b4957e9b-3f2c-41ff-a333-1f434768127f\scratch\local_overlap\brand-pitch-bridge.js.theirs
                </div>
            </div>
            <div id="bp-status" style="display:none;padding:10px 14px;border-radius:10px;margin:12px 0;font-weight:600;font-size:13px;"></div>
<<<<<<< C:\Users\YVS PRASAD\.gemini\antigravity\brain\b4957e9b-3f2c-41ff-a333-1f434768127f\scratch\local_overlap\brand-pitch-bridge.js.ours
            <div id="bp-pitch-panel" style="display:none;background:#f8fafc;border:1px solid #cbd5e1;border-radius:14px;padding:16px;margin:12px 0;">
                <h3 id="bp-form-title" style="margin:0 0 10px;font-size:15px;">Submit Pitch</h3>
                <form id="bp-pitch-form" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:10px;">
                    <input type="hidden" id="bp-camp-id">
                    <div><label style="font-size:12px;font-weight:600;">Portfolio / Proposal URL</label><input type="url" id="bp-portfolio" placeholder="https://entertainmentworld.in/portfolio" style="width:100%;padding:8px;border-radius:8px;border:1px solid #cbd5e1;"></div>
                    <div><label style="font-size:12px;font-weight:600;">Quote (â‚¹ INR) *</label><input type="number" id="bp-quote" min="0" required style="width:100%;padding:8px;border-radius:8px;border:1px solid #cbd5e1;"></div>
                    <div style="grid-column:1/-1;"><label style="font-size:12px;font-weight:600;">Pitch Message *</label><textarea id="bp-msg" rows="2" required style="width:100%;padding:8px;border-radius:8px;border:1px solid #cbd5e1;"></textarea></div>
                    <div style="grid-column:1/-1;display:flex;gap:8px;">
                        <button type="submit" id="bp-submit-btn" class="btn-sm btn-primary">Send Pitch</button>
                        <button type="button" id="bp-cancel-btn" class="btn-sm btn-secondary">Cancel</button>
                    </div>
                </form>
            </div>
            <div id="bp-list" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(280px,1fr));gap:14px;margin-top:14px;"></div>
        </div>
        <div class="panel-card" style="margin-top:16px;">
            <div class="panel-header"><h3 style="margin:0;">My Submitted Pitches</h3></div>
            <div id="bp-my-pitches" style="overflow-x:auto;margin-top:10px;"></div>
        </div>
=======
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
                                        <label style="font-size:11.5px;">Rate / Value (INR â‚¹)</label>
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
>>>>>>> C:\Users\YVS PRASAD\.gemini\antigravity\brain\b4957e9b-3f2c-41ff-a333-1f434768127f\scratch\local_overlap\brand-pitch-bridge.js.theirs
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

<<<<<<< C:\Users\YVS PRASAD\.gemini\antigravity\brain\b4957e9b-3f2c-41ff-a333-1f434768127f\scratch\local_overlap\brand-pitch-bridge.js.ours
    async function loadMyPitches() {
        const box = document.getElementById('bp-my-pitches');
        if (!box) return;
        box.innerHTML = '<p class="brand-subtitle">Loading submitted pitches...</p>';
        try {
            const res = await fetch('/api/workflow/brand-campaigns/my-pitches', { credentials: 'same-origin' });
            if (!res.ok) throw new Error('Could not load pitches');
            const rows = await res.json();
            if (!rows.length) {
                box.innerHTML = '<p class="brand-subtitle">You have not pitched to any brand campaigns yet.</p>';
                return;
            }
            box.innerHTML = `<table class="data-table">
                <thead><tr><th>Campaign</th><th>Brand</th><th>Quote</th><th>Message</th><th>Status</th></tr></thead>
                <tbody>${rows.map(p => `<tr>
                    <td><strong>${esc(p.campaignTitle || '-')}</strong></td>
                    <td>${esc(p.brandName || '-')}</td>
                    <td>â‚¹${Number(p.quoteInr || 0).toLocaleString('en-IN')}</td>
                    <td>${esc(p.pitchMessage || '-')}</td>
                    <td><span class="pill">${esc(p.status || 'SUBMITTED')}</span></td>
                </tr>`).join('')}</tbody>
            </table>`;
        } catch (err) {
            box.innerHTML = `<p class="brand-subtitle" style="color:#b91c1c;">${esc(err.message)}</p>`;
        }
    }

    async function loadBrandCampaigns() {
        const list = document.getElementById('bp-list');
        if (!list) return;
        list.innerHTML = '<p class="brand-subtitle">Loading brand campaigns...</p>';
        try {
            const res = await fetch('/api/workflow/brand-campaigns', { credentials: 'same-origin' });
            if (!res.ok) throw new Error('Could not load brand campaigns (' + res.status + ')');
            const items = await res.json();
            if (!items.length) {
                list.innerHTML = '<p class="brand-subtitle">No open brand campaigns posted right now.</p>';
            } else {
                list.innerHTML = items.map(c => `
                    <article style="background:#ffffff;border:1px solid #e2e8f0;border-radius:16px;padding:18px;display:flex;flex-direction:column;gap:10px;">
                        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                            <span class="module-tag">${esc(c.shootType || 'Brand Campaign')}</span>
                            <span style="font-size:12px;color:#64748b;">${esc(c.location || 'Remote')}</span>
                        </div>
                        <h3 style="margin:0;font-size:16px;color:#0f172a;">${esc(c.title)}</h3>
                        <div style="font-size:13px;color:#475569;"><strong>${esc(c.brandName)}</strong> &bull; Budget â‚¹${Number(c.budgetPerTalent || 0).toLocaleString('en-IN')}</div>
                        <p style="margin:0;font-size:13px;color:#64748b;line-height:1.5;">${esc(c.brief || '')}</p>
                        ${c.deliverables ? `<div style="font-size:12px;color:#334155;"><strong>Deliverables:</strong> ${esc(c.deliverables)}</div>` : ''}
                        <div style="margin-top:auto;padding-top:6px;">
                            ${c.alreadyPitched
                                ? `<span class="pill">Pitch: ${esc(c.pitchStatus || 'SUBMITTED')}</span>`
                                : `<button type="button" class="btn-sm btn-primary bp-pitch-btn" data-id="${c.id}" data-title="${esc(c.title)}" data-budget="${c.budgetPerTalent || 0}">Apply / Pitch</button>`}
                        </div>
                    </article>
                `).join('');

                list.querySelectorAll('.bp-pitch-btn').forEach(btn => {
                    btn.addEventListener('click', () => {
                        const panel = document.getElementById('bp-pitch-panel');
                        if (!panel) return;
                        document.getElementById('bp-camp-id').value = btn.dataset.id;
                        document.getElementById('bp-form-title').textContent = `Pitch for: ${btn.dataset.title}`;
                        document.getElementById('bp-portfolio').value = 'https://entertainmentworld.in/portfolio';
                        document.getElementById('bp-quote').value = btn.dataset.budget || '25000';
                        document.getElementById('bp-msg').value = `We would love to collaborate on "${btn.dataset.title}".`;
                        panel.style.display = 'block';
                        panel.scrollIntoView({ behavior: 'smooth' });
                    });
                });
            }
        } catch (err) {
            list.innerHTML = `<p class="brand-subtitle">${esc(err.message)}</p>`;
        }
        loadMyPitches();
    }

    document.getElementById('bp-cancel-btn')?.addEventListener('click', () => {
        const panel = document.getElementById('bp-pitch-panel');
        if (panel) panel.style.display = 'none';
    });

    document.getElementById('bp-pitch-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const cid = document.getElementById('bp-camp-id').value;
        const submitBtn = document.getElementById('bp-submit-btn');
        if (submitBtn) submitBtn.disabled = true;
        try {
            const r = await fetch('/api/workflow/brand-campaigns/' + cid + '/pitch', {
                method: 'POST',
                credentials: 'same-origin',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    portfolioUrl: document.getElementById('bp-portfolio').value.trim(),
                    quoteInr: Number(document.getElementById('bp-quote').value || 0),
                    pitchMessage: document.getElementById('bp-msg').value.trim()
                })
            });
            const data = await r.json().catch(() => ({}));
            if (!r.ok) throw new Error(data.message || 'Pitch failed');
            document.getElementById('bp-pitch-panel').style.display = 'none';
            showStatus(data.message || 'Pitch sent to Brand Applicant Inbox!');
            await loadBrandCampaigns();
        } catch (err) {
            showStatus(err.message, true);
        } finally {
            if (submitBtn) submitBtn.disabled = false;
        }
    });

    document.getElementById('bp-refresh-btn')?.addEventListener('click', loadBrandCampaigns);
=======
    function openBrandProfileModal(b) {
        const modal = document.getElementById('org-modal');
        const titleEl = document.getElementById('org-modal-title');
        const bodyEl = document.getElementById('org-modal-body');
        if (!modal || !titleEl || !bodyEl) return;
        titleEl.textContent = `${b.brandName || 'Brand Company'} â€” Company Profile`;
        bodyEl.innerHTML = `
            <div style="display:grid;gap:10px;">
                <div style="display:flex;align-items:center;gap:12px;">
                    <div style="width:52px;height:52px;border-radius:12px;background:#1e1b4b;color:#fff;display:grid;place-items:center;font-weight:800;font-size:1.1rem;">${esc((b.brandName || 'B').slice(0, 2).toUpperCase())}</div>
                    <div>
                        <strong style="font-size:1.05rem;">${esc(b.brandName || 'Brand Company')}</strong>
                        <div class="brand-subtitle">${esc(b.companyName || '')}${b.industry ? ` â€¢ ${esc(b.industry)}` : ''}</div>
                    </div>
                </div>
                <div style="font-size:13px;color:#475569;">ðŸ“ ${esc(b.location || 'India')} â€¢ Open Campaigns: <strong>${Number(b.activeCampaignsCount || 0)}</strong></div>
                ${b.about ? `<p style="margin:0;font-size:13.5px;color:#334155;line-height:1.5;">${esc(b.about)}</p>` : ''}
                ${(b.email || b.website || b.instagram) ? `<div style="font-size:12.5px;color:#475569;">
                    ${b.email ? `âœ‰ ${esc(b.email)} ` : ''}
                    ${b.instagram ? `â€¢ IG: ${esc(b.instagram)} ` : ''}
                    ${b.website ? `â€¢ <a href="${esc(b.website)}" target="_blank" rel="noopener">Website â†—</a>` : ''}
                </div>` : ''}
                <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:8px;">
                    <button type="button" id="bp-prof-close" class="btn-sm btn-secondary">Close</button>
                    ${b.alreadyRequested
                        ? '<button type="button" class="btn-sm btn-secondary" disabled>Interest Noted âœ“</button>'
                        : '<button type="button" id="bp-prof-send-req" class="btn-sm btn-primary">Note Sponsorship Interest</button>'}
                </div>
            </div>
        `;
        modal.hidden = false;
        document.getElementById('bp-prof-close')?.addEventListener('click', () => { modal.hidden = true; });
        document.getElementById('bp-prof-send-req')?.addEventListener('click', () => {
            b.alreadyRequested = true;
            modal.hidden = true;
            showStatus(`Sponsorship interest noted for ${b.brandName} (Static mode).`);
        });
    }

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

    async function loadRegisteredBrands() {
        const box = document.getElementById('bp-brands-list');
        if (!box) return;
        const items = STATIC_BRAND_COMPANIES;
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
    }

    document.getElementById('bp-refresh-btn')?.addEventListener('click', loadRegisteredBrands);
>>>>>>> C:\Users\YVS PRASAD\.gemini\antigravity\brain\b4957e9b-3f2c-41ff-a333-1f434768127f\scratch\local_overlap\brand-pitch-bridge.js.theirs
    document.querySelectorAll('[data-view="brand-campaigns"]').forEach(btn => {
        btn.addEventListener('click', () => {
            loadRegisteredBrands();
            if (typeof loadMySponsorEventsAndApps === 'function') loadMySponsorEventsAndApps();
        });
    });
    window.addEventListener('ew:events-sync', (ev) => {
        if (ev?.detail?.view === 'brand-campaigns') {
            loadRegisteredBrands();
            if (typeof loadMySponsorEventsAndApps === 'function') loadMySponsorEventsAndApps();
        }
    });
    loadRegisteredBrands();

    if (window.EWBrandFollow && typeof window.EWBrandFollow.mountBrandVideosShowcase === 'function') {
        if (document.getElementById('org-brand-videos-showcase')) {
            window.EWBrandFollow.mountBrandVideosShowcase('org-brand-videos-showcase', { prioritizeFollowed: false });
        }
        if (document.getElementById('vendor-brand-videos-showcase')) {
            window.EWBrandFollow.mountBrandVideosShowcase('vendor-brand-videos-showcase', { prioritizeFollowed: false });
        }
    }
})();

    }
})();
