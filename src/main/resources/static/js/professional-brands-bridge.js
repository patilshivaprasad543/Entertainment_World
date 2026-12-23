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
                    <h2 style="margin:0;">Brand Campaigns &amp; Direct Hire</h2>
                    <span class="ew-bridge-sub" style="font-size:0.88rem;color:#57534e;">Apply to Brand Direct Hire slots &amp; posted campaigns and submit campaign deliverables</span>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;">
                    <button type="button" id="pro-br-refresh-btn" class="btn-sm btn-secondary">Refresh Brand Campaigns</button>
                </div>
            </div>
            <div id="pro-brands-status" style="display:none;padding:0.65rem 0.9rem;border-radius:8px;margin:0.75rem 0;font-weight:600;"></div>
            <div id="pro-br-kpis" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(135px,1fr));gap:0.75rem;margin:0.85rem 0;"></div>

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
            <div style="margin-top:1.25rem;" hidden>
                <h3 style="margin:0 0 0.5rem;">4. Physical Product Deliveries</h3>
                <div id="pro-br-shipments-list"></div>
            </div>
            <div class="ew-panel" style="margin-top:1.25rem;padding:14px;display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;">
                <div>
                    <strong style="display:block;">5. Direct Brand Chats &amp; Connection Threads</strong>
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
                oppsBox.innerHTML = '<p style="color:#57534e;">No open multi-slot Brand Direct Hire campaigns available right now.</p>';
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
                appsBox.innerHTML = '<p style="color:#57534e;">No Brand Direct Hire applications or offers yet.</p>';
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
        const [s, dhOpps, wfCamps] = await Promise.all([
            api('/api/professional/campaigns/summary').catch(() => ({})),
            api('/api/v1/brand/direct-hire/professional/opportunities').catch(() => []),
            api('/api/workflow/brand-campaigns').catch(() => [])
        ]);
        const openCamps = (Array.isArray(wfCamps) ? wfCamps.length : 0) || Number(s.openCampaigns || 0);
        const dhCount = Array.isArray(dhOpps) ? dhOpps.length : 0;
        const items = [
            ['Direct Hire Campaigns', dhCount],
            ['Open Brand Campaigns', openCamps],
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

    function isLightCampaignBg(bgType, bgVal, overlayOpacity) {
        const val = String(bgVal || '').trim().toLowerCase();
        if (bgType === 'image') return Number(overlayOpacity ?? 55) < 30;
        if (/^#[0-9a-f]{6}$/i.test(val)) {
            const r = parseInt(val.slice(1, 3), 16);
            const g = parseInt(val.slice(3, 5), 16);
            const b = parseInt(val.slice(5, 7), 16);
            return (0.299 * r + 0.587 * g + 0.114 * b) > 155;
        }
        return ['#faf6f0', '#f1f5f9', '#eef2ff', '#ecfdf5', '#fef3c7', '#e0e7ff', '#d1fae5'].some((h) => val.includes(h));
    }

    function fmtCampDate(raw) {
        if (!raw) return 'TBD';
        const d = new Date(String(raw) + (String(raw).length === 10 ? 'T00:00:00' : ''));
        if (Number.isNaN(d.getTime())) return String(raw);
        return d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
    }

    function formatCampWorkLoc(execMode, loc) {
        const mode = String(execMode || '');
        if (mode.includes('Hybrid')) return loc && loc !== 'Remote' ? `Hybrid • ${loc}` : 'Hybrid';
        if (mode.includes('On-Site') || mode.includes('Live Event')) return loc && loc !== 'Remote' ? `On-site • ${loc}` : 'On-site';
        if (mode.includes('Remote') || String(loc).toLowerCase() === 'remote') return 'Remote';
        return loc || 'Remote';
    }

    function renderBrandPosterCard(c) {
        const bgType = String(c.backgroundType || (c.backgroundImageUrl ? 'image' : 'gradient')).toLowerCase();
        const bgVal = String(c.backgroundValue || c.backgroundImageUrl || '').trim();
        const overlayOpacity = Math.max(0, Math.min(80, Number(c.overlayOpacity ?? (c.overlayDarkness === 'medium70' ? 45 : 58))));
        const template = String(c.layoutTemplate || 'editorial').toLowerCase();
        let bgStyle = template === 'spotlight'
            ? 'background:linear-gradient(135deg,#0B0F19 0%,#1E1B4B 55%,#4C1D95 100%);'
            : 'background:linear-gradient(135deg,#0B1120 0%,#1E1B4B 52%,#4C1D95 100%);';
        if (bgType === 'image' && bgVal) {
            const alpha = (overlayOpacity / 100).toFixed(2);
            const zoom = Math.max(100, Math.min(160, Number(c.backgroundZoom || 100)));
            const size = zoom > 100 ? `${zoom}%` : 'cover';
            const scrim = template === 'spotlight'
                ? `linear-gradient(180deg, rgba(10,10,18,${Math.max(0.45, Number(alpha))}) 0%, rgba(15,12,24,0.88) 100%)`
                : `linear-gradient(180deg, rgba(15,23,42,${(Number(alpha) * 0.72).toFixed(2)}) 0%, rgba(15,23,42,${alpha}) 100%)`;
            bgStyle = `background-image:${scrim}, url('${esc(bgVal)}');background-size:${size};background-position:${esc(c.backgroundPosition || 'center')};background-attachment:${esc(c.backgroundAttachment || 'scroll')};`;
        } else if ((bgType === 'color' || bgType === 'gradient') && bgVal) {
            bgStyle = `background:${bgVal};`;
        }

        const explicitTheme = String(c.textTheme || 'auto').toLowerCase();
        const isDarkText = explicitTheme === 'dark'
            ? true
            : (explicitTheme === 'light' ? false : (template === 'spotlight' ? false : isLightCampaignBg(bgType, bgVal, overlayOpacity)));
        const fg = isDarkText ? '#0F172A' : '#FFFFFF';
        const subFg = isDarkText ? '#334155' : 'rgba(226,232,240,0.92)';
        const mutedFg = isDarkText ? '#475569' : 'rgba(203,213,225,0.85)';
        const borderCol = isDarkText ? 'rgba(15,23,42,0.12)' : 'rgba(255,255,255,0.18)';
        const pillBg = isDarkText ? 'rgba(255,255,255,0.86)' : 'rgba(255,255,255,0.13)';
        const pillBorder = isDarkText ? 'rgba(15,23,42,0.14)' : 'rgba(255,255,255,0.24)';
        const badgeStyle = `display:inline-flex;align-items:center;gap:6px;padding:5px 12px;border-radius:999px;font-size:11px;font-weight:800;letter-spacing:.06em;text-transform:uppercase;color:${fg};background:${pillBg};border:1px solid ${pillBorder};backdrop-filter:blur(8px);-webkit-backdrop-filter:blur(8px);`;

        const execLabel = c.executionMode === 'Others' && c.executionModeCustom ? c.executionModeCustom : (c.executionMode || 'Creator Sends Video (Remote / UGC)');
        const rawLoc = c.shootCity || c.location || 'Remote';
        const workLoc = formatCampWorkLoc(execLabel, rawLoc);
        const categoryLabel = c.shootType || 'Advertisement';
        const campTypeLabel = c.professionalTypes ? `${execLabel} • ${c.professionalTypes}` : execLabel;
        const dateRange = c.startDate || c.endDate ? `${fmtCampDate(c.startDate)} → ${fmtCampDate(c.endDate)}` : 'Dates TBD';
        const fee = Number(c.budgetMin || c.budgetPerTalent || 0);
        const posterImg = String(c.backgroundImageUrl || (bgType === 'image' ? bgVal : '') || '').trim();
        const titleFont = template === 'editorial' ? "Georgia,'Times New Roman',serif" : 'inherit';

        const decorHtml = `
            <div aria-hidden="true" style="position:absolute;top:-48px;right:-42px;width:180px;height:180px;border-radius:50%;background:radial-gradient(circle,rgba(168,85,247,0.34) 0%,rgba(99,102,241,0.08) 60%,transparent 75%);pointer-events:none;"></div>
            <div aria-hidden="true" style="position:absolute;bottom:-56px;left:-36px;width:160px;height:160px;border-radius:50%;background:radial-gradient(circle,rgba(56,189,248,0.22) 0%,transparent 70%);pointer-events:none;"></div>
            <div aria-hidden="true" style="position:absolute;top:16px;right:18px;width:54px;height:54px;border-radius:14px;border:1px solid ${isDarkText ? 'rgba(15,23,42,0.08)' : 'rgba(255,255,255,0.1)'};transform:rotate(14deg);pointer-events:none;"></div>
        `;
        const posterThumbHtml = posterImg ? `
            <div style="width:100%;height:128px;border-radius:14px;overflow:hidden;border:1px solid ${borderCol};position:relative;z-index:1;background:#0f172a;">
                <img src="${esc(posterImg)}" alt="Campaign poster" style="width:100%;height:100%;object-fit:cover;object-position:${esc(c.backgroundPosition || 'center')};display:block;">
            </div>` : '';

        return `
            <article style="${bgStyle}border-radius:20px;padding:22px;color:${fg};min-height:280px;display:flex;flex-direction:column;justify-content:space-between;gap:14px;border:1px solid ${borderCol};box-shadow:0 18px 40px rgba(15,23,42,0.20);position:relative;overflow:hidden;box-sizing:border-box;">
                ${decorHtml}
                <div style="position:relative;z-index:1;display:flex;flex-direction:column;gap:12px;">
                    <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap;">
                        <span style="${badgeStyle}">✦ Brand Campaign &bull; ${esc(categoryLabel)}</span>
                    </div>
                    ${posterThumbHtml}
                    <h3 style="margin:0;font-family:${titleFont};font-size:21px;line-height:1.22;font-weight:800;color:${fg} !important;word-break:break-word;">${esc(c.title || 'Untitled Brand Campaign')}</h3>
                    <div style="padding:9px 12px;border-radius:12px;background:${pillBg};border:1px solid ${pillBorder};font-size:12.5px;color:${subFg};line-height:1.45;">
                        <span style="font-size:10.5px;font-weight:800;letter-spacing:.08em;text-transform:uppercase;color:${mutedFg};display:block;margin-bottom:2px;">Deliverables</span>
                        <strong style="color:${fg};font-weight:700;">${esc(c.deliverables || 'Reels, Stories, Photos, Videos')}</strong>
                    </div>
                    <div style="display:grid;gap:7px;font-size:12.5px;color:${subFg};">
                        <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                            <span style="font-size:14px;line-height:1;">💰</span>
                            <span><strong style="color:${fg};font-size:14px;">₹${esc(fee.toLocaleString('en-IN'))}</strong> <span style="color:${mutedFg};">/ talent</span></span>
                        </div>
                        <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                            <span style="font-size:14px;line-height:1;">📅</span>
                            <span>${esc(dateRange)}</span>
                        </div>
                        <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                            <span style="font-size:14px;line-height:1;">📍</span>
                            <span>${esc(workLoc)}</span>
                        </div>
                        <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                            <span style="font-size:14px;line-height:1;">🎬</span>
                            <span style="color:${mutedFg};">Type: <strong style="color:${fg};font-weight:700;">${esc(campTypeLabel)}</strong></span>
                        </div>
                    </div>
                </div>
                <div style="position:relative;z-index:1;padding-top:10px;border-top:1px solid ${borderCol};display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                    <span style="font-size:12px;font-weight:700;color:${mutedFg};">${esc(c.brandName || 'Brand Partner')}</span>
                    ${c.alreadyApplied
                        ? `<span style="display:inline-flex;align-items:center;padding:7px 14px;border-radius:999px;font-size:12px;font-weight:800;background:#dcfce7;color:#166534;">✓ Applied (${esc(c.myApplicationStatus || 'PITCHED')})</span>`
                        : `<button type="button" class="btn-sm pro-br-apply" data-id="${c.id}" data-src="${c._source}" data-fee="${fee}" data-title="${esc(c.title || 'Brand Campaign')}" style="padding:8px 18px;border-radius:999px;border:0;background:${isDarkText ? '#991b1b' : '#FFFFFF'};color:${isDarkText ? '#FFFFFF' : '#0F172A'};font-size:12.5px;font-weight:800;cursor:pointer;box-shadow:0 6px 16px rgba(15,23,42,0.18);">Apply Now →</button>`}
                </div>
            </article>`;
    }

    function openApplyCampaignModal({ id, src, fee, title }) {
        let modal = document.getElementById('pro-br-apply-modal');
        if (!modal) {
            modal = document.createElement('div');
            modal.id = 'pro-br-apply-modal';
            modal.style.cssText = 'position:fixed;inset:0;z-index:99990;background:rgba(15,23,42,0.58);display:flex;align-items:center;justify-content:center;padding:16px;';
            modal.innerHTML = `
                <div style="width:100%;max-width:460px;background:#fff;border-radius:16px;padding:22px;box-shadow:0 24px 60px rgba(15,23,42,0.28);font-family:inherit;color:#0f172a;">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;border-bottom:1px solid #e2e8f0;padding-bottom:10px;margin-bottom:14px;">
                        <h3 id="pro-br-apply-modal-title" style="margin:0;font-size:1.05rem;">Apply to Campaign</h3>
                        <button type="button" id="pro-br-apply-modal-close" style="border:1px solid #cbd5e1;background:#fff;border-radius:8px;padding:4px 10px;cursor:pointer;font-weight:700;">✕</button>
                    </div>
                    <form id="pro-br-apply-modal-form" style="display:flex;flex-direction:column;gap:12px;">
                        <input type="hidden" id="pro-br-apply-id">
                        <input type="hidden" id="pro-br-apply-src">
                        <label style="display:flex;flex-direction:column;gap:5px;font-size:0.86rem;font-weight:600;color:#334155;">
                            Proposed Quote (₹) *
                            <input id="pro-br-apply-quote" type="number" min="1" step="any" required style="padding:9px 11px;border:1px solid #cbd5e1;border-radius:9px;font-size:0.95rem;">
                            <span id="pro-br-apply-budget-hint" style="font-size:0.78rem;font-weight:400;color:#64748b;"></span>
                        </label>
                        <label style="display:flex;flex-direction:column;gap:5px;font-size:0.86rem;font-weight:600;color:#334155;">
                            Concept Pitch / Message *
                            <textarea id="pro-br-apply-msg" rows="3" required placeholder="Describe your creative angle and availability..." style="padding:9px 11px;border:1px solid #cbd5e1;border-radius:9px;font-size:0.9rem;resize:vertical;"></textarea>
                        </label>
                        <label style="display:flex;flex-direction:column;gap:5px;font-size:0.86rem;font-weight:600;color:#334155;">
                            Portfolio / Sample Video URL (optional)
                            <input id="pro-br-apply-portfolio" type="url" placeholder="https://..." style="padding:9px 11px;border:1px solid #cbd5e1;border-radius:9px;font-size:0.9rem;">
                        </label>
                        <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:4px;">
                            <button type="button" id="pro-br-apply-modal-cancel" class="btn-sm btn-secondary">Cancel</button>
                            <button type="submit" id="pro-br-apply-modal-submit" class="btn-sm btn-primary">Submit Application</button>
                        </div>
                    </form>
                </div>`;
            document.body.appendChild(modal);

            const closeModal = () => { modal.hidden = true; modal.style.display = 'none'; };
            document.getElementById('pro-br-apply-modal-close')?.addEventListener('click', closeModal);
            document.getElementById('pro-br-apply-modal-cancel')?.addEventListener('click', closeModal);
            modal.addEventListener('click', (ev) => { if (ev.target === modal) closeModal(); });

            document.getElementById('pro-br-apply-modal-form')?.addEventListener('submit', async (ev) => {
                ev.preventDefault();
                const cid = document.getElementById('pro-br-apply-id').value;
                const csrc = document.getElementById('pro-br-apply-src').value;
                const quoteAmount = Number(document.getElementById('pro-br-apply-quote').value || 0);
                const message = document.getElementById('pro-br-apply-msg').value.trim();
                const portfolioUrl = document.getElementById('pro-br-apply-portfolio').value.trim();
                const submitBtn = document.getElementById('pro-br-apply-modal-submit');
                if (!Number.isFinite(quoteAmount) || quoteAmount <= 0) {
                    showMsg('Please enter a valid Proposed Quote (₹) greater than 0.', true);
                    return;
                }
                if (submitBtn) submitBtn.disabled = true;
                try {
                    if (csrc === 'workflow') {
                        await api(`/api/workflow/brand-campaigns/${cid}/pitch`, {
                            method: 'POST',
                            body: JSON.stringify({
                                quoteAmount,
                                quoteInr: quoteAmount,
                                proposedQuoteInr: quoteAmount,
                                proposedFeeInr: quoteAmount,
                                pitchMessage: message || 'Available for this brand campaign.',
                                message: message || 'Available for this brand campaign.',
                                portfolioUrl
                            })
                        });
                    } else {
                        await api(`/api/professional/campaigns/${cid}/apply`, {
                            method: 'POST',
                            body: JSON.stringify({
                                quoteAmount,
                                expectedCompensation: quoteAmount,
                                coverMessage: message || 'Available for this brand campaign.',
                                portfolioReference: portfolioUrl
                            })
                        });
                    }
                    closeModal();
                    showMsg('Applied to brand campaign!');
                    await loadAll();
                    window.EWProPlanSync?.refresh?.();
                } catch (err) {
                    showMsg(err.message, true);
                    if (/limit|upgrade|plan/i.test(err?.message || '')) window.EWProPlanSync?.handlePlanError?.(err);
                } finally {
                    if (submitBtn) submitBtn.disabled = false;
                }
            });
        }

        const budgetVal = Number(fee || 0);
        document.getElementById('pro-br-apply-modal-title').textContent = `Apply to Campaign: ${title || 'Brand Campaign'}`;
        document.getElementById('pro-br-apply-id').value = id || '';
        document.getElementById('pro-br-apply-src').value = src || 'workflow';
        const quoteInput = document.getElementById('pro-br-apply-quote');
        quoteInput.value = budgetVal > 0 ? String(budgetVal) : '';
        document.getElementById('pro-br-apply-budget-hint').textContent = budgetVal > 0
            ? `Listed campaign budget: ₹${budgetVal.toLocaleString('en-IN')}. Submit as-is or enter a custom counter-quote.`
            : 'Enter your proposed fee in INR for this campaign.';
        document.getElementById('pro-br-apply-msg').value = 'Available for this brand campaign.';
        document.getElementById('pro-br-apply-portfolio').value = '';
        modal.hidden = false;
        modal.style.display = 'flex';
        quoteInput.focus();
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
            const key = `${String(c.title || '').toLowerCase()}::${c.brandName || ''}::${c.id || ''}`;
            seen.add(key);
            merged.push({ ...c, _source: 'discover' });
        });
        const wfSorted = (Array.isArray(workflowRows) ? [...workflowRows] : [])
            .sort((a, b) => Number(b.id || 0) - Number(a.id || 0));
        wfSorted.forEach((c) => {
            const key = `${String(c.title || '').toLowerCase()}::${c.brandName || ''}::${c.id || ''}`;
            if (seen.has(key)) return;
            seen.add(key);
            merged.push({
                ...c,
                budgetMin: Number(c.budgetPerTalent || 0),
                budgetMax: Number(c.budgetPerTalent || 0),
                alreadyApplied: Boolean(c.alreadyPitched),
                myApplicationStatus: c.alreadyPitched ? (c.pitchStatus || 'PITCHED') : '',
                _source: 'workflow'
            });
        });
        if (!merged.length) {
            box.innerHTML = '<p style="color:#57534e;">No open brand campaigns available right now.</p>';
            return;
        }
        box.style.gridTemplateColumns = 'repeat(auto-fit,minmax(310px,1fr))';
        box.style.gap = '16px';
        box.innerHTML = merged.map(c => renderBrandPosterCard(c)).join('');

        box.querySelectorAll('.pro-br-apply').forEach(btn => {
            btn.addEventListener('click', () => {
                openApplyCampaignModal({
                    id: btn.dataset.id,
                    src: btn.dataset.src,
                    fee: Number(btn.dataset.fee || 0),
                    title: btn.dataset.title || 'Brand Campaign'
                });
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
                    </div>
                </div>
                ${d.reviewComments ? `<div style="font-size:0.82rem;color:#fde68a;margin-top:0.3rem;">Review: ${esc(d.reviewComments)}</div>` : ''}
            </div>
        `).join('');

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
        const contracts = await api('/api/professional/campaigns/contracts').catch(() => []);
        syncBrandContractsToUnifiedStore(contracts);
        if (!box) return;

        box.innerHTML = `
            <div class="ew-panel" style="padding:12px 14px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;">
                <span>Campaign Contracts: <b>${contracts.length}</b></span>
                <div style="display:flex;gap:8px;flex-wrap:wrap;">
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-goto-view="brand-contracts">Review Brand Contracts &rarr;</button>
                    <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-goto-view="my-payments">View Brand Payments &rarr;</button>
                </div>
            </div>`;
    }

    async function loadShipments() {
        const box = document.getElementById('pro-br-shipments-list');
        if (!box) return;
        const rows = await api('/api/professional/shipments').catch(() => []);
        if (!rows.length) {
            box.innerHTML = '<p style="color:#6b4440;">No physical product shipments assigned yet.</p>';
            return;
        }
        box.innerHTML = rows.map(s => {
            const isDelivered = s.status === 'DELIVERED';
            const canReceive = !s.confirmedReceivedAt;
            const confirmed = Boolean(s.confirmedReceivedAt);
            const hasOpenComplaint = String(s.complaintStatus || '').toUpperCase() === 'OPEN';
            const accent = hasOpenComplaint ? '#dc2626' : (confirmed ? '#15803d' : (isDelivered ? '#d97706' : '#2563eb'));
            const pillBg = confirmed ? '#dcfce7' : (isDelivered ? '#fef3c7' : '#f9ebe0');
            const pillColor = confirmed ? '#166534' : (isDelivered ? '#92400e' : '#8b1a1a');
            const pillBorder = confirmed ? '#86efac' : (isDelivered ? '#fcd34d' : 'rgba(139,26,26,0.2)');
            return `<div class="ew-ship-card" style="border:1px solid rgba(139,26,26,0.18);border-top:3px solid ${accent};border-radius:14px;padding:14px 16px;margin-bottom:10px;background:#fffdf9;color:#4a2c2a;box-shadow:0 4px 14px rgba(139,26,26,0.06);">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                    <strong style="color:#8b1a1a;font-size:0.96rem;">📦 ${esc(s.productNameSku || 'Product Seeding Package')} (${esc(s.brandName || 'Brand')})</strong>
                    <div style="display:flex;gap:6px;align-items:center;flex-wrap:wrap;">
                        ${hasOpenComplaint ? '<span style="font-size:0.74rem;font-weight:700;padding:3px 9px;border-radius:999px;background:#fee2e2;color:#991b1b;border:1px solid #fecaca;">⚠ Complaint Open</span>' : ''}
                        <span style="font-size:0.75rem;font-weight:700;padding:3px 10px;border-radius:999px;background:${pillBg};color:${pillColor};border:1px solid ${pillBorder};">${esc(String(s.status || '').replace(/_/g, ' '))}</span>
                    </div>
                </div>
                <div style="font-size:0.84rem;color:#6b4440;margin-top:6px;">
                    Courier: <b style="color:#4a2c2a;">${esc(s.courierPartner || 'TBD')}</b> &bull; Tracking ID: <b style="color:#4a2c2a;">${esc(s.trackingId || 'Pending')}</b>
                    ${s.trackingUrl ? ` &bull; <a href="${esc(s.trackingUrl)}" target="_blank" rel="noopener" style="color:#b91c1c;font-weight:700;text-decoration:underline;">Track ↗</a>` : ''}
                </div>
                ${hasOpenComplaint ? `<div style="font-size:0.82rem;color:#991b1b;background:#fef2f2;border:1px solid #fecaca;border-radius:8px;padding:7px 10px;font-weight:600;margin-top:8px;">⚠ Complaint: ${esc(s.complaintReason || 'Issue reported')}</div>` : ''}
                ${confirmed
                    ? `<div style="font-size:0.82rem;color:#065f46;background:#ecfdf5;border:1px solid #a7f3d0;border-radius:8px;padding:7px 10px;font-weight:700;margin-top:8px;">▶ Confirmed Received · Content creation countdown started (Target: ${esc(String(s.countdownTargetAt || '').slice(0, 10))})</div>`
                    : (isDelivered
                        ? `<div style="font-size:0.82rem;color:#92400e;background:#fffbeb;border:1px solid #fcd34d;border-radius:8px;padding:7px 10px;font-weight:700;margin-top:8px;">Delivered! Confirm receipt to start your deliverable countdown.</div>`
                        : `<div style="font-size:0.82rem;color:#1e40af;background:#eff6ff;border:1px solid #bfdbfe;border-radius:8px;padding:7px 10px;font-weight:700;margin-top:8px;">⏸ Deliverable deadline paused while package is in transit.</div>`)}
                <div style="margin-top:10px;display:flex;gap:8px;align-items:center;flex-wrap:wrap;justify-content:flex-end;">
                    ${canReceive ? `<button type="button" class="btn-sm btn-primary pro-ship-confirm" data-id="${s.id}">✓ Receive</button>` : ''}
                    <button type="button" class="btn-sm btn-secondary pro-ship-complaint" data-id="${s.id}" data-brand-id="${esc(s.brandId || '')}" data-brand-name="${esc(s.brandName || 'Brand')}" data-sku="${esc(s.productNameSku || 'Product Package')}" style="background:#fffdf9;border:1px solid rgba(185,28,28,0.38);color:#b91c1c;border-radius:8px;font-weight:700;">⚠ Complaint</button>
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

    function parseJsonSafe(raw) {
        if (!raw) return {};
        if (typeof raw === 'object') return raw;
        try { return JSON.parse(String(raw)) || {}; } catch (_) { return {}; }
    }

    async function loadAcceptedCategoryDeals() {
        const box = document.getElementById('pro-br-accepted-deals-list');
        if (!box) return;
        const [invRes, ctrRes, shipRes] = await Promise.all([
            api('/api/professional/brand-invitations').catch(() => []),
            api('/api/professional/brand-contracts').catch(() => []),
            api('/api/professional/shipments').catch(() => [])
        ]);
        const accepted = (Array.isArray(invRes) ? invRes : []).filter((i) => {
            const st = String(i.status || '').toUpperCase();
            return st === 'ACCEPTED' || st === 'HIRED_IN_ESCROW' || st === 'COMPLETED';
        });
        if (!accepted.length) {
            box.innerHTML = '<p style="color:#64748b;margin:0;">No accepted category collaborations yet. Accept a brand invitation in Brand &amp; Event Invites to start delivering.</p>';
            return;
        }
        const contracts = Array.isArray(ctrRes) ? ctrRes : [];
        const shipments = Array.isArray(shipRes) ? shipRes : [];
        const catNames = {
            PRODUCT_LAUNCH: 'Product Launch',
            PRODUCT_REVIEW: 'Product Review / Unboxing',
            EVENT_APPEARANCE: 'Event Appearance',
            BRAND_COMMERCIAL: 'Brand Commercial / Ad Shoot',
            GIVEAWAY_FESTIVE: 'Giveaway / Festive Campaign',
            BRAND_AMBASSADORSHIP: 'Brand Ambassadorship'
        };

        box.innerHTML = accepted.map((item) => {
            const cat = String(item.collaborationCategory || '').toUpperCase();
            const pay = String(item.paymentStructure || 'ESCROW_MILESTONE').toUpperCase();
            const status = String(item.status || 'ACCEPTED').toUpperCase();
            const details = parseJsonSafe(item.categoryDetailsJson);
            const wf = parseJsonSafe(item.workflowStateJson);
            const isBarter = pay === 'PRODUCT_BARTER';
            const budget = isBarter ? 0 : Number(item.negotiatedPrice || item.budgetPerTalent || 0);
            const wfMonths = Array.isArray(wf.months) ? wf.months : [];
            const paidMonthsCount = wfMonths.filter((m) => m && m.payoutReleased).length;
            const allMonthsPaid = wfMonths.length > 0 && paidMonthsCount === wfMonths.length;
            const escrowStatus = (isBarter || budget <= 0) ? 'BARTER_DEAL' : ((status === 'COMPLETED' || wf.payoutReleased || allMonthsPaid) ? 'RELEASED' : (paidMonthsCount > 0 ? 'PARTIALLY_PAID' : ((status === 'HIRED_IN_ESCROW' || wf.paymentStatus === 'ESCROW_FUNDED') ? 'ESCROW_FUNDED' : 'PENDING_MILESTONE')));
            const escrowLabel = escrowStatus === 'BARTER_DEAL' ? 'Payment: BARTER_DEAL' : (escrowStatus === 'RELEASED' ? 'Payment: PAID / RELEASED' : (escrowStatus === 'PARTIALLY_PAID' ? `Payment: ${paidMonthsCount}/${wfMonths.length} MONTHS PAID` : (escrowStatus === 'ESCROW_FUNDED' ? 'Payment: ESCROW_FUNDED' : 'Payment: PENDING_MILESTONE')));
            const escrowCss = escrowStatus === 'BARTER_DEAL' ? 'background:#e0e7ff;color:#3730a3;' : ((escrowStatus === 'RELEASED' || escrowStatus === 'PARTIALLY_PAID') ? 'background:#16a34a;color:#ffffff;' : (escrowStatus === 'ESCROW_FUNDED' ? 'background:#2563eb;color:#ffffff;' : 'background:#fef3c7;color:#92400e;'));

            const matchedContract = contracts.find((c) => item.contractId ? String(c.id) === String(item.contractId) : String(c.title || '').includes(item.campaignTitle || ''));
            const matchedShipment = shipments.find((s) => String(s.invitationId) === String(item.id) || String(s.hireRequestId) === String(item.id)) || shipments.find((s) => String(s.brandId) === String(item.brandId));

            const blocks = [];

            const hideSeeding = cat === 'EVENT_APPEARANCE' || cat === 'BRAND_COMMERCIAL';
            const greenBadge = 'background:#16a34a;color:#ffffff;';

            // 1. Contract E-Sign Block
            if (item.contractRequired || item.requireContract || item.contractId || matchedContract) {
                const cId = matchedContract ? matchedContract.id : item.contractId;
                const cSigned = wf.contractStatus === 'SIGNED' || Boolean(wf.contractSigned) || Boolean(matchedContract && (matchedContract.professionalSignedAt || ['SIGNED', 'PROFESSIONAL_SIGNED', 'COUNTERSIGNED', 'ACTIVE', 'COMPLETED'].includes(String(matchedContract.status || '').toUpperCase())));
                const cStatus = cSigned ? 'SIGNED' : ((wf.contractStatus === 'PENDING_SIGNATURE' || matchedContract) ? 'PENDING_SIGNATURE' : 'AWAITING_BRAND_CONTRACT');
                blocks.push(`
                    <div style="padding:10px 12px;border-radius:10px;background:#f8fafc;border:1px solid #cbd5e1;">
                        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                            <strong>📜 Digital Agreement</strong>
                            <span class="ew-badge" style="${cStatus === 'SIGNED' ? greenBadge : 'background:#fef3c7;color:#92400e;'}">${esc(cStatus)}</span>
                        </div>
                        <div style="font-size:0.83rem;color:#475569;margin-top:6px;">
                            ${item.deliverables ? `<div><strong>Deliverables:</strong> ${esc(item.deliverables)}</div>` : ''}
                            ${details.usageRights ? `<div><strong>Usage Rights:</strong> ${esc(details.usageRights)}</div>` : ''}
                            ${details.tenureMonths ? `<div><strong>Tenure:</strong> ${esc(details.tenureMonths)} Months · <strong>Exclusivity:</strong> ${esc(details.exclusivityMode || 'Standard')}</div>` : ''}
                        </div>
                        ${cStatus === 'AWAITING_BRAND_CONTRACT'
                            ? `<div style="margin-top:8px;padding:8px 10px;border-radius:8px;background:#fffbeb;border:1px solid #fde68a;color:#92400e;font-size:0.82rem;">The brand is preparing your formal contract. You will be able to review and e-sign it once shared.</div>`
                            : (cStatus === 'PENDING_SIGNATURE'
                                ? `<div style="margin-top:8px;">
                                    <button type="button" class="btn-sm btn-primary" data-goto-view="brand-contracts" data-cat-review-contract="${esc(cId || '')}" data-cat-invite-title="${esc(item.campaignTitle || '')}">📜 Review &amp; Sign Contract</button>
                                </div>`
                                : `<div style="margin-top:8px;color:#16a34a;font-size:0.82rem;font-weight:700;">✓ Signed${wf.contractSignedAt ? ' on ' + esc(String(wf.contractSignedAt).slice(0, 10)) : ''}</div>`)}
                    </div>
                `);
            }

            // 2. Product Seeding Tracker (removed)
            if (false) {
                const shStatus = matchedShipment ? String(matchedShipment.status || 'PENDING_DISPATCH').toUpperCase() : 'PENDING_DISPATCH';
                const isDelivered = shStatus === 'DELIVERED' || shStatus === 'RECEIVED';
                blocks.push(`
                    <div style="padding:10px 12px;border-radius:10px;background:#eff6ff;border:1px solid #bfdbfe;">
                        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                            <strong>📦 Product Seeding Tracker</strong>
                            <span class="ew-badge" style="${isDelivered ? greenBadge : 'background:#fef3c7;color:#92400e;'}">${esc(shStatus)}</span>
                        </div>
                        <div style="font-size:0.83rem;color:#1e3a8a;margin-top:6px;">
                            ${details.productName || details.productNameVariant ? `<div><strong>Product:</strong> ${esc(details.productName || details.productNameVariant)}</div>` : ''}
                            <div><strong>Courier:</strong> ${esc(matchedShipment?.courierPartner || matchedShipment?.courierName || 'Awaiting Brand Dispatch')} &bull; <strong>Tracking #:</strong> ${esc(matchedShipment?.trackingId || matchedShipment?.trackingNumber || 'Pending')}</div>
                        </div>
                        ${(matchedShipment && !isDelivered) ? `<div style="margin-top:8px;"><button type="button" class="btn-sm btn-primary" data-cat-confirm-ship="${matchedShipment.id}">✓ Confirm Delivery Received</button></div>` : ''}
                    </div>
                `);
            }

            // 3. Event Call-Sheet Card
            if (cat === 'EVENT_APPEARANCE') {
                const checkedIn = Boolean(wf.creatorCheckedIn || wf.attendanceCheckedIn);
                blocks.push(`
                    <div style="padding:10px 12px;border-radius:10px;background:#fef2f2;border:1px solid #fecaca;">
                        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                            <strong>🎤 Event Call-Sheet</strong>
                            <span class="ew-badge ${checkedIn ? 'accepted' : 'pending'}">${checkedIn ? 'CHECKED IN ✓' : 'UPCOMING'}</span>
                        </div>
                        <div style="font-size:0.83rem;color:#7f1d1d;margin-top:6px;">
                            ${details.eventDate ? `<div><strong>Date:</strong> ${esc(details.eventDate)}</div>` : ''}
                            ${details.venueAddress ? `<div><strong>Venue Address:</strong> ${esc(details.venueAddress)}</div>` : ''}
                            ${details.callTimeDressCode ? `<div><strong>Call Time &amp; Dress Code:</strong> ${esc(details.callTimeDressCode)}</div>` : ''}
                            ${wf.venuePassUrl ? `<div><strong>Venue Pass:</strong> ${esc(wf.venuePassUrl)}</div>` : ''}
                            ${wf.locationPinUrl ? `<div><a href="${esc(wf.locationPinUrl)}" target="_blank" rel="noopener noreferrer" style="color:#be123c;font-weight:700;">📍 Open Venue Maps Pin</a></div>` : ''}
                        </div>
                        ${!checkedIn ? `<div style="margin-top:8px;"><button type="button" class="btn-sm btn-primary" data-cat-event-checkin="${item.id}">✓ Event Check-In</button></div>` : ''}
                    </div>
                `);
            }

            // 4. Promo Code Box
            if (cat === 'GIVEAWAY_FESTIVE') {
                const code = details.promoCode || 'PROMO';
                blocks.push(`
                    <div style="padding:10px 12px;border-radius:10px;background:#fdf4ff;border:1px solid #f5d0fe;display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                        <div>
                            <strong>🎁 Assigned Promo / Coupon Code:</strong>
                            <code style="margin-left:6px;padding:3px 8px;border-radius:6px;background:#fff;border:1px solid #e9d5ff;font-weight:800;">${esc(code)}</code>
                            ${details.campaignEndDate ? `<span style="margin-left:8px;font-size:0.82rem;color:#6b21a8;">Ends ${esc(details.campaignEndDate)}</span>` : ''}
                        </div>
                        <button type="button" class="btn-sm btn-secondary" data-cat-copy-code="${esc(code)}">📋 Copy Code</button>
                    </div>
                `);
            }

            // 5. Monthly Milestone Tabs (Brand Ambassadorship)
            if (cat === 'BRAND_AMBASSADORSHIP') {
                const tenure = Math.max(1, Number(details.tenureMonths || 3));
                const monthlyAmt = Math.max(0, Number(details.monthlyRetainer || Math.round(budget / tenure)));
                const months = Array.isArray(wf.months) && wf.months.length ? wf.months : Array.from({ length: tenure }, (_, idx) => ({
                    month: idx + 1, label: 'Month ' + (idx + 1), deliverables: item.deliverables || '2 Reels + 4 Stories', amount: monthlyAmt, escrowFunded: false, payoutReleased: false, draftUrl: '', livePostUrl: ''
                }));
                blocks.push(`
                    <div style="padding:10px 12px;border-radius:10px;background:#f5f3ff;border:1px solid #ddd6fe;" data-amb-wrap="${item.id}">
                        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:8px;">
                            <strong>👑 Monthly Milestone Tracker (${tenure} Months)</strong>
                            <span class="module-tag">₹${monthlyAmt.toLocaleString('en-IN')}/mo</span>
                        </div>
                        <div style="display:flex;gap:6px;flex-wrap:wrap;margin-bottom:8px;">
                            ${months.map((m, idx) => `<button type="button" class="ew-chip ${idx === 0 ? 'active' : ''}" data-amb-tab="${item.id}:${idx}">${esc(m.label || ('Month ' + (idx + 1)))}</button>`).join('')}
                        </div>
                        ${months.map((m, idx) => {
                            const mEscrow = m.payoutReleased ? 'PAID / RELEASED' : (m.escrowFunded ? 'ESCROW_FUNDED' : 'PENDING_MILESTONE');
                            const mCss = m.payoutReleased ? 'background:#16a34a;color:#ffffff;' : (m.escrowFunded ? 'background:#2563eb;color:#ffffff;' : 'background:#fef3c7;color:#92400e;');
                            return `<div data-amb-pane="${item.id}:${idx}" style="display:${idx === 0 ? 'grid' : 'none'};gap:6px;padding:8px 10px;border-radius:8px;background:#fff;border:1px solid #e2e8f0;">
                                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;font-size:0.84rem;">
                                    <span><strong>${esc(m.label || ('Month ' + (idx + 1)))}:</strong> ${esc(m.deliverables || '')}</span>
                                    <span class="ew-badge" style="${mCss}">${mEscrow}</span>
                                </div>
                                <div style="display:grid;grid-template-columns:1fr 1fr auto;gap:6px;align-items:center;">
                                    <input type="url" data-amb-draft="${item.id}:${idx}" value="${esc(m.draftUrl || '')}" placeholder="Month ${idx + 1} Draft Link (https://...)" style="padding:6px 8px;border:1px solid #cbd5e1;border-radius:6px;font-size:0.82rem;">
                                    <input type="url" data-amb-live="${item.id}:${idx}" value="${esc(m.livePostUrl || '')}" placeholder="Month ${idx + 1} Live Post URL" style="padding:6px 8px;border:1px solid #cbd5e1;border-radius:6px;font-size:0.82rem;">
                                    <button type="button" class="btn-sm btn-primary" data-amb-save="${item.id}:${idx}">Save Month ${idx + 1}</button>
                                </div>
                            </div>`;
                        }).join('')}
                    </div>
                `);
            }

            // 6. Universal Submission & Payout Tracker
            const rawDraftStatus = String(wf.draftStatus || (item.draftUrl ? 'SUBMITTED' : 'NONE')).toUpperCase();
            const draftStatus = rawDraftStatus === 'DRAFT_SUBMITTED' ? 'SUBMITTED' : rawDraftStatus;
            const isDraftSubmitted = draftStatus === 'SUBMITTED';
            const isChangesRequested = draftStatus === 'CHANGES_REQUESTED';
            const isDraftApproved = draftStatus === 'APPROVED';
            const draftBadgeLabel = isDraftApproved
                ? 'APPROVED'
                : (isChangesRequested ? 'CHANGES REQUESTED' : (isDraftSubmitted ? 'DRAFT SUBMITTED' : 'NOT SUBMITTED'));
            const draftBadgeCss = isDraftApproved
                ? 'background:#16a34a;color:#ffffff;'
                : (isChangesRequested ? 'background:#dc2626;color:#ffffff;' : (isDraftSubmitted ? 'background:#f59e0b;color:#111827;' : 'background:#e2e8f0;color:#334155;'));
            const draftBtnText = isChangesRequested ? 'Update Draft' : 'Submit Draft';
            blocks.push(`
                <div style="padding:10px 12px;border-radius:10px;background:#ecfdf5;border:1px solid #a7f3d0;display:grid;gap:8px;">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                        <strong>🎬 Submission &amp; Payout Tracker</strong>
                        <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                            <span class="ew-badge" style="${draftBadgeCss}">${esc(draftBadgeLabel)}</span>
                            <span class="ew-badge" style="${escrowCss}">${esc(escrowLabel)}</span>
                        </div>
                    </div>
                    ${(isChangesRequested && (wf.brandRevisionNote || wf.draftFeedback)) ? `<div style="padding:8px 10px;border-radius:8px;background:#fee2e2;color:#991b1b;font-size:0.84rem;font-weight:600;">⚠ Brand Revision Feedback: ${esc(wf.brandRevisionNote || wf.draftFeedback)}</div>` : ''}
                    ${isDraftApproved ? `
                        <div style="padding:7px 10px;border-radius:8px;background:#dcfce7;color:#166534;font-size:0.84rem;font-weight:600;">✓ Approved! Submit your external link and upload your final deliverable below.</div>
                        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                            <span style="font-size:0.82rem;font-weight:700;color:#065f46;">1. External Link</span>
                            ${wf.livePostUrl ? `<span class="ew-badge" style="background:#16a34a;color:#ffffff;">✓ External Link Submitted</span>` : ''}
                        </div>
                        <div style="display:grid;grid-template-columns:1fr auto;gap:8px;align-items:center;">
                            <input type="url" data-cat-live="${item.id}" value="${esc(wf.livePostUrl || '')}" placeholder="External Link (https://...)" style="padding:7px 9px;border:1px solid #cbd5e1;border-radius:8px;font-size:0.84rem;">
                            <button type="button" class="btn-sm btn-primary" data-cat-submit-work="${item.id}">${wf.livePostUrl ? 'Update External Link' : 'Submit External Link'}</button>
                        </div>
                        <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
                            <label style="font-size:0.82rem;font-weight:700;color:#065f46;">Upload Final File:</label>
                            <input type="file" accept="video/*,image/*" data-cat-final-upload="${item.id}" style="font-size:0.82rem;">
                            ${wf.finalVideoUrl ? `<a href="${esc(wf.finalVideoUrl)}" target="_blank" rel="noopener noreferrer" style="font-size:0.82rem;font-weight:700;color:#047857;">View Uploaded File ↗</a>` : ''}
                        </div>
                    ` : (isDraftSubmitted ? `
                        <div data-cat-ro="${item.id}" style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;padding:6px 8px;border-radius:8px;background:#fff;border:1px solid #cbd5e1;">
                            <span style="font-size:0.84rem;word-break:break-all;"><b>Draft:</b> ${item.draftUrl ? `<a href="${esc(item.draftUrl)}" target="_blank" rel="noopener noreferrer">${esc(item.draftUrl)} ↗</a>` : 'Submitted'}</span>
                            <div style="display:flex;gap:6px;align-items:center;">
                                <span class="ew-badge" style="background:#dcfce7;color:#166534;">✓ Submitted</span>
                                <button type="button" class="btn-sm btn-secondary" data-cat-edit-draft="${item.id}">Edit</button>
                            </div>
                        </div>
                        <div data-cat-edit-wrap="${item.id}" style="display:none;grid-template-columns:1fr auto auto;gap:8px;align-items:center;">
                            <input type="url" data-cat-draft="${item.id}" value="${esc(item.draftUrl || '')}" placeholder="Draft Link Submission (https://...)" style="padding:7px 9px;border:1px solid #cbd5e1;border-radius:8px;font-size:0.84rem;">
                            <button type="button" class="btn-sm btn-primary" data-cat-submit-work="${item.id}">Submit Draft</button>
                            <button type="button" class="btn-sm btn-secondary" data-cat-cancel-edit="${item.id}">Cancel</button>
                        </div>
                    ` : `
                        <div style="display:grid;grid-template-columns:1fr auto;gap:8px;align-items:center;">
                            <input type="url" data-cat-draft="${item.id}" value="${esc(item.draftUrl || '')}" placeholder="Draft Link Submission (https://...)" style="padding:7px 9px;border:1px solid #cbd5e1;border-radius:8px;font-size:0.84rem;">
                            <button type="button" class="btn-sm btn-primary" data-cat-submit-work="${item.id}">${draftBtnText}</button>
                        </div>
                    `)}
                </div>
            `);

            return `
                <article class="panel-card" style="padding:14px;border:1px solid #e2e8f0;border-radius:14px;margin-bottom:12px;display:grid;gap:10px;background:#fff;">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
                        <div>
                            <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;margin-bottom:4px;">
                                <span class="module-tag">🏷 ${esc(catNames[cat] || 'Brand Collaboration')}</span>
                                <span class="module-tag" style="background:#fef3c7;color:#92400e;">${isBarter ? 'Barter (₹0)' : '₹' + budget.toLocaleString('en-IN')}</span>
                            </div>
                            <h4 style="margin:0;">${esc(item.campaignTitle)} — ${esc(item.brandName)}</h4>
                        </div>
                        <div style="display:flex;align-items:center;gap:8px;">
                            <button type="button" class="btn-sm btn-secondary" onclick="window.openDeliverablesModal && window.openDeliverablesModal(${item.id})">Open Modal</button>
                            <span class="ew-badge ${status === 'COMPLETED' ? 'accepted' : 'pending'}">${esc(status)}</span>
                        </div>
                    </div>
                    ${blocks.join('')}
                </article>
            `;
        }).join('');

        const byId = new Map(accepted.map((x) => [String(x.id), x]));

        box.querySelectorAll('[data-cat-review-contract]').forEach((btn) => btn.addEventListener('click', async () => {
            const cId = btn.dataset.catReviewContract || '';
            const title = btn.dataset.catInviteTitle || '';
            if (typeof window.__ewSwitchProView === 'function') {
                window.__ewSwitchProView('brand-contracts');
            } else {
                document.querySelector('.ew-nav-item[data-view="brand-contracts"]')?.click();
            }
            if (window.ewProBrandContracts?.open) {
                await window.ewProBrandContracts.open(cId, title);
            } else {
                await window.ewProBrandContracts?.load?.();
            }
        }));

        box.querySelectorAll('[data-cat-confirm-ship]').forEach((btn) => btn.addEventListener('click', async () => {
            btn.disabled = true;
            try {
                await api(`/api/professional/shipments/${btn.dataset.catConfirmShip}/confirm-received`, { method: 'POST', body: '{}' });
                showMsg('Delivery confirmed!');
                await loadAcceptedCategoryDeals();
                await loadShipments();
            } catch (err) { showMsg(err.message, true); btn.disabled = false; }
        }));

        box.querySelectorAll('[data-cat-event-checkin]').forEach((btn) => btn.addEventListener('click', async () => {
            const item = byId.get(String(btn.dataset.catEventCheckin));
            if (!item) return;
            btn.disabled = true;
            const wf = parseJsonSafe(item.workflowStateJson);
            wf.creatorCheckedIn = true;
            wf.creatorCheckedInAt = new Date().toISOString();
            try {
                await api(`/api/professional/brand-invitations/${item.id}/workflow`, {
                    method: 'PATCH', body: JSON.stringify({ workflowStateJson: JSON.stringify(wf) })
                });
                showMsg('Event Check-In confirmed!');
                await loadAcceptedCategoryDeals();
            } catch (err) { showMsg(err.message, true); btn.disabled = false; }
        }));

        box.querySelectorAll('[data-cat-copy-code]').forEach((btn) => btn.addEventListener('click', async () => {
            const code = btn.dataset.catCopyCode || '';
            try { await navigator.clipboard.writeText(code); } catch (_) {}
            showMsg('Copied promo code: ' + code);
        }));

        box.querySelectorAll('[data-amb-tab]').forEach((btn) => btn.addEventListener('click', () => {
            const [itemId, idx] = String(btn.dataset.ambTab).split(':');
            const wrap = box.querySelector(`[data-amb-wrap="${itemId}"]`);
            if (!wrap) return;
            wrap.querySelectorAll('[data-amb-tab]').forEach((b) => b.classList.toggle('active', b === btn));
            wrap.querySelectorAll('[data-amb-pane]').forEach((p) => {
                p.style.display = p.dataset.ambPane === `${itemId}:${idx}` ? 'grid' : 'none';
            });
        }));

        box.querySelectorAll('[data-amb-save]').forEach((btn) => btn.addEventListener('click', async () => {
            const [itemId, idxStr] = String(btn.dataset.ambSave).split(':');
            const idx = Number(idxStr);
            const item = byId.get(itemId);
            if (!item) return;
            btn.disabled = true;
            const details = parseJsonSafe(item.categoryDetailsJson);
            const wf = parseJsonSafe(item.workflowStateJson);
            const tenure = Math.max(1, Number(details.tenureMonths || 3));
            const monthlyAmt = Math.max(0, Number(details.monthlyRetainer || 0));
            if (!Array.isArray(wf.months) || !wf.months.length) {
                wf.months = Array.from({ length: tenure }, (_, i) => ({ month: i + 1, label: 'Month ' + (i + 1), deliverables: item.deliverables || '', amount: monthlyAmt, escrowFunded: false, payoutReleased: false }));
            }
            const draftVal = box.querySelector(`[data-amb-draft="${itemId}:${idx}"]`)?.value?.trim() || '';
            const liveVal = box.querySelector(`[data-amb-live="${itemId}:${idx}"]`)?.value?.trim() || '';
            wf.months[idx].draftUrl = draftVal;
            wf.months[idx].livePostUrl = liveVal;
            try {
                await api(`/api/professional/brand-invitations/${item.id}/workflow`, {
                    method: 'PATCH', body: JSON.stringify({ draftUrl: draftVal || item.draftUrl || '', workflowStateJson: JSON.stringify(wf) })
                });
                showMsg(`Month ${idx + 1} deliverables saved!`);
                await loadAcceptedCategoryDeals();
            } catch (err) { showMsg(err.message, true); btn.disabled = false; }
        }));

        box.querySelectorAll('[data-cat-edit-draft]').forEach((btn) => btn.addEventListener('click', () => {
            const id = btn.dataset.catEditDraft;
            const ro = box.querySelector(`[data-cat-ro="${id}"]`);
            const ew = box.querySelector(`[data-cat-edit-wrap="${id}"]`);
            if (ro) ro.style.display = 'none';
            if (ew) ew.style.display = 'grid';
        }));
        box.querySelectorAll('[data-cat-cancel-edit]').forEach((btn) => btn.addEventListener('click', () => {
            const id = btn.dataset.catCancelEdit;
            const ro = box.querySelector(`[data-cat-ro="${id}"]`);
            const ew = box.querySelector(`[data-cat-edit-wrap="${id}"]`);
            if (ro) ro.style.display = 'flex';
            if (ew) ew.style.display = 'none';
        }));

        box.querySelectorAll('[data-cat-submit-work]').forEach((btn) => btn.addEventListener('click', async () => {
            const item = byId.get(String(btn.dataset.catSubmitWork));
            if (!item) return;
            const wf = parseJsonSafe(item.workflowStateJson);
            const curStatus = String(wf.draftStatus || (item.draftUrl ? 'SUBMITTED' : 'NONE')).toUpperCase();
            const isApproved = curStatus === 'APPROVED';
            const draftUrl = box.querySelector(`[data-cat-draft="${item.id}"]`)?.value?.trim() || '';
            const livePostUrl = box.querySelector(`[data-cat-live="${item.id}"]`)?.value?.trim() || '';
            if (!isApproved && !draftUrl) {
                showMsg('Please paste a draft link first.', true);
                return;
            }
            if (isApproved && !livePostUrl) {
                showMsg('Please paste your external link first.', true);
                return;
            }
            btn.disabled = true;
            if (!isApproved && draftUrl) wf.draftStatus = 'SUBMITTED';
            if (livePostUrl) wf.livePostUrl = livePostUrl;
            try {
                const payload = isApproved
                    ? { workflowStateJson: JSON.stringify(wf) }
                    : { draftUrl, workflowStateJson: JSON.stringify(wf) };
                await api(`/api/professional/brand-invitations/${item.id}/workflow`, {
                    method: 'PATCH', body: JSON.stringify(payload)
                });
                showMsg(isApproved ? 'External link submitted!' : 'Draft submitted for brand review!');
                await loadAcceptedCategoryDeals();
            } catch (err) { showMsg(err.message, true); btn.disabled = false; }
        }));

        box.querySelectorAll('[data-cat-final-upload]').forEach((inp) => inp.addEventListener('change', async () => {
            const item = byId.get(String(inp.dataset.catFinalUpload));
            const file = inp.files?.[0];
            if (!item || !file) return;
            const fd = new FormData();
            fd.append('file', file);
            fd.append('kind', 'final');
            try {
                const res = await fetch(`/api/professional/brand-invitations/${item.id}/upload-draft`, {
                    method: 'POST', credentials: 'same-origin', body: fd
                });
                if (!res.ok) throw new Error('Upload failed');
                showMsg('Final deliverable uploaded!');
                await loadAcceptedCategoryDeals();
            } catch (err) { showMsg(err.message || 'Could not upload final deliverable.', true); }
        }));
    }

    async function loadAll() {
        try {
            renderShell();
            bindBrandChatEvents();
            bindSquadGroupEvents();
            await Promise.all([loadDirectHireSection(), loadSummary(), loadCampaigns(), loadInvitations(), loadDeliverables(), loadContractsAndPayments(), loadBrandChatThreads(), loadSquadGroups()]);
        } catch (err) {
            console.warn('Phase 7 pro brands bridge:', err.message);
        }
    }

    window.__ewReloadBrandContracts = loadContractsAndPayments;
    window.__ewReloadBrandBridgeShipments = loadShipments;
    window.__ewReloadProBrandsBridge = loadAll;

    function initProBrandsBridge() {
        renderShell();
        setTimeout(loadAll, 600);
    }
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', initProBrandsBridge);
    } else {
        initProBrandsBridge();
    }
})();
