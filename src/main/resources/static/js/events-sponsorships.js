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

    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');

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
        box._t = setTimeout(() => { box.style.display = 'none'; }, 4500);
    }

    root.innerHTML = `
        <div id="org-spn-toast" style="display:none;padding:10px 14px;border-radius:10px;margin-bottom:14px;font-weight:600;font-size:13px;"></div>
        <div class="panel-card" style="margin-bottom:18px;">
            <div class="panel-header" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
                <div>
                    <h2 style="margin:0;">Publish Sponsorship Opportunity (4-Tier System)</h2>
                    <span class="brand-subtitle">Publish upcoming events seeking Brand sponsors with configurable tiers, INR ₹ rates or Product Barter value, and exact deliverables.</span>
                </div>
                <button type="button" id="org-spn-refresh-btn" class="btn-sm btn-secondary">Refresh All</button>
            </div>
            <form id="org-spn-form" class="form-grid" style="margin-top:14px;">
                <div class="field-group"><label for="spn-title">Event Title *</label><input type="text" id="spn-title" placeholder="e.g., Bengaluru Indie Music & Lifestyle Fest" required></div>
                <div class="field-group"><label for="spn-category">Category *</label>
                    <select id="spn-category" required>
                        <option value="Music & Live Concert">Music &amp; Live Concert</option>
                        <option value="Tech & Startup Expo">Tech &amp; Startup Expo</option>
                        <option value="Fashion & Lifestyle Pop-Up">Fashion &amp; Lifestyle Pop-Up</option>
                        <option value="Film & Cultural Festival">Film &amp; Cultural Festival</option>
                        <option value="Corporate Summit">Corporate Summit</option>
                        <option value="College & Youth Fest">College &amp; Youth Fest</option>
                    </select>
                </div>
                <div class="field-group"><label for="spn-city">City *</label><input type="text" id="spn-city" placeholder="e.g., Bengaluru" required></div>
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
                    <button type="submit" class="btn-sm btn-primary">Publish Sponsorship Opportunity</button>
                </div>
            </form>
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
                    <h2 style="margin:0;">Brand Sponsorship Applications &amp; Execution Tracker</h2>
                    <span class="brand-subtitle">Accept Brand offers, track 50/50 INR milestone payments or Product Barter dispatch, and upload Proof of Sponsorship (LED wall / stage logo / booth photos &amp; videos).</span>
                </div>
            </div>
            <div class="table-wrap" style="margin-top:12px;">
                <table class="data-table">
                    <thead>
                        <tr>
                            <th>Ref Code</th>
                            <th>Brand Partner</th>
                            <th>Event &amp; Dates</th>
                            <th>Tier &amp; Deliverables</th>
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
    `;

    async function loadOpportunities() {
        const box = document.getElementById('org-spn-opps-list');
        if (!box) return;
        try {
            const list = await api('/api/organizer/sponsorships/opportunities');
            if (!list.length) {
                box.innerHTML = '<p class="brand-subtitle">No sponsorship opportunities published yet.</p>';
                return;
            }
            box.innerHTML = list.map(o => `
                <article style="border:1px solid #e2e8f0;border-radius:14px;padding:14px;background:#fff;">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                        <span class="module-tag">${esc(o.opportunityCode)}</span>
                        <span style="font-size:12px;color:#047857;font-weight:700;">${esc(o.status)}</span>
                    </div>
                    <h3 style="margin:8px 0 4px;font-size:15.5px;">${esc(o.eventTitle)}</h3>
                    <div style="font-size:12.5px;color:#475569;">${esc(o.category)} &bull; ${esc(o.city)} &bull; Footfall: ${Number(o.expectedFootfall || 0).toLocaleString('en-IN')}</div>
                    <div style="font-size:12px;color:#64748b;margin-top:3px;">${esc(o.startDate || 'TBD')} to ${esc(o.endDate || 'TBD')}</div>
                    <div style="margin-top:8px;display:flex;flex-wrap:wrap;gap:6px;">
                        ${(o.tiers || []).map(t => `<span style="font-size:11.5px;padding:3px 8px;border-radius:999px;background:#fff1f2;color:#be123c;font-weight:600;">${esc(t.tierName)}: ${inr(t.rateInr)}</span>`).join('')}
                    </div>
                </article>
            `).join('');
        } catch (err) {
            box.innerHTML = `<p class="brand-subtitle">${esc(err.message)}</p>`;
        }
    }

    async function loadApplications() {
        const tbody = document.getElementById('org-spn-apps-tbody');
        if (!tbody) return;
        try {
            const rows = await api('/api/organizer/sponsorships/applications');
            if (!rows.length) {
                tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;color:#64748b;">No Brand sponsorship applications received yet.</td></tr>';
                return;
            }
            tbody.innerHTML = rows.map(a => {
                const isBarter = a.selectedTier === 'Product Barter';
                const proofs = Array.isArray(a.proofFiles) ? a.proofFiles : [];
                const videos = Array.isArray(a.attachedPromoVideos) ? a.attachedPromoVideos : [];
                let actions = '';
                if (a.status === 'APPLIED') {
                    actions = `
                        <button type="button" class="btn-sm btn-primary org-spn-accept" data-ref="${esc(a.referenceCode)}">Accept</button>
                        <button type="button" class="btn-sm btn-secondary org-spn-decline" data-ref="${esc(a.referenceCode)}">Decline</button>
                    `;
                } else if (a.status === 'ADVANCE_PAID' || a.status === 'DISPATCH_CONFIRMED' || a.status === 'PROOF_UPLOADED') {
                    actions = `<button type="button" class="btn-sm btn-primary org-spn-proof" data-ref="${esc(a.referenceCode)}" data-brand="${esc(a.brand_company_name)}" data-event="${esc(a.eventTitle)}">Upload Proof</button>`;
                } else {
                    actions = `<span style="font-size:12px;color:#64748b;">${esc(a.status)}</span>`;
                }

                return `
                    <tr>
                        <td><strong>${esc(a.referenceCode)}</strong><div style="font-size:11px;color:#64748b;">${esc(a.status)}</div></td>
                        <td>
                            <strong>${esc(a.brand_company_name)}</strong>
                            <div style="font-size:11.5px;color:#64748b;">${esc(a.brand_email)}</div>
                            ${videos.length ? `<div style="font-size:11px;color:#be123c;">${videos.length} Promo Video(s) attached</div>` : ''}
                        </td>
                        <td>
                            <div>${esc(a.eventTitle)}</div>
                            <div style="font-size:11.5px;color:#64748b;">${esc(a.eventStartDate || '')} ${a.eventEndDate ? '→ ' + esc(a.eventEndDate) : ''}</div>
                        </td>
                        <td>
                            <strong>${esc(a.selectedTier)}</strong> (${inr(a.tierRateInr)})
                            <div style="font-size:11.5px;color:#475569;max-width:220px;">${esc(a.tierDeliverables || '')}</div>
                        </td>
                        <td>
                            <div><strong>${esc(a.paymentStatus)}</strong></div>
                            ${isBarter
                                ? (a.barterTrackingNumber ? `<div style="font-size:11px;color:#475569;">Tracking: ${esc(a.barterTrackingNumber)}</div>` : '')
                                : `<div style="font-size:11px;color:#475569;">Adv: ${inr(a.advancePaidInr)} / Bal: ${inr(a.balancePaidInr)}</div>`}
                        </td>
                        <td>
                            ${proofs.length
                                ? proofs.map(p => `<a href="${esc(p.fileUrl)}" target="_blank" style="display:block;font-size:11.5px;color:#be123c;">${esc(p.fileName || 'View Proof')}</a>`).join('')
                                : '<span style="font-size:12px;color:#94a3b8;">Pending</span>'}
                        </td>
                        <td>${a.rating ? `${a.rating} ★` : '—'}</td>
                        <td style="display:flex;gap:6px;flex-wrap:wrap;">${actions}</td>
                    </tr>
                `;
            }).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="8" style="color:#b91c1c;">${esc(err.message)}</td></tr>`;
        }
    }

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
                    expectedFootfall: Number(document.getElementById('spn-footfall').value || 1000),
                    startDate: document.getElementById('spn-start').value,
                    endDate: document.getElementById('spn-end').value,
                    description: document.getElementById('spn-desc').value.trim(),
                    tiers
                })
            });
            showToast(`Published Sponsorship Opportunity ${created.opportunityCode}!`);
            document.getElementById('org-spn-form').reset();
            await loadOpportunities();
        } catch (err) {
            showToast(err.message, true);
        }
    });

    root.addEventListener('click', async (e) => {
        const acceptBtn = e.target.closest('.org-spn-accept');
        if (acceptBtn) {
            try {
                await api(`/api/organizer/sponsorships/applications/${encodeURIComponent(acceptBtn.dataset.ref)}/accept`, { method: 'POST' });
                showToast(`Accepted ${acceptBtn.dataset.ref}! Brand notified for payment / dispatch.`);
                await loadApplications();
            } catch (err) { showToast(err.message, true); }
            return;
        }
        const declineBtn = e.target.closest('.org-spn-decline');
        if (declineBtn) {
            try {
                await api(`/api/organizer/sponsorships/applications/${encodeURIComponent(declineBtn.dataset.ref)}/decline`, { method: 'POST' });
                showToast(`Declined ${declineBtn.dataset.ref}.`);
                await loadApplications();
            } catch (err) { showToast(err.message, true); }
            return;
        }
        const proofBtn = e.target.closest('.org-spn-proof');
        if (proofBtn) {
            document.getElementById('org-proof-ref').value = proofBtn.dataset.ref;
            document.getElementById('org-proof-meta').textContent = `${proofBtn.dataset.ref} — ${proofBtn.dataset.brand} (${proofBtn.dataset.event})`;
            document.getElementById('org-proof-modal').hidden = false;
        }
    });

    document.getElementById('org-proof-close')?.addEventListener('click', () => {
        document.getElementById('org-proof-modal').hidden = true;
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
            await loadApplications();
        } catch (err) {
            showToast(err.message, true);
        }
    });

    document.getElementById('org-spn-refresh-btn')?.addEventListener('click', () => {
        loadOpportunities();
        loadApplications();
    });

    loadOpportunities();
    loadApplications();
})();
