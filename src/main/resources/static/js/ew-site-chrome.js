(() => {
    'use strict';

    function isDashboardPage() {
        const path = (window.location.pathname || '').toLowerCase();
        if (path.startsWith('/dashboards/') || path === '/dashboard.html') return true;
        return Boolean(document.querySelector(
            '.ew-topbar, .topbar, .ew-navbar, .studio-topbar, header.ew-header, header.ew-navbar, .ew-shell, .app-layout, .dash-shell, #vendor-sidebar, #org-sidebar, #workspaceSide'
        ));
    }

    function injectSiteHeader() {
        if (isDashboardPage()) return;
        if (document.querySelector('.ew-site-header')) return;
        const hasDashboardTopbar = Boolean(document.querySelector('.ew-topbar, .topbar, .ew-navbar, .studio-topbar, header.ew-header, header.ew-navbar'));
        if (hasDashboardTopbar) return;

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
        if (isDashboardPage()) {
            document.getElementById('ew-site-footer')?.remove();
            return;
        }
        if (document.querySelector('.ew-site-footer, footer.ew-footer')) return;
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
                            <li><a href="/actors-login.html">Professionals Portal</a></li>
                            <li><a href="/users-login.html">Users &amp; Audience</a></li>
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

    function init() {
        injectSiteHeader();
        injectSiteFooter();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();
