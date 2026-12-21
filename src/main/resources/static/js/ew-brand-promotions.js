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
    let cachedAcceptedInvites = [];
    let cachedInviteTalents = [];
    let cachedInviteContracts = [];
    let activeContentFilter = 'ALL';
    let selectedCreator = null;

    const CATEGORY_WORKFLOW_CONFIG = {
        video: { key: 'video', showDraftLink: true, draftLabel: 'Uploaded Script / Draft', approveLabel: '✓ Approve Draft', changeLabel: '✎ Request Changes', statusPill: (ds, es) => es === 'AWAITING_DRAFT' ? 'AWAITING_DRAFT' : 'Draft: ' + ds },
        reel: { key: 'reel', showDraftLink: true, draftLabel: 'Uploaded Reel / Draft', approveLabel: '✓ Approve Draft', changeLabel: '✎ Request Changes', statusPill: (ds, es) => es === 'AWAITING_DRAFT' ? 'AWAITING_DRAFT' : 'Draft: ' + ds },
        social_post: { key: 'social_post', showDraftLink: true, draftLabel: 'Uploaded Post / Draft', approveLabel: '✓ Approve Draft', changeLabel: '✎ Request Changes', statusPill: (ds, es) => es === 'AWAITING_DRAFT' ? 'AWAITING_DRAFT' : 'Draft: ' + ds },
        content: { key: 'content', showDraftLink: true, draftLabel: 'Uploaded Script / Draft', approveLabel: '✓ Approve Draft', changeLabel: '✎ Request Changes', statusPill: (ds, es) => es === 'AWAITING_DRAFT' ? 'AWAITING_DRAFT' : 'Draft: ' + ds },
        event: { key: 'event', showDraftLink: false, isEvent: true, completeLabel: '✓ Mark Event Completed', statusPill: (_ds, es) => es === 'COMPLETED' ? 'EVENT_COMPLETED' : 'EVENT_SCHEDULED' },
        appearance: { key: 'appearance', showDraftLink: false, isEvent: true, completeLabel: '✓ Mark Event Completed', statusPill: (_ds, es) => es === 'COMPLETED' ? 'EVENT_COMPLETED' : 'EVENT_SCHEDULED' },
        photoshoot: { key: 'photoshoot', showDraftLink: true, draftLabel: 'Asset Preview Link', approveLabel: '✓ Approve Assets', changeLabel: '✎ Request Retake', statusPill: (ds, es) => es === 'AWAITING_DRAFT' ? 'AWAITING_ASSETS' : 'Assets: ' + ds },
        ugc: { key: 'ugc', showDraftLink: true, draftLabel: 'Asset Preview Link', approveLabel: '✓ Approve Assets', changeLabel: '✎ Request Retake', statusPill: (ds, es) => es === 'AWAITING_DRAFT' ? 'AWAITING_ASSETS' : 'Assets: ' + ds },
        ambassador: { key: 'ambassador', showDraftLink: true, isAmbassador: true, draftLabel: 'Milestone Deliverable', approveLabel: '✓ Approve Milestone', changeLabel: '✎ Request Changes', statusPill: (ds, es) => es === 'AWAITING_DRAFT' ? 'AWAITING_MILESTONE' : 'Milestone: ' + ds },
        retainer: { key: 'retainer', showDraftLink: true, isAmbassador: true, draftLabel: 'Milestone Deliverable', approveLabel: '✓ Approve Milestone', changeLabel: '✎ Request Changes', statusPill: (ds, es) => es === 'AWAITING_DRAFT' ? 'AWAITING_MILESTONE' : 'Milestone: ' + ds },
        barter: { key: 'barter', showDraftLink: true, isBarter: true, draftLabel: 'Uploaded Content Draft', approveLabel: '✓ Approve Draft', changeLabel: '✎ Request Changes', statusPill: (_ds, es, wf) => (es === 'COMPLETED' || wf?.barterFulfilled) ? 'BARTER_FULFILLED' : 'BARTER_FULFILLED_PENDING' }
    };

    function resolveWorkflowCategoryKey(r, agreedBudget, paymentTerms) {
        const termsUpper = String(paymentTerms || '').toUpperCase();
        const cat = String(r.collaborationCategory || r.category || '').toLowerCase();
        const deliv = String(r.deliverables || '').toLowerCase();
        if (agreedBudget <= 0 || termsUpper === 'PRODUCT_BARTER' || cat.includes('barter')) return 'barter';
        if (cat.includes('event') || cat.includes('appearance') || deliv.includes('event') || deliv.includes('appearance')) return 'event';
        if (cat.includes('ambassador') || cat.includes('retainer') || deliv.includes('ambassador') || deliv.includes('retainer')) return 'ambassador';
        if (cat.includes('photoshoot') || cat.includes('ugc') || cat.includes('commercial') || deliv.includes('photoshoot') || deliv.includes('ugc') || deliv.includes('photo')) return 'photoshoot';
        if (deliv.includes('reel')) return 'reel';
        if (deliv.includes('social') || deliv.includes('post') || deliv.includes('story')) return 'social_post';
        if (deliv.includes('video')) return 'video';
        return 'content';
    }

    function resolveInviteExecutionStatus(r) {
        const wf = parseJsonSafe(r.workflowStateJson);
        const statusCode = String(r.status || 'ACCEPTED').toUpperCase();
        const draftUrl = r.draftUrl || wf.draftUrl || '';
        const draftStatus = String(wf.draftStatus || (draftUrl ? 'SUBMITTED' : 'NONE')).toUpperCase();
        if (statusCode === 'COMPLETED' || wf.payoutReleased) return 'COMPLETED';
        if (wf.liveStatus === 'LIVE' || wf.livePostUrl) return 'PUBLISHED';
        if (draftStatus === 'APPROVED') return 'APPROVED';
        if (draftStatus === 'CHANGES_REQUESTED') return 'CHANGES_REQUESTED';
        if (draftStatus === 'SUBMITTED' || draftStatus === 'DRAFT_SUBMITTED' || draftUrl) return 'PENDING_APPROVAL';
        return 'AWAITING_DRAFT';
    }

    function resolveContentExecutionStatus(p) {
        const st = String(p.status || 'PENDING_APPROVAL').toUpperCase();
        if (st === 'DRAFT') return 'AWAITING_DRAFT';
        if (st === 'SCHEDULED') return 'APPROVED';
        return st;
    }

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
                grid-template-columns: 220px 1fr;
                gap: 18px;
                align-items: start;
            }
            .bp-review-media {
                width: 220px;
                height: 150px;
                border-radius: 12px;
                overflow: hidden;
                background: #0f172a;
                border: 1px solid #e2e8f0;
                display: flex;
                align-items: center;
                justify-content: center;
                color: #94a3b8;
                font-size: 12.5px;
                flex-shrink: 0;
            }
            .bp-review-media img,
            .bp-review-media video {
                width: 100%;
                height: 100%;
                object-fit: cover;
                display: block;
            }
            #bp-content-filter-pills {
                display: flex;
                align-items: center;
                gap: 8px;
                flex-wrap: nowrap;
                overflow-x: auto;
                padding: 4px 0 6px;
                scrollbar-width: thin;
            }
            .bp-cf-pill {
                height: 34px;
                padding: 0 14px !important;
                display: inline-flex;
                align-items: center;
                justify-content: center;
                font-size: 12.5px !important;
                font-weight: 700;
                border-radius: 999px !important;
                white-space: nowrap;
                flex-shrink: 0;
            }
            .bp-collab-card {
                width: 100%;
                box-sizing: border-box;
                padding: 18px 20px !important;
                border: 1px solid #e2e8f0 !important;
                border-radius: 14px !important;
                margin: 0 !important;
                display: flex;
                flex-direction: column;
                gap: 8px;
            }
            .bp-collab-card .card-actions {
                margin-top: 6px;
                padding-top: 12px;
                border-top: 1px solid #f1f5f9;
                display: flex;
                flex-wrap: wrap;
                gap: 8px;
                align-items: center;
            }
            .bp-collab-card .card-actions .button {
                min-height: 36px;
                padding: 0 14px;
                display: inline-flex;
                align-items: center;
                justify-content: center;
                gap: 6px;
                font-size: 12.5px;
                font-weight: 700;
                border-radius: 10px;
            }
            .bp-pill {
                display: inline-flex;
                align-items: center;
                height: 24px;
                padding: 0 10px;
                border-radius: 999px;
                font-size: 11px;
                font-weight: 700;
                white-space: nowrap;
                background: #f1f5f9;
                color: #334155;
            }
            @media (max-width: 768px) {
                .bp-review-grid {
                    grid-template-columns: 1fr;
                }
                .bp-review-media {
                    width: 100%;
                    height: 190px;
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

            <div class="card" style="margin-bottom:16px;padding:18px 20px;">
                <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:10px;margin-bottom:10px;">
                    <div>
                        <h3 style="margin:0;">Promotional Content &amp; Draft Reviews</h3>
                        <p class="muted" style="margin:3px 0 0;font-size:12.5px;">Unified feed of campaign content submissions and accepted creator invitations.</p>
                    </div>
                </div>
                <div id="bp-content-filter-pills" style="margin-bottom:14px;">
                    <button type="button" class="button bp-cf-pill" data-cf="ALL">All</button>
                    <button type="button" class="button secondary bp-cf-pill" data-cf="AWAITING_DRAFT">Awaiting Draft</button>
                    <button type="button" class="button secondary bp-cf-pill" data-cf="PENDING_APPROVAL">Pending Approval</button>
                    <button type="button" class="button secondary bp-cf-pill" data-cf="CHANGES_REQUESTED">Changes Requested</button>
                    <button type="button" class="button secondary bp-cf-pill" data-cf="APPROVED">Approved</button>
                    <button type="button" class="button secondary bp-cf-pill" data-cf="SCHEDULED">Scheduled</button>
                    <button type="button" class="button secondary bp-cf-pill" data-cf="PUBLISHED">Published</button>
                    <button type="button" class="button secondary bp-cf-pill" data-cf="COMPLETED">Completed</button>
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

            <div id="bp-contract-drawer" style="display:none;position:fixed;inset:0;z-index:9997;background:rgba(15,23,42,0.58);justify-content:flex-end;">
                <div style="background:#fff;width:min(560px,100%);height:100%;overflow-y:auto;padding:24px;box-sizing:border-box;box-shadow:-12px 0 40px rgba(15,23,42,.22);display:flex;flex-direction:column;gap:14px;">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;border-bottom:1px solid #e2e8f0;padding-bottom:12px;">
                        <div>
                            <div class="eyebrow">BRAND PROMOTION CONTRACT</div>
                            <h3 id="bp-cd-title" style="margin:2px 0 0;">Contract Draft</h3>
                        </div>
                        <button type="button" id="bp-cd-close" class="button secondary" style="padding:6px 12px;">✕ Close</button>
                    </div>
                    <div id="bp-cd-body" style="display:grid;gap:12px;flex:1;align-content:start;"></div>
                </div>
            </div>

            <div id="bp-delivery-modal" class="modal-backdrop" style="display:none;">
                <div class="modal-container" style="max-width:660px;display:grid;gap:14px;">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;border-bottom:1px solid #e2e8f0;padding-bottom:12px;">
                        <div>
                            <div class="eyebrow">DELIVERY REVIEW</div>
                            <h3 id="bp-dm-title" style="margin:2px 0 0;">Submitted Deliverables</h3>
                        </div>
                        <button type="button" id="bp-dm-close" class="button secondary" style="padding:6px 12px;">✕ Close</button>
                    </div>
                    <div id="bp-dm-body" style="display:grid;gap:12px;"></div>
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
            pill.addEventListener('click', () => setContentFilter(pill.dataset.cf || 'ALL'));
        });

        await loadData();
    }

    function setContentFilter(filterKey) {
        activeContentFilter = filterKey || 'ALL';
        document.querySelectorAll('.bp-cf-pill').forEach((p) => {
            p.className = (p.dataset.cf === activeContentFilter) ? 'button bp-cf-pill' : 'button secondary bp-cf-pill';
        });
        document.querySelectorAll('.bp-kpi-card').forEach((c) => {
            c.style.outline = (c.dataset.kpiFilter === activeContentFilter) ? '2px solid #0f172a' : 'none';
        });
        renderUnifiedFeed();
    }

    async function loadData() {
        await Promise.all([fetchContentReviews(), fetchAcceptedInvitations(), loadCreators(), loadRequests()]);
        renderUnifiedFeed();
        await loadContentSummary();
    }

    async function loadContentSummary() {
        const box = document.getElementById('bp-summary-kpis');
        const merged = [
            ...(Array.isArray(cachedContent) ? cachedContent : []).map(p => ({ execStatus: resolveContentExecutionStatus(p) })),
            ...(Array.isArray(cachedAcceptedInvites) ? cachedAcceptedInvites : []).map(r => ({ execStatus: resolveInviteExecutionStatus(r) }))
        ];
        const sideBadge = document.getElementById('sidebarBrandPromoCount');
        if (sideBadge) {
            sideBadge.textContent = String(merged.length);
            sideBadge.hidden = false;
        }
        if (!box) return;
        const countOf = (st) => merged.filter(x => x.execStatus === st).length;
        const items = [
            ['Awaiting Draft', countOf('AWAITING_DRAFT'), '#0ea5e9', 'AWAITING_DRAFT'],
            ['Pending Draft Review', countOf('PENDING_APPROVAL'), '#d97706', 'PENDING_APPROVAL'],
            ['Changes Requested', countOf('CHANGES_REQUESTED'), '#ea580c', 'CHANGES_REQUESTED'],
            ['Approved & Scheduled', countOf('APPROVED'), '#2563eb', 'APPROVED'],
            ['Published (Ready for Payout)', countOf('PUBLISHED'), '#059669', 'PUBLISHED'],
            ['Completed Campaigns', countOf('COMPLETED'), '#7c3aed', 'COMPLETED']
        ];
        box.innerHTML = items.map(([label, val, col, filterKey]) => `
            <div class="bp-kpi-card" data-kpi-filter="${filterKey}" style="cursor:pointer;background:#f8fafc;border:1px solid #e2e8f0;border-radius:12px;padding:12px 14px;${activeContentFilter === filterKey ? 'outline:2px solid #0f172a;' : ''}">
                <div class="muted" style="font-size:11px;font-weight:700;text-transform:uppercase;">${esc(label)}</div>
                <div style="font-size:22px;font-weight:800;margin-top:4px;color:${col};">${Number(val)}</div>
            </div>
        `).join('');
        box.querySelectorAll('.bp-kpi-card').forEach((card) => {
            card.addEventListener('click', () => {
                const target = card.dataset.kpiFilter || 'ALL';
                setContentFilter(activeContentFilter === target ? 'ALL' : target);
            });
        });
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

    async function fetchContentReviews() {
        try {
            const allRows = await api(`/api/v1/brand/${currentBrandId}/promotions/content?status=ALL`);
            cachedContent = Array.isArray(allRows) ? allRows : [];
        } catch (_) {
            cachedContent = [];
        }
    }

    async function loadContentReviews() {
        await fetchContentReviews();
        renderUnifiedFeed();
        await loadContentSummary();
    }

    function renderUnifiedFeed() {
        const box = document.getElementById('bp-content-reviews-list');
        if (!box) return;

        const filteredContent = (Array.isArray(cachedContent) ? cachedContent : []).filter((p) => {
            if (activeContentFilter === 'ALL') return true;
            const execSt = resolveContentExecutionStatus(p);
            if (activeContentFilter === 'SCHEDULED') return String(p.status || '').toUpperCase() === 'SCHEDULED' || execSt === 'APPROVED';
            return execSt === activeContentFilter;
        });

        const filteredAccepted = (Array.isArray(cachedAcceptedInvites) ? cachedAcceptedInvites : []).filter((r) => {
            if (activeContentFilter === 'ALL') return true;
            const execSt = resolveInviteExecutionStatus(r);
            if (activeContentFilter === 'SCHEDULED') return execSt === 'APPROVED';
            return execSt === activeContentFilter;
        });

        if (!filteredContent.length && !filteredAccepted.length) {
            box.innerHTML = '<div class="empty">No promotions or accepted collaborations match this filter.</div>';
            return;
        }

        const tMap = new Map((Array.isArray(cachedInviteTalents) ? cachedInviteTalents : []).map(t => [String(t.id), t]));
        const allContracts = Array.isArray(cachedInviteContracts) ? cachedInviteContracts : [];

        const inviteCardsHtml = filteredAccepted.map(r => renderAcceptedInviteCardHtml(r, tMap, allContracts));
        const contentCardsHtml = filteredContent.map((p) => {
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
                    <article class="card bp-collab-card">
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
                                    <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;flex-shrink:0;">
                                        <span class="bp-pill" style="background:#dbeafe;color:#1e40af;border:1px solid #bfdbfe;">Source: Campaign</span>
                                        <span class="badge" style="white-space:nowrap;">${esc(String(p.status || '').replaceAll('_', ' '))}</span>
                                    </div>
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
                                    <button type="button" class="button secondary bp-ct-view-deliveries" data-id="${p.id}">📦 View Deliveries</button>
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
            });

        box.innerHTML = [...inviteCardsHtml, ...contentCardsHtml].join('');
        bindContentReviewActions(box);
        bindAcceptedInviteActions(box, tMap, allContracts);
    }

    function bindContentReviewActions(box) {
            box.querySelectorAll('.bp-ct-view-deliveries').forEach((b) => b.onclick = () => {
                const p = cachedContent.find(x => String(x.id) === String(b.dataset.id));
                if (!p) return;
                const modal = document.getElementById('bp-delivery-modal');
                const titleEl = document.getElementById('bp-dm-title');
                const bodyEl = document.getElementById('bp-dm-body');
                if (!modal || !bodyEl) return;
                const stUpper = String(p.status || 'PENDING_APPROVAL').toUpperCase();
                const mediaUrl = p.mediaUrl || p.videoUrl || '';
                const isVideo = /\.(mp4|webm|mov)(\?|$)/i.test(mediaUrl) || String(p.mediaType || '').toUpperCase() === 'VIDEO';
                if (titleEl) titleEl.textContent = `${p.title || p.campaignName || 'Promotion'} — ${p.creatorName || p.influencerName || 'Creator'}`;
                bodyEl.innerHTML = `
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                        <span class="bp-pill" style="${stUpper === 'APPROVED' ? 'background:#16a34a;color:#fff;' : (stUpper === 'CHANGES_REQUESTED' ? 'background:#fee2e2;color:#991b1b;' : 'background:#e0f2fe;color:#0369a1;')}">Status: ${esc(stUpper.replaceAll('_', ' '))}</span>
                    </div>
                    ${mediaUrl ? (isVideo
                        ? `<video controls src="${esc(mediaUrl)}" style="width:100%;max-height:280px;border-radius:10px;background:#000;"></video>`
                        : `<div style="padding:10px 12px;border-radius:10px;background:#f8fafc;border:1px solid #e2e8f0;font-size:13px;"><strong>Submitted Deliverable:</strong> <a href="${esc(mediaUrl)}" target="_blank" rel="noopener noreferrer">${esc(mediaUrl)} ↗</a></div>`)
                        : '<div style="padding:14px;border-radius:10px;background:#f8fafc;border:1px solid #e2e8f0;color:#64748b;font-size:13px;">No deliverable file or link submitted yet.</div>'}
                    ${p.caption ? `<div style="padding:10px 12px;border-radius:10px;background:#fafaf9;border:1px solid #e7e5e4;font-size:13px;"><strong>Caption:</strong><br>${esc(p.caption)}</div>` : ''}
                    ${stUpper === 'PENDING_APPROVAL' || stUpper === 'SUBMITTED' ? `
                        <label class="bp-field">Revision Feedback (Required for Request Changes)
                            <textarea id="bp-dm-feedback" rows="3" placeholder="Describe any edits needed...">${esc(p.brandFeedback || '')}</textarea>
                        </label>
                        <div style="display:flex;gap:8px;justify-content:flex-end;flex-wrap:wrap;">
                            <button type="button" id="bp-dm-ct-changes" class="button secondary">✎ Request Changes</button>
                            <button type="button" id="bp-dm-ct-approve" class="button">✓ Approve Draft</button>
                        </div>
                    ` : ''}
                `;
                modal.style.display = 'flex';
                document.getElementById('bp-dm-close').onclick = () => { modal.style.display = 'none'; };
                modal.onclick = (e) => { if (e.target === modal) modal.style.display = 'none'; };
                document.getElementById('bp-dm-ct-changes')?.addEventListener('click', async (e) => {
                    const fb = (document.getElementById('bp-dm-feedback')?.value || '').trim();
                    if (!fb) { alert('Please enter feedback explaining the requested changes.'); return; }
                    e.currentTarget.disabled = true;
                    await api(`/api/v1/brand/${currentBrandId}/promotions/content/${p.id}/request-changes`, { method: 'POST', body: JSON.stringify({ feedback: fb }) });
                    modal.style.display = 'none';
                    await loadContentReviews();
                    await loadContentSummary();
                });
                document.getElementById('bp-dm-ct-approve')?.addEventListener('click', async () => {
                    modal.style.display = 'none';
                    box.querySelector(`.bp-ct-approve[data-id="${p.id}"]`)?.click();
                });
            });
            box.querySelectorAll('.bp-ct-approve').forEach((b) => b.onclick = async () => {
                b.disabled = true;
                try {
                    await api(`/api/v1/brand/${currentBrandId}/promotions/content/${b.dataset.id}/approve`, { method: 'POST', body: '{}' });
                    await loadContentReviews();
                    await loadContentSummary();
                } catch (e) { alert(e.message); b.disabled = false; }
            });

            box.querySelectorAll('.bp-ct-changes').forEach((b) => b.onclick = () => {
                openFeedbackModal('Request Changes', 'Describe the revisions needed (e.g., update hashtags, trim intro)...', async (feedback) => {
                    try {
                        await api(`/api/v1/brand/${currentBrandId}/promotions/content/${b.dataset.id}/request-changes`, {
                            method: 'POST',
                            body: JSON.stringify({ feedback })
                        });
                        await loadContentReviews();
                        await loadContentSummary();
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
                        await loadContentReviews();
                        await loadContentSummary();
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
                    await Promise.all([loadContentReviews(), loadRequests()]);
                    await loadContentSummary();
                } catch (e) { alert(e.message); b.disabled = false; }
            });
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
                    <button type="button" class="button bp-open-send" data-idx="${idx}">Send Invite</button>
                </article>
            `).join('') : '<div class="empty">No creators matched your filters.</div>';
            box.querySelectorAll('.bp-open-send').forEach((b) => b.addEventListener('click', () => {
                selectedCreator = cachedCreators[Number(b.dataset.idx)];
                if (!selectedCreator) return;
                const tid = Number(selectedCreator.talentProfileId || selectedCreator.id || 0);
                if (tid > 0 && typeof window.openSendInviteModal === 'function') {
                    window.openSendInviteModal(tid, b);
                    return;
                }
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
                        <button type="button" class="button secondary bp-req-view-deliveries" data-id="${r.id}">📦 View Deliveries</button>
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

            box.querySelectorAll('.bp-req-view-deliveries').forEach((b) => b.addEventListener('click', () => {
                const r = cachedRequests.find(x => String(x.id) === String(b.dataset.id));
                if (!r) return;
                const modal = document.getElementById('bp-delivery-modal');
                const titleEl = document.getElementById('bp-dm-title');
                const bodyEl = document.getElementById('bp-dm-body');
                if (!modal || !bodyEl) return;
                const stUpper = String(r.status || '').toUpperCase();
                if (titleEl) titleEl.textContent = `${r.campaignTitle || 'Brand Promotion'} — ${r.influencerName || 'Creator'}`;
                bodyEl.innerHTML = `
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                        <span class="bp-pill" style="background:#e0f2fe;color:#0369a1;">Status: ${esc(stUpper.replaceAll('_', ' '))}</span>
                    </div>
                    ${r.draftUrl ? `<div style="padding:10px 12px;border-radius:10px;background:#f8fafc;border:1px solid #e2e8f0;font-size:13px;"><strong>Draft Link:</strong> <a href="${esc(r.draftUrl)}" target="_blank" rel="noopener noreferrer">${esc(r.draftUrl)} ↗</a></div>` : '<div style="padding:14px;border-radius:10px;background:#f8fafc;border:1px solid #e2e8f0;color:#64748b;font-size:13px;">No draft link submitted by the creator yet.</div>'}
                    ${r.livePostUrl ? `<div style="padding:10px 12px;border-radius:10px;background:#f0fdf4;border:1px solid #bbf7d0;font-size:13px;"><strong>Live Post:</strong> <a href="${esc(r.livePostUrl)}" target="_blank" rel="noopener noreferrer">${esc(r.livePostUrl)} ↗</a></div>` : ''}
                    ${['DRAFT_SUBMITTED', 'ACCEPTED', 'CHANGES_REQUESTED'].includes(stUpper) && r.draftUrl ? `
                        <label class="bp-field">Revision Feedback (Required for Request Changes)
                            <textarea id="bp-dm-feedback" rows="3" placeholder="Describe any edits needed...">${esc(r.revisionNotes || '')}</textarea>
                        </label>
                        <div style="display:flex;gap:8px;justify-content:flex-end;flex-wrap:wrap;">
                            <button type="button" id="bp-dm-req-rev" class="button secondary">✎ Request Changes</button>
                            <button type="button" id="bp-dm-req-rel" class="button">✓ Approve &amp; Release</button>
                        </div>
                    ` : ''}
                `;
                modal.style.display = 'flex';
                document.getElementById('bp-dm-close').onclick = () => { modal.style.display = 'none'; };
                modal.onclick = (e) => { if (e.target === modal) modal.style.display = 'none'; };
                document.getElementById('bp-dm-req-rev')?.addEventListener('click', async (e) => {
                    const fb = (document.getElementById('bp-dm-feedback')?.value || '').trim();
                    if (!fb) { alert('Please enter revision feedback.'); return; }
                    e.currentTarget.disabled = true;
                    await api(`/api/v1/brand/${currentBrandId}/promotions/requests/${r.id}/request-revision`, { method: 'POST', body: JSON.stringify({ revisionNotes: fb }) });
                    modal.style.display = 'none';
                    await loadRequests();
                });
                document.getElementById('bp-dm-req-rel')?.addEventListener('click', () => {
                    modal.style.display = 'none';
                    box.querySelector(`.bp-rel-btn[data-id="${r.id}"]`)?.click();
                });
            }));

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

    function parseJsonSafe(raw) {
        if (!raw) return {};
        if (typeof raw === 'object') return raw;
        try { return JSON.parse(String(raw)) || {}; } catch (_) { return {}; }
    }

    function logInvitationToAnalytics(inv, creatorName, reachViews) {
        try {
            const key = `ew_brand_analytics_logs_${currentBrandId}`;
            const existing = JSON.parse(localStorage.getItem(key) || '[]');
            const list = Array.isArray(existing) ? existing : [];
            const logId = `INV-${inv.invitationId || inv.id}`;
            const spend = Number(inv.agreedBudget || inv.negotiatedPrice || inv.budget || 0);
            const delivList = Array.isArray(inv.deliverablesList) && inv.deliverablesList.length
                ? inv.deliverablesList
                : String(inv.deliverables || '').split(/[,\n]+/).map(s => s.trim()).filter(Boolean);
            const entry = {
                id: logId,
                invitationId: inv.invitationId || inv.id,
                creatorId: inv.creatorId || inv.talentId,
                title: inv.projectName || inv.campaignTitle || 'Brand Collaboration',
                creatorName: creatorName || ('Creator #' + (inv.creatorId || inv.talentId)),
                channel: 'promotions',
                spend,
                reach: Number(reachViews || 0),
                deliverablesCount: delivList.length || 1,
                deliverables: delivList.join(', '),
                status: 'COMPLETED',
                date: new Date().toISOString()
            };
            const idx = list.findIndex(x => String(x.id) === logId);
            if (idx >= 0) list[idx] = entry;
            else list.unshift(entry);
            localStorage.setItem(key, JSON.stringify(list));
        } catch (_) {}
    }

    async function fetchAcceptedInvitations() {
        try {
            const [reqs, talents, contractsRes] = await Promise.all([
                api(`/api/v1/brand/${currentBrandId}/requests`),
                api(`/api/v1/brand/${currentBrandId}/talents`).catch(() => []),
                api(`/api/v1/brand/${currentBrandId}/contracts`).catch(() => [])
            ]);
            cachedInviteTalents = Array.isArray(talents) ? talents : [];
            cachedInviteContracts = Array.isArray(contractsRes) ? contractsRes : (Array.isArray(contractsRes?.contracts) ? contractsRes.contracts : []);
            cachedAcceptedInvites = (Array.isArray(reqs) ? reqs : []).filter(r => {
                const st = String(r.status || '').toUpperCase();
                return st === 'ACCEPTED' || st === 'HIRED_IN_ESCROW' || st === 'COMPLETED';
            }).sort((a, b) => Number(b.id) - Number(a.id));
        } catch (_) {
            cachedAcceptedInvites = [];
        }
    }

    async function loadAcceptedInvitations() {
        await fetchAcceptedInvitations();
        renderUnifiedFeed();
        await loadContentSummary();
    }

    function renderAcceptedInviteCardHtml(r, tMap, allContracts) {
                const invId = r.invitationId || r.id;
                const creatorId = r.creatorId || r.talentId;
                const projectName = r.projectName || r.campaignTitle || 'Brand Collaboration';
                const agreedBudget = Number(r.agreedBudget != null ? r.agreedBudget : (Number(r.negotiatedPrice || 0) > 0 ? r.negotiatedPrice : (r.budget || 0)));
                const paymentTerms = r.paymentTerms || r.paymentStructure || 'ESCROW_MILESTONE';
                const contractRequired = Boolean(r.contractRequired);
                const delivList = Array.isArray(r.deliverablesList) && r.deliverablesList.length
                    ? r.deliverablesList
                    : String(r.deliverables || '').split(/[,\n]+/).map(s => s.trim()).filter(Boolean);
                const t = tMap.get(String(creatorId));
                const creatorName = t?.fullName || ('Creator #' + creatorId);
                const wf = parseJsonSafe(r.workflowStateJson);
                const matchedCtr = allContracts.find(ct => r.contractId ? String(ct.id) === String(r.contractId) : (String(ct.talentId) === String(creatorId) && String(ct.title || '').includes(projectName)));
                const wfCtrSt = String(wf.contractStatus || '').toUpperCase();
                const isActiveSigned = wfCtrSt === 'ACTIVE_SIGNED' || wfCtrSt === 'SIGNED' || Boolean(wf.contractSigned) || Boolean(matchedCtr && (matchedCtr.professionalSignedAt || ['SIGNED', 'PROFESSIONAL_SIGNED', 'COUNTERSIGNED', 'ACTIVE', 'COMPLETED'].includes(String(matchedCtr.status || '').toUpperCase())));
                const isBrandSigned = !isActiveSigned && wfCtrSt === 'BRAND_SIGNED';
                const isCtrSigned = isActiveSigned;
                const draftUrl = r.draftUrl || wf.draftUrl || '';
                const execStatus = resolveInviteExecutionStatus(r);
                const draftStatus = String(wf.draftStatus || (draftUrl ? 'SUBMITTED' : 'AWAITING_DRAFT')).toUpperCase();
                const statusCode = String(r.status || 'ACCEPTED').toUpperCase();
                const isCompleted = execStatus === 'COMPLETED' || statusCode === 'COMPLETED';
                const ctrLabel = isActiveSigned
                    ? 'ACTIVE_SIGNED'
                    : (isBrandSigned
                        ? 'BRAND_SIGNED'
                        : (!contractRequired && !matchedCtr && !r.contractId
                            ? 'Draft Available'
                            : (isCompleted ? 'Not Signed (Closed)' : 'DRAFT')));
                const termsUpper = String(paymentTerms || '').toUpperCase();
                const isBarterDeal = agreedBudget <= 0 || termsUpper === 'PRODUCT_BARTER';
                const isPaid = Boolean(wf.payoutReleased) || wf.paymentStatus === 'PAID_VIA_RAZORPAY' || wf.paymentStatus === 'PAID';
                const payStatus = isBarterDeal
                    ? 'BARTER_DEAL'
                    : (isPaid
                        ? (wf.paymentStatus === 'PAID_VIA_RAZORPAY' ? 'PAID_VIA_RAZORPAY' : 'PAID')
                        : (wf.billingQueued || wf.billingInvoiceId ? 'QUEUED_IN_BILLING' : (statusCode === 'HIRED_IN_ESCROW' || wf.paymentStatus === 'ESCROW_FUNDED' ? 'ESCROW_FUNDED' : 'PENDING_PAYMENT')));
                const gstAmt = !isBarterDeal ? Number((agreedBudget * 0.18).toFixed(2)) : 0;
                const totalWithGst = Number((agreedBudget + gstAmt).toFixed(2));
                const wfKey = resolveWorkflowCategoryKey(r, agreedBudget, paymentTerms);
                const cfg = CATEGORY_WORKFLOW_CONFIG[wfKey] || CATEGORY_WORKFLOW_CONFIG.content;
                const catPillText = cfg.statusPill(draftStatus, execStatus, wf);

                const months = Array.isArray(wf.months) ? wf.months : [];
                const milestoneHtml = cfg.isAmbassador
                    ? `<div style="font-size:12.5px;margin-top:6px;padding:8px 10px;border-radius:8px;background:#f8fafc;border:1px solid #e2e8f0;">
                        <b>Milestone Tracker:</b> ${months.length ? `${months.filter(m => m && m.payoutReleased).length}/${months.length} milestones paid` : 'Active retainer milestone'}
                       </div>`
                    : '';
                const barterHtml = cfg.isBarter
                    ? `<div style="font-size:12.5px;margin-top:6px;padding:6px 10px;border-radius:8px;background:#f8fafc;border:1px solid #cbd5e1;color:#334155;">
                        <b>Barter Fulfillment:</b> ${(isCompleted || wf.barterFulfilled) ? 'Fulfilled' : 'In Progress'}
                       </div>`
                    : '';
                const draftSectionHtml = cfg.showDraftLink
                    ? (draftUrl
                        ? `<div style="font-size:12.5px;margin-top:6px;"><b>${esc(cfg.draftLabel)}:</b> <a href="${esc(draftUrl)}" target="_blank" rel="noopener noreferrer">${esc(draftUrl)} ↗</a></div>`
                        : (cfg.isBarter || isCompleted ? '' : `<div style="font-size:12.5px;margin-top:6px;color:#64748b;">No ${esc(cfg.draftLabel.toLowerCase())} uploaded by creator yet.</div>`))
                    : '';

                const hasSubmittedDraft = Boolean(draftUrl || wf.draftVideoUrl || wf.draftLink || wf.draftUrl || draftStatus === 'SUBMITTED' || draftStatus === 'DRAFT_SUBMITTED');
                const canApproveOrChange = !isCompleted && !cfg.isEvent && hasSubmittedDraft && draftStatus !== 'APPROVED';
                const contractBtnHtml = `<button type="button" class="button secondary bp-inv-contract-drawer" data-id="${invId}">📜 ${isActiveSigned ? 'View Contract' : 'Contract'}</button>`;
                const viewDeliveriesBtnHtml = (!cfg.isEvent) ? `<button type="button" class="button secondary bp-inv-view-deliveries" data-id="${invId}">📦 View Deliveries</button>` : '';
                const lifecycleBadgeStyle = isCompleted
                    ? 'background:#ede9fe;color:#5b21b6;'
                    : (execStatus === 'APPROVED' || execStatus === 'PUBLISHED'
                        ? 'background:#dcfce7;color:#166534;'
                        : (execStatus === 'CHANGES_REQUESTED' ? 'background:#fee2e2;color:#991b1b;' : 'background:#e0f2fe;color:#0369a1;'));

                return `
                    <article class="card bp-collab-card bp-accepted-inv-card" data-bp-invitation-id="${invId}">
                        <div class="card-top" style="gap:10px;align-items:flex-start;margin-bottom:6px;">
                            <div style="min-width:0;">
                                <strong style="font-size:15px;">${esc(projectName)}</strong>
                                <span class="muted"> &mdash; ${esc(creatorName)} (ID #${creatorId})</span>
                            </div>
                            <span class="badge" style="white-space:nowrap;flex-shrink:0;${lifecycleBadgeStyle}">${esc(execStatus)}</span>
                        </div>
                        <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;margin-bottom:8px;">
                            <span class="bp-pill" style="background:#f3e8ff;color:#6b21a8;border:1px solid #d8b4fe;">Source: Direct Invite</span>
                            <span class="bp-pill">INV #${invId}</span>
                            <span class="bp-pill" style="${isCtrSigned ? 'background:#16a34a;color:#fff;' : (isCompleted ? 'background:#f1f5f9;color:#475569;' : 'background:#fef3c7;color:#92400e;')}">Contract: ${esc(ctrLabel)}</span>
                            <span class="bp-pill" style="${draftStatus === 'APPROVED' || isCompleted ? 'background:#16a34a;color:#fff;' : (draftStatus === 'CHANGES_REQUESTED' ? 'background:#fee2e2;color:#991b1b;' : 'background:#e0f2fe;color:#0369a1;')}">${esc(catPillText)}</span>
                            <span class="bp-pill" style="${isPaid ? 'background:#16a34a;color:#fff;' : (payStatus === 'QUEUED_IN_BILLING' || payStatus === 'ESCROW_FUNDED' ? 'background:#dbeafe;color:#1e40af;' : 'background:#f1f5f9;color:#475569;')}">Payment: ${esc(payStatus)}</span>
                            ${isBarterDeal ? `<span class="bp-pill" style="background:#f1f5f9;color:#475569;border:1px solid #cbd5e1;">Barter Deal — No Payment Required</span>` : ''}
                        </div>
                        <div style="font-size:13px;color:#334155;">
                            Agreed Budget: <b>${money(agreedBudget)}</b>${gstAmt > 0 ? ` (+ 18% GST ${money(gstAmt)} = <b>${money(totalWithGst)}</b>)` : ''} &bull; Terms: <b>${esc(paymentTerms)}</b>
                        </div>
                        ${delivList.length ? `<div style="display:flex;flex-wrap:wrap;gap:5px;margin-top:6px;">${delivList.map(d => `<span class="bp-pill" style="background:#f8fafc;color:#334155;border:1px solid #cbd5e1;">${esc(d)}</span>`).join('')}</div>` : ''}
                        ${milestoneHtml}
                        ${barterHtml}
                        ${draftSectionHtml}
                        ${(wf.brandRevisionNote || wf.draftFeedback) ? `<div style="font-size:12.5px;color:#b91c1c;margin-top:4px;"><b>Revision Feedback:</b> ${esc(wf.brandRevisionNote || wf.draftFeedback)}</div>` : ''}
                        ${wf.livePostUrl ? `<div style="font-size:12.5px;margin-top:4px;"><b>External / Live Post:</b> <a href="${esc(wf.livePostUrl)}" target="_blank" rel="noopener noreferrer">${esc(wf.livePostUrl)} ↗</a></div>` : ''}
                        ${wf.finalVideoUrl ? `<div style="font-size:12.5px;margin-top:4px;"><b>Final Uploaded Deliverable:</b> <a href="${esc(wf.finalVideoUrl)}" target="_blank" rel="noopener noreferrer">${esc(wf.finalVideoUrl)} ↗</a></div>` : ''}
                        ${Number(wf.reachViews || 0) > 0 ? `<div style="font-size:12.5px;color:#047857;margin-top:4px;"><b>Logged ROI Reach:</b> ${Number(wf.reachViews).toLocaleString('en-IN')} views</div>` : ''}
                        ${wf.razorpayPaymentId ? `<div style="font-size:12.5px;color:#047857;margin-top:4px;"><b>Razorpay Payment ID:</b> <code>${esc(wf.razorpayPaymentId)}</code></div>` : ''}
                        <div class="card-actions" style="margin-top:10px;display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
                            ${isCompleted ? `
                                ${(!isBarterDeal && agreedBudget > 0 && !isPaid) ? `<button type="button" class="button bp-inv-razorpay-pay" data-id="${invId}" data-amt="${totalWithGst}" data-base="${agreedBudget}" data-title="${esc(projectName)}" data-creator="${esc(creatorName)}">Pay with Razorpay (${money(totalWithGst)})</button>` : ''}
                                ${(!isBarterDeal && agreedBudget > 0) ? `<button type="button" class="button secondary" onclick="setPage('billing')">🧾 View Invoice</button>` : ''}
                                <button type="button" class="button secondary" onclick="setPage('reviews')">⭐ Leave Review</button>
                                <button type="button" class="button bp-inv-rehire" data-creator-id="${creatorId}">🔁 Re-Hire Creator</button>
                            ` : `
                                ${contractBtnHtml}
                                ${viewDeliveriesBtnHtml}
                                ${cfg.isEvent ? `<button type="button" class="button bp-inv-complete-event" data-id="${invId}">${esc(cfg.completeLabel)}</button>` : ''}
                                ${canApproveOrChange ? `<button type="button" class="button bp-inv-approve-draft" data-id="${invId}">${esc(cfg.approveLabel)}</button>` : ''}
                                ${!cfg.isEvent && (!cfg.isBarter || Boolean(draftUrl)) ? `<button type="button" class="button secondary bp-inv-req-changes" data-id="${invId}">${esc(cfg.changeLabel)}</button>` : ''}
                                ${(!isBarterDeal && agreedBudget > 0 && !isPaid) ? `<button type="button" class="button bp-inv-razorpay-pay" data-id="${invId}" data-amt="${totalWithGst}" data-base="${agreedBudget}" data-title="${esc(projectName)}" data-creator="${esc(creatorName)}">Pay with Razorpay (${money(totalWithGst)})</button>` : ''}
                                ${(!cfg.isEvent && draftStatus === 'APPROVED') ? `<button type="button" class="button secondary bp-inv-mark-live" data-id="${invId}">🚀 Mark Live &amp; Log Analytics</button>` : ''}
                            `}
                        </div>
                    </article>
                `;
    }

    function bindAcceptedInviteActions(box, tMap, allContracts) {
            const findInv = (id) => cachedAcceptedInvites.find(x => String(x.invitationId || x.id) === String(id));

            box.querySelectorAll('.bp-inv-rehire').forEach(btn => btn.addEventListener('click', () => {
                const cid = Number(btn.dataset.creatorId || 0);
                if (cid > 0 && typeof window.openSendInviteModal === 'function') {
                    window.openSendInviteModal(cid, btn);
                } else if (typeof window.setPage === 'function') {
                    window.setPage('talents');
                }
            }));

            const openContractDrawer = (inv) => {
                const drawer = document.getElementById('bp-contract-drawer');
                const titleEl = document.getElementById('bp-cd-title');
                const bodyEl = document.getElementById('bp-cd-body');
                if (!drawer || !bodyEl) return;
                const invId = inv.invitationId || inv.id;
                const creatorId = inv.creatorId || inv.talentId;
                const t = tMap.get(String(creatorId));
                const creatorName = t?.fullName || ('Creator #' + creatorId);
                const brandName = document.getElementById('brandLabel')?.textContent?.trim() || 'Your Brand';
                const brandEmail = document.getElementById('accountEmailLabel')?.textContent?.trim() || '';
                const projectName = inv.projectName || inv.campaignTitle || 'Brand Collaboration';
                const agreedBudget = Number(inv.agreedBudget != null ? inv.agreedBudget : (Number(inv.negotiatedPrice || 0) > 0 ? inv.negotiatedPrice : (inv.budget || 0)));
                const paymentTerms = inv.paymentTerms || inv.paymentStructure || 'ESCROW_MILESTONE';
                const isBarter = agreedBudget <= 0 || String(paymentTerms).toUpperCase() === 'PRODUCT_BARTER';
                const wf = parseJsonSafe(inv.workflowStateJson);
                const details = parseJsonSafe(inv.categoryDetailsJson);
                const gstApplicable = wf.creatorGstApplicable !== undefined ? Boolean(wf.creatorGstApplicable) : (details.gstApplicable !== false);
                const totalWithGst = isBarter ? 0 : (gstApplicable ? Number((agreedBudget * 1.18).toFixed(2)) : agreedBudget);
                const wfCtrSt = String(wf.contractStatus || '').toUpperCase();
                const isActiveSigned = wfCtrSt === 'ACTIVE_SIGNED' || wfCtrSt === 'SIGNED' || Boolean(wf.contractSigned);
                const isBrandSigned = wfCtrSt === 'BRAND_SIGNED';
                const isLocked = isActiveSigned;
                const defaultScope = wf.contractScope || inv.deliverables || 'Deliver promotional content as specified in campaign brief.';
                const defaultPayText = wf.contractPaymentTerms || (isBarter ? 'Product Barter Collaboration (No cash payout)' : `Agreed Fee: ${money(agreedBudget)} (${gstApplicable ? 'incl. 18% GST = ' + money(totalWithGst) : '0% GST'}) via ${paymentTerms}`);
                const defaultDeadline = wf.contractDeadline || details.goLiveDateTime || inv.contractExpiryDate || 'As per campaign schedule';
                const defaultClauses = wf.contractClauses || '1. Creator agrees to submit draft content for Brand review prior to publishing.\n2. Brand retains promotional usage rights for approved campaign assets.\n3. Both parties agree to adhere to agreed deliverables and timelines.';

                if (titleEl) titleEl.textContent = `${projectName} — Contract`;
                bodyEl.innerHTML = `
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                        <span class="bp-pill" style="${isActiveSigned ? 'background:#16a34a;color:#fff;' : (isBrandSigned ? 'background:#2563eb;color:#fff;' : 'background:#fef3c7;color:#92400e;')}">Status: ${esc(isActiveSigned ? 'ACTIVE_SIGNED' : (isBrandSigned ? 'BRAND_SIGNED' : 'DRAFT'))}</span>
                        ${isActiveSigned ? '<button type="button" id="bp-cd-print" class="button secondary" style="padding:6px 12px;font-size:12px;">🖨 View / Print PDF</button>' : ''}
                    </div>
                    <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;padding:12px;border-radius:10px;background:#f8fafc;border:1px solid #e2e8f0;font-size:12.5px;">
                        <div><strong>Brand:</strong><br>${esc(brandName)}${brandEmail ? `<br><span class="muted">${esc(brandEmail)}</span>` : ''}</div>
                        <div><strong>Creator:</strong><br>${esc(creatorName)}<br><span class="muted">${esc(t?.category || 'Creator')} · ${esc(t?.city || 'Remote')}</span></div>
                        <div><strong>Budget / Terms:</strong><br>${isBarter ? 'Product Barter' : `${money(agreedBudget)}${gstApplicable ? ` (+18% GST = ${money(totalWithGst)})` : ''}`}</div>
                        <div><strong>Deadline:</strong><br>${esc(defaultDeadline)}</div>
                    </div>
                    <label class="bp-field">Deliverables &amp; Scope
                        <textarea id="bp-cd-scope" rows="2" ${isLocked ? 'disabled' : ''}>${esc(defaultScope)}</textarea>
                    </label>
                    <label class="bp-field">Payment / Barter Terms
                        <input id="bp-cd-payment" type="text" value="${esc(defaultPayText)}" ${isLocked ? 'disabled' : ''}>
                    </label>
                    <label class="bp-field">Contract Clauses
                        <textarea id="bp-cd-clauses" rows="4" ${isLocked ? 'disabled' : ''}>${esc(defaultClauses)}</textarea>
                    </label>
                    ${wf.brandSignedBy ? `<div style="padding:10px;border-radius:8px;background:#eff6ff;border:1px solid #bfdbfe;font-size:12.5px;"><strong>Brand Signature:</strong> ${esc(wf.brandSignedBy)} &bull; <span class="muted">${esc(String(wf.brandSignedAt || '').replace('T', ' ').slice(0, 16))}</span></div>` : ''}
                    ${wf.creatorSignedBy ? `<div style="padding:10px;border-radius:8px;background:#f0fdf4;border:1px solid #bbf7d0;font-size:12.5px;"><strong>Creator Signature:</strong> ${esc(wf.creatorSignedBy)} &bull; <span class="muted">${esc(String(wf.contractSignedAt || '').replace('T', ' ').slice(0, 16))}</span></div>` : ''}
                    ${!isLocked ? `
                        <label class="bp-field">Digital Brand Signature (Type Full Name) *
                            <input id="bp-cd-sig" type="text" value="${esc(wf.brandSignedBy || brandName)}" placeholder="Type your full name to sign">
                        </label>
                        <div style="display:flex;gap:8px;justify-content:flex-end;margin-top:4px;">
                            <button type="button" id="bp-cd-sign-btn" class="button">${isBrandSigned ? '↻ Update & Re-Sign (BRAND_SIGNED)' : '✍ Sign & Send to Creator (BRAND_SIGNED)'}</button>
                        </div>
                    ` : '<div style="padding:10px;border-radius:8px;background:#dcfce7;color:#166534;font-size:12.5px;font-weight:700;">✓ Contract is mutually signed (ACTIVE_SIGNED) and locked as read-only.</div>'}
                `;
                drawer.style.display = 'flex';
                document.getElementById('bp-cd-close').onclick = () => { drawer.style.display = 'none'; };
                drawer.onclick = (e) => { if (e.target === drawer) drawer.style.display = 'none'; };
                document.getElementById('bp-cd-print')?.addEventListener('click', () => window.print());
                document.getElementById('bp-cd-sign-btn')?.addEventListener('click', async (e) => {
                    const sig = (document.getElementById('bp-cd-sig')?.value || '').trim();
                    if (!sig) { alert('Please enter your digital signature name.'); return; }
                    const b = e.currentTarget;
                    b.disabled = true;
                    b.textContent = 'Signing...';
                    try {
                        wf.contractStatus = 'BRAND_SIGNED';
                        wf.brandSignedBy = sig;
                        wf.brandSignedAt = new Date().toISOString();
                        wf.contractScope = document.getElementById('bp-cd-scope')?.value.trim() || defaultScope;
                        wf.contractPaymentTerms = document.getElementById('bp-cd-payment')?.value.trim() || defaultPayText;
                        wf.contractDeadline = defaultDeadline;
                        wf.contractClauses = document.getElementById('bp-cd-clauses')?.value.trim() || defaultClauses;
                        await api(`/api/v1/brand/${currentBrandId}/requests/${invId}/workflow`, {
                            method: 'PATCH',
                            body: JSON.stringify({ workflowStateJson: JSON.stringify(wf) })
                        });
                        drawer.style.display = 'none';
                        await loadAcceptedInvitations();
                        if (typeof window.loadMyInvitations === 'function') window.loadMyInvitations({ silent: true });
                    } catch (err) {
                        alert(err.message || 'Could not sign contract.');
                        b.disabled = false;
                        b.textContent = '✍ Sign & Send to Creator (BRAND_SIGNED)';
                    }
                });
            };

            const openDeliveryModal = (inv) => {
                const modal = document.getElementById('bp-delivery-modal');
                const titleEl = document.getElementById('bp-dm-title');
                const bodyEl = document.getElementById('bp-dm-body');
                if (!modal || !bodyEl) return;
                const invId = inv.invitationId || inv.id;
                const creatorId = inv.creatorId || inv.talentId;
                const t = tMap.get(String(creatorId));
                const creatorName = t?.fullName || ('Creator #' + creatorId);
                const projectName = inv.projectName || inv.campaignTitle || 'Brand Collaboration';
                const wf = parseJsonSafe(inv.workflowStateJson);
                const rawDraftUrl = inv.draftUrl || wf.draftUrl || '';
                const draftVideoUrl = wf.draftVideoUrl || (/^\/api\/professional\/videos\/file\//i.test(String(rawDraftUrl)) ? rawDraftUrl : '');
                const draftExtLink = wf.draftLink || (!draftVideoUrl && rawDraftUrl ? rawDraftUrl : '');
                const draftStatus = String(wf.draftStatus || (rawDraftUrl ? 'SUBMITTED' : 'AWAITING_DRAFT')).toUpperCase();
                const hasDraft = Boolean(draftVideoUrl || draftExtLink || rawDraftUrl);
                const caption = wf.draftCaption || wf.submissionNotes || '';
                const versions = Array.isArray(wf.draftVersions) && wf.draftVersions.length
                    ? wf.draftVersions
                    : (hasDraft ? [{ version: 1, url: draftVideoUrl || draftExtLink || rawDraftUrl, submittedAt: wf.draftSubmittedAt || inv.updatedAt || '', caption }] : []);

                if (titleEl) titleEl.textContent = `${projectName} — ${creatorName}`;
                bodyEl.innerHTML = `
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                        <span class="bp-pill" style="${draftStatus === 'APPROVED' ? 'background:#16a34a;color:#fff;' : (draftStatus === 'CHANGES_REQUESTED' ? 'background:#fee2e2;color:#991b1b;' : 'background:#e0f2fe;color:#0369a1;')}">Draft Status: ${esc(draftStatus)}</span>
                    </div>
                    ${draftVideoUrl ? `<video controls src="${esc(draftVideoUrl)}" style="width:100%;max-height:280px;border-radius:10px;background:#000;"></video>` : ''}
                    ${draftExtLink ? `<div style="padding:10px 12px;border-radius:10px;background:#f8fafc;border:1px solid #e2e8f0;font-size:13px;"><strong>Submitted Link:</strong> <a href="${esc(draftExtLink)}" target="_blank" rel="noopener noreferrer">${esc(draftExtLink)} ↗</a></div>` : ''}
                    ${!hasDraft ? `<div style="padding:14px;border-radius:10px;background:#f8fafc;border:1px solid #e2e8f0;color:#64748b;font-size:13px;">No draft video or link submitted by the creator yet.</div>` : ''}
                    ${caption ? `<div style="padding:10px 12px;border-radius:10px;background:#fafaf9;border:1px solid #e7e5e4;font-size:13px;"><strong>Creator Caption / Notes:</strong><br>${esc(caption)}</div>` : ''}
                    ${versions.length ? `<div><strong style="font-size:12.5px;">Version History</strong><div style="display:grid;gap:6px;margin-top:6px;">${versions.map((v, idx) => `<div style="font-size:12px;padding:7px 10px;border-radius:8px;background:#f8fafc;border:1px solid #e2e8f0;"><b>v${esc(v.version || (idx + 1))}</b> ${v.submittedAt ? `· ${esc(String(v.submittedAt).replace('T', ' ').slice(0, 16))}` : ''} ${v.url ? `· <a href="${esc(v.url)}" target="_blank" rel="noopener noreferrer">Open</a>` : ''}</div>`).join('')}</div></div>` : ''}
                    ${hasDraft && draftStatus !== 'APPROVED' ? `
                        <label class="bp-field">Revision Feedback (Required for Request Changes)
                            <textarea id="bp-dm-feedback" rows="3" placeholder="Describe any edits needed...">${esc(wf.brandRevisionNote || wf.draftFeedback || '')}</textarea>
                        </label>
                        <div style="display:flex;gap:8px;justify-content:flex-end;flex-wrap:wrap;">
                            <button type="button" id="bp-dm-req-changes" class="button secondary">✎ Request Changes</button>
                            <button type="button" id="bp-dm-approve" class="button">✓ Approve Draft</button>
                        </div>
                    ` : ''}
                `;
                modal.style.display = 'flex';
                document.getElementById('bp-dm-close').onclick = () => { modal.style.display = 'none'; };
                modal.onclick = (e) => { if (e.target === modal) modal.style.display = 'none'; };
                document.getElementById('bp-dm-req-changes')?.addEventListener('click', async (e) => {
                    const fb = (document.getElementById('bp-dm-feedback')?.value || '').trim();
                    if (!fb) { alert('Please enter feedback explaining the requested changes.'); document.getElementById('bp-dm-feedback')?.focus(); return; }
                    e.currentTarget.disabled = true;
                    wf.draftStatus = 'CHANGES_REQUESTED';
                    wf.brandRevisionNote = fb;
                    wf.draftFeedback = fb;
                    await api(`/api/v1/brand/${currentBrandId}/requests/${invId}/workflow`, {
                        method: 'PATCH',
                        body: JSON.stringify({ workflowStateJson: JSON.stringify(wf) })
                    });
                    modal.style.display = 'none';
                    await loadAcceptedInvitations();
                    await loadContentSummary();
                });
                document.getElementById('bp-dm-approve')?.addEventListener('click', async () => {
                    modal.style.display = 'none';
                    box.querySelector(`.bp-inv-approve-draft[data-id="${invId}"]`)?.click();
                });
            };

            box.querySelectorAll('.bp-inv-contract-drawer').forEach(btn => btn.addEventListener('click', () => {
                const inv = findInv(btn.dataset.id);
                if (inv) openContractDrawer(inv);
            }));
            box.querySelectorAll('.bp-inv-view-deliveries').forEach(btn => btn.addEventListener('click', () => {
                const inv = findInv(btn.dataset.id);
                if (inv) openDeliveryModal(inv);
            }));

            box.querySelectorAll('.bp-inv-make-contract').forEach(btn => btn.addEventListener('click', async () => {
                const inv = findInv(btn.dataset.id);
                if (!inv) return;
                const creatorId = inv.creatorId || inv.talentId;
                const t = tMap.get(String(creatorId));
                const name = t?.fullName || ('Creator #' + creatorId);
                const projectName = inv.projectName || inv.campaignTitle || 'Direct Brand Collaboration';
                const agreedBudget = Number(inv.agreedBudget != null ? inv.agreedBudget : (Number(inv.negotiatedPrice || 0) > 0 ? inv.negotiatedPrice : (inv.budget || 0)));
                if (typeof window.setPage === 'function') window.setPage('contracts');
                if (typeof window.openContractModal === 'function') {
                    await window.openContractModal(null, {
                        talentId: creatorId,
                        title: projectName + ' — ' + name,
                        paymentAmount: agreedBudget,
                        requiresPhysicalShipment: Boolean(inv.requiresPhysicalShipment)
                    });
                }
            }));

            box.querySelectorAll('.bp-inv-razorpay-pay').forEach(btn => btn.addEventListener('click', async () => {
                const inv = findInv(btn.dataset.id);
                if (!inv) return;
                if (!window.EWRazorpay || typeof window.EWRazorpay.checkout !== 'function') {
                    alert('Razorpay Checkout is not loaded.');
                    return;
                }
                const amount = Number(btn.dataset.amt || 0);
                if (!amount || amount <= 0) {
                    alert('Invalid payout amount.');
                    return;
                }
                btn.disabled = true;
                try {
                    const rz = await window.EWRazorpay.checkout({
                        amount,
                        currency: 'INR',
                        receipt: `brand_inv_payout_${inv.id}`,
                        description: `Creator Payout — ${btn.dataset.title} (${btn.dataset.creator})`,
                        buttonEl: btn,
                        metadata: {
                            moduleType: 'BRAND_INVITATION_PAYOUT',
                            brandId: currentBrandId,
                            invitationId: Number(inv.id),
                            creatorId: Number(inv.creatorId || inv.talentId || 0)
                        }
                    });
                    const wf = parseJsonSafe(inv.workflowStateJson);
                    wf.payoutReleased = true;
                    wf.paymentStatus = 'PAID_VIA_RAZORPAY';
                    wf.razorpayPaymentId = rz?.razorpay_payment_id || rz?.paymentId || 'RAZORPAY_PAID';
                    wf.paidAt = new Date().toISOString();
                    const baseAmt = Number(btn.dataset.base || 0);
                    const patchRes = await api(`/api/v1/brand/${currentBrandId}/requests/${inv.id}/workflow`, {
                        method: 'PATCH',
                        body: JSON.stringify({
                            workflowStateJson: JSON.stringify(wf),
                            queueBillingPayout: !wf.billingInvoiceId && baseAmt > 0,
                            gstApplicable: true,
                            payoutAmount: baseAmt
                        })
                    });
                    if (patchRes?.invoice?.id && !wf.billingInvoiceId) {
                        wf.billingInvoiceId = patchRes.invoice.id;
                        await api(`/api/v1/brand/${currentBrandId}/requests/${inv.id}/workflow`, {
                            method: 'PATCH',
                            body: JSON.stringify({ workflowStateJson: JSON.stringify(wf) })
                        });
                    }
                    await loadAcceptedInvitations();
                    await loadContentSummary();
                    if (typeof window.loadMyInvitations === 'function') window.loadMyInvitations({ silent: true });
                    if (typeof window.refreshWorkspaceSummary === 'function') window.refreshWorkspaceSummary();
                } catch (e) {
                    btn.disabled = false;
                    if (!e?.cancelled) alert(e.message || 'Razorpay payment failed.');
                }
            }));

            box.querySelectorAll('.bp-inv-complete-event').forEach(btn => btn.addEventListener('click', async () => {
                const inv = findInv(btn.dataset.id);
                if (!inv) return;
                btn.disabled = true;
                try {
                    const wf = parseJsonSafe(inv.workflowStateJson);
                    wf.eventCompleted = true;
                    wf.eventCompletedAt = new Date().toISOString();
                    await api(`/api/v1/brand/${currentBrandId}/requests/${inv.id}/workflow`, {
                        method: 'PATCH',
                        body: JSON.stringify({ status: 'COMPLETED', workflowStateJson: JSON.stringify(wf) })
                    });
                    await loadAcceptedInvitations();
                    await loadContentSummary();
                    if (typeof window.loadMyInvitations === 'function') window.loadMyInvitations({ silent: true });
                    if (typeof window.refreshWorkspaceSummary === 'function') window.refreshWorkspaceSummary();
                } catch (e) {
                    btn.disabled = false;
                    alert(e.message || 'Could not mark event completed.');
                }
            }));

            box.querySelectorAll('.bp-inv-fund-escrow').forEach(btn => btn.addEventListener('click', async () => {
                const inv = findInv(btn.dataset.id);
                if (!inv) return;
                btn.disabled = true;
                btn.textContent = 'Funding…';
                try {
                    const wf = parseJsonSafe(inv.workflowStateJson);
                    wf.paymentStatus = 'ESCROW_FUNDED';
                    await api(`/api/v1/brand/${currentBrandId}/requests/${inv.id}/workflow`, {
                        method: 'PATCH',
                        body: JSON.stringify({ status: 'HIRED_IN_ESCROW', workflowStateJson: JSON.stringify(wf) })
                    });
                    await loadAcceptedInvitations();
                    await loadContentSummary();
                    if (typeof window.loadMyInvitations === 'function') window.loadMyInvitations({ silent: true });
                    if (typeof window.refreshWorkspaceSummary === 'function') window.refreshWorkspaceSummary();
                } catch (e) {
                    btn.disabled = false;
                    btn.textContent = '🔒 Fund Escrow';
                    alert(e.message || 'Could not fund escrow.');
                }
            }));

            box.querySelectorAll('.bp-inv-approve-draft').forEach(btn => btn.addEventListener('click', async () => {
                const inv = findInv(btn.dataset.id);
                if (!inv) return;
                btn.disabled = true;
                try {
                    const wf = parseJsonSafe(inv.workflowStateJson);
                    wf.draftStatus = 'APPROVED';
                    wf.draftApprovedAt = new Date().toISOString();
                    const creatorId = inv.creatorId || inv.talentId;
                    const projectName = inv.projectName || inv.campaignTitle || 'Brand Collaboration';
                    const matchedCtr = allContracts.find(ct => inv.contractId ? String(ct.id) === String(inv.contractId) : (String(ct.talentId) === String(creatorId) && String(ct.title || '').includes(projectName)));
                    const isCtrSigned = wf.contractStatus === 'SIGNED' || Boolean(wf.contractSigned) || Boolean(matchedCtr && (matchedCtr.professionalSignedAt || ['SIGNED', 'PROFESSIONAL_SIGNED', 'COUNTERSIGNED', 'ACTIVE', 'COMPLETED'].includes(String(matchedCtr.status || '').toUpperCase())));
                    const canQueueBilling = (!inv.contractRequired || isCtrSigned) && !wf.billingInvoiceId && !wf.payoutReleased;
                    const agreedBudget = Number(inv.agreedBudget != null ? inv.agreedBudget : (Number(inv.negotiatedPrice || 0) > 0 ? inv.negotiatedPrice : (inv.budget || 0)));
                    const gstApplicable = wf.creatorGstApplicable !== undefined ? Boolean(wf.creatorGstApplicable) : (wf.creatorGstRegistered !== undefined ? Boolean(wf.creatorGstRegistered) : true);
                    if (canQueueBilling && agreedBudget > 0) {
                        wf.billingQueued = true;
                        wf.paymentStatus = 'QUEUED_FOR_PAYOUT';
                    }
                    const res = await api(`/api/v1/brand/${currentBrandId}/requests/${inv.id}/workflow`, {
                        method: 'PATCH',
                        body: JSON.stringify({
                            workflowStateJson: JSON.stringify(wf),
                            queueBillingPayout: canQueueBilling && agreedBudget > 0,
                            gstApplicable,
                            payoutAmount: agreedBudget
                        })
                    });
                    if (res?.invoice?.id && !wf.billingInvoiceId) {
                        wf.billingInvoiceId = res.invoice.id;
                        await api(`/api/v1/brand/${currentBrandId}/requests/${inv.id}/workflow`, {
                            method: 'PATCH',
                            body: JSON.stringify({ workflowStateJson: JSON.stringify(wf) })
                        });
                    }
                    await loadAcceptedInvitations();
                    await loadContentSummary();
                    if (typeof window.loadMyInvitations === 'function') window.loadMyInvitations({ silent: true });
                    if (typeof window.refreshWorkspaceSummary === 'function') window.refreshWorkspaceSummary();
                } catch (e) {
                    btn.disabled = false;
                    alert(e.message || 'Could not approve draft.');
                }
            }));

            box.querySelectorAll('.bp-inv-req-changes').forEach(btn => btn.addEventListener('click', () => {
                const inv = findInv(btn.dataset.id);
                if (!inv) return;
                openFeedbackModal('Request Changes on Creator Draft', 'Describe what changes are needed in the script or video draft (synced to Professional Dashboard)...', async (feedback) => {
                    const wf = parseJsonSafe(inv.workflowStateJson);
                    wf.draftStatus = 'CHANGES_REQUESTED';
                    wf.brandRevisionNote = feedback;
                    wf.draftFeedback = feedback;
                    await api(`/api/v1/brand/${currentBrandId}/requests/${inv.id}/workflow`, {
                        method: 'PATCH',
                        body: JSON.stringify({ workflowStateJson: JSON.stringify(wf) })
                    });
                    await loadAcceptedInvitations();
                    await loadContentSummary();
                    if (typeof window.loadMyInvitations === 'function') window.loadMyInvitations({ silent: true });
                });
            }));

            box.querySelectorAll('.bp-inv-mark-live').forEach(btn => btn.addEventListener('click', async () => {
                const inv = findInv(btn.dataset.id);
                if (!inv) return;
                const liveUrl = prompt('Enter live post / video URL (optional):', parseJsonSafe(inv.workflowStateJson).livePostUrl || '') || '';
                const reachViews = Number(prompt('Enter total reach / views for Analytics ROI:', '15000') || '0');
                btn.disabled = true;
                try {
                    const wf = parseJsonSafe(inv.workflowStateJson);
                    wf.liveStatus = 'LIVE';
                    if (liveUrl.trim()) wf.livePostUrl = liveUrl.trim();
                    wf.reachViews = reachViews;
                    await api(`/api/v1/brand/${currentBrandId}/requests/${inv.id}/workflow`, {
                        method: 'PATCH',
                        body: JSON.stringify({
                            status: 'COMPLETED',
                            workflowStateJson: JSON.stringify(wf)
                        })
                    });
                    const t = tMap.get(String(inv.creatorId || inv.talentId));
                    logInvitationToAnalytics(inv, t?.fullName, reachViews);
                    await loadAcceptedInvitations();
                    await loadContentSummary();
                    if (typeof window.loadMyInvitations === 'function') window.loadMyInvitations({ silent: true });
                    if (typeof window.loadAnalytics === 'function') window.loadAnalytics();
                } catch (e) {
                    btn.disabled = false;
                    alert(e.message || 'Could not mark collaboration live.');
                }
            }));
    }

    async function focusInvitation(invitationId) {
        if (!currentBrandId && window.brandId) currentBrandId = window.brandId;
        await render(currentBrandId);
        const card = document.querySelector(`[data-bp-invitation-id="${invitationId}"]`);
        if (card) {
            card.scrollIntoView({ behavior: 'smooth', block: 'center' });
            card.style.boxShadow = '0 0 0 3px #f59e0b';
            setTimeout(() => { card.style.boxShadow = ''; }, 2500);
        }
    }

    window.EW_BRAND_PROMOS = { render, focusInvitation };
})();
