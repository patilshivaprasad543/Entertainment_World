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

    const fmtInr = (v) => {
        const n = Number(v);
        if (!Number.isFinite(n) || n <= 0) return '';
        return '₹' + n.toLocaleString('en-IN');
    };

    const formatRange = (o) => {
        const s = fmtDate(o?.startDate);
        const e = fmtDate(o?.endDate);
        if (s && e) return `${s} – ${e}`;
        if (e) return `Valid till ${e}`;
        if (s) return `From ${s}`;
        return 'Ongoing Offer';
    };

    const TYPE_LABELS = {
        DISCOUNT_PCT: 'Discount %',
        FLAT_OFF: 'Flat Off',
        CASHBACK: 'Cashback',
        BOGO: 'Buy 1 Get 1',
        FREE_GIFT: 'Free Gift',
        FREE_TRIAL: 'Free Trial',
        BUNDLE: 'Bundle Deal',
        REFERRAL: 'Referral Bonus',
        FREE_CONSULTATION: 'Free Consult'
    };

    const CHANNEL_LABELS = {
        ONLINE: 'Online Only',
        OFFLINE: 'Offline Stores',
        BOTH: 'Online & Offline'
    };

    function injectStyles() {
        let s = document.getElementById('ewop-styles');
        if (!s) {
            s = document.createElement('style');
            s.id = 'ewop-styles';
            document.head.appendChild(s);
        }
        s.textContent = `
            .ewop-card{
                display:grid;
                grid-template-columns:minmax(250px,34%) minmax(0,1fr);
                width:100%;
                border-radius:18px;
                background:#fff;
                border:1px solid #e7e2da;
                box-shadow:0 8px 24px rgba(15,23,42,.06),0 1px 3px rgba(15,23,42,.04);
                overflow:hidden;
                color:#0f172a;
                transition:transform .18s ease,box-shadow .18s ease,border-color .18s ease;
                box-sizing:border-box;
            }
            .ewop-card:hover{
                transform:translateY(-2px);
                box-shadow:0 16px 34px rgba(15,23,42,.10);
                border-color:#d6cdc2;
            }
            .ewop-card.ewop-compact{
                grid-template-columns:1fr;
                grid-template-rows:auto 1fr;
                height:100%;
            }
            .ewop-card.ewop-compact .ewop-media{
                min-height:170px;
                max-height:195px;
                height:auto;
                aspect-ratio:16/9;
            }
            .ewop-card.ewop-compact .ewop-content{
                padding:15px 16px;
                gap:12px;
            }
            .ewop-card.ewop-compact .ewop-hero-discount{
                font-size:20px;
            }
            .ewop-card.ewop-compact .ewop-title{
                font-size:16.5px;
            }
            .ewop-media{
                position:relative;
                min-height:230px;
                aspect-ratio:16/11;
                width:100%;
                height:100%;
                background:linear-gradient(135deg,#881337 0%,#be123c 55%,#f97316 100%);
                display:flex;
                align-items:center;
                justify-content:center;
                overflow:hidden;
            }
            .ewop-media img{
                width:100%;
                height:100%;
                object-fit:contain;
                background:linear-gradient(145deg,#faf7f2 0%,#f3ede4 100%);
                display:block;
            }
            .ewop-media.has-photo img.ewop-photo-bg{
                position:absolute;
                inset:0;
                width:100%;
                height:100%;
                object-fit:cover;
                filter:blur(16px) brightness(.88);
                transform:scale(1.12);
                opacity:.55;
            }
            .ewop-media.has-photo img.ewop-photo-fg{
                position:relative;
                z-index:1;
                width:100%;
                height:100%;
                object-fit:contain;
                padding:8px;
                box-sizing:border-box;
                background:transparent;
            }
            .ewop-media-fallback{
                text-align:center;
                color:#fff;
                padding:20px;
                display:flex;
                flex-direction:column;
                align-items:center;
                gap:6px;
            }
            .ewop-media-fallback .ewop-fb-big{font-size:34px;font-weight:900;letter-spacing:-.02em;line-height:1.05}
            .ewop-media-fallback .ewop-fb-sub{font-size:12px;font-weight:700;letter-spacing:.08em;text-transform:uppercase;opacity:.9}
            .ewop-discount-ribbon{
                position:absolute;
                top:12px;
                left:12px;
                z-index:2;
                padding:6px 13px;
                border-radius:999px;
                background:linear-gradient(90deg,#f59e0b 0%,#f97316 100%);
                color:#fff;
                font-size:12.5px;
                font-weight:900;
                letter-spacing:.04em;
                box-shadow:0 6px 16px rgba(154,52,18,.32);
            }
            .ewop-status-pill{
                position:absolute;
                top:12px;
                right:12px;
                z-index:2;
                padding:4px 10px;
                border-radius:999px;
                font-size:10.5px;
                font-weight:800;
                letter-spacing:.06em;
                text-transform:uppercase;
                box-shadow:0 2px 8px rgba(15,23,42,.12);
            }
            .ewop-status-ACTIVE{background:#dcfce7;color:#166534;border:1px solid #86efac}
            .ewop-status-SCHEDULED{background:#dbeafe;color:#1e40af;border:1px solid #93c5fd}
            .ewop-status-DRAFT{background:#f1f5f9;color:#334155;border:1px solid #cbd5e1}
            .ewop-status-PAUSED{background:#fef3c7;color:#92400e;border:1px solid #fcd34d}
            .ewop-status-EXPIRED{background:#fee2e2;color:#991b1b;border:1px solid #fca5a5}
            .ewop-content{
                padding:18px 20px;
                display:flex;
                flex-direction:column;
                justify-content:space-between;
                gap:14px;
                min-width:0;
            }
            .ewop-top-row{
                display:flex;
                justify-content:space-between;
                align-items:flex-start;
                gap:12px;
                flex-wrap:wrap;
            }
            .ewop-brand-row{
                display:flex;
                align-items:center;
                gap:10px;
                min-width:0;
            }
            .ewop-logo{
                width:38px;
                height:38px;
                border-radius:50%;
                background:#fff1f2;
                border:1.5px solid #fecdd3;
                display:flex;
                align-items:center;
                justify-content:center;
                overflow:hidden;
                font-weight:900;
                font-size:13px;
                color:#be123c;
                flex-shrink:0;
            }
            .ewop-logo img{width:100%;height:100%;object-fit:cover;display:block}
            .ewop-brand-name{font-size:13.5px;font-weight:800;color:#1e293b;line-height:1.2}
            .ewop-brand-sub{font-size:11.5px;color:#64748b;display:flex;align-items:center;gap:6px;flex-wrap:wrap;margin-top:2px}
            .ewop-tag{
                padding:2px 8px;
                border-radius:999px;
                font-size:10.5px;
                font-weight:700;
                background:#faf7f2;
                color:#475569;
                border:1px solid #e7e2da;
                text-transform:uppercase;
                letter-spacing:.03em;
            }
            .ewop-hero-discount{
                font-size:24px;
                font-weight:900;
                color:#be123c;
                letter-spacing:-.02em;
                line-height:1.05;
                white-space:nowrap;
            }
            .ewop-title{
                margin:0 0 4px;
                font-size:18px;
                font-weight:800;
                color:#0f172a;
                line-height:1.3;
            }
            .ewop-desc{
                margin:0;
                font-size:13.5px;
                color:#475569;
                line-height:1.5;
            }
            .ewop-mid-strip{
                display:flex;
                align-items:center;
                justify-content:space-between;
                flex-wrap:wrap;
                gap:10px;
                padding:10px 12px;
                border-radius:12px;
                background:#faf7f2;
                border:1px solid #ece6de;
            }
            .ewop-coupon-pill{
                display:inline-flex;
                align-items:center;
                gap:10px;
                padding:6px 12px;
                border-radius:10px;
                background:#fff;
                color:#be123c;
                font-family:ui-monospace,SFMono-Regular,Menlo,monospace;
                font-size:13.5px;
                font-weight:900;
                letter-spacing:.08em;
                border:1.5px dashed #be123c;
                cursor:pointer;
                transition:background .12s ease,transform .12s ease;
            }
            .ewop-coupon-pill:hover{background:#fff1f2;transform:translateY(-1px)}
            .ewop-coupon-copy{
                display:inline-flex;
                align-items:center;
                gap:3px;
                padding:3px 9px;
                border-radius:7px;
                background:#be123c;
                color:#fff;
                font-family:system-ui,sans-serif;
                font-size:11px;
                font-weight:700;
                letter-spacing:0;
            }
            .ewop-meta-grid{
                display:flex;
                flex-wrap:wrap;
                gap:8px 14px;
                font-size:12.5px;
                color:#475569;
                align-items:center;
            }
            .ewop-meta-item{display:inline-flex;align-items:center;gap:5px}
            .ewop-terms-note{
                font-size:12px;
                color:#64748b;
                padding-top:2px;
                line-height:1.4;
            }
            .ewop-analytics{
                display:grid;
                grid-template-columns:repeat(2,minmax(0,1fr));
                gap:10px;
            }
            .ewop-metric{
                background:#faf8f5;
                border:1px solid #e7e2da;
                border-radius:10px;
                padding:7px 9px;
                display:flex;
                align-items:center;
                gap:8px;
                min-width:0;
            }
            .ewop-metric-ic{
                width:28px;
                height:28px;
                border-radius:8px;
                background:#fff;
                border:1px solid #ece6de;
                display:flex;
                align-items:center;
                justify-content:center;
                font-size:13px;
                flex-shrink:0;
            }
            .ewop-metric-val{font-size:14.5px;font-weight:900;color:#0f172a;line-height:1.1}
            .ewop-metric-lbl{font-size:10.5px;color:#64748b;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
            .ewop-metric.is-clickable{cursor:pointer;transition:background .12s ease,border-color .12s ease}
            .ewop-metric.is-clickable:hover{background:#fff1f2;border-color:#fda4af}
            .ewop-footer{
                display:flex;
                align-items:center;
                justify-content:space-between;
                flex-wrap:wrap;
                gap:8px;
                padding-top:10px;
                border-top:1px solid #f1ede7;
            }
            .ewop-btn-group{display:flex;align-items:center;gap:7px;flex-wrap:wrap}
            .ewop-act-btn{
                border:0;
                border-radius:9px;
                padding:7px 14px;
                font-size:12.5px;
                font-weight:700;
                cursor:pointer;
                text-decoration:none;
                display:inline-flex;
                align-items:center;
                gap:5px;
                transition:transform .12s ease,opacity .12s ease,background .12s ease;
            }
            .ewop-act-btn:hover{transform:translateY(-1px)}
            .ewop-act-btn:disabled{opacity:.65;cursor:not-allowed;transform:none}
            .ewop-act-primary{background:#be123c;color:#fff;box-shadow:0 4px 12px rgba(190,18,60,.22)}
            .ewop-act-primary:hover{background:#9f1239}
            .ewop-act-claimed{background:#dcfce7;color:#166534;border:1px solid #86efac}
            .ewop-act-ghost{background:#f8fafc;color:#0f172a;border:1px solid #d6d3cd}
            .ewop-act-ghost:hover{background:#f1f5f9}
            .ewop-act-danger{background:#fff;color:#b91c1c;border:1px solid #fecaca}
            .ewop-act-danger:hover{background:#fef2f2}
            @media(max-width:860px){
                .ewop-card{grid-template-columns:1fr}
                .ewop-media{min-height:190px;max-height:240px}
                .ewop-analytics{grid-template-columns:repeat(2,minmax(0,1fr))}
            }
            @media(max-width:480px){
                .ewop-content{padding:14px}
                .ewop-hero-discount{font-size:20px}
                .ewop-title{font-size:16px}
                .ewop-footer{flex-direction:column;align-items:stretch}
                .ewop-btn-group{width:100%}
                .ewop-btn-group .ewop-act-btn{flex:1;justify-content:center}
            }
        `;
    }

    function render(offer, opts = {}) {
        injectStyles();
        const o = offer || {};
        const mode = opts.mode || 'pro'; // 'brand' | 'pro' | 'preview'
        const isPreview = mode === 'preview';
        const isCompact = isPreview || opts.layout === 'grid';
        const brandName = o.brandName || 'Brand Partner';
        const initials = brandName.trim().slice(0, 2).toUpperCase() || 'BR';
        const typeLabel = o.offerCategoryLabel || o.offerTypeLabel || TYPE_LABELS[o.offerType] || o.offerType || 'Special Offer';
        const channelKey = String(o.availabilityChannel || 'ONLINE').toUpperCase();
        const channelLabel = CHANNEL_LABELS[channelKey] || 'Online Only';
        const shopUrl = o.websiteUrl || o.redemptionUrl || '';
        const badge = o.discountBadge || (o.discountValue ? `${o.discountValue}${o.discountUnit === 'INR' ? '₹' : '%'} OFF` : 'SPECIAL DEAL');
        const audience = String(o.audienceType || 'ALL').toUpperCase();
        const validText = formatRange(o);
        const city = o.city || 'Pan-India';
        const code = String(o.couponCode || '').trim().toUpperCase();
        const status = String(o.status || 'ACTIVE').toUpperCase();
        const artUrl = o.bannerImageUrl || '';
        const minOrder = fmtInr(o.minOrderValue);
        const maxCap = fmtInr(o.maxDiscountCap);

        const mediaHtml = artUrl
            ? `<div class="ewop-media has-photo">
                    <span class="ewop-discount-ribbon">${esc(badge)}</span>
                    ${(mode === 'brand' || isPreview) ? `<span class="ewop-status-pill ewop-status-${esc(status)}">${esc(status)}</span>` : ''}
                    <img class="ewop-photo-bg" src="${esc(artUrl)}" alt="" aria-hidden="true">
                    <img class="ewop-photo-fg" src="${esc(artUrl)}" alt="${esc(o.title || 'Offer banner')}">
               </div>`
            : `<div class="ewop-media">
                    <span class="ewop-discount-ribbon">${esc(badge)}</span>
                    ${(mode === 'brand' || isPreview) ? `<span class="ewop-status-pill ewop-status-${esc(status)}">${esc(status)}</span>` : ''}
                    <div class="ewop-media-fallback">
                        <div class="ewop-fb-big">${esc(badge)}</div>
                        <div class="ewop-fb-sub">${esc(brandName)}</div>
                    </div>
               </div>`;

        const couponHtml = code
            ? `<button type="button" class="ewop-coupon-pill" data-ewop-copy="${esc(o.id || '')}" data-code="${esc(code)}" title="Click to copy coupon code">
                    <span>${esc(code)}</span>
                    <span class="ewop-coupon-copy">Copy</span>
               </button>`
            : `<span class="ewop-tag" style="background:#fff;padding:5px 10px;font-size:11.5px">${o.autoApply ? 'Auto-Applied at Checkout' : 'No Code Required'}</span>`;

        let locText = o.city || 'Pan-India';
        if (o.availabilityScope === 'SELECTED_CITIES' && o.selectedCities) {
            locText = o.selectedCities;
        } else if (o.availabilityScope === 'SPECIFIC_STORES' && o.storeLocationsJson) {
            try {
                const stores = JSON.parse(o.storeLocationsJson);
                if (Array.isArray(stores) && stores.length) {
                    locText = `${stores.length} Store Location${stores.length === 1 ? '' : 's'}`;
                }
            } catch (_) {}
        }
        const metaItems = [
            `<span class="ewop-meta-item">📅 ${esc(validText)}</span>`,
            `<span class="ewop-meta-item">📍 ${esc(locText)}</span>`,
            `<span class="ewop-meta-item">🛒 ${esc(channelLabel)}</span>`
        ];
        if (minOrder) metaItems.push(`<span class="ewop-meta-item">🛍 Min Purchase: <strong>${esc(minOrder)}</strong></span>`);
        if (maxCap) metaItems.push(`<span class="ewop-meta-item">🏷 Max Savings: <strong>${esc(maxCap)}</strong></span>`);

        const analyticsHtml = mode === 'brand' ? `
            <div class="ewop-analytics">
                <div class="ewop-metric">
                    <span class="ewop-metric-ic">👁</span>
                    <div><div class="ewop-metric-val">${Number(o.viewCount ?? o.viewsCount ?? 0)}</div><div class="ewop-metric-lbl">Views</div></div>
                </div>
                <div class="ewop-metric is-clickable" data-bod-claims="${esc(o.id)}" title="Click to view professionals who claimed">
                    <span class="ewop-metric-ic">🎟</span>
                    <div><div class="ewop-metric-val">${Number(o.claimCount ?? o.claimsCount ?? 0)}</div><div class="ewop-metric-lbl">Claims</div></div>
                </div>
            </div>` : '';

        let footerHtml = '';
        if (mode === 'brand') {
            footerHtml = `
                <div class="ewop-footer">
                    <div class="ewop-btn-group">
                        <button type="button" class="ewop-act-btn ewop-act-ghost" data-bod-view="${esc(o.id)}">👁 View Offer</button>
                        <button type="button" class="ewop-act-btn ewop-act-ghost" data-bod-edit="${esc(o.id)}">✎ Edit</button>
                        ${(status === 'ACTIVE' || status === 'SCHEDULED')
                            ? `<button type="button" class="ewop-act-btn ewop-act-ghost" data-bod-status="${esc(o.id)}" data-next="PAUSED">⏸ Pause</button>`
                            : (status === 'PAUSED' || status === 'DRAFT'
                                ? `<button type="button" class="ewop-act-btn ewop-act-primary" data-bod-status="${esc(o.id)}" data-next="ACTIVE">${status === 'DRAFT' ? 'Publish' : 'Activate'}</button>`
                                : '')}
                        <button type="button" class="ewop-act-btn ewop-act-ghost" data-bod-dup="${esc(o.id)}">⧉ Duplicate</button>
                        <button type="button" class="ewop-act-btn ewop-act-ghost" data-bod-claims="${esc(o.id)}">Claims (${Number(o.claimCount ?? o.claimsCount ?? 0)})</button>
                    </div>
                    <button type="button" class="ewop-act-btn ewop-act-danger" data-bod-del="${esc(o.id)}">🗑 Delete</button>
                </div>`;
        } else if (isPreview) {
            footerHtml = `
                <div class="ewop-footer">
                    <span class="ewop-act-btn ewop-act-ghost" style="cursor:default">Terms &amp; Conditions</span>
                    <span class="ewop-act-btn ewop-act-primary" style="cursor:default">${esc(o.ctaLabel || 'Claim Offer')} →</span>
                </div>`;
        } else {
            const readOnly = Boolean(opts.readOnly);
            const claimed = Boolean(o.alreadyClaimed);
            const ctaText = claimed ? 'Claimed ✓' : `${o.ctaLabel || 'Claim Offer'}`;
            footerHtml = `
                <div class="ewop-footer">
                    <div class="ewop-btn-group">
                        <button type="button" class="ewop-act-btn ewop-act-ghost" data-dfy-terms="${esc(o.id)}">Terms &amp; Details</button>
                        ${shopUrl ? `<a class="ewop-act-btn ewop-act-ghost" href="${esc(shopUrl)}" target="_blank" rel="noopener" onclick="event.stopPropagation()">Shop Now ↗</a>` : ''}
                    </div>
                    ${readOnly
                        ? `<button type="button" class="ewop-act-btn ewop-act-primary" data-dfy-terms="${esc(o.id)}">View Deal →</button>`
                        : `<button type="button" class="ewop-act-btn ${claimed ? 'ewop-act-claimed' : 'ewop-act-primary'}" data-dfy-quick-claim="${esc(o.id)}" ${claimed ? 'disabled' : ''}>${esc(ctaText)}</button>`}
                </div>`;
        }

        const termsPreview = o.termsAndConditions
            ? `<div class="ewop-terms-note"><strong>T&amp;C:</strong> ${esc(o.termsAndConditions)}</div>`
            : '';

        return `
            <article class="ewop-card${isCompact ? ' ewop-compact' : ''}" ${o.id ? `data-ewop-id="${esc(o.id)}"` : ''} ${opts.cardAttr || ''}>
                ${mediaHtml}
                <div class="ewop-content">
                    <div style="display:flex;flex-direction:column;gap:10px">
                        <div class="ewop-top-row">
                            <div class="ewop-brand-row">
                                <div class="ewop-logo">
                                    ${o.brandLogoUrl ? `<img src="${esc(o.brandLogoUrl)}" alt="${esc(brandName)}">` : esc(initials)}
                                </div>
                                <div>
                                    <div class="ewop-brand-name">${esc(brandName)}</div>
                                </div>
                            </div>
                            <div class="ewop-hero-discount">${esc(badge)}</div>
                        </div>
                        <div>
                            <h3 class="ewop-title">${esc(o.title || 'Untitled Offer')}</h3>
                            ${o.shortDescription ? `<p class="ewop-desc">${esc(o.shortDescription)}</p>` : ''}
                        </div>
                        <div class="ewop-mid-strip">
                            <div class="ewop-meta-grid">${metaItems.join('')}</div>
                            ${couponHtml}
                        </div>
                        ${termsPreview}
                    </div>
                    ${analyticsHtml}
                    ${footerHtml}
                </div>
            </article>`;
    }

    window.EWOfferPosterCard = { render, injectStyles, formatRange, TYPE_LABELS };
})();
