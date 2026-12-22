/**
 * Casting Posts & Announcements Submodule for Casting Company Dashboard.
 * Built around the logged-in Casting Company details and optional linked CastingProject,
 * with media/background uploads, live card preview, analytics, and cross-dashboard broadcasting.
 */
(() => {
  const cpState = {
    company: null,
    projects: [],
    posts: [],
    editingPostId: null
  };

  const esc = (v) => window.EW ? EW.esc(v) : String(v ?? '').replace(/[&<>"']/g, c => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  }[c]));

  function ensureStyles() {
    if (document.getElementById('ew-casting-posts-style')) return;
    const style = document.createElement('style');
    style.id = 'ew-casting-posts-style';
    style.textContent = `
      .ew-cp-studio-pill {
        display: inline-flex;
        align-items: center;
        gap: 6px;
        padding: 4px 11px;
        border-radius: 999px;
        font-size: 0.76rem;
        font-weight: 700;
        background: #FAF7F2;
        border: 1px solid #E2DDD5;
        color: #1E1B28;
      }
      .ew-cp-form-grid {
        display: grid;
        grid-template-columns: repeat(3, minmax(0, 1fr));
        gap: 14px;
      }
      .ew-cp-field label {
        display: block;
        font-size: 0.78rem;
        font-weight: 700;
        color: #4A4654;
        margin-bottom: 5px;
      }
      .ew-cp-posts-grid {
        display: grid;
        grid-template-columns: repeat(auto-fill, minmax(340px, 1fr));
        gap: 16px;
      }
      .ew-promo-post-card {
        position: relative;
        overflow: hidden;
        border-radius: 18px;
        padding: 1.25rem;
        min-height: 270px;
        display: flex;
        flex-direction: column;
        gap: 0.65rem;
        background-color: #0f172a;
        background-size: cover;
        background-position: center;
        color: #f8fafc;
        border: 1px solid rgba(255, 255, 255, 0.14);
        box-shadow: 0 14px 34px rgba(15, 23, 42, 0.22);
        transition: transform 0.22s ease, box-shadow 0.22s ease;
      }
      .ew-promo-post-card:hover {
        transform: translateY(-3px);
        box-shadow: 0 20px 44px rgba(15, 23, 42, 0.30);
      }
      .ew-promo-post-card::before {
        content: "";
        position: absolute;
        inset: 0;
        background: linear-gradient(155deg, rgba(15, 23, 42, 0.56) 0%, rgba(15, 23, 42, 0.84) 55%, rgba(15, 23, 42, 0.96) 100%);
        z-index: 0;
      }
      .ew-promo-post-card.no-bg {
        background: linear-gradient(135deg, #1b1925 0%, #3a1424 48%, #0f172a 100%);
      }
      .ew-promo-post-card > * {
        position: relative;
        z-index: 1;
      }
      .ew-promo-post-card h3 {
        margin: 0.15rem 0 0;
        font-size: 1.15rem;
        font-weight: 800;
        color: #ffffff;
        letter-spacing: -0.01em;
        text-shadow: 0 2px 10px rgba(0, 0, 0, 0.35);
      }
      .ew-promo-post-card p {
        margin: 0;
        font-size: 0.88rem;
        line-height: 1.5;
        color: #e2e8f0;
      }
      .ew-promo-badges {
        display: flex;
        gap: 6px;
        flex-wrap: wrap;
        align-items: center;
      }
      .ew-promo-glass-pill {
        display: inline-flex;
        align-items: center;
        gap: 4px;
        padding: 3px 10px;
        border-radius: 999px;
        font-size: 11px;
        font-weight: 700;
        letter-spacing: 0.02em;
        background: rgba(255, 255, 255, 0.15);
        border: 1px solid rgba(255, 255, 255, 0.24);
        color: #f8fafc;
        backdrop-filter: blur(8px);
      }
      .ew-promo-glass-pill.pin {
        background: rgba(251, 191, 36, 0.24);
        border-color: rgba(251, 191, 36, 0.55);
        color: #fde68a;
      }
      .ew-promo-glass-pill.sent {
        background: rgba(34, 197, 94, 0.22);
        border-color: rgba(74, 222, 128, 0.5);
        color: #bbf7d0;
      }
      .ew-promo-glass-pill.rating {
        background: rgba(245, 158, 11, 0.24);
        border-color: rgba(251, 191, 36, 0.52);
        color: #fef3c7;
      }
      .ew-promo-glass-pill.proj {
        background: rgba(225, 29, 72, 0.28);
        border-color: rgba(251, 113, 133, 0.55);
        color: #ffe4e6;
      }
      .ew-promo-meta {
        font-size: 12px;
        color: #cbd5e1;
        display: flex;
        flex-wrap: wrap;
        gap: 8px;
      }
      .ew-promo-comments {
        background: rgba(15, 23, 42, 0.55);
        border: 1px solid rgba(255, 255, 255, 0.14);
        border-radius: 10px;
        padding: 7px 10px;
        font-size: 12px;
        color: #e2e8f0;
        display: grid;
        gap: 4px;
        max-height: 92px;
        overflow-y: auto;
        backdrop-filter: blur(6px);
      }
      .ew-promo-post-card .btn-row {
        margin-top: auto;
        padding-top: 0.55rem;
        border-top: 1px solid rgba(255, 255, 255, 0.14);
        display: flex;
        flex-wrap: wrap;
        gap: 6px;
      }
      .ew-promo-post-card .ew-card-btn-sec {
        background: rgba(255, 255, 255, 0.14);
        color: #f8fafc;
        border: 1px solid rgba(255, 255, 255, 0.22);
      }
      .ew-promo-post-card .ew-card-btn-sec:hover {
        background: rgba(255, 255, 255, 0.24);
      }
      .ew-promo-stats-grid {
        display: grid;
        grid-template-columns: repeat(4, minmax(0, 1fr));
        gap: 6px;
      }
      .ew-promo-stat {
        background: rgba(255, 255, 255, 0.11);
        border: 1px solid rgba(255, 255, 255, 0.18);
        border-radius: 10px;
        padding: 6px 8px;
        display: flex;
        flex-direction: column;
        gap: 2px;
        backdrop-filter: blur(6px);
      }
      .ew-promo-stat span {
        font-size: 10.5px;
        color: #cbd5e1;
        font-weight: 600;
      }
      .ew-promo-stat strong {
        font-size: 13px;
        color: #ffffff;
        font-weight: 800;
      }
      @media (max-width: 960px) {
        .ew-cp-form-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
      }
      @media (max-width: 600px) {
        .ew-cp-form-grid { grid-template-columns: 1fr; }
        .ew-cp-posts-grid { grid-template-columns: 1fr; }
        .ew-promo-stats-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
      }
    `;
    document.head.appendChild(style);
  }

  function renderPostMediaHtml(p) {
    if (!p.mediaUrl) return '';
    const url = String(p.mediaUrl);
    if (p.isVideo) {
      if (/\.(mp4|webm|ogg|mov|m4v)(\?.*)?$/i.test(url) || url.startsWith('/uploads/') || url.startsWith('blob:')) {
        return `<video controls style="width:100%;max-height:190px;border-radius:10px;background:#000;margin-bottom:0.35rem;" src="${esc(url)}"></video>`;
      }
      return `<div style="margin-bottom:0.35rem;"><a href="${esc(url)}" target="_blank" rel="noopener noreferrer" class="btn btn-sm ew-card-btn-sec" style="text-decoration:none;">🎬 Watch Post Video ↗</a></div>`;
    }
    return `<img src="${esc(url)}" alt="${esc(p.title || 'Casting Post')}" style="width:100%;max-height:190px;object-fit:cover;border-radius:10px;margin-bottom:0.35rem;">`;
  }

  function parsePromoComment(cm) {
    const raw = String(cm || '');
    const idx = raw.indexOf(':');
    if (idx > 0 && idx < 80) {
      return { author: raw.slice(0, idx).trim(), text: raw.slice(idx + 1).trim() };
    }
    return { author: 'Member', text: raw.trim() };
  }

  function buildPromoPostCardInnerHtml(p, isPreview) {
    const comments = Array.isArray(p.comments) ? p.comments : [];
    const targetLabel = p.targetDashboards || 'ALL';
    const avg = Number(p.avgRating || 0);
    const rCount = Number(p.ratingCount || 0);
    const ratingBadge = rCount > 0
      ? `<span class="ew-promo-glass-pill rating">★ ${avg.toFixed(1)} (${rCount})</span>`
      : `<span class="ew-promo-glass-pill rating">★ No ratings yet</span>`;
    const studioName = p.companyName || p.organizerName || cpState.company?.companyName || 'Casting Studio';
    return `
      ${renderPostMediaHtml(p)}
      <div class="ew-promo-badges">
        ${p.pinned ? '<span class="ew-promo-glass-pill pin">📌 Pinned</span>' : ''}
        <span class="ew-promo-glass-pill">${esc(p.category || 'CASTING_CALL')} • ${esc(p.postType || 'ANNOUNCEMENT')}</span>
        ${p.projectTitle ? `<span class="ew-promo-glass-pill proj">🎬 ${esc(p.projectTitle)}</span>` : ''}
        ${ratingBadge}
        ${p.broadcasted ? `<span class="ew-promo-glass-pill sent">📢 Sent: ${esc(targetLabel)} (${Number(p.notifiedCount || 0)})</span>` : ''}
      </div>
      <h3>${esc(p.title || 'Casting Post')}</h3>
      ${(p.city || p.postDate || p.talentSought || p.tags) ? `
        <div class="ew-promo-meta">
          ${p.city ? `<span>📍 ${esc(p.city)}</span>` : ''}
          ${p.postDate ? `<span>📅 ${esc(p.postDate)}</span>` : ''}
          ${p.talentSought ? `<span>🎭 ${esc(p.talentSought)}</span>` : ''}
          ${p.tags ? `<span style="color:#a5b4fc;font-weight:700;">${esc(p.tags)}</span>` : ''}
        </div>` : ''}
      <p>${esc(p.description || '')}</p>
      ${(p.ctaLabel && p.ctaLink)
        ? `<div><a href="${esc(p.ctaLink)}" target="_blank" rel="noopener" class="btn btn-primary btn-sm" style="text-decoration:none;">${esc(p.ctaLabel)} ↗</a></div>`
        : (p.ctaLabel ? `<div><span class="ew-promo-glass-pill">${esc(p.ctaLabel)}</span></div>` : '')}
      <small style="color:#cbd5e1;">
        By <strong>${esc(studioName)}</strong>${p.verifiedBadge ? ' ✓' : ''}${p.organizationType ? ' • ' + esc(p.organizationType) : ''}
      </small>
      <div class="ew-promo-stats-grid">
        <div class="ew-promo-stat"><span>👁 Viewed</span><strong>${Number(p.viewsCount || 0)}</strong></div>
        <div class="ew-promo-stat"><span>👍 Liked</span><strong>${Number(p.likesCount || 0)}</strong></div>
        <div class="ew-promo-stat"><span>⭐ Reviews</span><strong>${rCount > 0 ? `${rCount} (★ ${avg.toFixed(1)})` : '0'}</strong></div>
        <div class="ew-promo-stat"><span>💬 Commented</span><strong>${comments.length}</strong></div>
      </div>
      ${comments.length ? `
        <div style="font-size:11.5px;color:#fde68a;font-weight:600;">👤 Commented by: ${Array.from(new Set(comments.map((cm) => parsePromoComment(cm).author))).map((n) => esc(n)).join(', ')}</div>
        <div class="ew-promo-comments">${comments.map((cm) => {
          const { author, text } = parsePromoComment(cm);
          return `<div><strong style="color:#fef3c7;">👤 ${esc(author)}</strong>: ${esc(text)}</div>`;
        }).join('')}</div>` : ''}
      ${isPreview ? '' : `
        <div class="btn-row">
          <button type="button" class="btn btn-sm ew-card-btn-sec cp-details">📊 Post Details</button>
          <button type="button" class="btn btn-sm ew-card-btn-sec cp-edit">✏️ Edit</button>
          ${p.broadcasted ? '' : '<button type="button" class="btn btn-sm btn-primary cp-bcast">📢 Send to Dashboards</button>'}
          <button type="button" class="btn btn-sm ew-card-btn-sec cp-pin">${p.pinned ? 'Unpin' : '📌 Pin'}</button>
          <button type="button" class="btn btn-sm btn-danger cp-del" style="background:#dc2626;color:#fff;border:none;">Delete</button>
        </div>`}
    `;
  }

  function openPostDetailsModal(p) {
    const comments = Array.isArray(p.comments) ? p.comments : [];
    const avg = Number(p.avgRating || 0);
    const rCount = Number(p.ratingCount || 0);
    document.getElementById('am-title').textContent = `📊 Post Details: ${p.title || 'Casting Post'}`;
    document.getElementById('am-body').innerHTML = `
      <div style="display:grid;gap:12px;">
        <div style="display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:8px;">
          <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:10px;text-align:center;">
            <div style="font-size:11px;color:#64748b;font-weight:700;">👁 Viewed</div>
            <div style="font-size:18px;font-weight:800;color:#0f172a;">${Number(p.viewsCount || 0)}</div>
          </div>
          <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:10px;text-align:center;">
            <div style="font-size:11px;color:#64748b;font-weight:700;">👍 Liked</div>
            <div style="font-size:18px;font-weight:800;color:#0f172a;">${Number(p.likesCount || 0)}</div>
          </div>
          <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:10px;text-align:center;">
            <div style="font-size:11px;color:#64748b;font-weight:700;">⭐ Reviews</div>
            <div style="font-size:18px;font-weight:800;color:#0f172a;">${rCount}${rCount > 0 ? ` <span style="font-size:12px;color:#d97706;">(★ ${avg.toFixed(1)})</span>` : ''}</div>
          </div>
          <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:10px;text-align:center;">
            <div style="font-size:11px;color:#64748b;font-weight:700;">💬 Commented</div>
            <div style="font-size:18px;font-weight:800;color:#0f172a;">${comments.length}</div>
          </div>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;font-size:12px;color:#475569;background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:10px 12px;">
          <span><strong>Studio:</strong> ${esc(p.companyName || cpState.company?.companyName || 'Studio')}</span>
          <span>• <strong>Category:</strong> ${esc(p.category || 'CASTING_CALL')}</span>
          ${p.projectTitle ? `<span>• <strong>Project:</strong> ${esc(p.projectTitle)}</span>` : ''}
          <span>• <strong>Targets:</strong> ${esc(p.targetDashboards || 'ALL')}</span>
          <span>• <strong>Notified:</strong> ${Number(p.notifiedCount || 0)}</span>
          ${p.city ? `<span>• <strong>City:</strong> ${esc(p.city)}</span>` : ''}
          ${p.postDate ? `<span>• <strong>Date:</strong> ${esc(p.postDate)}</span>` : ''}
        </div>
        ${comments.length ? `
          <div>
            <strong style="font-size:12px;color:#475569;">People Who Commented / Reviewed</strong>
            <div style="margin-top:6px;display:flex;gap:6px;flex-wrap:wrap;">
              ${Array.from(new Set(comments.map((cm) => parsePromoComment(cm).author))).map((name) => `<span class="badge badge-neutral">👤 ${esc(name)}</span>`).join('')}
            </div>
          </div>` : ''}
        <div>
          <strong style="font-size:13px;">Reviews &amp; Comments (${comments.length})</strong>
          <div style="margin-top:6px;display:grid;gap:6px;max-height:220px;overflow-y:auto;">
            ${comments.length ? comments.map((cm) => {
              const { author, text } = parsePromoComment(cm);
              return `<div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:8px 10px;font-size:13px;"><strong style="color:#1e293b;">👤 ${esc(author)}</strong><div style="color:#334155;margin-top:2px;">${esc(text)}</div></div>`;
            }).join('') : '<div style="color:#64748b;font-size:13px;">No reviews or comments from other dashboards yet.</div>'}
          </div>
        </div>
      </div>`;
    document.getElementById('artist-modal').classList.add('open');
  }

  function renderPostsList() {
    const el = document.getElementById('casting-posts-list');
    if (!el) return;
    const q = (document.getElementById('cp-filter-q')?.value || '').trim().toLowerCase();
    const cat = (document.getElementById('cp-filter-cat')?.value || 'ALL').toUpperCase();
    const filtered = (cpState.posts || []).filter((p) => {
      if (cat !== 'ALL' && String(p.category || 'CASTING_CALL').toUpperCase() !== cat) return false;
      if (q) {
        const hay = [p.title, p.description, p.city, p.tags, p.category, p.postType, p.projectTitle, p.talentSought].join(' ').toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
    el.innerHTML = '';
    if (!filtered.length) {
      el.innerHTML = `<p style="color:var(--text-muted);margin:0;">${cpState.posts.length ? 'No casting posts match your filter.' : 'No casting posts published yet. Create your first promotional casting post above!'}</p>`;
      return;
    }
    filtered.forEach((p) => {
      const c = document.createElement('article');
      c.className = 'ew-promo-post-card' + (p.backgroundImageUrl ? '' : ' no-bg');
      if (p.backgroundImageUrl) {
        c.style.backgroundImage = `url("${String(p.backgroundImageUrl).replace(/"/g, '%22')}")`;
      }
      c.innerHTML = buildPromoPostCardInnerHtml(p, false);
      c.querySelector('.cp-details')?.addEventListener('click', () => openPostDetailsModal(p));
      c.querySelector('.cp-edit')?.addEventListener('click', () => startEditPost(p));
      c.querySelector('.cp-bcast')?.addEventListener('click', async () => {
        try {
          const res = await EW.api(`/api/dashboard/casting-posts/${p.id}/broadcast`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ targetDashboards: p.targetDashboards || 'ALL' })
          });
          EW.toast(`Casting post sent to dashboards (${Number(res?.notifiedCount || 0)} notified).`);
          await reloadPostsOnly();
        } catch (err) { EW.toast(err.message, 'error'); }
      });
      c.querySelector('.cp-pin')?.addEventListener('click', async () => {
        try {
          await EW.api(`/api/dashboard/casting-posts/${p.id}/pin`, { method: 'PATCH' });
          await reloadPostsOnly();
        } catch (err) { EW.toast(err.message, 'error'); }
      });
      c.querySelector('.cp-del')?.addEventListener('click', async () => {
        try {
          await EW.api(`/api/dashboard/casting-posts/${p.id}`, { method: 'DELETE' });
          EW.toast('Casting post deleted.');
          await reloadPostsOnly();
        } catch (err) { EW.toast(err.message, 'error'); }
      });
      el.appendChild(c);
    });
  }

  function startEditPost(p) {
    cpState.editingPostId = p.id;
    const heading = document.getElementById('cp-form-heading');
    const submitBtn = document.getElementById('cp-submit-btn');
    const cancelBtn = document.getElementById('cp-cancel-edit-btn');
    const bcastLabel = document.getElementById('cp-broadcast-label');
    const bcastBox = document.getElementById('cp-broadcast');
    if (heading) heading.textContent = `✏️ Edit Casting Post: ${p.title || '#' + p.id}`;
    if (submitBtn) submitBtn.textContent = 'Update & Save Post';
    if (cancelBtn) cancelBtn.style.display = 'inline-flex';
    if (bcastLabel) bcastLabel.textContent = 'Re-send update notification to selected dashboards';
    if (bcastBox) bcastBox.checked = false;

    const setVal = (id, v) => {
      const el = document.getElementById(id);
      if (el) el.value = v ?? '';
    };
    setVal('cp-title', p.title || '');
    setVal('cp-category', p.category || 'CASTING_CALL');
    setVal('cp-type', p.postType || 'ANNOUNCEMENT');
    setVal('cp-city', p.city || '');
    setVal('cp-date', p.postDate || '');
    setVal('cp-tags', p.tags || '');
    setVal('cp-project-id', p.projectId ? String(p.projectId) : '');
    setVal('cp-talent-sought', p.talentSought || '');
    setVal('cp-video-url', (p.mediaUrl && !String(p.mediaUrl).startsWith('/uploads/')) ? p.mediaUrl : '');
    setVal('cp-cta-label', p.ctaLabel || '');
    setVal('cp-cta-link', p.ctaLink || '');
    setVal('cp-desc', p.description || '');

    const pinBox = document.getElementById('cp-pin');
    if (pinBox) pinBox.checked = Boolean(p.pinned);

    const targetsRaw = String(p.targetDashboards || 'ALL').toUpperCase();
    const isAll = !targetsRaw || targetsRaw === 'ALL';
    const targetSet = new Set(targetsRaw.split(',').map(s => s.trim()).filter(Boolean));
    const allBox = document.getElementById('cp-target-all');
    const roleBoxes = Array.from(document.querySelectorAll('.cp-target-role'));
    if (allBox) allBox.checked = isAll;
    roleBoxes.forEach((cb) => {
      cb.checked = isAll || targetSet.has(cb.value.toUpperCase());
    });
    if (allBox) allBox.checked = roleBoxes.every((b) => b.checked);

    const formCard = document.getElementById('cp-form-card');
    formCard?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    EW.toast('Editing post — update the fields above and click Update & Save Post.');
  }

  async function reloadPostsOnly() {
    cpState.posts = await EW.api('/api/dashboard/casting-posts');
    const badge = document.getElementById('side-badge-casting-posts');
    if (badge) badge.textContent = cpState.posts.length;
    renderPostsList();
  }

  function buildSuggestedTags(c) {
    const parts = [];
    if (c?.companyName) parts.push('#' + c.companyName.replace(/[^a-zA-Z0-9]/g, ''));
    if (c?.projectTypesInterest) {
      String(c.projectTypesInterest).split(',').slice(0, 2).forEach(t => {
        const clean = t.trim().replace(/[^a-zA-Z0-9]/g, '');
        if (clean) parts.push('#' + clean);
      });
    }
    if (!parts.length) parts.push('#CastingCall', '#AuditionsOpen');
    return parts.join(' ');
  }

  async function render() {
    ensureStyles();
    cpState.editingPostId = null;
    const view = document.getElementById('dash-view');
    view.innerHTML = `<div class="card" style="padding:40px;text-align:center;"><div class="ew-spinner" style="margin:0 auto 10px;"></div><div>Loading Studio Casting Posts...</div></div>`;

    const [ov, projects, posts] = await Promise.all([
      window.refreshDashboardOverview ? window.refreshDashboardOverview() : EW.api('/api/dashboard/overview'),
      EW.api('/api/dashboard/projects?filter=ALL').catch(() => []),
      EW.api('/api/dashboard/casting-posts').catch(() => [])
    ]);

    cpState.company = ov?.company || {};
    cpState.projects = Array.isArray(projects) ? projects : [];
    cpState.posts = Array.isArray(posts) ? posts : [];

    const badge = document.getElementById('side-badge-casting-posts');
    if (badge) badge.textContent = cpState.posts.length;

    const c = cpState.company;
    const defaultCity = [c.city, c.state].filter(Boolean).join(', ');
    const defaultTags = buildSuggestedTags(c);
    const defaultWebsite = c.website || '';
    const defaultTalent = c.talentSought || '';

    view.innerHTML = `
      <div class="dash-page-head">
        <div>
          <span class="badge badge-showcase" style="margin-bottom:6px;display:inline-block;">STUDIO PROMOTIONS &amp; AUDITION BROADCASTS</span>
          <h2>Casting Studio Posts &amp; Announcements</h2>
          <p class="dash-sub">Publish and broadcast casting announcements, audition calls &amp; project promos powered by <strong>${esc(c.companyName || 'your studio')}</strong> details to all platform dashboards.</p>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <span class="ew-cp-studio-pill">🏢 ${esc(c.companyName || 'Studio')}${c.verifiedBadge ? ' ✓' : ''}</span>
          ${c.organizationType ? `<span class="ew-cp-studio-pill">🎬 ${esc(c.organizationType)}</span>` : ''}
          ${c.city ? `<span class="ew-cp-studio-pill">📍 ${esc(c.city)}</span>` : ''}
        </div>
      </div>

      <div id="cp-form-card" class="card" style="padding:22px;margin-bottom:20px;">
        <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;flex-wrap:wrap;margin-bottom:14px;">
          <div>
            <h3 id="cp-form-heading" style="margin:0;font-size:1.15rem;">Create Promotional Casting Post / Announcement</h3>
            <div style="font-size:0.84rem;color:var(--text-muted);margin-top:3px;">Publish and broadcast casting posts to all dashboards (Users, Professionals, Influencers, Vendors, Event Organizers &amp; Investors)</div>
          </div>
          <button type="button" id="cp-autofill-studio-btn" class="btn btn-outline-dark btn-sm">✨ Fill from Studio Profile</button>
        </div>

        <form id="casting-post-form" class="ew-cp-form-grid">
          <div class="ew-cp-field">
            <label for="cp-title">Title *</label>
            <input type="text" id="cp-title" class="form-control" placeholder="${esc((c.companyName ? c.companyName + ' — ' : '') + 'Lead Auditions & Talent Call')}" required>
          </div>
          <div class="ew-cp-field">
            <label for="cp-category">Promotion Category</label>
            <select id="cp-category" class="form-select">
              <option value="CASTING_CALL">Casting / Audition Call</option>
              <option value="MOVIE_POSTER">Movie Poster (Max 3 / Movie)</option>
              <option value="PROJECT_LAUNCH">Movie / Project Launch</option>
              <option value="PROMOTIONAL">Studio Promotional Post</option>
              <option value="TALENT_HUNT">Talent Hunt / Screen Test</option>
              <option value="INVESTOR_PITCH">Production / Investor Showcase</option>
              <option value="ANNOUNCEMENT">Studio Announcement</option>
              <option value="BEHIND_THE_SCENES">Behind the Scenes</option>
            </select>
          </div>
          <div class="ew-cp-field">
            <label for="cp-type">Media Format</label>
            <select id="cp-type" class="form-select">
              <option value="ANNOUNCEMENT">Announcement</option>
              <option value="POSTER">Movie Poster</option>
              <option value="CASTING_UPDATE">Casting Update</option>
              <option value="PHOTO">Photo / Poster</option>
              <option value="VIDEO">Video / Showreel</option>
            </select>
          </div>

          <div class="ew-cp-field">
            <label for="cp-city">City / Location</label>
            <input type="text" id="cp-city" class="form-control" value="${esc(defaultCity)}" placeholder="Mumbai / Pan-India">
          </div>
          <div class="ew-cp-field">
            <label for="cp-date">Audition / Release Date (Optional)</label>
            <input type="date" id="cp-date" class="form-control">
          </div>
          <div class="ew-cp-field">
            <label for="cp-tags">Hashtags / Tags</label>
            <input type="text" id="cp-tags" class="form-control" value="${esc(defaultTags)}" placeholder="#CastingCall #AuditionsOpen">
          </div>

          <div class="ew-cp-field">
            <label for="cp-project-id">Link Accepted Project <span style="font-weight:400;color:#64748b;">(Required for Casting Calls)</span></label>
            <select id="cp-project-id" class="form-select">
              <option value="">Studio-Wide Announcement (General Only)</option>
              ${cpState.projects.map(pr => {
                const srcTag = pr.projectSource === 'FACE_REQUEST' ? '[From PC]' : '[Legacy]';
                return `<option value="${pr.id}" data-title="${esc(pr.projectTitle)}" data-city="${esc(pr.location || '')}" data-cat="${esc(pr.targetCategory || '')}" data-desc="${esc(pr.projectDetails || '')}">${esc(pr.projectTitle)} (${esc(pr.projectType || 'Project')}) ${srcTag}</option>`;
              }).join('')}
            </select>
            <div id="cp-poster-quota" style="font-size:11.5px;margin-top:4px;color:#475569;font-weight:600;"></div>
          </div>
          <div class="ew-cp-field">
            <label for="cp-talent-sought">Talent / Roles Sought</label>
            <input type="text" id="cp-talent-sought" class="form-control" value="${esc(defaultTalent)}" placeholder="e.g. Actor, Model, Voice-over Artist">
          </div>
          <div class="ew-cp-field">
            <label for="cp-video-url">Or Video / Showreel Link <span style="font-weight:400;color:#64748b;">(YouTube / MP4)</span></label>
            <input type="url" id="cp-video-url" class="form-control" placeholder="https://...">
          </div>

          <div class="ew-cp-field">
            <label for="cp-media">Upload Photo / Video <span style="font-weight:400;color:#64748b;">(JPG, PNG, MP4, WebM, MOV)</span></label>
            <input type="file" id="cp-media" class="form-control" accept="image/*,video/*">
          </div>
          <div class="ew-cp-field">
            <label for="cp-bg-image">Card Background Image <span style="font-weight:400;color:#64748b;">(Optional poster backdrop)</span></label>
            <input type="file" id="cp-bg-image" class="form-control" accept="image/*">
          </div>
          <div class="ew-cp-field">
            <label for="cp-cta-label">Action Button Label</label>
            <input type="text" id="cp-cta-label" class="form-control" placeholder="e.g. Apply for Audition / View Studio">
          </div>

          <div class="ew-cp-field" style="grid-column: 1 / -1;">
            <label for="cp-cta-link">Action Link (Optional — defaults to studio website if provided)</label>
            <input type="url" id="cp-cta-link" class="form-control" value="${esc(defaultWebsite)}" placeholder="https://...">
          </div>

          <div class="ew-cp-field" style="grid-column: 1 / -1;">
            <label>Send / Broadcast To Dashboards</label>
            <div id="cp-targets" style="display:flex;flex-wrap:wrap;gap:12px;padding:10px 12px;background:#faf8f5;border:1px solid #e7e2d9;border-radius:10px;font-size:13px;">
              <label style="display:flex;align-items:center;gap:5px;font-weight:700;margin:0;"><input type="checkbox" id="cp-target-all" value="ALL" checked> All Dashboards</label>
              <label style="display:flex;align-items:center;gap:5px;margin:0;"><input type="checkbox" class="cp-target-role" value="USER" checked> Users</label>
              <label style="display:flex;align-items:center;gap:5px;margin:0;"><input type="checkbox" class="cp-target-role" value="ACTOR" checked> Professionals</label>
              <label style="display:flex;align-items:center;gap:5px;margin:0;"><input type="checkbox" class="cp-target-role" value="INFLUENCER" checked> Influencers</label>
              <label style="display:flex;align-items:center;gap:5px;margin:0;"><input type="checkbox" class="cp-target-role" value="BRAND" checked> Brands</label>
              <label style="display:flex;align-items:center;gap:5px;margin:0;"><input type="checkbox" class="cp-target-role" value="VENDOR" checked> Vendors</label>
              <label style="display:flex;align-items:center;gap:5px;margin:0;"><input type="checkbox" class="cp-target-role" value="EVENT_MANAGEMENT" checked> Event Organizers</label>
              <label style="display:flex;align-items:center;gap:5px;margin:0;"><input type="checkbox" class="cp-target-role" value="INVESTOR" checked> Investors</label>
            </div>
          </div>

          <div class="ew-cp-field" style="grid-column: 1 / -1;">
            <label for="cp-desc">Description *</label>
            <textarea id="cp-desc" class="form-textarea" rows="3" required placeholder="Share audition call details, role requirements, project highlights, or studio updates..."></textarea>
          </div>

          <div style="grid-column: 1 / -1;display:flex;align-items:center;gap:16px;flex-wrap:wrap;">
            <label style="display:flex;align-items:center;gap:6px;font-size:13px;font-weight:600;margin:0;"><input type="checkbox" id="cp-broadcast" checked> <span id="cp-broadcast-label">Send notification to selected dashboards immediately</span></label>
            <label style="display:flex;align-items:center;gap:6px;font-size:13px;font-weight:600;margin:0;"><input type="checkbox" id="cp-pin"> Pin post to top</label>
            <button type="button" id="cp-preview-btn" class="btn btn-outline-dark btn-sm">👁 Preview Card</button>
            <button type="button" id="cp-cancel-edit-btn" class="btn btn-outline-dark btn-sm" style="display:none;">Cancel Edit</button>
            <button type="submit" id="cp-submit-btn" class="btn btn-primary btn-sm">Publish &amp; Send Post</button>
          </div>
        </form>
      </div>

      <div class="card" style="padding:22px;">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:14px;">
          <h3 style="margin:0;font-size:1.12rem;">Published Casting Posts</h3>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <input type="search" id="cp-filter-q" class="form-control" placeholder="Search posts..." style="height:36px;width:210px;">
            <select id="cp-filter-cat" class="form-select" style="height:36px;width:190px;">
              <option value="ALL">All Categories</option>
              <option value="MOVIE_POSTER">Movie Poster</option>
              <option value="CASTING_CALL">Casting / Audition Call</option>
              <option value="PROJECT_LAUNCH">Project Launch</option>
              <option value="PROMOTIONAL">Studio Promotional</option>
              <option value="TALENT_HUNT">Talent Hunt</option>
              <option value="INVESTOR_PITCH">Investor Showcase</option>
              <option value="ANNOUNCEMENT">Announcement</option>
              <option value="BEHIND_THE_SCENES">Behind the Scenes</option>
            </select>
          </div>
        </div>
        <div id="casting-posts-list" class="ew-cp-posts-grid"></div>
      </div>
    `;

    bindFormEvents();
    renderPostsList();
  }

  function bindFormEvents() {
    const allBox = document.getElementById('cp-target-all');
    const roleBoxes = Array.from(document.querySelectorAll('.cp-target-role'));
    allBox?.addEventListener('change', () => {
      roleBoxes.forEach((cb) => { cb.checked = allBox.checked; });
    });
    roleBoxes.forEach((cb) => cb.addEventListener('change', () => {
      if (allBox) allBox.checked = roleBoxes.every((b) => b.checked);
    }));

    document.getElementById('cp-filter-q')?.addEventListener('input', renderPostsList);
    document.getElementById('cp-filter-cat')?.addEventListener('change', renderPostsList);

    const updatePosterQuotaHint = () => {
      const qEl = document.getElementById('cp-poster-quota');
      if (!qEl) return;
      const cat = String(document.getElementById('cp-category')?.value || '').toUpperCase();
      const pType = String(document.getElementById('cp-type')?.value || '').toUpperCase();
      const isPoster = cat === 'MOVIE_POSTER' || pType === 'POSTER';
      if (!isPoster) {
        qEl.textContent = '';
        return;
      }
      const projId = document.getElementById('cp-project-id')?.value || '';
      const titleVal = (document.getElementById('cp-title')?.value || '').trim().toLowerCase();
      const used = (cpState.posts || []).filter((p) => {
        if (cpState.editingPostId && Number(p.id) === Number(cpState.editingPostId)) return false;
        const pIsPoster = String(p.category || '').toUpperCase() === 'MOVIE_POSTER' || String(p.postType || '').toUpperCase() === 'POSTER';
        if (!pIsPoster) return false;
        if (projId) return String(p.projectId || '') === String(projId);
        return !p.projectId && titleVal && String(p.title || '').trim().toLowerCase() === titleVal;
      }).length;
      qEl.style.color = used >= 3 ? '#be123c' : '#0f766e';
      qEl.textContent = `🎬 Movie Posters used for this movie: ${used} / 3${used >= 3 ? ' (Limit reached — delete an existing poster first)' : ''}`;
    };
    document.getElementById('cp-category')?.addEventListener('change', updatePosterQuotaHint);
    document.getElementById('cp-type')?.addEventListener('change', updatePosterQuotaHint);
    document.getElementById('cp-title')?.addEventListener('input', updatePosterQuotaHint);
    document.getElementById('cp-project-id')?.addEventListener('change', updatePosterQuotaHint);
    updatePosterQuotaHint();

    document.getElementById('cp-autofill-studio-btn')?.addEventListener('click', () => {
      const c = cpState.company || {};
      const cityEl = document.getElementById('cp-city');
      const talentEl = document.getElementById('cp-talent-sought');
      const linkEl = document.getElementById('cp-cta-link');
      const tagsEl = document.getElementById('cp-tags');
      const descEl = document.getElementById('cp-desc');
      const titleEl = document.getElementById('cp-title');
      if (cityEl) cityEl.value = [c.city, c.state].filter(Boolean).join(', ');
      if (talentEl) talentEl.value = c.talentSought || '';
      if (linkEl && c.website) linkEl.value = c.website;
      if (tagsEl) tagsEl.value = buildSuggestedTags(c);
      if (titleEl && !titleEl.value.trim()) {
        titleEl.value = `${c.companyName || 'Studio'} — Open Casting & Talent Call`;
      }
      if (descEl && !descEl.value.trim() && c.companyDescription) {
        descEl.value = c.companyDescription;
      }
      EW.toast('Studio details filled from your Casting Company profile.');
    });

    document.getElementById('cp-project-id')?.addEventListener('change', (ev) => {
      const opt = ev.target.selectedOptions?.[0];
      if (!opt || !opt.value) return;
      const titleEl = document.getElementById('cp-title');
      const cityEl = document.getElementById('cp-city');
      const talentEl = document.getElementById('cp-talent-sought');
      const descEl = document.getElementById('cp-desc');
      const ctaEl = document.getElementById('cp-cta-label');
      if (titleEl && !titleEl.value.trim()) titleEl.value = `${opt.dataset.title || 'Project'} — Casting Call`;
      if (cityEl && opt.dataset.city) cityEl.value = opt.dataset.city;
      if (talentEl && opt.dataset.cat) talentEl.value = opt.dataset.cat;
      if (descEl && !descEl.value.trim() && opt.dataset.desc) descEl.value = opt.dataset.desc;
      if (ctaEl && !ctaEl.value.trim()) ctaEl.value = 'Apply for Role';
    });

    document.getElementById('cp-cancel-edit-btn')?.addEventListener('click', () => {
      cpState.editingPostId = null;
      render();
    });

    document.getElementById('cp-preview-btn')?.addEventListener('click', () => {
      const c = cpState.company || {};
      const editingPost = cpState.editingPostId
        ? (cpState.posts || []).find(x => Number(x.id) === Number(cpState.editingPostId))
        : null;
      const bgFile = document.getElementById('cp-bg-image')?.files?.[0];
      const mediaFile = document.getElementById('cp-media')?.files?.[0];
      const videoLink = document.getElementById('cp-video-url')?.value.trim() || '';
      const bgUrl = bgFile ? URL.createObjectURL(bgFile) : (editingPost?.backgroundImageUrl || null);
      const mediaUrl = mediaFile ? URL.createObjectURL(mediaFile) : (videoLink || editingPost?.mediaUrl || null);
      const isVideo = Boolean((mediaFile && mediaFile.type.startsWith('video/'))
        || (!mediaFile && videoLink && /mp4|webm|mov|youtube|youtu\.be|vimeo/i.test(videoLink))
        || (!mediaFile && !videoLink && editingPost?.isVideo));
      const selectedTargets = allBox?.checked
        ? 'ALL'
        : (roleBoxes.filter((b) => b.checked).map((b) => b.value).join(',') || 'ALL');
      const projSel = document.getElementById('cp-project-id');
      const projOpt = projSel?.selectedOptions?.[0];
      const previewPost = {
        title: document.getElementById('cp-title')?.value.trim() || 'Casting Studio Post Preview',
        category: document.getElementById('cp-category')?.value || 'CASTING_CALL',
        postType: document.getElementById('cp-type')?.value || 'ANNOUNCEMENT',
        city: document.getElementById('cp-city')?.value.trim() || '',
        postDate: document.getElementById('cp-date')?.value || '',
        talentSought: document.getElementById('cp-talent-sought')?.value.trim() || '',
        projectTitle: (projOpt && projOpt.value) ? (projOpt.dataset.title || '') : '',
        tags: document.getElementById('cp-tags')?.value.trim() || '',
        ctaLabel: document.getElementById('cp-cta-label')?.value.trim() || '',
        ctaLink: document.getElementById('cp-cta-link')?.value.trim() || '',
        description: document.getElementById('cp-desc')?.value.trim() || 'Your casting announcement will appear here with crisp contrast over your poster backdrop.',
        pinned: Boolean(document.getElementById('cp-pin')?.checked),
        broadcasted: Boolean(document.getElementById('cp-broadcast')?.checked),
        targetDashboards: selectedTargets,
        notifiedCount: 0,
        companyName: c.companyName || 'Casting Studio',
        organizationType: c.organizationType || '',
        verifiedBadge: Boolean(c.verifiedBadge),
        likesCount: 0,
        avgRating: 5.0,
        ratingCount: 1,
        comments: [],
        mediaUrl,
        isVideo,
        backgroundImageUrl: bgUrl
      };
      const bgStyle = bgUrl ? `style="background-image:url('${bgUrl.replace(/'/g, "%27")}');"` : '';
      document.getElementById('am-title').textContent = '👁 Promotional Casting Post Card Preview';
      document.getElementById('am-body').innerHTML = `
        <div style="display:grid;gap:12px;">
          <article class="ew-promo-post-card ${bgUrl ? '' : 'no-bg'}" ${bgStyle}>
            ${buildPromoPostCardInnerHtml(previewPost, true)}
          </article>
          <div style="font-size:12px;color:#64748b;">This is how your casting post card will appear in your Casting Dashboard and across selected target dashboards.</div>
        </div>`;
      document.getElementById('artist-modal').classList.add('open');
    });

    document.getElementById('casting-post-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      try {
        const selectedTargets = allBox?.checked
          ? 'ALL'
          : roleBoxes.filter((b) => b.checked).map((b) => b.value).join(',');
        const projVal = document.getElementById('cp-project-id')?.value || '';
        const isEditing = Boolean(cpState.editingPostId);
        const url = isEditing
          ? `/api/dashboard/casting-posts/${cpState.editingPostId}`
          : '/api/dashboard/casting-posts';
        const saved = await EW.api(url, {
          method: isEditing ? 'PUT' : 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            title: document.getElementById('cp-title').value,
            category: document.getElementById('cp-category')?.value || 'CASTING_CALL',
            postType: document.getElementById('cp-type')?.value || 'ANNOUNCEMENT',
            city: document.getElementById('cp-city')?.value || '',
            postDate: document.getElementById('cp-date')?.value || '',
            tags: document.getElementById('cp-tags')?.value || '',
            projectId: projVal ? Number(projVal) : null,
            talentSought: document.getElementById('cp-talent-sought')?.value || '',
            ctaLabel: document.getElementById('cp-cta-label')?.value || '',
            ctaLink: document.getElementById('cp-cta-link')?.value || '',
            targetDashboards: selectedTargets || 'ALL',
            broadcastToAll: Boolean(document.getElementById('cp-broadcast')?.checked),
            pinned: Boolean(document.getElementById('cp-pin')?.checked),
            videoUrl: document.getElementById('cp-video-url')?.value.trim() || '',
            description: document.getElementById('cp-desc').value
          })
        });
        const postId = saved?.id || cpState.editingPostId;
        const mediaFile = document.getElementById('cp-media')?.files?.[0];
        if (mediaFile && postId) {
          const fd = new FormData();
          fd.append('file', mediaFile);
          await EW.api(`/api/dashboard/casting-posts/${postId}/media`, { method: 'POST', body: fd });
        }
        const bgFile = document.getElementById('cp-bg-image')?.files?.[0];
        if (bgFile && postId) {
          const fdBg = new FormData();
          fdBg.append('file', bgFile);
          await EW.api(`/api/dashboard/casting-posts/${postId}/background`, { method: 'POST', body: fdBg });
        }
        const sentN = Number(saved?.notifiedCount || 0);
        if (isEditing) {
          EW.toast('Casting post updated successfully!');
        } else {
          EW.toast(saved?.broadcasted ? `Casting post published & sent to ${sentN} dashboard user(s)!` : 'Casting post published.');
        }
        cpState.editingPostId = null;
        await render();
      } catch (err) { EW.toast(err.message, 'error'); }
    });
  }

  window.EW_CASTING_POSTS = { render, reloadPostsOnly };
})();
