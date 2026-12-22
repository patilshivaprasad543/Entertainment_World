(() => {
    const banner = document.getElementById('org-banner');
    const navItems = document.querySelectorAll('.nav-item[data-view]');
    const views = document.querySelectorAll('.view-section');
    const sidebar = document.getElementById('org-sidebar');
    let eventsCache = [];

    function notify(msg, type = 'success') {
        banner.textContent = msg;
        banner.className = `status-banner ${type}`;
        banner.hidden = false;
        window.scrollTo({ top: 0, behavior: 'smooth' });
    }
    function esc(v) {
        return String(v ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
    }
    async function api(url, options = {}) {
        const res = await fetch(url, { credentials: 'same-origin', ...options });
        const ct = res.headers.get('content-type') || '';
        const data = ct.includes('application/json') ? await res.json().catch(() => ({})) : null;
        if (res.status === 401) {
            window.location.href = document.body.dataset.login || '/events-login.html';
            throw new Error('Authentication required');
        }
        if (res.status === 403) {
            const msg = String(data?.message || '');
            const isAuthBlock = /access denied for role|suspended|waiting for admin approval|rejected by admin|please sign in/i.test(msg);
            if (isAuthBlock) {
                window.location.href = document.body.dataset.login || '/events-login.html';
                throw new Error(msg || 'Authentication required');
            }
            throw new Error(msg || 'Action restricted by current plan or permissions');
        }
        if (!res.ok) throw new Error(data?.message || `Request failed (${res.status})`);
        return data ?? res;
    }
    function openModal(title, html) {
        document.getElementById('org-modal-title').textContent = title;
        document.getElementById('org-modal-body').innerHTML = html;
        document.getElementById('org-modal').hidden = false;
    }
    function closeModal() {
        const modal = document.getElementById('org-modal');
        if (modal) modal.hidden = true;
    }
    document.getElementById('org-modal-close')?.addEventListener('click', closeModal);
    document.getElementById('org-mobile-menu-btn')?.addEventListener('click', () => sidebar.classList.toggle('open'));

    function switchView(target) {
        banner.hidden = true;
        navItems.forEach((b) => {
            const isActive = b.dataset.view === target;
            b.classList.toggle('active', isActive);
            if (isActive) {
                const grp = b.closest('.nav-group');
                if (grp && grp.classList.contains('collapsed')) {
                    grp.classList.remove('collapsed');
                    grp.querySelector('.nav-group-toggle')?.setAttribute('aria-expanded', 'true');
                }
            }
        });
        views.forEach((v) => { v.hidden = v.id !== `view-${target}`; });
        if (sidebar) sidebar.classList.remove('open');
    }
    document.querySelectorAll('.nav-group-toggle').forEach((btn) => {
        btn.addEventListener('click', () => {
            const grp = btn.closest('.nav-group');
            if (!grp) return;
            const collapsed = grp.classList.toggle('collapsed');
            btn.setAttribute('aria-expanded', collapsed ? 'false' : 'true');
        });
    });
    function openSection(view) {
        switchView(view);
        if (view === 'overview') loadOverview();
        if (view === 'profile') loadProfile();
        if (view === 'posts') loadPosts();
        if (view === 'manage-events') loadEvents();
        if (view === 'organizer-passes') loadOrganizerPasses();
        if (view === 'professionals') loadProfessionals();
        if (view === 'casting-studios') loadCastingStudios(true);
        if (view === 'production-requests') loadProductionRequestsView(true);
        if (view === 'prof-bookings') loadProfBookings();
        if (view === 'client-enquiries') loadClientEnquiries();
        if (view === 'shortlist') loadShortlist();
        if (view === 'venues') loadVenuesWorkflow();
        if (view === 'service-vendors') loadServiceVendorsWorkflow();
        if (view === 'wishlist') loadWishlist();
        if (view === 'team-builder') loadTeamBuilder();
        if (view === 'budget') loadBudgetView();
        if (view === 'reviews') loadReviews();
        if (view === 'payments') loadPayments();
        if (view === 'reports') loadReports();
        if (view === 'settings') loadSettings();
        if (view === 'subscription') window.EWSubscriptionWidget?.reload?.();
    }
    navItems.forEach((b) => b.addEventListener('click', () => openSection(b.dataset.view)));
    document.querySelectorAll('[data-jump]').forEach((el) => el.addEventListener('click', (e) => { e.preventDefault(); openSection(el.dataset.jump); }));

    async function refreshEventsCache() {
        eventsCache = await api('/api/events');
        ['tb-event', 'bg-event'].forEach((id) => {
            const sel = document.getElementById(id);
            if (!sel) return;
            const cur = sel.value;
            sel.innerHTML = eventsCache.map((e) => `<option value="${e.id}">${esc(e.eventName)} (${esc(e.eventDate)})</option>`).join('');
            if (cur) sel.value = cur;
        });
        return eventsCache;
    }

    // 1. OVERVIEW
    async function loadOverview() {
        try {
            const d = await api('/api/organizer/dashboard');
            document.getElementById('org-plan-badge').textContent = d.planLimits?.planName || 'Free Plan';
            document.getElementById('k-total-events').textContent = d.totalEvents;
            document.getElementById('k-upcoming').textContent = d.upcomingEvents;
            document.getElementById('k-completed').textContent = d.completedEvents;
            document.getElementById('k-pend-prof').textContent = d.pendingProfessionalRequests;
            document.getElementById('k-conf-prof').textContent = d.confirmedProfessionalBookings;
            document.getElementById('k-pend-ven').textContent = d.pendingVenueEnquiries;
            document.getElementById('k-conf-ven').textContent = d.confirmedVenueBookings;
            document.getElementById('k-budget').textContent = `₹${Number(d.totalEventBudget || 0).toLocaleString('en-IN')}`;
            const kCastEl = document.getElementById('k-casting-reqs');
            if (kCastEl) kCastEl.textContent = d.castingRequestsCount ?? 0;
            const kProdEl = document.getElementById('k-prod-reqs');
            if (kProdEl) kProdEl.textContent = d.productionRequestsCount ?? 0;

            const nb = document.getElementById('org-notif-badge');
            if (d.unreadNotifications > 0) { nb.textContent = d.unreadNotifications; nb.hidden = false; } else nb.hidden = true;
            const pbBadge = document.getElementById('org-prof-resp-badge');
            if (pbBadge) {
                const pCnt = Number(d.pendingProfessionalRequests || 0);
                pbBadge.textContent = String(pCnt);
                pbBadge.hidden = pCnt <= 0;
            }
            api('/api/organizer/client-enquiries').then((enqs) => {
                const pendingCount = (enqs || []).filter((q) => String(q.status || '').toUpperCase() === 'ENQUIRY_SENT').length;
                const ceBadge = document.getElementById('org-client-enq-badge');
                if (ceBadge) {
                    ceBadge.textContent = String(pendingCount);
                    ceBadge.hidden = pendingCount <= 0;
                }
            }).catch(() => {});
            api('/api/organizer/production-requests').then((reqs) => {
                const pendingCount = (reqs || []).filter((r) => String(r.status || '').toUpperCase() === 'PENDING').length;
                const prBadge = document.getElementById('org-prod-req-badge');
                if (prBadge) {
                    prBadge.textContent = String(pendingCount);
                    prBadge.hidden = pendingCount <= 0;
                }
            }).catch(() => {});

            document.getElementById('ov-events').innerHTML = (d.upcomingEventsList || []).map((e) => `
                <div style="display:flex;align-items:center;gap:10px;margin-bottom:8px;">
                    ${e.imageUrl ? `<img src="${esc(e.imageUrl)}" alt="${esc(e.eventName)}" style="width:44px;height:44px;border-radius:8px;object-fit:cover;flex-shrink:0;">` : ''}
                    <p style="margin:0;"><strong>${esc(e.eventName)}</strong> (${esc(e.eventDate)}) <span class="pill">${esc(e.status)}</span></p>
                </div>`).join('') || '<p class="brand-subtitle">No upcoming events.</p>';
            document.getElementById('ov-requests').innerHTML = (d.pendingRequests || []).map((r) => `<p><strong>${esc(r.professionalName)}</strong> for ${esc(r.eventName)}${r.counterOfferFee ? ` — <strong style="color:#b45309;">Counter: ₹${Number(r.counterOfferFee).toLocaleString('en-IN')}</strong>` : ''} <span class="pill pill-${esc(r.status)}">${esc(r.status)}</span></p>`).join('') || '<p class="brand-subtitle">No pending requests.</p>';
            document.getElementById('ov-schedule').innerHTML = (d.upcomingSchedule || []).map((s) => `<p><strong>${esc(s.scheduleDate)} ${esc(s.startTime)}</strong> — ${esc(s.title)}</p>`).join('') || '<p class="brand-subtitle">No schedule entries.</p>';
            document.getElementById('ov-payments').innerHTML = (d.recentPayments || []).map((p) => {
                const dt = fmtPayDateTime(p.paymentDateTime || p.updatedAt || p.createdAt);
                return `<p><strong>${esc(p.bookingReference)}</strong> — ${esc(p.payeeName)} (₹${p.bookingAmount})${dt ? ` <small style="color:#64748b;">• ${esc(dt)}</small>` : ''} <span class="pill">${esc(p.paymentStatus)}</span></p>`;
            }).join('') || '<p class="brand-subtitle">No payment records.</p>';
            loadCastingStudiosOverview();
        } catch (err) { notify(err.message, 'error'); }
    }

    function loadCastingStudiosOverview() {
        const box = document.getElementById('ov-casting-studios');
        if (box && window.EWCastingShowcase) {
            window.EWCastingShowcase.renderStudiosGrid(box, { limit: 3, forceRefresh: true });
        }
    }

    function formatMeetingLinkHtml(linkOrPlace) {
        const val = String(linkOrPlace || '').trim();
        if (!val) return '';
        const isUrl = /^https?:\/\//i.test(val) || /^www\./i.test(val);
        if (isUrl) {
            const href = /^https?:\/\//i.test(val) ? val : 'https://' + val;
            return `<a href="${esc(href)}" target="_blank" rel="noopener noreferrer" style="color:#9f1239;font-weight:700;text-decoration:underline;">${esc(val)} ↗</a>`;
        }
        return `<span>${esc(val)}</span>`;
    }

    async function loadCastingRequests() {
        const reqBox = document.getElementById('org-casting-requests-list');
        if (!reqBox) return;
        try {
            const reqs = await api('/api/organizer/casting-requests');
            reqBox.innerHTML = reqs.length ? reqs.map(r => {
                const meetTime = r.meetingScheduledAt ? String(r.meetingScheduledAt).replace('T', ' ').slice(0, 16) : '';
                const docs = Array.isArray(r.sharedDocuments) ? r.sharedDocuments : [];
                const st = String(r.status || '').toUpperCase();
                const isActive = ['PENDING', 'QUOTED', 'ACCEPTED', 'IN_PROGRESS'].includes(st);
                const deadlineMs = r.cancelDeadline ? Date.parse(r.cancelDeadline) : NaN;
                const within12h = Number.isFinite(deadlineMs) ? (Date.now() <= deadlineMs) : (r.canCancel !== false);
                const canCancel = isActive && (r.canCancel !== undefined ? Boolean(r.canCancel) && within12h : within12h);
                const cancelDeadlineText = Number.isFinite(deadlineMs) ? new Date(deadlineMs).toLocaleString() : '';
                const grandTotal = Number(r.grandTotal || 0);
                const advAmt = Number(r.advanceAmount || 0);
                const paidAmt = Number(r.paidAmount || 0);
                const paySt = String(r.paymentStatus || 'PENDING').toUpperCase();
                return `
                <div class="panel-card" style="padding:14px; margin-bottom:10px; border:1px solid #e5e0d5;">
                    <div style="display:flex; justify-content:space-between; gap:10px; flex-wrap:wrap; align-items:flex-start;">
                        <div style="display:flex; gap:12px; align-items:flex-start; flex:1; min-width:260px;">
                            ${r.hostedEventImageUrl ? `<img src="${esc(r.hostedEventImageUrl)}" alt="${esc(r.hostedEventName)}" style="width:68px;height:58px;object-fit:cover;border-radius:8px;flex-shrink:0;">` : ''}
                            <div style="flex:1;">
                                <div><strong>${esc(r.projectTitle)}</strong> <small>(${esc(r.requestCode)})</small></div>
                                ${r.hostedEventName ? `<div style="font-size:0.84rem; color:#9f1239; font-weight:600; margin-top:2px;">🎯 Hosted Event: ${esc(r.hostedEventName)}${r.hostedEventDate ? ' (' + esc(r.hostedEventDate) + ')' : ''}</div>` : ''}
                                <div style="font-size:0.85rem; color:#555; margin-top:2px;">From: <strong>${esc(r.companyName || r.castingCompanyName || 'Casting Studio')}</strong> · Type: <strong>${esc(r.requestType || r.serviceCategory || '')}</strong> · Status: <span class="pill">${esc(r.status)}</span>${st === 'COMPLETED' ? ` <span class="pill" style="background:#dcfce7;color:#166534;">${r.autoCompleted ? 'Auto-Completed (Date Expired) • Slot Open' : 'Slot Open for Booking'}</span>` : ''}</div>
                                ${r.projectDetailsSnapshot ? `<div style="font-size:0.8rem; color:#64748b; margin-top:3px;"><strong>Project Brief:</strong> ${esc(r.projectDetailsSnapshot)}</div>` : ''}
                                ${(r.venueRequirements || r.requestDetails) ? `<div style="font-size:0.84rem; margin-top:5px;"><strong>Arrangement Requirements:</strong> ${esc(r.venueRequirements || r.requestDetails)}</div>` : ''}
                                ${r.requirements ? `<div style="font-size:0.83rem; color:#475569; margin-top:3px;"><strong>Additional Notes:</strong> ${esc(r.requirements)}</div>` : ''}
                                <div style="font-size:0.8rem; color:#666; margin-top:4px;">
                                    ${(r.shootingDatesSummary || r.shootingStartDate || r.shootingDates) ? `📆 Shoot Dates: <strong>${esc(r.shootingDatesSummary || r.shootingDates || (r.shootingStartDate + (r.shootingEndDate ? ' → ' + r.shootingEndDate : '')))}</strong> · ` : ''}
                                    📍 Location: <strong>${esc(r.location || 'TBD')}</strong>
                                    ${r.locationType === 'EVENT_OWN_LOCATION' ? ' <span class="pill" style="background:#fef3c7;color:#92400e;">Your Event Own Location · Share Requested</span>' : (r.locationType === 'OUR_LAND' ? ' <span class="pill" style="background:#e0f2fe;color:#075985;">Our Land (Casting Decided)</span>' : '')}
                                </div>
                                ${(meetTime || r.meetingLinkOrPlace) ? `
                                    <div style="margin-top:8px; padding:8px 10px; border-radius:8px; background:#fffbeb; border:1px solid #fde68a; font-size:0.82rem;">
                                        ${meetTime ? `<div>📅 <strong>Meeting Date &amp; Time:</strong> ${esc(meetTime)}</div>` : ''}
                                        ${r.meetingLinkOrPlace ? `<div style="margin-top:2px;">🔗 <strong>Meeting Link / Venue:</strong> ${formatMeetingLinkHtml(r.meetingLinkOrPlace)}</div>` : ''}
                                    </div>` : ''}
                                ${docs.length ? `
                                    <div style="margin-top:6px; display:flex; gap:6px; flex-wrap:wrap; align-items:center; font-size:0.78rem;">
                                        <strong>📎 Shared Docs:</strong>
                                        ${docs.map((d, i) => `<a href="${esc(d)}" target="_blank" rel="noopener noreferrer" class="pill" style="text-decoration:none; color:#9f1239;">Document ${i + 1} ↗</a>`).join('')}
                                    </div>` : ''}
                                ${grandTotal > 0 ? `
                                    <div style="margin-top:8px; padding:9px 11px; border-radius:8px; background:${st === 'QUOTED' ? '#fff7ed' : '#f0fdf4'}; border:1px solid ${st === 'QUOTED' ? '#fed7aa' : '#bbf7d0'}; font-size:0.82rem;">
                                        <div><strong>💰 Quote Sent:</strong> Total ₹${grandTotal.toLocaleString('en-IN')} · <strong>Advance Required:</strong> ₹${advAmt.toLocaleString('en-IN')} · <strong>Paid:</strong> ₹${paidAmt.toLocaleString('en-IN')} <span class="pill">${esc(paySt)}</span> ${r.contractId ? `<span class="pill" style="background:${r.contractSigned ? '#dcfce7' : '#fef3c7'};color:${r.contractSigned ? '#166534' : '#92400e'};">${r.contractSigned ? `✅ Contract Signed (${esc(r.contractNumber)})` : `⏳ Contract Sent (${esc(r.contractNumber)})`}</span>` : `<span class="pill">📄 No Contract Yet</span>`}</div>
                                        ${r.quoteValidUntil ? `<div style="margin-top:2px; color:#64748b;">Valid Until: ${esc(r.quoteValidUntil)}${r.razorpayPaymentId ? ` · Razorpay Ref: <code>${esc(r.razorpayPaymentId)}</code>` : ''}</div>` : ''}
                                        ${st === 'QUOTED' ? `<div style="margin-top:3px; color:#b45309; font-weight:600;">⏳ Quote sent — waiting for Casting Company to pay Advance or Full Amount to accept.</div>` : ''}
                                        ${r.quoteNotes ? `<div style="margin-top:2px; color:#475569;">Terms: ${esc(r.quoteNotes)}</div>` : ''}
                                    </div>` : ''}
                                ${r.managerResponseNote ? `<div style="font-size:0.8rem; color:#0f766e; margin-top:4px;"><strong>Your Response Note:</strong> ${esc(r.managerResponseNote)}</div>` : ''}
                            </div>
                        </div>
                        <div style="display:flex; gap:6px; flex-wrap:wrap; align-items:center;">
                            ${r.companyId ? `<button type="button" class="btn-sm btn-secondary org-cr-explore" data-company-id="${r.companyId}">🏢 Explore About Company</button>` : ''}
                            ${(st === 'PENDING' || st === 'QUOTED') ? `
                                <button type="button" class="btn-sm btn-primary org-cr-quote" data-id="${r.id}">${st === 'QUOTED' ? 'Update Quote' : 'Send Quote'}</button>
                                ${grandTotal > 0 && !r.contractId ? `<button type="button" class="btn-sm btn-primary org-cr-contract" data-id="${r.id}">📄 Create Contract</button>` : ''}
                                ${r.contractId && !r.contractSigned ? `<button type="button" class="btn-sm btn-primary org-cr-sign" data-id="${r.id}">✍️ Sign Contract</button>` : ''}
                                <button type="button" class="btn-sm btn-secondary org-cr-act" data-id="${r.id}" data-act="REJECTED">Reject</button>
                            ` : ''}
                            ${(st === 'ACCEPTED' || st === 'IN_PROGRESS') ? `
                                <button type="button" class="btn-sm btn-success org-cr-complete" data-id="${r.id}" title="Mark work completed early so anyone can book this slot">Completed</button>
                            ` : ''}
                            ${isActive ? (canCancel
                                ? `<button type="button" class="btn-sm btn-secondary org-cr-cancel" data-id="${r.id}" title="${cancelDeadlineText ? 'Cancel allowed within 12 hrs (until ' + esc(cancelDeadlineText) + ')' : 'Cancel within 12 hours'}">Cancel</button>`
                                : `<button type="button" class="btn-sm btn-secondary" disabled style="opacity:0.55; cursor:not-allowed;" title="Cannot cancel after 12 hours">Cancel (12h Expired)</button>`) : ''}
                            <button type="button" class="btn-sm btn-danger org-cr-del" data-id="${r.id}">Delete</button>
                            <button type="button" class="btn-sm btn-secondary org-cr-chat" data-id="${r.id}">Details, Chat &amp; Docs (${docs.length})</button>
                        </div>
                    </div>
                </div>`;
            }).join('') : '<p style="color:#666;">No incoming requests from Casting Companies yet.</p>';

            reqBox.querySelectorAll('.org-cr-explore').forEach(b => b.addEventListener('click', async () => {
                if (!window.EWCastingShowcase?.openStudioProfileById) {
                    notify('Studio showcase module not available.', 'error');
                    return;
                }
                try {
                    await window.EWCastingShowcase.openStudioProfileById(Number(b.dataset.companyId));
                } catch (err) {
                    notify(err.message || 'Unable to load casting company profile.', 'error');
                }
            }));

            reqBox.querySelectorAll('.org-cr-quote').forEach(b => b.addEventListener('click', () => {
                const reqItem = reqs.find(x => String(x.id) === String(b.dataset.id));
                if (!reqItem) return;
                const defaultBase = Number(reqItem.quotedAmount || 25000);
                const defaultTax = Number(reqItem.taxAmount || 0);
                const defaultAdv = Number(reqItem.advanceAmount || Math.round(defaultBase * 0.25));
                const defaultValid = reqItem.quoteValidUntil || new Date(Date.now() + 7 * 86400000).toISOString().slice(0, 10);
                openModal(`Send Quote & Advance Terms — ${esc(reqItem.requestCode)}`, `
                    <form id="org-cr-quote-form" style="display:grid; gap:12px;">
                        <div style="padding:10px 12px; border-radius:10px; background:#faf8f5; border:1px solid #e7e2d9; font-size:0.84rem;">
                            <div><strong>${esc(reqItem.projectTitle)}</strong> · From: <strong>${esc(reqItem.companyName || 'Casting Studio')}</strong></div>
                            <div style="color:#64748b; margin-top:3px;">Once the Casting Company pays the advance amount, this request will be accepted automatically.</div>
                        </div>
                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
                            <div class="field-group">
                                <label>Quoted Amount (₹) *</label>
                                <input type="number" id="ocrq-base" min="1" step="0.01" required value="${defaultBase}">
                            </div>
                            <div class="field-group">
                                <label>Tax / GST (₹)</label>
                                <input type="number" id="ocrq-tax" min="0" step="0.01" value="${defaultTax}">
                            </div>
                        </div>
                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
                            <div class="field-group">
                                <label>Advance Payment Required (₹) *</label>
                                <input type="number" id="ocrq-adv" min="1" step="0.01" required value="${defaultAdv}">
                            </div>
                            <div class="field-group">
                                <label>Valid Until *</label>
                                <input type="date" id="ocrq-valid" required value="${esc(defaultValid)}">
                            </div>
                        </div>
                        <div id="ocrq-total-preview" style="font-size:0.86rem; font-weight:700; color:#9f1239; background:#fff1f2; border:1px solid #fecdd3; border-radius:8px; padding:8px 10px;">
                            Grand Total: ₹${(defaultBase + defaultTax).toLocaleString('en-IN')} · Advance Required: ₹${defaultAdv.toLocaleString('en-IN')}
                        </div>
                        ${reqItem.locationType === 'EVENT_OWN_LOCATION' ? `
                            <div class="field-group">
                                <label>Event Location / Venue Address (Optional)</label>
                                <input type="text" id="ocrq-loc" value="${esc(reqItem.location || '')}" placeholder="Share venue address for Casting Company">
                            </div>` : ''}
                        <div class="field-group">
                            <label>Quote Notes / Advance Terms</label>
                            <textarea id="ocrq-notes" rows="3" placeholder="Mention package inclusions, advance payment terms, balance schedule...">${esc(reqItem.quoteNotes || '')}</textarea>
                        </div>
                        <div style="display:flex; justify-content:flex-end; gap:8px;">
                            <button type="button" class="btn-sm btn-secondary" onclick="document.getElementById('org-modal').hidden=true;">Cancel</button>
                            <button type="submit" id="ocrq-submit-btn" class="btn-sm btn-primary">Send Quote to Casting Studio</button>
                        </div>
                    </form>
                `);
                const baseEl = document.getElementById('ocrq-base');
                const taxEl = document.getElementById('ocrq-tax');
                const advEl = document.getElementById('ocrq-adv');
                const prevEl = document.getElementById('ocrq-total-preview');
                const syncPreview = () => {
                    const bVal = Number(baseEl?.value || 0);
                    const tVal = Number(taxEl?.value || 0);
                    const aVal = Number(advEl?.value || 0);
                    const gt = Math.max(0, bVal + tVal);
                    if (prevEl) {
                        prevEl.textContent = `Grand Total: ₹${gt.toLocaleString('en-IN')} · Advance Required: ₹${aVal.toLocaleString('en-IN')}`;
                    }
                };
                baseEl?.addEventListener('input', syncPreview);
                taxEl?.addEventListener('input', syncPreview);
                advEl?.addEventListener('input', syncPreview);

                document.getElementById('org-cr-quote-form')?.addEventListener('submit', async (ev) => {
                    ev.preventDefault();
                    const btn = document.getElementById('ocrq-submit-btn');
                    if (btn) { btn.disabled = true; btn.textContent = 'Sending...'; }
                    try {
                        const payload = {
                            quotedAmount: Number(baseEl?.value || 0),
                            taxAmount: Number(taxEl?.value || 0),
                            advanceAmount: Number(advEl?.value || 0),
                            validUntil: document.getElementById('ocrq-valid')?.value || '',
                            notes: document.getElementById('ocrq-notes')?.value.trim() || ''
                        };
                        const locEl = document.getElementById('ocrq-loc');
                        if (locEl && locEl.value.trim()) {
                            payload.location = locEl.value.trim();
                        }
                        await api(`/api/organizer/casting-requests/${reqItem.id}/quote`, {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify(payload)
                        });
                        document.getElementById('org-modal').hidden = true;
                        notify('Quote & advance payment terms sent! Request will accept automatically once advance is paid.');
                        loadCastingRequests();
                    } catch (err) {
                        if (btn) { btn.disabled = false; btn.textContent = 'Send Quote to Casting Studio'; }
                        notify(err.message || 'Unable to send quote.', 'error');
                    }
                });
            }));

            reqBox.querySelectorAll('.org-cr-contract').forEach(b => b.addEventListener('click', async () => {
                b.disabled = true;
                try {
                    await api(`/api/organizer/casting-requests/${b.dataset.id}/contract`, {
                        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({})
                    });
                    notify('Contract created & sent to Casting Studio!');
                    loadCastingRequests();
                } catch (err) {
                    b.disabled = false;
                    notify(err.message || 'Unable to create contract.', 'error');
                }
            }));

            reqBox.querySelectorAll('.org-cr-sign').forEach(b => b.addEventListener('click', async () => {
                b.disabled = true;
                try {
                    await api(`/api/organizer/casting-requests/${b.dataset.id}/contract/sign`, {
                        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({})
                    });
                    notify('Contract signed! Casting Studio can now proceed with advance payment.');
                    loadCastingRequests();
                } catch (err) {
                    b.disabled = false;
                    notify(err.message || 'Unable to sign contract.', 'error');
                }
            }));

            reqBox.querySelectorAll('.org-cr-act').forEach(b => b.addEventListener('click', async () => {
                const note = prompt(`Optional response note (${b.dataset.act}):`, b.dataset.act === 'ACCEPTED' ? 'Confirmed for production support' : 'Unable to accommodate dates');
                if (note === null) return;
                try {
                    await api(`/api/organizer/casting-requests/${b.dataset.id}/respond`, {
                        method: 'POST', headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ action: b.dataset.act, responseNote: note })
                    });
                    notify(`Request ${b.dataset.act.toLowerCase()}.`);
                    loadCastingRequests();
                } catch (err) {
                    notify(err.message || 'Unable to update request.', 'error');
                }
            }));

            reqBox.querySelectorAll('.org-cr-complete').forEach(b => b.addEventListener('click', async () => {
                b.disabled = true;
                const origText = b.textContent;
                b.textContent = 'Completing...';
                try {
                    await api(`/api/organizer/casting-requests/${b.dataset.id}/complete`, {
                        method: 'POST', headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({})
                    });
                    notify('Booking marked Completed. This slot is now open for anyone to book.');
                    loadCastingRequests();
                } catch (err) {
                    b.disabled = false;
                    b.textContent = origText;
                    notify(err.message || 'Unable to mark request as completed.', 'error');
                }
            }));

            reqBox.querySelectorAll('.org-cr-cancel').forEach(b => b.addEventListener('click', async () => {
                const note = prompt('Optional cancellation reason (allowed within 12 hours):', 'Cancelled by event management team');
                if (note === null) return;
                try {
                    await api(`/api/organizer/casting-requests/${b.dataset.id}/cancel`, {
                        method: 'POST', headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ responseNote: note })
                    });
                    notify('Request cancelled.');
                    loadCastingRequests();
                } catch (err) {
                    notify(err.message || 'Cannot cancel request after 12 hours.', 'error');
                }
            }));

            reqBox.querySelectorAll('.org-cr-del').forEach(b => b.addEventListener('click', async () => {
                if (!confirm('Delete this coordination request? This will permanently remove the request and its messages.')) return;
                try {
                    await api(`/api/organizer/casting-requests/${b.dataset.id}`, { method: 'DELETE' });
                    notify('Request deleted.');
                    loadCastingRequests();
                } catch (err) {
                    notify(err.message || 'Unable to delete request.', 'error');
                }
            }));

            reqBox.querySelectorAll('.org-cr-chat').forEach(b => b.addEventListener('click', async () => {
                const reqItem = reqs.find(x => String(x.id) === String(b.dataset.id));
                const renderCoordDetailModal = async () => {
                    const [freshReqs, msgs] = await Promise.all([
                        api('/api/organizer/casting-requests').catch(() => reqs),
                        api(`/api/organizer/casting-requests/${b.dataset.id}/messages`).catch(() => [])
                    ]);
                    const r = freshReqs.find(x => String(x.id) === String(b.dataset.id)) || reqItem;
                    const meetTime = r?.meetingScheduledAt ? String(r.meetingScheduledAt).replace('T', ' ').slice(0, 16) : '';
                    const docs = Array.isArray(r?.sharedDocuments) ? r.sharedDocuments : [];
                    openModal(`Coordination Details — ${r?.projectTitle || ''} (${r?.requestCode || ''})`, `
                        <div style="background:#faf8f5;border:1px solid #e7e2d9;border-radius:10px;padding:12px;margin-bottom:12px;font-size:0.86rem;display:grid;gap:5px;">
                            ${r?.hostedEventName ? `<div><strong>🎯 Hosted Event:</strong> ${esc(r.hostedEventName)} ${r.hostedEventDate ? '(' + esc(r.hostedEventDate) + ')' : ''}</div>` : ''}
                            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                                <div><strong>From Studio:</strong> ${esc(r?.companyName || 'Casting Studio')} · <strong>Type:</strong> ${esc(r?.requestType || '')} · <strong>Status:</strong> ${esc(r?.status || '')}</div>
                                ${r?.companyId ? `<button type="button" id="org-cr-modal-explore" class="btn-sm btn-secondary" data-company-id="${r.companyId}">🏢 Explore About ${esc(r?.companyName || 'Company')} →</button>` : ''}
                            </div>
                            <div><strong>Shoot Dates:</strong> ${esc(r?.shootingStartDate || 'TBD')} → ${esc(r?.shootingEndDate || 'TBD')} · <strong>Location:</strong> ${esc(r?.location || 'TBD')}${r?.locationType === 'EVENT_OWN_LOCATION' ? ' <span class="pill" style="background:#fef3c7;color:#92400e;">Your Event Own Location — Please share location</span>' : (r?.locationType === 'OUR_LAND' ? ' <span class="pill" style="background:#e0f2fe;color:#075985;">Our Land (Casting Company Decided)</span>' : '')}</div>
                            ${meetTime ? `<div><strong>📅 Meeting Scheduled:</strong> ${esc(meetTime)}</div>` : ''}
                            ${r?.meetingLinkOrPlace ? `<div><strong>🔗 Meeting Link / Venue:</strong> ${formatMeetingLinkHtml(r.meetingLinkOrPlace)}</div>` : ''}
                            ${r?.venueRequirements ? `<div><strong>Venue &amp; Arrangements:</strong> ${esc(r.venueRequirements)}</div>` : ''}
                            ${r?.requirements ? `<div><strong>Additional Notes:</strong> ${esc(r.requirements)}</div>` : ''}
                            ${r?.projectDetailsSnapshot ? `<div><strong>Project Summary:</strong> ${esc(r.projectDetailsSnapshot)}</div>` : ''}
                        </div>
                        <div style="margin-bottom:12px;">
                            <strong style="font-size:0.86rem;">Shared Documents (${docs.length})</strong>
                            <div style="display:flex;gap:8px;flex-wrap:wrap;margin:6px 0;">
                                ${docs.length ? docs.map((d, idx) => `<a href="${esc(d)}" target="_blank" rel="noopener noreferrer" class="btn-sm btn-secondary" style="text-decoration:none;">📄 Document ${idx + 1} ↗</a>`).join('') : '<span class="brand-subtitle">No documents shared yet.</span>'}
                            </div>
                            <form id="org-cr-doc-form" style="display:flex;gap:8px;align-items:center;margin-top:6px;">
                                <input type="file" name="file" required style="font-size:0.82rem;">
                                <button type="submit" class="btn-sm btn-secondary">Upload Doc</button>
                            </form>
                        </div>
                        <div style="margin-bottom:10px;">
                            <strong style="font-size:0.86rem;">Messages (${msgs.length})</strong>
                            <div style="max-height:200px;overflow-y:auto;margin:6px 0;padding:8px;background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;display:grid;gap:6px;">
                                ${msgs.length ? msgs.map(m => `
                                    <div style="padding:6px 8px;border-radius:6px;background:${m.senderRole === 'EVENT_MANAGER' ? '#fff1f2' : '#ffffff'};border:1px solid #e2e8f0;font-size:0.82rem;">
                                        <strong>${esc(m.senderName)}</strong> <small style="color:#64748b;">(${esc(m.senderRole)} · ${esc((m.sentAt || '').replace('T', ' ').slice(0, 16))})</small>
                                        <div>${esc(m.messageText)}</div>
                                    </div>`).join('') : '<span class="brand-subtitle">No messages yet.</span>'}
                            </div>
                            <form id="org-cr-msg-form" style="display:flex;gap:8px;">
                                <input id="org-cr-msg-inp" type="text" required placeholder="Reply to Casting Company..." style="flex:1;padding:8px;border:1px solid #cbd5e1;border-radius:8px;">
                                <button type="submit" class="btn-sm btn-primary">Send Reply</button>
                            </form>
                        </div>
                    `);
                    document.getElementById('org-cr-modal-explore')?.addEventListener('click', async (ev) => {
                        const cid = Number(ev.currentTarget.dataset.companyId);
                        if (window.EWCastingShowcase?.openStudioProfileById && cid) {
                            try {
                                await window.EWCastingShowcase.openStudioProfileById(cid);
                            } catch (err) {
                                notify(err.message || 'Unable to load casting company profile.', 'error');
                            }
                        }
                    });
                    document.getElementById('org-cr-doc-form')?.addEventListener('submit', async (ev) => {
                        ev.preventDefault();
                        const fd = new FormData(ev.target);
                        await api(`/api/organizer/casting-requests/${b.dataset.id}/documents`, { method: 'POST', body: fd });
                        notify('Document uploaded to Coordination Request.');
                        await renderCoordDetailModal();
                        loadCastingRequests();
                    });
                    document.getElementById('org-cr-msg-form')?.addEventListener('submit', async (ev) => {
                        ev.preventDefault();
                        const txt = document.getElementById('org-cr-msg-inp').value.trim();
                        if (!txt) return;
                        await api(`/api/organizer/casting-requests/${b.dataset.id}/messages`, {
                            method: 'POST', headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ messageText: txt })
                        });
                        notify('Message sent to Casting Company.');
                        await renderCoordDetailModal();
                        loadCastingRequests();
                    });
                };
                await renderCoordDetailModal();
            }));
        } catch (err) {
            reqBox.innerHTML = `<p style="color:#991b1b;">${esc(err.message)}</p>`;
        }
    }
    document.getElementById('org-casting-req-refresh')?.addEventListener('click', loadCastingRequests);

    function loadCastingStudios(forceRefresh = false) {
        loadCastingRequests();
        const box = document.getElementById('org-casting-studios-list');
        if (box && window.EWCastingShowcase) {
            window.EWCastingShowcase.renderStudiosGrid(box, {
                forceRefresh,
                searchQuery: document.getElementById('org-studio-search')?.value || ''
            });
        }
    }
    document.getElementById('org-studio-refresh')?.addEventListener('click', () => loadCastingStudios(true));
    document.getElementById('org-studio-search')?.addEventListener('input', () => loadCastingStudios(false));

    async function loadCoordinationRequestsModule(cfg) {
        const reqBox = document.getElementById(cfg.listId);
        if (!reqBox) return;
        try {
            const reqs = await api(cfg.apiBase);
            reqBox.innerHTML = reqs.length ? reqs.map(r => {
                const meetTime = r.meetingScheduledAt ? String(r.meetingScheduledAt).replace('T', ' ').slice(0, 16) : '';
                const docs = Array.isArray(r.sharedDocuments) ? r.sharedDocuments : [];
                const st = String(r.status || '').toUpperCase();
                const isActive = ['PENDING', 'QUOTED', 'ACCEPTED', 'IN_PROGRESS'].includes(st);
                const deadlineMs = r.cancelDeadline ? Date.parse(r.cancelDeadline) : NaN;
                const within12h = Number.isFinite(deadlineMs) ? (Date.now() <= deadlineMs) : (r.canCancel !== false);
                const canCancel = isActive && (r.canCancel !== undefined ? Boolean(r.canCancel) && within12h : within12h);
                const cancelDeadlineText = Number.isFinite(deadlineMs) ? new Date(deadlineMs).toLocaleString() : '';
                const grandTotal = Number(r.grandTotal || 0);
                const advAmt = Number(r.advanceAmount || 0);
                const paidAmt = Number(r.paidAmount || 0);
                const paySt = String(r.paymentStatus || 'PENDING').toUpperCase();
                const companyId = cfg.requesterRole === 'PRODUCTION_HOUSE'
                    ? (r.productionHouseId || r.requesterCompanyId || r.companyId)
                    : (r.companyId || r.requesterCompanyId);
                const companyName = r.companyName || r.requesterCompanyName || cfg.companyLabel;
                const verifiedText = r.requesterVerifiedBadge || cfg.verifiedLabel;
                return `<div class="panel-card" style="margin-bottom:10px;border:1px solid #e7e1d6;background:#faf8f4;">
                    <div style="display:flex;justify-content:space-between;gap:10px;flex-wrap:wrap;align-items:flex-start;">
                        <div style="display:flex;gap:12px;align-items:flex-start;flex:1;min-width:240px;">
                            ${r.hostedEventImageUrl ? `<img src="${esc(r.hostedEventImageUrl)}" alt="${esc(r.hostedEventName)}" style="width:68px;height:58px;object-fit:cover;border-radius:8px;flex-shrink:0;">` : ''}
                            <div>
                                <div><strong>${esc(r.projectTitle)}</strong> <small>(${esc(r.requestCode)})</small></div>
                                ${r.hostedEventName ? `<div style="font-size:0.84rem; color:#9f1239; font-weight:600; margin-top:2px;">🎯 Hosted Event: ${esc(r.hostedEventName)}${r.hostedEventDate ? ' (' + esc(r.hostedEventDate) + ')' : ''}</div>` : ''}
                                <div style="font-size:0.85rem; color:#555; margin-top:2px;">
                                    From: <strong>${esc(companyName)}</strong>
                                    ${r.requesterVerified !== false ? `<span class="pill" style="background:#dcfce7;color:#166534;">✓ ${esc(verifiedText)}</span>` : ''}
                                    · Type: <strong>${esc(r.requestType || r.serviceCategory || '')}</strong> · Status: <span class="pill">${esc(r.status)}</span>
                                    ${st === 'COMPLETED' ? ` <span class="pill" style="background:#dcfce7;color:#166534;">${r.autoCompleted ? 'Auto-Completed (Date Expired) • Slot Open' : 'Slot Open for Booking'}</span>` : ''}
                                </div>
                                ${r.projectDetailsSnapshot ? `<div style="font-size:0.8rem; color:#64748b; margin-top:3px;"><strong>Project Brief:</strong> ${esc(r.projectDetailsSnapshot)}</div>` : ''}
                                ${(r.venueRequirements || r.requestDetails) ? `<div style="font-size:0.84rem; margin-top:5px;"><strong>Arrangement Requirements:</strong> ${esc(r.venueRequirements || r.requestDetails)}</div>` : ''}
                                ${r.requirements ? `<div style="font-size:0.83rem; color:#475569; margin-top:3px;"><strong>Additional Notes:</strong> ${esc(r.requirements)}</div>` : ''}
                                <div style="font-size:0.82rem; color:#64748b; margin-top:4px;">
                                    ${(r.shootingDatesSummary || r.shootingStartDate || r.shootingDates) ? `📆 Shoot Dates: <strong>${esc(r.shootingDatesSummary || r.shootingDates || (r.shootingStartDate + (r.shootingEndDate ? ' → ' + r.shootingEndDate : '')))}</strong> · ` : ''}
                                    📍 Location: <strong>${esc(r.location || 'TBD')}</strong>
                                    ${r.locationType === 'EVENT_OWN_LOCATION' ? ' <span class="pill" style="background:#fef3c7;color:#92400e;">Your Event Own Location · Share Requested</span>' : (r.locationType === 'OUR_LAND' ? ` <span class="pill" style="background:#e0f2fe;color:#075985;">Our Land (${esc(cfg.companyLabel)} Decided)</span>` : '')}
                                </div>
                                ${(meetTime || r.meetingLinkOrPlace) ? `
                                    <div style="margin-top:4px;font-size:0.82rem;color:#334155;">
                                        ${meetTime ? `<span>🗓 <strong>Meeting:</strong> ${esc(meetTime)}</span>` : ''}
                                        ${r.meetingLinkOrPlace ? `<div style="margin-top:2px;">🔗 <strong>Meeting Link / Venue:</strong> ${formatMeetingLinkHtml(r.meetingLinkOrPlace)}</div>` : ''}
                                    </div>` : ''}
                                ${(grandTotal > 0 || r.contractId) ? `
                                    <div style="margin-top:8px; padding:9px 11px; border-radius:8px; background:${st === 'QUOTED' ? '#fff7ed' : '#f0fdf4'}; border:1px solid ${st === 'QUOTED' ? '#fed7aa' : '#bbf7d0'}; font-size:0.82rem;">
                                        <div><strong>💰 Quote Sent:</strong> Total ₹${grandTotal.toLocaleString('en-IN')} · <strong>Advance Required:</strong> ₹${advAmt.toLocaleString('en-IN')} · <strong>Paid:</strong> ₹${paidAmt.toLocaleString('en-IN')} <span class="pill">${esc(paySt)}</span> ${r.contractId ? `<span class="pill" style="background:${r.contractSigned ? '#dcfce7' : '#fef3c7'};color:${r.contractSigned ? '#166534' : '#92400e'};">${r.contractSigned ? `✅ Contract Signed (${esc(r.contractNumber)})` : `⏳ Contract Sent (${esc(r.contractNumber)})`}</span>` : `<span class="pill">📄 No Contract Yet</span>`}</div>
                                        ${r.quoteValidUntil ? `<div style="margin-top:2px; color:#64748b;">Valid Until: ${esc(r.quoteValidUntil)}${r.razorpayPaymentId ? ` · Razorpay Ref: <code>${esc(r.razorpayPaymentId)}</code>` : ''}</div>` : ''}
                                        ${st === 'QUOTED' ? `<div style="margin-top:3px; color:#b45309; font-weight:600;">⏳ Quote sent — waiting for ${esc(cfg.companyLabel)} to pay Advance or Full Amount to accept.</div>` : ''}
                                        ${r.quoteNotes ? `<div style="margin-top:2px; color:#475569;">Terms: ${esc(r.quoteNotes)}</div>` : ''}
                                    </div>` : ''}
                            </div>
                        </div>
                        <div class="btn-row" style="align-items:flex-start;">
                            ${companyId ? `<button type="button" class="btn-sm btn-secondary org-coord-explore" data-company-id="${companyId}">🏢 Explore About Company</button>` : ''}
                            ${(st === 'PENDING' || st === 'QUOTED') ? `
                                <button type="button" class="btn-sm btn-primary org-coord-quote" data-id="${r.id}">${st === 'QUOTED' ? 'Update Quote' : 'Send Quote'}</button>
                                ${grandTotal > 0 && !r.contractId ? `<button type="button" class="btn-sm btn-primary org-coord-contract" data-id="${r.id}">📄 Create Contract</button>` : ''}
                                ${r.contractId && !r.contractSigned ? `<button type="button" class="btn-sm btn-primary org-coord-sign" data-id="${r.id}">✍️ Sign Contract</button>` : ''}
                                <button type="button" class="btn-sm btn-secondary org-coord-act" data-id="${r.id}" data-act="REJECTED">Reject</button>` : ''}
                            ${(st === 'ACCEPTED' || st === 'IN_PROGRESS') ? `
                                <button type="button" class="btn-sm btn-success org-coord-complete" data-id="${r.id}" title="Mark work completed early so anyone can book this slot">Completed</button>` : ''}
                            ${isActive ? (canCancel
                                ? `<button type="button" class="btn-sm btn-secondary org-coord-cancel" data-id="${r.id}" title="${cancelDeadlineText ? 'Cancel allowed within 12 hrs (until ' + esc(cancelDeadlineText) + ')' : 'Cancel within 12 hours'}">Cancel</button>`
                                : `<button type="button" class="btn-sm btn-secondary" disabled style="opacity:0.55; cursor:not-allowed;" title="Cannot cancel after 12 hours">Cancel (12h Expired)</button>`) : ''}
                            <button type="button" class="btn-sm btn-danger org-coord-del" data-id="${r.id}">Delete</button>
                            <button type="button" class="btn-sm btn-secondary org-coord-chat" data-id="${r.id}">Details, Chat &amp; Docs (${docs.length})</button>
                        </div>
                    </div>
                </div>`;
            }).join('') : `<p style="color:#666;">${esc(cfg.emptyMessage)}</p>`;

            reqBox.querySelectorAll('.org-coord-explore').forEach(b => b.addEventListener('click', async () => {
                try {
                    await cfg.openProfileById(Number(b.dataset.companyId));
                } catch (err) {
                    notify(err.message || `Unable to load ${cfg.companyLabel.toLowerCase()} profile.`, 'error');
                }
            }));

            reqBox.querySelectorAll('.org-coord-quote').forEach(b => b.addEventListener('click', () => {
                const reqItem = reqs.find(x => String(x.id) === String(b.dataset.id));
                if (!reqItem) return;
                const defaultBase = Number(reqItem.quotedAmount || 25000);
                const defaultTax = Number(reqItem.taxAmount || Math.round(defaultBase * 0.03));
                const defaultAdv = Number(reqItem.advanceAmount || Math.round((defaultBase + defaultTax) * 0.25));
                const defaultValid = reqItem.quoteValidUntil || new Date(Date.now() + 7 * 86400000).toISOString().slice(0, 10);
                const compName = reqItem.companyName || reqItem.requesterCompanyName || cfg.companyLabel;
                openModal(`Send Quote & Advance Terms — ${esc(reqItem.requestCode)}`, `
                    <form id="org-coord-quote-form" style="display:grid; gap:12px;">
                        <div style="font-size:0.86rem; background:#f8fafc; border:1px solid #e2e8f0; border-radius:8px; padding:10px;">
                            <div><strong>${esc(reqItem.projectTitle)}</strong> · From: <strong>${esc(compName)}</strong></div>
                            <div style="color:#64748b; margin-top:3px;">Once the ${esc(cfg.companyLabel)} pays the advance amount, this request will be accepted automatically.</div>
                        </div>
                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
                            <div class="field-group">
                                <label>Quoted Amount (₹) *</label>
                                <input type="number" id="ocq-base" min="1" step="0.01" required value="${defaultBase}">
                            </div>
                            <div class="field-group">
                                <label>Tax / GST (₹)</label>
                                <input type="number" id="ocq-tax" min="0" step="0.01" value="${defaultTax}">
                            </div>
                        </div>
                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
                            <div class="field-group">
                                <label>Advance Payment Required (₹) *</label>
                                <input type="number" id="ocq-adv" min="1" step="0.01" required value="${defaultAdv}">
                            </div>
                            <div class="field-group">
                                <label>Valid Until *</label>
                                <input type="date" id="ocq-valid" required value="${esc(defaultValid)}">
                            </div>
                        </div>
                        <div id="ocq-total-preview" style="font-size:0.86rem; font-weight:700; color:#9f1239; background:#fff1f2; border:1px solid #fecdd3; border-radius:8px; padding:8px 10px;">
                            Grand Total: ₹${(defaultBase + defaultTax).toLocaleString('en-IN')} · Advance Required: ₹${defaultAdv.toLocaleString('en-IN')}
                        </div>
                        ${reqItem.locationType === 'EVENT_OWN_LOCATION' ? `
                            <div class="field-group">
                                <label>Event Location / Venue Address (Optional)</label>
                                <input type="text" id="ocq-loc" value="${esc(reqItem.location || '')}" placeholder="Share venue address for ${esc(cfg.companyLabel)}">
                            </div>` : ''}
                        <div class="field-group">
                            <label>Quote Notes / Advance Terms</label>
                            <textarea id="ocq-notes" rows="3" placeholder="Mention package inclusions, advance payment terms, balance schedule...">${esc(reqItem.quoteNotes || '')}</textarea>
                        </div>
                        <div style="display:flex; justify-content:flex-end; gap:8px;">
                            <button type="button" class="btn-sm btn-secondary" onclick="document.getElementById('org-modal').hidden=true;">Cancel</button>
                            <button type="submit" id="ocq-submit-btn" class="btn-sm btn-primary">Send Quote to ${esc(cfg.companyLabel)}</button>
                        </div>
                    </form>
                `);
                const baseEl = document.getElementById('ocq-base');
                const taxEl = document.getElementById('ocq-tax');
                const advEl = document.getElementById('ocq-adv');
                const prevEl = document.getElementById('ocq-total-preview');
                const syncPreview = () => {
                    const bVal = Number(baseEl?.value || 0);
                    const tVal = Number(taxEl?.value || 0);
                    const aVal = Number(advEl?.value || 0);
                    if (prevEl) {
                        prevEl.textContent = `Grand Total: ₹${Math.max(0, bVal + tVal).toLocaleString('en-IN')} · Advance Required: ₹${aVal.toLocaleString('en-IN')}`;
                    }
                };
                baseEl?.addEventListener('input', syncPreview);
                taxEl?.addEventListener('input', syncPreview);
                advEl?.addEventListener('input', syncPreview);

                document.getElementById('org-coord-quote-form')?.addEventListener('submit', async (ev) => {
                    ev.preventDefault();
                    const btn = document.getElementById('ocq-submit-btn');
                    if (btn) { btn.disabled = true; btn.textContent = 'Sending...'; }
                    try {
                        const payload = {
                            quotedAmount: Number(baseEl?.value || 0),
                            taxAmount: Number(taxEl?.value || 0),
                            advanceAmount: Number(advEl?.value || 0),
                            validUntil: document.getElementById('ocq-valid')?.value || '',
                            quoteNotes: document.getElementById('ocq-notes')?.value?.trim() || ''
                        };
                        const locInput = document.getElementById('ocq-loc');
                        if (locInput && locInput.value.trim()) payload.location = locInput.value.trim();
                        await api(`${cfg.apiBase}/${reqItem.id}/quote`, {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify(payload)
                        });
                        document.getElementById('org-modal').hidden = true;
                        notify('Quote & advance payment terms sent! Request will accept automatically once advance is paid.');
                        cfg.refreshFn();
                    } catch (err) {
                        if (btn) { btn.disabled = false; btn.textContent = `Send Quote to ${cfg.companyLabel}`; }
                        notify(err.message || 'Unable to send quote.', 'error');
                    }
                });
            }));

            reqBox.querySelectorAll('.org-coord-contract').forEach(b => b.addEventListener('click', async () => {
                try {
                    await api(`${cfg.apiBase}/${b.dataset.id}/contract`, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({})
                    });
                    notify(`Contract created & sent to ${cfg.companyLabel}!`);
                    cfg.refreshFn();
                } catch (err) {
                    notify(err.message || 'Unable to create contract.', 'error');
                }
            }));

            reqBox.querySelectorAll('.org-coord-sign').forEach(b => b.addEventListener('click', async () => {
                try {
                    await api(`${cfg.apiBase}/${b.dataset.id}/contract/sign`, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({})
                    });
                    notify(`Contract signed! ${cfg.companyLabel} can now proceed with advance payment.`);
                    cfg.refreshFn();
                } catch (err) {
                    notify(err.message || 'Unable to sign contract.', 'error');
                }
            }));

            reqBox.querySelectorAll('.org-coord-act').forEach(b => b.addEventListener('click', async () => {
                try {
                    await api(`${cfg.apiBase}/${b.dataset.id}/respond`, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ status: b.dataset.act })
                    });
                    notify(`Request updated: ${b.dataset.act}`);
                    cfg.refreshFn();
                } catch (err) {
                    notify(err.message || 'Unable to update request.', 'error');
                }
            }));

            reqBox.querySelectorAll('.org-coord-complete').forEach(b => b.addEventListener('click', async () => {
                if (!confirm('Mark this coordination request as COMPLETED? This immediately frees your date slot for new bookings.')) return;
                try {
                    await api(`${cfg.apiBase}/${b.dataset.id}/complete`, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({})
                    });
                    notify('Request marked COMPLETED! Your date slot is now open for new bookings.');
                    cfg.refreshFn();
                } catch (err) {
                    notify(err.message || 'Unable to mark request as completed.', 'error');
                }
            }));

            reqBox.querySelectorAll('.org-coord-cancel').forEach(b => b.addEventListener('click', async () => {
                const reason = prompt('Reason for cancellation (only allowed within 12 hours):', 'Schedule conflict');
                if (reason === null) return;
                try {
                    await api(`${cfg.apiBase}/${b.dataset.id}/cancel`, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ reason })
                    });
                    notify('Request cancelled successfully.');
                    cfg.refreshFn();
                } catch (err) {
                    notify(err.message || 'Cannot cancel request after 12 hours.', 'error');
                }
            }));

            reqBox.querySelectorAll('.org-coord-del').forEach(b => b.addEventListener('click', async () => {
                if (!confirm('Delete this coordination request from your list?')) return;
                try {
                    await api(`${cfg.apiBase}/${b.dataset.id}`, { method: 'DELETE' });
                    notify('Request removed.');
                    cfg.refreshFn();
                } catch (err) {
                    notify(err.message || 'Unable to delete request.', 'error');
                }
            }));

            reqBox.querySelectorAll('.org-coord-chat').forEach(b => b.addEventListener('click', async () => {
                try {
                    const [freshList, msgs] = await Promise.all([
                        api(cfg.apiBase).catch(() => reqs),
                        api(`${cfg.apiBase}/${b.dataset.id}/messages`).catch(() => [])
                    ]);
                    const r = (freshList || reqs).find(x => String(x.id) === String(b.dataset.id));
                    const meetTime = r?.meetingScheduledAt ? String(r.meetingScheduledAt).replace('T', ' ').slice(0, 16) : '';
                    const docs = Array.isArray(r?.sharedDocuments) ? r.sharedDocuments : [];
                    const companyId = cfg.requesterRole === 'PRODUCTION_HOUSE'
                        ? (r?.productionHouseId || r?.requesterCompanyId || r?.companyId)
                        : (r?.companyId || r?.requesterCompanyId);
                    const compName = r?.companyName || r?.requesterCompanyName || cfg.companyLabel;
                    openModal(`Coordination Details — ${r?.projectTitle || ''} (${r?.requestCode || ''})`, `
                        <div style="display:grid;gap:8px;font-size:0.86rem;background:#faf8f4;padding:12px;border-radius:10px;border:1px solid #e7e1d6;margin-bottom:12px;">
                            ${r?.hostedEventName ? `<div><strong>🎯 Hosted Event:</strong> ${esc(r.hostedEventName)} ${r.hostedEventDate ? '(' + esc(r.hostedEventDate) + ')' : ''}</div>` : ''}
                            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                                <div><strong>From ${esc(cfg.companyLabel)}:</strong> ${esc(compName)}${r?.requesterVerified !== false ? ` <span class="pill" style="background:#dcfce7;color:#166534;">✓ ${esc(r?.requesterVerifiedBadge || cfg.verifiedLabel)}</span>` : ''} · <strong>Type:</strong> ${esc(r?.requestType || '')} · <strong>Status:</strong> ${esc(r?.status || '')}</div>
                                ${companyId ? `<button type="button" id="org-coord-modal-explore" class="btn-sm btn-secondary" data-company-id="${companyId}">🏢 Explore About ${esc(compName)} →</button>` : ''}
                            </div>
                            <div><strong>Shoot Dates:</strong> ${esc(r?.shootingStartDate || 'TBD')} → ${esc(r?.shootingEndDate || 'TBD')} · <strong>Location:</strong> ${esc(r?.location || 'TBD')}${r?.locationType === 'EVENT_OWN_LOCATION' ? ' <span class="pill" style="background:#fef3c7;color:#92400e;">Your Event Own Location — Please share location</span>' : (r?.locationType === 'OUR_LAND' ? ` <span class="pill" style="background:#e0f2fe;color:#075985;">Our Land (${esc(cfg.companyLabel)} Decided)</span>` : '')}</div>
                            ${(meetTime || r?.meetingLinkOrPlace) ? `<div><strong>🗓 Meeting:</strong> ${esc(meetTime || 'Scheduled')}</div>` : ''}
                            ${r?.meetingLinkOrPlace ? `<div><strong>🔗 Meeting Link / Venue:</strong> ${formatMeetingLinkHtml(r.meetingLinkOrPlace)}</div>` : ''}
                            ${Number(r?.grandTotal || 0) > 0 ? `<div><strong>💰 Quoted:</strong> ₹${Number(r.grandTotal).toLocaleString('en-IN')} (Advance Required: ₹${Number(r.advanceAmount || 0).toLocaleString('en-IN')} · Paid: ₹${Number(r.paidAmount || 0).toLocaleString('en-IN')} · ${esc(r.paymentStatus || 'PENDING')})</div>` : ''}
                            ${r?.venueRequirements ? `<div><strong>Venue &amp; Arrangements:</strong> ${esc(r.venueRequirements)}</div>` : ''}
                            ${r?.requirements ? `<div><strong>Additional Notes:</strong> ${esc(r.requirements)}</div>` : ''}
                            ${r?.projectDetailsSnapshot ? `<div><strong>Project Summary:</strong> ${esc(r.projectDetailsSnapshot)}</div>` : ''}
                        </div>
                        <div style="margin-bottom:12px;">
                            <div style="font-size:0.84rem;font-weight:700;margin-bottom:6px;">Shared Documents (${docs.length})</div>
                            <div style="display:flex;flex-wrap:wrap;gap:6px;margin-bottom:8px;">
                                ${docs.length ? docs.map((d, idx) => `<a href="${esc(d)}" target="_blank" rel="noopener noreferrer" class="btn-sm btn-secondary" style="text-decoration:none;">📄 Document ${idx + 1} ↗</a>`).join('') : '<span class="brand-subtitle">No documents shared yet.</span>'}
                            </div>
                            <form id="org-coord-doc-form" style="display:flex;gap:8px;align-items:center;margin-top:6px;">
                                <input type="file" name="file" required style="font-size:0.82rem;">
                                <button type="submit" class="btn-sm btn-secondary">Upload Doc</button>
                            </form>
                        </div>
                        <div style="border-top:1px solid #e7e1d6;padding-top:10px;">
                            <div style="font-size:0.84rem;font-weight:700;margin-bottom:6px;">Messages with ${esc(cfg.companyLabel)}</div>
                            <div style="max-height:220px;overflow-y:auto;display:grid;gap:8px;margin-bottom:10px;">
                                ${msgs.length ? msgs.map(m => `<div style="padding:8px 10px;border-radius:8px;background:#f8fafc;"><strong>${esc(m.senderName)} (${esc(m.senderRole)})</strong><div>${esc(m.messageText)}</div></div>`).join('') : '<p class="brand-subtitle">No messages yet.</p>'}
                            </div>
                            <form id="org-coord-msg-form" style="display:flex;gap:8px;">
                                <input id="org-coord-msg-inp" type="text" required placeholder="Reply to ${esc(cfg.companyLabel)}..." style="flex:1;padding:8px;border:1px solid #cbd5e1;border-radius:8px;">
                                <button type="submit" class="btn-sm btn-primary">Send Reply</button>
                            </form>
                        </div>
                    `);
                    document.getElementById('org-coord-modal-explore')?.addEventListener('click', async (ev) => {
                        const cid = Number(ev.currentTarget.dataset.companyId);
                        if (cid) {
                            try {
                                await cfg.openProfileById(cid);
                            } catch (err) {
                                notify(err.message || `Unable to load ${cfg.companyLabel.toLowerCase()} profile.`, 'error');
                            }
                        }
                    });
                    document.getElementById('org-coord-doc-form')?.addEventListener('submit', async (ev) => {
                        ev.preventDefault();
                        const fd = new FormData(ev.target);
                        await api(`${cfg.apiBase}/${b.dataset.id}/documents`, { method: 'POST', body: fd });
                        document.getElementById('org-modal').hidden = true;
                        notify(`Document shared with ${cfg.companyLabel}.`);
                        cfg.refreshFn();
                    });
                    document.getElementById('org-coord-msg-form')?.addEventListener('submit', async (ev) => {
                        ev.preventDefault();
                        const txt = document.getElementById('org-coord-msg-inp').value.trim();
                        if (!txt) return;
                        await api(`${cfg.apiBase}/${b.dataset.id}/messages`, {
                            method: 'POST', headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ messageText: txt })
                        });
                        document.getElementById('org-modal').hidden = true;
                        notify(`Message sent to ${cfg.companyLabel}.`);
                        cfg.refreshFn();
                    });
                } catch (err) {
                    notify(err.message, 'error');
                }
            }));
        } catch (err) {
            reqBox.innerHTML = `<p style="color:#991b1b;">${esc(err.message)}</p>`;
        }
    }

    async function loadProductionRequests() {
        return loadCoordinationRequestsModule({
            listId: 'org-prod-requests-list',
            apiBase: '/api/organizer/production-requests',
            requesterRole: 'PRODUCTION_HOUSE',
            companyLabel: 'Production Company',
            verifiedLabel: 'Verified Production Company',
            emptyMessage: 'No incoming requests from Production Companies yet.',
            refreshFn: () => {
                loadProductionRequests();
                loadOverview().catch(() => {});
            },
            openProfileById: (cid) => window.EWCastingShowcase?.openProductionCompanyProfileById?.(cid)
        });
    }

    function loadProductionRequestsView(forceRefresh = false) {
        loadProductionRequests();
        const box = document.getElementById('org-prod-companies-list');
        if (box && window.EWCastingShowcase?.renderProductionCompaniesGrid) {
            window.EWCastingShowcase.renderProductionCompaniesGrid(box, {
                forceRefresh,
                searchQuery: document.getElementById('org-prod-co-search')?.value || ''
            });
        }
    }
    document.getElementById('org-prod-req-refresh')?.addEventListener('click', loadProductionRequests);
    document.getElementById('org-prod-co-refresh')?.addEventListener('click', () => loadProductionRequestsView(true));
    document.getElementById('org-prod-co-search')?.addEventListener('input', () => loadProductionRequestsView(false));

    // 2. PROFILE
    async function loadProfile() {
        const p = await api('/api/organizer/profile');
        document.getElementById('op-company').value = p.companyName || '';
        document.getElementById('op-spec').value = p.specialization || '';
        document.getElementById('op-email').value = p.email || '';
        document.getElementById('op-phone').value = p.contactNumber || '';
        document.getElementById('op-country').value = p.country || 'India';
        document.getElementById('op-state').value = p.state || '';
        document.getElementById('op-city').value = p.city || '';
        document.getElementById('op-area').value = p.area || '';
        document.getElementById('op-address').value = p.address || '';
        document.getElementById('op-web').value = p.website || '';
        document.getElementById('op-social').value = p.socialLinks || '';
        document.getElementById('op-budget-min').value = p.budgetMin ?? '';
        document.getElementById('op-budget-max').value = p.budgetMax ?? '';
        document.getElementById('op-bio').value = p.bio || '';
        document.getElementById('op-about').value = p.aboutUs || '';
        document.getElementById('op-ver-badge').textContent = p.verificationStatus || 'APPROVED';
        document.getElementById('op-ver-info').textContent = `${p.organizationName || ''} • ${p.documentType || 'Verified'} (${p.documentNumber || 'N/A'})`;
    }
    document.getElementById('org-profile-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const minVal = document.getElementById('op-budget-min').value;
        const maxVal = document.getElementById('op-budget-max').value;
        const budgetMin = minVal !== '' ? Number(minVal) : null;
        const budgetMax = maxVal !== '' ? Number(maxVal) : null;
        if (budgetMin !== null && budgetMax !== null && budgetMax < budgetMin) {
            notify('Maximum event budget must be greater than or equal to minimum budget.', 'error');
            return;
        }
        try {
            await api('/api/organizer/profile', {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    companyName: document.getElementById('op-company').value,
                    specialization: document.getElementById('op-spec').value,
                    email: document.getElementById('op-email').value,
                    contactNumber: document.getElementById('op-phone').value,
                    country: document.getElementById('op-country').value,
                    state: document.getElementById('op-state').value,
                    city: document.getElementById('op-city').value,
                    area: document.getElementById('op-area').value,
                    address: document.getElementById('op-address').value,
                    website: document.getElementById('op-web').value,
                    socialLinks: document.getElementById('op-social').value,
                    budgetMin,
                    budgetMax,
                    bio: document.getElementById('op-bio').value,
                    aboutUs: document.getElementById('op-about').value
                })
            });
            notify('Organizer profile saved.');
        } catch (err) { notify(err.message, 'error'); }
    });

    // 3. POSTS (PHOTOS + VIDEOS SUPPORTED)
    function renderPostMediaHtml(p) {
        if (!p.mediaUrl) return '';
        if (p.isVideo) {
            const url = String(p.mediaUrl);
            if (/\.(mp4|webm|ogg|mov|m4v)(\?.*)?$/i.test(url) || url.startsWith('/api/organizer/media/')) {
                return `<video controls style="width:100%;max-height:190px;border-radius:10px;background:#000;margin-bottom:0.55rem;" src="${esc(url)}"></video>`;
            }
            return `<div style="margin-bottom:0.55rem;"><a href="${esc(url)}" target="_blank" rel="noopener noreferrer" class="btn-sm btn-secondary" style="text-decoration:none;">🎬 Watch Post Video ↗</a></div>`;
        }
        return `<img src="${esc(p.mediaUrl)}" alt="${esc(p.title || 'Post')}" style="width:100%;max-height:190px;object-fit:cover;border-radius:10px;margin-bottom:0.55rem;">`;
    }

    function parsePromoComment(cm) {
        const raw = String(cm || '');
        const idx = raw.indexOf(':');
        if (idx > 0 && idx < 80) {
            return { author: raw.slice(0, idx).trim(), text: raw.slice(idx + 1).trim() };
        }
        return { author: 'Member', text: raw.trim() };
    }

    function buildPromoPostCardInnerHtml(p, isPreview) {
        const comments = Array.isArray(p.comments) ? p.comments : [];
        const targetLabel = p.targetDashboards || 'ALL';
        const avg = Number(p.avgRating || 0);
        const rCount = Number(p.ratingCount || 0);
        const ratingBadge = rCount > 0
            ? `<span class="ew-promo-glass-pill rating">★ ${avg.toFixed(1)} (${rCount})</span>`
            : `<span class="ew-promo-glass-pill rating">★ No ratings yet</span>`;
        return `
            ${renderPostMediaHtml(p)}
            <div class="ew-promo-badges">
                ${p.pinned ? '<span class="ew-promo-glass-pill pin">📌 Pinned</span>' : ''}
                <span class="ew-promo-glass-pill">${esc(p.category || 'PROMOTIONAL')} • ${esc(p.postType || 'ANNOUNCEMENT')}</span>
                ${ratingBadge}
                ${p.broadcasted ? `<span class="ew-promo-glass-pill sent">📢 Sent: ${esc(targetLabel)} (${Number(p.notifiedCount || 0)})</span>` : ''}
            </div>
            <h3>${esc(p.title || 'Event Post')}</h3>
            ${(p.city || p.eventDate || p.tags) ? `<div class="ew-promo-meta">${p.city ? '<span>📍 ' + esc(p.city) + '</span>' : ''}${p.eventDate ? '<span>📅 ' + esc(p.eventDate) + '</span>' : ''}${p.tags ? '<span style="color:#a5b4fc;font-weight:700;">' + esc(p.tags) + '</span>' : ''}</div>` : ''}
            <p>${esc(p.description || '')}</p>
            ${(p.ctaLabel && p.ctaLink) ? `<div><a href="${esc(p.ctaLink)}" target="_blank" rel="noopener" class="btn-sm btn-primary" style="text-decoration:none;">${esc(p.ctaLabel)} ↗</a></div>` : (p.ctaLabel ? `<div><span class="ew-promo-glass-pill">${esc(p.ctaLabel)}</span></div>` : '')}
            <small style="color:#cbd5e1;">By ${esc(p.organizerName || 'Organizer')}</small>
            <div class="ew-promo-stats-grid">
                <div class="ew-promo-stat"><span>👁 Viewed</span><strong>${Number(p.viewsCount || 0)}</strong></div>
                <div class="ew-promo-stat"><span>👍 Liked</span><strong>${Number(p.likesCount || 0)}</strong></div>
                <div class="ew-promo-stat"><span>⭐ Reviews</span><strong>${rCount > 0 ? `${rCount} (★ ${avg.toFixed(1)})` : '0'}</strong></div>
                <div class="ew-promo-stat"><span>💬 Commented</span><strong>${comments.length}</strong></div>
            </div>
            ${isPreview ? '' : `
            <div class="btn-row">
                <button type="button" class="btn-sm btn-secondary p-details">📊 Post Details</button>
                ${p.broadcasted ? '' : '<button type="button" class="btn-sm btn-primary p-bcast">📢 Send to Dashboards</button>'}
                <button type="button" class="btn-sm btn-secondary p-pin">${p.pinned ? 'Unpin' : '📌 Pin'}</button>
                <button type="button" class="btn-sm btn-danger p-del">Delete</button>
            </div>`}
        `;
    }

    function openPostDetailsModal(p) {
        const comments = Array.isArray(p.comments) ? p.comments : [];
        const avg = Number(p.avgRating || 0);
        const rCount = Number(p.ratingCount || 0);
        openModal(`📊 Post Details: ${p.title || 'Event Post'}`, `
            <div style="display:grid;gap:12px;">
                <div style="display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:8px;">
                    <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:10px;text-align:center;">
                        <div style="font-size:11px;color:#64748b;font-weight:700;">👁 Viewed</div>
                        <div style="font-size:18px;font-weight:800;color:#0f172a;">${Number(p.viewsCount || 0)}</div>
                    </div>
                    <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:10px;text-align:center;">
                        <div style="font-size:11px;color:#64748b;font-weight:700;">👍 Liked</div>
                        <div style="font-size:18px;font-weight:800;color:#0f172a;">${Number(p.likesCount || 0)}</div>
                    </div>
                    <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:10px;text-align:center;">
                        <div style="font-size:11px;color:#64748b;font-weight:700;">⭐ Reviews</div>
                        <div style="font-size:18px;font-weight:800;color:#0f172a;">${rCount}${rCount > 0 ? ` <span style="font-size:12px;color:#d97706;">(★ ${avg.toFixed(1)})</span>` : ''}</div>
                    </div>
                    <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:10px;text-align:center;">
                        <div style="font-size:11px;color:#64748b;font-weight:700;">💬 Commented</div>
                        <div style="font-size:18px;font-weight:800;color:#0f172a;">${comments.length}</div>
                    </div>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;font-size:12px;color:#475569;background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:10px 12px;">
                    <span><strong>Category:</strong> ${esc(p.category || 'PROMOTIONAL')}</span>
                    <span>• <strong>Targets:</strong> ${esc(p.targetDashboards || 'ALL')}</span>
                    <span>• <strong>Notified:</strong> ${Number(p.notifiedCount || 0)}</span>
                    ${p.city ? `<span>• <strong>City:</strong> ${esc(p.city)}</span>` : ''}
                    ${p.eventDate ? `<span>• <strong>Date:</strong> ${esc(p.eventDate)}</span>` : ''}
                </div>
                ${comments.length ? `<div>
                    <strong style="font-size:12px;color:#475569;">People Who Commented / Reviewed</strong>
                    <div style="margin-top:6px;display:flex;gap:6px;flex-wrap:wrap;">
                        ${Array.from(new Set(comments.map((cm) => parsePromoComment(cm).author))).map((name) => `<span class="pill" style="background:#eef2ff;color:#3730a3;border-color:#c7d2fe;">👤 ${esc(name)}</span>`).join('')}
                    </div>
                </div>` : ''}
                <div>
                    <strong style="font-size:13px;">Reviews &amp; Comments (${comments.length})</strong>
                    <div style="margin-top:6px;display:grid;gap:6px;max-height:220px;overflow-y:auto;">
                        ${comments.length ? comments.map((cm) => {
                            const { author, text } = parsePromoComment(cm);
                            return `<div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:8px 10px;font-size:13px;"><strong style="color:#1e293b;">👤 ${esc(author)}</strong><div style="color:#334155;margin-top:2px;">${esc(text)}</div></div>`;
                        }).join('') : '<div style="color:#64748b;font-size:13px;">No reviews or comments from other dashboards yet.</div>'}
                    </div>
                </div>
            </div>
        `);
    }

    let cachedPosts = [];
    function renderPostsList() {
        const el = document.getElementById('posts-list');
        if (!el) return;
        const q = (document.getElementById('ps-filter-q')?.value || '').trim().toLowerCase();
        const cat = (document.getElementById('ps-filter-cat')?.value || 'ALL').toUpperCase();
        const filtered = cachedPosts.filter((p) => {
            if (cat !== 'ALL' && String(p.category || 'PROMOTIONAL').toUpperCase() !== cat) return false;
            if (q) {
                const hay = [p.title, p.description, p.city, p.tags, p.category, p.postType].join(' ').toLowerCase();
                if (!hay.includes(q)) return false;
            }
            return true;
        });
        el.innerHTML = '';
        if (!filtered.length) {
            el.innerHTML = `<p class="brand-subtitle">${cachedPosts.length ? 'No posts match your filter.' : 'No posts yet.'}</p>`;
            return;
        }
        filtered.forEach((p) => {
            const c = document.createElement('article');
            c.className = 'ew-promo-post-card' + (p.backgroundImageUrl ? '' : ' no-bg');
            if (p.backgroundImageUrl) {
                c.style.backgroundImage = `url("${String(p.backgroundImageUrl).replace(/"/g, '%22')}")`;
            }
            c.innerHTML = buildPromoPostCardInnerHtml(p, false);
            c.querySelector('.p-details').addEventListener('click', () => openPostDetailsModal(p));
            c.querySelector('.p-bcast')?.addEventListener('click', async () => {
                try {
                    const res = await api(`/api/organizer/posts/${p.id}/broadcast`, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ targetDashboards: p.targetDashboards || 'ALL' })
                    });
                    notify(`Promotional post sent to dashboards (${Number(res?.notifiedCount || 0)} notified).`);
                    loadPosts();
                } catch (err) { notify(err.message, 'error'); }
            });
            c.querySelector('.p-pin').addEventListener('click', async () => {
                try { await api(`/api/organizer/posts/${p.id}/pin`, { method: 'PATCH' }); loadPosts(); } catch (err) { notify(err.message, 'error'); }
            });
            c.querySelector('.p-del').addEventListener('click', async () => {
                try { await api(`/api/organizer/posts/${p.id}`, { method: 'DELETE' }); loadPosts(); } catch (err) { notify(err.message, 'error'); }
            });
            el.appendChild(c);
        });
    }

    async function loadPosts() {
        const [posts, events] = await Promise.all([
            api('/api/organizer/posts'),
            refreshEventsCache().catch(() => cachedEvents || [])
        ]);
        cachedPosts = posts;
        const sel = document.getElementById('ps-event-select');
        if (sel) {
            const currentVal = sel.value;
            const sorted = [...(events || [])].sort((a, b) => {
                const ac = String(a.status || '').toUpperCase() === 'COMPLETED' ? 0 : 1;
                const bc = String(b.status || '').toUpperCase() === 'COMPLETED' ? 0 : 1;
                return ac - bc;
            });
            sel.innerHTML = '<option value="">-- Select Event (or type custom title below) --</option>'
                + sorted.map((ev) => {
                    const st = String(ev.status || '').toUpperCase();
                    const tag = st === 'COMPLETED' ? '✓ Completed' : st;
                    return `<option value="${ev.id}" data-title="${esc(ev.eventName)}" data-city="${esc(ev.city || '')}" data-date="${esc(ev.eventDate || '')}">${esc(ev.eventName)} (${esc(ev.city || '')} • ${esc(ev.eventDate || '')} • ${esc(tag)})</option>`;
                }).join('');
            if (currentVal) sel.value = currentVal;
            if (!sel.dataset.bound) {
                sel.dataset.bound = '1';
                sel.addEventListener('change', () => {
                    const opt = sel.options[sel.selectedIndex];
                    const titleInp = document.getElementById('ps-title');
                    const cityInp = document.getElementById('ps-city');
                    const dateInp = document.getElementById('ps-date');
                    const descInp = document.getElementById('ps-desc');
                    if (opt && opt.value) {
                        if (titleInp) titleInp.value = `${opt.dataset.title} — Event Showcase`;
                        if (cityInp && opt.dataset.city) cityInp.value = opt.dataset.city;
                        if (dateInp && opt.dataset.date) dateInp.value = opt.dataset.date;
                        if (descInp && !descInp.value.trim()) {
                            descInp.value = `Successfully organized ${opt.dataset.title}${opt.dataset.city ? ' in ' + opt.dataset.city : ''}. Highlights, photos and videos from our completed event!`;
                        }
                    }
                });
            }
        }
        renderPostsList();
    }

    document.getElementById('ps-filter-q')?.addEventListener('input', renderPostsList);
    document.getElementById('ps-filter-cat')?.addEventListener('change', renderPostsList);
    const psAllBox = document.getElementById('ps-target-all');
    const psRoleBoxes = Array.from(document.querySelectorAll('.ps-target-role'));
    psAllBox?.addEventListener('change', () => {
        psRoleBoxes.forEach((cb) => { cb.checked = psAllBox.checked; });
    });
    psRoleBoxes.forEach((cb) => cb.addEventListener('change', () => {
        if (psAllBox) psAllBox.checked = psRoleBoxes.every((b) => b.checked);
    }));

    document.getElementById('ps-preview-btn')?.addEventListener('click', () => {
        const bgFile = document.getElementById('ps-bg-image')?.files?.[0];
        const mediaFile = document.getElementById('ps-media')?.files?.[0];
        const videoLink = document.getElementById('ps-video-url')?.value.trim() || '';
        const bgUrl = bgFile ? URL.createObjectURL(bgFile) : null;
        const mediaUrl = mediaFile ? URL.createObjectURL(mediaFile) : (videoLink || null);
        const isVideo = Boolean((mediaFile && mediaFile.type.startsWith('video/')) || (!mediaFile && videoLink && /mp4|webm|mov|youtube|youtu\.be|vimeo/i.test(videoLink)));
        const selectedTargets = psAllBox?.checked
            ? 'ALL'
            : (psRoleBoxes.filter((b) => b.checked).map((b) => b.value).join(',') || 'ALL');
        const previewPost = {
            title: document.getElementById('ps-title')?.value.trim() || 'Promotional Event Post Preview',
            category: document.getElementById('ps-category')?.value || 'PROMOTIONAL',
            postType: document.getElementById('ps-type')?.value || 'ANNOUNCEMENT',
            city: document.getElementById('ps-city')?.value.trim() || '',
            eventDate: document.getElementById('ps-date')?.value || '',
            tags: document.getElementById('ps-tags')?.value.trim() || '',
            ctaLabel: document.getElementById('ps-cta-label')?.value.trim() || '',
            ctaLink: document.getElementById('ps-cta-link')?.value.trim() || '',
            description: document.getElementById('ps-desc')?.value.trim() || 'Your promotional description will appear here with crisp contrast over the background image.',
            pinned: Boolean(document.getElementById('ps-pin')?.checked),
            broadcasted: Boolean(document.getElementById('ps-broadcast')?.checked),
            targetDashboards: selectedTargets,
            notifiedCount: 0,
            organizerName: 'Event Organizer',
            likesCount: 0,
            avgRating: 5.0,
            ratingCount: 1,
            comments: [],
            mediaUrl,
            isVideo,
            backgroundImageUrl: bgUrl
        };
        const bgStyle = bgUrl ? `style="background-image:url('${bgUrl.replace(/'/g, "%27")}');"` : '';
        openModal('👁 Promotional Post Card Preview', `
            <div style="display:grid;gap:12px;">
                <article class="ew-promo-post-card ${bgUrl ? '' : 'no-bg'}" ${bgStyle}>
                    ${buildPromoPostCardInnerHtml(previewPost, true)}
                </article>
                <div style="font-size:12px;color:#64748b;">This is how your promotional post card will appear in your Event Dashboard and across target dashboards.</div>
            </div>
        `);
    });

    document.getElementById('post-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            const selectedTargets = psAllBox?.checked
                ? 'ALL'
                : psRoleBoxes.filter((b) => b.checked).map((b) => b.value).join(',');
            const created = await api('/api/organizer/posts', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    title: document.getElementById('ps-title').value,
                    category: document.getElementById('ps-category')?.value || 'PROMOTIONAL',
                    postType: document.getElementById('ps-type').value,
                    city: document.getElementById('ps-city')?.value || '',
                    eventDate: document.getElementById('ps-date')?.value || '',
                    tags: document.getElementById('ps-tags')?.value || '',
                    ctaLabel: document.getElementById('ps-cta-label')?.value || '',
                    ctaLink: document.getElementById('ps-cta-link')?.value || '',
                    targetDashboards: selectedTargets || 'ALL',
                    broadcastToAll: document.getElementById('ps-broadcast') ? Boolean(document.getElementById('ps-broadcast').checked) : true,
                    pinned: Boolean(document.getElementById('ps-pin')?.checked),
                    videoUrl: document.getElementById('ps-video-url')?.value.trim() || '',
                    description: document.getElementById('ps-desc').value
                })
            });
            const mediaFile = document.getElementById('ps-media')?.files?.[0];
            if (mediaFile && created?.id) {
                const fd = new FormData();
                fd.append('file', mediaFile);
                await api(`/api/organizer/posts/${created.id}/media`, { method: 'POST', body: fd });
            }
            const bgFile = document.getElementById('ps-bg-image')?.files?.[0];
            if (bgFile && created?.id) {
                const fdBg = new FormData();
                fdBg.append('file', bgFile);
                await api(`/api/organizer/posts/${created.id}/background`, { method: 'POST', body: fdBg });
            }
            const sentN = Number(created?.notifiedCount || 0);
            notify(created?.broadcasted ? `Promotional post published & sent to ${sentN} dashboard user(s)!` : 'Post published.');
            document.getElementById('post-form').reset();
            if (psAllBox) { psAllBox.checked = true; psRoleBoxes.forEach((b) => { b.checked = true; }); }
            loadPosts();
        } catch (err) { notify(err.message, 'error'); }
    });

    // 4 & 5. CREATE & MANAGE EVENTS (DYNAMIC TYPE CONFIG + MULTI-PHOTO + VIDEO GALLERY)
    const EVENT_TYPE_CONFIG = {
        'Wedding': {
            namePlaceholder: 'Grand Royal Wedding Celebration',
            guestsLabel: 'Expected Guests *',
            guestsDefault: 500, budgetMin: 500000, budgetMax: 1500000,
            descPlaceholder: 'Describe wedding rituals, decor theme, and hospitality flow...',
            reqPlaceholder: 'Mandap decor, sangeet stage, catering, bridal entry...',
            fields: [
                { id: 'ceremony', label: 'Ceremony Type', type: 'select', options: ['Traditional Wedding', 'Reception', 'Haldi & Sangeet', 'Destination Wedding'] },
                { id: 'catering', label: 'Catering Style', type: 'select', options: ['Pure Veg', 'Veg & Non-Veg', 'Live Counters', 'Custom Menu'] },
                { id: 'decor', label: 'Mandap / Floral Setup', type: 'select', options: ['Required', 'Venue Provided', 'Not Required'] }
            ]
        },
        'Birthday': {
            namePlaceholder: 'Milestone Birthday Bash',
            guestsLabel: 'Expected Guests *',
            guestsDefault: 120, budgetMin: 50000, budgetMax: 200000,
            descPlaceholder: 'Describe party vibe, age group, and celebration highlights...',
            reqPlaceholder: 'Theme balloons, custom cake table, DJ / magician...',
            fields: [
                { id: 'ageGroup', label: 'Celebrant Age Group', type: 'select', options: ['Kids (1-12)', 'Teens (13-19)', 'Adults (20-49)', 'Milestone (50+)'] },
                { id: 'theme', label: 'Party Theme', type: 'text', placeholder: 'e.g., Neon Glow, Bollywood, Minimal Gold' },
                { id: 'entertainment', label: 'Entertainment', type: 'select', options: ['DJ & Host', 'Magician / Games', 'Live Acoustic', 'Photo Booth Only'] }
            ]
        },
        'Corporate Event': {
            namePlaceholder: 'Annual Leadership Summit 2026',
            guestsLabel: 'Expected Attendees *',
            guestsDefault: 300, budgetMin: 250000, budgetMax: 800000,
            descPlaceholder: 'Outline conference agenda, keynote speakers, and networking...',
            reqPlaceholder: 'LED wall, wireless mics, registration desk, gala dinner...',
            fields: [
                { id: 'company', label: 'Company / Organization', type: 'text', placeholder: 'e.g., Acme Corp India' },
                { id: 'format', label: 'Event Format', type: 'select', options: ['Conference / Summit', 'Annual Day', 'Team Offsite', 'Gala Dinner'] },
                { id: 'avSetup', label: 'AV & Streaming', type: 'select', options: ['LED Wall + Live Stream', 'Projector & PA System', 'Standard Audio'] }
            ]
        },
        'Concert': {
            namePlaceholder: 'Live Arena Music Concert',
            guestsLabel: 'Expected Attendees *',
            guestsDefault: 2000, budgetMin: 800000, budgetMax: 2500000,
            descPlaceholder: 'Describe performing artists, gates open time, and stage experience...',
            reqPlaceholder: 'Line array sound rig, truss lighting, barricading, green rooms...',
            fields: [
                { id: 'headliner', label: 'Headliner / Artist', type: 'text', placeholder: 'Main performing artist or band' },
                { id: 'stageRig', label: 'Stage & Sound Rig', type: 'select', options: ['Outdoor Festival Rig', 'Indoor Arena Sound', 'Club / Amphitheatre'] },
                { id: 'ticketing', label: 'Ticketing Mode', type: 'select', options: ['Paid Passes (VIP + GA)', 'Paid General Entry', 'Invite / Free Entry'] }
            ]
        },
        'College Event': {
            namePlaceholder: 'Annual Cultural & Tech Fest',
            guestsLabel: 'Expected Students / Attendees *',
            guestsDefault: 1500, budgetMin: 150000, budgetMax: 600000,
            descPlaceholder: 'Describe fest competitions, pro-night concert, and campus schedule...',
            reqPlaceholder: 'Main stage sound, DJ night, stall tents, campus security...',
            fields: [
                { id: 'college', label: 'College / University Name', type: 'text', placeholder: 'e.g., IIT / NIT / Symbiosis' },
                { id: 'festType', label: 'Fest Category', type: 'select', options: ['Cultural Fest', 'Tech Fest', 'Freshers / Farewell', 'Sports & Music Night'] },
                { id: 'coordinator', label: 'Student Coordinator', type: 'text', placeholder: 'Coordinator name & contact' }
            ]
        },
        'Exhibition': {
            namePlaceholder: 'Design & Lifestyle Expo',
            guestsLabel: 'Expected Visitors *',
            guestsDefault: 1000, budgetMin: 200000, budgetMax: 700000,
            descPlaceholder: 'Describe exhibitor categories, visitor flow, and showcase zones...',
            reqPlaceholder: 'Octanorm stalls, booth power supply, registration badges...',
            fields: [
                { id: 'stalls', label: 'Number of Stalls / Booths', type: 'number', placeholder: 'e.g., 40' },
                { id: 'expoCat', label: 'Exhibition Category', type: 'select', options: ['Lifestyle & Fashion', 'Art & Craft', 'Tech & Auto', 'B2B Trade Expo'] },
                { id: 'power', label: 'Stall Power & Partitioning', type: 'select', options: ['Full Octanorm + Power', 'Open Floor Space', 'Custom Pavilions'] }
            ]
        },
        'Award Function': {
            namePlaceholder: 'Excellence & Cinema Awards Night',
            guestsLabel: 'Expected Guests *',
            guestsDefault: 600, budgetMin: 500000, budgetMax: 1800000,
            descPlaceholder: 'Describe award categories, celebrity guests, and red carpet schedule...',
            reqPlaceholder: 'Red carpet media wall, teleprompter, spotlight stage, trophies...',
            fields: [
                { id: 'showTitle', label: 'Award Show Title', type: 'text', placeholder: 'e.g., Golden Stage Awards' },
                { id: 'redCarpet', label: 'Red Carpet & Press Zone', type: 'select', options: ['Yes — Full Press Wall', 'VIP Photo Booth Only', 'Not Required'] },
                { id: 'production', label: 'Stage Production', type: 'select', options: ['Broadcast LED Stage', 'Ballroom Award Setup', 'Auditorium'] }
            ]
        },
        'Fashion Show': {
            namePlaceholder: 'Autumn Couture Runway Show',
            guestsLabel: 'Expected Guests *',
            guestsDefault: 400, budgetMin: 350000, budgetMax: 1200000,
            descPlaceholder: 'Describe designer collections, runway format, and VIP seating...',
            reqPlaceholder: 'Elevated ramp, runway lighting, backstage makeup & changing rooms...',
            fields: [
                { id: 'ramp', label: 'Runway / Ramp Length', type: 'text', placeholder: 'e.g., 60 ft T-ramp' },
                { id: 'designers', label: 'Designer / Sequence Count', type: 'number', placeholder: 'e.g., 6' },
                { id: 'backstage', label: 'Backstage Hair & Makeup', type: 'select', options: ['Included by Organizer', 'Agency Managed', 'Designer Managed'] }
            ]
        },
        'Music Event': {
            namePlaceholder: 'Indie & Sufi Live Night',
            guestsLabel: 'Expected Attendees *',
            guestsDefault: 500, budgetMin: 150000, budgetMax: 500000,
            descPlaceholder: 'Describe lineup, acoustic/band setup, and audience seating...',
            reqPlaceholder: 'Backline instruments, stage monitors, mood lighting...',
            fields: [
                { id: 'genre', label: 'Music Genre', type: 'select', options: ['Live Band / Indie', 'Classical / Sufi', 'Electronic / DJ', 'Acoustic Unplugged'] },
                { id: 'backline', label: 'Backline & Sound', type: 'select', options: ['Full Band Backline', 'DJ Console + Subwoofers', 'Acoustic PA'] }
            ]
        },
        'Product Launch': {
            namePlaceholder: 'Next-Gen Brand Product Launch',
            guestsLabel: 'Expected Invitees *',
            guestsDefault: 250, budgetMin: 300000, budgetMax: 900000,
            descPlaceholder: 'Describe product reveal moment, media brief, and demo experience...',
            reqPlaceholder: 'Reveal stage mechanism, influencer zone, press kits, LED backdrop...',
            fields: [
                { id: 'brandProduct', label: 'Brand & Product Name', type: 'text', placeholder: 'e.g., Nova X1 Launch' },
                { id: 'media', label: 'Media & Influencer Invites', type: 'select', options: ['Press + Influencers', 'Dealers & Partners', 'Invite-Only VIP'] },
                { id: 'demoZone', label: 'Interactive Demo Zone', type: 'select', options: ['Yes — Experience Booths', 'Stage Reveal Only'] }
            ]
        },
        'Private Party': {
            namePlaceholder: 'Exclusive Rooftop Soiree',
            guestsLabel: 'Expected Guests *',
            guestsDefault: 80, budgetMin: 75000, budgetMax: 250000,
            descPlaceholder: 'Describe party theme, music vibe, and hospitality preferences...',
            reqPlaceholder: 'DJ console, cocktail bar setup, lounge seating, valet...',
            fields: [
                { id: 'dressCode', label: 'Theme / Dress Code', type: 'text', placeholder: 'e.g., All White, Cocktail Chic' },
                { id: 'vibe', label: 'Music & Bar Setup', type: 'select', options: ['DJ + Mocktail/Cocktail Bar', 'Live Acoustic + Dinner', 'Poolside Lounge'] }
            ]
        },
        'Other': {
            namePlaceholder: 'Custom Special Event',
            guestsLabel: 'Expected Guests *',
            guestsDefault: 200, budgetMin: 100000, budgetMax: 400000,
            descPlaceholder: 'Describe your custom event format, timeline, and goals...',
            reqPlaceholder: 'Specify stage, seating, vendor, or logistics requirements...',
            fields: [
                { id: 'customCat', label: 'Custom Event Category', type: 'text', placeholder: 'e.g., Charity Gala, Film Screening' },
                { id: 'logistics', label: 'Special Logistics Notes', type: 'text', placeholder: 'Any special permits or equipment' }
            ]
        }
    };

    function applyEventTypeForm(preserveDefaults) {
        const typeEl = document.getElementById('ev-type');
        const box = document.getElementById('ev-type-specific-fields');
        if (!typeEl || !box) return;
        const cfg = EVENT_TYPE_CONFIG[typeEl.value] || EVENT_TYPE_CONFIG['Other'];
        const nameEl = document.getElementById('ev-name');
        const guestsEl = document.getElementById('ev-guests');
        const guestsLbl = document.querySelector('label[for="ev-guests"]');
        const minEl = document.getElementById('ev-budget-min');
        const maxEl = document.getElementById('ev-budget-max');
        const descEl = document.getElementById('ev-desc');
        const reqEl = document.getElementById('ev-req');
        if (nameEl) nameEl.placeholder = cfg.namePlaceholder;
        if (guestsLbl) guestsLbl.textContent = cfg.guestsLabel;
        if (descEl) descEl.placeholder = cfg.descPlaceholder;
        if (reqEl) reqEl.placeholder = cfg.reqPlaceholder;
        if (!preserveDefaults && !document.getElementById('ev-id')?.value) {
            if (guestsEl) guestsEl.value = cfg.guestsDefault;
            if (minEl) minEl.value = cfg.budgetMin;
            if (maxEl) maxEl.value = cfg.budgetMax;
        }
        box.innerHTML = (cfg.fields || []).map((f) => {
            if (f.type === 'select') {
                return `<div class="field-group"><label for="ev-dyn-${f.id}">${esc(f.label)}</label><select id="ev-dyn-${f.id}" data-dyn-label="${esc(f.label)}">${f.options.map((o) => `<option value="${esc(o)}">${esc(o)}</option>`).join('')}</select></div>`;
            }
            return `<div class="field-group"><label for="ev-dyn-${f.id}">${esc(f.label)}</label><input type="${f.type || 'text'}" id="ev-dyn-${f.id}" data-dyn-label="${esc(f.label)}" placeholder="${esc(f.placeholder || '')}"></div>`;
        }).join('');
    }
    document.getElementById('ev-type')?.addEventListener('change', () => applyEventTypeForm(false));
    applyEventTypeForm(true);

    // 4 & 5. CREATE & MANAGE EVENTS (WITH MULTI-PHOTO + VIDEO GALLERY)
    let pendingPhotoFiles = [];
    let existingEventPhotos = [];
    let pendingVideoFiles = [];
    let existingEventVideos = [];

    function renderEventPhotosPreview() {
        const box = document.getElementById('ev-photos-preview');
        if (!box) return;
        const editId = document.getElementById('ev-id')?.value;
        const savedHtml = existingEventPhotos.map((url, idx) => {
            const fn = url.split('/').pop();
            return `
                <div style="position:relative;width:88px;height:88px;border-radius:10px;overflow:hidden;border:1px solid #cbd5e1;background:#f8fafc;">
                    <img src="${esc(url)}" alt="Event photo" style="width:100%;height:100%;object-fit:cover;">
                    ${idx === 0 ? '<span style="position:absolute;bottom:4px;left:4px;background:rgba(15,23,42,0.8);color:#fff;font-size:10px;padding:1px 5px;border-radius:4px;">Cover</span>' : ''}
                    ${editId ? `<button type="button" class="ev-del-saved-photo" data-fn="${esc(fn)}" style="position:absolute;top:4px;right:4px;background:#dc2626;color:#fff;border:0;border-radius:50%;width:20px;height:20px;cursor:pointer;font-size:11px;line-height:1;">×</button>` : ''}
                </div>`;
        }).join('');
        const queuedHtml = pendingPhotoFiles.map((file, idx) => {
            const objUrl = URL.createObjectURL(file);
            return `
                <div style="position:relative;width:88px;height:88px;border-radius:10px;overflow:hidden;border:2px dashed #6366f1;background:#f8fafc;">
                    <img src="${objUrl}" alt="${esc(file.name)}" style="width:100%;height:100%;object-fit:cover;">
                    ${existingEventPhotos.length === 0 && idx === 0 ? '<span style="position:absolute;bottom:4px;left:4px;background:#4f46e5;color:#fff;font-size:10px;padding:1px 5px;border-radius:4px;">Cover</span>' : ''}
                    <button type="button" class="ev-rm-queued-photo" data-idx="${idx}" style="position:absolute;top:4px;right:4px;background:#dc2626;color:#fff;border:0;border-radius:50%;width:20px;height:20px;cursor:pointer;font-size:11px;line-height:1;">×</button>
                </div>`;
        }).join('');
        box.innerHTML = savedHtml + queuedHtml;

        box.querySelectorAll('.ev-rm-queued-photo').forEach((btn) => {
            btn.addEventListener('click', () => {
                pendingPhotoFiles.splice(Number(btn.dataset.idx), 1);
                renderEventPhotosPreview();
            });
        });
        box.querySelectorAll('.ev-del-saved-photo').forEach((btn) => {
            btn.addEventListener('click', async () => {
                if (!editId) return;
                try {
                    const updated = await api(`/api/events/${editId}/photos/${encodeURIComponent(btn.dataset.fn)}`, { method: 'DELETE' });
                    existingEventPhotos = updated.photos || [];
                    renderEventPhotosPreview();
                    notify('Event photo removed.');
                } catch (err) { notify(err.message, 'error'); }
            });
        });
    }

    document.getElementById('ev-photos')?.addEventListener('change', (e) => {
        const picked = Array.from(e.target.files || []);
        picked.forEach((f) => {
            if (existingEventPhotos.length + pendingPhotoFiles.length < 12) {
                pendingPhotoFiles.push(f);
            }
        });
        e.target.value = '';
        renderEventPhotosPreview();
    });

    function renderEventVideosPreview() {
        const box = document.getElementById('ev-videos-preview');
        if (!box) return;
        const editId = document.getElementById('ev-id')?.value;
        const savedHtml = existingEventVideos.map((url) => `
            <div style="display:flex;align-items:center;gap:8px;padding:6px 10px;border-radius:10px;border:1px solid #cbd5e1;background:#f8fafc;font-size:12px;">
                <span>🎬 ${esc(url.split('/').pop())}</span>
                ${editId ? `<button type="button" class="ev-del-saved-video" data-url="${esc(url)}" style="background:#dc2626;color:#fff;border:0;border-radius:50%;width:20px;height:20px;cursor:pointer;font-size:11px;line-height:1;">×</button>` : ''}
            </div>`).join('');
        const queuedHtml = pendingVideoFiles.map((file, idx) => `
            <div style="display:flex;align-items:center;gap:8px;padding:6px 10px;border-radius:10px;border:2px dashed #6366f1;background:#f8fafc;font-size:12px;">
                <span>🎬 ${esc(file.name)}</span>
                <button type="button" class="ev-rm-queued-video" data-idx="${idx}" style="background:#dc2626;color:#fff;border:0;border-radius:50%;width:20px;height:20px;cursor:pointer;font-size:11px;line-height:1;">×</button>
            </div>`).join('');
        box.innerHTML = savedHtml + queuedHtml;

        box.querySelectorAll('.ev-rm-queued-video').forEach((btn) => {
            btn.addEventListener('click', () => {
                pendingVideoFiles.splice(Number(btn.dataset.idx), 1);
                renderEventVideosPreview();
            });
        });
        box.querySelectorAll('.ev-del-saved-video').forEach((btn) => {
            btn.addEventListener('click', async () => {
                if (!editId) return;
                try {
                    const updated = await api(`/api/events/${editId}/videos?target=${encodeURIComponent(btn.dataset.url)}`, { method: 'DELETE' });
                    existingEventVideos = updated.videos || [];
                    renderEventVideosPreview();
                    notify('Event video removed.');
                } catch (err) { notify(err.message, 'error'); }
            });
        });
    }

    document.getElementById('ev-videos')?.addEventListener('change', (e) => {
        const picked = Array.from(e.target.files || []);
        picked.forEach((f) => {
            if (existingEventVideos.length + pendingVideoFiles.length < 8) pendingVideoFiles.push(f);
        });
        e.target.value = '';
        renderEventVideosPreview();
    });

    function resetEventFormState() {
        document.getElementById('event-form')?.reset();
        const idEl = document.getElementById('ev-id');
        if (idEl) idEl.value = '';
        const titleEl = document.getElementById('ev-form-title');
        if (titleEl) titleEl.textContent = 'Create Event';
        applyEventTypeForm(false);
        pendingPhotoFiles = [];
        existingEventPhotos = [];
        pendingVideoFiles = [];
        existingEventVideos = [];
        renderEventPhotosPreview();
        renderEventVideosPreview();
        populateCustomerInfoForm({});
    }

    function populateCustomerInfoForm(info) {
        const d = info || {};
        const set = (elId, val) => { const el = document.getElementById(elId); if (el) el.value = val || ''; };
        set('ev-ci-name-type', d.eventNameAndType);
        set('ev-ci-timings', d.dateAndTimings);
        set('ev-ci-venue', d.venueOrLink);
        set('ev-ci-space', d.spaceFacilities);
        set('ev-ci-av', d.technicalAvFacilities);
        set('ev-ci-food', d.foodHospitality);
        set('ev-ci-parking', d.parkingSecurity);
        set('ev-ci-extra', d.extraServicesUpdates);
        set('ev-ci-contact', d.contactPerson);
        const fmtEl = document.getElementById('ev-ci-format');
        if (fmtEl) fmtEl.value = d.formatNeeded || 'WhatsApp Message';
    }

    function readCustomerInfoForm() {
        const val = (elId) => (document.getElementById(elId)?.value || '').trim();
        return {
            eventNameAndType: val('ev-ci-name-type'),
            dateAndTimings: val('ev-ci-timings'),
            venueOrLink: val('ev-ci-venue'),
            spaceFacilities: val('ev-ci-space'),
            technicalAvFacilities: val('ev-ci-av'),
            foodHospitality: val('ev-ci-food'),
            parkingSecurity: val('ev-ci-parking'),
            extraServicesUpdates: val('ev-ci-extra'),
            contactPerson: val('ev-ci-contact'),
            formatNeeded: val('ev-ci-format') || 'WhatsApp Message'
        };
    }

    function renderCustomerInfoBlockHtml(det) {
        const info = det?.customerUpdateInfo || {};
        const rows = [
            ['Event / Venue Name & Type', info.eventNameAndType],
            ['Date & Timings', info.dateAndTimings],
            ['Location / Address / Link', info.venueOrLink],
            ['Space & Setup Facilities', info.spaceFacilities],
            ['Technical & AV Facilities', info.technicalAvFacilities],
            ['Food & Hospitality', info.foodHospitality],
            ['Parking & Security', info.parkingSecurity],
            ['Extra Services / Updates', info.extraServicesUpdates],
            ['Contact Details', info.contactPerson],
            ['Format Needed', info.formatNeeded]
        ].filter(([, v]) => Boolean(String(v || '').trim()));
        if (!info.hasInfo && !rows.length) return '';
        return `
            <div style="background:#f8fafc;border:1px solid #cbd5e1;border-radius:10px;padding:12px;margin:0.85rem 0;">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-bottom:8px;flex-wrap:wrap;">
                    <strong>📋 Customer &amp; Client Event Information</strong>
                    ${info.updatedAt ? `<span style="font-size:11px;color:#64748b;">Updated: ${esc(info.updatedAt.replace('T', ' '))}</span>` : ''}
                </div>
                <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:8px;font-size:13px;">
                    ${rows.map(([k, v]) => `<div style="background:#fff;border:1px solid #e2e8f0;border-radius:8px;padding:7px 9px;"><div style="font-size:11px;font-weight:700;color:#475569;text-transform:uppercase;">${esc(k)}</div><div style="margin-top:2px;color:#0f172a;word-break:break-word;">${esc(v)}</div></div>`).join('')}
                </div>
                ${info.formattedMessage ? `
                    <div style="margin-top:10px;">
                        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:4px;">
                            <span style="font-size:12px;font-weight:700;color:#334155;">Formatted Customer Update (${esc(info.formatNeeded || 'WhatsApp Message')})</span>
                            <button type="button" class="btn-sm btn-secondary ev-copy-msg-btn" data-msg="${esc(info.formattedMessage)}">📋 Copy Message</button>
                        </div>
                        <pre style="white-space:pre-wrap;font-family:inherit;font-size:12px;background:#fff;border:1px solid #e2e8f0;border-radius:8px;padding:9px;margin:0;color:#0f172a;">${esc(info.formattedMessage)}</pre>
                    </div>` : ''}
            </div>`;
    }

    function openCustomerInfoModal(ev) {
        const info = ev?.customerUpdateInfo || {};
        const fallbackNameType = info.eventNameAndType || `${ev.eventName || ''}${ev.eventType ? ` (${ev.eventType})` : ''}`;
        const fallbackTimings = info.dateAndTimings || `${ev.eventDate || ''}${ev.startTime ? ` | ${ev.startTime}` : ''}${ev.endTime ? ` – ${ev.endTime}` : ''}`;
        const fallbackVenue = info.venueOrLink || `${ev.address || ev.city || ''}${ev.mapLink ? ` | ${ev.mapLink}` : ''}`;
        const formats = ['WhatsApp Message', 'Email Brochure', 'Website Listing', 'Checklist'];
        openModal(`Update Event Info — ${ev.eventName}`, `
            <p class="brand-subtitle" style="margin-top:0;">Update facilities, venue details, and customer/attendee announcements. Changes immediately appear in Casting &amp; User dashboards.</p>
            <form id="ev-ci-modal-form" class="form-grid" style="gap:10px;">
                <div class="field-group"><label for="mci-name-type">Event / Venue Name &amp; Type</label><input type="text" id="mci-name-type" value="${esc(fallbackNameType)}" placeholder="e.g., Grand Studio / Tech Meetup / Audition Event"></div>
                <div class="field-group"><label for="mci-timings">Date &amp; Timings</label><input type="text" id="mci-timings" value="${esc(fallbackTimings)}" placeholder="e.g., Dec 15, 2026 | 10:00 AM – 5:00 PM"></div>
                <div class="field-group" style="grid-column:1/-1;"><label for="mci-venue">Location / Address (+ Google Maps / Meeting Link)</label><input type="text" id="mci-venue" value="${esc(fallbackVenue)}" placeholder="Full address + Google Maps link, OR Zoom/Meet link"></div>
                <div class="field-group"><label for="mci-space">Space &amp; Setup Facilities</label><input type="text" id="mci-space" value="${esc(info.spaceFacilities || '')}" placeholder="AC hall, 100-person seating, stage, green room/makeup room"></div>
                <div class="field-group"><label for="mci-av">Technical &amp; AV Facilities</label><input type="text" id="mci-av" value="${esc(info.technicalAvFacilities || '')}" placeholder="High-speed Wi-Fi, projector/LED screen, mics, power backup"></div>
                <div class="field-group"><label for="mci-food">Food &amp; Hospitality</label><input type="text" id="mci-food" value="${esc(info.foodHospitality || '')}" placeholder="Welcome drink, tea/coffee, lunch included, drinking water"></div>
                <div class="field-group"><label for="mci-parking">Parking &amp; Security</label><input type="text" id="mci-parking" value="${esc(info.parkingSecurity || '')}" placeholder="Free 2W &amp; 4W parking, CCTV, security staff, first-aid"></div>
                <div class="field-group" style="grid-column:1/-1;"><label for="mci-extra">Extra Services / What Changed / Guest Notes</label><textarea id="mci-extra" rows="2" placeholder="QR check-in, dedicated coordinator, updated reporting time, dress code, ID proof, refund info">${esc(info.extraServicesUpdates || '')}</textarea></div>
                <div class="field-group"><label for="mci-contact">Contact Details (Manager Name, Phone/WhatsApp)</label><input type="text" id="mci-contact" value="${esc(info.contactPerson || '')}" placeholder="Manager Name, +91 ..."></div>
                <div class="field-group"><label for="mci-format">Tone &amp; Format</label><select id="mci-format">${formats.map((f) => `<option value="${esc(f)}"${(info.formatNeeded || 'WhatsApp Message') === f ? ' selected' : ''}>${esc(f)}</option>`).join('')}</select></div>
                <div style="grid-column:1/-1;" class="btn-row">
                    <button type="submit" class="btn-sm btn-primary">Save &amp; Publish Event Info</button>
                    <button type="button" id="mci-copy-preview" class="btn-sm btn-secondary">📋 Copy Preview Message</button>
                </div>
            </form>
        `);
        const readModalPayload = () => ({
            eventNameAndType: document.getElementById('mci-name-type')?.value.trim() || '',
            dateAndTimings: document.getElementById('mci-timings')?.value.trim() || '',
            venueOrLink: document.getElementById('mci-venue')?.value.trim() || '',
            spaceFacilities: document.getElementById('mci-space')?.value.trim() || '',
            technicalAvFacilities: document.getElementById('mci-av')?.value.trim() || '',
            foodHospitality: document.getElementById('mci-food')?.value.trim() || '',
            parkingSecurity: document.getElementById('mci-parking')?.value.trim() || '',
            extraServicesUpdates: document.getElementById('mci-extra')?.value.trim() || '',
            contactPerson: document.getElementById('mci-contact')?.value.trim() || '',
            formatNeeded: document.getElementById('mci-format')?.value || 'WhatsApp Message'
        });
        document.getElementById('mci-copy-preview')?.addEventListener('click', async () => {
            const p = readModalPayload();
            const lines = [
                `✨ Event & Venue Details — ${p.eventNameAndType || ev.eventName} ✨`,
                p.dateAndTimings ? `📅 Date & Timings: ${p.dateAndTimings}` : '',
                p.venueOrLink ? `📍 Location / Link: ${p.venueOrLink}` : '',
                p.spaceFacilities ? `🏢 Space & Setup: ${p.spaceFacilities}` : '',
                p.technicalAvFacilities ? `🎙️ Technical & AV: ${p.technicalAvFacilities}` : '',
                p.foodHospitality ? `☕ Food & Hospitality: ${p.foodHospitality}` : '',
                p.parkingSecurity ? `🅿️ Parking & Security: ${p.parkingSecurity}` : '',
                p.extraServicesUpdates ? `🔔 Extra Services / Updates: ${p.extraServicesUpdates}` : '',
                p.contactPerson ? `📞 Event Manager Contact: ${p.contactPerson}` : ''
            ].filter(Boolean).join('\n');
            try { await navigator.clipboard.writeText(lines); notify('Formatted message copied to clipboard.'); } catch (_) { notify('Copy ready.'); }
        });
        document.getElementById('ev-ci-modal-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await api(`/api/events/${ev.id}/customer-info`, {
                    method: 'PUT',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify(readModalPayload())
                });
                document.getElementById('org-modal').hidden = true;
                notify('Event & customer information updated across dashboards.');
                await loadEvents();
            } catch (err) { notify(err.message, 'error'); }
        });
    }

    function openEditEvent(ev) {
        document.getElementById('ev-id').value = ev.id;
        document.getElementById('ev-form-title').textContent = `Edit Event — ${ev.eventName}`;
        document.getElementById('ev-name').value = ev.eventName || '';
        document.getElementById('ev-type').value = ev.eventType || 'Other';
        applyEventTypeForm(true);
        document.getElementById('ev-date').value = ev.eventDate || '';
        document.getElementById('ev-start').value = ev.startTime || '';
        document.getElementById('ev-end').value = ev.endTime || '';
        document.getElementById('ev-guests').value = ev.expectedGuests || 100;
        document.getElementById('ev-budget-min').value = ev.budgetMin ?? ev.budget ?? 500000;
        document.getElementById('ev-budget-max').value = ev.budgetMax ?? ev.budget ?? 1000000;
        document.getElementById('ev-country').value = ev.country || 'India';
        document.getElementById('ev-state').value = ev.state || '';
        document.getElementById('ev-city').value = ev.city || '';
        document.getElementById('ev-area').value = ev.area || '';
        document.getElementById('ev-addr').value = ev.address || '';
        document.getElementById('ev-map').value = ev.mapLink || '';
        document.getElementById('ev-desc').value = ev.description || '';
        document.getElementById('ev-req').value = ev.requirements || '';
        pendingPhotoFiles = [];
        existingEventPhotos = Array.isArray(ev.photos) ? [...ev.photos] : (ev.imageUrl ? [ev.imageUrl] : []);
        pendingVideoFiles = [];
        existingEventVideos = Array.isArray(ev.videos) ? [...ev.videos] : [];
        renderEventPhotosPreview();
        renderEventVideosPreview();
        populateCustomerInfoForm(ev.customerUpdateInfo || {});
        applyEventTypeForm(true);
        openSection('create-event');
    }

    async function saveEventWithStatus(status) {
        const id = document.getElementById('ev-id').value;
        const budgetMin = Number(document.getElementById('ev-budget-min').value);
        const budgetMax = Number(document.getElementById('ev-budget-max').value);
        if (budgetMax < budgetMin) {
            notify('Maximum budget must be greater than or equal to minimum budget', 'error');
            return;
        }
        const evType = document.getElementById('ev-type').value;
        const dynParts = Array.from(document.querySelectorAll('#ev-type-specific-fields [data-dyn-label]'))
            .map((el) => el.value && el.value.trim() ? `${el.dataset.dynLabel}: ${el.value.trim()}` : '')
            .filter(Boolean);
        const baseReq = document.getElementById('ev-req').value.trim();
        const combinedReq = dynParts.length
            ? (baseReq ? `${baseReq}\n[${evType} Specs] ${dynParts.join(' | ')}` : `[${evType} Specs] ${dynParts.join(' | ')}`)
            : baseReq;
        try {
            const savedEv = await api(id ? `/api/events/${id}` : '/api/events', {
                method: id ? 'PUT' : 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    eventName: document.getElementById('ev-name').value,
                    eventType: evType,
                    eventDate: document.getElementById('ev-date').value,
                    startTime: document.getElementById('ev-start').value,
                    endTime: document.getElementById('ev-end').value,
                    expectedGuests: Number(document.getElementById('ev-guests').value),
                    budgetMin,
                    budgetMax,
                    budget: budgetMax,
                    country: document.getElementById('ev-country').value,
                    state: document.getElementById('ev-state').value,
                    city: document.getElementById('ev-city').value,
                    area: document.getElementById('ev-area').value,
                    address: document.getElementById('ev-addr').value,
                    mapLink: document.getElementById('ev-map').value,
                    description: document.getElementById('ev-desc').value,
                    requirements: combinedReq,
                    customerUpdateInfo: readCustomerInfoForm(),
                    status
                })
            });
            if (pendingPhotoFiles.length > 0 && savedEv?.id) {
                const fd = new FormData();
                pendingPhotoFiles.forEach((f) => fd.append('files', f));
                await api(`/api/events/${savedEv.id}/photos`, { method: 'POST', body: fd });
            }
            const videoUrlInput = document.getElementById('ev-video-url')?.value.trim() || '';
            if ((pendingVideoFiles.length > 0 || videoUrlInput) && savedEv?.id) {
                const vfd = new FormData();
                pendingVideoFiles.forEach((f) => vfd.append('files', f));
                if (videoUrlInput) vfd.append('videoUrl', videoUrlInput);
                await api(`/api/events/${savedEv.id}/videos`, { method: 'POST', body: vfd });
            }
            const rCount = Number(savedEv?.rescheduleNotifiedCount || 0);
            notify(rCount > 0
                ? `Event saved (${status}). ${rCount} participant(s) and related dashboards notified of the new date/time.`
                : `Event saved (${status}).`);
            resetEventFormState();
            openSection('manage-events');
        } catch (err) { notify(err.message, 'error'); }
    }
    document.getElementById('event-form')?.addEventListener('submit', (e) => { e.preventDefault(); saveEventWithStatus('PUBLISHED'); });
    document.getElementById('ev-save-draft')?.addEventListener('click', () => saveEventWithStatus('DRAFT'));
    document.getElementById('ev-cancel-btn')?.addEventListener('click', () => { resetEventFormState(); openSection('manage-events'); });

    function renderManageEventsGrid(sourceList) {
        const list = Array.isArray(sourceList) ? sourceList : cachedEvents;
        const grid = document.getElementById('manage-events-grid');
        if (!grid) return;
        const q = (document.getElementById('me-search')?.value || '').trim().toLowerCase();
        const stFilter = (document.getElementById('me-status')?.value || 'ALL').toUpperCase();
        const fromDt = document.getElementById('me-date-from')?.value || '';
        const toDt = document.getElementById('me-date-to')?.value || '';
        const filtered = list.filter((ev) => {
            if (stFilter !== 'ALL' && String(ev.status || '').toUpperCase() !== stFilter) return false;
            const evDate = String(ev.eventDate || '');
            if (fromDt && (!evDate || evDate < fromDt)) return false;
            if (toDt && (!evDate || evDate > toDt)) return false;
            if (q) {
                const hay = [ev.eventName, ev.eventType, ev.city, ev.area, ev.address, ev.status].join(' ').toLowerCase();
                if (!hay.includes(q)) return false;
            }
            return true;
        });
        grid.innerHTML = '';
        if (!filtered.length) {
            grid.innerHTML = `<p class="brand-subtitle">${list.length ? 'No events match your search or date filter.' : 'No events created yet.'}</p>`;
            return;
        }
        filtered.forEach((ev) => {
            const photos = Array.isArray(ev.photos) && ev.photos.length ? ev.photos : (ev.imageUrl ? [ev.imageUrl] : []);
            const videos = Array.isArray(ev.videos) ? ev.videos : [];
            const cover = photos[0] || ev.imageUrl || '';
            const c = document.createElement('article');
            c.className = 'studio-work-card';
            c.innerHTML = `
                ${(cover || videos.length) ? `<div style="position:relative;margin:-0.25rem -0.25rem 0.65rem;border-radius:10px;overflow:hidden;background:#0f172a;">
                    ${cover ? `<img src="${esc(cover)}" alt="${esc(ev.eventName)}" style="width:100%;height:150px;object-fit:cover;display:block;">` : `<div style="width:100%;height:150px;display:grid;place-items:center;color:#fff;font-weight:700;">🎬 ${videos.length} Event Video(s)</div>`}
                    <div style="position:absolute;bottom:6px;right:6px;display:flex;gap:4px;">
                        ${photos.length ? `<span style="background:rgba(15,23,42,0.78);color:#fff;font-size:11px;padding:2px 8px;border-radius:999px;">📷 ${photos.length}</span>` : ''}
                        ${videos.length ? `<span style="background:rgba(180,28,58,0.88);color:#fff;font-size:11px;padding:2px 8px;border-radius:999px;">🎬 ${videos.length} Video${videos.length > 1 ? 's' : ''}</span>` : ''}
                    </div>
                </div>` : ''}
                <span class="module-tag">${esc(ev.eventType)} • ${esc(ev.status)}${ev.customerUpdateInfo?.hasInfo ? ' • 📋 Info Updated' : ''}</span>
                <h3>${esc(ev.customerUpdateInfo?.hasInfo && ev.customerUpdateInfo?.eventNameAndType ? ev.customerUpdateInfo.eventNameAndType : ev.eventName)}</h3>
                <p>${esc(ev.city)} • ${esc(ev.customerUpdateInfo?.hasInfo && ev.customerUpdateInfo?.dateAndTimings ? ev.customerUpdateInfo.dateAndTimings : ev.eventDate)} • Guests: ${ev.expectedGuests}</p>
                <p><strong>Budget Range: ₹${Number(ev.budgetMin || ev.budget || 0).toLocaleString('en-IN')} – ₹${Number(ev.budgetMax || ev.budget || 0).toLocaleString('en-IN')}</strong></p>
                ${ev.customerUpdateInfo?.hasInfo ? (() => {
                    const ci = ev.customerUpdateInfo;
                    const parts = [
                        ci.venueOrLink ? `📍 ${esc(ci.venueOrLink)}` : '',
                        ci.spaceFacilities ? `🏢 ${esc(ci.spaceFacilities)}` : '',
                        ci.technicalAvFacilities ? `🎙️ ${esc(ci.technicalAvFacilities)}` : '',
                        ci.foodHospitality ? `☕ ${esc(ci.foodHospitality)}` : '',
                        ci.parkingSecurity ? `🅿️ ${esc(ci.parkingSecurity)}` : '',
                        ci.extraServicesUpdates ? `🔔 ${esc(ci.extraServicesUpdates)}` : '',
                        ci.contactPerson ? `📞 ${esc(ci.contactPerson)}` : ''
                    ].filter(Boolean);
                    return parts.length ? `<div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:7px 9px;margin:0.45rem 0;font-size:12px;color:#334155;display:grid;gap:3px;">${parts.map((line) => `<div>${line}</div>`).join('')}</div>` : '';
                })() : ''}
                <div class="btn-row">
                    <button type="button" class="btn-sm btn-primary ev-det">Details</button>
                    ${(ev.status !== 'COMPLETED' && ev.status !== 'CANCELLED')
                        ? `<button type="button" class="btn-sm btn-secondary ev-info">📋 Update Event Info</button>
                           <button type="button" class="btn-sm btn-secondary ev-edit">Edit / Media</button>`
                        : `<button type="button" class="btn-sm btn-secondary" disabled>${esc(ev.status)} (Locked)</button>`}
                    ${ev.status === 'DRAFT' ? '<button type="button" class="btn-sm btn-secondary ev-pub">Publish</button>' : ''}
                    ${(ev.status !== 'COMPLETED' && ev.status !== 'CANCELLED') ? '<button type="button" class="btn-sm btn-success ev-comp">Complete</button><button type="button" class="btn-sm btn-danger ev-cancel">Cancel Event</button>' : ''}
                    <button type="button" class="btn-sm btn-danger ev-del">Delete</button>
                </div>
            `;
            c.querySelector('.ev-info')?.addEventListener('click', () => openCustomerInfoModal(ev));
            c.querySelector('.ev-edit')?.addEventListener('click', () => openEditEvent(ev));
            c.querySelector('.ev-det').addEventListener('click', async () => {
                const [det, vs] = await Promise.all([
                    api(`/api/events/${ev.id}`),
                    api(`/api/organizer/events/${ev.id}/vendor-summary`).catch(() => null)
                ]);
                const detPhotos = Array.isArray(det.photos) && det.photos.length ? det.photos : (det.imageUrl ? [det.imageUrl] : []);
                const detVideos = Array.isArray(det.videos) ? det.videos : [];
                const galleryHtml = detPhotos.length
                    ? `<div style="display:grid;grid-template-columns:repeat(auto-fill,minmax(120px,1fr));gap:8px;margin-bottom:0.85rem;">${detPhotos.map((u) => `<a href="${esc(u)}" target="_blank" rel="noopener"><img src="${esc(u)}" alt="${esc(det.eventName)}" style="width:100%;height:96px;object-fit:cover;border-radius:8px;border:1px solid #e2e8f0;"></a>`).join('')}</div>`
                    : '';
                const videosHtml = detVideos.length
                    ? `<div style="display:grid;grid-template-columns:repeat(auto-fill,minmax(240px,1fr));gap:10px;margin-bottom:0.85rem;">${detVideos.map((v) => (/\.(mp4|webm|ogg|mov|m4v)(\?.*)?$/i.test(v) || v.startsWith('/api/organizer/media/'))
                        ? `<video controls style="width:100%;max-height:200px;border-radius:8px;background:#000;" src="${esc(v)}"></video>`
                        : `<a href="${esc(v)}" target="_blank" rel="noopener" class="btn-sm btn-secondary" style="text-decoration:none;">🎬 Watch Video ↗</a>`).join('')}</div>`
                    : '';
                const vbHtml = (det.venueBookings || []).map((b) => `<li>${esc(b.bookingCode)} — ${esc(b.venueName)} (${esc(b.eventDate)}) <strong>${esc(b.status)}</strong> ₹${b.totalAmount}</li>`).join('') || '<li>No venue bookings yet.</li>';
                const svbHtml = (det.serviceVendorBookings || []).map((b) => `<li>${esc(b.bookingCode)} — ${esc(b.vendorName)} (${esc(b.vendorCategory)} / ${esc(b.serviceName)}) (${esc(b.eventDate)}) <strong>${esc(b.status)}</strong> ₹${b.quotedAmount || 0}</li>`).join('') || '<li>No service vendor bookings yet.</li>';
                const pbHtml = (det.professionalBookings || []).map((b) => `<li>${esc(b.bookingCode)} — ${esc(b.professionalName)} (${esc(b.requiredCategory)}) <strong>${esc(b.status)}</strong></li>`).join('') || '<li>No professional bookings yet.</li>';
                const sumHtml = vs ? `<div style="background:#faf8f5;border:1px solid #e7e2d9;border-radius:10px;padding:0.75rem;margin:0.75rem 0;"><strong>Event Vendor Summary:</strong> Enquiries: ${vs.totalVendorEnquiries} | Pending Quotes: ${vs.pendingQuotations} | Accepted: ${vs.acceptedQuotations} | Confirmed: ${vs.confirmedVendorBookings} | Completed: ${vs.completedVendorServices} | Pending Pay: ₹${Number(vs.pendingPayments || 0).toLocaleString('en-IN')}</div>` : '';
                openModal(det.eventName, `
                    ${galleryHtml}
                    ${videosHtml}
                    <p><strong>Date:</strong> ${esc(det.eventDate)} | <strong>City:</strong> ${esc(det.city)} | <strong>Budget Range:</strong> ₹${Number(det.budgetMin || det.budget || 0).toLocaleString('en-IN')} – ₹${Number(det.budgetMax || det.budget || 0).toLocaleString('en-IN')}</p>
                    ${renderCustomerInfoBlockHtml(det)}
                    ${sumHtml}
                    <h4>Venue Bookings</h4><ul>${vbHtml}</ul>
                    <h4>Service Vendor Bookings</h4><ul>${svbHtml}</ul>
                    <h4>Professional Bookings</h4><ul>${pbHtml}</ul>
                `);
                document.querySelectorAll('#org-modal-body .ev-copy-msg-btn').forEach((btn) => btn.addEventListener('click', async () => {
                    try { await navigator.clipboard.writeText(btn.dataset.msg || ''); notify('Customer update message copied.'); } catch (_) { notify('Copy ready.'); }
                }));
            });
            c.querySelector('.ev-pub')?.addEventListener('click', async () => {
                try {
                    await api(`/api/events/${ev.id}/status`, { method: 'PATCH', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ status: 'PUBLISHED' }) });
                    notify('Event published.');
                    await loadEvents();
                    loadOverview();
                } catch (err) { notify(err.message, 'error'); }
            });
            c.querySelector('.ev-comp')?.addEventListener('click', async () => {
                try {
                    await api(`/api/events/${ev.id}/status`, { method: 'PATCH', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ status: 'COMPLETED' }) });
                    notify('Event marked as Completed.');
                    await loadEvents();
                    loadOverview();
                } catch (err) { notify(err.message, 'error'); }
            });
            c.querySelector('.ev-cancel')?.addEventListener('click', async () => {
                const reason = window.prompt(`Cancel "${ev.eventName}"? Enter a short reason to notify all booked professionals, vendors, and pass holders:`, 'Unavoidable circumstances');
                if (reason === null) return;
                try {
                    const res = await api(`/api/events/${ev.id}/status`, {
                        method: 'PATCH',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ status: 'CANCELLED', reason: reason.trim() })
                    });
                    const nCount = Number(res?.notifiedCount || 0);
                    notify(`Event cancelled. ${nCount} participant(s) and related dashboards notified.`);
                    await loadEvents();
                    loadOverview();
                } catch (err) { notify(err.message, 'error'); }
            });
            c.querySelector('.ev-del')?.addEventListener('click', async () => {
                if (!confirm(`Delete event "${ev.eventName}"?`)) return;
                try {
                    await api(`/api/events/${ev.id}`, { method: 'DELETE' });
                    notify('Event deleted.');
                    await loadEvents();
                    loadOverview();
                } catch (err) { notify(err.message, 'error'); }
            });
            grid.appendChild(c);
        });
    }

    async function loadEvents() {
        const list = await refreshEventsCache();
        renderManageEventsGrid(list);
    }

    document.getElementById('me-search')?.addEventListener('input', () => renderManageEventsGrid());
    document.getElementById('me-status')?.addEventListener('change', () => renderManageEventsGrid());
    document.getElementById('me-date-from')?.addEventListener('change', () => renderManageEventsGrid());
    document.getElementById('me-date-to')?.addEventListener('change', () => renderManageEventsGrid());
    document.getElementById('me-clear-btn')?.addEventListener('click', () => {
        if (document.getElementById('me-search')) document.getElementById('me-search').value = '';
        if (document.getElementById('me-status')) document.getElementById('me-status').value = 'ALL';
        if (document.getElementById('me-date-from')) document.getElementById('me-date-from').value = '';
        if (document.getElementById('me-date-to')) document.getElementById('me-date-to').value = '';
        renderManageEventsGrid();
    });

    async function loadOrganizerPasses() {
        const list = await refreshEventsCache();
        const grid = document.getElementById('organizer-passes-grid');
        if (!grid) return;
        grid.innerHTML = '';
        if (!list.length) {
            grid.innerHTML = '<p class="brand-subtitle">No saved events yet. Create an event first, then publish passes for it here.</p>';
            return;
        }
        list.forEach((ev) => {
            const published = Boolean(ev.passesPublished);
            const totalQty = Number(ev.passTotalQuantity || ev.expectedGuests || 100);
            const sold = Number(ev.passesSold || 0);
            const remaining = ev.passesRemaining != null ? Number(ev.passesRemaining) : Math.max(0, totalQty - sold);
            const soldOut = Boolean(ev.passesSoldOut) || (totalQty > 0 && remaining === 0);
            const revenue = Number(ev.passRevenue || 0);
            const pct = totalQty > 0 ? Math.min(100, Math.round((sold / totalQty) * 100)) : 0;
            const c = document.createElement('article');
            c.className = 'studio-work-card';
            c.innerHTML = `
                <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                    <span class="module-tag">${esc(ev.eventType)} • ${published ? 'Passes Published ✓' : 'Not Published'}</span>
                    ${published && soldOut ? '<span class="pill" style="background:#fee2e2;color:#991b1b;border-color:#fca5a5;">SOLD OUT</span>' : ''}
                </div>
                <h3>${esc(ev.eventName)}</h3>
                <p>${esc(ev.city)} • ${esc(ev.eventDate)} • Status: <strong>${esc(ev.status)}</strong>${ev.mapLink ? ` • <a href="${esc(ev.mapLink)}" target="_blank" rel="noopener noreferrer" style="color:#0369a1;font-weight:700;">📍 GPS Link Ready ↗</a>` : ' • <span style="color:#b45309;font-weight:700;">⚠ Add GPS Location</span>'}</p>
                ${published ? `
                <div style="display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:6px;margin:8px 0;">
                    <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:6px 8px;text-align:center;">
                        <div style="font-size:11px;color:#64748b;font-weight:700;">Total</div>
                        <div style="font-size:14px;font-weight:800;color:#0f172a;">${totalQty}</div>
                    </div>
                    <div style="background:#eff6ff;border:1px solid #bfdbfe;border-radius:8px;padding:6px 8px;text-align:center;">
                        <div style="font-size:11px;color:#1d4ed8;font-weight:700;">Sold</div>
                        <div style="font-size:14px;font-weight:800;color:#1e3a8a;">${sold}</div>
                    </div>
                    <div style="background:${soldOut ? '#fef2f2' : '#ecfdf5'};border:1px solid ${soldOut ? '#fecaca' : '#a7f3d0'};border-radius:8px;padding:6px 8px;text-align:center;">
                        <div style="font-size:11px;color:${soldOut ? '#b91c1c' : '#047857'};font-weight:700;">Remaining</div>
                        <div style="font-size:14px;font-weight:800;color:${soldOut ? '#991b1b' : '#065f46'};">${remaining}</div>
                    </div>
                    <div style="background:#fefce8;border:1px solid #fde68a;border-radius:8px;padding:6px 8px;text-align:center;">
                        <div style="font-size:11px;color:#a16207;font-weight:700;">Revenue</div>
                        <div style="font-size:14px;font-weight:800;color:#854d0e;">₹${revenue.toLocaleString('en-IN')}</div>
                    </div>
                </div>
                <div style="height:6px;background:#e2e8f0;border-radius:999px;overflow:hidden;margin-bottom:8px;">
                    <div style="height:100%;width:${pct}%;background:${soldOut ? '#dc2626' : '#4f46e5'};transition:width 0.25s ease;"></div>
                </div>` : ''}
                <div class="form-grid" style="margin:10px 0;">
                    <div class="field-group">
                        <label>Pass Price (₹)</label>
                        <input type="number" min="0" step="1" class="op-price" value="${Number(ev.passPrice || 0)}" style="width:100%;pointer-events:auto;" ${(ev.status === 'COMPLETED' || ev.status === 'CANCELLED') ? 'disabled' : ''}>
                    </div>
                    <div class="field-group">
                        <label>Total Passes</label>
                        <input type="number" min="1" step="1" class="op-qty" value="${totalQty}" style="width:100%;pointer-events:auto;" ${(ev.status === 'COMPLETED' || ev.status === 'CANCELLED') ? 'disabled' : ''}>
                    </div>
                    <div class="field-group" style="grid-column:1/-1;">
                        <label>Event GPS Location (Google Maps Link or Lat,Lng) *</label>
                        <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
                            <input type="text" class="op-gps" style="flex:1;min-width:220px;" placeholder="https://www.google.com/maps?q=19.0760,72.8777 or 19.0760,72.8777" value="${esc(ev.mapLink || '')}" ${(ev.status === 'COMPLETED' || ev.status === 'CANCELLED') ? 'disabled' : ''}>
                            <button type="button" class="btn-sm btn-secondary op-gps-detect" ${(ev.status === 'COMPLETED' || ev.status === 'CANCELLED') ? 'disabled' : ''}>📍 Use Current GPS</button>
                        </div>
                    </div>
                </div>
                <div class="btn-row">
                    ${(ev.status === 'COMPLETED' || ev.status === 'CANCELLED')
                        ? `<button type="button" class="btn-sm btn-secondary" disabled>${esc(ev.status)} (Locked)</button>`
                        : `<button type="button" class="btn-sm btn-primary op-pub">${published ? 'Update &amp; Republish Passes' : 'Publish Passes to Users'}</button>
                           ${published ? '<button type="button" class="btn-sm btn-secondary op-unpub">Unpublish Passes</button>' : ''}`}
                </div>
            `;
            c.querySelectorAll('.op-price, .op-qty').forEach((inp) => {
                inp.addEventListener('input', () => { inp.dataset.dirty = '1'; });
            });
            c.querySelector('.op-gps-detect')?.addEventListener('click', () => {
                if (!navigator.geolocation) {
                    notify('GPS geolocation is not supported by this browser. Paste a Google Maps link or coordinates.', 'error');
                    return;
                }
                const detectBtn = c.querySelector('.op-gps-detect');
                const gpsInput = c.querySelector('.op-gps');
                if (detectBtn) { detectBtn.disabled = true; detectBtn.textContent = 'Detecting GPS…'; }
                navigator.geolocation.getCurrentPosition(
                    (pos) => {
                        const lat = Number(pos.coords.latitude).toFixed(6);
                        const lng = Number(pos.coords.longitude).toFixed(6);
                        if (gpsInput) gpsInput.value = `https://www.google.com/maps?q=${lat},${lng}`;
                        if (detectBtn) { detectBtn.disabled = false; detectBtn.textContent = '📍 Use Current GPS'; }
                        notify(`GPS coordinates captured (${lat}, ${lng}).`);
                    },
                    (geoErr) => {
                        if (detectBtn) { detectBtn.disabled = false; detectBtn.textContent = '📍 Use Current GPS'; }
                        notify(geoErr?.message || 'Could not detect GPS location. Enter Google Maps URL or coordinates.', 'error');
                    },
                    { enableHighAccuracy: true, timeout: 8000 }
                );
            });
            c.querySelector('.op-pub')?.addEventListener('click', async () => {
                const passPrice = Number(c.querySelector('.op-price')?.value || 0);
                const totalQuantity = Number(c.querySelector('.op-qty')?.value || 100);
                const gpsInput = c.querySelector('.op-gps');
                const mapLink = (gpsInput?.value || '').trim();
                if (!mapLink) {
                    notify('Please upload/enter the Event GPS Location before publishing passes.', 'error');
                    gpsInput?.focus();
                    return;
                }
                try {
                    await api(`/api/events/${ev.id}/passes/publish`, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ passPrice, totalQuantity, mapLink, published: true })
                    });
                    notify(`Passes & GPS location published for "${ev.eventName}" — now live in User Dashboard!`);
                    await loadOrganizerPasses();
                } catch (err) {
                    notify(err.message, 'error');
                }
            });
            c.querySelector('.op-unpub')?.addEventListener('click', async () => {
                try {
                    await api(`/api/events/${ev.id}/passes/publish`, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ published: false })
                    });
                    notify(`Passes unpublished for "${ev.eventName}".`);
                    await loadOrganizerPasses();
                } catch (err) {
                    notify(err.message, 'error');
                }
            });
            grid.appendChild(c);
        });
    }

    // 6, 7, 8. PROFESSIONALS, HIRE & SHORTLIST
    async function loadProfessionals() {
        await refreshEventsCache();
        const params = new URLSearchParams();
        const q = document.getElementById('pr-q').value.trim();
        const cat = document.getElementById('pr-cat').value;
        const city = document.getElementById('pr-city').value.trim();
        if (q) params.set('query', q); if (cat) params.set('category', cat); if (city) params.set('city', city);
        const list = await api(`/api/organizer/professionals?${params.toString()}`);
        const grid = document.getElementById('professionals-grid');
        grid.innerHTML = '';
        if (!list.length) { grid.innerHTML = '<p class="brand-subtitle">No approved professionals found.</p>'; return; }
        list.forEach((p) => {
            const availDates = Array.isArray(p.availabilityDates) ? p.availabilityDates : [];
            const bookedDates = availDates.filter((d) => String(d.status || '').toUpperCase() !== 'AVAILABLE');
            const availBadge = bookedDates.length
                ? `<p style="margin:6px 0;padding:6px 8px;border-radius:8px;background:#fef2f2;border:1px solid #fecaca;color:#991b1b;font-size:0.78rem;font-weight:600;">⚠ Booked / Unavailable on ${bookedDates.length} date(s): ${esc(bookedDates[0].date)}${bookedDates[0].note ? ' (' + esc(bookedDates[0].note) + ')' : ''}</p>`
                : (p.availabilityLabel ? `<p style="margin:6px 0;padding:6px 8px;border-radius:8px;background:#f0fdf4;border:1px solid #bbf7d0;color:#166534;font-size:0.78rem;font-weight:600;">✓ ${esc(p.availabilityLabel)}</p>` : '');
            const c = document.createElement('article');
            c.className = 'studio-work-card';
            c.innerHTML = `
                <span class="module-tag">${esc(p.category)}</span>
                <h3>${esc(p.fullName)}</h3>
                <p>${esc(p.city)} • ★ ${p.rating || 'New'} (${p.reviewsCount})</p>
                <p><small>${esc(p.bio)}</small></p>
                ${availBadge}
                <div class="btn-row">
                    <button type="button" class="btn-sm btn-primary p-hire">Send Booking Request</button>
                    <button type="button" class="btn-sm btn-secondary p-short">Shortlist</button>
                    <button type="button" class="btn-sm btn-secondary p-wish">Wishlist</button>
                </div>
            `;
            c.querySelector('.p-hire').addEventListener('click', async () => {
                await refreshEventsCache().catch(() => {});
                if (!eventsCache.length) {
                    notify('Create an event first in Manage Events before sending a booking request!', 'error');
                    openModal('No Events Found', `
                        <p>You need at least one event before sending a booking request to <strong>${esc(p.fullName)}</strong>.</p>
                        <button type="button" id="hire-go-events" class="btn-sm btn-primary">Go to Manage Events</button>
                    `);
                    document.getElementById('hire-go-events')?.addEventListener('click', () => {
                        document.getElementById('org-modal').hidden = true;
                        openSection('manage-events');
                    });
                    return;
                }
                const buildLocStr = (ev) => [ev?.address, ev?.area, ev?.city, ev?.state, ev?.country].filter(Boolean).join(', ');
                const renderHireEventPreview = (ev) => {
                    const box = document.getElementById('hire-event-preview');
                    if (!box || !ev) return;
                    const loc = buildLocStr(ev) || 'Location TBD';
                    const timeStr = [ev.startTime, ev.endTime].filter(Boolean).join(' – ') || 'Time TBD';
                    const budgetStr = (ev.budgetMin || ev.budgetMax)
                        ? `₹${Number(ev.budgetMin || 0).toLocaleString('en-IN')} – ₹${Number(ev.budgetMax || ev.budgetMin || 0).toLocaleString('en-IN')}`
                        : (ev.budget ? `₹${Number(ev.budget).toLocaleString('en-IN')}` : 'TBD');
                    box.innerHTML = `
                        <div style="font-size:0.78rem;font-weight:700;color:#475569;text-transform:uppercase;margin-bottom:4px;">Selected Event Details</div>
                        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(180px,1fr));gap:6px;font-size:0.83rem;color:#1e293b;">
                            <div><strong>Type:</strong> ${esc(ev.eventType || 'Event')} (${esc(ev.expectedGuests || 0)} guests)</div>
                            <div><strong>Date &amp; Time:</strong> ${esc(ev.eventDate || 'TBD')} (${esc(timeStr)})</div>
                            <div><strong>Budget:</strong> ${esc(budgetStr)}</div>
                            <div style="grid-column:1/-1;"><strong>Location:</strong> ${esc(loc)}${ev.mapLink ? ` &nbsp;<a href="${esc(ev.mapLink)}" target="_blank" rel="noopener noreferrer" style="color:#be123c;font-weight:600;">📍 Map</a>` : ''}</div>
                            ${ev.requirements ? `<div style="grid-column:1/-1;"><strong>Event Requirements:</strong> ${esc(ev.requirements)}</div>` : ''}
                        </div>`;
                };
                const syncHireFieldsFromEvent = (ev) => {
                    if (!ev) return;
                    const dEl = document.getElementById('hire-date');
                    const sEl = document.getElementById('hire-start');
                    const eEl = document.getElementById('hire-end');
                    const lEl = document.getElementById('hire-location');
                    const rEl = document.getElementById('hire-req');
                    if (dEl) dEl.value = ev.eventDate || '';
                    if (sEl) sEl.value = ev.startTime || '';
                    if (eEl) eEl.value = ev.endTime || '';
                    if (lEl) lEl.value = buildLocStr(ev);
                    if (rEl) rEl.value = ev.requirements || '';
                    renderHireEventPreview(ev);
                };

                openModal(`Send Booking Request — ${p.fullName}`, `
                    <form id="hire-prof-form" class="form-grid">
                        <label class="field-group full">Select Event
                            <select id="hire-event-id" required>
                                ${eventsCache.map((ev) => `<option value="${ev.id}">${esc(ev.eventName)} (${esc(ev.eventDate || 'TBD')}${ev.city ? ' • ' + esc(ev.city) : ''})</option>`).join('')}
                            </select>
                        </label>
                        <div id="hire-event-preview" class="full" style="background:#f8fafc;border:1px solid #cbd5e1;border-radius:10px;padding:10px 12px;"></div>
                        <label class="field-group">Event Date
                            <input type="date" id="hire-date">
                        </label>
                        <label class="field-group">Category
                            <input type="text" id="hire-cat" value="${esc(p.category || 'Entertainment Professional')}" required>
                        </label>
                        <div id="hire-availability-banner" class="full" style="display:none;padding:9px 12px;border-radius:8px;font-size:0.84rem;font-weight:600;"></div>
                        <div id="hire-prof-calendar-wrap" class="full" style="margin-top:4px;"></div>
                        <label class="field-group">Start Time
                            <input type="time" id="hire-start">
                        </label>
                        <label class="field-group">End Time
                            <input type="time" id="hire-end">
                        </label>
                        <label class="field-group full">Event Location / Venue Address
                            <input type="text" id="hire-location" placeholder="Venue address, area, city, state">
                        </label>
                        <label class="field-group">Offered Fee (₹)
                            <input type="number" id="hire-fee" min="1" step="1" value="25000" required>
                        </label>
                        <label class="field-group">Requirements / Role Notes
                            <input type="text" id="hire-req" placeholder="Stage setup, dress code, deliverables...">
                        </label>
                        <label class="field-group full">Message
                            <textarea id="hire-msg" rows="3" placeholder="Share event timing, deliverables, or expectations...">Looking forward to working together.</textarea>
                        </label>
                        <div id="hire-err" class="status-banner error full" hidden></div>
                        <div class="btn-row full">
                            <button type="submit" id="hire-submit-btn" class="btn-sm btn-primary">Send Booking Request</button>
                        </div>
                    </form>
                `);
                const hireEventSel = document.getElementById('hire-event-id');
                const hireDateEl = document.getElementById('hire-date');
                const hireSubmitBtn = document.getElementById('hire-submit-btn');
                const availBanner = document.getElementById('hire-availability-banner');
                let availSeq = 0;
                let hireDateAvailable = true;

                const checkHireAvailability = async (dateVal) => {
                    const d = String(dateVal || '').trim();
                    if (!availBanner) return;
                    if (!d) {
                        availBanner.style.display = 'none';
                        hireDateAvailable = true;
                        if (hireSubmitBtn) hireSubmitBtn.disabled = false;
                        return;
                    }
                    const seq = ++availSeq;
                    availBanner.style.display = 'block';
                    availBanner.style.background = '#f8fafc';
                    availBanner.style.color = '#475569';
                    availBanner.style.border = '1px solid #cbd5e1';
                    availBanner.textContent = `Checking ${p.fullName}'s availability on ${d}...`;
                    if (hireSubmitBtn) hireSubmitBtn.disabled = true;
                    try {
                        const res = await api(`/api/organizer/professionals/${p.id}/availability?date=${encodeURIComponent(d)}`);
                        if (seq !== availSeq) return;
                        if (res && res.available === false) {
                            hireDateAvailable = false;
                            availBanner.style.background = '#fef2f2';
                            availBanner.style.color = '#991b1b';
                            availBanner.style.border = '1px solid #fecaca';
                            availBanner.textContent = `⚠ Unavailable on ${d}: ${res.reason || 'Professional is already booked or marked unavailable.'}`;
                            if (hireSubmitBtn) hireSubmitBtn.disabled = true;
                        } else {
                            hireDateAvailable = true;
                            availBanner.style.background = '#f0fdf4';
                            availBanner.style.color = '#166534';
                            availBanner.style.border = '1px solid #86efac';
                            availBanner.textContent = `✓ ${res?.reason || `${p.fullName} is available on ${d}.`}`;
                            if (hireSubmitBtn) hireSubmitBtn.disabled = false;
                        }
                    } catch (err) {
                        if (seq !== availSeq) return;
                        hireDateAvailable = true;
                        availBanner.style.display = 'none';
                        if (hireSubmitBtn) hireSubmitBtn.disabled = false;
                    }
                };

                const getSelectedHireEvent = () => eventsCache.find((ev) => String(ev.id) === String(hireEventSel?.value));
                const syncAndCheck = (ev) => {
                    syncHireFieldsFromEvent(ev);
                    checkHireAvailability(hireDateEl?.value || ev?.eventDate);
                };
                syncAndCheck(getSelectedHireEvent() || eventsCache[0]);
                hireEventSel?.addEventListener('change', () => syncAndCheck(getSelectedHireEvent()));
                hireDateEl?.addEventListener('change', () => checkHireAvailability(hireDateEl.value));
                if (window.EWAvailabilityCalendar && document.getElementById('hire-prof-calendar-wrap')) {
                    window.EWAvailabilityCalendar.mount(document.getElementById('hire-prof-calendar-wrap'), {
                        title: `Schedule & Booking Calendar — ${p.fullName}`,
                        singleDate: true,
                        startInput: hireDateEl,
                        fetchMonthAvailability: (startIso, endIso) =>
                            api(`/api/organizer/professionals/${p.id}/availability/range?start=${startIso}&end=${endIso}`),
                        onDateSelect: (iso) => checkHireAvailability(iso),
                        onBlockedClick: (iso) => checkHireAvailability(iso)
                    });
                }

                document.getElementById('hire-prof-form')?.addEventListener('submit', async (e) => {
                    e.preventDefault();
                    const errEl = document.getElementById('hire-err');
                    const btn = document.getElementById('hire-submit-btn');
                    errEl.hidden = true;
                    if (!hireDateAvailable) {
                        errEl.textContent = 'Selected professional is not available on this date. Please choose another date.';
                        errEl.hidden = false;
                        return;
                    }
                    const eventId = Number(document.getElementById('hire-event-id').value);
                    const fee = Number(document.getElementById('hire-fee').value || '0');
                    const requiredCategory = document.getElementById('hire-cat').value.trim() || p.category;
                    const eventDate = document.getElementById('hire-date')?.value || undefined;
                    const startTime = document.getElementById('hire-start')?.value || undefined;
                    const endTime = document.getElementById('hire-end')?.value || undefined;
                    const eventLocation = document.getElementById('hire-location')?.value.trim() || undefined;
                    const requirements = document.getElementById('hire-req')?.value.trim() || undefined;
                    const message = document.getElementById('hire-msg').value.trim();
                    if (!eventId || fee <= 0) {
                        errEl.textContent = 'Please select an event and enter a valid offered fee.';
                        errEl.hidden = false;
                        return;
                    }
                    btn.disabled = true;
                    try {
                        await api('/api/organizer/bookings', {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ eventId, professionalId: p.id, requiredCategory, offeredFee: fee, eventDate, startTime, endTime, eventLocation, requirements, message })
                        });
                        document.getElementById('org-modal').hidden = true;
                        notify(`Booking request sent to ${p.fullName}!`);
                    } catch (err) {
                        errEl.textContent = err.message || 'Could not send booking request.';
                        errEl.hidden = false;
                    } finally {
                        btn.disabled = false;
                    }
                });
            });
            c.querySelector('.p-short').addEventListener('click', async () => {
                try {
                    await api('/api/organizer/shortlist', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ professionalId: p.id, eventId: eventsCache[0]?.id || null, quotedCharge: 25000 }) });
                    notify(`${p.fullName} shortlisted.`);
                } catch (err) { notify(err.message, 'error'); }
            });
            c.querySelector('.p-wish').addEventListener('click', async () => {
                try {
                    await api('/api/organizer/wishlist', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ itemType: 'PROFESSIONAL', targetId: p.id, title: p.fullName, subtitle: p.category }) });
                    notify('Added to wishlist.');
                } catch (err) { notify(err.message, 'error'); }
            });
            grid.appendChild(c);
        });
    }

    document.getElementById('pr-search-btn')?.addEventListener('click', loadProfessionals);
    document.getElementById('pr-clear-btn')?.addEventListener('click', () => { document.getElementById('pr-q').value = ''; document.getElementById('pr-cat').value = ''; document.getElementById('pr-city').value = ''; loadProfessionals(); });

    function formatBookingConnectLabel(status) {
        const s = String(status || '').toUpperCase();
        if (s === 'ACCEPTED') return '🤝 Connected';
        if (s === 'PENDING_SENT') return '✓ Request Sent';
        if (s === 'PENDING_RECEIVED') return '🤝 Accept Connect';
        return '🤝 Mutual Connect';
    }

    function openEventAgreementModal(b) {
        if (!b || !b.id) return;
        const agreedDefault = Number(b.counterOfferFee || b.offeredFee || 0);
        const timeStr = [b.startTime, b.endTime].filter(Boolean).join(' – ');
        const defaultService = `${b.eventName || 'Event'} — ${b.requiredCategory || 'Professional'} Attendance (${b.bookingCode || ''})`.trim();
        const defaultTerms = [
            `1. Engagement: ${b.professionalName || 'Professional'} agrees to attend and perform as ${b.requiredCategory || 'Professional'} for "${b.eventName || 'the Event'}".`,
            `2. Schedule & Venue: Event Date ${b.eventDate || 'TBD'}${timeStr ? ` (${timeStr})` : ''}${b.eventLocation ? ` at ${b.eventLocation}` : ''}.`,
            `3. Compensation: Agreed total fee of ₹${agreedDefault.toLocaleString('en-IN')} settled upon fulfillment of attendance and deliverables.`,
            `4. Cancellation: Any schedule change or cancellation must be communicated at least 24 hours prior to the event start time.`
        ].join('\n');

        openModal('Create Event Attendance Agreement', `
            <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:12px 14px;margin-bottom:14px;">
                <div style="font-size:0.78rem;color:#64748b;font-weight:700;">${esc(b.bookingCode)} • ${esc(b.eventName)}</div>
                <div style="font-size:1.02rem;font-weight:700;color:#0f172a;margin-top:2px;">${esc(b.professionalName)} <span style="font-weight:500;font-size:0.84rem;color:#475569;">(${esc(b.requiredCategory || 'Professional')})</span></div>
                <div style="font-size:0.82rem;color:#475569;margin-top:4px;">📅 ${esc(b.eventDate || 'TBD')}${timeStr ? ` • 🕒 ${esc(timeStr)}` : ''}${b.eventLocation ? ` • 📍 ${esc(b.eventLocation)}` : ''}</div>
            </div>
            <form id="ev-agreement-form" class="form-grid">
                <div class="field-group full">
                    <label for="ev-ag-service">Agreement / Service Details *</label>
                    <input type="text" id="ev-ag-service" required value="${esc(defaultService)}">
                </div>
                <div class="field-group">
                    <label for="ev-ag-amount">Agreed Fee (₹) *</label>
                    <input type="number" id="ev-ag-amount" min="0" step="0.01" required value="${esc(agreedDefault)}">
                </div>
                <div class="field-group">
                    <label for="ev-ag-advance">Advance Amount (₹)</label>
                    <input type="number" id="ev-ag-advance" min="0" step="0.01" value="0">
                </div>
                <div class="field-group full">
                    <label for="ev-ag-terms">Terms &amp; Conditions *</label>
                    <textarea id="ev-ag-terms" rows="5" required style="width:100%;padding:8px 10px;border:1px solid #cbd5e1;border-radius:8px;font-family:inherit;font-size:0.86rem;">${esc(defaultTerms)}</textarea>
                </div>
                <label style="grid-column:1/-1;display:flex;align-items:center;gap:8px;font-size:0.85rem;font-weight:600;color:#334155;">
                    <input type="checkbox" id="ev-ag-create-pay" checked> Auto-create pending payment record in ledger
                </label>
                <div style="grid-column:1/-1;display:flex;justify-content:flex-end;gap:8px;margin-top:6px;">
                    <button type="button" class="btn-sm btn-secondary" id="ev-ag-cancel">Cancel</button>
                    <button type="submit" class="btn-sm btn-primary" id="ev-ag-submit">Create &amp; Send Agreement →</button>
                </div>
            </form>
        `);

        document.getElementById('ev-ag-cancel')?.addEventListener('click', () => {
            document.getElementById('org-modal').hidden = true;
        });

        document.getElementById('ev-agreement-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const submitBtn = document.getElementById('ev-ag-submit');
            if (submitBtn) submitBtn.disabled = true;
            try {
                await api(`/api/organizer/events/bookings/${b.id}/contract`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        serviceDetails: document.getElementById('ev-ag-service').value.trim(),
                        agreedAmount: Number(document.getElementById('ev-ag-amount').value || 0),
                        advanceAmount: Number(document.getElementById('ev-ag-advance').value || 0),
                        termsAndConditions: document.getElementById('ev-ag-terms').value.trim(),
                        contractStatus: 'SENT',
                        createPaymentRecord: Boolean(document.getElementById('ev-ag-create-pay')?.checked)
                    })
                });
                document.getElementById('org-modal').hidden = true;
                notify(`Event Attendance Agreement sent to ${b.professionalName}!`);
                window.dispatchEvent(new CustomEvent('ew:organizer-payment-updated'));
                await Promise.all([loadProfBookings(), loadOverview()]);
            } catch (err) {
                if (submitBtn) submitBtn.disabled = false;
                notify(err.message || 'Unable to create agreement.', 'error');
            }
        });
    }
    window.EWOpenEventAgreementModal = openEventAgreementModal;

    async function loadProfBookings() {
        const rawRows = await api('/api/organizer/bookings');
        const rows = Array.isArray(rawRows) ? [...rawRows] : [];
        const priority = { ACCEPTED: 0, COUNTEROFFER: 1, PENDING: 2, CONFIRMED: 3, COMPLETED: 4, CANCELLED: 5, REJECTED: 6 };
        rows.sort((a, b) => {
            const pa = priority[String(a.status || '').toUpperCase()] ?? 9;
            const pb = priority[String(b.status || '').toUpperCase()] ?? 9;
            if (pa !== pb) return pa - pb;
            return Number(b.id || 0) - Number(a.id || 0);
        });
        const grid = document.getElementById('prof-bookings-grid');
        if (!grid) return;
        grid.innerHTML = rows.length ? '' : '<p style="color:#6b6878;">No professional bookings yet.</p>';
        rows.forEach((b) => {
            const card = document.createElement('div');
            card.className = 'card';
            const statusUpper = String(b.status || '').toUpperCase();
            const isAccepted = statusUpper === 'ACCEPTED';
            const isCounter = statusUpper === 'COUNTEROFFER';
            const isConfirmed = statusUpper === 'CONFIRMED';
            const isCompleted = statusUpper === 'COMPLETED';
            const isCancelled = statusUpper === 'CANCELLED' || statusUpper === 'REJECTED';
            if (isAccepted) {
                card.style.border = '1.5px solid #86efac';
                card.style.background = 'linear-gradient(180deg, #f0fdf4 0%, #ffffff 35%)';
            }
            const connStatus = String(b.connectionStatus || 'NONE').toUpperCase();
            const isConnected = connStatus === 'ACCEPTED';
            const isPendingSent = connStatus === 'PENDING_SENT';
            const offeredStr = `₹${Number(b.offeredFee || 0).toLocaleString('en-IN')}`;
            const counterStr = b.counterOfferFee ? `<div style="margin-top:4px;color:#b45309;font-weight:700;">Counter Offer: ₹${Number(b.counterOfferFee).toLocaleString('en-IN')}</div>` : '';
            const timeLoc = [b.eventDate, b.startTime, b.eventLocation].filter(Boolean).join(' • ');
            const hasAgreement = Boolean(b.platformContractStatus);
            const agreementSigned = Boolean(b.platformContractSigned);
            const canCreateAgreement = (isAccepted || isConfirmed) && !hasAgreement;
            const agreementBadge = hasAgreement
                ? (agreementSigned
                    ? `<span class="pill" style="background:#dcfce7;color:#166534;border-color:#86efac;font-weight:700;">✍ Agreement Signed${b.platformContractCode ? ' (' + esc(b.platformContractCode) + ')' : ''}</span>`
                    : `<span class="pill" style="background:#fef3c7;color:#92400e;border-color:#fde68a;font-weight:700;">📄 Agreement Sent (${esc(b.platformContractStatus)})</span>`)
                : '';
            card.innerHTML = `
                <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;margin-bottom:6px;">
                    <div>
                        <div style="font-size:0.78rem;color:#6b6878;font-weight:600;">${esc(b.bookingCode)} • ${esc(b.eventName)}</div>
                        <h3 style="margin:2px 0 0;">${esc(b.professionalName)}</h3>
                        <div style="font-size:0.82rem;color:#5c5966;">${esc(b.requiredCategory || 'Professional')}</div>
                    </div>
                    <span class="pill pill-${esc(b.status)}" ${isCounter ? 'style="background:#fef3c7;color:#b45309;"' : (isAccepted ? 'style="background:#dcfce7;color:#166534;font-weight:700;"' : '')}>${isAccepted ? 'ACCEPTED BY PRO' : esc(b.status)}</span>
                </div>
                <div style="font-size:0.84rem;color:#4a4754;margin-bottom:6px;">${esc(timeLoc || 'Date TBD')}</div>
                <div style="font-size:0.86rem;margin-bottom:6px;"><strong>Offered Fee:</strong> ${offeredStr}${counterStr}</div>
                ${agreementBadge ? `<div style="margin-bottom:6px;">${agreementBadge}</div>` : ''}
                ${b.message ? `<p style="font-size:0.82rem;color:#5c5966;margin:0 0 8px;">${esc(b.message)}</p>` : ''}
                <div class="btn-row" style="margin-top:10px;display:flex;flex-wrap:wrap;gap:8px;">
                    ${canCreateAgreement ? '<button type="button" class="btn-sm btn-primary pb-create-agreement">📄 Create Agreement</button>' : ''}
                    ${isCounter ? '<button type="button" class="btn-sm btn-primary pb-acc-counter">Accept Counter</button>' : (isConfirmed ? '<button type="button" class="btn-sm btn-secondary pb-conf-done" disabled style="background:#dcfce7;color:#166534;border-color:#86efac;font-weight:700;cursor:default;">✓ Confirmed</button>' : (!isCompleted && !isCancelled ? '<button type="button" class="btn-sm btn-primary pb-conf">Confirm</button>' : ''))}
                    ${!isCompleted && !isCancelled ? '<button type="button" class="btn-sm btn-secondary pb-comp">Complete</button>' : ''}
                    ${b.professionalId ? `<button type="button" class="btn-sm ${isConnected ? 'btn-primary' : 'btn-secondary'} pb-connect" data-ew-connect-user="${b.professionalId}" ${isPendingSent ? 'disabled' : ''}>${formatBookingConnectLabel(connStatus)}</button>` : ''}
                </div>
            `;
            card.querySelector('.pb-create-agreement')?.addEventListener('click', () => openEventAgreementModal(b));
            card.querySelector('.pb-connect')?.addEventListener('click', async (e) => {
                const btn = e.currentTarget;
                btn.disabled = true;
                try {
                    const res = await api(`/api/organizer/bookings/${b.id}/mutual-connect`, { method: 'POST' });
                    const nextStatus = String(res.connectionStatus || 'PENDING_SENT').toUpperCase();
                    btn.textContent = formatBookingConnectLabel(nextStatus);
                    btn.classList.toggle('btn-primary', nextStatus === 'ACCEPTED');
                    btn.classList.toggle('btn-secondary', nextStatus !== 'ACCEPTED');
                    btn.disabled = nextStatus === 'PENDING_SENT';
                    if (nextStatus === 'ACCEPTED') {
                        notify(`Connected with ${b.professionalName}!`);
                        window.EWWorkflowChat?.openWith?.({ id: Number(b.professionalId), name: b.professionalName });
                    } else {
                        notify(`Mutual Connect request sent to ${b.professionalName}.`);
                    }
                    window.EWWorkflowChat?.syncConnectButtons?.();
                } catch (err) {
                    btn.disabled = false;
                    notify(err.message, 'error');
                }
            });
            card.querySelector('.pb-acc-counter')?.addEventListener('click', async () => {
                try {
                    await api(`/api/organizer/events/bookings/${b.id}/lifecycle`, {
                        method: 'PATCH', headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ action: 'ACCEPT_COUNTEROFFER' })
                    });
                    notify(`Accepted counter offer (₹${Number(b.counterOfferFee || b.offeredFee || 0).toLocaleString('en-IN')}) for ${b.professionalName}.`);
                    await loadProfBookings();
                    loadOverview();
                } catch (err) { notify(err.message, 'error'); }
            });
            card.querySelector('.pb-conf')?.addEventListener('click', async () => {
                try {
                    await api(`/api/organizer/bookings/${b.id}`, { method: 'PATCH', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ status: 'CONFIRMED' }) });
                    await loadProfBookings();
                    loadOverview();
                } catch (err) { notify(err.message, 'error'); }
            });
            card.querySelector('.pb-comp')?.addEventListener('click', async () => {
                try {
                    await api(`/api/organizer/bookings/${b.id}`, { method: 'PATCH', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ status: 'COMPLETED' }) });
                    await loadProfBookings();
                    loadOverview();
                } catch (err) { notify(err.message, 'error'); }
            });
            grid.appendChild(card);
        });
    }

    async function loadClientEnquiries() {
        const [rows, brandRows] = await Promise.all([
            api('/api/organizer/client-enquiries').catch(() => []),
            api('/api/organizer/brand-enquiries').catch(() => [])
        ]);
        const pendingCount = rows.filter((q) => String(q.status || '').toUpperCase() === 'ENQUIRY_SENT').length
            + brandRows.filter((b) => String(b.status || '').toUpperCase() === 'ENQUIRY SENT').length;
        const ceBadge = document.getElementById('org-client-enq-badge');
        if (ceBadge) {
            ceBadge.textContent = String(pendingCount);
            ceBadge.hidden = pendingCount <= 0;
        }
        const brandTbody = document.getElementById('brand-event-enquiries-tbody');
        if (brandTbody) {
            brandTbody.innerHTML = brandRows.length ? '' : '<tr><td colspan="8">No Brand Event &amp; Venue enquiries received yet.</td></tr>';
            brandRows.forEach((b) => {
                const tr = document.createElement('tr');
                const dates = b.startDate ? `${b.startDate}${b.endDate && b.endDate !== b.startDate ? ' to ' + b.endDate : ''}` : 'TBD';
                const timing = b.startTime ? `${b.startTime}${b.endTime ? ' – ' + b.endTime : ''}` : 'TBD';
                const budget = b.budgetAmount ? `${b.currency || 'INR'} ${Number(b.budgetAmount).toLocaleString('en-IN')} (${b.rateUnit || 'Full Event'})` : 'On Enquiry';
                const quoteText = b.quoteAmount ? `<div style="margin-top:4px;color:#047857;font-weight:700;">Quote: ${esc(b.currency || 'INR')} ${Number(b.quoteAmount).toLocaleString('en-IN')} (${esc(b.quoteUnit || 'Full Event')})</div>` : '';
                const videos = (b.attachedPromoVideos || []).length
                    ? `<div style="margin-top:4px;font-size:0.78rem;"><strong>Promo Videos:</strong> ${b.attachedPromoVideos.map((v) => `<a href="${esc(v.videoUrl)}" target="_blank" rel="noopener noreferrer">${esc(v.title)}</a>`).join(', ')}</div>`
                    : '';
                const supportText = (b.supportNeeded || []).length ? esc(b.supportNeeded.join(', ')) : '—';
                const stUpper = String(b.status || '').toUpperCase();
                const canRespond = stUpper === 'ENQUIRY SENT' || stUpper === 'QUOTE RECEIVED' || stUpper === 'NEGOTIATING' || stUpper === 'NEGOTIATION REQUESTED';
                const canComplete = stUpper === 'BOOKED' || stUpper === 'BOOKING APPROVED' || stUpper === 'ACCEPTED';
                tr.innerHTML = `
                    <td><strong>${esc(b.enquiryCode)}</strong></td>
                    <td>
                        <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;">
                            <strong>${esc(b.brandName)}</strong>
                            <button type="button" class="btn-sm btn-secondary be-brand-profile" style="padding:2px 8px;font-size:0.74rem;">View Profile</button>
                        </div>
                        ${b.brandContactPerson ? `<div style="font-size:0.78rem;color:var(--text-muted);">Contact: ${esc(b.brandContactPerson)}</div>` : ''}
                        <div style="font-size:0.78rem;color:var(--text-muted);">✉ ${esc(b.brandEmail || '')}</div>
                        ${b.brandPhone ? `<div style="font-size:0.78rem;color:var(--text-muted);">📞 ${esc(b.brandPhone)}</div>` : ''}
                    </td>
                    <td><div><strong>${esc(b.serviceType)}</strong></div><div style="font-size:0.78rem;color:var(--text-muted);">${esc(b.selectedVenueName ? b.selectedVenueName + ' · ' : '')}${esc(b.placeLocality || '')}</div>${(b.eventTypes || []).length ? `<div style="display:flex;flex-wrap:wrap;gap:4px;margin-top:4px">${b.eventTypes.map((t) => `<span class="pill" style="font-size:0.72rem;padding:2px 8px;background:#fff1f2;color:#991b1b;border:1px solid #fecdd3">${esc(t)}</span>`).join('')}</div>` : ''}</td>
                    <td><div>${esc(dates)}</div><div style="font-size:0.78rem;color:var(--text-muted);">${esc(timing)}${b.setupBufferHours ? ' · Buffer: ' + esc(b.setupBufferHours) : ''}</div></td>
                    <td><div>${esc(budget)}</div>${quoteText}</td>
                    <td style="max-width:260px;font-size:0.82rem;">${supportText}${videos}${b.additionalNotes ? `<div style="margin-top:4px;color:var(--text-muted);">${esc(b.additionalNotes)}</div>` : ''}</td>
                    <td><span class="pill">${esc(b.status || 'Enquiry Sent')}</span></td>
                    <td style="display:flex;gap:4px;flex-wrap:wrap;">
                        ${canRespond ? `
                            <button type="button" class="btn-sm btn-primary be-accept">Accept</button>
                            <button type="button" class="btn-sm btn-secondary be-quote">Send Quote</button>
                            <button type="button" class="btn-sm btn-secondary be-negotiate">Negotiate</button>
                            <button type="button" class="btn-sm btn-danger be-decline">Decline</button>
                        ` : (canComplete ? `<button type="button" class="btn-sm btn-primary be-complete">Mark Completed</button>` : '—')}
                    </td>`;
                tr.querySelectorAll('.be-brand-profile').forEach((btn) => btn.addEventListener('click', () => {
                    const bp = b.brandProfile || {};
                    openModal(`Brand Company Profile — ${bp.brandName || b.brandName}`, `
                        <div style="display:grid;gap:0.75rem;font-size:0.9rem;">
                            <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:0.65rem;padding:0.85rem;border-radius:10px;background:#faf8f5;border:1px solid #e7e2d9;">
                                <div><strong>Brand Name:</strong><br>${esc(bp.brandName || b.brandName)}</div>
                                <div><strong>Legal Entity:</strong><br>${esc(bp.legalEntityName || '—')}</div>
                                <div><strong>Official Email:</strong><br>${esc(bp.email || b.brandEmail || '—')}</div>
                                <div><strong>Phone Number:</strong><br>${esc(bp.phone || b.brandPhone || '—')}</div>
                                <div><strong>Contact Person:</strong><br>${esc(bp.contactPerson || b.brandContactPerson || '—')}${bp.contactDesignation ? ' (' + esc(bp.contactDesignation) + ')' : ''}</div>
                                <div><strong>Industry &amp; Type:</strong><br>${esc(bp.industryCategory || '—')}${bp.companyType ? ' · ' + esc(bp.companyType) : ''}</div>
                                <div><strong>Established Year:</strong><br>${esc(bp.establishedYear || '—')}</div>
                                <div><strong>GSTIN:</strong><br>${esc(bp.gstin || '—')}</div>
                                ${bp.websiteUrl ? `<div><strong>Website:</strong><br><a href="${esc(bp.websiteUrl)}" target="_blank" rel="noopener noreferrer">${esc(bp.websiteUrl)}</a></div>` : ''}
                                ${bp.instagramHandle ? `<div><strong>Instagram:</strong><br>${esc(bp.instagramHandle)}</div>` : ''}
                                ${bp.address ? `<div style="grid-column:1/-1;"><strong>Address:</strong><br>${esc(bp.address)}</div>` : ''}
                            </div>
                            ${bp.aboutCompany ? `<div><strong>About Brand</strong><p style="margin:0.3rem 0 0;color:var(--text-muted);">${esc(bp.aboutCompany)}</p></div>` : ''}
                        </div>
                    `);
                }));
                tr.querySelector('.be-complete')?.addEventListener('click', async () => {
                    try {
                        await api(`/api/organizer/brand-enquiries/${encodeURIComponent(b.enquiryCode)}/complete`, {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({})
                        });
                        notify(`Marked ${b.enquiryCode} as Completed. Brand can now Rate & Review.`);
                        await loadClientEnquiries();
                    } catch (err) {
                        notify(err.message || 'Could not mark completed', 'error');
                    }
                });
                tr.querySelector('.be-accept')?.addEventListener('click', async () => {
                    try {
                        await api(`/api/organizer/brand-enquiries/${encodeURIComponent(b.enquiryCode)}/accept`, {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({})
                        });
                        notify(`Accepted enquiry ${b.enquiryCode} from ${b.brandName}.`);
                        await loadClientEnquiries();
                    } catch (err) {
                        notify(err.message || 'Could not accept enquiry', 'error');
                    }
                });
                const openQuoteOrNegotiateModal = (mode) => {
                    const isNegotiate = mode === 'negotiate';
                    openModal(`${isNegotiate ? 'Negotiate Offer' : 'Send Quote'} — ${b.enquiryCode} (${b.brandName})`, `
                        <form id="org-be-quote-form" style="display:grid;gap:0.75rem;">
                            <label>${isNegotiate ? 'Counter-Offer Amount' : 'Quote Amount'} (${esc(b.currency || 'INR')}) *<input type="number" id="be-q-amt" min="1" step="any" required value="${esc(b.quoteAmount || b.budgetAmount || '')}" style="width:100%;padding:0.55rem;border:1px solid #d6d3cd;border-radius:8px;"></label>
                            <label>Rate Unit<select id="be-q-unit" style="width:100%;padding:0.55rem;border:1px solid #d6d3cd;border-radius:8px;"><option value="Full Event" ${b.rateUnit === 'Full Event' ? 'selected' : ''}>Full Event</option><option value="Per Day" ${b.rateUnit === 'Per Day' ? 'selected' : ''}>Per Day</option></select></label>
                            <label>${isNegotiate ? 'Negotiation Message / Terms' : 'Quote Notes / Inclusions'}<textarea id="be-q-notes" rows="3" placeholder="Venue availability, AV/LED specs, setup inclusions, or counter-offer terms..." style="width:100%;padding:0.55rem;border:1px solid #d6d3cd;border-radius:8px;">${esc(b.quoteNotes || '')}</textarea></label>
                            <button type="submit" class="btn-sm btn-primary">${isNegotiate ? 'Send Negotiation Offer' : 'Send Quote to Brand'}</button>
                        </form>
                    `);
                    document.getElementById('org-be-quote-form')?.addEventListener('submit', async (ev) => {
                        ev.preventDefault();
                        try {
                            const endpoint = isNegotiate
                                ? `/api/organizer/brand-enquiries/${encodeURIComponent(b.enquiryCode)}/negotiate`
                                : `/api/organizer/brand-enquiries/${encodeURIComponent(b.enquiryCode)}/quote`;
                            await api(endpoint, {
                                method: 'POST',
                                headers: { 'Content-Type': 'application/json' },
                                body: JSON.stringify({
                                    quoteAmount: document.getElementById('be-q-amt').value,
                                    quoteUnit: document.getElementById('be-q-unit').value,
                                    quoteNotes: document.getElementById('be-q-notes').value
                                })
                            });
                            closeModal();
                            notify(`${isNegotiate ? 'Negotiation offer' : 'Quote'} sent to ${b.brandName} for ${b.enquiryCode}`);
                            await loadClientEnquiries();
                        } catch (err) {
                            notify(err.message || 'Could not submit response', 'error');
                        }
                    });
                };
                tr.querySelector('.be-quote')?.addEventListener('click', () => openQuoteOrNegotiateModal('quote'));
                tr.querySelector('.be-negotiate')?.addEventListener('click', () => openQuoteOrNegotiateModal('negotiate'));
                tr.querySelector('.be-decline')?.addEventListener('click', async () => {
                    try {
                        await api(`/api/organizer/brand-enquiries/${encodeURIComponent(b.enquiryCode)}/decline`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({}) });
                        notify(`Enquiry ${b.enquiryCode} declined.`);
                        await loadClientEnquiries();
                    } catch (err) {
                        notify(err.message || 'Could not decline enquiry', 'error');
                    }
                });
                brandTbody.appendChild(tr);
            });
        }
        const tbody = document.getElementById('client-enquiries-tbody');
        if (!tbody) return;
        tbody.innerHTML = rows.length ? '' : '<tr><td colspan="8">No client enquiries received yet.</td></tr>';
        rows.forEach((q) => {
            const tr = document.createElement('tr');
            const st = String(q.status || 'ENQUIRY_SENT').toUpperCase();
            const cStatus = String(q.contractStatus || 'NONE').toUpperCase();
            const contractSigned = Boolean(q.contractSigned);
            const hasContract = Boolean(q.contractId) && cStatus !== 'NONE';
            const totalAmt = Number(q.totalAmount || q.amount || 0);
            const paidAmt = Number(q.paidAmount || 0);
            const remAmt = Number(q.remainingBalance != null ? q.remainingBalance : Math.max(0, totalAmt - paidAmt));
            const paySt = String(q.paymentStatus || 'PENDING').toUpperCase();
            const budget = totalAmt > 0 ? `₹${totalAmt.toLocaleString('en-IN')}` : 'On Enquiry';
            const locMatch = String(q.notes || '').match(/Location URL:\s*(https?:\/\/[^\s|]+)/i);
            const locLinkHtml = locMatch ? `<div style="margin-top:4px;"><a href="${esc(locMatch[1])}" target="_blank" rel="noopener noreferrer" style="color:#be123c;font-weight:700;">📍 Open Location Link ↗</a></div>` : '';
            tr.innerHTML = `
                <td><strong>${esc(q.bookingCode)}</strong></td>
                <td><div><strong>${esc(q.clientName)}</strong></div><div style="font-size:0.78rem;color:var(--text-muted);">${esc(q.clientPhone || '')}${q.clientEmail ? ' • ' + esc(q.clientEmail) : ''}</div></td>
                <td><div><strong>${esc(q.title)}</strong></div><div style="font-size:0.78rem;color:var(--text-muted);">${esc(q.venueOrHost || '')}</div></td>
                <td>${esc(q.scheduledSlot || 'TBD')}</td>
                <td>
                    <div>${budget}</div>
                    ${totalAmt > 0 ? `<div style="font-size:0.76rem;color:#64748b;">Paid: ₹${paidAmt.toLocaleString('en-IN')} • Rem: ₹${remAmt.toLocaleString('en-IN')}</div>` : ''}
                </td>
                <td style="max-width:260px;font-size:0.82rem;">${esc(q.notes || '—')}${locLinkHtml}</td>
                <td>
                    <div><span class="pill">${esc(st)}</span></div>
                    <div style="margin-top:4px;font-size:0.75rem;">
                        ${contractSigned
                            ? `<span class="pill" style="background:#dcfce7;color:#166534;">✅ Signed (${esc(q.contractNumber)})</span>`
                            : hasContract
                                ? `<span class="pill" style="background:#fef3c7;color:#92400e;">⏳ Sent (${esc(q.contractNumber)})</span>`
                                : '<span class="pill">📄 No Contract</span>'}
                    </div>
                    ${hasContract ? `<div style="margin-top:4px;font-size:0.74rem;color:#475569;">Pay: <strong>${esc(paySt)}</strong></div>` : ''}
                </td>
                <td>
                    ${st === 'CONFIRMED' || st === 'PAID' || st === 'PARTIALLY_PAID'
                        ? `<span class="pill" style="background:#dcfce7;color:#166534;border-color:#86efac;">✓ ${esc(st)}</span>`
                        : st === 'DECLINED'
                            ? '<span class="pill" style="background:#fee2e2;color:#991b1b;border-color:#fca5a5;">✕ Declined</span>'
                            : `
                                <button type="button" class="btn-sm btn-primary ce-act" data-st="CONFIRMED">Confirm</button>
                                ${st === 'REVIEWED' ? '' : '<button type="button" class="btn-sm btn-secondary ce-act" data-st="REVIEWED">Reviewed</button>'}
                                <button type="button" class="btn-sm btn-danger ce-act" data-st="DECLINED">Decline</button>
                            `}
                    ${st !== 'DECLINED' && !hasContract ? `<button type="button" class="btn-sm btn-primary ce-contract">📄 Create Contract</button>` : ''}
                    ${q.clientUserId ? `<button type="button" class="btn-sm btn-secondary ce-connect" data-ew-connect-user="${q.clientUserId}">🤝 Mutual Connect</button>` : ''}
                </td>`;
            tr.querySelector('.ce-contract')?.addEventListener('click', () => {
                openModal(`📄 Create Contract — ${q.bookingCode} (${q.clientName})`, `
                    <form id="ce-contract-form" style="display:grid;gap:12px;">
                        <div style="font-size:0.86rem;color:#475569;">Client: <strong>${esc(q.clientName)}</strong> • Event: <strong>${esc(q.title)}</strong></div>
                        <div class="field-group">
                            <label for="cec-amt">Agreed Contract Amount (₹) *</label>
                            <input type="number" id="cec-amt" min="1" step="1" required value="${totalAmt > 0 ? totalAmt : 25000}">
                        </div>
                        <div class="field-group">
                            <label for="cec-terms">Contract Terms &amp; Conditions</label>
                            <textarea id="cec-terms" rows="3" placeholder="Deliverables, schedule, and payment terms...">Standard Event Management & Client Contract (${esc(q.bookingCode)}). Payment unlocks after both parties sign.</textarea>
                        </div>
                        <div style="display:flex;justify-content:flex-end;gap:8px;">
                            <button type="submit" class="btn-sm btn-primary">Create &amp; Send Contract</button>
                        </div>
                    </form>
                `);
                document.getElementById('ce-contract-form')?.addEventListener('submit', async (ev) => {
                    ev.preventDefault();
                    try {
                        const agreedAmount = Number(document.getElementById('cec-amt').value || 0);
                        const termsAndConditions = document.getElementById('cec-terms').value.trim();
                        await api(`/api/organizer/client-enquiries/${q.id}/contract`, {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ agreedAmount, termsAndConditions })
                        });
                        closeModal();
                        notify(`Contract created and sent to ${q.clientName}!`);
                        await loadClientEnquiries();
                    } catch (err) {
                        notify(err.message || 'Could not create contract', 'error');
                    }
                });
            });
            tr.querySelector('.ce-connect')?.addEventListener('click', (e) => {
                window.EWWorkflowChat?.mutualConnect({ targetUserId: Number(q.clientUserId) }, e.currentTarget);
            });
            tr.querySelectorAll('.ce-act').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    btn.disabled = true;
                    try {
                        await api(`/api/organizer/client-enquiries/${q.id}`, {
                            method: 'PATCH',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ status: btn.dataset.st })
                        });
                        notify(`Enquiry ${q.bookingCode} marked ${btn.dataset.st}`);
                        await loadClientEnquiries();
                    } catch (err) {
                        btn.disabled = false;
                        notify(err.message || 'Could not update enquiry', 'error');
                    }
                });
            });
            tbody.appendChild(tr);
        });

        const agrBody = document.getElementById('org-agr-tbody');
        if (agrBody) {
            try {
                const agrs = await api('/api/organizer/vendor-agreements');
                agrBody.innerHTML = agrs.length ? '' : '<tr><td colspan="7">No vendor service agreements generated yet.</td></tr>';
                agrs.forEach((a) => {
                    const tr = document.createElement('tr');
                    tr.innerHTML = `
                        <td><strong>${esc(a.agreementCode)}</strong><br><small>${esc(a.title)}</small></td>
                        <td>${esc(a.bookingCode)}</td>
                        <td>${esc(a.vendorName)}</td>
                        <td>${a.vendorSigned ? 'Signed ✓' : 'Pending'}</td>
                        <td>${a.clientSigned ? 'Signed ✓' : 'Pending'}</td>
                        <td><span class="pill">${esc(a.status)}</span></td>
                        <td class="btn-row">
                            ${!a.clientSigned ? `<button type="button" class="btn-sm btn-primary agr-sign">E-Sign Agreement</button>` : ''}
                            <a href="${esc(a.pdfUrl)}" target="_blank" class="btn-sm btn-secondary">PDF</a>
                        </td>`;
                    tr.querySelector('.agr-sign')?.addEventListener('click', async () => {
                        try {
                            await api(`/api/organizer/vendor-agreements/${a.id}/sign`, { method: 'POST' });
                            notify(`Agreement ${a.agreementCode} signed!`);
                            loadPayments();
                        } catch (err) { notify(err.message, 'error'); }
                    });
                    agrBody.appendChild(tr);
                });
            } catch (_) {
                agrBody.innerHTML = '<tr><td colspan="7">Unable to load agreements right now.</td></tr>';
            }
        }
    }

    async function loadShortlist() {
        const rows = await api('/api/organizer/shortlist');
        const tbody = document.getElementById('shortlist-tbody');
        tbody.innerHTML = rows.length ? '' : '<tr><td colspan="6">No shortlisted professionals.</td></tr>';
        rows.forEach((s) => {
            const tr = document.createElement('tr');
            tr.innerHTML = `<td>${esc(s.eventName)}</td><td><strong>${esc(s.professionalName)}</strong></td><td>${esc(s.category)}</td><td>${esc(s.city)}</td><td>₹${s.quotedCharge}</td><td><button type="button" class="btn-sm btn-danger sl-del">Remove</button></td>`;
            tr.querySelector('.sl-del').addEventListener('click', async () => { await api(`/api/organizer/shortlist/${s.id}`, { method: 'DELETE' }); loadShortlist(); });
            tbody.appendChild(tr);
        });

        const agrBody = document.getElementById('org-agr-tbody');
        if (agrBody) {
            try {
                const agrs = await api('/api/organizer/vendor-agreements');
                agrBody.innerHTML = agrs.length ? '' : '<tr><td colspan="7">No vendor service agreements generated yet.</td></tr>';
                agrs.forEach((a) => {
                    const tr = document.createElement('tr');
                    tr.innerHTML = `
                        <td><strong>${esc(a.agreementCode)}</strong><br><small>${esc(a.title)}</small></td>
                        <td>${esc(a.bookingCode)}</td>
                        <td>${esc(a.vendorName)}</td>
                        <td>${a.vendorSigned ? 'Signed ✓' : 'Pending'}</td>
                        <td>${a.clientSigned ? 'Signed ✓' : 'Pending'}</td>
                        <td><span class="pill">${esc(a.status)}</span></td>
                        <td class="btn-row">
                            ${!a.clientSigned ? `<button type="button" class="btn-sm btn-primary agr-sign">E-Sign Agreement</button>` : ''}
                            <a href="${esc(a.pdfUrl)}" target="_blank" class="btn-sm btn-secondary">PDF</a>
                        </td>`;
                    tr.querySelector('.agr-sign')?.addEventListener('click', async () => {
                        try {
                            await api(`/api/organizer/vendor-agreements/${a.id}/sign`, { method: 'POST' });
                            notify(`Agreement ${a.agreementCode} signed!`);
                            loadPayments();
                        } catch (err) { notify(err.message, 'error'); }
                    });
                    agrBody.appendChild(tr);
                });
            } catch (_) {
                agrBody.innerHTML = '<tr><td colspan="7">Unable to load agreements right now.</td></tr>';
            }
        }
    }

    async function checkoutViaRazorpay({ amount, paymentMethod, receipt, description, metadata, buttonEl }) {
        if (!window.EWRazorpay) {
            throw new Error('Razorpay Checkout utility is not loaded.');
        }
        const methodMap = {
            UPI: 'UPI',
            CARD: 'Card',
            NET_BANKING: 'NetBanking',
            RAZORPAY: 'UPI'
        };
        const isGeneric = String(paymentMethod || 'RAZORPAY').toUpperCase() === 'RAZORPAY';
        const rzpMethod = methodMap[String(paymentMethod || 'UPI').toUpperCase()] || 'UPI';
        document.getElementById('org-modal').hidden = true;
        const verifyRes = await window.EWRazorpay.checkout({
            amount,
            currency: 'INR',
            receipt,
            description,
            paymentMethod: isGeneric ? '' : rzpMethod,
            showMethodPicker: isGeneric,
            buttonEl,
            metadata: Object.assign({}, metadata || {}, { paymentMethod: rzpMethod })
        });
        return {
            paymentMethod: 'RAZORPAY',
            razorpayPaymentId: verifyRes?.paymentId || verifyRes?.razorpay_payment_id || ''
        };
    }

    // 9. VENUE SEARCH & BOOKING WORKFLOW
    window.__ewStarPickerHtml = (inputId, initial = 5) => `
        <div class="ew-star-picker" data-for="${inputId}" style="display:flex;align-items:center;gap:6px;padding:6px 0;">
            ${[1, 2, 3, 4, 5].map((n) => `<button type="button" class="ew-star-btn" data-val="${n}" aria-label="${n} star" style="background:none;border:none;cursor:pointer;font-size:1.65rem;line-height:1;padding:0 2px;color:${n <= initial ? '#F59E0B' : '#CBD5E1'};transition:transform 0.12s;">★</button>`).join('')}
            <span id="${inputId}-label" style="margin-left:8px;font-size:0.84rem;font-weight:700;color:#475569;">${initial} / 5</span>
            <input type="hidden" id="${inputId}" value="${initial}">
        </div>`;
    window.__ewWireStarPicker = (inputId) => {
        const wrap = document.querySelector(`.ew-star-picker[data-for="${inputId}"]`);
        const inp = document.getElementById(inputId);
        const lbl = document.getElementById(`${inputId}-label`);
        if (!wrap || !inp) return;
        const paint = (val) => {
            wrap.querySelectorAll('.ew-star-btn').forEach((s) => {
                s.style.color = Number(s.dataset.val) <= val ? '#F59E0B' : '#CBD5E1';
            });
            if (lbl) lbl.textContent = `${val} / 5`;
        };
        wrap.querySelectorAll('.ew-star-btn').forEach((s) => {
            s.addEventListener('click', () => {
                const v = Number(s.dataset.val);
                inp.value = String(v);
                paint(v);
            });
            s.addEventListener('mouseenter', () => paint(Number(s.dataset.val)));
            s.addEventListener('mouseleave', () => paint(Number(inp.value || 5)));
        });
    };
    async function loadVenuesWorkflow() {
        await refreshEventsCache();
        const params = new URLSearchParams();
        const c = document.getElementById('vs-city').value.trim();
        const t = document.getElementById('vs-type').value;
        const cat = document.getElementById('vs-cat').value;
        const cap = document.getElementById('vs-cap').value;
        const max = document.getElementById('vs-max').value;
        if (c) params.set('city', c); if (t) params.set('venueType', t); if (cat) params.set('venueCategory', cat);
        if (cap) params.set('guests', cap); if (max) params.set('maxBudget', max);

        const [venues, enquiries, quotations, bookings] = await Promise.all([
            api(`/api/organizer/venues/search?${params.toString()}`),
            api('/api/organizer/venues/enquiries'),
            api('/api/organizer/venues/quotations'),
            api('/api/organizer/venues/bookings')
        ]);

        const terminalStatuses = new Set(['CANCELLED', 'REJECTED', 'DECLINED']);
        const grid = document.getElementById('org-venues-grid');
        grid.innerHTML = '';
        if (!venues.length) grid.innerHTML = '<p class="brand-subtitle">No approved venues match your filters.</p>';
        venues.forEach((v) => {
            const activeBk = bookings.find((b) => (b.venueId === v.id || b.venueName === v.venueName) && !terminalStatuses.has(String(b.status || '').toUpperCase()));
            const activeEnq = enquiries.find((e) => (e.venueId === v.id || e.venueName === v.venueName) && !terminalStatuses.has(String(e.status || '').toUpperCase()));
            const hasPrev = Boolean(activeBk || activeEnq);
            const enqLabel = hasPrev ? 'Book Another Date' : 'Send Enquiry';
            const card = document.createElement('article');
            card.className = 'studio-work-card';
            card.innerHTML = `
                <img class="work-card-img" src="${v.coverImageUrl || '/images/vendor-slide-2.jpg'}" alt="${esc(v.venueName)}">
                <span class="module-tag">${esc(v.venueType)} • ${esc(v.venueCategory || 'Indoor')}</span>
                <h3>${esc(v.venueName)}</h3>
                <p>${esc(v.areaLocality ? v.areaLocality + ', ' : '')}${esc(v.city)} • Cap: ${v.minCapacity}-${v.maxCapacity}</p>
                <p><strong>₹${Number(v.pricePerDay || 0).toLocaleString('en-IN')}/day</strong></p>
                <div class="btn-row">
                    <button type="button" class="btn-sm btn-primary v-enq">${enqLabel}</button>
                    <button type="button" class="btn-sm btn-secondary v-wish">Wishlist</button>
                </div>
            `;
            card.querySelector('.v-enq').addEventListener('click', (evClick) => {
                const btn = evClick.currentTarget;
                if (btn.disabled) return;
                const defEv = eventsCache[0];
                const todayIso = new Date().toISOString().slice(0, 10);
                const defDate = defEv?.eventDate || new Date(Date.now() + 7 * 86400000).toISOString().slice(0, 10);
                const evOpts = eventsCache.map((ev) => `<option value="${ev.id}" data-date="${esc(ev.eventDate || '')}" data-guests="${ev.expectedGuests || 300}">${esc(ev.eventName)} (${esc(ev.eventDate || '')})</option>`).join('');
                openModal(`Send Venue Enquiry — ${v.venueName}`, `
                    <form id="org-ven-enq-form" class="form-grid">
                        <div class="field-group"><label for="m-ven-ev">Select Event</label><select id="m-ven-ev">${evOpts || '<option value="">General Event</option>'}</select></div>
                        <div class="field-group"><label for="m-ven-date">Booking Date *</label><input type="date" id="m-ven-date" min="${todayIso}" value="${esc(defDate)}" required></div>
                        <div class="field-group"><label for="m-ven-end">End Date (Optional)</label><input type="date" id="m-ven-end" min="${todayIso}"></div>
                        <div class="field-group"><label for="m-ven-guests">Expected Guests</label><input type="number" id="m-ven-guests" min="1" value="${defEv?.expectedGuests || 300}"></div>
                        <div class="field-group" style="grid-column:1/-1;"><label for="m-ven-msg">Requirements / Notes *</label><textarea id="m-ven-msg" rows="2" required>Venue enquiry from Event Management Dashboard</textarea></div>
                        <div id="org-ven-enq-calendar" style="grid-column:1/-1;"></div>
                        <div style="grid-column:1/-1;display:flex;justify-content:flex-end;gap:8px;">
                            <button type="button" class="btn-sm btn-secondary" onclick="document.getElementById('org-modal').hidden=true;">Cancel</button>
                            <button type="submit" class="btn-sm btn-primary">Send Venue Enquiry</button>
                        </div>
                    </form>
                `);
                const venStartEl = document.getElementById('m-ven-date');
                const venEndEl = document.getElementById('m-ven-end');
                document.getElementById('m-ven-ev')?.addEventListener('change', (selEv) => {
                    const opt = selEv.target.selectedOptions?.[0];
                    if (opt?.dataset?.date && venStartEl) {
                        venStartEl.value = opt.dataset.date;
                        venStartEl.dispatchEvent(new Event('change', { bubbles: true }));
                    }
                    if (opt?.dataset?.guests) {
                        const gEl = document.getElementById('m-ven-guests');
                        if (gEl) gEl.value = opt.dataset.guests;
                    }
                });
                let venCalInstance = null;
                if (window.EWAvailabilityCalendar) {
                    venCalInstance = window.EWAvailabilityCalendar.mount(document.getElementById('org-ven-enq-calendar'), {
                        title: `Venue Availability Calendar — ${v.venueName}`,
                        subtitle: 'Green = Available (1st click Start, 2nd click End; + Add Date Range to extend) · Red = Booked',
                        startInput: venStartEl,
                        endInput: venEndEl,
                        fetchMonthAvailability: (startIso, endIso) =>
                            api(`/api/public/venues/${v.id}/availability?start=${startIso}&end=${endIso}`),
                        onBlockedClick: (iso) => notify(`${iso} is already booked/blocked for ${v.venueName}. Choose a green date.`, 'error')
                    });
                }
                document.getElementById('org-ven-enq-form').addEventListener('submit', async (e) => {
                    e.preventDefault();
                    const submitBtn = e.target.querySelector('button[type="submit"]');
                    if (submitBtn) { submitBtn.disabled = true; submitBtn.textContent = 'Sending...'; }
                    try {
                        const evSel = document.getElementById('m-ven-ev');
                        const selectedEv = eventsCache.find((x) => String(x.id) === String(evSel?.value));
                        const venRanges = venCalInstance?.getRanges ? venCalInstance.getRanges() : [];
                        const res = await api(`/api/organizer/venues/${v.id}/enquiries`, {
                            method: 'POST', headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({
                                eventId: selectedEv?.id || null,
                                eventName: selectedEv?.eventName || 'Event',
                                eventType: selectedEv?.eventType || 'Wedding',
                                eventDate: venRanges.length ? venRanges.map(r => r.startDate).sort()[0] : venStartEl?.value,
                                eventEndDate: venRanges.length ? venRanges.map(r => r.endDate).sort().slice(-1)[0] : (venEndEl?.value || null),
                                dateRanges: venRanges,
                                guestCount: Number(document.getElementById('m-ven-guests')?.value || 300),
                                budget: v.pricePerDay,
                                message: document.getElementById('m-ven-msg')?.value.trim() || 'Venue enquiry from Event Management Dashboard'
                            })
                        });
                        document.getElementById('org-modal').hidden = true;
                        notify(`Enquiry ${res.enquiryCode} sent to ${v.venueName}!`);
                        loadVenuesWorkflow();
                    } catch (err) {
                        if (submitBtn) { submitBtn.disabled = false; submitBtn.textContent = 'Send Venue Enquiry'; }
                        notify(err.message, 'error');
                    }
                });
            });
            card.querySelector('.v-wish').addEventListener('click', async () => {
                try {
                    await api('/api/organizer/wishlist', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ itemType: 'VENUE', targetId: v.id, title: v.venueName, subtitle: `${v.venueType} • ${v.city}` }) });
                    notify('Venue saved to wishlist.');
                } catch (err) { notify(err.message, 'error'); }
            });
            grid.appendChild(card);
        });

        document.getElementById('org-ven-enq-tbody').innerHTML = enquiries.length
            ? enquiries.map((e) => `<tr><td><strong>${esc(e.enquiryCode)}</strong></td><td>${esc(e.eventName || e.eventType)}</td><td>${esc(e.venueName)}</td><td>${esc(e.dateRangesSummary || e.eventDate)}</td><td><span class="pill">${esc(e.status)}</span></td></tr>`).join('')
            : '<tr><td colspan="5">No venue enquiries sent yet.</td></tr>';

        const qBody = document.getElementById('org-ven-qtn-tbody');
        qBody.innerHTML = quotations.length ? '' : '<tr><td colspan="6">No quotations received yet.</td></tr>';
        quotations.forEach((q) => {
            const tr = document.createElement('tr');
            tr.innerHTML = `
                <td><strong>${esc(q.quotationCode)}</strong></td><td>${esc(q.venueName)}</td><td>${esc(q.eventDate)}</td>
                <td>₹${q.totalAmount} (Adv ₹${q.advanceAmount})</td><td><span class="pill">${esc(q.status)}</span></td>
                <td class="btn-row">
                    ${q.status === 'SENT'
                        ? '<button type="button" class="btn-sm btn-primary q-acc">Accept</button><button type="button" class="btn-sm btn-danger q-rej">Reject</button>'
                        : `<button type="button" class="btn-sm btn-secondary" disabled>${esc(q.status)}</button>`}
                </td>
            `;
            const lockVenueQtnBtns = (busy) => tr.querySelectorAll('.q-acc, .q-rej').forEach((b) => { b.disabled = busy; });
            tr.querySelector('.q-acc')?.addEventListener('click', async () => {
                const adv = Number(q.advanceAmount || 0);
                if (adv > 0) {
                    openModal(`Accept Quotation & Pay Advance (${esc(q.quotationCode)})`, `
                        <form id="ven-adv-form" class="form-grid">
                            <p style="grid-column:1/-1;margin:0;color:#475569;font-size:0.86rem;">
                                Venue: <strong>${esc(q.venueName)}</strong> • Total: <strong>₹${q.totalAmount}</strong> • Required Advance: <strong>₹${adv}</strong><br>
                                <em>Note: Event date will be marked CONFIRMED & blocked only after advance payment.</em>
                            </p>
                            <div class="field-group"><label for="m-va-amt">Advance Amount (₹) *</label><input type="number" id="m-va-amt" min="1" max="${Number(q.totalAmount || adv)}" value="${adv}" required></div>
                            <div class="field-group"><label for="m-va-mth">Payment Method (via Razorpay)</label><select id="m-va-mth"><option value="RAZORPAY">Razorpay (UPI / Card / NetBanking)</option><option value="UPI">Razorpay UPI</option><option value="CARD">Razorpay Card</option><option value="NET_BANKING">Razorpay Net Banking</option></select></div>
                            <div style="grid-column:1/-1;display:flex;gap:8px;flex-wrap:wrap;">
                                <button type="submit" class="btn-sm btn-primary">Pay Advance via Razorpay &amp; Confirm</button>
                                <button type="button" id="m-va-later" class="btn-sm btn-secondary">Accept Only (Pay Later)</button>
                            </div>
                        </form>
                    `);
                    document.getElementById('ven-adv-form').addEventListener('submit', async (evSub) => {
                        evSub.preventDefault();
                        const payAmt = Number(document.getElementById('m-va-amt').value || 0);
                        const payMth = document.getElementById('m-va-mth').value || 'RAZORPAY';
                        const subBtn = evSub.currentTarget.querySelector('button[type="submit"]');
                        try {
                            const rzp = await checkoutViaRazorpay({
                                amount: payAmt,
                                paymentMethod: payMth,
                                receipt: `ven_qt_${q.id}`,
                                description: `Venue Advance: ${q.venueName} (${q.quotationCode})`,
                                metadata: { moduleType: 'VENUE_ADVANCE', quotationId: q.id, bookingCode: q.quotationCode },
                                buttonEl: subBtn
                            });
                            await api(`/api/organizer/venues/quotations/${q.id}/respond`, {
                                method: 'POST', headers: { 'Content-Type': 'application/json' },
                                body: JSON.stringify({ action: 'CONFIRM_AND_PAY', advancePaidAmount: payAmt, paymentMethod: rzp.paymentMethod, razorpayPaymentId: rzp.razorpayPaymentId })
                            });
                            document.getElementById('org-modal').hidden = true;
                            notify('Razorpay advance verified & Venue Booking CONFIRMED!');
                            loadVenuesWorkflow();
                        } catch (err) {
                            if (!err?.cancelled) notify(err.message, 'error');
                        }
                    });
                    document.getElementById('m-va-later').addEventListener('click', async () => {
                        try {
                            await api(`/api/organizer/venues/quotations/${q.id}/respond`, {
                                method: 'POST', headers: { 'Content-Type': 'application/json' },
                                body: JSON.stringify({ action: 'ACCEPT' })
                            });
                            document.getElementById('org-modal').hidden = true;
                            notify('Quotation accepted (Pending Advance). Pay advance in My Venue Bookings to confirm date.');
                            loadVenuesWorkflow();
                        } catch (err) { notify(err.message, 'error'); }
                    });
                    return;
                }
                lockVenueQtnBtns(true);
                try {
                    await api(`/api/organizer/venues/quotations/${q.id}/respond`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ action: 'ACCEPT' }) });
                    notify('Quotation accepted! Confirm booking in My Venue Bookings below.');
                    loadVenuesWorkflow();
                } catch (err) { lockVenueQtnBtns(false); notify(err.message, 'error'); }
            });
            tr.querySelector('.q-rej')?.addEventListener('click', async () => {
                lockVenueQtnBtns(true);
                try {
                    await api(`/api/organizer/venues/quotations/${q.id}/respond`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ action: 'REJECT' }) });
                    loadVenuesWorkflow();
                } catch (err) { lockVenueQtnBtns(false); notify(err.message, 'error'); }
            });
            qBody.appendChild(tr);
        });

        const bBody = document.getElementById('org-ven-bk-tbody');
        bBody.innerHTML = bookings.length ? '' : '<tr><td colspan="7">No venue bookings yet.</td></tr>';
        bookings.forEach((b) => {
            const tr = document.createElement('tr');
            const totalAmt = Number(b.totalAmount || 0);
            const advPaid = Number(b.advancePaid || 0);
            const remBal = Number(b.remainingBalance != null ? b.remainingBalance : Math.max(0, totalAmt - advPaid));
            const paySt = String(b.paymentStatus || 'PENDING').toUpperCase();
            const canPayBal = ['CONFIRMED', 'IN_PROGRESS'].includes(b.status) && remBal > 0;
            const revBtnHtml = b.status === 'COMPLETED'
                ? (b.reviewed
                    ? `<button type="button" class="btn-sm btn-secondary" disabled>Reviewed ✓</button>`
                    : `<button type="button" class="btn-sm btn-primary vb-rev">Review & Rating</button>`)
                : '';
            const actionBtns = b.status === 'PENDING'
                ? `<button type="button" class="btn-sm btn-primary vb-conf">Pay Advance & Confirm</button>`
                : `${canPayBal ? `<button type="button" class="btn-sm btn-primary vb-pay-bal">${paySt === 'BALANCE_REQUESTED' ? `Pay Requested Balance (₹${remBal})` : `Pay Balance (₹${remBal})`}</button>` : ''}
                   ${revBtnHtml}
                   ${!canPayBal && b.status !== 'COMPLETED' ? `<button type="button" class="btn-sm btn-secondary" disabled>${esc(b.status)}</button>` : ''}`;
            tr.innerHTML = `
                <td><strong>${esc(b.bookingCode)}</strong></td><td>${esc(b.eventName || b.eventType)}</td><td>${esc(b.venueName)}</td>
                <td>${esc(b.eventDate)}</td><td>₹${totalAmt}${advPaid > 0 && paySt !== 'PENDING' ? `<br><small style="color:#059669;">Paid ₹${advPaid}</small>` : ''}<br><small>${esc(paySt)}</small></td><td><span class="pill">${esc(b.status)}</span></td>
                <td class="btn-row">${actionBtns}</td>
            `;
            tr.querySelector('.vb-conf')?.addEventListener('click', () => {
                const defaultAdv = Number(b.advanceAmount || 0) > 0 ? Number(b.advanceAmount) : totalAmt;
                openModal(`Pay Advance & Confirm (${esc(b.bookingCode)})`, `
                    <form id="vb-adv-form" class="form-grid">
                        <p style="grid-column:1/-1;margin:0;color:#475569;font-size:0.86rem;">Venue: <strong>${esc(b.venueName)}</strong> • Total: <strong>₹${totalAmt}</strong></p>
                        <div class="field-group"><label for="m-vba-amt">Advance Amount (₹) *</label><input type="number" id="m-vba-amt" min="1" max="${totalAmt || defaultAdv}" value="${defaultAdv}" required></div>
                        <div class="field-group"><label for="m-vba-mth">Payment Method (via Razorpay)</label><select id="m-vba-mth"><option value="RAZORPAY">Razorpay (UPI / Card / NetBanking)</option><option value="UPI">Razorpay UPI</option><option value="CARD">Razorpay Card</option><option value="NET_BANKING">Razorpay Net Banking</option></select></div>
                        <div style="grid-column:1/-1;"><button type="submit" class="btn-sm btn-primary">Pay Advance via Razorpay &amp; Confirm</button></div>
                    </form>
                `);
                document.getElementById('vb-adv-form').addEventListener('submit', async (evSub) => {
                    evSub.preventDefault();
                    const payAmt = Number(document.getElementById('m-vba-amt').value || 0);
                    const payMth = document.getElementById('m-vba-mth').value || 'RAZORPAY';
                    const subBtn = evSub.currentTarget.querySelector('button[type="submit"]');
                    try {
                        const rzp = await checkoutViaRazorpay({
                            amount: payAmt,
                            paymentMethod: payMth,
                            receipt: `vb_adv_${b.id}`,
                            description: `Venue Advance: ${b.venueName} (${b.bookingCode})`,
                            metadata: { moduleType: 'VENUE_BOOKING_ADVANCE', bookingId: b.id, bookingCode: b.bookingCode },
                            buttonEl: subBtn
                        });
                        await api(`/api/organizer/venues/bookings/${b.id}/confirm`, {
                            method: 'POST', headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ advancePaidAmount: payAmt, paymentMethod: rzp.paymentMethod, razorpayPaymentId: rzp.razorpayPaymentId })
                        });
                        document.getElementById('org-modal').hidden = true;
                        notify(`Razorpay advance verified! Booking ${b.bookingCode} CONFIRMED.`);
                        loadVenuesWorkflow();
                    } catch (err) {
                        if (!err?.cancelled) notify(err.message, 'error');
                    }
                });
            });
            tr.querySelector('.vb-pay-bal')?.addEventListener('click', () => {
                openModal(`Pay Balance (${esc(b.bookingCode)})`, `
                    <form id="vb-bal-form" class="form-grid">
                        <p style="grid-column:1/-1;margin:0;color:#475569;font-size:0.86rem;">Venue: <strong>${esc(b.venueName)}</strong> • Remaining Balance: <strong>₹${remBal}</strong><br><em>Paying full balance via Razorpay will mark this booking COMPLETED.</em></p>
                        <div class="field-group"><label for="m-vbb-amt">Amount (₹) *</label><input type="number" id="m-vbb-amt" min="1" max="${remBal}" value="${remBal}" required></div>
                        <div class="field-group"><label for="m-vbb-mth">Payment Method (via Razorpay)</label><select id="m-vbb-mth"><option value="RAZORPAY">Razorpay (UPI / Card / NetBanking)</option><option value="UPI">Razorpay UPI</option><option value="CARD">Razorpay Card</option><option value="NET_BANKING">Razorpay Net Banking</option></select></div>
                        <div style="grid-column:1/-1;"><button type="submit" class="btn-sm btn-primary">Pay Balance via Razorpay &amp; Complete</button></div>
                    </form>
                `);
                document.getElementById('vb-bal-form').addEventListener('submit', async (evSub) => {
                    evSub.preventDefault();
                    const payAmt = Number(document.getElementById('m-vbb-amt').value || remBal);
                    const payMth = document.getElementById('m-vbb-mth').value || 'RAZORPAY';
                    const subBtn = evSub.currentTarget.querySelector('button[type="submit"]');
                    try {
                        const rzp = await checkoutViaRazorpay({
                            amount: payAmt,
                            paymentMethod: payMth,
                            receipt: `vb_bal_${b.id}`,
                            description: `Venue Balance: ${b.venueName} (${b.bookingCode})`,
                            metadata: { moduleType: 'VENUE_BOOKING_BALANCE', bookingId: b.id, bookingCode: b.bookingCode },
                            buttonEl: subBtn
                        });
                        await api(`/api/organizer/venues/bookings/${b.id}/pay-balance`, {
                            method: 'POST', headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ amount: payAmt, paymentMethod: rzp.paymentMethod, razorpayPaymentId: rzp.razorpayPaymentId })
                        });
                        document.getElementById('org-modal').hidden = true;
                        notify(`Razorpay balance verified for ${b.bookingCode}!`);
                        loadVenuesWorkflow();
                    } catch (err) {
                        if (!err?.cancelled) notify(err.message, 'error');
                    }
                });
            });
            tr.querySelector('.vb-rev')?.addEventListener('click', (revEv) => {
                const revBtn = revEv.currentTarget;
                openModal(`Review ${esc(b.venueName)}`, `
                    <form id="vb-rev-form" class="form-grid">
                        <div class="field-group" style="grid-column:1/-1;"><label>Rating (1-5 Stars)</label>${window.__ewStarPickerHtml('m-vrv-r', 5)}</div>
                        <div class="field-group" style="grid-column:1/-1;"><label for="m-vrv-t">Title *</label><input type="text" id="m-vrv-t" required placeholder="Great venue & hospitality"></div>
                        <div class="field-group" style="grid-column:1/-1;"><label for="m-vrv-d">Review</label><textarea id="m-vrv-d" rows="3"></textarea></div>
                        <div style="grid-column:1/-1;"><button type="submit" class="btn-sm btn-primary">Submit Review</button></div>
                    </form>
                `);
                window.__ewWireStarPicker('m-vrv-r');
                document.getElementById('vb-rev-form').addEventListener('submit', async (evSub) => {
                    evSub.preventDefault();
                    const subBtn = evSub.currentTarget.querySelector('button[type="submit"]');
                    if (subBtn) { subBtn.disabled = true; subBtn.textContent = 'Submitting...'; }
                    try {
                        await api(`/api/organizer/venues/bookings/${b.id}/review`, {
                            method: 'POST', headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ rating: Number(document.getElementById('m-vrv-r').value), title: document.getElementById('m-vrv-t').value, description: document.getElementById('m-vrv-d').value })
                        });
                        revBtn.disabled = true;
                        revBtn.className = 'btn-sm btn-secondary';
                        revBtn.textContent = 'Reviewed ✓';
                        document.getElementById('org-modal').hidden = true;
                        notify('Venue review submitted! It is now visible on Vendor Dashboard.');
                        loadVenuesWorkflow();
                    } catch (err) {
                        if (subBtn) { subBtn.disabled = false; subBtn.textContent = 'Submit Review'; }
                        notify(err.message, 'error');
                    }
                });
            });
            bBody.appendChild(tr);
        });
    }
    document.getElementById('vs-btn')?.addEventListener('click', loadVenuesWorkflow);
    document.getElementById('vs-clear')?.addEventListener('click', () => { ['vs-city', 'vs-type', 'vs-cat', 'vs-cap', 'vs-max'].forEach((id) => { document.getElementById(id).value = ''; }); loadVenuesWorkflow(); });

    // 10. WISHLIST
    async function loadWishlist() {
        const items = await api('/api/platform/wishlist');
        const el = document.getElementById('org-wishlist-list');
        el.innerHTML = '';
        if (!items.length) { el.innerHTML = '<p class="brand-subtitle">Wishlist is empty.</p>'; return; }
        items.forEach((w) => {
            const c = document.createElement('article');
            c.className = 'studio-work-card';
            c.innerHTML = `<span class="module-tag">${esc(w.itemType)}</span><h3>${esc(w.title)}</h3><p>${esc(w.subtitle || '')}</p><button type="button" class="btn-sm btn-danger w-del">Remove</button>`;
            c.querySelector('.w-del').addEventListener('click', async () => { await api(`/api/platform/wishlist/${w.id}`, { method: 'DELETE' }); loadWishlist(); });
            el.appendChild(c);
        });
    }

    // 11. TEAM BUILDER
    async function loadTeamBuilder() {
        await refreshEventsCache();
        const sub = await api('/api/organizer/subscription');
        document.getElementById('tb-gate-msg').textContent = sub.limits?.allowTeamBuilder ? 'Event Team Builder unlocked!' : 'Upgrade to Premium (₹799) or Pro (₹1,999) to use Event Team Builder.';
        const evId = document.getElementById('tb-event').value;
        const tbody = document.getElementById('tb-tbody');
        if (!evId) { tbody.innerHTML = '<tr><td colspan="6">Create an event first.</td></tr>'; return; }
        const rows = await api(`/api/organizer/team/${evId}`);
        tbody.innerHTML = rows.length ? '' : '<tr><td colspan="6">No team members added to this event.</td></tr>';
        rows.forEach((m) => {
            const tr = document.createElement('tr');
            tr.innerHTML = `<td>${esc(m.memberType)}</td><td><strong>${esc(m.memberName)}</strong></td><td>${esc(m.assignedRole)}</td><td>₹${m.charges}</td><td>${esc(m.bookingStatus)}</td><td><button type="button" class="btn-sm btn-danger tb-del">Remove</button></td>`;
            tr.querySelector('.tb-del').addEventListener('click', async () => { await api(`/api/organizer/team/member/${m.id}`, { method: 'DELETE' }); loadTeamBuilder(); });
            tbody.appendChild(tr);
        });

        const agrBody = document.getElementById('org-agr-tbody');
        if (agrBody) {
            try {
                const agrs = await api('/api/organizer/vendor-agreements');
                agrBody.innerHTML = agrs.length ? '' : '<tr><td colspan="7">No vendor service agreements generated yet.</td></tr>';
                agrs.forEach((a) => {
                    const tr = document.createElement('tr');
                    tr.innerHTML = `
                        <td><strong>${esc(a.agreementCode)}</strong><br><small>${esc(a.title)}</small></td>
                        <td>${esc(a.bookingCode)}</td>
                        <td>${esc(a.vendorName)}</td>
                        <td>${a.vendorSigned ? 'Signed ✓' : 'Pending'}</td>
                        <td>${a.clientSigned ? 'Signed ✓' : 'Pending'}</td>
                        <td><span class="pill">${esc(a.status)}</span></td>
                        <td class="btn-row">
                            ${!a.clientSigned ? `<button type="button" class="btn-sm btn-primary agr-sign">E-Sign Agreement</button>` : ''}
                            <a href="${esc(a.pdfUrl)}" target="_blank" class="btn-sm btn-secondary">PDF</a>
                        </td>`;
                    tr.querySelector('.agr-sign')?.addEventListener('click', async () => {
                        try {
                            await api(`/api/organizer/vendor-agreements/${a.id}/sign`, { method: 'POST' });
                            notify(`Agreement ${a.agreementCode} signed!`);
                            loadPayments();
                        } catch (err) { notify(err.message, 'error'); }
                    });
                    agrBody.appendChild(tr);
                });
            } catch (_) {
                agrBody.innerHTML = '<tr><td colspan="7">Unable to load agreements right now.</td></tr>';
            }
        }
    }
    document.getElementById('tb-event')?.addEventListener('change', loadTeamBuilder);
    document.getElementById('tb-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            await api(`/api/organizer/team/${document.getElementById('tb-event').value}`, {
                method: 'POST', headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ memberType: document.getElementById('tb-type').value, memberName: document.getElementById('tb-name').value, assignedRole: document.getElementById('tb-role').value, charges: Number(document.getElementById('tb-charges').value || 0) })
            });
            notify('Team member added.');
            document.getElementById('tb-form').reset();
            loadTeamBuilder();
        } catch (err) { notify(err.message, 'error'); }
    });

    // 12. BUDGET
    async function loadBudgetView() {
        await refreshEventsCache();
        const evId = document.getElementById('bg-event').value;
        if (!evId) return;
        const d = await api(`/api/organizer/budget/${evId}`);
        document.getElementById('bg-total').textContent = `₹${Number(d.eventBudget || 0).toLocaleString('en-IN')}`;
        document.getElementById('bg-est').textContent = `₹${Number(d.totalEstimated || 0).toLocaleString('en-IN')}`;
        document.getElementById('bg-act').textContent = `₹${Number(d.totalActual || 0).toLocaleString('en-IN')}`;
        document.getElementById('bg-rem').textContent = `₹${Number(d.remainingBudget || 0).toLocaleString('en-IN')}`;
        const tbody = document.getElementById('bg-tbody');
        tbody.innerHTML = d.expenses.length ? '' : '<tr><td colspan="5">No expenses recorded yet.</td></tr>';
        d.expenses.forEach((x) => {
            const tr = document.createElement('tr');
            tr.innerHTML = `<td>${esc(x.category)}</td><td>${esc(x.title)}</td><td>₹${x.estimatedAmount}</td><td>₹${x.actualAmount}</td><td><button type="button" class="btn-sm btn-danger bg-del">Delete</button></td>`;
            tr.querySelector('.bg-del').addEventListener('click', async () => { await api(`/api/organizer/budget/expense/${x.id}`, { method: 'DELETE' }); loadBudgetView(); });
            tbody.appendChild(tr);
        });

        const agrBody = document.getElementById('org-agr-tbody');
        if (agrBody) {
            try {
                const agrs = await api('/api/organizer/vendor-agreements');
                agrBody.innerHTML = agrs.length ? '' : '<tr><td colspan="7">No vendor service agreements generated yet.</td></tr>';
                agrs.forEach((a) => {
                    const tr = document.createElement('tr');
                    tr.innerHTML = `
                        <td><strong>${esc(a.agreementCode)}</strong><br><small>${esc(a.title)}</small></td>
                        <td>${esc(a.bookingCode)}</td>
                        <td>${esc(a.vendorName)}</td>
                        <td>${a.vendorSigned ? 'Signed ✓' : 'Pending'}</td>
                        <td>${a.clientSigned ? 'Signed ✓' : 'Pending'}</td>
                        <td><span class="pill">${esc(a.status)}</span></td>
                        <td class="btn-row">
                            ${!a.clientSigned ? `<button type="button" class="btn-sm btn-primary agr-sign">E-Sign Agreement</button>` : ''}
                            <a href="${esc(a.pdfUrl)}" target="_blank" class="btn-sm btn-secondary">PDF</a>
                        </td>`;
                    tr.querySelector('.agr-sign')?.addEventListener('click', async () => {
                        try {
                            await api(`/api/organizer/vendor-agreements/${a.id}/sign`, { method: 'POST' });
                            notify(`Agreement ${a.agreementCode} signed!`);
                            loadPayments();
                        } catch (err) { notify(err.message, 'error'); }
                    });
                    agrBody.appendChild(tr);
                });
            } catch (_) {
                agrBody.innerHTML = '<tr><td colspan="7">Unable to load agreements right now.</td></tr>';
            }
        }
    }
    document.getElementById('bg-event')?.addEventListener('change', loadBudgetView);
    document.getElementById('bg-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            await api(`/api/organizer/budget/${document.getElementById('bg-event').value}`, {
                method: 'POST', headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ category: document.getElementById('bg-cat').value, title: document.getElementById('bg-title').value, estimatedAmount: Number(document.getElementById('bg-est-in').value), actualAmount: Number(document.getElementById('bg-act-in').value) })
            });
            document.getElementById('bg-form').reset();
            loadBudgetView();
        } catch (err) { notify(err.message, 'error'); }
    });

    // 14, 15, 17, 18. REVIEWS, PAYMENTS, REPORTS, SETTINGS
    async function loadReviews() {
        const rows = await api('/api/organizer/reviews');
        document.getElementById('rv-list').innerHTML = rows.length ? rows.map((r) => `<p><strong>${esc(r.title)}</strong> (${r.rating}/5) — ${esc(r.description)}</p>`).join('') : '<p class="brand-subtitle">No reviews submitted yet.</p>';
    }
    document.getElementById('rv-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            await api('/api/organizer/reviews', {
                method: 'POST', headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ targetType: document.getElementById('rv-type').value, targetId: Number(document.getElementById('rv-target').value), bookingId: Number(document.getElementById('rv-booking').value), rating: Number(document.getElementById('rv-rating').value), title: document.getElementById('rv-title').value, description: document.getElementById('rv-desc').value })
            });
            notify('Review submitted.');
            document.getElementById('rv-form').reset();
            loadReviews();
        } catch (err) { notify(err.message, 'error'); }
    });

    function fmtPayDateTime(raw) {
        if (!raw) return '';
        const d = new Date(String(raw));
        if (Number.isNaN(d.getTime())) return String(raw);
        const datePart = d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
        const hasTime = /T\d{2}:\d{2}/.test(String(raw));
        if (!hasTime) return datePart;
        const timePart = d.toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit', hour12: true });
        return `${datePart}, ${timePart}`;
    }

    function openOrganizerPayModal(p) {
        const total = Number(p.bookingAmount || 0);
        const alreadyPaid = Number(p.paidAmount || 0);
        const remaining = Number(p.remainingBalance != null ? p.remainingBalance : Math.max(0, total - alreadyPaid));
        const suggestedAdv = Number(p.advanceAmount || 0) > 0 && alreadyPaid === 0
            ? Math.min(remaining, Number(p.advanceAmount))
            : Math.max(1, Math.round(remaining * 0.3));

        openModal('Make Payment — ' + (p.payeeName || p.bookingReference), `
            <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:12px 14px;margin-bottom:14px;">
                <div style="font-size:0.78rem;color:#64748b;font-weight:700;">${esc(p.bookingReference)} • ${esc(p.eventName || 'Event')}</div>
                <div style="font-size:1rem;font-weight:700;color:#0f172a;margin-top:2px;">${esc(p.payeeName || 'Payee')}</div>
                <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:8px;margin-top:10px;font-size:0.82rem;">
                    <div><span style="color:#64748b;">Total</span><br><strong>₹${total.toLocaleString('en-IN')}</strong></div>
                    <div><span style="color:#64748b;">Paid</span><br><strong style="color:#0d7f44;">₹${alreadyPaid.toLocaleString('en-IN')}</strong></div>
                    <div><span style="color:#64748b;">Remaining</span><br><strong style="color:#b45309;">₹${remaining.toLocaleString('en-IN')}</strong></div>
                </div>
            </div>
            <form id="org-pay-modal-form" class="form-grid">
                <div class="field-group full">
                    <label for="opm-type">Payment Type *</label>
                    <select id="opm-type" required>
                        <option value="FULL">${alreadyPaid > 0 ? `Pay Remaining Balance (₹${remaining.toLocaleString('en-IN')})` : `Full Payment (Settle ₹${remaining.toLocaleString('en-IN')})`}</option>
                        ${alreadyPaid === 0 ? '<option value="ADVANCE">Advance Payment (Upfront / Booking Advance)</option>' : ''}
                        <option value="PARTIAL">Partial / Milestone Payment</option>
                    </select>
                </div>
                <div class="field-group">
                    <label for="opm-amount">Amount to Pay Now (₹) *</label>
                    <input type="number" id="opm-amount" min="1" max="${remaining}" step="0.01" required value="${remaining}">
                </div>
                <div class="field-group">
                    <label for="opm-mode">Payment Method *</label>
                    <select id="opm-mode" required>
                        <option value="RAZORPAY">Online via Razorpay</option>
                        <option value="UPI">Manual Record — UPI</option>
                        <option value="BANK_TRANSFER">Manual Record — Bank Transfer</option>
                        <option value="CASH">Manual Record — Cash</option>
                    </select>
                </div>
                <div class="field-group full">
                    <label for="opm-notes">Notes / Reference</label>
                    <input type="text" id="opm-notes" placeholder="e.g. 30% booking advance, final settlement, UTR...">
                </div>
                <div style="grid-column:1/-1;background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:10px 12px;font-size:12.5px;display:grid;gap:4px;">
                    <div style="display:flex;justify-content:space-between;"><span>Base Fee:</span><strong id="opm-gst-base">₹${remaining.toLocaleString('en-IN')}</strong></div>
                    <div style="display:flex;justify-content:space-between;"><span>GST (18% on Total ₹${total.toLocaleString('en-IN')}):</span><strong id="opm-gst-tax">${alreadyPaid > 0 ? '₹0 (Already Paid)' : `₹${Number((total * 0.18).toFixed(2)).toLocaleString('en-IN')}`}</strong></div>
                    <div style="display:flex;justify-content:space-between;border-top:1px solid #e2e8f0;padding-top:4px;font-size:13.5px;color:#be123c;"><span>Total Payable (incl. GST):</span><strong id="opm-gst-total">₹${Number((remaining + (alreadyPaid > 0 ? 0 : total * 0.18)).toFixed(2)).toLocaleString('en-IN')}</strong></div>
                </div>
                <div id="opm-nonref-warn" style="grid-column:1/-1;background:#fffbeb;border:1px solid #f59e0b;color:#92400e;border-radius:10px;padding:10px 12px;font-size:12.5px;font-weight:600;line-height:1.45;" hidden>
                    ⚠️ <strong>Non-Refundable Warning:</strong> If this event is cancelled, the advance or partial payment will <strong>not</strong> be returned/refunded.
                </div>
                <div id="opm-err" class="status-banner error full" hidden></div>
                <div class="btn-row full" style="display:flex;justify-content:flex-end;gap:8px;">
                    <button type="button" class="btn-sm btn-secondary" id="opm-cancel">Cancel</button>
                    <button type="submit" class="btn-sm btn-primary" id="opm-submit">Proceed to Pay →</button>
                </div>
            </form>
        `);

        const typeSel = document.getElementById('opm-type');
        const amtInput = document.getElementById('opm-amount');
        const notesInput = document.getElementById('opm-notes');
        const errEl = document.getElementById('opm-err');

        const updateOpmGst = () => {
            const base = Math.max(0, Number(amtInput?.value || 0));
            const gst = alreadyPaid > 0 ? 0 : Number((total * 0.18).toFixed(2));
            const tot = Number((base + gst).toFixed(2));
            const bEl = document.getElementById('opm-gst-base');
            const tEl = document.getElementById('opm-gst-tax');
            const totEl = document.getElementById('opm-gst-total');
            if (bEl) bEl.textContent = `₹${base.toLocaleString('en-IN')}`;
            if (tEl) tEl.textContent = alreadyPaid > 0 ? '₹0 (Already Paid)' : `₹${gst.toLocaleString('en-IN')}`;
            if (totEl) totEl.textContent = `₹${tot.toLocaleString('en-IN')}`;
        };

        const warnEl = document.getElementById('opm-nonref-warn');
        const toggleNonRefWarn = () => {
            if (!warnEl) return;
            const t = typeSel?.value || 'FULL';
            warnEl.hidden = (t !== 'ADVANCE' && t !== 'PARTIAL');
        };
        toggleNonRefWarn();

        typeSel?.addEventListener('change', () => {
            if (!amtInput) return;
            if (typeSel.value === 'FULL') {
                amtInput.value = String(remaining);
                if (notesInput && !notesInput.value) notesInput.placeholder = 'Full & final settlement';
            } else if (typeSel.value === 'ADVANCE') {
                amtInput.value = String(suggestedAdv);
                if (notesInput && !notesInput.value) notesInput.placeholder = 'Advance booking payment';
            } else {
                amtInput.value = String(Math.max(1, Math.round(remaining / 2)));
                if (notesInput && !notesInput.value) notesInput.placeholder = 'Partial / milestone installment';
            }
            toggleNonRefWarn();
            updateOpmGst();
        });
        amtInput?.addEventListener('input', updateOpmGst);

        document.getElementById('opm-cancel')?.addEventListener('click', () => {
            document.getElementById('org-modal').hidden = true;
        });

        document.getElementById('org-pay-modal-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            errEl.hidden = true;
            const payType = typeSel?.value || 'FULL';
            const payAmt = Number(amtInput?.value || 0);
            const payMode = document.getElementById('opm-mode')?.value || 'RAZORPAY';
            const payNotes = (notesInput?.value || '').trim();
            const submitBtn = document.getElementById('opm-submit');

            if (!Number.isFinite(payAmt) || payAmt <= 0 || payAmt > remaining) {
                errEl.textContent = `Enter a valid amount between ₹1 and ₹${remaining.toLocaleString('en-IN')}.`;
                errEl.hidden = false;
                return;
            }

            if (payMode === 'RAZORPAY') {
                try {
                    if (!window.EWRazorpay) {
                        throw new Error('Razorpay Checkout utility is not loaded.');
                    }
                    const gstTax = alreadyPaid > 0 ? 0 : Number((total * 0.18).toFixed(2));
                    const gstTotal = Number((payAmt + gstTax).toFixed(2));
                    document.getElementById('org-modal').hidden = true;
                    await window.EWRazorpay.checkout({
                        amount: gstTotal,
                        currency: 'INR',
                        receipt: `org_pay_${p.id}`,
                        description: `${payType === 'ADVANCE' ? 'Advance' : (payType === 'PARTIAL' ? 'Partial' : 'Full')} Payout${gstTax > 0 ? ' (incl. 18% GST)' : ''}: ${p.payeeName} (${p.bookingReference})`,
                        buttonEl: submitBtn,
                        metadata: {
                            moduleType: 'ORGANIZER_PAYMENT',
                            paymentRecordId: p.id,
                            bookingReference: p.bookingReference,
                            paymentType: payType,
                            baseAmount: payAmt,
                            gstAmount: gstTax
                        }
                    });
                    notify('Razorpay payment verified and ledger updated.');
                    window.dispatchEvent(new CustomEvent('ew:organizer-payment-updated'));
                    await Promise.all([loadPayments(), loadOverview()]);
                } catch (err) {
                    document.getElementById('org-modal').hidden = false;
                    if (err && err.cancelled) return;
                    errEl.textContent = err.message || 'Razorpay payment failed.';
                    errEl.hidden = false;
                }
            } else {
                if (submitBtn) submitBtn.disabled = true;
                try {
                    const newTotalPaid = Math.min(total || (alreadyPaid + payAmt), alreadyPaid + payAmt);
                    const newRem = Math.max(0, total - newTotalPaid);
                    const computedStatus = newRem === 0 ? 'PAID' : (payType === 'ADVANCE' ? 'ADVANCE_PAID' : 'PARTIALLY_PAID');
                    await api('/api/organizer/payments', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({
                            id: p.id,
                            bookingAmount: total,
                            advanceAmount: payType === 'ADVANCE' && Number(p.advanceAmount || 0) === 0 ? payAmt : Number(p.advanceAmount || 0),
                            paidAmount: newTotalPaid,
                            paymentType: payType,
                            paymentStatus: computedStatus,
                            paymentMode: payMode,
                            notes: payNotes || `${payType} payment via ${payMode}`
                        })
                    });
                    document.getElementById('org-modal').hidden = true;
                    notify(`${payType === 'ADVANCE' ? 'Advance' : (payType === 'PARTIAL' ? 'Partial' : 'Full')} payment recorded (${computedStatus}).`);
                    window.dispatchEvent(new CustomEvent('ew:organizer-payment-updated'));
                    await Promise.all([loadPayments(), loadOverview()]);
                } catch (err) {
                    if (submitBtn) submitBtn.disabled = false;
                    errEl.textContent = err.message || 'Could not record payment.';
                    errEl.hidden = false;
                }
            }
        });
    }

    async function loadPayments() {
        const rows = await api('/api/organizer/payments');
        const tbody = document.getElementById('pay-tbody');
        tbody.innerHTML = rows.length ? '' : '<tr><td colspan="9">No payment records yet.</td></tr>';
        rows.forEach((p) => {
            const tr = document.createElement('tr');
            const due = Number(p.remainingBalance != null ? p.remainingBalance : p.bookingAmount || 0);
            const totalPay = due > 0 ? due : Number(p.bookingAmount || 0);
            const dtFormatted = fmtPayDateTime(p.paymentDateTime || p.updatedAt || p.createdAt);
            const dtParts = dtFormatted ? dtFormatted.split(',') : [];
            const dtHtml = dtFormatted
                ? `<div style="white-space:nowrap;"><strong>${esc(dtParts[0].trim())}</strong>${dtParts[1] ? `<br><small style="color:#64748b;">${esc(dtParts[1].trim())}</small>` : ''}</div>`
                : '<span style="color:#94a3b8;">—</span>';
            const st = String(p.paymentStatus || 'PENDING').toUpperCase();
            const stLabel = st === 'ADVANCE_PAID' ? 'ADVANCE PAYMENT' : st.replace(/_/g, ' ');
            const pillStyle = st === 'PAID'
                ? 'background:#dcfce7;color:#166534;border-color:#86efac;'
                : (st === 'ADVANCE_PAID' || st === 'PARTIALLY_PAID'
                    ? 'background:#dbeafe;color:#1d4ed8;border-color:#93c5fd;'
                    : '');
            const paidSoFar = Number(p.paidAmount || 0);
            const payBtnLabel = paidSoFar > 0 && totalPay > 0
                ? `Pay Remaining (₹${totalPay.toLocaleString('en-IN')})`
                : 'Pay (Advance / Full)';
            tr.innerHTML = `<td><strong>${esc(p.bookingReference)}</strong></td><td>${esc(p.eventName)}</td><td>${esc(p.payeeName)}</td><td>₹${p.bookingAmount}</td><td>₹${p.paidAmount}</td><td>₹${p.remainingBalance}</td><td><span class="pill" style="${pillStyle}">${esc(stLabel)}</span></td><td>${dtHtml}</td><td style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">${totalPay > 0 && st !== 'PAID' ? `<button type="button" class="btn-sm btn-primary pay-rec">${esc(payBtnLabel)}</button>` : `<span class="pill" style="background:#dcfce7;color:#166534;border-color:#86efac;">Settled${p.paymentMode && p.paymentMode !== 'MANUAL_RECORD' ? ' (' + esc(p.paymentMode) + ')' : ''}</span>`}${paidSoFar > 0 ? `<button type="button" class="btn-sm btn-secondary dl-ev-inv">⬇ Invoice</button>` : ''}</td>`;
            const payBtn = tr.querySelector('.pay-rec');
            if (payBtn) {
                payBtn.addEventListener('click', () => openOrganizerPayModal(p));
            }
            const invBtn = tr.querySelector('.dl-ev-inv');
            if (invBtn) {
                invBtn.addEventListener('click', () => {
                    if (!window.EWInvoicePdf) return;
                    const evSub = Number(p.paidAmount || p.bookingAmount || 0);
                    const evGst = Number((evSub * 0.18).toFixed(2));
                    window.EWInvoicePdf.download({
                        invoiceNumber: p.bookingReference || `INV-EV-${p.id}`,
                        title: `${p.eventName || 'Event'} — ${p.payeeName || 'Payee'}`,
                        billingCycle: p.paymentMode || 'EVENT_PAYMENT',
                        subtotal: evSub,
                        gstAmount: evGst,
                        amountPaid: evSub,
                        totalPaid: Number((evSub + evGst).toFixed(2)),
                        status: p.paymentStatus || 'PAID',
                        paymentReference: p.razorpayPaymentId || p.bookingReference || '',
                        createdAt: p.paymentDateTime || p.updatedAt || p.createdAt || new Date().toISOString().slice(0, 10),
                        customerName: p.payeeName || 'Event Payee'
                    });
                });
            }
            tbody.appendChild(tr);
        });

        const agrBody = document.getElementById('org-agr-tbody');
        if (agrBody) {
            try {
                const agrs = await api('/api/organizer/vendor-agreements');
                agrBody.innerHTML = agrs.length ? '' : '<tr><td colspan="7">No vendor service agreements generated yet.</td></tr>';
                agrs.forEach((a) => {
                    const tr = document.createElement('tr');
                    tr.innerHTML = `
                        <td><strong>${esc(a.agreementCode)}</strong><br><small>${esc(a.title)}</small></td>
                        <td>${esc(a.bookingCode)}</td>
                        <td>${esc(a.vendorName)}</td>
                        <td>${a.vendorSigned ? 'Signed ✓' : 'Pending'}</td>
                        <td>${a.clientSigned ? 'Signed ✓' : 'Pending'}</td>
                        <td><span class="pill">${esc(a.status)}</span></td>
                        <td class="btn-row">
                            ${!a.clientSigned ? `<button type="button" class="btn-sm btn-primary agr-sign">E-Sign Agreement</button>` : ''}
                            <a href="${esc(a.pdfUrl)}" target="_blank" class="btn-sm btn-secondary">PDF</a>
                        </td>`;
                    tr.querySelector('.agr-sign')?.addEventListener('click', async () => {
                        try {
                            await api(`/api/organizer/vendor-agreements/${a.id}/sign`, { method: 'POST' });
                            notify(`Agreement ${a.agreementCode} signed!`);
                            loadPayments();
                        } catch (err) { notify(err.message, 'error'); }
                    });
                    agrBody.appendChild(tr);
                });
            } catch (_) {
                agrBody.innerHTML = '<tr><td colspan="7">Unable to load agreements right now.</td></tr>';
            }
        }
    }

    async function loadReports() {
        const r = await api('/api/organizer/reports');
        document.getElementById('reports-grid').innerHTML = `
            <div class="kpi-card"><span>Total Events</span><strong>${r.totalEvents}</strong></div>
            <div class="kpi-card"><span>Upcoming</span><strong>${r.upcomingEvents}</strong></div>
            <div class="kpi-card"><span>Completed</span><strong>${r.completedEvents}</strong></div>
            <div class="kpi-card"><span>Cancelled</span><strong>${r.cancelledEvents}</strong></div>
            <div class="kpi-card"><span>Total Budget</span><strong>₹${Number(r.totalBudget || 0).toLocaleString('en-IN')}</strong></div>
            <div class="kpi-card"><span>Actual Cost</span><strong>₹${Number(r.totalActualCost || 0).toLocaleString('en-IN')}</strong></div>
            <div class="kpi-card"><span>Venue Bookings</span><strong>${r.venueBookingsCount}</strong></div>
            <div class="kpi-card"><span>Prof Bookings</span><strong>${r.professionalBookingsCount}</strong></div>
        `;
    }

    async function loadSettings() {
        const [team, sub, notifs] = await Promise.all([api('/api/organizer/team-accounts'), api('/api/organizer/subscription'), api('/api/organizer/notifications')]);
        document.getElementById('org-tm-limit').textContent = `Used: ${team.length} / ${sub.limits?.maxTeamAccounts || 1}`;
        document.getElementById('org-tm-list').innerHTML = team.map((t) => `<p><strong>${esc(t.fullName)}</strong> (${esc(t.email)}) — ${esc(t.role)}</p>`).join('') || '<p class="brand-subtitle">No team members added.</p>';
        document.getElementById('org-notif-list').innerHTML = notifs.map((n) => `<p><strong>${esc(n.title)}</strong>: ${esc(n.message)}</p>`).join('') || '<p class="brand-subtitle">No notifications.</p>';
    }
    document.getElementById('org-tm-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            await api('/api/organizer/team-accounts', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ fullName: document.getElementById('otm-name').value, email: document.getElementById('otm-email').value, role: document.getElementById('otm-role').value }) });
            notify('Team account added.');
            document.getElementById('org-tm-form').reset();
            loadSettings();
        } catch (err) { notify(err.message, 'error'); }
    });

    // 9B. SERVICE VENDORS DISCOVERY, ENQUIRIES, QUOTATIONS & BOOKINGS
    async function openServiceChatModal(booking) {
        const renderMessages = async () => {
            const msgs = await api(`/api/organizer/service-vendors/bookings/${booking.id}/messages`);
            openModal(`Messages — ${booking.bookingCode} (${booking.vendorName})`, `
                <div style="max-height:260px;overflow-y:auto;border:1px solid #e7e2d9;border-radius:10px;padding:0.75rem;margin-bottom:0.75rem;background:#faf8f5;">
                    ${msgs.length ? msgs.map((m) => `<p style="margin:0.35rem 0;"><strong>${esc(m.senderName)}:</strong> ${esc(m.messageText)}</p>`).join('') : '<p class="brand-subtitle">No messages yet. Start the conversation below.</p>'}
                </div>
                <form id="org-sv-chat-form" style="display:flex;gap:0.5rem;">
                    <input type="text" id="org-sv-chat-input" placeholder="Write message to vendor..." required style="flex:1;padding:0.55rem;border:1px solid #d6d3cd;border-radius:8px;">
                    <button type="submit" class="btn-sm btn-primary">Send</button>
                </form>
            `);
            document.getElementById('org-sv-chat-form').addEventListener('submit', async (e) => {
                e.preventDefault();
                await api(`/api/organizer/service-vendors/bookings/${booking.id}/messages`, {
                    method: 'POST', headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ message: document.getElementById('org-sv-chat-input').value })
                });
                renderMessages();
            });
        };
        await renderMessages();
    }

    async function loadServiceVendorsWorkflow() {
        await refreshEventsCache();
        const params = new URLSearchParams();
        const cat = document.getElementById('sv-cat')?.value || '';
        const city = document.getElementById('sv-city')?.value.trim() || '';
        const max = document.getElementById('sv-max')?.value || '';
        const q = document.getElementById('sv-q')?.value.trim() || '';
        if (cat) params.set('category', cat);
        if (city) params.set('city', city);
        if (max) params.set('maxPrice', max);
        if (q) params.set('q', q);

        const [vendors, quotations, bookings] = await Promise.all([
            api(`/api/organizer/service-vendors/search?${params.toString()}`),
            api('/api/organizer/service-vendors/quotations'),
            api('/api/organizer/service-vendors/bookings')
        ]);

        const terminalStatuses = new Set(['CANCELLED', 'REJECTED', 'DECLINED']);
        const grid = document.getElementById('org-sv-grid');
        grid.innerHTML = '';
        if (!vendors.length) grid.innerHTML = '<p class="brand-subtitle">No service vendors match your filters.</p>';
        const today = new Date().toISOString().slice(0, 10);

        vendors.forEach((v) => {
            const activeSvBk = bookings.find((b) => (b.vendorId === v.vendorId || b.vendorName === v.businessName) && !terminalStatuses.has(String(b.status || '').toUpperCase()));
            const svDoneLabel = activeSvBk ? 'Book Another Date' : 'Send Enquiry';
            const card = document.createElement('article');
            card.className = 'studio-work-card';
            const svcList = (v.services || []).slice(0, 3).map((s) => `${esc(s.serviceName)} (₹${Number(s.price || 0).toLocaleString('en-IN')})`).join(' • ') || 'Custom Packages';
            card.innerHTML = `
                ${v.logoUrl ? `<img class="work-card-img" src="${v.logoUrl}" alt="${esc(v.businessName)}">` : ''}
                <span class="module-tag">${esc(v.vendorCategory)}</span>
                <h3>${esc(v.businessName)}</h3>
                <p>${esc(v.areaLocality ? v.areaLocality + ', ' : '')}${esc(v.city || '')} ${v.reviewCount ? `• ★ ${v.avgRating} (${v.reviewCount})` : ''}</p>
                <p><small>${svcList}</small></p>
                <p><strong>Starting ₹${Number(v.startingPrice || 0).toLocaleString('en-IN')}</strong></p>
                <div class="btn-row">
                    <button type="button" class="btn-sm btn-primary sv-enq">${svDoneLabel}</button>
                    <button type="button" class="btn-sm btn-secondary sv-wish">Wishlist</button>
                </div>
            `;
            card.querySelector('.sv-enq').addEventListener('click', () => {
                const evOpts = eventsCache.map((ev) => `<option value="${ev.id}" data-date="${ev.eventDate}" data-city="${esc(ev.city || '')}">${esc(ev.eventName)} (${esc(ev.eventDate)})</option>`).join('');
                const svServices = v.services || [];
                const svcChecklistHtml = svServices.length
                    ? `<div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px;">
                            <span style="font-size:0.8rem;color:#64748b;">Select one or more services for a single combined quotation:</span>
                            <button type="button" id="m-sv-select-all" class="btn-sm btn-secondary" style="padding:3px 8px;font-size:0.74rem;">Select All Package</button>
                       </div>
                       <div id="m-sv-svc-list" style="display:grid;grid-template-columns:repeat(auto-fill,minmax(220px,1fr));gap:6px;max-height:150px;overflow-y:auto;padding:8px;border:1px solid #e2e8f0;border-radius:10px;background:#faf8f5;">
                           ${svServices.map((s) => `<label style="display:flex;align-items:center;gap:8px;font-size:0.82rem;cursor:pointer;background:#fff;padding:6px 8px;border-radius:8px;border:1px solid #e5e7eb;">
                               <input type="checkbox" class="m-sv-svc-chk" value="${s.id}" data-price="${Number(s.price || 0)}" style="accent-color:#e11d48;">
                               <span><strong>${esc(s.serviceName)}</strong><br><small style="color:#64748b;">₹${Number(s.price || 0).toLocaleString('en-IN')}</small></span>
                           </label>`).join('')}
                       </div>`
                    : `<div style="font-size:0.82rem;color:#64748b;padding:8px;border:1px dashed #cbd5e1;border-radius:8px;">Custom Package / General Vendor Enquiry</div>`;
                const defEv = eventsCache[0];
                openModal(`Send Package Enquiry — ${v.businessName}`, `
                    <form id="sv-enq-modal-form" class="form-grid">
                        <div class="field-group"><label for="m-sv-ev">Select Event</label><select id="m-sv-ev">${evOpts || '<option value="">General Event</option>'}</select></div>
                        <div class="field-group"><label for="m-sv-loc">Event Location</label><input type="text" id="m-sv-loc" value="${esc(defEv?.city || v.city || '')}"></div>
                        <div class="field-group" style="grid-column:1/-1;"><label>Select Services / Package Items</label>${svcChecklistHtml}</div>
                        <div id="m-sv-combos-box" style="grid-column:1/-1;"></div>
                        <div class="field-group"><label for="m-sv-date">Start Date *</label><input type="date" id="m-sv-date" min="${today}" value="${defEv?.eventDate || today}" required></div>
                        <div class="field-group"><label for="m-sv-end">End Date (Optional)</label><input type="date" id="m-sv-end" min="${today}"></div>
                        <div class="field-group"><label for="m-sv-qty">Quantity</label><input type="number" id="m-sv-qty" min="1" value="1"></div>
                        <div class="field-group"><label for="m-sv-budget">Expected Package Budget (₹)</label><input type="number" id="m-sv-budget" min="0" value="${v.startingPrice || 25000}"></div>
                        <div class="field-group"><label for="m-sv-coupon">Apply Vendor Coupon Code</label><div style="display:flex;gap:6px;"><input type="text" id="m-sv-coupon" placeholder="e.g. FESTIVAL10"><button type="button" id="m-sv-apply-coupon" class="btn-sm btn-secondary">Apply</button></div><small id="m-sv-coupon-msg" style="color:#059669;"></small></div>
                        <div class="field-group" style="grid-column:1/-1;"><label for="m-sv-req">Requirements / Notes *</label><textarea id="m-sv-req" rows="2" required placeholder="Describe your combined package requirements..."></textarea></div>
                        <div id="org-sv-enq-calendar" style="grid-column:1/-1;"></div>
                        <div style="grid-column:1/-1;display:flex;justify-content:flex-end;gap:8px;">
                            <button type="button" class="btn-sm btn-secondary" onclick="document.getElementById('org-modal').hidden=true;">Cancel</button>
                            <button type="submit" class="btn-sm btn-primary">Submit Package Enquiry</button>
                        </div>
                    </form>
                `);
                const syncPkgBudget = () => {
                    const chks = Array.from(document.querySelectorAll('.m-sv-svc-chk:checked'));
                    if (chks.length) {
                        const sum = chks.reduce((acc, el) => acc + Number(el.dataset.price || 0), 0);
                        const bEl = document.getElementById('m-sv-budget');
                        if (bEl && sum > 0) bEl.value = String(sum);
                    }
                };
                document.querySelectorAll('.m-sv-svc-chk').forEach((chk) => chk.addEventListener('change', syncPkgBudget));
                Promise.all([
                    api(`/api/organizer/service-vendors/${v.vendorId}/combos`).catch(() => []),
                    api(`/api/organizer/service-vendors/${v.vendorId}/offers`).catch(() => ({}))
                ]).then(([combos, offerPreview]) => {
                    const box = document.getElementById('m-sv-combos-box');
                    const cMsg = document.getElementById('m-sv-coupon-msg');
                    if (box && ((combos || []).length || (offerPreview?.availableCoupons || []).length)) {
                        const comboHtml = (combos || []).map((c) => `
                            <button type="button" class="btn-sm btn-secondary m-sv-pick-combo" data-name="${esc(c.packageName)}" data-price="${c.comboPrice}" data-desc="${esc(c.description || '')}" style="margin:2px 4px 2px 0;">
                                🎁 ${esc(c.packageName)} — ₹${Number(c.comboPrice).toLocaleString('en-IN')}${c.discountPercent > 0 ? ` (${c.discountPercent}% OFF)` : ''}
                            </button>`).join('');
                        const coupHtml = (offerPreview?.availableCoupons || []).map((cp) => `<code style="background:#dcfce7;color:#166534;padding:2px 6px;border-radius:4px;margin-right:4px;cursor:pointer;" class="m-sv-quick-coup" data-code="${esc(cp.code)}">${esc(cp.code)} (${cp.discountPercent > 0 ? cp.discountPercent + '% OFF' : '₹' + cp.flatDiscountAmount})</code>`).join('');
                        box.innerHTML = `<div style="background:#faf5ff;border:1px solid #e9d5ff;border-radius:8px;padding:8px 10px;font-size:0.82rem;">
                            ${comboHtml ? `<div style="margin-bottom:4px;"><strong>Available Combos (Click to Select):</strong><br>${comboHtml}</div>` : ''}
                            ${coupHtml ? `<div><strong>Active Coupons:</strong> ${coupHtml}</div>` : ''}
                        </div>`;
                        box.querySelectorAll('.m-sv-pick-combo').forEach((btn) => btn.addEventListener('click', () => {
                            const basePrice = Number(btn.dataset.price || 0);
                            const gstAmt = Number((basePrice * 0.03).toFixed(2));
                            const bEl = document.getElementById('m-sv-budget');
                            const rEl = document.getElementById('m-sv-req');
                            if (bEl) bEl.value = String(basePrice);
                            if (rEl) rEl.value = `Combo Selected: ${btn.dataset.name}. Base ₹${basePrice.toLocaleString('en-IN')} + 3% GST (₹${gstAmt.toLocaleString('en-IN')}). ${btn.dataset.desc}`;
                            notify(`Combo "${btn.dataset.name}" (₹${basePrice.toLocaleString('en-IN')} + 3% GST = ₹${(basePrice + gstAmt).toLocaleString('en-IN')}) applied!`);
                        }));
                        box.querySelectorAll('.m-sv-quick-coup').forEach((el) => el.addEventListener('click', () => {
                            const cInp = document.getElementById('m-sv-coupon');
                            if (cInp) cInp.value = el.dataset.code;
                        }));
                    }
                    document.getElementById('m-sv-apply-coupon')?.addEventListener('click', async () => {
                        const code = (document.getElementById('m-sv-coupon')?.value || '').trim();
                        const base = Number(document.getElementById('m-sv-budget')?.value || 0);
                        const dt = document.getElementById('m-sv-date')?.value || '';
                        try {
                            const res = await api(`/api/organizer/service-vendors/${v.vendorId}/offers?couponCode=${encodeURIComponent(code)}&eventDate=${encodeURIComponent(dt)}&baseAmount=${base}`);
                            if (res.finalAmount != null && document.getElementById('m-sv-budget')) {
                                document.getElementById('m-sv-budget').value = String(res.finalAmount);
                            }
                            if (cMsg) cMsg.textContent = `Coupon ${res.appliedCoupon} applied! Saved ₹${res.couponDiscount}`;
                        } catch (err) {
                            if (cMsg) { cMsg.style.color = '#dc2626'; cMsg.textContent = err.message; }
                        }
                    });
                });
                document.getElementById('m-sv-select-all')?.addEventListener('click', () => {
                    const all = Array.from(document.querySelectorAll('.m-sv-svc-chk'));
                    const anyUnchecked = all.some((c) => !c.checked);
                    all.forEach((c) => { c.checked = anyUnchecked; });
                    syncPkgBudget();
                });
                const svDateEl = document.getElementById('m-sv-date');
                const svEndEl = document.getElementById('m-sv-end');
                document.getElementById('m-sv-ev')?.addEventListener('change', (selEv) => {
                    const opt = selEv.target.selectedOptions?.[0];
                    if (opt?.dataset?.date && svDateEl) {
                        svDateEl.value = opt.dataset.date;
                        svDateEl.dispatchEvent(new Event('change', { bubbles: true }));
                    }
                    if (opt?.dataset?.city) {
                        const locEl = document.getElementById('m-sv-loc');
                        if (locEl) locEl.value = opt.dataset.city;
                    }
                });
                let svCalInstance = null;
                if (window.EWAvailabilityCalendar) {
                    svCalInstance = window.EWAvailabilityCalendar.mount(document.getElementById('org-sv-enq-calendar'), {
                        title: `Vendor Availability Calendar — ${v.businessName}`,
                        subtitle: 'Green = Available (1st click Start, 2nd click End; + Add Date Range to extend) · Red = Booked',
                        startInput: svDateEl,
                        endInput: svEndEl,
                        fetchMonthAvailability: (startIso, endIso) =>
                            api(`/api/organizer/service-vendors/${v.vendorId}/availability?start=${startIso}&end=${endIso}`),
                        onBlockedClick: (iso) => notify(`${iso} is already booked/blocked for ${v.businessName}. Choose a green date.`, 'error')
                    });
                }
                document.getElementById('sv-enq-modal-form').addEventListener('submit', async (e) => {
                    e.preventDefault();
                    const submitBtn = e.target.querySelector('button[type="submit"]');
                    if (submitBtn) { submitBtn.disabled = true; submitBtn.textContent = 'Sending...'; }
                    try {
                        const evSel = document.getElementById('m-sv-ev');
                        const svRanges = svCalInstance?.getRanges ? svCalInstance.getRanges() : [];
                        const selectedSvcIds = Array.from(document.querySelectorAll('.m-sv-svc-chk:checked')).map((c) => Number(c.value)).filter((n) => n > 0);
                        const res = await api(`/api/organizer/service-vendors/${v.vendorId}/enquiries`, {
                            method: 'POST', headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({
                                eventId: evSel.value ? Number(evSel.value) : null,
                                eventName: evSel.value ? evSel.options[evSel.selectedIndex].text.split(' (')[0] : 'Event',
                                serviceItemId: selectedSvcIds.length ? selectedSvcIds[0] : null,
                                serviceItemIds: selectedSvcIds,
                                eventDate: svRanges.length ? svRanges.map(r => r.startDate).sort()[0] : document.getElementById('m-sv-date').value,
                                endDate: svRanges.length ? svRanges.map(r => r.endDate).sort().slice(-1)[0] : (svEndEl?.value || null),
                                dateRanges: svRanges,
                                eventLocation: document.getElementById('m-sv-loc').value,
                                requiredQuantity: Number(document.getElementById('m-sv-qty').value || 1),
                                expectedBudget: Number(document.getElementById('m-sv-budget').value || 0),
                                requirements: document.getElementById('m-sv-req').value
                            })
                        });
                        document.getElementById('org-modal').hidden = true;
                        notify(`Enquiry ${res.bookingCode} sent to ${v.businessName}!`);
                        loadServiceVendorsWorkflow();
                    } catch (err) {
                        if (submitBtn) { submitBtn.disabled = false; submitBtn.textContent = 'Submit Enquiry'; }
                        notify(err.message, 'error');
                    }
                });
            });
            card.querySelector('.sv-wish').addEventListener('click', async () => {
                try {
                    await api('/api/organizer/wishlist', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ itemType: 'SERVICE_VENDOR', targetId: v.vendorId, title: v.businessName, subtitle: `${v.vendorCategory} • ${v.city || ''}` }) });
                    notify('Service vendor added to wishlist.');
                } catch (err) { notify(err.message, 'error'); }
            });
            grid.appendChild(card);
        });

        const qBody = document.getElementById('org-sv-qtn-tbody');
        qBody.innerHTML = quotations.length ? '' : '<tr><td colspan="8">No service vendor quotations received yet.</td></tr>';
        quotations.forEach((q) => {
            const tr = document.createElement('tr');
            const canRespond = q.status === 'SENT' || q.status === 'VIEWED' || q.status === 'REVISION_REQUESTED';
            tr.innerHTML = `
                <td><strong>${esc(q.quotationCode)}</strong></td>
                <td>${esc(q.vendorName)}</td>
                <td>${esc(q.serviceName)} (x${q.quantity})</td>
                <td><small>Unit ₹${q.unitPrice} + Add ₹${q.additionalCharges || 0} - Disc ₹${q.discount || 0} + Tax ₹${q.taxAmount || 0}</small></td>
                <td><strong>₹${q.grandTotal}</strong><br><small>Adv ₹${q.advanceAmount || 0}</small></td>
                <td><small>${esc(q.deliveryTimeline || 'Standard')}<br>${esc(q.termsAndConditions || '')}</small></td>
                <td><span class="pill">${esc(q.status)}</span></td>
                <td class="btn-row">
                    ${canRespond
                        ? '<button type="button" class="btn-sm btn-primary svq-acc">Accept</button><button type="button" class="btn-sm btn-secondary svq-rev">Revision</button><button type="button" class="btn-sm btn-danger svq-rej">Reject</button>'
                        : `<button type="button" class="btn-sm btn-secondary" disabled>${esc(q.status)}</button>`}
                    <a href="${q.pdfUrl}" target="_blank" class="btn-sm btn-secondary">PDF</a>
                </td>
            `;
            const lockSvQtnBtns = (busy) => tr.querySelectorAll('.svq-acc, .svq-rev, .svq-rej').forEach((b) => { b.disabled = busy; });
            tr.querySelector('.svq-acc')?.addEventListener('click', async () => {
                const adv = Number(q.advanceAmount || 0);
                if (adv > 0) {
                    openModal(`Accept Quotation & Pay Advance (${esc(q.quotationCode)})`, `
                        <form id="sv-adv-form" class="form-grid">
                            <p style="grid-column:1/-1;margin:0;color:#475569;font-size:0.86rem;">
                                Service: <strong>${esc(q.serviceName)}</strong> • Total: <strong>₹${q.grandTotal}</strong> • Required Advance: <strong>₹${adv}</strong><br>
                                <em>Note: Vendor date is marked CONFIRMED & blocked only after advance payment.</em>
                            </p>
                            <div class="field-group"><label for="m-sva-amt">Advance Amount (₹) *</label><input type="number" id="m-sva-amt" min="1" max="${Number(q.grandTotal || adv)}" value="${adv}" required></div>
                            <div class="field-group"><label for="m-sva-mth">Payment Method (via Razorpay)</label><select id="m-sva-mth"><option value="RAZORPAY">Razorpay (UPI / Card / NetBanking)</option><option value="UPI">Razorpay UPI</option><option value="CARD">Razorpay Card</option><option value="NET_BANKING">Razorpay Net Banking</option></select></div>
                            <div style="grid-column:1/-1;display:flex;gap:8px;flex-wrap:wrap;">
                                <button type="submit" class="btn-sm btn-primary">Pay Advance via Razorpay &amp; Confirm</button>
                                <button type="button" id="m-sva-later" class="btn-sm btn-secondary">Accept Only (Pay Later)</button>
                            </div>
                        </form>
                    `);
                    document.getElementById('sv-adv-form').addEventListener('submit', async (evSub) => {
                        evSub.preventDefault();
                        const payAmt = Number(document.getElementById('m-sva-amt').value || 0);
                        const payMth = document.getElementById('m-sva-mth').value || 'RAZORPAY';
                        const subBtn = evSub.currentTarget.querySelector('button[type="submit"]');
                        try {
                            const rzp = await checkoutViaRazorpay({
                                amount: payAmt,
                                paymentMethod: payMth,
                                receipt: `sv_qt_${q.id}`,
                                description: `Service Advance: ${q.serviceName} (${q.quotationCode})`,
                                metadata: { moduleType: 'CATEGORY_VENDOR_ADVANCE', quotationId: q.id, bookingCode: q.quotationCode },
                                buttonEl: subBtn
                            });
                            await api(`/api/organizer/service-vendors/quotations/${q.id}/respond`, {
                                method: 'POST', headers: { 'Content-Type': 'application/json' },
                                body: JSON.stringify({ action: 'CONFIRM_AND_PAY', advancePaidAmount: payAmt, paymentMethod: rzp.paymentMethod, razorpayPaymentId: rzp.razorpayPaymentId })
                            });
                            document.getElementById('org-modal').hidden = true;
                            notify(`Quotation ${q.quotationCode} accepted, Razorpay advance verified & date CONFIRMED!`);
                            loadServiceVendorsWorkflow();
                        } catch (err) {
                            if (!err?.cancelled) notify(err.message, 'error');
                        }
                    });
                    document.getElementById('m-sva-later').addEventListener('click', async () => {
                        try {
                            await api(`/api/organizer/service-vendors/quotations/${q.id}/respond`, {
                                method: 'POST', headers: { 'Content-Type': 'application/json' },
                                body: JSON.stringify({ action: 'ACCEPT' })
                            });
                            document.getElementById('org-modal').hidden = true;
                            notify(`Quotation ${q.quotationCode} accepted! Pay advance in My Service Bookings below to confirm date.`);
                            loadServiceVendorsWorkflow();
                        } catch (err) { notify(err.message, 'error'); }
                    });
                    return;
                }
                lockSvQtnBtns(true);
                try {
                    await api(`/api/organizer/service-vendors/quotations/${q.id}/respond`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ action: 'ACCEPT' }) });
                    notify(`Quotation ${q.quotationCode} accepted! Booking confirmed and added to Event Budget.`);
                    loadServiceVendorsWorkflow();
                } catch (err) { lockSvQtnBtns(false); notify(err.message, 'error'); }
            });
            tr.querySelector('.svq-rev')?.addEventListener('click', async () => {
                const note = prompt('Enter revision note for vendor:', 'Please review pricing / delivery terms');
                if (note === null) return;
                lockSvQtnBtns(true);
                try {
                    await api(`/api/organizer/service-vendors/quotations/${q.id}/respond`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ action: 'REVISION', note }) });
                    notify('Revision request sent.');
                    loadServiceVendorsWorkflow();
                } catch (err) { lockSvQtnBtns(false); notify(err.message, 'error'); }
            });
            tr.querySelector('.svq-rej')?.addEventListener('click', async () => {
                lockSvQtnBtns(true);
                try {
                    await api(`/api/organizer/service-vendors/quotations/${q.id}/respond`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ action: 'REJECT' }) });
                    notify('Quotation rejected.');
                    loadServiceVendorsWorkflow();
                } catch (err) { lockSvQtnBtns(false); notify(err.message, 'error'); }
            });
            qBody.appendChild(tr);
        });

        const bBody = document.getElementById('org-sv-bk-tbody');
        bBody.innerHTML = bookings.length ? '' : '<tr><td colspan="8">No service vendor enquiries or bookings yet.</td></tr>';
        bookings.forEach((b) => {
            const tr = document.createElement('tr');
            const totalAmt = Number(b.quotedAmount || 0);
            const advPaid = Number(b.advancePaid || 0);
            const remBal = Number(b.remainingBalance != null ? b.remainingBalance : Math.max(0, totalAmt - advPaid));
            const paySt = String(b.paymentStatus || 'NOT_PAID').toUpperCase();
            const needsAdvance = b.status === 'ACCEPTED' || (b.status === 'PENDING' && totalAmt > 0 && paySt === 'PENDING');
            const canPayBal = ['CONFIRMED', 'IN_PROGRESS'].includes(b.status) && remBal > 0;
            tr.innerHTML = `
                <td><strong>${esc(b.bookingCode)}</strong></td>
                <td>${esc(b.vendorName)}<br><small>${esc(b.vendorCategory)}</small></td>
                <td>${esc(b.serviceName)}</td>
                <td>${esc(b.eventName)}</td>
                <td>${esc(b.eventDate)}</td>
                <td>₹${totalAmt}${advPaid > 0 ? `<br><small style="color:#059669;">Paid ₹${advPaid}</small>` : ''}<br><small>${esc(paySt)}</small></td>
                <td><span class="pill">${esc(b.status)}</span></td>
                <td class="btn-row">
                    ${needsAdvance ? `<button type="button" class="btn-sm btn-primary svb-pay-adv">Pay Advance & Confirm</button>` : ''}
                    ${canPayBal ? `<button type="button" class="btn-sm btn-primary svb-pay-bal">${paySt === 'BALANCE_REQUESTED' ? `Pay Requested Balance (₹${remBal})` : `Pay Balance (₹${remBal})`}</button>` : ''}
                    <button type="button" class="btn-sm btn-secondary svb-msg" data-ew-connect-booking="${b.id}">🤝 Mutual Connect</button>
                    ${b.status === 'COMPLETED'
                        ? (b.reviewed
                            ? '<button type="button" class="btn-sm btn-secondary" disabled>Reviewed ✓</button>'
                            : '<button type="button" class="btn-sm btn-primary svb-rev">Review & Rating</button>')
                        : ''}
                </td>
            `;
            tr.querySelector('.svb-pay-adv')?.addEventListener('click', () => {
                openModal(`Pay Advance & Confirm (${esc(b.bookingCode)})`, `
                    <form id="svb-adv-form" class="form-grid">
                        <p style="grid-column:1/-1;margin:0;color:#475569;font-size:0.86rem;">Vendor: <strong>${esc(b.vendorName)}</strong> • Total: <strong>₹${totalAmt}</strong></p>
                        <div class="field-group"><label for="m-svba-amt">Advance Amount (₹) *</label><input type="number" id="m-svba-amt" min="1" max="${totalAmt}" value="${Math.round(totalAmt * 0.25) || totalAmt}" required></div>
                        <div class="field-group"><label for="m-svba-mth">Payment Method (via Razorpay)</label><select id="m-svba-mth"><option value="RAZORPAY">Razorpay (UPI / Card / NetBanking)</option><option value="UPI">Razorpay UPI</option><option value="CARD">Razorpay Card</option><option value="NET_BANKING">Razorpay Net Banking</option></select></div>
                        <div style="grid-column:1/-1;"><button type="submit" class="btn-sm btn-primary">Pay Advance via Razorpay &amp; Confirm</button></div>
                    </form>
                `);
                document.getElementById('svb-adv-form').addEventListener('submit', async (evSub) => {
                    evSub.preventDefault();
                    const payAmt = Number(document.getElementById('m-svba-amt').value || 0);
                    const payMth = document.getElementById('m-svba-mth').value || 'RAZORPAY';
                    const subBtn = evSub.currentTarget.querySelector('button[type="submit"]');
                    try {
                        const rzp = await checkoutViaRazorpay({
                            amount: payAmt,
                            paymentMethod: payMth,
                            receipt: `svb_adv_${b.id}`,
                            description: `Service Advance: ${b.vendorName} (${b.bookingCode})`,
                            metadata: { moduleType: 'CATEGORY_VENDOR_BOOKING_ADVANCE', bookingId: b.id, bookingCode: b.bookingCode },
                            buttonEl: subBtn
                        });
                        await api(`/api/organizer/service-vendors/bookings/${b.id}/pay-advance`, {
                            method: 'POST', headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ advancePaidAmount: payAmt, paymentMethod: rzp.paymentMethod, razorpayPaymentId: rzp.razorpayPaymentId })
                        });
                        document.getElementById('org-modal').hidden = true;
                        notify(`Razorpay advance verified & booking ${b.bookingCode} CONFIRMED!`);
                        loadServiceVendorsWorkflow();
                    } catch (err) {
                        if (!err?.cancelled) notify(err.message, 'error');
                    }
                });
            });
            tr.querySelector('.svb-pay-bal')?.addEventListener('click', () => {
                openModal(`Pay Balance (${esc(b.bookingCode)})`, `
                    <form id="svb-bal-form" class="form-grid">
                        <p style="grid-column:1/-1;margin:0;color:#475569;font-size:0.86rem;">Vendor: <strong>${esc(b.vendorName)}</strong> • Remaining Balance: <strong>₹${remBal}</strong><br><em>Paying full balance via Razorpay will mark this booking COMPLETED.</em></p>
                        <div class="field-group"><label for="m-svbb-amt">Amount (₹) *</label><input type="number" id="m-svbb-amt" min="1" max="${remBal}" value="${remBal}" required></div>
                        <div class="field-group"><label for="m-svbb-mth">Payment Method (via Razorpay)</label><select id="m-svbb-mth"><option value="RAZORPAY">Razorpay (UPI / Card / NetBanking)</option><option value="UPI">Razorpay UPI</option><option value="CARD">Razorpay Card</option><option value="NET_BANKING">Razorpay Net Banking</option></select></div>
                        <div style="grid-column:1/-1;"><button type="submit" class="btn-sm btn-primary">Pay Balance via Razorpay &amp; Complete</button></div>
                    </form>
                `);
                document.getElementById('svb-bal-form').addEventListener('submit', async (evSub) => {
                    evSub.preventDefault();
                    const payAmt = Number(document.getElementById('m-svbb-amt').value || remBal);
                    const payMth = document.getElementById('m-svbb-mth').value || 'RAZORPAY';
                    const subBtn = evSub.currentTarget.querySelector('button[type="submit"]');
                    try {
                        const rzp = await checkoutViaRazorpay({
                            amount: payAmt,
                            paymentMethod: payMth,
                            receipt: `svb_bal_${b.id}`,
                            description: `Service Balance: ${b.vendorName} (${b.bookingCode})`,
                            metadata: { moduleType: 'CATEGORY_VENDOR_BOOKING_BALANCE', bookingId: b.id, bookingCode: b.bookingCode },
                            buttonEl: subBtn
                        });
                        await api(`/api/organizer/service-vendors/bookings/${b.id}/pay-balance`, {
                            method: 'POST', headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ amount: payAmt, paymentMethod: rzp.paymentMethod, razorpayPaymentId: rzp.razorpayPaymentId })
                        });
                        document.getElementById('org-modal').hidden = true;
                        notify(`Razorpay balance verified for ${b.bookingCode}!`);
                        loadServiceVendorsWorkflow();
                    } catch (err) {
                        if (!err?.cancelled) notify(err.message, 'error');
                    }
                });
            });
            tr.querySelector('.svb-msg').addEventListener('click', (e) => {
                if (window.EWWorkflowChat?.mutualConnect) {
                    window.EWWorkflowChat.mutualConnect({ categoryVendorBookingId: b.id }, e.currentTarget);
                } else {
                    openServiceChatModal(b);
                }
            });
            tr.querySelector('.svb-rev')?.addEventListener('click', (revEv) => {
                const revBtn = revEv.currentTarget;
                openModal(`Review ${esc(b.vendorName)}`, `
                    <form id="sv-rev-form" class="form-grid">
                        <div class="field-group" style="grid-column:1/-1;"><label>Rating (1-5 Stars)</label>${window.__ewStarPickerHtml('m-rv-r', 5)}</div>
                        <div class="field-group" style="grid-column:1/-1;"><label for="m-rv-t">Title *</label><input type="text" id="m-rv-t" required placeholder="Excellent service"></div>
                        <div class="field-group" style="grid-column:1/-1;"><label for="m-rv-d">Review</label><textarea id="m-rv-d" rows="3"></textarea></div>
                        <div style="grid-column:1/-1;"><button type="submit" class="btn-sm btn-primary">Submit Review</button></div>
                    </form>
                `);
                window.__ewWireStarPicker('m-rv-r');
                document.getElementById('sv-rev-form').addEventListener('submit', async (e) => {
                    e.preventDefault();
                    const subBtn = e.currentTarget.querySelector('button[type="submit"]');
                    if (subBtn) { subBtn.disabled = true; subBtn.textContent = 'Submitting...'; }
                    try {
                        await api(`/api/organizer/service-vendors/bookings/${b.id}/review`, {
                            method: 'POST', headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ rating: Number(document.getElementById('m-rv-r').value), title: document.getElementById('m-rv-t').value, description: document.getElementById('m-rv-d').value })
                        });
                        revBtn.disabled = true;
                        revBtn.className = 'btn-sm btn-secondary';
                        revBtn.textContent = 'Reviewed ✓';
                        document.getElementById('org-modal').hidden = true;
                        notify('Review submitted! It is now visible on Vendor Dashboard.');
                        loadServiceVendorsWorkflow();
                    } catch (err) {
                        if (subBtn) { subBtn.disabled = false; subBtn.textContent = 'Submit Review'; }
                        notify(err.message, 'error');
                    }
                });
            });
            bBody.appendChild(tr);
        });
    }
    document.getElementById('sv-btn')?.addEventListener('click', loadServiceVendorsWorkflow);
    document.getElementById('sv-clear')?.addEventListener('click', () => { ['sv-cat', 'sv-city', 'sv-max', 'sv-q'].forEach((id) => { const el = document.getElementById(id); if (el) el.value = ''; }); loadServiceVendorsWorkflow(); });

    (() => {
        const now = new Date();
        const today = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
        ['ev-date', 'sc-date'].forEach((id) => { const el = document.getElementById(id); if (el) el.min = today; });
        function refreshActiveView() {
            const modal = document.getElementById('org-modal');
            if (modal && !modal.hidden) return;
            const ae = document.activeElement;
            if (ae && ['INPUT', 'TEXTAREA', 'SELECT'].includes(ae.tagName) && ae.closest('.view-section:not([hidden])')) {
                return;
            }
            const active = document.querySelector('.nav-item.active')?.dataset?.view || 'overview';
            if (active === 'overview') loadOverview();
            else if (active === 'posts') loadPosts();
            else if (active === 'manage-events') loadEvents();
            else if (active === 'organizer-passes') {
                const hasDirtyPassInput = document.querySelector('#organizer-passes-grid input[data-dirty="1"]');
                if (!hasDirtyPassInput) loadOrganizerPasses();
            }
            else if (active === 'casting-studios') loadCastingRequests();
            else if (active === 'prof-bookings') loadProfBookings();
            else if (active === 'client-enquiries') loadClientEnquiries();
            else if (active === 'venues') loadVenuesWorkflow();
            else if (active === 'service-vendors') loadServiceVendorsWorkflow();
            else if (active === 'reviews') loadReviews();
            else if (active === 'payments') loadPayments();
            else if (active === 'reports') loadReports();
            else if (active === 'settings') loadSettings();

            if (active !== 'overview') {
                api('/api/organizer/dashboard').then((d) => {
                    const nb = document.getElementById('org-notif-badge');
                    if (nb) {
                        if (d.unreadNotifications > 0) { nb.textContent = d.unreadNotifications; nb.hidden = false; }
                        else nb.hidden = true;
                    }
                    const pbBadge = document.getElementById('org-prof-resp-badge');
                    if (pbBadge) {
                        const pCnt = Number(d.pendingProfessionalRequests || 0);
                        pbBadge.textContent = String(pCnt);
                        pbBadge.hidden = pCnt <= 0;
                    }
                }).catch(() => {});
                Promise.all([
                    api('/api/organizer/client-enquiries').catch(() => []),
                    api('/api/organizer/brand-enquiries').catch(() => [])
                ]).then(([enqs, brandEnqs]) => {
                    const pendingCount = (enqs || []).filter((q) => String(q.status || '').toUpperCase() === 'ENQUIRY_SENT').length
                        + (brandEnqs || []).filter((b) => String(b.status || '').toUpperCase() === 'ENQUIRY SENT').length;
                    const ceBadge = document.getElementById('org-client-enq-badge');
                    if (ceBadge) {
                        ceBadge.textContent = String(pendingCount);
                        ceBadge.hidden = pendingCount <= 0;
                    }
                }).catch(() => {});
            }
            window.dispatchEvent(new CustomEvent('ew:events-sync', { detail: { view: active } }));
        }

        setInterval(() => {
            if (document.hidden) return;
            refreshActiveView();
        }, 5000);
        window.addEventListener('focus', () => { if (!document.hidden) refreshActiveView(); });
        document.addEventListener('visibilitychange', () => { if (!document.hidden) refreshActiveView(); });
        window.addEventListener('ew:subscription-changed', () => {
            loadOverview().catch(() => {});
            const active = document.querySelector('.nav-item.active')?.dataset?.view || 'overview';
            if (active === 'team-builder') loadTeamBuilder().catch(() => {});
            else if (active === 'settings') loadSettings().catch(() => {});
            else if (active === 'manage-events') loadEvents().catch(() => {});
            else if (active === 'organizer-passes') loadOrganizerPasses().catch(() => {});
        });
    })();

    loadOverview();
})();
