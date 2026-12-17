import { useEffect, useRef, useState } from 'react';
import { ChevronLeft, ChevronRight } from 'lucide-react';
import { PLATFORM_STATS, SAMPLE_TESTIMONIALS } from '../data/platformData';

export default function StatsAndTestimonials() {
  const statsRef = useRef(null);
  const [counts, setCounts] = useState(() => PLATFORM_STATS.map(() => 0));
  const [testiIdx, setTestiIdx] = useState(0);

  useEffect(() => {
    const el = statsRef.current;
    if (!el) return undefined;
    let animated = false;

    const runCountUp = () => {
      if (animated) return;
      animated = true;
      const start = performance.now();
      const step = (now) => {
        const p = Math.min(1, (now - start) / 1000);
        const eased = 1 - Math.pow(1 - p, 3);
        setCounts(PLATFORM_STATS.map((s) => Math.round(s.target * eased)));
        if (p < 1) requestAnimationFrame(step);
      };
      requestAnimationFrame(step);
    };

    if ('IntersectionObserver' in window) {
      const io = new IntersectionObserver((entries) => {
        if (entries[0]?.isIntersecting) {
          runCountUp();
          io.disconnect();
        }
      }, { threshold: 0.25 });
      io.observe(el);
      return () => io.disconnect();
    }
    runCountUp();
    return undefined;
  }, []);

  const goTesti = (i) => setTestiIdx((i + SAMPLE_TESTIMONIALS.length) % SAMPLE_TESTIMONIALS.length);

  return (
    <>
      {/* Platform Statistics */}
      <section ref={statsRef} id="stats" className="bg-gradient-to-br from-[#0B132B] to-[#1E1B4B] py-14 text-white">
        <div className="mx-auto max-w-7xl px-4">
          <div className="mb-8 flex flex-wrap items-center justify-between gap-3">
            <h2 className="text-2xl font-extrabold sm:text-3xl">Platform Ecosystem Snapshot</h2>
            <span className="rounded-full border border-[#F5B841]/40 bg-[#F5B841]/15 px-3 py-1 text-xs font-bold text-[#F5B841]">
              Configurable Sample Metrics
            </span>
          </div>
          <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
            {PLATFORM_STATS.map((s, idx) => (
              <div
                key={s.key}
                className="rounded-2xl border border-white/15 bg-white/5 p-6 text-center backdrop-blur-sm"
              >
                <strong className="block text-3xl font-extrabold text-[#F5B841] tabular-nums sm:text-4xl">
                  {counts[idx].toLocaleString('en-IN')}{s.suffix}
                </strong>
                <span className="mt-1 block text-sm text-slate-200">{s.label}</span>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* Sample Testimonials Carousel */}
      <section id="testimonials" className="bg-white/70 py-16 sm:py-20">
        <div className="mx-auto max-w-5xl px-4">
          <header className="mx-auto mb-10 max-w-2xl text-center">
            <span className="mb-2 inline-block text-xs font-extrabold tracking-widest text-[#5B21B6]">
              COMMUNITY STORIES &bull; SAMPLE SHOWCASE
            </span>
            <h2 className="mb-2 text-3xl font-extrabold text-[#0B132B] sm:text-4xl">
              How Teams Use Entertainment World
            </h2>
            <p className="text-slate-600">
              Illustrative sample stories demonstrating workflows for professionals, vendors, and event organizers.
            </p>
          </header>

          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => goTesti(testiIdx - 1)}
              aria-label="Previous testimonial"
              className="hidden h-11 w-11 shrink-0 place-items-center rounded-full border border-slate-200 bg-white text-[#0B132B] transition hover:border-[#5B21B6] hover:text-[#5B21B6] sm:grid cursor-pointer"
            >
              <ChevronLeft className="h-5 w-5" />
            </button>

            <div className="w-full overflow-hidden rounded-2xl border border-slate-200 bg-slate-50 shadow-sm">
              <div
                className="flex transition-transform duration-500 ease-out"
                style={{ transform: `translateX(-${testiIdx * 100}%)` }}
              >
                {SAMPLE_TESTIMONIALS.map((item) => (
                  <article key={item.name} className="w-full shrink-0 p-8">
                    <span className="mb-3 inline-block rounded-full bg-purple-100 px-3 py-1 text-xs font-bold text-[#5B21B6]">
                      {item.badge}
                    </span>
                    <blockquote className="mb-5 text-lg leading-relaxed text-[#0B132B]">
                      &ldquo;{item.quote}&rdquo;
                    </blockquote>
                    <div className="flex items-center gap-3">
                      <img
                        src={item.avatar}
                        alt={item.name}
                        loading="lazy"
                        className="h-12 w-12 rounded-full object-cover object-[center_20%]"
                      />
                      <div>
                        <strong className="block text-sm font-bold text-[#0B132B]">{item.name}</strong>
                        <span className="text-xs text-slate-600">{item.role}</span>
                      </div>
                    </div>
                  </article>
                ))}
              </div>
            </div>

            <button
              type="button"
              onClick={() => goTesti(testiIdx + 1)}
              aria-label="Next testimonial"
              className="hidden h-11 w-11 shrink-0 place-items-center rounded-full border border-slate-200 bg-white text-[#0B132B] transition hover:border-[#5B21B6] hover:text-[#5B21B6] sm:grid cursor-pointer"
            >
              <ChevronRight className="h-5 w-5" />
            </button>
          </div>

          <div className="mt-5 flex justify-center gap-2">
            {SAMPLE_TESTIMONIALS.map((item, idx) => (
              <button
                key={item.name}
                type="button"
                onClick={() => goTesti(idx)}
                aria-label={`Testimonial ${idx + 1}`}
                className={`h-2.5 rounded-full transition-all cursor-pointer ${
                  idx === testiIdx ? 'w-6 bg-[#5B21B6]' : 'w-2.5 bg-slate-300'
                }`}
              />
            ))}
          </div>
        </div>
      </section>

      {/* Call to Action */}
      <section className="bg-gradient-to-br from-[#0B132B] via-[#5B21B6] to-[#3B0764] py-16 text-center text-white">
        <div className="mx-auto max-w-4xl px-4">
          <span className="mb-2 inline-block text-xs font-extrabold tracking-widest text-[#F5B841]">
            START YOUR JOURNEY
          </span>
          <h2 className="mb-3 text-3xl font-extrabold sm:text-4xl">Be Part of the Entertainment World</h2>
          <p className="mx-auto mb-7 max-w-2xl text-slate-200">
            Choose your workspace to showcase talent, book venues and equipment, organize live events, or discover verified opportunities.
          </p>
          <div className="flex flex-wrap justify-center gap-3">
            <a
              href="/unified-login.html?type=pro"
              className="rounded-xl bg-gradient-to-r from-[#F5B841] to-[#E5A93C] px-6 py-3 text-sm font-bold text-[#0B132B] shadow-lg transition hover:-translate-y-0.5"
            >
              Join as Professional
            </a>
            <a
              href="/vendors-login.html"
              className="rounded-xl bg-white px-6 py-3 text-sm font-bold text-[#0B132B] shadow-md transition hover:-translate-y-0.5"
            >
              Register as Vendor
            </a>
            <a
              href="/events-login.html"
              className="rounded-xl bg-white px-6 py-3 text-sm font-bold text-[#0B132B] shadow-md transition hover:-translate-y-0.5"
            >
              Join as Event Organizer
            </a>
            <a
              href="#categories"
              className="rounded-xl border border-white/35 bg-white/15 px-6 py-3 text-sm font-bold text-white backdrop-blur-md transition hover:bg-white/25"
            >
              Explore Opportunities
            </a>
          </div>
        </div>
      </section>
    </>
  );
}
