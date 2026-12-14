(() => {
    const state = {
        user: null,
        overview: { applicationsCount: 0, shortlistedCount: 0, auditionsCount: 0, earningsInr: 0, videosCount: 0 },
        opportunities: [],
        applications: [],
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
            appStatus: 'All',
            audHistFilter: 'All',
            evHistFilter: 'All',
            auditionStatus: 'All',
            eventStatus: 'All',
            brandStatus: 'All',
            calMonthOffset: 0,
            paySource: 'ALL',
            payStatus: 'ALL',
            paySearch: ''
        },
        activeInvRef: null,
        activeChatPerson: null,
        activeReviewTarget: null,
        compareTrack: 'professional'
    };

    const $ = (s) => document.querySelector(s);
    const escapeHtml = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

    let toastTimer = null;
    function showToast(message) {
        const el = $('#ew-toast');
        if (!el) return;
        el.textContent = message;
        el.hidden = false;
        clearTimeout(toastTimer);
        toastTimer = setTimeout(() => { el.hidden = true; }, 2800);
    }

    async function api(url, options = {}) {
        const res = await fetch(url, { credentials: 'same-origin', ...options });
        if (res.status === 401) {
            window.location.href = document.body.dataset.login || '/actors-login.html';
            throw new Error('Authentication required');
        }
        const ct = res.headers.get('content-type') || '';
        const data = ct.includes('application/json') ? await res.json().catch(() => ({})) : {};
        if (!res.ok) {
            throw new Error(data.message || data.error || `Request failed (${res.status})`);
        }
        return data;
    }

    function activeLimits() {
        const active = state.subData?.activeSubscription;
        const tier = String(active?.tier || 'FREE').toUpperCase();
        const planName = active?.planName || 'Professional Free';
        const videoLimit = Number(active?.usageLimit || (tier === 'PRO' ? 50 : tier === 'PREMIUM' ? 20 : 5));
        const appLimit = tier === 'PRO' ? 'Unlimited' : tier === 'PREMIUM' ? 25 : 5;
        return { tier, planName, videoLimit, appLimit };
    }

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

    function switchView(viewName) {
        if (viewName === 'brand-invitations') viewName = 'event-invitations';
        if (viewName === 'contracts' && !document.querySelector('.ew-view[data-view-panel="contracts"]') && document.querySelector('.ew-view[data-view-panel="movie-contracts"]')) {
            viewName = 'movie-contracts';
        }
        document.querySelectorAll('.ew-nav-item[data-view]').forEach((btn) => {
            btn.classList.toggle('active', btn.dataset.view === viewName);
        });
        document.querySelectorAll('.ew-view[data-view-panel]').forEach((panel) => {
            panel.classList.toggle('active', panel.dataset.viewPanel === viewName);
        });
        closeMobileSidebar();
        closePopovers();
        window.scrollTo({ top: 0, behavior: 'smooth' });
        if (['opportunities', 'applications', 'dashboard', 'audition-invitations', 'event-invitations', 'brand-invitations', 'brand-campaigns', 'movie-promotions', 'casting-studios', 'movie-contracts', 'event-contracts', 'contracts'].includes(viewName)) {
            refreshLiveWorkflow().catch(() => {});
            if (typeof window.refreshProLiveCastingPanel === 'function') {
                window.refreshProLiveCastingPanel();
            }
            if (viewName === 'event-contracts' || viewName === 'contracts') {
                window.__ewReloadEventContracts?.();
            }
        }
        if (viewName === 'network' || viewName === 'categories') {
            reloadNetworkAndDirectory().catch(() => {});
        }
        if (viewName === 'my-payments') {
            loadAllMyPayments().catch(() => {});
        }
    }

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
        const brChip = e.target.closest('[data-brand-inv-filter]');
        if (brChip) {
            document.querySelectorAll('[data-brand-inv-filter]').forEach((c) => c.classList.remove('active'));
            brChip.classList.add('active');
            state.filters.brandStatus = brChip.dataset.brandInvFilter;
            renderBrandInvitations();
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
        $('#usage-videos') && ($('#usage-videos').textContent = `${state.videos.length} / ${lim.videoLimit} Used`);
        $('#video-quota-pill') && ($('#video-quota-pill').textContent = `${state.videos.length} / ${lim.videoLimit} Videos`);
        const appUsed = state.applications.length;
        $('#usage-apps') && ($('#usage-apps').textContent = lim.appLimit === 'Unlimited' ? `${appUsed} / Unlimited` : `${appUsed} / ${lim.appLimit} Used`);
        $('#usage-perks') && ($('#usage-perks').textContent = lim.tier === 'PRO' ? 'Priority Verified & 50 Videos' : lim.tier === 'PREMIUM' ? 'Enhanced Analytics & 20 Videos' : 'Standard Profile');

        const overLimit = state.videos.length >= lim.videoLimit;
        $('#profile-video-limit-alert') && ($('#profile-video-limit-alert').hidden = !overLimit);
        $('#profile-video-submit') && ($('#profile-video-submit').disabled = overLimit);
    }

    $('#profile-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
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
            portfolioOrBio: $('#profile-bio').value.trim()
        };
        try {
            state.user = await api('/api/professional/profile', {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            });
            syncProfileToUi();
            showToast('Profile saved and synced to Casting & Brand directories');
        } catch (err) {
            showToast(err.message);
        }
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

    function renderAvailabilityCalendar() {
        const base = new Date();
        base.setDate(1);
        base.setMonth(base.getMonth() + state.filters.calMonthOffset);
        const year = base.getFullYear();
        const month = base.getMonth();
        const label = base.toLocaleString('en-IN', { month: 'long', year: 'numeric' });
        $('#avail-cal-month-label') && ($('#avail-cal-month-label').textContent = label);

        const byDate = new Map(state.availabilityDates.map((d) => [d.date, d]));
        const availCount = state.availabilityDates.filter((d) => d.status === 'AVAILABLE').length;
        const blockedCount = state.availabilityDates.filter((d) => d.status === 'BUSY' || d.status === 'BLOCKED').length;
        $('#availability-summary-pill') && ($('#availability-summary-pill').textContent = `${availCount} Available • ${blockedCount} Blocked`);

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
                const iso = `${year}-${String(month + 1).padStart(2, '0')}-${String(d).padStart(2, '0')}`;
                const entry = byDate.get(iso);
                const btn = document.createElement('button');
                btn.type = 'button';
                const statusClass = !entry ? '' : entry.status === 'AVAILABLE' ? ' available' : ' blocked';
                btn.className = `ew-cal-day${statusClass}`;
                btn.textContent = String(d);
                btn.title = entry ? `${entry.status}${entry.note ? ': ' + entry.note : ''}` : 'Click to mark Available';
                btn.addEventListener('click', async () => {
                    try {
                        if (!entry) {
                            await api('/api/professional/availability', {
                                method: 'PUT',
                                headers: { 'Content-Type': 'application/json' },
                                body: JSON.stringify({ date: iso, status: 'AVAILABLE', note: 'Available for bookings' })
                            });
                        } else if (entry.status === 'AVAILABLE') {
                            await api('/api/professional/availability', {
                                method: 'PUT',
                                headers: { 'Content-Type': 'application/json' },
                                body: JSON.stringify({ date: iso, status: 'BLOCKED', note: entry.note || 'Busy' })
                            });
                        } else {
                            await api(`/api/professional/availability/${iso}`, { method: 'DELETE' });
                        }
                        await loadAvailability();
                    } catch (err) {
                        showToast(err.message);
                    }
                });
                grid.appendChild(btn);
            }
        }

        const availList = $('#avail-dates-list');
        const blockedList = $('#blocked-dates-list');
        if (availList) {
            const list = state.availabilityDates.filter((d) => d.status === 'AVAILABLE');
            availList.innerHTML = list.length ? list.map((d) => `<span class="ew-date-pill available">${escapeHtml(d.date)}${d.note ? ' · ' + escapeHtml(d.note) : ''}</span>`).join('') : '<span class="ew-app-meta">None marked</span>';
        }
        if (blockedList) {
            const list = state.availabilityDates.filter((d) => d.status !== 'AVAILABLE');
            blockedList.innerHTML = list.length ? list.map((d) => `<span class="ew-date-pill blocked">${escapeHtml(d.date)}${d.note ? ' · ' + escapeHtml(d.note) : ''}</span>`).join('') : '<span class="ew-app-meta">None blocked</span>';
        }
        syncBookingAvailabilityFromCalendar();
    }

    $('#avail-cal-prev')?.addEventListener('click', () => { state.filters.calMonthOffset -= 1; renderAvailabilityCalendar(); });
    $('#avail-cal-next')?.addEventListener('click', () => { state.filters.calMonthOffset += 1; renderAvailabilityCalendar(); });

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

    // ==================== OPPORTUNITIES & APPLICATIONS ====================
    function matchesCategoryFilter(opp, cat) {
        if (!cat || cat === 'All') return true;
        if (cat === 'Brand Collab') return opp.sourceType === 'BRAND';
        const c = cat.toLowerCase();
        const hay = [opp.category, opp.projectType, opp.roleName, opp.tags].join(' ').toLowerCase();
        if (c === 'acting') {
            return ['actor', 'actress', 'child artist', 'supporting artist', 'acting', 'movie', 'web series', 'tv serial', 'short film']
                .some((kw) => hay.includes(kw));
        }
        return hay.includes(c);
    }

    async function applyToOpportunity(opp, extras = {}) {
        const latestVideo = state.videos && state.videos.length ? state.videos[0] : null;
        const res = await api('/api/workflow/professional/apply', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                projectId: opp.backendProjectId,
                actingRequirementId: opp.actingRequirementId || null,
                roleName: opp.roleName || opp.category,
                coverMessage: extras.coverMessage || '',
                portfolioUrl: extras.portfolioUrl || '',
                additionalPhotos: extras.additionalPhotos || [],
                auditionSubmissionTitle: extras.auditionSubmissionTitle || (latestVideo ? latestVideo.title : ''),
                auditionVideoUrl: extras.auditionVideoUrl || (latestVideo ? latestVideo.videoUrl : '')
            })
        });
        showToast(res.message || 'Application submitted');
        await Promise.all([loadApplications(), loadOverview()]);
        renderOpportunities();
        renderOverviewOpportunities();
        renderAuditionCastingCalls();
    }

    function openApplyCastingModal(opp) {
        state.activeInvRef = null;
        const latestVideo = state.videos && state.videos.length ? state.videos[0] : null;
        $('#ew-inv-modal-badge').textContent = `Apply for ${opp.roleName || opp.category || 'Role'}`;
        $('#ew-inv-modal-title').textContent = `${opp.title || 'Casting Call'} — ${opp.roleName || opp.category || 'Role'}`;
        $('#ew-inv-modal-subtitle').textContent = `${opp.company || 'Studio'} • ${opp.location || 'India'} • ${opp.budget || 'Negotiable'}`;
        $('#ew-inv-negotiate-form').hidden = true;

        $('#ew-inv-modal-body').innerHTML = `
            <form id="ew-pro-apply-form" style="display:flex;flex-direction:column;gap:10px;">
                <div>
                    <label style="font-weight:700;font-size:0.84rem;">Application Message / Why you fit this role</label>
                    <textarea id="apply-cover-msg" class="ew-input" rows="3" placeholder="Share relevant acting credits, availability, or language fluency..."></textarea>
                </div>
                <div>
                    <label style="font-weight:700;font-size:0.84rem;">Portfolio / Showreel Link (Optional)</label>
                    <input type="url" id="apply-portfolio-url" class="ew-input" placeholder="https://..." value="${escapeHtml(state.profile?.portfolioUrl || '')}">
                </div>
                <div>
                    <label style="font-weight:700;font-size:0.84rem;">Audition / Intro Video URL</label>
                    <input type="url" id="apply-video-url" class="ew-input" placeholder="Existing reel URL or upload below..." value="${escapeHtml(latestVideo ? latestVideo.videoUrl : '')}">
                </div>
                <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
                    <div>
                        <label style="font-weight:700;font-size:0.8rem;">Upload Additional Photos</label>
                        <input type="file" id="apply-extra-photos" class="ew-input" accept="image/*" multiple>
                    </div>
                    <div>
                        <label style="font-weight:700;font-size:0.8rem;">Or Upload Audition Self-Tape</label>
                        <input type="file" id="apply-video-file" class="ew-input" accept="video/*">
                    </div>
                </div>
            </form>`;

        const actions = $('#ew-inv-modal-actions');
        actions.innerHTML = '';
        const submitBtn = document.createElement('button');
        submitBtn.type = 'button';
        submitBtn.className = 'ew-btn ew-btn-primary ew-btn-sm';
        submitBtn.textContent = 'Submit Application →';
        submitBtn.addEventListener('click', async () => {
            submitBtn.disabled = true;
            submitBtn.textContent = 'Submitting...';
            try {
                const additionalPhotos = [];
                const photoInput = document.getElementById('apply-extra-photos');
                if (photoInput && photoInput.files && photoInput.files.length) {
                    for (const file of photoInput.files) {
                        const fd = new FormData();
                        fd.append('file', file);
                        const upRes = await fetch('/api/workflow/professional/apply/upload', { method: 'POST', credentials: 'include', body: fd });
                        const upData = await upRes.json();
                        if (!upRes.ok) throw new Error(upData.message || upData.error || 'Photo upload failed');
                        if (upData.fileUrl) additionalPhotos.push(upData.fileUrl);
                    }
                }
                let videoUrl = (document.getElementById('apply-video-url')?.value || '').trim();
                const vidInput = document.getElementById('apply-video-file');
                if (vidInput && vidInput.files && vidInput.files[0]) {
                    const fd = new FormData();
                    fd.append('file', vidInput.files[0]);
                    const upRes = await fetch('/api/workflow/professional/apply/upload', { method: 'POST', credentials: 'include', body: fd });
                    const upData = await upRes.json();
                    if (!upRes.ok) throw new Error(upData.message || upData.error || 'Video upload failed');
                    if (upData.fileUrl) videoUrl = upData.fileUrl;
                }
                await applyToOpportunity(opp, {
                    coverMessage: (document.getElementById('apply-cover-msg')?.value || '').trim(),
                    portfolioUrl: (document.getElementById('apply-portfolio-url')?.value || '').trim(),
                    additionalPhotos,
                    auditionVideoUrl: videoUrl,
                    auditionSubmissionTitle: videoUrl ? `${opp.roleName || opp.category} Self-Tape` : ''
                });
                $('#ew-inv-modal').hidden = true;
            } catch (err) {
                submitBtn.disabled = false;
                submitBtn.textContent = 'Submit Application →';
                showToast(err.message);
            }
        });
        actions.appendChild(submitBtn);
        $('#ew-inv-modal').hidden = false;
    }

    function isOpportunityApplied(opp) {
        const activeApps = state.applications.filter((a) => String(a.status || '').toUpperCase() !== 'WITHDRAWN');
        if (opp.actingRequirementId) {
            return activeApps.some((a) => String(a.actingRequirementId) === String(opp.actingRequirementId));
        }
        return activeApps.some((a) => String(a.backendProjectId) === String(opp.backendProjectId));
    }

    function openOpportunityBriefModal(opp) {
        state.activeInvRef = null;
        const isBrand = opp.sourceType === 'BRAND';
        const isApplied = !isBrand && isOpportunityApplied(opp);

        $('#ew-inv-modal-badge').textContent = isBrand ? 'Brand Campaign' : `${opp.category || 'Casting Call'} • ${opp.projectType || 'Project'}`;
        $('#ew-inv-modal-title').textContent = opp.title || 'Casting Call';
        $('#ew-inv-modal-subtitle').textContent = `${opp.company || 'Studio'}${opp.companyVerified ? ' ✓ Verified' : ''} • ${opp.location || 'India'} • Posted ${opp.postedAt || ''}`;
        $('#ew-inv-negotiate-form').hidden = true;

        $('#ew-inv-modal-body').innerHTML = `
            ${opp.projectPosterPath ? `<img src="${escapeHtml(opp.projectPosterPath)}" alt="Project Poster" style="width:100%;max-height:220px;object-fit:cover;border-radius:12px;margin-bottom:12px;">` : ''}
            <p>${escapeHtml(opp.description || '')}</p>
            ${opp.roleDescription ? `<p><strong>Role Details:</strong> ${escapeHtml(opp.roleDescription)}</p>` : ''}
            <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;font-size:0.86rem;margin-top:10px;">
                <div><strong>Role / Character:</strong> ${escapeHtml(opp.roleName || opp.category || 'Open')}</div>
                <div><strong>Gender &amp; Age:</strong> ${escapeHtml(opp.targetGender || 'Any')} · ${escapeHtml(opp.ageRange || 'Open')}</div>
                <div><strong>Language:</strong> ${escapeHtml(opp.language || 'Flexible')}</div>
                <div><strong>Compensation:</strong> ${escapeHtml(opp.budget || opp.paymentType || 'Paid')} ${opp.paymentBasis ? '(' + escapeHtml(opp.paymentBasis) + ')' : ''}</div>
                <div><strong>Audition Mode:</strong> ${escapeHtml(opp.auditionType || 'Online')} ${opp.auditionDate ? '· ' + escapeHtml(opp.auditionDate) : ''}</div>
                <div><strong>Deadline:</strong> ${escapeHtml(opp.lastDateToApply || 'Open')}</div>
            </div>
            ${opp.auditionLocation ? `<p style="margin-top:8px;"><strong>Audition Venue/Link:</strong> ${escapeHtml(opp.auditionLocation)}</p>` : ''}
            ${opp.auditionProcess ? `<p><strong>Process:</strong> ${escapeHtml(opp.auditionProcess)}</p>` : ''}
            ${opp.auditionInstructions ? `<p><strong>Instructions:</strong> ${escapeHtml(opp.auditionInstructions)}</p>` : ''}
            ${opp.auditionScript ? `<div style="padding:10px;border-radius:10px;background:#faf6ee;margin-top:8px;"><strong>Audition Script / Lines:</strong><div style="white-space:pre-wrap;margin-top:4px;">${escapeHtml(opp.auditionScript)}</div></div>` : ''}
            ${opp.castingDirectorName || opp.contactEmail ? `<p style="margin-top:10px;font-size:0.84rem;color:#666;">Contact: ${escapeHtml(opp.castingDirectorName || '')} ${opp.contactEmail ? '· ' + escapeHtml(opp.contactEmail) : ''} ${opp.contactNumber ? '· ' + escapeHtml(opp.contactNumber) : ''}</p>` : ''}
        `;

        const actions = $('#ew-inv-modal-actions');
        actions.innerHTML = '';
        if (!isBrand) {
            const applyBtn = document.createElement('button');
            applyBtn.type = 'button';
            applyBtn.className = `ew-btn ${isApplied ? 'ew-btn-outline' : 'ew-btn-primary'} ew-btn-sm`;
            applyBtn.disabled = isApplied;
            applyBtn.textContent = isApplied ? 'Already Applied ✓' : 'Apply for This Role →';
            applyBtn.addEventListener('click', () => openApplyCastingModal(opp));
            actions.appendChild(applyBtn);
            if (opp.companyId && window.EWCastingShowcase) {
                const studioBtn = document.createElement('button');
                studioBtn.type = 'button';
                studioBtn.className = 'ew-btn ew-btn-outline ew-btn-sm';
                studioBtn.textContent = 'View Studio Profile & Movies';
                studioBtn.addEventListener('click', () => {
                    $('#ew-inv-modal').hidden = true;
                    window.EWCastingShowcase.openStudioProfileById(opp.companyId, {
                        allowApply: true,
                        appliedProjectIds: new Set(state.applications.map((a) => String(a.backendProjectId))),
                        onApplied: async () => {
                            await Promise.all([loadApplications(), loadOverview()]);
                            renderOpportunities();
                            renderOverviewOpportunities();
                        }
                    });
                });
                actions.appendChild(studioBtn);
            }
        }
        $('#ew-inv-modal').hidden = false;
    }

    function buildOpportunityCard(opp, appliedProjectIds, wishKeys) {
        const isBrand = opp.sourceType === 'BRAND';
        const isApplied = !isBrand && (opp.actingRequirementId
            ? isOpportunityApplied(opp)
            : appliedProjectIds.has(String(opp.backendProjectId)));
        const targetId = isBrand ? opp.campaignId : opp.backendProjectId;
        const itemType = isBrand ? 'BRAND_CAMPAIGN' : 'CASTING_PROJECT';
        const saved = wishKeys.has(`${itemType}:${targetId}`);

        const card = document.createElement('article');
        card.className = 'ew-opp-card';
        card.innerHTML = `
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                <span class="module-tag">${escapeHtml(isBrand ? 'Brand Campaign' : `${opp.category || 'Casting Call'}${opp.projectType ? ' • ' + opp.projectType : ''}`)}</span>
                <span class="ew-app-meta">${escapeHtml(opp.postedAt || '')}</span>
            </div>
            <h3>${escapeHtml(opp.title)}</h3>
            <div class="ew-app-meta">${escapeHtml(opp.company)}${opp.companyVerified ? ' ✓' : ''} • ${escapeHtml(opp.location || 'India')}${opp.language ? ' • ' + escapeHtml(opp.language) : ''} • ${escapeHtml(opp.budget || 'Negotiable')}</div>
            <p class="ew-app-note">${escapeHtml(opp.description || '')}</p>
            <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:auto;">
                ${!isBrand ? `<button type="button" class="ew-btn ${isApplied ? 'ew-btn-outline' : 'ew-btn-primary'} ew-btn-sm apply-btn" ${isApplied ? 'disabled' : ''}>${isApplied ? 'Applied ✓' : 'Apply Now'}</button>` : '<span class="ew-app-meta">Direct invitation via Brand Portal</span>'}
                ${!isBrand ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm brief-btn">View Brief</button>` : ''}
                ${!isBrand && opp.companyId ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm studio-btn">Studio Profile${opp.studioMoviesCount ? ` (${opp.studioMoviesCount} Reels)` : ''}</button>` : ''}
                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm save-wish-btn" ${saved ? 'disabled' : ''}>${saved ? 'Saved in Wishlist ✓' : 'Save to Wishlist'}</button>
                ${isBrand ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm apply-pitch-btn">Apply / Pitch</button><button type="button" class="ew-btn ew-btn-outline ew-btn-sm show-interest-btn">Show Interest</button>` : ''}
            </div>
        `;
        card.querySelector('.apply-btn')?.addEventListener('click', () => openApplyCastingModal(opp));
        card.querySelector('.brief-btn')?.addEventListener('click', () => openOpportunityBriefModal(opp));
        card.querySelector('.studio-btn')?.addEventListener('click', () => {
            window.EWCastingShowcase?.openStudioProfileById(opp.companyId, {
                allowApply: true,
                appliedProjectIds: new Set(state.applications.map((a) => String(a.backendProjectId))),
                onApplied: async () => {
                    await Promise.all([loadApplications(), loadOverview()]);
                    renderOpportunities();
                    renderOverviewOpportunities();
                    renderAuditionCastingCalls();
                }
            }).catch((err) => showToast(err.message));
        });
        card.querySelector('.apply-pitch-btn')?.addEventListener('click', async (e) => {
            const btn = e.currentTarget;
            const portfolioUrl = window.prompt('Enter your Portfolio / Showreel URL:', 'https://entertainmentworld.in/portfolio');
            if (portfolioUrl === null) return;
            const quoteStr = window.prompt('Enter your Quote (₹ INR):', String(opp.budget || '').replace(/[^\d.]/g, '') || '25000');
            if (quoteStr === null) return;
            const pitchMessage = window.prompt('Pitch message for the Brand:', `Interested in "${opp.title}". Available for the campaign.`);
            if (pitchMessage === null) return;
            btn.disabled = true;
            try {
                const res = await api(`/api/workflow/brand-campaigns/${opp.campaignId}/pitch`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        portfolioUrl: portfolioUrl.trim(),
                        quoteInr: Number(quoteStr || 0),
                        pitchMessage: pitchMessage.trim()
                    })
                });
                btn.textContent = 'Pitched ✓';
                showToast(res.message || 'Pitch sent to Brand Applicant Inbox!');
            } catch (err) {
                btn.disabled = false;
                showToast(err.message);
            }
        });
        card.querySelector('.show-interest-btn')?.addEventListener('click', async (e) => {
            const btn = e.currentTarget;
            btn.disabled = true;
            try {
                const res = await api(`/api/workflow/brand-campaigns/${opp.campaignId}/interest`, { method: 'POST' });
                btn.textContent = 'Interest Shown ✓';
                showToast(res.message || 'Interest sent to brand!');
            } catch (err) {
                btn.disabled = false;
                showToast(err.message);
            }
        });
        card.querySelector('.save-wish-btn')?.addEventListener('click', async () => {
            try {
                await api('/api/platform/wishlist', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        itemType,
                        targetId,
                        title: opp.title,
                        subtitle: `${opp.company} • ${opp.location || 'India'}`
                    })
                });
                state.wishlist = await api('/api/platform/wishlist');
                renderWishlist();
                renderOpportunities();
                renderOverviewOpportunities();
                renderAuditionCastingCalls();
                showToast('Saved to wishlist');
            } catch (err) {
                showToast(err.message);
            }
        });
        return card;
    }

    function renderOverviewOpportunities() {
        const box = $('#overview-opportunities-list');
        if (!box) return;
        const appliedProjectIds = new Set(state.applications.map((a) => String(a.backendProjectId)));
        const wishKeys = new Set(state.wishlist.map((w) => `${w.itemType}:${w.targetId}`));
        const top = (state.opportunities || []).slice(0, 6);
        if (!top.length) {
            box.innerHTML = '<div class="ew-panel"><p>No active casting calls or brand campaigns posted yet. New opportunities will appear here automatically.</p></div>';
            return;
        }
        box.innerHTML = '';
        top.forEach((opp) => box.appendChild(buildOpportunityCard(opp, appliedProjectIds, wishKeys)));
    }

    function ensureOpportunityExtraFilters() {
        const advEl = document.getElementById('opp-advanced-filter');
        if (!advEl || !advEl.parentElement) return;
        if (!document.getElementById('opp-language-filter')) {
            const langInput = document.createElement('input');
            langInput.id = 'opp-language-filter';
            langInput.className = 'ew-input';
            langInput.placeholder = 'Language (e.g. Hindi, Kannada)';
            langInput.style.maxWidth = '190px';
            langInput.addEventListener('input', renderOpportunities);
            advEl.parentElement.appendChild(langInput);
        }
        if (!document.getElementById('opp-sort-filter')) {
            const sortSel = document.createElement('select');
            sortSel.id = 'opp-sort-filter';
            sortSel.className = 'ew-select';
            sortSel.innerHTML = `
                <option value="newest">Sort: Newest</option>
                <option value="deadline">Sort: Deadline Soonest</option>
                <option value="remuneration">Sort: Highest Remuneration</option>`;
            sortSel.addEventListener('change', renderOpportunities);
            advEl.parentElement.appendChild(sortSel);
        }
    }

    function renderOpportunities() {
        const list = $('#opportunities-list');
        if (!list) return;
        ensureOpportunityExtraFilters();
        const q = ($('#opp-search')?.value || '').trim().toLowerCase();
        const cat = $('#opp-category')?.value || 'All';
        const adv = $('#opp-advanced-filter')?.value || 'All';
        const langQ = ($('#opp-language-filter')?.value || '').trim().toLowerCase();
        const sortBy = $('#opp-sort-filter')?.value || 'newest';

        const appliedProjectIds = new Set(
            state.applications.filter((a) => String(a.status || '').toUpperCase() !== 'WITHDRAWN').map((a) => String(a.backendProjectId))
        );
        const wishKeys = new Set(state.wishlist.map((w) => `${w.itemType}:${w.targetId}`));

        const filtered = state.opportunities.filter((o) => {
            const mQ = !q || [o.title, o.company, o.location, o.description, o.roleName, o.projectType, o.language, o.tags].join(' ').toLowerCase().includes(q);
            const mCat = matchesCategoryFilter(o, cat);
            const mLang = !langQ || String(o.language || '').toLowerCase().includes(langQ);
            const budgetNums = String(o.budget || '').replace(/,/g, '').match(/\d+/g);
            const maxBudgetNum = budgetNums ? Math.max(...budgetNums.map(Number)) : 0;
            const mAdv = adv === 'All'
                || (adv === 'remote' && (String(o.location || '').toLowerCase().includes('remote') || String(o.auditionType || '').toLowerCase().includes('online') || String(o.auditionType || '').toLowerCase().includes('self')))
                || (adv === 'high' && maxBudgetNum >= 50000)
                || (adv === 'verified' && Boolean(o.companyVerified))
                || (adv === 'casting' && o.sourceType === 'CASTING')
                || (adv === 'brand' && o.sourceType === 'BRAND');
            return mQ && mCat && mLang && mAdv;
        });

        if (sortBy === 'deadline') {
            filtered.sort((a, b) => String(a.lastDateToApply || '9999-99-99').localeCompare(String(b.lastDateToApply || '9999-99-99')));
        } else if (sortBy === 'remuneration') {
            filtered.sort((a, b) => Number(b.remunerationNumeric || 0) - Number(a.remunerationNumeric || 0));
        }

        if (!filtered.length) {
            list.innerHTML = '<div class="ew-panel"><p>No approved casting calls or brand campaigns match your filter right now.</p></div>';
            return;
        }

        list.innerHTML = '';
        filtered.forEach((opp) => list.appendChild(buildOpportunityCard(opp, appliedProjectIds, wishKeys)));
    }

    $('#opp-refresh-btn')?.addEventListener('click', async () => {
        try {
            await refreshLiveWorkflow();
            showToast('Casting calls refreshed');
        } catch (err) {
            showToast(err.message);
        }
    });

    ['opp-search', 'opp-category', 'opp-advanced-filter'].forEach((id) => {
        const el = document.getElementById(id);
        el?.addEventListener(el.tagName === 'SELECT' ? 'change' : 'input', renderOpportunities);
    });

    state.appsScope = state.appsScope || 'all';
    function setAppsScope(scope) {
        state.appsScope = scope || 'all';
        document.querySelectorAll('[data-apps-scope]').forEach((c) => c.classList.toggle('active', c.dataset.appsScope === state.appsScope));
        const sel = $('#apps-scope-select');
        if (sel && sel.value !== state.appsScope) sel.value = state.appsScope;
        const cSec = $('#apps-casting-section');
        const aSec = $('#apps-auditions-section');
        const eSec = $('#apps-events-section');
        if (cSec) cSec.hidden = state.appsScope !== 'all' && state.appsScope !== 'casting';
        if (aSec) aSec.hidden = state.appsScope !== 'all' && state.appsScope !== 'auditions';
        if (eSec) eSec.hidden = state.appsScope !== 'all' && state.appsScope !== 'events';
    }
    document.querySelectorAll('[data-apps-scope]').forEach((chip) => {
        chip.addEventListener('click', () => setAppsScope(chip.dataset.appsScope));
    });
    $('#apps-scope-select')?.addEventListener('change', (e) => setAppsScope(e.target.value));
    $('#apps-unified-search')?.addEventListener('input', () => {
        const q = ($('#apps-unified-search')?.value || '').trim().toLowerCase();
        ['#all-applications-list', '#auditions-history-list', '#events-attended-history-list'].forEach((sel) => {
            document.querySelectorAll(`${sel} > article`).forEach((card) => {
                card.style.display = !q || card.textContent.toLowerCase().includes(q) ? '' : 'none';
            });
        });
    });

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
            allowApply: true,
            appliedProjectIds: new Set(state.applications.map((a) => String(a.backendProjectId))),
            onApplied: async () => {
                await Promise.all([loadApplications(), loadOverview()]);
                renderOpportunities();
                renderOverviewOpportunities();
                renderAuditionCastingCalls();
            }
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
                        <div class="ew-app-meta">${escapeHtml(a.company)} • ${escapeHtml(a.location)} • Applied ${escapeHtml(a.appliedAt)}</div>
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

    function renderApplicationsHistory() {
        const todayIso = new Date().toISOString().slice(0, 10);

        const auditionsAll = (state.auditionInvitations || []).map((a) => {
            const st = String(a.status || '').toUpperCase();
            const isPastDate = Boolean(a.auditionDate) && a.auditionDate <= todayIso;
            const isGiven = Boolean(a.attended) || st === 'CONFIRMED' || st === 'COMPLETED' || st === 'ATTENDED' || (st === 'RESCHEDULED' && isPastDate);
            const isDeclined = st === 'CANCELLED' || st === 'DECLINED' || st === 'REJECTED';
            return { ...a, _st: st, _isGiven: isGiven, _isDeclined: isDeclined };
        });

        const eventsFromBookings = (state.eventInvitations || [])
            .filter((e) => {
                const st = String(e.status || '').toUpperCase();
                return Boolean(e.attended) || Boolean(e.completed) || st === 'COMPLETED' || st === 'ACCEPTED' || st === 'CONFIRMED';
            })
            .map((e) => {
                const st = String(e.status || '').toUpperCase();
                const isPastDate = Boolean(e.eventDate) && e.eventDate <= todayIso;
                const isCompletedAttended = Boolean(e.completed) || st === 'COMPLETED' || String(e.eventStatus || '').toUpperCase() === 'COMPLETED' || isPastDate;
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
                    reviewEligible: Boolean(e.reviewEligible),
                    _isCompletedAttended: isCompletedAttended,
                    _source: 'BOOKING'
                };
            });

        const bookingEventNames = new Set(eventsFromBookings.map((x) => `${String(x.eventName || '').toLowerCase()}::${x.eventDate || ''}`));
        const eventsFromApps = (state.eventApplications || [])
            .filter((a) => ['SELECTED', 'ACCEPTED', 'CONFIRMED', 'COMPLETED'].includes(String(a.status || '').toUpperCase()))
            .filter((a) => !bookingEventNames.has(`${String(a.eventName || a.title || '').toLowerCase()}::${a.eventDate || ''}`))
            .map((a) => ({
                id: a.id,
                eventId: a.eventId,
                bookingCode: a.applicationCode || `EAPP-${a.id}`,
                eventName: a.eventName || a.title || 'Event Role',
                eventType: a.eventType || a.requiredCategory || 'Event',
                organizerName: a.organizerName || 'Organizer',
                eventDate: a.eventDate || '',
                startTime: '',
                endTime: '',
                location: a.location || '',
                fee: a.expectedFee || a.offeredFee || 0,
                status: a.status,
                reviewEligible: false,
                _isCompletedAttended: String(a.status || '').toUpperCase() === 'COMPLETED',
                _source: 'APPLICATION'
            }));

        const eventsAll = [...eventsFromBookings, ...eventsFromApps];
        const completedMoviesCount = (state.applications || []).filter((a) => a.completed || a.reviewEligible).length;

        const strip = $('#applications-history-summary');
        if (strip) {
            strip.innerHTML = `
                <span class="module-tag ew-aud-stat-pill ew-aud-stat-pill--total"><strong>${(state.applications || []).length}</strong> Casting Applications</span>
                <span class="module-tag ew-aud-stat-pill ew-aud-stat-pill--confirmed"><strong>${auditionsAll.filter((a) => a._isGiven).length}</strong> Auditions Given</span>
                <span class="module-tag ew-aud-stat-pill ew-aud-stat-pill--pending"><strong>${eventsAll.filter((e) => e._isCompletedAttended).length}</strong> Attended • <strong>${eventsAll.length}</strong> Events</span>
                <span class="module-tag ew-aud-stat-pill ew-aud-stat-pill--resched"><strong>${completedMoviesCount}</strong> Completed Movies</span>
            `;
        }

        const audBox = $('#auditions-history-list');
        const audCount = $('#auditions-history-count');
        const audFilter = state.filters.audHistFilter || 'All';
        const audFiltered = auditionsAll.filter((a) => {
            if (audFilter === 'Given') return a._isGiven;
            if (audFilter === 'Scheduled') return !a._isGiven && !a._isDeclined;
            if (audFilter === 'Declined') return a._isDeclined;
            return true;
        });
        if (audCount) audCount.textContent = `${audFiltered.length} Audition${audFiltered.length === 1 ? '' : 's'}`;
        if (audBox) {
            audBox.innerHTML = audFiltered.length ? audFiltered.map((a) => {
                const outcomeLabel = a._st === 'CONFIRMED' || a._st === 'COMPLETED' || a._st === 'ATTENDED'
                    ? (a.auditionDate && a.auditionDate <= todayIso ? 'Attended / Given ✓' : 'Confirmed ✓')
                    : (a._st === 'CANCELLED' || a._st === 'DECLINED' ? 'Declined' : String(a.status || '').replaceAll('_', ' '));
                const badgeCls = a._isGiven ? 'accepted' : a._isDeclined ? 'rejected' : 'audition';
                const stateCls = a._isGiven ? 'is-confirmed' : a._isDeclined ? 'is-cancelled' : 'is-pending';
                return `
                    <article class="ew-opp-card ew-aud-card ${stateCls}">
                        <div class="ew-aud-card-top">
                            <span class="module-tag">🎬 ${escapeHtml(a.auditionMode || 'Audition')}</span>
                            <span class="ew-badge ${badgeCls}">${escapeHtml(outcomeLabel)}</span>
                        </div>
                        <div class="ew-aud-title-block">
                            <h3>${escapeHtml(a.title)}</h3>
                            <div class="ew-aud-role">Role: <strong>${escapeHtml(a.roleName || 'Role')}</strong></div>
                        </div>
                        <div class="ew-aud-meta-grid">
                            <div class="ew-aud-meta-item"><span>Studio</span><strong>${escapeHtml(a.studioName || 'Casting Studio')}</strong></div>
                            <div class="ew-aud-meta-item"><span>Date &amp; Time</span><strong>${escapeHtml(a.auditionDate || 'Scheduled')}${a.auditionTime ? ' • ' + escapeHtml(a.auditionTime) : ''}</strong></div>
                            ${a.locationOrLink ? `<div class="ew-aud-meta-item ew-aud-meta-item--full"><span>Venue / Link</span><strong>${escapeHtml(a.locationOrLink)}</strong></div>` : ''}
                            ${a.projectStage ? `<div class="ew-aud-meta-item ew-aud-meta-item--full"><span>Production Stage</span><strong>${escapeHtml(a.projectStage)}</strong></div>` : ''}
                        </div>
                        ${a.message ? `<p class="ew-app-note ew-aud-note">${escapeHtml(a.message)}</p>` : ''}
                    </article>`;
            }).join('') : '<div class="ew-panel ew-aud-empty"><p>No auditions match this history filter yet.</p></div>';
        }

        const evBox = $('#events-attended-history-list');
        const evCount = $('#events-history-count');
        const evFilter = state.filters.evHistFilter || 'All';
        const evFiltered = eventsAll.filter((ev) => {
            if (evFilter === 'Attended') return ev._isCompletedAttended;
            if (evFilter === 'Confirmed') return !ev._isCompletedAttended;
            return true;
        });
        if (evCount) evCount.textContent = `${evFiltered.length} Event${evFiltered.length === 1 ? '' : 's'}`;
        if (evBox) {
            evBox.innerHTML = evFiltered.length ? evFiltered.map((ev) => {
                const photos = Array.isArray(ev.photos) && ev.photos.length ? ev.photos : (ev.imageUrl ? [ev.imageUrl] : []);
                return `
                <article class="ew-opp-card ew-aud-card ${ev._isCompletedAttended ? 'is-confirmed' : 'is-pending'}">
                    ${photos[0] ? `<div class="ew-my-app-photos">${photos.slice(0, 4).map((u) => `<img src="${escapeHtml(u)}" alt="${escapeHtml(ev.eventName)}">`).join('')}</div>` : ''}
                    <div class="ew-aud-card-top">
                        <span class="module-tag">📅 ${escapeHtml(ev.eventType)}${ev.bookingCode ? ' • ' + escapeHtml(ev.bookingCode) : ''}</span>
                        <span class="ew-badge ${ev._isCompletedAttended ? 'accepted' : 'shortlisted'}">${ev._isCompletedAttended ? 'Attended ✓' : escapeHtml(ev.status)}</span>
                    </div>
                    <div class="ew-aud-title-block">
                        <h3>${escapeHtml(ev.eventName)}</h3>
                    </div>
                    <div class="ew-aud-meta-grid">
                        <div class="ew-aud-meta-item"><span>Organizer</span><strong>${escapeHtml(ev.organizerName)}</strong></div>
                        <div class="ew-aud-meta-item"><span>Date</span><strong>${escapeHtml(ev.eventDate || 'TBA')}</strong></div>
                        ${ev.location ? `<div class="ew-aud-meta-item"><span>Location</span><strong>${escapeHtml(ev.location)}</strong></div>` : ''}
                        ${ev.fee != null ? `<div class="ew-aud-meta-item"><span>Fee</span><strong>₹${Number(ev.fee || 0).toLocaleString('en-IN')}</strong></div>` : ''}
                    </div>
                    ${ev._source === 'BOOKING' ? renderReviewBadgeOrAction('EVENT', ev.id, Boolean(ev.reviewEligible), ev.eventName, `${ev.organizerName} • ${ev.eventDate}`) : ''}
                </article>`; }).join('') : '<div class="ew-panel ew-aud-empty"><p>No attended or confirmed events match this filter yet.</p></div>';
            bindReviewButtons(evBox);
        }
    }

    function renderAllApplications() {
        const box = $('#all-applications-list');
        $('#apps-casting-count') && ($('#apps-casting-count').textContent = `${(state.applications || []).length} Application${(state.applications || []).length === 1 ? '' : 's'}`);
        if (box) {
            const filter = state.filters.appStatus || 'All';
            const filtered = filter === 'All'
                ? state.applications
                : state.applications.filter((a) => {
                    const st = String(a.status || '').toUpperCase();
                    if (filter === 'Under Review') return ['APPLIED', 'SUBMITTED', 'UNDER_REVIEW', 'SUGGESTED'].includes(st);
                    if (filter === 'Shortlisted') return ['SHORTLISTED', 'AUDITION_INVITED', 'AUDITION_SCHEDULED', 'AUDITION_COMPLETED', 'RESCHEDULE_REQUESTED', 'RESCHEDULED'].includes(st);
                    if (filter === 'Selected') return ['SELECTED', 'OFFER_SENT'].includes(st);
                    if (filter === 'Accepted') return ['OFFER_ACCEPTED', 'CONTRACT_SIGNED', 'CONFIRMED', 'ACCEPTED'].includes(st);
                    if (filter === 'Completed') return Boolean(a.completed) || st.includes('COMPLETED');
                    if (filter === 'Declined') return ['REJECTED', 'OFFER_DECLINED', 'WITHDRAWN', 'CANCELLED', 'NOT_SELECTED'].includes(st);
                    return st.includes(filter.toUpperCase());
                });
            box.innerHTML = filtered.length ? filtered.map((a) => {
                const st = String(a.status || '').toUpperCase();
                const canWithdraw = !['CONFIRMED', 'CONTRACT_SIGNED', 'WITHDRAWN', 'REJECTED', 'OFFER_DECLINED'].includes(st);
                const badgeCls = typeof invBadgeClass === 'function' ? invBadgeClass(a.status) : 'shortlisted';
                let stateCls = 'is-pending';
                if (['SELECTED', 'CONFIRMED', 'COMPLETED', 'CONTRACT_SIGNED', 'OFFER_ACCEPTED'].includes(st) || a.completed) stateCls = 'is-selected';
                else if (['REJECTED', 'WITHDRAWN', 'OFFER_DECLINED', 'CANCELLED', 'NOT_SELECTED'].includes(st)) stateCls = 'is-cancelled';
                else if (['SHORTLISTED', 'AUDITION_INVITED', 'AUDITION_SCHEDULED', 'AUDITION_COMPLETED', 'OFFER_SENT'].includes(st)) stateCls = 'is-rescheduled';

                return `
                <article class="ew-app-card ew-my-app-card ${stateCls}" ${a.companyId ? `data-company-id="${escapeHtml(a.companyId)}" title="Click to view company profile"` : ''}>
                    <div class="ew-aud-card-top">
                        <div class="ew-aud-tags">
                            <span class="module-tag">${escapeHtml(a.roleName || a.category)}</span>
                            ${a.projectType ? `<span class="ew-aud-type-pill">${escapeHtml(a.projectType)}</span>` : ''}
                        </div>
                        <div class="ew-my-app-badges">
                            ${a.completed ? '<span class="ew-badge accepted">Completed</span>' : ''}
                            <span class="ew-badge ${badgeCls}">${escapeHtml(String(a.status || '').replaceAll('_', ' '))}</span>
                        </div>
                    </div>
                    <div class="ew-my-app-head">
                        ${a.projectPosterPath ? `<img class="ew-my-app-poster" src="${escapeHtml(a.projectPosterPath)}" alt="Poster">` : ''}
                        <div class="ew-aud-title-block">
                            <h3>${escapeHtml(a.title)}</h3>
                            <div class="ew-aud-role">${escapeHtml(a.company)} • ${escapeHtml(a.location || 'India')}</div>
                        </div>
                    </div>
                    <div class="ew-aud-meta-grid">
                        <div class="ew-aud-meta-item"><span>Applied On</span><strong>${escapeHtml(a.appliedAt || 'Recently')}</strong></div>
                        <div class="ew-aud-meta-item"><span>Last Updated</span><strong>${escapeHtml(a.updatedAt || a.appliedAt || '—')}</strong></div>
                    </div>
                    ${a.coverMessage ? `<p class="ew-app-note ew-aud-note">"${escapeHtml(a.coverMessage)}"</p>` : ''}
                    ${typeof renderReviewBadgeOrAction === 'function' ? renderReviewBadgeOrAction('MOVIE', a.applicationId, Boolean(a.reviewEligible), a.title, `${a.company} • ${a.roleName || a.category}`) : ''}
                    ${(a.companyId || canWithdraw) ? `
                        <div class="ew-aud-actions">
                            ${a.companyId ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm view-company-btn" data-company-id="${escapeHtml(a.companyId)}">Company Profile</button>` : ''}
                            ${canWithdraw ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm withdraw-app-btn" data-app-id="${a.applicationId}">Withdraw Application</button>` : ''}
                        </div>` : ''}
                </article>`;
            }).join('') : '<div class="ew-panel ew-aud-empty"><p>No applications match this filter.</p></div>';

            box.querySelectorAll('.ew-app-card[data-company-id]').forEach((card) => {
                card.addEventListener('click', (e) => {
                    if (e.target.closest('button, a')) return;
                    openCompanyProfileForApplication(card.dataset.companyId);
                });
            });
            box.querySelectorAll('.view-company-btn').forEach((btn) => {
                btn.addEventListener('click', (e) => {
                    e.stopPropagation();
                    openCompanyProfileForApplication(btn.dataset.companyId);
                });
            });
            box.querySelectorAll('.withdraw-app-btn').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    btn.disabled = true;
                    try {
                        await api(`/api/workflow/professional/applications/${btn.dataset.appId}/withdraw`, { method: 'POST' });
                        showToast('Application withdrawn');
                        await Promise.all([loadApplications(), loadOverview()]);
                        renderOpportunities();
                        renderOverviewOpportunities();
                    } catch (err) {
                        btn.disabled = false;
                        showToast(err.message || 'Could not withdraw application');
                    }
                });
            });
            if (typeof bindReviewButtons === 'function') bindReviewButtons(box);
        }

        if (typeof renderApplicationsHistory === 'function') renderApplicationsHistory();

        const compBox = $('#completed-movies-review-list');
        const compCount = $('#completed-movies-count');
        const completedMovies = (state.applications || []).filter((a) => a.reviewEligible || (typeof findMyReview === 'function' && findMyReview('MOVIE', a.applicationId)));
        if (compCount) compCount.textContent = `${completedMovies.length} Completed`;
        if (compBox) {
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
    }

    // ==================== INVITATIONS (AUDITION, EVENT, BRAND) ====================
    function updateInvitationBadges() {
        const pendingAud = state.auditionInvitations.filter((i) => ['SCHEDULED', 'INVITED', 'RESCHEDULED'].includes(String(i.status || '').toUpperCase())).length;
        const pendingEv = state.eventInvitations.filter((i) => String(i.status || '').toUpperCase() === 'PENDING').length;
        const pendingBr = state.brandInvitations.filter((i) => String(i.status || '').toUpperCase() === 'PENDING_RESPONSE').length;

        $('#audition-inv-nav-badge') && ($('#audition-inv-nav-badge').textContent = String(pendingAud));
        $('#audition-inv-header-meta') && ($('#audition-inv-header-meta').textContent = `${pendingAud} Actionable Audition${pendingAud === 1 ? '' : 's'}`);
        $('#event-inv-nav-badge') && ($('#event-inv-nav-badge').textContent = String(pendingEv + pendingBr));
        $('#event-inv-header-meta') && ($('#event-inv-header-meta').textContent = `${pendingEv + pendingBr} Pending (${pendingEv} Event • ${pendingBr} Brand)`);
        $('#brand-inv-nav-badge') && ($('#brand-inv-nav-badge').textContent = String(pendingBr));
        $('#brand-inv-header-meta') && ($('#brand-inv-header-meta').textContent = `${pendingBr} Pending Offers`);
    }

    state.invScope = state.invScope || 'all';
    state.filters = state.filters || {};
    state.filters.mergedInvStatus = state.filters.mergedInvStatus || 'All';

    function setInvScope(scope) {
        state.invScope = scope || 'all';
        document.querySelectorAll('[data-inv-scope]').forEach((c) => c.classList.toggle('active', c.dataset.invScope === state.invScope));
        const sel = $('#merged-inv-scope-select');
        if (sel && sel.value !== state.invScope) sel.value = state.invScope;
        renderMergedInvitations();
    }

    document.querySelectorAll('[data-inv-scope]').forEach((chip) => {
        chip.addEventListener('click', () => setInvScope(chip.dataset.invScope));
    });
    $('#merged-inv-scope-select')?.addEventListener('change', (e) => setInvScope(e.target.value));
    $('#merged-inv-search')?.addEventListener('input', () => renderMergedInvitations());
    document.querySelectorAll('[data-merged-inv-filter]').forEach((chip) => {
        chip.addEventListener('click', () => {
            state.filters.mergedInvStatus = chip.dataset.mergedInvFilter;
            document.querySelectorAll('[data-merged-inv-filter]').forEach((c) => c.classList.toggle('active', c === chip));
            renderMergedInvitations();
        });
    });

    function renderAuditionInvitations() {
        const box = $('#audition-invitations-list');
        if (!box) return;
        const allAud = state.auditionInvitations || [];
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
            const st = String(i.status || '').toUpperCase();
            const mQ = !q || [i.title, i.studioName, i.roleName, i.assignedRole, i.projectType, i.locationOrLink].join(' ').toLowerCase().includes(q);
            const mM = mode === 'All' || String(i.auditionMode || '').toLowerCase().includes(mode.toLowerCase());
            const mS = statusFilter === 'All'
                || (statusFilter === 'Pending' && ['SCHEDULED', 'INVITED'].includes(st))
                || (statusFilter === 'Accepted' && ['CONFIRMED', 'ACCEPTED', 'ATTENDED', 'COMPLETED'].includes(st))
                || (statusFilter === 'Negotiating' && ['RESCHEDULED', 'RESCHEDULE_REQUESTED'].includes(st))
                || (statusFilter === 'Declined' && ['CANCELLED', 'DECLINED', 'REJECTED'].includes(st));
            return mQ && mM && mS;
        });

        box.innerHTML = filtered.length ? '' : '<div class="ew-panel ew-aud-empty"><p>No studio audition invitations match your current filters.</p></div>';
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
                    <div class="ew-aud-meta-item"><span>Schedule</span><strong>${escapeHtml(item.auditionDate || 'TBA')} • ${escapeHtml(item.auditionTime || 'TBA')}</strong></div>
                    ${loc ? `<div class="ew-aud-meta-item ew-aud-meta-item--full"><span>${isOnlineLink ? 'Meeting Link' : 'Venue'}</span>${isOnlineLink ? `<a class="ew-aud-link" href="${escapeHtml(loc)}" target="_blank" rel="noopener">Join Online Audition ↗</a>` : `<strong>${escapeHtml(loc)}</strong>`}</div>` : ''}
                </div>
                ${decisionLabel ? `<div class="ew-aud-decision-banner ew-aud-decision-banner--${appSt === 'REJECTED' ? 'rejected' : (appSt === 'SELECTED' ? 'selected' : 'shortlisted')}">${decisionLabel}</div>` : ''}
                ${item.message ? `<p class="ew-app-note ew-aud-note">${escapeHtml(item.message)}</p>` : ''}
                ${item.auditionVideoUrl ? `<div class="ew-aud-banner ew-aud-banner--tape">✓ Self-Tape Uploaded: <a href="${escapeHtml(item.auditionVideoUrl)}" target="_blank" rel="noopener">Watch Self-Tape ↗</a></div>` : ''}
                ${(item.rescheduleRequestedDate || item.rescheduleReason) ? `<div class="ew-aud-banner ew-aud-banner--resched">🔄 Reschedule Requested: <strong>${escapeHtml(item.rescheduleRequestedDate || '')} ${escapeHtml(item.rescheduleRequestedTime || '')}</strong>${item.rescheduleReason ? ` — ${escapeHtml(item.rescheduleReason)}` : ''}</div>` : ''}
                ${(item.rating || item.feedback) ? `<div class="ew-aud-eval">${item.rating ? `<strong>Panel Rating: <span class="ew-aud-stars">${'★'.repeat(item.rating)}${'☆'.repeat(5 - item.rating)}</span> (${item.rating}/5)</strong>` : ''}${item.feedback ? `<div class="ew-aud-feedback">"${escapeHtml(item.feedback)}"</div>` : ''}</div>` : ''}
                <div class="ew-aud-actions">
                    ${['SCHEDULED', 'INVITED', 'RESCHEDULED', 'RESCHEDULE_REQUESTED'].includes(stUpper) ? `
                        <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-aud-act="CONFIRMED">Confirm Slot</button>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-aud-resched="${item.id}">Request Reschedule</button>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-aud-act="CANCELLED">Decline</button>` : ''}
                    ${!['CANCELLED', 'DECLINED'].includes(stUpper) ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-aud-selftape="${item.id}">Upload Self-Tape</button>` : ''}
                </div>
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
        renderAuditionCastingCalls();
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

    function renderAuditionCastingCalls() {
        const box = $('#audition-casting-calls-list');
        if (!box) return;
        const q = ($('#audition-inv-search')?.value || '').trim().toLowerCase();
        const mode = $('#audition-inv-mode')?.value || 'All';
        const appliedProjectIds = new Set(state.applications.map((a) => String(a.backendProjectId)));
        const wishKeys = new Set(state.wishlist.map((w) => `${w.itemType}:${w.targetId}`));

        const calls = (state.opportunities || []).filter((o) => {
            if (o.sourceType !== 'CASTING') return false;
            const mQ = !q || [o.title, o.company, o.roleName, o.location, o.description, o.projectType, o.language].join(' ').toLowerCase().includes(q);
            const mM = mode === 'All' || String(o.auditionType || o.auditionMode || '').toLowerCase().includes(mode.toLowerCase());
            return mQ && mM;
        });

        const countEl = $('#audition-casting-calls-count');
        if (countEl) countEl.textContent = `${calls.length} Casting Call${calls.length === 1 ? '' : 's'}`;

        if (!calls.length) {
            box.innerHTML = '<div class="ew-panel"><p>No active casting calls posted yet. New calls from verified casting studios will appear here automatically.</p></div>';
            return;
        }
        box.innerHTML = '';
        calls.forEach((opp) => box.appendChild(buildOpportunityCard(opp, appliedProjectIds, wishKeys)));
    }

    function renderEventInvitations() {
        renderMergedInvitations();
    }

    function renderBrandInvitations() {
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

    function buildBrandInvitationCard(item) {
        const card = document.createElement('article');
        card.className = 'ew-opp-card';
        const company = item.company || {};
        const verifiedMark = company.verified ? ' <span class="ew-badge accepted" style="font-size:0.68rem;padding:2px 6px;">Verified</span>' : '';
        card.innerHTML = `
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                <span class="module-tag">🏷 Brand • ${escapeHtml(item.shootType || 'Brand Collab')}</span>
                <span class="ew-badge ${item.blocked ? 'rejected' : invBadgeClass(item.status)}">${item.blocked ? 'BLOCKED' : escapeHtml(item.status)}</span>
            </div>
            <h3>${escapeHtml(item.campaignTitle)}</h3>
            <div class="ew-app-meta">
                <button type="button" class="ew-link-btn view-brand-btn" style="font-weight:700;padding:0;text-decoration:underline;cursor:pointer;" title="Click to view company details">${escapeHtml(item.brandName)}${verifiedMark}</button>
                • ${escapeHtml(item.city || 'Remote')} • Budget: <strong>₹${Number(item.budgetPerTalent || 0).toLocaleString('en-IN')}</strong>
            </div>
            ${item.deliverables ? `<div class="ew-app-meta">Deliverables: ${escapeHtml(item.deliverables)}</div>` : ''}
            ${Number(item.negotiatedPrice || 0) > 0 ? `<div class="ew-app-meta" style="color:#b45309;font-weight:700;">Negotiating Revised Price: ₹${Number(item.negotiatedPrice).toLocaleString('en-IN')}${item.negotiationNote ? ' — ' + escapeHtml(item.negotiationNote) : ''}</div>` : ''}
            ${item.latestChatMessage ? `<div class="ew-app-meta" style="color:#0f766e;font-weight:600;">💬 ${escapeHtml(item.latestChatMessage)}</div>` : ''}
            ${item.blocked ? `<div class="ew-app-meta" style="color:#b91c1c;font-weight:700;">🚫 ${item.blockedByMe ? 'Blocked by you' : 'Blocked by brand company'}</div>` : ''}
            ${item.message ? `<p class="ew-app-note">${escapeHtml(item.message)}</p>` : ''}
            <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:auto;">
                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm view-brand-details-btn">Company Details</button>
                ${(!item.blocked && company.brandUserId) ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-br-msg="${item.id}" data-ew-connect-user="${company.brandUserId}">🤝 Mutual Connect</button>` : ''}
                ${(!item.blocked && (item.status === 'PENDING_RESPONSE' || item.status === 'NEGOTIATING')) ? `
                    <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-br-act="ACCEPTED">Accept Offer</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-br-negotiate="${item.id}">Negotiate Price</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-br-act="DECLINED">Decline</button>
                ` : ''}
                ${(company.brandUserId && !item.blocked) ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-br-block="${company.brandUserId}">Block</button>` : ''}
                ${(company.brandUserId && item.blockedByMe) ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-br-unblock="${company.brandUserId}">Unblock</button>` : ''}
            </div>
        `;
        card.querySelectorAll('.view-brand-btn, .view-brand-details-btn').forEach((btn) => {
            btn.addEventListener('click', () => openBrandCompanyModal(item));
        });
        card.querySelector('[data-br-msg]')?.addEventListener('click', (e) => {
            const brandUserId = company.brandUserId;
            if (!brandUserId) return;
            window.EWWorkflowChat?.mutualConnect({ targetUserId: Number(brandUserId) }, e.currentTarget);
        });
        card.querySelector('[data-br-block]')?.addEventListener('click', async (e) => {
            const uid = e.currentTarget.dataset.brBlock;
            await api(`/api/platform/block/${uid}`, { method: 'POST' });
            state.brandInvitations = await api('/api/professional/brand-invitations');
            renderMergedInvitations();
            showToast('Brand company blocked');
        });
        card.querySelector('[data-br-unblock]')?.addEventListener('click', async (e) => {
            const uid = e.currentTarget.dataset.brUnblock;
            await api(`/api/platform/unblock/${uid}`, { method: 'POST' });
            state.brandInvitations = await api('/api/professional/brand-invitations');
            renderMergedInvitations();
            showToast('Brand company unblocked');
        });
        card.querySelector('[data-br-negotiate]')?.addEventListener('click', () => openBrandNegotiateModal(item));
        card.querySelectorAll('[data-br-act]').forEach((btn) => {
            btn.addEventListener('click', async () => {
                await api(`/api/professional/brand-invitations/${item.id}/respond`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ status: btn.dataset.brAct })
                });
                state.brandInvitations = await api('/api/professional/brand-invitations');
                updateInvitationBadges();
                renderMergedInvitations();
                showToast('Brand collaboration response sent');
            });
        });
        return card;
    }

    function renderMergedInvitations() {
        const box = $('#merged-invitations-list');
        if (!box) return;
        const scope = state.invScope || 'all';
        const q = ($('#merged-inv-search')?.value || '').trim().toLowerCase();
        const statusFilter = state.filters.mergedInvStatus || 'All';

        const evAll = state.eventInvitations || [];
        const brAll = state.brandInvitations || [];

        const summaryEl = $('#merged-inv-summary');
        if (summaryEl) {
            const totalPending = evAll.filter((i) => i.status === 'PENDING').length + brAll.filter((i) => i.status === 'PENDING_RESPONSE').length;
            const totalNeg = evAll.filter((i) => i.status === 'COUNTEROFFER').length + brAll.filter((i) => i.status === 'NEGOTIATING').length;
            const totalAcc = evAll.filter((i) => ['ACCEPTED', 'CONFIRMED'].includes(i.status)).length + brAll.filter((i) => ['ACCEPTED', 'HIRED_IN_ESCROW'].includes(i.status)).length;
            summaryEl.innerHTML = `
                <span class="module-tag">${evAll.length + brAll.length} Total (${evAll.length} Event • ${brAll.length} Brand)</span>
                <span class="module-tag">${totalPending} Pending</span>
                <span class="module-tag">${totalNeg} Negotiating</span>
                <span class="module-tag">${totalAcc} Accepted</span>
            `;
        }

        const matchedEvents = scope === 'brand' ? [] : evAll.filter((i) => {
            const mQ = !q || [i.eventName, i.organizerName, i.location, i.eventType, i.requirements].join(' ').toLowerCase().includes(q);
            const mS = statusFilter === 'All'
                || (statusFilter === 'Pending' && i.status === 'PENDING')
                || (statusFilter === 'Accepted' && (i.status === 'ACCEPTED' || i.status === 'CONFIRMED'))
                || (statusFilter === 'Completed' && (Boolean(i.completed) || i.status === 'COMPLETED'))
                || (statusFilter === 'Negotiating' && i.status === 'COUNTEROFFER')
                || (statusFilter === 'Declined' && i.status === 'REJECTED');
            return mQ && mS;
        });

        const matchedBrands = scope === 'event' ? [] : brAll.filter((i) => {
            const mQ = !q || [i.brandName, i.campaignTitle, i.city, i.deliverables, i.shootType].join(' ').toLowerCase().includes(q);
            const mS = statusFilter === 'All'
                || (statusFilter === 'Pending' && i.status === 'PENDING_RESPONSE')
                || (statusFilter === 'Accepted' && (i.status === 'ACCEPTED' || i.status === 'HIRED_IN_ESCROW'))
                || (statusFilter === 'Completed' && i.status === 'COMPLETED')
                || (statusFilter === 'Negotiating' && i.status === 'NEGOTIATING')
                || (statusFilter === 'Declined' && i.status === 'DECLINED');
            return mQ && mS;
        });

        box.innerHTML = '';
        if (!matchedEvents.length && !matchedBrands.length) {
            box.innerHTML = '<div class="ew-panel"><p>No event or brand invitations match your current filters.</p></div>';
        } else {
            matchedBrands.forEach((item) => box.appendChild(buildBrandInvitationCard(item)));
            matchedEvents.forEach((item) => box.appendChild(buildEventInvitationCard(item)));
        }

        const compBlock = $('#merged-completed-events-block');
        if (compBlock) compBlock.hidden = scope === 'brand';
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

    function safeExternalUrl(raw) {
        const val = String(raw || '').trim();
        if (!val) return '';
        if (/^https?:\/\//i.test(val)) return val;
        if (/^[a-z0-9.-]+\.[a-z]{2,}/i.test(val)) return `https://${val}`;
        return '';
    }

    function renderBrandCompanyModalContent(item, company) {
        const c = company || {};
        const name = c.brandName || item.brandName || 'Brand Partner';
        const subParts = [
            c.industryCategory,
            c.companyType,
            c.city || c.billingState,
            c.verified ? 'Verified Company ✓' : ''
        ].filter(Boolean);
        const safeWebsite = safeExternalUrl(c.websiteUrl);
        const logoHtml = c.logoUrl
            ? `<img src="${escapeHtml(c.logoUrl)}" alt="${escapeHtml(name)}" style="width:52px;height:52px;border-radius:12px;object-fit:cover;flex-shrink:0;border:1px solid rgba(0,0,0,0.08);">`
            : `<span style="width:52px;height:52px;border-radius:12px;display:inline-flex;align-items:center;justify-content:center;font-weight:800;font-size:18px;background:rgba(139,30,45,0.12);color:#8B1E2D;flex-shrink:0;">${escapeHtml(name.slice(0, 2).toUpperCase())}</span>`;

        $('#ew-inv-modal-badge').textContent = 'Brand Company Details';
        $('#ew-inv-modal-title').textContent = name;
        $('#ew-inv-modal-subtitle').textContent = subParts.join(' • ') || 'Registered Brand Partner';
        $('#ew-inv-negotiate-form').hidden = true;

        $('#ew-inv-modal-body').innerHTML = `
            <div style="display:flex;gap:12px;align-items:center;margin-bottom:12px;">
                ${logoHtml}
                <div>
                    <div style="font-weight:700;font-size:0.95rem;">${escapeHtml(name)}${c.verified ? ' <span class="ew-badge accepted" style="margin-left:4px;">Verified</span>' : ''}</div>
                    ${c.legalEntityName ? `<div class="ew-app-meta">Legal Entity: ${escapeHtml(c.legalEntityName)}</div>` : ''}
                    ${c.establishedYear ? `<div class="ew-app-meta">Established: ${escapeHtml(c.establishedYear)}</div>` : ''}
                </div>
            </div>
            ${c.aboutCompany ? `<p style="margin:0 0 12px;">${escapeHtml(c.aboutCompany)}</p>` : '<p class="ew-app-meta" style="margin:0 0 12px;">Verified brand partner on Entertainment World.</p>'}
            <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;font-size:0.86rem;">
                <div><strong>Industry:</strong> ${escapeHtml(c.industryCategory || 'General Brand')}</div>
                <div><strong>Company Type:</strong> ${escapeHtml(c.companyType || 'Partner Brand')}</div>
                <div><strong>Location:</strong> ${escapeHtml([c.city, c.billingState].filter(Boolean).join(', ') || item.city || 'India')}</div>
                <div><strong>Contact Person:</strong> ${escapeHtml(c.contactName || name)}${c.contactDesignation ? ' (' + escapeHtml(c.contactDesignation) + ')' : ''}</div>
                <div><strong>Email:</strong> ${escapeHtml(c.contactEmail || 'Via Platform')}</div>
                <div><strong>Phone:</strong> ${escapeHtml(c.phone || 'Available on acceptance')}</div>
                <div><strong>Website:</strong> ${safeWebsite ? `<a href="${escapeHtml(safeWebsite)}" target="_blank" rel="noopener noreferrer">${escapeHtml(c.websiteUrl)}</a>` : 'Not listed'}</div>
                <div><strong>Instagram:</strong> ${c.instagramHandle ? escapeHtml(c.instagramHandle) : 'Not listed'}</div>
            </div>
            <div style="margin-top:12px;padding:10px;border-radius:10px;background:rgba(139,30,45,0.05);border:1px solid rgba(139,30,45,0.14);">
                <div style="font-weight:700;font-size:0.86rem;margin-bottom:4px;">Invitation: ${escapeHtml(item.campaignTitle)}</div>
                <div class="ew-app-meta">${escapeHtml(item.shootType)} • Budget: ₹${Number(item.budgetPerTalent || 0).toLocaleString('en-IN')}${item.sentAt ? ' • Sent ' + escapeHtml(item.sentAt) : ''}</div>
                ${item.deliverables ? `<div class="ew-app-meta" style="margin-top:4px;">Deliverables: ${escapeHtml(item.deliverables)}</div>` : ''}
                ${item.message ? `<div class="ew-app-meta" style="margin-top:4px;">Note: ${escapeHtml(item.message)}</div>` : ''}
            </div>
        `;

        const actions = $('#ew-inv-modal-actions');
        actions.innerHTML = '';
        if (item.status === 'PENDING_RESPONSE' || item.status === 'NEGOTIATING') {
            [
                { label: 'Accept Offer', status: 'ACCEPTED', cls: 'ew-btn-primary' },
                { label: 'Decline', status: 'DECLINED', cls: 'ew-btn-outline' }
            ].forEach((act) => {
                const btn = document.createElement('button');
                btn.type = 'button';
                btn.className = `ew-btn ${act.cls} ew-btn-sm`;
                btn.textContent = act.label;
                btn.addEventListener('click', async () => {
                    btn.disabled = true;
                    await api(`/api/professional/brand-invitations/${item.id}/respond`, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ status: act.status })
                    });
                    state.brandInvitations = await api('/api/professional/brand-invitations');
                    updateInvitationBadges();
                    renderBrandInvitations();
                    $('#ew-inv-modal').hidden = true;
                    showToast('Brand collaboration response sent');
                });
                actions.appendChild(btn);
            });
            const negBtn = document.createElement('button');
            negBtn.type = 'button';
            negBtn.className = 'ew-btn ew-btn-outline ew-btn-sm';
            negBtn.textContent = 'Negotiate Price';
            negBtn.addEventListener('click', () => openBrandNegotiateModal(item));
            actions.appendChild(negBtn);
        }
        const brandUserId = c.brandUserId || item.company?.brandUserId;
        if (brandUserId) {
            const chatBtn = document.createElement('button');
            chatBtn.type = 'button';
            chatBtn.className = 'ew-btn ew-btn-outline ew-btn-sm';
            chatBtn.textContent = 'Chat with Brand';
            chatBtn.addEventListener('click', () => {
                $('#ew-inv-modal').hidden = true;
                openChatModal({
                    id: brandUserId,
                    fullName: name,
                    role: 'BRAND',
                    roleDisplayName: 'Brand Company',
                    city: c.city || '',
                    canChat: true,
                    connectionStatus: 'ACCEPTED'
                });
            });
            actions.appendChild(chatBtn);
        }
        const closeBtn = document.createElement('button');
        closeBtn.type = 'button';
        closeBtn.className = 'ew-btn ew-btn-outline ew-btn-sm';
        closeBtn.textContent = 'Close';
        closeBtn.addEventListener('click', () => { $('#ew-inv-modal').hidden = true; });
        actions.appendChild(closeBtn);
    }

    async function openBrandCompanyModal(item) {
        state.activeInvRef = null;
        renderBrandCompanyModalContent(item, item.company || { brandName: item.brandName });
        $('#ew-inv-modal').hidden = false;
        if (item.brandId) {
            try {
                const fresh = await api(`/api/professional/brands/${item.brandId}`);
                if (!$('#ew-inv-modal').hidden) {
                    renderBrandCompanyModalContent(item, fresh);
                }
            } catch (_) {
                // Pre-loaded company snapshot already rendered in modal
            }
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

    function openBrandNegotiateModal(brandItem) {
        state.activeInvType = 'BRAND';
        state.activeInvRef = brandItem;
        $('#ew-inv-modal-badge').textContent = brandItem.status || 'NEGOTIATE';
        $('#ew-inv-modal-title').textContent = brandItem.campaignTitle || 'Brand Collaboration';
        $('#ew-inv-modal-subtitle').textContent = `${brandItem.brandName || 'Brand Partner'} • ${brandItem.city || 'Remote'}`;
        const baseBudget = Number(brandItem.budgetPerTalent || 0);
        $('#ew-inv-modal-body').innerHTML = `<p>Brand Budget: <strong>₹${baseBudget.toLocaleString('en-IN')}</strong></p>`;
        $('#ew-inv-counter-fee').value = String(brandItem.negotiatedPrice || baseBudget || '');
        $('#ew-inv-counter-note').value = brandItem.negotiationNote || '';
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
            if (state.activeInvType === 'BRAND') {
                await api(`/api/professional/brand-invitations/${state.activeInvRef.id}/respond`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ status: 'NEGOTIATING', revisedPrice: feeVal, note })
                });
                $('#ew-inv-modal').hidden = true;
                state.brandInvitations = await api('/api/professional/brand-invitations');
                updateInvitationBadges();
                renderBrandInvitations();
                showToast('Revised price sent to brand company');
                return;
            }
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
    ['brand-inv-search', 'brand-inv-format'].forEach((id) => {
        const el = document.getElementById(id);
        el?.addEventListener(el.tagName === 'SELECT' ? 'change' : 'input', renderBrandInvitations);
    });

    // ==================== WISHLIST, DIRECTORY, NETWORK & CHAT ====================
    function renderWishlist() {
        const box = $('#wishlist-list');
        const badge = $('#wishlist-nav-badge');
        if (badge) badge.textContent = String(state.wishlist.length);
        if (!box) return;
        if (!state.wishlist.length) {
            box.innerHTML = '<div class="ew-panel" style="grid-column:1/-1;"><p>Your wishlist is empty. Save casting calls or brand campaigns from Opportunities.</p></div>';
            return;
        }
        const appliedProjectIds = new Set(state.applications.map((a) => String(a.backendProjectId)));
        const wishKeys = new Set(state.wishlist.map((w) => `${w.itemType}:${w.targetId}`));
        box.innerHTML = '';
        state.wishlist.forEach((item) => {
            const opp = (state.opportunities || []).find((o) => {
                const oType = o.sourceType === 'BRAND' ? 'BRAND_CAMPAIGN' : 'CASTING_PROJECT';
                const oTarget = o.sourceType === 'BRAND' ? o.campaignId : o.backendProjectId;
                return oType === item.itemType && String(oTarget) === String(item.targetId);
            });

            const removeFromWishlist = async (btn) => {
                if (btn) btn.disabled = true;
                try {
                    await api(`/api/platform/wishlist/${item.id}`, { method: 'DELETE' });
                    state.wishlist = await api('/api/platform/wishlist');
                    renderWishlist();
                    renderOpportunities();
                    renderOverviewOpportunities();
                    renderAuditionCastingCalls();
                    showToast('Removed from wishlist');
                } catch (err) {
                    if (btn) btn.disabled = false;
                    showToast(err.message);
                }
            };

            if (opp) {
                const card = buildOpportunityCard(opp, appliedProjectIds, wishKeys);
                const wishBtn = card.querySelector('.save-wish-btn');
                if (wishBtn) {
                    const removeBtn = document.createElement('button');
                    removeBtn.type = 'button';
                    removeBtn.className = 'ew-btn ew-btn-outline ew-btn-sm';
                    removeBtn.textContent = 'Remove';
                    removeBtn.addEventListener('click', () => removeFromWishlist(removeBtn));
                    wishBtn.replaceWith(removeBtn);
                }
                box.appendChild(card);
                return;
            }

            const isBrand = item.itemType === 'BRAND_CAMPAIGN';
            const card = document.createElement('article');
            card.className = 'ew-opp-card';
            card.innerHTML = `
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                    <span class="module-tag">${escapeHtml(isBrand ? 'Brand Campaign' : 'Casting Call')}</span>
                </div>
                <h3>${escapeHtml(item.title)}</h3>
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
            showToast(action === 'accept' ? `Connection with ${fullName} accepted! Chat is now unlocked.` : `Request from ${fullName} declined.`);
        } catch (err) {
            showToast(err.message || 'Could not update connection request');
        }
    }

    async function removeNetworkConnection(person) {
        try {
            await api(`/api/platform/network/connections/${person.id}`, { method: 'DELETE' });
            await reloadNetworkAndDirectory();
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
        const initials = escapeHtml((p.fullName || 'M').slice(0, 2).toUpperCase());
        return p.profilePhotoUrl
            ? `<img src="${escapeHtml(p.profilePhotoUrl)}" alt="${escapeHtml(p.fullName)}" class="ew-net-avatar">`
            : `<span class="ew-net-avatar ew-net-avatar-fallback">${initials}</span>`;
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
        $('#categories-nav-badge') && ($('#categories-nav-badge').textContent = String(talentDirectory.length));
        $('#categories-following-summary') && ($('#categories-following-summary').textContent = `Following ${followingPeople.length} members`);

        const strip = $('#network-summary-strip');
        if (strip) {
            strip.innerHTML = `
                <span class="module-tag">🤝 ${connections.length} Connected (Chat Unlocked)</span>
                <span class="module-tag">📥 ${incoming.length} Incoming Requests</span>
                <span class="module-tag">📤 ${outgoing.length} Sent Pending</span>
                <span class="module-tag">🌐 ${discover.length} Discoverable Members</span>
            `;
        }

        const reqBox = $('#network-requests-list');
        if (reqBox) {
            reqBox.innerHTML = '';
            if (!incoming.length && !outgoing.length) {
                reqBox.innerHTML = '<div class="ew-panel"><p>No pending connection requests right now. Send a request below to connect.</p></div>';
            } else {
                incoming.forEach((p) => {
                    const card = document.createElement('article');
                    card.className = 'ew-net-card';
                    card.innerHTML = `
                        <div class="ew-net-card-head">
                            ${netAvatarHtml(p)}
                            <div class="ew-net-card-info">
                                <div class="ew-net-card-top">
                                    <h3>${escapeHtml(p.fullName)}</h3>
                                    <span class="ew-badge review">Incoming</span>
                                </div>
                                <div class="ew-app-meta">${escapeHtml(p.roleDisplayName || p.role)}${p.city ? ' • ' + escapeHtml(p.city) : ''}</div>
                            </div>
                        </div>
                        <div class="ew-net-card-actions">
                            <button type="button" class="ew-btn ew-btn-primary ew-btn-sm accept-conn-btn">Accept Connection</button>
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
                    card.className = 'ew-net-card';
                    card.innerHTML = `
                        <div class="ew-net-card-head">
                            ${netAvatarHtml(p)}
                            <div class="ew-net-card-info">
                                <div class="ew-net-card-top">
                                    <h3>${escapeHtml(p.fullName)}</h3>
                                    <span class="ew-badge shortlisted">Sent</span>
                                </div>
                                <div class="ew-app-meta">${escapeHtml(p.roleDisplayName || p.role)}${p.city ? ' • ' + escapeHtml(p.city) : ''} • Awaiting mutual acceptance</div>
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
            netBox.innerHTML = connections.length ? '' : '<div class="ew-panel"><p>No mutual connections yet. Accept an incoming request or connect with a member below — chat unlocks once both members mutually accept.</p></div>';
            connections.forEach((p) => {
                const card = document.createElement('article');
                card.className = 'ew-net-card';
                card.innerHTML = `
                    <div class="ew-net-card-head net-profile-trigger" style="cursor:pointer;" title="Click to view profile">
                        ${netAvatarHtml(p)}
                        <div class="ew-net-card-info">
                            <div class="ew-net-card-top">
                                <h3>${escapeHtml(p.fullName)}</h3>
                                <span class="ew-badge accepted">Connected ✓</span>
                            </div>
                            <div class="ew-app-meta">${escapeHtml(p.roleDisplayName || p.role)}${p.city ? ' • ' + escapeHtml(p.city) : ''}</div>
                            <div class="ew-app-meta">${p.followersCount || 0} followers • ${p.likesCount || 0} likes</div>
                        </div>
                    </div>
                    <div class="ew-net-card-actions">
                        <button type="button" class="ew-btn ew-btn-primary ew-btn-sm chat-btn" data-ew-connect-user="${p.id}">🤝 Connected</button>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm view-profile-btn">Profile</button>
                        <button type="button" class="ew-btn ${p.liked ? 'ew-btn-primary' : 'ew-btn-outline'} ew-btn-sm like-btn">${p.liked ? '♥' : '♡'} ${p.likesCount || 0}</button>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm follow-btn">${p.following ? 'Unfollow' : 'Follow'}</button>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm remove-conn-btn">Remove</button>
                    </div>
                `;
                card.querySelector('.net-profile-trigger')?.addEventListener('click', () => openPersonModal(enrichPerson(p)));
                card.querySelector('.view-profile-btn')?.addEventListener('click', () => openPersonModal(enrichPerson(p)));
                card.querySelector('.like-btn').addEventListener('click', () => toggleLike(p));
                card.querySelector('.follow-btn').addEventListener('click', () => toggleFollow(p));
                card.querySelector('.chat-btn').addEventListener('click', (e) => {
                    if (window.EWWorkflowChat?.mutualConnect) {
                        window.EWWorkflowChat.mutualConnect({ targetUserId: Number(p.id) }, e.currentTarget);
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
            discBox.innerHTML = discover.length ? '' : '<div class="ew-panel"><p>All verified members are already in your network or pending requests.</p></div>';
            discover.forEach((p) => {
                const card = document.createElement('article');
                card.className = 'ew-net-card';
                card.innerHTML = `
                    <div class="ew-net-card-head net-profile-trigger" style="cursor:pointer;" title="Click to view profile">
                        ${netAvatarHtml(p)}
                        <div class="ew-net-card-info">
                            <div class="ew-net-card-top">
                                <h3>${escapeHtml(p.fullName)}</h3>
                                <span class="module-tag">${escapeHtml(p.roleDisplayName || p.role)}</span>
                            </div>
                            <div class="ew-app-meta">${escapeHtml(p.organizationName || p.professionalCategory || '')}${p.city ? ' • ' + escapeHtml(p.city) : ''}</div>
                            <div class="ew-app-meta">${p.followersCount || 0} followers</div>
                        </div>
                    </div>
                    <div class="ew-net-card-actions">
                        <button type="button" class="ew-btn ew-btn-primary ew-btn-sm connect-btn">Connect</button>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm view-profile-btn">Profile</button>
                        <button type="button" class="ew-btn ${p.following ? 'ew-btn-primary' : 'ew-btn-outline'} ew-btn-sm follow-btn">${p.following ? 'Following ✓' : 'Follow'}</button>
                    </div>
                `;
                card.querySelector('.net-profile-trigger')?.addEventListener('click', () => openPersonModal(enrichPerson(p)));
                card.querySelector('.view-profile-btn')?.addEventListener('click', () => openPersonModal(enrichPerson(p)));
                card.querySelector('.follow-btn').addEventListener('click', () => toggleFollow(p));
                card.querySelector('.connect-btn').addEventListener('click', () => sendConnectionRequest(p));
                discBox.appendChild(card);
            });
        }

        const catBox = $('#categories-grid');
        if (catBox) {
            const q = ($('#category-search')?.value || '').trim().toLowerCase();
            const city = $('#actor-dir-city-filter')?.value || 'all';
            const plan = ($('#actor-dir-plan-filter')?.value || 'all').toLowerCase();
            const activeChip = document.querySelector('[data-cat-filter].active')?.dataset?.catFilter || 'all';

            const dirSort = $('#actor-dir-sort')?.value || 'followers_desc';
            const filtered = sortPeople(talentDirectory.filter((d) => {
                const mQ = !q || [d.fullName, d.professionalCategory, d.city, d.bio].join(' ').toLowerCase().includes(q);
                const mC = city === 'all' || String(d.city || '').toLowerCase().includes(city.toLowerCase());
                const dPlan = String(d.planTier || 'FREE').toLowerCase();
                const mP = plan === 'all' || dPlan === plan;
                const mChip = activeChip === 'all'
                    || (activeChip === 'following' && d.following)
                    || (activeChip === 'liked' && d.liked)
                    || (activeChip === 'with-reels' && Array.isArray(d.videos) && d.videos.length > 0);
                return mQ && mC && mP && mChip;
            }), dirSort);

            catBox.innerHTML = filtered.length ? '' : '<div class="ew-panel"><p>No professionals match the current filters.</p></div>';
            filtered.forEach((p) => {
                const reels = Array.isArray(p.videos) ? p.videos : [];
                const previewReels = reels.slice(0, 2);
                const avatarHtml = p.profilePhotoUrl
                    ? `<img src="${escapeHtml(p.profilePhotoUrl)}" alt="${escapeHtml(p.fullName)}" class="ew-actor-avatar" style="width:48px;height:48px;border-radius:50%;flex-shrink:0;">`
                    : `<span class="ew-avatar-fallback" style="width:48px;height:48px;border-radius:50%;display:inline-flex;align-items:center;justify-content:center;font-weight:700;flex-shrink:0;">${escapeHtml((p.fullName || 'A').slice(0, 2).toUpperCase())}</span>`;

                const renderVideoThumb = (v) => {
                    const url = String(v.videoUrl || '');
                    const isFile = url.startsWith('/api/') || url.startsWith('/uploads/') || /\.(mp4|webm|ogg|mov|m4v)(\?.*)?$/i.test(url);
                    const vType = String(v.videoType || 'PORTFOLIO').toUpperCase();
                    const typeBadge = vType === 'COMPANY_PROMO'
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
                                <div style="margin-bottom:4px;">${typeBadge}</div>
                                <div style="font-weight:600;font-size:12px;">${escapeHtml(v.title || 'Showreel')}</div>
                                <div class="ew-app-meta" style="font-size:11px;">${escapeHtml(v.category || 'Showreel')}${v.durationLabel ? ' • ' + escapeHtml(v.durationLabel) : ''}</div>
                            </div>
                        </div>`;
                };

                const reelsHtml = previewReels.length ? `
                    <div class="ew-profile-videos-section" style="margin-top:10px;padding-top:10px;">
                        <div class="ew-profile-videos-header">
                            <strong style="font-size:12px;">Reels, Company &amp; Movie Promotions (${reels.length})</strong>
                            ${reels.length > 2 ? `<button type="button" class="ew-link-btn view-reels-link" style="font-size:12px;">See all ${reels.length} videos</button>` : ''}
                        </div>
                        <div class="ew-profile-videos-grid">
                            ${previewReels.map(renderVideoThumb).join('')}
                        </div>
                    </div>` : '<div class="ew-app-meta" style="margin-top:6px;">No reels or promotional videos uploaded yet.</div>';

                const card = document.createElement('article');
                card.className = 'ew-app-card ew-actor-card';
                card.style.flexDirection = 'column';
                card.style.alignItems = 'stretch';
                card.innerHTML = `
                    <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;flex-wrap:wrap;">
                        <div class="actor-card-trigger" style="display:flex;gap:12px;align-items:flex-start;flex:1;min-width:220px;cursor:pointer;" title="Click to view actor profile">
                            ${avatarHtml}
                            <div class="ew-app-info">
                                <h3 style="text-decoration:underline;text-decoration-color:rgba(190,18,60,0.35);text-underline-offset:3px;">${escapeHtml(p.fullName)} <span class="module-tag">${escapeHtml(p.professionalCategory || p.roleDisplayName)}</span></h3>
                                <div class="ew-app-meta">${escapeHtml(p.city || 'India')} • ${p.followersCount || 0} followers • ${p.likesCount || 0} likes • ${reels.length} reels</div>
                                ${p.bio ? `<p class="ew-app-note">${escapeHtml(p.bio)}</p>` : ''}
                            </div>
                        </div>
                        <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
                            <button type="button" class="ew-btn ew-btn-primary ew-btn-sm view-profile-btn">View Profile</button>
                            <button type="button" class="ew-btn ${p.liked ? 'ew-btn-primary' : 'ew-btn-outline'} ew-btn-sm like-btn">${p.liked ? '♥ Liked' : '♡ Like'} (${p.likesCount || 0})</button>
                            <button type="button" class="ew-btn ${p.following ? 'ew-btn-primary' : 'ew-btn-outline'} ew-btn-sm follow-btn">${p.following ? 'Following ✓' : 'Follow'}</button>
                            <button type="button" class="ew-btn ew-btn-outline ew-btn-sm reels-btn">Reels (${reels.length})</button>
                        </div>
                    </div>
                    ${reelsHtml}
                `;
                card.querySelector('.actor-card-trigger')?.addEventListener('click', () => openPersonModal(p));
                card.querySelector('.view-profile-btn')?.addEventListener('click', () => openPersonModal(p));
                card.querySelector('.like-btn').addEventListener('click', () => toggleLike(p));
                card.querySelector('.follow-btn').addEventListener('click', () => toggleFollow(p));
                card.querySelector('.reels-btn').addEventListener('click', () => openPersonModal(p));
                card.querySelector('.view-reels-link')?.addEventListener('click', () => openPersonModal(p));
                catBox.appendChild(card);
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
    }

    async function toggleLike(person) {
        const method = person.liked ? 'DELETE' : 'POST';
        await api(`/api/platform/like/${person.id}`, { method });
        await reloadNetworkAndDirectory();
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
            <div style="padding:10px 12px;border-radius:10px;border:1px solid rgba(148,163,184,0.22);background:rgba(15,23,42,0.04);">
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
            const url = `${window.location.origin}/dashboards/actors.html?actorId=${encodeURIComponent(person.id)}`;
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

    ['category-search', 'actor-dir-city-filter', 'actor-dir-plan-filter', 'actor-dir-sort'].forEach((id) => {
        const el = document.getElementById(id);
        el?.addEventListener(el.tagName === 'SELECT' ? 'change' : 'input', renderDirectoryAndNetwork);
    });
    document.querySelectorAll('[data-cat-filter]').forEach((chip) => {
        chip.addEventListener('click', () => {
            document.querySelectorAll('[data-cat-filter]').forEach((c) => c.classList.remove('active'));
            chip.classList.add('active');
            renderDirectoryAndNetwork();
        const sharedActorId = new URLSearchParams(window.location.search).get('actorId');
        if (sharedActorId && !state._openedSharedActor) {
            const target = (state.directory || []).find((d) => String(d.id) === String(sharedActorId));
            if (target) {
                state._openedSharedActor = true;
                openPersonModal(target);
            }
        }
        });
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
        state.brandInvitations = await api('/api/professional/brand-invitations').catch(() => state.brandInvitations);
        renderBrandInvitations();
        showToast(isBlockedByMe ? 'Account unblocked' : 'Account blocked');
        if (!isBlockedByMe) return;
        await refreshActiveChat().catch(() => {});
    });

    async function refreshActiveChat() {
        if (!state.activeChatPerson) return;
        const msgs = await api(`/api/platform/chat/${state.activeChatPerson.id}`);
        const box = $('#ew-chat-messages');
        box.innerHTML = msgs.length ? msgs.map((m) => `
            <div class="ew-chat-msg ${m.senderId === state.user?.id ? 'mine' : ''}">
                <strong>${escapeHtml(m.senderName)}</strong>
                <div>${escapeHtml(m.messageText)}</div>
                <small>${escapeHtml((m.sentAt || '').replace('T', ' ').slice(0, 16))}</small>
            </div>
        `).join('') : '<p class="ew-app-meta">No messages yet. Say hello to start the conversation.</p>';
        box.scrollTop = box.scrollHeight;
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
        if (state.activeChatPerson?.role === 'BRAND') {
            state.brandInvitations = await api('/api/professional/brand-invitations').catch(() => state.brandInvitations);
            renderBrandInvitations();
        }
    });

    // ==================== NOTIFICATIONS & ANNOUNCEMENTS ====================
    function renderNotifications() {
        const unread = state.notifications.filter((n) => !n.readFlag).length;
        $('#notif-dot') && ($('#notif-dot').hidden = unread === 0);
        const list = $('#notif-list');
        if (!list) return;
        const combined = [
            ...state.announcements.map((a) => ({ id: 'ann-' + a.id, title: 'Announcement: ' + a.title, message: a.message, readFlag: true, isAnnouncement: true })),
            ...state.notifications
        ];
        list.innerHTML = combined.length ? '' : '<p class="ew-app-meta">No notifications yet.</p>';
        combined.forEach((n) => {
            const row = document.createElement('div');
            row.className = `ew-notif-item ${n.readFlag ? '' : 'unread'}`;
            row.innerHTML = `<strong>${escapeHtml(n.title)}</strong><div>${escapeHtml(n.message)}</div>`;
            if (!n.isAnnouncement && !n.readFlag) {
                row.style.cursor = 'pointer';
                row.addEventListener('click', async () => {
                    await api(`/api/module-notifications/${n.id}/read`, { method: 'POST' });
                    state.notifications = await api('/api/module-notifications');
                    renderNotifications();
                });
            }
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
        const activeStatus = $('#plans-active-status');
        if (bannerTitle && active) bannerTitle.textContent = `You are on ${active.planName}`;
        if (activeStatus && active) activeStatus.textContent = `Active: ${active.planName}`;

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
                card.innerHTML = `
                    <span class="module-tag">${escapeHtml(p.tier)}${isDowngradeLocked ? ' · Locked' : ''}</span>
                    <h3>${escapeHtml(p.planName)}</h3>
                    <div class="ew-plan-price">₹${price.toLocaleString('en-IN', { minimumFractionDigits: price % 1 ? 2 : 0, maximumFractionDigits: 2 })} <span>${cycleSuffixMap[proBillingCycle] || '/ month'}${price > 0 ? ' + GST' : ''}</span></div>
                    <ul class="ew-plan-features">${(p.features || []).map((f) => `<li>${escapeHtml(f)}</li>`).join('')}</ul>
                    <button type="button" class="ew-btn ${(isCurrent || isDowngradeLocked) ? 'ew-btn-outline' : 'ew-btn-primary'} ew-btn-sm" ${(isCurrent || isDowngradeLocked) ? 'disabled' : ''}>
                        ${escapeHtml(btnLabel)}
                    </button>
                `;
                const btn = card.querySelector('button');
                btn.addEventListener('click', async () => {
                    if (isDowngradeLocked) return;
                    try {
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
                        state.subData = await api('/api/subscriptions/my');
                        renderPlans();
                        renderKpisAndUsage();
                        renderCareerTools();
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
                ['Profile & Media Kit', '✓ Standard', '✓ Verified Kit', '✓ Priority Verified'],
                ['Brand Collaboration Invites', 'Unlimited', 'Unlimited', 'Priority Placement'],
                ['Showreel Uploads', '5 Clips', '20 Clips', '50 Clips']
            ]
            : [
                ['Audition Applications', '5 / mo', '25 / mo', 'Unlimited'],
                ['Showreel Uploads', '5 Videos', '20 Videos', '50 Videos'],
                ['Priority Casting Boost', '—', '✓', '✓ Top Placement']
            ];
        tbody.innerHTML = rows.map((r) => `<tr>${r.map((c) => `<td>${escapeHtml(c)}</td>`).join('')}</tr>`).join('');
    }

    function getAuditionPracticeUsage() {
        const u = state.user || {};
        const monthKey = new Date().toISOString().slice(0, 7);
        const storeKey = `ew_aud_practice_${u.id || 'me'}_${monthKey}`;
        const used = Number(localStorage.getItem(storeKey) || '0');
        const limit = activeLimits().tier === 'PRO' ? 20 : 5;
        return { storeKey, used, limit };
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

        box.innerHTML = `
            <article class="ew-panel ew-opp-card" data-ct-card="ct-open-builder" style="cursor:pointer;">
                <span class="module-tag">AI PORTFOLIO BUILDER</span>
                <h3>Smart Bio &amp; Pitch Generator</h3>
                <p>Generate a casting-ready bio and showreel pitch from your category (${escapeHtml(u.professionalCategory || 'Talent')}) &amp; experience.</p>
                <button type="button" id="ct-open-builder" class="ew-btn ew-btn-primary ew-btn-sm">Launch AI Portfolio Builder</button>
            </article>
            <article class="ew-panel ew-opp-card" data-ct-card="ct-open-analytics" style="cursor:pointer;">
                <span class="module-tag">PORTFOLIO ANALYTICS</span>
                <h3>${pct}% Readiness • ${shortlistedApps}/${totalApps} Shortlisted</h3>
                <p>Videos: ${state.videos.length}/${lim.videoLimit} • Shortlist Rate: ${totalApps ? Math.round((shortlistedApps / totalApps) * 100) : 0}%.</p>
                <button type="button" id="ct-open-analytics" class="ew-btn ew-btn-outline ew-btn-sm">View Full Analytics</button>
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
        `;

        const showInWorkspace = (html) => {
            if (!ws) return;
            ws.innerHTML = `<div class="ew-panel" style="border-top:3px solid var(--ew-crimson);padding:20px;">${html}</div>`;
            ws.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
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

        $('#ct-open-analytics')?.addEventListener('click', () => {
            const conv = totalApps ? Math.round((shortlistedApps / totalApps) * 100) : 0;
            const storagePct = lim.videoLimit ? Math.min(100, Math.round((state.videos.length / lim.videoLimit) * 100)) : 0;
            showInWorkspace(`
                <div class="ew-bridge-head"><div><h3>Portfolio Analytics</h3><span class="ew-bridge-sub">Live performance &amp; readiness metrics across your Entertainment World workspace</span></div></div>
                <div class="ew-inv-summary-strip" style="margin-top:12px;">
                    <div class="ew-inv-stat"><div class="ew-inv-stat-val">${pct}%</div><div class="ew-inv-stat-lbl">Profile Completeness</div></div>
                    <div class="ew-inv-stat"><div class="ew-inv-stat-val">${conv}%</div><div class="ew-inv-stat-lbl">Shortlist Rate (${shortlistedApps}/${totalApps})</div></div>
                    <div class="ew-inv-stat"><div class="ew-inv-stat-val">${storagePct}%</div><div class="ew-inv-stat-lbl">Reel Quota Used (${state.videos.length}/${lim.videoLimit})</div></div>
                </div>
                <p class="ew-app-meta" style="margin-top:8px;">Tip: ${pct < 100 ? 'Complete all 6 profile sections (photo, phone, city, bio, category, name) to boost casting shortlist ranking.' : 'Your profile is 100% complete! Keep uploading fresh audition clips to stay top-ranked.'}</p>
            `);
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
                <div id="aipr-script" class="ew-panel" style="background:#fcfaf7;margin-top:10px;padding:14px;">${escapeHtml(prompts.drama)}</div>
                <div id="aipr-video-wrap" style="margin-top:12px;display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:12px;">
                    <div class="ew-panel" style="padding:10px;background:#0f1014;color:#fff;">
                        <small id="aipr-cam-status" style="display:block;margin-bottom:6px;color:#cbd5e1;">Opening live camera preview...</small>
                        <video id="aipr-live-video" autoplay muted playsinline style="width:100%;border-radius:10px;background:#111;max-height:240px;object-fit:cover;"></video>
                    </div>
                    <div id="aipr-playback-box" class="ew-panel" style="padding:10px;background:#0f1014;color:#fff;" hidden>
                        <small style="display:block;margin-bottom:6px;color:#cbd5e1;">Recorded Self-Tape Playback</small>
                        <video id="aipr-play-video" controls style="width:100%;border-radius:10px;background:#111;max-height:240px;object-fit:cover;"></video>
                        <a id="aipr-dl" class="ew-btn ew-btn-outline ew-btn-sm" style="margin-top:8px;display:inline-flex;background:#fff;" download="self-tape.webm">Download Self-Tape</a>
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
                    <div class="ew-panel" style="background:#fcfaf7;border:1px solid var(--ew-border);border-left:4px solid var(--ew-crimson);padding:16px;">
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

        box.querySelectorAll('[data-ct-card]').forEach((card) => {
            card.addEventListener('click', (e) => {
                if (e.target.closest('button')) return;
                document.getElementById(card.dataset.ctCard)?.click();
            });
        });
    }

    function renderComplaints() {
        const list = $('#complaints-list');
        const badge = $('#support-nav-badge');
        const countLabel = $('#complaints-count-label');
        const openCount = state.complaints.filter((c) => String(c.status || '').toUpperCase() !== 'RESOLVED').length;
        if (badge) badge.textContent = String(openCount);
        if (countLabel) countLabel.textContent = `${state.complaints.length} tickets`;
        if (!list) return;
        list.innerHTML = state.complaints.length ? state.complaints.map((c) => `
            <article class="ew-app-card">
                <div class="ew-app-info">
                    <h3>${escapeHtml(c.subject)}</h3>
                    <div class="ew-app-meta">Submitted ${escapeHtml((c.createdAt || '').replace('T', ' ').slice(0, 16))}</div>
                    <p class="ew-app-note">${escapeHtml(c.description || '')}</p>
                    ${c.adminResponse ? `<div class="ew-app-meta">Admin Response: ${escapeHtml(c.adminResponse)}</div>` : ''}
                </div>
                <span class="ew-badge ${c.status === 'RESOLVED' ? 'shortlisted' : 'audition'}">${escapeHtml(c.status)}</span>
            </article>
        `).join('') : '<div class="ew-panel"><p>No support tickets submitted yet.</p></div>';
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
            body: JSON.stringify({ subject: `[${cat} · ${pri}] ${subj}`, description: desc })
        });
        e.target.reset();
        state.complaints = await api('/api/platform/support');
        renderComplaints();
        showToast('Support ticket submitted to Super Admin');
    });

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

    function renderCastingStudiosShowcase(forceRefresh = false) {
        if (!window.EWCastingShowcase) return;
        const appliedIds = new Set(state.applications.map((a) => String(a.backendProjectId)));
        const sharedOpts = {
            allowApply: true,
            appliedProjectIds: appliedIds,
            forceRefresh,
            onApplied: async () => {
                await Promise.all([loadApplications(), loadOverview()]);
                renderOpportunities();
                renderOverviewOpportunities();
                showToast('Application submitted to casting studio');
            }
        };
        const ovBox = $('#overview-casting-studios');
        if (ovBox) {
            window.EWCastingShowcase.renderStudiosGrid(ovBox, { ...sharedOpts, limit: 4 });
        }
        const fullBox = $('#casting-studios-list');
        if (fullBox) {
            window.EWCastingShowcase.renderStudiosGrid(fullBox, {
                ...sharedOpts,
                forceRefresh: false,
                searchQuery: $('#studios-search')?.value || ''
            });
        }
    }

    $('#studios-refresh-btn')?.addEventListener('click', async () => {
        await refreshLiveWorkflow();
        showToast('Studios & movies refreshed');
    });
    $('#studios-search')?.addEventListener('input', () => renderCastingStudiosShowcase(false));

    async function refreshLiveWorkflow() {
        const [ov, opps, apps, evApps, auds, evs, brs, revs, net] = await Promise.all([
            api('/api/professional/overview'),
            api('/api/workflow/opportunities').catch(() => state.opportunities || []),
            api('/api/workflow/professional/applications').catch(() => state.applications || []),
            api('/api/professional/events/applications').catch(() => state.eventApplications || []),
            api('/api/professional/audition-invitations').catch(() => state.auditionInvitations || []),
            api('/api/professional/event-invitations').catch(() => state.eventInvitations || []),
            api('/api/professional/brand-invitations').catch(() => state.brandInvitations || []),
            api('/api/platform/reviews/my').catch(() => state.myReviews || []),
            api('/api/platform/network').catch(() => state.network)
        ]);
        state.overview = ov;
        state.opportunities = opps;
        state.applications = apps;
        state.eventApplications = evApps;
        state.auditionInvitations = auds;
        state.eventInvitations = evs;
        state.brandInvitations = brs;
        state.myReviews = revs;
        state.network = net;
        renderKpisAndUsage();
        renderOverviewOpportunities();
        renderOpportunities();
        renderCastingStudiosShowcase(true);
        renderApplicationsLists();
        updateInvitationBadges();
        renderAuditionInvitations();
        renderEventInvitations();
        renderBrandInvitations();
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

    async function loadAllData() {
        const [ov, opps, apps, evApps, auds, evs, brs, wish, dir, net, revs, vids, avail, notifs, anns, tix, subs] = await Promise.all([
            api('/api/professional/overview'),
            api('/api/workflow/opportunities').catch(() => []),
            api('/api/workflow/professional/applications').catch(() => []),
            api('/api/professional/events/applications').catch(() => []),
            api('/api/professional/audition-invitations').catch(() => []),
            api('/api/professional/event-invitations').catch(() => []),
            api('/api/professional/brand-invitations').catch(() => []),
            api('/api/platform/wishlist').catch(() => []),
            api('/api/platform/directory').catch(() => []),
            api('/api/platform/network').catch(() => ({ connections: [], incomingRequests: [], outgoingRequests: [], discover: [] })),
            api('/api/platform/reviews/my').catch(() => []),
            api('/api/professional/videos').catch(() => []),
            api('/api/professional/availability').catch(() => []),
            api('/api/module-notifications').catch(() => []),
            api('/api/platform/announcements').catch(() => []),
            api('/api/platform/support').catch(() => []),
            api('/api/subscriptions/my').catch(() => ({}))
        ]);

        state.overview = ov;
        if (ov.profile) state.user = ov.profile;
        state.opportunities = opps;
        state.applications = apps;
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

        syncProfileToUi();
        renderPlans();
        renderKpisAndUsage();
        renderApplicationsLists();
        renderOverviewOpportunities();
        renderOpportunities();
        renderCastingStudiosShowcase(true);
        updateInvitationBadges();
        renderAuditionInvitations();
        renderEventInvitations();
        renderBrandInvitations();
        renderWishlist();
        renderDirectoryAndNetwork();
        const sharedActorId = new URLSearchParams(window.location.search).get('actorId');
        if (sharedActorId && !state._openedSharedActor) {
            const target = (state.directory || []).find((d) => String(d.id) === String(sharedActorId));
            if (target) {
                state._openedSharedActor = true;
                openPersonModal(target);
            }
        }
        renderAvailabilityCalendar();
        renderVideos();
        renderNotifications();
        renderComplaints();
        renderCareerTools();
        initMyPaymentsBindings();
        loadAllMyPayments().catch(() => {});
        startRealtimeSync();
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

    window.addEventListener('ew:workflow-updated', async () => {
        try {
            const [ov, apps, auds, evs, brs] = await Promise.all([
                api('/api/professional/overview').catch(() => null),
                api('/api/workflow/professional/applications').catch(() => null),
                api('/api/professional/audition-invitations').catch(() => null),
                api('/api/professional/event-invitations').catch(() => null),
                api('/api/professional/brand-invitations').catch(() => null)
            ]);
            if (ov) state.overview = ov;
            if (Array.isArray(apps)) state.applications = apps;
            if (Array.isArray(auds)) state.auditionInvitations = auds;
            if (Array.isArray(evs)) state.eventInvitations = evs;
            if (Array.isArray(brs)) state.brandInvitations = brs;
            renderKpisAndUsage();
            renderApplicationsLists();
            updateInvitationBadges();
            renderAuditionInvitations();
            renderEventInvitations();
            renderBrandInvitations();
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
                    if (Array.isArray(apps)) {
                        const appSig = apps.map((a) => `${a.applicationId}:${a.status}:${a.updatedAt || ''}:${a.completed ? 1 : 0}`).join('|');
                        if (appSig !== lastAppSig) {
                            lastAppSig = appSig;
                            state.applications = apps;
                            if (!isEditing || activePanel !== 'applications') {
                                renderApplicationsLists();
                            }
                        }
                    }
                }
                if (activePanel === 'event-invitations' || forceActive || tick % 3 === 0) {
                    const [evs, brs] = await Promise.all([
                        api('/api/professional/event-invitations').catch(() => null),
                        api('/api/professional/brand-invitations').catch(() => null)
                    ]);
                    const evList = Array.isArray(evs) ? evs : (state.eventInvitations || []);
                    const brList = Array.isArray(brs) ? brs : (state.brandInvitations || []);
                    const invSig = evList.map((e) => `E${e.id}:${e.status}:${e.counterOfferFee || ''}`).join('|')
                        + '||' + brList.map((b) => `B${b.id}:${b.status}:${b.negotiatedPrice || ''}`).join('|');
                    if (invSig !== lastInvSig) {
                        lastInvSig = invSig;
                        if (Array.isArray(evs)) state.eventInvitations = evs;
                        if (Array.isArray(brs)) state.brandInvitations = brs;
                        updateInvitationBadges();
                        renderEventInvitations();
                        renderBrandInvitations();
                    }
                }
                if ((activePanel === 'contracts' || activePanel === 'movie-contracts' || activePanel === 'event-contracts' || activePanel === 'movie-promotions' || activePanel === 'applications' || activePanel === 'dashboard') && !isEditing) {
                    if (typeof window.refreshProLiveCastingPanel === 'function') {
                        window.refreshProLiveCastingPanel();
                    }
                    if (activePanel === 'dashboard' || activePanel === 'movie-contracts' || activePanel === 'event-contracts') {
                        loadOverview().catch(() => {});
                    }
                    if (activePanel === 'contracts' || activePanel === 'movie-contracts' || activePanel === 'event-contracts') {
                        window.__ewReloadEventContracts?.();
                        window.__ewReloadBrandContracts?.();
                    }
                }
                if (activePanel === 'my-payments' && !isEditing) {
                    loadAllMyPayments().catch(() => {});
                }
                if (activePanel === 'network' || activePanel === 'categories' || tick % 3 === 0) {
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

    function openPaymentDetailModal(paymentId) {
        const modal = $('#ew-payment-detail-modal');
        if (!modal) return;
        const p = (state.myPayments?.payments || []).find((item) => String(item.id) === String(paymentId));
        if (!p) return;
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
        if (subEl) subEl.textContent = `${p.payerName || 'Client'} • Ref: ${p.reference || '—'}`;
        if (bodyEl) {
            const dtText = fmtPayDateTime(p.paymentDateTime, p.paymentDate);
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
        const listEl = $('#my-payments-list');
        if (listEl && !listEl.dataset.bound) {
            listEl.dataset.bound = '1';
            listEl.addEventListener('click', (e) => {
                const invBtn = e.target.closest('[data-pay-dl-inv]');
                if (invBtn) {
                    const p = (state.myPayments?.payments || []).find((x) => String(x.id) === String(invBtn.dataset.payDlInv));
                    if (p && window.EWInvoicePdf) {
                        window.EWInvoicePdf.download({
                            invoiceNumber: p.reference || `INV-PRO-${p.id}`,
                            title: p.title || `${p.sourceLabel || p.source} Payment`,
                            billingCycle: p.paymentMethod || p.paymentType || 'PAYMENT',
                            amountPaid: Number(p.paidAmount || p.totalAmount || 0),
                            totalPaid: Number(p.paidAmount || p.totalAmount || 0),
                            status: p.paymentStatus || 'PAID',
                            paymentReference: p.reference || '',
                            createdAt: p.paymentDateTime || p.paymentDate || new Date().toISOString().slice(0, 10),
                            customerName: state.user?.fullName || 'Professional',
                            customerEmail: state.user?.email || '',
                            customerRole: state.user?.professionalCategory || 'Professional'
                        });
                    }
                    return;
                }
                const btn = e.target.closest('[data-pay-detail-id]');
                if (btn) openPaymentDetailModal(btn.dataset.payDetailId);
            });
        }
        const payModal = $('#ew-payment-detail-modal');
        if (payModal && !payModal.dataset.bound) {
            payModal.dataset.bound = '1';
            $('#ew-payment-detail-close')?.addEventListener('click', () => { payModal.hidden = true; });
            $('#ew-pay-detail-ok')?.addEventListener('click', () => { payModal.hidden = true; });
            payModal.addEventListener('click', (e) => {
                if (e.target === payModal) payModal.hidden = true;
            });
        }
    }

    async function loadAllMyPayments(showFeedback = false) {
        const data = await api('/api/professional/payments');
        state.myPayments = {
            summary: data?.summary || null,
            payments: Array.isArray(data?.payments) ? data.payments : []
        };
        const navBadge = $('#my-payments-nav-badge');
        if (navBadge) {
            const count = state.myPayments.payments.length;
            navBadge.textContent = String(count);
            navBadge.hidden = count === 0;
        }
        renderMyPayments();
        if (showFeedback) showToast('Payments ledger refreshed.');
    }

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
            bySource: {}
        };
        const allItems = state.myPayments?.payments || [];

        summaryEl.innerHTML = `
            <div class="ew-kpi-card ew-pay-kpi-card is-paid">
                <div class="ew-pay-kpi-top">
                    <span class="ew-kpi-label">Total Paid (All Sources)</span>
                    <span class="ew-pay-kpi-dot"></span>
                </div>
                <strong class="ew-kpi-value ew-pay-kpi-val">${fmtInrPay(summary.totalPaidInr)}</strong>
                <span class="ew-kpi-sub">${Number(summary.totalRecords || 0)} payment records</span>
            </div>
            <div class="ew-kpi-card ew-pay-kpi-card is-advance">
                <div class="ew-pay-kpi-top">
                    <span class="ew-kpi-label">Advance Paid</span>
                    <span class="ew-pay-kpi-dot"></span>
                </div>
                <strong class="ew-kpi-value ew-pay-kpi-val">${fmtInrPay(summary.advancePaidInr)}</strong>
                <span class="ew-kpi-sub">Upfront / booking advances</span>
            </div>
            <div class="ew-kpi-card ew-pay-kpi-card is-full">
                <div class="ew-pay-kpi-top">
                    <span class="ew-kpi-label">Full Payments Paid</span>
                    <span class="ew-pay-kpi-dot"></span>
                </div>
                <strong class="ew-kpi-value ew-pay-kpi-val">${fmtInrPay(summary.fullPaidInr)}</strong>
                <span class="ew-kpi-sub">Settled in full</span>
            </div>
            <div class="ew-kpi-card ew-pay-kpi-card is-pending">
                <div class="ew-pay-kpi-top">
                    <span class="ew-kpi-label">Pending Balance</span>
                    <span class="ew-pay-kpi-dot"></span>
                </div>
                <strong class="ew-kpi-value ew-pay-kpi-val">${fmtInrPay(summary.pendingInr)}</strong>
                <span class="ew-kpi-sub">Total contracted ${fmtInrPay(summary.totalContractedInr)}</span>
            </div>`;

        const bySrc = summary.bySource || {};
        const srcMeta = [
            { key: 'EVENTS', title: 'Events', cls: 'is-events' },
            { key: 'BRANDS', title: 'Brands & Campaigns', cls: 'is-brands' },
            { key: 'MOVIES', title: 'Movies & Casting', cls: 'is-movies' }
        ];
        sourcesEl.innerHTML = srcMeta.map(({ key, title, cls }) => {
            const s = bySrc[key] || { count: 0, totalInr: 0, advancePaidInr: 0, paidInr: 0, pendingInr: 0 };
            const totalBase = Number(s.paidInr || 0) + Number(s.pendingInr || 0);
            const pct = totalBase > 0 ? Math.min(100, Math.round((Number(s.paidInr || 0) / totalBase) * 100)) : 0;
            return `
                <div class="ew-panel ew-pay-source-card ${cls}">
                    <div class="ew-pay-source-head">
                        <strong class="ew-pay-source-title">${title}</strong>
                        <span class="ew-badge neutral">${Number(s.count || 0)} items</span>
                    </div>
                    <div class="ew-pay-source-stats">
                        <div class="ew-pay-source-stat">
                            <span>Advance Paid</span>
                            <strong class="is-advance">${fmtInrPay(s.advancePaidInr)}</strong>
                        </div>
                        <div class="ew-pay-source-stat">
                            <span>Total Paid</span>
                            <strong class="is-paid">${fmtInrPay(s.paidInr)}</strong>
                        </div>
                        <div class="ew-pay-source-stat">
                            <span>Pending</span>
                            <strong class="is-pending">${fmtInrPay(s.pendingInr)}</strong>
                        </div>
                    </div>
                    <div class="ew-pay-source-progress" title="${pct}% settled">
                        <div class="ew-pay-source-bar" style="width:${pct}%;"></div>
                    </div>
                </div>`;
        }).join('');

        const srcFilter = String(state.filters.paySource || 'ALL').toUpperCase();
        const statusFilter = String(state.filters.payStatus || 'ALL').toUpperCase();
        const q = String(state.filters.paySearch || '').trim().toLowerCase();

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
            if (normSt === 'ADVANCE_PAID') return 'ADVANCE PAYMENT';
            if (normSt === 'PARTIALLY_PAID') return 'PARTIAL PAYMENT';
            if (normSt === 'PAID') return 'FULL PAYMENT';
            return String(normSt || '').replace(/_/g, ' ');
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
            if (q && ![p.sourceLabel, p.payerName, p.title, p.reference, p.paymentType, p.paymentStatus, statusLabel(st), p.notes].join(' ').toLowerCase().includes(q)) return false;
            return true;
        });

        if (!filtered.length) {
            listEl.innerHTML = `
                <div class="ew-pay-empty">
                    <div class="ew-pay-empty-icon" aria-hidden="true">₹</div>
                    <strong>No payments found for this filter</strong>
                    <p>Payments from Events, Brands, and Movies will appear here automatically.</p>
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

        listEl.innerHTML = `
            <div class="ew-table-wrap ew-pay-table-wrap">
                <table class="ew-table ew-pay-table">
                    <thead>
                        <tr>
                            <th>Source</th>
                            <th>Project / Event / Campaign</th>
                            <th>Payment Type</th>
                            <th class="is-num">Total</th>
                            <th class="is-num">Advance</th>
                            <th class="is-num">Paid</th>
                            <th class="is-num">Pending</th>
                            <th>Status</th>
                            <th>Method</th>
                            <th>Paid Date &amp; Time</th>
                            <th class="is-action">Details</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${filtered.map((p) => {
                            const dtFormatted = fmtPayDateTime(p.paymentDateTime, p.paymentDate);
                            const dtParts = dtFormatted.includes(',') ? dtFormatted.split(',') : [dtFormatted, ''];
                            return `
                            <tr>
                                <td><span class="ew-pay-source-pill ${sourcePillCls(p.source)}">${escapeHtml(p.sourceLabel || p.source)}</span></td>
                                <td class="ew-pay-project-cell">
                                    <strong class="ew-pay-project-title">${escapeHtml(p.title)}</strong>
                                    <div class="ew-pay-project-meta">${escapeHtml(p.payerName)} • Ref: ${escapeHtml(p.reference || '—')}</div>
                                    ${p.notes && p.notes !== p.title ? `<div class="ew-pay-project-notes">${escapeHtml(p.notes)}</div>` : ''}
                                </td>
                                <td class="ew-pay-type-cell">${escapeHtml(p.paymentType || '—')}</td>
                                <td class="is-num ew-pay-amt-total">${fmtInrPay(p.totalAmount)}</td>
                                <td class="is-num ew-pay-amt-advance">${fmtInrPay(p.advancePaidAmount ?? 0)}</td>
                                <td class="is-num ew-pay-amt-paid">${fmtInrPay(p.paidAmount)}</td>
                                <td class="is-num ew-pay-amt-pending">${fmtInrPay(p.pendingAmount)}</td>
                                <td><span class="ew-badge ${badgeCls(normPayStatus(p))}">${escapeHtml(statusLabel(normPayStatus(p)))}</span></td>
                                <td class="ew-pay-method-cell">${escapeHtml(p.paymentMethod || '—')}</td>
                                <td class="ew-pay-date-cell">
                                    <strong>${escapeHtml(dtParts[0].trim())}</strong>${dtParts[1] ? `<div>${escapeHtml(dtParts[1].trim())}</div>` : ''}
                                </td>
                                <td class="is-action"><div style="display:flex;gap:6px;flex-wrap:wrap;"><button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-pay-detail-id="${escapeHtml(p.id)}">View</button><button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-pay-dl-inv="${escapeHtml(p.id)}">⬇ Invoice</button></div></td>
                            </tr>`;
                        }).join('')}
                    </tbody>
                </table>
            </div>`;
    }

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
