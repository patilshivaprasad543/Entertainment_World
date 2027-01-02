(() => {
    const state = {
        user: null,
        overview: { applicationsCount: 0, shortlistedCount: 0, auditionsCount: 0, earningsInr: 0, videosCount: 0 },
        opportunities: [],
        applications: [],
        faceRequestApps: [],
        faceRequestInvites: [],
        brandApplications: [],
        brandDirectHireApps: [],
        brandPitches: [],
        eventApplications: [],
        auditionInvitations: [],
        eventInvitations: [],
        brandInvitations: [],
        wishlist: [],
        directory: [],
        network: { connections: [], incomingRequests: [], outgoingRequests: [], discover: [] },
        myReviews: [],
        videos: [],
        availabilityDates: [],
        notifications: [],
        announcements: [],
        complaints: [],
        subData: { activeSubscription: null, availablePlans: [], history: [] },
        myPayments: { summary: null, payments: [] },
        filters: {
            appsScope: 'all',
            appsStatus: 'ALL',
            appsSort: 'updated_desc',
            appsView: 'cards',
            appsPreset: 'ALL',
            appsSearch: '',
            appStatus: 'All',
            audHistFilter: 'All',
            evHistFilter: 'All',
            auditionStatus: 'All',
            eventStatus: 'All',
            brandStatus: 'All',
            calMonthOffset: 0,
            paySource: 'ALL',
            payStatus: 'ALL',
            paySearch: '',
            payInvoicesOnly: false
        },
        activeInvRef: null,
        activeChatPerson: null,
        activeReviewTarget: null,
        compareTrack: 'professional'
    };

    const $ = (s) => document.querySelector(s);
    const escapeHtml = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

    function tsMillis(raw) {
        if (!raw) return 0;
        const s = String(raw).trim();
        if (!s || s === 'Recently' || s === 'Active' || s === '—') return 0;
        const parsed = Date.parse(s.includes(' ') && !s.includes('T') ? s.replace(' ', 'T') : s);
        return Number.isNaN(parsed) ? 0 : parsed;
    }

    function formatEventTimestamp(raw) {
        if (!raw) return '';
        const s = String(raw).trim();
        if (!s || s === 'Recently' || s === 'Active' || s === '—') return s;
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
        return d.toLocaleDateString('en-IN', {
            day: '2-digit',
            month: 'short',
            year: 'numeric'
        });
    }

    let toastTimer = null;
    function showToast(message) {
        const el = $('#ew-toast');
        if (!el) return;
        el.textContent = message;
        el.hidden = false;
        clearTimeout(toastTimer);
        toastTimer = setTimeout(() => { el.hidden = true; }, 3200);
    }

    async function assertProSessionRole() {
        const res = await fetch('/api/auth/session', { credentials: 'same-origin', cache: 'no-store' });
        if (!res.ok) {
            throw new Error('Your session expired. Please sign in as Professional again.');
        }
        const sessionUser = await res.json().catch(() => null);
        const role = String(sessionUser?.role || '').trim().toUpperCase();
        if (role && role !== 'ACTOR' && role !== 'INFLUENCER') {
            throw new Error(`Your browser session switched to ${sessionUser?.displayName || role} in another tab. Please sign in as Professional again (or use an Incognito window for multiple portals at once).`);
        }
        return sessionUser;
    }

    async function api(url, options = {}) {
        const res = await fetch(url, { credentials: 'same-origin', cache: 'no-store', ...options });
        if (res.status === 401) {
            window.location.href = document.body.dataset.login || '/unified-login.html';
            throw new Error('Authentication required');
        }
        const ct = res.headers.get('content-type') || '';
        const data = ct.includes('application/json') ? await res.json().catch(() => ({})) : {};
        if (res.status === 403) {
            const msg = String(data.message || data.error || '');
            const isAuthBlock = /access denied for role|suspended|waiting for admin approval|rejected by admin|please sign in/i.test(msg);
            if (isAuthBlock) {
                window.location.href = document.body.dataset.login || '/unified-login.html';
                throw new Error(msg || 'Authentication required');
            }
            const err = new Error(msg || 'Action restricted by current plan or permissions');
            err.status = res.status;
            throw err;
        }
        if (!res.ok) {
            const err = new Error(data.message || data.error || `Request failed (${res.status})`);
            err.status = res.status;
            throw err;
        }
        return data;
    }

    function activeLimits() {
        const active = state.subData?.activeSubscription;
        const pu = state.overview?.planUsage || {};
        const tier = String(pu.tier || active?.tier || 'FREE').toUpperCase();
        const planName = pu.planName || active?.planName || 'Professional Basic';
        const isPro = tier === 'PRO';
        const isPremiumOrPro = isPro || tier === 'PREMIUM';

        const videoLimit = Number(pu.videoLimit ?? active?.usageLimit ?? (isPro ? 50 : isPremiumOrPro ? 20 : 5));
        const videosUsed = Number(pu.videosUsed ?? (state.videos || []).length);

        const projectApplicationsLimit = Number(
            pu.projectApplicationsLimit ?? active?.projectApplicationsLimit ?? (isPro ? -1 : isPremiumOrPro ? 25 : 5)
        );
        const projectApplicationsUsed = Number(pu.projectApplicationsUsed ?? (state.applications || []).length);

        const promotionsLimit = Number(
            pu.promotionsLimit ?? active?.promotionsLimit ?? (isPro ? -1 : isPremiumOrPro ? 10 : 2)
        );
        const promotionsUsed = Number(pu.promotionsUsed ?? 0);

        const wishlistLimit = Number(
            pu.wishlistLimit ?? active?.wishlistLimit ?? (isPro ? 500 : isPremiumOrPro ? 100 : 10)
        );
        const wishlistUsed = Number(pu.wishlistUsed ?? (state.wishlist || []).length);

        const aiPracticeLimit = Number(
            pu.aiPracticeLimit ?? active?.aiPracticeLimit ?? (isPro ? 20 : isPremiumOrPro ? 5 : 0)
        );

        const feat = pu.features || {};
        return {
            tier,
            planName,
            videoLimit,
            videosUsed,
            projectApplicationsLimit,
            projectApplicationsUsed,
            promotionsLimit,
            promotionsUsed,
            wishlistLimit,
            wishlistUsed,
            aiPracticeLimit,
            appLimit: projectApplicationsLimit < 0 ? 'Unlimited' : projectApplicationsLimit,
            advancedFilters: Boolean(feat.advancedFilters ?? isPremiumOrPro),
            aiPortfolioBuilder: Boolean(feat.aiPortfolioBuilder ?? isPremiumOrPro),
            portfolioAnalytics: Boolean(feat.portfolioAnalytics ?? isPremiumOrPro),
            digitalPassport: Boolean(feat.digitalPassport ?? isPremiumOrPro),
            priorityBoost: Boolean(feat.priorityBoost ?? isPremiumOrPro),
            prioritySupport: Boolean(feat.prioritySupport ?? isPro),
            supportSla: pu.supportSla || (isPro ? 'Priority Support (2h VIP SLA)' : isPremiumOrPro ? 'Fast-Track Support (12h SLA)' : 'Standard Support (24h SLA)')
        };
    }

    function isQuotaReached(used, limit) {
        return Number(limit) >= 0 && Number(used) >= Number(limit);
    }

    function fmtQuotaText(used, limit) {
        return Number(limit) < 0 ? `${used} / Unlimited` : `${used} / ${limit} Used`;
    }

    function setQuotaBar(barSelector, used, limit) {
        const bar = $(barSelector);
        if (!bar) return;
        if (Number(limit) < 0) {
            bar.style.width = '24%';
            bar.classList.remove('is-warn', 'is-full');
            bar.classList.add('is-unlimited');
            return;
        }
        bar.classList.remove('is-unlimited');
        const pct = limit > 0 ? Math.min(100, Math.round((Number(used) / Number(limit)) * 100)) : 100;
        bar.style.width = `${pct}%`;
        bar.classList.toggle('is-full', pct >= 100);
        bar.classList.toggle('is-warn', pct >= 80 && pct < 100);
    }

    window.EWProPlanSync = {
        getLimits: activeLimits,
        refresh: async () => {
            await loadOverview().catch(() => {});
            renderApplicationsLists();
            renderCareerTools();
        },
        openPlans: () => switchView('plans'),
        handlePlanError: (err) => {
            const msg = err?.message || 'Subscription limit reached';
            showToast(msg);
            if (err?.status === 402 || /limit|upgrade|plan/i.test(msg)) {
                const subBtn = $('#usage-upgrade-btn');
                if (subBtn) subBtn.classList.add('ew-pulse-attn');
            }
        }
    };

    // ==================== SHELL & NAVIGATION ====================
    const sidebar = $('#ew-sidebar');
    const backdrop = $('#ew-sidebar-backdrop');
    const menuToggle = $('#ew-menu-toggle');
    const notifBtn = $('#notif-btn');
    const notifPopover = $('#notif-popover');
    const userMenuBtn = $('#user-menu-btn');
    const userMenuPopover = $('#user-menu-popover');

    function closeMobileSidebar() {
        sidebar?.classList.remove('open');
        backdrop?.classList.remove('open');
    }

    function closePopovers() {
        if (notifPopover) notifPopover.hidden = true;
        if (userMenuPopover) userMenuPopover.hidden = true;
    }

    function selectContractsTab(tabName) {
        const t = ['movie', 'event', 'brand'].includes(tabName) ? tabName : 'movie';
        document.querySelectorAll('[data-contracts-tab]').forEach((btn) => {
            const on = btn.dataset.contractsTab === t;
            btn.classList.toggle('active', on);
            btn.setAttribute('aria-selected', String(on));
        });
        ['movie', 'event', 'brand'].forEach((k) => {
            const pane = document.getElementById(`contracts-pane-${k}`);
            if (pane) pane.hidden = k !== t;
        });
        if (t === 'brand') {
            window.ewProBrandContracts?.load?.();
        }
    }

    function switchView(viewName) {
        if (viewName === 'brand-invitations') viewName = 'brand-promotions';
        if (viewName === 'movie-contracts' || viewName === 'event-contracts' || viewName === 'brand-contracts') {
            const subTab = viewName.replace('-contracts', '');
            if (document.querySelector('.ew-view[data-view-panel="contracts"]')) {
                viewName = 'contracts';
                selectContractsTab(subTab);
            }
        }
        document.querySelectorAll('.ew-nav-item[data-view]').forEach((btn) => {
            btn.classList.toggle('active', btn.dataset.view === viewName);
        });
        document.querySelectorAll('.ew-view[data-view-panel]').forEach((panel) => {
            const isActive = panel.dataset.viewPanel === viewName;
            panel.classList.toggle('active', isActive);
            if (panel.dataset.viewPanel === 'applications') {
                panel.hidden = !isActive;
            }
        });
        closeMobileSidebar();
        closePopovers();
        window.scrollTo({ top: 0, behavior: 'smooth' });
        if (['opportunities', 'applications', 'dashboard', 'audition-invitations', 'event-invitations', 'movie-contracts', 'event-contracts', 'contracts'].includes(viewName)) {
            refreshLiveWorkflow().catch(() => {});
            if (typeof window.refreshProLiveCastingPanel === 'function') {
                window.refreshProLiveCastingPanel();
            }
            if (viewName === 'event-contracts' || viewName === 'contracts') {
                window.__ewReloadEventContracts?.();
                window.ewProBrandContracts?.load?.();
            }
        }
        if (viewName === 'plans') {
            api('/api/subscriptions/my', { cache: 'no-store' })
                .then((subs) => {
                    if (subs && typeof subs === 'object') {
                        state.subData = subs;
                        renderPlans();
                        renderKpisAndUsage();
                    }
                })
                .catch(() => {});
        }
        if (viewName === 'network') {
            reloadNetworkAndDirectory().catch(() => {});
        }
        if (viewName === 'profile') {
            loadProfileFollows().catch(() => {});
        }
        if (viewName === 'my-payments') {
            loadAllMyPayments().catch(() => {});
        }
        if (viewName === 'wishlist') {
            renderWishlist();
            api('/api/platform/wishlist', { cache: 'no-store' })
                .then((wish) => {
                    if (Array.isArray(wish)) {
                        state.wishlist = wish;
                        renderWishlist();
                        renderKpisAndUsage();
                    }
                })
                .catch(() => {});
        }
        if (viewName === 'career') {
            renderCareerTools();
        }
        window.EW_PRO_MODULES?.onViewChange?.(viewName);
        if (viewName === 'movie-promotions') {
            const apRoot = document.getElementById('ew-auto-promo-prof-root');
            if (apRoot && window.EW_AUTO_PROMO?.renderProfessionalPublished) {
                window.EW_AUTO_PROMO.renderProfessionalPublished(apRoot);
            }
        }
        if (viewName === 'brand-promotions') {
            window.EWInfluencerPromotions?.load?.();
        }
        if (viewName === 'brand-contracts') {
            window.ewProBrandContracts?.load?.();
        }
        if (viewName === 'dashboard' || viewName === 'notifications') {
            api('/api/platform/announcements').then((anns) => {
                state.announcements = Array.isArray(anns) ? anns : [];
                renderNotifications();
            }).catch(() => {});
        }
        if (viewName === 'support') {
            api('/api/platform/support').then((tix) => {
                state.complaints = Array.isArray(tix) ? tix : [];
                renderComplaints();
            }).catch(() => {});
        }
    }
    window.__ewSwitchProView = switchView;

    menuToggle?.addEventListener('click', () => {
        sidebar?.classList.toggle('open');
        backdrop?.classList.toggle('open');
    });
    backdrop?.addEventListener('click', closeMobileSidebar);
    notifBtn?.addEventListener('click', (e) => {
        e.stopPropagation();
        if (notifPopover) {
            const next = notifPopover.hidden;
            closePopovers();
            notifPopover.hidden = !next;
            if (next) {
                api('/api/platform/announcements').then((anns) => {
                    state.announcements = Array.isArray(anns) ? anns : [];
                    renderNotifications();
                }).catch(() => {});
            }
        }
    });
    userMenuBtn?.addEventListener('click', (e) => {
        e.stopPropagation();
        if (userMenuPopover) {
            const next = userMenuPopover.hidden;
            closePopovers();
            userMenuPopover.hidden = !next;
        }
    });

    document.addEventListener('click', (e) => {
        if (!e.target.closest('.ew-topbar-right')) closePopovers();
        const goto = e.target.closest('[data-view], [data-goto-view]');
        if (goto) {
            const target = goto.dataset.view || goto.dataset.gotoView;
            if (target) switchView(target);
        }
        const cTab = e.target.closest('[data-contracts-tab]');
        if (cTab) {
            selectContractsTab(cTab.dataset.contractsTab);
        }
        const appChip = e.target.closest('[data-app-filter]');
        if (appChip) {
            document.querySelectorAll('[data-app-filter]').forEach((c) => c.classList.remove('active'));
            appChip.classList.add('active');
            state.filters.appStatus = appChip.dataset.appFilter;
            renderAllApplications();
        }
        const audHistChip = e.target.closest('[data-aud-hist-filter]');
        if (audHistChip) {
            document.querySelectorAll('[data-aud-hist-filter]').forEach((c) => c.classList.remove('active'));
            audHistChip.classList.add('active');
            state.filters.audHistFilter = audHistChip.dataset.audHistFilter || 'All';
            renderApplicationsHistory();
        }
        const evHistChip = e.target.closest('[data-ev-hist-filter]');
        if (evHistChip) {
            document.querySelectorAll('[data-ev-hist-filter]').forEach((c) => c.classList.remove('active'));
            evHistChip.classList.add('active');
            state.filters.evHistFilter = evHistChip.dataset.evHistFilter || 'All';
            renderApplicationsHistory();
        }
        const audBucketBtn = e.target.closest('[data-audition-bucket]');
        if (audBucketBtn) {
            const nextBucket = audBucketBtn.dataset.auditionBucket === 'history' ? 'history' : 'new';
            state.filters.auditionBucket = nextBucket;
            state.filters.auditionStatus = 'All';
            document.querySelectorAll('[data-audition-bucket]').forEach((b) => {
                const isActive = b === audBucketBtn;
                b.classList.toggle('active', isActive);
                b.setAttribute('aria-selected', isActive ? 'true' : 'false');
            });
            document.querySelectorAll('[data-audition-inv-filter]').forEach((c) => {
                c.classList.toggle('active', c.dataset.auditionInvFilter === 'All');
            });
            window.dispatchEvent(new CustomEvent('ew:audition-bucket-changed', { detail: { bucket: nextBucket } }));
            renderAuditionInvitations();
        }
        const audChip = e.target.closest('[data-audition-inv-filter]');
        if (audChip) {
            document.querySelectorAll('[data-audition-inv-filter]').forEach((c) => c.classList.remove('active'));
            audChip.classList.add('active');
            state.filters.auditionStatus = audChip.dataset.auditionInvFilter;
            renderAuditionInvitations();
        }
        const evChip = e.target.closest('[data-event-inv-filter]');
        if (evChip) {
            document.querySelectorAll('[data-event-inv-filter]').forEach((c) => c.classList.remove('active'));
            evChip.classList.add('active');
            state.filters.eventStatus = evChip.dataset.eventInvFilter;
            renderEventInvitations();
        }
        const cmpChip = e.target.closest('[data-compare-track]');
        if (cmpChip) {
            document.querySelectorAll('[data-compare-track]').forEach((c) => c.classList.remove('active'));
            cmpChip.classList.add('active');
            state.compareTrack = cmpChip.dataset.compareTrack || 'professional';
            renderPlanComparison();
        }
    });

    // ==================== HEADER, PROFILE & PHOTO ====================
    function syncProfileToUi() {
        const u = state.user || {};
        const name = u.fullName || 'Professional';
        const initials = name.split(/\s+/).slice(0, 2).map((p) => p[0] || '').join('').toUpperCase() || 'PR';

        $('#topbar-user-name') && ($('#topbar-user-name').textContent = name);
        $('#hero-user-name') && ($('#hero-user-name').textContent = `Welcome back, ${name}!`);
        $('#user-name') && ($('#user-name').textContent = name);
        $('#user-email') && ($('#user-email').textContent = u.email || '');
        $('#hero-avatar-fallback') && ($('#hero-avatar-fallback').textContent = initials);
        $('#professional-category') && ($('#professional-category').textContent = u.professionalCategory || 'Professional');
        $('#profile-view-name') && ($('#profile-view-name').textContent = name);
        $('#profile-view-category') && ($('#profile-view-category').textContent = u.professionalCategory || 'Professional');

        const photoUrl = u.profilePhotoUrl || '';
        [
            ['#topbar-avatar-img', '#topbar-avatar-fallback'],
            ['#hero-avatar-img', '#hero-avatar-fallback'],
            ['#profile-view-photo', '#profile-view-photo-fallback'],
            ['#profile-photo', null]
        ].forEach(([imgSel, fallbackSel]) => {
            const img = $(imgSel);
            const fb = fallbackSel ? $(fallbackSel) : null;
            if (!img) return;
            if (photoUrl) {
                img.src = photoUrl;
                img.hidden = false;
                if (fb) fb.hidden = true;
            } else {
                img.hidden = true;
                img.removeAttribute('src');
                if (fb) fb.hidden = false;
            }
        });

        $('#profile-full-name') && ($('#profile-full-name').value = name);
        $('#profile-email') && ($('#profile-email').value = u.email || '');
        $('#profile-category-input') && ($('#profile-category-input').value = u.professionalCategory || '');
        $('#profile-phone') && ($('#profile-phone').value = u.phone || '');
        $('#profile-city') && ($('#profile-city').value = u.city || '');
        $('#profile-shipping-address') && ($('#profile-shipping-address').value = u.shippingAddress || '');
        $('#profile-shipping-pincode') && ($('#profile-shipping-pincode').value = u.shippingPinCode || '');
        $('#profile-dob') && ($('#profile-dob').value = u.dateOfBirth || '');
        syncDobLockAndExperience(u);
        $('#profile-gender') && ($('#profile-gender').value = u.gender || '');
        syncBookingAvailabilityFromCalendar();
        $('#profile-bio') && ($('#profile-bio').value = u.portfolioOrBio || '');

        $('#setting-email-alerts') && ($('#setting-email-alerts').checked = Boolean(u.emailAlerts));
        $('#setting-audition-reminders') && ($('#setting-audition-reminders').checked = Boolean(u.auditionReminders));
        $('#setting-public-profile') && ($('#setting-public-profile').checked = Boolean(u.publicProfile));

        const craft = readCraftProfile();
        $('#profile-languages') && ($('#profile-languages').value = craft.languages || '');
        $('#profile-height') && ($('#profile-height').value = craft.height || '');
        $('#profile-weight') && ($('#profile-weight').value = craft.weight || '');
        $('#profile-eye-color') && ($('#profile-eye-color').value = craft.eyeColor || '');
        $('#profile-hair-color') && ($('#profile-hair-color').value = craft.hairColor || '');
        $('#profile-complexion') && ($('#profile-complexion').value = craft.complexion || '');
        $('#profile-secondary-roles') && ($('#profile-secondary-roles').value = craft.secondaryRoles || '');
        $('#profile-skills') && ($('#profile-skills').value = craft.skills || '');
        $('#profile-showreel') && ($('#profile-showreel').value = craft.showreelUrl || '');
        if ($('#profile-influencer-followers')) {
            const fc = u.followerCount ?? craft.followerCount ?? '';
            $('#profile-influencer-followers').value = fc !== '' && fc != null ? String(fc) : '';
        }
        if ($('#profile-influencer-platform')) {
            $('#profile-influencer-platform').value = u.influencerPlatform || craft.influencerPlatform || '';
        }
        toggleInfluencerProfileFields();
        if ($('#profile-resume-name')) {
            $('#profile-resume-name').textContent = craft.resumeFileName || 'No file uploaded';
        }
    }

    function isInfluencerProfile(u, catOverride) {
        const role = String(u?.role || '').toUpperCase();
        const cat = String(catOverride ?? u?.professionalCategory ?? '');
        return role === 'INFLUENCER' || /influencer|creator|ugc/i.test(cat);
    }

    function toggleInfluencerProfileFields() {
        const wrap = $('#profile-influencer-fields');
        if (!wrap) return;
        const catVal = $('#profile-category-input')?.value || '';
        const show = isInfluencerProfile(state.user, catVal);
        wrap.hidden = !show;
        wrap.style.display = show ? 'grid' : 'none';
    }

    function getCraftProfileKey() {
        return `ew_pro_craft_profile_${state.user?.id || 'guest'}`;
    }

    function readCraftProfile() {
        try {
            const raw = localStorage.getItem(getCraftProfileKey());
            return raw ? JSON.parse(raw) : {};
        } catch (_) {
            return {};
        }
    }

    function saveCraftProfile(patch) {
        const current = readCraftProfile();
        const merged = { ...current, ...patch };
        try { localStorage.setItem(getCraftProfileKey(), JSON.stringify(merged)); } catch (_) {}
        return merged;
    }

    function calculateAgeFromDob(dobStr) {
        if (!dobStr) return null;
        const dob = new Date(`${dobStr}T00:00:00`);
        if (Number.isNaN(dob.getTime())) return null;
        const today = new Date();
        let age = today.getFullYear() - dob.getFullYear();
        const m = today.getMonth() - dob.getMonth();
        if (m < 0 || (m === 0 && today.getDate() < dob.getDate())) age -= 1;
        return age;
    }

    function expectedExperienceFromYears(yearsExp) {
        if (yearsExp <= 1) return 'Fresher (0-1 years)';
        if (yearsExp <= 3) return 'Intermediate (1-3 years)';
        if (yearsExp <= 7) return 'Experienced (3-7 years)';
        return 'Senior / Veteran (7+ years)';
    }

    function lockOnceSaved(el, noteEl, hasValue) {
        if (!el) return;
        if ('readOnly' in el) el.readOnly = hasValue;
        el.disabled = hasValue;
        if (noteEl) noteEl.textContent = hasValue ? '(Locked)' : '(Locks after saving)';
    }

    function syncDobLockAndExperience(u) {
        const dobEl = $('#profile-dob');
        const expEl = $('#profile-experience');
        const dobVal = (dobEl?.value || u?.dateOfBirth || '').trim();
        lockOnceSaved($('#profile-full-name'), $('#profile-name-lock-note'), Boolean((u?.fullName || '').trim()));
        lockOnceSaved($('#profile-category-input'), $('#profile-cat-lock-note'), Boolean((u?.professionalCategory || '').trim()));
        lockOnceSaved(dobEl, $('#profile-dob-lock-note'), Boolean((u?.dateOfBirth || '').trim()));
        lockOnceSaved($('#profile-gender'), $('#profile-gender-lock-note'), Boolean((u?.gender || '').trim()));
        if (!expEl) return;
        const age = calculateAgeFromDob(dobVal);
        const ageEl = $('#profile-age');
        if (ageEl) {
            ageEl.value = (age !== null && age >= 0) ? `${age} years` : '';
        }
        const startAge = Number(u?.actingStartAge || 0);
        if (age !== null && age >= 0) {
            const baselineStart = (startAge >= 1 && startAge <= age) ? startAge : Math.min(age, 18);
            const expectedExp = expectedExperienceFromYears(Math.max(0, age - baselineStart));
            Array.from(expEl.options).forEach((opt) => {
                opt.disabled = !opt.value || opt.value !== expectedExp;
            });
            expEl.value = expectedExp;
        } else {
            Array.from(expEl.options).forEach((opt) => { opt.disabled = false; });
            expEl.value = u?.experienceCategory || '';
        }
    }

    $('#profile-dob')?.addEventListener('change', () => syncDobLockAndExperience(state.user || {}));
    $('#profile-dob')?.addEventListener('input', () => syncDobLockAndExperience(state.user || {}));

    function renderKpisAndUsage() {
        const ov = state.overview || {};
        $('#kpi-applications') && ($('#kpi-applications').textContent = String(ov.applicationsCount ?? state.applications.length));
        $('#kpi-shortlisted') && ($('#kpi-shortlisted').textContent = String(ov.shortlistedCount ?? 0));
        $('#kpi-auditions') && ($('#kpi-auditions').textContent = String(ov.auditionsCount ?? state.auditionInvitations.length));
        const earn = Number(ov.earningsInr || 0);
        $('#kpi-earnings') && ($('#kpi-earnings').textContent = `₹${earn.toLocaleString('en-IN')}`);

        const lim = activeLimits();
        $('#header-plan-label') && ($('#header-plan-label').textContent = `Plan: ${lim.planName}`);
        $('#profile-plan-badge') && ($('#profile-plan-badge').textContent = lim.planName);
        $('#plan-nav-badge') && ($('#plan-nav-badge').textContent = lim.tier);
        $('#support-tier-badge') && ($('#support-tier-badge').textContent = lim.supportSla);

        $('#usage-videos') && ($('#usage-videos').textContent = fmtQuotaText(lim.videosUsed, lim.videoLimit));
        $('#video-quota-pill') && ($('#video-quota-pill').textContent = fmtQuotaText(lim.videosUsed, lim.videoLimit).replace(' Used', ' Videos'));
        setQuotaBar('#usage-videos-bar', lim.videosUsed, lim.videoLimit);

        $('#usage-apps') && ($('#usage-apps').textContent = fmtQuotaText(lim.projectApplicationsUsed, lim.projectApplicationsLimit));
        setQuotaBar('#usage-apps-bar', lim.projectApplicationsUsed, lim.projectApplicationsLimit);

        $('#usage-promotions') && ($('#usage-promotions').textContent = fmtQuotaText(lim.promotionsUsed, lim.promotionsLimit));
        setQuotaBar('#usage-promotions-bar', lim.promotionsUsed, lim.promotionsLimit);

        $('#usage-wishlist') && ($('#usage-wishlist').textContent = fmtQuotaText(lim.wishlistUsed, lim.wishlistLimit));
        setQuotaBar('#usage-wishlist-bar', lim.wishlistUsed, lim.wishlistLimit);

        const perksEl = $('#usage-perks');
        if (perksEl) {
            perksEl.textContent = lim.tier === 'PRO'
                ? 'Top Priority · 20 AI Sims · 2h VIP Support'
                : (lim.tier === 'PREMIUM' ? 'AI Tools + Priority Boost · 12h Support' : 'Basic Filters · AI & Boost Locked');
        }
        const upBtn = $('#usage-upgrade-btn');
        if (upBtn) {
            upBtn.textContent = lim.tier === 'PRO' ? 'Pro Elite Active ★' : (lim.tier === 'PREMIUM' ? 'Upgrade to Pro →' : 'Upgrade Plan →');
        }

        const overLimit = isQuotaReached(lim.videosUsed, lim.videoLimit);
        $('#profile-video-limit-alert') && ($('#profile-video-limit-alert').hidden = !overLimit);
        $('#profile-video-submit') && ($('#profile-video-submit').disabled = overLimit);
    }

    $('#profile-category-input')?.addEventListener('input', toggleInfluencerProfileFields);
    $('#profile-category-input')?.addEventListener('change', toggleInfluencerProfileFields);

    $('#profile-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const isInf = isInfluencerProfile(state.user, $('#profile-category-input')?.value);
        const followerVal = isInf ? Number($('#profile-influencer-followers')?.value || 0) : null;
        const platformVal = isInf ? ($('#profile-influencer-platform')?.value || '') : '';
        saveCraftProfile({
            languages: $('#profile-languages')?.value.trim() || '',
            height: $('#profile-height')?.value.trim() || '',
            weight: $('#profile-weight')?.value.trim() || '',
            eyeColor: $('#profile-eye-color')?.value.trim() || '',
            hairColor: $('#profile-hair-color')?.value.trim() || '',
            complexion: $('#profile-complexion')?.value.trim() || '',
            secondaryRoles: $('#profile-secondary-roles')?.value.trim() || '',
            skills: $('#profile-skills')?.value.trim() || '',
            showreelUrl: $('#profile-showreel')?.value.trim() || '',
            ...(isInf ? { followerCount: followerVal, influencerPlatform: platformVal } : {})
        });
        const payload = {
            fullName: $('#profile-full-name').value.trim(),
            professionalCategory: $('#profile-category-input').value.trim(),
            phone: $('#profile-phone').value.trim(),
            city: $('#profile-city').value.trim(),
            shippingAddress: $('#profile-shipping-address') ? $('#profile-shipping-address').value.trim() : '',
            shippingPinCode: $('#profile-shipping-pincode') ? $('#profile-shipping-pincode').value.trim() : '',
            dateOfBirth: $('#profile-dob').value,
            gender: $('#profile-gender').value,
            experienceCategory: $('#profile-experience').value,
            availabilityLabel: $('#profile-availability').value,
            portfolioOrBio: $('#profile-bio').value.trim(),
            ...(isInf ? { followerCount: followerVal, influencerPlatform: platformVal } : {})
        };
        try {
            state.user = await api('/api/professional/profile', {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            });
            syncProfileToUi();
            renderCareerTools();
            showToast('Profile saved and synced to Casting & Brand directories');
        } catch (err) {
            showToast(err.message);
        }
    });

    $('#profile-resume-upload')?.addEventListener('change', (e) => {
        const f = e.target.files?.[0];
        if (!f) return;
        saveCraftProfile({ resumeFileName: f.name });
        if ($('#profile-resume-name')) $('#profile-resume-name').textContent = f.name;
        renderCareerTools();
        showToast(`Attached resume reference: ${f.name}`);
    });

    $('#profile-photo-upload')?.addEventListener('change', async (e) => {
        const file = e.target.files?.[0];
        if (!file) return;
        const fd = new FormData();
        fd.append('file', file);
        try {
            const res = await api('/api/professional/profile/photo', { method: 'POST', body: fd });
            state.user = res.profile || state.user;
            syncProfileToUi();
            showToast('Profile photo updated');
        } catch (err) {
            showToast(err.message);
        }
    });

    // Photo lightbox
    document.querySelectorAll('.ew-photo-clickable').forEach((img) => {
        img.addEventListener('click', () => {
            if (!img.src) return;
            $('#ew-photo-modal-img').src = img.src;
            $('#ew-photo-modal-caption').textContent = state.user?.fullName || 'Profile Photo';
            $('#ew-photo-modal').hidden = false;
        });
    });
    $('#ew-photo-modal-close')?.addEventListener('click', () => { $('#ew-photo-modal').hidden = true; });
    $('#ew-photo-modal')?.addEventListener('click', (e) => { if (e.target === $('#ew-photo-modal')) $('#ew-photo-modal').hidden = true; });

    // ==================== AVAILABILITY CALENDAR ====================
    function computeAvailabilitySummaryFromDates(dates) {
        const list = Array.isArray(dates) ? dates : [];
        const now = new Date();
        const todayIso = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
        const weekOut = new Date(now.getFullYear(), now.getMonth(), now.getDate() + 7);
        const weekIso = `${weekOut.getFullYear()}-${String(weekOut.getMonth() + 1).padStart(2, '0')}-${String(weekOut.getDate()).padStart(2, '0')}`;

        const upcoming = list.filter((d) => d.date && d.date >= todayIso);
        const avail = upcoming.filter((d) => String(d.status || '').toUpperCase() === 'AVAILABLE').map((d) => d.date).sort();
        const blocked = upcoming.filter((d) => String(d.status || '').toUpperCase() !== 'AVAILABLE').map((d) => d.date).sort();
        const todayBlocked = blocked.includes(todayIso);

        if (avail.length) {
            const nextAvail = avail[0];
            const plural = avail.length === 1 ? '' : 's';
            if (!todayBlocked && nextAvail <= weekIso) {
                return `Available immediately (${avail.length} open date${plural})`;
            }
            return `Available from ${nextAvail} (${avail.length} open date${plural})`;
        }
        if (blocked.length) {
            const plural = blocked.length === 1 ? '' : 's';
            return `Currently booked (${blocked.length} blocked date${plural})`;
        }
        return 'No dates marked in calendar';
    }

    function syncBookingAvailabilityFromCalendar() {
        const summary = computeAvailabilitySummaryFromDates(state.availabilityDates);
        const el = $('#profile-availability');
        if (el) el.value = summary;
        if (state.user) state.user.availabilityLabel = summary;
        return summary;
    }

    function getLocalTodayIso() {
        const now = new Date();
        return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
    }

    function shortCalendarTag(entry, isAvail, isBooked) {
        if (!entry) return '';
        const raw = String(entry.note || '').trim();
        if (isBooked) {
            const stripped = raw.replace(/^booked\s*:\s*/i, '').trim();
            return stripped || 'Booked';
        }
        if (isAvail) {
            if (!raw || /^available\b/i.test(raw)) return 'Available';
            return raw;
        }
        if (!raw || /^available\b/i.test(raw)) return 'Blocked';
        return raw;
    }

    async function updateCalendarDateStatus(iso, action, customNote = '') {
        if (action === 'DELETE') {
            await api(`/api/professional/availability/${iso}`, { method: 'DELETE' });
            showToast(`${iso} cleared from calendar`);
        } else if (action === 'AVAILABLE') {
            await api('/api/professional/availability', {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    date: iso,
                    status: 'AVAILABLE',
                    note: customNote || 'Available for bookings'
                })
            });
            showToast(`${iso} marked Available`);
        } else if (action === 'BLOCKED') {
            await api('/api/professional/availability', {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    date: iso,
                    status: 'BLOCKED',
                    note: customNote || 'Busy / Unavailable'
                })
            });
            showToast(`${iso} marked Blocked`);
        }
        state.selectedAvailDate = iso;
        await loadAvailability();
    }

    function renderSelectedDayInspector(iso, byDate) {
        const inspector = $('#avail-day-inspector');
        if (!inspector) return;
        if (!iso) {
            delete inspector.dataset.calState;
            inspector.innerHTML = '<span class="ew-app-meta">Click any date in the calendar above to view booking details or update your availability.</span>';
            return;
        }
        const entry = byDate.get(iso);
        const todayIso = getLocalTodayIso();
        const isPast = iso < todayIso;
        const isAvail = entry && String(entry.status || '').toUpperCase() === 'AVAILABLE';
        const isBooked = Boolean(entry && !isAvail && (entry.booked || entry.effectiveStatus === 'BOOKED' || entry.bookingSource || String(entry.note || '').startsWith('Booked')));
        const isMoviePromoAvail = Boolean(isBooked && (entry.movieShootBooked || (entry.promotionAvailable && String(entry.bookingSource || '').toUpperCase() === 'MOVIE')));
        inspector.dataset.calState = isBooked ? 'booked' : isAvail ? 'available' : entry ? 'blocked' : 'unmarked';

        let badgeHtml = '<span class="ew-badge neutral">Unmarked</span>';
        let detailText = 'Open / Unmarked date — click "Mark Available" or "Mark Blocked" to update.';
        if (isBooked) {
            badgeHtml = '<span class="ew-badge audition">Booked</span>';
            detailText = entry.note || 'Confirmed booking on your schedule.';
        } else if (isAvail) {
            badgeHtml = '<span class="ew-badge accepted">Available</span>';
            detailText = entry.note || 'Available for bookings.';
        } else if (entry) {
            badgeHtml = '<span class="ew-badge rejected">Blocked</span>';
            const cleaned = String(entry.note || '').trim();
            detailText = (!cleaned || /^available\b/i.test(cleaned)) ? 'Manually blocked' : cleaned;
        }

        const promoBadgeHtml = isMoviePromoAvail
            ? '<span class="ew-cal-promo-pill">Promotions Available</span>'
            : '';

        const fmtDate = (() => {
            const dt = new Date(`${iso}T00:00:00`);
            return Number.isNaN(dt.getTime()) ? iso : dt.toLocaleDateString('en-IN', { weekday: 'short', day: '2-digit', month: 'short', year: 'numeric' });
        })();

        inspector.innerHTML = `
            <div class="ew-cal-insp-left">
                <div class="ew-cal-insp-top">
                    <strong>${escapeHtml(fmtDate)}</strong>
                    ${badgeHtml}
                    ${entry?.bookingSource ? `<span class="module-tag">${escapeHtml(entry.bookingSource)}</span>` : ''}
                    ${promoBadgeHtml}
                </div>
                <div class="ew-cal-insp-note">${escapeHtml(detailText)}${isMoviePromoAvail ? ' • Movie shooting is scheduled, so promotions remain available on this date.' : ''}${isPast ? ' (Past date)' : ''}</div>
            </div>
            <div class="ew-cal-insp-actions">
                ${!isPast && !isAvail ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-xs" data-cal-act="AVAILABLE" data-cal-date="${escapeHtml(iso)}">${isBooked ? 'Reopen Date (Booking Cancelled)' : '✓ Mark Available'}</button>` : ''}
                ${!isPast && !isBooked && (!entry || isAvail) ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-xs" data-cal-act="BLOCKED" data-cal-date="${escapeHtml(iso)}">✕ Mark Blocked</button>` : ''}
                ${entry ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-xs" data-cal-act="DELETE" data-cal-date="${escapeHtml(iso)}" style="color:#991b1b;border-color:rgba(185,28,28,0.4);">🗑 Delete</button>` : ''}
                <button type="button" class="ew-btn ew-btn-outline ew-btn-xs" data-cal-hide="1">Hide</button>
            </div>
        `;

        inspector.querySelector('[data-cal-hide]')?.addEventListener('click', () => {
            state.selectedAvailDate = '';
            renderSelectedDayInspector('', byDate);
            document.querySelectorAll('#avail-calendar-grid .ew-cal-day.is-selected').forEach((el) => el.classList.remove('is-selected'));
        });

        inspector.querySelectorAll('[data-cal-act]').forEach((actionBtn) => {
            actionBtn.addEventListener('click', async () => {
                const act = actionBtn.dataset.calAct;
                const targetIso = actionBtn.dataset.calDate;
                if (act === 'DELETE' && !confirm(`Delete calendar entry for ${fmtDate}?`)) return;
                actionBtn.disabled = true;
                try {
                    const note = isBooked && act === 'AVAILABLE' ? 'Available (Booking cancelled)' : '';
                    await updateCalendarDateStatus(targetIso, act, note);
                    if (act === 'DELETE') {
                        state.selectedAvailDate = '';
                        renderAvailabilityCalendar();
                    }
                } catch (err) {
                    actionBtn.disabled = false;
                    showToast(err.message);
                }
            });
        });
    }

    function closeCalendarDayPopout() {
        const popout = $('#avail-day-popout');
        if (popout) popout.hidden = true;
    }

    function openCalendarDayPopout(iso, byDate) {
        const popout = $('#avail-day-popout');
        const titleEl = $('#avail-popout-title');
        const bodyEl = $('#avail-popout-body');
        if (!popout || !bodyEl || !iso) return;

        const entry = byDate.get(iso);
        const todayIso = getLocalTodayIso();
        const isPast = iso < todayIso;
        const isAvail = entry && String(entry.status || '').toUpperCase() === 'AVAILABLE';
        const isBooked = Boolean(entry && !isAvail && (entry.booked || entry.effectiveStatus === 'BOOKED' || entry.bookingSource || String(entry.note || '').startsWith('Booked')));
        const isMoviePromoAvail = Boolean(isBooked && (entry.movieShootBooked || (entry.promotionAvailable && String(entry.bookingSource || '').toUpperCase() === 'MOVIE')));
        const calState = isBooked ? 'booked' : isAvail ? 'available' : entry ? 'blocked' : 'unmarked';

        let badgeHtml = '<span class="ew-badge neutral">Unmarked</span>';
        let detailText = 'Open / Unmarked date — click "Mark Available" or "Mark Blocked" to update.';
        if (isBooked) {
            badgeHtml = '<span class="ew-badge audition">Booked</span>';
            detailText = entry.note || 'Confirmed booking on your schedule.';
        } else if (isAvail) {
            badgeHtml = '<span class="ew-badge accepted">Available</span>';
            detailText = entry.note || 'Available for bookings.';
        } else if (entry) {
            badgeHtml = '<span class="ew-badge rejected">Blocked</span>';
            const cleaned = String(entry.note || '').trim();
            detailText = (!cleaned || /^available\b/i.test(cleaned)) ? 'Manually blocked' : cleaned;
        }

        const fmtDate = (() => {
            const dt = new Date(`${iso}T00:00:00`);
            return Number.isNaN(dt.getTime()) ? iso : dt.toLocaleDateString('en-IN', { weekday: 'long', day: '2-digit', month: 'long', year: 'numeric' });
        })();

        if (titleEl) titleEl.textContent = fmtDate;
        const card = popout.querySelector('.ew-cal-popout-card');
        if (card) card.dataset.calState = calState;

        bodyEl.innerHTML = `
            <div class="ew-cal-popout-badges">
                ${badgeHtml}
                ${entry?.bookingSource ? `<span class="module-tag">${escapeHtml(entry.bookingSource)}</span>` : ''}
                ${isMoviePromoAvail ? '<span class="ew-cal-promo-pill">Promotions Available</span>' : ''}
                ${isPast ? '<span class="ew-badge neutral">Past Date</span>' : ''}
            </div>
            <p class="ew-cal-popout-note">${escapeHtml(detailText)}</p>
            ${isMoviePromoAvail ? '<div class="ew-cal-popout-promo-box">Movie shooting is scheduled on this date, so <strong>Promotions remain available</strong> for brands &amp; campaigns.</div>' : ''}
            <div class="ew-cal-popout-actions">
                ${!isPast && !isAvail ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-popout-act="AVAILABLE" data-popout-date="${escapeHtml(iso)}">${isBooked ? 'Reopen Date (Booking Cancelled)' : '✓ Mark Available'}</button>` : ''}
                ${!isPast && !isBooked && (!entry || isAvail) ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-popout-act="BLOCKED" data-popout-date="${escapeHtml(iso)}">✕ Mark Blocked</button>` : ''}
                ${entry ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-popout-act="DELETE" data-popout-date="${escapeHtml(iso)}" style="color:#991b1b;border-color:rgba(185,28,28,0.4);">🗑 Delete</button>` : ''}
                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-popout-close-btn="1">Hide</button>
            </div>
        `;

        popout.hidden = false;

        bodyEl.querySelectorAll('[data-popout-close-btn]').forEach((closeBtn) => {
            closeBtn.addEventListener('click', closeCalendarDayPopout);
        });
        bodyEl.querySelectorAll('[data-popout-act]').forEach((actionBtn) => {
            actionBtn.addEventListener('click', async () => {
                const act = actionBtn.dataset.popoutAct;
                if (act === 'DELETE' && !confirm(`Delete calendar entry for ${fmtDate}?`)) return;
                actionBtn.disabled = true;
                try {
                    const note = isBooked && act === 'AVAILABLE' ? 'Available (Booking cancelled)' : '';
                    await updateCalendarDateStatus(actionBtn.dataset.popoutDate, act, note);
                    if (act === 'DELETE') {
                        state.selectedAvailDate = '';
                        closeCalendarDayPopout();
                        renderAvailabilityCalendar();
                    } else {
                        const updatedByDate = new Map(state.availabilityDates.map((d) => [d.date, d]));
                        openCalendarDayPopout(iso, updatedByDate);
                    }
                } catch (err) {
                    actionBtn.disabled = false;
                    showToast(err.message);
                }
            });
        });
    }

    function renderAvailabilityCalendar() {
        const base = new Date();
        base.setDate(1);
        base.setMonth(base.getMonth() + state.filters.calMonthOffset);
        const year = base.getFullYear();
        const month = base.getMonth();
        const monthPrefix = `${year}-${String(month + 1).padStart(2, '0')}-`;
        const todayIso = getLocalTodayIso();

        const label = base.toLocaleString('en-IN', { month: 'long', year: 'numeric' });
        $('#avail-cal-month-label') && ($('#avail-cal-month-label').textContent = label);

        const byDate = new Map(state.availabilityDates.map((d) => [d.date, d]));
        let availCount = 0;
        let bookedCount = 0;
        let blockedCount = 0;
        let monthBooked = 0;
        let monthAvail = 0;
        let monthBlocked = 0;

        state.availabilityDates.forEach((d) => {
            const st = String(d.status || '').toUpperCase();
            const isAvail = st === 'AVAILABLE';
            const isBooked = !isAvail && Boolean(d.booked || d.effectiveStatus === 'BOOKED' || d.bookingSource || String(d.note || '').startsWith('Booked'));
            if (isAvail) {
                availCount += 1;
                if (String(d.date || '').startsWith(monthPrefix)) monthAvail += 1;
            } else if (isBooked) {
                bookedCount += 1;
                if (String(d.date || '').startsWith(monthPrefix)) monthBooked += 1;
            } else {
                blockedCount += 1;
                if (String(d.date || '').startsWith(monthPrefix)) monthBlocked += 1;
            }
        });

        $('#availability-summary-pill') && ($('#availability-summary-pill').textContent = `${availCount} Available • ${bookedCount} Booked • ${blockedCount} Blocked`);
        const monthSummaryEl = $('#avail-month-summary');
        if (monthSummaryEl) {
            monthSummaryEl.innerHTML = [
                `<span class="ew-cal-count-pill is-available"><i></i> ${monthAvail} Available</span>`,
                `<span class="ew-cal-count-pill is-booked"><i></i> ${monthBooked} Booked</span>`,
                monthBlocked ? `<span class="ew-cal-count-pill is-blocked"><i></i> ${monthBlocked} Blocked</span>` : ''
            ].filter(Boolean).join('');
        }

        if (!state.selectedAvailDate || !state.selectedAvailDate.startsWith(monthPrefix)) {
            if (todayIso.startsWith(monthPrefix)) {
                state.selectedAvailDate = todayIso;
            } else {
                const firstInMonth = state.availabilityDates.find((d) => String(d.date || '').startsWith(monthPrefix));
                state.selectedAvailDate = firstInMonth ? firstInMonth.date : `${monthPrefix}01`;
            }
        }

        const grid = $('#avail-calendar-grid');
        if (grid) {
            grid.innerHTML = '';
            const firstWeekday = new Date(year, month, 1).getDay();
            const daysInMonth = new Date(year, month + 1, 0).getDate();
            for (let i = 0; i < firstWeekday; i++) {
                const blank = document.createElement('div');
                blank.className = 'ew-cal-day empty';
                grid.appendChild(blank);
            }
            for (let d = 1; d <= daysInMonth; d++) {
                const iso = `${monthPrefix}${String(d).padStart(2, '0')}`;
                const entry = byDate.get(iso);
                const btn = document.createElement('button');
                btn.type = 'button';
                const isAvail = entry && String(entry.status || '').toUpperCase() === 'AVAILABLE';
                const isBooked = Boolean(entry && !isAvail && (entry.booked || entry.effectiveStatus === 'BOOKED' || entry.bookingSource || String(entry.note || '').startsWith('Booked')));
                const isMoviePromoAvail = Boolean(isBooked && (entry.movieShootBooked || (entry.promotionAvailable && String(entry.bookingSource || '').toUpperCase() === 'MOVIE')));
                const statusClass = !entry ? ' unmarked' : isAvail ? ' available' : (isBooked ? ' booked' : ' blocked');
                const promoClass = isMoviePromoAvail ? ' has-promo-avail' : '';
                const dotCls = isBooked ? 'is-booked' : (isAvail ? 'is-available' : (entry ? 'is-blocked' : 'is-unmarked'));
                const todayCls = iso === todayIso ? ' is-today' : '';
                const pastCls = iso < todayIso ? ' is-past' : '';
                const selectedCls = state.selectedAvailDate === iso ? ' is-selected' : '';
                btn.className = `ew-cal-day${statusClass}${promoClass}${todayCls}${pastCls}${selectedCls}`;

                const tagText = shortCalendarTag(entry, isAvail, isBooked);
                const tagCls = isBooked ? 'is-booked' : (isAvail ? 'is-available' : (entry ? 'is-blocked' : ''));
                btn.innerHTML = `
                    <span class="ew-cal-day-head">
                        <span class="ew-cal-day-num">${d}</span>
                        <span class="ew-cal-day-head-right">
                            ${iso === todayIso ? '<span class="ew-cal-today-badge">Today</span>' : ''}
                            <span class="ew-cal-status-dot ${dotCls}" aria-hidden="true"></span>
                        </span>
                    </span>
                    ${tagText ? `<span class="ew-cal-day-tag ${tagCls}">${escapeHtml(tagText)}</span>` : '<span class="ew-cal-day-tag is-open"></span>'}
                    ${isMoviePromoAvail ? '<span class="ew-cal-day-promo-tag">Promo Open</span>' : ''}
                `;
                btn.title = entry
                    ? `${iso} · ${isBooked ? 'Booked' : entry.status}${entry.note ? ': ' + entry.note : ''}${isMoviePromoAvail ? ' (Promotions Available)' : ''}`
                    : `${iso} · Unmarked (Click to view/mark)`;

                btn.addEventListener('click', () => {
                    state.selectedAvailDate = iso;
                    const dateInput = $('#avail-date-input');
                    if (dateInput && iso >= todayIso) dateInput.value = iso;
                    grid.querySelectorAll('.ew-cal-day.is-selected').forEach((el) => el.classList.remove('is-selected'));
                    btn.classList.add('is-selected');
                    renderSelectedDayInspector(iso, byDate);
                    openCalendarDayPopout(iso, byDate);
                });

                btn.addEventListener('dblclick', async () => {
                    if (iso < todayIso) {
                        showToast('Past dates are locked.');
                        return;
                    }
                    try {
                        if (!entry) {
                            await updateCalendarDateStatus(iso, 'AVAILABLE', 'Available for bookings');
                        } else if (isAvail) {
                            await updateCalendarDateStatus(iso, 'BLOCKED', 'Busy / Unavailable');
                        } else if (!isBooked) {
                            await updateCalendarDateStatus(iso, 'DELETE');
                        }
                    } catch (err) {
                        showToast(err.message);
                    }
                });
                grid.appendChild(btn);
            }
        }

        renderSelectedDayInspector(state.selectedAvailDate, byDate);
        syncBookingAvailabilityFromCalendar();
    }

    $('#avail-cal-prev')?.addEventListener('click', () => { state.filters.calMonthOffset -= 1; renderAvailabilityCalendar(); });
    $('#avail-cal-next')?.addEventListener('click', () => { state.filters.calMonthOffset += 1; renderAvailabilityCalendar(); });
    $('#avail-cal-today')?.addEventListener('click', () => {
        state.filters.calMonthOffset = 0;
        state.selectedAvailDate = getLocalTodayIso();
        renderAvailabilityCalendar();
    });
    $('#avail-popout-close')?.addEventListener('click', closeCalendarDayPopout);
    $('#avail-day-popout')?.addEventListener('click', (e) => {
        if (e.target === e.currentTarget) closeCalendarDayPopout();
    });
    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && $('#avail-day-popout') && !$('#avail-day-popout').hidden) {
            closeCalendarDayPopout();
        }
    });

    $('#avail-date-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const date = $('#avail-date-input').value;
        const statusRaw = $('#avail-date-status').value;
        const note = $('#avail-date-note').value.trim();
        if (!date) return;
        const nowD = new Date();
        const todayStr = `${nowD.getFullYear()}-${String(nowD.getMonth() + 1).padStart(2, '0')}-${String(nowD.getDate()).padStart(2, '0')}`;
        if (date < todayStr) {
            showToast('Past dates are locked. Please select today or a future date.');
            return;
        }
        try {
            await api('/api/professional/availability', {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ date, status: statusRaw.toUpperCase(), note })
            });
            e.target.reset();
            await loadAvailability();
            showToast('Availability saved');
        } catch (err) {
            showToast(err.message);
        }
    });

    async function loadAvailability() {
        state.availabilityDates = await api('/api/professional/availability');
        renderAvailabilityCalendar();
    }

    // ==================== VIDEOS ====================
    function renderVideos() {
        const grid = $('#profile-videos-grid');
        renderKpisAndUsage();
        if (!grid) return;
        if (!state.videos.length) {
            grid.innerHTML = '<div class="ew-panel"><p>No videos uploaded yet. Add your showreel or audition clips above.</p></div>';
            return;
        }
        grid.innerHTML = '';
        state.videos.forEach((v) => {
            const card = document.createElement('article');
            card.className = 'ew-video-card';
            card.innerHTML = `
                <video src="${escapeHtml(v.videoUrl)}" controls preload="metadata" style="width:100%;border-radius:10px;background:#111;max-height:190px;"></video>
                <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;margin-top:8px;">
                    <div>
                        <strong style="font-size:0.95rem;">${escapeHtml(v.title)}</strong>
                        <div class="ew-app-meta">${escapeHtml(v.category)} • ${escapeHtml(v.durationLabel || '')} • ${escapeHtml(v.uploadedAt || '')}</div>
                    </div>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm">Delete</button>
                </div>
            `;
            card.querySelector('button').addEventListener('click', async () => {
                try {
                    await api(`/api/professional/videos/${v.id}`, { method: 'DELETE' });
                    state.videos = await api('/api/professional/videos');
                    renderVideos();
                    showToast('Video removed');
                } catch (err) {
                    showToast(err.message);
                }
            });
            grid.appendChild(card);
        });
    }

    $('#profile-video-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const title = $('#profile-video-title').value.trim();
        const category = $('#profile-video-category').value;
        const file = $('#profile-video-file').files?.[0];
        if (!title || !file) return;
        const submitBtn = $('#profile-video-submit');
        submitBtn.disabled = true;
        try {
            const fd = new FormData();
            fd.append('title', title);
            fd.append('category', category);
            fd.append('file', file);
            await api('/api/professional/videos', { method: 'POST', body: fd });
            e.target.reset();
            state.videos = await api('/api/professional/videos');
            renderVideos();
            showToast('Showreel uploaded successfully');
        } catch (err) {
            showToast(err.message);
        } finally {
            renderKpisAndUsage();
        }
    });

    // ==================== SMART UNIFIED MY APPLICATIONS MODULE (COMMAND CENTER) ====================
    function getAppsPrepNotesKey() {
        return `ew_pro_app_notes_${state.user?.id || 'me'}`;
    }

    function readPrepNotesMap() {
        try {
            const raw = localStorage.getItem(getAppsPrepNotesKey());
            return raw ? JSON.parse(raw) : {};
        } catch (_) {
            return {};
        }
    }

    function getPrepNote(uid) {
        if (!uid) return '';
        const map = readPrepNotesMap();
        return String(map[uid] || '');
    }

    function savePrepNote(uid, text) {
        if (!uid) return;
        const map = readPrepNotesMap();
        const trimmed = String(text || '').trim();
        if (trimmed) map[uid] = trimmed;
        else delete map[uid];
        try { localStorage.setItem(getAppsPrepNotesKey(), JSON.stringify(map)); } catch (_) {}
    }

    function getMonogram(name) {
        const clean = String(name || 'EW').trim();
        const words = clean.split(/\s+/).filter(Boolean);
        if (words.length >= 2) return (words[0][0] + words[1][0]).toUpperCase();
        return clean.slice(0, 2).toUpperCase() || 'EW';
    }

    function getCountdownMeta(dateStr, isCompleted = false, isDeclined = false) {
        const raw = String(dateStr || '').trim().slice(0, 10);
        if (!/^\d{4}-\d{2}-\d{2}$/.test(raw) || isCompleted || isDeclined) return null;
        const today = getLocalTodayIso();
        if (raw === today) return { label: '🕒 Today', urgent: true };
        const diffDays = Math.round((new Date(`${raw}T00:00:00`) - new Date(`${today}T00:00:00`)) / 86400000);
        if (diffDays === 1) return { label: '🕒 Tomorrow', urgent: true };
        if (diffDays > 1 && diffDays <= 7) return { label: `🕒 In ${diffDays}d`, urgent: true };
        if (diffDays > 7 && diffDays <= 45) return { label: `📅 In ${diffDays}d`, urgent: false };
        return null;
    }

    function syncAppsViewVisibility() {
        const view = state.filters.appsView || 'cards';
        const scope = state.filters.appsScope || 'all';
        const advStage = $('#apps-advanced-stage');
        const isBoardOrTable = view === 'board' || view === 'table';
        if (advStage) advStage.hidden = !isBoardOrTable;

        const secMap = {
            casting: $('#apps-casting-section'),
            brands: $('#apps-brands-section'),
            auditions: $('#apps-auditions-section'),
            events: $('#apps-events-section'),
            completed: $('#apps-completed-section')
        };
        Object.entries(secMap).forEach(([k, sec]) => {
            if (!sec) return;
            if (isBoardOrTable) {
                sec.hidden = true;
            } else {
                sec.hidden = scope !== 'all' && scope !== k;
            }
        });
    }

    function setAppsScope(scope) {
        const nextScope = scope || 'all';
        state.filters.appsScope = nextScope;
        state.filters.appsPreset = 'ALL';
        document.querySelectorAll('[data-apps-scope]').forEach((tab) => {
            const active = tab.dataset.appsScope === nextScope;
            tab.classList.toggle('active', active);
            tab.setAttribute('aria-selected', active ? 'true' : 'false');
        });
        syncAppsViewVisibility();
        renderApplicationsHistory();
    }

    function exportUnifiedApplicationsCsv(rows) {
        const csvCell = (val) => {
            const s = String(val ?? '').replace(/\r?\n/g, ' ');
            const safe = /^[=+\-@\t\r]/.test(s) ? `'${s}` : s;
            return `"${safe.replace(/"/g, '""')}"`;
        };
        const header = ['UID', 'Category', 'Title', 'Role / Type', 'Partner / Studio', 'Location', 'Stage', 'Status', 'Compensation', 'Schedule / Updated', 'Prep Note'];
        const lines = [
            header.map(csvCell).join(','),
            ...rows.map((r) => [
                r.uid,
                r.categoryLabel,
                r.title,
                r.roleOrType,
                r.partnerName,
                r.location,
                `Stage ${r.stageInfo.stage}/4`,
                r.status,
                r.compDisplay || '—',
                r.scheduleDate || r.updatedAt || r.appliedAt || '—',
                getPrepNote(r.uid)
            ].map(csvCell).join(','))
        ];
        const blob = new Blob(['\uFEFF' + lines.join('\r\n')], { type: 'text/csv;charset=utf-8;' });
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `EW-My-Applications-${getLocalTodayIso()}.csv`;
        document.body.appendChild(a);
        a.click();
        a.remove();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
        showToast(`Exported ${rows.length} applications to CSV`);
    }

    function bindSmartApplicationsControls() {
        document.querySelectorAll('[data-apps-scope]').forEach((tab) => {
            if (tab.dataset.bound) return;
            tab.dataset.bound = '1';
            tab.addEventListener('click', () => setAppsScope(tab.dataset.appsScope));
        });
        const searchInp = $('#apps-unified-search');
        if (searchInp && !searchInp.dataset.bound) {
            searchInp.dataset.bound = '1';
            searchInp.addEventListener('input', () => {
                state.filters.appsSearch = searchInp.value || '';
                renderApplicationsHistory();
            });
        }
        const stSel = $('#apps-status-filter');
        if (stSel && !stSel.dataset.bound) {
            stSel.dataset.bound = '1';
            stSel.addEventListener('change', () => {
                state.filters.appsStatus = stSel.value || 'ALL';
                renderApplicationsHistory();
            });
        }
        const sortSel = $('#apps-sort-select');
        if (sortSel && !sortSel.dataset.bound) {
            sortSel.dataset.bound = '1';
            sortSel.addEventListener('change', () => {
                state.filters.appsSort = sortSel.value || 'updated_desc';
                renderAllApplications();
            });
        }
        document.querySelectorAll('[data-apps-view]').forEach((btn) => {
            if (btn.dataset.bound) return;
            btn.dataset.bound = '1';
            btn.addEventListener('click', () => {
                state.filters.appsView = btn.dataset.appsView || 'cards';
                document.querySelectorAll('[data-apps-view]').forEach((b) => b.classList.toggle('active', b === btn));
                ['#all-applications-list', '#brand-applications-list', '#auditions-history-list', '#events-attended-history-list', '#completed-movies-review-list']
                    .forEach((sel) => $(sel)?.classList.toggle('ew-apps-compact', state.filters.appsView === 'compact'));
                renderAllApplications();
            });
        });
        document.querySelectorAll('[data-apps-preset]').forEach((btn) => {
            if (btn.dataset.bound) return;
            btn.dataset.bound = '1';
            btn.addEventListener('click', () => {
                state.filters.appsPreset = btn.dataset.appsPreset || 'ALL';
                document.querySelectorAll('[data-apps-preset]').forEach((b) => b.classList.toggle('active', b === btn));
                renderAllApplications();
            });
        });
        const refBtn = $('#apps-refresh-btn');
        if (refBtn && !refBtn.dataset.bound) {
            refBtn.dataset.bound = '1';
            refBtn.addEventListener('click', async () => {
                refBtn.disabled = true;
                try {
                    await refreshLiveWorkflow();
                    showToast('Applications pipeline synced');
                } catch (err) {
                    showToast(err.message || 'Sync failed');
                } finally {
                    refBtn.disabled = false;
                }
            });
        }
        const expBtn = $('#apps-export-csv');
        if (expBtn && !expBtn.dataset.bound) {
            expBtn.dataset.bound = '1';
            expBtn.addEventListener('click', () => {
                exportUnifiedApplicationsCsv(state._lastFilteredUnifiedApps || []);
            });
        }

        const appModal = $('#ew-app-detail-modal');
        if (appModal && !appModal.dataset.bound) {
            appModal.dataset.bound = '1';
            $('#ew-app-detail-close')?.addEventListener('click', () => { appModal.hidden = true; });
            $('#ew-app-detail-ok')?.addEventListener('click', () => { appModal.hidden = true; });
            appModal.addEventListener('click', (e) => { if (e.target === appModal) appModal.hidden = true; });
        }
    }
    bindSmartApplicationsControls();

    function normalizeStageInfo(statusRaw, completedFlag = false) {
        const st = String(statusRaw || 'APPLIED').toUpperCase();
        if (['REJECTED', 'WITHDRAWN', 'OFFER_DECLINED', 'DECLINED', 'CANCELLED', 'NOT_SELECTED'].includes(st)) {
            return { stage: 0, bucket: 'DECLINED', cancelled: true, badge: 'rejected', stateCls: 'is-cancelled' };
        }
        if (completedFlag || ['COMPLETED', 'PUBLISHED', 'DELIVERABLE_APPROVED', 'SETTLED'].includes(st)) {
            return { stage: 4, bucket: 'COMPLETED', cancelled: false, badge: 'accepted', stateCls: 'is-selected' };
        }
        if (['SELECTED', 'OFFER_SENT', 'OFFER_ACCEPTED', 'CONTRACT_SIGNED', 'CONFIRMED', 'ACCEPTED', 'APPROVED', 'HIRED'].includes(st)) {
            return { stage: 3, bucket: 'SELECTED', cancelled: false, badge: 'accepted', stateCls: 'is-selected' };
        }
        if (['SHORTLISTED', 'UNDER_REVIEW', 'AUDITION_INVITED', 'AUDITION_SCHEDULED', 'AUDITION_COMPLETED', 'RESCHEDULED', 'RESCHEDULE_REQUESTED', 'CHANGES_REQUESTED', 'DRAFT_SUBMITTED'].includes(st)) {
            return { stage: 2, bucket: 'UNDER_REVIEW', cancelled: false, badge: 'audition', stateCls: 'is-rescheduled' };
        }
        return { stage: 1, bucket: 'APPLIED', cancelled: false, badge: 'shortlisted', stateCls: 'is-pending' };
    }

    function renderAppPipeline(stage, cancelled, labels = ['Applied', 'Shortlisted', 'Confirmed', 'Completed']) {
        if (cancelled) {
            return `
                <div class="ew-pipeline is-cancelled" aria-label="Application closed">
                    <span class="ew-pipe-cancelled-bar">✕ Closed / Not Proceeding</span>
                </div>`;
        }
        return `
            <div class="ew-pipeline" aria-label="Application progress stage ${stage} of 4">
                ${labels.map((lbl, idx) => {
                    const stepNo = idx + 1;
                    const done = stepNo < stage;
                    const active = stepNo === stage;
                    return `
                        <div class="ew-pipe-step ${done ? 'is-done' : (active ? 'is-active' : '')}">
                            <span class="ew-pipe-dot">${done ? '✓' : stepNo}</span>
                            <span class="ew-pipe-lbl">${escapeHtml(lbl)}</span>
                        </div>`;
                }).join('')}
            </div>`;
    }

    function parseCompNum(val) {
        if (typeof val === 'number' && !Number.isNaN(val)) return val;
        const m = String(val || '').replace(/,/g, '').match(/\d+(\.\d+)?/);
        return m ? Number(m[0]) : 0;
    }

    function buildNormalizedBrandApps() {
        return [];
    }

    function openAppDetailModal(item) {
        const modal = $('#ew-app-detail-modal');
        if (!modal || !item) return;
        const stInfo = item.stageInfo || normalizeStageInfo(item.status, item.completed);
        $('#ew-app-detail-category') && ($('#ew-app-detail-category').textContent = item.categoryLabel || 'APPLICATION');
        const stEl = $('#ew-app-detail-status');
        if (stEl) {
            stEl.className = `ew-badge ${stInfo.badge}`;
            stEl.textContent = String(item.status || '').replaceAll('_', ' ');
        }
        $('#ew-app-detail-title') && ($('#ew-app-detail-title').textContent = item.title || 'Application Details');
        $('#ew-app-detail-subtitle') && ($('#ew-app-detail-subtitle').textContent = item.subtitle || `${item.partnerName || ''} • ${item.location || 'India'}`);

        const existingPrepNote = getPrepNote(item.uid);
        const bodyEl = $('#ew-app-detail-body');
        if (bodyEl) {
            bodyEl.innerHTML = `
                <div style="display:flex;align-items:center;gap:12px;margin-bottom:12px;padding:10px;border-radius:12px;background:rgba(255,255,255,0.04);border:1px solid rgba(255,214,170,0.16);">
                    ${item.posterUrl ? `<img src="${escapeHtml(item.posterUrl)}" alt="" style="width:52px;height:52px;object-fit:cover;border-radius:10px;">` : `<span class="ew-app-monogram">${escapeHtml(getMonogram(item.partnerName || item.title))}</span>`}
                    <div style="min-width:0;flex:1;">
                        <strong style="display:block;color:#ffffff;">${escapeHtml(item.partnerName || 'Partner')}</strong>
                        <span class="ew-app-meta">${escapeHtml(item.roleOrType || item.categoryLabel || 'Role')}</span>
                    </div>
                    ${item.countdown ? `<span class="ew-app-countdown ${item.countdown.urgent ? 'is-urgent' : ''}">${escapeHtml(item.countdown.label)}</span>` : ''}
                </div>
                <div style="margin-bottom:14px;">${renderAppPipeline(stInfo.stage, stInfo.cancelled, item.pipelineLabels)}</div>
                <div class="ew-pay-modal-details">
                    <div class="ew-pay-modal-row"><span>Role / Category</span><strong>${escapeHtml(item.roleOrType || '—')}</strong></div>
                    <div class="ew-pay-modal-row"><span>Partner / Studio</span><strong>${escapeHtml(item.partnerName || '—')}</strong></div>
                    <div class="ew-pay-modal-row"><span>Location / Mode</span><strong>${escapeHtml(item.location || 'India')}</strong></div>
                    <div class="ew-pay-modal-row"><span>Compensation / Fee</span><strong>${item.compDisplay ? escapeHtml(item.compDisplay) : 'As per agreement'}</strong></div>
                    <div class="ew-pay-modal-row"><span>Applied / Scheduled</span><strong>${escapeHtml(item.appliedAt || 'Recently')}</strong></div>
                    <div class="ew-pay-modal-row"><span>Last Activity</span><strong>${escapeHtml(item.updatedAt || item.appliedAt || '—')}</strong></div>
                    <div class="ew-pay-modal-notes">
                        <div class="ew-pay-modal-notes-label">Submission Note / Brief</div>
                        <div class="ew-pay-modal-notes-text">${escapeHtml(item.notes || 'No custom note attached.')}</div>
                    </div>
                </div>
                <div class="ew-app-prep-box">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                        <label for="ew-app-prep-note" style="font-size:0.78rem;font-weight:700;color:#fde68a;">📝 Private Prep &amp; Follow-up Notes</label>
                        <span class="ew-app-meta" style="font-size:0.72rem;">Saved privately to your browser</span>
                    </div>
                    <textarea id="ew-app-prep-note" class="ew-textarea" rows="3" placeholder="Jot down script cues, wardrobe notes, contact name, or next follow-up...">${escapeHtml(existingPrepNote)}</textarea>
                    <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:8px;">
                        <button type="button" id="ew-app-prep-clear" class="ew-btn ew-btn-outline ew-btn-xs">Clear</button>
                        <button type="button" id="ew-app-prep-save" class="ew-btn ew-btn-primary ew-btn-xs">Save Note</button>
                    </div>
                </div>`;

            bodyEl.querySelector('#ew-app-prep-save')?.addEventListener('click', () => {
                const val = bodyEl.querySelector('#ew-app-prep-note')?.value || '';
                savePrepNote(item.uid, val);
                showToast('Private prep note saved');
                renderAllApplications();
            });
            bodyEl.querySelector('#ew-app-prep-clear')?.addEventListener('click', () => {
                const ta = bodyEl.querySelector('#ew-app-prep-note');
                if (ta) ta.value = '';
                savePrepNote(item.uid, '');
                showToast('Prep note cleared');
                renderAllApplications();
            });
        }

        const primaryBtn = $('#ew-app-detail-primary');
        if (primaryBtn) {
            if (item.primaryActionLabel && typeof item.onPrimaryAction === 'function') {
                primaryBtn.textContent = item.primaryActionLabel;
                primaryBtn.hidden = false;
                primaryBtn.onclick = () => {
                    modal.hidden = true;
                    item.onPrimaryAction();
                };
            } else {
                primaryBtn.hidden = true;
                primaryBtn.onclick = null;
            }
        }
        modal.hidden = false;
    }

    function openCompanyProfileForApplication(companyId) {
        if (!companyId) {
            showToast('Company profile unavailable for this application.');
            return;
        }
        if (!window.EWCastingShowcase?.openStudioProfileById) {
            showToast('Company profile viewer is unavailable.');
            return;
        }
        window.EWCastingShowcase.openStudioProfileById(Number(companyId), {
            allowApply: false,
            appliedProjectIds: new Set(state.applications.map((a) => String(a.backendProjectId)))
        }).catch((err) => showToast(err.message || 'Could not load company profile'));
    }

    function renderApplicationsLists() {
        const recentBox = $('#recent-applications-list');
        if (recentBox) {
            const top = state.applications.slice(0, 4);
            recentBox.innerHTML = top.length ? top.map((a) => `
                <article class="ew-app-card" ${a.companyId ? `data-company-id="${escapeHtml(a.companyId)}" style="cursor:pointer;" title="Click to view company profile"` : ''}>
                    <div class="ew-app-info">
                        <h3>${escapeHtml(a.title)} <span class="module-tag">${escapeHtml(a.category)}</span></h3>
                        <div class="ew-app-meta">${escapeHtml(a.company)} • ${escapeHtml(a.location)} • Applied ${escapeHtml(formatEventTimestamp(a.appliedAtDateTime || a.appliedAt))}</div>
                    </div>
                    <span class="ew-badge shortlisted">${escapeHtml(a.status)}</span>
                </article>
            `).join('') : '<div class="ew-panel"><p>No casting applications yet. Browse live opportunities to apply.</p></div>';
            recentBox.querySelectorAll('.ew-app-card[data-company-id]').forEach((card) => {
                card.addEventListener('click', () => openCompanyProfileForApplication(card.dataset.companyId));
            });
        }
        renderAllApplications();
    }

    function findMyReview(targetType, bookingId) {
        return (state.myReviews || []).find((r) =>
            String(r.targetType || '').toUpperCase() === targetType && Number(r.bookingId) === Number(bookingId)
        ) || null;
    }

    function renderReviewBadgeOrAction(targetType, bookingId, eligible, title, subtitle) {
        const existing = findMyReview(targetType, bookingId);
        if (existing) {
            const stars = '★'.repeat(Number(existing.rating || 0)) + '☆'.repeat(Math.max(0, 5 - Number(existing.rating || 0)));
            return `
                <div class="ew-review-summary" style="margin-top:8px;padding:8px 10px;border-radius:10px;background:rgba(16,185,129,0.08);border:1px solid rgba(16,185,129,0.25);">
                    <div style="font-size:12px;font-weight:700;color:#065f46;">Rated ${stars} (${existing.rating}/5) — ${escapeHtml(existing.title || 'Submitted')}</div>
                    ${existing.description ? `<div class="ew-app-meta" style="margin-top:2px;">${escapeHtml(existing.description)}</div>` : ''}
                </div>`;
        }
        if (eligible) {
            return `
                <div style="margin-top:8px;">
                    <button type="button" class="ew-btn ew-btn-primary ew-btn-sm rate-review-btn"
                        data-rev-type="${escapeHtml(targetType)}"
                        data-rev-id="${escapeHtml(bookingId)}"
                        data-rev-title="${escapeHtml(title)}"
                        data-rev-sub="${escapeHtml(subtitle)}">★ Rate &amp; Give Feedback</button>
                </div>`;
        }
        return '';
    }

    function bindReviewButtons(root) {
        if (!root) return;
        root.querySelectorAll('.rate-review-btn').forEach((btn) => {
            btn.addEventListener('click', () => {
                openReviewModal({
                    targetType: btn.dataset.revType,
                    bookingId: Number(btn.dataset.revId),
                    title: btn.dataset.revTitle,
                    subtitle: btn.dataset.revSub
                });
            });
        });
    }

    function setReviewStarSelection(val) {
        const rating = Math.max(1, Math.min(5, Number(val) || 5));
        const input = $('#ew-review-rating');
        if (input) input.value = String(rating);
        document.querySelectorAll('#ew-review-stars [data-star]').forEach((btn) => {
            const s = Number(btn.dataset.star);
            btn.classList.toggle('ew-btn-primary', s <= rating);
            btn.classList.toggle('ew-btn-outline', s > rating);
        });
    }

    function openReviewModal({ targetType, bookingId, title, subtitle }) {
        state.activeReviewTarget = { targetType, bookingId };
        $('#ew-review-badge') && ($('#ew-review-badge').textContent = `${targetType === 'MOVIE' ? 'COMPLETED MOVIE' : 'COMPLETED EVENT'}`);
        $('#ew-review-title') && ($('#ew-review-title').textContent = `Rate & Feedback — ${title}`);
        $('#ew-review-subtitle') && ($('#ew-review-subtitle').textContent = subtitle || 'Share your experience after completion');
        $('#ew-review-headline') && ($('#ew-review-headline').value = '');
        $('#ew-review-description') && ($('#ew-review-description').value = '');
        setReviewStarSelection(5);
        $('#ew-review-modal').hidden = false;
    }

    document.querySelectorAll('#ew-review-stars [data-star]').forEach((btn) => {
        btn.addEventListener('click', () => setReviewStarSelection(btn.dataset.star));
    });
    $('#ew-review-modal-close')?.addEventListener('click', () => { $('#ew-review-modal').hidden = true; });
    $('#ew-review-cancel-btn')?.addEventListener('click', () => { $('#ew-review-modal').hidden = true; });
    $('#ew-review-modal')?.addEventListener('click', (e) => {
        if (e.target === $('#ew-review-modal')) $('#ew-review-modal').hidden = true;
    });
    $('#ew-review-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!state.activeReviewTarget) return;
        const submitBtn = $('#ew-review-submit-btn');
        if (submitBtn) submitBtn.disabled = true;
        try {
            await api('/api/platform/reviews', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    targetType: state.activeReviewTarget.targetType,
                    bookingId: state.activeReviewTarget.bookingId,
                    rating: Number($('#ew-review-rating')?.value || 5),
                    title: $('#ew-review-headline')?.value.trim() || 'Completed experience',
                    description: $('#ew-review-description')?.value.trim() || ''
                })
            });
            state.myReviews = await api('/api/platform/reviews/my').catch(() => state.myReviews);
            $('#ew-review-modal').hidden = true;
            renderApplicationsLists();
            renderEventInvitations();
            showToast('Rating & feedback submitted!');
        } catch (err) {
            showToast(err.message || 'Could not submit feedback');
        } finally {
            if (submitBtn) submitBtn.disabled = false;
        }
    });

    function collectAuditionItems(todayIso) {
        const baseAuds = (state.auditionInvitations || []).map((a) => {
            const st = String(a.status || '').toUpperCase();
            const appSt = String(a.applicationStatus || '').toUpperCase();
            const isPastDate = Boolean(a.auditionDate) && a.auditionDate <= todayIso;
            const isDeclined = st === 'CANCELLED' || st === 'DECLINED' || st === 'REJECTED' || appSt === 'REJECTED' || appSt === 'NOT_SELECTED';
            const isCompleted = !isDeclined && (st === 'COMPLETED' || st === 'ATTENDED' || Boolean(a.attended));
            const isGiven = !isDeclined && (isCompleted || st === 'CONFIRMED' || (st === 'RESCHEDULED' && isPastDate));
            const bucket = isDeclined ? 'DECLINED' : (isCompleted ? 'COMPLETED' : (isGiven ? 'SELECTED' : 'UNDER_REVIEW'));
            const stage = isDeclined ? 0 : (isCompleted ? 4 : (isGiven ? 3 : 2));
            return {
                ...a,
                status: isDeclined && (appSt === 'REJECTED' || appSt === 'NOT_SELECTED') ? appSt : a.status,
                _st: st,
                _isGiven: isGiven,
                _isCompleted: isCompleted,
                _isDeclined: isDeclined,
                _stageInfo: {
                    stage,
                    bucket,
                    cancelled: isDeclined,
                    badge: isDeclined ? 'rejected' : (isGiven ? 'accepted' : 'audition'),
                    stateCls: isDeclined ? 'is-cancelled' : (isGiven ? 'is-confirmed' : 'is-pending')
                }
            };
        });
        const existingAudKeys = new Set(baseAuds.map((a) => `${String(a.title || '').trim().toLowerCase()}::${String(a.roleName || a.assignedRole || '').trim().toLowerCase()}::${String(a.auditionDate || '')}`));
        const frInvites = (state.faceRequestInvites || [])
            .filter((inv) => {
                const key = `${String(inv.projectName || '').trim().toLowerCase()}::${String(inv.characterName || '').trim().toLowerCase()}::${String(inv.scheduledDate || '')}`;
                return !existingAudKeys.has(key);
            })
            .map((inv) => {
                const st = String(inv.status || 'INVITED').toUpperCase();
                const isPastDate = Boolean(inv.scheduledDate) && inv.scheduledDate <= todayIso;
                const isDeclined = st === 'CANCELLED' || st === 'DECLINED' || st === 'REJECTED';
                const isCompleted = !isDeclined && (st === 'COMPLETED' || st === 'ATTENDED' || st === 'SUBMITTED' || (st === 'ACCEPTED' && Boolean(inv.selfTapeVideoUrl)));
                const isGiven = !isDeclined && (isCompleted || st === 'ACCEPTED' || st === 'CONFIRMED' || isPastDate);
                const bucket = isDeclined ? 'DECLINED' : (isCompleted ? 'COMPLETED' : (isGiven ? 'SELECTED' : 'UNDER_REVIEW'));
                const stage = isDeclined ? 0 : (isCompleted ? 4 : (isGiven ? 3 : 2));
                return {
                    id: `fr-inv-${inv.id}`,
                    title: inv.projectName || 'Face Request Audition',
                    roleName: inv.characterName || 'Role',
                    studioName: inv.castingCompanyName || 'Casting Studio',
                    auditionMode: inv.auditionMode || 'Audition',
                    auditionDate: inv.scheduledDate || '',
                    auditionTime: inv.scheduledTime || '',
                    locationOrLink: inv.locationOrInstructions || inv.shootLocation || '',
                    message: inv.inviteMessage || inv.characterBriefSnapshot || '',
                    status: isDeclined ? (st === 'CANCELLED' ? 'DECLINED' : st) : (isCompleted ? 'COMPLETED' : inv.status),
                    updatedAt: inv.respondedAt || inv.createdAt || '',
                    _st: st,
                    _isGiven: isGiven,
                    _isCompleted: isCompleted,
                    _isDeclined: isDeclined,
                    _stageInfo: {
                        stage,
                        bucket,
                        cancelled: isDeclined,
                        badge: isDeclined ? 'rejected' : (isGiven ? 'accepted' : 'audition'),
                        stateCls: isDeclined ? 'is-cancelled' : (isGiven ? 'is-confirmed' : 'is-pending')
                    }
                };
            });
        return [...baseAuds, ...frInvites];
    }

    function collectEventItems(todayIso) {
        const eventsFromBookings = (state.eventInvitations || [])
            .filter((e) => {
                const st = String(e.status || '').toUpperCase();
                return Boolean(e.attended) || Boolean(e.completed)
                    || ['COMPLETED', 'ACCEPTED', 'CONFIRMED', 'REJECTED', 'DECLINED', 'CANCELLED'].includes(st);
            })
            .map((e) => {
                const st = String(e.status || '').toUpperCase();
                const isDeclined = ['REJECTED', 'DECLINED', 'CANCELLED', 'WITHDRAWN'].includes(st);
                const isPastDate = Boolean(e.eventDate) && e.eventDate <= todayIso;
                const isCompletedAttended = !isDeclined && (Boolean(e.completed) || st === 'COMPLETED' || String(e.eventStatus || '').toUpperCase() === 'COMPLETED' || isPastDate);
                return {
                    id: e.id,
                    eventId: e.eventId,
                    bookingCode: e.bookingCode,
                    eventName: e.eventName,
                    eventType: e.eventType || 'Event',
                    organizerName: e.organizerName || 'Organizer',
                    eventDate: e.eventDate || '',
                    startTime: e.startTime || '',
                    endTime: e.endTime || '',
                    location: e.location || '',
                    fee: e.counterOfferFee != null ? e.counterOfferFee : e.offeredFee,
                    status: e.status,
                    reviewEligible: !isDeclined && Boolean(e.reviewEligible),
                    _isCompletedAttended: isCompletedAttended,
                    _isConfirmed: !isDeclined && !isCompletedAttended,
                    _source: 'BOOKING'
                };
            });

        const bookingEventNames = new Set(eventsFromBookings.map((x) => `${String(x.eventName || '').toLowerCase()}::${x.eventDate || ''}`));
        const eventsFromApps = (state.eventApplications || [])
            .filter((a) => !(['SELECTED', 'ACCEPTED', 'CONFIRMED', 'COMPLETED'].includes(String(a.status || '').toUpperCase())
                && bookingEventNames.has(`${String(a.eventName || a.opportunityTitle || a.title || '').toLowerCase()}::${a.eventDate || ''}`)))
            .map((a) => {
                const stUpper = String(a.status || '').toUpperCase();
                return {
                    id: a.id,
                    eventId: a.eventId,
                    bookingCode: a.applicationCode || `EAPP-${a.id}`,
                    eventName: a.eventName || a.title || 'Event Role',
                    roleLabel: a.opportunityTitle || '',
                    eventType: a.eventType || a.requiredCategory || 'Event',
                    organizerName: a.organizerName || 'Event Organizer',
                    eventDate: a.eventDate || '',
                    startTime: '',
                    endTime: '',
                    location: a.location || '',
                    fee: a.proposedFee ?? a.expectedFee ?? a.offeredFee ?? 0,
                    status: a.status,
                    reviewEligible: false,
                    _isCompletedAttended: stUpper === 'COMPLETED',
                    _isConfirmed: ['SELECTED', 'ACCEPTED', 'CONFIRMED'].includes(stUpper),
                    _canWithdraw: ['APPLIED', 'SHORTLISTED'].includes(stUpper),
                    _source: 'APPLICATION'
                };
            });

        return [...eventsFromBookings, ...eventsFromApps];
    }

    function buildUnifiedPipelineData(todayIso) {
        const baseCasting = Array.isArray(state.applications) ? state.applications : [];
        const existingCastKeys = new Set(baseCasting.map((a) => `${String(a.title || '').trim().toLowerCase()}::${String(a.roleName || '').trim().toLowerCase()}`));
        const frCasting = (state.faceRequestApps || [])
            .filter((fa) => {
                const key = `${String(fa.projectName || '').trim().toLowerCase()}::${String(fa.characterName || '').trim().toLowerCase()}`;
                return !existingCastKeys.has(key);
            })
            .map((fa) => ({
                applicationId: `fr-app-${fa.id}`,
                title: fa.projectName || 'Casting Call',
                company: fa.castingCompanyName || 'Casting Studio',
                roleName: fa.characterName || 'Role',
                projectType: fa.projectType || 'Movie / Production',
                location: fa.artistCity || 'India',
                status: fa.status || 'APPLIED',
                completed: String(fa.status || '').toUpperCase() === 'COMPLETED',
                coverMessage: fa.coverMessage || fa.castingNotes || '',
                appliedAt: fa.appliedAt || '',
                appliedAtDateTime: fa.appliedAt || '',
                updatedAt: fa.updatedAt || fa.appliedAt || '',
                updatedAtDateTime: fa.updatedAt || fa.appliedAt || ''
            }));
        const castingRaw = [...baseCasting, ...frCasting];
        const brandRaw = buildNormalizedBrandApps();
        const audRaw = collectAuditionItems(todayIso);
        const evRaw = collectEventItems(todayIso);

        const castingItems = castingRaw.map((a) => {
            const uid = `casting:${a.applicationId}`;
            const st = String(a.status || '').toUpperCase();
            const stageInfo = normalizeStageInfo(a.status, a.completed);
            const compNum = parseCompNum(a.remunerationNumeric ?? a.budget);
            const compDisplay = a.remunerationNumeric != null && Number(a.remunerationNumeric) > 0
                ? `₹${Number(a.remunerationNumeric).toLocaleString('en-IN')}`
                : (a.budget || 'As per role call');
            const detail = {
                uid,
                categoryLabel: `CASTING • ${a.projectType || a.category || 'Role'}`,
                title: a.title || 'Untitled Project',
                subtitle: `${a.company || 'Studio'} • ${a.location || 'India'}`,
                posterUrl: a.projectPosterPath || '',
                status: a.status,
                completed: Boolean(a.completed),
                stageInfo,
                pipelineLabels: ['Applied', 'Shortlisted', 'Selected', 'Completed'],
                roleOrType: a.roleName || a.category || 'Casting Role',
                partnerName: a.company || 'Casting Studio',
                location: a.location || 'India',
                compDisplay,
                appliedAt: formatEventTimestamp(a.appliedAtDateTime || a.appliedAt) || 'Recently',
                updatedAt: formatEventTimestamp(a.updatedAtDateTime || a.updatedAt || a.appliedAtDateTime || a.appliedAt) || '—',
                notes: a.coverMessage || '',
                primaryActionLabel: a.companyId ? 'View Studio Profile' : null,
                onPrimaryAction: a.companyId ? () => openCompanyProfileForApplication(a.companyId) : null
            };
            return {
                uid,
                scope: 'casting',
                raw: a,
                title: detail.title,
                partnerName: detail.partnerName,
                roleOrType: detail.roleOrType,
                badgeLabel: `🎬 ${a.roleName || a.category || 'Casting'}`,
                categoryLabel: detail.categoryLabel,
                location: detail.location,
                status: a.status,
                stageInfo,
                compNum,
                compDisplay,
                scheduleDate: '',
                sortDate: String(a.updatedAtDateTime || a.appliedAtDateTime || a.updatedAt || a.appliedAt || ''),
                appliedAt: detail.appliedAt,
                updatedAt: detail.updatedAt,
                countdown: null,
                prepNote: getPrepNote(uid),
                needsAttention: ['AUDITION_INVITED', 'AUDITION_SCHEDULED', 'OFFER_SENT', 'SELECTED', 'RESCHEDULE_REQUESTED'].includes(st)
                    || (Boolean(a.reviewEligible) && !findMyReview('MOVIE', a.applicationId)),
                searchBlob: [a.title, a.company, a.roleName, a.category, a.location, a.projectType, a.coverMessage, a.status, getPrepNote(uid)].join(' ').toLowerCase(),
                openDetail: () => openAppDetailModal(detail)
            };
        });

        const brandItems = brandRaw.map((b) => {
            const uid = `brand:${b.key}`;
            const st = String(b.status || '').toUpperCase();
            const stageInfo = normalizeStageInfo(b.status, b.completed);
            const compNum = parseCompNum(b.compensation);
            const compDisplay = compNum > 0 ? `₹${Number(compNum).toLocaleString('en-IN')}` : 'Negotiable';
            const detail = {
                uid,
                categoryLabel: b.badgeLabel,
                title: b.title,
                subtitle: `${b.brandName} • ${b.location}`,
                posterUrl: '',
                status: b.status,
                completed: Boolean(b.completed),
                stageInfo,
                pipelineLabels: ['Applied', 'Brand Review', 'Hired / Contract', 'Completed'],
                roleOrType: b.badgeLabel,
                partnerName: b.brandName,
                location: b.location,
                compDisplay,
                appliedAt: formatEventTimestamp(b.appliedAt) || 'Recent',
                updatedAt: formatEventTimestamp(b.updatedAt || b.appliedAt) || '—',
                notes: b.notes || '',
                primaryActionLabel: b.nextAction,
                onPrimaryAction: () => switchView('brand-promotions')
            };
            return {
                uid,
                scope: 'brands',
                raw: b,
                title: detail.title,
                partnerName: detail.partnerName,
                roleOrType: detail.roleOrType,
                badgeLabel: `🏷️ ${b.badgeLabel}`,
                categoryLabel: detail.categoryLabel,
                location: detail.location,
                status: b.status,
                stageInfo,
                compNum,
                compDisplay,
                scheduleDate: '',
                sortDate: String(b.updatedAt || b.appliedAt || ''),
                appliedAt: detail.appliedAt,
                updatedAt: detail.updatedAt,
                countdown: null,
                prepNote: getPrepNote(uid),
                needsAttention: ['SELECTED', 'ACCEPTED', 'HIRED', 'CONTRACT_SENT', 'CHANGES_REQUESTED', 'OFFER_SENT', 'SHORTLISTED'].includes(st),
                searchBlob: [b.title, b.brandName, b.location, b.badgeLabel, b.status, b.notes, getPrepNote(uid)].join(' ').toLowerCase(),
                openDetail: () => openAppDetailModal(detail)
            };
        });

        const auditionItems = audRaw.map((a) => {
            const uid = `aud:${a.id}`;
            const stageInfo = a._stageInfo;
            const countdown = getCountdownMeta(a.auditionDate, a._isCompleted, a._isDeclined);
            const detail = {
                uid,
                categoryLabel: `AUDITION • ${a.auditionMode || 'Live'}`,
                title: a.title || 'Audition Invitation',
                subtitle: `${a.studioName || 'Studio'} • Role: ${a.roleName || 'Open'}`,
                posterUrl: '',
                status: a.status,
                completed: a._isCompleted,
                stageInfo,
                pipelineLabels: ['Invited', 'Scheduled', 'Confirmed', 'Evaluated'],
                roleOrType: a.roleName || 'Audition Role',
                partnerName: a.studioName || 'Casting Studio',
                location: a.locationOrLink || a.auditionMode || 'Online / Studio',
                compDisplay: a.projectStage || 'As per project call',
                appliedAt: a.auditionDate || 'Scheduled',
                updatedAt: a.auditionTime ? `${a.auditionDate || ''} ${a.auditionTime}` : (a.auditionDate || '—'),
                notes: a.message || '',
                countdown,
                primaryActionLabel: 'Open Audition Invites',
                onPrimaryAction: () => switchView('audition-invitations')
            };
            return {
                uid,
                scope: 'auditions',
                raw: a,
                title: detail.title,
                partnerName: detail.partnerName,
                roleOrType: detail.roleOrType,
                badgeLabel: `🎭 ${a.auditionMode || 'Audition'}`,
                categoryLabel: detail.categoryLabel,
                location: detail.location,
                status: a.status,
                stageInfo,
                compNum: 0,
                compDisplay: detail.compDisplay,
                scheduleDate: a.auditionDate || '',
                sortDate: String(a.auditionDate || a.updatedAt || ''),
                appliedAt: detail.appliedAt,
                updatedAt: detail.updatedAt,
                countdown,
                prepNote: getPrepNote(uid),
                needsAttention: !a._isGiven && !a._isDeclined,
                searchBlob: [a.title, a.roleName, a.studioName, a.auditionMode, a.locationOrLink, a.message, a.status, getPrepNote(uid)].join(' ').toLowerCase(),
                openDetail: () => openAppDetailModal(detail)
            };
        });

        const eventItems = evRaw.map((ev) => {
            const uid = `ev:${ev._source}:${ev.id}`;
            const stageInfo = normalizeStageInfo(ev.status, ev._isCompletedAttended);
            const compNum = Number(ev.fee || 0);
            const compDisplay = ev.fee != null && compNum > 0
                ? `₹${compNum.toLocaleString('en-IN')}`
                : (ev.fee != null ? '₹0' : 'As per booking');
            const countdown = getCountdownMeta(ev.eventDate, ev._isCompletedAttended, stageInfo.cancelled);
            const detail = {
                uid,
                categoryLabel: `EVENT • ${ev.eventType}`,
                title: ev.eventName || 'Event Role',
                subtitle: `${ev.organizerName} • ${ev.eventDate || 'TBA'}`,
                posterUrl: Array.isArray(ev.photos) && ev.photos[0] ? ev.photos[0] : (ev.imageUrl || ''),
                status: ev._isCompletedAttended ? 'COMPLETED' : ev.status,
                completed: ev._isCompletedAttended,
                stageInfo,
                pipelineLabels: ['Applied', 'Shortlisted', 'Booked', 'Attended'],
                roleOrType: ev.roleLabel || ev.eventType,
                partnerName: ev.organizerName,
                location: ev.location || 'Event Venue',
                compDisplay,
                appliedAt: ev.eventDate || 'TBA',
                updatedAt: ev.bookingCode || '—',
                notes: ev.roleLabel ? `Engaged as ${ev.roleLabel}` : 'Event participation & performance record.',
                countdown,
                primaryActionLabel: 'Open Events & Brand Hub',
                onPrimaryAction: () => switchView('event-invitations')
            };
            return {
                uid,
                scope: 'events',
                raw: ev,
                title: detail.title,
                partnerName: detail.partnerName,
                roleOrType: detail.roleOrType,
                badgeLabel: `📅 ${ev.eventType || 'Event'}`,
                categoryLabel: detail.categoryLabel,
                location: detail.location,
                status: detail.status,
                stageInfo,
                compNum,
                compDisplay,
                scheduleDate: ev.eventDate || '',
                sortDate: String(ev.eventDate || ''),
                appliedAt: detail.appliedAt,
                updatedAt: detail.updatedAt,
                countdown,
                prepNote: getPrepNote(uid),
                needsAttention: (ev._source === 'BOOKING' && Boolean(ev.reviewEligible) && !findMyReview('EVENT', ev.id))
                    || Boolean(countdown && countdown.urgent),
                searchBlob: [ev.eventName, ev.roleLabel, ev.organizerName, ev.location, ev.eventType, ev.bookingCode, ev.status, getPrepNote(uid)].join(' ').toLowerCase(),
                openDetail: () => openAppDetailModal(detail)
            };
        });

        return {
            castingItems,
            brandItems,
            auditionItems,
            eventItems,
            allUnified: [...castingItems, ...brandItems, ...auditionItems, ...eventItems]
        };
    }

    function matchesUnifiedCommonFilters(item) {
        const searchQ = (state.filters.appsSearch || '').trim().toLowerCase();
        const unifiedStatus = state.filters.appsStatus || 'ALL';
        const preset = state.filters.appsPreset || 'ALL';
        if (unifiedStatus !== 'ALL' && item.stageInfo.bucket !== unifiedStatus) return false;
        if (preset === 'ATTENTION' && !item.needsAttention) return false;
        if (preset === 'ACTIVE_DEALS' && !(item.stageInfo.stage === 2 || item.stageInfo.stage === 3)) return false;
        if (preset === 'PAID_VALUE' && !(item.compNum > 0)) return false;
        if (preset === 'WITH_NOTES' && !item.prepNote) return false;
        if (searchQ && !item.searchBlob.includes(searchQ)) return false;
        return true;
    }

    function sortUnifiedItems(list) {
        const sortMode = state.filters.appsSort || 'updated_desc';
        const copy = [...list];
        if (sortMode === 'title_asc') copy.sort((a, b) => String(a.title).localeCompare(String(b.title)));
        else if (sortMode === 'comp_desc') copy.sort((a, b) => Number(b.compNum || 0) - Number(a.compNum || 0));
        else if (sortMode === 'stage_desc') copy.sort((a, b) => b.stageInfo.stage - a.stageInfo.stage);
        else copy.sort((a, b) => String(b.sortDate || '').localeCompare(String(a.sortDate || '')));
        return copy;
    }

    function applyAppsFilterAndRender({ scope, status, preset }) {
        if (scope) setAppsScope(scope);
        if (status !== undefined) {
            state.filters.appsStatus = status;
            if ($('#apps-status-filter')) $('#apps-status-filter').value = status;
        }
        if (preset !== undefined) {
            state.filters.appsPreset = preset;
            document.querySelectorAll('[data-apps-preset]').forEach((b) => b.classList.toggle('active', b.dataset.appsPreset === preset));
        }
        renderAllApplications();
    }

    function renderAppsCommandDeck(allUnified, brandCount, auditionsGiven, completedCount) {
        const appliedCnt = allUnified.filter((x) => x.stageInfo.bucket === 'APPLIED').length;
        const reviewCnt = allUnified.filter((x) => x.stageInfo.bucket === 'UNDER_REVIEW').length;
        const selectedCnt = allUnified.filter((x) => x.stageInfo.bucket === 'SELECTED').length;
        const completedCnt = allUnified.filter((x) => x.stageInfo.bucket === 'COMPLETED').length;
        const declinedCnt = allUnified.filter((x) => x.stageInfo.bucket === 'DECLINED').length;
        const attentionCnt = allUnified.filter((x) => x.needsAttention).length;
        const paidItems = allUnified.filter((x) => x.compNum > 0);
        const totalValue = paidItems.reduce((sum, x) => sum + Number(x.compNum || 0), 0);
        const nonDeclined = Math.max(1, appliedCnt + reviewCnt + selectedCnt + completedCnt);
        const advanceRate = allUnified.length ? Math.round(((reviewCnt + selectedCnt + completedCnt) / nonDeclined) * 100) : 0;

        const strip = $('#applications-history-summary');
        if (strip) {
            const kpis = [
                {
                    lbl: 'Active Pipeline',
                    val: String(allUnified.length),
                    sub: `${reviewCnt + selectedCnt} advancing · ${advanceRate}% shortlist+ rate`,
                    scope: 'all', status: 'ALL', preset: 'ALL'
                },
                {
                    lbl: 'Completed',
                    val: String(completedCnt),
                    sub: `${auditionsGiven} auditions given · Click to view completed`,
                    scope: 'completed', status: 'ALL', preset: 'ALL'
                },
                {
                    lbl: 'Rejected',
                    val: String(declinedCnt),
                    sub: declinedCnt > 0 ? 'Rejected, declined or withdrawn' : 'No rejected applications',
                    scope: 'rejected', status: 'ALL', preset: 'ALL'
                },
                {
                    lbl: 'Tracked Deal Value',
                    val: totalValue > 0 ? `₹${totalValue.toLocaleString('en-IN')}` : `${brandCount} Brands`,
                    sub: paidItems.length > 0 ? `${paidItems.length} quoted or paid commitments` : 'Brand & event fee tracker',
                    scope: 'all', status: 'ALL', preset: 'PAID_VALUE'
                }
            ];
            strip.innerHTML = kpis.map((k) => `
                <button type="button" class="ew-apps-exec-kpi" data-exec-scope="${k.scope}" data-exec-status="${k.status}" data-exec-preset="${k.preset}">
                    <span class="ew-apps-exec-lbl">${escapeHtml(k.lbl)}</span>
                    <strong class="ew-apps-exec-val">${escapeHtml(k.val)}</strong>
                    <span class="ew-apps-exec-sub">${escapeHtml(k.sub)}</span>
                </button>`).join('');
            strip.querySelectorAll('[data-exec-scope]').forEach((btn) => {
                btn.onclick = () => applyAppsFilterAndRender({
                    scope: btn.dataset.execScope,
                    status: btn.dataset.execStatus,
                    preset: btn.dataset.execPreset
                });
            });
        }

        const funnel = $('#apps-funnel-strip');
        if (funnel) {
            const pct = (n) => Math.max(n > 0 ? 6 : 0, Math.round((n / nonDeclined) * 100));
            const curSt = state.filters.appsStatus || 'ALL';
            const stages = [
                { bucket: 'APPLIED', cls: 's-applied', label: 'Applied', count: appliedCnt },
                { bucket: 'UNDER_REVIEW', cls: 's-review', label: 'Review / Shortlisted', count: reviewCnt },
                { bucket: 'SELECTED', cls: 's-selected', label: 'Selected / Offers', count: selectedCnt },
                { bucket: 'COMPLETED', cls: 's-completed', label: 'Completed', count: completedCnt }
            ];
            funnel.innerHTML = `
                <div class="ew-apps-funnel-head">
                    <strong>Pipeline Conversion Funnel</strong>
                    <span>${appliedCnt + reviewCnt + selectedCnt + completedCnt} live items · ${declinedCnt} closed · Click any stage to filter</span>
                </div>
                <div class="ew-apps-funnel-track" role="group" aria-label="Pipeline stage distribution">
                    ${stages.map((s) => `<div class="ew-funnel-seg ${s.cls}" style="width:${pct(s.count)}%;" data-funnel-bucket="${s.bucket}" title="${escapeHtml(s.label)}: ${s.count}"></div>`).join('')}
                </div>
                <div class="ew-apps-funnel-legend">
                    ${stages.map((s) => `
                        <button type="button" class="ew-funnel-pill ${s.cls}${curSt === s.bucket ? ' is-selected' : ''}" data-funnel-bucket="${s.bucket}">
                            <i></i><span>${escapeHtml(s.label)}: <strong>${s.count}</strong></span>
                        </button>`).join('')}
                    ${declinedCnt > 0 ? `<button type="button" class="ew-funnel-pill" data-funnel-bucket="DECLINED">Declined / Withdrawn: <strong>${declinedCnt}</strong></button>` : ''}
                </div>`;
            funnel.querySelectorAll('[data-funnel-bucket]').forEach((el) => {
                el.addEventListener('click', () => {
                    const b = el.dataset.funnelBucket;
                    const next = state.filters.appsStatus === b ? 'ALL' : b;
                    applyAppsFilterAndRender({ status: next });
                });
            });
        }
    }

    function renderMiniPipeDots(stage, cancelled) {
        if (cancelled) return '<span class="ew-pipe-dots-mini" title="Closed"><i></i><i></i><i></i><i></i></span>';
        const dots = [1, 2, 3, 4].map((n) => {
            const cls = n < stage ? 'on' : (n === stage ? 'curr' : '');
            return `<i class="${cls}"></i>`;
        }).join('');
        return `<span class="ew-pipe-dots-mini" title="Stage ${stage}/4">${dots}</span>`;
    }

    function renderAdvancedKanbanOrTable(filteredRows) {
        const advStage = $('#apps-advanced-stage');
        const view = state.filters.appsView || 'cards';
        if (!advStage || (view !== 'board' && view !== 'table')) return;

        const byUid = new Map(filteredRows.map((r) => [r.uid, r]));

        if (view === 'board') {
            const cols = [
                { stage: 1, title: '1. Applied & Pitched', items: filteredRows.filter((r) => !r.stageInfo.cancelled && r.stageInfo.stage <= 1) },
                { stage: 2, title: '2. Review & Scheduled', items: filteredRows.filter((r) => !r.stageInfo.cancelled && r.stageInfo.stage === 2) },
                { stage: 3, title: '3. Offers & Selected', items: filteredRows.filter((r) => !r.stageInfo.cancelled && r.stageInfo.stage === 3) },
                { stage: 4, title: '4. Completed & Credits', items: filteredRows.filter((r) => !r.stageInfo.cancelled && r.stageInfo.stage >= 4) }
            ];
            const closedRows = filteredRows.filter((r) => r.stageInfo.cancelled);

            advStage.innerHTML = `
                <div class="ew-kanban-grid">
                    ${cols.map((col) => {
                        const colVal = col.items.reduce((s, x) => s + Number(x.compNum || 0), 0);
                        return `
                        <div class="ew-kanban-col">
                            <div class="ew-kanban-col-head">
                                <span class="ew-kanban-col-title">${escapeHtml(col.title)}</span>
                                <span class="ew-kanban-col-sub">${col.items.length}${colVal > 0 ? ` · ₹${colVal.toLocaleString('en-IN')}` : ''}</span>
                            </div>
                            ${col.items.length ? col.items.map((item) => `
                                <div class="ew-kanban-card scope-${escapeHtml(item.scope)}" data-adv-uid="${escapeHtml(item.uid)}" tabindex="0" role="button">
                                    <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;flex-wrap:wrap;">
                                        <span class="module-tag">${escapeHtml(item.badgeLabel)}</span>
                                        ${item.countdown ? `<span class="ew-app-countdown ${item.countdown.urgent ? 'is-urgent' : ''}">${escapeHtml(item.countdown.label)}</span>` : ''}
                                        ${item.prepNote ? '<span class="ew-app-note-pill" title="Has private prep note">📝 Note</span>' : ''}
                                    </div>
                                    <div class="ew-kanban-card-title">${escapeHtml(item.title)}</div>
                                    <div class="ew-kanban-card-meta">${escapeHtml(item.partnerName)} • ${escapeHtml(item.roleOrType)}</div>
                                    <div class="ew-kanban-card-foot">
                                        <span class="ew-badge ${item.stageInfo.badge}">${escapeHtml(String(item.status || '').replaceAll('_', ' '))}</span>
                                        <span class="ew-kanban-col-sub">${escapeHtml(item.compNum > 0 ? item.compDisplay : (item.sortDate ? item.sortDate.slice(0, 10) : 'Recent'))}</span>
                                    </div>
                                </div>`).join('') : '<div class="ew-kanban-empty">No applications in this stage</div>'}
                        </div>`;
                    }).join('')}
                </div>
                ${closedRows.length ? `
                    <details class="ew-kanban-closed-drawer">
                        <summary>Archived / Declined / Withdrawn (${closedRows.length})</summary>
                        <div class="ew-grid-2" style="margin-top:10px;">
                            ${closedRows.map((item) => `
                                <div class="ew-kanban-card scope-${escapeHtml(item.scope)}" data-adv-uid="${escapeHtml(item.uid)}" tabindex="0" role="button">
                                    <div class="ew-kanban-card-title">${escapeHtml(item.title)}</div>
                                    <div class="ew-kanban-card-meta">${escapeHtml(item.partnerName)} • ${escapeHtml(String(item.status || '').replaceAll('_', ' '))}</div>
                                </div>`).join('')}
                        </div>
                    </details>` : ''}`;
        } else {
            advStage.innerHTML = `
                <div class="ew-panel ew-table-wrap">
                    <table class="ew-table">
                        <thead>
                            <tr>
                                <th>Project &amp; Partner</th>
                                <th>Channel</th>
                                <th>Pipeline Stage</th>
                                <th>Status</th>
                                <th>Fee / Schedule</th>
                                <th>Inspect</th>
                            </tr>
                        </thead>
                        <tbody>
                            ${filteredRows.length ? filteredRows.map((item) => `
                                <tr data-adv-uid="${escapeHtml(item.uid)}" style="cursor:pointer;">
                                    <td>
                                        <div style="display:flex;align-items:center;gap:10px;">
                                            <span class="ew-app-monogram" style="width:36px;height:36px;font-size:0.8rem;">${escapeHtml(getMonogram(item.partnerName || item.title))}</span>
                                            <div>
                                                <strong>${escapeHtml(item.title)}</strong>
                                                <div class="ew-app-meta">${escapeHtml(item.partnerName)} • ${escapeHtml(item.roleOrType)}</div>
                                            </div>
                                        </div>
                                    </td>
                                    <td><span class="module-tag">${escapeHtml(item.badgeLabel)}</span></td>
                                    <td>${renderMiniPipeDots(item.stageInfo.stage, item.stageInfo.cancelled)} <span class="ew-app-meta">${item.stageInfo.cancelled ? 'Closed' : `Stage ${item.stageInfo.stage}/4`}</span></td>
                                    <td>
                                        <span class="ew-badge ${item.stageInfo.badge}">${escapeHtml(String(item.status || '').replaceAll('_', ' '))}</span>
                                        ${item.prepNote ? ' <span class="ew-app-note-pill">📝 Note</span>' : ''}
                                    </td>
                                    <td>
                                        <strong>${escapeHtml(item.compNum > 0 ? item.compDisplay : (item.sortDate ? item.sortDate.slice(0, 10) : '—'))}</strong>
                                        ${item.countdown ? `<div><span class="ew-app-countdown ${item.countdown.urgent ? 'is-urgent' : ''}">${escapeHtml(item.countdown.label)}</span></div>` : ''}
                                    </td>
                                    <td><button type="button" class="ew-btn ew-btn-outline ew-btn-xs" data-adv-uid="${escapeHtml(item.uid)}">Inspect</button></td>
                                </tr>`).join('') : `
                                <tr><td colspan="6" style="text-align:center;padding:24px;color:#e6cdc3;">No applications match the active filters.</td></tr>`}
                        </tbody>
                    </table>
                </div>`;
        }

        advStage.querySelectorAll('[data-adv-uid]').forEach((el) => {
            const openFn = () => byUid.get(el.dataset.advUid)?.openDetail();
            el.addEventListener('click', (e) => {
                e.stopPropagation();
                openFn();
            });
            if (el.getAttribute('role') === 'button') {
                el.addEventListener('keydown', (e) => {
                    if (e.key === 'Enter' || e.key === ' ') {
                        e.preventDefault();
                        openFn();
                    }
                });
            }
        });
    }

    function renderSimpleAppsList(rows) {
        const box = $('#apps-simple-list');
        if (!box) return;
        const list = Array.isArray(rows) ? rows : [];
        if (!list.length) {
            box.innerHTML = `<div class="ew-simple-app-empty">No applications match this filter. <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" id="apps-simple-reset-btn" style="margin-left:8px;">Reset Filters</button></div>`;
            $('#apps-simple-reset-btn')?.addEventListener('click', () => {
                state.filters.appsScope = 'all';
                state.filters.appsStatus = 'ALL';
                state.filters.appsSearch = '';
                state.filters.appsPreset = 'ALL';
                if ($('#apps-unified-search')) $('#apps-unified-search').value = '';
                if ($('#apps-status-filter')) $('#apps-status-filter').value = 'ALL';
                document.querySelectorAll('[data-apps-scope]').forEach((t) => {
                    const active = t.dataset.appsScope === 'all';
                    t.classList.toggle('active', active);
                    t.setAttribute('aria-selected', active ? 'true' : 'false');
                });
                renderApplicationsHistory();
            });
            return;
        }
        const scopeLabel = {
            casting: 'Casting',
            brands: 'Brand',
            auditions: 'Audition',
            events: 'Event'
        };
        const fmtStatus = (s) => String(s || 'Applied')
            .replaceAll('_', ' ')
            .toLowerCase()
            .replace(/\b\w/g, (c) => c.toUpperCase());
        const fmtDate = (d) => {
            if (!d) return '';
            const iso = String(d).slice(0, 10);
            if (!/^\d{4}-\d{2}-\d{2}$/.test(iso)) return String(d);
            const dt = new Date(`${iso}T00:00:00`);
            if (Number.isNaN(dt.getTime())) return iso;
            return dt.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
        };
        const renderField = (label, value, isLink) => {
            if (!value || value === '—') return '';
            if (isLink && /^https?:\/\//i.test(String(value).trim())) {
                const url = String(value).trim();
                return `<div class="ew-simple-kv"><span>${escapeHtml(label)}</span><a href="${escapeHtml(url)}" target="_blank" rel="noopener" class="ew-simple-link">${escapeHtml(url)}</a></div>`;
            }
            return `<div class="ew-simple-kv"><span>${escapeHtml(label)}</span><strong>${escapeHtml(value)}</strong></div>`;
        };
        const byUid = new Map(list.map((x) => [x.uid, x]));
        box.innerHTML = list.map((item) => {
            const raw = item.raw || {};
            const typeTxt = scopeLabel[item.scope] || 'Application';
            const stTxt = item.stageInfo?.bucket === 'DECLINED'
                ? fmtStatus(item.status || 'Rejected')
                : (item.stageInfo?.bucket === 'COMPLETED'
                    ? (item.scope === 'auditions' ? 'Completed / Attended' : 'Completed')
                    : (raw._isGiven ? 'Attended / Given' : fmtStatus(item.status)));
            const bClass = item.stageInfo?.badge || 'applied';

            const kvs = [];
            if (item.scope === 'casting') {
                kvs.push(renderField('Studio', item.partnerName));
                kvs.push(renderField('Role', item.roleOrType));
                kvs.push(renderField('Location', item.location));
                kvs.push(renderField('Fee / Budget', item.compDisplay));
                kvs.push(renderField('Applied On', item.appliedAt));
                kvs.push(renderField('Last Updated', item.updatedAt));
            } else if (item.scope === 'auditions') {
                const dtParts = [fmtDate(raw.auditionDate), raw.auditionTime].filter(Boolean).join(' • ');
                kvs.push(renderField('Studio', item.partnerName));
                kvs.push(renderField('Role', item.roleOrType));
                kvs.push(renderField('Date & Time', dtParts));
                kvs.push(renderField('Mode', raw.auditionMode || 'Online'));
                kvs.push(renderField('Venue / Link', raw.locationOrLink, true));
                kvs.push(renderField('Stage', raw.projectStage));
                if (raw.createdAt || raw.invitedAt) {
                    kvs.push(renderField('Invite Received', formatEventTimestamp(raw.invitedAt || raw.createdAt)));
                }
            } else if (item.scope === 'events') {
                kvs.push(renderField('Organizer', item.partnerName));
                kvs.push(renderField('Event Date', fmtDate(raw.eventDate)));
                kvs.push(renderField('Location', item.location));
                kvs.push(renderField('Fee', item.compDisplay));
                kvs.push(renderField('Booking Ref', raw.bookingCode));
            } else {
                kvs.push(renderField('Brand', item.partnerName));
                kvs.push(renderField('Location', item.location));
                kvs.push(renderField('Proposed Fee', item.compDisplay));
                kvs.push(renderField('Applied / Updated', item.updatedAt || item.appliedAt));
            }

            const noteTxt = String(raw.message || raw.coverMessage || raw.notes || '').trim();
            const countdownHtml = item.countdown?.label
                ? `<span class="ew-simple-countdown">${escapeHtml(item.countdown.label)}</span>`
                : '';

            let reviewHtml = '';
            if (item.scope === 'casting' && raw.applicationId) {
                reviewHtml = renderReviewBadgeOrAction('MOVIE', raw.applicationId, Boolean(raw.reviewEligible), item.title, `${item.partnerName} • ${item.roleOrType}`);
            } else if (item.scope === 'events' && raw.id) {
                reviewHtml = renderReviewBadgeOrAction('EVENT', raw.id, Boolean(raw.reviewEligible), item.title, `${item.partnerName} • ${raw.eventDate || ''}`);
            }

            let primaryBtn = '';
            if (item.scope === 'casting' && raw.companyId) {
                primaryBtn = `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm ew-simple-company-btn" data-company-id="${escapeHtml(raw.companyId)}">Company Profile</button>`;
            } else if (item.scope === 'auditions') {
                primaryBtn = `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-goto-view="audition-invitations">Manage Invites</button>`;
            } else if (item.scope === 'brands') {
                primaryBtn = `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-goto-view="brand-promotions">${escapeHtml(raw.nextAction || 'Open Brand')}</button>`;
            }

            return `
            <article class="ew-simple-app-row" data-simple-uid="${escapeHtml(item.uid)}">
                <div class="ew-simple-card-head">
                    <div class="ew-simple-app-top">
                        <span class="ew-simple-type is-${escapeHtml(item.scope || 'casting')}">${escapeHtml(typeTxt)}</span>
                        <strong class="ew-simple-title">${escapeHtml(item.title || 'Untitled')}</strong>
                        ${item.roleOrType && item.scope !== 'casting' ? `<span class="ew-simple-role">· ${escapeHtml(item.roleOrType)}</span>` : ''}
                    </div>
                    <div class="ew-simple-badges">
                        ${countdownHtml}
                        <span class="ew-badge ${escapeHtml(bClass)}">${escapeHtml(stTxt)}</span>
                    </div>
                </div>
                <div class="ew-simple-kv-grid">${kvs.join('')}</div>
                ${noteTxt ? `<div class="ew-simple-note">${escapeHtml(noteTxt)}</div>` : ''}
                ${reviewHtml}
                <div class="ew-simple-actions">
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm ew-simple-view-btn" data-simple-uid="${escapeHtml(item.uid)}">View Full Details</button>
                    ${primaryBtn}
                </div>
            </article>`;
        }).join('');

        bindReviewButtons(box);
        box.querySelectorAll('.ew-simple-view-btn').forEach((btn) => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                byUid.get(btn.dataset.simpleUid)?.openDetail();
            });
        });
        box.querySelectorAll('.ew-simple-company-btn').forEach((btn) => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                openCompanyProfileForApplication(btn.dataset.companyId);
            });
        });
        box.querySelectorAll('[data-goto-view]').forEach((btn) => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                switchView(btn.dataset.gotoView);
            });
        });
    }

    function renderApplicationsHistory() {
        const todayIso = getLocalTodayIso();
        const { castingItems, brandItems, auditionItems, eventItems, allUnified } = state._pipelineData || buildUnifiedPipelineData(todayIso);
        const brandAppsAll = brandItems.map((x) => x.raw);
        const auditionsAll = auditionItems.map((x) => x.raw);
        const eventsAll = eventItems.map((x) => x.raw);
        const completedMoviesCount = castingItems.filter((x) => x.raw.completed || x.raw.reviewEligible).length;

        const lim = activeLimits();
        const quotaPill = $('#apps-quota-pill');
        if (quotaPill) {
            const atCap = isQuotaReached(lim.projectApplicationsUsed, lim.projectApplicationsLimit);
            quotaPill.innerHTML = lim.projectApplicationsLimit < 0
                ? `<strong>${escapeHtml(lim.planName)}:</strong> ${lim.projectApplicationsUsed} Projects / Unlimited ★`
                : `<strong>Monthly Quota:</strong> ${lim.projectApplicationsUsed} / ${lim.projectApplicationsLimit} Used`;
            quotaPill.classList.toggle('is-limit-hit', atCap);
        }

        const pendingAuds = auditionsAll.filter((a) => !a._isGiven && !a._isDeclined).length;
        const acceptedBrands = brandAppsAll.filter((b) => ['SELECTED', 'ACCEPTED', 'HIRED', 'CONTRACT_SENT'].includes(String(b.status || '').toUpperCase())).length;
        const unreviewedDone = (state.applications || []).filter((a) => a.reviewEligible && !findMyReview('MOVIE', a.applicationId)).length
            + eventsAll.filter((e) => e.reviewEligible && !findMyReview('EVENT', e.id)).length;
        const nudgeBox = $('#apps-action-nudge');
        if (nudgeBox) {
            if (unreviewedDone > 0 || pendingAuds > 0 || acceptedBrands > 0) {
                const msgParts = [];
                if (pendingAuds > 0) msgParts.push(`<strong>${pendingAuds}</strong> upcoming audition invite${pendingAuds === 1 ? '' : 's'}`);
                if (acceptedBrands > 0) msgParts.push(`<strong>${acceptedBrands}</strong> active brand collaboration${acceptedBrands === 1 ? '' : 's'}`);
                if (unreviewedDone > 0) msgParts.push(`<strong>${unreviewedDone}</strong> completed project${unreviewedDone === 1 ? '' : 's'} ready for your rating`);
                nudgeBox.innerHTML = `
                    <div class="ew-apps-nudge-msg">⚡ Next Actions: ${msgParts.join(' &bull; ')}</div>
                    <div class="ew-apps-nudge-btns">
                        ${pendingAuds > 0 ? '<button type="button" class="ew-btn ew-btn-outline ew-btn-xs" data-nudge-scope="auditions">Check Auditions</button>' : ''}
                        ${acceptedBrands > 0 ? '<button type="button" class="ew-btn ew-btn-outline ew-btn-xs" data-nudge-scope="brands">Open Brand Apps</button>' : ''}
                        ${unreviewedDone > 0 ? '<button type="button" class="ew-btn ew-btn-primary ew-btn-xs" data-nudge-scope="completed">Leave Reviews</button>' : ''}
                    </div>`;
                nudgeBox.querySelectorAll('[data-nudge-scope]').forEach((b) => {
                    b.onclick = () => setAppsScope(b.dataset.nudgeScope);
                });
                nudgeBox.hidden = false;
            } else {
                nudgeBox.hidden = true;
            }
        }

        const totalAllActivity = allUnified.length;
        const auditionsGiven = auditionsAll.filter((a) => a._isGiven).length;
        const completedTotal = allUnified.filter((x) => x.stageInfo.bucket === 'COMPLETED').length;
        const rejectedTotal = allUnified.filter((x) => x.stageInfo.bucket === 'DECLINED').length;
        const tabCounts = {
            all: totalAllActivity,
            casting: castingItems.length,
            brands: brandItems.length,
            auditions: auditionItems.length,
            events: eventItems.length,
            completed: completedTotal,
            rejected: rejectedTotal
        };
        Object.entries(tabCounts).forEach(([k, val]) => {
            const el = $(`#apps-tab-count-${k}`);
            if (el) el.textContent = String(val);
        });

        renderAppsCommandDeck(allUnified, brandItems.length, auditionsGiven, completedTotal);

        const scope = state.filters.appsScope || 'all';
        const scopedFiltered = sortUnifiedItems(allUnified.filter((item) => {
            if (scope === 'completed') {
                if (item.stageInfo.bucket !== 'COMPLETED') return false;
            } else if (scope === 'rejected') {
                if (item.stageInfo.bucket !== 'DECLINED') return false;
            } else if (scope !== 'all' && item.scope !== scope) {
                return false;
            }
            return matchesUnifiedCommonFilters(item);
        }));
        state._lastFilteredUnifiedApps = scopedFiltered;
        syncAppsViewVisibility();
        renderSimpleAppsList(scopedFiltered);
        renderAdvancedKanbanOrTable(scopedFiltered);

        // Brand Applications Section
        const brandBox = $('#brand-applications-list');
        const brandCount = $('#apps-brands-count');
        const brandFiltered = sortUnifiedItems(brandItems.filter(matchesUnifiedCommonFilters));

        if (brandCount) brandCount.textContent = `${brandFiltered.length}${brandFiltered.length !== brandItems.length ? ` of ${brandItems.length}` : ''} Brand App${brandFiltered.length === 1 ? '' : 's'}`;
        if (brandBox) {
            brandBox.innerHTML = brandFiltered.length ? brandFiltered.map((item) => {
                const b = item.raw;
                return `
                <article class="ew-app-card ew-my-app-card ${item.stageInfo.stateCls}" data-brand-key="${escapeHtml(b.key)}">
                    <div class="ew-aud-card-top">
                        <div class="ew-aud-tags">
                            <span class="module-tag">${escapeHtml(b.badgeLabel)}</span>
                            ${item.prepNote ? '<span class="ew-app-note-pill">📝 Note</span>' : ''}
                        </div>
                        <span class="ew-badge ${item.stageInfo.badge}">${escapeHtml(String(b.status || '').replaceAll('_', ' '))}</span>
                    </div>
                    <div class="ew-my-app-head">
                        <span class="ew-app-monogram">${escapeHtml(getMonogram(b.brandName))}</span>
                        <div class="ew-aud-title-block">
                            <h3>${escapeHtml(b.title)}</h3>
                            <div class="ew-aud-role">${escapeHtml(b.brandName)} • ${escapeHtml(b.location)}</div>
                        </div>
                    </div>
                    ${renderAppPipeline(item.stageInfo.stage, item.stageInfo.cancelled, ['Applied', 'Brand Review', 'Hired / Contract', 'Completed'])}
                    <div class="ew-aud-meta-grid">
                        <div class="ew-aud-meta-item"><span>Proposed Fee</span><strong>${escapeHtml(item.compDisplay)}</strong></div>
                        <div class="ew-aud-meta-item"><span>Applied / Updated</span><strong>${escapeHtml(formatEventTimestamp(b.updatedAt || b.appliedAt) || 'Recent')}</strong></div>
                    </div>
                    ${b.notes ? `<p class="ew-app-note ew-aud-note">${escapeHtml(b.notes)}</p>` : ''}
                    <div class="ew-aud-actions">
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm view-brand-app-detail" data-brand-uid="${escapeHtml(item.uid)}">Inspect Details</button>
                        <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-goto-view="${escapeHtml(b.nextView || 'brand-promotions')}">${escapeHtml(b.nextAction)}</button>
                    </div>
                </article>`;
            }).join('') : '<div class="ew-panel ew-aud-empty"><p>No applications match this filter.</p></div>';

            const brandByUid = new Map(brandFiltered.map((x) => [x.uid, x]));
            brandBox.querySelectorAll('.view-brand-app-detail').forEach((btn) => {
                btn.addEventListener('click', (e) => {
                    e.stopPropagation();
                    brandByUid.get(btn.dataset.brandUid)?.openDetail();
                });
            });
        }

        // Auditions Given Section
        const audBox = $('#auditions-history-list');
        const audCount = $('#auditions-history-count');
        const audFilter = state.filters.audHistFilter || 'All';
        const audFiltered = sortUnifiedItems(auditionItems.filter((item) => {
            const a = item.raw;
            if (audFilter === 'Given' && !a._isGiven) return false;
            if (audFilter === 'Scheduled' && (a._isGiven || a._isDeclined)) return false;
            if (audFilter === 'Declined' && !a._isDeclined) return false;
            return matchesUnifiedCommonFilters(item);
        }));

        if (audCount) audCount.textContent = `${audFiltered.length}${audFiltered.length !== auditionItems.length ? ` of ${auditionItems.length}` : ''} Audition${audFiltered.length === 1 ? '' : 's'}`;
        if (audBox) {
            audBox.innerHTML = audFiltered.length ? audFiltered.map((item) => {
                const a = item.raw;
                const outcomeLabel = a._st === 'CONFIRMED' || a._st === 'COMPLETED' || a._st === 'ATTENDED'
                    ? (a.auditionDate && a.auditionDate <= todayIso ? 'Attended / Given ✓' : 'Confirmed ✓')
                    : (a._st === 'CANCELLED' || a._st === 'DECLINED' ? 'Declined' : String(a.status || '').replaceAll('_', ' '));
                return `
                    <article class="ew-opp-card ew-aud-card ${item.stageInfo.stateCls}">
                        <div class="ew-aud-card-top">
                            <div class="ew-aud-tags">
                                <span class="module-tag">🎬 ${escapeHtml(a.auditionMode || 'Audition')}</span>
                                ${item.countdown ? `<span class="ew-app-countdown ${item.countdown.urgent ? 'is-urgent' : ''}">${escapeHtml(item.countdown.label)}</span>` : ''}
                                ${item.prepNote ? '<span class="ew-app-note-pill">📝 Note</span>' : ''}
                            </div>
                            <span class="ew-badge ${item.stageInfo.badge}">${escapeHtml(outcomeLabel)}</span>
                        </div>
                        <div class="ew-my-app-head">
                            <span class="ew-app-monogram">${escapeHtml(getMonogram(a.studioName || a.title))}</span>
                            <div class="ew-aud-title-block">
                                <h3>${escapeHtml(a.title)}</h3>
                                <div class="ew-aud-role">Role: <strong>${escapeHtml(a.roleName || 'Role')}</strong></div>
                            </div>
                        </div>
                        ${renderAppPipeline(item.stageInfo.stage, item.stageInfo.cancelled, ['Invited', 'Scheduled', 'Confirmed', 'Evaluated'])}
                        <div class="ew-aud-meta-grid">
                            <div class="ew-aud-meta-item"><span>Studio</span><strong>${escapeHtml(a.studioName || 'Casting Studio')}</strong></div>
                            <div class="ew-aud-meta-item"><span>Date &amp; Time</span><strong>${escapeHtml(a.auditionDate || 'Scheduled')}${a.auditionTime ? ' • ' + escapeHtml(a.auditionTime) : ''}</strong></div>
                            ${(a.createdAt || a.invitedAt || a.updatedAt) ? `<div class="ew-aud-meta-item ew-aud-meta-item--full"><span>Invite Received</span><strong>${escapeHtml(formatEventTimestamp(a.createdAt || a.invitedAt || a.updatedAt))}</strong></div>` : ''}
                            ${a.locationOrLink ? `<div class="ew-aud-meta-item ew-aud-meta-item--full"><span>Venue / Link</span><strong>${escapeHtml(a.locationOrLink)}</strong></div>` : ''}
                            ${a.projectStage ? `<div class="ew-aud-meta-item ew-aud-meta-item--full"><span>Production Stage</span><strong>${escapeHtml(a.projectStage)}</strong></div>` : ''}
                        </div>
                        ${a.message ? `<p class="ew-app-note ew-aud-note">${escapeHtml(a.message)}</p>` : ''}
                        <div class="ew-aud-actions">
                            <button type="button" class="ew-btn ew-btn-outline ew-btn-sm view-aud-detail-btn" data-aud-uid="${escapeHtml(item.uid)}">Inspect Details</button>
                            <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-goto-view="audition-invitations">Manage Invites</button>
                        </div>
                    </article>`;
            }).join('') : '<div class="ew-panel ew-aud-empty"><p>No auditions match your search or filter yet.</p></div>';

            const audByUid = new Map(audFiltered.map((x) => [x.uid, x]));
            audBox.querySelectorAll('.view-aud-detail-btn').forEach((btn) => {
                btn.addEventListener('click', () => audByUid.get(btn.dataset.audUid)?.openDetail());
            });
        }

        // Events Attended / Applications Section
        const evBox = $('#events-attended-history-list');
        const evCount = $('#events-history-count');
        const evFilter = state.filters.evHistFilter || 'All';
        const evFiltered = sortUnifiedItems(eventItems.filter((item) => {
            const ev = item.raw;
            if (evFilter === 'Attended' && !ev._isCompletedAttended) return false;
            if (evFilter === 'Confirmed' && (ev._isCompletedAttended || (ev._source !== 'BOOKING' && !ev._isConfirmed))) return false;
            if (evFilter === 'Pending' && !(ev._source === 'APPLICATION' && !ev._isCompletedAttended && !ev._isConfirmed)) return false;
            return matchesUnifiedCommonFilters(item);
        }));

        if (evCount) evCount.textContent = `${evFiltered.length}${evFiltered.length !== eventItems.length ? ` of ${eventItems.length}` : ''} Event${evFiltered.length === 1 ? '' : 's'}`;
        if (evBox) {
            evBox.innerHTML = evFiltered.length ? evFiltered.map((item) => {
                const ev = item.raw;
                const photos = Array.isArray(ev.photos) && ev.photos.length ? ev.photos : (ev.imageUrl ? [ev.imageUrl] : []);
                const stUp = String(ev.status || '').toUpperCase();
                const evBadgeCls = ev._isCompletedAttended ? 'accepted' : (['WITHDRAWN', 'REJECTED', 'DECLINED'].includes(stUp) ? 'rejected' : 'shortlisted');
                return `
                <article class="ew-opp-card ew-aud-card ${ev._isCompletedAttended ? 'is-confirmed' : item.stageInfo.stateCls}">
                    ${photos[0] ? `<div class="ew-my-app-photos">${photos.slice(0, 4).map((u) => `<img src="${escapeHtml(u)}" alt="${escapeHtml(ev.eventName)}">`).join('')}</div>` : ''}
                    <div class="ew-aud-card-top">
                        <div class="ew-aud-tags">
                            <span class="module-tag">📅 ${escapeHtml(ev.eventType)}${ev.bookingCode ? ' • ' + escapeHtml(ev.bookingCode) : ''}</span>
                            ${item.countdown ? `<span class="ew-app-countdown ${item.countdown.urgent ? 'is-urgent' : ''}">${escapeHtml(item.countdown.label)}</span>` : ''}
                            ${item.prepNote ? '<span class="ew-app-note-pill">📝 Note</span>' : ''}
                        </div>
                        <span class="ew-badge ${evBadgeCls}">${ev._isCompletedAttended ? 'Attended ✓' : escapeHtml(ev.status)}</span>
                    </div>
                    <div class="ew-my-app-head">
                        ${!photos[0] ? `<span class="ew-app-monogram">${escapeHtml(getMonogram(ev.organizerName || ev.eventName))}</span>` : ''}
                        <div class="ew-aud-title-block">
                            <h3>${escapeHtml(ev.eventName)}</h3>
                            ${ev.roleLabel ? `<div class="ew-aud-role">${escapeHtml(ev.roleLabel)}</div>` : ''}
                        </div>
                    </div>
                    ${renderAppPipeline(item.stageInfo.stage, item.stageInfo.cancelled, ['Applied', 'Shortlisted', 'Booked', 'Attended'])}
                    <div class="ew-aud-meta-grid">
                        <div class="ew-aud-meta-item"><span>Organizer</span><strong>${escapeHtml(ev.organizerName)}</strong></div>
                        <div class="ew-aud-meta-item"><span>Date</span><strong>${escapeHtml(ev.eventDate || 'TBA')}</strong></div>
                        ${ev.location ? `<div class="ew-aud-meta-item"><span>Location</span><strong>${escapeHtml(ev.location)}</strong></div>` : ''}
                        ${ev.fee != null ? `<div class="ew-aud-meta-item"><span>Fee</span><strong>₹${Number(ev.fee || 0).toLocaleString('en-IN')}</strong></div>` : ''}
                    </div>
                    <div class="ew-aud-actions">
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm view-ev-detail-btn" data-ev-uid="${escapeHtml(item.uid)}">Inspect Details</button>
                        ${ev._canWithdraw ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm withdraw-ev-app-btn" data-ev-app-id="${ev.id}">Withdraw Application</button>` : ''}
                    </div>
                    ${ev._source === 'BOOKING' ? renderReviewBadgeOrAction('EVENT', ev.id, Boolean(ev.reviewEligible), ev.eventName, `${ev.organizerName} • ${ev.eventDate}`) : ''}
                </article>`;
            }).join('') : '<div class="ew-panel ew-aud-empty"><p>No attended, confirmed, or pending events match this filter yet.</p></div>';

            const evByUid = new Map(evFiltered.map((x) => [x.uid, x]));
            evBox.querySelectorAll('.view-ev-detail-btn').forEach((btn) => {
                btn.addEventListener('click', () => evByUid.get(btn.dataset.evUid)?.openDetail());
            });
            evBox.querySelectorAll('.withdraw-ev-app-btn').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    if (btn.dataset.confirmArmed !== '1') {
                        btn.dataset.confirmArmed = '1';
                        btn.textContent = 'Confirm Withdraw?';
                        setTimeout(() => {
                            if (btn.isConnected && !btn.disabled) {
                                btn.dataset.confirmArmed = '0';
                                btn.textContent = 'Withdraw Application';
                            }
                        }, 3000);
                        return;
                    }
                    btn.disabled = true;
                    try {
                        await api(`/api/professional/events/applications/${btn.dataset.evAppId}/withdraw`, { method: 'POST' });
                        state.eventApplications = await api('/api/professional/events/applications').catch(() => state.eventApplications);
                        renderAllApplications();
                        await loadOverview().catch(() => {});
                        showToast('Event application withdrawn');
                    } catch (err) {
                        btn.disabled = false;
                        btn.dataset.confirmArmed = '0';
                        btn.textContent = 'Withdraw Application';
                        showToast(err.message || 'Could not withdraw event application');
                    }
                });
            });
            bindReviewButtons(evBox);
        }
    }

    function renderAllApplications() {
        bindSmartApplicationsControls();
        const todayIso = getLocalTodayIso();
        const pipeline = buildUnifiedPipelineData(todayIso);
        state._pipelineData = pipeline;

        const box = $('#all-applications-list');
        const allApps = pipeline.castingItems;
        const searchQ = (state.filters.appsSearch || '').trim().toLowerCase();
        const chipFilter = state.filters.appStatus || 'All';

        const filtered = sortUnifiedItems(allApps.filter((item) => {
            const a = item.raw;
            const st = String(a.status || '').toUpperCase();
            if (chipFilter !== 'All') {
                if (chipFilter === 'Under Review' && !['APPLIED', 'SUBMITTED', 'UNDER_REVIEW', 'SUGGESTED'].includes(st)) return false;
                if (chipFilter === 'Shortlisted' && !['SHORTLISTED', 'AUDITION_INVITED', 'AUDITION_SCHEDULED', 'AUDITION_COMPLETED', 'RESCHEDULE_REQUESTED', 'RESCHEDULED'].includes(st)) return false;
                if (chipFilter === 'Selected' && !['SELECTED', 'OFFER_SENT', 'OFFER_ACCEPTED', 'CONTRACT_SIGNED', 'CONFIRMED', 'ACCEPTED'].includes(st)) return false;
                if (chipFilter === 'Completed' && item.stageInfo.bucket !== 'COMPLETED') return false;
                if (chipFilter === 'Rejected' && item.stageInfo.bucket !== 'DECLINED') return false;
            }
            return matchesUnifiedCommonFilters(item);
        }));

        $('#apps-casting-count') && ($('#apps-casting-count').textContent = `${filtered.length}${filtered.length !== allApps.length ? ` of ${allApps.length}` : ''} Application${filtered.length === 1 ? '' : 's'}`);
        if (box) {
            box.classList.toggle('ew-apps-compact', state.filters.appsView === 'compact');
            box.innerHTML = filtered.length ? filtered.map((item) => {
                const a = item.raw;
                const st = String(a.status || '').toUpperCase();
                const canWithdraw = !['CONFIRMED', 'CONTRACT_SIGNED', 'WITHDRAWN', 'REJECTED', 'OFFER_DECLINED', 'COMPLETED'].includes(st) && !a.completed;
                const badgeCls = typeof invBadgeClass === 'function' ? invBadgeClass(a.status) : 'shortlisted';
                const nextAction = st === 'OFFER_SENT' || st === 'SELECTED'
                    ? { label: 'Check Contracts', view: 'contracts' }
                    : (st === 'AUDITION_INVITED' || st === 'AUDITION_SCHEDULED'
                        ? { label: 'View Audition Invite', view: 'audition-invitations' }
                        : null);

                return `
                <article class="ew-app-card ew-my-app-card ${item.stageInfo.stateCls}" data-app-id="${escapeHtml(a.applicationId)}">
                    <div class="ew-aud-card-top">
                        <div class="ew-aud-tags">
                            <span class="module-tag">${escapeHtml(a.roleName || a.category)}</span>
                            ${a.projectType ? `<span class="ew-aud-type-pill">${escapeHtml(a.projectType)}</span>` : ''}
                            ${item.prepNote ? '<span class="ew-app-note-pill">📝 Note</span>' : ''}
                        </div>
                        <div class="ew-my-app-badges">
                            ${a.completed ? '<span class="ew-badge accepted">Completed</span>' : ''}
                            <span class="ew-badge ${badgeCls}">${escapeHtml(String(a.status || '').replaceAll('_', ' '))}</span>
                        </div>
                    </div>
                    <div class="ew-my-app-head">
                        ${a.projectPosterPath ? `<img class="ew-my-app-poster" src="${escapeHtml(a.projectPosterPath)}" alt="Poster">` : `<span class="ew-app-monogram">${escapeHtml(getMonogram(a.company || a.title))}</span>`}
                        <div class="ew-aud-title-block">
                            <h3>${escapeHtml(a.title)}</h3>
                            <div class="ew-aud-role">${escapeHtml(a.company)} • ${escapeHtml(a.location || 'India')}</div>
                        </div>
                    </div>
                    ${renderAppPipeline(item.stageInfo.stage, item.stageInfo.cancelled)}
                    <div class="ew-aud-meta-grid">
                        <div class="ew-aud-meta-item"><span>Applied On</span><strong>${escapeHtml(formatEventTimestamp(a.appliedAtDateTime || a.appliedAt) || 'Recently')}</strong></div>
                        <div class="ew-aud-meta-item"><span>Last Updated</span><strong>${escapeHtml(formatEventTimestamp(a.updatedAtDateTime || a.updatedAt || a.appliedAtDateTime || a.appliedAt) || '—')}</strong></div>
                    </div>
                    ${a.coverMessage ? `<p class="ew-app-note ew-aud-note">"${escapeHtml(a.coverMessage)}"</p>` : ''}
                    ${typeof renderReviewBadgeOrAction === 'function' ? renderReviewBadgeOrAction('MOVIE', a.applicationId, Boolean(a.reviewEligible), a.title, `${a.company} • ${a.roleName || a.category}`) : ''}
                    <div class="ew-aud-actions">
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm view-app-detail-btn" data-app-uid="${escapeHtml(item.uid)}">Inspect Details</button>
                        ${a.companyId ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm view-company-btn" data-company-id="${escapeHtml(a.companyId)}">Company Profile</button>` : ''}
                        ${nextAction ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-goto-view="${nextAction.view}">${escapeHtml(nextAction.label)}</button>` : ''}
                        ${canWithdraw ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm withdraw-app-btn" data-app-id="${a.applicationId}">Withdraw</button>` : ''}
                    </div>
                </article>`;
            }).join('') : `
                <div class="ew-panel ew-aud-empty">
                    <p>No casting applications match your current search or filter.</p>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-xs reset-apps-filters-btn" style="margin-top:8px;">Reset All Filters</button>
                </div>`;

            box.querySelectorAll('.reset-apps-filters-btn').forEach((btn) => {
                btn.onclick = () => {
                    state.filters.appStatus = 'All';
                    state.filters.appsStatus = 'ALL';
                    state.filters.appsPreset = 'ALL';
                    state.filters.appsSearch = '';
                    if ($('#apps-unified-search')) $('#apps-unified-search').value = '';
                    if ($('#apps-status-filter')) $('#apps-status-filter').value = 'ALL';
                    document.querySelectorAll('[data-app-filter]').forEach((c) => c.classList.toggle('active', c.dataset.appFilter === 'All'));
                    document.querySelectorAll('[data-apps-preset]').forEach((c) => c.classList.toggle('active', c.dataset.appsPreset === 'ALL'));
                    renderAllApplications();
                };
            });
            const byUid = new Map(filtered.map((x) => [x.uid, x]));
            box.querySelectorAll('.view-app-detail-btn').forEach((btn) => {
                btn.addEventListener('click', (e) => {
                    e.stopPropagation();
                    byUid.get(btn.dataset.appUid)?.openDetail();
                });
            });
            box.querySelectorAll('.view-company-btn').forEach((btn) => {
                btn.addEventListener('click', (e) => {
                    e.stopPropagation();
                    openCompanyProfileForApplication(btn.dataset.companyId);
                });
            });
            box.querySelectorAll('.withdraw-app-btn').forEach((btn) => {
                btn.addEventListener('click', async (e) => {
                    e.stopPropagation();
                    if (btn.dataset.confirmArmed !== '1') {
                        btn.dataset.confirmArmed = '1';
                        btn.textContent = 'Confirm Withdraw?';
                        setTimeout(() => {
                            if (btn.isConnected && !btn.disabled) {
                                btn.dataset.confirmArmed = '0';
                                btn.textContent = 'Withdraw';
                            }
                        }, 3000);
                        return;
                    }
                    btn.disabled = true;
                    try {
                        await api(`/api/workflow/professional/applications/${btn.dataset.appId}/withdraw`, { method: 'POST' });
                        showToast('Application withdrawn');
                        await Promise.all([loadApplications(), loadOverview()]);
                    } catch (err) {
                        btn.disabled = false;
                        btn.dataset.confirmArmed = '0';
                        btn.textContent = 'Withdraw';
                        showToast(err.message || 'Could not withdraw application');
                    }
                });
            });
            if (typeof bindReviewButtons === 'function') bindReviewButtons(box);
        }

        renderApplicationsHistory();

        const rawCasting = Array.isArray(state.applications) ? state.applications : [];
        const compBox = $('#completed-movies-review-list');
        const compCount = $('#completed-movies-count');
        const completedMovies = rawCasting.filter((a) => (a.reviewEligible || (typeof findMyReview === 'function' && findMyReview('MOVIE', a.applicationId)))
            && (!searchQ || [a.title, a.company, a.roleName, a.category].join(' ').toLowerCase().includes(searchQ)));
        if (compCount) compCount.textContent = `${completedMovies.length} Completed`;
        if (compBox) {
            compBox.classList.toggle('ew-apps-compact', state.filters.appsView === 'compact');
            compBox.innerHTML = completedMovies.length ? completedMovies.map((a) => `
                <article class="ew-opp-card">
                    <div style="display:flex;justify-content:space-between;align-items:center;">
                        <span class="module-tag">${escapeHtml(a.projectType || 'Movie')}</span>
                        <span class="ew-badge accepted">Completed</span>
                    </div>
                    <h3>${escapeHtml(a.title)}</h3>
                    <div class="ew-app-meta">${escapeHtml(a.company)} • Role: ${escapeHtml(a.roleName || a.category)}</div>
                    ${typeof renderReviewBadgeOrAction === 'function' ? renderReviewBadgeOrAction('MOVIE', a.applicationId, Boolean(a.reviewEligible), a.title, `${a.company} • ${a.roleName || a.category}`) : ''}
                </article>
            `).join('') : '<div class="ew-panel"><p>Once a movie or casting project you were selected for is marked Completed, you can rate and submit feedback here.</p></div>';
            if (typeof bindReviewButtons === 'function') bindReviewButtons(compBox);
        }

        state._pipelineData = null;
    }

    // ==================== INVITATIONS (AUDITION, EVENT & BRAND) ====================
    function buildNormalizedBrandInvites(campInvs, promoReqs, hireInvs) {
        const out = [];
        (Array.isArray(hireInvs) ? hireInvs : []).forEach((h) => {
            out.push({
                ...h,
                _source: 'HIRE_INVITE',
                _uid: `HI-${h.id}`,
                title: h.campaignTitle || 'Brand Collaboration Invitation',
                brandName: h.brandName || (h.company && h.company.brandName) || 'Brand Partner',
                code: h.code || `BR-${h.id}`,
                amount: Number(h.negotiatedPrice || h.budgetPerTalent || h.budget || 0),
                deliverables: h.deliverables || '',
                note: h.message || '',
                category: h.collaborationCategory || h.shootType || '',
                status: String(h.status || 'PENDING_RESPONSE').toUpperCase(),
                createdAt: h.sentAt || h.createdAt || ''
            });
        });
        (Array.isArray(campInvs) ? campInvs : []).forEach((c) => {
            out.push({
                ...c,
                _source: 'CAMPAIGN_INVITE',
                _uid: `CI-${c.id}`,
                title: c.campaignTitle || 'Brand Campaign Invitation',
                brandName: c.brandName || 'Brand Partner',
                code: c.invitationCode || c.campaignCode || '',
                amount: Number(c.proposedCompensation || 0),
                deliverables: c.deliverables || '',
                note: c.brief || '',
                category: c.collaborationCategory || c.category || '',
                status: String(c.status || 'PENDING').toUpperCase(),
                createdAt: c.createdAt || c.updatedAt || ''
            });
        });
        (Array.isArray(promoReqs) ? promoReqs : []).forEach((r) => {
            out.push({
                ...r,
                _source: 'PROMO_REQUEST',
                _uid: `PR-${r.id}`,
                title: r.campaignTitle || 'Brand Promotion Request',
                brandName: r.brandName || 'Brand Partner',
                code: r.requestCode || '',
                amount: Number(r.offerAmount || 0),
                deliverables: r.deliverables || '',
                note: r.customBrief || '',
                category: r.collaborationCategory || r.offerType || '',
                status: String(r.status || 'REQUEST_SENT').toUpperCase(),
                createdAt: r.createdAt || r.updatedAt || ''
            });
        });
        return out;
    }

    function updateInvitationBadges() {
        const pendingAud = state.auditionInvitations.filter((i) => ['SCHEDULED', 'INVITED', 'RESCHEDULED'].includes(String(i.status || '').toUpperCase())).length;
        const pendingEv = state.eventInvitations.filter((i) => String(i.status || '').toUpperCase() === 'PENDING').length;

        $('#audition-inv-nav-badge') && ($('#audition-inv-nav-badge').textContent = String(pendingAud));
        $('#audition-inv-header-meta') && ($('#audition-inv-header-meta').textContent = `${pendingAud} Actionable Audition${pendingAud === 1 ? '' : 's'}`);
        $('#event-inv-nav-badge') && ($('#event-inv-nav-badge').textContent = String(pendingEv));
        $('#event-inv-header-meta') && ($('#event-inv-header-meta').textContent = `${pendingEv} Pending`);
    }

    state.filters = state.filters || {};
    state.filters.mergedInvStatus = state.filters.mergedInvStatus || 'All';

    $('#merged-inv-search')?.addEventListener('input', () => renderMergedInvitations());
    document.querySelectorAll('[data-merged-inv-filter]').forEach((chip) => {
        chip.addEventListener('click', () => {
            state.filters.mergedInvStatus = chip.dataset.mergedInvFilter;
            document.querySelectorAll('[data-merged-inv-filter]').forEach((c) => c.classList.toggle('active', c === chip));
            renderMergedInvitations();
        });
    });

    function isHistoryAuditionItem(item) {
        const st = String(item?.status || '').toUpperCase();
        const appSt = String(item?.applicationStatus || '').toUpperCase();
        if (['SELECTED', 'REJECTED', 'AUDITION_COMPLETED', 'CONTRACT_SIGNED', 'COMPLETED', 'HIRED', 'BOOKED'].includes(appSt)) {
            return true;
        }
        return !['SCHEDULED', 'INVITED', 'RESCHEDULED', 'RESCHEDULE_REQUESTED'].includes(st);
    }

    function updateAuditionBucketCountUi() {
        const reg = window.__ewAuditionBucketCounts?.regular || { newCount: 0, historyCount: 0 };
        const face = window.__ewAuditionBucketCounts?.face || { newCount: 0, historyCount: 0 };
        const nEl = $('#aud-bucket-new-count');
        const hEl = $('#aud-bucket-history-count');
        if (nEl) nEl.textContent = String(reg.newCount + face.newCount);
        if (hEl) hEl.textContent = String(reg.historyCount + face.historyCount);
    }

    function renderAuditionInvitations() {
        const box = $('#audition-invitations-list');
        if (!box) return;
        const allAud = state.auditionInvitations || [];
        const bucket = state.filters.auditionBucket === 'history' ? 'history' : 'new';
        let regNewCount = 0;
        let regHistoryCount = 0;
        allAud.forEach((i) => {
            if (isHistoryAuditionItem(i)) regHistoryCount++;
            else regNewCount++;
        });
        window.__ewAuditionBucketCounts = window.__ewAuditionBucketCounts || {};
        window.__ewAuditionBucketCounts.regular = { newCount: regNewCount, historyCount: regHistoryCount };
        updateAuditionBucketCountUi();

        const audSummaryEl = $('#audition-inv-summary');
        if (audSummaryEl) {
            const pend = allAud.filter((i) => ['SCHEDULED', 'INVITED'].includes(String(i.status || '').toUpperCase())).length;
            const conf = allAud.filter((i) => ['CONFIRMED', 'ACCEPTED', 'ATTENDED', 'COMPLETED'].includes(String(i.status || '').toUpperCase())).length;
            const resch = allAud.filter((i) => ['RESCHEDULED', 'RESCHEDULE_REQUESTED'].includes(String(i.status || '').toUpperCase())).length;
            const decl = allAud.filter((i) => ['CANCELLED', 'DECLINED', 'REJECTED'].includes(String(i.status || '').toUpperCase())).length;
            audSummaryEl.innerHTML = `
                <span class="module-tag ew-aud-stat-pill ew-aud-stat-pill--total"><strong>${allAud.length}</strong> Total</span>
                <span class="module-tag ew-aud-stat-pill ew-aud-stat-pill--pending"><strong>${pend}</strong> Pending</span>
                <span class="module-tag ew-aud-stat-pill ew-aud-stat-pill--confirmed"><strong>${conf}</strong> Confirmed</span>
                <span class="module-tag ew-aud-stat-pill ew-aud-stat-pill--resched"><strong>${resch}</strong> Reschedule</span>
                <span class="module-tag ew-aud-stat-pill ew-aud-stat-pill--declined"><strong>${decl}</strong> Declined</span>
            `;
        }
        const q = ($('#audition-inv-search')?.value || '').trim().toLowerCase();
        const mode = $('#audition-inv-mode')?.value || 'All';
        const statusFilter = state.filters.auditionStatus || 'All';

        const filtered = allAud.filter((i) => {
            const isHist = isHistoryAuditionItem(i);
            if (bucket === 'new' && isHist) return false;
            if (bucket === 'history' && !isHist) return false;
            const st = String(i.status || '').toUpperCase();
            const mQ = !q || [i.title, i.studioName, i.roleName, i.assignedRole, i.projectType, i.locationOrLink].join(' ').toLowerCase().includes(q);
            const mM = mode === 'All' || String(i.auditionMode || '').toLowerCase().includes(mode.toLowerCase());
            const mS = statusFilter === 'All'
                || (statusFilter === 'Pending' && ['SCHEDULED', 'INVITED'].includes(st))
                || (statusFilter === 'Accepted' && ['CONFIRMED', 'ACCEPTED', 'ATTENDED', 'COMPLETED'].includes(st))
                || (statusFilter === 'Negotiating' && ['RESCHEDULED', 'RESCHEDULE_REQUESTED'].includes(st))
                || (statusFilter === 'Declined' && ['CANCELLED', 'DECLINED', 'REJECTED'].includes(st));
            return mQ && mM && mS;
        }).sort((a, b) => {
            const diff = tsMillis(b.createdAt || b.invitedAt || b.updatedAt) - tsMillis(a.createdAt || a.invitedAt || a.updatedAt);
            return diff || (Number(b.id || 0) - Number(a.id || 0));
        });

        const faceBox = document.getElementById('actor-face-audition-invites-box');
        const hasVisibleFaceCards = Boolean(faceBox && !faceBox.hidden && faceBox.children.length > 0);
        if (!filtered.length) {
            box.innerHTML = hasVisibleFaceCards
                ? ''
                : `<div class="ew-panel ew-aud-empty"><p>${bucket === 'new' ? 'No newly invited auditions match your current filters. Switch to Previous History to view past invites.' : 'No previous audition history matches your current filters.'}</p></div>`;
        } else {
            box.innerHTML = '';
        }
        filtered.forEach((item) => {
            const stUpper = String(item.status || '').toUpperCase();
            const appSt = String(item.applicationStatus || '').toUpperCase();
            const loc = String(item.locationOrLink || '');
            const isOnlineLink = /^https?:\/\//i.test(loc);
            let cardStateClass = 'is-pending';
            if (appSt === 'SELECTED' || appSt === 'CONFIRMED') cardStateClass = 'is-selected';
            else if (['CANCELLED', 'DECLINED', 'REJECTED'].includes(stUpper) || appSt === 'REJECTED') cardStateClass = 'is-cancelled';
            else if (['CONFIRMED', 'ACCEPTED', 'COMPLETED', 'ATTENDED'].includes(stUpper)) cardStateClass = 'is-confirmed';
            else if (['RESCHEDULED', 'RESCHEDULE_REQUESTED'].includes(stUpper)) cardStateClass = 'is-rescheduled';

            const decisionLabel = item.backupCandidate
                ? '🛟 Marked as Backup Candidate'
                : appSt === 'SELECTED' ? '🎉 Selected for Role'
                : appSt === 'SHORTLISTED' ? '★ Shortlisted by Casting Panel'
                : appSt === 'REJECTED' ? 'Not Selected for Role'
                : appSt === 'AUDITION_COMPLETED' ? '✓ Audition Evaluated'
                : '';

            const isRoleSelected = ['SELECTED', 'CONFIRMED', 'CONTRACT_SIGNED', 'COMPLETED', 'HIRED', 'BOOKED'].includes(appSt);
            const showSlotActions = !isRoleSelected && ['SCHEDULED', 'INVITED', 'RESCHEDULED', 'RESCHEDULE_REQUESTED'].includes(stUpper);
            const showSelfTapeBtn = !isRoleSelected && !['CANCELLED', 'DECLINED'].includes(stUpper);
            const card = document.createElement('article');
            card.className = `ew-opp-card ew-aud-card ${cardStateClass}`;
            card.innerHTML = `
                <div class="ew-aud-card-top">
                    <div class="ew-aud-tags">
                        <span class="module-tag">🎬 ${escapeHtml(item.auditionMode || 'Audition')}</span>
                        ${item.projectType ? `<span class="ew-aud-type-pill">${escapeHtml(item.projectType)}</span>` : ''}
                    </div>
                    <span class="ew-badge ${typeof invBadgeClass === 'function' ? invBadgeClass(item.status) : 'audition'}">${escapeHtml(String(item.status || '').replaceAll('_', ' '))}</span>
                </div>
                <div class="ew-aud-title-block">
                    <h3>${escapeHtml(item.title)}</h3>
                    <div class="ew-aud-role">Role: <strong>${escapeHtml(item.assignedRole || item.roleName || 'Cast')}</strong></div>
                </div>
                <div class="ew-aud-meta-grid">
                    <div class="ew-aud-meta-item"><span>Studio</span><strong>${escapeHtml(item.studioName)}</strong></div>
                    ${item.actorPaymentBudgetLabel ? `<div class="ew-aud-meta-item"><span>Actor Payment Budget</span><strong style="color:#065f46;">💰 ${escapeHtml(item.actorPaymentBudgetLabel)}${item.paymentBasis ? ` (${escapeHtml(item.paymentBasis)})` : ''}${item.actorPaymentBudgetNote ? ` · ${escapeHtml(item.actorPaymentBudgetNote)}` : ''}</strong></div>` : ''}
                    <div class="ew-aud-meta-item"><span>Schedule</span><strong>${escapeHtml(item.auditionDate || 'TBA')} • ${escapeHtml(item.auditionTime || 'TBA')}</strong></div>
                    ${(item.createdAt || item.invitedAt || item.updatedAt) ? `<div class="ew-aud-meta-item"><span>Invite Received</span><strong>${escapeHtml(formatEventTimestamp(item.createdAt || item.invitedAt || item.updatedAt))}</strong></div>` : ''}
                    ${item.updatedAt && item.updatedAt !== (item.createdAt || item.invitedAt) ? `<div class="ew-aud-meta-item"><span>Last Updated</span><strong>${escapeHtml(formatEventTimestamp(item.updatedAt))}</strong></div>` : ''}
                    ${loc ? `<div class="ew-aud-meta-item ew-aud-meta-item--full"><span>${isOnlineLink ? 'Meeting Link' : 'Venue'}</span>${isOnlineLink ? `<a class="ew-aud-link" href="${escapeHtml(loc)}" target="_blank" rel="noopener">Join Online Audition ↗</a>` : `<strong>${escapeHtml(loc)}</strong>`}</div>` : ''}
                </div>
                ${decisionLabel ? `<div class="ew-aud-decision-banner ew-aud-decision-banner--${appSt === 'REJECTED' ? 'rejected' : (appSt === 'SELECTED' ? 'selected' : 'shortlisted')}">${decisionLabel}</div>` : ''}
                ${item.message ? `<p class="ew-app-note ew-aud-note">${escapeHtml(item.message)}</p>` : ''}
                ${item.auditionVideoUrl ? `<div class="ew-aud-banner ew-aud-banner--tape">✓ Self-Tape Uploaded: <a href="${escapeHtml(item.auditionVideoUrl)}" target="_blank" rel="noopener">Watch Self-Tape ↗</a></div>` : ''}
                ${(item.rescheduleRequestedDate || item.rescheduleReason) ? `<div class="ew-aud-banner ew-aud-banner--resched">🔄 Reschedule Requested: <strong>${escapeHtml(item.rescheduleRequestedDate || '')} ${escapeHtml(item.rescheduleRequestedTime || '')}</strong>${item.rescheduleReason ? ` — ${escapeHtml(item.rescheduleReason)}` : ''}</div>` : ''}
                ${(item.rating || item.feedback) ? `<div class="ew-aud-eval">${item.rating ? `<strong>Panel Rating: <span class="ew-aud-stars">${'★'.repeat(item.rating)}${'☆'.repeat(5 - item.rating)}</span> (${item.rating}/5)</strong>` : ''}${item.feedback ? `<div class="ew-aud-feedback">"${escapeHtml(item.feedback)}"</div>` : ''}</div>` : ''}
                ${(showSlotActions || showSelfTapeBtn) ? `
                <div class="ew-aud-actions">
                    ${showSlotActions ? `
                        <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-aud-act="CONFIRMED">Confirm Slot</button>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-aud-resched="${item.id}">Request Reschedule</button>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-aud-act="CANCELLED">Decline</button>` : ''}
                    ${showSelfTapeBtn ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-aud-selftape="${item.id}">Upload Self-Tape</button>` : ''}
                </div>` : ''}
            `;
            card.querySelectorAll('[data-aud-act]').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    const allBtns = card.querySelectorAll('[data-aud-act]');
                    allBtns.forEach((b) => { b.disabled = true; });
                    try {
                        await api(`/api/professional/audition-invitations/${item.id}/respond`, {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ status: btn.dataset.audAct })
                        });
                        state.auditionInvitations = await api('/api/professional/audition-invitations');
                        updateInvitationBadges();
                        renderAuditionInvitations();
                        renderApplicationsHistory();
                        window.dispatchEvent(new CustomEvent('ew:audition-updated', { detail: { source: 'dashboard' } }));
                        showToast('Audition response sent to casting studio');
                    } catch (err) {
                        allBtns.forEach((b) => { b.disabled = false; });
                        showToast(err.message || 'Could not update audition invitation');
                    }
                });
            });
            card.querySelector('[data-aud-resched]')?.addEventListener('click', () => openAuditionRescheduleModal(item));
            card.querySelector('[data-aud-selftape]')?.addEventListener('click', () => openAuditionSelfTapeModal(item));
            box.appendChild(card);
        });
    }

    function openAuditionRescheduleModal(item) {
        state.activeInvRef = null;
        const now = new Date();
        const todayStr = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
        const initDate = (item.auditionDate && item.auditionDate >= todayStr) ? item.auditionDate : todayStr;

        const slots = [];
        for (let h = 0; h < 24; h++) {
            for (const m of [0, 30]) {
                const val = `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}`;
                const ampm = h >= 12 ? 'PM' : 'AM';
                const h12 = h % 12 === 0 ? 12 : h % 12;
                slots.push({ val, label: `${h12}:${String(m).padStart(2, '0')} ${ampm}` });
            }
        }

        $('#ew-inv-modal-badge').textContent = 'Request Audition Reschedule';
        $('#ew-inv-modal-title').textContent = `${item.title} — ${item.roleName}`;
        $('#ew-inv-modal-subtitle').textContent = `Current slot: ${item.auditionDate} at ${item.auditionTime}`;
        $('#ew-inv-negotiate-form').hidden = true;
        $('#ew-inv-modal-body').innerHTML = `
            <div style="display:flex;flex-direction:column;gap:10px;">
                <div><label style="font-weight:700;font-size:0.84rem;">Preferred Date *</label><input type="date" id="aud-resched-date" class="ew-input" min="${todayStr}" value="${escapeHtml(initDate)}"></div>
                <div>
                    <label style="font-weight:700;font-size:0.84rem;">Preferred Time (12-Hr Clock) *</label>
                    <select id="aud-resched-time" class="ew-select">
                        ${slots.map(s => `<option value="${s.val}" data-label="${s.label}">${s.label}</option>`).join('')}
                        <option value="__CUSTOM__">Custom (Enter manually)...</option>
                    </select>
                    <input type="time" id="aud-resched-time-custom" class="ew-input" hidden style="margin-top:6px;">
                </div>
                <div><label style="font-weight:700;font-size:0.84rem;">Reason</label><textarea id="aud-resched-reason" class="ew-input" rows="2" placeholder="Conflict with shoot / travel..."></textarea></div>
            </div>`;

        const dateEl = document.getElementById('aud-resched-date');
        const timeSel = document.getElementById('aud-resched-time');
        const timeCustom = document.getElementById('aud-resched-time-custom');
        const syncReschedTime = () => {
            const cur = new Date();
            const curDate = `${cur.getFullYear()}-${String(cur.getMonth() + 1).padStart(2, '0')}-${String(cur.getDate()).padStart(2, '0')}`;
            const curTime = `${String(cur.getHours()).padStart(2, '0')}:${String(cur.getMinutes()).padStart(2, '0')}`;
            const isToday = dateEl?.value === curDate;
            const isCustom = timeSel?.value === '__CUSTOM__';
            if (timeCustom) {
                timeCustom.hidden = !isCustom;
                if (isCustom) {
                    if (isToday) {
                        timeCustom.min = curTime;
                        if (!timeCustom.value || timeCustom.value < curTime) timeCustom.value = curTime;
                    } else {
                        timeCustom.removeAttribute('min');
                        if (!timeCustom.value) timeCustom.value = '15:30';
                    }
                }
            }
            if (timeSel) {
                [...timeSel.options].forEach((opt) => {
                    if (opt.value === '__CUSTOM__') { opt.disabled = false; return; }
                    opt.disabled = isToday && opt.value <= curTime;
                });
                if (!isCustom && timeSel.selectedOptions[0]?.disabled) {
                    const firstValid = [...timeSel.options].find((o) => !o.disabled && o.value !== '__CUSTOM__');
                    if (firstValid) timeSel.value = firstValid.value;
                }
            }
        };
        dateEl?.addEventListener('change', syncReschedTime);
        timeSel?.addEventListener('change', syncReschedTime);
        syncReschedTime();

        const actions = $('#ew-inv-modal-actions');
        actions.innerHTML = '';
        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'ew-btn ew-btn-primary ew-btn-sm';
        btn.textContent = 'Send Reschedule Request';
        btn.addEventListener('click', async () => {
            const reqDate = dateEl?.value || '';
            const rawTime = timeSel?.value === '__CUSTOM__' ? (timeCustom?.value || '') : (timeSel?.value || '');
            const cur = new Date();
            const curDate = `${cur.getFullYear()}-${String(cur.getMonth() + 1).padStart(2, '0')}-${String(cur.getDate()).padStart(2, '0')}`;
            const curTime = `${String(cur.getHours()).padStart(2, '0')}:${String(cur.getMinutes()).padStart(2, '0')}`;
            if (!reqDate || reqDate < curDate) {
                showToast('Past dates are locked. Choose today or a future date.');
                return;
            }
            if (reqDate === curDate && rawTime && rawTime <= curTime) {
                showToast('Past time on today\'s date is locked. Choose a future time.');
                return;
            }
            const format12 = (hhmm) => {
                const [hh, mm] = String(hhmm || '').split(':').map(Number);
                if (Number.isNaN(hh) || Number.isNaN(mm)) return hhmm;
                const ap = hh >= 12 ? 'PM' : 'AM';
                const h12 = hh % 12 === 0 ? 12 : hh % 12;
                return `${h12}:${String(mm).padStart(2, '0')} ${ap}`;
            };
            btn.disabled = true;
            try {
                await api(`/api/professional/audition-invitations/${item.id}/respond`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        status: 'RESCHEDULE_REQUESTED',
                        requestedDate: reqDate,
                        requestedTime: format12(rawTime),
                        reason: document.getElementById('aud-resched-reason')?.value || ''
                    })
                });
                state.auditionInvitations = await api('/api/professional/audition-invitations');
                updateInvitationBadges();
                renderAuditionInvitations();
                window.dispatchEvent(new CustomEvent('ew:audition-updated', { detail: { source: 'dashboard' } }));
                $('#ew-inv-modal').hidden = true;
                showToast('Reschedule request sent to casting studio');
            } catch (err) {
                btn.disabled = false;
                showToast(err.message || 'Could not request reschedule');
            }
        });
        actions.appendChild(btn);
        $('#ew-inv-modal').hidden = false;
    }

    function openAuditionSelfTapeModal(item) {
        state.activeInvRef = null;
        $('#ew-inv-modal-badge').textContent = 'Upload Audition Self-Tape';
        $('#ew-inv-modal-title').textContent = `${item.title} — ${item.roleName}`;
        $('#ew-inv-modal-subtitle').textContent = `${item.studioName} • ${item.auditionMode || 'Online'}`;
        $('#ew-inv-negotiate-form').hidden = true;
        $('#ew-inv-modal-body').innerHTML = `
            <div style="display:flex;flex-direction:column;gap:10px;">
                <div><label style="font-weight:700;font-size:0.84rem;">Upload Self-Tape Video (MP4 / WebM / MOV)</label><input type="file" id="aud-selftape-file" class="ew-input" accept="video/*"></div>
                <div><label style="font-weight:700;font-size:0.84rem;">Or Self-Tape Video URL</label><input type="url" id="aud-selftape-url" class="ew-input" placeholder="https://..." value="${escapeHtml(item.auditionVideoUrl || '')}"></div>
                <div><label style="font-weight:700;font-size:0.84rem;">Actor Notes for Casting Panel</label><textarea id="aud-selftape-notes" class="ew-input" rows="2" placeholder="Optional take notes or slate details..."></textarea></div>
            </div>`;
        const actions = $('#ew-inv-modal-actions');
        actions.innerHTML = '';
        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'ew-btn ew-btn-primary ew-btn-sm';
        btn.textContent = 'Submit Self-Tape →';
        btn.addEventListener('click', async () => {
            btn.disabled = true;
            try {
                const fd = new FormData();
                const fileInput = document.getElementById('aud-selftape-file');
                if (fileInput && fileInput.files && fileInput.files[0]) {
                    fd.append('file', fileInput.files[0]);
                }
                const videoUrl = (document.getElementById('aud-selftape-url')?.value || '').trim();
                const notes = (document.getElementById('aud-selftape-notes')?.value || '').trim();
                if (videoUrl) fd.append('videoUrl', videoUrl);
                if (notes) fd.append('notes', notes);
                const res = await fetch(`/api/professional/audition-invitations/${item.id}/self-tape`, {
                    method: 'POST',
                    credentials: 'include',
                    body: fd
                });
                const data = await res.json().catch(() => ({}));
                if (!res.ok) throw new Error(data.message || data.error || 'Self-tape upload failed');
                state.auditionInvitations = await api('/api/professional/audition-invitations');
                await loadApplications();
                updateInvitationBadges();
                renderAuditionInvitations();
                window.dispatchEvent(new CustomEvent('ew:audition-updated', { detail: { source: 'dashboard' } }));
                $('#ew-inv-modal').hidden = true;
                showToast('Self-tape submitted & casting studio notified');
            } catch (err) {
                btn.disabled = false;
                showToast(err.message || 'Self-tape submission failed');
            }
        });
        actions.appendChild(btn);
        $('#ew-inv-modal').hidden = false;
    }

    function renderEventInvitations() {
        renderMergedInvitations();
    }

    function invBadgeClass(st) {
        const s = String(st || '').toUpperCase();
        if (['ACCEPTED', 'CONFIRMED', 'COMPLETED', 'ATTENDED', 'HIRED_IN_ESCROW', 'SELECTED', 'CONTRACT_SIGNED', 'OFFER_ACCEPTED'].includes(s)) return 'accepted';
        if (['REJECTED', 'DECLINED', 'CANCELLED', 'WITHDRAWN', 'OFFER_DECLINED', 'NOT_SELECTED'].includes(s)) return 'rejected';
        if (['NEGOTIATING', 'COUNTEROFFER', 'RESCHEDULED', 'RESCHEDULE_REQUESTED', 'SHORTLISTED', 'BACKUP', 'OFFER_SENT', 'AUDITION_INVITED', 'AUDITION_SCHEDULED'].includes(s)) return 'shortlisted';
        return 'review';
    }

    function buildEventInvitationCard(item) {
        const card = document.createElement('article');
        card.className = 'ew-opp-card';
        const fee = item.counterOfferFee != null ? item.counterOfferFee : item.offeredFee;
        card.innerHTML = `
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                <span class="module-tag">📅 Event • ${escapeHtml(item.eventType || 'Event')} • ${escapeHtml(item.bookingCode || '')}</span>
                <span class="ew-badge ${invBadgeClass(item.status)}">${escapeHtml(item.status)}</span>
            </div>
            <h3>${escapeHtml(item.eventName)}</h3>
            <div class="ew-app-meta">${escapeHtml(item.organizerName)} • ${escapeHtml(item.eventDate || 'TBA')} • ${escapeHtml(item.location || '')}</div>
            ${(item.createdAt || item.invitedAt) ? `<div class="ew-app-meta">Invited: <strong>${escapeHtml(formatEventTimestamp(item.createdAt || item.invitedAt))}</strong>${item.updatedAt && item.updatedAt !== (item.createdAt || item.invitedAt) ? ` • Updated: ${escapeHtml(formatEventTimestamp(item.updatedAt))}` : ''}</div>` : ''}
            <div class="ew-app-meta">Offered Fee: <strong>₹${Number(fee || 0).toLocaleString('en-IN')}</strong></div>
            ${item.requirements ? `<p class="ew-app-note">${escapeHtml(item.requirements)}</p>` : ''}
            ${item.message ? `<p class="ew-app-note">${escapeHtml(item.message)}</p>` : ''}
            ${item.status === 'PENDING' ? `
                <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:auto;">
                    <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-ev-act="ACCEPTED">Accept</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-ev-neg>Counteroffer</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-ev-act="REJECTED">Decline</button>
                </div>
            ` : ''}
            ${renderReviewBadgeOrAction('EVENT', item.id, Boolean(item.reviewEligible), item.eventName, `${item.organizerName} • ${item.eventDate}`)}
        `;
        card.querySelectorAll('[data-ev-act]').forEach((btn) => {
            btn.addEventListener('click', async () => {
                await api(`/api/professional/event-invitations/${item.id}/respond`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ status: btn.dataset.evAct })
                });
                state.eventInvitations = await api('/api/professional/event-invitations');
                updateInvitationBadges();
                renderMergedInvitations();
                renderApplicationsHistory();
                await loadOverview();
                showToast('Event booking response updated');
            });
        });
        card.querySelector('[data-ev-neg]')?.addEventListener('click', () => openNegotiateModal(item));
        bindReviewButtons(card);
        return card;
    }

    function parseBrandJsonSafe(raw) {
        if (!raw) return {};
        if (typeof raw === 'object') return raw;
        try { return JSON.parse(String(raw)) || {}; } catch (_) { return {}; }
    }

    function matchesInvCategory(entry, catFilter) {
        if (!catFilter || catFilter === 'ALL') return true;
        const cf = String(catFilter).toUpperCase();
        if (entry.kind === 'EVENT') {
            if (cf === 'EVENT_APPEARANCE') return true;
            const evBlob = [entry.item.eventType, entry.item.eventName, entry.item.requirements].join(' ').toLowerCase();
            if (cf === 'PRODUCT_LAUNCH') return /launch|unveil/.test(evBlob);
            if (cf === 'BRAND_COMMERCIAL') return /commercial|ad shoot|promo/.test(evBlob);
            if (cf === 'GIVEAWAY_FESTIVE') return /festive|giveaway|festival/.test(evBlob);
            return false;
        }
        const item = entry.item || {};
        const explicitCat = String(item.collaborationCategory || item.category || '').toUpperCase();
        if (explicitCat && explicitCat === cf) return true;
        const blob = [item.title, item.campaignTitle, item.deliverables, item.note, item.customBrief, item.brief, item.offerType, item.category].join(' ').toLowerCase();
        if (cf === 'PRODUCT_LAUNCH') return /launch|unveil|new product/.test(blob);
        if (cf === 'PRODUCT_REVIEW') return /review|unbox|demo|testimonial/.test(blob);
        if (cf === 'EVENT_APPEARANCE') return /event|appearance|live|premiere|show/.test(blob);
        if (cf === 'BRAND_COMMERCIAL') return /commercial|\bad\b|ad shoot|tvc|promo film|video shoot/.test(blob);
        if (cf === 'GIVEAWAY_FESTIVE') return /giveaway|festive|diwali|holiday|coupon|contest/.test(blob);
        if (cf === 'BRAND_AMBASSADORSHIP') return /ambassador|retainer|monthly|long[- ]term|endorsement/.test(blob);
        return false;
    }

    function buildMergedBrandInviteCard(item) {
        const card = document.createElement('article');
        card.className = 'ew-opp-card';
        const isPromo = item._source === 'PROMO_REQUEST';
        const isHire = item._source === 'HIRE_INVITE';
        const st = String(item.status || (isPromo ? 'REQUEST_SENT' : 'PENDING')).toUpperCase();
        const isPending = st === 'PENDING' || st === 'REQUEST_SENT' || st === 'PENDING_RESPONSE';
        const tagLabel = isPromo
            ? `🏷 Brand Promotion${item.code ? ' • ' + item.code : ''}`
            : `🏷 Brand Campaign${item.code ? ' • ' + item.code : ''}`;
        const amountHtml = Number(item.amount || 0) > 0
            ? `₹${Number(item.amount).toLocaleString('en-IN')}${item.offerType ? ' (' + escapeHtml(item.offerType) + ')' : ''}`
            : (item.offerType ? escapeHtml(item.offerType) : 'As per brief');
        card.innerHTML = `
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                    <span class="module-tag">${escapeHtml(tagLabel)}</span>
                    ${item.isBoosted ? '<span class="module-tag" style="background:#fef3c7;color:#92400e;">★ Featured</span>' : ''}
                </div>
                <span class="ew-badge ${invBadgeClass(st)}">${escapeHtml(st.replace(/_/g, ' '))}</span>
            </div>
            <h3>${escapeHtml(item.title || 'Brand Collaboration')}</h3>
            <div class="ew-app-meta">${escapeHtml(item.brandName || 'Brand Partner')}${item.targetRegion ? ' • ' + escapeHtml(item.targetRegion) : ''}${item.targetLanguage ? ' • ' + escapeHtml(item.targetLanguage) : ''}</div>
            ${item.createdAt ? `<div class="ew-app-meta">Invited: <strong>${escapeHtml(formatEventTimestamp(item.createdAt))}</strong></div>` : ''}
            <div class="ew-app-meta">Offer: <strong>${amountHtml}</strong></div>
            ${item.deliverables ? `<p class="ew-app-note"><strong>Deliverables:</strong> ${escapeHtml(item.deliverables)}</p>` : ''}
            ${item.note ? `<p class="ew-app-note">${escapeHtml(item.note)}</p>` : ''}
            <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:auto;">
                ${isPending ? `
                    <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-mbr-act="ACCEPT">Accept</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-mbr-act="DECLINE">Decline</button>
                ` : ''}
                ${isPromo ? '<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-mbr-open-promo>Open in Brand Promotions →</button>' : ''}
            </div>
        `;
        card.querySelectorAll('[data-mbr-act]').forEach((btn) => {
            btn.addEventListener('click', async () => {
                btn.disabled = true;
                try {
                    const action = btn.dataset.mbrAct;
                    if (isPromo) {
                        await api(`/api/professional/brand-promotions/${item.id}/respond`, {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ action })
                        });
                    } else if (isHire) {
                        const mappedStatus = action === 'ACCEPT' ? 'ACCEPTED' : (action === 'DECLINE' ? 'DECLINED' : action);
                        await api(`/api/professional/brand-invitations/${item.id}/respond`, {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ status: mappedStatus })
                        });
                    } else {
                        await api(`/api/professional/campaigns/invitations/${item.id}/respond`, {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ action })
                        });
                    }
                    const [campInvs, promoReqs, hireInvs] = await Promise.all([
                        api('/api/professional/campaigns/invitations').catch(() => []),
                        api('/api/professional/brand-promotions').catch(() => []),
                        api('/api/professional/brand-invitations').catch(() => [])
                    ]);
                    state.brandInvitations = buildNormalizedBrandInvites(campInvs, promoReqs, hireInvs);
                    updateInvitationBadges();
                    renderMergedInvitations();
                    window.EWInfluencerPromotions?.load?.();
                    showToast(`Brand invitation ${action.toLowerCase()}ed`);
                } catch (err) {
                    btn.disabled = false;
                    showToast(err.message || 'Could not update brand invitation', true);
                }
            });
        });
        card.querySelector('[data-mbr-open-promo]')?.addEventListener('click', () => {
            switchView('brand-promotions');
            window.EWInfluencerPromotions?.openRequestsTab?.();
        });
        return card;
    }

    function renderMergedInvitations() {
        const box = $('#merged-invitations-list');
        if (!box) return;
        const q = ($('#merged-inv-search')?.value || '').trim().toLowerCase();
        const statusFilter = state.filters.mergedInvStatus || 'All';
        const catFilter = ($('#merged-inv-category-filter')?.value || 'ALL').toUpperCase();

        const evAll = Array.isArray(state.eventInvitations) ? state.eventInvitations : [];

        const summaryEl = $('#merged-inv-summary');
        if (summaryEl) {
            const evPending = evAll.filter((i) => String(i.status || '').toUpperCase() === 'PENDING').length;
            const evNeg = evAll.filter((i) => String(i.status || '').toUpperCase() === 'COUNTEROFFER').length;
            const evAcc = evAll.filter((i) => ['ACCEPTED', 'CONFIRMED'].includes(String(i.status || '').toUpperCase())).length;
            summaryEl.innerHTML = `
                <span class="module-tag">${evAll.length} Event Invites</span>
                <span class="module-tag">${evPending} Pending</span>
                <span class="module-tag">${evNeg} Negotiating</span>
                <span class="module-tag">${evAcc} Accepted</span>
            `;
        }

        const matchedEvents = evAll.filter((i) => {
            const st = String(i.status || '').toUpperCase();
            const mQ = !q || [i.eventName, i.organizerName, i.location, i.eventType, i.requirements, i.bookingCode, i.message].join(' ').toLowerCase().includes(q);
            const mS = statusFilter === 'All'
                || (statusFilter === 'Pending' && st === 'PENDING')
                || (statusFilter === 'Accepted' && (st === 'ACCEPTED' || st === 'CONFIRMED'))
                || (statusFilter === 'Completed' && (Boolean(i.completed) || st === 'COMPLETED'))
                || (statusFilter === 'Negotiating' && st === 'COUNTEROFFER')
                || (statusFilter === 'Declined' && (st === 'REJECTED' || st === 'DECLINED'));
            return mQ && mS && matchesInvCategory({ kind: 'EVENT', item: i }, catFilter);
        });

        const combined = matchedEvents
            .map((item) => ({ kind: 'EVENT', item, ts: tsMillis(item.createdAt || item.invitedAt || item.updatedAt) }))
            .sort((a, b) => (b.ts - a.ts) || (Number(b.item.id || 0) - Number(a.item.id || 0)));

        box.innerHTML = '';
        if (!combined.length) {
            box.innerHTML = '<div class="ew-panel"><p>No event invitations match your current filters.</p></div>';
        } else {
            combined.forEach((entry) => {
                box.appendChild(buildEventInvitationCard(entry.item));
            });
        }

        const liveEventsPanel = $('#pro-live-events-panel');
        if (liveEventsPanel) liveEventsPanel.hidden = false;

        const compBlock = $('#merged-completed-events-block');
        if (compBlock) compBlock.hidden = false;
        const compEvBox = $('#completed-events-review-list');
        const compEvCount = $('#completed-events-count');
        const completedEvents = evAll.filter((e) => e.reviewEligible || findMyReview('EVENT', e.id));
        if (compEvCount) compEvCount.textContent = `${completedEvents.length} Completed`;
        if (compEvBox) {
            compEvBox.innerHTML = completedEvents.length ? completedEvents.map((ev) => `
                <article class="ew-opp-card">
                    <div style="display:flex;justify-content:space-between;align-items:center;">
                        <span class="module-tag">${escapeHtml(ev.eventType)}</span>
                        <span class="ew-badge accepted">Completed</span>
                    </div>
                    <h3>${escapeHtml(ev.eventName)}</h3>
                    <div class="ew-app-meta">${escapeHtml(ev.organizerName)} • ${escapeHtml(ev.eventDate)} • ${escapeHtml(ev.location)}</div>
                    ${renderReviewBadgeOrAction('EVENT', ev.id, Boolean(ev.reviewEligible), ev.eventName, `${ev.organizerName} • ${ev.eventDate}`)}
                </article>
            `).join('') : '<div class="ew-panel"><p>Once an event you were booked for is marked Completed, you can rate and submit feedback here.</p></div>';
            bindReviewButtons(compEvBox);
        }
    }

    function openNegotiateModal(eventItem) {
        state.activeInvType = 'EVENT';
        state.activeInvRef = eventItem;
        $('#ew-inv-modal-badge').textContent = eventItem.status;
        $('#ew-inv-modal-title').textContent = eventItem.eventName;
        $('#ew-inv-modal-subtitle').textContent = `${eventItem.organizerName} • ${eventItem.eventDate}`;
        $('#ew-inv-modal-body').innerHTML = `<p>Offered Fee: ₹${Number(eventItem.offeredFee || 0).toLocaleString('en-IN')}</p>`;
        $('#ew-inv-counter-fee').value = String(eventItem.offeredFee || '');
        $('#ew-inv-counter-note').value = '';
        $('#ew-inv-negotiate-form').hidden = false;
        $('#ew-inv-modal-actions').innerHTML = '';
        $('#ew-inv-modal').hidden = false;
    }

    $('#ew-inv-modal-close')?.addEventListener('click', () => { $('#ew-inv-modal').hidden = true; });
    $('#ew-inv-cancel-negotiate')?.addEventListener('click', () => { $('#ew-inv-modal').hidden = true; });
    $('#ew-inv-modal')?.addEventListener('click', (e) => {
        if (e.target === $('#ew-inv-modal')) $('#ew-inv-modal').hidden = true;
    });
    $('#ew-inv-negotiate-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!state.activeInvRef) return;
        const feeVal = Number(String($('#ew-inv-counter-fee').value).replace(/[^0-9.]/g, '')) || 0;
        const note = $('#ew-inv-counter-note').value.trim();
        if (feeVal <= 0) {
            showToast('Please enter a valid revised price');
            return;
        }
        const submitBtn = e.currentTarget.querySelector('button[type="submit"]');
        if (submitBtn) submitBtn.disabled = true;
        try {
            await api(`/api/professional/event-invitations/${state.activeInvRef.id}/respond`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ status: 'COUNTEROFFER', counterOfferFee: feeVal, note })
            });
            $('#ew-inv-modal').hidden = true;
            state.eventInvitations = await api('/api/professional/event-invitations');
            updateInvitationBadges();
            renderEventInvitations();
            showToast('Counteroffer sent to organizer');
        } catch (err) {
            showToast(err.message || 'Could not send counteroffer');
        } finally {
            if (submitBtn) submitBtn.disabled = false;
        }
    });

    ['audition-inv-search', 'audition-inv-mode'].forEach((id) => {
        const el = document.getElementById(id);
        el?.addEventListener(el.tagName === 'SELECT' ? 'change' : 'input', renderAuditionInvitations);
    });
    ['event-inv-search', 'event-inv-type'].forEach((id) => {
        const el = document.getElementById(id);
        el?.addEventListener(el.tagName === 'SELECT' ? 'change' : 'input', renderEventInvitations);
    });

    // ==================== WISHLIST, DIRECTORY, NETWORK & CHAT ====================
    function renderWishlist() {
        const box = $('#wishlist-list');
        const badge = $('#wishlist-nav-badge');
        const items = Array.isArray(state.wishlist) ? state.wishlist : [];
        if (badge) {
            badge.textContent = String(items.length);
            badge.hidden = items.length === 0;
        }
        if (!box) return;
        if (!items.length) {
            box.innerHTML = '<div class="ew-panel" style="grid-column:1/-1;"><p>Your wishlist is empty. Save casting calls from Opportunities.</p></div>';
            return;
        }
        box.innerHTML = '';
        items.forEach((item) => {
            const removeFromWishlist = async (btn) => {
                if (btn) btn.disabled = true;
                try {
                    await api(`/api/platform/wishlist/${item.id}`, { method: 'DELETE' });
                    state.wishlist = await api('/api/platform/wishlist');
                    renderWishlist();
                    renderKpisAndUsage();
                    showToast('Removed from wishlist');
                } catch (err) {
                    if (btn) btn.disabled = false;
                    showToast(err.message);
                }
            };

            const faceHtml = window.ACTOR_FACE_PAYMENTS?.renderWishlistFaceCallHtml?.(item.itemType, item.targetId);
            if (faceHtml) {
                const tpl = document.createElement('template');
                tpl.innerHTML = faceHtml.trim();
                const faceCard = tpl.content.firstElementChild;
                if (faceCard) {
                    const actionsRow = faceCard.querySelector('.ew-face-card-actions');
                    if (actionsRow) {
                        const removeBtn = document.createElement('button');
                        removeBtn.type = 'button';
                        removeBtn.className = 'ew-btn ew-btn-outline ew-btn-sm remove-wish-btn';
                        removeBtn.textContent = 'Remove';
                        removeBtn.addEventListener('click', () => removeFromWishlist(removeBtn));
                        actionsRow.appendChild(removeBtn);
                    }
                    box.appendChild(faceCard);
                    return;
                }
            }

            const isBrand = item.itemType === 'BRAND_CAMPAIGN';
            const card = document.createElement('article');
            card.className = 'ew-opp-card';
            card.innerHTML = `
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                    <span class="module-tag">${escapeHtml(isBrand ? 'Brand Campaign' : 'Casting Call')}</span>
                </div>
                <h3>${escapeHtml(item.title || 'Saved Opportunity')}</h3>
                <div class="ew-app-meta">${escapeHtml(item.subtitle || '')}</div>
                <p class="ew-app-note">Full opportunity details are currently unavailable or this opportunity has closed.</p>
                <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:auto;">
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm remove-wish-btn">Remove</button>
                </div>
            `;
            const removeBtn = card.querySelector('.remove-wish-btn');
            removeBtn?.addEventListener('click', () => removeFromWishlist(removeBtn));
            box.appendChild(card);
        });
    }

    window.addEventListener('ew:face-calls-updated', () => {
        renderWishlist();
    });

    async function reloadNetworkAndDirectory() {
        const [dir, net] = await Promise.all([
            api('/api/platform/directory').catch(() => state.directory),
            api('/api/platform/network').catch(() => state.network)
        ]);
        state.directory = dir;
        state.network = net;
        renderDirectoryAndNetwork();
        const sharedActorId = new URLSearchParams(window.location.search).get('actorId');
        if (sharedActorId && !state._openedSharedActor) {
            const target = (state.directory || []).find((d) => String(d.id) === String(sharedActorId));
            if (target) {
                state._openedSharedActor = true;
                openPersonModal(target);
            }
        }
    }

    async function sendConnectionRequest(person) {
        try {
            const res = await api(`/api/platform/network/connect/${person.id}`, { method: 'POST' });
            await reloadNetworkAndDirectory();
            showToast(res.mutual ? `You and ${person.fullName} are now mutually connected! Chat unlocked.` : `Connection request sent to ${person.fullName}.`);
            if (window.EWWorkflowChat) {
                if (res.mutual) await window.EWWorkflowChat.openWith(person.id);
                else await window.EWWorkflowChat.openConnect();
            }
        } catch (err) {
            showToast(err.message || 'Could not send connection request');
        }
    }

    async function respondConnectionRequest(requestId, action, fullName) {
        try {
            await api(`/api/platform/network/requests/${requestId}/${action}`, { method: 'POST' });
            await reloadNetworkAndDirectory();
            loadProfileFollows().catch(() => {});
            showToast(action === 'accept' ? `Connection with ${fullName} accepted! Chat is now unlocked.` : `Request from ${fullName} declined.`);
        } catch (err) {
            showToast(err.message || 'Could not update connection request');
        }
    }

    async function removeNetworkConnection(person) {
        try {
            await api(`/api/platform/network/connections/${person.id}`, { method: 'DELETE' });
            await reloadNetworkAndDirectory();
            loadProfileFollows().catch(() => {});
            showToast(`Removed ${person.fullName} from connections.`);
        } catch (err) {
            showToast(err.message || 'Could not remove connection');
        }
    }

    state.netTab = state.netTab || 'all';
    document.querySelectorAll('[data-net-tab]').forEach((chip) => {
        chip.addEventListener('click', () => {
            state.netTab = chip.dataset.netTab || 'all';
            document.querySelectorAll('[data-net-tab]').forEach((c) => c.classList.toggle('active', c === chip));
            const rSec = $('#net-sec-requests');
            const cSec = $('#net-sec-connections');
            const dSec = $('#net-sec-discover');
            if (rSec) rSec.hidden = state.netTab !== 'all' && state.netTab !== 'requests';
            if (cSec) cSec.hidden = state.netTab !== 'all' && state.netTab !== 'connections';
            if (dSec) dSec.hidden = state.netTab !== 'all' && state.netTab !== 'discover';
        });
    });
    $('#network-search')?.addEventListener('input', () => renderDirectoryAndNetwork());
    $('#network-role-filter')?.addEventListener('change', () => renderDirectoryAndNetwork());
    $('#network-sort')?.addEventListener('change', () => renderDirectoryAndNetwork());

    function netAvatarHtml(p) {
        const name = p.fullName || 'Member';
        const roleSub = [p.roleDisplayName || p.role, p.city].filter(Boolean).join(' • ') || 'Network Member';
        const initials = escapeHtml(name.slice(0, 2).toUpperCase());
        return p.profilePhotoUrl
            ? `<img src="${escapeHtml(p.profilePhotoUrl)}" alt="${escapeHtml(name)}" class="ew-net-avatar" data-logo-title="${escapeHtml(name)}" data-logo-sub="${escapeHtml(roleSub)}" title="Click to preview photo">`
            : `<span class="ew-net-avatar ew-net-avatar-fallback" data-logo-title="${escapeHtml(name)}" data-logo-sub="${escapeHtml(roleSub)}" title="Click to preview photo">${initials}</span>`;
    }

    function sortPeople(list, sortKey) {
        const arr = [...(list || [])];
        if (sortKey === 'followers_asc') {
            return arr.sort((a, b) => (a.followersCount || 0) - (b.followersCount || 0));
        }
        if (sortKey === 'likes_desc') {
            return arr.sort((a, b) => (b.likesCount || 0) - (a.likesCount || 0));
        }
        if (sortKey === 'name_asc') {
            return arr.sort((a, b) => String(a.fullName || '').localeCompare(String(b.fullName || '')));
        }
        return arr.sort((a, b) => (b.followersCount || 0) - (a.followersCount || 0));
    }

    function renderDirectoryAndNetwork() {
        const followingPeople = state.directory.filter((d) => d.following);
        const talentDirectory = state.directory.filter((d) => d.role === 'ACTOR' || d.role === 'INFLUENCER');
        const net = state.network || { connections: [], incomingRequests: [], outgoingRequests: [], discover: [] };
        const nq = ($('#network-search')?.value || '').trim().toLowerCase();
        const nRole = $('#network-role-filter')?.value || 'all';
        const nSort = $('#network-sort')?.value || 'followers_desc';
        const matchNet = (p) => {
            const mQ = !nq || [p.fullName, p.roleDisplayName, p.role, p.organizationName, p.professionalCategory, p.city].join(' ').toLowerCase().includes(nq);
            const mR = nRole === 'all' || String(p.role || '').toUpperCase() === nRole;
            return mQ && mR;
        };
        const connections = sortPeople((net.connections || []).filter(matchNet), nSort);
        const rawIncoming = (net.incomingRequests && net.incomingRequests.length)
            ? net.incomingRequests
            : state.directory.filter((d) => d.connectionStatus === 'INCOMING_PENDING');
        const incoming = sortPeople(rawIncoming.filter(matchNet), nSort);
        const outgoing = sortPeople((net.outgoingRequests || []).filter(matchNet), nSort);
        const discover = sortPeople(((net.discover && net.discover.length) ? net.discover : state.directory.filter((d) => d.connectionStatus === 'NONE')).filter(matchNet), nSort);

        $('#network-nav-badge') && ($('#network-nav-badge').textContent = String((net.connections || []).length + rawIncoming.length));
        $('#network-connections-summary') && ($('#network-connections-summary').textContent = `${connections.length} Mutual Connection${connections.length === 1 ? '' : 's'}`);
        $('#network-pending-summary') && ($('#network-pending-summary').textContent = `${incoming.length} Incoming • ${outgoing.length} Sent`);
        $('#network-requests-summary') && ($('#network-requests-summary').textContent = `${incoming.length + outgoing.length} Pending`);
        $('#network-discover-summary') && ($('#network-discover-summary').textContent = `${discover.length} Members`);
        $('#net-tab-req-count') && ($('#net-tab-req-count').textContent = String(incoming.length + outgoing.length));
        $('#net-tab-conn-count') && ($('#net-tab-conn-count').textContent = String(connections.length));
        $('#net-tab-disc-count') && ($('#net-tab-disc-count').textContent = String(discover.length));

        const strip = $('#network-summary-strip');
        if (strip) {
            strip.innerHTML = `
                <span class="module-tag">🤝 ${connections.length} Connected (Chat Unlocked)</span>
                <span class="module-tag">📥 ${incoming.length} Incoming Requests</span>
                <span class="module-tag">📤 ${outgoing.length} Sent Pending</span>
                <span class="module-tag">🌐 ${discover.length} Discoverable Members</span>
            `;
        }

        const reqSec = $('#net-sec-requests');
        const activeNetTab = document.querySelector('[data-net-tab].active')?.dataset?.netTab || 'all';
        if (reqSec && activeNetTab === 'all') {
            reqSec.hidden = (incoming.length + outgoing.length) === 0;
        }

        const reqBox = $('#network-requests-list');
        if (reqBox) {
            reqBox.innerHTML = '';
            if (!incoming.length && !outgoing.length) {
                reqBox.innerHTML = '<div class="ew-simple-app-empty">No pending connection requests.</div>';
            } else {
                incoming.forEach((p) => {
                    const card = document.createElement('article');
                    card.className = 'ew-net-card ew-net-simple-row';
                    card.innerHTML = `
                        <div class="ew-net-card-head">
                            ${netAvatarHtml(p)}
                            <div class="ew-net-card-info">
                                <div class="ew-net-card-top">
                                    <h3>${escapeHtml(p.fullName)}</h3>
                                    <span class="ew-badge review">Incoming</span>
                                </div>
                                <div class="ew-net-simple-meta">${escapeHtml(p.roleDisplayName || p.role)}${p.city ? ' • ' + escapeHtml(p.city) : ''}</div>
                            </div>
                        </div>
                        <div class="ew-net-card-actions">
                            <button type="button" class="ew-btn ew-btn-primary ew-btn-sm accept-conn-btn">Accept</button>
                            <button type="button" class="ew-btn ew-btn-outline ew-btn-sm decline-conn-btn">Decline</button>
                        </div>
                    `;
                    card.querySelector('.accept-conn-btn').addEventListener('click', async (e) => {
                        e.currentTarget.disabled = true;
                        if (p.requestId) {
                            await respondConnectionRequest(p.requestId, 'accept', p.fullName);
                        } else {
                            await sendConnectionRequest(p);
                        }
                    });
                    card.querySelector('.decline-conn-btn').addEventListener('click', async (e) => {
                        e.currentTarget.disabled = true;
                        if (p.requestId) {
                            await respondConnectionRequest(p.requestId, 'decline', p.fullName);
                        }
                    });
                    reqBox.appendChild(card);
                });
                outgoing.forEach((p) => {
                    const card = document.createElement('article');
                    card.className = 'ew-net-card ew-net-simple-row';
                    card.innerHTML = `
                        <div class="ew-net-card-head">
                            ${netAvatarHtml(p)}
                            <div class="ew-net-card-info">
                                <div class="ew-net-card-top">
                                    <h3>${escapeHtml(p.fullName)}</h3>
                                    <span class="ew-badge shortlisted">Sent</span>
                                </div>
                                <div class="ew-net-simple-meta">${escapeHtml(p.roleDisplayName || p.role)}${p.city ? ' • ' + escapeHtml(p.city) : ''} • Pending acceptance</div>
                            </div>
                        </div>
                        <div class="ew-net-card-actions">
                            <button type="button" class="ew-btn ew-btn-outline ew-btn-sm cancel-conn-btn">Withdraw</button>
                        </div>
                    `;
                    card.querySelector('.cancel-conn-btn').addEventListener('click', () => respondConnectionRequest(p.requestId, 'decline', p.fullName));
                    reqBox.appendChild(card);
                });
            }
        }

        const enrichPerson = (p) => {
            const match = (state.directory || []).find((d) => Number(d.id) === Number(p.id));
            return match ? { ...match, ...p, videos: p.videos || match.videos } : p;
        };

        const netBox = $('#network-list');
        if (netBox) {
            netBox.innerHTML = connections.length ? '' : '<div class="ew-simple-app-empty">No connections yet. Connect with members below to start chatting.</div>';
            connections.forEach((p) => {
                const card = document.createElement('article');
                card.className = 'ew-net-card ew-net-simple-row';
                card.innerHTML = `
                    <div class="ew-net-card-head net-profile-trigger" style="cursor:pointer;" title="Click to view profile">
                        ${netAvatarHtml(p)}
                        <div class="ew-net-card-info">
                            <div class="ew-net-card-top">
                                <h3>${escapeHtml(p.fullName)}</h3>
                                <span class="ew-badge accepted">Connected</span>
                            </div>
                            <div class="ew-net-simple-meta">${escapeHtml(p.roleDisplayName || p.role)}${p.city ? ' • ' + escapeHtml(p.city) : ''} • ${p.followersCount || 0} followers</div>
                        </div>
                    </div>
                    <div class="ew-net-card-actions">
                        <button type="button" class="ew-btn ew-btn-primary ew-btn-sm chat-btn">Message</button>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm view-profile-btn">Profile</button>
                        <button type="button" class="ew-btn ${p.liked ? 'ew-btn-primary' : 'ew-btn-outline'} ew-btn-sm like-btn" title="Like">${p.liked ? '♥' : '♡'} ${p.likesCount || 0}</button>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm follow-btn">${p.following ? 'Following' : 'Follow'}</button>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm remove-conn-btn">Remove</button>
                    </div>
                `;
                card.querySelector('.net-profile-trigger')?.addEventListener('click', () => openPersonModal(enrichPerson(p)));
                card.querySelector('.view-profile-btn')?.addEventListener('click', () => openPersonModal(enrichPerson(p)));
                card.querySelector('.like-btn').addEventListener('click', () => toggleLike(p));
                card.querySelector('.follow-btn').addEventListener('click', () => toggleFollow(p));
                card.querySelector('.chat-btn').addEventListener('click', () => {
                    if (window.EWWorkflowChat?.openWith) {
                        window.EWWorkflowChat.openWith(Number(p.id));
                    } else {
                        openChatModal(p);
                    }
                });
                card.querySelector('.remove-conn-btn').addEventListener('click', () => removeNetworkConnection(p));
                netBox.appendChild(card);
            });
        }

        const discBox = $('#network-discover-list');
        if (discBox) {
            discBox.innerHTML = discover.length ? '' : '<div class="ew-simple-app-empty">No other members to discover right now.</div>';
            discover.forEach((p) => {
                const card = document.createElement('article');
                card.className = 'ew-net-card ew-net-simple-row';
                card.innerHTML = `
                    <div class="ew-net-card-head net-profile-trigger" style="cursor:pointer;" title="Click to view profile">
                        ${netAvatarHtml(p)}
                        <div class="ew-net-card-info">
                            <div class="ew-net-card-top">
                                <h3>${escapeHtml(p.fullName)}</h3>
                                <span class="module-tag">${escapeHtml(p.roleDisplayName || p.role)}</span>
                            </div>
                            <div class="ew-net-simple-meta">${escapeHtml(p.organizationName || p.professionalCategory || '')}${p.city ? ' • ' + escapeHtml(p.city) : ''} • ${p.followersCount || 0} followers</div>
                        </div>
                    </div>
                    <div class="ew-net-card-actions">
                        <button type="button" class="ew-btn ew-btn-primary ew-btn-sm connect-btn">Connect</button>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm view-profile-btn">Profile</button>
                        <button type="button" class="ew-btn ${p.following ? 'ew-btn-primary' : 'ew-btn-outline'} ew-btn-sm follow-btn">${p.following ? 'Following' : 'Follow'}</button>
                    </div>
                `;
                card.querySelector('.net-profile-trigger')?.addEventListener('click', () => openPersonModal(enrichPerson(p)));
                card.querySelector('.view-profile-btn')?.addEventListener('click', () => openPersonModal(enrichPerson(p)));
                card.querySelector('.follow-btn').addEventListener('click', () => toggleFollow(p));
                card.querySelector('.connect-btn').addEventListener('click', () => sendConnectionRequest(p));
                discBox.appendChild(card);
            });
        }

        if (state.activePersonModalId) {
            const refreshedPerson = state.directory.find((d) => d.id === state.activePersonModalId);
            if (refreshedPerson && !$('#ew-person-modal')?.hidden) {
                renderPersonModalBody(refreshedPerson);
            }
        }
    }

    async function toggleFollow(person) {
        const method = person.following ? 'DELETE' : 'POST';
        await api(`/api/platform/follow/${person.id}`, { method });
        await reloadNetworkAndDirectory();
        loadProfileFollows().catch(() => {});
    }

    const pfState = {
        tab: 'followers',
        q: '',
        followersCount: 0,
        followingCount: 0,
        likesCount: 0,
        connectionsCount: 0,
        followers: [],
        following: [],
        likes: [],
        connections: [],
        loaded: false
    };

    async function loadProfileFollows() {
        try {
            const data = await api('/api/platform/me/follows', { cache: 'no-store' });
            pfState.followers = Array.isArray(data?.followers) ? data.followers : [];
            pfState.following = Array.isArray(data?.following) ? data.following : [];
            pfState.likes = Array.isArray(data?.likes) ? data.likes : [];
            pfState.connections = Array.isArray(data?.connections) ? data.connections : [];
            pfState.followersCount = Number(data?.followersCount ?? pfState.followers.length);
            pfState.followingCount = Number(data?.followingCount ?? pfState.following.length);
            pfState.likesCount = Number(data?.likesCount ?? pfState.likes.length);
            pfState.connectionsCount = Number(data?.connectionsCount ?? pfState.connections.length);
            pfState.loaded = true;
            renderProfileFollows();
        } catch (err) {
            const listEl = $('#pf-list');
            if (listEl && !pfState.loaded) {
                listEl.innerHTML = `<div class="ew-pf-empty">Restart the server on port 8008 to load followers, following, likes &amp; connections.</div>`;
            }
        }
    }

    function ensureProfileFollowsModal() {
        let modal = document.getElementById('profile-follows-modal');
        if (modal) return modal;
        modal = document.createElement('div');
        modal.id = 'profile-follows-modal';
        modal.className = 'ew-sched-modal-backdrop';
        modal.setAttribute('role', 'dialog');
        modal.setAttribute('aria-modal', 'true');
        modal.hidden = true;
        modal.innerHTML = `
            <div class="ew-sched-modal-card ew-pf-modal-card" role="document">
                <div class="ew-sched-modal-head">
                    <div>
                        <span class="ew-sched-modal-eyebrow">My Profile</span>
                        <h2 id="pf-modal-title">Followers</h2>
                    </div>
                    <button type="button" class="ew-sched-modal-close" id="pf-modal-close" aria-label="Close">&times;</button>
                </div>
                <div class="ew-pf-panel-head" style="margin-bottom:8px;">
                    <div class="ew-subtabs" role="tablist" aria-label="Profile followers, following, likes, and connections">
                        <button type="button" class="ew-subtab active" id="pf-tab-followers" data-pf-tab="followers">Followers (<span id="pf-tab-followers-cnt">0</span>)</button>
                        <button type="button" class="ew-subtab" id="pf-tab-following" data-pf-tab="following">Following (<span id="pf-tab-following-cnt">0</span>)</button>
                        <button type="button" class="ew-subtab" id="pf-tab-likes" data-pf-tab="likes">Likes (<span id="pf-tab-likes-cnt">0</span>)</button>
                        <button type="button" class="ew-subtab" id="pf-tab-connections" data-pf-tab="connections">Connections (<span id="pf-tab-connections-cnt">0</span>)</button>
                    </div>
                    <div class="ew-pf-controls">
                        <input id="pf-search" class="ew-input" type="search" placeholder="Search name, role, or city...">
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" id="pf-refresh-btn">↻ Refresh</button>
                    </div>
                </div>
                <div id="pf-list" class="ew-pf-list" style="max-height:52vh;">
                    <div class="ew-pf-empty">Loading...</div>
                </div>
                <div class="ew-sched-modal-foot">
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" id="pf-modal-done">Close</button>
                </div>
            </div>`;
        document.body.appendChild(modal);
        const close = () => { modal.hidden = true; };
        modal.addEventListener('click', (e) => { if (e.target === modal) close(); });
        modal.querySelector('#pf-modal-close')?.addEventListener('click', close);
        modal.querySelector('#pf-modal-done')?.addEventListener('click', close);
        modal.querySelectorAll('[data-pf-tab]').forEach((btn) => {
            btn.addEventListener('click', () => {
                const targetTab = btn.dataset.pfTab;
                pfState.tab = ['followers', 'following', 'likes', 'connections'].includes(targetTab) ? targetTab : 'followers';
                renderProfileFollows();
            });
        });
        modal.querySelector('#pf-search')?.addEventListener('input', (e) => {
            pfState.q = e.target.value || '';
            renderProfileFollows();
        });
        modal.querySelector('#pf-refresh-btn')?.addEventListener('click', () => loadProfileFollows());
        if (!window.__ewPfEscBound) {
            window.__ewPfEscBound = true;
            document.addEventListener('keydown', (e) => {
                if (e.key === 'Escape') {
                    const m = document.getElementById('profile-follows-modal');
                    if (m && !m.hidden) m.hidden = true;
                }
            });
        }
        return modal;
    }

    function openProfileFollowsModal(tab) {
        pfState.tab = ['followers', 'following', 'likes', 'connections'].includes(tab) ? tab : 'followers';
        pfState.q = '';
        const modal = ensureProfileFollowsModal();
        const searchInp = modal.querySelector('#pf-search');
        if (searchInp) searchInp.value = '';
        modal.hidden = false;
        renderProfileFollows();
        loadProfileFollows().catch(() => {});
    }

    function renderProfileFollows() {
        const fCnt = $('#profile-followers-count');
        const gCnt = $('#profile-following-count');
        const lCnt = $('#profile-likes-count');
        const cCnt = $('#profile-connections-count');
        if (fCnt) fCnt.textContent = String(pfState.followersCount);
        if (gCnt) gCnt.textContent = String(pfState.followingCount);
        if (lCnt) lCnt.textContent = String(pfState.likesCount);
        if (cCnt) cCnt.textContent = String(pfState.connectionsCount);

        const titleMap = { followers: 'Followers', following: 'Following', likes: 'Likes', connections: 'Connections' };
        const titleEl = $('#pf-modal-title');
        if (titleEl) titleEl.textContent = titleMap[pfState.tab] || 'Followers';

        const tfCnt = $('#pf-tab-followers-cnt');
        const tgCnt = $('#pf-tab-following-cnt');
        const tlCnt = $('#pf-tab-likes-cnt');
        const tcCnt = $('#pf-tab-connections-cnt');
        if (tfCnt) tfCnt.textContent = String(pfState.followersCount);
        if (tgCnt) tgCnt.textContent = String(pfState.followingCount);
        if (tlCnt) tlCnt.textContent = String(pfState.likesCount);
        if (tcCnt) tcCnt.textContent = String(pfState.connectionsCount);

        ['followers', 'following', 'likes', 'connections'].forEach((t) => {
            $(`#pf-tab-${t}`)?.classList.toggle('active', pfState.tab === t);
            $(`#profile-${t}-btn`)?.classList.toggle('is-active', pfState.tab === t && !$('#profile-follows-modal')?.hidden);
        });

        const listEl = $('#pf-list');
        if (!listEl) return;
        const source = pfState.tab === 'following' ? pfState.following
            : (pfState.tab === 'likes' ? pfState.likes
                : (pfState.tab === 'connections' ? pfState.connections : pfState.followers));
        const ql = pfState.q.trim().toLowerCase();
        const rows = ql
            ? source.filter((p) => [p.fullName, p.roleDisplayName, p.category, p.city].join(' ').toLowerCase().includes(ql))
            : source;

        if (!rows.length) {
            const emptyMsg = {
                followers: 'No followers yet.',
                following: 'You are not following anyone yet.',
                likes: 'No likes yet.',
                connections: 'No accepted connections yet.'
            }[pfState.tab] || 'No accounts found.';
            listEl.innerHTML = `<div class="ew-pf-empty">${ql ? 'No matching accounts found.' : emptyMsg}</div>`;
            return;
        }

        listEl.innerHTML = rows.map((p) => {
            const name = p.fullName || 'Member';
            const initials = name.trim().split(/\s+/).filter(Boolean).slice(0, 2).map((w) => w[0].toUpperCase()).join('') || 'M';
            const avatarHtml = p.avatarUrl
                ? `<img class="ew-pf-avatar" src="${escapeHtml(p.avatarUrl)}" alt="${escapeHtml(name)}" onerror="this.style.display='none'">`
                : `<span class="ew-pf-avatar-fb">${escapeHtml(initials)}</span>`;
            const sub = [p.roleDisplayName || p.role, p.category && p.category !== p.roleDisplayName ? p.category : '', p.city].filter(Boolean).join(' • ');
            const isBrand = p.kind === 'BRAND';
            let btnHtml = '';
            if (pfState.tab === 'following') {
                btnHtml = `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm pf-action-btn" data-pf-action="unfollow" data-kind="${escapeHtml(p.kind || 'USER')}" data-id="${escapeHtml(p.id ?? '')}" data-brand-email="${escapeHtml(p.brandEmail || '')}">Unfollow</button>`;
            } else if (pfState.tab === 'connections' && p.id) {
                btnHtml = `<div style="display:flex;gap:6px;flex-shrink:0;">
                    <button type="button" class="ew-btn ew-btn-primary ew-btn-sm pf-action-btn" data-pf-action="chat" data-kind="USER" data-id="${escapeHtml(p.id)}">Chat</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm pf-action-btn" data-pf-action="remove-conn" data-kind="USER" data-id="${escapeHtml(p.id)}">Remove</button>
                </div>`;
            } else if (!isBrand && p.id) {
                btnHtml = p.following
                    ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm pf-action-btn" data-pf-action="unfollow" data-kind="USER" data-id="${escapeHtml(p.id)}">Following ✓</button>`
                    : `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm pf-action-btn" data-pf-action="follow" data-kind="USER" data-id="${escapeHtml(p.id)}">Follow Back</button>`;
            }
            return `<div class="ew-pf-row">
                <div class="ew-pf-person">
                    ${avatarHtml}
                    <div class="ew-pf-meta">
                        <strong title="${escapeHtml(name)}">${escapeHtml(name)}${p.verified ? ' <span style="color:#15803d;">✓</span>' : ''}</strong>
                        <span title="${escapeHtml(sub)}">${escapeHtml(sub || 'Member')}</span>
                    </div>
                </div>
                ${btnHtml}
            </div>`;
        }).join('');

        listEl.querySelectorAll('.pf-action-btn').forEach((btn) => {
            btn.addEventListener('click', async () => {
                const act = btn.dataset.pfAction;
                const kind = btn.dataset.kind;
                if (act === 'chat') {
                    const m = document.getElementById('profile-follows-modal');
                    if (m) m.hidden = true;
                    if (window.EWWorkflowChat?.openWith) {
                        await window.EWWorkflowChat.openWith(Number(btn.dataset.id));
                    } else {
                        showToast('Chat is unavailable right now.');
                    }
                    return;
                }
                btn.disabled = true;
                try {
                    if (act === 'remove-conn') {
                        await api(`/api/platform/network/connections/${btn.dataset.id}`, { method: 'DELETE' });
                    } else if (kind === 'BRAND' && act === 'unfollow') {
                        await api('/api/brand-network/follow?brand_email=' + encodeURIComponent(btn.dataset.brandEmail || ''), { method: 'DELETE' });
                    } else if (act === 'unfollow') {
                        await api(`/api/platform/follow/${btn.dataset.id}`, { method: 'DELETE' });
                    } else {
                        await api(`/api/platform/follow/${btn.dataset.id}`, { method: 'POST' });
                    }
                    await loadProfileFollows();
                    if (typeof reloadNetworkAndDirectory === 'function') reloadNetworkAndDirectory().catch(() => {});
                } catch (err) {
                    showToast(err.message || 'Could not update.');
                    btn.disabled = false;
                }
            });
        });
    }

    function bindProfileFollowsControls() {
        document.querySelectorAll('[data-pf-open]').forEach((btn) => {
            if (btn.dataset.pfBound === '1') return;
            btn.dataset.pfBound = '1';
            btn.addEventListener('click', () => {
                openProfileFollowsModal(btn.dataset.pfOpen);
            });
        });
    }
    bindProfileFollowsControls();

    async function toggleLike(person) {
        const method = person.liked ? 'DELETE' : 'POST';
        await api(`/api/platform/like/${person.id}`, { method });
        await reloadNetworkAndDirectory();
        loadProfileFollows().catch(() => {});
    }

    function openPersonModal(person) {
        state.activePersonModalId = person.id;
        renderPersonModalBody(person);
        $('#ew-person-modal').hidden = false;
    }

    function renderPersonModalBody(person) {
        const avatar = $('#ew-person-modal-avatar');
        if (avatar) {
            if (person.profilePhotoUrl) {
                avatar.src = person.profilePhotoUrl;
                avatar.hidden = false;
            } else {
                avatar.removeAttribute('src');
                avatar.hidden = true;
            }
        }
        $('#ew-person-modal-name') && ($('#ew-person-modal-name').textContent = person.fullName || 'Actor');
        $('#ew-person-modal-role') && ($('#ew-person-modal-role').textContent =
            `${person.professionalCategory || person.roleDisplayName || ''} • ${person.city || 'India'} • ${person.followersCount || 0} followers • ${person.likesCount || 0} likes`);

        const reels = Array.isArray(person.videos) ? person.videos : [];
        const body = $('#ew-person-modal-body');
        if (!body) return;
        const availLabel = person.availabilityLabel || person.availability || '';
        const calDates = Array.isArray(person.availabilityDates) ? person.availabilityDates : [];
        const details = [
            person.planTier ? `Plan: ${person.planTier}` : '',
            person.skills ? `Skills: ${person.skills}` : '',
            person.languages ? `Languages: ${person.languages}` : '',
            person.experience ? `Experience: ${person.experience}` : '',
            availLabel ? `Availability: ${availLabel}` : ''
        ].filter(Boolean);

        const availCalendarHtml = calDates.length ? `
            <div style="padding:10px 12px;border-radius:10px;border:1px solid rgba(255,214,170,0.20);background:rgba(255,255,255,0.05);">
                <strong style="font-size:12px;display:block;margin-bottom:6px;">Availability Calendar (${calDates.length} marked dates)</strong>
                <div style="display:flex;flex-wrap:wrap;gap:6px;">
                    ${calDates.slice(0, 14).map((d) => `<span class="ew-date-pill ${String(d.status || '').toUpperCase() === 'AVAILABLE' ? 'available' : 'blocked'}">${escapeHtml(d.date)} · ${String(d.status || '').toUpperCase() === 'AVAILABLE' ? 'Available' : 'Blocked'}${d.note ? ' (' + escapeHtml(d.note) + ')' : ''}</span>`).join('')}
                </div>
            </div>
        ` : '';

        body.innerHTML = `
            ${person.bio ? `<p style="margin:0;">${escapeHtml(person.bio)}</p>` : ''}
            ${details.length ? `<div style="display:flex;flex-wrap:wrap;gap:6px;">${details.map((d) => `<span class="module-tag">${escapeHtml(d)}</span>`).join('')}</div>` : ''}
            ${availCalendarHtml}
            <div style="display:flex;gap:8px;flex-wrap:wrap;">
                <button type="button" class="ew-btn ${person.liked ? 'ew-btn-primary' : 'ew-btn-outline'} ew-btn-sm modal-like-btn">${person.liked ? '♥ Liked' : '♡ Like'} (${person.likesCount || 0})</button>
                <button type="button" class="ew-btn ${person.following ? 'ew-btn-primary' : 'ew-btn-outline'} ew-btn-sm modal-follow-btn">${person.following ? 'Following ✓' : 'Follow'}</button>
                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm modal-copy-link-btn">Copy Profile Link</button>
            </div>
            <div class="ew-profile-videos-section">
                <div class="ew-profile-videos-header">
                    <strong>Reels, Company &amp; Movie Promotions (${reels.length})</strong>
                </div>
                ${reels.length ? `
                    <div class="ew-profile-videos-grid">
                        ${reels.map((v) => {
                            const url = String(v.videoUrl || '');
                            const isFile = url.startsWith('/api/') || url.startsWith('/uploads/') || /\.(mp4|webm|ogg|mov|m4v)(\?.*)?$/i.test(url);
                            const vType = String(v.videoType || 'PORTFOLIO').toUpperCase();
                            const badge = vType === 'COMPANY_PROMO'
                                ? `<span class="module-tag" style="background:#fef3c7;color:#92400e;">🏢 Company Promo${v.companyName ? ': ' + escapeHtml(v.companyName) : ''}</span>`
                                : (vType === 'MOVIE_PROMO'
                                    ? `<span class="module-tag" style="background:#ffe4e6;color:#be123c;">🎬 Movie Promo${v.movieTitle ? ': ' + escapeHtml(v.movieTitle) : ''}</span>`
                                    : `<span class="module-tag">🎥 Reel</span>`);
                            return `
                            <div class="ew-video-card" style="padding:8px;">
                                ${isFile
                                    ? `<video src="${escapeHtml(url)}" controls preload="metadata" class="ew-video-player" style="width:100%;border-radius:8px;background:#111;"></video>`
                                    : `<a href="${escapeHtml(url)}" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-outline ew-btn-sm" style="width:100%;justify-content:center;margin-bottom:6px;text-decoration:none;">▶ Open Promo Video ↗</a>`}
                                <div style="margin-top:6px;">
                                    <div style="margin-bottom:4px;">${badge}</div>
                                    <div style="font-weight:600;font-size:13px;">${escapeHtml(v.title || 'Showreel')}</div>
                                    <div class="ew-app-meta" style="font-size:11px;">${escapeHtml(v.category || 'Showreel')}${v.durationLabel ? ' • ' + escapeHtml(v.durationLabel) : ''}</div>
                                </div>
                            </div>`;
                        }).join('')}
                    </div>
                ` : '<p class="ew-app-meta" style="margin:0;">This actor has not uploaded any reels or promotional videos yet.</p>'}
            </div>
        `;
        body.querySelector('.modal-like-btn')?.addEventListener('click', () => toggleLike(person));
        body.querySelector('.modal-follow-btn')?.addEventListener('click', () => toggleFollow(person));
        body.querySelector('.modal-copy-link-btn')?.addEventListener('click', async () => {
            const url = `${window.location.origin}/dashboards/unified.html?actorId=${encodeURIComponent(person.id)}`;
            try {
                await navigator.clipboard.writeText(url);
                showToast('Public actor profile link copied!');
            } catch (_) {
                prompt('Copy actor profile link:', url);
            }
        });
    }

    $('#ew-person-modal-close')?.addEventListener('click', () => {
        state.activePersonModalId = null;
        $('#ew-person-modal').hidden = true;
    });
    $('#ew-person-modal')?.addEventListener('click', (e) => {
        if (e.target === $('#ew-person-modal')) {
            state.activePersonModalId = null;
            $('#ew-person-modal').hidden = true;
        }
    });

    async function openChatModal(person) {
        if (!person.canChat && person.connectionStatus !== 'ACCEPTED') {
            showToast('Please mutually accept a connection request in My Network before chatting.');
            return;
        }
        state.activeChatPerson = person;
        $('#ew-chat-name').textContent = person.fullName;
        $('#ew-chat-role').textContent = `${person.roleDisplayName || person.role}${person.city ? ' • ' + person.city : ''}`;
        $('#ew-chat-modal').hidden = false;
        await syncChatBlockButton();
        try {
            await refreshActiveChat();
        } catch (err) {
            showToast(err.message || 'Mutual connection required before chatting.');
        }
    }

    async function syncChatBlockButton() {
        const btn = $('#ew-chat-block-btn');
        const form = $('#ew-chat-form');
        const input = $('#ew-chat-input');
        if (!btn || !state.activeChatPerson) return;
        try {
            const st = await api(`/api/platform/block-status/${state.activeChatPerson.id}`);
            state.activeChatBlockStatus = st;
            if (st.blocked) {
                if (input) { input.disabled = true; input.placeholder = st.blockedByMe ? 'You blocked this account' : 'Blocked by this account'; }
                if (form) form.querySelectorAll('button[type="submit"]').forEach((b) => { b.disabled = true; });
                btn.hidden = !st.blockedByMe;
                btn.textContent = 'Unblock';
            } else {
                if (input) { input.disabled = false; input.placeholder = 'Type a message...'; }
                if (form) form.querySelectorAll('button[type="submit"]').forEach((b) => { b.disabled = false; });
                btn.hidden = false;
                btn.textContent = 'Block';
            }
        } catch (_) {
            btn.hidden = false;
            btn.textContent = 'Block';
        }
    }

    $('#ew-chat-block-btn')?.addEventListener('click', async () => {
        if (!state.activeChatPerson) return;
        const isBlockedByMe = Boolean(state.activeChatBlockStatus?.blockedByMe);
        await api(`/api/platform/${isBlockedByMe ? 'unblock' : 'block'}/${state.activeChatPerson.id}`, { method: 'POST' });
        await syncChatBlockButton();
        showToast(isBlockedByMe ? 'Account unblocked' : 'Account blocked');
        if (!isBlockedByMe) return;
        await refreshActiveChat().catch(() => {});
    });

    async function refreshActiveChat() {
        if (!state.activeChatPerson) return;
        const msgs = await api(`/api/platform/chat/${state.activeChatPerson.id}`);
        const sortedMsgs = [...(Array.isArray(msgs) ? msgs : [])].sort((a, b) => {
            const diff = tsMillis(b.sentAt) - tsMillis(a.sentAt);
            return diff || (Number(b.id || 0) - Number(a.id || 0));
        });
        const box = $('#ew-chat-messages');
        box.innerHTML = sortedMsgs.length ? sortedMsgs.map((m) => `
            <div class="ew-chat-msg ${m.senderId === state.user?.id ? 'mine' : ''}">
                <strong>${escapeHtml(m.senderName)}</strong>
                <div>${escapeHtml(m.messageText)}</div>
                <small>${escapeHtml(formatEventTimestamp(m.sentAt))}</small>
            </div>
        `).join('') : '<p class="ew-app-meta">No messages yet. Say hello to start the conversation.</p>';
        box.scrollTop = 0;
    }

    $('#ew-chat-modal-close')?.addEventListener('click', () => { $('#ew-chat-modal').hidden = true; });
    $('#ew-chat-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const text = $('#ew-chat-input').value.trim();
        if (!text || !state.activeChatPerson) return;
        await api('/api/platform/chat', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                recipientId: state.activeChatPerson.id,
                messageText: text,
                contextType: $('#ew-chat-context-select')?.value || 'GENERAL'
            })
        });
        $('#ew-chat-input').value = '';
        await refreshActiveChat();
    });

    // ==================== NOTIFICATIONS & ANNOUNCEMENTS ====================
    function renderNotifications() {
        const unread = state.notifications.filter((n) => !n.readFlag).length;
        $('#notif-dot') && ($('#notif-dot').hidden = unread === 0);
        const notifCountEl = $('#notif-count');
        if (notifCountEl) {
            notifCountEl.textContent = String(unread);
            notifCountEl.classList.toggle('has-unread', unread > 0);
        }
        const list = $('#notif-list');
        if (!list) return;
        const combined = [
            ...state.announcements.map((a) => ({ id: 'ann-' + a.id, rawId: Number(a.id || 0), title: 'Announcement: ' + a.title, message: a.message, createdAt: a.createdAt || '', readFlag: true, isAnnouncement: true })),
            ...state.notifications.map((n) => ({ ...n, rawId: Number(n.id || 0) }))
        ].sort((a, b) => {
            const diff = tsMillis(b.createdAt) - tsMillis(a.createdAt);
            return diff || (b.rawId - a.rawId);
        });
        list.innerHTML = combined.length ? '' : '<p class="ew-app-meta">No notifications yet.</p>';
        combined.forEach((n) => {
            const row = document.createElement('div');
            row.className = `ew-notif-item ${n.readFlag ? '' : 'unread'}`;
            row.style.cursor = 'pointer';
            row.title = 'Click to view details';
            const tsLabel = formatEventTimestamp(n.createdAt);
            row.innerHTML = `<strong>${escapeHtml(n.title)}</strong><div>${escapeHtml(n.message)}</div>${tsLabel ? `<div class="ew-app-meta" style="margin-top:4px;font-size:0.74rem;">${escapeHtml(tsLabel)} · <span style="color:#b91c1c;font-weight:700;">Open &rarr;</span></div>` : `<div class="ew-app-meta" style="margin-top:4px;font-size:0.74rem;color:#b91c1c;font-weight:700;">Open &rarr;</div>`}`;
            const isOfferNotif = String(n.type || '').toUpperCase() === 'BRAND_OFFER'
                || String(n.targetTab || '').toLowerCase() === 'offers-deals'
                || /offer\s*&?\s*deal/i.test(String(n.title || ''));
            row.addEventListener('click', async () => {
                if (!n.isAnnouncement && !n.readFlag) {
                    try {
                        await api(`/api/module-notifications/${n.id}/read`, { method: 'POST' });
                        state.notifications = await api('/api/module-notifications');
                        renderNotifications();
                    } catch (_) {}
                }
                closePopovers();
                if (isOfferNotif) {
                    switchView('offers-deals');
                    return;
                }
                if (window.EWNotifNavigate) {
                    window.EWNotifNavigate(n);
                }
            });
            list.appendChild(row);
        });
    }

    $('#mark-notifs-read')?.addEventListener('click', async () => {
        const unread = state.notifications.filter((n) => !n.readFlag);
        await Promise.all(unread.map((n) => api(`/api/module-notifications/${n.id}/read`, { method: 'POST' })));
        state.notifications = await api('/api/module-notifications');
        renderNotifications();
    });

    // ==================== PLANS, CAREER & SUPPORT ====================
    let proBillingCycle = 'MONTHLY';

    function renderPlans() {
        const plans = state.subData?.availablePlans || [];
        const active = state.subData?.activeSubscription;
        const history = state.subData?.history || [];

        const bannerTitle = $('#plans-banner-title');
        const bannerSub = $('#plans-banner-subtitle');
        const activeStatus = $('#plans-active-status');
        if (bannerTitle && active) bannerTitle.textContent = `You are on ${active.planName}`;
        if (activeStatus && active) activeStatus.textContent = `Active: ${active.planName}`;
        if (bannerSub && active) {
            const tierUp = String(active.tier || '').toUpperCase();
            if (tierUp === 'PRO') {
                bannerSub.textContent = 'Pro Elite active: Unlimited applications, Unlimited promotions, and priority visibility unlocked.';
            } else if (tierUp === 'PREMIUM') {
                bannerSub.textContent = 'Premium active: 25 applications/mo and AI Career Tools unlocked (upgrade to Pro for Unlimited applications & priority visibility).';
            } else {
                bannerSub.textContent = 'Upgrade to Premium (₹199/mo) or Pro Elite (₹399/mo) to unlock unlimited applications, AI tools & priority visibility.';
            }
        }
        const activeFeatsBox = $('#plans-active-features') || (() => {
            if (!bannerTitle || !bannerTitle.parentElement) return null;
            const ul = document.createElement('ul');
            ul.id = 'plans-active-features';
            ul.style.cssText = 'margin:8px 0 0;padding-left:18px;font-size:0.82rem;display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:3px 16px;';
            bannerTitle.parentElement.appendChild(ul);
            return ul;
        })();
        if (activeFeatsBox) {
            const actFeats = Array.isArray(active?.features) ? active.features : [];
            activeFeatsBox.innerHTML = actFeats.map((f) => `<li>${escapeHtml(f)}</li>`).join('');
            activeFeatsBox.hidden = !actFeats.length;
        }

        const todayIso = new Date().toISOString().slice(0, 10);
        const isActiveNotExpired = Boolean(
            active
            && String(active.status || '').toUpperCase() === 'ACTIVE'
            && (!active.endDate || String(active.endDate).slice(0, 10) >= todayIso)
        );
        const activePlanObj = isActiveNotExpired ? plans.find((x) => Number(x.id) === Number(active.planId)) : null;
        const activeMonthlyPrice = activePlanObj ? Number(activePlanObj.monthlyPrice || 0) : 0;

        const cycleSuffixMap = { MONTHLY: '/ month', QUARTERLY: '/ 3 months', HALF_YEARLY: '/ 6 months', ANNUAL: '/ year' };
        const cycleBasePrice = (p) => {
            const m = Number(p.monthlyPrice || 0);
            if (proBillingCycle === 'QUARTERLY') return Number(p.quarterlyPrice ?? (m * 3 * 0.95).toFixed(2));
            if (proBillingCycle === 'HALF_YEARLY') return Number(p.halfYearlyPrice ?? (m * 6 * 0.90).toFixed(2));
            if (proBillingCycle === 'ANNUAL') return Number(p.annualPrice ?? (m * 12 * 0.80).toFixed(2));
            return m;
        };

        const renderCycleBar = (container) => {
            if (!container || !container.parentElement) return;
            let bar = container.parentElement.querySelector('.ew-pro-cycle-bar');
            if (!bar) {
                bar = document.createElement('div');
                bar.className = 'ew-pro-cycle-bar';
                bar.style.cssText = 'display:flex;gap:8px;flex-wrap:wrap;margin-bottom:14px;';
                container.parentElement.insertBefore(bar, container);
            }
            const opts = [
                ['MONTHLY', 'Monthly'],
                ['QUARTERLY', '3 Months (5% OFF)'],
                ['HALF_YEARLY', '6 Months (10% OFF)'],
                ['ANNUAL', 'Yearly (20% OFF)']
            ];
            bar.innerHTML = opts.map(([k, lbl]) => `<button type="button" class="ew-btn ${proBillingCycle === k ? 'ew-btn-primary' : 'ew-btn-outline'} ew-btn-sm" data-pro-cycle="${k}">${lbl}</button>`).join('');
            bar.querySelectorAll('[data-pro-cycle]').forEach((b) => {
                b.onclick = () => { proBillingCycle = b.dataset.proCycle; renderPlans(); };
            });
        };

        const renderGrid = (container) => {
            if (!container) return;
            renderCycleBar(container);
            container.innerHTML = '';
            plans.forEach((p) => {
                const isCurrent = active && active.planId === p.id && active.status === 'ACTIVE' && String(active.billingCycle || 'MONTHLY').toUpperCase() === proBillingCycle;
                const monthly = Number(p.monthlyPrice || 0);
                const price = cycleBasePrice(p);
                const isDowngradeLocked = isActiveNotExpired && !isCurrent && monthly < activeMonthlyPrice;
                const taxPct = Number(p.taxPercent != null ? p.taxPercent : 18);
                const totalInclGst = Number((price * (1 + taxPct / 100)).toFixed(2));
                const card = document.createElement('article');
                card.className = `ew-plan-card ${isCurrent ? 'current' : ''}`;
                if (isDowngradeLocked) card.style.opacity = '0.68';
                const btnLabel = isCurrent
                    ? 'Current Plan'
                    : (isDowngradeLocked
                        ? `Locked until ${active.endDate ? String(active.endDate).slice(0, 10) : 'expiry'}`
                        : (price > 0 ? `Pay ₹${totalInclGst.toLocaleString('en-IN')} via Razorpay` : 'Activate Plan'));
                const fmtCap = (v, suffix = '') => {
                    const n = Number(v);
                    if (!Number.isFinite(n)) return '—';
                    if (n < 0 || n >= 999999) return 'Unlimited';
                    return n === 0 ? 'Locked (0)' : `${n}${suffix}`;
                };
                const pLimitText = p.projectApplicationsLimit !== undefined && p.projectApplicationsLimit !== null
                    ? fmtCap(p.projectApplicationsLimit, '/mo')
                    : (p.tier === 'PRO' ? 'Unlimited' : (p.tier === 'PREMIUM' ? '25/mo' : '5/mo'));
                const promoLimitText = p.promotionsLimit !== undefined && p.promotionsLimit !== null
                    ? fmtCap(p.promotionsLimit, '/mo')
                    : (p.tier === 'PRO' ? 'Unlimited' : (p.tier === 'PREMIUM' ? '10/mo' : '2/mo'));
                const vidLimitText = fmtCap(p.usageLimit ?? 5, '');
                const wishLimitText = fmtCap(p.wishlistLimit, '');
                const aiLimitText = fmtCap(p.aiPracticeLimit, '/mo');
                card.innerHTML = `
                    <span class="module-tag">${escapeHtml(p.tier)}${isDowngradeLocked ? ' · Locked' : ''}</span>
                    <h3>${escapeHtml(p.planName)}</h3>
                    <div class="ew-plan-price">₹${price.toLocaleString('en-IN', { minimumFractionDigits: price % 1 ? 2 : 0, maximumFractionDigits: 2 })} <span>${cycleSuffixMap[proBillingCycle] || '/ month'}${price > 0 ? ' + GST' : ''}</span></div>
                    <div class="ew-plan-quota-pills">
                        <span class="ew-plan-qpill">Projects: <strong>${escapeHtml(String(pLimitText))}</strong></span>
                        <span class="ew-plan-qpill">Promotions: <strong>${escapeHtml(String(promoLimitText))}</strong></span>
                        <span class="ew-plan-qpill">Videos: <strong>${escapeHtml(String(vidLimitText))}</strong></span>
                        ${p.wishlistLimit !== undefined && p.wishlistLimit !== null ? `<span class="ew-plan-qpill">Wishlist: <strong>${escapeHtml(String(wishLimitText))}</strong></span>` : ''}
                        ${p.aiPracticeLimit !== undefined && p.aiPracticeLimit !== null ? `<span class="ew-plan-qpill">AI Practice: <strong>${escapeHtml(String(aiLimitText))}</strong></span>` : ''}
                    </div>
                    <ul class="ew-plan-features">${(p.features || []).map((f) => `<li>${escapeHtml(f)}</li>`).join('')}</ul>
                    <button type="button" class="ew-btn ${(isCurrent || isDowngradeLocked) ? 'ew-btn-outline' : 'ew-btn-primary'} ew-btn-sm" ${(isCurrent || isDowngradeLocked) ? 'disabled' : ''}>
                        ${escapeHtml(btnLabel)}
                    </button>
                `;
                const btn = card.querySelector('button');
                btn.addEventListener('click', async () => {
                    if (isDowngradeLocked) return;
                    try {
                        await assertProSessionRole();
                        if (totalInclGst > 0) {
                            if (!window.EWRazorpay) {
                                throw new Error('Razorpay Checkout utility is not loaded.');
                            }
                            await window.EWRazorpay.checkout({
                                amount: totalInclGst,
                                currency: 'INR',
                                receipt: `pro_sub_${p.id}_${proBillingCycle}`,
                                description: `${p.planName} (${proBillingCycle} incl. GST)`,
                                buttonEl: btn,
                                metadata: {
                                    moduleType: 'SUBSCRIPTION',
                                    planId: p.id,
                                    billingCycle: proBillingCycle
                                }
                            });
                        } else {
                            await api('/api/subscriptions/subscribe', {
                                method: 'POST',
                                headers: { 'Content-Type': 'application/json' },
                                body: JSON.stringify({ planId: p.id, billingCycle: proBillingCycle })
                            });
                        }
                        state.subData = await api('/api/subscriptions/my', { cache: 'no-store' });
                        await loadOverview().catch(() => {});
                        renderPlans();
                        renderKpisAndUsage();
                        renderCareerTools();
                        window.dispatchEvent(new CustomEvent('ew:subscription-changed', {
                            detail: state.subData?.activeSubscription || p
                        }));
                        showToast(`Switched to ${p.planName}`);
                    } catch (err) {
                        if (err && err.cancelled) return;
                        showToast(err.message);
                    }
                });
                container.appendChild(card);
            });
        };
        renderGrid($('#dashboard-plans-preview'));
        renderGrid($('#plans-full-grid'));

        const histBody = $('#plan-history-tbody');
        const histCount = $('#plan-history-count');
        if (histCount) histCount.textContent = `${history.length} records`;
        if (histBody) {
            histBody.innerHTML = history.length ? history.map((h, idx) => `
                <tr>
                    <td><strong>${escapeHtml(h.planName)}</strong></td>
                    <td>₹${Number(h.totalPaid || 0).toLocaleString('en-IN')}</td>
                    <td>${escapeHtml(h.startDate)} → ${escapeHtml(h.endDate)}</td>
                    <td>${escapeHtml(h.invoiceNumber)}</td>
                    <td><span class="ew-badge shortlisted">${escapeHtml(h.status)}</span></td>
                    <td><button type="button" class="ew-btn ew-btn-outline ew-btn-sm pro-inv-pdf-btn" data-idx="${idx}">Download PDF</button></td>
                </tr>
            `).join('') : '<tr><td colspan="6">No billing history yet.</td></tr>';
            histBody.querySelectorAll('.pro-inv-pdf-btn').forEach((btn) => {
                btn.addEventListener('click', () => {
                    const h = history[Number(btn.dataset.idx)];
                    if (!h || !window.EWInvoicePdf) return;
                    window.EWInvoicePdf.download({
                        ...h,
                        customerName: state.profile?.fullName || 'Entertainment Professional',
                        customerEmail: state.profile?.email || '',
                        customerRole: 'Professional'
                    });
                });
            });
        }
        renderPlanComparison();
    }

    function renderPlanComparison() {
        const tbody = $('#plan-compare-tbody');
        if (!tbody) return;
        const rows = state.compareTrack === 'influencer'
            ? [
                ['Monthly Promotions Quota', '2 / mo', '10 / mo', 'Unlimited'],
                ['Project / Campaign Applications', '5 / mo', '25 / mo', 'Unlimited'],
                ['Portfolio Showreel Uploads', '5 Clips', '20 Clips', '50 Clips'],
                ['Wishlist & Opportunity Saves', '10 Saves', '100 Saves', '500 Saves'],
                ['AI Portfolio Builder & Analytics', '🔒 Locked', '✓ Unlocked', '✓ Unlocked'],
                ['Digital Passport & Media Kit', 'Standard Profile', '✓ Verified Kit', '✓ Priority Verified'],
                ['Support SLA', '24h Standard', '12h Fast-Track', '2h VIP Priority']
            ]
            : [
                ['Monthly Project Applications', '5 / mo', '25 / mo', 'Unlimited'],
                ['Monthly Brand & Movie Promotions', '2 / mo', '10 / mo', 'Unlimited'],
                ['Portfolio Showreel Uploads', '5 Videos', '20 Videos', '50 Videos'],
                ['Wishlist & Opportunity Saves', '10 Saves', '100 Saves', '500 Saves'],
                ['Advanced Job & Event Filters', '🔒 Locked', '✓ Unlocked', '✓ Unlocked'],
                ['AI Audition Practice Simulator', '🔒 Locked', '5 / mo', '20 / mo'],
                ['AI Builder, Analytics & Resume', '🔒 Locked', '✓ Unlocked', '✓ Unlocked'],
                ['Priority Casting Placement', 'Standard', '✓ Boosted', '✓ Top Placement'],
                ['Support Response SLA', '24h Standard', '12h Fast-Track', '2h VIP Priority']
            ];
        tbody.innerHTML = rows.map((r) => `<tr>${r.map((c) => `<td>${escapeHtml(c)}</td>`).join('')}</tr>`).join('');
    }

    function getAuditionPracticeUsage() {
        const u = state.user || {};
        const monthKey = new Date().toISOString().slice(0, 7);
        const storeKey = `ew_aud_practice_${u.id || 'me'}_${monthKey}`;
        const used = Number(localStorage.getItem(storeKey) || '0');
        const limit = activeLimits().aiPracticeLimit;
        return { storeKey, used, limit };
    }

    function splitResumeTags(raw) {
        const seen = new Set();
        return String(raw || '')
            .split(/[,;\n|]+/)
            .map((s) => s.trim())
            .filter((s) => {
                if (!s) return false;
                const k = s.toLowerCase();
                if (seen.has(k)) return false;
                seen.add(k);
                return true;
            });
    }

    function sanitizeExternalHttpUrl(raw) {
        const s = String(raw || '').trim();
        return /^https?:\/\/[^\s"'<>]+$/i.test(s) ? s : '';
    }

    function collectResumeCareerData() {
        const u = state.user || {};
        const lim = activeLimits();
        const craft = readCraftProfile();
        const passportId = `EW-PRO-${String(u.id || 1001).padStart(4, '0')}`;
        const age = calculateAgeFromDob(u.dateOfBirth);
        const ageLabel = age !== null && age >= 0 ? `${age} yrs` : '—';
        const todayIso = getLocalTodayIso();

        const pickField = (craftVal, domId) => (String(craftVal || '').trim() || $(domId)?.value.trim() || '');
        const template = ['editorial', 'noir', 'minimal'].includes(craft.template) ? craft.template : 'editorial';

        const apps = Array.isArray(state.applications) ? state.applications : [];
        const castingCredits = apps
            .map((a) => ({ raw: a, info: normalizeStageInfo(a.status, a.completed) }))
            .filter((x) => !x.info.cancelled && x.info.stage >= 2)
            .sort((a, b) => b.info.stage - a.info.stage)
            .slice(0, 10)
            .map((x) => ({
                title: x.raw.projectTitle || x.raw.title || 'Untitled Project',
                format: x.raw.projectType || 'Casting',
                role: x.raw.roleName || x.raw.category || 'Artist',
                studio: x.raw.company || 'Production Studio',
                milestone: x.raw.completed ? 'Completed Credit' : String(x.raw.status || '').replaceAll('_', ' ')
            }));

        const brandCredits = buildNormalizedBrandApps()
            .map((b) => ({ raw: b, info: normalizeStageInfo(b.status, b.completed) }))
            .filter((x) => !x.info.cancelled && x.info.stage >= 2)
            .sort((a, b) => b.info.stage - a.info.stage)
            .slice(0, 8)
            .map((x) => ({
                campaign: x.raw.title || 'Brand Campaign',
                brand: x.raw.brandName || 'Brand Partner',
                kind: x.raw.badgeLabel || 'Collaboration',
                status: x.raw.completed ? 'Completed' : String(x.raw.status || '').replaceAll('_', ' ')
            }));

        const eventCredits = collectEventItems(todayIso)
            .map((ev) => ({ raw: ev, info: normalizeStageInfo(ev.status, ev._isCompletedAttended) }))
            .filter((x) => !x.info.cancelled && x.info.stage >= 2)
            .sort((a, b) => b.info.stage - a.info.stage || String(b.raw.eventDate || '').localeCompare(String(a.raw.eventDate || '')))
            .slice(0, 8)
            .map((x) => ({
                name: x.raw.eventName || 'Event Appearance',
                role: x.raw.roleLabel || x.raw.eventType || 'Performer',
                organizer: x.raw.organizerName || 'Organizer',
                date: x.raw.eventDate || 'TBA',
                status: x.raw._isCompletedAttended ? 'Attended' : String(x.raw.status || '').replaceAll('_', ' ')
            }));

        const auditionsGivenCount = collectAuditionItems(todayIso).filter((a) => a._isGiven).length;
        const reviews = Array.isArray(state.myReviews) ? state.myReviews : [];
        const avgRating = reviews.length
            ? (reviews.reduce((sum, r) => sum + Number(r.rating || r.stars || 0), 0) / reviews.length).toFixed(1)
            : null;
        const featuredReview = reviews.find((r) => String(r.headline || r.description || r.comment || '').trim()) || null;

        const availList = Array.isArray(state.availabilityDates) ? state.availabilityDates : [];
        const upcomingOpen = availList.filter((d) => d.date >= todayIso && String(d.status || '').toUpperCase() === 'AVAILABLE').length;
        const upcomingBooked = availList.filter((d) => d.date >= todayIso && String(d.status || '').toUpperCase() !== 'AVAILABLE').length;

        const secondaryRoles = pickField(craft.secondaryRoles, '#profile-secondary-roles');
        const headline = String(craft.headline || '').trim()
            || [u.professionalCategory || 'Entertainment Professional', secondaryRoles].filter(Boolean).join(' • ');

        return {
            u,
            lim,
            passportId,
            template,
            verified: String(u.verificationStatus || 'APPROVED').toUpperCase() === 'APPROVED',
            fullName: u.fullName || 'Professional Talent',
            headline,
            experienceCategory: u.experienceCategory || 'Industry Talent',
            agency: String(craft.agency || '').trim() || 'Independent / Direct Representation',
            unionId: String(craft.unionId || '').trim(),
            training: String(craft.training || '').trim(),
            awards: splitResumeTags(craft.awards),
            ageLabel,
            gender: u.gender || '—',
            city: u.city || 'India',
            email: u.email || '—',
            phone: u.phone || '—',
            availabilityLabel: u.availabilityLabel || 'Available',
            upcomingOpen,
            upcomingBooked,
            languages: splitResumeTags(pickField(craft.languages, '#profile-languages')),
            skills: splitResumeTags(pickField(craft.skills, '#profile-skills')),
            height: pickField(craft.height, '#profile-height'),
            weight: pickField(craft.weight, '#profile-weight'),
            eyeColor: pickField(craft.eyeColor, '#profile-eye-color'),
            hairColor: pickField(craft.hairColor, '#profile-hair-color'),
            complexion: pickField(craft.complexion, '#profile-complexion'),
            secondaryRoles,
            showreelUrl: sanitizeExternalHttpUrl(pickField(craft.showreelUrl, '#profile-showreel')),
            bio: u.portfolioOrBio || '',
            videos: Array.isArray(state.videos) ? state.videos : [],
            castingCredits,
            brandCredits,
            eventCredits,
            auditionsGivenCount,
            reviews,
            avgRating,
            featuredReview,
            craft
        };
    }

    function buildResumePaperMarkup(d) {
        const initials = (d.fullName || 'P').split(/\s+/).filter(Boolean).slice(0, 2).map((w) => w[0]).join('').toUpperCase() || 'EW';
        const portraitHtml = d.u.profilePhotoUrl
            ? `<img class="ew-resume-photo" src="${escapeHtml(d.u.profilePhotoUrl)}" alt="${escapeHtml(d.fullName)}">`
            : `<div class="ew-resume-monogram">${escapeHtml(initials)}</div>`;

        const physicalRows = [
            ['Age / Screen', d.ageLabel],
            ['Gender', d.gender],
            d.height ? ['Height', d.height] : null,
            d.weight ? ['Weight', d.weight] : null,
            d.eyeColor ? ['Eyes', d.eyeColor] : null,
            d.hairColor ? ['Hair', d.hairColor] : null,
            d.complexion ? ['Complexion', d.complexion] : null,
            ['Schedule', d.upcomingOpen ? `${d.upcomingOpen} open dates` : (d.upcomingBooked ? `${d.upcomingBooked} booked` : d.availabilityLabel)]
        ].filter(Boolean);

        return `
        <article id="ct-resume-paper" class="ew-resume-paper theme-${escapeHtml(d.template)}">
            <header class="ew-resume-masthead">
                ${portraitHtml}
                <div style="flex:1;min-width:0;">
                    <h1>${escapeHtml(d.fullName)}</h1>
                    <div class="ew-resume-headline">${escapeHtml(d.headline)}</div>
                    <div class="ew-resume-subline">${escapeHtml(d.experienceCategory)} &bull; ${escapeHtml(d.agency)}${d.unionId ? ` &bull; ${escapeHtml(d.unionId)}` : ''}</div>
                    <div class="ew-resume-badges-row">
                        <span class="ew-resume-tag-pill">PASSPORT ${escapeHtml(d.passportId)}</span>
                        ${d.verified ? '<span class="ew-resume-tag-pill">✓ VERIFIED TALENT</span>' : ''}
                        <span class="ew-resume-tag-pill">${escapeHtml(d.lim.planName.toUpperCase())}</span>
                        ${d.avgRating ? `<span class="ew-resume-tag-pill">★ ${escapeHtml(d.avgRating)}/5 (${d.reviews.length})</span>` : ''}
                    </div>
                    <div class="ew-resume-contact-bar">
                        <span><strong>Base:</strong> ${escapeHtml(d.city)}</span>
                        <span><strong>Email:</strong> ${escapeHtml(d.email)}</span>
                        <span><strong>Phone:</strong> ${escapeHtml(d.phone)}</span>
                        ${d.showreelUrl ? `<span><strong>Reel:</strong> <a href="${escapeHtml(d.showreelUrl)}" target="_blank" rel="noopener noreferrer">${escapeHtml(d.showreelUrl.replace(/^https?:\/\//i, '').slice(0, 38))}</a></span>` : ''}
                    </div>
                </div>
            </header>

            <div class="ew-resume-body-grid">
                <aside class="ew-resume-sidebar">
                    <section class="ew-resume-sec">
                        <h4 class="ew-resume-sec-title">Profile &amp; Physical Stats</h4>
                        ${physicalRows.map(([k, v]) => `<div class="ew-resume-kv"><span>${escapeHtml(k)}</span><strong>${escapeHtml(v)}</strong></div>`).join('')}
                    </section>

                    <section class="ew-resume-sec">
                        <h4 class="ew-resume-sec-title">Languages</h4>
                        ${d.languages.length
                            ? `<div class="ew-resume-chip-wrap">${d.languages.map((lang) => `<span class="ew-resume-chip">${escapeHtml(lang)}</span>`).join('')}</div>`
                            : '<p style="margin:0;font-size:0.78rem;">Add languages via Customize Details or My Profile.</p>'}
                    </section>

                    <section class="ew-resume-sec">
                        <h4 class="ew-resume-sec-title">Special Skills &amp; Craft</h4>
                        ${d.skills.length
                            ? `<div class="ew-resume-chip-wrap">${d.skills.map((sk) => `<span class="ew-resume-chip">${escapeHtml(sk)}</span>`).join('')}</div>`
                            : '<p style="margin:0;font-size:0.78rem;">Add special skills (dance, dialects, combat, hosting) to stand out.</p>'}
                    </section>

                    ${d.training ? `
                    <section class="ew-resume-sec">
                        <h4 class="ew-resume-sec-title">Training &amp; Workshops</h4>
                        <p style="margin:0;font-size:0.79rem;line-height:1.5;">${escapeHtml(d.training)}</p>
                    </section>` : ''}

                    <section class="ew-resume-sec">
                        <h4 class="ew-resume-sec-title">Showreel Portfolio (${d.videos.length})</h4>
                        ${d.videos.length
                            ? `<div style="display:flex;flex-direction:column;gap:5px;font-size:0.77rem;">${d.videos.slice(0, 5).map((v) => `<div><strong>${escapeHtml(v.title || 'Showreel')}</strong><div style="font-size:0.71rem;">${escapeHtml(v.category || 'Reel')}${v.durationLabel ? ` • ${escapeHtml(v.durationLabel)}` : ''}</div></div>`).join('')}</div>`
                            : '<p style="margin:0;font-size:0.78rem;">Upload audition reels in My Profile to showcase clips here.</p>'}
                    </section>
                </aside>

                <main class="ew-resume-main">
                    <section class="ew-resume-sec">
                        <h4 class="ew-resume-sec-title">Artistic Bio &amp; Executive Profile</h4>
                        <p class="ew-resume-statement">${escapeHtml(d.bio || 'Add your professional artistic statement in My Profile or via AI Portfolio Builder to present a tailored executive bio to casting directors and brand producers.')}</p>
                    </section>

                    <section class="ew-resume-sec">
                        <h4 class="ew-resume-sec-title">Film, Series &amp; Casting Credits (${d.castingCredits.length})</h4>
                        ${d.castingCredits.length ? `
                        <table class="ew-resume-table">
                            <thead>
                                <tr><th>Production</th><th>Role &amp; Format</th><th>Studio / Banner</th><th>Milestone</th></tr>
                            </thead>
                            <tbody>
                                ${d.castingCredits.map((c) => `
                                <tr>
                                    <td><strong>${escapeHtml(c.title)}</strong></td>
                                    <td>${escapeHtml(c.role)} <span style="font-size:0.72rem;">(${escapeHtml(c.format)})</span></td>
                                    <td>${escapeHtml(c.studio)}</td>
                                    <td><span class="ew-resume-status-tag">${escapeHtml(c.milestone)}</span></td>
                                </tr>`).join('')}
                            </tbody>
                        </table>` : '<p style="margin:0;font-size:0.81rem;">Shortlisted, auditioned, selected, and completed movie or series credits sync here automatically from My Applications.</p>'}
                    </section>

                    ${d.brandCredits.length ? `
                    <section class="ew-resume-sec">
                        <h4 class="ew-resume-sec-title">Brand Campaigns &amp; Commercial Collaborations (${d.brandCredits.length})</h4>
                        <table class="ew-resume-table">
                            <thead>
                                <tr><th>Campaign</th><th>Brand</th><th>Format</th><th>Status</th></tr>
                            </thead>
                            <tbody>
                                ${d.brandCredits.map((b) => `
                                <tr>
                                    <td><strong>${escapeHtml(b.campaign)}</strong></td>
                                    <td>${escapeHtml(b.brand)}</td>
                                    <td>${escapeHtml(b.kind)}</td>
                                    <td><span class="ew-resume-status-tag">${escapeHtml(b.status)}</span></td>
                                </tr>`).join('')}
                            </tbody>
                        </table>
                    </section>` : ''}

                    ${d.eventCredits.length ? `
                    <section class="ew-resume-sec">
                        <h4 class="ew-resume-sec-title">Stage, Live Events &amp; Appearances (${d.eventCredits.length})</h4>
                        <table class="ew-resume-table">
                            <thead>
                                <tr><th>Event</th><th>Role</th><th>Organizer</th><th>Date &amp; Status</th></tr>
                            </thead>
                            <tbody>
                                ${d.eventCredits.map((ev) => `
                                <tr>
                                    <td><strong>${escapeHtml(ev.name)}</strong></td>
                                    <td>${escapeHtml(ev.role)}</td>
                                    <td>${escapeHtml(ev.organizer)}</td>
                                    <td>${escapeHtml(ev.date)} &bull; <span class="ew-resume-status-tag">${escapeHtml(ev.status)}</span></td>
                                </tr>`).join('')}
                            </tbody>
                        </table>
                    </section>` : ''}

                    <section class="ew-resume-sec">
                        <h4 class="ew-resume-sec-title">Honors, Endorsements &amp; Readiness</h4>
                        <div style="font-size:0.81rem;line-height:1.55;">
                            <div><strong>Verified Activity:</strong> ${d.auditionsGivenCount} studio audition(s) completed &bull; ${d.castingCredits.length + d.brandCredits.length + d.eventCredits.length} verified pipeline credit(s) &bull; Current Status: <strong>${escapeHtml(d.availabilityLabel)}</strong></div>
                            ${d.awards.length ? `<div style="margin-top:5px;"><strong>Highlights &amp; Recognition:</strong> ${d.awards.map((a) => escapeHtml(a)).join(' &bull; ')}</div>` : ''}
                            ${d.featuredReview ? `<div class="ew-resume-quote">“${escapeHtml(d.featuredReview.headline || d.featuredReview.description || d.featuredReview.comment || 'Verified industry review')}” — Industry Rating ${escapeHtml(d.avgRating || '5.0')}/5.0</div>` : ''}
                        </div>
                    </section>
                </main>
            </div>

            <footer class="ew-resume-footer">
                <span>Digital Passport: <strong>${escapeHtml(d.passportId)}</strong> &bull; Entertainment World Verified Profile</span>
                <span>Tier: ${escapeHtml(d.lim.planName)} &bull; Availability: ${escapeHtml(d.availabilityLabel)}</span>
            </footer>
        </article>`;
    }

    function getStandaloneResumeDocumentHtml(d) {
        const paperHtml = buildResumePaperMarkup(d);
        const css = `
            *{box-sizing:border-box;}
            body{margin:20px;background:#f1f5f9;font-family:"Plus Jakarta Sans","Segoe UI",Arial,sans-serif;color:#0f172a;-webkit-print-color-adjust:exact;print-color-adjust:exact;}
            .ew-resume-paper{--res-accent:#991b1b;--res-accent-soft:#fef2f2;--res-accent-border:#fecaca;--res-head-bg:linear-gradient(135deg,#fffaf9 0%,#fff 100%);--res-head-border:#991b1b;--res-head-ink:#0f172a;--res-head-sub:#991b1b;--res-head-meta:#334155;--res-side-bg:#f8fafc;--res-ink:#0f172a;--res-body:#334155;--res-muted:#64748b;--res-rule:#e2e8f0;--res-badge-bg:#fef3c7;--res-badge-ink:#92400e;--res-badge-border:#fcd34d;max-width:860px;margin:0 auto;background:#fff;color:var(--res-ink);border-radius:6px;box-shadow:0 18px 44px rgba(15,23,42,.14);overflow:hidden;border:1px solid #cbd5e1;}
            .ew-resume-paper.theme-noir{--res-accent:#b45309;--res-accent-soft:#fffbeb;--res-accent-border:#fde68a;--res-head-bg:linear-gradient(135deg,#0f172a 0%,#1e293b 100%);--res-head-border:#d97706;--res-head-ink:#fff;--res-head-sub:#fbbf24;--res-head-meta:#e2e8f0;--res-badge-bg:rgba(251,191,36,.18);--res-badge-ink:#fde68a;--res-badge-border:rgba(251,191,36,.52);}
            .ew-resume-paper.theme-minimal{--res-accent:#0f172a;--res-accent-soft:#f1f5f9;--res-accent-border:#cbd5e1;--res-head-bg:#fff;--res-head-border:#0f172a;--res-head-ink:#0f172a;--res-head-sub:#475569;--res-head-meta:#475569;--res-side-bg:#f1f5f9;--res-badge-bg:#e2e8f0;--res-badge-ink:#0f172a;--res-badge-border:#94a3b8;}
            .ew-resume-masthead{display:flex;gap:22px;align-items:center;padding:24px 28px;background:var(--res-head-bg);border-bottom:3px solid var(--res-head-border);}
            .ew-resume-masthead h1{margin:0;font-size:26px;font-weight:800;letter-spacing:.03em;text-transform:uppercase;color:var(--res-head-ink);line-height:1.15;}
            .ew-resume-headline{margin-top:4px;font-size:15px;font-weight:700;color:var(--res-head-sub);}
            .ew-resume-subline{margin-top:3px;font-size:12.5px;color:var(--res-head-meta);}
            .ew-resume-photo,.ew-resume-monogram{width:104px;height:128px;border-radius:8px;border:2.5px solid var(--res-head-border);flex-shrink:0;}
            .ew-resume-photo{object-fit:cover;object-position:center top;}
            .ew-resume-monogram{background:linear-gradient(135deg,#991b1b,#7f1d1d);color:#fff;display:flex;align-items:center;justify-content:center;font-size:28px;font-weight:800;}
            .ew-resume-badges-row{display:flex;gap:7px;flex-wrap:wrap;margin-top:8px;}
            .ew-resume-tag-pill{padding:2px 9px;border-radius:999px;font-size:10.5px;font-weight:800;background:var(--res-badge-bg);color:var(--res-badge-ink);border:1px solid var(--res-badge-border);}
            .ew-resume-contact-bar{display:flex;flex-wrap:wrap;gap:8px 16px;margin-top:9px;padding-top:9px;border-top:1px solid rgba(148,163,184,.3);font-size:12px;color:var(--res-head-meta);}
            .ew-resume-contact-bar a{color:var(--res-head-sub);font-weight:700;}
            .ew-resume-body-grid{display:grid;grid-template-columns:238px minmax(0,1fr);}
            .ew-resume-sidebar{background:var(--res-side-bg);padding:20px 18px;border-right:1px solid var(--res-rule);}
            .ew-resume-main{padding:20px 24px;background:#fff;}
            .ew-resume-sec{margin-bottom:16px;}
            .ew-resume-sec:last-child{margin-bottom:0;}
            .ew-resume-sec-title{font-size:10.5px;font-weight:800;letter-spacing:.11em;text-transform:uppercase;color:var(--res-accent);border-bottom:1.5px solid var(--res-rule);padding-bottom:4px;margin:0 0 9px;}
            .ew-resume-kv{display:flex;justify-content:space-between;gap:8px;padding:4px 0;border-bottom:1px dashed var(--res-rule);font-size:12px;}
            .ew-resume-kv:last-child{border-bottom:0;}
            .ew-resume-kv span{color:var(--res-muted);}
            .ew-resume-kv strong{text-align:right;color:var(--res-ink);}
            .ew-resume-chip-wrap{display:flex;flex-wrap:wrap;gap:4px;}
            .ew-resume-chip{padding:2px 7px;border-radius:5px;background:var(--res-accent-soft);border:1px solid var(--res-accent-border);color:var(--res-accent);font-size:11px;font-weight:700;}
            .ew-resume-statement{margin:0;padding:8px 11px;border-left:3px solid var(--res-accent);background:var(--res-side-bg);font-size:13px;line-height:1.55;color:var(--res-body);}
            .ew-resume-table{width:100%;border-collapse:collapse;font-size:12px;}
            .ew-resume-table th{text-align:left;font-size:10.5px;font-weight:800;text-transform:uppercase;color:var(--res-muted);border-bottom:1.5px solid var(--res-rule);padding:4px 6px 5px 0;}
            .ew-resume-table td{padding:6px 6px 6px 0;border-bottom:1px solid var(--res-rule);vertical-align:top;color:var(--res-body);}
            .ew-resume-table td strong{color:var(--res-ink);}
            .ew-resume-status-tag{padding:2px 6px;border-radius:999px;font-size:10.5px;font-weight:700;background:var(--res-accent-soft);color:var(--res-accent);border:1px solid var(--res-accent-border);white-space:nowrap;}
            .ew-resume-quote{margin-top:6px;padding:7px 9px;border-radius:5px;background:#fffbeb;border:1px solid #fde68a;font-size:11.5px;font-style:italic;}
            .ew-resume-footer{display:flex;justify-content:space-between;padding:10px 24px;background:var(--res-side-bg);border-top:1px solid var(--res-rule);font-size:11px;color:var(--res-muted);}
            @page{size:A4 portrait;margin:10mm;}
            @media print{body{margin:0;background:#fff;}.ew-resume-paper{box-shadow:none;border:0;max-width:100%;border-radius:0;}}
        `;
        const originHref = window.location?.origin ? `<base href="${escapeHtml(window.location.origin)}/">` : '';
        return `<!doctype html><html><head><meta charset="utf-8">${originHref}<title>${escapeHtml(d.fullName)} — Entertainment World Resume</title><style>${css}</style></head><body>${paperHtml}</body></html>`;
    }

    function renderCareerTools() {
        const box = $('#career-plan-tools');
        const ws = $('#career-pro-workspace');
        if (!box) return;
        const u = state.user || {};
        const completedFields = [u.fullName, u.professionalCategory, u.city, u.phone, u.portfolioOrBio, u.profilePhotoUrl].filter(Boolean).length;
        const pct = Math.round((completedFields / 6) * 100);
        const lim = activeLimits();
        const practice = getAuditionPracticeUsage();
        const totalApps = state.applications.length;
        const shortlistedApps = state.applications.filter((a) => ['SHORTLISTED', 'SELECTED'].includes(String(a.status || '').toUpperCase())).length;
        const totalInvites = state.auditionInvitations.length + state.eventInvitations.length + state.brandInvitations.length;
        const passportId = `EW-PRO-${String(u.id || 1001).padStart(4, '0')}`;

        if (!lim.aiPortfolioBuilder || lim.tier === 'FREE') {
            box.innerHTML = `
                <article class="ew-panel ew-opp-card ew-tool-locked">
                    <span class="module-tag">🔒 AI PORTFOLIO BUILDER • PREMIUM</span>
                    <h3>Smart Bio &amp; Pitch Generator</h3>
                    <p>Upgrade to <strong>Professional Premium (₹199/mo)</strong> or <strong>Pro</strong> to unlock AI-tailored bios, director pitches &amp; taglines.</p>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm ct-upgrade-lock-btn" data-goto-view="plans">Unlock with Premium →</button>
                </article>
                <article class="ew-panel ew-opp-card ew-tool-locked">
                    <span class="module-tag">🔒 ANALYTICS • PREMIUM</span>
                    <h3>Career &amp; Funnel Analytics</h3>
                    <p>Track 6-month velocity, shortlist conversion (${shortlistedApps}/${totalApps}), and CSV exports on Premium &amp; Pro.</p>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm ct-upgrade-lock-btn" data-goto-view="plans">Unlock with Premium →</button>
                </article>
                <article class="ew-panel ew-opp-card ew-tool-locked">
                    <span class="module-tag">🔒 AI PRACTICE (0/0 ON FREE)</span>
                    <h3>Self-Tape &amp; Script Rehearsal</h3>
                    <p>Record 60s camera self-tapes &amp; get AI pacing feedback (5/mo on Premium, 20/mo on Pro).</p>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm ct-upgrade-lock-btn" data-goto-view="plans">Unlock with Premium →</button>
                </article>
                <article class="ew-panel ew-opp-card ew-tool-locked">
                    <span class="module-tag">🔒 DIGITAL PASSPORT • PREMIUM</span>
                    <h3>${escapeHtml(passportId)} • Credential Card</h3>
                    <p>Downloadable verified industry ID card &amp; printable comp card/resume sheet included in Premium &amp; Pro.</p>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm ct-upgrade-lock-btn" data-goto-view="plans">Unlock with Premium →</button>
                </article>
                <article class="ew-panel ew-opp-card ew-tool-locked">
                    <span class="module-tag">🔒 EXECUTIVE RESUME &amp; COMP CARD</span>
                    <h3>Studio Industry Resume</h3>
                    <p>Interactive 3-template Casting Resume &amp; Comp Card with physical stats, skills, verified credits &amp; A4 PDF export.</p>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm ct-upgrade-lock-btn" data-goto-view="plans">Unlock with Premium →</button>
                </article>
            `;
            if (ws) {
                delete ws.dataset.activeTool;
                ws.innerHTML = `
                    <div class="ew-panel ew-plan-quota-banner is-limit-hit" style="justify-content:space-between;">
                        <div class="ew-plan-banner-text">
                            <strong>🔒 Career Tools are locked on your Free Plan.</strong>
                            <span>You have <strong>${lim.projectApplicationsUsed}/${lim.projectApplicationsLimit}</strong> monthly projects and <strong>${lim.promotionsUsed}/${lim.promotionsLimit}</strong> monthly promotions active on Free. Upgrade to <strong>Premium (₹199/mo)</strong> to unlock AI tools, 25 projects/mo &amp; 10 promotions/mo!</span>
                        </div>
                        <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-goto-view="plans">View Upgrade Plans →</button>
                    </div>`;
            }
            return;
        }

        box.innerHTML = `
            <article class="ew-panel ew-opp-card" data-ct-card="ct-open-builder" style="cursor:pointer;">
                <span class="module-tag">AI PORTFOLIO BUILDER</span>
                <h3>Smart Bio &amp; Pitch Generator</h3>
                <p>Generate a casting-ready bio and showreel pitch from your category (${escapeHtml(u.professionalCategory || 'Talent')}) &amp; experience.</p>
                <button type="button" id="ct-open-builder" class="ew-btn ew-btn-primary ew-btn-sm">Launch AI Portfolio Builder</button>
            </article>
            <article class="ew-panel ew-opp-card" data-ct-card="ct-open-analytics" style="cursor:pointer;">
                <span class="module-tag">CAREER &amp; PORTFOLIO ANALYTICS</span>
                <h3>${pct}% Readiness • ${shortlistedApps}/${totalApps} Shortlisted</h3>
                <p>Videos: ${lim.videosUsed}/${lim.videoLimit} • Invites: ${totalInvites} • Funnel, Earnings &amp; CSV Export.</p>
                <button type="button" id="ct-open-analytics" class="ew-btn ew-btn-outline ew-btn-sm">View Reports &amp; Analytics</button>
            </article>
            <article class="ew-panel ew-opp-card" data-ct-card="ct-open-practice" style="cursor:pointer;">
                <span class="module-tag">AI AUDITION PRACTICE (${practice.used}/${practice.limit} MO)</span>
                <h3>Self-Tape &amp; Script Rehearsal</h3>
                <p>Practice timed monologue, commercial, or voice-over prompts with live camera self-tape, 60s timer &amp; playback.</p>
                <button type="button" id="ct-open-practice" class="ew-btn ew-btn-primary ew-btn-sm">Start Practice Session</button>
            </article>
            <article class="ew-panel ew-opp-card" data-ct-card="ct-open-passport" style="cursor:pointer;">
                <span class="module-tag">ENHANCED DIGITAL PASSPORT</span>
                <h3>${escapeHtml(passportId)} • ${escapeHtml(lim.planName)}</h3>
                <p>Verified industry credential for ${escapeHtml(u.fullName || 'Professional')} (${escapeHtml(u.city || 'India')}) with shareable summary.</p>
                <button type="button" id="ct-open-passport" class="ew-btn ew-btn-outline ew-btn-sm">Open Digital Passport</button>
            </article>
            <article class="ew-panel ew-opp-card" data-ct-card="ct-open-resume" style="cursor:pointer;">
                <span class="module-tag">EXECUTIVE RESUME &amp; COMP CARD</span>
                <h3>Studio Industry Resume</h3>
                <p>Interactive 3-template Casting Resume &amp; Comp Card with physical stats, skills, verified credits &amp; A4 PDF export.</p>
                <button type="button" id="ct-open-resume" class="ew-btn ew-btn-primary ew-btn-sm">Open Resume Studio</button>
            </article>
        `;

        const showInWorkspace = (html, toolKey = '', shouldScroll = true) => {
            if (!ws) return;
            if (toolKey) ws.dataset.activeTool = toolKey;
            box.querySelectorAll('[data-ct-card]').forEach((c) => {
                c.classList.toggle('is-active-tool', Boolean(toolKey) && c.dataset.ctCard === `ct-open-${toolKey}`);
            });
            ws.innerHTML = `<div class="ew-panel" style="border-top:3px solid var(--ew-crimson);padding:20px;">${html}</div>`;
            if (shouldScroll) {
                ws.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
            }
        };

        $('#ct-open-builder')?.addEventListener('click', () => {
            showInWorkspace(`
                <div class="ew-bridge-head">
                    <div><h3>AI Portfolio Builder</h3><span class="ew-bridge-sub">Customize your tone and generate a polished bio to save to your profile</span></div>
                </div>
                <div class="ew-toolbar" style="margin-top:12px;">
                    <select id="aipb-tone" class="ew-select">
                        <option value="cinematic">Cinematic &amp; Dramatic</option>
                        <option value="commercial">Commercial &amp; Brand-Friendly</option>
                        <option value="versatile">Versatile All-Rounder</option>
                    </select>
                    <input id="aipb-strengths" class="ew-input" placeholder="Key strengths (e.g. Hindi/English dialogue, action, dance, hosting)">
                    <button type="button" id="aipb-generate" class="ew-btn ew-btn-primary ew-btn-sm">Generate Bio</button>
                </div>
                <textarea id="aipb-output" class="ew-textarea" rows="4" style="width:100%;margin-top:8px;" placeholder="Generated bio will appear here...">${escapeHtml(u.portfolioOrBio || '')}</textarea>
                <div style="display:flex;gap:8px;margin-top:10px;">
                    <button type="button" id="aipb-save" class="ew-btn ew-btn-primary ew-btn-sm">Save Bio to My Profile</button>
                </div>
            `);
            $('#aipb-generate')?.addEventListener('click', () => {
                const tone = $('#aipb-tone').value;
                const strengths = ($('#aipb-strengths').value || 'expressive screen presence, bilingual dialogue delivery, and on-set professionalism').trim();
                const cat = u.professionalCategory || 'Entertainment Professional';
                const city = u.city || 'India';
                const exp = u.experienceCategory || 'Experienced';
                const templates = {
                    cinematic: `${u.fullName || 'Artist'} is a ${exp.toLowerCase()} ${cat} based in ${city}, known for ${strengths}. Available for feature films, OTT web series, and character-driven screen productions.`,
                    commercial: `${u.fullName || 'Creator'} is a camera-ready ${cat} from ${city} specializing in ${strengths}. Experienced with D2C brand campaigns, TVCs, and high-engagement digital storytelling.`,
                    versatile: `Versatile ${cat} (${exp}) based in ${city} with ${state.videos.length} showcase reel(s) on Entertainment World. Core strengths: ${strengths}. Open to casting calls, live events, and brand collaborations.`
                };
                $('#aipb-output').value = templates[tone] || templates.versatile;
            });
            $('#aipb-save')?.addEventListener('click', async () => {
                const bio = $('#aipb-output').value.trim();
                if (!bio) return showToast('Generate or enter a bio first');
                try {
                    await api('/api/platform/profile', {
                        method: 'PUT',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ portfolioOrBio: bio })
                    });
                    if (state.user) state.user.portfolioOrBio = bio;
                    syncProfileToUi();
                    renderCareerTools();
                    showToast('AI-generated bio saved to your profile!');
                } catch (err) {
                    showToast(err.message || 'Could not save bio');
                }
            });
        });

        $('#ct-open-analytics')?.addEventListener('click', async () => {
            if (!state.myPayments?.summary) {
                await loadAllMyPayments().catch(() => {});
            }
            const evApps = Array.isArray(state.eventApplications) ? state.eventApplications : [];
            const combinedApps = state.applications.length + evApps.length;
            const evShortlisted = evApps.filter((a) => ['SHORTLISTED', 'SELECTED', 'CONFIRMED', 'APPROVED'].includes(String(a.status || '').toUpperCase())).length;
            const totalShortlisted = shortlistedApps + evShortlisted;
            const conv = combinedApps ? Math.round((totalShortlisted / combinedApps) * 100) : 0;
            const storagePct = lim.videoLimit ? Math.min(100, Math.round((state.videos.length / lim.videoLimit) * 100)) : 0;
            const paySummary = state.myPayments?.summary || {};
            const totalPaidInr = Number(paySummary.totalPaidInr ?? state.overview?.earningsInr ?? 0);
            const pendingInr = Number(paySummary.pendingInr || 0);
            const totalContractedInr = Number(paySummary.totalContractedInr ?? totalPaidInr);
            const bySrc = paySummary.bySource || {};
            const reviews = Array.isArray(state.myReviews) ? state.myReviews : [];
            const avgRating = reviews.length
                ? (reviews.reduce((sum, r) => sum + Number(r.rating || r.stars || 0), 0) / reviews.length).toFixed(1)
                : '—';

            const parseYearMonth = (raw) => {
                if (!raw) return '';
                const str = String(raw).trim();
                const m = str.match(/^(\d{4})-(\d{2})/);
                if (m) return `${m[1]}-${m[2]}`;
                const d = new Date(str);
                if (Number.isNaN(d.getTime())) return '';
                return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
            };

            const months = [];
            const now = new Date();
            for (let i = 5; i >= 0; i -= 1) {
                const dt = new Date(now.getFullYear(), now.getMonth() - i, 1);
                months.push({
                    ym: `${dt.getFullYear()}-${String(dt.getMonth() + 1).padStart(2, '0')}`,
                    label: dt.toLocaleString('en-US', { month: 'short' }),
                    count: 0
                });
            }
            const activityDates = [
                ...state.applications.map((a) => a.appliedAt || a.createdAt),
                ...evApps.map((a) => a.appliedAt || a.createdAt),
                ...(state.auditionInvitations || []).map((a) => a.invitedAt || a.createdAt || a.scheduledDate),
                ...(state.eventInvitations || []).map((a) => a.invitedAt || a.createdAt || a.eventDate),
                ...(state.brandInvitations || []).map((a) => a.invitedAt || a.createdAt)
            ];
            activityDates.forEach((raw) => {
                const ym = parseYearMonth(raw);
                const slot = months.find((m) => m.ym === ym);
                if (slot) slot.count += 1;
            });
            const maxBar = Math.max(1, ...months.map((m) => m.count));

            const barsHtml = months.map((m) => {
                const h = m.count > 0 ? Math.max(18, Math.round((m.count / maxBar) * 100)) : 8;
                return `
                    <div style="flex:1;min-width:44px;display:flex;flex-direction:column;align-items:center;gap:6px;">
                        <span style="font-size:0.75rem;color:#8b1a1a;font-weight:700;">${m.count}</span>
                        <div style="width:100%;max-width:42px;height:110px;display:flex;align-items:flex-end;justify-content:center;background:#f9ebe0;border:1px solid rgba(139,26,26,0.14);border-radius:8px;padding:4px;">
                            <div style="width:100%;height:${h}%;border-radius:6px;background:linear-gradient(180deg,#dc2626,#8b1a1a);opacity:${m.count ? 1 : 0.25};"></div>
                        </div>
                        <span style="font-size:0.74rem;color:#6b4440;font-weight:600;">${escapeHtml(m.label)}</span>
                    </div>
                `;
            }).join('');

            const srcRows = [
                { key: 'MOVIES', label: 'Movies & Casting' },
                { key: 'EVENTS', label: 'Events & Live' },
                { key: 'BRANDS', label: 'Brands & Campaigns' }
            ].map(({ key, label }) => {
                const s = bySrc[key] || {};
                const paid = Number(s.paidInr || 0);
                const pend = Number(s.pendingInr || 0);
                return `
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;padding:10px 12px;border:1px solid rgba(139,26,26,0.16);border-radius:10px;background:#fffdf9;color:#4a2c2a;">
                        <span style="font-weight:600;">${escapeHtml(label)} <small style="color:#6b4440;font-weight:500;">(${Number(s.count || 0)} deals)</small></span>
                        <strong style="color:#8b1a1a;white-space:nowrap;">₹${paid.toLocaleString('en-IN')} <small style="color:#6b4440;font-weight:500;">/ ₹${pend.toLocaleString('en-IN')} pending</small></strong>
                    </div>
                `;
            }).join('');

            showInWorkspace(`
                <div class="ew-bridge-head">
                    <div><h3>Career &amp; Portfolio Analytics</h3><span class="ew-bridge-sub">Audition conversion funnel, verified earnings &amp; 6-month activity insights</span></div>
                    <button type="button" id="ct-export-csv" class="ew-btn ew-btn-primary ew-btn-sm">Export Career Report (.csv)</button>
                </div>
                <div class="ew-inv-summary-strip" style="margin-top:12px;">
                    <div class="ew-inv-stat"><div class="ew-inv-stat-val">${pct}%</div><div class="ew-inv-stat-lbl">Profile Readiness</div></div>
                    <div class="ew-inv-stat"><div class="ew-inv-stat-val">${conv}%</div><div class="ew-inv-stat-lbl">Shortlist Rate (${totalShortlisted}/${combinedApps})</div></div>
                    <div class="ew-inv-stat"><div class="ew-inv-stat-val">${totalInvites}</div><div class="ew-inv-stat-lbl">Invitations Received</div></div>
                    <div class="ew-inv-stat"><div class="ew-inv-stat-val">₹${totalPaidInr.toLocaleString('en-IN')}</div><div class="ew-inv-stat-lbl">Earnings Paid (${reviews.length ? `${avgRating}★` : `${storagePct}% Reels`})</div></div>
                </div>
                <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(270px,1fr));gap:14px;margin-top:14px;">
                    <div class="ew-panel" style="padding:16px;background:rgba(255,250,242,0.92);border:1px solid rgba(139,26,26,0.18);border-radius:14px;">
                        <strong style="display:block;margin-bottom:10px;color:#8b1a1a;">6-Month Application &amp; Invite Velocity</strong>
                        <div style="display:flex;gap:8px;align-items:flex-end;padding-top:6px;">${barsHtml}</div>
                    </div>
                    <div class="ew-panel" style="padding:16px;background:rgba(255,250,242,0.92);border:1px solid rgba(139,26,26,0.18);border-radius:14px;">
                        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-bottom:10px;">
                            <strong style="color:#8b1a1a;">Earnings by Workstream</strong>
                            <span class="ew-badge neutral">Contracted: ₹${totalContractedInr.toLocaleString('en-IN')}</span>
                        </div>
                        <div style="display:flex;flex-direction:column;gap:8px;">${srcRows}</div>
                        <p class="ew-app-meta" style="margin-top:10px;color:#6b4440;">Pending escrow/balance: <strong style="color:#8b1a1a;">₹${pendingInr.toLocaleString('en-IN')}</strong> • Avg review rating: <strong style="color:#8b1a1a;">${avgRating}${reviews.length ? ` (${reviews.length})` : ''}</strong></p>
                    </div>
                </div>
                <p class="ew-app-meta" style="margin-top:10px;">Tip: ${pct < 100 ? 'Complete all 6 core profile sections (photo, phone, city, bio, category, name) to boost casting shortlist ranking.' : 'Your profile is 100% complete! Keep uploading fresh audition clips to stay top-ranked.'}</p>
            `);

            $('#ct-export-csv')?.addEventListener('click', () => {
                const csvCell = (val) => {
                    const s = String(val ?? '').replace(/\r?\n/g, ' ');
                    const safe = /^[=+\-@\t\r]/.test(s) ? `'${s}` : s;
                    return `"${safe.replace(/"/g, '""')}"`;
                };
                const rows = [
                    ['Section', 'Metric / Item', 'Details', 'Amount / Value', 'Status / Date'],
                    ['Summary', 'Professional', u.fullName || 'Professional', u.professionalCategory || '', passportId],
                    ['Summary', 'Plan & Readiness', lim.planName, `${pct}%`, `Videos ${state.videos.length}/${lim.videoLimit}`],
                    ['Funnel', 'Applications & Shortlists', `${combinedApps} total (${state.applications.length} casting, ${evApps.length} event)`, `${conv}% shortlist`, `${totalInvites} invites`],
                    ['Earnings', 'Total Paid / Contracted', `Pending ₹${pendingInr.toLocaleString('en-IN')}`, `₹${totalPaidInr.toLocaleString('en-IN')}`, `Contracted ₹${totalContractedInr.toLocaleString('en-IN')}`],
                    ...state.applications.map((a) => ['Casting Application', a.projectTitle || a.title || a.roleName || 'Casting Project', a.company || a.location || '', a.compensation || '', `${a.status || ''} ${a.appliedAt || ''}`.trim()]),
                    ...evApps.map((a) => ['Event Application', a.eventTitle || a.title || 'Event', a.roleName || a.city || '', '', `${a.status || ''} ${a.appliedAt || ''}`.trim()]),
                    ...(state.myPayments?.payments || []).map((p) => ['Payment', p.title || p.projectTitle || p.source || 'Deal', p.counterparty || p.payerName || '', Number(p.paidAmountInr ?? p.amountInr ?? 0), `${p.status || ''} ${p.paymentDate || p.paymentDateTime || ''}`.trim()])
                ];
                const csv = '\uFEFF' + rows.map((r) => r.map(csvCell).join(',')).join('\r\n');
                const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
                const url = URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = url;
                a.download = `${passportId}-Career-Report.csv`;
                document.body.appendChild(a);
                a.click();
                a.remove();
                setTimeout(() => URL.revokeObjectURL(url), 1000);
                showToast('Career Analytics Report (.csv) downloaded!');
            });
        });

        $('#ct-open-practice')?.addEventListener('click', () => {
            const cur = getAuditionPracticeUsage();
            const prompts = {
                drama: 'SCENE (INT. TRAIN STATION - NIGHT): "You said you would wait until the last train left. Why are you still holding that ticket?" — Deliver with restrained emotion, pause 2 seconds before the final line.',
                commercial: 'BRAND SPOT (30 SEC): "Every morning starts with a choice—choose clarity, choose confidence." — Smile naturally on camera, keep energy warm and conversational.',
                voice: 'VOICE-OVER TRAILER (20 SEC): "In a city that never sleeps, one voice dared to rewrite the rules." — Deep, steady pacing with clear consonant articulation.'
            };
            showInWorkspace(`
                <div class="ew-bridge-head">
                    <div><h3>AI Audition Practice &amp; Self-Tape Studio</h3><span class="ew-bridge-sub">Monthly Quota: ${cur.used} / ${cur.limit} sessions used (${lim.tier === 'PRO' ? 'Pro Unlimited' : '5/mo included'})</span></div>
                    <span id="aipr-timer" class="ew-meta-note">60s Ready</span>
                </div>
                <div class="ew-toolbar" style="margin-top:12px;">
                    <select id="aipr-genre" class="ew-select">
                        <option value="drama">Drama Monologue</option>
                        <option value="commercial">Commercial Brand Pitch</option>
                        <option value="voice">Voice-Over Trailer</option>
                    </select>
                    <button type="button" id="aipr-cam-btn" class="ew-btn ew-btn-outline ew-btn-sm">Reconnect Camera</button>
                    <button type="button" id="aipr-start" class="ew-btn ew-btn-primary ew-btn-sm">Start 60s Rehearsal / Record</button>
                    <button type="button" id="aipr-stop" class="ew-btn ew-btn-outline ew-btn-sm" hidden>Stop &amp; Analyze</button>
                </div>
                <div id="aipr-script" class="ew-panel" style="background:#f9ebe0;border:1px solid rgba(139,26,26,0.22);border-left:4px solid #b91c1c;color:#4a2c2a;margin-top:10px;padding:14px;font-weight:500;">${escapeHtml(prompts.drama)}</div>
                <div id="aipr-video-wrap" style="margin-top:12px;display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:12px;">
                    <div class="ew-panel" style="padding:10px;background:#0f1014;color:#fff;">
                        <small id="aipr-cam-status" style="display:block;margin-bottom:6px;color:#cbd5e1;">Opening live camera preview...</small>
                        <video id="aipr-live-video" autoplay muted playsinline style="width:100%;border-radius:10px;background:#111;max-height:240px;object-fit:cover;"></video>
                    </div>
                    <div id="aipr-playback-box" class="ew-panel" style="padding:10px;background:#0f1014;color:#fff;" hidden>
                        <small style="display:block;margin-bottom:6px;color:#cbd5e1;">Recorded Self-Tape Playback</small>
                        <video id="aipr-play-video" controls style="width:100%;border-radius:10px;background:#111;max-height:240px;object-fit:cover;"></video>
                        <a id="aipr-dl" class="ew-btn ew-btn-outline ew-btn-sm" style="margin-top:8px;display:inline-flex;" download="self-tape.webm">Download Self-Tape</a>
                    </div>
                </div>
                <div id="aipr-ai-report" style="margin-top:14px;" hidden></div>
            `);
            $('#aipr-genre')?.addEventListener('change', (e) => {
                $('#aipr-script').textContent = prompts[e.target.value] || prompts.drama;
            });

            const openCamera = async () => {
                const statusEl = $('#aipr-cam-status');
                if (!navigator.mediaDevices?.getUserMedia) {
                    if (statusEl) statusEl.textContent = 'Camera API unavailable — script rehearsal & AI pacing timer ready.';
                    return;
                }
                try {
                    if (window._ewSelfTapeStream) window._ewSelfTapeStream.getTracks().forEach((t) => t.stop());
                    window._ewSelfTapeStream = await navigator.mediaDevices.getUserMedia({ video: true, audio: true });
                    const liveVid = $('#aipr-live-video');
                    if (liveVid) liveVid.srcObject = window._ewSelfTapeStream;
                    if (statusEl) statusEl.textContent = 'Live Camera & Mic Active';
                } catch {
                    if (statusEl) statusEl.textContent = 'Camera/mic permission denied — enable browser permission or run timed rehearsal.';
                }
            };
            openCamera();
            $('#aipr-cam-btn')?.addEventListener('click', openCamera);

            let recorder = null;
            let chunks = [];
            let audioCtx = null;
            let meterTimer = null;
            let sampleStats = { frames: 0, vocalActive: 0, peakRms: 0, avgLumaSum: 0, lumaSamples: 0, durationSec: 0 };

            const startTelemetry = () => {
                sampleStats = { frames: 0, vocalActive: 0, peakRms: 0, avgLumaSum: 0, lumaSamples: 0, durationSec: 0 };
                const startMs = Date.now();
                let analyser = null;
                let dataArr = null;
                try {
                    if (window._ewSelfTapeStream && (window.AudioContext || window.webkitAudioContext)) {
                        const AC = window.AudioContext || window.webkitAudioContext;
                        audioCtx = new AC();
                        const src = audioCtx.createMediaStreamSource(window._ewSelfTapeStream);
                        analyser = audioCtx.createAnalyser();
                        analyser.fftSize = 512;
                        src.connect(analyser);
                        dataArr = new Uint8Array(analyser.fftSize);
                    }
                } catch {}
                const probeCanvas = document.createElement('canvas');
                probeCanvas.width = 64;
                probeCanvas.height = 48;
                const probeCtx = probeCanvas.getContext('2d');

                meterTimer = setInterval(() => {
                    sampleStats.durationSec = Math.max(1, Math.round((Date.now() - startMs) / 1000));
                    if (analyser && dataArr) {
                        analyser.getByteTimeDomainData(dataArr);
                        let sumSq = 0;
                        for (let i = 0; i < dataArr.length; i += 1) {
                            const v = (dataArr[i] - 128) / 128;
                            sumSq += v * v;
                        }
                        const rms = Math.sqrt(sumSq / dataArr.length);
                        sampleStats.frames += 1;
                        if (rms > 0.025) sampleStats.vocalActive += 1;
                        if (rms > sampleStats.peakRms) sampleStats.peakRms = rms;
                    }
                    const vid = $('#aipr-live-video');
                    if (probeCtx && vid && vid.readyState >= 2) {
                        try {
                            probeCtx.drawImage(vid, 0, 0, 64, 48);
                            const px = probeCtx.getImageData(0, 0, 64, 48).data;
                            let luma = 0;
                            for (let i = 0; i < px.length; i += 16) {
                                luma += 0.299 * px[i] + 0.587 * px[i + 1] + 0.114 * px[i + 2];
                            }
                            sampleStats.avgLumaSum += luma / (px.length / 16);
                            sampleStats.lumaSamples += 1;
                        } catch {}
                    }
                }, 250);
            };

            const renderAiAnalysis = () => {
                const genre = $('#aipr-genre')?.value || 'drama';
                const dur = Math.max(1, sampleStats.durationSec);
                const speechRatio = sampleStats.frames ? Math.round((sampleStats.vocalActive / sampleStats.frames) * 100) : 65;
                const pauseRatio = Math.max(0, 100 - speechRatio);
                const avgLuma = sampleStats.lumaSamples ? Math.round(sampleStats.avgLumaSum / sampleStats.lumaSamples) : 118;
                const lightingOk = avgLuma >= 65 && avgLuma <= 215;
                const voiceScore = sampleStats.frames ? Math.min(98, Math.max(68, Math.round(70 + sampleStats.peakRms * 120))) : 82;
                const pacingScore = genre === 'drama'
                    ? (pauseRatio >= 18 && pauseRatio <= 48 ? 92 : 78)
                    : (speechRatio >= 55 ? 90 : 76);
                const framingScore = lightingOk ? 91 : 74;
                const overall = Math.round((voiceScore + pacingScore + framingScore) / 3);
                const coaching = genre === 'drama'
                    ? (pauseRatio < 18 ? 'Add a 2-second beat before the final line to let the emotional subtext land.' : 'Strong dramatic pacing and controlled pause before your closing delivery.')
                    : genre === 'commercial'
                        ? 'Keep eye-line locked on the lens with upbeat vocal energy throughout the 30s spot.'
                        : 'Maintain steady mic distance and crisp consonant endings for trailer impact.';
                const lightingTip = lightingOk
                    ? 'Balanced key lighting and clear subject separation.'
                    : (avgLuma < 65 ? 'Frame appears slightly underlit—face a window or soft front light.' : 'Frame is slightly overexposed—reduce direct backlight.');

                const rep = $('#aipr-ai-report');
                if (!rep) return;
                rep.hidden = false;
                rep.innerHTML = `
                    <div class="ew-panel" style="background:rgba(255,250,242,0.95);border:1px solid rgba(139,26,26,0.22);border-left:4px solid #b91c1c;color:#4a2c2a;padding:16px;">
                        <div class="ew-bridge-head">
                            <div><h3>AI Self-Tape Analysis</h3><span class="ew-bridge-sub">Analyzed ${dur}s take (${escapeHtml(genre.toUpperCase())})</span></div>
                            <span class="ew-badge shortlisted">Overall Score: ${overall} / 100</span>
                        </div>
                        <div class="ew-inv-summary-strip" style="margin-top:12px;">
                            <div class="ew-inv-stat"><div class="ew-inv-stat-val">${voiceScore}%</div><div class="ew-inv-stat-lbl">Vocal Clarity &amp; Presence</div></div>
                            <div class="ew-inv-stat"><div class="ew-inv-stat-val">${pacingScore}%</div><div class="ew-inv-stat-lbl">Pacing (${speechRatio}% speech / ${pauseRatio}% pause)</div></div>
                            <div class="ew-inv-stat"><div class="ew-inv-stat-val">${framingScore}%</div><div class="ew-inv-stat-lbl">Camera &amp; Lighting</div></div>
                            <div class="ew-inv-stat"><div class="ew-inv-stat-val">${dur}s</div><div class="ew-inv-stat-lbl">Take Duration</div></div>
                        </div>
                        <p class="ew-app-meta" style="margin-top:10px;"><strong>Director AI Notes:</strong> ${escapeHtml(coaching)} ${escapeHtml(lightingTip)}</p>
                    </div>
                `;
            };

            const stopAll = (showReport = true) => {
                clearInterval(window._ewPracticeTimer);
                clearInterval(meterTimer);
                if (audioCtx) { try { audioCtx.close(); } catch {} audioCtx = null; }
                if (recorder && recorder.state === 'recording') recorder.stop();
                const stopBtn = $('#aipr-stop');
                if (stopBtn) stopBtn.hidden = true;
                if (showReport) renderAiAnalysis();
            };

            $('#aipr-stop')?.addEventListener('click', () => {
                stopAll(true);
                if ($('#aipr-timer')) $('#aipr-timer').textContent = 'Analyzed ✓';
            });

            $('#aipr-start')?.addEventListener('click', () => {
                const latest = getAuditionPracticeUsage();
                if (latest.used >= latest.limit) {
                    showToast(lim.tier === 'PRO'
                        ? `Monthly ${latest.limit}/${latest.limit} AI Audition Practice quota reached.`
                        : `Monthly ${latest.limit}/${latest.limit} AI Audition Practice quota reached. Upgrade to Pro Elite for 20 sessions/month.`);
                    return;
                }
                localStorage.setItem(latest.storeKey, String(latest.used + 1));
                const rep = $('#aipr-ai-report');
                if (rep) rep.hidden = true;
                startTelemetry();
                if (window._ewSelfTapeStream && window.MediaRecorder) {
                    chunks = [];
                    recorder = new MediaRecorder(window._ewSelfTapeStream);
                    recorder.ondataavailable = (ev) => { if (ev.data.size) chunks.push(ev.data); };
                    recorder.onstop = () => {
                        const blob = new Blob(chunks, { type: 'video/webm' });
                        const url = URL.createObjectURL(blob);
                        $('#aipr-play-video').src = url;
                        $('#aipr-dl').href = url;
                        $('#aipr-playback-box').hidden = false;
                    };
                    recorder.start();
                }
                $('#aipr-stop').hidden = false;
                let sec = 60;
                $('#aipr-timer').textContent = `${sec}s Live`;
                clearInterval(window._ewPracticeTimer);
                window._ewPracticeTimer = setInterval(() => {
                    sec -= 1;
                    const tEl = $('#aipr-timer');
                    if (!tEl || sec <= 0) {
                        stopAll(true);
                        if (tEl) tEl.textContent = 'Analyzed ✓';
                        return;
                    }
                    tEl.textContent = `${sec}s Live`;
                }, 1000);
                showToast('Self-tape recording & AI analysis started!');
            });
        });

        $('#ct-open-passport')?.addEventListener('click', () => {
            const fullName = u.fullName || 'Professional';
            const category = u.professionalCategory || 'Talent';
            const city = u.city || 'India';
            const exp = u.experienceCategory || 'Active';
            const issuedDate = new Date().toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
            const summaryText = `ENTERTAINMENT WORLD DIGITAL PASSPORT\nPassport ID: ${passportId}\nName: ${fullName}\nCategory: ${category}\nCity: ${city}\nMembership: ${lim.planName}\nStatus: Verified Platform Member`;

            const drawRoundRect = (ctx, x, y, w, h, r) => {
                ctx.beginPath();
                ctx.moveTo(x + r, y);
                ctx.arcTo(x + w, y, x + w, y + h, r);
                ctx.arcTo(x + w, y + h, x, y + h, r);
                ctx.arcTo(x, y + h, x, y, r);
                ctx.arcTo(x, y, x + w, y, r);
                ctx.closePath();
            };

            const loadPhoto = (url) => new Promise((resolve) => {
                if (!url) return resolve(null);
                const img = new Image();
                img.crossOrigin = 'anonymous';
                img.onload = () => resolve(img);
                img.onerror = () => resolve(null);
                img.src = url;
            });

            const renderPassportCardCanvas = async (canvas) => {
                const W = 1000;
                const H = 620;
                canvas.width = W;
                canvas.height = H;
                const ctx = canvas.getContext('2d');

                // Card base
                drawRoundRect(ctx, 0, 0, W, H, 28);
                ctx.clip();

                const bgGrad = ctx.createLinearGradient(0, 0, W, H);
                bgGrad.addColorStop(0, '#14111c');
                bgGrad.addColorStop(0.55, '#1d1726');
                bgGrad.addColorStop(1, '#261420');
                ctx.fillStyle = bgGrad;
                ctx.fillRect(0, 0, W, H);

                // Subtle decorative glow
                const glow = ctx.createRadialGradient(840, 120, 20, 840, 120, 320);
                glow.addColorStop(0, 'rgba(225, 29, 72, 0.25)');
                glow.addColorStop(1, 'rgba(225, 29, 72, 0)');
                ctx.fillStyle = glow;
                ctx.fillRect(0, 0, W, H);

                // Top header band
                const hdrGrad = ctx.createLinearGradient(0, 0, W, 0);
                hdrGrad.addColorStop(0, '#9f1239');
                hdrGrad.addColorStop(0.6, '#be123c');
                hdrGrad.addColorStop(1, '#7f1d1d');
                ctx.fillStyle = hdrGrad;
                ctx.fillRect(0, 0, W, 110);

                // Gold accent line under header
                ctx.fillStyle = '#e5a93c';
                ctx.fillRect(0, 110, W, 4);

                // Brand mark
                drawRoundRect(ctx, 40, 26, 56, 56, 14);
                ctx.fillStyle = '#14111c';
                ctx.fill();
                ctx.fillStyle = '#fbbf24';
                ctx.font = '800 24px "Segoe UI", Arial, sans-serif';
                ctx.textAlign = 'center';
                ctx.textBaseline = 'middle';
                ctx.fillText('EW', 68, 55);

                // Header title
                ctx.textAlign = 'left';
                ctx.textBaseline = 'alphabetic';
                ctx.fillStyle = '#ffffff';
                ctx.font = '800 24px "Segoe UI", Arial, sans-serif';
                ctx.fillText('ENTERTAINMENT WORLD', 114, 52);
                ctx.fillStyle = '#fde68a';
                ctx.font = '600 13px "Segoe UI", Arial, sans-serif';
                ctx.fillText('OFFICIAL DIGITAL PASSPORT  •  INDUSTRY CREDENTIAL', 114, 77);

                // Verified pill
                drawRoundRect(ctx, W - 210, 33, 170, 42, 21);
                ctx.fillStyle = 'rgba(16, 185, 129, 0.2)';
                ctx.fill();
                ctx.lineWidth = 1.5;
                ctx.strokeStyle = '#34d399';
                ctx.stroke();
                ctx.fillStyle = '#6ee7b7';
                ctx.font = '700 14px "Segoe UI", Arial, sans-serif';
                ctx.textAlign = 'center';
                ctx.textBaseline = 'middle';
                ctx.fillText('✓ VERIFIED ID', W - 125, 54);

                // Left photo panel
                const px = 44, py = 152, pw = 230, ph = 270;
                drawRoundRect(ctx, px, py, pw, ph, 20);
                ctx.fillStyle = '#252033';
                ctx.fill();
                ctx.lineWidth = 2;
                ctx.strokeStyle = 'rgba(229, 169, 60, 0.55)';
                ctx.stroke();

                const photo = await loadPhoto(u.profilePhotoUrl);
                if (photo) {
                    ctx.save();
                    drawRoundRect(ctx, px + 6, py + 6, pw - 12, ph - 12, 16);
                    ctx.clip();
                    const scale = Math.max((pw - 12) / photo.width, (ph - 12) / photo.height);
                    const dw = photo.width * scale;
                    const dh = photo.height * scale;
                    ctx.drawImage(photo, px + 6 + (pw - 12 - dw) / 2, py + 6 + (ph - 12 - dh) / 2, dw, dh);
                    ctx.restore();
                } else {
                    const initials = fullName.split(/\s+/).filter(Boolean).slice(0, 2).map((s) => s[0].toUpperCase()).join('') || 'EW';
                    ctx.fillStyle = '#e5a93c';
                    ctx.font = '800 72px "Segoe UI", Arial, sans-serif';
                    ctx.textAlign = 'center';
                    ctx.textBaseline = 'middle';
                    ctx.fillText(initials, px + pw / 2, py + ph / 2);
                }

                // Passport ID badge under photo
                drawRoundRect(ctx, px, py + ph + 18, pw, 48, 12);
                ctx.fillStyle = 'rgba(255,255,255,0.06)';
                ctx.fill();
                ctx.strokeStyle = 'rgba(255,255,255,0.16)';
                ctx.lineWidth = 1;
                ctx.stroke();
                ctx.fillStyle = '#e5a93c';
                ctx.font = '700 18px "Consolas", "Courier New", monospace';
                ctx.textAlign = 'center';
                ctx.textBaseline = 'middle';
                ctx.fillText(passportId, px + pw / 2, py + ph + 42);

                // Right details section
                const rx = 314;
                ctx.textAlign = 'left';
                ctx.textBaseline = 'alphabetic';
                ctx.fillStyle = '#9ca3af';
                ctx.font = '700 13px "Segoe UI", Arial, sans-serif';
                ctx.fillText('CARDHOLDER NAME', rx, 174);

                ctx.fillStyle = '#ffffff';
                ctx.font = '800 36px "Segoe UI", Arial, sans-serif';
                ctx.fillText(fullName.slice(0, 28), rx, 214);

                // Category pill
                ctx.font = '700 16px "Segoe UI", Arial, sans-serif';
                const catText = category.toUpperCase();
                const catW = Math.min(420, Math.max(160, ctx.measureText(catText).width + 36));
                drawRoundRect(ctx, rx, 234, catW, 34, 17);
                ctx.fillStyle = 'rgba(225, 29, 72, 0.25)';
                ctx.fill();
                ctx.strokeStyle = '#fb7185';
                ctx.lineWidth = 1;
                ctx.stroke();
                ctx.fillStyle = '#fda4af';
                ctx.textBaseline = 'middle';
                ctx.fillText(catText, rx + 18, 251);

                // Metadata grid
                const drawField = (label, value, x, y) => {
                    ctx.textBaseline = 'alphabetic';
                    ctx.fillStyle = '#9ca3af';
                    ctx.font = '700 12px "Segoe UI", Arial, sans-serif';
                    ctx.fillText(label, x, y);
                    ctx.fillStyle = '#f3f4f6';
                    ctx.font = '700 20px "Segoe UI", Arial, sans-serif';
                    ctx.fillText(String(value).slice(0, 22), x, y + 26);
                };

                drawField('CITY / BASE', city, rx, 316);
                drawField('MEMBERSHIP TIER', lim.planName, rx + 320, 316);
                drawField('EXPERIENCE', exp, rx, 392);
                drawField('CREDENTIAL STATUS', 'Verified Member', rx + 320, 392);
                drawField('ISSUED ON', issuedDate, rx, 468);

                // Bottom security strip
                ctx.fillStyle = 'rgba(0, 0, 0, 0.35)';
                ctx.fillRect(0, H - 78, W, 78);
                ctx.fillStyle = 'rgba(229, 169, 60, 0.35)';
                ctx.fillRect(0, H - 78, W, 1);

                // Stylized barcode on bottom-left
                let bx = 44;
                const seed = passportId + fullName;
                for (let i = 0; i < 42; i++) {
                    const code = seed.charCodeAt(i % seed.length);
                    const bw = (code % 3) + 2;
                    ctx.fillStyle = i % 5 === 0 ? '#e5a93c' : 'rgba(255,255,255,0.75)';
                    ctx.fillRect(bx, H - 58, bw, 36);
                    bx += bw + ((code % 2) + 2);
                }

                ctx.textAlign = 'right';
                ctx.textBaseline = 'middle';
                ctx.fillStyle = '#d1d5db';
                ctx.font = '600 13px "Segoe UI", Arial, sans-serif';
                ctx.fillText('Valid for Casting Directors, Brands & Event Organizers • entertainmentworld.in', W - 40, H - 39);
            };

            showInWorkspace(`
                <div class="ew-bridge-head">
                    <div><h3>Enhanced Digital Passport</h3><span class="ew-bridge-sub">Official ID Card credential for Casting Directors, Brands &amp; Event Organizers</span></div>
                    <span class="ew-badge shortlisted">VERIFIED • ${escapeHtml(passportId)}</span>
                </div>
                <div style="margin-top:14px;display:flex;justify-content:center;">
                    <canvas id="dp-id-canvas" style="width:100%;max-width:560px;height:auto;border-radius:16px;box-shadow:0 12px 30px rgba(0,0,0,0.22);"></canvas>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:14px;">
                    <button type="button" id="dp-download" class="ew-btn ew-btn-primary ew-btn-sm">Download ID Card (PNG)</button>
                    <button type="button" id="dp-copy" class="ew-btn ew-btn-outline ew-btn-sm">Copy Passport Credential</button>
                </div>
            `);

            const canvasEl = $('#dp-id-canvas');
            if (canvasEl) {
                renderPassportCardCanvas(canvasEl);
            }

            $('#dp-copy')?.addEventListener('click', () => {
                navigator.clipboard?.writeText(summaryText).then(() => showToast('Digital Passport copied!')).catch(() => showToast('Passport ready'));
            });
            $('#dp-download')?.addEventListener('click', async () => {
                const exportCanvas = document.createElement('canvas');
                await renderPassportCardCanvas(exportCanvas);
                try {
                    const url = exportCanvas.toDataURL('image/png');
                    const a = document.createElement('a');
                    a.href = url;
                    a.download = `${passportId}-ID-Card.png`;
                    document.body.appendChild(a);
                    a.click();
                    a.remove();
                    showToast('Digital Passport ID Card downloaded!');
                } catch (_) {
                    showToast('Could not export ID Card image.');
                }
            });
        });

        const renderResumeStudio = (shouldScroll = true) => {
            const d = collectResumeCareerData();
            const safeAttr = (v) => escapeHtml(v || '');
            showInWorkspace(`
                <div class="ew-resume-studio-bar">
                    <div>
                        <h3 style="margin:0;">Executive Industry Resume &amp; Comp Card Studio</h3>
                        <span class="ew-bridge-sub">Print-ready A4 talent résumé auto-populated with your verified credits, physical composite &amp; Digital Passport</span>
                    </div>
                    <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
                        <div class="ew-resume-tpl-switch" role="group" aria-label="Resume layout template">
                            <button type="button" class="ew-resume-tpl-btn ${d.template === 'editorial' ? 'active' : ''}" data-resume-tpl="editorial">Classic Editorial</button>
                            <button type="button" class="ew-resume-tpl-btn ${d.template === 'noir' ? 'active' : ''}" data-resume-tpl="noir">Executive Noir</button>
                            <button type="button" class="ew-resume-tpl-btn ${d.template === 'minimal' ? 'active' : ''}" data-resume-tpl="minimal">Modern Studio</button>
                        </div>
                        <button type="button" id="ct-toggle-resume-editor" class="ew-btn ew-btn-outline ew-btn-sm">✏️ Customize Details</button>
                        <button type="button" id="ct-copy-resume" class="ew-btn ew-btn-outline ew-btn-sm">📋 Copy Summary</button>
                        <button type="button" id="ct-download-resume" class="ew-btn ew-btn-outline ew-btn-sm">⬇ Download HTML</button>
                        <button type="button" id="ct-print-resume" class="ew-btn ew-btn-primary ew-btn-sm">🖨 Print / Save PDF</button>
                    </div>
                </div>

                <form id="ct-resume-editor-panel" class="ew-resume-editor-panel" hidden>
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:10px;">
                        <strong style="color:#fde68a;">Customize Resume Craft &amp; Comp Card Specifications</strong>
                        <span class="ew-meta-note">Syncs with My Profile &amp; saves instantly for A4 export</span>
                    </div>
                    <div class="ew-form-grid">
                        <div class="ew-field">
                            <label for="cr-headline">Executive Billing Headline</label>
                            <input id="cr-headline" class="ew-input" type="text" value="${safeAttr(d.craft.headline || d.headline)}" placeholder="e.g., Lead Screen Actor • Action &amp; Commercials">
                        </div>
                        <div class="ew-field">
                            <label for="cr-agency">Representation / Agency</label>
                            <input id="cr-agency" class="ew-input" type="text" value="${safeAttr(d.craft.agency || '')}" placeholder="e.g., Independent or Agency Name">
                        </div>
                        <div class="ew-field">
                            <label for="cr-union">Union / Guild Affiliation</label>
                            <input id="cr-union" class="ew-input" type="text" value="${safeAttr(d.craft.unionId || '')}" placeholder="e.g., CINTAA Member #12345">
                        </div>
                        <div class="ew-field">
                            <label for="cr-languages">Languages (comma-separated)</label>
                            <input id="cr-languages" class="ew-input" type="text" value="${safeAttr(d.languages.join(', '))}" placeholder="Hindi, English, Telugu">
                        </div>
                        <div class="ew-field">
                            <label for="cr-height">Height</label>
                            <input id="cr-height" class="ew-input" type="text" value="${safeAttr(d.height)}" placeholder="5 ft 10 in (178 cm)">
                        </div>
                        <div class="ew-field">
                            <label for="cr-weight">Weight</label>
                            <input id="cr-weight" class="ew-input" type="text" value="${safeAttr(d.weight)}" placeholder="68 kg">
                        </div>
                        <div class="ew-field">
                            <label for="cr-eyes">Eye Color</label>
                            <input id="cr-eyes" class="ew-input" type="text" value="${safeAttr(d.eyeColor)}" placeholder="Dark Brown">
                        </div>
                        <div class="ew-field">
                            <label for="cr-hair">Hair Color</label>
                            <input id="cr-hair" class="ew-input" type="text" value="${safeAttr(d.hairColor)}" placeholder="Black">
                        </div>
                        <div class="ew-field">
                            <label for="cr-complexion">Complexion / Look</label>
                            <input id="cr-complexion" class="ew-input" type="text" value="${safeAttr(d.complexion)}" placeholder="Wheatish / Warm">
                        </div>
                        <div class="ew-field">
                            <label for="cr-showreel">External Showreel URL</label>
                            <input id="cr-showreel" class="ew-input" type="url" value="${safeAttr(d.showreelUrl)}" placeholder="https://vimeo.com/...">
                        </div>
                        <div class="ew-field full">
                            <label for="cr-skills">Special Skills &amp; Craft (comma-separated)</label>
                            <input id="cr-skills" class="ew-input" type="text" value="${safeAttr(d.skills.join(', '))}" placeholder="Method Acting, Horse Riding, Classical Dance, Dubbing, Martial Arts">
                        </div>
                        <div class="ew-field full">
                            <label for="cr-training">Training, Conservatory &amp; Workshops</label>
                            <input id="cr-training" class="ew-input" type="text" value="${safeAttr(d.training)}" placeholder="e.g., FTII Acting Conservatory, NSD Theatre Workshop">
                        </div>
                        <div class="ew-field full">
                            <label for="cr-awards">Honors, Awards &amp; Career Highlights (comma-separated)</label>
                            <input id="cr-awards" class="ew-input" type="text" value="${safeAttr(d.awards.join(', '))}" placeholder="e.g., Best Debut Nominee 2025, National Ad Campaign Lead">
                        </div>
                        <div class="ew-field full" style="flex-direction:row;justify-content:flex-end;gap:8px;">
                            <button type="button" id="ct-cancel-resume-editor" class="ew-btn ew-btn-outline ew-btn-sm">Close</button>
                            <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">Save &amp; Update Resume</button>
                        </div>
                    </div>
                </form>

                <div class="ew-resume-paper-frame">
                    ${buildResumePaperMarkup(d)}
                </div>
            `, 'resume', shouldScroll);

            ws.querySelectorAll('[data-resume-tpl]').forEach((tplBtn) => {
                tplBtn.addEventListener('click', () => {
                    saveCraftProfile({ template: tplBtn.dataset.resumeTpl || 'editorial' });
                    renderResumeStudio(false);
                });
            });

            const editorForm = $('#ct-resume-editor-panel');
            $('#ct-toggle-resume-editor')?.addEventListener('click', () => {
                if (editorForm) editorForm.hidden = !editorForm.hidden;
            });
            $('#ct-cancel-resume-editor')?.addEventListener('click', () => {
                if (editorForm) editorForm.hidden = true;
            });
            editorForm?.addEventListener('submit', (e) => {
                e.preventDefault();
                const patch = {
                    headline: $('#cr-headline')?.value.trim() || '',
                    agency: $('#cr-agency')?.value.trim() || '',
                    unionId: $('#cr-union')?.value.trim() || '',
                    languages: $('#cr-languages')?.value.trim() || '',
                    height: $('#cr-height')?.value.trim() || '',
                    weight: $('#cr-weight')?.value.trim() || '',
                    eyeColor: $('#cr-eyes')?.value.trim() || '',
                    hairColor: $('#cr-hair')?.value.trim() || '',
                    complexion: $('#cr-complexion')?.value.trim() || '',
                    showreelUrl: $('#cr-showreel')?.value.trim() || '',
                    skills: $('#cr-skills')?.value.trim() || '',
                    training: $('#cr-training')?.value.trim() || '',
                    awards: $('#cr-awards')?.value.trim() || ''
                };
                saveCraftProfile(patch);
                syncProfileToUi();
                showToast('Resume specifications saved & updated');
                renderResumeStudio(false);
            });

            $('#ct-copy-resume')?.addEventListener('click', () => {
                const cur = collectResumeCareerData();
                const lines = [
                    `${cur.fullName} — ${cur.headline} (${cur.passportId})`,
                    `City: ${cur.city} | Age: ${cur.ageLabel} | Gender: ${cur.gender} | Experience: ${cur.experienceCategory}`,
                    `Representation: ${cur.agency}${cur.unionId ? ` | ${cur.unionId}` : ''}`,
                    cur.languages.length ? `Languages: ${cur.languages.join(', ')}` : '',
                    cur.skills.length ? `Skills: ${cur.skills.join(', ')}` : '',
                    `Contact: ${cur.email} | ${cur.phone} | Availability: ${cur.availabilityLabel}`,
                    '',
                    cur.bio,
                    cur.castingCredits.length ? `\nCasting Credits:\n${cur.castingCredits.map((c) => `- ${c.title} (${c.role} · ${c.studio} · ${c.milestone})`).join('\n')}` : '',
                    cur.brandCredits.length ? `\nBrand Collaborations:\n${cur.brandCredits.map((b) => `- ${b.campaign} — ${b.brand} (${b.status})`).join('\n')}` : '',
                    cur.eventCredits.length ? `\nEvents:\n${cur.eventCredits.map((ev) => `- ${ev.name} (${ev.role} · ${ev.organizer} · ${ev.status})`).join('\n')}` : ''
                ].filter(Boolean).join('\n').trim();
                navigator.clipboard?.writeText(lines).then(() => showToast('Formatted resume copied!')).catch(() => showToast('Could not copy summary.'));
            });

            $('#ct-download-resume')?.addEventListener('click', () => {
                const cur = collectResumeCareerData();
                const html = getStandaloneResumeDocumentHtml(cur);
                const blob = new Blob([html], { type: 'text/html;charset=utf-8;' });
                const url = URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = url;
                a.download = `${cur.passportId}-${String(cur.fullName || 'Talent').replace(/[^a-z0-9]+/gi, '-')}-Resume.html`;
                document.body.appendChild(a);
                a.click();
                a.remove();
                setTimeout(() => URL.revokeObjectURL(url), 1000);
                showToast('HTML Resume downloaded!');
            });

            $('#ct-print-resume')?.addEventListener('click', () => {
                const cur = collectResumeCareerData();
                const win = window.open('', '_blank', 'width=920,height=1040');
                if (!win) {
                    showToast('Popup blocked — use Download HTML or allow popups to print PDF.');
                    return;
                }
                win.document.open();
                win.document.write(getStandaloneResumeDocumentHtml(cur));
                win.document.close();
                win.focus();
                setTimeout(() => { win.print(); }, 280);
            });
        };

        [['ct-open-builder', 'builder'], ['ct-open-analytics', 'analytics'], ['ct-open-practice', 'practice'], ['ct-open-passport', 'passport']].forEach(([btnId, tKey]) => {
            document.getElementById(btnId)?.addEventListener('click', () => {
                if (ws) ws.dataset.activeTool = tKey;
                box.querySelectorAll('[data-ct-card]').forEach((c) => c.classList.toggle('is-active-tool', c.dataset.ctCard === btnId));
            });
        });

        $('#ct-open-resume')?.addEventListener('click', () => renderResumeStudio(true));

        box.querySelectorAll('[data-ct-card]').forEach((card) => {
            card.addEventListener('click', (e) => {
                if (e.target.closest('button')) return;
                document.getElementById(card.dataset.ctCard)?.click();
            });
        });

        if (ws && (!ws.dataset.activeTool || ws.dataset.activeTool === 'resume')) {
            renderResumeStudio(false);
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

    async function refreshProTickets() {
        try {
            const tix = await api('/api/platform/support');
            state.complaints = Array.isArray(tix) ? tix : [];
            renderComplaints();
            window.EWTicketModal?.refreshIfOpen?.();
        } catch (_) {}
    }

    function renderComplaints() {
        const list = $('#complaints-list');
        const badge = $('#support-nav-badge');
        const countLabel = $('#complaints-count-label');
        const openCount = state.complaints.filter((c) => String(c.status || '').toUpperCase() !== 'RESOLVED').length;
        if (badge) badge.textContent = String(openCount);
        if (countLabel) countLabel.textContent = `${state.complaints.length} tickets`;
        if (!list) return;
        const sortedComplaints = [...(state.complaints || [])].sort((a, b) => {
            const diff = tsMillis(b.createdAt) - tsMillis(a.createdAt);
            return diff || (Number(b.id || 0) - Number(a.id || 0));
        });
        list.innerHTML = sortedComplaints.length ? sortedComplaints.map((c) => {
            const code = escapeHtml(c.ticketCode || ('TKT-' + c.id));
            const cat = escapeHtml(c.category || 'GENERAL');
            const pri = escapeHtml(c.priority || 'MEDIUM');
            const st = String(c.status || 'OPEN').toUpperCase();
            return `
            <article class="ew-app-card" data-ticket-id="${c.id}" role="button" tabindex="0" style="cursor:pointer;">
                <div class="ew-app-info">
                    <div class="ew-app-meta">${code} • ${cat} • ${pri}</div>
                    <h3>${escapeHtml(c.subject)}</h3>
                    <div class="ew-app-meta">Submitted ${escapeHtml(formatEventTimestamp(c.createdAt) || 'Recently')}</div>
                    <p class="ew-app-note">${escapeHtml(c.description || '')}</p>
                    ${c.adminResponse ? `<div class="ew-app-meta" style="color:#166534;font-weight:700;">Admin Response: ${escapeHtml(c.adminResponse)}</div>` : ''}
                </div>
                <div style="display:flex;flex-direction:column;align-items:flex-end;gap:8px;">
                    <span class="ew-badge ${st === 'RESOLVED' ? 'shortlisted' : 'audition'}">${escapeHtml(st)}</span>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm">View Details</button>
                </div>
            </article>`;
        }).join('') : '<div class="ew-panel"><p>No support tickets submitted yet.</p></div>';
        list.querySelectorAll('[data-ticket-id]').forEach((card) => {
            const openPopout = () => openSupportTicketPopout(card.dataset.ticketId, {
                isAdmin: false,
                onUpdated: refreshProTickets
            }).catch((err) => showToast(err.message || 'Could not load ticket details.'));
            card.addEventListener('click', openPopout);
            card.addEventListener('keydown', (ev) => {
                if (ev.key === 'Enter' || ev.key === ' ') {
                    ev.preventDefault();
                    openPopout();
                }
            });
        });
    }

    $('#complaint-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const cat = $('#complaint-category').value;
        const pri = $('#complaint-priority').value;
        const subj = $('#complaint-subject').value.trim();
        const desc = $('#complaint-description').value.trim();
        await api('/api/platform/support', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ subject: subj, category: cat, priority: pri, description: desc })
        });
        e.target.reset();
        await refreshProTickets();
        showToast('Support ticket submitted to Super Admin');
    });

    window.addEventListener('ew:ticket-updated', () => {
        refreshProTickets();
    });
    setInterval(() => {
        if (document.visibilityState !== 'visible') return;
        const onSupport = Boolean(document.querySelector('.ew-view[data-view-panel="support"].active'));
        if (onSupport) {
            refreshProTickets();
        } else {
            api('/api/platform/support').then((tix) => {
                state.complaints = Array.isArray(tix) ? tix : [];
                const openCount = state.complaints.filter((c) => String(c.status || '').toUpperCase() !== 'RESOLVED').length;
                const badge = $('#support-nav-badge');
                if (badge) badge.textContent = String(openCount);
                window.EWTicketModal?.refreshIfOpen?.();
            }).catch(() => {});
        }
    }, 12000);

    ['setting-email-alerts', 'setting-audition-reminders', 'setting-public-profile'].forEach((id) => {
        document.getElementById(id)?.addEventListener('change', async () => {
            try {
                const res = await api('/api/professional/settings', {
                    method: 'PUT',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        emailAlerts: Boolean($('#setting-email-alerts')?.checked),
                        auditionReminders: Boolean($('#setting-audition-reminders')?.checked),
                        publicProfile: Boolean($('#setting-public-profile')?.checked)
                    })
                });
                state.user = res;
                showToast(res.actionMessage || 'Preferences saved');
                state.notifications = await api('/api/professional/notifications').catch(() => state.notifications);
                renderNotifications();
            } catch (err) {
                showToast(err.message);
            }
        });
    });

    document.getElementById('btn-send-digest-now')?.addEventListener('click', async () => {
        try {
            const res = await api('/api/professional/settings/send-digest', { method: 'POST' });
            showToast(res.message || 'Opportunity digest checked');
            state.notifications = await api('/api/professional/notifications').catch(() => state.notifications);
            renderNotifications();
        } catch (err) {
            showToast(err.message);
        }
    });

    document.getElementById('btn-check-reminders-now')?.addEventListener('click', async () => {
        try {
            const res = await api('/api/professional/settings/check-reminders', { method: 'POST' });
            showToast(res.message || 'Audition reminders checked');
            state.notifications = await api('/api/professional/notifications').catch(() => state.notifications);
            renderNotifications();
        } catch (err) {
            showToast(err.message);
        }
    });

    // ==================== INITIAL DATA HYDRATION ====================
    async function loadOverview() {
        state.overview = await api('/api/professional/overview');
        renderKpisAndUsage();
    }

    async function loadApplications() {
        state.applications = await api('/api/workflow/professional/applications');
        renderApplicationsLists();
    }

    async function refreshLiveWorkflow() {
        const [ov, apps, frWs, evApps, auds, evs, brs, revs, net] = await Promise.all([
            api('/api/professional/overview'),
            api('/api/workflow/professional/applications').catch(() => state.applications || []),
            api('/api/professionals/workspace/face-requests').catch(() => ({ applications: state.faceRequestApps || [], invites: state.faceRequestInvites || [] })),
            api('/api/professional/events/applications').catch(() => state.eventApplications || []),
            api('/api/professional/audition-invitations').catch(() => state.auditionInvitations || []),
            api('/api/professional/event-invitations').catch(() => state.eventInvitations || []),
            Promise.all([
                api('/api/professional/brand-promotions').catch(() => []),
                api('/api/professional/brand-invitations').catch(() => [])
            ]).then(([pr, hi]) => buildNormalizedBrandInvites([], pr, hi)).catch(() => state.brandInvitations || []),
            api('/api/platform/reviews/my').catch(() => state.myReviews || []),
            api('/api/platform/network').catch(() => state.network)
        ]);
        state.overview = ov;
        state.opportunities = [];
        state.applications = apps;
        state.faceRequestApps = Array.isArray(frWs?.applications) ? frWs.applications : [];
        state.faceRequestInvites = Array.isArray(frWs?.invites) ? frWs.invites : [];
        state.brandApplications = [];
        state.brandDirectHireApps = [];
        state.brandPitches = [];
        state.eventApplications = evApps;
        state.auditionInvitations = auds;
        state.eventInvitations = evs;
        state.brandInvitations = brs;
        state.myReviews = revs;
        state.network = net;
        renderKpisAndUsage();
        renderApplicationsLists();
        updateInvitationBadges();
        renderAuditionInvitations();
        renderEventInvitations();
        renderDirectoryAndNetwork();
        const sharedActorId = new URLSearchParams(window.location.search).get('actorId');
        if (sharedActorId && !state._openedSharedActor) {
            const target = (state.directory || []).find((d) => String(d.id) === String(sharedActorId));
            if (target) {
                state._openedSharedActor = true;
                openPersonModal(target);
            }
        }
        window.EW_PRO_MODULES?.refreshBadges?.();
    }

    async function loadAllData() {
        const [ov, apps, frWs, evApps, auds, evs, brs, wish, dir, net, revs, vids, avail, notifs, anns, tix, subs] = await Promise.all([
            api('/api/professional/overview'),
            api('/api/workflow/professional/applications').catch(() => []),
            api('/api/professionals/workspace/face-requests').catch(() => ({ applications: [], invites: [] })),
            api('/api/professional/events/applications').catch(() => []),
            api('/api/professional/audition-invitations').catch(() => []),
            api('/api/professional/event-invitations').catch(() => []),
            Promise.all([
                api('/api/professional/brand-promotions').catch(() => []),
                api('/api/professional/brand-invitations').catch(() => [])
            ]).then(([pr, hi]) => buildNormalizedBrandInvites([], pr, hi)).catch(() => []),
            api('/api/platform/wishlist').catch(() => []),
            api('/api/platform/directory').catch(() => []),
            api('/api/platform/network').catch(() => ({ connections: [], incomingRequests: [], outgoingRequests: [], discover: [] })),
            api('/api/platform/reviews/my').catch(() => []),
            api('/api/professional/videos').catch(() => []),
            api('/api/professional/availability').catch(() => []),
            api('/api/module-notifications').catch(() => []),
            api('/api/platform/announcements').catch(() => []),
            api('/api/platform/support').catch(() => []),
            api('/api/subscriptions/my', { cache: 'no-store' }).catch(() => ({}))
        ]);

        state.overview = ov;
        if (ov.profile) state.user = ov.profile;
        state.opportunities = [];
        state.applications = apps;
        state.faceRequestApps = Array.isArray(frWs?.applications) ? frWs.applications : [];
        state.faceRequestInvites = Array.isArray(frWs?.invites) ? frWs.invites : [];
        state.brandApplications = [];
        state.brandDirectHireApps = [];
        state.brandPitches = [];
        state.eventApplications = evApps;
        state.auditionInvitations = auds;
        state.eventInvitations = evs;
        state.brandInvitations = brs;
        state.wishlist = wish;
        state.directory = dir;
        state.network = net;
        state.myReviews = revs;
        state.videos = vids;
        state.availabilityDates = avail;
        state.notifications = notifs;
        state.announcements = anns;
        state.complaints = tix;
        state.subData = subs;

        const safeRun = (label, fn) => {
            try { fn(); } catch (err) { console.error(`[pro-dashboard] ${label} failed:`, err); }
        };
        safeRun('syncProfileToUi', () => syncProfileToUi());
        safeRun('loadProfileFollows', () => { bindProfileFollowsControls(); loadProfileFollows(); });
        safeRun('renderPlans', () => renderPlans());
        safeRun('renderKpisAndUsage', () => renderKpisAndUsage());
        safeRun('renderApplicationsLists', () => renderApplicationsLists());
        safeRun('updateInvitationBadges', () => updateInvitationBadges());
        safeRun('renderAuditionInvitations', () => renderAuditionInvitations());
        safeRun('renderEventInvitations', () => renderEventInvitations());
        safeRun('renderWishlist', () => renderWishlist());
        safeRun('renderDirectoryAndNetwork', () => renderDirectoryAndNetwork());
        const sharedActorId = new URLSearchParams(window.location.search).get('actorId');
        if (sharedActorId && !state._openedSharedActor) {
            const target = (state.directory || []).find((d) => String(d.id) === String(sharedActorId));
            if (target) {
                state._openedSharedActor = true;
                openPersonModal(target);
            }
        }
        safeRun('renderAvailabilityCalendar', () => renderAvailabilityCalendar());
        safeRun('renderVideos', () => renderVideos());
        safeRun('renderNotifications', () => renderNotifications());
        safeRun('renderComplaints', () => renderComplaints());
        safeRun('renderCareerTools', () => renderCareerTools());
        safeRun('initMyPaymentsBindings', () => initMyPaymentsBindings());
        loadAllMyPayments().catch(() => {});
        startRealtimeSync();
        window.EW_PRO_MODULES?.refreshBadges?.();
    }

    window.addEventListener('ew:audition-updated', async (e) => {
        if (e?.detail?.source === 'dashboard') return;
        try {
            state.auditionInvitations = await api('/api/professional/audition-invitations');
            updateInvitationBadges();
            renderAuditionInvitations();
            renderApplicationsHistory();
        } catch {
            // ignore
        }
    });

    window.addEventListener('ew:availability-updated', async () => {
        try {
            const [ov, avail] = await Promise.all([
                api('/api/professional/overview').catch(() => null),
                api('/api/professional/availability').catch(() => null)
            ]);
            if (ov?.profile) state.user = ov.profile;
            if (Array.isArray(avail)) {
                state.availabilityDates = avail;
                renderAvailabilityCalendar();
                syncBookingAvailabilityFromCalendar();
            }
        } catch {
            // ignore
        }
    });

    window.addEventListener('ew:subscription-changed', async () => {
        try {
            state.subData = await api('/api/subscriptions/my', { cache: 'no-store' });
            await loadOverview().catch(() => {});
            renderPlans();
            renderKpisAndUsage();
            renderCareerTools();
        } catch {
            // ignore
        }
    });

    window.addEventListener('ew:workflow-updated', async () => {
        try {
            const [ov, apps, auds, evs, campInvs, promoReqs, hireInvs] = await Promise.all([
                api('/api/professional/overview').catch(() => null),
                api('/api/workflow/professional/applications').catch(() => null),
                api('/api/professional/audition-invitations').catch(() => null),
                api('/api/professional/event-invitations').catch(() => null),
                api('/api/professional/campaigns/invitations').catch(() => null),
                api('/api/professional/brand-promotions').catch(() => null),
                api('/api/professional/brand-invitations').catch(() => null)
            ]);
            if (ov) state.overview = ov;
            if (Array.isArray(apps)) state.applications = apps;
            if (Array.isArray(auds)) state.auditionInvitations = auds;
            if (Array.isArray(evs)) state.eventInvitations = evs;
            if (Array.isArray(campInvs) || Array.isArray(promoReqs) || Array.isArray(hireInvs)) {
                state.brandInvitations = buildNormalizedBrandInvites(campInvs || [], promoReqs || [], hireInvs || []);
            }
            renderKpisAndUsage();
            renderApplicationsLists();
            updateInvitationBadges();
            renderAuditionInvitations();
            renderEventInvitations();
        } catch {
            // ignore
        }
    });

    function startRealtimeSync() {
        if (window._ewRealtimeTimer) return;
        let tick = 0;
        let lastNetSig = '';
        let lastChatSig = '';
        let lastAudSig = '';
        let lastAppSig = '';
        let lastInvSig = '';

        async function runSyncCycle(forceActive = false) {
            if (document.hidden || !state.user) return;
            tick += 1;
            try {
                const activePanel = document.querySelector('.ew-view.active')?.dataset?.viewPanel || '';
                const isEditing = ['INPUT', 'TEXTAREA', 'SELECT'].includes(document.activeElement?.tagName || '');
                if (activePanel === 'audition-invitations' || forceActive || tick % 2 === 0) {
                    const auds = await api('/api/professional/audition-invitations').catch(() => null);
                    if (Array.isArray(auds)) {
                        const audSig = auds.map((a) => `${a.id}:${a.status}:${a.applicationStatus || ''}:${a.auditionDate}:${a.auditionTime}:${a.rating || ''}:${a.updatedAt || ''}`).join('|');
                        if (audSig !== lastAudSig) {
                            lastAudSig = audSig;
                            state.auditionInvitations = auds;
                            updateInvitationBadges();
                            renderAuditionInvitations();
                            renderApplicationsHistory();
                        }
                    }
                }
                if (activePanel === 'applications' || activePanel === 'dashboard' || activePanel === 'opportunities' || forceActive || tick % 2 === 0) {
                    const [ov, apps] = await Promise.all([
                        api('/api/professional/overview').catch(() => null),
                        api('/api/workflow/professional/applications').catch(() => null)
                    ]);
                    if (ov) {
                        state.overview = ov;
                        renderKpisAndUsage();
                    }
                    let changed = false;
                    if (Array.isArray(apps)) {
                        const appSig = apps.map((a) => `${a.applicationId}:${a.status}:${a.updatedAt || ''}:${a.completed ? 1 : 0}`).join('|');
                        if (appSig !== lastAppSig) {
                            lastAppSig = appSig;
                            state.applications = apps;
                            changed = true;
                        }
                    }
                    if (changed && (!isEditing || activePanel !== 'applications')) {
                        renderApplicationsLists();
                    }
                }
                if (activePanel === 'event-invitations' || forceActive || tick % 3 === 0) {
                    const [evs, promoReqs, hireInvs] = await Promise.all([
                        api('/api/professional/event-invitations').catch(() => null),
                        api('/api/professional/brand-promotions').catch(() => null),
                        api('/api/professional/brand-invitations').catch(() => null)
                    ]);
                    const evList = Array.isArray(evs) ? evs : (state.eventInvitations || []);
                    const brList = (Array.isArray(promoReqs) || Array.isArray(hireInvs))
                        ? buildNormalizedBrandInvites([], promoReqs || [], hireInvs || [])
                        : (state.brandInvitations || []);
                    const invSig = evList.map((e) => `E${e.id}:${e.status}:${e.counterOfferFee || ''}`).join('|')
                        + '||' + brList.map((b) => `${b._uid}:${b.status}:${b.amount || ''}`).join('|');
                    if (invSig !== lastInvSig) {
                        lastInvSig = invSig;
                        if (Array.isArray(evs)) state.eventInvitations = evs;
                        if (Array.isArray(promoReqs) || Array.isArray(hireInvs)) state.brandInvitations = brList;
                        updateInvitationBadges();
                        renderEventInvitations();
                    }
                }
                if ((activePanel === 'contracts' || activePanel === 'movie-contracts' || activePanel === 'event-contracts' || activePanel === 'applications' || activePanel === 'dashboard') && !isEditing) {
                    if (typeof window.refreshProLiveCastingPanel === 'function') {
                        window.refreshProLiveCastingPanel();
                    }
                    if (activePanel === 'dashboard' || activePanel === 'contracts' || activePanel === 'movie-contracts' || activePanel === 'event-contracts') {
                        loadOverview().catch(() => {});
                    }
                    if (activePanel === 'contracts' || activePanel === 'movie-contracts' || activePanel === 'event-contracts') {
                        window.__ewReloadEventContracts?.();
                        window.__ewReloadBrandContracts?.();
                        window.ewProBrandContracts?.load?.();
                    }
                }
                const payModalOpen = Boolean(!document.getElementById('ew-payment-detail-modal')?.hidden || !document.getElementById('ew-invoice-preview-modal')?.hidden);
                if (activePanel === 'my-payments' && !isEditing && !payModalOpen) {
                    loadAllMyPayments().catch(() => {});
                }
                if (activePanel === 'network' || tick % 3 === 0) {
                    const [net, dir] = await Promise.all([
                        api('/api/platform/network').catch(() => null),
                        api('/api/platform/directory').catch(() => null)
                    ]);
                    if (net && dir) {
                        const sig = `${(net.incomingRequests || []).length}:${(net.outgoingRequests || []).length}:${(net.connections || []).length}:${(net.discover || []).length}`;
                        state.network = net;
                        state.directory = dir;
                        if (sig !== lastNetSig || activePanel === 'network') {
                            lastNetSig = sig;
                            renderDirectoryAndNetwork();
                        }
                    }
                }
                const chatModal = $('#ew-chat-modal');
                if (chatModal && !chatModal.hidden && state.activeChatPerson) {
                    const msgs = await api(`/api/platform/chat/${state.activeChatPerson.id}`).catch(() => null);
                    if (Array.isArray(msgs)) {
                        const chatSig = `${msgs.length}:${msgs[msgs.length - 1]?.id || ''}`;
                        if (chatSig !== lastChatSig) {
                            lastChatSig = chatSig;
                            await refreshActiveChat();
                        }
                    }
                    await syncChatBlockButton();
                } else {
                    lastChatSig = '';
                }
                if (activePanel === 'notifications' || tick % 3 === 0) {
                    const notifs = await api('/api/professional/notifications').catch(() => null);
                    if (notifs) { state.notifications = notifs; renderNotifications(); }
                }
            } catch (_) {
                // Ignore transient polling errors
            }
        }
        window._ewRealtimeTimer = setInterval(() => runSyncCycle(false), 5000);
        window.addEventListener('focus', () => runSyncCycle(true));
        document.addEventListener('visibilitychange', () => {
            if (document.visibilityState === 'visible') runSyncCycle(true);
        });
    }

    const fmtInrPay = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');

    function fmtPayDateTime(dateTimeStr, dateStr) {
        const raw = String(dateTimeStr || dateStr || '').trim();
        if (!raw) return '—';
        const d = /^\d{4}-\d{2}-\d{2}$/.test(raw) ? new Date(`${raw}T00:00:00`) : new Date(raw);
        if (Number.isNaN(d.getTime())) return raw;
        const datePart = d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
        const hasTime = /T\d{2}:\d{2}/.test(raw);
        if (!hasTime) return datePart;
        const timePart = d.toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit', hour12: true });
        return `${datePart}, ${timePart}`;
    }

    function triggerPaymentInvoice(p, mode = 'preview') {
        if (!p || !window.EWInvoicePdf) return;
        const isTax = String(p.invoiceType || '').toUpperCase() === 'TAX_INVOICE' || Number(p.paidAmount || 0) > 0;
        const invPayload = {
            invoiceNumber: p.invoiceNumber || p.reference || `EW-INV-${p.id}`,
            docTypeLabel: isTax ? 'Tax Invoice' : 'Proforma Statement',
            title: p.title || `${p.sourceLabel || p.source} Payment`,
            sourceLabel: p.sourceLabel || p.source || '',
            payerName: p.payerName || '',
            itemSubtitle: `${p.invoiceLabel || (isTax ? 'Tax Invoice Ready' : 'Proforma Statement')} • ${p.paymentType || 'Payment'} • Ref: ${p.reference || p.invoiceNumber || '—'}`,
            billingCycle: p.paymentMethod || p.paymentType || 'PAYMENT',
            subtotal: Number(p.totalAmount || p.paidAmount || 0),
            amountPaid: Number(p.paidAmount || p.totalAmount || 0),
            advancePaidAmount: Number(p.advancePaidAmount || 0),
            pendingAmount: Number(p.pendingAmount || 0),
            totalPaid: Number(p.paidAmount || p.totalAmount || 0),
            status: p.paymentStatus || 'PAID',
            paymentReference: p.reference || p.invoiceNumber || '',
            createdAt: p.paymentDateTime || p.paymentDate || new Date().toISOString().slice(0, 10),
            customerName: state.user?.fullName || 'Professional',
            customerEmail: state.user?.email || '',
            customerRole: state.user?.professionalCategory || 'Professional'
        };
        if (mode === 'download' && typeof window.EWInvoicePdf.downloadDirect === 'function') {
            window.EWInvoicePdf.downloadDirect(invPayload);
            showToast(`Downloading ${invPayload.invoiceNumber}…`);
        } else if (typeof window.EWInvoicePdf.preview === 'function') {
            window.EWInvoicePdf.preview(invPayload);
        } else {
            window.EWInvoicePdf.download(invPayload);
        }
    }

    function openPaymentDetailModal(paymentId) {
        const modal = $('#ew-payment-detail-modal');
        if (!modal) return;
        const p = (state.myPayments?.payments || []).find((item) => String(item.id) === String(paymentId));
        if (!p) return;
        modal.dataset.currentPayId = String(p.id);
        const st = String(p.paymentStatus || 'PENDING').toUpperCase();
        const badgeCls = (s) => {
            if (s === 'PAID' || s === 'REIMBURSED') return 'accepted';
            if (s === 'ADVANCE_PAID' || s === 'PARTIALLY_PAID') return 'shortlisted';
            return 'pending';
        };
        const srcEl = $('#ew-pay-detail-source');
        const stEl = $('#ew-pay-detail-status');
        const titleEl = $('#ew-pay-detail-title');
        const subEl = $('#ew-pay-detail-subtitle');
        const bodyEl = $('#ew-pay-detail-body');
        const statusLabel = (s, payType) => {
            const stUpper = String(s || '').toUpperCase();
            if (stUpper === 'ADVANCE_PAID') return 'ADVANCE PAYMENT';
            if (stUpper === 'PARTIALLY_PAID') {
                return String(payType || '').toLowerCase().includes('advance') ? 'ADVANCE PAYMENT' : 'PARTIAL PAYMENT';
            }
            if (stUpper === 'PAID') return 'FULL PAYMENT';
            return stUpper.replace(/_/g, ' ');
        };
        if (srcEl) srcEl.textContent = p.sourceLabel || p.source || 'PAYMENT';
        if (stEl) {
            stEl.className = `ew-badge ${badgeCls(st)}`;
            stEl.textContent = statusLabel(st, p.paymentType);
        }
        if (titleEl) titleEl.textContent = p.title || 'Payment Details';
        if (subEl) {
            const modalLogoUrl = String(p.companyLogoPath || '').trim();
            const modalLogoHtml = `
                <span class="ew-pay-logo-wrap ew-pay-logo-wrap--sm" data-logo-title="${escapeHtml(p.payerName || 'Company')}" data-logo-sub="${escapeHtml((p.sourceLabel || 'Payment') + ' Partner Emblem')}" title="Click to view logo">
                    ${modalLogoUrl ? `<img src="${escapeHtml(modalLogoUrl)}" alt="${escapeHtml(p.payerName || 'Client')} logo" class="ew-pay-logo-img" loading="lazy">` : ''}
                    <span class="ew-pay-logo-fallback"${modalLogoUrl ? ' hidden' : ''}>${escapeHtml(getMonogram(p.payerName || p.sourceLabel || 'EW'))}</span>
                </span>`;
            subEl.innerHTML = `<span class="ew-pay-modal-payer-row">${modalLogoHtml}<span>${escapeHtml(p.payerName || 'Client')} • Ref: ${escapeHtml(p.reference || '—')}</span></span>`;
            const mImg = subEl.querySelector('.ew-pay-logo-img');
            const mFb = subEl.querySelector('.ew-pay-logo-fallback');
            if (mImg && mFb) {
                mImg.addEventListener('error', () => { mImg.hidden = true; mFb.hidden = false; });
            }
        }
        if (bodyEl) {
            const dtText = fmtPayDateTime(p.paymentDateTime, p.paymentDate);
            const invNo = p.invoiceNumber || p.reference || `EW-INV-${p.id}`;
            const isTax = String(p.invoiceType || '').toUpperCase() === 'TAX_INVOICE' || Number(p.paidAmount || 0) > 0;
            bodyEl.innerHTML = `
                <div class="ew-pay-modal-kpis">
                    <div class="ew-pay-modal-kpi">
                        <span class="ew-pay-modal-kpi-label">Total Amount</span>
                        <strong class="ew-pay-modal-kpi-val">${fmtInrPay(p.totalAmount)}</strong>
                    </div>
                    <div class="ew-pay-modal-kpi is-advance">
                        <span class="ew-pay-modal-kpi-label">Advance Paid</span>
                        <strong class="ew-pay-modal-kpi-val">${fmtInrPay(p.advancePaidAmount ?? 0)}</strong>
                    </div>
                    <div class="ew-pay-modal-kpi is-paid">
                        <span class="ew-pay-modal-kpi-label">Total Paid</span>
                        <strong class="ew-pay-modal-kpi-val">${fmtInrPay(p.paidAmount)}</strong>
                    </div>
                    <div class="ew-pay-modal-kpi is-pending">
                        <span class="ew-pay-modal-kpi-label">Pending Balance</span>
                        <strong class="ew-pay-modal-kpi-val">${fmtInrPay(p.pendingAmount)}</strong>
                    </div>
                </div>
                <div class="ew-pay-modal-details">
                    <div class="ew-pay-modal-row"><span>Invoice Number</span><strong>${escapeHtml(invNo)} <span class="ew-pay-inv-pill ${isTax ? 'is-tax' : 'is-proforma'}">${escapeHtml(p.invoiceLabel || (isTax ? 'Tax Invoice Ready' : 'Proforma Statement'))}</span></strong></div>
                    <div class="ew-pay-modal-row"><span>Payment Type</span><strong>${escapeHtml(p.paymentType || '—')}</strong></div>
                    <div class="ew-pay-modal-row"><span>Payment Method</span><strong>${escapeHtml(p.paymentMethod || '—')}</strong></div>
                    <div class="ew-pay-modal-row"><span>Date &amp; Time</span><strong>${escapeHtml(dtText)}</strong></div>
                    <div class="ew-pay-modal-row"><span>Module</span><strong>${escapeHtml(p.relatedModule || p.source || '—')}</strong></div>
                    <div class="ew-pay-modal-notes">
                        <div class="ew-pay-modal-notes-label">Notes / Details</div>
                        <div class="ew-pay-modal-notes-text">${escapeHtml(p.notes || p.title || 'No additional notes.')}</div>
                    </div>
                </div>`;
        }
        modal.hidden = false;
    }

    function initMyPaymentsBindings() {
        const chipsBox = $('#my-payments-source-chips');
        if (chipsBox && !chipsBox.dataset.bound) {
            chipsBox.dataset.bound = '1';
            chipsBox.querySelectorAll('[data-pay-source]').forEach((btn) => {
                btn.addEventListener('click', () => {
                    state.filters.paySource = btn.dataset.paySource || 'ALL';
                    chipsBox.querySelectorAll('[data-pay-source]').forEach((b) => b.classList.toggle('active', b === btn));
                    renderMyPayments();
                });
            });
            const invOnlyBtn = $('#my-payments-invoices-only');
            invOnlyBtn?.addEventListener('click', () => {
                state.filters.payInvoicesOnly = !state.filters.payInvoicesOnly;
                invOnlyBtn.classList.toggle('active', state.filters.payInvoicesOnly);
                invOnlyBtn.dataset.payInvOnly = state.filters.payInvoicesOnly ? '1' : '0';
                renderMyPayments();
            });
        }
        const statusSel = $('#my-payments-status-filter');
        if (statusSel && !statusSel.dataset.bound) {
            statusSel.dataset.bound = '1';
            statusSel.addEventListener('change', () => {
                state.filters.payStatus = statusSel.value || 'ALL';
                renderMyPayments();
            });
        }
        const searchInp = $('#my-payments-search');
        if (searchInp && !searchInp.dataset.bound) {
            searchInp.dataset.bound = '1';
            searchInp.addEventListener('input', () => {
                state.filters.paySearch = searchInp.value || '';
                renderMyPayments();
            });
        }
        const refreshBtn = $('#my-payments-refresh');
        if (refreshBtn && !refreshBtn.dataset.bound) {
            refreshBtn.dataset.bound = '1';
            refreshBtn.addEventListener('click', () => loadAllMyPayments(true));
        }
        const sourcesEl = $('#my-payments-sources');
        if (sourcesEl && !sourcesEl.dataset.bound) {
            sourcesEl.dataset.bound = '1';
            sourcesEl.addEventListener('click', (e) => {
                const card = e.target.closest('[data-pay-src-card]');
                if (!card) return;
                const src = card.dataset.paySrcCard || 'ALL';
                state.filters.paySource = state.filters.paySource === src ? 'ALL' : src;
                chipsBox?.querySelectorAll('[data-pay-source]').forEach((b) => b.classList.toggle('active', b.dataset.paySource === state.filters.paySource));
                renderMyPayments();
            });
        }
        const listEl = $('#my-payments-list');
        if (listEl && !listEl.dataset.bound) {
            listEl.dataset.bound = '1';
            listEl.addEventListener('click', (e) => {
                const seeBtn = e.target.closest('[data-pay-see-inv]');
                if (seeBtn) {
                    e.preventDefault();
                    e.stopPropagation();
                    const p = (state.myPayments?.payments || []).find((x) => String(x.id) === String(seeBtn.dataset.paySeeInv));
                    triggerPaymentInvoice(p, 'preview');
                    return;
                }
                const invBtn = e.target.closest('[data-pay-dl-inv]');
                if (invBtn) {
                    e.preventDefault();
                    e.stopPropagation();
                    const p = (state.myPayments?.payments || []).find((x) => String(x.id) === String(invBtn.dataset.payDlInv));
                    triggerPaymentInvoice(p, 'download');
                    return;
                }
                const btn = e.target.closest('[data-pay-detail-id]');
                if (btn) {
                    e.preventDefault();
                    e.stopPropagation();
                    openPaymentDetailModal(btn.dataset.payDetailId);
                }
            });
        }
        const payModal = $('#ew-payment-detail-modal');
        if (payModal && !payModal.dataset.bound) {
            payModal.dataset.bound = '1';
            $('#ew-payment-detail-close')?.addEventListener('click', () => { payModal.hidden = true; });
            $('#ew-pay-detail-ok')?.addEventListener('click', () => { payModal.hidden = true; });
            $('#ew-pay-detail-see-btn')?.addEventListener('click', () => {
                const pid = payModal.dataset.currentPayId;
                const p = (state.myPayments?.payments || []).find((x) => String(x.id) === String(pid));
                triggerPaymentInvoice(p, 'preview');
            });
            $('#ew-pay-detail-invoice-btn')?.addEventListener('click', () => {
                const pid = payModal.dataset.currentPayId;
                const p = (state.myPayments?.payments || []).find((x) => String(x.id) === String(pid));
                triggerPaymentInvoice(p, 'download');
            });
            payModal.addEventListener('click', (e) => {
                if (e.target === payModal) payModal.hidden = true;
            });
        }
    }

    async function loadAllMyPayments(showFeedback = false) {
        const [data, invs] = await Promise.all([
            api('/api/professional/payments'),
            Promise.resolve([])
        ]);
        const payments = Array.isArray(data?.payments) ? [...data.payments] : [];
        const summary = data?.summary ? { ...data.summary, bySource: { ...(data.summary.bySource || {}) } } : {
            totalRecords: 0, totalContractedInr: 0, advancePaidInr: 0, fullPaidInr: 0, totalPaidInr: 0, pendingInr: 0, bySource: {}
        };
        const existingIds = new Set(payments.map((p) => String(p.id || '')));
        const addBrandPayRow = (row) => {
            if (existingIds.has(String(row.id))) return;
            existingIds.add(String(row.id));
            payments.unshift(row);
            const amt = Number(row.paidAmount || 0);
            summary.totalRecords = Number(summary.totalRecords || 0) + 1;
            summary.totalContractedInr = Number(summary.totalContractedInr || 0) + amt;
            summary.fullPaidInr = Number(summary.fullPaidInr || 0) + amt;
            summary.totalPaidInr = Number(summary.totalPaidInr || 0) + amt;
            const bSrc = summary.bySource.BRANDS || { count: 0, totalInr: 0, advancePaidInr: 0, paidInr: 0, pendingInr: 0 };
            bSrc.count = Number(bSrc.count || 0) + 1;
            bSrc.totalInr = Number(bSrc.totalInr || 0) + amt;
            bSrc.paidInr = Number(bSrc.paidInr || 0) + amt;
            summary.bySource.BRANDS = bSrc;
        };
        (Array.isArray(invs) ? invs : []).forEach((inv) => {
            const wf = parseBrandJsonSafe(inv.workflowStateJson);
            const details = parseBrandJsonSafe(inv.categoryDetailsJson);
            const months = Array.isArray(wf.months) ? wf.months : [];
            const fallbackMonthly = Number(details.monthlyRetainer || (months.length ? Math.round(Number(inv.negotiatedPrice || inv.budgetPerTalent || inv.budget || 0) / months.length) : 0));
            let addedMonth = false;
            months.forEach((m, idx) => {
                if (!m || !m.payoutReleased) return;
                const amt = Number(m.amount || fallbackMonthly || 0);
                if (amt <= 0) return;
                addedMonth = true;
                addBrandPayRow({
                    id: `BRAND-INV-${inv.id}-M${idx + 1}`,
                    source: 'BRANDS',
                    sourceLabel: 'Brands',
                    relatedModule: 'BRAND_INVITATION_MONTHLY',
                    reference: m.invoiceNumber || m.razorpayPaymentId || `INV-${inv.id}-M${idx + 1}`,
                    payerName: inv.brandName || 'Brand Partner',
                    companyLogoPath: inv.logoUrl || inv.brandLogoUrl || '',
                    title: `${inv.campaignTitle || 'Brand Collaboration'} (${m.label || ('Month ' + (idx + 1))})`,
                    paymentType: 'Monthly Retainer Paid',
                    totalAmount: amt,
                    advanceAmount: 0,
                    advancePaidAmount: 0,
                    paidAmount: amt,
                    pendingAmount: 0,
                    paymentStatus: 'PAID',
                    paymentMethod: 'RAZORPAY',
                    paymentDate: (inv.respondedAt || inv.sentAt || '').slice(0, 10),
                    notes: m.razorpayPaymentId ? `Razorpay: ${m.razorpayPaymentId}` : 'Razorpay Monthly Milestone Payout'
                });
            });
            if (!addedMonth && (wf.payoutReleased || String(inv.status || '').toUpperCase() === 'COMPLETED')) {
                const amt = Number(inv.negotiatedPrice || inv.budgetPerTalent || inv.budget || 0);
                if (amt > 0) {
                    addBrandPayRow({
                        id: `BRAND-INV-${inv.id}`,
                        source: 'BRANDS',
                        sourceLabel: 'Brands',
                        relatedModule: 'BRAND_INVITATION_PAYOUT',
                        reference: wf.invoiceNumber || wf.razorpayPaymentId || `INV-${inv.id}`,
                        payerName: inv.brandName || 'Brand Partner',
                        companyLogoPath: inv.logoUrl || inv.brandLogoUrl || '',
                        title: inv.campaignTitle || 'Brand Collaboration',
                        paymentType: 'Full Payment Paid',
                        totalAmount: amt,
                        advanceAmount: 0,
                        advancePaidAmount: 0,
                        paidAmount: amt,
                        pendingAmount: 0,
                        paymentStatus: 'PAID',
                        paymentMethod: 'RAZORPAY',
                        paymentDate: (inv.respondedAt || inv.sentAt || '').slice(0, 10),
                        notes: wf.razorpayPaymentId ? `Razorpay: ${wf.razorpayPaymentId}` : 'Razorpay Brand Payout'
                    });
                }
            }
        });
        state.myPayments = { summary, payments };
        const navBadge = $('#my-payments-nav-badge');
        if (navBadge) {
            const count = state.myPayments.payments.length;
            navBadge.textContent = String(count);
            navBadge.hidden = count === 0;
        }
        renderMyPayments();
        window.ACTOR_FACE_PAYMENTS?.render?.().catch(() => {});
        if (showFeedback) showToast('Payments ledger refreshed.');
    }
    window.loadAllMyPayments = loadAllMyPayments;

    function renderMyPayments() {
        const summaryEl = $('#my-payments-summary');
        const sourcesEl = $('#my-payments-sources');
        const listEl = $('#my-payments-list');
        if (!summaryEl || !sourcesEl || !listEl) return;

        const summary = state.myPayments?.summary || {
            totalRecords: 0,
            totalContractedInr: 0,
            advancePaidInr: 0,
            fullPaidInr: 0,
            totalPaidInr: 0,
            pendingInr: 0,
            invoicesReadyCount: 0,
            bySource: {}
        };
        const allItems = state.myPayments?.payments || [];

        // Clean 4 KPI cards
        summaryEl.innerHTML = `
            <div class="ew-inv-stat">
                <div class="ew-inv-stat-val">${fmtInrPay(summary.totalPaidInr)}</div>
                <div class="ew-inv-stat-lbl">Total Paid</div>
            </div>
            <div class="ew-inv-stat">
                <div class="ew-inv-stat-val">${fmtInrPay(summary.advancePaidInr)}</div>
                <div class="ew-inv-stat-lbl">Advance Paid</div>
            </div>
            <div class="ew-inv-stat">
                <div class="ew-inv-stat-val">${fmtInrPay(summary.fullPaidInr)}</div>
                <div class="ew-inv-stat-lbl">Full Paid</div>
            </div>
            <div class="ew-inv-stat">
                <div class="ew-inv-stat-val">${fmtInrPay(summary.pendingInr)}</div>
                <div class="ew-inv-stat-lbl">Pending Balance</div>
            </div>`;

        // Hide redundant 3-card source breakdown — counts live right on the filter tabs below
        sourcesEl.hidden = true;
        sourcesEl.innerHTML = '';

        const countBySrc = {
            ALL: allItems.length,
            EVENTS: allItems.filter((p) => String(p.source || '').toUpperCase() === 'EVENTS').length,
            BRANDS: allItems.filter((p) => String(p.source || '').toUpperCase() === 'BRANDS').length,
            MOVIES: allItems.filter((p) => String(p.source || '').toUpperCase() === 'MOVIES').length
        };
        const chipsBox = $('#my-payments-source-chips');
        if (chipsBox) {
            chipsBox.querySelectorAll('[data-pay-source]').forEach((btn) => {
                const key = String(btn.dataset.paySource || 'ALL').toUpperCase();
                const base = key === 'ALL' ? 'All' : key === 'EVENTS' ? 'Events' : key === 'BRANDS' ? 'Brands' : 'Movies';
                btn.textContent = `${base} (${countBySrc[key] ?? 0})`;
            });
        }

        const srcFilter = String(state.filters.paySource || 'ALL').toUpperCase();
        const statusFilter = String(state.filters.payStatus || 'ALL').toUpperCase();
        const q = String(state.filters.paySearch || '').trim().toLowerCase();
        const invoicesOnly = Boolean(state.filters.payInvoicesOnly);

        const normPayStatus = (p) => {
            const st = String(p?.paymentStatus || 'PENDING').toUpperCase();
            if (st === 'PARTIALLY_PAID') {
                const pt = String(p?.paymentType || '').toLowerCase();
                const notes = String(p?.notes || p?.title || '').toLowerCase();
                if (pt.includes('advance') || notes.includes('advance')) return 'ADVANCE_PAID';
            }
            return st;
        };
        const statusLabel = (normSt) => {
            if (normSt === 'ADVANCE_PAID') return 'Advance Paid';
            if (normSt === 'PARTIALLY_PAID') return 'Partial Paid';
            if (normSt === 'PAID') return 'Full Payment';
            return String(normSt || 'Pending').replace(/_/g, ' ');
        };
        const badgeCls = (normSt) => {
            if (normSt === 'PAID' || normSt === 'REIMBURSED') return 'accepted';
            if (normSt === 'ADVANCE_PAID' || normSt === 'PARTIALLY_PAID') return 'shortlisted';
            return 'pending';
        };

        const filtered = allItems.filter((p) => {
            if (srcFilter !== 'ALL' && String(p.source || '').toUpperCase() !== srcFilter) return false;
            const st = normPayStatus(p);
            if (statusFilter !== 'ALL') {
                if (statusFilter === 'PAID' && st !== 'PAID' && st !== 'REIMBURSED') return false;
                if (statusFilter !== 'PAID' && st !== statusFilter) return false;
            }
            if (invoicesOnly) {
                const hasTaxInv = String(p.invoiceType || '').toUpperCase() === 'TAX_INVOICE' || Number(p.paidAmount || 0) > 0;
                if (!hasTaxInv) return false;
            }
            if (q && ![p.sourceLabel, p.payerName, p.title, p.reference, p.invoiceNumber, p.paymentType, p.paymentStatus, statusLabel(st), p.notes].join(' ').toLowerCase().includes(q)) return false;
            return true;
        });

        // Keep banner compact and hidden unless filtering reduces results
        const invBanner = $('#my-payments-invoice-banner');
        if (invBanner) {
            invBanner.hidden = true;
            invBanner.innerHTML = '';
        }

        if (!filtered.length) {
            listEl.innerHTML = `
                <div class="ew-simple-app-empty">
                    No payments found${q || srcFilter !== 'ALL' || statusFilter !== 'ALL' || invoicesOnly ? ' for this filter' : ' yet'}. Payments from Events, Brands, and Movies will appear here automatically.
                </div>`;
            return;
        }

        const sourcePillCls = (src) => {
            const s = String(src || '').toUpperCase();
            if (s === 'EVENTS') return 'is-events';
            if (s === 'BRANDS') return 'is-brands';
            if (s === 'MOVIES') return 'is-movies';
            return '';
        };

        const kv = (label, value, extraCls = '') => value
            ? `<div class="ew-pay-simple-kv"><span>${escapeHtml(label)}</span><strong class="${extraCls}">${value}</strong></div>`
            : '';

        listEl.innerHTML = `
            <div class="ew-pay-simple-list">
                ${filtered.map((p) => {
                    const normSt = normPayStatus(p);
                    const dtFormatted = fmtPayDateTime(p.paymentDateTime, p.paymentDate);
                    const dtParts = dtFormatted.includes(',') ? dtFormatted.split(',') : [dtFormatted, ''];
                    const invNo = p.invoiceNumber || p.reference || `EW-INV-${p.id}`;
                    const isTax = String(p.invoiceType || '').toUpperCase() === 'TAX_INVOICE' || Number(p.paidAmount || 0) > 0;
                    const payLogoUrl = String(p.companyLogoPath || '').trim();
                    const dateVal = `${escapeHtml(dtParts[0].trim())}${dtParts[1] ? `<small class="ew-pay-simple-time">${escapeHtml(dtParts[1].trim())}</small>` : ''}`;
                    return `
                    <article class="ew-pay-simple-card ${sourcePillCls(p.source)}">
                        <div class="ew-pay-simple-head">
                            <div class="ew-pay-simple-id">
                                <div class="ew-pay-logo-wrap" data-logo-title="${escapeHtml(p.payerName || 'Company')}" data-logo-sub="${escapeHtml((p.sourceLabel || 'Payment') + ' Partner')}" title="Click to view logo">
                                    ${payLogoUrl ? `<img src="${escapeHtml(payLogoUrl)}" alt="${escapeHtml(p.payerName || 'Company')} logo" class="ew-pay-logo-img" loading="lazy">` : ''}
                                    <span class="ew-pay-logo-fallback"${payLogoUrl ? ' hidden' : ''}>${escapeHtml(getMonogram(p.payerName || p.sourceLabel || 'EW'))}</span>
                                </div>
                                <div class="ew-pay-simple-title-wrap">
                                    <div class="ew-pay-simple-badges">
                                        <span class="ew-pay-source-pill ${sourcePillCls(p.source)}">${escapeHtml(p.sourceLabel || p.source)}</span>
                                        <span class="ew-badge ${badgeCls(normSt)}">${escapeHtml(statusLabel(normSt))}</span>
                                    </div>
                                    <strong class="ew-pay-simple-title">${escapeHtml(p.title)}</strong>
                                </div>
                            </div>
                            <div class="ew-pay-simple-amount-box">
                                <span class="ew-pay-simple-amt-lbl">Paid / Total</span>
                                <strong class="ew-pay-simple-amt">${fmtInrPay(p.paidAmount)} <span>/ ${fmtInrPay(p.totalAmount)}</span></strong>
                            </div>
                        </div>
                        <div class="ew-pay-simple-grid">
                            ${kv('Payer', escapeHtml(p.payerName || '—'))}
                            ${kv('Payment Type', escapeHtml(p.paymentType || '—'))}
                            ${kv('Advance', fmtInrPay(p.advancePaidAmount ?? 0), 'is-advance')}
                            ${kv('Pending', fmtInrPay(p.pendingAmount), Number(p.pendingAmount || 0) > 0 ? 'is-pending' : 'is-paid')}
                            ${kv('Invoice / Ref', `${escapeHtml(invNo)} <small class="ew-pay-simple-invtag">${isTax ? 'Tax Invoice' : 'Proforma'}</small>`)}
                            ${kv('Paid Date & Time', dateVal)}
                        </div>
                        ${p.notes && p.notes !== p.title ? `<div class="ew-pay-simple-note">${escapeHtml(p.notes)}</div>` : ''}
                        <div class="ew-pay-simple-actions">
                            <button type="button" class="ew-btn ew-btn-outline ew-btn-xs" data-pay-see-inv="${escapeHtml(p.id)}">👁 See Invoice</button>
                            <button type="button" class="ew-btn ew-btn-primary ew-btn-xs" data-pay-dl-inv="${escapeHtml(p.id)}">⬇ Download</button>
                            <button type="button" class="ew-btn ew-btn-outline ew-btn-xs" data-pay-detail-id="${escapeHtml(p.id)}">Details</button>
                        </div>
                    </article>`;
                }).join('')}
            </div>`;
        listEl.querySelectorAll('.ew-pay-logo-img').forEach((img) => {
            img.addEventListener('error', () => {
                img.hidden = true;
                const fb = img.parentElement?.querySelector('.ew-pay-logo-fallback');
                if (fb) fb.hidden = false;
            });
        });
    }

    window.EWProFocusCard = (viewName, refId, notif) => {
        const panel = document.querySelector(`[data-view-panel="${viewName}"]`);
        if (!panel) return false;
        const msg = `${notif?.title || ''} ${notif?.message || ''}`;
        const code = (msg.match(/\b(EW-CON-\d+|CTR-[A-Z0-9]+|TXN-[A-Z0-9]+|BPR-[A-Z0-9]+|AGR-[A-Z0-9-]+|FR-[A-Z0-9]+)\b/i) || [])[1] || '';
        const quoted = (msg.match(/["“']([^"“']{3,90})["”']/) || [])[1] || '';
        const words = String(notif?.title || '').replace(/[^a-zA-Z0-9 ]/g, ' ').split(/\s+/).filter((w) => w.length >= 4 && !/^(new|your|with|from|that|this|alert|update|brand|payment|contract|record|cash|paid|added|records)$/i.test(w));
        const cards = Array.from(panel.querySelectorAll('article, .ew-app-card, .ew-pay-simple-card, .ew-panel, tr[data-id]'));
        let match = null;
        if (refId != null && String(refId) !== '') {
            const rid = String(refId);
            match = cards.find((c) =>
                c.dataset?.id === rid
                || c.dataset?.appId === rid
                || c.dataset?.applicationId === rid
                || c.dataset?.payId === rid
                || c.querySelector(`[data-pay-detail-id="${rid}"], [data-id="${rid}"], [data-app-id="${rid}"]`)
            );
        }
        if (!match && code) {
            match = cards.find((c) => c.textContent.toLowerCase().includes(code.toLowerCase()));
        }
        if (!match && quoted) {
            match = cards.find((c) => c.textContent.toLowerCase().includes(quoted.toLowerCase()));
        }
        if (!match && words.length) {
            match = cards.find((c) => words.some((w) => c.textContent.toLowerCase().includes(w.toLowerCase())));
        }
        if (!match && cards.length) match = cards[0];
        if (match) {
            window.EWHighlightElement?.(match);
            if (viewName === 'my-payments') {
                const detailBtn = match.querySelector('[data-pay-detail-id]');
                if (detailBtn && (refId || code)) detailBtn.click();
            }
            return true;
        }
        return false;
    };

    window.EWProReloadAvailability = () => loadAvailability().catch(() => {});

    if (window.EWAuth) {
        window.EWAuth.getReadySession().then((user) => {
            if (user) {
                state.user = user;
                loadAllData().catch((err) => showToast(err.message));
            }
        });
    } else {
        loadAllData().catch((err) => showToast(err.message));
    }
})();