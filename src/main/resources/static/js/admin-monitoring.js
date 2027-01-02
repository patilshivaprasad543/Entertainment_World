(() => {
    const esc = (v) => String(v ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

    function renderThumb(url, label, isRound = false) {
        const initials = String(label || 'EW').trim().split(/\s+/).slice(0, 2).map((w) => w[0] || '').join('').toUpperCase() || 'EW';
        const cls = isRound ? 'adm-pro-avatar' : 'adm-logo-thumb';
        const fbCls = isRound ? 'adm-avatar-fallback is-round' : 'adm-avatar-fallback';
        const cleanUrl = String(url || '').trim();
        const safeUrl = cleanUrl && !/^(https?:|\/|data:)/i.test(cleanUrl) ? '/' + cleanUrl : cleanUrl;
        if (safeUrl) {
            return `<img src="${esc(safeUrl)}" alt="${esc(label)}" class="${cls}" onerror="this.style.display='none';if(this.nextElementSibling)this.nextElementSibling.style.display='inline-flex';"><span class="${fbCls}" style="display:none;">${esc(initials)}</span>`;
        }
        return `<span class="${fbCls}">${esc(initials)}</span>`;
    }

    async function api(url, options = {}) {
        const res = await fetch(url, options);
        const ct = res.headers.get('content-type') || '';
        const data = ct.includes('application/json') ? await res.json().catch(() => ({})) : null;
        if (!res.ok) throw new Error(data?.message || `Request failed (${res.status})`);
        return data ?? res;
    }

    function showToast(msg) {
        const t = document.getElementById('ew-toast');
        if (!t) return;
        t.textContent = msg;
        t.hidden = false;
        setTimeout(() => { t.hidden = true; }, 3200);
    }

    const acctModal = document.getElementById('adm-account-activity-modal');
    const acctBody = document.getElementById('adm-acct-modal-body');
    const acctTitle = document.getElementById('adm-acct-modal-title');
    document.getElementById('adm-acct-modal-close')?.addEventListener('click', () => { if (acctModal) acctModal.hidden = true; });
    acctModal?.addEventListener('click', (e) => { if (e.target === acctModal) acctModal.hidden = true; });

    function formatTimestampCell(raw) {
        const s = String(raw || '').trim();
        if (!s) return '<small style="color:#6b7280;">—</small>';
        const normalized = s.replace('T', ' ').replace(/\.\d+$/, '');
        const parts = normalized.split(' ');
        const datePart = parts[0] || '';
        const timePart = parts[1] ? parts[1].slice(0, 8) : '';
        if (!timePart) {
            return `<span style="display:inline-flex;flex-direction:column;line-height:1.25;"><strong>${esc(datePart)}</strong></span>`;
        }
        return `<span style="display:inline-flex;flex-direction:column;line-height:1.25;white-space:nowrap;"><strong>${esc(datePart)}</strong><small style="color:#4b5563;">${esc(timePart)}</small></span>`;
    }

    async function openAccountActivityModal({ userId = null, email = '' }) {
        if (!acctModal || !acctBody) return;
        acctModal.hidden = false;
        acctBody.innerHTML = '<p class="ew-app-meta">Loading account activity...</p>';
        try {
            const params = new URLSearchParams();
            if (userId) params.set('userId', String(userId));
            if (email) params.set('email', String(email));
            const d = await api(`/api/admin/monitoring/accounts/activity?${params.toString()}`);
            const a = d.account || {};
            const activities = d.activities || [];
            const subs = d.subscriptions || [];
            const pays = d.payments || [];
            const logs = d.auditLogs || [];
            if (acctTitle) acctTitle.textContent = `${a.fullName || 'Account'} — Activity & Details`;
            const roleLbl = (a.role === 'ACTOR' || a.role === 'USER') ? 'Professionals & Users' : (a.roleLabel || a.role || '');
            const joinedStr = a.createdAt ? String(a.createdAt).replace('T', ' ').replace(/\.\d+$/, '').slice(0, 19) : '';

            const isActorOrUser = ['ACTOR', 'INFLUENCER', 'USER'].includes(String(a.role || '').toUpperCase());
            const acctMediaUrl = isActorOrUser ? (a.profilePhotoUrl || a.logoUrl) : (a.logoUrl || a.profilePhotoUrl);

            acctBody.innerHTML = `
                <div class="ew-panel" style="padding:12px;margin-bottom:14px;">
                    <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:10px;flex-wrap:wrap;">
                        <div style="display:flex;align-items:center;gap:10px;">
                            ${renderThumb(acctMediaUrl, isActorOrUser ? (a.fullName || 'Actor') : (a.organizationName || a.fullName), isActorOrUser)}
                            <div>
                                <strong style="font-size:1.05rem;">${esc(a.fullName)}</strong> ${a.organizationName ? `<span class="ew-app-meta">(${esc(a.organizationName)})</span>` : ''}
                                <div class="ew-app-meta">${esc(a.email)}${a.phone ? ' • ' + esc(a.phone) : ''}${a.city ? ' • ' + esc(a.city) : ''}</div>
                                ${joinedStr ? `<div class="ew-app-meta" style="margin-top:2px;">Joined: <strong>${esc(joinedStr)}</strong></div>` : ''}
                            </div>
                        </div>
                        <div style="display:flex;gap:6px;flex-wrap:wrap;">
                            <span class="adm-audit-pill">${esc(roleLbl)}</span>
                            <span class="adm-audit-pill ${a.suspended ? 'is-action' : 'is-transition'}">${esc(a.suspended ? 'BLOCKED' : 'ACTIVE')}</span>
                        </div>
                    </div>
                </div>

                <h3 style="margin:10px 0 6px;">Portal Activity (${activities.length})</h3>
                <div class="ew-table-wrap" style="max-height:240px;overflow-y:auto;margin-bottom:14px;">
                    <table class="ew-table">
                        <thead><tr><th>Type</th><th>Title / Item</th><th>Details</th><th>Date &amp; Time</th><th>Status</th></tr></thead>
                        <tbody>
                            ${activities.map((x) => `<tr>
                                <td><span class="adm-audit-pill">${esc(x.category)}</span></td>
                                <td><strong>${esc(x.title)}</strong></td>
                                <td>${esc(x.subtitle)}</td>
                                <td>${formatTimestampCell(x.date)}</td>
                                <td><span class="adm-audit-pill">${esc(x.status)}</span></td>
                            </tr>`).join('') || '<tr><td colspan="5" style="text-align:center;padding:14px;">No portal activity recorded yet.</td></tr>'}
                        </tbody>
                    </table>
                </div>

                <h3 style="margin:10px 0 6px;">Subscriptions (${subs.length}) &amp; Payments (${pays.length})</h3>
                <div class="ew-table-wrap" style="max-height:200px;overflow-y:auto;margin-bottom:14px;">
                    <table class="ew-table">
                        <thead><tr><th>Type / Ref</th><th>Plan / Description</th><th>Amount</th><th>Date &amp; Time</th><th>Status</th></tr></thead>
                        <tbody>
                            ${subs.map((s) => `<tr><td>Subscription</td><td><strong>${esc(s.planName)}</strong> <small>(${esc(s.startDate)} → ${esc(s.endDate)})</small></td><td>₹${Number(s.totalPaid || 0).toLocaleString('en-IN')}</td><td>${formatTimestampCell(s.createdAt || s.startDate)}</td><td>${esc(s.status)}</td></tr>`).join('')}
                            ${pays.map((p) => `<tr><td>${esc(p.ref)}</td><td>${esc(p.module)} — ${esc(p.description)}</td><td>₹${Number(p.amount || 0).toLocaleString('en-IN')}</td><td>${formatTimestampCell(p.createdAt)}</td><td>${esc(p.status)}</td></tr>`).join('')}
                            ${(!subs.length && !pays.length) ? '<tr><td colspan="5" style="text-align:center;padding:14px;">No subscriptions or payments yet.</td></tr>' : ''}
                        </tbody>
                    </table>
                </div>

                <h3 style="margin:10px 0 6px;">Recent Audit Trail (${logs.length})</h3>
                <div class="ew-table-wrap" style="max-height:180px;overflow-y:auto;">
                    <table class="ew-table">
                        <thead><tr><th>Action</th><th>Module</th><th>Notes</th><th>Date &amp; Time</th></tr></thead>
                        <tbody>
                            ${logs.map((l) => `<tr><td><strong>${esc(l.action)}</strong></td><td>${esc(l.module)}</td><td>${esc(l.notes)}</td><td>${formatTimestampCell(l.createdAt)}</td></tr>`).join('') || '<tr><td colspan="4" style="text-align:center;padding:14px;">No audit logs yet.</td></tr>'}
                        </tbody>
                    </table>
                </div>
            `;
        } catch (err) {
            acctBody.innerHTML = `<div class="ew-panel"><p class="ew-app-meta">${esc(err.message)}</p></div>`;
        }
    }

    function bindAccountActivityClicks(root) {
        if (!root) return;
        root.querySelectorAll('[data-adm-acct-id], [data-adm-acct-email]').forEach((el) => {
            el.addEventListener('click', (e) => {
                e.preventDefault();
                e.stopPropagation();
                openAccountActivityModal({
                    userId: el.dataset.admAcctId || null,
                    email: el.dataset.admAcctEmail || ''
                });
            });
        });
    }

    function mergeOverviewPortals(rawPortals) {
        const list = Array.isArray(rawPortals) ? rawPortals : [];
        const proPortal = list.find((p) => p.role === 'ACTOR');
        const usrPortal = list.find((p) => p.role === 'USER');
        const merged = [];
        if (proPortal || usrPortal) {
            merged.push({
                role: 'PRO_USER',
                portalName: 'Professionals & Users',
                totalAccounts: (proPortal?.totalAccounts || 0) + (usrPortal?.totalAccounts || 0),
                activeAccounts: (proPortal?.activeAccounts || 0) + (usrPortal?.activeAccounts || 0),
                suspendedAccounts: (proPortal?.suspendedAccounts || 0) + (usrPortal?.suspendedAccounts || 0),
                approvedAccounts: (proPortal?.approvedAccounts || 0) + (usrPortal?.approvedAccounts || 0),
                pendingAccounts: (proPortal?.pendingAccounts || 0) + (usrPortal?.pendingAccounts || 0),
                rejectedAccounts: (proPortal?.rejectedAccounts || 0) + (usrPortal?.rejectedAccounts || 0),
                activeSubscriptions: (proPortal?.activeSubscriptions || 0) + (usrPortal?.activeSubscriptions || 0),
                subscriptionRevenueInr: Number(proPortal?.subscriptionRevenueInr || 0) + Number(usrPortal?.subscriptionRevenueInr || 0),
                metrics: Object.assign({}, usrPortal?.metrics || {}, proPortal?.metrics || {}),
                monitorView: proPortal?.monitorView || 'casting-monitor'
            });
        }
        list.forEach((p) => {
            if (p.role !== 'ACTOR' && p.role !== 'USER' && p.role !== 'INFLUENCER') merged.push(p);
        });
        return merged;
    }

    async function ensureProductionHousesPortal(d, portals) {
        const list = Array.isArray(portals) ? [...portals] : [];
        const hasPh = list.some((p) => String(p.role || '').toUpperCase() === 'PRODUCTION_HOUSE');
        if (hasPh) {
            if (d && d.productionHousesCount == null) {
                const ph = list.find((p) => String(p.role || '').toUpperCase() === 'PRODUCTION_HOUSE');
                d.productionHousesCount = ph?.totalAccounts || 0;
            }
            return list;
        }
        try {
            const apps = await api('/api/admin/production-houses');
            const rows = Array.isArray(apps) ? apps : [];
            const total = rows.length;
            const susp = rows.filter((a) => Boolean(a.suspended)).length;
            const active = total - susp;
            const approved = rows.filter((a) => String(a.verificationStatus || '').toUpperCase() === 'APPROVED').length;
            const rejected = rows.filter((a) => String(a.verificationStatus || '').toUpperCase() === 'REJECTED').length;
            const pending = rows.filter((a) => ['PENDING', 'UNDER_REVIEW', 'NEED_MORE_INFO'].includes(String(a.verificationStatus || '').toUpperCase())).length;
            if (d) d.productionHousesCount = total;
            const phCard = {
                role: 'PRODUCTION_HOUSE',
                portalName: 'Production Houses',
                totalAccounts: total,
                activeAccounts: active,
                suspendedAccounts: susp,
                approvedAccounts: approved,
                pendingAccounts: pending,
                rejectedAccounts: rejected,
                activeSubscriptions: 0,
                subscriptionRevenueInr: 0,
                metrics: {
                    'Registered Houses': total,
                    'Approved Houses': approved,
                    'Pending Review': pending
                },
                monitorView: 'production-houses'
            };
            const proIdx = list.findIndex((p) => p.role === 'PRO_USER');
            if (proIdx >= 0) list.splice(proIdx + 1, 0, phCard);
            else list.unshift(phCard);
        } catch (_) {}
        return list;
    }

    async function loadLiveOverview() {
        const box = document.getElementById('admin-live-overview-bar');
        if (!box) return;
        try {
            const d = await api('/api/admin/monitoring/overview');
            const portals = await ensureProductionHousesPortal(d, mergeOverviewPortals(d.portals));
            box.innerHTML = `
                ${portals.length ? `
                <div class="ew-panel" style="margin-bottom:16px;">
                    <div class="ew-section-head">
                        <div>
                            <h2 class="ew-section-title">All Portal Modules &amp; Details (${portals.length} Portals • Admin Excluded)</h2>
                            <p class="ew-app-meta">Live accounts, KYC status, active subscriptions, revenue, and module activity across every non-admin portal</p>
                        </div>
                        <button type="button" id="adm-ov-refresh" class="ew-btn ew-btn-outline ew-btn-sm">Refresh Live Stats</button>
                    </div>
                    <div id="adm-portals-grid" class="adm-portals-grid">
                        ${portals.map((p) => {
                            const metrics = p.metrics && typeof p.metrics === 'object' ? Object.entries(p.metrics) : [];
                            return `
                            <article class="adm-portal-card">
                                <div class="adm-portal-card-head">
                                    <strong>${esc(p.portalName)}</strong>
                                    <span class="module-tag">${esc(p.role)}</span>
                                </div>
                                <div class="adm-portal-stat-grid">
                                    <div class="adm-portal-stat">
                                        <span class="adm-portal-stat-lbl">Accounts</span>
                                        <div class="adm-portal-stat-val">${p.totalAccounts} <small>(${p.activeAccounts} act)</small></div>
                                    </div>
                                    <div class="adm-portal-stat">
                                        <span class="adm-portal-stat-lbl">KYC</span>
                                        <div class="adm-portal-stat-val">${(p.role === 'PRO_USER' || p.role === 'INFLUENCER') ? 'Not Required' : `${p.approvedAccounts} ok <small>(${p.pendingAccounts} pnd)</small>`}</div>
                                    </div>
                                    <div class="adm-portal-stat">
                                        <span class="adm-portal-stat-lbl">Subs / Rev</span>
                                        <div class="adm-portal-stat-val">${p.activeSubscriptions} • ₹${Number(p.subscriptionRevenueInr || 0).toLocaleString('en-IN')}</div>
                                    </div>
                                </div>
                                <div class="adm-portal-metrics">
                                    ${metrics.map(([k, v]) => `<span class="adm-metric-pill"><strong>${esc(k)}:</strong> ${esc(v)}</span>`).join('')}
                                </div>
                                <div class="adm-portal-actions">
                                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-adm-inspect-role="${esc(p.role)}">Users (${p.totalAccounts})</button>
                                    ${p.monitorView && p.monitorView !== 'users' ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" data-adm-open-monitor="${esc(p.monitorView)}">Module Monitor →</button>` : ''}
                                </div>
                            </article>`;
                        }).join('')}
                    </div>
                </div>` : ''}`;
            document.getElementById('adm-ov-refresh')?.addEventListener('click', loadLiveOverview);
            box.querySelectorAll('[data-adm-inspect-role]').forEach((btn) => {
                btn.addEventListener('click', () => {
                    const roleVal = btn.dataset.admInspectRole || '';
                    const roleToPmFilter = {
                        PRO_USER: 'PRO_USER',
                        ACTOR: 'PRO_USER',
                        USER: 'PRO_USER',
                        INFLUENCER: 'PRO_USER',
                        PRODUCTION_HOUSE: 'PRODUCTION_HOUSE',
                        VENDOR: 'VENDOR',
                        EVENT_MANAGEMENT: 'EVENT_MANAGEMENT',
                        BRAND: 'BRAND',
                        CASTING: 'CASTING',
                        INVESTOR: 'INVESTOR'
                    };
                    currentPortalMonitorFilter = roleToPmFilter[roleVal] || 'ALL';
                    document.querySelector('.ew-nav-item[data-view="portals-monitor"]')?.click();
                });
            });
            box.querySelectorAll('[data-adm-open-monitor]').forEach((btn) => {
                btn.addEventListener('click', () => {
                    const targetView = btn.dataset.admOpenMonitor;
                    const monitorFilterMap = {
                        'events-monitor': 'EVENT_MANAGEMENT',
                        'brands-monitor': 'BRAND',
                        'casting-monitor': 'CASTING',
                        'vendors-monitor': 'VENDOR',
                        'production-houses': 'PRODUCTION_HOUSE'
                    };
                    if (monitorFilterMap[targetView]) {
                        currentPortalMonitorFilter = monitorFilterMap[targetView];
                        const navBtn = document.querySelector('.ew-nav-item[data-view="portals-monitor"]');
                        navBtn?.click();
                        return;
                    }
                    const navBtn = document.querySelector(`.ew-nav-item[data-view="${targetView}"]`);
                    navBtn?.click();
                });
            });
        } catch (err) {
            box.innerHTML = `<div class="ew-panel"><p class="ew-app-meta">${esc(err.message)}</p></div>`;
        }
    }

    async function loadLiveUsers() {
        const tbody = document.getElementById('adm-live-users-tbody');
        if (!tbody) return;
        const params = new URLSearchParams();
        const r = document.getElementById('adm-u-role')?.value || '';
        const v = document.getElementById('adm-u-ver')?.value || '';
        const s = document.getElementById('adm-u-stat')?.value || '';
        const q = document.getElementById('adm-u-q')?.value.trim() || '';
        if (r) params.set('role', r);
        if (v) params.set('verificationStatus', v);
        if (s) params.set('accountStatus', s);
        if (q) params.set('q', q);

        const rows = await api(`/api/admin/monitoring/users?${params.toString()}`);
        tbody.innerHTML = rows.length ? '' : '<tr><td colspan="8">No matching users.</td></tr>';
        rows.forEach((u) => {
            const tr = document.createElement('tr');
            const isProPortal = u.role === 'ACTOR' || u.role === 'INFLUENCER' || u.role === 'USER';
            const docCell = isProPortal
                ? '<span class="ew-app-meta">—</span>'
                : (u.documentUrl
                    ? `<div><strong>${esc(u.documentType || 'Document')}</strong>${u.documentNumber ? ` <small>(${esc(u.documentNumber)})</small>` : ''}</div><a href="${esc(u.documentUrl)}" target="_blank" rel="noopener">View Document ↗</a>`
                    : (u.documentType ? `<small>${esc(u.documentType)}: ${esc(u.documentNumber || '—')}</small>` : '<span class="ew-app-meta">No file</span>'));
            tr.innerHTML = `
                <td>#${u.id}</td>
                <td><strong>${esc(u.fullName)}</strong><br><small>${esc(u.organizationName || '')}</small></td>
                <td>${esc(u.email)}<br><small>${esc(u.phone || '')}</small></td>
                <td>${esc((u.role === 'ACTOR' || u.role === 'USER') ? 'Professionals & Users' : u.roleLabel)}</td>
                <td style="font-size:0.8rem;">${docCell}</td>
                <td>${esc(u.verificationStatus)}</td>
                <td>${esc(u.accountStatus)}</td>
                <td style="display:flex;flex-wrap:wrap;gap:4px;">
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm au-app">Approve</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm au-rej">Reject</button>
                    ${u.suspended
                        ? '<button type="button" class="ew-btn ew-btn-primary ew-btn-sm au-act">Unblock</button>'
                        : '<button type="button" class="ew-btn ew-btn-outline ew-btn-sm au-susp">Block</button>'}
                    <button type="button" class="ew-btn ew-btn-danger ew-btn-sm au-del">Delete</button>
                </td>
            `;
            const act = async (action, needReason, optionalReason = false) => {
                let reason = '';
                if (needReason) {
                    reason = prompt(`Enter ${action} reason for ${u.email}:`, optionalReason ? 'Blocked by Admin' : '');
                    if (reason === null) return;
                    if (!optionalReason && !reason.trim()) return;
                }
                try {
                    await api(`/api/admin/monitoring/users/${u.id}/status`, {
                        method: 'POST', headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ action, reason: reason.trim() })
                    });
                    showToast(`User ${u.email} updated (${action}).`);
                    loadLiveUsers();
                    loadLiveOverview();
                    document.getElementById('refresh-verifications')?.click();
                } catch (err) { showToast(err.message); }
            };
            tr.querySelector('.au-app').addEventListener('click', () => act('APPROVE', false));
            tr.querySelector('.au-rej').addEventListener('click', () => act('REJECT', true));
            tr.querySelector('.au-susp')?.addEventListener('click', () => act('SUSPEND', true, true));
            tr.querySelector('.au-act')?.addEventListener('click', () => act('REACTIVATE', false));
            tr.querySelector('.au-del')?.addEventListener('click', async () => {
                if (!confirm(`Permanently delete account & details for ${u.email} (${u.roleLabel})?`)) return;
                try {
                    await api(`/api/admin/monitoring/users/${u.id}`, { method: 'DELETE' });
                    showToast(`Deleted account ${u.email}.`);
                    loadLiveUsers();
                    loadLiveOverview();
                    document.getElementById('refresh-verifications')?.click();
                } catch (err) { showToast(err.message); }
            });
            tbody.appendChild(tr);
        });
    }

    async function loadEventsMonitor() {
        const tbody = document.getElementById('adm-ev-tbody');
        if (!tbody) return;
        try {
            const rows = await api('/api/admin/monitoring/events');
            tbody.innerHTML = rows.length ? '' : '<tr><td colspan="7">No events recorded yet.</td></tr>';
            rows.forEach((e) => {
            const photos = Array.isArray(e.photos) && e.photos.length ? e.photos : (e.imageUrl ? [e.imageUrl] : []);
            const st = String(e.status || 'PUBLISHED').toUpperCase();
            const isRestricted = st === 'SUSPENDED' || st === 'BLOCKED' || st === 'CANCELLED';
            const tr = document.createElement('tr');
            tr.innerHTML = `
                <td>#${e.id}</td>
                <td>
                    <div style="display:flex;align-items:center;gap:8px;">
                        ${photos[0] ? `<a href="${esc(photos[0])}" target="_blank" rel="noopener"><img src="${esc(photos[0])}" alt="${esc(e.eventName)}" style="width:42px;height:42px;object-fit:cover;border-radius:8px;border:1px solid #e2e8f0;"></a>` : ''}
                        <div><strong>${esc(e.eventName)}</strong><br><small>${esc(e.eventType)}${photos.length ? ` · 📷 ${photos.length}` : ''}</small></div>
                    </div>
                </td>
                <td><div style="display:flex;align-items:center;gap:8px;">${renderThumb(e.organizerLogoUrl, e.organizerName, false)}<div><button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-adm-acct-email="${esc(e.organizerEmail)}">${esc(e.organizerName)}</button><br><small>${esc(e.organizerEmail)}</small></div></div></td>
                <td>${esc(e.city)} • ${esc(e.eventDate)}</td>
                <td>₹${Number(e.budget || 0).toLocaleString('en-IN')}</td>
                <td><span class="adm-audit-pill ${isRestricted ? 'is-action' : 'is-transition'}">${esc(st)}</span> <small>(SV: ${e.serviceVendorBookingsCount})</small></td>
                <td style="display:flex;gap:6px;flex-wrap:wrap;">
                    ${!isRestricted
                        ? `<button type="button" class="ew-btn ew-btn-danger ew-btn-sm adm-ev-mod" data-action="BLOCK">Block</button>`
                        : `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm adm-ev-mod" data-action="REACTIVATE">Unblock</button>`}
                </td>
            `;
            tr.querySelectorAll('.adm-ev-mod').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    const action = btn.dataset.action;
                    let reason = '';
                    if (action !== 'REACTIVATE') {
                        reason = prompt(`Security reason to block "${e.eventName}":`, 'Blocked by Admin for security review');
                        if (reason === null) return;
                    }
                    await api(`/api/admin/monitoring/events/${e.id}/status`, {
                        method: 'POST', headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ action, reason })
                    });
                    showToast(`Event "${e.eventName}" ${action === 'REACTIVATE' ? 'unblocked' : 'blocked'}.`);
                    loadEventsMonitor();
                });
            });
            tbody.appendChild(tr);
            });
            bindAccountActivityClicks(tbody);
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="7">${esc(err.message)}</td></tr>`;
        }
    }

    async function loadCastingMonitor() {
        const box = document.getElementById('adm-casting-box');
        if (!box) return;
        const d = await api('/api/admin/monitoring/casting');
        box.innerHTML = `
            <p class="ew-app-meta">${esc(d.syncNote)}</p>
            <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(140px,1fr));gap:10px;margin:12px 0;">
                <div class="ew-panel" style="padding:10px;"><small>Production Houses</small><div style="font-size:1.2rem;font-weight:700;">${d.productionHousesCount}</div></div>
                <div class="ew-panel" style="padding:10px;"><small>Projects</small><div style="font-size:1.2rem;font-weight:700;">${d.projectsCount}</div></div>
                <div class="ew-panel" style="padding:10px;"><small>Applications</small><div style="font-size:1.2rem;font-weight:700;">${d.applicationsCount}</div></div>
                <div class="ew-panel" style="padding:10px;"><small>Auditions</small><div style="font-size:1.2rem;font-weight:700;">${d.auditionsCount}</div></div>
                <div class="ew-panel" style="padding:10px;"><small>Artist Contracts</small><div style="font-size:1.2rem;font-weight:700;">${d.contractsCount}</div></div>
            </div>

            <h3>Production Houses / Studios (${(d.productionHouses || []).length})</h3>
            <div class="ew-table-wrap" style="margin-bottom:18px;"><table class="ew-table"><thead><tr><th>ID</th><th>Studio Name</th><th>Email</th><th>Verification</th><th>Status</th><th>Activity</th></tr></thead><tbody>
                ${(d.productionHouses || []).map((c) => `<tr>
                    <td>#${c.id}</td>
                    <td><div style="display:flex;align-items:center;gap:8px;">${renderThumb(c.logoUrl, c.companyName, false)}<strong>${esc(c.companyName)}</strong></div></td>
                    <td>${esc(c.email)}</td>
                    <td>${esc(c.verification)}</td>
                    <td>${esc(c.status)}</td>
                    <td><button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-adm-acct-email="${esc(c.email)}">View Activity</button></td>
                </tr>`).join('') || '<tr><td colspan="6">No casting studios yet.</td></tr>'}
            </tbody></table></div>

            <h3>Casting Projects (${(d.projects || []).length})</h3>
            <div class="ew-table-wrap"><table class="ew-table"><thead><tr><th>ID</th><th>Title</th><th>Type</th><th>Language / Region</th><th>Status</th><th>Security Action</th></tr></thead><tbody>
                ${(d.projects || []).map((p) => {
                    const st = String(p.status || 'ACTIVE').toUpperCase();
                    const isRestricted = st === 'SUSPENDED' || st === 'BLOCKED';
                    return `<tr>
                        <td>#${p.id}</td>
                        <td><div style="display:flex;align-items:center;gap:8px;">${renderThumb(p.companyLogoUrl || p.posterUrl, p.companyName || p.title, false)}<div><strong>${esc(p.title)}</strong>${p.companyName ? `<br><small>${esc(p.companyName)}</small>` : ''}</div></div></td>
                        <td>${esc(p.type)}</td>
                        <td>${esc(p.city)}</td>
                        <td><span class="adm-audit-pill ${isRestricted ? 'is-action' : 'is-transition'}">${esc(st)}</span></td>
                        <td style="display:flex;gap:6px;flex-wrap:wrap;">
                            ${!isRestricted
                                ? `<button type="button" class="ew-btn ew-btn-danger ew-btn-sm adm-cpj-mod" data-id="${p.id}" data-title="${esc(p.title)}" data-action="BLOCK">Block</button>`
                                : `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm adm-cpj-mod" data-id="${p.id}" data-title="${esc(p.title)}" data-action="REACTIVATE">Unblock</button>`}
                        </td>
                    </tr>`;
                }).join('') || '<tr><td colspan="6">No casting projects yet.</td></tr>'}
            </tbody></table></div>`;

        box.querySelectorAll('.adm-cpj-mod').forEach((btn) => {
            btn.addEventListener('click', async () => {
                const action = btn.dataset.action;
                const title = btn.dataset.title || `Project #${btn.dataset.id}`;
                let reason = '';
                if (action !== 'REACTIVATE') {
                    reason = prompt(`Security reason to block "${title}":`, 'Blocked by Admin for security review');
                    if (reason === null) return;
                }
                await api(`/api/admin/monitoring/casting/projects/${btn.dataset.id}/status`, {
                    method: 'POST', headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ action, reason })
                });
                showToast(`Casting project "${title}" ${action === 'REACTIVATE' ? 'unblocked' : 'blocked'}.`);
                loadCastingMonitor();
            });
        });

        bindAccountActivityClicks(box);
    }

    async function loadBrandsMonitor() {
        const box = document.getElementById('adm-brands-box');
        if (!box) return;
        const d = await api('/api/admin/monitoring/brands');
        const campaigns = d.campaigns || [];
        const brands = d.brands || [];
        box.innerHTML = `
            <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(150px,1fr));gap:10px;margin:12px 0;">
                <div class="ew-panel" style="padding:10px;"><small>Brand Accounts</small><div style="font-size:1.2rem;font-weight:700;">${d.brandsCount ?? brands.length}</div></div>
                <div class="ew-panel" style="padding:10px;"><small>Brand Campaigns</small><div style="font-size:1.2rem;font-weight:700;">${d.campaignsCount ?? campaigns.length}</div></div>
                <div class="ew-panel" style="padding:10px;"><small>Participants</small><div style="font-size:1.2rem;font-weight:700;">${d.participantsCount ?? 0}</div></div>
                <div class="ew-panel" style="padding:10px;"><small>Deliverables</small><div style="font-size:1.2rem;font-weight:700;">${d.deliverablesCount ?? 0}</div></div>
            </div>

            <h3 style="margin-top:14px;">Brand Promotion Campaigns (${campaigns.length})</h3>
            <div class="ew-table-wrap" style="margin-bottom:18px;"><table class="ew-table"><thead><tr><th>Code / ID</th><th>Campaign Title</th><th>Brand Email</th><th>Budget</th><th>Status</th><th>Security Action</th></tr></thead><tbody>
                ${campaigns.map((c) => {
                    const st = String(c.status || 'ACTIVE').toUpperCase();
                    const isRestricted = st === 'SUSPENDED' || st === 'BLOCKED';
                    return `<tr>
                        <td><strong>${esc(c.campaignCode || ('#' + c.id))}</strong></td>
                        <td><div style="display:flex;align-items:center;gap:8px;">${renderThumb(c.brandLogoUrl, c.title, false)}<strong>${esc(c.title)}</strong></div></td>
                        <td><button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-adm-acct-email="${esc(c.brandEmail)}">${esc(c.brandEmail || '—')}</button></td>
                        <td>₹${Number(c.totalBudget || 0).toLocaleString('en-IN')}</td>
                        <td><span class="adm-audit-pill ${isRestricted ? 'is-action' : 'is-transition'}">${esc(st)}</span></td>
                        <td style="display:flex;gap:6px;flex-wrap:wrap;">
                            ${!isRestricted
                                ? `<button type="button" class="ew-btn ew-btn-danger ew-btn-sm adm-brc-mod" data-id="${c.id}" data-title="${esc(c.title)}" data-action="BLOCK">Block</button>`
                                : `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm adm-brc-mod" data-id="${c.id}" data-title="${esc(c.title)}" data-action="REACTIVATE">Unblock</button>`}
                        </td>
                    </tr>`;
                }).join('') || '<tr><td colspan="6">No brand promotion campaigns yet.</td></tr>'}
            </tbody></table></div>

            <h3>Registered Brand Accounts (${brands.length})</h3>
            <div class="ew-table-wrap"><table class="ew-table"><thead><tr><th>ID</th><th>Brand / Name</th><th>Email</th><th>Verification</th><th>Status</th><th>Security Action</th></tr></thead><tbody>
                ${brands.map((b) => {
                    const isSusp = Boolean(b.suspended) || String(b.accountStatus || '').toUpperCase() === 'SUSPENDED';
                    return `<tr>
                        <td>#${b.id}</td>
                        <td><div style="display:flex;align-items:center;gap:8px;">${renderThumb(b.logoUrl, b.organizationName || b.fullName, false)}<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-adm-acct-id="${b.id}">${esc(b.organizationName || b.fullName)}</button></div></td>
                        <td>${esc(b.email)}</td>
                        <td>${esc(b.verificationStatus)}</td>
                        <td><span class="adm-audit-pill ${isSusp ? 'is-action' : 'is-transition'}">${esc(isSusp ? 'BLOCKED' : (b.accountStatus || 'ACTIVE'))}</span></td>
                        <td style="display:flex;gap:6px;flex-wrap:wrap;">
                            ${!isSusp
                                ? `<button type="button" class="ew-btn ew-btn-danger ew-btn-sm adm-brand-acc-mod" data-id="${b.id}" data-title="${esc(b.organizationName || b.fullName)}" data-action="SUSPEND">Block</button>`
                                : `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm adm-brand-acc-mod" data-id="${b.id}" data-title="${esc(b.organizationName || b.fullName)}" data-action="REACTIVATE">Unblock</button>`}
                        </td>
                    </tr>`;
                }).join('') || '<tr><td colspan="6">No Brand accounts registered yet.</td></tr>'}
            </tbody></table></div>`;

        box.querySelectorAll('.adm-brand-acc-mod').forEach((btn) => {
            btn.addEventListener('click', async () => {
                const action = btn.dataset.action;
                const title = btn.dataset.title || `Brand #${btn.dataset.id}`;
                let reason = '';
                if (action !== 'REACTIVATE') {
                    reason = prompt(`Security reason to block "${title}":`, 'Blocked by Admin for security review');
                    if (reason === null) return;
                }
                await api(`/api/admin/monitoring/users/${btn.dataset.id}/status`, {
                    method: 'POST', headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ action, reason })
                });
                showToast(`Brand account "${title}" ${action === 'REACTIVATE' ? 'unblocked' : 'blocked'}.`);
                loadBrandsMonitor();
            });
        });

        box.querySelectorAll('.adm-brc-mod').forEach((btn) => {
            btn.addEventListener('click', async () => {
                const action = btn.dataset.action;
                const title = btn.dataset.title || `Campaign #${btn.dataset.id}`;
                let reason = '';
                if (action !== 'REACTIVATE') {
                    reason = prompt(`Security reason to block "${title}":`, 'Blocked by Admin for security review');
                    if (reason === null) return;
                }
                await api(`/api/admin/monitoring/brands/campaigns/${btn.dataset.id}/status`, {
                    method: 'POST', headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ action, reason })
                });
                showToast(`Brand promotion "${title}" ${action === 'REACTIVATE' ? 'unblocked' : 'blocked'}.`);
                loadBrandsMonitor();
            });
        });
        bindAccountActivityClicks(box);
    }

    function renderVendorsTablesInto(venBox, v, onRefresh) {
        if (!venBox) return;
        venBox.innerHTML = `
            <h3>Venue Providers (${(v.venues || []).length})</h3>
            <div class="ew-table-wrap"><table class="ew-table"><thead><tr><th>Venue</th><th>Type</th><th>City</th><th>Price/Day</th><th>Status</th><th>Security Action</th></tr></thead><tbody>
                ${(v.venues || []).map((x) => {
                    const st = String(x.status || 'ACTIVE').toUpperCase();
                    const isRestricted = st === 'SUSPENDED' || st === 'BLOCKED';
                    return `<tr>
                        <td><div style="display:flex;align-items:center;gap:8px;">${renderThumb(x.logoUrl, x.venueName, false)}<div><strong>${esc(x.venueName)}</strong><br>${x.vendorEmail ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" style="margin-top:4px;padding:2px 8px;font-size:0.75rem;" data-adm-acct-email="${esc(x.vendorEmail)}">${esc(x.vendorEmail)}</button>` : ''}</div></div></td>
                        <td>${esc(x.venueType)}</td>
                        <td>${esc(x.city)}</td>
                        <td>₹${x.pricePerDay}</td>
                        <td><span class="adm-audit-pill ${isRestricted ? 'is-action' : 'is-transition'}">${esc(st)}</span></td>
                        <td style="display:flex;gap:6px;flex-wrap:wrap;">
                            ${!isRestricted
                                ? `<button type="button" class="ew-btn ew-btn-danger ew-btn-sm adm-ven-mod" data-id="${x.id}" data-title="${esc(x.venueName)}" data-action="BLOCK">Block</button>`
                                : `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm adm-ven-mod" data-id="${x.id}" data-title="${esc(x.venueName)}" data-action="REACTIVATE">Unblock</button>`}
                        </td>
                    </tr>`;
                }).join('') || '<tr><td colspan="6">No venues.</td></tr>'}
            </tbody></table></div>
            <h3 style="margin-top:16px;">Service Vendors (${(v.serviceVendors || []).length})</h3>
            <div class="ew-table-wrap"><table class="ew-table"><thead><tr><th>Business</th><th>Category</th><th>City</th><th>Services</th><th>Verified</th><th>Account</th><th>Security Action</th></tr></thead><tbody>
                ${(v.serviceVendors || []).map((x) => {
                    const isSusp = Boolean(x.suspended);
                    return `<tr>
                        <td><div style="display:flex;align-items:center;gap:8px;">${renderThumb(x.logoUrl, x.businessName, false)}<div><button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-adm-acct-id="${x.vendorId}">${esc(x.businessName)}</button><br><small>${esc(x.email || '')}</small></div></div></td>
                        <td>${esc(x.vendorCategory)}</td>
                        <td>${esc(x.city)}</td>
                        <td>${x.servicesCount}</td>
                        <td>${esc(x.verified)}</td>
                        <td><span class="adm-audit-pill ${isSusp ? 'is-action' : 'is-transition'}">${esc(isSusp ? 'BLOCKED' : (x.accountStatus || 'ACTIVE'))}</span></td>
                        <td style="display:flex;gap:6px;flex-wrap:wrap;">
                            ${!isSusp
                                ? `<button type="button" class="ew-btn ew-btn-danger ew-btn-sm adm-sv-mod" data-id="${x.vendorId}" data-title="${esc(x.businessName)}" data-action="SUSPEND">Block</button>`
                                : `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm adm-sv-mod" data-id="${x.vendorId}" data-title="${esc(x.businessName)}" data-action="REACTIVATE">Unblock</button>`}
                        </td>
                    </tr>`;
                }).join('') || '<tr><td colspan="7">No service vendors.</td></tr>'}
            </tbody></table></div>`;

        venBox.querySelectorAll('.adm-ven-mod').forEach((btn) => {
            btn.addEventListener('click', async () => {
                const action = btn.dataset.action;
                const title = btn.dataset.title || `Venue #${btn.dataset.id}`;
                let reason = '';
                if (action !== 'REACTIVATE') {
                    reason = prompt(`Security reason to block "${title}":`, 'Blocked by Admin for security review');
                    if (reason === null) return;
                }
                await api(`/api/admin/monitoring/vendors/venues/${btn.dataset.id}/status`, {
                    method: 'POST', headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ action, reason })
                });
                showToast(`Venue "${title}" ${action === 'REACTIVATE' ? 'unblocked' : 'blocked'}.`);
                onRefresh();
            });
        });
        venBox.querySelectorAll('.adm-sv-mod').forEach((btn) => {
            btn.addEventListener('click', async () => {
                const action = btn.dataset.action;
                const title = btn.dataset.title || `Vendor #${btn.dataset.id}`;
                let reason = '';
                if (action !== 'REACTIVATE') {
                    reason = prompt(`Security reason to block "${title}":`, 'Blocked by Admin for security review');
                    if (reason === null) return;
                }
                await api(`/api/admin/monitoring/users/${btn.dataset.id}/status`, {
                    method: 'POST', headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ action, reason })
                });
                showToast(`Service vendor "${title}" ${action === 'REACTIVATE' ? 'unblocked' : 'blocked'}.`);
                onRefresh();
            });
        });
        bindAccountActivityClicks(venBox);
    }

    async function loadPortalsVendorsMonitor() {
        const pmVenBox = document.getElementById('adm-pm-vendors-box');
        if (!pmVenBox) return;
        try {
            const v = await api('/api/admin/monitoring/vendors');
            renderVendorsTablesInto(pmVenBox, v, loadPortalsVendorsMonitor);
        } catch (err) {
            pmVenBox.innerHTML = `<div class="ew-panel"><p class="ew-app-meta">${esc(err.message)}</p></div>`;
        }
    }

    async function loadProfessionalsMonitor() {
        const box = document.getElementById('adm-pm-professionals-box');
        if (!box) return;
        try {
            const params = new URLSearchParams();
            params.set('role', 'ACTOR,USER,INFLUENCER');
            const st = document.getElementById('adm-pro-stat')?.value || '';
            const q = document.getElementById('adm-pro-search')?.value.trim() || '';
            if (st) params.set('accountStatus', st);
            if (q) params.set('q', q);
            const rows = await api(`/api/admin/monitoring/users?${params.toString()}`);
            box.innerHTML = `
                <div class="ew-table-wrap"><table class="ew-table">
                    <thead><tr><th>ID</th><th>Name</th><th>Email / Phone</th><th>City</th><th>Portal Role</th><th>Account</th><th>Actions</th></tr></thead>
                    <tbody>
                        ${(Array.isArray(rows) ? rows : []).map((u) => {
                            const isSusp = Boolean(u.suspended);
                            const roleLbl = (u.role === 'ACTOR' || u.role === 'USER') ? 'Professionals & Users' : (u.roleLabel || u.role);
                            return `<tr>
                                <td>#${u.id}</td>
                                <td><div style="display:flex;align-items:center;gap:8px;">${renderThumb(u.profilePhotoUrl, u.fullName, true)}<div><button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-adm-acct-id="${u.id}">${esc(u.fullName)}</button>${u.organizationName ? `<br><small>${esc(u.organizationName)}</small>` : ''}</div></div></td>
                                <td>${esc(u.email)}<br><small>${esc(u.phone || '')}</small></td>
                                <td>${esc(u.city || '—')}</td>
                                <td><span class="adm-audit-pill">${esc(roleLbl)}</span></td>
                                <td><span class="adm-audit-pill ${isSusp ? 'is-action' : 'is-transition'}">${esc(isSusp ? 'BLOCKED' : 'ACTIVE')}</span></td>
                                <td style="display:flex;gap:6px;flex-wrap:wrap;">
                                    ${!isSusp
                                        ? `<button type="button" class="ew-btn ew-btn-danger ew-btn-sm adm-pro-mod" data-id="${u.id}" data-email="${esc(u.email)}" data-action="SUSPEND">Block</button>`
                                        : `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm adm-pro-mod" data-id="${u.id}" data-email="${esc(u.email)}" data-action="REACTIVATE">Unblock</button>`}
                                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm adm-pro-del" data-id="${u.id}" data-email="${esc(u.email)}">Delete</button>
                                </td>
                            </tr>`;
                        }).join('') || '<tr><td colspan="7" style="text-align:center;padding:18px;">No matching professionals or users.</td></tr>'}
                    </tbody>
                </table></div>`;

            box.querySelectorAll('.adm-pro-mod').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    const action = btn.dataset.action;
                    const email = btn.dataset.email || `#${btn.dataset.id}`;
                    let reason = '';
                    if (action !== 'REACTIVATE') {
                        reason = prompt(`Security reason to block ${email}:`, 'Blocked by Admin for security review');
                        if (reason === null) return;
                    }
                    await api(`/api/admin/monitoring/users/${btn.dataset.id}/status`, {
                        method: 'POST', headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ action, reason })
                    });
                    showToast(`${email} ${action === 'REACTIVATE' ? 'unblocked' : 'blocked'}.`);
                    loadProfessionalsMonitor();
                });
            });
            box.querySelectorAll('.adm-pro-del').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    const email = btn.dataset.email || `#${btn.dataset.id}`;
                    if (!confirm(`Permanently delete account & details for ${email}?`)) return;
                    await api(`/api/admin/monitoring/users/${btn.dataset.id}`, { method: 'DELETE' });
                    showToast(`Deleted account ${email}.`);
                    loadProfessionalsMonitor();
                });
            });
            bindAccountActivityClicks(box);
        } catch (err) {
            box.innerHTML = `<div class="ew-panel"><p class="ew-app-meta">${esc(err.message)}</p></div>`;
        }
    }

    async function loadVendorsAndBookingsMonitor() {
        const [v, enq, qtn, bk] = await Promise.all([
            api('/api/admin/monitoring/vendors'),
            api('/api/admin/monitoring/enquiries'),
            api('/api/admin/monitoring/quotations'),
            api('/api/admin/monitoring/bookings')
        ]);
        const venBox = document.getElementById('adm-ven-box');
        renderVendorsTablesInto(venBox, v, loadVendorsAndBookingsMonitor);
        const eqbBox = document.getElementById('adm-eqb-box');
        if (eqbBox) {
            eqbBox.innerHTML = `
                <h3>Unified Enquiries (${enq.length})</h3>
                <div class="ew-table-wrap"><table class="ew-table"><thead><tr><th>Code</th><th>Module</th><th>Sender</th><th>Receiver</th><th>Date</th><th>Status</th></tr></thead><tbody>
                    ${enq.map((x) => `<tr><td><strong>${esc(x.code)}</strong></td><td>${esc(x.module)}</td><td>${esc(x.sender)}</td><td>${esc(x.receiver)}</td><td>${esc(x.eventDate)}</td><td>${esc(x.status)}</td></tr>`).join('') || '<tr><td colspan="6">No enquiries.</td></tr>'}
                </tbody></table></div>
                <h3 style="margin-top:16px;">Unified Quotations (${qtn.length})</h3>
                <div class="ew-table-wrap"><table class="ew-table"><thead><tr><th>Code</th><th>Module</th><th>Customer</th><th>Provider</th><th>Amount</th><th>Status</th></tr></thead><tbody>
                    ${qtn.map((x) => `<tr><td><strong>${esc(x.code)}</strong></td><td>${esc(x.module)}</td><td>${esc(x.customer)}</td><td>${esc(x.provider)}</td><td>₹${x.amount}</td><td>${esc(x.status)}</td></tr>`).join('') || '<tr><td colspan="6">No quotations.</td></tr>'}
                </tbody></table></div>
                <h3 style="margin-top:16px;">Unified Bookings (${bk.length})</h3>
                <div class="ew-table-wrap"><table class="ew-table"><thead><tr><th>Code</th><th>Module</th><th>Customer</th><th>Provider</th><th>Date</th><th>Amount</th><th>Status</th></tr></thead><tbody>
                    ${bk.map((x) => `<tr><td><strong>${esc(x.code)}</strong></td><td>${esc(x.module)}</td><td>${esc(x.customer)}</td><td>${esc(x.provider)}</td><td>${esc(x.date)}</td><td>₹${x.amount}</td><td>${esc(x.status)}</td></tr>`).join('') || '<tr><td colspan="7">No bookings.</td></tr>'}
                </tbody></table></div>`;
        }
    }

    const agrModal = document.getElementById('adm-agreement-modal');
    const agrBody = document.getElementById('adm-agr-modal-body');
    const agrTitle = document.getElementById('adm-agr-modal-title');
    document.getElementById('adm-agr-modal-close')?.addEventListener('click', () => { if (agrModal) agrModal.hidden = true; });
    agrModal?.addEventListener('click', (e) => { if (e.target === agrModal) agrModal.hidden = true; });

    function openAgreementModal(c, paymentInfo = null) {
        if (!agrModal || !agrBody || !c) return;
        const fmtInr = (val) => '₹' + Number(val || 0).toLocaleString('en-IN');
        const fmtDt = (raw) => {
            const s = String(raw || '').trim();
            return s ? s.replace('T', ' ').replace(/\.\d+$/, '').slice(0, 19) : '—';
        };
        const firstSigned = Boolean(c.acceptedByFirstParty);
        const secondSigned = Boolean(c.acceptedBySecondParty);
        const bothSigned = firstSigned && secondSigned;
        const sigPill = bothSigned
            ? '<span class="adm-audit-pill is-transition">BOTH PARTIES SIGNED ✓</span>'
            : ((firstSigned || secondSigned)
                ? '<span class="adm-audit-pill is-action">PARTIALLY SIGNED (1/2)</span>'
                : '<span class="adm-audit-pill is-action">AWAITING SIGNATURES</span>');
        const schedule = (c.startDate || c.endDate) ? `${c.startDate || 'TBD'} → ${c.endDate || 'TBD'}` : 'Not specified';
        if (agrTitle) agrTitle.textContent = `${c.contractNumber || 'Agreement'} — Both Parties & Terms`;

        agrBody.innerHTML = `
            <div class="ew-panel" style="padding:12px;margin-bottom:14px;">
                <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:10px;flex-wrap:wrap;">
                    <div>
                        <strong style="font-size:1.05rem;">${esc(c.title || c.serviceDetails || c.contractNumber)}</strong>
                        <div class="ew-app-meta">${esc(c.contractNumber)} &bull; ${esc(c.relatedModule || c.contractType || 'CONTRACT')} ${c.relatedRecordId ? `#${esc(c.relatedRecordId)}` : ''} &bull; Source: ${esc(c.source || 'PLATFORM_CONTRACT')}</div>
                    </div>
                    <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                        ${sigPill}
                        <span class="adm-audit-pill">${esc(c.contractStatus || 'ACTIVE')}</span>
                    </div>
                </div>
                <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(160px,1fr));gap:8px;margin-top:10px;font-size:0.84rem;">
                    <div><strong>Agreed Amount:</strong> ${fmtInr(c.agreedAmount || paymentInfo?.totalAmount || 0)}</div>
                    ${paymentInfo ? `<div><strong>Paid:</strong> <span style="color:#065f46;font-weight:700;">${fmtInr(paymentInfo.paidAmount)}</span>${paymentInfo.pendingAmount > 0 ? ` &bull; <span style="color:#b91c1c;font-weight:700;">Pending: ${fmtInr(paymentInfo.pendingAmount)}</span>` : ''}</div>` : ''}
                    <div><strong>Schedule:</strong> ${esc(schedule)}</div>
                    <div><strong>Created:</strong> ${esc(fmtDt(c.createdAt))}</div>
                </div>
            </div>

            <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:12px;margin-bottom:14px;">
                <div class="ew-panel" style="padding:12px;border-left:4px solid ${firstSigned ? '#16a34a' : '#d97706'};">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;margin-bottom:6px;">
                        <span style="font-size:0.72rem;font-weight:800;text-transform:uppercase;color:#6b4440;">First Party (${esc(c.firstPartyRole || 'Party 1')})</span>
                        <span class="adm-audit-pill ${firstSigned ? 'is-transition' : 'is-action'}">${firstSigned ? 'SIGNED ✓' : 'PENDING'}</span>
                    </div>
                    <strong style="font-size:0.98rem;">${esc(c.firstPartyName || '—')}</strong>
                    ${c.firstPartyEmail ? `<div class="ew-app-meta">${esc(c.firstPartyEmail)}</div>` : ''}
                    <div style="font-size:0.78rem;margin-top:6px;"><strong>Signer:</strong> ${esc(c.firstPartySignatureName || c.firstPartyName || '—')}</div>
                    <div style="font-size:0.78rem;"><strong>Signed At:</strong> ${firstSigned ? esc(fmtDt(c.firstPartySignedAt || c.createdAt)) : 'Not signed yet'}</div>
                    ${c.firstPartySignatureData ? `<img src="${esc(c.firstPartySignatureData)}" alt="First Party Signature" style="max-height:56px;max-width:100%;margin-top:8px;border:1px solid #d1d5db;border-radius:6px;padding:3px;background:#fff;">` : ''}
                </div>

                <div class="ew-panel" style="padding:12px;border-left:4px solid ${secondSigned ? '#16a34a' : '#d97706'};">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;margin-bottom:6px;">
                        <span style="font-size:0.72rem;font-weight:800;text-transform:uppercase;color:#6b4440;">Second Party (${esc(c.secondPartyRole || 'Party 2')})</span>
                        <span class="adm-audit-pill ${secondSigned ? 'is-transition' : 'is-action'}">${secondSigned ? 'SIGNED ✓' : 'PENDING'}</span>
                    </div>
                    <strong style="font-size:0.98rem;">${esc(c.secondPartyName || '—')}</strong>
                    ${c.secondPartyEmail ? `<div class="ew-app-meta">${esc(c.secondPartyEmail)}</div>` : ''}
                    <div style="font-size:0.78rem;margin-top:6px;"><strong>Signer:</strong> ${esc(c.secondPartySignatureName || (secondSigned ? c.secondPartyName : '—'))}</div>
                    <div style="font-size:0.78rem;"><strong>Signed At:</strong> ${secondSigned ? esc(fmtDt(c.secondPartySignedAt || c.acceptedAt)) : 'Not signed yet'}</div>
                    ${c.secondPartySignatureData ? `<img src="${esc(c.secondPartySignatureData)}" alt="Second Party Signature" style="max-height:56px;max-width:100%;margin-top:8px;border:1px solid #d1d5db;border-radius:6px;padding:3px;background:#fff;">` : ''}
                </div>
            </div>

            ${c.serviceDetails ? `<div class="ew-panel" style="padding:11px;margin-bottom:10px;"><strong style="font-size:0.8rem;text-transform:uppercase;">Scope / Service Details</strong><div style="font-size:0.86rem;margin-top:4px;white-space:pre-wrap;">${esc(c.serviceDetails)}</div></div>` : ''}
            ${c.deliverables ? `<div class="ew-panel" style="padding:11px;margin-bottom:10px;"><strong style="font-size:0.8rem;text-transform:uppercase;">Deliverables</strong><div style="font-size:0.86rem;margin-top:4px;white-space:pre-wrap;">${esc(c.deliverables)}</div></div>` : ''}
            ${c.paymentTerms ? `<div class="ew-panel" style="padding:11px;margin-bottom:10px;"><strong style="font-size:0.8rem;text-transform:uppercase;">Payment Terms &amp; Milestones</strong><div style="font-size:0.86rem;margin-top:4px;white-space:pre-wrap;">${esc(c.paymentTerms)}</div></div>` : ''}
            <div class="ew-panel" style="padding:11px;margin-bottom:12px;"><strong style="font-size:0.8rem;text-transform:uppercase;">Terms &amp; Conditions</strong><div style="font-size:0.86rem;margin-top:4px;white-space:pre-wrap;">${esc(c.termsAndConditions || 'Standard Entertainment World two-party agreement terms apply.')}</div></div>
            ${c.terminationTerms ? `<div class="ew-panel" style="padding:11px;margin-bottom:12px;"><strong style="font-size:0.8rem;text-transform:uppercase;">Cancellation / Termination Policy</strong><div style="font-size:0.86rem;margin-top:4px;white-space:pre-wrap;">${esc(c.terminationTerms)}</div></div>` : ''}

            <div style="display:flex;justify-content:flex-end;gap:8px;">
                <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" id="adm-agr-download-pdf">Download Signed Agreement</button>
            </div>
        `;
        document.getElementById('adm-agr-download-pdf')?.addEventListener('click', () => {
            if (window.EWInvoicePdf?.downloadSignedContract) {
                window.EWInvoicePdf.downloadSignedContract({
                    ...c,
                    title: c.title || `${c.relatedModule || 'Platform'} Contract (${c.contractNumber})`,
                    agreedAmount: c.agreedAmount || paymentInfo?.totalAmount || 0,
                    paidAmount: paymentInfo?.paidAmount,
                    pendingAmount: paymentInfo?.pendingAmount,
                    status: c.contractStatus
                });
            }
        });
        agrModal.hidden = false;
    }

    async function loadContractsAndPaymentsMonitor() {
        const [ctrs, pays, rzp] = await Promise.all([
            api('/api/admin/monitoring/contracts'),
            api('/api/admin/monitoring/payments'),
            api('/api/admin/monitoring/razorpay-transactions').catch(() => [])
        ]);
        const box = document.getElementById('adm-cp-box');
        if (!box) return;

        const fmtInr = (val) => '₹' + Number(val || 0).toLocaleString('en-IN');
        const splitDateTime = (raw) => {
            const clean = String(raw || '').replace('T', ' ').trim();
            if (!clean) return { date: '—', time: '—' };
            const [dPart, tPart] = clean.split(/\s+/);
            return {
                date: dPart ? dPart.slice(0, 10) : '—',
                time: tPart ? tPart.slice(0, 8) : '00:00:00'
            };
        };

        const ctrList = Array.isArray(ctrs) ? ctrs : [];
        const ctrByUid = new Map(ctrList.map((c) => [String(c.uid || c.id), c]));
        const ctrByModuleRecord = new Map();
        const modKey = (m) => {
            const s = String(m || '').trim().toUpperCase();
            if (!s) return '';
            if (s.includes('VENUE')) return 'VENUE_BOOKING';
            if (s.includes('CATEGORY_VENDOR') || s.includes('VENDOR_BOOKING')) return 'CATEGORY_VENDOR_BOOKING';
            if (s.includes('CASTING')) return 'CASTING_CONTRACT';
            if (s.includes('DIRECT_HIRE')) return 'BRAND_DIRECT_HIRE';
            if (s.includes('BRAND_PROMO') || s.includes('BRAND_CONTRACT') || s.includes('BRAND_INVIT')) return 'BRAND_PROMOTIONS';
            if (s.includes('EVENT')) return 'EVENT_MANAGEMENT';
            return s;
        };
        ctrList.forEach((c) => {
            if (c.relatedModule && c.relatedRecordId != null) {
                ctrByModuleRecord.set(`${String(c.relatedModule).toUpperCase()}::${c.relatedRecordId}`, c);
                ctrByModuleRecord.set(`${modKey(c.relatedModule)}::${c.relatedRecordId}`, c);
            }
        });

        const findLinkedContract = (module, recordId, payerId, receiverId, payerName, receiverName) => {
            const mUp = String(module || '').toUpperCase();
            const mNorm = modKey(module);
            if (recordId != null) {
                const exact = ctrByModuleRecord.get(`${mUp}::${recordId}`) || ctrByModuleRecord.get(`${mNorm}::${recordId}`);
                if (exact) return exact;
            }
            const pName = String(payerName || '').trim().toLowerCase();
            const rName = String(receiverName || '').trim().toLowerCase();
            return ctrList.find((c) => {
                const samePartiesById = payerId != null && receiverId != null
                    && ((String(c.firstPartyId) === String(payerId) && String(c.secondPartyId) === String(receiverId))
                        || (String(c.firstPartyId) === String(receiverId) && String(c.secondPartyId) === String(payerId)));
                const samePartiesByName = pName && rName
                    && ((String(c.firstPartyName || '').toLowerCase() === pName && String(c.secondPartyName || '').toLowerCase() === rName)
                        || (String(c.firstPartyName || '').toLowerCase() === rName && String(c.secondPartyName || '').toLowerCase() === pName));
                if (!(samePartiesById || samePartiesByName)) return false;
                return !mNorm || modKey(c.relatedModule) === mNorm;
            }) || null;
        };

        const isSubscriptionRecord = (mod) => String(mod || '').trim().toUpperCase().includes('SUBSCRIPTION');

        const resolvePaymentStage = (totalAmt, paidAmt, pendAmt, status) => {
            const st = String(status || '').toUpperCase();
            if (paidAmt <= 0 || st === 'CREATED' || st === 'FAILED') return { label: 'UNPAID / PENDING', cls: 'is-action' };
            if (pendAmt > 0 || (totalAmt > 0 && paidAmt < totalAmt)) return { label: 'ADVANCE ONLY', cls: 'is-action' };
            return { label: 'FULL PAYMENT', cls: 'is-transition' };
        };

        const renderSignedStatusHtml = (c) => {
            const p1 = Boolean(c.acceptedByFirstParty);
            const p2 = Boolean(c.acceptedBySecondParty);
            const both = p1 && p2;
            const summary = both ? 'Both Signed ✓' : ((p1 || p2) ? '1/2 Signed' : 'Unsigned');
            const summaryCls = both ? 'is-transition' : 'is-action';
            return `
                <div style="margin-top:4px;display:flex;gap:4px;flex-wrap:wrap;align-items:center;">
                    <span class="adm-audit-pill ${summaryCls}" style="font-size:0.68rem;padding:2px 6px;">${summary}</span>
                    <small style="color:${p1 ? '#065f46' : '#92400e'};font-weight:700;">P1: ${p1 ? 'Signed' : 'Pending'}</small>
                    <small style="color:${p2 ? '#065f46' : '#92400e'};font-weight:700;">• P2: ${p2 ? 'Signed' : 'Pending'}</small>
                </div>
            `;
        };

        const unifiedTxns = [
            ...(Array.isArray(pays) ? pays : []).filter((p) => !isSubscriptionRecord(p.relatedModule)).map((p) => {
                const linkedCtr = findLinkedContract(p.relatedModule, p.relatedRecordId, p.payerId, p.receiverId, p.payerName, p.receiverName);
                const totalAmt = Number(p.totalAmount ?? p.paidAmount ?? (linkedCtr?.agreedAmount || 0));
                const paidAmt = Number(p.paidAmount ?? 0);
                const pendAmt = Number(p.pendingAmount ?? Math.max(0, totalAmt - paidAmt));
                const st = String(p.paymentStatus || 'PAID').toUpperCase();
                return {
                    key: `pay-${p.id || p.transactionReference}`,
                    ref: p.transactionReference || `PAY-${p.id}`,
                    date: p.paymentDate || p.createdAt || '',
                    module: p.relatedModule || 'CONTRACT_PAYMENT',
                    relatedRecordId: p.relatedRecordId || null,
                    linkedContract: linkedCtr,
                    route: (p.payerRole || p.receiverRole)
                        ? `${p.payerRole || 'USER'} → ${p.receiverRole || 'PARTNER'}`
                        : (p.relatedModule || 'Contract Settlement'),
                    payer: p.payerName || 'Payer',
                    receiver: p.receiverName || 'Receiver',
                    method: p.paymentMethod || 'PLATFORM',
                    description: p.description || `${p.relatedModule || 'Contract'} #${p.relatedRecordId || ''}`.trim(),
                    totalAmount: totalAmt,
                    paidAmount: paidAmt,
                    pendingAmount: pendAmt,
                    paymentStage: resolvePaymentStage(totalAmt, paidAmt, pendAmt, st),
                    status: st,
                    invoicePayload: {
                        invoiceNumber: p.transactionReference || `EW-PAY-${p.id}`,
                        title: `${p.relatedModule || 'Contract'} Settlement`,
                        payerName: p.payerName || '',
                        sourceLabel: `${p.payerName || 'Payer'} → ${p.receiverName || 'Receiver'}`,
                        itemSubtitle: p.description || `${p.relatedModule || 'Contract'} #${p.relatedRecordId || ''}`,
                        paymentMethod: p.paymentMethod || 'PLATFORM',
                        paymentReference: p.transactionReference || '',
                        subtotal: paidAmt || totalAmt,
                        totalAmount: totalAmt,
                        paidAmount: paidAmt,
                        pendingAmount: pendAmt,
                        status: p.paymentStatus || 'PAID',
                        createdAt: p.paymentDate || p.createdAt || ''
                    }
                };
            }),
            ...(Array.isArray(rzp) ? rzp : []).filter((t) => !isSubscriptionRecord(t.moduleType)).map((t) => {
                const linkedCtr = findLinkedContract(t.moduleType, t.referenceId, t.payerUserId, null, t.payerName, '');
                const totalAmt = Number(t.amountInr ?? 0);
                const isPaid = String(t.status || '').toUpperCase() === 'PAID';
                const paidAmt = isPaid ? totalAmt : 0;
                const pendAmt = isPaid ? 0 : totalAmt;
                const st = String(t.status || 'CREATED').toUpperCase();
                return {
                    key: `rzp-${t.id || t.internalTxnRef}`,
                    ref: t.internalTxnRef || t.razorpayOrderId || `RZP-${t.id}`,
                    date: t.verifiedAt || t.createdAt || '',
                    module: t.moduleType || 'CONTRACT_RAZORPAY',
                    relatedRecordId: t.referenceId || null,
                    linkedContract: linkedCtr,
                    route: `${t.payerRole || 'USER'} → ${t.moduleType || 'GATEWAY'}`,
                    payer: t.payerName || 'Customer',
                    receiver: linkedCtr ? (linkedCtr.secondPartyName || 'Contract Party') : 'Contract / Escrow Settlement',
                    method: 'RAZORPAY',
                    description: `Order: ${t.razorpayOrderId || '—'}${t.razorpayPaymentId ? ` • Pay ID: ${t.razorpayPaymentId}` : ''}`,
                    totalAmount: totalAmt,
                    paidAmount: paidAmt,
                    pendingAmount: pendAmt,
                    paymentStage: resolvePaymentStage(totalAmt, paidAmt, pendAmt, st),
                    status: st,
                    invoicePayload: {
                        invoiceNumber: t.internalTxnRef || t.razorpayPaymentId || t.razorpayOrderId || `RZP-${t.id}`,
                        title: `${t.moduleType || 'Contract'} Settlement`,
                        payerName: `${t.payerName || 'Customer'} (${t.payerRole || ''})`,
                        sourceLabel: t.payerEmail || t.moduleType || 'Razorpay Gateway',
                        itemSubtitle: `Razorpay Order: ${t.razorpayOrderId || '—'} | Payment ID: ${t.razorpayPaymentId || '—'}`,
                        paymentMethod: 'RAZORPAY',
                        paymentReference: t.razorpayPaymentId || t.razorpayOrderId || t.internalTxnRef || '',
                        subtotal: totalAmt,
                        totalAmount: totalAmt,
                        paidAmount: totalAmt,
                        status: t.status || 'PAID',
                        createdAt: t.verifiedAt || t.createdAt || ''
                    }
                };
            })
        ].sort((a, b) => String(b.date || '').localeCompare(String(a.date || '')));

        const totalPaidVol = unifiedTxns.reduce((sum, x) => sum + Number(x.paidAmount || 0), 0);
        const totalPendingVol = unifiedTxns.reduce((sum, x) => sum + Number(x.pendingAmount || 0), 0);
        const txnByKey = new Map(unifiedTxns.map((t) => [t.key, t]));

        const bindTopScrollbar = (topScrollId, topInnerId, wrapId, tableId) => {
            const topScroll = document.getElementById(topScrollId);
            const topInner = document.getElementById(topInnerId);
            const wrap = document.getElementById(wrapId);
            const table = document.getElementById(tableId);
            if (!topScroll || !topInner || !wrap || !table) return;
            const syncWidth = () => {
                const sw = table.scrollWidth;
                topInner.style.width = `${sw}px`;
                topScroll.style.display = sw > wrap.clientWidth + 2 ? 'block' : 'none';
            };
            let syncing = false;
            topScroll.addEventListener('scroll', () => {
                if (syncing) return;
                syncing = true;
                wrap.scrollLeft = topScroll.scrollLeft;
                syncing = false;
            });
            wrap.addEventListener('scroll', () => {
                if (syncing) return;
                syncing = true;
                topScroll.scrollLeft = wrap.scrollLeft;
                syncing = false;
            });
            requestAnimationFrame(syncWidth);
            setTimeout(syncWidth, 120);
            if (typeof ResizeObserver !== 'undefined') {
                new ResizeObserver(syncWidth).observe(wrap);
                new ResizeObserver(syncWidth).observe(table);
            }
        };

        const renderPartyCell = (label, name, role, email, signed, signedAt) => {
            const dt = signed && signedAt ? splitDateTime(signedAt) : null;
            return `
                <div style="min-width:200px;line-height:1.38;">
                    <div style="display:flex;align-items:center;gap:5px;flex-wrap:wrap;margin-bottom:2px;">
                        <strong style="font-size:0.84rem;color:#6e1111;">${esc(name || '—')}</strong>
                        ${role ? `<span class="adm-audit-pill" style="font-size:0.64rem;padding:1px 6px;">${esc(role)}</span>` : ''}
                    </div>
                    ${email ? `<div style="font-size:0.74rem;color:#5c3a36;">${esc(email)}</div>` : ''}
                    <div style="margin-top:3px;font-size:0.72rem;font-weight:700;color:${signed ? '#15803d' : '#b45309'};">
                        ${esc(label)}: ${signed ? `Signed ✓${dt && dt.date !== '—' ? ` (${esc(dt.date)})` : ''}` : 'Pending Signature'}
                    </div>
                </div>`;
        };

        const renderCpTables = (query = '') => {
            const q = query.trim().toLowerCase();
            const filteredCtrs = ctrList.filter((c) => !q || [
                c.contractNumber, c.title, c.relatedModule, c.contractType, c.contractStatus,
                c.firstPartyName, c.firstPartyRole, c.firstPartyEmail,
                c.secondPartyName, c.secondPartyRole, c.secondPartyEmail,
                c.serviceDetails, c.deliverables
            ].join(' ').toLowerCase().includes(q));
            const filteredTxns = unifiedTxns.filter((t) => !q || [t.ref, t.module, t.route, t.payer, t.receiver, t.method, t.description, t.status, t.paymentStage.label, t.linkedContract?.contractNumber || '', t.linkedContract?.firstPartyName || '', t.linkedContract?.secondPartyName || '', t.linkedContract?.firstPartyEmail || '', t.linkedContract?.secondPartyEmail || '', t.linkedContract?.title || ''].join(' ').toLowerCase().includes(q));

            const host = document.getElementById('adm-cp-tables');
            if (!host) return;
            host.innerHTML = `
                <h3 style="margin:12px 0 6px;">All Platform Contracts &amp; Both-Party Details (${filteredCtrs.length})</h3>
                <div class="adm-top-xscroll" id="adm-ctr-top-xscroll"><div class="adm-top-xscroll-inner" id="adm-ctr-top-xscroll-inner"></div></div>
                <div class="ew-table-wrap adm-cp-scroll-wrap" id="adm-ctr-wrap"><table class="ew-table" id="adm-ctr-table">
                    <thead><tr><th>Contract # &amp; Module</th><th>First Party (Client / Issuer)</th><th>Second Party (Partner / Talent)</th><th>Scope, Deliverables &amp; Schedule</th><th>Agreed Amount &amp; Status</th><th>Agreement</th></tr></thead>
                    <tbody>
                        ${filteredCtrs.map((c) => {
                            const sched = (c.startDate || c.endDate) ? `${c.startDate || 'TBD'} → ${c.endDate || 'TBD'}` : '';
                            const p1 = Boolean(c.acceptedByFirstParty);
                            const p2 = Boolean(c.acceptedBySecondParty);
                            const both = p1 && p2;
                            return `
                            <tr>
                                <td style="min-width:170px;">
                                    <strong>${esc(c.contractNumber || ('CTR-' + c.id))}</strong>
                                    <div style="font-size:0.76rem;font-weight:700;color:#3d2422;margin-top:2px;">${esc(c.title || 'Agreement')}</div>
                                    <div style="margin-top:3px;"><span class="adm-audit-pill" style="font-size:0.66rem;">${esc(c.relatedModule || c.contractType || 'CONTRACT')}</span></div>
                                </td>
                                <td>${renderPartyCell('Party 1', c.firstPartyName, c.firstPartyRole, c.firstPartyEmail, p1, c.firstPartySignedAt || c.createdAt)}</td>
                                <td>${renderPartyCell('Party 2', c.secondPartyName, c.secondPartyRole, c.secondPartyEmail, p2, c.secondPartySignedAt || c.acceptedAt)}</td>
                                <td style="min-width:210px;font-size:0.8rem;">
                                    <div>${esc(c.serviceDetails || 'Standard platform agreement')}</div>
                                    ${c.deliverables ? `<div style="font-size:0.74rem;color:#5c3a36;margin-top:2px;"><strong>Deliverables:</strong> ${esc(c.deliverables)}</div>` : ''}
                                    ${sched ? `<div style="font-size:0.74rem;color:#5c3a36;margin-top:2px;"><strong>Schedule:</strong> ${esc(sched)}</div>` : ''}
                                </td>
                                <td style="white-space:nowrap;">
                                    <strong>${fmtInr(c.agreedAmount || 0)}</strong>
                                    <div style="margin-top:4px;"><span class="adm-audit-pill ${both ? 'is-transition' : 'is-action'}">${both ? 'BOTH SIGNED ✓' : (p1 || p2 ? '1/2 SIGNED' : 'UNSIGNED')}</span></div>
                                    <div style="font-size:0.72rem;color:#5c3a36;margin-top:3px;">Status: <strong>${esc(c.contractStatus || 'ACTIVE')}</strong></div>
                                </td>
                                <td style="white-space:nowrap;">
                                    <div style="display:flex;flex-direction:column;gap:5px;">
                                        <button type="button" class="ew-btn ew-btn-primary ew-btn-sm adm-view-agr" data-ctr-uid="${esc(c.uid || c.id)}" style="padding:4px 9px;font-size:0.73rem;">View Both Parties</button>
                                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm adm-dl-ctr" data-ctr-uid="${esc(c.uid || c.id)}" style="padding:4px 9px;font-size:0.73rem;">Download PDF</button>
                                    </div>
                                </td>
                            </tr>`;
                        }).join('') || '<tr><td colspan="6" style="text-align:center;padding:18px;">No matching contracts recorded yet.</td></tr>'}
                    </tbody>
                </table></div>

                <h3 style="margin:20px 0 6px;">Contract &amp; Settlement Payment History (${filteredTxns.length})</h3>
                <div class="adm-top-xscroll" id="adm-cp-top-xscroll"><div class="adm-top-xscroll-inner" id="adm-cp-top-xscroll-inner"></div></div>
                <div class="ew-table-wrap adm-cp-scroll-wrap" id="adm-cp-txn-wrap"><table class="ew-table" id="adm-cp-txn-table">
                    <thead><tr><th>Date &amp; Time</th><th>Ref / ID</th><th>Contract &amp; Both Parties</th><th>Payer → Receiver</th><th>Details &amp; Method</th><th>Total / Paid / Pending</th><th>Payment Type</th><th>Status</th><th>Invoice</th></tr></thead>
                    <tbody>
                        ${filteredTxns.map((t) => {
                            const dt = splitDateTime(t.date);
                            const ctr = t.linkedContract;
                            const ctrHtml = ctr
                                ? `<div><strong>${esc(ctr.contractNumber)}</strong> <small>(${esc(ctr.contractStatus || 'ACTIVE')})</small></div>
                                   <div style="font-size:0.76rem;margin-top:3px;"><strong>P1 (${esc(ctr.firstPartyRole || 'Party 1')}):</strong> ${esc(ctr.firstPartyName)}${ctr.firstPartyEmail ? ` <small>(${esc(ctr.firstPartyEmail)})</small>` : ''}</div>
                                   <div style="font-size:0.76rem;"><strong>P2 (${esc(ctr.secondPartyRole || 'Party 2')}):</strong> ${esc(ctr.secondPartyName)}${ctr.secondPartyEmail ? ` <small>(${esc(ctr.secondPartyEmail)})</small>` : ''}</div>
                                   <small>Agreed: ${fmtInr(ctr.agreedAmount || t.totalAmount)}</small>
                                   ${renderSignedStatusHtml(ctr)}
                                   <div style="display:flex;gap:5px;flex-wrap:wrap;margin-top:5px;">
                                       <button type="button" class="ew-btn ew-btn-outline ew-btn-sm adm-view-agr" data-ctr-uid="${esc(ctr.uid || ctr.id)}" data-txn-key="${esc(t.key)}" style="padding:3px 8px;font-size:0.72rem;">View Agreement</button>
                                       <button type="button" class="ew-btn ew-btn-outline ew-btn-sm adm-dl-ctr" data-ctr-uid="${esc(ctr.uid || ctr.id)}" data-txn-key="${esc(t.key)}" style="padding:3px 8px;font-size:0.72rem;">Download</button>
                                   </div>`
                                : `<span class="adm-audit-pill">${esc(t.route)}</span>
                                   <div style="font-size:0.76rem;margin-top:3px;"><strong>P1 (Payer):</strong> ${esc(t.payer)}</div>
                                   <div style="font-size:0.76rem;"><strong>P2 (Receiver):</strong> ${esc(t.receiver)}</div>
                                   <small style="color:#5c3a36;">${esc(t.module)}${t.relatedRecordId ? ` #${esc(t.relatedRecordId)}` : ''}</small>`;
                            return `
                            <tr>
                                <td style="white-space:nowrap;">
                                    <div><strong>${esc(dt.date)}</strong></div>
                                    <div style="font-size:0.76rem;">${esc(dt.time)}</div>
                                </td>
                                <td><strong>${esc(t.ref)}</strong></td>
                                <td style="min-width:270px;">${ctrHtml}</td>
                                <td><strong>${esc(t.payer)}</strong><div style="font-size:0.78rem;">→ ${esc(t.receiver)}</div></td>
                                <td style="min-width:180px;"><div>${esc(t.description)}</div><small style="font-weight:600;">Method: ${esc(t.method)}</small></td>
                                <td style="white-space:nowrap;">
                                    <strong>${fmtInr(t.totalAmount)}</strong>
                                    <div style="font-size:0.76rem;color:#065f46;font-weight:700;">Paid: ${fmtInr(t.paidAmount)}</div>
                                    ${t.pendingAmount > 0 ? `<div style="font-size:0.76rem;color:#b91c1c;font-weight:700;">Pending: ${fmtInr(t.pendingAmount)}</div>` : ''}
                                </td>
                                <td><span class="adm-audit-pill ${t.paymentStage.cls}">${esc(t.paymentStage.label)}</span></td>
                                <td><span class="adm-audit-pill ${t.status === 'PAID' || t.status === 'ACTIVE' || t.status === 'COMPLETED' ? 'is-transition' : 'is-action'}">${esc(t.status)}</span></td>
                                <td style="white-space:nowrap;"><button type="button" class="ew-btn ew-btn-outline ew-btn-sm adm-dl-inv" data-txn-key="${esc(t.key)}">Download Invoice</button></td>
                            </tr>`;
                        }).join('') || '<tr><td colspan="9" style="text-align:center;padding:20px;">No matching transactions yet.</td></tr>'}
                    </tbody>
                </table></div>
            `;

            bindTopScrollbar('adm-ctr-top-xscroll', 'adm-ctr-top-xscroll-inner', 'adm-ctr-wrap', 'adm-ctr-table');
            bindTopScrollbar('adm-cp-top-xscroll', 'adm-cp-top-xscroll-inner', 'adm-cp-txn-wrap', 'adm-cp-txn-table');

            host.querySelectorAll('.adm-view-agr').forEach((btn) => {
                btn.addEventListener('click', () => {
                    const c = ctrByUid.get(String(btn.dataset.ctrUid));
                    const txn = btn.dataset.txnKey ? txnByKey.get(btn.dataset.txnKey) : null;
                    if (c) openAgreementModal(c, txn);
                });
            });

            host.querySelectorAll('.adm-dl-inv').forEach((btn) => {
                btn.addEventListener('click', () => {
                    const txn = txnByKey.get(btn.dataset.txnKey);
                    if (!txn) return;
                    if (window.EWInvoicePdf?.download) {
                        window.EWInvoicePdf.download(txn.invoicePayload);
                    } else {
                        showToast('Invoice generator is not available.');
                    }
                });
            });

            host.querySelectorAll('.adm-dl-ctr').forEach((btn) => {
                btn.addEventListener('click', () => {
                    const c = ctrByUid.get(String(btn.dataset.ctrUid));
                    const txn = btn.dataset.txnKey ? txnByKey.get(btn.dataset.txnKey) : null;
                    if (!c) return;
                    if (window.EWInvoicePdf?.downloadSignedContract) {
                        window.EWInvoicePdf.downloadSignedContract({
                            ...c,
                            title: c.title || `${c.relatedModule || 'Platform'} Contract (${c.contractNumber})`,
                            agreedAmount: c.agreedAmount || txn?.totalAmount || 0,
                            paidAmount: txn?.paidAmount,
                            pendingAmount: txn?.pendingAmount,
                            status: c.contractStatus
                        });
                    }
                });
            });
        };

        box.innerHTML = `
            <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(190px,1fr));gap:10px;margin-bottom:14px;">
                <div class="ew-inv-stat"><div class="ew-inv-stat-val">${unifiedTxns.length}</div><div class="ew-inv-stat-lbl">Contract &amp; Deal Payments</div></div>
                <div class="ew-inv-stat"><div class="ew-inv-stat-val">${fmtInr(totalPaidVol)}</div><div class="ew-inv-stat-lbl">Total Paid Volume</div></div>
                <div class="ew-inv-stat"><div class="ew-inv-stat-val">${fmtInr(totalPendingVol)}</div><div class="ew-inv-stat-lbl">Pending Balance / Escrow</div></div>
                <div class="ew-inv-stat"><div class="ew-inv-stat-val">${(Array.isArray(ctrs) ? ctrs : []).length}</div><div class="ew-inv-stat-lbl">Platform Contracts</div></div>
            </div>
            <div class="ew-toolbar" style="margin-bottom:10px;">
                <input id="adm-cp-search" class="ew-input ew-search-input" type="search" placeholder="Search by reference, dashboard, payer, receiver, or status...">
                <button type="button" id="adm-cp-refresh" class="ew-btn ew-btn-outline ew-btn-sm">Refresh Transactions</button>
            </div>
            <div id="adm-cp-tables"></div>
        `;
        renderCpTables('');
        document.getElementById('adm-cp-search')?.addEventListener('input', (e) => renderCpTables(e.target.value));
        document.getElementById('adm-cp-refresh')?.addEventListener('click', loadContractsAndPaymentsMonitor);
    }

    let cachedAuditLogs = [];
    let currentAuditQuick = 'ALL';
    let auditControlsBound = false;

    function populateAuditSelect(selId, values, defaultLabel) {
        const sel = document.getElementById(selId);
        if (!sel) return;
        const prev = sel.value || '';
        const uniq = Array.from(new Set(values.map((v) => String(v || '').trim()).filter(Boolean))).sort();
        sel.innerHTML = `<option value="">${esc(defaultLabel)}</option>` + uniq.map((v) => `<option value="${esc(v)}">${esc(v)}</option>`).join('');
        if (prev && uniq.includes(prev)) sel.value = prev;
    }

    function renderFilteredAuditLogs() {
        const tbody = document.getElementById('adm-audit-tbody');
        const countEl = document.getElementById('adm-audit-count');
        if (!tbody) return;
        const qRaw = (document.getElementById('adm-audit-q')?.value || '').trim().toLowerCase();
        const tokens = qRaw.split(/\s+/).filter(Boolean);
        const act = (document.getElementById('adm-audit-action')?.value || '').trim().toUpperCase();
        const role = (document.getElementById('adm-audit-role')?.value || '').trim().toUpperCase();
        const fromDate = (document.getElementById('adm-audit-from')?.value || '').trim();
        const toDate = (document.getElementById('adm-audit-to')?.value || '').trim();

        const matchesQuick = (l) => {
            if (currentAuditQuick === 'ALL') return true;
            const blob = `${l.moduleName || ''} ${l.actionType || ''} ${l.actionDescription || ''}`.toUpperCase();
            if (currentAuditQuick === 'USERS') return /USER|KYC|VERIF|APPROV|REJECT|SUSPEND|BLOCK|ACCOUNT/.test(blob);
            if (currentAuditQuick === 'PAYMENTS') return /PAY|CONTRACT|AGREEMENT|INVOICE|SUBSCRIPTION|RAZORPAY|ESCROW|REFUND/.test(blob);
            if (currentAuditQuick === 'PRODUCTION') return /PRODUCTION_HOUSE|PRODUCTION|FACE_REQUEST/.test(blob);
            if (currentAuditQuick === 'CASTING') return /CASTING|AUDITION|PROJECT|ARTIST/.test(blob);
            if (currentAuditQuick === 'EVENTS') return /EVENT|PASS|ORGANIZER/.test(blob);
            if (currentAuditQuick === 'BRANDS') return /BRAND|CAMPAIGN|PROMO/.test(blob);
            return true;
        };

        const filtered = (cachedAuditLogs || []).filter((l) => {
            if (!matchesQuick(l)) return false;
            if (act && String(l.actionType || '').toUpperCase() !== act) return false;
            if (role && normalizeAuditPortalRole(l) !== role) return false;
            const isoDate = String(l.timestamp || '').slice(0, 10);
            if (fromDate && isoDate && isoDate < fromDate) return false;
            if (toDate && isoDate && isoDate > toDate) return false;
            if (tokens.length) {
                const actorFallback = l.actorName || (l.userId ? `Account #${l.userId}` : 'System');
                const ts = String(l.timestamp || '').replace('T', ' ').slice(0, 19);
                const hay = [
                    actorFallback,
                    l.actorEmail,
                    l.userId != null ? `${l.userId} #${l.userId}` : '',
                    l.userRole || 'SYSTEM',
                    l.actionType,
                    String(l.actionType || '').replace(/_/g, ' '),
                    l.moduleName,
                    String(l.moduleName || '').replace(/_/g, ' '),
                    l.relatedRecordId != null ? `${l.relatedRecordId} #${l.relatedRecordId}` : '',
                    l.previousStatus,
                    l.newStatus,
                    l.actionDescription,
                    l.timestamp,
                    ts
                ].join(' ').toLowerCase();
                if (!tokens.every((tok) => hay.includes(tok))) return false;
            }
            return true;
        });

        if (countEl) {
            countEl.textContent = `Showing ${filtered.length} of ${cachedAuditLogs.length} audit log${cachedAuditLogs.length === 1 ? '' : 's'}${qRaw ? ` matching "${qRaw}"` : ''}`;
        }

        const hasExtraFilter = currentAuditQuick !== 'ALL' || Boolean(act || role || fromDate || toDate);
        tbody.innerHTML = filtered.length
            ? ''
            : `<tr><td colspan="6" style="text-align:center;color:#6b4440;padding:24px;">No audit logs match${qRaw ? ` "${esc(qRaw)}"` : ' the selected filters'}.${hasExtraFilter ? ' <button type="button" id="adm-audit-search-all" class="ew-btn ew-btn-outline ew-btn-sm" style="margin-left:8px;">Search All Logs</button>' : ''}</td></tr>`;
        document.getElementById('adm-audit-search-all')?.addEventListener('click', () => {
            ['adm-audit-action', 'adm-audit-role', 'adm-audit-from', 'adm-audit-to'].forEach((id) => {
                const el = document.getElementById(id);
                if (el) el.value = '';
            });
            document.getElementById('adm-audit-to')?.removeAttribute('min');
            currentAuditQuick = 'ALL';
            document.querySelectorAll('#adm-audit-quick-chips [data-audit-quick]').forEach((b) => {
                b.classList.toggle('active', b.dataset.auditQuick === 'ALL');
            });
            renderFilteredAuditLogs();
        });
        filtered.forEach((l) => {
            const tr = document.createElement('tr');
            const ts = String(l.timestamp || '').replace('T', ' ').slice(0, 19);
            const transitionText = `${esc(l.previousStatus || '-')} → ${esc(l.newStatus || '-')}`;
            tr.innerHTML = `
                <td style="white-space:nowrap;font-size:0.8rem;">${esc(ts)}</td>
                <td style="min-width:170px;">
                    <div><strong>${esc(l.actorName || (l.userId ? 'Account #' + l.userId : 'System'))}</strong></div>
                    <div style="font-size:0.76rem;">#${esc(l.userId || '-')} <span class="adm-audit-pill">${esc(l.userRole || 'SYSTEM')}</span>${l.actorEmail ? ' • ' + esc(l.actorEmail) : ''}</div>
                </td>
                <td><span class="adm-audit-pill is-action">${esc(l.actionType)}</span></td>
                <td style="white-space:nowrap;"><strong>${esc(l.moduleName)}</strong> <span>#${esc(l.relatedRecordId || '-')}</span></td>
                <td><span class="adm-audit-pill is-transition">${transitionText}</span></td>
                <td style="min-width:220px;">${esc(l.actionDescription)}</td>`;
            tbody.appendChild(tr);
        });
    }

    function runAuditSearch() {
        if (!cachedAuditLogs.length) {
            loadAuditLogs();
            return;
        }
        renderFilteredAuditLogs();
    }

    function bindAuditLogFilters() {
        if (auditControlsBound) return;
        auditControlsBound = true;
        const qInput = document.getElementById('adm-audit-q');
        if (qInput) {
            ['input', 'keyup', 'search', 'change'].forEach((evt) => {
                qInput.addEventListener(evt, runAuditSearch);
            });
            qInput.addEventListener('keydown', (e) => {
                if (e.key === 'Enter') {
                    e.preventDefault();
                    runAuditSearch();
                }
            });
        }
        document.getElementById('adm-audit-search-btn')?.addEventListener('click', runAuditSearch);
        document.getElementById('adm-audit-action')?.addEventListener('change', runAuditSearch);
        document.getElementById('adm-audit-role')?.addEventListener('change', runAuditSearch);
        const fromInput = document.getElementById('adm-audit-from');
        const toInput = document.getElementById('adm-audit-to');
        const syncAuditDateBounds = () => {
            if (!fromInput || !toInput) return;
            const fromVal = fromInput.value || '';
            if (fromVal) {
                toInput.min = fromVal;
                if (toInput.value && toInput.value < fromVal) {
                    toInput.value = fromVal;
                }
            } else {
                toInput.removeAttribute('min');
            }
        };
        syncAuditDateBounds();
        fromInput?.addEventListener('change', () => {
            syncAuditDateBounds();
            runAuditSearch();
        });
        toInput?.addEventListener('change', () => {
            syncAuditDateBounds();
            runAuditSearch();
        });
        document.getElementById('adm-audit-reset')?.addEventListener('click', () => {
            ['adm-audit-q', 'adm-audit-action', 'adm-audit-role', 'adm-audit-from', 'adm-audit-to'].forEach((id) => {
                const el = document.getElementById(id);
                if (el) el.value = '';
            });
            syncAuditDateBounds();
            currentAuditQuick = 'ALL';
            document.querySelectorAll('#adm-audit-quick-chips [data-audit-quick]').forEach((b) => {
                b.classList.toggle('active', b.dataset.auditQuick === 'ALL');
            });
            runAuditSearch();
        });
        document.querySelectorAll('#adm-audit-quick-chips [data-audit-quick]').forEach((chip) => {
            chip.addEventListener('click', () => {
                currentAuditQuick = chip.dataset.auditQuick || 'ALL';
                document.querySelectorAll('#adm-audit-quick-chips [data-audit-quick]').forEach((b) => {
                    b.classList.toggle('active', b === chip);
                });
                runAuditSearch();
            });
        });
    }
    bindAuditLogFilters();

    async function loadAuditLogs() {
        const tbody = document.getElementById('adm-audit-tbody');
        if (!tbody) return;
        bindAuditLogFilters();
        try {
            const rows = await api('/api/admin/audit-logs');
            cachedAuditLogs = Array.isArray(rows) ? rows : [];
            populateAuditSelect('adm-audit-action', cachedAuditLogs.map((l) => l.actionType), 'All Actions');
            renderFilteredAuditLogs();
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="6">${esc(err.message)}</td></tr>`;
        }
    }

    async function loadLiveSupportTickets() {
        const box = document.getElementById('adm-live-tickets');
        if (!box) return;
        try {
            const rows = await api('/api/admin/support-tickets');
            box.innerHTML = rows.length ? rows.map((t) => `
                <div class="ew-panel" style="padding:10px;margin-bottom:8px;">
                    <strong>#${t.id} — ${esc(t.subject)}</strong> (${esc(t.status)})
                    <div class="ew-app-meta">${esc(t.userEmail || '')} • ${esc(t.category || '')}</div>
                    <p style="margin:4px 0;">${esc(t.message || '')}</p>
                    ${t.status !== 'RESOLVED' ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm tkt-res" data-id="${t.id}">Mark Resolved</button>` : `<small>Admin Note: ${esc(t.adminResponse || '')}</small>`}
                </div>`).join('') : '<p class="ew-app-meta">No support tickets in database.</p>';
            box.querySelectorAll('.tkt-res').forEach((b) => {
                b.addEventListener('click', async () => {
                    const note = prompt('Resolution response:', 'Resolved by Admin');
                    if (note === null) return;
                    await api(`/api/admin/support-tickets/${b.dataset.id}/resolve`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ response: note }) });
                    showToast('Ticket resolved.');
                    loadLiveSupportTickets();
                });
            });
        } catch (err) { box.innerHTML = `<p class="ew-app-meta">${esc(err.message)}</p>`; }
    }

    async function loadHeaderAdminNotifications() {
        const listEl = document.getElementById('adm-notif-list');
        const badgeEl = document.getElementById('adm-notif-badge');
        const subEl = document.getElementById('adm-notif-subtitle');
        const markAllBtn = document.getElementById('adm-notif-mark-all');
        const deleteAllBtn = document.getElementById('adm-notif-delete-all');
        try {
            const notifs = await api('/api/admin/monitoring/notifications');
            const items = Array.isArray(notifs) ? notifs : [];
            const unreadCount = items.filter((n) => !n.read && !n.readFlag).length;
            if (badgeEl) {
                badgeEl.textContent = String(unreadCount);
                badgeEl.hidden = false;
                badgeEl.classList.toggle('has-unread', unreadCount > 0);
            }
            if (subEl) {
                subEl.textContent = `${unreadCount} unread · ${items.length} total`;
            }
            if (markAllBtn) markAllBtn.disabled = unreadCount === 0;
            if (deleteAllBtn) deleteAllBtn.disabled = items.length === 0;
            if (listEl) {
                listEl.innerHTML = items.length
                    ? items.map((n, idx) => {
                        const isRead = Boolean(n.read || n.readFlag);
                        return `
                        <div class="adm-notif-item${isRead ? '' : ' is-unread'}" data-adm-notif-idx="${idx}" style="cursor:pointer;" title="Click to open">
                            <div style="display:flex;align-items:center;justify-content:space-between;gap:6px;flex-wrap:wrap;">
                                <strong>${esc(n.title)}</strong>
                                ${isRead ? '' : '<span class="adm-notif-unread-pill">UNREAD</span>'}
                            </div>
                            <div class="ew-app-meta">${esc(n.message)}</div>
                            <div style="font-size:0.72rem;color:#b91c1c;font-weight:700;margin-top:3px;">${n.createdAt ? `${esc(String(n.createdAt).replace('T', ' ').slice(0, 16))} · ` : ''}Open &rarr;</div>
                        </div>`;
                    }).join('')
                    : '<p class="ew-app-meta" style="padding:12px;">No notifications.</p>';
                listEl.querySelectorAll('.adm-notif-item[data-adm-notif-idx]').forEach((el) => {
                    el.addEventListener('click', async () => {
                        const item = items[Number(el.dataset.admNotifIdx)];
                        const pop = document.getElementById('adm-notif-popover');
                        if (pop) pop.hidden = true;
                        if (item && !item.read && !item.readFlag && item.id) {
                            await api(`/api/admin/monitoring/notifications/${item.id}/read`, { method: 'POST' }).catch(() => {});
                            loadHeaderAdminNotifications();
                        }
                        if (window.EWNotifNavigate && item) window.EWNotifNavigate(item);
                    });
                });
            }
        } catch (err) {
            if (listEl) listEl.innerHTML = `<p class="ew-app-meta" style="padding:12px;">${esc(err.message)}</p>`;
        }
    }

    const notifBellBtn = document.getElementById('adm-notif-bell-btn');
    const notifPopover = document.getElementById('adm-notif-popover');
    notifBellBtn?.addEventListener('click', (e) => {
        e.stopPropagation();
        const userPopover = document.getElementById('user-menu-popover');
        if (userPopover) userPopover.hidden = true;
        if (notifPopover) {
            notifPopover.hidden = !notifPopover.hidden;
            if (!notifPopover.hidden) loadHeaderAdminNotifications();
        }
    });
    document.getElementById('adm-notif-refresh')?.addEventListener('click', (e) => {
        e.stopPropagation();
        loadHeaderAdminNotifications();
    });
    document.getElementById('adm-notif-mark-all')?.addEventListener('click', async (e) => {
        e.stopPropagation();
        const btn = e.currentTarget;
        btn.disabled = true;
        try {
            await api('/api/admin/monitoring/notifications/read-all', { method: 'POST' });
            showToast('All notifications marked as read.');
            await loadHeaderAdminNotifications();
        } catch (err) {
            btn.disabled = false;
            showToast(err.message || 'Could not mark notifications as read.');
        }
    });
    document.getElementById('adm-notif-delete-all')?.addEventListener('click', async (e) => {
        e.stopPropagation();
        const btn = e.currentTarget;
        if (!confirm('Delete all admin notifications?')) return;
        btn.disabled = true;
        try {
            await api('/api/admin/monitoring/notifications', { method: 'DELETE' });
            showToast('All notifications deleted.');
            await loadHeaderAdminNotifications();
        } catch (err) {
            btn.disabled = false;
            showToast(err.message || 'Could not delete notifications.');
        }
    });
    document.addEventListener('click', (e) => {
        if (notifPopover && !notifPopover.hidden && !e.target.closest('#adm-notif-popover') && !e.target.closest('#adm-notif-bell-btn')) {
            notifPopover.hidden = true;
        }
    });

    function renderSvgPieChart(slices, centerValue, centerLabel) {
        const clean = (Array.isArray(slices) ? slices : []).filter((s) => Number(s.value || 0) > 0);
        const total = clean.reduce((sum, s) => sum + Number(s.value || 0), 0);
        const cx = 110;
        const cy = 110;
        const r = 92;
        const innerR = 46;

        let pathsHtml = '';
        if (total <= 0) {
            pathsHtml = `<circle cx="${cx}" cy="${cy}" r="${r}" fill="#f3e3d3" stroke="#fffdf9" stroke-width="2"></circle>`;
        } else if (clean.length === 1) {
            pathsHtml = `<circle cx="${cx}" cy="${cy}" r="${r}" fill="${esc(clean[0].color)}" stroke="#fffdf9" stroke-width="2"><title>${esc(clean[0].label)}: ${esc(clean[0].display || clean[0].value)} (100%)</title></circle>`;
        } else {
            let startAngle = -Math.PI / 2;
            pathsHtml = clean.map((s) => {
                const val = Number(s.value || 0);
                const frac = val / total;
                const angle = frac * Math.PI * 2;
                const endAngle = startAngle + angle;
                const x1 = cx + r * Math.cos(startAngle);
                const y1 = cy + r * Math.sin(startAngle);
                const x2 = cx + r * Math.cos(endAngle);
                const y2 = cy + r * Math.sin(endAngle);
                const largeArc = angle > Math.PI ? 1 : 0;
                const pct = Math.round(frac * 100);
                const d = `M ${cx} ${cy} L ${x1.toFixed(2)} ${y1.toFixed(2)} A ${r} ${r} 0 ${largeArc} 1 ${x2.toFixed(2)} ${y2.toFixed(2)} Z`;
                startAngle = endAngle;
                return `<path class="adm-pie-slice" d="${d}" fill="${esc(s.color)}" stroke="#fffdf9" stroke-width="2"><title>${esc(s.label)}: ${esc(s.display || val)} (${pct}%)</title></path>`;
            }).join('');
        }

        const legendRows = (Array.isArray(slices) ? slices : []).map((s) => {
            const val = Number(s.value || 0);
            const pct = total > 0 ? Math.round((val / total) * 100) : 0;
            return `
                <div class="adm-pie-legend-row">
                    <span class="adm-pie-dot" style="background:${esc(s.color)};"></span>
                    <span class="adm-pie-legend-lbl">${esc(s.label)}</span>
                    <strong class="adm-pie-legend-val">${esc(s.display != null ? s.display : val)}</strong>
                    <span class="adm-pie-legend-pct">${pct}%</span>
                </div>`;
        }).join('');

        return `
            <div class="adm-pie-body">
                <div class="adm-pie-svg-wrap">
                    <svg viewBox="0 0 220 220" class="adm-pie-svg" role="img" aria-label="${esc(centerLabel)} pie chart">
                        ${pathsHtml}
                        <circle cx="${cx}" cy="${cy}" r="${innerR}" fill="#fffdf9"></circle>
                        <text x="${cx}" y="${cy - 3}" text-anchor="middle" class="adm-pie-center-val">${esc(centerValue)}</text>
                        <text x="${cx}" y="${cy + 14}" text-anchor="middle" class="adm-pie-center-lbl">${esc(centerLabel)}</text>
                    </svg>
                </div>
                <div class="adm-pie-legend">${legendRows || '<p class="ew-app-meta">No data recorded yet.</p>'}</div>
            </div>`;
    }

    let currentReportPortal = 'ALL';
    let lastReportSnapshot = null;
    let reportsPollTimer = null;
    let reportsRefreshBound = false;

    function normalizeAuditPortalRole(log) {
        const role = String(log?.userRole || '').toUpperCase();
        const blob = `${log?.moduleName || ''} ${log?.actionType || ''} ${log?.actionDescription || ''}`.toUpperCase();
        if (/PRODUCTION_HOUSE|FACE_REQUEST/.test(blob)) return 'PRODUCTION_HOUSE';
        if (/CASTING|AUDITION/.test(blob)) return 'CASTING';
        if (/BRAND|CAMPAIGN|PROMO/.test(blob)) return 'BRAND';
        if (/EVENT|ORGANIZER|PASS/.test(blob)) return 'EVENT_MANAGEMENT';
        if (/VENDOR|VENUE/.test(blob)) return 'VENDOR';
        if (/INVESTOR|FUNDRAIS/.test(blob)) return 'INVESTOR';
        if (role === 'ACTOR' || role === 'USER' || role === 'INFLUENCER') return 'PRO_USER';
        if (['PRODUCTION_HOUSE', 'CASTING', 'BRAND', 'EVENT_MANAGEMENT', 'VENDOR', 'INVESTOR'].includes(role)) return role;
        return 'SYSTEM';
    }

    function renderLiveReportsView() {
        const box = document.getElementById('adm-reports-box');
        const chipHost = document.getElementById('adm-rep-portal-chips');
        const livePill = document.getElementById('adm-rep-live-pill');
        if (!box || !lastReportSnapshot) return;

        const { rep, portals, auditLogs, fetchedAt } = lastReportSnapshot;
        const fmtInr = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');
        const palette = ['#b91c1c', '#d97706', '#15803d', '#2563eb', '#7c3aed', '#0d9488', '#e11d48', '#4f46e5'];

        if (livePill && fetchedAt) {
            livePill.textContent = `● Live • Updated ${fetchedAt.toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit', second: '2-digit' })}`;
        }

        const roleExists = currentReportPortal === 'ALL' || portals.some((p) => p.role === currentReportPortal);
        if (!roleExists) currentReportPortal = 'ALL';

        if (chipHost) {
            chipHost.innerHTML = [
                `<button type="button" class="ew-chip ${currentReportPortal === 'ALL' ? 'active' : ''}" data-rep-portal="ALL">All Portals (${portals.length})</button>`,
                ...portals.map((p) => `<button type="button" class="ew-chip ${currentReportPortal === p.role ? 'active' : ''}" data-rep-portal="${esc(p.role)}">${esc(p.portalName)} (${Number(p.totalAccounts || 0)})</button>`)
            ].join('');
            chipHost.querySelectorAll('[data-rep-portal]').forEach((btn) => {
                btn.addEventListener('click', () => {
                    currentReportPortal = btn.dataset.repPortal || 'ALL';
                    renderLiveReportsView();
                });
            });
        }

        const logsByPortal = {};
        const actionTypeCounts = {};
        (auditLogs || []).forEach((l) => {
            const pr = normalizeAuditPortalRole(l);
            logsByPortal[pr] = (logsByPortal[pr] || 0) + 1;
            if (currentReportPortal === 'ALL' || pr === currentReportPortal) {
                const aType = String(l.actionType || 'ACTION').replaceAll('_', ' ');
                actionTypeCounts[aType] = (actionTypeCounts[aType] || 0) + 1;
            }
        });

        const selectedPortal = currentReportPortal === 'ALL'
            ? null
            : portals.find((p) => p.role === currentReportPortal) || null;

        if (!selectedPortal) {
            const accountSlices = portals.map((p, i) => ({
                label: p.portalName,
                value: Number(p.totalAccounts || 0),
                display: `${Number(p.totalAccounts || 0)} accts`,
                color: palette[i % palette.length]
            }));

            const activitySlices = portals.map((p, i) => {
                const metrics = p.metrics && typeof p.metrics === 'object' ? Object.values(p.metrics) : [];
                const actSum = metrics.reduce((sum, v) => sum + (Number(v) || 0), 0) + Number(logsByPortal[p.role] || 0);
                return {
                    label: p.portalName,
                    value: actSum,
                    display: `${actSum} events`,
                    color: palette[i % palette.length]
                };
            });
            const totalActions = activitySlices.reduce((sum, s) => sum + s.value, 0);

            const healthSlices = [
                { label: 'Verified & Active', value: Number(rep.approvedUsers || 0), display: `${Number(rep.approvedUsers || 0)}`, color: '#15803d' },
                { label: 'Pending KYC', value: Number(rep.pendingVerifications || 0), display: `${Number(rep.pendingVerifications || 0)}`, color: '#d97706' },
                { label: 'Blocked / Suspended', value: Number(rep.suspendedUsers || 0), display: `${Number(rep.suspendedUsers || 0)}`, color: '#b91c1c' },
                { label: 'Rejected KYC', value: Number(rep.rejectedUsers || 0), display: `${Number(rep.rejectedUsers || 0)}`, color: '#6b7280' }
            ];

            const portalSubSlices = portals.map((p, i) => ({
                label: p.portalName,
                value: Number(p.subscriptionRevenueInr || 0),
                display: fmtInr(p.subscriptionRevenueInr || 0),
                color: palette[i % palette.length]
            }));
            const hasPortalSubRev = portalSubSlices.some((s) => s.value > 0);
            const financeSlices = hasPortalSubRev
                ? portalSubSlices
                : [
                    { label: 'Recorded Paid Volume', value: Number(rep.recordedPaidAmount || 0), display: fmtInr(rep.recordedPaidAmount || 0), color: '#15803d' },
                    { label: 'Pending / Escrow', value: Number(rep.recordedPendingAmount || 0), display: fmtInr(rep.recordedPendingAmount || 0), color: '#d97706' },
                    { label: 'Active Subscriptions', value: Number(rep.subscriptionRevenue || 0), display: fmtInr(rep.subscriptionRevenue || 0), color: '#b91c1c' }
                ];
            const financeCenterVal = hasPortalSubRev
                ? fmtInr(rep.subscriptionRevenue || 0)
                : fmtInr(Number(rep.recordedPaidAmount || 0) + Number(rep.recordedPendingAmount || 0));

            box.innerHTML = `
                <div class="adm-live-kpi-grid">
                    <div class="adm-live-kpi-card"><div class="adm-live-kpi-val">${Number(rep.totalUsers || 0)}</div><div class="adm-live-kpi-lbl">Total Portal Accounts</div></div>
                    <div class="adm-live-kpi-card"><div class="adm-live-kpi-val">${Number(rep.activeUsers || 0)} / ${Number(rep.suspendedUsers || 0)}</div><div class="adm-live-kpi-lbl">Active / Blocked</div></div>
                    <div class="adm-live-kpi-card"><div class="adm-live-kpi-val">${totalActions}</div><div class="adm-live-kpi-lbl">Live Activity Events</div></div>
                    <div class="adm-live-kpi-card"><div class="adm-live-kpi-val">${fmtInr(rep.recordedPaidAmount)}</div><div class="adm-live-kpi-lbl">Recorded Paid Volume</div></div>
                    <div class="adm-live-kpi-card"><div class="adm-live-kpi-val">${fmtInr(rep.subscriptionRevenue)}</div><div class="adm-live-kpi-lbl">Active Subscription Rev</div></div>
                </div>

                <div class="adm-pie-grid">
                    <div class="ew-panel adm-pie-card">
                        <div class="adm-pie-card-head">
                            <h3>Accounts by Portal (${portals.length} Portals)</h3>
                            <span class="ew-app-meta">Share of all non-admin portal accounts</span>
                        </div>
                        ${renderSvgPieChart(accountSlices, String(Number(rep.totalUsers || 0)), 'Total Accounts')}
                    </div>

                    <div class="ew-panel adm-pie-card">
                        <div class="adm-pie-card-head">
                            <h3>Live Portal Activity Breakdown</h3>
                            <span class="ew-app-meta">Domain metrics + recent audit log activity</span>
                        </div>
                        ${renderSvgPieChart(activitySlices, String(totalActions), 'Activity Events')}
                    </div>

                    <div class="ew-panel adm-pie-card">
                        <div class="adm-pie-card-head">
                            <h3>Verification &amp; Account Health</h3>
                            <span class="ew-app-meta">KYC approval vs pending &amp; blocked accounts</span>
                        </div>
                        ${renderSvgPieChart(healthSlices, String(Number(rep.activeUsers || 0)), 'Active Users')}
                    </div>

                    <div class="ew-panel adm-pie-card">
                        <div class="adm-pie-card-head">
                            <h3>${hasPortalSubRev ? 'Subscription Revenue by Portal' : 'Payments & Subscription Volume'}</h3>
                            <span class="ew-app-meta">Live platform financial distribution</span>
                        </div>
                        ${renderSvgPieChart(financeSlices, financeCenterVal, hasPortalSubRev ? 'Sub Revenue' : 'Total Volume')}
                    </div>
                </div>`;
        } else {
            const metricEntries = selectedPortal.metrics && typeof selectedPortal.metrics === 'object'
                ? Object.entries(selectedPortal.metrics) : [];
            const metricSlices = metricEntries.map(([k, v], i) => ({
                label: k,
                value: Number(v || 0),
                display: String(Number(v || 0)),
                color: palette[i % palette.length]
            }));
            const totalMetricVal = metricSlices.reduce((sum, s) => sum + s.value, 0);

            const statusSlices = [
                { label: 'Active Accounts', value: Number(selectedPortal.activeAccounts || 0), display: String(Number(selectedPortal.activeAccounts || 0)), color: '#15803d' },
                { label: 'Blocked Accounts', value: Number(selectedPortal.suspendedAccounts || 0), display: String(Number(selectedPortal.suspendedAccounts || 0)), color: '#b91c1c' }
            ];

            const kycSlices = (selectedPortal.role === 'PRO_USER' || selectedPortal.role === 'INFLUENCER')
                ? [{ label: 'Auto-Active (No KYC)', value: Number(selectedPortal.totalAccounts || 0), display: String(Number(selectedPortal.totalAccounts || 0)), color: '#15803d' }]
                : [
                    { label: 'Approved KYC', value: Number(selectedPortal.approvedAccounts || 0), display: String(Number(selectedPortal.approvedAccounts || 0)), color: '#15803d' },
                    { label: 'Pending KYC', value: Number(selectedPortal.pendingAccounts || 0), display: String(Number(selectedPortal.pendingAccounts || 0)), color: '#d97706' },
                    { label: 'Rejected KYC', value: Number(selectedPortal.rejectedAccounts || 0), display: String(Number(selectedPortal.rejectedAccounts || 0)), color: '#b91c1c' }
                ];

            const recentActionEntries = Object.entries(actionTypeCounts)
                .sort((a, b) => b[1] - a[1])
                .slice(0, 6);
            const recentActionSlices = recentActionEntries.map(([k, v], i) => ({
                label: k,
                value: Number(v || 0),
                display: `${v} logs`,
                color: palette[i % palette.length]
            }));
            const recentActionTotal = recentActionSlices.reduce((sum, s) => sum + s.value, 0);

            box.innerHTML = `
                <div class="adm-live-kpi-grid">
                    <div class="adm-live-kpi-card"><div class="adm-live-kpi-val">${Number(selectedPortal.totalAccounts || 0)}</div><div class="adm-live-kpi-lbl">${esc(selectedPortal.portalName)} Accounts</div></div>
                    <div class="adm-live-kpi-card"><div class="adm-live-kpi-val">${Number(selectedPortal.activeAccounts || 0)} / ${Number(selectedPortal.suspendedAccounts || 0)}</div><div class="adm-live-kpi-lbl">Active / Blocked</div></div>
                    <div class="adm-live-kpi-card"><div class="adm-live-kpi-val">${totalMetricVal}</div><div class="adm-live-kpi-lbl">Domain Actions</div></div>
                    <div class="adm-live-kpi-card"><div class="adm-live-kpi-val">${recentActionTotal}</div><div class="adm-live-kpi-lbl">Logged Admin/Portal Events</div></div>
                    <div class="adm-live-kpi-card"><div class="adm-live-kpi-val">${fmtInr(selectedPortal.subscriptionRevenueInr || 0)}</div><div class="adm-live-kpi-lbl">${Number(selectedPortal.activeSubscriptions || 0)} Active Subs</div></div>
                </div>

                <div class="adm-pie-grid">
                    <div class="ew-panel adm-pie-card">
                        <div class="adm-pie-card-head">
                            <h3>${esc(selectedPortal.portalName)} — Activity Metrics</h3>
                            <span class="ew-app-meta">Live breakdown of actions inside this portal</span>
                        </div>
                        ${renderSvgPieChart(metricSlices, String(totalMetricVal), 'Total Actions')}
                    </div>

                    <div class="ew-panel adm-pie-card">
                        <div class="adm-pie-card-head">
                            <h3>Recent Audit Log Activity</h3>
                            <span class="ew-app-meta">Top actions recorded for ${esc(selectedPortal.portalName)}</span>
                        </div>
                        ${renderSvgPieChart(recentActionSlices, String(recentActionTotal), 'Audit Events')}
                    </div>

                    <div class="ew-panel adm-pie-card">
                        <div class="adm-pie-card-head">
                            <h3>Active vs Blocked Accounts</h3>
                            <span class="ew-app-meta">Account access status for ${esc(selectedPortal.portalName)}</span>
                        </div>
                        ${renderSvgPieChart(statusSlices, String(Number(selectedPortal.totalAccounts || 0)), 'Accounts')}
                    </div>

                    <div class="ew-panel adm-pie-card">
                        <div class="adm-pie-card-head">
                            <h3>KYC Verification Status</h3>
                            <span class="ew-app-meta">Verification breakdown for ${esc(selectedPortal.portalName)}</span>
                        </div>
                        ${renderSvgPieChart(kycSlices, String(Number(selectedPortal.approvedAccounts || selectedPortal.totalAccounts || 0)), 'Verified')}
                    </div>
                </div>`;
        }
    }

    async function loadLiveReports() {
        const box = document.getElementById('adm-reports-box');
        if (!box) return;
        if (!reportsRefreshBound) {
            reportsRefreshBound = true;
            document.getElementById('adm-rep-refresh')?.addEventListener('click', loadLiveReports);
        }
        try {
            const [rep, logs] = await Promise.all([
                api('/api/admin/monitoring/reports'),
                api('/api/admin/audit-logs').catch(() => [])
            ]);
            const portals = await ensureProductionHousesPortal(rep, mergeOverviewPortals(rep.portals));
            lastReportSnapshot = {
                rep,
                portals,
                auditLogs: Array.isArray(logs) ? logs : [],
                fetchedAt: new Date()
            };
            renderLiveReportsView();
        } catch (err) {
            box.innerHTML = `<div class="ew-panel"><p class="ew-app-meta" style="color:#b91c1c;">${esc(err.message)}</p></div>`;
        }
        if (!reportsPollTimer) {
            reportsPollTimer = setInterval(() => {
                const panel = document.querySelector('.ew-view[data-view-panel="reports-monitor"]');
                if (panel && panel.classList.contains('active') && !document.hidden) {
                    loadLiveReports();
                }
            }, 15000);
        }
    }

    let currentPortalMonitorFilter = 'ALL';
    let cachedPmUsers = [];
    let pmControlsBound = false;

    function getPortalRoleLabel(u) {
        const r = String(u?.role || '').toUpperCase();
        if (r === 'ACTOR' || r === 'USER' || r === 'INFLUENCER') return 'Professionals & Users';
        if (r === 'PRODUCTION_HOUSE') return 'Production Houses';
        if (r === 'CASTING') return 'Casting Productions';
        if (r === 'BRAND') return 'Brand Promotions';
        if (r === 'EVENT_MANAGEMENT') return 'Event Management';
        if (r === 'VENDOR') return 'Vendors Management';
        if (r === 'INVESTOR') return 'Investors';
        return u?.roleLabel || r || 'Portal';
    }

    function matchesPmRoleFilter(u, filter) {
        if (!filter || filter === 'ALL') return true;
        const r = String(u?.role || '').toUpperCase();
        if (filter === 'PRO_USER' || filter === 'PROFESSIONALS') return r === 'ACTOR' || r === 'USER' || r === 'INFLUENCER';
        if (filter === 'EVENTS') return r === 'EVENT_MANAGEMENT';
        if (filter === 'BRANDS') return r === 'BRAND';
        if (filter === 'VENDORS') return r === 'VENDOR';
        return r === filter;
    }

    function renderPortalsMonitorAccounts() {
        const tbody = document.getElementById('adm-pm-accounts-tbody');
        const countEl = document.getElementById('adm-pm-count');
        if (!tbody) return;

        const q = (document.getElementById('adm-pm-search')?.value || '').trim().toLowerCase();
        const stFilter = (document.getElementById('adm-pm-status')?.value || '').trim().toUpperCase();
        const verFilter = (document.getElementById('adm-pm-verif')?.value || '').trim().toUpperCase();

        const isAccountKycApproved = (u) => {
            const r = String(u?.role || '').toUpperCase();
            if (r === 'ACTOR' || r === 'USER' || r === 'INFLUENCER') return true;
            const ver = String(u?.verificationStatus || 'APPROVED').toUpperCase();
            return ver === 'APPROVED';
        };

        const pendingKycTotal = (cachedPmUsers || []).filter((u) => !isAccountKycApproved(u)).length;

        const rows = (cachedPmUsers || []).filter((u) => {
            if (!isAccountKycApproved(u)) return false;
            if (!matchesPmRoleFilter(u, currentPortalMonitorFilter)) return false;
            const isSusp = Boolean(u.suspended) || String(u.accountStatus || '').toUpperCase() === 'SUSPENDED';
            if (stFilter === 'ACTIVE' && isSusp) return false;
            if (stFilter === 'SUSPENDED' && !isSusp) return false;
            const ver = String(u.verificationStatus || 'APPROVED').toUpperCase();
            if (verFilter && ver !== verFilter) return false;
            if (q) {
                const hay = [
                    u.id, '#' + u.id, u.fullName, u.organizationName,
                    u.email, u.phone, u.city, u.role, u.roleLabel,
                    getPortalRoleLabel(u), u.accountStatus, u.verificationStatus,
                    u.documentType, u.documentNumber, u.documentFileName
                ].join(' ').toLowerCase();
                if (!hay.includes(q)) return false;
            }
            return true;
        });

        if (countEl) {
            const approvedTotal = (cachedPmUsers || []).filter(isAccountKycApproved).length;
            const activeCnt = rows.filter((u) => !u.suspended && String(u.accountStatus || '').toUpperCase() !== 'SUSPENDED').length;
            const blockedCnt = rows.length - activeCnt;
            const pendingNote = pendingKycTotal > 0
                ? ` · <button type="button" id="adm-pm-goto-kyc" class="ew-btn ew-btn-outline ew-btn-sm" style="padding:2px 8px;font-size:0.74rem;margin-left:4px;">${pendingKycTotal} awaiting KYC in Compliance &amp; KYC →</button>`
                : '';
            countEl.innerHTML = `Showing ${rows.length} of ${approvedTotal} approved account${approvedTotal === 1 ? '' : 's'} · ${activeCnt} Active · ${blockedCnt} Blocked${pendingNote}`;
            document.getElementById('adm-pm-goto-kyc')?.addEventListener('click', () => {
                document.querySelector('.ew-nav-item[data-view="fundraising-compliance"]')?.click();
            });
        }

        tbody.innerHTML = rows.length ? '' : '<tr><td colspan="10" style="text-align:center;color:#5c3a36;padding:22px;">No matching accounts found across portals.</td></tr>';

        rows.forEach((u) => {
            const isSusp = Boolean(u.suspended) || String(u.accountStatus || '').toUpperCase() === 'SUSPENDED';
            const r = String(u.role || '').toUpperCase();
            const isActorOrUser = r === 'ACTOR' || r === 'USER' || r === 'INFLUENCER';
            const mediaUrl = isActorOrUser ? (u.profilePhotoUrl || u.logoUrl) : (u.logoUrl || u.profilePhotoUrl);
            const displayName = isActorOrUser ? (u.fullName || u.email) : (u.organizationName || u.fullName || u.email);
            const ver = String(u.verificationStatus || 'APPROVED').toUpperCase();
            const kycHtml = isActorOrUser
                ? '<span class="ew-app-meta">Not Required</span>'
                : `<span class="adm-audit-pill ${ver === 'APPROVED' ? 'is-transition' : 'is-action'}">${esc(ver)}</span>`;
            const docTypeHtml = isActorOrUser
                ? '<span class="ew-app-meta">—</span>'
                : ((u.documentType || u.documentNumber)
                    ? `<div><strong>${esc(u.documentType || 'Document')}</strong></div>${u.documentNumber ? `<small class="ew-app-meta">${esc(u.documentNumber)}</small>` : ''}`
                    : '<span class="ew-app-meta">—</span>');
            const docFileHtml = isActorOrUser
                ? '<span class="ew-app-meta">—</span>'
                : (u.documentUrl
                    ? `<a href="${esc(u.documentUrl)}" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-outline ew-btn-sm" style="white-space:nowrap;">View Document ↗</a>${u.documentFileName ? `<div style="font-size:0.72rem;color:#5c3a36;margin-top:3px;max-width:190px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;" title="${esc(u.documentFileName)}">${esc(u.documentFileName)}</div>` : ''}`
                    : '<span class="ew-app-meta">No file uploaded</span>');

            const tr = document.createElement('tr');
            tr.innerHTML = `
                <td>#${esc(u.id)}</td>
                <td>
                    <div style="display:flex;align-items:center;gap:9px;min-width:190px;">
                        ${renderThumb(mediaUrl, displayName, isActorOrUser)}
                        <div style="min-width:0;">
                            <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-adm-acct-id="${esc(u.id)}" style="padding:2px 8px;font-size:0.8rem;text-align:left;">${esc(displayName)}</button>
                            ${!isActorOrUser && u.fullName && u.organizationName ? `<div class="ew-app-meta" style="margin-top:2px;">${esc(u.fullName)}</div>` : ''}
                        </div>
                    </div>
                </td>
                <td>
                    <div>${esc(u.email || '—')}</div>
                    ${u.phone ? `<small class="ew-app-meta">${esc(u.phone)}</small>` : ''}
                </td>
                <td><span class="adm-audit-pill">${esc(getPortalRoleLabel(u))}</span></td>
                <td>${esc(u.city || '—')}</td>
                <td style="min-width:150px;">${docTypeHtml}</td>
                <td style="min-width:165px;">${docFileHtml}</td>
                <td>${kycHtml}</td>
                <td><span class="adm-audit-pill ${isSusp ? 'is-action' : 'is-transition'}">${isSusp ? 'BLOCKED' : 'ACTIVE'}</span></td>
                <td>
                    <div style="display:flex;flex-wrap:wrap;gap:5px;min-width:190px;">
                        ${isSusp
                            ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm pm-act-btn" data-action="REACTIVATE">Unblock</button>`
                            : `<button type="button" class="ew-btn ew-btn-danger ew-btn-sm pm-act-btn" data-action="SUSPEND">Block</button>`}
                        ${!isActorOrUser && ver !== 'APPROVED' ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm pm-act-btn" data-action="APPROVE">Approve</button>` : ''}
                        ${!isActorOrUser && ver === 'PENDING' ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm pm-act-btn" data-action="REJECT">Reject</button>` : ''}
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm pm-act-del">Delete</button>
                    </div>
                </td>
            `;

            tr.querySelectorAll('.pm-act-btn').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    const action = btn.dataset.action;
                    let reason = '';
                    if (action === 'SUSPEND' || action === 'REJECT') {
                        const promptMsg = action === 'SUSPEND'
                            ? `Reason to block ${displayName} (${u.email}):`
                            : `Reason to reject ${displayName} (${u.email}):`;
                        reason = prompt(promptMsg, action === 'SUSPEND' ? 'Blocked by Admin for review' : '');
                        if (reason === null) return;
                        if (action === 'REJECT' && !reason.trim()) {
                            showToast('Rejection reason is required.');
                            return;
                        }
                    }
                    try {
                        await api(`/api/admin/monitoring/users/${u.id}/status`, {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ action, reason: reason.trim() })
                        });
                        showToast(`${displayName} ${action === 'SUSPEND' ? 'blocked' : (action === 'REACTIVATE' ? 'unblocked' : action.toLowerCase() + 'd')}.`);
                        await loadPortalsMonitorAccounts();
                        loadComplianceQueueSubdashboard();
                        loadLiveOverview();
                        if (lastReportSnapshot) loadLiveReports();
                    } catch (err) {
                        showToast(err.message || 'Could not update account.');
                    }
                });
            });

            tr.querySelector('.pm-act-del')?.addEventListener('click', async () => {
                if (!confirm(`Permanently delete account & details for ${displayName} (${u.email})?`)) return;
                try {
                    await api(`/api/admin/monitoring/users/${u.id}`, { method: 'DELETE' });
                    showToast(`Deleted account ${u.email}.`);
                    await loadPortalsMonitorAccounts();
                    loadLiveOverview();
                    if (lastReportSnapshot) loadLiveReports();
                } catch (err) {
                    showToast(err.message || 'Could not delete account.');
                }
            });

            tbody.appendChild(tr);
        });

        bindAccountActivityClicks(tbody);
    }

    async function loadPortalsMonitorAccounts() {
        const tbody = document.getElementById('adm-pm-accounts-tbody');
        const countEl = document.getElementById('adm-pm-count');
        if (!tbody) return;
        bindPortalsMonitorControls();
        try {
            const rows = await api('/api/admin/monitoring/users');
            cachedPmUsers = Array.isArray(rows) ? rows : [];
            renderPortalsMonitorAccounts();
        } catch (err) {
            if (countEl) countEl.textContent = '';
            tbody.innerHTML = `<tr><td colspan="10" style="color:#b91c1c;padding:18px;">${esc(err.message)}</td></tr>`;
        }
    }

    function bindPortalsMonitorControls() {
        if (pmControlsBound) return;
        pmControlsBound = true;
        document.getElementById('adm-pm-search')?.addEventListener('input', renderPortalsMonitorAccounts);
        document.getElementById('adm-pm-status')?.addEventListener('change', renderPortalsMonitorAccounts);
        document.getElementById('adm-pm-verif')?.addEventListener('change', renderPortalsMonitorAccounts);
        document.getElementById('adm-pm-refresh')?.addEventListener('click', loadPortalsMonitorAccounts);
        document.getElementById('adm-pm-reset')?.addEventListener('click', () => {
            ['adm-pm-search', 'adm-pm-status', 'adm-pm-verif'].forEach((id) => {
                const el = document.getElementById(id);
                if (el) el.value = '';
            });
            setPortalMonitorFilter('ALL');
        });
    }

    function setPortalMonitorFilter(filter) {
        currentPortalMonitorFilter = filter || 'ALL';
        document.querySelectorAll('#adm-portal-monitor-chips [data-pm-filter]').forEach((chip) => {
            chip.classList.toggle('active', chip.dataset.pmFilter === currentPortalMonitorFilter);
        });
        if (!cachedPmUsers.length) {
            loadPortalsMonitorAccounts();
        } else {
            renderPortalsMonitorAccounts();
        }
    }

    document.querySelectorAll('#adm-portal-monitor-chips [data-pm-filter]').forEach((chip) => {
        chip.addEventListener('click', () => setPortalMonitorFilter(chip.dataset.pmFilter));
    });

    document.querySelectorAll('.ew-nav-item[data-view], [data-goto-view]').forEach((btn) => {
        btn.addEventListener('click', () => {
            const view = btn.dataset.view || btn.dataset.gotoView;
            if (view === 'overview') loadLiveOverview();
            if (view === 'fundraising-compliance') loadComplianceQueueSubdashboard();
            if (view === 'complaints') loadLiveSupportTickets();
            if (view === 'portals-monitor') setPortalMonitorFilter(currentPortalMonitorFilter);
            if (view === 'vendors-monitor') loadVendorsAndBookingsMonitor();
            if (view === 'contracts-payments') loadContractsAndPaymentsMonitor();
            if (view === 'audit-logs') loadAuditLogs();
            if (view === 'reports-monitor') loadLiveReports();
        });
    });

    document.getElementById('adm-audit-btn')?.addEventListener('click', loadAuditLogs);
    document.getElementById('adm-comp-refresh-btn')?.addEventListener('click', loadComplianceQueueSubdashboard);

    function renderPhInlineDocPreview(phId, doc) {
        const url = `/api/admin/production-houses/${phId}/documents/${doc.id}?download=false`;
        const isImg = /image\//i.test(doc.contentType || '') || /\.(jpg|jpeg|png|webp)$/i.test(doc.originalFileName || '');
        const isPdf = /pdf/i.test(doc.contentType || '') || /\.pdf$/i.test(doc.originalFileName || '');
        if (isImg) {
            return `<img src="${esc(url)}" alt="${esc(doc.originalFileName)}" style="width:100%;max-height:220px;object-fit:contain;border-radius:8px;margin-top:8px;background:#faf5ec;border:1px solid rgba(139,26,26,0.18);">`;
        }
        if (isPdf) {
            return `<iframe src="${esc(url)}" title="${esc(doc.originalFileName)}" style="width:100%;height:220px;border-radius:8px;margin-top:8px;border:1px solid rgba(139,26,26,0.18);background:#fff;"></iframe>`;
        }
        return '';
    }

    async function decideProductionHouseKyc(phId, action, name, closeModalAfter) {
        let note = '';
        if (action === 'REJECT' || action === 'NEED_MORE_INFO') {
            const label = action === 'REJECT' ? `Rejection reason for ${name}:` : `Explain what additional info is needed from ${name}:`;
            note = prompt(label, action === 'REJECT' ? 'Invalid or unclear verification document' : '');
            if (note === null || !note.trim()) return false;
        } else if (action === 'APPROVE') {
            note = 'Approved & Verified via Compliance & KYC.';
        } else if (action === 'UNDER_REVIEW') {
            note = 'Marked Under Review in Compliance & KYC.';
        }
        try {
            await api(`/api/admin/production-houses/${phId}/decision`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ action, note: note.trim() })
            });
            if (closeModalAfter && acctModal) acctModal.hidden = true;
            const msgMap = {
                APPROVE: `${name} approved and moved to Portals Monitor!`,
                UNDER_REVIEW: `${name} marked Under Review.`,
                NEED_MORE_INFO: `Requested more info from ${name}.`,
                REJECT: `Rejected KYC for ${name}.`
            };
            showToast(msgMap[action] || `Updated ${name}.`);
            await Promise.all([
                loadComplianceQueueSubdashboard(),
                loadPortalsMonitorAccounts(),
                loadLiveOverview()
            ]);
            if (lastReportSnapshot) loadLiveReports();
            return true;
        } catch (err) {
            showToast(err.message || 'Could not update Production House KYC.');
            return false;
        }
    }

    async function openPhKycInspectModal(phId) {
        if (!acctModal || !acctBody) return;
        if (acctTitle) acctTitle.textContent = 'Production House KYC Verification';
        acctBody.innerHTML = '<p class="ew-app-meta" style="padding:14px;">Loading documents &amp; project proofs...</p>';
        acctModal.hidden = false;
        try {
            const d = await api(`/api/admin/production-houses/${phId}`);
            const docs = Array.isArray(d.documents) ? d.documents : [];
            const proofs = Array.isArray(d.projectProofs) ? d.projectProofs : [];
            const logs = Array.isArray(d.actionLogs) ? d.actionLogs : [];
            const st = String(d.verificationStatus || 'PENDING').toUpperCase();
            if (acctTitle) acctTitle.textContent = `${d.companyName || 'Production House'} — KYC Review (${st.replace(/_/g, ' ')})`;
            acctBody.innerHTML = `
                <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:10px;font-size:0.86rem;margin-bottom:14px;">
                    <div><strong>Type:</strong> ${esc(d.companyType || '—')} ${d.yearEstablished ? `(Est. ${esc(d.yearEstablished)})` : ''}</div>
                    <div><strong>Location:</strong> ${esc(d.registeredOfficeAddress || '')}, ${esc(d.city || '')}, ${esc(d.state || '')}</div>
                    <div><strong>Email / Phone:</strong> ${esc(d.officialEmail || '—')} · ${esc(d.phoneNumber || '—')} ${d.whatsappNumber ? `(WA: ${esc(d.whatsappNumber)})` : ''}</div>
                    <div><strong>Contact Person:</strong> ${esc(d.contactPersonName || '—')} ${d.contactPersonDesignation ? `(${esc(d.contactPersonDesignation)})` : ''} · ${esc(d.contactPersonMobile || '')} · ${esc(d.contactPersonEmail || '')}</div>
                    <div><strong>Website / Socials:</strong> ${esc(d.websiteUrl || '—')} · IG: ${esc(d.instagramUrl || '—')} · YT: ${esc(d.youtubeUrl || '—')}</div>
                    <div><strong>No-Fee Declaration:</strong> ${d.noActorFeeDeclared ? '✓ Signed' : 'No'} · <strong>Terms:</strong> ${d.termsAccepted ? '✓ Accepted' : 'No'}</div>
                </div>
                <h3 style="margin:12px 0 8px;">Uploaded Verification Documents (${docs.length})</h3>
                <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:12px;margin-bottom:14px;">
                    ${docs.length ? docs.map((doc) => `
                        <div style="padding:10px;border:1px solid rgba(139,26,26,0.22);border-radius:10px;background:#fffdf9;">
                            <strong>${esc(doc.documentType)}</strong>
                            <div class="ew-app-meta">${esc(doc.originalFileName || '')} (${Math.round((doc.fileSizeBytes || 0) / 1024)} KB)</div>
                            <div style="display:flex;gap:8px;margin-top:8px;flex-wrap:wrap;">
                                <a href="/api/admin/production-houses/${d.id}/documents/${doc.id}?download=false" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-outline ew-btn-sm">Open Tab ↗</a>
                                <a href="/api/admin/production-houses/${d.id}/documents/${doc.id}?download=true" class="ew-btn ew-btn-primary ew-btn-sm">Download</a>
                            </div>
                            ${renderPhInlineDocPreview(d.id, doc)}
                        </div>
                    `).join('') : '<p class="ew-app-meta">No documents uploaded.</p>'}
                </div>
                <h3 style="margin:12px 0 8px;">Proof of Work</h3>
                ${d.newcomerWithoutPastProjects ? `<p style="font-size:0.86rem;"><strong>New Company Note:</strong> ${esc(d.sampleWorkNote || '—')}<br><strong>Links:</strong> ${esc(d.sampleWorkLinks || '—')}</p>` : ''}
                ${proofs.length ? proofs.map((p) => `
                    <div style="padding:9px;border:1px solid rgba(139,26,26,0.18);border-radius:8px;margin-bottom:8px;font-size:0.85rem;background:#fffdf9;">
                        <strong>${esc(p.projectName)}</strong> (${esc(p.projectType || '')}, ${esc(p.releaseYear || '')}) — Role: ${esc(p.roleDescription || '')}<br>
                        ${p.projectLink ? `<a href="${esc(p.projectLink)}" target="_blank" rel="noopener noreferrer">${esc(p.projectLink)}</a>` : ''}
                        ${p.posterOrImdbLink ? ` · <a href="${esc(p.posterOrImdbLink)}" target="_blank" rel="noopener noreferrer">IMDb / Poster ↗</a>` : ''}
                    </div>
                `).join('') : (!d.newcomerWithoutPastProjects ? '<p class="ew-app-meta">No project proofs listed.</p>' : '')}
                <div style="display:flex;gap:8px;flex-wrap:wrap;margin:16px 0 12px;">
                    ${st !== 'APPROVED' ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" id="adm-ph-modal-approve">Approve → Portal Monitor</button>` : ''}
                    ${st === 'PENDING' ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" id="adm-ph-modal-review">Mark Under Review</button>` : ''}
                    ${st !== 'APPROVED' ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" id="adm-ph-modal-info">Need More Info</button>` : ''}
                    ${st !== 'APPROVED' && st !== 'REJECTED' ? `<button type="button" class="ew-btn ew-btn-danger ew-btn-sm" id="adm-ph-modal-reject">Reject</button>` : ''}
                </div>
                ${logs.length ? `<h4 style="margin:10px 0 6px;">Verification History (${logs.length})</h4>` + logs.map((l) => `<div class="ew-app-meta" style="margin-bottom:3px;">${esc(l.action)}: ${esc(l.previousStatus || 'NONE')} &rarr; ${esc(l.newStatus || '')} by ${esc(l.adminName || 'Admin')} (${esc(String(l.actionAt || '').replace('T', ' ').slice(0, 16))})${l.noteOrReason ? ' — ' + esc(l.noteOrReason) : ''}</div>`).join('') : ''}
            `;
            const phName = d.companyName || `Production House #${d.id}`;
            document.getElementById('adm-ph-modal-approve')?.addEventListener('click', () => decideProductionHouseKyc(d.id, 'APPROVE', phName, true));
            document.getElementById('adm-ph-modal-review')?.addEventListener('click', () => decideProductionHouseKyc(d.id, 'UNDER_REVIEW', phName, true));
            document.getElementById('adm-ph-modal-info')?.addEventListener('click', () => decideProductionHouseKyc(d.id, 'NEED_MORE_INFO', phName, true));
            document.getElementById('adm-ph-modal-reject')?.addEventListener('click', () => decideProductionHouseKyc(d.id, 'REJECT', phName, true));
        } catch (err) {
            acctBody.innerHTML = `<p style="color:#b91c1c;padding:12px;">${esc(err.message || 'Could not load Production House details.')}</p>`;
        }
    }

    async function loadComplianceQueueSubdashboard() {
        const box = document.getElementById('adm-compliance-box');
        const badge = document.getElementById('admin-compliance-badge');
        try {
            const [allUsers, phApps] = await Promise.all([
                api('/api/admin/monitoring/users').catch(() => []),
                api('/api/admin/production-houses').catch(() => [])
            ]);
            const phList = Array.isArray(phApps) ? phApps : [];
            const phByEmail = new Map(phList.map((p) => [String(p.officialEmail || '').trim().toLowerCase(), p]));
            const seenEmails = new Set();
            const newAccountKycQueue = [];
            (Array.isArray(allUsers) ? allUsers : []).forEach((u) => {
                const r = String(u.role || '').toUpperCase();
                if (r === 'ACTOR' || r === 'USER' || r === 'INFLUENCER') return;
                const emailKey = String(u.email || '').trim().toLowerCase();
                const phInfo = r === 'PRODUCTION_HOUSE' ? phByEmail.get(emailKey) : null;
                const effectiveVer = String((phInfo && phInfo.verificationStatus) || u.verificationStatus || 'APPROVED').toUpperCase();
                if (effectiveVer === 'APPROVED') return;
                if (emailKey) seenEmails.add(emailKey);
                newAccountKycQueue.push({ ...u, _phInfo: phInfo, _effectiveVer: effectiveVer });
            });
            phList.forEach((ph) => {
                const emailKey = String(ph.officialEmail || '').trim().toLowerCase();
                const phVer = String(ph.verificationStatus || 'PENDING').toUpperCase();
                if (phVer === 'APPROVED' || (emailKey && seenEmails.has(emailKey))) return;
                newAccountKycQueue.push({
                    id: ph.userAccountId || ph.id,
                    role: 'PRODUCTION_HOUSE',
                    roleLabel: 'Production Houses',
                    organizationName: ph.companyName,
                    fullName: ph.contactPersonName,
                    email: ph.officialEmail,
                    phone: ph.phoneNumber,
                    city: ph.city,
                    logoUrl: ph.logoUrl,
                    verificationStatus: phVer,
                    _phInfo: ph,
                    _effectiveVer: phVer
                });
            });
            const pendingNewAccountsCount = newAccountKycQueue.filter((u) => ['PENDING', 'UNDER_REVIEW', 'NEED_MORE_INFO'].includes(u._effectiveVer)).length;
            const pendingTotal = pendingNewAccountsCount;
            if (badge) badge.textContent = pendingTotal;
            if (!box) return;

            box.innerHTML = `
                <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(180px,1fr));gap:10px;margin-bottom:16px;">
                    <div class="ew-panel" style="padding:12px;"><small>New Accounts Awaiting KYC</small><div style="font-size:1.3rem;font-weight:700;color:#b45309;">${pendingNewAccountsCount}</div></div>
                    <div class="ew-panel" style="padding:12px;"><small>Total In Verification Queue</small><div style="font-size:1.3rem;font-weight:700;">${newAccountKycQueue.length}</div></div>
                </div>
                <div class="ew-panel" style="margin-bottom:18px;">
                    <div class="ew-section-head" style="margin-bottom:10px;">
                        <div>
                            <h3 style="margin:0;">New Account KYC Verification Queue (${newAccountKycQueue.length})</h3>
                            <p class="ew-app-meta" style="margin:3px 0 0;">New portal accounts including Production Houses appear here for KYC review. Once approved, they move automatically into Portals Monitor.</p>
                        </div>
                    </div>
                    <div class="ew-table-wrap">
                        <table class="ew-table">
                            <thead><tr><th>Account / Company</th><th>Portal</th><th>Contact / City</th><th>Document Type &amp; Number</th><th>Uploaded File</th><th>KYC Status</th><th>Actions</th></tr></thead>
                            <tbody>
                                ${newAccountKycQueue.length ? newAccountKycQueue.map((u) => {
                                    const ver = u._effectiveVer || String(u.verificationStatus || 'PENDING').toUpperCase();
                                    const displayName = u.organizationName || u.fullName || u.email;
                                    const mediaUrl = u.logoUrl || u.profilePhotoUrl;
                                    const phInfo = u._phInfo || null;
                                    const phDocs = phInfo && Array.isArray(phInfo.documents) ? phInfo.documents : [];
                                    const docTypeHtml = phDocs.length
                                        ? phDocs.map((d) => `<div><strong>${esc(d.documentType)}</strong></div>`).join('')
                                        : ((u.documentType || u.documentNumber)
                                            ? `<div><strong>${esc(u.documentType || 'Document')}</strong></div>${u.documentNumber ? `<small class="ew-app-meta">${esc(u.documentNumber)}</small>` : ''}`
                                            : '<span class="ew-app-meta">—</span>');
                                    const docFileHtml = phDocs.length
                                        ? phDocs.map((d) => `<div style="margin-bottom:4px;"><a href="/api/admin/production-houses/${phInfo.id}/documents/${d.id}?download=false" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-outline ew-btn-sm">View ${esc(d.documentType)} ↗</a></div>`).join('')
                                        : (u.documentUrl
                                            ? `<a href="${esc(u.documentUrl)}" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-outline ew-btn-sm">View Document ↗</a>${u.documentFileName ? `<div style="font-size:0.72rem;color:#5c3a36;margin-top:3px;max-width:190px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;" title="${esc(u.documentFileName)}">${esc(u.documentFileName)}</div>` : ''}`
                                            : '<span class="ew-app-meta">No file uploaded</span>');
                                    const actionsHtml = phInfo
                                        ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm adm-ph-kyc-inspect" data-ph-id="${esc(phInfo.id)}">Inspect Docs &amp; Projects</button>
                                           <button type="button" class="ew-btn ew-btn-primary ew-btn-sm adm-ph-kyc-act" data-ph-id="${esc(phInfo.id)}" data-action="APPROVE" data-name="${esc(displayName)}">Approve → Portal Monitor</button>
                                           ${ver === 'PENDING' ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm adm-ph-kyc-act" data-ph-id="${esc(phInfo.id)}" data-action="UNDER_REVIEW" data-name="${esc(displayName)}">Mark Under Review</button>` : ''}
                                           <button type="button" class="ew-btn ew-btn-outline ew-btn-sm adm-ph-kyc-act" data-ph-id="${esc(phInfo.id)}" data-action="NEED_MORE_INFO" data-name="${esc(displayName)}">Need More Info</button>
                                           ${ver !== 'REJECTED' ? `<button type="button" class="ew-btn ew-btn-danger ew-btn-sm adm-ph-kyc-act" data-ph-id="${esc(phInfo.id)}" data-action="REJECT" data-name="${esc(displayName)}">Reject</button>` : ''}`
                                        : `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm adm-acct-kyc-approve" data-id="${esc(u.id)}" data-name="${esc(displayName)}">Approve → Portal Monitor</button>
                                           ${ver !== 'REJECTED' ? `<button type="button" class="ew-btn ew-btn-danger ew-btn-sm adm-acct-kyc-reject" data-id="${esc(u.id)}" data-name="${esc(displayName)}">Reject</button>` : ''}`;
                                    return `
                                    <tr>
                                        <td>
                                            <div style="display:flex;align-items:center;gap:8px;min-width:180px;">
                                                ${renderThumb(mediaUrl, displayName, false)}
                                                <div>
                                                    <strong>${esc(displayName)}</strong>
                                                    ${u.fullName && u.organizationName ? `<div class="ew-app-meta">${esc(u.fullName)}</div>` : ''}
                                                    <div class="ew-app-meta">#${esc(u.id)}</div>
                                                </div>
                                            </div>
                                        </td>
                                        <td><span class="adm-audit-pill">${esc(getPortalRoleLabel(u))}</span></td>
                                        <td><div>${esc(u.email || '—')}</div><small class="ew-app-meta">${esc(u.phone || '')}${u.city ? ' • ' + esc(u.city) : ''}</small></td>
                                        <td>${docTypeHtml}</td>
                                        <td>${docFileHtml}</td>
                                        <td><span class="adm-audit-pill is-action">${esc(ver.replace(/_/g, ' '))}</span></td>
                                        <td>
                                            <div style="display:flex;gap:6px;flex-wrap:wrap;">${actionsHtml}</div>
                                        </td>
                                    </tr>`;
                                }).join('') : '<tr><td colspan="7" style="text-align:center;color:#5c3a36;padding:18px;">No new accounts awaiting KYC verification. All approved accounts are live in Portals Monitor.</td></tr>'}
                            </tbody>
                        </table>
                    </div>
                </div>
            `;

            box.querySelectorAll('.adm-ph-kyc-inspect').forEach((btn) => btn.addEventListener('click', () => {
                openPhKycInspectModal(btn.dataset.phId);
            }));
            box.querySelectorAll('.adm-ph-kyc-act').forEach((btn) => btn.addEventListener('click', async () => {
                const phId = btn.dataset.phId;
                const action = btn.dataset.action;
                const name = btn.dataset.name || `Production House #${phId}`;
                btn.disabled = true;
                const ok = await decideProductionHouseKyc(phId, action, name, false);
                if (!ok) btn.disabled = false;
            }));
            box.querySelectorAll('.adm-acct-kyc-approve').forEach((btn) => btn.addEventListener('click', async () => {
                const name = btn.dataset.name || `Account #${btn.dataset.id}`;
                btn.disabled = true;
                try {
                    await api(`/api/admin/monitoring/users/${btn.dataset.id}/status`, {
                        method: 'POST', headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ action: 'APPROVE', reason: 'Approved via Compliance & KYC' })
                    });
                    showToast(`${name} approved and moved to Portals Monitor!`);
                    await Promise.all([
                        loadComplianceQueueSubdashboard(),
                        loadPortalsMonitorAccounts(),
                        loadLiveOverview()
                    ]);
                    if (lastReportSnapshot) loadLiveReports();
                } catch (err) {
                    btn.disabled = false;
                    showToast(err.message || 'Could not approve account.');
                }
            }));
            box.querySelectorAll('.adm-acct-kyc-reject').forEach((btn) => btn.addEventListener('click', async () => {
                const name = btn.dataset.name || `Account #${btn.dataset.id}`;
                const reason = prompt(`Reason for rejecting KYC for ${name}:`, 'Invalid or unclear verification document');
                if (reason === null || !reason.trim()) return;
                btn.disabled = true;
                try {
                    await api(`/api/admin/monitoring/users/${btn.dataset.id}/status`, {
                        method: 'POST', headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ action: 'REJECT', reason: reason.trim() })
                    });
                    showToast(`Rejected KYC for ${name}.`);
                    await Promise.all([
                        loadComplianceQueueSubdashboard(),
                        loadPortalsMonitorAccounts(),
                        loadLiveOverview()
                    ]);
                    if (lastReportSnapshot) loadLiveReports();
                } catch (err) {
                    btn.disabled = false;
                    showToast(err.message || 'Could not reject account.');
                }
            }));
        } catch (err) {
            if (box) box.innerHTML = `<div class="ew-panel"><p class="ew-app-meta">${esc(err.message)}</p></div>`;
        }
    }

    window.EWAdminOpenPhKyc = (phId) => openPhKycInspectModal(phId);

    loadLiveOverview();
    loadComplianceQueueSubdashboard();
    loadHeaderAdminNotifications();
})();
