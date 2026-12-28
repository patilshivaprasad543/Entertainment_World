/* Production Dashboard -> Promotion Agreements & Deliverables (EW-PRM-XXXX)
 * Strictly identifies companies by company_name and email (no DB IDs exposed).
 */
(function () {
  'use strict';

  const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const money = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');

  let cachedList = [];

  function toast(msg) {
    let el = document.getElementById('bph-toast');
    if (!el) {
      el = document.createElement('div');
      el.id = 'bph-toast';
      el.className = 'bph-toast';
      document.body.appendChild(el);
    }
    el.textContent = msg;
    el.hidden = false;
    clearTimeout(el._t);
    el._t = setTimeout(() => { el.hidden = true; }, 3400);
  }

  function statusPillClass(s) {
    const u = String(s || '').toUpperCase();
    if (['COMPLETED', 'APPROVED', 'SIGNED'].includes(u)) return 'bph-pill bph-pill-green';
    if (['CHANGES REQUESTED'].includes(u)) return 'bph-pill bph-pill-red';
    if (['DRAFT SUBMITTED', 'PRODUCTION SIGNED', 'AWAITING COUNTERSIGN', 'PENDING SIGNATURE'].includes(u)) return 'bph-pill bph-pill-amber';
    return 'bph-pill';
  }

  function payPillClass(s) {
    const u = String(s || '').toUpperCase();
    if (u.includes('SETTLED') || u.includes('CASH PAID')) return 'bph-pill bph-pill-green';
    if (u.includes('ADVANCE')) return 'bph-pill bph-pill-amber';
    return 'bph-pill';
  }

  async function api(path, opts = {}) {
    const jwt = sessionStorage.getItem('ew_ph_jwt') || sessionStorage.getItem('ew_jwt') || '';
    const hdrs = {
      'Content-Type': 'application/json',
      'X-EW-Portal-Role': 'PRODUCTION_HOUSE',
      ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}),
      ...(opts.headers || {})
    };
    const r = await fetch(`/api/production-house/promotion-agreements${path}`, {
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

  function closeModal() {
    document.getElementById('ph-prm-modal')?.remove();
  }

  function openModal(html) {
    closeModal();
    const bg = document.createElement('div');
    bg.id = 'ph-prm-modal';
    bg.className = 'bph-modal-bg';
    bg.innerHTML = `<div class="bph-root bph-modal">${html}</div>`;
    bg.addEventListener('click', (e) => { if (e.target === bg) closeModal(); });
    document.body.appendChild(bg);
    bg.querySelectorAll('[data-ph-prm-close]').forEach((b) => b.addEventListener('click', closeModal));
  }

  function openUploadModal(agr, onReload) {
    openModal(`
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <div>
          <span class="bph-pill bph-pill-amber" style="margin-bottom:4px;display:inline-block;">${esc(agr.agreementCode)}</span>
          <h3 style="margin:0;">Upload Draft / Final Promotional Video</h3>
        </div>
        <button type="button" class="bph-btn bph-btn-ghost" data-ph-prm-close>Close</button>
      </div>
      <p style="margin:0 0 12px;font-size:13px;opacity:0.85;">
        Brand: <b>${esc(agr.brand_company_name)}</b> &bull; Campaign: <b>${esc(agr.title)}</b>
      </p>
      <form id="ph-prm-upload-form">
        <div class="bph-field">
          <label>Upload MP4 / Video File</label>
          <input type="file" name="file" accept="video/mp4,video/*" class="bph-input">
        </div>
        <div style="text-align:center;font-size:12px;opacity:0.65;margin:6px 0;">— OR paste a video link —</div>
        <div class="bph-field">
          <label>Promotional Video URL</label>
          <input type="url" name="videoUrl" class="bph-input" value="${esc(agr.videoUrl || '')}" placeholder="https://.../promo-cut.mp4 or YouTube/Drive link">
        </div>
        <div class="bph-field">
          <label>Version Notes / Deliverables Summary</label>
          <textarea name="versionNotes" class="bph-textarea" placeholder="e.g. Draft v2: Added logo reveal, color graded, 30s & 60s cuts...">${esc(agr.videoVersionNotes || '')}</textarea>
        </div>
        <div class="bph-field" style="display:flex;align-items:center;gap:8px;">
          <input type="checkbox" id="ph-prm-isfinal" name="isFinal" ${agr.videoIsFinal ? 'checked' : ''} style="width:auto;">
          <label for="ph-prm-isfinal" style="margin:0;cursor:pointer;">Mark as <b>Final Promotional Video</b> ready for approval</label>
        </div>
        <div class="bph-actions" style="margin-top:14px;">
          <button type="submit" class="bph-btn">Submit Video (Draft Submitted)</button>
          <button type="button" class="bph-btn bph-btn-ghost" data-ph-prm-close>Cancel</button>
        </div>
      </form>
    `);

    const form = document.getElementById('ph-prm-upload-form');
    form?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fd = new FormData(form);
      const file = fd.get('file');
      const videoUrl = String(fd.get('videoUrl') || '').trim();
      const versionNotes = String(fd.get('versionNotes') || '').trim();
      const isFinal = form.querySelector('[name="isFinal"]').checked;
      const submitBtn = form.querySelector('button[type="submit"]');
      submitBtn.disabled = true;
      submitBtn.textContent = 'Uploading...';
      try {
        if (file && file.size > 0) {
          const uploadFd = new FormData();
          uploadFd.append('file', file);
          uploadFd.append('versionNotes', versionNotes);
          uploadFd.append('isFinal', String(isFinal));
          const jwt = sessionStorage.getItem('ew_ph_jwt') || sessionStorage.getItem('ew_jwt') || '';
          const r = await fetch(`/api/production-house/promotion-agreements/${encodeURIComponent(agr.agreementCode)}/upload-video-file`, {
            method: 'POST',
            credentials: 'same-origin',
            headers: { 'X-EW-Portal-Role': 'PRODUCTION_HOUSE', ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}) },
            body: uploadFd
          });
          if (!r.ok) {
            let msg = `Upload failed (${r.status})`;
            try { const d = await r.json(); msg = d.detail || d.message || d.error || msg; } catch (_) {}
            throw new Error(msg);
          }
        } else {
          if (!videoUrl) {
            toast('Please select an MP4 file or paste a video link.');
            submitBtn.disabled = false;
            submitBtn.textContent = 'Submit Video (Draft Submitted)';
            return;
          }
          await api(`/${encodeURIComponent(agr.agreementCode)}/upload-video`, {
            method: 'POST',
            body: JSON.stringify({ videoUrl, versionNotes, isFinal })
          });
        }
        toast(`${agr.agreementCode}: Video submitted — status updated to Draft Submitted.`);
        closeModal();
        if (typeof onReload === 'function') await onReload();
      } catch (err) {
        toast(err.message);
        submitBtn.disabled = false;
        submitBtn.textContent = 'Submit Video (Draft Submitted)';
      }
    });
  }

  function renderHtml(list) {
    cachedList = Array.isArray(list) ? list : [];
    if (!cachedList.length) {
      return `
        <div class="bph-card" style="text-align:center;padding:28px;">
          <h3 style="margin:0 0 6px;">No Promotion Agreements (EW-PRM-XXXX) Yet</h3>
          <p style="margin:0;opacity:0.75;font-size:13px;">
            Promotion Agreements issued by Brands to your studio's <b>company_name</b> and <b>email</b> will appear here automatically.
          </p>
        </div>`;
    }

    return cachedList.map((a) => `
      <article class="bph-card" style="margin-bottom:14px;">
        <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;flex-wrap:wrap;">
          <div>
            <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:4px;">
              <span class="bph-pill" style="font-weight:800;letter-spacing:0.3px;">${esc(a.agreementCode)}</span>
              <span class="${statusPillClass(a.status)}">${esc(a.status)}</span>
              <span class="${payPillClass(a.paymentStatus)}">${esc(a.paymentStatus || 'Unpaid')}</span>
            </div>
            <h3 style="margin:4px 0 2px;">${esc(a.title)}</h3>
            <div style="font-size:13px;opacity:0.85;">
              Brand: <b>${esc(a.brand_company_name)}</b> (${esc(a.brand_email)})
            </div>
          </div>
          <div style="text-align:right;">
            <div style="font-size:11px;text-transform:uppercase;opacity:0.65;">Agreed Budget</div>
            <div style="font-size:20px;font-weight:800;">${money(a.agreedBudget)}</div>
            <div style="font-size:11.5px;opacity:0.7;">Incl. 18% GST: ${money(a.totalAmountWithGst)}</div>
          </div>
        </div>

        ${a.videoBrief ? `<p style="margin:10px 0 8px;font-size:13.5px;line-height:1.5;opacity:0.9;">${esc(a.videoBrief)}</p>` : ''}

        <div style="display:flex;flex-wrap:wrap;gap:16px;font-size:12.5px;opacity:0.85;margin:8px 0;">
          <span><b>Shoot Date:</b> ${esc(a.shootDate || 'TBD')}</span>
          <span><b>Delivery Date:</b> ${esc(a.deliveryDate || 'TBD')}</span>
          <span><b>Production Signed:</b> ${a.production_signed ? '✓ Signed' : 'Pending'}</span>
          <span><b>Brand Countersigned:</b> ${a.brand_signed ? '✓ Countersigned' : 'Pending'}</span>
          ${a.settlementRef ? `<span><b>Ref:</b> ${esc(a.settlementRef)}</span>` : ''}
        </div>

        ${a.brandFeedbackNotes && a.status === 'Changes Requested' ? `
          <div style="margin:8px 0;padding:10px 12px;border-radius:8px;background:rgba(220,38,38,0.12);border:1px solid rgba(220,38,38,0.3);font-size:13px;">
            <b>Brand Feedback (Changes Requested):</b> ${esc(a.brandFeedbackNotes)}
          </div>` : ''}

        ${a.videoUrl ? `
          <div style="margin:8px 0;font-size:12.5px;opacity:0.9;">
            <b>Submitted Video:</b> <a href="${esc(a.videoUrl)}" target="_blank" rel="noopener" style="text-decoration:underline;">${esc(a.videoIsFinal ? 'Final Video Cut' : 'Draft Video Cut')}</a>
            ${a.videoVersionNotes ? ` &bull; ${esc(a.videoVersionNotes)}` : ''}
          </div>` : ''}

        ${a.rating ? `
          <div style="margin:8px 0;font-size:13px;color:#fbbf24;">
            <b>Brand Rating:</b> ${'★'.repeat(a.rating)}${'☆'.repeat(Math.max(0, 5 - a.rating))} (${a.rating}/5)
            ${a.ratingFeedback ? `<span style="color:inherit;opacity:0.85;"> — "${esc(a.ratingFeedback)}"</span>` : ''}
          </div>` : ''}

        <div class="bph-actions" style="margin-top:12px;">
          ${!a.production_signed
            ? `<button type="button" class="bph-btn" data-ph-prm-sign="${esc(a.agreementCode)}">Sign Agreement</button>`
            : `<span class="bph-pill bph-pill-green">✓ Signed by Studio</span>`}
          <button type="button" class="bph-btn bph-btn-ghost" data-ph-prm-upload="${esc(a.agreementCode)}">
            ${a.videoUrl ? 'Upload Revised / Final Video' : 'Upload Draft / Final Promotional Video'}
          </button>
        </div>
      </article>
    `).join('');
  }

  function bindEvents(root, onReload) {
    if (!root) return;
    root.querySelectorAll('[data-ph-prm-sign]').forEach((btn) => {
      btn.addEventListener('click', async () => {
        const code = btn.dataset.phPrmSign;
        btn.disabled = true;
        try {
          await api(`/${encodeURIComponent(code)}/sign`, { method: 'POST', body: JSON.stringify({}) });
          toast(`${code} signed! Brand has been notified.`);
          if (typeof onReload === 'function') await onReload();
        } catch (err) {
          toast(err.message);
          btn.disabled = false;
        }
      });
    });

    root.querySelectorAll('[data-ph-prm-upload]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const code = btn.dataset.phPrmUpload;
        const agr = cachedList.find((x) => x.agreementCode === code);
        if (agr) openUploadModal(agr, onReload);
      });
    });
  }

  async function fetchList() {
    return api('').catch(() => []);
  }

  window.EW_PH_PRM_AGREEMENTS = {
    fetchList,
    renderHtml,
    bindEvents
  };
})();
