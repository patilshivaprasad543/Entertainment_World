(function () {
    'use strict';

    var API_BASE = '/api/auth/events';
    var ROLE = 'EVENT_MANAGEMENT';

    var card = document.getElementById('jsp-ev-card');
    var statusEl = document.getElementById('jsp-ev-status');
    var views = {
        welcome: document.getElementById('jsp-ev-view-welcome'),
        signin: document.getElementById('jsp-ev-view-signin'),
        register: document.getElementById('jsp-ev-view-register')
    };

    function showStatus(text, type) {
        if (!statusEl) return;
        if (!text) {
            statusEl.className = 'hidden';
            statusEl.textContent = '';
            return;
        }
        statusEl.textContent = text;
        statusEl.className = 'mb-4 rounded-xl border px-3.5 py-2.5 text-xs font-semibold ' +
            (type === 'error' ? 'border-rose-200 bg-rose-50 text-rose-700' : 'border-emerald-200 bg-emerald-50 text-emerald-700');
    }

    function switchView(nextView) {
        showStatus('', '');
        if (card) {
            card.classList.add('is-curtain-anim');
            card.setAttribute('data-view', nextView);
            window.setTimeout(function () {
                card.classList.remove('is-curtain-anim');
            }, 560);
        }
        Object.keys(views).forEach(function (k) {
            if (views[k]) views[k].classList.toggle('hidden', k !== nextView);
        });
    }

    document.querySelectorAll('[data-ev-switch]').forEach(function (btn) {
        btn.addEventListener('click', function () {
            switchView(btn.getAttribute('data-ev-switch'));
        });
    });

    async function parseJsonSafe(res) {
        var ct = res.headers.get('content-type') || '';
        if (ct.indexOf('application/json') !== -1) return res.json().catch(function () { return {}; });
        var text = await res.text().catch(function () { return ''; });
        var cleaned = text.replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim();
        return cleaned ? { message: cleaned.slice(0, 220) } : {};
    }

    // Password toggle
    var loginPw = document.getElementById('jsp-ev-login-pw');
    var toggleLoginPw = document.getElementById('jsp-ev-toggle-login-pw');
    if (toggleLoginPw && loginPw) {
        toggleLoginPw.addEventListener('click', function () {
            var isPw = loginPw.type === 'password';
            loginPw.type = isPw ? 'text' : 'password';
            toggleLoginPw.textContent = isPw ? 'Hide' : 'Show';
        });
    }

    // Sign In
    document.getElementById('jsp-ev-signin-form')?.addEventListener('submit', async function (e) {
        e.preventDefault();
        var email = (document.getElementById('jsp-ev-login-email').value || '').trim();
        var pw = loginPw ? loginPw.value : '';
        if (!email || !pw) {
            showStatus('Please enter both email and password.', 'error');
            return;
        }
        showStatus('', '');
        try {
            var res = await fetch(API_BASE + '/login', {
                method: 'POST',
                credentials: 'include',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ email: email, password: pw })
            });
            var data = await parseJsonSafe(res);
            if (!res.ok || data.success === false) {
                showStatus(data.message || data.error || ('Login failed (' + res.status + ').'), 'error');
                return;
            }
            sessionStorage.setItem('ew_session_' + ROLE, JSON.stringify({
                fullName: data.fullName,
                email: data.email,
                role: data.role,
                profilePhotoUrl: data.profilePhotoUrl || ''
            }));
            showStatus(data.message || 'Sign in successful! Redirecting...', 'success');
            window.location.href = data.redirectUrl || '/dashboards/events.html';
        } catch (err) {
            showStatus('Unable to reach the server. Please try again.', 'error');
        }
    });

    // Registration -> Send OTP
    var otpModal = document.getElementById('jsp-ev-otp-modal');
    var otpMsg = document.getElementById('jsp-ev-otp-msg');
    document.getElementById('jsp-ev-reg-form')?.addEventListener('submit', async function (e) {
        e.preventDefault();
        var name = document.getElementById('jsp-ev-reg-name').value.trim();
        var org = document.getElementById('jsp-ev-reg-org').value.trim();
        var email = document.getElementById('jsp-ev-reg-email').value.trim();
        var docType = document.getElementById('jsp-ev-reg-doctype').value;
        var docNum = document.getElementById('jsp-ev-reg-docnum').value.trim();
        var file = document.getElementById('jsp-ev-reg-file').files[0];
        var pw = document.getElementById('jsp-ev-reg-pw').value;
        var confirm = document.getElementById('jsp-ev-reg-confirm').value;

        if (!name || !org || !email || !docType || !docNum) {
            showStatus('Please complete all required agency and document fields.', 'error');
            return;
        }
        if (!file) {
            showStatus('Please upload a verification document file (PDF / Image).', 'error');
            return;
        }
        if (pw.length < 6) {
            showStatus('Password must be at least 6 characters.', 'error');
            return;
        }
        if (pw !== confirm) {
            showStatus('Passwords do not match.', 'error');
            return;
        }
        var regTerms = document.getElementById('register-terms');
        if (regTerms && !regTerms.checked) {
            showStatus('Please read and accept the Terms & Conditions to complete registration.', 'error');
            regTerms.focus();
            return;
        }

        try {
            var res = await fetch('/api/auth/otp/send', {
                method: 'POST',
                credentials: 'include',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ email: email, role: ROLE })
            });
            var data = await parseJsonSafe(res);
            if (!res.ok || data.success === false) {
                showStatus(data.message || 'Unable to send verification OTP.', 'error');
                return;
            }
            document.getElementById('jsp-ev-otp-code').value = '';
            if (otpMsg) otpMsg.textContent = 'Verification code sent to ' + email + '.';
            otpModal?.classList.remove('hidden');
        } catch (err) {
            showStatus('Unable to reach OTP service. Please try again.', 'error');
        }
    });

    document.getElementById('jsp-ev-otp-cancel')?.addEventListener('click', function () {
        otpModal?.classList.add('hidden');
    });

    // Verify OTP & Submit FormData
    document.getElementById('jsp-ev-otp-form')?.addEventListener('submit', async function (e) {
        e.preventDefault();
        var code = document.getElementById('jsp-ev-otp-code').value.trim();
        var email = document.getElementById('jsp-ev-reg-email').value.trim();
        if (!code) {
            if (otpMsg) otpMsg.textContent = 'Please enter the 6-digit verification code.';
            return;
        }
        try {
            var vRes = await fetch('/api/auth/otp/verify', {
                method: 'POST',
                credentials: 'include',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ email: email, role: ROLE, otp: code })
            });
            var vData = await parseJsonSafe(vRes);
            if (!vRes.ok || vData.success === false) {
                if (otpMsg) otpMsg.textContent = vData.message || 'Invalid or expired OTP.';
                return;
            }

            var fd = new FormData();
            fd.append('fullName', document.getElementById('jsp-ev-reg-name').value.trim());
            fd.append('email', email);
            fd.append('password', document.getElementById('jsp-ev-reg-pw').value);
            fd.append('organizationName', document.getElementById('jsp-ev-reg-org').value.trim());
            fd.append('documentType', document.getElementById('jsp-ev-reg-doctype').value);
            fd.append('documentNumber', document.getElementById('jsp-ev-reg-docnum').value.trim());
            fd.append('documentFile', document.getElementById('jsp-ev-reg-file').files[0]);
            var ref = document.getElementById('jsp-ev-reg-ref').value.trim();
            if (ref) fd.append('referralCode', ref);

            var rRes = await fetch(API_BASE + '/register', { method: 'POST', credentials: 'include', body: fd });
            var rData = await parseJsonSafe(rRes);
            otpModal?.classList.add('hidden');
            if (!rRes.ok || rData.success === false) {
                showStatus(rData.message || 'Registration failed.', 'error');
                return;
            }
            document.getElementById('jsp-ev-login-email').value = rData.email || email;
            switchView('signin');
            showStatus(rData.message || 'Registration submitted and sent for Admin approval.', 'success');
        } catch (err) {
            if (otpMsg) otpMsg.textContent = 'Unable to verify OTP right now.';
        }
    });

    // Forgot Password Modal
    var fpModal = document.getElementById('jsp-ev-fp-modal');
    var fpMsg = document.getElementById('jsp-ev-fp-msg');
    var fpS1 = document.getElementById('jsp-ev-fp-step1');
    var fpS2 = document.getElementById('jsp-ev-fp-step2');
    var fpS3 = document.getElementById('jsp-ev-fp-step3');
    function setFpStep(n) {
        fpS1?.classList.toggle('hidden', n !== 1);
        fpS2?.classList.toggle('hidden', n !== 2);
        fpS3?.classList.toggle('hidden', n !== 3);
    }
    function setFpMsg(text, ok) {
        if (!fpMsg) return;
        fpMsg.textContent = text;
        fpMsg.className = 'mb-3 text-xs font-semibold ' + (ok ? 'text-emerald-700' : 'text-rose-700');
    }
    document.getElementById('jsp-ev-open-fp')?.addEventListener('click', function () {
        setFpStep(1);
        fpMsg?.classList.add('hidden');
        fpModal?.classList.remove('hidden');
    });
    document.getElementById('jsp-ev-fp-close')?.addEventListener('click', function () {
        fpModal?.classList.add('hidden');
    });
    document.getElementById('jsp-ev-fp-send')?.addEventListener('click', async function () {
        var email = document.getElementById('jsp-ev-fp-email').value.trim();
        if (!email) { setFpMsg('Please enter your registered email.', false); return; }
        var res = await fetch('/api/auth/otp/forgot/send', {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ email: email, role: ROLE })
        });
        var data = await parseJsonSafe(res);
        if (!res.ok || data.success === false) { setFpMsg(data.message || 'Failed to send reset OTP.', false); return; }
        setFpStep(2);
        setFpMsg(data.message || 'Reset OTP sent to your email.', true);
    });
    document.getElementById('jsp-ev-fp-verify')?.addEventListener('click', async function () {
        var email = document.getElementById('jsp-ev-fp-email').value.trim();
        var otp = document.getElementById('jsp-ev-fp-otp').value.trim();
        var res = await fetch('/api/auth/otp/forgot/verify', {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ email: email, role: ROLE, otp: otp })
        });
        var data = await parseJsonSafe(res);
        if (!res.ok || data.success === false) { setFpMsg(data.message || 'Invalid OTP.', false); return; }
        setFpStep(3);
        setFpMsg('OTP verified. Enter your new password.', true);
    });
    fpS3?.addEventListener('submit', async function (e) {
        e.preventDefault();
        var email = document.getElementById('jsp-ev-fp-email').value.trim();
        var newPassword = document.getElementById('jsp-ev-fp-newpw').value;
        var res = await fetch('/api/auth/otp/forgot/reset', {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ email: email, role: ROLE, newPassword: newPassword })
        });
        var data = await parseJsonSafe(res);
        if (!res.ok || data.success === false) { setFpMsg(data.message || 'Reset failed.', false); return; }
        fpModal?.classList.add('hidden');
        document.getElementById('jsp-ev-login-email').value = email;
        switchView('signin');
        showStatus(data.message || 'Password updated. You can sign in now.', 'success');
    });

    // Terms modal
    var termsModal = document.getElementById('jsp-ev-terms-modal');
    document.getElementById('jsp-ev-open-terms')?.addEventListener('click', function () { termsModal?.classList.remove('hidden'); });
    document.getElementById('jsp-ev-terms-close')?.addEventListener('click', function () { termsModal?.classList.add('hidden'); });
})();
