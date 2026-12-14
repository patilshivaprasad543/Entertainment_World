(() => {
    const esc = (v) => String(v ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

    async function api(url, options = {}) {
        const res = await fetch(url, { credentials: 'same-origin', ...options });
        const ct = res.headers.get('content-type') || '';
        const data = ct.includes('application/json') ? await res.json().catch(() => ({})) : null;
        if (!res.ok) throw new Error(data?.message || `Request failed (${res.status})`);
        return data ?? res;
    }

    let cachedArtistContracts = [];
    let cachedCastingContracts = [];
    let cachedMoviePromos = [];
    let mpFilter = 'ALL';
    let mcFilter = 'ALL';
    let ecFilter = 'ALL';
    let mcSource = 'ALL';
    window.__ewContractsStore = window.__ewContractsStore || { MOVIE: [], EVENT: [], BRAND: [] };

    function renderMoviePromotionsModule() {
        const listEl = document.getElementById('movie-promotions-list');
        const badgeEl = document.getElementById('movie-promotions-nav-badge');
        const allItems = Array.isArray(cachedMoviePromos) ? cachedMoviePromos : [];
        const pendingCount = allItems.filter((m) => String(m.status || '').toUpperCase() === 'REQUEST_SENT').length;
        if (badgeEl) badgeEl.textContent = String(pendingCount > 0 ? pendingCount : allItems.length);
        if (!listEl) return;

        const q = (document.getElementById('movie-promotions-search')?.value || '').trim().toLowerCase();
        const filtered = allItems.filter((m) => {
            const st = String(m.status || '').toUpperCase();
            const paySt = String(m.paymentStatus || '').toUpperCase();
            if (mpFilter === 'PENDING' && st !== 'REQUEST_SENT') return false;
            if (mpFilter === 'ACTIVE' && !['ACCEPTED', 'CHANGES_REQUESTED', 'DRAFT_SUBMITTED', 'APPROVED_LIVE'].includes(st)) return false;
            if (mpFilter === 'PAID' && !['ESCROW_FUNDED', 'RELEASED'].includes(paySt)) return false;
            if (mpFilter === 'COMPLETED' && st !== 'COMPLETED') return false;
            if (q && ![m.movieTitle, m.companyName, m.deliverables, m.targetLanguage, m.customBrief, m.mandatoryHashtags, st, paySt].join(' ').toLowerCase().includes(q)) return false;
            return true;
        });

        if (!filtered.length) {
            listEl.innerHTML = '<div class="ew-panel"><p class="ew-app-meta" style="margin:0;">No movie promotion requests match your filter yet.</p></div>';
            return;
        }

        listEl.innerHTML = filtered.map((m) => {
            const paySt = String(m.paymentStatus || 'UNPAID').toUpperCase();
            const isEscrow = paySt === 'ESCROW_FUNDED';
            const isReleased = paySt === 'RELEASED';
            const payBadgeStyle = isReleased
                ? 'background:#dcfce7;color:#166534;font-weight:700;'
                : (isEscrow ? 'background:#dbeafe;color:#1d4ed8;font-weight:700;' : '');
            const payLabel = isReleased
                ? '✓ Payment Released'
                : (isEscrow ? '💳 Escrow Funded (Payment Secured)' : paySt.replaceAll('_', ' '));
            return `
            <article class="ew-panel ew-bridge-row" style="${m.isBoosted ? 'border:2px solid #f59e0b;background:#fffbeb;' : ''}">
                <div class="ew-bridge-row-info">
                    <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;margin-bottom:4px;">
                        ${m.isBoosted ? '<span class="ew-badge" style="background:#f59e0b;color:#fff;font-weight:800;">★ URGENT FEATURED</span>' : ''}
                        <span class="ew-badge audition">${esc(String(m.status || '').replaceAll('_', ' '))}</span>
                        <span class="ew-badge" style="${payBadgeStyle}">${esc(payLabel)}</span>
                    </div>
                    <strong>${esc(m.movieTitle)}</strong> <span class="ew-app-meta">(${esc(m.companyName)} • ${esc(m.deliverables)})</span>
                    <div class="ew-app-meta" style="margin-top:4px;">Offer: <strong>₹${Number(m.offerAmount || 0).toLocaleString('en-IN')}</strong> (${esc(m.offerType)}) ${m.targetLanguage ? `• ${esc(m.targetLanguage)}` : ''}</div>
                    ${(isEscrow || isReleased) && m.razorpayPaymentId ? `<div class="ew-app-meta" style="color:#059669;font-weight:600;">Razorpay Payment ID: ${esc(m.razorpayPaymentId)}</div>` : ''}
                    ${m.customBrief ? `<div class="ew-app-meta">${esc(m.customBrief)}</div>` : ''}
                    ${m.mandatoryHashtags ? `<div class="ew-app-meta" style="color:#be123c;"><strong>Hashtags:</strong> ${esc(m.mandatoryHashtags)}</div>` : ''}
                    ${m.revisionNotes ? `<div class="ew-app-meta" style="color:#b91c1c;"><strong>Revision Note:</strong> ${esc(m.revisionNotes)}</div>` : ''}
                    ${m.draftUrl ? `<div class="ew-app-meta"><strong>Draft Link:</strong> <a href="${esc(m.draftUrl)}" target="_blank" rel="noopener noreferrer">${esc(m.draftUrl)} ↗</a></div>` : ''}
                    ${m.livePostUrl ? `<div class="ew-app-meta"><strong>Live Post:</strong> <a href="${esc(m.livePostUrl)}" target="_blank" rel="noopener noreferrer">${esc(m.livePostUrl)} ↗</a></div>` : ''}
                    ${m.contractExpiryDate ? `<div class="ew-app-meta"><strong>Contract Expiry:</strong> ${esc(m.contractExpiryDate)} ${m.contractExpired ? '<span class="ew-badge" style="background:#dcfce7;color:#166534;">Expired · Delete Unlocked</span>' : '<span class="ew-badge" style="background:#fef3c7;color:#92400e;">Active</span>'}</div>` : ''}
                    ${m.posterOrMediaKitUrl ? `<div style="margin-top:4px;"><a href="${esc(m.posterOrMediaKitUrl)}" target="_blank" rel="noopener noreferrer" class="ew-app-meta">Open Poster / Media Kit ↗</a></div>` : ''}
                </div>
                <div class="ew-bridge-row-actions">
                    ${m.status === 'REQUEST_SENT' ? `
                        <button type="button" class="ew-btn ew-btn-primary ew-btn-sm mp-mod-resp" data-id="${m.id}" data-act="ACCEPT">Accept</button>
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm mp-mod-resp" data-id="${m.id}" data-act="DECLINE">Decline</button>
                    ` : ''}
                    ${['ACCEPTED', 'CHANGES_REQUESTED', 'DRAFT_SUBMITTED', 'APPROVED_LIVE'].includes(m.status) ? `
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm mp-mod-draft" data-id="${m.id}" data-cur="${esc(m.draftUrl || '')}">Submit Draft / Live Link</button>
                    ` : ''}
                    ${(m.draftUrl || m.livePostUrl) ? (m.canDeleteVideo
                        ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm mp-mod-del" data-id="${m.id}" style="color:#be123c;border-color:#fecdd3;">Delete Promotion Video</button>`
                        : `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" disabled title="${esc(m.contractExpiryDate ? 'Locked until contract expiry ' + m.contractExpiryDate : 'Contract expiry date not set')}">${esc(m.contractExpiryDate ? 'Delete Locked until ' + m.contractExpiryDate : 'Delete Locked (No Expiry)')}</button>`) : ''}
                </div>
            </article>`;
        }).join('');

        listEl.querySelectorAll('.mp-mod-resp').forEach((b) => b.addEventListener('click', async () => {
            b.disabled = true;
            try {
                await api(`/api/professional/movie-promotions/${b.dataset.id}/respond`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ action: b.dataset.act })
                });
                await loadLiveAuditionsAndContracts();
            } catch (err) {
                b.disabled = false;
                alert(err.message || 'Could not update movie promotion response.');
            }
        }));
        listEl.querySelectorAll('.mp-mod-draft').forEach((b) => b.addEventListener('click', async () => {
            const draftUrl = prompt('Paste your Draft Video / Reel Review Link:', b.dataset.cur || 'https://drive.google.com/...');
            if (draftUrl === null) return;
            const livePostUrl = prompt('Live Post URL (leave blank if still in draft review):', '') || '';
            b.disabled = true;
            try {
                await api(`/api/professional/movie-promotions/${b.dataset.id}/submit-deliverable`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ draftUrl: draftUrl.trim(), livePostUrl: livePostUrl.trim() })
                });
                await loadLiveAuditionsAndContracts();
            } catch (err) {
                b.disabled = false;
                alert(err.message || 'Could not submit deliverable.');
            }
        }));
        listEl.querySelectorAll('.mp-mod-del').forEach((b) => b.addEventListener('click', async () => {
            if (!confirm('Delete your promotion video link(s) for this expired contract?')) return;
            b.disabled = true;
            try {
                await api(`/api/professional/movie-promotions/${b.dataset.id}/video`, { method: 'DELETE' });
                await loadLiveAuditionsAndContracts();
            } catch (err) {
                b.disabled = false;
                alert(err.message || 'Could not delete promotion video.');
            }
        }));
    }

    document.getElementById('movie-promotions-filters')?.addEventListener('click', (e) => {
        const chip = e.target.closest('[data-mp-filter]');
        if (!chip) return;
        document.querySelectorAll('#movie-promotions-filters .ew-chip').forEach((c) => c.classList.remove('active'));
        chip.classList.add('active');
        mpFilter = chip.dataset.mpFilter || 'ALL';
        renderMoviePromotionsModule();
    });
    document.getElementById('movie-promotions-search')?.addEventListener('input', renderMoviePromotionsModule);
    document.getElementById('movie-promotions-refresh')?.addEventListener('click', loadLiveAuditionsAndContracts);
    document.querySelector('[data-view="movie-promotions"]')?.addEventListener('click', () => {
        loadLiveAuditionsAndContracts();
    });

    function renderRoleOffersModule(offers) {
        const panel = document.getElementById('pro-role-offers-panel');
        if (!panel) return;
        const list = Array.isArray(offers) ? offers : [];
        if (!list.length) {
            panel.hidden = true;
            panel.innerHTML = '';
            return;
        }
        panel.hidden = false;
        const pending = list.filter((o) => String(o.status || '').toUpperCase() === 'OFFER_SENT').length;
        panel.innerHTML = `
            <div class="ew-section-head">
                <h2 class="ew-section-title">Formal Role Offers from Movie Productions</h2>
                <span class="ew-meta-note">${pending} Pending • ${list.length} Total</span>
            </div>
            <div class="ew-grid-2">
                ${list.map((o) => {
                    const st = String(o.status || '').toUpperCase();
                    const isPending = st === 'OFFER_SENT';
                    const isAccepted = ['OFFER_ACCEPTED', 'CONFIRMED', 'CONTRACT_SIGNED'].includes(st);
                    const dateRange = o.selectedShootingDates
                        ? o.selectedShootingDates.split(',').map((s) => s.trim()).filter(Boolean).join(', ')
                        : (o.shootingStartDate
                            ? (o.shootingEndDate && o.shootingEndDate !== o.shootingStartDate ? `${o.shootingStartDate} to ${o.shootingEndDate}` : o.shootingStartDate)
                            : (o.shootingDates || 'TBD'));
                    return `
                    <article class="ew-app-card ew-my-app-card ${isAccepted ? 'is-selected' : (st === 'OFFER_DECLINED' ? 'is-cancelled' : 'is-rescheduled')}">
                        <div class="ew-aud-card-top">
                            <span class="module-tag">🎁 Role Offer</span>
                            <span class="ew-badge ${isAccepted ? 'accepted' : (st === 'OFFER_DECLINED' ? 'rejected' : 'shortlisted')}">${esc(st.replaceAll('_', ' '))}</span>
                        </div>
                        <div class="ew-aud-title-block">
                            <h3>${esc(o.projectTitle)} — ${esc(o.roleName)}</h3>
                            <div class="ew-aud-role">${esc(o.companyName)}</div>
                        </div>
                        <div class="ew-aud-meta-grid">
                            <div class="ew-aud-meta-item"><span>Remuneration</span><strong>₹${Number(o.remuneration || 0).toLocaleString('en-IN')} (${esc(o.remunerationBasis || 'Per Project')})</strong></div>
                            <div class="ew-aud-meta-item"><span>Shooting Dates</span><strong>${esc(dateRange)}</strong></div>
                            ${o.roleDetails ? `<div class="ew-aud-meta-item ew-aud-meta-item--full"><span>Role Details</span><strong>${esc(o.roleDetails)}</strong></div>` : ''}
                            ${o.workingConditions ? `<div class="ew-aud-meta-item ew-aud-meta-item--full"><span>Working Conditions</span><strong>${esc(o.workingConditions)}</strong></div>` : ''}
                        </div>
                        ${o.hasDateConflict && o.conflictMessage ? `<div class="ew-aud-banner ew-aud-banner--resched" style="background:#fef2f2;border-color:#fecaca;color:#991b1b;font-weight:700;">⚠️ ${esc(o.conflictMessage)}</div>` : ''}
                        ${o.offerMessage ? `<p class="ew-app-note ew-aud-note">${esc(o.offerMessage)}</p>` : ''}
                        ${isPending ? `
                            <div class="ew-aud-actions">
                                <button type="button" class="ew-btn ew-btn-primary ew-btn-sm pro-offer-acc" data-id="${o.id}" data-conflict="${o.hasDateConflict ? esc(o.conflictMessage || 'Date conflict detected') : ''}">Accept Offer &amp; Block Dates</button>
                                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm pro-offer-dec" data-id="${o.id}">Decline</button>
                            </div>` : (st === 'OFFER_ACCEPTED' && String(o.contractStatus || '').toUpperCase() !== 'SIGNED' ? `
                            <div class="ew-aud-actions">
                                <button type="button" class="ew-btn ew-btn-primary ew-btn-sm pro-offer-goto-contract" data-goto-view="movie-contracts">Sign Agreement in Contracts →</button>
                            </div>` : '')}
                    </article>`;
                }).join('')}
            </div>`;
        panel.querySelectorAll('.pro-offer-acc').forEach((b) => b.addEventListener('click', async () => {
            if (b.dataset.conflict) {
                const proceed = confirm(`${b.dataset.conflict}\n\nDo you still want to accept this offer and block these dates on your calendar?`);
                if (!proceed) return;
            }
            b.disabled = true;
            try {
                const res = await api(`/api/professional/casting/offers/${b.dataset.id}/respond`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ action: 'ACCEPT' })
                });
                await loadLiveAuditionsAndContracts();
                window.dispatchEvent(new CustomEvent('ew:workflow-updated', { detail: { source: 'offers' } }));
                window.dispatchEvent(new CustomEvent('ew:availability-updated'));
                const blockMsg = res?.blockedDates?.length
                    ? `${res.blockedDates.length} shooting date(s) (${res.blockedDates[0]}${res.blockedDates.length > 1 ? ' to ' + res.blockedDates[res.blockedDates.length - 1] : ''}) have been blocked on your calendar.\n\n`
                    : '';
                alert(`${blockMsg}Offer accepted! The agreement is now available in Contracts for your digital signature.`);
            } catch (err) {
                b.disabled = false;
                alert(err.message || 'Could not accept offer');
            }
        }));
        panel.querySelectorAll('.pro-offer-dec').forEach((b) => b.addEventListener('click', async () => {
            const note = prompt('Optional decline note:', 'Unavailable for shoot dates') || '';
            b.disabled = true;
            try {
                await api(`/api/professional/casting/offers/${b.dataset.id}/respond`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ action: 'DECLINE', note })
                });
                await loadLiveAuditionsAndContracts();
                window.dispatchEvent(new CustomEvent('ew:workflow-updated', { detail: { source: 'offers' } }));
            } catch (err) {
                b.disabled = false;
                alert(err.message || 'Could not decline offer');
            }
        }));
    }

    function renderMovieContractsModule() {
        const movieItems = [
            ...cachedArtistContracts.map((c) => {
                const status = String(c.contractStatus || 'SENT').toUpperCase();
                const isSigned = ['SIGNED', 'ACTIVE', 'COMPLETED', 'ACCEPTED'].includes(status);
                const shootDisplay = c.selectedShootingDates
                    ? c.selectedShootingDates.split(',').map((s) => s.trim()).filter(Boolean).join(', ')
                    : (c.shootingDates || (c.startDate ? (c.endDate && c.endDate !== c.startDate ? `${c.startDate} to ${c.endDate}` : c.startDate) : 'TBD'));
                const periodDisplay = c.startDate ? (c.endDate && c.endDate !== c.startDate ? `${c.startDate} → ${c.endDate}` : c.startDate) : '';
                return {
                    source: 'MOVIE',
                    sourceLabel: `🎬 ${c.projectType || 'Movie'}`,
                    kind: 'ARTIST',
                    id: c.id,
                    title: c.contractTitle || 'Studio Artist Agreement',
                    subtitle: `${c.companyName || 'Studio'} — ${c.projectTitle || 'Movie Project'}`,
                    companyName: c.companyName || 'Studio',
                    projectTitle: c.projectTitle || 'Movie Project',
                    roleName: c.roleName || 'Artist',
                    remunerationBasis: c.remunerationBasis || 'Per Project',
                    paymentTerms: c.paymentTerms || 'Standard terms',
                    shootingDates: shootDisplay,
                    periodDisplay,
                    roleDetails: c.roleDetails || '',
                    offerMessage: c.offerMessage || '',
                    notes: c.notes || '',
                    actorSignedAt: c.actorSignedAt || '',
                    amount: c.compensationAmount,
                    meta: `${c.paymentTerms || 'Standard terms'} • Shoot Dates: ${shootDisplay}`,
                    conditions: c.workingConditions || '',
                    signedBy: c.actorSignatureName || '',
                    signedData: c.actorSignatureData || '',
                    documentPath: c.documentPath || '',
                    status,
                    isSigned
                };
            }),
            ...cachedCastingContracts
                .filter((c) => {
                    const mod = String(c.relatedModule || c.contractType || '').toUpperCase();
                    return !mod.startsWith('EVENT') && !mod.startsWith('BRAND');
                })
                .map((c) => {
                const status = String(c.contractStatus || 'SENT').toUpperCase();
                const isSigned = ['SIGNED', 'ACTIVE', 'COMPLETED', 'ACCEPTED'].includes(status);
                return {
                    source: 'MOVIE',
                    sourceLabel: '🎬 Movie',
                    kind: 'CASTING',
                    id: c.id,
                    title: c.contractNumber || `Contract #${c.id}`,
                    subtitle: c.serviceDetails || 'Movie / Casting Contract',
                    companyName: c.companyName || 'Casting Studio',
                    roleName: c.roleName || '',
                    remunerationBasis: 'Agreed Fee',
                    paymentTerms: c.paymentTerms || 'Per Agreement',
                    shootingDates: c.shootingDates || '',
                    periodDisplay: '',
                    roleDetails: c.serviceDetails || '',
                    offerMessage: '',
                    notes: '',
                    actorSignedAt: '',
                    amount: c.agreedAmount,
                    meta: 'Production agreement & fee terms',
                    conditions: '',
                    signedBy: '',
                    documentPath: '',
                    status,
                    isSigned
                };
            })
        ];
        window.__ewContractsStore.MOVIE = movieItems;
        renderUnifiedContractsModule();
    }

    function renderContractsIntoContainer(listEl, badgeEl, items, filterVal, queryStr, emptyMsg) {
        const isClosedStatus = (st) => ['TERMINATED', 'CANCELLED'].includes(String(st || '').toUpperCase());
        const pendingCount = items.filter((x) => !x.isSigned && !isClosedStatus(x.status)).length;
        if (badgeEl) badgeEl.textContent = String(pendingCount > 0 ? pendingCount : items.length);
        if (!listEl) return;

        const q = String(queryStr || '').trim().toLowerCase();
        const filtered = items.filter((item) => {
            if (filterVal === 'PENDING' && (item.isSigned || isClosedStatus(item.status))) return false;
            if (filterVal === 'SIGNED' && !item.isSigned) return false;
            if (q && ![item.sourceLabel, item.title, item.subtitle, item.companyName, item.roleName, item.meta, item.conditions, item.roleDetails, item.notes, item.status].join(' ').toLowerCase().includes(q)) return false;
            return true;
        });

        if (!filtered.length) {
            listEl.innerHTML = `<div class="ew-panel"><p class="ew-app-meta" style="margin:0;">${esc(emptyMsg || 'No contracts match your filter yet.')}</p></div>`;
            return;
        }

        listEl.innerHTML = filtered.map((c) => {
            const notesDiff = c.notes && c.notes !== c.conditions ? c.notes : '';
            const signedDateStr = c.actorSignedAt ? String(c.actorSignedAt).slice(0, 10) : '';
            const closed = isClosedStatus(c.status);
            const dateLabel = c.source === 'EVENT' ? 'Event Dates' : (c.source === 'BRAND' ? 'Campaign Dates' : 'Shooting Dates');
            return `
            <article class="ew-panel ew-my-app-card ${c.isSigned ? 'is-selected' : (closed ? 'is-cancelled' : 'is-rescheduled')}" style="margin-bottom:12px;">
                <div class="ew-aud-card-top">
                    <div class="ew-aud-tags">
                        <span class="module-tag">${esc(c.sourceLabel || c.source)}</span>
                        ${c.roleName ? `<span class="ew-aud-type-pill">Role: ${esc(c.roleName)}</span>` : ''}
                    </div>
                    <span class="ew-badge ${c.isSigned ? 'accepted' : (closed ? 'rejected' : 'shortlisted')}">${esc(String(c.status || '').replaceAll('_', ' '))}</span>
                </div>
                <div class="ew-aud-title-block">
                    <h3>${esc(c.title)}</h3>
                    <div class="ew-aud-role">${esc(c.subtitle)}</div>
                </div>
                <div class="ew-aud-meta-grid">
                    <div class="ew-aud-meta-item"><span>Compensation</span><strong>₹${Number(c.amount || 0).toLocaleString('en-IN')}${c.remunerationBasis ? ` (${esc(c.remunerationBasis)})` : ''}</strong></div>
                    <div class="ew-aud-meta-item"><span>Payment Terms</span><strong>${esc(c.paymentTerms || 'Per Agreement')}</strong></div>
                    ${c.shootingDates ? `<div class="ew-aud-meta-item"><span>${dateLabel}</span><strong>${esc(c.shootingDates)}</strong></div>` : ''}
                    ${c.periodDisplay ? `<div class="ew-aud-meta-item"><span>Contract Period</span><strong>${esc(c.periodDisplay)}</strong></div>` : ''}
                    ${c.roleDetails ? `<div class="ew-aud-meta-item ew-aud-meta-item--full"><span>Role &amp; Schedule Details</span><strong>${esc(c.roleDetails)}</strong></div>` : ''}
                    ${c.conditions ? `<div class="ew-aud-meta-item ew-aud-meta-item--full"><span>Working Conditions &amp; Terms</span><strong>${esc(c.conditions)}</strong></div>` : ''}
                    ${notesDiff ? `<div class="ew-aud-meta-item ew-aud-meta-item--full"><span>Production Notes</span><strong>${esc(notesDiff)}</strong></div>` : ''}
                </div>
                ${c.offerMessage ? `<p class="ew-app-note ew-aud-note">${esc(c.offerMessage)}</p>` : ''}
                ${c.signedBy ? `<div class="ew-aud-banner ew-aud-banner--tape">✍ Digitally signed by <strong>${esc(c.signedBy)}</strong>${signedDateStr ? ` on ${esc(signedDateStr)}` : ''}</div>` : ''}
                ${c.signedData ? `<div style="margin-top:8px;"><div style="display:inline-block;background:#ffffff !important;border:1px solid #cbd5e1;border-radius:10px;padding:8px 14px;box-shadow:0 2px 8px rgba(15,23,42,0.12);"><img src="${esc(c.signedData)}" alt="Digital signature" style="display:block;max-height:68px;min-height:44px;width:auto;background:#ffffff !important;"></div></div>` : ''}
                <div class="ew-aud-actions">
                    ${c.documentPath ? `<a href="${esc(c.documentPath)}" target="_blank" class="ew-btn ew-btn-outline ew-btn-sm">View Agreement ↗</a>` : ''}
                    ${c.isSigned ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm uc-pdf-btn" data-source="${c.source}" data-kind="${c.kind}" data-id="${c.id}">⬇ Download Signed PDF</button>` : ''}
                    ${!c.isSigned && !closed && c.kind !== 'CASTING' ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm uc-sign-btn" data-source="${c.source}" data-kind="${c.kind}" data-id="${c.id}">Sign &amp; Accept →</button>` : ''}
                    ${!c.isSigned && !closed && c.kind === 'CASTING' ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm uc-accept-casting" data-id="${c.id}">Accept Contract</button>` : ''}
                    ${!closed ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm uc-dispute-btn" style="border-color:#fecdd3;color:#be123c;" data-source="${c.source}" data-kind="${c.kind}" data-id="${c.id}">⚖ Raise Dispute</button>` : ''}
                </div>
            </article>`;
        }).join('');

        listEl.querySelectorAll('.uc-pdf-btn').forEach((b) => b.addEventListener('click', () => {
            const contract = items.find((x) => x.source === b.dataset.source && x.kind === b.dataset.kind && String(x.id) === String(b.dataset.id));
            if (contract && window.EWInvoicePdf?.downloadSignedContract) {
                window.EWInvoicePdf.downloadSignedContract(contract);
            } else if (contract) {
                window.print();
            }
        }));

        listEl.querySelectorAll('.uc-sign-btn').forEach((b) => b.addEventListener('click', () => {
            const contract = items.find((x) => x.source === b.dataset.source && x.kind === b.dataset.kind && String(x.id) === String(b.dataset.id));
            if (contract) openDigitalSignatureModal(contract);
        }));

        listEl.querySelectorAll('.uc-accept-casting').forEach((b) => b.addEventListener('click', async () => {
            await api(`/api/platform/contracts/${b.dataset.id}/status`, {
                method: 'PATCH',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ status: 'ACCEPTED' })
            });
            await refreshAllContracts();
            window.dispatchEvent(new CustomEvent('ew:workflow-updated', { detail: { source: 'contracts' } }));
        }));

        listEl.querySelectorAll('.uc-dispute-btn').forEach((b) => b.addEventListener('click', () => {
            const contract = items.find((x) => x.source === b.dataset.source && x.kind === b.dataset.kind && String(x.id) === String(b.dataset.id));
            if (!contract) return;
            if (contract.source === 'BRAND' && window.EWDisputeCenter?.openRaiseModal) {
                window.EWDisputeCenter.openRaiseModal({
                    role: 'PROFESSIONAL',
                    contractId: contract.kind === 'DIRECT' ? null : contract.id,
                    directContractId: contract.kind === 'DIRECT' ? contract.id : null,
                    title: `${contract.title || 'Brand Contract'} (${contract.subtitle || ''})`,
                    onSuccess: refreshAllContracts
                });
                return;
            }
            document.getElementById('uc-support-dispute-modal')?.remove();
            const m = document.createElement('div');
            m.id = 'uc-support-dispute-modal';
            m.style.cssText = 'position:fixed;inset:0;z-index:10060;background:rgba(15,23,42,0.62);display:flex;align-items:center;justify-content:center;padding:16px;';
            m.innerHTML = `
                <div style="background:#fff;color:#0f172a;border-radius:16px;width:min(480px,100%);padding:22px;box-shadow:0 24px 60px rgba(15,23,42,0.3);">
                    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
                        <h3 style="margin:0;font-size:18px;">⚖ Raise Contract Dispute</h3>
                        <button type="button" id="uc-sd-close" style="border:1px solid #cbd5e1;background:#fff;border-radius:8px;width:28px;height:28px;cursor:pointer;">&times;</button>
                    </div>
                    <div style="font-size:12.5px;background:#fff1f2;border:1px solid #fecdd3;color:#9f1239;padding:9px 11px;border-radius:8px;margin-bottom:12px;">
                        <strong>Contract:</strong> ${esc(contract.title)} (${esc(contract.sourceLabel || contract.source)})
                    </div>
                    <form id="uc-sd-form" style="display:grid;gap:10px;">
                        <label style="display:grid;gap:4px;font-size:13px;font-weight:600;">Reason *
                            <select id="uc-sd-reason" required style="padding:8px;border:1px solid #cbd5e1;border-radius:8px;">
                                <option value="Payment Hold / Delay">Payment Hold / Delay</option>
                                <option value="Missed Deadline / Schedule Breach">Missed Deadline / Schedule Breach</option>
                                <option value="Terms / Scope Mismatch">Terms / Scope Mismatch</option>
                                <option value="Unresponsive Party">Unresponsive Party</option>
                            </select>
                        </label>
                        <label style="display:grid;gap:4px;font-size:13px;font-weight:600;">Details *
                            <textarea id="uc-sd-desc" rows="4" required placeholder="Describe the contract issue clearly..." style="padding:8px;border:1px solid #cbd5e1;border-radius:8px;"></textarea>
                        </label>
                        <div style="display:flex;justify-content:flex-end;gap:8px;">
                            <button type="button" id="uc-sd-cancel" class="ew-btn ew-btn-outline ew-btn-sm">Cancel</button>
                            <button type="submit" id="uc-sd-submit" class="ew-btn ew-btn-primary ew-btn-sm" style="background:#be123c;border-color:#be123c;">Submit Dispute</button>
                        </div>
                    </form>
                </div>`;
            document.body.appendChild(m);
            const closeM = () => m.remove();
            m.querySelector('#uc-sd-close').onclick = closeM;
            m.querySelector('#uc-sd-cancel').onclick = closeM;
            m.querySelector('#uc-sd-form').addEventListener('submit', async (ev) => {
                ev.preventDefault();
                const btn = m.querySelector('#uc-sd-submit');
                btn.disabled = true;
                try {
                    await api('/api/platform/support', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({
                            category: 'CONTRACT_DISPUTE',
                            subject: `Contract Dispute: ${contract.title} (${contract.source} #${contract.id})`,
                            message: `Reason: ${m.querySelector('#uc-sd-reason').value}\n\n${m.querySelector('#uc-sd-desc').value.trim()}`
                        })
                    });
                    closeM();
                    alert('Contract dispute submitted to Admin Mediation & Support.');
                } catch (err) {
                    alert(err.message);
                    btn.disabled = false;
                }
            });
        }));
    }

    function renderUnifiedContractsModule() {
        const unifiedListEl = document.getElementById('contracts-list');
        const movieListEl = document.getElementById('movie-contracts-list');
        const eventListEl = document.getElementById('event-contracts-list');
        const store = window.__ewContractsStore || {};
        const movieItems = Array.isArray(store.MOVIE) ? store.MOVIE : [];
        const eventItems = Array.isArray(store.EVENT) ? store.EVENT : [];
        const brandItems = Array.isArray(store.BRAND) ? store.BRAND : [];

        if (unifiedListEl) {
            const allItems = [...movieItems, ...eventItems, ...brandItems]
                .filter((item) => mcSource === 'ALL' || item.source === mcSource);
            renderContractsIntoContainer(
                unifiedListEl,
                document.getElementById('contracts-nav-badge'),
                allItems,
                mcFilter,
                document.getElementById('contracts-search')?.value || '',
                'No contracts match your filter yet.'
            );
            return;
        }

        if (movieListEl || document.getElementById('movie-contracts-nav-badge')) {
            renderContractsIntoContainer(
                movieListEl,
                document.getElementById('movie-contracts-nav-badge'),
                movieItems,
                mcFilter,
                document.getElementById('movie-contracts-search')?.value || '',
                'No movie contracts match your filter yet.'
            );
        }

        if (eventListEl || document.getElementById('event-contracts-nav-badge')) {
            renderContractsIntoContainer(
                eventListEl,
                document.getElementById('event-contracts-nav-badge'),
                eventItems,
                ecFilter,
                document.getElementById('event-contracts-search')?.value || '',
                'No event contracts sent by Event Organizers yet.'
            );
        }
    }

    async function refreshAllContracts() {
        await Promise.all([
            loadLiveAuditionsAndContracts(),
            window.__ewReloadEventContracts ? window.__ewReloadEventContracts() : Promise.resolve(),
            window.__ewReloadBrandContracts ? window.__ewReloadBrandContracts() : Promise.resolve()
        ]);
    }
    window.__ewRenderUnifiedContracts = renderUnifiedContractsModule;

    document.getElementById('contracts-source-filters')?.addEventListener('click', (e) => {
        const chip = e.target.closest('[data-c-source]');
        if (!chip) return;
        document.querySelectorAll('#contracts-source-filters .ew-chip').forEach((c) => c.classList.remove('active'));
        chip.classList.add('active');
        mcSource = chip.dataset.cSource || 'ALL';
        renderUnifiedContractsModule();
    });
    document.getElementById('contracts-filters')?.addEventListener('click', (e) => {
        const chip = e.target.closest('[data-c-filter]');
        if (!chip) return;
        document.querySelectorAll('#contracts-filters .ew-chip').forEach((c) => c.classList.remove('active'));
        chip.classList.add('active');
        mcFilter = chip.dataset.cFilter || 'ALL';
        renderUnifiedContractsModule();
    });
    document.getElementById('contracts-search')?.addEventListener('input', renderUnifiedContractsModule);
    document.getElementById('contracts-refresh')?.addEventListener('click', refreshAllContracts);
    document.getElementById('movie-contracts-filters')?.addEventListener('click', (e) => {
        const chip = e.target.closest('[data-mc-filter]');
        if (!chip) return;
        document.querySelectorAll('#movie-contracts-filters .ew-chip').forEach((c) => c.classList.remove('active'));
        chip.classList.add('active');
        mcFilter = chip.dataset.mcFilter || 'ALL';
        renderUnifiedContractsModule();
    });
    document.getElementById('movie-contracts-search')?.addEventListener('input', renderUnifiedContractsModule);
    document.getElementById('movie-contracts-refresh')?.addEventListener('click', refreshAllContracts);
    document.querySelector('[data-view="movie-contracts"]')?.addEventListener('click', () => {
        refreshAllContracts();
    });
    document.getElementById('event-contracts-filters')?.addEventListener('click', (e) => {
        const chip = e.target.closest('[data-ec-filter]');
        if (!chip) return;
        document.querySelectorAll('#event-contracts-filters .ew-chip').forEach((c) => c.classList.remove('active'));
        chip.classList.add('active');
        ecFilter = chip.dataset.ecFilter || 'ALL';
        renderUnifiedContractsModule();
    });
    document.getElementById('event-contracts-search')?.addEventListener('input', renderUnifiedContractsModule);
    document.getElementById('event-contracts-refresh')?.addEventListener('click', () => {
        if (window.__ewReloadEventContracts) window.__ewReloadEventContracts();
        else refreshAllContracts();
    });
    document.querySelector('[data-view="event-contracts"]')?.addEventListener('click', () => {
        if (window.__ewReloadEventContracts) window.__ewReloadEventContracts();
        else refreshAllContracts();
    });

    function ensureDigitalSigModalStyles() {
        if (document.getElementById('ew-digital-sig-style')) return;
        const style = document.createElement('style');
        style.id = 'ew-digital-sig-style';
        style.textContent = `
            #ew-digital-sig-backdrop {
                position: fixed; inset: 0; z-index: 9995;
                background: rgba(15, 23, 42, 0.72);
                backdrop-filter: blur(6px); -webkit-backdrop-filter: blur(6px);
                display: flex; align-items: center; justify-content: center; padding: 18px;
                animation: ewSigFadeIn 0.18s ease-out;
            }
            #ew-digital-sig-backdrop[hidden] { display: none !important; }
            @keyframes ewSigFadeIn { from { opacity: 0; } to { opacity: 1; } }
            .ew-sig-dialog {
                width: min(100%, 540px); max-height: 92vh; overflow-y: auto;
                background: #ffffff; color: #0f172a; border-radius: 18px;
                border: 1px solid #e2e8f0;
                box-shadow: 0 28px 70px rgba(15, 23, 42, 0.42);
                font-family: inherit;
            }
            .ew-sig-head {
                display: flex; justify-content: space-between; align-items: center; gap: 12px;
                padding: 16px 22px;
                background: linear-gradient(135deg, #0f172a 0%, #1e1b4b 100%);
                color: #ffffff;
            }
            .ew-sig-head h2 { margin: 0; font-size: 17px; font-weight: 800; color: #ffffff; letter-spacing: -0.01em; }
            .ew-sig-head-sub { font-size: 11.5px; color: #cbd5e1; margin-top: 2px; }
            .ew-sig-close {
                width: 32px; height: 32px; border-radius: 999px; border: 1px solid rgba(255,255,255,0.22);
                background: rgba(255,255,255,0.1); color: #ffffff; font-size: 20px; line-height: 1;
                cursor: pointer; display: inline-flex; align-items: center; justify-content: center;
                transition: background 0.15s ease;
            }
            .ew-sig-close:hover { background: rgba(255,255,255,0.22); }
            .ew-sig-body { padding: 20px 22px; display: grid; gap: 15px; }
            .ew-sig-summary {
                padding: 12px 14px; border-radius: 12px;
                background: #f8fafc; border: 1px solid #e2e8f0;
                display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap;
            }
            .ew-sig-summary-title { font-size: 14px; font-weight: 800; color: #0f172a; }
            .ew-sig-summary-sub { font-size: 12.5px; color: #475569; margin-top: 2px; }
            .ew-sig-fee-pill {
                padding: 4px 10px; border-radius: 999px;
                background: #dcfce7; color: #166534; font-size: 12px; font-weight: 800; white-space: nowrap;
            }
            .ew-sig-label { display: block; font-size: 12.5px; font-weight: 700; color: #1e293b; margin-bottom: 6px; }
            .ew-sig-input {
                width: 100%; box-sizing: border-box;
                padding: 10px 13px; border-radius: 10px;
                border: 1.5px solid #cbd5e1; background: #ffffff; color: #0f172a;
                font-size: 14px; font-family: inherit; outline: none;
                transition: border-color 0.15s ease, box-shadow 0.15s ease;
            }
            .ew-sig-input:focus { border-color: #be123c; box-shadow: 0 0 0 3px rgba(190, 18, 60, 0.14); }
            .ew-sig-pad-wrap {
                padding: 8px; border-radius: 12px; background: #f8fafc; border: 1px solid #e2e8f0;
            }
            #ew-sig-canvas {
                display: block; width: 100%; height: 155px;
                border: 1.5px dashed #94a3b8; border-radius: 10px;
                background: #ffffff; cursor: crosshair; touch-action: none;
            }
            .ew-sig-agree {
                display: flex; align-items: flex-start; gap: 10px;
                padding: 10px 12px; border-radius: 10px;
                background: #f8fafc; border: 1px solid #e2e8f0;
                font-size: 13px; color: #334155; cursor: pointer; line-height: 1.4;
            }
            .ew-sig-agree input[type="checkbox"] {
                width: 16px !important; height: 16px !important; margin: 2px 0 0;
                flex-shrink: 0; accent-color: #be123c; cursor: pointer;
            }
            .ew-sig-err {
                padding: 9px 12px; border-radius: 10px;
                background: #fef2f2; border: 1px solid #fecaca;
                color: #b91c1c; font-size: 12.5px; font-weight: 600; margin: 0;
            }
            .ew-sig-footer {
                display: flex; justify-content: flex-end; gap: 10px; padding-top: 4px;
                border-top: 1px solid #f1f5f9;
            }
            .ew-sig-btn-clear {
                padding: 5px 11px; border-radius: 8px; font-size: 12px; font-weight: 700;
                background: #ffffff; color: #475569; border: 1px solid #cbd5e1; cursor: pointer;
            }
            .ew-sig-btn-clear:hover { background: #f1f5f9; color: #0f172a; }
            .ew-sig-btn-cancel {
                padding: 9px 16px; border-radius: 10px; font-size: 13px; font-weight: 700;
                background: #ffffff; color: #334155; border: 1px solid #cbd5e1; cursor: pointer;
            }
            .ew-sig-btn-cancel:hover { background: #f8fafc; }
            .ew-sig-btn-submit {
                padding: 9px 18px; border-radius: 10px; font-size: 13px; font-weight: 700;
                background: linear-gradient(135deg, #e11d48, #be123c); color: #ffffff;
                border: none; cursor: pointer; box-shadow: 0 6px 16px rgba(190, 18, 60, 0.25);
            }
            .ew-sig-btn-submit:hover:not(:disabled) { filter: brightness(1.05); }
            .ew-sig-btn-submit:disabled { opacity: 0.65; cursor: wait; }
        `;
        document.head.appendChild(style);
    }

    function openDigitalSignatureModal(contract) {
        ensureDigitalSigModalStyles();
        let backdrop = document.getElementById('ew-digital-sig-backdrop');
        if (!backdrop) {
            backdrop = document.createElement('div');
            backdrop.id = 'ew-digital-sig-backdrop';
            document.body.appendChild(backdrop);
        }
        backdrop.removeAttribute('style');
        backdrop.innerHTML = `
            <div class="ew-sig-dialog" role="dialog" aria-modal="true" aria-labelledby="ew-sig-modal-title">
                <div class="ew-sig-head">
                    <div>
                        <h2 id="ew-sig-modal-title">✍ Digital Contract Signature</h2>
                        <div class="ew-sig-head-sub">Sign below to legally accept this agreement</div>
                    </div>
                    <button type="button" id="ew-sig-close" class="ew-sig-close" aria-label="Close">&times;</button>
                </div>
                <div class="ew-sig-body">
                    <div class="ew-sig-summary">
                        <div style="min-width:0;">
                            <div class="ew-sig-summary-title">${esc(contract.title)}</div>
                            <div class="ew-sig-summary-sub">${esc(contract.subtitle)}</div>
                        </div>
                        <span class="ew-sig-fee-pill">Fee: ₹${Number(contract.amount || 0).toLocaleString('en-IN')}</span>
                    </div>
                    <div>
                        <label class="ew-sig-label" for="ew-sig-name">Full Legal Name <span style="color:#be123c;">*</span></label>
                        <input type="text" id="ew-sig-name" class="ew-sig-input" placeholder="Enter your full legal name" required>
                    </div>
                    <div>
                        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px;">
                            <label class="ew-sig-label" style="margin:0;">Draw Your Signature Below <span style="color:#be123c;">*</span></label>
                            <button type="button" id="ew-sig-clear" class="ew-sig-btn-clear">Clear Pad</button>
                        </div>
                        <div class="ew-sig-pad-wrap">
                            <canvas id="ew-sig-canvas" width="480" height="155"></canvas>
                        </div>
                    </div>
                    <label class="ew-sig-agree">
                        <input type="checkbox" id="ew-sig-agree">
                        <span>I have read the contract terms and agree to sign digitally.</span>
                    </label>
                    <p id="ew-sig-err" class="ew-sig-err" hidden></p>
                    <div class="ew-sig-footer">
                        <button type="button" id="ew-sig-cancel" class="ew-sig-btn-cancel">Cancel</button>
                        <button type="button" id="ew-sig-submit" class="ew-sig-btn-submit">Sign &amp; Submit Contract</button>
                    </div>
                </div>
            </div>`;
        backdrop.hidden = false;

        const canvas = document.getElementById('ew-sig-canvas');
        const ctx = canvas.getContext('2d');
        const fillWhiteCanvas = () => {
            ctx.fillStyle = '#ffffff';
            ctx.fillRect(0, 0, canvas.width, canvas.height);
        };
        fillWhiteCanvas();
        ctx.strokeStyle = '#0f172a';
        ctx.lineWidth = 2.8;
        ctx.lineCap = 'round';
        ctx.lineJoin = 'round';

        let drawing = false;
        let hasDrawn = false;
        const getPos = (ev) => {
            const rect = canvas.getBoundingClientRect();
            const touch = ev.touches ? ev.touches[0] : ev;
            return {
                x: ((touch.clientX - rect.left) / rect.width) * canvas.width,
                y: ((touch.clientY - rect.top) / rect.height) * canvas.height
            };
        };
        const startDraw = (ev) => {
            ev.preventDefault();
            drawing = true;
            const p = getPos(ev);
            ctx.beginPath();
            ctx.moveTo(p.x, p.y);
        };
        const moveDraw = (ev) => {
            if (!drawing) return;
            ev.preventDefault();
            const p = getPos(ev);
            ctx.lineTo(p.x, p.y);
            ctx.stroke();
            hasDrawn = true;
        };
        const endDraw = () => { drawing = false; };

        canvas.addEventListener('mousedown', startDraw);
        canvas.addEventListener('mousemove', moveDraw);
        window.addEventListener('mouseup', endDraw);
        canvas.addEventListener('touchstart', startDraw, { passive: false });
        canvas.addEventListener('touchmove', moveDraw, { passive: false });
        canvas.addEventListener('touchend', endDraw);

        const closeSigModal = () => {
            backdrop.style.display = 'none';
            backdrop.hidden = true;
        };
        document.getElementById('ew-sig-close').onclick = closeSigModal;
        document.getElementById('ew-sig-cancel').onclick = closeSigModal;
        document.getElementById('ew-sig-clear').onclick = () => {
            ctx.clearRect(0, 0, canvas.width, canvas.height);
            fillWhiteCanvas();
            hasDrawn = false;
        };

        document.getElementById('ew-sig-submit').onclick = async () => {
            const errEl = document.getElementById('ew-sig-err');
            const submitBtn = document.getElementById('ew-sig-submit');
            const nameVal = (document.getElementById('ew-sig-name')?.value || '').trim();
            const agreed = Boolean(document.getElementById('ew-sig-agree')?.checked);
            errEl.hidden = true;
            if (!nameVal) {
                errEl.textContent = 'Please enter your full legal name.';
                errEl.hidden = false;
                return;
            }
            if (!hasDrawn) {
                errEl.textContent = 'Please draw your digital signature on the signature pad.';
                errEl.hidden = false;
                return;
            }
            if (!agreed) {
                errEl.textContent = 'Please confirm that you agree to sign the contract.';
                errEl.hidden = false;
                return;
            }
            submitBtn.disabled = true;
            submitBtn.textContent = 'Signing...';
            try {
                const signatureDataUrl = canvas.toDataURL('image/png');
                if (contract.kind === 'ARTIST') {
                    const signRes = await api(`/api/professional/casting/artist-contracts/${contract.id}/sign`, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ signatureName: nameVal, signatureDataUrl })
                    });
                    closeSigModal();
                    await refreshAllContracts();
                    window.dispatchEvent(new CustomEvent('ew:workflow-updated', { detail: { source: 'contracts' } }));
                    window.dispatchEvent(new CustomEvent('ew:availability-updated'));
                    if (signRes?.blockedDates?.length) {
                        const firstD = signRes.blockedDates[0];
                        const lastD = signRes.blockedDates[signRes.blockedDates.length - 1];
                        alert(`Agreement signed! ${signRes.blockedDates.length} shooting date(s) (${firstD}${signRes.blockedDates.length > 1 ? ' to ' + lastD : ''}) have been automatically blocked on your Availability Calendar.`);
                    }
                    return;
                } else {
                    await api(`/api/platform/contracts/${contract.id}/status`, {
                        method: 'PATCH',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ status: 'ACCEPTED' })
                    });
                    try {
                        const prefix = contract.source === 'EVENT' ? 'ew_ev_sig_' : 'ew_br_sig_';
                        localStorage.setItem(`${prefix}${contract.id}`, JSON.stringify({
                            signatureName: nameVal,
                            signatureDataUrl,
                            signedAt: new Date().toISOString()
                        }));
                    } catch (_) {}
                }
                closeSigModal();
                await refreshAllContracts();
                window.dispatchEvent(new CustomEvent('ew:workflow-updated', { detail: { source: 'contracts' } }));
                window.dispatchEvent(new CustomEvent('ew:availability-updated'));
            } catch (err) {
                errEl.textContent = err.message || 'Could not sign contract.';
                errEl.hidden = false;
                submitBtn.disabled = false;
                submitBtn.textContent = 'Sign & Submit Contract';
            }
        };
    }

    function renderCastingPaymentsModule(payments) {
        const panel = document.getElementById('pro-casting-payments-panel');
        if (!panel) return;
        const rows = Array.isArray(payments) ? payments : [];
        const paidTotal = rows.filter((p) => ['PAID', 'REIMBURSED'].includes(String(p.paymentStatus || '').toUpperCase()))
            .reduce((s, p) => s + Number(p.amountInr || 0), 0);
        const pendingTotal = rows.filter((p) => String(p.paymentStatus || '').toUpperCase() === 'PENDING')
            .reduce((s, p) => s + Number(p.amountInr || 0), 0);

        panel.innerHTML = `
            <div class="ew-panel">
                <div class="ew-section-head" style="margin-bottom:10px;">
                    <div>
                        <h2 class="ew-section-title" style="margin:0;">Studio Actor Fees &amp; Payments (${rows.length})</h2>
                        <span class="ew-meta-note">Paid: ₹${paidTotal.toLocaleString('en-IN')} • Pending: ₹${pendingTotal.toLocaleString('en-IN')}</span>
                    </div>
                </div>
                ${rows.length ? rows.map((p) => {
                    const st = String(p.paymentStatus || 'PENDING').toUpperCase();
                    const isPaid = st === 'PAID' || st === 'REIMBURSED';
                    const rawDt = String(p.paymentDateTime || p.expenseDate || '').trim();
                    let dtLabel = rawDt;
                    if (rawDt) {
                        const d = /^\d{4}-\d{2}-\d{2}$/.test(rawDt) ? new Date(`${rawDt}T00:00:00`) : new Date(rawDt);
                        if (!Number.isNaN(d.getTime())) {
                            const datePart = d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
                            dtLabel = /T\d{2}:\d{2}/.test(rawDt)
                                ? `${datePart}, ${d.toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit', hour12: true })}`
                                : datePart;
                        }
                    }
                    return `
                    <div class="ew-panel ew-bridge-row" style="margin-top:8px;">
                        <div class="ew-bridge-row-info">
                            <strong>${esc(p.title || 'Actor Fee')}</strong>
                            <div class="ew-app-meta">${esc(p.companyName || 'Casting Studio')} • ${esc(p.projectTitle || 'Production')}${dtLabel ? ` • Paid/Logged: ${esc(dtLabel)}` : ''}</div>
                            <div class="ew-app-meta">Amount: <strong>₹${Number(p.amountInr || 0).toLocaleString('en-IN')}</strong> via ${esc(p.paymentMethod || 'UPI')}${p.notes ? ` · ${esc(p.notes)}` : ''}</div>
                        </div>
                        <span class="ew-badge ${isPaid ? 'accepted' : 'shortlisted'}">${esc(st)}</span>
                    </div>`;
                }).join('') : '<p class="ew-app-meta" style="margin:0;">No actor fee payments logged by casting studios yet.</p>'}
            </div>`;
    }

    async function loadLiveAuditionsAndContracts() {
        const box = document.getElementById('pro-live-casting-panel');
        try {
            const [auditions, contracts, notifs, offers, artistContracts, studioMessages, shootSchedules, moviePromos, castingPayments] = await Promise.all([
                box ? api('/api/professional/casting/auditions') : Promise.resolve([]),
                api('/api/professional/casting/contracts'),
                box ? api('/api/professional/casting/notifications') : Promise.resolve([]),
                api('/api/professional/casting/offers').catch(() => []),
                api('/api/professional/casting/artist-contracts').catch(() => []),
                box ? api('/api/professional/casting/studio-messages').catch(() => []) : Promise.resolve([]),
                box ? api('/api/professional/casting/shoot-schedules').catch(() => []) : Promise.resolve([]),
                api('/api/professional/movie-promotions').catch(() => []),
                api('/api/professional/casting/payments').catch(() => [])
            ]);
            cachedArtistContracts = artistContracts || [];
            cachedCastingContracts = contracts || [];
            cachedMoviePromos = moviePromos || [];
            renderRoleOffersModule(offers || []);
            renderMovieContractsModule();
            renderMoviePromotionsModule();
            renderCastingPaymentsModule(castingPayments || []);
            if (!box) return;
            box.innerHTML = `
                <div class="ew-bridge-stack">
                    <div class="ew-panel ew-bridge-card">
                        <div class="ew-bridge-head">
                            <div>
                                <h2 class="ew-section-title">Role Offers &amp; Agreements (${offers.length})</h2>
                                <span class="ew-bridge-sub">Formal role offers, studio contracts, shoot dates &amp; direct chats</span>
                            </div>
                            <button type="button" class="ew-btn ew-btn-outline ew-btn-sm pro-live-refresh-btn">Refresh</button>
                        </div>
                        ${offers.map((o) => `
                            <div class="ew-panel ew-bridge-row" style="margin-top:8px;">
                                <div class="ew-bridge-row-info">
                                    <strong>${esc(o.projectTitle)} — ${esc(o.roleName)}</strong> (${esc(o.companyName)})
                                    <div class="ew-app-meta">Remuneration: ₹${esc(o.remuneration)} (${esc(o.remunerationBasis)}) • Shoot Dates: ${esc(o.shootingDates || 'TBD')} • Status: <strong>${esc(o.status)}</strong></div>
                                    ${o.roleDetails ? `<div class="ew-app-meta">${esc(o.roleDetails)}</div>` : ''}
                                    ${o.workingConditions ? `<div class="ew-app-meta">Terms: ${esc(o.workingConditions)}</div>` : ''}
                                </div>
                                ${o.status === 'OFFER_SENT' ? `
                                    <div class="ew-bridge-row-actions">
                                        <button type="button" class="ew-btn ew-btn-primary ew-btn-sm po-acc" data-id="${o.id}">Accept Offer</button>
                                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm po-dec" data-id="${o.id}">Decline</button>
                                    </div>` : `<span class="ew-badge shortlisted">${esc(o.status)}</span>`}
                            </div>`).join('') || '<p class="ew-app-meta">No formal role offers received yet.</p>'}

                        <h3 style="margin-top:16px;">Studio Artist Agreements (${artistContracts.length})</h3>
                        ${artistContracts.map((c) => {
                            const signed = ['SIGNED', 'ACTIVE', 'COMPLETED'].includes(String(c.contractStatus || '').toUpperCase());
                            return `
                            <div class="ew-panel ew-bridge-row" style="margin-top:8px;">
                                <div class="ew-bridge-row-info">
                                    <strong>${esc(c.contractTitle)}</strong> (${esc(c.companyName)} — ${esc(c.projectTitle)})
                                    <div class="ew-app-meta">Fee: ₹${esc(c.compensationAmount)} • ${esc(c.paymentTerms || '')} • Dates: ${esc(c.shootingDates || 'TBD')} [<strong>${esc(c.contractStatus)}</strong>]</div>
                                    ${c.workingConditions ? `<div class="ew-app-meta">Working Conditions: ${esc(c.workingConditions)}</div>` : ''}
                                    ${c.actorSignatureName ? `<div class="ew-app-meta">✍ Signed as ${esc(c.actorSignatureName)}</div>` : ''}
                                </div>
                                <div class="ew-bridge-row-actions">
                                    ${c.documentPath ? `<a href="${esc(c.documentPath)}" target="_blank" class="ew-btn ew-btn-outline ew-btn-sm">View Agreement ↗</a>` : ''}
                                    ${!signed ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm pac-sign" data-id="${c.id}">Sign Agreement →</button>` : ''}
                                </div>
                            </div>`;
                        }).join('') || '<p class="ew-app-meta">No studio agreements issued yet.</p>'}

                        <h3 style="margin-top:16px;">Studio Actor Fees &amp; Payments (${castingPayments.length})</h3>
                        ${castingPayments.map((p) => {
                            const isPaid = ['PAID', 'REIMBURSED'].includes(String(p.paymentStatus || '').toUpperCase());
                            return `
                            <div class="ew-panel ew-bridge-row" style="margin-top:8px;">
                                <div class="ew-bridge-row-info">
                                    <strong>${esc(p.title)}</strong> (${esc(p.companyName)} — ${esc(p.projectTitle)})
                                    <div class="ew-app-meta">₹${Number(p.amountInr || 0).toLocaleString('en-IN')} • ${esc(p.paymentMethod || '')} • ${esc(p.expenseDate || '')}</div>
                                </div>
                                <span class="ew-badge ${isPaid ? 'accepted' : 'shortlisted'}">${esc(p.paymentStatus || 'PENDING')}</span>
                            </div>`;
                        }).join('') || '<p class="ew-app-meta">No actor fee payments logged yet.</p>'}

                        <h3 style="margin-top:16px;">Confirmed Shooting Schedules (${shootSchedules.length})</h3>
                        ${shootSchedules.map((s) => `
                            <div class="ew-panel" style="padding:10px;margin-top:8px;">
                                <strong>${esc(s.projectTitle)}</strong> — ${esc(s.sceneTitle || 'Shoot Day')} • ${esc(s.shootDate)} (${esc(s.callTime)} - ${esc(s.wrapTime)})
                                <div class="ew-app-meta">📍 ${esc(s.location || 'TBD')} • Status: <strong>${esc(s.status)}</strong></div>
                            </div>`).join('') || '<p class="ew-app-meta">No assigned shoot dates scheduled yet.</p>'}

                        <h3 style="margin-top:16px;">Direct Studio Chats &amp; Project Messages (${studioMessages.length})</h3>
                        <div id="pro-studio-chat-list">
                            ${studioMessages.slice(0, 10).map((m) => `
                                <div style="padding:8px 10px;border:1px solid #eee;border-radius:10px;margin-top:6px;">
                                    <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;">
                                        <strong>${esc(m.companyName)} — ${esc(m.subject)}</strong>
                                        <span class="module-tag">${m.senderRole === 'ACTOR' ? 'You Sent' : 'Studio'} • ${esc(m.projectTitle)}</span>
                                    </div>
                                    <div class="ew-app-meta">${esc(m.messageBody)}</div>
                                    ${m.attachmentUrl ? `<div><a href="${esc(m.attachmentUrl)}" target="_blank" class="ew-app-meta">📎 ${esc(m.attachmentName || 'Attachment')} ↗</a></div>` : ''}
                                    <div style="margin-top:6px;display:flex;gap:6px;">
                                        <input type="text" class="ew-input pro-reply-input" placeholder="Reply to ${esc(m.companyName)}..." style="flex:1;padding:6px 10px;">
                                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm pro-reply-btn" data-cid="${m.companyId}" data-pid="${m.projectId || ''}" data-subj="Re: ${esc(m.subject)}">Reply</button>
                                    </div>
                                </div>`).join('') || '<p class="ew-app-meta">No direct studio messages yet.</p>'}
                        </div>
                    </div>

                    <div class="ew-panel ew-bridge-card">
                        <div class="ew-bridge-head">
                            <div>
                                <h2 class="ew-section-title">Movie Promotion Requests (${moviePromos.length})</h2>
                                <span class="ew-bridge-sub">Movie promotion invites &amp; deliverables from casting &amp; production studios</span>
                            </div>
                            <span class="ew-bridge-count">${moviePromos.length}</span>
                        </div>
                        <div class="ew-bridge-list">
                            ${moviePromos.map((m) => `
                                <div class="ew-panel ew-bridge-row" style="${m.isBoosted ? 'border:2px solid #f59e0b;background:#fffbeb;' : ''}">
                                    <div class="ew-bridge-row-info">
                                        <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;margin-bottom:4px;">
                                            ${m.isBoosted ? '<span class="ew-badge" style="background:#f59e0b;color:#fff;font-weight:800;">★ URGENT FEATURED</span>' : ''}
                                            <span class="ew-badge audition">${esc(String(m.status || '').replaceAll('_', ' '))}</span>
                                            <span class="ew-badge">${esc(String(m.paymentStatus || '').replaceAll('_', ' '))}</span>
                                        </div>
                                        <strong>${esc(m.movieTitle)}</strong> <span class="ew-app-meta">(${esc(m.companyName)} • ${esc(m.deliverables)})</span>
                                        <div class="ew-app-meta">Offer: <strong>₹${Number(m.offerAmount || 0).toLocaleString('en-IN')}</strong> (${esc(m.offerType)}) ${m.targetLanguage ? `• ${esc(m.targetLanguage)}` : ''}</div>
                                        ${m.customBrief ? `<div class="ew-app-meta">${esc(m.customBrief)}</div>` : ''}
                                        ${m.mandatoryHashtags ? `<div class="ew-app-meta" style="color:#be123c;"><strong>Hashtags:</strong> ${esc(m.mandatoryHashtags)}</div>` : ''}
                                        ${m.revisionNotes ? `<div class="ew-app-meta" style="color:#b91c1c;"><strong>Revision Note:</strong> ${esc(m.revisionNotes)}</div>` : ''}
                                        ${m.draftUrl ? `<div class="ew-app-meta"><strong>Draft Link:</strong> <a href="${esc(m.draftUrl)}" target="_blank" rel="noopener noreferrer">${esc(m.draftUrl)} ↗</a></div>` : ''}
                                        ${m.livePostUrl ? `<div class="ew-app-meta"><strong>Live Post:</strong> <a href="${esc(m.livePostUrl)}" target="_blank" rel="noopener noreferrer">${esc(m.livePostUrl)} ↗</a></div>` : ''}
                                        ${m.contractExpiryDate ? `<div class="ew-app-meta"><strong>Contract Expiry:</strong> ${esc(m.contractExpiryDate)} ${m.contractExpired ? '(Expired · Delete Unlocked)' : '(Active)'}</div>` : ''}
                                        ${m.posterOrMediaKitUrl ? `<div style="margin-top:4px;"><a href="${esc(m.posterOrMediaKitUrl)}" target="_blank" rel="noopener noreferrer" class="ew-app-meta">Open Poster / Media Kit ↗</a></div>` : ''}
                                    </div>
                                    <div class="ew-bridge-row-actions">
                                        ${m.status === 'REQUEST_SENT' ? `
                                            <button type="button" class="ew-btn ew-btn-primary ew-btn-sm mp-pro-resp" data-id="${m.id}" data-act="ACCEPT">Accept</button>
                                            <button type="button" class="ew-btn ew-btn-outline ew-btn-sm mp-pro-resp" data-id="${m.id}" data-act="DECLINE">Decline</button>
                                        ` : ''}
                                        ${['ACCEPTED', 'CHANGES_REQUESTED', 'DRAFT_SUBMITTED', 'APPROVED_LIVE'].includes(m.status) ? `
                                            <button type="button" class="ew-btn ew-btn-outline ew-btn-sm mp-pro-draft" data-id="${m.id}" data-cur="${esc(m.draftUrl || '')}">Submit Draft / Live Link</button>
                                        ` : ''}
                                        ${(m.draftUrl || m.livePostUrl) ? (m.canDeleteVideo
                                            ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm mp-pro-del" data-id="${m.id}" style="color:#be123c;border-color:#fecdd3;">Delete Promotion Video</button>`
                                            : `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" disabled>${esc(m.contractExpiryDate ? 'Delete Locked until ' + m.contractExpiryDate : 'Delete Locked (No Expiry)')}</button>`) : ''}
                                    </div>
                                </div>`).join('') || '<div class="ew-bridge-empty">No movie promotion requests from casting studios yet.</div>'}
                        </div>
                    </div>

                    <div class="ew-panel ew-bridge-card">
                        <div class="ew-bridge-head">
                            <div>
                                <h2 class="ew-section-title">Live Studio Audition Invitations</h2>
                                <span class="ew-bridge-sub">Direct audition slots &amp; schedules from casting studios</span>
                            </div>
                            <div class="ew-bridge-head-actions">
                                <span class="ew-bridge-count">${auditions.length}</span>
                                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm pro-live-refresh-btn">Refresh</button>
                            </div>
                        </div>
                        <div class="ew-bridge-list">
                            ${auditions.map((a) => {
                                const st = String(a.status || '').toUpperCase();
                                const badgeCls = ['ACCEPTED', 'CONFIRMED', 'COMPLETED', 'ATTENDED'].includes(st)
                                    ? 'accepted'
                                    : (['DECLINED', 'CANCELLED', 'REJECTED'].includes(st)
                                        ? 'rejected'
                                        : (['RESCHEDULED', 'RESCHEDULE_REQUESTED'].includes(st) ? 'shortlisted' : 'audition'));
                                return `
                                <div class="ew-panel ew-bridge-row">
                                    <div class="ew-bridge-row-info">
                                        <strong>${esc(a.projectTitle)} ${a.projectType ? `<span class="ew-aud-type-pill">${esc(a.projectType)}</span>` : ''}</strong>
                                        <span class="ew-app-meta">${esc(a.companyName)} • ${esc(a.auditionDate)} ${esc(a.auditionTime)} • ${esc(a.auditionMode)}</span>
                                        <div class="ew-app-meta">${esc(a.locationOrLink || 'Studio / Online')} • <span class="ew-badge ${badgeCls}">${esc(String(a.status || '').replaceAll('_', ' '))}</span></div>
                                    </div>
                                    ${['INVITED', 'SCHEDULED', 'RESCHEDULED'].includes(st) ? `
                                        <div class="ew-bridge-row-actions">
                                            <button type="button" class="ew-btn ew-btn-primary ew-btn-sm pa-acc" data-id="${a.id}">Accept</button>
                                            <button type="button" class="ew-btn ew-btn-outline ew-btn-sm pa-dec" data-id="${a.id}">Decline</button>
                                        </div>` : ''}
                                </div>`;
                            }).join('') || '<div class="ew-bridge-empty">No live studio audition invitations yet.</div>'}
                        </div>
                    </div>

                    <div class="ew-bridge-grid-2">
                        <div class="ew-panel ew-bridge-card">
                            <div class="ew-bridge-head">
                                <div>
                                    <h3>My Casting Contracts</h3>
                                    <span class="ew-bridge-sub">Production agreements &amp; fee terms</span>
                                </div>
                                <span class="ew-bridge-count">${contracts.length}</span>
                            </div>
                            <div class="ew-bridge-list">
                                ${contracts.map((c) => `
                                    <div class="ew-panel ew-bridge-row">
                                        <div class="ew-bridge-row-info">
                                            <strong>${esc(c.contractNumber)}</strong>
                                            <span class="ew-app-meta">${esc(c.serviceDetails)} • ₹${Number(c.agreedAmount || 0).toLocaleString('en-IN')}</span>
                                            <div><span class="ew-badge ${c.contractStatus === 'ACCEPTED' ? 'shortlisted' : 'audition'}">${esc(c.contractStatus)}</span></div>
                                        </div>
                                        ${c.contractStatus === 'SENT' ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm pc-acc" data-id="${c.id}">Accept Contract</button>` : ''}
                                    </div>`).join('') || '<div class="ew-bridge-empty">No casting contracts yet.</div>'}
                            </div>
                        </div>

                        <div class="ew-panel ew-bridge-card">
                            <div class="ew-bridge-head">
                                <div>
                                    <h3>Casting Notifications</h3>
                                    <span class="ew-bridge-sub">Audition schedules, casting application updates &amp; contract alerts</span>
                                </div>
                                <span class="ew-bridge-count">${notifs.length}</span>
                            </div>
                            <div class="ew-bridge-notif-list">
                                ${notifs.slice(0, 8).map((n) => `
                                    <div class="ew-bridge-notif-item">
                                        <strong>${esc(n.title)}</strong>
                                        <p>${esc(n.message)}</p>
                                    </div>`).join('') || '<div class="ew-bridge-empty">No notifications yet.</div>'}
                            </div>
                        </div>
                    </div>

                    <div class="ew-panel ew-bridge-card">
                        <div class="ew-bridge-head">
                            <div>
                                <h3>Discover Service Vendors</h3>
                                <span class="ew-bridge-sub">Book Camera, Audio, Makeup, Lighting &amp; Studio partners for self-tapes or shoots</span>
                            </div>
                        </div>
                        <div class="ew-bridge-search-bar">
                            <input id="pro-ven-cat" class="ew-input" placeholder="Category (Camera, Audio, Makeup...)">
                            <input id="pro-ven-city" class="ew-input" placeholder="City">
                            <button type="button" id="pro-ven-search-btn" class="ew-btn ew-btn-primary ew-btn-sm">Search Vendors</button>
                        </div>
                        <div id="pro-ven-results"></div>
                    </div>
                </div>`;
            document.getElementById('pro-ven-search-btn')?.addEventListener('click', async () => {
                const params = new URLSearchParams();
                const c = document.getElementById('pro-ven-cat').value.trim();
                const l = document.getElementById('pro-ven-city').value.trim();
                if (c) params.set('category', c);
                if (l) params.set('city', l);
                const [vendors, myEnqs] = await Promise.all([
                    api(`/api/professional/vendors/search?${params.toString()}`),
                    api('/api/professional/vendors/enquiries')
                ]);
                const rEl = document.getElementById('pro-ven-results');
                rEl.innerHTML = (vendors.map((v) => `
                    <div class="ew-panel" style="padding:10px;margin-top:8px;display:flex;flex-wrap:wrap;justify-content:space-between;align-items:center;gap:8px;">
                        <div><strong>${esc(v.businessName)}</strong> (${esc(v.vendorCategory)} • ${esc(v.city || '')}) — Starting ₹${v.startingPrice}</div>
                        <div style="display:flex;gap:6px;">
                            <button type="button" class="ew-btn ew-btn-primary ew-btn-sm pv-enq" data-id="${v.vendorId}" data-name="${esc(v.businessName)}">Send Enquiry</button>
                            <button type="button" class="ew-btn ew-btn-outline ew-btn-sm pv-wish" data-id="${v.vendorId}" data-name="${esc(v.businessName)}" data-sub="${esc(v.vendorCategory)}">Shortlist</button>
                        </div>
                    </div>`).join('') || '<p class="ew-app-meta">No vendors matched.</p>')
                    + `<h4 style="margin-top:12px;">My Vendor Enquiries (${myEnqs.length})</h4>`
                    + (myEnqs.map((e) => `<div style="padding:4px 0;"><small><strong>${esc(e.bookingCode)}</strong> — ${esc(e.vendorName)} (${esc(e.eventDate)}) [${esc(e.status)}]</small></div>`).join('') || '<p class="ew-app-meta">No enquiries sent yet.</p>');
                rEl.querySelectorAll('.pv-enq').forEach((b) => b.addEventListener('click', async () => {
                    const dt = prompt(`Required Date (YYYY-MM-DD) for ${b.dataset.name}:`, new Date(Date.now() + 7 * 86400000).toISOString().slice(0, 10));
                    if (!dt) return;
                    const req = prompt('Service Requirements:', 'Portfolio / shoot support');
                    if (req === null) return;
                    await api(`/api/professional/vendors/${b.dataset.id}/enquiry`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ eventDate: dt, requirements: req, eventName: 'Professional Shoot' }) });
                    document.getElementById('pro-ven-search-btn').click();
                }));
                rEl.querySelectorAll('.pv-wish').forEach((b) => b.addEventListener('click', async () => {
                    try {
                        await api('/api/professional/vendors/wishlist', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ targetId: Number(b.dataset.id), title: b.dataset.name, subtitle: b.dataset.sub }) });
                        alert('Shortlisted!');
                    } catch (err) { alert(err.message); }
                }));
            });
            box.querySelectorAll('.pro-live-refresh-btn').forEach((btn) => btn.addEventListener('click', loadLiveAuditionsAndContracts));
            box.querySelectorAll('.po-acc').forEach((b) => b.addEventListener('click', async () => {
                await api(`/api/professional/casting/offers/${b.dataset.id}/respond`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ action: 'ACCEPT' }) });
                loadLiveAuditionsAndContracts();
            }));
            box.querySelectorAll('.po-dec').forEach((b) => b.addEventListener('click', async () => {
                const note = prompt('Optional decline note:', 'Unavailable for shoot dates') || '';
                await api(`/api/professional/casting/offers/${b.dataset.id}/respond`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ action: 'DECLINE', note }) });
                loadLiveAuditionsAndContracts();
            }));
            box.querySelectorAll('.pac-sign').forEach((b) => b.addEventListener('click', async () => {
                const signatureName = prompt('Type your full legal name to digitally sign this agreement:');
                if (!signatureName || !signatureName.trim()) return;
                await api(`/api/professional/casting/artist-contracts/${b.dataset.id}/sign`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ signatureName: signatureName.trim() }) });
                loadLiveAuditionsAndContracts();
            }));
            box.querySelectorAll('.pro-reply-btn').forEach((b) => b.addEventListener('click', async () => {
                const input = b.parentElement.querySelector('.pro-reply-input');
                const messageBody = (input?.value || '').trim();
                if (!messageBody) return;
                await api('/api/professional/casting/studio-messages', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        companyId: Number(b.dataset.cid),
                        projectId: b.dataset.pid ? Number(b.dataset.pid) : null,
                        subject: b.dataset.subj || 'Actor Reply',
                        messageBody
                    })
                });
                loadLiveAuditionsAndContracts();
            }));
            box.querySelectorAll('.mp-pro-resp').forEach((b) => b.addEventListener('click', async () => {
                await api(`/api/professional/movie-promotions/${b.dataset.id}/respond`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ action: b.dataset.act })
                });
                loadLiveAuditionsAndContracts();
            }));
            box.querySelectorAll('.mp-pro-draft').forEach((b) => b.addEventListener('click', async () => {
                const draftUrl = prompt('Paste your Draft Video / Reel Review Link:', b.dataset.cur || 'https://drive.google.com/...');
                if (draftUrl === null) return;
                const livePostUrl = prompt('Live Post URL (leave blank if still in draft review):', '') || '';
                await api(`/api/professional/movie-promotions/${b.dataset.id}/submit-deliverable`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ draftUrl: draftUrl.trim(), livePostUrl: livePostUrl.trim() })
                });
                loadLiveAuditionsAndContracts();
            }));
            box.querySelectorAll('.mp-pro-del').forEach((b) => b.addEventListener('click', async () => {
                if (!confirm('Delete your promotion video link(s) for this expired contract?')) return;
                b.disabled = true;
                try {
                    await api(`/api/professional/movie-promotions/${b.dataset.id}/video`, { method: 'DELETE' });
                    loadLiveAuditionsAndContracts();
                } catch (err) {
                    b.disabled = false;
                    alert(err.message || 'Could not delete promotion video.');
                }
            }));
            box.querySelectorAll('.pa-acc').forEach((b) => b.addEventListener('click', async () => {
                b.disabled = true;
                await api(`/api/professional/casting/auditions/${b.dataset.id}/respond`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ action: 'ACCEPT' }) });
                await loadLiveAuditionsAndContracts();
                window.dispatchEvent(new CustomEvent('ew:audition-updated', { detail: { source: 'bridge' } }));
            }));
            box.querySelectorAll('.pa-dec').forEach((b) => b.addEventListener('click', async () => {
                const reason = prompt('Optional decline reason:', 'Schedule conflict') || '';
                b.disabled = true;
                await api(`/api/professional/casting/auditions/${b.dataset.id}/respond`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ action: 'DECLINE', reason }) });
                await loadLiveAuditionsAndContracts();
                window.dispatchEvent(new CustomEvent('ew:audition-updated', { detail: { source: 'bridge' } }));
            }));
            box.querySelectorAll('.pc-acc').forEach((b) => b.addEventListener('click', async () => {
                await api(`/api/platform/contracts/${b.dataset.id}/status`, { method: 'PATCH', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ status: 'ACCEPTED' }) });
                loadLiveAuditionsAndContracts();
            }));
        } catch {
            // Ignore if not signed in as ACTOR
        }
    }

    window.refreshProLiveCastingPanel = loadLiveAuditionsAndContracts;
    window.addEventListener('ew:audition-updated', (e) => {
        if (e?.detail?.source === 'bridge') return;
        loadLiveAuditionsAndContracts();
    });

    loadLiveAuditionsAndContracts();
})();
