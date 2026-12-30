(() => {
    'use strict';

    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;').replace(/'/g, '&#39;');

    const fmtDate = (d) => {
        if (!d) return '';
        const dt = new Date(String(d).slice(0, 10) + 'T00:00:00');
        if (Number.isNaN(dt.getTime())) return String(d);
        return dt.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
    };

    const isServiceDeal = (o) => {
        const l = String(o?.ctaLabel || '').toLowerCase();
        const cat = String(o?.category || '').toLowerCase();
        return l.includes('apply') || l.includes('contact') || l.includes('book') || cat.includes('production') || cat.includes('events');
    };

    function injectStyles() {
        if (document.getElementById('dfy-styles')) return;
        const s = document.createElement('style');
        s.id = 'dfy-styles';
        s.textContent = `
            .dfy-section{margin:18px 0;padding:18px;background:#fff;border:1px solid #e7e2da;border-radius:16px;box-shadow:0 6px 20px rgba(15,23,42,.04)}
            .dfy-head{display:flex;justify-content:space-between;align-items:flex-end;flex-wrap:wrap;gap:10px;margin-bottom:14px}
            .dfy-filters{display:flex;gap:8px;flex-wrap:wrap;margin-bottom:14px}
            .dfy-filters input,.dfy-filters select{padding:7px 10px;border:1px solid #d6d3cd;border-radius:8px;font-size:12.5px;background:#fff}
            .dfy-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(310px,1fr));gap:18px;align-items:stretch}
            .dfy-card{border:1px solid #e5e0d8;border-radius:14px;background:#fff;overflow:hidden;display:flex;flex-direction:column;justify-content:space-between;cursor:pointer;transition:transform .15s ease,box-shadow .15s ease}
            .dfy-card:hover{transform:translateY(-2px);box-shadow:0 10px 24px rgba(15,23,42,.09)}
            .dfy-banner{height:118px;background:linear-gradient(135deg,#881337 0%,#be123c 100%);position:relative;overflow:hidden;padding:10px;display:flex;align-items:flex-end;justify-content:space-between}
            .dfy-banner img{position:absolute;inset:0;width:100%;height:100%;object-fit:cover}
            .dfy-banner::after{content:'';position:absolute;inset:0;background:linear-gradient(180deg,transparent 15%,rgba(15,23,42,.72) 100%)}
            .dfy-badge{position:relative;z-index:1;background:#fbbf24;color:#0f172a;font-size:11px;font-weight:800;padding:4px 10px;border-radius:999px;letter-spacing:.03em}
            .dfy-body{padding:13px;display:flex;flex-direction:column;gap:7px}
            .dfy-brand{display:flex;align-items:center;gap:8px;font-size:12px;font-weight:700;color:#475569}
            .dfy-brand img{width:24px;height:24px;border-radius:50%;object-fit:cover;border:1px solid #e2e8f0}
            .dfy-code{display:inline-flex;align-items:center;gap:6px;padding:3px 9px;border:1px dashed #be123c;background:#fff1f2;color:#9f1239;border-radius:7px;font-size:11.5px;font-weight:800}
            .dfy-foot{padding:10px 13px;border-top:1px solid #f1ede7;display:flex;justify-content:space-between;align-items:center;gap:8px}
            .dfy-btn{padding:7px 14px;border-radius:999px;border:0;background:#be123c;color:#fff;font-size:12px;font-weight:800;cursor:pointer}
            .dfy-btn.secondary{background:#f1f5f9;color:#0f172a;border:1px solid #cbd5e1}
            .dfy-btn:disabled{opacity:.65;cursor:not-allowed}
            .dfy-skel{height:220px;border-radius:14px;background:linear-gradient(90deg,#f1f5f9 25%,#e2e8f0 50%,#f1f5f9 75%);background-size:200% 100%;animation:dfySh 1.2s infinite}
            @keyframes dfySh{0%{background-position:200% 0}100%{background-position:-200% 0}}
            .dfy-pills{display:flex;gap:8px;flex-wrap:wrap;margin-bottom:12px}
            .dfy-pill{padding:6px 14px;border-radius:999px;border:1px solid #d6d3cd;background:#fff;color:#334155;font-size:12px;font-weight:700;cursor:pointer}
            .dfy-pill.is-active{background:#be123c;border-color:#be123c;color:#fff}
            .dfy-modal-bg{position:fixed;inset:0;z-index:99995;background:rgba(15,23,42,.6);display:flex;align-items:center;justify-content:center;padding:16px}
            .dfy-modal{width:min(100%,600px);max-height:92vh;overflow-y:auto;background:#fff;border-radius:16px;padding:22px;box-shadow:0 24px 60px rgba(15,23,42,.3)}
            @media(max-width:640px){.dfy-grid{grid-template-columns:1fr}.dfy-filters input,.dfy-filters select{flex:1 1 100%}}
        `;
        document.head.appendChild(s);
    }

    const TYPE_LABELS = {
        DISCOUNT_PCT: 'Discount %',
        FLAT_OFF: 'Flat Off',
        CASHBACK: 'Cashback',
        FREE_TRIAL: 'Free Trial',
        BUNDLE: 'Bundle',
        REFERRAL: 'Referral',
        FREE_CONSULTATION: 'Free Consultation'
    };
    const viewedOfferIds = new Set();

    function trackViewOnce(id) {
        if (!id || viewedOfferIds.has(String(id))) return;
        viewedOfferIds.add(String(id));
        fetch(`/api/v1/offers/${id}/view`, { method: 'POST', credentials: 'same-origin' }).catch(() => {});
    }

    function trackClick(id) {
        if (!id) return;
        fetch(`/api/v1/offers/${id}/click`, { method: 'POST', credentials: 'same-origin' }).catch(() => {});
    }

    function showToast(msg) {
        let el = document.getElementById('dfy-toast');
        if (!el) {
            el = document.createElement('div');
            el.id = 'dfy-toast';
            el.style.cssText = 'position:fixed;bottom:22px;right:22px;z-index:99999;padding:10px 16px;border-radius:10px;background:#047857;color:#fff;font-size:13px;font-weight:700;box-shadow:0 10px 24px rgba(15,23,42,.26);';
            document.body.appendChild(el);
        }
        el.textContent = msg;
        el.style.display = 'block';
        clearTimeout(el._t);
        el._t = setTimeout(() => { el.style.display = 'none'; }, 2400);
    }

    function updateNavBadge(count) {
        const badge = document.getElementById('offers-deals-nav-badge');
        if (!badge) return;
        const n = Number(count || 0);
        badge.textContent = String(n);
        badge.hidden = n <= 0;
    }

    function isExpiringSoon(o) {
        if (!o?.endDate) return false;
        const end = new Date(String(o.endDate).slice(0, 10) + 'T23:59:59');
        const now = new Date();
        const diffDays = (end - now) / (1000 * 60 * 60 * 24);
        return diffDays >= 0 && diffDays <= 7;
    }

    function formatValidityRange(o) {
        const s = fmtDate(o.startDate);
        const e = fmtDate(o.endDate);
        if (s && e) return `${s} – ${e}`;
        if (e) return `Valid till ${e}`;
        if (s) return `From ${s}`;
        return 'Ongoing offer';
    }

    function ensureDetailModal() {
        let bg = document.getElementById('dfy-detail-modal');
        if (bg) return bg;
        bg = document.createElement('div');
        bg.id = 'dfy-detail-modal';
        bg.className = 'dfy-modal-bg';
        bg.hidden = true;
        bg.innerHTML = `<div class="dfy-modal" id="dfy-detail-content"></div>`;
        bg.addEventListener('click', (e) => { if (e.target === bg) bg.hidden = true; });
        document.body.appendChild(bg);
        return bg;
    }

    function openDetailModal(offer, opts) {
        const bg = ensureDetailModal();
        const box = document.getElementById('dfy-detail-content');
        const readOnly = Boolean(opts.readOnly);
        const ctaText = offer.alreadyClaimed
            ? (isServiceDeal(offer) ? '✓ Applied' : '✓ Claimed')
            : (offer.ctaLabel || (isServiceDeal(offer) ? 'Apply / Contact Brand' : 'Claim / Get Offer'));
        const validText = offer.endDate ? `Valid till ${fmtDate(offer.endDate)}` : 'Ongoing offer';
        const steps = offer.redemptionMethod === 'COUPON_CODE' && offer.couponCode
            ? `Copy coupon code <strong>${esc(offer.couponCode)}</strong> and apply it during checkout.`
            : offer.redemptionMethod === 'IN_STORE'
                ? 'Show this offer at the brand\'s participating store location.'
                : offer.redemptionMethod === 'AUTO_APPLIED'
                    ? 'This deal is auto-applied at checkout after claiming.'
                    : 'Click the offer button or visit the brand link to redeem.';

        box.innerHTML = `
            <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;margin-bottom:12px">
                <div>
                    <span class="dfy-badge">${esc(offer.discountBadge || offer.offerType)}</span>
                    <h2 style="margin:8px 0 2px;font-size:20px">${esc(offer.title)}</h2>
                    <div style="font-size:12.5px;color:#64748b">${esc(offer.brandName)} &bull; ${esc(offer.city || 'Pan-India')} &bull; ${esc(validText)}</div>
                </div>
                <button type="button" class="dfy-btn secondary" id="dfy-detail-close">✕</button>
            </div>
            ${offer.bannerImageUrl ? `<img src="${esc(offer.bannerImageUrl)}" alt="${esc(offer.title)}" style="width:100%;max-height:220px;object-fit:cover;border-radius:12px;margin-bottom:12px">` : ''}
            ${offer.shortDescription ? `<p style="font-size:14px;color:#334155;line-height:1.55;margin:0 0 12px">${esc(offer.shortDescription)}</p>` : ''}
            ${offer.whatUserGets ? `<div style="padding:10px 12px;background:#f0fdf4;border:1px solid #bbf7d0;border-radius:10px;font-size:13px;margin-bottom:10px"><strong>What you get:</strong> ${esc(offer.whatUserGets)}</div>` : ''}
            ${offer.couponCode ? `<div style="padding:10px 12px;background:#fff1f2;border:1px dashed #be123c;border-radius:10px;display:flex;justify-content:space-between;align-items:center;gap:8px;margin-bottom:10px">
                <span>Coupon Code: <strong style="font-size:15px">${esc(offer.couponCode)}</strong></span>
                <button type="button" class="dfy-btn secondary" id="dfy-copy-code">Copy Code</button>
            </div>` : ''}
            <div style="padding:10px 12px;background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;font-size:13px;margin-bottom:10px">
                <strong>How to redeem:</strong> ${steps}
            </div>
            ${offer.termsAndConditions ? `<div style="font-size:12px;color:#64748b;margin-bottom:12px"><strong>Terms &amp; Conditions:</strong> ${esc(offer.termsAndConditions)}</div>` : ''}
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;padding-top:10px;border-top:1px solid #e5e7eb">
                <a href="/public-brand.html?slug=${encodeURIComponent(offer.brandSlug || offer.brandId)}" target="_blank" style="color:#be123c;font-weight:700;font-size:13px;text-decoration:none">View Brand Profile →</a>
                <div style="display:flex;gap:8px;flex-wrap:wrap">
                    ${offer.redemptionUrl ? `<a href="${esc(offer.redemptionUrl)}" target="_blank" rel="noopener" class="dfy-btn secondary" style="text-decoration:none">Open Offer Link</a>` : ''}
                    ${readOnly ? '' : `<button type="button" class="dfy-btn" id="dfy-detail-claim-btn" ${offer.alreadyClaimed ? 'disabled' : ''}>${esc(ctaText)}</button>`}
                </div>
            </div>
            <div id="dfy-detail-msg" style="margin-top:8px;font-size:12.5px;font-weight:700"></div>
        `;
        bg.hidden = false;

        // Track click/view
        trackClick(offer.id);

        document.getElementById('dfy-detail-close')?.addEventListener('click', () => { bg.hidden = true; });
        document.getElementById('dfy-copy-code')?.addEventListener('click', () => {
            navigator.clipboard?.writeText(offer.couponCode || '');
            trackClick(offer.id);
            const msg = document.getElementById('dfy-detail-msg');
            if (msg) { msg.style.color = '#047857'; msg.textContent = 'Coupon code copied!'; }
        });
        document.getElementById('dfy-detail-claim-btn')?.addEventListener('click', async (ev) => {
            const btn = ev.currentTarget;
            const msg = document.getElementById('dfy-detail-msg');
            btn.disabled = true;
            btn.textContent = 'Processing…';
            try {
                const res = await fetch(`/api/v1/offers/${offer.id}/claim`, {
                    method: 'POST',
                    credentials: 'same-origin',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({})
                });
                const data = await res.json().catch(() => ({}));
                if (!res.ok) throw new Error(data.message || 'Could not claim offer.');
                offer.alreadyClaimed = true;
                btn.textContent = isServiceDeal(offer) ? '✓ Applied' : '✓ Claimed';
                if (msg) { msg.style.color = '#047857'; msg.textContent = data.message || 'Offer claimed!'; }
                if (typeof opts.onClaimed === 'function') opts.onClaimed();
            } catch (err) {
                btn.disabled = false;
                btn.textContent = ctaText;
                if (msg) { msg.style.color = '#b91c1c'; msg.textContent = err.message; }
            }
        });
    }

    async function mount(container, opts = {}) {
        if (!container) return;
        injectStyles();
        const title = opts.title || 'Deals for You';
        const subtitle = opts.subtitle || 'Curated brand offers, discounts, and booking deals matched to your profile.';
        const audience = opts.audience || 'ALL';
        const readOnly = Boolean(opts.readOnly);

        container.innerHTML = `
            <div class="dfy-section">
                <div class="dfy-head">
                    <div>
                        <h3 style="margin:0;font-size:1.15rem">🎁 ${esc(title)}</h3>
                        <p style="margin:2px 0 0;font-size:0.84rem;color:#64748b">${esc(subtitle)}</p>
                    </div>
                </div>
                <div class="dfy-pills" data-dfy-pills>
                    <button type="button" class="dfy-pill is-active" data-dfy-pill="ALL">All Deals</button>
                    <button type="button" class="dfy-pill" data-dfy-pill="CLAIMED">Claimed</button>
                    <button type="button" class="dfy-pill" data-dfy-pill="EXPIRING">Expiring Soon</button>
                </div>
                <div class="dfy-filters">
                    <input type="search" data-dfy-q placeholder="Search deals or brands…">
                    <select data-dfy-type>
                        <option value="ALL">All Types</option>
                        <option value="DISCOUNT_PCT">Discount %</option>
                        <option value="FLAT_OFF">Flat Off</option>
                        <option value="CASHBACK">Cashback</option>
                        <option value="FREE_TRIAL">Free Trial</option>
                        <option value="BUNDLE">Bundle</option>
                        <option value="FREE_CONSULTATION">Free Consultation</option>
                    </select>
                    <input type="text" data-dfy-city placeholder="City (e.g. Mumbai)" style="max-width:160px">
                </div>
                <div class="dfy-grid" data-dfy-grid>
                    <div class="dfy-skel"></div><div class="dfy-skel"></div><div class="dfy-skel"></div>
                </div>
            </div>
        `;

        const grid = container.querySelector('[data-dfy-grid]');
        const qInput = container.querySelector('[data-dfy-q]');
        const typeSel = container.querySelector('[data-dfy-type]');
        const cityInput = container.querySelector('[data-dfy-city]');
        let activePill = 'ALL';

        container.querySelectorAll('[data-dfy-pill]').forEach(pBtn => {
            pBtn.addEventListener('click', () => {
                activePill = pBtn.dataset.dfyPill || 'ALL';
                container.querySelectorAll('[data-dfy-pill]').forEach(b => b.classList.toggle('is-active', b === pBtn));
                load();
            });
        });

        async function load() {
            grid.innerHTML = '<div class="dfy-skel"></div><div class="dfy-skel"></div>';
            const params = new URLSearchParams();
            if (audience && audience !== 'ALL') params.set('audience', audience);
            if (qInput?.value.trim()) params.set('q', qInput.value.trim());
            if (typeSel?.value && typeSel.value !== 'ALL') params.set('offerType', typeSel.value);
            if (cityInput?.value.trim()) params.set('city', cityInput.value.trim());
            try {
                const endpoint = (!readOnly && audience === 'PROFESSIONALS')
                    ? '/api/v1/offers/active?'
                    : '/api/offers/for-you?';
                const [res, promoRes] = await Promise.all([
                    fetch(endpoint + params.toString(), { credentials: 'same-origin' }),
                    fetch('/api/public/brand-promotional-posts', { credentials: 'same-origin' }).catch(() => null)
                ]);
                if (!res.ok && !(promoRes && promoRes.ok)) throw new Error('Could not load deals');
                const primaryRows = res.ok ? await res.json() : [];
                const promoRows = (promoRes && promoRes.ok) ? await promoRes.json() : [];
                const qVal = (qInput?.value || '').trim().toLowerCase();
                const cityVal = (cityInput?.value || '').trim().toLowerCase();
                const extraFiltered = (Array.isArray(promoRows) ? promoRows : []).filter(o => {
                    if (qVal && !`${o.title || ''} ${o.brandName || ''} ${o.shortDescription || ''} ${o.couponCode || ''}`.toLowerCase().includes(qVal)) return false;
                    if (cityVal && !String(o.city || '').toLowerCase().includes('pan-india') && !String(o.city || '').toLowerCase().includes(cityVal)) return false;
                    return true;
                });
                const seenKeys = new Set();
                const allRows = [...(Array.isArray(primaryRows) ? primaryRows : []), ...extraFiltered].filter(o => {
                    const k = `${o.source || 'OFFER'}-${o.id}`;
                    if (seenKeys.has(k)) return false;
                    seenKeys.add(k);
                    return true;
                });
                if (!readOnly && audience === 'PROFESSIONALS' && Array.isArray(allRows)) {
                    updateNavBadge(allRows.length);
                }
                const rows = (Array.isArray(allRows) ? allRows : []).filter(o => {
                    if (activePill === 'CLAIMED') return Boolean(o.alreadyClaimed);
                    if (activePill === 'EXPIRING') return isExpiringSoon(o);
                    return true;
                });
                if (!rows.length) {
                    grid.innerHTML = `<div style="grid-column:1 / -1;padding:24px;text-align:center;color:#64748b;background:#f8fafc;border-radius:12px">${activePill === 'CLAIMED' ? 'You have not claimed any deals yet.' : (activePill === 'EXPIRING' ? 'No deals expiring in the next 7 days.' : 'No active deals match your filters right now. Check back soon!')}</div>`;
                    return;
                }
                rows.forEach(o => trackViewOnce(o.id));
                grid.style.gridTemplateColumns = '';
                grid.style.gap = '';
                grid.innerHTML = rows.map(o => {
                    if (window.EWOfferPosterCard) {
                        return window.EWOfferPosterCard.render(o, { mode: 'pro', readOnly, layout: 'grid' });
                    }
                    return `<article class="dfy-card" data-dfy-id="${o.id}"><div class="dfy-body"><h4>${esc(o.title)}</h4></div></article>`;
                }).join('');

                grid.querySelectorAll('[data-ewop-copy]').forEach(btn => {
                    btn.addEventListener('click', (ev) => {
                        ev.stopPropagation();
                        navigator.clipboard?.writeText(btn.dataset.code || '');
                        trackClick(btn.dataset.ewopCopy);
                        showToast(`Copied! Code: ${btn.dataset.code || ''}`);
                        const tag = btn.querySelector('.ewop-coupon-copy');
                        if (tag) {
                            tag.textContent = '✓ Copied';
                            setTimeout(() => { tag.textContent = '📋 Copy'; }, 1800);
                        }
                    });
                });

                grid.querySelectorAll('[data-dfy-terms]').forEach(btn => {
                    btn.addEventListener('click', (ev) => {
                        ev.stopPropagation();
                        const offer = rows.find(x => String(x.id) === String(btn.dataset.dfyTerms));
                        if (offer) openDetailModal(offer, { readOnly, onClaimed: load });
                    });
                });

                grid.querySelectorAll('[data-dfy-quick-claim]').forEach(btn => {
                    btn.addEventListener('click', async (ev) => {
                        ev.stopPropagation();
                        const offer = rows.find(x => String(x.id) === String(btn.dataset.dfyQuickClaim));
                        if (!offer) return;
                        if (readOnly || offer.alreadyClaimed) {
                            openDetailModal(offer, { readOnly, onClaimed: load });
                            return;
                        }
                        btn.disabled = true;
                        btn.textContent = 'Claiming…';
                        try {
                            const r = await fetch(`/api/v1/offers/${offer.id}/claim`, {
                                method: 'POST',
                                credentials: 'same-origin',
                                headers: { 'Content-Type': 'application/json' },
                                body: JSON.stringify({})
                            });
                            const data = await r.json().catch(() => ({}));
                            if (!r.ok) throw new Error(data.message || 'Could not claim offer.');
                            offer.alreadyClaimed = true;
                            btn.textContent = 'Claimed ✓';
                            btn.className = 'ewop-act-btn ewop-act-claimed';
                            showToast(data.message || 'Offer claimed!');
                        } catch (err) {
                            btn.disabled = false;
                            btn.textContent = `↗ ${offer.ctaLabel || 'Claim Offer'}`;
                            openDetailModal(offer, { readOnly, onClaimed: load });
                        }
                    });
                });

                grid.querySelectorAll('.ewop-card, .dfy-card').forEach(card => {
                    card.addEventListener('click', () => {
                        const oid = card.dataset.ewopId || card.dataset.dfyId;
                        const offer = rows.find(x => String(x.id) === String(oid));
                        if (offer) openDetailModal(offer, { readOnly, onClaimed: load });
                    });
                });
            } catch (err) {
                grid.innerHTML = `<div style="grid-column:1 / -1;padding:20px;color:#b91c1c">${esc(err.message)}</div>`;
            }
        }

        let t;
        qInput?.addEventListener('input', () => { clearTimeout(t); t = setTimeout(load, 250); });
        cityInput?.addEventListener('input', () => { clearTimeout(t); t = setTimeout(load, 300); });
        typeSel?.addEventListener('change', load);
        await load();
    }

    window.EWDealsForYou = { mount };

    // Auto-mount in Professional, Event, and Vendor dashboards
    function autoInit() {
        const path = location.pathname.toLowerCase();
        const dedicated = document.getElementById('pro-offers-deals-module');
        if (dedicated && !dedicated.dataset.dfyMounted) {
            dedicated.dataset.dfyMounted = '1';
            mount(dedicated, {
                title: 'Offers & Deals',
                subtitle: 'Active brand offers and coupon codes',
                audience: 'PROFESSIONALS',
                readOnly: false
            });
            return;
        }
        if (path.includes('unified') || document.getElementById('panel-brand-promotions')) {
            const target = document.getElementById('panel-brand-promotions') || document.querySelector('[data-promo-section]');
            if (target && !document.getElementById('dfy-pro-mount')) {
                const host = document.createElement('div');
                host.id = 'dfy-pro-mount';
                target.prepend(host);
                mount(host, { title: 'Offers & Deals for Professionals', subtitle: 'Exclusive brand offers, coupons, and booking deals targeted at Professionals.', audience: 'PROFESSIONALS', readOnly: false });
            }
        } else if (path.includes('event')) {
            const main = document.querySelector('main') || document.body;
            if (!document.getElementById('dfy-event-mount')) {
                const host = document.createElement('div');
                host.id = 'dfy-event-mount';
                host.style.margin = '16px';
                main.appendChild(host);
                mount(host, { title: 'Relevant Brand Deals (Read-Only)', subtitle: 'Active offers & sponsorships relevant to Event Companies.', audience: 'EVENTS', readOnly: true });
            }
        } else if (path.includes('vendor')) {
            const main = document.querySelector('main') || document.body;
            if (!document.getElementById('dfy-vendor-mount')) {
                const host = document.createElement('div');
                host.id = 'dfy-vendor-mount';
                host.style.margin = '16px';
                main.appendChild(host);
                mount(host, { title: 'Relevant Brand Deals (Read-Only)', subtitle: 'Active offers & service deals relevant to Service Vendors.', audience: 'VENDORS', readOnly: true });
            }
        }
    }

    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', autoInit);
    else setTimeout(autoInit, 400);
})();
