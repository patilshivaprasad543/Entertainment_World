(() => {
    'use strict';

    const $ = (sel) => document.querySelector(sel);
    const $$ = (sel) => Array.from(document.querySelectorAll(sel));

    function esc(v) {
        return String(v ?? '')
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function inr(v) {
        const n = Number(v || 0);
        return '₹' + n.toLocaleString('en-IN', {
            minimumFractionDigits: n % 1 !== 0 ? 2 : 0,
            maximumFractionDigits: 2
        });
    }

    function getBrandId() {
        return window.ewBrandPortal?.getBrandId ? window.ewBrandPortal.getBrandId() : 1;
    }

    async function apiFetch(url, opts = {}) {
        const jwt = sessionStorage.getItem('ew_brand_jwt');
        const res = await fetch(url, {
            credentials: 'same-origin',
            ...opts,
            headers: {
                ...(opts.body instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
                ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}),
                ...(opts.headers || {})
            }
        });
        if (!res.ok) {
            const txt = await res.text().catch(() => '');
            let msg = `Request failed (${res.status})`;
            try {
                const j = JSON.parse(txt);
                msg = j.detail || j.message || j.error || msg;
            } catch (_) {}
            throw new Error(msg);
        }
        if (res.status === 204) return null;
        return res.json();
    }

    const state = {
        filter: 'all', // 'all' | 'requests' | 'contracts' | 'unread'
        requests: [],
        notifications: [],
        talents: [],
        campaigns: [],
        contracts: [],
        localUnreadOverrides: new Set()
    };

    function fmtAlertTimestamp(raw) {
        if (!raw) return '';
        const d = new Date(String(raw).replace(' ', 'T'));
        if (Number.isNaN(d.getTime())) return String(raw).slice(0, 16);
        const datePart = d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
        const timePart = d.toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit', hour12: true });
        return `${datePart} • ${timePart}`;
    }

    function capitalizeAlertText(msg) {
        const s = String(msg ?? '').trim();
        if (!s) return '';
        return s.charAt(0).toUpperCase() + s.slice(1);
    }

    function matchesAlertTypeFilter(n, filter) {
        const comb = `${n?.type || ''} ${n?.message || ''}`.toUpperCase();
        if (filter === 'all') return true;
        if (filter === 'unread') return !isNotifRead(n);
        if (filter === 'invitations') return comb.includes('INVIT') || comb.includes('COLLAB') || comb.includes('NEGOTIAT') || comb.includes('DECLIN') || comb.includes('ACCEPT');
        if (filter === 'messages') return comb.includes('MESSAGE') || comb.includes('CHAT');
        if (filter === 'deliverables') return comb.includes('APPLICATION') || comb.includes('APPLIED') || comb.includes('PITCH') || comb.includes('DELIVERABLE') || comb.includes('DRAFT') || comb.includes('PROMO');
        if (filter === 'contracts') return isContractOrSponsorshipNotif(n) || comb.includes('PAYMENT') || comb.includes('PAYOUT') || comb.includes('RELEASED') || comb.includes('ESCROW');
        if (filter === 'deadlines') return comb.includes('DEADLINE') || comb.includes('EXPIR') || comb.includes('REMINDER');
        return true;
    }

    function isContractOrSponsorshipNotif(n) {
        const typeStr = `${n?.type || ''} ${n?.message || ''}`.toUpperCase();
        return typeStr.includes('CONTRACT') || typeStr.includes('SPONSORSHIP') || typeStr.includes('EW-CON-');
    }

    function isNotifRead(n) {
        if (state.localUnreadOverrides.has(String(n.id))) return false;
        return Boolean(n.read);
    }

    function syncUnreadBadges() {
        const unreadCount = state.notifications.filter((n) => !isNotifRead(n)).length;
        const allCount = state.requests.length + state.notifications.length;
        const requestsCount = state.requests.length;

        if ($('#ovNotificationCount')) $('#ovNotificationCount').textContent = String(unreadCount);
        if ($('#sidebarNotificationCount')) {
            $('#sidebarNotificationCount').textContent = String(unreadCount);
            $('#sidebarNotificationCount').hidden = false;
        }
        window.ewBrandPortal?.syncCollabUnreadBadge?.();
        if ($('#raMarkAllReadBtn')) {
            $('#raMarkAllReadBtn').disabled = unreadCount === 0;
        }

        const pillCounts = {
            all: `All (${allCount})`,
            unread: `Unread (${unreadCount})`,
            invitations: `Invitations (${state.notifications.filter((n) => matchesAlertTypeFilter(n, 'invitations')).length})`,
            messages: `Messages (${state.notifications.filter((n) => matchesAlertTypeFilter(n, 'messages')).length})`,
            deliverables: `Applications & Deliverables (${state.notifications.filter((n) => matchesAlertTypeFilter(n, 'deliverables')).length})`,
            contracts: `Payments & Contracts (${state.notifications.filter((n) => matchesAlertTypeFilter(n, 'contracts')).length})`,
            deadlines: `Deadlines (${state.notifications.filter((n) => matchesAlertTypeFilter(n, 'deadlines')).length})`,
            requests: `Campaign Requests (${requestsCount})`
        };
        $$('.ra-pill').forEach((pill) => {
            const key = pill.dataset.raFilter;
            if (pillCounts[key]) pill.textContent = pillCounts[key];
        });
    }

    function renderRequests() {
        const box = $('#requestResults');
        const wrap = $('#raRequestsWrap');
        if (!box || !wrap) return;

        if (state.filter !== 'all' && state.filter !== 'requests') {
            wrap.hidden = true;
            return;
        }
        wrap.hidden = false;

        const nameMap = new Map((state.talents || []).map((t) => [String(t.id), t.fullName]));
        const campMap = new Map((state.campaigns || []).map((c) => [String(c.id), c]));
        const contractByTalent = new Map();
        (state.contracts || []).forEach((c) => {
            if (c.professionalUserId) contractByTalent.set(String(c.professionalUserId), c);
            if (c.professionalName) contractByTalent.set(String(c.professionalName).toLowerCase(), c);
        });

        const list = (state.requests || []).slice().sort((a, b) => String(b.sentAt || '').localeCompare(String(a.sentAt || '')));
        if (!list.length) {
            box.innerHTML = '<div class="empty">No campaign requests yet. Send a collaboration request to a creator to track it here.</div>';
            return;
        }

        box.innerHTML = list.map((r) => {
            const creatorName = capitalizeAlertText(nameMap.get(String(r.talentId)) || r.talentName || `Creator #${r.talentId}`);
            const statusRaw = String(r.status || 'PENDING').toUpperCase();
            const statusLabel = statusRaw.replaceAll('_', ' ');
            const isPending = statusRaw === 'PENDING_RESPONSE' || statusRaw === 'PENDING';
            const isAccepted = statusRaw === 'ACCEPTED';

            const camp = r.campaignId ? campMap.get(String(r.campaignId)) : null;
            const ct = contractByTalent.get(String(r.talentId)) || contractByTalent.get(creatorName.toLowerCase()) || null;
            const campaignName = r.campaignTitle || camp?.title || ct?.title || 'Direct Brand Collaboration';
            const offerAmt = Number(r.offerAmount || r.proposedAmount || r.budget || camp?.budget || ct?.paymentAmount || 0);

            let expiryPill = '';
            if (isPending) {
                const sentMs = r.sentAt ? new Date(String(r.sentAt).replace(' ', 'T')).getTime() : Date.now();
                const expiryDate = r.expiresAt ? new Date(r.expiresAt) : new Date(sentMs + 15 * 86400000);
                const daysLeft = Math.max(0, Math.ceil((expiryDate.getTime() - Date.now()) / 86400000));
                expiryPill = `<span class="ra-meta-pill expiry">⏳ ${daysLeft > 0 ? `${daysLeft}-day expiry countdown` : 'Expiring today'}</span>`;
            }

            const actions = isAccepted ? `
                <div class="card-actions" style="margin-top:12px">
                    <button class="button" type="button" data-req-msg="${esc(r.talentId)}">💬 Message</button>
                    <button class="button secondary" type="button" data-req-neg="${esc(r.talentId)}" data-req-id="${esc(r.id)}">🤝 Negotiate</button>
                    <button class="button secondary" type="button" data-req-contract="${esc(ct?.id || '')}">📜 View Contract</button>
                </div>
            ` : '';

            return `
                <article class="card">
                    <div class="card-top">
                        <div>
                            <h3>${esc(creatorName)}</h3>
                            <div class="muted">Campaign request #${esc(r.id)} · Sent ${esc(fmtAlertTimestamp(r.sentAt))}</div>
                        </div>
                        <span class="badge">${esc(statusLabel)}</span>
                    </div>
                    <div class="ra-meta-row">
                        <span class="ra-meta-pill">🎯 ${esc(campaignName)}</span>
                        ${offerAmt > 0 ? `<span class="ra-meta-pill offer">Offer: ${inr(offerAmt)}</span>` : ''}
                        ${expiryPill}
                    </div>
                    ${actions}
                </article>
            `;
        }).join('');

        box.querySelectorAll('[data-req-msg]').forEach((b) => {
            b.onclick = () => { if (typeof window.openChat === 'function') window.openChat(b.dataset.reqMsg); };
        });
        box.querySelectorAll('[data-req-neg]').forEach((b) => {
            b.onclick = () => {
                if (typeof window.openChat === 'function') {
                    window.openChat(b.dataset.reqNeg, `Hi! Let's negotiate rates, deliverables, and timeline for Campaign Request #${b.dataset.reqId}.`);
                }
            };
        });
        box.querySelectorAll('[data-req-contract]').forEach((b) => {
            b.onclick = () => { if (window.ewBrandPortal?.setPage) window.ewBrandPortal.setPage('contracts'); };
        });
    }

    function resolveNotificationRoute(n) {
        const typeStr = String(n?.type || '').toUpperCase();
        const msgStr = String(n?.message || '');
        const combined = `${typeStr} ${msgStr.toUpperCase()}`;

        // Extract invitation ID from referenceId or message (#123) or match by creator name in accepted requests
        let invId = n?.referenceId || n?.invitationId || n?.entityId || null;
        if (!invId) {
            const m = msgStr.match(/#(\d+)/);
            if (m) invId = m[1];
        }
        if (!invId && Array.isArray(state.requests)) {
            const lowerMsg = msgStr.toLowerCase();
            const matched = state.requests.find((r) => {
                const t = (state.talents || []).find((x) => String(x.id) === String(r.talentId));
                const tName = (t?.fullName || r.talentName || '').toLowerCase();
                return tName && lowerMsg.includes(tName);
            });
            if (matched) invId = matched.id;
        }

        if (typeStr.includes('INVITATION_ACCEPTED') || (combined.includes('ACCEPTED') && (combined.includes('INVIT') || combined.includes('COLLAB')))) {
            return { page: 'brand-promotions', invitationId: invId, label: 'Open in Brand Promotions →' };
        }
        if (combined.includes('DECLIN') || combined.includes('REJECT')) {
            return { page: 'invitations', invitationFilter: 'REJECTED', label: 'View Invitations →' };
        }
        if (typeStr.includes('INVITATION_NEGOTIATED') || typeStr.includes('COUNTER_OFFER') || combined.includes('NEGOTIAT') || combined.includes('COUNTER-OFFER') || combined.includes('COUNTER OFFER')) {
            return { page: 'invitations', invitationFilter: 'NEGOTIATED', label: 'Review Negotiation →' };
        }
        if (combined.includes('PAYMENT') || combined.includes('PAYOUT') || combined.includes('RELEASED') || combined.includes('ESCROW')) {
            return { page: 'billing', label: 'Open Payments & Escrow →' };
        }
        if (combined.includes('APPLICATION') || combined.includes('APPLIED') || combined.includes('PITCH') || combined.includes('DEADLINE')) {
            return { page: 'campaigns', label: 'Open Campaigns →' };
        }
        if (typeStr.includes('PRODUCT_RECEIVED') || typeStr.includes('SHIPMENT_UPDATE') || combined.includes('SHIPMENT') || combined.includes('PRODUCT RECEIVED') || combined.includes('SEEDING') || combined.includes('DELIVERED')) {
            return { page: 'logistics', label: 'Open Logistics & Seeding →' };
        }
        if (typeStr.includes('SPONSORSHIP_UPDATE') || combined.includes('SPONSORSHIP')) {
            return { page: 'sponsor-events', label: 'Open Sponsor Events →' };
        }
        if (typeStr.includes('CONTRACT_SIGNED') || combined.includes('CONTRACT') || combined.includes('EW-CON-')) {
            return { page: 'contracts', label: 'Open Contracts →' };
        }
        if (combined.includes('DELIVERABLE') || combined.includes('DRAFT') || combined.includes('PROMO')) {
            return { page: 'brand-promotions', invitationId: invId, label: 'Open Deliverable →' };
        }
        if (combined.includes('MESSAGE') || combined.includes('CHAT')) {
            return { page: 'messages', label: 'Open Messages →' };
        }
        return null;
    }

    function markNotificationRead(nid) {
        const notif = state.notifications.find((x) => String(x.id) === String(nid));
        if (!notif || isNotifRead(notif)) return;
        state.localUnreadOverrides.delete(String(nid));
        notif.read = true;
        syncUnreadBadges();
        apiFetch(`/api/v1/brand/${getBrandId()}/notifications/${nid}/read`, { method: 'PATCH' }).catch(() => {});
    }

    function navigateByNotification(n) {
        const route = resolveNotificationRoute(n);
        if (!route || !route.page) return;
        const setPageFn = window.ewBrandPortal?.setPage || window.setPage;
        if (typeof setPageFn !== 'function') return;
        setPageFn(route.page);
        if (route.page === 'brand-promotions' && route.invitationId) {
            setTimeout(() => window.EW_BRAND_PROMOS?.focusInvitation?.(route.invitationId), 120);
        } else if (route.page === 'invitations' && route.invitationFilter) {
            setTimeout(() => {
                document.querySelector(`#invitationFilterPills [data-inv-filter="${route.invitationFilter}"]`)?.click();
            }, 60);
        }
    }

    function renderNotifications() {
        const box = $('#notificationResults');
        const wrap = $('#raNotificationsWrap');
        if (!box || !wrap) return;

        if (state.filter === 'requests') {
            wrap.hidden = true;
            return;
        }
        wrap.hidden = false;

        const filtered = state.notifications.filter((n) => matchesAlertTypeFilter(n, state.filter));

        if (!filtered.length) {
            box.innerHTML = '<div class="empty">No notifications match this filter.</div>';
            return;
        }

        box.innerHTML = filtered.map((n) => {
            const read = isNotifRead(n);
            const typeRaw = String(n.type || 'Notification').replaceAll('_', ' ');
            const typeUpper = `${n.type || ''} ${n.message || ''}`.toUpperCase();
            const isContractSigned = typeUpper.includes('CONTRACT') && (typeUpper.includes('SIGNED') || typeUpper.includes('COUNTERSIGN'));
            const isSponsorshipAccepted = typeUpper.includes('SPONSORSHIP') && (typeUpper.includes('ACCEPTED') || typeUpper.includes('APPROVED'));
            const route = resolveNotificationRoute(n);

            let quickActions = '';
            if (isContractSigned) {
                quickActions += `<button type="button" class="button" data-ra-go="contracts" data-ra-nid="${esc(n.id)}" style="padding:7px 12px;font-size:12.5px">Countersign Contract →</button>`;
            } else if (isSponsorshipAccepted) {
                quickActions += `<button type="button" class="button" data-ra-go="sponsor-events" data-ra-nid="${esc(n.id)}" style="padding:7px 12px;font-size:12.5px">Proceed to Payment / Dispatch →</button>`;
            } else if (route) {
                quickActions += `<button type="button" class="button secondary" data-ra-go="${esc(route.page)}" data-ra-nid="${esc(n.id)}" style="padding:7px 12px;font-size:12.5px">${esc(route.label)}</button>`;
            }

            const unreadDot = read
                ? ''
                : '<span style="width:8px;height:8px;border-radius:999px;background:#2563eb;display:inline-block;flex-shrink:0" aria-hidden="true"></span>';

            return `
                <article class="card ra-notif-card" data-ra-card-id="${esc(n.id)}" style="cursor:pointer;${read ? '' : 'border:1px solid #bfdbfe;border-left:4px solid #2563eb;background:#f8fbff'}">
                    <div class="card-top" style="gap:12px;align-items:flex-start">
                        <div style="min-width:0">
                            <h3 style="display:flex;align-items:center;gap:8px;margin:0">${unreadDot}<span>${esc(typeRaw)}</span></h3>
                            <p class="sub" style="margin:4px 0 6px">${esc(capitalizeAlertText(n.message))}</p>
                            <div class="muted">${esc(fmtAlertTimestamp(n.createdAt))}</div>
                        </div>
                        <button type="button" class="ra-read-pill ${read ? 'read' : 'unread'}" data-ra-toggle-read="${esc(n.id)}" title="Click to toggle Read / Unread">
                            ${read ? 'Read' : 'Unread'}
                        </button>
                    </div>
                    ${quickActions ? `<div class="card-actions" style="margin-top:10px">${quickActions}</div>` : ''}
                </article>
            `;
        }).join('');

        box.querySelectorAll('.ra-notif-card').forEach((card) => {
            card.addEventListener('click', (e) => {
                if (e.target.closest('[data-ra-toggle-read]') || e.target.closest('[data-ra-go]')) return;
                const nid = String(card.dataset.raCardId || '');
                const notif = state.notifications.find((x) => String(x.id) === nid);
                if (!notif) return;
                markNotificationRead(nid);
                renderNotifications();
                navigateByNotification(notif);
            });
        });

        box.querySelectorAll('[data-ra-toggle-read]').forEach((btn) => {
            btn.onclick = async (e) => {
                e.stopPropagation();
                const nid = String(btn.dataset.raToggleRead);
                const notif = state.notifications.find((x) => String(x.id) === nid);
                if (!notif) return;
                const currentlyRead = isNotifRead(notif);
                btn.disabled = true;
                try {
                    if (!currentlyRead) {
                        state.localUnreadOverrides.delete(nid);
                        await apiFetch(`/api/v1/brand/${getBrandId()}/notifications/${nid}/read`, { method: 'PATCH' });
                        notif.read = true;
                    } else {
                        state.localUnreadOverrides.add(nid);
                    }
                    syncUnreadBadges();
                    renderNotifications();
                } catch (_) {
                    btn.disabled = false;
                }
            };
        });

        box.querySelectorAll('[data-ra-go]').forEach((btn) => {
            btn.onclick = (e) => {
                e.stopPropagation();
                const nid = String(btn.dataset.raNid || '');
                const notif = state.notifications.find((x) => String(x.id) === nid);
                if (notif) {
                    markNotificationRead(nid);
                    renderNotifications();
                    navigateByNotification(notif);
                } else {
                    const targetPage = btn.dataset.raGo;
                    if (window.ewBrandPortal?.setPage) window.ewBrandPortal.setPage(targetPage);
                }
            };
        });
    }

    function renderAll() {
        syncUnreadBadges();
        renderRequests();
        renderNotifications();
    }

    async function loadAll() {
        const brandId = getBrandId();
        const reqBox = $('#requestResults');
        const noticeBox = $('#notificationResults');
        const skelHtml = Array.from({ length: 3 }, () => '<div class="ew-skeleton-card"><div class="ew-skeleton-line" style="width:40%"></div><div class="ew-skeleton-line" style="width:80%"></div></div>').join('');
        if (reqBox) reqBox.innerHTML = skelHtml;
        if (noticeBox) noticeBox.innerHTML = skelHtml;

        try {
            const [requests, notifications, talents, campaigns, contractsRes] = await Promise.all([
                apiFetch(`/api/v1/brand/${brandId}/requests`),
                apiFetch(`/api/v1/brand/${brandId}/notifications`),
                apiFetch(`/api/v1/brand/${brandId}/talents`),
                apiFetch(`/api/v1/brand/${brandId}/campaigns`).catch(() => []),
                apiFetch(`/api/v1/brand/${brandId}/contracts?status=ALL&q=`).catch(() => ({ contracts: [] }))
            ]);

            state.requests = Array.isArray(requests) ? requests : [];
            state.notifications = Array.isArray(notifications) ? notifications : [];
            state.talents = Array.isArray(talents) ? talents : [];
            state.campaigns = Array.isArray(campaigns) ? campaigns : [];
            state.contracts = Array.isArray(contractsRes?.contracts) ? contractsRes.contracts : (Array.isArray(contractsRes) ? contractsRes : []);

            renderAll();
        } catch (err) {
            if (reqBox) reqBox.innerHTML = `<div class="empty" style="display:grid;gap:8px;justify-items:center"><span>Could not load requests: ${esc(err.message)}</span><button type="button" class="button secondary" onclick="window.ewBrandRequestsAlerts?.load?.()">Retry</button></div>`;
            if (noticeBox) noticeBox.innerHTML = `<div class="empty" style="display:grid;gap:8px;justify-items:center"><span>Could not load alerts: ${esc(err.message)}</span><button type="button" class="button secondary" onclick="window.ewBrandRequestsAlerts?.load?.()">Retry</button></div>`;
        }
    }

    function bindEvents() {
        $$('.ra-pill').forEach((pill) => {
            pill.addEventListener('click', () => {
                $$('.ra-pill').forEach((p) => p.classList.remove('active'));
                pill.classList.add('active');
                state.filter = pill.dataset.raFilter || 'all';
                renderAll();
            });
        });

        $('#raMarkAllReadBtn')?.addEventListener('click', async () => {
            const btn = $('#raMarkAllReadBtn');
            if (btn) btn.disabled = true;
            try {
                state.localUnreadOverrides.clear();
                await apiFetch(`/api/v1/brand/${getBrandId()}/notifications/read-all`, { method: 'PATCH' });
                state.notifications.forEach((n) => { n.read = true; });
                renderAll();
                if (typeof window.refreshWorkspaceSummary === 'function') window.refreshWorkspaceSummary();
            } catch (_) {
                if (btn) btn.disabled = false;
            }
        });
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', bindEvents);
    } else {
        bindEvents();
    }

    window.ewBrandRequestsAlerts = {
        load: loadAll
    };
})();
