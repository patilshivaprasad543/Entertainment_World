(function () {
    'use strict';

    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;').replace(/'/g, '&#39;');

    async function api(url, opts) {
        const jwt = sessionStorage.getItem('ew_brand_jwt');
        const headers = Object.assign(
            { 'Content-Type': 'application/json' },
            jwt ? { Authorization: 'Bearer ' + jwt } : {},
            (opts && opts.headers) || {}
        );
        const res = await fetch(url, Object.assign({ credentials: 'same-origin' }, opts || {}, { headers }));
        const text = await res.text();
        let data = null;
        try { data = text ? JSON.parse(text) : null; } catch (_) { data = text; }
        if (!res.ok) throw new Error((data && (data.message || data.error || data.detail)) || ('Request failed (' + res.status + ')'));
        return data;
    }

    let currentBrandId = 1;
    let cachedCreators = [];
    let cachedRequests = [];
    let selectedCreator = null;

    function injectBrandPromoStyles() {
        if (document.getElementById('ew-bp-modal-styles')) return;
        const st = document.createElement('style');
        st.id = 'ew-bp-modal-styles';
        st.textContent = `
            #bp-send-panel {
                position: fixed;
                inset: 0;
                z-index: 9995;
                background: rgba(15, 23, 42, 0.62);
                backdrop-filter: blur(5px);
                display: none;
                align-items: center;
                justify-content: center;
                padding: 20px;
                overflow-y: auto;
            }
            #bp-send-panel .bp-modal-card {
                width: min(100%, 660px);
                margin: auto;
                max-height: 92vh;
                overflow-y: auto;
                background: #ffffff;
                color: #0f172a;
                border-radius: 18px;
                border: 1px solid rgba(15, 23, 42, 0.1);
                box-shadow: 0 28px 70px rgba(15, 23, 42, 0.32), 0 8px 24px rgba(190, 18, 60, 0.12);
                animation: bpModalPop 0.18s ease-out;
            }
            @keyframes bpModalPop {
                from { opacity: 0; transform: translateY(10px) scale(0.98); }
                to { opacity: 1; transform: translateY(0) scale(1); }
            }
            #bp-send-panel .bp-modal-head {
                display: flex;
                justify-content: space-between;
                align-items: flex-start;
                gap: 12px;
                padding: 18px 22px;
                background: linear-gradient(135deg, #fff1f2 0%, #f8fafc 100%);
                border-bottom: 1px solid #e2e8f0;
                border-radius: 18px 18px 0 0;
            }
            #bp-send-panel .bp-modal-eyebrow {
                font-size: 10.5px;
                font-weight: 800;
                letter-spacing: 0.14em;
                text-transform: uppercase;
                color: #be123c;
                margin-bottom: 4px;
            }
            #bp-send-panel .bp-modal-close {
                width: 34px;
                height: 34px;
                border-radius: 10px;
                border: 1px solid #e2e8f0;
                background: #ffffff;
                color: #475569;
                font-size: 18px;
                line-height: 1;
                cursor: pointer;
                display: grid;
                place-items: center;
                flex-shrink: 0;
                transition: background 0.15s, color 0.15s;
            }
            #bp-send-panel .bp-modal-close:hover {
                background: #ffe4e6;
                color: #be123c;
                border-color: #fecdd3;
            }
            #bp-send-panel .bp-modal-body {
                padding: 20px 22px;
                display: grid;
                grid-template-columns: repeat(auto-fit, minmax(230px, 1fr));
                gap: 14px;
            }
            #bp-send-panel .bp-field {
                display: flex;
                flex-direction: column;
                gap: 6px;
                font-size: 12.5px;
                font-weight: 700;
                color: #334155;
            }
            #bp-send-panel .bp-field.full {
                grid-column: 1 / -1;
            }
            #bp-send-panel .bp-field input,
            #bp-send-panel .bp-field select,
            #bp-send-panel .bp-field textarea {
                width: 100%;
                box-sizing: border-box;
                padding: 10px 12px;
                border: 1px solid #cbd5e1;
                border-radius: 10px;
                background: #f8fafc;
                color: #0f172a;
                font-size: 13.5px;
                font-weight: 500;
                font-family: inherit;
                outline: none;
                transition: border-color 0.15s, background 0.15s, box-shadow 0.15s;
            }
            #bp-send-panel .bp-field input:focus,
            #bp-send-panel .bp-field select:focus,
            #bp-send-panel .bp-field textarea:focus {
                background: #ffffff;
                border-color: #be123c;
                box-shadow: 0 0 0 3px rgba(190, 18, 60, 0.12);
            }
            #bp-send-panel .bp-modal-foot {
                grid-column: 1 / -1;
                display: flex;
                align-items: center;
                justify-content: flex-end;
                gap: 10px;
                padding-top: 12px;
                margin-top: 4px;
                border-top: 1px solid #e2e8f0;
            }
            #bp-target-label {
                display: inline-block;
                margin-top: 6px;
                padding: 3px 10px;
                border-radius: 999px;
                background: #ffffff;
                border: 1px solid #fecdd3;
                color: #9f1239;
                font-size: 12px;
                font-weight: 700;
            }
        `;
        document.head.appendChild(st);
    }

    async function render(brandId) {
        injectBrandPromoStyles();
        if (brandId) currentBrandId = Number(brandId);
        const root = document.getElementById('brand-promotions-root');
        if (!root) return;

        root.innerHTML = `
            <div class="card" style="margin-bottom:16px;">
                <div class="card-top">
                    <div>
                        <div class="eyebrow">CREATOR &amp; INFLUENCER CAMPAIGNS</div>
                        <h2 style="margin:4px 0 0;">Brand Promotions</h2>
                        <p class="muted" style="margin:4px 0 0;">Send promotion requests to influencers &amp; professionals, fund Razorpay escrow, review drafts, and release payouts.</p>
                    </div>
                    <button type="button" id="bp-refresh-all" class="button secondary">↻ Refresh</button>
                </div>
            </div>

            <div class="card" style="margin-bottom:16px;">
                <h3 style="margin-top:0;">1. Discover Influencers &amp; Professionals</h3>
                <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(170px,1fr));gap:10px;margin-bottom:12px;">
                    <input id="bp-q" type="search" placeholder="Search name, niche, city...">
                    <select id="bp-type">
                        <option value="ALL">All Creators (Influencers &amp; Professionals)</option>
                        <option value="INFLUENCER">Influencers Only</option>
                        <option value="PROFESSIONAL">Professionals Only</option>
                    </select>
                    <select id="bp-tier">
                        <option value="ALL">All Follower Tiers</option>
                        <option value="MEGA">Mega (1M+)</option>
                        <option value="MACRO">Macro (100K+)</option>
                        <option value="MICRO">Micro (10K+)</option>
                        <option value="NANO">Nano (&lt;10K)</option>
                    </select>
                    <input id="bp-lang" type="text" placeholder="Language (Hindi, English...)">
                    <button type="button" id="bp-search-btn" class="button">Search Creators</button>
                </div>
                <div id="bp-creators-grid" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:12px;"></div>
            </div>

            <div id="bp-send-panel" role="dialog" aria-modal="true" aria-labelledby="bp-modal-title">
                <div class="bp-modal-card">
                    <div class="bp-modal-head">
                        <div>
                            <div class="bp-modal-eyebrow">BRAND PROMOTION INVITE</div>
                            <h3 id="bp-modal-title" style="margin:0;font-size:19px;font-weight:800;color:#0f172a;">Send Brand Promotion Request</h3>
                            <div id="bp-target-label"></div>
                        </div>
                        <button type="button" id="bp-cancel-send" class="bp-modal-close" aria-label="Close">&times;</button>
                    </div>
                    <form id="bp-send-form" class="bp-modal-body">
                        <label class="bp-field">Campaign / Product Title *
                            <input id="bp-title" type="text" required placeholder="e.g., Summer Skincare Launch">
                        </label>
                        <label class="bp-field">Deliverables *
                            <input id="bp-deliv" type="text" required value="Instagram Reel + 2 Stories">
                        </label>
                        <label class="bp-field">Offer Type
                            <select id="bp-offer-type">
                                <option value="FIXED_PAID">Fixed Paid</option>
                                <option value="BARTER_PREMIERE">Barter / Product Gift</option>
                                <option value="PAID_AFFILIATE">Paid + Affiliate</option>
                            </select>
                        </label>
                        <label class="bp-field">Offer Amount (INR)
                            <input id="bp-amount" type="number" min="0" step="1" value="15000">
                        </label>
                        <label class="bp-field">Target Language
                            <input id="bp-target-lang" type="text" placeholder="Hindi / English">
                        </label>
                        <label class="bp-field">Mandatory Hashtags
                            <input id="bp-hashtags" type="text" placeholder="#BrandLaunch #Ad">
                        </label>
                        <label class="bp-field">Contract Expiry Date
                            <input id="bp-expiry" type="date">
                        </label>
                        <label class="bp-field full">Media Kit / Product Link
                            <input id="bp-media-url" type="url" placeholder="https://...">
                        </label>
                        <label class="bp-field full">Campaign Brief &amp; Talking Points
                            <textarea id="bp-brief" rows="3" placeholder="Key product highlights, CTA, dos &amp; don'ts..."></textarea>
                        </label>
                        <div class="bp-modal-foot">
                            <span id="bp-send-msg" class="muted" style="margin-right:auto;font-size:12.5px;font-weight:600;"></span>
                            <button type="button" id="bp-cancel-send-2" class="button secondary">Cancel</button>
                            <button type="submit" id="bp-submit-req" class="button">Send Promotion Request</button>
                        </div>
                    </form>
                </div>
            </div>

            <div class="card">
                <h3 style="margin-top:0;">2. Sent Brand Promotion Requests &amp; Escrow Payouts</h3>
                <div id="bp-requests-list" style="display:grid;gap:12px;"></div>
            </div>
        `;

        const closeSendModal = () => {
            selectedCreator = null;
            const p = document.getElementById('bp-send-panel');
            if (p) p.style.display = 'none';
        };
        document.getElementById('bp-refresh-all')?.addEventListener('click', () => loadData());
        document.getElementById('bp-search-btn')?.addEventListener('click', () => loadCreators());
        document.getElementById('bp-cancel-send')?.addEventListener('click', closeSendModal);
        document.getElementById('bp-cancel-send-2')?.addEventListener('click', closeSendModal);
        document.getElementById('bp-send-panel')?.addEventListener('click', (e) => {
            if (e.target && e.target.id === 'bp-send-panel') closeSendModal();
        });
        document.getElementById('bp-send-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!selectedCreator) return;
            const btn = document.getElementById('bp-submit-req');
            const msg = document.getElementById('bp-send-msg');
            btn.disabled = true;
            msg.textContent = 'Sending...';
            try {
                await api(`/api/v1/brand/${currentBrandId}/promotions/requests`, {
                    method: 'POST',
                    body: JSON.stringify({
                        influencerId: selectedCreator.influencerId,
                        talentProfileId: selectedCreator.talentProfileId,
                        campaignTitle: document.getElementById('bp-title').value.trim(),
                        deliverables: document.getElementById('bp-deliv').value.trim(),
                        offerType: document.getElementById('bp-offer-type').value,
                        offerAmount: Number(document.getElementById('bp-amount').value || 0),
                        targetLanguage: document.getElementById('bp-target-lang').value.trim(),
                        mandatoryHashtags: document.getElementById('bp-hashtags').value.trim(),
                        mediaKitUrl: document.getElementById('bp-media-url').value.trim(),
                        contractExpiryDate: document.getElementById('bp-expiry').value || '',
                        customBrief: document.getElementById('bp-brief').value.trim()
                    })
                });
                msg.textContent = 'Promotion request sent!';
                closeSendModal();
                await loadRequests();
            } catch (err) {
                msg.textContent = err.message || 'Could not send request.';
            } finally {
                btn.disabled = false;
            }
        });

        await loadData();
    }

    async function loadData() {
        await Promise.all([loadCreators(), loadRequests()]);
    }

    async function loadCreators() {
        const box = document.getElementById('bp-creators-grid');
        if (!box) return;
        box.innerHTML = '<div class="empty">Loading creators...</div>';
        const params = new URLSearchParams();
        const q = document.getElementById('bp-q')?.value.trim() || '';
        const professionalType = document.getElementById('bp-type')?.value || 'ALL';
        const followerTier = document.getElementById('bp-tier')?.value || 'ALL';
        const language = document.getElementById('bp-lang')?.value.trim() || '';
        if (q) params.set('q', q);
        if (professionalType !== 'ALL') params.set('professionalType', professionalType);
        if (followerTier !== 'ALL') params.set('followerTier', followerTier);
        if (language) params.set('language', language);
        try {
            cachedCreators = await api(`/api/v1/brand/${currentBrandId}/promotions/creators?${params.toString()}`);
            box.innerHTML = cachedCreators.length ? cachedCreators.map((c, idx) => `
                <article class="card" style="margin:0;">
                    <div class="card-top">
                        <div>
                            <h4 style="margin:0;">${esc(c.fullName)}</h4>
                            <div class="muted" style="font-size:12px;">${esc(c.category)} • ${esc(c.city)}</div>
                        </div>
                        <span class="badge">${esc(c.professionalType)}</span>
                    </div>
                    <p class="sub" style="margin:8px 0;font-size:12.5px;">
                        ${esc(c.followerTier)} (${Number(c.followerCount || 0).toLocaleString('en-IN')} followers) • Eng ${esc(c.engagementRate)}% • Base ₹${Number(c.baseRate || 0).toLocaleString('en-IN')}
                    </p>
                    <button type="button" class="button bp-open-send" data-idx="${idx}">Send Promotion Request</button>
                </article>
            `).join('') : '<div class="empty">No creators matched your filters.</div>';
            box.querySelectorAll('.bp-open-send').forEach((b) => b.addEventListener('click', () => {
                selectedCreator = cachedCreators[Number(b.dataset.idx)];
                if (!selectedCreator) return;
                document.getElementById('bp-target-label').textContent = `To: ${selectedCreator.fullName} (${selectedCreator.category})`;
                document.getElementById('bp-amount').value = Number(selectedCreator.baseRate || 15000);
                document.getElementById('bp-send-msg').textContent = '';
                const panel = document.getElementById('bp-send-panel');
                panel.style.display = 'flex';
                document.getElementById('bp-title')?.focus();
            }));
        } catch (err) {
            box.innerHTML = `<div class="empty">${esc(err.message)}</div>`;
        }
    }

    async function loadRequests() {
        const box = document.getElementById('bp-requests-list');
        if (!box) return;
        box.innerHTML = '<div class="empty">Loading sent promotion requests...</div>';
        try {
            cachedRequests = await api(`/api/v1/brand/${currentBrandId}/promotions/requests`);
            box.innerHTML = cachedRequests.length ? cachedRequests.map((r) => `
                <article class="card" style="margin:0;${r.isBoosted ? 'border:2px solid #f59e0b;background:#fffbeb;' : ''}">
                    <div class="card-top">
                        <div>
                            <h4 style="margin:0;">${esc(r.campaignTitle)} — ${esc(r.influencerName)}</h4>
                            <div class="muted" style="font-size:12px;">${esc(r.requestCode)} • ${esc(r.deliverables)} • Offer: ₹${Number(r.offerAmount || 0).toLocaleString('en-IN')} (${esc(r.offerType)})</div>
                        </div>
                        <div style="display:flex;gap:6px;flex-wrap:wrap;">
                            ${r.isBoosted ? '<span class="badge" style="background:#f59e0b;color:#fff;">★ BOOSTED</span>' : ''}
                            <span class="badge">${esc(r.status)}</span>
                            <span class="badge">${esc(r.paymentStatus)}</span>
                        </div>
                    </div>
                    ${r.draftUrl ? `<p style="font-size:12.5px;margin:6px 0 0;"><strong>Draft Link:</strong> <a href="${esc(r.draftUrl)}" target="_blank" rel="noopener noreferrer">${esc(r.draftUrl)} ↗</a></p>` : ''}
                    ${r.livePostUrl ? `<p style="font-size:12.5px;margin:4px 0 0;"><strong>Live Post:</strong> <a href="${esc(r.livePostUrl)}" target="_blank" rel="noopener noreferrer">${esc(r.livePostUrl)} ↗</a> (Reach: ${Number(r.postReachViews || 0).toLocaleString('en-IN')})</p>` : ''}
                    ${r.razorpayPaymentId ? `<p class="muted" style="font-size:12px;margin:4px 0 0;">Razorpay Payment ID: ${esc(r.razorpayPaymentId)}</p>` : ''}
                    <div class="card-actions" style="margin-top:10px;">
                        ${r.paymentStatus === 'UNPAID' && Number(r.offerAmount || 0) > 0 && r.offerType !== 'BARTER_PREMIERE'
                            ? `<button type="button" class="button bp-escrow-btn" data-id="${r.id}" data-amt="${r.offerAmount}" data-title="${esc(r.campaignTitle)}">Fund Escrow (₹${Number(r.offerAmount).toLocaleString('en-IN')})</button>` : ''}
                        ${!r.isBoosted ? `<button type="button" class="button secondary bp-boost-btn" data-id="${r.id}" data-title="${esc(r.campaignTitle)}">★ Boost Urgent (₹999)</button>` : ''}
                        ${['DRAFT_SUBMITTED', 'ACCEPTED'].includes(r.status) ? `<button type="button" class="button secondary bp-rev-btn" data-id="${r.id}">Request Revision</button>` : ''}
                        ${['DRAFT_SUBMITTED', 'ACCEPTED', 'CHANGES_REQUESTED'].includes(r.status) ? `<button type="button" class="button bp-rel-btn" data-id="${r.id}">Approve &amp; Release Payment</button>` : ''}
                        ${r.status === 'APPROVED_LIVE' ? `<button type="button" class="button secondary bp-comp-btn" data-id="${r.id}">Log Reach &amp; Complete</button>` : ''}
                    </div>
                </article>
            `).join('') : '<div class="empty">No brand promotion requests sent yet.</div>';

            box.querySelectorAll('.bp-escrow-btn').forEach((b) => b.addEventListener('click', async () => {
                if (!window.EWRazorpay) { alert('Razorpay Checkout is not loaded.'); return; }
                try {
                    await window.EWRazorpay.checkout({
                        amount: Number(b.dataset.amt),
                        currency: 'INR',
                        receipt: `brand_promo_escrow_${b.dataset.id}`,
                        description: `Brand Promotion Escrow — ${b.dataset.title}`,
                        buttonEl: b,
                        metadata: { moduleType: 'BRAND_PROMO_ESCROW', brandId: currentBrandId, requestId: Number(b.dataset.id) }
                    });
                    await loadRequests();
                } catch (e) { if (!e?.cancelled) alert(e.message); }
            }));

            box.querySelectorAll('.bp-boost-btn').forEach((b) => b.addEventListener('click', async () => {
                if (!window.EWRazorpay) { alert('Razorpay Checkout is not loaded.'); return; }
                try {
                    await window.EWRazorpay.checkout({
                        amount: 999,
                        currency: 'INR',
                        receipt: `brand_promo_boost_${b.dataset.id}`,
                        description: `Urgent Featured Brand Promotion — ${b.dataset.title}`,
                        buttonEl: b,
                        metadata: { moduleType: 'BRAND_PROMO_BOOST', brandId: currentBrandId, requestId: Number(b.dataset.id) }
                    });
                    await loadRequests();
                } catch (e) { if (!e?.cancelled) alert(e.message); }
            }));

            box.querySelectorAll('.bp-rev-btn').forEach((b) => b.addEventListener('click', async () => {
                const notes = prompt('Enter revision notes for the creator:', 'Please update hashtags and product CTA.');
                if (notes === null) return;
                try {
                    await api(`/api/v1/brand/${currentBrandId}/promotions/requests/${b.dataset.id}/request-revision`, {
                        method: 'POST',
                        body: JSON.stringify({ revisionNotes: notes })
                    });
                    await loadRequests();
                } catch (e) { alert(e.message); }
            }));

            box.querySelectorAll('.bp-rel-btn').forEach((b) => b.addEventListener('click', async () => {
                try {
                    await api(`/api/v1/brand/${currentBrandId}/promotions/requests/${b.dataset.id}/approve-release`, {
                        method: 'POST',
                        body: JSON.stringify({})
                    });
                    await loadRequests();
                } catch (e) { alert(e.message); }
            }));

            box.querySelectorAll('.bp-comp-btn').forEach((b) => b.addEventListener('click', async () => {
                const reach = Number(prompt('Enter total post reach / views:', '15000') || '0');
                try {
                    await api(`/api/v1/brand/${currentBrandId}/promotions/requests/${b.dataset.id}/complete`, {
                        method: 'POST',
                        body: JSON.stringify({ postReachViews: reach })
                    });
                    await loadRequests();
                } catch (e) { alert(e.message); }
            }));
        } catch (err) {
            box.innerHTML = `<div class="empty">${esc(err.message)}</div>`;
        }
    }

    window.EW_BRAND_PROMOS = { render };
})();
