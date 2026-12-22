(function () {
  'use strict';

  function esc(v) {
    return String(v ?? '').replace(/[&<>"']/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
  }
  async function api(url, opts) {
    const res = await fetch(url, {
      credentials: 'same-origin',
      headers: { 'Content-Type': 'application/json', ...(opts?.headers || {}) },
      ...(opts || {})
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.message || data.error || 'Request failed');
    return data;
  }

  function statusBadge(ph) {
    const st = ph.suspended ? 'SUSPENDED' : String(ph.verificationStatus || 'PENDING').toUpperCase();
    const cls = st === 'APPROVED' ? 'ew-badge-approved' : (['REJECTED', 'SUSPENDED'].includes(st) ? 'ew-badge-rejected' : 'ew-badge-pending');
    return `<span class="ew-badge ${cls}">${esc(st.replace(/_/g, ' '))}</span>`;
  }

  function renderInlineDocPreview(phId, doc) {
    const url = `/api/admin/production-houses/${phId}/documents/${doc.id}?download=false`;
    const isImg = /image\//i.test(doc.contentType || '') || /\.(jpg|jpeg|png|webp)$/i.test(doc.originalFileName || '');
    const isPdf = /pdf/i.test(doc.contentType || '') || /\.pdf$/i.test(doc.originalFileName || '');
    if (isImg) {
      return `<img src="${esc(url)}" alt="${esc(doc.originalFileName)}" style="width:100%;max-height:220px;object-fit:contain;border-radius:8px;margin-top:8px;background:#f8fafc;border:1px solid #e2e8f0;">`;
    }
    if (isPdf) {
      return `<iframe src="${esc(url)}" title="${esc(doc.originalFileName)}" style="width:100%;height:220px;border-radius:8px;margin-top:8px;border:1px solid #e2e8f0;background:#fff;"></iframe>`;
    }
    return '';
  }

  async function loadProductionHouses() {
    const listEl = document.getElementById('admin-ph-list');
    const logsEl = document.getElementById('admin-ph-logs');
    if (!listEl) return;
    try {
      const qs = new URLSearchParams({
        q: document.getElementById('adm-ph-q')?.value.trim() || '',
        status: document.getElementById('adm-ph-status')?.value || 'ALL',
        city: document.getElementById('adm-ph-city')?.value.trim() || '',
        dateFrom: document.getElementById('adm-ph-from')?.value || '',
        dateTo: document.getElementById('adm-ph-to')?.value || ''
      });
      const [appsRes, logsRes] = await Promise.allSettled([
        api('/api/admin/production-houses?' + qs.toString()),
        api('/api/admin/production-houses/action-logs')
      ]);

      if (appsRes.status === 'rejected') {
        throw new Error(appsRes.reason?.message || 'Unable to load Production House applications.');
      }
      const apps = appsRes.value || [];
      const logs = logsRes.status === 'fulfilled' ? (logsRes.value || []) : [];

      const pendingCnt = apps.filter(a => ['PENDING', 'UNDER_REVIEW', 'NEED_MORE_INFO'].includes(String(a.verificationStatus || '').toUpperCase())).length;
      const badge = document.getElementById('admin-ph-badge');
      if (badge) badge.textContent = String(pendingCnt);

      listEl.innerHTML = apps.length ? apps.map(ph => {
        const docs = ph.documents || [];
        return `
        <article class="ew-panel" style="padding:16px;">
          <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:10px;">
            <div>
              <h3 style="margin:0 0 4px;">${esc(ph.companyName)} ${ph.verifiedBadge ? '<span style="color:#059669;">✓ Verified</span>' : ''}</h3>
              <div class="ew-app-meta">${esc(ph.companyType)} · ${esc(ph.city || '')}, ${esc(ph.state || '')} · Est. ${esc(ph.yearEstablished || '')} · ${esc(ph.officialEmail)}</div>
              <div class="ew-app-meta" style="margin-top:3px;">Contact: ${esc(ph.contactPersonName)} (${esc(ph.contactPersonDesignation || '')}) · ${esc(ph.phoneNumber || '')}</div>
            </div>
            ${statusBadge(ph)}
          </div>
          ${docs.length ? `
            <div style="margin-top:10px;padding:10px;border-radius:10px;background:#f8fafc;border:1px solid #e2e8f0;">
              <div style="font-size:12px;font-weight:700;color:#334155;margin-bottom:6px;">Uploaded Verification Documents (${docs.length}):</div>
              <div style="display:flex;gap:8px;flex-wrap:wrap;">
                ${docs.map(doc => `
                  <span style="display:inline-flex;align-items:center;gap:6px;padding:4px 8px;border-radius:8px;background:#fff;border:1px solid #cbd5e1;font-size:12px;">
                    <strong>${esc(doc.documentType)}</strong>
                    <a href="/api/admin/production-houses/${ph.id}/documents/${doc.id}?download=false" target="_blank" rel="noopener noreferrer" style="color:#2563eb;font-weight:700;">Preview</a>
                    <a href="/api/admin/production-houses/${ph.id}/documents/${doc.id}?download=true" style="color:#059669;font-weight:700;">Download</a>
                  </span>
                `).join('')}
              </div>
            </div>
          ` : '<div class="ew-app-meta" style="margin-top:8px;">No verification documents uploaded.</div>'}
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:12px;">
            <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="window.EW_ADMIN_PH.openDetail(${ph.id})">Inspect Docs &amp; Projects</button>
            ${!ph.suspended && ph.verificationStatus !== 'APPROVED' ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" onclick="window.EW_ADMIN_PH.decide(${ph.id}, 'APPROVE')">✓ Approve</button>` : ''}
            ${!ph.suspended && ph.verificationStatus === 'PENDING' ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="window.EW_ADMIN_PH.decide(${ph.id}, 'UNDER_REVIEW')">Mark Under Review</button>` : ''}
            ${!ph.suspended && ph.verificationStatus !== 'APPROVED' ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="window.EW_ADMIN_PH.decide(${ph.id}, 'NEED_MORE_INFO')">Need More Info</button>` : ''}
            ${!ph.suspended && ph.verificationStatus !== 'APPROVED' ? `<button type="button" class="ew-btn ew-btn-danger ew-btn-sm" onclick="window.EW_ADMIN_PH.decide(${ph.id}, 'REJECT')">✕ Reject</button>` : ''}
            ${!ph.suspended && ph.verificationStatus === 'APPROVED' ? `<button type="button" class="ew-btn ew-btn-danger ew-btn-sm" onclick="window.EW_ADMIN_PH.decide(${ph.id}, 'SUSPEND')">Suspend</button>` : ''}
            ${ph.suspended ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" onclick="window.EW_ADMIN_PH.decide(${ph.id}, 'REACTIVATE')">Reactivate</button>` : ''}
          </div>
        </article>`;
      }).join('') : '<div class="ew-panel">No Production House applications match your filters.</div>';

      if (logsEl) {
        if (logsRes.status === 'rejected') {
          logsEl.innerHTML = `<p class="ew-app-meta" style="color:#b91c1c;">Could not load activity logs: ${esc(logsRes.reason?.message || 'error')}</p>`;
        } else {
          logsEl.innerHTML = logs.length ? logs.slice(0, 20).map(l => `
            <div style="padding:10px;border-bottom:1px solid #e2e8f0;font-size:13px;">
              <strong>${esc(l.companyName || 'PH #' + l.productionHouseId)}</strong> ·
              <span>${esc(l.action)} (${esc(l.previousStatus || 'NONE')} &rarr; ${esc(l.newStatus)})</span>
              <span class="ew-app-meta">by ${esc(l.adminName || 'Admin')} at ${esc(l.actionAt || '')}</span>
              ${l.noteOrReason ? `<div class="ew-app-meta">Note: ${esc(l.noteOrReason)}</div>` : ''}
            </div>
          `).join('') : '<p class="ew-app-meta">No action logs recorded yet.</p>';
        }
      }
    } catch (err) {
      listEl.innerHTML = `<div class="ew-panel" style="color:#b91c1c;">${esc(err.message)}</div>`;
    }
  }

  async function openDetail(id) {
    const bg = document.getElementById('admin-ph-modal-bg');
    const body = document.getElementById('admin-ph-modal-body');
    if (!bg || !body) return;
    body.innerHTML = 'Loading details...';
    bg.style.display = 'flex';
    const d = await api('/api/admin/production-houses/' + id);
    const docs = d.documents || [];
    const proofs = d.projectProofs || [];
    const logs = d.actionLogs || [];
    body.innerHTML = `
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <h2 style="margin:0;">${esc(d.companyName)} ${statusBadge(d)}</h2>
        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="document.getElementById('admin-ph-modal-bg').style.display='none'">✕ Close</button>
      </div>
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px;font-size:13px;margin-bottom:14px;">
        <div><strong>Type:</strong> ${esc(d.companyType)} (Est. ${esc(d.yearEstablished)})</div>
        <div><strong>Location:</strong> ${esc(d.registeredOfficeAddress)}, ${esc(d.city)}, ${esc(d.state)}</div>
        <div><strong>Email / Phone:</strong> ${esc(d.officialEmail)} · ${esc(d.phoneNumber)} (WA: ${esc(d.whatsappNumber)})</div>
        <div><strong>Contact Person:</strong> ${esc(d.contactPersonName)} (${esc(d.contactPersonDesignation)}) · ${esc(d.contactPersonMobile)} · ${esc(d.contactPersonEmail)}</div>
        <div><strong>Website / Socials:</strong> ${esc(d.websiteUrl || '—')} · IG: ${esc(d.instagramUrl || '—')} · YT: ${esc(d.youtubeUrl || '—')}</div>
        <div><strong>No-Fee Declaration:</strong> ${d.noActorFeeDeclared ? '✓ Signed' : 'No'} · <strong>Terms:</strong> ${d.termsAccepted ? '✓ Accepted' : 'No'}</div>
      </div>

      <h3 style="margin:12px 0 8px;">Uploaded Verification Documents (${docs.length})</h3>
      <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:12px;margin-bottom:14px;">
        ${docs.map(doc => `
          <div style="padding:10px;border:1px solid #cbd5e1;border-radius:10px;">
            <strong>${esc(doc.documentType)}</strong>
            <div class="ew-app-meta">${esc(doc.originalFileName)} (${Math.round((doc.fileSizeBytes || 0)/1024)} KB)</div>
            <div style="display:flex;gap:8px;margin-top:8px;">
              <a href="/api/admin/production-houses/${d.id}/documents/${doc.id}?download=false" target="_blank" rel="noopener noreferrer" class="ew-btn ew-btn-outline ew-btn-sm">Open Tab ↗</a>
              <a href="/api/admin/production-houses/${d.id}/documents/${doc.id}?download=true" class="ew-btn ew-btn-primary ew-btn-sm">Download</a>
            </div>
            ${renderInlineDocPreview(d.id, doc)}
          </div>
        `).join('') || '<p class="ew-app-meta">No documents uploaded.</p>'}
      </div>

      <h3 style="margin:12px 0 8px;">Proof of Work</h3>
      ${d.newcomerWithoutPastProjects ? `<p style="font-size:13px;"><strong>New Company Note:</strong> ${esc(d.sampleWorkNote)}<br><strong>Links:</strong> ${esc(d.sampleWorkLinks)}</p>` : ''}
      ${proofs.map(p => `
        <div style="padding:9px;border:1px solid #e2e8f0;border-radius:8px;margin-bottom:8px;font-size:13px;">
          <strong>${esc(p.projectName)}</strong> (${esc(p.projectType)}, ${esc(p.releaseYear)}) — Role: ${esc(p.roleDescription)}<br>
          <a href="${esc(p.projectLink)}" target="_blank" rel="noopener noreferrer">${esc(p.projectLink)}</a>
          ${p.posterOrImdbLink ? ` · <a href="${esc(p.posterOrImdbLink)}" target="_blank" rel="noopener noreferrer">IMDb / Poster ↗</a>` : ''}
        </div>
      `).join('')}

      <div style="display:flex;gap:8px;flex-wrap:wrap;margin:16px 0 12px;">
        <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" onclick="window.EW_ADMIN_PH.decide(${d.id}, 'APPROVE', true)">✓ Approve Production House</button>
        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="window.EW_ADMIN_PH.decide(${d.id}, 'UNDER_REVIEW', true)">Mark Under Review</button>
        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="window.EW_ADMIN_PH.decide(${d.id}, 'NEED_MORE_INFO', true)">Need More Info</button>
        <button type="button" class="ew-btn ew-btn-danger ew-btn-sm" onclick="window.EW_ADMIN_PH.decide(${d.id}, 'REJECT', true)">✕ Reject</button>
      </div>

      <h4 style="margin:10px 0 6px;">Audit Trail (${logs.length})</h4>
      ${logs.map(l => `<div class="ew-app-meta">${esc(l.action)}: ${esc(l.previousStatus)} &rarr; ${esc(l.newStatus)} by ${esc(l.adminName)} (${esc(l.actionAt)}) ${l.noteOrReason ? '— ' + esc(l.noteOrReason) : ''}</div>`).join('')}
    `;
  }

  async function decide(id, action, closeModalAfter) {
    let note = '';
    if (action === 'REJECT' || action === 'NEED_MORE_INFO' || action === 'SUSPEND') {
      note = prompt(`Enter required ${action === 'REJECT' ? 'rejection reason' : 'note'}:`, '');
      if (note === null || (!note.trim() && action !== 'SUSPEND')) return;
    } else if (action === 'APPROVE') {
      note = 'Approved & Verified by Super Admin.';
    }
    try {
      await api(`/api/admin/production-houses/${id}/decision`, {
        method: 'POST',
        body: JSON.stringify({ action, note })
      });
      if (closeModalAfter) document.getElementById('admin-ph-modal-bg').style.display = 'none';
      await loadProductionHouses();
    } catch (err) {
      alert(err.message);
    }
  }

  document.getElementById('adm-ph-filter-btn')?.addEventListener('click', loadProductionHouses);
  document.getElementById('adm-ph-refresh')?.addEventListener('click', loadProductionHouses);
  document.addEventListener('click', (e) => {
    if (e.target.closest('[data-view="production-houses"], [data-goto-view="production-houses"]')) {
      loadProductionHouses();
    }
  });
  window.EW_ADMIN_PH = { load: loadProductionHouses, openDetail, decide };
  document.addEventListener('DOMContentLoaded', loadProductionHouses);
  setTimeout(loadProductionHouses, 400);
})();
