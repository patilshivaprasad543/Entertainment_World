(() => {
    const role = document.body.dataset.role;
    const loginUrl = document.body.dataset.login || '/index.html';
    const sessionKey = role ? `ew_session_${role}` : null;
    let activeSessionRole = role || '';

    function applySessionToDom(user) {
        if (!user) return;
        activeSessionRole = user.role || role || '';
        const nameEl = document.getElementById('user-name');
        const emailEl = document.getElementById('user-email');
        if (nameEl) nameEl.textContent = user.fullName || '';
        if (emailEl) emailEl.textContent = user.email || '';

        const brandSubEl = document.querySelector('.ew-brand-sub');
        if (brandSubEl && user.role === 'INFLUENCER') {
            brandSubEl.textContent = 'CREATOR & PROFESSIONAL DASHBOARD';
        }

        const categoryEl = document.getElementById('professional-category');
        if (categoryEl && user.professionalCategory) {
            categoryEl.textContent = user.professionalCategory;
        }
        const startAgeEl = document.getElementById('acting-start-age');
        if (startAgeEl && user.actingStartAge) {
            startAgeEl.textContent = `Started acting at age ${user.actingStartAge}`;
        }
        const photoEl = document.getElementById('profile-photo');
        if (photoEl && user.profilePhotoUrl) {
            photoEl.src = user.profilePhotoUrl;
            photoEl.hidden = false;
        }
    }

    function redirectToLogin() {
        if (sessionKey) sessionStorage.removeItem(sessionKey);
        const targetLogin = (activeSessionRole === 'INFLUENCER' && loginUrl === '/actors-login.html')
            ? '/unified-login.html'
            : loginUrl;
        window.location.href = targetLogin;
    }

    async function verifyServerSession() {
        try {
            const res = await fetch('/api/auth/session', { credentials: 'same-origin' });
            if (!res.ok) {
                redirectToLogin();
                return null;
            }
            const user = await res.json();
            if (role && user.role !== role) {
                const unifiedRoles = ['USER', 'ACTOR', 'INFLUENCER'];
                const allowed = unifiedRoles.includes(role) && unifiedRoles.includes(user.role);
                if (!allowed) {
                    redirectToLogin();
                    return null;
                }
            }
            if (sessionKey) {
                sessionStorage.setItem(sessionKey, JSON.stringify(user));
            }
            applySessionToDom(user);
            window.dispatchEvent(new CustomEvent('ew:session-ready', { detail: user }));
            return user;
        } catch {
            return null;
        }
    }

    const sessionPromise = verifyServerSession();

    async function signOut() {
        try {
            await fetch('/api/auth/logout', { method: 'POST', credentials: 'same-origin' });
        } catch {
            // ignore network errors on sign out
        }
        if (sessionKey) sessionStorage.removeItem(sessionKey);
        const targetLogin = (activeSessionRole === 'INFLUENCER' && loginUrl === '/actors-login.html')
            ? '/unified-login.html'
            : loginUrl;
        window.location.href = targetLogin;
    }

    document.getElementById('signout-btn')?.addEventListener('click', signOut);

    window.EWAuth = {
        getReadySession: () => sessionPromise,
        refreshSession: verifyServerSession,
        signOut
    };
})();
