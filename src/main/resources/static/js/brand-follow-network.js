(() => {
    'use strict';

    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');

    const state = {
        followedEmails: new Set(),
        followedList: [],
        loaded: false,
        onChangeCallbacks: []
    };

    async function api(url, opts = {}) {
        const res = await fetch(url, {
            credentials: 'same-origin',
            headers: { 'Content-Type': 'application/json', ...(opts.headers || {}) },
            ...opts
        });
        const text = await res.text();
        let data = null;
        try { data = text ? JSON.parse(text) : null; } catch (_) { data = text; }
        if (!res.ok) throw new Error((data && (data.message || data.error || data.detail)) || ('Request failed (' + res.status + ')'));
        return data;
    }

    async function loadFollowing(force = false) {
        if (state.loaded && !force) return state.followedList;
        try {
            const list = await api('/api/brand-network/following');
            state.followedList = Array.isArray(list) ? list : [];
            state.followedEmails = new Set(
                state.followedList.map(x => String(x.brand_email || '').trim().toLowerCase()).filter(Boolean)
            );
            state.loaded = true;
        } catch (_) {
            state.followedList = [];
        }
        return state.followedList;
    }

    function isFollowing(brandEmail) {
        const key = String(brandEmail || '').trim().toLowerCase();
        return key ? state.followedEmails.has(key) : false;
    }

    function renderFollowButton(brandCompanyName, brandEmail, extraClass = '') {
        const name = String(brandCompanyName || 'Brand').trim();
        const email = String(brandEmail || '').trim();
        const active = isFollowing(email);
        return `<button type="button" class="ew-follow-brand-btn ${extraClass} ${active ? 'is-following' : ''}" data-brand-name="${esc(name)}" data-brand-email="${esc(email)}" style="padding:5px 11px;border-radius:999px;font-size:12px;font-weight:700;cursor:pointer;border:1px solid ${active ? '#047857' : '#be123c'};background:${active ? '#ecfdf5' : '#fff1f2'};color:${active ? '#047857' : '#be123c'};">${active ? 'Following ✓' : '+ Follow'}</button>`;
    }

    async function toggleFollow(brandCompanyName, brandEmail) {
        const email = String(brandEmail || '').trim().toLowerCase();
        const following = isFollowing(email);
        if (following) {
            await api('/api/brand-network/follow?brand_email=' + encodeURIComponent(email), { method: 'DELETE' });
            state.followedEmails.delete(email);
        } else {
            await api('/api/brand-network/follow', {
                method: 'POST',
                body: JSON.stringify({ brand_company_name: brandCompanyName, brand_email: email })
            });
            if (email) state.followedEmails.add(email);
        }
        await loadFollowing(true);
        syncAllFollowButtons();
        state.onChangeCallbacks.forEach(cb => {
            try { cb(state.followedList); } catch (_) {}
        });
        return !following;
    }

    function syncAllFollowButtons() {
        document.querySelectorAll('.ew-follow-brand-btn').forEach(btn => {
            const email = String(btn.dataset.brandEmail || '').trim().toLowerCase();
            const active = isFollowing(email);
            btn.classList.toggle('is-following', active);
            btn.textContent = active ? 'Following ✓' : '+ Follow';
            btn.style.borderColor = active ? '#047857' : '#be123c';
            btn.style.background = active ? '#ecfdf5' : '#fff1f2';
            btn.style.color = active ? '#047857' : '#be123c';
        });
    }

    function renderVideoEmbed(url) {
        if (!url) return '';
        const yt = url.match(/(?:youtube\.com\/(?:watch\?v=|embed\/|shorts\/)|youtu\.be\/)([A-Za-z0-9_-]{6,})/i);
        if (yt) return `<iframe src="https://www.youtube.com/embed/${yt[1]}" title="Brand Promotional Video" allowfullscreen style="width:100%;aspect-ratio:16/9;border:0;border-radius:8px;background:#000;margin-top:8px;"></iframe>`;
        const vm = url.match(/vimeo\.com\/(?:video\/)?(\d+)/i);
        if (vm) return `<iframe src="https://player.vimeo.com/video/${vm[1]}" title="Brand Promotional Video" allowfullscreen style="width:100%;aspect-ratio:16/9;border:0;border-radius:8px;background:#000;margin-top:8px;"></iframe>`;
        return `<video controls preload="metadata" style="width:100%;max-height:210px;border-radius:8px;background:#000;margin-top:8px;" src="${esc(url)}"></video>`;
    }

    function renderVideoCard(v) {
        const brandName = v.brand_company_name || v.brandName || 'Brand Partner';
        const brandEmail = v.brand_email || '';
        return `
            <article style="border:1px solid #e2e8f0;border-radius:12px;padding:14px;background:#fff;display:flex;flex-direction:column;gap:6px;">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                    <div style="display:flex;align-items:center;gap:8px;">
                        ${v.brandLogoUrl ? `<img src="${esc(v.brandLogoUrl)}" alt="${esc(brandName)}" style="width:28px;height:28px;border-radius:6px;object-fit:cover;border:1px solid #e2e8f0;">` : ''}
                        <div>
                            <strong style="font-size:13.5px;color:#0f172a;">${esc(brandName)}</strong>
                            ${brandEmail ? `<div style="font-size:11px;color:#64748b;">${esc(brandEmail)}</div>` : ''}
                        </div>
                    </div>
                    ${renderFollowButton(brandName, brandEmail)}
                </div>
                <div style="font-weight:700;font-size:14.5px;color:#1e293b;margin-top:4px;">${esc(v.title)}</div>
                <div style="font-size:11.5px;color:#be123c;font-weight:600;">${esc(v.category || 'Brand Promo')}</div>
                ${v.description ? `<p style="margin:0;font-size:12.5px;color:#475569;">${esc(v.description)}</p>` : ''}
                ${renderVideoEmbed(v.videoUrl)}
            </article>
        `;
    }

    async function mountBrandVideosShowcase(containerId, options = {}) {
        const box = document.getElementById(containerId);
        if (!box) return;
        await loadFollowing();
        const videos = await api('/api/public/brand-videos').catch(() => []);
        if (!Array.isArray(videos) || !videos.length) {
            box.innerHTML = '<p style="color:#64748b;">No brand promotional videos published yet.</p>';
            return;
        }
        const followedVideos = videos.filter(v => isFollowing(v.brand_email));
        const otherVideos = videos.filter(v => !isFollowing(v.brand_email));
        let html = '';
        if (options.prioritizeFollowed !== false && followedVideos.length) {
            html += `
                <div style="margin-bottom:18px;">
                    <h3 style="margin:0 0 10px;font-size:15px;color:#be123c;">★ From Brands You Follow (${followedVideos.length})</h3>
                    <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(270px,1fr));gap:12px;">
                        ${followedVideos.map(renderVideoCard).join('')}
                    </div>
                </div>
            `;
        }
        if (otherVideos.length) {
            html += `
                <div>
                    ${followedVideos.length && options.prioritizeFollowed !== false ? '<h3 style="margin:0 0 10px;font-size:15px;color:#0f172a;">Explore More Brand Promotional Videos</h3>' : ''}
                    <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(270px,1fr));gap:12px;">
                        ${otherVideos.map(renderVideoCard).join('')}
                    </div>
                </div>
            `;
        }
        box.innerHTML = html;
    }

    document.addEventListener('click', async (e) => {
        const btn = e.target.closest('.ew-follow-brand-btn');
        if (!btn) return;
        e.preventDefault();
        e.stopPropagation();
        const name = btn.dataset.brandName || 'Brand';
        const email = btn.dataset.brandEmail || '';
        btn.disabled = true;
        try {
            await toggleFollow(name, email);
        } catch (err) {
            alert(err.message || 'Please sign in to follow brands.');
        } finally {
            btn.disabled = false;
        }
    });

    window.EWBrandFollow = {
        loadFollowing,
        isFollowing,
        toggleFollow,
        renderFollowButton,
        syncAllFollowButtons,
        mountBrandVideosShowcase,
        onChange: (cb) => { if (typeof cb === 'function') state.onChangeCallbacks.push(cb); }
    };
})();
