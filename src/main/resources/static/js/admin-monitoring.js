(() => {
    const esc = (v) => String(v ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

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

    async function loadLiveOverview() {
        const box = document.getElementById('admin-live-overview-bar');
        if (!box) return;
        try {
            const d = await api('/api/admin/monitoring/overview');
            const portals = Array.isArray(d.portals) ? d.portals : [];
            box.innerHTML = `
                <div class="ew-panel" style="margin-bottom:16px;">
                    <div class="ew-section-head">
                        <div>
                            <h2 class="ew-section-title">Live Database Platform Overview (All Portals Except Admin)</h2>
                            <p class="ew-app-meta">${esc(d.paymentTrackingNote || '')}</p>
                        </div>
                        <button type="button" id="adm-ov-refresh" class="ew-btn ew-btn-outline ew-btn-sm">Refresh Live Stats</button>
                    </div>
                    <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(160px,1fr));gap:10px;margin-top:12px;">
                        <div class="ew-panel" style="padding:12px;"><small>Total Accounts (Excl. Admin)</small><div style="font-size:1.35rem;font-weight:700;">${d.totalUsers}</div><small>Active ${d.activeUsers} • Susp ${d.suspendedUsers}</small></div>
                        <div class="ew-panel" style="padding:12px;"><small>All 8 Portals</small><div style="font-size:0.84rem;margin-top:4px;line-height:1.45;">Usr: ${d.audienceUsersCount ?? 0} | Pro: ${d.professionalsCount ?? 0} | Inf: ${d.influencersCount ?? 0}<br>Cast: ${d.castingCount ?? 0} | Brd: ${d.brandsCount ?? 0} | Evt: ${d.organizersCount ?? 0}<br>Ven: ${d.vendorsCount ?? 0} | Inv: ${d.investorsCount ?? 0}</div></div>
                        <div class="ew-panel" style="padding:12px;"><small>Verifications</small><div style="font-size:1.35rem;font-weight:700;">${d.pendingVerifications} Pending</div><small>App ${d.approvedUsers} • Rej ${d.rejectedUsers}</small></div>
                        <div class="ew-panel" style="padding:12px;"><small>Events &amp; Casting</small><div style="font-size:1.35rem;font-weight:700;">${d.totalEvents} Events</div><small>Active ${d.activeEvents} • Casting Prj ${d.totalCastingProjects}</small></div>
                        <div class="ew-panel" style="padding:12px;"><small>Enquiries / Quotes / Bookings</small><div style="font-size:1.35rem;font-weight:700;">${d.totalBookings} Bookings</div><small>Enq ${d.totalEnquiries} • Qtn ${d.totalQuotations} • Conf ${d.confirmedBookings}</small></div>
                        <div class="ew-panel" style="padding:12px;"><small>Recorded Payments &amp; Subs</small><div style="font-size:1.2rem;font-weight:700;">₹${Number(d.recordedPaidAmount || 0).toLocaleString('en-IN')}</div><small>Pend ₹${Number(d.recordedPendingAmount || 0).toLocaleString('en-IN')} • Sub ₹${Number(d.subscriptionRevenue || 0).toLocaleString('en-IN')}</small></div>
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
                    <div id="adm-portals-grid" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(265px,1fr));gap:12px;margin-top:12px;">
                        ${portals.map((p) => {
                            const metrics = p.metrics && typeof p.metrics === 'object' ? Object.entries(p.metrics) : [];
                            return `
                            <article class="ew-panel" style="padding:14px;display:flex;flex-direction:column;gap:8px;border:1px solid #e2e8f0;">
                                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                                    <strong style="font-size:14.5px;color:#0f172a;">${esc(p.portalName)}</strong>
                                    <span class="module-tag">${esc(p.role)}</span>
                                </div>
                                <div style="display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:6px;font-size:12px;">
                                    <div style="background:#f8fafc;border-radius:8px;padding:6px 8px;">
                                        <div style="color:#64748b;font-weight:600;">Accounts</div>
                                        <div style="font-weight:800;color:#0f172a;">${p.totalAccounts} <span style="font-weight:500;color:#15803d;">(${p.activeAccounts} act)</span></div>
                                    </div>
                                    <div style="background:#f8fafc;border-radius:8px;padding:6px 8px;">
                                        <div style="color:#64748b;font-weight:600;">KYC</div>
                                        <div style="font-weight:800;color:#0f172a;">${p.approvedAccounts} ok <span style="font-weight:600;color:#b45309;">(${p.pendingAccounts} pnd)</span></div>
                                    </div>
                                    <div style="background:#f8fafc;border-radius:8px;padding:6px 8px;">
                                        <div style="color:#64748b;font-weight:600;">Subs / Rev</div>
                                        <div style="font-weight:800;color:#0f172a;">${p.activeSubscriptions} • ₹${Number(p.subscriptionRevenueInr || 0).toLocaleString('en-IN')}</div>
                                    </div>
                                </div>
                                <div style="display:flex;flex-wrap:wrap;gap:6px;font-size:11.5px;color:#334155;">
                                    ${metrics.map(([k, v]) => `<span style="background:#eff6ff;border:1px solid #dbeafe;border-radius:999px;padding:2px 9px;"><strong>${esc(k)}:</strong> ${esc(v)}</span>`).join('')}
                                </div>
                                <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:auto;padding-top:4px;">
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
                    const navBtn = document.querySelector('.ew-nav-item[data-view="users"]');
                    navBtn?.click();
                    const topFilter = document.getElementById('admin-user-role-filter');
                    if (topFilter) {
                        topFilter.value = roleVal || 'ALL';
                        topFilter.dispatchEvent(new Event('change'));
                    }
                    const dbFilter = document.getElementById('adm-u-role');
                    if (dbFilter) {
                        dbFilter.value = roleVal;
                        loadLiveUsers();
                    }
                });
            });
            box.querySelectorAll('[data-adm-open-monitor]').forEach((btn) => {
                btn.addEventListener('click', () => {
                    const targetView = btn.dataset.admOpenMonitor;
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
        tbody.innerHTML = rows.length ? '' : '<tr><td colspan="7">No matching users.</td></tr>';
        rows.forEach((u) => {
            const tr = document.createElement('tr');
            tr.innerHTML = `
                <td>#${u.id}</td>
                <td><strong>${esc(u.fullName)}</strong><br><small>${esc(u.organizationName || '')}</small></td>
                <td>${esc(u.email)}<br><small>${esc(u.phone || '')}</small></td>
                <td>${esc(u.roleLabel)}</td>
                <td>${esc(u.verificationStatus)}</td>
                <td>${esc(u.accountStatus)}</td>
                <td style="display:flex;flex-wrap:wrap;gap:4px;">
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm au-app">Approve</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm au-rej">Reject</button>
                    ${u.suspended
                        ? '<button type="button" class="ew-btn ew-btn-primary ew-btn-sm au-act">Reactivate</button>'
                        : '<button type="button" class="ew-btn ew-btn-outline ew-btn-sm au-susp">Suspend</button>'}
                </td>
            `;
            const act = async (action, needReason) => {
                let reason = '';
                if (needReason) {
                    reason = prompt(`Enter ${action} reason for ${u.email}:`, '');
                    if (!reason || !reason.trim()) return;
                }
                try {
                    await api(`/api/admin/monitoring/users/${u.id}/status`, {
                        method: 'POST', headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ action, reason })
                    });
                    showToast(`User ${u.email} updated (${action}).`);
                    loadLiveUsers();
                    loadLiveOverview();
                    document.getElementById('refresh-verifications')?.click();
                } catch (err) { showToast(err.message); }
            };
            tr.querySelector('.au-app').addEventListener('click', () => act('APPROVE', false));
            tr.querySelector('.au-rej').addEventListener('click', () => act('REJECT', true));
            tr.querySelector('.au-susp')?.addEventListener('click', () => act('SUSPEND', true));
            tr.querySelector('.au-act')?.addEventListener('click', () => act('REACTIVATE', false));
            tbody.appendChild(tr);
        });
    }

    async function loadEventsMonitor() {
        const tbody = document.getElementById('adm-ev-tbody');
        if (!tbody) return;
        const rows = await api('/api/admin/monitoring/events');
        tbody.innerHTML = rows.length ? '' : '<tr><td colspan="7">No events recorded yet.</td></tr>';
        rows.forEach((e) => {
            const photos = Array.isArray(e.photos) && e.photos.length ? e.photos : (e.imageUrl ? [e.imageUrl] : []);
            const tr = document.createElement('tr');
            tr.innerHTML = `
                <td>#${e.id}</td>
                <td>
                    <div style="display:flex;align-items:center;gap:8px;">
                        ${photos[0] ? `<a href="${esc(photos[0])}" target="_blank" rel="noopener"><img src="${esc(photos[0])}" alt="${esc(e.eventName)}" style="width:42px;height:42px;object-fit:cover;border-radius:8px;border:1px solid #e2e8f0;"></a>` : ''}
                        <div><strong>${esc(e.eventName)}</strong><br><small>${esc(e.eventType)}${photos.length ? ` · 📷 ${photos.length}` : ''}</small></div>
                    </div>
                </td>
                <td>${esc(e.organizerName)}<br><small>${esc(e.organizerEmail)}</small></td>
                <td>${esc(e.city)} • ${esc(e.eventDate)}</td>
                <td>₹${Number(e.budget || 0).toLocaleString('en-IN')}</td>
                <td>${esc(e.status)} (SV: ${e.serviceVendorBookingsCount})</td>
                <td>${e.status !== 'CANCELLED' ? '<button type="button" class="ew-btn ew-btn-outline ew-btn-sm ev-susp">Suspend</button>' : '-'}</td>
            `;
            tr.querySelector('.ev-susp')?.addEventListener('click', async () => {
                const reason = prompt(`Reason to deactivate '${e.eventName}':`, 'Policy compliance review');
                if (reason === null) return;
                await api(`/api/admin/monitoring/events/${e.id}/suspend`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ reason }) });
                showToast('Event deactivated.');
                loadEventsMonitor();
            });
            tbody.appendChild(tr);
        });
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

            <h3>Casting Projects</h3>
            <div class="ew-table-wrap"><table class="ew-table"><thead><tr><th>ID</th><th>Title</th><th>Type</th><th>Location</th><th>Status</th></tr></thead><tbody>
                ${(d.projects || []).map((p) => `<tr><td>#${p.id}</td><td>${esc(p.title)}</td><td>${esc(p.type)}</td><td>${esc(p.city)}</td><td>${esc(p.status)}</td></tr>`).join('') || '<tr><td colspan="5">No casting projects yet.</td></tr>'}
            </tbody></table></div>`;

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
    }

    async function loadBrandsMonitor() {
        const box = document.getElementById('adm-brands-box');
        if (!box) return;
        const d = await api('/api/admin/monitoring/brands');
        box.innerHTML = `
            <p class="ew-app-meta">${esc(d.implementationGapNote)}</p>
            <div class="ew-table-wrap"><table class="ew-table"><thead><tr><th>ID</th><th>Brand / Name</th><th>Email</th><th>Verification</th><th>Status</th></tr></thead><tbody>
                ${(d.brands || []).map((b) => `<tr><td>#${b.id}</td><td>${esc(b.organizationName || b.fullName)}</td><td>${esc(b.email)}</td><td>${esc(b.verificationStatus)}</td><td>${esc(b.accountStatus)}</td></tr>`).join('') || '<tr><td colspan="5">No Brand accounts registered yet.</td></tr>'}
            </tbody></table></div>`;
    }

    async function loadVendorsAndBookingsMonitor() {
        const [v, enq, qtn, bk] = await Promise.all([
            api('/api/admin/monitoring/vendors'),
            api('/api/admin/monitoring/enquiries'),
            api('/api/admin/monitoring/quotations'),
            api('/api/admin/monitoring/bookings')
        ]);
        const venBox = document.getElementById('adm-ven-box');
        if (venBox) {
            venBox.innerHTML = `
                <h3>Venue Providers (${(v.venues || []).length})</h3>
                <div class="ew-table-wrap"><table class="ew-table"><thead><tr><th>Venue</th><th>Type</th><th>City</th><th>Price/Day</th><th>Status</th></tr></thead><tbody>
                    ${(v.venues || []).map((x) => `<tr><td>${esc(x.venueName)}</td><td>${esc(x.venueType)}</td><td>${esc(x.city)}</td><td>₹${x.pricePerDay}</td><td>${esc(x.status)}</td></tr>`).join('') || '<tr><td colspan="5">No venues.</td></tr>'}
                </tbody></table></div>
                <h3 style="margin-top:16px;">Service Vendors (${(v.serviceVendors || []).length})</h3>
                <div class="ew-table-wrap"><table class="ew-table"><thead><tr><th>Business</th><th>Category</th><th>City</th><th>Services</th><th>Verified</th></tr></thead><tbody>
                    ${(v.serviceVendors || []).map((x) => `<tr><td>${esc(x.businessName)}</td><td>${esc(x.vendorCategory)}</td><td>${esc(x.city)}</td><td>${x.servicesCount}</td><td>${esc(x.verified)}</td></tr>`).join('') || '<tr><td colspan="5">No service vendors.</td></tr>'}
                </tbody></table></div>`;
        }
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

    async function loadContractsAndPaymentsMonitor() {
        const [ctrs, pays, rzp] = await Promise.all([
            api('/api/admin/monitoring/contracts'),
            api('/api/admin/monitoring/payments'),
            api('/api/admin/monitoring/razorpay-transactions').catch(() => [])
        ]);
        const box = document.getElementById('adm-cp-box');
        if (!box) return;
        box.innerHTML = `
            <h3>Razorpay Verified Gateway Transactions (${rzp.length})</h3>
            <div class="ew-table-wrap"><table class="ew-table"><thead><tr><th>Ref</th><th>Module</th><th>Order ID / Payment ID</th><th>Payer</th><th>Amount</th><th>Status</th></tr></thead><tbody>
                ${rzp.map((t) => `<tr><td><strong>${esc(t.internalTxnRef)}</strong></td><td>${esc(t.moduleType)}</td><td><small>${esc(t.razorpayOrderId)}</small>${t.razorpayPaymentId ? `<br><small style="color:#047857;">${esc(t.razorpayPaymentId)}</small>` : ''}</td><td>${esc(t.payerName)} (${esc(t.payerRole)})</td><td><strong>₹${t.amountInr}</strong></td><td>${esc(t.status)}</td></tr>`).join('') || '<tr><td colspan="6">No Razorpay transactions yet.</td></tr>'}
            </tbody></table></div>
            <h3 style="margin-top:16px;">Platform Contracts (${ctrs.length})</h3>
            <div class="ew-table-wrap"><table class="ew-table"><thead><tr><th>Number</th><th>Module</th><th>Parties</th><th>Amount</th><th>Status</th></tr></thead><tbody>
                ${ctrs.map((c) => `<tr><td><strong>${esc(c.contractNumber)}</strong></td><td>${esc(c.relatedModule)} #${c.relatedRecordId}</td><td>${esc(c.firstPartyName)} ↔ ${esc(c.secondPartyName)}</td><td>₹${c.agreedAmount}</td><td>${esc(c.contractStatus)}</td></tr>`).join('') || '<tr><td colspan="5">No contracts yet.</td></tr>'}
            </tbody></table></div>
            <h3 style="margin-top:16px;">Platform Payment Tracking (${pays.length})</h3>
            <div class="ew-table-wrap"><table class="ew-table"><thead><tr><th>Reference</th><th>Module</th><th>Payer → Receiver</th><th>Total</th><th>Paid</th><th>Pending</th><th>Status</th></tr></thead><tbody>
                ${pays.map((p) => `<tr><td><strong>${esc(p.transactionReference)}</strong></td><td>${esc(p.relatedModule)}</td><td>${esc(p.payerName)} → ${esc(p.receiverName)}</td><td>₹${p.totalAmount}</td><td>₹${p.paidAmount}</td><td>₹${p.pendingAmount}</td><td>${esc(p.paymentStatus)}</td></tr>`).join('') || '<tr><td colspan="7">No payment records yet.</td></tr>'}
            </tbody></table></div>`;
    }

    async function loadAuditLogs() {
        const tbody = document.getElementById('adm-audit-tbody');
        if (!tbody) return;
        const mod = document.getElementById('adm-audit-mod')?.value.trim() || '';
        const rows = await api(`/api/admin/audit-logs${mod ? `?moduleName=${encodeURIComponent(mod)}` : ''}`);
        tbody.innerHTML = rows.length ? '' : '<tr><td colspan="7">No audit logs yet.</td></tr>';
        rows.forEach((l) => {
            const tr = document.createElement('tr');
            tr.innerHTML = `<td>${esc(l.timestamp)}</td><td>#${l.userId || '-'} (${esc(l.userRole)})</td><td><strong>${esc(l.actionType)}</strong></td><td>${esc(l.moduleName)} #${l.relatedRecordId || '-'}</td><td>${esc(l.previousStatus || '-')} → ${esc(l.newStatus || '-')}</td><td>${esc(l.actionDescription)}</td>`;
            tbody.appendChild(tr);
        });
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

    async function loadLiveReports() {
        const box = document.getElementById('adm-reports-box');
        if (!box) return;
        const [rep, notifs] = await Promise.all([api('/api/admin/monitoring/reports'), api('/api/admin/monitoring/notifications')]);
        box.innerHTML = `
            <h3>Platform Activity Summary</h3>
            <p>Total Users: <strong>${rep.totalUsers}</strong> | Events: <strong>${rep.totalEvents}</strong> | Bookings: <strong>${rep.totalBookings}</strong> | Recorded Paid: <strong>₹${Number(rep.recordedPaidAmount || 0).toLocaleString('en-IN')}</strong></p>
            <h3 style="margin-top:16px;">Admin Notifications (${notifs.length})</h3>
            ${notifs.map((n) => `<div class="ew-panel" style="padding:10px;margin-bottom:6px;"><strong>${esc(n.title)}</strong><div class="ew-app-meta">${esc(n.message)}</div></div>`).join('') || '<p class="ew-app-meta">No notifications.</p>'}`;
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

    document.querySelectorAll('.ew-nav-item[data-view], [data-goto-view]').forEach((btn) => {
        btn.addEventListener('click', () => {
            const view = btn.dataset.view || btn.dataset.gotoView;
            if (view === 'overview') loadLiveOverview();
            if (view === 'fundraising-requests') loadFundraisingSubdashboard(currentFrStatus);
            if (view === 'fundraising-compliance') loadComplianceQueueSubdashboard();
            if (view === 'users') loadLiveUsers();
            if (view === 'complaints') loadLiveSupportTickets();
            if (view === 'events-monitor') loadEventsMonitor();
            if (view === 'casting-monitor') loadCastingMonitor();
            if (view === 'brands-monitor') loadBrandsMonitor();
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
            const pendingTotal = Number(data.pendingInvestorKycCount || 0) + Number(data.pendingPitchProfilesCount || 0);
            if (badge) badge.textContent = pendingTotal;
            if (!box) return;

            box.innerHTML = `
                <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(180px,1fr));gap:10px;margin-bottom:16px;">
                    <div class="ew-panel" style="padding:12px;"><small>Pending Investor KYC</small><div style="font-size:1.3rem;font-weight:700;color:#b45309;">${Number(data.pendingInvestorKycCount || 0)}</div></div>
                    <div class="ew-panel" style="padding:12px;"><small>Pending Pitch Profiles</small><div style="font-size:1.3rem;font-weight:700;color:#b45309;">${Number(data.pendingPitchProfilesCount || 0)}</div></div>
                    <div class="ew-panel" style="padding:12px;"><small>Total Investor KYCs</small><div style="font-size:1.3rem;font-weight:700;">${kycs.length}</div></div>
                    <div class="ew-panel" style="padding:12px;"><small>Section 42 Profiles</small><div style="font-size:1.3rem;font-weight:700;">${pitches.length}</div></div>
                </div>
                <div class="ew-panel" style="margin-bottom:18px;">
                    <h3 style="margin-bottom:10px;">1. Investor KYC &amp; Bank Account Moderation (${kycs.length})</h3>
                    <div class="ew-table-wrap">
                        <table class="ew-table">
                            <thead><tr><th>Investor &amp; Firm</th><th>Type &amp; PAN / CIN</th><th>Registered Bank Account</th><th>KYC Status</th><th>Actions</th></tr></thead>
                            <tbody>
                                ${kycs.length ? kycs.map((k) => `
                                    <tr>
                                        <td><strong>${esc(k.investorName)}</strong>${k.firmName ? `<br><small>${esc(k.firmName)}</small>` : ''}<br><small>${esc(k.email)}</small></td>
                                        <td><span class="badge badge-neutral">${esc(k.investorType || 'INDIVIDUAL')}</span><br><strong>PAN/CIN:</strong> ${esc(k.panOrCin || 'Not submitted')}</td>
                                        <td>${k.registeredBankAccountLast4 ? `<strong>${esc(k.registeredBankName || 'Bank')}</strong> · A/C ****${esc(k.registeredBankAccountLast4)}<br><small>IFSC: ${esc(k.registeredBankIfsc || '—')}</small>` : '<span style="color:#64748b;">No bank registered</span>'}</td>
                                        <td><strong>${esc(k.kycStatus)}</strong>${k.kycRemarks ? `<br><small>${esc(k.kycRemarks)}</small>` : ''}</td>
                                        <td>
                                            <div style="display:flex;gap:6px;flex-wrap:wrap;">
                                                ${k.kycStatus !== 'APPROVED' ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm adm-kyc-approve" data-id="${k.investorProfileId}">Approve KYC</button>` : ''}
                                                ${k.kycStatus !== 'REJECTED' ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm adm-kyc-reject" data-id="${k.investorProfileId}">Reject</button>` : ''}
                                            </div>
                                        </td>
                                    </tr>`).join('') : '<tr><td colspan="5">No investor KYC submissions yet.</td></tr>'}
                            </tbody>
                        </table>
                    </div>
                </div>
                <div class="ew-panel">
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
})();
