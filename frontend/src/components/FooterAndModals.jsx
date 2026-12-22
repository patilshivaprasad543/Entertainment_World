import { useState } from 'react';
import { Star, X } from 'lucide-react';
import { WORKSPACE_DASHBOARDS } from '../data/platformData';

export function Footer({ onOpenContact }) {
  return (
    <footer id="contact" className="bg-[#0B132B] pb-8 pt-16 text-slate-300">
      <div className="mx-auto max-w-7xl px-4">
        <div className="grid grid-cols-1 gap-8 border-b border-white/10 pb-10 sm:grid-cols-2 lg:grid-cols-5">
          <div>
            <div className="mb-3 flex items-center gap-2.5">
              <span className="grid h-8 w-8 place-items-center rounded-lg bg-[#5B21B6]">
                <Star className="h-4 w-4 fill-[#F5B841] text-[#F5B841]" />
              </span>
              <strong className="text-base font-extrabold text-white">Entertainment World™</strong>
            </div>
            <p className="text-xs leading-relaxed text-slate-400">
              A full-service entertainment business platform connecting professionals, casting houses, event organizers, venues, vendors, brands, and audiences.
            </p>
          </div>

          <div>
            <h4 className="mb-3 text-sm font-bold text-[#F5B841]">Quick Links</h4>
            <ul className="space-y-2 text-xs">
              <li><a href="#top" className="hover:text-white">Home</a></li>
              <li><a href="#about-us" className="hover:text-white">About Us</a></li>
              <li><a href="#how-it-works" className="hover:text-white">How It Works</a></li>
              <li><a href="/pricing.html" className="hover:text-white">Pricing</a></li>
              <li><a href="/passes.html" className="hover:text-white">Event Passes</a></li>
            </ul>
          </div>

          <div>
            <h4 className="mb-3 text-sm font-bold text-[#F5B841]">Workspaces</h4>
            <ul className="space-y-2 text-xs">
              <li><a href="/admin-login.html" className="hover:text-white">Admin</a></li>
              <li><a href="/unified-login.html" className="hover:text-white">Professionals &amp; Users</a></li>
              <li><a href="/vendors-login.html" className="hover:text-white">Vendors Management</a></li>
              <li><a href="/events-login.html" className="hover:text-white">Event Management</a></li>
            </ul>
          </div>

          <div>
            <h4 className="mb-3 text-sm font-bold text-[#F5B841]">More Portals</h4>
            <ul className="space-y-2 text-xs">
              <li><a href="/login.html" className="hover:text-white">Casting Productions</a></li>
              <li><a href="/brands-login.html" className="hover:text-white">Brand Promotions</a></li>
              <li><a href="/investor-login.html" className="hover:text-white">Investors</a></li>
            </ul>
          </div>

          <div>
            <h4 className="mb-3 text-sm font-bold text-[#F5B841]">Contact</h4>
            <ul className="space-y-2 text-xs">
              <li>Hyderabad, Telangana, India</li>
              <li><a href="mailto:info@entertainmentworld.com" className="hover:text-white">info@entertainmentworld.com</a></li>
              <li><a href="tel:+919876543210" className="hover:text-white">+91 98765 43210</a></li>
              <li>
                <button type="button" onClick={onOpenContact} className="font-semibold text-[#F5B841] hover:underline cursor-pointer">
                  Send an Enquiry &rarr;
                </button>
              </li>
            </ul>
          </div>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-3 pt-6 text-xs text-slate-400">
          <span>&copy; 2026 Entertainment World™. All Rights Reserved.</span>
          <span>React + Tailwind CSS &bull; Powered by Spring Boot</span>
        </div>
      </div>
    </footer>
  );
}

export function PortalModal({ mode, onClose }) {
  if (!mode) return null;
  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-[#0B132B]/70 p-4 backdrop-blur-sm"
      role="dialog"
      aria-modal="true"
      onClick={(e) => { if (e.target === e.currentTarget) onClose(); }}
    >
      <div className="max-h-[88vh] w-full max-w-3xl overflow-y-auto rounded-2xl bg-white p-6 shadow-2xl">
        <div className="mb-5 flex items-start justify-between gap-4">
          <div>
            <h3 className="text-xl font-extrabold text-[#0B132B]">
              {mode === 'register' ? 'Join Entertainment World' : 'Sign In to Your Portal'}
            </h3>
            <p className="text-sm text-slate-600">Choose your Entertainment World role to continue.</p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close portal selector"
            className="grid h-9 w-9 place-items-center rounded-lg border border-slate-200 text-slate-600 hover:bg-slate-50 cursor-pointer"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 md:grid-cols-3">
          {WORKSPACE_DASHBOARDS.map((p) => (
            <a
              key={p.title}
              href={p.href}
              className="flex items-center justify-between rounded-xl border border-slate-200 bg-slate-50 p-3.5 transition hover:-translate-y-0.5 hover:border-[#5B21B6]"
            >
              <div>
                <strong className="block text-sm font-bold text-[#0B132B]">{p.title}</strong>
                <span className="text-[11px] text-slate-500">{p.pill}</span>
              </div>
              <span className="text-sm font-bold text-[#5B21B6]">&rarr;</span>
            </a>
          ))}
        </div>
      </div>
    </div>
  );
}

export function ContactModal({ open, onClose }) {
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [message, setMessage] = useState('');
  const [status, setStatus] = useState({ text: '', ok: true });

  if (!open) return null;

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!name.trim() || !email.trim() || !message.trim()) {
      setStatus({ text: 'Please complete all fields.', ok: false });
      return;
    }
    try {
      const res = await fetch('/api/public/contact-enquiries', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ name: name.trim(), email: email.trim(), message: message.trim() }),
      });
      if (!res.ok) throw new Error('Request failed');
      setName('');
      setEmail('');
      setMessage('');
      setStatus({ text: 'Message sent! Our team will reach out shortly.', ok: true });
    } catch {
      setStatus({ text: 'Unable to send right now. Please email info@entertainmentworld.com.', ok: false });
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-[#0B132B]/70 p-4 backdrop-blur-sm"
      role="dialog"
      aria-modal="true"
      onClick={(e) => { if (e.target === e.currentTarget) onClose(); }}
    >
      <div className="w-full max-w-md rounded-2xl bg-white p-6 shadow-2xl">
        <div className="mb-4 flex items-start justify-between gap-3">
          <div>
            <h3 className="text-lg font-extrabold text-[#0B132B]">Contact Entertainment World</h3>
            <p className="text-xs text-slate-500">Hyderabad, Telangana, India &bull; info@entertainmentworld.com</p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close contact dialog"
            className="grid h-8 w-8 place-items-center rounded-lg border border-slate-200 text-slate-600 cursor-pointer"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-3" noValidate>
          <input
            type="text"
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="Your Full Name"
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-[#5B21B6] focus:outline-none"
          />
          <input
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="Your Email Address"
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-[#5B21B6] focus:outline-none"
          />
          <textarea
            rows={3}
            value={message}
            onChange={(e) => setMessage(e.target.value)}
            placeholder="Tell us how we can help..."
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-[#5B21B6] focus:outline-none"
          />
          <button
            type="submit"
            className="w-full rounded-lg bg-[#5B21B6] py-2.5 text-sm font-bold text-white transition hover:bg-[#6C3CE9] cursor-pointer"
          >
            Send Message
          </button>
          {status.text && (
            <p className={`text-xs font-semibold ${status.ok ? 'text-emerald-600' : 'text-red-600'}`}>
              {status.text}
            </p>
          )}
        </form>
      </div>
    </div>
  );
}
