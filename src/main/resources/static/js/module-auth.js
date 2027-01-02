(() => {
    const getRole = () => document.body.dataset.role;
    const getApiBase = () => document.body.dataset.endpoint;
    const getMode = () => document.body.dataset.mode || 'standard';
    const role = getRole();
    const apiBase = getApiBase();
    const mode = getMode();

    const tabButtons = document.querySelectorAll('.tab-btn');
    const loginForm = document.getElementById('panel-login');
    const registerForm = document.getElementById('panel-register');
    const statusBanner = document.getElementById('status-banner');
    const photoInput = document.getElementById('register-photo');
    const photoPreview = document.getElementById('photo-preview');

    if (mode === 'brand-simple') {
        ['register-doc-type', 'register-doc-number', 'register-doc-file'].forEach((id) => {
            const field = document.getElementById(id);
            if (!field) return;
            field.required = false;
            const wrapper = id === 'register-doc-file' ? field.closest('.field-group') : field.closest('.field-row');
            if (wrapper) wrapper.hidden = true;
        });
        const submit = document.getElementById('register-submit');
        if (submit) submit.textContent = 'Create Brand Account';
    }

    function showStatus(message, type) {
        statusBanner.textContent = message;
        statusBanner.className = `status-banner ${type}`;
        statusBanner.hidden = false;
        statusBanner.scrollIntoView({ behavior: 'smooth', block: 'center' });
    }

    function clearStatus() {
        statusBanner.hidden = true;
        statusBanner.textContent = '';
    }

    function switchTab(targetTab) {
        if (!registerForm) return;
        clearStatus();
        const isLogin = targetTab === 'login';
        tabButtons.forEach((btn) => {
            const active = btn.dataset.tab === targetTab;
            btn.classList.toggle('active', active);
            btn.setAttribute('aria-selected', String(active));
        });
        loginForm.hidden = !isLogin;
        registerForm.hidden = isLogin;
        document.dispatchEvent(new CustomEvent('ew:tabchange', { detail: { tab: targetTab } }));
    }

    tabButtons.forEach((btn) => {
        btn.addEventListener('click', () => switchTab(btn.dataset.tab));
    });

    if (photoInput && photoPreview) {
        photoInput.addEventListener('change', () => {
            const file = photoInput.files && photoInput.files[0];
            if (!file) {
                photoPreview.hidden = true;
                photoPreview.src = '';
                return;
            }
            photoPreview.src = URL.createObjectURL(file);
            photoPreview.hidden = false;
        });
    }

    document.querySelectorAll('.toggle-password').forEach((btn) => {
        btn.addEventListener('click', () => {
            const input = document.getElementById(btn.dataset.target);
            const show = input.type === 'password';
            input.type = show ? 'text' : 'password';
            btn.textContent = show ? 'Hide' : 'Show';
            btn.setAttribute('aria-label', show ? 'Hide password' : 'Show password');
        });
    });

    async function sendRequest(url, options, submitBtn, onSuccess) {
        clearStatus();
        submitBtn.disabled = true;

        try {
            const response = await fetch(url, options);
            const contentType = response.headers.get('content-type') || '';
            let data = {};
            if (contentType.includes('application/json')) {
                data = await response.json().catch(() => ({}));
            } else {
                const rawText = await response.text().catch(() => '');
                const cleaned = rawText.replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim();
                data = cleaned ? { message: cleaned.slice(0, 220) } : {};
            }

            if (!response.ok || data.success === false) {
                showStatus(data.message || data.error || `Request failed (${response.status}).`, 'error');
                return;
            }
            onSuccess(data);
        } catch (err) {
            showStatus('Unable to reach the server. Please try again.', 'error');
        } finally {
            submitBtn.disabled = false;
        }
    }

    loginForm.addEventListener('submit', (event) => {
        event.preventDefault();
        const email = document.getElementById('login-email').value.trim();
        const password = document.getElementById('login-password').value;

        if (!email || !password) {
            showStatus('Please enter both email and password.', 'error');
            return;
        }

        const curRole = getRole();
        const curApiBase = getApiBase();
        const submitBtn = document.getElementById('login-submit');
        sendRequest(
            `${curApiBase}/login`,
            {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ email, password })
            },
            submitBtn,
            (data) => {
                const savedPhoto = data.profilePhotoUrl || '';
                const effectiveRole = data.role || curRole;
                try { sessionStorage.setItem('ew_tab_portal_role', String(effectiveRole || '').toUpperCase()); } catch (_) {}

                sessionStorage.setItem(`ew_session_${effectiveRole}`, JSON.stringify({
                    fullName: data.fullName,
                    email: data.email,
                    role: data.role,
                    professionalCategory: data.professionalCategory,
                    actingStartAge: data.actingStartAge,
                    dateOfBirth: data.dateOfBirth,
                    experienceCategory: data.experienceCategory,
                    gender: data.gender,
                    profilePhotoUrl: savedPhoto
                }));
                if (curRole === 'BRAND') {
                    const brandSession = { fullName: data.fullName, email: data.email, role: data.role, password: password };
                    sessionStorage.setItem('ew_active_user', JSON.stringify(brandSession));
                    localStorage.setItem('ew_active_user', JSON.stringify(brandSession));
                }
                if (curRole !== 'ADMIN') {
                    showStatus(data.message, 'success');
                }
                if (curRole === 'BRAND') window.location.replace(data.redirectUrl);
                else window.location.href = data.redirectUrl;
            }
        );
    });

    if (!registerForm) return;

    const regCategoryEl = document.getElementById('register-category');
    const regStartAgeEl = document.getElementById('register-start-age');
    const regDobEl = document.getElementById('register-dob');
    const regGenderEl = document.getElementById('register-gender');
    const regExperienceEl = document.getElementById('register-experience');

    function getTodayIso() {
        const now = new Date();
        const y = now.getFullYear();
        const m = String(now.getMonth() + 1).padStart(2, '0');
        const d = String(now.getDate()).padStart(2, '0');
        return `${y}-${m}-${d}`;
    }

    function calculateAgeFromDob(dobStr) {
        if (!dobStr) return null;
        const dob = new Date(dobStr + 'T00:00:00');
        if (Number.isNaN(dob.getTime())) return null;
        const today = new Date();
        let age = today.getFullYear() - dob.getFullYear();
        const monthDiff = today.getMonth() - dob.getMonth();
        if (monthDiff < 0 || (monthDiff === 0 && today.getDate() < dob.getDate())) {
            age -= 1;
        }
        return age;
    }

    function getExpectedExperienceOption(yearsExp) {
        if (yearsExp <= 1) return 'Fresher (0-1 years)';
        if (yearsExp <= 3) return 'Intermediate (1-3 years)';
        if (yearsExp <= 7) return 'Experienced (3-7 years)';
        return 'Senior / Veteran (7+ years)';
    }

    function applyCategoryGenderRestriction() {
        if (!regCategoryEl || !regGenderEl) return;
        const cat = regCategoryEl.value;
        const lockedGender = cat === 'Actor' ? 'Male' : cat === 'Actress' ? 'Female' : '';

        Array.from(regGenderEl.options).forEach((opt) => {
            if (!opt.value) {
                opt.disabled = Boolean(lockedGender);
                return;
            }
            opt.disabled = lockedGender ? opt.value !== lockedGender : false;
        });

        if (lockedGender) {
            regGenderEl.value = lockedGender;
        }
    }

    function applyAgeAndExperienceRestriction() {
        if (!regDobEl || !regStartAgeEl || !regExperienceEl) return;
        const todayIso = getTodayIso();
        regDobEl.max = todayIso;

        const currentAge = calculateAgeFromDob(regDobEl.value);
        if (currentAge !== null && currentAge >= 1) {
            regStartAgeEl.max = String(currentAge);
        } else {
            regStartAgeEl.max = '100';
        }

        const startAge = Number(regStartAgeEl.value);
        if (currentAge !== null && startAge >= 1 && startAge <= currentAge) {
            const yearsExp = currentAge - startAge;
            const expectedExp = getExpectedExperienceOption(yearsExp);
            Array.from(regExperienceEl.options).forEach((opt) => {
                if (!opt.value) {
                    opt.disabled = true;
                    return;
                }
                opt.disabled = opt.value !== expectedExp;
            });
            regExperienceEl.value = expectedExp;
        } else {
            Array.from(regExperienceEl.options).forEach((opt) => {
                opt.disabled = false;
            });
        }
    }

    if (mode === 'professional' || regCategoryEl) {
        if (regDobEl) regDobEl.max = getTodayIso();
        regCategoryEl?.addEventListener('change', applyCategoryGenderRestriction);
        regDobEl?.addEventListener('change', applyAgeAndExperienceRestriction);
        regStartAgeEl?.addEventListener('input', applyAgeAndExperienceRestriction);
    }

    const useDeferredOtp = role !== 'ADMIN';

    const otpGate = (window.EWEmailOtpGate && registerForm && role && role !== 'ADMIN')
        ? window.EWEmailOtpGate.attach({
            formId: 'panel-register',
            emailInputId: 'register-email',
            submitBtnId: 'register-submit',
            role: role,
            getRole: getRole,
            deferUntilSubmit: useDeferredOtp
        })
        : null;

    document.addEventListener('ew:reg-role-change', () => {
        otpGate?.reset?.();
        clearStatus();
    });

    registerForm.addEventListener('submit', (event) => {
        event.preventDefault();
        if (!useDeferredOtp && otpGate && !otpGate.isVerified()) {
            showStatus('Please verify your email address with OTP before completing registration.', 'error');
            return;
        }
        const fullName = document.getElementById('register-name').value.trim();
        const email = document.getElementById('register-email').value.trim();
        const password = document.getElementById('register-password').value;
        const confirmPassword = document.getElementById('register-confirm').value;

        if (!fullName || !email || !password || !confirmPassword) {
            showStatus('Please fill in all required fields.', 'error');
            return;
        }
        if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
            showStatus('Please enter a valid email address.', 'error');
            document.getElementById('register-email')?.focus();
            return;
        }
        if (password.length < 6) {
            showStatus('Password must be at least 6 characters.', 'error');
            document.getElementById('register-password')?.focus();
            return;
        }
        if (password !== confirmPassword) {
            showStatus('Passwords do not match.', 'error');
            document.getElementById('register-confirm')?.focus();
            return;
        }

        const registerTerms = document.getElementById('register-terms');
        if (registerTerms && !registerTerms.checked) {
            showStatus('Please accept the Terms & Conditions to continue.', 'error');
            registerTerms.focus();
            return;
        }

        const registerPrivacy = document.getElementById('register-privacy');
        if (registerPrivacy && !registerPrivacy.checked) {
            showStatus('Please accept the Privacy Policy to continue.', 'error');
            registerPrivacy.focus();
            return;
        }

        const submitBtn = document.getElementById('register-submit');
        const referralCode = document.getElementById('register-referral-code')?.value.trim() || '';
        const runWithOtp = (submitFn) => {
            if (useDeferredOtp && otpGate && !otpGate.isVerified()) {
                otpGate.requireOtpAndRun(submitFn, (errMsg) => showStatus(errMsg, 'error'));
                return;
            }
            submitFn();
        };
        const activeMode = getMode();
        const activeApiBase = getApiBase();
        if (activeMode === 'brand-simple') {
            const organizationName = document.getElementById('register-org').value.trim();
            const address = document.getElementById('register-address')?.value.trim() || '';
            if (!organizationName) {
                showStatus('Please enter your Brand / Agency name.', 'error');
                document.getElementById('register-org')?.focus();
                return;
            }
            if (!address) {
                showStatus('Please enter your Company / Brand address.', 'error');
                document.getElementById('register-address')?.focus();
                return;
            }
            runWithOtp(() => sendRequest(`${apiBase}/register`, {
                method: 'POST', headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ fullName, email, password, organizationName, address })
            }, submitBtn, (data) => {
                registerForm.reset();
                otpGate?.reset?.();
                switchTab('login');
                document.getElementById('login-email').value = data.email;
                showStatus(data.message || 'Brand registration submitted and sent for Admin approval.', 'success');
            }));
            return;
        }

        if (activeMode === 'professional') {
            const professionalCategory = document.getElementById('register-category').value;
            const actingStartAge = Number(document.getElementById('register-start-age').value);
            const dateOfBirth = document.getElementById('register-dob')?.value || '';
            const experienceCategory = document.getElementById('register-experience')?.value || '';
            const gender = document.getElementById('register-gender')?.value || '';
            const phone = document.getElementById('register-phone').value.trim();
            const city = document.getElementById('register-city').value.trim();
            const portfolioOrBio = document.getElementById('register-bio').value.trim();

            if (!professionalCategory || !phone || !city) {
                showStatus('Please select your category and enter phone & city.', 'error');
                return;
            }
            if (!dateOfBirth || !experienceCategory || !gender) {
                showStatus('Please provide your date of birth, experience category, and gender.', 'error');
                return;
            }
            if (!actingStartAge || actingStartAge < 1 || actingStartAge > 100) {
                showStatus('Please enter a valid acting started age (1-100).', 'error');
                return;
            }
            if (professionalCategory === 'Actor' && gender !== 'Male') {
                showStatus('Category "Actor" requires Gender to be Male.', 'error');
                return;
            }
            if (professionalCategory === 'Actress' && gender !== 'Female') {
                showStatus('Category "Actress" requires Gender to be Female.', 'error');
                return;
            }
            const currentAge = calculateAgeFromDob(dateOfBirth);
            if (currentAge === null || currentAge < 1) {
                showStatus('Please enter a valid Date of Birth in the past.', 'error');
                return;
            }
            if (professionalCategory === 'Child Artist' && currentAge >= 18) {
                showStatus('Child Artist category is restricted to age under 18.', 'error');
                return;
            }
            if (actingStartAge > currentAge) {
                showStatus(`Acting started age (${actingStartAge}) cannot be greater than your current age (${currentAge}).`, 'error');
                return;
            }
            const expectedExp = getExpectedExperienceOption(currentAge - actingStartAge);
            if (experienceCategory !== expectedExp) {
                applyAgeAndExperienceRestriction();
                showStatus(`Based on your age (${currentAge}) and starting age (${actingStartAge}), Experience Category must be "${expectedExp}".`, 'error');
                return;
            }
            if (!photoInput.files || photoInput.files.length === 0) {
                showStatus('Please upload a profile photo (mandatory).', 'error');
                return;
            }
            if (!portfolioOrBio) {
                showStatus('Please enter your Portfolio Link / Short Bio.', 'error');
                return;
            }

            const formData = new FormData();
            formData.append('fullName', fullName);
            formData.append('email', email);
            formData.append('password', password);
            formData.append('professionalCategory', professionalCategory);
            formData.append('actingStartAge', String(actingStartAge));
            formData.append('dateOfBirth', dateOfBirth);
            formData.append('experienceCategory', experienceCategory);
            formData.append('gender', gender);
            formData.append('phone', phone);
            formData.append('city', city);
            formData.append('portfolioOrBio', portfolioOrBio);
            formData.append('photoFile', photoInput.files[0]);
            if (referralCode) formData.append('referralCode', referralCode);

            runWithOtp(() => sendRequest(
                `${activeApiBase}/register`,
                {
                    method: 'POST',
                    body: formData
                },
                submitBtn,
                (data) => {
                    registerForm.reset();
                    otpGate?.reset?.();
                    if (photoPreview) {
                        photoPreview.hidden = true;
                        photoPreview.src = '';
                    }
                    switchTab('login');
                    document.getElementById('login-email').value = data.email;
                    showStatus(`${data.message} You can now sign in.`, 'success');
                }
            ));
            return;
        }

        if (mode === 'document-verification') {
            const organizationName = document.getElementById('register-org').value.trim();
            const documentType = document.getElementById('register-doc-type').value;
            const documentNumber = document.getElementById('register-doc-number').value.trim();
            const fileInput = document.getElementById('register-doc-file');

            const optionalProfileFields = [
                { id: 'register-designation', param: 'designation', label: 'Designation' },
                { id: 'register-phone', param: 'phone', label: 'Phone Number' },
                { id: 'register-alt-phone', param: 'alternatePhone', label: 'Alternate Phone' },
                { id: 'register-years', param: 'yearsInBusiness', label: 'Years in Business', type: 'int' },
                { id: 'register-venues', param: 'venuesManaged', label: 'Venues Managed', type: 'int' },
                { id: 'register-country', param: 'country', label: 'Country' },
                { id: 'register-state', param: 'state', label: 'State' },
                { id: 'register-city', param: 'city', label: 'City' },
                { id: 'register-area', param: 'area', label: 'Area / Locality' },
                { id: 'register-address', param: 'address', label: 'Business Address' },
                { id: 'register-pincode', param: 'pincode', label: 'Pincode' },
                { id: 'register-about', param: 'aboutUs', label: 'Business Description' },
                { id: 'register-website', param: 'websiteUrl', label: 'Business Website URL', type: 'url' }
            ];

            const collectedProfileParams = [];
            for (const field of optionalProfileFields) {
                const el = document.getElementById(field.id);
                if (!el) continue;
                let val = el.value.trim();
                if (el.hasAttribute('required') && !val) {
                    showStatus(`Please enter ${field.label}.`, 'error');
                    el.focus();
                    return;
                }
                if (val && field.type === 'int') {
                    if (!/^\d+$/.test(val)) {
                        showStatus(`Please enter a valid whole number for ${field.label}.`, 'error');
                        el.focus();
                        return;
                    }
                }
                if (val && field.type === 'url' && !/^https?:\/\//i.test(val)) {
                    val = `https://${val}`;
                }
                if (val) {
                    collectedProfileParams.push([field.param, val]);
                }
            }

            if (!organizationName || !documentType || !documentNumber) {
                showStatus('Please enter organization name, document type, and document number.', 'error');
                return;
            }
            if (!fileInput.files || fileInput.files.length === 0) {
                showStatus('Please upload a verification document file.', 'error');
                fileInput?.focus();
                return;
            }

            const formData = new FormData();
            formData.append('fullName', fullName);
            formData.append('email', email);
            formData.append('password', password);
            formData.append('organizationName', organizationName);
            formData.append('documentType', documentType);
            formData.append('documentNumber', documentNumber);
            formData.append('documentFile', fileInput.files[0]);

            for (const [param, val] of collectedProfileParams) {
                formData.append(param, val);
            }

            const logoFile = document.getElementById('register-logo-file')?.files?.[0];
            if (logoFile) formData.append('logoFile', logoFile);
            const coverFile = document.getElementById('register-cover-file')?.files?.[0];
            if (coverFile) formData.append('coverFile', coverFile);

            if (registerTerms) formData.append('acceptedTerms', String(registerTerms.checked));
            if (registerPrivacy) formData.append('acceptedPrivacyPolicy', String(registerPrivacy.checked));
            if (referralCode) formData.append('referralCode', referralCode);

            const submitVendorDocRegistration = () => {
                sendRequest(
                    `${apiBase}/register`,
                    {
                        method: 'POST',
                        body: formData
                    },
                    submitBtn,
                    (data) => {
                        registerForm.reset();
                        otpGate?.reset?.();
                            switchTab('login');
                        document.getElementById('login-email').value = data.email;
                        showStatus(data.message || 'Registration submitted and sent for Admin approval.', 'success');
                    }
                );
            };
            if (useDeferredOtp && otpGate && !otpGate.isVerified()) {
                otpGate.requireOtpAndRun(submitVendorDocRegistration, (errMsg) => showStatus(errMsg, 'error'));
                return;
            }
            submitVendorDocRegistration();
            return;
        }

        if (mode === 'investor') {
            const companyName = document.getElementById('register-company-name')?.value.trim() || '';
            const companyRegNumber = document.getElementById('register-company-reg')?.value.trim() || '';
            const companyPan = (document.getElementById('register-company-pan')?.value.trim() || '').toUpperCase();
            const companyGstNumber = (document.getElementById('register-company-gst')?.value.trim() || '').toUpperCase();
            if (!companyName || !companyRegNumber || !companyPan || !companyGstNumber) {
                showStatus('Please enter Company Name, Company Reg Number, Company PAN, and Company GST Number for KYB verification.', 'error');
                return;
            }
            const formData = new FormData();
            formData.append('fullName', fullName);
            formData.append('email', email);
            formData.append('password', password);
            formData.append('phone', document.getElementById('register-phone')?.value.trim() || '');
            formData.append('firmName', document.getElementById('register-firm')?.value.trim() || '');
            formData.append('companyName', companyName);
            formData.append('companyRegNumber', companyRegNumber);
            formData.append('companyPan', companyPan);
            formData.append('companyGstNumber', companyGstNumber);
            formData.append('city', document.getElementById('register-city')?.value.trim() || '');
            formData.append('minTicketSize', document.getElementById('register-min-ticket')?.value.trim() || '0');
            formData.append('maxTicketSize', document.getElementById('register-max-ticket')?.value.trim() || '0');
            formData.append('investmentModel', document.getElementById('register-model')?.value || 'Equity');
            formData.append('preferredGenres', document.getElementById('register-genres')?.value.trim() || '');
            formData.append('bio', document.getElementById('register-bio')?.value.trim() || '');
            formData.append('documentType', document.getElementById('register-doc-type')?.value || '');
            formData.append('documentNumber', document.getElementById('register-doc-number')?.value.trim() || '');
            const docFile = document.getElementById('register-doc-file')?.files?.[0];
            if (docFile) formData.append('documentFile', docFile);
            if (referralCode) formData.append('referralCode', referralCode);

            runWithOtp(() => sendRequest(
                `${activeApiBase}/register`,
                { method: 'POST', body: formData },
                submitBtn,
                (data) => {
                    registerForm.reset();
                    otpGate?.reset?.();
                    switchTab('login');
                    document.getElementById('login-email').value = data.email;
                    showStatus(data.message || 'Investor registration submitted and sent for Admin approval.', 'success');
                }
            ));
            return;
        }

        if (activeMode === 'user' || activeMode === 'influencer') {
            const phone = document.getElementById('register-phone')?.value.trim() || '';
            const city = document.getElementById('register-city')?.value.trim() || '';
            const preferredLanguages = document.getElementById('register-languages')?.value.trim() || '';
            const portfolioOrBio = document.getElementById('register-bio')?.value.trim() || '';

            runWithOtp(() => sendRequest(
                `${activeApiBase}/register`,
                {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        fullName,
                        email,
                        password,
                        phone,
                        city,
                        preferredLanguages,
                        portfolioOrBio,
                        referralCode
                    })
                },
                submitBtn,
                (data) => {
                    registerForm.reset();
                    otpGate?.reset?.();
                    switchTab('login');
                    document.getElementById('login-email').value = data.email;
                    showStatus(data.message, 'success');
                }
            ));
        }
    });

    // Terms & Conditions Modal
    const termsModal = document.getElementById('terms-modal');
    const termsCloseBtn = document.getElementById('terms-modal-close');
    const termsAcceptBtn = document.getElementById('terms-modal-accept');

    function closeTermsModal() {
        if (termsModal) termsModal.hidden = true;
    }

    document.querySelectorAll('[data-open-terms]').forEach((btn) => {
        btn.addEventListener('click', () => {
            if (termsModal) termsModal.hidden = false;
        });
    });

    termsCloseBtn?.addEventListener('click', closeTermsModal);
    termsAcceptBtn?.addEventListener('click', () => {
        const regTerms = document.getElementById('register-terms');
        if (regTerms) regTerms.checked = true;
        closeTermsModal();
    });
    termsModal?.addEventListener('click', (e) => {
        if (e.target === termsModal) closeTermsModal();
    });

    // Professional Dashboard Video Tour Modal (Talentrack-inspired 16:9 HTML5 Video Stream)
    const tourModal = document.getElementById('tour-modal');
    const openTourBtn = document.getElementById('open-video-tour');
    const closeTourBtn = document.getElementById('tour-modal-close');
    const tourCanvas = document.getElementById('tour-canvas');
    const tourVideo = document.getElementById('tour-video');
    const tourChaptersEl = document.getElementById('tour-chapters');
    const tourChapterPill = document.getElementById('tour-chapter-pill');
    const tourTimeLabel = document.getElementById('tour-time-label');
    const tourProgressTrack = document.getElementById('tour-progress-track');
    const tourProgressBar = document.getElementById('tour-progress-bar');
    const tourPlayBtn = document.getElementById('tour-play-btn');
    const tourPrevBtn = document.getElementById('tour-prev-btn');
    const tourNextBtn = document.getElementById('tour-next-btn');
    const tourSoundBtn = document.getElementById('tour-sound-btn');
    const tourFullscreenBtn = document.getElementById('tour-fullscreen-btn');
    const tourDemoBtn = document.getElementById('tour-try-demo');

    const ACTOR_TOUR_CHAPTERS = [
        {
            tag: 'STEP 01 • DIGITAL PORTFOLIO',
            imageUrl: '/images/tour/tour-step1.jpg',
            title: 'Create Your Verified Talent Portfolio',
            subtitle: 'Register as Actor, Model, Singer, Dancer, Anchor, or Influencer. Upload headshots, showreels & audio clips.',
            narration: 'Step one: Create your verified talent portfolio. Register as an actor, model, singer, dancer, anchor, or influencer, and upload your headshots, showreels, and audio clips.',
            cards: [
                { label: 'Verified Profile', desc: 'Shareable digital resume' },
                { label: '5–50 Showreels', desc: 'Video & monologue reels' },
                { label: 'Smart Matching', desc: 'Matched by skills & city' }
            ]
        },
        {
            tag: 'STEP 02 • DISCOVER & INVITATIONS',
            imageUrl: '/images/tour/tour-step2.jpg',
            title: 'Audition, Event & Brand Invitations',
            subtitle: 'Browse open casting calls and receive direct invitations for films, live events & brand campaigns.',
            narration: 'Step two: Discover audition, event, and brand invitations. Browse open casting calls and receive direct invitations for films, live events, and brand campaigns.',
            cards: [
                { label: 'Audition Invites', desc: 'In-person, Self-Tape, Live' },
                { label: 'Event Invites', desc: 'Award nights & premieres' },
                { label: 'Brand Collabs', desc: 'Direct offers & counter-bids' }
            ]
        },
        {
            tag: 'STEP 03 • APPLY & TRACK STATUS',
            imageUrl: '/images/tour/tour-step3.jpg',
            title: 'One-Click Apply & Online Auditions',
            subtitle: 'Submit self-tapes directly and track real-time status: Viewed, Shortlisted, or Audition Scheduled.',
            narration: 'Step three: Apply in one click and track your status. Submit self-tapes directly and follow real-time updates from viewed to shortlisted or audition scheduled.',
            cards: [
                { label: 'One-Click Apply', desc: 'Instant casting submission' },
                { label: 'Live Status', desc: 'Viewed → Shortlisted' },
                { label: 'Slot Confirm', desc: 'Confirm or reschedule fast' }
            ]
        },
        {
            tag: 'STEP 04 • NETWORK & PRO TOOLS',
            imageUrl: '/images/tour/tour-step4.jpg',
            title: 'Mutual Network Chat & Career Tools',
            subtitle: 'Connect with casting directors & producers—chat unlocks after both ends approve. Plus AI Portfolio & Media Kit.',
            narration: 'Step four: Connect with casting directors and producers in your mutual network. Direct chat unlocks after both sides approve, along with AI portfolio and media kit tools.',
            cards: [
                { label: '2-Way Approval', desc: 'Mutual consent before chat' },
                { label: 'Direct Chat', desc: 'Message verified recruiters' },
                { label: 'Pro Toolkit', desc: 'AI Practice & Media Kit' }
            ]
        }
    ];

    const VENDOR_TOUR_CHAPTERS = [
        {
            tag: 'STEP 01 • VENUES & SERVICES',
            imageUrl: '/images/vendor-slide-1.jpg',
            title: 'Showcase Venues, Studios & Services',
            subtitle: 'Register as a Venue & Studio Partner or Service Vendor. List banquet halls, auditoriums, shooting locations & rentals.',
            narration: 'Step one: Showcase your venues, studios, and production services. List banquet halls, auditoriums, shooting locations, and equipment rentals in one verified profile.',
            cards: [
                { label: 'Venue Listings', desc: 'Halls, resorts & studios' },
                { label: 'Service Categories', desc: 'Camera, audio, lighting & more' },
                { label: 'Verified Badge', desc: 'Build trust with productions' }
            ]
        },
        {
            tag: 'STEP 02 • CALENDAR & 360° TOURS',
            imageUrl: '/images/vendor-slide-2.jpg',
            title: 'Live Availability Calendar & 360° Tours',
            subtitle: 'Manage multi-city locations, block busy dates to prevent overlaps, and showcase panoramic 360° venue tours.',
            narration: 'Step two: Manage your live availability calendar and three-sixty venue tours. Block busy dates to prevent overlaps and showcase panoramic tours across all city branches.',
            cards: [
                { label: 'Live Calendar', desc: 'Zero double-bookings' },
                { label: '360° Venue Tour', desc: 'Interactive panoramic view' },
                { label: 'Multi-Location', desc: 'Control all city branches' }
            ]
        },
        {
            tag: 'STEP 03 • QUOTATIONS & BOOKINGS',
            imageUrl: '/images/vendor-slide-3.jpg',
            title: 'Instant Quotations & Booking Control',
            subtitle: 'Respond to enquiries, generate itemized PDF quotations, and track confirmed bookings & payments in real time.',
            narration: 'Step three: Send instant itemized PDF quotations and manage bookings. Respond to enquiries fast and track confirmed schedules and payments in real time.',
            cards: [
                { label: 'PDF Quotations', desc: 'Itemized quotes in seconds' },
                { label: 'Enquiry Inbox', desc: 'Accept or negotiate leads' },
                { label: 'Booking Status', desc: 'Confirmed & pending tracking' }
            ]
        },
        {
            tag: 'STEP 04 • ANALYTICS & TEAM',
            imageUrl: '/images/tour/tour-step4.jpg',
            title: 'Team Permissions, Analytics & Plans',
            subtitle: 'Assign staff roles, monitor monthly revenue charts, and scale your business with flexible subscription plans.',
            narration: 'Step four: Scale with team permissions, booking analytics, and flexible subscription plans. Track monthly revenue and venue performance from one dashboard.',
            cards: [
                { label: 'Team Access', desc: 'Managers & booking staff' },
                { label: 'Revenue Charts', desc: 'Monthly & venue insights' },
                { label: 'Growth Plans', desc: 'Unlock unlimited listings' }
            ]
        }
    ];

    const BRAND_TOUR_CHAPTERS = [
        {
            tag: 'STEP 01 • DISCOVER CREATORS',
            imageUrl: '/images/tour/tour-step2.jpg',
            title: 'Discover & Shortlist Verified Creators',
            subtitle: 'Search actors, models, and influencers by city, language, budget, and verified engagement metrics.',
            narration: 'Step one: Discover and shortlist verified creators. Search actors, models, and influencers by city, language, budget, and verified engagement metrics.',
            cards: [
                { label: 'Smart Filters', desc: 'City, language & budget' },
                { label: 'Wishlist Folders', desc: 'Organize campaign shortlists' },
                { label: 'Verified Talent', desc: 'Trusted creator profiles' }
            ]
        },
        {
            tag: 'STEP 02 • CAMPAIGNS & SQUADS',
            imageUrl: '/images/tour/tour-step1.jpg',
            title: 'Post Campaign Briefs & Build Squads',
            subtitle: 'Publish structured campaign briefs, manage deliverables, and group creators into Pro influencer squads.',
            narration: 'Step two: Post campaign briefs and build influencer squads. Publish deliverables and group creators together with automatic combined budget estimates.',
            cards: [
                { label: 'Campaign Studio', desc: 'Briefs, deliverables & rights' },
                { label: 'Team Builder', desc: 'Combine creators into squads' },
                { label: 'Direct Chat', desc: 'Message shortlisted talent' }
            ]
        },
        {
            tag: 'STEP 03 • ESCROW & INVOICES',
            imageUrl: '/images/tour/tour-step3.jpg',
            title: 'Escrow Protection & GST Invoices',
            subtitle: 'Review creator drafts, lock payments in escrow, and generate invoices with automatic 18% GST & 10% TDS.',
            narration: 'Step three: Protect payouts with escrow and GST invoices. Review uploaded drafts and generate invoices with automatic GST and TDS calculations.',
            cards: [
                { label: 'Escrow Control', desc: 'Approve drafts before payout' },
                { label: 'GST & TDS', desc: 'Automated invoice estimates' },
                { label: 'Creator Reviews', desc: 'Rate completed collaborations' }
            ]
        },
        {
            tag: 'STEP 04 • TEAM & GROWTH PLANS',
            imageUrl: '/images/tour/tour-step4.jpg',
            title: 'Manage Team Seats & Scale Plans',
            subtitle: 'Invite brand teammates and switch between Free, Premium, and Pro plans as your campaigns grow.',
            narration: 'Step four: Invite your brand teammates and scale your workspace plans from Free to Premium and Pro as your campaigns grow.',
            cards: [
                { label: 'Team Seats', desc: 'Collaborate with your team' },
                { label: 'Flexible Plans', desc: 'Free, Premium & Pro tiers' },
                { label: 'Live Alerts', desc: 'Track requests & deadlines' }
            ]
        }
    ];

    const USER_TOUR_CHAPTERS = [
        {
            tag: 'STEP 01 • MOVIES & STREAMING',
            imageUrl: '/images/tour/tour-step1.jpg',
            title: 'Discover Movies, Releases & Streaming',
            subtitle: 'Explore curated cinema releases, trailers, language picks, and upcoming premieres tailored to your taste.',
            narration: 'Step one: Discover movies, releases, and streaming picks. Explore curated cinema releases, trailers, and upcoming premieres tailored to your taste.',
            cards: [
                { label: 'Curated Picks', desc: 'Regional & global cinema' },
                { label: 'Language Filters', desc: 'English, Hindi & more' },
                { label: 'Release Alerts', desc: 'Never miss a premiere' }
            ]
        },
        {
            tag: 'STEP 02 • LIVE EVENTS & PREMIERES',
            imageUrl: '/images/tour/tour-step2.jpg',
            title: 'Discover Live Events & Premieres',
            subtitle: 'Explore award nights, film festivals, concerts, and exclusive fan meetups and connect with verified organizers.',
            narration: 'Step two: Discover live events and premieres. Explore award nights, film festivals, concerts, and exclusive fan meetups with verified organizers.',
            cards: [
                { label: 'Live Events', desc: 'Festivals & award nights' },
                { label: 'Enquiries', desc: 'Connect with organizers' },
                { label: 'Event Updates', desc: 'All details in one place' }
            ]
        },
        {
            tag: 'STEP 03 • BRAND DEALS & OFFERS',
            imageUrl: '/images/tour/tour-step3.jpg',
            title: 'Unlock Member Brand Deals & Offers',
            subtitle: 'Access partner discounts, merchandise drops, and limited-time entertainment offers curated for members.',
            narration: 'Step three: Unlock member brand deals and offers. Access partner discounts, merchandise drops, and limited-time entertainment offers.',
            cards: [
                { label: 'Member Perks', desc: 'Exclusive partner deals' },
                { label: 'Merch Drops', desc: 'Official film & show gear' },
                { label: 'Saved Offers', desc: 'Bookmark favorite deals' }
            ]
        },
        {
            tag: 'STEP 04 • TALENT UPDATES & HUB',
            imageUrl: '/images/tour/tour-step4.jpg',
            title: 'Follow Verified Talent & Creators',
            subtitle: 'Stay updated on your favorite actors, influencers, and upcoming casting showcases from one unified hub.',
            narration: 'Step four: Follow verified talent and creators. Stay updated on your favorite actors, influencers, and upcoming showcases from one unified hub.',
            cards: [
                { label: 'Talent Feed', desc: 'Verified actor updates' },
                { label: 'Unified Hub', desc: 'Bookings & saved items' },
                { label: 'Live Alerts', desc: 'Real-time notifications' }
            ]
        }
    ];

    const EVENT_TOUR_CHAPTERS = [
        {
            tag: 'STEP 01 • LIVE EVENTS & PREMIERES',
            imageUrl: '/images/tour/tour-step1.jpg',
            title: 'Create & Manage Live Shows & Premieres',
            subtitle: 'Publish film premieres, award nights, concerts, and red-carpet showcases from a verified agency workspace.',
            narration: 'Step one: Create and manage live shows and premieres. Publish film premieres, award nights, concerts, and red-carpet showcases from your verified agency workspace.',
            cards: [
                { label: 'Event Builder', desc: 'Premieres & award nights' },
                { label: 'Schedule Control', desc: 'Dates, venues & stages' },
                { label: 'Verified Agency', desc: 'Trusted organizer badge' }
            ]
        },
        {
            tag: 'STEP 02 • TALENT & CELEBRITY INVITES',
            imageUrl: '/images/tour/tour-step2.jpg',
            title: 'Invite Verified Actors & Influencers',
            subtitle: 'Send direct event invitations to actors, performers, hosts, and creators and track RSVPs in real time.',
            narration: 'Step two: Invite verified actors and influencers. Send direct event invitations to performers, hosts, and creators and track RSVPs in real time.',
            cards: [
                { label: 'Direct Invites', desc: 'Actors, hosts & creators' },
                { label: 'RSVP Tracking', desc: 'Confirmed guest lists' },
                { label: 'Mutual Chat', desc: 'Coordinate appearances' }
            ]
        },
        {
            tag: 'STEP 03 • VENDORS & PRODUCTION',
            imageUrl: '/images/tour/tour-step3.jpg',
            title: 'Coordinate Vendors, Venues & Gear',
            subtitle: 'Book verified lighting, sound, stage, security, and catering vendors with centralized quotes and timelines.',
            narration: 'Step three: Coordinate vendors, venues, and production gear. Book verified lighting, sound, stage, and catering partners with centralized quotes.',
            cards: [
                { label: 'Vendor Network', desc: 'Sound, lighting & stage' },
                { label: 'Quote Compare', desc: 'Transparent crew bids' },
                { label: 'Run-of-Show', desc: 'Unified production plan' }
            ]
        },
        {
            tag: 'STEP 04 • ANALYTICS & ATTENDANCE',
            imageUrl: '/images/tour/tour-step4.jpg',
            title: 'Track Events & Attendance',
            subtitle: 'Monitor event schedules, attendance updates, and audience engagement across all your upcoming productions.',
            narration: 'Step four: Track events and attendance. Monitor event schedules, attendance updates, and audience engagement across all your productions.',
            cards: [
                { label: 'Event Tracking', desc: 'Live show management' },
                { label: 'Live Metrics', desc: 'Attendance & engagement' },
                { label: 'Team Alerts', desc: 'Instant status updates' }
            ]
        }
    ];

    const INVESTOR_TOUR_CHAPTERS = [
        {
            tag: 'STEP 01 • DIRECT PITCH INBOX',
            imageUrl: '/images/tour/tour-step1.jpg',
            title: 'Receive Vetted Studio Investment Pitches',
            subtitle: 'Review direct requests from Casting Studios with ask amount, proposed equity/revenue-share terms, and pitch decks.',
            narration: 'Step one: Receive vetted investment pitches directly from Casting Studios with ask amounts, proposed terms, and pitch decks.',
            cards: [
                { label: 'Direct Inbox', desc: 'Project-linked pitches' },
                { label: 'Ask & Terms', desc: 'Equity, Rev-Share & Debt' },
                { label: 'Quick Actions', desc: 'Accept, Info, or Decline' }
            ]
        },
        {
            tag: 'STEP 02 • PROJECT MARKETPLACE',
            imageUrl: '/images/tour/tour-step2.jpg',
            title: 'Browse Live Funding-Open Productions',
            subtitle: 'Explore films and web series open for investment with live funding progress bars and production timelines.',
            narration: 'Step two: Browse live funding-open productions by genre, production stage, and ticket size.',
            cards: [
                { label: 'Funding Progress', desc: 'Live raised vs goal bar' },
                { label: 'Smart Filters', desc: 'Genre, stage & ticket size' },
                { label: 'Express Interest', desc: 'Instant deal creation' }
            ]
        },
        {
            tag: 'STEP 03 • DEAL STAGE TRACKER',
            imageUrl: '/images/tour/tour-step3.jpg',
            title: '4-Stage Deal Flow Transparency',
            subtitle: 'Advance opportunities cleanly across Interest Expressed, Due Diligence, Term Sheet, and Committed Capital.',
            narration: 'Step three: Track every deal across Interest Expressed, Due Diligence, Term Sheet, and Committed stages.',
            cards: [
                { label: 'Due Diligence', desc: 'Structured deal pipeline' },
                { label: 'Term Sheet', desc: 'Transparent deal terms' },
                { label: 'Commit Funds', desc: 'Real-time progress sync' }
            ]
        },
        {
            tag: 'STEP 04 • SHARED DEAL ROOM',
            imageUrl: '/images/tour/tour-step4.jpg',
            title: 'Collaborate Directly With Studios',
            subtitle: 'Discuss budgets, schedules, and release rights inside your project-linked Deal Room with instant alerts.',
            narration: 'Step four: Collaborate directly with studios inside shared project Deal Rooms.',
            cards: [
                { label: 'Deal Room Chat', desc: 'Shared studio-investor thread' },
                { label: 'Verified Badge', desc: 'Admin KYC trust badge' },
                { label: 'Live KPIs', desc: 'Committed capital metrics' }
            ]
        }
    ];

    const TOUR_CHAPTERS = role === 'VENDOR'
        ? VENDOR_TOUR_CHAPTERS
        : (role === 'BRAND'
            ? BRAND_TOUR_CHAPTERS
            : (role === 'USER'
                ? USER_TOUR_CHAPTERS
                : (role === 'INVESTOR'
                    ? INVESTOR_TOUR_CHAPTERS
                    : (role === 'EVENT_MANAGEMENT' ? EVENT_TOUR_CHAPTERS : ACTOR_TOUR_CHAPTERS))));

    const tourLoadedImages = TOUR_CHAPTERS.map((ch) => {
        const img = new Image();
        img.src = ch.imageUrl;
        return img;
    });

    const CHAPTER_DURATION = 7; // seconds per chapter (28s total)
    const TOTAL_DURATION = TOUR_CHAPTERS.length * CHAPTER_DURATION;
    let tourGlobalTime = 0;
    let tourPlaying = false;
    let tourRafId = null;
    let lastFrameTs = 0;
    let streamAttached = false;
    let tourSoundEnabled = true;
    let lastSpokenChapter = -1;

    function stopTourVoiceover() {
        if ('speechSynthesis' in window) {
            window.speechSynthesis.cancel();
        }
        lastSpokenChapter = -1;
    }

    function speakTourChapter(chIdx, force = false) {
        if (!tourSoundEnabled || !tourPlaying) return;
        if (!('speechSynthesis' in window)) return;
        if (!force && chIdx === lastSpokenChapter) return;
        const ch = TOUR_CHAPTERS[chIdx];
        if (!ch || !ch.narration) return;

        lastSpokenChapter = chIdx;
        window.speechSynthesis.cancel();
        const utterance = new SpeechSynthesisUtterance(ch.narration);
        utterance.lang = 'en-US';
        utterance.rate = 1.02;
        utterance.pitch = 1.0;

        const voices = window.speechSynthesis.getVoices();
        const preferred = voices.find((v) => /en[-_](IN|US|GB)/i.test(v.lang)) || voices.find((v) => /^en/i.test(v.lang));
        if (preferred) utterance.voice = preferred;

        window.speechSynthesis.speak(utterance);
    }

    function updateSoundBtn() {
        if (!tourSoundBtn) return;
        tourSoundBtn.textContent = tourSoundEnabled ? 'Sound: On' : 'Sound: Off';
        tourSoundBtn.setAttribute('aria-pressed', String(tourSoundEnabled));
    }

    function drawRoundRect(ctx, x, y, w, h, r) {
        ctx.beginPath();
        ctx.roundRect(x, y, w, h, r);
    }

    function drawTourVideoFrame(ts) {
        if (!tourCanvas) return;
        const ctx = tourCanvas.getContext('2d');
        if (!ctx) return;

        const W = tourCanvas.width;
        const H = tourCanvas.height;
        const chIdx = Math.min(TOUR_CHAPTERS.length - 1, Math.floor(tourGlobalTime / CHAPTER_DURATION));
        const localT = tourGlobalTime - chIdx * CHAPTER_DURATION;
        const ease = Math.min(1, localT / 0.65);
        const slideY = (1 - ease) * 22;
        const ch = TOUR_CHAPTERS[chIdx];

        // Background: realistic photo with Ken Burns slow zoom + cinematic scrim
        const bgImg = tourLoadedImages[chIdx];
        if (bgImg && bgImg.complete && bgImg.naturalWidth > 0) {
            const zoom = 1 + (localT / CHAPTER_DURATION) * 0.09;
            const panX = (chIdx % 2 === 0 ? -1 : 1) * (localT / CHAPTER_DURATION) * 18;
            const drawW = W * zoom;
            const drawH = H * zoom;
            const drawX = (W - drawW) / 2 + panX;
            const drawY = (H - drawH) / 2;
            ctx.drawImage(bgImg, drawX, drawY, drawW, drawH);

            const scrim = ctx.createLinearGradient(0, 0, W, H);
            scrim.addColorStop(0, 'rgba(9, 11, 18, 0.88)');
            scrim.addColorStop(0.55, 'rgba(15, 12, 24, 0.72)');
            scrim.addColorStop(1, 'rgba(9, 11, 18, 0.86)');
            ctx.fillStyle = scrim;
            ctx.fillRect(0, 0, W, H);
        } else {
            const bg = ctx.createLinearGradient(0, 0, W, H);
            bg.addColorStop(0, '#0b0d17');
            bg.addColorStop(0.55, '#161124');
            bg.addColorStop(1, '#121526');
            ctx.fillStyle = bg;
            ctx.fillRect(0, 0, W, H);
        }

        // Animated glow orbs
        const pulse = Math.sin((ts || 0) * 0.002) * 18;
        const glow1 = ctx.createRadialGradient(220 + pulse, 140, 10, 220 + pulse, 140, 320);
        glow1.addColorStop(0, 'rgba(225, 29, 72, 0.24)');
        glow1.addColorStop(1, 'rgba(225, 29, 72, 0)');
        ctx.fillStyle = glow1;
        ctx.fillRect(0, 0, W, H);

        const glow2 = ctx.createRadialGradient(1040 - pulse, 560, 10, 1040 - pulse, 560, 340);
        glow2.addColorStop(0, 'rgba(212, 168, 83, 0.20)');
        glow2.addColorStop(1, 'rgba(212, 168, 83, 0)');
        ctx.fillStyle = glow2;
        ctx.fillRect(0, 0, W, H);

        // Top brand bar inside video
        ctx.fillStyle = '#e11d48';
        drawRoundRect(ctx, 64, 48, 42, 42, 11);
        ctx.fill();
        ctx.fillStyle = '#fbbf24';
        ctx.font = 'bold 22px system-ui, sans-serif';
        ctx.fillText('★', 76, 77);

        ctx.fillStyle = '#ffffff';
        ctx.font = '700 22px system-ui, sans-serif';
        ctx.fillText('Entertainment World', 120, 68);
        ctx.fillStyle = '#d4a853';
        ctx.font = '700 12px system-ui, sans-serif';
        ctx.fillText(
            role === 'VENDOR'
                ? 'PLATFORM VIDEO TOUR • VENDOR & VENUE NETWORK'
                : (role === 'BRAND' ? 'PLATFORM VIDEO TOUR • BRAND PROMOTIONS NETWORK' : 'PLATFORM VIDEO TOUR • TALENT & CASTING NETWORK'),
            120,
            88
        );

        // Step pill
        ctx.fillStyle = 'rgba(225, 29, 72, 0.18)';
        drawRoundRect(ctx, 64, 130 + slideY, 290, 34, 17);
        ctx.fill();
        ctx.strokeStyle = 'rgba(225, 29, 72, 0.55)';
        ctx.lineWidth = 1.2;
        ctx.stroke();
        ctx.fillStyle = '#fda4af';
        ctx.font = '700 14px system-ui, sans-serif';
        ctx.fillText(ch.tag, 82, 152 + slideY);

        // Title & Subtitle
        ctx.globalAlpha = ease;
        ctx.fillStyle = '#ffffff';
        ctx.font = '700 46px system-ui, sans-serif';
        ctx.fillText(ch.title, 64, 224 + slideY);

        ctx.fillStyle = '#cbd5e1';
        ctx.font = '400 22px system-ui, sans-serif';
        const words = ch.subtitle.split(' ');
        let line1 = '';
        let line2 = '';
        words.forEach((w) => {
            if ((line1 + w).length < 66) line1 += w + ' ';
            else line2 += w + ' ';
        });
        ctx.fillText(line1.trim(), 64, 272 + slideY);
        if (line2.trim()) ctx.fillText(line2.trim(), 64, 304 + slideY);

        // 3 Feature Cards
        const cardW = 368;
        const cardH = 190;
        const gap = 24;
        const startX = 64;
        const cardY = 365 + slideY;

        ch.cards.forEach((c, idx) => {
            const cx = startX + idx * (cardW + gap);
            ctx.fillStyle = 'rgba(255, 255, 255, 0.06)';
            drawRoundRect(ctx, cx, cardY, cardW, cardH, 16);
            ctx.fill();
            ctx.strokeStyle = idx === 1 ? 'rgba(212, 168, 83, 0.55)' : 'rgba(255, 255, 255, 0.12)';
            ctx.lineWidth = 1.5;
            ctx.stroke();

            ctx.fillStyle = '#e11d48';
            ctx.font = '700 18px system-ui, sans-serif';
            ctx.fillText(`0${idx + 1}`, cx + 26, cardY + 42);

            ctx.fillStyle = '#fbbf24';
            ctx.font = '700 26px system-ui, sans-serif';
            ctx.fillText(c.label, cx + 26, cardY + 96);

            ctx.fillStyle = '#cbd5e1';
            ctx.font = '400 19px system-ui, sans-serif';
            ctx.fillText(c.desc, cx + 26, cardY + 136);
        });

        // Bottom timeline bar inside video
        ctx.globalAlpha = 1;
        ctx.fillStyle = 'rgba(255,255,255,0.12)';
        drawRoundRect(ctx, 64, 640, W - 128, 6, 3);
        ctx.fill();
        ctx.fillStyle = '#e11d48';
        drawRoundRect(ctx, 64, 640, (W - 128) * Math.min(1, tourGlobalTime / TOTAL_DURATION), 6, 3);
        ctx.fill();

        ctx.fillStyle = '#94a3b8';
        ctx.font = '500 15px system-ui, sans-serif';
        ctx.fillText('actors-login.html • Professional Portal Walkthrough', 64, 678);
        ctx.fillText(`${chIdx + 1} / ${TOUR_CHAPTERS.length}`, W - 104, 678);
    }

    function updateTourChrome() {
        const chIdx = Math.min(TOUR_CHAPTERS.length - 1, Math.floor(tourGlobalTime / CHAPTER_DURATION));
        if (tourChapterPill) tourChapterPill.textContent = `Chapter ${chIdx + 1} of ${TOUR_CHAPTERS.length}`;
        if (tourTimeLabel) {
            const pad = (n) => String(Math.floor(n)).padStart(2, '0');
            tourTimeLabel.textContent = `00:${pad(tourGlobalTime)} / 00:${pad(TOTAL_DURATION)}`;
        }
        if (tourProgressBar) {
            tourProgressBar.style.width = `${Math.min(100, (tourGlobalTime / TOTAL_DURATION) * 100)}%`;
        }
        if (tourPlayBtn) {
            tourPlayBtn.textContent = tourPlaying ? 'Pause' : 'Play';
        }
        if (tourChaptersEl) {
            tourChaptersEl.innerHTML = TOUR_CHAPTERS.map((item, idx) => `
                <button type="button" class="tour-chapter-btn ${idx === chIdx ? 'active' : ''}" data-tour-chapter="${idx}">
                    <strong>${item.title}</strong>
                    <span>${item.cards[0].label} • ${item.cards[1].label}</span>
                </button>
            `).join('');
        }
    }

    function attachVideoStream() {
        if (streamAttached || !tourCanvas || !tourVideo) return;
        if (typeof tourCanvas.captureStream === 'function') {
            const stream = tourCanvas.captureStream(30);
            tourVideo.srcObject = stream;
            tourVideo.play().catch(() => {});
            streamAttached = true;
        } else {
            tourCanvas.hidden = false;
            tourVideo.hidden = true;
        }
    }

    function tickTourVideo(ts) {
        if (!lastFrameTs) lastFrameTs = ts;
        const dt = Math.min(0.1, (ts - lastFrameTs) / 1000);
        lastFrameTs = ts;

        if (tourPlaying) {
            tourGlobalTime += dt;
            if (tourGlobalTime >= TOTAL_DURATION) {
                tourGlobalTime = 0;
            }
        }
        drawTourVideoFrame(ts);
        updateTourChrome();
        if (tourPlaying) {
            const chIdx = Math.min(TOUR_CHAPTERS.length - 1, Math.floor(tourGlobalTime / CHAPTER_DURATION));
            if (chIdx !== lastSpokenChapter) {
                speakTourChapter(chIdx);
            }
        }
        if (tourModal && !tourModal.hidden) {
            tourRafId = requestAnimationFrame(tickTourVideo);
        }
    }

    function stopTourVideo() {
        tourPlaying = false;
        stopTourVoiceover();
        if (tourRafId) {
            cancelAnimationFrame(tourRafId);
            tourRafId = null;
        }
    }

    function closeTourModal() {
        stopTourVideo();
        if (tourVideo) tourVideo.pause();
        if (tourModal) tourModal.hidden = true;
    }

    openTourBtn?.addEventListener('click', () => {
        if (!tourModal) return;
        tourGlobalTime = 0;
        tourPlaying = true;
        lastFrameTs = 0;
        lastSpokenChapter = -1;
        tourModal.hidden = false;
        drawTourVideoFrame(0);
        attachVideoStream();
        if (tourVideo && tourVideo.paused) tourVideo.play().catch(() => {});
        updateSoundBtn();
        updateTourChrome();
        speakTourChapter(0, true);
        if (!tourRafId) tourRafId = requestAnimationFrame(tickTourVideo);
    });

    closeTourBtn?.addEventListener('click', closeTourModal);
    tourModal?.addEventListener('click', (e) => {
        if (e.target === tourModal) closeTourModal();
    });

    tourPlayBtn?.addEventListener('click', () => {
        tourPlaying = !tourPlaying;
        if (tourVideo) {
            if (tourPlaying) tourVideo.play().catch(() => {});
            else tourVideo.pause();
        }
        if (tourPlaying) {
            const chIdx = Math.min(TOUR_CHAPTERS.length - 1, Math.floor(tourGlobalTime / CHAPTER_DURATION));
            speakTourChapter(chIdx, true);
        } else {
            stopTourVoiceover();
        }
        updateTourChrome();
    });

    tourSoundBtn?.addEventListener('click', () => {
        tourSoundEnabled = !tourSoundEnabled;
        updateSoundBtn();
        if (tourSoundEnabled && tourPlaying) {
            const chIdx = Math.min(TOUR_CHAPTERS.length - 1, Math.floor(tourGlobalTime / CHAPTER_DURATION));
            speakTourChapter(chIdx, true);
        } else {
            stopTourVoiceover();
        }
    });

    tourPrevBtn?.addEventListener('click', () => {
        const chIdx = Math.floor(tourGlobalTime / CHAPTER_DURATION);
        const prevIdx = (chIdx - 1 + TOUR_CHAPTERS.length) % TOUR_CHAPTERS.length;
        tourGlobalTime = prevIdx * CHAPTER_DURATION;
        drawTourVideoFrame(performance.now());
        updateTourChrome();
        speakTourChapter(prevIdx, true);
    });

    tourNextBtn?.addEventListener('click', () => {
        const chIdx = Math.floor(tourGlobalTime / CHAPTER_DURATION);
        const nextIdx = (chIdx + 1) % TOUR_CHAPTERS.length;
        tourGlobalTime = nextIdx * CHAPTER_DURATION;
        drawTourVideoFrame(performance.now());
        updateTourChrome();
        speakTourChapter(nextIdx, true);
    });

    tourProgressTrack?.addEventListener('click', (e) => {
        const rect = tourProgressTrack.getBoundingClientRect();
        const ratio = Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width));
        tourGlobalTime = ratio * TOTAL_DURATION;
        const chIdx = Math.min(TOUR_CHAPTERS.length - 1, Math.floor(tourGlobalTime / CHAPTER_DURATION));
        drawTourVideoFrame(performance.now());
        updateTourChrome();
        speakTourChapter(chIdx, true);
    });

    tourFullscreenBtn?.addEventListener('click', () => {
        const target = tourVideo?.hidden ? tourCanvas : tourVideo;
        target?.requestFullscreen?.().catch(() => {});
    });

    tourChaptersEl?.addEventListener('click', (e) => {
        const btn = e.target.closest('[data-tour-chapter]');
        if (!btn) return;
        const idx = Number(btn.dataset.tourChapter) || 0;
        tourGlobalTime = idx * CHAPTER_DURATION;
        drawTourVideoFrame(performance.now());
        updateTourChrome();
        speakTourChapter(idx, true);
    });

    tourDemoBtn?.addEventListener('click', () => {
        closeTourModal();
        switchTab('login');
        document.getElementById('login-email')?.focus();
    });

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            closeTermsModal();
            closeTourModal();
        }
    });
})();
