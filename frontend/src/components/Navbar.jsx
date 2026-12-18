import { useEffect, useRef, useState } from 'react';
import { ChevronDown, Menu, Star, X } from 'lucide-react';

const NAV_LINKS = [
  { label: 'Home', href: '#top' },
  { label: 'About Us', href: '#about-us' },
  { label: 'How It Works', href: '#how-it-works' },
  { label: 'Contact', href: '#contact' },
];

const INDUSTRY_CATEGORIES = [
  { label: 'Professionals & Users', href: '/unified-login.html' },
  { label: 'Casting & Production', href: '/login.html' },
  { label: 'Vendors', href: '/vendors-login.html' },
  { label: 'Events', href: '/events-login.html' },
  { label: 'Brand Promotions', href: '/brands-login.html' },
];

export default function Navbar({ onOpenPortal }) {
  const [menuOpen, setMenuOpen] = useState(false);
  const [catOpen, setCatOpen] = useState(false);
  const catRef = useRef(null);

  useEffect(() => {
    const onDocClick = (e) => {
      if (catRef.current && !catRef.current.contains(e.target)) {
        setCatOpen(false);
      }
    };
    document.addEventListener('mousedown', onDocClick);
    return () => document.removeEventListener('mousedown', onDocClick);
  }, []);

  return (
    <header className="sticky top-0 z-50 shadow-sm">
      <div className="hidden bg-[#0B132B] py-1.5 text-xs text-slate-300 sm:block">
        <div className="mx-auto flex max-w-7xl items-center justify-between px-4">
          <div className="flex items-center gap-4">
            <span className="font-semibold text-[#F5B841]">The Complete Entertainment Ecosystem</span>
            <a href="mailto:info@entertainmentworld.com" className="transition-colors hover:text-white">
              info@entertainmentworld.com
            </a>
          </div>
          <div className="flex items-center gap-3">
            <a href="/admin-login.html" className="transition-colors hover:text-white">
              Admin Portal
            </a>
          </div>
        </div>
      </div>

      <nav className="border-b border-slate-200 bg-white/95 backdrop-blur-md" aria-label="Primary Navigation">
        <div className="mx-auto flex min-h-[68px] max-w-7xl items-center justify-between gap-4 px-4">
          <a href="#top" className="flex shrink-0 items-center gap-2.5">
            <span className="grid h-9 w-9 place-items-center rounded-xl bg-gradient-to-br from-[#0B132B] to-[#5B21B6] shadow-md shadow-purple-900/20">
              <Star className="h-4 w-4 fill-[#F5B841] text-[#F5B841]" />
            </span>
            <span className="text-base font-extrabold tracking-tight text-[#0B132B]">
              Entertainment World™
            </span>
          </a>

          <div className="hidden items-center gap-1 lg:flex">
            <a
              href="#top"
              className="whitespace-nowrap rounded-lg px-2.5 py-1.5 text-[13px] font-semibold text-slate-700 transition-colors hover:bg-purple-50 hover:text-[#5B21B6]"
            >
              Home
            </a>
            <a
              href="#about-us"
              className="whitespace-nowrap rounded-lg px-2.5 py-1.5 text-[13px] font-semibold text-slate-700 transition-colors hover:bg-purple-50 hover:text-[#5B21B6]"
            >
              About Us
            </a>

            <div ref={catRef} className="relative">
              <button
                type="button"
                onClick={() => setCatOpen((v) => !v)}
                aria-expanded={catOpen}
                className="inline-flex items-center gap-1 whitespace-nowrap rounded-lg px-2.5 py-1.5 text-[13px] font-semibold text-slate-700 transition-colors hover:bg-purple-50 hover:text-[#5B21B6] cursor-pointer"
              >
                Industry Categories
                <ChevronDown className={`h-3.5 w-3.5 transition-transform ${catOpen ? 'rotate-180' : ''}`} />
              </button>
              {catOpen && (
                <div className="absolute left-0 top-full z-[999] mt-2 w-56 rounded-xl border border-slate-200 bg-white p-1.5 shadow-xl">
                  {INDUSTRY_CATEGORIES.map((cat) => (
                    <a
                      key={cat.label}
                      href={cat.href}
                      onClick={() => setCatOpen(false)}
                      className="block rounded-lg px-3 py-2 text-xs font-semibold text-slate-700 transition-colors hover:bg-purple-50 hover:text-[#5B21B6]"
                    >
                      {cat.label}
                    </a>
                  ))}
                </div>
              )}
            </div>

            <a
              href="#how-it-works"
              className="whitespace-nowrap rounded-lg px-2.5 py-1.5 text-[13px] font-semibold text-slate-700 transition-colors hover:bg-purple-50 hover:text-[#5B21B6]"
            >
              How It Works
            </a>
            <a
              href="#contact"
              className="whitespace-nowrap rounded-lg px-2.5 py-1.5 text-[13px] font-semibold text-slate-700 transition-colors hover:bg-purple-50 hover:text-[#5B21B6]"
            >
              Contact
            </a>
          </div>

          <div className="hidden shrink-0 items-center gap-2 lg:flex">
            <button
              type="button"
              onClick={() => onOpenPortal('login')}
              className="rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-bold text-[#0B132B] transition hover:border-[#5B21B6] hover:text-[#5B21B6] cursor-pointer"
            >
              Login / Sign In
            </button>
            <button
              type="button"
              onClick={() => onOpenPortal('register')}
              className="rounded-lg bg-gradient-to-r from-[#5B21B6] to-[#6C3CE9] px-3.5 py-2 text-xs font-bold text-white shadow-md shadow-purple-700/25 transition hover:-translate-y-0.5 cursor-pointer"
            >
              Join Now
            </button>
          </div>

          <button
            type="button"
            onClick={() => setMenuOpen((v) => !v)}
            className="grid h-10 w-10 place-items-center rounded-lg border border-slate-200 text-[#0B132B] lg:hidden cursor-pointer"
            aria-label="Toggle Menu"
            aria-expanded={menuOpen}
          >
            {menuOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
          </button>
        </div>

        {menuOpen && (
          <div className="border-t border-slate-200 bg-white px-4 py-4 shadow-lg lg:hidden">
            <div className="flex flex-col gap-1">
              {NAV_LINKS.map((item) => (
                <a
                  key={item.label}
                  href={item.href}
                  onClick={() => setMenuOpen(false)}
                  className="rounded-lg px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-purple-50 hover:text-[#5B21B6]"
                >
                  {item.label}
                </a>
              ))}
              <div className="mt-1 border-t border-slate-100 pt-2">
                <div className="px-3 py-1 text-[11px] font-extrabold uppercase tracking-wider text-[#5B21B6]">
                  Industry Categories
                </div>
                {INDUSTRY_CATEGORIES.map((cat) => (
                  <a
                    key={cat.label}
                    href={cat.href}
                    onClick={() => setMenuOpen(false)}
                    className="block rounded-lg px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-purple-50 hover:text-[#5B21B6]"
                  >
                    {cat.label}
                  </a>
                ))}
              </div>
              <div className="mt-3 flex gap-2">
                <button
                  type="button"
                  onClick={() => { setMenuOpen(false); onOpenPortal('login'); }}
                  className="flex-1 rounded-lg border border-slate-300 py-2 text-sm font-bold text-[#0B132B]"
                >
                  Login / Sign In
                </button>
                <button
                  type="button"
                  onClick={() => { setMenuOpen(false); onOpenPortal('register'); }}
                  className="flex-1 rounded-lg bg-[#5B21B6] py-2 text-sm font-bold text-white"
                >
                  Join Now
                </button>
              </div>
            </div>
          </div>
        )}
      </nav>
    </header>
  );
}
