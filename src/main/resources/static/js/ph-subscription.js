/* Production House Subscription Pass UI — Admin-configurable passes, Razorpay Checkout & live subscriber counts */
(() => {
  'use strict';

  const CYCLES = [
    { key: 'MONTHLY', label: '1 Month', mult: 1, disc: 1.0, badge: '' },
    { key: 'QUARTERLY', label: '3 Months', mult: 3, disc: 0.95, badge: '5% OFF' },
    { key: 'HALF_YEARLY', label: '6 Months', mult: 6, disc: 0.90, badge: '10% OFF' },
    { key: 'ANNUAL', label: '1 Year', mult: 12, disc: 0.80, badge: '20% OFF' },
  ];

  let selectedCycle = 'MONTHLY';
  let cachedSummary = null;
  let cachedDashboard = null;

  const esc = (v) => {
    const d = document.createElement('div');
    d.textContent = v == null ? '' : String(v);
    return d.innerHTML;
  };
  const money = (n) => '₹' + Number(n || 0).toLocaleString('en-IN', { maximumFractionDigits: 2 });
  const fmtLimit = (v, unit) => {
    const n = Number(v);
    if (v === null || v === undefined || !Number.isFinite(n)) return '—';
    if (n < 0 || n >= 999999) return `Unlimited ${unit}`;
    return `${n} ${unit}`;
  };

  async function api(url, opts = {}) {
    const res = await fetch(url, Object.assign({ credentials: 'same-origin', cache: 'no-store' }, opts));
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.message || data.error || `Request failed (${res.status})`);
    return data;
  }

  function toast(msg, isErr) {
    if (window.PH?.toast) return window.PH.toast(msg, isErr);
    if (isErr) alert(msg); else console.log(msg);
  }

  function updateSidebarBadge(summary) {
    const badge = document.getElementById('badge-sub-pass');
    if (!badge) return;
    if (summary?.hasActivePass && summary?.activePass?.tier) {
      badge.textContent = String(summary.activePass.tier).toUpperCase();
      badge.style.background = '#d1fae5';
      badge.style.color = '#065f46';
    } else {
      badge.textContent = 'LOCK';
      badge.style.background = '#fee2e2';
      badge.style.color = '#991b1b';
    }
  }

  async function fetchSummary() {
    try {
      cachedSummary = await api('/api/subscriptions/live-summary');
      updateSidebarBadge(cachedSummary);
      return cachedSummary;
    } catch {
      return cachedSummary;
    }
  }

  function cyclePrice(plan, cycleKey) {
    const c = CYCLES.find(x => x.key === cycleKey) || CYCLES[0];
    const monthly = Number(plan.monthlyPrice || 0);
    if (cycleKey === 'ANNUAL' && plan.annualPrice != null && Number(plan.annualPrice) > 0) {
      return Number(plan.annualPrice);
    }
    return Math.round(monthly * c.mult * c.disc * 100) / 100;
  }

  function buildLockBannerHtml() {
    if (!cachedSummary || cachedSummary.hasActivePass) return '';
    return `
      <div class="ph-card ph-sub-lock-banner" style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;">
        <div>
          <div style="font-weight:800;color:#991b1b;font-size:0.95rem;">🔒 Subscription Pass Required</div>
          <div style="font-size:0.84rem;color:#7f1d1d;margin-top:2px;">Activate a Production House Subscription Pass (1, 3, 6, or 12 months) via Razorpay to unlock <strong>Create Movie Project</strong> and <strong>Send Face Request</strong>.</div>
        </div>
        <button type="button" class="ph-btn" onclick="window.PH.switchSection('subscription')">💎 Choose Subscription Pass →</button>
      </div>`;
  }

  async function buyPlan(plan, cycleKey, btnEl) {
    const base = cyclePrice(plan, cycleKey);
    const taxPct = Number(plan.taxPercent ?? 18);
    const gst = Math.round(base * taxPct) / 100;
    const total = Math.round((base + gst) * 100) / 100;
    const cycleLabel = (CYCLES.find(c => c.key === cycleKey) || CYCLES[0]).label;

    if (!window.EWRazorpay || typeof window.EWRazorpay.checkout !== 'function') {
      toast('Razorpay checkout script is not loaded. Refresh the page and try again.', true);
      return;
    }

    try {
      const verifyRes = await window.EWRazorpay.checkout({
        amount: total,
        currency: 'INR',
        receipt: `sub_${plan.id}_${cycleKey}`,
        description: `${plan.planName} — ${cycleLabel} Pass (incl. ${taxPct}% GST)`,
        buttonEl: btnEl || null,
        metadata: {
          moduleType: 'SUBSCRIPTION',
          planId: plan.id,
          billingCycle: cycleKey,
        },
      });
      if (!verifyRes) return;
      const paymentRef = verifyRes?.paymentId || verifyRes?.razorpay_payment_id || '';
      if (paymentRef && !verifyRes?.fulfillmentResult) {
        await api('/api/subscriptions/subscribe', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ planId: plan.id, billingCycle: cycleKey, paymentReference: paymentRef }),
        }).catch(() => null);
      }
      toast(`🎉 ${plan.planName} (${cycleLabel}) activated! Features unlocked.`);
      const root = document.getElementById('ph-view-root');
      await fetchSummary();
      if (root && document.querySelector('.ph-nav-btn[data-sec="subscription"]')?.classList.contains('active')) await render(root);
      else if (window.PH?.refreshActiveSection) await window.PH.refreshActiveSection();
    } catch (err) {
      if (err?.message && !/cancel/i.test(err.message)) {
        toast(err.message || 'Could not complete Razorpay checkout.', true);
      }
    }
  }

  async function render(root) {
    root.innerHTML = `<div class="ph-card"><p style="margin:0;color:#6e5250;">Loading Subscription Passes &amp; live subscriber dashboard...</p></div>`;
    try {
      const [dash, summary] = await Promise.all([
        api('/api/subscriptions/my'),
        api('/api/subscriptions/live-summary'),
      ]);
      cachedDashboard = dash;
      cachedSummary = summary;
      updateSidebarBadge(summary);

      const active = summary?.activePass || null;
      const plans = (dash.availablePlans || []).filter(p => p.active !== false);
      const history = dash.history || [];
      const counts = summary?.countsByPortal || {};

      root.innerHTML = `
        <div class="ph-card ph-sub-hero">
          <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:14px;flex-wrap:wrap;">
            <div>
              <h2 style="margin:0 0 4px;">💎 Production House Subscription Pass</h2>
              <p style="margin:0;font-size:0.86rem;color:#6e5250;">Admin-managed passes &amp; pricing. Pay securely with Razorpay to unlock movie projects, face requests, and production features.</p>
            </div>
            <div style="display:flex;gap:6px;flex-wrap:wrap;">
              ${CYCLES.map(c => `
                <button type="button" class="${selectedCycle === c.key ? 'ph-btn' : 'ph-btn-outline'}" data-ph-cycle="${c.key}" style="padding:7px 12px;font-size:0.8rem;">
                  ${esc(c.label)}${c.badge ? ` <span style="font-size:0.7rem;opacity:0.9;">(${esc(c.badge)})</span>` : ''}
                </button>`).join('')}
            </div>
          </div>
          ${active ? `
            <div class="ph-sub-active-banner" style="margin-top:14px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;">
              <div>
                <div style="font-weight:800;color:#065f46;">✓ Active Pass: ${esc(active.planName)} (${esc(active.tier)})</div>
                <div style="font-size:0.8rem;color:#047857;margin-top:2px;">Cycle: ${esc(active.billingCycle)} &bull; Valid until: <strong>${esc(active.endDate || '—')}</strong> &bull; ${fmtLimit(active.usageLimit, 'Movie Projects')} &bull; ${fmtLimit(active.projectApplicationsLimit, 'Face Requests')}</div>
              </div>
              <span class="ph-badge ph-badge-emerald">ACTIVE</span>
            </div>
          ` : `
            <div class="ph-sub-lock-banner" style="margin-top:14px;color:#991b1b;font-size:0.85rem;">
              <strong>🔒 No Active Subscription Pass.</strong> You cannot create new Movie Projects or send Face Requests until you activate a pass below.
            </div>
          `}
        </div>

        <div class="ph-card">
          <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:10px;">
            <h3 style="margin:0;">Real-Time Platform Active Subscribers</h3>
            <span style="font-size:0.75rem;color:#6e5250;">Live count: <strong>${Number(summary?.totalActiveSubscribers || 0)}</strong> active passes &bull; Updated just now</span>
          </div>
          <div class="ph-sub-stats-grid">
            ${[
              ['PRODUCTION_HOUSE', 'Production Houses'],
              ['CASTING', 'Casting Companies'],
              ['ACTOR', 'Professionals'],
              ['BRAND', 'Brands'],
              ['EVENT_MANAGEMENT', 'Events'],
              ['VENDOR', 'Vendors'],
              ['INVESTOR', 'Investors'],
            ].map(([key, label]) => `
              <div class="ph-sub-stat">
                <div class="ph-sub-stat-num">${Number(counts[key] || 0)}</div>
                <div class="ph-sub-stat-label">${esc(label)}</div>
              </div>`).join('')}
          </div>
        </div>

        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(265px,1fr));gap:14px;margin-bottom:16px;">
          ${plans.length ? plans.map((p, idx) => {
            const base = cyclePrice(p, selectedCycle);
            const taxPct = Number(p.taxPercent ?? 18);
            const gst = Math.round(base * taxPct) / 100;
            const total = Math.round((base + gst) * 100) / 100;
            const isCurrent = active && String(active.tier || '').toUpperCase() === String(p.tier || '').toUpperCase();
            const feats = Array.isArray(p.features) ? p.features : [];
            const cycleLabel = (CYCLES.find(c => c.key === selectedCycle) || CYCLES[0]).label;
            return `
              <div class="ph-card" style="margin:0;display:flex;flex-direction:column;border:${isCurrent ? '2px solid #059669' : '1px solid rgba(139,26,26,0.18)'};">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                  <span class="ph-badge ${isCurrent ? 'ph-badge-emerald' : 'ph-badge-amber'}">${esc(p.tier)}</span>
                  ${isCurrent ? '<span style="font-size:0.72rem;font-weight:800;color:#059669;">✓ CURRENT PLAN</span>' : ''}
                </div>
                <h3 style="margin:8px 0 4px;">${esc(p.planName)}</h3>
                <div style="font-size:1.75rem;font-weight:900;color:#8b1a1a;">${money(base)} <span style="font-size:0.78rem;font-weight:600;color:#6e5250;">/ ${esc(cycleLabel)}</span></div>
                <div style="font-size:0.74rem;color:#6e5250;margin-bottom:10px;">+ ${taxPct}% GST (${money(gst)}) = <strong>${money(total)} total</strong></div>
                <div class="ph-sub-limits">
                  🎬 ${fmtLimit(p.usageLimit, 'Projects')} &bull; 🎭 ${fmtLimit(p.projectApplicationsLimit, 'Face Requests')} &bull; 👥 ${fmtLimit(p.teamAccountsLimit, 'Team')}
                </div>
                <ul style="margin:0 0 14px;padding-left:18px;font-size:0.82rem;color:#4a2b29;display:grid;gap:4px;flex:1;">
                  ${feats.map(f => `<li>${esc(f)}</li>`).join('')}
                </ul>
                <button type="button" class="${isCurrent ? 'ph-btn-outline' : 'ph-btn'}" data-ph-buy="${idx}" style="width:100%;justify-content:center;">
                  ${isCurrent ? `↻ Renew ${esc(cycleLabel)} (${money(total)})` : `💳 Activate via Razorpay (${money(total)})`}
                </button>
              </div>`;
          }).join('') : `<div class="ph-card"><p style="margin:0;color:#6e5250;">No Production House subscription plans are configured yet. Please contact Admin.</p></div>`}
        </div>

        <div class="ph-card">
          <h3 style="margin:0 0 10px;">Subscription Billing History</h3>
          ${history.length ? `
            <div style="overflow-x:auto;">
              <table style="width:100%;border-collapse:collapse;font-size:0.83rem;">
                <thead>
                  <tr style="border-bottom:1px solid rgba(139,26,26,0.15);text-align:left;color:#6e5250;">
                    <th style="padding:8px;">Invoice</th>
                    <th style="padding:8px;">Plan</th>
                    <th style="padding:8px;">Cycle</th>
                    <th style="padding:8px;">Total (incl. GST)</th>
                    <th style="padding:8px;">Status</th>
                    <th style="padding:8px;">Valid Until</th>
                    <th style="padding:8px;">Receipt</th>
                  </tr>
                </thead>
                <tbody>
                  ${history.map((h, i) => `
                    <tr style="border-bottom:1px solid rgba(139,26,26,0.08);">
                      <td style="padding:8px;font-weight:700;">${esc(h.invoiceNumber)}</td>
                      <td style="padding:8px;">${esc(h.planName)} (${esc(h.tier)})</td>
                      <td style="padding:8px;">${esc(h.billingCycle)}</td>
                      <td style="padding:8px;font-weight:700;">${money(h.totalPaid)}</td>
                      <td style="padding:8px;"><span class="ph-badge ${h.status === 'ACTIVE' ? 'ph-badge-emerald' : 'ph-badge-amber'}">${esc(h.status)}</span></td>
                      <td style="padding:8px;">${esc(h.endDate || '—')}</td>
                      <td style="padding:8px;"><button type="button" class="ph-btn-outline" data-ph-sub-pdf="${i}" style="padding:4px 10px;font-size:0.75rem;">⬇ PDF</button></td>
                    </tr>`).join('')}
                </tbody>
              </table>
            </div>
          ` : `<p style="margin:0;color:#6e5250;font-size:0.84rem;">No subscription payments yet.</p>`}
        </div>
      `;

      root.querySelectorAll('[data-ph-cycle]').forEach(btn => {
        btn.addEventListener('click', () => {
          selectedCycle = btn.dataset.phCycle;
          render(root);
        });
      });
      root.querySelectorAll('[data-ph-buy]').forEach(btn => {
        btn.addEventListener('click', () => {
          const p = plans[Number(btn.dataset.phBuy)];
          if (p) buyPlan(p, selectedCycle, btn);
        });
      });
      root.querySelectorAll('[data-ph-sub-pdf]').forEach(btn => {
        btn.addEventListener('click', () => {
          const h = history[Number(btn.dataset.phSubPdf)];
          if (h && window.EWInvoicePdf) {
            window.EWInvoicePdf.download({ ...h, customerRole: 'Production House' });
          } else {
            toast('Invoice PDF generator not available.', true);
          }
        });
      });
    } catch (err) {
      root.innerHTML = `<div class="ph-card"><p style="margin:0;color:#991b1b;">Failed to load subscription passes: ${esc(err.message)}</p></div>`;
    }
  }

  window.PH_SUB = {
    render,
    fetchSummary,
    buildLockBannerHtml,
    hasActivePass: () => Boolean(cachedSummary?.hasActivePass),
    getSummary: () => cachedSummary,
  };
})();
