(() => {
    const esc = (v) => String(v ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

    function renderThumb(url, label, isRound = false) {
        const initials = String(label || 'EW').trim().split(/\s+/).slice(0, 2).map((w) => w[0] || '').join('').toUpperCase() || 'EW';
        const cls = isRound ? 'adm-pro-avatar' : 'adm-logo-thumb';
        const fbCls = isRound ? 'adm-avatar-fallback is-round' : 'adm-avatar-fallback';
        if (url) {
            return `<img src="${esc(url)}" alt="${esc(label)}" class="${cls}" onerror="this.style.display='none';if(this.nextElementSibling)this.nextElementSibling.style.display='inline-flex';"><span class="${fbCls}" style="display:none;">${esc(initials)}</span>`;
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

            acctBody.innerHTML = `
                <div class="ew-panel" style="padding:12px;margin-bottom:14px;">
                    <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:10px;flex-wrap:wrap;">
                        <div style="display:flex;align-items:center;gap:10px;">
                            ${renderThumb(a.profilePhotoUrl, a.fullName || a.organizationName, true)}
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
            if (p.role !== 'ACTOR' && p.role !== 'USER') merged.push(p);
        });
        return merged;
    }

    async function loadLiveOverview() {
        const box = document.getElementById('admin-live-overview-bar');
        if (!box) return;
        try {
            const d = await api('/api/admin/monitoring/overview');
            const portals = mergeOverviewPortals(d.portals);
            box.innerHTML = `
                <div class="ew-panel" style="margin-bottom:16px;">
                    <div class="ew-section-head">
                        <div>
                            <h2 class="ew-section-title">Live Database Platform Overview (All Portals Except Admin)</h2>
                            <p class="ew-app-meta">${esc(d.paymentTrackingNote || '')}</p>
                        </div>
                        <button type="button" id="adm-ov-refresh" class="ew-btn ew-btn-outline ew-btn-sm">Refresh Live Stats</button>
                    </div>
                    <div class="adm-ov-kpi-grid">
                        <div class="adm-ov-kpi"><small>Total Accounts (Excl. Admin)</small><div class="adm-ov-kpi-val">${d.totalUsers}</div><small>Active ${d.activeUsers} • Blocked ${d.suspendedUsers}</small></div>
                        <div class="adm-ov-kpi"><small>All ${portals.length} Portals</small><div class="adm-ov-kpi-sub">Pro &amp; Usr: ${(d.professionalsCount ?? 0) + (d.audienceUsersCount ?? 0)} | Inf: ${d.influencersCount ?? 0}<br>Cast: ${d.castingCount ?? 0} | Brd: ${d.brandsCount ?? 0} | Evt: ${d.organizersCount ?? 0}<br>Ven: ${d.vendorsCount ?? 0} | Inv: ${d.investorsCount ?? 0}</div></div>
                        <div class="adm-ov-kpi"><small>Verifications</small><div class="adm-ov-kpi-val">${d.pendingVerifications} Pending</div><small>Approved ${d.approvedUsers} • Rejected ${d.rejectedUsers}</small></div>
                        <div class="adm-ov-kpi"><small>Events &amp; Casting</small><div class="adm-ov-kpi-val">${d.totalEvents} Events</div><small>Active ${d.activeEvents} • Casting Prj ${d.totalCastingProjects}</small></div>
                        <div class="adm-ov-kpi"><small>Enquiries / Quotes / Bookings</small><div class="adm-ov-kpi-val">${d.totalBookings} Bookings</div><small>Enq ${d.totalEnquiries} • Qtn ${d.totalQuotations} • Conf ${d.confirmedBookings}</small></div>
                        <div class="adm-ov-kpi"><small>Recorded Payments &amp; Subs</small><div class="adm-ov-kpi-val">₹${Number(d.recordedPaidAmount || 0).toLocaleString('en-IN')}</div><small>Pend ₹${Number(d.recordedPendingAmount || 0).toLocaleString('en-IN')} • Sub ₹${Number(d.subscriptionRevenue || 0).toLocaleString('en-IN')}</small></div>
                    </div>
                </div>
                ${portals.length ? `
                <div class="ew-panel" style="margin-bottom:16px;">
                    <div class="ew-section-head">
                        <div>
                            <h2 class="ew-section-title">All Portal Modules &amp; Details (${portals.length} Portals • Admin Excluded)</h2>
                            <p class="ew-app-meta">Live accounts, KYC status, active subscriptions, revenue, and module activity across every non-admin portal</p>
                        </div>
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
                        PRO_USER: 'PROFESSIONALS',
                        ACTOR: 'PROFESSIONALS',
                        USER: 'PROFESSIONALS',
                        INFLUENCER: 'PROFESSIONALS',
                        VENDOR: 'VENDORS',
                        EVENT_MANAGEMENT: 'EVENTS',
                        BRAND: 'BRANDS',
                        CASTING: 'CASTING'
                    };
                    if (roleVal === 'INVESTOR') {
                        document.querySelector('.ew-nav-item[data-view="fundraising-compliance"]')?.click();
                        return;
                    }
                    currentPortalMonitorFilter = roleToPmFilter[roleVal] || 'ALL';
                    document.querySelector('.ew-nav-item[data-view="portals-monitor"]')?.click();
                });
            });
            box.querySelectorAll('[data-adm-open-monitor]').forEach((btn) => {
                btn.addEventListener('click', () => {
                    const targetView = btn.dataset.admOpenMonitor;
                    const monitorFilterMap = {
                        'events-monitor': 'EVENTS',
                        'brands-monitor': 'BRANDS',
                        'casting-monitor': 'CASTING',
                        'vendors-monitor': 'VENDORS'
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
        const [d, fundraisingReqs] = await Promise.all([
            api('/api/admin/monitoring/casting'),
            api('/api/admin/fundraising-requests').catch(() => [])
        ]);
        const pendingFr = (fundraisingReqs || []).filter(r => r.status === 'PENDING_APPROVAL');
        box.innerHTML = `
            <p class="ew-app-meta">${esc(d.syncNote)}</p>
            <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(140px,1fr));gap:10px;margin:12px 0;">
                <div class="ew-panel" style="padding:10px;"><small>Production Houses</small><div style="font-size:1.2rem;font-weight:700;">${d.productionHousesCount}</div></div>
                <div class="ew-panel" style="padding:10px;"><small>Projects</small><div style="font-size:1.2rem;font-weight:700;">${d.projectsCount}</div></div>
                <div class="ew-panel" style="padding:10px;"><small>Applications</small><div style="font-size:1.2rem;font-weight:700;">${d.applicationsCount}</div></div>
                <div class="ew-panel" style="padding:10px;"><small>Auditions</small><div style="font-size:1.2rem;font-weight:700;">${d.auditionsCount}</div></div>
                <div class="ew-panel" style="padding:10px;"><small>Artist Contracts</small><div style="font-size:1.2rem;font-weight:700;">${d.contractsCount}</div></div>
                <div class="ew-panel" style="padding:10px;"><small>Fundraising Pending</small><div style="font-size:1.2rem;font-weight:700;color:#b45309;">${pendingFr.length}</div></div>
            </div>

            <h3 style="margin-top:16px;">Movie Fundraising Approval Queue (${(fundraisingReqs || []).length})</h3>
            <p class="ew-app-meta">Only approved fundraising projects become visible in the Investor Dashboard.</p>
            <div class="ew-table-wrap" style="margin-bottom:18px;"><table class="ew-table"><thead><tr><th>Code</th><th>Movie Project</th><th>Company</th><th>Requested / Budget</th><th>Purpose &amp; Terms</th><th>Status</th><th>Action</th></tr></thead><tbody>
                ${(fundraisingReqs || []).map((r) => `
                    <tr>
                        <td><strong>${esc(r.requestCode)}</strong></td>
                        <td>${esc(r.projectTitle)}</td>
                        <td>${esc(r.castingCompanyName)}</td>
                        <td>₹${Number(r.requiredInvestmentAmount || 0).toLocaleString('en-IN')}<br><small>Budget: ₹${Number(r.totalProjectBudget || 0).toLocaleString('en-IN')}</small></td>
                        <td><small>${esc(r.investmentPurpose || '')}<br><em>${esc(r.expectedReturns || '')}</em></small></td>
                        <td><strong>${esc(r.status)}</strong>${r.adminRemarks ? `<br><small>${esc(r.adminRemarks)}</small>` : ''}</td>
                        <td style="display:flex;gap:6px;flex-wrap:wrap;">
                            ${r.status === 'PENDING_APPROVAL' ? `
                                <button type="button" class="ew-btn ew-btn-primary ew-btn-sm adm-fr-approve" data-id="${r.id}">Approve &amp; Publish</button>
                                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm adm-fr-reject" data-id="${r.id}">Reject</button>
                            ` : '<small>Reviewed</small>'}
                        </td>
                    </tr>`).join('') || '<tr><td colspan="7">No fundraising requests submitted yet.</td></tr>'}
            </tbody></table></div>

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
                        <td><strong>${esc(p.title)}</strong></td>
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

        box.querySelectorAll('.adm-fr-approve').forEach((btn) => {
            btn.addEventListener('click', async () => {
                const remarks = prompt('Optional finance approval remarks:', 'Approved for Investor Marketplace listing') ?? 'Approved';
                await api(`/api/admin/fundraising-requests/${btn.dataset.id}/approve`, {
                    method: 'POST', headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ remarks })
                });
                showToast('Fundraising request approved — project is now live in Investor Dashboard.');
                loadCastingMonitor();
            });
        });
        box.querySelectorAll('.adm-fr-reject').forEach((btn) => {
            btn.addEventListener('click', async () => {
                const remarks = prompt('Reason for rejecting fundraising request:', 'Insufficient budget breakdown');
                if (remarks === null) return;
                await api(`/api/admin/fundraising-requests/${btn.dataset.id}/reject`, {
                    method: 'POST', headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ remarks })
                });
                showToast('Fundraising request rejected.');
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

        const renderCpTables = (query = '') => {
            const q = query.trim().toLowerCase();
            const filteredTxns = unifiedTxns.filter((t) => !q || [t.ref, t.module, t.route, t.payer, t.receiver, t.method, t.description, t.status, t.paymentStage.label, t.linkedContract?.contractNumber || '', t.linkedContract?.firstPartyName || '', t.linkedContract?.secondPartyName || '', t.linkedContract?.title || ''].join(' ').toLowerCase().includes(q));

            const host = document.getElementById('adm-cp-tables');
            if (!host) return;
            host.innerHTML = `
                <h3 style="margin:12px 0 6px;">Contract &amp; Settlement Payment History (${filteredTxns.length})</h3>
                <div class="adm-top-xscroll" id="adm-cp-top-xscroll"><div class="adm-top-xscroll-inner" id="adm-cp-top-xscroll-inner"></div></div>
                <div class="ew-table-wrap adm-cp-scroll-wrap" id="adm-cp-txn-wrap"><table class="ew-table" id="adm-cp-txn-table">
                    <thead><tr><th>Date &amp; Time</th><th>Ref / ID</th><th>Contract Agreement</th><th>Payer → Receiver</th><th>Details &amp; Method</th><th>Total / Paid / Pending</th><th>Payment Type</th><th>Status</th><th>Invoice</th></tr></thead>
                    <tbody>
                        ${filteredTxns.map((t) => {
                            const dt = splitDateTime(t.date);
                            const ctr = t.linkedContract;
                            const ctrHtml = ctr
                                ? `<div><strong>${esc(ctr.contractNumber)}</strong> <small>(${esc(ctr.contractStatus || 'ACTIVE')})</small></div>
                                   <div style="font-size:0.76rem;"><strong>${esc(ctr.firstPartyName)}</strong> ↔ <strong>${esc(ctr.secondPartyName)}</strong></div>
                                   <small>Agreed: ${fmtInr(ctr.agreedAmount || t.totalAmount)}</small>
                                   ${renderSignedStatusHtml(ctr)}
                                   <div style="display:flex;gap:5px;flex-wrap:wrap;margin-top:5px;">
                                       <button type="button" class="ew-btn ew-btn-outline ew-btn-sm adm-view-agr" data-ctr-uid="${esc(ctr.uid || ctr.id)}" data-txn-key="${esc(t.key)}" style="padding:3px 8px;font-size:0.72rem;">View Agreement</button>
                                       <button type="button" class="ew-btn ew-btn-outline ew-btn-sm adm-dl-ctr" data-ctr-uid="${esc(ctr.uid || ctr.id)}" data-txn-key="${esc(t.key)}" style="padding:3px 8px;font-size:0.72rem;">Download</button>
                                   </div>`
                                : `<span class="adm-audit-pill">${esc(t.route)}</span><div style="font-size:0.74rem;margin-top:3px;">${esc(t.module)}${t.relatedRecordId ? ` #${esc(t.relatedRecordId)}` : ''}</div><small style="color:#6b7280;">No signed agreement linked</small>`;
                            return `
                            <tr>
                                <td style="white-space:nowrap;">
                                    <div><strong>${esc(dt.date)}</strong></div>
                                    <div style="font-size:0.76rem;">${esc(dt.time)}</div>
                                </td>
                                <td><strong>${esc(t.ref)}</strong></td>
                                <td style="min-width:250px;">${ctrHtml}</td>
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

            const topScroll = document.getElementById('adm-cp-top-xscroll');
            const topInner = document.getElementById('adm-cp-top-xscroll-inner');
            const txnWrap = document.getElementById('adm-cp-txn-wrap');
            const txnTable = document.getElementById('adm-cp-txn-table');
            if (topScroll && topInner && txnWrap && txnTable) {
                const syncWidth = () => {
                    topInner.style.width = `${txnTable.scrollWidth}px`;
                    topScroll.style.display = txnTable.scrollWidth > txnWrap.clientWidth ? 'block' : 'none';
                };
                let syncing = false;
                topScroll.addEventListener('scroll', () => {
                    if (syncing) return;
                    syncing = true;
                    txnWrap.scrollLeft = topScroll.scrollLeft;
                    syncing = false;
                });
                txnWrap.addEventListener('scroll', () => {
                    if (syncing) return;
                    syncing = true;
                    topScroll.scrollLeft = txnWrap.scrollLeft;
                    syncing = false;
                });
                requestAnimationFrame(syncWidth);
                if (typeof ResizeObserver !== 'undefined') {
                    new ResizeObserver(syncWidth).observe(txnWrap);
                }
            }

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

    async function loadAuditLogs() {
        const tbody = document.getElementById('adm-audit-tbody');
        if (!tbody) return;
        try {
            const mod = document.getElementById('adm-audit-mod')?.value.trim() || '';
            const rows = await api(`/api/admin/audit-logs${mod ? `?moduleName=${encodeURIComponent(mod)}` : ''}`);
            tbody.innerHTML = rows.length ? '' : '<tr><td colspan="6" style="text-align:center;color:#6b4440;padding:24px;">No audit logs yet.</td></tr>';
            rows.forEach((l) => {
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
        try {
            const notifs = await api('/api/admin/monitoring/notifications');
            const items = Array.isArray(notifs) ? notifs : [];
            if (badgeEl) {
                badgeEl.textContent = String(items.length);
                badgeEl.hidden = items.length === 0;
            }
            if (listEl) {
                listEl.innerHTML = items.length
                    ? items.map((n, idx) => `
                        <div class="adm-notif-item" data-adm-notif-idx="${idx}" style="cursor:pointer;" title="Click to open">
                            <strong>${esc(n.title)}</strong>
                            <div class="ew-app-meta">${esc(n.message)}</div>
                            <div style="font-size:0.72rem;color:#b91c1c;font-weight:700;margin-top:3px;">${n.createdAt ? `${esc(String(n.createdAt).replace('T', ' ').slice(0, 16))} · ` : ''}Open &rarr;</div>
                        </div>
                    `).join('')
                    : '<p class="ew-app-meta" style="padding:12px;">No notifications.</p>';
                listEl.querySelectorAll('.adm-notif-item[data-adm-notif-idx]').forEach((el) => {
                    el.addEventListener('click', () => {
                        const item = items[Number(el.dataset.admNotifIdx)];
                        const pop = document.getElementById('adm-notif-popover');
                        if (pop) pop.hidden = true;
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
    document.addEventListener('click', (e) => {
        if (notifPopover && !notifPopover.hidden && !e.target.closest('#adm-notif-popover') && !e.target.closest('#adm-notif-bell-btn')) {
            notifPopover.hidden = true;
        }
    });

    async function loadLiveReports() {
        const box = document.getElementById('adm-reports-box');
        if (!box) return;
        const rep = await api('/api/admin/monitoring/reports');
        const portals = mergeOverviewPortals(rep.portals);
        const totalAcc = Math.max(1, Number(rep.totalUsers || 0));
        const fmtInr = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');

        box.innerHTML = `
            <div class="adm-live-kpi-grid">
                <div class="adm-live-kpi-card"><div class="adm-live-kpi-val">${Number(rep.totalUsers || 0)}</div><div class="adm-live-kpi-lbl">Total Portal Accounts</div></div>
                <div class="adm-live-kpi-card"><div class="adm-live-kpi-val">${Number(rep.activeUsers || 0)} / ${Number(rep.suspendedUsers || 0)}</div><div class="adm-live-kpi-lbl">Active / Blocked</div></div>
                <div class="adm-live-kpi-card"><div class="adm-live-kpi-val">${Number(rep.totalEvents || 0)} • ${Number(rep.totalBookings || 0)}</div><div class="adm-live-kpi-lbl">Events • Bookings</div></div>
                <div class="adm-live-kpi-card"><div class="adm-live-kpi-val">${fmtInr(rep.recordedPaidAmount)}</div><div class="adm-live-kpi-lbl">Recorded Paid Volume</div></div>
                <div class="adm-live-kpi-card"><div class="adm-live-kpi-val">${fmtInr(rep.subscriptionRevenue)}</div><div class="adm-live-kpi-lbl">Active Subscription Rev</div></div>
            </div>

            <div class="ew-panel">
                <div class="ew-section-head" style="margin-bottom:10px;">
                    <h2 class="ew-section-title">Portal-Wise Activity Statistics (${portals.length} Portals)</h2>
                </div>
                <div class="ew-table-wrap">
                    <table class="ew-table">
                        <thead>
                            <tr>
                                <th>Portal</th>
                                <th>Accounts (Share)</th>
                                <th>Active / Blocked</th>
                                <th>KYC (OK / Pend)</th>
                                <th>Subscriptions &amp; Rev</th>
                                <th>Portal Activity Metrics</th>
                            </tr>
                        </thead>
                        <tbody>
                            ${portals.map((p) => {
                                const sharePct = Math.round(((p.totalAccounts || 0) / totalAcc) * 100);
                                const metrics = p.metrics && typeof p.metrics === 'object' ? Object.entries(p.metrics) : [];
                                const metricTotal = metrics.reduce((sum, [, v]) => sum + (Number(v) || 0), 0);
                                return `
                                <tr>
                                    <td>
                                        <strong>${esc(p.portalName)}</strong>
                                        <div class="ew-app-meta">${metricTotal} tracked actions</div>
                                    </td>
                                    <td style="min-width:130px;">
                                        <strong>${p.totalAccounts || 0}</strong> <span class="ew-app-meta">(${sharePct}%)</span>
                                        <div class="adm-share-track">
                                            <div class="adm-share-fill" style="width:${Math.max(sharePct, p.totalAccounts ? 4 : 0)}%;"></div>
                                        </div>
                                    </td>
                                    <td style="white-space:nowrap;">
                                        <span style="color:#065f46;font-weight:700;">${p.activeAccounts || 0}</span> /
                                        <span style="color:#b91c1c;font-weight:700;">${p.suspendedAccounts || 0}</span>
                                    </td>
                                    <td style="white-space:nowrap;">
                                        ${(p.role === 'PRO_USER' || p.role === 'INFLUENCER')
                                            ? '<span class="ew-app-meta">Not Required</span>'
                                            : `<span style="color:#065f46;font-weight:700;">${p.approvedAccounts || 0}</span> / <span style="color:#b45309;font-weight:700;">${p.pendingAccounts || 0}</span>`}
                                    </td>
                                    <td style="white-space:nowrap;">
                                        <strong>${p.activeSubscriptions || 0}</strong> active
                                        <div class="ew-app-meta">${fmtInr(p.subscriptionRevenueInr)}</div>
                                    </td>
                                    <td>
                                        <div class="adm-portal-metrics">
                                            ${metrics.map(([k, v]) => `<span class="adm-metric-pill"><strong>${esc(k)}:</strong> ${esc(v)}</span>`).join('') || '<span class="ew-app-meta">No activity metrics</span>'}
                                        </div>
                                    </td>
                                </tr>`;
                            }).join('') || '<tr><td colspan="6" style="text-align:center;padding:18px;">No portal statistics available.</td></tr>'}
                        </tbody>
                    </table>
                </div>
            </div>`;

        document.getElementById('adm-rep-refresh')?.addEventListener('click', loadLiveReports);
    }

    let currentFrStatus = 'ALL';

    async function loadFundraisingSubdashboard(statusFilter = currentFrStatus) {
        currentFrStatus = statusFilter || 'ALL';
        const box = document.getElementById('adm-fundraising-box');
        const badge = document.getElementById('admin-fundraising-badge');
        try {
            const allRows = await api('/api/admin/fundraising-requests');
            const pendingCount = (allRows || []).filter((r) => r.status === 'PENDING_APPROVAL').length;
            const approvedCount = (allRows || []).filter((r) => r.status === 'APPROVED').length;
            const rejectedCount = (allRows || []).filter((r) => r.status === 'REJECTED').length;
            const totalSought = (allRows || []).reduce((sum, r) => sum + Number(r.requiredInvestmentAmount || 0), 0);
            if (badge) badge.textContent = pendingCount;

            if (!box) return;
            const rows = currentFrStatus === 'ALL'
                ? (allRows || [])
                : (allRows || []).filter((r) => String(r.status || '').toUpperCase() === currentFrStatus);

            box.innerHTML = `
                <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(160px,1fr));gap:10px;margin-bottom:16px;">
                    <div class="ew-panel" style="padding:12px;"><small>Total Requests</small><div style="font-size:1.3rem;font-weight:700;">${(allRows || []).length}</div></div>
                    <div class="ew-panel" style="padding:12px;"><small>Pending Admin Approval</small><div style="font-size:1.3rem;font-weight:700;color:#b45309;">${pendingCount}</div></div>
                    <div class="ew-panel" style="padding:12px;"><small>Approved &amp; Live</small><div style="font-size:1.3rem;font-weight:700;color:#047857;">${approvedCount}</div></div>
                    <div class="ew-panel" style="padding:12px;"><small>Rejected</small><div style="font-size:1.3rem;font-weight:700;color:#b91c1c;">${rejectedCount}</div></div>
                    <div class="ew-panel" style="padding:12px;"><small>Total Capital Requested</small><div style="font-size:1.15rem;font-weight:700;">₹${totalSought.toLocaleString('en-IN')}</div></div>
                </div>
                <div class="ew-panel">
                    <div class="ew-table-wrap">
                        <table class="ew-table">
                            <thead>
                                <tr>
                                    <th>Code &amp; Date</th>
                                    <th>Movie Project</th>
                                    <th>Casting Studio</th>
                                    <th>Budget &amp; Ask (INR)</th>
                                    <th>Purpose, Returns &amp; Proposal</th>
                                    <th>Status</th>
                                    <th>Actions</th>
                                </tr>
                            </thead>
                            <tbody>
                                ${rows.length ? rows.map((r) => `
                                    <tr>
                                        <td><strong>${esc(r.requestCode || ('FR-' + r.id))}</strong><br><small>${esc(String(r.submittedAt || '').replace('T', ' ').slice(0, 16))}</small></td>
                                        <td><strong>${esc(r.projectTitle)}</strong>${r.genre ? `<br><small>${esc(r.genre)}</small>` : ''}${r.fundingDeadline ? `<br><small>Deadline: ${esc(r.fundingDeadline)}</small>` : ''}</td>
                                        <td>${esc(r.castingCompanyName || r.companyName || 'Studio')}</td>
                                        <td>
                                            <strong>Ask: ₹${Number(r.requiredInvestmentAmount || 0).toLocaleString('en-IN')}</strong><br>
                                            <small>Budget: ₹${Number(r.totalProjectBudget || 0).toLocaleString('en-IN')}</small><br>
                                            <small>Raised: ₹${Number(r.alreadyRaisedAmount || 0).toLocaleString('en-IN')}</small>
                                        </td>
                                        <td style="max-width:280px;">
                                            <div><strong>Purpose:</strong> ${esc(r.investmentPurpose || '—')}</div>
                                            <div><strong>Returns:</strong> ${esc(r.expectedReturns || r.proposedTerms || '—')}</div>
                                            ${r.investmentProposal ? `<div style="font-size:0.8rem;color:#475569;margin-top:3px;">${esc(r.investmentProposal.length > 120 ? r.investmentProposal.slice(0, 120) + '…' : r.investmentProposal)}</div>` : ''}
                                        </td>
                                        <td>
                                            <strong>${esc(r.status)}</strong>
                                            ${r.adminRemarks ? `<br><small>${esc(r.adminRemarks)}</small>` : ''}
                                            ${r.reviewedBy ? `<br><small style="color:#64748b;">By ${esc(r.reviewedBy)}</small>` : ''}
                                        </td>
                                        <td>
                                            <div style="display:flex;gap:6px;flex-wrap:wrap;">
                                                ${r.status !== 'APPROVED' ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm adm-fr-sub-approve" data-id="${r.id}">Approve &amp; Publish</button>` : ''}
                                                ${r.status !== 'REJECTED' ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm adm-fr-sub-reject" data-id="${r.id}">Reject</button>` : ''}
                                            </div>
                                        </td>
                                    </tr>
                                `).join('') : '<tr><td colspan="7">No fundraising requests in this filter.</td></tr>'}
                            </tbody>
                        </table>
                    </div>
                </div>
            `;

            box.querySelectorAll('.adm-fr-sub-approve').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    const remarks = prompt('Optional finance approval remarks:', 'Approved for Investor Marketplace listing');
                    if (remarks === null) return;
                    await api(`/api/admin/fundraising-requests/${btn.dataset.id}/approve`, {
                        method: 'POST', headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ remarks })
                    });
                    showToast('Fundraising request approved & published to Investor Dashboard!');
                    await loadFundraisingSubdashboard(currentFrStatus);
                });
            });
            box.querySelectorAll('.adm-fr-sub-reject').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    const remarks = prompt('Reason for rejecting fundraising request:', 'Insufficient budget breakdown');
                    if (remarks === null) return;
                    await api(`/api/admin/fundraising-requests/${btn.dataset.id}/reject`, {
                        method: 'POST', headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ remarks })
                    });
                    showToast('Fundraising request rejected.');
                    await loadFundraisingSubdashboard(currentFrStatus);
                });
            });
        } catch (err) {
            if (box) box.innerHTML = `<div class="ew-panel"><p class="ew-app-meta">${esc(err.message)}</p></div>`;
        }
    }

    document.querySelectorAll('#adm-fr-status-chips [data-fr-status]').forEach((chip) => {
        chip.addEventListener('click', () => {
            document.querySelectorAll('#adm-fr-status-chips [data-fr-status]').forEach((c) => c.classList.toggle('active', c === chip));
            loadFundraisingSubdashboard(chip.dataset.frStatus);
        });
    });
    document.getElementById('adm-fr-refresh-btn')?.addEventListener('click', () => loadFundraisingSubdashboard(currentFrStatus));

    let currentPortalMonitorFilter = 'ALL';

    function setPortalMonitorFilter(filter) {
        currentPortalMonitorFilter = filter || 'ALL';
        document.querySelectorAll('#adm-portal-monitor-chips [data-pm-filter]').forEach((chip) => {
            chip.classList.toggle('active', chip.dataset.pmFilter === currentPortalMonitorFilter);
        });
        document.querySelectorAll('[data-view-panel="portals-monitor"] [data-pm-section]').forEach((sec) => {
            sec.hidden = currentPortalMonitorFilter !== 'ALL' && sec.dataset.pmSection !== currentPortalMonitorFilter;
        });
        if (currentPortalMonitorFilter === 'ALL' || currentPortalMonitorFilter === 'EVENTS') loadEventsMonitor();
        if (currentPortalMonitorFilter === 'ALL' || currentPortalMonitorFilter === 'BRANDS') loadBrandsMonitor();
        if (currentPortalMonitorFilter === 'ALL' || currentPortalMonitorFilter === 'CASTING') loadCastingMonitor();
        if (currentPortalMonitorFilter === 'ALL' || currentPortalMonitorFilter === 'VENDORS') loadPortalsVendorsMonitor();
        if (currentPortalMonitorFilter === 'ALL' || currentPortalMonitorFilter === 'PROFESSIONALS') loadProfessionalsMonitor();
    }

    document.getElementById('adm-pro-filter-btn')?.addEventListener('click', loadProfessionalsMonitor);
    document.getElementById('adm-pro-stat')?.addEventListener('change', loadProfessionalsMonitor);
    document.getElementById('adm-pro-search')?.addEventListener('input', loadProfessionalsMonitor);

    document.querySelectorAll('#adm-portal-monitor-chips [data-pm-filter]').forEach((chip) => {
        chip.addEventListener('click', () => setPortalMonitorFilter(chip.dataset.pmFilter));
    });

    document.querySelectorAll('.ew-nav-item[data-view], [data-goto-view]').forEach((btn) => {
        btn.addEventListener('click', () => {
            const view = btn.dataset.view || btn.dataset.gotoView;
            if (view === 'overview') loadLiveOverview();
            if (view === 'fundraising-requests') loadFundraisingSubdashboard(currentFrStatus);
            if (view === 'fundraising-compliance') loadComplianceQueueSubdashboard();
            if (view === 'users') loadLiveUsers();
            if (view === 'complaints') loadLiveSupportTickets();
            if (view === 'portals-monitor') setPortalMonitorFilter(currentPortalMonitorFilter);
            if (view === 'vendors-monitor') loadVendorsAndBookingsMonitor();
            if (view === 'contracts-payments') loadContractsAndPaymentsMonitor();
            if (view === 'audit-logs') loadAuditLogs();
            if (view === 'reports-monitor') loadLiveReports();
        });
    });

    document.getElementById('adm-u-filter-btn')?.addEventListener('click', loadLiveUsers);
    document.getElementById('adm-audit-btn')?.addEventListener('click', loadAuditLogs);
    document.getElementById('adm-comp-refresh-btn')?.addEventListener('click', loadComplianceQueueSubdashboard);

    async function loadComplianceQueueSubdashboard() {
        const box = document.getElementById('adm-compliance-box');
        const badge = document.getElementById('admin-compliance-badge');
        try {
            const data = await api('/api/admin/compliance/queue');
            const kycs = data.investorKycQueue || [];
            const pitches = data.castingPitchProfiles || [];
            const uploadedDocs = data.uploadedDocuments || [];
            const pendingTotal = Number(data.pendingInvestorKycCount || 0) + Number(data.pendingPitchProfilesCount || 0);
            if (badge) badge.textContent = pendingTotal;
            if (!box) return;

            box.innerHTML = `
                <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(180px,1fr));gap:10px;margin-bottom:16px;">
                    <div class="ew-panel" style="padding:12px;"><small>Pending Investor KYC</small><div style="font-size:1.3rem;font-weight:700;color:#b45309;">${Number(data.pendingInvestorKycCount || 0)}</div></div>
                    <div class="ew-panel" style="padding:12px;"><small>Pending Pitch Profiles</small><div style="font-size:1.3rem;font-weight:700;color:#b45309;">${Number(data.pendingPitchProfilesCount || 0)}</div></div>
                    <div class="ew-panel" style="padding:12px;"><small>Total Investor KYCs</small><div style="font-size:1.3rem;font-weight:700;">${kycs.length}</div></div>
                    <div class="ew-panel" style="padding:12px;"><small>Section 42 Profiles</small><div style="font-size:1.3rem;font-weight:700;">${pitches.length}</div></div>
                    <div class="ew-panel" style="padding:12px;"><small>Uploaded KYC Docs</small><div style="font-size:1.3rem;font-weight:700;">${uploadedDocs.length}</div></div>
                </div>
                <div class="ew-panel" style="margin-bottom:18px;">
                    <h3 style="margin-bottom:10px;">1. Investor KYC &amp; Bank Account Moderation (${kycs.length})</h3>
                    <div class="ew-table-wrap">
                        <table class="ew-table">
                            <thead><tr><th>Investor &amp; Firm</th><th>Type &amp; PAN / CIN</th><th>Registered Bank Account</th><th>Uploaded Documents</th><th>KYC Status</th><th>Actions</th></tr></thead>
                            <tbody>
                                ${kycs.length ? kycs.map((k) => `
                                    <tr>
                                        <td><strong>${esc(k.investorName)}</strong>${k.firmName ? `<br><small>${esc(k.firmName)}</small>` : ''}<br><small>${esc(k.email)}</small></td>
                                        <td><span class="badge badge-neutral">${esc(k.investorType || 'INDIVIDUAL')}</span><br><strong>PAN/CIN:</strong> ${esc(k.panOrCin || 'Not submitted')}</td>
                                        <td>${k.registeredBankAccountLast4 ? `<strong>${esc(k.registeredBankName || 'Bank')}</strong> · A/C ****${esc(k.registeredBankAccountLast4)}<br><small>IFSC: ${esc(k.registeredBankIfsc || '—')}</small>` : '<span style="color:#64748b;">No bank registered</span>'}</td>
                                        <td style="font-size:0.82rem;">
                                            ${k.documentUrl
                                                ? `<div><strong>${esc(k.documentType || 'KYC Doc')}</strong>${k.documentNumber ? ` (${esc(k.documentNumber)})` : ''}</div><a href="${esc(k.documentUrl)}" target="_blank" rel="noopener noreferrer">View Document ↗</a>`
                                                : (k.documentType ? `<small>${esc(k.documentType)}: ${esc(k.documentNumber || '—')}</small>` : '<span style="color:#64748b;">No file uploaded</span>')}
                                        </td>
                                        <td><strong>${esc(k.kycStatus)}</strong>${k.kycRemarks ? `<br><small>${esc(k.kycRemarks)}</small>` : ''}</td>
                                        <td>
                                            <div style="display:flex;gap:6px;flex-wrap:wrap;">
                                                ${k.kycStatus !== 'APPROVED' ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm adm-kyc-approve" data-id="${k.investorProfileId}">Approve KYC</button>` : ''}
                                                ${k.kycStatus !== 'REJECTED' ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm adm-kyc-reject" data-id="${k.investorProfileId}">Reject</button>` : ''}
                                            </div>
                                        </td>
                                    </tr>`).join('') : '<tr><td colspan="6">No investor KYC submissions yet.</td></tr>'}
                            </tbody>
                        </table>
                    </div>
                </div>
                <div class="ew-panel" style="margin-bottom:18px;">
                    <h3 style="margin-bottom:10px;">2. Casting Company Section 42 Pitch Profile Moderation (${pitches.length})</h3>
                    <div class="ew-table-wrap">
                        <table class="ew-table">
                            <thead><tr><th>Studio</th><th>FY &amp; Section 42 Offerees</th><th>Compliance Documents</th><th>Status</th><th>Actions</th></tr></thead>
                            <tbody>
                                ${pitches.length ? pitches.map((p) => `
                                    <tr>
                                        <td><strong>${esc(p.companyName)}</strong><br><small>${esc(p.companyEmail)}</small></td>
                                        <td><strong>FY ${esc(p.financialYear)}</strong><br><small>${p.currentOffereesCount} / ${p.maxOffereesAllowed} Offerees Used</small></td>
                                        <td style="font-size:0.82rem;">
                                            ${p.incorporationCertificateUrl ? `<div><a href="${esc(p.incorporationCertificateUrl)}" target="_blank" rel="noopener noreferrer">Incorporation Cert ↗</a></div>` : '<div>Incorporation Cert: —</div>'}
                                            ${p.registeredValuerReportUrl ? `<div><a href="${esc(p.registeredValuerReportUrl)}" target="_blank" rel="noopener noreferrer">Valuer Report ↗</a></div>` : '<div>Valuer Report: —</div>'}
                                            ${p.boardResolutionUrl ? `<div><a href="${esc(p.boardResolutionUrl)}" target="_blank" rel="noopener noreferrer">Board Resolution ↗</a></div>` : '<div>Board Resolution: —</div>'}
                                        </td>
                                        <td><strong>${esc(p.adminApprovalStatus)}</strong>${p.adminRemarks ? `<br><small>${esc(p.adminRemarks)}</small>` : ''}</td>
                                        <td>
                                            <div style="display:flex;gap:6px;flex-wrap:wrap;">
                                                ${p.adminApprovalStatus !== 'APPROVED' ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm adm-pitch-approve" data-id="${p.id}">Approve Profile</button>` : ''}
                                                ${p.adminApprovalStatus !== 'REJECTED' ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm adm-pitch-reject" data-id="${p.id}">Reject</button>` : ''}
                                            </div>
                                        </td>
                                    </tr>`).join('') : '<tr><td colspan="5">No Casting Company Pitch Profiles submitted yet.</td></tr>'}
                            </tbody>
                        </table>
                    </div>
                </div>
                <div class="ew-panel">
                    <h3 style="margin-bottom:10px;">3. Uploaded Portal Verification &amp; KYC Documents (${uploadedDocs.length})</h3>
                    <div class="ew-table-wrap">
                        <table class="ew-table">
                            <thead><tr><th>Account / Organization</th><th>Portal</th><th>Document Type &amp; Number</th><th>Uploaded File</th><th>Verification Status</th></tr></thead>
                            <tbody>
                                ${uploadedDocs.length ? uploadedDocs.map((d) => `
                                    <tr>
                                        <td><strong>${esc(d.fullName)}</strong>${d.organizationName ? `<br><small>${esc(d.organizationName)}</small>` : ''}<br><small>${esc(d.email)}</small></td>
                                        <td><span class="adm-audit-pill">${esc(d.roleLabel || d.role)}</span></td>
                                        <td><strong>${esc(d.documentType)}</strong>${d.documentNumber ? `<br><small>${esc(d.documentNumber)}</small>` : ''}</td>
                                        <td><a href="${esc(d.documentUrl)}" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-outline ew-btn-sm">View Document ↗</a><div style="font-size:0.74rem;color:#6b4440;margin-top:3px;">${esc(d.documentFileName)}</div></td>
                                        <td><span class="adm-audit-pill ${d.verificationStatus === 'APPROVED' ? 'is-transition' : 'is-action'}">${esc(d.verificationStatus)}</span></td>
                                    </tr>`).join('') : '<tr><td colspan="5" style="text-align:center;color:#6b4440;padding:18px;">No verification documents uploaded yet.</td></tr>'}
                            </tbody>
                        </table>
                    </div>
                </div>
            `;

            box.querySelectorAll('.adm-kyc-approve').forEach((btn) => btn.addEventListener('click', async () => {
                const remarks = prompt('KYC approval remarks:', 'PAN/CIN & Bank details verified');
                if (remarks === null) return;
                await api(`/api/admin/compliance/investor-kyc/${btn.dataset.id}/approve`, {
                    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ remarks })
                });
                showToast('Investor KYC approved!');
                await loadComplianceQueueSubdashboard();
            }));
            box.querySelectorAll('.adm-kyc-reject').forEach((btn) => btn.addEventListener('click', async () => {
                const remarks = prompt('Reason for rejecting Investor KYC:', 'PAN / Bank mismatch');
                if (remarks === null) return;
                await api(`/api/admin/compliance/investor-kyc/${btn.dataset.id}/reject`, {
                    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ remarks })
                });
                showToast('Investor KYC rejected.');
                await loadComplianceQueueSubdashboard();
            }));
            box.querySelectorAll('.adm-pitch-approve').forEach((btn) => btn.addEventListener('click', async () => {
                const remarks = prompt('Pitch profile approval remarks:', 'Section 42 documents verified');
                if (remarks === null) return;
                await api(`/api/admin/compliance/pitch-profiles/${btn.dataset.id}/approve`, {
                    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ remarks })
                });
                showToast('Casting Pitch Profile approved!');
                await loadComplianceQueueSubdashboard();
            }));
            box.querySelectorAll('.adm-pitch-reject').forEach((btn) => btn.addEventListener('click', async () => {
                const remarks = prompt('Reason for rejecting Pitch Profile:', 'Missing Registered Valuer Report');
                if (remarks === null) return;
                await api(`/api/admin/compliance/pitch-profiles/${btn.dataset.id}/reject`, {
                    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ remarks })
                });
                showToast('Casting Pitch Profile rejected.');
                await loadComplianceQueueSubdashboard();
            }));
        } catch (err) {
            if (box) box.innerHTML = `<div class="ew-panel"><p class="ew-app-meta">${esc(err.message)}</p></div>`;
        }
    }

    loadLiveOverview();
    loadFundraisingSubdashboard('ALL');
    loadComplianceQueueSubdashboard();
    loadHeaderAdminNotifications();
})();
