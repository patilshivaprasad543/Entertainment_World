(() => {
    'use strict';

    const OFFER_CATEGORIES = [
        'Discount / Sale',
        'Buy 1 Get 1',
        'Free Gift',
        'Cashback',
        'Special Combo',
        'Festival Offer',
        'New Product Launch',
        'Other'
    ];

    const DISCOUNT_TYPES = [
        ['DISCOUNT_PCT', 'Percentage Discount (%)', 'PCT'],
        ['FLAT_OFF', 'Fixed Amount Discount (₹)', 'INR'],
        ['BOGO', 'Buy 1 Get 1', 'PCT'],
        ['FREE_GIFT', 'Free Gift', 'INR'],
        ['CASHBACK', 'Cashback', 'PCT']
    ];

    const POPULAR_CITIES = [
        'Bengaluru', 'Mumbai', 'Delhi NCR', 'Hyderabad', 'Chennai', 'Pune',
        'Kolkata', 'Ahmedabad', 'Jaipur', 'Kochi', 'Chandigarh', 'Indore',
        'Surat', 'Lucknow', 'Goa', 'Coimbatore', 'Nagpur', 'Bhopal', 'Mysuru', 'Visakhapatnam'
    ];

    const state = {
        offers: [],
        statusTab: 'ALL',
        q: '',
        category: 'ALL',
        from: '',
        to: '',
        editingId: null,
        step: 1,
        bannerUrl: '',
        previewBannerDataUrl: '',
        selectedCities: [],
        stores: []
    };

    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;').replace(/'/g, '&#39;');

    function getBrandIdentity() {
        const name = (document.getElementById('brandLabel')?.textContent
            || document.querySelector('#companyForm input[name="brandName"]')?.value
            || 'Your Brand').trim();
        const logo = document.querySelector('#sidebarBrandLogo img, .brand-avatar img, #companyLogoPreview')?.getAttribute('src') || '';
        return { name, logo };
    }

    async function api(url, opts = {}) {
        const jwt = sessionStorage.getItem('ew_brand_jwt');
        const res = await fetch(url, {
            credentials: 'same-origin',
            ...opts,
            headers: {
                ...(opts.body instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
                ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}),
                ...(opts.headers || {})
            }
        });
        const text = await res.text();
        let data = null;
        try { data = text ? JSON.parse(text) : null; } catch (_) { data = text; }
        if (!res.ok) throw new Error((data && (data.message || data.error || data.detail)) || ('Request failed (' + res.status + ')'));
        return data;
    }

    function toast(msg, isErr) {
        let el = document.getElementById('bod-toast');
        if (!el) {
            el = document.createElement('div');
            el.id = 'bod-toast';
            el.style.cssText = 'position:fixed;bottom:22px;right:22px;z-index:99999;padding:12px 18px;border-radius:10px;font-weight:700;font-size:13px;color:#fff;box-shadow:0 12px 28px rgba(15,23,42,.28);';
            document.body.appendChild(el);
        }
        el.textContent = msg;
        el.style.background = isErr ? '#b91c1c' : '#047857';
        el.style.display = 'block';
        clearTimeout(el._t);
        el._t = setTimeout(() => { el.style.display = 'none'; }, 3800);
    }

    function injectStyles() {
        let s = document.getElementById('bod-styles');
        if (!s) {
            s = document.createElement('style');
            s.id = 'bod-styles';
            document.head.appendChild(s);
        }
        s.textContent = `
            .bod-wrap{margin-top:16px}
            .bod-header{display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;margin-bottom:14px}
            .bod-tabs{display:flex;gap:8px;flex-wrap:wrap;margin-bottom:12px}
            .bod-tab{padding:7px 14px;border-radius:999px;border:1px solid #d6d3cd;background:#fff;color:#334155;font-size:12.5px;font-weight:700;cursor:pointer}
            .bod-tab.is-active{background:#be123c;border-color:#be123c;color:#fff}
            .bod-filters{display:grid;grid-template-columns:2fr 1.2fr 1fr 1fr;gap:10px;margin-bottom:16px;padding:12px;background:#faf8f5;border:1px solid #e7e2da;border-radius:12px}
            .bod-filters input,.bod-filters select{width:100%;padding:8px 10px;border:1px solid #d6d3cd;border-radius:8px;font-size:13px;background:#fff}
            .bod-grid{display:grid;grid-template-columns:1fr;gap:18px}
            .bod-skeleton{height:220px;border-radius:16px;background:linear-gradient(90deg,#f1f5f9 25%,#e2e8f0 50%,#f1f5f9 75%);background-size:200% 100%;animation:bodShim 1.2s infinite}
            @keyframes bodShim{0%{background-position:200% 0}100%{background-position:-200% 0}}
            .bod-modal-overlay{position:fixed;inset:0;z-index:99990;background:rgba(15,23,42,.58);display:flex;align-items:center;justify-content:center;padding:14px}
            .bod-modal-box{width:min(100%,1120px);max-height:94vh;overflow-y:auto;background:#fff;border-radius:18px;padding:22px;box-shadow:0 24px 60px rgba(15,23,42,.3)}
            .bod-company-bar{display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;padding:10px 14px;border-radius:12px;background:#faf7f2;border:1px solid #ece6de;margin-bottom:14px}
            .bod-company-id{display:flex;align-items:center;gap:10px}
            .bod-company-logo{width:40px;height:40px;border-radius:50%;background:#fff1f2;border:1.5px solid #fecdd3;display:flex;align-items:center;justify-content:center;font-weight:900;color:#be123c;overflow:hidden;font-size:14px}
            .bod-company-logo img{width:100%;height:100%;object-fit:cover}
            .bod-steps{display:grid;grid-template-columns:repeat(3,1fr);gap:8px;margin-bottom:16px}
            .bod-step-pill{display:flex;align-items:center;gap:8px;padding:9px 12px;border-radius:10px;border:1px solid #e2e8f0;background:#f8fafc;color:#64748b;font-size:12.5px;font-weight:700;cursor:pointer;text-align:left}
            .bod-step-pill .num{width:22px;height:22px;border-radius:50%;background:#e2e8f0;color:#334155;display:inline-flex;align-items:center;justify-content:center;font-size:11.5px;flex-shrink:0}
            .bod-step-pill.is-active{background:#fff1f2;border-color:#be123c;color:#9f1239}
            .bod-step-pill.is-active .num{background:#be123c;color:#fff}
            .bod-step-pill.is-done{background:#f0fdf4;border-color:#86efac;color:#166534}
            .bod-step-pill.is-done .num{background:#16a34a;color:#fff}
            .bod-split{display:grid;grid-template-columns:minmax(0,1.35fr) minmax(300px,0.95fr);gap:22px;align-items:start}
            .bod-preview-col{position:sticky;top:0}
            .bod-step-panel{display:flex;flex-direction:column;gap:12px}
            .bod-step-panel[hidden]{display:none}
            .bod-opt{font-size:11px;font-weight:500;color:#64748b}
            .bod-banner-prev{max-height:150px;width:100%;object-fit:contain;border-radius:10px;border:1px solid #e2e8f0;background:#faf7f2;margin-top:6px}
            .bod-choice-row{display:grid;grid-template-columns:repeat(3,1fr);gap:8px}
            .bod-choice{padding:10px;border-radius:10px;border:1.5px solid #e2e8f0;background:#fff;cursor:pointer;text-align:center;font-size:12.5px;font-weight:700;color:#334155}
            .bod-choice.is-selected{border-color:#be123c;background:#fff1f2;color:#9f1239}
            .bod-chips{display:flex;flex-wrap:wrap;gap:6px;margin-top:6px}
            .bod-chip{display:inline-flex;align-items:center;gap:5px;padding:4px 10px;border-radius:999px;background:#fff1f2;border:1px solid #fda4af;color:#9f1239;font-size:12px;font-weight:700}
            .bod-chip button{border:0;background:transparent;color:#9f1239;cursor:pointer;font-weight:900;padding:0}
            .bod-store-row{border:1px solid #e2e8f0;border-radius:10px;padding:10px;background:#faf8f5;display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-top:8px}
            .bod-nav-row{display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;padding-top:14px;border-top:1px solid #e5e7eb;margin-top:14px}
            .bod-err{padding:9px 12px;border-radius:9px;background:#fef2f2;border:1px solid #fecaca;color:#b91c1c;font-size:12.5px;font-weight:600}
            .bod-filter-toggle{display:none}
            @media(max-width:920px){.bod-split{grid-template-columns:1fr}.bod-preview-col{position:static}.bod-steps{grid-template-columns:1fr}}
            @media(max-width:768px){.bod-filters{grid-template-columns:1fr;display:none}.bod-filters.is-open{display:grid}.bod-filter-toggle{display:inline-flex}.bod-choice-row{grid-template-columns:1fr}.bod-store-row{grid-template-columns:1fr}}
        `;
    }

    function ensureRoot() {
        const page = document.getElementById('page-offers-deals');
        if (!page) return null;
        let root = document.getElementById('bod-module-root');
        if (root) return root;
        injectStyles();

        root = document.createElement('div');
        root.id = 'bod-module-root';
        root.className = 'profile-card bod-wrap';
        root.innerHTML = `
            <div class="bod-header">
                <h2 style="margin:0;font-size:20px">Offers &amp; Deals</h2>
                <div style="display:flex;gap:8px;flex-wrap:wrap">
                    <button type="button" id="bod-filter-toggle-btn" class="button secondary bod-filter-toggle">Filters</button>
                    <button type="button" id="bod-create-btn" class="button">+ Create Offer</button>
                </div>
            </div>
            <div class="bod-tabs" id="bod-status-tabs">
                ${[['ALL', 'All Offers'], ['ACTIVE', 'Active'], ['SCHEDULED', 'Scheduled'], ['DRAFT', 'Draft'], ['EXPIRED', 'Expired'], ['PAUSED', 'Paused']]
                    .map(([k, l]) => `<button type="button" class="bod-tab${k === 'ALL' ? ' is-active' : ''}" data-bod-tab="${k}">${l}</button>`).join('')}
            </div>
            <div class="bod-filters" id="bod-filters-bar">
                <input type="search" id="bod-search" placeholder="Search by offer title or coupon code…">
                <select id="bod-filter-cat">
                    <option value="ALL">All Categories</option>
                    ${OFFER_CATEGORIES.map(c => `<option value="${esc(c)}">${esc(c)}</option>`).join('')}
                </select>
                <input type="date" id="bod-filter-from" title="Valid from date">
                <input type="date" id="bod-filter-to" title="Valid to date">
            </div>
            <div id="bod-offers-grid" class="bod-grid"></div>
        `;
        page.insertBefore(root, page.firstChild);
        ensureWizardModal();
        ensureClaimsModal();
        ensureViewModal();
        wireRootEvents();
        return root;
    }

    function ensureWizardModal() {
        if (document.getElementById('bod-form-modal')) return;
        const modal = document.createElement('div');
        modal.id = 'bod-form-modal';
        modal.className = 'bod-modal-overlay';
        modal.hidden = true;
        modal.innerHTML = `
            <div class="bod-modal-box">
                <div style="display:flex;justify-content:space-between;align-items:center;border-bottom:1px solid #e5e7eb;padding-bottom:10px;margin-bottom:12px">
                    <h2 id="bod-form-title" style="margin:0;font-size:19px">Create New Offer</h2>
                    <button type="button" class="button secondary" id="bod-form-close">✕</button>
                </div>

                <div class="bod-company-bar">
                    <div class="bod-company-id">
                        <div class="bod-company-logo" id="bod-co-logo">BR</div>
                        <div>
                            <div style="font-size:13.5px;font-weight:800" id="bod-co-name">Your Brand</div>
                            <div class="muted" style="font-size:11.5px">Auto-fetched from your Brand Profile</div>
                        </div>
                    </div>
                    <button type="button" class="button secondary" style="padding:5px 11px;font-size:12px" id="bod-update-logo-btn">Update Logo in Profile</button>
                </div>

                <div class="bod-steps" id="bod-step-indicator">
                    <button type="button" class="bod-step-pill is-active" data-bod-go-step="1"><span class="num">1</span><span>Basic Offer Details</span></button>
                    <button type="button" class="bod-step-pill" data-bod-go-step="2"><span class="num">2</span><span>Discount &amp; Availability</span></button>
                    <button type="button" class="bod-step-pill" data-bod-go-step="3"><span class="num">3</span><span>Validity, Terms &amp; Publish</span></button>
                </div>

                <div class="bod-split">
                    <form id="bod-offer-form" novalidate>
                        <!-- STEP 1 -->
                        <div class="bod-step-panel" data-bod-step-panel="1">
                            <label class="field">Offer Title <span class="required-star">*</span>
                                <input id="bod-f-title" maxlength="200" placeholder="e.g. Festive Mega 20% Off Collection">
                            </label>
                            <label class="field">Short Description <span class="required-star">*</span>
                                <textarea id="bod-f-desc" rows="2" maxlength="1200" placeholder="Briefly explain what makes this offer great…"></textarea>
                            </label>
                            <label class="field">Offer Category <span class="required-star">*</span>
                                <select id="bod-f-cat">${OFFER_CATEGORIES.map(c => `<option value="${esc(c)}">${esc(c)}</option>`).join('')}</select>
                            </label>
                            <label class="field">Promotional Banner / Product Image <span class="bod-opt">(Optional, JPG/PNG/WebP)</span>
                                <input id="bod-f-banner-file" type="file" accept="image/*">
                                <img id="bod-f-banner-prev" class="bod-banner-prev" alt="Banner preview" hidden>
                            </label>
                        </div>

                        <!-- STEP 2 -->
                        <div class="bod-step-panel" data-bod-step-panel="2" hidden>
                            <div class="form-grid" style="gap:10px">
                                <label class="field">Discount Type <span class="required-star">*</span>
                                    <select id="bod-f-type">
                                        ${DISCOUNT_TYPES.map(([k, l]) => `<option value="${k}">${esc(l)}</option>`).join('')}
                                    </select>
                                </label>
                                <label class="field" id="bod-f-value-wrap">Discount Value <span class="required-star">*</span>
                                    <div style="display:flex;gap:6px">
                                        <input id="bod-f-value" type="number" min="0" step="any" placeholder="e.g. 20" style="flex:1">
                                        <select id="bod-f-unit" style="width:72px"><option value="PCT">%</option><option value="INR">₹</option></select>
                                    </div>
                                </label>
                            </div>
                            <label class="field">Coupon Code <span class="bod-opt">(Optional)</span>
                                <div style="display:flex;gap:6px">
                                    <input id="bod-f-code" maxlength="80" placeholder="e.g. FEST20" style="flex:1;text-transform:uppercase">
                                    <button type="button" class="button secondary" id="bod-gen-code-btn" style="padding:6px 10px;font-size:12px;white-space:nowrap">Auto-generate</button>
                                </div>
                            </label>
                            <div class="form-grid" style="gap:10px">
                                <label class="field">Minimum Purchase Amount (₹) <span class="bod-opt">(Optional)</span>
                                    <input id="bod-f-min" type="number" min="0" step="any" placeholder="e.g. 2000">
                                </label>
                                <label class="field">Maximum Discount Limit (₹) <span class="bod-opt">(Optional)</span>
                                    <input id="bod-f-cap" type="number" min="0" step="any" placeholder="e.g. 500">
                                </label>
                            </div>

                            <div class="field">
                                <span style="font-weight:700;font-size:13px">Where can customers use this offer?</span>
                                <div class="bod-choice-row" id="bod-channel-choices" style="margin-top:6px">
                                    <button type="button" class="bod-choice is-selected" data-channel="ONLINE">🌐 Online Only</button>
                                    <button type="button" class="bod-choice" data-channel="OFFLINE">🏬 Offline Only</button>
                                    <button type="button" class="bod-choice" data-channel="BOTH">🔄 Both Online &amp; Offline</button>
                                </div>
                            </div>

                            <div id="bod-online-fields" class="field">
                                <label class="field">Website URL <span class="bod-opt">(Recommended)</span>
                                    <input id="bod-f-website" type="url" placeholder="https://yourbrand.com/offer">
                                </label>
                            </div>

                            <div class="field">
                                <span style="font-weight:700;font-size:13px">Where is the offer available?</span>
                                <div class="bod-choice-row" id="bod-scope-choices" style="margin-top:6px">
                                    <button type="button" class="bod-choice is-selected" data-scope="PAN_INDIA">🇮🇳 Pan India</button>
                                    <button type="button" class="bod-choice" data-scope="SELECTED_CITIES">🏙 Selected Cities</button>
                                    <button type="button" class="bod-choice" data-scope="SPECIFIC_STORES">📍 Specific Stores</button>
                                </div>
                            </div>

                            <div id="bod-cities-panel" hidden class="field">
                                <span style="font-size:12.5px;font-weight:600">Search &amp; select cities</span>
                                <div style="display:flex;gap:6px">
                                    <input id="bod-city-input" list="bod-city-datalist" placeholder="Type city name and press Add…" style="flex:1">
                                    <datalist id="bod-city-datalist">${POPULAR_CITIES.map(c => `<option value="${esc(c)}"></option>`).join('')}</datalist>
                                    <button type="button" class="button secondary" id="bod-add-city-btn">Add</button>
                                </div>
                                <div class="bod-chips" id="bod-city-chips"></div>
                            </div>

                            <div id="bod-stores-panel" hidden class="field">
                                <div style="display:flex;justify-content:space-between;align-items:center">
                                    <span style="font-size:12.5px;font-weight:600">Store Locations</span>
                                    <button type="button" class="button secondary" id="bod-add-store-btn" style="padding:4px 10px;font-size:12px">+ Add Store</button>
                                </div>
                                <div id="bod-stores-list"></div>
                            </div>
                        </div>

                        <!-- STEP 3 -->
                        <div class="bod-step-panel" data-bod-step-panel="3" hidden>
                            <div class="form-grid" style="gap:10px">
                                <label class="field">Offer Start Date <span class="bod-opt">(Future date schedules automatically)</span>
                                    <input id="bod-f-start" type="date">
                                </label>
                                <label class="field">Offer End Date <span class="bod-opt">(Auto-expires after this date)</span>
                                    <input id="bod-f-end" type="date">
                                </label>
                            </div>
                            <div id="bod-schedule-note" style="font-size:12px;color:#1e40af;background:#eff6ff;border:1px solid #bfdbfe;padding:7px 10px;border-radius:8px" hidden></div>
                            <div class="form-grid" style="gap:10px">
                                <label class="field">Total Uses Allowed <span class="bod-opt">(Optional)</span>
                                    <input id="bod-f-total-uses" type="number" min="1" placeholder="Unlimited">
                                </label>
                                <label class="field">Per-User Claim Limit <span class="bod-opt">(Optional)</span>
                                    <input id="bod-f-per-user" type="number" min="1" value="1">
                                </label>
                            </div>
                            <label class="field">Terms &amp; Conditions <span class="bod-opt">(Optional — min purchase, exclusions, usage limits)</span>
                                <textarea id="bod-f-terms" rows="4" placeholder="e.g. Valid on selected products. Cannot be clubbed with other offers. One use per customer."></textarea>
                            </label>
                        </div>

                        <div id="bod-form-err" class="bod-err" style="margin-top:10px" hidden></div>

                        <div class="bod-nav-row">
                            <div style="display:flex;gap:8px">
                                <button type="button" class="button secondary" id="bod-prev-btn" hidden>← Back</button>
                                <button type="button" class="button secondary" id="bod-save-draft-btn">Save Draft</button>
                            </div>
                            <div style="display:flex;gap:8px">
                                <button type="button" class="button" id="bod-next-btn">Next Step →</button>
                                <button type="button" class="button" id="bod-publish-btn" hidden>Publish Offer</button>
                            </div>
                        </div>
                    </form>

                    <div class="bod-preview-col">
                        <div style="font-size:11px;font-weight:800;letter-spacing:.08em;color:#64748b;text-transform:uppercase;margin-bottom:8px">Live Offer Preview</div>
                        <div id="bod-live-preview"></div>
                    </div>
                </div>
            </div>`;
        document.body.appendChild(modal);
    }

    function ensureClaimsModal() {
        if (document.getElementById('bod-claims-modal')) return;
        const cm = document.createElement('div');
        cm.id = 'bod-claims-modal';
        cm.className = 'bod-modal-overlay';
        cm.hidden = true;
        cm.innerHTML = `
            <div class="bod-modal-box" style="width:min(100%,660px)">
                <div style="display:flex;justify-content:space-between;align-items:center;border-bottom:1px solid #e5e7eb;padding-bottom:10px;margin-bottom:14px">
                    <h2 id="bod-claims-title" style="margin:0;font-size:18px">Claims</h2>
                    <button type="button" class="button secondary" id="bod-claims-close">✕</button>
                </div>
                <div id="bod-claims-body"></div>
            </div>`;
        document.body.appendChild(cm);
    }

    function ensureViewModal() {
        if (document.getElementById('bod-view-modal')) return;
        const vm = document.createElement('div');
        vm.id = 'bod-view-modal';
        vm.className = 'bod-modal-overlay';
        vm.hidden = true;
        vm.innerHTML = `
            <div class="bod-modal-box" style="width:min(100%,860px)">
                <div style="display:flex;justify-content:space-between;align-items:center;border-bottom:1px solid #e5e7eb;padding-bottom:10px;margin-bottom:14px">
                    <h2 style="margin:0;font-size:18px">Offer Details Preview</h2>
                    <button type="button" class="button secondary" id="bod-view-close">✕</button>
                </div>
                <div id="bod-view-body"></div>
            </div>`;
        document.body.appendChild(vm);
    }

    function wireRootEvents() {
        document.getElementById('bod-filter-toggle-btn')?.addEventListener('click', () => {
            document.getElementById('bod-filters-bar')?.classList.toggle('is-open');
        });
        document.getElementById('bod-create-btn')?.addEventListener('click', () => openFormModal(null));
        document.getElementById('bod-form-close')?.addEventListener('click', () => {
            document.getElementById('bod-form-modal').hidden = true;
        });
        document.getElementById('bod-claims-close')?.addEventListener('click', () => {
            document.getElementById('bod-claims-modal').hidden = true;
        });
        document.getElementById('bod-view-close')?.addEventListener('click', () => {
            document.getElementById('bod-view-modal').hidden = true;
        });
        document.getElementById('bod-update-logo-btn')?.addEventListener('click', () => {
            document.getElementById('bod-form-modal').hidden = true;
            if (typeof window.setPage === 'function') window.setPage('company');
        });

        document.querySelectorAll('[data-bod-tab]').forEach(btn => {
            btn.addEventListener('click', () => {
                state.statusTab = btn.dataset.bodTab;
                document.querySelectorAll('[data-bod-tab]').forEach(b => b.classList.toggle('is-active', b === btn));
                loadOffers();
            });
        });

        let timer;
        document.getElementById('bod-search')?.addEventListener('input', (e) => {
            clearTimeout(timer);
            timer = setTimeout(() => { state.q = e.target.value.trim(); loadOffers(); }, 250);
        });
        ['bod-filter-cat', 'bod-filter-from', 'bod-filter-to'].forEach(id => {
            document.getElementById(id)?.addEventListener('change', () => {
                state.category = document.getElementById('bod-filter-cat').value;
                state.from = document.getElementById('bod-filter-from').value;
                state.to = document.getElementById('bod-filter-to').value;
                loadOffers();
            });
        });

        document.querySelectorAll('[data-bod-go-step]').forEach(btn => {
            btn.addEventListener('click', () => {
                const target = Number(btn.dataset.bodGoStep);
                if (target < state.step || validateStep(state.step)) goToStep(target);
            });
        });
        document.getElementById('bod-prev-btn')?.addEventListener('click', () => goToStep(Math.max(1, state.step - 1)));
        document.getElementById('bod-next-btn')?.addEventListener('click', () => {
            if (validateStep(state.step)) goToStep(Math.min(3, state.step + 1));
        });

        document.getElementById('bod-gen-code-btn')?.addEventListener('click', () => {
            const title = (document.getElementById('bod-f-title').value || 'DEAL').replace(/[^a-zA-Z0-9]/g, '').slice(0, 4).toUpperCase();
            const val = document.getElementById('bod-f-value').value || Math.floor(10 + Math.random() * 80);
            const code = `${title || 'EW'}${val}${Math.random().toString(36).slice(2, 4).toUpperCase()}`;
            document.getElementById('bod-f-code').value = code;
            updateLivePreview();
        });

        document.getElementById('bod-f-type')?.addEventListener('change', (e) => {
            const t = e.target.value;
            const unitSel = document.getElementById('bod-f-unit');
            const valWrap = document.getElementById('bod-f-value-wrap');
            if (t === 'FLAT_OFF' || t === 'FREE_GIFT') unitSel.value = 'INR';
            if (t === 'DISCOUNT_PCT' || t === 'CASHBACK') unitSel.value = 'PCT';
            valWrap.style.opacity = ['BOGO', 'FREE_GIFT'].includes(t) ? '0.55' : '1';
            updateLivePreview();
        });

        document.querySelectorAll('#bod-channel-choices [data-channel]').forEach(btn => {
            btn.addEventListener('click', () => {
                document.querySelectorAll('#bod-channel-choices [data-channel]').forEach(b => b.classList.toggle('is-selected', b === btn));
                syncAvailabilityPanels();
                updateLivePreview();
            });
        });

        document.querySelectorAll('#bod-scope-choices [data-scope]').forEach(btn => {
            btn.addEventListener('click', () => {
                document.querySelectorAll('#bod-scope-choices [data-scope]').forEach(b => b.classList.toggle('is-selected', b === btn));
                syncAvailabilityPanels();
                updateLivePreview();
            });
        });

        document.getElementById('bod-add-city-btn')?.addEventListener('click', () => {
            const inp = document.getElementById('bod-city-input');
            const c = inp.value.trim();
            if (c && !state.selectedCities.includes(c)) {
                state.selectedCities.push(c);
                renderCityChips();
                updateLivePreview();
            }
            inp.value = '';
        });

        document.getElementById('bod-add-store-btn')?.addEventListener('click', () => {
            state.stores.push({ storeName: '', address: '', city: '', state: '', mapsUrl: '' });
            renderStoresList();
            updateLivePreview();
        });

        document.getElementById('bod-f-banner-file')?.addEventListener('change', async (e) => {
            const file = e.target.files?.[0];
            if (!file) return;
            const reader = new FileReader();
            reader.onload = (ev) => {
                state.previewBannerDataUrl = ev.target?.result || '';
                const prev = document.getElementById('bod-f-banner-prev');
                if (prev) { prev.src = state.previewBannerDataUrl; prev.hidden = false; }
                updateLivePreview();
            };
            reader.readAsDataURL(file);
            const fd = new FormData();
            fd.append('file', file);
            try {
                const res = await api('/api/v1/brand/offers/upload-media', { method: 'POST', body: fd });
                state.bannerUrl = res.url || '';
                updateLivePreview();
                toast('Banner uploaded!');
            } catch (err) { toast(err.message, true); }
        });

        ['bod-f-title', 'bod-f-desc', 'bod-f-cat', 'bod-f-type', 'bod-f-value', 'bod-f-unit',
         'bod-f-code', 'bod-f-min', 'bod-f-cap', 'bod-f-website',
         'bod-f-start', 'bod-f-end', 'bod-f-terms'].forEach(id => {
            document.getElementById(id)?.addEventListener('input', updateLivePreview);
            document.getElementById(id)?.addEventListener('change', updateLivePreview);
        });

        document.getElementById('bod-save-draft-btn')?.addEventListener('click', () => submitOffer('DRAFT'));
        document.getElementById('bod-publish-btn')?.addEventListener('click', () => {
            if (!validateStep(1)) { goToStep(1); return; }
            if (!validateStep(2)) { goToStep(2); return; }
            if (!validateStep(3)) { goToStep(3); return; }
            const title = document.getElementById('bod-f-title').value.trim();
            const start = document.getElementById('bod-f-start').value;
            const today = new Date().toISOString().slice(0, 10);
            const isFuture = start && start > today;
            const msg = isFuture
                ? `Schedule "${title}" to publish on ${start}?`
                : `Publish "${title}" live to customers and notify Professionals?`;
            if (!confirm(msg)) return;
            submitOffer('ACTIVE');
        });
    }

    function activeChannel() {
        return document.querySelector('#bod-channel-choices .is-selected')?.dataset.channel || 'ONLINE';
    }
    function activeScope() {
        return document.querySelector('#bod-scope-choices .is-selected')?.dataset.scope || 'PAN_INDIA';
    }

    function syncAvailabilityPanels() {
        const ch = activeChannel();
        const sc = activeScope();
        document.getElementById('bod-online-fields').hidden = (ch === 'OFFLINE');
        document.getElementById('bod-cities-panel').hidden = (sc !== 'SELECTED_CITIES');
        document.getElementById('bod-stores-panel').hidden = (sc !== 'SPECIFIC_STORES');
    }

    function renderCityChips() {
        const box = document.getElementById('bod-city-chips');
        if (!box) return;
        box.innerHTML = state.selectedCities.map((c, i) =>
            `<span class="bod-chip">${esc(c)} <button type="button" data-rm-city="${i}">×</button></span>`
        ).join('');
        box.querySelectorAll('[data-rm-city]').forEach(btn => btn.onclick = () => {
            state.selectedCities.splice(Number(btn.dataset.rmCity), 1);
            renderCityChips();
            updateLivePreview();
        });
    }

    function renderStoresList() {
        const box = document.getElementById('bod-stores-list');
        if (!box) return;
        box.innerHTML = state.stores.map((st, i) => `
            <div class="bod-store-row">
                <input placeholder="Store Name *" value="${esc(st.storeName || '')}" data-si="${i}" data-sf="storeName">
                <input placeholder="City *" value="${esc(st.city || '')}" data-si="${i}" data-sf="city">
                <input placeholder="Store Address" value="${esc(st.address || '')}" data-si="${i}" data-sf="address">
                <input placeholder="State" value="${esc(st.state || '')}" data-si="${i}" data-sf="state">
                <input placeholder="Google Maps Link (optional)" value="${esc(st.mapsUrl || '')}" data-si="${i}" data-sf="mapsUrl" style="grid-column:1 / -1">
                <button type="button" class="button secondary" style="padding:4px 8px;font-size:11.5px;color:#b91c1c;grid-column:1 / -1;justify-self:end" data-rm-store="${i}">Remove Store</button>
            </div>`).join('');
        box.querySelectorAll('input[data-si]').forEach(inp => inp.oninput = () => {
            state.stores[Number(inp.dataset.si)][inp.dataset.sf] = inp.value;
            updateLivePreview();
        });
        box.querySelectorAll('[data-rm-store]').forEach(btn => btn.onclick = () => {
            state.stores.splice(Number(btn.dataset.rmStore), 1);
            renderStoresList();
            updateLivePreview();
        });
    }

    function goToStep(n) {
        state.step = n;
        document.querySelectorAll('[data-bod-step-panel]').forEach(p => {
            p.hidden = Number(p.dataset.bodStepPanel) !== n;
        });
        document.querySelectorAll('[data-bod-go-step]').forEach(p => {
            const sn = Number(p.dataset.bodGoStep);
            p.classList.toggle('is-active', sn === n);
            p.classList.toggle('is-done', sn < n);
        });
        document.getElementById('bod-prev-btn').hidden = (n === 1);
        document.getElementById('bod-next-btn').hidden = (n === 3);
        document.getElementById('bod-publish-btn').hidden = (n !== 3);
        document.getElementById('bod-form-err').hidden = true;
    }

    function validateStep(stepNum) {
        const err = document.getElementById('bod-form-err');
        const showErr = (m) => { err.textContent = m; err.hidden = false; return false; };
        err.hidden = true;
        if (stepNum === 1) {
            if (!document.getElementById('bod-f-title').value.trim()) return showErr('Please enter an Offer Title.');
            if (!document.getElementById('bod-f-desc').value.trim()) return showErr('Please enter a Short Description.');
        } else if (stepNum === 2) {
            const t = document.getElementById('bod-f-type').value;
            const v = Number(document.getElementById('bod-f-value').value || 0);
            if (!['BOGO', 'FREE_GIFT'].includes(t) && v <= 0) return showErr('Please enter a Discount Value greater than 0.');
        } else if (stepNum === 3) {
            const s = document.getElementById('bod-f-start').value;
            const e = document.getElementById('bod-f-end').value;
            if (s && e && e < s) return showErr('Offer End Date cannot be earlier than Start Date.');
        }
        return true;
    }

    function buildPayload(status) {
        const ch = activeChannel();
        const sc = activeScope();
        const offerType = document.getElementById('bod-f-type').value;
        const discountValue = Number(document.getElementById('bod-f-value').value || 0);
        const citySummary = sc === 'SELECTED_CITIES' && state.selectedCities.length
            ? state.selectedCities.join(', ')
            : (sc === 'SPECIFIC_STORES' ? `${state.stores.length} Store Location(s)` : 'Pan-India');
        return {
            title: document.getElementById('bod-f-title').value.trim(),
            shortDescription: document.getElementById('bod-f-desc').value.trim(),
            offerCategoryLabel: document.getElementById('bod-f-cat').value,
            category: document.getElementById('bod-f-cat').value,
            audienceType: state.editingOfferAudience || 'ALL',
            offerType,
            discountValue: ['BOGO', 'FREE_GIFT'].includes(offerType) ? 0 : discountValue,
            discountUnit: document.getElementById('bod-f-unit').value,
            couponCode: document.getElementById('bod-f-code').value.trim().toUpperCase(),
            ctaLabel: 'Claim Offer',
            minOrderValue: document.getElementById('bod-f-min').value || null,
            maxDiscountCap: document.getElementById('bod-f-cap').value || null,
            availabilityChannel: ch,
            availabilityScope: sc,
            selectedCities: sc === 'SELECTED_CITIES' ? state.selectedCities.join(', ') : '',
            storeLocationsJson: sc === 'SPECIFIC_STORES' ? JSON.stringify(state.stores) : '',
            websiteUrl: ch !== 'OFFLINE' ? document.getElementById('bod-f-website').value.trim() : '',
            mobileAppUrl: '',
            redemptionUrl: ch !== 'OFFLINE' ? document.getElementById('bod-f-website').value.trim() : '',
            city: citySummary,
            startDate: document.getElementById('bod-f-start').value,
            endDate: document.getElementById('bod-f-end').value,
            totalUsesAllowed: document.getElementById('bod-f-total-uses').value || null,
            perUserLimit: Number(document.getElementById('bod-f-per-user').value || 1),
            termsAndConditions: document.getElementById('bod-f-terms').value.trim(),
            bannerImageUrl: state.bannerUrl,
            status
        };
    }

    function updateLivePreview() {
        const box = document.getElementById('bod-live-preview');
        if (!box || !window.EWOfferPosterCard) return;
        const { name, logo } = getBrandIdentity();
        const coName = document.getElementById('bod-co-name');
        const coLogo = document.getElementById('bod-co-logo');
        if (coName) coName.textContent = name;
        if (coLogo) coLogo.innerHTML = logo ? `<img src="${esc(logo)}" alt="${esc(name)}">` : esc(name.slice(0, 2).toUpperCase());

        const start = document.getElementById('bod-f-start')?.value || '';
        const today = new Date().toISOString().slice(0, 10);
        const schedNote = document.getElementById('bod-schedule-note');
        if (schedNote) {
            if (start && start > today) {
                schedNote.hidden = false;
                schedNote.textContent = `📅 Scheduled: This offer will automatically go live on ${start}.`;
            } else {
                schedNote.hidden = true;
            }
        }

        const p = buildPayload(start && start > today ? 'SCHEDULED' : 'ACTIVE');
        const num = Number(p.discountValue || 0);
        p.brandName = name;
        p.brandLogoUrl = logo;
        p.bannerImageUrl = state.previewBannerDataUrl || state.bannerUrl || '';
        p.title = p.title || 'Your Offer Title';
        p.shortDescription = p.shortDescription || 'Describe what makes this deal irresistible to customers.';
        p.discountBadge = p.offerType === 'BOGO' ? 'BUY 1 GET 1'
            : p.offerType === 'FREE_GIFT' ? 'FREE GIFT'
            : (num > 0 ? (p.discountUnit === 'INR' ? `₹${num} OFF` : `${num}% OFF`) : 'SPECIAL DEAL');
        box.innerHTML = window.EWOfferPosterCard.render(p, { mode: 'preview' });
    }

    function openFormModal(offer) {
        state.editingId = offer ? offer.id : null;
        state.editingOfferAudience = offer?.audienceType || 'ALL';
        state.bannerUrl = offer ? (offer.bannerImageUrl || '') : '';
        state.previewBannerDataUrl = '';
        state.selectedCities = offer?.selectedCities ? offer.selectedCities.split(',').map(s => s.trim()).filter(Boolean) : [];
        try {
            state.stores = offer?.storeLocationsJson ? JSON.parse(offer.storeLocationsJson) : [];
        } catch (_) { state.stores = []; }

        document.getElementById('bod-form-title').textContent = offer ? `Edit Offer: ${offer.title}` : 'Create New Offer';
        document.getElementById('bod-f-title').value = offer?.title || '';
        document.getElementById('bod-f-desc').value = offer?.shortDescription || '';
        document.getElementById('bod-f-cat').value = offer?.offerCategoryLabel || offer?.category || 'Discount / Sale';
        document.getElementById('bod-f-type').value = offer?.offerType || 'DISCOUNT_PCT';
        document.getElementById('bod-f-value').value = offer?.discountValue ?? '';
        document.getElementById('bod-f-unit').value = offer?.discountUnit || 'PCT';
        document.getElementById('bod-f-code').value = offer?.couponCode || '';
        document.getElementById('bod-f-min').value = offer?.minOrderValue ?? '';
        document.getElementById('bod-f-cap').value = offer?.maxDiscountCap ?? '';
        document.getElementById('bod-f-website').value = offer?.websiteUrl || offer?.redemptionUrl || '';
        document.getElementById('bod-f-start').value = offer?.startDate || '';
        document.getElementById('bod-f-end').value = offer?.endDate || '';
        document.getElementById('bod-f-total-uses').value = offer?.totalUsesAllowed ?? '';
        document.getElementById('bod-f-per-user').value = offer?.perUserLimit ?? 1;
        document.getElementById('bod-f-terms').value = offer?.termsAndConditions || '';

        const prev = document.getElementById('bod-f-banner-prev');
        if (offer?.bannerImageUrl) { prev.src = offer.bannerImageUrl; prev.hidden = false; } else { prev.hidden = true; }
        const fileInp = document.getElementById('bod-f-banner-file');
        if (fileInp) fileInp.value = '';

        const ch = offer?.availabilityChannel || 'ONLINE';
        document.querySelectorAll('#bod-channel-choices [data-channel]').forEach(b => b.classList.toggle('is-selected', b.dataset.channel === ch));
        const sc = offer?.availabilityScope || 'PAN_INDIA';
        document.querySelectorAll('#bod-scope-choices [data-scope]').forEach(b => b.classList.toggle('is-selected', b.dataset.scope === sc));

        syncAvailabilityPanels();
        renderCityChips();
        renderStoresList();
        goToStep(1);
        document.getElementById('bod-form-modal').hidden = false;
        updateLivePreview();
    }

    async function submitOffer(status) {
        const errBox = document.getElementById('bod-form-err');
        const payload = buildPayload(status);
        if (!payload.title) { errBox.textContent = 'Offer Title is required.'; errBox.hidden = false; goToStep(1); return; }
        try {
            const url = state.editingId ? `/api/v1/brand/offers/${state.editingId}` : '/api/v1/brand/offers';
            const method = state.editingId ? 'PUT' : 'POST';
            const fileInp = document.getElementById('bod-f-banner-file');
            const selectedFile = fileInp?.files?.[0] || null;
            if (selectedFile) {
                const fd = new FormData();
                Object.entries(payload).forEach(([k, v]) => { if (v !== null && v !== undefined) fd.append(k, String(v)); });
                fd.append('isDraft', String(status === 'DRAFT'));
                fd.append('bannerFile', selectedFile);
                await api(url, { method, body: fd });
            } else {
                await api(url, { method, body: JSON.stringify(payload) });
            }
            document.getElementById('bod-form-modal').hidden = true;
            toast(status === 'ACTIVE' ? 'Offer published successfully!' : 'Offer saved as draft!');
            await loadOffers();
        } catch (err) {
            errBox.textContent = err.message;
            errBox.hidden = false;
        }
    }

    async function loadOffers() {
        ensureRoot();
        const grid = document.getElementById('bod-offers-grid');
        if (!grid) return;
        grid.innerHTML = '<div class="bod-skeleton"></div><div class="bod-skeleton"></div>';
        const params = new URLSearchParams();
        if (state.statusTab && state.statusTab !== 'ALL') params.set('status', state.statusTab);
        if (state.q) params.set('q', state.q);
        if (state.category && state.category !== 'ALL') params.set('category', state.category);
        if (state.from) params.set('from', state.from);
        if (state.to) params.set('to', state.to);

        try {
            const rows = await api('/api/v1/brand/offers?' + params.toString());
            state.offers = Array.isArray(rows) ? rows : [];
            if (!state.offers.length) {
                grid.innerHTML = `
                    <div class="empty" style="text-align:center;padding:34px 16px">
                        <div style="font-size:15px;font-weight:700;margin-bottom:6px">No offers found</div>
                        <p class="muted" style="margin:0 0 14px">Create your first promotional offer in under 2 minutes.</p>
                        <button type="button" class="button" id="bod-empty-create-btn">+ Create Offer</button>
                    </div>`;
                document.getElementById('bod-empty-create-btn')?.addEventListener('click', () => openFormModal(null));
                return;
            }
            grid.innerHTML = state.offers.map(o => window.EWOfferPosterCard.render(o, { mode: 'brand' })).join('');

            grid.querySelectorAll('[data-ewop-copy]').forEach(btn => btn.onclick = (ev) => {
                ev.stopPropagation();
                navigator.clipboard?.writeText(btn.dataset.code || '');
                toast(`Copied! Code: ${btn.dataset.code || ''}`);
            });
            grid.querySelectorAll('[data-bod-view]').forEach(b => b.onclick = () => {
                const o = state.offers.find(x => String(x.id) === String(b.dataset.bodView));
                if (!o) return;
                document.getElementById('bod-view-body').innerHTML = window.EWOfferPosterCard.render(o, { mode: 'preview' });
                document.getElementById('bod-view-modal').hidden = false;
            });
            grid.querySelectorAll('[data-bod-edit]').forEach(b => b.onclick = () => {
                const o = state.offers.find(x => String(x.id) === String(b.dataset.bodEdit));
                if (o) openFormModal(o);
            });
            grid.querySelectorAll('[data-bod-status]').forEach(b => b.onclick = async () => {
                try {
                    await api(`/api/v1/brand/offers/${b.dataset.bodStatus}/status`, { method: 'POST', body: JSON.stringify({ status: b.dataset.next }) });
                    toast('Offer status updated!');
                    await loadOffers();
                } catch (err) { toast(err.message, true); }
            });
            grid.querySelectorAll('[data-bod-dup]').forEach(b => b.onclick = async () => {
                try {
                    await api(`/api/v1/brand/offers/${b.dataset.bodDup}/duplicate`, { method: 'POST' });
                    toast('Offer duplicated as Draft.');
                    await loadOffers();
                } catch (err) { toast(err.message, true); }
            });
            grid.querySelectorAll('[data-bod-del]').forEach(b => b.onclick = async () => {
                if (!confirm('Delete this offer and its claim history?')) return;
                try {
                    await api(`/api/v1/brand/offers/${b.dataset.bodDel}`, { method: 'DELETE' });
                    toast('Offer deleted.');
                    await loadOffers();
                } catch (err) { toast(err.message, true); }
            });
            grid.querySelectorAll('[data-bod-claims]').forEach(b => b.onclick = () => openClaimsModal(b.dataset.bodClaims));
        } catch (err) {
            grid.innerHTML = `<div class="empty" style="color:#b91c1c">${esc(err.message)}</div>`;
        }
    }

    async function openClaimsModal(offerId) {
        const offer = state.offers.find(x => String(x.id) === String(offerId));
        const modal = document.getElementById('bod-claims-modal');
        const body = document.getElementById('bod-claims-body');
        document.getElementById('bod-claims-title').textContent = `Claims: ${offer?.title || 'Offer'}`;
        body.innerHTML = '<div class="muted">Loading claims…</div>';
        modal.hidden = false;
        try {
            const rows = await api(`/api/v1/brand/offers/${offerId}/claims`);
            if (!rows.length) {
                body.innerHTML = '<div class="empty">No professionals have claimed this offer yet.</div>';
                return;
            }
            body.innerHTML = rows.map(c => `
                <div style="border:1px solid #e2e8f0;border-radius:10px;padding:10px 12px;margin-bottom:8px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap">
                    <div>
                        <strong>${esc(c.userName)}</strong> <span class="muted" style="font-size:12px">(${esc(c.userRole)} · ${esc(c.actionType)})</span>
                        <div class="muted" style="font-size:12px">${esc(c.userEmail || '')} · ${esc(String(c.createdAt || '').replace('T', ' ').slice(0, 16))}</div>
                    </div>
                    <div>
                        ${c.status === 'CONVERTED'
                            ? '<span style="color:#047857;font-weight:700;font-size:12px">✓ Converted</span>'
                            : `<button type="button" class="button secondary" style="padding:5px 10px;font-size:12px" data-bod-convert="${c.id}">Mark Converted</button>`}
                    </div>
                </div>`).join('');
            body.querySelectorAll('[data-bod-convert]').forEach(btn => btn.onclick = async () => {
                try {
                    await api(`/api/v1/brand/offers/claims/${btn.dataset.bodConvert}/convert`, { method: 'POST' });
                    toast('Marked as converted!');
                    await openClaimsModal(offerId);
                    await loadOffers();
                } catch (err) { toast(err.message, true); }
            });
        } catch (err) {
            body.innerHTML = `<div class="empty" style="color:#b91c1c">${esc(err.message)}</div>`;
        }
    }

    window.EWBrandOffersDeals = { load: loadOffers, openCreate: () => openFormModal(null) };

    const orig = document.getElementById('page-offers-deals');
    if (orig) {
        ensureRoot();
        const observer = new MutationObserver(() => {
            if (!orig.hidden) loadOffers();
        });
        observer.observe(orig, { attributes: true, attributeFilter: ['hidden'] });
    }
})();
