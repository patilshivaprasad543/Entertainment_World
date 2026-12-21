(function () {
    'use strict';

    if (window.EWTicketModal) return;

    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;').replace(/'/g, '&#39;');

    const fmtDate = (iso) => {
        if (!iso) return '—';
        return String(iso).replace('T', ' ').slice(0, 16);
    };

    const statusStyle = (status) => {
        const s = String(status || 'OPEN').toUpperCase();
        if (s === 'RESOLVED') return { bg: '#dcfce7', color: '#166534', border: '#86efac', label: 'RESOLVED' };
        if (s === 'CLOSED') return { bg: '#e2e8f0', color: '#334155', border: '#cbd5e1', label: 'CLOSED' };
        if (s === 'IN_PROGRESS') return { bg: '#dbeafe', color: '#1d4ed8', border: '#93c5fd', label: 'IN PROGRESS' };
        return { bg: '#fef3c7', color: '#92400e', border: '#fcd34d', label: s || 'OPEN' };
    };

    async function api(url, opts) {
        const jwt = sessionStorage.getItem('ew_brand_jwt')
            || sessionStorage.getItem('ew_jwt')
            || sessionStorage.getItem('ew_pro_jwt')
            || sessionStorage.getItem('ew_actor_jwt')
            || localStorage.getItem('ew_jwt')
            || '';
        const headers = Object.assign(
            { 'Content-Type': 'application/json' },
            jwt ? { Authorization: 'Bearer ' + jwt } : {},
            (opts && opts.headers) || {}
        );
        const res = await fetch(url, Object.assign({ credentials: 'same-origin' }, opts || {}, { headers }));
        const text = await res.text();
        let data = null;
        try { data = text ? JSON.parse(text) : null; } catch (_) { data = text; }
        if (!res.ok) {
            throw new Error((data && data.message) || (typeof data === 'string' && data) || `Request failed (${res.status})`);
        }
        return data;
    }

    let modalEl = null;
    let currentTicketId = null;
    let currentOpts = {};
    let lastFocusedEl = null;

    function ensureModal() {
        if (modalEl && document.body.contains(modalEl)) return modalEl;
        modalEl = document.createElement('div');
        modalEl.id = 'ew-ticket-popout-modal';
        modalEl.hidden = true;
        modalEl.setAttribute('role', 'dialog');
        modalEl.setAttribute('aria-modal', 'true');
        modalEl.setAttribute('aria-labelledby', 'ew-tkt-pop-title');
        modalEl.style.cssText = 'position:fixed;inset:0;z-index:10050;background:rgba(15,23,42,0.62);backdrop-filter:blur(3px);display:none;align-items:center;justify-content:center;padding:16px;';
        modalEl.innerHTML = `
            <div id="ew-tkt-pop-card" style="background:#ffffff;color:#0f172a;width:min(680px,96vw);max-height:90vh;display:flex;flex-direction:column;border-radius:16px;box-shadow:0 24px 64px rgba(15,23,42,0.35);border:1px solid #e2e8f0;overflow:hidden;font-family:inherit;">
                <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;padding:16px 20px;background:#0f172a;color:#ffffff;">
                    <div style="min-width:0;">
                        <div id="ew-tkt-pop-code" style="font-size:12px;color:#94a3b8;font-weight:700;letter-spacing:0.04em;">SUPPORT TICKET</div>
                        <h3 id="ew-tkt-pop-title" style="margin:4px 0 0;font-size:17px;font-weight:800;line-height:1.3;word-break:break-word;">Ticket Details</h3>
                    </div>
                    <button type="button" id="ew-tkt-pop-close" aria-label="Close ticket details" style="background:rgba(255,255,255,0.12);border:1px solid rgba(255,255,255,0.2);color:#ffffff;width:32px;height:32px;border-radius:8px;font-size:20px;line-height:1;cursor:pointer;flex-shrink:0;">&times;</button>
                </div>
                <div id="ew-tkt-pop-body" style="padding:18px 20px;overflow-y:auto;font-size:13.5px;line-height:1.5;display:grid;gap:14px;"></div>
            </div>
        `;
        document.body.appendChild(modalEl);

        modalEl.querySelector('#ew-tkt-pop-close').addEventListener('click', closeModal);
        modalEl.addEventListener('click', (e) => {
            if (e.target === modalEl) closeModal();
        });
        document.addEventListener('keydown', (e) => {
            if (e.key === 'Escape' && modalEl && !modalEl.hidden) {
                closeModal();
            }
        });
        return modalEl;
    }

    function showModal() {
        const el = ensureModal();
        lastFocusedEl = document.activeElement;
        el.hidden = false;
        el.style.display = 'flex';
        el.querySelector('#ew-tkt-pop-close')?.focus();
    }

    function closeModal() {
        if (!modalEl) return;
        modalEl.hidden = true;
        modalEl.style.display = 'none';
        currentTicketId = null;
        if (lastFocusedEl && typeof lastFocusedEl.focus === 'function') {
            try { lastFocusedEl.focus(); } catch (_) {}
        }
        lastFocusedEl = null;
    }

    function setBanner(msg, isErr) {
        const box = modalEl?.querySelector('#ew-tkt-pop-feedback');
        if (!box) return;
        box.textContent = msg;
        box.style.display = 'block';
        box.style.background = isErr ? '#fee2e2' : '#dcfce7';
        box.style.color = isErr ? '#991b1b' : '#166534';
        box.style.borderColor = isErr ? '#fca5a5' : '#86efac';
    }

    async function loadAndRender() {
        if (!currentTicketId) return;
        const body = modalEl.querySelector('#ew-tkt-pop-body');
        const codeEl = modalEl.querySelector('#ew-tkt-pop-code');
        const titleEl = modalEl.querySelector('#ew-tkt-pop-title');
        body.innerHTML = '<div style="padding:20px;text-align:center;color:#64748b;">Loading ticket details...</div>';

        try {
            const t = await api(`/api/platform/support/tickets/${encodeURIComponent(currentTicketId)}`);
            const st = statusStyle(t.status);
            const replies = Array.isArray(t.replies) ? t.replies : [];
            const isAdmin = Boolean(currentOpts.isAdmin);
            const statusUpper = String(t.status || 'OPEN').toUpperCase();
            const isResolved = statusUpper === 'RESOLVED';
            const defaultSelectStatus = statusUpper === 'OPEN' ? 'RESOLVED' : statusUpper;
            const ticketCode = t.ticketCode || ('TKT-' + t.id);

            if (codeEl) codeEl.textContent = `${ticketCode} · ${t.category || 'GENERAL'} · Priority: ${t.priority || 'MEDIUM'}`;
            if (titleEl) titleEl.textContent = t.subject || 'Support Ticket';

            body.innerHTML = `
                <div id="ew-tkt-pop-feedback" style="display:none;padding:9px 12px;border-radius:10px;border:1px solid transparent;font-weight:600;font-size:13px;"></div>
                <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;padding:10px 12px;background:#f8fafc;border:1px solid #e2e8f0;border-radius:12px;">
                    <div style="font-size:12.5px;color:#475569;">
                        <div><strong>Raised By:</strong> ${esc(t.userName || 'User')}${t.userRole ? ` (${esc(t.userRole)})` : ''}</div>
                        <div style="margin-top:2px;"><strong>Created:</strong> ${esc(fmtDate(t.createdAt))} &nbsp;•&nbsp; <strong>Last Updated:</strong> ${esc(fmtDate(t.updatedAt || t.createdAt))}</div>
                    </div>
                    <span style="display:inline-flex;align-items:center;padding:4px 12px;border-radius:999px;font-size:12px;font-weight:800;background:${st.bg};color:${st.color};border:1px solid ${st.border};">${esc(st.label)}</span>
                </div>

                <div style="padding:12px 14px;border:1px solid #e2e8f0;border-radius:12px;background:#ffffff;">
                    <div style="font-size:11.5px;font-weight:700;text-transform:uppercase;letter-spacing:0.04em;color:#64748b;margin-bottom:6px;">Ticket Description</div>
                    <div style="white-space:pre-wrap;color:#0f172a;">${esc(t.description || 'No description provided.')}</div>
                </div>

                ${(t.adminResponse || isResolved) ? `
                <div style="padding:12px 14px;border-radius:12px;background:${isResolved ? '#f0fdf4' : '#eff6ff'};border:1px solid ${isResolved ? '#86efac' : '#bfdbfe'};color:${isResolved ? '#166534' : '#1e40af'};">
                    <div style="font-size:11.5px;font-weight:800;text-transform:uppercase;letter-spacing:0.04em;margin-bottom:4px;">${isResolved ? 'Admin Resolution' : 'Latest Admin Update'}</div>
                    <div style="white-space:pre-wrap;">${esc(t.adminResponse || 'Marked resolved by Super Admin.')}</div>
                </div>` : ''}

                <div>
                    <div style="font-size:12.5px;font-weight:800;color:#0f172a;margin-bottom:8px;">Conversation Thread (${replies.length})</div>
                    <div style="max-height:210px;overflow-y:auto;display:grid;gap:8px;padding:10px;background:#f8fafc;border:1px solid #e2e8f0;border-radius:12px;">
                        ${replies.length ? replies.map((r) => `
                            <div style="padding:9px 11px;border-radius:10px;background:#ffffff;border:1px solid #e2e8f0;">
                                <div style="display:flex;justify-content:space-between;gap:8px;font-size:11.5px;color:#64748b;margin-bottom:3px;">
                                    <span><strong style="color:#0f172a;">${esc(r.senderName || 'Support')}</strong>${r.senderRole ? ' · ' + esc(r.senderRole) : ''}</span>
                                    <span>${esc(fmtDate(r.createdAt))}</span>
                                </div>
                                <div style="white-space:pre-wrap;color:#0f172a;">${esc(r.message)}</div>
                            </div>
                        `).join('') : '<div style="color:#64748b;font-size:12.5px;">No replies yet.</div>'}
                    </div>
                </div>

                <form id="ew-tkt-pop-reply-form" style="display:flex;gap:8px;flex-wrap:wrap;">
                    <input id="ew-tkt-pop-reply-input" type="text" required placeholder="Write a reply on this ticket..." style="flex:1;min-width:200px;padding:9px 12px;border:1px solid #cbd5e1;border-radius:10px;font-size:13px;">
                    <button type="submit" style="padding:9px 16px;border:none;border-radius:10px;background:#0f172a;color:#ffffff;font-weight:700;cursor:pointer;font-size:13px;">Send Reply</button>
                </form>

                ${isAdmin ? `
                <form id="ew-tkt-pop-admin-form" style="padding:12px 14px;border-radius:12px;background:#f8fafc;border:1px solid #cbd5e1;display:grid;gap:10px;">
                    <div style="font-size:12.5px;font-weight:800;color:#0f172a;">Admin Resolution &amp; Status</div>
                    <div style="display:flex;gap:10px;flex-wrap:wrap;align-items:center;">
                        <label for="ew-tkt-pop-status" style="font-size:12.5px;font-weight:700;color:#334155;">Status:</label>
                        <select id="ew-tkt-pop-status" style="padding:7px 10px;border:1px solid #cbd5e1;border-radius:8px;font-size:13px;background:#ffffff;">
                            <option value="OPEN" ${defaultSelectStatus === 'OPEN' ? 'selected' : ''}>OPEN</option>
                            <option value="IN_PROGRESS" ${defaultSelectStatus === 'IN_PROGRESS' ? 'selected' : ''}>IN PROGRESS</option>
                            <option value="RESOLVED" ${defaultSelectStatus === 'RESOLVED' ? 'selected' : ''}>RESOLVED</option>
                            <option value="CLOSED" ${defaultSelectStatus === 'CLOSED' ? 'selected' : ''}>CLOSED</option>
                        </select>
                    </div>
                    <textarea id="ew-tkt-pop-admin-note" rows="2" placeholder="Enter resolution note visible to the user's ticket portal..." style="width:100%;box-sizing:border-box;padding:9px 11px;border:1px solid #cbd5e1;border-radius:10px;font-size:13px;resize:vertical;">${esc(t.adminResponse || 'Reviewed and resolved by Super Admin.')}</textarea>
                    <div style="display:flex;justify-content:flex-end;gap:8px;">
                        <button type="submit" style="padding:9px 16px;border:none;border-radius:10px;background:#16a34a;color:#ffffff;font-weight:700;cursor:pointer;font-size:13px;">Save Status &amp; Resolution</button>
                    </div>
                </form>` : ''}
            `;

            body.querySelector('#ew-tkt-pop-reply-form')?.addEventListener('submit', async (ev) => {
                ev.preventDefault();
                const input = body.querySelector('#ew-tkt-pop-reply-input');
                const message = (input?.value || '').trim();
                if (!message) return;
                const submitBtn = ev.target.querySelector('button[type="submit"]');
                if (submitBtn) submitBtn.disabled = true;
                try {
                    const updated = await api(`/api/platform/support/tickets/${encodeURIComponent(currentTicketId)}/reply`, {
                        method: 'POST',
                        body: JSON.stringify({ message })
                    });
                    window.dispatchEvent(new CustomEvent('ew:ticket-updated', { detail: updated }));
                    if (typeof currentOpts.onUpdated === 'function') await currentOpts.onUpdated(updated);
                    await loadAndRender();
                    setBanner('Reply sent.', false);
                } catch (err) {
                    setBanner(err.message || 'Could not send reply.', true);
                } finally {
                    if (submitBtn) submitBtn.disabled = false;
                }
            });

            body.querySelector('#ew-tkt-pop-admin-form')?.addEventListener('submit', async (ev) => {
                ev.preventDefault();
                const status = body.querySelector('#ew-tkt-pop-status')?.value || 'RESOLVED';
                const adminResponse = (body.querySelector('#ew-tkt-pop-admin-note')?.value || '').trim();
                const submitBtn = ev.target.querySelector('button[type="submit"]');
                if (submitBtn) submitBtn.disabled = true;
                try {
                    const updated = await api(`/api/platform/support/tickets/${encodeURIComponent(currentTicketId)}/status`, {
                        method: 'PATCH',
                        body: JSON.stringify({ status, adminResponse })
                    });
                    window.dispatchEvent(new CustomEvent('ew:ticket-updated', { detail: updated }));
                    if (typeof currentOpts.onUpdated === 'function') await currentOpts.onUpdated(updated);
                    await loadAndRender();
                    setBanner(`Ticket marked ${status}.`, false);
                } catch (err) {
                    setBanner(err.message || 'Could not update ticket status.', true);
                } finally {
                    if (submitBtn) submitBtn.disabled = false;
                }
            });
        } catch (err) {
            body.innerHTML = `<div style="padding:14px;border-radius:10px;background:#fee2e2;color:#991b1b;">Unable to load ticket details: ${esc(err.message)}</div>`;
        }
    }

    async function open(ticketId, opts) {
        if (!ticketId) return;
        currentTicketId = ticketId;
        currentOpts = opts || {};
        showModal();
        await loadAndRender();
    }

    function refreshIfOpen(ticketId) {
        if (modalEl && !modalEl.hidden && currentTicketId && (!ticketId || String(currentTicketId) === String(ticketId))) {
            const active = document.activeElement;
            const isTyping = active && (active.id === 'ew-tkt-pop-reply-input' || active.id === 'ew-tkt-pop-admin-note');
            if (!isTyping) {
                loadAndRender().catch(() => {});
            }
        }
    }

    window.EWTicketModal = { open, close: closeModal, refreshIfOpen };
})();
