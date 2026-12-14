<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1.0" />
    <title>Event Management Portal — Entertainment World™</title>
    <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&family=Unbounded:wght@800&display=swap" rel="stylesheet" />
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/tailwind-bundle.css" />
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/event-login.css?v=2" />
    <style>
        :root {
            --ink: #060d1f;
            --mut: #24324a;
            --acc: #3b82f6;
            --deep: #172554;
            --glass: rgb(255 255 255 / .82);
            --line: rgb(37 99 235 / .20);
            --glow: rgb(37 99 235 / .30);
        }
        html, body {
            background: linear-gradient(135deg, #ffffff, #eff6ff 55%, #dbeafe) fixed, #f0f6ff;
            color: var(--ink);
            font-family: 'Inter', system-ui, sans-serif;
            margin: 0;
            padding: 0;
        }
        @media (min-width: 1081px) {
            html, body { height: 100%; overflow: hidden; }
            .ew-ev-page { height: 100vh !important; min-height: 0 !important; padding: 16px 20px !important; overflow: hidden !important; }
            .ew-ev-split-wrap { height: calc(100vh - 32px); max-height: 760px; }
            .ew-ev-side-visual, .ew-ev-card { height: 100% !important; min-height: 0 !important; }
        }
        #ew-rope-stars-canvas { position: fixed; inset: 0; width: 100%; height: 100%; z-index: 1; pointer-events: none; }
        .ew-ev-page {
            background: linear-gradient(135deg, #ffffff 0%, #eff6ff 55%, #dbeafe 100%) !important;
            color: var(--ink) !important;
        }
        /* Event Dashboard Stage Spotlights & Auroras */
        .ew-ev-holo {
            position: fixed;
            inset: 0;
            z-index: 0;
            overflow: hidden;
            pointer-events: none;
        }
        .ew-ev-holo .aur {
            position: absolute;
            width: 55vw;
            height: 55vw;
            border-radius: 50%;
            filter: blur(90px);
            opacity: .55;
            animation: ewEvAurDr 14s ease-in-out infinite alternate;
        }
        .ew-ev-holo .a1 { left: -12%; top: -18%; background: radial-gradient(circle, #fde68a, transparent 65%); }
        .ew-ev-holo .a2 { right: -16%; bottom: -22%; background: radial-gradient(circle, #bae6fd, transparent 65%); animation-delay: -6s; }
        @keyframes ewEvAurDr { to { transform: translate(8vw, 6vh) scale(1.15); } }
        .ew-ev-holo .beam {
            position: absolute;
            top: -8%;
            left: var(--x);
            width: 26vw;
            height: 115%;
            margin-left: -13vw;
            transform-origin: 50% 0;
            background: linear-gradient(180deg, rgb(var(--c) / .42), transparent 78%);
            clip-path: polygon(46% 0, 54% 0, 100% 100%, 0 100%);
            animation: ewEvSweep var(--d) ease-in-out infinite alternate;
            animation-delay: var(--t);
        }
        @keyframes ewEvSweep { from { transform: rotate(-16deg); } to { transform: rotate(16deg); } }
        .ew-ev-holo .floor {
            position: absolute;
            left: 0;
            right: 0;
            bottom: 0;
            height: 40%;
            background: radial-gradient(ellipse at 50% 100%, rgb(59 130 246 / .18), rgb(251 191 36 / .12) 45%, transparent 72%);
        }
        .ew-ev-split-wrap {
            position: relative;
            z-index: 10;
            width: 100%;
            max-width: 1360px;
            display: grid;
            grid-template-columns: 0.78fr 1.22fr;
            align-items: stretch;
            gap: 28px;
        }
        .ew-ev-side-visual {
            position: relative;
            border-radius: 28px;
            overflow: hidden;
            min-height: 640px;
            border: 1px solid var(--line);
            box-shadow: 0 24px 60px -16px rgba(30, 58, 138, 0.28);
        }
        .ew-ev-side-visual img {
            width: 100%;
            height: 100%;
            object-fit: cover;
            display: block;
        }
        .ew-ev-side-caption {
            position: absolute;
            left: 18px;
            right: 18px;
            bottom: 18px;
            padding: 16px 18px;
            border-radius: 16px;
            background: rgba(6, 13, 31, 0.82);
            border: 1px solid rgba(96, 165, 250, 0.28);
            backdrop-filter: blur(8px);
            color: #ffffff;
        }
        .ew-ev-side-caption strong {
            display: block;
            color: #fde68a;
            font-size: 11px;
            font-weight: 800;
            letter-spacing: 0.08em;
            margin-bottom: 4px;
        }
        .ew-ev-side-caption span {
            font-size: 13px;
            line-height: 1.45;
            color: #e2e8f0;
        }
        @media (max-width: 1080px) {
            .ew-ev-split-wrap { grid-template-columns: 1fr; max-width: 1040px; }
            .ew-ev-side-visual { display: none; }
        }
        .ew-ev-bg-shape { opacity: 0.45; z-index: 0; }
        .ew-ev-card {
            z-index: 10 !important;
            background: var(--glass) !important;
            backdrop-filter: blur(8px) saturate(130%) !important;
            border: 1px solid var(--line) !important;
            box-shadow: inset 0 1px 0 rgb(255 255 255 / .75), 0 28px 65px -18px rgba(30, 58, 138, 0.28) !important;
            perspective: 1400px;
        }
        .ew-ev-form-pane {
            padding: 40px 44px !important;
            overflow-y: auto;
            background: rgb(255 255 255 / .88) !important;
            color: var(--ink) !important;
        }
        .ew-ev-topbar {
            display: flex;
            align-items: center;
            justify-content: space-between;
            gap: 12px;
            margin-bottom: 24px;
        }
        .ew-ev-back-link {
            display: inline-flex;
            align-items: center;
            gap: 6px;
            border-radius: 999px;
            border: 1px solid var(--line);
            background: #eff6ff;
            padding: 6px 14px;
            font-size: 12px;
            font-weight: 700;
            color: var(--deep);
            text-decoration: none;
            transition: background 0.2s ease, box-shadow 0.2s ease;
        }
        .ew-ev-back-link:hover {
            background: #dbeafe;
            box-shadow: 0 0 14px var(--glow);
        }
        .ew-ev-portal-label {
            font-size: 11px;
            font-weight: 800;
            letter-spacing: 0.14em;
            color: var(--deep);
        }
        .ew-ev-welcome-pill {
            display: inline-flex;
            align-items: center;
            gap: 6px;
            padding: 6px 14px;
            border-radius: 999px;
            background: #dbeafe;
            border: 1px solid var(--line);
            color: var(--deep);
            font-size: 11px;
            font-weight: 800;
            letter-spacing: 0.06em;
            margin-bottom: 14px;
        }
        .ew-ev-welcome-actions {
            display: flex;
            flex-direction: column;
            gap: 14px;
            margin-top: 24px;
            margin-bottom: 22px;
        }
        .ew-ev-btn-primary {
            width: 100%;
            padding: 14px 20px;
            border-radius: 999px;
            border: none;
            background: linear-gradient(110deg, #1d4ed8 0%, #1e3a8a 100%);
            color: #ffffff;
            font-size: 14px;
            font-weight: 700;
            cursor: pointer;
            box-shadow: 0 0 18px var(--glow);
            transition: transform 0.2s ease, box-shadow 0.2s ease, filter 0.2s ease;
        }
        .ew-ev-btn-primary:hover {
            transform: translateY(-2px);
            filter: brightness(1.1);
            box-shadow: 0 0 28px rgba(37, 99, 235, 0.42);
        }
        .ew-ev-btn-secondary {
            width: 100%;
            padding: 13px 20px;
            border-radius: 999px;
            border: 1px solid var(--line);
            background: rgb(255 255 255 / .88);
            color: var(--deep);
            font-size: 14px;
            font-weight: 700;
            cursor: pointer;
            transition: background 0.2s ease, transform 0.2s ease, box-shadow 0.2s ease;
        }
        .ew-ev-btn-secondary:hover {
            background: #eff6ff;
            box-shadow: 0 0 16px var(--glow);
            transform: translateY(-1px);
        }
        .ew-ev-field {
            width: 100%;
            border-radius: 12px;
            border: 1px solid var(--line);
            background: #ffffff;
            color: var(--ink);
            outline: none;
            transition: border-color 0.2s ease, box-shadow 0.2s ease;
        }
        .ew-ev-field:focus {
            border-color: #2563eb;
            box-shadow: 0 0 0 4px rgb(59 130 246 / .24);
        }
        .ew-ev-file-field {
            width: 100%;
            border-radius: 12px;
            border: 1px dashed rgba(37, 99, 235, 0.4);
            background: #eff6ff;
            color: var(--ink);
            padding: 8px 12px;
            font-size: 12px;
        }
        .ew-ev-file-field::file-selector-button {
            margin-right: 12px;
            border-radius: 999px;
            border: 0;
            background: linear-gradient(110deg, #1d4ed8, #1e3a8a);
            padding: 5px 12px;
            font-size: 11px;
            font-weight: 700;
            color: #ffffff;
            cursor: pointer;
        }
        .ew-ev-link {
            font-weight: 700;
            color: #1d4ed8;
            background: transparent;
            border: none;
            cursor: pointer;
        }
        .ew-ev-link:hover {
            color: var(--deep);
            text-decoration: underline;
        }
        .ew-ev-label {
            display: block;
            margin-bottom: 4px;
            font-weight: 700;
            color: var(--mut);
        }
        .ew-ev-heading {
            color: var(--ink);
            font-weight: 800;
        }
        .ew-ev-subtext {
            color: var(--mut);
        }
        .ew-ev-overlay-pane {
            background: linear-gradient(145deg, #ffffff 0%, #eff6ff 48%, #dbeafe 100%) !important;
            color: var(--ink) !important;
            border-left: 1px solid var(--line);
        }
        .ew-ev-card[data-view='signin'] .ew-ev-overlay-pane,
        .ew-ev-card[data-view='register'] .ew-ev-overlay-pane {
            border-left: none;
            border-right: 1px solid var(--line);
        }
        .ew-ev-overlay-pane .ew-ev-deco {
            background: rgba(59, 130, 246, 0.12);
        }
        @keyframes ewEvFloat3D {
            0%, 100% { transform: translate3d(0, 0, 24px) rotateX(0deg); }
            50% { transform: translate3d(0, -12px, 40px) rotateX(10deg); }
        }
        @keyframes ewEvSpinRing3D {
            0% { transform: rotateX(66deg) rotateZ(0deg); }
            100% { transform: rotateX(66deg) rotateZ(360deg); }
        }
        .ew-ev-logo-stage {
            position: relative;
            width: 146px;
            height: 146px;
            margin: 0 auto 18px;
            display: grid;
            place-items: center;
            transform-style: preserve-3d;
        }
        .ew-ev-logo-ring {
            position: absolute;
            inset: 0;
            border-radius: 999px;
            border: 3px dashed rgba(37, 99, 235, 0.45);
            animation: ewEvSpinRing3D 9s linear infinite;
        }
        .ew-ev-brand-badge {
            width: 92px;
            height: 92px;
            border-radius: 26px;
            background: linear-gradient(110deg, #1d4ed8 0%, #1e3a8a 100%);
            border: 3px solid #ffffff;
            box-shadow: 0 0 28px var(--glow), 0 18px 34px rgba(23, 37, 84, 0.28);
            display: flex;
            flex-direction: column;
            align-items: center;
            justify-content: center;
            gap: 2px;
            color: #ffffff;
            animation: ewEvFloat3D 3.8s ease-in-out infinite;
        }
        .ew-ev-overlay-pill {
            display: inline-block;
            margin-bottom: 10px;
            border-radius: 999px;
            background: #ffffff;
            border: 1px solid var(--line);
            padding: 5px 14px;
            font-size: 11px;
            font-weight: 800;
            letter-spacing: 0.14em;
            color: var(--deep);
            box-shadow: 0 4px 12px rgba(37, 99, 235, 0.12);
        }
        .ew-ev-overlay-title {
            margin: 0 0 10px;
            font-family: 'Unbounded', 'Inter', sans-serif;
            font-size: 22px;
            font-weight: 800;
            line-height: 1.2;
            background: linear-gradient(100deg, #060d1f 5%, #1e3a8a 60%, #b45309 100%);
            -webkit-background-clip: text;
            background-clip: text;
            color: transparent;
        }
        .ew-ev-overlay-desc {
            max-width: 20rem;
            font-size: 12.5px;
            font-weight: 500;
            line-height: 1.6;
            color: var(--mut);
            margin: 0;
        }
        .ew-ev-curtain-sweep {
            position: absolute;
            inset: 0;
            pointer-events: none;
            z-index: 20;
            background: radial-gradient(circle at 50% 45%, rgba(255, 255, 255, 0.9), rgba(219, 234, 254, 0.92) 55%, rgba(59, 130, 246, 0.28) 100%);
            opacity: 0;
            transform: scaleX(0.08);
            transition: transform 520ms cubic-bezier(0.22, 1, 0.36, 1), opacity 420ms ease;
        }
        .ew-ev-card.is-curtain-anim .ew-ev-curtain-sweep {
            opacity: 1;
            transform: scaleX(1.06);
        }
        .ew-ev-modal-card {
            background: rgba(255, 255, 255, 0.95);
            border: 1px solid var(--line);
            border-radius: 20px;
            box-shadow: 0 24px 60px rgba(6, 13, 31, 0.32);
            color: var(--ink);
        }
        .ew-ev-modal-btn-primary {
            border: none;
            border-radius: 999px;
            background: linear-gradient(110deg, #1d4ed8, #1e3a8a);
            color: #ffffff;
            font-size: 12px;
            font-weight: 700;
            padding: 10px 16px;
            cursor: pointer;
            box-shadow: 0 0 14px var(--glow);
        }
        .ew-ev-modal-btn-primary:hover {
            filter: brightness(1.1);
        }
        .ew-ev-modal-btn-cancel {
            border: 1px solid var(--line);
            border-radius: 999px;
            background: #ffffff;
            color: var(--deep);
            font-size: 12px;
            font-weight: 700;
            padding: 10px 16px;
            cursor: pointer;
        }
        @media (prefers-reduced-motion: reduce) {
            *, *::before, *::after { animation: none !important; transition: none !important; }
        }
    </style>
</head>
<body>
    <div class="ew-ev-page">
        <div class="ew-ev-holo" aria-hidden="true">
            <div class="aur a1"></div>
            <div class="aur a2"></div>
            <div class="beam" style="--x:18%;--c:59 130 246;--d:7s;--t:0s"></div>
            <div class="beam" style="--x:50%;--c:251 191 36;--d:9s;--t:-3s"></div>
            <div class="beam" style="--x:82%;--c:56 189 248;--d:8s;--t:-5s"></div>
            <div class="floor"></div>
        </div>
        <div class="pointer-events-none fixed inset-0 z-0 overflow-hidden" aria-hidden="true">
            <canvas id="ew-rope-bg-canvas" class="h-full w-full"></canvas>
        </div>
        <div class="ew-ev-bg-shape is-1" aria-hidden="true"></div>
        <div class="ew-ev-bg-shape is-2" aria-hidden="true"></div>
        <div class="ew-ev-bg-shape is-3" aria-hidden="true"></div>

        <div class="ew-ev-split-wrap">
            <!-- Left Side Visual: Award Nights & Red Carpet Gala -->
            <aside class="ew-ev-side-visual" aria-label="Award Nights and Premieres">
                <img src="${pageContext.request.contextPath}/images/home/hero-awards.jpg" alt="Award Nights and Red Carpet Gala" />
                <div class="ew-ev-side-caption">
                    <strong>AWARD NIGHTS &amp; PREMIERES</strong>
                    <span>Manage VIP guest lists, passes, and red carpet production.</span>
                </div>
            </aside>

            <main id="jsp-ev-card" class="ew-ev-card relative z-10" data-view="welcome">
            <div class="ew-ev-curtain-sweep" aria-hidden="true"></div>
            <!-- WHITE GLASS FORM / WELCOME PANE -->
            <section class="ew-ev-form-pane" aria-label="Event Management Authentication">
                <div class="ew-ev-topbar">
                    <a href="${pageContext.request.contextPath}/" class="ew-ev-back-link">
                        &larr; All Modules
                    </a>
                    <span class="ew-ev-portal-label">
                        EVENT MANAGEMENT PORTAL
                    </span>
                </div>

                <div id="jsp-ev-status" role="alert" class="hidden mb-4 rounded-xl border px-3.5 py-2.5 text-xs font-semibold"></div>

                <!-- STATE A: WELCOME SCREEN -->
                <div id="jsp-ev-view-welcome" class="ew-ev-stage-panel">
                    <span class="ew-ev-welcome-pill">
                        &#10024; LIVE SHOWS &bull; PREMIERES &bull; AWARD NIGHTS
                    </span>
                    <h1 style="margin:0 0 10px;font-size:32px;font-weight:900;line-height:1.15;color:#060d1f;">Welcome Back</h1>
                    <p style="margin:0;font-size:14px;line-height:1.6;color:#24324a;">
                        Manage your entertainment journey with Entertainment World.
                    </p>
                    <div class="ew-ev-welcome-actions">
                        <button type="button" data-ev-switch="signin" class="ew-ev-btn-primary">
                            Sign In to Organizer Account
                        </button>
                        <button type="button" data-ev-switch="register" class="ew-ev-btn-secondary">
                            Register New Event Agency
                        </button>
                    </div>
                    <p style="margin:0;text-align:center;font-size:12px;line-height:1.5;color:#24324a;">
                        New organizer registrations are verified by Platform Admin before live ticket &amp; casting access.
                    </p>
                </div>

                <!-- STATE B: SIGN IN -->
                <div id="jsp-ev-view-signin" class="hidden ew-ev-stage-panel">
                    <h2 class="mb-1 text-2xl ew-ev-heading">Sign In</h2>
                    <p class="mb-5 text-xs ew-ev-subtext">Access your live event planner, venue bookings, and sponsor pitches.</p>

                    <form id="jsp-ev-signin-form" class="space-y-4">
                        <div>
                            <label class="ew-ev-label text-xs">Work Email</label>
                            <input id="jsp-ev-login-email" type="email" required placeholder="organizer@company.com"
                                class="ew-ev-field px-3.5 py-2.5 text-sm" />
                        </div>
                        <div>
                            <label class="ew-ev-label text-xs">Password</label>
                            <div class="relative">
                                <input id="jsp-ev-login-pw" type="password" required placeholder="Enter password"
                                    class="ew-ev-field px-3.5 py-2.5 pr-16 text-sm" />
                                <button type="button" id="jsp-ev-toggle-login-pw" class="ew-ev-link absolute right-3 top-1/2 -translate-y-1/2 text-xs">Show</button>
                            </div>
                        </div>
                        <div class="flex items-center justify-between text-xs">
                            <button type="button" id="jsp-ev-open-fp" class="ew-ev-link">Forgot password?</button>
                            <button type="button" data-ev-switch="register" class="ew-ev-link">Create account &rarr;</button>
                        </div>
                        <button type="submit" id="jsp-ev-login-btn" class="ew-ev-btn-primary">
                            Sign In &rarr;
                        </button>
                    </form>
                </div>

                <!-- STATE C: REGISTER -->
                <div id="jsp-ev-view-register" class="hidden ew-ev-stage-panel">
                    <h2 class="mb-1 text-2xl ew-ev-heading">Register Event Agency</h2>
                    <p class="mb-4 text-xs ew-ev-subtext">Submit agency details &amp; verification ID for Admin approval.</p>

                    <form id="jsp-ev-reg-form" class="space-y-3">
                        <div class="grid grid-cols-1 gap-3 sm:grid-cols-2">
                            <div>
                                <label class="ew-ev-label text-[11px]">Full Name *</label>
                                <input id="jsp-ev-reg-name" type="text" required placeholder="Meera Nair"
                                    class="ew-ev-field px-3 py-2 text-xs" />
                            </div>
                            <div>
                                <label class="ew-ev-label text-[11px]">Agency / Organization *</label>
                                <input id="jsp-ev-reg-org" type="text" required placeholder="Aura Live Events"
                                    class="ew-ev-field px-3 py-2 text-xs" />
                            </div>
                        </div>
                        <div>
                            <label class="ew-ev-label text-[11px]">Official Email *</label>
                            <input id="jsp-ev-reg-email" type="email" required placeholder="events@agency.com"
                                class="ew-ev-field px-3 py-2 text-xs" />
                        </div>
                        <div class="grid grid-cols-1 gap-3 sm:grid-cols-2">
                            <div>
                                <label class="ew-ev-label text-[11px]">Document Type *</label>
                                <select id="jsp-ev-reg-doctype" required class="ew-ev-field px-3 py-2 text-xs">
                                    <option value="">Select ID</option>
                                    <option value="GST_CERTIFICATE">GST Certificate</option>
                                    <option value="BUSINESS_LICENSE">Business License</option>
                                    <option value="PAN_CARD">PAN Card</option>
                                    <option value="INCORPORATION">Certificate of Incorporation</option>
                                </select>
                            </div>
                            <div>
                                <label class="ew-ev-label text-[11px]">Document Number *</label>
                                <input id="jsp-ev-reg-docnum" type="text" required placeholder="ID / Reg Number"
                                    class="ew-ev-field px-3 py-2 text-xs" />
                            </div>
                        </div>
                        <div>
                            <label class="ew-ev-label text-[11px]">Upload Verification Document (PDF / Image) *</label>
                            <input id="jsp-ev-reg-file" type="file" accept=".pdf,.png,.jpg,.jpeg" required
                                class="ew-ev-file-field" />
                        </div>
                        <div class="grid grid-cols-1 gap-3 sm:grid-cols-2">
                            <div>
                                <label class="ew-ev-label text-[11px]">Password *</label>
                                <input id="jsp-ev-reg-pw" type="password" required minlength="6" placeholder="Min 6 chars"
                                    class="ew-ev-field px-3 py-2 text-xs" />
                            </div>
                            <div>
                                <label class="ew-ev-label text-[11px]">Confirm Password *</label>
                                <input id="jsp-ev-reg-confirm" type="password" required placeholder="Repeat password"
                                    class="ew-ev-field px-3 py-2 text-xs" />
                            </div>
                        </div>
                        <div>
                            <label class="ew-ev-label text-[11px]">Referral Code (Optional)</label>
                            <input id="jsp-ev-reg-ref" type="text" placeholder="Optional invite code"
                                class="ew-ev-field px-3 py-2 text-xs" />
                        </div>
                        <button type="submit" id="jsp-ev-reg-btn" class="ew-ev-btn-primary">
                            Verify Email &amp; Submit Registration &rarr;
                        </button>
                        <div class="flex items-center justify-between pt-1 text-xs">
                            <button type="button" data-ev-switch="signin" class="ew-ev-link">&larr; Back to Sign In</button>
                            <button type="button" id="jsp-ev-open-terms" class="ew-ev-link">Terms &amp; Policy</button>
                        </div>
                    </form>
                </div>
            </section>

            <!-- ILLUSTRATION PANE (Light White-Blue Glass + 3D Rotating Ring + Entertainment World Brand Logo) -->
            <aside class="ew-ev-overlay-pane" aria-label="Entertainment Stage Showcase">
                <div class="ew-ev-deco is-a" aria-hidden="true"></div>
                <div class="ew-ev-deco is-b" aria-hidden="true"></div>
                <div class="relative z-10 my-auto flex flex-col items-center justify-center p-6 text-center">
                    <div class="ew-ev-logo-stage">
                        <div class="ew-ev-logo-ring" aria-hidden="true"></div>
                        <div class="ew-ev-brand-badge" aria-label="Entertainment World Brand Logo">
                            <svg width="34" height="34" viewBox="0 0 24 24" fill="#FDE047" stroke="#FFFFFF" stroke-width="1.2">
                                <polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/>
                            </svg>
                            <span style="font-size:10px;font-weight:900;letter-spacing:0.14em;">EW EVENTS</span>
                        </div>
                    </div>
                    <span class="ew-ev-overlay-pill">
                        &#9733; ENTERTAINMENT WORLD™
                    </span>
                    <h2 id="jsp-ev-art-title" class="ew-ev-overlay-title">Live Shows, Concerts &amp; Premieres</h2>
                    <p id="jsp-ev-art-desc" class="ew-ev-overlay-desc">
                        Book verified performers, lock shooting &amp; event venues, manage sound &amp; lighting vendors, and issue audience passes in one place.
                    </p>
                </div>
            </aside>
        </main>
        </div>
    </div>

    <!-- OTP Modal -->
    <div id="jsp-ev-otp-modal" class="hidden fixed inset-0 z-50 flex items-center justify-center bg-[#0B132B]/70 p-4 backdrop-blur-sm" role="dialog" aria-modal="true">
        <div class="ew-ev-modal-card w-full max-w-sm p-6">
            <h3 class="mb-1 text-lg ew-ev-heading">Verify Your Email</h3>
            <p id="jsp-ev-otp-msg" class="mb-4 text-xs ew-ev-subtext">Enter the 6-digit verification code sent to your email.</p>
            <form id="jsp-ev-otp-form" class="space-y-3">
                <input id="jsp-ev-otp-code" type="text" maxlength="6" required placeholder="Enter 6-digit OTP"
                    class="ew-ev-field px-4 py-2.5 text-center text-base font-bold tracking-widest" />
                <div class="flex gap-2">
                    <button type="button" id="jsp-ev-otp-cancel" class="ew-ev-modal-btn-cancel flex-1">Cancel</button>
                    <button type="submit" id="jsp-ev-otp-submit" class="ew-ev-modal-btn-primary flex-1">Verify &amp; Register</button>
                </div>
            </form>
        </div>
    </div>

    <!-- Forgot Password Modal -->
    <div id="jsp-ev-fp-modal" class="hidden fixed inset-0 z-50 flex items-center justify-center bg-[#0B132B]/70 p-4 backdrop-blur-sm" role="dialog" aria-modal="true">
        <div class="ew-ev-modal-card w-full max-w-sm p-6">
            <div class="mb-3 flex items-center justify-between">
                <h3 class="text-lg ew-ev-heading">Reset Password</h3>
                <button type="button" id="jsp-ev-fp-close" class="ew-ev-link text-xs">Close</button>
            </div>
            <p id="jsp-ev-fp-msg" class="hidden mb-3 text-xs font-semibold"></p>
            <div id="jsp-ev-fp-step1" class="space-y-3">
                <input id="jsp-ev-fp-email" type="email" placeholder="Registered email" class="ew-ev-field px-3.5 py-2 text-xs" />
                <button type="button" id="jsp-ev-fp-send" class="ew-ev-modal-btn-primary w-full">Send Reset OTP</button>
            </div>
            <div id="jsp-ev-fp-step2" class="hidden space-y-3">
                <input id="jsp-ev-fp-otp" type="text" placeholder="Enter OTP" class="ew-ev-field px-3.5 py-2 text-xs" />
                <button type="button" id="jsp-ev-fp-verify" class="ew-ev-modal-btn-primary w-full">Verify OTP</button>
            </div>
            <form id="jsp-ev-fp-step3" class="hidden space-y-3">
                <input id="jsp-ev-fp-newpw" type="password" minlength="6" placeholder="New password (min 6 chars)" class="ew-ev-field px-3.5 py-2 text-xs" />
                <button type="submit" class="ew-ev-modal-btn-primary w-full">Update Password</button>
            </form>
        </div>
    </div>

    <!-- Terms Modal -->
    <div id="jsp-ev-terms-modal" class="hidden fixed inset-0 z-50 flex items-center justify-center bg-[#0B132B]/70 p-4 backdrop-blur-sm" role="dialog" aria-modal="true">
        <div class="ew-ev-modal-card w-full max-w-md p-6">
            <h3 class="mb-2 text-lg ew-ev-heading">Organizer Terms &amp; Verification</h3>
            <p class="mb-4 text-xs leading-relaxed ew-ev-subtext">
                All Event Management agency accounts undergo document verification by the Entertainment World Admin team before publishing paid passes or booking talent.
            </p>
            <button type="button" id="jsp-ev-terms-close" class="ew-ev-modal-btn-primary w-full">Got It</button>
        </div>
    </div>

    <script src="${pageContext.request.contextPath}/js/ew-unified-rope-bg.js"></script>
    <script src="${pageContext.request.contextPath}/js/events-login-jsp.js"></script>
</body>
</html>
