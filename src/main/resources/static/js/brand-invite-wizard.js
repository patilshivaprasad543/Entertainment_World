(() => {
    'use strict';

    const CATEGORIES = [
        { key: 'PRODUCT_LAUNCH', icon: '🚀', label: 'Product Launch', desc: 'New launch, embargo & reveal content' },
        { key: 'PRODUCT_REVIEW', icon: '📦', label: 'Product Review / Unboxing', desc: 'Hands-on review & unboxing reels' },
        { key: 'EVENT_APPEARANCE', icon: '🎤', label: 'Event Appearance / Coverage', desc: 'Live attendance, hosting & stories' },
        { key: 'BRAND_COMMERCIAL', icon: '🎬', label: 'Brand Commercial / Ad Shoot', desc: 'Studio or on-location ad shoots' },
        { key: 'GIVEAWAY_FESTIVE', icon: '🎁', label: 'Giveaway / Festive', desc: 'Contests, prizes & seasonal promos' },
        { key: 'BRAND_AMBASSADORSHIP', icon: '👑', label: 'Brand Ambassadorship', desc: 'Ongoing monthly retainer & exclusivity' },
        { key: 'OTHER', icon: '✨', label: 'Other', desc: 'Custom collaboration scope & terms' }
    ];

    const CATEGORY_FIELDS = {
        PRODUCT_LAUNCH: [
            { name: 'productName', label: 'Product Name', type: 'text', placeholder: 'e.g. HydraGlow Serum 30ml' },
            { name: 'productWebsite', label: 'Product Website', type: 'url', placeholder: 'https://...' },
            { name: 'launchDate', label: 'Launch Date', type: 'date' },
            { name: 'embargoDateTime', label: 'Embargo Date & Time', type: 'datetime-local' },
            { name: 'approvalDeadline', label: 'Content Approval Deadline', type: 'date' },
            { name: 'shippingRequired', label: 'Product Shipping Required', type: 'checkbox' },
            { name: 'productDescription', label: 'Product Description', type: 'textarea', full: true, placeholder: 'Key highlights and talking points...' }
        ],
        PRODUCT_REVIEW: [
            { name: 'productDetails', label: 'Product Details', type: 'text', placeholder: 'Variant, SKU, shade or size' },
            { name: 'productDelivery', label: 'Product Delivery Method', type: 'text', placeholder: 'Courier / Self pickup / Digital code' },
            { name: 'reviewDeadline', label: 'Review Submission Deadline', type: 'date' },
            { name: 'reviewGuidelines', label: 'Review Guidelines', type: 'textarea', full: true, placeholder: 'Do’s, don’ts, key points to mention...' }
        ],
        EVENT_APPEARANCE: [
            { name: 'eventName', label: 'Event Name', type: 'text', placeholder: 'e.g. Annual Brand Summit' },
            { name: 'venue', label: 'Venue', type: 'text', placeholder: 'Hall / Hotel / City' },
            { name: 'eventDateTime', label: 'Event Date & Time', type: 'datetime-local' },
            { name: 'appearanceDuration', label: 'Appearance Duration', type: 'text', placeholder: 'e.g. 3 hours' },
            { name: 'travelArrangements', label: 'Travel & Accommodation Arrangements', type: 'textarea', full: true, placeholder: 'Flights, hotel, cab details...' }
        ],
        BRAND_COMMERCIAL: [
            { name: 'shootLocation', label: 'Shoot Location', type: 'text', placeholder: 'Studio name / City' },
            { name: 'shootDate', label: 'Shoot Date', type: 'date' },
            { name: 'usageRights', label: 'Content Usage Rights', type: 'text', placeholder: 'e.g. 6 Months Digital + Paid Ads' },
            { name: 'approvalDeadline', label: 'Approval Deadline', type: 'date' },
            { name: 'shootDetails', label: 'Shoot Details', type: 'textarea', full: true, placeholder: 'Concept, wardrobe, call sheet notes...' }
        ],
        GIVEAWAY_FESTIVE: [
            { name: 'prizeInfo', label: 'Prize Information', type: 'text', placeholder: 'e.g. 5 Gift Hampers worth ₹5,000' },
            { name: 'announcementDate', label: 'Winner Announcement Date', type: 'date' },
            { name: 'participationRules', label: 'Participation Rules', type: 'textarea', full: true, placeholder: 'Follow, tag 2 friends, comment...' },
            { name: 'giveawayDetails', label: 'Giveaway Details', type: 'textarea', full: true, placeholder: 'Theme, festival window, brand hashtags...' }
        ],
        BRAND_AMBASSADORSHIP: [
            { name: 'tenureMonths', label: 'Contract Duration (Months)', type: 'number', placeholder: 'e.g. 6' },
            { name: 'monthlyRetainer', label: 'Monthly Compensation (₹)', type: 'number', placeholder: 'e.g. 25000' },
            { name: 'monthlyDeliverables', label: 'Monthly Deliverables', type: 'text', placeholder: 'e.g. 2 Reels + 4 Stories / month' },
            { name: 'exclusivity', label: 'Exclusivity Requirements', type: 'textarea', full: true, placeholder: 'No competing brands in category during term...' }
        ],
        OTHER: [
            { name: 'otherTimeline', label: 'Expected Timeline / Date', type: 'date' },
            { name: 'otherDetails', label: 'Custom Project Requirements', type: 'textarea', full: true, placeholder: 'Describe the collaboration scope and expectations...' }
        ]
    };

    const PLATFORMS = ['Instagram', 'YouTube', 'TikTok / Shorts', 'Facebook', 'LinkedIn', 'X (Twitter)', 'On-Site / Event', 'Other'];
    const CONTENT_TYPES = ['Reel / Short Video', 'Story', 'Static Post', 'Carousel', 'Long-form Video', 'Unboxing / Review', 'Live Appearance', 'Ad Shoot'];

    const esc = (v) => String(v == null ? '' : v).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#39;');
    const inr = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');

    const state = {
        step: 1,
        talentId: null,
        talent: null,
        triggerBtn: null,
        editingReqId: null,
        campaigns: [],
        category: 'PRODUCT_LAUNCH',
        catDataByKey: {},
        deliverables: [{ platform: 'Instagram', contentType: 'Reel / Short Video', quantity: 1, deadline: '', guidelines: '', approvalRequired: true }]
    };

    function api(path, opts = {}) {
        const brandId = window.ewBrandPortal?.getBrandId ? window.ewBrandPortal.getBrandId() : (typeof window.brandId !== 'undefined' ? window.brandId : 1);
        const jwt = sessionStorage.getItem('ew_brand_jwt');
        return fetch(`/api/v1/brand/${brandId}${path}`, {
            credentials: 'same-origin',
            ...opts,
            headers: {
                'Content-Type': 'application/json',
                ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}),
                ...(opts.headers || {})
            }
        }).then(async r => {
            const text = await r.text();
            let data = null;
            try { data = text ? JSON.parse(text) : null; } catch (_) { data = text; }
            if (!r.ok) throw new Error((data && (data.detail || data.message || data.error)) || `Request failed (${r.status})`);
            return data;
        });
    }

    function injectStyles() {
        if (document.getElementById('ewiw-styles')) return;
        const s = document.createElement('style');
        s.id = 'ewiw-styles';
        s.textContent = `
            .ewiw-overlay{position:fixed;inset:0;z-index:99992;background:rgba(15,23,42,.58);display:flex;align-items:center;justify-content:center;padding:14px}
            .ewiw-box{width:min(100%,860px);max-height:94vh;display:flex;flex-direction:column;background:#fff;border-radius:18px;box-shadow:0 24px 64px rgba(15,23,42,.32);overflow:hidden}
            .ewiw-hdr{padding:16px 22px;border-bottom:1px solid #e7e2da;background:#faf7f2;display:flex;justify-content:space-between;align-items:center;gap:12px}
            .ewiw-pro{display:flex;align-items:center;gap:12px}
            .ewiw-avatar{width:46px;height:46px;border-radius:50%;background:#ffe4e6;color:#be123c;font-weight:900;display:grid;place-items:center;overflow:hidden;border:2px solid #fecdd3;flex-shrink:0}
            .ewiw-avatar img{width:100%;height:100%;object-fit:cover}
            .ewiw-steps{display:grid;grid-template-columns:repeat(4,1fr);gap:6px;padding:12px 22px;border-bottom:1px solid #f1ede7;background:#fff}
            .ewiw-step{display:flex;align-items:center;gap:7px;padding:7px 10px;border-radius:9px;border:1px solid #e2e8f0;background:#f8fafc;color:#64748b;font-size:12px;font-weight:700;cursor:pointer}
            .ewiw-step .n{width:20px;height:20px;border-radius:50%;background:#e2e8f0;color:#334155;display:inline-flex;align-items:center;justify-content:center;font-size:11px;flex-shrink:0}
            .ewiw-step.is-active{background:#fff1f2;border-color:#be123c;color:#9f1239}
            .ewiw-step.is-active .n{background:#be123c;color:#fff}
            .ewiw-step.is-done{background:#f0fdf4;border-color:#86efac;color:#166534}
            .ewiw-step.is-done .n{background:#16a34a;color:#fff}
            .ewiw-body{overflow-y:auto;padding:18px 22px;flex:1;display:grid;gap:14px}
            .ewiw-cat-grid{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:10px}
            .ewiw-cat-card{padding:11px;border-radius:12px;border:1.5px solid #e2e8f0;background:#fff;text-align:left;cursor:pointer;transition:border-color .14s,background .14s}
            .ewiw-cat-card.is-selected{border-color:#be123c;background:#fff1f2;box-shadow:0 4px 12px rgba(190,18,60,.12)}
            .ewiw-cat-card .ic{font-size:20px;margin-bottom:4px}
            .ewiw-cat-card .lb{font-size:12.5px;font-weight:800;color:#0f172a}
            .ewiw-cat-card .ds{font-size:11px;color:#64748b;margin-top:2px;line-height:1.3}
            .ewiw-grid2{display:grid;grid-template-columns:1fr 1fr;gap:10px}
            .ewiw-box-sec{padding:12px;border-radius:12px;background:#faf8f5;border:1px solid #ece6de;display:grid;gap:10px}
            .ewiw-deliv-row{background:#fff;border:1px solid #e2e8f0;border-radius:10px;padding:10px;display:grid;grid-template-columns:1.1fr 1.2fr .6fr 1fr;gap:8px;align-items:end}
            .ewiw-summary-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px}
            .ewiw-sum-card{padding:10px 12px;border-radius:10px;border:1px solid #ece6de;background:#faf8f5;font-size:12.5px}
            .ewiw-sum-card strong{display:block;font-size:11px;color:#64748b;text-transform:uppercase;letter-spacing:.05em;margin-bottom:3px}
            .ewiw-ftr{padding:12px 22px;border-top:1px solid #e7e2da;background:#faf7f2;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap}
            .ewiw-err{color:#b91c1c;background:#fef2f2;border:1px solid #fecaca;padding:8px 12px;border-radius:8px;font-size:12.5px;font-weight:600}
            @media(max-width:740px){.ewiw-steps{grid-template-columns:1fr 1fr}.ewiw-cat-grid{grid-template-columns:1fr 1fr}.ewiw-grid2,.ewiw-deliv-row,.ewiw-summary-grid{grid-template-columns:1fr}}
        `;
        document.head.appendChild(s);
    }

    function ensureModal() {
        let overlay = document.getElementById('ewiw-overlay');
        if (overlay) return overlay;
        injectStyles();
        overlay = document.createElement('div');
        overlay.id = 'ewiw-overlay';
        overlay.className = 'ewiw-overlay';
        overlay.hidden = true;
        overlay.innerHTML = `
            <div class="ewiw-box">
                <div class="ewiw-hdr">
                    <div class="ewiw-pro">
                        <div class="ewiw-avatar" id="ewiw-avatar">P</div>
                        <div>
                            <div style="font-size:11px;font-weight:800;letter-spacing:.07em;color:#be123c;text-transform:uppercase" id="ewiw-mode-lbl">Invite to Project</div>
                            <h2 id="ewiw-pro-name" style="margin:0;font-size:17px">Professional</h2>
                            <div id="ewiw-pro-meta" class="muted" style="font-size:12px"></div>
                        </div>
                    </div>
                    <button type="button" class="button secondary" id="ewiw-close-btn" style="padding:5px 10px">✕</button>
                </div>
                <div class="ewiw-steps">
                    <button type="button" class="ewiw-step is-active" data-ewiw-step="1"><span class="n">1</span><span>Collaboration Details</span></button>
                    <button type="button" class="ewiw-step" data-ewiw-step="2"><span class="n">2</span><span>Project Requirements</span></button>
                    <button type="button" class="ewiw-step" data-ewiw-step="3"><span class="n">3</span><span>Deal &amp; Agreement</span></button>
                    <button type="button" class="ewiw-step" data-ewiw-step="4"><span class="n">4</span><span>Review &amp; Send</span></button>
                </div>
                <div class="ewiw-body">
                    <div id="ewiw-err" class="ewiw-err" hidden></div>

                    <!-- STEP 1 -->
                    <div data-ewiw-panel="1" style="display:grid;gap:14px">
                        <div>
                            <div style="font-weight:800;font-size:13px;margin-bottom:8px">Collaboration Category *</div>
                            <div class="ewiw-cat-grid" id="ewiw-cat-grid">
                                ${CATEGORIES.map(c => `
                                    <button type="button" class="ewiw-cat-card${c.key === 'PRODUCT_LAUNCH' ? ' is-selected' : ''}" data-ewiw-cat="${c.key}">
                                        <div class="ic">${c.icon}</div>
                                        <div class="lb">${esc(c.label)}</div>
                                        <div class="ds">${esc(c.desc)}</div>
                                    </button>`).join('')}
                            </div>
                        </div>
                        <div class="ewiw-grid2">
                            <label class="field">Select Existing Campaign (Optional)
                                <select id="ewiw-camp-sel"><option value="">Direct Brand Collaboration</option></select>
                            </label>
                            <label class="field">Project / Campaign Name *
                                <input id="ewiw-proj-title" placeholder="e.g. Summer Launch Reel Campaign">
                            </label>
                        </div>
                        <div class="ewiw-box-sec">
                            <div style="font-size:11.5px;font-weight:800;letter-spacing:.06em;color:#9a3412;text-transform:uppercase" id="ewiw-dyn-title">Category Details</div>
                            <div id="ewiw-dyn-fields" class="ewiw-grid2"></div>
                        </div>
                    </div>

                    <!-- STEP 2 -->
                    <div data-ewiw-panel="2" hidden style="display:grid;gap:14px">
                        <div class="ewiw-box-sec">
                            <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px">
                                <div style="font-weight:800;font-size:13px">Deliverables Builder</div>
                                <button type="button" class="button secondary" id="ewiw-add-deliv" style="padding:5px 10px;font-size:12px">+ Add Deliverable</button>
                            </div>
                            <div id="ewiw-deliv-list" style="display:grid;gap:8px"></div>
                        </div>
                        <div class="ewiw-box-sec">
                            <div style="font-weight:800;font-size:13px">Work Mode</div>
                            <div class="ewiw-grid2">
                                <label class="field">Work Mode *
                                    <select id="ewiw-work-mode">
                                        <option value="Remote">Remote</option>
                                        <option value="On-Site / Studio">On-Site / Studio</option>
                                        <option value="Hybrid">Hybrid</option>
                                    </select>
                                </label>
                                <label class="field" id="ewiw-wm-date-wrap" hidden>Shoot / Event Date
                                    <input id="ewiw-wm-date" type="date">
                                </label>
                            </div>
                            <label class="field" id="ewiw-wm-loc-wrap" hidden>Location / Studio Address
                                <input id="ewiw-wm-loc" placeholder="Venue, studio name, city...">
                            </label>
                        </div>
                    </div>

                    <!-- STEP 3 -->
                    <div data-ewiw-panel="3" hidden style="display:grid;gap:14px">
                        <div class="ewiw-box-sec">
                            <div style="font-weight:800;font-size:13px">Payment Structure</div>
                            <div class="ewiw-grid2">
                                <label class="field">Structure *
                                    <select id="ewiw-pay-struct">
                                        <option value="HYBRID_CASH_PRODUCT">Hybrid (Cash + Free Product)</option>
                                        <option value="ESCROW_MILESTONE">Escrow Milestone</option>
                                        <option value="DIRECT_PAYMENT">Direct Payment (UPI / Bank)</option>
                                        <option value="PRODUCT_BARTER">Product Barter</option>
                                        <option value="MONTHLY_ESCROW_RETAINER">Monthly Escrow Retainer</option>
                                    </select>
                                </label>
                                <label class="field">Total Offer Budget (₹) *
                                    <input id="ewiw-budget" type="number" min="0" step="1" placeholder="15000">
                                </label>
                                <label class="field" id="ewiw-cash-wrap">Cash Component (₹) <span class="muted" style="font-weight:400">(optional)</span>
                                    <input id="ewiw-cash" type="number" min="0" step="1" placeholder="10000">
                                </label>
                                <label class="field" id="ewiw-prodval-wrap">Product Value (₹) <span class="muted" style="font-weight:400">(optional)</span>
                                    <input id="ewiw-prodval" type="number" min="0" step="1" placeholder="5000">
                                </label>
                                <label class="field">Payment Due Date <span class="muted" style="font-weight:400">(optional)</span>
                                    <input id="ewiw-due-date" type="date">
                                </label>
                                <label class="field">Payment Milestones <span class="muted" style="font-weight:400">(optional)</span>
                                    <input id="ewiw-milestones" placeholder="e.g. 50% advance, 50% on approval">
                                </label>
                            </div>
                            <label style="display:flex;align-items:center;gap:8px;font-size:12.5px;font-weight:600">
                                <input type="checkbox" id="ewiw-negotiable" style="width:auto"> Budget is negotiable
                            </label>
                            <div id="ewiw-agreed-readout" style="font-size:13px;font-weight:800;color:#9a3412"></div>
                        </div>

                        <div class="ewiw-box-sec">
                            <div style="font-weight:800;font-size:13px">Agreement &amp; Tax Treatment</div>
                            <div class="ewiw-grid2">
                                <label class="field">Content Usage Rights <span class="muted" style="font-weight:400">(optional)</span>
                                    <input id="ewiw-usage" placeholder="e.g. Organic + Paid 6 months">
                                </label>
                                <label class="field">Exclusivity Terms <span class="muted" style="font-weight:400">(optional)</span>
                                    <input id="ewiw-excl" placeholder="e.g. Non-exclusive / 30 days category">
                                </label>
                                <label class="field">Cancellation Policy <span class="muted" style="font-weight:400">(optional)</span>
                                    <input id="ewiw-cancel" placeholder="e.g. 48 hrs notice before shoot">
                                </label>
                                <label class="field" id="ewiw-gstin-wrap" hidden>GSTIN / Invoice Details
                                    <input id="ewiw-gstin" placeholder="Optional GSTIN or billing notes">
                                </label>
                            </div>
                            <label style="display:flex;align-items:center;gap:8px;font-size:12.5px;font-weight:600">
                                <input type="checkbox" id="ewiw-contract-req" style="width:auto"> Require Digital E-Sign Agreement
                            </label>
                            <label style="display:flex;align-items:center;gap:8px;font-size:12.5px;font-weight:600">
                                <input type="checkbox" id="ewiw-gst" style="width:auto"> GST Applicable on this transaction (do not assume 18% unless applicable)
                            </label>
                        </div>

                        <label class="field">Invitation Message
                            <textarea id="ewiw-message" rows="3" placeholder="Customize your invitation message..."></textarea>
                        </label>
                    </div>

                    <!-- STEP 4 -->
                    <div data-ewiw-panel="4" hidden style="display:grid;gap:12px">
                        <div id="ewiw-review-summary" class="ewiw-summary-grid"></div>
                    </div>
                </div>
                <div class="ewiw-ftr">
                    <button type="button" class="button secondary" id="ewiw-prev-btn" hidden>← Back</button>
                    <div style="display:flex;gap:8px;margin-left:auto">
                        <button type="button" class="button secondary" id="ewiw-cancel-btn">Cancel</button>
                        <button type="button" class="button" id="ewiw-next-btn">Next Step →</button>
                        <button type="button" class="button" id="ewiw-submit-btn" hidden>Send Invitation</button>
                    </div>
                </div>
            </div>`;
        document.body.appendChild(overlay);
        wireEvents();
        return overlay;
    }

    function wireEvents() {
        const close = () => { document.getElementById('ewiw-overlay').hidden = true; };
        document.getElementById('ewiw-close-btn').onclick = close;
        document.getElementById('ewiw-cancel-btn').onclick = close;

        document.querySelectorAll('[data-ewiw-step]').forEach(btn => {
            btn.onclick = () => {
                const target = Number(btn.dataset.ewiwStep);
                if (target < state.step || validateStep(state.step)) goToStep(target);
            };
        });
        document.getElementById('ewiw-prev-btn').onclick = () => goToStep(Math.max(1, state.step - 1));
        document.getElementById('ewiw-next-btn').onclick = () => {
            if (validateStep(state.step)) goToStep(Math.min(4, state.step + 1));
        };
        document.getElementById('ewiw-submit-btn').onclick = submitInvite;

        document.querySelectorAll('[data-ewiw-cat]').forEach(card => {
            card.onclick = () => {
                saveDynamicFields();
                state.category = card.dataset.ewiwCat;
                document.querySelectorAll('[data-ewiw-cat]').forEach(c => c.classList.toggle('is-selected', c === card));
                renderDynamicFields();
            };
        });

        document.getElementById('ewiw-camp-sel').onchange = (e) => {
            const c = state.campaigns.find(x => String(x.id) === String(e.target.value));
            if (!c) return;
            if (c.title) document.getElementById('ewiw-proj-title').value = c.title;
            if (Number(c.budgetPerTalent || 0) > 0 && document.getElementById('ewiw-pay-struct').value !== 'PRODUCT_BARTER') {
                document.getElementById('ewiw-budget').value = Math.round(Number(c.budgetPerTalent));
            }
            if (c.deliverables) {
                state.deliverables = [{ platform: 'Instagram', contentType: c.deliverables, quantity: 1, deadline: '', guidelines: c.brief || '', approvalRequired: true }];
                renderDeliverables();
            }
            updateAgreedReadout();
        };

        document.getElementById('ewiw-add-deliv').onclick = () => {
            state.deliverables.push({ platform: 'Instagram', contentType: 'Story', quantity: 1, deadline: '', guidelines: '', approvalRequired: true });
            renderDeliverables();
        };

        document.getElementById('ewiw-work-mode').onchange = syncWorkMode;
        document.getElementById('ewiw-pay-struct').onchange = syncPaymentFields;
        document.getElementById('ewiw-budget').oninput = updateAgreedReadout;
        document.getElementById('ewiw-gst').onchange = () => {
            document.getElementById('ewiw-gstin-wrap').hidden = !document.getElementById('ewiw-gst').checked;
        };
    }

    function saveDynamicFields() {
        const cur = state.catDataByKey[state.category] || {};
        document.querySelectorAll('#ewiw-dyn-fields [data-dyn-name]').forEach(el => {
            cur[el.dataset.dynName] = el.type === 'checkbox' ? Boolean(el.checked) : el.value;
        });
        state.catDataByKey[state.category] = cur;
    }

    function renderDynamicFields() {
        const fields = CATEGORY_FIELDS[state.category] || [];
        const saved = state.catDataByKey[state.category] || {};
        const meta = CATEGORIES.find(c => c.key === state.category);
        document.getElementById('ewiw-dyn-title').textContent = `${meta?.icon || ''} ${meta?.label || ''} Details`;
        const box = document.getElementById('ewiw-dyn-fields');
        box.innerHTML = fields.map(f => {
            const val = saved[f.name] ?? '';
            const span = f.full ? 'style="grid-column:1 / -1"' : '';
            if (f.type === 'textarea') {
                return `<label class="field" ${span}>${esc(f.label)}<textarea data-dyn-name="${f.name}" rows="2" placeholder="${esc(f.placeholder || '')}">${esc(val)}</textarea></label>`;
            }
            if (f.type === 'checkbox') {
                return `<label style="display:flex;align-items:center;gap:8px;font-size:12.5px;font-weight:600;padding-top:18px" ${span}><input type="checkbox" data-dyn-name="${f.name}" ${val ? 'checked' : ''} style="width:auto"> ${esc(f.label)}</label>`;
            }
            return `<label class="field" ${span}>${esc(f.label)}<input type="${f.type}" data-dyn-name="${f.name}" value="${esc(val)}" placeholder="${esc(f.placeholder || '')}"></label>`;
        }).join('');
    }

    function renderDeliverables() {
        const box = document.getElementById('ewiw-deliv-list');
        box.innerHTML = state.deliverables.map((d, i) => `
            <div class="ewiw-deliv-row">
                <label class="field" style="font-size:11.5px">Platform
                    <select data-di="${i}" data-df="platform">${PLATFORMS.map(p => `<option ${d.platform === p ? 'selected' : ''}>${esc(p)}</option>`).join('')}</select>
                </label>
                <label class="field" style="font-size:11.5px">Content Type
                    <input list="ewiw-ct-list" data-di="${i}" data-df="contentType" value="${esc(d.contentType || '')}">
                </label>
                <label class="field" style="font-size:11.5px">Qty
                    <input type="number" min="1" data-di="${i}" data-df="quantity" value="${Number(d.quantity || 1)}">
                </label>
                <label class="field" style="font-size:11.5px">Deadline
                    <input type="date" data-di="${i}" data-df="deadline" value="${esc(d.deadline || '')}">
                </label>
                <input style="grid-column:1 / span 3;font-size:12px" placeholder="Content guidelines (optional)" data-di="${i}" data-df="guidelines" value="${esc(d.guidelines || '')}">
                <div style="display:flex;align-items:center;justify-content:space-between;gap:6px">
                    <label style="font-size:11px;display:flex;align-items:center;gap:4px"><input type="checkbox" data-di="${i}" data-df="approvalRequired" ${d.approvalRequired !== false ? 'checked' : ''} style="width:auto"> Approval</label>
                    ${state.deliverables.length > 1 ? `<button type="button" class="button secondary" style="padding:3px 7px;font-size:11px;color:#b91c1c" data-rm-deliv="${i}">✕</button>` : ''}
                </div>
            </div>`).join('') + `<datalist id="ewiw-ct-list">${CONTENT_TYPES.map(c => `<option value="${esc(c)}"></option>`).join('')}</datalist>`;

        box.querySelectorAll('[data-di]').forEach(el => {
            el.onchange = el.oninput = () => {
                const idx = Number(el.dataset.di);
                state.deliverables[idx][el.dataset.df] = el.type === 'checkbox' ? Boolean(el.checked) : el.value;
            };
        });
        box.querySelectorAll('[data-rm-deliv]').forEach(btn => btn.onclick = () => {
            state.deliverables.splice(Number(btn.dataset.rmDeliv), 1);
            renderDeliverables();
        });
    }

    function syncWorkMode() {
        const wm = document.getElementById('ewiw-work-mode').value;
        const onSite = wm !== 'Remote';
        document.getElementById('ewiw-wm-loc-wrap').hidden = !onSite;
        document.getElementById('ewiw-wm-date-wrap').hidden = !onSite;
    }

    function syncPaymentFields() {
        const ps = document.getElementById('ewiw-pay-struct').value;
        document.getElementById('ewiw-cash-wrap').hidden = (ps === 'PRODUCT_BARTER');
        document.getElementById('ewiw-prodval-wrap').hidden = (ps !== 'HYBRID_CASH_PRODUCT' && ps !== 'PRODUCT_BARTER');
        if (ps === 'PRODUCT_BARTER') document.getElementById('ewiw-budget').value = '0';
        updateAgreedReadout();
    }

    function updateAgreedReadout() {
        const ps = document.getElementById('ewiw-pay-struct').value;
        const b = Number(document.getElementById('ewiw-budget').value || 0);
        document.getElementById('ewiw-agreed-readout').textContent = ps === 'PRODUCT_BARTER'
            ? 'Agreed Payment: Product Barter (₹0 Cash)'
            : `Agreed Payment Amount: ${inr(b)}`;
    }

    function deliverablesSummaryString() {
        return state.deliverables
            .filter(d => d.contentType || d.platform)
            .map(d => `${Number(d.quantity || 1)} ${d.platform || ''} ${d.contentType || ''}`.trim())
            .join(', ');
    }

    function goToStep(n) {
        saveDynamicFields();
        state.step = n;
        document.querySelectorAll('[data-ewiw-panel]').forEach(p => { p.hidden = Number(p.dataset.ewiwPanel) !== n; });
        document.querySelectorAll('[data-ewiw-step]').forEach(s => {
            const sn = Number(s.dataset.ewiwStep);
            s.classList.toggle('is-active', sn === n);
            s.classList.toggle('is-done', sn < n);
        });
        document.getElementById('ewiw-prev-btn').hidden = (n === 1);
        document.getElementById('ewiw-next-btn').hidden = (n === 4);
        document.getElementById('ewiw-submit-btn').hidden = (n !== 4);
        document.getElementById('ewiw-submit-btn').textContent = state.editingReqId ? 'Save Changes' : 'Send Invitation';
        document.getElementById('ewiw-err').hidden = true;
        if (n === 4) renderReview();
    }

    function validateStep(n) {
        const err = document.getElementById('ewiw-err');
        const fail = (m) => { err.textContent = m; err.hidden = false; return false; };
        err.hidden = true;
        if (n === 1 && !document.getElementById('ewiw-proj-title').value.trim()) {
            return fail('Please enter a Project / Campaign Name.');
        }
        if (n === 3) {
            const ps = document.getElementById('ewiw-pay-struct').value;
            const b = Number(document.getElementById('ewiw-budget').value || 0);
            if (ps !== 'PRODUCT_BARTER' && b <= 0) return fail('Please enter a Total Offer Budget greater than ₹0.');
        }
        return true;
    }

    function renderReview() {
        const cat = CATEGORIES.find(c => c.key === state.category);
        const ps = document.getElementById('ewiw-pay-struct').value;
        const b = Number(document.getElementById('ewiw-budget').value || 0);
        const box = document.getElementById('ewiw-review-summary');
        box.innerHTML = `
            <div class="ewiw-sum-card"><strong>Professional</strong>${esc(state.talent?.fullName || 'Creator #' + state.talentId)}</div>
            <div class="ewiw-sum-card"><strong>Collaboration Category</strong>${esc((cat?.icon || '') + ' ' + (cat?.label || state.category))}</div>
            <div class="ewiw-sum-card"><strong>Project Name</strong>${esc(document.getElementById('ewiw-proj-title').value.trim())}</div>
            <div class="ewiw-sum-card"><strong>Work Mode</strong>${esc(document.getElementById('ewiw-work-mode').value)}</div>
            <div class="ewiw-sum-card" style="grid-column:1 / -1"><strong>Deliverables</strong>${esc(deliverablesSummaryString() || 'To be discussed')}</div>
            <div class="ewiw-sum-card"><strong>Budget &amp; Payment</strong>${ps === 'PRODUCT_BARTER' ? 'Product Barter (₹0 Cash)' : inr(b)} · ${esc(ps.replaceAll('_', ' '))}</div>
            <div class="ewiw-sum-card"><strong>Agreement &amp; GST</strong>${document.getElementById('ewiw-contract-req').checked ? 'E-Sign Contract Required' : 'Standard Terms'} · ${document.getElementById('ewiw-gst').checked ? 'GST Applicable' : 'No GST auto-applied'}</div>
            <div class="ewiw-sum-card" style="grid-column:1 / -1"><strong>Message</strong>${esc(document.getElementById('ewiw-message').value.trim() || '—')}</div>
        `;
    }

    async function submitInvite() {
        saveDynamicFields();
        const btn = document.getElementById('ewiw-submit-btn');
        const err = document.getElementById('ewiw-err');
        const ps = document.getElementById('ewiw-pay-struct').value;
        const budget = ps === 'PRODUCT_BARTER' ? 0 : Number(document.getElementById('ewiw-budget').value || 0);
        const catDetails = {
            ...(state.catDataByKey[state.category] || {}),
            deliverableItems: state.deliverables,
            workLocation: document.getElementById('ewiw-wm-loc').value.trim(),
            workShootDate: document.getElementById('ewiw-wm-date').value,
            cashComponent: document.getElementById('ewiw-cash').value || '',
            productValue: document.getElementById('ewiw-prodval').value || '',
            paymentDueDate: document.getElementById('ewiw-due-date').value,
            paymentMilestones: document.getElementById('ewiw-milestones').value.trim(),
            negotiableBudget: document.getElementById('ewiw-negotiable').checked,
            usageRights: document.getElementById('ewiw-usage').value.trim(),
            exclusivityTerms: document.getElementById('ewiw-excl').value.trim(),
            cancellationPolicy: document.getElementById('ewiw-cancel').value.trim(),
            gstApplicable: document.getElementById('ewiw-gst').checked,
            gstinDetails: document.getElementById('ewiw-gstin').value.trim()
        };

        const payload = {
            talentId: state.talentId,
            campaignId: document.getElementById('ewiw-camp-sel').value ? Number(document.getElementById('ewiw-camp-sel').value) : null,
            campaignTitle: document.getElementById('ewiw-proj-title').value.trim() || 'Brand Collaboration',
            budget,
            workMode: document.getElementById('ewiw-work-mode').value || 'Remote',
            deliverables: deliverablesSummaryString(),
            message: document.getElementById('ewiw-message').value.trim(),
            requiresPhysicalShipment: Boolean(catDetails.shippingRequired),
            collaborationCategory: state.category,
            paymentStructure: ps,
            contractRequired: Boolean(document.getElementById('ewiw-contract-req').checked),
            categoryDetailsJson: JSON.stringify(catDetails)
        };

        btn.disabled = true;
        btn.textContent = state.editingReqId ? 'Saving…' : 'Sending…';
        try {
            if (state.editingReqId) {
                await api(`/requests/${state.editingReqId}`, { method: 'PUT', body: JSON.stringify(payload) });
            } else {
                await api('/requests', { method: 'POST', body: JSON.stringify(payload) });
                if (state.triggerBtn) {
                    state.triggerBtn.disabled = true;
                    state.triggerBtn.textContent = '✓ Invited';
                }
            }
            document.getElementById('ewiw-overlay').hidden = true;
            if (typeof window.loadMyInvitations === 'function') window.loadMyInvitations({ silent: true });
            if (typeof window.refreshWorkspaceSummary === 'function') window.refreshWorkspaceSummary();
        } catch (ex) {
            err.textContent = ex.message || 'Could not send invitation.';
            err.hidden = false;
        } finally {
            btn.disabled = false;
            btn.textContent = state.editingReqId ? 'Save Changes' : 'Send Invitation';
        }
    }

    async function open(talentId, triggerBtn, existingReq = null) {
        ensureModal();
        state.talentId = Number(talentId);
        state.triggerBtn = triggerBtn || null;
        state.editingReqId = existingReq ? existingReq.id : null;
        state.catDataByKey = {};

        let talents = window.allTalents || [];
        if (!talents.length) {
            try { talents = await api('/talents'); } catch (_) { talents = []; }
        }
        state.talent = talents.find(x => Number(x.id) === state.talentId) || null;
        const name = state.talent?.fullName || ('Creator #' + state.talentId);
        document.getElementById('ewiw-mode-lbl').textContent = existingReq ? 'Edit Pending Invitation' : 'Invite to Project';
        document.getElementById('ewiw-pro-name').textContent = name;
        document.getElementById('ewiw-pro-meta').textContent = state.talent
            ? [state.talent.category, state.talent.specialty, state.talent.city].filter(Boolean).join(' · ')
            : 'Brand Collaboration Invitation';
        const av = document.getElementById('ewiw-avatar');
        const photo = state.talent?.photoUrl || state.talent?.avatarUrl || '';
        av.innerHTML = photo ? `<img src="${esc(photo)}" alt="${esc(name)}">` : esc(name.slice(0, 2).toUpperCase());

        try {
            state.campaigns = await api('/campaigns');
        } catch (_) { state.campaigns = []; }
        const sel = document.getElementById('ewiw-camp-sel');
        sel.innerHTML = '<option value="">Direct Brand Collaboration</option>' +
            state.campaigns.filter(c => String(c.status || '').toUpperCase() !== 'CANCELLED')
                .map(c => `<option value="${c.id}">${esc(c.title)}</option>`).join('');

        let parsed = {};
        try { parsed = existingReq?.categoryDetailsJson ? JSON.parse(existingReq.categoryDetailsJson) : {}; } catch (_) {}
        state.category = existingReq?.collaborationCategory || 'PRODUCT_LAUNCH';
        state.catDataByKey[state.category] = { ...parsed };
        state.deliverables = Array.isArray(parsed.deliverableItems) && parsed.deliverableItems.length
            ? parsed.deliverableItems
            : [{ platform: 'Instagram', contentType: existingReq?.deliverables || 'Reel / Short Video', quantity: 1, deadline: '', guidelines: '', approvalRequired: true }];

        document.querySelectorAll('[data-ewiw-cat]').forEach(c => c.classList.toggle('is-selected', c.dataset.ewiwCat === state.category));
        document.getElementById('ewiw-camp-sel').value = existingReq?.campaignId || '';
        document.getElementById('ewiw-proj-title').value = existingReq?.campaignTitle || '';
        document.getElementById('ewiw-work-mode').value = existingReq?.workMode || 'Remote';
        document.getElementById('ewiw-wm-loc').value = parsed.workLocation || '';
        document.getElementById('ewiw-wm-date').value = parsed.workShootDate || '';
        document.getElementById('ewiw-pay-struct').value = existingReq?.paymentStructure || 'HYBRID_CASH_PRODUCT';
        const defaultBudget = existingReq?.budget ?? (Number(state.talent?.baseRate || 0) > 0 ? Math.round(Number(state.talent.baseRate)) : 15000);
        document.getElementById('ewiw-budget').value = String(defaultBudget);
        document.getElementById('ewiw-cash').value = parsed.cashComponent || '';
        document.getElementById('ewiw-prodval').value = parsed.productValue || '';
        document.getElementById('ewiw-due-date').value = parsed.paymentDueDate || '';
        document.getElementById('ewiw-milestones').value = parsed.paymentMilestones || '';
        document.getElementById('ewiw-negotiable').checked = Boolean(parsed.negotiableBudget);
        document.getElementById('ewiw-usage').value = parsed.usageRights || '';
        document.getElementById('ewiw-excl').value = parsed.exclusivityTerms || '';
        document.getElementById('ewiw-cancel').value = parsed.cancellationPolicy || '';
        document.getElementById('ewiw-contract-req').checked = Boolean(existingReq?.contractRequired);
        document.getElementById('ewiw-gst').checked = Boolean(parsed.gstApplicable); // Unchecked by default!
        document.getElementById('ewiw-gstin-wrap').hidden = !Boolean(parsed.gstApplicable);
        document.getElementById('ewiw-gstin').value = parsed.gstinDetails || '';
        document.getElementById('ewiw-message').value = existingReq?.message
            || `Hi ${name}, we’d love to collaborate with you on our upcoming campaign. Please review the scope, deliverables, and budget and let us know your availability!`;

        renderDynamicFields();
        renderDeliverables();
        syncWorkMode();
        syncPaymentFields();
        goToStep(1);
        document.getElementById('ewiw-overlay').hidden = false;
    }

    window.EWInviteWizard = { open, openEdit: (req, t) => open(req.talentId, null, req) };
})();
