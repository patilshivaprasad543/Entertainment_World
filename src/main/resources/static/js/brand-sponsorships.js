(() => {
    'use strict';

    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');

    const inr = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');

    const state = {
        opportunities: [],
        applications: [],
        brandAssets: { brand_company_name: '', brand_email: '', brand_logo_url: '', promotionalVideos: [] },
        followers: { totalFollowers: 0, breakdown: {}, followers: [] },
        selectedOpp: null
    };

    async function api(url, opts = {}) {
        const jwt = sessionStorage.getItem('ew_brand_jwt');
        const res = await fetch(url, {
            credentials: 'same-origin',
            ...opts,
            headers: {
                'Content-Type': 'application/json',
                ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}),
                ...(opts.headers || {})
            }
        });
        const text = await res.text();
        let data = null;
        try { data = text ? JSON.parse(text) : null; } catch (_) { data = text; }
        if (!res.ok) throw new Error((data && (data.message || data.error || data.detail)) || ('Request failed (' + res.status + ')'));
        return data;
    }

    function showToast(msg, isErr) {
        let el = document.getElementById('spn-brand-toast');
        if (!el) {
            el = document.createElement('div');
            el.id = 'spn-brand-toast';
            el.style.cssText = 'position:fixed;bottom:24px;right:24px;z-index:99999;padding:12px 18px;border-radius:12px;font-weight:700;font-size:13.5px;color:#fff;box-shadow:0 12px 28px rgba(15,23,42,.28);';
            document.body.appendChild(el);
        }
        el.textContent = msg;
        el.style.background = isErr ? '#b91c1c' : '#047857';
        el.style.display = 'block';
        clearTimeout(el._t);
        el._t = setTimeout(() => { el.style.display = 'none'; }, 4500);
    }

    function ensureWorkspaceSidebarLocked() {
        const lockedName = state.brandAssets?.brand_company_name;
        const lockedEmail = state.brandAssets?.brand_email;
        const sharedLogo = window.__ewBrandProfileState?.companyLogo || state.brandAssets?.brand_logo_url || '';
        if (!lockedName) return;
        const sideName = document.getElementById('sidebarBrandName');
        const sideMark = document.getElementById('sidebarBrandMark');
        const sideProfName = document.getElementById('sidebarProfileCompanyName');
        const sideProfAv = document.getElementById('sidebarProfileAvatar');
        const topLabel = document.getElementById('brandLabel');
        const emailLabel = document.getElementById('accountEmailLabel');
        if (sideName && sideName.textContent.trim() !== lockedName) sideName.textContent = lockedName;
        if (sideMark) {
            if (sharedLogo && typeof window.updateBrandAvatar === 'function') {
                const existingImg = sideMark.querySelector('img');
                if (!existingImg || existingImg.getAttribute('src') !== sharedLogo) {
                    window.updateBrandAvatar(lockedName, sharedLogo);
                }
            } else if (!sideMark.querySelector('img')) {
                sideMark.textContent = lockedName.charAt(0).toUpperCase();
            }
        }
        if (sideProfName && sideProfName.textContent.trim() !== lockedName) sideProfName.textContent = lockedName;
        if (sideProfAv && !sideProfAv.querySelector('img')) sideProfAv.textContent = lockedName.charAt(0).toUpperCase();
        if (topLabel && topLabel.textContent.trim() !== lockedName) topLabel.textContent = lockedName;
        if (emailLabel && lockedEmail && emailLabel.textContent.trim() !== lockedEmail) emailLabel.textContent = lockedEmail;
    }

    document.addEventListener('ew:brand-logo-updated', (e) => {
        if (e?.detail && state.brandAssets) {
            state.brandAssets.brand_logo_url = e.detail.logoUrl || '';
            if (e.detail.brandName) state.brandAssets.brand_company_name = e.detail.brandName;
        }
    });

    async function loadBrandAssets() {
        try {
            state.brandAssets = await api('/api/brand/sponsorships/brand-assets');
            ensureWorkspaceSidebarLocked();
            renderOfferMediaPickers();
        } catch (_) {}
    }

    function renderOfferMediaPickers() {
        const logoRow = document.getElementById('spnOfferLogoRow');
        if (logoRow) {
            logoRow.innerHTML = state.brandAssets.brand_logo_url
                ? `<div style="display:flex;align-items:center;gap:10px;"><img src="${esc(state.brandAssets.brand_logo_url)}" alt="Logo" style="height:32px;border-radius:6px;border:1px solid #e2e8f0;"><label style="display:flex;align-items:center;gap:6px;cursor:pointer;"><input type="checkbox" id="spnOfferIncludeLogo" checked> <span>Auto-attach <strong>${esc(state.brandAssets.brand_company_name)}</strong> Brand Logo</span></label></div>`
                : `<span>Brand: <strong>${esc(state.brandAssets.brand_company_name || 'Your Brand')}</strong> (${esc(state.brandAssets.brand_email || '')})</span>`;
        }
        const vidsBox = document.getElementById('spnOfferVideosBox');
        if (vidsBox) {
            const vids = state.brandAssets.promotionalVideos || [];
            vidsBox.innerHTML = vids.length
                ? vids.map((v, i) => `
                    <label class="ev-check-pill">
                        <input type="checkbox" class="spn-offer-video" data-idx="${i}" checked>
                        <span>🎬 ${esc(v.title)}</span>
                    </label>
                `).join('')
                : '<span class="muted" style="font-size:12px;">No Promotional Videos uploaded yet in Brand Dashboard.</span>';
        }
    }

    async function loadFollowersBreakdown() {
        const card = document.getElementById('brandFollowersBreakdownCard');
        const heroFollowers = document.getElementById('ovHeroFollowers');
        if (!card && !heroFollowers) return;
        try {
            const data = await api('/api/brand-network/brand-followers');
            state.followers = data;
            if (heroFollowers) heroFollowers.textContent = String(Number(data.totalFollowers || 0));
            if (card) {
                card.innerHTML = `
                    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
                        <div>
                            <div class="eyebrow" style="margin-bottom:4px;">FOLLOW THE BRAND NETWORK</div>
                            <h3 style="margin:0;font-size:20px;">Followers: <span style="color:#be123c;">${Number(data.totalFollowers || 0)}</span></h3>
                            <p class="muted" style="margin:4px 0 0;font-size:13px;">Followers receive instant alerts when ${esc(data.brand_company_name)} uploads Promotional Videos, sponsors events, or shares VIP perks.</p>
                        </div>
                        <button type="button" id="spnOpenPerkModalBtn" class="button" style="white-space:nowrap;">+ Send Follower Perk / VIP Invite</button>
                    </div>
                `;
            }
        } catch (err) {
            if (card) card.innerHTML = `<div class="muted">Followers unavailable: ${esc(err.message)}</div>`;
        }
    }

    async function loadOpportunities(silent = false) {
        const grid = document.getElementById('spnOpenEventsGrid');
        if (!grid) return;
        if (!silent && !state.opportunities.length) {
            grid.innerHTML = '<div class="empty">Loading open sponsorship events...</div>';
        }
        try {
            const params = new URLSearchParams();
            const city = (document.getElementById('spnFilterCity')?.value || '').trim();
            const comp = (document.getElementById('spnFilterCompany')?.value || '').trim();
            const date = (document.getElementById('spnFilterDate')?.value || '').trim();
            const budget = (document.getElementById('spnFilterBudget')?.value || '').trim();
            const q = (document.getElementById('spnFilterQuery')?.value || '').trim();
            if (city) params.set('city', city);
            if (comp) params.set('companyName', comp);
            if (date) params.set('date', date);
            if (budget) params.set('tierBudget', budget);
            if (q) params.set('q', q);
            const qs = params.toString() ? '?' + params.toString() : '';
            const rows = await api('/api/brand/sponsorships/opportunities' + qs);
            state.opportunities = Array.isArray(rows) ? rows : [];
            renderOpportunities();
        } catch (err) {
            grid.innerHTML = `<div class="empty">${esc(err.message)}</div>`;
        }
    }

    function renderOpportunities() {
        const grid = document.getElementById('spnOpenEventsGrid');
        if (!grid) return;
        if (!state.opportunities.length) {
            grid.innerHTML = '<div class="empty">No matching open events seeking sponsors right now.</div>';
            return;
        }
        grid.innerHTML = state.opportunities.map(o => {
            const existingApps = (state.applications || []).filter(a => a.opportunityCode === o.opportunityCode);
            const appBadgesHtml = existingApps.map(a => {
                const stMeta = formatStatusBadge(a);
                return `<div style="display:inline-flex;align-items:center;gap:6px;padding:4px 9px;border-radius:999px;font-size:11px;font-weight:700;background:${stMeta.bg};color:${stMeta.color};margin-right:4px;margin-top:2px;">✓ ${esc(a.referenceCode)} · ${esc(a.selectedTier)}: ${esc(stMeta.label)}</div>`;
            }).join('');
            return `
            <article class="profile-card" style="display:flex;flex-direction:column;gap:10px;">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                    <span class="nav-plan-badge" style="background:#fff1f2;color:#be123c;">${esc(o.opportunityCode)}</span>
                    <span class="muted" style="font-size:12px;">${esc(o.city)}${o.venueLocality ? ' · ' + esc(o.venueLocality) : ''} &bull; ${esc(o.category)}</span>
                </div>
                <h3 style="margin:0;font-size:17px;">${esc(o.eventTitle)}</h3>
                ${appBadgesHtml ? `<div style="display:flex;flex-wrap:wrap;gap:4px;">${appBadgesHtml}</div>` : ''}
                <div style="font-size:13px;color:#334155;">
                    <strong>${esc(o.event_company_name)}</strong>
                    <div class="muted" style="font-size:12px;">${esc(o.event_company_email)}</div>
                </div>
                <div style="font-size:12.5px;color:#475569;">
                    Dates: <strong>${esc(o.startDate || 'TBD')}</strong> to <strong>${esc(o.endDate || 'TBD')}</strong> &bull;
                    Footfall: <strong>${Number(o.expectedFootfall || 0).toLocaleString('en-IN')}</strong>
                </div>
                ${o.description ? `<p class="muted" style="margin:0;font-size:12.5px;line-height:1.45;">${esc(o.description)}</p>` : ''}
                <div style="display:flex;flex-direction:column;gap:6px;margin-top:4px;">
                    ${(o.tiers || []).map(t => `
                        <div style="padding:8px 10px;border-radius:10px;background:#f8fafc;border:1px solid #e2e8f0;font-size:12px;">
                            <div style="display:flex;justify-content:space-between;font-weight:700;">
                                <span>${esc(t.tierName)}</span>
                                <span style="color:#be123c;">${esc(t.rateType === 'Product Barter Value' ? 'Barter Value ' : '')}${inr(t.rateInr)}</span>
                            </div>
                            <div class="muted" style="margin-top:2px;">${esc(t.deliverables)}</div>
                        </div>
                    `).join('')}
                </div>
                <div style="margin-top:auto;padding-top:8px;display:flex;gap:8px;flex-wrap:wrap;">
                    <button type="button" class="button spn-apply-btn" data-code="${esc(o.opportunityCode)}" style="flex:1;">Collaborate</button>
                    <button type="button" class="button secondary spn-negotiate-btn" data-code="${esc(o.opportunityCode)}" style="flex:1;">Negotiate</button>
                    <button type="button" class="button secondary spn-decline-opp-btn" data-code="${esc(o.opportunityCode)}" style="color:#b91c1c;border-color:#fecaca;">Decline</button>
                </div>
            </article>
        `;
        }).join('');
    }

    async function loadApplications() {
        try {
            const rows = await api('/api/brand/sponsorships/applications');
            state.applications = Array.isArray(rows) ? rows : [];
            const badge = document.getElementById('sidebarSponsorEventsCount');
            if (badge) badge.textContent = String(state.applications.length);
            renderTrackingTables();
            if (state.opportunities.length) renderOpportunities();
            ensureWorkspaceSidebarLocked();
        } catch (err) {
            const tb1 = document.getElementById('spnTrackingTbodyOverview');
            const tb2 = document.getElementById('spnTrackingTbodyTab');
            [tb1, tb2].forEach(tb => {
                if (tb) tb.innerHTML = `<tr><td colspan="7" style="color:#b91c1c;">${esc(err.message)}</td></tr>`;
            });
        }
    }

    function formatStatusBadge(a) {
        const map = {
            OPEN_OFFER: { label: 'Open Offer', bg: '#eef2ff', color: '#3730a3' },
            APPLIED: { label: 'Applied / Collaborate', bg: '#fef3c7', color: '#92400e' },
            NEGOTIATING: { label: 'Negotiating', bg: '#ffedd5', color: '#9a3412' },
            ACCEPTED: { label: 'Approved - Pay Advance', bg: '#fff1f2', color: '#be123c' },
            ADVANCE_PAID: { label: 'Live / Advance Paid', bg: '#ecfdf5', color: '#065f46' },
            DISPATCH_CONFIRMED: { label: 'Live / Dispatch Confirmed', bg: '#ecfdf5', color: '#065f46' },
            PROOF_UPLOADED: { label: 'Proof Uploaded', bg: '#e0f2fe', color: '#0369a1' },
            COMPLETED: { label: 'Completed', bg: '#dcfce7', color: '#166534' },
            DECLINED: { label: 'Declined', bg: '#fee2e2', color: '#991b1b' }
        };
        const info = map[a.status] || { label: a.status, bg: '#f1f5f9', color: '#334155' };
        return `<span style="display:inline-block;padding:4px 10px;border-radius:999px;font-size:11.5px;font-weight:700;background:${info.bg};color:${info.color};white-space:nowrap;">${esc(info.label)}</span>`;
    }

    function renderTrackingTables() {
        const rowsHtml = !state.applications.length
            ? '<tr><td colspan="8" class="muted" style="text-align:center;padding:18px;">No event sponsorships yet. Post a Sponsorship Offer or apply to an event above.</td></tr>'
            : state.applications.map(a => {
                const isBarter = a.selectedTier === 'Product Barter';
                const proofs = Array.isArray(a.proofFiles) ? a.proofFiles : [];
                const vids = Array.isArray(a.attachedPromoVideos) ? a.attachedPromoVideos : [];
                let payBtns = [];

                if (!isBarter && a.status === 'ACCEPTED') {
                    payBtns.push(`<button type="button" class="button spn-pay-btn" data-ref="${esc(a.referenceCode)}" data-stage="ADVANCE" style="padding:6px 10px;font-size:12px;">Pay 50% Advance ₹</button>`);
                }
                if (isBarter && a.status === 'ACCEPTED') {
                    payBtns.push(`<button type="button" class="button spn-barter-btn" data-ref="${esc(a.referenceCode)}" style="padding:6px 10px;font-size:12px;">Confirm Product Dispatch</button>`);
                }
                if (!isBarter && a.status === 'PROOF_UPLOADED') {
                    payBtns.push(`<button type="button" class="button spn-pay-btn" data-ref="${esc(a.referenceCode)}" data-stage="BALANCE" style="padding:6px 10px;font-size:12px;">Release 50% Balance &amp; Complete</button>`);
                }
                if (!isBarter && (a.paymentStatus === 'ADVANCE_PAID_50' || a.paymentStatus === 'PAID_100')) {
                    payBtns.push(`<button type="button" class="button secondary spn-inv-btn" data-ref="${esc(a.referenceCode)}" style="padding:6px 10px;font-size:12px;">GST Invoice</button>`);
                }

                const canRate = (a.status === 'COMPLETED' || (isBarter && a.status === 'PROOF_UPLOADED')) && !a.rating;
                const followHtml = a.event_company_email && window.EWBrandFollow
                    ? `<div style="margin-top:4px;">${window.EWBrandFollow.renderFollowButton(a.event_company_name, a.event_company_email)}</div>`
                    : '';

                return `
                    <tr>
                        <td>
                            <div style="display:flex;align-items:center;gap:6px;">
                                <strong>${esc(a.referenceCode)}</strong>
                                <button type="button" class="button secondary spn-copy-code" data-code="${esc(a.referenceCode)}" title="Copy Code" style="padding:2px 6px;font-size:11px;">Copy</button>
                            </div>
                        </td>
                        <td>
                            <strong>${esc(a.eventTitle)}</strong>
                            <div class="muted" style="font-size:11.5px;">${esc(a.eventCategory || '')}${a.eventCity ? ' · ' + esc(a.eventCity) : ''}</div>
                            <div style="font-size:12px;margin-top:2px;">${esc(a.event_company_name || 'Open to Event Companies')}</div>
                            ${followHtml}
                        </td>
                        <td>
                            <strong>${esc(a.selectedTier)}</strong>
                            <div class="muted" style="font-size:11.5px;max-width:200px;">${esc(a.tierDeliverables || a.customDeliverableNotes || '')}</div>
                        </td>
                        <td style="font-size:12px;">
                            <div>${esc(a.eventStartDate || 'Flexible')}${a.eventEndDate ? ' → ' + esc(a.eventEndDate) : ''}</div>
                            <div class="muted">${a.expectedFootfall ? Number(a.expectedFootfall).toLocaleString('en-IN') + ' footfall' : ''}</div>
                        </td>
                        <td>
                            <div><strong>${inr(a.totalAmountInr != null ? a.totalAmountInr : a.tierRateInr)}</strong></div>
                            <div class="muted" style="font-size:11px;">${esc(a.paymentStatus)}${a.paymentMethod ? ' · ' + esc(a.paymentMethod) : ''}</div>
                            <div style="display:flex;gap:5px;flex-wrap:wrap;margin-top:5px;">${payBtns.join('')}</div>
                        </td>
                        <td>
                            ${vids.map(v => `<span style="display:inline-block;padding:2px 7px;border-radius:999px;background:#fff1f2;color:#be123c;font-size:11px;font-weight:600;margin:0 4px 4px 0;">🎬 ${esc(v.title || 'Promo Video')}</span>`).join('')}
                            ${proofs.length
                                ? proofs.map(p => `<a href="${esc(p.fileUrl)}" target="_blank" style="display:block;font-size:12px;color:#0369a1;font-weight:600;">📎 ${esc(p.fileName || 'Execution Proof')}</a>`).join('')
                                : '<div class="muted" style="font-size:11.5px;">Awaiting Proof</div>'}
                        </td>
                        <td>${formatStatusBadge(a)}</td>
                        <td>
                            ${a.rating
                                ? `<div><strong>${a.rating} ★</strong></div><div class="muted" style="font-size:11px;">${esc(a.feedback || '')}</div>`
                                : (canRate
                                    ? `<button type="button" class="button secondary spn-rate-btn" data-ref="${esc(a.referenceCode)}" style="padding:6px 10px;font-size:12px;">Rate (1-5 ★)</button>`
                                    : '<span class="muted" style="font-size:11.5px;">Unlocks on completion</span>')}
                        </td>
                    </tr>
                `;
            }).join('');

        ['spnTrackingTbodyOverview', 'spnTrackingTbodyTab'].forEach(id => {
            const tb = document.getElementById(id);
            if (tb) tb.innerHTML = rowsHtml;
        });
    }

    function openApplySheet(oppCode) {
        const opp = state.opportunities.find(o => o.opportunityCode === oppCode);
        if (!opp) return;
        state.selectedOpp = opp;
        const modal = document.getElementById('spnApplySheetModal');
        if (!modal) return;
        document.getElementById('spnApplyOppCode').value = opp.opportunityCode;
        document.getElementById('spnApplyTitle').textContent = `${opp.eventTitle} (${opp.opportunityCode})`;
        document.getElementById('spnApplySubtitle').textContent = `${opp.event_company_name} (${opp.event_company_email}) · ${opp.city} · ${opp.startDate || ''} to ${opp.endDate || ''}`;

        const tierSelect = document.getElementById('spnApplyTierSelect');
        tierSelect.innerHTML = (opp.tiers || []).map(t =>
            `<option value="${esc(t.tierName)}">${esc(t.tierName)} — ${inr(t.rateInr)} (${esc(t.rateType || 'INR')})</option>`
        ).join('');

        const logoPreview = document.getElementById('spnApplyLogoPreview');
        if (logoPreview) {
            logoPreview.innerHTML = state.brandAssets.brand_logo_url
                ? `<img src="${esc(state.brandAssets.brand_logo_url)}" alt="Brand Logo" style="height:36px;border-radius:6px;border:1px solid #e2e8f0;"> <span>${esc(state.brandAssets.brand_company_name)} Logo Auto-Attached</span>`
                : `<span>Brand: <strong>${esc(state.brandAssets.brand_company_name)}</strong> (${esc(state.brandAssets.brand_email)})</span>`;
        }

        const vidBox = document.getElementById('spnApplyVideosList');
        const vids = state.brandAssets.promotionalVideos || [];
        vidBox.innerHTML = vids.length
            ? vids.map((v, i) => `
                <label style="display:flex;align-items:center;gap:8px;font-size:12.5px;padding:6px 8px;border:1px solid #e2e8f0;border-radius:8px;background:#f8fafc;">
                    <input type="checkbox" class="spn-attach-video" data-idx="${i}" checked>
                    <span><strong>${esc(v.title)}</strong> (${esc(v.category || 'Brand Promo')})</span>
                </label>
            `).join('')
            : '<div class="muted" style="font-size:12px;">No Promotional Videos uploaded yet in Brand Dashboard.</div>';

        modal.hidden = false;
        ensureWorkspaceSidebarLocked();
    }

    function openPaymentModal(refCode, stage) {
        const app = state.applications.find(a => a.referenceCode === refCode);
        if (!app) return;
        document.getElementById('spnPayRef').value = refCode;
        document.getElementById('spnPayStage').value = stage;
        const isBalance = stage === 'BALANCE';
        const amt = isBalance ? Number(app.balanceAmountInr || 0) : Number(app.advanceAmountInr || app.totalAmountInr || 0);
        document.getElementById('spnPayTitle').textContent = isBalance ? `Release 50% Balance — ${refCode}` : `Pay Event Company — ${refCode}`;
        document.getElementById('spnPaySummary').innerHTML = `
            <div><strong>${esc(app.eventTitle)}</strong> (${esc(app.selectedTier)})</div>
            <div class="muted" style="font-size:12.5px;">Payee: ${esc(app.event_company_name)} (${esc(app.event_company_email)})</div>
            <div style="margin-top:6px;font-size:18px;font-weight:800;color:#be123c;" id="spnPayAmountDisplay">${inr(amt)}</div>
        `;
        const optWrap = document.getElementById('spnPayOptionWrap');
        if (optWrap) optWrap.hidden = isBalance;
        document.getElementById('spnPayGstin').value = app.gstin || '';
        document.getElementById('spnPaymentModal').hidden = false;
    }

    document.addEventListener('click', async (e) => {
        const copyBtn = e.target.closest('.spn-copy-code');
        if (copyBtn) {
            const code = copyBtn.dataset.code || '';
            try { await navigator.clipboard.writeText(code); } catch (_) {}
            showToast(`Copied ${code}!`);
            return;
        }
        const applyBtn = e.target.closest('.spn-apply-btn');
        if (applyBtn) {
            openApplySheet(applyBtn.dataset.code);
            return;
        }
        const negBtn = e.target.closest('.spn-negotiate-btn');
        if (negBtn) {
            const opp = state.opportunities.find(o => o.opportunityCode === negBtn.dataset.code);
            if (!opp) return;
            document.getElementById('spnNegOppCode').value = opp.opportunityCode;
            document.getElementById('spnNegTitle').textContent = `Negotiate: ${opp.eventTitle}`;
            const sel = document.getElementById('spnNegTierSelect');
            sel.innerHTML = (opp.tiers || []).map(t => `<option value="${esc(t.tierName)}" data-rate="${Number(t.rateInr || 0)}">${esc(t.tierName)} (${inr(t.rateInr)})</option>`).join('');
            const firstRate = (opp.tiers && opp.tiers[0]) ? Number(opp.tiers[0].rateInr || 0) : 0;
            document.getElementById('spnNegAmount').value = firstRate;
            sel.onchange = () => {
                const chosen = sel.options[sel.selectedIndex];
                if (chosen) document.getElementById('spnNegAmount').value = Number(chosen.dataset.rate || 0);
            };
            document.getElementById('spnNegotiateModal').hidden = false;
            return;
        }
        const decBtn = e.target.closest('.spn-decline-opp-btn');
        if (decBtn) {
            const reason = window.prompt('Optional reason for declining this event sponsorship:', 'Not aligned with current campaign schedule');
            if (reason === null) return;
            try {
                await api('/api/brand/sponsorships/respond', {
                    method: 'POST',
                    body: JSON.stringify({
                        opportunityCode: decBtn.dataset.code,
                        action: 'DECLINE',
                        notes: reason.trim()
                    })
                });
                showToast('Declined event sponsorship. Event Company notified.');
                await loadApplications();
            } catch (err) { showToast(err.message, true); }
            return;
        }
        const payBtn = e.target.closest('.spn-pay-btn');
        if (payBtn) {
            openPaymentModal(payBtn.dataset.ref, payBtn.dataset.stage || 'ADVANCE');
            return;
        }
        const barterBtn = e.target.closest('.spn-barter-btn');
        if (barterBtn) {
            const ref = barterBtn.dataset.ref;
            document.getElementById('spnBarterRef').value = ref;
            document.getElementById('spnBarterModal').hidden = false;
            return;
        }
        const rateBtn = e.target.closest('.spn-rate-btn');
        if (rateBtn) {
            document.getElementById('spnRateRef').value = rateBtn.dataset.ref;
            document.getElementById('spnRateModal').hidden = false;
            return;
        }
        const invBtn = e.target.closest('.spn-inv-btn');
        if (invBtn) {
            try {
                const inv = await api(`/api/brand/sponsorships/applications/${encodeURIComponent(invBtn.dataset.ref)}/invoice`);
                const body = document.getElementById('spnInvoiceBody');
                body.innerHTML = `
                    <div style="border:1px solid #e2e8f0;border-radius:12px;padding:14px;background:#f8fafc;font-size:13px;line-height:1.6;">
                        <div><strong>Invoice No:</strong> ${esc(inv.invoiceNumber)} &nbsp;|&nbsp; <strong>Ref:</strong> ${esc(inv.referenceCode)}</div>
                        <div><strong>Billed To (Brand):</strong> ${esc(inv.brand_company_name)} (${esc(inv.brand_email)})</div>
                        <div><strong>GSTIN:</strong> ${esc(inv.gstin)}</div>
                        <div><strong>Supplier (Event Co.):</strong> ${esc(inv.event_company_name)} (${esc(inv.event_company_email)})</div>
                        <div><strong>Event &amp; Tier:</strong> ${esc(inv.eventTitle)} — ${esc(inv.selectedTier)}</div>
                        <hr style="border:0;border-top:1px solid #cbd5e1;margin:8px 0;">
                        <div>Base Amount: <strong>${inr(inv.baseAmountInr)}</strong></div>
                        <div>GST (18%): <strong>${inr(inv.gstAmountInr)}</strong></div>
                        <div style="font-size:16px;">Total Amount: <strong style="color:#be123c;">${inr(inv.totalAmountInr)}</strong></div>
                        <div>Advance Paid: ${inr(inv.advancePaidInr)} &nbsp;|&nbsp; Balance Paid: ${inr(inv.balancePaidInr)}</div>
                        <div>Method: ${esc(inv.paymentMethod)} &nbsp;|&nbsp; Status: ${esc(inv.paymentStatus)}</div>
                    </div>
                `;
                document.getElementById('spnInvoiceModal').hidden = false;
            } catch (err) { showToast(err.message, true); }
            return;
        }
        if (e.target.closest('#spnOpenPerkModalBtn')) {
            document.getElementById('spnPerkModal').hidden = false;
        }
    });

    document.getElementById('spnPostOfferForm')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const types = [];
        document.querySelectorAll('.spn-offer-type:checked').forEach(cb => types.push(cb.value));
        if (!types.length) {
            showToast('Please select at least one Event Type to sponsor.', true);
            return;
        }
        const selectedTier = document.querySelector('input[name="spnOfferTier"]:checked')?.value || 'Title Sponsor';
        const vids = state.brandAssets.promotionalVideos || [];
        const attachedPromoVideos = [];
        document.querySelectorAll('.spn-offer-video:checked').forEach(cb => {
            const idx = Number(cb.dataset.idx);
            if (vids[idx]) attachedPromoVideos.push(vids[idx]);
        });
        const includeLogo = document.getElementById('spnOfferIncludeLogo')?.checked !== false;
        try {
            const created = await api('/api/brand/sponsorships/offers', {
                method: 'POST',
                body: JSON.stringify({
                    eventTypes: types.join(', '),
                    city: document.getElementById('spnOfferCity').value.trim(),
                    startDate: document.getElementById('spnOfferStart').value,
                    endDate: document.getElementById('spnOfferEnd').value,
                    selectedTier,
                    budgetInr: Number(document.getElementById('spnOfferBudget').value || 0),
                    expectedFootfall: Number(document.getElementById('spnOfferFootfall').value || 1000),
                    brandLogoUrl: includeLogo ? (state.brandAssets.brand_logo_url || '') : '',
                    attachedPromoVideos,
                    deliverableNotes: document.getElementById('spnOfferNotes').value.trim()
                })
            });
            showToast(`Published Sponsorship Offer ${created.referenceCode}! Visible to Event Companies.`);
            await loadApplications();
        } catch (err) {
            showToast(err.message, true);
        }
    });

    document.getElementById('spnApplyForm')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const oppCode = document.getElementById('spnApplyOppCode').value;
        const selectedTier = document.getElementById('spnApplyTierSelect').value;
        const customDeliverableNotes = document.getElementById('spnApplyNotes').value.trim();
        const vids = state.brandAssets.promotionalVideos || [];
        const attachedPromoVideos = [];
        document.querySelectorAll('.spn-attach-video:checked').forEach(cb => {
            const idx = Number(cb.dataset.idx);
            if (vids[idx]) attachedPromoVideos.push(vids[idx]);
        });
        try {
            const created = await api('/api/brand/sponsorships/apply', {
                method: 'POST',
                body: JSON.stringify({
                    opportunityCode: oppCode,
                    selectedTier,
                    brandLogoUrl: state.brandAssets.brand_logo_url || '',
                    attachedPromoVideos,
                    customDeliverableNotes
                })
            });
            document.getElementById('spnApplySheetModal').hidden = true;
            showToast(`Applied for ${selectedTier} (${created.referenceCode})! Followers & Event Company notified.`);
            await loadApplications();
        } catch (err) { showToast(err.message, true); }
    });

    document.getElementById('spnPayOptionSelect')?.addEventListener('change', (e) => {
        const ref = document.getElementById('spnPayRef').value;
        const app = state.applications.find(a => a.referenceCode === ref);
        if (!app) return;
        const stage = e.target.value;
        document.getElementById('spnPayStage').value = stage;
        const amt = stage === 'FULL' ? Number(app.totalAmountInr || 0) : Number(app.advanceAmountInr || 0);
        const disp = document.getElementById('spnPayAmountDisplay');
        if (disp) disp.textContent = inr(amt);
    });

    document.getElementById('spnPaymentForm')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const ref = document.getElementById('spnPayRef').value;
        const stage = document.getElementById('spnPayStage').value;
        const paymentMethod = document.getElementById('spnPayMethodSelect').value;
        const gstin = document.getElementById('spnPayGstin').value.trim();
        const app = state.applications.find(a => a.referenceCode === ref);
        const amt = stage === 'BALANCE'
            ? Number(app?.balanceAmountInr || 0)
            : (stage === 'FULL' ? Number(app?.totalAmountInr || 0) : Number(app?.advanceAmountInr || app?.totalAmountInr || 0));
        const submitBtn = e.currentTarget.querySelector('button[type="submit"]');
        try {
            let paymentRef = '';
            if (amt > 0) {
                if (!window.EWRazorpay) throw new Error('Razorpay Checkout utility is not loaded.');
                const verifyRes = await window.EWRazorpay.checkout({
                    amount: amt,
                    currency: 'INR',
                    receipt: `spn_${ref}_${stage}`,
                    description: `Event Sponsorship ${ref} (${stage})`,
                    defaultMethod: paymentMethod,
                    buttonEl: submitBtn,
                    metadata: { moduleType: 'EVENT_SPONSORSHIP', referenceCode: ref, stage, gstin }
                });
                paymentRef = verifyRes?.razorpayPaymentId || verifyRes?.paymentId || '';
            }
            await api(`/api/brand/sponsorships/applications/${encodeURIComponent(ref)}/pay`, {
                method: 'POST',
                body: JSON.stringify({ stage, paymentMethod, gstin, paymentRef })
            });
            document.getElementById('spnPaymentModal').hidden = true;
            showToast(`Razorpay HMAC-SHA256 Verified! Payment (${stage}) recorded for ${ref}.`);
            await loadApplications();
            if (window.EWRazorpay && document.querySelector('#brand-razorpay-billing-history')) {
                window.EWRazorpay.renderHistoryPanel('#brand-razorpay-billing-history', 'Verified Brand Razorpay Payments').catch(() => {});
            }
        } catch (err) {
            if (err && err.cancelled) return;
            showToast(err.message, true);
        }
    });

    document.getElementById('spnBarterForm')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const ref = document.getElementById('spnBarterRef').value;
        try {
            await api(`/api/brand/sponsorships/applications/${encodeURIComponent(ref)}/barter-dispatch`, {
                method: 'POST',
                body: JSON.stringify({
                    trackingNumber: document.getElementById('spnBarterTracking').value.trim(),
                    dispatchNote: document.getElementById('spnBarterNote').value.trim()
                })
            });
            document.getElementById('spnBarterModal').hidden = true;
            showToast(`Product dispatch confirmed for ${ref}! Event Company can now upload Proof.`);
            await loadApplications();
        } catch (err) { showToast(err.message, true); }
    });

    document.getElementById('spnRateForm')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const ref = document.getElementById('spnRateRef').value;
        try {
            await api(`/api/brand/sponsorships/applications/${encodeURIComponent(ref)}/rate`, {
                method: 'POST',
                body: JSON.stringify({
                    rating: Number(document.getElementById('spnRateStars').value || 5),
                    feedback: document.getElementById('spnRateFeedback').value.trim()
                })
            });
            document.getElementById('spnRateModal').hidden = true;
            showToast(`Thank you! Rating saved for ${ref}.`);
            await loadApplications();
        } catch (err) { showToast(err.message, true); }
    });

    document.getElementById('spnPerkForm')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            const res = await api('/api/brand-network/announce-perk', {
                method: 'POST',
                body: JSON.stringify({
                    title: document.getElementById('spnPerkTitle').value.trim(),
                    promoCode: document.getElementById('spnPerkCode').value.trim(),
                    message: document.getElementById('spnPerkMsg').value.trim()
                })
            });
            document.getElementById('spnPerkModal').hidden = true;
            document.getElementById('spnPerkForm').reset();
            showToast(`Follower-only perk sent to ${res.notifiedFollowers || 0} followers!`);
        } catch (err) { showToast(err.message, true); }
    });

    document.getElementById('spnNegotiateForm')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            const created = await api('/api/brand/sponsorships/respond', {
                method: 'POST',
                body: JSON.stringify({
                    opportunityCode: document.getElementById('spnNegOppCode').value,
                    action: 'NEGOTIATE',
                    selectedTier: document.getElementById('spnNegTierSelect').value,
                    proposedAmountInr: Number(document.getElementById('spnNegAmount').value || 0),
                    notes: document.getElementById('spnNegNotes').value.trim(),
                    brandLogoUrl: state.brandAssets.brand_logo_url || '',
                    attachedPromoVideos: state.brandAssets.promotionalVideos || []
                })
            });
            document.getElementById('spnNegotiateModal').hidden = true;
            document.getElementById('spnNegotiateForm').reset();
            showToast(`Negotiation offer (${created.referenceCode}) sent to Event Company!`);
            await loadApplications();
        } catch (err) { showToast(err.message, true); }
    });

    document.getElementById('spnRefreshEventsBtn')?.addEventListener('click', () => {
        loadOpportunities();
        loadApplications();
    });

    setInterval(() => {
        if (!document.hidden) {
            loadOpportunities(true);
            loadApplications();
        }
    }, 10000);

    document.querySelectorAll('[data-close-spn-modal]').forEach(btn => {
        btn.addEventListener('click', () => {
            const target = document.getElementById(btn.dataset.closeSpnModal);
            if (target) target.hidden = true;
        });
    });

    async function init() {
        await loadBrandAssets();
        await Promise.all([loadFollowersBreakdown(), loadOpportunities(), loadApplications()]);
    }

    document.addEventListener('click', (e) => {
        if (e.target.closest('[data-page="sponsor-events"]')) {
            loadOpportunities(true);
            loadApplications();
        }
    });

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', () => setTimeout(init, 350));
    } else {
        setTimeout(init, 350);
    }
})();
