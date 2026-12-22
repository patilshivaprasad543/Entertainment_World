window.EWCastingShowcase = (() => {
  const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  }[c]));

  async function api(url, options = {}) {
    const res = await fetch(url, { credentials: 'same-origin', ...options });
    const ct = res.headers.get('content-type') || '';
    const data = ct.includes('application/json') ? await res.json().catch(() => ({})) : {};
    if (!res.ok) throw new Error(data.error || data.message || `Request failed (${res.status})`);
    return data;
  }

  async function fetchStudios() {
    return api('/api/workflow/casting-studios');
  }

  function ensureModalRoot() {
    if (document.getElementById('ew-studio-profile-modal')) return;

    const style = document.createElement('style');
    style.textContent = `
      .ew-cs-backdrop { position: fixed; inset: 0; background: rgba(12,11,18,0.72); z-index: 9999; display: grid; place-items: center; padding: 18px; }
      .ew-cs-backdrop[hidden] { display: none; }
      .ew-cs-modal { width: 100%; max-width: 880px; max-height: 90vh; overflow-y: auto; background: #fff; color: #16151f; border-radius: 20px; padding: 24px; box-shadow: 0 24px 60px rgba(0,0,0,0.35); position: relative; font-family: inherit; }
      .ew-cs-close { position: sticky; float: right; top: 0; border: 1px solid #e4ddd2; background: #faf7f2; color: #16151f; border-radius: 999px; width: 32px; height: 32px; font-weight: 800; cursor: pointer; }
      .ew-cs-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(290px, 1fr)); gap: 14px; }
      .ew-cs-card { background: #fff; color: #16151f; border: 1px solid #e7e1d7; border-radius: 16px; padding: 16px; display: flex; flex-direction: column; gap: 10px; box-shadow: 0 4px 14px rgba(17,16,24,0.05); }
      .ew-cs-head { display: flex; gap: 12px; align-items: center; }
      .ew-cs-logo { width: 52px; height: 52px; border-radius: 12px; object-fit: cover; border: 1px solid #e7e1d7; background: #181722; flex-shrink: 0; }
      .ew-cs-tick { display: inline-flex; align-items: center; justify-content: center; width: 18px; height: 18px; border-radius: 50%; background: #2563eb; color: #fff; font-size: 0.7rem; font-weight: 800; }
      .ew-cs-pill { display: inline-block; padding: 3px 9px; border-radius: 999px; font-size: 0.72rem; font-weight: 700; background: #faf5eb; color: #8c2d19; border: 1px solid #eadcc5; }
      .ew-cs-reel-row { display: grid; grid-template-columns: repeat(auto-fill, minmax(170px, 1fr)); gap: 10px; }
      .ew-cs-reel { border: 1px solid #e7e1d7; border-radius: 12px; overflow: hidden; cursor: pointer; background: #faf7f2; text-align: left; padding: 0; font-family: inherit; }
      .ew-cs-reel-thumb { position: relative; height: 96px; background: #14131b; display: grid; place-items: center; }
      .ew-cs-reel-thumb img { width: 100%; height: 100%; object-fit: cover; opacity: 0.85; }
      .ew-cs-play { position: absolute; width: 34px; height: 34px; border-radius: 50%; background: #b21e3a; color: #fff; display: grid; place-items: center; font-size: 0.82rem; }
      .ew-cs-btn-pri { background: #b21e3a; color: #fff; border: none; border-radius: 10px; padding: 8px 13px; font-weight: 700; font-size: 0.82rem; cursor: pointer; }
      .ew-cs-btn-sec { background: #faf7f2; color: #16151f; border: 1px solid #ddd6ca; border-radius: 10px; padding: 8px 13px; font-weight: 700; font-size: 0.82rem; cursor: pointer; }
      .ew-cs-req { border: 1px solid #e7e1d7; border-radius: 12px; padding: 12px; background: #fdfbf7; }
    `;
    document.head.appendChild(style);

    const wrap = document.createElement('div');
    wrap.id = 'ew-studio-profile-modal';
    wrap.className = 'ew-cs-backdrop';
    wrap.hidden = true;
    wrap.innerHTML = `<div class="ew-cs-modal"><button type="button" class="ew-cs-close" aria-label="Close">×</button><div id="ew-cs-modal-content"></div></div>`;
    wrap.querySelector('.ew-cs-close').addEventListener('click', closeModal);
    wrap.addEventListener('click', (e) => { if (e.target === wrap) closeModal(); });
    document.body.appendChild(wrap);
  }

  function closeModal() {
    const m = document.getElementById('ew-studio-profile-modal');
    if (!m) return;
    m.querySelectorAll('video').forEach((v) => v.pause());
    m.hidden = true;
  }

  function buildMediaPreviewHtml(movie) {
    const url = String(movie.url || '').trim();
    const thumb = String(movie.thumb || '').trim();
    const isDirect = /\.(mp4|webm|ogg|mov)(\?.*)?$/i.test(url) || url.startsWith('/uploads/');
    if (url && isDirect) {
      return `<video controls autoplay style="width:100%;max-height:360px;border-radius:12px;background:#000;" src="${esc(url)}"></video>`;
    }
    if (url) {
      return `<div style="padding:14px;border-radius:12px;background:#faf7f2;border:1px solid #e7e1d7;">
        ${thumb ? `<img src="${esc(thumb)}" style="width:100%;max-height:240px;object-fit:cover;border-radius:10px;margin-bottom:10px;">` : ''}
        <a href="${esc(url)}" target="_blank" rel="noopener noreferrer" class="ew-cs-btn-pri" style="text-decoration:none;display:inline-block;">Watch / Open Reel Link ↗</a>
      </div>`;
    }
    if (thumb) {
      return `<img src="${esc(thumb)}" style="width:100%;max-height:340px;object-fit:cover;border-radius:12px;">`;
    }
    return `<p style="color:#666;">No media attached.</p>`;
  }

  function openMoviePreview(movie, studio) {
    ensureModalRoot();
    const body = document.getElementById('ew-cs-modal-content');
    body.innerHTML = `
      <div style="margin-bottom:10px;">
        <span class="ew-cs-pill">${esc(movie.category || 'Movie / Reel')}</span>
        ${studio ? `<span style="margin-left:8px;font-size:0.84rem;color:#666;">By <strong>${esc(studio.companyName)}</strong></span>` : ''}
        <h2 style="margin:6px 0 4px;">${esc(movie.title || 'Studio Showreel')}</h2>
        ${movie.releaseYear ? `<div style="font-size:0.84rem;color:#666;">${esc(movie.releaseYear)}</div>` : ''}
      </div>
      ${buildMediaPreviewHtml(movie)}
      ${movie.description ? `<p style="margin-top:12px;font-size:0.9rem;color:#333;">${esc(movie.description)}</p>` : ''}
      ${studio ? `<div style="margin-top:14px;"><button type="button" id="ew-cs-back-studio" class="ew-cs-btn-sec">← View Full Studio Profile (${esc(studio.companyName)})</button></div>` : ''}
    `;
    if (studio) {
      body.querySelector('#ew-cs-back-studio')?.addEventListener('click', () => openStudioProfile(studio));
    }
    document.getElementById('ew-studio-profile-modal').hidden = false;
  }

  let lastOptions = {};

  function openStudioProfile(studio, options = lastOptions) {
    lastOptions = options || {};
    ensureModalRoot();
    const appliedIds = options?.appliedProjectIds || new Set();
    const allowApply = Boolean(options?.allowApply);
    const movies = studio.moviesAndReels || [];
    const reqs = studio.openRequirements || [];
    const photos = studio.portfolioPhotos || [];
    const logo = studio.companyLogoPath || '/assets/images/hero-spotlight.jpg';

    const body = document.getElementById('ew-cs-modal-content');
    body.innerHTML = `
      <div class="ew-cs-head" style="margin-bottom:14px;padding-right:36px;">
        <img src="${esc(logo)}" class="ew-cs-logo" style="width:68px;height:68px;" alt="Studio Logo">
        <div>
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
            <h2 style="margin:0;">${esc(studio.companyName)}</h2>
            ${studio.verifiedBadge ? `<span class="ew-cs-tick" title="${esc(studio.verifiedBadgeText || (options?.requesterType === 'PRODUCTION_HOUSE' || studio.requesterTypeLabel === 'Production Company' ? 'Verified Production Company' : 'Verified Casting Studio'))}">✓</span>` : ''}
            <span class="ew-cs-pill">${esc(studio.organizationType || (options?.requesterType === 'PRODUCTION_HOUSE' || studio.requesterTypeLabel === 'Production Company' ? 'Production Company' : 'Casting Studio'))}</span>
          </div>
          <div style="font-size:0.86rem;color:#555;margin-top:4px;">
            📍 ${esc(studio.city || '')}${studio.state ? ', ' + esc(studio.state) : ''}${studio.companyAddress ? ' · ' + esc(studio.companyAddress) : ''} · Rep: ${esc(studio.representativeName || '')}
            ${studio.yearEstablished ? ` · Est. ${esc(studio.yearEstablished)}` : ''}
          </div>
          <div style="font-size:0.82rem;color:#666;margin-top:3px;">
            ✉️ ${esc(studio.companyEmail || '')} · 📞 ${esc(studio.contactNumber || '')}
            ${studio.website ? ` · <a href="${esc(studio.website)}" target="_blank" rel="noopener noreferrer" style="color:#b21e3a;">Website ↗</a>` : ''}
          </div>
        </div>
      </div>

      ${studio.companyDescription ? `<p style="font-size:0.92rem;line-height:1.5;margin:0 0 10px;">${esc(studio.companyDescription)}</p>` : ''}
      ${studio.projectTypesInterest ? `<div style="font-size:0.84rem;color:#555;margin-bottom:6px;"><strong>Project Types:</strong> ${esc(studio.projectTypesInterest)}</div>` : ''}
      ${studio.talentSought ? `<div style="font-size:0.84rem;color:#555;margin-bottom:14px;"><strong>Looking For:</strong> ${esc(studio.talentSought)}</div>` : ''}

      <div id="ew-cs-inline-player" style="margin-bottom:14px;" hidden></div>

      <h3 style="margin:14px 0 8px;">Movies, Reels &amp; Showreels (${movies.length})</h3>
      <div class="ew-cs-reel-row" style="margin-bottom:16px;">
        ${movies.length ? movies.map((mv, idx) => `
          <button type="button" class="ew-cs-reel" data-mv-idx="${idx}">
            <div class="ew-cs-reel-thumb">
              ${mv.thumb ? `<img src="${esc(mv.thumb)}" alt="">` : ''}
              <span class="ew-cs-play">▶</span>
            </div>
            <div style="padding:8px 10px;">
              <span class="ew-cs-pill" style="font-size:0.65rem;">${esc(mv.category || 'Movie')}</span>
              <div style="font-weight:700;font-size:0.82rem;margin-top:4px;">${esc(mv.title)}${mv.releaseYear ? ' (' + esc(mv.releaseYear) + ')' : ''}</div>
            </div>
          </button>
        `).join('') : '<p style="font-size:0.84rem;color:#666;">No movies or reels uploaded by this studio yet.</p>'}
      </div>

      ${photos.length ? `
        <h3 style="margin:10px 0 8px;">Studio Posters &amp; Photos (${photos.length})</h3>
        <div style="display:flex;gap:8px;overflow-x:auto;padding-bottom:6px;margin-bottom:14px;">
          ${photos.map((ph) => `<img src="${esc(ph)}" style="width:88px;height:88px;object-fit:cover;border-radius:10px;border:1px solid #e7e1d7;flex-shrink:0;">`).join('')}
        </div>` : ''}

      <h3 style="margin:14px 0 8px;">Active Casting Requirements (${reqs.length})</h3>
      <div style="display:flex;flex-direction:column;gap:10px;">
        ${reqs.length ? reqs.map((req) => {
          const isApplied = appliedIds.has(String(req.backendProjectId));
          return `
            <div class="ew-cs-req">
              <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:10px;flex-wrap:wrap;">
                <div>
                  <span class="ew-cs-pill">${esc(req.category || 'Talent')} · ${esc(req.projectType || 'Casting Call')}</span>
                  <h4 style="margin:6px 0 3px;">${esc(req.title)}</h4>
                  <div style="font-size:0.82rem;color:#555;">
                    📍 ${esc(req.location || 'India')} · ${esc(req.language || '')} · ${esc(req.targetGender || 'Any')} (${esc(req.ageRange || 'Open')}) · ${esc(req.budget || 'Paid')}
                  </div>
                </div>
                ${allowApply ? `
                  <button type="button" class="${isApplied ? 'ew-cs-btn-sec' : 'ew-cs-btn-pri'} ew-cs-apply-btn"
                    data-proj-id="${req.backendProjectId}" data-role="${esc(req.roleName || req.category)}"
                    ${isApplied ? 'disabled' : ''}>
                    ${isApplied ? 'Applied ✓' : 'Apply Now'}
                  </button>` : ''}
              </div>
              ${req.description ? `<p style="margin:8px 0 0;font-size:0.85rem;color:#333;">${esc(req.description)}</p>` : ''}
              ${req.auditionDate || req.lastDateToApply ? `<div style="margin-top:6px;font-size:0.78rem;color:#666;">Audition: ${esc(req.auditionType || 'Online')} ${req.auditionDate || ''} ${req.lastDateToApply ? '· Deadline: ' + esc(req.lastDateToApply) : ''}</div>` : ''}
            </div>`;
        }).join('') : '<p style="font-size:0.84rem;color:#666;">No active casting requirements posted right now.</p>'}
      </div>
    `;

    body.querySelectorAll('[data-mv-idx]').forEach((el) => {
      el.addEventListener('click', () => {
        const mv = movies[Number(el.dataset.mvIdx)];
        if (!mv) return;
        const player = body.querySelector('#ew-cs-inline-player');
        player.hidden = false;
        player.innerHTML = `
          <div style="padding:12px;border-radius:14px;background:#faf7f2;border:1px solid #e7e1d7;">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
              <strong>Now Playing: ${esc(mv.title)} (${esc(mv.category || 'Reel')})</strong>
              <button type="button" id="ew-cs-hide-player" class="ew-cs-btn-sec" style="padding:3px 9px;font-size:0.74rem;">Hide</button>
            </div>
            ${buildMediaPreviewHtml(mv)}
            ${mv.description ? `<p style="margin:8px 0 0;font-size:0.84rem;">${esc(mv.description)}</p>` : ''}
          </div>`;
        player.querySelector('#ew-cs-hide-player')?.addEventListener('click', () => {
          player.querySelectorAll('video').forEach((v) => v.pause());
          player.hidden = true;
        });
        player.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
      });
    });

    body.querySelectorAll('.ew-cs-apply-btn').forEach((btn) => {
      btn.addEventListener('click', async () => {
        btn.disabled = true;
        try {
          await api('/api/workflow/professional/apply', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              projectId: Number(btn.dataset.projId),
              roleName: btn.dataset.role || 'Talent'
            })
          });
          appliedIds.add(String(btn.dataset.projId));
          btn.textContent = 'Applied ✓';
          btn.className = 'ew-cs-btn-sec ew-cs-apply-btn';
          if (typeof options?.onApplied === 'function') {
            await options.onApplied();
          }
        } catch (err) {
          btn.disabled = false;
          alert(err.message);
        }
      });
    });

    document.getElementById('ew-studio-profile-modal').hidden = false;
  }

  async function fetchProductionCompanies() {
    return api('/api/workflow/production-companies');
  }

  async function openStudioProfileById(companyId, options = {}) {
    ensureModalRoot();
    const studio = await api(`/api/workflow/casting-studios/${encodeURIComponent(companyId)}`);
    openStudioProfile(studio, options);
  }

  async function openProductionCompanyProfileById(companyId, options = {}) {
    ensureModalRoot();
    const company = await api(`/api/workflow/production-companies/${encodeURIComponent(companyId)}`);
    openStudioProfile(company, { ...options, requesterType: 'PRODUCTION_HOUSE' });
  }

  async function renderDirectoryGrid(container, options = {}) {
    if (!container) return;
    lastOptions = options || {};
    ensureModalRoot();
    const isProd = options.requesterType === 'PRODUCTION_HOUSE';
    try {
      const studios = isProd ? await fetchProductionCompanies(Boolean(options.forceRefresh)) : await fetchStudios(Boolean(options.forceRefresh));
      const q = String(options.searchQuery || '').trim().toLowerCase();
      let filtered = studios.filter((s) => !q || [
        s.companyName, s.city, s.state, s.organizationType, s.companyDescription, s.talentSought,
        ...(s.moviesAndReels || []).map((m) => m.title + ' ' + m.category),
        ...(s.openRequirements || []).map((r) => r.title + ' ' + r.category)
      ].join(' ').toLowerCase().includes(q));

      if (options.limit && options.limit > 0) {
        filtered = filtered.slice(0, options.limit);
      }

      if (!filtered.length) {
        const fallbackEmpty = isProd
          ? 'No verified production companies, projects, or showreels posted yet.'
          : 'No verified casting studios, movies, or requirements posted yet.';
        container.innerHTML = `<div style="padding:18px;border:1px dashed #ddd6ca;border-radius:14px;color:#666;background:#faf7f2;">${esc(options.emptyMessage || fallbackEmpty)}</div>`;
        return;
      }

      const grid = document.createElement('div');
      grid.className = 'ew-cs-grid';

      filtered.forEach((studio) => {
        const card = document.createElement('article');
        card.className = 'ew-cs-card';
        const movies = studio.moviesAndReels || [];
        const reqs = studio.openRequirements || [];
        const logo = studio.companyLogoPath || '/assets/images/hero-spotlight.jpg';
        const verifiedTitle = studio.verifiedBadgeText || (isProd ? 'Verified Production Company' : 'Verified Casting Company');
        const orgLabel = studio.organizationType || (isProd ? 'Production Company' : 'Casting Studio');
        const secondBadgeLabel = isProd ? 'Projects' : 'Requirements';
        const latestPrefix = isProd ? 'Latest Project:' : 'Latest Call:';
        const ctaLabel = isProd ? 'Explore Production Company &amp; Reels →' : 'Explore About Company &amp; Reels →';

        card.innerHTML = `
          <div class="ew-cs-head">
            <img src="${esc(logo)}" class="ew-cs-logo" alt="${esc(orgLabel)} Logo">
            <div style="min-width:0;">
              <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;">
                <strong style="font-size:0.98rem;">${esc(studio.companyName)}</strong>
                ${studio.verifiedBadge ? `<span class="ew-cs-tick" title="${esc(verifiedTitle)}">✓</span>` : ''}
              </div>
              <div style="font-size:0.78rem;color:#666;">${esc(orgLabel)} · ${esc(studio.city || 'India')}</div>
              <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:4px;">
                <span class="ew-cs-pill">${movies.length} Movies/Reels</span>
                <span class="ew-cs-pill">${reqs.length} ${secondBadgeLabel}</span>
              </div>
            </div>
          </div>
          ${studio.companyDescription ? `<p style="margin:0;font-size:0.83rem;color:#444;">${esc(studio.companyDescription.slice(0, 140))}${studio.companyDescription.length > 140 ? '...' : ''}</p>` : ''}
          ${movies.length ? `
            <div style="display:grid;grid-template-columns:repeat(2,1fr);gap:8px;">
              ${movies.slice(0, 2).map((mv, idx) => `
                <button type="button" class="ew-cs-reel" data-card-mv="${idx}">
                  <div class="ew-cs-reel-thumb" style="height:70px;">
                    ${mv.thumb ? `<img src="${esc(mv.thumb)}" alt="">` : ''}
                    <span class="ew-cs-play" style="width:28px;height:28px;font-size:0.72rem;">▶</span>
                  </div>
                  <div style="padding:5px 7px;font-size:0.74rem;font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(mv.title)}</div>
                </button>`).join('')}
            </div>` : ''}
          ${reqs.length ? `
            <div style="padding:8px 10px;border-radius:10px;background:#faf7f2;font-size:0.78rem;border:1px solid #eee5d8;">
              <strong>${latestPrefix}</strong> ${esc(reqs[0].title)} (${esc(reqs[0].category || reqs[0].projectType || '')})
            </div>` : ''}
          <div style="margin-top:auto;display:flex;gap:8px;">
            <button type="button" class="ew-cs-btn-pri ew-cs-open-btn" style="flex:1;">${ctaLabel}</button>
          </div>
        `;

        card.querySelector('.ew-cs-open-btn').addEventListener('click', () => openStudioProfile(studio, { ...options, requesterType: isProd ? 'PRODUCTION_HOUSE' : 'CASTING' }));
        card.querySelectorAll('[data-card-mv]').forEach((btn) => {
          btn.addEventListener('click', () => openMoviePreview(movies[Number(btn.dataset.cardMv)], studio));
        });
        grid.appendChild(card);
      });

      container.innerHTML = '';
      container.appendChild(grid);
    } catch (err) {
      container.innerHTML = `<div style="padding:14px;color:#8c2d19;font-size:0.86rem;">Unable to load ${isProd ? 'production companies' : 'casting studios'}: ${esc(err.message)}</div>`;
    }
  }

  async function renderStudiosGrid(container, options = {}) {
    return renderDirectoryGrid(container, { ...options, requesterType: options?.requesterType || 'CASTING' });
  }

  async function renderProductionCompaniesGrid(container, options = {}) {
    return renderDirectoryGrid(container, { ...options, requesterType: 'PRODUCTION_HOUSE' });
  }

  return { fetchStudios, fetchProductionCompanies, renderStudiosGrid, renderProductionCompaniesGrid, openStudioProfile, openStudioProfileById, openProductionCompanyProfileById, openMoviePreview, closeModal };
})();
