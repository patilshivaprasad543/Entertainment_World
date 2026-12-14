(() => {
    'use strict';

    /* ── 1 · WebGL Cinema Hall Shader ──────────────────────────────────────── */
    (function initCinemaWebGL() {
        const cv = document.querySelector('.sn-gl');
        const img = document.getElementById('sn-photo');
        const fsEl = document.getElementById('sn-fs');
        if (!cv || !img || !fsEl) return;

        const gl = cv.getContext('webgl', { antialias: false, alpha: false, powerPreference: 'low-power' });
        if (!gl) {
            cv.remove();
            return;
        }

        function mkShader(type, code) {
            const s = gl.createShader(type);
            gl.shaderSource(s, code);
            gl.compileShader(s);
            if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) {
                console.warn(gl.getShaderInfoLog(s));
                return null;
            }
            return s;
        }

        const vs = mkShader(gl.VERTEX_SHADER, 'attribute vec2 a;void main(){gl_Position=vec4(a,0.,1.);}');
        const fs = mkShader(gl.FRAGMENT_SHADER, fsEl.textContent);
        if (!vs || !fs) {
            cv.remove();
            return;
        }

        const pr = gl.createProgram();
        gl.attachShader(pr, vs);
        gl.attachShader(pr, fs);
        gl.linkProgram(pr);
        if (!gl.getProgramParameter(pr, gl.LINK_STATUS)) {
            cv.remove();
            return;
        }

        gl.useProgram(pr);
        gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
        gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
        const la = gl.getAttribLocation(pr, 'a');
        gl.enableVertexAttribArray(la);
        gl.vertexAttribPointer(la, 2, gl.FLOAT, false, 0, 0);

        const uR = gl.getUniformLocation(pr, 'uRes');
        const uT = gl.getUniformLocation(pr, 'uTime');
        const uA = gl.getUniformLocation(pr, 'uImgAsp');
        const calm = matchMedia('(prefers-reduced-motion: reduce)').matches || document.body.classList.contains('sn-lite');
        const t0 = performance.now();
        const STILL = 5;
        let last = 0;
        let raf = 0;

        function size() {
            const k = Math.min(window.devicePixelRatio || 1, 1.5) * 0.6;
            const w = Math.max(2, Math.round(innerWidth * k));
            const h = Math.max(2, Math.round(innerHeight * k));
            cv.width = w;
            cv.height = h;
            gl.viewport(0, 0, w, h);
            gl.uniform2f(uR, w, h);
        }

        function draw(sec) {
            gl.uniform1f(uT, sec);
            gl.drawArrays(gl.TRIANGLES, 0, 3);
        }

        function loop(now) {
            raf = 0;
            if (document.hidden) return;
            if (now - last > 30) {
                last = now;
                draw((now - t0) / 1000 + 1);
            }
            raf = requestAnimationFrame(loop);
        }

        function go() {
            const tx = gl.createTexture();
            gl.bindTexture(gl.TEXTURE_2D, tx);
            gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL, true);
            gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB, gl.RGB, gl.UNSIGNED_BYTE, img);
            gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR);
            gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.LINEAR);
            gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
            gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
            gl.uniform1i(gl.getUniformLocation(pr, 'uImg'), 0);
            gl.uniform1f(uA, img.naturalWidth / img.naturalHeight);
            size();
            window.addEventListener('resize', () => {
                size();
                if (calm) draw(STILL);
            }, { passive: true });
            if (calm) {
                draw(STILL);
                return;
            }
            document.addEventListener('visibilitychange', () => {
                if (!document.hidden && !raf) raf = requestAnimationFrame(loop);
            });
            raf = requestAnimationFrame(loop);
        }

        if (img.complete && img.naturalWidth) {
            go();
        } else {
            img.addEventListener('load', go);
            img.addEventListener('error', () => cv.remove());
        }
    })();

    /* ── 2 · Sync 3D Card Radios with module-auth.js tab switches ──────────── */
    const radioIn = document.getElementById('sn-m-in');
    const radioUp = document.getElementById('sn-m-up');
    document.addEventListener('ew:tabchange', (e) => {
        const tab = e.detail?.tab;
        if (tab === 'login' && radioIn) radioIn.checked = true;
        if (tab === 'register' && radioUp) radioUp.checked = true;
    });

    /* ── 3 · Eye icon state + field validation shake + ticket/loading state ─── */
    document.querySelectorAll('.sn-eye.toggle-password').forEach((btn) => {
        btn.addEventListener('click', () => {
            const target = document.getElementById(btn.dataset.target);
            if (!target) return;
            // Runs alongside module-auth.js handler; sync .is-on after input type flips
            requestAnimationFrame(() => {
                btn.classList.toggle('is-on', target.type === 'text');
            });
        });
    });

    document.querySelectorAll('.sn-form').forEach((form) => {
        const submitBtn = form.querySelector('.sn-submit');

        form.querySelectorAll('.sn-field input').forEach((input) => {
            input.addEventListener('input', () => {
                input.closest('.sn-field')?.classList.remove('is-error');
            });
        });

        form.addEventListener('submit', () => {
            let invalid = false;
            form.querySelectorAll('.sn-field').forEach((field) => {
                field.classList.remove('is-error');
                const input = field.querySelector('input');
                if (input && !input.checkValidity()) {
                    invalid = true;
                    void field.offsetWidth;
                    field.classList.add('is-error');
                }
            });
            if (!invalid && submitBtn) {
                submitBtn.dataset.submitting = '1';
            }
        });

        if (submitBtn) {
            const btnObserver = new MutationObserver(() => {
                if (!submitBtn.disabled) {
                    delete submitBtn.dataset.submitting;
                }
                const isLoading = submitBtn.disabled
                    && submitBtn.dataset.submitting === '1'
                    && !submitBtn.classList.contains('is-ticket');
                submitBtn.classList.toggle('is-loading', isLoading);
            });
            btnObserver.observe(submitBtn, { attributes: true, attributeFilter: ['disabled'] });
        }
    });

    const statusBanner = document.getElementById('status-banner');
    if (statusBanner) {
        const bannerObserver = new MutationObserver(() => {
            if (!statusBanner.hidden && statusBanner.classList.contains('success')) {
                const activeForm = radioUp?.checked
                    ? document.getElementById('panel-register')
                    : document.getElementById('panel-login');
                const btn = activeForm?.querySelector('.sn-submit');
                if (btn && !btn.classList.contains('is-ticket')) {
                    btn.classList.remove('is-loading', 'is-back');
                    btn.classList.add('is-ticket');
                }
            }
        });
        bannerObserver.observe(statusBanner, { attributes: true, attributeFilter: ['class', 'hidden'] });
    }
})();
