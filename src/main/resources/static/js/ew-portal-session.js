(() => {
    'use strict';

    const TAB_ROLE_KEY = 'ew_tab_portal_role';
    const UNIFIED_ROLES = new Set(['ACTOR', 'INFLUENCER', 'USER']);

    function getPathRoleHint() {
        const path = (window.location.pathname || '').toLowerCase();
        if (path.endsWith('/dashboards/events.html')) return 'EVENT_MANAGEMENT';
        if (path.endsWith('/dashboards/vendors.html') || path.endsWith('/dashboards/service-vendor.html')) return 'VENDOR';
        if (path.endsWith('/dashboards/brands.html')
            || path.endsWith('/brand/dashboard')
            || path.endsWith('/brand/onboarding')) return 'BRAND';
        if (path.endsWith('/dashboards/investor.html')) return 'INVESTOR';
        if (path.endsWith('/dashboards/casting.html')
            || path === '/dashboard.html'
            || path === '/passes.html'
            || path === '/company-status.html') return 'CASTING';
        if (path.endsWith('/dashboards/production-house.html')) return 'PRODUCTION_HOUSE';
        if (path.endsWith('/dashboards/admin.html') || path.endsWith('/admin/dashboard.html')) return 'ADMIN';
        if (path.endsWith('/dashboards/users.html')) return 'USER';
        if (path.endsWith('/dashboards/actors.html')) return 'ACTOR';
        if (path.endsWith('/dashboards/influencer.html')) return 'INFLUENCER';
        if (path.endsWith('/dashboards/unified.html')) {
            const urlRole = String(new URLSearchParams(window.location.search).get('role') || '').trim().toUpperCase();
            if (UNIFIED_ROLES.has(urlRole)) return urlRole;
            try {
                const stored = String(sessionStorage.getItem(TAB_ROLE_KEY) || '').trim().toUpperCase();
                if (UNIFIED_ROLES.has(stored)) return stored;
            } catch {
                // ignore storage errors
            }
            return 'ACTOR,INFLUENCER,USER';
        }
        return '';
    }

    function setTabPortalRole(role) {
        const clean = String(role || '').trim().toUpperCase();
        if (!clean) return;
        try {
            sessionStorage.setItem(TAB_ROLE_KEY, clean);
        } catch {
            // ignore storage errors
        }
    }

    function clearTabPortalRole() {
        try {
            sessionStorage.removeItem(TAB_ROLE_KEY);
        } catch {
            // ignore
        }
    }

    function isSameOriginApiUrl(urlStr) {
        if (!urlStr) return false;
        try {
            const u = new URL(urlStr, window.location.origin);
            return u.origin === window.location.origin && u.pathname.startsWith('/api/');
        } catch {
            return false;
        }
    }

    function patchFetch() {
        if (window.__ewPortalFetchWrapped || typeof window.fetch !== 'function') return;
        const origFetch = window.fetch.bind(window);
        window.__ewPortalFetchWrapped = true;

        window.fetch = function (input, init) {
            const urlStr = typeof input === 'string'
                ? input
                : (input && typeof input.url === 'string' ? input.url : '');
            const portalHint = getPathRoleHint();
            if (!portalHint || !isSameOriginApiUrl(urlStr)) {
                return origFetch(input, init);
            }

            let headers;
            if (init && init.headers) {
                headers = new Headers(init.headers);
            } else if (typeof Request !== 'undefined' && input instanceof Request) {
                headers = new Headers(input.headers);
            } else {
                headers = new Headers();
            }
            if (!headers.has('X-EW-Portal-Role')) {
                headers.set('X-EW-Portal-Role', portalHint);
            }

            const pathname = new URL(urlStr, window.location.origin).pathname;
            const reqPromise = (typeof Request !== 'undefined' && input instanceof Request && !init)
                ? origFetch(new Request(input, { headers }))
                : origFetch(input, init ? Object.assign({}, init, { headers }) : { headers });

            if (pathname === '/api/auth/logout') {
                return reqPromise.finally(() => {
                    const roles = portalHint.split(',').map((r) => r.trim().toUpperCase());
                    try {
                        const tabRole = String(sessionStorage.getItem(TAB_ROLE_KEY) || '').toUpperCase();
                        if (!tabRole || roles.includes(tabRole)) {
                            clearTabPortalRole();
                        }
                    } catch {
                        clearTabPortalRole();
                    }
                });
            }
            return reqPromise;
        };
    }

    patchFetch();

    window.__EWPortalSession = {
        getRoles: getPathRoleHint,
        setRole: setTabPortalRole,
        clearRole: clearTabPortalRole
    };
})();
