/* Event Management Dashboard -> Event Agreements (EW-EVT-XXXX)
 * Strictly identifies companies by company_name and email (NO DB IDs exposed).
 */
(() => {
  'use strict';

  const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const money = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');

  let cachedList = [];

  function toast(msg) {
    let el = document.getElementById('org-evt-agr-toast');
    if (!el) {
      el = document.createElement('div');
      el.id = 'org-evt-agr-toast';
      el.style.cssText = 'position:fixed;bottom:20px;right:20px;background:#0f172a;color:#fff;padding:12px 18px;border-radius:10px;font-size:13px;font-weight:600;z-index:99999;box-shadow:0 10px 25px rgba(0,0,0,.25);';
      document.body.appendChild(el);
    }
    el.textContent = msg;
    el.hidden = false;
    clearTimeout(el._t);
    el._t = setTimeout(() => { el.hidden = true; }, 3600);
  }

  async function api(path, opts = {}) {
    const r = await fetch(`/api/organizer/event-agreements${path}`, {
      credentials: 'same-origin',
      headers: { 'Content-Type': 'application/json', 'X-EW-Portal-Role': 'EVENT_MANAGEMENT', ...(opts.headers || {}) },
      ...opts
    });
    if (!r.ok) {
      let msg = `Request failed (${r.status})`;
      try { const d = await r.json(); msg = d.detail || d.message || d.error || msg; } catch (_) {}
      throw new Error(msg);
    }
    return r.status === 204 ? null : r.json();
  }

  function closeModal() {
    document.getElementById('org-evt-agr-modal')?.remove();
  }

  function openModal(html) {
    closeModal();
    const bg = document.createElement('div');
    bg.id = 'org-evt-agr-modal';
    bg.style.cssText = 'position:fixed;inset:0;background:rgba(15,23,42,.58);display:flex;align-items:center;justify-content:center;z-index:9999;padding:16px;';
    bg.innerHTML = `<div style="background:#fff;color:#0f172a;border-radius:16px;padding:22px;max-width:600px;width:100%;max-height:90vh;overflow-y:auto;box-shadow:0 24px 60px rgba(0,0,0,.3);">${html}</div>`;
    bg.addEventListener('click', (e) => { if (e.target === bg) closeModal(); });
    document.body.appendChild(bg);
    bg.querySelectorAll('[data-org-evt-close]').forEach((b) => b.addEventListener('click', closeModal));
  }

  function parseVideos(raw) {
    if (!raw) return [];
    try {
      const parsed = JSON.parse(raw);
      return Array.isArray(parsed) ? parsed : [];
    } catch (_) {
      return [];
    }
  }

  function openMediaModal(agr) {
    const videos = parseVideos(agr.attachedPromoVideosJson);
    const logo = agr.brandLogoUrl || '';
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <div>
          <span style="font-size:11px;font-weight:800;color:#be123c;">${esc(agr.agreementCode)} &bull; BRAND MEDIA</span>
          <h3 style="margin:2px 0 0;">Attached Brand Media (${esc(agr.brand_company_name)})</h3>
        </div>
        <button type="button" class="btn btn-secondary" data-org-evt-close>Close</button>
      </div>
      ${logo ? `
        <div style="margin-bottom:14px;padding:12px;border:1px solid #e2e8f0;border-radius:10px;">
          <div style="font-size:12px;font-weight:700;margin-bottom:8px;">Brand Logo (for Stage Banners &amp; Standees)</div>
          <img src="${esc(logo)}" alt="Brand Logo" style="max-height:110px;border-radius:8px;border:1px solid #e2e8f0;margin-bottom:8px;display:block;">
          <a href="${esc(logo)}" target="_blank" download class="btn btn-secondary btn-sm">Download Logo ⬇</a>
        </div>` : ''}
      ${videos.length ? videos.map((v, i) => `
        <div style="margin-bottom:12px;padding:12px;border:1px solid #e2e8f0;border-radius:10px;">
          <div style="font-size:13px;font-weight:700;margin-bottom:6px;">${esc(v.title || 'Promotional Video ' + (i + 1))}</div>
          ${v.videoUrl ? `<a href="${esc(v.videoUrl)}" target="_blank" rel="noopener" class="btn btn-primary btn-sm">Preview / Download Video ↗</a>` : '<span class="muted">No URL attached</span>'}
        </div>`).join('') : '<p style="font-size:13px;color:#64748b;">No promotional videos were attached to this agreement.</p>'}
    `);
  }

  function openProofUploadModal(agr) {
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <div>
          <span style="font-size:11px;font-weight:800;color:#be123c;">${esc(agr.agreementCode)} &bull; EXECUTION PROOF</span>
          <h3 style="margin:2px 0 0;">Upload Event Execution Proof</h3>
        </div>
        <button type="button" class="btn btn-secondary" data-org-evt-close>Close</button>
      </div>
      <p style="font-size:13px;color:#475569;margin:0 0 12px;">Upload event-day photos or clips showing stage branding, booth setup, or LED screen playback for <b>${esc(agr.brand_company_name)}</b>.</p>
      <form id="org-evt-proof-form">
        <div style="margin-bottom:10px;">
          <label style="display:block;font-size:12px;font-weight:700;margin-bottom:4px;">Upload Photo / Video File</label>
          <input type="file" name="file" accept="image/*,video/*" style="width:100%;">
        </div>
        <div style="text-align:center;font-size:11.5px;color:#64748b;margin:6px 0;">— OR paste a proof link —</div>
        <div style="margin-bottom:10px;">
          <label style="display:block;font-size:12px;font-weight:700;margin-bottom:4px;">Proof Media URL</label>
          <input type="url" name="proofMediaUrl" value="${esc(agr.proofMediaUrl || '')}" placeholder="https://..." style="width:100%;padding:9px;border:1px solid #cbd5e1;border-radius:8px;">
        </div>
        <div style="margin-bottom:12px;">
          <label style="display:block;font-size:12px;font-weight:700;margin-bottom:4px;">Execution Notes</label>
          <textarea name="proofNotes" rows="3" placeholder="e.g. Main stage LED played brand promo video 6x during peak footfall; booth staffed..." style="width:100%;padding:9px;border:1px solid #cbd5e1;border-radius:8px;">${esc(agr.proofNotes || '')}</textarea>
        </div>
        <div style="display:flex;gap:8px;">
          <button type="submit" class="btn btn-primary">Submit Proof (Proof Uploaded)</button>
          <button type="button" class="btn btn-secondary" data-org-evt-close>Cancel</button>
        </div>
      </form>
    `);

    const form = document.getElementById('org-evt-proof-form');
    form?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = new FormData(form);
      const file = fd.get('file');
      const proofMediaUrl = String(fd.get('proofMediaUrl') || '').trim();
      const proofNotes = String(fd.get('proofNotes') || '').trim();
      const submitBtn = form.querySelector('button[type="submit"]');
      submitBtn.disabled = true;
      submitBtn.textContent = 'Uploading...';
      try {
        if (file && file.size > 0) {
          const up = new FormData();
          up.append('file', file);
          up.append('proofNotes', proofNotes);
          const r = await fetch(`/api/organizer/event-agreements/${encodeURIComponent(agr.agreementCode)}/upload-proof-file`, {
            method: 'POST', credentials: 'same-origin', headers: { 'X-EW-Portal-Role': 'EVENT_MANAGEMENT' }, body: up
          });
          if (!r.ok) throw new Error('Proof upload failed');
        } else {
          if (!proofMediaUrl) { toast('Select a file or paste a proof URL.'); submitBtn.disabled = false; submitBtn.textContent = 'Submit Proof (Proof Uploaded)'; return; }
          await api(`/${encodeURIComponent(agr.agreementCode)}/upload-proof`, {
            method: 'POST', body: JSON.stringify({ proofMediaUrl, proofNotes })
          });
        }
        toast(`${agr.agreementCode}: Proof uploaded! Brand notified.`);
        closeModal();
        await load();
      } catch (err) {
        toast(err.message);
        submitBtn.disabled = false;
        submitBtn.textContent = 'Submit Proof (Proof Uploaded)';
      }
    });
  }

  function render() {
    const badge = document.getElementById('org-evt-agr-badge');
    if (badge) {
      badge.textContent = String(cachedList.length);
      badge.hidden = cachedList.length === 0;
    }
    const root = document.getElementById('org-event-agreements-root');
    if (!root) return;

    const header = `
      <div class="panel-card" style="margin-bottom:1rem;">
        <div class="panel-header" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;">
          <div>
            <h2 style="margin:0;">Event &amp; Sponsorship Agreements (EW-EVT-XXXX)</h2>
            <p class="brand-subtitle" style="margin:2px 0 0;">Auto-generated from accepted Venue Bookings, Full Event Quotes &amp; 4-Tier Sponsorships. Strictly isolated from EW-CON &amp; EW-PRM.</p>
          </div>
          <button type="button" class="btn btn-secondary btn-sm" id="org-evt-agr-refresh">Refresh</button>
        </div>
      </div>`;

    if (!cachedList.length) {
      root.innerHTML = header + `<div class="panel-card" style="text-align:center;padding:2rem;">No <b>EW-EVT-XXXX</b> Event Agreements linked to your company name &amp; email yet.</div>`;
      root.querySelector('#org-evt-agr-refresh')?.addEventListener('click', load);
      return;
    }

    const cards = cachedList.map((a) => `
      <article class="panel-card" style="margin-bottom:1rem;">
        <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:12px;">
          <div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;margin-bottom:6px;">
              <span style="padding:3px 9px;border-radius:999px;background:#ffe4e6;color:#be123c;font-size:11px;font-weight:800;">${esc(a.agreementCode)} &bull; EVENT AGREEMENT</span>
              <span style="padding:3px 9px;border-radius:999px;background:#eef2ff;color:#3730a3;font-size:11px;font-weight:700;">${esc(a.serviceOrTierType)}</span>
              <span style="padding:3px 9px;border-radius:999px;background:#fef3c7;color:#92400e;font-size:11px;font-weight:700;">${esc(a.status)}</span>
              <span style="padding:3px 9px;border-radius:999px;background:#dcfce7;color:#166534;font-size:11px;font-weight:700;">${esc(a.paymentStatus)}</span>
            </div>
            <h3 style="margin:2px 0;">${esc(a.eventTitle)}</h3>
            <div style="font-size:13px;opacity:0.85;">Brand: <b>${esc(a.brand_company_name)}</b> (${esc(a.brand_email)})</div>
          </div>
          <div style="text-align:right;">
            <div style="font-size:11px;text-transform:uppercase;opacity:0.65;">Agreed Amount</div>
            <div style="font-size:19px;font-weight:800;">${money(a.agreedAmount)}</div>
            <div style="font-size:11.5px;opacity:0.75;">Incl. 18% GST: ${money(a.totalAmountWithGst)}</div>
          </div>
        </div>
        ${a.deliverables ? `<p style="margin:8px 0;font-size:13px;opacity:0.9;">${esc(a.deliverables)}</p>` : ''}
        <div style="display:flex;flex-wrap:wrap;gap:14px;font-size:12.5px;opacity:0.85;margin:8px 0;">
          <span><b>Dates:</b> ${esc(a.startDate || 'TBD')}${a.endDate && a.endDate !== a.startDate ? ' to ' + esc(a.endDate) : ''}</span>
          <span><b>City:</b> ${esc(a.city || 'TBD')}</span>
          <span><b>Your Sign:</b> ${a.event_company_signed ? '✓ Signed' : 'Pending'}</span>
          <span><b>Brand Sign:</b> ${a.brand_signed ? '✓ Countersigned' : 'Pending'}</span>
          ${a.paymentRef ? `<span><b>Ref:</b> ${esc(a.paymentRef)}</span>` : ''}
        </div>
        ${a.rating ? `<div style="margin:6px 0;font-size:13px;color:#d97706;"><b>Brand Rating:</b> ${'★'.repeat(a.rating)}${'☆'.repeat(Math.max(0, 5 - a.rating))} (${a.rating}/5) ${a.ratingFeedback ? `— "${esc(a.ratingFeedback)}"` : ''}</div>` : ''}
        <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:12px;">
          ${!a.event_company_signed
            ? `<button type="button" class="btn btn-primary btn-sm" data-org-evt-sign="${esc(a.agreementCode)}">Sign Agreement</button>`
            : `<span style="padding:5px 10px;border-radius:8px;background:#dcfce7;color:#166534;font-size:12px;font-weight:700;">✓ Signed</span>`}
          <button type="button" class="btn btn-secondary btn-sm" data-org-evt-media="${esc(a.agreementCode)}">View Attached Brand Media</button>
          <button type="button" class="btn btn-secondary btn-sm" data-org-evt-proof="${esc(a.agreementCode)}">${a.proofMediaUrl ? 'Update Execution Proof' : 'Upload Execution Proof'}</button>
          ${String(a.paymentStatus || '').toUpperCase().includes('PENDING CONFIRMATION') && !a.offlineConfirmedByEventCompany
            ? `<button type="button" class="btn btn-primary btn-sm" data-org-evt-confirm-pay="${esc(a.agreementCode)}">Confirm Payment Received</button>`
            : ''}
        </div>
      </article>
    `).join('');

    root.innerHTML = header + cards;
    root.querySelector('#org-evt-agr-refresh')?.addEventListener('click', load);
    root.querySelectorAll('[data-org-evt-sign]').forEach((b) => b.addEventListener('click', async () => {
      const code = b.dataset.orgEvtSign;
      b.disabled = true;
      try {
        await api(`/${encodeURIComponent(code)}/sign`, { method: 'POST', body: JSON.stringify({}) });
        toast(`${code} signed! Brand has been notified.`);
        await load();
      } catch (err) { toast(err.message); b.disabled = false; }
    }));
    root.querySelectorAll('[data-org-evt-media]').forEach((b) => b.addEventListener('click', () => {
      const agr = cachedList.find((x) => x.agreementCode === b.dataset.orgEvtMedia);
      if (agr) openMediaModal(agr);
    }));
    root.querySelectorAll('[data-org-evt-proof]').forEach((b) => b.addEventListener('click', () => {
      const agr = cachedList.find((x) => x.agreementCode === b.dataset.orgEvtProof);
      if (agr) openProofUploadModal(agr);
    }));
    root.querySelectorAll('[data-org-evt-confirm-pay]').forEach((b) => b.addEventListener('click', async () => {
      const code = b.dataset.orgEvtConfirmPay;
      if (!confirm(`Confirm you have received offline payment for ${code}? This will mark the agreement Completed and update Billing History.`)) return;
      try {
        await api(`/${encodeURIComponent(code)}/confirm-offline-payment`, { method: 'POST' });
        toast(`${code} marked Completed! Billing History updated.`);
        await load();
      } catch (err) { toast(err.message); }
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

  document.addEventListener('DOMContentLoaded', () => {
    document.querySelectorAll('[data-view="event-agreements"]').forEach((btn) => {
      btn.addEventListener('click', load);
    });
    load();
  });

  window.EW_ORG_EVENT_AGREEMENTS = { load };
})();
