(function () {
    'use strict';

    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;').replace(/'/g, '&#39;');

    async function api(url, opts) {
        const res = await fetch(url, Object.assign({
            credentials: 'same-origin',
            headers: { 'Content-Type': 'application/json' }
        }, opts || {}));
        const text = await res.text();
        let data = null;
        try { data = text ? JSON.parse(text) : null; } catch (_) { data = text; }
        if (!res.ok) {
            throw new Error((data && (data.message || data.error)) || ('Request failed (' + res.status + ')'));
        }
        return data;
    }

    function showMsg(msg, isErr) {
        const box = document.getElementById('pro-brands-status');
        if (!box) return;
        box.textContent = msg;
        box.style.display = 'block';
        box.style.background = isErr ? 'rgba(220, 38, 38, 0.24)' : 'rgba(16, 185, 129, 0.22)';
        box.style.color = isErr ? '#fecaca' : '#a7f3d0';
        box.style.border = `1px solid ${isErr ? 'rgba(252, 165, 165, 0.45)' : 'rgba(110, 231, 183, 0.45)'}`;
        setTimeout(() => { box.style.display = 'none'; }, 4500);
    }

    function renderShell() {
        const root = document.getElementById('pro-live-brands-panel');
        if (!root || root.dataset.initialized === '1') return;
        root.dataset.initialized = '1';
        root.className = 'panel-card';
        root.innerHTML = `
            <div class="panel-header" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:0.75rem;">
                <div>
                    <h2 style="margin:0;">Brand Campaigns, Direct Hire &amp; Product Seeding</h2>
                    <span class="ew-bridge-sub" style="font-size:0.88rem;color:#fde68a;">Apply to Brand Direct Hire slots &amp; posted campaigns, submit deliverables, track physical product seeding shipments, and watch promo videos</span>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;">
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-goto-view="brand-promotions">Open Brand Promotions &rarr;</button>
                    <button type="button" id="pro-br-refresh-btn" class="btn-sm btn-secondary">Refresh Brand Campaigns</button>
                </div>
            </div>
            <div id="pro-brands-status" style="display:none;padding:0.65rem 0.9rem;border-radius:8px;margin:0.75rem 0;font-weight:600;"></div>
            <div id="pro-br-kpis" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(135px,1fr));gap:0.75rem;margin:0.85rem 0;"></div>

            <div id="pro-br-promos-banner" style="margin-top:0.75rem;"></div>
            <div style="margin-top:1.25rem;">
                <h3 style="margin:0 0 0.5rem;">1. Brand Direct Hire &mdash; Multi-Slot Roles, Offers &amp; Deliverables</h3>
                <div id="pro-br-dh-opps-list" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(270px,1fr));gap:0.75rem;margin-bottom:0.85rem;"></div>
                <div id="pro-br-dh-apps-list"></div>
            </div>
            <div style="margin-top:1.25rem;">
                <h3 style="margin:0 0 0.5rem;">2. Discover Published Brand Campaigns</h3>
                <div id="pro-br-opps-list" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:0.75rem;"></div>
            </div>
            <div id="pro-br-inv-wrap" style="margin-top:1.25rem;" hidden>
                <h3 style="margin:0 0 0.5rem;">Direct Campaign Invitations</h3>
                <div id="pro-br-invites-list"></div>
            </div>
            <div id="pro-br-deliv-wrap" style="margin-top:1.25rem;" hidden>
                <h3 style="margin:0 0 0.5rem;">Assigned Campaign Deliverables</h3>
                <div id="pro-br-delivs-list"></div>
            </div>
            <div style="margin-top:1.25rem;">
                <h3 style="margin:0 0 0.5rem;">3. Contracts, Disputes &amp; Payouts</h3>
                <div id="pro-br-contracts-list"></div>
            </div>
            <div style="margin-top:1.25rem;">
                <h3 style="margin:0 0 0.5rem;">4. Physical Product Seeding &amp; Deliveries</h3>
                <div id="pro-br-shipments-list"></div>
            </div>
            <div style="margin-top:1.25rem;">
                <h3 style="margin:0 0 0.5rem;">5. Brand Promotional Videos</h3>
                <div id="pro-br-videos-list" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:0.75rem;"></div>
            </div>
            <div class="ew-panel" style="margin-top:1.25rem;padding:14px;display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;">
                <div>
                    <strong style="display:block;">6. Direct Brand Chats &amp; Connection Threads</strong>
                    <span class="ew-app-meta">Continue Brand DMs, enquiries, and image sharing inside live Chat</span>
                </div>
                <button type="button" id="pro-br-open-chat" class="ew-btn ew-btn-primary ew-btn-sm">Open Live Chat &rarr;</button>
            </div>
        `;
        document.getElementById('pro-br-refresh-btn').addEventListener('click', loadAll);
        document.getElementById('pro-br-open-chat')?.addEventListener('click', () => {
            window.EW_PRO_MODULES?.openBrandChat?.();
        });
    }

    async function loadBrandPromotionsBridgeBanner() {
        const box = document.getElementById('pro-br-promos-banner');
        if (!box) return;
        const rows = await api('/api/professional/brand-promotions').catch(() => []);
        const list = Array.isArray(rows) ? rows : [];
        const pend = list.filter(r => String(r.status || '').toUpperCase() === 'REQUEST_SENT').length;
        box.innerHTML = `
            <div class="ew-panel" style="padding:12px 14px;display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;border-left:4px solid #f59e0b;">
                <div>
                    <strong style="display:block;">Direct Brand Promotion Requests (${list.length} total${pend ? ` • ${pend} pending` : ''})</strong>
                    <span class="ew-app-meta">Merged into <b>Brand Promotions</b> so incoming requests, linked promo drafts, content reviews, and escrow payouts live together.</span>
                </div>
                <button type="button" id="pro-br-goto-promos-req" class="ew-btn ew-btn-primary ew-btn-sm">Manage in Brand Promotions &rarr;</button>
            </div>`;
        box.querySelector('#pro-br-goto-promos-req')?.addEventListener('click', async () => {
            document.querySelector('.ew-nav-item[data-view="brand-promotions"]')?.click();
            await window.EWInfluencerPromotions?.openRequestsTab?.();
        });
    }

    async function loadDirectHireSection() {
        const oppsBox = document.getElementById('pro-br-dh-opps-list');
        const appsBox = document.getElementById('pro-br-dh-apps-list');
        if (!oppsBox && !appsBox) return;
        const [opps, apps] = await Promise.all([
            api('/api/v1/brand/direct-hire/professional/opportunities').catch(() => []),
            api('/api/v1/brand/direct-hire/professional/applications').catch(() => [])
        ]);

        if (oppsBox) {
            if (!opps.length) {
                oppsBox.innerHTML = '<p style="color:#f3dcd4;">No open multi-slot Brand Direct Hire campaigns available right now.</p>';
            } else {
                oppsBox.innerHTML = opps.map(c => `
                    <div class="ew-stage-subcard" style="border:1px solid rgba(255,214,170,0.20);border-radius:12px;padding:0.9rem;background:rgba(24,9,12,0.56);color:#f3e6e0;">
                        <strong>${esc(c.title)}</strong>
                        <div style="font-size:0.84rem;color:#f3dcd4;margin:0.25rem 0 0.5rem;">
                            ${esc(c.brandName)} &bull; ${esc(c.location || 'Remote')} &bull; ${esc(c.shootType || 'Campaign')}
                            ${c.startDate ? ` &bull; ${esc(c.startDate)} to ${esc(c.endDate || 'TBD')}` : ''}
                        </div>
                        ${(c.slots || []).map(s => `
                            <div style="border-top:1px dashed rgba(255,214,170,0.20);padding-top:0.45rem;margin-top:0.45rem;display:flex;justify-content:space-between;align-items:center;gap:0.5rem;flex-wrap:wrap;">
                                <div style="font-size:0.83rem;">
                                    <b>${esc(s.roleTitle)}</b> (${esc(s.skillCategory)}) &bull; ₹${Number(s.rateInr || 0).toLocaleString('en-IN')} (${esc(s.rateType)}) &bull; ${s.acceptedCount}/${s.headcountNeeded} filled
                                    ${s.usageRights ? `<div style="color:#e6cdc3;font-size:0.78rem;">Usage: ${esc(s.usageRights)}</div>` : ''}
                                </div>
                                ${s.alreadyApplied
                                    ? `<span style="font-size:0.8rem;font-weight:700;color:#93c5fd;">Applied (${esc(s.myApplicationStatus)})</span>`
                                    : (s.status === 'CLOSED' || s.status === 'FILLED'
                                        ? `<span style="font-size:0.8rem;color:#e6cdc3;">${esc(s.status)}</span>`
                                        : `<button type="button" class="btn-sm btn-primary pro-dh-apply" data-slot-id="${s.id}" data-role="${esc(s.roleTitle)}" data-rate="${s.rateInr || 0}">Apply to Role</button>`)}
                            </div>
                        `).join('')}
                    </div>
                `).join('');

                oppsBox.querySelectorAll('.pro-dh-apply').forEach(btn => {
                    btn.addEventListener('click', async () => {
                        const quoteRaw = prompt(`Enter your proposed quote in INR for ${btn.dataset.role}:`, btn.dataset.rate || '25000');
                        if (quoteRaw === null) return;
                        const portfolioUrl = prompt('Portfolio / Reel URL:', 'https://') || '';
                        const notes = prompt('Audition / Pitch note for Brand:', 'Available for campaign dates and deliverables.') || '';
                        try {
                            await api(`/api/v1/brand/direct-hire/slots/${btn.dataset.slotId}/apply`, {
                                method: 'POST',
                                body: JSON.stringify({
                                    proposedQuoteInr: Number(quoteRaw || btn.dataset.rate || 0),
                                    portfolioUrl: portfolioUrl.trim(),
                                    auditionSubmission: notes.trim()
                                })
                            });
                            showMsg('Applied to Direct Hire role slot!');
                            await loadDirectHireSection();
                            window.EWProPlanSync?.refresh?.();
                        } catch (err) {
                            showMsg(err.message, true);
                            if (/limit|upgrade|plan/i.test(err?.message || '')) window.EWProPlanSync?.handlePlanError?.(err);
                        }
                    });
                });
            }
        }

        if (appsBox) {
            if (!apps.length) {
                appsBox.innerHTML = '<p style="color:#f3dcd4;">No Brand Direct Hire applications or offers yet.</p>';
            } else {
                appsBox.innerHTML = `<h4 style="margin:0.35rem 0 0.5rem;">My Direct Hire Offers, Contracts &amp; Deliverables (${apps.length})</h4>` + apps.map(a => {
                    const dc = a.contract;
                    const st = String(a.status || '').toUpperCase();
                    const dcStatus = dc ? String(dc.contractStatus || '').toUpperCase() : '';
                    const delivs = Array.isArray(a.deliverables) ? a.deliverables : [];
                    return `
                    <div class="ew-stage-subcard" style="border:1px solid rgba(255,214,170,0.20);border-radius:12px;padding:0.85rem;margin-bottom:0.55rem;background:rgba(24,9,12,0.56);color:#f3e6e0;">
                        <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:0.5rem;">
                            <div>
                                <strong>${esc(a.campaignTitle)}</strong> &mdash; ${esc(a.roleTitle)} (${esc(a.brandName)})
                                <div style="font-size:0.83rem;color:#f3dcd4;margin-top:2px;">
                                    Application Status: <b>${esc(st)}</b> &bull; Rate: <b>₹${Number(a.proposedQuoteInr || a.rateInr || 0).toLocaleString('en-IN')}</b>
                                    ${dc ? ` &bull; Contract: <b>${esc(dc.contractNumber)}</b> [${esc(dcStatus)}]` : ''}
                                </div>
                                ${dc?.contractTerms ? `<div style="font-size:0.8rem;color:#e6cdc3;margin-top:4px;">${esc(dc.contractTerms)}</div>` : ''}
                                ${a.callSheetNotes ? `<div style="font-size:0.8rem;color:#6ee7b7;margin-top:3px;"><b>Call Sheet:</b> ${esc(a.callSheetNotes)}</div>` : ''}
                                ${a.locationPinUrl ? `<div style="font-size:0.8rem;margin-top:2px;"><a href="${esc(a.locationPinUrl)}" target="_blank" rel="noopener noreferrer">📍 Shoot Location Pin ↗</a></div>` : ''}
                            </div>
                            <div style="display:flex;gap:0.4rem;flex-wrap:wrap;">
                                ${st === 'OFFER_SENT' ? `
                                    <button type="button" class="btn-sm btn-primary pro-dh-acc" data-app-id="${a.applicationId}">Accept Offer &amp; Sign</button>
                                    <button type="button" class="btn-sm btn-danger pro-dh-dec" data-app-id="${a.applicationId}">Decline</button>
                                ` : ''}
                                ${dc && ['SIGNED_BY_PROFESSIONAL', 'LOCKED_IN_ESCROW'].includes(dcStatus) ? `
                                    <button type="button" class="btn-sm btn-primary pro-dh-deliv" data-dc-id="${dc.id}">Submit Deliverable</button>
                                ` : ''}
                            </div>
                        </div>
                        ${delivs.length ? `<div style="margin-top:6px;padding-top:6px;border-top:1px dashed rgba(255,214,170,0.20);font-size:0.82rem;">
                            ${delivs.map(d => `<div>• <b>${esc(d.milestoneTitle)}</b> [${esc(d.status)}] ${d.fileUrl ? `<a href="${esc(d.fileUrl)}" target="_blank" rel="noopener noreferrer">View File ↗</a>` : ''} ${d.revisionNotes ? `<span style="color:#fda4af;">Revision: ${esc(d.revisionNotes)}</span>` : ''} ${d.payoutReleased ? `<span style="color:#6ee7b7;font-weight:700;">✓ Payout Released ₹${Number(d.netPayoutAmount || 0).toLocaleString('en-IN')} (${esc(d.gstInvoiceNumber || '')})</span>` : ''}</div>`).join('')}
                        </div>` : ''}
                    </div>`;
                }).join('');

                appsBox.querySelectorAll('.pro-dh-acc').forEach(btn => {
                    btn.addEventListener('click', async () => {
                        btn.disabled = true;
                        try {
                            await api(`/api/v1/brand/direct-hire/applications/${btn.dataset.appId}/accept-offer`, { method: 'POST' });
                            showMsg('Direct Hire offer accepted & signed!');
                            await loadDirectHireSection();
                        } catch (err) {
                            btn.disabled = false;
                            showMsg(err.message, true);
                        }
                    });
                });
                appsBox.querySelectorAll('.pro-dh-dec').forEach(btn => {
                    btn.addEventListener('click', async () => {
                        btn.disabled = true;
                        try {
                            await api(`/api/v1/brand/direct-hire/applications/${btn.dataset.appId}/decline-offer`, { method: 'POST' });
                            showMsg('Direct Hire offer declined.');
                            await loadDirectHireSection();
                        } catch (err) {
                            btn.disabled = false;
                            showMsg(err.message, true);
                        }
                    });
                });
                appsBox.querySelectorAll('.pro-dh-deliv').forEach(btn => {
                    btn.addEventListener('click', async () => {
                        const milestoneTitle = prompt('Deliverable / Milestone Title:', 'Campaign Reel / Photos');
                        if (!milestoneTitle) return;
                        const fileUrl = prompt('Deliverable File / Reel URL:', 'https://') || '';
                        if (!fileUrl) return;
                        const notes = prompt('Submission Notes (optional):', '') || '';
                        try {
                            await api('/api/v1/brand/direct-hire/deliverables', {
                                method: 'POST',
                                body: JSON.stringify({
                                    directContractId: Number(btn.dataset.dcId),
                                    milestoneTitle: milestoneTitle.trim(),
                                    fileUrl: fileUrl.trim(),
                                    submissionNotes: notes.trim()
                                })
                            });
                            showMsg('Direct Hire deliverable submitted!');
                            await loadDirectHireSection();
                        } catch (err) { showMsg(err.message, true); }
                    });
                });
            }
        }
    }

    async function loadSummary() {
        const box = document.getElementById('pro-br-kpis');
        if (!box) return;
        const [s, dhOpps, wfCamps, ships] = await Promise.all([
            api('/api/professional/campaigns/summary').catch(() => ({})),
            api('/api/v1/brand/direct-hire/professional/opportunities').catch(() => []),
            api('/api/workflow/brand-campaigns').catch(() => []),
            api('/api/professional/shipments').catch(() => [])
        ]);
        const openCamps = (Array.isArray(wfCamps) ? wfCamps.length : 0) || Number(s.openCampaigns || 0);
        const dhCount = Array.isArray(dhOpps) ? dhOpps.length : 0;
        const shipList = Array.isArray(ships) ? ships : [];
        const items = [
            ['Direct Hire Campaigns', dhCount],
            ['Open Brand Campaigns', openCamps],
            ['Active Shipments', shipList.length],
            ['My Applications', Number(s.myApplications || 0)],
            ['Deliverables', Number(s.assignedDeliverables || 0)]
        ];
        box.innerHTML = items.map(([k, v]) => `
            <div class="ew-inv-stat">
                <div class="ew-inv-stat-val">${esc(v)}</div>
                <div class="ew-inv-stat-lbl">${esc(k)}</div>
            </div>
        `).join('');
    }

    async function loadCampaigns() {
        const box = document.getElementById('pro-br-opps-list');
        if (!box) return;
        const [discoverRows, workflowRows] = await Promise.all([
            api('/api/professional/campaigns/discover').catch(() => []),
            api('/api/workflow/brand-campaigns').catch(() => [])
        ]);
        const merged = [];
        const seen = new Set();
        (Array.isArray(discoverRows) ? discoverRows : []).forEach((c) => {
            const key = `${String(c.title || '').toLowerCase()}::${c.brandName || ''}`;
            seen.add(key);
            merged.push({ ...c, _source: 'discover' });
        });
        (Array.isArray(workflowRows) ? workflowRows : []).forEach((c) => {
            const key = `${String(c.title || '').toLowerCase()}::${c.brandName || ''}`;
            if (seen.has(key)) return;
            seen.add(key);
            merged.push({
                id: c.id,
                title: c.title,
                brandName: c.brandName || 'Brand Partner',
                targetPlatforms: c.shootType || c.professionalTypes || 'Brand Campaign',
                budgetMin: Number(c.budgetPerTalent || 0),
                budgetMax: Number(c.budgetPerTalent || 0),
                alreadyApplied: Boolean(c.alreadyPitched),
                myApplicationStatus: c.alreadyPitched ? 'PITCHED' : '',
                _source: 'workflow'
            });
        });
        if (!merged.length) {
            box.innerHTML = '<p style="color:#f3dcd4;">No open brand campaigns available right now.</p>';
            return;
        }
        box.innerHTML = merged.map(c => `
            <div class="ew-stage-subcard" style="border:1px solid rgba(255,214,170,0.20);border-radius:12px;padding:0.9rem;background:rgba(24,9,12,0.56);color:#f3e6e0;">
                <strong>${esc(c.title)}</strong>
                <div style="font-size:0.84rem;color:#f3dcd4;margin:0.35rem 0;">
                    ${esc(c.brandName)} &bull; ${esc(c.targetPlatforms || 'Social')} &bull; ₹${esc(c.budgetMin)}${c.budgetMax && c.budgetMax !== c.budgetMin ? ' - ₹' + esc(c.budgetMax) : ''}
                </div>
                ${c.alreadyApplied
                    ? `<span style="font-size:0.82rem;font-weight:600;color:#93c5fd;">Applied (${esc(c.myApplicationStatus || 'PITCHED')})</span>`
                    : `<button type="button" class="btn-sm btn-primary pro-br-apply" data-id="${c.id}" data-src="${c._source}" data-fee="${c.budgetMin}">Apply</button>`}
            </div>
        `).join('');

        box.querySelectorAll('.pro-br-apply').forEach(btn => {
            btn.addEventListener('click', async () => {
                try {
                    if (btn.dataset.src === 'workflow') {
                        await api(`/api/workflow/brand-campaigns/${btn.dataset.id}/pitch`, {
                            method: 'POST',
                            body: JSON.stringify({ proposedFeeInr: Number(btn.dataset.fee || 0), message: 'Available for this brand campaign.' })
                        });
                    } else {
                        await api(`/api/professional/campaigns/${btn.dataset.id}/apply`, {
                            method: 'POST',
                            body: JSON.stringify({ expectedCompensation: Number(btn.dataset.fee || 0), coverMessage: 'Available for this brand campaign.' })
                        });
                    }
                    showMsg('Applied to brand campaign!');
                    await loadAll();
                    window.EWProPlanSync?.refresh?.();
                } catch (err) {
                    showMsg(err.message, true);
                    if (/limit|upgrade|plan/i.test(err?.message || '')) window.EWProPlanSync?.handlePlanError?.(err);
                }
            });
        });
    }

    async function loadInvitations() {
        const wrap = document.getElementById('pro-br-inv-wrap');
        const box = document.getElementById('pro-br-invites-list');
        if (!box) return;
        const rows = await api('/api/professional/campaigns/invitations').catch(() => []);
        if (!rows.length) {
            if (wrap) wrap.hidden = true;
            box.innerHTML = '';
            return;
        }
        if (wrap) wrap.hidden = false;
        box.innerHTML = rows.map(i => `
            <div class="ew-stage-subcard" style="border:1px solid rgba(255,214,170,0.20);border-radius:10px;padding:0.75rem;margin-bottom:0.5rem;background:rgba(24,9,12,0.56);color:#f3e6e0;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:0.5rem;">
                <span><strong>${esc(i.invitationCode)}</strong>: ${esc(i.campaignTitle)} (${esc(i.brandName)}) &mdash; ₹${esc(i.proposedCompensation)} [<b>${esc(i.status)}</b>]</span>
                ${i.status === 'PENDING' ? `<div style="display:flex;gap:0.35rem;">
                    <button type="button" class="btn-sm btn-primary pro-br-inv" data-id="${i.id}" data-act="ACCEPT">Accept</button>
                    <button type="button" class="btn-sm btn-danger pro-br-inv" data-id="${i.id}" data-act="DECLINE">Decline</button>
                </div>` : ''}
            </div>
        `).join('');

        box.querySelectorAll('.pro-br-inv').forEach(btn => {
            btn.addEventListener('click', async () => {
                try {
                    await api(`/api/professional/campaigns/invitations/${btn.dataset.id}/respond`, {
                        method: 'POST', body: JSON.stringify({ action: btn.dataset.act })
                    });
                    showMsg(`Invitation ${btn.dataset.act.toLowerCase()}ed.`);
                    await loadAll();
                } catch (err) { showMsg(err.message, true); }
            });
        });
    }

    async function loadDeliverables() {
        const wrap = document.getElementById('pro-br-deliv-wrap');
        const box = document.getElementById('pro-br-delivs-list');
        if (!box) return;
        const rows = await api('/api/professional/campaigns/deliverables').catch(() => []);
        if (!rows.length) {
            if (wrap) wrap.hidden = true;
            box.innerHTML = '';
            return;
        }
        if (wrap) wrap.hidden = false;
        box.innerHTML = rows.map(d => `
            <div class="ew-stage-subcard" style="border:1px solid rgba(255,214,170,0.20);border-radius:10px;padding:0.75rem;margin-bottom:0.5rem;background:rgba(24,9,12,0.56);color:#f3e6e0;">
                <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:0.5rem;">
                    <span><strong>${esc(d.deliverableCode)}</strong>: ${esc(d.title)} (${esc(d.campaignTitle)}) [<b>${esc(d.submissionStatus)}</b>]</span>
                    <div style="display:flex;gap:0.35rem;flex-wrap:wrap;">
                        ${(d.submissionStatus === 'PENDING' || d.submissionStatus === 'IN_PROGRESS' || d.submissionStatus === 'REVISION_REQUESTED' || d.submissionStatus === 'REJECTED')
                            ? `<button type="button" class="btn-sm btn-primary pro-br-sub" data-id="${d.id}">Submit Content URL</button>` : ''}
                        ${d.campaignId ? `<button type="button" class="btn-sm btn-secondary pro-br-dispute" data-camp-id="${d.campaignId}" data-title="${esc(d.campaignTitle || d.title)}" style="color:#fda4af;border-color:rgba(252,165,165,0.45);">⚖ Raise Dispute</button>` : ''}
                    </div>
                </div>
                ${d.reviewComments ? `<div style="font-size:0.82rem;color:#fde68a;margin-top:0.3rem;">Review: ${esc(d.reviewComments)}</div>` : ''}
            </div>
        `).join('');

        box.querySelectorAll('.pro-br-dispute').forEach(btn => {
            btn.addEventListener('click', () => {
                window.EWDisputeCenter?.openRaiseModal({
                    role: 'PROFESSIONAL',
                    campaignId: Number(btn.dataset.campId),
                    title: btn.dataset.title || 'Brand Campaign',
                    onSuccess: loadAll
                });
            });
        });

        box.querySelectorAll('.pro-br-sub').forEach(btn => {
            btn.addEventListener('click', async () => {
                const url = window.prompt('Enter submitted content URL (e.g. https://instagram.com/reel/xyz):');
                if (!url) return;
                try {
                    await api(`/api/professional/campaigns/deliverables/${btn.dataset.id}/submit`, {
                        method: 'POST', body: JSON.stringify({ submittedContentUrl: url, submissionNotes: 'Submitted via Professional Portal' })
                    });
                    showMsg('Deliverable submitted for Brand review!');
                    await loadAll();
                } catch (err) { showMsg(err.message, true); }
            });
        });
    }

    async function loadContractsAndPayments() {
        const box = document.getElementById('pro-br-contracts-list');
        const [contracts, disputes] = await Promise.all([
            api('/api/professional/campaigns/contracts').catch(() => []),
            box ? api('/api/professional/disputes').catch(() => []) : Promise.resolve([])
        ]);
        syncBrandContractsToUnifiedStore(contracts);
        if (!box) return;

        const disputeCards = disputes.map(d => `
            <div style="border:1px solid rgba(252,165,165,0.38);border-radius:10px;padding:0.75rem;margin-top:0.5rem;background:rgba(220,38,38,0.18);color:#fee2e2;display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                <div><strong>${esc(d.caseCode)}</strong> · ${esc(d.contextTitle || 'Dispute')} [<b>${esc(d.status)}</b>] — ${esc(d.reason)}</div>
                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm pro-dsp-open" data-id="${d.id}">View Mediation Case</button>
            </div>
        `).join('');
        box.innerHTML = `
            <div class="ew-panel" style="padding:12px 14px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;">
                <span>Campaign Contracts: <b>${contracts.length}</b> &bull; Open/Tracked Disputes: <b>${disputes.length}</b></span>
                <div style="display:flex;gap:8px;flex-wrap:wrap;">
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-goto-view="brand-contracts">Review Brand Contracts &rarr;</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-goto-view="my-payments">View Brand Payments &rarr;</button>
                </div>
            </div>
            ${disputeCards}`;
        box.querySelectorAll('.pro-dsp-open').forEach(btn => {
            btn.addEventListener('click', () => window.EWDisputeCenter?.openCaseModal(btn.dataset.id));
        });
    }

    async function loadShipments() {
        const box = document.getElementById('pro-br-shipments-list');
        if (!box) return;
        const rows = await api('/api/professional/shipments').catch(() => []);
        if (!rows.length) {
            box.innerHTML = '<p style="color:#f3dcd4;">No physical product shipments assigned yet.</p>';
            return;
        }
        box.innerHTML = rows.map(s => {
            const isDelivered = s.status === 'DELIVERED';
            const canReceive = !s.confirmedReceivedAt;
            const confirmed = Boolean(s.confirmedReceivedAt);
            const hasOpenComplaint = String(s.complaintStatus || '').toUpperCase() === 'OPEN';
            return `<div class="ew-ship-card" style="border:1px solid rgba(255,214,170,0.22);border-top:3px solid ${hasOpenComplaint ? '#f43f5e' : (confirmed ? '#10b981' : (isDelivered ? '#f59e0b' : '#3b82f6'))};border-radius:14px;padding:0.85rem 1rem;margin-bottom:0.55rem;background:rgba(24,9,12,0.58);color:#f3e6e0;">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                    <strong>📦 ${esc(s.productNameSku || 'Product Seeding Package')} (${esc(s.brandName || 'Brand')})</strong>
                    <div style="display:flex;gap:6px;align-items:center;flex-wrap:wrap;">
                        ${hasOpenComplaint ? '<span style="font-size:0.75rem;font-weight:700;padding:2px 8px;border-radius:999px;background:rgba(220,38,38,0.88);color:#fff;border:1px solid rgba(252,165,165,0.45);">⚠ Complaint Open</span>' : ''}
                        <span style="font-size:0.78rem;font-weight:700;padding:2px 8px;border-radius:999px;background:rgba(255,255,255,0.10);color:#fff7ed;border:1px solid rgba(255,214,170,0.32);">${esc(String(s.status || '').replace(/_/g, ' '))}</span>
                    </div>
                </div>
                <div style="font-size:0.83rem;color:#f3dcd4;margin-top:4px;">
                    Courier: <b>${esc(s.courierPartner || 'TBD')}</b> &bull; Tracking ID: <b>${esc(s.trackingId || 'Pending')}</b>
                    ${s.trackingUrl ? ` &bull; <a href="${esc(s.trackingUrl)}" target="_blank" rel="noopener" style="color:#fde68a;font-weight:700;">Track ↗</a>` : ''}
                </div>
                ${hasOpenComplaint ? `<div style="font-size:0.82rem;color:#fda4af;font-weight:600;margin-top:5px;">⚠ Complaint: ${esc(s.complaintReason || 'Issue reported')}</div>` : ''}
                ${confirmed
                    ? `<div style="font-size:0.82rem;color:#6ee7b7;font-weight:700;margin-top:5px;">▶ Confirmed Received · Content creation countdown started (Target: ${esc(String(s.countdownTargetAt || '').slice(0, 10))})</div>`
                    : (isDelivered
                        ? `<div style="font-size:0.82rem;color:#fde68a;font-weight:700;margin-top:5px;">Delivered! Confirm receipt to start your deliverable countdown.</div>`
                        : `<div style="font-size:0.82rem;color:#93c5fd;font-weight:700;margin-top:5px;">⏸ Deliverable deadline paused while package is in transit.</div>`)}
                <div style="margin-top:8px;display:flex;gap:8px;align-items:center;flex-wrap:wrap;justify-content:flex-end;">
                    ${canReceive ? `<button type="button" class="btn-sm btn-primary pro-ship-confirm" data-id="${s.id}">✓ Receive</button>` : ''}
                    <button type="button" class="btn-sm btn-secondary pro-ship-complaint" data-id="${s.id}" data-brand-id="${esc(s.brandId || '')}" data-brand-name="${esc(s.brandName || 'Brand')}" data-sku="${esc(s.productNameSku || 'Product Package')}" style="border-color:rgba(252,165,165,0.45);color:#fda4af;">⚠ Complaint</button>
                </div>
            </div>`;
        }).join('');
        box.querySelectorAll('.pro-ship-confirm').forEach(btn => {
            btn.addEventListener('click', async () => {
                btn.disabled = true;
                try {
                    await api(`/api/professional/shipments/${btn.dataset.id}/confirm-received`, { method: 'POST' });
                    showMsg('Product receipt confirmed! Content creation countdown started.');
                    await loadShipments();
                    window.ewProBrandContracts?.load?.();
                } catch (err) {
                    showMsg(err.message, true);
                    btn.disabled = false;
                }
            });
        });
        box.querySelectorAll('.pro-ship-complaint').forEach(btn => {
            btn.addEventListener('click', async () => {
                const reason = window.prompt(
                    `Report a complaint for "${btn.dataset.sku}" to ${btn.dataset.brandName} (e.g., Damaged item, Wrong size, Missing product):`,
                    'Product damaged / missing item in delivery'
                );
                if (reason === null || !reason.trim()) return;
                btn.disabled = true;
                try {
                    await api(`/api/professional/shipments/${btn.dataset.id}/complaint`, {
                        method: 'POST',
                        body: JSON.stringify({ reason: reason.trim() })
                    });
                    showMsg('Complaint saved & opening live Chat with ' + btn.dataset.brandName + '…');
                    await loadShipments();
                    window.EW_PRO_MODULES?.openBrandChat?.();
                } catch (err) {
                    showMsg(err.message, true);
                    btn.disabled = false;
                }
            });
        });
    }

    function renderVideoEmbed(rawUrl) {
        const url = String(rawUrl || '').trim();
        if (!url) return '';
        const yt = url.match(/(?:youtube\.com\/(?:watch\?v=|embed\/|shorts\/)|youtu\.be\/)([A-Za-z0-9_-]{6,})/i);
        if (yt) return `<iframe src="https://www.youtube.com/embed/${yt[1]}" title="Brand Promotional Video" allowfullscreen style="width:100%;aspect-ratio:16/9;border:0;border-radius:8px;background:#000;margin-top:0.5rem;"></iframe>`;
        const vm = url.match(/vimeo\.com\/(?:video\/)?(\d+)/i);
        if (vm) return `<iframe src="https://player.vimeo.com/video/${vm[1]}" title="Brand Promotional Video" allowfullscreen style="width:100%;aspect-ratio:16/9;border:0;border-radius:8px;background:#000;margin-top:0.5rem;"></iframe>`;
        return `<video controls preload="metadata" style="width:100%;max-height:220px;border-radius:8px;background:#000;margin-top:0.5rem;" src="${esc(url)}"></video>`;
    }

    async function loadBrandVideos() {
        const box = document.getElementById('pro-br-videos-list');
        if (!box) return;
        if (window.EWBrandFollow && typeof window.EWBrandFollow.mountBrandVideosShowcase === 'function') {
            await window.EWBrandFollow.mountBrandVideosShowcase('pro-br-videos-list', { prioritizeFollowed: true });
            return;
        }
        const rows = await api('/api/public/brand-videos').catch(() => []);
        if (!rows.length) {
            box.innerHTML = '<p style="color:#f3dcd4;">No brand promotional videos published yet.</p>';
            return;
        }
        box.innerHTML = rows.map(v => `
            <div class="ew-stage-subcard" style="border:1px solid rgba(255,214,170,0.20);border-radius:12px;padding:0.9rem;background:rgba(24,9,12,0.56);color:#f3e6e0;">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                    <strong>${esc(v.title)}</strong>
                    <span style="font-size:0.75rem;color:#fde68a;font-weight:700;">${esc(v.brandName || 'Brand')}</span>
                </div>
                <div style="font-size:0.78rem;color:#e6cdc3;margin-top:2px;">${esc(v.category || 'Brand Promo')}</div>
                ${v.description ? `<p style="font-size:0.83rem;color:#f3dcd4;margin:0.4rem 0 0;">${esc(v.description)}</p>` : ''}
                ${renderVideoEmbed(v.videoUrl)}
            </div>
        `).join('');
    }

    async function loadAll() {
        try {
            renderShell();
            await Promise.all([loadBrandPromotionsBridgeBanner(), loadDirectHireSection(), loadSummary(), loadCampaigns(), loadInvitations(), loadDeliverables(), loadContractsAndPayments(), loadShipments(), loadBrandVideos()]);
        } catch (err) {
            console.warn('Phase 7 pro brands bridge:', err.message);
        }
    }

    window.__ewReloadBrandContracts = loadContractsAndPayments;
    window.__ewReloadBrandBridgeShipments = loadShipments;

    document.addEventListener('DOMContentLoaded', () => {
        renderShell();
        setTimeout(loadAll, 600);
    });
})();
