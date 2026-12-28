/* Brand Dashboard -> Events Module -> Event Agreements (EW-EVT-XXXX)
 * Strictly identifies companies by company_name and email (NO DB IDs exposed).
 */
(() => {
  'use strict';

  const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const money = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');

  let cachedList = [];

  function getBrandId() {
    return window.ewBrandPortal?.getBrandId ? window.ewBrandPortal.getBrandId() : (window.brandId || 1);
  }

  function toast(msg) {
    let el = document.getElementById('evt-agr-toast');
    if (!el) {
      el = document.createElement('div');
      el.id = 'evt-agr-toast';
      el.style.cssText = 'position:fixed;bottom:20px;right:20px;background:#0f172a;color:#fff;padding:12px 18px;border-radius:10px;font-size:13px;font-weight:600;z-index:99999;box-shadow:0 10px 25px rgba(0,0,0,.25);';
      document.body.appendChild(el);
    }
    el.textContent = msg;
    el.hidden = false;
    clearTimeout(el._t);
    el._t = setTimeout(() => { el.hidden = true; }, 3600);
  }

  async function api(path, opts = {}) {
    const brandId = getBrandId();
    const jwt = sessionStorage.getItem('ew_brand_jwt');
    const hdrs = {
      'Content-Type': 'application/json',
      'X-EW-Portal-Role': 'BRAND',
      ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}),
      ...(opts.headers || {})
    };
    const r = await fetch(`/api/v1/brand/${brandId}/event-agreements${path}`, {
      credentials: 'same-origin',
      ...opts,
      headers: hdrs
    });
    if (!r.ok) {
      let msg = `Request failed (${r.status})`;
      try { const d = await r.json(); msg = d.detail || d.message || d.error || msg; } catch (_) {}
      throw new Error(msg);
    }
    return r.status === 204 ? null : r.json();
  }

  function badgeColor(status) {
    const u = String(status || '').toUpperCase();
    if (['COMPLETED', 'SIGNED', 'PROOF APPROVED', 'PAID VIA RAZORPAY', 'PRODUCT BARTER CONFIRMED', 'MUTUAL CASH PAID', 'DIRECT UPI', 'NEFT/RTGS'].some((k) => u.includes(k))) {
      return 'background:#dcfce7;color:#166534;border:1px solid #86efac;';
    }
    if (u.includes('CHANGES')) return 'background:#fee2e2;color:#991b1b;border:1px solid #fca5a5;';
    if (u.includes('PROOF UPLOADED') || u.includes('AWAITING') || u.includes('PENDING') || u.includes('ADVANCE')) {
      return 'background:#fef3c7;color:#92400e;border:1px solid #fde68a;';
    }
    return 'background:#f1f5f9;color:#334155;border:1px solid #cbd5e1;';
  }

  function closeModal() {
    document.getElementById('brand-evt-agr-modal')?.remove();
  }

  function openModal(html) {
    closeModal();
    const bg = document.createElement('div');
    bg.id = 'brand-evt-agr-modal';
    bg.style.cssText = 'position:fixed;inset:0;background:rgba(15,23,42,.55);display:flex;align-items:center;justify-content:center;z-index:9999;padding:16px;';
    bg.innerHTML = `<div style="background:#fff;color:#0f172a;border-radius:16px;padding:22px;max-width:620px;width:100%;max-height:90vh;overflow-y:auto;box-shadow:0 24px 60px rgba(0,0,0,.3);">${html}</div>`;
    bg.addEventListener('click', (e) => { if (e.target === bg) closeModal(); });
    document.body.appendChild(bg);
    bg.querySelectorAll('[data-evt-close]').forEach((b) => b.addEventListener('click', closeModal));
  }

  function downloadGstInvoice(agr) {
    const isIgst = String(agr.gstType || '').toUpperCase() === 'IGST';
    const html = `<!doctype html><html><head><meta charset="utf-8"><title>${esc(agr.invoiceNumber || agr.agreementCode)}</title>
<style>body{font-family:Arial,sans-serif;max-width:800px;margin:28px auto;padding:0 18px;color:#0f172a;line-height:1.55}h1{color:#be123c;border-bottom:2px solid #be123c;padding-bottom:8px}.box{background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:14px;margin:14px 0}table{width:100%;border-collapse:collapse;margin-top:10px}th,td{padding:10px;border-bottom:1px solid #e2e8f0;text-align:left}.right{text-align:right}.total{font-size:1.1rem;font-weight:800;color:#be123c}</style></head><body>
<h1>Entertainment World™ — Tax Invoice (GST @ 18%)</h1>
<div class="box">
  <b>Invoice No:</b> ${esc(agr.invoiceNumber || 'INV-2026-0001')} &bull; <b>Agreement:</b> ${esc(agr.agreementCode)}<br>
  <b>Payment Status:</b> ${esc(agr.paymentStatus)} &bull; <b>Mode:</b> ${esc(agr.paymentMode || '—')} &bull; <b>Ref:</b> ${esc(agr.paymentRef || '—')}<br>
  <b>Date:</b> ${esc((agr.paidAt || agr.updatedAt || '').slice(0, 10))}
</div>
<div class="box">
  <b>Billed To (Brand):</b> ${esc(agr.brand_company_name)} (${esc(agr.brand_email)})<br>
  <b>Event Company:</b> ${esc(agr.event_company_name)} (${esc(agr.event_company_email)})<br>
  <b>Event:</b> ${esc(agr.eventTitle)} (${esc(agr.serviceOrTierType)}) &bull; ${esc(agr.city || '')}
</div>
<table><thead><tr><th>Description</th><th class="right">Amount (₹)</th></tr></thead><tbody>
  <tr><td>${esc(agr.serviceOrTierType)} — ${esc(agr.eventTitle)} (${esc(agr.agreementCode)})</td><td class="right">${money(agr.agreedAmount)}</td></tr>
  ${isIgst
    ? `<tr><td>IGST @ 18%</td><td class="right">${money(agr.igstAmount || agr.gstAmount)}</td></tr>`
    : `<tr><td>CGST @ 9%</td><td class="right">${money(agr.cgstAmount)}</td></tr>
       <tr><td>SGST @ 9%</td><td class="right">${money(agr.sgstAmount)}</td></tr>`}
  <tr><td class="total">Total Invoice Value (incl. GST)</td><td class="right total">${money(agr.totalAmountWithGst)}</td></tr>
  <tr><td>Amount Paid</td><td class="right"><b>${money(agr.amountPaid)}</b></td></tr>
  <tr><td>Remaining Balance</td><td class="right"><b>${money(agr.remainingBalance)}</b></td></tr>
</tbody></table>
<p style="margin-top:20px;font-size:12px;color:#64748b;">Isolated Event &amp; Sponsorship Agreement module (EW-EVT). Separate from EW-CON &amp; EW-PRM.</p>
</body></html>`;
    const blob = new Blob([html], { type: 'text/html;charset=utf-8' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = `GST-Invoice-${agr.invoiceNumber || agr.agreementCode}.html`;
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 1000);
  }

  function openProofReviewModal(agr) {
    const url = agr.proofMediaUrl || '';
    const isVideo = /\.(mp4|webm|mov|ogg)(\?|$)/i.test(url);
    const isImg = /\.(jpg|jpeg|png|gif|webp)(\?|$)/i.test(url) || url.startsWith('/uploads/');
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
        <div>
          <span class="badge" style="${badgeColor(agr.status)}font-size:11px;">${esc(agr.agreementCode)} &bull; EXECUTION PROOF</span>
          <h3 style="margin:4px 0 0;">Review Event Execution Proof</h3>
        </div>
        <button type="button" class="button secondary" data-evt-close>Close</button>
      </div>
      <div style="font-size:13px;color:#475569;margin-bottom:10px;">
        <b>${esc(agr.eventTitle)}</b> &bull; Event Company: <b>${esc(agr.event_company_name)}</b>
        ${agr.proofNotes ? `<br>Notes: ${esc(agr.proofNotes)}` : ''}
      </div>
      <div style="background:#0f172a;border-radius:10px;overflow:hidden;margin-bottom:12px;text-align:center;">
        ${isVideo
          ? `<video src="${esc(url)}" controls style="width:100%;max-height:320px;display:block;"></video>`
          : (isImg
            ? `<img src="${esc(url)}" alt="Event Execution Proof" style="width:100%;max-height:340px;object-fit:contain;display:block;">`
            : `<div style="padding:24px;color:#fff;"><p style="margin:0 0 10px;">Uploaded Proof Link</p><a href="${esc(url)}" target="_blank" rel="noopener" class="button">Open Proof Media ↗</a></div>`)}
      </div>
      <div style="margin-bottom:12px;">
        <label style="display:block;font-size:12px;font-weight:700;margin-bottom:4px;">Feedback / Remarks</label>
        <textarea id="evt-proof-feedback" rows="3" style="width:100%;padding:9px;border:1px solid #cbd5e1;border-radius:8px;" placeholder="Optional approval note or details if requesting changes...">${esc(agr.proofFeedbackNotes || '')}</textarea>
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;">
        <button type="button" class="button" id="evt-proof-approve-btn">Approve Execution Proof</button>
        <button type="button" class="button secondary" id="evt-proof-changes-btn" style="color:#be123c;border-color:#fda4af;">Request Changes</button>
      </div>
    `);

    document.getElementById('evt-proof-approve-btn')?.addEventListener('click', async () => {
      const feedback = document.getElementById('evt-proof-feedback').value.trim();
      try {
        await api(`/${encodeURIComponent(agr.agreementCode)}/review-proof`, {
          method: 'POST', body: JSON.stringify({ action: 'APPROVE', feedback })
        });
        toast(`Execution proof approved for ${agr.agreementCode}!`);
        closeModal();
        await load();
      } catch (err) { toast(err.message); }
    });

    document.getElementById('evt-proof-changes-btn')?.addEventListener('click', async () => {
      const feedback = document.getElementById('evt-proof-feedback').value.trim();
      if (!feedback) { toast('Please provide feedback for requesting proof changes.'); return; }
      try {
        await api(`/${encodeURIComponent(agr.agreementCode)}/review-proof`, {
          method: 'POST', body: JSON.stringify({ action: 'REQUEST_CHANGES', feedback })
        });
        toast(`Changes requested for ${agr.agreementCode}.`);
        closeModal();
        await load();
      } catch (err) { toast(err.message); }
    });
  }

  function openSettleModal(agr) {
    const isBarter = String(agr.serviceOrTierType || '').toLowerCase().includes('barter');
    const halfAmt = Math.round((Number(agr.totalAmountWithGst || 0) * 0.5) * 100) / 100;
    const remAmt = Number(agr.remainingBalance || agr.totalAmountWithGst || 0);
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
        <div>
          <span class="badge" style="${badgeColor('PENDING')}font-size:11px;">${esc(agr.agreementCode)} &bull; SETTLEMENT</span>
          <h3 style="margin:4px 0 0;">${isBarter ? 'Confirm Product Barter Delivery' : 'Settlement (Razorpay + 18% GST or Offline)'}</h3>
        </div>
        <button type="button" class="button secondary" data-evt-close>Close</button>
      </div>
      <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:12px;margin-bottom:14px;font-size:13px;">
        <div style="display:flex;justify-content:space-between;margin-bottom:4px;"><span>Event Company</span><b>${esc(agr.event_company_name)}</b></div>
        <div style="display:flex;justify-content:space-between;margin-bottom:4px;"><span>Agreed Amount</span><b>${money(agr.agreedAmount)}</b></div>
        <div style="display:flex;justify-content:space-between;margin-bottom:4px;"><span>GST @ 18%</span><b>${money(agr.gstAmount)}</b></div>
        <div style="display:flex;justify-content:space-between;border-top:1px solid #cbd5e1;padding-top:6px;margin-top:6px;font-size:15px;">
          <span><b>Total (incl. GST)</b></span><b style="color:#be123c;">${money(agr.totalAmountWithGst)}</b>
        </div>
        ${Number(agr.amountPaid || 0) > 0 ? `<div style="display:flex;justify-content:space-between;margin-top:4px;color:#166534;"><span>Already Paid</span><b>${money(agr.amountPaid)}</b></div>
        <div style="display:flex;justify-content:space-between;margin-top:2px;"><span>Remaining Balance</span><b>${money(remAmt)}</b></div>` : ''}
      </div>

      ${!isBarter ? `
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;margin-bottom:12px;">
          <div>
            <label style="display:block;font-size:12px;font-weight:700;margin-bottom:4px;">GST Tax Split</label>
            <select id="evt-gst-type" style="width:100%;padding:9px;border:1px solid #cbd5e1;border-radius:8px;">
              <option value="CGST_SGST">CGST 9% + SGST 9% (Intra-State)</option>
              <option value="IGST">IGST 18% (Inter-State)</option>
            </select>
          </div>
          <div>
            <label style="display:block;font-size:12px;font-weight:700;margin-bottom:4px;">Razorpay Payment Option</label>
            <select id="evt-rzp-plan" style="width:100%;padding:9px;border:1px solid #cbd5e1;border-radius:8px;">
              ${!agr.advancePaid && Number(agr.amountPaid || 0) === 0 ? `<option value="ADVANCE_50">50% Advance (${money(halfAmt)})</option>` : ''}
              <option value="FULL">100% / Remaining Balance (${money(remAmt)})</option>
            </select>
          </div>
        </div>
        <div style="margin-bottom:12px;">
          <label style="display:block;font-size:12px;font-weight:700;margin-bottom:4px;">Offline Mode &amp; UTR / Reference</label>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
            <select id="evt-offline-mode" style="width:100%;padding:9px;border:1px solid #cbd5e1;border-radius:8px;">
              <option value="MUTUAL_CASH">Mutual Cash Paid</option>
              <option value="DIRECT_UPI">Direct UPI</option>
              <option value="NEFT_RTGS">NEFT/RTGS</option>
            </select>
            <input id="evt-pay-ref" placeholder="UTR / Voucher Ref (optional)" style="width:100%;padding:9px;border:1px solid #cbd5e1;border-radius:8px;">
          </div>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <button type="button" class="button" id="evt-pay-rzp-btn">Pay with Razorpay</button>
          <button type="button" class="button secondary" id="evt-pay-offline-btn">Log Offline Payment</button>
        </div>
      ` : `
        <div style="margin-bottom:12px;">
          <label style="display:block;font-size:12px;font-weight:700;margin-bottom:4px;">Dispatch / Delivery Note (optional)</label>
          <input id="evt-pay-ref" placeholder="e.g. Dispatched 200 hampers via BlueDart" style="width:100%;padding:9px;border:1px solid #cbd5e1;border-radius:8px;">
        </div>
        <button type="button" class="button" id="evt-pay-barter-btn">Confirm Product Barter Delivery</button>
      `}
    `);

    document.getElementById('evt-pay-rzp-btn')?.addEventListener('click', async (e) => {
      const btn = e.currentTarget;
      const plan = document.getElementById('evt-rzp-plan').value;
      const gstType = document.getElementById('evt-gst-type').value;
      let ref = document.getElementById('evt-pay-ref').value.trim();
      const payAmt = plan === 'ADVANCE_50' ? halfAmt : remAmt;
      btn.disabled = true;
      try {
        if (window.EWRazorpay && typeof window.EWRazorpay.checkout === 'function') {
          try {
            const rz = await window.EWRazorpay.checkout({
              amount: payAmt,
              currency: 'INR',
              receipt: `evt_${agr.agreementCode}`,
              description: `Event Agreement ${agr.agreementCode} (${plan})`,
              buttonEl: btn,
              metadata: { moduleType: 'EVENT_AGREEMENT', agreementCode: agr.agreementCode }
            });
            ref = rz?.razorpay_payment_id || rz?.paymentId || ref;
          } catch (rzErr) {
            if (rzErr && rzErr.cancelled) { btn.disabled = false; return; }
          }
        }
        const updated = await api(`/${encodeURIComponent(agr.agreementCode)}/pay-razorpay`, {
          method: 'POST', body: JSON.stringify({ plan, gstType, paymentRef: ref })
        });
        toast(`${agr.agreementCode}: Paid via Razorpay! GST Invoice downloaded & logged to Billing.`);
        downloadGstInvoice(updated);
        closeModal();
        await load();
      } catch (err) {
        toast(err.message);
        btn.disabled = false;
      }
    });

    document.getElementById('evt-pay-offline-btn')?.addEventListener('click', async () => {
      const mode = document.getElementById('evt-offline-mode').value;
      const ref = document.getElementById('evt-pay-ref').value.trim();
      try {
        await api(`/${encodeURIComponent(agr.agreementCode)}/pay-offline`, {
          method: 'POST', body: JSON.stringify({ mode, paymentRef: ref })
        });
        toast(`${agr.agreementCode}: Offline payment logged. Awaiting Event Company confirmation.`);
        closeModal();
        await load();
      } catch (err) { toast(err.message); }
    });

    document.getElementById('evt-pay-barter-btn')?.addEventListener('click', async () => {
      const ref = document.getElementById('evt-pay-ref').value.trim();
      try {
        await api(`/${encodeURIComponent(agr.agreementCode)}/pay-offline`, {
          method: 'POST', body: JSON.stringify({ mode: 'BARTER', paymentRef: ref })
        });
        toast(`${agr.agreementCode}: Product Barter delivery confirmed! Status: Completed.`);
        closeModal();
        await load();
      } catch (err) { toast(err.message); }
    });
  }

  function openRatingModal(agr) {
    let stars = agr.rating || 5;
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
        <div>
          <span class="badge" style="${badgeColor('COMPLETED')}font-size:11px;">${esc(agr.agreementCode)}</span>
          <h3 style="margin:4px 0 0;">Rate ${esc(agr.event_company_name)}</h3>
        </div>
        <button type="button" class="button secondary" data-evt-close>Close</button>
      </div>
      <div id="evt-rate-stars" style="display:flex;gap:8px;font-size:30px;margin:10px 0;cursor:pointer;">
        ${[1, 2, 3, 4, 5].map((n) => `<span data-star="${n}" style="color:${n <= stars ? '#f59e0b' : '#cbd5e1'};">★</span>`).join('')}
      </div>
      <div style="margin-bottom:12px;">
        <label style="display:block;font-size:12px;font-weight:700;margin-bottom:4px;">Feedback</label>
        <textarea id="evt-rate-fb" rows="3" style="width:100%;padding:9px;border:1px solid #cbd5e1;border-radius:8px;" placeholder="How was the venue, execution, branding &amp; audience engagement?">${esc(agr.ratingFeedback || '')}</textarea>
      </div>
      <div style="display:flex;gap:8px;">
        <button type="button" class="button" id="evt-rate-submit-btn">Submit Rating</button>
        <button type="button" class="button secondary" data-evt-close>Cancel</button>
      </div>
    `);

    const wrap = document.getElementById('evt-rate-stars');
    wrap?.querySelectorAll('[data-star]').forEach((el) => {
      el.addEventListener('click', () => {
        stars = Number(el.dataset.star);
        wrap.querySelectorAll('[data-star]').forEach((s) => {
          s.style.color = Number(s.dataset.star) <= stars ? '#f59e0b' : '#cbd5e1';
        });
      });
    });

    document.getElementById('evt-rate-submit-btn')?.addEventListener('click', async () => {
      const feedback = document.getElementById('evt-rate-fb').value.trim();
      try {
        await api(`/${encodeURIComponent(agr.agreementCode)}/rate`, {
          method: 'POST', body: JSON.stringify({ rating: stars, feedback })
        });
        toast(`Rated ${agr.event_company_name} ${stars}/5 stars!`);
        closeModal();
        await load();
      } catch (err) { toast(err.message); }
    });
  }

  function render() {
    const countEl = document.getElementById('evTabAgrCount');
    if (countEl) countEl.textContent = String(cachedList.length);
    const listEl = document.getElementById('evAgreementsList');
    if (!listEl) return;

    if (!cachedList.length) {
      listEl.innerHTML = `<div class="empty">No Event Agreements (EW-EVT-XXXX) yet. They are auto-created when you approve a Venue / Full Event quote or when an Event Company approves your 4-Tier Sponsorship application.</div>`;
      return;
    }

    listEl.innerHTML = cachedList.map((a) => `
      <article class="card" style="padding:18px;margin-bottom:14px;">
        <div class="card-top" style="align-items:flex-start;gap:12px;flex-wrap:wrap;">
          <div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;margin-bottom:6px;">
              <span class="badge" style="background:#ffe4e6;color:#be123c;border:1px solid #fecdd3;font-weight:800;">${esc(a.agreementCode)} &bull; EVENT AGREEMENT</span>
              <span class="badge" style="background:#eef2ff;color:#3730a3;font-weight:700;">${esc(a.serviceOrTierType)}</span>
              <span class="badge" style="${badgeColor(a.status)}">${esc(a.status)}</span>
              <span class="badge" style="${badgeColor(a.paymentStatus)}">${esc(a.paymentStatus)}</span>
            </div>
            <h3 style="margin:2px 0 3px;">${esc(a.eventTitle)}</h3>
            <div class="muted" style="font-size:13px;">Event Company: <b>${esc(a.event_company_name)}</b> (${esc(a.event_company_email)})</div>
          </div>
          <div style="text-align:right;">
            <div class="muted" style="font-size:11px;text-transform:uppercase;">Agreed Amount</div>
            <div style="font-size:20px;font-weight:800;color:#be123c;">${money(a.agreedAmount)}</div>
            <div class="muted" style="font-size:11.5px;">Incl. 18% GST: ${money(a.totalAmountWithGst)}</div>
          </div>
        </div>

        ${a.deliverables ? `<p style="margin:10px 0 8px;font-size:13.5px;color:#334155;">${esc(a.deliverables)}</p>` : ''}

        <div class="muted" style="display:flex;flex-wrap:wrap;gap:16px;font-size:12.5px;margin:8px 0;">
          <span><b>Dates:</b> ${esc(a.startDate || 'TBD')}${a.endDate && a.endDate !== a.startDate ? ' to ' + esc(a.endDate) : ''}</span>
          <span><b>City:</b> ${esc(a.city || 'TBD')}</span>
          <span><b>Brand Signed:</b> ${a.brand_signed ? '✓ Signed' : 'Pending'}</span>
          <span><b>Event Co. Signed:</b> ${a.event_company_signed ? '✓ Signed' : 'Pending'}</span>
          <span><b>Proof:</b> ${a.proofApproved ? '✓ Approved' : (a.proofMediaUrl ? 'Uploaded' : 'Pending')}</span>
        </div>

        ${a.rating ? `<div style="margin:6px 0;font-size:13px;color:#d97706;"><b>Your Rating:</b> ${'★'.repeat(a.rating)}${'☆'.repeat(Math.max(0, 5 - a.rating))} (${a.rating}/5) ${a.ratingFeedback ? `<span class="muted">— "${esc(a.ratingFeedback)}"</span>` : ''}</div>` : ''}

        <div class="card-actions" style="display:flex;gap:8px;flex-wrap:wrap;margin-top:12px;">
          ${!a.brand_signed
            ? `<button type="button" class="button" data-evt-countersign="${esc(a.agreementCode)}">Countersign Agreement</button>`
            : `<span class="badge" style="${badgeColor('SIGNED')}">✓ Brand Countersigned</span>`}
          ${a.proofMediaUrl
            ? `<button type="button" class="button ${a.proofApproved ? 'secondary' : ''}" data-evt-review-proof="${esc(a.agreementCode)}">${a.proofApproved ? 'View Proof' : 'Review Execution Proof'}</button>`
            : ''}
          ${a.status !== 'Completed'
            ? `<button type="button" class="button" data-evt-settle="${esc(a.agreementCode)}">Settle &amp; GST Invoice</button>`
            : `<button type="button" class="button secondary" data-evt-invoice="${esc(a.agreementCode)}">⬇ GST Invoice</button>
               <button type="button" class="button" data-evt-rate="${esc(a.agreementCode)}">${a.rating ? 'Update Rating' : 'Rate Event Company'}</button>`}
        </div>
      </article>
    `).join('');

    listEl.querySelectorAll('[data-evt-countersign]').forEach((b) => b.addEventListener('click', async () => {
      const code = b.dataset.evtCountersign;
      b.disabled = true;
      try {
        await api(`/${encodeURIComponent(code)}/countersign`, { method: 'POST', body: JSON.stringify({}) });
        toast(`${code} countersigned!`);
        await load();
      } catch (err) { toast(err.message); b.disabled = false; }
    }));
    listEl.querySelectorAll('[data-evt-review-proof]').forEach((b) => b.addEventListener('click', () => {
      const agr = cachedList.find((x) => x.agreementCode === b.dataset.evtReviewProof);
      if (agr) openProofReviewModal(agr);
    }));
    listEl.querySelectorAll('[data-evt-settle]').forEach((b) => b.addEventListener('click', () => {
      const agr = cachedList.find((x) => x.agreementCode === b.dataset.evtSettle);
      if (agr) openSettleModal(agr);
    }));
    listEl.querySelectorAll('[data-evt-invoice]').forEach((b) => b.addEventListener('click', () => {
      const agr = cachedList.find((x) => x.agreementCode === b.dataset.evtInvoice);
      if (agr) downloadGstInvoice(agr);
    }));
    listEl.querySelectorAll('[data-evt-rate]').forEach((b) => b.addEventListener('click', () => {
      const agr = cachedList.find((x) => x.agreementCode === b.dataset.evtRate);
      if (agr) openRatingModal(agr);
    }));
  }

  async function load() {
    try {
      const list = await api('');
      cachedList = Array.isArray(list) ? list : [];
    } catch (_) {
      cachedList = [];
    }
    render();
  }

  function showTab() {
    const discoverPanel = document.getElementById('evDiscoverPanel');
    const enquiriesPanel = document.getElementById('evEnquiriesPanel');
    const agrPanel = document.getElementById('evAgreementsPanel');
    if (discoverPanel) discoverPanel.hidden = true;
    if (enquiriesPanel) enquiriesPanel.hidden = true;
    if (agrPanel) agrPanel.hidden = false;
    document.getElementById('evTabDiscoverBtn')?.classList.add('secondary');
    document.getElementById('evTabEnquiriesBtn')?.classList.add('secondary');
    const agrBtn = document.getElementById('evTabAgreementsBtn');
    if (agrBtn) agrBtn.classList.remove('secondary');
    load();
  }

  document.addEventListener('DOMContentLoaded', () => {
    document.getElementById('evTabAgreementsBtn')?.addEventListener('click', showTab);
    document.getElementById('evRefreshAgreementsBtn')?.addEventListener('click', load);
    document.getElementById('evTabDiscoverBtn')?.addEventListener('click', () => {
      const p = document.getElementById('evAgreementsPanel'); if (p) p.hidden = true;
      document.getElementById('evTabAgreementsBtn')?.classList.add('secondary');
    });
    document.getElementById('evTabEnquiriesBtn')?.addEventListener('click', () => {
      const p = document.getElementById('evAgreementsPanel'); if (p) p.hidden = true;
      document.getElementById('evTabAgreementsBtn')?.classList.add('secondary');
    });
  });

  window.EW_BRAND_EVENT_AGREEMENTS = { load, showTab };
})();
