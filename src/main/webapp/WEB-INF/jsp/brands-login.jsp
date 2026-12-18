<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <link rel="icon" type="image/png" href="/images/ew-logo.png">
    <title>Brand Promotions Login — Entertainment World</title>
    <link rel="stylesheet" href="/css/landing-login-theme.css?v=21">
    <link rel="stylesheet" href="/css/ew-site-chrome.css?v=3">
    <script src="/js/ew-site-chrome.js?v=2" defer></script>
</head>
<body data-role="BRAND" data-endpoint="/api/auth/brands" data-mode="document-verification">
    <main class="pro-auth-shell">
        <!-- Left Cinema Showcase Panel with Slideshow -->
        <aside class="pro-showcase" aria-label="Brand Promotions portal overview">
            <div class="pro-showcase-bg" aria-hidden="true"></div>
            <div class="pro-showcase-inner">
                <div class="pro-showcase-top">
                    <a href="/index.html" class="pro-back-pill">&larr; All Modules</a>
                    <div class="pro-brand-lockup">
                        <span class="pro-brand-logo" aria-hidden="true">
                            <img src="/images/ew-logo.png" alt="Entertainment World" class="ew-site-logo-img">
                        </span>
                        <div>
                            <span class="pro-brand-name">Entertainment World</span>
                            <span class="pro-brand-sub">BRAND PROMOTIONS PORTAL</span>
                        </div>
                    </div>
                </div>

                <!-- Slideshow Container -->
                <div class="pro-showcase-slideshow" id="brand-login-slideshow" aria-label="Brand Promotions features showcase">
                    <!-- Slide 1: Campaigns & Direct Hire -->
                    <div class="pro-slide active" data-slide="0">
                        <div class="pro-slide-bg" style="background-image: url('/images/vendor-slide-1.jpg');" aria-hidden="true"></div>
                        <div class="pro-slide-overlay"></div>
                        <div class="pro-slide-content">
                            <span class="pro-slide-tag">Campaigns &amp; Direct Hire</span>
                            <h2>Launch Ad Shoots, Review Pitches &amp; Hire Creators</h2>
                            <p>Post multi-slot campaigns, review Applicant Inbox pitches, and manage shoot coordinates seamlessly in one workspace.</p>
                            <div class="pro-slide-ctas">
                                <button type="button" class="pro-slide-cta primary" onclick="location.href='/brands-login.html?demo=direct-hire'">Try Direct Hire Demo</button>
                                <button type="button" class="pro-slide-cta secondary" onclick="location.href='/brands-login.html?demo=campaigns'">View Campaign Post</button>
                            </div>
                        </div>
                    </div>

                    <!-- Slide 2: Creators & Squads -->
                    <div class="pro-slide" data-slide="1">
                        <div class="pro-slide-bg" style="background-image: url('/images/vendor-slide-2.jpg');" aria-hidden="true"></div>
                        <div class="pro-slide-overlay"></div>
                        <div class="pro-slide-content">
                            <span class="pro-slide-tag">Creators &amp; Influencer Squads</span>
                            <h2>Discover Talent, Shortlist &amp; Build Influencer Teams</h2>
                            <p>Search verified actors and influencers, save shortlists to your Wishlist, and coordinate team group chats with real-time messaging.</p>
                            <div class="pro-slide-ctas">
                                <button type="button" class="pro-slide-cta primary" onclick="location.href='/brands-login.html?demo=talents'">Explore Creator Directory</button>
                                <button type="button" class="pro-slide-cta secondary" onclick="location.href='/brands-login.html?demo=team-builder'">Try Team Builder</button>
                            </div>
                        </div>
                    </div>

                    <!-- Slide 3: Escrow & Payments -->
                    <div class="pro-slide" data-slide="2">
                        <div class="pro-slide-bg" style="background-image: url('/images/vendor-slide-3.jpg');" aria-hidden="true"></div>
                        <div class="pro-slide-overlay"></div>
                        <div class="pro-slide-content">
                            <span class="pro-slide-tag">Razorpay Escrow &amp; 0% Commission</span>
                            <h2>Secure Payments, GST Invoices &amp; Brand Promo Videos</h2>
                            <p>Fund campaigns securely with Razorpay Checkout, download GST-compliant invoices, and showcase brand promotional reels.</p>
                            <div class="pro-slide-ctas">
                                <button type="button" class="pro-slide-cta primary" onclick="location.href='/brands-login.html?demo=billing'">View Payments Demo</button>
                                <button type="button" class="pro-slide-cta secondary" onclick="location.href='/brands-login.html?demo=subscription'">See Plans</button>
                            </div>
                        </div>
                    </div>

                    <!-- Slide 4: Analytics & Insights -->
                    <div class="pro-slide" data-slide="3">
                        <div class="pro-slide-bg" style="background-image: url('/images/tour/tour-step2.jpg');" aria-hidden="true"></div>
                        <div class="pro-slide-overlay"></div>
                        <div class="pro-slide-content">
                            <span class="pro-slide-tag">Analytics &amp; Audience Insights</span>
                            <h2>Track Campaign ROI, Engagement &amp; Creator Performance</h2>
                            <p>Monitor plan quotas, campaign reach, engagement rates, and audience demographics with real-time dashboards and exportable reports.</p>
                            <div class="pro-slide-ctas">
                                <button type="button" class="pro-slide-cta primary" onclick="location.href='/brands-login.html?demo=analytics'">View Analytics Demo</button>
                                <button type="button" class="pro-slide-cta secondary" onclick="location.href='/brands-login.html?demo=support'">Dedicated Support</button>
                            </div>
                        </div>
                    </div>

                    <!-- Navigation Arrows -->
                    <button type="button" id="slide-prev" class="pro-slide-nav pro-slide-prev" aria-label="Previous slide">&lsaquo;</button>
                    <button type="button" id="slide-next" class="pro-slide-nav pro-slide-next" aria-label="Next slide">&rsaquo;</button>

                    <!-- Slide Indicators -->
                    <div class="pro-slide-dots" id="slide-dots">
                        <button type="button" class="pro-slide-dot active" data-slide="0" aria-label="Slide 1: Campaigns & Direct Hire"></button>
                        <button type="button" class="pro-slide-dot" data-slide="1" aria-label="Slide 2: Creators & Squads"></button>
                        <button type="button" class="pro-slide-dot" data-slide="2" aria-label="Slide 3: Escrow & Payments"></button>
                        <button type="button" class="pro-slide-dot" data-slide="3" aria-label="Slide 4: Analytics & Insights"></button>
                    </div>
                </div>

                <!-- Video Tour Button (below slideshow) -->
                <button type="button" id="open-video-tour" class="pro-tour-card" style="margin-top: 24px;">
                    <img src="/images/tour/tour-step2.jpg" alt="Brand Promotions Video Tour preview" class="pro-tour-thumb">
                    <div class="pro-tour-card-text">
                        <span class="pro-tour-badge">VIDEO TOUR • 0:28</span>
                        <strong>Watch Brand Portal Tour</strong>
                        <span>See how Brands &amp; Creators collaborate</span>
                    </div>
                    <span class="pro-tour-play" aria-hidden="true">&#9654;</span>
                </button>
            </div>
        </aside>

        <!-- Right Auth Card -->
        <section class="pro-auth-pane">
            <section class="auth-card pro-auth-card" aria-labelledby="module-title">
                <div class="top-nav">
                    <div class="brand"><span class="logo"><img src="/images/ew-logo.png" alt="Entertainment World"></span>Entertainment World</div>
                    <a href="/index.html" class="link">&larr; All Modules</a>
                </div>
                <header class="pro-card-header">
                    <span class="pro-portal-pill">Brands &bull; Agencies &bull; D2C Marketers</span>
                    <h2 id="module-title">Sign in to your workspace</h2>
                    <p>Access your Brand Promotions Dashboard or register your brand.</p>
                </header>

                <div class="tab-bar" role="tablist" aria-label="Brand Promotions authentication">
                    <button type="button" id="tab-login" class="tab-btn active" role="tab" aria-selected="true" aria-controls="panel-login" data-tab="login">Sign In</button>
                    <button type="button" id="tab-register" class="tab-btn" role="tab" aria-selected="false" aria-controls="panel-register" data-tab="register">Sign Up</button>
                </div>

                <div id="status-banner" class="status-banner" role="alert" hidden></div>

                <form id="panel-login" class="auth-form" role="tabpanel" aria-labelledby="tab-login" novalidate>
                    <label class="ew-team-check">
                        <input type="checkbox" id="is-team-member-login">
                        <span>I am a Brand Team Member (No Sign Up required)</span>
                    </label>
                    <div id="team-member-login-note" class="ew-demo-box" hidden>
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
                    <div class="demo-credentials ew-demo-box">
                        <strong>Demo Brand Account:</strong><br>
                        Email: <code>brand@entertainmentworld.com</code><br>
                        Password: <code>brand123</code>
                    </div>
                    <button type="submit" class="submit-btn" id="login-submit">Sign In to Brand Dashboard</button>
                    <p class="terms-note">By signing in, you agree to the <button type="button" class="terms-link" data-open-terms>Terms &amp; Conditions</button>.</p>
                </form>

                <form id="panel-register" class="auth-form" role="tabpanel" aria-labelledby="tab-register" hidden novalidate>
                    <p style="margin: 0 0 4px; font-size: 0.78rem; color: #1e293b; font-weight: 600;">Fields marked with <span style="color: #8c1212; font-weight: 700;">*</span> are mandatory.</p>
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
                    <span class="demo-hint">Your verification document will be reviewed by Admin. You can sign in once approved.</span>
                    <div class="terms-row">
                        <input type="checkbox" id="register-terms" required>
                        <label for="register-terms">I have read and agree to the <button type="button" class="terms-link" data-open-terms>Terms &amp; Conditions</button> <span class="ew-req">*</span></label>
                    </div>
                    <button type="submit" class="submit-btn" id="register-submit">Submit for Admin Verification</button>
                    <p class="terms-note">By submitting, you agree to the <button type="button" class="terms-link" data-open-terms>Terms &amp; Conditions</button>.</p>
                </form>
            </section>
        </section>
    </main>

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

    <script src="/js/email-otp-verification.js?v=3"></script>
    <script src="/js/module-auth.js?v=7"></script>
    <script src="/js/forgot-password.js?v=1"></script>
    <script src="/js/ew-terms.js?v=2"></script>
    <script src="/js/brand-invite.js?v=1"></script>
    <script src="/js/ew-logo-lightbox.js?v=3"></script>
</body>
</html>