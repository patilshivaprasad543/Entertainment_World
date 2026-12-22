(() => {
    'use strict';

    const state = {
        loaded: false,
        loading: false,
        activeTab: 'all', // all | movie | brand
        movieVideos: [],
        brandVideos: []
    };

    const $ = (sel) => document.querySelector(sel);
    const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[c]));

    function getYouTubeEmbed(url) {
        const s = String(url || '').trim();
        const m = s.match(/(?:youtube\.com\/(?:watch\?v=|embed\/|shorts\/)|youtu\.be\/)([A-Za-z0-9_-]{11})/);
        return m ? `https://www.youtube.com/embed/${m[1]}?autoplay=1` : '';
    }

    function normalizeSafeUrl(url) {
        const s = String(url || '').trim();
        if (!s) return '';
        if (s.startsWith('/') || /^https?:\/\//i.test(s)) return s;
        return '';
    }

    function ensureWatchModal() {
        let modal = document.getElementById('ppv-watch-modal');
        if (modal) return modal;
        modal = document.createElement('div');
        modal.id = 'ppv-watch-modal';
        modal.hidden = true;
        modal.style.cssText = 'position:fixed;inset:0;z-index:10060;background:rgba(45,24,22,0.68);backdrop-filter:blur(5px);display:flex;align-items:center;justify-content:center;padding:16px;';
        modal.innerHTML = `
            <div style="width:min(860px,100%);max-height:92vh;overflow-y:auto;background:#fffdf9;color:#4a2c2a;border:1px solid rgba(139,26,26,0.22);border-top:4px solid #b91c1c;border-radius:16px;box-shadow:0 24px 64px rgba(94,11,11,0.3);">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;padding:14px 20px;background:#f9ebe0;border-bottom:1px solid rgba(139,26,26,0.16);">
                    <div style="min-width:0;">
                        <span id="ppv-modal-badge" style="font-size:0.7rem;font-weight:800;letter-spacing:0.08em;text-transform:uppercase;color:#b91c1c;">Promotional Video</span>
                        <h3 id="ppv-modal-title" style="margin:2px 0 0;color:#8b1a1a;font-size:1.05rem;">Video Player</h3>
                    </div>
                    <button type="button" id="ppv-modal-close" style="width:32px;height:32px;border-radius:8px;border:1px solid rgba(139,26,26,0.22);background:#fffdf9;color:#8b1a1a;font-size:1.25rem;cursor:pointer;">&times;</button>
                </div>
                <div id="ppv-modal-player" style="padding:18px 20px;display:grid;gap:12px;"></div>
            </div>
        `;
        document.body.appendChild(modal);
        const close = () => {
            modal.hidden = true;
            const player = modal.querySelector('#ppv-modal-player');
            if (player) player.innerHTML = '';
        };
        modal.querySelector('#ppv-modal-close').addEventListener('click', close);
        modal.addEventListener('click', (e) => { if (e.target === modal) close(); });
        document.addEventListener('keydown', (e) => { if (e.key === 'Escape' && !modal.hidden) close(); });
        return modal;
    }

    function openWatchModal(item) {
        const modal = ensureWatchModal();
        const badgeEl = modal.querySelector('#ppv-modal-badge');
        const titleEl = modal.querySelector('#ppv-modal-title');
        const playerEl = modal.querySelector('#ppv-modal-player');
        const url = normalizeSafeUrl(item.videoUrl);
        const yt = getYouTubeEmbed(url);

        badgeEl.textContent = item.source === 'movie' ? 'Movie Promotion' : 'Brand Promotional Video';
        titleEl.textContent = item.title || 'Promotional Video';

        let mediaHtml = '';
        if (yt) {
            mediaHtml = `<iframe src="${esc(yt)}" title="${esc(item.title)}" style="width:100%;aspect-ratio:16/9;border:0;border-radius:12px;background:#000;" allow="autoplay; encrypted-media; picture-in-picture" allowfullscreen></iframe>`;
        } else if (url) {
            mediaHtml = `<video controls autoplay playsinline poster="${esc(normalizeSafeUrl(item.thumbUrl))}" src="${esc(url)}" style="width:100%;max-height:60vh;border-radius:12px;background:#111;"></video>`;
        } else {
            mediaHtml = '<div class="ew-panel" style="padding:20px;text-align:center;color:#6b4440;">No playable video URL attached to this promotion.</div>';
        }

        const links = [];
        if (url && !yt) {
            links.push(`<a href="${esc(url)}" download class="ew-btn ew-btn-outline ew-btn-sm">Download Video</a>`);
        }
        if (item.onlineUrl) {
            links.push(`<a href="${esc(item.onlineUrl)}" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-primary ew-btn-sm">Shop Online &rarr;</a>`);
        }
        if (item.offlineUrl) {
            links.push(`<a href="${esc(item.offlineUrl)}" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-outline ew-btn-sm">Store Map &rarr;</a>`);
        }

        playerEl.innerHTML = `
            ${mediaHtml}
            <div style="font-size:0.88rem;color:#4a2c2a;line-height:1.55;">
                <strong style="color:#8b1a1a;">${esc(item.owner)}</strong> &bull; ${esc(item.meta)}
                ${item.offerCode ? `<span style="margin-left:8px;padding:2px 8px;border-radius:999px;background:#fef3c7;color:#92400e;font-weight:700;font-size:0.76rem;">Code: ${esc(item.offerCode)}</span>` : ''}
                ${item.desc ? `<p style="margin:8px 0 0;color:#6b4440;">${esc(item.desc)}</p>` : ''}
            </div>
            ${links.length ? `<div style="display:flex;gap:8px;flex-wrap:wrap;">${links.join('')}</div>` : ''}
        `;
        modal.hidden = false;
    }

    function normalizeMovieItem(m) {
        return {
            key: `movie-${m.companyId || 'c'}-${m.movieId || m.id}`,
            source: 'movie',
            title: m.title || 'Movie Promo',
            owner: m.studio || 'Production House',
            meta: [m.format || m.genre || 'Trailer', m.releaseLabel || m.language || ''].filter(Boolean).join(' • '),
            desc: m.desc || '',
            videoUrl: m.videoUrl || '',
            thumbUrl: m.thumbUrl || '',
            avgRating: Number(m.avgRating || 0),
            ratingCount: Number(m.ratingCount || 0),
            commentCount: Number(m.commentCount || 0),
            downloadCount: 0,
            offerCode: '',
            onlineUrl: '',
            offlineUrl: ''
        };
    }

    function normalizeBrandVideo(v) {
        return {
            key: `brand-vid-${v.id}`,
            source: 'brand',
            title: v.title || 'Brand Promotional Video',
            owner: v.brandName || v.brand_company_name || 'Brand Partner',
            meta: [v.category || 'Promo Video', v.offerEndDate ? `Valid till ${v.offerEndDate}` : ''].filter(Boolean).join(' • '),
            desc: v.description || '',
            videoUrl: v.videoUrl || '',
            thumbUrl: v.thumbUrl || '',
            avgRating: Number(v.avgRating || 0),
            ratingCount: Number(v.ratingCount || 0),
            commentCount: Number(v.commentCount ?? v.ratingCount ?? 0),
            downloadCount: Number(v.downloadCount || 0),
            offerCode: v.offerCode || '',
            onlineUrl: normalizeSafeUrl(v.onlineProductUrl),
            offlineUrl: normalizeSafeUrl(v.offlineLocationUrl)
        };
    }

    function normalizeBrandPromoPost(p) {
        return {
            key: `brand-post-${p.id}`,
            source: 'brand',
            title: p.title || 'Brand Promotion',
            owner: p.brand || 'Brand Partner',
            meta: [p.productCategory || 'Brand Offer', p.offerEndDate ? `Ends ${p.offerEndDate}` : ''].filter(Boolean).join(' • '),
            desc: p.desc || '',
            videoUrl: p.videoUrl || '',
            thumbUrl: p.thumbUrl || '',
            avgRating: 0,
            ratingCount: 0,
            commentCount: 0,
            downloadCount: 0,
            offerCode: p.offerCode || '',
            onlineUrl: normalizeSafeUrl(p.onlineProductUrl),
            offlineUrl: normalizeSafeUrl(p.offlineLocationUrl)
        };
    }

    function render() {
        const gridEl = $('#ppv-videos-grid');
        if (!gridEl) return;

        const allCount = $('#ppv-count-all');
        const movieCount = $('#ppv-count-movie');
        const brandCount = $('#ppv-count-brand');
        if (allCount) allCount.textContent = String(state.movieVideos.length + state.brandVideos.length);
        if (movieCount) movieCount.textContent = String(state.movieVideos.length);
        if (brandCount) brandCount.textContent = String(state.brandVideos.length);

        document.querySelectorAll('#ppv-subtabs [data-ppv-tab]').forEach((btn) => {
            btn.classList.toggle('active', btn.dataset.ppvTab === state.activeTab);
        });

        const q = ($('#ppv-search-input')?.value || '').trim().toLowerCase();
        let combined = [];
        if (state.activeTab === 'movie') combined = state.movieVideos;
        else if (state.activeTab === 'brand') combined = state.brandVideos;
        else combined = [...state.movieVideos, ...state.brandVideos];

        const filtered = combined.filter((item) => {
            if (!q) return true;
            return `${item.title} ${item.owner} ${item.meta} ${item.desc} ${item.offerCode}`.toLowerCase().includes(q);
        });

        if (!filtered.length) {
            gridEl.innerHTML = '<div class="ew-panel" style="grid-column:1/-1;text-align:center;padding:28px;color:#6b4440;">No promotional videos uploaded yet for this filter.</div>';
            return;
        }

        gridEl.innerHTML = filtered.map((item) => {
            const thumb = normalizeSafeUrl(item.thumbUrl);
            const url = normalizeSafeUrl(item.videoUrl);
            const isMovie = item.source === 'movie';
            const pillBg = isMovie ? '#fee2e2' : '#fef3c7';
            const pillColor = isMovie ? '#8b1a1a' : '#92400e';
            const thumbStyle = thumb
                ? `background:linear-gradient(180deg,rgba(94,11,11,0.18),rgba(45,24,22,0.74)),url('${esc(thumb)}') center/cover no-repeat;`
                : `background:${isMovie ? 'linear-gradient(135deg,#5e0b0b,#b91c1c)' : 'linear-gradient(135deg,#78350f,#b45309)'};`;
            const yt = getYouTubeEmbed(url);
            return `
                <article class="ew-panel" style="padding:0;overflow:hidden;display:flex;flex-direction:column;">
                    <div style="height:150px;padding:12px;display:flex;flex-direction:column;justify-content:space-between;color:#fff;${thumbStyle}">
                        <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;">
                            <span style="padding:3px 10px;border-radius:999px;font-size:11px;font-weight:700;background:${pillBg};color:${pillColor};">${isMovie ? 'Movie Promo' : 'Brand Video'}</span>
                            ${item.offerCode ? `<span style="padding:3px 8px;border-radius:999px;font-size:11px;font-weight:700;background:rgba(255,253,249,0.92);color:#8b1a1a;">${esc(item.offerCode)}</span>` : ''}
                        </div>
                        <strong style="font-size:0.98rem;text-shadow:0 1px 4px rgba(0,0,0,0.45);">${esc(item.title)}</strong>
                    </div>
                    <div style="padding:14px 16px;display:flex;flex-direction:column;gap:8px;flex:1;">
                        <div style="font-size:0.84rem;color:#6b4440;">
                            <strong style="color:#8b1a1a;">${esc(item.owner)}</strong> &bull; ${esc(item.meta)}
                        </div>
                        ${item.ratingCount > 0 || item.commentCount > 0 || item.downloadCount > 0 ? `
                        <div style="display:flex;gap:10px;font-size:0.78rem;color:#6b4440;font-weight:600;flex-wrap:wrap;">
                            ${item.ratingCount > 0 ? `<span style="color:#b45309;">&#9733; ${item.avgRating.toFixed(1)} (${item.ratingCount})</span>` : ''}
                            ${item.commentCount > 0 ? `<span>${item.commentCount} comments</span>` : ''}
                            ${item.downloadCount > 0 ? `<span>${item.downloadCount} downloads</span>` : ''}
                        </div>` : ''}
                        ${item.desc ? `<p style="margin:0;font-size:0.83rem;color:#4a2c2a;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden;">${esc(item.desc)}</p>` : ''}
                        <div style="margin-top:auto;padding-top:10px;border-top:1px solid rgba(139,26,26,0.12);display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                            <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-ppv-watch="${esc(item.key)}">Watch Video</button>
                            ${url && !yt ? `<a href="${esc(url)}" download class="ew-btn ew-btn-outline ew-btn-sm">Download</a>` : ''}
                            ${item.onlineUrl ? `<a href="${esc(item.onlineUrl)}" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-outline ew-btn-sm">Shop Link</a>` : ''}
                        </div>
                    </div>
                </article>
            `;
        }).join('');
    }

    async function load() {
        if (state.loading) return;
        state.loading = true;
        try {
            const [ovRes, bvRes] = await Promise.all([
                fetch('/api/users/dashboard/overview', { credentials: 'same-origin' }).then((r) => r.ok ? r.json() : {}),
                fetch('/api/public/brand-videos', { credentials: 'same-origin' }).then((r) => r.ok ? r.json() : [])
            ]);
            const movies = Array.isArray(ovRes?.movies) ? ovRes.movies : [];
            const promos = Array.isArray(ovRes?.promotions) ? ovRes.promotions : [];
            const publicBrandVids = Array.isArray(bvRes) ? bvRes : [];

            state.movieVideos = movies
                .filter((m) => Boolean(m.videoUrl || m.thumbUrl))
                .map(normalizeMovieItem);

            const brandList = [];
            const seenUrls = new Set();
            publicBrandVids.forEach((v) => {
                const norm = normalizeBrandVideo(v);
                if (norm.videoUrl) seenUrls.add(norm.videoUrl);
                brandList.push(norm);
            });
            promos
                .filter((p) => String(p.type || '').toLowerCase() === 'video' || Boolean(p.videoUrl))
                .forEach((p) => {
                    const norm = normalizeBrandPromoPost(p);
                    if (norm.videoUrl && seenUrls.has(norm.videoUrl)) return;
                    brandList.push(norm);
                });
            state.brandVideos = brandList;
            state.loaded = true;
            render();
        } catch (err) {
            const gridEl = $('#ppv-videos-grid');
            if (gridEl) {
                gridEl.innerHTML = `<div class="ew-panel" style="grid-column:1/-1;color:#991b1b;">Unable to load promotional videos: ${esc(err.message)}</div>`;
            }
        } finally {
            state.loading = false;
        }
    }

    function bindEvents() {
        const panel = document.querySelector('[data-view-panel="promo-videos-hub"]');
        if (!panel || panel.dataset.ppvBound) return;
        panel.dataset.ppvBound = '1';

        panel.addEventListener('click', (e) => {
            const tabBtn = e.target.closest('[data-ppv-tab]');
            if (tabBtn) {
                state.activeTab = tabBtn.dataset.ppvTab;
                render();
                return;
            }
            const watchBtn = e.target.closest('[data-ppv-watch]');
            if (watchBtn) {
                const key = watchBtn.dataset.ppvWatch;
                const found = [...state.movieVideos, ...state.brandVideos].find((it) => it.key === key);
                if (found) openWatchModal(found);
            }
        });

        panel.querySelector('#ppv-search-input')?.addEventListener('input', render);
        panel.querySelector('#ppv-refresh-btn')?.addEventListener('click', load);
    }

    window.EWProPromoVideos = { load, render };

    function init() {
        bindEvents();
        load();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();
