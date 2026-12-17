<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<section
    id="jsp-hero-slider"
    class="relative flex min-h-[510px] w-full items-center overflow-hidden border-b border-amber-200/80 bg-gradient-to-br from-[#F6E2CC] via-[#FDF3E7] to-[#EED4B8] sm:min-h-[565px]"
    aria-label="Featured Entertainment Opportunities"
>
    <style>
        @keyframes ewTkBubbleFloat {
            0%, 100% { transform: translate3d(0, 0, 0); }
            50% { transform: translate3d(0, -6px, 0); }
        }
    </style>

    <!-- Soft cinematic spotlight & ambient lighting -->
    <div
        class="pointer-events-none absolute inset-0"
        aria-hidden="true"
        style="background: radial-gradient(circle at 28% 52%, rgba(255,255,255,0.92) 0%, rgba(251,191,36,0.16) 38%, transparent 68%), radial-gradient(circle at 78% 35%, rgba(255,255,255,0.65) 0%, transparent 55%);"
    ></div>

    <!-- Left & right staggered floating industry icons with single-item hover expansion -->
    <div class="pointer-events-none" aria-hidden="true">
        <!-- Left 6 staggered icons -->
        <div style="animation: ewTkBubbleFloat 4.6s ease-in-out 0s infinite;" class="group pointer-events-auto absolute z-20 hover:z-40 left-3 top-[5%] md:left-4 lg:left-5 lg:top-[6%]">
            <div class="flex flex-row items-center rounded-full bg-white/95 p-0.5 shadow-[0_10px_24px_rgba(120,53,15,0.18)] ring-1 ring-white/80 backdrop-blur-sm transition-all duration-300 ease-out group-hover:scale-[1.12] group-hover:bg-white group-hover:shadow-[0_14px_30px_rgba(139,26,26,0.24)]">
                <span class="grid h-10 w-10 shrink-0 place-items-center rounded-full border-2 border-white bg-[#0F766E] text-white shadow-sm md:h-11 md:w-11 lg:h-12 lg:w-12">
                    <svg class="h-4 w-4 lg:h-5 lg:w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 11v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8Z"/><path d="m4 11-.88-2.87a2 2 0 0 1 1.33-2.5l11.48-3.5a2 2 0 0 1 2.5 1.32l.87 2.87L4 11.01Z"/></svg>
                </span>
                <span class="max-w-0 overflow-hidden whitespace-nowrap text-xs font-bold text-[#1E293B] opacity-0 transition-all duration-300 ease-out group-hover:max-w-[140px] group-hover:opacity-100 group-hover:pl-2.5 group-hover:pr-3">Casting</span>
            </div>
        </div>
        <div style="animation: ewTkBubbleFloat 5.2s ease-in-out 0.35s infinite;" class="group pointer-events-auto absolute z-20 hover:z-40 hidden md:block md:left-12 md:top-[16%] lg:left-20">
            <div class="flex flex-row items-center rounded-full bg-white/95 p-0.5 shadow-[0_10px_24px_rgba(120,53,15,0.18)] ring-1 ring-white/80 backdrop-blur-sm transition-all duration-300 ease-out group-hover:scale-[1.12] group-hover:bg-white group-hover:shadow-[0_14px_30px_rgba(139,26,26,0.24)]">
                <span class="grid h-10 w-10 shrink-0 place-items-center rounded-full border-2 border-white bg-[#7C3AED] text-white shadow-sm md:h-11 md:w-11 lg:h-12 lg:w-12">
                    <svg class="h-4 w-4 lg:h-5 lg:w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 18V5l12-2v13"/><circle cx="6" cy="18" r="3"/><circle cx="18" cy="16" r="3"/></svg>
                </span>
                <span class="max-w-0 overflow-hidden whitespace-nowrap text-xs font-bold text-[#1E293B] opacity-0 transition-all duration-300 ease-out group-hover:max-w-[140px] group-hover:opacity-100 group-hover:pl-2.5 group-hover:pr-3">Music</span>
            </div>
        </div>
        <div style="animation: ewTkBubbleFloat 5.8s ease-in-out 0.7s infinite;" class="group pointer-events-auto absolute z-20 hover:z-40 hidden md:block md:left-3 md:top-[32%] lg:left-4">
            <div class="flex flex-row items-center rounded-full bg-white/95 p-0.5 shadow-[0_10px_24px_rgba(120,53,15,0.18)] ring-1 ring-white/80 backdrop-blur-sm transition-all duration-300 ease-out group-hover:scale-[1.12] group-hover:bg-white group-hover:shadow-[0_14px_30px_rgba(139,26,26,0.24)]">
                <span class="grid h-10 w-10 shrink-0 place-items-center rounded-full border-2 border-white bg-[#EAB308] text-white shadow-sm md:h-11 md:w-11 lg:h-12 lg:w-12">
                    <svg class="h-4 w-4 lg:h-5 lg:w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14.5 4h-5L7 7H4a2 2 0 0 0-2 2v9a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V9a2 2 0 0 0-2-2h-3l-2.5-3z"/><circle cx="12" cy="13" r="3"/></svg>
                </span>
                <span class="max-w-0 overflow-hidden whitespace-nowrap text-xs font-bold text-[#1E293B] opacity-0 transition-all duration-300 ease-out group-hover:max-w-[140px] group-hover:opacity-100 group-hover:pl-2.5 group-hover:pr-3">Photography</span>
            </div>
        </div>
        <div style="animation: ewTkBubbleFloat 4.6s ease-in-out 1.05s infinite;" class="group pointer-events-auto absolute z-20 hover:z-40 hidden md:block md:left-12 md:top-[45%] lg:left-20">
            <div class="flex flex-row items-center rounded-full bg-white/95 p-0.5 shadow-[0_10px_24px_rgba(120,53,15,0.18)] ring-1 ring-white/80 backdrop-blur-sm transition-all duration-300 ease-out group-hover:scale-[1.12] group-hover:bg-white group-hover:shadow-[0_14px_30px_rgba(139,26,26,0.24)]">
                <span class="grid h-10 w-10 shrink-0 place-items-center rounded-full border-2 border-white bg-[#E11D48] text-white shadow-sm md:h-11 md:w-11 lg:h-12 lg:w-12">
                    <svg class="h-4 w-4 lg:h-5 lg:w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2a3 3 0 0 0-3 3v7a3 3 0 0 0 6 0V5a3 3 0 0 0-3-3Z"/><path d="M19 10v2a7 7 0 0 1-14 0v-2"/></svg>
                </span>
                <span class="max-w-0 overflow-hidden whitespace-nowrap text-xs font-bold text-[#1E293B] opacity-0 transition-all duration-300 ease-out group-hover:max-w-[140px] group-hover:opacity-100 group-hover:pl-2.5 group-hover:pr-3">Singers</span>
            </div>
        </div>
        <div style="animation: ewTkBubbleFloat 5.2s ease-in-out 1.4s infinite;" class="group pointer-events-auto absolute z-20 hover:z-40 hidden md:block md:left-4 md:top-[63%] lg:left-6">
            <div class="flex flex-row items-center rounded-full bg-white/95 p-0.5 shadow-[0_10px_24px_rgba(120,53,15,0.18)] ring-1 ring-white/80 backdrop-blur-sm transition-all duration-300 ease-out group-hover:scale-[1.12] group-hover:bg-white group-hover:shadow-[0_14px_30px_rgba(139,26,26,0.24)]">
                <span class="grid h-10 w-10 shrink-0 place-items-center rounded-full border-2 border-white bg-[#1D4ED8] text-white shadow-sm md:h-11 md:w-11 lg:h-12 lg:w-12">
                    <svg class="h-4 w-4 lg:h-5 lg:w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="23 7 16 12 23 17 23 7"/><rect x="1" y="5" width="15" height="14" rx="2"/></svg>
                </span>
                <span class="max-w-0 overflow-hidden whitespace-nowrap text-xs font-bold text-[#1E293B] opacity-0 transition-all duration-300 ease-out group-hover:max-w-[140px] group-hover:opacity-100 group-hover:pl-2.5 group-hover:pr-3">Directors</span>
            </div>
        </div>
        <div style="animation: ewTkBubbleFloat 5.8s ease-in-out 1.75s infinite;" class="group pointer-events-auto absolute z-20 hover:z-40 left-3 bottom-[5%] md:bottom-auto md:left-12 md:top-[79%] lg:left-20">
            <div class="flex flex-row items-center rounded-full bg-white/95 p-0.5 shadow-[0_10px_24px_rgba(120,53,15,0.18)] ring-1 ring-white/80 backdrop-blur-sm transition-all duration-300 ease-out group-hover:scale-[1.12] group-hover:bg-white group-hover:shadow-[0_14px_30px_rgba(139,26,26,0.24)]">
                <span class="grid h-10 w-10 shrink-0 place-items-center rounded-full border-2 border-white bg-[#16A34A] text-white shadow-sm md:h-11 md:w-11 lg:h-12 lg:w-12">
                    <svg class="h-4 w-4 lg:h-5 lg:w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/></svg>
                </span>
                <span class="max-w-0 overflow-hidden whitespace-nowrap text-xs font-bold text-[#1E293B] opacity-0 transition-all duration-300 ease-out group-hover:max-w-[140px] group-hover:opacity-100 group-hover:pl-2.5 group-hover:pr-3">Actors</span>
            </div>
        </div>

        <!-- Right 6 staggered icons -->
        <div style="animation: ewTkBubbleFloat 5.2s ease-in-out 0.35s infinite;" class="group pointer-events-auto absolute z-20 hover:z-40 right-3 top-[5%] md:right-12 md:top-[6%] lg:right-16">
            <div class="flex flex-row-reverse items-center rounded-full bg-white/95 p-0.5 shadow-[0_10px_24px_rgba(120,53,15,0.18)] ring-1 ring-white/80 backdrop-blur-sm transition-all duration-300 ease-out group-hover:scale-[1.12] group-hover:bg-white group-hover:shadow-[0_14px_30px_rgba(139,26,26,0.24)]">
                <span class="grid h-10 w-10 shrink-0 place-items-center rounded-full border-2 border-white bg-[#16A34A] text-white shadow-sm md:h-11 md:w-11 lg:h-12 lg:w-12">
                    <svg class="h-4 w-4 lg:h-5 lg:w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/></svg>
                </span>
                <span class="max-w-0 overflow-hidden whitespace-nowrap text-xs font-bold text-[#1E293B] opacity-0 transition-all duration-300 ease-out group-hover:max-w-[140px] group-hover:opacity-100 group-hover:pl-3 group-hover:pr-2">Events</span>
            </div>
        </div>
        <div style="animation: ewTkBubbleFloat 5.8s ease-in-out 0.7s infinite;" class="group pointer-events-auto absolute z-20 hover:z-40 hidden md:block md:right-3 md:top-[16%] lg:right-4">
            <div class="flex flex-row-reverse items-center rounded-full bg-white/95 p-0.5 shadow-[0_10px_24px_rgba(120,53,15,0.18)] ring-1 ring-white/80 backdrop-blur-sm transition-all duration-300 ease-out group-hover:scale-[1.12] group-hover:bg-white group-hover:shadow-[0_14px_30px_rgba(139,26,26,0.24)]">
                <span class="grid h-10 w-10 shrink-0 place-items-center rounded-full border-2 border-white bg-[#DC2626] text-white shadow-sm md:h-11 md:w-11 lg:h-12 lg:w-12">
                    <svg class="h-4 w-4 lg:h-5 lg:w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="23 7 16 12 23 17 23 7"/><rect x="1" y="5" width="15" height="14" rx="2"/></svg>
                </span>
                <span class="max-w-0 overflow-hidden whitespace-nowrap text-xs font-bold text-[#1E293B] opacity-0 transition-all duration-300 ease-out group-hover:max-w-[140px] group-hover:opacity-100 group-hover:pl-3 group-hover:pr-2">Film Production</span>
            </div>
        </div>
        <div style="animation: ewTkBubbleFloat 4.6s ease-in-out 1.05s infinite;" class="group pointer-events-auto absolute z-20 hover:z-40 hidden md:block md:right-3 md:top-[32%] lg:right-5">
            <div class="flex flex-row-reverse items-center rounded-full bg-white/95 p-0.5 shadow-[0_10px_24px_rgba(120,53,15,0.18)] ring-1 ring-white/80 backdrop-blur-sm transition-all duration-300 ease-out group-hover:scale-[1.12] group-hover:bg-white group-hover:shadow-[0_14px_30px_rgba(139,26,26,0.24)]">
                <span class="grid h-10 w-10 shrink-0 place-items-center rounded-full border-2 border-white bg-[#2563EB] text-white shadow-sm md:h-11 md:w-11 lg:h-12 lg:w-12">
                    <svg class="h-4 w-4 lg:h-5 lg:w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 18v-6a9 9 0 0 1 18 0v6"/><path d="M21 19a2 2 0 0 1-2 2h-1a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2h3zM3 19a2 2 0 0 0 2 2h1a2 2 0 0 0 2-2v-3a2 2 0 0 0-2-2H3z"/></svg>
                </span>
                <span class="max-w-0 overflow-hidden whitespace-nowrap text-xs font-bold text-[#1E293B] opacity-0 transition-all duration-300 ease-out group-hover:max-w-[140px] group-hover:opacity-100 group-hover:pl-3 group-hover:pr-2">Brands</span>
            </div>
        </div>
        <div style="animation: ewTkBubbleFloat 5.2s ease-in-out 1.4s infinite;" class="group pointer-events-auto absolute z-20 hover:z-40 hidden md:block md:right-12 md:top-[45%] lg:right-20">
            <div class="flex flex-row-reverse items-center rounded-full bg-white/95 p-0.5 shadow-[0_10px_24px_rgba(120,53,15,0.18)] ring-1 ring-white/80 backdrop-blur-sm transition-all duration-300 ease-out group-hover:scale-[1.12] group-hover:bg-white group-hover:shadow-[0_14px_30px_rgba(139,26,26,0.24)]">
                <span class="grid h-10 w-10 shrink-0 place-items-center rounded-full border-2 border-white bg-[#DB2777] text-white shadow-sm md:h-11 md:w-11 lg:h-12 lg:w-12">
                    <svg class="h-4 w-4 lg:h-5 lg:w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z"/></svg>
                </span>
                <span class="max-w-0 overflow-hidden whitespace-nowrap text-xs font-bold text-[#1E293B] opacity-0 transition-all duration-300 ease-out group-hover:max-w-[140px] group-hover:opacity-100 group-hover:pl-3 group-hover:pr-2">Influencers</span>
            </div>
        </div>
        <div style="animation: ewTkBubbleFloat 5.8s ease-in-out 1.75s infinite;" class="group pointer-events-auto absolute z-20 hover:z-40 hidden md:block md:right-4 md:top-[64%] lg:right-6">
            <div class="flex flex-row-reverse items-center rounded-full bg-white/95 p-0.5 shadow-[0_10px_24px_rgba(120,53,15,0.18)] ring-1 ring-white/80 backdrop-blur-sm transition-all duration-300 ease-out group-hover:scale-[1.12] group-hover:bg-white group-hover:shadow-[0_14px_30px_rgba(139,26,26,0.24)]">
                <span class="grid h-10 w-10 shrink-0 place-items-center rounded-full border-2 border-white bg-[#0D9488] text-white shadow-sm md:h-11 md:w-11 lg:h-12 lg:w-12">
                    <svg class="h-4 w-4 lg:h-5 lg:w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/></svg>
                </span>
                <span class="max-w-0 overflow-hidden whitespace-nowrap text-xs font-bold text-[#1E293B] opacity-0 transition-all duration-300 ease-out group-hover:max-w-[140px] group-hover:opacity-100 group-hover:pl-3 group-hover:pr-2">Community</span>
            </div>
        </div>
        <div style="animation: ewTkBubbleFloat 4.6s ease-in-out 2.1s infinite;" class="group pointer-events-auto absolute z-20 hover:z-40 right-3 bottom-[5%] md:bottom-auto md:right-12 md:top-[79%] lg:right-20">
            <div class="flex flex-row-reverse items-center rounded-full bg-white/95 p-0.5 shadow-[0_10px_24px_rgba(120,53,15,0.18)] ring-1 ring-white/80 backdrop-blur-sm transition-all duration-300 ease-out group-hover:scale-[1.12] group-hover:bg-white group-hover:shadow-[0_14px_30px_rgba(139,26,26,0.24)]">
                <span class="grid h-10 w-10 shrink-0 place-items-center rounded-full border-2 border-white bg-[#D97706] text-white shadow-sm md:h-11 md:w-11 lg:h-12 lg:w-12">
                    <svg class="h-4 w-4 lg:h-5 lg:w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="8" r="6"/><path d="M15.477 12.89 17 22l-5-3-5 3 1.523-9.11"/></svg>
                </span>
                <span class="max-w-0 overflow-hidden whitespace-nowrap text-xs font-bold text-[#1E293B] opacity-0 transition-all duration-300 ease-out group-hover:max-w-[140px] group-hover:opacity-100 group-hover:pl-3 group-hover:pr-2">Awards</span>
            </div>
        </div>
    </div>

    <!-- Main 2-column Hero Content -->
    <div class="relative z-10 mx-auto grid w-full max-w-6xl items-center gap-6 px-12 pt-8 md:px-24 lg:grid-cols-12 lg:pl-32 lg:pr-32">
        <div id="jsp-hero-images" class="relative flex h-[340px] items-end justify-center sm:h-[480px] lg:col-span-6">
            <img src="${pageContext.request.contextPath}/images/home/hero-clapboard-cutout.png" alt="ENTERTAINMENT PROFESSIONALS"
                 class="jsp-hero-img absolute bottom-0 max-h-full w-auto object-contain drop-shadow-[0_22px_32px_rgba(67,20,7,0.22)] transition-all duration-700 translate-x-0 scale-100 opacity-100" />
            <img src="${pageContext.request.contextPath}/images/home/musician-guitar-cutout.png" alt="EVENTS, VENUES & VENDORS"
                 class="jsp-hero-img absolute bottom-0 max-h-full w-auto object-contain drop-shadow-[0_22px_32px_rgba(67,20,7,0.22)] transition-all duration-700 pointer-events-none -translate-x-8 scale-95 opacity-0" />
            <img src="${pageContext.request.contextPath}/images/home/casting-cutout.png" alt="CASTING & FILM PRODUCTION"
                 class="jsp-hero-img absolute bottom-0 max-h-full w-auto object-contain drop-shadow-[0_22px_32px_rgba(67,20,7,0.22)] transition-all duration-700 pointer-events-none -translate-x-8 scale-95 opacity-0" />
            <img src="${pageContext.request.contextPath}/images/home/hero-jump-cutout.png" alt="BRANDS & CREATOR ECONOMY"
                 class="jsp-hero-img absolute bottom-0 max-h-full w-auto object-contain drop-shadow-[0_22px_32px_rgba(67,20,7,0.22)] transition-all duration-700 pointer-events-none -translate-x-8 scale-95 opacity-0" />
        </div>

        <div class="pb-12 text-center lg:col-span-6 lg:pb-6 lg:text-left">
            <span id="jsp-hero-eyebrow" class="mb-3 inline-flex items-center gap-1.5 rounded-full bg-[#FEE2E2] px-3.5 py-1 text-[11px] font-extrabold tracking-widest text-[#B91C1C] shadow-xs ring-1 ring-[#B91C1C]/15">
                &#9733; ENTERTAINMENT PROFESSIONALS
            </span>
            <h1 id="jsp-hero-title" class="mb-4 text-3xl font-black leading-[1.08] tracking-tight text-[#8B1A1A] sm:text-5xl">
                Actors, Models, Singers &amp; Musicians
            </h1>
            <p id="jsp-hero-desc" class="mx-auto mb-6 max-w-lg text-sm font-medium leading-relaxed text-[#475569] sm:text-base lg:mx-0">
                Build a verified portfolio, showcase showreels, apply to casting calls, and connect directly with production houses and brand campaigns.
            </p>
            <div class="flex flex-wrap items-center justify-center gap-3 lg:justify-start">
                <a id="jsp-hero-primary" href="${pageContext.request.contextPath}/unified-login.html?type=pro"
                   class="inline-flex items-center gap-2 rounded-lg bg-[#DC2626] px-7 py-3 text-sm font-bold text-white shadow-lg shadow-red-700/25 transition hover:-translate-y-0.5 hover:bg-[#B91C1C]">
                    Register Now &rarr;
                </a>
                <a id="jsp-hero-secondary" href="#categories"
                   class="inline-flex items-center rounded-lg border border-[#DC2626]/30 bg-white/90 px-6 py-3 text-sm font-bold text-[#991B1B] shadow-xs transition hover:bg-white">
                    Explore Opportunities
                </a>
            </div>
        </div>
    </div>

    <button type="button" id="jsp-hero-prev" aria-label="Previous slide"
        class="absolute left-3 top-1/2 z-30 hidden h-10 w-10 -translate-y-1/2 place-items-center rounded-full border border-amber-900/15 bg-white/95 text-[#0F172A] shadow-md transition hover:scale-105 hover:bg-white sm:grid cursor-pointer">
        <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="m15 18-6-6 6-6"/></svg>
    </button>

    <button type="button" id="jsp-hero-next" aria-label="Next slide"
        class="absolute right-3 top-1/2 z-30 hidden h-10 w-10 -translate-y-1/2 place-items-center rounded-full border border-amber-900/15 bg-white/95 text-[#0F172A] shadow-md transition hover:scale-105 hover:bg-white sm:grid cursor-pointer">
        <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="m9 18 6-6-6-6"/></svg>
    </button>

    <div id="jsp-hero-dots" class="absolute bottom-4 left-1/2 z-30 flex -translate-x-1/2 gap-2"></div>
</section>
