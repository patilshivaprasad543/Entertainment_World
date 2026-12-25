<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<header class="sticky top-0 z-50 shadow-sm">
    <div class="hidden bg-[#0B132B] py-1.5 text-xs text-slate-300 sm:block">
        <div class="mx-auto flex max-w-7xl items-center justify-between px-4">
            <div class="flex items-center gap-4">
                <span class="font-semibold text-[#F5B841]">The Complete Entertainment Ecosystem</span>
                <a href="mailto:info@entertainmentworld.com" class="transition-colors hover:text-white">
                    info@entertainmentworld.com
                </a>
            </div>
            <div class="flex items-center gap-3">
                <a href="${pageContext.request.contextPath}/admin-login.html" class="transition-colors hover:text-white">
                    Admin Portal
                </a>
            </div>
        </div>
    </div>

    <nav class="border-b border-slate-200 bg-white/95 backdrop-blur-md" aria-label="Primary Navigation">
        <div class="mx-auto flex min-h-[68px] max-w-7xl items-center justify-between gap-4 px-4">
            <a href="#top" class="flex shrink-0 items-center gap-2.5">
                <span style="width:42px;height:42px;border-radius:50%;overflow:hidden;display:inline-flex;align-items:center;justify-content:center;flex-shrink:0;box-shadow:0 4px 12px rgba(15,23,42,0.18);">
                    <img src="${pageContext.request.contextPath}/images/ew-logo.png" alt="Entertainment World Logo" style="width:100%;height:100%;object-fit:contain;display:block;border-radius:50%;" />
                </span>
                <span class="text-base font-extrabold tracking-tight text-[#0B132B]">
                    Entertainment World™
                </span>
            </a>

            <div class="hidden items-center gap-1 lg:flex">
                <a href="#top" class="whitespace-nowrap rounded-lg px-2.5 py-1.5 text-[13px] font-semibold text-slate-700 transition-colors hover:bg-purple-50 hover:text-[#5B21B6]">Home</a>
                <a href="#about-us" class="whitespace-nowrap rounded-lg px-2.5 py-1.5 text-[13px] font-semibold text-slate-700 transition-colors hover:bg-purple-50 hover:text-[#5B21B6]">About Us</a>

                <div id="jsp-cat-dropdown" class="relative">
                    <button type="button" id="jsp-cat-btn" aria-expanded="false"
                        class="inline-flex items-center gap-1 whitespace-nowrap rounded-lg px-2.5 py-1.5 text-[13px] font-semibold text-slate-700 transition-colors hover:bg-purple-50 hover:text-[#5B21B6] cursor-pointer">
                        Industry Categories
                        <svg id="jsp-cat-chevron" class="h-3.5 w-3.5 transition-transform" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="m6 9 6 6 6-6"/></svg>
                    </button>
                    <div id="jsp-cat-menu" class="hidden absolute left-0 top-full z-[999] mt-2 w-56 rounded-xl border border-slate-200 bg-white p-1.5 shadow-xl">
                        <a href="${pageContext.request.contextPath}/unified-login.html" class="block rounded-lg px-3 py-2 text-xs font-semibold text-slate-700 transition-colors hover:bg-purple-50 hover:text-[#5B21B6]">Professionals</a>
                        <a href="${pageContext.request.contextPath}/users-login.html" class="block rounded-lg px-3 py-2 text-xs font-semibold text-slate-700 transition-colors hover:bg-purple-50 hover:text-[#5B21B6]">Users &amp; Audience</a>
                        <a href="${pageContext.request.contextPath}/login.html" class="block rounded-lg px-3 py-2 text-xs font-semibold text-slate-700 transition-colors hover:bg-purple-50 hover:text-[#5B21B6]">Casting &amp; Production</a>
                        <a href="${pageContext.request.contextPath}/production-house-login.html" class="block rounded-lg px-3 py-2 text-xs font-semibold text-slate-700 transition-colors hover:bg-purple-50 hover:text-[#5B21B6]">Production Houses</a>
                        <a href="${pageContext.request.contextPath}/vendors-login.html" class="block rounded-lg px-3 py-2 text-xs font-semibold text-slate-700 transition-colors hover:bg-purple-50 hover:text-[#5B21B6]">Vendors</a>
                        <a href="${pageContext.request.contextPath}/events-login" class="block rounded-lg px-3 py-2 text-xs font-semibold text-slate-700 transition-colors hover:bg-purple-50 hover:text-[#5B21B6]">Events</a>
                        <a href="${pageContext.request.contextPath}/brands-login.html" class="block rounded-lg px-3 py-2 text-xs font-semibold text-slate-700 transition-colors hover:bg-purple-50 hover:text-[#5B21B6]">Brand Promotions</a>
                        <a href="${pageContext.request.contextPath}/investor-login.html" class="block rounded-lg px-3 py-2 text-xs font-semibold text-slate-700 transition-colors hover:bg-purple-50 hover:text-[#5B21B6]">Investors</a>
                    </div>
                </div>

                <a href="#how-it-works" class="whitespace-nowrap rounded-lg px-2.5 py-1.5 text-[13px] font-semibold text-slate-700 transition-colors hover:bg-purple-50 hover:text-[#5B21B6]">How It Works</a>
                <a href="#contact" class="whitespace-nowrap rounded-lg px-2.5 py-1.5 text-[13px] font-semibold text-slate-700 transition-colors hover:bg-purple-50 hover:text-[#5B21B6]">Contact</a>
            </div>

            <div class="hidden shrink-0 items-center gap-2 lg:flex">
                <button type="button" data-open-portal="login"
                    class="rounded-xl border border-slate-200 px-3.5 py-2 text-xs font-bold text-[#0B132B] transition hover:border-[#5B21B6] hover:text-[#5B21B6] cursor-pointer">
                    Login / Sign In
                </button>
                <button type="button" data-open-portal="register"
                    class="rounded-xl bg-gradient-to-r from-[#5B21B6] to-[#6C3CE9] px-4 py-2 text-xs font-bold text-white shadow-md shadow-purple-700/20 transition hover:-translate-y-0.5 cursor-pointer">
                    Join Now
                </button>
            </div>

            <button type="button" id="jsp-mobile-menu-btn" aria-label="Toggle navigation menu"
                class="grid h-10 w-10 place-items-center rounded-lg border border-slate-200 text-slate-700 lg:hidden cursor-pointer">
                <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="4" x2="20" y1="12" y2="12"/><line x1="4" x2="20" y1="6" y2="6"/><line x1="4" x2="20" y1="18" y2="18"/></svg>
            </button>
        </div>

        <div id="jsp-mobile-menu" class="hidden border-t border-slate-200 bg-white px-4 py-3 lg:hidden">
            <div class="flex flex-col gap-1">
                <a href="#top" class="rounded-lg px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-purple-50">Home</a>
                <a href="#about-us" class="rounded-lg px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-purple-50">About Us</a>
                <a href="#categories" class="rounded-lg px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-purple-50">Industry Categories</a>
                <a href="#how-it-works" class="rounded-lg px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-purple-50">How It Works</a>
                <a href="#contact" class="rounded-lg px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-purple-50">Contact</a>
                <div class="mt-2 flex gap-2 border-t border-slate-100 pt-3">
                    <button type="button" data-open-portal="login" class="flex-1 rounded-xl border border-slate-200 py-2 text-xs font-bold text-[#0B132B]">Login / Sign In</button>
                    <button type="button" data-open-portal="register" class="flex-1 rounded-xl bg-[#5B21B6] py-2 text-xs font-bold text-white">Join Now</button>
                </div>
            </div>
        </div>
    </nav>
</header>
