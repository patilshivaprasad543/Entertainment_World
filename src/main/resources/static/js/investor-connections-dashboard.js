(function () {
  'use strict';

  const st = {
    section: 'overview',
    dealsTab: 'list',
    profile: null,
    movies: [],
    deals: [],
    stories: []
  };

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
  function toast(msg, isErr) {
    const el = document.getElementById('inv-toast');
    if (!el) return;
    el.textContent = msg;
    el.className = 'inv-toast' + (isErr ? ' err' : '');
    el.hidden = false;
    setTimeout(() => { el.hidden = true; }, 3400);
  }
  async function api(url, opts) {
    const headers = { ...(opts?.headers || {}) };
    if (opts?.body && typeof opts.body === 'string' && !headers['Content-Type']) {
      headers['Content-Type'] = 'application/json';
    }
    const res = await fetch(url, { credentials: 'same-origin', ...opts, headers });
    if (res.status === 401) {
      window.location.href = '/investor-login.html';
      throw new Error('Please sign in as Investor');
    }
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.message || data.error || 'Request failed');
    return data;
  }
  function openModal(html) {
    const bg = document.getElementById('inv-modal-bg');
    const body = document.getElementById('inv-modal-body');
    if (body) body.innerHTML = html;
    if (bg) bg.classList.add('open');
  }
  function closeModal() {
    document.getElementById('inv-modal-bg')?.classList.remove('open');
  }
  function isKycApproved() {
    const p = st.profile;
    return Boolean(p && (String(p.kycStatus || '').toUpperCase() === 'APPROVED' || p.verified || p.isVerified));
  }

  document.getElementById('inv-modal-bg')?.addEventListener('click', (e) => {
    if (e.target.id === 'inv-modal-bg') closeModal();
  });
  document.getElementById('inv-logout-btn')?.addEventListener('click', async () => {
    await fetch('/api/auth/logout', { method: 'POST', credentials: 'same-origin' }).catch(() => {});
    window.location.href = '/investor-login.html';
  });
  document.querySelectorAll('.inv-nav-btn[data-sec]').forEach(btn => {
    btn.addEventListener('click', () => go(btn.dataset.sec));
  });

  async function loadBase() {
    const [profile, movies, deals] = await Promise.all([
      api('/api/investor/profile').catch(() => null),
      api('/api/investor/main-ph/movies').catch(() => []),
      api('/api/investor/main-ph/deals').catch(() => [])
    ]);
    st.profile = profile;
    st.movies = Array.isArray(movies) ? movies : [];
    st.deals = Array.isArray(deals) ? deals : [];

    const nameEl = document.getElementById('inv-hdr-name');
    if (nameEl && profile) nameEl.textContent = profile.investorName || profile.fullName || 'Investor';

    const kycEl = document.getElementById('inv-hdr-kyc');
    if (kycEl) {
      kycEl.style.display = 'inline-flex';
      if (isKycApproved()) {
        kycEl.className = 'inv-pill pill-green';
        kycEl.textContent = 'KYB Approved';
      } else {
        kycEl.className = 'inv-pill pill-amber';
        kycEl.textContent = 'KYB Pending';
      }
    }
    const bMovies = document.getElementById('inv-badge-movies');
    if (bMovies) bMovies.textContent = String(st.movies.length);
    const bDeals = document.getElementById('inv-badge-deals');
    if (bDeals) bDeals.textContent = String(st.deals.length);

    // Load received story packages across deals
    const details = await Promise.all(
      st.deals.map(d => api('/api/investor/main-ph/deals/' + d.id).catch(() => null))
    );
    const extracted = [];
    details.filter(Boolean).forEach(d => {
      (Array.isArray(d.messages) ? d.messages : []).forEach(m => {
        const raw = String(m.messageText || '');
        if (!raw.startsWith('[[STORY_CARD]]')) return;
        try {
          const story = JSON.parse(raw.slice('[[STORY_CARD]]'.length));
          extracted.push({ dealId: d.id, dealCode: d.dealCode, message: m, story });
        } catch (_) {}
      });
    });
    extracted.sort((a, b) => new Date(b.message.createdAt || 0) - new Date(a.message.createdAt || 0));
    st.stories = extracted;
    const bStories = document.getElementById('inv-badge-stories');
    if (bStories) bStories.textContent = String(st.stories.length);
  }

  async function go(sec) {
    if (sec === 'requirement') {
      st.dealsTab = 'submit';
      sec = 'deals';
    } else if (sec === 'deals' && st.section !== 'deals') {
      st.dealsTab = 'list';
    }
    st.section = sec;
    document.querySelectorAll('.inv-nav-btn[data-sec]').forEach(b => b.classList.toggle('active', b.dataset.sec === sec));
    document.getElementById('inv-sidebar')?.classList.remove('open');
    const root = document.getElementById('inv-root');
    if (!root) return;
    root.innerHTML = '<div class="inv-card">Loading...</div>';
    try {
      await loadBase();
      if (sec === 'overview') renderOverview(root);
      else if (sec === 'open-movies') renderOpenMovies(root);
      else if (sec === 'deals') renderDeals(root);
      else if (sec === 'stories') renderStories(root);
      else if (sec === 'profile') renderProfile(root);
    } catch (err) {
      root.innerHTML = `<div class="inv-card" style="color:#991B1B;">${esc(err.message)}</div>`;
    }
  }

  function renderOverview(root) {
    const pendingCount = st.deals.filter(d => d.status === 'REQUESTED').length;
    const chatOpenCount = st.deals.filter(d => d.status !== 'REQUESTED' && d.status !== 'REJECTED').length;
    const declinedCount = st.deals.filter(d => d.status === 'REJECTED').length;

    root.innerHTML = `
      <div class="inv-card inv-hero" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:14px;">
        <div>
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:4px;">
            <span class="inv-pill pill-owner">&#9733; Official Main Studio Only</span>
            <span class="inv-pill ${isKycApproved() ? 'pill-green' : 'pill-amber'}">${isKycApproved() ? 'KYB Approved' : 'KYB Approval Pending'}</span>
          </div>
          <h2 style="margin:4px 0 4px;">Welcome${st.profile?.investorName ? ', ' + esc(st.profile.investorName) : ''}</h2>
          <p style="margin:0;color:var(--ink-2);font-size:0.85rem;">Send your investment request to <strong>Entertainment World Main Production House</strong>. Once accepted, chat directly and share files right inside the workspace.</p>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <button type="button" class="inv-btn" onclick="window.INV.go('requirement')">Submit Requirement</button>
          <button type="button" class="inv-btn-outline" onclick="window.INV.go('open-movies')">Open Movies</button>
        </div>
      </div>

      <div class="inv-kpi-grid">
        <div class="inv-card" style="margin:0;cursor:pointer;" onclick="window.INV.go('deals')">
          <div style="font-size:0.78rem;color:var(--muted);font-weight:600;">Total Requests</div>
          <div style="font-size:1.7rem;font-weight:700;margin-top:6px;">${st.deals.length}</div>
        </div>
        <div class="inv-card" style="margin:0;cursor:pointer;" onclick="window.INV.go('deals')">
          <div style="font-size:0.78rem;color:var(--muted);font-weight:600;">Pending Review</div>
          <div style="font-size:1.7rem;font-weight:700;margin-top:6px;color:#92400E;">${pendingCount}</div>
        </div>
        <div class="inv-card" style="margin:0;cursor:pointer;" onclick="window.INV.go('deals')">
          <div style="font-size:0.78rem;color:var(--muted);font-weight:600;">Accepted &amp; Open Chats</div>
          <div style="font-size:1.7rem;font-weight:700;margin-top:6px;color:#075E54;">${chatOpenCount}</div>
        </div>
        <div class="inv-card" style="margin:0;cursor:pointer;" onclick="window.INV.go('deals')">
          <div style="font-size:0.78rem;color:var(--muted);font-weight:600;">Declined</div>
          <div style="font-size:1.7rem;font-weight:700;margin-top:6px;color:#991B1B;">${declinedCount}</div>
        </div>
      </div>

      <div class="inv-notice">
        <strong>How it works:</strong> Submit a request → Main Production House reviews your company &amp; KYB details → Once accepted, a direct WhatsApp-style chat opens where both sides can send messages and share files. All legal agreements and funding happen offline outside the platform.
      </div>
    `;
  }

  function renderOpenMovies(root) {
    root.innerHTML = `
      <div class="inv-card">
        <h2 style="margin:0 0 4px;">Open Movies — Entertainment World Main Production House</h2>
        <p style="margin:0;color:var(--muted);font-size:0.84rem;">Select an official movie project open for investment and send a request to start chatting directly.</p>
      </div>
      ${st.movies.length ? `<div class="inv-grid">${st.movies.map(m => `
        <div class="inv-card" style="margin:0;display:flex;flex-direction:column;gap:8px;border:1.5px solid #FECACA;">
          <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;">
            <div>
              <strong style="font-size:1.02rem;">${esc(m.projectTitle)}</strong>
              <div style="font-size:0.79rem;color:var(--muted);">${esc(m.genre || '')} · ${esc(m.language || '')} · ${esc(m.stage || '')}</div>
            </div>
            <span class="inv-pill pill-owner">&#9733; Main PH</span>
          </div>
          <div style="font-size:0.84rem;color:var(--ink-2);">
            Budget: <strong>${inr(m.totalEstimatedBudget)}</strong><br>
            Remaining Needed: <strong style="color:var(--crimson);">${inr(m.remainingNeeded)}</strong>
          </div>
          <button type="button" class="inv-btn" onclick="window.INV.openPostedMovieModal(${m.id}, '${esc(m.projectTitle)}', ${Number(m.remainingNeeded || 0)})">Send Request</button>
        </div>`).join('')}</div>`
      : `<div class="inv-card" style="text-align:center;color:var(--muted);padding:34px;">No movies are currently listed. Use <strong>Submit Requirement</strong> to send your criteria directly to the Main Production House.</div>`}
    `;
  }

  function renderRequirement(root) {
    root.innerHTML = `
      <div class="inv-card" style="max-width:720px;">
        <h2 style="margin:0 0 4px;">Send Investment Request to Main PH</h2>
        <p style="margin:0 0 14px;color:var(--muted);font-size:0.84rem;">Share your preferred movie criteria. Once the Main Production House checks your company profile and accepts, direct chat with file sharing opens immediately.</p>
        <form id="inv-req-form" style="display:grid;gap:12px;">
          <div><label class="inv-lbl">Investment Amount (INR) *</label><input class="inv-input" name="amount" type="number" step="0.01" required placeholder="e.g. 500000"></div>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px;">
            <div><label class="inv-lbl">Movie Type</label><input class="inv-input" name="movieType" placeholder="Feature Film, Web Series"></div>
            <div><label class="inv-lbl">Language</label><input class="inv-input" name="language" placeholder="Hindi, Kannada, Telugu, Tamil..."></div>
          </div>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px;">
            <div><label class="inv-lbl">Min Movie Budget (INR)</label><input class="inv-input" name="budgetMin" type="number"></div>
            <div><label class="inv-lbl">Max Movie Budget (INR)</label><input class="inv-input" name="budgetMax" type="number"></div>
          </div>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px;">
            <div><label class="inv-lbl">Preferred Timeline</label><input class="inv-input" name="timeline" placeholder="e.g. 12 months"></div>
            <div><label class="inv-lbl">Note / Expectation</label><input class="inv-input" name="profitExpectation" placeholder="e.g. Revenue share discussion"></div>
          </div>
          <div><label class="inv-lbl">Message to Main Production House</label><textarea class="inv-textarea" rows="3" name="message" placeholder="Introduce your company and investment goals..."></textarea></div>
          <div><button type="submit" class="inv-btn">Send Request to Main PH</button></div>
        </form>
      </div>
    `;
    document.getElementById('inv-req-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      try {
        await api('/api/investor/main-ph/deals/requirement', { method: 'POST', body: JSON.stringify(Object.fromEntries(new FormData(e.target))) });
        toast('Request sent to Entertainment World Main Production House!');
        go('deals');
      } catch (err) { toast(err.message, true); }
    });
  }

  function renderDeals(root) {
    const isSubmit = st.dealsTab === 'submit';
    root.innerHTML = `
      <div class="inv-card" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
        <div>
          <h2 style="margin:0 0 4px;">My Requests &amp; Direct Chats</h2>
          <p style="margin:0;color:var(--muted);font-size:0.84rem;">Send a new investment requirement or open accepted chats to message and share files directly.</p>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <button type="button" class="${!isSubmit ? 'inv-btn' : 'inv-btn-outline'}" onclick="window.INV.setDealsTab('list')">My Requests &amp; Chats (${st.deals.length})</button>
          <button type="button" class="${isSubmit ? 'inv-btn' : 'inv-btn-outline'}" onclick="window.INV.setDealsTab('submit')">+ Submit Requirement</button>
        </div>
      </div>
      ${isSubmit ? `<div id="inv-deals-subview"></div>` : (st.deals.length ? st.deals.map(d => {
        const isPending = d.status === 'REQUESTED';
        const isRejected = d.status === 'REJECTED';
        const chatOpen = !isPending && !isRejected;
        return `
        <div class="inv-card">
          <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:12px;">
            <div style="flex:1;min-width:250px;">
              <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                <strong style="font-size:1rem;">${esc(d.dealCode)}</strong>
                ${d.projectTitle ? `<span style="font-weight:600;color:var(--crimson);">${esc(d.projectTitle)}</span>` : ''}
                <span class="inv-pill ${chatOpen ? 'pill-green' : isRejected ? 'pill-red' : 'pill-amber'}">${chatOpen ? 'Accepted · Chat Open' : isRejected ? 'Declined' : 'Pending Review'}</span>
              </div>
              <div style="margin-top:5px;font-size:0.83rem;color:var(--ink-2);">Amount: <strong>${inr(d.agreedInvestmentAmount || d.requestedAmount)}</strong>${d.reqMovieType ? ' · ' + esc(d.reqMovieType) : ''}${d.reqLanguage ? ' · ' + esc(d.reqLanguage) : ''}</div>
              ${d.investorMessage ? `<div style="margin-top:6px;font-size:0.82rem;color:#4B5563;background:#F9FAFB;padding:7px 10px;border-radius:8px;border:1px solid var(--border);">${esc(d.investorMessage)}</div>` : ''}
              ${isPending ? `<div style="margin-top:6px;font-size:0.78rem;color:#92400E;">Waiting for Main Production House to review your company &amp; accept.</div>` : ''}
            </div>
            <div>
              ${chatOpen
                ? `<button type="button" class="inv-btn" style="background:#075E54;border-color:#075E54;" onclick="window.INV.openDeal(${d.id})">Open Chat</button>`
                : `<button type="button" class="inv-btn-outline" onclick="window.INV.openDeal(${d.id})">View Details</button>`}
            </div>
          </div>
        </div>`;
      }).join('')
      : `<div class="inv-card" style="text-align:center;color:var(--muted);padding:34px;">No requests yet. Click <strong>+ Submit Requirement</strong> above or browse <strong>Open Movies</strong>.</div>`)}
    `;
    if (isSubmit) {
      const sub = document.getElementById('inv-deals-subview');
      if (sub) renderRequirement(sub);
    }
  }

  function renderStories(root) {
    root.innerHTML = `
      <div class="inv-card" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;">
        <div>
          <h2 style="margin:0 0 4px;">Received Stories</h2>
          <p style="margin:0;color:var(--muted);font-size:0.84rem;">All story packages, writer credits, budgets, and pitch decks sent to you by Entertainment World Main Production House.</p>
        </div>
        <button type="button" class="inv-btn-outline" onclick="window.INV.go('stories')">Refresh</button>
      </div>
      ${st.stories.length ? st.stories.map(({ dealId, dealCode, message, story: s }) => `
        <div class="inv-card" style="border:1.5px solid #E7D5C4;background:#FFFDFB;">
          <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:12px;border-bottom:1px solid #EFE5DA;padding-bottom:10px;margin-bottom:12px;">
            <div>
              <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
                <strong style="font-size:1.15rem;color:#111827;">&#127916; ${esc(s.title || 'Untitled Story')}</strong>
                ${s.formatStage ? `<span class="inv-pill pill-red">${esc(s.formatStage)}</span>` : ''}
                ${s.genre ? `<span class="inv-pill pill-gray">${esc(s.genre)}</span>` : ''}
                ${s.language ? `<span class="inv-pill pill-green">${esc(s.language)}</span>` : ''}
                ${s.targetAudience ? `<span class="inv-pill pill-amber">${esc(s.targetAudience)}</span>` : ''}
              </div>
              <div style="font-size:0.78rem;color:var(--muted);margin-top:4px;">From <strong>Entertainment World Main Production House</strong> · ${esc(dealCode)} · ${fmtTime(message.createdAt)}</div>
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;">
              ${message.attachmentStorageKey ? `
                <a class="inv-btn-outline" style="text-decoration:none;" href="/api/main-ph/deals/${dealId}/messages/${message.id}/attachment" target="_blank" rel="noopener">
                  &#128206; ${esc(message.attachmentName || 'Download Pitch Deck')}
                </a>` : ''}
              <button type="button" class="inv-btn" style="background:#075E54;border-color:#075E54;" onclick="window.INV.openDeal(${dealId})">Discuss in Chat</button>
            </div>
          </div>

          <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(170px,1fr));gap:10px;margin-bottom:12px;">
            <div style="background:#fff;border:1px solid #EFE5DA;border-radius:10px;padding:10px 12px;">
              <div style="font-size:0.68rem;color:var(--muted);text-transform:uppercase;font-weight:700;">Total Budget</div>
              <div style="font-size:1.05rem;font-weight:800;color:#111827;margin-top:2px;">${s.budget ? inr(s.budget) : '—'}</div>
            </div>
            <div style="background:#fff;border:1px solid #EFE5DA;border-radius:10px;padding:10px 12px;">
              <div style="font-size:0.68rem;color:var(--muted);text-transform:uppercase;font-weight:700;">Funding Needed</div>
              <div style="font-size:1.05rem;font-weight:800;color:#8B1A1A;margin-top:2px;">${s.fundingNeeded ? inr(s.fundingNeeded) : '—'}</div>
            </div>
            <div style="background:#fff;border:1px solid #EFE5DA;border-radius:10px;padding:10px 12px;">
              <div style="font-size:0.68rem;color:var(--muted);text-transform:uppercase;font-weight:700;">&#9997; Writer</div>
              <div style="font-size:0.95rem;font-weight:700;color:#111827;margin-top:2px;">${esc(s.writerName || '—')}</div>
            </div>
            <div style="background:#fff;border:1px solid #EFE5DA;border-radius:10px;padding:10px 12px;">
              <div style="font-size:0.68rem;color:var(--muted);text-transform:uppercase;font-weight:700;">Timeline</div>
              <div style="font-size:0.9rem;font-weight:700;color:#111827;margin-top:2px;">${esc(s.timeline || '—')}</div>
            </div>
          </div>

          ${s.writerCredits ? `<div style="font-size:0.83rem;color:#374151;margin-bottom:8px;"><strong>Writer Credits / Bio:</strong> ${esc(s.writerCredits)}</div>` : ''}
          ${s.directorCast ? `<div style="font-size:0.83rem;color:#374151;margin-bottom:8px;"><strong>Director / Key Cast:</strong> ${esc(s.directorCast)}</div>` : ''}
          ${s.logline ? `<div style="font-size:0.88rem;color:#111827;font-style:italic;background:#FAF7F4;padding:10px 12px;border-left:3px solid #8B1A1A;border-radius:6px;margin-bottom:10px;">"${esc(s.logline)}"</div>` : ''}
          ${s.synopsis ? `<div style="font-size:0.85rem;color:#374151;line-height:1.6;white-space:pre-wrap;"><strong>Full Synopsis:</strong><br>${esc(s.synopsis)}</div>` : ''}
        </div>
      `).join('') : `<div class="inv-card" style="text-align:center;color:var(--muted);padding:38px;">No stories received yet. Once the Main Production House sends you a story package, it will appear here and in your direct chat.</div>`}
    `;
  }

  function renderProfile(root) {
    const p = st.profile || {};
    root.innerHTML = `
      <div class="inv-card" style="max-width:720px;">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
          <h2 style="margin:0;">KYB &amp; Investor Profile</h2>
          <span class="inv-pill ${isKycApproved() ? 'pill-green' : 'pill-amber'}">${esc(p.kycStatus || (isKycApproved() ? 'APPROVED' : 'PENDING_REVIEW'))}</span>
        </div>
        ${(p.companyName || p.companyRegNumber || p.companyPan || p.companyGstNumber) ? `
          <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(160px,1fr));gap:8px;background:#FAF7F4;border:1px solid #EFE5DA;border-radius:10px;padding:12px;margin-bottom:14px;font-size:0.82rem;">
            <div><div style="font-size:0.68rem;color:var(--muted);font-weight:700;text-transform:uppercase;">Company</div><strong>${esc(p.companyName || '—')}</strong></div>
            <div><div style="font-size:0.68rem;color:var(--muted);font-weight:700;text-transform:uppercase;">Reg Number</div><strong>${esc(p.companyRegNumber || '—')}</strong></div>
            <div><div style="font-size:0.68rem;color:var(--muted);font-weight:700;text-transform:uppercase;">PAN</div><strong>${esc(p.companyPan || '—')}</strong></div>
            <div><div style="font-size:0.68rem;color:var(--muted);font-weight:700;text-transform:uppercase;">GST</div><strong>${esc(p.companyGstNumber || '—')}</strong></div>
          </div>` : ''}
        <form id="inv-profile-form" style="display:grid;gap:12px;">
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px;">
            <div><label class="inv-lbl">Investor Name</label><input class="inv-input" name="investorName" value="${esc(p.investorName || p.fullName || '')}" required></div>
            <div><label class="inv-lbl">Firm / Organization</label><input class="inv-input" name="firmName" value="${esc(p.firmName || '')}"></div>
          </div>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px;">
            <div><label class="inv-lbl">Min Investment Range (INR)</label><input type="number" class="inv-input" name="minTicketSize" value="${esc(p.minTicketSize || '')}"></div>
            <div><label class="inv-lbl">Max Investment Range (INR)</label><input type="number" class="inv-input" name="maxTicketSize" value="${esc(p.maxTicketSize || '')}"></div>
          </div>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px;">
            <div><label class="inv-lbl">Preferred Genres</label><input class="inv-input" name="preferredGenres" value="${esc(p.preferredGenres || '')}"></div>
            <div><label class="inv-lbl">City</label><input class="inv-input" name="city" value="${esc(p.city || '')}"></div>
          </div>
          <div><label class="inv-lbl">Bio / Investment Thesis</label><textarea class="inv-textarea" rows="3" name="bio">${esc(p.bio || '')}</textarea></div>
          <div><button type="submit" class="inv-btn">Save Profile</button></div>
        </form>
      </div>
    `;
    document.getElementById('inv-profile-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      try {
        await api('/api/investor/profile', { method: 'PUT', body: JSON.stringify(Object.fromEntries(new FormData(e.target))) });
        toast('Profile saved!');
        await loadBase();
      } catch (err) { toast(err.message, true); }
    });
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

  async function openDeal(dealId) {
    const d = await api('/api/investor/main-ph/deals/' + dealId);
    const messages = Array.isArray(d.messages) ? d.messages : [];
    const isPending = d.status === 'REQUESTED';
    const isRejected = d.status === 'REJECTED';
    const chatOpen = !isPending && !isRejected;

    const bubblesHtml = messages.length ? messages.map(m => {
      const mine = m.senderRole === 'INVESTOR';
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
            <div style="font-size:0.68rem;font-weight:700;color:${mine ? '#075E54' : '#8B1A1A'};margin-bottom:2px;">${mine ? 'You' : 'Main Production House'}</div>
            ${renderStoryCardOrText(m)}
            ${attachHtml}
            <div style="font-size:0.65rem;color:#667781;text-align:right;margin-top:4px;">${fmtTime(m.createdAt)}</div>
          </div>
        </div>`;
    }).join('') : `<div style="text-align:center;color:#667781;font-size:0.83rem;padding:24px;">No messages yet. Say hello or share a file below.</div>`;

    openModal(`
      <div style="display:flex;flex-direction:column;max-height:90vh;">
        <div style="padding:12px 18px;background:#075E54;color:#FFFFFF;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;">
          <div>
            <div style="font-weight:700;font-size:0.96rem;">Entertainment World Main Production House</div>
            <div style="font-size:0.74rem;opacity:0.9;">${esc(d.dealCode)} · ${inr(d.agreedInvestmentAmount || d.requestedAmount)}</div>
          </div>
          <div style="display:flex;gap:6px;">
            <button type="button" onclick="window.INV.openDeal(${d.id})" style="padding:5px 9px;border-radius:8px;border:1px solid rgba(255,255,255,0.45);background:rgba(255,255,255,0.12);color:#fff;cursor:pointer;font-size:0.78rem;" title="Refresh chat">&#8635;</button>
            <button type="button" onclick="document.getElementById('inv-modal-bg').classList.remove('open')" style="padding:5px 10px;border-radius:8px;border:none;background:rgba(255,255,255,0.22);color:#fff;cursor:pointer;font-size:0.78rem;font-weight:600;">Close</button>
          </div>
        </div>

        ${isPending ? `
          <div style="padding:16px 18px;background:#FFFBEB;border-bottom:1px solid #FDE68A;color:#92400E;font-size:0.84rem;">
            <strong>Waiting for Approval:</strong> Direct chat and file sharing will unlock once the Main Production House reviews your company details and accepts this request.
          </div>
        ` : isRejected ? `
          <div style="padding:16px 18px;background:#FEF2F2;border-bottom:1px solid #FECACA;color:#991B1B;font-size:0.84rem;">
            This request was declined.${d.adminNote ? ' Note: ' + esc(d.adminNote) : ''}
          </div>
        ` : ''}

        <div id="inv-wa-messages" style="flex:1;min-height:280px;max-height:54vh;overflow-y:auto;padding:16px;background:#EFEAE2;display:flex;flex-direction:column;gap:8px;">
          ${bubblesHtml}
        </div>

        ${chatOpen ? `
          <form id="inv-wa-form" style="padding:10px 12px;background:#F0F2F5;border-top:1px solid #D1D5DB;display:flex;flex-direction:column;gap:6px;">
            <div id="inv-wa-file-chip" style="display:none;align-items:center;gap:8px;background:#fff;padding:5px 10px;border-radius:8px;border:1px solid #D1D5DB;font-size:0.78rem;width:fit-content;">
              <span>&#128206;</span><span id="inv-wa-file-name" style="font-weight:600;"></span>
              <button type="button" id="inv-wa-file-clear" style="border:none;background:none;cursor:pointer;color:#991B1B;font-weight:700;">&times;</button>
            </div>
            <div style="display:flex;gap:8px;align-items:center;">
              <label title="Attach file (PDF, image, DOC, XLS, PPT, ZIP)" style="cursor:pointer;padding:8px 11px;border-radius:50%;background:#fff;border:1px solid #D1D5DB;font-size:1rem;line-height:1;">
                &#128206;<input type="file" id="inv-wa-file" name="file" accept=".pdf,.jpg,.jpeg,.png,.webp,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.txt,.csv,.zip" style="display:none;">
              </label>
              <input name="messageText" id="inv-wa-input" placeholder="Type a message..." autocomplete="off"
                     style="flex:1;padding:10px 14px;border-radius:20px;border:1px solid #D1D5DB;background:#fff;font-size:0.88rem;outline:none;">
              <button type="submit" style="padding:9px 18px;border-radius:20px;border:none;background:#075E54;color:#fff;font-weight:700;cursor:pointer;">Send</button>
            </div>
          </form>
        ` : ''}
      </div>
    `);

    const box = document.getElementById('inv-wa-messages');
    if (box) box.scrollTop = box.scrollHeight;

    const fileInput = document.getElementById('inv-wa-file');
    const chip = document.getElementById('inv-wa-file-chip');
    const chipName = document.getElementById('inv-wa-file-name');
    fileInput?.addEventListener('change', () => {
      const f = fileInput.files?.[0];
      if (f) { chipName.textContent = `${f.name} (${fmtSize(f.size)})`; chip.style.display = 'inline-flex'; }
      else { chip.style.display = 'none'; }
    });
    document.getElementById('inv-wa-file-clear')?.addEventListener('click', () => {
      if (fileInput) fileInput.value = '';
      if (chip) chip.style.display = 'none';
    });

    document.getElementById('inv-wa-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const text = document.getElementById('inv-wa-input')?.value?.trim() || '';
      const f = fileInput?.files?.[0];
      if (!text && !f) return;
      const fd = new FormData();
      if (text) fd.append('messageText', text);
      if (f) fd.append('file', f);
      try {
        await api(`/api/investor/main-ph/deals/${d.id}/messages/upload`, { method: 'POST', body: fd });
        openDeal(d.id);
      } catch (err) { toast(err.message, true); }
    });
  }

  window.INV = {
    go,
    setDealsTab(tab) {
      st.dealsTab = tab;
      const root = document.getElementById('inv-root');
      if (root) renderDeals(root);
    },
    openDeal,
    openPostedMovieModal(projectId, title, maxAmt) {
      openModal(`
        <div style="padding:20px 24px;">
          <h3 style="margin:0 0 8px;">Send Request — ${esc(title)}</h3>
          <p style="font-size:0.82rem;color:var(--muted);margin:0 0 12px;">Remaining needed: <strong>${inr(maxAmt)}</strong></p>
          <form id="inv-waya-form" style="display:grid;gap:10px;">
            <input class="inv-input" name="amount" type="number" step="0.01" max="${maxAmt}" placeholder="Investment Amount (INR)" required>
            <textarea class="inv-textarea" name="message" rows="3" placeholder="Message to Main Production House..."></textarea>
            <div style="display:flex;gap:8px;justify-content:flex-end;">
              <button type="button" class="inv-btn-outline" onclick="document.getElementById('inv-modal-bg').classList.remove('open')">Cancel</button>
              <button type="submit" class="inv-btn">Send Request</button>
            </div>
          </form>
        </div>`);
      document.getElementById('inv-waya-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const fd = new FormData(e.target);
        try {
          await api('/api/investor/main-ph/deals/posted-movie', { method: 'POST', body: JSON.stringify({ projectId, amount: fd.get('amount'), message: fd.get('message') }) });
          closeModal();
          toast('Request sent to Main Production House!');
          go('deals');
        } catch (err) { toast(err.message, true); }
      });
    }
  };

  go('overview');
})();
