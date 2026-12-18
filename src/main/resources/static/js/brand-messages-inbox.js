(() => {
    'use strict';

    const $ = (sel) => document.querySelector(sel);
    const $$ = (sel) => Array.from(document.querySelectorAll(sel));

    function esc(v) {
        return String(v ?? '')
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function getBrandId() {
        return window.ewBrandPortal?.getBrandId ? window.ewBrandPortal.getBrandId() : 1;
    }

    async function apiFetch(url, opts = {}) {
        const jwt = sessionStorage.getItem('ew_brand_jwt');
        const res = await fetch(url, {
            credentials: 'same-origin',
            ...opts,
            headers: {
                ...(opts.body instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
                ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}),
                ...(opts.headers || {})
            }
        });
        if (!res.ok) {
            const txt = await res.text().catch(() => '');
            let msg = `Request failed (${res.status})`;
            try {
                const j = JSON.parse(txt);
                msg = j.detail || j.message || j.error || msg;
            } catch (_) {}
            throw new Error(msg);
        }
        if (res.status === 204) return null;
        return res.json();
    }

    function initials(name) {
        const parts = String(name || 'C').trim().split(/\s+/).filter(Boolean);
        if (!parts.length) return 'C';
        if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
        return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
    }

    function fmtShortTime(raw) {
        if (!raw) return '';
        const d = new Date(String(raw).replace(' ', 'T'));
        if (Number.isNaN(d.getTime())) return String(raw).slice(0, 10);
        const now = new Date();
        if (d.toDateString() === now.toDateString()) {
            return d.toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit' });
        }
        return d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short' });
    }

    const state = {
        activeId: '',
        searchQuery: '',
        talents: [],
        contractsByCreator: new Map(),
        threads: new Map(), // talentId -> { lastMsg, lastTime, unread, messages }
        attachedFile: null
    };

    function syncSendButton() {
        const btn = $('#sendChat');
        const ta = $('#chatText');
        if (!btn || !ta) return;
        const hasTarget = Boolean(state.activeId);
        const hasContent = Boolean(ta.value.trim() || state.attachedFile);
        btn.disabled = !(hasTarget && hasContent);
    }

    function setComposerEnabled(enabled) {
        const form = $('#chatForm');
        if (form) form.hidden = !enabled;
        const ta = $('#chatText');
        const attachBtn = $('#msgAttachBtn');
        const viewCt = $('#msgViewContractBtn');
        const createMs = $('#msgCreateMilestoneBtn');
        if (ta) ta.disabled = !enabled;
        if (attachBtn) attachBtn.disabled = !enabled;
        if (viewCt) viewCt.disabled = !enabled;
        if (createMs) createMs.disabled = !enabled;
        $$('.msg-chip').forEach((c) => { c.disabled = !enabled; });
        syncSendButton();
    }

    function renderConversationList() {
        const box = $('#msgConvList');
        if (!box) return;
        const q = (state.searchQuery || '').trim().toLowerCase();

        const items = (state.talents || []).filter((t) => {
            if (!q) return true;
            const ct = state.contractsByCreator.get(String(t.id)) || state.contractsByCreator.get(String(t.fullName || '').toLowerCase());
            const tag = ct?.contractCode || '';
            return `${t.fullName || ''} ${t.category || ''} ${tag}`.toLowerCase().includes(q);
        });

        if (!items.length) {
            box.innerHTML = `<div class="muted" style="font-size:12.5px;padding:16px;text-align:center">No creators match "${esc(state.searchQuery)}".</div>`;
            return;
        }

        // Sort so conversations with messages or unread appear first
        items.sort((a, b) => {
            const ta = state.threads.get(String(a.id));
            const tb = state.threads.get(String(b.id));
            const ua = ta?.unread ? 1 : 0;
            const ub = tb?.unread ? 1 : 0;
            if (ub !== ua) return ub - ua;
            const ma = ta?.lastTime ? new Date(String(ta.lastTime).replace(' ', 'T')).getTime() : 0;
            const mb = tb?.lastTime ? new Date(String(tb.lastTime).replace(' ', 'T')).getTime() : 0;
            return mb - ma;
        });

        const pastelThemes = [
            'background:linear-gradient(135deg,#EDE9FE 0%,#DDD6FE 100%);color:#5B21B6;',
            'background:linear-gradient(135deg,#E0E7FF 0%,#C7D2FE 100%);color:#3730A3;',
            'background:linear-gradient(135deg,#FCE7F3 0%,#FBCFE8 100%);color:#9D174D;'
        ];

        box.innerHTML = items.map((t, idx) => {
            const id = String(t.id);
            const active = id === String(state.activeId);
            const ct = state.contractsByCreator.get(id) || state.contractsByCreator.get(String(t.fullName || '').toLowerCase());
            const roleSub = [t.category || 'Creator', t.specialty || t.city || ct?.contractCode].filter(Boolean).join(' • ');
            const thread = state.threads.get(id);
            const secondLine = thread?.lastMsg || roleSub || 'Start a conversation…';
            const time = fmtShortTime(thread?.lastTime);
            const unread = Boolean(thread?.unread);
            const photoUrl = t.profilePhotoUrl || t.photoUrl || t.avatarUrl || '';
            const avStyle = photoUrl ? '' : pastelThemes[idx % pastelThemes.length];
            const initText = esc(initials(t.fullName));
            const avInner = photoUrl
                ? `<img src="${esc(photoUrl)}" alt="${esc(t.fullName || 'Creator')}" onerror="this.remove()">`
                : initText;

            return `
                <button type="button" class="msg-conv-item ${active ? 'active' : ''}" data-msg-creator="${esc(id)}">
                    <div class="msg-avatar" style="${avStyle}">${avInner}<span class="msg-online-dot" aria-hidden="true"></span></div>
                    <div class="msg-conv-body">
                        <div class="msg-conv-top">
                            <span class="msg-conv-name">${esc(t.fullName || 'Creator')}</span>
                            <span class="msg-conv-time">${esc(time)}</span>
                        </div>
                        <div class="msg-conv-snip">${esc(secondLine)}</div>
                    </div>
                    ${unread ? '<span class="msg-unread-dot" title="Unread message"></span>' : ''}
                </button>
            `;
        }).join('');

        box.querySelectorAll('[data-msg-creator]').forEach((btn) => {
            btn.onclick = () => selectCreator(btn.dataset.msgCreator);
        });
    }

    function updateActiveHeader(talent) {
        const av = $('#msgActiveAvatar');
        const nameEl = $('#msgActiveName');
        const statusEl = $('#msgActiveStatus');
        if (!talent) {
            if (av) av.textContent = 'C';
            if (nameEl) nameEl.textContent = 'Select a creator';
            if (statusEl) statusEl.textContent = 'Choose a conversation on the left to start chatting';
            return;
        }
        const ct = state.contractsByCreator.get(String(talent.id)) || state.contractsByCreator.get(String(talent.fullName || '').toLowerCase());
        if (av) av.textContent = initials(talent.fullName);
        if (nameEl) nameEl.textContent = talent.fullName || 'Creator';
        if (statusEl) {
            const parts = [talent.category || 'Creator'];
            if (talent.city) parts.push(talent.city);
            if (ct?.contractCode) parts.push(`Contract: ${ct.contractCode}`);
            statusEl.textContent = parts.join(' · ');
        }
    }

    async function loadChatThread(id) {
        const box = $('#chatMessages');
        const statusEl = $('#chatMessage');
        if (!id || !box) return;
        const brandId = getBrandId();
        try {
            const messages = await apiFetch(`/api/v1/brand/${brandId}/chat/${id}`);
            const list = Array.isArray(messages) ? messages : [];
            const wasUnread = Boolean(state.threads.get(String(id))?.unread);
            const last = list[list.length - 1];
            state.threads.set(String(id), {
                lastMsg: last?.message || 'No messages yet',
                lastTime: last?.sentAt || '',
                unread: false,
                messages: list
            });
            if (wasUnread) {
                const msgEl = $('#sidebarMessageCount');
                if (msgEl) {
                    const nextVal = Math.max(0, Number(msgEl.textContent || 0) - 1);
                    msgEl.textContent = String(nextVal);
                }
                window.ewBrandPortal?.syncCollabUnreadBadge?.();
            }
            renderConversationList();

            box.innerHTML = list.length
                ? list.map((m) => `
                    <div class="bubble ${m.senderType === 'BRAND' ? 'brand-msg' : ''}">
                        <div style="white-space:pre-wrap">${esc(m.message)}</div>
                        <small>${m.senderType === 'BRAND' ? 'You' : 'Creator'} · ${esc((m.sentAt || '').replace('T', ' ').slice(0, 16))}</small>
                    </div>
                `).join('')
                : '<div class="empty" style="margin:auto">No messages yet. Use a quick-reply chip below or type a message to start!</div>';
            box.scrollTop = box.scrollHeight;
            if (statusEl) statusEl.textContent = '';
        } catch (err) {
            if (statusEl) statusEl.textContent = err.message;
        }
    }

    async function selectCreator(id) {
        state.activeId = String(id || '');
        const talent = state.talents.find((t) => String(t.id) === state.activeId) || null;
        updateActiveHeader(talent);
        setComposerEnabled(Boolean(talent));
        renderConversationList();
        if (talent) {
            await loadChatThread(state.activeId);
        }
    }

    async function preloadThreadPreviews() {
        const brandId = getBrandId();
        const badgeCount = Number($('#sidebarMessageCount')?.textContent || 0);
        const subset = state.talents.slice(0, 15);
        await Promise.all(subset.map(async (t, idx) => {
            const id = String(t.id);
            try {
                const msgs = await apiFetch(`/api/v1/brand/${brandId}/chat/${id}`);
                const list = Array.isArray(msgs) ? msgs : [];
                const last = list[list.length - 1];
                const isCreatorLast = last && last.senderType !== 'BRAND';
                state.threads.set(id, {
                    lastMsg: last?.message || '',
                    lastTime: last?.sentAt || '',
                    unread: Boolean(isCreatorLast && id !== state.activeId) || (badgeCount > 0 && idx === 0 && !state.activeId && Boolean(last)),
                    messages: list
                });
            } catch (_) {}
        }));
    }

    async function loadInbox(preferredId) {
        const brandId = getBrandId();
        try {
            const [talents, contractsRes] = await Promise.all([
                apiFetch(`/api/v1/brand/${brandId}/talents`).catch(() => []),
                apiFetch(`/api/v1/brand/${brandId}/contracts?status=ALL&q=`).catch(() => ({ contracts: [] }))
            ]);

            state.talents = Array.isArray(talents) ? talents : [];
            state.contractsByCreator.clear();
            const contracts = Array.isArray(contractsRes?.contracts) ? contractsRes.contracts : (Array.isArray(contractsRes) ? contractsRes : []);
            contracts.forEach((c) => {
                if (c.professionalUserId) state.contractsByCreator.set(String(c.professionalUserId), c);
                if (c.professionalName) state.contractsByCreator.set(String(c.professionalName).toLowerCase(), c);
            });

            await preloadThreadPreviews();

            if (preferredId && state.talents.some((t) => String(t.id) === String(preferredId))) {
                state.activeId = String(preferredId);
            } else if ((!state.activeId || !state.talents.some((t) => String(t.id) === String(state.activeId))) && state.talents.length > 0) {
                state.activeId = String(state.talents[0].id);
            } else if (!state.talents.length) {
                state.activeId = '';
            }

            renderConversationList();
            if (state.activeId) {
                await selectCreator(state.activeId);
            } else {
                updateActiveHeader(null);
                setComposerEnabled(false);
            }
        } catch (err) {
            const box = $('#msgConvList');
            if (box) box.innerHTML = `<div class="muted" style="padding:14px;font-size:12.5px">${esc(err.message)}</div>`;
        }
    }

    async function sendMessage() {
        const ta = $('#chatText');
        const statusEl = $('#chatMessage');
        const sendBtn = $('#sendChat');
        if (!ta || !state.activeId) return;

        let text = ta.value.trim();
        if (state.attachedFile) {
            const kb = Math.max(1, Math.round(state.attachedFile.size / 1024));
            const attachLine = `📎 [Attachment: ${state.attachedFile.name} (${kb} KB)]`;
            text = text ? `${text}\n\n${attachLine}` : attachLine;
        }
        if (!text) return;

        if (sendBtn) sendBtn.disabled = true;
        try {
            const brandId = getBrandId();
            await apiFetch(`/api/v1/brand/${brandId}/chat/${state.activeId}`, {
                method: 'POST',
                body: JSON.stringify({ message: text })
            });
            ta.value = '';
            clearAttachment();
            if (statusEl) statusEl.textContent = 'Message sent.';
            await loadChatThread(state.activeId);
            if (typeof window.refreshWorkspaceSummary === 'function') window.refreshWorkspaceSummary();
        } catch (err) {
            if (statusEl) statusEl.textContent = 'Could not send message: ' + err.message;
        } finally {
            syncSendButton();
        }
    }

    function clearAttachment() {
        state.attachedFile = null;
        if ($('#msgAttachInput')) $('#msgAttachInput').value = '';
        if ($('#msgAttachPreview')) $('#msgAttachPreview').hidden = true;
        if ($('#msgAttachName')) $('#msgAttachName').textContent = '';
        syncSendButton();
    }

    function bindEvents() {
        $('#msgCreatorSearch')?.addEventListener('input', (e) => {
            state.searchQuery = e.target.value || '';
            renderConversationList();
        });

        $('#chatText')?.addEventListener('input', syncSendButton);
        $('#chatText')?.addEventListener('keydown', (e) => {
            if (e.key === 'Enter' && !e.shiftKey) {
                e.preventDefault();
                if (!$('#sendChat')?.disabled) sendMessage();
            }
        });

        $('#chatForm')?.addEventListener('submit', (e) => {
            e.preventDefault();
            sendMessage();
        });

        $$('.msg-chip').forEach((chip) => {
            chip.addEventListener('click', () => {
                const ta = $('#chatText');
                if (!ta || ta.disabled) return;
                const tpl = chip.dataset.msgTpl || '';
                ta.value = ta.value.trim() ? `${ta.value.trim()}\n${tpl}` : tpl;
                syncSendButton();
                ta.focus();
            });
        });

        $('#msgAttachBtn')?.addEventListener('click', () => {
            $('#msgAttachInput')?.click();
        });

        $('#msgAttachInput')?.addEventListener('change', (e) => {
            const file = e.target.files?.[0];
            if (!file) return;
            state.attachedFile = file;
            if ($('#msgAttachName')) $('#msgAttachName').textContent = `📎 ${file.name}`;
            if ($('#msgAttachPreview')) $('#msgAttachPreview').hidden = false;
            syncSendButton();
        });

        $('#msgAttachClear')?.addEventListener('click', clearAttachment);

        $('#msgViewContractBtn')?.addEventListener('click', () => {
            if (window.ewBrandPortal?.setPage) window.ewBrandPortal.setPage('contracts');
        });

        $('#msgCreateMilestoneBtn')?.addEventListener('click', () => {
            if (window.ewBrandPortal?.setPage) window.ewBrandPortal.setPage('billing');
            setTimeout(() => { window.ewBrandBilling?.openPayModal?.(); }, 180);
        });
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', bindEvents);
    } else {
        bindEvents();
    }

    window.ewBrandInbox = {
        load: loadInbox,
        loadChat: loadChatThread,
        open: async (id, prefillText) => {
            await loadInbox(id);
            if (prefillText && $('#chatText')) {
                $('#chatText').value = prefillText;
                syncSendButton();
                $('#chatText').focus();
            }
        }
    };
})();
