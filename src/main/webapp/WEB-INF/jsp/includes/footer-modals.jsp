<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<footer id="contact" style="background: linear-gradient(145deg, #2b0a18 0%, #4c0519 52%, #1e1b4b 100%); padding: 32px 0 18px; color: #e2e8f0;">
    <div class="mx-auto max-w-7xl px-4">
        <div class="grid grid-cols-1 gap-6 border-b border-white/15 pb-6 sm:grid-cols-2 lg:grid-cols-5">
            <div>
                <div class="mb-2 flex items-center gap-2.5">
                    <span style="width:36px;height:36px;border-radius:50%;overflow:hidden;display:inline-flex;align-items:center;justify-content:center;flex-shrink:0;">
                        <img src="${pageContext.request.contextPath}/images/ew-logo.png" alt="Entertainment World Logo" style="width:100%;height:100%;object-fit:contain;display:block;border-radius:50%;" />
                    </span>
                    <strong class="text-sm font-extrabold text-white">Entertainment World™</strong>
                </div>
                <p class="text-[11px] leading-relaxed text-rose-100/80">
                    Connecting professionals, casting houses, event organizers, venues, vendors, brands, and audiences.
                </p>
            </div>

            <div>
                <h4 class="mb-2 text-xs font-bold text-[#F5B841]">Quick Links</h4>
                <ul class="space-y-1 text-xs">
                    <li><a href="#top" class="hover:text-white">Home</a></li>
                    <li><a href="#about-us" class="hover:text-white">About Us</a></li>
                    <li><a href="#how-it-works" class="hover:text-white">How It Works</a></li>
                    <li><a href="${pageContext.request.contextPath}/pricing.html" class="hover:text-white">Pricing</a></li>
                    <li><a href="${pageContext.request.contextPath}/passes.html" class="hover:text-white">Event Passes</a></li>
                </ul>
            </div>

            <div>
                <h4 class="mb-2 text-xs font-bold text-[#F5B841]">Workspaces</h4>
                <ul class="space-y-1 text-xs">
                    <li><a href="${pageContext.request.contextPath}/admin-login.html" class="hover:text-white">Admin</a></li>
                    <li><a href="${pageContext.request.contextPath}/unified-login.html" class="hover:text-white">Professionals</a></li>
                    <li><a href="${pageContext.request.contextPath}/vendors-login.html" class="hover:text-white">Vendors Management</a></li>
                    <li><a href="${pageContext.request.contextPath}/events-login" class="hover:text-white">Event Management</a></li>
                </ul>
            </div>

            <div>
                <h4 class="mb-2 text-xs font-bold text-[#F5B841]">More Portals</h4>
                <ul class="space-y-1 text-xs">
                    <li><a href="${pageContext.request.contextPath}/login.html" class="hover:text-white">Casting Productions</a></li>
                    <li><a href="${pageContext.request.contextPath}/production-house-login.html" class="hover:text-white">Production Houses</a></li>
                    <li><a href="${pageContext.request.contextPath}/brands-login" class="hover:text-white">Brand Promotions</a></li>
                    <li><a href="${pageContext.request.contextPath}/users-login.html" class="hover:text-white">Users &amp; Audience</a></li>
                    <li><a href="${pageContext.request.contextPath}/investor-login.html" class="hover:text-white">Investors</a></li>
                </ul>
            </div>

            <div>
                <h4 class="mb-2 text-xs font-bold text-[#F5B841]">Contact</h4>
                <ul class="space-y-1 text-xs">
                    <li>Hyderabad, Telangana, India</li>
                    <li><a href="mailto:info@entertainmentworld.com" class="hover:text-white">info@entertainmentworld.com</a></li>
                    <li><a href="tel:+919876543210" class="hover:text-white">+91 98765 43210</a></li>
                    <li>
                        <button type="button" id="jsp-open-contact" class="font-semibold text-[#F5B841] hover:underline cursor-pointer">
                            Send an Enquiry &rarr;
                        </button>
                    </li>
                </ul>
            </div>
        </div>

        <div class="flex flex-wrap items-center justify-between gap-3 pt-4 text-[11px] text-rose-100/75">
            <span>&copy; 2026 Entertainment World™. All Rights Reserved.</span>
            <span>Java JSP + Tailwind CSS &bull; Powered by Spring Boot</span>
        </div>
    </div>
</footer>

<!-- Portal Selector Modal -->
<div id="jsp-portal-modal" class="hidden fixed inset-0 z-50 flex items-center justify-center bg-[#0B132B]/70 p-4 backdrop-blur-sm" role="dialog" aria-modal="true">
    <div class="max-h-[88vh] w-full max-w-3xl overflow-y-auto rounded-2xl bg-white p-6 shadow-2xl">
        <div class="mb-5 flex items-start justify-between gap-4">
            <div>
                <h3 id="jsp-portal-modal-title" class="text-xl font-extrabold text-[#0B132B]">Sign In to Your Portal</h3>
                <p class="text-sm text-slate-600">Choose your Entertainment World role to continue.</p>
            </div>
            <button type="button" id="jsp-portal-modal-close" aria-label="Close portal selector"
                class="grid h-9 w-9 place-items-center rounded-lg border border-slate-200 text-slate-600 hover:bg-slate-50 cursor-pointer">
                <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6 6 18"/><path d="m6 6 12 12"/></svg>
            </button>
        </div>

        <div id="jsp-portal-modal-grid" class="grid grid-cols-1 gap-3 sm:grid-cols-2 md:grid-cols-3"></div>
    </div>
</div>

<!-- Contact Enquiry Modal -->
<div id="jsp-contact-modal" class="hidden fixed inset-0 z-50 flex items-center justify-center bg-[#0B132B]/70 p-4 backdrop-blur-sm" role="dialog" aria-modal="true">
    <div class="w-full max-w-md rounded-2xl bg-white p-6 shadow-2xl">
        <div class="mb-4 flex items-start justify-between">
            <div>
                <h3 class="text-xl font-extrabold text-[#0B132B]">Send an Enquiry</h3>
                <p class="text-xs text-slate-600">We usually respond within 24 hours.</p>
            </div>
            <button type="button" id="jsp-contact-close" aria-label="Close contact form"
                class="grid h-9 w-9 place-items-center rounded-lg border border-slate-200 text-slate-600 hover:bg-slate-50 cursor-pointer">
                <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6 6 18"/><path d="m6 6 12 12"/></svg>
            </button>
        </div>

        <form id="jsp-contact-form" class="space-y-3">
            <div>
                <label class="mb-1 block text-xs font-bold text-slate-700">Your Name</label>
                <input type="text" id="jsp-contact-name" required class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm outline-none focus:border-[#5B21B6]" placeholder="Enter your full name" />
            </div>
            <div>
                <label class="mb-1 block text-xs font-bold text-slate-700">Email Address</label>
                <input type="email" id="jsp-contact-email" required class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm outline-none focus:border-[#5B21B6]" placeholder="you@example.com" />
            </div>
            <div>
                <label class="mb-1 block text-xs font-bold text-slate-700">Message</label>
                <textarea id="jsp-contact-msg" rows="3" required class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm outline-none focus:border-[#5B21B6]" placeholder="How can we help you?"></textarea>
            </div>
            <p id="jsp-contact-status" class="hidden text-xs font-semibold"></p>
            <button type="submit" class="w-full rounded-xl bg-gradient-to-r from-[#5B21B6] to-[#6C3CE9] py-2.5 text-sm font-bold text-white shadow-md cursor-pointer">
                Submit Enquiry
            </button>
        </form>
    </div>
</div>
