(() => {
    const LOGIN_URL = '/investor-login.html';
    const PIPELINE_STAGES = [
        { key: 'REQUEST_SENT', label: '1. Request Sent', aliases: ['REQUEST_SENT', 'INTEREST_EXPRESSED'] },
        { key: 'UNDER_REVIEW', label: '2. Under Review', aliases: ['UNDER_REVIEW'] },
        { key: 'NDA_SIGNED', label: '3. NDA Signed', aliases: ['NDA_SIGNED'] },
        { key: 'DUE_DILIGENCE', label: '4. Due Diligence', aliases: ['DUE_DILIGENCE', 'TERM_SHEET'] },
        { key: 'FUNDED', label: '5. Funded', aliases: ['FUNDED', 'COMMITTED'] }
    ];
    const SECTION42_STEPS = [
        '1. Pitch Sent',
        '2. NDA Signed',
        '3. Deal Room Open',
        '4. Q&A & Call',
        '5. Term Sheet',
        '6. Escrow Transfer',
        '7. Funds Confirmed',
        '8. Shares Allotted'
    ];

    function renderSection42Stepper(stepNum, complianceStatus) {
        const cur = Math.max(1, Math.min(8, Number(stepNum || 1)));
        const st = String(complianceStatus || 'REQUEST_SENT').toUpperCase();
        const isTerminal = st === 'WITHDRAWN' || st === 'REFUNDED' || st === 'REJECTED';
        return `
            <div style="margin:10px 0;">
                <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px;flex-wrap:wrap;gap:6px;">
                    <span style="font-size:11.5px;font-weight:700;color:var(--muted, #5d728a);text-transform:uppercase;letter-spacing:0.04em;">Section 42 Deal Compliance Stepper</span>
                    <span class="ew-verified-pill" style="${isTerminal ? 'background:rgba(225,29,72,0.14);color:var(--danger, #e11d48);border-color:rgba(225,29,72,0.32);' : ''}">${esc(st.replace(/_/g, ' '))}</span>
                </div>
                <div style="display:grid;grid-template-columns:repeat(8,minmax(90px,1fr));gap:4px;overflow-x:auto;padding-bottom:2px;">
                    ${SECTION42_STEPS.map((label, idx) => {
                        const n = idx + 1;
                        const bg = n < cur ? 'rgba(16,185,129,0.14)' : (n === cur ? 'linear-gradient(180deg, #10b981, #047857)' : 'rgba(255,255,255,0.04)');
                        const fg = n < cur ? 'var(--ok, #10b981)' : (n === cur ? '#03201a' : 'var(--muted, #5d728a)');
                        const bd = n < cur ? 'rgba(16,185,129,0.35)' : (n === cur ? 'rgba(16,185,129,0.5)' : 'rgba(255,255,255,0.1)');
                        return `<div style="padding:5px 6px;border-radius:7px;border:1px solid ${bd};background:${bg};color:${fg};font-size:10.5px;font-weight:700;text-align:center;white-space:nowrap;">${n < cur ? '✓ ' : ''}${esc(label)}</div>`;
                    }).join('')}
                </div>
            </div>`;
    }

    async function uploadInvestorFile(file, docType) {
        const fd = new FormData();
        fd.append('file', file);
        fd.append('docType', docType || 'document');
        return api('/api/investor/compliance-upload', { method: 'POST', body: fd });
    }

    const state = {
        activeView: 'requests',
        kpis: { directRequestsReceived: 0, outgoingRequestsSent: 0, openProjectsAvailable: 0, activeDeals: 0, totalCommittedCapital: 0 },
        profile: null,
        subscription: { subscriptionTier: 'FREE', monthlyRequestsUsed: 0, monthlyRequestLimit: 0, quotaReached: true },
        analytics: { unlocked: false },
        teamMembers: [],
        requests: [],
        marketplace: [],
        deals: [],
        payouts: [],
        transactions: [],
        wishlistByProjectId: {},
        compareProjectIds: [],
        notifications: [],
        openDealThreads: {}
    };

    const $ = (s) => document.querySelector(s);
    const esc = (v) => String(v ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#39;');
    const inr = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');

    function effectiveTier() {
        return String(state.subscription?.subscriptionTier || state.profile?.subscriptionTier || 'FREE').toUpperCase();
    }
    function isProOrAbove() {
        const t = effectiveTier();
        return t === 'PRO' || t === 'ENTERPRISE';
    }
    function isEnterprise() {
        return effectiveTier() === 'ENTERPRISE';
    }
    function isQuotaBlocked() {
        return effectiveTier() === 'FREE';
    }

    function renderInvestorPassGateBanner() {
        const banner = document.getElementById('investor-pass-gate-banner');
        if (!banner) return;
        if (!state.profile || isProOrAbove()) {
            banner.innerHTML = '';
            banner.hidden = true;
            return;
        }
        banner.hidden = false;
        banner.innerHTML = `
            <div class="ew-inv-pass-banner">
                <div style="max-width:740px;">
                    <div style="font-size:11px;letter-spacing:0.08em;text-transform:uppercase;color:#6ee7b7;font-weight:800;">🔒 SUBSCRIPTION PASS REQUIRED TO UNLOCK PROJECTS &amp; REQUESTS</div>
                    <div style="font-size:16px;font-weight:800;color:#fff;margin-top:3px;">Take a Subscription Pass to View Projects, Cast Details &amp; Send Requests</div>
                    <div style="font-size:12.5px;color:#cbd5e1;margin-top:2px;">You can explore your Investor Dashboard freely. Listings and pitches remain blurred and sending/accepting requests is locked until you take a PRO or ENTERPRISE pass.</div>
                </div>
                <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-open-upgrade-modal="PRO" style="white-space:nowrap;">Take Subscription Pass →</button>
            </div>`;
    }

    function wrapBlurPanelIfFree(articleHtml, label = 'Locked · Take Pass') {
        if (isProOrAbove()) return articleHtml;
        return `
            <article class="ew-panel ew-pass-blur-card">
                <div class="ew-pass-blur-inner">${articleHtml}</div>
                <div class="ew-pass-lock-overlay" data-open-upgrade-modal="PRO">
                    <span style="font-size:1.45rem;">🔒</span>
                    <strong style="margin-top:6px;font-size:14px;">${esc(label)}</strong>
                    <span style="font-size:12px;color:#cbd5e1;margin:4px 0 10px;">Subscribe to view project pitches, cast &amp; send requests</span>
                    <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-open-upgrade-modal="PRO">Take Pass →</button>
                </div>
            </article>`;
    }

    function showToast(msg) {
        const el = document.getElementById('ew-toast');
        if (!el) return;
        el.textContent = msg;
        el.hidden = false;
        clearTimeout(showToast._t);
        showToast._t = setTimeout(() => { el.hidden = true; }, 3500);
    }

    async function api(url, options = {}) {
        const res = await fetch(url, { credentials: 'same-origin', ...options });
        const ct = res.headers.get('content-type') || '';
        const data = ct.includes('application/json') ? await res.json().catch(() => ({})) : {};
        if (res.status === 401) {
            window.location.href = LOGIN_URL;
            throw new Error('Authentication required');
        }
        if (res.status === 403) {
            const msg = String(data?.message || data?.error || '');
            const isAuthBlock = /access denied for role|suspended|waiting for admin approval|rejected by admin|please sign in/i.test(msg);
            if (isAuthBlock) {
                window.location.href = LOGIN_URL;
                throw new Error(msg || 'Authentication required');
            }
            throw new Error(msg || 'Action restricted by current plan or permissions');
        }
        if (res.status === 402) {
            const msg = data.message || 'Upgrade your Investor subscription via Razorpay to unlock this feature.';
            showToast(msg);
            openSubscriptionUpgradeModal('PRO', msg);
            throw new Error(msg);
        }
        if (!res.ok) throw new Error(data.message || data.error || `Request failed (${res.status})`);
        return data;
    }

    function openModal(title, html) {
        $('#inv-modal-title').textContent = title;
        $('#inv-modal-body').innerHTML = html;
        $('#inv-modal-backdrop').hidden = false;
    }
    function closeModal() { $('#inv-modal-backdrop').hidden = true; }
    $('#inv-modal-close')?.addEventListener('click', closeModal);
    $('#inv-modal-backdrop')?.addEventListener('click', (e) => { if (e.target.id === 'inv-modal-backdrop') closeModal(); });

    function switchView(viewId, opts = {}) {
        const target = viewId || 'requests';
        state.activeView = target;
        document.querySelectorAll('.ew-view').forEach((v) => v.classList.toggle('active', v.dataset.viewPanel === target));
        document.querySelectorAll('.ew-nav-item').forEach((n) => n.classList.toggle('active', n.dataset.view === target));
        document.querySelectorAll('.ew-topbar-link[data-goto-view]').forEach((t) => t.classList.toggle('active', t.dataset.gotoView === target));
        const ovBand = document.getElementById('investor-overview-band');
        const compactBar = document.getElementById('investor-compact-bar');
        if (ovBand) ovBand.style.display = target === 'requests' ? '' : 'none';
        if (compactBar) compactBar.style.display = target === 'requests' ? 'none' : 'flex';
        $('#ew-sidebar')?.classList.remove('open');
        $('#ew-sidebar-backdrop')?.classList.remove('open');
        if ($('#user-menu-popover')) $('#user-menu-popover').hidden = true;
        if ($('#notif-popover')) $('#notif-popover').hidden = true;

        if (opts && opts.focusDealId) {
            setTimeout(() => {
                const card = document.getElementById(`deal-card-${opts.focusDealId}`);
                if (card) {
                    card.scrollIntoView({ behavior: 'smooth', block: 'start' });
                    card.style.outline = '2px solid #be123c';
                    setTimeout(() => { card.style.outline = ''; }, 1800);
                    return;
                }
                window.scrollTo({ top: 0, behavior: 'instant' });
            }, 30);
        } else {
            window.scrollTo({ top: 0, behavior: 'instant' });
        }
    }

    document.addEventListener('click', (e) => {
        const navBtn = e.target.closest('[data-view], [data-goto-view]');
        if (navBtn) {
            const view = navBtn.dataset.view || navBtn.dataset.gotoView;
            const focusDealId = navBtn.dataset.focusDeal ? Number(navBtn.dataset.focusDeal) : null;
            if (view) switchView(view, focusDealId ? { focusDealId } : {});
        }
    });
    $('#ew-menu-toggle')?.addEventListener('click', () => {
        $('#ew-sidebar')?.classList.toggle('open');
        $('#ew-sidebar-backdrop')?.classList.toggle('open');
    });
    $('#ew-sidebar-backdrop')?.addEventListener('click', () => {
        $('#ew-sidebar')?.classList.remove('open');
        $('#ew-sidebar-backdrop')?.classList.remove('open');
    });
    $('#notif-btn')?.addEventListener('click', (e) => {
        e.stopPropagation();
        if ($('#user-menu-popover')) $('#user-menu-popover').hidden = true;
        if ($('#notif-popover')) $('#notif-popover').hidden = !$('#notif-popover').hidden;
    });
    $('#user-menu-btn')?.addEventListener('click', (e) => {
        e.stopPropagation();
        if ($('#notif-popover')) $('#notif-popover').hidden = true;
        if ($('#user-menu-popover')) $('#user-menu-popover').hidden = !$('#user-menu-popover').hidden;
    });
    document.addEventListener('click', () => {
        if ($('#notif-popover')) $('#notif-popover').hidden = true;
        if ($('#user-menu-popover')) $('#user-menu-popover').hidden = true;
    });

    const doSignOut = async () => {
        if (window.EWAuth?.signOut) return window.EWAuth.signOut();
        try { await fetch('/api/auth/logout', { method: 'POST', credentials: 'same-origin' }); } catch (_) {}
        window.location.href = LOGIN_URL;
    };
    $('#signout-btn')?.addEventListener('click', doSignOut);
    $('#topbar-signout-btn')?.addEventListener('click', doSignOut);

    // ==================== RAZORPAY UPGRADE & PROMOTION MODALS ====================

    let liveInvestorPlans = null;
    async function loadLiveInvestorPlans() {
        try {
            const res = await fetch('/api/subscriptions/plans?role=INVESTOR', { cache: 'no-store' });
            if (!res.ok) return null;
            const list = await res.json();
            if (Array.isArray(list) && list.length) {
                liveInvestorPlans = list;
                return list;
            }
        } catch (_) {}
        return null;
    }

    function getInvestorPlanMeta(tier) {
        const key = String(tier || 'FREE').toUpperCase();
        const dbMatch = Array.isArray(liveInvestorPlans)
            ? liveInvestorPlans.find((p) => String(p.tier || '').toUpperCase() === key)
            : null;
        if (dbMatch) {
            return {
                tier: key,
                name: dbMatch.planName || key,
                price: Number(dbMatch.monthlyPrice ?? 0),
                features: Array.isArray(dbMatch.features) ? dbMatch.features : []
            };
        }
        return null;
    }

    async function startPlanUpgradeCheckout(tier, buttonEl) {
        const cleanTier = String(tier || 'PRO').toUpperCase() === 'ENTERPRISE' ? 'ENTERPRISE' : 'PRO';
        await loadLiveInvestorPlans();
        const dbMeta = getInvestorPlanMeta(cleanTier);
        const amount = dbMeta && dbMeta.price > 0 ? dbMeta.price : (cleanTier === 'ENTERPRISE' ? 14999 : 3999);
        if (!window.EWRazorpay) {
            showToast('Razorpay Checkout utility is not loaded.');
            return;
        }
        try {
            const res = await window.EWRazorpay.checkout({
                amount,
                currency: 'INR',
                receipt: `inv_sub_${cleanTier}_${Date.now()}`,
                description: `Entertainment World ${dbMeta?.name || ('Investor ' + cleanTier)} Plan (30 Days)`,
                buttonEl,
                metadata: {
                    moduleType: 'INVESTOR_SUBSCRIPTION',
                    subscriptionTier: cleanTier,
                    billingCycle: 'MONTHLY'
                }
            });
            if (res && res.verified) {
                closeModal();
                showToast(`${dbMeta?.name || ('Investor ' + cleanTier)} unlocked via Razorpay! Verified Investor badge active.`);
                await refreshDashboard();
            }
        } catch (err) {
            if (err && err.cancelled) return;
            showToast(err.message || 'Upgrade payment could not be completed.');
        }
    }

    async function openSubscriptionUpgradeModal(highlightTier = 'PRO', bannerNote = '') {
        const curTier = effectiveTier();
        await loadLiveInvestorPlans();
        const freeDb = getInvestorPlanMeta('FREE');
        const proDb = getInvestorPlanMeta('PRO');
        const entDb = getInvestorPlanMeta('ENTERPRISE');
        const freePrice = freeDb ? freeDb.price : 0;
        const proPrice = proDb ? proDb.price : 3999;
        const entPrice = entDb ? entDb.price : 14999;
        const renderFeats = (feats, fallback) => (feats && feats.length ? feats : fallback).map((f) => `<li>${esc(f)}</li>`).join('');
        openModal('Investor Subscription Plans (Razorpay INR)', `
            ${bannerNote ? `<div style="background:#fef2f2;border:1px solid #fecaca;color:#991b1b;padding:10px 12px;border-radius:10px;font-size:13px;margin-bottom:14px;">${esc(bannerNote)}</div>` : ''}
            <div class="ew-plan-grid">
                <div class="ew-plan-card">
                    <span class="ew-tier-badge ew-tier-FREE">${esc(freeDb?.name || 'Investor Basic')}</span>
                    <strong style="font-size:1.35rem;">₹${freePrice.toLocaleString('en-IN')} <small style="font-weight:500;color:#64748b;">/month</small></strong>
                    <ul style="font-size:12.5px;padding-left:18px;margin:4px 0;display:grid;gap:4px;">
                        ${renderFeats(freeDb?.features, ['Preview-only Dashboard access', 'Projects & pitches remain blurred', '0 outgoing requests before taking a pass', 'Take PRO or ENTERPRISE pass anytime'])}
                    </ul>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" disabled style="margin-top:auto;">
                        ${curTier === 'FREE' ? 'Current Plan' : 'Included Base Tier'}
                    </button>
                </div>

                ${(!Array.isArray(liveInvestorPlans) || proDb) ? `
                <div class="ew-plan-card ${highlightTier === 'PRO' ? 'recommended' : ''}">
                    <span class="ew-tier-badge ew-tier-PRO">${esc(proDb?.name || 'Investor Premium')} • RECOMMENDED</span>
                    <strong style="font-size:1.35rem;">₹${proPrice.toLocaleString('en-IN')} <small style="font-weight:500;color:#64748b;">/month</small></strong>
                    <ul style="font-size:12.5px;padding-left:18px;margin:4px 0;display:grid;gap:4px;">
                        ${renderFeats(proDb?.features, ['Unlimited outgoing funding requests', '"Verified Investor" badge & HIGH priority requests', 'NDA-gated Pitch Decks & Financial Breakdowns', 'Advanced filters (genre, budget, expected ROI)', 'Direct Deal Room messaging'])}
                    </ul>
                    ${curTier === 'PRO'
                        ? '<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" disabled style="margin-top:auto;">✓ Active Plan</button>'
                        : `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-rzp-upgrade="PRO" style="margin-top:auto;">Upgrade via Razorpay (₹${proPrice.toLocaleString('en-IN')})</button>`}
                </div>` : ''}

                ${(!Array.isArray(liveInvestorPlans) || entDb) ? `
                <div class="ew-plan-card ${highlightTier === 'ENTERPRISE' ? 'recommended' : ''}">
                    <span class="ew-tier-badge ew-tier-ENTERPRISE">${esc(entDb?.name || 'Investor Pro')}</span>
                    <strong style="font-size:1.35rem;">₹${entPrice.toLocaleString('en-IN')} <small style="font-weight:500;color:#64748b;">/month</small></strong>
                    <ul style="font-size:12.5px;padding-left:18px;margin:4px 0;display:grid;gap:4px;">
                        ${renderFeats(entDb?.features, ['Everything in PRO', 'Milestone / Tranche Funding Tracker', 'ROI & Portfolio Analytics charts', 'VIP top-of-list placement on Production House Dashboards', 'Multi-member Team Access (10 seats)'])}
                    </ul>
                    ${curTier === 'ENTERPRISE'
                        ? '<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" disabled style="margin-top:auto;">✓ Active Plan</button>'
                        : `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-rzp-upgrade="ENTERPRISE" style="margin-top:auto;">Upgrade via Razorpay (₹${entPrice.toLocaleString('en-IN')})</button>`}
                </div>` : ''}
            </div>
        `);
    }

    async function startPromotionCheckout(packageCode, buttonEl) {
        const cleanPkg = String(packageCode || 'SPOTLIGHT_7D').toUpperCase();
        const amount = cleanPkg === 'PROMO_30D' ? 4999 : 1499;
        if (!window.EWRazorpay) {
            showToast('Razorpay Checkout utility is not loaded.');
            return;
        }
        try {
            const res = await window.EWRazorpay.checkout({
                amount,
                currency: 'INR',
                receipt: `inv_promo_${cleanPkg}_${Date.now()}`,
                description: cleanPkg === 'PROMO_30D' ? '30-Day Investor Brand Promotion' : '7-Day Investor Spotlight Boost',
                buttonEl,
                metadata: {
                    moduleType: 'BRAND_PROMOTION',
                    targetType: 'INVESTOR',
                    packageCode: cleanPkg
                }
            });
            if (res && res.verified) {
                closeModal();
                showToast('Featured Spotlight Boost activated via Razorpay!');
                await refreshDashboard();
            }
        } catch (err) {
            if (err && err.cancelled) return;
            showToast(err.message || 'Promotion payment failed.');
        }
    }

    function openPromotionModal() {
        const sub = state.subscription || {};
        openModal('Promote Brand & Featured Spotlight', `
            <p class="ew-meta-note" style="margin-bottom:14px;">Boost your Investor profile to the top of Production House discovery feeds with a verified <strong>Promoted / Featured</strong> badge.</p>
            ${sub.isPromoted ? `<div style="background:#fffbeb;border:1px solid #fde68a;color:#92400e;padding:10px 12px;border-radius:10px;font-size:13px;margin-bottom:14px;">★ Your profile currently has an active Spotlight (${esc(sub.promotionPackageCode || 'PROMO')}) until <strong>${esc(String(sub.promotionExpiryDate || '').slice(0, 10))}</strong>.</div>` : ''}
            <div class="ew-plan-grid">
                <div class="ew-plan-card">
                    <span class="ew-badge-promoted">★ 7-DAY SPOTLIGHT</span>
                    <strong style="font-size:1.35rem;">₹1,499 <small style="font-weight:500;color:#64748b;">/ 7 days</small></strong>
                    <p style="font-size:13px;color:#475569;">Priority placement in Production House Investor Directory &amp; Promoted badge for 7 days.</p>
                    <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-rzp-promote="SPOTLIGHT_7D" style="margin-top:auto;">Promote Now (₹1,499)</button>
                </div>
                <div class="ew-plan-card recommended">
                    <span class="ew-badge-promoted">★ 30-DAY BRAND PROMOTION</span>
                    <strong style="font-size:1.35rem;">₹4,999 <small style="font-weight:500;color:#64748b;">/ 30 days</small></strong>
                    <p style="font-size:13px;color:#475569;">Full-month Featured Investor banner placement across marketplace &amp; studio pitch workflows.</p>
                    <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-rzp-promote="PROMO_30D" style="margin-top:auto;">Promote Now (₹4,999)</button>
                </div>
            </div>
        `);
    }

    // ==================== NDA-GATED PITCH DECK VIEWER ====================

    async function openPitchDeckViewer(projectId) {
        if (!isProOrAbove()) {
            openSubscriptionUpgradeModal('PRO', 'NDA-gated Pitch Decks, Detailed Budget Breakdowns, and Expected ROI Projections require PRO or ENTERPRISE.');
            return;
        }
        try {
            const [proj, wm] = await Promise.all([
                api(`/api/investor/projects/${projectId}/pitch-deck`),
                api('/api/investor/watermark-context').catch(() => null)
            ]);
            await renderPitchDeckModal(proj, wm);
        } catch (err) {
            showToast(err.message);
        }
    }

    async function renderPitchDeckModal(proj, wmCtx = null) {
        const unlocked = Boolean(proj.financialsUnlocked || proj.ndaSigned);
        if (!unlocked) {
            openModal(`Digital Mutual NDA — ${proj.projectTitle}`, `
                <div style="display:grid;gap:12px;">
                    <div style="background:#faf8f5;border:1px solid #e7e2d9;border-radius:12px;padding:14px;font-size:13px;line-height:1.55;">
                        <strong>Confidentiality &amp; Non-Disclosure Agreement</strong>
                        <p style="margin:6px 0 0;">By checking below, you agree to keep all confidential budgets, script pitch decks, revenue-share waterfall structures, and projected ROI figures for <strong>${esc(proj.projectTitle)}</strong> (${esc(proj.companyName)}) strictly confidential for due-diligence evaluation only.</p>
                    </div>
                    <label style="display:flex;align-items:flex-start;gap:8px;font-size:13px;font-weight:600;cursor:pointer;">
                        <input type="checkbox" id="nda-accept-checkbox" style="margin-top:3px;">
                        <span>I accept the Digital Mutual NDA and agree to treat this Pitch Deck &amp; Financial Breakdown as confidential.</span>
                    </label>
                    <div style="display:flex;justify-content:flex-end;gap:8px;">
                        <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" id="sign-nda-submit-btn" data-nda-proj="${proj.projectId}">Sign NDA &amp; Reveal Financials</button>
                    </div>
                </div>
            `);
            document.getElementById('sign-nda-submit-btn')?.addEventListener('click', async () => {
                const cb = document.getElementById('nda-accept-checkbox');
                const btn = document.getElementById('sign-nda-submit-btn');
                if (!cb || !cb.checked) {
                    showToast('Please check the Digital NDA acceptance box first.');
                    return;
                }
                if (btn) { btn.disabled = true; btn.textContent = 'Signing NDA...'; }
                try {
                    const res = await api(`/api/investor/projects/${proj.projectId}/sign-nda`, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ accepted: true })
                    });
                    showToast('Digital NDA signed! Pitch Deck & Financial Breakdown unlocked.');
                    await refreshDashboard();
                    await renderPitchDeckModal(res.project || proj, wmCtx);
                } catch (err) {
                    if (btn) { btn.disabled = false; btn.textContent = 'Sign NDA & Reveal Financials'; }
                    showToast(err.message);
                }
            });
            return;
        }

        const matchedDeal = (state.deals || []).find((d) => Number(d.projectId) === Number(proj.projectId));
        const matchedReq = (state.requests || []).find((r) => Number(r.projectId) === Number(proj.projectId));
        const auditTargetId = matchedDeal?.dealId || matchedReq?.requestId || null;

        let watermarkLine = wmCtx?.watermarkText || `${state.profile?.investorName || 'Investor'} | ${state.profile?.panOrCin || 'KYC-ID'} | ${new Date().toISOString().slice(0, 19).replace('T', ' ')}`;
        if (auditTargetId) {
            try {
                const logged = await api(`/api/investor/deals/${auditTargetId}/audit`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        documentId: `DECK-${proj.projectId}`,
                        documentName: `${proj.projectTitle} Pitch Deck & Financials`,
                        actionType: 'VIEWED_DECK'
                    })
                });
                if (logged?.watermarkText) watermarkLine = logged.watermarkText;
            } catch (_) {}
        }

        const safeDeckUrl = (() => {
            const raw = String(proj.pitchDeckUrl || '').trim();
            if (!raw) return '';
            if (/^(https?:\/\/|\/)/i.test(raw)) return raw;
            return `https://${raw}`;
        })();
        const embedDeckUrl = (() => {
            if (!safeDeckUrl) return '';
            const gMatch = safeDeckUrl.match(/drive\.google\.com\/file\/d\/([^/]+)/i);
            if (gMatch) return `https://drive.google.com/file/d/${gMatch[1]}/preview`;
            return safeDeckUrl;
        })();
        const isImgDeck = /\.(png|jpe?g|webp|gif)(\?.*)?$/i.test(safeDeckUrl);
        const budgetRows = Array.isArray(proj.budgetBreakdown) ? proj.budgetBreakdown : [];
        openModal(`Watermarked Deal Room — ${proj.projectTitle}`, `
            <div style="position:relative;overflow:hidden;border-radius:12px;padding:6px;">
                <div style="pointer-events:none;position:absolute;inset:0;display:grid;place-items:center;opacity:0.12;transform:rotate(-24deg);font-size:15px;font-weight:800;color:#9f1239;text-align:center;line-height:2.4;z-index:2;user-select:none;">
                    ${esc(watermarkLine)}<br/>${esc(watermarkLine)}<br/>${esc(watermarkLine)}
                </div>
                <div style="position:relative;z-index:1;display:grid;gap:12px;font-size:13.5px;">
                    <div style="background:#fef2f2;border:1px solid #fecaca;padding:8px 12px;border-radius:8px;font-size:12px;color:#991b1b;">
                        <strong>🔒 Dynamic Audit Watermark Active:</strong> ${esc(watermarkLine)}
                    </div>
                    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;background:#ecfdf5;border:1px solid #a7f3d0;padding:10px 12px;border-radius:10px;">
                        <strong style="color:#065f46;">✓ Digital NDA Signed — Confidential Financials Unlocked</strong>
                        <div style="display:flex;gap:8px;flex-wrap:wrap;">
                            ${safeDeckUrl ? `<button type="button" id="wm-toggle-preview-btn" class="ew-btn ew-btn-outline ew-btn-sm">👁 Preview Watermarked Deck</button>` : ''}
                            ${safeDeckUrl ? `<a href="${esc(safeDeckUrl)}" target="_blank" rel="noopener noreferrer" id="wm-open-deck-link" class="ew-btn ew-btn-primary ew-btn-sm">Open Full Pitch Deck ↗</a>` : '<span class="ew-meta-note">No external deck link attached</span>'}
                            <button type="button" id="wm-download-financials-btn" class="ew-btn ew-btn-outline ew-btn-sm">⬇ Download Watermarked Financials</button>
                        </div>
                    </div>
                    ${safeDeckUrl ? `
                        <div id="wm-deck-preview-wrap" hidden style="position:relative;border:1px solid #cbd5e1;border-radius:12px;overflow:hidden;background:#0f172a;">
                            <div style="pointer-events:none;position:absolute;inset:0;display:grid;place-items:center;opacity:0.18;transform:rotate(-20deg);font-size:14px;font-weight:800;color:#fff;text-align:center;z-index:3;user-select:none;">
                                ${esc(watermarkLine)}
                            </div>
                            ${isImgDeck
                                ? `<img src="${esc(safeDeckUrl)}" alt="Pitch Deck" style="display:block;width:100%;max-height:420px;object-fit:contain;background:#fff;">`
                                : `<iframe src="${esc(embedDeckUrl)}" title="Watermarked Pitch Deck" style="width:100%;height:400px;border:none;background:#fff;"></iframe>`}
                        </div>` : ''}
                    <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(160px,1fr));gap:10px;">
                        <div class="ew-stat-card"><span class="ew-stat-label">Total Est. Budget</span><strong class="ew-stat-value">${inr(proj.totalEstimatedBudget)}</strong></div>
                        <div class="ew-stat-card"><span class="ew-stat-label">Funding Goal</span><strong class="ew-stat-value">${inr(proj.fundingGoal)}</strong></div>
                        <div class="ew-stat-card"><span class="ew-stat-label">Projected ROI / Terms</span><strong class="ew-stat-value" style="font-size:0.95rem;">${esc(proj.expectedReturns || proj.equityOrRevShareTerms || '—')}</strong></div>
                    </div>
                    ${proj.investmentProposal ? `<div><strong>Investment Proposal &amp; Distribution Thesis:</strong><p style="margin:4px 0;color:#334155;">${esc(proj.investmentProposal)}</p></div>` : ''}
                    <div>
                        <strong>Line-Item Budget Breakdown (${budgetRows.length})</strong>
                        ${budgetRows.length ? `
                            <table style="width:100%;border-collapse:collapse;margin-top:6px;font-size:12.5px;">
                                <thead><tr style="text-align:left;border-bottom:1px solid #e2e8f0;"><th style="padding:6px;">Category</th><th style="padding:6px;">Item</th><th style="padding:6px;">Allocated</th><th style="padding:6px;">Spent</th></tr></thead>
                                <tbody>${budgetRows.map((b) => `<tr style="border-bottom:1px solid #f1f5f9;"><td style="padding:6px;">${esc(b.category)}</td><td style="padding:6px;">${esc(b.lineItemTitle || '—')}</td><td style="padding:6px;">${inr(b.allocatedAmount)}</td><td style="padding:6px;">${inr(b.spentAmount)}</td></tr>`).join('')}</tbody>
                            </table>` : '<p class="ew-meta-note" style="margin-top:4px;">Studio has not published itemized budget lines yet.</p>'}
                    </div>
                </div>
            </div>
        `);
        document.getElementById('wm-toggle-preview-btn')?.addEventListener('click', (ev) => {
            const box = document.getElementById('wm-deck-preview-wrap');
            if (!box) return;
            box.hidden = !box.hidden;
            ev.currentTarget.textContent = box.hidden ? '👁 Preview Watermarked Deck' : '✕ Hide Deck Preview';
        });
        document.getElementById('wm-download-financials-btn')?.addEventListener('click', async () => {
            if (auditTargetId) {
                try {
                    await api(`/api/investor/deals/${auditTargetId}/audit`, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({
                            documentId: `FIN-${proj.projectId}`,
                            documentName: `${proj.projectTitle} Watermarked Financial Breakdown`,
                            actionType: 'DOWNLOADED_FINANCIALS'
                        })
                    });
                } catch (_) {}
            }
            const budgetTableHtml = budgetRows.length
                ? `<table style="width:100%;border-collapse:collapse;margin-top:14px;font-size:13px;"><thead><tr style="background:#f8fafc;"><th style="border:1px solid #cbd5e1;padding:6px;text-align:left;">Category</th><th style="border:1px solid #cbd5e1;padding:6px;text-align:left;">Item</th><th style="border:1px solid #cbd5e1;padding:6px;text-align:left;">Allocated</th><th style="border:1px solid #cbd5e1;padding:6px;text-align:left;">Spent</th></tr></thead><tbody>${budgetRows.map((b) => `<tr><td style="border:1px solid #e2e8f0;padding:6px;">${esc(b.category)}</td><td style="border:1px solid #e2e8f0;padding:6px;">${esc(b.lineItemTitle || '—')}</td><td style="border:1px solid #e2e8f0;padding:6px;">${inr(b.allocatedAmount)}</td><td style="border:1px solid #e2e8f0;padding:6px;">${inr(b.spentAmount)}</td></tr>`).join('')}</tbody></table>`
                : '<p>No line-item budget entries attached yet.</p>';
            const blob = new Blob([`<!DOCTYPE html><html><body style="font-family:Arial,sans-serif;padding:28px;max-width:860px;margin:auto;"><div style="color:#9f1239;font-weight:bold;border:1px dashed #9f1239;padding:8px;margin-bottom:16px;">WATERMARK AUDIT STAMP: ${esc(watermarkLine)}</div><h2>${esc(proj.projectTitle)} — Confidential Financials</h2><p><strong>Studio:</strong> ${esc(proj.companyName || '')} | <strong>Stage:</strong> ${esc(proj.productionStage || '')}</p><p><strong>Est. Budget:</strong> ${inr(proj.totalEstimatedBudget)} | <strong>Funding Goal:</strong> ${inr(proj.fundingGoal)} | <strong>Terms / ROI:</strong> ${esc(proj.expectedReturns || proj.equityOrRevShareTerms || '—')}</p>${proj.investmentProposal ? `<p><strong>Investment Proposal:</strong> ${esc(proj.investmentProposal)}</p>` : ''}<h3>Line-Item Budget Breakdown</h3>${budgetTableHtml}</body></html>`], { type: 'text/html' });
            const a = document.createElement('a');
            a.href = URL.createObjectURL(blob);
            a.download = `${(proj.projectTitle || 'Financials').replace(/[^a-zA-Z0-9_-]/g, '_')}_Watermarked.html`;
            a.click();
            showToast('Watermarked Financials downloaded & logged to Deal Room Audit Trail.');
        });
    }

    // ==================== RENDERERS ====================

    function renderProfileAndHero() {
        const p = state.profile;
        if (!p) return;
        const sub = state.subscription || {};
        const tier = effectiveTier();
        const display = p.firmName ? `${p.investorName} (${p.firmName})` : p.investorName;
        const initials = (p.investorName || 'IN').trim().split(/\s+/).slice(0, 2).map((w) => w[0]?.toUpperCase() || '').join('') || 'IN';
        $('#topbar-avatar-fallback').textContent = initials;
        $('#hero-avatar-fallback').textContent = initials;
        $('#topbar-user-name').textContent = p.investorName || 'Investor';
        $('#user-name').textContent = display;
        $('#user-email').textContent = p.email || '';
        $('#hero-investor-name').textContent = display;
        $('#side-model-pill').textContent = `${tier} • ${p.investmentModel || 'Equity'} Investor`;

        const badge = $('#hero-verified-badge');
        if (badge) {
            const isVer = Boolean(p.isVerified || p.verified);
            badge.className = isVer ? 'ew-badge-verified' : 'ew-badge-unverified';
            badge.textContent = isVer ? '✓ Verified Investor' : 'Pending KYC / Upgrade';
        }
        $('#hero-investor-meta').textContent = `Tier: ${tier} • Ticket Range: ${inr(p.minTicketSize)} – ${p.maxTicketSize > 0 ? inr(p.maxTicketSize) : 'Flexible'} • Genres: ${p.preferredGenres || 'All Genres'}`;

        // Toggle sidebar soft locks
        const lockState = !isEnterprise();
        ['lock-tranches', 'lock-analytics', 'lock-team'].forEach((id) => {
            const el = document.getElementById(id);
            if (el) el.style.display = lockState ? 'inline-flex' : 'none';
        });
        const roiInput = $('#mp-min-roi');
        if (roiInput) {
            roiInput.disabled = !isProOrAbove();
            roiInput.title = isProOrAbove() ? 'Filter projects by expected ROI %' : 'Upgrade to PRO to unlock ROI filtering';
        }

        $('#ip-name').value = p.investorName || '';
        $('#ip-firm').value = p.firmName || '';
        $('#ip-min-ticket').value = p.minTicketSize ?? 0;
        $('#ip-max-ticket').value = p.maxTicketSize ?? 0;
        $('#ip-model').value = p.investmentModel || 'Equity';
        $('#ip-city').value = p.city || '';
        $('#ip-genres-text').value = p.preferredGenres || '';
        $('#ip-website').value = p.websiteUrl || '';
        $('#ip-bio').value = p.bio || '';
        if ($('#ip-pan-cin')) $('#ip-pan-cin').value = p.panOrCin || '';
        if ($('#ip-investor-type')) $('#ip-investor-type').value = p.investorType || 'INDIVIDUAL';
        if ($('#ip-bank-name')) $('#ip-bank-name').value = p.registeredBankName || '';
        if ($('#ip-bank-last4')) $('#ip-bank-last4').value = p.registeredBankAccountLast4 || '';
        if ($('#ip-bank-ifsc')) $('#ip-bank-ifsc').value = p.registeredBankIfsc || '';
        const kycBox = $('#ip-kyc-status-box');
        if (kycBox) {
            const kycSt = String(p.kycStatus || 'PENDING_REVIEW').toUpperCase();
            kycBox.style.color = kycSt === 'APPROVED' ? '#065f46' : (kycSt === 'REJECTED' ? '#b91c1c' : '#92400e');
            kycBox.textContent = `KYC & Bank Verification Status: ${kycSt}` + (p.kycRemarks ? ` — ${p.kycRemarks}` : '');
        }

        const chosen = new Set((p.preferredGenresList || []).map((g) => g.toLowerCase()));
        document.querySelectorAll('#ip-genre-chips input[type="checkbox"]').forEach((cb) => {
            cb.checked = chosen.has(cb.value.toLowerCase());
        });

        renderPlanQuotaWidget(sub);
        if ($('#compact-inv-name')) $('#compact-inv-name').textContent = p.firmName ? `${p.investorName} (${p.firmName})` : (p.investorName || 'Investor Workspace');
        if ($('#compact-tier-pill')) $('#compact-tier-pill').textContent = `${effectiveTier()} · KYC: ${p.kycStatus || 'PENDING'}`;
    }

    function renderPlanQuotaWidget(sub) {
        renderInvestorPassGateBanner();
        const box = $('#investor-plan-quota-widget');
        if (!box) return;
        const tier = effectiveTier();
        const used = Number(sub.monthlyRequestsUsed || 0);
        const limit = Number(sub.monthlyRequestLimit ?? 3);
        const isFree = tier === 'FREE';
        const pct = isFree ? Math.min(100, Math.round((used / Math.max(1, limit)) * 100)) : 100;
        const expiryStr = sub.planExpiryDate ? String(sub.planExpiryDate).slice(0, 10) : (isFree ? 'No Expiry (Free Tier)' : 'Active');

        const p = state.profile || {};
        const bankMissing = !p.panOrCin || !/^\d{4}$/.test(String(p.registeredBankAccountLast4 || '')) || !p.registeredBankIfsc;
        box.innerHTML = `
            <div class="ew-plan-quota-card">
                <div style="min-width:260px;flex:1;">
                    <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                        <span class="ew-tier-badge ew-tier-${esc(tier)}">${esc(tier)} PLAN</span>
                        ${sub.isPromoted ? `<span class="ew-badge-promoted">★ PROMOTED / FEATURED</span>` : ''}
                        ${sub.isVerified ? `<span class="ew-badge-verified">✓ Verified Investor</span>` : ''}
                        <span class="ew-meta-note">Expiry: <strong>${esc(expiryStr)}</strong></span>
                    </div>
                    ${bankMissing ? `
                        <div class="ew-kyc-alert-banner" style="margin-top:8px;padding:8px 12px;border-radius:10px;background:rgba(217,119,6,0.12);border:1px solid rgba(217,119,6,0.35);color:var(--gold, #d97706);backdrop-filter:blur(8px);-webkit-backdrop-filter:blur(8px);font-size:12px;display:flex;align-items:center;justify-content:space-between;flex-wrap:wrap;gap:8px;">
                            <span><strong>Section 42 Bank &amp; PAN Setup Needed:</strong> Register your PAN/CIN, Bank Last-4 &amp; IFSC to submit bank-matched escrow transfers.</span>
                            <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-goto-view="profile">Complete KYC Profile →</button>
                        </div>` : ''}
                    ${isFree ? `
                        <div style="margin-top:8px;">
                            <div style="display:flex;justify-content:space-between;font-size:12.5px;font-weight:700;">
                                <span>Subscription Pass Required</span>
                                <span style="color:#f87171;">Preview Only · Requests Locked</span>
                            </div>
                            <div class="ew-progress-bar"><div class="ew-progress-fill" style="width:0%;"></div></div>
                            <div style="font-size:12px;color:#fca5a5;font-weight:700;">Take a PRO or ENTERPRISE pass inside your dashboard to unblur projects, inspect pitch decks, and send requests.</div>
                        </div>` : `
                        <div style="margin-top:8px;font-size:13px;color:#065f46;font-weight:600;">
                            ✓ Unlimited Outgoing Requests • Priority Placement: <strong>${esc(sub.priorityLevel || 'HIGH')}</strong> • Verified Syndicate Active
                        </div>`}
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-open-promote-modal>★ ${sub.isPromoted ? 'Spotlight Active' : 'Promote Brand'}</button>
                    <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-open-upgrade-modal="PRO">${isFree ? 'Take Subscription Pass →' : 'Manage Plan'}</button>
                </div>
            </div>
        `;
    }

    function renderKpis() {
        const k = state.kpis || {};
        $('#investor-kpi-strip').innerHTML = [
            { label: 'Direct Requests Received', val: k.directRequestsReceived || 0, view: 'requests' },
            { label: 'Open Projects Available', val: k.openProjectsAvailable || 0, view: 'marketplace' },
            { label: 'Active Deals', val: k.activeDeals || 0, view: 'deals' },
            { label: 'Total Committed Capital', val: inr(k.totalCommittedCapital || 0), view: 'deals' }
        ].map((item) => `
            <article class="ew-stat-card" style="cursor:pointer;" data-kpi-jump="${item.view}">
                <span class="ew-stat-label">${esc(item.label)}</span>
                <strong class="ew-stat-value">${esc(item.val)}</strong>
            </article>`).join('');
        document.querySelectorAll('[data-kpi-jump]').forEach((el) => el.addEventListener('click', () => switchView(el.dataset.kpiJump)));

        $('#badge-requests').textContent = state.requests.filter((r) => r.status === 'PENDING').length;
        $('#badge-marketplace').textContent = state.marketplace.length;
        $('#badge-deals').textContent = state.deals.length;
    }

    function renderNotifications() {
        const unread = state.notifications.filter((n) => !n.readFlag).length;
        if ($('#notif-dot')) $('#notif-dot').style.display = unread > 0 ? 'block' : 'none';
        if ($('#notif-count')) {
            $('#notif-count').textContent = String(unread);
            $('#notif-count').classList.toggle('has-unread', unread > 0);
        }
        $('#notif-list').innerHTML = state.notifications.slice(0, 10).map((n) => `
            <div class="ew-notif-item" style="background:${n.readFlag ? '#fff' : '#fff5f7'};cursor:pointer;" data-notif-read="${n.id}">
                <strong>${esc(n.title)}</strong>
                <div class="ew-meta-note">${esc(n.message)}</div>
            </div>`).join('') || '<p class="ew-meta-note" style="padding:10px;">No notifications yet.</p>';
    }

    function renderRequests() {
        const el = $('#inv-requests-list');
        if (!state.requests.length) {
            el.innerHTML = '<article class="ew-panel"><p class="ew-meta-note">No direct investment requests yet. Casting Studios can discover and pitch you from your Investor Profile, or send funding requests in the Live Project Marketplace.</p></article>';
            return;
        }
        el.innerHTML = state.requests.map((r) => {
            const inner = `
                <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;flex-wrap:wrap;">
                    <div>
                        <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                            <span class="ew-verified-pill">${esc(r.status)}</span>
                            <span class="ew-tier-badge ew-tier-${esc(r.direction === 'INVESTOR_TO_COMPANY' ? 'PRO' : 'FREE')}">${esc(r.direction === 'INVESTOR_TO_COMPANY' ? 'Outgoing Request' : 'Incoming Studio Pitch')}</span>
                            ${r.priorityLevel && r.priorityLevel !== 'NORMAL' ? `<span class="ew-badge-promoted">${esc(r.priorityLevel)} PRIORITY</span>` : ''}
                        </div>
                        <h3 style="margin-top:6px;">${esc(r.projectTitle)}</h3>
                        <p class="ew-meta-note">${esc(r.companyName)} ${r.companyVerified ? '✓ Verified Studio' : ''} • ${esc(r.companyCity || '')}</p>
                    </div>
                    <strong style="color:var(--accent, #10b981);font-size:1.05rem;">Ask: ${inr(r.askAmount)}</strong>
                </div>
                <p style="font-size:13px;margin:8px 0;"><strong>Logline:</strong> ${esc(r.logline || '—')}</p>
                ${renderSection42Stepper(r.stepperStep, r.complianceStatus)}
                <p style="font-size:13px;margin:4px 0;"><strong>Proposed Terms:</strong> ${esc(r.proposedTerms || 'Negotiable')} • <strong>Stage:</strong> ${esc(r.productionStage || '—')}</p>
                ${r.pas4OfferLetterUrl ? `<p class="ew-meta-note">📄 <strong>PAS-4 Offer Letter:</strong> <a href="${esc(r.pas4OfferLetterUrl)}" target="_blank" rel="noopener noreferrer" style="color:var(--accent, #10b981);font-weight:700;">View PAS-4 Offer ↗</a></p>` : ''}
                ${r.complianceStatus === 'PAYMENT_CONFIRMED' && r.allotmentDeadlineDate ? `<div style="background:rgba(217,119,6,0.12);border:1px solid rgba(217,119,6,0.35);border-radius:8px;padding:8px 10px;font-size:12.5px;color:var(--gold, #d97706);margin:6px 0;">⏳ <strong>60-Day Statutory Share Allotment Window:</strong> ${Math.max(0, Number(r.allotmentDaysRemaining || 0))} Days Remaining (Due ${esc(r.allotmentDeadlineDate)})</div>` : ''}
                ${r.pitchMessage ? `<p style="font-size:13px;margin:6px 0;background:rgba(255,255,255,0.04);border:1px solid rgba(255,255,255,0.08);color:var(--text, #7e93ab);padding:8px 10px;border-radius:8px;">${esc(r.pitchMessage)}</p>` : ''}
                ${r.investorResponseNote ? `<p class="ew-meta-note"><strong>Response Note:</strong> ${esc(r.investorResponseNote)}</p>` : ''}
                <div class="ew-card-actions" style="margin-top:10px;">
                    ${r.direction !== 'INVESTOR_TO_COMPANY' && ['PENDING', 'REQUEST_SENT', 'VIEWED', 'MORE_INFO_REQUESTED'].includes(String(r.status || '').toUpperCase()) ? `
                        <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-req-act="ACCEPT" data-id="${r.requestId}">Accept &amp; Open Deal Room</button>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-req-act="REQUEST_INFO" data-id="${r.requestId}">Request More Info</button>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-req-act="DECLINE" data-id="${r.requestId}">Decline</button>
                    ` : ''}
                    ${r.dealId ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-goto-view="deals" data-focus-deal="${r.dealId}">Open Deal Room →</button>` : ''}
                    ${r.complianceStatus === 'SHARES_ALLOTTED' && (r.dealId || r.requestId) ? `<a href="/api/investor/deals/${r.dealId || r.requestId}/allotment-certificate/download" target="_blank" class="ew-btn ew-btn-primary ew-btn-sm">⬇ Official Share Allotment Certificate</a>` : ''}
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-view-pitch="${r.projectId}">
                        ${isProOrAbove() ? (r.ndaSigned ? 'View Pitch Deck & Financials' : '🔒 Sign NDA & View Financials') : '🔒 Upgrade to Unlock Pitch Deck'}
                    </button>
                </div>`;
            return isProOrAbove() ? `<article class="ew-panel">${inner}</article>` : wrapBlurPanelIfFree(inner, 'Pitch Request Locked · Take Pass');
        }).join('');
    }

    function renderMarketplace(items = state.marketplace) {
        const banner = $('#inv-featured-spotlight-banner');
        const promotedItems = (items || []).filter((p) => p.isPromoted || p.promoted);
        if (banner) {
            banner.innerHTML = promotedItems.length ? (isProOrAbove() ? `
                <div class="ew-featured-banner">
                    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;">
                        <div>
                            <span class="ew-badge-promoted">★ FEATURED / SPONSORED SPOTLIGHT (${promotedItems.length})</span>
                            <h3 style="margin:6px 0 2px;color:#fff;">${esc(promotedItems[0].projectTitle)} — ${esc(promotedItems[0].companyName)}</h3>
                            <p style="margin:0;font-size:13px;color:#e2e8f0;">${esc(promotedItems[0].logline || '')} • Goal: <strong>${inr(promotedItems[0].fundingGoal)}</strong></p>
                        </div>
                        <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-express-proj="${promotedItems[0].projectId}">Inspect Spotlight Deal</button>
                    </div>
                </div>` : wrapBlurPanelIfFree(`
                    <span class="ew-badge-promoted">★ FEATURED / SPONSORED SPOTLIGHT (${promotedItems.length})</span>
                    <h3 style="margin:6px 0 2px;color:#fff;">${esc(promotedItems[0].projectTitle)} — ${esc(promotedItems[0].companyName)}</h3>
                    <p style="margin:0;font-size:13px;color:#e2e8f0;">Goal: <strong>${inr(promotedItems[0].fundingGoal)}</strong></p>
                `, 'Spotlight Deal Locked · Take Pass')) : '';
        }

        const savedOnly = Boolean($('#mp-saved-only')?.checked);
        const visibleItems = savedOnly ? (items || []).filter((p) => Boolean(state.wishlistByProjectId[String(p.projectId)])) : (items || []);
        const cmpBtn = $('#mp-compare-btn');
        if (cmpBtn) cmpBtn.textContent = `Compare Deals (${state.compareProjectIds.length})`;

        const el = $('#inv-marketplace-grid');
        if (!visibleItems.length) {
            el.innerHTML = `<article class="ew-panel"><p class="ew-meta-note">${savedOnly ? 'No saved watchlist deals yet. Click "☆ Save" on any project card below.' : 'No funding-open projects available matching your current filters.'}</p></article>`;
            return;
        }
        const quotaBlocked = isQuotaBlocked();
        el.innerHTML = visibleItems.map((p) => {
            const pct = Math.max(0, Math.min(100, Number(p.fundingProgressPct || 0)));
            const promo = Boolean(p.isPromoted || p.promoted);
            const rd = p.readiness || {};
            const smartReasons = Array.isArray(p.smartMatchReasons) ? p.smartMatchReasons : [];
            const isSaved = Boolean(state.wishlistByProjectId[String(p.projectId)]);
            const isCmp = state.compareProjectIds.includes(Number(p.projectId));
            const cardInner = `
                    <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;">
                        <div>
                            <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                                ${promo ? '<span class="ew-badge-promoted">★ Promoted / Featured</span>' : ''}
                                ${p.isSmartMatch ? `<span class="ew-tier-badge ew-tier-PRO" title="${esc(smartReasons.join(', '))}">★ Thesis Smart Match</span>` : ''}
                                ${p.isFullyFunded ? '<span class="ew-badge-verified">✓ 100% Funded</span>' : ''}
                                <span class="ew-verified-pill">${esc(p.productionStage || 'Active')}</span>
                            </div>
                            <h3 style="margin-top:6px;">${esc(p.projectTitle)}</h3>
                            <p class="ew-meta-note">${esc(p.companyName)} ${p.companyVerified ? '✓' : ''} • ${esc(p.projectType)} (${esc(p.projectLanguage || 'Multi')})</p>
                        </div>
                        <div style="display:flex;flex-direction:column;align-items:flex-end;gap:4px;">
                            <strong>${pct}% Funded</strong>
                            <label style="display:inline-flex;align-items:center;gap:4px;font-size:11.5px;font-weight:700;cursor:pointer;color:var(--muted, #5d728a);">
                                <input type="checkbox" data-compare-proj="${p.projectId}" ${isCmp ? 'checked' : ''}> Compare
                            </label>
                        </div>
                    </div>
                    <div class="ew-progress-bar"><div class="ew-progress-fill" style="width:${pct}%;"></div></div>
                    <p class="ew-meta-note">Syndicate: <strong>${Number(p.coInvestorsCount || 0)} Co-Investor${Number(p.coInvestorsCount || 0) === 1 ? '' : 's'}</strong> • Raised <strong>${inr(p.amountRaised)}</strong> of Goal <strong>${inr(p.fundingGoal)}</strong> • Remaining: <strong>${inr(p.remainingFundingGoal ?? Math.max(0, Number(p.fundingGoal || 0) - Number(p.amountRaised || 0)))}</strong>${p.totalEstimatedBudget ? ` • Est. Budget: <strong>${inr(p.totalEstimatedBudget)}</strong>` : ''}</p>
                    <div style="display:flex;gap:6px;flex-wrap:wrap;margin:6px 0;font-size:11.5px;">
                        <span class="ew-verified-pill" style="background:rgba(255,255,255,0.06);color:var(--head, #a8bbd0);border-color:rgba(255,255,255,0.14);">🎬 ${esc(rd.readinessLabel || 'Casting Active')}</span>
                        <span class="ew-verified-pill" style="background:rgba(255,255,255,0.06);color:var(--head, #a8bbd0);border-color:rgba(255,255,255,0.14);">Confirmed Cast: ${Number(rd.confirmedCastCount || 0)}</span>
                        <span class="ew-verified-pill" style="background:rgba(255,255,255,0.06);color:var(--head, #a8bbd0);border-color:rgba(255,255,255,0.14);">Shortlisted: ${Number(rd.shortlistedCount || 0)}</span>
                        <span class="ew-verified-pill" style="background:rgba(255,255,255,0.06);color:var(--head, #a8bbd0);border-color:rgba(255,255,255,0.14);">Influencer Promos: ${Number(rd.activePromoRequestsCount || 0)}</span>
                    </div>
                    <p style="font-size:13px;margin:8px 0;">${esc(p.logline || '')}</p>
                    <p class="ew-meta-note"><strong>Returns / ROI:</strong> ${esc(p.expectedReturns || 'Public Summary Only')}${smartReasons.length ? ` • <span style="color:var(--accent, #10b981);font-weight:700;">Match: ${esc(smartReasons.join(', '))}</span>` : ''}</p>
                    <div class="ew-card-actions" style="margin-top:10px;display:flex;gap:8px;flex-wrap:wrap;">
                        <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-express-proj="${p.projectId}" ${quotaBlocked ? 'data-quota-blocked="true" style="opacity:0.75;"' : ''}>
                            ${quotaBlocked ? '🔒 Take Pass to Send Request' : 'Send Request / Commit Funds'}
                        </button>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-view-pitch="${p.projectId}">
                            ${isProOrAbove() ? (p.ndaSigned ? 'Pitch Deck & Financials ↗' : '🔒 View Pitch Deck (Sign NDA)') : '🔒 Unlock Pitch Deck (PRO)'}
                        </button>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-toggle-save-proj="${p.projectId}">${isSaved ? '★ Saved' : '☆ Save Deal'}</button>
                    </div>`;
            if (!isProOrAbove() || p.requiresPass) {
                return wrapBlurPanelIfFree(cardInner, 'Project Locked · Take Pass');
            }
            return `
                <article class="ew-panel" style="${promo ? 'border:2px solid var(--gold, #d97706);background:transparent;' : (p.isSmartMatch ? 'border:2px solid var(--accent, #10b981);' : '')}">
                    ${cardInner}
                </article>`;
        }).join('');
    }

    function resolvePipelineIndex(dealStage) {
        const s = String(dealStage || '').toUpperCase();
        const idx = PIPELINE_STAGES.findIndex((st) => st.aliases.includes(s));
        return idx >= 0 ? idx : 0;
    }

    async function loadDealThread(dealId) {
        const msgs = await api(`/api/investor/deals/${dealId}/messages`);
        state.openDealThreads[dealId] = msgs;
        const container = document.getElementById(`deal-thread-${dealId}`);
        if (container) {
            container.innerHTML = msgs.length ? msgs.map((m) => `
                <div class="ew-thread-msg">
                    <div style="display:flex;justify-content:space-between;">
                        <strong>${esc(m.senderName)} <small style="color:#be123c;">(${esc(m.senderRoleLabel)})</small></strong>
                        <small class="ew-meta-note">${esc(String(m.createdAt || '').replace('T', ' ').slice(0, 16))}</small>
                    </div>
                    <div style="margin-top:4px;">${esc(m.messageText)}</div>
                </div>`).join('') : '<p class="ew-meta-note">No messages in this Deal Room yet. Start the discussion below.</p>';
            container.scrollTop = container.scrollHeight;
        }
    }

    function renderDeals() {
        const el = $('#inv-deals-grid');
        if (!state.deals.length) {
            el.innerHTML = '<article class="ew-panel"><p class="ew-meta-note">No active deals yet. Accept a pitch from your Requests Inbox or send a funding request in the Project Marketplace.</p></article>';
            return;
        }
        const canMsg = isProOrAbove();
        const qaEnabled = canMsg || Boolean(state.deals.length);
        const quickJumpBar = state.deals.length > 1 ? `
            <div class="ew-panel" style="padding:10px 14px;margin-bottom:10px;display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                <strong style="font-size:12.5px;color:#475569;">Jump to Deal (${state.deals.length}):</strong>
                ${state.deals.map((d) => `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-goto-view="deals" data-focus-deal="${d.dealId}">${esc(d.projectTitle)} (${esc(d.complianceStatus || d.dealStage)})</button>`).join('')}
            </div>` : '';
        el.innerHTML = quickJumpBar + state.deals.map((d) => {
            const curIdx = resolvePipelineIndex(d.dealStage);
            const txs = Array.isArray(d.transactions) ? d.transactions : [];
            const qas = Array.isArray(d.qaMessages) ? d.qaMessages : [];
            const compSt = String(d.complianceStatus || 'DEAL_ROOM_UNLOCKED').toUpperCase();
            return `
                <article class="ew-panel" id="deal-card-${d.dealId}">
                    ${renderSection42Stepper(d.stepperStep, compSt)}
                    <div style="display:flex;justify-content:space-between;flex-wrap:wrap;gap:10px;align-items:center;">
                        <div>
                            <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                                <span class="ew-verified-pill">${esc(d.dealCode)}</span>
                                ${d.priorityLevel && d.priorityLevel !== 'NORMAL' ? `<span class="ew-badge-promoted">${esc(d.priorityLevel)} PRIORITY</span>` : ''}
                                <span class="ew-badge-${d.ndaSigned ? 'verified' : 'unverified'}">${d.ndaSigned ? '✓ NDA Signed' : 'NDA Pending'}</span>
                                ${d.termSheetStatus === 'SIGNED' ? '<span class="ew-badge-verified">✍ Term Sheet Signed</span>' : (d.termSheetStatus === 'SENT' ? '<span class="ew-badge-promoted">✍ Term Sheet Awaiting E-Sign</span>' : '')}
                            </div>
                            <h3 style="margin-top:6px;">${esc(d.projectTitle)} — ${esc(d.companyName)}</h3>
                            <p class="ew-meta-note">Syndicate: ${Number(d.fundingProgressPct || 0)}% Funded (${Number(d.coInvestorsCount || 0)} co-investor${Number(d.coInvestorsCount || 0) === 1 ? '' : 's'}) • Studio Raised: ${inr(d.amountRaised)} / ${inr(d.fundingGoal)} • Your Commitment: <strong>${inr(d.committedAmount)}</strong>${Number(d.actualReturnedAmount || 0) > 0 ? ` • <strong style="color:#065f46;">ROI Returned: ${inr(d.actualReturnedAmount)} (${esc(d.realizedRoiPercent || 0)}%)</strong>` : ''}</p>
                        </div>
                        <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
                            <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-view-pitch="${d.projectId}">Watermarked Pitch Deck</button>
                            <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-open-escrow-modal="${d.dealId}">Make Investment Payment (Bank Escrow)</button>
                            <input type="number" min="0" id="commit-amt-${d.dealId}" class="ew-input" style="max-width:130px;" value="${Number(d.committedAmount || 0)}" placeholder="Commit INR">
                            <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-commit-deal="${d.dealId}">Razorpay Commit</button>
                        </div>
                    </div>
                    ${compSt === 'PAYMENT_CONFIRMED' ? `
                        <div style="background:#fffbeb;border:1px solid #fde68a;border-radius:10px;padding:10px 12px;margin:8px 0;font-size:13px;color:#92400e;">
                            ⏳ <strong>60-Day Statutory Share Allotment Window: ${Math.max(0, Number(d.allotmentDaysRemaining || 0))} Days Remaining</strong> (Statutory Deadline: ${esc(d.allotmentDeadlineDate || 'Pending')}). Funds remain protected in compliance escrow until PAS-3 &amp; Share Certificate are uploaded.
                        </div>` : ''}
                    ${compSt === 'SHARES_ALLOTTED' ? `
                        <div style="background:#ecfdf5;border:1px solid #a7f3d0;border-radius:10px;padding:10px 12px;margin:8px 0;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
                            <div style="font-size:13px;color:#065f46;">
                                ✓ <strong>SHARES ALLOTTED (PAS-3 Verified)</strong>
                                ${d.pas3FilingUrl ? ` • <a href="${esc(d.pas3FilingUrl)}" target="_blank" rel="noopener noreferrer" style="color:#065f46;font-weight:700;">PAS-3 Filing ↗</a>` : ''}
                                ${d.shareCertificateUrl ? ` • <a href="${esc(d.shareCertificateUrl)}" target="_blank" rel="noopener noreferrer" style="color:#065f46;font-weight:700;">Share Certificate ↗</a>` : ''}
                            </div>
                            <a href="/api/investor/deals/${d.dealId}/allotment-certificate/download" target="_blank" class="ew-btn ew-btn-primary ew-btn-sm">⬇ Download Official Share Allotment Certificate</a>
                        </div>` : ''}
                    ${txs.length ? `
                        <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:10px 12px;margin:8px 0;font-size:12.5px;">
                            <strong>Escrow Bank Transfers (${txs.length}):</strong>
                            ${txs.map((tx) => `<div style="margin-top:4px;">UTR <strong>${esc(tx.transactionReferenceUtr)}</strong> • ${inr(tx.amountPaid)} from A/C ****${esc(tx.remitterBankAccountLast4)} (${esc(tx.remitterIfsc)}) • <span class="ew-verified-pill">${esc(tx.status)}</span> ${tx.refundUtrNumber ? `• Refund UTR: <strong>${esc(tx.refundUtrNumber)}</strong>` : ''} ${tx.bankReceiptUrl ? `<a href="${esc(tx.bankReceiptUrl)}" target="_blank" rel="noopener noreferrer">Receipt ↗</a>` : ''}</div>`).join('')}
                        </div>` : ''}
                    <div class="ew-stage-track">
                        ${PIPELINE_STAGES.map((st, idx) => `
                            <button type="button" class="ew-stage-step ${idx === curIdx ? 'active' : (idx < curIdx ? 'done' : '')}"
                                data-stage-deal="${d.dealId}" data-stage-val="${st.key}">${esc(st.label)}</button>`).join('')}
                    </div>
                    <p class="ew-meta-note"><strong>Agreed Terms:</strong> ${esc(d.agreedTerms || 'Under discussion')} ${d.proposedMeetingDate ? ` · <strong>Pitch Call:</strong> ${esc(d.proposedMeetingDate)} ${esc(d.proposedMeetingTime || '')} ${d.proposedMeetingLink ? `<a href="${esc(d.proposedMeetingLink)}" target="_blank" rel="noopener noreferrer">Join Call ↗</a>` : ''}` : ''}</p>
                    ${d.termSheetStatus === 'SIGNED' ? `
                        <div style="background:#ecfdf5;border:1px solid #a7f3d0;border-radius:10px;padding:10px 12px;margin:8px 0;font-size:13px;color:#065f46;">
                            ✓ <strong>${esc(d.termSheetTitle || 'Digital Term Sheet')}</strong> — E-signed by <strong>${esc(d.termSheetSignedBy)}</strong> (${esc(String(d.termSheetSignedAt || '').slice(0, 10))})
                            ${d.recoupmentPriority ? ` • Recoupment: ${esc(d.recoupmentPriority)}` : ''}
                        </div>` : (d.termSheetStatus === 'SENT' ? `
                        <div style="background:#fffbeb;border:1px solid #fde68a;border-radius:10px;padding:10px 12px;margin:8px 0;font-size:13px;">
                            <div><strong>✍ Digital Term Sheet from ${esc(d.companyName)}:</strong> ${esc(d.termSheetTitle || 'Investment Term Sheet')} ${d.equityOrSharePercent ? `(${esc(d.equityOrSharePercent)}% Share)` : ''}</div>
                            ${d.recoupmentPriority ? `<div class="ew-meta-note">Recoupment Priority: ${esc(d.recoupmentPriority)}</div>` : ''}
                            ${d.termSheetNotes ? `<div class="ew-meta-note">${esc(d.termSheetNotes)}</div>` : ''}
                            <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;margin-top:8px;">
                                <label style="display:flex;align-items:center;gap:6px;font-size:12.5px;font-weight:600;">
                                    <input type="checkbox" id="ts-accept-${d.dealId}"> I accept these terms
                                </label>
                                <input type="text" id="ts-sign-${d.dealId}" class="ew-input" style="max-width:210px;" value="${esc(state.profile?.investorName || '')}" placeholder="Full Name Signature">
                                <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-sign-termsheet-deal="${d.dealId}">✍ E-Sign Term Sheet</button>
                            </div>
                        </div>` : '')}
                    <div style="background:#faf8f5;border:1px solid #e7e2d9;border-radius:10px;padding:10px 12px;margin:8px 0;">
                        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px;flex-wrap:wrap;gap:6px;">
                            <strong style="font-size:13px;">Private Due-Diligence Q&amp;A &amp; Pitch Call Scheduler (${qas.length})</strong>
                            ${!['WITHDRAWN', 'REFUNDED', 'SHARES_ALLOTTED'].includes(compSt) ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-withdraw-deal="${d.dealId}">Withdraw Deal</button>` : ''}
                        </div>
                        <div style="max-height:140px;overflow-y:auto;display:grid;gap:6px;margin-bottom:8px;">
                            ${qas.length ? qas.map((qm) => `<div style="background:#fff;padding:6px 8px;border-radius:8px;border:1px solid #e2e8f0;font-size:12.5px;"><strong>${esc(qm.senderName)} <small style="color:#be123c;">(${esc(qm.senderRole)})</small>:</strong> ${esc(qm.messageText)} ${qm.meetingDate ? `<div style="color:#065f46;font-weight:600;">📅 Call Slot: ${esc(qm.meetingDate)} ${esc(qm.meetingTime || '')} ${qm.meetingLink ? `• <a href="${esc(qm.meetingLink)}" target="_blank" rel="noopener noreferrer">${esc(qm.meetingLink)}</a>` : ''}</div>` : ''} ${qm.attachmentUrl ? `<div><a href="${esc(qm.attachmentUrl)}" target="_blank" rel="noopener noreferrer">📎 Attachment ↗</a></div>` : ''}</div>`).join('') : '<span class="ew-meta-note">No Q&amp;A messages or call slots yet.</span>'}
                        </div>
                        ${qaEnabled ? `
                        <form class="deal-qa-form" data-deal-id="${d.dealId}" style="display:grid;grid-template-columns:1fr 130px 100px 1fr auto;gap:6px;align-items:center;">
                            <input type="text" class="ew-input" id="qa-msg-${d.dealId}" placeholder="Ask due-diligence question...">
                            <input type="date" class="ew-input" id="qa-date-${d.dealId}" title="Propose Call Date">
                            <input type="text" class="ew-input" id="qa-time-${d.dealId}" placeholder="11:30 AM">
                            <input type="url" class="ew-input" id="qa-link-${d.dealId}" placeholder="Meeting link (optional)">
                            <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">Send / Propose Call</button>
                        </form>` : ''}
                    </div>
                    <div class="ew-deal-thread" id="deal-thread-${d.dealId}"><p class="ew-meta-note">Loading Deal Room thread...</p></div>
                    ${canMsg ? `
                        <form class="deal-msg-form" data-deal-id="${d.dealId}" style="display:flex;gap:8px;">
                            <input type="text" class="ew-input" id="deal-msg-inp-${d.dealId}" required placeholder="Write a message or due-diligence note to ${esc(d.companyName)}...">
                            <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">Send Note</button>
                        </form>` : `
                        <div style="display:flex;justify-content:space-between;align-items:center;padding:10px 12px;background:#fef2f2;border-radius:10px;">
                            <span style="font-size:12.5px;color:#991b1b;">🔒 Direct Deal Room messaging is unlocked on PRO &amp; ENTERPRISE plans.</span>
                            <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-open-upgrade-modal="PRO">Upgrade to Unlock</button>
                        </div>`}
                </article>`;
        }).join('');

        if (!isProOrAbove()) {
            el.querySelectorAll('#inv-deals-grid > article.ew-panel').forEach((card) => {
                if (card.dataset.ewPassGated) return;
                card.dataset.ewPassGated = '1';
                card.classList.add('ew-pass-blur-card');
                const innerWrap = document.createElement('div');
                innerWrap.className = 'ew-pass-blur-inner';
                while (card.firstChild) innerWrap.appendChild(card.firstChild);
                card.appendChild(innerWrap);
                const ov = document.createElement('div');
                ov.className = 'ew-pass-lock-overlay';
                ov.dataset.openUpgradeModal = 'PRO';
                ov.innerHTML = `<span style="font-size:1.45rem;">🔒</span><strong style="margin-top:6px;">Deal Room Locked · Take Pass</strong><button type="button" class="ew-btn ew-btn-primary ew-btn-sm" style="margin-top:8px;" data-open-upgrade-modal="PRO">Take Pass →</button>`;
                card.appendChild(ov);
            });
            return;
        }
        state.deals.forEach((d) => loadDealThread(d.dealId).catch(() => {}));
    }

    function renderTranchesView() {
        const el = $('#inv-tranches-container');
        if (!el) return;
        if (!isEnterprise()) {
            el.innerHTML = `
                <div class="ew-soft-lock-panel">
                    <h3>🔒 Milestone &amp; Tranche Funding Tracker</h3>
                    <p class="ew-meta-note" style="max-width:520px;margin:8px auto 16px;">Track production capital releases across <strong>Pre-Production</strong>, <strong>Filming</strong>, and <strong>Post-Production</strong> stages with full payout audit trails on ENTERPRISE.</p>
                    <button type="button" class="ew-btn ew-btn-primary" data-open-upgrade-modal="ENTERPRISE">Upgrade to ENTERPRISE to Unlock (₹14,999/mo)</button>
                </div>`;
            return;
        }
        if (!state.deals.length) {
            el.innerHTML = '<article class="ew-panel"><p class="ew-meta-note">No active deals found yet. Fund or initiate a deal to manage milestone tranches.</p></article>';
            return;
        }
        el.innerHTML = state.deals.map((d) => {
            const tranches = Array.isArray(d.tranches) ? d.tranches : [];
            return `
                <article class="ew-panel" style="margin-bottom:16px;">
                    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:10px;">
                        <div>
                            <span class="ew-verified-pill">${esc(d.dealCode)}</span>
                            <h3 style="margin-top:4px;">${esc(d.projectTitle)} — ${esc(d.companyName)}</h3>
                        </div>
                        <strong>Committed: ${inr(d.committedAmount)}</strong>
                    </div>
                    <div style="overflow-x:auto;">
                        <table style="width:100%;border-collapse:collapse;font-size:13px;">
                            <thead><tr style="text-align:left;border-bottom:1px solid #e2e8f0;"><th style="padding:8px;">Stage</th><th style="padding:8px;">Milestone &amp; Studio Proof</th><th style="padding:8px;">Tranche Amount</th><th style="padding:8px;">Status</th><th style="padding:8px;">Release / Tx</th><th style="padding:8px;">Action</th></tr></thead>
                            <tbody>
                                ${tranches.map((t) => `
                                    <tr style="border-bottom:1px solid #f1f5f9;">
                                        <td style="padding:8px;"><strong>${esc(t.stage)}</strong></td>
                                        <td style="padding:8px;">
                                            <div>${esc(t.title)}</div>
                                            ${t.proofTitle || t.proofUrl ? `<div style="font-size:12px;color:#065f46;margin-top:2px;">📎 ${esc(t.proofTitle || 'Studio Proof')} ${t.proofUrl ? `<a href="${esc(t.proofUrl)}" target="_blank" rel="noopener noreferrer" style="color:#be123c;font-weight:700;">View Proof ↗</a>` : ''}</div>` : ''}
                                        </td>
                                        <td style="padding:8px;">${inr(t.amount)}</td>
                                        <td style="padding:8px;"><span class="ew-verified-pill">${esc(t.status)}</span></td>
                                        <td style="padding:8px;">
                                            <div>${esc(t.releaseDate || '—')}</div>
                                            ${t.razorpayPaymentId ? `<small class="ew-meta-note">${esc(t.razorpayPaymentId)}</small>` : ''}
                                        </td>
                                        <td style="padding:8px;display:flex;gap:6px;align-items:center;flex-wrap:wrap;">
                                            ${t.status === 'PROOF_SUBMITTED' ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-tranche-quick-deal="${d.dealId}" data-tranche-quick-id="${esc(t.trancheId)}" data-tranche-quick-st="RELEASE_APPROVED">✓ Approve Proof</button><button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-tranche-quick-deal="${d.dealId}" data-tranche-quick-id="${esc(t.trancheId)}" data-tranche-quick-st="IN_PROGRESS">↩ Revision</button>` : ''}
                                            ${t.status !== 'RELEASED' && Number(t.amount || 0) > 0 ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-rzp-tranche-deal="${d.dealId}" data-rzp-tranche-id="${esc(t.trancheId)}" data-rzp-tranche-amt="${Number(t.amount || 0)}">⚡ Pay via Razorpay</button>` : ''}
                                            <select class="ew-select" style="max-width:150px;" data-tranche-deal="${d.dealId}" data-tranche-id="${esc(t.trancheId)}">
                                                ${['PENDING', 'IN_PROGRESS', 'PROOF_SUBMITTED', 'RELEASE_APPROVED', 'RELEASED'].map((st) => `<option value="${st}" ${t.status === st ? 'selected' : ''}>${st}</option>`).join('')}
                                            </select>
                                        </td>
                                    </tr>`).join('')}
                            </tbody>
                        </table>
                    </div>
                </article>`;
        }).join('');
    }

    function renderAnalyticsView() {
        const el = $('#inv-analytics-container');
        if (!el) return;
        const a = state.analytics || {};
        if (!isEnterprise() || !a.unlocked) {
            el.innerHTML = `
                <div class="ew-soft-lock-panel">
                    <h3>🔒 ROI &amp; Portfolio Analytics Charts</h3>
                    <p class="ew-meta-note" style="max-width:520px;margin:8px auto 16px;">Unlock interactive stage velocity, genre capital allocation, and weighted projected ROI analytics on the ENTERPRISE tier.</p>
                    <button type="button" class="ew-btn ew-btn-primary" data-open-upgrade-modal="ENTERPRISE">Upgrade to ENTERPRISE to Unlock (₹14,999/mo)</button>
                </div>`;
            return;
        }
        const stageDist = a.stageDistribution || {};
        const maxStage = Math.max(1, ...Object.values(stageDist).map((v) => Number(v || 0)));
        const genreAlloc = a.genreAllocation || {};
        const maxGenre = Math.max(1, ...Object.values(genreAlloc).map((v) => Number(v || 0)));

        el.innerHTML = `
            <div class="ew-stats-grid" style="margin-bottom:18px;">
                <article class="ew-stat-card"><span class="ew-stat-label">Projected Portfolio ROI</span><strong class="ew-stat-value">${esc(a.projectedRoiPercent || 0)}%</strong></article>
                <article class="ew-stat-card"><span class="ew-stat-label">Projected Total Return</span><strong class="ew-stat-value">${inr(a.projectedReturnAmount || 0)}</strong></article>
                <article class="ew-stat-card"><span class="ew-stat-label">Realized ROI Payouts</span><strong class="ew-stat-value" style="color:#065f46;">${inr(a.totalRealizedPayouts || 0)} (${esc(a.realizedRoiPercent || 0)}%)</strong></article>
                <article class="ew-stat-card"><span class="ew-stat-label">Tranches Released / Pending</span><strong class="ew-stat-value" style="font-size:1.05rem;">${inr(a.tranchesReleasedAmount || 0)} / ${inr(a.tranchesPendingAmount || 0)}</strong></article>
            </div>
            <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(280px,1fr));gap:16px;margin-bottom:16px;">
                <article class="ew-panel">
                    <h3 style="margin-bottom:12px;">Deal Pipeline Stage Distribution</h3>
                    ${Object.entries(stageDist).map(([label, val]) => {
                        const pct = Math.round((Number(val || 0) / maxStage) * 100);
                        return `<div class="ew-chart-bar-row"><span>${esc(label)}</span><div class="ew-chart-bar-track"><div class="ew-chart-bar-fill" style="width:${pct}%;"></div></div><strong>${val} deals</strong></div>`;
                    }).join('')}
                </article>
                <article class="ew-panel">
                    <h3 style="margin-bottom:12px;">Capital Committed by Genre</h3>
                    ${Object.keys(genreAlloc).length ? Object.entries(genreAlloc).map(([genre, val]) => {
                        const pct = Math.round((Number(val || 0) / maxGenre) * 100);
                        return `<div class="ew-chart-bar-row"><span>${esc(genre)}</span><div class="ew-chart-bar-track"><div class="ew-chart-bar-fill" style="width:${pct}%;"></div></div><strong>${inr(val)}</strong></div>`;
                    }).join('') : '<p class="ew-meta-note">Commit capital to deals to visualize genre exposure.</p>'}
                </article>
            </div>
            <article class="ew-panel">
                <h3 style="margin-bottom:10px;">ROI &amp; Recoupment Payout Ledger (${(state.payouts || []).length})</h3>
                ${(state.payouts || []).length ? `
                    <div style="overflow-x:auto;">
                        <table style="width:100%;border-collapse:collapse;font-size:13px;">
                            <thead><tr style="text-align:left;border-bottom:1px solid #e2e8f0;"><th style="padding:8px;">Code</th><th style="padding:8px;">Project</th><th style="padding:8px;">Studio</th><th style="padding:8px;">Source</th><th style="padding:8px;">Gross Collection</th><th style="padding:8px;">Investor Payout</th><th style="padding:8px;">Date</th></tr></thead>
                            <tbody>
                                ${state.payouts.map((po) => `
                                    <tr style="border-bottom:1px solid #f1f5f9;">
                                        <td style="padding:8px;"><strong>${esc(po.payoutCode)}</strong></td>
                                        <td style="padding:8px;">${esc(po.projectTitle)}</td>
                                        <td style="padding:8px;">${esc(po.companyName)}</td>
                                        <td style="padding:8px;"><span class="ew-verified-pill">${esc(String(po.revenueSource || '').replace(/_/g, ' '))}</span></td>
                                        <td style="padding:8px;">${inr(po.grossCollectionInr)}</td>
                                        <td style="padding:8px;"><strong style="color:#065f46;">${inr(po.investorPayoutInr)}</strong></td>
                                        <td style="padding:8px;">${esc(po.payoutDate || '—')}</td>
                                    </tr>`).join('')}
                            </tbody>
                        </table>
                    </div>` : '<p class="ew-meta-note">Realized box-office, OTT, and rights recoupment payouts distributed by Production Houses will appear here.</p>'}
            </article>
        `;
    }

    function renderTeamView() {
        const el = $('#inv-team-container');
        if (!el) return;
        if (!isEnterprise()) {
            el.innerHTML = `
                <div class="ew-soft-lock-panel">
                    <h3>🔒 Multi-Member Team Access</h3>
                    <p class="ew-meta-note" style="max-width:520px;margin:8px auto 16px;">Invite up to 10 Investment Analysts, Partners, and Legal Reviewers to collaborate across your Enterprise Deal Rooms.</p>
                    <button type="button" class="ew-btn ew-btn-primary" data-open-upgrade-modal="ENTERPRISE">Upgrade to ENTERPRISE to Unlock (₹14,999/mo)</button>
                </div>`;
            return;
        }
        el.innerHTML = `
            <article class="ew-panel" style="margin-bottom:16px;">
                <h3 style="margin-bottom:10px;">Add Team Member (${state.teamMembers.length}/10 Seats Used)</h3>
                <form id="inv-add-team-form" class="ew-form-grid">
                    <div class="ew-field"><label>Member Name *</label><input id="tm-name" class="ew-input" required placeholder="e.g. Ananya Sharma"></div>
                    <div class="ew-field"><label>Work Email *</label><input id="tm-email" type="email" class="ew-input" required placeholder="ananya@fund.in"></div>
                    <div class="ew-field"><label>Role</label><select id="tm-role" class="ew-select"><option value="Investment Analyst">Investment Analyst</option><option value="Managing Partner">Managing Partner</option><option value="Legal Diligence">Legal Diligence</option></select></div>
                    <div class="ew-field" style="justify-content:flex-end;"><button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">Add Seat</button></div>
                </form>
            </article>
            <article class="ew-panel">
                <h3>Active Team Seats</h3>
                ${state.teamMembers.length ? `
                    <table style="width:100%;border-collapse:collapse;font-size:13px;margin-top:8px;">
                        <thead><tr style="text-align:left;border-bottom:1px solid #e2e8f0;"><th style="padding:8px;">Name</th><th style="padding:8px;">Email</th><th style="padding:8px;">Role</th><th style="padding:8px;">Added</th><th style="padding:8px;">Action</th></tr></thead>
                        <tbody>${state.teamMembers.map((m) => `
                            <tr style="border-bottom:1px solid #f1f5f9;">
                                <td style="padding:8px;"><strong>${esc(m.name)}</strong></td>
                                <td style="padding:8px;">${esc(m.email)}</td>
                                <td style="padding:8px;">${esc(m.role)}</td>
                                <td style="padding:8px;">${esc(m.addedAt || '—')}</td>
                                <td style="padding:8px;"><button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-remove-member="${esc(m.memberId)}">Remove</button></td>
                            </tr>`).join('')}</tbody>
                    </table>` : '<p class="ew-meta-note" style="margin-top:8px;">No team members added yet.</p>'}
            </article>
        `;
    }

    function renderTransactionsView() {
        const el = $('#inv-transactions-container');
        if (!el) return;
        const txs = state.transactions || [];
        if ($('#badge-transactions')) $('#badge-transactions').textContent = txs.length;
        if (!txs.length) {
            el.innerHTML = '<article class="ew-panel"><p class="ew-meta-note">No escrow bank transfers submitted yet. Use "Make Investment Payment (Bank Escrow)" inside Deal Pipeline to log a UTR transfer and upload your receipt.</p></article>';
            return;
        }
        el.innerHTML = `
            <article class="ew-panel">
                <div style="overflow-x:auto;">
                    <table class="ew-table" style="width:100%;border-collapse:collapse;font-size:13px;">
                        <thead>
                            <tr style="text-align:left;border-bottom:1px solid #e2e8f0;">
                                <th style="padding:8px;">Project &amp; Studio</th>
                                <th style="padding:8px;">UTR / Razorpay ID</th>
                                <th style="padding:8px;">Channel / Bank</th>
                                <th style="padding:8px;">Amount (INR)</th>
                                <th style="padding:8px;">Status</th>
                                <th style="padding:8px;">Receipt URL / File</th>
                                <th style="padding:8px;">Date</th>
                            </tr>
                        </thead>
                        <tbody>
                            ${txs.map((t) => `
                                <tr style="border-bottom:1px solid #f1f5f9;">
                                    <td style="padding:8px;"><strong>${esc(t.projectTitle)}</strong><br><small class="ew-meta-note">${esc(t.companyName)}</small></td>
                                    <td style="padding:8px;"><strong>${esc(t.transactionReferenceUtr)}</strong>${t.refundUtrNumber ? `<br><small style="color:#991b1b;">Refund UTR: ${esc(t.refundUtrNumber)}</small>` : ''}</td>
                                    <td style="padding:8px;">${t.paymentChannel === 'RAZORPAY' ? `<span class="ew-verified-pill">Razorpay Online</span><br><small>${esc(t.moduleType || '')}</small>` : `A/C ****${esc(t.remitterBankAccountLast4)}<br><small>${esc(t.remitterIfsc)}</small>`}</td>
                                    <td style="padding:8px;"><strong>${inr(t.amountPaid)}</strong></td>
                                    <td style="padding:8px;"><span class="ew-verified-pill">${esc(t.status)}</span></td>
                                    <td style="padding:8px;">
                                        <div style="display:flex;gap:6px;flex-wrap:wrap;">
                                            <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-inv-dl-invoice="${esc(t.transactionReferenceUtr || t.id)}">⬇ Invoice</button>
                                            ${t.bankReceiptUrl ? `
                                                <a href="${esc(t.bankReceiptUrl)}" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-outline ew-btn-sm">View ↗</a>
                                                <a href="${esc(t.paymentChannel === 'RAZORPAY' ? (t.bankReceiptUrl + '?download=true') : t.bankReceiptUrl)}" download class="ew-btn ew-btn-primary ew-btn-sm">⬇ Receipt</a>` : ''}
                                        </div>
                                    </td>
                                    <td style="padding:8px;">${esc(String(t.createdAt || '').replace('T', ' ').slice(0, 16) || '—')}</td>
                                </tr>`).join('')}
                        </tbody>
                    </table>
                </div>
            </article>`;
        el.querySelectorAll('[data-inv-dl-invoice]').forEach((btn, idx) => {
            btn.addEventListener('click', () => {
                const t = txs[idx];
                if (!t || !window.EWInvoicePdf) return;
                window.EWInvoicePdf.download({
                    invoiceNumber: t.transactionReferenceUtr || `INV-ESC-${t.id || idx + 1}`,
                    title: `${t.projectTitle || 'Film Investment'} — ${t.companyName || 'Studio'}`,
                    billingCycle: t.paymentChannel || 'ESCROW',
                    amountPaid: Number(t.amountPaid || 0),
                    totalPaid: Number(t.amountPaid || 0),
                    status: t.status || 'PAID',
                    paymentReference: t.transactionReferenceUtr || '',
                    createdAt: t.createdAt || new Date().toISOString().slice(0, 10),
                    customerName: state.profile?.fullName || 'Investor',
                    customerEmail: state.profile?.email || '',
                    customerRole: 'INVESTOR'
                });
            });
        });
    }

    async function refreshDashboard() {
        const [data, txs, wishlist] = await Promise.all([
            api('/api/investor/dashboard'),
            api('/api/investor/transactions').catch(() => []),
            api('/api/platform/wishlist').catch(() => [])
        ]);
        const wlMap = {};
        (Array.isArray(wishlist) ? wishlist : []).forEach((w) => {
            if (String(w.itemType || '').toUpperCase() === 'INVESTOR_PROJECT' && w.targetId != null) {
                wlMap[String(w.targetId)] = w.id;
            }
        });
        state.wishlistByProjectId = wlMap;
        state.kpis = data.kpis || {};
        state.profile = data.profile;
        state.subscription = data.subscription || state.subscription;
        state.analytics = data.analytics || { unlocked: false };
        state.teamMembers = data.teamMembers || [];
        state.requests = data.requests || [];
        state.marketplace = data.marketplace || [];
        state.deals = data.deals || [];
        state.payouts = data.payouts || [];
        state.transactions = Array.isArray(txs) ? txs : [];
        state.notifications = data.notifications || [];
        renderProfileAndHero();
        renderKpis();
        renderNotifications();
        renderRequests();
        renderMarketplace();
        renderDeals();
        renderTranchesView();
        renderAnalyticsView();
        renderTeamView();
        renderTransactionsView();
    }

    // ==================== EVENT HANDLERS ====================

    $('#hero-upgrade-btn')?.addEventListener('click', () => openSubscriptionUpgradeModal('PRO'));
    $('#side-upgrade-btn')?.addEventListener('click', () => openSubscriptionUpgradeModal('PRO'));
    $('#hero-promote-btn')?.addEventListener('click', openPromotionModal);
    $('#side-promote-btn')?.addEventListener('click', openPromotionModal);

    document.addEventListener('click', async (e) => {
        const upgTrigger = e.target.closest('[data-open-upgrade-modal]');
        if (upgTrigger) {
            openSubscriptionUpgradeModal(upgTrigger.dataset.openUpgradeModal || 'PRO');
            return;
        }
        if (e.target.closest('[data-open-promote-modal]')) {
            openPromotionModal();
            return;
        }
        const rzpUpgBtn = e.target.closest('[data-rzp-upgrade]');
        if (rzpUpgBtn) {
            await startPlanUpgradeCheckout(rzpUpgBtn.dataset.rzpUpgrade, rzpUpgBtn);
            return;
        }
        const rzpPromoBtn = e.target.closest('[data-rzp-promote]');
        if (rzpPromoBtn) {
            await startPromotionCheckout(rzpPromoBtn.dataset.rzpPromote, rzpPromoBtn);
            return;
        }
        const pitchBtn = e.target.closest('[data-view-pitch]');
        if (pitchBtn) {
            await openPitchDeckViewer(Number(pitchBtn.dataset.viewPitch));
            return;
        }

        const reqBtn = e.target.closest('[data-req-act]');
        if (reqBtn) {
            if (!isProOrAbove()) {
                openSubscriptionUpgradeModal('PRO', 'Take a PRO or ENTERPRISE subscription pass inside your dashboard to respond to investment requests.');
                return;
            }
            const action = reqBtn.dataset.reqAct;
            const id = reqBtn.dataset.id;
            const note = action === 'ACCEPT'
                ? (prompt('Optional welcome note for the Deal Room:', 'Interested in reviewing financial breakdown & deck.') ?? '')
                : prompt(`Add a note for ${action === 'REQUEST_INFO' ? 'requesting more details' : 'declining'}:`, '');
            if (note === null && action !== 'ACCEPT') return;
            try {
                await api(`/api/investor/requests/${id}/respond`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ action, note: note || '' })
                });
                showToast(action === 'ACCEPT' ? 'Pitch accepted & Deal Room opened!' : 'Response sent to Production House.');
                await refreshDashboard();
                if (action === 'ACCEPT') switchView('deals');
            } catch (err) { showToast(err.message); }
            return;
        }

        const expBtn = e.target.closest('[data-express-proj]');
        if (expBtn) {
            if (isQuotaBlocked()) {
                openSubscriptionUpgradeModal('PRO', 'Take a PRO or ENTERPRISE subscription pass inside your dashboard to send funding requests and view full projects.');
                return;
            }
            const pid = Number(expBtn.dataset.expressProj);
            const proj = state.marketplace.find((x) => Number(x.projectId) === pid);
            if (!proj) return;
            openModal(`Send Funding Request — ${proj.projectTitle}`, `
                <form id="mp-commit-form" class="ew-form-grid">
                    <div class="ew-field full">
                        <p class="ew-meta-note">Studio: <strong>${esc(proj.companyName)}</strong> • Goal: ${inr(proj.fundingGoal)} • Priority: <strong>${esc(state.subscription?.priorityLevel || 'NORMAL')}</strong></p>
                    </div>
                    <div class="ew-field">
                        <label>Action</label>
                        <select id="mc-mode" class="ew-select">
                            <option value="interest">Send Funding Request &amp; Open Pipeline</option>
                            <option value="commit">Commit Funds via Razorpay Immediately</option>
                        </select>
                    </div>
                    <div class="ew-field">
                        <label>Proposed / Commit Amount (INR)</label>
                        <input id="mc-amount" type="number" min="0" class="ew-input" placeholder="e.g. 500000">
                    </div>
                    <div class="ew-field full">
                        <label>Proposed / Agreed Terms</label>
                        <input id="mc-terms" class="ew-input" value="${esc(proj.equityOrRevShareTerms || '')}">
                    </div>
                    <div class="ew-field full">
                        <label>Message to Studio</label>
                        <textarea id="mc-notes" class="ew-textarea" rows="3" placeholder="Share investment questions or tranche details..."></textarea>
                    </div>
                    <div class="ew-field full" style="flex-direction:row;justify-content:flex-end;">
                        <button type="submit" class="ew-btn ew-btn-primary">Confirm Submission</button>
                    </div>
                </form>`);
            document.getElementById('mp-commit-form')?.addEventListener('submit', async (ev) => {
                ev.preventDefault();
                const commit = document.getElementById('mc-mode').value === 'commit';
                const amt = Number(document.getElementById('mc-amount').value || 0);
                const terms = document.getElementById('mc-terms').value;
                const notes = document.getElementById('mc-notes').value;
                const submitBtn = ev.target.querySelector('button[type="submit"]');
                try {
                    if (commit) {
                        if (amt <= 0) throw new Error('Enter a positive INR amount to commit funds via Razorpay.');
                        if (!window.EWRazorpay) throw new Error('Razorpay Checkout utility is not loaded.');
                        await window.EWRazorpay.checkout({
                            amount: amt,
                            currency: 'INR',
                            receipt: `inv_proj_${pid}`,
                            description: `Capital Commitment: ${proj.projectTitle}`,
                            buttonEl: submitBtn,
                            metadata: { moduleType: 'INVESTOR_COMMITMENT', projectId: pid, agreedTerms: terms, notes }
                        });
                        showToast('Razorpay escrow verified & funds committed live!');
                    } else {
                        await api(`/api/investor/marketplace/${pid}/express-interest`, {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({
                                commitFunds: false,
                                dealStage: 'REQUEST_SENT',
                                committedAmount: amt > 0 ? amt : 0,
                                agreedTerms: terms,
                                notes
                            })
                        });
                        showToast('Funding request sent & Deal Pipeline created!');
                    }
                    closeModal();
                    await refreshDashboard();
                    switchView('deals');
                } catch (err) {
                    if (err && err.cancelled) return;
                    showToast(err.message);
                }
            });
            return;
        }

        const stageBtn = e.target.closest('[data-stage-deal]');
        if (stageBtn) {
            if (!isProOrAbove()) {
                openSubscriptionUpgradeModal('PRO', 'Take a subscription pass to manage deals or send requests.');
                return;
            }
            const dealId = stageBtn.dataset.stageDeal;
            const stage = stageBtn.dataset.stageVal;
            const amtEl = document.getElementById(`commit-amt-${dealId}`);
            try {
                await api(`/api/investor/deals/${dealId}/stage`, {
                    method: 'PATCH',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        dealStage: stage,
                        committedAmount: amtEl ? Number(amtEl.value || 0) : undefined
                    })
                });
                showToast(`Deal moved to ${stage.replace('_', ' ')}`);
                await refreshDashboard();
            } catch (err) { showToast(err.message); }
            return;
        }

        const commitBtn = e.target.closest('[data-commit-deal]');
        if (commitBtn) {
            const dealId = Number(commitBtn.dataset.commitDeal);
            const amt = Number(document.getElementById(`commit-amt-${dealId}`)?.value || 0);
            if (amt <= 0) {
                showToast('Enter a positive INR amount to commit funds via Razorpay.');
                return;
            }
            try {
                if (!window.EWRazorpay) throw new Error('Razorpay Checkout utility is not loaded.');
                const deal = state.deals.find((d) => Number(d.dealId) === dealId);
                await window.EWRazorpay.checkout({
                    amount: amt,
                    currency: 'INR',
                    receipt: `inv_deal_${dealId}`,
                    description: `Deal Room Funding: ${(deal && deal.projectTitle) || 'Production Deal'}`,
                    buttonEl: commitBtn,
                    metadata: { moduleType: 'INVESTOR_COMMITMENT', dealId }
                });
                showToast(`Committed ${inr(amt)} via verified Razorpay transaction!`);
                await refreshDashboard();
            } catch (err) {
                if (err && err.cancelled) return;
                showToast(err.message);
            }
            return;
        }

        const signTsBtn = e.target.closest('[data-sign-termsheet-deal]');
        if (signTsBtn) {
            const dealId = Number(signTsBtn.dataset.signTermsheetDeal);
            const chk = document.getElementById(`ts-accept-${dealId}`);
            const sig = document.getElementById(`ts-sign-${dealId}`)?.value.trim();
            if (!chk || !chk.checked) {
                showToast('Please accept the Digital Term Sheet checkbox before e-signing.');
                return;
            }
            if (!sig) {
                showToast('Enter your full signature name to e-sign the Term Sheet.');
                return;
            }
            try {
                await api(`/api/investor/deals/${dealId}/sign-term-sheet`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ accepted: true, signatureName: sig })
                });
                showToast('Digital Term Sheet e-signed successfully!');
                await refreshDashboard();
            } catch (err) { showToast(err.message); }
            return;
        }

        const rzpTrancheBtn = e.target.closest('[data-rzp-tranche-deal]');
        if (rzpTrancheBtn) {
            const dealId = Number(rzpTrancheBtn.dataset.rzpTrancheDeal);
            const trancheId = rzpTrancheBtn.dataset.rzpTrancheId;
            const amt = Number(rzpTrancheBtn.dataset.rzpTrancheAmt || 0);
            if (!window.EWRazorpay) {
                showToast('Razorpay Checkout utility is not loaded.');
                return;
            }
            try {
                await window.EWRazorpay.checkout({
                    amount: amt,
                    currency: 'INR',
                    receipt: `tr_${dealId}_${trancheId}`,
                    description: `Milestone Tranche Release (${trancheId})`,
                    buttonEl: rzpTrancheBtn,
                    metadata: { moduleType: 'MOVIE_TRANCHE_RELEASE', dealId, trancheId }
                });
                showToast(`Milestone tranche ${trancheId} released via Razorpay!`);
                await refreshDashboard();
            } catch (err) {
                if (err && err.cancelled) return;
                showToast(err.message);
            }
            return;
        }

        const remMemberBtn = e.target.closest('[data-remove-member]');
        if (remMemberBtn) {
            try {
                await api(`/api/investor/team/${encodeURIComponent(remMemberBtn.dataset.removeMember)}`, { method: 'DELETE' });
                showToast('Team member removed.');
                await refreshDashboard();
            } catch (err) { showToast(err.message); }
            return;
        }

        const escrowModalBtn = e.target.closest('[data-open-escrow-modal]');
        if (escrowModalBtn) {
            const dealId = Number(escrowModalBtn.dataset.openEscrowModal);
            const deal = state.deals.find((x) => Number(x.dealId) === dealId);
            const regLast4 = String(state.profile?.registeredBankAccountLast4 || '').trim() || 'UNREGISTERED';
            const regIfsc = String(state.profile?.registeredBankIfsc || '').trim();
            const isBankRegistered = /^\d{4}$/.test(regLast4);
            openModal(`Make Investment Payment — ${deal?.projectTitle || 'Deal #' + dealId}`, `
                <form id="inv-escrow-pay-form" data-deal-id="${dealId}" style="display:grid;gap:12px;">
                    <div style="background:#fef2f2;border:2px solid #f87171;color:#991b1b;padding:12px;border-radius:10px;font-size:13px;font-weight:700;display:grid;gap:8px;">
                        <div>⚠ Section 42 Compliance Warning: Transfers must originate ONLY from your verified bank account ending in [${esc(regLast4)}]. Third-party or cash transfers are strictly prohibited and will be rejected.</div>
                        ${!isBankRegistered ? `
                            <div style="background:#fff;border:1px solid #fecaca;padding:8px 10px;border-radius:8px;font-weight:600;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
                                <span>Your KYC bank account is not registered yet. Save your 4-digit account &amp; IFSC in My Investor Profile first.</span>
                                <button type="button" id="esc-goto-profile-btn" class="ew-btn ew-btn-primary ew-btn-sm">Register Bank in Profile →</button>
                            </div>` : ''}
                    </div>
                    <div class="ew-form-grid">
                        <div class="ew-field">
                            <label>Remitter Bank Account Last 4 Digits *</label>
                            <input id="esc-last4" class="ew-input" required maxlength="4" value="${esc(isBankRegistered ? regLast4 : '')}" placeholder="e.g., 4321">
                        </div>
                        <div class="ew-field">
                            <label>Remitter Bank IFSC *</label>
                            <input id="esc-ifsc" class="ew-input" required value="${esc(regIfsc)}" placeholder="e.g., HDFC0000123">
                        </div>
                        <div class="ew-field">
                            <label>Transaction Reference / UTR Number *</label>
                            <input id="esc-utr" class="ew-input" required placeholder="e.g., UTR9988776655">
                        </div>
                        <div class="ew-field">
                            <label>Amount Paid (INR) *</label>
                            <input id="esc-amt" type="number" min="1" class="ew-input" required value="${Number(deal?.committedAmount || 500000)}">
                        </div>
                    </div>
                    <div class="ew-field">
                        <label>Upload Bank Transfer Receipt (PDF / Image / HTML)</label>
                        <input id="esc-receipt-file" type="file" class="ew-input" accept=".pdf,.png,.jpg,.jpeg,.webp,.html">
                    </div>
                    <div class="ew-field">
                        <label>Or Receipt URL (Optional)</label>
                        <input id="esc-receipt-url" type="url" class="ew-input" placeholder="https://...">
                    </div>
                    <div id="esc-form-error" hidden style="background:#fef2f2;border:1px solid #f87171;color:#991b1b;padding:10px 12px;border-radius:8px;font-size:13px;font-weight:700;"></div>
                    <div style="display:flex;justify-content:flex-end;gap:8px;">
                        <button type="submit" id="esc-submit-btn" class="ew-btn ew-btn-primary ew-btn-sm">Submit Bank-Matched Escrow Payment →</button>
                    </div>
                </form>
            `);
            document.getElementById('esc-goto-profile-btn')?.addEventListener('click', () => {
                closeModal();
                switchView('profile');
                setTimeout(() => document.getElementById('ip-bank-last4')?.focus(), 80);
            });
            return;
        }

        const withdrawBtn = e.target.closest('[data-withdraw-deal]');
        if (withdrawBtn) {
            const dealId = Number(withdrawBtn.dataset.withdrawDeal);
            const reason = prompt('Reason for withdrawing from this deal:', 'Due diligence conditions not met');
            if (reason === null) return;
            try {
                await api(`/api/investor/deals/${dealId}/withdraw`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ reason })
                });
                showToast('Deal marked as WITHDRAWN.');
                await refreshDashboard();
            } catch (err) { showToast(err.message); }
            return;
        }

        const notifItem = e.target.closest('[data-notif-read]');
        if (notifItem) {
            const nid = Number(notifItem.dataset.notifRead);
            const notif = state.notifications.find((n) => Number(n.id) === nid);
            await api(`/api/investor/notifications/${nid}/read`, { method: 'POST' });
            await refreshDashboard();
            const nType = String(notif?.type || '').toUpperCase();
            if (nType.includes('KYC')) {
                switchView('profile');
            } else if (nType.includes('REQUEST')) {
                switchView('requests');
            } else if (nType.includes('TERM_SHEET') || nType.includes('PAYMENT') || nType.includes('DEAL') || nType.includes('ALLOTTED') || nType.includes('TRANCHE') || nType.includes('ROI')) {
                switchView('deals', notif?.referenceId ? { focusDealId: notif.referenceId } : {});
            }
        }
    });

    document.addEventListener('change', async (e) => {
        const trancheSel = e.target.closest('[data-tranche-deal]');
        if (trancheSel) {
            const dealId = trancheSel.dataset.trancheDeal;
            const trancheId = trancheSel.dataset.trancheId;
            try {
                await api(`/api/investor/deals/${dealId}/tranches`, {
                    method: 'PATCH',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ trancheId, status: trancheSel.value })
                });
                showToast(`Tranche ${trancheId} updated to ${trancheSel.value}`);
                await refreshDashboard();
            } catch (err) { showToast(err.message); }
        }
    });

    document.addEventListener('submit', async (e) => {
        const msgForm = e.target.closest('.deal-msg-form');
        if (msgForm) {
            e.preventDefault();
            const dealId = msgForm.dataset.dealId;
            const inp = document.getElementById(`deal-msg-inp-${dealId}`);
            const text = inp?.value.trim();
            if (!text) return;
            try {
                await api(`/api/investor/deals/${dealId}/messages`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ messageText: text })
                });
                inp.value = '';
                await loadDealThread(dealId);
            } catch (err) { showToast(err.message); }
            return;
        }

        if (e.target.id === 'inv-escrow-pay-form') {
            e.preventDefault();
            const dealId = Number(e.target.dataset.dealId);
            const errBox = document.getElementById('esc-form-error');
            const submitBtn = document.getElementById('esc-submit-btn');
            const origLabel = submitBtn ? submitBtn.textContent : '';
            if (errBox) { errBox.hidden = true; errBox.textContent = ''; }
            if (submitBtn) { submitBtn.disabled = true; submitBtn.textContent = 'Submitting...'; }
            try {
                let receiptUrl = document.getElementById('esc-receipt-url')?.value.trim() || '';
                const f = document.getElementById('esc-receipt-file')?.files?.[0];
                if (f) {
                    const up = await uploadInvestorFile(f, 'bank-receipt');
                    receiptUrl = up.url || receiptUrl;
                }
                await api(`/api/investor/deals/${dealId}/escrow-payment`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        remitterBankAccountLast4: document.getElementById('esc-last4').value.trim(),
                        remitterIfsc: document.getElementById('esc-ifsc').value.trim(),
                        transactionReferenceUtr: document.getElementById('esc-utr').value.trim(),
                        amountPaid: Number(document.getElementById('esc-amt').value || 0),
                        bankReceiptUrl: receiptUrl
                    })
                });
                closeModal();
                showToast('Escrow transfer submitted! Production House notified to confirm receipt.');
                await refreshDashboard();
            } catch (err) {
                const msg = err?.message || 'Unable to submit escrow payment.';
                if (errBox) {
                    errBox.textContent = msg;
                    errBox.hidden = false;
                }
                showToast(msg);
            } finally {
                if (submitBtn) { submitBtn.disabled = false; submitBtn.textContent = origLabel; }
            }
            return;
        }

        const qaForm = e.target.closest('.deal-qa-form');
        if (qaForm) {
            e.preventDefault();
            const dealId = qaForm.dataset.dealId;
            try {
                await api(`/api/investor/deals/${dealId}/qa`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        messageText: document.getElementById(`qa-msg-${dealId}`)?.value.trim() || '',
                        meetingDate: document.getElementById(`qa-date-${dealId}`)?.value || '',
                        meetingTime: document.getElementById(`qa-time-${dealId}`)?.value.trim() || '',
                        meetingLink: document.getElementById(`qa-link-${dealId}`)?.value.trim() || ''
                    })
                });
                showToast('Q&A message / Pitch Call slot saved.');
                await refreshDashboard();
            } catch (err) { showToast(err.message); }
            return;
        }

        if (e.target.id === 'inv-add-team-form') {
            e.preventDefault();
            try {
                await api('/api/investor/team', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        name: document.getElementById('tm-name').value.trim(),
                        email: document.getElementById('tm-email').value.trim(),
                        role: document.getElementById('tm-role').value
                    })
                });
                showToast('Team member added to Enterprise workspace.');
                await refreshDashboard();
            } catch (err) { showToast(err.message); }
        }
    });

    $('#ip-genre-chips')?.addEventListener('change', () => {
        const checked = Array.from(document.querySelectorAll('#ip-genre-chips input:checked')).map((c) => c.value);
        $('#ip-genres-text').value = checked.join(', ');
    });

    $('#investor-profile-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const panVal = ($('#ip-pan-cin')?.value || '').trim().toUpperCase();
        const last4Val = ($('#ip-bank-last4')?.value || '').trim().replace(/\D/g, '');
        const ifscVal = ($('#ip-bank-ifsc')?.value || '').trim().toUpperCase();
        if (panVal && !/^[A-Z]{5}\d{4}[A-Z]$/.test(panVal) && panVal.length < 10) {
            showToast('Enter a valid 10-character PAN (e.g. ABCDE1234F) or 21-character CIN.');
            return;
        }
        if (last4Val && last4Val.length !== 4) {
            showToast('Registered Bank Account Last 4 Digits must be exactly 4 numeric digits.');
            return;
        }
        if (ifscVal && !/^[A-Z]{4}0[A-Z0-9]{6}$/.test(ifscVal)) {
            showToast('Enter a valid 11-character IFSC code (e.g. HDFC0000123).');
            return;
        }
        try {
            await api('/api/investor/profile', {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    investorName: $('#ip-name').value.trim(),
                    firmName: $('#ip-firm').value.trim(),
                    minTicketSize: $('#ip-min-ticket').value || 0,
                    maxTicketSize: $('#ip-max-ticket').value || 0,
                    investmentModel: $('#ip-model').value,
                    city: $('#ip-city').value.trim(),
                    preferredGenres: $('#ip-genres-text').value.trim(),
                    websiteUrl: $('#ip-website').value.trim(),
                    bio: $('#ip-bio').value.trim(),
                    panOrCin: panVal,
                    investorType: $('#ip-investor-type')?.value || 'INDIVIDUAL',
                    registeredBankName: $('#ip-bank-name')?.value.trim() || '',
                    registeredBankAccountLast4: last4Val,
                    registeredBankIfsc: ifscVal
                })
            });
            showToast('Investor profile & Section 42 KYC bank details updated.');
            await refreshDashboard();
        } catch (err) { showToast(err.message); }
    });

    $('#mp-saved-only')?.addEventListener('change', () => renderMarketplace());
    $('#mp-compare-btn')?.addEventListener('click', () => {
        const picked = (state.marketplace || []).filter((p) => state.compareProjectIds.includes(Number(p.projectId)));
        if (picked.length < 2) {
            showToast('Select 2 to 3 projects using the "Compare" checkboxes on cards first.');
            return;
        }
        const rows = [
            ['Studio', (p) => esc(p.companyName)],
            ['Stage', (p) => esc(p.productionStage || '—')],
            ['Funding Goal', (p) => inr(p.fundingGoal)],
            ['Raised So Far', (p) => `${inr(p.amountRaised)} (${Number(p.fundingProgressPct || 0)}%)`],
            ['Est. Total Budget', (p) => inr(p.totalEstimatedBudget)],
            ['Co-Investors', (p) => `${Number(p.coInvestorsCount || 0)}`],
            ['Expected ROI / Terms', (p) => esc(p.expectedReturns || p.equityOrRevShareTerms || '—')],
            ['Confirmed Cast / Shortlist', (p) => `${Number(p.readiness?.confirmedCastCount || 0)} Cast · ${Number(p.readiness?.shortlistedCount || 0)} Shortlisted`],
            ['Smart Match', (p) => esc((p.smartMatchReasons || []).join(', ') || 'General')]
        ];
        openModal(`Side-by-Side Deal Comparison (${picked.length})`, `
            <div style="overflow-x:auto;">
                <table style="width:100%;border-collapse:collapse;font-size:13px;">
                    <thead>
                        <tr style="border-bottom:2px solid #e2e8f0;background:#faf8f5;">
                            <th style="padding:8px;text-align:left;">Metric</th>
                            ${picked.map((p) => `<th style="padding:8px;text-align:left;">${esc(p.projectTitle)}</th>`).join('')}
                        </tr>
                    </thead>
                    <tbody>
                        ${rows.map(([label, fn]) => `
                            <tr style="border-bottom:1px solid #f1f5f9;">
                                <td style="padding:8px;font-weight:700;color:#475569;">${esc(label)}</td>
                                ${picked.map((p) => `<td style="padding:8px;">${fn(p)}</td>`).join('')}
                            </tr>`).join('')}
                    </tbody>
                </table>
            </div>
        `);
    });

    document.addEventListener('click', async (e) => {
        const saveBtn = e.target.closest('[data-toggle-save-proj]');
        if (saveBtn) {
            const pid = Number(saveBtn.dataset.toggleSaveProj);
            const proj = (state.marketplace || []).find((x) => Number(x.projectId) === pid);
            const existingWid = state.wishlistByProjectId[String(pid)];
            try {
                if (existingWid) {
                    await api(`/api/platform/wishlist/${existingWid}`, { method: 'DELETE' });
                    delete state.wishlistByProjectId[String(pid)];
                    showToast('Removed from Saved Deals watchlist.');
                } else {
                    const saved = await api('/api/platform/wishlist', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({
                            itemType: 'INVESTOR_PROJECT',
                            targetId: pid,
                            title: proj?.projectTitle || ('Project #' + pid),
                            subtitle: proj ? `${proj.companyName} • Goal ${inr(proj.fundingGoal)}` : ''
                        })
                    });
                    if (saved?.id) state.wishlistByProjectId[String(pid)] = saved.id;
                    showToast('Saved to your Watchlist!');
                }
                renderMarketplace();
            } catch (err) { showToast(err.message); }
            return;
        }
        const quickTrBtn = e.target.closest('[data-tranche-quick-deal]');
        if (quickTrBtn) {
            const dealId = quickTrBtn.dataset.trancheQuickDeal;
            const trancheId = quickTrBtn.dataset.trancheQuickId;
            const status = quickTrBtn.dataset.trancheQuickSt;
            try {
                await api(`/api/investor/deals/${dealId}/tranches`, {
                    method: 'PATCH',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ trancheId, status })
                });
                showToast(`Tranche ${trancheId} updated to ${status}`);
                await refreshDashboard();
            } catch (err) { showToast(err.message); }
        }
    });

    document.addEventListener('change', (e) => {
        const cmpCb = e.target.closest('[data-compare-proj]');
        if (!cmpCb) return;
        const pid = Number(cmpCb.dataset.compareProj);
        if (cmpCb.checked) {
            if (state.compareProjectIds.length >= 3) {
                cmpCb.checked = false;
                showToast('You can compare up to 3 projects at a time.');
                return;
            }
            if (!state.compareProjectIds.includes(pid)) state.compareProjectIds.push(pid);
        } else {
            state.compareProjectIds = state.compareProjectIds.filter((id) => id !== pid);
        }
        const cmpBtn = $('#mp-compare-btn');
        if (cmpBtn) cmpBtn.textContent = `Compare Deals (${state.compareProjectIds.length})`;
    });

    $('#mp-filter-btn')?.addEventListener('click', async () => {
        const p = new URLSearchParams();
        if ($('#mp-search').value.trim()) p.set('q', $('#mp-search').value.trim());
        if ($('#mp-genre').value.trim()) p.set('genre', $('#mp-genre').value.trim());
        if ($('#mp-stage').value) p.set('productionStage', $('#mp-stage').value);
        if ($('#mp-min-ticket').value) p.set('minTicket', $('#mp-min-ticket').value);
        if ($('#mp-max-ticket').value) p.set('maxTicket', $('#mp-max-ticket').value);
        if ($('#mp-min-roi')?.value) p.set('minRoi', $('#mp-min-roi').value);
        try {
            const filtered = await api(`/api/investor/marketplace?${p.toString()}`);
            renderMarketplace(filtered);
        } catch (err) { showToast(err.message); }
    });

    $('#mark-notifs-read')?.addEventListener('click', async () => {
        await api('/api/investor/notifications/read-all', { method: 'POST' });
        await refreshDashboard();
    });
    $('#inv-refresh-btn')?.addEventListener('click', refreshDashboard);
    document.addEventListener('click', (e) => {
        const csvBtn = e.target.closest('#inv-download-tx-csv-btn');
        if (!csvBtn) return;
        const txs = state.transactions || [];
        if (!txs.length) {
            showToast('No transactions available to download yet.');
            return;
        }
        const headers = ['Channel', 'Module', 'Project', 'Studio', 'UTR / Payment ID', 'Remitter Last4', 'IFSC', 'Amount INR', 'Status', 'Receipt URL', 'Refund UTR', 'Created At'];
        const csvEsc = (v) => `"${String(v ?? '').replace(/"/g, '""')}"`;
        const rows = txs.map((t) => [
            t.paymentChannel || 'BANK_ESCROW', t.moduleType || '', t.projectTitle, t.companyName,
            t.transactionReferenceUtr, t.remitterBankAccountLast4, t.remitterIfsc,
            t.amountPaid, t.status, t.bankReceiptUrl, t.refundUtrNumber, t.createdAt
        ].map(csvEsc).join(','));
        const csv = '\uFEFF' + [headers.join(','), ...rows].join('\r\n');
        const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.style.display = 'none';
        a.href = url;
        a.setAttribute('download', `investor_transaction_history_${new Date().toISOString().slice(0, 10)}.csv`);
        document.body.appendChild(a);
        a.click();
        setTimeout(() => {
            URL.revokeObjectURL(url);
            a.remove();
        }, 1000);
        showToast('Transaction history CSV downloaded!');
    });

    (async () => {
        if (window.EWAuth?.getReadySession) {
            const sess = await window.EWAuth.getReadySession();
            if (!sess) return;
        }
        try { await refreshDashboard(); } catch (err) { showToast(err.message); }
        setInterval(() => {
            if (document.visibilityState === 'visible') {
                const activeEl = document.activeElement;
                const isTyping = activeEl && (activeEl.tagName === 'INPUT' || activeEl.tagName === 'TEXTAREA' || activeEl.tagName === 'SELECT');
                if (!isTyping && $('#inv-modal-backdrop')?.hidden !== false) {
                    refreshDashboard().catch(() => {});
                }
            }
        }, 20000);
    })();
})();
