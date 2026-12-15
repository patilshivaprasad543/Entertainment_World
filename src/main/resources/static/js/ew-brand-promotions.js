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
    let cachedContent = [];
    let activeContentFilter = 'ALL';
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
            .bp-review-grid {
                display: grid;
                grid-template-columns: 35% 1fr;
                gap: 18px;
                align-items: start;
            }
            .bp-review-media {
                width: 100%;
                border-radius: 12px;
                overflow: hidden;
                background: #0f172a;
                border: 1px solid #e2e8f0;
                min-height: 180px;
                display: flex;
                align-items: center;
                justify-content: center;
                color: #94a3b8;
                font-size: 12.5px;
            }
            @media (max-width: 768px) {
                .bp-review-grid {
                    grid-template-columns: 1fr;
                }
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
                        <p class="muted" style="margin:4px 0 0;">Review influencer promotional drafts, approve content, track live posts, release payouts, and send promotion requests.</p>
                    </div>
                    <button type="button" id="bp-refresh-all" class="button secondary">↻ Refresh</button>
                </div>
                <div id="bp-summary-kpis" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(160px,1fr));gap:10px;margin-top:14px;"></div>
            </div>

            <div class="card" style="margin-bottom:16px;">
                <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:12px;">
                    <h3 style="margin:0;">Promotional Content &amp; Draft Reviews</h3>
                    <div id="bp-content-filter-pills" style="display:flex;gap:6px;flex-wrap:wrap;">
                        <button type="button" class="button bp-cf-pill" data-cf="ALL" style="padding:6px 12px;font-size:12px;border-radius:999px;">All</button>
                        <button type="button" class="button secondary bp-cf-pill" data-cf="PENDING_APPROVAL" style="padding:6px 12px;font-size:12px;border-radius:999px;">Pending Approval</button>
                        <button type="button" class="button secondary bp-cf-pill" data-cf="CHANGES_REQUESTED" style="padding:6px 12px;font-size:12px;border-radius:999px;">Changes Requested</button>
                        <button type="button" class="button secondary bp-cf-pill" data-cf="APPROVED" style="padding:6px 12px;font-size:12px;border-radius:999px;">Approved</button>
                        <button type="button" class="button secondary bp-cf-pill" data-cf="SCHEDULED" style="padding:6px 12px;font-size:12px;border-radius:999px;">Scheduled</button>
                        <button type="button" class="button secondary bp-cf-pill" data-cf="PUBLISHED" style="padding:6px 12px;font-size:12px;border-radius:999px;">Published</button>
                        <button type="button" class="button secondary bp-cf-pill" data-cf="COMPLETED" style="padding:6px 12px;font-size:12px;border-radius:999px;">Completed</button>
                    </div>
                </div>
                <div id="bp-content-reviews-list" style="display:grid;gap:14px;"></div>
            </div>

            <div id="bp-feedback-modal" style="display:none;position:fixed;inset:0;z-index:9996;background:rgba(15,23,42,0.62);align-items:center;justify-content:center;padding:16px;">
                <div style="background:#fff;border-radius:16px;width:min(520px,100%);padding:20px;box-shadow:0 24px 60px rgba(15,23,42,.3);">
                    <h3 id="bp-fb-title" style="margin:0 0 10px;">Request Changes</h3>
                    <textarea id="bp-fb-input" rows="4" placeholder="Enter clear revision feedback for the influencer..." style="width:100%;box-sizing:border-box;padding:10px;border:1px solid #cbd5e1;border-radius:10px;font-family:inherit;font-size:13.5px;"></textarea>
                    <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:12px;">
                        <button type="button" id="bp-fb-cancel" class="button secondary">Cancel</button>
                        <button type="button" id="bp-fb-submit" class="button">Submit</button>
                    </div>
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

        document.querySelectorAll('.bp-cf-pill').forEach((pill) => {
            pill.addEventListener('click', () => {
                activeContentFilter = pill.dataset.cf || 'ALL';
                document.querySelectorAll('.bp-cf-pill').forEach((p) => {
                    p.className = (p.dataset.cf === activeContentFilter) ? 'button bp-cf-pill' : 'button secondary bp-cf-pill';
                });
                loadContentReviews();
            });
        });

        await loadData();
    }

    async function loadData() {
        await Promise.all([loadContentSummary(), loadContentReviews(), loadCreators(), loadRequests()]);
    }

    async function loadContentSummary() {
        const box = document.getElementById('bp-summary-kpis');
        if (!box) return;
        try {
            const s = await api(`/api/v1/brand/${currentBrandId}/promotions/content/summary`);
            const items = [
                ['Pending Draft Review', s.pendingDraftReview || 0, '#d97706'],
                ['Changes Requested', s.changesRequested || 0, '#ea580c'],
                ['Approved & Scheduled', s.approvedAndScheduled || 0, '#2563eb'],
                ['Published (Ready for Payout)', s.publishedReadyForPayout || 0, '#059669'],
                ['Completed Campaigns', s.completedCampaigns || 0, '#7c3aed']
            ];
            box.innerHTML = items.map(([label, val, col]) => `
                <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:12px;padding:12px 14px;">
                    <div class="muted" style="font-size:11px;font-weight:700;text-transform:uppercase;">${esc(label)}</div>
                    <div style="font-size:22px;font-weight:800;margin-top:4px;color:${col};">${Number(val)}</div>
                </div>
            `).join('');
        } catch (_) {
            box.innerHTML = '';
        }
    }

    function openFeedbackModal(title, placeholder, onSubmit) {
        const modal = document.getElementById('bp-feedback-modal');
        const inp = document.getElementById('bp-fb-input');
        const titleEl = document.getElementById('bp-fb-title');
        if (!modal || !inp || !titleEl) return;
        titleEl.textContent = title;
        inp.placeholder = placeholder;
        inp.value = '';
        modal.style.display = 'flex';
        inp.focus();
        document.getElementById('bp-fb-cancel').onclick = () => { modal.style.display = 'none'; };
        document.getElementById('bp-fb-submit').onclick = async () => {
            const txt = inp.value.trim();
            if (!txt) { alert('Please enter a message.'); return; }
            modal.style.display = 'none';
            await onSubmit(txt);
        };
    }

    function bpTitleCase(str) {
        return String(str || '').trim().replace(/\S+/g, (w) => w.charAt(0).toUpperCase() + w.slice(1).toLowerCase());
    }

    function fmtReviewDateTime(raw) {
        if (!raw) return '';
        const d = new Date(String(raw).replace(' ', 'T'));
        if (Number.isNaN(d.getTime())) return String(raw).slice(0, 16);
        const datePart = d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
        const timePart = d.toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit', hour12: true });
        return `${datePart} • ${timePart}`;
    }

    async function loadContentReviews() {
        const box = document.getElementById('bp-content-reviews-list');
        if (!box) return;
        box.innerHTML = '<div class="empty">Loading promotional content submissions...</div>';
        try {
            cachedContent = await api(`/api/v1/brand/${currentBrandId}/promotions/content?status=${encodeURIComponent(activeContentFilter)}`);
            if (!cachedContent.length) {
                box.innerHTML = '<div class="empty">No influencer promotional submissions match this filter.</div>';
                return;
            }
            box.innerHTML = cachedContent.map((p) => {
                const plats = Array.isArray(p.enabledPlatforms) ? p.enabledPlatforms : [];
                const platObj = (p.platforms && typeof p.platforms === 'object') ? p.platforms : {};
                const titleText = bpTitleCase(p.title || 'Untitled Promotion');
                const creatorText = bpTitleCase(p.influencerName || 'Influencer');
                const mediaHtml = p.mediaUrl
                    ? (p.mediaType === 'IMAGE'
                        ? `<img src="${esc(p.mediaUrl)}" alt="${esc(titleText)}" style="width:100%;max-height:260px;object-fit:cover;display:block;">`
                        : `<video src="${esc(p.mediaUrl)}" controls style="width:100%;max-height:260px;display:block;background:#0f172a;"></video>`)
                    : '<span>No media preview</span>';
                const schedStr = p.scheduledAt ? fmtReviewDateTime(p.scheduledAt) : '';
                const stUpper = String(p.status || '').toUpperCase();
                const isPending = stUpper === 'PENDING_APPROVAL';
                const isApprovedOrScheduled = stUpper === 'APPROVED' || stUpper === 'SCHEDULED';
                const isPublished = stUpper === 'PUBLISHED';
                const isCompleted = stUpper === 'COMPLETED';

                const platformLinksHtml = plats.map((pl) => {
                    const key = pl.toLowerCase();
                    const cfg = platObj[key] || {};
                    const url = cfg.postUrl || cfg.videoUrl || '';
                    const detail = cfg.handle || cfg.channelName || cfg.pageName || '';
                    const label = pl.charAt(0) + pl.slice(1).toLowerCase() + (detail ? ` (${detail})` : '');
                    return url
                        ? `<a href="${esc(url)}" target="_blank" rel="noopener noreferrer" class="tag" style="background:#eff6ff;color:#1d4ed8;text-decoration:none;font-weight:700;">${esc(label)} ↗</a>`
                        : `<span class="tag" style="background:#eff6ff;color:#1d4ed8;">${esc(label)}</span>`;
                }).join('');

                const hist = Array.isArray(p.history) ? p.history : [];
                const historyHtml = hist.length ? `
                    <div style="margin-top:8px;padding:8px 10px;background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;font-size:12px;max-height:110px;overflow-y:auto;">
                        <div style="font-weight:800;color:#475569;font-size:11px;text-transform:uppercase;margin-bottom:4px;">Approval History</div>
                        ${hist.slice().reverse().slice(0, 4).map((h) => `
                            <div style="display:flex;justify-content:space-between;gap:8px;padding:3px 0;border-top:1px solid #f1f5f9;">
                                <span><strong>${esc(String(h.status || '').replaceAll('_', ' '))}</strong> — ${esc(h.note || '')}</span>
                                <span class="muted" style="white-space:nowrap;font-size:11px;">${esc(fmtReviewDateTime(h.timestamp))}</span>
                            </div>
                        `).join('')}
                    </div>
                ` : '';

                return `
                    <article class="card" style="margin:0;border:1px solid #e2e8f0;">
                        <div class="bp-review-grid">
                            <div class="bp-review-media">${mediaHtml}</div>
                            <div style="min-width:0;">
                                <div class="card-top" style="gap:10px;align-items:flex-start;">
                                    <div style="min-width:0;">
                                        <h4 style="margin:0;font-size:16px;">${esc(titleText)}</h4>
                                        <div class="muted" style="font-size:12.5px;margin-top:3px;">
                                            <strong>${esc(creatorText)}</strong>${p.influencerHandle ? ' (' + esc(p.influencerHandle) + ')' : ''}
                                            · ${esc(p.campaignName || 'Brand Campaign')}
                                            ${schedStr ? ` · Scheduled: <b>${esc(schedStr)}</b>` : ''}
                                        </div>
                                    </div>
                                    <span class="badge" style="white-space:nowrap;flex-shrink:0;">${esc(String(p.status || '').replaceAll('_', ' '))}</span>
                                </div>
                                <div style="display:flex;gap:6px;flex-wrap:wrap;margin:8px 0;">
                                    <span class="tag">${esc(p.category || 'Brand Reel')}</span>
                                    ${platformLinksHtml}
                                </div>
                                ${p.caption ? `<p class="sub" style="margin:6px 0 2px;font-size:13px;"><strong>Caption:</strong> ${esc(p.caption)}</p>` : ''}
                                ${p.hashtags ? `<p style="margin:2px 0 6px;font-size:12.5px;color:#1d4ed8;">${esc(p.hashtags)}</p>` : ''}
                                ${p.brandFeedback ? `<div style="padding:8px 10px;background:#fff7ed;border:1px solid #fed7aa;border-radius:8px;font-size:12.5px;margin-top:6px;"><strong>Revision / Feedback:</strong> ${esc(p.brandFeedback)}</div>` : ''}
                                ${(isPublished || isCompleted) ? `
                                    <div style="margin-top:8px;padding:9px 12px;background:#f0fdf4;border:1px solid #bbf7d0;border-radius:10px;font-size:12.5px;">
                                        ${p.livePostUrl ? `<div style="margin-bottom:4px;"><strong>Live Post URL:</strong> <a href="${esc(p.livePostUrl)}" target="_blank" rel="noopener noreferrer" style="color:#be123c;font-weight:700;">${esc(p.livePostUrl)} ↗</a></div>` : ''}
                                        <div>
                                            <strong>Reported Performance:</strong>
                                            Views: <b>${Number(p.viewsCount || 0).toLocaleString('en-IN')}</b> ·
                                            Likes: <b>${Number(p.likesCount || 0).toLocaleString('en-IN')}</b> ·
                                            Comments: <b>${Number(p.commentsCount || 0).toLocaleString('en-IN')}</b> ·
                                            Engagement Rate: <b>${Number(p.engagementRate || 0)}%</b>
                                        </div>
                                    </div>
                                ` : ''}
                                ${historyHtml}
                                <div class="card-actions" style="margin-top:10px;">
                                    ${isPending ? `
                                        <button type="button" class="button bp-ct-approve" data-id="${p.id}">✓ Approve</button>
                                        <button type="button" class="button secondary bp-ct-changes" data-id="${p.id}">✎ Request Changes</button>
                                        <button type="button" class="button secondary bp-ct-reject" data-id="${p.id}" style="color:#be123c;">✕ Reject</button>
                                    ` : ''}
                                    ${(isApprovedOrScheduled || isPublished) ? `
                                        <button type="button" class="button bp-ct-payout" data-id="${p.id}" data-amt="${Number(p.suggestedPayoutAmount || 0)}" data-title="${esc(titleText)}">💸 Fund Escrow / Release Payment</button>
                                        <button type="button" class="button secondary bp-ct-changes" data-id="${p.id}">✎ Request Revision</button>
                                    ` : ''}
                                </div>
                            </div>
                        </div>
                    </article>
                `;
            }).join('');

            box.querySelectorAll('.bp-ct-approve').forEach((b) => b.onclick = async () => {
                b.disabled = true;
                try {
                    await api(`/api/v1/brand/${currentBrandId}/promotions/content/${b.dataset.id}/approve`, { method: 'POST', body: '{}' });
                    await Promise.all([loadContentSummary(), loadContentReviews()]);
                } catch (e) { alert(e.message); b.disabled = false; }
            });

            box.querySelectorAll('.bp-ct-changes').forEach((b) => b.onclick = () => {
                openFeedbackModal('Request Changes', 'Describe the revisions needed (e.g., update hashtags, trim intro)...', async (feedback) => {
                    try {
                        await api(`/api/v1/brand/${currentBrandId}/promotions/content/${b.dataset.id}/request-changes`, {
                            method: 'POST',
                            body: JSON.stringify({ feedback })
                        });
                        await Promise.all([loadContentSummary(), loadContentReviews()]);
                    } catch (e) { alert(e.message); }
                });
            });

            box.querySelectorAll('.bp-ct-reject').forEach((b) => b.onclick = () => {
                openFeedbackModal('Reject Submission', 'Enter reason for rejection...', async (reason) => {
                    try {
                        await api(`/api/v1/brand/${currentBrandId}/promotions/content/${b.dataset.id}/reject`, {
                            method: 'POST',
                            body: JSON.stringify({ reason })
                        });
                        await Promise.all([loadContentSummary(), loadContentReviews()]);
                    } catch (e) { alert(e.message); }
                });
            });

            box.querySelectorAll('.bp-ct-payout').forEach((b) => b.onclick = async () => {
                const defaultAmt = Number(b.dataset.amt || 0) > 0 ? String(b.dataset.amt) : '15000';
                const amtInput = prompt(`Enter payout amount (INR) to release for "${b.dataset.title}":`, defaultAmt);
                if (amtInput === null) return;
                const amount = Number(amtInput);
                if (!amount || amount <= 0) { alert('Please enter a valid payout amount.'); return; }
                b.disabled = true;
                try {
                    let razorpayPaymentId = null;
                    if (window.EWRazorpay && typeof window.EWRazorpay.checkout === 'function') {
                        try {
                            const rz = await window.EWRazorpay.checkout({
                                amount,
                                currency: 'INR',
                                receipt: `brand_content_payout_${b.dataset.id}`,
                                description: `Promotion Payout — ${b.dataset.title}`,
                                buttonEl: b,
                                metadata: { moduleType: 'BRAND_PROMOTION_CONTENT', brandId: currentBrandId, promoId: Number(b.dataset.id) }
                            });
                            razorpayPaymentId = rz?.razorpay_payment_id || rz?.paymentId || null;
                        } catch (rzErr) {
                            if (rzErr?.cancelled) { b.disabled = false; return; }
                        }
                    }
                    await api(`/api/v1/brand/${currentBrandId}/promotions/content/${b.dataset.id}/release-payout`, {
                        method: 'POST',
                        body: JSON.stringify({ amount, razorpayPaymentId })
                    });
                    await Promise.all([loadContentSummary(), loadContentReviews(), loadRequests()]);
                } catch (e) { alert(e.message); b.disabled = false; }
            });
        } catch (err) {
            box.innerHTML = `<div class="empty">${esc(err.message)}</div>`;
        }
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
            box.innerHTML = cachedRequests.length ? cachedRequests.map((r) => {
                const rawPay = String(r.paymentStatus || 'UNPAID').toUpperCase();
                const payLabel = (rawPay === 'RELEASED' || rawPay === 'PAID') ? 'PAID / RELEASED' : (rawPay === 'ESCROW_FUNDED' ? 'ESCROW_FUNDED' : (rawPay === 'UNPAID' ? 'PENDING_RELEASE' : rawPay));
                const payCss = (rawPay === 'RELEASED' || rawPay === 'PAID') ? 'background:#16a34a;color:#ffffff;' : (rawPay === 'ESCROW_FUNDED' ? 'background:#2563eb;color:#ffffff;' : 'background:#fef3c7;color:#92400e;');
                return `
                <article class="card" style="margin:0;${r.isBoosted ? 'border:2px solid #f59e0b;background:#fffbeb;' : ''}">
                    <div class="card-top">
                        <div>
                            <h4 style="margin:0;">${esc(r.campaignTitle)} — ${esc(r.influencerName)}</h4>
                            <div class="muted" style="font-size:12px;">${esc(r.requestCode)} • ${esc(r.deliverables)} • Offer: ₹${Number(r.offerAmount || 0).toLocaleString('en-IN')} (${esc(r.offerType)})</div>
                        </div>
                        <div style="display:flex;gap:6px;flex-wrap:wrap;">
                            ${r.isBoosted ? '<span class="badge" style="background:#f59e0b;color:#fff;">★ BOOSTED</span>' : ''}
                            <span class="badge">${esc(r.status)}</span>
                            <span class="badge" style="${payCss}">${esc(payLabel)}</span>
                        </div>
                    </div>
                    ${r.draftUrl ? `<p style="font-size:12.5px;margin:6px 0 0;"><strong>Draft Link:</strong> <a href="${esc(r.draftUrl)}" target="_blank" rel="noopener noreferrer">${esc(r.draftUrl)} ↗</a></p>` : ''}
                    ${r.livePostUrl ? `<p style="font-size:12.5px;margin:4px 0 0;"><strong>Live Post:</strong> <a href="${esc(r.livePostUrl)}" target="_blank" rel="noopener noreferrer">${esc(r.livePostUrl)} ↗</a> (Reach: ${Number(r.postReachViews || 0).toLocaleString('en-IN')})</p>` : ''}
                    ${r.razorpayPaymentId ? `<p class="muted" style="font-size:12px;margin:4px 0 0;">Razorpay Payment ID: ${esc(r.razorpayPaymentId)}</p>` : ''}
                    <div class="card-actions" style="margin-top:10px;">
                        ${(rawPay === 'UNPAID' || rawPay === 'PENDING_RELEASE') && Number(r.offerAmount || 0) > 0 && r.offerType !== 'BARTER_PREMIERE'
                            ? `<button type="button" class="button bp-escrow-btn" data-id="${r.id}" data-amt="${r.offerAmount}" data-title="${esc(r.campaignTitle)}">Fund Escrow (₹${Number(r.offerAmount).toLocaleString('en-IN')})</button>` : ''}
                        ${!r.isBoosted ? `<button type="button" class="button secondary bp-boost-btn" data-id="${r.id}" data-title="${esc(r.campaignTitle)}">★ Boost Urgent (₹999)</button>` : ''}
                        ${['DRAFT_SUBMITTED', 'ACCEPTED'].includes(r.status) ? `<button type="button" class="button secondary bp-rev-btn" data-id="${r.id}">Request Revision</button>` : ''}
                        ${['DRAFT_SUBMITTED', 'ACCEPTED', 'CHANGES_REQUESTED'].includes(r.status) ? `<button type="button" class="button bp-rel-btn" data-id="${r.id}">Approve &amp; Release Payment</button>` : ''}
                        ${r.status === 'APPROVED_LIVE' ? `<button type="button" class="button secondary bp-comp-btn" data-id="${r.id}">Log Reach &amp; Complete</button>` : ''}
                    </div>
                </article>
            `;
            }).join('') : '<div class="empty">No brand promotion requests sent yet.</div>';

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
