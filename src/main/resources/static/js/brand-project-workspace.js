(() => {
    'use strict';

    const DELIV_STATUSES = [
        'Not Started', 'In Progress', 'Submitted', 'Under Review',
        'Changes Requested', 'Approved', 'Completed'
    ];

    const esc = (v) => String(v == null ? '' : v).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#39;');
    const inr = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');

    const state = {
        req: null,
        talent: null,
        campaign: null,
        tab: 'overview',
        wf: {},
        catDetails: {}
    };

    function api(path, opts = {}) {
        const brandId = window.ewBrandPortal?.getBrandId ? window.ewBrandPortal.getBrandId() : (typeof window.brandId !== 'undefined' ? window.brandId : 1);
        const jwt = sessionStorage.getItem('ew_brand_jwt');
        return fetch(`/api/v1/brand/${brandId}${path}`, {
            credentials: 'same-origin',
            ...opts,
            headers: {
                'Content-Type': 'application/json',
                ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}),
                ...(opts.headers || {})
            }
        }).then(async r => {
            const text = await r.text();
            let data = null;
            try { data = text ? JSON.parse(text) : null; } catch (_) { data = text; }
            if (!r.ok) throw new Error((data && (data.detail || data.message || data.error)) || `Request failed (${r.status})`);
            return data;
        });
    }

    function injectStyles() {
        if (document.getElementById('ewpw-styles')) return;
        const s = document.createElement('style');
        s.id = 'ewpw-styles';
        s.textContent = `
            .ewpw-overlay{position:fixed;inset:0;z-index:99993;background:rgba(15,23,42,.6);display:flex;align-items:center;justify-content:center;padding:14px}
            .ewpw-box{width:min(100%,940px);max-height:93vh;display:flex;flex-direction:column;background:#fff;border-radius:18px;overflow:hidden;box-shadow:0 24px 64px rgba(15,23,42,.34)}
            .ewpw-hdr{padding:16px 22px;background:#faf7f2;border-bottom:1px solid #e7e2da;display:flex;justify-content:space-between;align-items:center;gap:12px}
            .ewpw-tabs{display:flex;gap:6px;flex-wrap:wrap;padding:10px 22px;border-bottom:1px solid #ece6de;background:#fff}
            .ewpw-tab{padding:7px 14px;border-radius:999px;border:1px solid #e2e8f0;background:#f8fafc;color:#475569;font-size:12.5px;font-weight:700;cursor:pointer}
            .ewpw-tab.is-active{background:#be123c;border-color:#be123c;color:#fff}
            .ewpw-body{overflow-y:auto;padding:18px 22px;flex:1;display:grid;gap:14px;align-content:start}
            .ewpw-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:10px}
            .ewpw-stat{padding:12px;border-radius:12px;background:#faf8f5;border:1px solid #ece6de}
            .ewpw-stat .lbl{font-size:11px;font-weight:700;color:#64748b;text-transform:uppercase;letter-spacing:.05em}
            .ewpw-stat .val{font-size:16px;font-weight:900;color:#0f172a;margin-top:3px}
            .ewpw-card{border:1px solid #e2e8f0;border-radius:12px;padding:12px 14px;background:#fff;display:grid;gap:8px}
            .ewpw-progress{height:8px;border-radius:999px;background:#e2e8f0;overflow:hidden}
            .ewpw-progress > div{height:100%;background:linear-gradient(90deg,#be123c,#f97316);transition:width .25s ease}
            .ewpw-badge{padding:3px 9px;border-radius:999px;font-size:11px;font-weight:800;background:#f1f5f9;color:#334155}
            .ewpw-badge-Approved,.ewpw-badge-Completed{background:#dcfce7;color:#166534}
            .ewpw-badge-Changes{background:#fee2e2;color:#b91c1c}
            .ewpw-badge-Submitted,.ewpw-badge-Under{background:#dbeafe;color:#1e40af}
            .ewpw-chat{max-height:280px;overflow-y:auto;border:1px solid #e2e8f0;border-radius:12px;padding:12px;background:#faf8f5;display:flex;flex-direction:column;gap:8px}
            .ewpw-msg{max-width:78%;padding:8px 12px;border-radius:12px;font-size:13px;background:#fff;border:1px solid #e2e8f0}
            .ewpw-msg.is-brand{align-self:flex-end;background:#fff1f2;border-color:#fecdd3}
        `;
        document.head.appendChild(s);
    }

    function ensureModal() {
        let ov = document.getElementById('ewpw-overlay');
        if (ov) return ov;
        injectStyles();
        ov = document.createElement('div');
        ov.id = 'ewpw-overlay';
        ov.className = 'ewpw-overlay';
        ov.hidden = true;
        ov.innerHTML = `
            <div class="ewpw-box">
                <div class="ewpw-hdr">
                    <div>
                        <div style="font-size:11px;font-weight:800;letter-spacing:.07em;color:#be123c;text-transform:uppercase">Active Project Workspace</div>
                        <h2 id="ewpw-title" style="margin:2px 0;font-size:19px">Project</h2>
                        <div id="ewpw-sub" class="muted" style="font-size:12.5px"></div>
                    </div>
                    <button type="button" class="button secondary" id="ewpw-close-btn" style="padding:5px 11px">✕</button>
                </div>
                <div class="ewpw-tabs" id="ewpw-tabs">
                    ${[['overview', 'Overview'], ['deliverables', 'Deliverables'], ['schedule', 'Schedule'], ['messages', 'Messages'], ['agreements', 'Agreements'], ['payments', 'Payments']]
                        .map(([k, l]) => `<button type="button" class="ewpw-tab${k === 'overview' ? ' is-active' : ''}" data-ewpw-tab="${k}">${l}</button>`).join('')}
                </div>
                <div class="ewpw-body" id="ewpw-body"></div>
            </div>`;
        document.body.appendChild(ov);
        document.getElementById('ewpw-close-btn').onclick = () => { ov.hidden = true; };
        ov.querySelectorAll('[data-ewpw-tab]').forEach(btn => {
            btn.onclick = () => {
                state.tab = btn.dataset.ewpwTab;
                ov.querySelectorAll('[data-ewpw-tab]').forEach(b => b.classList.toggle('is-active', b === btn));
                renderTab();
            };
        });
        return ov;
    }

    function getAgreedBudget() {
        const r = state.req;
        if (!r) return 0;
        if (String(r.paymentStructure || '').toUpperCase() === 'PRODUCT_BARTER') return 0;
        if (Number(r.negotiatedPrice || 0) > 0) return Number(r.negotiatedPrice);
        return Number(r.budget || 0);
    }

    function getDeliverableItems() {
        if (Array.isArray(state.wf.deliverableItems) && state.wf.deliverableItems.length) {
            return state.wf.deliverableItems;
        }
        if (Array.isArray(state.catDetails.deliverableItems) && state.catDetails.deliverableItems.length) {
            state.wf.deliverableItems = state.catDetails.deliverableItems.map(d => ({
                title: `${Number(d.quantity || 1)} ${d.platform || ''} ${d.contentType || ''}`.trim(),
                platform: d.platform || '',
                deadline: d.deadline || '',
                guidelines: d.guidelines || '',
                status: 'Not Started',
                submissionUrl: '',
                feedback: ''
            }));
            return state.wf.deliverableItems;
        }
        const raw = state.req?.deliverables || 'Campaign Deliverable';
        state.wf.deliverableItems = raw.split(/[,;\n]+/).map(s => s.trim()).filter(Boolean).map(t => ({
            title: t, platform: '', deadline: '', guidelines: '', status: 'Not Started', submissionUrl: '', feedback: ''
        }));
        return state.wf.deliverableItems;
    }

    async function saveWorkflow(extraBody = {}) {
        const res = await api(`/requests/${state.req.id}/workflow`, {
            method: 'PATCH',
            body: JSON.stringify({ workflowStateJson: JSON.stringify(state.wf), ...extraBody })
        });
        if (res?.request) Object.assign(state.req, res.request);
        if (typeof window.loadMyInvitations === 'function') window.loadMyInvitations({ silent: true });
        if (typeof window.EWBrandCollaborations?.load === 'function') window.EWBrandCollaborations.load();
        if (typeof window.refreshWorkspaceSummary === 'function') window.refreshWorkspaceSummary();
    }

    async function renderTab() {
        const body = document.getElementById('ewpw-body');
        const r = state.req;
        const agreed = getAgreedBudget();
        const items = getDeliverableItems();
        const doneCount = items.filter(i => ['Approved', 'Completed'].includes(i.status)).length;
        const pct = items.length ? Math.round((doneCount / items.length) * 100) : 0;

        if (state.tab === 'overview') {
            body.innerHTML = `
                <div class="ewpw-grid">
                    <div class="ewpw-stat"><div class="lbl">Project Status</div><div class="val">${esc(state.wf.projectStatus || 'ACTIVE')}</div></div>
                    <div class="ewpw-stat"><div class="lbl">Agreed Budget</div><div class="val">${agreed > 0 ? inr(agreed) : 'Product Barter'}</div></div>
                    <div class="ewpw-stat"><div class="lbl">Deliverables Progress</div><div class="val">${doneCount} / ${items.length} (${pct}%)</div></div>
                    <div class="ewpw-stat"><div class="lbl">Category</div><div class="val" style="font-size:13.5px">${esc((r.collaborationCategory || 'Collaboration').replaceAll('_', ' '))}</div></div>
                </div>
                <div class="ewpw-card">
                    <strong>Deliverable Completion</strong>
                    <div class="ewpw-progress"><div style="width:${pct}%"></div></div>
                    <div class="muted" style="font-size:12.5px">Work Mode: <strong>${esc(r.workMode || 'Remote')}</strong> · Payment: <strong>${esc((r.paymentStructure || 'STANDARD').replaceAll('_', ' '))}</strong></div>
                    ${state.catDetails.workLocation ? `<div class="muted" style="font-size:12.5px">Location: ${esc(state.catDetails.workLocation)} ${state.catDetails.workShootDate ? '· Shoot Date: ' + esc(state.catDetails.workShootDate) : ''}</div>` : ''}
                </div>
                <div class="ewpw-card">
                    <strong>Professional Acceptance &amp; Feedback</strong>
                    <div style="font-size:13px;color:#334155">
                        ${(state.wf.acceptanceNote || state.wf.professionalFeedback || state.wf.creatorNote || r.negotiationNote)
                            ? esc(state.wf.acceptanceNote || state.wf.professionalFeedback || state.wf.creatorNote || r.negotiationNote)
                            : '<span class="muted">Accepted — no additional feedback note provided by the professional yet.</span>'}
                    </div>
                </div>
                <div class="ewpw-card">
                    <strong>Upcoming Deadlines</strong>
                    ${items.filter(i => i.deadline).length
                        ? items.filter(i => i.deadline).map(i => `<div style="font-size:13px">📅 <strong>${esc(i.deadline)}</strong> — ${esc(i.title)} <span class="ewpw-badge">${esc(i.status)}</span></div>`).join('')
                        : '<div class="muted" style="font-size:12.5px">No deadlines set yet. Add them in the Deliverables or Schedule tab.</div>'}
                </div>`;
        } else if (state.tab === 'deliverables') {
            const draftUrl = String(r.draftUrl || state.wf.draftUrl || '').trim();
            const liveUrl = String(state.wf.livePostUrl || '').trim();
            const draftSt = String(state.wf.draftStatus || (draftUrl ? 'SUBMITTED' : 'NONE')).toUpperCase();
            const isImg = /\.(jpg|jpeg|png|webp|gif)(\?|$)/i.test(draftUrl);
            const isVid = /\.(mp4|webm|mov)(\?|$)/i.test(draftUrl);
            const draftCardHtml = (draftUrl || liveUrl) ? `
                <div class="ewpw-card" style="background:#fffbeb;border-color:#fcd34d">
                    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px">
                        <strong>📥 Submitted Draft &amp; Content Review</strong>
                        <span class="ewpw-badge ${draftSt === 'APPROVED' ? 'ewpw-badge-Approved' : (draftSt === 'CHANGES_REQUESTED' ? 'ewpw-badge-Changes' : 'ewpw-badge-Submitted')}">${esc(draftSt.replaceAll('_', ' '))}</span>
                    </div>
                    ${draftUrl && isImg ? `<img src="${esc(draftUrl)}" alt="Submitted draft" style="max-height:220px;border-radius:10px;object-fit:contain;background:#fff;border:1px solid #e2e8f0">` : ''}
                    ${draftUrl && isVid ? `<video controls preload="metadata" src="${esc(draftUrl)}" style="max-height:240px;width:100%;border-radius:10px;background:#000"></video>` : ''}
                    <div style="display:flex;gap:10px;flex-wrap:wrap;font-size:12.5px">
                        ${draftUrl ? `<a href="${esc(draftUrl)}" target="_blank" rel="noopener" style="color:#be123c;font-weight:800">🔗 Open Submitted Draft ↗</a>` : ''}
                        ${liveUrl ? `<a href="${esc(liveUrl)}" target="_blank" rel="noopener" style="color:#047857;font-weight:800">📺 Open Live Post ↗</a>` : ''}
                    </div>
                    ${state.wf.draftFeedback ? `<div style="font-size:12px;color:#9a3412;background:#fff;padding:7px 10px;border-radius:8px;border:1px solid #fed7aa"><strong>Brand Feedback:</strong> ${esc(state.wf.draftFeedback)}</div>` : ''}
                    <div style="display:flex;gap:8px;flex-wrap:wrap">
                        ${draftSt !== 'APPROVED' ? `<button type="button" class="button" id="ewpw-draft-approve-btn" style="padding:6px 12px;font-size:12px">✓ Approve Draft</button>` : ''}
                        <button type="button" class="button secondary" id="ewpw-draft-revise-btn" style="padding:6px 12px;font-size:12px">✎ Request Changes</button>
                    </div>
                </div>` : `
                <div class="ewpw-card" style="background:#f8fafc">
                    <div class="muted" style="font-size:12.5px">No draft link or media uploaded by the professional yet.</div>
                </div>`;

            body.innerHTML = draftCardHtml + `
                <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px">
                    <strong>Assigned Deliverables (${doneCount}/${items.length} completed)</strong>
                    <button type="button" class="button secondary" id="ewpw-add-deliv" style="padding:5px 10px;font-size:12px">+ Add Deliverable</button>
                </div>
                ${items.map((d, i) => `
                    <div class="ewpw-card">
                        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px">
                            <strong>${esc(d.title)}</strong>
                            <span class="ewpw-badge ewpw-badge-${esc(String(d.status).split(' ')[0])}">${esc(d.status)}</span>
                        </div>
                        <div class="muted" style="font-size:12px">${d.deadline ? 'Due: ' + esc(d.deadline) : 'No deadline set'} ${d.guidelines ? ' · ' + esc(d.guidelines) : ''}</div>
                        ${d.submissionUrl ? `<div style="font-size:12.5px"><a href="${esc(d.submissionUrl)}" target="_blank" style="color:#be123c;font-weight:700">Preview Submission ↗</a></div>` : ''}
                        ${d.feedback ? `<div style="font-size:12px;color:#9a3412;background:#fff7ed;padding:6px 9px;border-radius:8px"><strong>Feedback:</strong> ${esc(d.feedback)}</div>` : ''}
                        <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center">
                            <select data-ewpw-dst="${i}" style="padding:5px 8px;border:1px solid #cbd5e1;border-radius:8px;font-size:12px">
                                ${DELIV_STATUSES.map(st => `<option ${d.status === st ? 'selected' : ''}>${esc(st)}</option>`).join('')}
                            </select>
                            <button type="button" class="button secondary" style="padding:5px 9px;font-size:11.5px" data-ewpw-approve="${i}">✓ Approve</button>
                            <button type="button" class="button secondary" style="padding:5px 9px;font-size:11.5px" data-ewpw-revise="${i}">Request Revision</button>
                            <button type="button" class="button" style="padding:5px 9px;font-size:11.5px" data-ewpw-done="${i}">Mark Completed</button>
                        </div>
                    </div>`).join('')}`;

            document.getElementById('ewpw-draft-approve-btn')?.addEventListener('click', async (ev) => {
                ev.currentTarget.disabled = true;
                state.wf.draftStatus = 'APPROVED';
                state.wf.draftApproved = true;
                const isPayDone = Boolean(state.wf.payoutReleased)
                    || ['PAID', 'RELEASED'].includes(String(state.wf.paymentStatus || '').toUpperCase())
                    || agreed <= 0
                    || String(r.paymentStructure || '').toUpperCase() === 'PRODUCT_BARTER';
                items.forEach(d => { d.status = isPayDone ? 'Completed' : 'Approved'; });
                state.wf.deliverableItems = items;
                if (isPayDone) {
                    state.wf.projectStatus = 'COMPLETED';
                    await saveWorkflow({ status: 'COMPLETED' });
                } else {
                    state.wf.projectStatus = 'APPROVED';
                    await saveWorkflow();
                }
                renderTab();
            });
            document.getElementById('ewpw-draft-revise-btn')?.addEventListener('click', async () => {
                const note = prompt('Describe the changes requested on the submitted draft:');
                if (!note) return;
                state.wf.draftStatus = 'CHANGES_REQUESTED';
                state.wf.draftFeedback = note.trim();
                await saveWorkflow();
                renderTab();
            });

            document.getElementById('ewpw-add-deliv')?.addEventListener('click', async () => {
                const title = prompt('New deliverable title (e.g., 1 Instagram Reel):');
                if (!title) return;
                const deadline = prompt('Submission deadline (YYYY-MM-DD, optional):') || '';
                items.push({ title: title.trim(), deadline: deadline.trim(), status: 'Not Started', submissionUrl: '', feedback: '' });
                state.wf.deliverableItems = items;
                await saveWorkflow();
                renderTab();
            });
            body.querySelectorAll('[data-ewpw-dst]').forEach(sel => sel.onchange = async () => {
                items[Number(sel.dataset.ewpwDst)].status = sel.value;
                state.wf.deliverableItems = items;
                await saveWorkflow();
                renderTab();
            });
            body.querySelectorAll('[data-ewpw-approve]').forEach(b => b.onclick = async () => {
                items[Number(b.dataset.ewpwApprove)].status = 'Approved';
                state.wf.deliverableItems = items;
                await saveWorkflow();
                renderTab();
            });
            body.querySelectorAll('[data-ewpw-revise]').forEach(b => b.onclick = async () => {
                const note = prompt('Revision comments for the professional:');
                if (!note) return;
                const item = items[Number(b.dataset.ewpwRevise)];
                item.status = 'Changes Requested';
                item.feedback = note.trim();
                state.wf.deliverableItems = items;
                await saveWorkflow();
                renderTab();
            });
            body.querySelectorAll('[data-ewpw-done]').forEach(b => b.onclick = async () => {
                items[Number(b.dataset.ewpwDone)].status = 'Completed';
                state.wf.deliverableItems = items;
                await saveWorkflow();
                renderTab();
            });
        } else if (state.tab === 'schedule') {
            const sched = Array.isArray(state.wf.scheduleItems) ? state.wf.scheduleItems : [];
            body.innerHTML = `
                <div style="display:flex;justify-content:space-between;align-items:center">
                    <strong>Project Schedule &amp; Milestones</strong>
                    <button type="button" class="button secondary" id="ewpw-add-sched" style="padding:5px 10px;font-size:12px">+ Add Milestone</button>
                </div>
                ${sched.length ? sched.map((s, i) => `
                    <div class="ewpw-card" style="display:flex;justify-content:space-between;align-items:center;flex-direction:row;flex-wrap:wrap">
                        <div><strong>${esc(s.label)}</strong><div class="muted" style="font-size:12px">📅 ${esc(s.date || 'TBD')} ${s.note ? ' · ' + esc(s.note) : ''}</div></div>
                        <button type="button" class="button secondary" style="padding:4px 8px;font-size:11px;color:#b91c1c" data-ewpw-rm-sch="${i}">Remove</button>
                    </div>`).join('') : '<div class="empty">No schedule milestones added yet.</div>'}`;
            document.getElementById('ewpw-add-sched')?.addEventListener('click', async () => {
                const label = prompt('Milestone / Date label (e.g., Shoot Date, Content Live):');
                if (!label) return;
                const date = prompt('Date (YYYY-MM-DD):') || '';
                const note = prompt('Reminder note (optional):') || '';
                state.wf.scheduleItems = [...sched, { label: label.trim(), date: date.trim(), note: note.trim() }];
                await saveWorkflow();
                renderTab();
            });
            body.querySelectorAll('[data-ewpw-rm-sch]').forEach(b => b.onclick = async () => {
                sched.splice(Number(b.dataset.ewpwRmSch), 1);
                state.wf.scheduleItems = sched;
                await saveWorkflow();
                renderTab();
            });
        } else if (state.tab === 'messages') {
            body.innerHTML = `<div class="muted">Loading project messages…</div>`;
            try {
                const all = await api(`/messages`).catch(() => []);
                const tid = String(r.talentId);
                const msgs = (Array.isArray(all) ? all : []).filter(m => String(m.talentId || m.recipientId || '') === tid);
                body.innerHTML = `
                    <div class="ewpw-chat">${msgs.length
                        ? msgs.map(m => `<div class="ewpw-msg ${String(m.senderRole || 'BRAND').toUpperCase() === 'BRAND' ? 'is-brand' : ''}"><div>${esc(m.content || m.message || '')}</div><div class="muted" style="font-size:10.5px;margin-top:3px">${esc(String(m.sentAt || m.createdAt || '').replace('T', ' ').slice(0, 16))}</div></div>`).join('')
                        : '<div class="muted" style="text-align:center">No project messages yet. Start the conversation below!</div>'}</div>
                    <form id="ewpw-msg-form" style="display:flex;gap:8px">
                        <input id="ewpw-msg-inp" placeholder="Write a message about this project..." required style="flex:1;padding:9px 12px;border:1px solid #cbd5e1;border-radius:10px">
                        <button type="submit" class="button">Send</button>
                    </form>`;
                document.getElementById('ewpw-msg-form')?.addEventListener('submit', async (ev) => {
                    ev.preventDefault();
                    const txt = document.getElementById('ewpw-msg-inp').value.trim();
                    if (!txt) return;
                    await api('/messages', { method: 'POST', body: JSON.stringify({ talentId: r.talentId, content: `[${r.campaignTitle || 'Project'}] ${txt}` }) });
                    renderTab();
                });
            } catch (ex) {
                body.innerHTML = `<div class="empty">${esc(ex.message)}</div>`;
            }
        } else if (state.tab === 'agreements') {
            body.innerHTML = `<div class="muted">Loading shared contract record…</div>`;
            const brandId = window.ewBrandPortal?.getBrandId ? window.ewBrandPortal.getBrandId() : (typeof window.brandId !== 'undefined' ? window.brandId : 1);
            let matched = null;
            try {
                const list = await api('/contracts').catch(() => []);
                const arr = Array.isArray(list) ? list : (Array.isArray(list?.contracts) ? list.contracts : []);
                if (r.contractId) matched = arr.find(c => String(c.id) === String(r.contractId));
                if (!matched && r.talentId && r.contractRequired) {
                    matched = arr.find(c => String(c.talentId) === String(r.talentId)
                        && String(c.title || '').toLowerCase().includes(String(r.campaignTitle || '').toLowerCase().slice(0, 12)));
                }
            } catch (_) {}

            if (!r.contractRequired && !matched) {
                body.innerHTML = `
                    <div class="ewpw-card">
                        <strong>Agreement &amp; Terms</strong>
                        <div class="muted" style="font-size:13px">E-Sign Digital Contract was not required for this invitation. No contract was auto-generated.</div>
                        <div style="font-size:13px;color:#334155;display:grid;gap:4px">
                            <div><strong>Payment Terms:</strong> ${esc((r.paymentStructure || 'STANDARD').replaceAll('_', ' '))}</div>
                            <div><strong>Usage Rights:</strong> ${esc(state.catDetails.usageRights || 'As discussed')}</div>
                            <div><strong>Exclusivity:</strong> ${esc(state.catDetails.exclusivityTerms || state.catDetails.exclusivity || 'Non-exclusive')}</div>
                            <div><strong>Cancellation Policy:</strong> ${esc(state.catDetails.cancellationPolicy || 'Standard platform policy')}</div>
                        </div>
                    </div>`;
                return;
            }

            if (matched) {
                const st = String(matched.status || 'DRAFT').toUpperCase();
                const isExecuted = ['ACTIVE', 'FULLY_EXECUTED', 'SIGNED', 'COMPLETED'].includes(st) && matched.professionalSignedAt && matched.brandCountersignedAt;
                const displaySt = isExecuted ? 'Fully Executed' : st.replaceAll('_', ' ');
                const ver = matched.versionNumber || 1;
                body.innerHTML = `
                    <div class="ewpw-card">
                        <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:10px;flex-wrap:wrap">
                            <div>
                                <div class="muted" style="font-size:11.5px;font-weight:700">${esc(matched.contractCode || ('CTR-' + matched.id))} · Version v${esc(ver)}</div>
                                <strong style="font-size:15.5px">${esc(matched.title || r.campaignTitle || 'Collaboration Agreement')}</strong>
                            </div>
                            <span class="ewpw-badge ${isExecuted ? 'ewpw-badge-Approved' : (st.includes('CHANGE') ? 'ewpw-badge-Changes' : 'ewpw-badge-Submitted')}">${esc(displaySt)}</span>
                        </div>
                        <div class="ewpw-grid" style="margin-top:4px">
                            <div class="ewpw-stat"><div class="lbl">Professional Signature</div><div class="val" style="font-size:12.5px">${matched.professionalSignedAt ? '✓ Signed · ' + esc(String(matched.professionalSignedAt).replace('T',' ').slice(0,16)) : 'Pending'}</div></div>
                            <div class="ewpw-stat"><div class="lbl">Brand Signature</div><div class="val" style="font-size:12.5px">${matched.brandCountersignedAt ? '✓ Signed · ' + esc(String(matched.brandCountersignedAt).replace('T',' ').slice(0,16)) : 'Pending'}</div></div>
                        </div>
                        <div style="font-size:13px;color:#334155;display:grid;gap:4px">
                            <div><strong>Payment Amount:</strong> ${inr(matched.paymentAmount || agreed)}</div>
                            <div><strong>Deliverables:</strong> ${esc(matched.deliverables || r.deliverables || 'As agreed')}</div>
                            <div><strong>Usage Rights:</strong> ${esc(state.catDetails.usageRights || 'Per agreement')}</div>
                            <div><strong>Cancellation Terms:</strong> ${esc(matched.terminationTerms || state.catDetails.cancellationPolicy || 'Standard terms')}</div>
                            ${matched.documentHash ? `<div class="muted" style="font-size:11.5px;word-break:break-all"><strong>SHA-256 Hash:</strong> ${esc(matched.documentHash)}</div>` : ''}
                        </div>
                        <div style="display:flex;gap:8px;flex-wrap:wrap">
                            <a class="button secondary" href="/api/v1/brand/${brandId}/contracts/${matched.id}/pdf" target="_blank" style="text-decoration:none;padding:7px 12px;font-size:12.5px">⬇ Download PDF</a>
                            ${!matched.brandCountersignedAt && matched.professionalSignedAt
                                ? `<button type="button" class="button" id="ewpw-brand-sign-btn" style="padding:7px 12px;font-size:12.5px">✍ Countersign (E-Sign)</button>`
                                : ''}
                            <button type="button" class="button secondary" id="ewpw-open-contracts" style="padding:7px 12px;font-size:12.5px">Open Full Contract View</button>
                        </div>
                    </div>`;
                document.getElementById('ewpw-brand-sign-btn')?.addEventListener('click', async (ev) => {
                    if (!confirm('Confirm you have reviewed this agreement and consent to electronically countersign it?')) return;
                    ev.currentTarget.disabled = true;
                    try {
                        await api(`/contracts/${matched.id}/countersign`, {
                            method: 'POST',
                            body: JSON.stringify({ signatureType: 'CONSENT_CONFIRMED', signatureData: 'Countersigned via Manage Collaboration Workspace' })
                        });
                        renderTab();
                    } catch (err) {
                        alert(err.message);
                        ev.currentTarget.disabled = false;
                    }
                });
            } else {
                body.innerHTML = `
                    <div class="ewpw-card">
                        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px">
                            <strong>Contract Pending Generation</strong>
                            <span class="ewpw-badge">REQUIRED</span>
                        </div>
                        <div class="muted" style="font-size:12.5px">E-Sign Digital Contract is required for this collaboration. It is auto-generated as a Draft when accepted, or you can open the Contracts page to send one now.</div>
                        <div><button type="button" class="button secondary" id="ewpw-open-contracts">Open Contracts Page</button></div>
                    </div>`;
            }
            document.getElementById('ewpw-open-contracts')?.addEventListener('click', () => {
                document.getElementById('ewpw-overlay').hidden = true;
                if (typeof window.setPage === 'function') window.setPage('contracts');
            });
        } else if (state.tab === 'payments') {
            body.innerHTML = `<div class="muted">Loading agreement &amp; payment status…</div>`;
            const brandId = window.ewBrandPortal?.getBrandId ? window.ewBrandPortal.getBrandId() : (typeof window.brandId !== 'undefined' ? window.brandId : 1);
            let matched = null;
            try {
                const list = await api('/contracts').catch(() => []);
                const arr = Array.isArray(list) ? list : (Array.isArray(list?.contracts) ? list.contracts : []);
                if (r.contractId) matched = arr.find(c => String(c.id) === String(r.contractId));
                if (!matched && r.talentId) {
                    matched = arr.find(c => String(c.talentId) === String(r.talentId)
                        && String(c.title || '').toLowerCase().includes(String(r.campaignTitle || '').toLowerCase().slice(0, 12)));
                }
            } catch (_) {}

            const agreementActive = matched && ['ACTIVE', 'COMPLETED'].includes(String(matched.status || '').toUpperCase());
            const contractTotal = matched && Number(matched.paymentAmount || 0) > 0 ? Number(matched.paymentAmount) : agreed;
            const paid = matched ? Math.max(Number(matched.paidAmount || 0), Number(state.wf.paidAmount || 0)) : Number(state.wf.paidAmount || 0);
            const pending = matched && matched.remainingAmount != null
                ? Math.max(0, Number(matched.remainingAmount))
                : Math.max(0, contractTotal - paid);
            const isFullyPaid = Boolean(matched?.fullyPaid) || (contractTotal > 0 && pending === 0 && paid > 0);
            const history = Array.isArray(state.wf.paymentHistory) ? state.wf.paymentHistory : [];

            const cashBannerHtml = matched && !isFullyPaid
                ? (matched.cashPaidByBrand && !matched.cashPaidByProfessional
                    ? `<div style="padding:9px 12px;border-radius:10px;background:#fffbeb;border:1px solid #fde68a;color:#92400e;font-size:12.5px;">⏳ You marked <strong>${inr(matched.cashPaidAmount || pending)}</strong> as Cash Paid. Waiting for the professional to confirm Cash Paid before adding to Payment Records.</div>`
                    : (matched.cashPaidByProfessional && !matched.cashPaidByBrand
                        ? `<div style="padding:9px 12px;border-radius:10px;background:#ecfdf5;border:1px solid #86efac;color:#166534;font-size:12.5px;">💵 Professional confirmed Cash Paid (${inr(matched.cashPaidAmount || pending)}). Click <strong>Confirm Cash Paid</strong> below to finalize and add to Payment Records.</div>`
                        : ''))
                : '';

            body.innerHTML = `
                <div class="ewpw-grid">
                    <div class="ewpw-stat"><div class="lbl">Agreed Budget</div><div class="val">${contractTotal > 0 ? inr(contractTotal) : 'Barter'}</div></div>
                    <div class="ewpw-stat"><div class="lbl">Paid Amount</div><div class="val" style="color:#166534">${inr(paid)}</div></div>
                    <div class="ewpw-stat"><div class="lbl">Pending Balance</div><div class="val" style="color:${pending > 0 && !isFullyPaid ? '#b91c1c' : '#166534'}">${inr(isFullyPaid ? 0 : pending)}</div></div>
                </div>
                <div class="ewpw-card">
                    <strong>Payment Options (Post-Agreement)</strong>
                    ${!agreementActive ? `
                        <div style="padding:10px 12px;border-radius:10px;background:#fffbeb;border:1px solid #fde68a;color:#92400e;font-size:12.5px;">
                            🔒 Both Professional and Brand must complete &amp; countersign the Agreement before Online Payment (Razorpay) or Cash Paid unlocks.
                        </div>
                        <div><button type="button" class="button secondary" id="ewpw-go-agreement">📜 Go to Agreement Tab</button></div>
                    ` : (isFullyPaid ? `
                        <div style="padding:10px 12px;border-radius:10px;background:#ecfdf5;border:1px solid #86efac;color:#166534;font-size:13px;font-weight:700;">
                            ✓ Paid via ${String(matched?.paymentMethodChosen || '').toUpperCase() === 'CASH' ? 'Mutual Cash Paid' : 'Online Payment (Razorpay)'} &amp; Added to Payment Records
                        </div>
                        <div><button type="button" class="button secondary" id="ewpw-open-billing">Open Billing &amp; Payment Records →</button></div>
                    ` : `
                        <div class="muted" style="font-size:12.5px">Online Payment adds to Payment Records only after Razorpay succeeds (no change if failed). Cash Paid adds to Payment Records once mutually confirmed by both Brand and Professional.</div>
                        ${cashBannerHtml}
                        <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:4px">
                            <button type="button" class="button" id="ewpw-razorpay-btn">💳 Online Payment (Razorpay · ${inr(pending)})</button>
                            ${!(matched?.cashPaidByBrand && !matched?.cashPaidByProfessional)
                                ? `<button type="button" class="button secondary" id="ewpw-cash-btn" style="${matched?.cashPaidByProfessional ? 'background:#15803d;color:#fff;border-color:#15803d;' : 'border-color:#15803d;color:#15803d;background:#f0fdf4;'}">💵 ${matched?.cashPaidByProfessional ? 'Confirm Cash Paid (Finalize)' : 'Cash Paid'}</button>`
                                : ''}
                            <button type="button" class="button secondary" id="ewpw-open-billing">Open Billing &amp; Payments →</button>
                        </div>
                        <div id="ewpw-pay-msg" style="font-size:12.5px;font-weight:700"></div>
                    `)}
                </div>
                ${history.length ? `<div class="ewpw-card"><strong>Payment History</strong>
                    ${history.map(h => `<div style="font-size:12.5px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:6px;padding:6px 0;border-bottom:1px solid #f1ede7">
                        <span>✓ <strong>${inr(h.amount)}</strong> (${esc(h.method || 'ONLINE')}) ${h.paymentId ? '· ' + esc(h.paymentId) : ''}</span>
                        <span class="muted">${esc(String(h.paidAt || '').replace('T', ' ').slice(0, 16))}</span>
                    </div>`).join('')}
                </div>` : ''}`;

            document.getElementById('ewpw-go-agreement')?.addEventListener('click', () => {
                document.querySelector('[data-ewpw-tab="agreements"]')?.click();
            });

            document.getElementById('ewpw-cash-btn')?.addEventListener('click', async (ev) => {
                const btn = ev.currentTarget;
                const msg = document.getElementById('ewpw-pay-msg');
                if (!matched) return;
                const promptMsg = matched.cashPaidByProfessional
                    ? `Professional already confirmed Cash Paid. Confirm Cash Paid of ${inr(pending)} to finalize and add to Payment Records?`
                    : `Confirm Cash Paid of ${inr(pending)}? It will be added to Payment Records once the professional also clicks Cash Paid.`;
                if (!confirm(promptMsg)) return;
                btn.disabled = true;
                try {
                    const updated = await api(`/contracts/${matched.id}/cash-paid`, {
                        method: 'POST',
                        body: JSON.stringify({ amount: pending, note: 'Confirmed via Project Workspace' })
                    });
                    if (typeof window.loadContracts === 'function') window.loadContracts().catch(() => {});
                    if (typeof window.loadBrandProPayments === 'function') window.loadBrandProPayments().catch(() => {});
                    if (typeof window.EWBrandCollaborations?.load === 'function') window.EWBrandCollaborations.load();
                    if (msg) {
                        msg.style.color = '#166534';
                        msg.textContent = updated?.fullyPaid
                            ? 'Cash Paid mutually confirmed & added to Payment Records!'
                            : 'Cash Paid marked. Waiting for professional confirmation.';
                    }
                    renderTab();
                } catch (err) {
                    btn.disabled = false;
                    if (msg) { msg.style.color = '#b91c1c'; msg.textContent = err.message || 'Could not confirm Cash Paid.'; }
                }
            });

            document.getElementById('ewpw-razorpay-btn')?.addEventListener('click', async (ev) => {
                const btn = ev.currentTarget;
                const msg = document.getElementById('ewpw-pay-msg');
                if (!matched) return;
                const amtStr = prompt(`Enter amount (INR) to pay via Razorpay for "${r.campaignTitle || 'Collaboration'}":`, String(pending));
                if (amtStr === null) return;
                const amount = Number(amtStr);
                if (!Number.isFinite(amount) || amount <= 0 || amount > pending) {
                    if (msg) { msg.style.color = '#b91c1c'; msg.textContent = `Enter a valid amount between ₹1 and ${inr(pending)}.`; }
                    return;
                }
                if (!window.EWRazorpay || typeof window.EWRazorpay.checkout !== 'function') {
                    if (msg) { msg.style.color = '#b91c1c'; msg.textContent = 'Razorpay Checkout is not loaded yet. Please refresh and try again.'; }
                    return;
                }
                btn.disabled = true;
                if (msg) msg.textContent = '';
                try {
                    const rz = await window.EWRazorpay.checkout({
                        amount,
                        currency: 'INR',
                        receipt: `brand_collab_${matched.id}_${Date.now()}`,
                        description: `Collaboration Payment — ${r.campaignTitle || matched.title || 'Project'}`,
                        buttonEl: btn,
                        metadata: { moduleType: 'BRAND_PRO_PAYMENT', brandId, contractId: matched.id, requestId: r.id, talentId: r.talentId }
                    });
                    const paymentId = rz?.razorpay_payment_id || rz?.paymentId || '';
                    if (!rz?.verified || !paymentId) {
                        throw new Error('Razorpay payment was not verified. Status remains unchanged.');
                    }
                    await api(`/contracts/${matched.id}/online-payment-complete`, {
                        method: 'POST',
                        body: JSON.stringify({
                            razorpayOrderId: rz?.orderId || '',
                            razorpayPaymentId: paymentId,
                            paidAmount: amount,
                            paymentType: amount >= pending ? 'FULL' : 'PARTIAL',
                            title: `${matched.contractCode || ('CON-' + matched.id)} — ${r.campaignTitle || matched.title || 'Collaboration'}`
                        })
                    });
                    if (typeof window.loadContracts === 'function') window.loadContracts().catch(() => {});
                    if (typeof window.loadBrandProPayments === 'function') window.loadBrandProPayments().catch(() => {});
                    if (typeof window.EWBrandCollaborations?.load === 'function') window.EWBrandCollaborations.load();
                    renderTab();
                } catch (rzErr) {
                    btn.disabled = false;
                    if (msg) {
                        msg.style.color = '#b91c1c';
                        msg.textContent = rzErr?.cancelled
                            ? 'Payment cancelled. Agreement & payment status remain unchanged.'
                            : (rzErr?.message || 'Razorpay payment failed. Agreement & payment status remain unchanged.');
                    }
                }
            });
            document.getElementById('ewpw-open-billing')?.addEventListener('click', () => {
                document.getElementById('ewpw-overlay').hidden = true;
                if (typeof window.setPage === 'function') window.setPage('billing');
            });
        }
    }

    async function open(req, talent, campaign) {
        ensureModal();
        state.req = req;
        state.talent = talent || null;
        state.campaign = campaign || null;
        state.tab = 'overview';
        try {
            const latestList = await api('/requests').catch(() => []);
            const fresh = (Array.isArray(latestList) ? latestList : []).find(x => String(x.id) === String(req?.id));
            if (fresh) state.req = fresh;
        } catch (_) {}
        try { state.wf = state.req?.workflowStateJson ? JSON.parse(state.req.workflowStateJson) : {}; } catch (_) { state.wf = {}; }
        try { state.catDetails = state.req?.categoryDetailsJson ? JSON.parse(state.req.categoryDetailsJson) : {}; } catch (_) { state.catDetails = {}; }

        const name = talent?.fullName || ('Creator #' + state.req.talentId);
        document.getElementById('ewpw-title').textContent = state.req.campaignTitle || campaign?.title || 'Project Workspace';
        document.getElementById('ewpw-sub').textContent = `${name}${talent?.category ? ' · ' + talent.category : ''}${talent?.city ? ' · ' + talent.city : ''}`;
        document.querySelectorAll('[data-ewpw-tab]').forEach(b => b.classList.toggle('is-active', b.dataset.ewpwTab === 'overview'));
        document.getElementById('ewpw-overlay').hidden = false;
        renderTab();
    }

    window.EWProjectWorkspace = { open };
})();
