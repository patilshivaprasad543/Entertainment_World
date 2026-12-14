import { useState } from 'react';
import { ArrowLeft, Eye, EyeOff, Sparkles, X } from 'lucide-react';
import EventStageIllustration from '../components/EventStageIllustration';
import UnifiedRopeBackground from '../components/UnifiedRopeBackground';
import '../styles/event-login.css';

const API_BASE = '/api/auth/events';
const ROLE = 'EVENT_MANAGEMENT';

export default function EventManagementLogin() {
  const [view, setView] = useState('welcome'); // 'welcome' | 'signin' | 'register'
  const [status, setStatus] = useState({ text: '', type: '' });
  const [busy, setBusy] = useState(false);

  // Sign In state
  const [loginEmail, setLoginEmail] = useState('');
  const [loginPassword, setLoginPassword] = useState('');
  const [showLoginPw, setShowLoginPw] = useState(false);

  // Register state
  const [regName, setRegName] = useState('');
  const [regOrg, setRegOrg] = useState('');
  const [regEmail, setRegEmail] = useState('');
  const [regDocType, setRegDocType] = useState('');
  const [regDocNumber, setRegDocNumber] = useState('');
  const [regDocFile, setRegDocFile] = useState(null);
  const [regPassword, setRegPassword] = useState('');
  const [regConfirm, setRegConfirm] = useState('');
  const [regReferral, setRegReferral] = useState('');
  const [showRegPw, setShowRegPw] = useState(false);
  const [showRegConfirmPw, setShowRegConfirmPw] = useState(false);

  // Modals: OTP Verification, Forgot Password, Terms
  const [otpModalOpen, setOtpModalOpen] = useState(false);
  const [otpCode, setOtpCode] = useState('');
  const [otpMsg, setOtpMsg] = useState('');
  const [otpBusy, setOtpBusy] = useState(false);

  const [fpOpen, setFpOpen] = useState(false);
  const [fpStep, setFpStep] = useState(1); // 1=send, 2=verify, 3=reset
  const [fpEmail, setFpEmail] = useState('');
  const [fpOtp, setFpOtp] = useState('');
  const [fpNewPw, setFpNewPw] = useState('');
  const [fpMsg, setFpMsg] = useState({ text: '', ok: true });
  const [fpBusy, setFpBusy] = useState(false);

  const [termsOpen, setTermsOpen] = useState(false);

  const switchView = (nextView) => {
    setStatus({ text: '', type: '' });
    setView(nextView);
  };

  async function parseJsonSafe(res) {
    const ct = res.headers.get('content-type') || '';
    if (ct.includes('application/json')) return res.json().catch(() => ({}));
    const text = await res.text().catch(() => '');
    const cleaned = text.replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim();
    return cleaned ? { message: cleaned.slice(0, 220) } : {};
  }

  // Real Backend Login
  const handleLoginSubmit = async (e) => {
    e.preventDefault();
    const email = loginEmail.trim();
    if (!email || !loginPassword) {
      setStatus({ text: 'Please enter both email and password.', type: 'error' });
      return;
    }
    setBusy(true);
    setStatus({ text: '', type: '' });
    try {
      const res = await fetch(`${API_BASE}/login`, {
        method: 'POST',
        credentials: 'include',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email, password: loginPassword }),
      });
      const data = await parseJsonSafe(res);
      if (!res.ok || data.success === false) {
        setStatus({ text: data.message || data.error || `Login failed (${res.status}).`, type: 'error' });
        return;
      }
      sessionStorage.setItem(
        `ew_session_${ROLE}`,
        JSON.stringify({
          fullName: data.fullName,
          email: data.email,
          role: data.role,
          professionalCategory: data.professionalCategory,
          actingStartAge: data.actingStartAge,
          dateOfBirth: data.dateOfBirth,
          experienceCategory: data.experienceCategory,
          gender: data.gender,
          profilePhotoUrl: data.profilePhotoUrl || '',
        })
      );
      setStatus({ text: data.message || 'Sign in successful! Redirecting...', type: 'success' });
      window.location.href = data.redirectUrl || '/dashboards/events.html';
    } catch {
      setStatus({ text: 'Unable to reach the server. Please try again.', type: 'error' });
    } finally {
      setBusy(false);
    }
  };

  // Validate & Trigger Email OTP before Registration
  const handleRegisterSubmit = async (e) => {
    e.preventDefault();
    if (!regName.trim() || !regOrg.trim() || !regEmail.trim() || !regDocType || !regDocNumber.trim()) {
      setStatus({ text: 'Please complete all required agency and document fields.', type: 'error' });
      return;
    }
    if (!regDocFile) {
      setStatus({ text: 'Please upload a verification document file (PDF / Image).', type: 'error' });
      return;
    }
    if (regPassword.length < 6) {
      setStatus({ text: 'Password must be at least 6 characters.', type: 'error' });
      return;
    }
    if (regPassword !== regConfirm) {
      setStatus({ text: 'Passwords do not match.', type: 'error' });
      return;
    }

    setBusy(true);
    setStatus({ text: '', type: '' });
    try {
      const res = await fetch('/api/auth/otp/send', {
        method: 'POST',
        credentials: 'include',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: regEmail.trim(), role: ROLE }),
      });
      const data = await parseJsonSafe(res);
      if (!res.ok || data.success === false) {
        setStatus({ text: data.message || 'Unable to send verification OTP.', type: 'error' });
        return;
      }
      setOtpCode('');
      setOtpMsg(`Verification code sent to ${regEmail.trim()}.`);
      setOtpModalOpen(true);
    } catch {
      setStatus({ text: 'Unable to reach OTP service. Please try again.', type: 'error' });
    } finally {
      setBusy(false);
    }
  };

  // Verify OTP & Submit Registration FormData
  const handleVerifyOtpAndRegister = async (e) => {
    e.preventDefault();
    if (!otpCode.trim()) {
      setOtpMsg('Please enter the 6-digit verification code.');
      return;
    }
    setOtpBusy(true);
    try {
      const vRes = await fetch('/api/auth/otp/verify', {
        method: 'POST',
        credentials: 'include',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: regEmail.trim(), role: ROLE, otp: otpCode.trim() }),
      });
      const vData = await parseJsonSafe(vRes);
      if (!vRes.ok || vData.success === false) {
        setOtpMsg(vData.message || 'Invalid or expired OTP.');
        return;
      }

      const fd = new FormData();
      fd.append('fullName', regName.trim());
      fd.append('email', regEmail.trim());
      fd.append('password', regPassword);
      fd.append('organizationName', regOrg.trim());
      fd.append('documentType', regDocType);
      fd.append('documentNumber', regDocNumber.trim());
      fd.append('documentFile', regDocFile);
      if (regReferral.trim()) fd.append('referralCode', regReferral.trim());

      const rRes = await fetch(`${API_BASE}/register`, { method: 'POST', credentials: 'include', body: fd });
      const rData = await parseJsonSafe(rRes);
      if (!rRes.ok || rData.success === false) {
        setOtpModalOpen(false);
        setStatus({ text: rData.message || 'Registration failed.', type: 'error' });
        return;
      }

      setOtpModalOpen(false);
      setLoginEmail(rData.email || regEmail.trim());
      setRegPassword('');
      setRegConfirm('');
      switchView('signin');
      setStatus({
        text: rData.message || 'Registration submitted and sent for Admin approval.',
        type: 'success',
      });
    } catch {
      setOtpMsg('Unable to verify OTP right now.');
    } finally {
      setOtpBusy(false);
    }
  };

  // Forgot Password 3-Step Handlers
  const handleFpSend = async () => {
    if (!fpEmail.trim()) {
      setFpMsg({ text: 'Please enter your registered email.', ok: false });
      return;
    }
    setFpBusy(true);
    try {
      const res = await fetch('/api/auth/otp/forgot/send', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: fpEmail.trim(), role: ROLE }),
      });
      const data = await parseJsonSafe(res);
      if (!res.ok || data.success === false) {
        setFpMsg({ text: data.message || 'Failed to send reset OTP.', ok: false });
        return;
      }
      setFpStep(2);
      setFpMsg({ text: data.message || 'Reset OTP sent to your email.', ok: true });
    } catch {
      setFpMsg({ text: 'Unable to reach server.', ok: false });
    } finally {
      setFpBusy(false);
    }
  };

  const handleFpVerify = async () => {
    if (!fpOtp.trim()) {
      setFpMsg({ text: 'Enter the OTP sent to your email.', ok: false });
      return;
    }
    setFpBusy(true);
    try {
      const res = await fetch('/api/auth/otp/forgot/verify', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: fpEmail.trim(), role: ROLE, otp: fpOtp.trim() }),
      });
      const data = await parseJsonSafe(res);
      if (!res.ok || data.success === false) {
        setFpMsg({ text: data.message || 'Invalid OTP.', ok: false });
        return;
      }
      setFpStep(3);
      setFpMsg({ text: 'OTP verified. Enter your new password.', ok: true });
    } catch {
      setFpMsg({ text: 'Unable to verify OTP.', ok: false });
    } finally {
      setFpBusy(false);
    }
  };

  const handleFpReset = async (e) => {
    e.preventDefault();
    if (fpNewPw.length < 6) {
      setFpMsg({ text: 'Password must be at least 6 characters.', ok: false });
      return;
    }
    setFpBusy(true);
    try {
      const res = await fetch('/api/auth/otp/forgot/reset', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: fpEmail.trim(), role: ROLE, newPassword: fpNewPw }),
      });
      const data = await parseJsonSafe(res);
      if (!res.ok || data.success === false) {
        setFpMsg({ text: data.message || 'Reset failed.', ok: false });
        return;
      }
      setFpOpen(false);
      setFpStep(1);
      setFpOtp('');
      setFpNewPw('');
      setLoginEmail(fpEmail.trim());
      switchView('signin');
      setStatus({ text: data.message || 'Password updated. You can sign in now.', type: 'success' });
    } catch {
      setFpMsg({ text: 'Unable to reset password.', ok: false });
    } finally {
      setFpBusy(false);
    }
  };

  return (
    <div className="ew-ev-page">
      <UnifiedRopeBackground />
      {/* Decorative Floating Amber & Sky-Blue Shapes */}
      <div className="ew-ev-bg-shape is-1" aria-hidden="true" />
      <div className="ew-ev-bg-shape is-2" aria-hidden="true" />
      <div className="ew-ev-bg-shape is-3" aria-hidden="true" />

      <main className="ew-ev-card relative z-10" data-view={view}>
        {/* WHITE GLASS FORM / WELCOME PANE (Left on Welcome -> Slides Right on Sign In / Register) */}
        <section className="ew-ev-form-pane" aria-label="Event Management Authentication">
          <div className="mb-4 flex items-center justify-between">
            <a
              href="/"
              className="inline-flex items-center gap-1.5 rounded-full border border-blue-200 bg-blue-50 px-3 py-1 text-xs font-bold text-[#172554] transition hover:bg-blue-100"
            >
              <ArrowLeft className="h-3.5 w-3.5" /> All Modules
            </a>
            <span className="text-[11px] font-extrabold tracking-widest text-[#172554]">
              EVENT MANAGEMENT PORTAL
            </span>
          </div>

          {status.text && (
            <div
              role="alert"
              className={`mb-4 rounded-xl border px-3.5 py-2.5 text-xs font-semibold ${
                status.type === 'error'
                  ? 'border-rose-200 bg-rose-50 text-rose-700'
                  : 'border-emerald-200 bg-emerald-50 text-emerald-700'
              }`}
            >
              {status.text}
            </div>
          )}

          {/* STATE A: WELCOME SCREEN */}
          {view === 'welcome' && (
            <div key="welcome" className="ew-ev-stage-panel">
              <span className="mb-3 inline-flex items-center gap-1.5 rounded-full border border-blue-200 bg-blue-50 px-3 py-1 text-[11px] font-bold tracking-wider text-[#172554]">
                <Sparkles className="h-3.5 w-3.5" /> LIVE SHOWS &bull; PREMIERES &bull; AWARD NIGHTS
              </span>
              <h1 className="mb-3 text-3xl font-extrabold tracking-tight text-[#060d1f] sm:text-4xl">
                Welcome Back
              </h1>
              <p className="mb-7 text-sm leading-relaxed text-[#24324a] sm:text-base">
                Manage your entertainment journey with Entertainment World.
              </p>

              <div className="space-y-3">
                <button
                  type="button"
                  id="ev-welcome-signin"
                  onClick={() => switchView('signin')}
                  className="ew-ev-btn-pink"
                >
                  Sign In &rarr;
                </button>
                <button
                  type="button"
                  id="ev-welcome-register"
                  onClick={() => switchView('register')}
                  className="w-full rounded-full border border-blue-200 bg-blue-50/80 py-2.5 text-sm font-bold text-[#172554] transition hover:bg-blue-100 cursor-pointer"
                >
                  Register &amp; Verify Agency
                </button>
              </div>
            </div>
          )}

          {/* STATE B: SIGN IN SCREEN */}
          {view === 'signin' && (
            <div key="signin" className="ew-ev-stage-panel">
              <h2 id="module-title" className="mb-1 text-2xl font-extrabold text-[#060d1f]">
                Sign In
              </h2>
              <p className="mb-5 text-xs text-[#24324a]">
                Access your Event Management Dashboard or verify your agency.
              </p>

              <form id="panel-login" onSubmit={handleLoginSubmit} className="space-y-4" noValidate>
                <div>
                  <label htmlFor="login-email" className="mb-1 block text-xs font-bold text-[#24324a]">
                    Event Agency Email
                  </label>
                  <input
                    id="login-email"
                    type="email"
                    className="ew-ev-input"
                    placeholder="team@eventagency.com"
                    value={loginEmail}
                    onChange={(e) => setLoginEmail(e.target.value)}
                    autoComplete="email"
                    required
                  />
                </div>

                <div>
                  <div className="mb-1 flex items-center justify-between">
                    <label htmlFor="login-password" className="text-xs font-bold text-[#24324a]">
                      Password
                    </label>
                    <button
                      type="button"
                      id="ew-forgot-password-btn"
                      onClick={() => { setFpEmail(loginEmail); setFpStep(1); setFpMsg({ text: '', ok: true }); setFpOpen(true); }}
                      className="text-xs font-bold text-[#1d4ed8] hover:underline cursor-pointer"
                    >
                      Forgot Password?
                    </button>
                  </div>
                  <div className="relative">
                    <input
                      id="login-password"
                      type={showLoginPw ? 'text' : 'password'}
                      className="ew-ev-input pr-12"
                      placeholder="Enter password"
                      value={loginPassword}
                      onChange={(e) => setLoginPassword(e.target.value)}
                      autoComplete="current-password"
                      required
                    />
                    <button
                      type="button"
                      onClick={() => setShowLoginPw((v) => !v)}
                      aria-label={showLoginPw ? 'Hide password' : 'Show password'}
                      className="absolute right-3 top-1/2 -translate-y-1/2 text-[#24324a] hover:text-[#1d4ed8] cursor-pointer"
                    >
                      {showLoginPw ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                    </button>
                  </div>
                </div>

                <button type="submit" id="login-submit" disabled={busy} className="ew-ev-btn-pink">
                  {busy ? 'Signing In...' : 'Sign In to Event Management'}
                </button>
              </form>

              <div className="mt-5 flex flex-wrap items-center justify-between gap-2 text-xs text-[#24324a]">
                <button
                  type="button"
                  id="tab-register"
                  onClick={() => switchView('register')}
                  className="font-bold text-[#1d4ed8] hover:underline cursor-pointer"
                >
                  New Agency? Register &amp; Verify &rarr;
                </button>
                <button
                  type="button"
                  id="ev-terms-btn"
                  data-open-terms="true"
                  onClick={() => setTermsOpen(true)}
                  className="font-semibold text-[#172554] hover:underline cursor-pointer"
                >
                  Terms &amp; Conditions
                </button>
              </div>
            </div>
          )}

          {/* STATE C: REGISTER & VERIFY SCREEN */}
          {view === 'register' && (
            <div key="register" className="ew-ev-stage-panel">
              <div className="mb-3 flex items-center justify-between">
                <h2 className="text-xl font-extrabold text-[#060d1f]">Register &amp; Verify</h2>
                <button
                  type="button"
                  id="tab-login"
                  onClick={() => switchView('signin')}
                  className="text-xs font-bold text-[#1d4ed8] hover:underline cursor-pointer"
                >
                  &larr; Back to Sign In
                </button>
              </div>

              <form id="panel-register" onSubmit={handleRegisterSubmit} className="space-y-3" noValidate>
                <div className="ew-ev-reg-scroll space-y-3">
                  <div>
                    <label htmlFor="register-name" className="mb-1 block text-[11px] font-bold text-slate-700">
                      Event Organizer / Contact Name
                    </label>
                    <input
                      id="register-name"
                      type="text"
                      className="ew-ev-input"
                      placeholder="Full Name"
                      value={regName}
                      onChange={(e) => setRegName(e.target.value)}
                      required
                    />
                  </div>
                  <div>
                    <label htmlFor="register-org" className="mb-1 block text-[11px] font-bold text-slate-700">
                      Event Management Company
                    </label>
                    <input
                      id="register-org"
                      type="text"
                      className="ew-ev-input"
                      placeholder="Your Event Company Name"
                      value={regOrg}
                      onChange={(e) => setRegOrg(e.target.value)}
                      required
                    />
                  </div>
                  <div>
                    <label htmlFor="register-email" className="mb-1 block text-[11px] font-bold text-slate-700">
                      Agency Email
                    </label>
                    <input
                      id="register-email"
                      type="email"
                      className="ew-ev-input"
                      placeholder="team@events.com"
                      value={regEmail}
                      onChange={(e) => setRegEmail(e.target.value)}
                      required
                    />
                  </div>
                  <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
                    <div>
                      <label htmlFor="register-doc-type" className="mb-1 block text-[11px] font-bold text-slate-700">
                        Document Type
                      </label>
                      <select
                        id="register-doc-type"
                        className="ew-ev-input"
                        value={regDocType}
                        onChange={(e) => setRegDocType(e.target.value)}
                        required
                      >
                        <option value="">-- Select --</option>
                        <option value="Event Management Permit">Event Management Permit</option>
                        <option value="Business License">Business License</option>
                        <option value="GST / Tax Certificate">GST / Tax Certificate</option>
                      </select>
                    </div>
                    <div>
                      <label htmlFor="register-doc-number" className="mb-1 block text-[11px] font-bold text-slate-700">
                        Document Number
                      </label>
                      <input
                        id="register-doc-number"
                        type="text"
                        className="ew-ev-input"
                        placeholder="EVT-2026-001"
                        value={regDocNumber}
                        onChange={(e) => setRegDocNumber(e.target.value)}
                        required
                      />
                    </div>
                  </div>
                  <div>
                    <label htmlFor="register-doc-file" className="mb-1 block text-[11px] font-bold text-slate-700">
                      Upload Verification Document (PDF / Image)
                    </label>
                    <input
                      id="register-doc-file"
                      type="file"
                      accept=".pdf,.png,.jpg,.jpeg"
                      className="ew-ev-input text-xs"
                      onChange={(e) => setRegDocFile(e.target.files?.[0] || null)}
                      required
                    />
                  </div>
                  <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
                    <div className="relative">
                      <label htmlFor="register-password" className="mb-1 block text-[11px] font-bold text-slate-700">
                        Password
                      </label>
                      <input
                        id="register-password"
                        type={showRegPw ? 'text' : 'password'}
                        className="ew-ev-input pr-10"
                        placeholder="Min 6 chars"
                        value={regPassword}
                        onChange={(e) => setRegPassword(e.target.value)}
                        required
                      />
                      <button
                        type="button"
                        onClick={() => setShowRegPw((v) => !v)}
                        aria-label="Toggle registration password"
                        className="absolute right-2.5 top-[30px] text-[#24324a] hover:text-[#1d4ed8] cursor-pointer"
                      >
                        {showRegPw ? <EyeOff className="h-3.5 w-3.5" /> : <Eye className="h-3.5 w-3.5" />}
                      </button>
                    </div>
                    <div className="relative">
                      <label htmlFor="register-confirm" className="mb-1 block text-[11px] font-bold text-[#24324a]">
                        Confirm Password
                      </label>
                      <input
                        id="register-confirm"
                        type={showRegConfirmPw ? 'text' : 'password'}
                        className="ew-ev-input pr-10"
                        placeholder="Re-enter"
                        value={regConfirm}
                        onChange={(e) => setRegConfirm(e.target.value)}
                        required
                      />
                      <button
                        type="button"
                        onClick={() => setShowRegConfirmPw((v) => !v)}
                        aria-label="Toggle confirm password"
                        className="absolute right-2.5 top-[30px] text-[#24324a] hover:text-[#1d4ed8] cursor-pointer"
                      >
                        {showRegConfirmPw ? <EyeOff className="h-3.5 w-3.5" /> : <Eye className="h-3.5 w-3.5" />}
                      </button>
                    </div>
                  </div>
                  <div>
                    <label htmlFor="register-referral-code" className="mb-1 block text-[11px] font-bold text-slate-700">
                      Referral Code (Optional)
                    </label>
                    <input
                      id="register-referral-code"
                      type="text"
                      className="ew-ev-input"
                      placeholder="EW-A1B2C3"
                      value={regReferral}
                      onChange={(e) => setRegReferral(e.target.value)}
                    />
                  </div>
                </div>

                <button type="submit" id="register-submit" disabled={busy} className="ew-ev-btn-pink">
                  {busy ? 'Sending Verification...' : 'Submit for Admin Verification'}
                </button>
              </form>
            </div>
          )}
        </section>

        {/* SLIDING BLUE-INDIGO ILLUSTRATED OVERLAY PANE */}
        <aside className="ew-ev-overlay-pane" aria-label="Event Management Showcase">
          <div className="ew-ev-deco is-a" aria-hidden="true" />
          <div className="ew-ev-deco is-b" aria-hidden="true" />
          <div className="ew-ev-deco is-c" aria-hidden="true" />

          <div className="relative z-10 w-full">
            <span className="inline-block rounded-full border border-white/35 bg-white/15 px-3 py-1 text-[10px] font-extrabold tracking-widest text-white backdrop-blur-sm">
              ENTERTAINMENT WORLD &bull; LIVE SHOWS &bull; PREMIERES
            </span>
          </div>

          <div className="relative z-10 w-full">
            <EventStageIllustration />
            <h2 className="mt-1 text-2xl font-extrabold text-white">
              {view === 'welcome' ? 'Hello, Event Creator!' : 'Create Unforgettable Live Experiences'}
            </h2>
            <p className="mx-auto mt-2 max-w-xs text-xs leading-relaxed text-blue-100">
              Manage live shows, premieres, award nights, celebrity invites and production vendors from one unified platform.
            </p>
          </div>

          <div className="relative z-10 flex flex-wrap justify-center gap-2">
            {view === 'welcome' ? (
              <button
                type="button"
                onClick={() => switchView('signin')}
                className="rounded-full border border-white/50 bg-white/15 px-5 py-2 text-xs font-bold text-white backdrop-blur-sm transition hover:bg-white hover:text-[#172554] cursor-pointer"
              >
                Get Started &rarr;
              </button>
            ) : (
              <button
                type="button"
                onClick={() => switchView('welcome')}
                className="rounded-full border border-white/50 bg-white/15 px-5 py-2 text-xs font-bold text-white backdrop-blur-sm transition hover:bg-white hover:text-[#172554] cursor-pointer"
              >
                &larr; Welcome Overview
              </button>
            )}
          </div>
        </aside>
      </main>

      {/* Email OTP Verification Modal */}
      {otpModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#060d1f]/60 p-4 backdrop-blur-sm" role="dialog" aria-modal="true">
          <div className="w-full max-w-md rounded-2xl border border-blue-200 bg-white p-6 shadow-2xl">
            <div className="mb-3 flex items-center justify-between">
              <h3 className="text-lg font-extrabold text-[#060d1f]">Verify Agency Email</h3>
              <button type="button" onClick={() => setOtpModalOpen(false)} className="text-[#24324a] cursor-pointer">
                <X className="h-4 w-4" />
              </button>
            </div>
            <p className="mb-3 text-xs text-[#24324a]">{otpMsg}</p>
            <form onSubmit={handleVerifyOtpAndRegister} className="space-y-3">
              <input
                type="text"
                value={otpCode}
                onChange={(e) => setOtpCode(e.target.value)}
                placeholder="Enter 6-digit OTP"
                className="ew-ev-input text-center text-base font-bold tracking-widest"
              />
              <button type="submit" disabled={otpBusy} className="ew-ev-btn-pink">
                {otpBusy ? 'Verifying...' : 'Verify OTP & Submit Registration'}
              </button>
            </form>
          </div>
        </div>
      )}

      {/* Forgot Password Modal */}
      {fpOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#060d1f]/60 p-4 backdrop-blur-sm" role="dialog" aria-modal="true">
          <div className="w-full max-w-md rounded-2xl border border-blue-200 bg-white p-6 shadow-2xl">
            <div className="mb-3 flex items-center justify-between">
              <h3 className="text-lg font-extrabold text-[#060d1f]">Reset Agency Password</h3>
              <button type="button" onClick={() => setFpOpen(false)} className="text-[#24324a] cursor-pointer">
                <X className="h-4 w-4" />
              </button>
            </div>
            {fpMsg.text && (
              <p className={`mb-3 text-xs font-semibold ${fpMsg.ok ? 'text-emerald-600' : 'text-rose-600'}`}>
                {fpMsg.text}
              </p>
            )}
            {fpStep === 1 && (
              <div className="space-y-3">
                <input
                  type="email"
                  value={fpEmail}
                  onChange={(e) => setFpEmail(e.target.value)}
                  placeholder="Registered Agency Email"
                  className="ew-ev-input"
                />
                <button type="button" disabled={fpBusy} onClick={handleFpSend} className="ew-ev-btn-pink">
                  {fpBusy ? 'Sending...' : 'Send Reset OTP'}
                </button>
              </div>
            )}
            {fpStep === 2 && (
              <div className="space-y-3">
                <input
                  type="text"
                  value={fpOtp}
                  onChange={(e) => setFpOtp(e.target.value)}
                  placeholder="Enter Reset OTP"
                  className="ew-ev-input text-center font-bold tracking-widest"
                />
                <button type="button" disabled={fpBusy} onClick={handleFpVerify} className="ew-ev-btn-pink">
                  {fpBusy ? 'Verifying...' : 'Verify OTP'}
                </button>
              </div>
            )}
            {fpStep === 3 && (
              <form onSubmit={handleFpReset} className="space-y-3">
                <input
                  type="password"
                  value={fpNewPw}
                  onChange={(e) => setFpNewPw(e.target.value)}
                  placeholder="New Password (min 6 chars)"
                  className="ew-ev-input"
                />
                <button type="submit" disabled={fpBusy} className="ew-ev-btn-pink">
                  {fpBusy ? 'Updating...' : 'Update Password'}
                </button>
              </form>
            )}
          </div>
        </div>
      )}

      {/* Terms & Conditions Modal */}
      {termsOpen && (
        <div id="terms-modal" className="fixed inset-0 z-50 flex items-center justify-center bg-[#060d1f]/60 p-4 backdrop-blur-sm" role="dialog" aria-modal="true">
          <div className="w-full max-w-lg rounded-2xl border border-blue-200 bg-white p-6 shadow-2xl">
            <div className="mb-3 flex items-center justify-between">
              <h3 className="text-lg font-extrabold text-[#060d1f]">Event Management Portal — Terms &amp; Conditions</h3>
              <button type="button" onClick={() => setTermsOpen(false)} className="text-[#24324a] cursor-pointer">
                <X className="h-4 w-4" />
              </button>
            </div>
            <div className="space-y-2.5 text-xs leading-relaxed text-[#24324a]">
              <p><strong>1. Agency Verification:</strong> Event organizers must submit valid business licenses, permits, or tax certificates for Admin verification before accessing the dashboard.</p>
              <p><strong>2. Event Listings &amp; Passes:</strong> Published event dates, venues, and ticket/pass allocations must be accurate and honored by the organizing agency.</p>
              <p><strong>3. Talent &amp; Vendor Conduct:</strong> All invitations and contracts with actors, influencers, and production vendors must remain professional and transparent.</p>
              <p><strong>4. Privacy &amp; Compliance:</strong> Submitted verification documents are used solely for identity and agency verification on Entertainment World.</p>
              <p><strong>5. Account Governance:</strong> Entertainment World reserves the right to suspend accounts that submit fraudulent documents or violate platform guidelines.</p>
            </div>
            <button type="button" onClick={() => setTermsOpen(false)} className="ew-ev-btn-pink mt-5">
              I Understand
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
