(function () {
    'use strict';

    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;').replace(/'/g, '&#39;');

    async function api(url, opts) {
        const jwt = sessionStorage.getItem('ew_brand_jwt')
            || sessionStorage.getItem('ew_jwt')
            || sessionStorage.getItem('ew_pro_jwt')
            || sessionStorage.getItem('ew_actor_jwt')
            || localStorage.getItem('ew_jwt')
            || '';
        const mergedHeaders = Object.assign(
            { 'Content-Type': 'application/json' },
            jwt ? { Authorization: 'Bearer ' + jwt } : {},
            (opts && opts.headers) || {}
        );
        const res = await fetch(url, Object.assign({
            credentials: 'same-origin'
        }, opts || {}, { headers: mergedHeaders }));
        const text = await res.text();
        let data = null;
        try { data = text ? JSON.parse(text) : null; } catch (_) { data = text; }
        if (!res.ok) {
            throw new Error((data && (data.message || data.error)) || ('Request failed (' + res.status + ')'));
        }
        return data;
    }

    let me = null;
    let activeTab = 'notifications';
    let activePartnerId = null;
    let wfChatSearchQuery = '';
    let wfThreadSearchQuery = '';
    let wfLastThreadMsgs = [];
    let hubState = 'CLOSED'; // 'OPEN' | 'MINIMIZED' | 'CLOSED'
    let hasLoadedInitialTab = false;

    function mountLauncherAndDrawer() {
        if (document.getElementById('ew-shared-hub-drawer')) return;

        const drawer = document.createElement('div');
        drawer.id = 'ew-shared-hub-drawer';
        drawer.hidden = true;
        drawer.dataset.hubState = 'CLOSED';
        drawer.style.cssText = 'position:fixed;bottom:72px;right:20px;z-index:9991;width:min(460px,calc(100vw - 24px));max-height:min(76vh,calc(100vh - 156px));background:#fff;border:1px solid #e2e8f0;border-radius:16px;box-shadow:0 16px 44px rgba(15,23,42,.22);display:none;flex-direction:column;overflow:hidden;font-family:inherit;color:#0f172a;';
        drawer.innerHTML = `
            <div style="flex-shrink:0;padding:12px 16px;background:#0f172a;color:#fff;display:flex;justify-content:space-between;align-items:center;">
                <div style="min-width:0;">
                    <strong style="font-size:14px;">Entertainment World Hub</strong>
                    <div id="ew-hub-user" style="font-size:11px;color:#cbd5e1;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;"></div>
                </div>
                <div style="display:flex;align-items:center;gap:6px;flex-shrink:0;">
                    <button type="button" id="ew-hub-minimize" title="Minimize" aria-label="Minimize Hub" style="background:rgba(255,255,255,0.12);border:none;color:#fff;width:28px;height:28px;border-radius:8px;font-size:16px;line-height:1;cursor:pointer;display:grid;place-items:center;">&#8722;</button>
                    <button type="button" id="ew-hub-close" title="Close" aria-label="Close Hub" style="background:rgba(255,255,255,0.12);border:none;color:#fff;width:28px;height:28px;border-radius:8px;font-size:18px;line-height:1;cursor:pointer;display:grid;place-items:center;">&times;</button>
                </div>
            </div>
            <div style="flex-shrink:0;display:flex;align-items:center;gap:6px;padding:8px 12px;background:#f8fafc;border-bottom:1px solid #e2e8f0;overflow-x:auto;">
                <button type="button" class="ew-hub-tab" data-tab="notifications" style="padding:6px 12px;border-radius:8px;border:1px solid #cbd5e1;background:#fff;cursor:pointer;font-size:12px;font-weight:600;white-space:nowrap;line-height:1.2;flex-shrink:0;">Notifications</button>
                <button type="button" class="ew-hub-tab" data-tab="event-posts" style="padding:6px 12px;border-radius:8px;border:1px solid #cbd5e1;background:#fff;cursor:pointer;font-size:12px;font-weight:600;white-space:nowrap;line-height:1.2;flex-shrink:0;">📢 Event Posts</button>
                <button type="button" class="ew-hub-tab" data-tab="casting-posts" style="padding:6px 12px;border-radius:8px;border:1px solid #cbd5e1;background:#fff;cursor:pointer;font-size:12px;font-weight:600;white-space:nowrap;line-height:1.2;flex-shrink:0;">🎬 Casting Posts</button>
                <button type="button" class="ew-hub-tab" data-tab="disputes" style="padding:6px 12px;border-radius:8px;border:1px solid #cbd5e1;background:#fff;cursor:pointer;font-size:12px;font-weight:600;white-space:nowrap;line-height:1.2;flex-shrink:0;">⚖ Disputes &amp; Mediation <span id="ew-hub-disputes-badge" style="display:none;background:#e11d48;color:#fff;border-radius:999px;padding:1px 6px;font-size:10px;font-weight:800;margin-left:3px;">0</span></button>
                <button type="button" class="ew-hub-tab" data-tab="support" style="padding:6px 12px;border-radius:8px;border:1px solid #cbd5e1;background:#fff;cursor:pointer;font-size:12px;font-weight:600;white-space:nowrap;line-height:1.2;flex-shrink:0;">Support</button>
                <button type="button" class="ew-hub-tab" data-tab="referral" style="padding:6px 12px;border-radius:8px;border:1px solid #cbd5e1;background:#fff;cursor:pointer;font-size:12px;font-weight:600;white-space:nowrap;line-height:1.2;flex-shrink:0;">Referral</button>
            </div>
            <div id="ew-hub-status" style="flex-shrink:0;display:none;padding:8px 14px;font-size:12px;font-weight:600;"></div>
            <div id="ew-hub-body" style="padding:14px;overflow-y:auto;flex:1 1 auto;min-height:0;font-size:13px;"></div>
        `;
        document.body.appendChild(drawer);

        async function setHubState(nextState) {
            const prevState = hubState;
            hubState = nextState;
            drawer.dataset.hubState = nextState;
            if (nextState === 'OPEN') {
                document.querySelectorAll('.notif-panel.open').forEach(p => p.classList.remove('open'));
                drawer.hidden = false;
                drawer.style.display = 'flex';
                if (prevState !== 'MINIMIZED' || !hasLoadedInitialTab) {
                    hasLoadedInitialTab = true;
                    await loadActiveTab();
                }
            } else {
                drawer.hidden = true;
                drawer.style.display = 'none';
            }
        }

        document.getElementById('ew-hub-minimize').addEventListener('click', (e) => {
            e.stopPropagation();
            setHubState('MINIMIZED');
        });
        document.getElementById('ew-hub-close').addEventListener('click', (e) => {
            e.stopPropagation();
            setHubState('CLOSED');
        });
        drawer.querySelectorAll('.ew-hub-tab').forEach(t => {
            t.addEventListener('click', async (e) => {
                e.stopPropagation();
                activeTab = t.dataset.tab;
                hasLoadedInitialTab = true;
                await loadActiveTab();
            });
        });

        window.EWPlatformHub = {
            openTab: async (tab) => {
                if (tab) activeTab = tab;
                hasLoadedInitialTab = true;
                await setHubState('OPEN');
            },
            minimize: () => setHubState('MINIMIZED'),
            refreshBadge: refreshBadge
        };
    }

    function showHubMsg(msg, isErr) {
        const el = document.getElementById('ew-hub-status');
        if (!el) return;
        el.textContent = msg;
        el.style.display = 'block';
        el.style.background = isErr ? '#fee2e2' : '#dcfce7';
        el.style.color = isErr ? '#991b1b' : '#166534';
        setTimeout(() => { el.style.display = 'none'; }, 3500);
    }

    async function refreshBadge() {
        try {
            const [n, p] = await Promise.all([
                api('/api/platform/notifications/unread-count'),
                api('/api/platform/profile')
            ]);
            me = p;
            const userEl = document.getElementById('ew-hub-user');
            if (userEl) userEl.textContent = `${p.fullName} (${p.roleDisplay})`;
            const total = Number(n.unreadCount || 0);
            const badge = document.getElementById('ew-hub-badge');
            const hubBtn = document.getElementById('ew-shared-hub-btn');
            const notifTab = document.querySelector('.ew-hub-tab[data-tab="notifications"]');
            if (badge) {
                badge.textContent = String(total);
                badge.style.display = total > 0 ? 'inline-block' : 'none';
            }
            if (hubBtn) hubBtn.classList.toggle('ew-hub-blinking', total > 0);
            if (notifTab) notifTab.classList.toggle('ew-hub-tab-blinking', total > 0);
            if (!window.__ewHubNotifPoll) {
                window.__ewHubNotifPoll = setInterval(() => {
                    api('/api/platform/notifications/unread-count').then((u) => {
                        const cnt = Number((u && u.unreadCount) || 0);
                        const b = document.getElementById('ew-hub-badge');
                        const hb = document.getElementById('ew-shared-hub-btn');
                        const nt = document.querySelector('.ew-hub-tab[data-tab="notifications"]');
                        if (b) {
                            b.textContent = String(cnt);
                            b.style.display = cnt > 0 ? 'inline-block' : 'none';
                        }
                        if (hb) hb.classList.toggle('ew-hub-blinking', cnt > 0);
                        if (nt) nt.classList.toggle('ew-hub-tab-blinking', cnt > 0);
                    }).catch(() => {});
                }, 8000);
            }
            await mountProfileReferralCards();
            await refreshWorkflowChatWidget();
            refreshDisputeBadge().catch(() => {});
        } catch (_) {
            // Not logged in on this page (e.g., login screen)
        }
    }

    async function loadActiveTab() {
        const body = document.getElementById('ew-hub-body');
        if (!body) return;
        document.querySelectorAll('.ew-hub-tab').forEach(t => {
            t.style.background = t.dataset.tab === activeTab ? '#0f172a' : '#fff';
            t.style.color = t.dataset.tab === activeTab ? '#fff' : '#0f172a';
        });
        try {
            if (activeTab === 'notifications') await renderNotifications(body);
            else if (activeTab === 'event-posts') await renderEventPromoPosts(body);
            else if (activeTab === 'casting-posts') await renderCastingPromoPosts(body);
            else if (activeTab === 'disputes') await renderDisputes(body);
            else if (activeTab === 'support') await renderSupport(body);
            else if (activeTab === 'referral') await renderReferral(body);
            const drawer = document.getElementById('ew-shared-hub-drawer');
            if (drawer) {
                drawer.style.width = activeTab === 'disputes'
                    ? 'min(640px,calc(100vw - 24px))'
                    : 'min(460px,calc(100vw - 24px))';
            }
        } catch (err) {
            body.innerHTML = `<p style="color:#b91c1c;">Sign in to access shared platform features. (${esc(err.message)})</p>`;
        }
    }

    let cachedReferralData = null;
    let dashViewObserverAttached = false;

    function copyTextWithFeedback(text, onSuccess) {
        if (!text) return;
        if (navigator.clipboard && navigator.clipboard.writeText) {
            navigator.clipboard.writeText(text).then(onSuccess).catch(() => fallbackCopyText(text, onSuccess));
            return;
        }
        fallbackCopyText(text, onSuccess);
    }

    function fallbackCopyText(text, onSuccess) {
        try {
            const ta = document.createElement('textarea');
            ta.value = text;
            ta.style.position = 'fixed';
            ta.style.opacity = '0';
            document.body.appendChild(ta);
            ta.select();
            document.execCommand('copy');
            ta.remove();
            if (onSuccess) onSuccess();
        } catch (_) {}
    }

    async function renderReferralInto(container, options = {}) {
        if (!container) return;
        const data = options.data || await api('/api/platform/referral');
        cachedReferralData = data;
        const list = data.referredUsers || [];
        const compact = Boolean(options.compact);

        container.innerHTML = `
            <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;margin-bottom:10px;">
                <div>
                    <h3 style="margin:0;font-size:${compact ? '14px' : '16px'};color:#0f172a;">Referral Code &amp; Invites</h3>
                    <div style="font-size:12px;color:#64748b;">Share your unique profile referral code across Entertainment World</div>
                </div>
                <span style="padding:4px 10px;border-radius:999px;background:#eef2ff;color:#3730a3;font-size:12px;font-weight:700;">Referrals: ${esc(data.referralCount)}</span>
            </div>
            <div style="margin-bottom:12px;">
                <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:12px;">
                    <div style="font-size:11px;font-weight:700;color:#64748b;text-transform:uppercase;">Your Auto-Generated Referral Code</div>
                    <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;margin-top:6px;">
                        <strong class="ew-ref-code-val" style="font-size:18px;letter-spacing:0.06em;color:#0f172a;">${esc(data.referralCode)}</strong>
                        <button type="button" class="ew-copy-ref-btn" style="padding:5px 11px;border-radius:8px;border:1px solid #cbd5e1;background:#fff;font-size:12px;font-weight:600;cursor:pointer;">Copy</button>
                    </div>
                    <div class="ew-ref-inline-msg" style="margin-top:6px;font-size:12px;font-weight:600;display:none;"></div>
                </div>
            </div>
            <div style="font-size:12px;font-weight:700;color:#0f172a;margin-bottom:6px;">People Who Used Your Code (${list.length})</div>
            ${list.length ? `<div style="display:grid;gap:6px;">${list.map(u => `
                <div style="padding:8px 10px;border:1px solid #e2e8f0;border-radius:8px;background:#fff;display:flex;justify-content:space-between;align-items:center;gap:8px;">
                    <span style="font-weight:600;font-size:12px;">${esc(u.fullName)}</span>
                    <span style="font-size:11px;color:#64748b;">${esc(u.role)}</span>
                </div>`).join('')}</div>` : '<div style="font-size:12px;color:#64748b;">No referrals yet. Share your code!</div>'}
        `;

        const inlineMsg = container.querySelector('.ew-ref-inline-msg');
        const showInline = (msg, isErr) => {
            if (options.inHub) showHubMsg(msg, isErr);
            if (!inlineMsg) return;
            inlineMsg.textContent = msg;
            inlineMsg.style.display = 'block';
            inlineMsg.style.color = isErr ? '#b91c1c' : '#15803d';
        };

        container.querySelector('.ew-copy-ref-btn')?.addEventListener('click', () => {
            copyTextWithFeedback(data.referralCode, () => showInline('Referral code copied!', false));
        });
    }

    async function syncAllReferralViews(freshData) {
        const profileCard = document.getElementById('ew-profile-referral-card');
        if (profileCard) {
            await renderReferralInto(profileCard, { data: freshData, compact: false });
        }
        const hubBody = document.getElementById('ew-hub-body');
        if (hubBody && activeTab === 'referral' && hubState === 'OPEN') {
            await renderReferralInto(hubBody, { data: freshData, compact: true, inHub: true });
        }
    }

    async function renderReferral(body) {
        await renderReferralInto(body, { compact: true, inHub: true });
    }

    function resolveProfileReferralHost() {
        const existing = document.getElementById('ew-profile-referral-card');
        if (existing) return existing;

        const createHost = (tag, className, styleText) => {
            const el = document.createElement(tag);
            el.id = 'ew-profile-referral-card';
            if (className) el.className = className;
            if (styleText) el.style.cssText = styleText;
            return el;
        };

        // 1. Actors, Users, Investors (ew-view[data-view-panel="profile"]) & Admin (ew-view[data-view-panel="settings"])
        const ewProfile = document.querySelector('section.ew-view[data-view-panel="profile"]')
            || document.querySelector('section.ew-view[data-view-panel="settings"]');
        if (ewProfile) {
            const firstPanel = ewProfile.querySelector('.ew-panel');
            const host = createHost('div', 'ew-panel ew-section-divider', '');
            if (firstPanel && firstPanel.nextSibling) {
                ewProfile.insertBefore(host, firstPanel.nextSibling);
            } else {
                ewProfile.appendChild(host);
            }
            return host;
        }

        // 2. Vendors, Service Vendors, Events (#view-profile)
        const portalProfile = document.getElementById('view-profile');
        if (portalProfile) {
            const host = createHost('div', 'panel-card', 'margin-top:1.25rem;');
            portalProfile.appendChild(host);
            return host;
        }

        // 3. Brands (#page-company)
        const brandProfile = document.getElementById('page-company');
        if (brandProfile) {
            const host = createHost('div', 'profile-card', 'margin-top:20px;padding:22px;');
            brandProfile.appendChild(host);
            return host;
        }

        // 4. Casting Company Dashboard (#dash-view rendered dynamically by ew-dashboard.js)
        const dashView = document.getElementById('dash-view');
        if (dashView) {
            const cards = Array.from(dashView.querySelectorAll('.card'));
            const companyCard = cards.find((c) => /Company Profile/i.test(c.textContent || ''));
            if (companyCard) {
                const host = createHost('div', 'card', 'padding:22px;margin-bottom:20px;');
                companyCard.insertAdjacentElement('afterend', host);
                return host;
            }
            const hero = dashView.querySelector('.profile-hero');
            if (hero) {
                const host = createHost('div', 'card', 'padding:22px;margin-bottom:20px;');
                hero.insertAdjacentElement('afterend', host);
                return host;
            }
        }

        // 5. Influencer Dashboard (main.dashboard-page without separate #view-profile)
        const infMain = document.querySelector('main.dashboard-page');
        if (infMain && document.body?.dataset?.role === 'INFLUENCER') {
            const topbar = infMain.querySelector('.dashboard-topbar');
            const host = createHost('section', 'panel-card', 'margin-bottom:1.25rem;');
            if (topbar) topbar.insertAdjacentElement('afterend', host);
            else infMain.prepend(host);
            return host;
        }

        // 6. Studio KYC Admin Console (/admin/dashboard.html)
        const adminWrap = document.querySelector('main.admin-wrap');
        if (adminWrap) {
            const host = createHost('section', 'admin-table-card', 'padding:20px;margin-top:20px;');
            adminWrap.appendChild(host);
            return host;
        }

        return null;
    }

    async function mountProfileReferralCards() {
        if (!me) return;
        const dashView = document.getElementById('dash-view');
        if (dashView && !dashViewObserverAttached) {
            dashViewObserverAttached = true;
            const obs = new MutationObserver(() => {
                if (!document.getElementById('ew-profile-referral-card')) {
                    mountProfileReferralCards().catch(() => {});
                }
            });
            obs.observe(dashView, { childList: true });
        }
        const host = resolveProfileReferralHost();
        if (!host) return;
        if (!cachedReferralData) {
            cachedReferralData = await api('/api/platform/referral');
        }
        await renderReferralInto(host, { data: cachedReferralData, compact: false });
    }

    let wfContacts = [];
    let wfChatOpen = false;
    let wfPollTimer = null;
    let wfBgBadgeTimer = null;
    let wfActiveTab = 'chats';
    let wfChatView = 'list'; // 'list' | 'thread'
    let lastListSignature = '';
    let lastThreadSignature = '';
    let selectedCameraFile = null;

    function injectWorkflowChat3dStyles() {
        if (document.getElementById('ew-wf-chat-3d-styles')) return;
        const st = document.createElement('style');
        st.id = 'ew-wf-chat-3d-styles';
        st.textContent = `
            @keyframes ewChat3dOpen {
                0% { opacity: 0; transform: perspective(1200px) rotateX(18deg) rotateY(-8deg) translateY(28px) scale(0.88); }
                100% { opacity: 1; transform: perspective(1200px) rotateX(0deg) rotateY(0deg) translateY(0) scale(1); }
            }
            @keyframes ewMsgPop {
                0% { opacity: 0; transform: translateY(8px) scale(0.96); }
                100% { opacity: 1; transform: translateY(0) scale(1); }
            }
            @keyframes ewBtnPulse {
                0%, 100% { box-shadow: 0 10px 26px rgba(16,185,129,0.42), 0 0 0 0 rgba(16,185,129,0.45); }
                50% { box-shadow: 0 14px 32px rgba(16,185,129,0.52), 0 0 0 10px rgba(16,185,129,0); }
            }
            #ew-wf-chat-btn {
                transition: transform 0.28s cubic-bezier(0.22,1,0.36,1), box-shadow 0.28s ease !important;
                animation: ewBtnPulse 2.8s infinite;
                transform-style: preserve-3d;
            }
            #ew-wf-chat-btn:hover {
                transform: perspective(600px) translateY(-4px) rotateX(7deg) scale(1.05) !important;
            }
            #ew-wf-chat-btn:active {
                transform: perspective(600px) translateY(1px) scale(0.97) !important;
            }
            #ew-wf-chat-drawer.ew-3d-open {
                animation: ewChat3dOpen 0.36s cubic-bezier(0.22, 1, 0.36, 1) forwards;
                transform-origin: bottom right;
                transform-style: preserve-3d;
            }
            .ew-chat-bubble-row {
                animation: ewMsgPop 0.22s ease-out;
            }
            .ew-emoji-pick:hover {
                transform: scale(1.22);
                background: #e2e8f0 !important;
            }
            .ew-emoji-pick {
                transition: transform 0.14s ease, background 0.14s ease;
            }
            @keyframes ewHubNotifBlink {
                0%, 100% { box-shadow: 0 8px 24px rgba(225,29,72,0.45), 0 0 0 0 rgba(225,29,72,0.65); transform: scale(1); }
                50% { box-shadow: 0 10px 30px rgba(225,29,72,0.75), 0 0 0 10px rgba(225,29,72,0); transform: scale(1.04); background: #be123c !important; }
            }
            @keyframes ewTabNotifBlink {
                0%, 100% { box-shadow: 0 0 0 0 rgba(225,29,72,0.45); }
                50% { box-shadow: 0 0 0 5px rgba(225,29,72,0.18); border-color: #e11d48 !important; }
            }
            #ew-shared-hub-btn.ew-hub-blinking {
                animation: ewHubNotifBlink 1.25s infinite ease-in-out !important;
            }
            .ew-hub-tab.ew-hub-tab-blinking {
                animation: ewTabNotifBlink 1.25s infinite ease-in-out !important;
            }
            .ew-notif-bar-head {
                display: flex;
                justify-content: space-between;
                align-items: center;
                padding: 8px 12px;
                margin-bottom: 10px;
                border-radius: 10px;
                background: #f8fafc;
                border: 1px solid #e2e8f0;
            }
            .ew-notif-unread-pill {
                font-size: 12px;
                font-weight: 700;
                color: #0f172a;
                display: inline-flex;
                align-items: center;
                gap: 6px;
            }
            .ew-notif-unread-pill.has-unread {
                color: #be123c;
            }
            .ew-notif-readall-btn {
                padding: 5px 12px;
                border-radius: 999px;
                border: 1px solid #cbd5e1;
                background: #ffffff;
                color: #0f172a;
                cursor: pointer;
                font-size: 11.5px;
                font-weight: 700;
                transition: all 0.15s ease;
            }
            .ew-notif-readall-btn:hover {
                background: #0f172a;
                color: #ffffff;
                border-color: #0f172a;
            }
            .ew-notif-card {
                display: flex;
                gap: 10px;
                align-items: flex-start;
                border: 1px solid #e2e8f0;
                border-radius: 12px;
                padding: 11px 12px;
                margin-bottom: 8px;
                background: #ffffff;
                transition: transform 0.14s ease, box-shadow 0.14s ease;
            }
            .ew-notif-card:hover {
                transform: translateY(-1px);
                box-shadow: 0 4px 14px rgba(15, 23, 42, 0.06);
            }
            .ew-notif-card.unread {
                background: linear-gradient(135deg, #fff1f2 0%, #ffffff 70%);
                border-color: #fecdd3;
                border-left: 4px solid #e11d48;
            }
            .ew-notif-icon {
                width: 32px;
                height: 32px;
                border-radius: 9px;
                background: #f1f5f9;
                display: flex;
                align-items: center;
                justify-content: center;
                font-size: 15px;
                flex-shrink: 0;
            }
            .ew-notif-card.unread .ew-notif-icon {
                background: #ffe4e6;
            }
            .ew-notif-readone {
                font-size: 11px;
                font-weight: 700;
                padding: 3px 9px;
                border-radius: 999px;
                border: 1px solid #fecdd3;
                background: #fff1f2;
                color: #be123c;
                cursor: pointer;
                flex-shrink: 0;
            }
            .ew-notif-readone:hover {
                background: #e11d48;
                color: #ffffff;
            }
            .ew-wa-chat-row {
                display: flex;
                align-items: center;
                gap: 11px;
                padding: 11px 14px;
                background: #fff;
                border-bottom: 1px solid #f1f5f9;
                cursor: pointer;
                transition: background .15s;
            }
            .ew-wa-chat-row:hover {
                background: #f5f6f6;
            }
            .ew-wa-thread-wrap {
                display: flex;
                flex-direction: column;
                height: 100%;
                min-height: 0;
                background-color: #efeae2;
                background-image: radial-gradient(rgba(7,94,84,0.06) 1px, transparent 1px);
                background-size: 16px 16px;
            }
            .ew-wa-thread {
                flex: 1;
                overflow-y: auto;
                padding: 12px 14px;
                min-height: 0;
            }
            .ew-wa-date-sep {
                display: flex;
                justify-content: center;
                margin: 10px 0 12px;
            }
            .ew-wa-date-pill {
                background: rgba(255,255,255,0.92);
                color: #54656f;
                font-size: 11px;
                font-weight: 600;
                padding: 4px 11px;
                border-radius: 8px;
                box-shadow: 0 1px 2px rgba(11,20,26,0.13);
            }
            .ew-wa-bubble {
                max-width: 80%;
                padding: 7px 10px 6px;
                border-radius: 8px;
                color: #111b21;
                font-size: 13px;
                line-height: 1.38;
                box-shadow: 0 1px 2px rgba(11,20,26,0.13);
            }
            .ew-wa-bubble.mine {
                background: #d9fdd3;
                border-top-right-radius: 2px;
            }
            .ew-wa-bubble.theirs {
                background: #ffffff;
                border-top-left-radius: 2px;
            }
            .ew-wa-composer {
                background: #f0f2f5;
                padding: 8px 10px;
                display: flex;
                gap: 6px;
                align-items: center;
                border-top: 1px solid #e2e8f0;
            }
            .ew-wa-back-btn {
                display: inline-flex;
                align-items: center;
                padding: 5px 9px;
                border: 1px solid #cbd5e1;
                border-radius: 8px;
                background: #fff;
                color: #0f172a;
                font-weight: 700;
                font-size: 13px;
                cursor: pointer;
            }
        `;
        document.head.appendChild(st);
    }

    function ensureWorkflowChatWidgets() {
        if (getDashboardRoleHint() === 'ADMIN' || String(me?.role || '').toUpperCase() === 'ADMIN') {
            document.getElementById('ew-wf-chat-btn')?.remove();
            document.getElementById('ew-wf-chat-drawer')?.remove();
            return;
        }
        injectWorkflowChat3dStyles();
        if (document.getElementById('ew-wf-chat-btn')) return;

        const chatBtn = document.createElement('button');
        chatBtn.id = 'ew-wf-chat-btn';
        chatBtn.type = 'button';
        chatBtn.style.cssText = 'position:fixed;bottom:20px;right:176px;z-index:9990;background:linear-gradient(135deg,#059669 0%,#0f766e 100%);color:#fff;border:1px solid rgba(255,255,255,0.25);border-radius:999px;padding:11px 20px;font-weight:700;font-size:13px;cursor:pointer;display:none;align-items:center;gap:8px;backdrop-filter:blur(8px);';
        chatBtn.innerHTML = '<span style="font-size:16px;line-height:1;">💬</span><span>Chat</span><span id="ew-wf-chat-badge" style="background:#e11d48;color:#fff;border-radius:999px;padding:2px 7px;font-size:11px;display:none;">0</span>';
        document.body.appendChild(chatBtn);

        const chatDrawer = document.createElement('div');
        chatDrawer.id = 'ew-wf-chat-drawer';
        chatDrawer.hidden = true;
        chatDrawer.style.cssText = 'position:fixed;bottom:74px;right:20px;z-index:9992;width:min(440px,calc(100vw - 24px));height:min(540px,80vh);background:#fff;border:1px solid rgba(15,23,42,0.12);border-radius:18px;box-shadow:0 24px 60px rgba(15,23,42,0.28),0 6px 18px rgba(7,94,84,0.18);display:none;flex-direction:column;overflow:hidden;font-family:inherit;color:#0f172a;';
        chatDrawer.innerHTML = `
            <div style="padding:13px 16px;background:linear-gradient(135deg,#075e54 0%,#0f766e 100%);color:#fff;display:flex;justify-content:space-between;align-items:center;">
                <div>
                    <strong style="font-size:14px;display:flex;align-items:center;gap:6px;">💬 Workflow Chat <span style="font-size:10px;font-weight:700;background:rgba(187,247,208,0.2);color:#bbf7d0;padding:2px 7px;border-radius:999px;">&bull; LIVE</span></strong>
                    <div id="ew-wf-chat-sender" style="font-size:11px;color:#d1fae5;margin-top:2px;"></div>
                </div>
                <div style="display:flex;align-items:center;gap:6px;">
                    <button type="button" id="ew-wf-chat-minimize" title="Minimize" aria-label="Minimize Chat" style="background:rgba(255,255,255,0.16);border:none;color:#fff;width:28px;height:28px;border-radius:8px;font-size:16px;line-height:1;cursor:pointer;display:grid;place-items:center;">&#8722;</button>
                    <button type="button" id="ew-wf-chat-close" title="Close" aria-label="Close Chat" style="background:rgba(255,255,255,0.16);border:none;color:#fff;width:28px;height:28px;border-radius:8px;font-size:18px;line-height:1;cursor:pointer;display:grid;place-items:center;">&times;</button>
                </div>
            </div>
            <div style="display:flex;gap:6px;padding:8px 12px;background:#f8fafc;border-bottom:1px solid #e2e8f0;">
                <button type="button" class="ew-wf-tab" data-wf-tab="chats" style="flex:1;padding:6px 10px;border-radius:8px;border:1px solid #cbd5e1;background:#0f766e;color:#fff;cursor:pointer;font-size:12px;font-weight:700;">💬 Chats</button>
                <button type="button" class="ew-wf-tab" data-wf-tab="connect" style="flex:1;padding:6px 10px;border-radius:8px;border:1px solid #cbd5e1;background:#fff;color:#0f172a;cursor:pointer;font-size:12px;font-weight:700;">🤝 Mutual Connect</button>
            </div>
            <div id="ew-wf-chat-status" style="display:none;padding:7px 12px;font-size:12px;font-weight:600;"></div>
            <div id="ew-wf-chat-body" style="padding:12px;overflow-y:auto;flex:1;font-size:13px;background:#efeae2;"></div>
        `;
        document.body.appendChild(chatDrawer);

        const showChatStatus = (msg, isErr) => {
            const el = document.getElementById('ew-wf-chat-status');
            if (!el) return;
            el.textContent = msg;
            el.style.display = 'block';
            el.style.background = isErr ? '#fee2e2' : '#dcfce7';
            el.style.color = isErr ? '#991b1b' : '#166534';
            setTimeout(() => { el.style.display = 'none'; }, 3500);
        };
        const renderChatActiveTab = async () => {
            const body = document.getElementById('ew-wf-chat-body');
            if (!body) return;
            chatDrawer.querySelectorAll('.ew-wf-tab').forEach((t) => {
                const isAct = t.dataset.wfTab === wfActiveTab;
                t.style.background = isAct ? '#0f766e' : '#fff';
                t.style.color = isAct ? '#fff' : '#0f172a';
            });
            if (wfActiveTab === 'connect') {
                body.style.padding = '12px';
                body.style.overflowY = 'auto';
                body.style.background = '#f8fafc';
                try {
                    await renderMutualConnect(body, showChatStatus);
                } catch (err) {
                    body.innerHTML = `<p style="color:#b91c1c;padding:12px;">Unable to load connections. (${esc(err.message)})</p>`;
                }
            } else {
                body.style.padding = '0';
                body.style.overflowY = 'auto';
                body.style.background = '#fff';
                lastThreadSignature = '';
                try {
                    await renderMessages(body, false);
                } catch (err) {
                    body.innerHTML = `<p style="color:#b91c1c;padding:12px;">Unable to load chats. (${esc(err.message)})</p>`;
                }
            }
        };

        const setChatOpen = async (open) => {
            wfChatOpen = open;
            if (open) chatBtn.style.display = 'flex';
            chatDrawer.hidden = !open;
            chatDrawer.style.display = open ? 'flex' : 'none';
            if (open) {
                chatDrawer.classList.remove('ew-3d-open');
                void chatDrawer.offsetWidth;
                chatDrawer.classList.add('ew-3d-open');
            } else {
                chatDrawer.classList.remove('ew-3d-open');
            }
            clearInterval(wfPollTimer);
            if (open) {
                await renderChatActiveTab();
                wfPollTimer = setInterval(() => {
                    if (!wfChatOpen || wfActiveTab !== 'chats') return;
                    if (wfChatView === 'thread' && activePartnerId) {
                        loadThread(true).catch(() => {});
                    } else if (wfChatView === 'list') {
                        Promise.all([
                            api('/api/platform/messages/conversations'),
                            api('/api/platform/messages/contacts')
                        ]).then(([convos, contacts]) => {
                            const sig = JSON.stringify({
                                c: (convos || []).map(c => [c.partnerId, c.lastSentAt, c.unreadCount, c.lastRead]),
                                u: (contacts || []).map(c => c.id)
                            });
                            if (sig !== lastListSignature) {
                                lastListSignature = sig;
                                const bodyEl = document.getElementById('ew-wf-chat-body');
                                if (bodyEl) renderMessages(bodyEl, true);
                            }
                        }).catch(() => {});
                    }
                }, 2500);
            }
        };

        chatDrawer.querySelectorAll('.ew-wf-tab').forEach((t) => {
            t.addEventListener('click', async (e) => {
                e.stopPropagation();
                wfActiveTab = t.dataset.wfTab;
                if (wfActiveTab === 'chats') {
                    wfChatView = 'list';
                    activePartnerId = null;
                }
                await renderChatActiveTab();
            });
        });

        chatBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (!wfChatOpen) {
                wfActiveTab = 'chats';
                wfChatView = 'list';
                activePartnerId = null;
            }
            setChatOpen(!wfChatOpen);
        });
        document.getElementById('ew-wf-chat-minimize')?.addEventListener('click', (e) => {
            e.stopPropagation();
            setChatOpen(false);
        });
        document.getElementById('ew-wf-chat-close')?.addEventListener('click', (e) => {
            e.stopPropagation();
            setChatOpen(false);
        });

        window.EWWorkflowChat = {
            openWith: async function (partnerId) {
                const resolvedId = (partnerId && typeof partnerId === 'object')
                    ? (partnerId.id || partnerId.partnerId || partnerId.userId || null)
                    : partnerId;
                wfActiveTab = 'chats';
                await refreshWorkflowChatWidget();
                if (!wfContacts.length) {
                    wfActiveTab = 'connect';
                } else if (resolvedId) {
                    activePartnerId = resolvedId;
                    wfChatView = 'thread';
                } else {
                    wfChatView = 'list';
                }
                await setChatOpen(true);
            },
            openConnect: async function () {
                wfActiveTab = 'connect';
                await setChatOpen(true);
            },
            mutualConnect: async function (target, btnEl) {
                const payload = (target && typeof target === 'object') ? target : { targetUserId: target };
                if (btnEl) {
                    btnEl.disabled = true;
                }
                try {
                    const res = await api('/api/platform/network/connect-entity', {
                        method: 'POST',
                        body: JSON.stringify(payload)
                    });
                    await refreshWorkflowChatWidget();
                    if (res.mutual || res.status === 'ACCEPTED') {
                        if (btnEl) {
                            btnEl.disabled = false;
                            btnEl.textContent = '🤝 Connected';
                        }
                        await window.EWWorkflowChat.openWith(res.targetUserId || payload.targetUserId);
                    } else {
                        if (btnEl) {
                            btnEl.textContent = '✓ Request Sent';
                        }
                        wfActiveTab = 'connect';
                        await setChatOpen(true);
                        showChatStatus(`Mutual connect request sent${res.targetName ? ' to ' + res.targetName : ''}!`, false);
                    }
                    syncConnectButtons().catch(() => {});
                    return res;
                } catch (err) {
                    if (btnEl) {
                        btnEl.disabled = false;
                    }
                    wfActiveTab = 'connect';
                    await setChatOpen(true);
                    showChatStatus(err.message || 'Use Mutual Connect below to connect.', true);
                    return null;
                }
            },
            syncConnectButtons: syncConnectButtons,
            refresh: refreshWorkflowChatWidget
        };
    }

    let syncConnectTimer = null;
    let isSyncingConnectButtons = false;
    async function syncConnectButtons() {
        if (isSyncingConnectButtons) return;
        const userEls = Array.from(document.querySelectorAll('[data-ew-connect-user]'));
        const talentEls = Array.from(document.querySelectorAll('[data-ew-connect-talent]'));
        const artistEls = Array.from(document.querySelectorAll('[data-ew-connect-artist]'));
        const bookingEls = Array.from(document.querySelectorAll('[data-ew-connect-booking]'));
        if (!userEls.length && !talentEls.length && !artistEls.length && !bookingEls.length) return;
        isSyncingConnectButtons = true;
        try {
            const res = await api('/api/platform/network/statuses', {
                method: 'POST',
                body: JSON.stringify({
                    userIds: userEls.map(e => Number(e.dataset.ewConnectUser)).filter(Boolean),
                    talentIds: talentEls.map(e => Number(e.dataset.ewConnectTalent)).filter(Boolean),
                    artistIds: artistEls.map(e => Number(e.dataset.ewConnectArtist)).filter(Boolean),
                    bookingIds: bookingEls.map(e => Number(e.dataset.ewConnectBooking)).filter(Boolean)
                })
            });
            const applyStatus = (el, status) => {
                let nextText = null;
                let nextDisabled = null;
                if (status === 'ACCEPTED') {
                    nextText = '🤝 Connected';
                    nextDisabled = false;
                } else if (status === 'PENDING_SENT') {
                    nextText = '✓ Request Sent';
                    nextDisabled = true;
                } else if (status === 'PENDING_RECEIVED') {
                    nextText = '🤝 Accept Connect';
                    nextDisabled = false;
                }
                if (nextText !== null && el.textContent !== nextText) {
                    el.textContent = nextText;
                }
                if (nextDisabled !== null && el.disabled !== nextDisabled) {
                    el.disabled = nextDisabled;
                }
            };
            userEls.forEach(el => applyStatus(el, res?.userStatuses?.[el.dataset.ewConnectUser]));
            talentEls.forEach(el => applyStatus(el, res?.talentStatuses?.[el.dataset.ewConnectTalent]));
            artistEls.forEach(el => applyStatus(el, res?.artistStatuses?.[el.dataset.ewConnectArtist]));
            bookingEls.forEach(el => applyStatus(el, res?.bookingStatuses?.[el.dataset.ewConnectBooking]));
        } catch (_) {
            // ignore if unauthenticated or endpoint unavailable
        } finally {
            isSyncingConnectButtons = false;
        }
    }

    async function refreshWorkflowChatWidget() {
        if (getDashboardRoleHint() === 'ADMIN' || String(me?.role || '').toUpperCase() === 'ADMIN') {
            document.getElementById('ew-wf-chat-btn')?.remove();
            document.getElementById('ew-wf-chat-drawer')?.remove();
            return;
        }
        ensureWorkflowChatWidgets();
        const chatBtn = document.getElementById('ew-wf-chat-btn');
        const chatDrawer = document.getElementById('ew-wf-chat-drawer');
        const senderEl = document.getElementById('ew-wf-chat-sender');
        const badgeEl = document.getElementById('ew-wf-chat-badge');
        if (!chatBtn || !chatDrawer) return;

        try {
            const [contacts, unread] = await Promise.all([
                api('/api/platform/messages/contacts'),
                api('/api/platform/messages/unread-count')
            ]);
            wfContacts = Array.isArray(contacts) ? contacts : [];
            if (me && senderEl) {
                senderEl.textContent = `Sending as ${me.fullName} (${me.roleDisplay})`;
            }
            const syncTriggerButtons = (enabled, unreadCnt) => {
                document.querySelectorAll('[data-ew-wf-chat-trigger]').forEach((trig) => {
                    trig.disabled = !enabled;
                    trig.style.display = enabled ? '' : 'none';
                    const b = trig.querySelector('.ew-wf-trig-badge');
                    if (b) {
                        b.textContent = String(unreadCnt || 0);
                        b.hidden = !(unreadCnt > 0);
                    }
                });
            };

            const startBgTimer = () => {
                if (wfBgBadgeTimer) return;
                wfBgBadgeTimer = setInterval(() => {
                    Promise.all([
                        api('/api/platform/messages/contacts'),
                        api('/api/platform/messages/unread-count')
                    ]).then(([cList, u]) => {
                        wfContacts = Array.isArray(cList) ? cList : [];
                        const c = Number((u && u.unreadCount) || 0);
                        const hasContacts = wfContacts.length > 0;
                        chatBtn.style.display = 'flex';
                        syncTriggerButtons(hasContacts, c);
                        const b = document.getElementById('ew-wf-chat-badge');
                        if (b) {
                            b.textContent = String(c);
                            b.style.display = c > 0 ? 'inline-block' : 'none';
                        }
                    }).catch(() => {});
                }, 8000);
            };

            if (wfContacts.length === 0) {
                chatBtn.style.display = 'flex';
                syncTriggerButtons(false, 0);
                startBgTimer();
                return;
            }
            chatBtn.style.display = 'flex';
            const cnt = Number((unread && unread.unreadCount) || 0);
            syncTriggerButtons(true, cnt);
            if (badgeEl) {
                badgeEl.textContent = String(cnt);
                badgeEl.style.display = cnt > 0 ? 'inline-block' : 'none';
            }
            startBgTimer();
        } catch (_) {
            chatBtn.style.display = 'none';
            document.querySelectorAll('[data-ew-wf-chat-trigger]').forEach((trig) => {
                trig.disabled = true;
                trig.style.display = 'none';
            });
        }
    }

    async function renderMutualConnect(body, notifyFn) {
        const toast = notifyFn || showHubMsg;
        const net = await api('/api/platform/network');
        const hasActivePass = net?.hasActivePass !== false;
        const isCastingPortal = String(me?.role || '').toUpperCase() === 'CASTING';
        const allowMemberRole = (p) => {
            if (!isCastingPortal) return true;
            const r = String(p?.role || '').toUpperCase();
            return r !== 'BRAND' && r !== 'USER';
        };
        const connections = (Array.isArray(net?.connections) ? net.connections : []).filter(allowMemberRole);
        const incoming = (Array.isArray(net?.incomingRequests) ? net.incomingRequests : []).filter(allowMemberRole);
        const outgoing = (Array.isArray(net?.outgoingRequests) ? net.outgoingRequests : []).filter(allowMemberRole);
        const discover = (Array.isArray(net?.discover) ? net.discover : []).filter(allowMemberRole);

        const passBannerHtml = hasActivePass ? '' : `
            <div style="padding:10px 12px;margin-bottom:10px;border-radius:10px;background:#fef2f2;border:1px solid #fecaca;color:#991b1b;font-size:12px;">
                <strong>🔒 Subscription Pass Required:</strong> Take a subscription pass inside your dashboard to view member details, connect, follow, or send messages.
            </div>`;

        body.innerHTML = `
            ${passBannerHtml}
            <div style="display:flex;gap:6px;margin-bottom:10px;">
                <input id="ew-mc-search" type="search" placeholder="Search people across all portals..." autocomplete="off" style="flex:1;padding:7px 10px;border:1px solid #cbd5e1;border-radius:9px;font-size:12.5px;">
                <select id="ew-mc-role" style="padding:7px 8px;border:1px solid #cbd5e1;border-radius:9px;font-size:12px;background:#fff;">
                    <option value="ALL">All Portals</option>
                    <option value="ACTOR">Actors</option>
                    <option value="INFLUENCER">Influencers</option>
                    <option value="CASTING">Casting</option>
                    ${isCastingPortal ? '' : `<option value="BRAND">Brands</option>`}
                    <option value="EVENT_MANAGEMENT">Event Organizers</option>
                    <option value="INVESTOR">Investors</option>
                    <option value="VENDOR">Vendors</option>
                    ${isCastingPortal ? '' : `<option value="USER">Users</option>`}
                </select>
            </div>
            <div id="ew-mc-results"></div>
        `;

        const mcSearch = body.querySelector('#ew-mc-search');
        const mcRole = body.querySelector('#ew-mc-role');
        const mcResults = body.querySelector('#ew-mc-results');

        const draw = (qVal = '', roleVal = 'ALL') => {
            if (!mcResults) return;
            const ql = qVal.trim().toLowerCase();
            const match = (p) => {
                const mQ = !ql || [p.fullName, p.organizationName, p.roleDisplayName, p.role, p.professionalCategory, p.city].join(' ').toLowerCase().includes(ql);
                const mR = roleVal === 'ALL' || String(p.role || '').toUpperCase() === roleVal;
                return mQ && mR;
            };
            const fIn = incoming.filter(match);
            const fConn = connections.filter(match);
            const fOut = outgoing.filter(match);
            const fDisc = discover.filter(match);

            const rowCard = (p, actionHtml) => {
                const locked = !hasActivePass || p.requiresPass;
                const inner = `
                    <div style="min-width:0;${locked ? 'filter:blur(6px);user-select:none;pointer-events:none;' : ''}">
                        <div style="font-weight:700;font-size:13px;color:#0f172a;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(p.organizationName || p.fullName)}</div>
                        <div style="font-size:11.5px;color:#64748b;">${esc(p.roleDisplayName || p.role)}${p.city ? ' • ' + esc(p.city) : ''}</div>
                    </div>
                    <div style="display:flex;gap:5px;flex-shrink:0;">${locked ? '<span style="font-size:11px;font-weight:700;color:#b91c1c;background:#fee2e2;padding:4px 8px;border-radius:8px;">🔒 Pass Required</span>' : actionHtml}</div>`;
                return `<div style="display:flex;justify-content:space-between;align-items:center;gap:10px;padding:9px 11px;border:1px solid #e2e8f0;border-radius:11px;background:#fff;margin-bottom:7px;">${inner}</div>`;
            };

            mcResults.innerHTML = `
                ${fIn.length ? `
                    <div style="margin-bottom:12px;">
                        <div style="font-size:11.5px;font-weight:800;color:#be123c;text-transform:uppercase;margin-bottom:6px;">Incoming Requests (${fIn.length})</div>
                        ${fIn.map(p => rowCard(p, `
                            <button type="button" class="ew-mc-accept" data-req-id="${p.requestId}" style="padding:5px 10px;border:none;border-radius:8px;background:#059669;color:#fff;font-weight:700;font-size:11.5px;cursor:pointer;">Accept</button>
                            <button type="button" class="ew-mc-reject" data-req-id="${p.requestId}" style="padding:5px 9px;border:1px solid #cbd5e1;border-radius:8px;background:#fff;color:#475569;font-weight:600;font-size:11.5px;cursor:pointer;">Decline</button>
                        `)).join('')}
                    </div>` : ''}

                <div style="margin-bottom:12px;">
                    <div style="font-size:11.5px;font-weight:800;color:#059669;text-transform:uppercase;margin-bottom:6px;">Mutual Connections — Chat Ready (${fConn.length})</div>
                    ${fConn.length ? fConn.map(p => rowCard(p, `
                        <button type="button" class="ew-mc-chat" data-uid="${p.id}" style="padding:5px 10px;border:none;border-radius:8px;background:#0f766e;color:#fff;font-weight:700;font-size:11.5px;cursor:pointer;">💬 Chat</button>
                    `)).join('') : '<p style="font-size:12px;color:#64748b;margin:0 0 8px;">No mutual connections yet. Send a Mutual Connect request below!</p>'}
                </div>

                ${fOut.length ? `
                    <div style="margin-bottom:12px;">
                        <div style="font-size:11.5px;font-weight:800;color:#64748b;text-transform:uppercase;margin-bottom:6px;">Pending Sent (${fOut.length})</div>
                        ${fOut.map(p => rowCard(p, `<span style="font-size:11px;color:#64748b;font-weight:600;padding:4px 8px;background:#f1f5f9;border-radius:8px;">Pending</span>`)).join('')}
                    </div>` : ''}

                <div>
                    <div style="font-size:11.5px;font-weight:800;color:#0f172a;text-transform:uppercase;margin-bottom:6px;">Discover Across All Portals (${fDisc.length})</div>
                    ${fDisc.length ? fDisc.slice(0, 30).map(p => rowCard(p, `
                        <button type="button" class="ew-mc-send" data-uid="${p.id}" style="padding:5px 10px;border:none;border-radius:8px;background:#0f172a;color:#fff;font-weight:700;font-size:11.5px;cursor:pointer;">🤝 Mutual Connect</button>
                    `)).join('') : '<p style="font-size:12px;color:#64748b;margin:0;">No other members match your filter.</p>'}
                </div>
            `;

            mcResults.querySelectorAll('.ew-mc-send').forEach(btn => {
                btn.addEventListener('click', async () => {
                    btn.disabled = true;
                    try {
                        await api(`/api/platform/network/connect/${btn.dataset.uid}`, { method: 'POST' });
                        toast('Mutual connection request sent!', false);
                        await renderMutualConnect(body, toast);
                    } catch (err) {
                        btn.disabled = false;
                        toast(err.message, true);
                    }
                });
            });

            mcResults.querySelectorAll('.ew-mc-accept').forEach(btn => {
                btn.addEventListener('click', async () => {
                    btn.disabled = true;
                    try {
                        await api(`/api/platform/network/requests/${btn.dataset.reqId}/accept`, { method: 'POST' });
                        toast('Mutual connection accepted! Added to Chats.', false);
                        await refreshWorkflowChatWidget();
                        await renderMutualConnect(body, toast);
                    } catch (err) {
                        btn.disabled = false;
                        toast(err.message, true);
                    }
                });
            });

            mcResults.querySelectorAll('.ew-mc-reject').forEach(btn => {
                btn.addEventListener('click', async () => {
                    btn.disabled = true;
                    try {
                        await api(`/api/platform/network/requests/${btn.dataset.reqId}/decline`, { method: 'POST' });
                        toast('Request declined.', false);
                        await renderMutualConnect(body, toast);
                    } catch (err) {
                        btn.disabled = false;
                        toast(err.message, true);
                    }
                });
            });

            mcResults.querySelectorAll('.ew-mc-chat').forEach(btn => {
                btn.addEventListener('click', async () => {
                    await window.EWWorkflowChat?.openWith(btn.dataset.uid);
                });
            });
        };

        mcSearch?.addEventListener('input', () => draw(mcSearch.value, mcRole?.value || 'ALL'));
        mcRole?.addEventListener('change', () => draw(mcSearch?.value || '', mcRole.value));
        draw('', 'ALL');
    }

    function getDashboardRoleHint() {
        const bodyRole = document.body?.dataset?.role;
        if (bodyRole) return String(bodyRole).trim().toUpperCase();
        if (me?.role) return String(me.role).trim().toUpperCase();
        const p = String(window.location.pathname || '').toLowerCase();
        if (p.includes('actors')) return 'ACTOR';
        if (p.includes('users')) return 'USER';
        if (p.includes('brands')) return 'BRAND';
        if (p.includes('vendors')) return 'VENDOR';
        if (p.includes('casting')) return 'CASTING';
        if (p.includes('investor')) return 'INVESTOR';
        if (p.includes('influencer')) return 'INFLUENCER';
        if (p.includes('admin')) return 'ADMIN';
        if (p.includes('events')) return 'EVENT_MANAGEMENT';
        return '';
    }

    function ensureHubPromoCardStyles() {
        if (document.getElementById('ew-hub-promo-style')) return;
        const style = document.createElement('style');
        style.id = 'ew-hub-promo-style';
        style.textContent = `
            .ew-hub-promo-card {
                position: relative;
                overflow: hidden;
                border-radius: 16px;
                padding: 14px;
                min-height: 220px;
                display: flex;
                flex-direction: column;
                gap: 6px;
                background-color: #0f172a;
                background-size: cover;
                background-position: center;
                color: #f8fafc;
                border: 1px solid rgba(255,255,255,0.16);
                box-shadow: 0 12px 28px rgba(15,23,42,0.22);
            }
            .ew-hub-promo-card.no-bg {
                background: linear-gradient(135deg, #1e1b4b 0%, #312e81 48%, #0f172a 100%);
            }
            .ew-hub-promo-card::before {
                content: "";
                position: absolute;
                inset: 0;
                pointer-events: none;
                background: linear-gradient(155deg, rgba(15,23,42,0.54) 0%, rgba(15,23,42,0.84) 55%, rgba(15,23,42,0.96) 100%);
                z-index: 0;
            }
            .ew-hub-promo-card > * { position: relative; z-index: 1; }
            .ew-hub-promo-pill {
                display: inline-flex; align-items: center; gap: 4px;
                padding: 2px 9px; border-radius: 999px; font-size: 11px; font-weight: 700;
                background: rgba(255,255,255,0.16); border: 1px solid rgba(255,255,255,0.24); color: #f8fafc;
                backdrop-filter: blur(6px);
            }
            .ew-hub-promo-pill.pin { background: rgba(251,191,36,0.24); border-color: rgba(251,191,36,0.55); color: #fde68a; }
            .ew-hub-promo-pill.rating { background: rgba(245,158,11,0.24); border-color: rgba(251,191,36,0.5); color: #fef3c7; }
            .ew-hub-promo-btn {
                padding: 5px 10px; border-radius: 8px; font-size: 12px; font-weight: 600; cursor: pointer;
                background: rgba(255,255,255,0.15); border: 1px solid rgba(255,255,255,0.25); color: #f8fafc;
            }
            .ew-hub-promo-btn:hover { background: rgba(255,255,255,0.25); }
        `;
        document.head.appendChild(style);
    }

    function buildBookMyShowUrl(movieTitle, city, explicitUrl) {
        const direct = String(explicitUrl || '').trim();
        if (/^https?:\/\/([^/]+\.)?bookmyshow\.com/i.test(direct)) return direct;
        const raw = String(movieTitle || '').trim();
        const clean = raw.replace(/\s*[—–-]\s*(official\s*)?(trailer|teaser|promo|poster|first\s*look|casting\s*call|release\s*date).*$/i, '').trim() || raw;
        if (!clean) return 'https://in.bookmyshow.com/';
        const cityStr = String(city || '').trim();
        return `https://www.google.com/search?q=${encodeURIComponent(`site:in.bookmyshow.com "${clean}"${cityStr ? ' ' + cityStr : ''} movie tickets`)}`;
    }

    function buildHubPromoPostCardHtml(p, btnPrefix, mediaMaxH) {
        const comments = Array.isArray(p.comments) ? p.comments : [];
        const avg = Number(p.avgRating || 0);
        const rCount = Number(p.ratingCount || 0);
        const bgStyle = p.backgroundImageUrl
            ? `style="background-image:url('${String(p.backgroundImageUrl).replace(/'/g, "%27")}')"`
            : '';
        const mediaHtml = p.mediaUrl
            ? (p.isVideo
                ? (/\.(mp4|webm|ogg|mov|m4v)(\?.*)?$/i.test(String(p.mediaUrl)) || String(p.mediaUrl).startsWith('/api/organizer/media/') || String(p.mediaUrl).startsWith('/uploads/')
                    ? `<video controls style="width:100%;max-height:${mediaMaxH}px;border-radius:10px;background:#000;margin-bottom:4px;" src="${esc(p.mediaUrl)}"></video>`
                    : `<div style="margin-bottom:4px;"><a href="${esc(p.mediaUrl)}" target="_blank" rel="noopener" style="font-size:12px;font-weight:700;color:#c7d2fe;">🎬 Watch Video ↗</a></div>`)
                : `<img src="${esc(p.mediaUrl)}" alt="${esc(p.title || 'Post')}" style="width:100%;max-height:${mediaMaxH}px;object-fit:cover;border-radius:10px;margin-bottom:4px;">`)
            : '';
        return `
            <article class="ew-hub-promo-card ${p.backgroundImageUrl ? '' : 'no-bg'}" ${bgStyle}>
                ${mediaHtml}
                <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                    ${p.pinned ? '<span class="ew-hub-promo-pill pin">📌 Pinned</span>' : ''}
                    <span class="ew-hub-promo-pill">${esc(p.category || 'PROMOTIONAL')}</span>
                    ${p.projectTitle ? `<span class="ew-hub-promo-pill">🎬 ${esc(p.projectTitle)}</span>` : ''}
                    <span class="ew-hub-promo-pill rating">${rCount > 0 ? `★ ${avg.toFixed(1)} (${rCount})` : '★ Rate'}</span>
                </div>
                <strong style="font-size:15px;color:#fff;text-shadow:0 2px 8px rgba(0,0,0,0.35);">${esc(p.title || 'Promotional Post')}</strong>
                <div style="font-size:11.5px;color:#cbd5e1;">By ${esc(p.companyName || p.organizerName || 'Organizer')}${p.verifiedBadge ? ' ✓' : ''}${p.city ? ' • 📍 ' + esc(p.city) : ''}${p.eventDate ? ' • 📅 ' + esc(p.eventDate) : ''}</div>
                ${p.talentSought ? `<div style="font-size:11.5px;color:#fde68a;">🎭 Talent: ${esc(p.talentSought)}</div>` : ''}
                <p style="margin:0;font-size:12.5px;color:#e2e8f0;line-height:1.45;">${esc(p.description || '')}</p>
                ${p.tags ? `<div style="font-size:11.5px;color:#a5b4fc;font-weight:700;">${esc(p.tags)}</div>` : ''}
                ${(p.ctaLabel && p.ctaLink) ? `<div><a href="${esc(p.ctaLink)}" target="_blank" rel="noopener" style="display:inline-block;padding:5px 11px;background:#6366f1;color:#fff;border-radius:8px;font-size:12px;font-weight:700;text-decoration:none;">${esc(p.ctaLabel)} ↗</a></div>` : ''}
                <div style="display:flex;gap:10px;flex-wrap:wrap;font-size:11.5px;color:#cbd5e1;padding:4px 0;">
                    <span>👍 <strong>${Number(p.likesCount || 0)}</strong> Likes</span>
                    <span>⭐ <strong>${rCount}</strong> Ratings${rCount > 0 ? ` (★ ${avg.toFixed(1)})` : ''}</span>
                    <span>💬 <strong>${comments.length}</strong> Comments</span>
                    <span>👁 <strong>${Number(p.viewsCount || 0)}</strong> Views</span>
                </div>
                <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;margin-top:auto;padding-top:6px;border-top:1px solid rgba(255,255,255,0.14);">
                    <button type="button" class="ew-hub-promo-btn ${btnPrefix}-like" data-id="${p.id}" ${p.likedByMe ? 'disabled style="opacity:0.65;cursor:not-allowed;"' : ''}>${p.likedByMe ? '👍 Liked' : '👍 Like'} (${Number(p.likesCount || 0)})</button>
                    <button type="button" class="ew-hub-promo-btn ${btnPrefix}-review" data-id="${p.id}" ${p.ratedByMe ? 'disabled style="opacity:0.65;cursor:not-allowed;"' : ''}>${p.ratedByMe ? '⭐ Rated' : '⭐ Review'} (${rCount})</button>
                    <button type="button" class="ew-hub-promo-btn ${btnPrefix}-cmt" data-id="${p.id}">💬 Comment (${comments.length})</button>
                </div>
            </article>`;
    }

    function notifyPromoPost(msg, isErr) {
        showHubMsg(msg, isErr);
        const stripStatus = document.getElementById('ew-gep-status');
        if (stripStatus) {
            stripStatus.textContent = msg;
            stripStatus.style.display = 'block';
            stripStatus.style.background = isErr ? '#fef2f2' : '#ecfdf5';
            stripStatus.style.color = isErr ? '#b91c1c' : '#047857';
            stripStatus.style.borderColor = isErr ? '#fecaca' : '#a7f3d0';
            clearTimeout(stripStatus._hideTimer);
            stripStatus._hideTimer = setTimeout(() => { stripStatus.style.display = 'none'; }, 4000);
        } else if (isErr) {
            window.alert(msg);
        }
    }

    function openHubPromoReviewDialog(postId, postTitle, onDone, apiBase = '/api/platform/event-posts') {
        const existing = document.getElementById('ew-hub-review-modal');
        if (existing) existing.remove();
        const wrap = document.createElement('div');
        wrap.id = 'ew-hub-review-modal';
        wrap.style.cssText = 'position:fixed;inset:0;background:rgba(15,23,42,0.62);z-index:10050;display:flex;align-items:center;justify-content:center;padding:16px;';
        wrap.innerHTML = `
            <div style="background:#fff;color:#0f172a;border-radius:14px;padding:18px;width:min(420px,100%);box-shadow:0 20px 50px rgba(15,23,42,0.3);display:grid;gap:12px;">
                <div style="display:flex;justify-content:space-between;align-items:center;">
                    <strong style="font-size:15px;">⭐ Review: ${esc(postTitle || 'Promotional Post')}</strong>
                    <button type="button" id="ew-hrm-close" style="border:none;background:none;font-size:18px;cursor:pointer;">✕</button>
                </div>
                <form id="ew-hrm-form" style="display:grid;gap:10px;">
                    <label style="font-size:12px;font-weight:700;">Rating
                        <select id="ew-hrm-rating" style="width:100%;height:36px;margin-top:4px;border:1px solid #cbd5e1;border-radius:8px;padding:0 8px;">
                            <option value="5">★★★★★ (5 - Excellent)</option>
                            <option value="4">★★★★☆ (4 - Very Good)</option>
                            <option value="3">★★★☆☆ (3 - Good)</option>
                            <option value="2">★★☆☆☆ (2 - Fair)</option>
                            <option value="1">★☆☆☆☆ (1 - Needs Work)</option>
                        </select>
                    </label>
                    <label style="font-size:12px;font-weight:700;">Review Comment
                        <textarea id="ew-hrm-cmt" rows="3" placeholder="Share your review..." style="width:100%;margin-top:4px;border:1px solid #cbd5e1;border-radius:8px;padding:8px;font-family:inherit;"></textarea>
                    </label>
                    <div id="ew-hrm-err" style="display:none;color:#b91c1c;font-size:12px;font-weight:600;"></div>
                    <div style="display:flex;justify-content:flex-end;gap:8px;">
                        <button type="button" id="ew-hrm-cancel" style="padding:6px 12px;border-radius:8px;border:1px solid #cbd5e1;background:#f8fafc;cursor:pointer;">Cancel</button>
                        <button type="submit" id="ew-hrm-submit" style="padding:6px 14px;border-radius:8px;border:none;background:#4338ca;color:#fff;font-weight:700;cursor:pointer;">Submit Review</button>
                    </div>
                </form>
            </div>`;
        document.body.appendChild(wrap);
        const close = () => wrap.remove();
        wrap.querySelector('#ew-hrm-close')?.addEventListener('click', close);
        wrap.querySelector('#ew-hrm-cancel')?.addEventListener('click', close);
        wrap.addEventListener('click', (ev) => { if (ev.target === wrap) close(); });
        wrap.querySelector('#ew-hrm-form')?.addEventListener('submit', async (ev) => {
            ev.preventDefault();
            const submitBtn = wrap.querySelector('#ew-hrm-submit');
            const errEl = wrap.querySelector('#ew-hrm-err');
            if (errEl) errEl.style.display = 'none';
            if (submitBtn) submitBtn.disabled = true;
            try {
                const rating = Number(wrap.querySelector('#ew-hrm-rating')?.value || 5);
                const comment = (wrap.querySelector('#ew-hrm-cmt')?.value || '').trim();
                await api(`${apiBase}/${postId}/review`, {
                    method: 'POST',
                    body: JSON.stringify({ rating, comment })
                });
                close();
                if (onDone) await onDone();
                notifyPromoPost('Review submitted!', false);
            } catch (err) {
                if (errEl) {
                    errEl.textContent = err.message || 'Could not submit review.';
                    errEl.style.display = 'block';
                }
                if (submitBtn) submitBtn.disabled = false;
            }
        });
    }

    function renderHubCommentItemsHtml(comments) {
        if (!Array.isArray(comments) || !comments.length) {
            return '<div style="color:#64748b;font-size:12.5px;padding:8px 0;">No comments yet. Be the first to comment!</div>';
        }
        return comments.map((cm) => {
            const raw = String(cm || '');
            const idx = raw.indexOf(':');
            if (idx > 0 && idx < 80) {
                return `<div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:8px 10px;font-size:12.5px;"><strong style="color:#1e293b;">👤 ${esc(raw.slice(0, idx).trim())}</strong><div style="color:#334155;margin-top:2px;">${esc(raw.slice(idx + 1).trim())}</div></div>`;
            }
            return `<div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:8px 10px;font-size:12.5px;color:#334155;">${esc(raw)}</div>`;
        }).join('');
    }

    function openHubPromoCommentDialog(post, onDone, apiBase = '/api/platform/event-posts') {
        const postId = post?.id;
        const postTitle = post?.title;
        const comments = Array.isArray(post?.comments) ? post.comments : [];
        const existing = document.getElementById('ew-hub-comment-modal');
        if (existing) existing.remove();
        const wrap = document.createElement('div');
        wrap.id = 'ew-hub-comment-modal';
        wrap.style.cssText = 'position:fixed;inset:0;background:rgba(15,23,42,0.62);z-index:10050;display:flex;align-items:center;justify-content:center;padding:16px;';
        wrap.innerHTML = `
            <div style="background:#fff;color:#0f172a;border-radius:14px;padding:18px;width:min(460px,100%);max-height:86vh;overflow-y:auto;box-shadow:0 20px 50px rgba(15,23,42,0.3);display:grid;gap:12px;">
                <div style="display:flex;justify-content:space-between;align-items:center;">
                    <strong style="font-size:15px;">💬 Comments: ${esc(postTitle || 'Event Post')}</strong>
                    <button type="button" id="ew-hcm-close" style="border:none;background:none;font-size:18px;cursor:pointer;">✕</button>
                </div>
                ${post?.commentedByMe
                    ? '<div id="ew-hcm-done" style="padding:8px 12px;border-radius:8px;background:#ecfdf5;border:1px solid #a7f3d0;color:#047857;font-size:12.5px;font-weight:600;">✓ You have already commented on this post.</div>'
                    : `<form id="ew-hcm-form" style="display:grid;gap:10px;border-bottom:1px solid #e2e8f0;padding-bottom:12px;">
                        <label style="font-size:12px;font-weight:700;">Add Your Comment
                            <textarea id="ew-hcm-txt" rows="3" required placeholder="Type your comment..." style="width:100%;margin-top:4px;border:1px solid #cbd5e1;border-radius:8px;padding:8px;font-family:inherit;"></textarea>
                        </label>
                        <div id="ew-hcm-err" style="display:none;color:#b91c1c;font-size:12px;font-weight:600;"></div>
                        <div style="display:flex;justify-content:flex-end;gap:8px;">
                            <button type="button" id="ew-hcm-cancel" style="padding:6px 12px;border-radius:8px;border:1px solid #cbd5e1;background:#f8fafc;cursor:pointer;">Close</button>
                            <button type="submit" id="ew-hcm-submit" style="padding:6px 14px;border-radius:8px;border:none;background:#4338ca;color:#fff;font-weight:700;cursor:pointer;">Post Comment</button>
                        </div>
                    </form>`}
                <div>
                    <div id="ew-hcm-count" style="font-size:12px;font-weight:700;color:#475569;margin-bottom:6px;">All Comments (${comments.length})</div>
                    <div id="ew-hcm-list" style="display:grid;gap:6px;max-height:220px;overflow-y:auto;">
                        ${renderHubCommentItemsHtml(comments)}
                    </div>
                </div>
            </div>`;
        document.body.appendChild(wrap);
        const close = () => wrap.remove();
        wrap.querySelector('#ew-hcm-close')?.addEventListener('click', close);
        wrap.querySelector('#ew-hcm-cancel')?.addEventListener('click', close);
        wrap.addEventListener('click', (ev) => { if (ev.target === wrap) close(); });
        wrap.querySelector('#ew-hcm-form')?.addEventListener('submit', async (ev) => {
            ev.preventDefault();
            const txtEl = wrap.querySelector('#ew-hcm-txt');
            const txt = (txtEl?.value || '').trim();
            if (!txt) return;
            const submitBtn = wrap.querySelector('#ew-hcm-submit');
            const errEl = wrap.querySelector('#ew-hcm-err');
            if (errEl) errEl.style.display = 'none';
            if (submitBtn) submitBtn.disabled = true;
            try {
                const updated = await api(`${apiBase}/${postId}/comment`, {
                    method: 'POST',
                    body: JSON.stringify({ comment: txt })
                });
                const nextComments = Array.isArray(updated?.comments) ? updated.comments : [...comments, txt];
                const listEl = wrap.querySelector('#ew-hcm-list');
                const cntEl = wrap.querySelector('#ew-hcm-count');
                if (listEl) {
                    listEl.innerHTML = renderHubCommentItemsHtml(nextComments);
                    listEl.scrollTop = listEl.scrollHeight;
                }
                if (cntEl) cntEl.textContent = `All Comments (${nextComments.length})`;
                const formEl = wrap.querySelector('#ew-hcm-form');
                if (formEl) {
                    formEl.outerHTML = '<div id="ew-hcm-done" style="padding:8px 12px;border-radius:8px;background:#ecfdf5;border:1px solid #a7f3d0;color:#047857;font-size:12.5px;font-weight:600;">✓ Your comment has been posted.</div>';
                }
                if (onDone) await onDone();
                notifyPromoPost('Comment posted!', false);
            } catch (err) {
                if (errEl) {
                    errEl.textContent = err.message || 'Could not post comment.';
                    errEl.style.display = 'block';
                }
                if (submitBtn) submitBtn.disabled = false;
            }
        });
    }

    function bindHubPromoPostActions(container, btnPrefix, posts, onRefresh, apiBase = '/api/platform/event-posts') {
        container.querySelectorAll(`.${btnPrefix}-like`).forEach((btn) => {
            btn.addEventListener('click', async (ev) => {
                ev.preventDefault();
                ev.stopPropagation();
                btn.disabled = true;
                try {
                    await api(`${apiBase}/${btn.dataset.id}/like`, { method: 'POST' });
                    await onRefresh();
                    notifyPromoPost('Liked post!', false);
                } catch (err) {
                    btn.disabled = false;
                    notifyPromoPost(err.message || 'Could not like post.', true);
                }
            });
        });
        container.querySelectorAll(`.${btnPrefix}-review`).forEach((btn) => {
            btn.addEventListener('click', (ev) => {
                ev.preventDefault();
                ev.stopPropagation();
                const post = posts.find((x) => String(x.id) === String(btn.dataset.id));
                openHubPromoReviewDialog(btn.dataset.id, post?.title, onRefresh, apiBase);
            });
        });
        container.querySelectorAll(`.${btnPrefix}-cmt`).forEach((btn) => {
            btn.addEventListener('click', (ev) => {
                ev.preventDefault();
                ev.stopPropagation();
                const post = posts.find((x) => String(x.id) === String(btn.dataset.id)) || { id: btn.dataset.id, comments: [] };
                openHubPromoCommentDialog(post, onRefresh, apiBase);
            });
        });
    }

    async function renderEventPromoPosts(body) {
        ensureHubPromoCardStyles();
        const roleHint = getDashboardRoleHint();
        const posts = await api('/api/platform/event-posts' + (roleHint ? '?role=' + encodeURIComponent(roleHint) : ''));
        if (!Array.isArray(posts) || !posts.length) {
            body.innerHTML = '<p style="color:#64748b;">No promotional event posts shared with your dashboard yet.</p>';
            return;
        }
        body.innerHTML = `<div style="display:grid;gap:12px;">${posts.map((p) => buildHubPromoPostCardHtml(p, 'ew-hub-ep', 180)).join('')}</div>`;
        bindHubPromoPostActions(body, 'ew-hub-ep', posts, () => renderEventPromoPosts(body), '/api/platform/event-posts');
    }

    async function renderCastingPromoPosts(body) {
        ensureHubPromoCardStyles();
        const roleHint = getDashboardRoleHint();
        const posts = await api('/api/platform/casting-posts' + (roleHint ? '?role=' + encodeURIComponent(roleHint) : ''));
        if (!Array.isArray(posts) || !posts.length) {
            body.innerHTML = '<p style="color:#64748b;">No promotional casting posts shared with your dashboard yet.</p>';
            return;
        }
        body.innerHTML = `<div style="display:grid;gap:12px;">${posts.map((p) => buildHubPromoPostCardHtml(p, 'ew-hub-cp', 180)).join('')}</div>`;
        bindHubPromoPostActions(body, 'ew-hub-cp', posts, () => renderCastingPromoPosts(body), '/api/platform/casting-posts');
    }

    function isPromoPostExpired(p) {
        if (!p || typeof p !== 'object') return false;
        const raw = String(p.eventDate || p.postDate || p.offerEndDate || '').trim().slice(0, 10);
        if (!/^\d{4}-\d{2}-\d{2}$/.test(raw)) return false;
        const now = new Date();
        const today = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
        return raw < today;
    }

    async function mountDashboardCastingPostsBanner() {
        ensureHubPromoCardStyles();
        const roleHint = getDashboardRoleHint();
        if (roleHint === 'CASTING' || window.location.pathname.toLowerCase().endsWith('/dashboard.html')) return;
        const mainEl = document.querySelector('main, .ew-main, .dashboard-page, .container');
        if (!mainEl) return;
        let posts = [];
        try {
            posts = await api('/api/platform/casting-posts' + (roleHint ? '?role=' + encodeURIComponent(roleHint) : ''));
        } catch (_) {
            return;
        }
        posts = Array.isArray(posts) ? posts.filter((p) => !isPromoPostExpired(p)) : [];
        if (!posts.length) {
            document.getElementById('ew-global-casting-posts-strip')?.remove();
            return;
        }
        let panel = document.getElementById('ew-global-casting-posts-strip');
        if (!panel) {
            panel = document.createElement('section');
            panel.id = 'ew-global-casting-posts-strip';
            panel.style.cssText = 'margin:0 0 16px;padding:14px 16px;border-radius:14px;border:1px solid #cbd5e1;background:#f8fafc;color:#0f172a;';
            const evtStrip = document.getElementById('ew-global-event-posts-strip');
            const headerEl = mainEl.querySelector(':scope > header, :scope > .top, :scope > .ew-topbar');
            if (evtStrip && evtStrip.nextSibling) {
                mainEl.insertBefore(panel, evtStrip.nextSibling);
            } else if (headerEl && headerEl.nextSibling) {
                mainEl.insertBefore(panel, headerEl.nextSibling);
            } else {
                mainEl.prepend(panel);
            }
        }
        panel.innerHTML = `
            <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;margin-bottom:10px;">
                <div>
                    <strong style="font-size:14.5px;">🎬 Casting Studio Posts (${posts.length})</strong>
                    <span style="font-size:12px;color:#64748b;margin-left:8px;">Shared by Casting Companies</span>
                </div>
                <button type="button" id="ew-gcp-toggle" style="padding:4px 10px;border-radius:8px;border:1px solid #cbd5e1;background:#fff;cursor:pointer;font-size:12px;font-weight:600;">Hide</button>
            </div>
            <div id="ew-gcp-grid" style="display:grid;grid-template-columns:repeat(auto-fill,minmax(270px,1fr));gap:12px;">
                ${posts.map((p) => buildHubPromoPostCardHtml(p, 'ew-gcp', 150)).join('')}
            </div>
        `;
        const gridEl = document.getElementById('ew-gcp-grid');
        document.getElementById('ew-gcp-toggle')?.addEventListener('click', (ev) => {
            if (!gridEl) return;
            const hidden = gridEl.style.display === 'none';
            gridEl.style.display = hidden ? 'grid' : 'none';
            ev.currentTarget.textContent = hidden ? 'Hide' : 'Show';
        });
        bindHubPromoPostActions(panel, 'ew-gcp', posts, mountDashboardCastingPostsBanner, '/api/platform/casting-posts');
    }

    let cachedBannerPosts = null;
    let cachedAdminAnnouncements = null;

    function getDismissedAnnouncementIds() {
        const key = `ew_dismissed_admin_ann_${me?.id || getDashboardRoleHint() || 'user'}`;
        try {
            const arr = JSON.parse(localStorage.getItem(key) || '[]');
            return new Set(Array.isArray(arr) ? arr.map(String) : []);
        } catch (_) {
            return new Set();
        }
    }

    function dismissAnnouncementId(id) {
        const key = `ew_dismissed_admin_ann_${me?.id || getDashboardRoleHint() || 'user'}`;
        const set = getDismissedAnnouncementIds();
        set.add(String(id));
        try { localStorage.setItem(key, JSON.stringify(Array.from(set))); } catch (_) {}
    }

    function ensureAnnouncementThemeStyles() {
        if (document.getElementById('ew-ann-adaptive-style')) return;
        const st = document.createElement('style');
        st.id = 'ew-ann-adaptive-style';
        st.textContent = `
            #ew-admin-announcements-strip.ew-ann-strip {
                --ew-ann-bg: var(--ew-card-bg, rgba(255, 255, 255, 0.88));
                --ew-ann-card-bg: var(--bg-surface, rgba(255, 255, 255, 0.94));
                --ew-ann-border: var(--ew-border, #e2e8f0);
                --ew-ann-accent: var(--accent, #5b21b6);
                --ew-ann-head: var(--ew-ink, #0f172a);
                --ew-ann-title: var(--ew-ink, #0f172a);
                --ew-ann-text: var(--ew-text-secondary, #334155);
                --ew-ann-muted: var(--ew-muted-ink, #64748b);
                --ew-ann-pill-bg: rgba(91, 33, 182, 0.12);
                --ew-ann-pill-ink: var(--accent, #5b21b6);
                margin: 0 0 16px;
                padding: 14px 16px;
                border-radius: 16px;
                border: 1px solid var(--ew-ann-border);
                border-left: 5px solid var(--ew-ann-accent);
                background: var(--ew-ann-bg);
                color: var(--ew-ann-text);
                backdrop-filter: blur(12px);
                -webkit-backdrop-filter: blur(12px);
            }
            #ew-admin-announcements-strip.ew-ann-strip[data-ew-ann-theme="ACTOR"],
            #ew-admin-announcements-strip.ew-ann-strip[data-ew-ann-theme="INFLUENCER"],
            #ew-admin-announcements-strip.ew-ann-strip[data-ew-ann-theme="USER"] {
                --ew-ann-bg: rgba(255, 250, 240, 0.84);
                --ew-ann-card-bg: rgba(255, 255, 255, 0.90);
                --ew-ann-border: rgba(185, 28, 28, 0.22);
                --ew-ann-accent: var(--a1, #b91c1c);
                --ew-ann-head: var(--head, #660d0d);
                --ew-ann-title: var(--ink, #160a0a);
                --ew-ann-text: var(--text, #271b1b);
                --ew-ann-muted: var(--muted, #3f2e2e);
                --ew-ann-pill-bg: rgba(226, 59, 59, 0.12);
                --ew-ann-pill-ink: #991b1b;
            }
            #ew-admin-announcements-strip.ew-ann-strip[data-ew-ann-theme="BRAND"] {
                --ew-ann-bg: rgba(239, 246, 255, 0.86);
                --ew-ann-card-bg: rgba(255, 255, 255, 0.92);
                --ew-ann-border: rgba(14, 165, 233, 0.28);
                --ew-ann-accent: var(--a1, #0ea5e9);
                --ew-ann-head: var(--head, #081542);
                --ew-ann-title: var(--ink, #020617);
                --ew-ann-text: var(--text, #0f172a);
                --ew-ann-muted: var(--muted, #1e293b);
                --ew-ann-pill-bg: rgba(14, 165, 233, 0.14);
                --ew-ann-pill-ink: #0369a1;
            }
            #ew-admin-announcements-strip.ew-ann-strip[data-ew-ann-theme="EVENT_MANAGEMENT"] {
                --ew-ann-bg: rgba(240, 246, 255, 0.86);
                --ew-ann-card-bg: rgba(255, 255, 255, 0.92);
                --ew-ann-border: rgba(59, 130, 246, 0.24);
                --ew-ann-accent: var(--accent, #3b82f6);
                --ew-ann-head: var(--deep, #172554);
                --ew-ann-title: var(--ink, #060d1f);
                --ew-ann-text: var(--mut, #24324a);
                --ew-ann-muted: var(--mut, #475569);
                --ew-ann-pill-bg: rgba(59, 130, 246, 0.14);
                --ew-ann-pill-ink: #1d4ed8;
            }
            #ew-admin-announcements-strip.ew-ann-strip[data-ew-ann-theme="VENDOR"] {
                --ew-ann-bg: rgba(236, 253, 245, 0.86);
                --ew-ann-card-bg: rgba(255, 255, 255, 0.94);
                --ew-ann-border: rgba(2, 132, 199, 0.24);
                --ew-ann-accent: #0284c7;
                --ew-ann-head: #0c4a6e;
                --ew-ann-title: #0f172a;
                --ew-ann-text: #334155;
                --ew-ann-muted: #475569;
                --ew-ann-pill-bg: rgba(16, 185, 129, 0.14);
                --ew-ann-pill-ink: #047857;
            }
            #ew-admin-announcements-strip.ew-ann-strip[data-ew-ann-theme="CASTING"] {
                --ew-ann-bg: rgba(250, 247, 242, 0.94);
                --ew-ann-card-bg: #ffffff;
                --ew-ann-border: rgba(217, 43, 75, 0.24);
                --ew-ann-accent: var(--crimson, #d92b4b);
                --ew-ann-head: var(--text-dark, #16151e);
                --ew-ann-title: var(--text-dark, #16151e);
                --ew-ann-text: var(--text-body, #484656);
                --ew-ann-muted: var(--text-muted, #797689);
                --ew-ann-pill-bg: var(--gold-soft, #fbf3e1);
                --ew-ann-pill-ink: #92400e;
            }
            #ew-admin-announcements-strip.ew-ann-strip[data-ew-ann-theme="INVESTOR"] {
                --ew-ann-bg: rgba(236, 253, 245, 0.88);
                --ew-ann-card-bg: rgba(255, 255, 255, 0.94);
                --ew-ann-border: rgba(16, 185, 129, 0.26);
                --ew-ann-accent: #059669;
                --ew-ann-head: #064e3b;
                --ew-ann-title: #0f172a;
                --ew-ann-text: #334155;
                --ew-ann-muted: #475569;
                --ew-ann-pill-bg: rgba(16, 185, 129, 0.14);
                --ew-ann-pill-ink: #065f46;
            }
            #ew-admin-announcements-strip .ew-ann-strip-head {
                display: flex;
                justify-content: space-between;
                align-items: center;
                gap: 10px;
                flex-wrap: wrap;
                margin-bottom: 10px;
            }
            #ew-admin-announcements-strip .ew-ann-strip-title {
                font-size: 14.5px;
                font-weight: 800;
                color: var(--ew-ann-head) !important;
            }
            #ew-admin-announcements-strip .ew-ann-list {
                display: grid;
                gap: 10px;
            }
            #ew-admin-announcements-strip .ew-ann-card {
                background: var(--ew-ann-card-bg);
                border: 1px solid var(--ew-ann-border);
                border-radius: 12px;
                padding: 12px 14px;
                display: flex;
                justify-content: space-between;
                align-items: flex-start;
                gap: 12px;
            }
            #ew-admin-announcements-strip .ew-ann-card-title {
                font-size: 13.5px;
                font-weight: 700;
                color: var(--ew-ann-title) !important;
            }
            #ew-admin-announcements-strip .ew-ann-pill {
                font-size: 11px;
                font-weight: 700;
                padding: 2px 9px;
                border-radius: 999px;
                background: var(--ew-ann-pill-bg);
                color: var(--ew-ann-pill-ink);
            }
            #ew-admin-announcements-strip .ew-ann-card-msg {
                font-size: 12.5px;
                color: var(--ew-ann-text);
                margin-top: 4px;
                line-height: 1.45;
            }
            #ew-admin-announcements-strip .ew-ann-card-time {
                font-size: 11px;
                color: var(--ew-ann-muted);
                margin-top: 4px;
            }
            #ew-admin-announcements-strip .ew-ann-dismiss-btn {
                background: transparent;
                border: 1px solid var(--ew-ann-border);
                border-radius: 8px;
                color: var(--ew-ann-muted);
                cursor: pointer;
                font-size: 12px;
                font-weight: 700;
                padding: 4px 10px;
                flex-shrink: 0;
            }
            #ew-admin-announcements-strip .ew-ann-dismiss-btn:hover {
                border-color: var(--ew-ann-accent);
                color: var(--ew-ann-head);
            }
        `;
        document.head.appendChild(st);
    }

    async function mountDashboardAdminAnnouncementsBanner(useCache) {
        ensureAnnouncementThemeStyles();
        const roleHint = getDashboardRoleHint();
        const path = String(window.location.pathname || '').toLowerCase();
        if (roleHint === 'ADMIN' || path.includes('/dashboards/admin.html')) {
            document.getElementById('ew-admin-announcements-strip')?.remove();
            return;
        }
        const mainEl = resolveEventPostsHost();
        if (!mainEl) return;
        let items = Array.isArray(cachedAdminAnnouncements) && useCache ? cachedAdminAnnouncements : null;
        if (!items || !useCache) {
            try {
                items = await api('/api/platform/announcements');
                cachedAdminAnnouncements = Array.isArray(items) ? items : [];
            } catch (_) {
                return;
            }
        }
        const dismissed = getDismissedAnnouncementIds();
        const visible = (Array.isArray(items) ? items : []).filter((a) => !dismissed.has(String(a.id)));
        const existingPanel = document.getElementById('ew-admin-announcements-strip');
        if (!visible.length) {
            existingPanel?.remove();
            return;
        }
        const themeRole = roleHint || String(visible[0]?.targetRole || 'USER').toUpperCase();
        let panel = existingPanel;
        if (!panel) {
            panel = document.createElement('section');
            panel.id = 'ew-admin-announcements-strip';
            const headerEl = mainEl.querySelector(':scope > header, :scope > .top, :scope > .ew-topbar, :scope > .dash-topbar, :scope > .profile-hero');
            if (headerEl && headerEl.nextSibling) {
                mainEl.insertBefore(panel, headerEl.nextSibling);
            } else {
                mainEl.prepend(panel);
            }
        }
        panel.className = 'ew-ann-strip';
        panel.dataset.ewAnnTheme = themeRole;
        panel.innerHTML = `
            <div class="ew-ann-strip-head">
                <strong class="ew-ann-strip-title">📣 Admin Announcements (${visible.length})</strong>
            </div>
            <div class="ew-ann-list">
                ${visible.map((a) => `
                    <div class="ew-ann-card">
                        <div style="min-width:0;flex:1;">
                            <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                                <strong class="ew-ann-card-title">${esc(a.title)}</strong>
                                <span class="ew-ann-pill">${esc(a.audience || a.targetRole || 'Portal')}</span>
                            </div>
                            <div class="ew-ann-card-msg">${esc(a.message)}</div>
                            ${a.createdAt ? `<div class="ew-ann-card-time">${esc(String(a.createdAt).replace('T', ' ').slice(0, 16))}</div>` : ''}
                        </div>
                        <button type="button" class="ew-ann-dismiss-btn" data-ew-ann-dismiss="${esc(a.id)}" title="Dismiss announcement">Dismiss</button>
                    </div>
                `).join('')}
            </div>
        `;
        panel.querySelectorAll('[data-ew-ann-dismiss]').forEach((btn) => {
            btn.addEventListener('click', () => {
                dismissAnnouncementId(btn.dataset.ewAnnDismiss);
                mountDashboardAdminAnnouncementsBanner(true);
            });
        });
    }

    function resolveEventPostsHost() {
        const main = document.querySelector('main, .ew-main, .dashboard-page');
        if (main) return main;
        const containers = Array.from(document.querySelectorAll('.container'));
        return containers.find((el) => !el.closest('header, nav')) || null;
    }

    async function mountDashboardEventPostsBanner(useCache) {
        ensureHubPromoCardStyles();
        const roleHint = getDashboardRoleHint();
        if (roleHint === 'EVENT_MANAGEMENT') return;
        const mainEl = resolveEventPostsHost();
        if (!mainEl) return;
        let posts = Array.isArray(cachedBannerPosts) && useCache ? cachedBannerPosts : [];
        if (!posts.length || !useCache) {
            try {
                posts = await api('/api/platform/event-posts' + (roleHint ? '?role=' + encodeURIComponent(roleHint) : ''));
                cachedBannerPosts = Array.isArray(posts) ? posts : [];
            } catch (_) {
                return;
            }
        }
        posts = Array.isArray(posts) ? posts.filter((p) => !isPromoPostExpired(p)) : [];
        if (!posts.length) {
            document.getElementById('ew-global-event-posts-strip')?.remove();
            return;
        }
        let panel = document.getElementById('ew-global-event-posts-strip');
        if (!panel) {
            panel = document.createElement('section');
            panel.id = 'ew-global-event-posts-strip';
            panel.style.cssText = 'margin:0 0 16px;padding:14px 16px;border-radius:14px;border:1px solid #cbd5e1;background:#f8fafc;color:#0f172a;';
            const headerEl = mainEl.querySelector(':scope > header, :scope > .top, :scope > .ew-topbar, :scope > .dash-topbar, :scope > .profile-hero');
            if (headerEl && headerEl.nextSibling) {
                mainEl.insertBefore(panel, headerEl.nextSibling);
            } else {
                mainEl.prepend(panel);
            }
        }
        panel.innerHTML = `
            <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;margin-bottom:10px;">
                <div>
                    <strong style="font-size:14.5px;">📢 Event Promotional Posts (${posts.length})</strong>
                    <span style="font-size:12px;color:#64748b;margin-left:8px;">Shared by Event Organizers</span>
                </div>
                <button type="button" id="ew-gep-toggle" style="padding:4px 10px;border-radius:8px;border:1px solid #cbd5e1;background:#fff;cursor:pointer;font-size:12px;font-weight:600;">Hide</button>
            </div>
            <div id="ew-gep-status" style="display:none;margin-bottom:10px;padding:7px 11px;border-radius:8px;border:1px solid #cbd5e1;font-size:12px;font-weight:600;"></div>
            <div id="ew-gep-grid" style="display:grid;grid-template-columns:repeat(auto-fill,minmax(270px,1fr));gap:12px;">
                ${posts.map((p) => buildHubPromoPostCardHtml(p, 'ew-gep', 150)).join('')}
            </div>
        `;
        const gridEl = document.getElementById('ew-gep-grid');
        document.getElementById('ew-gep-toggle')?.addEventListener('click', (ev) => {
            if (!gridEl) return;
            const hidden = gridEl.style.display === 'none';
            gridEl.style.display = hidden ? 'grid' : 'none';
            ev.currentTarget.textContent = hidden ? 'Hide' : 'Show';
        });
        bindHubPromoPostActions(panel, 'ew-gep', posts, mountDashboardEventPostsBanner);
    }

    async function renderNotifications(body) {
        const isAdminPage = getDashboardRoleHint() === 'ADMIN' || String(window.location.pathname || '').toLowerCase().includes('/dashboards/admin.html');
        const [data, anns] = await Promise.all([
            api('/api/platform/notifications?size=25'),
            isAdminPage ? Promise.resolve([]) : api('/api/platform/announcements').catch(() => [])
        ]);
        const items = [...(data.items || [])].sort((a, b) => Date.parse(b.createdAt || '') - Date.parse(a.createdAt || '') || (Number(b.id || 0) - Number(a.id || 0)));
        const annList = [...(Array.isArray(anns) ? anns : [])].sort((a, b) => Date.parse(b.createdAt || '') - Date.parse(a.createdAt || '') || (Number(b.id || 0) - Number(a.id || 0)));
        const fmtHubTs = (raw) => {
            if (!raw) return '';
            const s = String(raw).trim();
            const d = new Date(s.includes(' ') && !s.includes('T') ? s.replace(' ', 'T') : s);
            if (Number.isNaN(d.getTime())) return s;
            return d.toLocaleString('en-IN', { day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit', hour12: true });
        };
        const unreadCnt = Number(data.unreadCount || 0);
        const pickIcon = (title = '') => {
            const t = title.toLowerCase();
            if (t.includes('dispute') || t.includes('mediation') || t.includes('case ')) return '⚖️';
            if (t.includes('payment') || t.includes('txn')) return '💳';
            if (t.includes('quotation') || t.includes('quote')) return '📄';
            if (t.includes('enquiry') || t.includes('booking')) return '📅';
            if (t.includes('subscription') || t.includes('plan')) return '💎';
            if (t.includes('approved') || t.includes('verified')) return '✅';
            return '🔔';
        };
        body.innerHTML = `
            ${annList.length ? `
            <div style="margin-bottom:12px;padding:10px 12px;border-radius:10px;background:#eff6ff;border:1px solid #bfdbfe;">
                <div style="font-size:12px;font-weight:800;color:#1e3a8a;margin-bottom:6px;">📣 Admin Announcements (${annList.length})</div>
                <div style="display:grid;gap:8px;">
                    ${annList.map(a => `
                        <div style="background:#fff;border:1px solid #dbeafe;border-radius:8px;padding:8px 10px;">
                            <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;flex-wrap:wrap;">
                                <strong style="font-size:12.5px;color:#0f172a;">${esc(a.title)}</strong>
                                <span style="font-size:10px;font-weight:700;padding:1px 7px;border-radius:999px;background:#dbeafe;color:#1e40af;">${esc(a.audience || 'Announcement')}</span>
                            </div>
                            <div style="font-size:12px;color:#334155;margin-top:3px;line-height:1.4;">${esc(a.message)}</div>
                            ${a.createdAt ? `<div style="font-size:11px;color:#64748b;margin-top:4px;">${esc(fmtHubTs(a.createdAt))}</div>` : ''}
                        </div>
                    `).join('')}
                </div>
            </div>` : ''}
            <div class="ew-notif-bar-head">
                <span class="ew-notif-unread-pill ${unreadCnt > 0 ? 'has-unread' : ''}">
                    <span>${unreadCnt > 0 ? '🔴' : '✅'}</span>
                    <span>Unread: ${esc(unreadCnt)}</span>
                </span>
                <button type="button" id="ew-notif-readall" class="ew-notif-readall-btn">Mark All Read</button>
            </div>
            ${items.length ? items.map(n => `
                <div class="ew-notif-card ${n.read ? 'read' : 'unread'}">
                    <div class="ew-notif-icon">${pickIcon(n.title)}</div>
                    <div style="flex:1;min-width:0;">
                        <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;">
                            <strong style="font-size:13px;color:#0f172a;">${esc(n.title)}</strong>
                            ${n.read ? '<span style="font-size:11px;color:#64748b;font-weight:600;">Read</span>' : `<button type="button" class="ew-notif-readone" data-id="${n.id}">Mark Read</button>`}
                        </div>
                        <div style="font-size:12px;color:#475569;margin-top:3px;line-height:1.4;">${esc(n.message)}</div>
                        ${n.createdAt ? `<div style="font-size:11px;color:#64748b;margin-top:4px;">${esc(fmtHubTs(n.createdAt))}</div>` : ''}
                    </div>
                </div>
            `).join('') : '<p style="color:#64748b;text-align:center;padding:18px 0;">No workflow notifications yet.</p>'}
        `;
        document.getElementById('ew-notif-readall')?.addEventListener('click', async () => {
            await api('/api/platform/notifications/read-all', { method: 'POST' });
            await refreshBadge();
            await renderNotifications(body);
        });
        body.querySelectorAll('.ew-notif-readone').forEach(b => {
            b.addEventListener('click', async (ev) => {
                ev.stopPropagation();
                await api(`/api/platform/notifications/${b.dataset.id}/read`, { method: 'POST' });
                await refreshBadge();
                await renderNotifications(body);
            });
        });
        body.querySelectorAll('.ew-notif-card').forEach((card, idx) => {
            const item = items[idx];
            if (!item) return;
            card.style.cursor = 'pointer';
            card.title = 'Click to open related section';
            card.addEventListener('click', async () => {
                if (!item.read && item.id) {
                    try {
                        await api(`/api/platform/notifications/${item.id}/read`, { method: 'POST' });
                        await refreshBadge();
                    } catch (_) {}
                }
                if (window.EWPlatformHub && typeof window.EWPlatformHub.minimize === 'function') {
                    window.EWPlatformHub.minimize();
                }
                if (window.EWNotifNavigate) window.EWNotifNavigate(item);
            });
        });
    }

    const CHAT_EMOJIS = [
        '😀','😃','😄','😁','😆','😅','🤣','😂','🙂','😉','😊','😇','🥰','😍','🤩','😘',
        '😋','😜','🤪','😎','🥳','🤗','🤔','🫡','😴','😌','🥺','😢','😭','😤','🤯','😱',
        '👍','👎','👏','🙌','🤝','🙏','💪','✌️','🤞','👌','🤌','👋','🫶','❤️','🧡','💛',
        '💚','💙','💜','🖤','🤍','💖','💘','🔥','✨','🌟','💯','🎉','🎊','🏆','🥇','🎯',
        '📸','🎥','🎬','🎭','🎤','🎧','🎶','🎹','🎨','📍','📅','⏰','📄','📎','💼','✅'
    ];

    function openCameraCaptureModal(onSendCapturedFile) {
        let camStream = null;
        const modal = document.createElement('div');
        modal.id = 'ew-wf-cam-modal';
        modal.style.cssText = 'position:fixed;inset:0;z-index:10050;background:rgba(15,23,42,0.78);backdrop-filter:blur(6px);display:flex;align-items:center;justify-content:center;padding:16px;';
        modal.innerHTML = `
            <div style="background:#0f172a;color:#fff;border-radius:18px;max-width:420px;width:100%;padding:16px;box-shadow:0 24px 60px rgba(0,0,0,0.45);animation:ewChat3dOpen 0.28s ease-out;">
                <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
                    <strong style="font-size:15px;">📷 Camera Photo</strong>
                    <button type="button" class="ew-cam-close" style="background:rgba(255,255,255,0.14);border:none;color:#fff;width:28px;height:28px;border-radius:8px;font-size:18px;cursor:pointer;">&times;</button>
                </div>
                <select class="ew-cam-select" style="display:none;width:100%;margin-bottom:8px;padding:6px 10px;border-radius:8px;border:1px solid #334155;background:#1e293b;color:#fff;font-size:12px;"></select>
                <div class="ew-cam-status" style="font-size:12px;color:#cbd5e1;margin-bottom:8px;">Requesting camera access... Please allow camera permission in your browser.</div>
                <video class="ew-cam-video" autoplay playsinline muted style="width:100%;border-radius:12px;background:#000;max-height:280px;object-fit:cover;"></video>
                <canvas class="ew-cam-canvas" style="display:none;width:100%;border-radius:12px;max-height:280px;object-fit:cover;"></canvas>
                <input type="text" class="ew-cam-caption" placeholder="Add a caption (optional)..." style="display:none;width:100%;box-sizing:border-box;margin-top:10px;padding:8px 10px;border-radius:10px;border:1px solid #334155;background:#1e293b;color:#fff;font-size:13px;">
                <div class="ew-cam-err" style="display:none;color:#fca5a5;font-size:12px;margin-top:8px;"></div>
                <div style="display:flex;gap:8px;justify-content:flex-end;flex-wrap:wrap;margin-top:12px;">
                    <button type="button" class="ew-cam-retry" style="display:none;padding:8px 14px;border-radius:10px;border:1px solid #38bdf8;background:transparent;color:#38bdf8;font-weight:600;cursor:pointer;">Allow Camera</button>
                    <button type="button" class="ew-cam-fallback" style="display:none;padding:8px 14px;border-radius:10px;border:1px solid #475569;background:transparent;color:#e2e8f0;cursor:pointer;">Choose File</button>
                    <button type="button" class="ew-cam-retake" style="display:none;padding:8px 14px;border-radius:10px;border:1px solid #475569;background:transparent;color:#fff;cursor:pointer;">Retake</button>
                    <button type="button" class="ew-cam-snap" style="display:none;padding:8px 16px;border-radius:10px;border:none;background:#10b981;color:#fff;font-weight:700;cursor:pointer;">Capture Photo</button>
                    <button type="button" class="ew-cam-send" style="display:none;padding:8px 18px;border-radius:10px;border:none;background:linear-gradient(135deg,#059669,#0284c7);color:#fff;font-weight:700;cursor:pointer;">Send</button>
                </div>
            </div>
        `;
        document.body.appendChild(modal);

        const statusEl = modal.querySelector('.ew-cam-status');
        const camSelect = modal.querySelector('.ew-cam-select');
        const video = modal.querySelector('.ew-cam-video');
        const canvas = modal.querySelector('.ew-cam-canvas');
        const captionInput = modal.querySelector('.ew-cam-caption');
        const errEl = modal.querySelector('.ew-cam-err');
        const retryBtn = modal.querySelector('.ew-cam-retry');
        const fallbackBtn = modal.querySelector('.ew-cam-fallback');
        const snapBtn = modal.querySelector('.ew-cam-snap');
        const retakeBtn = modal.querySelector('.ew-cam-retake');
        const sendBtn = modal.querySelector('.ew-cam-send');

        function cleanup() {
            if (camStream) camStream.getTracks().forEach(t => t.stop());
            modal.remove();
        }
        modal.querySelector('.ew-cam-close').addEventListener('click', cleanup);

        function stopCurrentStream() {
            if (camStream) {
                camStream.getTracks().forEach(t => t.stop());
                camStream = null;
            }
        }

        async function startCamera(preferredDeviceId) {
            stopCurrentStream();
            errEl.style.display = 'none';
            retryBtn.style.display = 'none';
            fallbackBtn.style.display = 'none';
            snapBtn.style.display = 'none';
            statusEl.textContent = 'Requesting laptop camera access...';

            if (!window.isSecureContext) {
                statusEl.textContent = 'Camera requires localhost or HTTPS.';
                errEl.textContent = `Current URL (${window.location.origin}) is not a secure context. Open http://localhost:8008 to use your laptop camera.`;
                errEl.style.display = 'block';
                fallbackBtn.style.display = 'inline-block';
                return;
            }
            if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
                statusEl.textContent = 'Live camera API is unavailable in this browser.';
                fallbackBtn.style.display = 'inline-block';
                return;
            }

            try {
                const constraints = preferredDeviceId
                    ? { video: { deviceId: { exact: preferredDeviceId } }, audio: false }
                    : { video: true, audio: false };
                camStream = await navigator.mediaDevices.getUserMedia(constraints);
                video.srcObject = camStream;
                await video.play().catch(() => {});
                statusEl.textContent = 'Camera ready. Click Capture Photo when ready.';
                snapBtn.style.display = 'inline-block';

                if (navigator.mediaDevices.enumerateDevices) {
                    const devices = await navigator.mediaDevices.enumerateDevices();
                    const cams = devices.filter(d => d.kind === 'videoinput');
                    if (cams.length > 1) {
                        const activeTrack = camStream.getVideoTracks()[0];
                        const activeId = activeTrack?.getSettings?.().deviceId || preferredDeviceId || '';
                        camSelect.innerHTML = cams.map((c, idx) =>
                            `<option value="${esc(c.deviceId)}" ${c.deviceId === activeId ? 'selected' : ''}>${esc(c.label || `Camera ${idx + 1}`)}</option>`
                        ).join('');
                        camSelect.style.display = 'block';
                    }
                }
            } catch (err) {
                const code = err?.name || 'Error';
                statusEl.textContent = `Camera error (${code}).`;
                if (code === 'NotAllowedError' || code === 'PermissionDeniedError') {
                    errEl.innerHTML = 'Browser or Windows blocked camera access.<br>1) Click the <b>lock/camera icon</b> in the address bar → Allow Camera.<br>2) In Windows: <b>Settings → Privacy &amp; security → Camera</b> → turn ON Camera access &amp; "Let desktop apps access your camera".';
                } else if (code === 'NotReadableError' || code === 'TrackStartError') {
                    errEl.textContent = 'Your laptop camera is currently in use by another app or tab (e.g., Teams, Zoom, Camera app). Close that app and click Allow Camera.';
                } else if (code === 'NotFoundError' || code === 'DevicesNotFoundError') {
                    errEl.textContent = 'No camera device was found on this laptop. Check Device Manager or camera privacy switch/Fn key.';
                } else {
                    errEl.textContent = `${code}: ${err?.message || 'Unable to access camera.'}`;
                }
                errEl.style.display = 'block';
                retryBtn.style.display = 'inline-block';
                fallbackBtn.style.display = 'inline-block';
            }
        }

        camSelect?.addEventListener('change', () => {
            if (camSelect.value) startCamera(camSelect.value);
        });
        retryBtn.addEventListener('click', () => startCamera(camSelect?.value || undefined));
        fallbackBtn.addEventListener('click', () => {
            cleanup();
            const fallback = document.getElementById('ew-msg-camera-fallback');
            if (fallback) fallback.click();
        });

        snapBtn.addEventListener('click', () => {
            if (!video.videoWidth) return;
            canvas.width = video.videoWidth;
            canvas.height = video.videoHeight;
            canvas.getContext('2d').drawImage(video, 0, 0);
            video.style.display = 'none';
            canvas.style.display = 'block';
            captionInput.style.display = 'block';
            snapBtn.style.display = 'none';
            retakeBtn.style.display = 'inline-block';
            sendBtn.style.display = 'inline-block';
            statusEl.textContent = 'Photo captured! Click Send to send it in chat.';
        });

        retakeBtn.addEventListener('click', () => {
            canvas.style.display = 'none';
            captionInput.style.display = 'none';
            video.style.display = 'block';
            snapBtn.style.display = 'inline-block';
            retakeBtn.style.display = 'none';
            sendBtn.style.display = 'none';
            statusEl.textContent = 'Camera ready. Click Capture Photo when ready.';
        });

        sendBtn.addEventListener('click', () => {
            sendBtn.disabled = true;
            sendBtn.textContent = 'Sending...';
            canvas.toBlob(async (blob) => {
                if (!blob) {
                    sendBtn.disabled = false;
                    sendBtn.textContent = 'Send';
                    errEl.textContent = 'Failed to capture image.';
                    errEl.style.display = 'block';
                    return;
                }
                const file = new File([blob], `camera-photo-${Date.now()}.png`, { type: 'image/png' });
                const cap = (captionInput.value || '').trim();
                try {
                    await onSendCapturedFile(file, cap);
                    cleanup();
                } catch (err) {
                    sendBtn.disabled = false;
                    sendBtn.textContent = 'Send';
                    errEl.textContent = err.message || 'Failed to send photo.';
                    errEl.style.display = 'block';
                }
            }, 'image/png');
        });

        startCamera();
    }

    function formatChatTime(iso) {
        if (!iso) return '';
        const d = new Date(iso);
        if (Number.isNaN(d.getTime())) return '';
        return d.toLocaleString('en-IN', { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit', hour12: true });
    }

    function formatTimeLabel(iso) {
        if (!iso) return '';
        const d = new Date(iso);
        if (Number.isNaN(d.getTime())) return '';
        const now = new Date();
        const startOfToday = new Date(now.getFullYear(), now.getMonth(), now.getDate());
        const startOfTarget = new Date(d.getFullYear(), d.getMonth(), d.getDate());
        const diffDays = Math.round((startOfToday - startOfTarget) / 86400000);
        const hm = d.toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit', hour12: true });
        if (diffDays === 0) return hm;
        if (diffDays === 1) return `Yesterday, ${hm}`;
        return `${d.toLocaleDateString('en-IN', { month: 'short', day: 'numeric' })}, ${hm}`;
    }

    async function renderMessages(body, isPoll) {
        if (!body) return;
        const [convos, contacts, net] = await Promise.all([
            api('/api/platform/messages/conversations'),
            api('/api/platform/messages/contacts'),
            api('/api/platform/network').catch(() => ({ connections: [] }))
        ]);
        const contactMap = new Map((Array.isArray(contacts) ? contacts : []).map(c => [String(c.id), c]));
        (Array.isArray(net?.connections) ? net.connections : []).forEach(c => {
            if (!contactMap.has(String(c.id))) {
                contactMap.set(String(c.id), {
                    id: c.id,
                    fullName: c.fullName,
                    displayName: c.organizationName || c.fullName,
                    role: c.role,
                    roleDisplay: c.roleDisplayName || c.role,
                    city: c.city || ''
                });
            }
        });
        (Array.isArray(convos) ? convos : []).forEach(cv => {
            if (!contactMap.has(String(cv.partnerId))) {
                contactMap.set(String(cv.partnerId), {
                    id: cv.partnerId,
                    fullName: cv.partnerName,
                    displayName: cv.partnerName,
                    role: cv.partnerRole || '',
                    roleDisplay: cv.partnerRole || 'Member',
                    city: ''
                });
            }
        });
        wfContacts = Array.from(contactMap.values());
        if (!wfContacts.length) {
            body.style.padding = '16px';
            body.style.background = '#f8fafc';
            body.innerHTML = `
                <div style="background:#fff;padding:18px;border-radius:12px;border:1px solid #e2e8f0;text-align:center;">
                    <p style="color:#475569;margin:0 0 12px;line-height:1.45;">Chat is enabled once both sides accept a <strong>Mutual Connection</strong> (or have an active workflow connection).</p>
                    <button type="button" id="ew-wf-open-connect" style="padding:8px 16px;border:none;border-radius:10px;background:#075e54;color:#fff;font-weight:700;cursor:pointer;font-size:12.5px;">🤝 Mutual Connect</button>
                </div>`;
            document.getElementById('ew-wf-open-connect')?.addEventListener('click', () => {
                window.EWWorkflowChat?.openConnect();
            });
            return;
        }
        const validIds = new Set(wfContacts.map(c => String(c.id)));
        if (activePartnerId && !validIds.has(String(activePartnerId))) {
            activePartnerId = null;
        }
        const convoMap = new Map((Array.isArray(convos) ? convos : []).map(c => [String(c.partnerId), c]));
        lastListSignature = JSON.stringify({
            c: (Array.isArray(convos) ? convos : []).map(c => [c.partnerId, c.lastSentAt, c.unreadCount, c.lastRead]),
            u: wfContacts.map(c => c.id)
        });

        const sortedContacts = [...wfContacts].map(c => {
            const cv = convoMap.get(String(c.id)) || {};
            return {
                ...c,
                lastMessage: cv.lastMessage || '',
                lastSentAt: cv.lastSentAt || '',
                lastMine: Boolean(cv.lastMine),
                lastRead: Boolean(cv.lastRead),
                unreadCount: Number(cv.unreadCount || 0)
            };
        }).sort((a, b) => {
            const aUnread = a.unreadCount > 0;
            const bUnread = b.unreadCount > 0;
            if (aUnread !== bUnread) return aUnread ? -1 : 1;
            if (a.lastSentAt && b.lastSentAt) {
                const ta = Date.parse(a.lastSentAt);
                const tb = Date.parse(b.lastSentAt);
                if (!Number.isNaN(ta) && !Number.isNaN(tb) && tb !== ta) return tb - ta;
                return b.lastSentAt.localeCompare(a.lastSentAt);
            }
            if (a.lastSentAt) return -1;
            if (b.lastSentAt) return 1;
            return String(a.displayName || '').localeCompare(String(b.displayName || ''));
        });

        const totalUnread = sortedContacts.reduce((sum, c) => sum + (c.unreadCount || 0), 0);
        const chatsTabBtn = document.querySelector('#ew-wf-chat-drawer .ew-wf-tab[data-wf-tab="chats"]');
        if (chatsTabBtn) {
            chatsTabBtn.innerHTML = totalUnread > 0
                ? `💬 Chats <span style="background:#e11d48;color:#fff;border-radius:999px;padding:1px 6px;font-size:10px;font-weight:800;margin-left:3px;">${totalUnread}</span>`
                : '💬 Chats';
        }

        if (wfChatView !== 'thread' || !activePartnerId || !validIds.has(String(activePartnerId))) {
            wfChatView = 'list';
            wfThreadSearchQuery = '';
            body.style.padding = '0';
            body.style.overflowY = 'auto';
            body.style.background = '#fff';

            const renderChatRows = () => {
                const rowsBox = document.getElementById('ew-wf-chat-rows');
                const clearBtn = document.getElementById('ew-wf-chat-search-clear');
                if (clearBtn) clearBtn.style.display = wfChatSearchQuery ? 'inline-flex' : 'none';
                if (!rowsBox) return;
                const q = wfChatSearchQuery.trim().toLowerCase();
                const filtered = q
                    ? sortedContacts.filter(c => [c.displayName, c.fullName, c.roleDisplay, c.city, c.lastMessage]
                        .some(v => String(v || '').toLowerCase().includes(q)))
                    : sortedContacts;
                rowsBox.innerHTML = filtered.length ? filtered.map(c => {
                    const initials = esc((c.displayName || 'U').slice(0, 2).toUpperCase());
                    const timeStr = c.lastSentAt ? formatTimeLabel(c.lastSentAt) : '';
                    let preview = `<span style="color:#64748b;">${esc(c.roleDisplay)}${c.city ? ' • ' + esc(c.city) : ''} • Tap to chat</span>`;
                    if (c.lastMessage) {
                        const tick = c.lastMine
                            ? (c.lastRead
                                ? '<span style="color:#0284c7;font-weight:800;letter-spacing:-1px;margin-right:4px;">✓✓</span>'
                                : '<span style="color:#64748b;font-weight:700;margin-right:4px;">✓</span>')
                            : '';
                        preview = `${tick}<span style="${c.unreadCount > 0 ? 'font-weight:700;color:#111b21;' : ''}">${esc(c.lastMessage)}</span>`;
                    }
                    return `
                        <div class="ew-wa-chat-row" data-partner-id="${c.id}">
                            <span style="width:42px;height:42px;border-radius:50%;background:linear-gradient(135deg,#075e54,#10b981);color:#fff;font-weight:800;font-size:14px;display:inline-flex;align-items:center;justify-content:center;flex-shrink:0;">${initials}</span>
                            <div style="flex:1;min-width:0;">
                                <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;">
                                    <strong style="font-size:13.5px;color:#111b21;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(c.displayName)}</strong>
                                    <span style="font-size:11px;color:${c.unreadCount > 0 ? '#00a884' : '#667781'};font-weight:${c.unreadCount > 0 ? '700' : '500'};flex-shrink:0;">${esc(timeStr)}</span>
                                </div>
                                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-top:3px;">
                                    <div style="font-size:12px;color:#667781;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${preview}</div>
                                    ${c.unreadCount > 0 ? `<span style="background:#25d366;color:#fff;border-radius:999px;padding:1px 7px;font-size:11px;font-weight:800;flex-shrink:0;">${c.unreadCount}</span>` : ''}
                                </div>
                            </div>
                        </div>`;
                }).join('') : `<div style="padding:28px 16px;text-align:center;color:#64748b;font-size:12.5px;">No chats matched &ldquo;${esc(wfChatSearchQuery)}&rdquo;.</div>`;

                rowsBox.querySelectorAll('.ew-wa-chat-row').forEach(row => {
                    row.addEventListener('click', async () => {
                        activePartnerId = row.dataset.partnerId;
                        wfChatView = 'thread';
                        wfThreadSearchQuery = '';
                        lastThreadSignature = '';
                        await renderMessages(body, false);
                    });
                });
            };

            if (document.getElementById('ew-wf-chat-search') && document.getElementById('ew-wf-chat-rows')) {
                renderChatRows();
                return;
            }

            body.innerHTML = `
                <div id="ew-wf-chat-list" style="background:#fff;">
                    <div style="position:sticky;top:0;z-index:2;padding:8px 10px;background:#f8fafc;border-bottom:1px solid #e2e8f0;display:flex;align-items:center;gap:6px;">
                        <div style="position:relative;flex:1;display:flex;align-items:center;">
                            <span style="position:absolute;left:10px;font-size:12px;color:#64748b;pointer-events:none;">🔍</span>
                            <input id="ew-wf-chat-search" type="search" value="${esc(wfChatSearchQuery)}" placeholder="Search chats by name, role, city, or message..." autocomplete="off" style="width:100%;padding:7px 28px 7px 30px;border:1px solid #cbd5e1;border-radius:999px;background:#fff;font-size:12.5px;color:#0f172a;outline:none;">
                            <button type="button" id="ew-wf-chat-search-clear" title="Clear search" aria-label="Clear search" style="position:absolute;right:6px;border:none;background:#e2e8f0;color:#475569;width:18px;height:18px;border-radius:50%;font-size:12px;line-height:1;cursor:pointer;display:${wfChatSearchQuery ? 'inline-flex' : 'none'};align-items:center;justify-content:center;">&times;</button>
                        </div>
                    </div>
                    <div id="ew-wf-chat-rows"></div>
                </div>`;

            const searchInput = document.getElementById('ew-wf-chat-search');
            const clearBtn = document.getElementById('ew-wf-chat-search-clear');
            searchInput?.addEventListener('input', () => {
                wfChatSearchQuery = searchInput.value || '';
                renderChatRows();
            });
            clearBtn?.addEventListener('click', () => {
                wfChatSearchQuery = '';
                if (searchInput) {
                    searchInput.value = '';
                    searchInput.focus();
                }
                renderChatRows();
            });

            renderChatRows();
            return;
        }

        const activeContact = sortedContacts.find(c => String(c.id) === String(activePartnerId)) || sortedContacts[0];
        const activeInitials = esc((activeContact.displayName || 'U').slice(0, 2).toUpperCase());
        body.style.padding = '0';
        body.style.overflowY = 'hidden';
        body.style.background = '#efeae2';
        body.innerHTML = `
            <div class="ew-wa-thread-wrap">
                <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;padding:8px 12px;background:#f0f2f5;border-bottom:1px solid #e2e8f0;">
                    <div style="display:flex;align-items:center;gap:8px;min-width:0;">
                        <button type="button" id="ew-wf-back-to-list" class="ew-wa-back-btn">&larr;</button>
                        <span style="width:34px;height:34px;border-radius:50%;background:linear-gradient(135deg,#075e54,#10b981);color:#fff;font-weight:800;font-size:12px;display:inline-flex;align-items:center;justify-content:center;flex-shrink:0;">${activeInitials}</span>
                        <div style="min-width:0;">
                            <div style="font-weight:700;font-size:13.5px;color:#111b21;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(activeContact.displayName)}</div>
                            <div style="font-size:11px;color:#667781;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(activeContact.roleDisplay)}${activeContact.city ? ' • ' + esc(activeContact.city) : ''}</div>
                        </div>
                    </div>
                    <button type="button" id="ew-wf-chat-block-btn" style="padding:5px 10px;border:1px solid #fecdd3;border-radius:8px;background:#fff1f2;color:#be123c;font-weight:700;font-size:11.5px;cursor:pointer;flex-shrink:0;">🚫 Block</button>
                </div>
                <div style="padding:6px 10px;background:#f8fafc;border-bottom:1px solid #e2e8f0;display:flex;align-items:center;gap:6px;">
                    <div style="position:relative;flex:1;display:flex;align-items:center;">
                        <span style="position:absolute;left:10px;font-size:11.5px;color:#64748b;pointer-events:none;">🔍</span>
                        <input id="ew-wf-thread-search" type="search" value="${esc(wfThreadSearchQuery)}" placeholder="Search messages in this chat..." autocomplete="off" style="width:100%;padding:5px 26px 5px 28px;border:1px solid #cbd5e1;border-radius:999px;background:#fff;font-size:12px;color:#0f172a;outline:none;">
                        <button type="button" id="ew-wf-thread-search-clear" title="Clear search" aria-label="Clear message search" style="position:absolute;right:6px;border:none;background:#e2e8f0;color:#475569;width:16px;height:16px;border-radius:50%;font-size:11px;line-height:1;cursor:pointer;display:${wfThreadSearchQuery ? 'inline-flex' : 'none'};align-items:center;justify-content:center;">&times;</button>
                    </div>
                    <span id="ew-wf-thread-search-count" style="font-size:11px;color:#64748b;font-weight:600;white-space:nowrap;display:none;"></span>
                </div>
                <div id="ew-wf-block-banner" style="display:none;padding:6px 12px;background:#fef2f2;color:#991b1b;font-size:11.5px;font-weight:600;border-bottom:1px solid #fecaca;text-align:center;"></div>
                <div id="ew-msg-thread" class="ew-wa-thread"></div>
                <div id="ew-msg-attach-preview" style="display:none;align-items:center;justify-content:space-between;background:#fff;border-top:1px solid #e2e8f0;padding:6px 12px;font-size:12px;">
                    <span id="ew-msg-attach-name" style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap;font-weight:600;"></span>
                    <button type="button" id="ew-msg-attach-clear" style="border:none;background:transparent;color:#dc2626;font-weight:700;cursor:pointer;">&times;</button>
                </div>
                <div id="ew-msg-emoji-pop" style="display:none;background:#fff;border-top:1px solid #e2e8f0;padding:8px;flex-wrap:wrap;gap:5px;max-height:130px;overflow-y:auto;">
                    ${CHAT_EMOJIS.map(em => `<button type="button" class="ew-emoji-pick" data-emoji="${em}" style="border:none;background:#f8fafc;border-radius:7px;padding:4px 6px;font-size:18px;cursor:pointer;">${em}</button>`).join('')}
                </div>
                <form id="ew-msg-form" class="ew-wa-composer">
                    <button type="button" id="ew-msg-emoji-btn" title="Emojis" style="border:none;background:transparent;font-size:18px;cursor:pointer;padding:4px;">😊</button>
                    <button type="button" id="ew-msg-cam-btn" title="Take Camera Photo" style="border:none;background:transparent;font-size:18px;cursor:pointer;padding:4px;">📷</button>
                    <input id="ew-msg-camera-fallback" type="file" accept="image/*" capture="environment" style="display:none;">
                    <label for="ew-msg-file" title="Attach Picture or PDF" style="border:none;background:transparent;font-size:18px;cursor:pointer;padding:4px;margin:0;">📎</label>
                    <input id="ew-msg-file" type="file" accept=".jpg,.jpeg,.png,.webp,.gif,.pdf,image/*,application/pdf" style="display:none;">
                    <input id="ew-msg-input" placeholder="Type a message" autocomplete="off" style="flex:1;padding:8px 14px;border:none;border-radius:20px;background:#fff;font-size:13px;outline:none;">
                    <button type="submit" id="ew-msg-send-btn" title="Send" style="width:36px;height:36px;border-radius:50%;border:none;background:#00a884;color:#fff;font-weight:800;font-size:15px;cursor:pointer;display:grid;place-items:center;flex-shrink:0;">&#10148;</button>
                </form>
            </div>
        `;

        const fileInput = document.getElementById('ew-msg-file');
        const camFallback = document.getElementById('ew-msg-camera-fallback');
        const previewBox = document.getElementById('ew-msg-attach-preview');
        const previewName = document.getElementById('ew-msg-attach-name');
        const emojiPop = document.getElementById('ew-msg-emoji-pop');
        const textInput = document.getElementById('ew-msg-input');
        selectedCameraFile = null;

        function setPreviewFile(f) {
            if (f && previewBox && previewName) {
                previewName.textContent = `📎 ${f.name} (${Math.max(1, Math.round(f.size / 1024))} KB)`;
                previewBox.style.display = 'flex';
            } else if (previewBox) {
                previewBox.style.display = 'none';
            }
        }

        document.getElementById('ew-wf-back-to-list')?.addEventListener('click', async () => {
            wfChatView = 'list';
            activePartnerId = null;
            wfThreadSearchQuery = '';
            lastThreadSignature = '';
            await renderMessages(body, false);
        });

        const threadSearchInput = document.getElementById('ew-wf-thread-search');
        const threadSearchClear = document.getElementById('ew-wf-thread-search-clear');
        threadSearchInput?.addEventListener('input', () => {
            wfThreadSearchQuery = threadSearchInput.value || '';
            renderThreadMessages(wfLastThreadMsgs);
        });
        threadSearchClear?.addEventListener('click', () => {
            wfThreadSearchQuery = '';
            if (threadSearchInput) {
                threadSearchInput.value = '';
                threadSearchInput.focus();
            }
            renderThreadMessages(wfLastThreadMsgs);
        });

        let threadBlockState = { blocked: false, blockedByMe: false, blockedByOther: false };
        const syncThreadBlockUi = async () => {
            const blkBtn = document.getElementById('ew-wf-chat-block-btn');
            const blkBanner = document.getElementById('ew-wf-block-banner');
            const msgForm = document.getElementById('ew-msg-form');
            const sendBtn = document.getElementById('ew-msg-send-btn');
            if (!activePartnerId) return;
            try {
                threadBlockState = await api(`/api/platform/block-status/${activePartnerId}`);
            } catch (_) {
                threadBlockState = { blocked: false, blockedByMe: false, blockedByOther: false };
            }
            if (blkBtn) {
                if (threadBlockState.blockedByMe) {
                    blkBtn.hidden = false;
                    blkBtn.textContent = 'Unblock';
                    blkBtn.style.background = '#dcfce7';
                    blkBtn.style.color = '#166534';
                    blkBtn.style.borderColor = '#bbf7d0';
                } else if (threadBlockState.blockedByOther) {
                    blkBtn.hidden = true;
                } else {
                    blkBtn.hidden = false;
                    blkBtn.textContent = '🚫 Block';
                    blkBtn.style.background = '#fff1f2';
                    blkBtn.style.color = '#be123c';
                    blkBtn.style.borderColor = '#fecdd3';
                }
            }
            const isBlocked = Boolean(threadBlockState.blocked);
            if (blkBanner) {
                blkBanner.style.display = isBlocked ? 'block' : 'none';
                blkBanner.textContent = threadBlockState.blockedByMe
                    ? 'You blocked this contact. Click Unblock to send messages.'
                    : (threadBlockState.blockedByOther ? 'This contact has blocked messaging.' : '');
            }
            if (textInput) {
                textInput.disabled = isBlocked;
                textInput.placeholder = isBlocked ? 'Messaging is blocked' : 'Type a message';
            }
            if (sendBtn) sendBtn.disabled = isBlocked;
            if (msgForm) msgForm.style.opacity = isBlocked ? '0.6' : '1';
        };

        document.getElementById('ew-wf-chat-block-btn')?.addEventListener('click', async () => {
            if (!activePartnerId) return;
            const blkBtn = document.getElementById('ew-wf-chat-block-btn');
            if (blkBtn) blkBtn.disabled = true;
            try {
                const action = threadBlockState.blockedByMe ? 'unblock' : 'block';
                await api(`/api/platform/${action}/${activePartnerId}`, { method: 'POST' });
                await syncThreadBlockUi();
            } catch (err) {
                const statusEl = document.getElementById('ew-wf-chat-status');
                if (statusEl) {
                    statusEl.textContent = err.message || 'Unable to update block status.';
                    statusEl.style.display = 'block';
                    statusEl.style.background = '#fee2e2';
                    statusEl.style.color = '#991b1b';
                    setTimeout(() => { statusEl.style.display = 'none'; }, 3000);
                }
            } finally {
                if (blkBtn) blkBtn.disabled = false;
            }
        });
        syncThreadBlockUi();

        document.getElementById('ew-msg-emoji-btn')?.addEventListener('click', () => {
            if (!emojiPop) return;
            emojiPop.style.display = emojiPop.style.display === 'flex' ? 'none' : 'flex';
        });
        body.querySelectorAll('.ew-emoji-pick').forEach((eb) => {
            eb.addEventListener('click', () => {
                if (!textInput) return;
                textInput.value += eb.dataset.emoji || '';
                textInput.focus();
            });
        });

        document.getElementById('ew-msg-cam-btn')?.addEventListener('click', () => {
            openCameraCaptureModal(async (capturedFile, cap) => {
                if (!activePartnerId) throw new Error('Select a recipient first.');
                const fd = new FormData();
                fd.append('file', capturedFile);
                fd.append('messageText', cap || '');
                const res = await fetch(`/api/platform/messages/with/${activePartnerId}/attachment`, {
                    method: 'POST',
                    credentials: 'same-origin',
                    body: fd
                });
                const data = await res.json().catch(() => ({}));
                if (!res.ok) throw new Error(data.message || data.error || 'Failed to send photo.');
                lastThreadSignature = '';
                await loadThread(false);
                await refreshBadge();
            });
        });
        camFallback?.addEventListener('change', () => {
            const f = camFallback.files && camFallback.files[0];
            if (f) {
                selectedCameraFile = f;
                setPreviewFile(f);
            }
        });

        fileInput?.addEventListener('change', () => {
            const f = fileInput.files && fileInput.files[0];
            if (f) selectedCameraFile = null;
            setPreviewFile(f);
        });
        document.getElementById('ew-msg-attach-clear')?.addEventListener('click', () => {
            if (fileInput) fileInput.value = '';
            if (camFallback) camFallback.value = '';
            selectedCameraFile = null;
            setPreviewFile(null);
        });

        document.getElementById('ew-msg-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!activePartnerId) return;
            const selectedFile = selectedCameraFile || (fileInput && fileInput.files ? fileInput.files[0] : null);
            const text = (textInput?.value || '').trim();
            if (!selectedFile && !text) return;

            const sendBtn = document.getElementById('ew-msg-send-btn');
            if (sendBtn) sendBtn.disabled = true;
            if (emojiPop) emojiPop.style.display = 'none';

            try {
                if (selectedFile) {
                    const fd = new FormData();
                    fd.append('file', selectedFile);
                    fd.append('messageText', text);
                    const res = await fetch(`/api/platform/messages/with/${activePartnerId}/attachment`, {
                        method: 'POST',
                        credentials: 'same-origin',
                        body: fd
                    });
                    const data = await res.json().catch(() => ({}));
                    if (!res.ok) throw new Error(data.message || data.error || 'Failed to send file.');
                    if (fileInput) fileInput.value = '';
                    if (camFallback) camFallback.value = '';
                    selectedCameraFile = null;
                    setPreviewFile(null);
                } else {
                    await api(`/api/platform/messages/with/${activePartnerId}`, {
                        method: 'POST', body: JSON.stringify({ messageText: text })
                    });
                }
                if (textInput) textInput.value = '';
                lastThreadSignature = '';
                await loadThread(false);
                await refreshBadge();
            } catch (err) {
                const thread = document.getElementById('ew-msg-thread');
                if (thread) {
                    const warn = document.createElement('div');
                    warn.style.cssText = 'color:#b91c1c;font-size:12px;margin-top:6px;background:#fef2f2;padding:6px 8px;border-radius:8px;';
                    warn.textContent = err.message || 'Unable to send message.';
                    thread.appendChild(warn);
                }
            } finally {
                if (sendBtn) sendBtn.disabled = false;
            }
        });
        await loadThread(false);
    }

    function renderThreadMessages(msgs) {
        const box = document.getElementById('ew-msg-thread');
        if (!box) return;
        const list = Array.isArray(msgs) ? msgs : [];
        const q = wfThreadSearchQuery.trim().toLowerCase();
        const clearBtn = document.getElementById('ew-wf-thread-search-clear');
        const countEl = document.getElementById('ew-wf-thread-search-count');
        if (clearBtn) clearBtn.style.display = wfThreadSearchQuery ? 'inline-flex' : 'none';

        const visibleMsgs = (q
            ? list.filter(m => String(m.messageText || '').toLowerCase().includes(q)
                || String(m.attachmentName || '').toLowerCase().includes(q))
            : [...list]).sort((a, b) => (Date.parse(b.sentAt || '') - Date.parse(a.sentAt || '')) || (Number(b.id || 0) - Number(a.id || 0)));

        if (countEl) {
            if (q) {
                countEl.textContent = `${visibleMsgs.length} match${visibleMsgs.length === 1 ? '' : 'es'}`;
                countEl.style.display = 'inline';
            } else {
                countEl.textContent = '';
                countEl.style.display = 'none';
            }
        }

        let lastDateKey = '';
        box.innerHTML = visibleMsgs.length
            ? visibleMsgs.map(m => {
                let dateSep = '';
                if (m.sentAt) {
                    const d = new Date(m.sentAt);
                    if (!Number.isNaN(d.getTime())) {
                        const dateKey = `${d.getFullYear()}-${d.getMonth()}-${d.getDate()}`;
                        if (dateKey !== lastDateKey) {
                            lastDateKey = dateKey;
                            const now = new Date();
                            const startOfToday = new Date(now.getFullYear(), now.getMonth(), now.getDate());
                            const startOfTarget = new Date(d.getFullYear(), d.getMonth(), d.getDate());
                            const diffDays = Math.round((startOfToday - startOfTarget) / 86400000);
                            const label = diffDays === 0
                                ? 'Today'
                                : (diffDays === 1 ? 'Yesterday' : d.toLocaleDateString([], { month: 'short', day: 'numeric', year: 'numeric' }));
                            dateSep = `<div class="ew-wa-date-sep"><span class="ew-wa-date-pill">${esc(label)}</span></div>`;
                        }
                    }
                }
                let attachHtml = '';
                if (m.attachmentUrl) {
                    if (m.attachmentType === 'IMAGE') {
                        attachHtml = `<div style="margin-bottom:4px;"><a href="${esc(m.attachmentUrl)}" target="_blank" rel="noopener"><img src="${esc(m.attachmentUrl)}" alt="${esc(m.attachmentName || 'Image')}" style="max-width:210px;max-height:180px;border-radius:6px;display:block;object-fit:cover;"></a></div>`;
                    } else if (m.attachmentType === 'PDF') {
                        attachHtml = `<div style="margin-bottom:4px;"><a href="${esc(m.attachmentUrl)}" target="_blank" rel="noopener" style="display:inline-flex;align-items:center;gap:6px;padding:6px 10px;border-radius:8px;background:#f1f5f9;border:1px solid #cbd5e1;color:#0f172a;text-decoration:none;font-weight:600;font-size:12px;">📄 ${esc(m.attachmentName || 'Document.pdf')}</a></div>`;
                    }
                }
                const textHtml = m.messageText ? `<div style="white-space:pre-wrap;word-break:break-word;">${esc(m.messageText)}</div>` : '';
                const ticks = m.mine
                    ? (m.read
                        ? '<span title="Seen by recipient" style="color:#53bdeb;font-weight:800;letter-spacing:-1px;">✓✓</span>'
                        : '<span title="Sent (not seen yet)" style="color:#667781;font-weight:700;">✓</span>')
                    : '';
                const time = formatChatTime(m.sentAt);
                return `${dateSep}<div class="ew-chat-bubble-row" style="margin-bottom:6px;display:flex;justify-content:${m.mine ? 'flex-end' : 'flex-start'};">
                    <div class="ew-wa-bubble ${m.mine ? 'mine' : 'theirs'}">
                        ${attachHtml}
                        ${textHtml}
                        <div style="font-size:10px;color:#667781;text-align:right;margin-top:2px;display:flex;justify-content:flex-end;align-items:center;gap:4px;"><span>${esc(time)}</span>${ticks}</div>
                    </div>
                </div>`;
            }).join('')
            : (q
                ? `<p style="color:#54656f;text-align:center;margin:28px 0;font-size:12.5px;">No messages matched &ldquo;${esc(wfThreadSearchQuery)}&rdquo;.</p>`
                : '<p style="color:#54656f;text-align:center;margin:28px 0;font-size:12.5px;">No messages yet. Say hello! 👋</p>');
        box.scrollTop = 0;
    }

    async function loadThread(isPoll) {
        const box = document.getElementById('ew-msg-thread');
        if (!box || !activePartnerId) return;
        const msgs = await api(`/api/platform/messages/with/${activePartnerId}`);
        const sig = JSON.stringify(msgs.map(m => [m.id, m.read]));
        if (isPoll && sig === lastThreadSignature) return;
        lastThreadSignature = sig;
        wfLastThreadMsgs = Array.isArray(msgs) ? msgs : [];
        renderThreadMessages(wfLastThreadMsgs);
        api('/api/platform/messages/unread-count').then((u) => {
            const c = Number((u && u.unreadCount) || 0);
            const b = document.getElementById('ew-wf-chat-badge');
            if (b) {
                b.textContent = String(c);
                b.style.display = c > 0 ? 'inline-block' : 'none';
            }
            const chatsTabBtn = document.querySelector('#ew-wf-chat-drawer .ew-wf-tab[data-wf-tab="chats"]');
            if (chatsTabBtn) {
                chatsTabBtn.innerHTML = c > 0
                    ? `💬 Chats <span style="background:#e11d48;color:#fff;border-radius:999px;padding:1px 6px;font-size:10px;font-weight:800;margin-left:3px;">${c}</span>`
                    : '💬 Chats';
            }
        }).catch(() => {});
    }

    let supportPollTimer = null;
    let supportSyncHandler = null;

    async function openSupportTicketPopout(ticketId, opts) {
        if (!window.EWTicketModal) {
            await new Promise((resolve, reject) => {
                const s = document.createElement('script');
                s.src = '/js/ew-ticket-modal.js?v=1';
                s.onload = resolve;
                s.onerror = () => reject(new Error('Failed to load ticket modal.'));
                document.head.appendChild(s);
            });
        }
        return window.EWTicketModal.open(ticketId, opts);
    }

    async function renderSupport(body) {
        const tickets = await api('/api/platform/support/tickets');
        const isAdmin = me && me.role === 'ADMIN';
        body.innerHTML = `
            ${!isAdmin ? `
            <form id="ew-tkt-form" style="display:grid;gap:6px;margin-bottom:12px;border-bottom:1px solid #e2e8f0;padding-bottom:10px;">
                <input id="ew-tkt-sub" required placeholder="Ticket subject" style="padding:7px;border:1px solid #cbd5e1;border-radius:8px;">
                <textarea id="ew-tkt-desc" required rows="2" placeholder="Describe your issue..." style="padding:7px;border:1px solid #cbd5e1;border-radius:8px;"></textarea>
                <div style="display:flex;gap:6px;">
                    <select id="ew-tkt-cat" style="flex:1;padding:6px;border:1px solid #cbd5e1;border-radius:8px;"><option>GENERAL</option><option>BILLING</option><option>BOOKING</option><option>TECHNICAL</option></select>
                    <select id="ew-tkt-pri" style="flex:1;padding:6px;border:1px solid #cbd5e1;border-radius:8px;"><option>MEDIUM</option><option>HIGH</option><option>URGENT</option><option>LOW</option></select>
                    <button type="submit" style="padding:7px 12px;border-radius:8px;border:none;background:#0f172a;color:#fff;cursor:pointer;">Raise Ticket</button>
                </div>
            </form>` : ''}
            <div id="ew-tkt-list"></div>
        `;
        const listEl = body.querySelector('#ew-tkt-list');

        const refreshList = async () => {
            const latest = await api('/api/platform/support/tickets');
            renderList(Array.isArray(latest) ? latest : []);
        };

        function renderList(rows) {
            if (!listEl) return;
            listEl.innerHTML = rows.length ? rows.map(t => {
                const st = String(t.status || 'OPEN').toUpperCase();
                const badgeBg = st === 'RESOLVED' ? '#dcfce7' : (st === 'IN_PROGRESS' ? '#dbeafe' : '#fef3c7');
                const badgeFg = st === 'RESOLVED' ? '#166534' : (st === 'IN_PROGRESS' ? '#1d4ed8' : '#92400e');
                return `
                <div class="ew-tkt-card" data-id="${t.id}" role="button" tabindex="0" style="border:1px solid #e2e8f0;border-radius:10px;padding:10px;margin-bottom:8px;cursor:pointer;background:#fff;">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                        <div><strong>${esc(t.ticketCode || ('TKT-' + t.id))}</strong>: ${esc(t.subject)}</div>
                        <span style="padding:2px 8px;border-radius:999px;font-size:11px;font-weight:700;background:${badgeBg};color:${badgeFg};">${esc(st)}</span>
                    </div>
                    <div style="font-size:12px;color:#475569;margin-top:4px;">${esc(t.description)}</div>
                    ${t.adminResponse ? `<div style="font-size:12px;color:#166534;font-weight:600;margin-top:4px;">Admin: ${esc(t.adminResponse)}</div>` : ''}
                    <div style="font-size:11px;color:#64748b;margin-top:4px;">Click ticket to view full details &amp; replies</div>
                    ${isAdmin && st !== 'RESOLVED' ? `<button type="button" class="ew-tkt-res" data-id="${t.id}" style="margin-top:6px;padding:4px 8px;border-radius:6px;border:none;background:#16a34a;color:#fff;cursor:pointer;font-size:11px;">Mark Resolved</button>` : ''}
                </div>`;
            }).join('') : '<p style="color:#64748b;">No support tickets yet.</p>';

            listEl.querySelectorAll('.ew-tkt-res').forEach(btn => {
                btn.addEventListener('click', async (ev) => {
                    ev.stopPropagation();
                    const id = btn.dataset.id;
                    await api(`/api/platform/support/tickets/${id}/status`, {
                        method: 'PATCH', body: JSON.stringify({ status: 'RESOLVED', adminResponse: 'Resolved by Admin.' })
                    });
                    showHubMsg('Ticket resolved!');
                    await refreshList();
                    window.dispatchEvent(new CustomEvent('ew:ticket-updated'));
                    window.EWTicketModal?.refreshIfOpen?.(id);
                });
            });

            listEl.querySelectorAll('.ew-tkt-card').forEach(card => {
                const openIt = () => openSupportTicketPopout(card.dataset.id, { isAdmin, onUpdated: refreshList })
                    .catch(err => showHubMsg(err.message || 'Could not open ticket.', true));
                card.addEventListener('click', (ev) => {
                    if (ev.target.closest('.ew-tkt-res')) return;
                    openIt();
                });
                card.addEventListener('keydown', (ev) => {
                    if (ev.key === 'Enter' || ev.key === ' ') {
                        ev.preventDefault();
                        openIt();
                    }
                });
            });
        }

        renderList(Array.isArray(tickets) ? tickets : []);

        document.getElementById('ew-tkt-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            await api('/api/platform/support/tickets', {
                method: 'POST',
                body: JSON.stringify({
                    subject: document.getElementById('ew-tkt-sub').value,
                    description: document.getElementById('ew-tkt-desc').value,
                    category: document.getElementById('ew-tkt-cat').value,
                    priority: document.getElementById('ew-tkt-pri').value
                })
            });
            e.target.reset();
            showHubMsg('Support ticket created!');
            await refreshList();
            window.dispatchEvent(new CustomEvent('ew:ticket-updated'));
        });

        if (supportPollTimer) clearInterval(supportPollTimer);
        if (supportSyncHandler) window.removeEventListener('ew:ticket-updated', supportSyncHandler);
        supportSyncHandler = () => {
            if (listEl && document.body.contains(listEl)) {
                refreshList().catch(() => {});
            }
        };
        window.addEventListener('ew:ticket-updated', supportSyncHandler);
        supportPollTimer = setInterval(() => {
            if (!listEl || !document.body.contains(listEl)) {
                clearInterval(supportPollTimer);
                supportPollTimer = null;
                return;
            }
            if (document.visibilityState === 'visible') {
                refreshList().catch(() => {});
                window.EWTicketModal?.refreshIfOpen?.();
            }
        }, 12000);
    }

    async function renderSubscriptions(body) {
        const mySub = await api('/api/subscriptions/my');
        const activeSub = mySub && mySub.activeSubscription;
        const plans = (mySub && mySub.availablePlans) || [];
        const activePlan = activeSub ? activeSub.planName : 'Free / None';
        body.innerHTML = `
            <div style="margin-bottom:10px;padding:8px;background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;">
                Current Plan: <strong>${esc(activePlan)}</strong>${activeSub && activeSub.endDate ? ` (until ${esc(activeSub.endDate)})` : ''}
            </div>
            ${plans.map(p => {
                const monthly = Number(p.monthlyPrice || 0);
                const taxPct = Number(p.taxPercent != null ? p.taxPercent : 18);
                const totalInclGst = Number((monthly * (1 + taxPct / 100)).toFixed(2));
                return `
                <div style="border:1px solid #e2e8f0;border-radius:8px;padding:8px;margin-bottom:6px;display:flex;justify-content:space-between;align-items:center;gap:8px;">
                    <div><strong>${esc(p.planName)}</strong> (₹${esc(monthly)}/mo${monthly > 0 ? ' + GST' : ''})</div>
                    <button type="button" class="ew-sub-btn" data-id="${p.id}" data-name="${esc(p.planName)}" data-total="${totalInclGst}" style="padding:5px 10px;border-radius:6px;border:none;background:#0f172a;color:#fff;cursor:pointer;font-size:12px;">${monthly > 0 ? 'Pay &amp; Subscribe' : 'Subscribe'}</button>
                </div>`;
            }).join('')}
        `;
        body.querySelectorAll('.ew-sub-btn').forEach(btn => {
            btn.addEventListener('click', async () => {
                const total = Number(btn.dataset.total || 0);
                try {
                    if (total > 0) {
                        if (!window.EWRazorpay) {
                            throw new Error('Razorpay checkout script missing on this page.');
                        }
                        await window.EWRazorpay.checkout({
                            amount: total,
                            currency: 'INR',
                            receipt: `hub_sub_${btn.dataset.id}`,
                            description: `${btn.dataset.name || 'Subscription'} (Monthly incl. GST)`,
                            buttonEl: btn,
                            metadata: {
                                moduleType: 'SUBSCRIPTION',
                                planId: Number(btn.dataset.id),
                                billingCycle: 'MONTHLY'
                            }
                        });
                    } else {
                        await api('/api/subscriptions/subscribe', {
                            method: 'POST', body: JSON.stringify({ planId: Number(btn.dataset.id), billingCycle: 'MONTHLY' })
                        });
                    }
                    showHubMsg('Subscription updated!');
                    window.dispatchEvent(new CustomEvent('ew:subscription-changed', { detail: { planId: Number(btn.dataset.id) } }));
                    await renderSubscriptions(body);
                } catch (err) {
                    if (err && err.cancelled) return;
                    showHubMsg(err.message, true);
                }
            });
        });
    }

    async function renderProfile(body) {
        const p = await api('/api/platform/profile');
        body.innerHTML = `
            <form id="ew-prof-form" style="display:grid;gap:6px;margin-bottom:12px;">
                <label style="font-size:11px;color:#64748b;">Full Name</label>
                <input id="ew-pf-name" value="${esc(p.fullName)}" style="padding:7px;border:1px solid #cbd5e1;border-radius:8px;">
                <label style="font-size:11px;color:#64748b;">City</label>
                <input id="ew-pf-city" value="${esc(p.city || '')}" style="padding:7px;border:1px solid #cbd5e1;border-radius:8px;">
                <label style="font-size:11px;color:#64748b;">Bio</label>
                <textarea id="ew-pf-bio" rows="2" style="padding:7px;border:1px solid #cbd5e1;border-radius:8px;">${esc(p.portfolioOrBio || '')}</textarea>
                <button type="submit" style="padding:7px;border-radius:8px;border:none;background:#0f172a;color:#fff;cursor:pointer;">Save Profile</button>
            </form>
            <form id="ew-pwd-form" style="display:grid;gap:6px;border-top:1px solid #e2e8f0;padding-top:10px;">
                <strong style="font-size:12px;">Change Password</strong>
                <input id="ew-pw-cur" type="password" required placeholder="Current password" style="padding:7px;border:1px solid #cbd5e1;border-radius:8px;">
                <input id="ew-pw-new" type="password" required placeholder="New password (min 6 chars)" style="padding:7px;border:1px solid #cbd5e1;border-radius:8px;">
                <button type="submit" style="padding:7px;border-radius:8px;border:none;background:#be123c;color:#fff;cursor:pointer;">Update Password</button>
            </form>
        `;
        document.getElementById('ew-prof-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            await api('/api/platform/profile', {
                method: 'PUT',
                body: JSON.stringify({
                    fullName: document.getElementById('ew-pf-name').value,
                    city: document.getElementById('ew-pf-city').value,
                    portfolioOrBio: document.getElementById('ew-pf-bio').value
                })
            });
            showHubMsg('Profile updated!');
            await refreshBadge();
        });
        document.getElementById('ew-pwd-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await api('/api/platform/profile/change-password', {
                    method: 'POST',
                    body: JSON.stringify({
                        currentPassword: document.getElementById('ew-pw-cur').value,
                        newPassword: document.getElementById('ew-pw-new').value
                    })
                });
                showHubMsg('Password updated!');
                document.getElementById('ew-pwd-form').reset();
            } catch (err) { showHubMsg(err.message, true); }
        });
    }

    let selectedDisputeId = null;
    let disputeStatusFilter = 'ALL';

    async function refreshDisputeBadge() {
        try {
            const list = await api('/api/platform/disputes');
            const activeCount = Array.isArray(list)
                ? list.filter(d => d.status === 'OPEN' || d.status === 'UNDER_REVIEW').length
                : 0;
            const b = document.getElementById('ew-hub-disputes-badge');
            if (b) {
                b.textContent = String(activeCount);
                b.style.display = activeCount > 0 ? 'inline-block' : 'none';
            }
        } catch (_) {}
    }

    function disputeStatusBadgeHtml(status) {
        const s = String(status || 'OPEN').toUpperCase();
        const map = {
            OPEN: ['#fee2e2', '#b91c1c', 'OPEN'],
            UNDER_REVIEW: ['#fef3c7', '#b45309', 'UNDER REVIEW'],
            RESOLVED: ['#dcfce7', '#15803d', 'RESOLVED']
        };
        const [bg, fg, label] = map[s] || ['#f1f5f9', '#334155', s];
        return `<span style="display:inline-block;padding:3px 9px;border-radius:999px;font-size:11px;font-weight:800;background:${bg};color:${fg};">${esc(label)}</span>`;
    }

    async function renderDisputes(body) {
        const isAdmin = me && me.role === 'ADMIN';
        const url = isAdmin
            ? `/api/admin/disputes?status=${encodeURIComponent(disputeStatusFilter)}`
            : '/api/platform/disputes';
        const disputes = await api(url);
        const activeCount = disputes.filter(d => d.status === 'OPEN' || d.status === 'UNDER_REVIEW').length;
        const b = document.getElementById('ew-hub-disputes-badge');
        if (b) {
            b.textContent = String(activeCount);
            b.style.display = activeCount > 0 ? 'inline-block' : 'none';
        }

        if (selectedDisputeId) {
            let detail = disputes.find(d => String(d.id) === String(selectedDisputeId));
            if (!detail) {
                try { detail = await api(`/api/platform/disputes/${selectedDisputeId}`); } catch (_) {}
            }
            if (detail) {
                renderDisputeDetailView(body, detail, isAdmin);
                return;
            }
            selectedDisputeId = null;
        }

        const filterBar = isAdmin ? `
            <div style="display:flex;gap:6px;flex-wrap:wrap;margin-bottom:10px;">
                ${['ALL', 'OPEN', 'UNDER_REVIEW', 'RESOLVED'].map(st => `
                    <button type="button" class="ew-dsp-filter" data-st="${st}" style="padding:4px 10px;border-radius:999px;border:1px solid #cbd5e1;background:${disputeStatusFilter === st ? '#0f172a' : '#fff'};color:${disputeStatusFilter === st ? '#fff' : '#0f172a'};font-size:11.5px;font-weight:700;cursor:pointer;">${st.replace('_', ' ')}</button>
                `).join('')}
            </div>` : '';

        body.innerHTML = `
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-bottom:10px;flex-wrap:wrap;">
                <div>
                    <strong style="font-size:14px;">⚖ Disputes &amp; Mediation Center</strong>
                    <div style="font-size:11.5px;color:#64748b;">${isAdmin ? 'Inspect immutable Case Files, mediate with Brand &amp; Creator, and execute resolutions.' : 'Track raised disputes, inspect locked Case Files, and reply to Admin mediation.'}</div>
                </div>
                <button type="button" id="ew-dsp-refresh" style="padding:5px 10px;border-radius:8px;border:1px solid #cbd5e1;background:#fff;font-size:11.5px;font-weight:700;cursor:pointer;">Refresh</button>
            </div>
            ${filterBar}
            ${disputes.length ? disputes.map(d => `
                <div class="ew-dsp-card" data-id="${d.id}" style="border:1px solid ${d.frozen ? '#fecdd3' : '#e2e8f0'};border-left:4px solid ${d.frozen ? '#e11d48' : '#16a34a'};border-radius:12px;padding:11px 12px;margin-bottom:9px;background:#fff;cursor:pointer;">
                    <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;">
                        <div>
                            <strong style="font-size:13px;">${esc(d.caseCode)} · ${esc(d.contextTitle || 'Contract / Campaign Dispute')}</strong>
                            <div style="font-size:11.5px;color:#475569;margin-top:2px;">${esc(d.brandName || 'Brand')} ↔ ${esc(d.professionalName || 'Creator')} · Reason: <b>${esc(d.reason)}</b></div>
                            <div style="font-size:11px;color:#64748b;margin-top:2px;">Raised by ${esc(d.raisedByName)} (${esc(d.raisedByRole)}) · ${esc(String(d.createdAt || '').replace('T', ' ').slice(0, 16))}</div>
                        </div>
                        <div style="text-align:right;flex-shrink:0;">
                            ${disputeStatusBadgeHtml(d.status)}
                            <div style="font-size:10.5px;font-weight:700;margin-top:4px;color:${d.frozen ? '#be123c' : '#15803d'};">${d.frozen ? '🔒 Payouts & Cancel Frozen' : '✓ Unfrozen'}</div>
                        </div>
                    </div>
                </div>
            `).join('') : '<p style="color:#64748b;text-align:center;padding:22px 0;">No dispute cases found.</p>'}
        `;

        body.querySelector('#ew-dsp-refresh')?.addEventListener('click', () => renderDisputes(body));
        body.querySelectorAll('.ew-dsp-filter').forEach(btn => {
            btn.addEventListener('click', () => {
                disputeStatusFilter = btn.dataset.st;
                renderDisputes(body);
            });
        });
        body.querySelectorAll('.ew-dsp-card').forEach(card => {
            card.addEventListener('click', () => {
                selectedDisputeId = card.dataset.id;
                renderDisputes(body);
            });
        });
    }

    function renderDisputeDetailView(body, d, isAdmin) {
        const cf = d.immutableCaseFile || {};
        const terms = cf.signedContractTerms || {};
        const logs = Array.isArray(cf.messageThreadLogs) ? cf.messageThreadLogs : [];
        const drafts = Array.isArray(cf.uploadedVideoDrafts) ? cf.uploadedVideoDrafts : [];
        const evidence = Array.isArray(cf.evidenceFiles) ? cf.evidenceFiles : [];
        const ts = cf.timestamps || {};
        const msgs = Array.isArray(d.mediationMessages) ? d.mediationMessages : [];
        const isResolved = d.status === 'RESOLVED';

        const stepBadge = (label, active, done) => `
            <span style="padding:3px 9px;border-radius:999px;font-size:11px;font-weight:700;background:${done ? '#dcfce7' : (active ? '#0f172a' : '#f1f5f9')};color:${done ? '#15803d' : (active ? '#fff' : '#64748b')};">${esc(label)}</span>`;

        body.innerHTML = `
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-bottom:10px;flex-wrap:wrap;">
                <button type="button" id="ew-dsp-back" style="padding:5px 10px;border-radius:8px;border:1px solid #cbd5e1;background:#fff;font-size:12px;font-weight:700;cursor:pointer;">&larr; All Cases</button>
                <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;">
                    ${stepBadge('1. Open', d.status === 'OPEN', d.status !== 'OPEN')}
                    <span style="color:#94a3b8;">&rarr;</span>
                    ${stepBadge('2. Under Review', d.status === 'UNDER_REVIEW', d.status === 'RESOLVED')}
                    <span style="color:#94a3b8;">&rarr;</span>
                    ${stepBadge('3. Resolved', d.status === 'RESOLVED', d.status === 'RESOLVED')}
                </div>
            </div>

            <div style="border:1px solid ${d.frozen ? '#fecdd3' : '#bbf7d0'};border-radius:12px;padding:12px;background:${d.frozen ? '#fff1f2' : '#f0fdf4'};margin-bottom:12px;">
                <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;flex-wrap:wrap;">
                    <div>
                        <strong style="font-size:14.5px;color:#0f172a;">${esc(d.caseCode)} · ${esc(d.contextTitle || 'Dispute Case')}</strong>
                        <div style="font-size:12px;color:#334155;margin-top:2px;">Brand: <b>${esc(d.brandName)}</b> &harr; Creator: <b>${esc(d.professionalName || 'Professional')}</b></div>
                        <div style="font-size:12px;color:#334155;margin-top:2px;">Reason: <b>${esc(d.reason)}</b> · Raised by ${esc(d.raisedByName)} (${esc(d.raisedByRole)})</div>
                    </div>
                    ${disputeStatusBadgeHtml(d.status)}
                </div>
                <p style="margin:8px 0 0;font-size:12.5px;color:#1e293b;background:rgba(255,255,255,0.75);padding:8px;border-radius:8px;">${esc(d.description)}</p>
                <div style="margin-top:8px;font-size:11.5px;font-weight:700;color:${d.frozen ? '#be123c' : '#15803d'};">
                    ${d.frozen
                        ? '🔒 Active payout releases and contract cancellation actions are FROZEN until Admin resolution.'
                        : `✓ Resolved (${esc(String(d.resolutionOutcome || '').replace(/_/g, ' '))}) by ${esc(d.resolvedBy || 'Admin')}: ${esc(d.resolutionNotes || '')}`}
                </div>
            </div>

            <div style="border:1px solid #e2e8f0;border-radius:12px;padding:11px;margin-bottom:12px;background:#f8fafc;">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:6px;">
                    <strong style="font-size:12.5px;">🔐 Immutable Case File Snapshot</strong>
                    <span style="font-size:10.5px;color:#475569;font-family:monospace;">Locked ${esc(String(cf.snapshotCreatedAt || '').replace('T', ' ').slice(0, 16))}</span>
                </div>
                ${cf.integrityHash ? `<div style="font-size:10px;color:#64748b;font-family:monospace;word-break:break-all;margin-bottom:8px;">SHA-256: ${esc(cf.integrityHash)}</div>` : ''}

                <details open style="margin-bottom:6px;background:#fff;border:1px solid #e2e8f0;border-radius:8px;padding:8px;">
                    <summary style="font-size:12px;font-weight:700;cursor:pointer;">1. Signed Contract / Campaign Terms</summary>
                    <div style="font-size:11.5px;color:#334155;margin-top:6px;line-height:1.45;">
                        ${terms.contractCode ? `<div><b>Contract:</b> ${esc(terms.contractCode)} (${esc(terms.statusAtDispute || '')}) · <b>Amount:</b> ₹${esc(terms.paymentAmount || 0)}</div>` : ''}
                        ${terms.campaignTitle ? `<div><b>Campaign:</b> ${esc(terms.campaignTitle)} (${esc(terms.campaignStatus || '')})</div>` : ''}
                        ${terms.startDate || terms.endDate ? `<div><b>Term:</b> ${esc(terms.startDate || 'TBD')} &rarr; ${esc(terms.endDate || 'TBD')}</div>` : ''}
                        ${terms.scopeOfWork ? `<div style="margin-top:4px;"><b>Scope:</b> ${esc(terms.scopeOfWork)}</div>` : ''}
                        ${terms.deliverables ? `<div style="margin-top:4px;"><b>Deliverables:</b> ${esc(terms.deliverables)}</div>` : ''}
                        ${terms.legalTerms ? `<div style="margin-top:4px;white-space:pre-line;"><b>Legal Terms:</b> ${esc(terms.legalTerms)}</div>` : ''}
                        ${terms.professionalSignedAt ? `<div style="margin-top:4px;"><b>Creator Signed:</b> ${esc(String(terms.professionalSignedAt).replace('T', ' ').slice(0, 16))}</div>` : ''}
                        ${terms.brandCountersignedAt ? `<div><b>Brand Countersigned:</b> ${esc(String(terms.brandCountersignedAt).replace('T', ' ').slice(0, 16))}</div>` : ''}
                    </div>
                </details>

                <details style="margin-bottom:6px;background:#fff;border:1px solid #e2e8f0;border-radius:8px;padding:8px;">
                    <summary style="font-size:12px;font-weight:700;cursor:pointer;">2. Locked Message Thread Logs (${logs.length})</summary>
                    <div style="max-height:150px;overflow-y:auto;margin-top:6px;font-size:11.5px;">
                        ${logs.length ? logs.map(l => `
                            <div style="padding:4px 0;border-bottom:1px solid #f1f5f9;">
                                <b>${esc(l.senderName || l.senderType || 'User')}</b> <span style="color:#64748b;font-size:10.5px;">(${esc(l.source)} · ${esc(String(l.sentAt || '').replace('T', ' ').slice(0, 16))})</span>
                                <div>${esc(l.message || '')}</div>
                                ${l.attachmentUrl ? `<a href="${esc(l.attachmentUrl)}" target="_blank" style="color:#be123c;font-size:11px;">View Attachment ↗</a>` : ''}
                            </div>
                        `).join('') : '<div style="color:#64748b;">No prior chat messages logged.</div>'}
                    </div>
                </details>

                <details style="margin-bottom:6px;background:#fff;border:1px solid #e2e8f0;border-radius:8px;padding:8px;">
                    <summary style="font-size:12px;font-weight:700;cursor:pointer;">3. Uploaded Video Drafts &amp; Deliverables (${drafts.length})</summary>
                    <div style="max-height:150px;overflow-y:auto;margin-top:6px;font-size:11.5px;">
                        ${drafts.length ? drafts.map(dr => `
                            <div style="padding:5px 0;border-bottom:1px solid #f1f5f9;">
                                <b>${esc(dr.title)}</b> [${esc(dr.status)}]
                                ${dr.draftMediaUrl ? `<div><a href="${esc(dr.draftMediaUrl)}" target="_blank" style="color:#be123c;">🎬 Open Draft Media ↗</a></div>` : '<div style="color:#64748b;">No draft media uploaded.</div>'}
                                ${dr.creatorNotes ? `<div><i>Notes: ${esc(dr.creatorNotes)}</i></div>` : ''}
                            </div>
                        `).join('') : '<div style="color:#64748b;">No uploaded drafts recorded.</div>'}
                    </div>
                </details>

                <details style="background:#fff;border:1px solid #e2e8f0;border-radius:8px;padding:8px;">
                    <summary style="font-size:12px;font-weight:700;cursor:pointer;">4. Supporting Evidence (${evidence.length}) &amp; Timestamps</summary>
                    <div style="margin-top:6px;font-size:11.5px;">
                        ${evidence.length ? evidence.map(ev => `
                            <div style="margin-bottom:4px;"><a href="${esc(ev.url)}" target="_blank" style="color:#be123c;font-weight:600;">📎 ${esc(ev.fileName || ev.url)} ↗</a></div>
                        `).join('') : '<div style="color:#64748b;">No supporting files attached.</div>'}
                        <div style="margin-top:6px;color:#475569;font-size:11px;">
                            ${Object.entries(ts).filter(([, v]) => v).map(([k, v]) => `<div><b>${esc(k)}:</b> ${esc(String(v).replace('T', ' ').slice(0, 19))}</div>`).join('')}
                        </div>
                    </div>
                </details>
            </div>

            <div style="border:1px solid #e2e8f0;border-radius:12px;padding:11px;margin-bottom:12px;background:#fff;">
                <strong style="font-size:12.5px;">💬 Mediation Communication Thread</strong>
                <div style="max-height:170px;overflow-y:auto;margin:8px 0;display:flex;flex-direction:column;gap:6px;">
                    ${msgs.map(m => {
                        const bg = m.senderRole === 'ADMIN' ? '#eef2ff' : (m.senderRole === 'SYSTEM' ? '#f1f5f9' : (m.senderRole === 'BRAND' ? '#fff1f2' : '#ecfdf5'));
                        return `<div style="padding:7px 9px;border-radius:8px;background:${bg};font-size:12px;">
                            <div style="display:flex;justify-content:space-between;gap:6px;font-size:10.5px;color:#475569;">
                                <strong>${esc(m.senderName)} (${esc(m.senderRole)})${m.targetAudience && m.targetAudience !== 'ALL' && m.targetAudience !== 'BOTH' ? ' → ' + esc(m.targetAudience) : ''}</strong>
                                <span>${esc(String(m.timestamp || '').replace('T', ' ').slice(0, 16))}</span>
                            </div>
                            <div style="margin-top:2px;">${esc(m.message)}</div>
                        </div>`;
                    }).join('')}
                </div>
                <form id="ew-dsp-msg-form" style="display:grid;gap:6px;">
                    ${isAdmin ? `
                        <select id="ew-dsp-msg-audience" style="padding:6px 8px;border:1px solid #cbd5e1;border-radius:8px;font-size:12px;">
                            <option value="BOTH">Send to Both Parties (Brand &amp; Creator)</option>
                            <option value="BRAND">Notify Brand Only</option>
                            <option value="CREATOR">Notify Creator Only</option>
                        </select>` : ''}
                    <div style="display:flex;gap:6px;">
                        <input id="ew-dsp-msg-input" required placeholder="Write a mediation message to parties..." style="flex:1;padding:7px 10px;border:1px solid #cbd5e1;border-radius:8px;font-size:12px;">
                        <button type="submit" style="padding:7px 12px;border:none;border-radius:8px;background:#0f172a;color:#fff;font-size:12px;font-weight:700;cursor:pointer;">Send</button>
                    </div>
                </form>
            </div>

            ${isAdmin && !isResolved ? `
                <div style="border:1px solid #cbd5e1;border-radius:12px;padding:12px;background:#faf7f2;">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:10px;">
                        <strong style="font-size:13px;">⚖ Admin Mediation &amp; Final Resolution</strong>
                        ${d.status === 'OPEN' ? `<button type="button" id="ew-dsp-review-btn" style="padding:5px 11px;border:none;border-radius:8px;background:#d97706;color:#fff;font-size:11.5px;font-weight:700;cursor:pointer;">Mark Under Review</button>` : ''}
                    </div>
                    <form id="ew-dsp-resolve-form" style="display:grid;gap:8px;">
                        <select id="ew-dsp-outcome" style="padding:7px 10px;border:1px solid #cbd5e1;border-radius:8px;font-size:12.5px;font-weight:600;background:#fff;">
                            <option value="RELEASE_FULL_PAYOUT">Release Full Payout to Creator</option>
                            <option value="REFUND_BRAND">Refund Brand</option>
                            <option value="SPLIT_SETTLEMENT">Split Settlement</option>
                            <option value="GRANT_DEADLINE_EXTENSION">Grant Deadline Extension</option>
                        </select>
                        <div id="ew-dsp-split-wrap" style="display:none;grid-template-columns:1fr 1fr;gap:8px;">
                            <label style="font-size:11.5px;">Creator % <input id="ew-dsp-creator-pct" type="number" min="0" max="100" value="50" style="width:100%;padding:6px;border:1px solid #cbd5e1;border-radius:6px;"></label>
                            <label style="font-size:11.5px;">Brand Refund % <input id="ew-dsp-brand-pct" type="number" min="0" max="100" value="50" style="width:100%;padding:6px;border:1px solid #cbd5e1;border-radius:6px;"></label>
                        </div>
                        <div id="ew-dsp-ext-wrap" style="display:none;">
                            <label style="font-size:11.5px;">Extended Deadline Date <input id="ew-dsp-ext-date" type="date" value="${new Date(Date.now() + 7 * 86400000).toISOString().slice(0, 10)}" style="width:100%;padding:6px;border:1px solid #cbd5e1;border-radius:6px;"></label>
                        </div>
                        <textarea id="ew-dsp-res-notes" rows="2" required placeholder="Enter official mediation decision notes..." style="padding:7px 10px;border:1px solid #cbd5e1;border-radius:8px;font-size:12px;"></textarea>
                        <button type="submit" style="padding:8px 14px;border:none;border-radius:8px;background:#be123c;color:#fff;font-size:12.5px;font-weight:700;cursor:pointer;">Execute Final Resolution &amp; Unfreeze</button>
                    </form>
                </div>` : ''}
        `;

        body.querySelector('#ew-dsp-back')?.addEventListener('click', () => {
            selectedDisputeId = null;
            renderDisputes(body);
        });
        body.querySelector('#ew-dsp-msg-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const message = body.querySelector('#ew-dsp-msg-input')?.value?.trim();
            if (!message) return;
            const targetAudience = body.querySelector('#ew-dsp-msg-audience')?.value || 'BOTH';
            try {
                await api(`/api/platform/disputes/${d.id}/messages`, {
                    method: 'POST',
                    body: JSON.stringify({ message, targetAudience })
                });
                showHubMsg('Mediation message sent.');
                await refreshBadge();
                await renderDisputes(body);
            } catch (err) { showHubMsg(err.message, true); }
        });
        body.querySelector('#ew-dsp-review-btn')?.addEventListener('click', async () => {
            try {
                await api(`/api/admin/disputes/${d.id}/under-review`, { method: 'POST', body: JSON.stringify({}) });
                showHubMsg('Case moved to Under Review.');
                await refreshBadge();
                await renderDisputes(body);
            } catch (err) { showHubMsg(err.message, true); }
        });
        const outcomeSel = body.querySelector('#ew-dsp-outcome');
        const splitWrap = body.querySelector('#ew-dsp-split-wrap');
        const extWrap = body.querySelector('#ew-dsp-ext-wrap');
        const cPctEl = body.querySelector('#ew-dsp-creator-pct');
        const bPctEl = body.querySelector('#ew-dsp-brand-pct');
        cPctEl?.addEventListener('input', () => {
            const v = Math.max(0, Math.min(100, Number(cPctEl.value || 0)));
            if (bPctEl) bPctEl.value = String(100 - v);
        });
        bPctEl?.addEventListener('input', () => {
            const v = Math.max(0, Math.min(100, Number(bPctEl.value || 0)));
            if (cPctEl) cPctEl.value = String(100 - v);
        });
        outcomeSel?.addEventListener('change', () => {
            if (splitWrap) splitWrap.style.display = outcomeSel.value === 'SPLIT_SETTLEMENT' ? 'grid' : 'none';
            if (extWrap) extWrap.style.display = outcomeSel.value === 'GRANT_DEADLINE_EXTENSION' ? 'block' : 'none';
        });
        body.querySelector('#ew-dsp-resolve-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await api(`/api/admin/disputes/${d.id}/resolve`, {
                    method: 'POST',
                    body: JSON.stringify({
                        resolutionOutcome: outcomeSel.value,
                        resolutionNotes: body.querySelector('#ew-dsp-res-notes')?.value?.trim() || '',
                        creatorPct: Number(cPctEl?.value || 50),
                        brandPct: Number(bPctEl?.value || 50),
                        extendedEndDate: body.querySelector('#ew-dsp-ext-date')?.value || ''
                    })
                });
                showHubMsg('Dispute resolved & contract/campaign unfrozen!');
                await refreshBadge();
                await renderDisputes(body);
                if (typeof window.__ewOnDisputeResolved === 'function') window.__ewOnDisputeResolved();
            } catch (err) { showHubMsg(err.message, true); }
        });
    }

    function openRaiseDisputeModal(opts = {}) {
        document.getElementById('ew-raise-dispute-modal')?.remove();
        const modal = document.createElement('div');
        modal.id = 'ew-raise-dispute-modal';
        modal.style.cssText = 'position:fixed;inset:0;z-index:10060;background:rgba(15,23,42,0.62);backdrop-filter:blur(4px);display:flex;align-items:center;justify-content:center;padding:16px;';
        modal.innerHTML = `
            <div style="background:#fff;color:#0f172a;border-radius:18px;width:min(540px,100%);max-height:90vh;overflow-y:auto;padding:24px;box-shadow:0 24px 60px rgba(15,23,42,0.32);">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;margin-bottom:10px;">
                    <div>
                        <span style="font-size:11px;font-weight:800;letter-spacing:.12em;color:#be123c;text-transform:uppercase;">Dispute Resolution &amp; Mediation</span>
                        <h2 style="margin:2px 0 0;font-size:20px;">Raise Dispute</h2>
                    </div>
                    <button type="button" id="ew-rd-close" style="border:1px solid #cbd5e1;background:#fff;border-radius:8px;width:30px;height:30px;font-size:18px;cursor:pointer;">&times;</button>
                </div>
                <div style="padding:10px 12px;border-radius:10px;background:#fff1f2;border:1px solid #fecdd3;font-size:12px;color:#9f1239;margin-bottom:14px;">
                    <strong>Subject:</strong> ${esc(opts.title || 'Active Contract / Campaign')}<br>
                    <strong>Automatic Case File &amp; Freeze:</strong> Submitting a dispute immediately freezes active payout releases &amp; cancellations and locks an immutable snapshot of contract terms, message logs, video drafts, and timestamps.
                </div>
                <form id="ew-rd-form" style="display:grid;gap:12px;">
                    <label style="display:grid;gap:5px;font-size:13px;font-weight:700;">
                        Dispute Reason *
                        <select id="ew-rd-reason" required style="padding:9px 11px;border:1px solid #cbd5e1;border-radius:9px;font-size:13px;background:#fff;">
                            <option value="">Select reason...</option>
                            <option value="Missed Deadline">Missed Deadline</option>
                            <option value="Unresponsive Party">Unresponsive Party</option>
                            <option value="Deliverable Quality / Brief Mismatch">Deliverable Quality / Brief Mismatch</option>
                            <option value="Payment Hold Issue">Payment Hold Issue</option>
                        </select>
                    </label>
                    <label style="display:grid;gap:5px;font-size:13px;font-weight:700;">
                        Detailed Description *
                        <textarea id="ew-rd-desc" rows="4" required placeholder="Explain the issue clearly with dates, missed deliverables, or payment details..." style="padding:9px 11px;border:1px solid #cbd5e1;border-radius:9px;font-size:13px;resize:vertical;"></textarea>
                    </label>
                    <label style="display:grid;gap:5px;font-size:13px;font-weight:700;">
                        Supporting Screenshots / Files (Optional)
                        <input id="ew-rd-files" type="file" multiple accept="image/*,video/*,.pdf,.doc,.docx" style="font-size:12.5px;">
                    </label>
                    <div id="ew-rd-status" style="display:none;font-size:12.5px;font-weight:600;padding:8px 10px;border-radius:8px;"></div>
                    <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:4px;">
                        <button type="button" id="ew-rd-cancel" style="padding:9px 14px;border:1px solid #cbd5e1;background:#fff;border-radius:9px;font-weight:700;cursor:pointer;">Cancel</button>
                        <button type="submit" id="ew-rd-submit" style="padding:9px 16px;border:none;background:#be123c;color:#fff;border-radius:9px;font-weight:700;cursor:pointer;">Submit Dispute &amp; Freeze</button>
                    </div>
                </form>
            </div>
        `;
        document.body.appendChild(modal);

        const close = () => modal.remove();
        modal.querySelector('#ew-rd-close').onclick = close;
        modal.querySelector('#ew-rd-cancel').onclick = close;
        modal.addEventListener('click', (e) => { if (e.target === modal) close(); });

        modal.querySelector('#ew-rd-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            const submitBtn = modal.querySelector('#ew-rd-submit');
            const stEl = modal.querySelector('#ew-rd-status');
            submitBtn.disabled = true;
            submitBtn.textContent = 'Locking Case File...';
            stEl.style.display = 'none';

            try {
                const fd = new FormData();
                if (opts.contractId) fd.append('contractId', String(opts.contractId));
                if (opts.campaignId) fd.append('campaignId', String(opts.campaignId));
                if (opts.directContractId) fd.append('directContractId', String(opts.directContractId));
                fd.append('reason', modal.querySelector('#ew-rd-reason').value);
                fd.append('description', modal.querySelector('#ew-rd-desc').value.trim());
                const fileList = modal.querySelector('#ew-rd-files')?.files || [];
                for (let i = 0; i < fileList.length; i++) {
                    fd.append('files', fileList[i]);
                }

                const endpoint = opts.role === 'BRAND'
                    ? `/api/v1/brand/${opts.brandId}/disputes`
                    : '/api/professional/disputes';
                const res = await fetch(endpoint, { method: 'POST', credentials: 'same-origin', body: fd });
                const data = await res.json().catch(() => ({}));
                if (!res.ok) throw new Error(data.message || data.error || `Failed (${res.status})`);

                close();
                await refreshBadge();
                if (typeof opts.onSuccess === 'function') await opts.onSuccess(data);
                if (window.EWDisputeCenter?.openCaseModal && data?.id) {
                    await window.EWDisputeCenter.openCaseModal(data.id);
                    showHubMsg(`Dispute ${data.caseCode} submitted! Immutable Case File locked.`);
                }
            } catch (err) {
                stEl.style.display = 'block';
                stEl.style.background = '#fee2e2';
                stEl.style.color = '#991b1b';
                stEl.textContent = err.message;
                submitBtn.disabled = false;
                submitBtn.textContent = 'Submit Dispute & Freeze';
            }
        });
    }

    async function openStandaloneCaseModal(disputeId) {
        if (!disputeId) return;
        document.getElementById('ew-dispute-case-modal')?.remove();
        const modal = document.createElement('div');
        modal.id = 'ew-dispute-case-modal';
        modal.style.cssText = 'position:fixed;inset:0;z-index:10060;background:rgba(15,23,42,0.62);backdrop-filter:blur(4px);display:flex;align-items:center;justify-content:center;padding:16px;';
        modal.innerHTML = `<div style="background:#fff;color:#0f172a;border-radius:18px;width:min(620px,100%);max-height:90vh;overflow-y:auto;padding:24px;box-shadow:0 24px 60px rgba(15,23,42,0.32);">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
                <h2 style="margin:0;font-size:18px;">⚖ Dispute Case File</h2>
                <button type="button" id="ew-dc-close" style="border:1px solid #cbd5e1;background:#fff;border-radius:8px;width:30px;height:30px;font-size:18px;cursor:pointer;">&times;</button>
            </div>
            <div id="ew-dc-body" style="font-size:13px;color:#475569;">Loading case file...</div>
        </div>`;
        document.body.appendChild(modal);
        const close = () => modal.remove();
        modal.querySelector('#ew-dc-close').onclick = close;
        modal.addEventListener('click', (e) => { if (e.target === modal) close(); });

        const renderCase = async () => {
            const body = modal.querySelector('#ew-dc-body');
            try {
                const d = await api(`/api/platform/disputes/${disputeId}`);
                const msgs = Array.isArray(d.messages) ? d.messages : [];
                body.innerHTML = `
                    <div style="padding:12px;border-radius:12px;background:#fff1f2;border:1px solid #fecdd3;color:#9f1239;margin-bottom:12px;">
                        <div style="display:flex;justify-content:space-between;gap:8px;flex-wrap:wrap;">
                            <strong>${esc(d.caseCode || ('DSP-' + d.id))} · ${esc(d.reason || 'Dispute')}</strong>
                            <span style="font-weight:800;font-size:11px;padding:2px 8px;border-radius:999px;background:#fff;border:1px solid #fecdd3;">${esc(String(d.status || 'OPEN').replace(/_/g, ' '))}</span>
                        </div>
                        <div style="margin-top:6px;font-size:12.5px;">${esc(d.contextTitle || '')}</div>
                        <div style="margin-top:6px;font-size:12.5px;color:#0f172a;">${esc(d.description || '')}</div>
                    </div>
                    <div style="font-weight:700;margin-bottom:6px;color:#0f172a;">Mediation Thread (${msgs.length})</div>
                    <div style="max-height:220px;overflow-y:auto;border:1px solid #e2e8f0;border-radius:10px;padding:10px;display:grid;gap:8px;margin-bottom:12px;background:#f8fafc;">
                        ${msgs.length ? msgs.map(m => `<div style="background:#fff;border:1px solid #e2e8f0;border-radius:8px;padding:8px 10px;">
                            <div style="font-size:11.5px;color:#64748b;"><strong>${esc(m.senderName || m.senderRole || 'Party')}</strong> · ${esc(String(m.createdAt || '').replace('T', ' ').slice(0, 16))}</div>
                            <div style="margin-top:3px;color:#0f172a;">${esc(m.message || '')}</div>
                        </div>`).join('') : '<div style="color:#64748b;font-size:12px;">No mediation messages yet.</div>'}
                    </div>
                    <form id="ew-dc-msg-form" style="display:flex;gap:8px;">
                        <input id="ew-dc-msg-input" type="text" required placeholder="Add mediation reply or update..." style="flex:1;padding:8px 10px;border:1px solid #cbd5e1;border-radius:8px;font-size:13px;">
                        <button type="submit" style="padding:8px 14px;border:none;background:#0f172a;color:#fff;border-radius:8px;font-weight:700;cursor:pointer;">Send</button>
                    </form>`;
                body.querySelector('#ew-dc-msg-form')?.addEventListener('submit', async (ev) => {
                    ev.preventDefault();
                    const inp = body.querySelector('#ew-dc-msg-input');
                    const txt = (inp?.value || '').trim();
                    if (!txt) return;
                    await api(`/api/platform/disputes/${disputeId}/messages`, {
                        method: 'POST',
                        body: JSON.stringify({ message: txt })
                    });
                    await renderCase();
                });
            } catch (err) {
                body.innerHTML = `<div style="color:#b91c1c;">Could not load dispute case: ${esc(err.message)}</div>`;
            }
        };
        await renderCase();
    }

    window.EWDisputeCenter = {
        openRaiseModal: openRaiseDisputeModal,
        openCaseModal: async (disputeId) => {
            selectedDisputeId = disputeId ? String(disputeId) : null;
            if (window.EWPlatformHub) await window.EWPlatformHub.openTab('disputes');
            else await openStandaloneCaseModal(disputeId);
        },
        openDisputesTab: async () => {
            selectedDisputeId = null;
            if (window.EWPlatformHub) await window.EWPlatformHub.openTab('disputes');
        }
    };

    const initSharedHub = () => {
        mountLauncherAndDrawer();
        ensureWorkflowChatWidgets();
        setTimeout(() => {
            refreshBadge();
            syncConnectButtons();
            mountDashboardAdminAnnouncementsBanner();
            mountDashboardEventPostsBanner();
            mountDashboardCastingPostsBanner();
        }, 600);
        if (!window.__ewAdminAnnPoll) {
            window.__ewAdminAnnPoll = setInterval(() => {
                if (!document.hidden) mountDashboardAdminAnnouncementsBanner(false).catch(() => {});
            }, 20000);
        }
        if (document.body) {
            const obs = new MutationObserver((mutations) => {
                if (isSyncingConnectButtons) return;
                const hasRelevant = mutations.some(m => {
                    const t = m.target;
                    if (t && t.closest && (t.closest('#ew-wf-chat-drawer') || t.closest('#ew-shared-hub-drawer'))) return false;
                    return Array.from(m.addedNodes || []).some(n =>
                        n.nodeType === 1 && !n.classList?.contains('ew-btn-ripple') && (
                            n.matches?.('[data-ew-connect-user],[data-ew-connect-talent],[data-ew-connect-artist],[data-ew-connect-booking]') ||
                            n.querySelector?.('[data-ew-connect-user],[data-ew-connect-talent],[data-ew-connect-artist],[data-ew-connect-booking]')
                        )
                    );
                });
                if (!hasRelevant) return;
                clearTimeout(syncConnectTimer);
                syncConnectTimer = setTimeout(() => {
                    syncConnectButtons();
                    if (cachedAdminAnnouncements && cachedAdminAnnouncements.length && !document.getElementById('ew-admin-announcements-strip')) {
                        mountDashboardAdminAnnouncementsBanner(true);
                    }
                    if (cachedBannerPosts && cachedBannerPosts.length && !document.getElementById('ew-global-event-posts-strip')) {
                        mountDashboardEventPostsBanner(true);
                    }
                }, 180);
            });
            obs.observe(document.body, { childList: true, subtree: true });
        }
        if (!window.__ewAiChatbotInitialized && !document.getElementById('ew-ai-chatbot-script')) {
            const aiScript = document.createElement('script');
            aiScript.id = 'ew-ai-chatbot-script';
            aiScript.src = '/js/ai-chatbot.js?v=8';
            document.body.appendChild(aiScript);
        }
    };
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', initSharedHub);
    } else {
        initSharedHub();
    }
})();
