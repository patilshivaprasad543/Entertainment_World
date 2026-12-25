(() => {
    'use strict';

    const bootScript = document.getElementById('ew-unified-boot') || document.currentScript;

    function parseScriptList(raw) {
        return String(raw || '')
            .split(',')
            .map((s) => s.trim())
            .filter(Boolean);
    }

    function loadScriptSequential(src) {
        return new Promise((resolve) => {
            const s = document.createElement('script');
            s.src = src;
            s.async = false;
            s.onload = () => resolve(true);
            s.onerror = () => {
                console.error('Failed to load dashboard script:', src);
                resolve(false);
            };
            document.body.appendChild(s);
        });
    }

    function resolveFallbackLoginUrl() {
        return '/unified-login.html';
    }

    function pruneAndUnwrapScope(activeScope) {
        const inactiveScope = activeScope === 'USER' ? 'PRO' : 'USER';
        document.querySelectorAll(`[data-ew-role-scope="${inactiveScope}"]`).forEach((el) => {
            el.remove();
        });
        document.querySelectorAll(`[data-ew-role-scope="${activeScope}"]`).forEach((el) => {
            if (el.classList.contains('ew-role-scope-group')) {
                el.replaceWith(...el.childNodes);
            } else {
                el.removeAttribute('data-ew-role-scope');
            }
        });
    }

    async function bootUnifiedDashboard() {
        let user = null;
        try {
            const res = await fetch('/api/auth/session', { credentials: 'same-origin', cache: 'no-store' });
            if (!res.ok) {
                window.location.replace(resolveFallbackLoginUrl());
                return;
            }
            user = await res.json();
        } catch {
            window.location.replace(resolveFallbackLoginUrl());
            return;
        }

        const actualRole = String(user?.role || '').trim().toUpperCase();
        if (actualRole === 'USER') {
            window.location.replace('/dashboards/users.html' + window.location.search);
            return;
        }
        if (actualRole !== 'ACTOR' && actualRole !== 'INFLUENCER') {
            if (user?.dashboardUrl && !String(user.dashboardUrl).includes('/dashboards/unified.html')) {
                window.location.replace(user.dashboardUrl);
                return;
            }
            window.location.replace(resolveFallbackLoginUrl());
            return;
        }
        window.__EWPortalSession?.setRole?.(actualRole);

        const params = new URLSearchParams(window.location.search);
        const requestedView = String(params.get('view') || '').trim();

        const isUser = false;
        const activeScope = 'PRO';
        const loginUrl = '/unified-login.html';

        pruneAndUnwrapScope(activeScope);

        document.body.dataset.role = isUser ? 'USER' : 'ACTOR';
        document.body.dataset.actualRole = actualRole;
        document.body.dataset.login = loginUrl;

        const brandSub = document.querySelector('.ew-brand-sub');
        const sidebarTitle = document.getElementById('ew-unified-sidebar-title');
        if (isUser) {
            document.title = 'Unified Dashboard (User) — Entertainment World';
            if (brandSub) brandSub.textContent = 'UNIFIED DASHBOARD • USER';
            if (sidebarTitle) sidebarTitle.textContent = 'WORKSPACE MENU';
        } else if (actualRole === 'INFLUENCER') {
            document.title = 'Unified Dashboard (Creator & Pro) — Entertainment World';
            if (brandSub) brandSub.textContent = 'UNIFIED DASHBOARD • CREATOR & PRO';
            if (sidebarTitle) sidebarTitle.textContent = 'WORKSPACE MENU';
        } else {
            document.title = 'Unified Dashboard (Professional) — Entertainment World';
            if (brandSub) brandSub.textContent = 'UNIFIED DASHBOARD • PROFESSIONAL';
            if (sidebarTitle) sidebarTitle.textContent = 'WORKSPACE MENU';
        }

        if (!isUser) {
            document.getElementById('topbar-signout-btn')?.addEventListener('click', () => {
                document.getElementById('signout-btn')?.click();
            });
        }

        document.body.classList.remove('ew-unified-booting');

        const commonBefore = parseScriptList(bootScript?.dataset?.commonBefore);
        const roleScripts = parseScriptList(isUser ? bootScript?.dataset?.userScripts : bootScript?.dataset?.proScripts);
        const commonAfter = parseScriptList(bootScript?.dataset?.commonAfter);

        for (const src of [...commonBefore, ...roleScripts, ...commonAfter]) {
            await loadScriptSequential(src);
        }

        if (requestedView) {
            const targetBtn = document.querySelector(`.ew-nav-item[data-view="${CSS.escape(requestedView)}"]`)
                || document.querySelector(`[data-goto-view="${CSS.escape(requestedView)}"]`);
            if (targetBtn) targetBtn.click();
        }
    }

    bootUnifiedDashboard();
})();
