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
        box.style.background = isErr ? '#fee2e2' : '#dcfce7';
        box.style.color = isErr ? '#991b1b' : '#166534';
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
                    <h2 style="margin:0;">Brand Campaigns, Invitations &amp; Deliverables</h2>
                    <span style="font-size:0.88rem;color:#64748b;">Apply to brand promotions, submit deliverables, track approvals, contracts &amp; payments</span>
                </div>
                <button type="button" id="pro-br-refresh-btn" class="btn-sm btn-secondary">Refresh Brand Campaigns</button>
            </div>
            <div id="pro-brands-status" style="display:none;padding:0.65rem 0.9rem;border-radius:8px;margin:0.75rem 0;font-weight:600;"></div>
            <div id="pro-br-kpis" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(135px,1fr));gap:0.75rem;margin:0.85rem 0;"></div>

            <div style="margin-top:1rem;">
                <h3 style="margin:0 0 0.5rem;">0A. Brand Promotion Requests (Direct Brand Invites)</h3>
                <div id="pro-br-promos-list"></div>
            </div>
            <div style="margin-top:1.25rem;">
                <h3 style="margin:0 0 0.5rem;">0B. Brand Direct Hire — Multi-Slot Roles, Offers &amp; Deliverables</h3>
                <div id="pro-br-dh-opps-list" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(270px,1fr));gap:0.75rem;margin-bottom:0.85rem;"></div>
                <div id="pro-br-dh-apps-list"></div>
            </div>
            <div style="margin-top:1.25rem;">
                <h3 style="margin:0 0 0.5rem;">1. Discover Published Brand Campaigns</h3>
                <div id="pro-br-opps-list" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:0.75rem;"></div>
            </div>
            <div style="margin-top:1.25rem;">
                <h3 style="margin:0 0 0.5rem;">2. Brand Campaign Invitations</h3>
                <div id="pro-br-invites-list"></div>
            </div>
            <div style="margin-top:1.25rem;">
                <h3 style="margin:0 0 0.5rem;">3. Assigned Campaign Deliverables</h3>
                <div id="pro-br-delivs-list"></div>
            </div>
            <div style="margin-top:1.25rem;">
                <h3 style="margin:0 0 0.5rem;">4. Campaign Contracts &amp; Payments</h3>
                <div id="pro-br-contracts-list"></div>
            </div>
            <div style="margin-top:1.25rem;">
                <h3 style="margin:0 0 0.5rem;">4b. Physical Product Seeding &amp; Deliveries</h3>
                <div id="pro-br-shipments-list"></div>
            </div>
            <div style="margin-top:1.25rem;">
                <h3 style="margin:0 0 0.5rem;">5. Brand Promotional Videos</h3>
                <div id="pro-br-videos-list" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:0.75rem;"></div>
            </div>
            <div id="pro-br-chat-section" style="margin-top:1.25rem;border:1px solid #e2e8f0;border-radius:12px;padding:1rem;background:#f8fafc;">
                <h3 style="margin:0 0 0.35rem;">6. Direct Messages with Brands</h3>
                <p style="margin:0 0 0.75rem;font-size:0.84rem;color:#64748b;">Message any Brand directly — messages appear immediately in the Brand Dashboard Messages inbox.</p>
                <div style="display:flex;gap:0.5rem;flex-wrap:wrap;margin-bottom:0.75rem;">
                    <select id="pro-br-chat-select" style="flex:1;min-width:220px;padding:0.5rem 0.75rem;border-radius:8px;border:1px solid #cbd5e1;background:#fff;"></select>
                    <button type="button" id="pro-br-chat-refresh" class="btn-sm btn-secondary">Refresh Chat</button>
                </div>
                <div id="pro-br-chat-messages" style="min-height:140px;max-height:260px;overflow-y:auto;background:#fff;border:1px solid #e2e8f0;border-radius:10px;padding:0.75rem;display:flex;flex-direction:column;gap:0.5rem;"></div>
                <form id="pro-br-chat-form" style="display:flex;gap:0.5rem;margin-top:0.65rem;">
                    <input id="pro-br-chat-input" type="text" required placeholder="Write a message to this Brand..." style="flex:1;padding:0.55rem 0.8rem;border-radius:8px;border:1px solid #cbd5e1;">
                    <button type="submit" class="btn-sm btn-primary">Send to Brand</button>
                </form>
            </div>
            <div id="pro-br-squad-chat-section" style="margin-top:1.25rem;border:1px solid #e2e8f0;border-radius:12px;padding:1rem;background:#f8fafc;">
                <h3 style="margin:0 0 0.35rem;">7. Influencer Team Group Chats</h3>
                <p style="margin:0 0 0.75rem;font-size:0.84rem;color:#64748b;">Group chats for Brand Influencer Teams — share messages, links, and photos with your team.</p>
                <div style="display:flex;gap:0.5rem;flex-wrap:wrap;margin-bottom:0.75rem;">
                    <select id="pro-br-squad-select" style="flex:1;min-width:220px;padding:0.5rem 0.75rem;border-radius:8px;border:1px solid #cbd5e1;background:#fff;"></select>
                    <button type="button" id="pro-br-squad-refresh" class="btn-sm btn-secondary">Refresh Group</button>
                </div>
                <div id="pro-br-squad-messages" style="min-height:140px;max-height:260px;overflow-y:auto;background:#fff;border:1px solid #e2e8f0;border-radius:10px;padding:0.75rem;display:flex;flex-direction:column;gap:0.5rem;"></div>
                <form id="pro-br-squad-form" style="display:grid;gap:0.5rem;margin-top:0.65rem;">
                    <input id="pro-br-squad-input" type="text" placeholder="Write a group message..." style="padding:0.55rem 0.8rem;border-radius:8px;border:1px solid #cbd5e1;">
                    <div style="display:flex;gap:0.5rem;flex-wrap:wrap;">
                        <input id="pro-br-squad-link" type="url" placeholder="Link URL (https://...)" style="flex:1;min-width:160px;padding:0.5rem 0.75rem;border-radius:8px;border:1px solid #cbd5e1;">
                        <input id="pro-br-squad-photo-url" type="url" placeholder="Photo URL (https://...)" style="flex:1;min-width:160px;padding:0.5rem 0.75rem;border-radius:8px;border:1px solid #cbd5e1;">
                        <input id="pro-br-squad-photo-file" type="file" accept="image/*" style="font-size:0.8rem;">
                        <button type="submit" class="btn-sm btn-primary">Send to Group</button>
                    </div>
                </form>
            </div>
        `;
        document.getElementById('pro-br-refresh-btn').addEventListener('click', loadAll);
    }

    async function loadBrandPromotionRequests() {
        const box = document.getElementById('pro-br-promos-list');
        if (!box) return;
        const rows = await api('/api/professional/brand-promotions').catch(() => []);
        if (!rows.length) {
            box.innerHTML = '<p style="color:#64748b;">No direct brand promotion requests received yet.</p>';
            return;
        }
        box.innerHTML = rows.map(r => `
            <div style="border:${r.isBoosted ? '2px solid #f59e0b' : '1px solid #e2e8f0'};background:${r.isBoosted ? '#fffbeb' : '#fff'};border-radius:10px;padding:0.8rem;margin-bottom:0.55rem;">
                <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:0.5rem;">
                    <div>
                        <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;margin-bottom:4px;">
                            ${r.isBoosted ? '<span style="background:#f59e0b;color:#fff;padding:2px 8px;border-radius:999px;font-size:11px;font-weight:800;">★ URGENT FEATURED</span>' : ''}
                            <span style="background:#e2e8f0;color:#0f172a;padding:2px 8px;border-radius:999px;font-size:11px;font-weight:700;">${esc(String(r.status || '').replace(/_/g, ' '))}</span>
                            <span style="background:${r.paymentStatus === 'RELEASED' ? '#dcfce7' : (r.paymentStatus === 'ESCROW_FUNDED' ? '#dbeafe' : '#f1f5f9')};color:#0f172a;padding:2px 8px;border-radius:999px;font-size:11px;font-weight:700;">${esc(String(r.paymentStatus || '').replace(/_/g, ' '))}</span>
                        </div>
                        <strong>${esc(r.campaignTitle)}</strong> &mdash; <span style="color:#475569;">${esc(r.brandName)}</span> (${esc(r.requestCode)})
                        <div style="font-size:0.84rem;color:#334155;margin-top:3px;">Deliverables: <b>${esc(r.deliverables)}</b> &bull; Offer: <b>₹${Number(r.offerAmount || 0).toLocaleString('en-IN')}</b> (${esc(r.offerType)}) ${r.targetLanguage ? `&bull; ${esc(r.targetLanguage)}` : ''}</div>
                        ${r.customBrief ? `<div style="font-size:0.82rem;color:#475569;margin-top:3px;">${esc(r.customBrief)}</div>` : ''}
                        ${r.mandatoryHashtags ? `<div style="font-size:0.82rem;color:#be123c;margin-top:2px;"><b>Hashtags:</b> ${esc(r.mandatoryHashtags)}</div>` : ''}
                        ${r.revisionNotes ? `<div style="font-size:0.82rem;color:#b91c1c;margin-top:2px;"><b>Revision Note:</b> ${esc(r.revisionNotes)}</div>` : ''}
                        ${r.mediaKitUrl ? `<div style="font-size:0.82rem;margin-top:3px;"><a href="${esc(r.mediaKitUrl)}" target="_blank" rel="noopener noreferrer">Open Media Kit / Brief ↗</a></div>` : ''}
                        ${r.draftUrl ? `<div style="font-size:0.82rem;margin-top:2px;"><b>Draft:</b> <a href="${esc(r.draftUrl)}" target="_blank" rel="noopener noreferrer">${esc(r.draftUrl)} ↗</a></div>` : ''}
                        ${r.livePostUrl ? `<div style="font-size:0.82rem;margin-top:2px;"><b>Live Post:</b> <a href="${esc(r.livePostUrl)}" target="_blank" rel="noopener noreferrer">${esc(r.livePostUrl)} ↗</a></div>` : ''}
                        ${r.contractExpiryDate ? `<div style="font-size:0.82rem;margin-top:2px;"><b>Contract Expiry:</b> ${esc(r.contractExpiryDate)} ${r.contractExpired ? '<span style="color:#15803d;font-weight:700;">(Expired · Delete Unlocked)</span>' : '<span style="color:#b45309;font-weight:700;">(Active)</span>'}</div>` : ''}
                    </div>
                    <div style="display:flex;gap:0.4rem;flex-wrap:wrap;">
                        ${r.status === 'REQUEST_SENT' ? `
                            <button type="button" class="btn-sm btn-primary pro-bp-resp" data-id="${r.id}" data-act="ACCEPT">Accept</button>
                            <button type="button" class="btn-sm btn-danger pro-bp-resp" data-id="${r.id}" data-act="DECLINE">Decline</button>
                        ` : ''}
                        ${['ACCEPTED', 'CHANGES_REQUESTED', 'DRAFT_SUBMITTED', 'APPROVED_LIVE'].includes(String(r.status || '').toUpperCase()) ? `
                            <button type="button" class="btn-sm btn-primary pro-bp-sub" data-id="${r.id}" data-cur="${esc(r.draftUrl || '')}">Submit Draft / Live Link</button>
                        ` : ''}
                        ${(r.draftUrl || r.livePostUrl) ? (r.canDeleteVideo
                            ? `<button type="button" class="btn-sm btn-danger pro-bp-del" data-id="${r.id}">Delete Promotion Video</button>`
                            : `<button type="button" class="btn-sm btn-secondary" disabled>${esc(r.contractExpiryDate ? 'Delete Locked until ' + r.contractExpiryDate : 'Delete Locked (No Expiry)')}</button>`) : ''}
                    </div>
                </div>
            </div>
        `).join('');

        box.querySelectorAll('.pro-bp-resp').forEach(btn => {
            btn.addEventListener('click', async () => {
                btn.disabled = true;
                try {
                    await api(`/api/professional/brand-promotions/${btn.dataset.id}/respond`, {
                        method: 'POST',
                        body: JSON.stringify({ action: btn.dataset.act })
                    });
                    showMsg(`Brand promotion ${btn.dataset.act.toLowerCase()}ed.`);
                    await loadBrandPromotionRequests();
                } catch (err) {
                    btn.disabled = false;
                    showMsg(err.message, true);
                }
            });
        });

        box.querySelectorAll('.pro-bp-sub').forEach(btn => {
            btn.addEventListener('click', async () => {
                const draftUrl = prompt('Paste your Draft Video / Post Link:', btn.dataset.cur || 'https://drive.google.com/...');
                if (draftUrl === null) return;
                const livePostUrl = prompt('Live Post URL (optional if still in draft):', '') || '';
                try {
                    await api(`/api/professional/brand-promotions/${btn.dataset.id}/submit-deliverable`, {
                        method: 'POST',
                        body: JSON.stringify({ draftUrl: draftUrl.trim(), livePostUrl: livePostUrl.trim() })
                    });
                    showMsg('Brand promotion deliverable submitted!');
                    await loadBrandPromotionRequests();
                } catch (err) { showMsg(err.message, true); }
            });
        });

        box.querySelectorAll('.pro-bp-del').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (!confirm('Delete your promotion video link(s) for this expired contract?')) return;
                btn.disabled = true;
                try {
                    await api(`/api/professional/brand-promotions/${btn.dataset.id}/video`, { method: 'DELETE' });
                    showMsg('Company promotion video deleted.');
                    await loadBrandPromotionRequests();
                } catch (err) {
                    btn.disabled = false;
                    showMsg(err.message, true);
                }
            });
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
                oppsBox.innerHTML = '<p style="color:#64748b;">No open multi-slot Brand Direct Hire campaigns available right now.</p>';
            } else {
                oppsBox.innerHTML = opps.map(c => `
                    <div style="border:1px solid #e2e8f0;border-radius:10px;padding:0.85rem;background:#fff;">
                        <strong>${esc(c.title)}</strong>
                        <div style="font-size:0.84rem;color:#475569;margin:0.25rem 0 0.5rem;">
                            ${esc(c.brandName)} &bull; ${esc(c.location || 'Remote')} &bull; ${esc(c.shootType || 'Campaign')}
                            ${c.startDate ? ` &bull; ${esc(c.startDate)} to ${esc(c.endDate || 'TBD')}` : ''}
                        </div>
                        ${(c.slots || []).map(s => `
                            <div style="border-top:1px solid #f1f5f9;padding-top:0.45rem;margin-top:0.45rem;display:flex;justify-content:space-between;align-items:center;gap:0.5rem;flex-wrap:wrap;">
                                <div style="font-size:0.83rem;">
                                    <b>${esc(s.roleTitle)}</b> (${esc(s.skillCategory)}) &bull; ₹${Number(s.rateInr || 0).toLocaleString('en-IN')} (${esc(s.rateType)}) &bull; ${s.acceptedCount}/${s.headcountNeeded} filled
                                    ${s.usageRights ? `<div style="color:#64748b;font-size:0.78rem;">Usage: ${esc(s.usageRights)}</div>` : ''}
                                </div>
                                ${s.alreadyApplied
                                    ? `<span style="font-size:0.8rem;font-weight:700;color:#0369a1;">Applied (${esc(s.myApplicationStatus)})</span>`
                                    : (s.status === 'CLOSED' || s.status === 'FILLED'
                                        ? `<span style="font-size:0.8rem;color:#64748b;">${esc(s.status)}</span>`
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
                        } catch (err) { showMsg(err.message, true); }
                    });
                });
            }
        }

        if (appsBox) {
            if (!apps.length) {
                appsBox.innerHTML = '<p style="color:#64748b;">No Brand Direct Hire applications or offers yet.</p>';
            } else {
                appsBox.innerHTML = `<h4 style="margin:0.35rem 0 0.5rem;">My Direct Hire Offers, Contracts &amp; Deliverables (${apps.length})</h4>` + apps.map(a => {
                    const dc = a.contract;
                    const st = String(a.status || '').toUpperCase();
                    const dcStatus = dc ? String(dc.contractStatus || '').toUpperCase() : '';
                    const delivs = Array.isArray(a.deliverables) ? a.deliverables : [];
                    return `
                    <div style="border:1px solid #e2e8f0;border-radius:10px;padding:0.75rem;margin-bottom:0.55rem;background:#fff;">
                        <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:0.5rem;">
                            <div>
                                <strong>${esc(a.campaignTitle)}</strong> &mdash; ${esc(a.roleTitle)} (${esc(a.brandName)})
                                <div style="font-size:0.83rem;color:#475569;margin-top:2px;">
                                    Application Status: <b>${esc(st)}</b> &bull; Rate: <b>₹${Number(a.proposedQuoteInr || a.rateInr || 0).toLocaleString('en-IN')}</b>
                                    ${dc ? ` &bull; Contract: <b>${esc(dc.contractNumber)}</b> [${esc(dcStatus)}]` : ''}
                                </div>
                                ${dc?.contractTerms ? `<div style="font-size:0.8rem;color:#334155;margin-top:4px;">${esc(dc.contractTerms)}</div>` : ''}
                                ${a.callSheetNotes ? `<div style="font-size:0.8rem;color:#0f766e;margin-top:3px;"><b>Call Sheet:</b> ${esc(a.callSheetNotes)}</div>` : ''}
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
                        ${delivs.length ? `<div style="margin-top:6px;padding-top:6px;border-top:1px dashed #e2e8f0;font-size:0.82rem;">
                            ${delivs.map(d => `<div>• <b>${esc(d.milestoneTitle)}</b> [${esc(d.status)}] ${d.fileUrl ? `<a href="${esc(d.fileUrl)}" target="_blank" rel="noopener noreferrer">View File ↗</a>` : ''} ${d.revisionNotes ? `<span style="color:#b91c1c;">Revision: ${esc(d.revisionNotes)}</span>` : ''} ${d.payoutReleased ? `<span style="color:#15803d;font-weight:700;">✓ Payout Released ₹${Number(d.netPayoutAmount || 0).toLocaleString('en-IN')} (${esc(d.gstInvoiceNumber || '')})</span>` : ''}</div>`).join('')}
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
        const s = await api('/api/professional/campaigns/summary');
        const items = [
            ['Open Campaigns', s.openCampaigns],
            ['My Applications', s.myApplications],
            ['Pending Invites', s.pendingInvitations],
            ['Active Campaigns', s.activeParticipations],
            ['Deliverables', s.assignedDeliverables],
            ['Contracts', s.campaignContracts]
        ];
        box.innerHTML = items.map(([k, v]) => `
            <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:0.7rem;">
                <div style="font-size:0.78rem;color:#64748b;">${esc(k)}</div>
                <div style="font-size:1.25rem;font-weight:700;">${esc(v)}</div>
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
            box.innerHTML = '<p style="color:#64748b;">No open brand campaigns available right now.</p>';
            return;
        }
        box.innerHTML = merged.map(c => `
            <div style="border:1px solid #e2e8f0;border-radius:10px;padding:0.85rem;background:#fff;">
                <strong>${esc(c.title)}</strong>
                <div style="font-size:0.84rem;color:#475569;margin:0.35rem 0;">
                    ${esc(c.brandName)} &bull; ${esc(c.targetPlatforms || 'Social')} &bull; ₹${esc(c.budgetMin)}${c.budgetMax && c.budgetMax !== c.budgetMin ? ' - ₹' + esc(c.budgetMax) : ''}
                </div>
                ${c.alreadyApplied
                    ? `<span style="font-size:0.82rem;font-weight:600;color:#0369a1;">Applied (${esc(c.myApplicationStatus || 'PITCHED')})</span>`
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
                } catch (err) { showMsg(err.message, true); }
            });
        });
    }

    async function loadInvitations() {
        const box = document.getElementById('pro-br-invites-list');
        if (!box) return;
        const rows = await api('/api/professional/campaigns/invitations');
        if (!rows.length) {
            box.innerHTML = '<p style="color:#64748b;">No brand campaign invitations yet.</p>';
            return;
        }
        box.innerHTML = rows.map(i => `
            <div style="border:1px solid #e2e8f0;border-radius:8px;padding:0.65rem;margin-bottom:0.5rem;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:0.5rem;">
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
        const box = document.getElementById('pro-br-delivs-list');
        if (!box) return;
        const rows = await api('/api/professional/campaigns/deliverables');
        if (!rows.length) {
            box.innerHTML = '<p style="color:#64748b;">No deliverables assigned yet.</p>';
            return;
        }
        box.innerHTML = rows.map(d => `
            <div style="border:1px solid #e2e8f0;border-radius:8px;padding:0.65rem;margin-bottom:0.5rem;">
                <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:0.5rem;">
                    <span><strong>${esc(d.deliverableCode)}</strong>: ${esc(d.title)} (${esc(d.campaignTitle)}) [<b>${esc(d.submissionStatus)}</b>]</span>
                    <div style="display:flex;gap:0.35rem;flex-wrap:wrap;">
                        ${(d.submissionStatus === 'PENDING' || d.submissionStatus === 'IN_PROGRESS' || d.submissionStatus === 'REVISION_REQUESTED' || d.submissionStatus === 'REJECTED')
                            ? `<button type="button" class="btn-sm btn-primary pro-br-sub" data-id="${d.id}">Submit Content URL</button>` : ''}
                        ${d.campaignId ? `<button type="button" class="btn-sm btn-secondary pro-br-dispute" data-camp-id="${d.campaignId}" data-title="${esc(d.campaignTitle || d.title)}" style="color:#be123c;border-color:#fecdd3;">⚖ Raise Dispute</button>` : ''}
                    </div>
                </div>
                ${d.reviewComments ? `<div style="font-size:0.82rem;color:#b45309;margin-top:0.3rem;">Review: ${esc(d.reviewComments)}</div>` : ''}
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

    function renderBrandPaymentCards(payments) {
        const list = Array.isArray(payments) ? payments : [];
        if (!list.length) return '<p class="ew-app-meta" style="color:#64748b;margin:0;">No brand campaign fee payments logged yet.</p>';
        return list.map((p) => {
            const st = String(p.paymentStatus || 'PENDING').toUpperCase();
            const isPaid = st === 'PAID' || st === 'REIMBURSED';
            const rawDt = String(p.paymentDateTime || p.paymentDate || '').trim();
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
            <div class="ew-panel ew-bridge-row" style="border:1px solid #e2e8f0;border-radius:10px;padding:0.75rem;margin-top:8px;display:flex;justify-content:space-between;align-items:center;gap:0.75rem;flex-wrap:wrap;background:#fff;">
                <div class="ew-bridge-row-info">
                    <strong>${esc(p.title || 'Brand Campaign Fee')}</strong>
                    <div class="ew-app-meta" style="font-size:0.84rem;color:#475569;">${esc(p.brandName || p.payerName || 'Brand Partner')} • ${esc(p.campaignTitle || 'Brand Collaboration')}${dtLabel ? ` • ${esc(dtLabel)}` : ''}</div>
                    <div class="ew-app-meta" style="font-size:0.84rem;color:#334155;">Amount: <strong>₹${Number(p.amountInr || p.totalAmount || 0).toLocaleString('en-IN')}</strong> (Paid: ₹${Number(p.paidAmount || 0).toLocaleString('en-IN')}) via ${esc(p.paymentMethod || 'UPI')}${p.notes ? ` · ${esc(p.notes)}` : ''}</div>
                </div>
                <span class="ew-badge ${isPaid ? 'accepted' : 'shortlisted'}">${esc(st)}</span>
            </div>`;
        }).join('');
    }

    function syncBrandContractsToUnifiedStore(contracts) {
        window.__ewContractsStore = window.__ewContractsStore || { MOVIE: [], EVENT: [], BRAND: [] };
        window.__ewContractsStore.BRAND = (Array.isArray(contracts) ? contracts : []).map((c) => {
            const status = String(c.contractStatus || 'SENT').toUpperCase();
            const isSigned = ['SIGNED', 'ACTIVE', 'COMPLETED', 'ACCEPTED'].includes(status);
            let savedSig = null;
            try { savedSig = JSON.parse(localStorage.getItem(`ew_br_sig_${c.id}`) || 'null'); } catch (_) { savedSig = null; }
            const dates = [c.startDate, c.endDate].filter(Boolean).join(' → ') || 'As scheduled';
            return {
                source: 'BRAND',
                sourceLabel: '🏷 Brand',
                kind: 'BRAND',
                id: c.id,
                title: c.contractNumber || `Brand Contract #${c.id}`,
                subtitle: `${c.firstPartyName || 'Brand Partner'} — ${c.serviceDetails || 'Brand Campaign Agreement'}`,
                companyName: c.firstPartyName || 'Brand Partner',
                projectTitle: c.serviceDetails || 'Brand Campaign Agreement',
                roleName: 'Brand Creator / Talent',
                paymentTerms: c.contractType || 'Brand Campaign Collaboration',
                shootingDates: dates,
                actorSignedAt: c.acceptedAt || savedSig?.signedAt || '',
                amount: c.agreedAmount,
                meta: `${c.contractType || 'Brand Agreement'} • Campaign Dates: ${dates}`,
                conditions: c.termsAndConditions || '',
                signedBy: savedSig?.signatureName || (isSigned ? (c.secondPartyName || 'Accepted') : ''),
                signedData: savedSig?.signatureDataUrl || '',
                documentPath: '',
                status,
                isSigned
            };
        });
        window.__ewRenderUnifiedContracts?.();
    }

    async function loadContractsAndPayments() {
        const box = document.getElementById('pro-br-contracts-list');
        const [contracts, payments, disputes] = await Promise.all([
            api('/api/professional/campaigns/contracts').catch(() => []),
            box ? api('/api/professional/campaigns/payments').catch(() => []) : Promise.resolve([]),
            box ? api('/api/professional/disputes').catch(() => []) : Promise.resolve([])
        ]);
        syncBrandContractsToUnifiedStore(contracts);
        if (!box) return;
        const payList = Array.isArray(payments) ? payments : [];
        const paidTotal = payList.reduce((s, p) => s + Number(p.paidAmount || 0), 0);
        const pendingTotal = payList.reduce((s, p) => s + Number(p.pendingAmount || 0), 0);

        if (!box) return;
        if (!contracts.length && !payList.length && !disputes.length) {
            box.innerHTML = '<p style="color:#64748b;">No brand campaign contracts or payment records yet.</p>';
            return;
        }
        const disputeCards = disputes.map(d => `
            <div style="border:1px solid #fecdd3;border-radius:8px;padding:0.65rem;margin-top:0.5rem;background:#fff1f2;display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                <div><strong>${esc(d.caseCode)}</strong> · ${esc(d.contextTitle || 'Dispute')} [<b>${esc(d.status)}</b>] — ${esc(d.reason)}</div>
                <button type="button" class="btn-sm btn-secondary pro-dsp-open" data-id="${d.id}">View Mediation Case</button>
            </div>
        `).join('');
        box.innerHTML = `
            <div style="margin-bottom:8px;">Contracts: <b>${contracts.length}</b> &bull; Payment Records: <b>${payList.length}</b> (Paid: <b>₹${paidTotal.toLocaleString('en-IN')}</b> • Pending: <b>₹${pendingTotal.toLocaleString('en-IN')}</b>) &bull; Disputes: <b>${disputes.length}</b></div>
            ${renderBrandPaymentCards(payList)}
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
            box.innerHTML = '<p style="color:#64748b;">No physical product shipments assigned yet.</p>';
            return;
        }
        box.innerHTML = rows.map(s => {
            const isDelivered = s.status === 'DELIVERED';
            const canReceive = !s.confirmedReceivedAt;
            const confirmed = Boolean(s.confirmedReceivedAt);
            const hasOpenComplaint = String(s.complaintStatus || '').toUpperCase() === 'OPEN';
            return `<div style="border:1px solid ${hasOpenComplaint ? '#fecdd3' : (confirmed ? '#bbf7d0' : (isDelivered ? '#fde68a' : '#bfdbfe'))};border-radius:10px;padding:0.75rem;margin-bottom:0.55rem;background:${hasOpenComplaint ? '#fff1f2' : (confirmed ? '#f0fdf4' : (isDelivered ? '#fffbeb' : '#eff6ff'))};">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                    <strong>📦 ${esc(s.productNameSku || 'Product Seeding Package')} (${esc(s.brandName || 'Brand')})</strong>
                    <div style="display:flex;gap:6px;align-items:center;flex-wrap:wrap;">
                        ${hasOpenComplaint ? '<span style="font-size:0.75rem;font-weight:700;padding:2px 8px;border-radius:999px;background:#be123c;color:#fff;">⚠ Complaint Open</span>' : ''}
                        <span style="font-size:0.78rem;font-weight:700;padding:2px 8px;border-radius:999px;background:#fff;border:1px solid #cbd5e1;">${esc(String(s.status || '').replace(/_/g, ' '))}</span>
                    </div>
                </div>
                <div style="font-size:0.83rem;color:#334155;margin-top:4px;">
                    Courier: <b>${esc(s.courierPartner || 'TBD')}</b> &bull; Tracking ID: <b>${esc(s.trackingId || 'Pending')}</b>
                    ${s.trackingUrl ? ` &bull; <a href="${esc(s.trackingUrl)}" target="_blank" rel="noopener" style="color:#be123c;font-weight:700;">Track ↗</a>` : ''}
                </div>
                ${hasOpenComplaint ? `<div style="font-size:0.82rem;color:#be123c;font-weight:600;margin-top:5px;">⚠ Complaint: ${esc(s.complaintReason || 'Issue reported')}</div>` : ''}
                ${confirmed
                    ? `<div style="font-size:0.82rem;color:#15803d;font-weight:700;margin-top:5px;">▶ Confirmed Received · Content creation countdown started (Target: ${esc(String(s.countdownTargetAt || '').slice(0, 10))})</div>`
                    : (isDelivered
                        ? `<div style="font-size:0.82rem;color:#92400e;font-weight:700;margin-top:5px;">Delivered! Confirm receipt to start your deliverable countdown.</div>`
                        : `<div style="font-size:0.82rem;color:#1e40af;font-weight:700;margin-top:5px;">⏸ Deliverable deadline paused while package is in transit.</div>`)}
                <div style="margin-top:8px;display:flex;gap:8px;align-items:center;flex-wrap:wrap;justify-content:flex-end;">
                    ${canReceive ? `<button type="button" class="btn-sm btn-primary pro-ship-confirm" data-id="${s.id}">✓ Receive</button>` : ''}
                    <button type="button" class="btn-sm btn-secondary pro-ship-complaint" data-id="${s.id}" data-brand-id="${esc(s.brandId || '')}" data-brand-name="${esc(s.brandName || 'Brand')}" data-sku="${esc(s.productNameSku || 'Product Package')}" style="border-color:#fecdd3;color:#be123c;background:#fff;">⚠ Complaint</button>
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
                    showMsg('Complaint saved & opening direct message to ' + btn.dataset.brandName + '…');
                    await loadShipments();

                    // Open Direct Messages with the Brand Company directly
                    const chatSel = document.getElementById('pro-br-chat-select');
                    const chatInp = document.getElementById('pro-br-chat-input');
                    const chatSec = document.getElementById('pro-br-chat-section');
                    if (chatSel && btn.dataset.brandId) {
                        if (![...chatSel.options].some(o => String(o.value) === String(btn.dataset.brandId))) {
                            const opt = document.createElement('option');
                            opt.value = btn.dataset.brandId;
                            opt.textContent = btn.dataset.brandName || ('Brand #' + btn.dataset.brandId);
                            chatSel.add(opt);
                        }
                        chatSel.value = String(btn.dataset.brandId);
                        chatSel.dispatchEvent(new Event('change'));
                    }
                    if (chatInp) {
                        chatInp.value = `Product Seeding Complaint (${btn.dataset.sku}): ${reason.trim()}`;
                    }
                    if (chatSec) {
                        chatSec.scrollIntoView({ behavior: 'smooth', block: 'center' });
                    }
                    setTimeout(() => chatInp?.focus(), 300);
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
            box.innerHTML = '<p style="color:#64748b;">No brand promotional videos published yet.</p>';
            return;
        }
        box.innerHTML = rows.map(v => `
            <div style="border:1px solid #e2e8f0;border-radius:10px;padding:0.85rem;background:#fff;">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                    <strong>${esc(v.title)}</strong>
                    <span style="font-size:0.75rem;color:#be123c;font-weight:700;">${esc(v.brandName || 'Brand')}</span>
                </div>
                <div style="font-size:0.78rem;color:#64748b;margin-top:2px;">${esc(v.category || 'Brand Promo')}</div>
                ${v.description ? `<p style="font-size:0.83rem;color:#475569;margin:0.4rem 0 0;">${esc(v.description)}</p>` : ''}
                ${renderVideoEmbed(v.videoUrl)}
            </div>
        `).join('');
    }

    async function loadBrandChatThreads() {
        const sel = document.getElementById('pro-br-chat-select');
        if (!sel) return;
        const prev = sel.value;
        const threads = await api('/api/professional/brand-chat/threads').catch(() => []);
        if (!threads.length) {
            sel.innerHTML = '<option value="">No brands available yet</option>';
            return;
        }
        sel.innerHTML = threads.map(t => `<option value="${t.brandId}">${esc(t.brandName)}${t.industryCategory ? ' · ' + esc(t.industryCategory) : ''}${t.messageCount ? ' (' + t.messageCount + ' msgs)' : ''}</option>`).join('');
        if (prev && threads.some(t => String(t.brandId) === String(prev))) sel.value = prev;
        await loadBrandChatMessages();
    }

    async function loadBrandChatMessages() {
        const sel = document.getElementById('pro-br-chat-select');
        const box = document.getElementById('pro-br-chat-messages');
        if (!sel || !box) return;
        const brandId = sel.value;
        if (!brandId) {
            box.innerHTML = '<p style="color:#64748b;margin:0;">Select a Brand to view or send messages.</p>';
            return;
        }
        const rows = await api(`/api/professional/brand-chat/${brandId}`).catch(() => []);
        if (!rows.length) {
            box.innerHTML = '<p style="color:#64748b;margin:0;">No messages with this Brand yet. Send a message below!</p>';
            return;
        }
        box.innerHTML = rows.map(m => {
            const isMe = String(m.senderType || '').toUpperCase() !== 'BRAND';
            return `<div style="align-self:${isMe ? 'flex-end' : 'flex-start'};max-width:78%;padding:0.5rem 0.75rem;border-radius:10px;background:${isMe ? '#be123c' : '#f1f5f9'};color:${isMe ? '#fff' : '#0f172a'};font-size:0.86rem;">
                <div>${esc(m.message)}</div>
                <div style="font-size:0.72rem;opacity:0.78;margin-top:2px;">${isMe ? 'You' : 'Brand'} &bull; ${esc((m.sentAt || '').replace('T', ' ').slice(0, 16))}</div>
            </div>`;
        }).join('');
        box.scrollTop = box.scrollHeight;
    }

    function bindBrandChatEvents() {
        document.getElementById('pro-br-chat-select')?.addEventListener('change', loadBrandChatMessages);
        document.getElementById('pro-br-chat-refresh')?.addEventListener('click', loadBrandChatMessages);
        document.getElementById('pro-br-chat-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const sel = document.getElementById('pro-br-chat-select');
            const inp = document.getElementById('pro-br-chat-input');
            const brandId = sel?.value;
            const message = inp?.value?.trim();
            if (!brandId || !message) return;
            try {
                await api(`/api/professional/brand-chat/${brandId}`, {
                    method: 'POST',
                    body: JSON.stringify({ message })
                });
                inp.value = '';
                showMsg('Message sent to Brand!');
                await loadBrandChatMessages();
            } catch (err) {
                showMsg(err.message, true);
            }
        });
    }

    async function loadSquadGroups() {
        const sel = document.getElementById('pro-br-squad-select');
        if (!sel) return;
        const prev = sel.value;
        const groups = await api('/api/professional/squad-groups').catch(() => []);
        if (!groups.length) {
            sel.innerHTML = '<option value="">Not added to any Influencer Team group yet</option>';
            return;
        }
        sel.innerHTML = groups.map(g => `<option value="${g.id}">${esc(g.squadName || 'Team Group')} (${esc(g.brandName)}) &bull; ${g.memberCount} members</option>`).join('');
        if (prev && groups.some(g => String(g.id) === String(prev))) sel.value = prev;
        await loadSquadGroupMessages();
    }

    async function loadSquadGroupMessages() {
        const sel = document.getElementById('pro-br-squad-select');
        const box = document.getElementById('pro-br-squad-messages');
        if (!sel || !box) return;
        const squadId = sel.value;
        if (!squadId) {
            box.innerHTML = '<p style="color:#64748b;margin:0;">Select a team group to view or send messages, links, and photos.</p>';
            return;
        }
        const rows = await api(`/api/professional/squad-groups/${squadId}/messages`).catch(() => []);
        if (!rows.length) {
            box.innerHTML = '<p style="color:#64748b;margin:0;">No group messages yet. Send a message, link, or photo below!</p>';
            return;
        }
        box.innerHTML = rows.map(m => {
            const isBrand = String(m.senderRole || '').toUpperCase() === 'BRAND';
            return `<div style="align-self:${isBrand ? 'flex-start' : 'flex-end'};max-width:80%;padding:0.55rem 0.8rem;border-radius:10px;background:${isBrand ? '#f1f5f9' : '#be123c'};color:${isBrand ? '#0f172a' : '#fff'};font-size:0.86rem;">
                <div style="font-weight:700;font-size:0.78rem;margin-bottom:2px;">${esc(m.senderName || 'Member')} (${isBrand ? 'Brand' : 'Creator'})</div>
                ${m.message ? `<div>${esc(m.message)}</div>` : ''}
                ${m.linkUrl ? `<div style="margin-top:4px;"><a href="${esc(m.linkUrl)}" target="_blank" rel="noopener noreferrer" style="color:${isBrand ? '#be123c' : '#fde68a'};font-weight:700;text-decoration:underline;">🔗 ${esc(m.linkUrl)}</a></div>` : ''}
                ${m.photoUrl ? `<div style="margin-top:6px;"><a href="${esc(m.photoUrl)}" target="_blank" rel="noopener noreferrer"><img src="${esc(m.photoUrl)}" alt="Group photo" style="max-width:220px;max-height:170px;border-radius:8px;object-fit:cover;display:block;"></a></div>` : ''}
                <div style="font-size:0.7rem;opacity:0.75;margin-top:3px;">${esc((m.sentAt || '').replace('T', ' ').slice(0, 16))}</div>
            </div>`;
        }).join('');
        box.scrollTop = box.scrollHeight;
    }

    function bindSquadGroupEvents() {
        document.getElementById('pro-br-squad-select')?.addEventListener('change', loadSquadGroupMessages);
        document.getElementById('pro-br-squad-refresh')?.addEventListener('click', loadSquadGroupMessages);
        document.getElementById('pro-br-squad-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const squadId = document.getElementById('pro-br-squad-select')?.value;
            const message = document.getElementById('pro-br-squad-input')?.value?.trim() || '';
            const linkUrl = document.getElementById('pro-br-squad-link')?.value?.trim() || '';
            const photoUrl = document.getElementById('pro-br-squad-photo-url')?.value?.trim() || '';
            const file = document.getElementById('pro-br-squad-photo-file')?.files?.[0];
            if (!squadId || (!message && !linkUrl && !photoUrl && !file)) return;
            try {
                if (file) {
                    const fd = new FormData();
                    fd.append('photo', file);
                    fd.append('message', message);
                    fd.append('linkUrl', linkUrl);
                    const r = await fetch(`/api/professional/squad-groups/${squadId}/messages/upload`, {
                        method: 'POST', credentials: 'same-origin', body: fd
                    });
                    if (!r.ok) {
                        const d = await r.json().catch(() => ({}));
                        throw new Error(d.message || 'Upload failed');
                    }
                } else {
                    await api(`/api/professional/squad-groups/${squadId}/messages`, {
                        method: 'POST', body: JSON.stringify({ message, linkUrl, photoUrl })
                    });
                }
                e.target.reset();
                showMsg('Sent to Influencer Team group!');
                await loadSquadGroupMessages();
            } catch (err) {
                showMsg(err.message, true);
            }
        });
    }

    async function loadAll() {
        try {
            renderShell();
            bindBrandChatEvents();
            bindSquadGroupEvents();
            await Promise.all([loadBrandPromotionRequests(), loadDirectHireSection(), loadSummary(), loadCampaigns(), loadInvitations(), loadDeliverables(), loadContractsAndPayments(), loadShipments(), loadBrandVideos(), loadBrandChatThreads(), loadSquadGroups()]);
        } catch (err) {
            console.warn('Phase 7 pro brands bridge:', err.message);
        }
    }

    window.__ewReloadBrandContracts = loadContractsAndPayments;

    document.addEventListener('DOMContentLoaded', () => {
        renderShell();
        setTimeout(loadAll, 600);
    });
})();
