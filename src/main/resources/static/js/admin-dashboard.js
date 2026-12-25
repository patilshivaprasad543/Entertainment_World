(() => {
    const listEl = document.getElementById('verification-list');
    const refreshBtn = document.getElementById('refresh-verifications');

    let verifFilter = 'ALL';
    let subPortalFilter = 'ALL';
    let cachedVerifications = [];
    let cachedUsers = [];
    let cachedPlans = [];
    let cachedUserSubscriptions = [];
    let cachedPayments = [];
    let cachedAnalytics = null;
    let cachedComplaints = [];
    let cachedContactEnquiries = [];
    let cachedAnnouncements = [];
    let cachedSettings = { docGateEnabled: true, emailDispatchEnabled: false, maintenanceBanner: false, mailConfigured: false };

    let toastTimer = null;
    function showToast(message) {
        const toast = document.getElementById('ew-toast');
        if (!toast) return;
        toast.textContent = message;
        toast.hidden = false;
        clearTimeout(toastTimer);
        toastTimer = setTimeout(() => { toast.hidden = true; }, 2800);
    }

    function escapeHtml(text) {
        const div = document.createElement('div');
        div.textContent = text ?? '';
        return div.innerHTML;
    }

    async function api(url, options = {}) {
        const res = await fetch(url, { credentials: 'same-origin', ...options });
        if (res.status === 401 || res.status === 403) {
            window.location.href = '/admin-login.html';
            throw new Error('Admin session expired');
        }
        const ct = res.headers.get('content-type') || '';
        const data = ct.includes('application/json') ? await res.json().catch(() => ({})) : {};
        if (!res.ok) {
            throw new Error(data.message || data.error || `Request failed (${res.status})`);
        }
        return data;
    }

    const sidebar = document.getElementById('ew-sidebar');
    const backdrop = document.getElementById('ew-sidebar-backdrop');
    const menuToggle = document.getElementById('ew-menu-toggle');
    const userMenuBtn = document.getElementById('user-menu-btn');
    const userMenuPopover = document.getElementById('user-menu-popover');

    function closeMobileSidebar() {
        sidebar?.classList.remove('open');
        backdrop?.classList.remove('open');
    }

    function switchView(viewName) {
        document.querySelectorAll('.ew-nav-item[data-view]').forEach((btn) => {
            btn.classList.toggle('active', btn.dataset.view === viewName);
        });
        document.querySelectorAll('.ew-topbar-link[data-goto-view]').forEach((btn) => {
            btn.classList.toggle('active', btn.dataset.gotoView === viewName);
        });
        document.querySelectorAll('.ew-view[data-view-panel]').forEach((panel) => {
            panel.classList.toggle('active', panel.dataset.viewPanel === viewName);
        });
        closeMobileSidebar();
        if (userMenuPopover) userMenuPopover.hidden = true;
        if (viewName === 'face-request-finance') window.ADM_FR_FIN?.render?.().catch(() => {});
        window.scrollTo({ top: 0, behavior: 'instant' });
    }

    menuToggle?.addEventListener('click', () => {
        sidebar?.classList.toggle('open');
        backdrop?.classList.toggle('open');
    });
    backdrop?.addEventListener('click', closeMobileSidebar);
    userMenuBtn?.addEventListener('click', (e) => {
        e.stopPropagation();
        if (userMenuPopover) userMenuPopover.hidden = !userMenuPopover.hidden;
    });
    document.addEventListener('click', (e) => {
        if (!e.target.closest('.ew-topbar-right') && userMenuPopover) {
            userMenuPopover.hidden = true;
        }
    });

    document.addEventListener('click', (e) => {
        const navBtn = e.target.closest('[data-view], [data-goto-view]');
        if (navBtn) {
            const view = navBtn.dataset.view || navBtn.dataset.gotoView;
            if (view) switchView(view);
        }
        const verifBtn = e.target.closest('[data-verif-filter]');
        if (verifBtn) {
            document.querySelectorAll('[data-verif-filter]').forEach((b) => b.classList.remove('active'));
            verifBtn.classList.add('active');
            verifFilter = verifBtn.dataset.verifFilter || 'ALL';
            renderVerifications();
        }
        const plansTabBtn = e.target.closest('[data-plans-tab]');
        if (plansTabBtn) {
            const tab = plansTabBtn.dataset.plansTab || 'manage';
            document.querySelectorAll('[data-plans-tab]').forEach((b) => {
                const isAct = b.dataset.plansTab === tab;
                b.classList.toggle('active', isAct);
                b.setAttribute('aria-selected', isAct ? 'true' : 'false');
            });
            const managePane = document.getElementById('adm-plans-tab-manage');
            const paymentsPane = document.getElementById('adm-plans-tab-payments');
            if (managePane) managePane.hidden = tab !== 'manage';
            if (paymentsPane) paymentsPane.hidden = tab !== 'payments';
        }
        const subChip = e.target.closest('[data-sub-portal-filter]');
        if (subChip) {
            document.querySelectorAll('[data-sub-portal-filter]').forEach((b) => b.classList.remove('active'));
            subChip.classList.add('active');
            subPortalFilter = subChip.dataset.subPortalFilter || 'ALL';
            renderSubscriptionManager();
        }
    });

    // ==================== OVERVIEW & VERIFICATIONS ====================
    async function loadOverviewMetrics() {
        try {
            const m = await api('/api/admin/overview-metrics');
            const rev = Number(m.totalRevenue || 0);
            const kpiPending = document.getElementById('admin-kpi-pending');
            const kpiApproved = document.getElementById('admin-kpi-approved');
            const kpiRev = document.getElementById('admin-kpi-revenue');
            const kpiComp = document.getElementById('admin-kpi-complaints');
            if (kpiPending) kpiPending.textContent = String(m.pendingVerifications ?? 0);
            if (kpiApproved) kpiApproved.textContent = String(m.approvedPartners ?? 0);
            if (kpiRev) kpiRev.textContent = `₹${rev.toLocaleString('en-IN')}`;
            if (kpiComp) kpiComp.textContent = String(m.openComplaints ?? 0);
        } catch {
            // handled by loadVerifications / auth check
        }
    }

    async function loadVerifications() {
        if (!listEl) return;
        listEl.innerHTML = '<p class="ew-app-meta">Loading verification requests...</p>';
        try {
            cachedVerifications = await api('/api/admin/verifications');
            renderVerifications();
        } catch (err) {
            listEl.innerHTML = `<p class="ew-app-meta">${escapeHtml(err.message)}</p>`;
        }
    }

    function renderVerifications() {
        if (!listEl) return;
        const pendingCount = cachedVerifications.filter((i) => i.verificationStatus === 'PENDING').length;
        const approvedCount = cachedVerifications.filter((i) => i.verificationStatus === 'APPROVED').length;
        const pendingKpi = document.getElementById('admin-kpi-pending');
        const approvedKpi = document.getElementById('admin-kpi-approved');
        const pendingBadge = document.getElementById('pending-verif-badge');
        if (pendingKpi) pendingKpi.textContent = String(pendingCount);
        if (approvedKpi) approvedKpi.textContent = String(approvedCount);
        if (pendingBadge) pendingBadge.textContent = String(pendingCount);

        const filtered = verifFilter === 'ALL'
            ? cachedVerifications
            : cachedVerifications.filter((i) => i.verificationStatus === verifFilter);

        if (!filtered.length) {
            listEl.innerHTML = '<div class="ew-panel"><p>No verification requests match this filter.</p></div>';
            return;
        }

        listEl.innerHTML = '';
        filtered.forEach((item) => {
            const row = document.createElement('div');
            row.className = 'verification-item ew-card-clickable';
            row.innerHTML = `
                <div class="verification-meta">
                    <h3>${escapeHtml(item.organizationName || item.fullName)} <span class="module-tag">${escapeHtml(item.roleDisplayName)}</span></h3>
                    <p>Contact: ${escapeHtml(item.fullName)} (${escapeHtml(item.email)})</p>
                    <p>Document: ${escapeHtml(item.documentType || 'N/A')} &bull; No: ${escapeHtml(item.documentNumber || 'N/A')}</p>
                </div>
                <div class="verification-actions">
                    <span class="status-pill ${escapeHtml(item.verificationStatus)}">${escapeHtml(item.verificationStatus)}</span>
                </div>
            `;
            const actions = row.querySelector('.verification-actions');
            if (item.documentFileName) {
                const docLink = document.createElement('a');
                docLink.className = 'action-btn btn-doc';
                docLink.href = `/api/admin/verifications/${item.id}/document`;
                docLink.target = '_blank';
                docLink.rel = 'noopener';
                docLink.textContent = 'View Document';
                actions.appendChild(docLink);
            }
            if (item.verificationStatus !== 'APPROVED') {
                const approveBtn = document.createElement('button');
                approveBtn.type = 'button';
                approveBtn.className = 'action-btn btn-approve';
                approveBtn.textContent = 'Approve';
                approveBtn.addEventListener('click', () => updateDecision(item.id, 'approve'));
                actions.appendChild(approveBtn);
            }
            if (item.verificationStatus !== 'REJECTED') {
                const rejectBtn = document.createElement('button');
                rejectBtn.type = 'button';
                rejectBtn.className = 'action-btn btn-reject';
                rejectBtn.textContent = 'Reject';
                rejectBtn.addEventListener('click', () => updateDecision(item.id, 'reject'));
                actions.appendChild(rejectBtn);
            }
            row.addEventListener('click', (e) => {
                if (e.target.closest('.verification-actions')) return;
                openVerificationModal(item);
            });
            listEl.appendChild(row);
        });
    }

    async function updateDecision(id, action) {
        try {
            await api(`/api/admin/verifications/${id}/${action}`, { method: 'POST' });
            showToast(`Verification ${action === 'approve' ? 'approved' : 'rejected'}`);
            closeVerificationModal();
            await Promise.all([loadVerifications(), loadUsers(), loadOverviewMetrics()]);
        } catch (err) {
            showToast(err.message);
        }
    }

    const verifModal = document.getElementById('admin-verif-modal');
    const verifModalContent = document.getElementById('admin-verif-modal-content');
    const verifModalCloseBtn = document.getElementById('admin-verif-modal-close');

    function closeVerificationModal() {
        if (verifModal) verifModal.hidden = true;
        if (verifModalContent) verifModalContent.innerHTML = '';
    }

    function openVerificationModal(item) {
        if (!verifModal || !verifModalContent) return;
        const docUrl = item.documentFileName ? `/api/admin/verifications/${encodeURIComponent(item.id)}/document` : '';
        const lower = (item.documentFileName || '').toLowerCase();
        const isImage = /\.(png|jpe?g|webp|gif)$/i.test(lower);
        const isPdf = /\.pdf$/i.test(lower);

        const detailRows = [
            { label: 'Organization / Studio', value: item.organizationName || '—' },
            { label: 'Contact Full Name', value: item.fullName || '—' },
            { label: 'Registered Email', value: item.email || '—' },
            { label: 'Portal / Role', value: item.roleDisplayName || item.role || '—' },
            { label: 'Document Type', value: item.documentType || '—' },
            { label: 'Document Number', value: item.documentNumber || '—' },
            { label: 'Uploaded File', value: item.documentFileName || 'No file uploaded' }
        ];
        if (item.phone) detailRows.push({ label: 'Phone', value: item.phone });
        if (item.city) detailRows.push({ label: 'City', value: item.city });
        if (item.portfolioOrBio) detailRows.push({ label: 'Bio / Notes', value: item.portfolioOrBio });

        let docPreviewHtml = '<p class="ew-app-meta">No verification document uploaded.</p>';
        if (docUrl) {
            if (isImage) {
                docPreviewHtml = `<div class="ew-verif-preview-box"><img src="${escapeHtml(docUrl)}" alt="Verification document" class="ew-verif-preview-img"></div>`;
            } else if (isPdf) {
                docPreviewHtml = `<div class="ew-verif-preview-box"><iframe src="${escapeHtml(docUrl)}" title="Verification PDF" class="ew-verif-preview-pdf"></iframe></div>`;
            } else {
                docPreviewHtml = `<p class="ew-app-meta">Preview unavailable inline. Use Open in New Tab.</p>`;
            }
        }

        verifModalContent.innerHTML = `
            <div class="ew-person-modal-head">
                <div>
                    <h3 id="admin-verif-modal-title">${escapeHtml(item.organizationName || item.fullName)}</h3>
                    <div style="display:flex;gap:8px;margin-top:4px;">
                        <span class="module-tag">${escapeHtml(item.roleDisplayName || item.role)}</span>
                        <span class="status-pill ${escapeHtml(item.verificationStatus)}">${escapeHtml(item.verificationStatus)}</span>
                    </div>
                </div>
            </div>
            <div class="ew-person-modal-body">
                <div class="ew-verif-detail-grid">
                    ${detailRows.map((r) => `<div class="ew-verif-detail-item"><span class="ew-verif-detail-label">${escapeHtml(r.label)}</span><strong>${escapeHtml(r.value)}</strong></div>`).join('')}
                </div>
                <div class="ew-verif-doc-section">
                    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
                        <strong>Verification Document</strong>
                        ${docUrl ? `<a class="ew-btn ew-btn-outline ew-btn-sm" href="${escapeHtml(docUrl)}" target="_blank" rel="noopener">Open in New Tab</a>` : ''}
                    </div>
                    ${docPreviewHtml}
                </div>
            </div>
            <div class="ew-inv-modal-actions">
                ${item.verificationStatus !== 'APPROVED' ? `<button type="button" class="action-btn btn-approve" data-modal-verif="approve">Approve</button>` : ''}
                ${item.verificationStatus !== 'REJECTED' ? `<button type="button" class="action-btn btn-reject" data-modal-verif="reject">Reject</button>` : ''}
                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" id="admin-verif-modal-done">Close</button>
            </div>
        `;
        verifModalContent.querySelectorAll('[data-modal-verif]').forEach((btn) => {
            btn.addEventListener('click', () => updateDecision(item.id, btn.dataset.modalVerif));
        });
        verifModal.hidden = false;
    }

    verifModalCloseBtn?.addEventListener('click', closeVerificationModal);
    verifModal?.addEventListener('click', (e) => {
        if (e.target === verifModal || e.target.id === 'admin-verif-modal-done') closeVerificationModal();
    });

    // ==================== USERS & PARTNERS ====================
    async function loadUsers() {
        try {
            cachedUsers = await api('/api/admin/users');
            renderUsers();
        } catch (err) {
            const container = document.getElementById('admin-users-list');
            if (container) container.innerHTML = `<div class="ew-panel"><p>${escapeHtml(err.message)}</p></div>`;
        }
    }

    function renderUsers() {
        const container = document.getElementById('admin-users-list');
        if (!container) return;
        const query = (document.getElementById('admin-user-search')?.value || '').trim().toLowerCase();
        const roleFilter = document.getElementById('admin-user-role-filter')?.value || 'ALL';

        const filtered = cachedUsers.filter((u) => {
            const matchesRole = roleFilter === 'ALL'
                || (roleFilter === 'PRO_USER' ? (u.role === 'ACTOR' || u.role === 'USER') : u.role === roleFilter);
            const matchesQuery = !query
                || (u.fullName || '').toLowerCase().includes(query)
                || (u.email || '').toLowerCase().includes(query)
                || (u.organizationName || '').toLowerCase().includes(query);
            return matchesRole && matchesQuery;
        });

        if (!filtered.length) {
            container.innerHTML = '<div class="ew-panel"><p>No registered accounts match this filter yet.</p></div>';
            return;
        }

        container.innerHTML = '';
        filtered.forEach((u) => {
            const card = document.createElement('article');
            card.className = 'ew-app-card';
            const display = u.organizationName ? `${u.fullName} (${u.organizationName})` : u.fullName;
            const kycStatus = String(u.verificationStatus || 'PENDING').toUpperCase();
            const statusLabel = !u.active
                ? 'Blocked'
                : (kycStatus === 'PENDING'
                    ? 'Pending Approval'
                    : (kycStatus === 'REJECTED' ? 'Rejected' : 'Approved • Active'));
            const badgeClass = !u.active || kycStatus === 'REJECTED'
                ? 'closed'
                : (kycStatus === 'PENDING' ? 'pending' : 'shortlisted');
            const isProPortal = u.role === 'ACTOR' || u.role === 'INFLUENCER' || u.role === 'USER';
            const docLine = !isProPortal && (u.documentType || u.documentNumber || u.documentFileName)
                ? `<div class="ew-app-meta">Document: ${escapeHtml(u.documentType || 'ID Proof')} • No: ${escapeHtml(u.documentNumber || '—')}</div>`
                : '';
            const docBtn = !isProPortal && u.documentUrl
                ? `<a class="action-btn btn-doc" href="${escapeHtml(u.documentUrl)}" target="_blank" rel="noopener">View Document</a>`
                : '';
            card.innerHTML = `
                <div class="ew-app-info">
                    <h3>${escapeHtml(display)} <span class="module-tag">${escapeHtml((u.role === 'ACTOR' || u.role === 'USER') ? 'Professionals & Users' : (u.roleDisplayName || u.role))}</span></h3>
                    <div class="ew-app-meta">${escapeHtml(u.email)}${u.city ? ' • ' + escapeHtml(u.city) : ''} • KYC: ${escapeHtml(kycStatus)}</div>
                    ${docLine}
                </div>
                <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                    <span class="ew-badge ${badgeClass}">${statusLabel}</span>
                    ${docBtn}
                    ${kycStatus !== 'APPROVED' ? '<button type="button" class="action-btn btn-approve ew-usr-approve">Approve</button>' : ''}
                    ${kycStatus === 'PENDING' ? '<button type="button" class="action-btn btn-reject ew-usr-reject">Reject</button>' : ''}
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm ew-usr-suspend">${u.active ? 'Block' : 'Unblock'}</button>
                    <button type="button" class="ew-btn ew-btn-danger ew-btn-sm ew-usr-delete">Delete</button>
                </div>
            `;
            card.querySelector('.ew-usr-approve')?.addEventListener('click', () => updateDecision(u.id, 'approve'));
            card.querySelector('.ew-usr-reject')?.addEventListener('click', () => updateDecision(u.id, 'reject'));
            card.querySelector('.ew-usr-suspend')?.addEventListener('click', async () => {
                try {
                    const action = u.active ? 'suspend' : 'reactivate';
                    await api(`/api/admin/users/${u.id}/${action}`, { method: 'POST' });
                    showToast(`${u.fullName} ${u.active ? 'blocked' : 'unblocked'}`);
                    await Promise.all([loadUsers(), loadOverviewMetrics()]);
                } catch (err) {
                    showToast(err.message);
                }
            });
            card.querySelector('.ew-usr-delete')?.addEventListener('click', async () => {
                if (!confirm(`Permanently delete ${u.fullName} (${u.email}) and all their account details?`)) return;
                try {
                    await api(`/api/admin/users/${u.id}`, { method: 'DELETE' });
                    showToast(`${u.fullName} deleted`);
                    await Promise.all([loadUsers(), loadOverviewMetrics()]);
                } catch (err) {
                    showToast(err.message);
                }
            });
            container.appendChild(card);
        });
    }

    document.getElementById('admin-user-search')?.addEventListener('input', renderUsers);
    document.getElementById('admin-user-role-filter')?.addEventListener('change', renderUsers);

    // ==================== PLANS & REVENUE & PAYMENTS ====================
    async function loadRevenueAndPayments() {
        try {
            const [analytics, userSubs, payments] = await Promise.all([
                api('/api/admin/subscriptions/analytics'),
                api('/api/admin/subscriptions/users'),
                api('/api/admin/payments')
            ]);
            cachedAnalytics = analytics;
            cachedUserSubscriptions = userSubs;
            cachedPayments = payments;
            renderPayments();
        } catch (err) {
            const tbody = document.getElementById('admin-payments-tbody');
            if (tbody) tbody.innerHTML = `<tr><td colspan="7">${escapeHtml(err.message)}</td></tr>`;
        }
    }

    function renderPayments() {
        const payments = cachedPayments || [];
        const totalRevenue = payments
            .filter((p) => ['PAID', 'SETTLED', 'ACTIVE'].includes(String(p.status || '').toUpperCase()))
            .reduce((sum, p) => sum + Number(p.amount || 0), 0);

        const totalPill = document.getElementById('admin-total-revenue-pill');
        if (totalPill) totalPill.textContent = `₹${totalRevenue.toLocaleString('en-IN')} recorded`;

        const summaryStrip = document.getElementById('admin-revenue-summary');
        if (summaryStrip) {
            const activeSubs = cachedAnalytics?.activeSubscriptions ?? cachedUserSubscriptions.filter((s) => s.status === 'ACTIVE').length;
            const paidActiveSubs = cachedAnalytics?.paidActiveSubscriptions ?? 0;
            const pendingCount = payments.filter((p) => String(p.status || '').toUpperCase() === 'PENDING').length;
            summaryStrip.innerHTML = `
                <div class="ew-inv-stat"><div class="ew-inv-stat-val">₹${totalRevenue.toLocaleString('en-IN')}</div><div class="ew-inv-stat-label">Total Recorded Revenue</div></div>
                <div class="ew-inv-stat"><div class="ew-inv-stat-val">${paidActiveSubs} / ${activeSubs}</div><div class="ew-inv-stat-label">Paid / Active Subscriptions</div></div>
                <div class="ew-inv-stat"><div class="ew-inv-stat-val">${payments.length}</div><div class="ew-inv-stat-label">Payment &amp; Invoice Records</div></div>
                <div class="ew-inv-stat"><div class="ew-inv-stat-val">${pendingCount}</div><div class="ew-inv-stat-label">Pending Payments</div></div>
            `;
        }

        const portalRevGrid = document.getElementById('admin-portal-revenue-grid');
        if (portalRevGrid) {
            const byPortal = cachedAnalytics?.revenueByDashboard || {};
            const mergedByPortal = {};
            Object.entries(byPortal).forEach(([name, amt]) => {
                const lower = String(name || '').toLowerCase();
                if (lower === 'admin') return;
                const displayPortal = (lower.includes('users & audience') || lower.includes('professionals (actors)') || lower === 'users')
                    ? 'Professionals'
                    : name;
                mergedByPortal[displayPortal] = (mergedByPortal[displayPortal] || 0) + Number(amt || 0);
            });
            const portalEntries = Object.entries(mergedByPortal);
            const activePortalsLabel = document.getElementById('admin-active-portals-count');
            if (activePortalsLabel) activePortalsLabel.textContent = `${portalEntries.length || 0} Active Portals (Excl. Admin)`;
            portalRevGrid.innerHTML = portalEntries.length
                ? portalEntries.map(([portalName, amt]) => `
                    <article class="ew-plan-card">
                        <h3>${escapeHtml(portalName)}</h3>
                        <div class="ew-plan-price">₹${Number(amt || 0).toLocaleString('en-IN')} <span>subscription revenue</span></div>
                    </article>
                `).join('')
                : '<div class="ew-panel"><p>No subscription revenue recorded across portals yet.</p></div>';
        }

        const query = (document.getElementById('admin-payment-search')?.value || '').trim().toLowerCase();
        const portalFilter = document.getElementById('admin-payment-portal-filter')?.value || 'ALL';
        const planFilter = document.getElementById('admin-payment-plan-filter')?.value || 'ALL';
        const statusFilter = document.getElementById('admin-payment-status-filter')?.value || 'ALL';

        const filtered = payments.filter((p) => {
            const portalLower = String(p.portal || '').toLowerCase();
            const mPortal = portalFilter === 'ALL'
                || (portalFilter === 'Professionals'
                    ? (portalLower.includes('professional') || portalLower.includes('actor') || portalLower.includes('user'))
                    : portalLower.includes(portalFilter.toLowerCase()));
            const mPlan = planFilter === 'ALL' || String(p.plan || '').toLowerCase().includes(planFilter.toLowerCase()) || String(p.planTier || '').toLowerCase().includes(planFilter.toLowerCase());
            const mStatus = statusFilter === 'ALL' || String(p.status || '').toLowerCase() === statusFilter.toLowerCase();
            const mQuery = !query || String(p.subscriberName || '').toLowerCase().includes(query)
                || String(p.email || '').toLowerCase().includes(query)
                || String(p.invoice || '').toLowerCase().includes(query);
            return mPortal && mPlan && mStatus && mQuery;
        });

        const countLabel = document.getElementById('admin-payments-count');
        if (countLabel) countLabel.textContent = `Showing ${filtered.length} of ${payments.length} transactions`;

        const tbody = document.getElementById('admin-payments-tbody');
        if (!tbody) return;
        if (!filtered.length) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;padding:24px;">No payment records match the current filter.</td></tr>';
            return;
        }
        tbody.innerHTML = filtered.map((p) => `
            <tr>
                <td><strong>${escapeHtml(p.subscriberName)}</strong><div class="ew-app-meta">${escapeHtml(p.email || '—')}</div></td>
                <td><span class="module-tag">${escapeHtml((String(p.portal || '').toLowerCase().includes('users & audience') || String(p.portal || '').toLowerCase().includes('professionals (actors)') || String(p.portal || '').toLowerCase() === 'users') ? 'Professionals' : p.portal)}</span></td>
                <td>${escapeHtml(p.plan)}</td>
                <td><strong>₹${Number(p.amount || 0).toLocaleString('en-IN')}</strong><div class="ew-app-meta">${escapeHtml(p.method || '—')}</div></td>
                <td>${escapeHtml(p.date || '—')}<div class="ew-app-meta">${escapeHtml(p.invoice || '—')}</div></td>
                <td><span class="ew-badge shortlisted">${escapeHtml(p.status)}</span></td>
                <td><button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-adm-dl-inv="${escapeHtml(p.invoice || p.id || '')}" data-adm-idx="${filtered.indexOf(p)}">⬇ Invoice</button></td>
            </tr>
        `).join('');
        tbody.querySelectorAll('[data-adm-dl-inv]').forEach((btn) => {
            btn.addEventListener('click', () => {
                const p = filtered[Number(btn.dataset.admIdx)];
                if (!p || !window.EWInvoicePdf) return;
                window.EWInvoicePdf.download({
                    invoiceNumber: p.invoice || `INV-${p.id || 'ADM'}`,
                    planName: `${p.portal || 'Portal'} — ${p.plan || 'Payment'}`,
                    billingCycle: p.method || 'ONLINE',
                    amountPaid: Number(p.amount || 0),
                    totalPaid: Number(p.amount || 0),
                    status: p.status || 'PAID',
                    createdAt: p.date || new Date().toISOString().slice(0, 10),
                    customerName: p.subscriberName || 'Subscriber',
                    customerEmail: p.email || '',
                    customerRole: p.portal || ''
                });
            });
        });
    }

    ['admin-payment-search', 'admin-payment-portal-filter', 'admin-payment-plan-filter', 'admin-payment-status-filter'].forEach((id) => {
        const el = document.getElementById(id);
        el?.addEventListener(el.tagName === 'SELECT' ? 'change' : 'input', renderPayments);
    });

    // ==================== MANAGE SUBSCRIPTIONS (DB-BACKED) ====================
    async function loadPlansCatalog() {
        try {
            cachedPlans = await api('/api/admin/subscriptions/plans', { cache: 'no-store' });
            renderSubscriptionManager();
        } catch (err) {
            const grid = document.getElementById('admin-subscriptions-grid');
            if (grid) grid.innerHTML = `<div class="ew-panel"><p>${escapeHtml(err.message)}</p></div>`;
        }
    }

    function mapPortalChipToRole(chip) {
        return {
            Users: 'USER',
            Professionals: 'ACTOR',
            Influencers: 'INFLUENCER',
            Casting: 'CASTING',
            'Production Houses': 'PRODUCTION_HOUSE',
            'Production House': 'PRODUCTION_HOUSE',
            Brands: 'BRAND',
            Events: 'EVENT_MANAGEMENT',
            Vendors: 'VENDOR',
            Investors: 'INVESTOR'
        }[chip] || chip;
    }

    function renderSubscriptionManager() {
        const grid = document.getElementById('admin-subscriptions-grid');
        if (!grid) return;
        const targetRole = subPortalFilter === 'ALL' ? 'ALL' : mapPortalChipToRole(subPortalFilter);
        const allowedTiersByRole = {
            ACTOR: ['FREE', 'PREMIUM', 'PRO'],
            VENDOR: ['FREE', 'PREMIUM', 'PRO'],
            CASTING: ['FREE', 'PREMIUM', 'PRO'],
            PRODUCTION_HOUSE: ['BASIC', 'PREMIUM', 'PRO'],
            EVENT_MANAGEMENT: ['FREE', 'PREMIUM', 'PRO'],
            BRAND: ['BRAND_STARTER', 'BRAND_GROWTH', 'BRAND_AGENCY'],
            INVESTOR: ['FREE', 'PRO', 'ENTERPRISE']
        };
        const displayTierLabel = (role, tier) => {
            const t = String(tier || '').toUpperCase();
            if (role === 'BRAND') {
                return { BRAND_STARTER: 'Basic', BRAND_GROWTH: 'Premium', BRAND_AGENCY: 'Pro' }[t] || tier;
            }
            if (role === 'INVESTOR') {
                return { FREE: 'Basic', PRO: 'Premium', ENTERPRISE: 'Pro' }[t] || tier;
            }
            return { FREE: 'Basic', BASIC: 'Basic', PREMIUM: 'Premium', PRO: 'Pro' }[t] || tier;
        };
        const isHiddenPlan = (p) => {
            if (p.dashboardRole === 'ADMIN' || p.dashboardRole === 'USER' || p.dashboardRole === 'INFLUENCER') return true;
            const allowed = allowedTiersByRole[p.dashboardRole];
            if (allowed) {
                return !allowed.includes(String(p.tier || '').toUpperCase());
            }
            return false;
        };
        let list = targetRole === 'ALL'
            ? cachedPlans.filter((p) => !isHiddenPlan(p))
            : (subPortalFilter === 'Professionals'
                ? cachedPlans.filter((p) => p.dashboardRole === 'ACTOR')
                : cachedPlans.filter((p) => p.dashboardRole === targetRole && !isHiddenPlan(p)));
        if (targetRole === 'INFLUENCER' && !list.length) {
            list = cachedPlans.filter((p) => p.dashboardRole === 'ACTOR');
        }

        if (!list.length) {
            grid.innerHTML = '<div class="ew-panel"><p>No subscription plans found for this portal.</p></div>';
            return;
        }

        const formatLimit = (v) => {
            if (v === null || v === undefined || v === '') return '—';
            const n = Number(v);
            if (!Number.isFinite(n)) return '—';
            if (n < 0 || n >= 999999) return 'Unlimited';
            return n === 0 ? 'Locked (0)' : String(n);
        };
        const quotaLabelByRole = (role) => ({
            ACTOR: 'Videos',
            INFLUENCER: 'Videos',
            BRAND: 'Active Campaigns',
            EVENT_MANAGEMENT: 'Active Events',
            VENDOR: 'Listings',
            CASTING: 'Audition Posts',
            PRODUCTION_HOUSE: 'Movie Projects',
            INVESTOR: 'Requests/mo'
        }[role] || 'Limit');

        grid.innerHTML = '';
        list.forEach((p) => {
            const card = document.createElement('article');
            card.className = `ew-plan-card${p.active ? '' : ' paused'}`;
            const feats = (p.features || []).map((f) => `<li>${escapeHtml(f)}</li>`).join('');
            const extraLimits = [];
            if (p.dashboardRole === 'ACTOR' || p.dashboardRole === 'INFLUENCER') {
                extraLimits.push(`Projects: ${formatLimit(p.projectApplicationsLimit)}`);
                extraLimits.push(`Promos: ${formatLimit(p.promotionsLimit)}`);
                extraLimits.push(`Wishlist: ${formatLimit(p.wishlistLimit)}`);
                extraLimits.push(`AI Practice: ${formatLimit(p.aiPracticeLimit)}`);
            } else if (p.dashboardRole === 'EVENT_MANAGEMENT') {
                if (p.wishlistLimit !== null && p.wishlistLimit !== undefined) extraLimits.push(`Wishlist: ${formatLimit(p.wishlistLimit)}`);
                if (p.aiPracticeLimit !== null && p.aiPracticeLimit !== undefined) extraLimits.push(`AI Match: ${formatLimit(p.aiPracticeLimit)}`);
            }
            const extraHtml = extraLimits.length ? `<div class="ew-app-meta" style="margin-top:-4px;margin-bottom:8px;">${extraLimits.join(' &bull; ')}</div>` : '';
            const fmtMoney = (n) => '₹' + Number(n || 0).toLocaleString('en-IN', { maximumFractionDigits: 2 });
            const mPrice = Number(p.monthlyPrice || 0);
            const qPrice = Number(p.quarterlyPrice ?? (mPrice * 3 * 0.95));
            const hPrice = Number(p.halfYearlyPrice ?? (mPrice * 6 * 0.90));
            const yPrice = Number(p.annualPrice ?? (mPrice * 12 * 0.80));
            const renewalLabel = String(p.renewalRule || 'MANUAL').toUpperCase() === 'AUTO' ? 'Auto-Renew' : 'Manual Renewal';
            card.innerHTML = `
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                    <span class="module-tag">${escapeHtml(p.dashboardRole === 'ACTOR' ? 'Professionals' : (p.dashboardName || p.dashboardRole))}</span>
                    <div style="display:flex;gap:5px;align-items:center;">
                        <span class="ew-badge" style="font-size:0.68rem;">${escapeHtml(renewalLabel)}</span>
                        <span class="ew-badge ${p.active ? 'shortlisted' : 'closed'}">${p.active ? 'Active' : 'Paused'}</span>
                    </div>
                </div>
                <h3>${escapeHtml(p.planName)} <small style="font-size:0.75rem;color:#6b7280;">(${escapeHtml(displayTierLabel(p.dashboardRole, p.tier))})</small></h3>
                <div class="ew-plan-price">${fmtMoney(mPrice)} <span>/ month</span></div>
                <div class="ew-app-meta" style="display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:6px;margin:2px 0 8px;padding:7px 8px;border-radius:8px;background:rgba(127,29,29,0.06);font-size:0.74rem;line-height:1.3;">
                    <div><span style="display:block;color:#6b7280;font-weight:600;">3 Months</span><strong>${fmtMoney(qPrice)}</strong></div>
                    <div><span style="display:block;color:#6b7280;font-weight:600;">6 Months</span><strong>${fmtMoney(hPrice)}</strong></div>
                    <div><span style="display:block;color:#6b7280;font-weight:600;">12 Months</span><strong>${fmtMoney(yPrice)}</strong></div>
                </div>
                <div class="ew-app-meta" style="margin-bottom:8px;">${quotaLabelByRole(p.dashboardRole)}: ${formatLimit(p.usageLimit)} &bull; Team Seats: ${formatLimit(p.teamAccountsLimit)}</div>
                ${extraHtml}
                <ul class="ew-plan-features">${feats}</ul>
                <div style="display:flex;gap:8px;margin-top:auto;">
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm edit-plan-btn">Edit</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm toggle-plan-btn">${p.active ? 'Pause' : 'Activate'}</button>
                </div>
            `;
            card.querySelector('.edit-plan-btn').addEventListener('click', () => openPlanModal(p));
            card.querySelector('.toggle-plan-btn').addEventListener('click', async () => {
                try {
                    await api(`/api/admin/subscriptions/plans/${p.id}/toggle`, { method: 'PATCH' });
                    showToast('Subscription plan status updated');
                    await loadPlansCatalog();
                } catch (err) {
                    showToast(err.message);
                }
            });
            grid.appendChild(card);
        });
    }

    const planModal = document.getElementById('admin-plan-modal');
    const planForm = document.getElementById('admin-plan-form');

    function syncPlanModalFieldsForRole(role) {
        const isPro = role === 'ACTOR' || role === 'INFLUENCER';
        const isEvent = role === 'EVENT_MANAGEMENT';
        const qLabel = document.getElementById('sub-plan-quota-label');
        if (qLabel) {
            qLabel.textContent = {
                ACTOR: 'Portfolio Video Limit',
                INFLUENCER: 'Portfolio Video Limit',
                BRAND: 'Active Campaigns Limit',
                EVENT_MANAGEMENT: 'Active Events Limit',
                VENDOR: 'Venue Listings Limit',
                CASTING: 'Active Audition Posts Limit',
                INVESTOR: 'Monthly Requests Limit'
            }[role] || 'Usage Limit';
        }
        const projectWrap = document.getElementById('sub-plan-project-wrap');
        const promoWrap = document.getElementById('sub-plan-promo-wrap');
        const wishWrap = document.getElementById('sub-plan-wishlist-wrap');
        const aiWrap = document.getElementById('sub-plan-ai-wrap');
        const aiLabel = document.getElementById('sub-plan-ai-label');
        if (projectWrap) projectWrap.hidden = !isPro;
        if (promoWrap) promoWrap.hidden = !isPro;
        if (wishWrap) wishWrap.hidden = !(isPro || isEvent);
        if (aiWrap) aiWrap.hidden = !(isPro || isEvent);
        if (aiLabel) aiLabel.textContent = isEvent ? 'AI Matching Limit / mo' : 'AI Practice Limit / mo';
    }

    document.getElementById('sub-plan-portal')?.addEventListener('change', (e) => {
        syncPlanModalFieldsForRole(e.target.value);
    });

    function normalizeLimitInput(val, fallback) {
        if (val === null || val === undefined || val === '') return fallback;
        const n = Number(val);
        if (!Number.isFinite(n)) return fallback;
        return n >= 999999 ? -1 : n;
    }

    function syncFeatureLinesFromLimits() {
        const ta = document.getElementById('sub-plan-features');
        const role = document.getElementById('sub-plan-portal')?.value || '';
        if (!ta || !ta.value.trim()) return;
        const num = (id) => {
            const raw = document.getElementById(id)?.value;
            if (raw === undefined || raw === null || raw === '') return null;
            const n = Number(raw);
            return Number.isFinite(n) ? n : null;
        };
        const u = num('sub-plan-quota');
        const t = num('sub-plan-badge');
        const proj = num('sub-plan-project-limit');
        const promo = num('sub-plan-promo-limit');
        const wish = num('sub-plan-wishlist-limit');
        const ai = num('sub-plan-ai-limit');
        const lines = ta.value.split('\n').map((orig) => {
            const line = orig.trim();
            if (!line) return line;
            const low = line.toLowerCase();
            if (role === 'ACTOR' || role === 'INFLUENCER') {
                if (u !== null && low.includes('portfolio video upload')) return `${u < 0 ? 'Unlimited' : u} Portfolio Video Uploads`;
                if (proj !== null && low.includes('project application')) return proj < 0 ? 'Unlimited Project Applications' : `${proj} Project Applications / mo`;
                if (promo !== null && low.includes('promotion') && !low.includes('listing')) return promo < 0 ? 'Unlimited Promotions' : `${promo} Promotions / mo`;
                if (wish !== null && low.includes('wishlist item')) return `${wish < 0 ? 'Unlimited' : wish} Wishlist Items`;
                if (ai !== null && low.includes('ai audition practice')) return ai < 0 ? 'AI Audition Practice (Unlimited)' : `AI Audition Practice (${ai}/mo)`;
            } else if (role === 'VENDOR') {
                if (u !== null && /^\s*(unlimited|\d+)\s+listings?\s*$/i.test(line)) return `${u < 0 ? 'Unlimited' : u} ${u === 1 ? 'Listing' : 'Listings'}`;
                if (t !== null && low.includes('team account')) return `${t < 0 ? 'Unlimited' : t} ${t === 1 ? 'Team Account' : 'Team Accounts'}`;
            } else if (role === 'CASTING') {
                if (u !== null && low.includes('active audition post')) return `${u < 0 ? 'Unlimited' : u} ${u === 1 ? 'Active Audition Post' : 'Active Audition Posts'}`;
                if (t !== null && low.includes('team account')) return `${t < 0 ? 'Unlimited' : t} ${t === 1 ? 'Team Account' : 'Team Accounts'}`;
            } else if (role === 'EVENT_MANAGEMENT') {
                if (u !== null && low.includes('active event')) return `${u < 0 ? 'Unlimited' : u} ${u === 1 ? 'Active Event' : 'Active Events'}`;
                if (ai !== null && low.includes('ai professional matching')) return ai < 0 ? 'AI Professional Matching (Unlimited)' : `AI Professional Matching (${ai}/mo)`;
                if (t !== null && low.includes('team account')) return `${t < 0 ? 'Unlimited' : t} ${t === 1 ? 'Team Account' : 'Team Accounts'}`;
            } else if (role === 'BRAND') {
                if (u !== null && low.includes('campaign') && (low.includes('/mo') || low.includes('unlimited campaign') || low.includes('month'))) {
                    const suffix = line.includes('(') ? (' ' + line.slice(line.indexOf('('))) : '';
                    return (u < 0 || u >= 999999) ? 'Unlimited campaigns' : `${u} campaigns/mo${suffix}`;
                }
                if (t !== null && low.includes('team seat')) return `${t < 0 ? 'Unlimited' : t} ${t === 1 ? 'Team Seat' : 'Team Seats'}`;
            } else if (role === 'INVESTOR') {
                if (u !== null && (low.includes('outgoing request') || low.includes('outgoing funding request'))) {
                    return (u < 0 || u >= 999999) ? 'Unlimited Outgoing Funding Requests' : `Max ${u} Outgoing Requests/Month`;
                }
                if (t !== null && low.includes('team access')) {
                    return (t < 0 || t >= 999999) ? 'Multi-Member Team Access (Unlimited Seats)' : `Multi-Member Team Access (${t} Seats)`;
                }
            }
            return line;
        });
        ta.value = lines.join('\n');
    }
    ['sub-plan-quota', 'sub-plan-badge', 'sub-plan-project-limit', 'sub-plan-promo-limit', 'sub-plan-wishlist-limit', 'sub-plan-ai-limit'].forEach((id) => {
        document.getElementById(id)?.addEventListener('input', syncFeatureLinesFromLimits);
    });

    function updatePlanCyclePreview() {
        const preview = document.getElementById('sub-plan-cycle-preview');
        if (!preview) return;
        const m = Number(document.getElementById('sub-plan-price')?.value || 0);
        const fmt = (n) => '₹' + Number(n || 0).toLocaleString('en-IN', { maximumFractionDigits: 2 });
        preview.textContent = `Renewal Pricing — 3 Months (5% off): ${fmt(m * 3 * 0.95)}  •  6 Months (10% off): ${fmt(m * 6 * 0.90)}  •  12 Months (20% off): ${fmt(m * 12 * 0.80)}`;
    }
    document.getElementById('sub-plan-price')?.addEventListener('input', updatePlanCyclePreview);

    function openPlanModal(plan = null) {
        if (!planModal) return;
        const role = (!plan || plan.dashboardRole === 'USER') ? 'ACTOR' : (plan.dashboardRole || 'ACTOR');
        document.getElementById('sub-plan-id').value = plan ? String(plan.id) : '';
        document.getElementById('admin-plan-modal-title').textContent = plan ? `Edit ${plan.planName}` : 'Add Subscription Plan';
        document.getElementById('sub-plan-portal').value = role;
        document.getElementById('sub-plan-name').value = plan?.planName || '';
        document.getElementById('sub-plan-price').value = plan?.monthlyPrice ?? '';
        const renewalEl = document.getElementById('sub-plan-renewal');
        if (renewalEl) renewalEl.value = String(plan?.renewalRule || 'MANUAL').toUpperCase();
        updatePlanCyclePreview();
        const tierSel = document.getElementById('sub-plan-cycle');
        const tierVal = plan?.tier || 'PREMIUM';
        if (tierSel && ![...tierSel.options].some((o) => o.value === tierVal)) {
            const opt = document.createElement('option');
            opt.value = tierVal;
            opt.textContent = tierVal;
            tierSel.appendChild(opt);
        }
        if (tierSel) tierSel.value = tierVal;
        document.getElementById('sub-plan-status').value = plan && !plan.active ? 'Paused' : 'Active';
        document.getElementById('sub-plan-badge').value = normalizeLimitInput(plan?.teamAccountsLimit, 1);
        document.getElementById('sub-plan-quota').value = normalizeLimitInput(plan?.usageLimit, 5);
        const projEl = document.getElementById('sub-plan-project-limit');
        const promoEl = document.getElementById('sub-plan-promo-limit');
        const wishEl = document.getElementById('sub-plan-wishlist-limit');
        const aiEl = document.getElementById('sub-plan-ai-limit');
        if (projEl) projEl.value = plan?.projectApplicationsLimit ?? '';
        if (promoEl) promoEl.value = plan?.promotionsLimit ?? '';
        if (wishEl) wishEl.value = plan?.wishlistLimit ?? '';
        if (aiEl) aiEl.value = plan?.aiPracticeLimit ?? '';
        document.getElementById('sub-plan-features').value = (plan?.features || []).join('\n');
        syncPlanModalFieldsForRole(role);
        planModal.hidden = false;
    }

    function closePlanModal() {
        if (planModal) planModal.hidden = true;
    }

    document.getElementById('admin-add-plan-btn')?.addEventListener('click', () => openPlanModal(null));
    document.getElementById('admin-reset-plans-btn')?.addEventListener('click', () => {
        loadPlansCatalog().then(() => showToast('Plan catalog refreshed from database'));
    });
    document.getElementById('admin-plan-modal-close')?.addEventListener('click', closePlanModal);
    document.getElementById('admin-plan-cancel')?.addEventListener('click', closePlanModal);
    planModal?.addEventListener('click', (e) => { if (e.target === planModal) closePlanModal(); });

    planForm?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const id = document.getElementById('sub-plan-id').value;
        const role = document.getElementById('sub-plan-portal').value;
        const rawBadge = document.getElementById('sub-plan-badge').value;
        const rawQuota = document.getElementById('sub-plan-quota').value;
        const payload = {
            dashboardRole: role,
            planName: document.getElementById('sub-plan-name').value.trim(),
            monthlyPrice: Number(document.getElementById('sub-plan-price').value || 0),
            tier: document.getElementById('sub-plan-cycle').value,
            renewalRule: document.getElementById('sub-plan-renewal')?.value || 'MANUAL',
            active: document.getElementById('sub-plan-status').value !== 'Paused',
            teamAccountsLimit: rawBadge === '' ? 1 : Number(rawBadge),
            usageLimit: rawQuota === '' ? 5 : Number(rawQuota),
            featuresSummary: document.getElementById('sub-plan-features').value
                .split('\n')
                .map((s) => s.trim())
                .filter(Boolean)
                .join('|')
        };
        const isPro = role === 'ACTOR' || role === 'INFLUENCER';
        const isEvent = role === 'EVENT_MANAGEMENT';
        if (isPro) {
            const pVal = document.getElementById('sub-plan-project-limit')?.value;
            const prVal = document.getElementById('sub-plan-promo-limit')?.value;
            if (pVal !== undefined && pVal !== '') payload.projectApplicationsLimit = Number(pVal);
            if (prVal !== undefined && prVal !== '') payload.promotionsLimit = Number(prVal);
        }
        if (isPro || isEvent) {
            const wVal = document.getElementById('sub-plan-wishlist-limit')?.value;
            const aVal = document.getElementById('sub-plan-ai-limit')?.value;
            if (wVal !== undefined && wVal !== '') payload.wishlistLimit = Number(wVal);
            if (aVal !== undefined && aVal !== '') payload.aiPracticeLimit = Number(aVal);
        }
        try {
            await api(id ? `/api/admin/subscriptions/plans/${id}` : '/api/admin/subscriptions/plans', {
                method: id ? 'PUT' : 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            });
            closePlanModal();
            showToast('Subscription plan saved');
            await loadPlansCatalog();
        } catch (err) {
            showToast(err.message);
        }
    });

    // ==================== CONTACT ENQUIRIES & COMPLAINTS ====================
    function updateComplaintsBadge() {
        const openTickets = cachedComplaints.filter((t) => String(t.status || '').toUpperCase() !== 'RESOLVED').length;
        const newEnquiries = cachedContactEnquiries.filter((e) => String(e.status || '').toUpperCase() !== 'RESOLVED').length;
        const totalOpen = openTickets + newEnquiries;
        const kpi = document.getElementById('admin-kpi-complaints');
        const badge = document.getElementById('admin-complaints-badge');
        if (kpi) kpi.textContent = String(totalOpen);
        if (badge) badge.textContent = String(totalOpen);
    }

    async function loadContactEnquiries() {
        try {
            cachedContactEnquiries = await api('/api/admin/contact-enquiries');
            renderContactEnquiries();
        } catch (err) {
            const c = document.getElementById('admin-contact-enquiries-list');
            if (c) c.innerHTML = `<p class="ew-app-meta">${escapeHtml(err.message)}</p>`;
        }
    }

    function renderContactEnquiries() {
        const container = document.getElementById('admin-contact-enquiries-list');
        updateComplaintsBadge();
        if (!container) return;
        if (!cachedContactEnquiries.length) {
            container.innerHTML = '<p class="ew-app-meta">No Contact Us enquiries received yet.</p>';
            return;
        }
        container.innerHTML = '';
        cachedContactEnquiries.forEach((enq) => {
            const isResolved = String(enq.status || '').toUpperCase() === 'RESOLVED';
            const card = document.createElement('article');
            card.className = 'ew-app-card';
            card.innerHTML = `
                <div class="ew-app-info">
                    <h3>${escapeHtml(enq.name)} <span class="module-tag">Contact Enquiry</span></h3>
                    <div class="ew-app-meta"><a href="mailto:${escapeHtml(enq.email)}">${escapeHtml(enq.email)}</a> • ${escapeHtml((enq.createdAt || '').slice(0, 16).replace('T', ' '))}</div>
                    <p class="ew-app-note">${escapeHtml(enq.message)}</p>
                    ${enq.adminNotes ? `<div class="ew-app-meta">Admin Note: ${escapeHtml(enq.adminNotes)}</div>` : ''}
                </div>
                <div style="display:flex;align-items:center;gap:10px;">
                    <span class="ew-badge ${isResolved ? 'shortlisted' : 'audition'}">${escapeHtml(enq.status)}</span>
                    ${isResolved ? '' : '<button type="button" class="ew-btn ew-btn-primary ew-btn-sm">Mark Resolved</button>'}
                </div>
            `;
            const btn = card.querySelector('button');
            btn?.addEventListener('click', async () => {
                try {
                    await api(`/api/admin/contact-enquiries/${enq.id}/resolve`, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ notes: 'Reviewed by Super Admin' })
                    });
                    showToast('Contact enquiry marked resolved');
                    await loadContactEnquiries();
                } catch (err) {
                    showToast(err.message);
                }
            });
            container.appendChild(card);
        });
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

    async function loadComplaints() {
        try {
            cachedComplaints = await api('/api/admin/support-tickets');
            renderComplaints();
        } catch (err) {
            const c = document.getElementById('admin-complaints-list');
            if (c) c.innerHTML = `<div class="ew-panel"><p>${escapeHtml(err.message)}</p></div>`;
        }
    }

    function renderComplaints() {
        const container = document.getElementById('admin-complaints-list');
        updateComplaintsBadge();
        if (!container) return;

        if (!cachedComplaints.length) {
            container.innerHTML = '<div class="ew-panel"><p>No support tickets or complaints raised yet.</p></div>';
            return;
        }

        container.innerHTML = '';
        cachedComplaints.forEach((t) => {
            const isResolved = String(t.status || '').toUpperCase() === 'RESOLVED';
            const card = document.createElement('article');
            card.className = 'ew-app-card';
            card.style.cursor = 'pointer';
            card.setAttribute('role', 'button');
            card.tabIndex = 0;
            card.innerHTML = `
                <div class="ew-app-info">
                    <h3>${escapeHtml(t.subject)} <span class="module-tag">${escapeHtml(t.userRole || 'User')}</span></h3>
                    <div class="ew-app-meta">${escapeHtml(t.ticketCode || ('TKT-' + t.id))} • ${escapeHtml(t.category || 'GENERAL')} • ${escapeHtml(t.priority || 'MEDIUM')} • From ${escapeHtml(t.userName)} • ${escapeHtml((t.createdAt || '').slice(0, 16))}</div>
                    ${t.description ? `<p class="ew-app-note">${escapeHtml(t.description)}</p>` : ''}
                    ${t.adminResponse ? `<div class="ew-app-meta">Resolution: ${escapeHtml(t.adminResponse)}</div>` : ''}
                </div>
                <div style="display:flex;align-items:center;gap:10px;">
                    <span class="ew-badge ${isResolved ? 'shortlisted' : 'audition'}">${escapeHtml(t.status)}</span>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm admin-tkt-view-btn">View Details</button>
                    ${isResolved ? '' : '<button type="button" class="ew-btn ew-btn-primary ew-btn-sm admin-tkt-res-btn">Resolve</button>'}
                </div>
            `;
            const openModal = () => openSupportTicketPopout(t.id, {
                isAdmin: true,
                onUpdated: () => Promise.all([loadComplaints(), loadOverviewMetrics()])
            }).catch((err) => showToast(err.message));
            card.querySelector('.admin-tkt-view-btn')?.addEventListener('click', (e) => {
                e.stopPropagation();
                openModal();
            });
            const btn = card.querySelector('.admin-tkt-res-btn');
            btn?.addEventListener('click', async (e) => {
                e.stopPropagation();
                try {
                    await api(`/api/admin/support-tickets/${t.id}/resolve`, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ response: 'Reviewed and resolved by Super Admin.' })
                    });
                    showToast('Support ticket marked resolved');
                    await Promise.all([loadComplaints(), loadOverviewMetrics()]);
                    window.EWTicketModal?.refreshIfOpen?.(t.id);
                } catch (err) {
                    showToast(err.message);
                }
            });
            card.addEventListener('click', (e) => {
                if (e.target.closest('.admin-tkt-res-btn')) return;
                openModal();
            });
            card.addEventListener('keydown', (e) => {
                if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault();
                    openModal();
                }
            });
            container.appendChild(card);
        });
    }

    window.addEventListener('ew:ticket-updated', () => {
        loadComplaints();
        loadOverviewMetrics();
    });

    setInterval(() => {
        if (document.visibilityState === 'visible' && document.querySelector('[data-view-panel="complaints"].active')) {
            loadComplaints();
            window.EWTicketModal?.refreshIfOpen?.();
        }
    }, 15000);

    // ==================== ANNOUNCEMENTS ====================
    async function loadAnnouncements() {
        try {
            cachedAnnouncements = await api('/api/admin/announcements');
            renderBroadcasts();
        } catch (err) {
            const c = document.getElementById('admin-broadcast-history');
            if (c) c.innerHTML = `<div class="ew-panel"><p>${escapeHtml(err.message)}</p></div>`;
        }
    }

    function renderBroadcasts() {
        const container = document.getElementById('admin-broadcast-history');
        if (!container) return;
        if (!cachedAnnouncements.length) {
            container.innerHTML = '<div class="ew-panel"><p>No announcements published yet.</p></div>';
            return;
        }
        container.innerHTML = '';
        cachedAnnouncements.forEach((b) => {
            const card = document.createElement('article');
            card.className = 'ew-app-card';
            card.innerHTML = `
                <div class="ew-app-info">
                    <h3>${escapeHtml(b.title)} <span class="module-tag">${escapeHtml(b.audience)}</span></h3>
                    <div class="ew-app-meta">${escapeHtml((b.createdAt || '').replace('T', ' ').slice(0, 16))}</div>
                    <p class="ew-app-note">${escapeHtml(b.message)}</p>
                </div>
                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm">Delete</button>
            `;
            card.querySelector('button').addEventListener('click', async () => {
                try {
                    await api(`/api/admin/announcements/${b.id}`, { method: 'DELETE' });
                    showToast('Announcement deleted');
                    await loadAnnouncements();
                } catch (err) {
                    showToast(err.message);
                }
            });
            container.appendChild(card);
        });
    }

    document.getElementById('admin-broadcast-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const title = document.getElementById('broadcast-title').value.trim();
        const message = document.getElementById('broadcast-message').value.trim();
        const audience = document.getElementById('broadcast-audience').value;
        try {
            await api('/api/admin/announcements', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ title, targetRole: audience, audience, message })
            });
            e.target.reset();
            showToast('Announcement published to target portal');
            await loadAnnouncements();
        } catch (err) {
            showToast(err.message);
        }
    });

    // ==================== SETTINGS & SECURITY ====================
    async function loadSettings() {
        try {
            cachedSettings = await api('/api/admin/settings');
            const emailEl = document.getElementById('cfg-email-dispatch');
            const maintEl = document.getElementById('cfg-maintenance');
            if (emailEl) emailEl.checked = Boolean(cachedSettings.emailDispatchEnabled);
            if (maintEl) maintEl.checked = Boolean(cachedSettings.maintenanceBanner);
        } catch {
            // ignore settings load error
        }
    }

    ['cfg-email-dispatch', 'cfg-maintenance'].forEach((id) => {
        document.getElementById(id)?.addEventListener('change', async () => {
            const payload = {
                docGateEnabled: Boolean(cachedSettings?.docGateEnabled ?? true),
                emailDispatchEnabled: Boolean(document.getElementById('cfg-email-dispatch')?.checked),
                maintenanceBanner: Boolean(document.getElementById('cfg-maintenance')?.checked)
            };
            try {
                cachedSettings = await api('/api/admin/settings', {
                    method: 'PUT',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify(payload)
                });
                showToast('Platform settings saved');
            } catch (err) {
                showToast(err.message);
            }
        });
    });

    refreshBtn?.addEventListener('click', () => {
        loadAllAdminData().then(() => showToast('Admin console refreshed'));
    });

    async function loadAdminDisputes() {
        const listEl = document.getElementById('adm-disputes-list');
        const badgeEl = document.getElementById('admin-disputes-badge');
        const statusSel = document.getElementById('adm-disputes-status');
        if (!listEl) return;
        const st = statusSel ? statusSel.value : '';
        listEl.innerHTML = '<div class="ew-app-meta">Loading disputes...</div>';
        try {
            const url = st ? `/api/admin/disputes?status=${encodeURIComponent(st)}` : '/api/admin/disputes';
            const rows = await api(url);
            const items = Array.isArray(rows) ? rows : [];
            const activeCount = items.filter((d) => ['OPEN', 'UNDER_REVIEW'].includes(String(d.status || '').toUpperCase())).length;
            if (badgeEl) badgeEl.textContent = String(activeCount);
            if (!items.length) {
                listEl.innerHTML = '<div class="ew-empty-state">No disputes match this filter.</div>';
                return;
            }
            listEl.innerHTML = items.map((d) => {
                const stUp = String(d.status || 'OPEN').toUpperCase();
                const isResolved = stUp === 'RESOLVED';
                const badgeCls = isResolved ? 'accepted' : (stUp === 'UNDER_REVIEW' ? 'shortlisted' : 'rejected');
                return `
                <article class="ew-card" style="padding:16px;margin-bottom:12px;">
                    <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:10px;flex-wrap:wrap;">
                        <div>
                            <div style="font-size:12px;font-weight:700;color:#be123c;">${escapeHtml(d.caseCode || ('DSP-' + d.id))} · Raised by ${escapeHtml(d.raisedByRole || '')} (${escapeHtml(d.raisedByName || '')})</div>
                            <h3 style="margin:3px 0 2px;font-size:16px;">${escapeHtml(d.reason || 'Contract Dispute')}</h3>
                            <div class="ew-app-meta">${escapeHtml(d.contextTitle || '')} · Brand: <strong>${escapeHtml(d.brandName || '—')}</strong> · Creator: <strong>${escapeHtml(d.professionalName || '—')}</strong></div>
                        </div>
                        <span class="ew-badge ${badgeCls}">${escapeHtml(stUp.replace(/_/g, ' '))}</span>
                    </div>
                    <p style="margin:10px 0;font-size:13.5px;color:#334155;">${escapeHtml(d.description || '')}</p>
                    <div style="display:flex;gap:8px;flex-wrap:wrap;">
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm adm-dsp-inspect" data-id="${d.id}">⚖ Inspect &amp; Mediate</button>
                        ${!isResolved ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm adm-dsp-resolve" data-id="${d.id}">✓ Mark Resolved</button>` : ''}
                    </div>
                </article>`;
            }).join('');
            listEl.querySelectorAll('.adm-dsp-inspect').forEach((btn) => {
                btn.addEventListener('click', () => window.EWDisputeCenter?.openCaseModal(btn.dataset.id));
            });
            listEl.querySelectorAll('.adm-dsp-resolve').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    const notes = prompt('Enter resolution notes for both parties:', 'Resolved via Admin mediation.');
                    if (notes === null) return;
                    try {
                        await api(`/api/admin/disputes/${btn.dataset.id}/resolve`, {
                            method: 'POST',
                            body: JSON.stringify({
                                resolutionOutcome: 'MUTUAL_SETTLEMENT',
                                resolutionNotes: notes.trim() || 'Resolved via Admin mediation.'
                            })
                        });
                        showToast('Dispute resolved and contract unfrozen.');
                        await loadAdminDisputes();
                    } catch (err) {
                        showToast(err.message);
                    }
                });
            });
        } catch (err) {
            listEl.innerHTML = `<div class="ew-app-meta" style="color:#b91c1c;">${escapeHtml(err.message)}</div>`;
        }
    }

    document.getElementById('adm-disputes-status')?.addEventListener('change', loadAdminDisputes);
    document.getElementById('adm-disputes-refresh')?.addEventListener('click', loadAdminDisputes);

    async function loadAllAdminData() {
        await Promise.all([
            loadOverviewMetrics(),
            loadVerifications(),
            loadUsers(),
            loadPlansCatalog(),
            loadRevenueAndPayments(),
            loadContactEnquiries(),
            loadComplaints(),
            loadAnnouncements(),
            loadSettings(),
            loadAdminDisputes(),
            window.ADM_FR_FIN?.render?.().catch(() => {})
        ]);
    }

    function initWithUser(user) {
        const topName = document.getElementById('topbar-admin-name');
        const userName = document.getElementById('user-name');
        const userEmail = document.getElementById('user-email');
        if (topName) topName.textContent = user.fullName || 'Super Admin';
        if (userName) userName.textContent = user.fullName || 'Super Admin';
        if (userEmail) userEmail.textContent = user.email || '';
        loadAllAdminData();
    }

    window.EWAdminOpenFromNotif = async function (notif) {
        const n = notif || {};
        const refId = n.referenceId != null && n.referenceId !== '' ? n.referenceId : (n.relatedId || n.entityId || null);
        const typeUpper = String(n.type || '').toUpperCase();
        const blob = `${n.title || ''} ${n.message || ''} ${n.type || ''}`.toLowerCase();
        const code = (`${n.title || ''} ${n.message || ''}`.match(/\b(EW-CON-\d+|CTR-[A-Z0-9]+|TXN-[A-Z0-9]+|DSP-[A-Z0-9-]+|BPR-[A-Z0-9]+)\b/i) || [])[1] || '';

        const focusCard = (viewName, extraSearch) => {
            switchView(viewName);
            setTimeout(() => {
                const panel = document.querySelector(`[data-view-panel="${viewName}"]`);
                if (!panel) return;
                if (extraSearch) {
                    const inp = panel.querySelector('input[type="search"], input[placeholder*="Search" i]');
                    if (inp) {
                        inp.value = extraSearch;
                        inp.dispatchEvent(new Event('input', { bubbles: true }));
                    }
                }
                setTimeout(() => {
                    const cards = Array.from(panel.querySelectorAll('article, .verification-item, .ew-panel, tbody tr'));
                    const quoted = (`${n.message || ''} ${n.title || ''}`.match(/["“']([^"“']{3,90})["”']/) || [])[1] || '';
                    let match = null;
                    if (refId != null && String(refId) !== '') {
                        const rid = String(refId);
                        match = cards.find((c) => c.dataset?.id === rid || c.dataset?.phId === rid || c.querySelector(`[data-id="${rid}"], [data-ph-id="${rid}"]`));
                    }
                    if (!match && code) match = cards.find((c) => c.textContent.toLowerCase().includes(code.toLowerCase()));
                    if (!match && quoted) match = cards.find((c) => c.textContent.toLowerCase().includes(quoted.toLowerCase()));
                    if (!match && cards.length) match = cards[0];
                    if (match && window.EWHighlightElement) window.EWHighlightElement(match);
                }, 140);
            }, 120);
        };

        // 1. Dispute / Mediation -> open exact dispute case modal
        if (/dispute|mediation|\bdsp-/.test(blob) || typeUpper.includes('DISPUTE')) {
            if (refId && window.EWDisputeCenter?.openCaseModal) {
                window.EWDisputeCenter.openCaseModal(refId);
                return true;
            }
            focusCard('complaints', code);
            return true;
        }

        // 2. Production House KYC / Approval -> open exact PH inspect modal
        if ((typeUpper.startsWith('PH_') || /production house/.test(blob)) && refId) {
            switchView('fundraising-compliance');
            if (typeof window.EWAdminOpenPhKyc === 'function') {
                window.EWAdminOpenPhKyc(refId);
                return true;
            }
            focusCard('fundraising-compliance', '');
            return true;
        }

        // 3. User KYC / Verification / Registration -> open exact verification modal
        if (/kyc|verif|compliance|document|approv|registration|account/.test(blob) || typeUpper.includes('VERIF') || typeUpper.includes('KYC')) {
            if (!cachedVerifications.length) {
                await loadVerifications().catch(() => {});
            }
            const emailMatch = (`${n.message || ''}`).match(/[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,}/i);
            const emailKey = emailMatch ? emailMatch[0].toLowerCase() : '';
            const matched = (refId ? cachedVerifications.find((v) => String(v.id) === String(refId)) : null)
                || (emailKey ? cachedVerifications.find((v) => String(v.email || '').toLowerCase() === emailKey) : null)
                || cachedVerifications.find((v) => {
                    const org = String(v.organizationName || '').trim().toLowerCase();
                    const fn = String(v.fullName || '').trim().toLowerCase();
                    return (org.length >= 3 && blob.includes(org)) || (fn.length >= 3 && blob.includes(fn));
                });
            if (matched) {
                switchView('overview');
                openVerificationModal(matched);
                return true;
            }
            focusCard('fundraising-compliance', emailKey);
            return true;
        }

        // 4. Complaints / Tickets
        if (/complaint|ticket|grievance|report/.test(blob) || typeUpper.includes('COMPLAINT')) {
            focusCard('complaints', code);
            return true;
        }

        // 5. Contracts & Payments
        if (/contract|payment|settlement|invoice|transaction|escrow|ew-con-|ctr-|txn-/.test(blob)) {
            focusCard('contracts-payments', code);
            return true;
        }

        // 6. Plans & Subscriptions
        if (/plan|subscription|billing|renewal/.test(blob)) {
            focusCard('plans', '');
            return true;
        }

        // 7. Announcements / Audit / Fallback
        if (/announce|broadcast/.test(blob)) {
            focusCard('announcements', '');
            return true;
        }
        focusCard('overview', '');
        return true;
    };

    if (window.EWAuth) {
        window.EWAuth.getReadySession().then((user) => {
            if (user) initWithUser(user);
        });
    } else {
        initWithUser({ fullName: 'Super Admin', email: '' });
    }
})();
