(() => {
    const path = window.location.pathname.toLowerCase();
    const role = (document.body.dataset.role || (
        path.includes('service-vendors-register') ? 'SERVICE_VENDOR' :
        path.includes('admin-login') ? 'ADMIN' :
        path.includes('brands-login') ? 'BRAND' :
        path.includes('events-login') ? 'EVENT_MANAGEMENT' :
        path.includes('influencer-login') ? 'INFLUENCER' :
        path.includes('investor-login') ? 'INVESTOR' :
        path.includes('users-login') ? 'USER' :
        path.includes('vendors-login') ? 'VENDOR' :
        path.includes('actors-login') ? 'ACTOR' :
        'CASTING'
    )).toUpperCase();

    const todayLabel = new Date().toLocaleDateString('en-IN', { year: 'numeric', month: 'long', day: 'numeric' });

    const PORTAL_META = {
        ADMIN: {
            title: 'ENTERTAINMENT WORLD — PLATFORM ADMIN GOVERNANCE TERMS',
            party: 'Platform Administrator ("Administrator")',
            scope: 'administrative governance, KYC verification review, user/partner moderation, subscription & fee configuration, audit log inspection, and platform security operations',
            specific: [
                '<h3>4. ADMINISTRATIVE GOVERNANCE &amp; VERIFICATION</h3><p>4.1. Administrators must review partner KYC documents, verification requests, and user reports objectively, lawfully, and in accordance with Entertainment World compliance standards.</p><p>4.2. Approval, rejection, suspension, or reactivation actions are permanently recorded in the Platform Audit Log.</p>',
                '<h3>5. DATA CONFIDENTIALITY &amp; PRIVILEGE CONTROL</h3><p>5.1. Administrators must not export, share, or misuse personal data, KYC documents, financial records, or private communications outside authorised platform operations.</p><p>5.2. Subscription plan pricing, quotas, and feature flags configured by Admin take effect as published and must be applied transparently.</p>'
            ]
        },
        BRAND: {
            title: 'ENTERTAINMENT WORLD — BRAND PROMOTIONS TERMS & CONDITIONS',
            party: 'Brand / Agency / D2C Marketer ("Brand")',
            scope: 'brand registration, campaign publishing, creator discovery, direct hire & multi-slot engagements, consolidated escrow funding, deliverable approvals, and GST invoicing',
            specific: [
                '<h3>4. CAMPAIGN BRIEFS, TALENT HIRING &amp; ESCROW</h3><p>4.1. Brands must publish accurate campaign briefs, deliverables, timelines, usage rights, and compensation terms before confirming creators.</p><p>4.2. Where consolidated escrow or milestone settlement is used, Brands must fund agreed amounts prior to shoot execution and review submitted deliverables in good faith.</p>',
                '<h3>5. ADVERTISING COMPLIANCE &amp; IP</h3><p>5.1. Brands must comply with applicable advertising standards (including ASCI disclosure guidelines), consumer protection laws, and agreed creator likeness/usage durations.</p><p>5.2. Brands must not request unlawful, misleading, or unapproved promotional claims.</p>'
            ]
        },
        EVENT_MANAGEMENT: {
            title: 'ENTERTAINMENT WORLD — EVENT MANAGEMENT TERMS & CONDITIONS',
            party: 'Event Organizer / Management Company ("Organizer")',
            scope: 'event creation, publishing event opportunities, booking actors/influencers, enquiring & booking venues and service vendors, schedule management, and event payments',
            specific: [
                '<h3>4. EVENT LISTINGS, BOOKINGS &amp; VENUES</h3><p>4.1. Organizers must provide accurate event dates, venue details, expected guest counts, schedules, and offered fees when inviting Professionals, Venues, or Service Vendors.</p><p>4.2. Confirmed bookings, counteroffers, and contracts are binding according to the agreed cancellation and settlement schedule.</p>',
                '<h3>5. SAFETY &amp; ON-SITE COMPLIANCE</h3><p>5.1. Organizers are responsible for lawful venue permits, crowd safety, working hours, and safe working conditions for booked talent and crew.</p>'
            ]
        },
        INFLUENCER: {
            title: 'ENTERTAINMENT WORLD — INFLUENCER & CREATOR TERMS & CONDITIONS',
            party: 'Influencer / Content Creator ("Creator")',
            scope: 'creator profile management, brand campaign applications & invitations, event appearances, casting opportunities, deliverable submissions, and payouts',
            specific: [
                '<h3>4. CREATOR PROFILE, METRICS &amp; DELIVERABLES</h3><p>4.1. Creators must provide truthful audience metrics, portfolio links, and original content, and must not artificially inflate followers, views, or engagement.</p><p>4.2. Accepted brand and event deliverables must be submitted on time and comply with paid partnership disclosure rules.</p>',
                '<h3>5. IMAGE, VOICE &amp; USAGE RIGHTS</h3><p>5.1. Creators retain ownership of original content except for usage rights explicitly licensed to Brands or Event Organizers in the accepted campaign brief.</p>'
            ]
        },
        INVESTOR: {
            title: 'ENTERTAINMENT WORLD — INVESTOR PORTAL TERMS & CONDITIONS',
            party: 'Investor / Production Financier ("Investor")',
            scope: 'investor KYC verification, reviewing film/event/production pitches, submitting funding interest, and managing confidential project evaluations',
            specific: [
                '<h3>4. INVESTMENT EVALUATION &amp; RISK DISCLAIMER</h3><p>4.1. Entertainment World is a technology marketplace connecting Investors with verified production houses and creators; it does not act as a SEBI-registered investment advisor, broker, or underwriter.</p><p>4.2. All investment commitments, equity/revenue-share agreements, and due diligence are governed by separate binding agreements between the Investor and the respective project entity.</p>',
                '<h3>5. CONFIDENTIALITY OF PITCH DECKS</h3><p>5.1. Scripts, budgets, financial projections, and pitch decks accessed on the Platform are strictly confidential and may not be copied, shared, or exploited without written consent.</p>'
            ]
        },
        CASTING: {
            title: 'ENTERTAINMENT WORLD — CASTING PRODUCTIONS TERMS & CONDITIONS',
            party: 'Casting Studio / Production House ("Studio")',
            scope: 'studio KYC verification, publishing casting calls, reviewing talent applications, scheduling auditions, issuing contracts, and booking service vendors',
            specific: [
                '<h3>4. CASTING CALLS &amp; AUDITION CONDUCT</h3><p>4.1. Studios must publish genuine casting calls with accurate role descriptions, compensation, audition modes, and deadlines, and must never charge unlawful upfront fees to applicants.</p><p>4.2. Audition self-tapes, headshots, and personal contact details of applicants may only be used for evaluating the stated project.</p>',
                '<h3>5. PASSES, CONTRACTS &amp; TALENT SAFETY</h3><p>5.1. Studio passes/subscriptions are required for active casting workflows and are governed by Admin-configured plan terms. Studios must maintain safe, respectful audition environments.</p>'
            ]
        },
        USER: {
            title: 'ENTERTAINMENT WORLD — USER & AUDIENCE TERMS & CONDITIONS',
            party: 'Registered User / Audience Member ("User")',
            scope: 'browsing movies, trailers, brand promotions, live events, verified talent profiles, booking event passes, and submitting organizer enquiries',
            specific: [
                '<h3>4. EVENT PASSES, BOOKINGS &amp; CANCELLATIONS</h3><p>4.1. Event tickets, digital pass codes, and organizer enquiries are subject to availability, venue rules, and the organizer&apos;s disclosed cancellation/refund policy.</p><p>4.2. Users must not duplicate, resell, or forge digital pass codes.</p>',
                '<h3>5. COMMUNITY CONDUCT</h3><p>5.1. Users must interact respectfully with creators, organizers, and support teams, and must not misuse public profiles or contact features for spam or harassment.</p>'
            ]
        },
        VENDOR: {
            title: 'ENTERTAINMENT WORLD — VENUE & STUDIO VENDOR TERMS & CONDITIONS',
            party: 'Venue / Studio Owner ("Vendor")',
            scope: 'venue & studio registration, listing spaces, availability calendars, pricing, handling organizer enquiries, quotations, and venue bookings',
            specific: [
                '<h3>4. VENUE LISTINGS, PRICING &amp; AVAILABILITY</h3><p>4.1. Vendors must maintain accurate venue capacities, amenities, location URLs, media, and up-to-date availability calendars.</p><p>4.2. Confirmed quotations and venue bookings are binding on the agreed dates and terms.</p>',
                '<h3>5. COMPLIANCE &amp; SAFETY</h3><p>5.1. Vendors must hold valid property/operational permits, fire &amp; safety clearances, and provide the booked space in clean, safe working condition.</p>'
            ]
        },
        SERVICE_VENDOR: {
            title: 'ENTERTAINMENT WORLD — SERVICE VENDOR TERMS & CONDITIONS',
            party: 'Production / Event Service Vendor ("Service Vendor")',
            scope: 'category registration (Camera, Audio, Makeup, Lighting, Transport, Catering, etc.), service catalog, quotations, invoices, and bookings from Organizers, Studios & Professionals',
            specific: [
                '<h3>4. SERVICE DELIVERY &amp; QUOTATIONS</h3><p>4.1. Service Vendors must accurately describe equipment, crew, packages, and pricing, and honor accepted quotations and booking schedules.</p><p>4.2. Invoices and tax breakdowns (including GST where applicable) must be accurate and transparent.</p>',
                '<h3>5. EQUIPMENT &amp; CREW STANDARDS</h3><p>5.1. Service Vendors are responsible for equipment safety, qualified personnel, and timely on-site delivery.</p>'
            ]
        }
    };

    function buildTermsHtml(meta) {
        return `
            <p><strong>Effective Date:</strong> ${todayLabel}<br>
            <strong>Last Updated:</strong> ${todayLabel}<br>
            <strong>Platform:</strong> Entertainment World<br>
            <strong>Applicable Party:</strong> ${meta.party}</p>

            <p>These Terms &amp; Conditions ("Agreement") govern your registration, authentication, and use of Entertainment World for ${meta.scope}. By signing in or registering an account, you agree to be bound by this Agreement.</p>

            <h3>1. DEFINITIONS</h3>
            <p>1.1. "Platform" means the Entertainment World web application, dashboards, APIs, and associated services.<br>
            1.2. "Account" means your role-specific Entertainment World account.<br>
            1.3. "Content" means profiles, documents, media, listings, briefs, quotations, and messages submitted on the Platform.</p>

            <h3>2. ELIGIBILITY, KYC &amp; ACCURATE INFORMATION</h3>
            <p>2.1. You must be legally competent to contract under applicable law and authorised to represent any organization named on your account.<br>
            2.2. All registration details, contact information, and verification documents (incorporation, GST, PAN, ID, or licenses) must be genuine and kept up to date.<br>
            2.3. Partner accounts requiring Admin verification remain pending until approved by an Entertainment World Administrator.</p>

            <h3>3. ACCOUNT SECURITY</h3>
            <p>3.1. You are responsible for safeguarding your login credentials and session access.<br>
            3.2. You must not share, transfer, or bypass authentication or role restrictions, and must report suspected unauthorised access promptly.</p>

            ${meta.specific.join('\n')}

            <h3>6. SUBSCRIPTIONS, PLATFORM FEES &amp; ADMIN UPDATES</h3>
            <p>6.1. Applicable subscription plans, passes, commissions, and service fees are displayed prior to purchase or confirmation.<br>
            6.2. <strong>Admin-Configurable Plans:</strong> Subscription plans, pricing, application/event quotas, and feature entitlements can change according to the Admin, with updates reflected in your dashboard.<br>
            6.3. Each party is responsible for applicable income tax, GST, and statutory filings arising from transactions on the Platform.</p>

            <h3>7. INTELLECTUAL PROPERTY &amp; CONFIDENTIALITY</h3>
            <p>7.1. You retain ownership of your original content while granting Entertainment World a limited, non-exclusive licence to host and display it as needed to operate the Platform.<br>
            7.2. Confidential briefs, scripts, financial data, and private user details received through the Platform must not be disclosed without authorisation.</p>

            <h3>8. PROHIBITED ACTIVITIES &amp; SUSPENSION</h3>
            <p>8.1. You must not impersonate others, upload infringing/harmful files, manipulate ratings or bookings, scrape data, or engage in harassment or fraud.<br>
            8.2. Entertainment World may suspend or restrict accounts that violate this Agreement, submit false KYC records, or pose a safety/security risk.</p>

            <h3>9. GOVERNING LAW &amp; DISPUTE RESOLUTION</h3>
            <p>9.1. This Agreement is governed by the laws of India, with disputes subject to the competent courts in India.<br>
            9.2. Electronic acceptance ("Sign In", "Sign Up", or "I Agree") constitutes a valid binding acceptance of these Terms &amp; Conditions.</p>
        `;
    }

    function ensureFallbackStyles() {
        if (document.getElementById('ew-terms-fallback-style')) return;
        const style = document.createElement('style');
        style.id = 'ew-terms-fallback-style';
        style.textContent = `
            .terms-modal[hidden] { display: none !important; }
            .terms-modal {
                position: fixed; inset: 0; z-index: 9999;
                background: rgba(45, 24, 22, 0.56); backdrop-filter: blur(5px);
                display: flex; align-items: center; justify-content: center; padding: 18px;
            }
            .terms-modal-card {
                width: min(740px, 100%); max-height: 86vh;
                background: #fffdf9; color: #4a2c2a;
                border: 1px solid rgba(139, 26, 26, 0.22);
                border-top: 4px solid #b91c1c;
                border-radius: 16px; padding: 0; overflow: hidden;
                display: flex; flex-direction: column;
                box-shadow: 0 24px 60px rgba(94, 11, 11, 0.24);
                font-family: 'Raleway', 'Inter', system-ui, -apple-system, sans-serif;
            }
            .terms-modal-header {
                display: flex; align-items: center; justify-content: space-between; gap: 12px;
                padding: 18px 24px; background: #f9ebe0; border-bottom: 1px solid rgba(139, 26, 26, 0.16);
            }
            .terms-modal-header h2 { margin: 0; font-size: 1.05rem; font-weight: 800; color: #8b1a1a; }
            .terms-modal-close {
                width: 32px; height: 32px; border-radius: 8px;
                background: #fffdf9; border: 1px solid rgba(139, 26, 26, 0.22); color: #8b1a1a;
                font-size: 1.25rem; line-height: 1; cursor: pointer;
                display: inline-flex; align-items: center; justify-content: center;
            }
            .terms-modal-close:hover { background: #fee2e2; }
            .terms-modal-body {
                padding: 20px 24px; overflow-y: auto; font-size: 0.88rem; line-height: 1.65;
                display: flex; flex-direction: column; gap: 10px; color: #4a2c2a;
            }
            .terms-modal-body h3 {
                margin: 10px 0 2px; font-size: 0.92rem; font-weight: 800; color: #8b1a1a;
                border-bottom: 1px solid rgba(139, 26, 26, 0.12); padding-bottom: 4px;
            }
            .terms-modal-body p { margin: 0; }
            .terms-modal-footer {
                padding: 14px 24px; background: #f9ebe0; border-top: 1px solid rgba(139, 26, 26, 0.16);
                display: flex; justify-content: flex-end; gap: 10px;
            }
            .terms-modal-footer #terms-modal-accept {
                background: #b91c1c; color: #ffffff; border: 0; border-radius: 10px;
                padding: 11px 20px; font-size: 0.9rem; font-weight: 700; cursor: pointer;
                box-shadow: 0 6px 16px rgba(185, 28, 28, 0.22);
            }
            .terms-modal-footer #terms-modal-accept:hover { background: #8b1a1a; }
            .terms-note { font-size: 0.82rem; color: #4a2c2a; margin-top: 10px; text-align: center; }
            .terms-link {
                background: none; border: none; padding: 0; font: inherit;
                color: #b91c1c; font-weight: 700; text-decoration: underline; cursor: pointer;
            }
        `;
        document.head.appendChild(style);
    }

    function initTerms() {
        // actors-login.html already has the dedicated 27-section Professional Terms & Conditions
        if (role === 'ACTOR' && document.getElementById('terms-modal')) {
            return;
        }

        const meta = PORTAL_META[role] || PORTAL_META.CASTING;
        let modal = document.getElementById('terms-modal');
        const hasAuthCss = Array.from(document.styleSheets).some((s) => (s.href || '').includes('auth.css'));
        if (!hasAuthCss) ensureFallbackStyles();

        if (!modal) {
            modal = document.createElement('div');
            modal.id = 'terms-modal';
            modal.className = 'terms-modal';
            modal.setAttribute('role', 'dialog');
            modal.setAttribute('aria-modal', 'true');
            modal.setAttribute('aria-labelledby', 'terms-modal-title');
            modal.hidden = true;
            modal.innerHTML = `
                <div class="terms-modal-card">
                    <div class="terms-modal-header">
                        <h2 id="terms-modal-title">${meta.title}</h2>
                        <button type="button" id="terms-modal-close" class="terms-modal-close" aria-label="Close Terms and Conditions">&times;</button>
                    </div>
                    <div class="terms-modal-body"></div>
                    <div class="terms-modal-footer">
                        <button type="button" id="terms-modal-accept" class="submit-btn ew-btn ew-btn-primary">I Have Read &amp; Accept Terms &amp; Conditions</button>
                    </div>
                </div>
            `;
            document.body.appendChild(modal);
        } else {
            const titleEl = modal.querySelector('#terms-modal-title');
            if (titleEl) titleEl.textContent = meta.title;
            const existingAccept = modal.querySelector('#terms-modal-accept');
            if (existingAccept) {
                existingAccept.textContent = 'I Have Read & Accept Terms & Conditions';
                if (!existingAccept.closest('.terms-modal-footer')) {
                    const footer = document.createElement('div');
                    footer.className = 'terms-modal-footer';
                    existingAccept.parentNode.insertBefore(footer, existingAccept);
                    footer.appendChild(existingAccept);
                }
            }
        }

        const bodyEl = modal.querySelector('.terms-modal-body');
        if (bodyEl) bodyEl.innerHTML = buildTermsHtml(meta);

        const open = () => { modal.hidden = false; };
        const close = () => { modal.hidden = true; };

        document.querySelectorAll('[data-open-terms]').forEach((btn) => {
            if (btn.dataset.ewTermsBound) return;
            btn.dataset.ewTermsBound = '1';
            btn.addEventListener('click', open);
        });

        const closeBtn = modal.querySelector('#terms-modal-close');
        if (closeBtn && !closeBtn.dataset.ewTermsBound) {
            closeBtn.dataset.ewTermsBound = '1';
            closeBtn.addEventListener('click', close);
        }

        const acceptBtn = modal.querySelector('#terms-modal-accept');
        if (acceptBtn && !acceptBtn.dataset.ewTermsBound) {
            acceptBtn.dataset.ewTermsBound = '1';
            acceptBtn.addEventListener('click', () => {
                const regTerms = document.getElementById('register-terms');
                if (regTerms) {
                    regTerms.checked = true;
                    regTerms.dispatchEvent(new Event('change', { bubbles: true }));
                }
                close();
            });
        }

        if (!modal.dataset.ewTermsBound) {
            modal.dataset.ewTermsBound = '1';
            modal.addEventListener('click', (e) => { if (e.target === modal) close(); });
            document.addEventListener('keydown', (e) => { if (e.key === 'Escape' && !modal.hidden) close(); });
        }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', initTerms);
    } else {
        initTerms();
    }
})();
