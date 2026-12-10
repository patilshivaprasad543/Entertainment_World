(function () {
    'use strict';

    const root = document.getElementById('brand-pitch-root');
    if (!root) return;

    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;').replace(/'/g, '&#39;');

    root.innerHTML = `
        <div class="panel-card">
            <div class="panel-header">
                <h2 style="margin:0;">Brand Companies</h2>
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

    document.querySelectorAll('[data-view="brand-campaigns"]').forEach(btn => {
        btn.addEventListener('click', loadRegisteredBrands);
    });
    window.addEventListener('ew:events-sync', (ev) => {
        if (ev?.detail?.view === 'brand-campaigns') loadRegisteredBrands();
    });
    loadRegisteredBrands();
})();
