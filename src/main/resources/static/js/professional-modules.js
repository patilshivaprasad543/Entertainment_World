(() => {
    'use strict';

    const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[c]));

    const money = (v) => `₹${Number(v || 0).toLocaleString('en-IN')}`;

    const formatDt = (raw) => {
        const s = String(raw || '').trim();
        if (!s) return '';
        const d = /^\d{4}-\d{2}-\d{2}$/.test(s) ? new Date(`${s}T00:00:00`) : new Date(s);
        if (Number.isNaN(d.getTime())) return s.replace('T', ' ').slice(0, 16);
        const datePart = d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
        return /T\d{2}:\d{2}/.test(s)
            ? `${datePart}, ${d.toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit', hour12: true })}`
            : datePart;
    };

    function toast(msg) {
        const el = document.getElementById('ew-toast');
        if (!el) return;
        el.textContent = msg;
        el.hidden = false;
        clearTimeout(window.__ewProModToastTimer);
        window.__ewProModToastTimer = setTimeout(() => { el.hidden = true; }, 3000);
    }

    async function api(url, options = {}) {
        const res = await fetch(url, { credentials: 'same-origin', ...options });
        if (res.status === 401) {
            window.location.href = document.body.dataset.login || '/unified-login.html';
            throw new Error('Authentication required');
        }
        const ct = res.headers.get('content-type') || '';
        const data = ct.includes('application/json') ? await res.json().catch(() => ({})) : {};
        if (!res.ok) {
            throw new Error(data?.message || data?.error || `Request failed (${res.status})`);
        }
        return data;
    }

    function setBadge(id, count, hideWhenZero = true) {
        const el = document.getElementById(id);
        if (!el) return;
        const n = Number(count || 0);
        el.textContent = String(n);
        if (hideWhenZero) el.hidden = n <= 0;
    }

    function statusBadgeClass(status) {
        const s = String(status || '').toUpperCase();
        if (['ACCEPTED', 'CONFIRMED', 'COMPLETED', 'ATTENDED', 'PAID', 'APPROVED'].includes(s)) return 'accepted';
        if (['REJECTED', 'DECLINED', 'CANCELLED', 'BLOCKED'].includes(s)) return 'rejected';
        if (['ON_HOLD', 'RESCHEDULED', 'RESCHEDULE_REQUESTED', 'REVISION_REQUESTED', 'PARTIALLY_PAID'].includes(s)) return 'shortlisted';
        return 'pending';
    }

    const state = {
        scheduleFilter: 'ALL',
        notifFilter: 'ALL'
    };

    // ==================== 1. MY SCHEDULE & SHOOTS ====================
    async function loadScheduleView() {
        const root = document.getElementById('pro-schedule-root');
        if (!root) return;
        const [shoots, audInv, liveAuds, evAssign, avail] = await Promise.all([
            api('/api/professional/casting/shoot-schedules').catch(() => []),
            api('/api/professional/audition-invitations').catch(() => []),
            api('/api/professional/casting/auditions').catch(() => []),
            api('/api/professional/events/assignments').catch(() => ({ bookings: [], schedules: [] })),
            api('/api/professional/availability').catch(() => [])
        ]);

        const shootList = Array.isArray(shoots) ? shoots : [];
        const activeAuds = [...(Array.isArray(audInv) ? audInv : []), ...(Array.isArray(liveAuds) ? liveAuds : [])]
            .filter((a) => !['DECLINED', 'CANCELLED', 'REJECTED'].includes(String(a.status || '').toUpperCase()));
        const evBookings = Array.isArray(evAssign?.bookings) ? evAssign.bookings : [];
        const evScheds = Array.isArray(evAssign?.schedules) ? evAssign.schedules : [];
        const availDays = (Array.isArray(avail) ? avail : []).filter((d) => d.status === 'AVAILABLE').length;
        const blockedDays = (Array.isArray(avail) ? avail : []).filter((d) => d.status !== 'AVAILABLE').length;

        const totalSchedule = shootList.length + activeAuds.length + evBookings.length + evScheds.length;
        setBadge('schedule-nav-badge', totalSchedule);

        const showAll = state.scheduleFilter === 'ALL';
        const showShoots = showAll || state.scheduleFilter === 'SHOOTS';
        const showAuds = showAll || state.scheduleFilter === 'AUDITIONS';
        const showEvents = showAll || state.scheduleFilter === 'EVENTS';

        root.innerHTML = `
            <div class="ew-page-header">
                <div>
                    <h1>My Schedule &amp; Shoots</h1>
                    <p class="ew-page-subtitle">Unified call sheets, confirmed auditions, event schedules, and calendar availability</p>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;">
                    <button type="button" id="pro-sched-edit-avail" class="ew-btn ew-btn-outline ew-btn-sm">Edit Availability Calendar</button>
                    <button type="button" id="pro-sched-refresh" class="ew-btn ew-btn-primary ew-btn-sm">Refresh</button>
                </div>
            </div>

            <div class="ew-inv-summary-strip" style="margin-bottom:14px;">
                <div class="ew-inv-stat"><div class="ew-inv-stat-val">${shootList.length}</div><div class="ew-inv-stat-lbl">Shoot Call Sheets</div></div>
                <div class="ew-inv-stat"><div class="ew-inv-stat-val">${activeAuds.length}</div><div class="ew-inv-stat-lbl">Active Audition Slots</div></div>
                <div class="ew-inv-stat"><div class="ew-inv-stat-val">${evBookings.length + evScheds.length}</div><div class="ew-inv-stat-lbl">Event Assignments</div></div>
                <div class="ew-inv-stat"><div class="ew-inv-stat-val">${availDays} / ${blockedDays}</div><div class="ew-inv-stat-lbl">Avail / Blocked Days</div></div>
            </div>

            <div class="ew-chip-row" style="margin-bottom:16px;">
                <button type="button" class="ew-chip ${state.scheduleFilter === 'ALL' ? 'active' : ''}" data-sched-f="ALL">All Schedule (${totalSchedule})</button>
                <button type="button" class="ew-chip ${state.scheduleFilter === 'SHOOTS' ? 'active' : ''}" data-sched-f="SHOOTS">Shoot Call Sheets (${shootList.length})</button>
                <button type="button" class="ew-chip ${state.scheduleFilter === 'AUDITIONS' ? 'active' : ''}" data-sched-f="AUDITIONS">Auditions (${activeAuds.length})</button>
                <button type="button" class="ew-chip ${state.scheduleFilter === 'EVENTS' ? 'active' : ''}" data-sched-f="EVENTS">Event Assignments (${evBookings.length + evScheds.length})</button>
            </div>

            ${showShoots ? `
                <div class="ew-section">
                    <div class="ew-section-head">
                        <h2 class="ew-section-title">Confirmed Movie Shoot Call Sheets</h2>
                        <span class="ew-meta-note">${shootList.length} Shoot Day(s)</span>
                    </div>
                    <div class="ew-grid-2">
                        ${shootList.map((s) => `
                            <article class="ew-panel">
                                <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;margin-bottom:6px;">
                                    <strong>${esc(s.projectTitle || 'Production')}</strong>
                                    <span class="ew-badge ${statusBadgeClass(s.status)}">${esc(s.status || 'SCHEDULED')}</span>
                                </div>
                                <div class="ew-app-meta">${esc(s.companyName || 'Casting Studio')} • <strong>${esc(s.sceneTitle || 'Shoot Day')}</strong></div>
                                <div class="ew-app-meta" style="margin-top:6px;">Date: <strong>${esc(formatDt(s.scheduleDate))}</strong> (${esc(s.callTime || 'TBD')} – ${esc(s.wrapTime || 'TBD')})</div>
                                <div class="ew-app-meta">Location: ${esc(s.locationName || 'TBD')}${s.locationAddress ? ` — ${esc(s.locationAddress)}` : ''}</div>
                                ${s.sceneNotes ? `<p class="ew-app-note" style="margin-top:6px;">${esc(s.sceneNotes)}</p>` : ''}
                            </article>`).join('') || '<div class="ew-panel"><p class="ew-app-meta" style="margin:0;">No confirmed movie shoot call sheets assigned yet.</p></div>'}
                    </div>
                </div>` : ''}

            ${showAuds ? `
                <div class="ew-section" style="margin-top:18px;">
                    <div class="ew-section-head">
                        <h2 class="ew-section-title">Audition Slots</h2>
                        <button type="button" class="ew-link-btn" data-goto-view="audition-invitations">Manage in Audition Invites &rarr;</button>
                    </div>
                    <div class="ew-grid-2">
                        ${activeAuds.map((a) => `
                            <article class="ew-panel">
                                <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;margin-bottom:6px;">
                                    <strong>${esc(a.projectTitle || 'Audition')}</strong>
                                    <span class="ew-badge ${statusBadgeClass(a.status)}">${esc(String(a.status || '').replaceAll('_', ' '))}</span>
                                </div>
                                <div class="ew-app-meta">${esc(a.companyName || 'Studio')}${a.roleName ? ` • Role: ${esc(a.roleName)}` : ''}</div>
                                <div class="ew-app-meta" style="margin-top:4px;">${esc(formatDt(a.auditionDate))} ${esc(a.auditionTime || '')} • ${esc(a.auditionMode || 'Audition')}</div>
                                <div class="ew-app-meta">${esc(a.locationOrLink || 'Location / Link TBD')}</div>
                            </article>`).join('') || '<div class="ew-panel"><p class="ew-app-meta" style="margin:0;">No active audition slots right now.</p></div>'}
                    </div>
                </div>` : ''}

            ${showEvents ? `
                <div class="ew-section" style="margin-top:18px;">
                    <div class="ew-section-head">
                        <h2 class="ew-section-title">Confirmed Event Assignments &amp; Call Times</h2>
                        <button type="button" class="ew-link-btn" data-goto-view="event-invitations">Open Event Invites &rarr;</button>
                    </div>
                    <div class="ew-grid-2">
                        ${[
                            ...evBookings.map((b) => `
                                <article class="ew-panel">
                                    <div style="display:flex;justify-content:space-between;gap:8px;margin-bottom:6px;">
                                        <strong>${esc(b.eventName || 'Event')}</strong>
                                        <span class="ew-badge ${statusBadgeClass(b.status)}">${esc(b.status || 'CONFIRMED')}</span>
                                    </div>
                                    <div class="ew-app-meta">Code: ${esc(b.bookingCode || '')} • Date: ${esc(formatDt(b.eventDate))} • Fee: ${money(b.offeredFee)}</div>
                                </article>`),
                            ...evScheds.map((s) => `
                                <article class="ew-panel">
                                    <div style="display:flex;justify-content:space-between;gap:8px;margin-bottom:6px;">
                                        <strong>${esc(s.title || 'Call Time')}</strong>
                                        <span class="ew-badge accepted">CALL TIME</span>
                                    </div>
                                    <div class="ew-app-meta">${esc(s.eventName || 'Event')} • ${esc(formatDt(s.scheduleDate))} (${esc(s.startTime || '')} – ${esc(s.endTime || '')})</div>
                                </article>`)
                        ].join('') || '<div class="ew-panel"><p class="ew-app-meta" style="margin:0;">No event assignments scheduled yet.</p></div>'}
                    </div>
                </div>` : ''}
        `;

        root.querySelector('#pro-sched-refresh')?.addEventListener('click', () => loadScheduleView());
        root.querySelector('#pro-sched-edit-avail')?.addEventListener('click', () => {
            document.querySelector('[data-view="profile"]')?.click();
            setTimeout(() => {
                document.getElementById('availability-calendar-panel')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
            }, 120);
        });
        root.querySelectorAll('[data-sched-f]').forEach((c) => c.addEventListener('click', () => {
            state.scheduleFilter = c.dataset.schedF;
            loadScheduleView();
        }));
    }

    // ==================== 2. NOTIFICATIONS CENTER ====================
    async function loadNotificationsView() {
        const root = document.getElementById('pro-notifications-root');
        if (!root) return;
        const [modNotifs, castNotifs, anns] = await Promise.all([
            api('/api/module-notifications').catch(() => []),
            api('/api/professional/casting/notifications').catch(() => []),
            api('/api/platform/announcements').catch(() => [])
        ]);

        const items = [
            ...(Array.isArray(modNotifs) ? modNotifs : []).map((n) => ({
                source: 'MODULE',
                id: n.id,
                title: n.title || 'Alert',
                message: n.message || '',
                read: Boolean(n.readFlag),
                createdAt: n.createdAt || ''
            })),
            ...(Array.isArray(castNotifs) ? castNotifs : []).map((n) => ({
                source: 'CASTING',
                id: n.id,
                title: n.title || 'Casting Alert',
                message: n.message || '',
                read: Boolean(n.read ?? n.readFlag),
                createdAt: n.createdAt || ''
            })),
            ...(Array.isArray(anns) ? anns : []).map((a) => ({
                source: 'ANNOUNCEMENT',
                id: a.id,
                title: `Announcement: ${a.title || 'Platform Update'}`,
                message: a.message || '',
                read: true,
                createdAt: a.createdAt || ''
            }))
        ].sort((a, b) => String(b.createdAt).localeCompare(String(a.createdAt)));

        const unreadItems = items.filter((i) => !i.read && i.source !== 'ANNOUNCEMENT');
        setBadge('notifications-nav-badge', unreadItems.length);

        const filtered = items.filter((i) => {
            if (state.notifFilter === 'UNREAD') return !i.read;
            if (state.notifFilter === 'CASTING') return i.source === 'CASTING';
            if (state.notifFilter === 'PLATFORM') return i.source !== 'CASTING';
            return true;
        });

        root.innerHTML = `
            <div class="ew-page-header">
                <div>
                    <h1>Notifications Center</h1>
                    <p class="ew-page-subtitle">Unified alerts across casting studios, auditions, contracts, brand campaigns, and platform announcements</p>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;">
                    <button type="button" id="pn-mark-all" class="ew-btn ew-btn-primary ew-btn-sm" ${unreadItems.length ? '' : 'disabled'}>Mark All Read (${unreadItems.length})</button>
                    <button type="button" id="pn-refresh" class="ew-btn ew-btn-outline ew-btn-sm">Refresh</button>
                </div>
            </div>

            <div class="ew-chip-row" style="margin-bottom:16px;">
                <button type="button" class="ew-chip ${state.notifFilter === 'ALL' ? 'active' : ''}" data-nf="ALL">All (${items.length})</button>
                <button type="button" class="ew-chip ${state.notifFilter === 'UNREAD' ? 'active' : ''}" data-nf="UNREAD">Unread (${unreadItems.length})</button>
                <button type="button" class="ew-chip ${state.notifFilter === 'CASTING' ? 'active' : ''}" data-nf="CASTING">Casting &amp; Studios</button>
                <button type="button" class="ew-chip ${state.notifFilter === 'PLATFORM' ? 'active' : ''}" data-nf="PLATFORM">Events, Brands &amp; Platform</button>
            </div>

            <div class="ew-card-stack">
                ${filtered.map((n) => `
                    <article class="ew-panel" style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;flex-wrap:wrap;">
                        <div style="flex:1;min-width:220px;">
                            <div style="display:flex;gap:6px;align-items:center;flex-wrap:wrap;margin-bottom:4px;">
                                <span class="module-tag">${esc(n.source)}</span>
                                ${!n.read ? '<span class="ew-badge pending">NEW</span>' : ''}
                            </div>
                            <strong>${esc(n.title)}</strong>
                            <div class="ew-app-meta" style="margin-top:4px;">${esc(n.message)}</div>
                        </div>
                        <div style="display:flex;flex-direction:column;align-items:flex-end;gap:6px;">
                            <span class="ew-app-meta">${esc(formatDt(n.createdAt))}</span>
                            ${!n.read && n.source !== 'ANNOUNCEMENT' ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm pn-read-one" data-src="${n.source}" data-id="${n.id}">Mark Read</button>` : ''}
                        </div>
                    </article>`).join('') || '<div class="ew-panel"><p class="ew-app-meta" style="margin:0;">No notifications match this filter.</p></div>'}
            </div>`;

        root.querySelector('#pn-refresh')?.addEventListener('click', () => loadNotificationsView());
        root.querySelectorAll('[data-nf]').forEach((c) => c.addEventListener('click', () => {
            state.notifFilter = c.dataset.nf;
            loadNotificationsView();
        }));
        root.querySelectorAll('.pn-read-one').forEach((b) => b.addEventListener('click', async () => {
            const url = b.dataset.src === 'CASTING'
                ? `/api/professional/casting/notifications/${b.dataset.id}/read`
                : `/api/module-notifications/${b.dataset.id}/read`;
            await api(url, { method: 'POST' });
            await loadNotificationsView();
        }));
        root.querySelector('#pn-mark-all')?.addEventListener('click', async () => {
            await Promise.all(unreadItems.map((n) => {
                const url = n.source === 'CASTING'
                    ? `/api/professional/casting/notifications/${n.id}/read`
                    : `/api/module-notifications/${n.id}/read`;
                return api(url, { method: 'POST' }).catch(() => {});
            }));
            toast('All notifications marked as read');
            await loadNotificationsView();
        });
    }

    // ==================== 5. SETTINGS -> CHANGE PASSWORD ====================
    function bindChangePasswordForm() {
        const form = document.getElementById('pro-change-password-form');
        if (!form || form.dataset.bound === '1') return;
        form.dataset.bound = '1';
        form.addEventListener('submit', async (ev) => {
            ev.preventDefault();
            const statusEl = document.getElementById('pro-pwd-status');
            const cur = document.getElementById('pro-pwd-current')?.value || '';
            const next = document.getElementById('pro-pwd-new')?.value || '';
            const conf = document.getElementById('pro-pwd-confirm')?.value || '';
            if (next.length < 6) {
                if (statusEl) statusEl.textContent = 'New password must be at least 6 characters.';
                return;
            }
            if (next !== conf) {
                if (statusEl) statusEl.textContent = 'New password and confirmation do not match.';
                return;
            }
            try {
                await api('/api/platform/profile/change-password', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ currentPassword: cur, newPassword: next })
                });
                form.reset();
                if (statusEl) statusEl.textContent = 'Password updated successfully.';
                toast('Password updated successfully!');
            } catch (err) {
                if (statusEl) statusEl.textContent = err.message || 'Could not update password.';
            }
        });
    }

    async function refreshBadges() {
        try {
            const [shoots, modNotifs, castNotifs] = await Promise.all([
                api('/api/professional/casting/shoot-schedules').catch(() => []),
                api('/api/module-notifications').catch(() => []),
                api('/api/professional/casting/notifications').catch(() => [])
            ]);
            setBadge('schedule-nav-badge', Array.isArray(shoots) ? shoots.length : 0);
            const unread = [
                ...(Array.isArray(modNotifs) ? modNotifs : []).filter((n) => !n.readFlag),
                ...(Array.isArray(castNotifs) ? castNotifs : []).filter((n) => !(n.read ?? n.readFlag))
            ].length;
            setBadge('notifications-nav-badge', unread);
        } catch {
            // ignore if unauthenticated
        }
    }

    function openBrandChat() {
        if (window.EWWorkflowChat?.openWith) {
            window.EWWorkflowChat.openWith();
        } else {
            document.getElementById('ew-wf-chat-btn')?.click();
        }
    }

    function onViewChange(viewName) {
        if (viewName === 'my-schedule') loadScheduleView().catch(() => {});
        else if (viewName === 'notifications') loadNotificationsView().catch(() => {});
        else if (viewName === 'settings') bindChangePasswordForm();
    }

    window.EW_PRO_MODULES = {
        onViewChange,
        refreshBadges,
        openBrandChat
    };

    document.addEventListener('DOMContentLoaded', () => {
        bindChangePasswordForm();
        refreshBadges();
    });
    if (document.readyState !== 'loading') {
        bindChangePasswordForm();
        refreshBadges();
    }
})();
