<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!-- Platform Statistics -->
<section id="stats" class="bg-gradient-to-br from-[#0B132B] to-[#1E1B4B] py-14 text-white">
    <div class="mx-auto max-w-7xl px-4">
        <div class="mb-8 flex flex-wrap items-center justify-between gap-3">
            <h2 class="text-2xl font-extrabold sm:text-3xl">Platform Ecosystem Snapshot</h2>
            <span class="rounded-full border border-[#F5B841]/40 bg-[#F5B841]/15 px-3 py-1 text-xs font-bold text-[#F5B841]">
                Configurable Sample Metrics
            </span>
        </div>
        <div class="grid grid-cols-2 gap-4 lg:grid-cols-4">
            <div class="rounded-2xl border border-white/15 bg-white/5 p-6 text-center backdrop-blur-sm">
                <strong class="jsp-stat-num block text-3xl font-extrabold text-[#F5B841] tabular-nums sm:text-4xl" data-target="1250" data-suffix="+">0+</strong>
                <span class="mt-1 block text-sm text-slate-200">Verified Professionals</span>
            </div>
            <div class="rounded-2xl border border-white/15 bg-white/5 p-6 text-center backdrop-blur-sm">
                <strong class="jsp-stat-num block text-3xl font-extrabold text-[#F5B841] tabular-nums sm:text-4xl" data-target="180" data-suffix="+">0+</strong>
                <span class="mt-1 block text-sm text-slate-200">Casting &amp; Production Houses</span>
            </div>
            <div class="rounded-2xl border border-white/15 bg-white/5 p-6 text-center backdrop-blur-sm">
                <strong class="jsp-stat-num block text-3xl font-extrabold text-[#F5B841] tabular-nums sm:text-4xl" data-target="320" data-suffix="+">0+</strong>
                <span class="mt-1 block text-sm text-slate-200">Venues &amp; Service Vendors</span>
            </div>
            <div class="rounded-2xl border border-white/15 bg-white/5 p-6 text-center backdrop-blur-sm">
                <strong class="jsp-stat-num block text-3xl font-extrabold text-[#F5B841] tabular-nums sm:text-4xl" data-target="95" data-suffix="+">0+</strong>
                <span class="mt-1 block text-sm text-slate-200">Events &amp; Brand Campaigns</span>
            </div>
        </div>
    </div>
</section>

<!-- Sample Testimonials Carousel -->
<section id="testimonials" class="bg-white/70 py-16 sm:py-20">
    <div class="mx-auto max-w-5xl px-4">
        <header class="mx-auto mb-10 max-w-2xl text-center">
            <span class="mb-2 inline-block text-xs font-extrabold tracking-widest text-[#5B21B6]">
                COMMUNITY STORIES &bull; SAMPLE SHOWCASE
            </span>
            <h2 class="mb-2 text-3xl font-extrabold text-[#0B132B] sm:text-4xl">
                How Teams Use Entertainment World
            </h2>
            <p class="text-slate-600">
                Illustrative sample stories demonstrating workflows for professionals, vendors, and event organizers.
            </p>
        </header>

        <div class="flex items-center gap-3">
            <button type="button" id="jsp-testi-prev" aria-label="Previous testimonial"
                class="hidden h-11 w-11 shrink-0 place-items-center rounded-full border border-slate-200 bg-white text-[#0B132B] transition hover:border-[#5B21B6] hover:text-[#5B21B6] sm:grid cursor-pointer">
                <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="m15 18-6-6 6-6"/></svg>
            </button>

            <div class="w-full overflow-hidden rounded-2xl border border-slate-200 bg-slate-50 shadow-sm">
                <div id="jsp-testi-track" class="flex transition-transform duration-500 ease-out">
                    <article class="w-full shrink-0 p-8">
                        <span class="mb-3 inline-block rounded-full bg-purple-100 px-3 py-1 text-xs font-bold text-[#5B21B6]">Sample Professional Story</span>
                        <blockquote class="mb-5 text-lg leading-relaxed text-[#0B132B]">&ldquo;Having my showreel, headshots, and audition applications inside one verified profile makes connecting with casting teams much faster.&rdquo;</blockquote>
                        <div class="flex items-center gap-3">
                            <img src="${pageContext.request.contextPath}/images/avatars/actor-female-1.jpg" alt="Ananya Sharma" loading="lazy" class="h-12 w-12 rounded-full object-cover object-[center_20%]" />
                            <div>
                                <strong class="block text-sm font-bold text-[#0B132B]">Ananya Sharma</strong>
                                <span class="text-xs text-slate-600">Actor &amp; Performer (Sample Profile)</span>
                            </div>
                        </div>
                    </article>
                    <article class="w-full shrink-0 p-8">
                        <span class="mb-3 inline-block rounded-full bg-purple-100 px-3 py-1 text-xs font-bold text-[#5B21B6]">Sample Vendor Story</span>
                        <blockquote class="mb-5 text-lg leading-relaxed text-[#0B132B]">&ldquo;Managing studio floor availability, camera rental inquiries, and PDF quotations from one vendor dashboard streamlines production bookings.&rdquo;</blockquote>
                        <div class="flex items-center gap-3">
                            <img src="${pageContext.request.contextPath}/images/avatars/producer-male-1.jpg" alt="Vikram Rao" loading="lazy" class="h-12 w-12 rounded-full object-cover object-[center_20%]" />
                            <div>
                                <strong class="block text-sm font-bold text-[#0B132B]">Vikram Rao</strong>
                                <span class="text-xs text-slate-600">Studio &amp; Equipment Partner (Sample Profile)</span>
                            </div>
                        </div>
                    </article>
                    <article class="w-full shrink-0 p-8">
                        <span class="mb-3 inline-block rounded-full bg-purple-100 px-3 py-1 text-xs font-bold text-[#5B21B6]">Sample Event Story</span>
                        <blockquote class="mb-5 text-lg leading-relaxed text-[#0B132B]">&ldquo;Coordinating performers, sound vendors, venue schedules, and digital audience passes in one workspace saves days of manual follow-up.&rdquo;</blockquote>
                        <div class="flex items-center gap-3">
                            <img src="${pageContext.request.contextPath}/images/avatars/organizer-female-1.jpg" alt="Meera Nair" loading="lazy" class="h-12 w-12 rounded-full object-cover object-[center_20%]" />
                            <div>
                                <strong class="block text-sm font-bold text-[#0B132B]">Meera Nair</strong>
                                <span class="text-xs text-slate-600">Live Event Organizer (Sample Profile)</span>
                            </div>
                        </div>
                    </article>
                </div>
            </div>

            <button type="button" id="jsp-testi-next" aria-label="Next testimonial"
                class="hidden h-11 w-11 shrink-0 place-items-center rounded-full border border-slate-200 bg-white text-[#0B132B] transition hover:border-[#5B21B6] hover:text-[#5B21B6] sm:grid cursor-pointer">
                <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="m9 18 6-6-6-6"/></svg>
            </button>
        </div>

        <div id="jsp-testi-dots" class="mt-5 flex justify-center gap-2"></div>
    </div>
</section>

<!-- Call to Action (Compact Warm Cream & Crimson) -->
<section style="background: linear-gradient(135deg, #fdf3e7 0%, #f6e2cc 55%, #fce7f3 100%); border-top: 1px solid rgba(185, 28, 28, 0.14); padding: 36px 16px; text-align: center; color: #8b1a1a;">
    <div class="mx-auto max-w-4xl px-4">
        <span style="display:inline-block;margin-bottom:6px;font-size:11px;font-weight:800;letter-spacing:0.1em;color:#dc2626;">START YOUR JOURNEY</span>
        <h2 style="margin:0 0 8px;font-size:clamp(1.5rem,2.6vw,2rem);font-weight:900;color:#8b1a1a;">Be Part of the Entertainment World</h2>
        <p style="margin:0 auto 20px;max-width:600px;font-size:14px;color:#4a2c2a;">
            Choose your workspace to showcase talent, book venues and equipment, organize live events, or discover verified opportunities.
        </p>
        <div class="flex flex-wrap justify-center gap-3">
            <a href="${pageContext.request.contextPath}/unified-login.html?type=pro"
               style="padding:10px 22px;border-radius:10px;background:linear-gradient(135deg,#991b1b,#dc2626 55%,#f59e0b);color:#ffffff;font-size:13px;font-weight:700;text-decoration:none;box-shadow:0 8px 20px rgba(185,28,28,0.24);">
                Join as Professional
            </a>
            <a href="${pageContext.request.contextPath}/login.html"
               style="padding:10px 20px;border-radius:10px;border:1px solid rgba(139,26,26,0.28);background:#ffffff;color:#8b1a1a;font-size:13px;font-weight:700;text-decoration:none;">
                Casting &amp; Production
            </a>
            <a href="${pageContext.request.contextPath}/vendors-login.html"
               style="padding:10px 20px;border-radius:10px;border:1px solid rgba(139,26,26,0.28);background:#ffffff;color:#8b1a1a;font-size:13px;font-weight:700;text-decoration:none;">
                List Venue / Vendor
            </a>
        </div>
    </div>
</section>
