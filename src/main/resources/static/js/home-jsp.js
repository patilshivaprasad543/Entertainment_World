(function () {
    'use strict';

    var HERO_SLIDES = [
        {
            eyebrow: 'ENTERTAINMENT PROFESSIONALS',
            title: 'Actors, Models, Singers & Musicians',
            desc: 'Build a verified portfolio, showcase showreels, apply to casting calls, and connect directly with production houses and brand campaigns.',
            primaryHref: '/unified-login.html?type=pro',
            secondaryHref: '#categories'
        },
        {
            eyebrow: 'EVENTS, VENUES & VENDORS',
            title: 'Event Organizers, Venues & Entertainment Vendors',
            desc: 'Organize live concerts, premieres, and corporate shows while booking verified banquet halls, sound rigs, lighting, and production vendors.',
            primaryHref: '/vendors-login.html',
            secondaryHref: '/events-login'
        },
        {
            eyebrow: 'CASTING & FILM PRODUCTION',
            title: 'Film Production, Directors, Cinematographers & Camera Crew',
            desc: 'Publish casting calls, shortlist verified talent, book studio floors, and coordinate technical crews from pre-production to wrap.',
            primaryHref: '/login.html',
            secondaryHref: '#roles'
        },
        {
            eyebrow: 'BRANDS & CREATOR ECONOMY',
            title: 'Brand Promotions, Influencers & Creative Professionals',
            desc: 'Launch sponsored campaigns, discover creators, manage deliverables, and scale brand collaborations across cinema and digital media.',
            primaryHref: '/brands-login.html',
            secondaryHref: '/unified-login.html?type=pro'
        }
    ];

    var WORKSPACE_DASHBOARDS = [
        { title: 'Admin', pill: 'GOVERNANCE', description: 'Verify submitted documents, approve accounts, and oversee all 9 portals.', cta: 'Admin Login', href: '/admin-login.html', image: '/images/tour/tour-step1.jpg', logo: '/images/studio-galaxy-stage.jpg', iconBg: 'bg-rose-50 text-rose-600' },
        { title: 'Professionals', pill: 'TALENT \u2022 CREATORS', description: 'Build your digital portfolio, apply to auditions, and pitch directly to Brand campaigns.', cta: 'Professional Login', href: '/unified-login.html', image: '/images/home/hero-actors.jpg', logo: '/images/talent-actor.jpg', iconBg: 'bg-red-50 text-red-600' },
        { title: 'Vendors Management', pill: 'VENUES & EQUIPMENT', description: 'List shooting studios, lighting, sound, and gear, and pitch to Brand & Event shoots.', cta: 'Vendors Login', href: '/vendors-login.html', image: '/images/home/hero-venues.jpg', logo: '/images/vendor-slide-1.jpg', iconBg: 'bg-amber-50 text-amber-600' },
        { title: 'Event Management', pill: 'SHOWS & PREMIERES', description: 'Organize live shows, concerts & award nights, book talent, and pitch brand sponsorships.', cta: 'Event Management Login', href: '/events-login', image: '/images/home/hero-concert.jpg', logo: '/images/home/hero-awards.jpg', iconBg: 'bg-sky-50 text-sky-600' },
        { title: 'Casting Productions', pill: 'STUDIOS & CASTING', description: 'Publish casting calls, showcase reels, respond to Production House Face Requests, and shortlist verified talent.', cta: 'Casting Studio Login', href: '/login.html', image: '/images/home/hero-filmset.jpg', logo: '/images/home/hero-direction-set.jpg', iconBg: 'bg-purple-50 text-purple-600' },
        { title: 'Production Houses', pill: 'FILMS & FUNDRAISING', description: 'Send Face Requests to verified Casting Companies, select shortlisted actors, and raise film capital from investors.', cta: 'Production House Login', href: '/production-house-login.html', image: '/images/home/hero-direction-set.jpg', logo: '/images/studio-galaxy-stage.jpg', iconBg: 'bg-emerald-50 text-emerald-600' },
        { title: 'Brand Promotions', pill: 'ADS & SPONSORSHIPS', description: 'Post ad & photoshoot campaigns and review incoming pitches in your Applicant Inbox.', cta: 'Brand Login', href: '/brands-login.html', image: '/images/home/hero-brands.jpg', logo: '/images/home/brand-woman-yellow-megaphone.png', iconBg: 'bg-emerald-50 text-emerald-600' },
        { title: 'Users', pill: 'STREAMING & PASSES', description: 'Stream movies & trailers, book live event passes, and follow your favourite stars & brands.', cta: 'Users Login', href: '/users-login.html', image: '/images/home/hero-awards.jpg', logo: '/images/cinema-hall-bg.jpg', iconBg: 'bg-violet-50 text-violet-600' },
        { title: 'Investors', pill: 'EQUITY & DEAL ROOMS', description: 'Discover funding-open film slates, review studio pitches, and manage active Deal Rooms.', cta: 'Investor Login', href: '/investor-login.html', image: '/images/tour/tour-step4.jpg', logo: '/images/avatars/producer-male-1.jpg', iconBg: 'bg-teal-50 text-teal-600' }
    ];

    // 1. Navbar dropdown & mobile menu
    (function initNavbar() {
        var catWrap = document.getElementById('jsp-cat-dropdown');
        var catBtn = document.getElementById('jsp-cat-btn');
        var catMenu = document.getElementById('jsp-cat-menu');
        var catChevron = document.getElementById('jsp-cat-chevron');
        if (catWrap && catBtn && catMenu) {
            catBtn.addEventListener('click', function () {
                var open = catMenu.classList.toggle('hidden');
                catBtn.setAttribute('aria-expanded', String(!open));
                if (catChevron) catChevron.classList.toggle('rotate-180', !open);
            });
            document.addEventListener('mousedown', function (e) {
                if (!catWrap.contains(e.target)) {
                    catMenu.classList.add('hidden');
                    catBtn.setAttribute('aria-expanded', 'false');
                    if (catChevron) catChevron.classList.remove('rotate-180');
                }
            });
        }
        var mobBtn = document.getElementById('jsp-mobile-menu-btn');
        var mobMenu = document.getElementById('jsp-mobile-menu');
        if (mobBtn && mobMenu) {
            mobBtn.addEventListener('click', function () {
                mobMenu.classList.toggle('hidden');
            });
        }
    })();

    // 2. Hero Slider
    (function initHero() {
        var hero = document.getElementById('jsp-hero-slider');
        var imgs = document.querySelectorAll('.jsp-hero-img');
        var dotsWrap = document.getElementById('jsp-hero-dots');
        if (!hero || !imgs.length) return;

        var active = 0;
        var paused = false;

        var dots = HERO_SLIDES.map(function (s, idx) {
            var b = document.createElement('button');
            b.type = 'button';
            b.setAttribute('aria-label', 'Go to slide ' + (idx + 1));
            b.className = 'h-2.5 rounded-full transition-all cursor-pointer';
            b.addEventListener('click', function () { active = idx; render(); });
            if (dotsWrap) dotsWrap.appendChild(b);
            return b;
        });

        function render() {
            var slide = HERO_SLIDES[active];
            document.getElementById('jsp-hero-eyebrow').textContent = '\u2605 ' + slide.eyebrow;
            document.getElementById('jsp-hero-title').textContent = slide.title;
            document.getElementById('jsp-hero-desc').textContent = slide.desc;
            document.getElementById('jsp-hero-primary').href = slide.primaryHref;
            document.getElementById('jsp-hero-secondary').href = slide.secondaryHref;

            imgs.forEach(function (im, i) {
                if (i === active) {
                    im.classList.remove('pointer-events-none', '-translate-x-8', 'scale-95', 'opacity-0');
                    im.classList.add('translate-x-0', 'scale-100', 'opacity-100');
                } else {
                    im.classList.add('pointer-events-none', '-translate-x-8', 'scale-95', 'opacity-0');
                    im.classList.remove('translate-x-0', 'scale-100', 'opacity-100');
                }
            });
            dots.forEach(function (d, i) {
                d.className = 'h-2.5 rounded-full transition-all cursor-pointer ' + (i === active ? 'w-7 bg-[#DC2626]' : 'w-2.5 bg-white/85 hover:bg-white');
            });
        }

        document.getElementById('jsp-hero-prev')?.addEventListener('click', function () {
            active = (active - 1 + HERO_SLIDES.length) % HERO_SLIDES.length;
            render();
        });
        document.getElementById('jsp-hero-next')?.addEventListener('click', function () {
            active = (active + 1) % HERO_SLIDES.length;
            render();
        });
        hero.addEventListener('mouseenter', function () { paused = true; });
        hero.addEventListener('mouseleave', function () { paused = false; });

        render();
        window.setInterval(function () {
            if (!paused) {
                active = (active + 1) % HERO_SLIDES.length;
                render();
            }
        }, 4800);
    })();

    // 3. Workspace Dashboards 3D Deck
    (function initDeck() {
        var wrap = document.getElementById('jsp-deck-wrap');
        var stage = document.getElementById('jsp-deck-stage');
        var dotsWrap = document.getElementById('jsp-deck-dots');
        if (!wrap || !stage) return;

        var cards = WORKSPACE_DASHBOARDS.filter(function (c) { return c.title !== 'Admin'; });
        var total = cards.length;
        var activeIndex = 1;
        var paused = false;
        var lastHoverAt = 0;

        function getCircularOffset(index, activeIdx) {
            var diff = (index - activeIdx + total) % total;
            if (diff > Math.floor(total / 2)) diff -= total;
            return diff;
        }

        function getCardStyle(offset) {
            var abs = Math.abs(offset);
            var dir = offset < 0 ? -1 : 1;
            if (offset === 0) return { transform: 'translate3d(-50%, -50%, 0px) rotateY(0deg) rotateZ(0deg) scale(1)', zIndex: 40, opacity: 1 };
            if (abs === 1) return { transform: 'translate3d(calc(-50% + ' + (dir * 315) + 'px), calc(-50% + 10px), -130px) rotateY(' + (-dir * 18) + 'deg) rotateZ(' + (dir * 1.6) + 'deg) scale(0.86)', zIndex: 30, opacity: 0.94 };
            if (abs === 2) return { transform: 'translate3d(calc(-50% + ' + (dir * 535) + 'px), calc(-50% + 18px), -250px) rotateY(' + (-dir * 26) + 'deg) rotateZ(' + (dir * 3) + 'deg) scale(0.73)', zIndex: 20, opacity: 0.78 };
            return { transform: 'translate3d(calc(-50% + ' + (dir * 675) + 'px), calc(-50% + 26px), -360px) rotateY(' + (-dir * 32) + 'deg) rotateZ(' + (dir * 4.5) + 'deg) scale(0.61)', zIndex: 10, opacity: 0.48 };
        }

        var cardEls = cards.map(function (card, index) {
            var a = document.createElement('a');
            a.href = card.href;
            a.style.transition = 'transform 700ms cubic-bezier(0.22, 1, 0.36, 1), opacity 600ms ease, box-shadow 500ms ease';
            a.innerHTML =
                '<div class="h-48 overflow-hidden bg-slate-900 sm:h-60">' +
                    '<img src="' + card.image + '" alt="' + card.title + ' Dashboard" loading="lazy" class="h-full w-full object-cover object-[center_20%] transition-transform duration-500 group-hover:scale-105" />' +
                '</div>' +
                '<div class="relative flex flex-1 flex-col px-5 pb-5 pt-3 sm:px-6 sm:pb-6">' +
                    '<div class="-mt-9 mb-3 flex items-end justify-between gap-2">' +
                        '<span class="h-12 w-12 shrink-0 overflow-hidden rounded-2xl border-2 border-white shadow-md ' + card.iconBg + '"><img src="' + card.logo + '" alt="" loading="lazy" class="h-full w-full object-cover object-[center_22%]" /></span>' +
                        '<span class="truncate rounded-full border border-slate-200 bg-white/95 px-3 py-1 text-[10px] font-bold tracking-wider text-slate-700 shadow-sm">' + card.pill + '</span>' +
                    '</div>' +
                    '<h3 class="mb-1.5 text-xl font-extrabold text-[#0B132B]">' + card.title + '</h3>' +
                    '<p class="mb-4 flex-1 text-xs leading-relaxed text-slate-600 sm:text-sm">' + card.description + '</p>' +
                    '<span class="text-sm font-bold text-[#E11D48] group-hover:underline">' + card.cta + ' &rarr;</span>' +
                '</div>';

            a.addEventListener('mouseenter', function () {
                if (index === activeIndex) return;
                var now = Date.now();
                if (now - lastHoverAt < 480) return;
                lastHoverAt = now;
                activeIndex = index;
                render();
            });
            a.addEventListener('click', function (e) {
                if (getCircularOffset(index, activeIndex) !== 0) {
                    e.preventDefault();
                    activeIndex = index;
                    render();
                }
            });
            stage.appendChild(a);
            return a;
        });

        var dots = cards.map(function (c, idx) {
            var b = document.createElement('button');
            b.type = 'button';
            b.setAttribute('aria-label', 'Show ' + c.title + ' dashboard');
            b.addEventListener('click', function () { activeIndex = idx; render(); });
            if (dotsWrap) dotsWrap.appendChild(b);
            return b;
        });

        function render() {
            cardEls.forEach(function (el, index) {
                var off = getCircularOffset(index, activeIndex);
                var isFront = off === 0;
                var st = getCardStyle(off);
                el.style.transform = st.transform;
                el.style.zIndex = st.zIndex;
                el.style.opacity = st.opacity;
                el.className = 'group absolute left-1/2 top-1/2 flex w-[320px] flex-col overflow-hidden rounded-[24px] bg-white sm:w-[430px] ' +
                    (isFront ? 'border border-rose-300/80 shadow-[0_28px_65px_rgba(225,29,72,0.24),0_0_30px_rgba(236,72,153,0.22)]' : 'border border-slate-200/90 shadow-[0_18px_38px_rgba(15,23,42,0.12)]');
            });
            dots.forEach(function (d, idx) {
                d.className = 'h-2.5 rounded-full transition-all cursor-pointer ' + (idx === activeIndex ? 'w-7 bg-[#E11D48] shadow-sm shadow-rose-500/40' : 'w-2.5 bg-slate-300 hover:bg-slate-400');
            });
        }

        document.getElementById('jsp-deck-prev')?.addEventListener('click', function () { activeIndex = (activeIndex - 1 + total) % total; render(); });
        document.getElementById('jsp-deck-next')?.addEventListener('click', function () { activeIndex = (activeIndex + 1) % total; render(); });
        wrap.addEventListener('mouseenter', function () { paused = true; });
        wrap.addEventListener('mouseleave', function () { paused = false; });

        render();
        window.setInterval(function () {
            if (!paused) { activeIndex = (activeIndex + 1) % total; render(); }
        }, 3200);
    })();

    // 4. Scroll Reveal for Guitar & Role Rows
    (function initScrollReveal() {
        var guitar = document.getElementById('jsp-how-guitar-wrap');
        var howSec = document.getElementById('how-it-works');
        var roleRows = document.querySelectorAll('.jsp-role-row');

        function update() {
            var vh = window.innerHeight || 800;
            if (howSec && guitar) {
                var rect = howSec.getBoundingClientRect();
                var raw = (vh * 1.05 - rect.top) / (vh * 0.95);
                var clamped = Math.min(1, Math.max(0, raw));
                var eased = 1 - Math.pow(1 - clamped, 3);
                guitar.style.transform = 'translate3d(' + Math.round((1 - eased) * -460) + 'px, 0, 0)';
                guitar.style.opacity = String(Math.min(1, 0.15 + eased * 0.85));
            }
            roleRows.forEach(function (row) {
                var media = row.querySelector('.jsp-role-media');
                if (!media) return;
                var dir = Number(row.getAttribute('data-dir') || -1);
                var rect = row.getBoundingClientRect();
                var raw = (vh * 1.02 - rect.top) / (vh * 0.85);
                var clamped = Math.min(1, Math.max(0, raw));
                var eased = 1 - Math.pow(1 - clamped, 3);
                media.style.transform = 'translate3d(' + Math.round((1 - eased) * 380 * dir) + 'px, 0, 0)';
                media.style.opacity = String(Math.min(1, 0.15 + eased * 0.85));
            });
        }
        update();
        window.addEventListener('scroll', update, { passive: true });
        window.addEventListener('resize', update, { passive: true });
    })();

    // 5. Stats Count-Up & Testimonials Carousel
    (function initStatsAndTestimonials() {
        var statsSec = document.getElementById('stats');
        var nums = document.querySelectorAll('.jsp-stat-num');
        if (statsSec && nums.length) {
            var animated = false;
            var run = function () {
                if (animated) return;
                animated = true;
                var start = performance.now();
                function step(now) {
                    var p = Math.min(1, (now - start) / 1000);
                    var eased = 1 - Math.pow(1 - p, 3);
                    nums.forEach(function (el) {
                        var target = Number(el.getAttribute('data-target') || 0);
                        var suffix = el.getAttribute('data-suffix') || '';
                        el.textContent = Math.round(target * eased).toLocaleString('en-IN') + suffix;
                    });
                    if (p < 1) requestAnimationFrame(step);
                }
                requestAnimationFrame(step);
            };
            if ('IntersectionObserver' in window) {
                var io = new IntersectionObserver(function (entries) {
                    if (entries[0] && entries[0].isIntersecting) { run(); io.disconnect(); }
                }, { threshold: 0.25 });
                io.observe(statsSec);
            } else {
                run();
            }
        }

        var track = document.getElementById('jsp-testi-track');
        var dotsWrap = document.getElementById('jsp-testi-dots');
        if (track) {
            var tIdx = 0;
            var total = track.children.length;
            var tDots = [];
            for (var i = 0; i < total; i++) {
                (function (idx) {
                    var b = document.createElement('button');
                    b.type = 'button';
                    b.setAttribute('aria-label', 'Testimonial ' + (idx + 1));
                    b.addEventListener('click', function () { tIdx = idx; renderT(); });
                    if (dotsWrap) dotsWrap.appendChild(b);
                    tDots.push(b);
                })(i);
            }
            function renderT() {
                track.style.transform = 'translateX(-' + (tIdx * 100) + '%)';
                tDots.forEach(function (d, i) {
                    d.className = 'h-2.5 rounded-full transition-all cursor-pointer ' + (i === tIdx ? 'w-6 bg-[#5B21B6]' : 'w-2.5 bg-slate-300');
                });
            }
            document.getElementById('jsp-testi-prev')?.addEventListener('click', function () { tIdx = (tIdx - 1 + total) % total; renderT(); });
            document.getElementById('jsp-testi-next')?.addEventListener('click', function () { tIdx = (tIdx + 1) % total; renderT(); });
            renderT();
        }
    })();

    // 6. Portal Modal & Contact Modal
    (function initModals() {
        var portalModal = document.getElementById('jsp-portal-modal');
        var portalTitle = document.getElementById('jsp-portal-modal-title');
        var portalGrid = document.getElementById('jsp-portal-modal-grid');
        if (portalModal && portalGrid) {
            portalGrid.innerHTML = WORKSPACE_DASHBOARDS.map(function (p) {
                return '<a href="' + p.href + '" class="flex items-center justify-between rounded-xl border border-slate-200 bg-slate-50 p-3.5 transition hover:-translate-y-0.5 hover:border-[#5B21B6]">' +
                    '<div><strong class="block text-sm font-bold text-[#0B132B]">' + p.title + '</strong><span class="text-[11px] text-slate-500">' + p.pill + '</span></div>' +
                    '<span class="text-sm font-bold text-[#5B21B6]">&rarr;</span></a>';
            }).join('');

            document.querySelectorAll('[data-open-portal]').forEach(function (btn) {
                btn.addEventListener('click', function () {
                    var mode = btn.getAttribute('data-open-portal');
                    if (portalTitle) portalTitle.textContent = mode === 'register' ? 'Join Entertainment World' : 'Sign In to Your Portal';
                    portalModal.classList.remove('hidden');
                });
            });
            document.getElementById('jsp-portal-modal-close')?.addEventListener('click', function () { portalModal.classList.add('hidden'); });
            portalModal.addEventListener('click', function (e) { if (e.target === portalModal) portalModal.classList.add('hidden'); });
        }

        var contactModal = document.getElementById('jsp-contact-modal');
        var contactForm = document.getElementById('jsp-contact-form');
        var contactStatus = document.getElementById('jsp-contact-status');
        if (contactModal && contactForm) {
            document.getElementById('jsp-open-contact')?.addEventListener('click', function () { contactModal.classList.remove('hidden'); });
            document.getElementById('jsp-contact-close')?.addEventListener('click', function () { contactModal.classList.add('hidden'); });
            contactModal.addEventListener('click', function (e) { if (e.target === contactModal) contactModal.classList.add('hidden'); });

            contactForm.addEventListener('submit', async function (e) {
                e.preventDefault();
                var name = document.getElementById('jsp-contact-name').value.trim();
                var email = document.getElementById('jsp-contact-email').value.trim();
                var message = document.getElementById('jsp-contact-msg').value.trim();
                if (!name || !email || !message) return;

                try {
                    var res = await fetch('/api/public/contact-enquiries', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ name: name, email: email, message: message })
                    });
                    if (!res.ok) throw new Error('Request failed');
                    contactForm.reset();
                    contactStatus.textContent = 'Message sent! Our team will reach out shortly.';
                    contactStatus.className = 'text-xs font-semibold text-emerald-700';
                } catch (err) {
                    contactStatus.textContent = 'Unable to send right now. Please email info@entertainmentworld.com.';
                    contactStatus.className = 'text-xs font-semibold text-rose-700';
                }
            });
        }
    })();
})();
