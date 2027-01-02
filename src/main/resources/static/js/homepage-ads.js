(function () {
    'use strict';

    const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[c]));

    function trackOncePerSession(adId) {
        const key = 'ew_hp_imp_' + adId;
        if (sessionStorage.getItem(key)) return;
        sessionStorage.setItem(key, '1');
        fetch(`/api/public/ads/${adId}/track`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ event: 'IMPRESSION' }),
            keepalive: true
        }).catch(() => {});
    }

    function trackClick(adId) {
        try {
            fetch(`/api/public/ads/${adId}/track`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ event: 'CLICK' }),
                keepalive: true
            }).catch(() => {});
        } catch (_) {}
    }

    function renderZone(containerId, ads, label) {
        const el = document.getElementById(containerId);
        if (!el || !Array.isArray(ads) || ads.length === 0) {
            if (el) el.hidden = true;
            return;
        }
        el.hidden = false;
        let idx = 0;

        const draw = () => {
            const ad = ads[idx % ads.length];
            trackOncePerSession(ad.id);
            el.innerHTML = `
                <div style="max-width:1180px;margin:0 auto;padding:0 16px;">
                    <div style="position:relative;border-radius:18px;overflow:hidden;border:1px solid rgba(226,232,240,.9);box-shadow:0 12px 30px rgba(15,23,42,.10);background:#0f172a;">
                        <a href="${esc(ad.destinationUrl)}" target="_blank" rel="noopener sponsored" data-ew-ad-click="${ad.id}" style="display:block;position:relative;text-decoration:none;color:inherit;">
                            <img src="${esc(ad.mediaUrl)}" alt="${esc(ad.campaignTitle)}" style="width:100%;max-height:220px;object-fit:cover;display:block;">
                            <div style="position:absolute;inset:0;background:linear-gradient(90deg,rgba(15,23,42,.72) 0%,rgba(15,23,42,.18) 55%,rgba(15,23,42,.0) 100%);display:flex;align-items:flex-end;justify-content:space-between;padding:16px 20px;gap:14px;flex-wrap:wrap;">
                                <div style="color:#fff;">
                                    <span style="display:inline-block;padding:2px 8px;border-radius:999px;background:rgba(225,29,72,.92);color:#fff;font-size:10.5px;font-weight:800;letter-spacing:.05em;text-transform:uppercase;margin-bottom:4px;">Sponsored · ${esc(label)}</span>
                                    <div style="font-size:18px;font-weight:800;line-height:1.25;">${esc(ad.campaignTitle)}</div>
                                    <div style="font-size:12.5px;opacity:.9;">${esc(ad.brandCompanyName || 'Partner Brand')}</div>
                                </div>
                                <span style="display:inline-flex;align-items:center;gap:6px;padding:9px 16px;border-radius:999px;background:#fff;color:#0f172a;font-size:13px;font-weight:800;box-shadow:0 6px 18px rgba(0,0,0,.22);">${esc(ad.ctaText || 'Visit Brand / Shop Now')} &rarr;</span>
                            </div>
                        </a>
                        ${ads.length > 1 ? `<div style="position:absolute;top:10px;right:12px;display:flex;gap:5px;">
                            ${ads.map((_, i) => `<button type="button" data-ew-ad-dot="${i}" aria-label="Show ad ${i + 1}" style="width:9px;height:9px;border-radius:999px;border:0;cursor:pointer;background:${i === (idx % ads.length) ? '#fff' : 'rgba(255,255,255,.45)'};"></button>`).join('')}
                        </div>` : ''}
                    </div>
                </div>
            `;
            el.querySelector('[data-ew-ad-click]')?.addEventListener('click', () => trackClick(ad.id));
            el.querySelectorAll('[data-ew-ad-dot]').forEach((d) => {
                d.addEventListener('click', (e) => {
                    e.preventDefault();
                    e.stopPropagation();
                    idx = Number(d.dataset.ewAdDot) || 0;
                    draw();
                });
            });
        };

        draw();
        if (ads.length > 1) {
            setInterval(() => {
                idx = (idx + 1) % ads.length;
                draw();
            }, 8000);
        }
    }

    async function loadHomepageAds() {
        try {
            const [heroAds, midAds] = await Promise.all([
                fetch('/api/public/ads/serve?channel=HOMEPAGE&slot=HERO_TOP_BANNER&limit=6').then((r) => r.ok ? r.json() : []).catch(() => []),
                fetch('/api/public/ads/serve?channel=HOMEPAGE&slot=MID_PAGE_SPOTLIGHT&limit=6').then((r) => r.ok ? r.json() : []).catch(() => [])
            ]);
            renderZone('ew-hero-ad-zone', heroAds, 'Featured');
            renderZone('ew-mid-ad-zone', midAds, 'Spotlight');
        } catch (_) {}
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', loadHomepageAds);
    } else {
        loadHomepageAds();
    }
})();
