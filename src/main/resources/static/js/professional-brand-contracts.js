(() => {
    if (window.__ewProBrandContractsInit) return;
    window.__ewProBrandContractsInit = true;

    let contracts = [];
    let disputes = [];
    let selectedId = null;
    let sigMode = 'TYPED';
    let statusFilter = 'ALL';

    const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[c]));

    const monogram = (name) => {
        const words = String(name || 'BR').trim().split(/\s+/).filter(Boolean);
        if (words.length >= 2) return (words[0][0] + words[1][0]).toUpperCase();
        return String(name || 'BR').trim().slice(0, 2).toUpperCase() || 'BR';
    };

    const bindLogoFallbacks = (root) => {
        if (!root) return;
        root.querySelectorAll('.ew-contract-logo-img').forEach((img) => {
            img.addEventListener('error', () => {
                img.hidden = true;
                const fb = img.parentElement?.querySelector('.ew-contract-logo-fallback');
                if (fb) fb.hidden = false;
            });
        });
    };

    const money = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');

    function getJwt() {
        try {
            return sessionStorage.getItem('ew_pro_jwt') || sessionStorage.getItem('ew_actor_jwt') || sessionStorage.getItem('ew_jwt') || '';
        } catch {
            return '';
        }
    }

    async function api(url, opts = {}) {
        const jwt = getJwt();
        const isForm = opts.body instanceof FormData;
        const headers = Object.assign(
            isForm ? {} : { 'Content-Type': 'application/json' },
            jwt ? { Authorization: 'Bearer ' + jwt } : {},
            opts.headers || {}
        );
        const res = await fetch(url, {
            credentials: 'same-origin',
            ...opts,
            headers
        });
        const data = await res.json().catch(() => ({}));
        if (!res.ok) throw new Error(data.message || data.detail || data.error || `Request failed (${res.status})`);
        return data;
    }

    function renderProDraftPreview(url) {
        const u = String(url || '').trim();
        if (!u) return '';
        if (/\.(png|jpe?g|webp|gif)(\?|$)/i.test(u)) {
            return `<img src="${esc(u)}" alt="Submitted Draft" style="width:100%;max-height:220px;object-fit:contain;border-radius:10px;background:#0f172a;margin-top:8px">`;
        }
        const yt = u.match(/(?:youtube\.com\/(?:watch\?v=|embed\/|shorts\/)|youtu\.be\/)([A-Za-z0-9_-]{6,})/i);
        if (yt) {
            return `<iframe src="https://www.youtube.com/embed/${yt[1]}" allowfullscreen style="width:100%;aspect-ratio:16/9;border:0;border-radius:10px;background:#000;margin-top:8px"></iframe>`;
        }
        if (/\.(mp4|webm|mov)(\?|$)/i.test(u) || u.startsWith('/uploads/')) {
            return `<video controls preload="metadata" style="width:100%;max-height:240px;border-radius:10px;background:#000;margin-top:8px" src="${esc(u)}"></video>`;
        }
        return '';
    }

    function statusBadge(c) {
        const s = String(c.status || 'PENDING_SIGNATURE');
        const colors = {
            PENDING_SIGNATURE: ['#fef3c7', '#92400e', '#fcd34d'],
            CHANGES_REQUESTED: ['#fee2e2', '#991b1b', '#fca5a5'],
            PROFESSIONAL_SIGNED: ['#dbeafe', '#1e40af', '#93c5fd'],
            ACTIVE: c.expiringSoon
                ? ['#fef3c7', '#92400e', '#fcd34d']
                : ['#dcfce7', '#166534', '#86efac'],
            EXPIRED: ['#ffe4e6', '#9f1239', '#fda4af'],
            CANCELLED: ['#f1f5f9', '#475569', '#cbd5e1']
        };
        const [bg, fg, bd] = colors[s] || ['#f1f5f9', '#475569', '#cbd5e1'];
        const label = s === 'ACTIVE' && c.expiringSoon ? 'ACTIVE · EXPIRING SOON' : s.replace(/_/g, ' ');
        const freezeTag = c.disputeFrozen
            ? ' <span class="ew-bc-pill" style="background:#fee2e2;color:#991b1b;border:1px solid #fca5a5;">🔒 DISPUTE FROZEN</span>'
            : '';
        const shipTag = c.requiresPhysicalShipment
            ? ' <span class="ew-bc-pill" style="background:#dbeafe;color:#1e40af;border:1px solid #93c5fd;">📦 Physical Shipment</span>'
            : '';
        let payTag = '';
        if (s === 'ACTIVE' || s === 'COMPLETED') {
            if (c.fullyPaid) {
                const mTxt = String(c.paymentMethodChosen || '').toUpperCase() === 'CASH' ? 'Cash · Mutual' : 'Online · Razorpay';
                payTag = ` <span class="ew-bc-pill" style="background:#dcfce7;color:#166534;border:1px solid #86efac;">✓ Paid (${esc(mTxt)})</span>`;
            } else if (c.cashPaidByBrand && !c.cashPaidByProfessional) {
                payTag = ' <span class="ew-bc-pill" style="background:#fef3c7;color:#92400e;border:1px solid #f59e0b;font-weight:800;">💵 Brand Marked Cash Paid · Confirm</span>';
            } else if (c.cashPaidByProfessional && !c.cashPaidByBrand) {
                payTag = ' <span class="ew-bc-pill" style="background:#dbeafe;color:#1e40af;border:1px solid #93c5fd;">⏳ Cash Confirmed · Awaiting Brand</span>';
            }
        }
        return `<span class="ew-bc-pill" style="background:${bg};color:${fg};border:1px solid ${bd}">${esc(label)}</span>${payTag}${freezeTag}${shipTag}`;
    }

    function activeDisputeForContract(contractId) {
        return disputes.find((d) => String(d.contractId) === String(contractId) && (d.status === 'OPEN' || d.status === 'UNDER_REVIEW'));
    }

    async function loadContracts() {
        const listEl = document.getElementById('brand-contracts-list');
        if (!listEl) return;
        listEl.innerHTML = '<div class="ew-empty-state">Loading contracts...</div>';
        try {
            const [cList, dList] = await Promise.all([
                api('/api/professional/brand-contracts'),
                api('/api/professional/disputes').catch(() => [])
            ]);
            contracts = Array.isArray(cList) ? cList : [];
            disputes = Array.isArray(dList) ? dList : [];
            const badge = document.getElementById('brand-contracts-nav-badge');
            const pendingCount = contracts.filter((c) => c.status === 'PENDING_SIGNATURE' || c.status === 'CHANGES_REQUESTED').length;
            if (badge) badge.textContent = String(pendingCount);
            window.__ewUpdateTotalContractsBadge?.();
            renderList();
            const openModal = document.getElementById('ew-bc-detail-modal');
            if (selectedId && openModal && !openModal.hidden) {
                const found = contracts.find((c) => c.id === selectedId);
                if (found) renderDetail(found);
            }
        } catch (err) {
            listEl.innerHTML = `<div class="ew-empty-state">${esc(err.message)}</div>`;
        }
    }

    function renderList() {
        const listEl = document.getElementById('brand-contracts-list');
        const q = String(document.getElementById('brand-contracts-search')?.value || '').trim().toLowerCase();
        const filtered = contracts.filter((c) => {
            if (statusFilter === 'PENDING' && !(c.status === 'PENDING_SIGNATURE' || c.status === 'CHANGES_REQUESTED')) return false;
            if (statusFilter === 'SIGNED' && !(c.status === 'PROFESSIONAL_SIGNED' || c.status === 'ACTIVE')) return false;
            if (q && !String(c.title || '').toLowerCase().includes(q) && !String(c.brandName || '').toLowerCase().includes(q)) return false;
            return true;
        });
        if (!filtered.length) {
            listEl.innerHTML = '<div class="ew-empty-state">No Brand contracts assigned to your profile yet.</div>';
            const viewer = document.getElementById('brand-contract-viewer');
            if (viewer) viewer.innerHTML = '<div class="ew-empty-state">Select a contract to review and e-sign.</div>';
            return;
        }
        listEl.classList.add('ew-bc-list-grid');
        listEl.innerHTML = filtered.map((c) => {
            const logoUrl = String(c.companyLogoPath || c.brandLogoUrl || '').trim();
            return `
            <article class="ew-bc-card ${selectedId === c.id ? 'is-selected' : ''}" data-bc-id="${c.id}">
                <div class="ew-bc-card-head">
                    <div class="ew-bc-head-left">
                        <div class="ew-contract-logo-wrap" data-logo-title="${esc(c.brandName || 'Brand Partner')}" data-logo-sub="Brand Contract Emblem" title="Click to view logo">
                            ${logoUrl ? `<img src="${esc(logoUrl)}" alt="${esc(c.brandName || 'Brand')} logo" class="ew-contract-logo-img" loading="lazy">` : ''}
                            <span class="ew-contract-logo-fallback"${logoUrl ? ' hidden' : ''}>${esc(monogram(c.brandName))}</span>
                        </div>
                        <div style="min-width:0;">
                            <span class="ew-bc-card-code">${esc(c.contractCode || ('#' + c.id))}</span>
                            <h3 class="ew-bc-card-title">${esc(c.title)}</h3>
                            <div class="ew-bc-card-brand">${esc(c.brandName)} · ${esc((c.templateType || '').replace(/_/g, ' '))}</div>
                        </div>
                    </div>
                    <div class="ew-bc-badges">${statusBadge(c)}</div>
                </div>
                <div class="ew-bc-card-footer">
                    <span>Term: ${esc(c.startDate || 'TBD')} → ${esc(c.endDate || 'TBD')}</span>
                    <span class="ew-bc-card-amount">${money(c.paymentAmount)}</span>
                </div>
            </article>`;
        }).join('');
        bindLogoFallbacks(listEl);
        listEl.querySelectorAll('[data-bc-id]').forEach((el) => {
            el.addEventListener('click', () => {
                const c = contracts.find((item) => String(item.id) === el.dataset.bcId);
                if (c) renderDetail(c);
            });
        });
    }

    function closeDetailModal() {
        const modal = document.getElementById('ew-bc-detail-modal');
        if (modal) {
            modal.hidden = true;
            modal.style.display = 'none';
        }
    }

    function renderDetail(c) {
        selectedId = c.id;
        renderList();
        let modal = document.getElementById('ew-bc-detail-modal');
        if (!modal) {
            modal = document.createElement('div');
            modal.id = 'ew-bc-detail-modal';
            modal.className = 'ew-bc-modal-backdrop';
            modal.innerHTML = `<div class="ew-bc-modal-dialog" role="dialog" aria-modal="true" aria-label="Contract Details">
                <button type="button" id="ew-bc-modal-close-btn" class="ew-bc-modal-close" title="Close" aria-label="Close">&times;</button>
                <div id="ew-bc-modal-content"></div>
            </div>`;
            document.body.appendChild(modal);
            modal.querySelector('#ew-bc-modal-close-btn')?.addEventListener('click', closeDetailModal);
            modal.addEventListener('click', (e) => {
                if (e.target === modal) closeDetailModal();
            });
            document.addEventListener('keydown', (e) => {
                if (e.key === 'Escape' && !modal.hidden) closeDetailModal();
            });
        }
        modal.hidden = false;
        modal.style.display = 'flex';
        const viewer = modal.querySelector('#ew-bc-modal-content');
        if (!viewer) return;

        const canSign = c.status === 'PENDING_SIGNATURE' || c.status === 'CHANGES_REQUESTED';
        const commentsHtml = (c.revisionComments || []).map((cm) => `
            <div style="padding:10px 12px;border-radius:10px;background:#fdf3e7;border:1px solid rgba(139,26,26,0.18);margin-top:8px;font-size:12.5px;color:#1c100f">
                <strong style="color:#6e1111;">${esc(cm.authorName)}</strong> <span class="ew-meta-note">${esc(String(cm.createdAt || '').replace('T', ' ').slice(0, 16))}</span>
                <div style="margin-top:4px;color:#3d2422;">${esc(cm.comment)}</div>
            </div>
        `).join('') || '<div class="ew-meta-note">No revision comments yet.</div>';

        const historyHtml = (c.activityHistory || []).slice().reverse().map((h) => `
            <div class="ew-bc-timeline-item">
                <strong style="color:#1c100f;">${esc(h.action)}</strong> · <span style="color:#6e1111;font-weight:700;">${esc(h.actor)}</span>
                <div class="ew-meta-note" style="margin-top:2px;">${esc(String(h.timestamp || '').replace('T', ' ').slice(0, 16))}</div>
                ${h.note ? `<div style="margin-top:4px;color:#3d2422;">${esc(h.note)}</div>` : ''}
            </div>
        `).join('') || '<div class="ew-meta-note">No activity recorded.</div>';

        const formatSignatureDisplay = (sigType, sigData, fallbackText, altLabel) => {
            const data = String(sigData || '').trim();
            if ((sigType === 'DRAWN' || data.startsWith('data:image/')) && data) {
                return `<span style="display:inline-block;background:#ffffff !important;border:1px solid #cbd5e1;border-radius:8px;padding:6px 12px;vertical-align:middle;"><img src="${esc(data)}" alt="${esc(altLabel)}" style="display:block;max-height:54px;min-height:36px;width:auto;background:#ffffff !important;"></span>`;
            }
            if (data) {
                return `<span style="display:inline-block;background:#ffffff !important;border:1px solid #cbd5e1;border-radius:8px;padding:4px 10px;font-family:Georgia,serif;font-style:italic;font-size:15px;font-weight:600;color:#0f172a;vertical-align:middle;">${esc(data)}</span>`;
            }
            return esc(fallbackText);
        };

        const proSigDisplay = c.professionalSignedAt
            ? `${formatSignatureDisplay(c.professionalSignatureType, c.professionalSignatureData, `Signed (${c.professionalSignatureType || 'E-SIGN'})`, 'Professional Signature')} <span class="ew-meta-note">(✓ Signed ${esc(String(c.professionalSignedAt).replace('T', ' ').slice(0, 16))})</span>`
            : 'Awaiting your signature';

        const brandSigDisplay = formatSignatureDisplay(
            c.brandSignatureType,
            c.brandSignatureData,
            c.brandSignatureName || 'Pending',
            'Brand Signature'
        );

        const activeDsp = activeDisputeForContract(c.id);
        const disputeBanner = activeDsp
            ? `<div class="ew-bc-dispute-banner">
                <div><strong>🔒 Dispute Frozen (${esc(activeDsp.caseCode)} · ${esc(activeDsp.status.replace('_', ' '))}):</strong> Active payout releases &amp; cancellations are locked pending Admin mediation.</div>
                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-bc-view-dispute="${activeDsp.id}">Inspect Case File</button>
              </div>`
            : '';

        const heroLogoUrl = String(c.companyLogoPath || c.brandLogoUrl || '').trim();
        const paymentSettlementHtml = renderPaymentSettlementCard(c);
        viewer.innerHTML = `
            <div class="ew-bc-detail-grid">
                <div class="ew-bc-main-card">
                    <div class="ew-bc-hero">
                        <div class="ew-bc-head-left">
                            <div class="ew-contract-logo-wrap ew-contract-logo-wrap--lg" data-logo-title="${esc(c.brandName || 'Brand Partner')}" data-logo-sub="Brand Contract Emblem" title="Click to view logo">
                                ${heroLogoUrl ? `<img src="${esc(heroLogoUrl)}" alt="${esc(c.brandName || 'Brand')} logo" class="ew-contract-logo-img" loading="lazy">` : ''}
                                <span class="ew-contract-logo-fallback"${heroLogoUrl ? ' hidden' : ''}>${esc(monogram(c.brandName))}</span>
                            </div>
                            <div>
                                <div class="ew-bc-hero-eyebrow">Contract ID: ${esc(c.contractCode || ('#' + c.id))}</div>
                                <h2 class="ew-bc-hero-title">${esc(c.title)}</h2>
                                <div class="ew-bc-hero-sub">Brand: <strong>${esc(c.brandName)}</strong> · ${esc((c.templateType || '').replace(/_/g, ' '))}</div>
                            </div>
                        </div>
                        <div class="ew-bc-hero-actions">
                            ${statusBadge(c)}
                            ${activeDsp ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-bc-view-dispute="${activeDsp.id}">⚖ View Dispute (${esc(activeDsp.caseCode)})</button>` : ''}
                            <a class="ew-btn ew-btn-outline ew-btn-sm" href="/api/professional/brand-contracts/${c.id}/pdf" download="contract-${esc(c.contractCode || c.id)}.pdf">⬇ Download PDF</a>
                        </div>
                    </div>
                    <div class="ew-bc-body">
                        ${disputeBanner}
                        <div class="ew-bc-kpi-strip">
                            <div class="ew-bc-kpi"><div class="ew-bc-kpi-label">Start Date</div><div class="ew-bc-kpi-val">${esc(c.startDate || 'TBD')}</div></div>
                            <div class="ew-bc-kpi"><div class="ew-bc-kpi-label">End Date</div><div class="ew-bc-kpi-val">${esc(c.endDate || 'TBD')}</div></div>
                            <div class="ew-bc-kpi"><div class="ew-bc-kpi-label">Compensation</div><div class="ew-bc-kpi-val" style="color:#15803d;">${money(c.paymentAmount)}</div></div>
                            <div class="ew-bc-kpi"><div class="ew-bc-kpi-label">Renewal</div><div class="ew-bc-kpi-val">${esc((c.renewalOption || 'OPTIONAL').replace(/_/g, ' '))}${c.renewalUpToDate ? ' (Upto ' + esc(c.renewalUpToDate) + ')' : ''}</div></div>
                        </div>
                        <div class="ew-bc-section">
                            <h4 class="ew-bc-section-title">Scope of Work</h4>
                            <p class="ew-bc-section-text">${esc(c.scopeOfWork || '—')}</p>
                        </div>
                        <div class="ew-bc-section">
                            <h4 class="ew-bc-section-title">Deliverables</h4>
                            <p class="ew-bc-section-text">${esc(c.deliverables || '—')}</p>
                        </div>
                        <div class="ew-bc-section">
                            <h4 class="ew-bc-section-title">Payment Milestones</h4>
                            <p class="ew-bc-section-text">${esc(c.paymentMilestones || '—')}</p>
                        </div>
                        <div class="ew-bc-section">
                            <h4 class="ew-bc-section-title">Legal &amp; Compliance Terms</h4>
                            <div class="ew-bc-legal-box">${esc(c.legalTerms || '—')}</div>
                        </div>
                        <div class="ew-bc-section">
                            <h4 class="ew-bc-section-title">Termination Terms</h4>
                            <div class="ew-bc-term-box">${esc(c.terminationTerms || '—')}</div>
                        </div>
                        <div class="ew-bc-sig-grid">
                            <div>
                                <div class="ew-bc-kpi-label">Professional E-Signature</div>
                                <div style="margin-top:4px;display:flex;align-items:center;gap:8px;flex-wrap:wrap;">${proSigDisplay}</div>
                            </div>
                            <div>
                                <div class="ew-bc-kpi-label">Brand / Company Signature</div>
                                <div style="margin-top:4px;display:flex;align-items:center;gap:8px;flex-wrap:wrap;">${brandSigDisplay}${c.brandCountersignedAt ? ` <span class="ew-meta-note">(Countersigned ${esc(String(c.brandCountersignedAt).replace('T', ' ').slice(0, 16))})</span>` : ''}</div>
                            </div>
                        </div>
                        <hr style="margin:18px 0;border:0;border-top:1px solid rgba(139,26,26,0.14)">
                        ${paymentSettlementHtml}
                        ${renderContractShipmentBox(c)}
                        <h3 style="margin:0 0 10px;font-size:16px;font-weight:800;">Content Approval &amp; Deliverable Tracker</h3>
                        <div id="pro-deliverables-box"><div class="ew-meta-note">Loading deliverables...</div></div>
                    </div>
                </div>

                <div style="display:flex;flex-direction:column;gap:16px">
                    ${canSign ? `
                    <div class="ew-bc-side-card">
                        <h3 style="margin:0 0 10px;font-size:15.5px;font-weight:800;">Digital Signature Box</h3>
                        <div class="ew-bc-seg-toggle">
                            <button type="button" id="bcSigTypeBtn" class="ew-chip ${sigMode === 'TYPED' ? 'active' : ''}">Type Name</button>
                            <button type="button" id="bcSigDrawBtn" class="ew-chip ${sigMode === 'DRAWN' ? 'active' : ''}">Draw Signature</button>
                        </div>
                        <div id="bcSigTypedWrap" ${sigMode === 'TYPED' ? '' : 'hidden'}>
                            <input id="bcSigTypedInput" class="ew-input" type="text" placeholder="Type your full legal name" style="width:100%;font-family:Georgia,serif;font-style:italic;font-size:16px">
                        </div>
                        <div id="bcSigDrawWrap" ${sigMode === 'DRAWN' ? '' : 'hidden'}>
                            <canvas id="bcSigCanvas" width="280" height="110" style="width:100%;height:110px;border:1px dashed #94a3b8;border-radius:10px;background:#fff;touch-action:none;cursor:crosshair"></canvas>
                            <button type="button" id="bcSigClearBtn" class="ew-link-btn" style="margin-top:4px">Clear Signature</button>
                        </div>
                        <button type="button" id="bcAcceptSignBtn" class="ew-btn ew-btn-primary" style="width:100%;margin-top:12px">Accept &amp; Sign Contract</button>

                        <hr style="margin:16px 0;border:0;border-top:1px solid rgba(139,26,26,0.14)">
                        <h4 style="margin:0 0 6px;font-size:13.5px;font-weight:750;">Request Changes</h4>
                        <textarea id="bcRevisionInput" class="ew-input" rows="2" placeholder="Describe requested edits to scope, dates, or payment..." style="width:100%"></textarea>
                        <button type="button" id="bcRequestChangesBtn" class="ew-btn ew-btn-outline" style="width:100%;margin-top:8px">Request Changes</button>
                        <div id="bcActionMsg" class="ew-meta-note" style="margin-top:8px"></div>
                    </div>` : ''}

                    <div class="ew-bc-side-card">
                        <h4 style="margin:0 0 8px;font-size:14px;font-weight:800;">Revision Comments</h4>
                        ${commentsHtml}
                        <h4 style="margin:16px 0 10px;font-size:14px;font-weight:800;">Activity History</h4>
                        <div class="ew-bc-timeline">${historyHtml}</div>
                    </div>
                </div>
            </div>
        `;

        bindLogoFallbacks(viewer);
        bindViewerEvents(c);
        loadProDeliverables(c.id);
    }

    async function loadProDeliverables(contractId) {
        const box = document.getElementById('pro-deliverables-box');
        if (!box) return;
        try {
            const res = await api(`/api/professional/brand-contracts/${contractId}/deliverables`);
            const items = res.deliverables || [];
            const isOffline = Boolean(res.isOfflineCampaign || res.draftSubmissionDisabled);
            const execModeLabel = res.executionMode || 'On-Site / Offline';
            const offlineBanner = isOffline
                ? `<div style="padding:11px 14px;border-radius:10px;background:#eff6ff;border:1px solid #93c5fd;color:#1e40af;font-size:13px;margin-bottom:10px">
                    <strong>📍 Offline / On-Site Campaign (${esc(execModeLabel)})</strong>
                    <div style="margin-top:3px;color:#334155;">Draft link &amp; file submission is disabled for offline campaigns. Complete the shoot/appearance on location per your agreement.</div>
                   </div>`
                : '';
            const banner = res.allApproved
                ? `<div style="padding:10px 12px;border-radius:10px;background:#ecfdf5;border:1px solid #a7f3d0;color:#065f46;font-size:13px;margin-bottom:10px"><strong>✓ All Deliverables Approved!</strong> Contract deliverables are complete.</div>`
                : '';
            box.innerHTML = offlineBanner + banner + items.map((d) => {
                const st = String(d.status || '').toUpperCase();
                const reqCount = Math.max(1, Number(d.requiredCount || 1));
                const subItems = Array.isArray(d.submittedItems) && d.submittedItems.length
                    ? d.submittedItems
                    : (d.draftMediaUrl ? [{ index: 1, url: d.draftMediaUrl, originalName: '' }] : []);
                const subCount = subItems.length;
                const remCount = Math.max(0, reqCount - subCount);
                const fb = (d.feedbackComments || []).map((f) =>
                    `<div style="padding:6px 10px;border-radius:8px;background:#fff1f2;border:1px solid #fecdd3;color:#881337;margin-top:6px;font-size:12px">${f.timestampMarker ? `<strong style="color:#92400e">[${esc(f.timestampMarker)}]</strong> ` : ''}<strong>${esc(f.authorName)}:</strong> ${esc(f.comment)}</div>`
                ).join('');
                const isInReview = st === 'IN_REVIEW' || st === 'STEP_1_APPROVED';
                const isApproved = st === 'APPROVED';
                const isRevision = st === 'REVISION_REQUESTED';
                const isPartial = st === 'PARTIAL_UPLOAD' || (subCount > 0 && subCount < reqCount && !isApproved);
                const badgeStyle = isApproved
                    ? 'background:#dcfce7;color:#166534;border:1px solid #86efac;'
                    : (isInReview
                        ? 'background:#fef3c7;color:#92400e;border:1px solid #fcd34d;'
                        : (isRevision
                            ? 'background:#fee2e2;color:#991b1b;border:1px solid #fca5a5;'
                            : (isPartial ? 'background:#dbeafe;color:#1e40af;border:1px solid #93c5fd;' : '')));

                const countPill = isOffline
                    ? `<span class="ew-badge" style="background:#f1f5f9;color:#334155;">Required: ${reqCount} · Offline</span>`
                    : `<span class="ew-badge" style="${subCount >= reqCount ? 'background:#dcfce7;color:#166534;border:1px solid #86efac;' : 'background:#eff6ff;color:#1e40af;border:1px solid #93c5fd;'}">${subCount} / ${reqCount} uploaded</span>`;

                let slotsHtml = '';
                if (!isOffline || subItems.length) {
                    const cards = [];
                    for (let i = 1; i <= Math.max(reqCount, subItems.length); i++) {
                        const it = subItems[i - 1];
                        if (it) {
                            cards.push(`<div style="border:1px solid #e2e8f0;border-radius:10px;padding:8px;background:#fff;">
                                <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;margin-bottom:4px;">
                                    <strong style="font-size:11.5px;color:#0f172a;">#${i}${it.originalName ? ' · ' + esc(it.originalName) : ''}</strong>
                                    ${(!isOffline && !isApproved) ? `<button type="button" class="ew-link-btn pro-deliv-rm-btn" data-deliv-id="${d.id}" data-item-idx="${i}" style="color:#b91c1c;font-size:11px;font-weight:700;">Remove</button>` : ''}
                                </div>
                                ${renderProDraftPreview(it.url)}
                                <div class="ew-meta-note" style="margin-top:4px;word-break:break-all;"><a href="${esc(it.url)}" target="_blank" rel="noopener">${esc(it.url)}</a></div>
                            </div>`);
                        } else if (!isOffline) {
                            cards.push(`<div style="border:1.5px dashed #cbd5e1;border-radius:10px;padding:18px 10px;text-align:center;color:#64748b;font-size:12px;background:#f8fafc;">
                                <strong>Slot #${i} of ${reqCount}</strong><div style="margin-top:2px;">Pending upload</div>
                            </div>`);
                        }
                    }
                    if (cards.length) {
                        slotsHtml = `<div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:10px;margin-top:10px;">${cards.join('')}</div>`;
                    }
                }

                const formHtml = (replaceAllMode = false) => `
                    <form class="pro-deliv-form" data-deliv-id="${d.id}" data-req-count="${reqCount}" data-replace-all="${replaceAllMode ? '1' : '0'}" style="display:grid;gap:8px;margin-top:10px">
                        <div style="font-size:12px;color:#475569;font-weight:600;">
                            ${replaceAllMode
                                ? `Upload new file(s) / link(s) to replace existing ${reqCount} item(s).`
                                : (remCount > 0
                                    ? `Upload <strong>${remCount}</strong> more item(s) (or paste ${remCount} link${remCount === 1 ? '' : 's'}, one per line) to complete <strong>${reqCount} required</strong> and submit for Brand review.`
                                    : `Add/replace draft files or links.`)}
                        </div>
                        <div style="display:grid;gap:8px;">
                            <textarea name="draftMediaUrls" class="ew-input" rows="${reqCount > 1 ? 2 : 1}" placeholder="${reqCount > 1 ? `Paste preview link(s), one per line (up to ${remCount || reqCount})...` : 'Paste preview link (YouTube / Drive / MP4)...'}" style="width:100%;font-size:12.5px;"></textarea>
                            <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                                <input type="file" name="files" ${reqCount > 1 ? 'multiple' : ''} accept="video/*,image/*" style="font-size:12px">
                                ${reqCount > 1 ? `<span class="ew-meta-note">You can select multiple files at once or upload one by one.</span>` : ''}
                            </div>
                        </div>
                        <input type="text" name="captionText" class="ew-input" placeholder="Caption text..." value="${esc(d.captionText || '')}">
                        <input type="text" name="creatorNotes" class="ew-input" placeholder="Creator notes for Brand reviewer..." value="${esc(d.creatorNotes || '')}">
                        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap">
                            <span class="pro-deliv-msg ew-meta-note" style="color:#b91c1c;"></span>
                            <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">${replaceAllMode ? 'Replace All Drafts' : (isRevision ? 'Submit Revised Draft' : (remCount > 0 && subCount > 0 ? `Upload Next (${subCount}/${reqCount})` : 'Submit Draft'))}</button>
                        </div>
                    </form>`;

                const uploadArea = (isOffline || isApproved) ? '' : (isInReview && subCount >= reqCount
                    ? `<details style="margin-top:10px;border-top:1px dashed #e2e8f0;padding-top:8px;">
                        <summary style="cursor:pointer;font-size:12.5px;font-weight:700;color:#6e1111;">Replace / Resubmit All Drafts</summary>
                        ${formHtml(true)}
                       </details>`
                    : formHtml(false));

                return `<div class="ew-bc-deliv-card">
                    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px">
                        <div><strong>${esc(d.title)}</strong> <span class="ew-meta-note">(${esc(d.deliverableType)} · Due ${esc(d.dueDate || 'TBD')})</span></div>
                        <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                            ${countPill}
                            <span class="ew-badge" style="${badgeStyle}">${esc(st.replace(/_/g, ' '))} · Rev ${d.revisionCount}/${d.maxRevisions}</span>
                        </div>
                    </div>
                    ${(!isOffline && isInReview) ? `<div style="margin-top:6px;padding:7px 10px;border-radius:8px;background:#fffbeb;border:1px solid #fde68a;color:#92400e;font-size:12px;font-weight:700;">⏳ All ${reqCount} item(s) submitted — waiting for Brand review &amp; approval.</div>` : ''}
                    ${(!isOffline && isPartial) ? `<div style="margin-top:6px;padding:7px 10px;border-radius:8px;background:#eff6ff;border:1px solid #93c5fd;color:#1e40af;font-size:12px;font-weight:700;">📤 ${subCount} of ${reqCount} item(s) saved. Upload ${remCount} more to send for Brand review.</div>` : ''}
                    ${(!isOffline && isRevision) ? `<div style="margin-top:6px;padding:7px 10px;border-radius:8px;background:#fef2f2;border:1px solid #fecaca;color:#991b1b;font-size:12px;font-weight:700;">✎ Revision requested — review feedback below and submit updated draft(s).</div>` : ''}
                    ${slotsHtml}
                    ${fb ? `<div style="margin-top:6px">${fb}</div>` : ''}
                    ${uploadArea}
                </div>`;
            }).join('');

            box.querySelectorAll('.pro-deliv-rm-btn').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    btn.disabled = true;
                    try {
                        await api(`/api/professional/brand-contracts/${contractId}/deliverables/${btn.dataset.delivId}/remove-item`, {
                            method: 'POST',
                            body: JSON.stringify({ index: Number(btn.dataset.itemIdx || 1) })
                        });
                        await loadProDeliverables(contractId);
                    } catch (err) {
                        alert(err.message);
                        btn.disabled = false;
                    }
                });
            });

            box.querySelectorAll('.pro-deliv-form').forEach((form) => {
                form.addEventListener('submit', async (e) => {
                    e.preventDefault();
                    const did = form.dataset.delivId;
                    const reqCount = Math.max(1, Number(form.dataset.reqCount || 1));
                    const replaceAll = form.dataset.replaceAll === '1';
                    const fileList = Array.from(form.elements.files?.files || []);
                    const urlRaw = (form.elements.draftMediaUrls?.value || '').trim();
                    const urlLines = urlRaw ? urlRaw.split(/[\r\n,]+/).map((s) => s.trim()).filter(Boolean) : [];
                    const captionText = (form.elements.captionText?.value || '').trim();
                    const creatorNotes = (form.elements.creatorNotes?.value || '').trim();
                    const msgEl = form.querySelector('.pro-deliv-msg');
                    const btn = form.querySelector('button[type="submit"]');
                    if (msgEl) msgEl.textContent = '';
                    if (!fileList.length && !urlLines.length) {
                        if (msgEl) msgEl.textContent = 'Please upload file(s) or paste preview link(s).';
                        return;
                    }
                    const origTxt = btn ? btn.textContent : 'Submit Draft';
                    if (btn) { btn.disabled = true; btn.textContent = fileList.length ? 'Uploading...' : 'Submitting...'; }
                    try {
                        let updated;
                        if (fileList.length) {
                            const fd = new FormData();
                            fileList.forEach((f) => fd.append('files', f));
                            if (urlLines.length) fd.append('draftMediaUrls', urlLines.join('\n'));
                            fd.append('captionText', captionText);
                            fd.append('creatorNotes', creatorNotes);
                            fd.append('replaceAll', replaceAll ? 'true' : 'false');
                            const jwt = getJwt();
                            const r = await fetch(`/api/professional/brand-contracts/${contractId}/deliverables/${did}/submit-upload`, {
                                method: 'POST',
                                credentials: 'same-origin',
                                headers: jwt ? { Authorization: 'Bearer ' + jwt } : {},
                                body: fd
                            });
                            updated = await r.json().catch(() => ({}));
                            if (!r.ok) throw new Error(updated.message || updated.detail || 'Upload failed');
                        } else {
                            updated = await api(`/api/professional/brand-contracts/${contractId}/deliverables/${did}/submit`, {
                                method: 'POST',
                                body: JSON.stringify({ draftMediaUrls: urlLines, captionText, creatorNotes, replaceAll })
                            });
                        }
                        if (typeof window.showToast === 'function') {
                            const sc = Number(updated?.submittedCount || 0);
                            const rc = Number(updated?.requiredCount || reqCount);
                            window.showToast(sc >= rc
                                ? `All ${rc} item(s) submitted for Brand review!`
                                : `Saved ${sc} of ${rc} item(s)! Upload ${rc - sc} more to send for Brand review.`);
                        }
                        await loadProDeliverables(contractId);
                    } catch (err) {
                        if (btn) { btn.disabled = false; btn.textContent = origTxt; }
                        if (msgEl) msgEl.textContent = err.message || 'Could not submit draft.';
                    }
                });
            });
        } catch (err) {
            box.innerHTML = `<div class="ew-meta-note">${esc(err.message)}</div>`;
        }
    }

    function bindViewerEvents(c) {
        let hasDrawn = false;
        const canvas = document.getElementById('bcSigCanvas');
        if (canvas) {
            const ctx = canvas.getContext('2d');
            const fillWhiteCanvas = () => {
                ctx.fillStyle = '#ffffff';
                ctx.fillRect(0, 0, canvas.width, canvas.height);
            };
            fillWhiteCanvas();
            ctx.lineWidth = 2.5;
            ctx.lineCap = 'round';
            ctx.strokeStyle = '#0f172a';
            let drawing = false;
            const pos = (e) => {
                const r = canvas.getBoundingClientRect();
                return { x: (e.clientX - r.left) * (canvas.width / r.width), y: (e.clientY - r.top) * (canvas.height / r.height) };
            };
            canvas.addEventListener('pointerdown', (e) => { drawing = true; hasDrawn = true; const p = pos(e); ctx.beginPath(); ctx.moveTo(p.x, p.y); });
            canvas.addEventListener('pointermove', (e) => { if (!drawing) return; const p = pos(e); ctx.lineTo(p.x, p.y); ctx.stroke(); });
            window.addEventListener('pointerup', () => { drawing = false; });
            document.getElementById('bcSigClearBtn')?.addEventListener('click', () => {
                ctx.clearRect(0, 0, canvas.width, canvas.height);
                fillWhiteCanvas();
                hasDrawn = false;
            });
        }

        document.getElementById('bcSigTypeBtn')?.addEventListener('click', () => { sigMode = 'TYPED'; renderDetail(c); });
        document.getElementById('bcSigDrawBtn')?.addEventListener('click', () => { sigMode = 'DRAWN'; renderDetail(c); });

        document.getElementById('bcAcceptSignBtn')?.addEventListener('click', async () => {
            const msgEl = document.getElementById('bcActionMsg');
            const sigData = sigMode === 'DRAWN'
                ? (hasDrawn ? canvas.toDataURL('image/png') : '')
                : (document.getElementById('bcSigTypedInput')?.value || '').trim();
            if (!sigData) {
                if (msgEl) msgEl.textContent = sigMode === 'DRAWN' ? 'Please draw your signature first.' : 'Please type your full name to sign.';
                return;
            }
            try {
                await api(`/api/professional/brand-contracts/${c.id}/sign`, {
                    method: 'POST',
                    body: JSON.stringify({ signatureType: sigMode, signatureData: sigData })
                });
                await loadContracts();
                window.__ewReloadProBrandsBridge?.();
            } catch (err) {
                if (msgEl) msgEl.textContent = err.message;
            }
        });

        document.getElementById('bcRequestChangesBtn')?.addEventListener('click', async () => {
            const msgEl = document.getElementById('bcActionMsg');
            const comment = (document.getElementById('bcRevisionInput')?.value || '').trim();
            if (!comment) {
                if (msgEl) msgEl.textContent = 'Please enter a revision comment.';
                return;
            }
            try {
                await api(`/api/professional/brand-contracts/${c.id}/request-changes`, {
                    method: 'POST',
                    body: JSON.stringify({ comment })
                });
                await loadContracts();
            } catch (err) {
                if (msgEl) msgEl.textContent = err.message;
            }
        });

        document.querySelectorAll('[data-bc-view-dispute]').forEach((btn) => {
            btn.addEventListener('click', () => {
                window.EWDisputeCenter?.openCaseModal(btn.dataset.bcViewDispute);
            });
        });
        document.getElementById('bcConfirmProductBtn')?.addEventListener('click', async (e) => {
            const btn = e.currentTarget;
            btn.disabled = true;
            btn.textContent = 'Starting Countdown...';
            try {
                await api(`/api/professional/shipments/${btn.dataset.shipId}/confirm-received`, { method: 'POST' });
                await loadContracts();
                window.__ewReloadBrandBridgeShipments?.();
                window.EWPlatformHub?.refreshBadge?.();
            } catch (err) {
                alert(err.message);
                btn.disabled = false;
                btn.textContent = '✓ Confirm Product Received';
            }
        });

        document.getElementById('bcConfirmCashPaidBtn')?.addEventListener('click', async (e) => {
            const btn = e.currentTarget;
            const noteEl = document.getElementById('bcCashNoteInput');
            const msgEl = document.getElementById('bcCashActionMsg');
            const rem = Number(c.remainingAmount != null ? c.remainingAmount : (c.paymentAmount || 0));
            const confirmMsg = c.cashPaidByBrand
                ? `Brand marked ${money(c.cashPaidAmount || rem)} as Cash Paid. Confirm you received this cash to add it to your Payment Records?`
                : `Confirm you received ${money(rem)} in cash? It will be added to Payment Records once the Brand also clicks Cash Paid.`;
            if (!confirm(confirmMsg)) return;
            btn.disabled = true;
            const origTxt = btn.textContent;
            btn.textContent = 'Confirming...';
            if (msgEl) msgEl.textContent = '';
            try {
                const updated = await api(`/api/professional/brand-contracts/${c.id}/cash-paid`, {
                    method: 'POST',
                    body: JSON.stringify({ note: (noteEl?.value || '').trim() })
                });
                await loadContracts();
                window.loadAllMyPayments?.(false);
                if (updated?.fullyPaid) {
                    if (typeof window.showToast === 'function') window.showToast('Cash Paid mutually confirmed! Added to Payment Records.');
                } else {
                    if (typeof window.showToast === 'function') window.showToast('Cash Paid confirmed from your side. Waiting for Brand to confirm.');
                }
            } catch (err) {
                btn.disabled = false;
                btn.textContent = origTxt;
                if (msgEl) msgEl.textContent = err.message || 'Could not confirm Cash Paid.';
            }
        });

        document.getElementById('bcOpenMyPaymentsBtn')?.addEventListener('click', () => {
            closeDetailModal();
            document.querySelector('[data-view="my-payments"], [data-goto-view="my-payments"]')?.click();
        });
        document.getElementById('bcRefreshContractStatusBtn')?.addEventListener('click', loadContracts);
    }

    function renderPaymentSettlementCard(c) {
        const st = String(c.status || '').toUpperCase();
        const total = Number(c.paymentAmount || 0);
        const paid = Number(c.paidAmount || 0);
        const rem = Number(c.remainingAmount != null ? c.remainingAmount : Math.max(0, total - paid));

        if (st !== 'ACTIVE' && st !== 'COMPLETED') {
            return `<div style="padding:14px 16px;border-radius:14px;background:#f8fafc;border:1px solid #cbd5e1;color:#334155;margin-bottom:16px;font-size:13px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;">
                <div>
                    <strong>💳 Payment Settlement (Online Razorpay / Cash Paid)</strong>
                    <div style="margin-top:4px;color:#64748b;">Unlocks once both you and ${esc(c.brandName || 'the Brand')} sign &amp; countersign this agreement.${st === 'PROFESSIONAL_SIGNED' ? ' (Waiting for Brand countersignature.)' : ''}</div>
                </div>
                <button type="button" id="bcRefreshContractStatusBtn" class="ew-btn ew-btn-outline ew-btn-sm">↻ Refresh Status</button>
            </div>`;
        }

        if (c.fullyPaid) {
            const isCash = String(c.paymentMethodChosen || '').toUpperCase() === 'CASH';
            return `<div style="padding:14px 16px;border-radius:14px;background:#ecfdf5;border:1px solid #86efac;color:#166534;margin-bottom:16px;font-size:13px;">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;">
                    <div>
                        <strong>✓ Payment Completed &amp; Added to Payment Records</strong>
                        <div style="margin-top:4px;">Method: <strong>${isCash ? 'Cash Paid (Mutually Confirmed)' : `Online Payment (Razorpay${c.settledRazorpayPaymentId ? ' · ' + esc(c.settledRazorpayPaymentId) : ''})`}</strong> · Amount: <strong>${money(paid || total)}</strong></div>
                    </div>
                    <button type="button" id="bcOpenMyPaymentsBtn" class="ew-btn ew-btn-outline ew-btn-sm">View in My Payments →</button>
                </div>
            </div>`;
        }

        if (c.cashPaidByProfessional && !c.cashPaidByBrand) {
            return `<div style="padding:14px 16px;border-radius:14px;background:#eff6ff;border:1px solid #93c5fd;color:#1e40af;margin-bottom:16px;font-size:13px;">
                <strong>⏳ Cash Paid Confirmed by You — Awaiting Brand Confirmation</strong>
                <div style="margin-top:4px;color:#334155;">You confirmed Cash Paid (${money(c.cashPaidAmount || rem)}). As soon as <strong>${esc(c.brandName || 'the Brand')}</strong> also clicks <strong>Cash Paid</strong>, it will be added to both Payment Records.</div>
            </div>`;
        }

        const brandMarkedBanner = c.cashPaidByBrand
            ? `<div style="margin-top:8px;padding:10px 12px;border-radius:10px;background:#fffbeb;border:1px solid #f59e0b;color:#92400e;font-size:13px;">
                <strong>💵 ${esc(c.brandName || 'Brand')} marked ${money(c.cashPaidAmount || rem)} as Cash Paid!</strong>
                <div style="margin-top:3px;">Click <strong>Confirm Cash Paid</strong> below to mutually confirm receipt and immediately add this payment to your Payment Records.</div>
               </div>`
            : `<div style="margin-top:6px;color:#475569;font-size:12.5px;">
                Two payment options are active after agreement: <strong>Online Payment (Razorpay)</strong> initiated by the Brand (added to Payment Records only on verified success), or <strong>Cash Paid</strong> (added to Payment Records once mutually confirmed by both Brand and you).
               </div>`;

        return `<div style="padding:14px 16px;border-radius:14px;background:#fffdf9;border:1px solid rgba(139,26,26,0.22);border-top:3px solid ${c.cashPaidByBrand ? '#d97706' : '#15803d'};color:#1c100f;margin-bottom:16px;font-size:13px;">
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                <strong style="color:#6e1111;">💳 Payment Settlement — Online (Razorpay) or Cash Paid</strong>
                <span class="ew-badge">${paid > 0 ? `Paid ${money(paid)} · Due ${money(rem)}` : `Agreed: ${money(total)}`}</span>
            </div>
            ${brandMarkedBanner}
            <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;margin-top:10px;">
                <input id="bcCashNoteInput" class="ew-input" type="text" placeholder="Optional cash receipt note (e.g., Received cash on shoot day)" style="flex:1;min-width:200px;">
                <button type="button" id="bcConfirmCashPaidBtn" class="ew-btn ew-btn-primary ew-btn-sm" style="background:#15803d;border-color:#15803d;">💵 ${c.cashPaidByBrand ? 'Confirm Cash Paid &amp; Add to Payment Records' : 'Cash Paid (Confirm Received)'}</button>
            </div>
            <div id="bcCashActionMsg" class="ew-meta-note" style="margin-top:6px;color:#b91c1c;"></div>
        </div>`;
    }

    function formatCountdown(targetIso) {
        if (!targetIso) return '';
        const diff = new Date(targetIso).getTime() - Date.now();
        if (Number.isNaN(diff)) return '';
        if (diff <= 0) return 'Due today';
        const days = Math.floor(diff / 86400000);
        const hrs = Math.floor((diff % 86400000) / 3600000);
        return `${days}d ${hrs}h remaining`;
    }

    function renderContractShipmentBox(c) {
        const s = c.shipment;
        if (!c.requiresPhysicalShipment && !s) return '';
        if (!s) {
            return `<div style="padding:12px 14px;border-radius:12px;background:#eff6ff;border:1px solid #bfdbfe;color:#1e40af;margin-bottom:14px;font-size:13px">
                <strong>📦 Physical Product Seeding Required</strong>
                <div style="margin-top:4px;color:#4a2c2a">${c.professionalSignedAt ? 'Your saved shipping details are unlocked for the Brand. Awaiting dispatch.' : 'Sign this contract to securely unlock your shipping address for the Brand.'}</div>
            </div>`;
        }
        const stLabel = String(s.status || 'PENDING_DISPATCH').replace(/_/g, ' ');
        const isDelivered = s.status === 'DELIVERED';
        const confirmed = Boolean(s.confirmedReceivedAt);
        return `<div style="padding:14px 16px;border-radius:14px;background:#fffdf9;border:1px solid rgba(139,26,26,0.18);border-top:3px solid ${confirmed ? '#15803d' : (isDelivered ? '#d97706' : '#2563eb')};color:#4a2c2a;margin-bottom:16px;box-shadow:0 4px 14px rgba(139,26,26,0.06)">
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap">
                <strong style="color:#8b1a1a">📦 Product Seeding &amp; Delivery Tracker</strong>
                <span class="ew-badge">${esc(stLabel)}</span>
            </div>
            <div style="font-size:12.5px;margin-top:6px;line-height:1.5;color:#6b4440">
                <b style="color:#4a2c2a">Product / SKU:</b> ${esc(s.productNameSku || 'Pending Brand entry')} &bull;
                <b style="color:#4a2c2a">Courier:</b> ${esc(s.courierPartner || 'TBD')} &bull;
                <b style="color:#4a2c2a">Tracking ID:</b> ${esc(s.trackingId || 'TBD')}
                ${s.trackingUrl ? ` &bull; <a href="${esc(s.trackingUrl)}" target="_blank" rel="noopener" style="color:#b91c1c;font-weight:700;text-decoration:underline">Track Package ↗</a>` : ''}
            </div>
            ${confirmed
                ? `<div style="margin-top:8px;font-size:12.5px;color:#065f46;background:#ecfdf5;border:1px solid #a7f3d0;border-radius:8px;padding:7px 10px;font-weight:700">▶ Content Creation Countdown Active (${esc(formatCountdown(s.countdownTargetAt))}) · Target: ${esc(String(s.countdownTargetAt || '').slice(0, 10))}</div>`
                : (isDelivered
                    ? `<div style="margin-top:10px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;background:#fffbeb;border:1px solid #fcd34d;border-radius:8px;padding:8px 10px">
                        <span style="font-size:12.5px;color:#92400e;font-weight:700">📬 Package Delivered! Click below to start your content creation countdown.</span>
                        <button type="button" id="bcConfirmProductBtn" data-ship-id="${s.id}" class="ew-btn ew-btn-primary ew-btn-sm">✓ Confirm Product Received</button>
                       </div>`
                    : `<div style="margin-top:8px;font-size:12.5px;color:#1e40af;background:#eff6ff;border:1px solid #bfdbfe;border-radius:8px;padding:7px 10px;font-weight:700">⏸ Content submission deadline is PAUSED while the product is in transit.</div>`)}
        </div>`;
    }

    document.getElementById('brand-contracts-refresh')?.addEventListener('click', loadContracts);
    document.getElementById('brand-contracts-search')?.addEventListener('input', renderList);
    document.querySelectorAll('#brand-contracts-filters [data-bc-filter]').forEach((btn) => {
        btn.addEventListener('click', () => {
            statusFilter = btn.dataset.bcFilter || 'ALL';
            document.querySelectorAll('#brand-contracts-filters [data-bc-filter]').forEach((b) => b.classList.toggle('active', b === btn));
            renderList();
        });
    });
    document.querySelector('.ew-nav-item[data-view="contracts"]')?.addEventListener('click', loadContracts);
    document.querySelector('[data-contracts-tab="brand"]')?.addEventListener('click', loadContracts);

    async function openContract(contractId, fallbackTitle) {
        await loadContracts();
        const hint = String(fallbackTitle || '').trim();
        const codeMatch = hint.toUpperCase().match(/EW-CON-\d+/);
        const codeHint = codeMatch ? codeMatch[0] : '';
        const hintLower = hint.toLowerCase();
        const found = (contractId ? contracts.find((c) => String(c.id) === String(contractId)) : null)
            || (codeHint ? contracts.find((c) => String(c.contractCode || '').toUpperCase() === codeHint) : null)
            || (hintLower ? contracts.find((c) => String(c.title || '').toLowerCase().includes(hintLower) || hintLower.includes(String(c.title || '').toLowerCase().slice(0, 18))) : null)
            || contracts.find((c) => c.status === 'PENDING_SIGNATURE' || c.status === 'CHANGES_REQUESTED');
        if (found) renderDetail(found);
    }

    window.ewProBrandContracts = { load: loadContracts, open: openContract };
    window.__ewOnDisputeResolved = () => loadContracts();
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', loadContracts);
    } else {
        setTimeout(loadContracts, 350);
    }
})();
