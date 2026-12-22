<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <link rel="icon" type="image/png" href="/images/ew-logo.png">
    <title>Event Management Login — Entertainment World</title>
    <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&family=Unbounded:wght@800&display=swap" rel="stylesheet">
    <link rel="stylesheet" href="/css/landing-login-theme.css?v=21">
    <link rel="stylesheet" href="/css/ew-site-chrome.css?v=3">
    <script src="/js/ew-site-chrome.js?v=2" defer></script>
</head>
<body data-role="EVENT_MANAGEMENT" data-endpoint="/api/auth/events" data-mode="document-verification">
    <main class="pro-auth-shell">
        <!-- Left Cinema Showcase Panel (Matches Professional Login Design) -->
        <aside class="pro-showcase" aria-label="Event Management portal overview">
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
                            <span class="pro-brand-sub">EVENT MANAGEMENT PORTAL</span>
                        </div>
                    </div>
                </div>

                <div class="pro-showcase-copy">
                    <span class="pro-eyebrow">VERIFIED EVENT AGENCIES &amp; PRODUCERS</span>
                    <h1>Produce unforgettable <em>live experiences</em>.</h1>
                    <p>Manage live shows, premieres, award nights, celebrity invites, and production vendors from one unified command center.</p>

                    <div class="pro-highlights">
                        <div class="pro-highlight-item">
                            <span class="pro-hl-num">01</span>
                            <div>
                                <strong>Premieres, Award Nights &amp; Concerts</strong>
                                <span>Launch event listings, manage schedules &amp; allocate VIP passes</span>
                            </div>
                        </div>
                        <div class="pro-highlight-item">
                            <span class="pro-hl-num">02</span>
                            <div>
                                <strong>Verified Talent &amp; Celebrity Invites</strong>
                                <span>Invite actors, hosts &amp; influencers and track RSVPs in real time</span>
                            </div>
                        </div>
                        <div class="pro-highlight-item">
                            <span class="pro-hl-num">03</span>
                            <div>
                                <strong>Vendor &amp; Venue Coordination</strong>
                                <span>Source stage, lighting, sound &amp; catering partners with one workflow</span>
                            </div>
                        </div>
                    </div>
                </div>

                <button type="button" id="open-video-tour" class="pro-tour-card">
                    <img src="/images/tour/tour-step1.jpg" alt="Platform Video Tour preview" class="pro-tour-thumb">
                    <div class="pro-tour-card-text">
                        <span class="pro-tour-badge">VIDEO TOUR • 0:28</span>
                        <strong>Watch Event Management Tour</strong>
                        <span>See live event invites, vendors &amp; pass tools</span>
                    </div>
                    <span class="pro-tour-play" aria-hidden="true">&#9654;</span>
                </button>
            </div>
        </aside>

        <!-- Right Auth Card (Warm Cream & Crimson/Gold Theme Matching Professional Login) -->
        <section class="pro-auth-pane">
            <section class="auth-card pro-auth-card" aria-labelledby="module-title">
                <div class="top-nav">
                    <div class="brand"><span class="logo"><img src="/images/ew-logo.png" alt="Entertainment World"></span>Entertainment World</div>
                    <a href="/index.html" class="link">&larr; All Modules</a>
                </div>
                <header class="pro-card-header">
                    <span class="pro-portal-pill">Live Shows &bull; Premieres &bull; Award Nights</span>
                    <h2 id="module-title">Sign in to your agency</h2>
                    <p>Access your Event Management Dashboard or submit your agency for verification.</p>
                </header>

                <div class="tab-bar" role="tablist" aria-label="Event Management authentication">
                    <button type="button" id="tab-login" class="tab-btn active" role="tab" aria-selected="true" aria-controls="panel-login" data-tab="login">Sign In</button>
                    <button type="button" id="tab-register" class="tab-btn" role="tab" aria-selected="false" aria-controls="panel-register" data-tab="register">Register &amp; Verify</button>
                </div>

                <div id="status-banner" class="status-banner" role="alert" hidden></div>

                <form id="panel-login" class="auth-form" role="tabpanel" aria-labelledby="tab-login" novalidate>
                    <div class="field-group">
                        <label for="login-email">Event Agency Email</label>
                        <input type="email" id="login-email" placeholder="team@eventagency.com" autocomplete="email" required>
                    </div>
                    <div class="field-group">
                        <label for="login-password">Password</label>
                        <div class="password-wrapper">
                            <input type="password" id="login-password" placeholder="Enter password" autocomplete="current-password" required>
                            <button type="button" class="toggle-password" data-target="login-password" aria-label="Show password">Show</button>
                        </div>
                    </div>
                    <button type="submit" class="submit-btn" id="login-submit">Sign In to Event Management</button>
                    <p class="terms-note">
                        By signing in, you agree to Entertainment World's
                        <button type="button" class="terms-link" data-open-terms>Terms &amp; Conditions</button>.
                    </p>
                </form>

                <form id="panel-register" class="auth-form" role="tabpanel" aria-labelledby="tab-register" hidden novalidate>
                    <div class="field-group">
                        <label for="register-name">Event Organizer / Contact Name</label>
                        <input type="text" id="register-name" placeholder="Full Name" autocomplete="name" required>
                    </div>
                    <div class="field-group">
                        <label for="register-org">Event Management Company</label>
                        <input type="text" id="register-org" placeholder="Your Event Company Name" autocomplete="organization" required>
                    </div>
                    <div class="field-group">
                        <label for="register-email">Agency Email</label>
                        <input type="email" id="register-email" placeholder="team@events.com" autocomplete="email" required>
                    </div>
                    <div class="field-group">
                        <label for="register-phone">Mobile Number <span class="ew-req">*</span></label>
                        <input type="tel" id="register-phone" placeholder="+91 9876543210" autocomplete="tel" required>
                    </div>
                    <div class="field-row">
                        <div class="field-group">
                            <label for="register-doc-type">Document Type</label>
                            <select id="register-doc-type" required>
                                <option value="">-- Select --</option>
                                <option value="Event Management Permit">Event Management Permit</option>
                                <option value="Business License">Business License</option>
                                <option value="GST / Tax Certificate">GST / Tax Certificate</option>
                            </select>
                        </div>
                        <div class="field-group">
                            <label for="register-doc-number">Document Number</label>
                            <input type="text" id="register-doc-number" placeholder="EVT-2026-001" required>
                        </div>
                    </div>
                    <div class="field-group">
                        <label for="register-doc-file">Upload Verification Document (PDF / Image)</label>
                        <input type="file" id="register-doc-file" accept=".pdf,.png,.jpg,.jpeg" required>
                    </div>
                    <div class="field-group">
                        <label for="register-password">Password</label>
                        <div class="password-wrapper">
                            <input type="password" id="register-password" placeholder="Minimum 6 characters" autocomplete="new-password" required>
                            <button type="button" class="toggle-password" data-target="register-password" aria-label="Show password">Show</button>
                        </div>
                    </div>
                    <div class="field-group">
                        <label for="register-confirm">Confirm Password</label>
                        <div class="password-wrapper">
                            <input type="password" id="register-confirm" placeholder="Re-enter password" autocomplete="new-password" required>
                            <button type="button" class="toggle-password" data-target="register-confirm" aria-label="Show password">Show</button>
                        </div>
                    </div>
                    <div class="field-group">
                        <label for="register-referral-code">Referral Code (Optional)</label>
                        <input type="text" id="register-referral-code" placeholder="Enter referral code (e.g. EW-A1B2C3)" autocomplete="off">
                    </div>
                    <span class="demo-hint">Login is enabled after Admin verifies your submitted document.</span>
                    <div class="terms-row">
                        <input type="checkbox" id="register-terms" required>
                        <label for="register-terms">I have read and agree to the <button type="button" class="terms-link" data-open-terms>Terms &amp; Conditions</button> <span class="ew-req">*</span></label>
                    </div>
                    <button type="submit" class="submit-btn" id="register-submit">Submit for Admin Verification</button>
                </form>
            </section>
        </section>
    </main>
    <!-- Terms & Conditions Modal -->
    <div id="terms-modal" class="terms-modal" role="dialog" aria-modal="true" aria-labelledby="terms-modal-title" hidden>
        <div class="terms-modal-card">
            <div class="terms-modal-header">
                <h2 id="terms-modal-title">Event Management Portal — Terms &amp; Conditions</h2>
                <button type="button" id="terms-modal-close" class="terms-modal-close" aria-label="Close Terms and Conditions">&times;</button>
            </div>
            <div class="terms-modal-body">
                <p><strong>1. Agency Verification:</strong> Event organizers must submit valid business licenses, permits, or tax certificates for Admin verification before accessing the dashboard.</p>
                <p><strong>2. Event Listings &amp; Passes:</strong> Published event dates, venues, and ticket/pass allocations must be accurate and honored by the organizing agency.</p>
                <p><strong>3. Talent &amp; Vendor Conduct:</strong> All invitations and contracts with actors, influencers, and production vendors must remain professional and transparent.</p>
                <p><strong>4. Privacy &amp; Compliance:</strong> Submitted verification documents are used solely for identity and agency verification on Entertainment World.</p>
                <p><strong>5. Account Governance:</strong> Entertainment World reserves the right to suspend accounts that submit fraudulent documents or violate platform guidelines.</p>
            </div>
            <button type="button" id="terms-modal-accept" class="submit-btn">I Understand</button>
        </div>
    </div>

    <!-- Event Management Dashboard Video Tour Modal -->
    <div id="tour-modal" class="terms-modal" role="dialog" aria-modal="true" aria-labelledby="tour-modal-title" hidden>
        <div class="terms-modal-card tour-modal-card">
            <div class="terms-modal-header">
                <div>
                    <span class="tour-eyebrow">INTERACTIVE WALKTHROUGH</span>
                    <h2 id="tour-modal-title">Event Management Dashboard Video Tour</h2>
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
    <script src="/js/ew-logo-lightbox.js?v=3"></script>
</body>
</html>
