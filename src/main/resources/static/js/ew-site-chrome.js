(() => {
    'use strict';

    function isDashboardPage() {
        const path = (window.location.pathname || '').toLowerCase();
        return path.startsWith('/dashboards/') || path === '/dashboard.html' || path.startsWith('/admin/');
    }

    const ROOT_HOME_CSS = '/css/ew-home-template.css?v=2';
    const ROOT_LOGIN_CSS = '/css/ew-login-template.css?v=6';
    const ROOT_DASHBOARD_CSS = '/css/ew-root-template.css?v=30';

    function detectPageKind() {
        const body = document.body;
        const explicit = body?.getAttribute('data-ew-page');
        if (explicit === 'home' || explicit === 'login' || explicit === 'dashboard') {
            return explicit;
        }

        const path = String(window.location.pathname || '').toLowerCase();

        // 1. Login portals (all existing + any future *-login.html / signin pages)
        if (body?.hasAttribute('data-ew-login')
            || path === '/login.html'
            || /-login\.html$/.test(path)
            || /\/login\/?$/.test(path)
            || /signin/.test(path)
            || body?.classList.contains('ew-login-page')
            || Boolean(document.querySelector('.ew-login-card, .ew-login-main'))) {
            return 'login';
        }

        // 2. Home / landing page
        if (path === '/'
            || path === '/index.html'
            || body?.classList.contains('ew-tk-body')) {
            return 'home';
        }

        // 3. Dashboards & authenticated portal pages (all existing + future)
        if (body?.hasAttribute('data-ew-dashboard')
            || path.includes('/dashboards/')
            || path === '/dashboard.html'
            || /-dashboard\.html$/.test(path)
            || path === '/passes.html'
            || path === '/company-status.html'
            || path === '/pricing.html'
            || path === '/public-brand.html'
            || path.startsWith('/admin/')
            || Boolean(document.querySelector('.ew-topbar, .dash-shell, .ew-shell'))) {
            return 'dashboard';
        }

        return 'default';
    }

    function ensureStylesheet(href, matchSubstring, markerAttr) {
        if (document.querySelector(`link[href*="${matchSubstring}"]`)) return;
        const link = document.createElement('link');
        link.rel = 'stylesheet';
        link.href = href;
        link.setAttribute(markerAttr, 'true');
        document.head.appendChild(link);
    }

    function ensureRootThemeTemplate() {
        const kind = detectPageKind();
        if (document.body && kind !== 'default' && !document.body.getAttribute('data-ew-page')) {
            document.body.setAttribute('data-ew-page', kind);
        }

        if (kind === 'home') {
            ensureStylesheet(ROOT_HOME_CSS, 'ew-home-template.css', 'data-ew-auto-home-theme');
            return;
        }

        if (kind === 'login') {
            ensureStylesheet(ROOT_LOGIN_CSS, 'ew-login-template.css', 'data-ew-auto-login-theme');
            return;
        }

        if (kind === 'dashboard') {
            ensureStylesheet(ROOT_DASHBOARD_CSS, 'ew-root-template.css', 'data-ew-auto-dashboard-theme');
        }
    }

    function injectSiteHeader() {
        if (isDashboardPage()) return;
        if (document.querySelector('.ew-site-header')) return;
        const hasExistingHeader = Boolean(document.querySelector(
            '.ew-topbar, .topbar, .ew-navbar, .studio-topbar, header.ew-header, header.ew-navbar, header.ew-header-wrap, body[data-ew-page="home"] header'
        ));
        if (hasExistingHeader) return;

        const header = document.createElement('header');
        header.className = 'ew-site-header';
        header.innerHTML = `
            <nav class="ew-site-navbar" aria-label="Primary Navigation">
                <div class="ew-site-container ew-site-nav-inner">
                    <a href="/index.html" class="ew-site-brand" aria-label="Entertainment World Home">
                        <span class="ew-site-brand-mark" aria-hidden="true">
                            <img src="/images/ew-logo.png" alt="Entertainment World Logo" class="ew-site-logo-img">
                        </span>
                        <span class="ew-site-brand-text">
                            <strong>Entertainment World&trade;</strong>
                            <small>Talent &bull; Production &bull; Events &bull; Brands</small>
                        </span>
                    </a>
                    <ul class="ew-site-nav-links">
                        <li><a href="/index.html">Home</a></li>
                        <li><a href="/index.html#about-us">About Us</a></li>
                        <li><a href="/index.html#categories">Categories</a></li>
                        <li><a href="/index.html#how-it-works">How It Works</a></li>
                        <li><a href="/index.html#contact">Contact</a></li>
                    </ul>
                </div>
            </nav>
        `;
        document.body.insertBefore(header, document.body.firstChild);
        document.body.classList.add('ew-has-site-header');
    }

    function injectSiteFooter() {
        if (isDashboardPage()) return;
        if (document.querySelector('.ew-site-footer, footer.ew-footer, footer#contact, body[data-ew-page="home"] footer')) return;
        const footer = document.createElement('footer');
        footer.className = 'ew-site-footer';
        footer.id = 'ew-site-footer';
        footer.innerHTML = `
            <div class="ew-site-container">
                <div class="ew-site-footer-grid">
                    <div class="ew-site-footer-brand">
                        <div class="ew-site-footer-logo-row">
                            <img src="/images/ew-logo.png" alt="Entertainment World Logo" class="ew-site-logo-img">
                            <strong>Entertainment World&trade;</strong>
                        </div>
                        <p>A full-service entertainment business platform connecting professionals, casting houses, event organizers, venues, vendors, brands, and audiences.</p>
                    </div>
                    <div class="ew-site-footer-col">
                        <h4>Quick Links</h4>
                        <ul>
                            <li><a href="/index.html">Home</a></li>
                            <li><a href="/index.html#about-us">About Us</a></li>
                            <li><a href="/index.html#how-it-works">How It Works</a></li>
                            <li><a href="/pricing.html">Pricing</a></li>
                            <li><a href="/passes.html">Event Passes</a></li>
                        </ul>
                    </div>
                    <div class="ew-site-footer-col">
                        <h4>Industry Categories</h4>
                        <ul>
                            <li><a href="/index.html#categories">Actors &amp; Models</a></li>
                            <li><a href="/index.html#categories">Film Production &amp; Directors</a></li>
                            <li><a href="/index.html#categories">Event Management</a></li>
                            <li><a href="/index.html#categories">Venues &amp; Equipment Rentals</a></li>
                            <li><a href="/index.html#categories">Brand Promotions &amp; Influencers</a></li>
                        </ul>
                    </div>
                    <div class="ew-site-footer-col">
                        <h4>User Portals</h4>
                        <ul>
                            <li><a href="/unified-login.html">Professionals Portal</a></li>
                            <li><a href="/login.html">Casting &amp; Production</a></li>
                            <li><a href="/vendors-login.html">Vendors &amp; Venues</a></li>
                            <li><a href="/events-login.html">Event Management</a></li>
                            <li><a href="/brands-login.html">Brand Promotions</a></li>
                            <li><a href="/investor-login.html">Investor Deal Rooms</a></li>
                        </ul>
                    </div>
                    <div class="ew-site-footer-col">
                        <h4>Contact &amp; Legal</h4>
                        <ul>
                            <li><span>Hyderabad, Telangana, India</span></li>
                            <li><a href="mailto:info@entertainmentworld.com">info@entertainmentworld.com</a></li>
                            <li><a href="tel:+919876543210">+91 98765 43210</a></li>
                            <li><a href="/index.html#contact">Send an Enquiry &rarr;</a></li>
                        </ul>
                    </div>
                </div>
                <div class="ew-site-footer-bottom">
                    <span>&copy; 2026 Entertainment World&trade;. All Rights Reserved.</span>
                    <span><a href="/index.html">Entertainment World Platform</a></span>
                </div>
            </div>
        `;
        document.body.appendChild(footer);
    }

    function resolveNotifTarget(notif) {
        const directUrl = notif?.targetUrl || notif?.actionUrl || notif?.redirectUrl || notif?.link || notif?.url;
        if (directUrl && typeof directUrl === 'string' && (/^\/[a-z0-9]/i.test(directUrl) || /^https?:\/\//i.test(directUrl))) {
            return { type: 'url', value: directUrl };
        }
        const blob = `${notif?.title || ''} ${notif?.message || ''} ${notif?.category || ''} ${notif?.type || ''} ${notif?.module || ''}`.toLowerCase();
        const path = String(window.location.pathname || '').toLowerCase();
        const role = String(document.body?.dataset?.role || '').toUpperCase();

        // Professional Dashboard (/dashboards/unified.html)
        if (path.includes('unified.html') || role === 'UNIFIED' || role === 'ACTOR' || role === 'USER') {
            if (/audition|self-tape|reschedule|interview/.test(blob)) return { type: 'view', value: 'audition-invitations' };
            if (/shoot|call sheet|schedule|calendar/.test(blob)) return { type: 'view', value: 'my-schedule' };
            if (/contract|agreement|\bsign/.test(blob)) return { type: 'view', value: 'contracts' };
            if (/payment|payout|invoice|advance|settlement|wallet|escrow/.test(blob)) return { type: 'view', value: 'payments' };
            if (/\bevent|pass\b|ticket|organizer/.test(blob)) return { type: 'view', value: 'event-invitations' };
            if (/brand|campaign|seeding|deliverable|collab|influencer/.test(blob)) return { type: 'view', value: 'brand-invitations' };
            if (/plan|subscription|upgrade|renewal|\btier\b/.test(blob)) return { type: 'view', value: 'plans' };
            if (/support|ticket|complaint|help/.test(blob)) return { type: 'view', value: 'support' };
            if (/follow|connect|request|profile|kyc|verif/.test(blob)) return { type: 'view', value: 'profile' };
            if (/announce|broadcast|policy/.test(blob)) return { type: 'view', value: 'dashboard' };
            return { type: 'view', value: 'applications' };
        }

        // Casting Companies Dashboard (/dashboard.html)
        if (path === '/dashboard.html' || path.includes('casting')) {
            if (/face request|production house/.test(blob)) return { type: 'casting', value: 'face-requests' };
            if (/audition|self-tape|reschedule/.test(blob)) return { type: 'casting', value: 'auditions' };
            if (/contract|agreement|offer/.test(blob)) return { type: 'casting', value: 'contracts' };
            if (/shoot|schedule/.test(blob)) return { type: 'casting', value: 'schedule' };
            if (/plan|subscription|pass|billing/.test(blob)) return { type: 'casting', value: 'active-plan' };
            if (/review|rating/.test(blob)) return { type: 'casting', value: 'reviews' };
            if (/project|casting call/.test(blob)) return { type: 'casting', value: 'projects' };
            return { type: 'casting', value: 'applications' };
        }

        // Admin Dashboard (/dashboards/admin.html)
        if (path.includes('admin')) {
            if (/kyc|verif|compliance|document|approv/.test(blob)) return { type: 'view', value: 'approvals' };
            if (/contract|payment|settlement|invoice|transaction|escrow/.test(blob)) return { type: 'view', value: 'payments' };
            if (/plan|subscription|billing|renewal/.test(blob)) return { type: 'view', value: 'subscriptions' };
            if (/audit|\blog\b/.test(blob)) return { type: 'view', value: 'audit-logs' };
            if (/announce|broadcast/.test(blob)) return { type: 'view', value: 'announcements' };
            if (/report|live|stat/.test(blob)) return { type: 'view', value: 'reports' };
            if (/production house/.test(blob)) return { type: 'view', value: 'production-houses' };
            if (/face request/.test(blob)) return { type: 'view', value: 'face-requests' };
            return { type: 'view', value: 'monitoring' };
        }

        // Generic matching for Brands / Events / Vendors / Investor / Production House
        if (/contract|agreement/.test(blob)) return { type: 'smart', words: ['contract', 'agreement'] };
        if (/payment|payout|invoice|settlement|wallet|escrow/.test(blob)) return { type: 'smart', words: ['payment', 'invoice', 'billing', 'settlement', 'wallet'] };
        if (/plan|subscription|upgrade|renewal/.test(blob)) return { type: 'smart', words: ['plan', 'subscription', 'billing'] };
        if (/enquiry|booking|request|invite/.test(blob)) return { type: 'smart', words: ['booking', 'enquir', 'request', 'invite'] };
        if (/campaign|promo/.test(blob)) return { type: 'smart', words: ['campaign', 'promo'] };
        if (/event|schedule/.test(blob)) return { type: 'smart', words: ['event', 'schedule'] };
        if (/kyc|verif|profile|settings/.test(blob)) return { type: 'smart', words: ['profile', 'kyc', 'verif', 'settings'] };
        if (/review|rating/.test(blob)) return { type: 'smart', words: ['review', 'rating'] };
        if (/face request/.test(blob)) return { type: 'smart', words: ['face request'] };
        return { type: 'smart', words: ['overview', 'dashboard', 'home'] };
    }

    window.EWNotifNavigate = function (notif) {
        const target = resolveNotifTarget(notif || {});
        if (target.type === 'url') {
            window.location.href = target.value;
            return true;
        }
        if (target.type === 'casting' && typeof window.switchSection === 'function') {
            window.switchSection(target.value);
            return true;
        }
        if (target.type === 'view') {
            const btn = document.querySelector(`.ew-nav-item[data-view="${target.value}"], [data-goto-view="${target.value}"], .side-link[data-sec="${target.value}"], .nav-item[data-view="${target.value}"], .ph-nav-btn[data-view="${target.value}"]`);
            if (btn) { btn.click(); return true; }
            if (typeof window.switchSection === 'function') { window.switchSection(target.value); return true; }
        }
        if (target.type === 'smart' && Array.isArray(target.words)) {
            const navBtns = Array.from(document.querySelectorAll('.ew-nav-item, .nav-item, .side .nav, .side-link, .ph-nav-btn, [data-view], [data-tab], [data-section]'));
            for (const w of target.words) {
                const match = navBtns.find((el) => String(el.textContent || el.dataset?.view || el.dataset?.tab || '').toLowerCase().includes(w));
                if (match) { match.click(); return true; }
            }
        }
        return false;
    };

    function init() {
        ensureRootThemeTemplate();
        injectSiteHeader();
        injectSiteFooter();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();
