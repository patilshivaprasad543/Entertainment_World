(function () {
    'use strict';

    window.EWEmailOtpGate = {
        attach: function (opts) {
            const emailInput = document.getElementById(opts.emailInputId);
            const form = document.getElementById(opts.formId);
            const submitBtn = opts.submitBtnId ? document.getElementById(opts.submitBtnId) : null;
            const initialRole = opts.role;
            const getActiveRole = () => (typeof opts.getRole === 'function' ? opts.getRole() : (document.body?.dataset?.role || initialRole));
            const deferUntilSubmit = Boolean(opts.deferUntilSubmit);
            if (!emailInput || !form || !initialRole) return null;

            let verifiedEmail = null;
            let cooldownTimer = null;
            let cooldownRemaining = 0;

            emailInput.addEventListener('input', () => {
                const current = (emailInput.value || '').trim().toLowerCase();
                if (verifiedEmail !== null && verifiedEmail !== current) {
                    verifiedEmail = null;
                }
            });

            if (deferUntilSubmit) {
                const modalId = (opts.formId || 'reg') + '-otp-modal';
                let modal = document.getElementById(modalId);
                if (!modal) {
                    modal = document.createElement('div');
                    modal.id = modalId;
                    modal.style.cssText = 'display:none;position:fixed;inset:0;z-index:9999;background:rgba(15,23,42,0.65);backdrop-filter:blur(4px);align-items:center;justify-content:center;padding:16px;';
                    modal.innerHTML = `
                        <div style="background:#ffffff;border-radius:16px;max-width:420px;width:100%;padding:24px;box-shadow:0 20px 50px rgba(15,23,42,0.3);font-family:inherit;color:#0f172a;">
                            <h3 style="margin:0 0 8px;font-size:18px;font-weight:700;">Verify Your Email Address</h3>
                            <p class="ew-otp-modal-desc" style="margin:0 0 14px;font-size:13px;color:#475569;line-height:1.5;"></p>
                            <input type="text" class="ew-otp-modal-input" maxlength="6" inputmode="numeric" placeholder="Enter 6-digit OTP"
                                style="width:100%;box-sizing:border-box;padding:11px 14px;border:1px solid #cbd5e1;border-radius:10px;font-size:18px;font-weight:700;letter-spacing:6px;text-align:center;margin-bottom:12px;">
                            <div class="ew-otp-modal-msg" style="display:none;margin-bottom:12px;padding:9px 12px;border-radius:8px;font-size:12px;font-weight:600;"></div>
                            <div style="display:flex;gap:8px;flex-wrap:wrap;justify-content:flex-end;">
                                <button type="button" class="ew-otp-modal-cancel" style="padding:9px 14px;border-radius:9px;border:1px solid #cbd5e1;background:#fff;color:#334155;font-weight:600;cursor:pointer;">Cancel</button>
                                <button type="button" class="ew-otp-modal-resend" style="padding:9px 14px;border-radius:9px;border:1px solid #0f172a;background:#fff;color:#0f172a;font-weight:600;cursor:pointer;">Resend OTP</button>
                                <button type="button" class="ew-otp-modal-verify" style="padding:9px 16px;border-radius:9px;border:none;background:#16a34a;color:#fff;font-weight:700;cursor:pointer;">Verify &amp; Submit</button>
                            </div>
                        </div>
                    `;
                    document.body.appendChild(modal);
                }

                const descEl = modal.querySelector('.ew-otp-modal-desc');
                const otpInput = modal.querySelector('.ew-otp-modal-input');
                const msgEl = modal.querySelector('.ew-otp-modal-msg');
                const cancelBtn = modal.querySelector('.ew-otp-modal-cancel');
                const resendBtn = modal.querySelector('.ew-otp-modal-resend');
                const verifyBtn = modal.querySelector('.ew-otp-modal-verify');
                let pendingCallback = null;
                let activeEmail = '';

                function setModalMsg(text, isErr) {
                    msgEl.textContent = text;
                    msgEl.style.display = 'block';
                    msgEl.style.background = isErr ? '#fef2f2' : '#f0fdf4';
                    msgEl.style.color = isErr ? '#b91c1c' : '#15803d';
                    msgEl.style.border = isErr ? '1px solid #fecaca' : '1px solid #bbf7d0';
                }

                function startModalCooldown(seconds) {
                    clearInterval(cooldownTimer);
                    cooldownRemaining = seconds;
                    resendBtn.disabled = true;
                    resendBtn.style.opacity = '0.6';
                    resendBtn.textContent = `Resend OTP (${cooldownRemaining}s)`;
                    cooldownTimer = setInterval(() => {
                        cooldownRemaining -= 1;
                        if (cooldownRemaining <= 0) {
                            clearInterval(cooldownTimer);
                            resendBtn.disabled = false;
                            resendBtn.style.opacity = '1';
                            resendBtn.textContent = 'Resend OTP';
                        } else {
                            resendBtn.textContent = `Resend OTP (${cooldownRemaining}s)`;
                        }
                    }, 1000);
                }

                function closeModal() {
                    modal.style.display = 'none';
                    pendingCallback = null;
                }

                cancelBtn.addEventListener('click', closeModal);

                resendBtn.addEventListener('click', async () => {
                    if (!activeEmail) return;
                    resendBtn.disabled = true;
                    resendBtn.textContent = 'Sending...';
                    try {
                        const res = await fetch('/api/auth/otp/send', {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ email: activeEmail, role: getActiveRole() })
                        });
                        const data = await res.json().catch(() => ({}));
                        if (!res.ok) {
                            resendBtn.disabled = false;
                            resendBtn.style.opacity = '1';
                            resendBtn.textContent = 'Resend OTP';
                            return setModalMsg(data.message || data.error || 'Failed to resend OTP.', true);
                        }
                        if (data.devOtp) {
                            otpInput.value = String(data.devOtp);
                        }
                        setModalMsg(data.message || 'A new OTP has been sent to your email.', false);
                        startModalCooldown(Number(data.resendCooldownSeconds || 60));
                    } catch (err) {
                        resendBtn.disabled = false;
                        resendBtn.style.opacity = '1';
                        resendBtn.textContent = 'Resend OTP';
                        setModalMsg('Network error while resending OTP.', true);
                    }
                });

                async function handleVerify() {
                    const otp = (otpInput.value || '').trim();
                    if (!/^\d{6}$/.test(otp)) {
                        return setModalMsg('Please enter the 6-digit OTP from your email.', true);
                    }
                    verifyBtn.disabled = true;
                    verifyBtn.textContent = 'Verifying...';
                    try {
                        const res = await fetch('/api/auth/otp/verify', {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ email: activeEmail, role: getActiveRole(), otp })
                        });
                        const data = await res.json().catch(() => ({}));
                        if (!res.ok) {
                            verifyBtn.disabled = false;
                            verifyBtn.textContent = 'Verify & Submit';
                            return setModalMsg(data.message || data.error || 'Invalid OTP.', true);
                        }
                        verifiedEmail = activeEmail;
                        const cb = pendingCallback;
                        verifyBtn.disabled = false;
                        verifyBtn.textContent = 'Verify & Submit';
                        closeModal();
                        if (typeof cb === 'function') cb();
                    } catch (err) {
                        verifyBtn.disabled = false;
                        verifyBtn.textContent = 'Verify & Submit';
                        setModalMsg('Network error while verifying OTP.', true);
                    }
                }

                verifyBtn.addEventListener('click', handleVerify);
                otpInput.addEventListener('keydown', (e) => {
                    if (e.key === 'Enter') {
                        e.preventDefault();
                        handleVerify();
                    }
                });

                return {
                    isVerified: function () {
                        const current = (emailInput.value || '').trim().toLowerCase();
                        return verifiedEmail !== null && verifiedEmail === current;
                    },
                    requireOtpAndRun: async function (onVerified, onError) {
                        const email = (emailInput.value || '').trim().toLowerCase();
                        if (verifiedEmail !== null && verifiedEmail === email) {
                            return onVerified();
                        }
                        const origText = submitBtn ? submitBtn.textContent : '';
                        if (submitBtn) {
                            submitBtn.disabled = true;
                            submitBtn.textContent = 'Sending OTP...';
                        }
                        try {
                            const res = await fetch('/api/auth/otp/send', {
                                method: 'POST',
                                headers: { 'Content-Type': 'application/json' },
                                body: JSON.stringify({ email, role: getActiveRole() })
                            });
                            const data = await res.json().catch(() => ({}));
                            if (!res.ok) {
                                const msg = data.message || data.error || 'Unable to send OTP to your email.';
                                if (typeof onError === 'function') onError(msg);
                                return;
                            }
                            activeEmail = email;
                            pendingCallback = onVerified;
                            otpInput.value = data.devOtp ? String(data.devOtp) : '';
                            descEl.innerHTML = data.devOtp
                                ? `Local dev mode (SMTP disabled): use OTP <strong>${data.devOtp}</strong> for <strong>${email}</strong> to complete verification.`
                                : `We sent a 6-digit OTP to <strong>${email}</strong>. Enter the OTP below to submit your account for Admin approval.`;
                            setModalMsg(data.message || 'OTP sent to your email.', false);
                            startModalCooldown(Number(data.resendCooldownSeconds || 60));
                            modal.style.display = 'flex';
                            setTimeout(() => otpInput.focus(), 50);
                        } catch (err) {
                            if (typeof onError === 'function') onError('Network error while sending OTP.');
                        } finally {
                            if (submitBtn) {
                                submitBtn.disabled = false;
                                submitBtn.textContent = origText;
                            }
                        }
                    },
                    reset: function () {
                        verifiedEmail = null;
                        otpInput.value = '';
                        clearInterval(cooldownTimer);
                        closeModal();
                    }
                };
            }

            const containerId = opts.containerId || (opts.formId + '-otp-box');
            if (document.getElementById(containerId)) return null;

            const box = document.createElement('div');
            box.id = containerId;
            box.style.cssText = 'margin:8px 0 12px;padding:12px;border:1px solid #e2e8f0;border-radius:10px;background:#f8fafc;font-size:13px;';
            box.innerHTML = `
                <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
                    <button type="button" class="ew-otp-send-btn" style="padding:7px 12px;border-radius:8px;border:none;background:#0f172a;color:#fff;font-weight:600;cursor:pointer;">Send OTP</button>
                    <span class="ew-otp-badge" style="font-size:12px;font-weight:600;color:#64748b;">Email verification required</span>
                </div>
                <div class="ew-otp-verify-row" style="display:none;margin-top:8px;gap:8px;align-items:center;flex-wrap:wrap;">
                    <input type="text" class="ew-otp-input" maxlength="6" inputmode="numeric" placeholder="Enter 6-digit OTP" style="padding:7px 10px;border:1px solid #cbd5e1;border-radius:8px;width:150px;letter-spacing:2px;font-weight:700;">
                    <button type="button" class="ew-otp-verify-btn" style="padding:7px 12px;border-radius:8px;border:none;background:#16a34a;color:#fff;font-weight:600;cursor:pointer;">Verify OTP</button>
                </div>
                <div class="ew-otp-msg" style="margin-top:6px;font-size:12px;font-weight:600;display:none;"></div>
            `;

            const anchor = emailInput.closest('.field-group, .sn-field') || emailInput.parentElement;
            if (anchor && anchor.parentElement) {
                anchor.parentElement.insertBefore(box, anchor.nextSibling);
            } else {
                form.insertBefore(box, form.firstChild);
            }

            const sendBtn = box.querySelector('.ew-otp-send-btn');
            const verifyRow = box.querySelector('.ew-otp-verify-row');
            const otpInput = box.querySelector('.ew-otp-input');
            const verifyBtn = box.querySelector('.ew-otp-verify-btn');
            const badge = box.querySelector('.ew-otp-badge');
            const msgEl = box.querySelector('.ew-otp-msg');

            function setMsg(text, isErr) {
                msgEl.textContent = text;
                msgEl.style.display = 'block';
                msgEl.style.color = isErr ? '#b91c1c' : '#15803d';
            }

            function syncSubmitState() {
                const current = (emailInput.value || '').trim().toLowerCase();
                const isVerified = verifiedEmail !== null && verifiedEmail === current;
                if (submitBtn) {
                    submitBtn.disabled = !isVerified;
                    submitBtn.style.opacity = isVerified ? '1' : '0.6';
                }
                if (isVerified) {
                    badge.textContent = 'Email verified';
                    badge.style.color = '#15803d';
                } else {
                    badge.textContent = 'Email verification required';
                    badge.style.color = '#64748b';
                }
                return isVerified;
            }

            function startCooldown(seconds) {
                clearInterval(cooldownTimer);
                cooldownRemaining = seconds;
                sendBtn.disabled = true;
                sendBtn.textContent = `Resend OTP (${cooldownRemaining}s)`;
                cooldownTimer = setInterval(() => {
                    cooldownRemaining -= 1;
                    if (cooldownRemaining <= 0) {
                        clearInterval(cooldownTimer);
                        sendBtn.disabled = false;
                        sendBtn.textContent = 'Resend OTP';
                    } else {
                        sendBtn.textContent = `Resend OTP (${cooldownRemaining}s)`;
                    }
                }, 1000);
            }

            emailInput.addEventListener('input', () => {
                const current = (emailInput.value || '').trim().toLowerCase();
                if (verifiedEmail !== null && verifiedEmail !== current) {
                    verifiedEmail = null;
                    setMsg('Email changed. Please verify the new email with OTP.', true);
                }
                syncSubmitState();
            });

            sendBtn.addEventListener('click', async () => {
                const email = (emailInput.value || '').trim().toLowerCase();
                if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
                    emailInput.focus();
                    return setMsg('Please enter a valid email address first.', true);
                }
                sendBtn.disabled = true;
                sendBtn.textContent = 'Sending...';
                try {
                    const res = await fetch('/api/auth/otp/send', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ email, role: getActiveRole() })
                    });
                    const data = await res.json().catch(() => ({}));
                    if (!res.ok) {
                        sendBtn.disabled = false;
                        sendBtn.textContent = 'Send OTP';
                        return setMsg(data.message || data.error || 'Failed to send OTP.', true);
                    }
                    verifyRow.style.display = 'flex';
                    if (data.devOtp) {
                        otpInput.value = String(data.devOtp);
                    }
                    setMsg(data.message || 'OTP sent to your email.', false);
                    startCooldown(Number(data.resendCooldownSeconds || 60));
                } catch (err) {
                    sendBtn.disabled = false;
                    sendBtn.textContent = 'Send OTP';
                    setMsg('Network error while sending OTP.', true);
                }
            });

            verifyBtn.addEventListener('click', async () => {
                const email = (emailInput.value || '').trim().toLowerCase();
                const otp = (otpInput.value || '').trim();
                if (!/^\d{6}$/.test(otp)) {
                    return setMsg('Please enter the 6-digit OTP from your email.', true);
                }
                verifyBtn.disabled = true;
                try {
                    const res = await fetch('/api/auth/otp/verify', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ email, role: getActiveRole(), otp })
                    });
                    const data = await res.json().catch(() => ({}));
                    if (!res.ok) {
                        verifyBtn.disabled = false;
                        return setMsg(data.message || data.error || 'Invalid OTP.', true);
                    }
                    verifiedEmail = email;
                    verifyRow.style.display = 'none';
                    setMsg(data.message || 'Email verified successfully!', false);
                    syncSubmitState();
                } catch (err) {
                    verifyBtn.disabled = false;
                    setMsg('Network error while verifying OTP.', true);
                }
            });

            syncSubmitState();

            return {
                isVerified: syncSubmitState,
                reset: function () {
                    verifiedEmail = null;
                    otpInput.value = '';
                    verifyRow.style.display = 'none';
                    msgEl.style.display = 'none';
                    clearInterval(cooldownTimer);
                    sendBtn.disabled = false;
                    sendBtn.textContent = 'Send OTP';
                    syncSubmitState();
                }
            };
        }
    };
})();
