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
        filterMode: 'ALL',
        talents: [],
        contractsByCreator: new Map(),
        threads: new Map(), // talentId -> { lastMsg, lastTime, unread, messages }
        attachedFile: null
    };

    function isCreatorOnline(t) {
        if (!t) return false;
        if (typeof t.isOnline === 'boolean') return t.isOnline;
        if (typeof t.online === 'boolean') return t.online;
        return String(t.availabilityStatus || 'AVAILABLE').toUpperCase() !== 'UNAVAILABLE';
    }

    function fmtDateSeparator(raw) {
        if (!raw) return '';
        const d = new Date(String(raw).replace(' ', 'T'));
        if (Number.isNaN(d.getTime())) return String(raw).slice(0, 10);
        const now = new Date();
        const yest = new Date(now);
        yest.setDate(now.getDate() - 1);
        if (d.toDateString() === now.toDateString()) return 'Today';
        if (d.toDateString() === yest.toDateString()) return 'Yesterday';
        return d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
    }

    function linkifyEscaped(str) {
        return esc(str).replace(/(https?:\/\/[^\s<]+)/g, '<a href="$1" target="_blank" rel="noopener noreferrer" style="color:inherit;text-decoration:underline">$1</a>');
    }

    function renderMessageContent(rawText) {
        const text = String(rawText || '');
        const attachMatch = text.match(/📎\s*\[Attachment:\s*([^\]]+)\]/);
        if (!attachMatch) {
            return `<div style="white-space:pre-wrap">${linkifyEscaped(text)}</div>`;
        }
        const cleaned = text.replace(attachMatch[0], '').trim();
        const fileLabel = attachMatch[1].trim();
        const urlMatch = text.match(/(https?:\/\/[^\s\]]+|\/api\/[^\s\]]+|data:image\/[^\s\]]+)/i);
        const isImage = /\.(png|jpe?g|webp|gif)(\b|\?|$)/i.test(fileLabel) || (urlMatch && /^data:image\//i.test(urlMatch[0]));
        const previewImg = isImage && urlMatch
            ? `<img src="${esc(urlMatch[0])}" alt="${esc(fileLabel)}" style="max-width:220px;max-height:160px;border-radius:8px;margin-top:6px;display:block;object-fit:cover">`
            : '';
        return `
            ${cleaned ? `<div style="white-space:pre-wrap">${linkifyEscaped(cleaned)}</div>` : ''}
            ${previewImg}
            <div class="msg-doc-card">
                <div class="msg-doc-ico">${isImage ? '🖼' : '📄'}</div>
                <div style="min-width:0;flex:1">
                    <div style="font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(fileLabel)}</div>
                    <div style="font-size:10.5px;opacity:.75">${isImage ? 'Image attachment' : 'Campaign brief / document'}</div>
                </div>
            </div>
        `;
    }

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
        const emojiBtn = $('#msgEmojiBtn');
        const viewCt = $('#msgViewContractBtn');
        const createMs = $('#msgCreateMilestoneBtn');
        const moreBtn = $('#msgMoreBtn');
        if (ta) ta.disabled = !enabled;
        if (attachBtn) attachBtn.disabled = !enabled;
        if (emojiBtn) emojiBtn.disabled = !enabled;
        if (viewCt) viewCt.disabled = !enabled;
        if (createMs) createMs.disabled = !enabled;
        if (moreBtn) moreBtn.disabled = !enabled;
        $$('.msg-chip').forEach((c) => { c.disabled = !enabled; });
        syncSendButton();
    }

    function renderConversationList() {
        const box = $('#msgConvList');
        if (!box) return;
        const q = (state.searchQuery || '').trim().toLowerCase();

        const items = (state.talents || []).filter((t) => {
            const id = String(t.id);
            const ct = state.contractsByCreator.get(id) || state.contractsByCreator.get(String(t.fullName || '').toLowerCase());
            const thread = state.threads.get(id);
            if (state.filterMode === 'UNREAD' && !thread?.unread) return false;
            if (state.filterMode === 'CONTRACTED' && !ct) return false;
            if (!q) return true;
            const tag = ct?.contractCode || '';
            return `${t.fullName || ''} ${t.category || ''} ${t.city || ''} ${tag}`.toLowerCase().includes(q);
        });

        if (!items.length) {
            const emptyMsg = state.searchQuery
                ? `No creators match "${esc(state.searchQuery)}".`
                : 'No conversations yet — start by inviting a creator to collaborate';
            box.innerHTML = `<div class="muted" style="font-size:12.5px;padding:20px 14px;text-align:center;display:grid;gap:10px;justify-items:center">
                <span>${emptyMsg}</span>
                ${!state.searchQuery ? '<button type="button" class="button" style="padding:7px 14px;font-size:12px" onclick="window.ewBrandPortal?.setPage?.(\'talents\')">Invite Creator</button>' : ''}
            </div>`;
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
            const unreadCount = Number(thread?.unreadCount || (thread?.unread ? 1 : 0));
            const unread = unreadCount > 0;
            const photoUrl = t.profilePhotoUrl || t.photoUrl || t.avatarUrl || '';
            const avStyle = photoUrl ? '' : pastelThemes[idx % pastelThemes.length];
            const initText = esc(initials(t.fullName));
            const online = isCreatorOnline(t);
            const avInner = photoUrl
                ? `<img src="${esc(photoUrl)}" alt="${esc(t.fullName || 'Creator')}" onerror="this.remove()">`
                : initText;

            return `
                <button type="button" class="msg-conv-item ${active ? 'active' : ''}" data-msg-creator="${esc(id)}">
                    <div class="msg-avatar" style="${avStyle}">${avInner}<span class="msg-online-dot ${online ? '' : 'is-offline'}" aria-hidden="true"></span></div>
                    <div class="msg-conv-body">
                        <div class="msg-conv-top">
                            <span class="msg-conv-name">${esc(t.fullName || 'Creator')}</span>
                            <span class="msg-conv-time">${esc(time)}</span>
                        </div>
                        <div class="msg-conv-snip">${esc(secondLine)}</div>
                    </div>
                    ${unread ? `<span class="msg-unread-badge" title="${unreadCount} unread">${unreadCount}</span>` : ''}
                </button>
            `;
        }).join('');

        box.querySelectorAll('[data-msg-creator]').forEach((btn) => {
            btn.onclick = () => selectCreator(btn.dataset.msgCreator, true);
        });
    }

    function updateActiveHeader(talent) {
        const av = $('#msgActiveAvatar');
        const nameEl = $('#msgActiveName');
        const statusEl = $('#msgActiveStatus');
        const onlinePill = $('#msgActiveOnlinePill');
        if (!talent) {
            if (av) av.textContent = 'C';
            if (nameEl) nameEl.textContent = 'Select a creator';
            if (statusEl) statusEl.textContent = 'Choose a conversation on the left to start chatting';
            if (onlinePill) onlinePill.hidden = true;
            return;
        }
        const ct = state.contractsByCreator.get(String(talent.id)) || state.contractsByCreator.get(String(talent.fullName || '').toLowerCase());
        const photoUrl = talent.profilePhotoUrl || talent.photoUrl || talent.avatarUrl || '';
        const online = isCreatorOnline(talent);
        if (av) {
            av.innerHTML = (photoUrl
                ? `<img src="${esc(photoUrl)}" alt="${esc(talent.fullName || 'Creator')}" onerror="this.textContent='${esc(initials(talent.fullName))}'">`
                : esc(initials(talent.fullName)))
                + `<span class="msg-online-dot ${online ? '' : 'is-offline'}" aria-hidden="true"></span>`;
        }
        if (nameEl) nameEl.textContent = talent.fullName || 'Creator';
        if (statusEl) {
            const parts = [talent.category || 'Creator'];
            if (talent.city) parts.push(talent.city);
            if (ct?.contractCode) parts.push(`Contract: ${ct.contractCode}`);
            statusEl.textContent = parts.join(' · ');
        }
        if (onlinePill) {
            onlinePill.hidden = false;
            onlinePill.className = `msg-status-pill${online ? '' : ' is-offline'}`;
            const lastSeenStr = talent.lastSeenAt ? `Last seen ${fmtShortTime(talent.lastSeenAt)}` : 'Offline';
            onlinePill.textContent = online ? '● Online' : `● ${lastSeenStr}`;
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

            if (list.length) {
                let lastDateLabel = '';
                box.innerHTML = list.map((m) => {
                    const dateLabel = fmtDateSeparator(m.sentAt);
                    const sepHtml = dateLabel && dateLabel !== lastDateLabel
                        ? `<div class="msg-date-sep"><span>${esc(dateLabel)}</span></div>`
                        : '';
                    lastDateLabel = dateLabel || lastDateLabel;
                    const isBrand = m.senderType === 'BRAND';
                    const timeStr = m.sentAt
                        ? new Date(String(m.sentAt).replace(' ', 'T')).toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit' })
                        : '';
                    const readTick = isBrand ? `<span>${m.isRead ? '✓✓ Read' : '✓✓ Delivered'}</span>` : '';
                    return `${sepHtml}
                        <div class="bubble ${isBrand ? 'brand-msg' : ''}">
                            ${renderMessageContent(m.message)}
                            <small><span>${isBrand ? 'You' : 'Creator'} · ${esc(timeStr)}</span>${readTick}</small>
                        </div>`;
                }).join('');
            } else {
                box.innerHTML = '<div class="empty" style="margin:auto">No messages yet. Use a quick-reply chip below or type a message to start!</div>';
            }
            box.scrollTop = box.scrollHeight;
            if (statusEl) statusEl.textContent = '';
        } catch (err) {
            if (statusEl) statusEl.textContent = err.message;
        }
    }

    async function selectCreator(id, openMobileChat = false) {
        state.activeId = String(id || '');
        const talent = state.talents.find((t) => String(t.id) === state.activeId) || null;
        if (openMobileChat && $('#msgShell')) {
            $('#msgShell').classList.add('has-mobile-chat');
        }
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
                const unreadCnt = list.filter((m) => m.senderType !== 'BRAND' && !m.isRead).length || ((isCreatorLast && id !== state.activeId) || (badgeCount > 0 && idx === 0 && !state.activeId && Boolean(last)) ? 1 : 0);
                state.threads.set(id, {
                    lastMsg: last?.message || '',
                    lastTime: last?.sentAt || '',
                    unread: unreadCnt > 0,
                    unreadCount: unreadCnt,
                    messages: list
                });
            } catch (_) {}
        }));
    }

    function renderConvSkeletons() {
        const box = $('#msgConvList');
        if (!box) return;
        box.innerHTML = Array.from({ length: 5 }, () => `
            <div style="display:flex;align-items:center;gap:12px;padding:13px 16px;border-bottom:1px solid #f1f5f9">
                <div class="ew-skeleton-line" style="width:42px;height:42px;border-radius:999px;flex-shrink:0"></div>
                <div style="flex:1;display:grid;gap:6px">
                    <div class="ew-skeleton-line" style="width:65%"></div>
                    <div class="ew-skeleton-line" style="width:90%;height:10px"></div>
                </div>
            </div>`).join('');
    }

    async function loadInbox(preferredId) {
        const brandId = getBrandId();
        renderConvSkeletons();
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
                await selectCreator(state.activeId, Boolean(preferredId));
            } else {
                updateActiveHeader(null);
                setComposerEnabled(false);
            }
        } catch (err) {
            const box = $('#msgConvList');
            if (box) box.innerHTML = `<div class="muted" style="padding:18px 14px;font-size:12.5px;text-align:center;display:grid;gap:8px;justify-items:center">
                <span>Could not load conversations: ${esc(err.message)}</span>
                <button type="button" class="button secondary" style="padding:6px 12px;font-size:12px" id="msgRetryBtn">Retry</button>
            </div>`;
            $('#msgRetryBtn')?.addEventListener('click', () => loadInbox(preferredId));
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

        $('#msgMobileBackBtn')?.addEventListener('click', () => {
            $('#msgShell')?.classList.remove('has-mobile-chat');
        });

        $('#msgFilterBtn')?.addEventListener('click', (e) => {
            e.stopPropagation();
            const menu = $('#msgFilterMenu');
            if (!menu) return;
            menu.hidden = !menu.hidden;
            $('#msgFilterBtn')?.setAttribute('aria-expanded', String(!menu.hidden));
            if ($('#msgMoreMenu')) $('#msgMoreMenu').hidden = true;
            if ($('#msgEmojiPicker')) $('#msgEmojiPicker').hidden = true;
        });

        $$('[data-msg-filter]').forEach((opt) => {
            opt.addEventListener('click', () => {
                state.filterMode = opt.dataset.msgFilter || 'ALL';
                $$('[data-msg-filter]').forEach((o) => o.classList.toggle('is-selected', o === opt));
                $('#msgFilterBtn')?.classList.toggle('is-active', state.filterMode !== 'ALL');
                if ($('#msgFilterMenu')) $('#msgFilterMenu').hidden = true;
                renderConversationList();
            });
        });

        $('#msgMoreBtn')?.addEventListener('click', (e) => {
            e.stopPropagation();
            const menu = $('#msgMoreMenu');
            if (!menu) return;
            menu.hidden = !menu.hidden;
            $('#msgMoreBtn')?.setAttribute('aria-expanded', String(!menu.hidden));
            if ($('#msgFilterMenu')) $('#msgFilterMenu').hidden = true;
            if ($('#msgEmojiPicker')) $('#msgEmojiPicker').hidden = true;
        });

        $('#msgMoreRefresh')?.addEventListener('click', () => {
            if ($('#msgMoreMenu')) $('#msgMoreMenu').hidden = true;
            if (state.activeId) loadChatThread(state.activeId);
        });

        $('#msgEmojiBtn')?.addEventListener('click', (e) => {
            e.stopPropagation();
            const picker = $('#msgEmojiPicker');
            if (!picker || $('#msgEmojiBtn')?.disabled) return;
            picker.hidden = !picker.hidden;
            if ($('#msgFilterMenu')) $('#msgFilterMenu').hidden = true;
            if ($('#msgMoreMenu')) $('#msgMoreMenu').hidden = true;
        });

        $$('.msg-emoji-opt').forEach((btn) => {
            btn.addEventListener('click', () => {
                const ta = $('#chatText');
                if (!ta || ta.disabled) return;
                ta.value += btn.dataset.emoji || '';
                syncSendButton();
                ta.focus();
                if ($('#msgEmojiPicker')) $('#msgEmojiPicker').hidden = true;
            });
        });

        document.addEventListener('click', () => {
            if ($('#msgFilterMenu')) $('#msgFilterMenu').hidden = true;
            if ($('#msgMoreMenu')) $('#msgMoreMenu').hidden = true;
            if ($('#msgEmojiPicker')) $('#msgEmojiPicker').hidden = true;
        });

        const renderNewChatList = () => {
            const listEl = $('#msgNewChatList');
            if (!listEl) return;
            const q = ($('#msgNewChatSearch')?.value || '').trim().toLowerCase();
            const matched = (state.talents || []).filter((t) => !q || `${t.fullName || ''} ${t.category || ''} ${t.city || ''}`.toLowerCase().includes(q));
            listEl.innerHTML = matched.length ? matched.map((t) => `
                <button type="button" class="msg-conv-item" style="border:1px solid #e2e8f0;border-radius:10px;min-height:56px;padding:10px 12px" data-new-chat-id="${esc(t.id)}">
                    <div class="msg-avatar" style="width:36px;height:36px;font-size:12px">${esc(initials(t.fullName))}</div>
                    <div class="msg-conv-body">
                        <div class="msg-conv-name">${esc(t.fullName || 'Creator')}</div>
                        <div class="msg-conv-snip">${esc([t.category || 'Creator', t.city].filter(Boolean).join(' · '))}</div>
                    </div>
                </button>`).join('') : '<div class="muted" style="text-align:center;padding:12px">No matching creators found.</div>';
            listEl.querySelectorAll('[data-new-chat-id]').forEach((b) => {
                b.onclick = () => {
                    if ($('#msgNewChatModal')) $('#msgNewChatModal').hidden = true;
                    selectCreator(b.dataset.newChatId, true);
                };
            });
        };
        $('#msgNewChatBtn')?.addEventListener('click', () => {
            if ($('#msgNewChatModal')) $('#msgNewChatModal').hidden = false;
            if ($('#msgNewChatSearch')) $('#msgNewChatSearch').value = '';
            renderNewChatList();
            $('#msgNewChatSearch')?.focus();
        });
        $('#msgNewChatClose')?.addEventListener('click', () => { if ($('#msgNewChatModal')) $('#msgNewChatModal').hidden = true; });
        $('#msgNewChatModal')?.addEventListener('click', (e) => { if (e.target.id === 'msgNewChatModal') e.currentTarget.hidden = true; });
        $('#msgNewChatSearch')?.addEventListener('input', renderNewChatList);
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
