(() => {
    if (window.__ewAiChatbotInitialized) return;
    window.__ewAiChatbotInitialized = true;

    const STORAGE_KEY = 'ew_gemini_ai_history_v1';

    const DASHBOARDS = [
        {
            name: 'Admin',
            href: '/admin-login.html',
            hasPlans: false,
            summary: 'Verify submitted documents, approve or suspend accounts, monitor all 8 portals, publish platform announcements, and review Contact Us enquiries & support tickets.'
        },
        {
            name: 'Professionals',
            href: '/actors-login.html',
            hasPlans: true,
            planKey: 'Professionals',
            summary: 'Build your digital portfolio, upload showreels, apply to casting auditions, pitch directly to Brand & Event campaigns, join Influencer Team group chats, and track payouts.',
            plans: '• **Professional Free**: ₹0/mo — Profile, 5 portfolio uploads, audition applications & calendar\n• **Professional Premium**: ₹199/mo — 20 portfolio uploads, AI Portfolio Builder, analytics & AI Audition Practice (5/mo)\n• **Professional Pro**: ₹399/mo — 50 portfolio uploads, AI Audition Practice (20/mo), priority support & 500 wishlist items'
        },
        {
            name: 'Vendors Management',
            href: '/vendors-login.html',
            hasPlans: true,
            planKey: 'Vendors',
            summary: 'List shooting venues, studios, lighting, sound & production gear across categories, manage bookings & quotations, and pitch to Brand & Event shoots.',
            plans: '• **Vendors Free**: ₹0/mo — 1 listing, 5 photos/listing, availability calendar & booking enquiries\n• **Vendors Premium**: ₹999/mo — 3 listings, 20 photos/listing, 360° venue tour, multi-location, analytics & 3 team accounts\n• **Vendors Pro**: ₹2,499/mo — 10 listings, 50 photos/listing, expanded multi-location, report export & 10 team accounts'
        },
        {
            name: 'Event Management',
            href: '/events-login.html',
            hasPlans: true,
            planKey: 'Event Management',
            summary: 'Organize live shows, concerts & award nights, sell audience passes via Razorpay, book venues & talent, and pitch sponsorships to Brands.',
            plans: '• **Event Management Free**: ₹0/mo — 1 active event, basic professional/vendor search & booking requests\n• **Event Management Premium**: ₹799/mo — 5 active events, Event Team Builder, AI matching (20/mo), budget planner & 3 team accounts\n• **Event Management Pro**: ₹1,999/mo — 20 active events, AI matching (100/mo), detailed event reports & 10 team accounts'
        },
        {
            name: 'Casting Productions',
            href: '/login.html',
            hasPlans: true,
            planKey: 'Casting Productions',
            summary: 'Publish casting calls, showcase movies & reels, shortlist verified artists, schedule auditions, issue contracts, and pitch film slates to Investors.',
            plans: '• **Contact View Pass**: ₹3,150/mo — 65 contact views/mo, 200 audition views/mo & 75 profile views\n• **Project Promotion Pass**: ₹4,050/mo — 250 contact views (all applications of promoted project), 1,000 audition views & 1 promoted project\n• **Subscription Pass**: ₹13,500 / 3 months (Recommended) — 600 contact views/mo, unlimited audition views, 2 promoted projects/quarter & priority support'
        },
        {
            name: 'Brand Promotions',
            href: '/brands-login.html',
            hasPlans: true,
            planKey: 'Brand Promotions',
            summary: 'Post ad & photoshoot campaigns, hire creators via Direct Hire, review Applicant Inbox pitches, publish promotional videos, and fund Razorpay escrow.',
            plans: '• **Brand Starter / Starter**: ₹1,999/mo (₹19,990/yr) — 5 campaigns/mo, 50 searches, 30 unlocks, 1 seat\n• **Brand Growth / Pro**: ₹4,999/mo (₹49,990/yr) — 20 campaigns/mo, 500 searches, 150 unlocks, 5 seats\n• **Agency / Enterprise**: ₹9,999/mo (₹99,990/yr) — Unlimited campaigns, searches & unlocks, dedicated support, 10 seats'
        },
        {
            name: 'Users',
            href: '/users-login.html',
            hasPlans: true,
            planKey: 'Users',
            summary: 'Stream movies & trailers, explore Brand Promotional Videos, book live event passes, follow favorite stars & brands, and manage your wishlist.',
            plans: '• **Free**: ₹0/mo — Trailers, promos & public event discovery\n• **Premium**: ₹199/mo — Full streaming access, downloads & event pass perks\n• **Pro**: ₹399/mo — Unlimited streaming, priority passes & VIP features'
        },
        {
            name: 'Investors',
            href: '/investor-login.html',
            hasPlans: true,
            planKey: 'Investors',
            summary: 'Discover funding-open film slates, review studio pitches & financial projections, and manage active Deal Rooms with Casting Studios.',
            plans: '• **Investor Free**: ₹0/mo — Max 3 outgoing requests/mo, basic profile & public project summaries\n• **Investor Pro**: ₹3,999/mo — Unlimited funding requests, verified badge, NDA-gated pitch decks, advanced filters & direct messaging\n• **Investor Enterprise**: ₹14,999/mo — Milestone & tranche funding tracker, ROI analytics charts, priority placement & 10 team seats'
        }
    ];

    const isBrandDashboard = () => document.body?.dataset?.role === 'BRAND'
        || window.location.pathname.includes('/brand/')
        || window.location.pathname.includes('/dashboards/brands.html');

    const isProfessionalDashboard = () => document.body?.dataset?.role === 'ACTOR'
        || window.location.pathname.includes('/dashboards/actors.html');

    const isEventDashboard = () => document.body?.dataset?.role === 'EVENT_MANAGEMENT'
        || window.location.pathname.includes('/dashboards/events.html');

    const isVendorDashboard = () => document.body?.dataset?.role === 'VENDOR'
        || window.location.pathname.includes('/dashboards/vendors.html');

    const isInvestorDashboard = () => document.body?.dataset?.role === 'INVESTOR'
        || window.location.pathname.includes('/dashboards/investor.html');

    const isCastingDashboard = () => window.location.pathname === '/dashboard.html'
        || window.location.pathname.endsWith('/dashboard.html')
        || window.location.pathname.includes('/dashboards/casting.html');

    const isAdminDashboard = () => document.body?.dataset?.role === 'ADMIN'
        || window.location.pathname.includes('/dashboards/admin.html')
        || window.location.pathname.includes('/admin/dashboard.html');

    const isUsersDashboard = () => document.body?.dataset?.role === 'USER'
        || window.location.pathname.includes('/dashboards/users.html');

    const isInfluencerDashboard = () => document.body?.dataset?.role === 'INFLUENCER'
        || window.location.pathname.includes('/dashboards/influencer.html');

    const isServiceVendorDashboard = () => document.body?.dataset?.role === 'SERVICE_VENDOR'
        || window.location.pathname.includes('/dashboards/service-vendor.html');

    const CASTING_ACTIONS = [
        {
            label: '🎬 Projects & Casting',
            keywords: ['project', 'face request', 'movie project', 'application', 'audition', 'screen test', 'shortlist', 'selection'],
            reply: '**Casting Projects, Face Requests, Auditions & Selection:**\n'
                + '1. **Production Face Requests** — Accept incoming movie requirements from Production Houses.\n'
                + '2. **Casting Projects** — Manage accepted working projects and legacy projects.\n'
                + '3. **Talent Applications** — Review incoming artist applications.\n'
                + '4. **Auditions & Screen Tests** — Schedule in-person, live-video, or self-tape auditions.\n'
                + '5. **Shortlisted Artists** — Finalize and compare shortlisted candidates.',
            sec: 'projects',
            pageLabel: 'Casting Projects →',
            extraPages: [
                { sec: 'face-requests', label: 'Production Face Requests →' },
                { sec: 'applications', label: 'Talent Applications →' },
                { sec: 'auditions', label: 'Auditions & Screen Tests →' },
                { sec: 'selection', label: 'Shortlisted Artists →' }
            ]
        },
        {
            label: '🎭 Talent & Agreements',
            keywords: ['talent', 'artist', 'hire', 'search', 'saved', 'recommend', 'agreement', 'contract', 'actor', 'cast'],
            reply: '**Talent Discovery, Agreements & Cast Payouts:**\n'
                + '1. **Talent & Artist Mgmt** — Search and hire verified actors & performers.\n'
                + '2. **My Saved Artists** — Revisit bookmarked talent.\n'
                + '3. **AI & Recommended** — View AI-matched talent recommendations.\n'
                + '4. **Artist Agreements** — Issue & track movie contracts and signatures.\n'
                + '5. **My Actors & Payments** — Manage cast members and release actor payments.',
            sec: 'search',
            pageLabel: 'Talent & Artist Mgmt →',
            extraPages: [
                { sec: 'my-artists', label: 'My Saved Artists →' },
                { sec: 'recommended', label: 'AI & Recommended →' },
                { sec: 'contracts', label: 'Artist Agreements →' },
                { sec: 'my-cast-actors', label: 'My Actors & Payments →' }
            ]
        },
        {
            label: '🤝 Partners & Budget',
            keywords: ['event', 'vendor', 'coordination', 'schedule', 'shooting', 'budget'],
            reply: '**Production Partners, Scheduling & Budget:**\n'
                + '1. **Event Coordination** — Coordinate premieres, launch events & live shows.\n'
                + '2. **Vendor Coordination** — Book venues, studios, lighting, sound & gear.\n'
                + '3. **Production Scheduling** — Plan shoot dates, call sheets & timelines.\n'
                + '4. **Project Budget Mgmt** — Track production budgets and expenses.',
            sec: 'event-coordination',
            pageLabel: 'Event Coordination →',
            extraPages: [
                { sec: 'vendor-coordination', label: 'Vendor Coordination →' },
                { sec: 'production-schedule', label: 'Production Scheduling →' },
                { sec: 'budget', label: 'Project Budget Mgmt →' }
            ]
        },
        {
            label: '📈 Investors & Promos',
            keywords: ['investor', 'fund', 'pitch', 'promo', 'influencer', 'reel', 'showcase'],
            reply: '**Fundraising, Movie Promotions & Reels Showcase:**\n'
                + '1. **Fundraising & Investors** — Pitch film slates to Investors and manage Deal Rooms.\n'
                + '2. **Movie Promotions / Influencers** — Run influencer & movie promotional campaigns.\n'
                + '3. **Movies & Reels Showcase** — Showcase your studio’s movies, trailers & reels.',
            sec: 'investors',
            pageLabel: 'Fundraising & Investors →',
            extraPages: [
                { sec: 'movie-promotions', label: 'Movie Promotions →' },
                { sec: 'movies-reels', label: 'Movies & Reels Showcase →' }
            ]
        },
        {
            label: '💬 Comms, Team & Reports',
            keywords: ['comm', 'chat', 'message', 'report', 'analytic', 'notif', 'team', 'staff'],
            reply: '**Communication, Team & Studio Analytics:**\n'
                + '1. **Communication Center** — Message shortlisted talent, partners & teams.\n'
                + '2. **Reports & Analytics** — View casting funnel, audition & project metrics.\n'
                + '3. **Notifications** — Check live studio alerts.\n'
                + '4. **Team Management** — Manage casting directors & studio team members.',
            sec: 'comms',
            pageLabel: 'Communication Center →',
            extraPages: [
                { sec: 'reports', label: 'Reports & Analytics →' },
                { sec: 'notifications', label: 'Notifications →' },
                { sec: 'team', label: 'Team Management →' }
            ]
        },
        {
            label: '💳 Packages & Settings',
            keywords: ['package', 'pass', 'subscri', 'plan', 'transaction', 'history', 'setting', 'overview', 'dashboard'],
            reply: '**Casting Studio Subscription Passes & Settings:**\n'
                + '• **Contact View Pass** (`₹3,150/mo`) — 65 contact views/mo, 200 audition views/mo, 75 profile views.\n'
                + '• **Project Promotion Pass** (`₹4,050/mo`) — 250 contact views (all applications of promoted project), 1,000 audition views, 1 promoted project.\n'
                + '• **Subscription Pass** (`₹13,500 / 3 months`) — 600 contact views/mo, unlimited audition views, 2 promoted projects/quarter & priority support.\n\n'
                + '1. **Get Package** — View or upgrade your Casting Studio subscription pass.\n'
                + '2. **Transaction History** — Review payments, invoices & escrow logs.\n'
                + '3. **Settings** — Update studio profile & account preferences.\n'
                + '4. **Overview Dashboard** — Return to your main studio KPIs.',
            href: '/passes.html',
            pageLabel: 'Get Package →',
            extraPages: [
                { sec: 'active-plan', label: 'Active Plan & Quotas →' },
                { sec: 'transactions', label: 'Transaction History →' },
                { sec: 'settings', label: 'Settings →' },
                { sec: 'dashboard', label: 'Overview Dashboard →' }
            ]
        }
    ];

    const INVESTOR_ACTIONS = [
        {
            label: '📥 Requests & Inbox',
            keywords: ['request', 'inbox', 'pitch', 'casting company', 'direct'],
            reply: '**Direct Requests Inbox:**\n'
                + '1. Open **1. Requests & Inbox** to view direct investment pitches sent specifically to your profile by verified Casting Companies.\n'
                + '2. Review project details, ticket ask, and accept or respond to move pitches into your **Deal Pipeline**.',
            view: 'requests',
            pageLabel: 'Open Requests & Inbox →'
        },
        {
            label: '🎬 Project Marketplace',
            keywords: ['marketplace', 'project', 'capital', 'stage', 'genre', 'roi', 'ticket', 'commit', 'fund'],
            reply: '**Live Project Marketplace:**\n'
                + '1. Open **2. Project Marketplace** to browse open productions raising capital.\n'
                + '2. Filter by **Genre**, **Production Stage** (`Pre-production`, `Casting Open`, `Production`, `Shooting Started`, `Post-production`), **Min/Max Goal (INR)**, or **Min ROI % (PRO)**.\n'
                + '3. Inspect funding progress and commit funds directly.',
            view: 'marketplace',
            pageLabel: 'Open Marketplace →'
        },
        {
            label: '🤝 Deal Pipeline',
            keywords: ['deal', 'pipeline', 'nda', 'diligence', 'room', 'collaborat'],
            reply: '**Deal Pipeline & Room:**\n'
                + '1. Open **3. Deal Pipeline** to track every deal stage: `Request Sent → Under Review → NDA Signed → Due Diligence → Funded`.\n'
                + '2. Collaborate directly with Casting Companies inside each Deal Room.',
            view: 'deals',
            pageLabel: 'Open Deal Pipeline →'
        },
        {
            label: '💸 Tranches & ROI',
            keywords: ['tranche', 'milestone', 'release', 'roi', 'analytic', 'portfolio', 'allocation', 'exposure'],
            reply: '**Milestone Tranches & ROI Analytics (Enterprise):**\n'
                + '1. **4. Tranche Tracker** — Track production fund releases across `Pre-Production`, `Filming`, and `Post-Production`.\n'
                + '2. **5. ROI Analytics** — View real-time capital allocation, projected returns, pipeline velocity, and genre exposure.',
            view: 'tranches',
            pageLabel: 'Tranche Tracker →',
            extraPages: [
                { view: 'analytics', label: 'ROI Analytics →' }
            ]
        },
        {
            label: '👤 Profile & Models',
            keywords: ['profile', 'model', 'equity', 'revenue share', 'co-production', 'debt', 'team', 'seat', 'analyst', 'legal', 'thesis'],
            reply: '**Investor Profile, Investment Models & Team Access:**\n'
                + '1. **7. My Investor Profile** — Configure your **Investment Model** (`Equity`, `Revenue Share`, `Co-Production`, or `Debt`), **Min/Max Ticket Size (INR)**, preferred genres, and investment thesis so Casting Studios can match you.\n'
                + '2. **6. Team Access (Enterprise)** — Manage partners, analysts, and legal diligence seats.',
            view: 'profile',
            pageLabel: 'My Investor Profile →',
            extraPages: [
                { view: 'team', label: 'Team Access →' }
            ]
        },
        {
            label: '💎 Plans & Promote',
            keywords: ['subscri', 'plan', 'upgrade', 'razorpay', 'enterprise', 'pro', 'explorer', 'vip', 'promot', 'brand'],
            reply: '**Investor Plans & Brand Promotion:**\n'
                + '• **Investor Free (`₹0/mo`)** — Max 3 outgoing requests/mo, basic profile & public project summaries.\n'
                + '• **Investor Pro (`₹3,999/mo`)** — Unlimited funding requests, verified badge, NDA-gated pitch decks, advanced filters & direct messaging.\n'
                + '• **Investor Enterprise (`₹14,999/mo`)** — Unlocks **Tranche Tracker**, **ROI Analytics**, priority placement & **10 Team Seats**.\n\n'
                + 'Click **Upgrade via Razorpay** or **Promote Brand** in the sidebar footer.',
            clickSelector: '#side-upgrade-btn',
            pageLabel: 'Upgrade via Razorpay →',
            extraButtons: [
                { selector: '#side-promote-btn', label: 'Promote Brand →' }
            ]
        }
    ];

    const VENDOR_ACTIONS = [
        {
            label: '🗂️ Listings & Categories',
            keywords: ['listing', 'service', 'categor', 'venue', 'studio', 'gear', 'profile', 'business', 'location', 'branch', 'add category'],
            reply: '**Listings, Categories, Business Profile & Locations:**\n'
                + '1. **All Services / Listings** — Add and manage venues, studios, lighting, sound, catering & production gear (use **+ Add New Category** in the sidebar to expand).\n'
                + '2. **Business Profile** — Update company details, verification docs & media.\n'
                + '3. **Locations** — Manage venue branches, cities & service areas.',
            view: 'all-listings',
            pageLabel: 'All Services / Listings →',
            extraPages: [
                { view: 'profile', label: 'Business Profile →' },
                { view: 'locations', label: 'Locations →' }
            ]
        },
        {
            label: '📅 Bookings & Calendar',
            keywords: ['booking', 'request', 'enquir', 'availab', 'calendar', 'date', 'block'],
            reply: '**Booking Requests, Bookings & Availability:**\n'
                + '1. **Booking Requests** — Review incoming enquiries from Event Organizers, Casting Studios & Brands.\n'
                + '2. **All Bookings** — Track confirmed, ongoing, and completed bookings across all categories.\n'
                + '3. **Availability Calendar** — Block or open dates for your venues and equipment.',
            view: 'booking-requests',
            pageLabel: 'Booking Requests →',
            extraPages: [
                { view: 'unified-bookings', label: 'All Bookings →' },
                { view: 'availability', label: 'Availability Calendar →' }
            ]
        },
        {
            label: '📄 Quotations & Brands',
            keywords: ['quot', 'price', 'estimate', 'brand', 'campaign', 'pitch'],
            reply: '**Quotations & Brand Campaigns:**\n'
                + '1. **Quotations** — Create, send, and track itemized price quotations and advance terms.\n'
                + '2. **Brand Campaigns** — Discover open Brand & Event shoots and pitch your services directly.',
            view: 'unified-quotations',
            pageLabel: 'Quotations →',
            extraPages: [
                { view: 'brand-campaigns', label: 'Brand Campaigns →' }
            ]
        },
        {
            label: '📦 Inventory & Team',
            keywords: ['inventor', 'equipment', 'stock', 'team', 'staff', 'crew'],
            reply: '**Inventory & Team Management:**\n'
                + '1. **Inventory** — Track production gear, stock quantities, and equipment status.\n'
                + '2. **Team Management** — Add crew/staff members, assign roles, and manage permissions.',
            view: 'inventory',
            pageLabel: 'Inventory →',
            extraPages: [
                { view: 'team', label: 'Team Management →' }
            ]
        },
        {
            label: '💳 Payments & Analytics',
            keywords: ['pay', 'earning', 'payout', 'invoice', 'razorpay', 'review', 'rating', 'analytic', 'report'],
            reply: '**Payments, Reviews & Analytics:**\n'
                + '1. **Payments & Earnings** — Track payouts, escrow releases, and invoices.\n'
                + '2. **Reviews & Ratings** — View client ratings and feedback.\n'
                + '3. **Analytics & Reports** — Monitor booking conversions, revenue, and category performance.',
            view: 'payments',
            pageLabel: 'Payments & Earnings →',
            extraPages: [
                { view: 'reviews', label: 'Reviews & Ratings →' },
                { view: 'analytics', label: 'Analytics & Reports →' }
            ]
        },
        {
            label: '💎 Plans & Settings',
            keywords: ['subscri', 'plan', 'pric', 'free', 'premium', 'pro', 'starter', 'growth', 'enterprise', 'setting', 'notif', 'alert', 'overview', 'dashboard'],
            reply: '**Subscription, Settings & Dashboard Home:**\n'
                + '1. **Subscription** — Vendors Free (`₹0/mo` · 1 listing), Vendors Premium (`₹999/mo` · 3 listings, 360° tour & 3 seats), Vendors Pro (`₹2,499/mo` · 10 listings, report export & 10 seats) via Razorpay.\n'
                + '2. **Notifications & Settings** — Manage alerts, notifications, and account preferences.\n'
                + '3. **Dashboard** — View live vendor KPIs and quick summaries.',
            view: 'subscription',
            pageLabel: 'Subscription →',
            extraPages: [
                { view: 'settings', label: 'Notifications & Settings →' },
                { view: 'overview', label: 'Dashboard →' }
            ]
        }
    ];

    const EVENT_ACTIONS = [
        {
            label: '📅 Events & Passes',
            keywords: ['create event', 'manage event', 'organizer pass', 'passes', 'ticket', 'event post', 'posts', 'publish event'],
            reply: '**Events, Posts & Organizer Passes:**\n'
                + '1. **Create Event** — Set event title, category, date, city, budget & publish or save as draft.\n'
                + '2. **Manage Events** — Edit, publish, and track all your events.\n'
                + '3. **Organizer Passes** — Create ticket/pass tiers, set pricing & capacity, and monitor pass sales.\n'
                + '4. **Event Posts** — Share announcements and updates on the event feed.',
            view: 'create-event',
            pageLabel: 'Create Event →',
            extraPages: [
                { view: 'manage-events', label: 'Manage Events →' },
                { view: 'organizer-passes', label: 'Organizer Passes →' },
                { view: 'posts', label: 'Event Posts →' }
            ]
        },
        {
            label: '🏛️ Venues & Vendors',
            keywords: ['venue', 'service vendor', 'vendor', 'quote', 'quotation', 'sound', 'lighting', 'catering', 'wishlist'],
            reply: '**Venues, Service Vendors & Wishlist:**\n'
                + '1. **Venue Search & Booking** — Search venues, send enquiries, review/accept quotations, and manage bookings.\n'
                + '2. **Service Vendors & Quotes** — Request quotes (sound, lighting, catering, stage, photography), accept quotes, and chat with vendors.\n'
                + '3. **Wishlist** — Revisit saved venues, service vendors, and talent.',
            view: 'venues',
            pageLabel: 'Venue Search →',
            extraPages: [
                { view: 'service-vendors', label: 'Service Vendors →' },
                { view: 'wishlist', label: 'Wishlist →' }
            ]
        },
        {
            label: '🎭 Talent & Casting',
            keywords: ['professional', 'talent', 'actor', 'singer', 'dancer', 'casting', 'studio', 'reel', 'hire', 'shortlist', 'compare'],
            reply: '**Talent Search, Casting & Hiring:**\n'
                + '1. **Professional Search** — Discover & hire actors, singers, dancers, anchors, and performers.\n'
                + '2. **Casting Studios & Reels** — Browse casting studios, watch reels, and send/track casting requests.\n'
                + '3. **Hire & Responses** — Track talent hire requests, quotes, and confirmations.\n'
                + '4. **Shortlist & Compare** — Compare shortlisted professionals side-by-side.',
            view: 'professionals',
            pageLabel: 'Professional Search →',
            extraPages: [
                { view: 'casting-studios', label: 'Casting Studios →' },
                { view: 'prof-bookings', label: 'Hire & Responses →' },
                { view: 'shortlist', label: 'Shortlist & Compare →' }
            ]
        },
        {
            label: '📢 Brands & Team',
            keywords: ['brand', 'sponsor', 'campaign', 'pitch', 'team', 'crew', 'staff'],
            reply: '**Brand Sponsorships & Event Team Builder:**\n'
                + '1. **Brand Campaigns** — Pitch event sponsorships to Brands and browse open brand campaigns.\n'
                + '2. **Event Team Builder** — Add crew & staff roles, set charges, and track team status.',
            view: 'brand-campaigns',
            pageLabel: 'Brand Campaigns →',
            extraPages: [
                { view: 'team-builder', label: 'Event Team Builder →' }
            ]
        },
        {
            label: '💰 Budget, Schedule & Pay',
            keywords: ['budget', 'expense', 'schedule', 'timeline', 'payment', 'contract', 'invoice', 'razorpay', 'review', 'rating'],
            reply: '**Budget, Schedule, Contracts & Reviews:**\n'
                + '1. **Event Budget Planner** — Track estimated vs. actual expenses by category.\n'
                + '2. **Event Schedule** — Manage run-of-show dates, times, tasks, and assigned professionals.\n'
                + '3. **Contracts & Payments** — Track invoices, remaining balances, and Razorpay payouts.\n'
                + '4. **Ratings & Reviews** — Rate and review completed bookings and talent.',
            view: 'budget',
            pageLabel: 'Budget Planner →',
            extraPages: [
                { view: 'schedule', label: 'Event Schedule →' },
                { view: 'payments', label: 'Contracts & Payments →' },
                { view: 'reviews', label: 'Ratings & Reviews →' }
            ]
        },
        {
            label: '🎟️ Plans, Reports & Profile',
            keywords: ['subscri', 'plan', 'pric', 'report', 'analytic', 'profile', 'verif', 'setting', 'alert', 'notif', 'chat', 'overview', 'home'],
            reply: '**Subscription, Reports, Profile & Settings:**\n'
                + '1. **Subscription** — Event Management Free (`₹0/mo` · 1 event), Premium (`₹799/mo` · 5 events, Team Builder & budget planner), Pro (`₹1,999/mo` · 20 events, detailed reports & 10 seats) via Razorpay.\n'
                + '2. **Reports** — View event analytics, pass revenue, and performance reports.\n'
                + '3. **Profile & Verification** — Update organizer profile and upload verification documents.\n'
                + '4. **Settings, Chat & Alerts** — Manage notifications, alerts, and account settings.\n'
                + '5. **Dashboard Home** — Overview of live event KPIs.',
            view: 'subscription',
            pageLabel: 'Subscription →',
            extraPages: [
                { view: 'reports', label: 'Reports →' },
                { view: 'profile', label: 'Profile & Verification →' },
                { view: 'settings', label: 'Settings & Alerts →' },
                { view: 'overview', label: 'Dashboard Home →' }
            ]
        }
    ];

    const PROFESSIONAL_ACTIONS = [
        {
            label: '📸 Add Photo',
            prompt: 'How do I add or change my profile photo?',
            reply: '**How to Add or Update Your Profile Photo:**\n'
                + '1. Open **My Profile** from the left sidebar.\n'
                + '2. At the top of your profile card, click **Change Profile Photo**.\n'
                + '3. Select an image file (`.jpg`, `.jpeg`, `.png`, or `.webp`) — it uploads and updates your avatar immediately.\n'
                + '4. You can also upload your **Resume / Portfolio Document** (`.pdf`, `.doc`, `.docx`) and click **Save Profile Changes**.',
            view: 'profile',
            scrollTarget: '.ew-profile-photo-bar',
            pageLabel: 'Open My Profile →'
        },
        {
            label: '🎬 Add Reels',
            prompt: 'How do I upload reels and showreel videos?',
            reply: '**How to Add Reels & Showreel Videos:**\n'
                + '1. Open **My Profile** and scroll down to **My Videos & Showreels**.\n'
                + '2. Enter a **Video Title** and select the **Video Type** (`Showreel`, `Audition Clip`, `Monologue`, or `Behind the Scenes`).\n'
                + '3. Choose your video file (`MP4`, `WEBM`, or `MOV`) and click **Upload Video** (or paste an external link in **Portfolio / Showreel URL**).\n'
                + '4. **Plan Limits**: Basic (Free) = `5 videos`, Premium (₹199/mo) = `20 videos`, Pro Elite (₹399/mo) = `50 videos`.',
            view: 'profile',
            scrollTarget: '.ew-video-section',
            pageLabel: 'Open Videos & Showreels →'
        },
        {
            label: '🎭 Casting & Brands',
            prompt: 'Where do I connect with casting companies and brand companies?',
            reply: '**Where to Connect with Casting & Brand Companies:**\n'
                + '• **Casting Companies**:\n'
                + '  1. **Opportunities** — Filter by `Casting Calls Only` or `Verified Studios Only` and apply to open roles.\n'
                + '  2. **Casting Studios & Reels** — Browse verified casting studios, watch their movies/reels, and view open calls.\n'
                + '  3. **Audition Invitations** — Accept casting slots, submit self-tapes, or request reschedules.\n'
                + '• **Brand Companies**:\n'
                + '  1. **Opportunities** — Filter by `Brand Collaborations Only` to pitch to brand campaigns.\n'
                + '  2. **Brand Invitations** — Review direct sponsorship, endorsement, and reel offers (Accept, Negotiate, or Decline).',
            view: 'opportunities',
            pageLabel: 'Open Opportunities →',
            extraPages: [
                { view: 'casting-studios', label: 'Casting Studios →' },
                { view: 'audition-invitations', label: 'Audition Invites →' },
                { view: 'brand-invitations', label: 'Brand Invites →' }
            ]
        },
        {
            label: '🤝 Connect with Actors',
            prompt: 'How do I connect and chat with other actors?',
            reply: '**How to Connect with Other Actors:**\n'
                + '1. Open **Search for Actors** in the sidebar to browse professionals by name, city, or plan tier, filter by `Following`, `Liked`, or `Has Reels`, and follow or send connection requests.\n'
                + '2. Open **My Network** to discover members, accept incoming **Connection Requests**, and unlock private chat with **Mutual Connections**.',
            view: 'categories',
            pageLabel: 'Search for Actors →',
            extraPages: [
                { view: 'network', label: 'Open My Network →' }
            ]
        },
        {
            label: '📄 Contracts & Agreements',
            prompt: 'Give me a brief on Contracts & Agreements and where to find them.',
            reply: '**Contracts & Agreements Brief:**\n'
                + '1. Open **Contracts & Agreements** from the left sidebar to switch between **Movie & Studio**, **Event Organizers**, and **Brand Partnerships**.\n'
                + '2. Filter by status (`All Contracts`, `Pending Signature`, `Signed / Accepted`) or search by project, studio, organizer, or brand.\n'
                + '3. Review deliverables, compensation, and terms, download signed PDFs, or digitally sign pending contracts.',
            view: 'contracts',
            pageLabel: 'Open Contracts & Agreements →'
        },
        {
            label: '⭐ Subscription',
            prompt: 'Tell me about Professional Dashboard subscription plans and billing.',
            reply: '**Professional Dashboard Subscription Plans:**\n'
                + '• **Professional Free** — `₹0/mo`: Create profile, up to `5 portfolio uploads`, audition applications & calendar.\n'
                + '• **Professional Premium** — `₹199/mo`: Up to `20 portfolio uploads`, AI Portfolio Builder, portfolio analytics & AI Audition Practice (`5/mo`).\n'
                + '• **Professional Pro** — `₹399/mo`: Up to `50 portfolio uploads`, AI Audition Practice (`20/mo`), priority support & `500 wishlist items`.\n\n'
                + 'Open **Plans & Billing** to upgrade via Razorpay, compare features, or download past **Invoice PDFs**.',
            view: 'plans',
            pageLabel: 'Open Plans & Billing →'
        }
    ];

    const BRAND_ACTIONS = [
        {
            label: '🎪 Events & Venues',
            prompt: 'Summarize our pending Event & Venue enquiries, quotes, rates, and schedules.',
            mode: 'support',
            page: 'events-venues',
            pageLabel: 'Events & Venues →'
        },
        {
            label: '🎯 Campaigns & Direct Hire',
            prompt: 'How many campaign posts and pitches do we have, and how do I message creators?',
            mode: 'support',
            page: 'direct-hire',
            pageLabel: 'Brand Direct Hire →',
            extraPages: [
                { page: 'campaigns', label: 'Campaign Post →' },
                { page: 'contracts', label: 'Contract with Professional →' },
                { page: 'messages', label: 'Messages →' }
            ]
        },
        {
            label: '📜 Contracts',
            prompt: 'Summarize our contracts with professionals, statuses, deliverables, and expiration dates.',
            mode: 'support',
            page: 'contracts',
            pageLabel: 'Contract with Professional →'
        },
        {
            label: '⌕ Creators & Wishlist',
            prompt: 'How do I find creators, manage wishlisted talent, and review creator deliverables?',
            mode: 'support',
            page: 'talents',
            pageLabel: 'Find Creators →',
            extraPages: [
                { page: 'wishlist', label: 'Wishlisted →' },
                { page: 'reviews', label: 'Creator Review →' }
            ]
        },
        {
            label: '◷ Alerts & Promo Videos',
            prompt: 'Tell me about Request & Alerts, company profile, and Promotional Videos.',
            mode: 'support',
            page: 'requests',
            pageLabel: 'Request & Alerts →',
            extraPages: [
                { page: 'promo-videos', label: 'Promotional Videos →' },
                { page: 'company', label: 'My Profile / Company →' }
            ]
        },
        {
            label: '💳 Plans, Analytics & Billing',
            prompt: 'What is our current subscription plan, campaign analytics, and GST billing?',
            mode: 'support',
            page: 'subscription',
            pageLabel: 'Subscription →',
            extraPages: [
                { page: 'analytics', label: 'Analytics & Insights →' },
                { page: 'billing', label: 'Billing & GST Invoices →' },
                { page: 'overview', label: 'Dashboard →' }
            ]
        },
        { label: '✨ Brand Copy', prompt: 'Write brand copy and tagline for our company', mode: 'brandboard', page: null },
        { label: '📝 Campaign Brief', prompt: 'Suggest a campaign brief idea for our next shoot', mode: 'brandboard', page: 'campaigns', pageLabel: 'Open Campaign Post →' },
        { label: '📊 Live Insights', prompt: 'Summarize our live brandboard metrics and insights', mode: 'brandboard', page: null }
    ];

    let isOpen = false;
    let isLoading = false;
    let statusState = { configured: true, model: 'gemini-2.0-flash', status: 'online' };
    let messages = [];
    let loadedStorageKey = null;
    let brandWelcomeMarkdown = null;
    let brandWelcomeLoadedFor = null;

    function getStorageKey() {
        if (isBrandDashboard()) {
            const bid = window.ewBrandPortal?.getBrandId ? window.ewBrandPortal.getBrandId() : null;
            return bid ? `ew_ai_chat_brand_${bid}_v1` : STORAGE_KEY;
        }
        return `ew_ai_chat_${window.location.pathname}_v1`;
    }

    function clearStoredMessages() {
        try {
            sessionStorage.removeItem(getStorageKey());
        } catch {}
    }

    function loadStoredMessages(force) {
        const key = getStorageKey();
        if (!force && loadedStorageKey === key) return;
        loadedStorageKey = key;
        try {
            const raw = sessionStorage.getItem(key);
            if (raw) {
                const parsed = JSON.parse(raw);
                if (Array.isArray(parsed)) {
                    messages = parsed;
                    return;
                }
            }
        } catch {}
        messages = [];
    }

    function saveMessages() {
        try {
            const key = getStorageKey();
            loadedStorageKey = key;
            sessionStorage.setItem(key, JSON.stringify(messages.slice(-40)));
        } catch {}
    }

    loadStoredMessages(true);

    function escapeHtml(v) {
        return String(v ?? '').replace(/[&<>"']/g, (c) => ({
            '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
        }[c]));
    }

    function formatAiText(text) {
        const raw = String(text ?? '');
        const lines = raw.replace(/\r\n/g, '\n').split('\n');
        const out = [];
        let i = 0;

        const inlineFormat = (str) => {
            let s = escapeHtml(str);
            s = s.replace(/\[([^\]]+)\]\((#tab-[a-z0-9-]+)\)/gi, (_, label, target) => {
                const cleanLabel = label.replace(/\s*→\s*$/, '').trim();
                return `<button type="button" class="ew-ai-inline-action" data-tab-target="${target}">${cleanLabel} →</button>`;
            });
            const bareActionMap = {
                'open brand promotions': '#tab-promotions',
                'brand promotions': '#tab-promotions',
                'view invoices': '#tab-invoices',
                'billing & gst invoices': '#tab-invoices',
                'rate creators': '#tab-reviews',
                'creator review': '#tab-reviews',
                'past collaborators': '#tab-collaborators',
                'open campaigns': '#tab-campaigns',
                'open sent invitations': '#tab-invitations',
                'sent invitations': '#tab-invitations',
                'open contracts': '#tab-contracts',
                'open logistics': '#tab-logistics',
                'logistics & seeding': '#tab-logistics',
                'open events & venues': '#tab-events',
                'events & venues': '#tab-events',
                'open team & plan': '#tab-team',
                'team & plan': '#tab-team',
                'open company profile': '#tab-company',
                'open analytics': '#tab-analytics',
                'requests & alerts': '#tab-requests',
                'open brand contracts': '#tab-brand-contracts',
                'open brand campaigns': '#tab-brand-campaigns',
                'open opportunities': '#tab-opportunities',
                'open my payments': '#tab-my-payments',
                'open profile': '#tab-profile',
                'open applications': '#tab-applications',
                'open manage events': '#tab-manage-events',
                'open client enquiries': '#tab-client-enquiries',
                'open brand sponsorships': '#tab-sponsorship-opportunities',
                'open payments': '#tab-payments',
                'open venues': '#tab-venues',
                'open professionals': '#tab-professionals',
                'open projects': '#tab-projects',
                'open auditions': '#tab-auditions',
                'open talent search': '#tab-talent',
                'open budget': '#tab-budget',
                'open users & verification': '#tab-users',
                'open enquiries & tickets': '#tab-complaints',
                'open disputes': '#tab-disputes',
                'open announcements': '#tab-announcements',
                'open contracts & payments': '#tab-contracts-payments',
                'open audit logs': '#tab-audit-logs'
            };
            s = s.replace(/\[(Open Brand Promotions|Brand Promotions|View Invoices|Billing &amp; GST Invoices|Rate Creators|Creator Review|Past Collaborators|Open Campaigns|Open Sent Invitations|Sent Invitations|Open Contracts|Open Logistics|Logistics &amp; Seeding|Open Events &amp; Venues|Events &amp; Venues|Open Team &amp; Plan|Team &amp; Plan|Open Company Profile|Open Analytics|Requests &amp; Alerts|Open Brand Contracts|Open Brand Campaigns|Open Opportunities|Open My Payments|Open Profile|Open Applications|Open Manage Events|Open Client Enquiries|Open Brand Sponsorships|Open Payments|Open Venues|Open Professionals|Open Projects|Open Auditions|Open Talent Search|Open Budget|Open Users &amp; Verification|Open Enquiries &amp; Tickets|Open Disputes|Open Announcements|Open Contracts &amp; Payments|Open Audit Logs)\](?!\()/gi, (m, label) => {
                const key = label.replace(/&amp;/g, '&').toLowerCase().trim();
                const target = bareActionMap[key];
                return target ? `<button type="button" class="ew-ai-inline-action" data-tab-target="${target}">${label} →</button>` : m;
            });
            s = s.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>');
            s = s.replace(/(^|[^*])\*([^*]+)\*/g, '$1<em>$2</em>');
            s = s.replace(/`([^`]+)`/g, '<code class="ew-ai-code">$1</code>');
            return s;
        };

        const isTableSeparator = (line) => /^\s*\|?\s*:?-{2,}:?\s*(\|\s*:?-{2,}:?\s*)+\|?\s*$/.test(line);
        const splitTableRow = (line) => {
            let trimmed = line.trim();
            if (trimmed.startsWith('|')) trimmed = trimmed.slice(1);
            if (trimmed.endsWith('|')) trimmed = trimmed.slice(0, -1);
            return trimmed.split('|').map((c) => c.trim());
        };

        while (i < lines.length) {
            const line = lines[i];
            if (line.includes('|') && i + 1 < lines.length && isTableSeparator(lines[i + 1])) {
                const headers = splitTableRow(line);
                i += 2;
                const rows = [];
                while (i < lines.length && lines[i].includes('|') && lines[i].trim() !== '') {
                    rows.push(splitTableRow(lines[i]));
                    i++;
                }
                const thHtml = headers.map((h) => `<th>${inlineFormat(h)}</th>`).join('');
                const trHtml = rows.map((r) => {
                    const cells = headers.map((_, idx) => `<td>${inlineFormat(r[idx] ?? '')}</td>`).join('');
                    return `<tr>${cells}</tr>`;
                }).join('');
                out.push(`<div class="ew-ai-table-wrap"><table class="ew-ai-table"><thead><tr>${thHtml}</tr></thead><tbody>${trHtml}</tbody></table></div>`);
                continue;
            }
            if (/^\s*#{1,3}\s+/.test(line)) {
                out.push(`<div class="ew-ai-md-h">${inlineFormat(line.replace(/^\s*#{1,3}\s+/, ''))}</div>`);
                i++;
                continue;
            }
            if (/^\s*[•\-*]\s+/.test(line)) {
                const items = [];
                while (i < lines.length && /^\s*[•\-*]\s+/.test(lines[i])) {
                    items.push(`<li>${inlineFormat(lines[i].replace(/^\s*[•\-*]\s+/, ''))}</li>`);
                    i++;
                }
                out.push(`<ul class="ew-ai-list">${items.join('')}</ul>`);
                continue;
            }
            if (/^\s*\d+\.\s+/.test(line)) {
                const items = [];
                while (i < lines.length && /^\s*\d+\.\s+/.test(lines[i])) {
                    items.push(`<li>${inlineFormat(lines[i].replace(/^\s*\d+\.\s+/, ''))}</li>`);
                    i++;
                }
                out.push(`<ol class="ew-ai-list">${items.join('')}</ol>`);
                continue;
            }
            if (line.trim() === '') {
                out.push('<div class="ew-ai-gap"></div>');
            } else {
                out.push(`<div class="ew-ai-p">${inlineFormat(line)}</div>`);
            }
            i++;
        }
        return out.join('');
    }

    function nowTime() {
        return new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    }

    function ensureLucide(cb) {
        if (window.lucide && typeof window.lucide.createIcons === 'function') {
            cb();
            return;
        }
        if (document.getElementById('ew-lucide-cdn')) {
            setTimeout(cb, 250);
            return;
        }
        const s = document.createElement('script');
        s.id = 'ew-lucide-cdn';
        s.src = 'https://unpkg.com/lucide@latest/dist/umd/lucide.min.js';
        s.async = true;
        s.onload = () => cb();
        s.onerror = () => cb();
        document.head.appendChild(s);
    }

    function refreshIcons(root) {
        if (window.lucide && typeof window.lucide.createIcons === 'function') {
            window.lucide.createIcons({ attrs: { width: 16, height: 16 }, nameAttr: 'data-lucide', root: root || document });
        }
    }

    function injectStyles() {
        if (document.getElementById('ew-ai-chatbot-styles')) return;
        const style = document.createElement('style');
        style.id = 'ew-ai-chatbot-styles';
        style.textContent = `
            .ew-ai-fab {
                position: fixed;
                bottom: 24px;
                right: 24px;
                z-index: 9995;
                width: 56px;
                height: 56px;
                padding: 0;
                display: inline-flex;
                align-items: center;
                justify-content: center;
                border-radius: 50%;
                border: 2px solid rgba(255,255,255,0.85);
                background: linear-gradient(135deg, #fff1f2 0%, #ffffff 100%);
                cursor: grab;
                touch-action: none;
                user-select: none;
                box-shadow: 0 12px 30px rgba(15, 23, 42, 0.24);
                transition: transform 0.18s ease, box-shadow 0.18s ease;
            }
            .ew-ai-fab.ew-ai-dragging { cursor: grabbing; transition: none; }
            .ew-ai-fab:hover {
                transform: translateY(-3px) scale(1.05);
                box-shadow: 0 16px 36px rgba(225, 29, 72, 0.30);
            }
            .ew-ai-fab.ew-ai-has-hub { bottom: 20px; right: 312px; width: 50px; height: 50px; }
            .ew-ai-panel {
                position: fixed;
                bottom: 84px;
                right: 24px;
                z-index: 10010;
                width: min(410px, calc(100vw - 24px));
                height: min(600px, calc(100vh - 108px));
                background: #ffffff;
                border: 1px solid #e2e8f0;
                border-radius: 20px;
                box-shadow: 0 24px 64px rgba(15, 23, 42, 0.24);
                display: flex;
                flex-direction: column;
                overflow: hidden;
                font-family: inherit;
                color: #0f172a;
                opacity: 0;
                transform: translateY(14px) scale(0.97);
                pointer-events: none;
                transition: opacity 0.2s ease, transform 0.2s ease;
            }
            .ew-ai-panel.ew-ai-has-hub { bottom: 82px; right: 20px; }
            .ew-ai-panel.open { opacity: 1; transform: translateY(0) scale(1); pointer-events: auto; }
            .ew-ai-header {
                display: flex;
                align-items: center;
                justify-content: space-between;
                gap: 10px;
                padding: 14px 16px;
                background: linear-gradient(135deg, #0f172a 0%, #1e293b 100%);
                color: #ffffff;
                cursor: grab;
                touch-action: none;
                user-select: none;
            }
            .ew-ai-header.ew-ai-dragging { cursor: grabbing; }
            .ew-ai-title-wrap { display: flex; align-items: center; gap: 10px; min-width: 0; }
            .ew-ai-avatar {
                width: 34px;
                height: 34px;
                border-radius: 10px;
                background: linear-gradient(135deg, #e11d48, #fb7185);
                display: inline-flex;
                align-items: center;
                justify-content: center;
                flex-shrink: 0;
            }
            .ew-ai-status-row { display: inline-flex; align-items: center; gap: 5px; font-size: 11px; color: #cbd5e1; margin-top: 2px; }
            .ew-ai-dot { width: 7px; height: 7px; border-radius: 999px; background: #10b981; }
            .ew-ai-header-actions { display: inline-flex; align-items: center; gap: 4px; }
            .ew-ai-icon-btn {
                width: 30px;
                height: 30px;
                border-radius: 8px;
                border: 1px solid rgba(255,255,255,0.14);
                background: rgba(255,255,255,0.08);
                color: #f8fafc;
                display: inline-flex;
                align-items: center;
                justify-content: center;
                cursor: pointer;
                transition: background 0.15s ease;
            }
            .ew-ai-icon-btn:hover { background: rgba(255,255,255,0.18); }
            .ew-ai-body {
                flex: 1;
                overflow-y: auto;
                padding: 14px;
                background: #f8fafc;
                display: flex;
                flex-direction: column;
                gap: 10px;
            }
            .ew-ai-suggestions { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 2px; }
            .ew-ai-chip {
                border: 1px solid #fecdd3;
                background: #fff1f2;
                color: #be123c;
                border-radius: 999px;
                padding: 6px 11px;
                font-family: inherit;
                font-size: 12px;
                font-weight: 600;
                cursor: pointer;
                text-align: left;
                text-decoration: none;
                display: inline-flex;
                align-items: center;
                gap: 4px;
                transition: background 0.15s ease, transform 0.15s ease;
            }
            .ew-ai-chip:hover { background: #ffe4e6; transform: translateY(-1px); }
            .ew-ai-chip.primary {
                background: #0f172a;
                color: #ffffff;
                border-color: #0f172a;
            }
            .ew-ai-chip.primary:hover { background: #1e293b; }
            .ew-ai-msg-row { display: flex; flex-direction: column; max-width: 90%; animation: ewAiFadeIn 0.18s ease-out; }
            .ew-ai-msg-row.user { align-self: flex-end; align-items: flex-end; }
            .ew-ai-msg-row.model { align-self: flex-start; align-items: flex-start; }
            .ew-ai-model-wrap { display: flex; align-items: flex-start; gap: 8px; width: 100%; }
            .ew-ai-model-badge {
                width: 26px;
                height: 26px;
                border-radius: 999px;
                background: linear-gradient(135deg, #e11d48 0%, #fb7185 100%);
                color: #ffffff;
                display: inline-flex;
                align-items: center;
                justify-content: center;
                flex-shrink: 0;
                margin-top: 2px;
                box-shadow: 0 2px 6px rgba(225, 29, 72, 0.25);
            }
            .ew-ai-model-col { display: flex; flex-direction: column; align-items: flex-start; min-width: 0; flex: 1; }
            .ew-ai-bubble { padding: 10px 13px; border-radius: 16px; font-size: 13.5px; line-height: 1.5; word-break: break-word; }
            .ew-ai-msg-row.user .ew-ai-bubble {
                background: linear-gradient(135deg, #e11d48 0%, #f97316 100%);
                color: #ffffff;
                border-top-right-radius: 4px;
                box-shadow: 0 4px 12px rgba(225, 29, 72, 0.22);
            }
            .ew-ai-msg-row.model .ew-ai-bubble {
                background: #F8FAFC;
                color: #0f172a;
                border: 1px solid #e2e8f0;
                border-top-left-radius: 4px;
                box-shadow: 0 2px 6px rgba(15,23,42,0.04);
            }
            .ew-ai-msg-row.error .ew-ai-bubble { background: #fef2f2; color: #991b1b; border: 1px solid #fecaca; }
            .ew-ai-user-meta { font-size: 10px; color: rgba(255,255,255,0.85); margin-top: 4px; text-align: right; display: flex; align-items: center; justify-content: flex-end; gap: 3px; }
            .ew-ai-msg-meta-row { display: flex; align-items: center; gap: 8px; margin-top: 4px; padding: 0 2px; }
            .ew-ai-time { font-size: 10.5px; color: #64748b; }
            .ew-ai-copy-btn {
                border: none;
                background: transparent;
                color: #64748b;
                font-family: inherit;
                font-size: 10.5px;
                font-weight: 600;
                display: inline-flex;
                align-items: center;
                gap: 3px;
                padding: 2px 6px;
                border-radius: 6px;
                cursor: pointer;
                opacity: 0.35;
                transition: opacity 0.15s ease, background 0.15s ease, color 0.15s ease;
            }
            .ew-ai-msg-row.model:hover .ew-ai-copy-btn,
            .ew-ai-copy-btn:focus-visible,
            .ew-ai-copy-btn.copied { opacity: 1; }
            .ew-ai-copy-btn:hover { background: #e2e8f0; color: #0f172a; }
            .ew-ai-copy-btn.copied { background: #dcfce7; color: #15803d; }
            .ew-ai-inline-action {
                display: inline-flex;
                align-items: center;
                gap: 4px;
                margin: 4px 5px 2px 0;
                padding: 4px 10px;
                border-radius: 999px;
                border: 1px solid #fecdd3;
                background: #fff1f2;
                color: #be123c;
                font-family: inherit;
                font-size: 11.5px;
                font-weight: 600;
                cursor: pointer;
                transition: background 0.15s ease, transform 0.15s ease;
            }
            .ew-ai-inline-action:hover { background: #ffe4e6; transform: translateY(-1px); }
            .ew-ai-code { background: rgba(15,23,42,0.07); padding: 1px 5px; border-radius: 4px; font-size: 12px; }
            .ew-ai-md-h { font-weight: 700; font-size: 13.5px; color: #0f172a; margin: 4px 0 3px; }
            .ew-ai-p { margin: 1px 0; }
            .ew-ai-gap { height: 6px; }
            .ew-ai-list { margin: 4px 0; padding-left: 18px; }
            .ew-ai-list li { margin: 2px 0; }
            .ew-ai-table-wrap { overflow-x: auto; margin: 8px 0 4px; border-radius: 10px; border: 1px solid #e2e8f0; background: #ffffff; }
            .ew-ai-table { width: 100%; border-collapse: collapse; font-size: 12px; }
            .ew-ai-table th { background: #F1F5F9; color: #475569; font-weight: 700; text-align: left; padding: 6px 9px; border-bottom: 1px solid #e2e8f0; white-space: nowrap; }
            .ew-ai-table td { padding: 6px 9px; border-bottom: 1px solid #f1f5f9; color: #334155; }
            .ew-ai-table td:last-child { font-weight: 700; color: #0f172a; }
            .ew-ai-table tr:last-child td { border-bottom: none; }
            .ew-ai-typing { display: inline-flex; align-items: center; gap: 8px; padding: 9px 13px; border-radius: 16px; border-top-left-radius: 4px; background: #F8FAFC; border: 1px solid #e2e8f0; color: #64748b; font-size: 12px; font-weight: 500; }
            .ew-ai-typing-dots { display: inline-flex; align-items: center; gap: 4px; }
            .ew-ai-typing-dots span { width: 6px; height: 6px; border-radius: 50%; background: #e11d48; animation: ewAiBounce 1.2s infinite ease-in-out; }
            .ew-ai-typing-dots span:nth-child(2) { animation-delay: 0.16s; }
            .ew-ai-typing-dots span:nth-child(3) { animation-delay: 0.32s; }
            .ew-ai-quick-bar {
                display: flex;
                flex-wrap: wrap;
                align-items: center;
                gap: 6px;
                padding: 8px 12px;
                background: #ffffff;
                border-top: 1px solid #e2e8f0;
            }
            .ew-ai-quick-chip {
                border: 1px solid #e2e8f0;
                background: #f8fafc;
                color: #0f172a;
                border-radius: 999px;
                padding: 4px 9px;
                font-family: inherit;
                font-size: 11px;
                font-weight: 600;
                white-space: nowrap;
                flex-shrink: 0;
                cursor: pointer;
                transition: all 0.15s ease;
            }
            .ew-ai-quick-chip:hover { background: #fff1f2; border-color: #fecdd3; color: #be123c; }
            .ew-ai-footer { padding: 8px 12px 10px; background: #ffffff; border-top: 1px solid #f1f5f9; display: flex; align-items: flex-end; gap: 8px; }
            .ew-ai-input {
                flex: 1;
                resize: none;
                min-height: 40px;
                max-height: 110px;
                border: 1px solid #cbd5e1;
                border-radius: 12px;
                padding: 9px 12px;
                font-family: inherit;
                font-size: 13.5px;
                line-height: 1.4;
                color: #0f172a;
                outline: none;
            }
            .ew-ai-input:focus { border-color: #e11d48; box-shadow: 0 0 0 3px rgba(225, 29, 72, 0.12); }
            .ew-ai-send {
                height: 40px;
                padding: 0 14px;
                border-radius: 12px;
                border: none;
                background: #e11d48;
                color: #ffffff;
                font-family: inherit;
                font-size: 13px;
                font-weight: 700;
                display: inline-flex;
                align-items: center;
                gap: 6px;
                cursor: pointer;
                transition: background 0.15s ease, opacity 0.15s ease;
            }
            .ew-ai-send:hover:not(:disabled) { background: #be123c; }
            .ew-ai-send:disabled { opacity: 0.55; cursor: not-allowed; }
            @keyframes ewAiFadeIn { from { opacity: 0; transform: translateY(4px); } to { opacity: 1; transform: translateY(0); } }
            @keyframes ewAiBounce { 0%, 80%, 100% { transform: scale(0.65); opacity: 0.5; } 40% { transform: scale(1); opacity: 1; } }
            @media (max-width: 520px) {
                .ew-ai-fab.ew-ai-has-hub { bottom: 76px; right: 16px; }
                .ew-ai-panel, .ew-ai-panel.ew-ai-has-hub { right: 12px; left: 12px; width: auto; bottom: 78px; height: min(74vh, 560px); }
            }
        `;
        document.head.appendChild(style);
    }

    function buildUI() {
        injectStyles();

        const fab = document.createElement('button');
        fab.id = 'ew-ai-fab';
        fab.type = 'button';
        fab.className = 'ew-ai-fab';
        fab.setAttribute('aria-label', 'Open Robot Assistant');
        fab.title = 'Open Assistant';
        fab.innerHTML = `
            <svg width="32" height="32" viewBox="0 0 36 36" fill="none" aria-hidden="true">
                <line x1="18" y1="3" x2="18" y2="8" stroke="#e11d48" stroke-width="2.4" stroke-linecap="round"/>
                <circle cx="18" cy="3" r="2.2" fill="#f59e0b"/>
                <rect x="6" y="8" width="24" height="19" rx="6" fill="#0f172a" stroke="#e11d48" stroke-width="1.8"/>
                <rect x="3" y="14" width="3" height="7" rx="1.5" fill="#e11d48"/>
                <rect x="30" y="14" width="3" height="7" rx="1.5" fill="#e11d48"/>
                <circle cx="13" cy="16" r="2.6" fill="#38bdf8"/>
                <circle cx="23" cy="16" r="2.6" fill="#38bdf8"/>
                <path d="M13 22h10" stroke="#fbbf24" stroke-width="2.2" stroke-linecap="round"/>
            </svg>
        `;

        function getDashboardBotMeta() {
            if (isBrandDashboard()) return { title: 'Brand Workspace AI', status: 'Online \u2022 Workspace Assistant', welcome: 'Hi! Welcome to <strong>Brand Workspace</strong>. Ask me about Campaigns &amp; Direct Hire, Brand Promotions, Past Collaborators, Contracts, Logistics &amp; Seeding, Billing &amp; GST Invoices, or Analytics:' };
            if (isProfessionalDashboard()) return { title: 'Professional Support Bot', status: 'Online \u2022 Talent Assistant', welcome: 'Hi! Welcome to <strong>Professional Dashboard Support</strong>. Choose a guide below or ask about adding photos &amp; reels, connecting with casting/brand companies &amp; actors, movie contracts, or subscriptions:' };
            if (isEventDashboard()) return { title: 'Event Management Bot', status: 'Online \u2022 Event Assistant', welcome: 'Hi! Welcome to <strong>Event Management Bot</strong>. Pick a module group below or ask about Events, Passes, Venues, Service Vendors, Talent, Casting, Brands, Team, Budget, Schedule, Payments, Reports, or Subscription:' };
            if (isServiceVendorDashboard()) return { title: 'Service Vendor Bot', status: 'Online \u2022 Service Vendor Assistant', welcome: 'Hi! Welcome to <strong>Service Vendor Dashboard</strong>. Ask me about listing production &amp; event services, managing bookings, quotations, or payouts:' };
            if (isVendorDashboard()) return { title: 'Vendor Support Bot', status: 'Online \u2022 Vendor Assistant', welcome: 'Hi! Welcome to <strong>Vendor Support Bot</strong>. Pick a module group below or ask about Listings, Business Profile, Locations, Bookings, Availability, Quotations, Brand Campaigns, Inventory, Team, Payments, Reviews, Analytics, or Subscription:' };
            if (isInvestorDashboard()) return { title: 'Investor Desk Bot', status: 'Online \u2022 Investor Assistant', welcome: 'Hi! Welcome to <strong>Investor Desk Bot</strong>. Pick a module below or ask about Requests &amp; Inbox, Project Marketplace, Deal Pipeline, Tranche Tracker, ROI Analytics, Team Access, Investment Models (Equity, Revenue Share, Co-Production, Debt), or Plans:' };
            if (isCastingDashboard()) return { title: 'Casting Studio Bot', status: 'Online \u2022 Casting Assistant', welcome: 'Hi! Welcome to <strong>Casting Studio Bot</strong>. Pick a module group below or ask about Movie Projects, Applications, Auditions, Shortlisting, Talent Search, Artist Agreements, Actors &amp; Payments, Event/Vendor Coordination, Scheduling, Budget, Investors, Movie Promotions, Reels Showcase, Comms, Team, Reports, or Packages:' };
            if (isAdminDashboard()) return { title: 'Admin Control AI', status: 'Online \u2022 Admin Assistant', welcome: 'Hi! Welcome to <strong>Admin Dashboard</strong>. Ask me about account verifications, portal approvals, announcements, commissions, or enquiries &amp; support:' };
            if (isUsersDashboard()) return { title: 'Audience & Users AI', status: 'Online \u2022 User Assistant', welcome: 'Hi! Welcome to <strong>Users Dashboard</strong>. Ask me about streaming movies &amp; trailers, Brand Promotional Videos, booking event passes, or your wishlist:' };
            if (isInfluencerDashboard()) return { title: 'Influencer Studio AI', status: 'Online \u2022 Influencer Assistant', welcome: 'Hi! Welcome to <strong>Influencer Dashboard</strong>. Ask me about brand campaign pitches, Influencer Team squads, deliverables, or Razorpay payouts:' };
            return { title: 'Entertainment World AI', status: 'Online \u2022 Smart Assistant', welcome: 'Hi! Welcome to <strong>Entertainment World</strong>. Choose <strong>Services</strong>, <strong>About</strong>, <strong>Plans</strong>, or <strong>Sign Up</strong> below:' };
        }
        function getQuickChipsForDashboard() {
            if (isBrandDashboard()) {
                return [
                    { label: '📊 Summary', prompt: 'Give me a workspace summary' },
                    { label: '📣 Promotions', prompt: 'Show Brand Promotions and draft reviews' },
                    { label: '🎯 Campaigns', prompt: 'Show campaigns, sent invitations, and wishlisted creators' },
                    { label: '📝 Contracts', prompt: 'Show contracts status and pending countersignatures' },
                    { label: '🎪 Events', prompt: 'Show events and venues enquiries and bookings' },
                    { label: '📦 Logistics', prompt: 'Show logistics and seeding shipments status' },
                    { label: '🤝 Collaborators', prompt: 'List our past collaborators, ratings, and pending reviews' },
                    { label: '💰 Billing', prompt: 'Show billing, GST invoices, team seats, and subscription plan' },
                    { label: '✍️ Write Copy', prompt: 'Write a campaign brief idea and brand tagline for our company' }
                ];
            }
            if (isProfessionalDashboard() || isInfluencerDashboard()) {
                return [
                    { label: '📊 Summary', prompt: 'Give me a summary of my creator workspace, promotions, and contracts' },
                    { label: '📣 Promotions', prompt: 'How are my Brand Promotions and draft approvals looking?' },
                    { label: '🤝 Campaigns', prompt: 'Show me how to pitch to Brand Campaigns and Opportunities' },
                    { label: '📝 Contracts', prompt: 'What is the status of my Brand Contracts and Movie Contracts?' },
                    { label: '🎬 Auditions', prompt: 'Show my Audition Invitations and Applications status' },
                    { label: '💰 Payments', prompt: 'Show my promotion earnings and payout records' },
                    { label: '👤 Profile', prompt: 'How can I optimize my Profile, photos, and showreel?' },
                    { label: '🌐 Network', prompt: 'How do I connect with Studios, Brands, and Creators in My Network?' }
                ];
            }
            if (isEventDashboard()) {
                return [
                    { label: '📊 Summary', prompt: 'Give me a summary of my Event Management workspace' },
                    { label: '🎪 Events', prompt: 'Show my created events and how to manage them' },
                    { label: '🎟️ Passes', prompt: 'How do audience passes and Razorpay ticket sales work?' },
                    { label: '📩 Enquiries', prompt: 'Show my pending Client and Brand Enquiries' },
                    { label: '🏆 Sponsors', prompt: 'How do I pitch Event Sponsorships to Brands?' },
                    { label: '🏟️ Venues', prompt: 'How do I book shooting venues and Service Vendors?' },
                    { label: '🎭 Talent', prompt: 'How do I book Professionals and manage my Event Team?' },
                    { label: '💰 Payments', prompt: 'Show my Event Payments, Budget, and Reports overview' }
                ];
            }
            if (isCastingDashboard()) {
                return [
                    { label: '📊 Summary', prompt: 'Give me a summary of my Casting Studio projects, applications, and contracts' },
                    { label: '🎬 Projects', prompt: 'How do I create and manage Movie Projects and Casting Calls?' },
                    { label: '📥 Applications', prompt: 'How do I review and shortlist Talent Applications?' },
                    { label: '🎤 Auditions', prompt: 'How do I schedule Auditions and Screen Tests?' },
                    { label: '📝 Contracts', prompt: 'Show Artist Agreements and contract status' },
                    { label: '🔍 Talent', prompt: 'How do I search and invite verified Talent?' },
                    { label: '💰 Budget', prompt: 'How do I track Production Budget and Expenses?' },
                    { label: '🤝 Investors', prompt: 'How do I pitch film slates to Investors?' }
                ];
            }
            if (isAdminDashboard()) {
                return [
                    { label: '📊 Summary', prompt: 'Give me a live platform summary of users, verifications, tickets, and disputes' },
                    { label: '👥 Users', prompt: 'How many accounts are pending Admin verification?' },
                    { label: '🎫 Tickets', prompt: 'Show open Support Tickets and Contact Enquiries' },
                    { label: '⚖️ Disputes', prompt: 'Show active Brand-Creator Disputes' },
                    { label: '📢 Announces', prompt: 'How do I publish Platform Announcements?' },
                    { label: '📜 Contracts', prompt: 'Where do I monitor platform Contracts and Payments?' },
                    { label: '🧾 Plans', prompt: 'How do I manage Subscription Plans and Commissions?' },
                    { label: '📋 Audit Logs', prompt: 'Where can I inspect Admin Audit Logs?' }
                ];
            }
            if (isVendorDashboard() || isServiceVendorDashboard()) {
                return [
                    { label: '📊 Summary', prompt: 'Give me a summary of my Vendor workspace' },
                    { label: '🏢 Listings', prompt: 'How do I add and manage Venue or Service listings?' },
                    { label: '📅 Bookings', prompt: 'How do I manage incoming Booking Requests and Availability?' },
                    { label: '📄 Quotes', prompt: 'How do I send Quotations and Invoices?' },
                    { label: '📣 Campaigns', prompt: 'How do I pitch to Brand Campaigns?' },
                    { label: '💰 Payments', prompt: 'How do Razorpay Vendor payouts work?' },
                    { label: '⭐ Reviews', prompt: 'Where can I view my Ratings and Reviews?' }
                ];
            }
            if (isInvestorDashboard()) {
                return [
                    { label: '📊 Summary', prompt: 'Give me a summary of my Investor Desk' },
                    { label: '🎬 Projects', prompt: 'How do I explore funding-open film slates in Project Marketplace?' },
                    { label: '🤝 Deal Rooms', prompt: 'How does the Deal Pipeline work with Casting Studios?' },
                    { label: '💸 Tranches', prompt: 'How do I track Milestone Tranches?' },
                    { label: '📈 ROI', prompt: 'Where can I view ROI Analytics?' },
                    { label: '📩 Inbox', prompt: 'How do I review Studio Requests & Inbox?' }
                ];
            }
            if (isUsersDashboard()) {
                return [
                    { label: '🎬 Movies', prompt: 'How do I stream movies and trailers?' },
                    { label: '📣 Promos', prompt: 'Where can I watch Brand Promotional Videos?' },
                    { label: '🎟️ Events', prompt: 'How do I book live event passes?' },
                    { label: '❤️ Wishlist', prompt: 'How do I manage my Wishlist and followed stars?' },
                    { label: '⭐ Plans', prompt: 'What are the User subscription plans?' }
                ];
            }
            return [];
        }
        const quickChips = getQuickChipsForDashboard();
        const isAnyDashboard = quickChips.length > 0;

        const botMeta = getDashboardBotMeta();
        const panel = document.createElement('section');
        panel.id = 'ew-ai-panel';
        panel.className = 'ew-ai-panel';
        panel.setAttribute('role', 'dialog');
        panel.setAttribute('aria-label', 'Entertainment World AI Assistant');
        panel.innerHTML = `
            <header class="ew-ai-header">
                <div class="ew-ai-title-wrap">
                    <span class="ew-ai-avatar"><i data-lucide="bot"></i></span>
                    <div>
                        <div style="font-weight:700;font-size:14px;">${botMeta.title}</div>
                        <div class="ew-ai-status-row">
                            <span id="ew-ai-status-dot" class="ew-ai-dot"></span>
                            <span id="ew-ai-status-text">${botMeta.status}</span>
                        </div>
                    </div>
                </div>
                <div class="ew-ai-header-actions">
                    <button id="ew-ai-new-btn" class="ew-ai-icon-btn" type="button" title="New Conversation" aria-label="New Conversation"><i data-lucide="plus-circle"></i></button>
                    <button id="ew-ai-clear-btn" class="ew-ai-icon-btn" type="button" title="Clear Chat" aria-label="Clear Chat"><i data-lucide="trash-2"></i></button>
                    <button id="ew-ai-close-btn" class="ew-ai-icon-btn" type="button" title="Close" aria-label="Close"><i data-lucide="x"></i></button>
                </div>
            </header>
            <div id="ew-ai-body" class="ew-ai-body"></div>
            ${isAnyDashboard ? `
            <div id="ew-ai-quick-bar" class="ew-ai-quick-bar" aria-label="Quick prompts">
                ${quickChips.map((c) => `<button type="button" class="ew-ai-quick-chip" data-prompt="${escapeHtml(c.prompt)}">${escapeHtml(c.label)}</button>`).join('')}
            </div>` : ''}
            <form id="ew-ai-form" class="ew-ai-footer">
                <textarea id="ew-ai-input" class="ew-ai-input" rows="1" placeholder="Ask anything about Entertainment World..."></textarea>
                <button id="ew-ai-send" class="ew-ai-send" type="submit">
                    <i data-lucide="send"></i>
                    <span>Send</span>
                </button>
            </form>
        `;

        document.body.appendChild(fab);
        document.body.appendChild(panel);

        function syncHubOffset() {
            const hasHub = Boolean(document.getElementById('ew-hub-badge') || document.querySelector('#floatingSupportBotBtn'));
            fab.classList.toggle('ew-ai-has-hub', hasHub);
            panel.classList.toggle('ew-ai-has-hub', hasHub);
        }
        syncHubOffset();
        setTimeout(syncHubOffset, 700);

        const bodyEl = document.getElementById('ew-ai-body');
        const inputEl = document.getElementById('ew-ai-input');
        const sendBtn = document.getElementById('ew-ai-send');
        const formEl = document.getElementById('ew-ai-form');

        function handleQuickCategory(kind) {
            if (kind === 'services') {
                messages.push({ role: 'user', text: 'Services', time: nowTime() });
                messages.push({
                    role: 'model',
                    text: 'Choose a **Dashboard** below to see what it does and open it:',
                    time: nowTime(),
                    actionType: 'services_list'
                });
            } else if (kind === 'plans') {
                messages.push({ role: 'user', text: 'Plans', time: nowTime() });
                messages.push({
                    role: 'model',
                    text: 'Choose a **Dashboard** below to view its subscription plans in INR (₹):',
                    time: nowTime(),
                    actionType: 'plans_list'
                });
            } else if (kind === 'about') {
                messages.push({ role: 'user', text: 'About', time: nowTime() });
                messages.push({
                    role: 'model',
                    text: '**About Entertainment World**\nEntertainment World connects India\'s entertainment ecosystem across 7 collaborative dashboards:\n'
                        + '• **Professionals**: Build portfolios, upload showreels, apply to auditions & pitch to Brands.\n'
                        + '• **Vendors Management**: List venues, studios & production gear, and send quotations.\n'
                        + '• **Event Management**: Organize live shows, sell event passes & pitch brand sponsorships.\n'
                        + '• **Casting Productions**: Publish casting calls, schedule auditions & pitch film slates.\n'
                        + '• **Brand Promotions**: Post ad campaigns, hire creators, run team group chats & fund escrow.\n'
                        + '• **Users**: Stream movies & trailers, watch brand promo videos & book event passes.\n'
                        + '• **Investors**: Discover funding-open film slates & manage active Deal Rooms.',
                    time: nowTime(),
                    actionType: 'open_about'
                });
            } else if (kind === 'signup') {
                messages.push({ role: 'user', text: 'Sign Up', time: nowTime() });
                messages.push({
                    role: 'model',
                    text: 'Choose which **Dashboard** you want to sign up or log in to:',
                    time: nowTime(),
                    actionType: 'signup_list'
                });
            }
            saveMessages();
            renderMessages();
        }

        function handleDashboardChoice(kind, dash) {
            if (kind === 'service') {
                messages.push({ role: 'user', text: dash.name, time: nowTime() });
                messages.push({
                    role: 'model',
                    text: `**${dash.name} Dashboard**\n${dash.summary}`,
                    time: nowTime(),
                    actionType: 'open_dashboard',
                    dashName: dash.name,
                    dashHref: dash.href
                });
            } else if (kind === 'plan') {
                messages.push({ role: 'user', text: `${dash.name} Plans`, time: nowTime() });
                messages.push({
                    role: 'model',
                    text: `**${dash.name} Subscription Plans:**\n${dash.plans}`,
                    time: nowTime(),
                    actionType: 'open_plans',
                    dashName: dash.name,
                    planKey: dash.planKey
                });
            }
            saveMessages();
            renderMessages();
        }

        function buildQuickActionsEl() {
            const wrap = document.createElement('div');
            wrap.className = 'ew-ai-suggestions';
            if (isBrandDashboard()) {
                BRAND_ACTIONS.forEach((act) => {
                    const btn = document.createElement('button');
                    btn.type = 'button';
                    btn.className = 'ew-ai-chip';
                    btn.textContent = act.label;
                    btn.addEventListener('click', () => submitBrandAction(act));
                    wrap.appendChild(btn);
                });
                return wrap;
            }
            if (isProfessionalDashboard()) {
                PROFESSIONAL_ACTIONS.forEach((act) => {
                    const btn = document.createElement('button');
                    btn.type = 'button';
                    btn.className = 'ew-ai-chip';
                    btn.textContent = act.label;
                    btn.addEventListener('click', () => submitProfessionalAction(act));
                    wrap.appendChild(btn);
                });
                return wrap;
            }
            if (isEventDashboard()) {
                EVENT_ACTIONS.forEach((act) => {
                    const btn = document.createElement('button');
                    btn.type = 'button';
                    btn.className = 'ew-ai-chip';
                    btn.textContent = act.label;
                    btn.addEventListener('click', () => submitEventAction(act));
                    wrap.appendChild(btn);
                });
                return wrap;
            }
            if (isVendorDashboard()) {
                VENDOR_ACTIONS.forEach((act) => {
                    const btn = document.createElement('button');
                    btn.type = 'button';
                    btn.className = 'ew-ai-chip';
                    btn.textContent = act.label;
                    btn.addEventListener('click', () => submitVendorAction(act));
                    wrap.appendChild(btn);
                });
                return wrap;
            }
            if (isInvestorDashboard()) {
                INVESTOR_ACTIONS.forEach((act) => {
                    const btn = document.createElement('button');
                    btn.type = 'button';
                    btn.className = 'ew-ai-chip';
                    btn.textContent = act.label;
                    btn.addEventListener('click', () => submitInvestorAction(act));
                    wrap.appendChild(btn);
                });
                return wrap;
            }
            if (isCastingDashboard()) {
                CASTING_ACTIONS.forEach((act) => {
                    const btn = document.createElement('button');
                    btn.type = 'button';
                    btn.className = 'ew-ai-chip';
                    btn.textContent = act.label;
                    btn.addEventListener('click', () => submitCastingAction(act));
                    wrap.appendChild(btn);
                });
                return wrap;
            }
            if (isAdminDashboard()) {
                [
                    { label: 'Account Approvals', prompt: 'How do I verify and approve pending accounts in the Admin dashboard?' },
                    { label: 'Enquiries & Support', prompt: 'How do I review Contact Us enquiries and support tickets?' },
                    { label: 'Announcements', prompt: 'How do I publish platform announcements to all portals?' }
                ].forEach((act) => {
                    const btn = document.createElement('button');
                    btn.type = 'button';
                    btn.className = 'ew-ai-chip';
                    btn.textContent = act.label;
                    btn.addEventListener('click', () => submitMessage(act.prompt));
                    wrap.appendChild(btn);
                });
                return wrap;
            }
            if (isUsersDashboard()) {
                [
                    { label: 'Stream Movies', prompt: 'How do I stream movies, trailers, and Brand Promotional Videos?' },
                    { label: 'Book Event Passes', prompt: 'How do I book live event passes via Razorpay?' },
                    { label: 'User Plans', prompt: 'Compare Users subscription plans in INR.' }
                ].forEach((act) => {
                    const btn = document.createElement('button');
                    btn.type = 'button';
                    btn.className = 'ew-ai-chip';
                    btn.textContent = act.label;
                    btn.addEventListener('click', () => submitMessage(act.prompt));
                    wrap.appendChild(btn);
                });
                return wrap;
            }
            if (isInfluencerDashboard()) {
                [
                    { label: 'Brand Campaigns', prompt: 'How do I pitch to Brand Promotions campaigns as an Influencer?' },
                    { label: 'Team Squads', prompt: 'How do Influencer Team group chats and deliverables work?' },
                    { label: 'Escrow Payouts', prompt: 'How do Razorpay escrow payouts work for creators?' }
                ].forEach((act) => {
                    const btn = document.createElement('button');
                    btn.type = 'button';
                    btn.className = 'ew-ai-chip';
                    btn.textContent = act.label;
                    btn.addEventListener('click', () => submitMessage(act.prompt));
                    wrap.appendChild(btn);
                });
                return wrap;
            }
            if (isServiceVendorDashboard()) {
                [
                    { label: 'List Services', prompt: 'How do I list my production or event services?' },
                    { label: 'Bookings & Quotes', prompt: 'How do I manage bookings and quotations?' },
                    { label: 'Payouts & Plans', prompt: 'Tell me about Razorpay payouts and Vendor subscription plans.' }
                ].forEach((act) => {
                    const btn = document.createElement('button');
                    btn.type = 'button';
                    btn.className = 'ew-ai-chip';
                    btn.textContent = act.label;
                    btn.addEventListener('click', () => submitMessage(act.prompt));
                    wrap.appendChild(btn);
                });
                return wrap;
            }
            [
                { label: 'Services', kind: 'services' },
                { label: 'About', kind: 'about' },
                { label: 'Plans', kind: 'plans' },
                { label: 'Sign Up', kind: 'signup' }
            ].forEach((act) => {
                const btn = document.createElement('button');
                btn.type = 'button';
                btn.className = 'ew-ai-chip primary';
                btn.textContent = act.label;
                btn.addEventListener('click', () => handleQuickCategory(act.kind));
                wrap.appendChild(btn);
            });
            return wrap;
        }

        function navigateProfessionalView(viewName, scrollTarget) {
            const subTabMap = { 'movie-contracts': 'movie', 'event-contracts': 'event', 'brand-contracts': 'brand' };
            const resolvedView = subTabMap[viewName] ? 'contracts' : viewName;
            const navBtn = document.querySelector(`.ew-nav-item[data-view="${resolvedView}"]`)
                || document.querySelector(`.ew-nav-item[data-view="${viewName}"]`);
            if (navBtn) {
                navBtn.click();
            }
            if (subTabMap[viewName]) {
                setTimeout(() => {
                    document.querySelector(`[data-contracts-tab="${subTabMap[viewName]}"]`)?.click();
                }, 40);
            }
            if (scrollTarget) {
                setTimeout(() => {
                    const el = document.querySelector(scrollTarget);
                    if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' });
                }, 120);
            }
        }

        function matchProfessionalAction(text) {
            const lower = String(text || '').toLowerCase();
            if (lower.includes('photo') || lower.includes('avatar') || lower.includes('picture') || lower.includes('headshot')) {
                return PROFESSIONAL_ACTIONS[0];
            }
            if (lower.includes('reel') || lower.includes('video') || lower.includes('showreel') || lower.includes('monologue')) {
                return PROFESSIONAL_ACTIONS[1];
            }
            if (lower.includes('casting') || lower.includes('brand') || lower.includes('studio') || lower.includes('audition') || lower.includes('compan')) {
                return PROFESSIONAL_ACTIONS[2];
            }
            if (lower.includes('connect') || lower.includes('actor') || lower.includes('network') || lower.includes('chat') || lower.includes('follow')) {
                return PROFESSIONAL_ACTIONS[3];
            }
            if (lower.includes('contract') || lower.includes('agreement') || lower.includes('brief') || lower.includes('sign')) {
                return PROFESSIONAL_ACTIONS[4];
            }
            if (lower.includes('subscri') || lower.includes('plan') || lower.includes('pric') || lower.includes('billing') || lower.includes('upgrade') || lower.includes('premium') || lower.includes('pro elite')) {
                return PROFESSIONAL_ACTIONS[5];
            }
            return null;
        }

        function submitProfessionalAction(act) {
            if (isLoading) return;
            messages.push({ role: 'user', text: act.label, time: nowTime() });
            messages.push({
                role: 'model',
                text: act.reply,
                time: nowTime(),
                actionType: act.view ? 'open_professional_view' : null,
                proView: act.view || null,
                proScrollTarget: act.scrollTarget || null,
                proPageLabel: act.pageLabel || null,
                extraPages: act.extraPages || null
            });
            saveMessages();
            renderMessages();
        }

        function navigateEventView(viewName) {
            const navBtn = document.querySelector(`.nav-item[data-view="${viewName}"]`);
            if (navBtn) {
                navBtn.click();
            } else {
                const jumpLink = document.querySelector(`[data-jump="${viewName}"]`);
                if (jumpLink) jumpLink.click();
            }
        }

        function matchEventAction(text) {
            const lower = String(text || '').toLowerCase();
            for (const act of EVENT_ACTIONS) {
                if (Array.isArray(act.keywords) && act.keywords.some((kw) => lower.includes(kw))) {
                    return act;
                }
            }
            return null;
        }

        function submitEventAction(act) {
            if (isLoading) return;
            messages.push({ role: 'user', text: act.label, time: nowTime() });
            messages.push({
                role: 'model',
                text: act.reply,
                time: nowTime(),
                actionType: act.view ? 'open_event_view' : null,
                eventView: act.view || null,
                eventPageLabel: act.pageLabel || null,
                extraPages: act.extraPages || null
            });
            saveMessages();
            renderMessages();
        }

        function navigateVendorView(viewName) {
            const navBtn = document.querySelector(`.ew-nav-item[data-view="${viewName}"], .nav-item[data-view="${viewName}"]`);
            if (navBtn) navBtn.click();
        }

        function matchVendorAction(text) {
            const lower = String(text || '').toLowerCase();
            for (const act of VENDOR_ACTIONS) {
                if (Array.isArray(act.keywords) && act.keywords.some((kw) => lower.includes(kw))) {
                    return act;
                }
            }
            return null;
        }

        function submitVendorAction(act) {
            if (isLoading) return;
            messages.push({ role: 'user', text: act.label, time: nowTime() });
            messages.push({
                role: 'model',
                text: act.reply,
                time: nowTime(),
                actionType: act.view ? 'open_vendor_view' : null,
                vendorView: act.view || null,
                vendorPageLabel: act.pageLabel || null,
                extraPages: act.extraPages || null
            });
            saveMessages();
            renderMessages();
        }

        function navigateInvestorView(viewName, clickSelector) {
            if (clickSelector) {
                const el = document.querySelector(clickSelector);
                if (el) el.click();
                return;
            }
            const navBtn = document.querySelector(`.ew-nav-item[data-view="${viewName}"]`);
            if (navBtn) navBtn.click();
        }

        function matchInvestorAction(text) {
            const lower = String(text || '').toLowerCase();
            for (const act of INVESTOR_ACTIONS) {
                if (Array.isArray(act.keywords) && act.keywords.some((kw) => lower.includes(kw))) {
                    return act;
                }
            }
            return null;
        }

        function submitInvestorAction(act) {
            if (isLoading) return;
            messages.push({ role: 'user', text: act.label, time: nowTime() });
            messages.push({
                role: 'model',
                text: act.reply,
                time: nowTime(),
                actionType: (act.view || act.clickSelector) ? 'open_investor_view' : null,
                investorView: act.view || null,
                investorClickSelector: act.clickSelector || null,
                investorPageLabel: act.pageLabel || null,
                extraPages: act.extraPages || null,
                extraButtons: act.extraButtons || null
            });
            saveMessages();
            renderMessages();
        }

        function navigateCastingSection(sec, href) {
            if (href) {
                window.location.href = href;
                return;
            }
            if (typeof window.switchSection === 'function') {
                window.switchSection(sec);
                return;
            }
            const btn = document.querySelector(`.side-link[data-sec="${sec}"]`);
            if (btn) btn.click();
        }

        function matchCastingAction(text) {
            const lower = String(text || '').toLowerCase();
            for (const act of CASTING_ACTIONS) {
                if (Array.isArray(act.keywords) && act.keywords.some((kw) => lower.includes(kw))) {
                    return act;
                }
            }
            return null;
        }

        function submitCastingAction(act) {
            if (isLoading) return;
            messages.push({ role: 'user', text: act.label, time: nowTime() });
            messages.push({
                role: 'model',
                text: act.reply,
                time: nowTime(),
                actionType: (act.sec || act.href) ? 'open_casting_section' : null,
                castingSec: act.sec || null,
                castingHref: act.href || null,
                castingPageLabel: act.pageLabel || null,
                extraPages: act.extraPages || null
            });
            saveMessages();
            renderMessages();
        }

        function matchBrandPageAction(text) {
            const lower = String(text || '').toLowerCase();
            if (lower.includes('venue') || lower.includes('event') || lower.includes('enquir') || lower.includes('quote')) {
                return { page: 'events-venues', pageLabel: 'Events & Venues →' };
            }
            if (lower.includes('campaign') || lower.includes('direct hire') || lower.includes('pitch') || lower.includes('applicant')) {
                return { page: 'direct-hire', pageLabel: 'Brand Direct Hire →', extraPages: [{ page: 'campaigns', label: 'Campaign Post →' }] };
            }
            if (lower.includes('creator') || lower.includes('talent') || lower.includes('search')) {
                return { page: 'talents', pageLabel: 'Find Creators →', extraPages: [{ page: 'wishlist', label: 'Wishlisted →' }] };
            }
            if (lower.includes('wishlist') || lower.includes('shortlist') || lower.includes('saved')) {
                return { page: 'wishlist', pageLabel: 'Wishlisted →' };
            }
            if (lower.includes('message') || lower.includes('chat') || lower.includes('inbox')) {
                return { page: 'messages', pageLabel: 'Messages →' };
            }
            if (lower.includes('review') || lower.includes('deliverable') || lower.includes('rating')) {
                return { page: 'reviews', pageLabel: 'Creator Review →' };
            }
            if (lower.includes('notif') || lower.includes('alert') || lower.includes('request')) {
                return { page: 'requests', pageLabel: 'Notifications →' };
            }
            if (lower.includes('company') || lower.includes('profile') || lower.includes('promo') || lower.includes('video')) {
                return { page: 'company', pageLabel: 'Company Profile →' };
            }
            if (lower.includes('analytic') || lower.includes('insight') || lower.includes('quota') || lower.includes('reach')) {
                return { page: 'analytics', pageLabel: 'Analytics & Insights →' };
            }
            if (lower.includes('support') || lower.includes('ticket') || lower.includes('helpdesk') || lower.includes('sla')) {
                return { page: 'support', pageLabel: 'Dedicated Support →' };
            }
            if (lower.includes('bill') || lower.includes('invoice') || lower.includes('pay') || lower.includes('razorpay')) {
                return { page: 'billing', pageLabel: 'Payments & Invoices →', extraPages: [{ page: 'subscription', label: 'Subscription →' }] };
            }
            if (lower.includes('subscri') || lower.includes('plan') || lower.includes('pric') || lower.includes('upgrade')) {
                return { page: 'subscription', pageLabel: 'Subscription →', extraPages: [{ page: 'billing', label: 'Payments & Invoices →' }] };
            }
            if (lower.includes('overview') || lower.includes('dashboard') || lower.includes('home')) {
                return { page: 'overview', pageLabel: 'Dashboard →' };
            }
            return null;
        }

        async function submitBrandAction(act) {
            if (isLoading) return;
            const brandId = window.ewBrandPortal?.getBrandId ? window.ewBrandPortal.getBrandId() : null;
            if (!brandId) {
                submitMessage(act.prompt);
                return;
            }
            messages.push({ role: 'user', text: act.label, time: nowTime() });
            isLoading = true;
            sendBtn.disabled = true;
            inputEl.disabled = true;
            renderMessages();
            try {
                const res = await fetch(`/api/v1/brand/${brandId}/ai-assistant`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    credentials: 'same-origin',
                    body: JSON.stringify({ prompt: act.prompt, mode: act.mode || 'support' })
                });
                const data = await res.json().catch(() => ({}));
                if (!res.ok) throw new Error(data.message || 'Unable to reach Brand AI Assistant.');
                messages.push({
                    role: 'model',
                    text: data.reply || 'No response generated.',
                    time: nowTime(),
                    actionType: act.page ? 'open_brand_page' : null,
                    brandPage: act.page || null,
                    brandPageLabel: act.pageLabel || null,
                    extraPages: act.extraPages || null
                });
            } catch (err) {
                messages.push({ role: 'model', text: err.message, time: nowTime(), isError: true });
            } finally {
                isLoading = false;
                sendBtn.disabled = false;
                inputEl.disabled = false;
                renderMessages();
                inputEl.focus();
            }
        }

        function buildMessageActionEl(m) {
            if (!m.actionType) return null;
            const wrap = document.createElement('div');
            wrap.className = 'ew-ai-suggestions';

            if (m.actionType === 'services_list') {
                DASHBOARDS.forEach((d) => {
                    const btn = document.createElement('button');
                    btn.type = 'button';
                    btn.className = 'ew-ai-chip';
                    btn.textContent = d.name;
                    btn.addEventListener('click', () => handleDashboardChoice('service', d));
                    wrap.appendChild(btn);
                });
                return wrap;
            }

            if (m.actionType === 'plans_list') {
                DASHBOARDS.filter((d) => d.hasPlans).forEach((d) => {
                    const btn = document.createElement('button');
                    btn.type = 'button';
                    btn.className = 'ew-ai-chip';
                    btn.textContent = d.name;
                    btn.addEventListener('click', () => handleDashboardChoice('plan', d));
                    wrap.appendChild(btn);
                });
                return wrap;
            }

            if (m.actionType === 'signup_list') {
                DASHBOARDS.forEach((d) => {
                    const link = document.createElement('a');
                    link.className = 'ew-ai-chip';
                    link.href = d.href;
                    link.textContent = `${d.name} →`;
                    wrap.appendChild(link);
                });
                return wrap;
            }

            if (m.actionType === 'open_dashboard' && m.dashHref) {
                const link = document.createElement('a');
                link.className = 'ew-ai-chip primary';
                link.href = m.dashHref;
                link.textContent = `Open ${m.dashName} Login →`;
                wrap.appendChild(link);
                return wrap;
            }

            if (m.actionType === 'open_brand_page' && m.brandPage) {
                const btn = document.createElement('button');
                btn.type = 'button';
                btn.className = 'ew-ai-chip primary';
                btn.textContent = m.brandPageLabel || 'Open Section →';
                btn.addEventListener('click', () => {
                    if (window.ewBrandPortal?.setPage) {
                        window.ewBrandPortal.setPage(m.brandPage);
                    }
                });
                wrap.appendChild(btn);
                if (Array.isArray(m.extraPages)) {
                    m.extraPages.forEach((ep) => {
                        const eb = document.createElement('button');
                        eb.type = 'button';
                        eb.className = 'ew-ai-chip';
                        eb.textContent = ep.label;
                        eb.addEventListener('click', () => {
                            if (window.ewBrandPortal?.setPage) window.ewBrandPortal.setPage(ep.page);
                        });
                        wrap.appendChild(eb);
                    });
                }
                return wrap;
            }

            if (m.actionType === 'open_professional_view' && m.proView) {
                const btn = document.createElement('button');
                btn.type = 'button';
                btn.className = 'ew-ai-chip primary';
                btn.textContent = m.proPageLabel || 'Open Section →';
                btn.addEventListener('click', () => navigateProfessionalView(m.proView, m.proScrollTarget));
                wrap.appendChild(btn);
                if (Array.isArray(m.extraPages)) {
                    m.extraPages.forEach((ep) => {
                        const eb = document.createElement('button');
                        eb.type = 'button';
                        eb.className = 'ew-ai-chip';
                        eb.textContent = ep.label;
                        eb.addEventListener('click', () => navigateProfessionalView(ep.view, ep.scrollTarget));
                        wrap.appendChild(eb);
                    });
                }
                return wrap;
            }

            if (m.actionType === 'open_event_view' && m.eventView) {
                const btn = document.createElement('button');
                btn.type = 'button';
                btn.className = 'ew-ai-chip primary';
                btn.textContent = m.eventPageLabel || 'Open Module →';
                btn.addEventListener('click', () => navigateEventView(m.eventView));
                wrap.appendChild(btn);
                if (Array.isArray(m.extraPages)) {
                    m.extraPages.forEach((ep) => {
                        const eb = document.createElement('button');
                        eb.type = 'button';
                        eb.className = 'ew-ai-chip';
                        eb.textContent = ep.label;
                        eb.addEventListener('click', () => navigateEventView(ep.view));
                        wrap.appendChild(eb);
                    });
                }
                return wrap;
            }

            if (m.actionType === 'open_vendor_view' && m.vendorView) {
                const btn = document.createElement('button');
                btn.type = 'button';
                btn.className = 'ew-ai-chip primary';
                btn.textContent = m.vendorPageLabel || 'Open Module →';
                btn.addEventListener('click', () => navigateVendorView(m.vendorView));
                wrap.appendChild(btn);
                if (Array.isArray(m.extraPages)) {
                    m.extraPages.forEach((ep) => {
                        const eb = document.createElement('button');
                        eb.type = 'button';
                        eb.className = 'ew-ai-chip';
                        eb.textContent = ep.label;
                        eb.addEventListener('click', () => navigateVendorView(ep.view));
                        wrap.appendChild(eb);
                    });
                }
                return wrap;
            }

            if (m.actionType === 'open_investor_view' && (m.investorView || m.investorClickSelector)) {
                const btn = document.createElement('button');
                btn.type = 'button';
                btn.className = 'ew-ai-chip primary';
                btn.textContent = m.investorPageLabel || 'Open Module →';
                btn.addEventListener('click', () => navigateInvestorView(m.investorView, m.investorClickSelector));
                wrap.appendChild(btn);
                if (Array.isArray(m.extraPages)) {
                    m.extraPages.forEach((ep) => {
                        const eb = document.createElement('button');
                        eb.type = 'button';
                        eb.className = 'ew-ai-chip';
                        eb.textContent = ep.label;
                        eb.addEventListener('click', () => navigateInvestorView(ep.view, null));
                        wrap.appendChild(eb);
                    });
                }
                if (Array.isArray(m.extraButtons)) {
                    m.extraButtons.forEach((ebCfg) => {
                        const eb = document.createElement('button');
                        eb.type = 'button';
                        eb.className = 'ew-ai-chip';
                        eb.textContent = ebCfg.label;
                        eb.addEventListener('click', () => navigateInvestorView(null, ebCfg.selector));
                        wrap.appendChild(eb);
                    });
                }
                return wrap;
            }

            if (m.actionType === 'open_casting_section' && (m.castingSec || m.castingHref)) {
                const btn = document.createElement('button');
                btn.type = 'button';
                btn.className = 'ew-ai-chip primary';
                btn.textContent = m.castingPageLabel || 'Open Section →';
                btn.addEventListener('click', () => navigateCastingSection(m.castingSec, m.castingHref));
                wrap.appendChild(btn);
                if (Array.isArray(m.extraPages)) {
                    m.extraPages.forEach((ep) => {
                        const eb = document.createElement('button');
                        eb.type = 'button';
                        eb.className = 'ew-ai-chip';
                        eb.textContent = ep.label;
                        eb.addEventListener('click', () => navigateCastingSection(ep.sec, ep.href));
                        wrap.appendChild(eb);
                    });
                }
                return wrap;
            }

            if (m.actionType === 'open_users_view' && m.usersView) {
                const btn = document.createElement('button');
                btn.type = 'button';
                btn.className = 'ew-ai-chip primary';
                btn.textContent = m.usersPageLabel || 'Open Subscription →';
                btn.addEventListener('click', () => {
                    const nav = document.querySelector(`.ew-nav-item[data-view="${m.usersView}"], [data-view="${m.usersView}"]`);
                    if (nav) nav.click();
                });
                wrap.appendChild(btn);
                return wrap;
            }

            if (m.actionType === 'open_about') {
                const btn = document.createElement('button');
                btn.type = 'button';
                btn.className = 'ew-ai-chip primary';
                btn.textContent = 'Read More About Us →';
                btn.addEventListener('click', () => {
                    const aboutEl = document.getElementById('about-us');
                    if (aboutEl) {
                        aboutEl.scrollIntoView({ behavior: 'smooth' });
                    } else {
                        window.location.href = '/index.html#about-us';
                    }
                });
                wrap.appendChild(btn);
                return wrap;
            }

            if (m.actionType === 'open_plans') {
                const btn = document.createElement('button');
                btn.type = 'button';
                btn.className = 'ew-ai-chip primary';
                btn.textContent = `View ${m.dashName} Plans →`;
                btn.addEventListener('click', () => {
                    const plansSection = document.getElementById('plans');
                    const tabBtn = m.planKey ? document.querySelector(`[data-plan-jump="${m.planKey}"], #plans [data-role="${m.planKey}"]`) : null;
                    if (tabBtn) tabBtn.click();
                    if (plansSection) {
                        plansSection.scrollIntoView({ behavior: 'smooth' });
                    } else {
                        window.location.href = '/index.html#plans';
                    }
                });
                wrap.appendChild(btn);
                return wrap;
            }

            return null;
        }

        function resolveBrandTabPage(hashTarget) {
            const key = String(hashTarget || '').toLowerCase().replace(/^#tab-/, '');
            const map = {
                'promotions': 'brand-promotions',
                'brand-promotions': 'brand-promotions',
                'invoices': 'billing',
                'billing': 'billing',
                'reviews': 'reviews',
                'collaborators': 'past-collaborators',
                'past-collaborators': 'past-collaborators',
                'campaigns': 'direct-hire',
                'direct-hire': 'direct-hire',
                'contracts': 'contracts',
                'analytics': 'analytics',
                'requests': 'requests',
                'alerts': 'requests',
                'logistics': 'logistics',
                'invitations': 'invitations',
                'messages': 'messages',
                'team': 'team-seats',
                'team-seats': 'team-seats',
                'events': 'events-venues',
                'events-venues': 'events-venues',
                'company': 'company',
                'promo-videos': 'promo-videos',
                'subscription': 'subscription',
                'overview': 'overview',
                'dashboard': 'overview'
            };
            return map[key] || key;
        }

        function navigateDashboardTab(hashTarget) {
            const rawKey = String(hashTarget || '').toLowerCase().replace(/^#tab-/, '');
            if (!rawKey) return;
            if (isBrandDashboard() && window.ewBrandPortal?.setPage) {
                window.ewBrandPortal.setPage(resolveBrandTabPage(hashTarget));
                window.scrollTo({ top: 0, behavior: 'smooth' });
                return;
            }
            if (isProfessionalDashboard() || isInfluencerDashboard()) {
                navigateProfessionalView(rawKey);
                return;
            }
            if (isEventDashboard()) {
                navigateEventView(rawKey);
                return;
            }
            if (isCastingDashboard()) {
                navigateCastingSection(rawKey, null);
                return;
            }
            if (isVendorDashboard() || isServiceVendorDashboard()) {
                navigateVendorView(rawKey);
                return;
            }
            if (isInvestorDashboard()) {
                navigateInvestorView(rawKey, null);
                return;
            }
            const nav = document.querySelector(`.ew-nav-item[data-view="${rawKey}"], .nav-item[data-view="${rawKey}"], [data-view="${rawKey}"]`);
            if (nav) {
                nav.click();
                window.scrollTo({ top: 0, behavior: 'smooth' });
            }
        }

        async function loadBrandWelcomeCard(force) {
            if (isBrandDashboard()) {
                const brandId = window.ewBrandPortal?.getBrandId ? window.ewBrandPortal.getBrandId() : null;
                if (!brandId) return;
                loadStoredMessages(false);
                if (!force && brandWelcomeLoadedFor === brandId) return;
                brandWelcomeLoadedFor = brandId;
                try {
                    const res = await fetch(`/api/v1/brand/${brandId}/ai-welcome`, { credentials: 'same-origin' });
                    if (res.ok) {
                        const data = await res.json();
                        if (data.welcomeMarkdown) {
                            brandWelcomeMarkdown = data.welcomeMarkdown;
                            renderMessages();
                        }
                    }
                } catch {}
                return;
            }
            if (!isAnyDashboard) return;
            const ctxKey = window.location.pathname;
            if (!force && brandWelcomeLoadedFor === ctxKey) return;
            brandWelcomeLoadedFor = ctxKey;
            try {
                const pageCtx = encodeURIComponent(`${document.title} (${window.location.pathname})`);
                const res = await fetch(`/api/ai/welcome?pageContext=${pageCtx}`, { credentials: 'same-origin' });
                if (res.ok) {
                    const data = await res.json();
                    if (data.welcomeMarkdown) {
                        brandWelcomeMarkdown = data.welcomeMarkdown;
                        renderMessages();
                    }
                }
            } catch {}
        }

        function copyIconSvg() {
            return '<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect width="14" height="14" x="8" y="8" rx="2" ry="2"/><path d="M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2"/></svg>';
        }

        function aiBadgeHtml() {
            return `<span class="ew-ai-model-badge" aria-hidden="true"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 8V4H8"/><rect width="16" height="12" x="4" y="8" rx="2"/><path d="M2 14h2"/><path d="M20 14h2"/><path d="M15 13v2"/><path d="M9 13v2"/></svg></span>`;
        }

        function renderMessages() {
            bodyEl.innerHTML = '';
            const welcome = document.createElement('div');
            welcome.className = 'ew-ai-msg-row model';
            const welcomeHtml = (isAnyDashboard && brandWelcomeMarkdown)
                ? formatAiText(brandWelcomeMarkdown)
                : botMeta.welcome;
            welcome.innerHTML = `
                <div class="ew-ai-model-wrap">
                    ${aiBadgeHtml()}
                    <div class="ew-ai-model-col">
                        <div class="ew-ai-bubble">${welcomeHtml}</div>
                        <div class="ew-ai-msg-meta-row">
                            <span class="ew-ai-time">${nowTime()}</span>
                        </div>
                    </div>
                </div>
            `;
            bodyEl.appendChild(welcome);
            if (!isAnyDashboard) {
                bodyEl.appendChild(buildQuickActionsEl());
            }

            messages.forEach((m, idx) => {
                const row = document.createElement('div');
                const t = escapeHtml(m.time || nowTime());
                row.className = `ew-ai-msg-row ${m.role === 'user' ? 'user' : 'model'}${m.isError ? ' error' : ''}`;
                if (m.role === 'user') {
                    row.innerHTML = `
                        <div class="ew-ai-bubble">
                            <div>${escapeHtml(m.text)}</div>
                            <div class="ew-ai-user-meta">${t} ✓</div>
                        </div>
                    `;
                } else {
                    row.innerHTML = `
                        <div class="ew-ai-model-wrap">
                            ${aiBadgeHtml()}
                            <div class="ew-ai-model-col">
                                <div class="ew-ai-bubble">${formatAiText(m.text)}</div>
                                <div class="ew-ai-msg-meta-row">
                                    <span class="ew-ai-time">${t}</span>
                                    <button type="button" class="ew-ai-copy-btn" data-copy-idx="${idx}" title="Copy response" aria-label="Copy response">
                                        ${copyIconSvg()}<span>Copy</span>
                                    </button>
                                </div>
                            </div>
                        </div>
                    `;
                }
                bodyEl.appendChild(row);
                const extra = buildMessageActionEl(m);
                if (extra) bodyEl.appendChild(extra);
            });

            if (isLoading) {
                const typingRow = document.createElement('div');
                typingRow.className = 'ew-ai-msg-row model';
                typingRow.innerHTML = `
                    <div class="ew-ai-model-wrap">
                        ${aiBadgeHtml()}
                        <div class="ew-ai-typing" aria-label="Workspace Assistant is typing">
                            <span class="ew-ai-typing-dots"><span></span><span></span><span></span></span>
                            <span>Workspace Assistant is typing...</span>
                        </div>
                    </div>
                `;
                bodyEl.appendChild(typingRow);
            }
            if (typeof bodyEl.scrollTo === 'function') {
                bodyEl.scrollTo({ top: bodyEl.scrollHeight, behavior: 'smooth' });
            } else {
                bodyEl.scrollTop = bodyEl.scrollHeight;
            }
        }

        async function checkStatus() {
            try {
                const res = await fetch('/api/ai/status', { credentials: 'same-origin' });
                if (res.ok) {
                    statusState = await res.json();
                    const dot = document.getElementById('ew-ai-status-dot');
                    const txt = document.getElementById('ew-ai-status-text');
                    if (dot) dot.classList.remove('warn');
                    if (txt) {
                        txt.textContent = isAnyDashboard
                            ? 'Online \u2022 Workspace Assistant'
                            : (statusState.configured
                                ? `Online • ${statusState.model || 'Gemini'}`
                                : 'Online • Smart Assistant');
                    }
                }
            } catch {}
        }

        function matchCurrentDashboardPlanQuery(text) {
            const lower = String(text || '').toLowerCase().trim();
            const isPlanQuery = /\b(subscription|subscrib\w*|plans?|pricing|packages?|pass(?:es)?|tier|tiers)\b/i.test(lower);
            if (!isPlanQuery) return null;

            const dashPlanText = (dashName) => DASHBOARDS.find((d) => d.name === dashName)?.plans || '';

            if (isBrandDashboard()) {
                if (/\b(team|seat|company|profile|gstin|usage|current)\b/i.test(lower)) return null;
                return {
                    text: `**Brand Promotions Subscription Plans:**\n${dashPlanText('Brand Promotions')}`,
                    actionType: 'open_brand_page',
                    brandPage: 'subscription',
                    brandPageLabel: 'Go to Subscription Plan →'
                };
            }
            if (isCastingDashboard()) {
                return {
                    text: `**Casting Productions Subscription Passes:**\n${dashPlanText('Casting Productions')}`,
                    actionType: 'open_casting_section',
                    castingHref: '/passes.html',
                    castingPageLabel: 'Go to Packages & Passes →'
                };
            }
            if (isProfessionalDashboard()) {
                return {
                    text: `**Professionals Subscription Plans:**\n${dashPlanText('Professionals')}`,
                    actionType: 'open_professional_view',
                    proView: 'plans',
                    proPageLabel: 'Go to Plans & Billing →'
                };
            }
            if (isVendorDashboard()) {
                return {
                    text: `**Vendors Management Subscription Plans:**\n${dashPlanText('Vendors Management')}`,
                    actionType: 'open_vendor_view',
                    vendorView: 'subscription',
                    vendorPageLabel: 'Go to Subscription →'
                };
            }
            if (isEventDashboard()) {
                return {
                    text: `**Event Management Subscription Plans:**\n${dashPlanText('Event Management')}`,
                    actionType: 'open_event_view',
                    eventView: 'subscription',
                    eventPageLabel: 'Go to Subscription →'
                };
            }
            if (isInvestorDashboard()) {
                return {
                    text: `**Investors Subscription Plans:**\n${dashPlanText('Investors')}`,
                    actionType: 'open_investor_view',
                    investorClickSelector: '#side-upgrade-btn',
                    investorPageLabel: 'Go to Upgrade / Plans →'
                };
            }
            if (isUsersDashboard()) {
                return {
                    text: `**Users Subscription Plans:**\n${dashPlanText('Users')}`,
                    actionType: 'open_users_view',
                    usersView: 'subscription',
                    usersPageLabel: 'Go to My Subscription →'
                };
            }
            return null;
        }

        async function submitMessage(rawText) {
            if (isLoading) return;
            const text = String(rawText ?? inputEl.value ?? '').trim();
            if (!text) return;

            const lower = text.toLowerCase();
            if (lower === 'services' || lower === 'service') {
                inputEl.value = '';
                handleQuickCategory('services');
                return;
            }
            const dashPlanReply = matchCurrentDashboardPlanQuery(text);
            if (dashPlanReply) {
                inputEl.value = '';
                inputEl.style.height = 'auto';
                messages.push({ role: 'user', text, time: nowTime() });
                messages.push({ ...dashPlanReply, time: nowTime() });
                saveMessages();
                renderMessages();
                inputEl.focus();
                return;
            }
            if (isProfessionalDashboard() && /\b(brand contract|contracts?|agreement|expir|sign)\b/i.test(lower)) {
                inputEl.value = '';
                inputEl.style.height = 'auto';
                messages.push({ role: 'user', text, time: nowTime() });
                try {
                    const res = await fetch('/api/professional/brand-contracts', { credentials: 'same-origin' });
                    const list = res.ok ? await res.json() : [];
                    const summary = Array.isArray(list) && list.length
                        ? list.slice(0, 6).map((c) => `• **${c.title}** (${c.brandName}) — Status: \`${c.status}\`, Deliverables: ${c.deliverables || 'N/A'}, Ends: ${c.endDate || 'TBD'}`).join('\n')
                        : 'You have no Brand contracts assigned yet.';
                    messages.push({
                        role: 'model',
                        text: `**Your Brand Contracts:**\n${summary}`,
                        time: nowTime(),
                        actionType: 'open_professional_view',
                        proView: 'brand-contracts',
                        proPageLabel: 'Open Brand Contracts →'
                    });
                } catch {
                    messages.push({
                        role: 'model',
                        text: 'Open **Brand Contracts** to view your assigned contracts, deliverables, and e-signature status.',
                        time: nowTime(),
                        actionType: 'open_professional_view',
                        proView: 'brand-contracts',
                        proPageLabel: 'Open Brand Contracts →'
                    });
                }
                saveMessages();
                renderMessages();
                inputEl.focus();
                return;
            }
            if (lower === 'plans' || lower === 'plan') {
                inputEl.value = '';
                handleQuickCategory('plans');
                return;
            }
            if (lower === 'about' || lower === 'about us') {
                inputEl.value = '';
                handleQuickCategory('about');
                return;
            }
            if (lower === 'sign up' || lower === 'signup') {
                inputEl.value = '';
                handleQuickCategory('signup');
                return;
            }

            const matchedProAction = isProfessionalDashboard() ? matchProfessionalAction(text) : null;
            if (matchedProAction && !isLoading) {
                inputEl.value = '';
                inputEl.style.height = 'auto';
                messages.push({ role: 'user', text, time: nowTime() });
                messages.push({
                    role: 'model',
                    text: matchedProAction.reply,
                    time: nowTime(),
                    actionType: matchedProAction.view ? 'open_professional_view' : null,
                    proView: matchedProAction.view || null,
                    proScrollTarget: matchedProAction.scrollTarget || null,
                    proPageLabel: matchedProAction.pageLabel || null,
                    extraPages: matchedProAction.extraPages || null
                });
                saveMessages();
                renderMessages();
                inputEl.focus();
                return;
            }

            const matchedEventAction = isEventDashboard() ? matchEventAction(text) : null;
            if (matchedEventAction && !isLoading) {
                inputEl.value = '';
                inputEl.style.height = 'auto';
                messages.push({ role: 'user', text, time: nowTime() });
                messages.push({
                    role: 'model',
                    text: matchedEventAction.reply,
                    time: nowTime(),
                    actionType: matchedEventAction.view ? 'open_event_view' : null,
                    eventView: matchedEventAction.view || null,
                    eventPageLabel: matchedEventAction.pageLabel || null,
                    extraPages: matchedEventAction.extraPages || null
                });
                saveMessages();
                renderMessages();
                inputEl.focus();
                return;
            }

            const matchedVendorAction = isVendorDashboard() ? matchVendorAction(text) : null;
            if (matchedVendorAction && !isLoading) {
                inputEl.value = '';
                inputEl.style.height = 'auto';
                messages.push({ role: 'user', text, time: nowTime() });
                messages.push({
                    role: 'model',
                    text: matchedVendorAction.reply,
                    time: nowTime(),
                    actionType: matchedVendorAction.view ? 'open_vendor_view' : null,
                    vendorView: matchedVendorAction.view || null,
                    vendorPageLabel: matchedVendorAction.pageLabel || null,
                    extraPages: matchedVendorAction.extraPages || null
                });
                saveMessages();
                renderMessages();
                inputEl.focus();
                return;
            }

            const matchedInvestorAction = isInvestorDashboard() ? matchInvestorAction(text) : null;
            if (matchedInvestorAction && !isLoading) {
                inputEl.value = '';
                inputEl.style.height = 'auto';
                messages.push({ role: 'user', text, time: nowTime() });
                messages.push({
                    role: 'model',
                    text: matchedInvestorAction.reply,
                    time: nowTime(),
                    actionType: (matchedInvestorAction.view || matchedInvestorAction.clickSelector) ? 'open_investor_view' : null,
                    investorView: matchedInvestorAction.view || null,
                    investorClickSelector: matchedInvestorAction.clickSelector || null,
                    investorPageLabel: matchedInvestorAction.pageLabel || null,
                    extraPages: matchedInvestorAction.extraPages || null,
                    extraButtons: matchedInvestorAction.extraButtons || null
                });
                saveMessages();
                renderMessages();
                inputEl.focus();
                return;
            }

            const matchedCastingAction = isCastingDashboard() ? matchCastingAction(text) : null;
            if (matchedCastingAction && !isLoading) {
                inputEl.value = '';
                inputEl.style.height = 'auto';
                messages.push({ role: 'user', text, time: nowTime() });
                messages.push({
                    role: 'model',
                    text: matchedCastingAction.reply,
                    time: nowTime(),
                    actionType: (matchedCastingAction.sec || matchedCastingAction.href) ? 'open_casting_section' : null,
                    castingSec: matchedCastingAction.sec || null,
                    castingHref: matchedCastingAction.href || null,
                    castingPageLabel: matchedCastingAction.pageLabel || null,
                    extraPages: matchedCastingAction.extraPages || null
                });
                saveMessages();
                renderMessages();
                inputEl.focus();
                return;
            }

            const historyPayload = messages
                .filter((m) => !m.isError)
                .slice(-12)
                .map((m) => ({ role: m.role === 'user' ? 'user' : 'model', text: m.text }));

            messages.push({ role: 'user', text, time: nowTime() });
            inputEl.value = '';
            inputEl.style.height = 'auto';
            isLoading = true;
            sendBtn.disabled = true;
            inputEl.disabled = true;
            saveMessages();
            renderMessages();

            try {
                const brandId = isBrandDashboard() && window.ewBrandPortal?.getBrandId ? window.ewBrandPortal.getBrandId() : null;
                if (brandId) {
                    const lowerText = text.toLowerCase();
                    const mode = (lowerText.includes('copy') || lowerText.includes('tagline') || lowerText.includes('bio') || lowerText.includes('brief') || lowerText.includes('idea') || lowerText.includes('insight') || lowerText.includes('metric') || lowerText.includes('summary')) ? 'brandboard' : 'support';
                    const res = await fetch(`/api/v1/brand/${brandId}/ai-assistant`, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        credentials: 'same-origin',
                        body: JSON.stringify({ prompt: text, mode })
                    });
                    const data = await res.json().catch(() => ({}));
                    if (!res.ok) throw new Error(data.message || 'Unable to reach Brand AI Assistant.');
                    const matchedBrandPage = matchBrandPageAction(text);
                    messages.push({
                        role: 'model',
                        text: data.reply || 'No response received.',
                        time: nowTime(),
                        actionType: matchedBrandPage ? 'open_brand_page' : null,
                        brandPage: matchedBrandPage ? matchedBrandPage.page : null,
                        brandPageLabel: matchedBrandPage ? matchedBrandPage.pageLabel : null,
                        extraPages: matchedBrandPage ? (matchedBrandPage.extraPages || null) : null
                    });
                } else {
                    const res = await fetch('/api/ai/chat', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        credentials: 'same-origin',
                        body: JSON.stringify({
                            message: text,
                            history: historyPayload,
                            pageContext: `${document.title} (${window.location.pathname})`
                        })
                    });
                    const data = await res.json().catch(() => ({}));
                    if (!res.ok) {
                        const errMsg = res.status === 429
                            ? (data.message || 'API rate limit reached. Please wait a moment and try again.')
                            : (data.message || 'Unable to get an AI response right now.');
                        messages.push({ role: 'model', text: errMsg, time: nowTime(), isError: true });
                    } else {
                        messages.push({ role: 'model', text: data.reply || 'No response received.', time: nowTime() });
                    }
                }
            } catch {
                messages.push({
                    role: 'model',
                    text: 'Network error while contacting the AI service. Please check your connection and try again.',
                    time: nowTime(),
                    isError: true
                });
            } finally {
                isLoading = false;
                sendBtn.disabled = false;
                inputEl.disabled = false;
                saveMessages();
                renderMessages();
                inputEl.focus();
            }
        }

        const FAB_POS_KEY = 'ew_ai_fab_pos_v1';
        let fabDragged = false;

        function clampPos(el, left, top) {
            const margin = 8;
            const maxLeft = Math.max(margin, window.innerWidth - el.offsetWidth - margin);
            const maxTop = Math.max(margin, window.innerHeight - el.offsetHeight - margin);
            return {
                left: Math.min(Math.max(margin, left), maxLeft),
                top: Math.min(Math.max(margin, top), maxTop)
            };
        }

        function applyElementPosition(el, left, top) {
            const pos = clampPos(el, left, top);
            el.style.left = `${pos.left}px`;
            el.style.top = `${pos.top}px`;
            el.style.right = 'auto';
            el.style.bottom = 'auto';
            return pos;
        }

        function restoreFabPosition() {
            try {
                const raw = localStorage.getItem(FAB_POS_KEY);
                if (!raw) return;
                const saved = JSON.parse(raw);
                if (typeof saved?.left === 'number' && typeof saved?.top === 'number') {
                    applyElementPosition(fab, saved.left, saved.top);
                }
            } catch {}
        }

        function positionPanelNearFab() {
            if (panel.dataset.userMoved === '1') {
                const rect = panel.getBoundingClientRect();
                applyElementPosition(panel, rect.left, rect.top);
                return;
            }
            const fabRect = fab.getBoundingClientRect();
            const panelW = panel.offsetWidth || 410;
            const panelH = panel.offsetHeight || 560;
            let left = fabRect.right - panelW;
            if (left < 8) left = fabRect.left;
            let top = fabRect.top - panelH - 12;
            if (top < 8) top = fabRect.bottom + 12;
            applyElementPosition(panel, left, top);
        }

        function makeDraggable(targetEl, handleEl, { onDragEnd, ignoreSelector } = {}) {
            let dragging = false;
            let startX = 0, startY = 0, origLeft = 0, origTop = 0, moved = false;

            handleEl.addEventListener('pointerdown', (e) => {
                if (e.button !== 0 && e.pointerType === 'mouse') return;
                if (ignoreSelector && e.target.closest(ignoreSelector)) return;
                const rect = targetEl.getBoundingClientRect();
                dragging = true;
                moved = false;
                startX = e.clientX;
                startY = e.clientY;
                origLeft = rect.left;
                origTop = rect.top;
                handleEl.classList.add('ew-ai-dragging');
                handleEl.setPointerCapture?.(e.pointerId);
            });

            handleEl.addEventListener('pointermove', (e) => {
                if (!dragging) return;
                const dx = e.clientX - startX;
                const dy = e.clientY - startY;
                if (!moved && Math.hypot(dx, dy) < 5) return;
                moved = true;
                applyElementPosition(targetEl, origLeft + dx, origTop + dy);
            });

            const finish = (e) => {
                if (!dragging) return;
                dragging = false;
                handleEl.classList.remove('ew-ai-dragging');
                handleEl.releasePointerCapture?.(e.pointerId);
                if (moved && onDragEnd) onDragEnd(targetEl.getBoundingClientRect());
            };
            handleEl.addEventListener('pointerup', finish);
            handleEl.addEventListener('pointercancel', finish);
        }

        restoreFabPosition();
        makeDraggable(fab, fab, {
            onDragEnd: (rect) => {
                fabDragged = true;
                try { localStorage.setItem(FAB_POS_KEY, JSON.stringify({ left: rect.left, top: rect.top })); } catch {}
                if (isOpen && panel.dataset.userMoved !== '1') positionPanelNearFab();
            }
        });
        const headerEl = panel.querySelector('.ew-ai-header');
        if (headerEl) {
            makeDraggable(panel, headerEl, {
                ignoreSelector: 'button, a, input, textarea',
                onDragEnd: () => { panel.dataset.userMoved = '1'; }
            });
        }
        window.addEventListener('resize', () => {
            if (fab.style.left) {
                const r = fab.getBoundingClientRect();
                applyElementPosition(fab, r.left, r.top);
            }
            if (isOpen) {
                const pr = panel.getBoundingClientRect();
                applyElementPosition(panel, pr.left, pr.top);
            }
        });

        function setOpen(next) {
            isOpen = next;
            panel.classList.toggle('open', isOpen);
            if (isOpen) {
                loadStoredMessages(false);
                positionPanelNearFab();
                checkStatus();
                loadBrandWelcomeCard(false);
                renderMessages();
                setTimeout(() => inputEl.focus(), 120);
            }
        }

        fab.addEventListener('click', () => {
            if (fabDragged) {
                fabDragged = false;
                return;
            }
            setOpen(!isOpen);
        });
        document.getElementById('ew-ai-close-btn').addEventListener('click', () => setOpen(false));
        document.getElementById('ew-ai-clear-btn').addEventListener('click', () => {
            if (isLoading) return;
            messages = [];
            clearStoredMessages();
            renderMessages();
        });
        document.getElementById('ew-ai-new-btn').addEventListener('click', () => {
            if (isLoading) return;
            messages = [];
            saveMessages();
            loadBrandWelcomeCard(true);
            renderMessages();
            inputEl.focus();
        });

        bodyEl.addEventListener('click', async (e) => {
            const tabBtn = e.target.closest('.ew-ai-inline-action');
            if (tabBtn) {
                const target = tabBtn.getAttribute('data-tab-target');
                navigateDashboardTab(target);
                return;
            }
            const copyBtn = e.target.closest('.ew-ai-copy-btn');
            if (copyBtn) {
                const idx = Number(copyBtn.getAttribute('data-copy-idx'));
                const msg = messages[idx];
                if (!msg || !msg.text) return;
                const cleanText = String(msg.text).replace(/\[([^\]]+)\]\(#tab-[a-z0-9-]+\)/gi, '$1').trim();
                try {
                    if (navigator.clipboard && navigator.clipboard.writeText) {
                        await navigator.clipboard.writeText(cleanText);
                    } else {
                        const ta = document.createElement('textarea');
                        ta.value = cleanText;
                        ta.style.position = 'fixed';
                        ta.style.opacity = '0';
                        document.body.appendChild(ta);
                        ta.select();
                        document.execCommand('copy');
                        ta.remove();
                    }
                    copyBtn.classList.add('copied');
                    const span = copyBtn.querySelector('span');
                    if (span) span.textContent = 'Copied!';
                    setTimeout(() => {
                        copyBtn.classList.remove('copied');
                        if (span) span.textContent = 'Copy';
                    }, 1600);
                } catch {}
            }
        });

        inputEl.addEventListener('keydown', (e) => {
            if (e.key === 'Enter' && !e.shiftKey) {
                e.preventDefault();
                submitMessage();
            }
        });
        inputEl.addEventListener('input', () => {
            inputEl.style.height = 'auto';
            inputEl.style.height = `${Math.min(inputEl.scrollHeight, 110)}px`;
        });
        formEl.addEventListener('submit', (e) => {
            e.preventDefault();
            submitMessage();
        });
        const quickBar = document.getElementById('ew-ai-quick-bar');
        if (quickBar) {
            quickBar.addEventListener('click', (e) => {
                const chip = e.target.closest('.ew-ai-quick-chip');
                if (!chip || isLoading) return;
                const p = chip.getAttribute('data-prompt');
                if (p) submitMessage(p);
            });
        }

        ensureLucide(() => refreshIcons(document));
        renderMessages();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', buildUI);
    } else {
        buildUI();
    }
})();
