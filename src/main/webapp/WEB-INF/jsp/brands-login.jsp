<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Brand Promotions Login — Entertainment World</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/auth.css">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/brand-megaphone-jsp.css?v=3">
</head>
<body class="ew-br-mega-page" data-role="BRAND" data-endpoint="/api/auth/brands" data-mode="brand-simple">
    <div class="ew-mega-stage">
        <div id="ew-mega-layout" class="ew-mega-layout" data-mega="closed">
            <!-- LEFT SIDE: Large Shaking Red Handheld Loudspeaker -->
            <div class="ew-mega-unit">
                <div style="display:flex;align-items:center;gap:12px;margin-bottom:10px;">
                    <a href="${pageContext.request.contextPath}/" style="padding:6px 14px;border-radius:999px;background:rgba(255,255,255,0.85);border:1px solid #e2e8f0;color:#0f172a;font-size:12px;font-weight:700;text-decoration:none;">&larr; All Modules</a>
                    <span style="padding:5px 12px;border-radius:999px;background:#fef2f2;border:1px solid #fecaca;color:#b91c1c;font-size:11px;font-weight:800;letter-spacing:0.08em;">BRAND PROMOTIONS PORTAL</span>
                </div>

                <button type="button" id="ew-mega-login-btn" class="ew-mega-shake-wrap" aria-label="Click yellow loudspeaker to open Brand Login">
                    <!-- Transparent PNG Cutout: Woman Holding Yellow Loudspeaker -->
                    <img src="${pageContext.request.contextPath}/images/home/brand-woman-yellow-megaphone.png" alt="Woman holding yellow loudspeaker" class="ew-mega-cutout-img" />

                    <!-- Continuous Expanding Yellow Soundwave Rings -->
                    <div class="ew-sound-waves" aria-hidden="true">
                        <span class="ew-wave-arc w1"></span>
                        <span class="ew-wave-arc w2"></span>
                        <span class="ew-wave-arc w3"></span>
                    </div>
                </button>

                <p style="margin:10px 0 0;font-size:13px;font-weight:700;color:#b45309;text-align:center;">
                    Click the <strong>yellow loudspeaker</strong> to launch your Brand Portal!
                </p>
            </div>

            <!-- RIGHT SIDE: Crystal Glass Login Box (Emerges from Horn Sound Hole) -->
            <section class="ew-crystal-auth-pane" aria-label="Brand Promotions Crystal Login">
                <section class="auth-card pro-auth-card" aria-labelledby="module-title">
                    <header class="pro-card-header" style="margin-bottom:10px;">
                        <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;margin-bottom:6px;">
                            <span class="pro-portal-pill" style="background:rgba(225,29,72,0.12);color:#9f1239;border-color:rgba(225,29,72,0.28);">Brands &bull; Agencies &bull; D2C</span>
                            <button type="button" id="ew-mega-close-btn" style="padding:4px 10px;border-radius:999px;border:1px solid rgba(148,163,184,0.5);background:rgba(255,255,255,0.75);color:#334155;font-size:11px;font-weight:700;cursor:pointer;">&larr; Close</button>
                        </div>
                        <h2 id="module-title" style="margin:0 0 2px;font-size:1.35rem;color:#0f172a;">Brand Promotions Portal</h2>
                        <p id="module-subtitle" style="margin:0;font-size:12px;color:#475569;">Sign in or register your agency to launch campaigns.</p>
                    </header>

                    <div class="tab-bar" role="tablist" aria-label="Brand Promotions authentication">
                        <button type="button" id="tab-login" class="tab-btn active" role="tab" aria-selected="true" aria-controls="panel-login" data-tab="login">Sign In</button>
                        <button type="button" id="tab-register" class="tab-btn" role="tab" aria-selected="false" aria-controls="panel-register" data-tab="register">Sign Up</button>
                    </div>

                    <div id="status-banner" class="status-banner" role="alert" hidden></div>

                    <form id="panel-login" class="auth-form" role="tabpanel" aria-labelledby="tab-login" novalidate>
                        <label style="display:flex;align-items:center;gap:8px;padding:10px 12px;margin-bottom:12px;border-radius:8px;background:rgba(255,255,255,0.72);border:1px solid rgba(148,163,184,0.35);font-size:0.85rem;font-weight:600;cursor:pointer">
                            <input type="checkbox" id="is-team-member-login" style="width:auto;accent-color:#be123c">
                            <span>I am a Brand Team Member (No Sign Up required)</span>
                        </label>
                        <div id="team-member-login-note" hidden style="margin-bottom:12px;padding:10px 12px;border-radius:8px;background:#f0fdf4;border:1px solid #bbf7d0;color:#166534;font-size:0.82rem">
                            Team members added by your Brand Admin do not need to sign up. Enter your Official Email and Password below to sign in directly.
                        </div>
                        <div class="field-group">
                            <label for="login-email">Brand Email</label>
                            <input type="email" id="login-email" placeholder="team@yourbrand.com" autocomplete="email" required>
                        </div>
                        <div class="field-group">
                            <label for="login-password">Password</label>
                            <div class="password-wrapper">
                                <input type="password" id="login-password" placeholder="Enter password" autocomplete="current-password" required>
                                <button type="button" class="toggle-password" data-target="login-password" aria-label="Show password">Show</button>
                            </div>
                        </div>
                        <div class="demo-credentials" style="margin-top: 10px; padding: 10px; background: rgba(255, 251, 235, 0.85); border: 1px solid #fef3c7; border-radius: 8px; font-size: 0.8rem; color: #92400e;">
                            <strong>Demo Brand Account:</strong> <code>brand@entertainmentworld.com</code> / <code>brand123</code>
                        </div>
                        <button type="submit" class="submit-btn" id="login-submit">Sign In to Brand Dashboard</button>
                        <p class="terms-note">By signing in, you agree to the <button type="button" class="terms-link" data-open-terms>Terms &amp; Conditions</button>.</p>
                    </form>

                    <form id="panel-register" class="auth-form" role="tabpanel" aria-labelledby="tab-register" hidden novalidate>
                        <p style="margin: 0 0 4px; font-size: 0.78rem; color: #64748b;">Fields marked with <span style="color: #e11d48; font-weight: 700;">*</span> are mandatory.</p>
                        <div class="field-group">
                            <label for="register-name">Brand Manager / Contact Name <span style="color: #e11d48;">*</span></label>
                            <input type="text" id="register-name" placeholder="Full Name" autocomplete="name" required>
                        </div>
                        <div class="field-group">
                            <label for="register-org">Brand / Agency Name <span style="color: #e11d48;">*</span></label>
                            <input type="text" id="register-org" placeholder="Your Brand / Agency Name" autocomplete="organization" required>
                        </div>
                        <div class="field-group">
                            <label for="register-email">Brand Email <span style="color: #e11d48;">*</span></label>
                            <input type="email" id="register-email" placeholder="team@brand.com" autocomplete="email" required>
                        </div>
                        <div class="field-group">
                            <label for="register-phone">Mobile Number <span style="color: #e11d48;">*</span></label>
                            <input type="tel" id="register-phone" placeholder="+91 9876543210" autocomplete="tel" required>
                        </div>
                        <div class="field-group">
                            <label for="register-address">Company / Brand Address <span style="color: #e11d48;">*</span></label>
                            <input type="text" id="register-address" placeholder="Street, city, state, postal code" autocomplete="street-address" required>
                        </div>
                        <div class="field-row">
                            <div class="field-group">
                                <label for="register-doc-type">Document Type <span style="color: #e11d48;">*</span></label>
                                <select id="register-doc-type" required>
                                    <option value="">-- Select --</option>
                                    <option value="Brand Incorporation">Brand Incorporation</option>
                                    <option value="GST / Tax Certificate">GST / Tax Certificate</option>
                                    <option value="Agency Authorization Letter">Agency Authorization Letter</option>
                                </select>
                            </div>
                            <div class="field-group">
                                <label for="register-doc-number">Document Number <span style="color: #e11d48;">*</span></label>
                                <input type="text" id="register-doc-number" placeholder="BRND-2026-001" required>
                            </div>
                        </div>
                        <div class="field-group">
                            <label for="register-doc-file">Upload Verification Document (PDF / Image) <span style="color: #e11d48;">*</span></label>
                            <input type="file" id="register-doc-file" accept=".pdf,.png,.jpg,.jpeg" required>
                        </div>
                        <div class="field-row">
                            <div class="field-group">
                                <label for="register-password">Password <span style="color: #e11d48;">*</span></label>
                                <div class="password-wrapper">
                                    <input type="password" id="register-password" placeholder="Minimum 6 characters" autocomplete="new-password" required>
                                    <button type="button" class="toggle-password" data-target="register-password" aria-label="Show password">Show</button>
                                </div>
                            </div>
                            <div class="field-group">
                                <label for="register-confirm">Confirm Password <span style="color: #e11d48;">*</span></label>
                                <div class="password-wrapper">
                                    <input type="password" id="register-confirm" placeholder="Re-enter password" autocomplete="new-password" required>
                                    <button type="button" class="toggle-password" data-target="register-confirm" aria-label="Show password">Show</button>
                                </div>
                            </div>
                        </div>
                        <span class="demo-hint">No document checks or verification steps. Sign in as soon as your account is created.</span>
                        <button type="submit" class="submit-btn" id="register-submit">Submit for Admin Verification</button>
                        <p class="terms-note">By submitting, you agree to the <button type="button" class="terms-link" data-open-terms>Terms &amp; Conditions</button>.</p>
                    </form>
                </section>
            </section>
        </div>
    </div>

    <!-- Brand Promotions Video Tour Modal -->
    <div id="tour-modal" class="terms-modal" role="dialog" aria-modal="true" aria-labelledby="tour-modal-title" hidden>
        <div class="terms-modal-card tour-modal-card">
            <div class="terms-modal-header">
                <div>
                    <span class="tour-eyebrow">INTERACTIVE WALKTHROUGH</span>
                    <h2 id="tour-modal-title">Brand Promotions Video Tour</h2>
                </div>
                <button type="button" id="tour-modal-close" class="terms-modal-close" aria-label="Close Video Tour">&times;</button>
            </div>

            <div class="tour-player-stage">
                <div class="tour-stage-top">
                    <span id="tour-chapter-pill" class="tour-chapter-pill">Chapter 1 of 4</span>
                    <span id="tour-time-label" class="tour-time-label">00:00 / 00:28</span>
                </div>
                <div class="tour-video-wrap">
                    <canvas id="tour-canvas" width="1280" height="720" hidden></canvas>
                    <video id="tour-video" class="tour-video" autoplay muted playsinline></video>
                </div>
                <div id="tour-progress-track" class="tour-progress-track" title="Click to seek">
                    <div id="tour-progress-bar" class="tour-progress-bar" style="width: 0%;"></div>
                </div>
                <div class="tour-controls">
                    <div class="tour-controls-left">
                        <button type="button" id="tour-prev-btn" class="tour-ctrl-btn" aria-label="Previous chapter">&larr; Prev</button>
                        <button type="button" id="tour-play-btn" class="tour-ctrl-btn primary">Pause</button>
                        <button type="button" id="tour-next-btn" class="tour-ctrl-btn" aria-label="Next chapter">Next &rarr;</button>
                        <button type="button" id="tour-sound-btn" class="tour-ctrl-btn" aria-label="Toggle voiceover sound" aria-pressed="true">Sound: On</button>
                        <button type="button" id="tour-fullscreen-btn" class="tour-ctrl-btn" aria-label="Fullscreen video">Fullscreen</button>
                    </div>
                    <button type="button" id="tour-try-demo" class="tour-demo-btn">Go to Sign In</button>
                </div>
            </div>

            <div id="tour-chapters" class="tour-chapters"></div>
        </div>
    </div>

    <script>
        (() => {
            const layout = document.getElementById('ew-mega-layout');
            const loginBtn = document.getElementById('ew-mega-login-btn');
            const closeBtn = document.getElementById('ew-mega-close-btn');

            function openCrystalLogin() {
                if (layout) layout.setAttribute('data-mega', 'open');
                setTimeout(() => document.getElementById('login-email')?.focus(), 750);
            }
            function closeCrystalLogin() {
                if (layout) layout.setAttribute('data-mega', 'closed');
            }

            loginBtn?.addEventListener('click', openCrystalLogin);
            closeBtn?.addEventListener('click', closeCrystalLogin);
        })();
    </script>
    <script src="${pageContext.request.contextPath}/js/email-otp-verification.js?v=3"></script>
    <script src="${pageContext.request.contextPath}/js/module-auth.js?v=7"></script>
    <script src="${pageContext.request.contextPath}/js/forgot-password.js?v=1"></script>
    <script src="${pageContext.request.contextPath}/js/ew-terms.js?v=1"></script>
    <script src="${pageContext.request.contextPath}/js/brand-invite.js?v=1"></script>
    <script src="${pageContext.request.contextPath}/js/ew-unified-rope-bg.js?v=2"></script>
</body>
</html>
