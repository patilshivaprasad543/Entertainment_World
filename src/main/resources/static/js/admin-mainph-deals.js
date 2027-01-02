(function () {
  'use strict';

  function esc(v) {
    return String(v ?? '').replace(/[&<>"']/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
  }
  function inr(v) {
    const n = Number(v || 0);
    if (!Number.isFinite(n) || n <= 0) return '—';
    return '₹' + n.toLocaleString('en-IN', { maximumFractionDigits: 0 });
  }
  function fmtTime(dt) {
    if (!dt) return '';
    try { return new Date(dt).toLocaleString('en-IN', { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' }); }
    catch (_) { return ''; }
  }
  function fmtSize(bytes) {
    const n = Number(bytes || 0);
    if (!n) return '';
    if (n < 1024) return n + ' B';
    if (n < 1024 * 1024) return (n / 1024).toFixed(1) + ' KB';
    return (n / (1024 * 1024)).toFixed(1) + ' MB';
  }
  async function api(url, opts) {
    const headers = { ...(opts?.headers || {}) };
    if (String(url).startsWith('/api/admin/') && !headers['X-EW-Portal-Role']) {
      headers['X-EW-Portal-Role'] = 'ADMIN';
    }
    if (opts?.body && typeof opts.body === 'string' && !headers['Content-Type']) {
      headers['Content-Type'] = 'application/json';
    }
    const res = await fetch(url, { credentials: 'same-origin', ...opts, headers });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.message || data.error || 'Request failed');
    return data;
  }
  function renderStoryCardOrText(m) {
    const raw = String(m.messageText || '');
    if (raw.startsWith('[[STORY_CARD]]')) {
      try {
        const s = JSON.parse(raw.slice('[[STORY_CARD]]'.length));
        return `
          <div style="background:#FFFBF7;border:1px solid #E7D5C4;border-radius:10px;padding:11px 12px;margin-top:4px;min-width:240px;">
            <div style="display:flex;align-items:center;justify-content:space-between;gap:6px;flex-wrap:wrap;border-bottom:1px solid #EFE5DA;padding-bottom:6px;margin-bottom:8px;">
              <span style="font-size:0.68rem;font-weight:800;letter-spacing:.05em;text-transform:uppercase;color:#8B1A1A;">&#127916; Story Package</span>
              ${s.formatStage ? `<span style="font-size:0.68rem;font-weight:700;padding:2px 7px;border-radius:999px;background:#FEF2F2;color:#8B1A1A;border:1px solid #FECACA;">${esc(s.formatStage)}</span>` : ''}
            </div>
            <div style="font-size:1rem;font-weight:800;color:#111827;margin-bottom:4px;">${esc(s.title || 'Untitled Story')}</div>
            <div style="display:flex;gap:5px;flex-wrap:wrap;margin-bottom:8px;">
              ${s.genre ? `<span style="font-size:0.7rem;padding:2px 7px;border-radius:999px;background:#EFF6FF;color:#1D4ED8;font-weight:600;">${esc(s.genre)}</span>` : ''}
              ${s.language ? `<span style="font-size:0.7rem;padding:2px 7px;border-radius:999px;background:#ECFDF5;color:#065F46;font-weight:600;">${esc(s.language)}</span>` : ''}
              ${s.targetAudience ? `<span style="font-size:0.7rem;padding:2px 7px;border-radius:999px;background:#F3F4F6;color:#374151;font-weight:600;">${esc(s.targetAudience)}</span>` : ''}
            </div>
            <div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;margin-bottom:8px;font-size:0.76rem;">
              <div style="background:#fff;border:1px solid #EFE5DA;border-radius:7px;padding:6px 8px;">
                <div style="font-size:0.64rem;color:#6B7280;text-transform:uppercase;font-weight:700;">Total Budget</div>
                <div style="font-weight:800;color:#111827;">${s.budget ? inr(s.budget) : '—'}</div>
              </div>
              <div style="background:#fff;border:1px solid #EFE5DA;border-radius:7px;padding:6px 8px;">
                <div style="font-size:0.64rem;color:#6B7280;text-transform:uppercase;font-weight:700;">Funding Needed</div>
                <div style="font-weight:800;color:#8B1A1A;">${s.fundingNeeded ? inr(s.fundingNeeded) : '—'}</div>
              </div>
            </div>
            <div style="font-size:0.78rem;color:#111827;margin-bottom:5px;">
              <strong>&#9997; Writer:</strong> ${esc(s.writerName || '—')}
              ${s.writerCredits ? `<div style="font-size:0.73rem;color:#4B5563;margin-top:2px;">${esc(s.writerCredits)}</div>` : ''}
            </div>
            ${s.directorCast ? `<div style="font-size:0.76rem;color:#374151;margin-bottom:5px;"><strong>Director / Cast:</strong> ${esc(s.directorCast)}</div>` : ''}
            ${s.timeline ? `<div style="font-size:0.76rem;color:#374151;margin-bottom:6px;"><strong>Timeline:</strong> ${esc(s.timeline)}</div>` : ''}
            ${s.logline ? `<div style="font-size:0.79rem;color:#111827;font-style:italic;background:#fff;padding:6px 8px;border-left:3px solid #8B1A1A;border-radius:4px;margin-bottom:6px;">"${esc(s.logline)}"</div>` : ''}
            ${s.synopsis ? `<div style="font-size:0.77rem;color:#374151;white-space:pre-wrap;line-height:1.45;"><strong>Synopsis:</strong> ${esc(s.synopsis)}</div>` : ''}
          </div>`;
      } catch (_) {}
    }
    if (m.attachmentStorageKey && raw.startsWith('Sent a file:')) return '';
    return `<div style="white-space:pre-wrap;word-break:break-word;">${esc(raw)}</div>`;
  }

  function modal(html, maxWidth) {
    let bg = document.getElementById('adm-mph-deal-modal');
    if (!bg) {
      bg = document.createElement('div');
      bg.id = 'adm-mph-deal-modal';
      bg.style.cssText = 'position:fixed;inset:0;background:rgba(17,24,39,0.52);z-index:9995;display:flex;align-items:center;justify-content:center;padding:16px;';
      bg.addEventListener('click', (e) => { if (e.target === bg) bg.remove(); });
      document.body.appendChild(bg);
    }
    bg.innerHTML = `<div style="width:100%;max-width:${maxWidth || 760}px;max-height:92vh;overflow:hidden;display:flex;flex-direction:column;background:#fff;color:#111827;border-radius:16px;box-shadow:0 20px 50px rgba(0,0,0,0.22);">${html}</div>`;
  }

  async function renderAdminDealsPanel() {
    const root = document.getElementById('adm-main-ph-root');
    if (!root) return;
    const deals = await api('/api/admin/main-ph/deals').catch(() => []);
    const accepted = deals.filter(d => d.status !== 'REQUESTED' && d.status !== 'REJECTED');
    root.innerHTML = accepted.length ? accepted.map(d => `
      <div class="ph-card" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
        <div>
          <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
            <strong>${esc(d.investorName || 'Investor')}</strong>
            <span style="font-size:0.78rem;color:#6B7280;">· ${esc(d.investorCompanyName || d.investorFirmName || d.dealCode)}</span>
            <span class="ph-pill ph-pill-green">Chat Active</span>
          </div>
          <div style="font-size:0.8rem;color:#6B7280;margin-top:3px;">${esc(d.dealCode)} · ${inr(d.agreedInvestmentAmount || d.requestedAmount)}${d.projectTitle ? ' · ' + esc(d.projectTitle) : ''}</div>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <button type="button" class="ph-btn-outline" onclick="window.ADM_MPH_DEALS.openInvestorDossier(${d.id}, 'about')">About Investor</button>
          <button type="button" class="ph-btn" onclick="window.ADM_MPH_DEALS.openDeal(${d.id})">Open Chat</button>
        </div>
      </div>`).join('') : '<div class="ph-card" style="text-align:center;color:#6B7280;padding:32px;">No accepted investor chats yet. Accept a request from <strong>Pending Requests</strong> to open direct chat.</div>';
  }

  async function openDeal(dealId) {
    const d = await api('/api/admin/main-ph/deals/' + dealId);
    const inv = d.investorDossier || {};
    const messages = Array.isArray(d.messages) ? d.messages : [];
    const isPending = d.status === 'REQUESTED';
    const isRejected = d.status === 'REJECTED';
    const chatOpen = !isPending && !isRejected;

    const bubblesHtml = messages.length ? messages.map(m => {
      const mine = m.senderRole === 'ADMIN';
      const attachHtml = m.attachmentStorageKey ? `
        <a href="/api/main-ph/deals/${d.id}/messages/${m.id}/attachment" target="_blank" rel="noopener"
           style="display:flex;align-items:center;gap:8px;margin-top:${m.messageText && !m.messageText.startsWith('Sent a file:') ? '6px' : '2px'};padding:7px 10px;border-radius:8px;background:${mine ? 'rgba(255,255,255,0.75)' : '#F3F4F6'};border:1px solid rgba(0,0,0,0.08);text-decoration:none;color:#111827;font-size:0.8rem;">
          <span style="font-size:1rem;">&#128206;</span>
          <span style="flex:1;min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;font-weight:600;">${esc(m.attachmentName || 'Attachment')}</span>
          ${m.attachmentSize ? `<span style="font-size:0.7rem;color:#6B7280;">${fmtSize(m.attachmentSize)}</span>` : ''}
        </a>` : '';
      return `
        <div style="display:flex;justify-content:${mine ? 'flex-end' : 'flex-start'};">
          <div style="max-width:78%;padding:8px 12px;border-radius:${mine ? '12px 12px 2px 12px' : '12px 12px 12px 2px'};background:${mine ? '#DCF8C6' : '#FFFFFF'};box-shadow:0 1px 1px rgba(0,0,0,0.08);font-size:0.86rem;line-height:1.4;color:#111827;">
            <div style="font-size:0.68rem;font-weight:700;color:${mine ? '#075E54' : '#8B1A1A'};margin-bottom:2px;">${mine ? 'You (Main PH)' : esc(m.senderName || 'Investor')}</div>
            ${renderStoryCardOrText(m)}
            ${attachHtml}
            <div style="font-size:0.65rem;color:#667781;text-align:right;margin-top:4px;">${fmtTime(m.createdAt)}</div>
          </div>
        </div>`;
    }).join('') : `<div style="text-align:center;color:#667781;font-size:0.83rem;padding:24px;">No messages yet. Say hello or share a file below.</div>`;

    modal(`
      <div style="padding:12px 18px;background:#075E54;color:#FFFFFF;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;">
        <div style="display:flex;align-items:center;gap:10px;">
          <div style="width:36px;height:36px;border-radius:50%;background:rgba(255,255,255,0.2);display:flex;align-items:center;justify-content:center;font-weight:700;font-size:0.95rem;">${esc((inv.investorName || d.investorName || 'I').charAt(0).toUpperCase())}</div>
          <div>
            <div style="font-weight:700;font-size:0.96rem;line-height:1.2;">${esc(inv.investorName || d.investorName || 'Investor')}</div>
            <div style="font-size:0.74rem;opacity:0.9;">${esc(inv.companyName || inv.firmName || 'Independent Investor')} · ${esc(d.dealCode)}</div>
          </div>
        </div>
        <div style="display:flex;gap:6px;align-items:center;">
          ${chatOpen ? `<button type="button" onclick="window.ADM_MPH_DEALS.openSendStory(${d.id})" style="padding:5px 10px;border-radius:8px;border:none;background:#8B1A1A;color:#fff;cursor:pointer;font-size:0.78rem;font-weight:700;">Send Story</button>` : ''}
          <button type="button" onclick="window.ADM_MPH_DEALS.openInvestorDossier(${d.id}, 'about')" style="padding:5px 10px;border-radius:8px;border:1px solid rgba(255,255,255,0.45);background:rgba(255,255,255,0.12);color:#fff;cursor:pointer;font-size:0.78rem;font-weight:600;">About Investor</button>
          <button type="button" onclick="window.ADM_MPH_DEALS.openDeal(${d.id})" style="padding:5px 9px;border-radius:8px;border:1px solid rgba(255,255,255,0.45);background:rgba(255,255,255,0.12);color:#fff;cursor:pointer;font-size:0.78rem;" title="Refresh chat">&#8635;</button>
          <button type="button" onclick="document.getElementById('adm-mph-deal-modal').remove()" style="padding:5px 10px;border-radius:8px;border:none;background:rgba(255,255,255,0.22);color:#fff;cursor:pointer;font-size:0.78rem;font-weight:600;">Close</button>
        </div>
      </div>

      ${isPending ? `
        <div style="padding:18px;background:#FFFBEB;border-bottom:1px solid #FDE68A;">
          <div style="font-weight:700;color:#92400E;margin-bottom:4px;">Pending Review — Chat unlocks after you accept</div>
          <div style="font-size:0.83rem;color:#374151;margin-bottom:10px;">
            Amount: <strong>${inr(d.requestedAmount)}</strong>${d.reqMovieType ? ' · Type: ' + esc(d.reqMovieType) : ''}${d.reqLanguage ? ' · Language: ' + esc(d.reqLanguage) : ''}
            ${d.investorMessage ? `<div style="margin-top:6px;background:#fff;padding:8px 10px;border-radius:8px;border:1px solid #FDE68A;">${esc(d.investorMessage)}</div>` : ''}
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="button" onclick="window.ADM_MPH_DEALS.approve(${d.id}, true)" style="padding:8px 16px;border-radius:8px;border:none;background:#075E54;color:#fff;font-weight:700;cursor:pointer;">Accept &amp; Open Chat</button>
            <button type="button" onclick="window.ADM_MPH_DEALS.decline(${d.id})" style="padding:8px 16px;border-radius:8px;border:1px solid #FECACA;background:#FEF2F2;color:#991B1B;font-weight:600;cursor:pointer;">Decline</button>
          </div>
        </div>
      ` : isRejected ? `
        <div style="padding:18px;background:#FEF2F2;color:#991B1B;font-size:0.85rem;">This request was declined.${d.adminNote ? ' Note: ' + esc(d.adminNote) : ''}</div>
      ` : ''}

      <div id="adm-wa-messages" style="flex:1;min-height:280px;max-height:54vh;overflow-y:auto;padding:16px;background:#EFEAE2;display:flex;flex-direction:column;gap:8px;">
        ${bubblesHtml}
      </div>

      ${chatOpen ? `
        <form id="adm-wa-form" style="padding:10px 12px;background:#F0F2F5;border-top:1px solid #D1D5DB;display:flex;flex-direction:column;gap:6px;">
          <div id="adm-wa-file-chip" style="display:none;align-items:center;gap:8px;background:#fff;padding:5px 10px;border-radius:8px;border:1px solid #D1D5DB;font-size:0.78rem;width:fit-content;">
            <span>&#128206;</span><span id="adm-wa-file-name" style="font-weight:600;"></span>
            <button type="button" id="adm-wa-file-clear" style="border:none;background:none;cursor:pointer;color:#991B1B;font-weight:700;">&times;</button>
          </div>
          <div style="display:flex;gap:8px;align-items:center;">
            <label title="Attach file (PDF, image, DOC, XLS, PPT, ZIP)" style="cursor:pointer;padding:8px 11px;border-radius:50%;background:#fff;border:1px solid #D1D5DB;font-size:1rem;line-height:1;">
              &#128206;<input type="file" id="adm-wa-file" name="file" accept=".pdf,.jpg,.jpeg,.png,.webp,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.txt,.csv,.zip" style="display:none;">
            </label>
            <input name="messageText" id="adm-wa-input" placeholder="Type a message..." autocomplete="off"
                   style="flex:1;padding:10px 14px;border-radius:20px;border:1px solid #D1D5DB;background:#fff;font-size:0.88rem;outline:none;">
            <button type="submit" style="padding:9px 18px;border-radius:20px;border:none;background:#075E54;color:#fff;font-weight:700;cursor:pointer;">Send</button>
          </div>
        </form>
      ` : ''}
    `, 720);

    const box = document.getElementById('adm-wa-messages');
    if (box) box.scrollTop = box.scrollHeight;

    const fileInput = document.getElementById('adm-wa-file');
    const chip = document.getElementById('adm-wa-file-chip');
    const chipName = document.getElementById('adm-wa-file-name');
    fileInput?.addEventListener('change', () => {
      const f = fileInput.files?.[0];
      if (f) { chipName.textContent = `${f.name} (${fmtSize(f.size)})`; chip.style.display = 'inline-flex'; }
      else { chip.style.display = 'none'; }
    });
    document.getElementById('adm-wa-file-clear')?.addEventListener('click', () => {
      if (fileInput) fileInput.value = '';
      if (chip) chip.style.display = 'none';
    });

    document.getElementById('adm-wa-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const text = document.getElementById('adm-wa-input')?.value?.trim() || '';
      const f = fileInput?.files?.[0];
      if (!text && !f) return;
      const fd = new FormData();
      if (text) fd.append('messageText', text);
      if (f) fd.append('file', f);
      try {
        await api(`/api/admin/main-ph/deals/${d.id}/messages/upload`, { method: 'POST', body: fd });
        openDeal(d.id);
      } catch (err) {
        alert(err.message);
      }
    });
  }

  async function openInvestorDossier(dealId, tab) {
    const activeTab = tab || 'about';
    const d = await api('/api/admin/main-ph/deals/' + dealId);
    const inv = d.investorDossier || {};
    const prev = Array.isArray(inv.previousDeals) ? inv.previousDeals : [];
    const fmtDate = (v) => {
      if (!v) return '—';
      try { return new Date(v).toLocaleDateString('en-IN', { dateStyle: 'medium' }); } catch (_) { return String(v); }
    };
    const row = (label, val) => `
      <div style="padding:8px 10px;border:1px solid #EFE5DA;border-radius:8px;background:#FAF7F4;">
        <div style="font-size:0.7rem;text-transform:uppercase;letter-spacing:.04em;color:#6B7280;font-weight:700;">${esc(label)}</div>
        <div style="font-size:0.86rem;color:#111827;font-weight:600;margin-top:2px;word-break:break-word;">${esc(val || '—')}</div>
      </div>`;
    const tabBtn = (id, label) => `
      <button type="button" onclick="window.ADM_MPH_DEALS.openInvestorDossier(${d.id}, '${id}')"
        style="padding:6px 12px;border-radius:8px;font-size:0.8rem;font-weight:600;cursor:pointer;border:1px solid ${activeTab === id ? '#8B1A1A' : '#D1D5DB'};background:${activeTab === id ? '#8B1A1A' : '#fff'};color:${activeTab === id ? '#fff' : '#374151'};">${label}</button>`;

    let bodyHtml = '';
    if (activeTab === 'about') {
      bodyHtml = `
        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(190px,1fr));gap:8px;margin-bottom:10px;">
          ${row('Investor Name', inv.investorName || inv.fullName || d.investorName)}
          ${row('Email', inv.email || d.investorEmail)}
          ${row('Mobile / Phone', inv.phone || d.investorPhone)}
          ${row('Primary City', inv.city)}
          ${row('Investor Type', inv.investorType || 'Institutional / Angel')}
          ${row('Investment Model', inv.investmentModel)}
          ${row('Ticket Size Range', (Number(inv.minTicketSize || 0) > 0 || Number(inv.maxTicketSize || 0) > 0) ? `${inr(inv.minTicketSize)} – ${inr(inv.maxTicketSize)}` : 'Not specified')}
          ${row('Preferred Genres', inv.preferredGenres)}
          ${row('Website', inv.websiteUrl)}
          ${row('Member Since', fmtDate(inv.memberSince))}
        </div>
        <div style="padding:10px 12px;border:1px solid #EFE5DA;border-radius:10px;background:#fff;">
          <div style="font-size:0.72rem;text-transform:uppercase;color:#6B7280;font-weight:700;margin-bottom:4px;">Investment Thesis / Bio</div>
          <div style="font-size:0.85rem;color:#374151;line-height:1.5;">${esc(inv.bio || 'No bio provided yet.')}</div>
        </div>`;
    } else if (activeTab === 'company') {
      bodyHtml = `
        <div style="display:flex;gap:8px;align-items:center;margin-bottom:10px;flex-wrap:wrap;">
          <span style="padding:4px 10px;border-radius:999px;font-size:0.76rem;font-weight:700;background:${inv.kycStatus === 'APPROVED' ? '#ECFDF5' : '#FFFBEB'};color:${inv.kycStatus === 'APPROVED' ? '#065F46' : '#92400E'};border:1px solid ${inv.kycStatus === 'APPROVED' ? '#A7F3D0' : '#FDE68A'};">
            KYB Status: ${esc(inv.kycStatus || 'PENDING_REVIEW')}
          </span>
          ${inv.kycReviewedBy ? `<span style="font-size:0.76rem;color:#6B7280;">Reviewed by: ${esc(inv.kycReviewedBy)}</span>` : ''}
        </div>
        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:8px;margin-bottom:10px;">
          ${row('Legal Company Name', inv.companyName)}
          ${row('Firm / Syndicate Name', inv.firmName)}
          ${row('Company Reg No. (CIN / LLPIN)', inv.companyRegNumber)}
          ${row('Company PAN', inv.companyPan)}
          ${row('Company GST Number', inv.companyGstNumber)}
          ${row('PAN / CIN on File', inv.panOrCin)}
          ${row('Registered Bank', inv.registeredBankName)}
          ${row('Bank Account (Last 4)', inv.registeredBankAccountLast4 ? 'XXXX-' + inv.registeredBankAccountLast4 : '')}
          ${row('Bank IFSC', inv.registeredBankIfsc)}
        </div>
        ${inv.kycRemarks ? `<div style="padding:8px 10px;border-radius:8px;background:#F3F4F6;font-size:0.8rem;color:#374151;"><strong>Admin KYB Remarks:</strong> ${esc(inv.kycRemarks)}</div>` : ''}`;
    } else if (activeTab === 'history') {
      bodyHtml = `
        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(130px,1fr));gap:8px;margin-bottom:12px;">
          ${row('Total Requests', String(inv.totalDeals || 0))}
          ${row('Active / Accepted', String(inv.activeDeals || 0))}
          ${row('Closed', String(inv.closedDeals || 0))}
        </div>
        <div style="font-size:0.8rem;font-weight:700;margin-bottom:6px;">Previous Requests (${prev.length})</div>
        ${prev.length ? prev.map(p => `
          <div style="border:1px solid #E5E7EB;border-radius:10px;padding:10px 12px;margin-bottom:8px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;">
            <div>
              <strong>${esc(p.dealCode)}</strong> · <span style="font-size:0.78rem;color:#4B5563;">${esc(p.projectTitle || p.reqMovieType || 'Requirement Request')}</span>
              <span style="margin-left:6px;font-size:0.72rem;padding:2px 8px;border-radius:999px;background:#FFFBEB;color:#92400E;border:1px solid #FDE68A;">${esc(p.status)}</span>
              <div style="font-size:0.78rem;color:#6B7280;margin-top:2px;">${inr(p.agreedInvestmentAmount || p.requestedAmount)} · ${fmtDate(p.createdAt)}</div>
            </div>
            <button type="button" onclick="window.ADM_MPH_DEALS.openDeal(${p.id})" style="padding:5px 10px;border:1px solid #D1D5DB;border-radius:7px;background:#fff;cursor:pointer;font-size:0.78rem;font-weight:600;">Open Chat</button>
          </div>`).join('') : '<div style="padding:18px;text-align:center;color:#6B7280;border:1px dashed #D1D5DB;border-radius:10px;font-size:0.84rem;">This is the investor’s first request with the Main Production House.</div>'}`;
    } else {
      bodyHtml = `
        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(180px,1fr));gap:8px;margin-bottom:10px;">
          ${row('Request Code', d.dealCode)}
          ${row('Type', (d.flowType || '').replace(/_/g, ' '))}
          ${row('Investment Amount', inr(d.agreedInvestmentAmount || d.requestedAmount))}
          ${row('Movie / Genre', d.projectTitle || d.reqMovieType)}
          ${row('Language', d.reqLanguage)}
          ${row('Target Budget Range', (Number(d.reqBudgetMin || 0) > 0 || Number(d.reqBudgetMax || 0) > 0) ? `${inr(d.reqBudgetMin)} – ${inr(d.reqBudgetMax)}` : '—')}
          ${row('Timeline', d.reqTimeline)}
          ${row('Expected Return', d.reqProfitExpectation)}
        </div>
        <div style="padding:10px 12px;border:1px solid #EFE5DA;border-radius:10px;background:#FAF7F4;">
          <div style="font-size:0.72rem;text-transform:uppercase;color:#6B7280;font-weight:700;margin-bottom:4px;">Message</div>
          <div style="font-size:0.85rem;color:#111827;">${esc(d.investorMessage || 'No message attached.')}</div>
        </div>`;
    }

    modal(`
      <div style="padding:16px 22px;border-bottom:1px solid #E5E7EB;display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
        <div>
          <h3 style="margin:0;">Investor Dossier — ${esc(inv.investorName || d.investorName || 'Investor')}</h3>
          <div style="font-size:0.78rem;color:#6B7280;">${esc(inv.companyName || inv.firmName || 'Independent Investor')} · ${esc(d.dealCode)}</div>
        </div>
        <div style="display:flex;gap:6px;flex-wrap:wrap;">
          ${d.status === 'REQUESTED'
            ? `<button type="button" onclick="window.ADM_MPH_DEALS.approve(${d.id}, true)" style="padding:6px 12px;border:none;border-radius:7px;background:#075E54;color:#fff;cursor:pointer;font-weight:700;font-size:0.8rem;">Accept &amp; Chat</button>`
            : `<button type="button" onclick="window.ADM_MPH_DEALS.openSendStory(${d.id})" style="padding:6px 12px;border:none;border-radius:7px;background:#8B1A1A;color:#fff;cursor:pointer;font-weight:700;font-size:0.8rem;">Send Story</button>
               <button type="button" onclick="window.ADM_MPH_DEALS.openDeal(${d.id})" style="padding:6px 12px;border:none;border-radius:7px;background:#075E54;color:#fff;cursor:pointer;font-weight:700;font-size:0.8rem;">Open Chat</button>`}
          <button type="button" onclick="document.getElementById('adm-mph-deal-modal').remove()" style="padding:5px 11px;border:1px solid #D1D5DB;border-radius:7px;background:#fff;cursor:pointer;">Close</button>
        </div>
      </div>
      <div style="padding:16px 22px;overflow-y:auto;">
        <div style="display:flex;gap:6px;flex-wrap:wrap;margin-bottom:12px;">
          ${tabBtn('about', 'About Investor')}
          ${tabBtn('company', 'Company & KYB')}
          ${tabBtn('history', `Previous Requests (${prev.length})`)}
          ${tabBtn('request', 'This Request')}
        </div>
        ${bodyHtml}
      </div>
    `, 780);
  }

  async function openSendStory(dealId) {
    const [d, pitches, projects] = await Promise.all([
      api('/api/admin/main-ph/deals/' + dealId),
      api('/api/production-house/story-pitches').catch(() => []),
      api('/api/production-house/projects').catch(() => [])
    ]);
    const pitchList = Array.isArray(pitches) ? pitches : [];
    const projList = Array.isArray(projects) ? projects : [];
    const inp = 'width:100%;padding:8px 10px;border:1px solid #D1D5DB;border-radius:8px;font-size:0.84rem;';
    const lbl = 'display:block;font-size:0.74rem;font-weight:700;color:#374151;margin-bottom:4px;';

    modal(`
      <div style="padding:14px 20px;background:#8B1A1A;color:#fff;display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
        <div>
          <h3 style="margin:0;font-size:1rem;">&#127916; Send Story Package to ${esc(d.investorName || 'Investor')}</h3>
          <div style="font-size:0.75rem;opacity:0.9;">Share complete story, writer, budget, timeline &amp; pitch deck right in chat (${esc(d.dealCode)}).</div>
        </div>
        <div style="display:flex;gap:6px;">
          <button type="button" onclick="window.ADM_MPH_DEALS.openDeal(${d.id})" style="padding:5px 10px;border-radius:7px;border:1px solid rgba(255,255,255,0.45);background:rgba(255,255,255,0.12);color:#fff;cursor:pointer;font-size:0.78rem;">Back to Chat</button>
          <button type="button" onclick="document.getElementById('adm-mph-deal-modal').remove()" style="padding:5px 10px;border-radius:7px;border:none;background:rgba(255,255,255,0.22);color:#fff;cursor:pointer;font-size:0.78rem;">Close</button>
        </div>
      </div>
      <form id="adm-send-story-form" style="padding:16px 20px;overflow-y:auto;display:grid;gap:10px;">
        ${(pitchList.length || projList.length) ? `
          <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:10px;background:#FAF7F4;border:1px solid #EFE5DA;border-radius:10px;padding:10px;">
            ${pitchList.length ? `
              <div>
                <label style="${lbl}">Quick-fill from Story Pitch</label>
                <select id="adm-ss-pitch-pick" style="${inp}">
                  <option value="">-- Select Story Pitch --</option>
                  ${pitchList.map((p, i) => `<option value="${i}">${esc(p.workingTitle)} (${esc(p.writerName || 'Writer')})</option>`).join('')}
                </select>
              </div>` : ''}
            ${projList.length ? `
              <div>
                <label style="${lbl}">Quick-fill from My Movie Project</label>
                <select id="adm-ss-proj-pick" style="${inp}">
                  <option value="">-- Select Project --</option>
                  ${projList.map((p, i) => `<option value="${i}">${esc(p.projectTitle || p.title || 'Project #' + p.id)}</option>`).join('')}
                </select>
              </div>` : ''}
          </div>` : ''}
        <div style="display:grid;grid-template-columns:2fr 1fr;gap:10px;">
          <div><label style="${lbl}">Story / Working Title *</label><input name="title" id="ss-title" required placeholder="e.g. The Last Monsoon" style="${inp}"></div>
          <div><label style="${lbl}">Format &amp; Stage</label><input name="formatStage" id="ss-stage" placeholder="Feature Film · Pre-Production" style="${inp}"></div>
        </div>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
          <div><label style="${lbl}">Writer Name *</label><input name="writerName" id="ss-writer" required placeholder="Full name of story writer" style="${inp}"></div>
          <div><label style="${lbl}">Writer Credits / Bio</label><input name="writerCredits" id="ss-writer-credits" placeholder="Awards, previous films, experience..." style="${inp}"></div>
        </div>
        <div style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:10px;">
          <div><label style="${lbl}">Genre *</label><input name="genre" id="ss-genre" required placeholder="Action, Drama, Thriller" style="${inp}"></div>
          <div><label style="${lbl}">Language *</label><input name="language" id="ss-lang" required placeholder="Kannada, Hindi, Tamil" style="${inp}"></div>
          <div><label style="${lbl}">Target Audience / Platform</label><input name="targetAudience" id="ss-audience" placeholder="Theatrical / OTT / Pan-India" style="${inp}"></div>
        </div>
        <div style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:10px;">
          <div><label style="${lbl}">Total Estimated Budget (INR) *</label><input name="budget" id="ss-budget" type="number" step="0.01" required placeholder="e.g. 50000000" style="${inp}"></div>
          <div><label style="${lbl}">Funding Needed (INR)</label><input name="fundingNeeded" id="ss-needed" type="number" step="0.01" placeholder="e.g. 15000000" style="${inp}"></div>
          <div><label style="${lbl}">Production Timeline</label><input name="timeline" id="ss-timeline" placeholder="e.g. 12 months shoot + release" style="${inp}"></div>
        </div>
        <div><label style="${lbl}">Director / Key Cast Attached (Optional)</label><input name="directorCast" id="ss-cast" placeholder="e.g. Director name, Lead actor / casting status" style="${inp}"></div>
        <div><label style="${lbl}">Logline (1–2 lines) *</label><input name="logline" id="ss-logline" required placeholder="Compelling one-sentence hook..." style="${inp}"></div>
        <div><label style="${lbl}">Full Synopsis / Storyline *</label><textarea name="synopsis" id="ss-synopsis" rows="4" maxlength="1600" required placeholder="Complete story overview, key acts, commercial appeal, and production plan..." style="${inp}"></textarea></div>
        <div>
          <label style="${lbl}">Attach Pitch Deck / Script / Budget PDF (Optional)</label>
          <input type="file" name="file" id="ss-file" accept=".pdf,.jpg,.jpeg,.png,.webp,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.txt,.csv,.zip" style="font-size:0.82rem;">
        </div>
        <div style="display:flex;justify-content:flex-end;gap:8px;padding-top:6px;">
          <button type="button" onclick="window.ADM_MPH_DEALS.openDeal(${d.id})" style="padding:8px 14px;border:1px solid #D1D5DB;border-radius:8px;background:#fff;cursor:pointer;font-weight:600;">Cancel</button>
          <button type="submit" style="padding:8px 18px;border:none;border-radius:8px;background:#8B1A1A;color:#fff;cursor:pointer;font-weight:700;">Send Story to Investor</button>
        </div>
      </form>
    `, 780);

    document.getElementById('adm-ss-pitch-pick')?.addEventListener('change', (e) => {
      const p = pitchList[Number(e.target.value)];
      if (!p) return;
      document.getElementById('ss-title').value = p.workingTitle || '';
      document.getElementById('ss-writer').value = p.writerName || '';
      document.getElementById('ss-genre').value = p.genre || '';
      document.getElementById('ss-lang').value = p.language || '';
      document.getElementById('ss-logline').value = p.logline || '';
      document.getElementById('ss-synopsis').value = p.synopsis || '';
    });
    document.getElementById('adm-ss-proj-pick')?.addEventListener('change', (e) => {
      const p = projList[Number(e.target.value)];
      if (!p) return;
      document.getElementById('ss-title').value = p.projectTitle || p.title || '';
      document.getElementById('ss-genre').value = p.genre || '';
      document.getElementById('ss-lang').value = p.projectLanguage || p.language || '';
      document.getElementById('ss-stage').value = p.productionStage || '';
      document.getElementById('ss-budget').value = p.totalEstimatedBudget || '';
      document.getElementById('ss-needed').value = p.fundingGoal || '';
      document.getElementById('ss-synopsis').value = p.description || p.storyline || '';
    });

    document.getElementById('adm-send-story-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const formDataObj = Object.fromEntries(new FormData(e.target));
      const payload = {
        title: String(formDataObj.title || '').trim(),
        writerName: String(formDataObj.writerName || '').trim(),
        writerCredits: String(formDataObj.writerCredits || '').trim(),
        genre: String(formDataObj.genre || '').trim(),
        language: String(formDataObj.language || '').trim(),
        formatStage: String(formDataObj.formatStage || '').trim(),
        budget: formDataObj.budget ? Number(formDataObj.budget) : null,
        fundingNeeded: formDataObj.fundingNeeded ? Number(formDataObj.fundingNeeded) : null,
        timeline: String(formDataObj.timeline || '').trim(),
        targetAudience: String(formDataObj.targetAudience || '').trim(),
        directorCast: String(formDataObj.directorCast || '').trim(),
        logline: String(formDataObj.logline || '').trim(),
        synopsis: String(formDataObj.synopsis || '').trim()
      };
      const fd = new FormData();
      fd.append('messageText', '[[STORY_CARD]]' + JSON.stringify(payload));
      const f = document.getElementById('ss-file')?.files?.[0];
      if (f) fd.append('file', f);
      try {
        await api(`/api/admin/main-ph/deals/${d.id}/messages/upload`, { method: 'POST', body: fd });
        if (window.EW?.toast) window.EW.toast('Story package sent to investor!');
        openDeal(d.id);
      } catch (err) {
        alert(err.message);
      }
    });
  }

  window.ADM_MPH_DEALS = {
    renderAdminDealsPanel,
    openDeal,
    openInvestorDossier,
    openSendStory,
    async approve(dealId, openChatAfter) {
      try {
        await api(`/api/admin/main-ph/deals/${dealId}/approve`, { method: 'POST', body: JSON.stringify({ note: 'Accepted — direct chat opened' }) });
        if (window.PH_NEW?.setInvTab) {
          window.PH_NEW.setInvTab('chats');
        } else {
          renderAdminDealsPanel();
        }
        if (openChatAfter) openDeal(dealId);
      } catch (err) { alert(err.message); }
    },
    async decline(dealId) {
      const note = prompt('Optional reason for declining:') || '';
      try {
        await api(`/api/admin/main-ph/deals/${dealId}/decline`, { method: 'POST', body: JSON.stringify({ note }) });
        document.getElementById('adm-mph-deal-modal')?.remove();
        if (window.PH_NEW?.setInvTab) window.PH_NEW.setInvTab('incoming');
        else renderAdminDealsPanel();
      } catch (err) { alert(err.message); }
    }
  };
})();
