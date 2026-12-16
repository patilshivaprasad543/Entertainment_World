(function () {
    'use strict';

    if (window.__ewLogoLightboxInit) return;
    window.__ewLogoLightboxInit = true;

    var STYLE_ID = 'ew-logo-lightbox-styles';
    var OVERLAY_ID = 'ew-logo-lightbox-overlay';
    var DEFAULT_LOGO_SRC = '/images/ew-logo.png';
    var WRAPPER_SELECTOR = [
        '.ew-brand-logo',
        '.ew-brand-icon',
        '.ew-logo-box',
        '.ew-brand-mark',
        '.ew-logo-crest',
        '.pro-brand-logo',
        '.sn-logo',
        '.ew-closed-apple-star',
        '.ew-book-crest',
        '.ew-ev-brand-badge',
        '.brand .logo',
        '.inv-logo'
    ].join(', ');

    var lastFocusedEl = null;

    function injectStyles() {
        if (document.getElementById(STYLE_ID)) return;
        var style = document.createElement('style');
        style.id = STYLE_ID;
        style.textContent = [
            'img[src*="ew-logo.png"],',
            '.ew-brand-logo:has(img[src*="ew-logo.png"]),',
            '.ew-brand-icon:has(img[src*="ew-logo.png"]),',
            '.ew-logo-box:has(img[src*="ew-logo.png"]),',
            '.ew-brand-mark:has(img[src*="ew-logo.png"]),',
            '.ew-logo-crest:has(img[src*="ew-logo.png"]),',
            '.pro-brand-logo:has(img[src*="ew-logo.png"]),',
            '.sn-logo:has(img[src*="ew-logo.png"]),',
            '.ew-closed-apple-star:has(img[src*="ew-logo.png"]),',
            '.ew-book-crest:has(img[src*="ew-logo.png"]),',
            '.ew-ev-brand-badge:has(img[src*="ew-logo.png"]),',
            '.brand .logo:has(img[src*="ew-logo.png"]),',
            '.inv-logo:has(img[src*="ew-logo.png"]) {',
            '  cursor: zoom-in !important;',
            '  pointer-events: auto !important;',
            '}',
            '.ew-ev-logo-ring { pointer-events: none !important; }',
            'img[src*="ew-logo.png"] {',
            '  transition: transform 0.22s ease, filter 0.22s ease;',
            '}',
            'img[src*="ew-logo.png"]:hover,',
            '.ew-brand-logo:has(img[src*="ew-logo.png"]):hover img[src*="ew-logo.png"],',
            '.ew-brand-icon:has(img[src*="ew-logo.png"]):hover img[src*="ew-logo.png"],',
            '.ew-logo-box:has(img[src*="ew-logo.png"]):hover img[src*="ew-logo.png"],',
            '.ew-brand-mark:has(img[src*="ew-logo.png"]):hover img[src*="ew-logo.png"],',
            '.pro-brand-logo:has(img[src*="ew-logo.png"]):hover img[src*="ew-logo.png"],',
            '.sn-logo:has(img[src*="ew-logo.png"]):hover img[src*="ew-logo.png"],',
            '.ew-closed-apple-star:has(img[src*="ew-logo.png"]):hover img[src*="ew-logo.png"],',
            '.ew-book-crest:has(img[src*="ew-logo.png"]):hover img[src*="ew-logo.png"],',
            '.ew-ev-brand-badge:has(img[src*="ew-logo.png"]):hover img[src*="ew-logo.png"] {',
            '  transform: scale(1.07);',
            '  filter: drop-shadow(0 4px 12px rgba(99, 102, 241, 0.42));',
            '}',
            '#' + OVERLAY_ID + ' {',
            '  position: fixed;',
            '  inset: 0;',
            '  z-index: 2147483000;',
            '  display: none;',
            '  align-items: center;',
            '  justify-content: center;',
            '  padding: 20px;',
            '  background: rgba(5, 8, 18, 0.84);',
            '  backdrop-filter: blur(14px);',
            '  -webkit-backdrop-filter: blur(14px);',
            '  opacity: 0;',
            '  transition: opacity 0.22s ease;',
            '}',
            '#' + OVERLAY_ID + '.is-open {',
            '  display: flex;',
            '  opacity: 1;',
            '}',
            '#' + OVERLAY_ID + ' .ew-lb-dialog {',
            '  position: relative;',
            '  width: min(440px, 100%);',
            '  border-radius: 26px;',
            '  padding: 28px 26px 24px;',
            '  background: radial-gradient(circle at top, rgba(28, 39, 76, 0.97), rgba(10, 14, 28, 0.99));',
            '  border: 1px solid rgba(255, 255, 255, 0.16);',
            '  box-shadow: 0 30px 90px rgba(0, 0, 0, 0.68), 0 0 0 1px rgba(255, 255, 255, 0.06) inset;',
            '  color: #f8fafc;',
            '  text-align: center;',
            '  font-family: "Inter", "Plus Jakarta Sans", -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;',
            '  transform: scale(0.92) translateY(8px);',
            '  transition: transform 0.24s cubic-bezier(0.22, 1, 0.36, 1);',
            '}',
            '#' + OVERLAY_ID + '.is-open .ew-lb-dialog {',
            '  transform: scale(1) translateY(0);',
            '}',
            '#' + OVERLAY_ID + ' .ew-lb-close {',
            '  position: absolute;',
            '  top: 14px;',
            '  right: 14px;',
            '  width: 36px;',
            '  height: 36px;',
            '  border-radius: 999px;',
            '  border: 1px solid rgba(255, 255, 255, 0.18);',
            '  background: rgba(255, 255, 255, 0.08);',
            '  color: #f1f5f9;',
            '  font-size: 20px;',
            '  line-height: 1;',
            '  cursor: pointer;',
            '  display: inline-flex;',
            '  align-items: center;',
            '  justify-content: center;',
            '  transition: background 0.18s ease, transform 0.18s ease;',
            '}',
            '#' + OVERLAY_ID + ' .ew-lb-close:hover {',
            '  background: rgba(255, 255, 255, 0.18);',
            '  transform: scale(1.06);',
            '}',
            '#' + OVERLAY_ID + ' .ew-lb-stage {',
            '  width: min(296px, 68vw);',
            '  height: min(296px, 68vw);',
            '  margin: 4px auto 18px;',
            '  padding: 10px;',
            '  border-radius: 50%;',
            '  background: radial-gradient(circle, rgba(255, 255, 255, 0.1), rgba(255, 255, 255, 0.02));',
            '  border: 1px solid rgba(255, 255, 255, 0.14);',
            '  box-shadow: 0 20px 52px rgba(0, 0, 0, 0.52), 0 0 38px rgba(99, 102, 241, 0.24);',
            '  display: flex;',
            '  align-items: center;',
            '  justify-content: center;',
            '}',
            '#' + OVERLAY_ID + ' .ew-lb-img {',
            '  width: 100%;',
            '  height: 100%;',
            '  border-radius: 50%;',
            '  object-fit: contain;',
            '  display: block;',
            '  cursor: default !important;',
            '  pointer-events: auto;',
            '}',
            '#' + OVERLAY_ID + ' .ew-lb-img:hover {',
            '  transform: none !important;',
            '  filter: none !important;',
            '}',
            '#' + OVERLAY_ID + ' .ew-lb-title {',
            '  margin: 0;',
            '  font-size: 19px;',
            '  font-weight: 800;',
            '  letter-spacing: -0.01em;',
            '  color: #ffffff;',
            '}',
            '#' + OVERLAY_ID + ' .ew-lb-sub {',
            '  margin: 6px 0 4px;',
            '  font-size: 13px;',
            '  color: rgba(203, 213, 225, 0.85);',
            '  letter-spacing: 0.02em;',
            '}'
        ].join('\n');
        (document.head || document.documentElement).appendChild(style);
    }

    function ensureOverlay() {
        var existing = document.getElementById(OVERLAY_ID);
        if (existing) return existing;

        var overlay = document.createElement('div');
        overlay.id = OVERLAY_ID;
        overlay.setAttribute('role', 'dialog');
        overlay.setAttribute('aria-modal', 'true');
        overlay.setAttribute('aria-labelledby', 'ew-lb-heading');
        overlay.innerHTML = [
            '<div class="ew-lb-dialog">',
            '  <button type="button" class="ew-lb-close" aria-label="Close logo preview">&times;</button>',
            '  <div class="ew-lb-stage">',
            '    <img id="ew-lb-preview-img" class="ew-lb-img" src="' + DEFAULT_LOGO_SRC + '" alt="Entertainment World Official Logo">',
            '  </div>',
            '  <h2 id="ew-lb-heading" class="ew-lb-title">Entertainment World</h2>',
            '  <p class="ew-lb-sub">Official Brand Emblem &bull; Talent &bull; Production &bull; Events &bull; Brands</p>',
            '</div>'
        ].join('');

        overlay.addEventListener('click', function (e) {
            if (e.target === overlay || e.target.closest('.ew-lb-close')) {
                e.preventDefault();
                e.stopPropagation();
                closeLightbox();
            }
        });

        document.body.appendChild(overlay);
        return overlay;
    }

    function openLightbox(src, alt) {
        if (!document.body) return;
        injectStyles();
        var overlay = ensureOverlay();
        var previewImg = document.getElementById('ew-lb-preview-img');
        var resolvedSrc = src || DEFAULT_LOGO_SRC;

        if (previewImg) {
            previewImg.src = resolvedSrc;
            previewImg.alt = alt || 'Entertainment World Official Logo';
        }

        lastFocusedEl = document.activeElement;
        overlay.style.display = 'flex';
        void overlay.offsetWidth;
        overlay.classList.add('is-open');

        var closeBtn = overlay.querySelector('.ew-lb-close');
        if (closeBtn) {
            try { closeBtn.focus(); } catch (_) {}
        }
    }

    function closeLightbox() {
        var overlay = document.getElementById(OVERLAY_ID);
        if (!overlay || !overlay.classList.contains('is-open')) return;
        overlay.classList.remove('is-open');
        overlay.style.display = 'none';
        if (lastFocusedEl && typeof lastFocusedEl.focus === 'function') {
            try { lastFocusedEl.focus(); } catch (_) {}
        }
        lastFocusedEl = null;
    }

    function findClickedLogoImage(target) {
        if (!target || target.nodeType !== 1) return null;
        if (target.closest && target.closest('#' + OVERLAY_ID)) return null;

        if (target.matches && target.matches('img[src*="ew-logo.png"]')) {
            return target;
        }
        var wrapper = target.closest ? target.closest(WRAPPER_SELECTOR) : null;
        if (wrapper) {
            var nested = wrapper.querySelector('img[src*="ew-logo.png"]');
            if (nested) return nested;
        }
        return null;
    }

    function init() {
        injectStyles();

        document.addEventListener('click', function (e) {
            var logoImg = findClickedLogoImage(e.target);
            if (!logoImg) return;
            e.preventDefault();
            e.stopPropagation();
            if (typeof e.stopImmediatePropagation === 'function') {
                e.stopImmediatePropagation();
            }
            var src = logoImg.getAttribute('src') || logoImg.currentSrc || DEFAULT_LOGO_SRC;
            openLightbox(src, logoImg.getAttribute('alt'));
        }, true);

        document.addEventListener('keydown', function (e) {
            if (e.key === 'Escape') {
                var overlay = document.getElementById(OVERLAY_ID);
                if (overlay && overlay.classList.contains('is-open')) {
                    e.preventDefault();
                    closeLightbox();
                }
            }
        });
    }

    window.ewOpenLogoLightbox = openLightbox;
    window.ewCloseLogoLightbox = closeLightbox;

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();
