(() => {
    const LOGIN_URL = document.body?.dataset?.login || '/users-login.html';

    const state = {
        activeView: 'home',
        tabs: {
            movie: 'explore',
            moviePromo: 'all',
            promo: 'videos',
            event: 'explore',
            talent: 'actors',
            manager: 'discover',
            booking: 'all',
            wish: 'movies',
            follow: 'actors',
            notif: 'all',
            tx: 'all'
        },
        profile: null,
        movies: [],
        promotions: [],
        brandVideos: [],
        events: [],
        organizerEvents: [],
        eventPosts: [],
        talent: [],
        managers: [],
        savedItems: [],
        bookings: [],
        notifications: [],
        compareManagers: [],
        recentMovieIds: [],
        lastWatchedMovieId: null,
        subscription: null,
        subscriptionDashboard: null,
        subBillingCycle: 'MONTHLY',
        downloadedMovies: {},
        downloadsUsed: 0,
        paymentsMy: [],
        paymentsLoaded: false,
        txStatusFilter: 'ALL',
        support: {
            tickets: [],
            activeTicket: null,
            loaded: false
        }
    };

    let activeObjectUrl = null;

    const $ = (s) => document.querySelector(s);

    function esc(val) {
        return String(val ?? '')
            .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
    }

    function tsMillis(raw) {
        if (!raw) return 0;
        const s = String(raw).trim();
        if (!s || s === '—') return 0;
        const parsed = Date.parse(s.includes(' ') && !s.includes('T') ? s.replace(' ', 'T') : s);
        return Number.isNaN(parsed) ? 0 : parsed;
    }

    function formatUserTimestamp(raw) {
        if (!raw) return '';
        const s = String(raw).trim();
        if (!s || s === '—') return s;
        const hasTime = /T\d{2}:\d{2}|\s\d{2}:\d{2}/.test(s);
        const norm = s.includes(' ') && !s.includes('T') ? s.replace(' ', 'T') : s;
        const d = new Date(norm);
        if (Number.isNaN(d.getTime())) return s;
        if (hasTime) {
            return d.toLocaleString('en-IN', {
                day: '2-digit',
                month: 'short',
                year: 'numeric',
                hour: '2-digit',
                minute: '2-digit',
                hour12: true
            });
        }
        return d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
    }

    function showToast(msg) {
        const el = document.getElementById('ew-toast');
        if (!el) return;
        el.textContent = msg;
        el.hidden = false;
        clearTimeout(showToast._t);
        showToast._t = setTimeout(() => { el.hidden = true; }, 3000);
    }

    async function api(url, options = {}) {
        const res = await fetch(url, { credentials: 'same-origin', ...options });
        if (res.status === 401) {
            window.location.href = LOGIN_URL;
            throw new Error('Authentication required');
        }
        const ct = res.headers.get('content-type') || '';
        const data = ct.includes('application/json') ? await res.json().catch(() => ({})) : {};
        if (!res.ok) throw new Error(data.message || data.error || `Request failed (${res.status})`);
        return data;
    }

    function isSaved(itemType, targetId) {
        return state.savedItems.some((s) => s.itemType === itemType && Number(s.targetId) === Number(targetId));
    }

    async function toggleSaved(itemType, targetId, title, subtitle) {
        await api('/api/users/dashboard/wishlist/toggle', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ itemType, targetId: Number(targetId), title: title || 'Item', subtitle: subtitle || '' })
        });
        await loadOverview();
    }

    function openModal(title, html) {
        const backdrop = document.getElementById('user-modal-backdrop');
        const titleEl = document.getElementById('user-modal-title');
        const bodyEl = document.getElementById('user-modal-body');
        if (!backdrop || !titleEl || !bodyEl) return;
        titleEl.textContent = title;
        bodyEl.innerHTML = html;
        backdrop.hidden = false;
        document.body.style.overflow = 'hidden';
    }

    function closeModal() {
        const backdrop = document.getElementById('user-modal-backdrop');
        const bodyEl = document.getElementById('user-modal-body');
        if (backdrop) {
            backdrop.querySelectorAll('video').forEach((v) => v.pause());
            backdrop.hidden = true;
        }
        if (activeObjectUrl) {
            URL.revokeObjectURL(activeObjectUrl);
            activeObjectUrl = null;
        }
        if (bodyEl) bodyEl.innerHTML = '';
        document.body.style.overflow = '';
    }

    document.getElementById('user-modal-close')?.addEventListener('click', closeModal);
    document.getElementById('user-modal-backdrop')?.addEventListener('click', (e) => {
        if (e.target.id === 'user-modal-backdrop') closeModal();
    });
    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && !document.getElementById('user-modal-backdrop')?.hidden) {
            closeModal();
        }
    });

    function buildPopupPlayerHtml(rawUrl) {
        const url = String(rawUrl || '').trim();
        if (!url) return '<p class="ew-meta-note">No video URL uploaded for this title yet.</p>';
        const ytMatch = url.match(/(?:youtube\.com\/(?:watch\?v=|embed\/|shorts\/)|youtu\.be\/)([A-Za-z0-9_-]{6,})/i);
        if (ytMatch) {
            return `<iframe src="https://www.youtube.com/embed/${ytMatch[1]}?autoplay=1" title="Movie player" allow="autoplay; encrypted-media; picture-in-picture" allowfullscreen style="width:100%;aspect-ratio:16/9;border:0;border-radius:12px;background:#000;"></iframe>`;
        }
        const vimeoMatch = url.match(/vimeo\.com\/(?:video\/)?(\d+)/i);
        if (vimeoMatch) {
            return `<iframe src="https://player.vimeo.com/video/${vimeoMatch[1]}?autoplay=1" title="Movie player" allow="autoplay; fullscreen; picture-in-picture" allowfullscreen style="width:100%;aspect-ratio:16/9;border:0;border-radius:12px;background:#000;"></iframe>`;
        }
        if (/\.(mp4|webm|ogg|mov|m4v)(\?.*)?$/i.test(url) || url.startsWith('/uploads/') || url.startsWith('/api/') || url.startsWith('blob:')) {
            return `<video controls autoplay playsinline controlsList="nodownload" disablePictureInPicture oncontextmenu="return false;" style="width:100%;max-height:420px;border-radius:12px;background:#000;" src="${esc(url)}"></video>`;
        }
        return `<p><a class="ew-btn ew-btn-primary ew-btn-sm" href="${esc(url)}" target="_blank" rel="noopener noreferrer">Open Video Link ↗</a></p>`;
    }

    const FREE_LOCKED_VIEWS = new Set(['movies', 'downloaded-movies', 'events', 'talent', 'event-managers', 'bookings']);

    function isViewLocked(viewId) {
        return getPlanEntitlements().isFree && FREE_LOCKED_VIEWS.has(viewId);
    }

    function syncSidebarLockState() {
        const isFree = getPlanEntitlements().isFree;
        document.querySelectorAll('.ew-nav-item[data-view]').forEach((btn) => {
            const locked = isFree && FREE_LOCKED_VIEWS.has(btn.dataset.view);
            btn.classList.toggle('ew-nav-locked', locked);
            let tag = btn.querySelector('.ew-lock-tag');
            if (locked && !tag) {
                tag = document.createElement('span');
                tag.className = 'ew-lock-tag';
                tag.textContent = '🔒';
                tag.title = 'Upgrade plan to unlock';
                tag.style.cssText = 'margin-left:auto;font-size:11px;opacity:0.85;';
                btn.appendChild(tag);
            } else if (!locked && tag) {
                tag.remove();
            }
        });
    }

    function applyFreeViewGate(viewId) {
        const panel = document.querySelector(`.ew-view[data-view-panel="${viewId}"]`);
        if (!panel) return;
        const locked = isViewLocked(viewId);
        let gateBox = panel.querySelector('.ew-free-view-gate');
        Array.from(panel.children).forEach((ch) => {
            if (ch.classList.contains('ew-free-view-gate') || ch.classList.contains('ew-page-header')) return;
            ch.style.display = locked ? 'none' : '';
        });
        if (locked) {
            if (!gateBox) {
                gateBox = document.createElement('article');
                gateBox.className = 'ew-panel ew-free-view-gate';
                gateBox.style.cssText = 'border-left:4px solid #e11d48;margin-top:14px;';
                gateBox.innerHTML = `
                    <h3 style="margin:0 0 6px;">🔒 Upgrade Required — Audience Free Plan</h3>
                    <p class="ew-meta-note" style="margin:0 0 12px;">Your <strong>Audience Free</strong> plan gives you access to <strong>Movie Promotions</strong>, <strong>Brand Promotions</strong>, <strong>Wishlist</strong>, <strong>Following</strong>, and <strong>Notifications</strong>. Upgrade to <strong>Audience Standard</strong>, <strong>Premium</strong>, or <strong>VIP Pro</strong> to unlock Full Movies, Downloads, Events &amp; Passes, Professionals, Event Managers, and Bookings.</p>
                    <div style="display:flex;gap:10px;flex-wrap:wrap;">
                        <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-goto-view="subscription">Upgrade Plan</button>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-goto-view="movie-promotions">Go to Movie Promotions</button>
                    </div>`;
                panel.appendChild(gateBox);
            }
            gateBox.hidden = false;
        } else if (gateBox) {
            gateBox.remove();
        }
    }

    function prefsStorageKey() {
        const uid = state.profile?.id || state.profile?.email || 'guest';
        return `ew_user_prefs_v1_${uid}`;
    }

    function loadLocalUserPrefs() {
        try {
            const raw = localStorage.getItem(prefsStorageKey());
            return raw ? JSON.parse(raw) : {};
        } catch (_) {
            return {};
        }
    }

    function saveLocalUserPrefs(patch) {
        try {
            const merged = Object.assign(loadLocalUserPrefs(), patch || {});
            localStorage.setItem(prefsStorageKey(), JSON.stringify(merged));
        } catch (_) {}
    }

    function switchView(viewId) {
        if (viewId === 'notifications') {
            const pop = document.getElementById('notif-popover');
            if (pop) pop.hidden = false;
            return;
        }
        const resolvedView = viewId === 'comms' ? 'support' : viewId;
        state.activeView = resolvedView;
        document.querySelectorAll('.ew-view').forEach((v) => v.classList.toggle('active', v.dataset.viewPanel === resolvedView));
        document.querySelectorAll('.ew-nav-item').forEach((n) => n.classList.toggle('active', n.dataset.view === resolvedView));
        document.querySelectorAll('.ew-topbar-link').forEach((t) => t.classList.toggle('active', t.dataset.gotoView === resolvedView));
        document.getElementById('ew-sidebar')?.classList.remove('open');
        document.getElementById('ew-sidebar-backdrop')?.classList.remove('open');
        renderAll();
        if (viewId === 'events' || viewId === 'bookings' || viewId === 'home') {
            loadOverview().catch(() => {});
        }
        if (resolvedView === 'promotions') {
            refreshBrandVideos();
        }
        applyFreeViewGate(resolvedView);
        if (resolvedView === 'support') loadSupportData().catch(() => {});
        if (resolvedView === 'transactions' && !state.paymentsLoaded) loadPaymentsData().catch(() => {});

    }

    document.querySelectorAll('[data-view]').forEach((btn) => btn.addEventListener('click', () => switchView(btn.dataset.view)));
    document.querySelectorAll('[data-goto-view]').forEach((btn) => btn.addEventListener('click', () => {
        const np = document.getElementById('notif-popover');
        const up = document.getElementById('user-menu-popover');
        if (np) np.hidden = true;
        if (up) up.hidden = true;
        switchView(btn.dataset.gotoView);
    }));

    document.getElementById('ew-menu-toggle')?.addEventListener('click', () => {
        document.getElementById('ew-sidebar')?.classList.toggle('open');
        document.getElementById('ew-sidebar-backdrop')?.classList.toggle('open');
    });
    document.getElementById('ew-sidebar-backdrop')?.addEventListener('click', () => {
        document.getElementById('ew-sidebar')?.classList.remove('open');
        document.getElementById('ew-sidebar-backdrop')?.classList.remove('open');
    });

    document.getElementById('notif-btn')?.addEventListener('click', (e) => {
        e.stopPropagation();
        const up = document.getElementById('user-menu-popover');
        if (up) up.hidden = true;
        const pop = document.getElementById('notif-popover');
        if (pop) pop.hidden = !pop.hidden;
    });
    document.getElementById('user-menu-btn')?.addEventListener('click', (e) => {
        e.stopPropagation();
        const np = document.getElementById('notif-popover');
        if (np) np.hidden = true;
        const pop = document.getElementById('user-menu-popover');
        if (pop) pop.hidden = !pop.hidden;
    });
    document.addEventListener('click', (e) => {
        const np = document.getElementById('notif-popover');
        const up = document.getElementById('user-menu-popover');
        if (np && !np.contains(e.target)) np.hidden = true;
        if (up && !up.contains(e.target)) up.hidden = true;
    });

    async function doSignOut() {
        if (window.EWAuth?.signOut) {
            await window.EWAuth.signOut();
            return;
        }
        try { await fetch('/api/auth/logout', { method: 'POST', credentials: 'same-origin' }); } catch (_) {}
        sessionStorage.removeItem('ew_session_USER');
        window.location.href = LOGIN_URL;
    }
    document.getElementById('signout-btn')?.addEventListener('click', doSignOut);
    document.getElementById('topbar-signout-btn')?.addEventListener('click', doSignOut);

    function syncProfileHeader() {
        const p = state.profile;
        if (!p) return;
        const initials = (p.fullName || 'EW').trim().split(/\s+/).slice(0, 2).map((w) => w[0]?.toUpperCase() || '').join('') || 'EW';
        if ($('#topbar-user-name')) $('#topbar-user-name').textContent = p.fullName || 'Member';
        if ($('#user-name')) $('#user-name').textContent = p.fullName || 'Member';
        if ($('#user-email')) $('#user-email').textContent = p.email || '';
        if ($('#hero-user-name')) $('#hero-user-name').textContent = `Welcome, ${p.fullName || 'Member'}`;
        if ($('#hero-user-meta')) $('#hero-user-meta').textContent = [p.city, p.bio].filter(Boolean).join(' • ') || 'Complete your profile preferences to personalize movies, events & creator discovery.';
        if ($('#profile-view-name')) $('#profile-view-name').textContent = p.fullName || '';
        if ($('#profile-view-email')) $('#profile-view-email').textContent = p.email || '';

        [
            ['topbar-avatar-img', 'topbar-avatar-fallback'],
            ['hero-avatar-img', 'hero-avatar-fallback'],
            ['profile-view-photo', 'profile-view-photo-fallback']
        ].forEach(([imgId, fbId]) => {
            const img = document.getElementById(imgId);
            const fb = document.getElementById(fbId);
            if (fb) fb.textContent = initials;
            if (img && p.photoUrl) {
                img.src = p.photoUrl;
                img.hidden = false;
                if (fb) fb.hidden = true;
            } else if (img && fb) {
                img.hidden = true;
                fb.hidden = false;
            }
        });

        const lockUserField = (el, noteEl, hasVal) => {
            if (!el) return;
            if ('readOnly' in el) el.readOnly = hasVal;
            el.disabled = hasVal;
            if (noteEl) noteEl.textContent = hasVal ? '(Locked)' : '(Locks after saving)';
        };

        if ($('#up-full-name')) $('#up-full-name').value = p.fullName || '';
        lockUserField($('#up-full-name'), $('#up-name-lock-note'), Boolean((p.fullName || '').trim()));
        if ($('#up-email')) $('#up-email').value = p.email || '';
        if ($('#up-phone')) $('#up-phone').value = p.phone || '';
        if ($('#up-dob')) $('#up-dob').value = p.dob || '';
        lockUserField($('#up-dob'), $('#up-dob-lock-note'), Boolean((p.dob || '').trim()));
        if ($('#up-gender')) $('#up-gender').value = p.gender || '';
        lockUserField($('#up-gender'), $('#up-gender-lock-note'), Boolean((p.gender || '').trim()));
        if ($('#up-city')) $('#up-city').value = p.city || '';
        const localPrefs = loadLocalUserPrefs();
        if ($('#up-languages')) $('#up-languages').value = localPrefs.languages || '';
        if ($('#up-bio')) $('#up-bio').value = p.bio || '';
        if ($('#priv-public-profile')) $('#priv-public-profile').checked = p.publicProfile !== false;
        if ($('#priv-recommendations')) $('#priv-recommendations').checked = localPrefs.recommendations !== false;
        if ($('#priv-location')) $('#priv-location').checked = localPrefs.locationShare !== false;
        if ($('#acc-movie-alerts')) $('#acc-movie-alerts').checked = p.emailAlerts !== false;
        if ($('#acc-event-reminders')) $('#acc-event-reminders').checked = p.eventReminders !== false;
        if ($('#acc-promo-alerts')) $('#acc-promo-alerts').checked = localPrefs.promoAlerts !== undefined ? Boolean(localPrefs.promoAlerts) : (p.emailAlerts !== false);
    }

    function getPlanEntitlements() {
        const sub = state.subscription || {};
        const tier = String(sub.tier || 'FREE').toUpperCase();
        const isFree = tier === 'FREE';
        const isVip = tier === 'VIP' || tier === 'VIP_PRO' || tier === 'PRO';
        const isPremium = tier === 'PREMIUM' || isVip;
        const rawLimit = sub.usageLimit != null ? Number(sub.usageLimit) : (isVip ? -1 : (isPremium ? 25 : (isFree ? 0 : 10)));
        const downloadLimit = rawLimit < 0 ? Infinity : rawLimit;
        const downloadLimitLabel = downloadLimit === Infinity ? 'Unlimited' : String(downloadLimit);
        const eventLimit = isVip ? 15 : (isPremium ? 10 : (isFree ? 0 : 5));
        const eventPriorityLevel = isVip ? 'VIP_PRIORITY' : (isPremium ? 'EARLY_ACCESS' : (isFree ? 'LOCKED' : 'STANDARD'));
        const eventPriorityLabel = isVip ? 'VIP Event Pass Priority' : (isPremium ? 'Premium Early Access Priority' : (isFree ? 'Upgrade Required' : 'Standard Access'));
        const streamQuality = isVip ? '4K Dolby' : (isPremium ? '4K Ultra HD' : (isFree ? 'Trailers & Promos' : 'Full HD'));
        return {
            tier,
            planName: sub.planName || (isVip ? 'Audience VIP Pro' : (isPremium ? 'Audience Premium' : (isFree ? 'Audience Free' : 'Audience Standard'))),
            isFree,
            isVip,
            isPremium,
            downloadLimit,
            downloadLimitLabel,
            eventLimit,
            eventPriorityLevel,
            eventPriorityLabel,
            streamQuality
        };
    }

    function renderHome() {
        const ent = getPlanEntitlements();
        const passPillText = document.querySelector('.ew-pass-pill span:last-child');
        const passMeta = document.querySelector('.ew-pass-meta');
        const heroPill = document.querySelector('.ew-hero-title-row .ew-verified-pill');
        if (passPillText) passPillText.textContent = `${ent.planName} • Active`;
        if (passMeta) passMeta.textContent = ent.isFree
            ? 'Free Plan • Movie Promotions & Brand Promotions Unlocked'
            : `${ent.streamQuality} • ${ent.downloadLimitLabel} Downloads`;
        if (heroPill) heroPill.textContent = `${ent.tier} Member`;
        syncSidebarLockState();
        const wishCount = state.savedItems.filter((s) => s.itemType.startsWith('USER_WISHLIST_')).length;
        const followCount = state.savedItems.filter((s) => s.itemType === 'USER_FOLLOW_BRAND' || s.itemType === 'USER_FOLLOW_MANAGER').length
            + state.talent.filter((t) => Boolean(t.following)).length;
        const activeBookings = state.bookings.filter((b) => b.status !== 'CANCELLED_REFUNDED').length;

        const statsEl = $('#home-stats-grid');
        if (statsEl) {
            const kpiIcons = {
                movies: '<svg viewBox="0 0 24 24" fill="none"><rect x="2" y="4" width="20" height="16" rx="3" fill="#e11d48"></rect><rect x="2" y="4" width="20" height="4.5" rx="1.5" fill="#fbbf24"></rect><polygon points="10 11 16 14 10 17 10 11" fill="#ffffff"></polygon></svg>',
                events: '<svg viewBox="0 0 24 24" fill="none"><rect x="3" y="5" width="18" height="16" rx="3" fill="#ec4899"></rect><rect x="3" y="5" width="18" height="5" rx="2" fill="#e11d48"></rect><circle cx="9" cy="15" r="1.5" fill="#ffffff"></circle><circle cx="15" cy="15" r="1.5" fill="#fde68a"></circle></svg>',
                bookings: '<svg viewBox="0 0 24 24" fill="none"><rect x="2" y="5" width="20" height="14" rx="3" fill="#16a34a"></rect><rect x="2" y="8.5" width="20" height="3" fill="#14532d"></rect><rect x="5" y="14" width="6" height="2.4" rx="1" fill="#fde68a"></rect><circle cx="17.5" cy="15" r="2" fill="#fde68a"></circle></svg>',
                wishlist: '<svg viewBox="0 0 24 24" fill="none"><path d="M19 21l-7-5-7 5V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2z" fill="#f43f5e"></path><polygon points="12 7 13.3 9.7 16.2 10.1 14.1 12.1 14.6 15 12 13.6 9.4 15 9.9 12.1 7.8 10.1 10.7 9.7 12 7" fill="#fde68a"></polygon></svg>'
            };
            statsEl.innerHTML = [
                { label: 'Studio Movies & Reels', val: state.movies.length, view: 'movies' },
                { label: 'My Bookings', val: activeBookings, view: 'bookings' },
                { label: 'Wishlist / Following', val: `${wishCount} / ${followCount}`, view: 'wishlist' }
            ].map((k) => `<article class="ew-stat-card" style="cursor:pointer;" data-home-jump="${k.view}"><div class="ew-stat-head"><span class="ew-stat-label">${esc(k.label)}</span><span class="ew-stat-svg-badge" aria-hidden="true">${kpiIcons[k.view] || ''}</span></div><strong class="ew-stat-value">${esc(k.val)}</strong></article>`).join('');
            statsEl.querySelectorAll('[data-home-jump]').forEach((el) => el.addEventListener('click', () => switchView(el.dataset.homeJump)));
        }

        const featGrid = $('#home-featured-grid');
        if (featGrid) {
            if (ent.isFree) {
                featGrid.innerHTML = `
                    <article class="ew-panel" style="grid-column:1/-1;border-left:4px solid #e11d48;">
                        <h3 style="margin:0 0 6px;">🎬 Audience Free Plan — Movie Promotions &amp; Trailers</h3>
                        <p class="ew-meta-note" style="margin:0 0 10px;">You can explore <strong>Movie Promotions</strong>, <strong>Brand Promotions</strong>, <strong>Wishlist</strong>, and <strong>Following</strong> on the Free plan. Upgrade to unlock Full Movies, Downloads, Events &amp; Passes, and Bookings.</p>
                        <div style="display:flex;gap:10px;flex-wrap:wrap;">
                            <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-goto-view="movie-promotions">Open Movie Promotions</button>
                            <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-goto-view="subscription">Upgrade Plan</button>
                        </div>
                    </article>`;
            } else {
                featGrid.innerHTML = state.movies.length
                    ? state.movies.slice(0, 3).map(movieCardHtml).join('')
                    : '<p class="ew-meta-note">No movies or casting showreels published by studios yet.</p>';
            }
        }

        const recGrid = $('#home-recommended-grid');
        if (recGrid) {
            if (ent.isFree) {
                recGrid.innerHTML = `
                    <article class="ew-panel" style="grid-column:1/-1;border-left:4px solid #f59e0b;">
                        <h3 style="margin:0 0 6px;">🔒 Professionals &amp; Talent Discovery</h3>
                        <p class="ew-meta-note" style="margin:0 0 10px;">Upgrade from Audience Free to explore verified actors, influencers, and creators.</p>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-goto-view="subscription">Upgrade to Unlock</button>
                    </article>`;
            } else {
                recGrid.innerHTML = state.talent.length
                    ? state.talent.slice(0, 3).map(talentCardHtml).join('')
                    : '<p class="ew-meta-note">No verified actors or influencers registered yet.</p>';
            }
        }

        const trGrid = $('#home-trending-grid');
        if (trGrid) {
            trGrid.innerHTML = state.promotions.length
                ? state.promotions.slice(0, 3).map((p) => promoCardHtml(p, { inWishlist: false })).join('')
                : '<p class="ew-meta-note">No trending promotions yet.</p>';
        }

        const homeBrandVideosGrid = $('#home-brand-videos-grid');
        if (homeBrandVideosGrid) {
            const sortedBrandVids = [...state.brandVideos].sort((a, b) => {
                const fa = window.EWBrandFollow?.isFollowing(a.brand_email) ? 1 : 0;
                const fb = window.EWBrandFollow?.isFollowing(b.brand_email) ? 1 : 0;
                return fb - fa;
            });
            const promoPostVideos = state.promotions.filter((p) => Boolean(p.videoUrl));
            const combinedBrandVidHtml = [
                ...sortedBrandVids.slice(0, 6).map(brandVideoCardHtml),
                ...promoPostVideos.slice(0, Math.max(0, 6 - sortedBrandVids.length)).map((p) => promoCardHtml(p, { inWishlist: false }))
            ];
            homeBrandVideosGrid.innerHTML = combinedBrandVidHtml.length
                ? combinedBrandVidHtml.join('')
                : '<p class="ew-meta-note">No brand promotional videos published yet.</p>';
        }

        const recentGrid = $('#home-recent-grid');
        if (recentGrid) {
            const recentMovies = state.movies.filter((m) => state.recentMovieIds.includes(Number(m.id)) && (!ent.isFree || moviePromoKind(m) !== null));
            recentGrid.innerHTML = recentMovies.length
                ? recentMovies.map(movieCardHtml).join('')
                : '<p class="ew-meta-note">Play a studio trailer or promotional video to see your recently viewed content here.</p>';
        }
    }

    function todayIso() {
        const now = new Date();
        const y = now.getFullYear();
        const m = String(now.getMonth() + 1).padStart(2, '0');
        const d = String(now.getDate()).padStart(2, '0');
        return `${y}-${m}-${d}`;
    }

    function isSubscriptionActive(sub) {
        if (!sub || String(sub.status || '').toUpperCase() !== 'ACTIVE') return false;
        const end = String(sub.endDate || '').slice(0, 10);
        if (!end) return false;
        return end >= todayIso();
    }

    const DL_DB_NAME = 'ew_inapp_downloads_db';
    const DL_STORE = 'movies';

    function openDownloadsDb() {
        return new Promise((resolve, reject) => {
            if (!window.indexedDB) {
                reject(new Error('In-app offline storage is not supported in this browser.'));
                return;
            }
            const req = indexedDB.open(DL_DB_NAME, 1);
            req.onupgradeneeded = () => {
                const db = req.result;
                if (!db.objectStoreNames.contains(DL_STORE)) {
                    db.createObjectStore(DL_STORE, { keyPath: 'storageKey' });
                }
            };
            req.onsuccess = () => resolve(req.result);
            req.onerror = () => reject(req.error || new Error('Failed to open in-app downloads storage.'));
        });
    }

    function dlStorageKey(movieId) {
        const uid = state.profile?.id || 'guest';
        return `${uid}::${Number(movieId)}`;
    }

    async function getAllDownloadsForUser() {
        const db = await openDownloadsDb();
        const uid = String(state.profile?.id || 'guest');
        return new Promise((resolve, reject) => {
            const tx = db.transaction(DL_STORE, 'readonly');
            const store = tx.objectStore(DL_STORE);
            const req = store.getAll();
            req.onsuccess = () => {
                const rows = (req.result || []).filter((r) => String(r.userId || 'guest') === uid);
                resolve(rows);
            };
            req.onerror = () => reject(req.error);
        });
    }

    async function putDownloadRecord(record) {
        const db = await openDownloadsDb();
        return new Promise((resolve, reject) => {
            const tx = db.transaction(DL_STORE, 'readwrite');
            tx.objectStore(DL_STORE).put(record);
            tx.oncomplete = () => resolve(record);
            tx.onerror = () => reject(tx.error);
        });
    }

    async function deleteDownloadRecord(movieId) {
        const db = await openDownloadsDb();
        const key = dlStorageKey(movieId);
        return new Promise((resolve, reject) => {
            const tx = db.transaction(DL_STORE, 'readwrite');
            tx.objectStore(DL_STORE).delete(key);
            tx.oncomplete = () => resolve();
            tx.onerror = () => reject(tx.error);
        });
    }

    async function syncInAppDownloadsWithSubscription() {
        try {
            const rows = await getAllDownloadsForUser();
            const subValid = isSubscriptionActive(state.subscription);
            const today = todayIso();
            const activeMap = {};
            let expiredCount = 0;

            for (const row of rows) {
                const rowExpired = !subValid || !row.expiresAt || String(row.expiresAt).slice(0, 10) < today;
                if (rowExpired) {
                    await deleteDownloadRecord(row.movieId);
                    expiredCount++;
                } else {
                    activeMap[Number(row.movieId)] = row;
                }
            }
            state.downloadedMovies = activeMap;
            if (expiredCount > 0) {
                showToast(`${expiredCount} downloaded ${expiredCount === 1 ? 'movie has' : 'movies have'} expired with your subscription.`);
            }
        } catch (_) {
            state.downloadedMovies = {};
        }
    }

    function getDownloadsUsedCount() {
        const subId = state.subscription?.id ? Number(state.subscription.id) : null;
        const offlineSameSub = Object.values(state.downloadedMovies || {}).filter((dl) => (
            !subId || !dl?.subscriptionId || Number(dl.subscriptionId) === subId
        )).length;
        return Math.max(Number(state.downloadsUsed || 0), offlineSameSub);
    }

    function confirmMovieDownload(movie, ent, usedCount) {
        return new Promise((resolve) => {
            let settled = false;
            const backdropEl = document.getElementById('user-modal-backdrop');
            const closeEl = document.getElementById('user-modal-close');
            const cleanup = () => {
                backdropEl?.removeEventListener('click', onDismiss);
                closeEl?.removeEventListener('click', onDismiss);
                document.removeEventListener('keydown', onKey);
            };
            const settle = (val) => {
                if (settled) return;
                settled = true;
                cleanup();
                closeModal();
                resolve(val);
            };
            const onDismiss = (ev) => {
                if (ev.currentTarget === backdropEl && ev.target !== backdropEl) return;
                settle(false);
            };
            const onKey = (ev) => {
                if (ev.key === 'Escape') settle(false);
            };
            const isUnlimited = ent.downloadLimit === Infinity;
            const remainingAfter = isUnlimited ? 'Unlimited' : Math.max(0, ent.downloadLimit - (usedCount + 1));
            const usageValue = isUnlimited
                ? `${usedCount} downloaded (Unlimited)`
                : `${usedCount} / ${ent.downloadLimitLabel} downloads used`;
            const remainingValue = isUnlimited
                ? 'Unlimited remaining'
                : `${remainingAfter} of ${ent.downloadLimitLabel} remaining`;
            const metaLine = [movie.studio, movie.genre || movie.format, ent.streamQuality].filter(Boolean).join(' • ');
            openModal(
                'Confirm Movie Download',
                `<div id="ew-dl-confirm-card" style="display:grid;gap:14px;">
                    <div style="display:grid;gap:4px;">
                        <div style="font-size:15px;font-weight:700;color:#0f172a;line-height:1.35;">${esc(movie.title)}</div>
                        ${metaLine ? `<div style="font-size:12.5px;color:#64748b;">${esc(metaLine)}</div>` : ''}
                        <p style="margin:6px 0 0;font-size:13.5px;color:#334155;line-height:1.5;">Do you want to save this movie for offline in-app playback inside Entertainment World?</p>
                    </div>
                    <div style="background:#f8fafc;border:1px solid #cbd5e1;border-left:4px solid #0284c7;border-radius:14px;padding:14px 16px;display:grid;gap:10px;">
                        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;padding-bottom:8px;border-bottom:1px solid #e2e8f0;">
                            <span style="font-weight:700;font-size:13.5px;color:#0f172a;">Download Quota Notice</span>
                            <span style="font-size:11.5px;font-weight:700;padding:3px 10px;border-radius:999px;background:#e0f2fe;color:#0369a1;border:1px solid #bae6fd;">${esc(ent.planName)}</span>
                        </div>
                        <div style="display:grid;gap:8px;font-size:13px;line-height:1.45;">
                            <div style="display:flex;justify-content:space-between;align-items:baseline;gap:12px;flex-wrap:wrap;">
                                <span style="color:#64748b;font-weight:600;">Current Usage</span>
                                <span style="color:#0f172a;font-weight:700;">${esc(usageValue)}</span>
                            </div>
                            <div style="display:flex;justify-content:space-between;align-items:baseline;gap:12px;flex-wrap:wrap;">
                                <span style="color:#64748b;font-weight:600;">After This Download</span>
                                <span style="color:#0369a1;font-weight:700;">${esc(remainingValue)}</span>
                            </div>
                            <div style="display:flex;justify-content:space-between;align-items:baseline;gap:12px;flex-wrap:wrap;">
                                <span style="color:#64748b;font-weight:600;">Quota Impact</span>
                                <span style="color:#0f172a;font-weight:600;">Counts as 1 download under your plan</span>
                            </div>
                        </div>
                        <div style="font-size:12.5px;color:#475569;background:#ffffff;border:1px solid #e2e8f0;border-radius:10px;padding:9px 11px;line-height:1.45;">
                            <strong style="color:#0f172a;display:inline;">Note:</strong> Once downloaded, this movie stays counted as <strong style="color:#0f172a;display:inline;">1</strong> used download even if you remove it later.
                        </div>
                    </div>
                    <div style="display:flex;justify-content:flex-end;gap:10px;padding-top:2px;">
                        <button type="button" id="confirm-dl-cancel-btn" class="ew-btn ew-btn-outline">Cancel</button>
                        <button type="button" id="confirm-dl-yes-btn" class="ew-btn ew-btn-primary">Yes, Download</button>
                    </div>
                </div>`
            );
            document.getElementById('confirm-dl-yes-btn')?.addEventListener('click', () => settle(true));
            document.getElementById('confirm-dl-cancel-btn')?.addEventListener('click', () => settle(false));
            backdropEl?.addEventListener('click', onDismiss);
            closeEl?.addEventListener('click', onDismiss);
            document.addEventListener('keydown', onKey);
        });
    }

    function buildBookMyShowUrl(movieTitle, city, explicitUrl) {
        const direct = String(explicitUrl || '').trim();
        if (/^https?:\/\/([^/]+\.)?bookmyshow\.com/i.test(direct)) return direct;
        const raw = String(movieTitle || '').trim();
        const clean = raw.replace(/\s*[—–-]\s*(official\s*)?(trailer|teaser|promo|poster|first\s*look|casting\s*call|release\s*date).*$/i, '').trim() || raw;
        if (!clean) return 'https://in.bookmyshow.com/';
        const cityStr = String(city || '').trim();
        return `https://www.google.com/search?q=${encodeURIComponent(`site:in.bookmyshow.com "${clean}"${cityStr ? ' ' + cityStr : ''} movie tickets`)}`;
    }

    function movieCardHtml(m, opts = {}) {
        const saved = isSaved('USER_WISHLIST_MOVIE', m.id);
        const dl = state.downloadedMovies[Number(m.id)];
        const avg = Number(m.avgRating || 0).toFixed(1);
        const rCount = Number(m.ratingCount || 0);
        const cCount = Number(m.commentCount || 0);
        const wishBtnLabel = opts.inWishlist ? 'Remove' : (saved ? 'In Wishlist ✓' : 'Add to Wishlist');
        return `
            <article class="ew-panel">
                <div class="ew-media-thumb" style="background:linear-gradient(135deg,#0f172a,#312e81); ${m.thumbUrl ? `background-image:linear-gradient(180deg,rgba(15,23,42,0.35),rgba(15,23,42,0.88)),url('${esc(m.thumbUrl)}');background-size:cover;background-position:center;` : ''}">
                    <span class="ew-media-pill">${esc(m.genre || 'Showreel')}${m.format && m.format !== m.genre ? ' · ' + esc(m.format) : ''}</span>
                    <strong>${esc(m.title)}</strong>
                </div>
                <p class="ew-meta-note">${m.studio ? `<button type="button" class="ew-link-btn" data-filter-studio="${esc(m.studio)}" style="font-weight:700;" title="Filter by this studio">${esc(m.studio)}</button>` : esc(m.studio)} ${m.releaseLabel ? '• ' + esc(m.releaseLabel) : ''}</p>
                <div style="display:flex; gap:10px; align-items:center; font-size:12px; margin-top:4px; color:#b45309; font-weight:700;">
                    <span>★ ${avg} (${rCount} ${rCount === 1 ? 'rating' : 'ratings'})</span>
                    <span style="color:#475569;">💬 ${cCount} ${cCount === 1 ? 'comment' : 'comments'}</span>
                </div>
                ${dl ? `<p class="ew-meta-note" style="color:#059669;font-weight:700;margin-top:6px;">✓ Saved inside website • Expires ${esc(dl.expiresAt)}</p>` : ''}
                <p style="font-size:13px; margin-top:8px;">${esc(m.desc || '')}</p>
                <div class="ew-card-actions">
                    ${getPlanEntitlements().isFree && moviePromoKind(m) === null
                        ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-goto-view="subscription">🔒 Upgrade to Watch</button>`
                        : `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-play-movie="${m.id}">Watch</button>`}
                    ${getPlanEntitlements().isFree ? '' : (dl
                        ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-play-downloaded="${m.id}" style="border-color:#059669;color:#059669;">Play In-App Download</button>
                           <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-remove-download="${m.id}">Remove</button>`
                        : `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-download-movie="${m.id}">⬇ Download</button>`)}
                    ${m.companyId && m.movieId ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-rate-movie="${m.id}">★ Rate &amp; Comment</button>` : ''}
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-toggle-save="USER_WISHLIST_MOVIE" data-id="${m.id}" data-title="${esc(m.title)}" data-sub="${esc(m.studio)}">${wishBtnLabel}</button>
                </div>
            </article>`;
    }

    function getRelatedMovies(movie, limit = 4) {
        if (!movie || !Array.isArray(state.movies)) return [];
        const targetId = Number(movie.id);
        const norm = (v) => String(v || '').trim().toLowerCase();
        const tokenize = (v) => norm(v).split(/[^a-z0-9]+/).filter((w) => w.length >= 3);

        const mGenre = norm(movie.genre);
        const mFormat = norm(movie.format);
        const mKind = norm(movie.kind);
        const mLang = norm(movie.language);
        const mStudio = norm(movie.studio);
        const mGenreTokens = new Set(tokenize(mGenre));
        const mTextTokens = new Set(tokenize(`${movie.title || ''} ${movie.desc || ''}`).filter((w) => w.length >= 4));

        const isFree = getPlanEntitlements().isFree;
        return state.movies
            .filter((x) => Number(x.id) !== targetId && (!isFree || moviePromoKind(x) !== null))
            .map((x) => {
                let score = 0;
                const xGenre = norm(x.genre);
                const xFormat = norm(x.format);
                const xKind = norm(x.kind);
                const xLang = norm(x.language);
                const xStudio = norm(x.studio);

                if (mGenre && xGenre) {
                    if (mGenre === xGenre) score += 6;
                    else {
                        const overlap = tokenize(xGenre).filter((t) => mGenreTokens.has(t)).length;
                        score += Math.min(4, overlap * 3);
                    }
                }
                if (mFormat && xFormat && mFormat === xFormat) score += 3;
                else if (mKind && xKind && mKind === xKind) score += 2;

                if (mLang && xLang && mLang !== 'multi-lingual' && mLang === xLang) score += 3;
                if ((movie.companyId && x.companyId && Number(movie.companyId) === Number(x.companyId)) || (mStudio && xStudio && mStudio === xStudio)) {
                    score += 2;
                }

                const xTextTokens = tokenize(`${x.title || ''} ${x.desc || ''}`);
                const textMatches = xTextTokens.filter((t) => mTextTokens.has(t)).length;
                score += Math.min(3, textMatches);

                return { item: x, score };
            })
            .sort((a, b) => (
                b.score - a.score
                || Number(b.item.avgRating || 0) - Number(a.item.avgRating || 0)
                || Number(b.item.ratingCount || 0) - Number(a.item.ratingCount || 0)
            ))
            .slice(0, limit)
            .map((entry) => entry.item);
    }

    function relatedMovieMiniCardHtml(m) {
        const avg = Number(m.avgRating || 0).toFixed(1);
        return `
            <div style="display:flex;flex-direction:column;justify-content:space-between;gap:8px;padding:10px;border:1px solid #e2e8f0;border-radius:10px;background:#f8fafc;">
                <div>
                    <div style="height:76px;border-radius:8px;margin-bottom:8px;display:flex;align-items:flex-end;padding:6px 8px;color:#fff;font-size:12px;font-weight:700;background:linear-gradient(135deg,#0f172a,#312e81);${m.thumbUrl ? `background-image:linear-gradient(180deg,rgba(15,23,42,0.25),rgba(15,23,42,0.88)),url('${esc(m.thumbUrl)}');background-size:cover;background-position:center;` : ''}">
                        <span style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(m.title)}</span>
                    </div>
                    <div style="font-size:12px;color:#475569;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(m.studio || 'Studio')}</div>
                    <div style="font-size:11px;color:#64748b;margin-top:2px;">${esc(m.genre || m.format || 'Movie')} · <span style="color:#b45309;font-weight:700;">★ ${avg}</span></div>
                </div>
                <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-play-movie="${m.id}" style="width:100%;">Watch</button>
            </div>`;
    }

    function watchProgressKey() {
        return `ew_watch_progress_${state.profile?.id || 'guest'}`;
    }

    function loadWatchProgressMap() {
        try {
            return JSON.parse(localStorage.getItem(watchProgressKey()) || '{}') || {};
        } catch (_) {
            return {};
        }
    }

    function saveMovieWatchProgress(movieId, currentTime, duration) {
        const map = loadWatchProgressMap();
        if (!currentTime || currentTime < 5 || (duration && currentTime >= duration - 3)) {
            delete map[String(movieId)];
        } else {
            map[String(movieId)] = {
                currentTime: Math.floor(currentTime),
                duration: Math.floor(duration || 0),
                updatedAt: new Date().toISOString()
            };
        }
        try { localStorage.setItem(watchProgressKey(), JSON.stringify(map)); } catch (_) {}
    }

    function renderMovies() {
        const q = ($('#movie-search-input')?.value || '').trim().toLowerCase();
        const genre = ($('#movie-genre-filter')?.value || '').trim().toLowerCase();
        const lang = ($('#movie-language-filter')?.value || '').trim().toLowerCase();
        const kindTab = state.tabs.movie;
        const progressMap = loadWatchProgressMap();
        let filtered = state.movies.filter((m) => {
            if (kindTab === 'trailers' && m.kind !== 'trailer') return false;
            if (kindTab === 'series') {
                const hay = `${m.format || ''} ${m.genre || ''} ${m.title || ''}`.toLowerCase();
                if (!/(series|short|showreel|episode|reel)/i.test(hay)) return false;
            }
            if (kindTab === 'history' && !state.recentMovieIds.includes(Number(m.id))) return false;
            if (kindTab === 'continue' && !(Number(progressMap[String(m.id)]?.currentTime || 0) >= 5)) return false;
            if (kindTab === 'downloads' && !state.downloadedMovies[Number(m.id)]) return false;
            if (genre && !`${m.genre || ''} ${m.format || ''} ${m.desc || ''}`.toLowerCase().includes(genre)) return false;
            if (lang && !`${m.language || ''} ${m.releaseLabel || ''} ${m.desc || ''}`.toLowerCase().includes(lang)) return false;
            if (q && ![m.title, m.studio, m.genre, m.format, m.language, m.desc].join(' ').toLowerCase().includes(q)) return false;
            return true;
        });
        if (kindTab === 'top-rated') {
            filtered = [...filtered].sort((a, b) => Number(b.avgRating || 0) - Number(a.avgRating || 0) || Number(b.ratingCount || 0) - Number(a.ratingCount || 0));
        } else if (kindTab === 'most-watched') {
            filtered = [...filtered].sort((a, b) => Number(b.viewsCount || 0) - Number(a.viewsCount || 0) || Number(b.ratingCount || 0) - Number(a.ratingCount || 0));
        } else if (kindTab === 'recent-releases') {
            filtered = [...filtered].sort((a, b) => (tsMillis(b.createdAt) - tsMillis(a.createdAt)) || (Number(b.id || 0) - Number(a.id || 0)));
        }
        const grid = $('#movies-grid');
        if (grid) {
            grid.innerHTML = filtered.length
                ? filtered.map(movieCardHtml).join('')
                : '<p class="ew-meta-note">No movies or reels match your search criteria yet.</p>';
        }

        const relSection = $('#movies-related-section');
        const relGrid = $('#movies-related-grid');
        const relHeading = $('#movies-related-heading');
        if (relSection && relGrid) {
            const anchorId = state.lastWatchedMovieId || state.recentMovieIds[0];
            const anchorMovie = anchorId ? state.movies.find((x) => Number(x.id) === Number(anchorId)) : null;
            const related = anchorMovie ? getRelatedMovies(anchorMovie, 4) : [];
            if (anchorMovie && related.length) {
                if (relHeading) relHeading.textContent = `Related to "${anchorMovie.title}"`;
                relGrid.innerHTML = related.map(movieCardHtml).join('');
                relSection.hidden = false;
            } else {
                relSection.hidden = true;
                relGrid.innerHTML = '';
            }
        }
    }

    function moviePromoKind(m) {
        const text = `${m.kind || ''} ${m.format || ''} ${m.genre || ''} ${m.title || ''} ${m.desc || ''}`.toLowerCase();
        if (/\b(trailer|teaser|first look|glimpse)\b/.test(text) || m.kind === 'trailer') return 'trailers';
        if (/\b(showreel)\b/.test(text)) return 'showreels';
        if (/\b(promo|promotional|reel|ad film|commercial|music video|behind the scenes|bts)\b/.test(text)) return 'promos';
        return null;
    }

    const bmsStatusCache = new Map();
    const bmsIntimatedMovies = new Set();
    const BMS_AVAILABLE_TTL_MS = 5 * 60 * 1000;
    const BMS_RETRY_TTL_MS = 45 * 1000;
    let bmsCheckInFlight = false;

    function getCachedBmsEntry(cacheKey) {
        const entry = bmsStatusCache.get(cacheKey);
        if (!entry || !entry.res) return null;
        const status = String(entry.res.status || 'NOT_AVAILABLE').toUpperCase();
        const ttl = status === 'AVAILABLE' ? BMS_AVAILABLE_TTL_MS : BMS_RETRY_TTL_MS;
        if (Date.now() - Number(entry.checkedAt || 0) > ttl) {
            return null;
        }
        return entry.res;
    }

    function applyBmsButtonState(btn, res) {
        if (!btn) return;
        const status = String(res?.status || 'NOT_AVAILABLE').toUpperCase();
        btn.dataset.bmsState = status;
        if (status === 'AVAILABLE') {
            btn.style.background = '#16a34a';
            btn.style.borderColor = '#16a34a';
            btn.style.color = '#ffffff';
            btn.style.fontWeight = '700';
            btn.textContent = '🎟️ Tickets Available (BookMyShow)';
        } else if (status === 'NOT_AVAILABLE') {
            btn.style.background = '#dc2626';
            btn.style.borderColor = '#dc2626';
            btn.style.color = '#ffffff';
            btn.style.fontWeight = '700';
            btn.textContent = '🎟️ Not Released (BookMyShow)';
        } else {
            btn.style.background = '#b45309';
            btn.style.borderColor = '#b45309';
            btn.style.color = '#ffffff';
            btn.style.fontWeight = '700';
            btn.textContent = '🎟️ Check BookMyShow';
        }
    }

    async function checkTrailerBookMyShowButtons(opts = {}) {
        const btns = Array.from(document.querySelectorAll('#movie-promotions-grid [data-bms-check]'));
        if (!btns.length) return;
        const forceUnready = Boolean(opts?.forceUnready);
        if (bmsCheckInFlight) return;
        bmsCheckInFlight = true;
        const releasedNames = [];
        try {
            for (const btn of btns) {
                const title = btn.dataset.bmsTitle || '';
                const city = btn.dataset.bmsCity || '';
                const explicitUrl = btn.dataset.bmsUrl || '';
                const cacheKey = `${title}|${city}|${explicitUrl}`;
                const existingEntry = bmsStatusCache.get(cacheKey);
                const prevStatus = String(existingEntry?.res?.status || btn.dataset.bmsState || '').toUpperCase();
                let res = getCachedBmsEntry(cacheKey);
                if (res && forceUnready && String(res.status || '').toUpperCase() !== 'AVAILABLE') {
                    res = null;
                }
                if (!res && existingEntry?.res) {
                    applyBmsButtonState(btn, existingEntry.res);
                }
                if (!res) {
                    try {
                        const qs = new URLSearchParams({ title, city, explicitUrl, t: String(Date.now()) });
                        res = await api(`/api/public/bookmyshow/check?${qs.toString()}`);
                        if (res && String(res.status || '').toUpperCase() !== 'UNVERIFIED') {
                            bmsStatusCache.set(cacheKey, { res, checkedAt: Date.now() });
                        } else {
                            bmsStatusCache.delete(cacheKey);
                        }
                    } catch (_) {
                        res = { status: 'UNVERIFIED', movieTitle: title };
                    }
                }
                applyBmsButtonState(btn, res);
                const nextStatus = String(res?.status || '').toUpperCase();
                if (nextStatus === 'AVAILABLE') {
                    const mName = res.movieTitle || title;
                    if (mName && (!bmsIntimatedMovies.has(mName.toLowerCase()) || (prevStatus && prevStatus !== 'AVAILABLE'))) {
                        bmsIntimatedMovies.add(mName.toLowerCase());
                        releasedNames.push(mName);
                    }
                }
            }
            if (releasedNames.length) {
                showToast(`🎟️ Movie tickets released on BookMyShow: ${releasedNames.join(', ')}!`);
            }
        } finally {
            bmsCheckInFlight = false;
        }
    }

    function renderMoviePromotions() {
        const promoItems = state.movies.filter((m) => moviePromoKind(m) !== null);
        const studioSelect = $('#movie-promo-studio-filter');
        if (studioSelect) {
            const prevStudio = studioSelect.value;
            const studios = [...new Set(promoItems.map((m) => String(m.studio || '').trim()).filter(Boolean))].sort((a, b) => a.localeCompare(b));
            studioSelect.innerHTML = '<option value="">All Production Studios</option>'
                + studios.map((s) => `<option value="${esc(s)}">${esc(s)}</option>`).join('');
            if (studios.includes(prevStudio)) studioSelect.value = prevStudio;
        }

        const tab = state.tabs.moviePromo;
        const q = ($('#movie-promo-search-input')?.value || '').trim().toLowerCase();
        const studioFilter = ($('#movie-promo-studio-filter')?.value || '').trim().toLowerCase();

        const filtered = promoItems.filter((m) => {
            const pKind = moviePromoKind(m);
            if (tab !== 'all' && pKind !== tab) return false;
            if (studioFilter && String(m.studio || '').trim().toLowerCase() !== studioFilter) return false;
            if (q && ![m.title, m.studio, m.genre, m.format, m.language, m.desc].join(' ').toLowerCase().includes(q)) return false;
            return true;
        });

        const grid = $('#movie-promotions-grid');
        if (grid) {
            grid.innerHTML = filtered.length
                ? filtered.map((m) => movieCardHtml(m)).join('')
                : '<p class="ew-meta-note">No trailers or promotional videos uploaded by casting production companies match your filter yet.</p>';
        }
    }

    function renderDownloadedMovies() {
        const banner = $('#downloaded-movies-banner');
        const grid = $('#downloaded-movies-grid');
        if (!grid) return;

        const allDownloads = Object.values(state.downloadedMovies || {}).sort((a, b) => String(b.downloadedAt || '').localeCompare(String(a.downloadedAt || '')));
        if (banner) {
            const active = state.subscription;
            const ent = getPlanEntitlements();
            const usedCount = getDownloadsUsedCount();
            banner.innerHTML = active
                ? `<div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
                       <span><strong>${usedCount} / ${esc(ent.downloadLimitLabel)}</strong> downloads used (removed downloads remain counted) • <strong>${allDownloads.length}</strong> saved offline • Plan: <strong>${esc(ent.planName)}</strong></span>
                       <span class="ew-meta-note">Valid until <strong>${esc(String(active.endDate || '').slice(0, 10))}</strong> (downloads expire automatically after this date)</span>
                   </div>`
                : '<span class="ew-meta-note">No active subscription.</span>';
        }

        const q = ($('#downloaded-movies-search')?.value || '').trim().toLowerCase();
        const filtered = allDownloads.filter((dl) => (
            !q || [dl.title, dl.studio, dl.genre, dl.format, dl.desc].join(' ').toLowerCase().includes(q)
        ));

        if (!filtered.length) {
            grid.innerHTML = `
                <div class="ew-panel">
                    <p class="ew-meta-note" style="margin:0 0 10px;">${allDownloads.length ? 'No downloaded movies match your search.' : 'You have not downloaded any movies yet. Open Movies & Streaming and click ⬇ Download on any title to save it inside the website.'}</p>
                    <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-goto-movies="1">Browse Movies &amp; Streaming</button>
                </div>`;
            return;
        }

        grid.innerHTML = filtered.map((dl) => `
            <article class="ew-panel">
                <div class="ew-media-thumb" style="background:linear-gradient(135deg,#0f172a,#312e81); ${dl.thumbUrl ? `background-image:linear-gradient(180deg,rgba(15,23,42,0.35),rgba(15,23,42,0.88)),url('${esc(dl.thumbUrl)}');background-size:cover;background-position:center;` : ''}">
                    <span class="ew-media-pill">${esc(dl.genre || dl.format || 'Movie')}</span>
                    <strong>${esc(dl.title)}</strong>
                </div>
                <p class="ew-meta-note">${esc(dl.studio || 'Studio')}</p>
                <p class="ew-meta-note" style="color:#059669;font-weight:700;margin-top:6px;">✓ Saved inside website • Expires ${esc(dl.expiresAt)}</p>
                <p style="font-size:13px; margin-top:8px;">${esc(dl.desc || '')}</p>
                <div class="ew-card-actions">
                    <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-play-downloaded="${dl.movieId}">Play In-App Download</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-remove-download="${dl.movieId}">Remove</button>
                </div>
            </article>`).join('');
    }

    function buildInlineBrandVideoHtml(rawUrl) {
        const url = String(rawUrl || '').trim();
        if (!url) return '';
        const yt = url.match(/(?:youtube\.com\/(?:watch\?v=|embed\/|shorts\/)|youtu\.be\/)([A-Za-z0-9_-]{6,})/i);
        if (yt) return `<iframe src="https://www.youtube.com/embed/${yt[1]}" title="Brand Promotional Video" allowfullscreen style="width:100%;aspect-ratio:16/9;border:0;border-radius:10px;background:#000;margin-top:8px;"></iframe>`;
        const vm = url.match(/vimeo\.com\/(?:video\/)?(\d+)/i);
        if (vm) return `<iframe src="https://player.vimeo.com/video/${vm[1]}" title="Brand Promotional Video" allowfullscreen style="width:100%;aspect-ratio:16/9;border:0;border-radius:10px;background:#000;margin-top:8px;"></iframe>`;
        return `<video controls preload="metadata" style="width:100%;max-height:240px;border-radius:10px;background:#000;margin-top:8px;" src="${esc(url)}"></video>`;
    }

    function safePurchaseUrl(raw) {
        const s = String(raw || '').trim();
        return /^https?:\/\//i.test(s) ? s : '';
    }

    function matchesPromoAvailability(item, filterVal) {
        if (!filterVal || filterVal === 'ALL') return true;
        const av = String(item?.availabilityType || 'NONE').toUpperCase();
        if (filterVal === 'ONLINE') return av === 'ONLINE' || av === 'BOTH';
        if (filterVal === 'OFFLINE') return av === 'OFFLINE' || av === 'BOTH';
        return av === filterVal;
    }

    function buildWhereToBuyHtml(item, opts = {}) {
        const av = String(item?.availabilityType || 'NONE').toUpperCase();
        const onlineUrl = safePurchaseUrl(item?.onlineProductUrl);
        const offlineUrl = safePurchaseUrl(item?.offlineLocationUrl);
        const storeAddr = String(item?.offlineStoreAddress || '').trim();
        const hasOnline = (av === 'ONLINE' || av === 'BOTH') && Boolean(onlineUrl);
        const hasOffline = (av === 'OFFLINE' || av === 'BOTH') && Boolean(offlineUrl);
        if (!hasOnline && !hasOffline && av === 'NONE') return '';

        const badges = [];
        if (av === 'ONLINE' || av === 'BOTH') {
            badges.push(`<span style="display:inline-flex;align-items:center;gap:4px;padding:3px 9px;border-radius:999px;font-size:11px;font-weight:700;background:#dbeafe;color:#1d4ed8;">🛒 Online Available</span>`);
        }
        if (av === 'OFFLINE' || av === 'BOTH') {
            badges.push(`<span style="display:inline-flex;align-items:center;gap:4px;padding:3px 9px;border-radius:999px;font-size:11px;font-weight:700;background:#fef3c7;color:#b45309;">📍 Offline Store</span>`);
        }

        const actions = [];
        if (hasOnline) {
            actions.push(`<a href="${esc(onlineUrl)}" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-primary ew-btn-sm" style="text-decoration:none;">🛒 Buy Online ↗</a>`);
        }
        if (hasOffline) {
            actions.push(`<a href="${esc(offlineUrl)}" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-outline ew-btn-sm" style="text-decoration:none;">📍 Store Location ↗</a>`);
        }

        const pad = opts.modal ? '10px 12px' : '8px 10px';
        return `
            <div style="margin-top:8px;padding:${pad};border-radius:10px;background:#f8fafc;border:1px solid #e2e8f0;display:grid;gap:6px;">
                <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;">
                    <span style="font-size:11.5px;font-weight:700;color:#475569;">Where to Buy:</span>
                    ${badges.join('')}
                </div>
                ${storeAddr ? `<div class="ew-meta-note" style="margin:0;">📍 Store: <strong>${esc(storeAddr)}</strong></div>` : ''}
                ${actions.length ? `<div style="display:flex;gap:8px;flex-wrap:wrap;">${actions.join('')}</div>` : ''}
            </div>`;
    }

    function renderPromotions() {
        const tab = (!state.tabs.promo || state.tabs.promo === 'all') ? 'videos' : state.tabs.promo;
        const grid = $('#promotions-grid');
        if (!grid) return;
        const availFilter = ($('#promo-availability-filter')?.value || 'ALL').toUpperCase();
        const ent = getPlanEntitlements();

        if (tab === 'videos') {
            const availVideos = state.brandVideos.filter((v) => matchesPromoAvailability(v, availFilter));
            const promoPostVideos = state.promotions.filter((p) => Boolean(p.videoUrl) && matchesPromoAvailability(p, availFilter));
            const followedVids = availVideos.filter((v) => window.EWBrandFollow?.isFollowing(v.brand_email));
            const otherVids = availVideos.filter((v) => !window.EWBrandFollow?.isFollowing(v.brand_email));
            let html = '';
            if (followedVids.length) {
                html += `<div style="grid-column:1/-1;"><h3 style="margin:0 0 8px;color:#be123c;">★ From Brands You Follow (${followedVids.length})</h3></div>` + followedVids.map(brandVideoCardHtml).join('');
            }
            if (otherVids.length || promoPostVideos.length) {
                if (followedVids.length) html += `<div style="grid-column:1/-1;margin-top:10px;"><h3 style="margin:0 0 8px;">More Brand Promotional Videos</h3></div>`;
                html += otherVids.map(brandVideoCardHtml).join('') + promoPostVideos.map((p) => promoCardHtml(p, { inWishlist: false })).join('');
            }
            grid.innerHTML = html || '<p class="ew-meta-note">No brand promotional videos match this filter yet.</p>';
            return;
        }

        const followedBrandIds = new Set(state.savedItems.filter((s) => s.itemType === 'USER_FOLLOW_BRAND').map((s) => Number(s.targetId)));
        const items = state.promotions.filter((p) => {
            if (!matchesPromoAvailability(p, availFilter)) return false;
            const followId = Number(p.brandId || p.id);
            if (tab === 'followed') return followedBrandIds.has(followId) || window.EWBrandFollow?.isFollowing(p.brandEmail || p.brand_email);
            if (tab === 'featured') return p.type === 'featured';
            if (tab === 'offers') return p.type === 'offer' || Boolean(p.offerCode);
            return true;
        });
        const promoCards = items.map((p) => promoCardHtml(p, { inWishlist: false }));
        const availVideos = state.brandVideos.filter((v) => matchesPromoAvailability(v, availFilter));
        const followedVideos = availVideos.filter((v) => window.EWBrandFollow?.isFollowing(v.brand_email));
        const combined = tab === 'followed'
            ? [...followedVideos.map(brandVideoCardHtml), ...promoCards]
            : promoCards;
        grid.innerHTML = combined.length ? combined.join('') : '<p class="ew-meta-note">No active brand promotion campaigns published yet.</p>';
    }

    function brandVideoCardHtml(v) {
        const brandId = Number(v.brandId || v.id);
        const saveId = Number(v.id);
        const saved = isSaved('USER_WISHLIST_PROMO', saveId);
        const following = isSaved('USER_FOLLOW_BRAND', brandId);
        const wishBtnLabel = saved ? 'In Wishlist ✓' : 'Add to Wishlist';
        const rCount = Number(v.ratingCount || 0);
        const cCount = Number(v.commentCount != null ? v.commentCount : rCount);
        const dlCount = Number(v.downloadCount || 0);
        const avg = Number(v.avgRating || 0).toFixed(1);
        return `
            <article class="ew-panel">
                <div class="ew-media-thumb" style="background:linear-gradient(135deg,#059669,#10b981); ${v.thumbUrl ? `background-image:linear-gradient(180deg,rgba(6,78,59,0.35),rgba(6,78,59,0.88)),url('${esc(v.thumbUrl)}');background-size:cover;background-position:center;` : ''}">
                    <span class="ew-media-pill">${esc(v.brandName || 'Brand Partner')} · ${esc(v.category || 'Promo Video')}</span>
                    <strong>${esc(v.title)}</strong>
                </div>
                <p class="ew-meta-note">${esc(v.brandName || 'Brand Partner')} • Promotional Video</p>
                <div style="display:flex; gap:10px; align-items:center; flex-wrap:wrap; font-size:12px; margin-top:4px; color:#b45309; font-weight:700;">
                    <span>★ ${avg} (${rCount} ${rCount === 1 ? 'rating' : 'ratings'})</span>
                    <span style="color:#475569;">💬 ${cCount} ${cCount === 1 ? 'comment' : 'comments'}</span>
                    ${dlCount > 0 ? `<span style="color:#047857;">⬇ ${dlCount}</span>` : ''}
                </div>
                <p style="font-size:13px; margin-top:8px;">${esc(v.description || '')}</p>
                ${buildWhereToBuyHtml(v)}
                ${buildInlineBrandVideoHtml(v.videoUrl)}
                <div class="ew-card-actions">
                    <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-play-brand-video="${esc(v.id)}">Watch</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-download-brand-video="${esc(v.id)}">⬇ Download</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-rate-brand-video="${esc(v.id)}">★ Rate &amp; Comment</button>
                    ${window.EWBrandFollow ? window.EWBrandFollow.renderFollowButton(v.brand_company_name || v.brandName || 'Brand', v.brand_email || '') : ''}
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-toggle-save="USER_WISHLIST_PROMO" data-id="${saveId}" data-title="${esc(v.title)}" data-sub="${esc(v.brandName || 'Brand')}">${wishBtnLabel}</button>
                </div>
            </article>`;
    }

    function getBrandPromoReviews(promoId) {
        try {
            const raw = localStorage.getItem(`ew_brand_promo_reviews_${promoId}`);
            const arr = raw ? JSON.parse(raw) : [];
            return Array.isArray(arr) ? arr : [];
        } catch (_) {
            return [];
        }
    }

    function promoCardHtml(p, opts = {}) {
        const saveTargetId = Number(p.saveId || p.id);
        const followTargetId = Number(p.brandId || p.id);
        const saved = isSaved('USER_WISHLIST_PROMO', saveTargetId);
        const following = isSaved('USER_FOLLOW_BRAND', followTargetId);
        const wishBtnLabel = opts.inWishlist ? 'Remove' : (saved ? 'In Wishlist ✓' : 'Add to Wishlist');
        const reviews = getBrandPromoReviews(p.id);
        const rCount = reviews.length;
        const avg = rCount
            ? (reviews.reduce((sum, r) => sum + Number(r.rating || 0), 0) / rCount).toFixed(1)
            : '0.0';
        return `
            <article class="ew-panel">
                <div class="ew-media-thumb" style="background:linear-gradient(135deg,#0f172a,#312e81); ${p.thumbUrl ? `background-image:linear-gradient(180deg,rgba(15,23,42,0.35),rgba(15,23,42,0.88)),url('${esc(p.thumbUrl)}');background-size:cover;background-position:center;` : ''}">
                    <span class="ew-media-pill">${esc(p.brand)}${p.productCategory ? ' · ' + esc(p.productCategory) : (p.videoUrl ? ' · Promo Video' : ' · Brand Promo')}</span>
                    <strong>${esc(p.title)}</strong>
                </div>
                <p class="ew-meta-note">${esc(p.brand)}${p.productCategory ? ` • ${esc(p.productCategory)}` : ''}${p.offerCode ? ` • Code: <strong>${esc(p.offerCode)}</strong>` : ''}${p.targetLocations ? ` • ${esc(p.targetLocations)}` : ''}</p>
                ${p.offerEndDate ? `<p class="ew-meta-note" style="color:#be123c;font-weight:700;margin-top:4px;">⏳ Offer valid until ${esc(p.offerEndDate)}</p>` : ''}
                <div style="display:flex; gap:10px; align-items:center; font-size:12px; margin-top:4px; color:#b45309; font-weight:700;">
                    <span>★ ${avg} (${rCount} ${rCount === 1 ? 'rating' : 'ratings'})</span>
                    <span style="color:#475569;">💬 ${rCount} ${rCount === 1 ? 'comment' : 'comments'}</span>
                </div>
                <p style="font-size:13px; margin-top:8px;">${esc(p.desc || '')}</p>
                ${buildWhereToBuyHtml(p)}
                <div class="ew-card-actions">
                    <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-view-brand-promo="${esc(p.id)}">${p.videoUrl ? 'Watch' : 'View Promo'}</button>
                    ${p.videoUrl ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-download-brand-promo="${esc(p.id)}">⬇ Download</button>` : ''}
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-rate-brand-promo="${esc(p.id)}">★ Rate &amp; Comment</button>
                    ${p.offerId ? `<button type="button" class="ew-btn ${p.alreadyClaimed ? 'ew-btn-outline' : 'ew-btn-primary'} ew-btn-sm" data-claim-brand-offer="${esc(p.offerId)}" ${p.alreadyClaimed ? 'disabled' : ''}>${p.alreadyClaimed ? 'Claimed ✓' : esc(p.ctaLabel || 'Claim Offer')}</button>` : ''}
                    ${p.offerCode ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-copy-offer="${esc(p.offerCode)}">Copy Code</button>` : ''}
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-toggle-save="USER_FOLLOW_BRAND" data-id="${followTargetId}" data-title="${esc(p.brand)}" data-sub="${esc(p.title)}">${following ? 'Following Brand' : 'Follow Brand'}</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-toggle-save="USER_WISHLIST_PROMO" data-id="${saveTargetId}" data-title="${esc(p.title)}" data-sub="${esc(p.brand)}">${wishBtnLabel}</button>
                </div>
            </article>`;
    }

    function companyLogoHtml(logoUrl, name, size = 40) {
        const initials = esc((name || 'EW').slice(0, 2).toUpperCase());
        if (logoUrl) {
            return `<img src="${esc(logoUrl)}" alt="${esc(name)}" style="width:${size}px;height:${size}px;border-radius:10px;object-fit:cover;flex-shrink:0;border:1px solid #e2e8f0;background:#fff;">`;
        }
        return `<span style="width:${size}px;height:${size}px;border-radius:10px;display:inline-flex;align-items:center;justify-content:center;font-weight:800;font-size:${Math.round(size * 0.36)}px;background:linear-gradient(135deg,#1e1b4b,#4338ca);color:#fff;flex-shrink:0;">${initials}</span>`;
    }

    function eventCardHtml(e, opts = {}) {
        const saved = isSaved('USER_WISHLIST_EVENT', e.id);
        const wishBtnLabel = opts.inWishlist ? 'Remove' : (saved ? 'In Wishlist ✓' : 'Add to Wishlist');
        const photos = Array.isArray(e.photos) && e.photos.length ? e.photos : (e.imageUrl ? [e.imageUrl] : []);
        const cover = photos[0] || e.imageUrl || '';
        const thumbStyle = cover
            ? `background:linear-gradient(180deg, rgba(15,23,42,0.18), rgba(15,23,42,0.78)), url('${esc(cover)}') center/cover no-repeat;`
            : `background:linear-gradient(135deg,#1e1b4b,#6366f1);`;
        const ent = getPlanEntitlements();
        const remPasses = Number(e.passesRemaining != null ? e.passesRemaining : (e.passTotalQuantity != null ? e.passTotalQuantity : 100));
        const vipReserved = Number(e.vipReserved || 0);
        const priorityOnly = Boolean(e.priorityOnlyWindow);
        const hasPriorityAccess = ent.isVip || ent.isPremium;
        const soldOut = remPasses <= 0;
        const priorityBadge = soldOut
            ? '<span style="display:inline-flex;align-items:center;padding:3px 9px;border-radius:999px;font-size:11px;font-weight:700;background:#fee2e2;color:#991b1b;">Sold Out</span>'
            : (priorityOnly
                ? `<span style="display:inline-flex;align-items:center;padding:3px 9px;border-radius:999px;font-size:11px;font-weight:700;background:#fef3c7;color:#92400e;">⚡ Priority Window Only (${remPasses} left)</span>`
                : (ent.isVip
                    ? '<span style="display:inline-flex;align-items:center;padding:3px 9px;border-radius:999px;font-size:11px;font-weight:700;background:#fef3c7;color:#92400e;">⚡ VIP Priority Access</span>'
                    : (ent.isPremium
                        ? '<span style="display:inline-flex;align-items:center;padding:3px 9px;border-radius:999px;font-size:11px;font-weight:700;background:#e0e7ff;color:#3730a3;">⚡ Early Access Priority</span>'
                        : '')));
        let bookBtnHtml = '';
        if (e.enquiryOnly) {
            bookBtnHtml = e.organizerId
                ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-enquire-mgr="${e.organizerId}">Send Enquiry</button>`
                : '';
        } else if (soldOut) {
            bookBtnHtml = '<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" disabled>Sold Out</button>';
        } else if (ent.isFree) {
            bookBtnHtml = '<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-goto-view="subscription">🔒 Upgrade Plan to Book</button>';
        } else if (priorityOnly && !hasPriorityAccess) {
            bookBtnHtml = '<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-goto-view="subscription">🔒 Priority Window — Upgrade</button>';
        } else {
            bookBtnHtml = `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-book-event="${e.id}">${hasPriorityAccess ? '⚡ Priority Book Event Pass' : 'Book Event Pass'}</button>`;
        }
        return `
            <article class="ew-panel" data-event-card="${e.id}" style="cursor:pointer;">
                <div class="ew-media-thumb" style="${thumbStyle}" title="Click to view company profile">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;width:100%;">
                        <span class="ew-media-pill">${esc(e.city || 'India')} • ${esc(e.date || '')}</span>
                        ${photos.length ? `<span class="ew-media-pill" style="cursor:pointer;" data-view-event-photos="${e.id}">📷 ${photos.length} Photo${photos.length > 1 ? 's' : ''}</span>` : ''}
                    </div>
                    <strong>${esc(e.title)}</strong>
                </div>
                <div style="display:flex;align-items:center;gap:10px;margin-top:8px;">
                    ${companyLogoHtml(e.logoUrl, e.organizer, 36)}
                    <p class="ew-meta-note" style="margin:0;">${esc(e.venue || '')} • Organized by <button type="button" class="ew-link-btn" data-view-event-company="${e.id}" style="font-weight:700;">${esc(e.organizer)}</button></p>
                </div>
                <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap;margin-top:8px;">
                    ${e.enquiryOnly
                        ? `<span style="display:inline-flex;align-items:center;padding:3px 9px;border-radius:999px;font-size:11px;font-weight:700;background:#dcfce7;color:#166534;">${esc(e.eventType || 'Event')} • ${esc(e.status || 'PUBLISHED')}</span>`
                        : priorityBadge}
                    ${e.enquiryOnly
                        ? `<span class="ew-meta-note" style="margin:0;">${esc(e.time || 'TBA')}</span>`
                        : `<span class="ew-meta-note" style="margin:0;">${remPasses} passes available${vipReserved > 0 ? ` (${vipReserved} VIP/Premium priority reserve)` : ''}</span>`}
                </div>
                <p style="font-size:13px; margin-top:6px;">${esc(e.desc || '')}</p>
                <div class="ew-card-actions">
                    ${bookBtnHtml}
                    ${e.mapLink ? `<a href="${esc(e.mapLink)}" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-outline ew-btn-sm" style="text-decoration:none;border-color:#0284c7;color:#0369a1;font-weight:700;">📍 GPS Location ↗</a>` : ''}
                    ${photos.length ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-view-event-photos="${e.id}">Photos (${photos.length})</button>` : ''}
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-view-event-company="${e.id}">Company Profile</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-toggle-save="USER_WISHLIST_EVENT" data-id="${e.id}" data-title="${esc(e.title)}" data-sub="${esc(e.city)}">${wishBtnLabel}</button>
                </div>
            </article>`;
    }

    function allEvents() {
        return state.events.length ? state.events : (state.organizerEvents || []);
    }

    function getEventPassQuota() {
        const ent = getPlanEntitlements();
        const limit = state.eventPassLimit != null ? Number(state.eventPassLimit) : ent.eventLimit;
        const used = state.bookings
            .filter((b) => b.bookingType === 'EVENT_PASS' && b.status !== 'CANCELLED_REFUNDED')
            .reduce((sum, b) => {
                const m = String(b.notes || '').match(/Guests:\s*(\d+)/i);
                return sum + (m ? Math.max(1, Number(m[1])) : 1);
            }, 0);
        return {
            tier: ent.tier,
            used,
            limit,
            remaining: Math.max(0, limit - used),
            priorityLevel: state.eventPriorityLevel || ent.eventPriorityLevel,
            priorityLabel: state.eventPriorityLabel || ent.eventPriorityLabel
        };
    }

    function renderEvents() {
        const tab = state.tabs.event;
        const grid = $('#events-grid');
        if (!grid) return;
        const quota = getEventPassQuota();
        let quotaBanner = document.getElementById('events-pass-quota-banner');
        if (!quotaBanner && grid.parentElement) {
            quotaBanner = document.createElement('div');
            quotaBanner.id = 'events-pass-quota-banner';
            quotaBanner.className = 'ew-panel';
            quotaBanner.style.marginBottom = '14px';
            grid.parentElement.insertBefore(quotaBanner, grid);
        }
        if (quotaBanner) {
            const pBadgeColor = quota.priorityLevel === 'VIP_PRIORITY'
                ? 'background:#fef3c7;color:#92400e;'
                : (quota.priorityLevel === 'EARLY_ACCESS'
                    ? 'background:#e0e7ff;color:#3730a3;'
                    : (quota.priorityLevel === 'LOCKED'
                        ? 'background:#fee2e2;color:#991b1b;'
                        : 'background:#f1f5f9;color:#334155;'));
            quotaBanner.innerHTML = `<div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
                <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap;">
                    <span>Event Passes Booked: <strong>${quota.used} / ${quota.limit}</strong></span>
                    <span style="display:inline-flex;align-items:center;padding:3px 10px;border-radius:999px;font-size:12px;font-weight:700;${pBadgeColor}">${esc(quota.priorityLabel)}</span>
                </div>
                <span class="ew-meta-note">Plan Limits: Standard (5) • Premium Early Access (10) • VIP Pro Priority (15)</span>
            </div>`;
        }
        if (tab === 'tickets') {
            const eventBookings = state.bookings.filter((b) => b.bookingType === 'EVENT_PASS');
            grid.innerHTML = eventBookings.length ? eventBookings.map((b) => {
                const gpsUrl = b.mapLink || allEvents().find((ev) => Number(ev.id) === Number(b.targetId))?.mapLink || '';
                return `
                <article class="ew-panel">
                    <h3>${esc(b.title)}</h3>
                    <p class="ew-meta-note">${esc(b.venueOrHost)} • ${esc(b.scheduledSlot)}</p>
                    <p style="margin-top:8px;">Ticket Pass: <strong>${esc(b.ticketCode || b.bookingCode)}</strong> • Status: <strong>${esc(b.status)}</strong></p>
                    ${gpsUrl ? `<div class="ew-card-actions"><a href="${esc(gpsUrl)}" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-outline ew-btn-sm" style="text-decoration:none;border-color:#0284c7;color:#0369a1;font-weight:700;">📍 GPS Location ↗</a></div>` : ''}
                </article>`;
            }).join('') : '<p class="ew-meta-note">No event pass bookings yet.</p>';
            return;
        }
        if (state.overviewError) {
            grid.innerHTML = `<p class="ew-meta-note" style="color:#b91c1c;font-weight:700;">Unable to load events: ${esc(state.overviewError)}</p>`;
            return;
        }
        const q = ($('#event-search-input')?.value || '').trim().toLowerCase();
        const showSection = document.getElementById('event-showcases-section');
        const showGrid = document.getElementById('event-showcases-grid');
        const filteredPosts = (state.eventPosts || []).filter((p) => !q || [p.title, p.description, p.city, p.organizerName].join(' ').toLowerCase().includes(q));
        if (showGrid) {
            showGrid.innerHTML = filteredPosts.length ? filteredPosts.map((p) => {
                const mediaSrc = p.mediaUrl || p.videoUrl || '';
                const isVid = Boolean(p.videoUrl) || /\.(mp4|webm|ogg|mov|m4v)(\?.*)?$/i.test(mediaSrc);
                const mediaHtml = mediaSrc
                    ? (isVid
                        ? `<video controls style="width:100%;max-height:190px;border-radius:10px;background:#000;margin-bottom:8px;" src="${esc(mediaSrc)}"></video>`
                        : `<img src="${esc(mediaSrc)}" alt="${esc(p.title)}" style="width:100%;height:170px;object-fit:cover;border-radius:10px;margin-bottom:8px;">`)
                    : '';
                return `
                    <article class="ew-panel">
                        ${mediaHtml}
                        <span class="ew-media-pill" style="margin-bottom:6px;display:inline-block;">${esc(p.postType || 'SHOWCASE')} ${p.city ? '• ' + esc(p.city) : ''}</span>
                        <h3>${esc(p.title)}</h3>
                        <p class="ew-meta-note">By ${esc(p.organizerName || 'Event Organizer')} ${p.eventDate ? '• ' + esc(p.eventDate) : ''}</p>
                        <p style="font-size:13px;margin-top:6px;">${esc(p.description || '')}</p>
                        <div class="ew-card-actions" style="margin-top:8px;">
                            <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-like-event-post="${p.id}">👍 Like (${Number(p.likesCount || 0)})</button>
                        </div>
                    </article>`;
            }).join('') : '<p class="ew-meta-note">No event showcase posts yet.</p>';
        }
        if (tab === 'showcases') {
            grid.style.display = 'none';
            if (showSection) showSection.style.display = '';
            return;
        }
        grid.style.display = '';
        if (showSection) showSection.style.display = tab === 'tickets' ? 'none' : '';

        const combinedEvents = state.events.length ? state.events : (state.organizerEvents || []);
        const todayStr = todayIso();
        const filtered = combinedEvents.filter((e) => {
            if (tab === 'upcoming' && e.date && String(e.date).slice(0, 10) < todayStr) return false;
            return !q || [e.title, e.city, e.venue, e.organizer, e.eventType].join(' ').toLowerCase().includes(q);
        });
        grid.innerHTML = filtered.length ? filtered.map(eventCardHtml).join('') : '<p class="ew-meta-note">No upcoming public events available yet.</p>';
    }

    function talentCardHtml(t, opts = {}) {
        const following = Boolean(t.following);
        const liked = Boolean(t.liked);
        const saved = isSaved('USER_WISHLIST_TALENT', t.id);
        const wishBtnLabel = opts.inWishlist ? 'Remove' : (saved ? 'In Wishlist ✓' : 'Add to Wishlist');
        const followersCount = Number(t.followersCount || 0);
        const likesCount = Number(t.likesCount || 0);
        const reelsCount = Array.isArray(t.videos) ? t.videos.length : Number(t.videosCount || 0);
        const avatar = t.photoUrl
            ? `<img src="${esc(t.photoUrl)}" alt="${esc(t.name)}" style="width:48px;height:48px;border-radius:50%;object-fit:cover;flex-shrink:0;border:1px solid #e2e8f0;">`
            : `<span style="width:48px;height:48px;border-radius:50%;display:inline-flex;align-items:center;justify-content:center;font-weight:700;background:#f1f5f9;color:#0f172a;flex-shrink:0;">${esc((t.name || 'S').slice(0, 2).toUpperCase())}</span>`;
        return `
            <article class="ew-panel">
                <div style="display:flex;gap:12px;align-items:center;">
                    ${avatar}
                    <div style="min-width:0;">
                        <h3 style="margin:0;cursor:pointer;" data-view-talent="${t.id}">${esc(t.name)} ${t.verified ? '<span class="ew-verified-pill">Verified</span>' : ''}</h3>
                        <p class="ew-meta-note" style="margin:2px 0 0;">${esc(t.role)} • ${esc(t.city || '')}</p>
                        <p class="ew-meta-note" style="margin:2px 0 0;">${followersCount} followers • ${likesCount} likes${reelsCount ? ' • ' + reelsCount + ' reels' : ''}</p>
                    </div>
                </div>
                <p style="font-size:13px; margin-top:10px;">${esc(t.bio || 'No bio added yet.')}</p>
                <div class="ew-card-actions">
                    <button type="button" class="ew-btn ${following ? 'ew-btn-primary' : 'ew-btn-outline'} ew-btn-sm" data-follow-talent="${t.id}">${following ? 'Following ✓' : 'Follow'}</button>
                    <button type="button" class="ew-btn ${liked ? 'ew-btn-primary' : 'ew-btn-outline'} ew-btn-sm" data-like-talent="${t.id}">${liked ? '♥ Liked' : '♡ Like'} (${likesCount})</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-view-talent="${t.id}">View Profile</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-toggle-save="USER_WISHLIST_TALENT" data-id="${t.id}" data-title="${esc(t.name)}" data-sub="${esc((t.role || '') + (t.city ? ' • ' + t.city : ''))}">${wishBtnLabel}</button>
                </div>
            </article>`;
    }

    function openTalentProfileModal(t) {
        if (!t) return;
        const following = Boolean(t.following);
        const liked = Boolean(t.liked);
        const followersCount = Number(t.followersCount || 0);
        const likesCount = Number(t.likesCount || 0);
        const reels = Array.isArray(t.videos) ? t.videos : [];
        const avatar = t.photoUrl
            ? `<img src="${esc(t.photoUrl)}" alt="${esc(t.name)}" style="width:64px;height:64px;border-radius:50%;object-fit:cover;flex-shrink:0;border:2px solid #e2e8f0;">`
            : `<span style="width:64px;height:64px;border-radius:50%;display:inline-flex;align-items:center;justify-content:center;font-weight:800;font-size:20px;background:#0f172a;color:#fff;flex-shrink:0;">${esc((t.name || 'S').slice(0, 2).toUpperCase())}</span>`;

        const html = `
            <div style="display:flex;gap:14px;align-items:center;flex-wrap:wrap;margin-bottom:14px;">
                ${avatar}
                <div style="flex:1;min-width:200px;">
                    <div style="font-weight:700;font-size:17px;">${esc(t.name)} ${t.verified ? '<span class="ew-verified-pill">Verified</span>' : ''}</div>
                    <div class="ew-meta-note">${esc(t.role)}${t.city ? ' • ' + esc(t.city) : ''}</div>
                    <div class="ew-meta-note" style="margin-top:4px;"><strong>${followersCount}</strong> followers • <strong>${likesCount}</strong> likes • <strong>${reels.length}</strong> uploaded reels</div>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;">
                    <button type="button" class="ew-btn ${following ? 'ew-btn-primary' : 'ew-btn-outline'} ew-btn-sm" data-follow-talent="${t.id}" data-in-modal="1">${following ? 'Following ✓' : 'Follow'}</button>
                    <button type="button" class="ew-btn ${liked ? 'ew-btn-primary' : 'ew-btn-outline'} ew-btn-sm" data-like-talent="${t.id}" data-in-modal="1">${liked ? '♥ Liked' : '♡ Like'} (${likesCount})</button>
                </div>
            </div>
            <p style="margin:0 0 12px;font-size:14px;line-height:1.5;">${esc(t.bio || 'Verified entertainment professional on Entertainment World.')}</p>
            <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;font-size:13.5px;padding:12px;border-radius:12px;background:#f8fafc;border:1px solid #e2e8f0;margin-bottom:14px;">
                <div><strong>Category:</strong> ${esc(t.role || 'Talent')}</div>
                <div><strong>City:</strong> ${esc(t.city || 'India')}</div>
                <div><strong>Languages:</strong> ${esc(t.languages || 'Hindi, English')}</div>
                <div><strong>Experience:</strong> ${esc(t.experienceCategory || 'Professional')}</div>
                <div><strong>Skills:</strong> ${esc(t.skills || 'Performance & Acting')}</div>
                <div><strong>Availability:</strong> ${esc(t.availabilityLabel || 'Available for projects')}</div>
            </div>
            <div>
                <h3 style="margin:0 0 10px;font-size:15px;">Reels, Company &amp; Movie Promotions (${reels.length})</h3>
                ${reels.length ? `<div style="display:grid;gap:12px;">${reels.map((v) => {
                    const vType = String(v.videoType || 'PORTFOLIO').toUpperCase();
                    const typeTag = vType === 'COMPANY_PROMO'
                        ? `<span style="display:inline-block;padding:2px 8px;border-radius:999px;font-size:11px;font-weight:700;background:#fef3c7;color:#92400e;margin-right:6px;">🏢 Company Promo${v.companyName ? ': ' + esc(v.companyName) : ''}</span>`
                        : (vType === 'MOVIE_PROMO'
                            ? `<span style="display:inline-block;padding:2px 8px;border-radius:999px;font-size:11px;font-weight:700;background:#ffe4e6;color:#be123c;margin-right:6px;">🎬 Movie Promo${v.movieTitle ? ': ' + esc(v.movieTitle) : ''}</span>`
                            : `<span style="display:inline-block;padding:2px 8px;border-radius:999px;font-size:11px;font-weight:700;background:#e0e7ff;color:#3730a3;margin-right:6px;">🎥 Reel</span>`);
                    return `
                    <div style="border:1px solid #e2e8f0;border-radius:12px;padding:10px;background:#fff;">
                        <div style="margin-bottom:4px;">${typeTag}</div>
                        <div style="font-weight:600;font-size:13px;margin-bottom:6px;">${esc(v.title || 'Showreel')} <span class="ew-meta-note">• ${esc(v.category || 'Showreel')}${v.durationLabel ? ' • ' + esc(v.durationLabel) : ''}</span></div>
                        ${/\.(mp4|webm|ogg|mov|m4v)(\?.*)?$/i.test(String(v.videoUrl || '')) || String(v.videoUrl || '').startsWith('/uploads/') || String(v.videoUrl || '').startsWith('/api/')
                            ? `<video controls preload="metadata" style="width:100%;max-height:280px;border-radius:10px;background:#000;" src="${esc(v.videoUrl)}"></video>`
                            : buildPopupPlayerHtml(v.videoUrl)}
                    </div>`;
                }).join('')}</div>` : '<p class="ew-meta-note">No showreels or promotional videos uploaded yet.</p>'}
            </div>
        `;
        openModal(t.name || 'Profile', html);
    }

    function renderTalent() {
        const tab = state.tabs.talent;
        const q = ($('#talent-search-input')?.value || '').trim().toLowerCase();
        let filtered = state.talent.filter((t) => {
            if (tab === 'actors' && t.kind === 'influencer') return false;
            if (tab === 'influencers' && t.kind !== 'influencer') return false;
            if (tab === 'updates' && !(Array.isArray(t.videos) && t.videos.length > 0) && !t.bio) return false;
            if (tab === 'network' && !t.following) return false;
            if (q && ![t.name, t.role, t.city, t.bio, t.skills, t.languages].join(' ').toLowerCase().includes(q)) return false;
            return true;
        });
        const sortBy = $('#talent-sort-select')?.value || 'followers_desc';
        filtered = [...filtered].sort((a, b) => {
            if (sortBy === 'followers_asc') return (a.followersCount || 0) - (b.followersCount || 0);
            if (sortBy === 'likes_desc') return (b.likesCount || 0) - (a.likesCount || 0);
            if (sortBy === 'name_asc') return String(a.name || '').localeCompare(String(b.name || ''));
            if (tab === 'popular') {
                return ((b.followersCount || 0) + (b.likesCount || 0)) - ((a.followersCount || 0) + (a.likesCount || 0));
            }
            return (b.followersCount || 0) - (a.followersCount || 0);
        });
        const grid = $('#talent-grid');
        if (grid) {
            grid.innerHTML = filtered.length ? filtered.map(talentCardHtml).join('') : '<p class="ew-meta-note">No registered actors or influencers match your filter.</p>';
        }
    }

    function renderManagers() {
        const tab = state.tabs.manager;
        const grid = $('#managers-grid');
        if (!grid) return;
        const q = ($('#manager-search-input')?.value || '').trim().toLowerCase();
        if (tab === 'compare') {
            const selected = state.managers.filter((m) => state.compareManagers.includes(Number(m.id)));
            const specLabel = selected[0]?.specialization || 'Same Type';
            grid.innerHTML = selected.length ? `
                <article class="ew-panel" style="grid-column:1 / -1;">
                    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:12px;">
                        <div>
                            <h3 style="margin:0;">Comparing Same-Type Event Managers (${esc(specLabel)})</h3>
                            <p class="ew-meta-note" style="margin:2px 0 0;">Showing ${selected.length} ${selected.length === 1 ? 'manager' : 'managers'} in this category and their starting prices</p>
                        </div>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" id="mgr-back-discover">← Back to Discover</button>
                    </div>
                    <div style="overflow-x:auto;">
                        <table class="ew-compare-table">
                            <thead><tr><th>Attribute</th>${selected.map((m) => `<th><button type="button" class="ew-link-btn" data-view-manager="${m.id}" style="font-weight:800;">${esc(m.name)}</button></th>`).join('')}</tr></thead>
                            <tbody>
                                <tr><td>Type / Specialization</td>${selected.map((m) => `<td>${esc(m.specialization)}</td>`).join('')}</tr>
                                <tr><td>City</td>${selected.map((m) => `<td>${esc(m.city)}</td>`).join('')}</tr>
                                <tr><td>Starting Price</td>${selected.map((m) => `<td><strong>${Number(m.startingPrice || 0) > 0 ? '₹' + Number(m.startingPrice).toLocaleString('en-IN') : 'On Enquiry'}</strong></td>`).join('')}</tr>
                                <tr><td>Package Facilities</td>${selected.map((m) => `<td>${(m.facilities || []).length ? (m.facilities || []).map((f) => `<span class="ew-media-pill" style="display:inline-block;margin:2px;">${esc(f)}</span>`).join('') : 'Standard Event Package'}</td>`).join('')}</tr>
                                <tr><td>Events Managed</td>${selected.map((m) => `<td>${Number(m.eventsCount || 0)}</td>`).join('')}</tr>
                                <tr><td>Action</td>${selected.map((m) => `<td><div style="display:flex;gap:6px;flex-wrap:wrap;"><button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-view-manager="${m.id}">View Profile</button><button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-enquire-mgr="${m.id}">Send Enquiry</button></div></td>`).join('')}</tr>
                            </tbody>
                        </table>
                    </div>
                </article>` : '<p class="ew-meta-note">Click "Compare" on any Event Manager in Discover Companies to compare same-type managers, package facilities, and their prices.</p>';
            document.getElementById('mgr-back-discover')?.addEventListener('click', () => {
                state.tabs.manager = 'discover';
                document.querySelectorAll('#managers-subtabs .ew-subtab').forEach((b) => b.classList.toggle('active', b.dataset.managerTab === 'discover'));
                renderManagers();
            });
            return;
        }
        const items = state.managers.filter((m) => !q || [m.name, m.city, m.specialization, ...(m.facilities || [])].join(' ').toLowerCase().includes(q));
        grid.innerHTML = items.length ? items.map((m) => managerCardHtml(m, { inWishlist: false })).join('') : '<p class="ew-meta-note">No verified event management companies available yet.</p>';
    }

    function managerCardHtml(m, opts = {}) {
        const following = isSaved('USER_FOLLOW_MANAGER', m.id);
        const saved = isSaved('USER_WISHLIST_MANAGER', m.id);
        const isComp = state.compareManagers.includes(Number(m.id));
        const priceLabel = Number(m.startingPrice || 0) > 0 ? `Starting ₹${Number(m.startingPrice).toLocaleString('en-IN')}` : 'Price on Enquiry';
        const facs = Array.isArray(m.facilities) ? m.facilities.slice(0, 4) : [];
        const wishBtnLabel = opts.inWishlist ? 'Remove' : (saved ? 'In Wishlist ✓' : 'Add to Wishlist');
        return `
            <article class="ew-panel">
                <div data-view-manager="${m.id}" style="cursor:pointer;display:flex;align-items:center;gap:12px;" title="Click to view event profile">
                    ${companyLogoHtml(m.logoUrl, m.name, 46)}
                    <div style="min-width:0;">
                        <h3 style="margin:0;text-decoration:underline;text-decoration-color:rgba(190,18,60,0.35);text-underline-offset:3px;">${esc(m.name)}</h3>
                        <p class="ew-meta-note" style="margin:3px 0 0;">${esc(m.city)} • ${esc(m.specialization)} • <strong>${priceLabel}</strong></p>
                    </div>
                </div>
                <p style="font-size:13px; margin-top:8px;">${esc(m.desc || '')}</p>
                ${facs.length ? `<div style="display:flex;flex-wrap:wrap;gap:6px;margin-top:8px;">${facs.map((f) => `<span class="ew-media-pill" style="background:#f1f5f9;color:#334155;">${esc(f)}</span>`).join('')}</div>` : ''}
                <div class="ew-card-actions">
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-view-manager="${m.id}">View Profile</button>
                    <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-enquire-mgr="${m.id}">Send Enquiry</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-compare-mgr="${m.id}">${isComp ? 'Comparing ✓' : 'Compare'}</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-toggle-save="USER_FOLLOW_MANAGER" data-id="${m.id}" data-title="${esc(m.name)}" data-sub="${esc(m.city)}">${following ? 'Following' : 'Follow'}</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-toggle-save="USER_WISHLIST_MANAGER" data-id="${m.id}" data-title="${esc(m.name)}" data-sub="${esc(m.city)}">${wishBtnLabel}</button>
                </div>
            </article>`;
    }

    function renderBookings() {
        const tab = state.tabs.booking;
        const list = $('#bookings-list');
        if (!list) return;
        const items = state.bookings.filter((b) => {
            if (tab === 'refund') return b.status === 'CANCELLED_REFUNDED';
            if (tab === 'event') return b.bookingType === 'EVENT_PASS';
            if (tab === 'enquiry') return b.bookingType === 'MANAGER_ENQUIRY';
            return true;
        }).sort((a, b) => (tsMillis(b.createdAt) - tsMillis(a.createdAt)) || (Number(b.id || 0) - Number(a.id || 0)));
        list.innerHTML = items.length ? items.map((b) => {
            const gMatch = String(b.notes || '').match(/Guests:\s*(\d+)/i);
            const gCount = gMatch ? Math.max(1, Number(gMatch[1])) : 1;
            const passBtnText = gCount > 1 ? `⬇ Download Event Passes (${gCount})` : '⬇ Download Event Pass';
            const isMgrEnq = b.bookingType === 'MANAGER_ENQUIRY';
            const hasContract = Boolean(b.contractId) && String(b.contractStatus || 'NONE').toUpperCase() !== 'NONE';
            const contractSigned = Boolean(b.contractSigned);
            const totalAmt = Number(b.totalAmount || b.amount || 0);
            const paidAmt = Number(b.paidAmount || 0);
            const invAmt = paidAmt > 0 ? paidAmt : Number(b.amount || 0);
            const remAmt = Number(b.remainingBalance != null ? b.remainingBalance : Math.max(0, totalAmt - paidAmt));
            const partnerUserId = isMgrEnq
                ? (b.targetId ? Number(b.targetId) : null)
                : (allEvents().find((ev) => Number(ev.id) === Number(b.targetId))?.organizerId || null);
            const gpsUrl = !isMgrEnq
                ? (b.mapLink || allEvents().find((ev) => Number(ev.id) === Number(b.targetId))?.mapLink || '')
                : '';
            return `
            <article class="ew-panel">
                <h3>${esc(b.title)}</h3>
                <p class="ew-meta-note">${esc(b.bookingCode)} • ${esc(b.venueOrHost)} ${b.scheduledSlot ? '• ' + esc(b.scheduledSlot) : ''}${b.createdAt ? ` • ${isMgrEnq ? 'Requested' : 'Booked'}: ${esc(formatUserTimestamp(b.createdAt))}` : ''}</p>
                <p style="margin-top:8px;">Amount: <strong>₹${totalAmt.toLocaleString('en-IN')}</strong> • Status: <strong>${esc(b.status)}</strong>${gCount > 1 ? ` • Passes: <strong>${gCount}</strong>` : ''}${(!isMgrEnq && b.priorityLabel) ? ` • <span style="font-weight:700;color:${b.priorityLevel === 'VIP_PRIORITY' ? '#b45309' : (b.priorityLevel === 'EARLY_ACCESS' ? '#4338ca' : '#475569')};">${esc(b.priorityLabel)}</span>` : ''}</p>
                ${isMgrEnq ? `
                    <div style="margin-top:6px;padding:8px 10px;border-radius:8px;background:#f8fafc;border:1px solid #e2e8f0;font-size:0.84rem;display:grid;gap:4px;">
                        <div><strong>Contract:</strong> ${contractSigned
                            ? `<span style="color:#15803d;font-weight:700;">✅ Signed (${esc(b.contractNumber)})</span>`
                            : (hasContract
                                ? `<span style="color:#b45309;font-weight:700;">✍️ Ready to Sign (${esc(b.contractNumber)})</span>`
                                : '<span style="color:#64748b;">⏳ Waiting for Event Manager to create contract</span>')}</div>
                        ${hasContract ? `<div><strong>Paid:</strong> ₹${paidAmt.toLocaleString('en-IN')} • <strong>Remaining:</strong> ₹${remAmt.toLocaleString('en-IN')} • <strong>Payment:</strong> ${esc(b.paymentStatus || 'PENDING')}</div>` : ''}
                        ${b.contractTerms ? `<div style="font-size:0.78rem;color:#475569;">${esc(b.contractTerms)}</div>` : ''}
                    </div>
                ` : ''}
                ${b.ticketCode ? `<p class="ew-meta-note">Ticket Code: <strong>${esc(b.ticketCode)}</strong></p>` : ''}
                ${b.notes ? `<p class="ew-meta-note">${esc(b.notes)}</p>` : ''}
                ${b.refundNote ? `<p class="ew-meta-note">${esc(b.refundNote)}</p>` : ''}
                ${b.status !== 'CANCELLED_REFUNDED' ? `
                    <div class="ew-card-actions">
                        ${isMgrEnq && hasContract && !contractSigned ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-sign-enq-contract="${b.id}">✍️ Sign Contract</button>` : ''}
                        ${isMgrEnq && contractSigned && remAmt > 0 ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-pay-enq="${b.id}" data-rem="${remAmt}" data-title="${esc(b.title)}">💳 Pay ₹${remAmt.toLocaleString('en-IN')}</button>` : ''}
                        ${isMgrEnq && hasContract && !contractSigned ? `<span class="ew-meta-note" style="align-self:center;">🔒 Sign contract to unlock payment</span>` : ''}
                        ${(b.bookingType === 'EVENT_PASS' || b.ticketCode) ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-download-pass="${b.id}">${passBtnText}</button>` : ''}
                        ${gpsUrl ? `<a href="${esc(gpsUrl)}" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-outline ew-btn-sm" style="text-decoration:none;border-color:#0284c7;color:#0369a1;font-weight:700;">📍 GPS Location ↗</a>` : ''}
                        ${invAmt > 0 ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-download-booking-inv="${b.id}">⬇ Download Invoice</button>` : ''}
                        ${partnerUserId ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-open-user-chat="${partnerUserId}">💬 Chat with ${isMgrEnq ? 'Manager' : 'Organizer'}</button>` : ''}
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-cancel-booking="${b.id}">Cancel Booking</button>
                    </div>` : `
                    <div class="ew-card-actions">
                        ${invAmt > 0 ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-download-booking-inv="${b.id}">⬇ Download Invoice</button>` : ''}
                        ${partnerUserId ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-open-user-chat="${partnerUserId}">💬 Chat with ${isMgrEnq ? 'Manager' : 'Organizer'}</button>` : ''}
                    </div>`}
            </article>`;
        }).join('') : '<p class="ew-meta-note">No bookings or event enquiries in your account yet.</p>';
    }

    function renderSavedTab(gridSel, prefixMap, activeTab) {
        const grid = $(gridSel);
        if (!grid) return;
        const targetType = prefixMap[activeTab];
        const items = state.savedItems.filter((s) => s.itemType === targetType);
        grid.innerHTML = items.length ? items.map((s) => {
            if (targetType === 'USER_WISHLIST_MOVIE') {
                const mov = state.movies.find((m) => Number(m.id) === Number(s.targetId));
                if (mov) return movieCardHtml(mov, { inWishlist: true });
            }
            if (targetType === 'USER_WISHLIST_EVENT') {
                const ev = allEvents().find((e) => Number(e.id) === Number(s.targetId));
                if (ev) return eventCardHtml(ev, { inWishlist: true });
            }
            if (targetType === 'USER_WISHLIST_PROMO') {
                const pr = state.promotions.find((p) => Number(p.saveId || p.id) === Number(s.targetId));
                if (pr) return promoCardHtml(pr, { inWishlist: true });
            }
            if (targetType === 'USER_WISHLIST_TALENT') {
                const tl = state.talent.find((t) => Number(t.id) === Number(s.targetId));
                if (tl) return talentCardHtml(tl, { inWishlist: true });
            }
            if (targetType === 'USER_WISHLIST_MANAGER') {
                const mgr = state.managers.find((m) => Number(m.id) === Number(s.targetId));
                if (mgr) return managerCardHtml(mgr, { inWishlist: true });
            }
            return `
            <article class="ew-panel">
                <h3>${esc(s.title)}</h3>
                <p class="ew-meta-note">${esc(s.subtitle)}</p>
                <div class="ew-card-actions">
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-toggle-save="${esc(s.itemType)}" data-id="${s.targetId}" data-title="${esc(s.title)}" data-sub="${esc(s.subtitle)}">Remove</button>
                </div>
            </article>`;
        }).join('') : '<p class="ew-meta-note">No saved items in this category yet.</p>';
    }

    function renderNotifications() {
        const sortedNotifs = [...(state.notifications || [])].sort((a, b) => {
            const diff = tsMillis(b.time || b.createdAt) - tsMillis(a.time || a.createdAt);
            return diff || (Number(b.id || 0) - Number(a.id || 0));
        });
        const unread = sortedNotifs.filter((n) => !n.read);
        if ($('#notif-count')) {
            $('#notif-count').textContent = unread.length;
            $('#notif-count').style.display = unread.length > 0 ? '' : 'none';
        }
        if ($('#notif-dot')) $('#notif-dot').style.display = unread.length > 0 ? 'block' : 'none';
        const deleteAllBtn = document.getElementById('delete-notifs-all');
        if (deleteAllBtn) deleteAllBtn.disabled = sortedNotifs.length === 0;
        const markAllBtn = document.getElementById('mark-notifs-read');
        if (markAllBtn) markAllBtn.disabled = unread.length === 0;
        const popList = $('#notif-list');
        if (popList) {
            popList.innerHTML = sortedNotifs.map((n) => {
                const ts = formatUserTimestamp(n.time || n.createdAt);
                return `
                <div class="ew-notif-item" style="background:${n.read ? '#fff' : '#fff5f7'};cursor:pointer;display:flex;justify-content:space-between;align-items:flex-start;gap:10px;" data-mark-notif="${n.id}">
                    <div style="flex:1;min-width:0;">
                        <strong>${esc(n.title)}</strong>
                        <div class="ew-meta-note">${esc(n.body)}</div>
                        ${ts ? `<div class="ew-meta-note" style="font-size:11px;margin-top:3px;color:#64748b;">${esc(ts)}</div>` : ''}
                    </div>
                    <button type="button" class="ew-link-btn" data-delete-notif="${n.id}" aria-label="Delete notification" title="Delete notification" style="color:#dc2626;font-size:12px;font-weight:700;flex-shrink:0;padding:2px 6px;">Delete</button>
                </div>`;
            }).join('') || '<p class="ew-meta-note" style="padding:10px;">No notifications yet.</p>';
        }
    }

    function isHiddenAudienceVipPlan(p) {
        const tier = String(p?.tier || '').trim().toUpperCase();
        const name = String(p?.planName || '').trim().toLowerCase();
        return tier === 'VIP' || name === 'audience vip pro';
    }

    function renderSubscriptionModule() {
        const currentCard = $('#user-sub-current-card');
        const plansGrid = $('#user-sub-plans-grid');
        const historyEl = $('#user-sub-history');
        if (!currentCard || !plansGrid || !historyEl) return;

        const data = state.subscriptionDashboard;
        const active = data?.activeSubscription || state.subscription;
        const plans = (data?.availablePlans || []).filter(
            (p) => String(p.tier || '').toUpperCase() !== 'FREE'
                && Number(p.monthlyPrice || 0) > 0
                && !isHiddenAudienceVipPlan(p)
        );
        const history = data?.history || [];
        const cycle = state.subBillingCycle || 'MONTHLY';

        const btnM = document.getElementById('sub-cycle-monthly');
        const btnQ = document.getElementById('sub-cycle-quarterly');
        const btnH = document.getElementById('sub-cycle-halfyearly');
        const btnA = document.getElementById('sub-cycle-annual');
        [
            [btnM, 'MONTHLY'],
            [btnQ, 'QUARTERLY'],
            [btnH, 'HALF_YEARLY'],
            [btnA, 'ANNUAL']
        ].forEach(([btn, key]) => {
            if (!btn) return;
            btn.className = cycle === key ? 'ew-btn ew-btn-primary ew-btn-sm' : 'ew-btn ew-btn-outline ew-btn-sm';
            btn.onclick = () => { state.subBillingCycle = key; renderSubscriptionModule(); };
        });

        const cycleBasePrice = (p) => {
            const m = Number(p.monthlyPrice || 0);
            if (cycle === 'QUARTERLY') return Number(p.quarterlyPrice ?? (m * 3 * 0.95).toFixed(2));
            if (cycle === 'HALF_YEARLY') return Number(p.halfYearlyPrice ?? (m * 6 * 0.90).toFixed(2));
            if (cycle === 'ANNUAL') return Number(p.annualPrice ?? (m * 12 * 0.80).toFixed(2));
            return m;
        };
        const cycleLabels = { MONTHLY: '/month', QUARTERLY: '/3 months', HALF_YEARLY: '/6 months', ANNUAL: '/year' };

        if (active) {
            currentCard.innerHTML = `
                <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
                    <div>
                        <span class="ew-media-pill" style="background:#dcfce7;color:#166534;">${esc(active.status)} • ${esc(active.tier)}</span>
                        <h3 style="margin:8px 0 4px;">Current Plan: ${esc(active.planName)}</h3>
                        <p class="ew-meta-note" style="margin:0;">Billing Cycle: <strong>${esc(active.billingCycle)}</strong> • Valid until: <strong>${esc(active.endDate)}</strong> • Invoice: ${esc(active.invoiceNumber || '—')}</p>
                    </div>
                </div>`;
        } else {
            currentCard.innerHTML = '<p class="ew-meta-note">No active subscription found. Choose a plan below to activate.</p>';
        }

        const isActiveNotExpired = isSubscriptionActive(active);
        const activePlanObj = isActiveNotExpired ? plans.find((x) => Number(x.id) === Number(active.planId)) : null;
        const activeMonthlyPrice = activePlanObj ? Number(activePlanObj.monthlyPrice || 0) : 0;

        plansGrid.innerHTML = plans.length ? plans.map((p) => {
            const isCurrent = active && Number(active.planId) === Number(p.id) && active.status === 'ACTIVE' && String(active.billingCycle || '').toUpperCase() === cycle;
            const isSamePlanDifferentCycle = active && Number(active.planId) === Number(p.id) && active.status === 'ACTIVE' && !isCurrent;
            const isDowngradeLocked = isActiveNotExpired && !isCurrent && !isSamePlanDifferentCycle && Number(p.monthlyPrice || 0) < activeMonthlyPrice;
            const basePrice = cycleBasePrice(p);
            const taxPct = Number(p.taxPercent != null ? p.taxPercent : 18);
            const totalInclGst = Number((basePrice * (1 + taxPct / 100)).toFixed(2));
            const suffix = cycleLabels[cycle] || '/month';
            const feats = (p.features || []).map((f) => `<li>${esc(f)}</li>`).join('');
            const btnLabel = isCurrent
                ? 'Current Active Plan'
                : (isDowngradeLocked
                    ? `Locked until ${esc(String(active.endDate || '').slice(0, 10) || 'expiry')}`
                    : (isSamePlanDifferentCycle
                        ? `Switch to ${suffix.replace('/', '')} (₹${totalInclGst.toLocaleString('en-IN')})`
                        : (totalInclGst > 0 ? `Upgrade to ${esc(p.planName)} — ₹${totalInclGst.toLocaleString('en-IN')}` : `Activate ${esc(p.planName)}`)));
            return `
                <article class="ew-panel" style="display:flex;flex-direction:column;justify-content:space-between;${isDowngradeLocked ? 'opacity:0.68;' : ''}border:${isCurrent ? '2px solid #16a34a' : (p.tier === 'PREMIUM' && !isDowngradeLocked ? '2px solid #e11d48' : '')};">
                    <div>
                        <span class="ew-media-pill">${esc(p.tier)}${isCurrent ? ' • Active' : (isDowngradeLocked ? ' · Locked' : '')}</span>
                        <h3 style="margin:10px 0 4px;">${esc(p.planName)}</h3>
                        <p style="font-size:24px;font-weight:800;margin:6px 0;">₹${totalInclGst.toLocaleString('en-IN', { minimumFractionDigits: totalInclGst % 1 ? 2 : 0, maximumFractionDigits: 2 })} <small style="font-size:12px;font-weight:600;color:#64748b;">${suffix} (incl. 18% GST)</small></p>
                        <ul style="margin:8px 0 14px;padding-left:18px;font-size:13px;color:#475569;line-height:1.55;">${feats}</ul>
                    </div>
                    <button type="button" class="ew-btn ${(isCurrent || isDowngradeLocked) ? 'ew-btn-outline' : 'ew-btn-primary'} ew-btn-sm user-sub-upgrade-btn" data-plan-id="${p.id}" data-total="${totalInclGst}" data-plan-name="${esc(p.planName)}" ${(isCurrent || isDowngradeLocked) ? 'disabled' : ''}>${btnLabel}</button>
                </article>`;
        }).join('') : '<p class="ew-meta-note">No plans available.</p>';

        plansGrid.querySelectorAll('.user-sub-upgrade-btn').forEach((btn) => {
            btn.addEventListener('click', async () => {
                const planId = Number(btn.dataset.planId);
                const totalInclGst = Number(btn.dataset.total || 0);
                const planName = btn.dataset.planName || 'Subscription';
                try {
                    const sRes = await fetch('/api/auth/session', { credentials: 'same-origin', cache: 'no-store' });
                    if (sRes.ok) {
                        const sUser = await sRes.json().catch(() => null);
                        const sRole = String(sUser?.role || '').toUpperCase();
                        if (sRole && sRole !== 'USER') {
                            throw new Error(`Your browser session switched to ${sUser?.displayName || sRole} in another tab. Sign in as User again before upgrading.`);
                        }
                    }
                    if (totalInclGst > 0) {
                        if (!window.EWRazorpay) throw new Error('Razorpay checkout script is not loaded.');
                        await window.EWRazorpay.checkout({
                            amount: totalInclGst,
                            currency: 'INR',
                            receipt: `user_upg_${planId}_${cycle}`,
                            description: `${planName} (${cycle} incl. GST)`,
                            buttonEl: btn,
                            metadata: { moduleType: 'SUBSCRIPTION', planId, billingCycle: cycle }
                        });
                    } else {
                        await api('/api/subscriptions/subscribe', {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ planId, billingCycle: cycle })
                        });
                    }
                    showToast(`Upgraded to ${planName}!`);
                    await loadOverview();
                    window.dispatchEvent(new CustomEvent('ew:subscription-changed', { detail: { planId, planName } }));
                } catch (err) {
                    if (!err || !err.cancelled) showToast(err.message || 'Upgrade failed.');
                }
            });
        });

        historyEl.innerHTML = history.length ? `
            <div style="overflow-x:auto;">
                <table style="width:100%;border-collapse:collapse;font-size:13px;">
                    <thead>
                        <tr style="text-align:left;border-bottom:1px solid #e2e8f0;color:#64748b;">
                            <th style="padding:8px;">Invoice</th>
                            <th style="padding:8px;">Plan</th>
                            <th style="padding:8px;">Cycle</th>
                            <th style="padding:8px;">Total Paid</th>
                            <th style="padding:8px;">Status</th>
                            <th style="padding:8px;">Valid Until</th>
                            <th style="padding:8px;">PDF</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${history.map((h, idx) => `
                            <tr style="border-bottom:1px solid #f1f5f9;">
                                <td style="padding:8px;font-weight:700;">${esc(h.invoiceNumber || '—')}</td>
                                <td style="padding:8px;">${esc(h.planName)} (${esc(h.tier)})</td>
                                <td style="padding:8px;">${esc(h.billingCycle)}</td>
                                <td style="padding:8px;">₹${esc(h.totalPaid)}</td>
                                <td style="padding:8px;">${esc(h.status)}</td>
                                <td style="padding:8px;">${esc(h.endDate)}</td>
                                <td style="padding:8px;"><button type="button" class="ew-btn ew-btn-outline ew-btn-sm user-inv-pdf-btn" data-idx="${idx}">Download PDF</button></td>
                            </tr>
                        `).join('')}
                    </tbody>
                </table>
            </div>` : '<p class="ew-meta-note">No billing history yet.</p>';

        historyEl.querySelectorAll('.user-inv-pdf-btn').forEach((btn) => {
            btn.addEventListener('click', () => {
                const h = history[Number(btn.dataset.idx)];
                if (!h || !window.EWInvoicePdf) return;
                window.EWInvoicePdf.download({
                    ...h,
                    customerName: state.profile?.fullName || 'Entertainment World User',
                    customerEmail: state.profile?.email || '',
                    customerRole: 'User / Audience'
                });
            });
        });
    }

    function safeRender(name, fn) {
        try {
            fn();
        } catch (err) {
            console.error('[UsersDashboard] render error in ' + name + ':', err);
        }
    }

    function renderAll() {
        safeRender('syncProfileHeader', syncProfileHeader);
        safeRender('renderHome', renderHome);
        safeRender('renderMovies', renderMovies);
        safeRender('renderMoviePromotions', renderMoviePromotions);
        safeRender('renderDownloadedMovies', renderDownloadedMovies);
        safeRender('renderPromotions', renderPromotions);
        safeRender('renderEvents', renderEvents);
        safeRender('renderTalent', renderTalent);
        safeRender('renderManagers', renderManagers);
        safeRender('renderBookings', renderBookings);
        safeRender('renderWishlist', () => renderSavedTab('#wishlist-grid', {
            movies: 'USER_WISHLIST_MOVIE',
            events: 'USER_WISHLIST_EVENT',
            promotions: 'USER_WISHLIST_PROMO',
            talent: 'USER_WISHLIST_TALENT',
            managers: 'USER_WISHLIST_MANAGER'
        }, state.tabs.wish));
        safeRender('renderFollowing', () => {
            if (state.tabs.follow === 'actors' || state.tabs.follow === 'influencers') {
                const followGrid = $('#following-grid');
                if (followGrid) {
                    const wantInf = state.tabs.follow === 'influencers';
                    const list = state.talent.filter((t) => Boolean(t.following) && (wantInf ? t.kind === 'influencer' : t.kind !== 'influencer'));
                    followGrid.innerHTML = list.length ? list.map(talentCardHtml).join('') : '<p class="ew-meta-note">You are not following anyone in this category yet.</p>';
                }
            } else if (state.tabs.follow === 'brands') {
                const followGrid = $('#following-grid');
                if (followGrid) {
                    const savedBrands = state.savedItems.filter((s) => s.itemType === 'USER_FOLLOW_BRAND');
                    const networkBrands = (window.EWBrandFollow && typeof window.EWBrandFollow.getFollowing === 'function')
                        ? window.EWBrandFollow.getFollowing() : [];
                    const seen = new Set();
                    const cards = [];
                    savedBrands.forEach((s) => {
                        const key = String(s.title || '').trim().toLowerCase();
                        if (key) seen.add(key);
                        cards.push(`
                            <article class="ew-panel">
                                <h3>${esc(s.title)}</h3>
                                <p class="ew-meta-note">${esc(s.subtitle || 'Followed Brand')}</p>
                                <div class="ew-card-actions">
                                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-toggle-save="${esc(s.itemType)}" data-id="${s.targetId}" data-title="${esc(s.title)}" data-sub="${esc(s.subtitle)}">Unfollow</button>
                                </div>
                            </article>`);
                    });
                    networkBrands.forEach((bf) => {
                        const bName = bf.brand_company_name || bf.brandName || 'Brand Partner';
                        const bEmail = bf.brand_email || '';
                        const key = bName.trim().toLowerCase();
                        if (seen.has(key)) return;
                        seen.add(key);
                        cards.push(`
                            <article class="ew-panel">
                                <h3>${esc(bName)}</h3>
                                <p class="ew-meta-note">${esc(bEmail || 'Followed Brand')}</p>
                                <div class="ew-card-actions">
                                    ${window.EWBrandFollow ? window.EWBrandFollow.renderFollowButton(bName, bEmail) : ''}
                                </div>
                            </article>`);
                    });
                    followGrid.innerHTML = cards.length ? cards.join('') : '<p class="ew-meta-note">You are not following any brands yet.</p>';
                }
            } else {
                renderSavedTab('#following-grid', {
                    brands: 'USER_FOLLOW_BRAND',
                    managers: 'USER_FOLLOW_MANAGER'
                }, state.tabs.follow);
            }
        });
        safeRender('renderNotifications', renderNotifications);
        safeRender('renderSubscriptionModule', renderSubscriptionModule);
        safeRender('renderSupport', renderSupport);
        safeRender('renderActivity', renderActivity);
        safeRender('renderTransactions', renderTransactions);
    }

    function updateSupportNavBadge() {
        const tickets = [...(state.support.tickets || [])].sort((a, b) => (tsMillis(b.createdAt) - tsMillis(a.createdAt)) || (Number(b.id || 0) - Number(a.id || 0)));
        const openCount = tickets.filter((t) => {
            const st = String(t.status || 'OPEN').toUpperCase();
            return st !== 'RESOLVED' && st !== 'CLOSED';
        }).length;
        const badge = document.getElementById('support-nav-badge');
        if (badge) badge.textContent = String(openCount);
    }

    async function refreshSupportBadgeCount() {
        try {
            const ticketsRes = await api('/api/platform/support/tickets').catch(() => []);
            state.support.tickets = Array.isArray(ticketsRes) ? ticketsRes : [];
            state.support.loaded = true;
            updateSupportNavBadge();
        } catch (_) {}
    }

    async function loadSupportData() {
        try {
            const ticketsRes = await api('/api/platform/support/tickets').catch(() => []);
            state.support.tickets = Array.isArray(ticketsRes) ? ticketsRes : [];
            state.support.loaded = true;
            updateSupportNavBadge();
            renderSupport();
        } catch (_) {
            state.support.loaded = true;
            renderSupport();
        }
    }

    async function openSupportTicketPopout(ticketId, opts) {
        if (!window.EWTicketModal) {
            await new Promise((resolve, reject) => {
                const s = document.createElement('script');
                s.src = '/js/ew-ticket-modal.js?v=1';
                s.onload = resolve;
                s.onerror = () => reject(new Error('Failed to load ticket modal.'));
                document.head.appendChild(s);
            });
        }
        return window.EWTicketModal.open(ticketId, opts);
    }

    function renderSupport() {
        const root = document.getElementById('user-support-root');
        if (!root) return;
        const tickets = [...(state.support.tickets || [])].sort((a, b) => (tsMillis(b.createdAt) - tsMillis(a.createdAt)) || (Number(b.id || 0) - Number(a.id || 0)));
        if (!document.getElementById('user-support-form')) {
            root.innerHTML = `
                <div class="ew-panel" style="margin-bottom:16px;">
                    <h3 style="margin:0 0 10px;">Create Support &amp; Booking Help Ticket</h3>
                    <form id="user-support-form" class="ew-form-grid">
                        <div class="ew-field">
                            <label for="usp-subject">Subject *</label>
                            <input id="usp-subject" class="ew-input" required placeholder="e.g. Event pass pass-code issue, refund query, or playback help">
                        </div>
                        <div class="ew-field">
                            <label for="usp-category">Category</label>
                            <select id="usp-category" class="ew-select">
                                <option value="BOOKING_OR_PASS">Event Pass / Booking</option>
                                <option value="BILLING_OR_REFUND">Billing / Subscription / Refund</option>
                                <option value="STREAMING_OR_DOWNLOAD">Streaming / Offline Downloads</option>
                                <option value="GENERAL">General Account Help</option>
                            </select>
                        </div>
                        <div class="ew-field">
                            <label for="usp-priority">Priority</label>
                            <select id="usp-priority" class="ew-select">
                                <option value="LOW">Low</option>
                                <option value="MEDIUM" selected>Medium</option>
                                <option value="HIGH">High</option>
                                <option value="URGENT">Urgent</option>
                            </select>
                        </div>
                        <div class="ew-field full">
                            <label for="usp-desc">Details *</label>
                            <textarea id="usp-desc" class="ew-textarea" rows="3" required placeholder="Include booking code or invoice reference if applicable..."></textarea>
                        </div>
                        <div class="ew-field full" style="flex-direction:row;justify-content:flex-end;">
                            <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">Submit Support Ticket</button>
                        </div>
                    </form>
                </div>
                <div id="user-support-cards" class="ew-cards-grid"></div>`;

            document.getElementById('user-support-form')?.addEventListener('submit', async (ev) => {
                ev.preventDefault();
                try {
                    await api('/api/platform/support/tickets', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({
                            subject: document.getElementById('usp-subject')?.value?.trim(),
                            category: document.getElementById('usp-category')?.value || 'GENERAL',
                            priority: document.getElementById('usp-priority')?.value || 'MEDIUM',
                            description: document.getElementById('usp-desc')?.value?.trim()
                        })
                    });
                    ev.target.reset();
                    showToast('Support ticket submitted!');
                    await loadSupportData();
                } catch (err) {
                    showToast(err.message || 'Could not submit support ticket.');
                }
            });
        }

        const cardsEl = document.getElementById('user-support-cards');
        if (!cardsEl) return;
        cardsEl.innerHTML = tickets.length ? tickets.map((t) => {
            const st = String(t.status || 'OPEN').toUpperCase();
            return `
            <article class="ew-panel" data-open-ticket="${t.id}" role="button" tabindex="0" style="cursor:pointer;">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                    <span class="ew-media-pill">${esc(t.ticketCode || '#' + t.id)} · ${esc(t.category || 'GENERAL')}</span>
                    <span class="ew-tx-status-pill ${st === 'RESOLVED' || st === 'CLOSED' ? 'paid' : 'pending'}">${esc(st)}</span>
                </div>
                <h3 style="margin:10px 0 4px;">${esc(t.subject)}</h3>
                <p style="font-size:13px;margin:0 0 8px;">${esc(t.description)}</p>
                <p class="ew-meta-note" style="margin:0;">Priority: <strong>${esc(t.priority || 'MEDIUM')}</strong> • ${esc(String(t.createdAt || '').replace('T', ' ').slice(0, 16))}</p>
                ${t.adminResponse ? `<p class="ew-meta-note" style="color:#166534;font-weight:700;margin:6px 0 0;">Admin Resolution: ${esc(t.adminResponse)}</p>` : ''}
                <div class="ew-card-actions">
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm">View Details / Reply</button>
                </div>
            </article>`;
        }).join('') : '<div class="ew-panel"><p class="ew-meta-note" style="margin:0;">No support tickets created yet. Submit one above if you need assistance with a pass, booking, or subscription.</p></div>';

        cardsEl.querySelectorAll('[data-open-ticket]').forEach((el) => {
            const openPopout = () => openSupportTicketPopout(el.dataset.openTicket, {
                isAdmin: false,
                onUpdated: loadSupportData
            }).catch((err) => showToast(err.message || 'Could not load ticket details.'));
            el.addEventListener('click', openPopout);
            el.addEventListener('keydown', (ev) => {
                if (ev.key === 'Enter' || ev.key === ' ') {
                    ev.preventDefault();
                    openPopout();
                }
            });
        });
    }

    async function loadPaymentsData() {
        try {
            const rows = await api('/api/payments/my').catch(() => []);
            state.paymentsMy = Array.isArray(rows) ? rows : [];
            state.paymentsLoaded = true;
        } catch (_) {
            state.paymentsLoaded = true;
        }
        renderTransactions();
    }

    function renderTransactions() {
        const kpiEl = document.getElementById('user-tx-kpis');
        const listEl = document.getElementById('user-tx-list');
        if (!kpiEl || !listEl) return;

        const rzpRows = Array.isArray(state.paymentsMy) ? state.paymentsMy : [];
        const subHist = Array.isArray(state.subscriptionDashboard?.history) ? state.subscriptionDashboard.history : [];
        const bookings = Array.isArray(state.bookings) ? state.bookings : [];

        const ledger = [];
        rzpRows.forEach((r) => {
            const mod = String(r.moduleType || r.purpose || 'PAYMENT').toUpperCase();
            ledger.push({
                kind: 'razorpay',
                kindLabel: mod.replace(/_/g, ' '),
                reference: r.razorpayPaymentId || r.razorpayOrderId || `RZP-${r.id}`,
                title: r.description || mod.replace(/_/g, ' '),
                amount: Number(r.amountInr || 0),
                status: String(r.status || 'CREATED').toUpperCase(),
                rawDate: r.createdAt || '',
                date: formatUserTimestamp(r.createdAt),
                raw: r,
                sourceType: 'RAZORPAY'
            });
        });

        subHist.forEach((h, idx) => {
            const amt = Number(h.totalPaid || 0);
            const st = String(h.status || 'ACTIVE').toUpperCase();
            ledger.push({
                kind: 'subscription',
                kindLabel: 'Subscription',
                reference: h.invoiceNumber || `SUB-${idx + 1}`,
                title: `${h.planName || 'Subscription'} (${h.billingCycle || 'MONTHLY'})`,
                amount: amt,
                status: st,
                rawDate: h.createdAt || h.startDate || '',
                date: formatUserTimestamp(h.createdAt || h.startDate),
                subIndex: idx,
                raw: h,
                sourceType: 'SUBSCRIPTION'
            });
        });

        bookings.forEach((b) => {
            const st = String(b.status || 'CONFIRMED').toUpperCase();
            const isEnq = b.bookingType === 'MANAGER_ENQUIRY';
            const paid = Number(b.paidAmount || 0);
            const amt = paid > 0 ? paid : Number(b.amount || 0);
            const isRefund = st.includes('CANCEL') || st.includes('REFUND');
            ledger.push({
                kind: isRefund ? 'refund' : 'booking',
                kindLabel: isEnq ? 'Event Enquiry' : 'Event Pass',
                reference: b.ticketCode || b.bookingCode || `BK-${b.id}`,
                title: `${b.title || 'Booking'}${b.venueOrHost ? ' — ' + b.venueOrHost : ''}`,
                amount: amt,
                status: st,
                rawDate: b.createdAt || b.scheduledSlot || '',
                date: formatUserTimestamp(b.createdAt || b.scheduledSlot),
                bookingId: b.id,
                hasPass: b.bookingType === 'EVENT_PASS' || Boolean(b.ticketCode),
                raw: b,
                sourceType: 'BOOKING'
            });
        });

        const totalRzpPaid = rzpRows.filter((r) => String(r.status || '').toUpperCase() === 'PAID').reduce((s, r) => s + Number(r.amountInr || 0), 0);
        const totalSubSpend = subHist.reduce((s, h) => s + Number(h.totalPaid || 0), 0);
        const totalBookingSpend = bookings.filter((b) => b.status !== 'CANCELLED_REFUNDED').reduce((s, b) => s + Number(b.paidAmount || b.amount || 0), 0);
        const totalSpend = totalRzpPaid > 0 ? totalRzpPaid : (totalSubSpend + totalBookingSpend);
        const refundCount = bookings.filter((b) => String(b.status || '').toUpperCase().includes('CANCEL')).length;

        kpiEl.innerHTML = [
            { label: 'Verified Spend', val: `₹${Math.round(totalSpend).toLocaleString('en-IN')}` },
            { label: 'Subscription Invoices', val: subHist.length },
            { label: 'Passes & Enquiries', val: bookings.length },
            { label: 'Cancelled / Refunds', val: refundCount }
        ].map((k) => `<article class="ew-stat-card"><div class="ew-stat-head"><span class="ew-stat-label">${esc(k.label)}</span></div><strong class="ew-stat-value">${esc(k.val)}</strong></article>`).join('');

        const tab = state.tabs.tx || 'all';
        const stFilter = state.txStatusFilter || 'ALL';
        const filtered = ledger.filter((row) => {
            if (tab === 'razorpay' && row.sourceType !== 'RAZORPAY') return false;
            if (tab === 'subscription' && row.sourceType !== 'SUBSCRIPTION') return false;
            if (tab === 'booking' && row.sourceType !== 'BOOKING') return false;
            if (tab === 'refund' && !row.status.includes('CANCEL') && !row.status.includes('REFUND')) return false;
            if (stFilter === 'PAID' && !['PAID', 'ACTIVE', 'CONFIRMED', 'COMPLETED'].includes(row.status)) return false;
            if (stFilter === 'REFUNDED' && !row.status.includes('CANCEL') && !row.status.includes('REFUND')) return false;
            if (stFilter === 'FAILED' && !['FAILED', 'CREATED', 'PENDING', 'UNPAID'].some((k) => row.status.includes(k))) return false;
            return true;
        }).sort((a, b) => tsMillis(b.rawDate || b.date) - tsMillis(a.rawDate || a.date));

        listEl.innerHTML = filtered.length ? `
            <div style="overflow-x:auto;">
                <table class="ew-compare-table">
                    <thead>
                        <tr>
                            <th>Reference</th>
                            <th>Type</th>
                            <th>Details</th>
                            <th>Amount</th>
                            <th>Status</th>
                            <th>Date / Slot</th>
                            <th>Receipt / Pass</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${filtered.map((row) => {
                            const pillCls = ['PAID', 'ACTIVE', 'CONFIRMED', 'COMPLETED'].includes(row.status)
                                ? 'paid'
                                : (row.status.includes('CANCEL') || row.status.includes('REFUND') ? 'refunded' : (row.status.includes('FAIL') ? 'failed' : 'pending'));
                            return `
                            <tr>
                                <td><strong>${esc(row.reference)}</strong></td>
                                <td><span class="ew-media-pill">${esc(row.kindLabel)}</span></td>
                                <td>${esc(row.title)}</td>
                                <td><strong>₹${Number(row.amount || 0).toLocaleString('en-IN')}</strong></td>
                                <td><span class="ew-tx-status-pill ${pillCls}">${esc(row.status.replace(/_/g, ' '))}</span></td>
                                <td>${esc(row.date || '—')}</td>
                                <td>
                                    <div style="display:flex;gap:6px;flex-wrap:wrap;">
                                        ${row.sourceType === 'SUBSCRIPTION' ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-tx-sub-pdf="${row.subIndex}">⬇ Invoice</button>` : ''}
                                        ${row.sourceType === 'BOOKING' && Number(row.amount || 0) > 0 ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-download-booking-inv="${row.bookingId}">⬇ Invoice</button>` : ''}
                                        ${row.hasPass && row.status !== 'CANCELLED_REFUNDED' ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-download-pass="${row.bookingId}">⬇ Pass</button>` : ''}
                                    </div>
                                </td>
                            </tr>`;
                        }).join('')}
                    </tbody>
                </table>
            </div>
        ` : '<p class="ew-meta-note" style="margin:0;">No transactions match this filter yet.</p>';

        listEl.querySelectorAll('[data-tx-sub-pdf]').forEach((btn) => {
            btn.addEventListener('click', () => {
                const h = subHist[Number(btn.dataset.txSubPdf)];
                if (!h || !window.EWInvoicePdf) return;
                window.EWInvoicePdf.download({
                    ...h,
                    customerName: state.profile?.fullName || 'Entertainment World User',
                    customerEmail: state.profile?.email || '',
                    customerRole: 'User / Audience'
                });
            });
        });
    }

    function renderActivity() {
        const root = document.getElementById('user-activity-root');
        if (!root) return;
        const ent = getPlanEntitlements();
        const dlCount = Object.keys(state.downloadedMovies || {}).length;
        const dlUsed = getDownloadsUsedCount();
        const dlLimit = ent.downloadLimit === Infinity ? null : ent.downloadLimit;
        const dlPct = dlLimit ? Math.min(100, Math.round((dlUsed / Math.max(1, dlLimit)) * 100)) : (dlUsed ? 35 : 0);
        const passQuota = getEventPassQuota();
        const passPct = passQuota.limit > 0 ? Math.min(100, Math.round((passQuota.used / passQuota.limit) * 100)) : 0;

        const progMap = loadWatchProgressMap();
        const watchedIds = new Set([
            ...(state.recentMovieIds || []).map(Number),
            ...Object.keys(progMap).map(Number)
        ].filter(Boolean));
        const watchedMovies = state.movies.filter((m) => watchedIds.has(Number(m.id)));
        const wishMovies = state.movies.filter((m) => isSaved('USER_WISHLIST_MOVIE', m.id));

        const genreCounts = {};
        [...watchedMovies, ...wishMovies].forEach((m) => {
            const g = String(m.genre || m.format || 'Cinema').trim();
            genreCounts[g] = (genreCounts[g] || 0) + 1;
        });
        const genreEntries = Object.entries(genreCounts).sort((a, b) => b[1] - a[1]).slice(0, 6);
        const maxGenre = Math.max(1, ...genreEntries.map(([, c]) => c));

        const followCount = state.savedItems.filter((s) => s.itemType === 'USER_FOLLOW_BRAND' || s.itemType === 'USER_FOLLOW_MANAGER').length
            + state.talent.filter((t) => Boolean(t.following)).length;

        root.innerHTML = `
            <div class="ew-stats-grid" style="margin-bottom:18px;">
                <article class="ew-stat-card"><div class="ew-stat-head"><span class="ew-stat-label">Titles Watched</span></div><strong class="ew-stat-value">${watchedMovies.length}</strong></article>
                <article class="ew-stat-card"><div class="ew-stat-head"><span class="ew-stat-label">In-App Downloads</span></div><strong class="ew-stat-value">${dlUsed}${dlLimit ? ' / ' + dlLimit : ''}</strong></article>
                <article class="ew-stat-card"><div class="ew-stat-head"><span class="ew-stat-label">Saved &amp; Followed</span></div><strong class="ew-stat-value">${state.savedItems.length + followCount}</strong></article>
            </div>

            <div class="ew-form-grid" style="margin-bottom:18px;">
                <div class="ew-panel">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                        <h3 style="margin:0;">In-App Download Storage</h3>
                        <button type="button" class="ew-link-btn" data-goto-view="downloaded-movies">Manage Downloads →</button>
                    </div>
                    <p class="ew-meta-note" style="margin:6px 0 8px;">${dlLimit ? `${dlUsed} of ${dlLimit} plan downloads used (${dlCount} currently saved offline)` : `${dlUsed} plan downloads used · ${dlCount} saved offline (${esc(ent.downloadLimitLabel)})`}</p>
                    <div class="ew-progress-bar"><div class="ew-progress-fill" style="width:${dlPct}%;"></div></div>
                </div>
            </div>

            <div class="ew-form-grid">
                <div class="ew-panel">
                    <h3 style="margin:0 0 10px;">Top Genres You Enjoy</h3>
                    ${genreEntries.length ? genreEntries.map(([g, cnt]) => `
                        <div class="ew-insight-bar-row">
                            <div style="display:flex;justify-content:space-between;font-size:13px;">
                                <strong>${esc(g)}</strong>
                                <span class="ew-meta-note">${cnt} ${cnt === 1 ? 'title' : 'titles'}</span>
                            </div>
                            <div class="ew-insight-bar-track"><div class="ew-insight-bar-fill" style="width:${Math.round((cnt / maxGenre) * 100)}%;"></div></div>
                        </div>
                    `).join('') : '<p class="ew-meta-note" style="margin:0;">Watch or wishlist movies and trailers to unlock your genre breakdown.</p>'}
                </div>
                <div class="ew-panel">
                    <h3 style="margin:0 0 10px;">Continue Watching &amp; Recent Titles</h3>
                    ${watchedMovies.length ? `<div style="display:grid;gap:8px;">${watchedMovies.slice(0, 5).map((m) => {
                        const pr = progMap[Number(m.id)];
                        const pct = pr && pr.duration > 0 ? Math.min(100, Math.round((pr.currentTime / pr.duration) * 100)) : 0;
                        return `
                        <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;padding:8px 10px;border:1px solid var(--line);border-radius:10px;">
                            <div style="min-width:0;">
                                <strong style="display:block;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(m.title)}</strong>
                                <span class="ew-meta-note">${esc(m.studio)} • ${esc(m.genre || m.format)}${pct > 0 ? ` • ${pct}% watched` : ''}</span>
                            </div>
                            <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-play-movie="${m.id}">▶ Watch</button>
                        </div>`;
                    }).join('')}</div>` : '<p class="ew-meta-note" style="margin:0;">No recent playback history yet. Start watching in Movies &amp; Streaming!</p>'}
                </div>
            </div>
        `;
    }

    function exportUserActivityCsv() {
        const rows = [['Type', 'Code / Reference', 'Title', 'Venue / Studio', 'Amount (INR)', 'Status', 'Date / Slot']];
        (state.bookings || []).forEach((b) => {
            rows.push([
                b.bookingType || 'BOOKING',
                b.ticketCode || b.bookingCode || '',
                b.title || '',
                b.venueOrHost || '',
                String(b.paidAmount || b.amount || 0),
                b.status || '',
                b.scheduledSlot || b.createdAt || ''
            ]);
        });
        (state.subscriptionDashboard?.history || []).forEach((h) => {
            rows.push([
                'SUBSCRIPTION',
                h.invoiceNumber || '',
                `${h.planName || ''} (${h.billingCycle || ''})`,
                'Entertainment World',
                String(h.totalPaid || 0),
                h.status || '',
                h.endDate || ''
            ]);
        });
        const csv = '\uFEFF' + rows.map((r) => r.map((v) => `"${String(v ?? '').replace(/"/g, '""')}"`).join(',')).join('\r\n');
        const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `entertainment-world-user-activity-${todayIso()}.csv`;
        document.body.appendChild(a);
        a.click();
        a.remove();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
        showToast('Activity & bookings exported to CSV!');
    }

    async function refreshBrandVideos() {
        try {
            const res = await fetch('/api/public/brand-videos', { credentials: 'same-origin' });
            if (res.ok) {
                const list = await res.json();
                state.brandVideos = Array.isArray(list) ? list : [];
                renderHome();
                renderPromotions();
            }
        } catch (_) {}
    }

    async function refreshBrandVideos() {
        try {
            const res = await fetch('/api/public/brand-videos', { credentials: 'same-origin' });
            if (res.ok) {
                const list = await res.json();
                state.brandVideos = Array.isArray(list) ? list : [];
                renderHome();
                renderPromotions();
            }
        } catch (_) {}
    }

    async function loadOverview() {
        state.overviewError = '';
        const [subData, brandVideos, eventPosts] = await Promise.all([
            api('/api/subscriptions/my', { cache: 'no-store' }).catch(() => null),
            api('/api/public/brand-videos').catch(() => []),
            api('/api/platform/event-posts?role=USER', { cache: 'no-store' }).catch(() => []),
            window.EWBrandFollow ? window.EWBrandFollow.loadFollowing().catch(() => []) : Promise.resolve([])
        ]);
        state.eventPosts = Array.isArray(eventPosts) ? eventPosts : [];
        state.subscriptionDashboard = subData || null;
        state.subscription = subData?.activeSubscription || null;

        let d;
        try {
            d = await api('/api/users/dashboard/overview', { cache: 'no-store' });
        } catch (err) {
            state.overviewError = err?.message || 'Failed to load dashboard overview';
            renderAll();
            if (!state.subscription && subData && typeof renderSubscriptionGate === 'function') {
                renderSubscriptionGate(subData);
            }
            throw err;
        }
        state.profile = d.profile;
        state.movies = d.movies || [];
        state.promotions = d.promotions || [];
        state.brandVideos = Array.isArray(brandVideos) ? brandVideos : [];
        state.events = d.events || [];
        state.organizerEvents = d.organizerEvents || [];
        state.talent = d.talent || [];
        state.managers = d.managers || [];
        state.savedItems = d.savedItems || [];
        state.bookings = d.bookings || [];
        state.eventPassLimit = d.eventPassLimit != null ? Number(d.eventPassLimit) : null;
        state.eventPriorityLevel = d.eventPriorityLevel || null;
        state.eventPriorityLabel = d.eventPriorityLabel || null;
        state.downloadsUsed = Number(d.downloadsUsed || 0);
        state.notifications = d.notifications || [];
        state.subscriptionDashboard = subData || null;
        state.subscription = subData?.activeSubscription || null;
        try { await syncInAppDownloadsWithSubscription(); } catch (_) {}
        if (window.EWBrandFollow && typeof window.EWBrandFollow.onChange === 'function' && !window._ewUserFollowBound) {
            window._ewUserFollowBound = true;
            window.EWBrandFollow.onChange(() => {
                renderHome();
                renderPromotions();
            });
        }
        renderAll();
    }

    document.addEventListener('click', async (e) => {
        if (e.target.closest('[data-goto-movies]')) {
            switchView('movies');
            return;
        }

        const sub = e.target.closest('.ew-subtab');
        if (sub) {
            sub.parentElement.querySelectorAll('.ew-subtab').forEach((b) => b.classList.remove('active'));
            sub.classList.add('active');
            if (sub.dataset.moviePromoTab) state.tabs.moviePromo = sub.dataset.moviePromoTab;
            if (sub.dataset.promoTab) {
                state.tabs.promo = sub.dataset.promoTab;
                refreshBrandVideos();
            }
            if (sub.dataset.eventTab) state.tabs.event = sub.dataset.eventTab;
            if (sub.dataset.talentTab) state.tabs.talent = sub.dataset.talentTab;
            if (sub.dataset.managerTab) state.tabs.manager = sub.dataset.managerTab;
            if (sub.dataset.bookingTab) state.tabs.booking = sub.dataset.bookingTab;
            if (sub.dataset.wishTab) state.tabs.wish = sub.dataset.wishTab;
            if (sub.dataset.followTab) state.tabs.follow = sub.dataset.followTab;
            if (sub.dataset.notifTab) state.tabs.notif = sub.dataset.notifTab;
            if (sub.dataset.txTab) {
                state.tabs.tx = sub.dataset.txTab;
                if (!state.paymentsLoaded) loadPaymentsData();
            }
            renderAll();
            return;
        }

        const filterStudioBtn = e.target.closest('[data-filter-studio]');
        if (filterStudioBtn) {
            const studioName = filterStudioBtn.dataset.filterStudio || '';
            switchView('movie-promotions');
            const sel = document.getElementById('movie-promo-studio-filter');
            if (sel) sel.value = studioName;
            renderMoviePromotions();
            return;
        }

        const openChatBtn = e.target.closest('[data-open-user-chat]');
        if (openChatBtn) {
            const pid = Number(openChatBtn.dataset.openUserChat);
            if (window.EWWorkflowChat?.openWith) {
                window.EWWorkflowChat.openWith(pid || null);
            } else {
                showToast('Use the Chat button in the bottom-right corner to chat.');
            }
            return;
        }

        const followTalentBtn = e.target.closest('[data-follow-talent]');
        if (followTalentBtn) {
            const id = Number(followTalentBtn.dataset.followTalent);
            const t = state.talent.find((x) => Number(x.id) === id);
            if (!t) return;
            try {
                const res = await api(`/api/platform/follow/${id}`, { method: t.following ? 'DELETE' : 'POST' });
                t.following = Boolean(res.following);
                t.followersCount = Number(res.followersCount ?? t.followersCount ?? 0);
                renderAll();
                if (followTalentBtn.dataset.inModal === '1') openTalentProfileModal(t);
                showToast(t.following ? `Following ${t.name}` : `Unfollowed ${t.name}`);
            } catch (err) { showToast(err.message); }
            return;
        }

        const likeTalentBtn = e.target.closest('[data-like-talent]');
        if (likeTalentBtn) {
            const id = Number(likeTalentBtn.dataset.likeTalent);
            const t = state.talent.find((x) => Number(x.id) === id);
            if (!t) return;
            try {
                const res = await api(`/api/platform/like/${id}`, { method: t.liked ? 'DELETE' : 'POST' });
                t.liked = Boolean(res.liked);
                t.likesCount = Number(res.likesCount ?? t.likesCount ?? 0);
                renderAll();
                if (likeTalentBtn.dataset.inModal === '1') openTalentProfileModal(t);
                showToast(t.liked ? `Liked ${t.name}` : `Removed like for ${t.name}`);
            } catch (err) { showToast(err.message); }
            return;
        }

        const viewTalentBtn = e.target.closest('[data-view-talent]');
        if (viewTalentBtn) {
            const t = state.talent.find((x) => Number(x.id) === Number(viewTalentBtn.dataset.viewTalent));
            if (t) openTalentProfileModal(t);
            return;
        }

        const saveBtn = e.target.closest('[data-toggle-save]');
        if (saveBtn) {
            try {
                await toggleSaved(saveBtn.dataset.toggleSave, saveBtn.dataset.id, saveBtn.dataset.title, saveBtn.dataset.sub);
                showToast('Updated saved list.');
            } catch (err) { showToast(err.message); }
            return;
        }

        const downloadBtn = e.target.closest('[data-download-movie]');
        if (downloadBtn) {
            const movieId = Number(downloadBtn.dataset.downloadMovie);
            const m = state.movies.find((x) => Number(x.id) === movieId);
            if (!m) return;
            try {
                const subData = await api('/api/subscriptions/my').catch(() => null);
                if (subData) state.subscription = subData.activeSubscription || null;
                if (!isSubscriptionActive(state.subscription)) {
                    await syncInAppDownloadsWithSubscription();
                    renderAll();
                    showToast('An active subscription is required to download movies in-app.');
                    return;
                }
                const ent = getPlanEntitlements();
                if (ent.isFree || ent.downloadLimit <= 0) {
                    showToast('In-app movie downloads require Audience Standard or higher.');
                    switchView('subscription');
                    return;
                }
                const currentDlCount = getDownloadsUsedCount();
                if (ent.downloadLimit !== Infinity && currentDlCount >= ent.downloadLimit) {
                    showToast(`Download limit reached (${currentDlCount}/${ent.downloadLimitLabel}). Removed downloads remain counted toward your plan limit.`);
                    return;
                }
                if (!m.videoUrl) {
                    showToast('No video source available to download for this title.');
                    return;
                }
                const confirmed = await confirmMovieDownload(m, ent, currentDlCount);
                if (!confirmed) {
                    return;
                }
                downloadBtn.disabled = true;
                downloadBtn.textContent = 'Downloading...';
                let videoBlob = null;
                const url = String(m.videoUrl || '').trim();
                const isDirectStream = url.startsWith('/uploads/') || url.startsWith('/api/') || /\.(mp4|webm|ogg|mov|m4v)(\?.*)?$/i.test(url);
                if (isDirectStream) {
                    try {
                        const resp = await fetch(url, { credentials: 'include' });
                        if (resp.ok) videoBlob = await resp.blob();
                    } catch (_) {
                        videoBlob = null;
                    }
                }
                const expiresAt = String(state.subscription.endDate).slice(0, 10);
                const record = {
                    storageKey: dlStorageKey(m.id),
                    movieId: Number(m.id),
                    userId: String(state.profile?.id || 'guest'),
                    title: m.title,
                    studio: m.studio,
                    genre: m.genre,
                    format: m.format,
                    desc: m.desc,
                    thumbUrl: m.thumbUrl,
                    videoUrl: m.videoUrl,
                    blob: videoBlob,
                    isOfflineBlob: Boolean(videoBlob),
                    subscriptionId: state.subscription.id,
                    planName: state.subscription.planName || 'Active Plan',
                    expiresAt,
                    downloadedAt: new Date().toISOString()
                };
                await putDownloadRecord(record);
                let recRes;
                try {
                    recRes = await api('/api/users/dashboard/downloads/record', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ movieId: Number(m.id), title: m.title || '' })
                    });
                } catch (recErr) {
                    await deleteDownloadRecord(m.id).catch(() => {});
                    throw recErr;
                }
                state.downloadedMovies[Number(m.id)] = record;
                state.downloadsUsed = recRes && recRes.downloadsUsed != null
                    ? Math.max(Number(state.downloadsUsed || 0), Number(recRes.downloadsUsed))
                    : Math.max(Number(state.downloadsUsed || 0), currentDlCount + 1);
                renderAll();
                showToast(`Downloaded "${m.title}" inside Entertainment World (${state.downloadsUsed}/${ent.downloadLimitLabel} downloads used, valid until ${expiresAt}).`);
            } catch (err) {
                downloadBtn.disabled = false;
                downloadBtn.textContent = '⬇ Download';
                showToast(err.message || 'Could not save movie in-app.');
            }
            return;
        }

        const playDlBtn = e.target.closest('[data-play-downloaded]');
        if (playDlBtn) {
            const movieId = Number(playDlBtn.dataset.playDownloaded);
            const subData = await api('/api/subscriptions/my').catch(() => null);
            if (subData) state.subscription = subData.activeSubscription || null;
            await syncInAppDownloadsWithSubscription();
            const record = state.downloadedMovies[movieId];
            if (!record) {
                renderAll();
                showToast('This downloaded movie has expired with your subscription.');
                return;
            }
            let srcUrl = record.videoUrl;
            if (record.blob) {
                if (activeObjectUrl) URL.revokeObjectURL(activeObjectUrl);
                activeObjectUrl = URL.createObjectURL(record.blob);
                srcUrl = activeObjectUrl;
            }
            if (record.companyId && record.movieId) {
                api(`/api/users/dashboard/views/casting-media/${record.companyId}/${encodeURIComponent(record.movieId)}`, { method: 'POST' }).catch(() => {});
            } else {
                const matched = state.movies.find((x) => Number(x.id) === movieId);
                if (matched?.companyId && matched?.movieId) {
                    api(`/api/users/dashboard/views/casting-media/${matched.companyId}/${encodeURIComponent(matched.movieId)}`, { method: 'POST' }).catch(() => {});
                }
            }
            const playerHtml = buildPopupPlayerHtml(srcUrl);
            openModal(
                `${record.title} (In-App Download)`,
                `${playerHtml}
                 <p style="margin-top:10px;"><strong>${esc(record.studio)}</strong> · <span class="ew-meta-note">${esc(record.genre || 'Movie')}</span></p>
                 <p class="ew-meta-note" style="color:#059669;font-weight:700;">Stored inside Entertainment World only • Plan: ${esc(record.planName)} • Expires on ${esc(record.expiresAt)}</p>
                 <p>${esc(record.desc || '')}</p>`
            );
            return;
        }

        const removeDlBtn = e.target.closest('[data-remove-download]');
        if (removeDlBtn) {
            const movieId = Number(removeDlBtn.dataset.removeDownload);
            try {
                const usedBeforeRemove = getDownloadsUsedCount();
                const removedRec = state.downloadedMovies[movieId];
                await deleteDownloadRecord(movieId);
                delete state.downloadedMovies[movieId];
                state.downloadsUsed = Math.max(Number(state.downloadsUsed || 0), usedBeforeRemove);
                const remRes = await api(`/api/users/dashboard/downloads/${movieId}/remove`, { method: 'POST' }).catch(() => null);
                if (remRes && remRes.downloadsUsed != null) {
                    state.downloadsUsed = Math.max(Number(state.downloadsUsed || 0), Number(remRes.downloadsUsed));
                }
                const ent = getPlanEntitlements();
                renderAll();
                showToast(`Removed "${removedRec?.title || 'movie'}" from offline downloads (${getDownloadsUsedCount()}/${ent.downloadLimitLabel} downloads still counted).`);
            } catch (err) {
                showToast(err.message || 'Could not remove download.');
            }
            return;
        }

        const dlBrandVideoBtn = e.target.closest('[data-download-brand-video]');
        if (dlBrandVideoBtn) {
            const vId = String(dlBrandVideoBtn.dataset.downloadBrandVideo);
            const v = state.brandVideos.find((x) => String(x.id) === vId);
            if (!v || !v.videoUrl) {
                showToast('No video source available to download.');
                return;
            }
            api(`/api/public/brand-videos/${encodeURIComponent(v.id)}/download`, { method: 'POST' })
                .then((d) => {
                    if (d && d.downloadCount != null) {
                        v.downloadCount = Number(d.downloadCount);
                        renderPromotions();
                    }
                })
                .catch(() => {});
            const url = String(v.videoUrl).trim();
            const isDirectStream = url.startsWith('/uploads/') || url.startsWith('/api/') || /\.(mp4|webm|ogg|mov|m4v)(\?.*)?$/i.test(url);
            if (!isDirectStream) {
                window.open(url, '_blank', 'noopener,noreferrer');
                return;
            }
            dlBrandVideoBtn.disabled = true;
            dlBrandVideoBtn.textContent = 'Downloading...';
            try {
                const resp = await fetch(url, { credentials: 'include' });
                if (!resp.ok) throw new Error('Download failed');
                const blob = await resp.blob();
                const objUrl = URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = objUrl;
                a.download = `${String(v.title || 'brand-promo').replace(/[^a-z0-9-_]+/gi, '_')}.mp4`;
                document.body.appendChild(a);
                a.click();
                a.remove();
                setTimeout(() => URL.revokeObjectURL(objUrl), 1500);
                showToast(`Downloaded "${v.title}"`);
            } catch (_) {
                showToast('Could not download video.');
            } finally {
                dlBrandVideoBtn.disabled = false;
                dlBrandVideoBtn.textContent = '⬇ Download';
            }
            return;
        }

        const claimOfferBtn = e.target.closest('[data-claim-brand-offer]');
        if (claimOfferBtn) {
            const offerId = Number(claimOfferBtn.dataset.claimBrandOffer);
            if (!offerId) return;
            claimOfferBtn.disabled = true;
            claimOfferBtn.textContent = 'Claiming...';
            try {
                const res = await api(`/api/offers/${offerId}/claim`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({})
                });
                const matched = state.promotions.find((x) => Number(x.offerId) === offerId);
                if (matched) matched.alreadyClaimed = true;
                showToast(res?.message || 'Offer claimed successfully!');
                await loadOverview().catch(() => renderPromotions());
            } catch (err) {
                claimOfferBtn.disabled = false;
                claimOfferBtn.textContent = 'Claim Offer';
                showToast(err.message || 'Could not claim offer.');
            }
            return;
        }

        const playBrandVideoBtn = e.target.closest('[data-play-brand-video]');
        const rateBrandVideoBtn = e.target.closest('[data-rate-brand-video]');
        if (playBrandVideoBtn || rateBrandVideoBtn) {
            const vId = String((playBrandVideoBtn || rateBrandVideoBtn).dataset.playBrandVideo || (playBrandVideoBtn || rateBrandVideoBtn).dataset.rateBrandVideo);
            const v = state.brandVideos.find((x) => String(x.id) === vId);
            if (!v) return;
            const playerHtml = playBrandVideoBtn && v.videoUrl ? buildPopupPlayerHtml(v.videoUrl) : '';
            const drawBvReviews = (summary) => {
                const list = Array.isArray(summary?.reviews) ? summary.reviews : [];
                const avg = Number(summary?.avgRating || 0).toFixed(1);
                const rCnt = Number(summary?.ratingCount ?? list.length);
                const cCnt = Number(summary?.commentCount ?? list.length);
                v.avgRating = Number(avg);
                v.ratingCount = rCnt;
                v.commentCount = cCnt;
                v.reviews = list;
                const avgEl = document.getElementById('bv-rev-avg');
                const cntEl = document.getElementById('bv-rev-cnt');
                const cmtEl = document.getElementById('bv-cmt-cnt');
                const listEl = document.getElementById('bv-reviews-list');
                if (avgEl) avgEl.textContent = avg;
                if (cntEl) cntEl.textContent = String(rCnt);
                if (cmtEl) cmtEl.textContent = String(cCnt);
                if (listEl) {
                    listEl.innerHTML = list.length ? list.map((r) => `
                        <div style="padding:8px 10px;border:1px solid #e2e8f0;border-radius:8px;background:#fff;">
                            <div style="display:flex;justify-content:space-between;font-size:12px;">
                                <strong>${esc(r.author || 'User')}</strong>
                                <span style="color:#b45309;font-weight:700;">★ ${Number(r.rating || 5)}/5</span>
                            </div>
                            ${r.comment ? `<p style="margin:4px 0 0;font-size:13px;">${esc(r.comment)}</p>` : ''}
                            <div class="ew-meta-note" style="margin-top:4px;">${esc(String(r.createdAt || '').replace('T', ' ').slice(0, 16))}</div>
                        </div>`).join('') : '<p class="ew-meta-note">No ratings or comments yet. Be the first to review!</p>';
                }
            };
            const initReviews = Array.isArray(v.reviews) ? v.reviews : [];
            const initAvg = Number(v.avgRating || 0).toFixed(1);
            const initCnt = Number(v.ratingCount || initReviews.length);
            const initCmt = Number(v.commentCount || initReviews.length);
            openModal(
                `${v.title} — ${v.brandName || 'Brand Partner'}`,
                `${playerHtml}
                 <p style="margin-top:10px;"><strong>${esc(v.brandName || 'Brand Partner')}</strong> · <span class="ew-meta-note">${esc(v.category || 'Promotional Video')}</span></p>
                 ${v.description ? `<p>${esc(v.description)}</p>` : ''}
                 ${buildWhereToBuyHtml(v, { modal: true })}
                 <hr style="margin:14px 0;border:none;border-top:1px solid #e2e8f0;">
                 <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
                     <strong>Audience Rating: ★ <span id="bv-rev-avg">${initAvg}</span> / 5 (<span id="bv-rev-cnt">${initCnt}</span> ratings)</strong>
                     <span class="ew-meta-note"><span id="bv-cmt-cnt">${initCmt}</span> comments</span>
                 </div>
                 <form id="bv-review-form" style="display:grid;gap:8px;margin-bottom:12px;padding:10px;background:#f8fafc;border-radius:10px;">
                     <div style="display:flex;gap:6px;align-items:center;flex-wrap:wrap;">
                         <span style="font-size:13px;font-weight:700;">Your Rating:</span>
                         <div id="bv-star-btns" style="display:flex;gap:4px;">
                             ${[1, 2, 3, 4, 5].map(n => `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm bv-star-pick" data-val="${n}" style="padding:4px 9px;">${n} ★</button>`).join('')}
                         </div>
                         <input type="hidden" id="bv-selected-rating" value="5">
                     </div>
                     <textarea id="bv-comment-inp" class="ew-input" rows="2" placeholder="Write your comment about this brand promo..."></textarea>
                     <div style="display:flex;justify-content:flex-end;">
                         <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">Submit Rating &amp; Comment</button>
                     </div>
                 </form>
                 <div id="bv-reviews-list" style="max-height:220px;overflow-y:auto;display:grid;gap:8px;"><p class="ew-meta-note">Loading comments...</p></div>`
            );
            drawBvReviews(v);
            api(`/api/public/brand-videos/${encodeURIComponent(v.id)}/reviews`)
                .then((summary) => drawBvReviews(summary))
                .catch(() => {});
            document.querySelectorAll('#bv-star-btns .bv-star-pick').forEach((sb) => {
                sb.addEventListener('click', () => {
                    const val = sb.dataset.val;
                    const inp = document.getElementById('bv-selected-rating');
                    if (inp) inp.value = val;
                    document.querySelectorAll('#bv-star-btns .bv-star-pick').forEach((x) => {
                        x.className = Number(x.dataset.val) <= Number(val) ? 'ew-btn ew-btn-primary ew-btn-sm bv-star-pick' : 'ew-btn ew-btn-outline ew-btn-sm bv-star-pick';
                    });
                });
            });
            document.getElementById('bv-review-form')?.addEventListener('submit', async (ev) => {
                ev.preventDefault();
                const rating = Number(document.getElementById('bv-selected-rating')?.value || 5);
                const comment = (document.getElementById('bv-comment-inp')?.value || '').trim();
                try {
                    const summary = await api(`/api/public/brand-videos/${encodeURIComponent(v.id)}/reviews`, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ rating, comment })
                    });
                    const cmtInp = document.getElementById('bv-comment-inp');
                    if (cmtInp) cmtInp.value = '';
                    drawBvReviews(summary);
                    renderPromotions();
                    showToast('Rating & comment saved!');
                } catch (err) {
                    showToast(err.message || 'Could not save rating & comment.');
                }
            });
            return;
        }

        const copyOfferBtn = e.target.closest('[data-copy-offer]');
        if (copyOfferBtn) {
            const code = copyOfferBtn.dataset.copyOffer || '';
            navigator.clipboard?.writeText(code)
                .then(() => showToast(`Offer code "${code}" copied!`))
                .catch(() => showToast(`Offer code: ${code}`));
            return;
        }

        const dlBrandPromoBtn = e.target.closest('[data-download-brand-promo]');
        if (dlBrandPromoBtn) {
            const targetId = String(dlBrandPromoBtn.dataset.downloadBrandPromo);
            const p = state.promotions.find((x) => String(x.id) === targetId);
            if (!p || !p.videoUrl) {
                showToast('No video source available to download.');
                return;
            }
            const url = String(p.videoUrl).trim();
            const isDirectStream = url.startsWith('/uploads/') || url.startsWith('/api/') || /\.(mp4|webm|ogg|mov|m4v)(\?.*)?$/i.test(url);
            if (!isDirectStream) {
                window.open(url, '_blank', 'noopener,noreferrer');
                return;
            }
            dlBrandPromoBtn.disabled = true;
            dlBrandPromoBtn.textContent = 'Downloading...';
            try {
                const resp = await fetch(url, { credentials: 'include' });
                if (!resp.ok) throw new Error('Download failed');
                const blob = await resp.blob();
                const objUrl = URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = objUrl;
                a.download = `${String(p.title || 'brand-promo').replace(/[^a-z0-9-_]+/gi, '_')}.mp4`;
                document.body.appendChild(a);
                a.click();
                a.remove();
                setTimeout(() => URL.revokeObjectURL(objUrl), 1500);
                showToast(`Downloaded "${p.title}"`);
            } catch (_) {
                showToast('Could not download video.');
            } finally {
                dlBrandPromoBtn.disabled = false;
                dlBrandPromoBtn.textContent = '⬇ Download';
            }
            return;
        }

        const viewBrandPromoBtn = e.target.closest('[data-view-brand-promo]');
        const rateBrandPromoBtn = e.target.closest('[data-rate-brand-promo]');
        if (viewBrandPromoBtn || rateBrandPromoBtn) {
            const targetId = String((viewBrandPromoBtn || rateBrandPromoBtn).dataset.viewBrandPromo || (viewBrandPromoBtn || rateBrandPromoBtn).dataset.rateBrandPromo);
            const p = state.promotions.find((x) => String(x.id) === targetId);
            if (!p) return;
            if (viewBrandPromoBtn) {
                api(`/api/users/dashboard/views/brand-promo/${encodeURIComponent(p.id)}`, { method: 'POST' }).catch(() => {});
            }
            const playerHtml = viewBrandPromoBtn && p.videoUrl ? buildPopupPlayerHtml(p.videoUrl) : '';
            const renderBpReviews = () => {
                const list = getBrandPromoReviews(p.id);
                const avg = list.length ? (list.reduce((s, r) => s + Number(r.rating || 0), 0) / list.length).toFixed(1) : '0.0';
                const avgEl = document.getElementById('bp-rev-avg');
                const cntEl = document.getElementById('bp-rev-cnt');
                const cmtEl = document.getElementById('bp-cmt-cnt');
                const listEl = document.getElementById('bp-reviews-list');
                if (avgEl) avgEl.textContent = avg;
                if (cntEl) cntEl.textContent = String(list.length);
                if (cmtEl) cmtEl.textContent = String(list.length);
                if (listEl) {
                    listEl.innerHTML = list.length ? list.map((r) => `
                        <div style="padding:8px 10px;border:1px solid #e2e8f0;border-radius:8px;background:#fff;">
                            <div style="display:flex;justify-content:space-between;font-size:12px;">
                                <strong>${esc(r.author || 'User')}</strong>
                                <span style="color:#b45309;font-weight:700;">★ ${Number(r.rating || 5)}/5</span>
                            </div>
                            ${r.comment ? `<p style="margin:4px 0 0;font-size:13px;">${esc(r.comment)}</p>` : ''}
                            <div class="ew-meta-note" style="margin-top:4px;">${esc(r.createdAt || '')}</div>
                        </div>`).join('') : '<p class="ew-meta-note">No ratings or comments yet. Be the first to review!</p>';
                }
            };
            const initBp = getBrandPromoReviews(p.id);
            const initBpAvg = initBp.length ? (initBp.reduce((s, r) => s + Number(r.rating || 0), 0) / initBp.length).toFixed(1) : '0.0';
            openModal(
                `${p.title} — ${p.brand}`,
                `${playerHtml}
                 <p style="margin-top:10px;"><strong>${esc(p.brand)}</strong> · <span class="ew-meta-note">${esc(p.productCategory || p.platforms || 'Multi-channel')}</span></p>
                 <p>${esc(p.desc || '')}</p>
                 <p class="ew-meta-note">Offer Code: <strong>${esc(p.offerCode || '—')}</strong> • Locations: ${esc(p.targetLocations || 'Pan-India')}${p.offerEndDate ? ` • Valid Until: <strong>${esc(p.offerEndDate)}</strong>` : ''}</p>
                 ${buildWhereToBuyHtml(p, { modal: true })}
                 <hr style="margin:14px 0;border:none;border-top:1px solid #e2e8f0;">
                 <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
                     <strong>Audience Rating: ★ <span id="bp-rev-avg">${initBpAvg}</span> / 5 (<span id="bp-rev-cnt">${initBp.length}</span> ratings)</strong>
                     <span class="ew-meta-note"><span id="bp-cmt-cnt">${initBp.length}</span> comments</span>
                 </div>
                 <form id="bp-review-form" style="display:grid;gap:8px;margin-bottom:12px;padding:10px;background:#f8fafc;border-radius:10px;">
                     <div style="display:flex;gap:6px;align-items:center;flex-wrap:wrap;">
                         <span style="font-size:13px;font-weight:700;">Your Rating:</span>
                         <div id="bp-star-btns" style="display:flex;gap:4px;">
                             ${[1, 2, 3, 4, 5].map(n => `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm bp-star-pick" data-val="${n}" style="padding:4px 9px;">${n} ★</button>`).join('')}
                         </div>
                         <input type="hidden" id="bp-selected-rating" value="5">
                     </div>
                     <textarea id="bp-comment-inp" class="ew-input" rows="2" placeholder="Write your comment about this brand promotion..."></textarea>
                     <div style="display:flex;justify-content:flex-end;">
                         <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">Submit Rating &amp; Comment</button>
                     </div>
                 </form>
                 <div id="bp-reviews-list" style="max-height:220px;overflow-y:auto;display:grid;gap:8px;"></div>`
            );
            renderBpReviews();
            document.querySelectorAll('#bp-star-btns .bp-star-pick').forEach((sb) => {
                sb.addEventListener('click', () => {
                    const val = sb.dataset.val;
                    const inp = document.getElementById('bp-selected-rating');
                    if (inp) inp.value = val;
                    document.querySelectorAll('#bp-star-btns .bp-star-pick').forEach((x) => {
                        x.className = Number(x.dataset.val) <= Number(val) ? 'ew-btn ew-btn-primary ew-btn-sm bp-star-pick' : 'ew-btn ew-btn-outline ew-btn-sm bp-star-pick';
                    });
                });
            });
            document.getElementById('bp-review-form')?.addEventListener('submit', (ev) => {
                ev.preventDefault();
                const rating = Number(document.getElementById('bp-selected-rating')?.value || 5);
                const comment = (document.getElementById('bp-comment-inp')?.value || '').trim();
                const list = getBrandPromoReviews(p.id);
                list.unshift({
                    author: state.profile?.fullName || 'Entertainment World Member',
                    rating,
                    comment,
                    createdAt: new Date().toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' })
                });
                try { localStorage.setItem(`ew_brand_promo_reviews_${p.id}`, JSON.stringify(list)); } catch (_) {}
                const cmtInp = document.getElementById('bp-comment-inp');
                if (cmtInp) cmtInp.value = '';
                renderBpReviews();
                renderPromotions();
                showToast('Rating & comment saved!');
            });
            return;
        }

        const bmsBtn = e.target.closest('[data-bms-check]');
        if (bmsBtn) {
            const title = bmsBtn.dataset.bmsTitle || '';
            const city = bmsBtn.dataset.bmsCity || '';
            const explicitUrl = bmsBtn.dataset.bmsUrl || '';
            const origText = bmsBtn.textContent;
            bmsBtn.disabled = true;
            bmsBtn.textContent = 'Checking BookMyShow…';
            try {
                const qs = new URLSearchParams({ title, city, explicitUrl, live: String(Date.now()) });
                const res = await api(`/api/public/bookmyshow/check?${qs.toString()}`);
                if (res && String(res.status || '').toUpperCase() !== 'UNVERIFIED') {
                    bmsStatusCache.set(`${title}|${city}|${explicitUrl}`, { res, checkedAt: Date.now() });
                } else {
                    bmsStatusCache.delete(`${title}|${city}|${explicitUrl}`);
                }
                applyBmsButtonState(bmsBtn, res);
                const status = String(res.status || 'NOT_AVAILABLE').toUpperCase();
                const targetUrl = res.bookMyShowUrl || buildBookMyShowUrl(title, city, explicitUrl);
                if (status === 'AVAILABLE') {
                    showToast(`🎟️ Tickets available on BookMyShow for ${res.movieTitle || title}!`);
                    openModal('BookMyShow — Tickets Available', `
                        <div style="display:grid;gap:12px;">
                            <div style="padding:10px 12px;border-radius:10px;background:#dcfce7;color:#166534;font-weight:700;">✅ ${esc(res.message)}</div>
                            <div style="display:flex;gap:10px;flex-wrap:wrap;">
                                <a href="${esc(targetUrl)}" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-primary ew-btn-sm" style="text-decoration:none;">🎟️ Book Tickets on BookMyShow ↗</a>
                            </div>
                        </div>`);
                } else if (status === 'NOT_AVAILABLE') {
                    showToast(`Movie tickets not released on BookMyShow yet.`);
                    openModal('BookMyShow — Tickets Not Released', `
                        <div style="display:grid;gap:12px;">
                            <div style="padding:10px 12px;border-radius:10px;background:#fee2e2;color:#991b1b;font-weight:700;">❌ ${esc(res.message || 'Tickets are not released on BookMyShow yet.')}</div>
                            <p class="ew-meta-note" style="margin:0;">We checked BookMyShow live and tickets for this title have not been released for booking yet.</p>
                            <div><a href="${esc(targetUrl)}" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-outline ew-btn-sm" style="text-decoration:none;">Check Manually on BookMyShow ↗</a></div>
                        </div>`);
                } else {
                    openModal('BookMyShow — Live Verification', `
                        <div style="display:grid;gap:12px;">
                            <div style="padding:10px 12px;border-radius:10px;background:#fef3c7;color:#92400e;font-weight:700;">ℹ️ ${esc(res.message)}</div>
                            <div><a href="${esc(targetUrl)}" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-primary ew-btn-sm" style="text-decoration:none;">Check Manually on BookMyShow ↗</a></div>
                        </div>`);
                }
            } catch (err) {
                showToast(err.message || 'Could not check BookMyShow.');
            } finally {
                bmsBtn.disabled = false;
                const cachedEntry = bmsStatusCache.get(`${title}|${city}|${explicitUrl}`);
                if (cachedEntry?.res) {
                    applyBmsButtonState(bmsBtn, cachedEntry.res);
                } else {
                    bmsBtn.textContent = origText;
                }
            }
            return;
        }

        const playBtn = e.target.closest('[data-play-movie]');
        const rateBtn = e.target.closest('[data-rate-movie]');
        if (playBtn || rateBtn) {
            const targetMovieId = Number((playBtn || rateBtn).dataset.playMovie || (playBtn || rateBtn).dataset.rateMovie);
            const m = state.movies.find((x) => Number(x.id) === targetMovieId);
            if (!m) return;
            if (playBtn && getPlanEntitlements().isFree && moviePromoKind(m) === null) {
                showToast('Full movie streaming requires Audience Standard or higher. Upgrade your plan to watch.');
                switchView('subscription');
                return;
            }
            if (playBtn) {
                state.lastWatchedMovieId = Number(m.id);
                state.recentMovieIds = [Number(m.id), ...state.recentMovieIds.filter((x) => x !== Number(m.id))].slice(0, 6);
                if (m.companyId && m.movieId) {
                    api(`/api/users/dashboard/views/casting-media/${m.companyId}/${encodeURIComponent(m.movieId)}`, { method: 'POST' }).catch(() => {});
                }
                renderHome();
                renderMovies();
            }
            const player = playBtn ? (typeof buildPopupPlayerHtml === 'function' ? buildPopupPlayerHtml(m.videoUrl) : `<video controls autoplay style="width:100%;max-height:320px;border-radius:12px;background:#000;" src="${esc(m.videoUrl)}"></video>`) : '';

            const relatedMovies = playBtn ? getRelatedMovies(m, 4) : [];
            const relatedMoviesHtml = relatedMovies.length ? `
                <hr style="margin:14px 0;border:none;border-top:1px solid #e2e8f0;">
                <div id="mv-related-box">
                    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
                        <strong style="font-size:14px;">Suggested Related Movies &amp; Shows</strong>
                        <span class="ew-meta-note">${esc(m.genre || m.format || 'Recommended')}</span>
                    </div>
                    <div style="display:grid;grid-template-columns:repeat(auto-fill,minmax(160px,1fr));gap:10px;">
                        ${relatedMovies.map(relatedMovieMiniCardHtml).join('')}
                    </div>
                </div>
            ` : '';

            const canReview = Boolean(m.companyId && m.movieId);
            const reviewBoxHtml = canReview ? `
                <hr style="margin:14px 0;border:none;border-top:1px solid #e2e8f0;">
                <div id="mv-rev-summary" style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
                    <strong>Audience Rating: ★ <span id="mv-rev-avg">${Number(m.avgRating || 0).toFixed(1)}</span> / 5 (<span id="mv-rev-cnt">${Number(m.ratingCount || 0)}</span> ratings)</strong>
                    <span class="ew-meta-note"><span id="mv-cmt-cnt">${Number(m.commentCount || 0)}</span> comments</span>
                </div>
                <form id="mv-review-form" style="display:grid;gap:8px;margin-bottom:12px;padding:10px;background:#f8fafc;border-radius:10px;">
                    <div style="display:flex;gap:6px;align-items:center;flex-wrap:wrap;">
                        <span style="font-size:13px;font-weight:700;">Your Rating:</span>
                        <div id="mv-star-btns" style="display:flex;gap:4px;">
                            ${[1, 2, 3, 4, 5].map(n => `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm mv-star-pick" data-val="${n}" style="padding:4px 9px;">${n} ★</button>`).join('')}
                        </div>
                        <input type="hidden" id="mv-selected-rating" value="5">
                    </div>
                    <textarea id="mv-comment-inp" class="ew-input" rows="2" placeholder="Write your comment or review about this movie..."></textarea>
                    <div style="display:flex;justify-content:flex-end;">
                        <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">Submit Rating &amp; Comment</button>
                    </div>
                </form>
                <div id="mv-reviews-list" style="max-height:220px;overflow-y:auto;display:grid;gap:8px;"><p class="ew-meta-note">Loading comments...</p></div>
            ` : '';

            openModal(m.title, `${player}<div id="mv-up-next-banner" hidden style="margin-top:10px;padding:10px 12px;border-radius:10px;background:#0f172a;color:#fff;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;"></div><p style="margin-top:10px;"><strong>${esc(m.studio)}</strong> · <span class="ew-meta-note">${esc(m.genre || 'Movie')}</span></p><p>${esc(m.desc || '')}</p>${relatedMoviesHtml}${reviewBoxHtml}`);

            if (playBtn) {
                const videoEl = document.querySelector('#user-modal-body video');
                if (videoEl) {
                    const savedProg = loadWatchProgressMap()[String(m.id)];
                    if (savedProg && Number(savedProg.currentTime) >= 5) {
                        videoEl.addEventListener('loadedmetadata', () => {
                            if (videoEl.duration && savedProg.currentTime < videoEl.duration - 3) {
                                videoEl.currentTime = Number(savedProg.currentTime);
                            }
                        }, { once: true });
                    }
                    let lastSavedAt = 0;
                    videoEl.addEventListener('timeupdate', () => {
                        const now = Date.now();
                        if (now - lastSavedAt > 2000) {
                            lastSavedAt = now;
                            saveMovieWatchProgress(m.id, videoEl.currentTime, videoEl.duration);
                        }
                    });
                    videoEl.addEventListener('ended', () => {
                        saveMovieWatchProgress(m.id, 0, videoEl.duration);
                        renderMovies();
                        const nextMovie = relatedMovies[0];
                        const upNextEl = document.getElementById('mv-up-next-banner');
                        if (nextMovie && upNextEl) {
                            let secs = 5;
                            upNextEl.hidden = false;
                            const drawUpNext = () => {
                                upNextEl.innerHTML = `
                                    <span style="font-size:13px;">Up Next in <strong>${secs}s</strong>: <strong>${esc(nextMovie.title)}</strong></span>
                                    <div style="display:flex;gap:6px;">
                                        <button type="button" id="mv-upnext-now" class="ew-btn ew-btn-primary ew-btn-sm">Watch Now</button>
                                        <button type="button" id="mv-upnext-cancel" class="ew-btn ew-btn-outline ew-btn-sm" style="color:#fff;border-color:rgba(255,255,255,0.4);">Cancel</button>
                                    </div>`;
                                document.getElementById('mv-upnext-now')?.addEventListener('click', () => {
                                    clearInterval(timer);
                                    document.querySelector(`#mv-related-box [data-play-movie="${nextMovie.id}"]`)?.click();
                                });
                                document.getElementById('mv-upnext-cancel')?.addEventListener('click', () => {
                                    clearInterval(timer);
                                    upNextEl.hidden = true;
                                });
                            };
                            drawUpNext();
                            const timer = setInterval(() => {
                                if (document.getElementById('user-modal-backdrop')?.hidden) {
                                    clearInterval(timer);
                                    return;
                                }
                                secs -= 1;
                                if (secs <= 0) {
                                    clearInterval(timer);
                                    document.querySelector(`#mv-related-box [data-play-movie="${nextMovie.id}"]`)?.click();
                                } else {
                                    drawUpNext();
                                }
                            }, 1000);
                        }
                    });
                }
            }

            if (canReview) {
                let chosenRating = 5;
                const highlightStars = (val) => {
                    chosenRating = val;
                    document.getElementById('mv-selected-rating').value = String(val);
                    document.querySelectorAll('.mv-star-pick').forEach(btn => {
                        const active = Number(btn.dataset.val) <= val;
                        btn.style.background = active ? '#f59e0b' : '';
                        btn.style.color = active ? '#fff' : '';
                        btn.style.borderColor = active ? '#f59e0b' : '';
                    });
                };
                highlightStars(5);
                document.querySelectorAll('.mv-star-pick').forEach(btn => btn.addEventListener('click', () => highlightStars(Number(btn.dataset.val))));

                const renderReviewsList = (data) => {
                    m.avgRating = data.avgRating || 0;
                    m.ratingCount = data.ratingCount || 0;
                    m.commentCount = data.commentCount || 0;
                    const avgEl = document.getElementById('mv-rev-avg');
                    const cntEl = document.getElementById('mv-rev-cnt');
                    const cmtEl = document.getElementById('mv-cmt-cnt');
                    if (avgEl) avgEl.textContent = Number(m.avgRating).toFixed(1);
                    if (cntEl) cntEl.textContent = String(m.ratingCount);
                    if (cmtEl) cmtEl.textContent = String(m.commentCount);
                    const listBox = document.getElementById('mv-reviews-list');
                    if (listBox) {
                        const revs = data.reviews || [];
                        listBox.innerHTML = revs.length ? revs.map(r => `
                            <div style="padding:8px 10px;border:1px solid #e2e8f0;border-radius:8px;font-size:13px;">
                                <div style="display:flex;justify-content:space-between;gap:8px;">
                                    <strong>${esc(r.reviewerName)} <small style="color:#64748b;">(${esc(r.reviewerRole)})</small></strong>
                                    ${r.rating ? `<span style="color:#b45309;font-weight:700;">${'★'.repeat(r.rating)} (${r.rating}/5)</span>` : ''}
                                </div>
                                ${r.commentText ? `<div style="margin-top:4px;">${esc(r.commentText)}</div>` : ''}
                                <div style="font-size:11px;color:#94a3b8;margin-top:2px;">${esc(String(r.createdAt || '').replace('T', ' ').slice(0, 16))}</div>
                            </div>`).join('') : '<p class="ew-meta-note">No ratings or comments yet. Be the first to rate!</p>';
                    }
                    renderMovies();
                };

                api(`/api/movies/${m.companyId}/${encodeURIComponent(m.movieId)}/reviews`).then(renderReviewsList).catch(() => {});

                document.getElementById('mv-review-form')?.addEventListener('submit', async (ev) => {
                    ev.preventDefault();
                    try {
                        const res = await api(`/api/movies/${m.companyId}/${encodeURIComponent(m.movieId)}/reviews`, {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({
                                rating: chosenRating,
                                commentText: document.getElementById('mv-comment-inp')?.value || '',
                                movieTitle: m.title
                            })
                        });
                        if (document.getElementById('mv-comment-inp')) document.getElementById('mv-comment-inp').value = '';
                        renderReviewsList(res);
                        showToast('Thank you! Your rating and comment have been published.');
                    } catch (err) {
                        showToast(err.message);
                    }
                });
            }
            return;
        }

        const likeEpBtn = e.target.closest('[data-like-event-post]');
        if (likeEpBtn) {
            const pid = likeEpBtn.dataset.likeEventPost;
            try {
                await api(`/api/platform/event-posts/${pid}/like`, { method: 'POST' });
                await loadOverview();
            } catch (err) { showToast(err.message); }
            return;
        }

        const eventPhotoBtn = e.target.closest('[data-view-event-photos]');
        if (eventPhotoBtn) {
            const ev = allEvents().find((x) => String(x.id) === String(eventPhotoBtn.dataset.viewEventPhotos));
            const photos = ev && Array.isArray(ev.photos) && ev.photos.length ? ev.photos : (ev?.imageUrl ? [ev.imageUrl] : []);
            if (ev && photos.length) {
                openModal(`${ev.title} — Photos`, `
                    <p class="ew-meta-note" style="margin-bottom:10px;">${esc(ev.venue || ev.city || '')} • ${esc(ev.date || '')} • Organized by ${esc(ev.organizer || '')}</p>
                    <div style="display:grid;grid-template-columns:repeat(auto-fill,minmax(160px,1fr));gap:10px;">
                        ${photos.map((u) => `<a href="${esc(u)}" target="_blank" rel="noopener"><img src="${esc(u)}" alt="${esc(ev.title)}" style="width:100%;height:140px;object-fit:cover;border-radius:10px;"></a>`).join('')}
                    </div>`);
            }
            return;
        }

        const bookBtn = e.target.closest('[data-book-event]');
        if (bookBtn) {
            showToast('Organizer Event Passes workflow is disabled.');
            return;
            const ev = state.events.find((x) => Number(x.id) === Number(bookBtn.dataset.bookEvent));
            if (!ev) return;
            const quota = getEventPassQuota();
            const ent = getPlanEntitlements();
            const hasPriorityAccess = ent.isVip || ent.isPremium;
            const eventRemaining = Number(ev.passesRemaining != null ? ev.passesRemaining : (ev.passTotalQuantity != null ? ev.passTotalQuantity : 100));
            const vipReserved = Number(ev.vipReserved || 0);
            const eventBookable = hasPriorityAccess ? eventRemaining : Math.max(0, eventRemaining - vipReserved);
            const planRemaining = Math.max(0, quota.limit - quota.used);
            const remaining = Math.min(planRemaining, eventBookable);
            if (quota.limit <= 0) {
                showToast('Event pass booking requires Audience Standard, Premium, or VIP Pro plan.');
                return;
            }
            if (planRemaining <= 0) {
                showToast(`Event pass limit reached (${quota.used}/${quota.limit}). Upgrade your plan in My Subscription to book more passes.`);
                return;
            }
            if (eventBookable <= 0) {
                showToast(`Only the final ${vipReserved} VIP / Premium Priority passes remain for ${ev.title}. Upgrade your plan for priority booking.`);
                return;
            }
            const p = state.profile || {};
            const unitPrice = Number(ev.price || 0);
            openModal(`${hasPriorityAccess ? '⚡ Priority Book Event Pass' : 'Book Event Pass'} — ${ev.title}`, `
                <form id="book-event-pass-form" class="ew-form-grid">
                    <div class="ew-field ew-field-full">
                        <p class="ew-meta-note" style="margin:0;">${esc(ev.venue || ev.city || '')} • ${esc(ev.date || '')} ${esc(ev.time || '')} • <strong>${unitPrice > 0 ? '₹' + unitPrice.toLocaleString('en-IN') + ' / pass' : 'Free Pass'}</strong>${ev.mapLink ? ` • <a href="${esc(ev.mapLink)}" target="_blank" rel="noopener noreferrer" style="color:#0369a1;font-weight:700;">📍 Open GPS Map ↗</a>` : ''}</p>
                        <p class="ew-meta-note" style="margin:4px 0 0;color:#4338ca;font-weight:700;">Plan Quota (${esc(quota.tier)}): ${planRemaining} of ${quota.limit} passes remaining • ${esc(quota.priorityLabel)}</p>
                        <p class="ew-meta-note" style="margin:2px 0 0;">Event Inventory: ${eventRemaining} total left${(!hasPriorityAccess && vipReserved > 0) ? ` (${vipReserved} reserved for Premium & VIP Pro — ${eventBookable} available for Standard)` : ''}</p>
                    </div>
                    <div class="ew-field ew-field-full">
                        <label for="bep-guests">Number of Guests (Max ${remaining} allowed now) *</label>
                        <input id="bep-guests" class="ew-input" type="number" min="1" max="${remaining}" value="1" required>
                    </div>
                    <div id="bep-members-container" class="ew-field ew-field-full" style="display:flex;flex-direction:column;gap:12px;"></div>
                    <div class="ew-field ew-field-full" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;padding-top:6px;border-top:1px solid #e2e8f0;">
                        <strong id="bep-total-summary" style="font-size:14px;">${unitPrice > 0 ? `Total: ₹${unitPrice.toLocaleString('en-IN')} (1 Pass)` : 'Total: Free (1 Pass)'}</strong>
                        <div style="display:flex;gap:8px;">
                            <button type="button" id="bep-cancel-btn" class="ew-btn ew-btn-outline ew-btn-sm">Cancel</button>
                            <button type="submit" id="bep-submit-btn" class="ew-btn ew-btn-primary ew-btn-sm">${unitPrice > 0 ? `Pay ₹${unitPrice.toLocaleString('en-IN')} & Book` : 'Confirm Event Pass'}</button>
                        </div>
                    </div>
                </form>
            `);

            const membersContainer = document.getElementById('bep-members-container');
            const guestsInput = document.getElementById('bep-guests');
            const totalEl = document.getElementById('bep-total-summary');
            const submitBtnEl = document.getElementById('bep-submit-btn');

            const renderMemberForms = (count) => {
                const n = Math.max(1, Math.min(remaining, Number(count || 1)));
                const prevValues = [];
                if (membersContainer) {
                    membersContainer.querySelectorAll('[data-member-idx]').forEach((box) => {
                        const idx = Number(box.dataset.memberIdx);
                        prevValues[idx] = {
                            name: box.querySelector('.bep-m-name')?.value || '',
                            phone: box.querySelector('.bep-m-phone')?.value || '',
                            email: box.querySelector('.bep-m-email')?.value || '',
                            note: box.querySelector('.bep-m-note')?.value || ''
                        };
                    });
                    membersContainer.innerHTML = Array.from({ length: n }, (_, i) => {
                        const prev = prevValues[i] || {};
                        const defName = prev.name || (i === 0 ? (p.fullName || '') : '');
                        const defPhone = prev.phone || (i === 0 ? (p.phone || '') : '');
                        const defEmail = prev.email || (i === 0 ? (p.email || '') : '');
                        const defNote = prev.note || '';
                        return `
                            <div data-member-idx="${i}" style="padding:12px;border:1px solid #e2e8f0;border-radius:10px;background:#f8fafc;">
                                <div style="font-weight:700;font-size:13px;margin-bottom:8px;color:#0f172a;">Member ${i + 1}${i === 0 ? ' (Primary)' : ''}</div>
                                <div class="ew-form-grid">
                                    <div class="ew-field">
                                        <label>Full Name *</label>
                                        <input class="ew-input bep-m-name" type="text" required value="${esc(defName)}" placeholder="Member ${i + 1} full name">
                                    </div>
                                    <div class="ew-field">
                                        <label>Mobile Number *</label>
                                        <input class="ew-input bep-m-phone" type="tel" required value="${esc(defPhone)}" placeholder="Mobile number">
                                    </div>
                                    <div class="ew-field">
                                        <label>Email Address ${i === 0 ? '*' : ''}</label>
                                        <input class="ew-input bep-m-email" type="email" ${i === 0 ? 'required' : ''} value="${esc(defEmail)}" placeholder="Email address">
                                    </div>
                                    <div class="ew-field">
                                        <label>ID Proof / Note</label>
                                        <input class="ew-input bep-m-note" type="text" value="${esc(defNote)}" placeholder="e.g., Govt ID / Seat note">
                                    </div>
                                </div>
                            </div>`;
                    }).join('');
                }
                const total = unitPrice * n;
                const passWord = n === 1 ? 'Pass' : 'Passes';
                if (totalEl) {
                    totalEl.textContent = unitPrice > 0
                        ? `Total: ₹${total.toLocaleString('en-IN')} (${n} ${passWord})`
                        : `Total: Free (${n} ${passWord})`;
                }
                if (submitBtnEl) {
                    submitBtnEl.textContent = unitPrice > 0
                        ? `Pay ₹${total.toLocaleString('en-IN')} & Book (${n})`
                        : `Confirm ${n} Event ${passWord}`;
                }
            };

            renderMemberForms(1);
            guestsInput?.addEventListener('input', () => renderMemberForms(guestsInput.value));
            guestsInput?.addEventListener('change', () => {
                const clamped = Math.max(1, Math.min(remaining, Number(guestsInput.value || 1)));
                guestsInput.value = String(clamped);
                renderMemberForms(clamped);
            });

            document.getElementById('bep-cancel-btn')?.addEventListener('click', closeModal);
            document.getElementById('book-event-pass-form')?.addEventListener('submit', async (formEv) => {
                formEv.preventDefault();
                const guestCount = Math.max(1, Math.min(remaining, Number(guestsInput?.value || 1)));
                const members = [];
                membersContainer?.querySelectorAll('[data-member-idx]').forEach((box, idx) => {
                    members.push({
                        index: idx + 1,
                        name: (box.querySelector('.bep-m-name')?.value || '').trim(),
                        phone: (box.querySelector('.bep-m-phone')?.value || '').trim(),
                        email: (box.querySelector('.bep-m-email')?.value || '').trim(),
                        note: (box.querySelector('.bep-m-note')?.value || '').trim()
                    });
                });
                const primary = members[0] || { name: p.fullName || 'Guest', phone: p.phone || '', email: p.email || '', note: '' };
                if (!primary.name) return;
                const extraMembers = members.slice(1).map((m) =>
                    `Member ${m.index}: ${m.name} (${m.phone}${m.email ? ', ' + m.email : ''}${m.note ? ', ' + m.note : ''})`
                );
                const notesSummary = [
                    `Guests: ${guestCount}`,
                    `Attendee: ${primary.name}`,
                    primary.phone ? `Phone: ${primary.phone}` : '',
                    primary.email ? `Email: ${primary.email}` : '',
                    primary.note ? `Note: ${primary.note}` : '',
                    ...extraMembers
                ].filter(Boolean).join(' | ');

                const totalAmount = unitPrice > 0 ? unitPrice * guestCount : 0;
                closeModal();
                try {
                    if (totalAmount > 0) {
                        if (!window.EWRazorpay) {
                            throw new Error('Razorpay checkout script is not loaded.');
                        }
                        await window.EWRazorpay.checkout({
                            amount: totalAmount,
                            currency: 'INR',
                            receipt: `evt_pass_${ev.id}`,
                            description: `Event Pass (${guestCount}): ${ev.title}`,
                            buttonEl: bookBtn,
                            metadata: {
                                moduleType: 'EVENT_PASS',
                                targetId: ev.id,
                                title: ev.title,
                                venueOrHost: `${ev.venue} (${ev.organizer})`,
                                scheduledSlot: `${ev.date} ${ev.time}`.trim(),
                                guestCount,
                                notes: notesSummary
                            }
                        });
                        showToast(`Razorpay payment verified & ${guestCount} Event Pass(es) confirmed!`);
                    } else {
                        await api('/api/users/dashboard/bookings', {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({
                                bookingType: 'EVENT_PASS',
                                targetId: ev.id,
                                title: ev.title,
                                venueOrHost: `${ev.venue} (${ev.organizer})`,
                                scheduledSlot: `${ev.date} ${ev.time}`.trim(),
                                guestCount,
                                amount: 0,
                                notes: notesSummary
                            })
                        });
                        showToast(`${guestCount} free event pass(es) confirmed!`);
                    }
                    await loadOverview();
                } catch (err) {
                    if (err && err.cancelled) return;
                    showToast(err.message);
                }
            });
            return;
        }

        function openManagerProfileModal(m) {
            if (!m) return;
            const priceLabel = Number(m.startingPrice || 0) > 0 ? `₹${Number(m.startingPrice).toLocaleString('en-IN')}` : 'Price on Enquiry';
            const facsHtml = (m.facilities || []).length
                ? `<div style="display:flex;flex-wrap:wrap;gap:6px;margin-top:6px;">${m.facilities.map((f) => `<span class="ew-media-pill" style="background:#f1f5f9;color:#0f172a;">✓ ${esc(f)}</span>`).join('')}</div>`
                : '<p class="ew-meta-note">Standard Event Management Package</p>';
            const eventsHtml = (m.events || []).length
                ? m.events.map((ev) => `
                    <div style="padding:8px 10px;border:1px solid #e2e8f0;border-radius:8px;font-size:13px;">
                        <strong>${esc(ev.title)}</strong> <span class="ew-meta-note">(${esc(ev.eventType || 'Event')})</span>
                        <div class="ew-meta-note">${esc(ev.city || '')}${ev.date ? ' • ' + esc(ev.date) : ''}${Number(ev.budget || 0) > 0 ? ' • Budget: ₹' + Number(ev.budget).toLocaleString('en-IN') : ''}</div>
                        ${ev.requirements ? `<div style="margin-top:3px;font-size:12px;color:#475569;">Facilities: ${esc(ev.requirements)}</div>` : ''}
                    </div>`).join('')
                : '<p class="ew-meta-note">No public events listed yet.</p>';
            openModal(
                `${m.name} — Company Profile`,
                `<p class="ew-meta-note" style="margin:0 0 8px;">${esc(m.specialization || 'Event Management')} • ${esc([m.area, m.city].filter(Boolean).join(', '))} • Starting Price: <strong>${priceLabel}</strong></p>
                 ${m.desc ? `<p style="font-size:13.5px;">${esc(m.desc)}</p>` : ''}
                 ${m.address ? `<p class="ew-meta-note">📍 ${esc(m.address)}</p>` : ''}
                 ${(m.contactNumber || m.email || m.website) ? `<p class="ew-meta-note">${m.contactNumber ? '📞 ' + esc(m.contactNumber) + ' ' : ''}${m.email ? '• ✉ ' + esc(m.email) + ' ' : ''}${m.website ? `• <a href="${esc(m.website)}" target="_blank" rel="noopener noreferrer">Website ↗</a>` : ''}</p>` : ''}
                 <hr style="margin:12px 0;border:none;border-top:1px solid #e2e8f0;">
                 <strong style="font-size:14px;">Package Facilities Provided</strong>
                 ${facsHtml}
                 <hr style="margin:12px 0;border:none;border-top:1px solid #e2e8f0;">
                 <strong style="font-size:14px;">Managed Events (${Number(m.eventsCount || 0)})</strong>
                 <div style="display:grid;gap:8px;margin-top:8px;">${eventsHtml}</div>
                 ${m.id ? `<div class="ew-card-actions" style="margin-top:14px;">
                     <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-enquire-mgr="${m.id}">Send Enquiry</button>
                     ${m.contactNumber ? `<a class="ew-btn ew-btn-outline ew-btn-sm" target="_blank" rel="noopener noreferrer" href="https://wa.me/${String(m.contactNumber).replace(/\D/g, '').length === 10 ? '91' + String(m.contactNumber).replace(/\D/g, '') : String(m.contactNumber).replace(/\D/g, '')}?text=${encodeURIComponent('Hi ' + m.name + ', I found your profile on Entertainment World and would like to enquire about an event.')}">WhatsApp ↗</a>` : ''}
                     <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-compare-mgr="${m.id}">Compare Same Type</button>
                 </div>` : ''}`
            );
        }

        const viewEventCompanyBtn = e.target.closest('[data-view-event-company]');
        const eventCardEl = !e.target.closest('button, a, input') ? e.target.closest('[data-event-card]') : null;
        if (viewEventCompanyBtn || eventCardEl) {
            const evId = Number(viewEventCompanyBtn ? viewEventCompanyBtn.dataset.viewEventCompany : eventCardEl.dataset.eventCard);
            const ev = allEvents().find((x) => Number(x.id) === evId);
            if (!ev) return;
            const mgr = state.managers.find((x) => (ev.organizerId != null && Number(x.id) === Number(ev.organizerId)) || String(x.name || '').toLowerCase() === String(ev.organizer || '').toLowerCase());
            openManagerProfileModal(mgr || {
                id: ev.organizerId || null,
                name: ev.organizer || 'Event Organizer',
                city: ev.city || 'India',
                specialization: ev.eventType || 'Event Management',
                desc: ev.desc || '',
                startingPrice: ev.price || 0,
                eventsCount: 1,
                facilities: [],
                events: [ev]
            });
            return;
        }

        const viewMgrBtn = e.target.closest('[data-view-manager]');
        if (viewMgrBtn) {
            const m = state.managers.find((x) => Number(x.id) === Number(viewMgrBtn.dataset.viewManager));
            openManagerProfileModal(m);
            return;
        }

        const enqBtn = e.target.closest('[data-enquire-mgr]');
        if (enqBtn) {
            const m = state.managers.find((x) => Number(x.id) === Number(enqBtn.dataset.enquireMgr));
            if (!m) return;
            const p = state.profile || {};
            const defaultDate = new Date(Date.now() + 7 * 86400000).toISOString().slice(0, 10);
            openModal(`Send Enquiry — ${m.name}`, `
                <form id="mgr-enquiry-form" class="ew-form-grid">
                    <div class="ew-field ew-field-full">
                        <p class="ew-meta-note" style="margin:0;">Fill in your event details. This enquiry will be sent directly to <strong>${esc(m.name)}</strong>.</p>
                    </div>
                    <div class="ew-field">
                        <label for="enq-name">Your Name *</label>
                        <input id="enq-name" class="ew-input" type="text" required value="${esc(p.fullName || '')}" placeholder="Full name">
                    </div>
                    <div class="ew-field">
                        <label for="enq-phone">Phone Number *</label>
                        <input id="enq-phone" class="ew-input" type="tel" required value="${esc(p.phone || '')}" placeholder="Mobile number">
                    </div>
                    <div class="ew-field">
                        <label for="enq-email">Email Address *</label>
                        <input id="enq-email" class="ew-input" type="email" required value="${esc(p.email || '')}" placeholder="Email">
                    </div>
                    <div class="ew-field">
                        <label for="enq-type">Event Type *</label>
                        <select id="enq-type" class="ew-select" required>
                            <option value="Wedding">Wedding</option>
                            <option value="Corporate Event">Corporate Event</option>
                            <option value="Birthday / Private Party">Birthday / Private Party</option>
                            <option value="Concert / Live Show">Concert / Live Show</option>
                            <option value="Film Premiere / Launch">Film Premiere / Launch</option>
                            <option value="Other">Other</option>
                        </select>
                    </div>
                    <div class="ew-field">
                        <label for="enq-date">Preferred Event Date *</label>
                        <input id="enq-date" class="ew-input" type="date" required value="${defaultDate}">
                    </div>
                    <div class="ew-field">
                        <label for="enq-city">City / Venue *</label>
                        <input id="enq-city" class="ew-input" type="text" required value="${esc(p.city || m.city || '')}" placeholder="Event city or venue">
                    </div>
                    <div class="ew-field">
                        <label for="enq-location-url">Location Map / URL Link</label>
                        <input id="enq-location-url" class="ew-input" type="url" placeholder="https://maps.google.com/...">
                    </div>
                    <div class="ew-field">
                        <label for="enq-guests">Expected Guests</label>
                        <input id="enq-guests" class="ew-input" type="number" min="1" value="150" placeholder="e.g., 150">
                    </div>
                    <div class="ew-field">
                        <label for="enq-budget">Estimated Budget (₹ INR)</label>
                        <input id="enq-budget" class="ew-input" type="number" min="0" value="${Number(m.startingPrice || 50000)}" placeholder="e.g., 50000">
                    </div>
                    <div class="ew-field ew-field-full">
                        <label for="enq-notes">Requirements / Message</label>
                        <textarea id="enq-notes" class="ew-textarea" rows="3" placeholder="Stage, sound, decor, catering, or special requests..."></textarea>
                    </div>
                    <div class="ew-field ew-field-full" style="display:flex;gap:8px;justify-content:flex-end;">
                        <button type="button" id="enq-cancel-btn" class="ew-btn ew-btn-outline ew-btn-sm">Cancel</button>
                        <button type="submit" id="enq-submit-btn" class="ew-btn ew-btn-primary ew-btn-sm">Submit Enquiry</button>
                    </div>
                </form>
            `);
            document.getElementById('enq-cancel-btn')?.addEventListener('click', closeModal);
            document.getElementById('mgr-enquiry-form')?.addEventListener('submit', async (ev) => {
                ev.preventDefault();
                const submitBtn = document.getElementById('enq-submit-btn');
                if (submitBtn) { submitBtn.disabled = true; submitBtn.textContent = 'Sending...'; }
                const clientName = (document.getElementById('enq-name')?.value || '').trim();
                const clientPhone = (document.getElementById('enq-phone')?.value || '').trim();
                const clientEmail = (document.getElementById('enq-email')?.value || '').trim();
                const eventType = document.getElementById('enq-type')?.value || 'Event';
                const slot = document.getElementById('enq-date')?.value || defaultDate;
                const city = (document.getElementById('enq-city')?.value || '').trim();
                const locationUrl = (document.getElementById('enq-location-url')?.value || '').trim();
                const guests = document.getElementById('enq-guests')?.value || '';
                const budget = Number(document.getElementById('enq-budget')?.value || 0);
                const msg = (document.getElementById('enq-notes')?.value || '').trim();
                const notesSummary = [
                    `Client: ${clientName}`,
                    clientPhone ? `Phone: ${clientPhone}` : '',
                    clientEmail ? `Email: ${clientEmail}` : '',
                    `Type: ${eventType}`,
                    guests ? `Guests: ${guests}` : '',
                    city ? `Venue/City: ${city}` : '',
                    locationUrl ? `Location URL: ${locationUrl}` : '',
                    msg ? `Notes: ${msg}` : ''
                ].filter(Boolean).join(' | ');
                try {
                    await api('/api/users/dashboard/bookings', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({
                            bookingType: 'MANAGER_ENQUIRY',
                            targetId: m.id,
                            title: `${eventType} Enquiry — ${m.name}`,
                            venueOrHost: city ? `${city} (${m.name})` : m.name,
                            scheduledSlot: slot,
                            amount: budget,
                            notes: notesSummary
                        })
                    });
                    closeModal();
                    showToast(`Enquiry sent to ${m.name}!`);
                    await loadOverview();
                } catch (err) {
                    if (submitBtn) { submitBtn.disabled = false; submitBtn.textContent = 'Submit Enquiry'; }
                    showToast(err.message);
                }
            });
            return;
        }

        const cmpBtn = e.target.closest('[data-compare-mgr]');
        if (cmpBtn) {
            const id = Number(cmpBtn.dataset.compareMgr);
            const clicked = state.managers.find((x) => Number(x.id) === id);
            if (!clicked) return;
            const targetSpec = String(clicked.specialization || '').trim().toLowerCase();
            const sameTypeIds = state.managers
                .filter((x) => {
                    const s = String(x.specialization || '').trim().toLowerCase();
                    return s === targetSpec || (targetSpec && s && (s.includes(targetSpec) || targetSpec.includes(s)));
                })
                .map((x) => Number(x.id));
            state.compareManagers = sameTypeIds.length ? sameTypeIds : [id];
            state.tabs.manager = 'compare';
            document.querySelectorAll('#managers-subtabs .ew-subtab').forEach((b) => b.classList.toggle('active', b.dataset.managerTab === 'compare'));
            renderManagers();
            return;
        }

        const dlBookingInvBtn = e.target.closest('[data-download-booking-inv]');
        if (dlBookingInvBtn) {
            const b = state.bookings.find((x) => Number(x.id) === Number(dlBookingInvBtn.dataset.downloadBookingInv));
            if (b && window.EWInvoicePdf) {
                const p = state.profile || {};
                const invAmt = Number(b.paidAmount || b.amount || 0);
                window.EWInvoicePdf.download({
                    invoiceNumber: b.bookingCode || `INV-BK-${b.id}`,
                    title: `${b.title || 'Entertainment World Booking'}${b.venueOrHost ? ' — ' + b.venueOrHost : ''}`,
                    billingCycle: b.bookingType || 'BOOKING',
                    amountPaid: invAmt,
                    totalPaid: invAmt,
                    status: b.status || 'CONFIRMED',
                    paymentReference: b.ticketCode || b.bookingCode || '',
                    scheduledSlot: b.scheduledSlot || '',
                    createdAt: b.createdAt || new Date().toISOString().slice(0, 10),
                    customerName: p.fullName || 'Entertainment World Member',
                    customerEmail: p.email || '',
                    customerRole: 'USER'
                });
            }
            return;
        }

        const dlPassBtn = e.target.closest('[data-download-pass]');
        if (dlPassBtn) {
            const b = state.bookings.find((x) => Number(x.id) === Number(dlPassBtn.dataset.downloadPass));
            if (b && window.EWInvoicePdf?.downloadEventPass) {
                const rawNotes = String(b.notes || '');
                const pick = (label) => {
                    const m = rawNotes.match(new RegExp(`${label}:\\s*([^|]+)`, 'i'));
                    return m ? m[1].trim() : '';
                };
                const p = state.profile || {};
                const ent = getPlanEntitlements();
                window.EWInvoicePdf.downloadEventPass({
                    ...b,
                    priorityLevel: b.priorityLevel || ent.eventPriorityLevel || 'STANDARD',
                    priorityLabel: b.priorityLabel || ent.eventPriorityLabel || 'Standard Access',
                    attendeeName: pick('Attendee') || p.fullName || 'Entertainment World Guest',
                    attendeePhone: pick('Phone') || p.phone || '',
                    attendeeEmail: pick('Email') || p.email || '',
                    guestCount: pick('Guests') || '',
                    entryNote: pick('Note') || ''
                });
            }
            return;
        }

        const signEnqBtn = e.target.closest('[data-sign-enq-contract]');
        if (signEnqBtn) {
            signEnqBtn.disabled = true;
            try {
                await api(`/api/users/dashboard/enquiries/${signEnqBtn.dataset.signEnqContract}/contract/sign`, { method: 'POST' });
                showToast('Contract signed! You can now proceed with payment.');
                await loadOverview();
            } catch (err) {
                signEnqBtn.disabled = false;
                showToast(err.message || 'Could not sign contract.');
            }
            return;
        }

        const payEnqBtn = e.target.closest('[data-pay-enq]');
        if (payEnqBtn) {
            const enqId = payEnqBtn.dataset.payEnq;
            const remAmt = Number(payEnqBtn.dataset.rem || 0);
            const title = payEnqBtn.dataset.title || 'Event Enquiry';
            openModal(`Pay Event Contract — ${title}`, `
                <form id="user-enq-pay-form" class="ew-form-grid">
                    <label>Amount to Pay (₹, Max ₹${remAmt.toLocaleString('en-IN')})
                        <input id="uep-amt" type="number" min="1" max="${remAmt}" step="1" required value="${remAmt}">
                    </label>
                    <label>Payment Method
                        <select id="uep-mode">
                            <option value="RAZORPAY">Razorpay / Online</option>
                            <option value="DIRECT">Direct / UPI</option>
                        </select>
                    </label>
                    <div class="full">
                        <button type="submit" id="uep-submit" class="ew-btn ew-btn-primary ew-btn-sm">Confirm &amp; Pay ₹${remAmt.toLocaleString('en-IN')}</button>
                    </div>
                </form>
            `);
            document.getElementById('user-enq-pay-form')?.addEventListener('submit', async (ev) => {
                ev.preventDefault();
                const payAmt = Number(document.getElementById('uep-amt')?.value || 0);
                const mode = document.getElementById('uep-mode')?.value || 'RAZORPAY';
                const btn = document.getElementById('uep-submit');
                if (btn) btn.disabled = true;
                try {
                    await api(`/api/users/dashboard/enquiries/${enqId}/pay`, {
                        method: 'POST',
                        body: JSON.stringify({ paidAmount: payAmt, paymentMode: mode })
                    });
                    closeModal();
                    showToast(`Payment of ₹${payAmt.toLocaleString('en-IN')} recorded!`);
                    await loadOverview();
                } catch (err) {
                    if (btn) btn.disabled = false;
                    showToast(err.message || 'Payment failed.');
                }
            });
            return;
        }

        const cancelBtn = e.target.closest('[data-cancel-booking]');
        if (cancelBtn) {
            try {
                await api(`/api/users/dashboard/bookings/${cancelBtn.dataset.cancelBooking}/cancel`, { method: 'POST' });
                showToast('Booking cancelled.');
                await loadOverview();
            } catch (err) { showToast(err.message); }
            return;
        }

        const deleteNotifBtn = e.target.closest('[data-delete-notif]');
        if (deleteNotifBtn) {
            e.stopPropagation();
            const notifId = deleteNotifBtn.dataset.deleteNotif;
            deleteNotifBtn.disabled = true;
            try {
                await api(`/api/users/dashboard/notifications/${notifId}`, { method: 'DELETE' });
                state.notifications = (state.notifications || []).filter((n) => String(n.id) !== String(notifId));
                renderNotifications();
                showToast('Notification deleted.');
                await loadOverview();
            } catch (err) {
                deleteNotifBtn.disabled = false;
                showToast(err.message || 'Could not delete notification.');
            }
            return;
        }

        const notifItem = e.target.closest('[data-mark-notif]');
        if (notifItem) {
            await api(`/api/users/dashboard/notifications/${notifItem.dataset.markNotif}/read`, { method: 'POST' });
            await loadOverview();
        }
    });

    ['movie-view-select', 'movie-genre-filter', 'movie-language-filter'].forEach((id) => document.getElementById(id)?.addEventListener('change', (e) => {
        if (id === 'movie-view-select') state.tabs.movie = e.target.value;
        renderMovies();
    }));
    document.getElementById('movie-search-input')?.addEventListener('input', renderMovies);
    document.getElementById('downloaded-movies-search')?.addEventListener('input', renderDownloadedMovies);
    document.getElementById('movie-promo-search-input')?.addEventListener('input', renderMoviePromotions);
    document.getElementById('movie-promo-studio-filter')?.addEventListener('change', renderMoviePromotions);
    document.getElementById('promo-availability-filter')?.addEventListener('change', renderPromotions);
    document.getElementById('event-search-input')?.addEventListener('input', renderEvents);
    document.getElementById('talent-search-input')?.addEventListener('input', renderTalent);
    document.getElementById('talent-sort-select')?.addEventListener('change', renderTalent);
    document.getElementById('manager-search-input')?.addEventListener('input', renderManagers);

    document.getElementById('clear-recent-btn')?.addEventListener('click', () => {
        state.recentMovieIds = [];
        renderHome();
    });

    document.getElementById('mark-notifs-read')?.addEventListener('click', async (e) => {
        e.stopPropagation();
        await api('/api/users/dashboard/notifications/read-all', { method: 'POST' });
        await loadOverview();
    });

    document.getElementById('delete-notifs-all')?.addEventListener('click', async (e) => {
        e.stopPropagation();
        const btn = e.currentTarget;
        if (!state.notifications?.length) return;
        btn.disabled = true;
        try {
            await api('/api/users/dashboard/notifications', { method: 'DELETE' });
            state.notifications = [];
            renderNotifications();
            showToast('All notifications deleted.');
            await loadOverview();
        } catch (err) {
            btn.disabled = false;
            showToast(err.message || 'Could not delete notifications.');
        }
    });

    document.getElementById('profile-photo-upload')?.addEventListener('change', async (e) => {
        const file = e.target.files?.[0];
        if (!file) return;
        const fd = new FormData();
        fd.append('photo', file);
        try {
            await api('/api/users/dashboard/profile/photo', { method: 'POST', body: fd });
            showToast('Profile photo updated.');
            await loadOverview();
        } catch (err) { showToast(err.message); }
    });

    document.getElementById('user-tx-status-filter')?.addEventListener('change', (e) => {
        state.txStatusFilter = e.target.value || 'ALL';
        renderTransactions();
    });
    document.getElementById('user-tx-refresh-btn')?.addEventListener('click', () => loadPaymentsData());
    document.getElementById('user-support-refresh-btn')?.addEventListener('click', () => loadSupportData());
    document.getElementById('user-activity-export-btn')?.addEventListener('click', exportUserActivityCsv);

    document.getElementById('user-profile-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            saveLocalUserPrefs({
                languages: (document.getElementById('up-languages')?.value || '').trim(),
                recommendations: Boolean(document.getElementById('priv-recommendations')?.checked),
                locationShare: Boolean(document.getElementById('priv-location')?.checked),
                promoAlerts: Boolean(document.getElementById('acc-promo-alerts')?.checked)
            });
            await api('/api/users/dashboard/profile', {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    fullName: document.getElementById('up-full-name')?.value,
                    phone: document.getElementById('up-phone')?.value,
                    dateOfBirth: document.getElementById('up-dob')?.value,
                    gender: document.getElementById('up-gender')?.value,
                    city: document.getElementById('up-city')?.value,
                    bio: (document.getElementById('up-bio')?.value ?? '').trim(),
                    publicProfile: document.getElementById('priv-public-profile')?.checked,
                    emailAlerts: document.getElementById('acc-movie-alerts')?.checked,
                    eventReminders: document.getElementById('acc-event-reminders')?.checked
                })
            });
            showToast('Profile & preferences saved.');
            await loadOverview();
        } catch (err) { showToast(err.message); }
    });

    ['priv-public-profile', 'priv-recommendations', 'priv-location', 'acc-movie-alerts', 'acc-event-reminders', 'acc-promo-alerts'].forEach((id) => {
        document.getElementById(id)?.addEventListener('change', async () => {
            try {
                saveLocalUserPrefs({
                    recommendations: Boolean(document.getElementById('priv-recommendations')?.checked),
                    locationShare: Boolean(document.getElementById('priv-location')?.checked),
                    promoAlerts: Boolean(document.getElementById('acc-promo-alerts')?.checked)
                });
                await api('/api/users/dashboard/profile', {
                    method: 'PUT',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        publicProfile: Boolean(document.getElementById('priv-public-profile')?.checked),
                        emailAlerts: Boolean(document.getElementById('acc-movie-alerts')?.checked || document.getElementById('acc-promo-alerts')?.checked),
                        eventReminders: Boolean(document.getElementById('acc-event-reminders')?.checked)
                    })
                });
                showToast('Settings saved.');
            } catch (err) { showToast(err.message); }
        });
    });

    document.getElementById('user-change-password-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const msgEl = document.getElementById('up-pw-msg');
        const btn = document.getElementById('up-pw-submit-btn');
        const currentPassword = document.getElementById('up-pw-current')?.value || '';
        const newPassword = document.getElementById('up-pw-new')?.value || '';
        const confirmPassword = document.getElementById('up-pw-confirm')?.value || '';
        const setMsg = (txt, isErr) => {
            if (!msgEl) return;
            msgEl.hidden = false;
            msgEl.textContent = txt;
            msgEl.className = `ew-inline-alert ${isErr ? 'is-error' : 'is-success'}`;
        };
        if (newPassword.length < 6) {
            setMsg('New password must be at least 6 characters long.', true);
            return;
        }
        if (newPassword !== confirmPassword) {
            setMsg('New password and confirmation do not match.', true);
            return;
        }
        if (btn) btn.disabled = true;
        try {
            await api('/api/platform/profile/change-password', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ currentPassword, newPassword })
            });
            e.target.reset();
            setMsg('Password updated successfully!', false);
            showToast('Password updated!');
        } catch (err) {
            setMsg(err.message || 'Could not update password.', true);
        } finally {
            if (btn) btn.disabled = false;
        }
    });

    function setDashboardVisible(visible) {
        const topbar = document.querySelector('.ew-topbar');
        const shell = document.querySelector('.ew-shell') || document.querySelector('.ew-layout');
        const gate = document.getElementById('user-subscription-gate');
        if (topbar) topbar.style.display = visible ? '' : 'none';
        if (shell) shell.style.display = visible ? '' : 'none';
        if (gate) gate.hidden = visible;
    }

    function renderSubscriptionGate(subData) {
        setDashboardVisible(false);
        const grid = document.getElementById('user-gate-plans-grid');
        if (!grid) return;
        const plans = (subData?.availablePlans || []).filter(
            (p) => String(p.tier || '').toUpperCase() !== 'FREE'
                && Number(p.monthlyPrice || 0) > 0
                && !isHiddenAudienceVipPlan(p)
        );
        let cycle = renderSubscriptionGate._cycle || 'MONTHLY';
        const btnM = document.getElementById('gate-cycle-monthly');
        const btnQ = document.getElementById('gate-cycle-quarterly');
        const btnH = document.getElementById('gate-cycle-halfyearly');
        const btnA = document.getElementById('gate-cycle-annual');
        [
            [btnM, 'MONTHLY'],
            [btnQ, 'QUARTERLY'],
            [btnH, 'HALF_YEARLY'],
            [btnA, 'ANNUAL']
        ].forEach(([btn, key]) => {
            if (!btn) return;
            btn.className = cycle === key ? 'ew-btn ew-btn-primary ew-btn-sm' : 'ew-btn ew-btn-outline ew-btn-sm';
            btn.style.color = cycle === key ? '' : '#fff';
            btn.onclick = () => { renderSubscriptionGate._cycle = key; renderSubscriptionGate(subData); };
        });
        const gateCycleLabels = { MONTHLY: '/month', QUARTERLY: '/3 months', HALF_YEARLY: '/6 months', ANNUAL: '/year' };
        const gateBasePrice = (p) => {
            const m = Number(p.monthlyPrice || 0);
            if (cycle === 'QUARTERLY') return Number(p.quarterlyPrice ?? (m * 3 * 0.95).toFixed(2));
            if (cycle === 'HALF_YEARLY') return Number(p.halfYearlyPrice ?? (m * 6 * 0.90).toFixed(2));
            if (cycle === 'ANNUAL') return Number(p.annualPrice ?? (m * 12 * 0.80).toFixed(2));
            return m;
        };
        const gateSignoutBtn = document.getElementById('gate-signout-btn');
        if (gateSignoutBtn) {
            gateSignoutBtn.onclick = () => doSignOut();
        }

        if (!plans.length) {
            grid.innerHTML = '<div class="ew-panel" style="background:#fff;color:#0f172a;"><p>No user subscription plans are available right now. Please contact support.</p></div>';
            return;
        }

        grid.innerHTML = plans.map((p) => {
            const basePrice = gateBasePrice(p);
            const taxPct = Number(p.taxPercent != null ? p.taxPercent : 18);
            const totalInclGst = Number((basePrice * (1 + taxPct / 100)).toFixed(2));
            const suffix = gateCycleLabels[cycle] || '/month';
            const feats = (p.features || []).map((f) => `<li>${esc(f)}</li>`).join('');
            return `
                <article class="ew-panel" style="background:#fff;color:#0f172a;display:flex;flex-direction:column;justify-content:space-between;border:${p.tier === 'PREMIUM' ? '2px solid #e11d48' : '1px solid #e2e8f0'};">
                    <div>
                        <span class="ew-media-pill" style="background:${p.tier === 'PREMIUM' ? '#ffe4e6' : '#f1f5f9'};color:${p.tier === 'PREMIUM' ? '#be123c' : '#334155'};">${esc(p.tier)}${p.tier === 'PREMIUM' ? ' • Recommended' : ''}</span>
                        <h2 style="margin:10px 0 4px;font-size:20px;">${esc(p.planName)}</h2>
                        <div style="font-size:28px;font-weight:800;margin:8px 0;">₹${totalInclGst.toLocaleString('en-IN', { minimumFractionDigits: totalInclGst % 1 ? 2 : 0, maximumFractionDigits: 2 })} <small style="font-size:13px;font-weight:600;color:#64748b;">${suffix} (incl. 18% GST)</small></div>
                        <ul style="margin:10px 0 16px;padding-left:18px;font-size:13px;color:#475569;line-height:1.6;">${feats}</ul>
                    </div>
                    <button type="button" class="ew-btn ew-btn-primary gate-pay-btn" data-plan-id="${p.id}" data-total="${totalInclGst}" data-plan-name="${esc(p.planName)}" style="width:100%;">
                        ${totalInclGst > 0 ? `Pay ₹${totalInclGst.toLocaleString('en-IN')} &amp; Enter Dashboard` : `Activate ${esc(p.planName)}`}
                    </button>
                </article>`;
        }).join('');

        grid.querySelectorAll('.gate-pay-btn').forEach((btn) => {
            btn.addEventListener('click', async () => {
                const planId = Number(btn.dataset.planId);
                const totalInclGst = Number(btn.dataset.total || 0);
                const planName = btn.dataset.planName || 'Subscription';
                try {
                    if (totalInclGst > 0) {
                        if (!window.EWRazorpay) throw new Error('Razorpay checkout script is not loaded.');
                        await window.EWRazorpay.checkout({
                            amount: totalInclGst,
                            currency: 'INR',
                            receipt: `user_sub_${planId}_${cycle}`,
                            description: `${planName} (${cycle} incl. GST)`,
                            buttonEl: btn,
                            metadata: { moduleType: 'SUBSCRIPTION', planId, billingCycle: cycle }
                        });
                    } else {
                        await api('/api/subscriptions/subscribe', {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ planId, billingCycle: cycle })
                        });
                    }
                    showToast(`${planName} activated! Welcome to Entertainment World.`);
                    setDashboardVisible(true);
                    await loadOverview();
                    window.dispatchEvent(new CustomEvent('ew:subscription-changed', { detail: { planId, planName } }));
                } catch (err) {
                    if (!err || !err.cancelled) showToast(err.message || 'Subscription failed.');
                }
            });
        });
    }

    refreshBrandVideos();
    setInterval(() => {
        if (document.hidden) return;
        const modalOpen = document.getElementById('user-modal-backdrop')?.hidden === false;
        const gateOpen = document.getElementById('user-subscription-gate')?.hidden === false;
        const editingField = document.activeElement?.matches?.('input, textarea, select');
        const videoPlaying = Array.from(document.querySelectorAll('video')).some((v) => !v.paused && !v.ended);
        refreshBrandVideos();
        if (!modalOpen && !gateOpen && !editingField && !videoPlaying && state.activeView !== 'profile') {
            loadOverview().catch(() => {});
        }
    }, 20000);
    setInterval(() => {
        if (!document.hidden && state.activeView === 'movie-promotions') {
            checkTrailerBookMyShowButtons({ forceUnready: true }).catch(() => {});
        }
    }, 60000);
    setInterval(() => {
        if (document.hidden) return;
        if (state.activeView === 'support') {
            const root = document.getElementById('user-support-root');
            if (!root || !root.querySelector('input:focus, textarea:focus, select:focus')) {
                loadSupportData().catch(() => {});
            }
        } else {
            refreshSupportBadgeCount();
        }
        window.EWTicketModal?.refreshIfOpen?.();
    }, 12000);
    window.addEventListener('ew:ticket-updated', () => {
        if (state.activeView === 'support') loadSupportData().catch(() => {});
        else refreshSupportBadgeCount();
    });
    document.addEventListener('visibilitychange', () => {
        if (!document.hidden && state.activeView === 'movie-promotions') {
            checkTrailerBookMyShowButtons({ forceUnready: true }).catch(() => {});
        }
    });
    document.addEventListener('click', (e) => {
        if (e.target.closest('[data-view="promotions"], [data-goto-view="promotions"]')) {
            refreshBrandVideos();
        }
        if (e.target.closest('[data-view="events"], [data-goto-view="events"], [data-event-tab]')) {
            loadOverview().catch(() => {});
        }
    });

    (async () => {
        if (window.EWAuth?.getReadySession) {
            const session = await window.EWAuth.getReadySession();
            if (!session) return;
        }
        try {
            setDashboardVisible(true);
            await loadOverview();
            refreshSupportBadgeCount();
            if (getPlanEntitlements().isFree && state.activeView === 'home') {
                switchView('movie-promotions');
            }
        } catch (err) {
            showToast(err.message);
        }
    })();
})();
