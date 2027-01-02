(function () {
  'use strict';

  function esc(v) {
    return String(v ?? '').replace(/[&<>"']/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
  }
  async function api(url, opts) {
    const headers = { ...(opts?.headers || {}) };
    if (opts?.body && typeof opts.body === 'string' && !headers['Content-Type']) headers['Content-Type'] = 'application/json';
    const res = await fetch(url, { credentials: 'same-origin', ...opts, headers });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.message || data.error || 'Request failed');
    return data;
  }

  async function render() {
    const root = document.getElementById('adm-investor-kyb-root');
    if (!root) return;
    root.innerHTML = '<div class="ew-panel">Loading Investor KYB applications...</div>';
    try {
      const list = await api('/api/admin/investor-kyb');
      const badge = document.getElementById('admin-inv-kyb-badge');
      if (badge) badge.textContent = String(list.filter(x => String(x.kycStatus || '').toUpperCase() !== 'APPROVED').length);

      root.innerHTML = `
        <div class="ew-panel" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:14px;">
          <div>
            <h2 style="margin:0 0 2px;">Investor KYB Verification</h2>
            <p style="margin:0;font-size:0.83rem;color:#6B7280;">Verify Company Name, Registration Number (CIN/LLPIN), PAN, and GST before unlocking the Investor dashboard.</p>
          </div>
          <button type="button" onclick="window.ADM_INV_KYB.render()" style="padding:7px 13px;border:1px solid #D1D5DB;border-radius:8px;background:#fff;cursor:pointer;font-weight:600;">Refresh</button>
        </div>
        ${list.length ? list.map(inv => `
          <div class="ew-panel" style="margin-bottom:10px;">
            <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:12px;">
              <div style="flex:1;min-width:260px;">
                <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
                  <strong style="font-size:1rem;">${esc(inv.companyName || inv.firmName || inv.investorName)}</strong>
                  <span style="padding:2px 9px;border-radius:999px;font-size:0.72rem;font-weight:700;${inv.kycStatus === 'APPROVED' ? 'background:#ECFDF5;color:#065F46;border:1px solid #A7F3D0;' : inv.kycStatus === 'REJECTED' ? 'background:#FEF2F2;color:#991B1B;border:1px solid #FECACA;' : 'background:#FFFBEB;color:#92400E;border:1px solid #FDE68A;'}">${esc(inv.kycStatus || 'PENDING_REVIEW')}</span>
                </div>
                <div style="font-size:0.81rem;color:#6B7280;margin-top:3px;">${esc(inv.investorName)} · ${esc(inv.email || '')}${inv.phone ? ' · ' + esc(inv.phone) : ''}${inv.city ? ' · ' + esc(inv.city) : ''}</div>
                <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(170px,1fr));gap:8px;margin-top:9px;padding:10px;border-radius:9px;background:#F9FAFB;border:1px solid #E5E7EB;font-size:0.8rem;">
                  <div><strong style="color:#6B7280;display:block;font-size:0.7rem;">COMPANY NAME</strong>${esc(inv.companyName || '—')}</div>
                  <div><strong style="color:#6B7280;display:block;font-size:0.7rem;">REG NUMBER (CIN/LLPIN)</strong>${esc(inv.companyRegNumber || '—')}</div>
                  <div><strong style="color:#6B7280;display:block;font-size:0.7rem;">COMPANY PAN</strong>${esc(inv.companyPan || '—')}</div>
                  <div><strong style="color:#6B7280;display:block;font-size:0.7rem;">COMPANY GST</strong>${esc(inv.companyGstNumber || '—')}</div>
                </div>
                ${inv.kycRemarks ? `<div style="font-size:0.78rem;color:#6B7280;margin-top:6px;">Remarks: ${esc(inv.kycRemarks)}</div>` : ''}
              </div>
              <div style="display:flex;gap:8px;flex-wrap:wrap;">
                ${inv.kycStatus !== 'APPROVED' ? `<button type="button" onclick="window.ADM_INV_KYB.decide(${inv.id},'APPROVE')" style="padding:7px 14px;border-radius:8px;border:none;background:#065F46;color:#fff;font-weight:600;cursor:pointer;">Approve KYB</button>` : ''}
                ${inv.kycStatus !== 'REJECTED' ? `<button type="button" onclick="window.ADM_INV_KYB.decide(${inv.id},'REJECT')" style="padding:7px 14px;border-radius:8px;border:1px solid #FECACA;background:#FEF2F2;color:#991B1B;font-weight:600;cursor:pointer;">Reject</button>` : ''}
              </div>
            </div>
          </div>`).join('') : '<div class="ew-panel" style="color:#6B7280;">No investor KYB applications yet.</div>'}
      `;
    } catch (err) {
      root.innerHTML = `<div class="ew-panel" style="color:#991B1B;">${esc(err.message)}</div>`;
    }
  }

  window.ADM_INV_KYB = {
    render,
    async decide(id, action) {
      const remarks = action === 'REJECT' ? (prompt('Reason for rejecting KYB:') || '') : 'KYB verified and approved by Admin.';
      try {
        await api(`/api/admin/investor-kyb/${id}/decision`, { method: 'POST', body: JSON.stringify({ action, remarks }) });
        render();
      } catch (err) { alert(err.message); }
    }
  };

  document.addEventListener('click', (e) => {
    if (e.target?.closest?.('[data-view="investor-kyb"]')) setTimeout(render, 40);
  });
})();
