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

    async function api(url, opts = {}) {
        const res = await fetch(url, {
            credentials: 'same-origin',
            headers: { 'Content-Type': 'application/json', ...(opts.headers || {}) },
            ...opts
        });
        const data = await res.json().catch(() => ({}));
        if (!res.ok) throw new Error(data.message || data.error || `Request failed (${res.status})`);
        return data;
    }

    function statusBadge(c) {
        const s = String(c.status || 'PENDING_SIGNATURE');
        const colors = {
            PENDING_SIGNATURE: ['rgba(245, 158, 11, 0.22)', '#fde68a', 'rgba(253, 230, 138, 0.42)'],
            CHANGES_REQUESTED: ['rgba(220, 38, 38, 0.26)', '#fecaca', 'rgba(252, 165, 165, 0.45)'],
            PROFESSIONAL_SIGNED: ['rgba(59, 130, 246, 0.24)', '#bfdbfe', 'rgba(147, 197, 253, 0.42)'],
            ACTIVE: c.expiringSoon
                ? ['rgba(245, 158, 11, 0.22)', '#fde68a', 'rgba(253, 230, 138, 0.42)']
                : ['rgba(16, 185, 129, 0.22)', '#6ee7b7', 'rgba(110, 231, 183, 0.42)'],
            EXPIRED: ['rgba(244, 63, 94, 0.24)', '#fda4af', 'rgba(253, 164, 175, 0.42)'],
            CANCELLED: ['rgba(148, 163, 184, 0.18)', '#e2e8f0', 'rgba(203, 213, 225, 0.30)']
        };
        const [bg, fg, bd] = colors[s] || ['rgba(148, 163, 184, 0.18)', '#e2e8f0', 'rgba(203, 213, 225, 0.30)'];
        const label = s === 'ACTIVE' && c.expiringSoon ? 'ACTIVE · EXPIRING SOON' : s.replace(/_/g, ' ');
        const freezeTag = c.disputeFrozen
            ? ' <span class="ew-bc-pill" style="display:inline-block;padding:3px 9px;border-radius:999px;font-size:11px;font-weight:800;background:rgba(220,38,38,0.28);color:#fecaca;border:1px solid rgba(252,165,165,0.45);">🔒 DISPUTE FROZEN</span>'
            : '';
        const shipTag = c.requiresPhysicalShipment
            ? ' <span class="ew-bc-pill" style="display:inline-block;padding:3px 9px;border-radius:999px;font-size:11px;font-weight:700;background:rgba(59,130,246,0.22);color:#bfdbfe;border:1px solid rgba(147,197,253,0.42);">📦 Physical Shipment</span>'
            : '';
        return `<span class="ew-bc-pill" style="background:${bg};color:${fg};border:1px solid ${bd}">${esc(label)}</span>${freezeTag}${shipTag}`;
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
            <div style="padding:8px;border-radius:8px;background:rgba(220,38,38,0.16);border:1px solid rgba(255,214,170,0.22);margin-top:6px;font-size:12.5px;color:#f3e6e0">
                <strong>${esc(cm.authorName)}</strong> <span class="ew-meta-note">${esc(String(cm.createdAt || '').replace('T', ' ').slice(0, 16))}</span>
                <div>${esc(cm.comment)}</div>
            </div>
        `).join('') || '<div class="ew-meta-note">No revision comments yet.</div>';

        const historyHtml = (c.activityHistory || []).slice().reverse().map((h) => `
            <div class="ew-bc-timeline-item">
                <strong>${esc(h.action)}</strong> · <span style="color:#fde68a">${esc(h.actor)}</span>
                <div class="ew-meta-note">${esc(String(h.timestamp || '').replace('T', ' ').slice(0, 16))}</div>
                ${h.note ? `<div style="margin-top:2px;color:#f3dcd4;">${esc(h.note)}</div>` : ''}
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
        const canDispute = !activeDsp && (c.status === 'ACTIVE' || c.status === 'PROFESSIONAL_SIGNED');
        const disputeBanner = activeDsp
            ? `<div class="ew-bc-dispute-banner">
                <div><strong>🔒 Dispute Frozen (${esc(activeDsp.caseCode)} · ${esc(activeDsp.status.replace('_', ' '))}):</strong> Active payout releases &amp; cancellations are locked pending Admin mediation.</div>
                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-bc-view-dispute="${activeDsp.id}">Inspect Case File</button>
              </div>`
            : '';

        const heroLogoUrl = String(c.companyLogoPath || c.brandLogoUrl || '').trim();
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
                            ${canDispute ? `<button type="button" id="bcRaiseDisputeBtn" class="ew-btn ew-btn-outline ew-btn-sm" style="border-color:#fda4af;color:#ffe4e6">⚖ Raise Dispute</button>` : ''}
                            ${activeDsp ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-bc-view-dispute="${activeDsp.id}">⚖ View Dispute (${esc(activeDsp.caseCode)})</button>` : ''}
                            <a class="ew-btn ew-btn-outline ew-btn-sm" href="/api/professional/brand-contracts/${c.id}/pdf" download="contract-${esc(c.contractCode || c.id)}.pdf">⬇ Download PDF</a>
                        </div>
                    </div>
                    <div class="ew-bc-body">
                        ${disputeBanner}
                        <div class="ew-bc-kpi-strip">
                            <div class="ew-bc-kpi"><div class="ew-bc-kpi-label">Start Date</div><div class="ew-bc-kpi-val">${esc(c.startDate || 'TBD')}</div></div>
                            <div class="ew-bc-kpi"><div class="ew-bc-kpi-label">End Date</div><div class="ew-bc-kpi-val">${esc(c.endDate || 'TBD')}</div></div>
                            <div class="ew-bc-kpi"><div class="ew-bc-kpi-label">Compensation</div><div class="ew-bc-kpi-val" style="color:#fde68a;">${money(c.paymentAmount)}</div></div>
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
                        <hr style="margin:18px 0;border:0;border-top:1px solid rgba(255,214,170,0.20)">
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

                        <hr style="margin:16px 0;border:0;border-top:1px solid rgba(255,214,170,0.20)">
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
            const banner = res.allApproved
                ? `<div style="padding:10px 12px;border-radius:10px;background:rgba(16,185,129,0.20);border:1px solid rgba(110,231,183,0.42);color:#a7f3d0;font-size:13px;margin-bottom:10px"><strong>✓ All Deliverables Approved!</strong> Contract deliverables are complete.</div>`
                : '';
            box.innerHTML = banner + items.map((d) => {
                const fb = (d.feedbackComments || []).map((f) =>
                    `<div style="padding:5px 8px;border-radius:6px;background:rgba(220,38,38,0.18);border:1px solid rgba(252,165,165,0.30);color:#fecaca;margin-top:4px;font-size:12px">${f.timestampMarker ? `<strong style="color:#fde68a">[${esc(f.timestampMarker)}]</strong> ` : ''}<strong>${esc(f.authorName)}:</strong> ${esc(f.comment)}</div>`
                ).join('');
                const canSubmit = d.status !== 'APPROVED';
                return `<div class="ew-bc-deliv-card">
                    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px">
                        <div><strong>${esc(d.title)}</strong> <span class="ew-meta-note">(${esc(d.deliverableType)} · Due ${esc(d.dueDate || 'TBD')})</span></div>
                        <span class="ew-badge">${esc(d.status.replace(/_/g, ' '))} · Rev ${d.revisionCount}/${d.maxRevisions}</span>
                    </div>
                    ${d.draftMediaUrl ? `<div class="ew-meta-note" style="margin-top:6px">Submitted Draft: <a href="${esc(d.draftMediaUrl)}" target="_blank" rel="noopener">${esc(d.draftMediaUrl)}</a></div>` : ''}
                    ${fb ? `<div style="margin-top:6px">${fb}</div>` : ''}
                    ${canSubmit ? `
                    <form class="pro-deliv-form" data-deliv-id="${d.id}" style="display:grid;gap:8px;margin-top:10px">
                        <div style="display:flex;gap:8px;flex-wrap:wrap">
                            <input type="url" name="draftMediaUrl" class="ew-input" placeholder="Paste preview link (YouTube / Drive / MP4)..." style="flex:1;min-width:180px">
                            <input type="file" name="file" accept="video/*,image/*" style="font-size:12px">
                        </div>
                        <input type="text" name="captionText" class="ew-input" placeholder="Caption text..." value="${esc(d.captionText || '')}">
                        <input type="text" name="creatorNotes" class="ew-input" placeholder="Creator notes for Brand reviewer..." value="${esc(d.creatorNotes || '')}">
                        <div style="display:flex;justify-content:flex-end">
                            <button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">Submit Draft</button>
                        </div>
                    </form>` : ''}
                </div>`;
            }).join('');

            box.querySelectorAll('.pro-deliv-form').forEach((form) => {
                form.addEventListener('submit', async (e) => {
                    e.preventDefault();
                    const did = form.dataset.delivId;
                    const file = form.elements.file?.files?.[0];
                    const url = (form.elements.draftMediaUrl?.value || '').trim();
                    const captionText = (form.elements.captionText?.value || '').trim();
                    const creatorNotes = (form.elements.creatorNotes?.value || '').trim();
                    try {
                        if (file) {
                            const fd = new FormData();
                            fd.append('file', file);
                            fd.append('captionText', captionText);
                            fd.append('creatorNotes', creatorNotes);
                            const r = await fetch(`/api/professional/brand-contracts/${contractId}/deliverables/${did}/submit-upload`, {
                                method: 'POST', credentials: 'same-origin', body: fd
                            });
                            if (!r.ok) { const err = await r.json().catch(() => ({})); throw new Error(err.message || 'Upload failed'); }
                        } else {
                            await api(`/api/professional/brand-contracts/${contractId}/deliverables/${did}/submit`, {
                                method: 'POST', body: JSON.stringify({ draftMediaUrl: url, captionText, creatorNotes })
                            });
                        }
                        await loadProDeliverables(contractId);
                    } catch (err) {
                        alert(err.message);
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
                // Sync signed status back to linked brand invitation workflowStateJson
                try {
                    const invs = await api('/api/professional/brand-invitations');
                    const matched = (Array.isArray(invs) ? invs : []).filter((inv) =>
                        String(inv.contractId || '') === String(c.id) ||
                        (inv.contractRequired && String(inv.brandId || '') === String(c.brandId || '') && String(c.title || '').includes(String(inv.campaignTitle || '')))
                    );
                    await Promise.all(matched.map((inv) => {
                        let wf = {};
                        try { wf = inv.workflowStateJson ? JSON.parse(inv.workflowStateJson) : {}; } catch (_) {}
                        wf.contractStatus = 'SIGNED';
                        wf.contractSigned = true;
                        wf.contractSignedAt = new Date().toISOString();
                        return api(`/api/professional/brand-invitations/${inv.id}/workflow`, {
                            method: 'PATCH',
                            body: JSON.stringify({ workflowStateJson: JSON.stringify(wf) })
                        }).catch(() => {});
                    }));
                } catch (_) {}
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

        document.getElementById('bcRaiseDisputeBtn')?.addEventListener('click', () => {
            window.EWDisputeCenter?.openRaiseModal({
                role: 'PROFESSIONAL',
                contractId: c.id,
                title: `${c.contractCode || ('#' + c.id)} · ${c.title} (${c.brandName})`,
                onSuccess: loadContracts
            });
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
        const found = (contractId ? contracts.find((c) => String(c.id) === String(contractId)) : null)
            || (fallbackTitle ? contracts.find((c) => String(c.title || '').toLowerCase().includes(String(fallbackTitle).toLowerCase())) : null)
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
