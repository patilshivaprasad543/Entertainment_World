(function () {
    'use strict';

    const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[c]));

    function track(adId, event) {
        fetch(`/api/public/ads/${adId}/track`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ event }),
            keepalive: true
        }).catch(() => {});
    }

    async function fetchOttAd(slot) {
        try {
            const res = await fetch(`/api/public/ads/serve?channel=OTT&slot=${encodeURIComponent(slot)}&limit=1`);
            if (!res.ok) return null;
            const list = await res.json();
            return Array.isArray(list) && list.length > 0 ? list[0] : null;
        } catch (_) {
            return null;
        }
    }

    function playAdOverlay(mainVideo, ad, label, onDone) {
        const parent = mainVideo.parentElement;
        if (!parent) { onDone(); return; }
        if (getComputedStyle(parent).position === 'static') {
            parent.style.position = 'relative';
        }

        const wasPlaying = !mainVideo.paused;
        try { mainVideo.pause(); } catch (_) {}
        mainVideo.style.visibility = 'hidden';

        const overlay = document.createElement('div');
        overlay.className = 'ew-ott-ad-overlay';
        overlay.style.cssText = 'position:relative;width:100%;max-height:420px;border-radius:12px;overflow:hidden;background:#000;margin-bottom:8px;';
        overlay.innerHTML = `
            <video src="${esc(ad.mediaUrl)}" autoplay playsinline style="width:100%;max-height:420px;display:block;background:#000;"></video>
            <div style="position:absolute;top:10px;left:12px;display:flex;gap:8px;align-items:center;pointer-events:none;">
                <span style="padding:4px 10px;border-radius:999px;background:rgba(15,23,42,.82);color:#fde68a;font-size:11px;font-weight:800;letter-spacing:.04em;">AD · ${esc(label)}</span>
                <span style="padding:4px 10px;border-radius:999px;background:rgba(15,23,42,.72);color:#fff;font-size:11px;font-weight:700;">${esc(ad.brandCompanyName || 'Sponsored')}</span>
            </div>
            <div style="position:absolute;bottom:14px;left:14px;right:14px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;">
                <a href="${esc(ad.destinationUrl)}" target="_blank" rel="noopener sponsored" class="ew-ott-ad-cta" style="display:inline-flex;align-items:center;gap:6px;padding:9px 16px;border-radius:999px;background:#e11d48;color:#fff;text-decoration:none;font-size:13px;font-weight:800;box-shadow:0 6px 20px rgba(0,0,0,.45);">
                    ${esc(ad.ctaText || 'Visit Brand / Shop Now')} &rarr;
                </a>
                <button type="button" class="ew-ott-ad-skip" disabled style="padding:8px 14px;border-radius:999px;border:1px solid rgba(255,255,255,.4);background:rgba(15,23,42,.82);color:#fff;font-size:12.5px;font-weight:800;cursor:not-allowed;">
                    Skip Ad in 5s
                </button>
            </div>
        `;
        parent.insertBefore(overlay, mainVideo);
        mainVideo.style.display = 'none';

        const adVid = overlay.querySelector('video');
        const skipBtn = overlay.querySelector('.ew-ott-ad-skip');
        const ctaLink = overlay.querySelector('.ew-ott-ad-cta');

        let impressionLogged = false;
        let finished = false;
        let secsLeft = 5;
        const timer = setInterval(() => {
            secsLeft -= 1;
            if (secsLeft <= 0) {
                clearInterval(timer);
                skipBtn.disabled = false;
                skipBtn.style.cursor = 'pointer';
                skipBtn.textContent = 'Skip Ad →';
            } else {
                skipBtn.textContent = `Skip Ad in ${secsLeft}s`;
            }
        }, 1000);

        const cleanup = (completed) => {
            if (finished) return;
            finished = true;
            clearInterval(timer);
            if (completed) {
                track(ad.id, 'COMPLETED_VIEW');
            }
            overlay.remove();
            mainVideo.style.display = '';
            mainVideo.style.visibility = '';
            if (wasPlaying || label === 'Pre-Roll') {
                mainVideo.play().catch(() => {});
            }
            onDone();
        };

        adVid.addEventListener('play', () => {
            if (!impressionLogged) {
                impressionLogged = true;
                track(ad.id, 'IMPRESSION');
            }
        }, { once: true });

        // Ensure impression is logged even if autoplay starts before listener
        setTimeout(() => {
            if (!impressionLogged && !finished) {
                impressionLogged = true;
                track(ad.id, 'IMPRESSION');
            }
        }, 400);

        adVid.addEventListener('ended', () => cleanup(true));
        adVid.addEventListener('error', () => cleanup(false));
        skipBtn.addEventListener('click', () => {
            if (!skipBtn.disabled) cleanup(false);
        });
        ctaLink.addEventListener('click', () => {
            track(ad.id, 'CLICK');
        });
    }

    async function attachToMainVideo(videoEl) {
        if (!videoEl || videoEl.dataset.ewOttAdsAttached === '1') return;
        videoEl.dataset.ewOttAdsAttached = '1';

        const preRoll = await fetchOttAd('PRE_ROLL');
        if (preRoll && document.body.contains(videoEl)) {
            playAdOverlay(videoEl, preRoll, 'Pre-Roll', () => {});
        }

        let midRollDone = false;
        videoEl.addEventListener('timeupdate', async () => {
            if (midRollDone) return;
            if (!videoEl.duration || videoEl.duration < 20) return;
            if (videoEl.currentTime >= videoEl.duration * 0.5) {
                midRollDone = true;
                const midRoll = await fetchOttAd('MID_ROLL');
                if (midRoll && document.body.contains(videoEl)) {
                    playAdOverlay(videoEl, midRoll, 'Mid-Roll', () => {});
                }
            }
        });
    }

    function watchModal() {
        const modalBody = document.getElementById('user-modal-body');
        if (!modalBody) return;
        const obs = new MutationObserver(() => {
            const vid = modalBody.querySelector('video');
            if (vid && !vid.closest('.ew-ott-ad-overlay')) {
                attachToMainVideo(vid);
            }
        });
        obs.observe(modalBody, { childList: true, subtree: true });
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', watchModal);
    } else {
        watchModal();
    }
})();
