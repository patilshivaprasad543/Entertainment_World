(() => {
    const getRole = () => (document.body?.dataset?.role || '').trim().toUpperCase() || (window.location.pathname.endsWith('/login.html') ? 'CASTING' : '');
    const role = getRole();
    if (!role || role === 'ADMIN') return;

    const loginForm = document.getElementById('panel-login') || document.getElementById('login-form');
    if (!loginForm) return;

    const submitBtn = loginForm.querySelector('button[type="submit"]');
    if (!submitBtn) return;

    // Inject "Forgot Password?" trigger inside Sign In form
    const triggerWrap = document.createElement('div');
    triggerWrap.style.cssText = 'display:flex;justify-content:flex-end;margin:-6px 0 12px;';
    const triggerBtn = document.createElement('button');
    triggerBtn.type = 'button';
    triggerBtn.id = 'ew-forgot-password-btn';
    triggerBtn.textContent = 'Forgot Password?';
    triggerBtn.style.cssText = 'background:none;border:none;color:#e11d48;font-size:0.84rem;font-weight:700;cursor:pointer;padding:2px 4px;text-decoration:underline;';
    triggerWrap.appendChild(triggerBtn);
    submitBtn.parentNode.insertBefore(triggerWrap, submitBtn);

    // Mount Forgot Password Modal
    const modal = document.createElement('div');
    modal.id = 'ew-fp-modal';
    modal.hidden = true;
    modal.style.cssText = 'position:fixed;inset:0;z-index:10000;background:rgba(15,16,20,0.62);backdrop-filter:blur(4px);display:none;align-items:center;justify-content:center;padding:16px;';
    modal.innerHTML = `
        <div style="width:100%;max-width:430px;background:#ffffff;border:1px solid #ece6de;border-radius:16px;padding:24px;box-shadow:0 24px 60px rgba(15,16,20,0.28);font-family:inherit;color:#141418;">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
                <h3 style="margin:0;font-size:1.18rem;font-weight:800;">Reset Password</h3>
                <button type="button" id="ew-fp-close" aria-label="Close" style="background:#f3f4f6;border:none;border-radius:8px;width:30px;height:30px;font-size:18px;cursor:pointer;line-height:1;">&times;</button>
            </div>
            <p style="margin:0 0 14px;font-size:0.84rem;color:#6b7280;">Enter your registered email ID to receive an OTP and set a new password.</p>
            <div id="ew-fp-msg" style="display:none;padding:9px 12px;border-radius:10px;font-size:0.82rem;font-weight:600;margin-bottom:12px;"></div>

            <div style="margin-bottom:12px;">
                <label for="ew-fp-email" style="display:block;font-size:0.8rem;font-weight:700;margin-bottom:5px;">Email Address *</label>
                <div style="display:flex;gap:8px;">
                    <input type="email" id="ew-fp-email" placeholder="you@company.com" style="flex:1;padding:10px 12px;border:1px solid #d1d5db;border-radius:10px;font-size:0.88rem;">
                    <button type="button" id="ew-fp-send-btn" style="padding:10px 14px;border:none;border-radius:10px;background:#e11d48;color:#fff;font-weight:700;font-size:0.82rem;cursor:pointer;white-space:nowrap;">Send OTP</button>
                </div>
            </div>

            <div id="ew-fp-otp-step" hidden style="margin-bottom:12px;">
                <label for="ew-fp-otp" style="display:block;font-size:0.8rem;font-weight:700;margin-bottom:5px;">Enter 6-Digit OTP *</label>
                <div style="display:flex;gap:8px;">
                    <input type="text" id="ew-fp-otp" maxlength="6" inputmode="numeric" placeholder="6-digit OTP" style="flex:1;padding:10px 12px;border:1px solid #d1d5db;border-radius:10px;font-size:0.92rem;letter-spacing:3px;font-weight:700;">
                    <button type="button" id="ew-fp-verify-btn" style="padding:10px 14px;border:none;border-radius:10px;background:#111827;color:#fff;font-weight:700;font-size:0.82rem;cursor:pointer;white-space:nowrap;">Verify OTP</button>
                </div>
            </div>

            <form id="ew-fp-reset-step" hidden>
                <div style="margin-bottom:10px;">
                    <label for="ew-fp-pass" style="display:block;font-size:0.8rem;font-weight:700;margin-bottom:5px;">New Password * (min 6 chars)</label>
                    <input type="password" id="ew-fp-pass" minlength="6" placeholder="Enter new password" required style="width:100%;box-sizing:border-box;padding:10px 12px;border:1px solid #d1d5db;border-radius:10px;font-size:0.88rem;">
                </div>
                <div style="margin-bottom:14px;">
                    <label for="ew-fp-cpass" style="display:block;font-size:0.8rem;font-weight:700;margin-bottom:5px;">Confirm Password *</label>
                    <input type="password" id="ew-fp-cpass" minlength="6" placeholder="Re-enter new password" required style="width:100%;box-sizing:border-box;padding:10px 12px;border:1px solid #d1d5db;border-radius:10px;font-size:0.88rem;">
                </div>
                <button type="submit" id="ew-fp-submit-btn" style="width:100%;padding:11px;border:none;border-radius:10px;background:linear-gradient(135deg,#e11d48,#be123c);color:#fff;font-weight:700;font-size:0.9rem;cursor:pointer;">Update Password</button>
            </form>
        </div>
    `;
    document.body.appendChild(modal);

    const msgEl = document.getElementById('ew-fp-msg');
    const emailEl = document.getElementById('ew-fp-email');
    const otpStep = document.getElementById('ew-fp-otp-step');
    const otpEl = document.getElementById('ew-fp-otp');
    const resetStep = document.getElementById('ew-fp-reset-step');
    const passEl = document.getElementById('ew-fp-pass');
    const cpassEl = document.getElementById('ew-fp-cpass');
    const sendBtn = document.getElementById('ew-fp-send-btn');
    const verifyBtn = document.getElementById('ew-fp-verify-btn');
    const fpSubmitBtn = document.getElementById('ew-fp-submit-btn');

    function setMsg(text, ok) {
        if (!text) { msgEl.style.display = 'none'; return; }
        msgEl.style.display = 'block';
        msgEl.textContent = text;
        msgEl.style.background = ok ? '#ecfdf5' : '#fef2f2';
        msgEl.style.color = ok ? '#065f46' : '#b91c1c';
        msgEl.style.border = ok ? '1px solid #a7f3d0' : '1px solid #fecaca';
    }

    async function postJson(url, payload) {
        const res = await fetch(url, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const data = await res.json().catch(() => ({}));
        if (!res.ok || data.success === false) {
            throw new Error(data.message || data.error || `Request failed (${res.status})`);
        }
        return data;
    }

    function openModal() {
        const loginEmail = document.getElementById('login-email')?.value?.trim() || '';
        emailEl.value = loginEmail;
        otpEl.value = '';
        passEl.value = '';
        cpassEl.value = '';
        otpStep.hidden = true;
        resetStep.hidden = true;
        emailEl.disabled = false;
        sendBtn.disabled = false;
        sendBtn.textContent = 'Send OTP';
        setMsg('', true);
        modal.hidden = false;
        modal.style.display = 'flex';
        emailEl.focus();
    }

    function closeModal() {
        modal.hidden = true;
        modal.style.display = 'none';
    }

    triggerBtn.addEventListener('click', openModal);
    document.getElementById('ew-fp-close').addEventListener('click', closeModal);
    modal.addEventListener('click', (e) => { if (e.target === modal) closeModal(); });

    sendBtn.addEventListener('click', async () => {
        const email = emailEl.value.trim();
        if (!email) { setMsg('Please enter your email address.', false); return; }
        sendBtn.disabled = true;
        sendBtn.textContent = 'Sending...';
        setMsg('', true);
        try {
            const data = await postJson('/api/auth/otp/forgot/send', { email, role: getRole() });
            otpStep.hidden = false;
            setMsg(data.message || 'OTP sent to your email.', true);
            otpEl.focus();
        } catch (err) {
            setMsg(err.message, false);
        } finally {
            sendBtn.disabled = false;
            sendBtn.textContent = 'Resend OTP';
        }
    });

    verifyBtn.addEventListener('click', async () => {
        const email = emailEl.value.trim();
        const otp = otpEl.value.trim();
        if (!/^\d{6}$/.test(otp)) { setMsg('Please enter a valid 6-digit OTP.', false); return; }
        verifyBtn.disabled = true;
        verifyBtn.textContent = 'Verifying...';
        setMsg('', true);
        try {
            const data = await postJson('/api/auth/otp/forgot/verify', { email, role: getRole(), otp });
            emailEl.disabled = true;
            otpStep.hidden = true;
            resetStep.hidden = false;
            setMsg(data.message || 'OTP verified! Enter your new password.', true);
            passEl.focus();
        } catch (err) {
            setMsg(err.message, false);
        } finally {
            verifyBtn.disabled = false;
            verifyBtn.textContent = 'Verify OTP';
        }
    });

    resetStep.addEventListener('submit', async (e) => {
        e.preventDefault();
        const email = emailEl.value.trim();
        const newPassword = passEl.value;
        const confirmPassword = cpassEl.value;
        if (newPassword.length < 6) { setMsg('New password must be at least 6 characters.', false); return; }
        if (newPassword !== confirmPassword) { setMsg('New password and Confirm password do not match.', false); return; }

        fpSubmitBtn.disabled = true;
        fpSubmitBtn.textContent = 'Updating...';
        setMsg('', true);
        try {
            const data = await postJson('/api/auth/otp/forgot/reset', { email, role: getRole(), newPassword, confirmPassword });
            closeModal();
            const loginEmailEl = document.getElementById('login-email');
            const loginPassEl = document.getElementById('login-password');
            if (loginEmailEl) loginEmailEl.value = email;
            if (loginPassEl) loginPassEl.value = '';
            const statusBanner = document.getElementById('status-banner');
            if (statusBanner) {
                statusBanner.textContent = data.message || 'Password updated! Please sign in with your new password.';
                statusBanner.className = 'status-banner success';
                statusBanner.hidden = false;
            } else if (window.EW?.toast) {
                window.EW.toast(data.message || 'Password updated! Please sign in with your new password.', 'success');
            } else {
                alert(data.message || 'Password updated!');
            }
        } catch (err) {
            setMsg(err.message, false);
        } finally {
            fpSubmitBtn.disabled = false;
            fpSubmitBtn.textContent = 'Update Password';
        }
    });
})();
