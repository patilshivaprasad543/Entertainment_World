(() => {
    'use strict';

    const root = document.getElementById('brand-pitch-root');
    if (!root) return;

    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
    const isEventDashboard = window.location.pathname.includes('events') || Boolean(document.getElementById('org-brand-videos-showcase'));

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
                    <h2 style="margin:0;">Brand Companies &amp; Promotional Network</h2>
                    <span class="brand-subtitle">${isEventDashboard
                        ? 'Explore Brand partners or open Sponsorship Opportunities to publish 4-tier event sponsorships and manage incoming Brand Collaborate requests.'
                        : 'Browse Brand partners and follow their promotional video campaigns.'}</span>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;">
                    <button type="button" id="bp-refresh-btn" class="btn-sm btn-secondary">Refresh</button>
                    ${isEventDashboard ? '<button type="button" id="bp-open-spn-opps-btn" class="btn-sm btn-primary">Open Sponsorship Opportunities &amp; Brand Collaborations &rarr;</button>' : ''}
                </div>
            </div>
            <div id="bp-status" style="display:none;padding:10px 14px;border-radius:10px;margin:12px 0;font-weight:600;font-size:13px;"></div>
            <div id="bp-brands-list" style="display:grid;grid-template-columns:repeat(auto-fill,minmax(260px,1fr));gap:14px;margin-top:14px;"></div>
        </div>
    `;

    function showStatus(msg, isErr) {
        const box = document.getElementById('bp-status');
        if (!box) return;
        box.textContent = msg;
        box.style.display = 'block';
        box.style.background = isErr ? '#fee2e2' : '#dcfce7';
        box.style.color = isErr ? '#991b1b' : '#166534';
        clearTimeout(box._t);
        box._t = setTimeout(() => { box.style.display = 'none'; }, 4500);
    }

    function openBrandProfileModal(b) {
        const modal = document.getElementById('org-modal');
        const titleEl = document.getElementById('org-modal-title');
        const bodyEl = document.getElementById('org-modal-body');
        if (!modal || !titleEl || !bodyEl) {
            showStatus(`${b.brandName} (${b.industry || 'Brand Partner'}) • ${b.location || 'India'}${b.email ? ' • ' + b.email : ''}`);
            return;
        }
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
                    ${isEventDashboard ? '<button type="button" id="bp-prof-go-spn" class="btn-sm btn-primary">Publish Sponsorship Opportunity &rarr;</button>' : ''}
                </div>
            </div>
        `;
        modal.hidden = false;
        document.getElementById('bp-prof-close')?.addEventListener('click', () => { modal.hidden = true; });
        document.getElementById('bp-prof-go-spn')?.addEventListener('click', () => {
            modal.hidden = true;
            document.querySelector('.nav-item[data-view="sponsorship-opportunities"]')?.click();
        });
    }

    function loadRegisteredBrands() {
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
    document.getElementById('bp-open-spn-opps-btn')?.addEventListener('click', () => {
        document.querySelector('.nav-item[data-view="sponsorship-opportunities"]')?.click();
    });
    document.querySelectorAll('[data-view="brand-campaigns"]').forEach(btn => {
        btn.addEventListener('click', loadRegisteredBrands);
    });
    window.addEventListener('ew:events-sync', (ev) => {
        if (ev?.detail?.view === 'brand-campaigns') loadRegisteredBrands();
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
