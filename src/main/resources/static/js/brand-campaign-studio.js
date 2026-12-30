(() => {
    'use strict';

    const dhSection = document.getElementById('page-direct-hire');
    if (!dhSection) return;

    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
    const inr = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');

    const state = {
        campaigns: [],
        uploadedBgUrl: '',
        activeCampaignId: null,
        activeCampaignBudget: 0,
        activeTab: 'ALL'
    };

    async function api(url, opts = {}) {
        const jwt = sessionStorage.getItem('ew_brand_jwt');
        const res = await fetch(url, {
            credentials: 'same-origin',
            ...opts,
            headers: {
                ...(opts.body instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
                ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}),
                ...(opts.headers || {})
            }
        });
        const text = await res.text();
        let data = null;
        try { data = text ? JSON.parse(text) : null; } catch (_) { data = text; }
        if (!res.ok) throw new Error((data && (data.message || data.error || data.detail)) || ('Request failed (' + res.status + ')'));
        return data;
    }

    function showToast(msg, isErr) {
        let el = document.getElementById('bcs-toast');
        if (!el) {
            el = document.createElement('div');
            el.id = 'bcs-toast';
            el.style.cssText = 'position:fixed;bottom:24px;right:24px;z-index:99999;padding:12px 18px;border-radius:12px;font-weight:700;font-size:13.5px;color:#fff;box-shadow:0 12px 28px rgba(15,23,42,.28);';
            document.body.appendChild(el);
        }
        el.textContent = msg;
        el.style.background = isErr ? '#b91c1c' : '#047857';
        el.style.display = 'block';
        clearTimeout(el._t);
        el._t = setTimeout(() => { el.style.display = 'none'; }, 4200);
    }

    function getScrimGradient(overlay) {
        if (overlay === 'medium70') return 'linear-gradient(180deg, rgba(15,23,42,0.55) 0%, rgba(15,23,42,0.70) 100%)';
        if (overlay === 'brandTint') return 'linear-gradient(180deg, rgba(136,19,55,0.68) 0%, rgba(15,23,42,0.88) 100%)';
        return 'linear-gradient(180deg, rgba(15,23,42,0.72) 0%, rgba(15,23,42,0.88) 100%)';
    }

    function isLightHexOrBg(bgType, bgVal, overlayOpacity) {
        const val = String(bgVal || '').trim().toLowerCase();
        if (bgType === 'image') {
            return Number(overlayOpacity ?? 55) < 30;
        }
        if (/^#[0-9a-f]{6}$/i.test(val)) {
            const r = parseInt(val.slice(1, 3), 16);
            const g = parseInt(val.slice(3, 5), 16);
            const b = parseInt(val.slice(5, 7), 16);
            return (0.299 * r + 0.587 * g + 0.114 * b) > 155;
        }
        if (val.includes('#faf6f0') || val.includes('#f1f5f9') || val.includes('#eef2ff') || val.includes('#ecfdf5') || val.includes('#fef3c7') || val.includes('#e0e7ff') || val.includes('#d1fae5')) {
            return true;
        }
        return false;
    }

    function resolveTextTheme(c) {
        const explicit = String(c.textTheme || 'auto').toLowerCase();
        if (explicit === 'dark') return 'dark';
        if (explicit === 'light') return 'light';
        if (String(c.layoutTemplate || '').toLowerCase() === 'spotlight') return 'light';
        const bgType = c.backgroundType || (c.backgroundImageUrl ? 'image' : 'gradient');
        const bgVal = c.backgroundValue || c.backgroundImageUrl || '';
        return isLightHexOrBg(bgType, bgVal, c.overlayOpacity ?? 55) ? 'dark' : 'light';
    }

    function buildCardBackgroundStyle(c) {
        const bgType = String(c.backgroundType || (c.backgroundImageUrl ? 'image' : 'gradient')).toLowerCase();
        const bgVal = String(c.backgroundValue || c.backgroundImageUrl || '').trim();
        const opacityPct = Math.max(0, Math.min(80, Number(c.overlayOpacity ?? (c.overlayDarkness === 'medium70' ? 45 : 58))));
        const alpha = (opacityPct / 100).toFixed(2);
        const template = String(c.layoutTemplate || 'editorial').toLowerCase();
        if (bgType === 'image' && (bgVal || c.backgroundImageUrl)) {
            const url = bgVal || c.backgroundImageUrl;
            const pos = esc(c.backgroundPosition || 'center');
            const zoom = Math.max(100, Math.min(160, Number(c.backgroundZoom || 100)));
            const size = zoom > 100 ? `${zoom}%` : 'cover';
            const scrim = template === 'spotlight'
                ? `linear-gradient(180deg, rgba(10,10,18,${Math.max(0.45, Number(alpha))}) 0%, rgba(15,12,24,0.88) 100%)`
                : `linear-gradient(180deg, rgba(15,23,42,${(Number(alpha) * 0.72).toFixed(2)}) 0%, rgba(15,23,42,${alpha}) 100%)`;
            return `background-image:${scrim}, url('${esc(url)}');background-size:${size};background-position:${pos};background-attachment:${esc(c.backgroundAttachment || 'scroll')};`;
        }
        if ((bgType === 'color' || bgType === 'gradient') && bgVal) {
            return `background:${bgVal};`;
        }
        if (template === 'spotlight') {
            return `background:linear-gradient(135deg,#0B0F19 0%,#1E1B4B 55%,#4C1D95 100%);`;
        }
        return `background:linear-gradient(135deg,#0B1120 0%,#1E1B4B 52%,#4C1D95 100%);`;
    }

    function fmtPreviewDate(raw) {
        if (!raw) return 'TBD';
        const d = new Date(String(raw) + (String(raw).length === 10 ? 'T00:00:00' : ''));
        if (Number.isNaN(d.getTime())) return String(raw);
        return d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
    }

    function formatWorkLocation(execMode, loc) {
        const mode = String(execMode || '');
        if (mode.includes('Hybrid')) return loc && loc !== 'Remote' ? `Hybrid • ${loc}` : 'Hybrid';
        if (mode.includes('On-Site') || mode.includes('Live Event')) return loc && loc !== 'Remote' ? `On-site • ${loc}` : 'On-site';
        if (mode.includes('Remote') || String(loc).toLowerCase() === 'remote') return 'Remote';
        return loc || 'Remote';
    }

    function renderLayeredCardHtml(c, isPreview = false, opts = {}) {
        const bgStyle = buildCardBackgroundStyle(c);
        const theme = resolveTextTheme(c);
        const isDarkText = theme === 'dark';
        const template = String(c.layoutTemplate || 'editorial').toLowerCase();
        const execLabel = c.executionMode === 'Others' && c.executionModeCustom ? c.executionModeCustom : (c.executionMode || 'Creator Sends Video (Remote / UGC)');
        const rawLoc = c.shootCity || c.location || c.locationCity || 'Remote';
        const workLoc = formatWorkLocation(execLabel, rawLoc);
        const fee = c.budgetPerTalent ?? c.budgetAmount ?? 0;
        const categoryLabel = c.shootType || 'Advertisement';
        const campaignTypeLabel = c.professionalTypes ? `${execLabel} • ${c.professionalTypes}` : execLabel;
        const dateRange = c.startDate || c.endDate
            ? `${fmtPreviewDate(c.startDate)} → ${fmtPreviewDate(c.endDate)}`
            : 'Dates TBD';
        const posterImg = String(c.backgroundImageUrl || (c.backgroundType === 'image' ? c.backgroundValue : '') || '').trim();

        const fg = isDarkText ? '#0F172A' : '#FFFFFF';
        const subFg = isDarkText ? '#334155' : 'rgba(226,232,240,0.92)';
        const mutedFg = isDarkText ? '#475569' : 'rgba(203,213,225,0.85)';
        const borderCol = isDarkText ? 'rgba(15,23,42,0.12)' : 'rgba(255,255,255,0.18)';
        const pillBg = isDarkText ? 'rgba(255,255,255,0.86)' : 'rgba(255,255,255,0.13)';
        const pillBorder = isDarkText ? 'rgba(15,23,42,0.14)' : 'rgba(255,255,255,0.24)';
        const badgeStyle = `display:inline-flex;align-items:center;gap:6px;padding:5px 12px;border-radius:999px;font-size:11px;font-weight:800;letter-spacing:.06em;text-transform:uppercase;color:${fg};background:${pillBg};border:1px solid ${pillBorder};backdrop-filter:blur(8px);-webkit-backdrop-filter:blur(8px);`;

        const decorHtml = `
            <div aria-hidden="true" style="position:absolute;top:-48px;right:-42px;width:180px;height:180px;border-radius:50%;background:radial-gradient(circle,rgba(168,85,247,0.34) 0%,rgba(99,102,241,0.08) 60%,transparent 75%);pointer-events:none;"></div>
            <div aria-hidden="true" style="position:absolute;bottom:-56px;left:-36px;width:160px;height:160px;border-radius:50%;background:radial-gradient(circle,rgba(56,189,248,0.22) 0%,transparent 70%);pointer-events:none;"></div>
            <div aria-hidden="true" style="position:absolute;top:16px;right:18px;width:54px;height:54px;border-radius:14px;border:1px solid ${isDarkText ? 'rgba(15,23,42,0.08)' : 'rgba(255,255,255,0.1)'};transform:rotate(14deg);pointer-events:none;"></div>
        `;

        const posterThumbHtml = posterImg ? `
            <div style="width:100%;height:132px;border-radius:14px;overflow:hidden;border:1px solid ${borderCol};position:relative;z-index:1;background:#0f172a;">
                <img src="${esc(posterImg)}" alt="Campaign poster" style="width:100%;height:100%;object-fit:cover;object-position:${esc(c.backgroundPosition || 'center')};display:block;">
                <div style="position:absolute;inset:0;background:linear-gradient(180deg,transparent 35%,rgba(11,17,32,0.55) 100%);pointer-events:none;"></div>
            </div>
        ` : '';

        const ctaBtnStyle = isDarkText
            ? 'display:inline-flex;align-items:center;justify-content:center;gap:8px;width:100%;padding:11px 18px;border-radius:999px;border:0;background:#0F172A;color:#FFFFFF;font-size:13px;font-weight:800;letter-spacing:.01em;cursor:pointer;box-shadow:0 8px 20px rgba(15,23,42,0.18);transition:transform .15s ease,box-shadow .15s ease;'
            : 'display:inline-flex;align-items:center;justify-content:center;gap:8px;width:100%;padding:11px 18px;border-radius:999px;border:0;background:#FFFFFF;color:#0F172A;font-size:13px;font-weight:800;letter-spacing:.01em;cursor:pointer;box-shadow:0 8px 22px rgba(15,23,42,0.24);transition:transform .15s ease,box-shadow .15s ease;';

        const footerActions = isPreview
            ? `<button type="button" class="cp-preview-cta-btn" style="${ctaBtnStyle}" onmouseover="this.style.transform='translateY(-1px)'" onmouseout="this.style.transform='none'" onclick="document.getElementById('campaignForm')?.scrollIntoView({behavior:'smooth',block:'nearest'})">View Campaign Details →</button>`
            : (opts.actionsHtml || `
                <div style="display:flex;gap:8px;flex-wrap:wrap;width:100%;">
                    <button type="button" class="button secondary bcs-edit-btn" data-id="${esc(c.id)}" style="flex:1;padding:8px 12px;font-size:12px;background:rgba(255,255,255,0.92);color:#0f172a;border:1px solid rgba(15,23,42,0.12);border-radius:999px;font-weight:700;">✎ Edit</button>
                    <button type="button" class="button bcs-applicants-btn" data-id="${esc(c.id)}" data-title="${esc(c.title)}" data-budget="${esc(fee)}" style="flex:1.4;padding:8px 12px;font-size:12px;background:#FFFFFF;color:#0F172A;border-radius:999px;font-weight:800;">View Campaign Details →</button>
                </div>`);

        const titleSize = template === 'spotlight' ? '23px' : '22px';
        const titleFont = template === 'editorial' ? "Georgia,'Times New Roman',serif" : 'inherit';

        return `
            <article style="${bgStyle}border-radius:20px;padding:22px;color:${fg};min-height:280px;display:flex;flex-direction:column;justify-content:space-between;gap:14px;border:1px solid ${template === 'spotlight' ? 'rgba(251,191,36,0.36)' : borderCol};box-shadow:0 18px 40px rgba(15,23,42,0.22);position:relative;overflow:hidden;box-sizing:border-box;">
                ${decorHtml}
                <div style="position:relative;z-index:1;display:flex;flex-direction:column;gap:12px;">
                    <!-- 1. Campaign Category Badge -->
                    <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap;">
                        <span style="${badgeStyle}">✦ Brand Campaign &bull; ${esc(categoryLabel)}</span>
                        ${(() => {
                            const tg = String(c.targetGender || 'ALL').toUpperCase();
                            if (tg === 'FEMALE') return `<span style="${badgeStyle}">♀ Female Only</span>`;
                            if (tg === 'MALE') return `<span style="${badgeStyle}">♂ Male Only</span>`;
                            if (tg === 'OTHER') return `<span style="${badgeStyle}">⚧ Other / Non-Binary</span>`;
                            return '';
                        })()}
                        ${template === 'spotlight' ? `<span style="font-size:10.5px;font-weight:800;letter-spacing:.12em;color:#FBBF24;text-transform:uppercase;">★ Featured</span>` : ''}
                    </div>

                    ${posterThumbHtml}

                    <!-- 2. Campaign Title -->
                    <h3 style="margin:0;font-family:${titleFont};font-size:${titleSize};line-height:1.22;font-weight:800;color:${fg} !important;word-break:break-word;">${esc(c.title || 'Untitled Brand Campaign')}</h3>
                    ${(() => {
                        const pn = String(c.productName || '').trim();
                        return pn ? `<div style="display:inline-flex;align-items:center;gap:6px;align-self:flex-start;padding:4px 10px;border-radius:999px;background:${pillBg};border:1px solid ${pillBorder};font-size:11.5px;font-weight:700;color:${fg};">Product: ${esc(pn)}</div>` : '';
                    })()}

                    <!-- 3. Deliverables -->
                    <div style="padding:9px 12px;border-radius:12px;background:${pillBg};border:1px solid ${pillBorder};font-size:12.5px;color:${subFg};line-height:1.45;">
                        <span style="font-size:10.5px;font-weight:800;letter-spacing:.08em;text-transform:uppercase;color:${mutedFg};display:block;margin-bottom:2px;">Deliverables</span>
                        <strong style="color:${fg};font-weight:700;">${esc(c.deliverables || 'Reels, Stories, Photos, Videos')}</strong>
                    </div>

                    <!-- 4-7. Budget, Dates, Work Location, Campaign Type -->
                    <div style="display:grid;gap:7px;font-size:12.5px;color:${subFg};">
                        <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                            <span style="font-size:14px;line-height:1;">💰</span>
                            <span><strong style="color:${fg};font-size:14px;">${inr(fee)}</strong> <span style="color:${mutedFg};">/ talent</span></span>
                        </div>
                        <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                            <span style="font-size:14px;line-height:1;">📅</span>
                            <span>${esc(dateRange)}</span>
                        </div>
                        <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                            <span style="font-size:14px;line-height:1;">📍</span>
                            <span>${esc(workLoc)}</span>
                        </div>
                        <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                            <span style="font-size:14px;line-height:1;">🎬</span>
                            <span style="color:${mutedFg};">Type: <strong style="color:${fg};font-weight:700;">${esc(campaignTypeLabel)}</strong></span>
                        </div>
                    </div>
                </div>

                <!-- Call-to-Action Button -->
                <div style="position:relative;z-index:1;padding-top:10px;border-top:1px solid ${borderCol};">
                    ${footerActions}
                </div>
            </article>
        `;
    }

    window.EWCampaignCardRenderer = {
        render: renderLayeredCardHtml,
        resolveTextTheme,
        buildCardBackgroundStyle
    };

    function injectStudioContainers() {
        if (document.getElementById('bcs-studio-grid')) return;
        const wrap = document.createElement('div');
        wrap.style.marginTop = '26px';
        wrap.innerHTML = `
            <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:12px;">
                <div>
                    <h2 style="margin:0;font-size:20px;">Layered Campaign Posts</h2>
                    <div class="muted" style="font-size:13px;">Custom background image cards with frosted glassmorphism badges. Private Maps Pin &amp; Call Sheet stay hidden until hired.</div>
                </div>
                <button type="button" id="bcs-refresh-btn" class="button secondary" style="padding:7px 12px;font-size:12.5px;">Refresh Campaigns</button>
            </div>
            <div id="bcs-studio-grid" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(320px,1fr));gap:16px;"></div>

            <!-- Campaign Post Creation Modal -->
            <div id="bcs-create-modal" class="dh-modal-overlay" hidden>
                <div class="dh-modal-card" style="max-width:960px;width:96%;max-height:92vh;overflow-y:auto;padding:24px;border-radius:18px;background:#fff;box-shadow:0 24px 60px rgba(15,23,42,.28);">
                    <div style="display:flex;justify-content:space-between;align-items:center;border-bottom:1px solid #e5e7eb;padding-bottom:12px;margin-bottom:16px;">
                        <div>
                            <div class="eyebrow" style="margin-bottom:2px;">CAMPAIGN POST STUDIO</div>
                            <h2 style="margin:0;font-size:20px;">Create Layered Campaign Post</h2>
                        </div>
                        <button type="button" class="button secondary" data-close-bcs="bcs-create-modal">✕</button>
                    </div>
                    <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(320px,1fr));gap:20px;align-items:start;">
                        <form id="bcs-create-form" style="display:flex;flex-direction:column;gap:12px;">
                            <label class="field">Project Title *<input id="bcs-title" required placeholder="e.g., Summer Hydration Reel Campaign"></label>
                            <div class="form-grid">
                                <label class="field">Background Image (JPG, PNG, WebP, max 5MB)
                                    <input id="bcs-bg-file" type="file" accept=".jpg,.jpeg,.png,.webp,image/jpeg,image/png,image/webp">
                                </label>
                                <label class="field">Background Behavior
                                    <select id="bcs-bg-attach">
                                        <option value="scroll">Standard Scroll (scroll)</option>
                                        <option value="fixed">Fixed / Parallax Background (fixed)</option>
                                    </select>
                                </label>
                                <label class="field">Overlay Darkness
                                    <select id="bcs-overlay">
                                        <option value="dark85">Dark (85%)</option>
                                        <option value="medium70">Medium (70%)</option>
                                        <option value="brandTint">Brand Tint</option>
                                    </select>
                                </label>
                                <label class="field">Budget per Talent (₹) *<input id="bcs-budget" type="number" min="0" value="15000" required></label>
                            </div>

                            <label class="field">Execution Mode *
                                <select id="bcs-exec-mode" required>
                                    <option value="Creator Sends Video (Remote / UGC)">Creator Sends Video (Remote / UGC)</option>
                                    <option value="Creator Comes to Location (On-Site Shoot)">Creator Comes to Location (On-Site Shoot)</option>
                                    <option value="Hybrid (On-Site Shoot + Remote Video Delivery)">Hybrid (On-Site Shoot + Remote Video Delivery)</option>
                                    <option value="Live Event / Brand Appearance">Live Event / Brand Appearance</option>
                                    <option value="Others">Others</option>
                                </select>
                            </label>
                            <input id="bcs-exec-custom" placeholder="Please specify..." hidden style="padding:9px 12px;border:1px solid #cbd5e1;border-radius:10px;">
                            <div id="bcs-exec-others-checks" hidden style="display:flex;gap:14px;flex-wrap:wrap;font-size:12.5px;">
                                <label><input type="checkbox" id="bcs-inc-loc"> Include Location &amp; Maps Pin</label>
                                <label><input type="checkbox" id="bcs-req-vid" checked> Require Video / File Submission</label>
                            </div>

                            <div class="form-grid">
                                <label class="field">Project Type
                                    <select id="bcs-proj-type">
                                        <option value="Brand Ad">Brand Ad</option>
                                        <option value="UGC Reel">UGC Reel</option>
                                        <option value="Product Launch">Product Launch</option>
                                        <option value="Event Coverage">Event Coverage</option>
                                        <option value="Others">Others</option>
                                    </select>
                                </label>
                                <label class="field">Professional Type
                                    <select id="bcs-pro-type">
                                        <option value="Influencer / Creator">Influencer / Creator</option>
                                        <option value="Actor / Model">Actor / Model</option>
                                        <option value="Videographer / Editor">Videographer / Editor</option>
                                        <option value="Anchor / Host">Anchor / Host</option>
                                        <option value="Others">Others</option>
                                    </select>
                                </label>
                                <label class="field">Target Gender
                                    <select id="bcs-target-gender">
                                        <option value="ALL">All Genders</option>
                                        <option value="FEMALE">Female Only</option>
                                        <option value="MALE">Male Only</option>
                                        <option value="OTHER">Other / Non-Binary</option>
                                    </select>
                                </label>
                            </div>
                            <input id="bcs-proj-custom" placeholder="Please specify Project Type..." hidden style="padding:9px 12px;border:1px solid #cbd5e1;border-radius:10px;">
                            <input id="bcs-pro-custom" placeholder="Please specify Professional Type..." hidden style="padding:9px 12px;border:1px solid #cbd5e1;border-radius:10px;">

                            <label class="field">Specific Deliverables
                                <select id="bcs-deliverables">
                                    <option value="1 Reel + 2 Stories">1 Reel + 2 Stories</option>
                                    <option value="30s Commercial Video">30s Commercial Video</option>
                                    <option value="Full Day On-Site Shoot">Full Day On-Site Shoot</option>
                                    <option value="Live Appearance + 3 Reels">Live Appearance + 3 Reels</option>
                                    <option value="Others">Others</option>
                                </select>
                            </label>
                            <input id="bcs-deliv-custom" placeholder="Please specify Deliverables..." hidden style="padding:9px 12px;border:1px solid #cbd5e1;border-radius:10px;">

                            <div id="bcs-video-specs" style="padding:12px;border-radius:12px;background:#f8fafc;border:1px solid #e2e8f0;display:flex;flex-direction:column;gap:8px;">
                                <strong style="font-size:12.5px;">Video Delivery Specs</strong>
                                <div class="form-grid">
                                    <label class="field">Aspect Ratio<input id="bcs-vid-ratio" value="9:16 Vertical"></label>
                                    <label class="field">Max Duration<input id="bcs-vid-dur" value="60 seconds"></label>
                                </div>
                                <label class="field">Script / Brief<textarea id="bcs-vid-brief" rows="2" placeholder="Hook in first 3 seconds, show product label clearly..."></textarea></label>
                            </div>

                            <div id="bcs-location-specs" hidden style="padding:12px;border-radius:12px;background:#fff1f2;border:1px solid #fecdd3;display:flex;flex-direction:column;gap:8px;">
                                <strong style="font-size:12.5px;">On-Site Location &amp; Private Shoot Coordinates</strong>
                                <label class="field">Campaign Location *<input id="bcs-location" placeholder="e.g., Indiranagar, Bengaluru"></label>
                                <label class="field">Google Maps Location Pin URL (Private until Hired)<input id="bcs-maps-pin" placeholder="https://maps.google.com/?q=..."></label>
                                <label class="field">Call Sheet &amp; Shoot Instructions (Private until Hired)<textarea id="bcs-callsheet" rows="2" placeholder="Report at 9:00 AM, Gate 2..."></textarea></label>
                            </div>

                            <div class="form-grid">
                                <label class="field">Start Date<input id="bcs-start" type="date"></label>
                                <label class="field">End Date<input id="bcs-end" type="date"></label>
                            </div>
                            <button type="submit" class="button" style="margin-top:6px;">Publish Campaign Post</button>
                        </form>

                        <div>
                            <div style="font-size:12px;font-weight:800;letter-spacing:.08em;color:#64748b;margin-bottom:8px;">LIVE CARD PREVIEW</div>
                            <div id="bcs-live-preview"></div>
                        </div>
                    </div>
                </div>
            </div>

            <!-- Creator Apply Modal -->
            <div id="bcs-apply-modal" class="dh-modal-overlay" hidden>
                <div class="dh-modal-card" style="max-width:480px;width:95%;padding:24px;border-radius:18px;background:#fff;box-shadow:0 24px 60px rgba(15,23,42,.28);">
                    <div style="display:flex;justify-content:space-between;align-items:center;border-bottom:1px solid #e5e7eb;padding-bottom:10px;margin-bottom:14px;">
                        <h2 id="bcs-apply-title" style="margin:0;font-size:18px;">Apply to Campaign</h2>
                        <button type="button" class="button secondary" data-close-bcs="bcs-apply-modal">✕</button>
                    </div>
                    <form id="bcs-apply-form" style="display:flex;flex-direction:column;gap:12px;">
                        <input type="hidden" id="bcs-apply-cid">
                        <label class="field">Concept Pitch *<textarea id="bcs-apply-pitch" rows="3" required placeholder="Describe your creative angle for this campaign..."></textarea></label>
                        <label class="field">Sample Video / Portfolio URL *<input id="bcs-apply-url" type="url" required placeholder="https://..."></label>
                        <label class="field">Proposed Quote (₹) *<input id="bcs-apply-quote" type="number" min="0" required value="15000"></label>
                        <label style="display:flex;align-items:center;gap:8px;font-size:12.5px;font-weight:600;">
                            <input type="checkbox" id="bcs-apply-avail" required checked> I confirm my availability for the campaign dates.
                        </label>
                        <button type="submit" class="button">Submit Application</button>
                    </form>
                </div>
            </div>

            <!-- Brand Shortlisting Drawer -->
            <div id="bcs-applicants-drawer" class="dh-modal-overlay" hidden>
                <div class="dh-modal-card" style="max-width:680px;width:95%;max-height:90vh;overflow-y:auto;padding:24px;border-radius:18px;background:#fff;box-shadow:0 24px 60px rgba(15,23,42,.28);">
                    <div style="display:flex;justify-content:space-between;align-items:center;border-bottom:1px solid #e5e7eb;padding-bottom:10px;margin-bottom:14px;">
                        <div>
                            <div class="eyebrow" style="margin-bottom:2px;">CREATOR SHORTLISTING PIPELINE</div>
                            <h2 id="bcs-drawer-title" style="margin:0;font-size:18px;">Campaign Applicants</h2>
                        </div>
                        <button type="button" class="button secondary" data-close-bcs="bcs-applicants-drawer">✕</button>
                    </div>
                    <div style="display:flex;gap:8px;margin-bottom:14px;flex-wrap:wrap;">
                        <button type="button" class="button bcs-tab-btn" data-tab="ALL">All Applicants</button>
                        <button type="button" class="button secondary bcs-tab-btn" data-tab="SHORTLISTED">Shortlisted</button>
                        <button type="button" class="button secondary bcs-tab-btn" data-tab="HIRED">Hired</button>
                        <button type="button" class="button secondary bcs-tab-btn" data-tab="DECLINED">Declined</button>
                    </div>
                    <div id="bcs-applicants-list" style="display:flex;flex-direction:column;gap:10px;"></div>
                </div>
            </div>
        `;
        dhSection.appendChild(wrap);
        // Ensure modals/drawers are mounted on document.body so they work even when #page-direct-hire is hidden
        ['bcs-create-modal', 'bcs-apply-modal', 'bcs-applicants-drawer'].forEach((id) => {
            const el = document.getElementById(id);
            if (el && el.parentElement !== document.body) {
                document.body.appendChild(el);
            }
        });
    }

    function updateDynamicFormAndPreview() {
        const mode = document.getElementById('bcs-exec-mode')?.value || 'Creator Sends Video (Remote / UGC)';
        const isOthersMode = mode === 'Others';
        const isRemote = mode.includes('Creator Sends Video');
        const isHybrid = mode.includes('Hybrid');
        const isOnSite = mode.includes('On-Site Shoot') || mode.includes('Live Event');

        document.getElementById('bcs-exec-custom').hidden = !isOthersMode;
        document.getElementById('bcs-exec-others-checks').hidden = !isOthersMode;

        const showLoc = isOnSite || isHybrid || (isOthersMode && document.getElementById('bcs-inc-loc')?.checked);
        const showVid = isRemote || isHybrid || (isOthersMode && document.getElementById('bcs-req-vid')?.checked);

        document.getElementById('bcs-location-specs').hidden = !showLoc;
        document.getElementById('bcs-video-specs').hidden = !showVid;

        const projType = document.getElementById('bcs-proj-type')?.value || 'Brand Ad';
        const proType = document.getElementById('bcs-pro-type')?.value || 'Influencer / Creator';
        const deliv = document.getElementById('bcs-deliverables')?.value || '1 Reel + 2 Stories';
        document.getElementById('bcs-proj-custom').hidden = projType !== 'Others';
        document.getElementById('bcs-pro-custom').hidden = proType !== 'Others';
        document.getElementById('bcs-deliv-custom').hidden = deliv !== 'Others';

        const previewBox = document.getElementById('bcs-live-preview');
        if (previewBox) {
            previewBox.innerHTML = renderLayeredCardHtml({
                title: document.getElementById('bcs-title')?.value || 'Summer Hydration Reel Campaign',
                backgroundImageUrl: state.uploadedBgUrl,
                backgroundAttachment: document.getElementById('bcs-bg-attach')?.value || 'scroll',
                overlayDarkness: document.getElementById('bcs-overlay')?.value || 'dark85',
                executionMode: mode,
                executionModeCustom: document.getElementById('bcs-exec-custom')?.value || '',
                shootType: projType === 'Others' ? (document.getElementById('bcs-proj-custom')?.value || 'Others') : projType,
                targetGender: document.getElementById('bcs-target-gender')?.value || 'ALL',
                deliverables: deliv === 'Others' ? (document.getElementById('bcs-deliv-custom')?.value || 'Others') : deliv,
                budgetPerTalent: Number(document.getElementById('bcs-budget')?.value || 15000),
                location: showLoc ? (document.getElementById('bcs-location')?.value || 'Bengaluru') : 'Remote',
                startDate: document.getElementById('bcs-start')?.value || '2026-12-20',
                endDate: document.getElementById('bcs-end')?.value || '2026-12-25'
            }, true);
        }
    }

    async function loadStudioCampaigns() {
        const grid = document.getElementById('bcs-studio-grid');
        if (!grid) return;
        try {
            const rows = await api('/api/v1/brand/campaigns/studio');
            state.campaigns = Array.isArray(rows) ? rows : [];
            grid.innerHTML = state.campaigns.length
                ? state.campaigns.map(c => renderLayeredCardHtml(c, false)).join('')
                : '<div class="empty">No layered campaign posts yet. Click "+ New Campaign Post" above to create one.</div>';
        } catch (err) {
            grid.innerHTML = `<div class="empty">${esc(err.message)}</div>`;
        }
    }

    function resolveApplicantQuote(p) {
        const candidates = [
            p?.quoteAmount,
            p?.quoteInr,
            p?.quote,
            p?.proposedQuote,
            p?.proposedQuoteInr,
            p?.campaignBudget,
            state.activeCampaignBudget,
            state.campaigns.find(c => String(c.id) === String(p?.campaignId ?? state.activeCampaignId))?.budgetPerTalent
        ];
        for (const val of candidates) {
            const num = Number(val);
            if (Number.isFinite(num) && num > 0) return num;
        }
        return 0;
    }

    async function loadApplicants() {
        const box = document.getElementById('bcs-applicants-list');
        if (!box || !state.activeCampaignId) return;
        try {
            const rows = await api(`/api/v1/brand/campaigns/${state.activeCampaignId}/applicants?tab=${state.activeTab}`);
            box.innerHTML = rows.length ? rows.map(p => {
                const st = String(p.status || '').toUpperCase();
                let actionsHtml = '';
                if (st === 'HIRED' || st === 'ACCEPTED') {
                    actionsHtml = '<span style="color:#047857;font-weight:700;font-size:12.5px;">✓ Hired</span>';
                } else if (st === 'DECLINED') {
                    actionsHtml = '<span style="color:#b91c1c;font-weight:700;font-size:12.5px;">✕ Declined</span>';
                } else {
                    actionsHtml = `
                        ${(st === 'APPLIED' || st === 'PENDING' || st === 'SUBMITTED') ? `<button type="button" class="button secondary bcs-shortlist-btn" data-pid="${esc(p.id)}">Shortlist</button>` : ''}
                        <button type="button" class="button secondary bcs-decline-btn" data-pid="${esc(p.id)}" style="color:#b91c1c;border-color:#fecaca;background:#fef2f2;">Decline</button>
                        <button type="button" class="button bcs-hire-btn" data-pid="${esc(p.id)}">Hire &amp; Send Contract</button>
                    `;
                }
                return `
                <div style="border:1px solid #e2e8f0;border-radius:12px;padding:12px;background:#f8fafc;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;">
                    <div>
                        <strong>${esc(p.applicantName)}</strong> <span class="muted" style="font-size:12px;">(${esc(p.applicantRole)} · ${esc(p.status)})</span>
                        <div style="font-size:12.5px;color:#334155;margin-top:3px;">${esc(p.pitchMessage || '')}</div>
                        <div style="font-size:12px;margin-top:4px;">Quote: <strong>${inr(resolveApplicantQuote(p))}</strong> ${p.portfolioUrl ? `· <a href="${esc(p.portfolioUrl)}" target="_blank" style="color:#be123c;">Sample / Portfolio</a>` : ''}</div>
                    </div>
                    <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
                        ${actionsHtml}
                    </div>
                </div>
            `;
            }).join('') : `<div class="empty">No applicants in ${state.activeTab} tab.</div>`;
        } catch (err) {
            box.innerHTML = `<div class="empty">${esc(err.message)}</div>`;
        }
    }

    injectStudioContainers();

    document.getElementById('dhNewCampaignPostBtn')?.addEventListener('click', () => {
        document.getElementById('bcs-create-modal').hidden = false;
        updateDynamicFormAndPreview();
    });

    document.getElementById('bcs-bg-file')?.addEventListener('change', async (e) => {
        const file = e.target.files?.[0];
        if (!file) return;
        if (file.size > 5 * 1024 * 1024) {
            showToast('Image must be 5MB or smaller.', true);
            e.target.value = '';
            return;
        }
        const fd = new FormData();
        fd.append('file', file);
        try {
            const res = await api('/api/v1/brand/campaigns/upload-bg', { method: 'POST', body: fd });
            state.uploadedBgUrl = res.imageUrl || '';
            updateDynamicFormAndPreview();
            showToast('Background image uploaded!');
        } catch (err) { showToast(err.message, true); }
    });

    ['bcs-title', 'bcs-bg-attach', 'bcs-overlay', 'bcs-budget', 'bcs-exec-mode', 'bcs-exec-custom',
     'bcs-inc-loc', 'bcs-req-vid', 'bcs-proj-type', 'bcs-proj-custom', 'bcs-pro-type', 'bcs-pro-custom',
     'bcs-deliverables', 'bcs-deliv-custom', 'bcs-location', 'bcs-start', 'bcs-end'].forEach(id => {
        document.getElementById(id)?.addEventListener('input', updateDynamicFormAndPreview);
        document.getElementById(id)?.addEventListener('change', updateDynamicFormAndPreview);
    });

    document.getElementById('bcs-create-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const mode = document.getElementById('bcs-exec-mode').value;
        const projType = document.getElementById('bcs-proj-type').value;
        const proType = document.getElementById('bcs-pro-type').value;
        const deliv = document.getElementById('bcs-deliverables').value;
        const showLoc = !document.getElementById('bcs-location-specs').hidden;
        try {
            const brandId = window.ewBrandPortal?.getBrandId ? window.ewBrandPortal.getBrandId() : 1;
            const isEdit = Boolean(state.editingCampaignId);
            const endpoint = isEdit ? `/api/v1/brand/${brandId}/campaigns/${state.editingCampaignId}` : '/api/v1/brand/campaigns/studio';
            const method = isEdit ? 'PUT' : 'POST';
            await api(endpoint, {
                method,
                body: JSON.stringify({
                    title: document.getElementById('bcs-title').value.trim(),
                    backgroundImageUrl: state.uploadedBgUrl,
                    backgroundAttachment: document.getElementById('bcs-bg-attach').value,
                    overlayDarkness: document.getElementById('bcs-overlay').value,
                    budgetPerTalent: Number(document.getElementById('bcs-budget').value || 0),
                    executionMode: mode,
                    executionModeCustom: mode === 'Others' ? document.getElementById('bcs-exec-custom').value.trim() : '',
                    includeLocationPin: document.getElementById('bcs-inc-loc').checked,
                    requireVideoSubmission: document.getElementById('bcs-req-vid').checked,
                    shootType: projType === 'Others' ? document.getElementById('bcs-proj-custom').value.trim() : projType,
                    professionalTypes: proType === 'Others' ? document.getElementById('bcs-pro-custom').value.trim() : proType,
                    targetGender: document.getElementById('bcs-target-gender')?.value || 'ALL',
                    deliverables: deliv === 'Others' ? document.getElementById('bcs-deliv-custom').value.trim() : deliv,
                    videoAspectRatio: document.getElementById('bcs-vid-ratio').value.trim(),
                    videoMaxDuration: document.getElementById('bcs-vid-dur').value.trim(),
                    videoScriptBrief: document.getElementById('bcs-vid-brief').value.trim(),
                    brief: document.getElementById('bcs-vid-brief').value.trim(),
                    productShippingRequired: false,
                    location: showLoc ? (document.getElementById('bcs-location').value.trim() || 'On-Site') : 'Remote',
                    shootCity: showLoc ? (document.getElementById('bcs-location').value.trim() || 'On-Site') : 'Remote',
                    locationPinUrl: showLoc ? document.getElementById('bcs-maps-pin').value.trim() : '',
                    callSheetNotes: showLoc ? document.getElementById('bcs-callsheet').value.trim() : '',
                    startDate: document.getElementById('bcs-start').value,
                    endDate: document.getElementById('bcs-end').value
                })
            });
            document.getElementById('bcs-create-modal').hidden = true;
            document.getElementById('bcs-create-form').reset();
            state.uploadedBgUrl = '';
            state.editingCampaignId = null;
            const h2 = document.getElementById('bcs-create-modal')?.querySelector('h2');
            const submitBtn = document.getElementById('bcs-create-modal')?.querySelector('button[type="submit"]');
            if (h2) h2.textContent = 'Create Layered Campaign Post';
            if (submitBtn) submitBtn.textContent = 'Publish Layered Campaign Post';
            showToast(isEdit ? 'Campaign Post updated!' : 'Layered Campaign Post published!');
            await loadStudioCampaigns();
            if (typeof window.loadCampaigns === 'function') window.loadCampaigns();
        } catch (err) { showToast(err.message, true); }
    });

    document.addEventListener('click', async (e) => {
        const closeBtn = e.target.closest('[data-close-bcs]');
        if (closeBtn) {
            const m = document.getElementById(closeBtn.dataset.closeBcs);
            if (m) m.hidden = true;
            return;
        }
        const editBtn = e.target.closest('.bcs-edit-btn');
        if (editBtn) {
            const c = state.campaigns.find((x) => String(x.id) === String(editBtn.dataset.id));
            if (c) {
                state.editingCampaignId = c.id;
                state.uploadedBgUrl = c.backgroundImageUrl || '';
                if (document.getElementById('bcs-title')) document.getElementById('bcs-title').value = c.title || '';
                if (document.getElementById('bcs-bg-attach')) document.getElementById('bcs-bg-attach').value = c.backgroundAttachment || 'scroll';
                if (document.getElementById('bcs-overlay')) document.getElementById('bcs-overlay').value = c.overlayDarkness || 'dark85';
                if (document.getElementById('bcs-budget')) document.getElementById('bcs-budget').value = c.budgetPerTalent ?? '';
                if (document.getElementById('bcs-deliverables')) document.getElementById('bcs-deliverables').value = c.deliverables || '1 Reel + 2 Stories';
                if (document.getElementById('bcs-location')) document.getElementById('bcs-location').value = c.location || c.shootCity || '';
                if (document.getElementById('bcs-start')) document.getElementById('bcs-start').value = c.startDate || '';
                if (document.getElementById('bcs-end')) document.getElementById('bcs-end').value = c.endDate || '';
                if (document.getElementById('bcs-target-gender')) document.getElementById('bcs-target-gender').value = String(c.targetGender || 'ALL').toUpperCase();
                if (document.getElementById('bcs-vid-brief')) document.getElementById('bcs-vid-brief').value = c.videoScriptBrief || c.brief || '';
                const modal = document.getElementById('bcs-create-modal');
                const h2 = modal?.querySelector('h2');
                const submitBtn = modal?.querySelector('button[type="submit"]');
                if (h2) h2.textContent = 'Edit Layered Campaign Post';
                if (submitBtn) submitBtn.textContent = 'Save Campaign Changes';
                if (modal) modal.hidden = false;
            }
            return;
        }
        const applyBtn = e.target.closest('.bcs-apply-btn');
        if (applyBtn) {
            document.getElementById('bcs-apply-cid').value = applyBtn.dataset.id;
            document.getElementById('bcs-apply-title').textContent = `Apply: ${applyBtn.dataset.title}`;
            const matched = state.campaigns.find(c => String(c.id) === String(applyBtn.dataset.id));
            const defaultBudget = Number(applyBtn.dataset.budget || matched?.budgetPerTalent || 0);
            const quoteInput = document.getElementById('bcs-apply-quote');
            if (quoteInput && defaultBudget > 0) quoteInput.value = String(defaultBudget);
            document.getElementById('bcs-apply-modal').hidden = false;
            return;
        }
        const appDrawerBtn = e.target.closest('.bcs-applicants-btn');
        if (appDrawerBtn) {
            state.activeCampaignId = appDrawerBtn.dataset.id;
            const matched = state.campaigns.find(c => String(c.id) === String(appDrawerBtn.dataset.id));
            state.activeCampaignBudget = Number(appDrawerBtn.dataset.budget || matched?.budgetPerTalent || 0);
            state.activeTab = 'ALL';
            document.getElementById('bcs-drawer-title').textContent = `Applicants: ${appDrawerBtn.dataset.title}`;
            document.getElementById('bcs-applicants-drawer').hidden = false;
            await loadApplicants();
            return;
        }
        const tabBtn = e.target.closest('.bcs-tab-btn');
        if (tabBtn) {
            state.activeTab = tabBtn.dataset.tab;
            document.querySelectorAll('.bcs-tab-btn').forEach(b => {
                b.className = 'button bcs-tab-btn ' + (b.dataset.tab === state.activeTab ? '' : 'secondary');
            });
            await loadApplicants();
            return;
        }
        const shortlistBtn = e.target.closest('.bcs-shortlist-btn');
        if (shortlistBtn) {
            shortlistBtn.disabled = true;
            try {
                await api(`/api/v1/brand/campaigns/pitches/${shortlistBtn.dataset.pid}/shortlist`, { method: 'POST' });
                showToast('Creator shortlisted & synced to Promo Post Requests!');
                const bid = window.ewBrandPortal?.getBrandId?.();
                if (bid) window.EW_BRAND_PROMO_POST_REQUESTS?.load?.(bid);
                await loadApplicants();
            } catch (err) {
                showToast(err.message, true);
                shortlistBtn.disabled = false;
            }
            return;
        }
        const declineBtn = e.target.closest('.bcs-decline-btn');
        if (declineBtn) {
            declineBtn.disabled = true;
            try {
                await api(`/api/v1/brand/campaigns/pitches/${declineBtn.dataset.pid}/decline`, { method: 'POST' });
                showToast('Applicant declined & synced.');
                const bid = window.ewBrandPortal?.getBrandId?.();
                if (bid) window.EW_BRAND_PROMO_POST_REQUESTS?.load?.(bid);
                await loadApplicants();
            } catch (err) {
                showToast(err.message, true);
                declineBtn.disabled = false;
            }
            return;
        }
        const hireBtn = e.target.closest('.bcs-hire-btn');
        if (hireBtn) {
            hireBtn.disabled = true;
            try {
                const res = await api(`/api/v1/brand/campaigns/pitches/${hireBtn.dataset.pid}/hire`, { method: 'POST' });
                const codeTxt = res.contractCode ? ` (${res.contractCode})` : '';
                const promoTxt = res.promotionRequestCode ? ` Promotion ${res.promotionRequestCode} started.` : '';
                showToast(`Hired ${res.applicantName}! Agreement${codeTxt} sent.${promoTxt} Complete mutual signing in Contracts to proceed to Online (Razorpay) or Cash Paid.`);
                if (typeof window.loadContracts === 'function') window.loadContracts().catch(() => {});
                const bid = window.ewBrandPortal?.getBrandId?.();
                if (bid) window.EW_BRAND_PROMO_POST_REQUESTS?.load?.(bid);
                await loadApplicants();
            } catch (err) {
                showToast(err.message, true);
                hireBtn.disabled = false;
            }
        }
    });

    document.getElementById('bcs-apply-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const cid = document.getElementById('bcs-apply-cid').value;
        try {
            await api(`/api/brand-campaigns/${cid}/apply`, {
                method: 'POST',
                body: JSON.stringify({
                    conceptPitch: document.getElementById('bcs-apply-pitch').value.trim(),
                    sampleVideoUrl: document.getElementById('bcs-apply-url').value.trim(),
                    quoteAmount: Number(document.getElementById('bcs-apply-quote').value || 0),
                    proposedQuoteInr: Number(document.getElementById('bcs-apply-quote').value || 0),
                    quoteInr: Number(document.getElementById('bcs-apply-quote').value || 0),
                    availabilityConfirmed: document.getElementById('bcs-apply-avail').checked
                })
            });
            document.getElementById('bcs-apply-modal').hidden = true;
            document.getElementById('bcs-apply-form').reset();
            showToast('Application submitted!');
        } catch (err) { showToast(err.message, true); }
    });

    document.getElementById('bcs-refresh-btn')?.addEventListener('click', loadStudioCampaigns);

    // Wire #page-campaigns (#campaignForm) controls: Background Image, Behavior, Overlay, Execution Mode, Others, Live Preview
    function syncMainCampaignFormPreview() {
        const mode = document.getElementById('cp-exec-mode')?.value || 'Creator Sends Video (Remote / UGC)';
        const isOthersMode = mode === 'Others';
        const isRemote = mode.includes('Creator Sends Video');
        const isHybrid = mode.includes('Hybrid');
        const isOnSite = mode.includes('On-Site Shoot') || mode.includes('Live Event');

        const execCustomWrap = document.getElementById('cp-exec-custom-wrap');
        if (execCustomWrap) execCustomWrap.hidden = !isOthersMode;

        const showLoc = isOnSite || isHybrid || (isOthersMode && document.getElementById('cp-inc-loc')?.checked);
        const showVid = isRemote || isHybrid || (isOthersMode && document.getElementById('cp-req-vid')?.checked);

        const mapsWrap = document.getElementById('cp-maps-wrap');
        const csWrap = document.getElementById('cp-callsheet-wrap');
        const vidWrap = document.getElementById('cp-video-specs');
        if (mapsWrap) mapsWrap.hidden = !showLoc;
        if (csWrap) csWrap.hidden = !showLoc;
        if (vidWrap) vidWrap.hidden = !showVid;

        const locInput = document.getElementById('cp-location');
        if (isRemote && locInput && !locInput.value) locInput.value = 'Remote';

        const projType = document.getElementById('cp-proj-type')?.value || 'Advertisement';
        const proType = document.getElementById('cp-pro-type')?.value || '';
        const delivSel = document.getElementById('cp-deliv-select')?.value || '';
        const projWrap = document.getElementById('cp-proj-custom-wrap');
        const proWrap = document.getElementById('cp-pro-custom-wrap');
        if (projWrap) projWrap.hidden = projType !== 'Others';
        if (proWrap) proWrap.hidden = proType !== 'Others';

        const delivInput = document.getElementById('cp-deliverables');
        if (delivInput && delivSel && delivSel !== 'Others') {
            delivInput.value = delivSel;
        }

        const preview = document.getElementById('cp-live-preview');
        if (preview) {
            const titleVal = (document.getElementById('cp-title')?.value || '').trim();
            const budgetRaw = String(document.getElementById('cp-budget')?.value ?? '').replace(/[,\s]/g, '');
            const budgetVal = budgetRaw !== '' && !Number.isNaN(Number(budgetRaw)) ? Number(budgetRaw) : 0;
            const productNameVal = (document.getElementById('cp-product-name')?.value || '').trim();
            const startVal = document.getElementById('cp-start')?.value || '';
            const endVal = document.getElementById('cp-end')?.value || '';
            const delivVal = (delivInput?.value || delivSel || '').trim();
            const locVal = (locInput?.value || '').trim();

            preview.innerHTML = renderLayeredCardHtml({
                title: titleVal || 'Untitled Brand Campaign',
                backgroundImageUrl: document.getElementById('cp-bg-url')?.value || '',
                backgroundType: document.getElementById('cp-bg-type')?.value || 'gradient',
                backgroundValue: document.getElementById('cp-bg-value')?.value || '',
                overlayOpacity: Number(document.getElementById('cp-overlay-slider')?.value ?? 55),
                layoutTemplate: document.getElementById('cp-layout-template')?.value || 'editorial',
                textTheme: document.getElementById('cp-text-theme')?.value || 'auto',
                backgroundPosition: document.getElementById('cp-bg-pos')?.value || 'center',
                backgroundZoom: Number(document.getElementById('cp-bg-zoom')?.value ?? 100),
                backgroundAttachment: document.getElementById('cp-bg-attach')?.value || 'scroll',
                overlayDarkness: document.getElementById('cp-overlay')?.value || 'dark85',
                executionMode: mode,
                executionModeCustom: document.getElementById('cp-exec-custom')?.value || '',
                shootType: projType === 'Others' ? (document.getElementById('cp-proj-custom')?.value || 'Others') : projType,
                professionalTypes: proType === 'Others' ? (document.getElementById('cp-pro-custom')?.value || 'Creators') : proType,
                targetGender: document.getElementById('cp-target-gender')?.value || 'ALL',
                productName: productNameVal,
                deliverables: delivVal || 'Reels, Stories, Photos, Videos',
                budgetPerTalent: budgetVal,
                location: showLoc ? (locVal || 'On-site') : (locVal || 'Remote'),
                startDate: startVal,
                endDate: endVal
            }, true);
        }
    }

    document.getElementById('cp-bg-file')?.addEventListener('change', async (e) => {
        const file = e.target.files?.[0];
        if (!file) return;
        if (file.size > 5 * 1024 * 1024) {
            showToast('Image must be 5MB or smaller.', true);
            e.target.value = '';
            return;
        }
        const fd = new FormData();
        fd.append('file', file);
        try {
            const res = await api('/api/v1/brand/campaigns/upload-bg', { method: 'POST', body: fd });
            const urlInput = document.getElementById('cp-bg-url');
            if (urlInput) urlInput.value = res.imageUrl || '';
            const tInp = document.getElementById('cp-bg-type');
            const vInp = document.getElementById('cp-bg-value');
            if (tInp) tInp.value = 'image';
            if (vInp) vInp.value = res.imageUrl || '';
            syncMainCampaignFormPreview();
            showToast('Background image uploaded!');
        } catch (err) { showToast(err.message, true); }
    });

    // Visual & Poster Builder tabs, swatches, custom color, slider, and templates
    document.querySelectorAll('#cpBuilderTabs [data-cp-btab]').forEach(btn => {
        btn.addEventListener('click', () => {
            const tab = btn.dataset.cpBtab;
            document.querySelectorAll('#cpBuilderTabs [data-cp-btab]').forEach(b => b.classList.toggle('is-active', b === btn));
            document.querySelectorAll('#cpVisualBuilder [data-cp-bpanel]').forEach(p => {
                p.hidden = p.dataset.cpBpanel !== tab;
            });
        });
    });

    document.querySelectorAll('#cpSwatches [data-swatch-val]').forEach(sw => {
        sw.addEventListener('click', () => {
            document.querySelectorAll('#cpSwatches [data-swatch-val]').forEach(x => x.classList.remove('is-selected'));
            sw.classList.add('is-selected');
            const tInp = document.getElementById('cp-bg-type');
            const vInp = document.getElementById('cp-bg-value');
            if (tInp) tInp.value = sw.dataset.swatchType || 'color';
            if (vInp) vInp.value = sw.dataset.swatchVal || '';
            syncMainCampaignFormPreview();
        });
    });

    document.getElementById('cp-custom-color')?.addEventListener('input', (e) => {
        const tInp = document.getElementById('cp-bg-type');
        const vInp = document.getElementById('cp-bg-value');
        if (tInp) tInp.value = 'color';
        if (vInp) vInp.value = e.target.value;
        syncMainCampaignFormPreview();
    });

    document.querySelectorAll('#cpTemplates [data-tpl]').forEach(card => {
        card.addEventListener('click', () => {
            document.querySelectorAll('#cpTemplates [data-tpl]').forEach(x => x.classList.remove('is-selected'));
            card.classList.add('is-selected');
            const tplInp = document.getElementById('cp-layout-template');
            if (tplInp) tplInp.value = card.dataset.tpl || 'editorial';
            syncMainCampaignFormPreview();
        });
    });

    document.getElementById('cp-overlay-slider')?.addEventListener('input', (e) => {
        const lbl = document.getElementById('cp-overlay-val');
        if (lbl) lbl.textContent = e.target.value + '%';
        syncMainCampaignFormPreview();
    });

    document.getElementById('cp-bg-zoom')?.addEventListener('input', (e) => {
        const lbl = document.getElementById('cp-bg-zoom-val');
        if (lbl) lbl.textContent = e.target.value + '%';
        syncMainCampaignFormPreview();
    });

    window.syncMainCampaignFormPreview = syncMainCampaignFormPreview;

    ['cp-title', 'cp-proj-type', 'cp-proj-custom', 'cp-exec-mode', 'cp-exec-custom',
     'cp-inc-loc', 'cp-req-vid', 'cp-bg-attach', 'cp-overlay', 'cp-pro-type', 'cp-pro-custom',
     'cp-start', 'cp-end', 'cp-location', 'cp-budget', 'cp-deliv-select', 'cp-deliverables',
     'cp-text-theme', 'cp-bg-pos', 'cp-target-gender', 'cp-product-name'].forEach(id => {
        document.getElementById(id)?.addEventListener('input', syncMainCampaignFormPreview);
        document.getElementById(id)?.addEventListener('change', syncMainCampaignFormPreview);
    });
    document.getElementById('cp-budget')?.addEventListener('keyup', syncMainCampaignFormPreview);

    syncMainCampaignFormPreview();
    setTimeout(loadStudioCampaigns, 400);
})();
