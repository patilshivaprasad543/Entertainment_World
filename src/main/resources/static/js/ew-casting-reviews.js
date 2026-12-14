/**
 * Website Reviews Submodule for Existing Casting Companies.
 * Allows logged-in Casting Companies to post, edit, publish/hide, and delete
 * reviews about the Entertainment World platform, which are displayed live on
 * /dashboards/casting.html#casting-company-reviews for new registering customers.
 */
(() => {
  const crState = {
    workspace: null,
    editingReviewId: null
  };

  const esc = (v) => window.EW ? EW.esc(v) : String(v ?? '').replace(/[&<>"']/g, c => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  }[c]));

  function renderStars(n) {
    const count = Math.max(0, Math.min(5, Number(n || 0)));
    return '★'.repeat(count) + '☆'.repeat(5 - count);
  }

  function startEditReview(r) {
    crState.editingReviewId = r.id;
    const heading = document.getElementById('cr-form-heading');
    const submitBtn = document.getElementById('cr-submit-btn');
    const cancelBtn = document.getElementById('cr-cancel-edit-btn');
    if (heading) heading.textContent = '✏️ Edit Your Website Review';
    if (submitBtn) submitBtn.textContent = 'Update Review';
    if (cancelBtn) cancelBtn.style.display = 'inline-flex';

    document.getElementById('cr-rating').value = String(r.rating || 5);
    document.getElementById('cr-highlight').value = r.highlightCategory || 'Overall Platform';
    document.getElementById('cr-headline').value = r.headline || '';
    document.getElementById('cr-text').value = r.reviewText || '';
    document.getElementById('cr-published').checked = r.published !== false;
    document.getElementById('cr-form-card')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    EW.toast('Editing your website review — update the fields above and save.');
  }

  function renderMyReviews() {
    const el = document.getElementById('cr-my-reviews-list');
    if (!el) return;
    const list = crState.workspace?.myReviews || [];
    if (!list.length) {
      el.innerHTML = `<div style="padding:22px;text-align:center;color:var(--text-muted);background:#FAF7F2;border-radius:14px;border:1px solid var(--border-light);">You haven't posted a review about Entertainment World yet. Share your experience above so new studios see it on the registration page!</div>`;
      return;
    }

    el.innerHTML = list.map(r => `
      <article class="card" style="padding:18px;border:1px solid var(--border-light);background:${r.published ? '#fff' : '#FAF8F5'};">
        <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:10px;flex-wrap:wrap;margin-bottom:8px;">
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
            <span style="color:#D97706;font-size:1.05rem;font-weight:800;">${renderStars(r.rating)}</span>
            <span class="badge badge-neutral" style="font-size:0.7rem;">${esc(r.highlightCategory || 'Overall Platform')}</span>
            <span class="badge ${r.published ? 'badge-approved' : 'badge-pending'}" style="font-size:0.7rem;">
              ${r.published ? 'Visible on Registration Page' : 'Hidden'}
            </span>
          </div>
          <span style="font-size:0.78rem;color:var(--text-muted);">${r.createdAt ? new Date(r.createdAt).toLocaleDateString() : ''}</span>
        </div>
        ${r.headline ? `<div style="font-weight:800;margin-bottom:4px;color:var(--bg-obsidian);">${esc(r.headline)}</div>` : ''}
        <p style="margin:0 0 12px;font-size:0.9rem;color:var(--text-body);line-height:1.5;">“${esc(r.reviewText)}”</p>
        <div style="display:flex;gap:8px;flex-wrap:wrap;padding-top:10px;border-top:1px solid var(--border-light);">
          <button type="button" class="btn btn-outline-dark btn-sm cr-edit-btn" data-id="${r.id}">✏️ Edit</button>
          <button type="button" class="btn btn-outline-dark btn-sm cr-pub-btn" data-id="${r.id}">${r.published ? 'Hide from Registration Page' : 'Show on Registration Page'}</button>
          <button type="button" class="btn btn-sm cr-del-btn" data-id="${r.id}" style="background:#dc2626;color:#fff;border:none;">Delete</button>
        </div>
      </article>
    `).join('');

    el.querySelectorAll('.cr-edit-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        const rev = list.find(x => Number(x.id) === Number(btn.dataset.id));
        if (rev) startEditReview(rev);
      });
    });

    el.querySelectorAll('.cr-pub-btn').forEach(btn => {
      btn.addEventListener('click', async () => {
        try {
          await EW.api(`/api/dashboard/company-reviews/${btn.dataset.id}/publish`, { method: 'PATCH' });
          EW.toast('Visibility updated on the Casting Registration page.');
          await reloadWorkspace();
        } catch (err) { EW.toast(err.message, 'error'); }
      });
    });

    el.querySelectorAll('.cr-del-btn').forEach(btn => {
      btn.addEventListener('click', async () => {
        try {
          await EW.api(`/api/dashboard/company-reviews/${btn.dataset.id}`, { method: 'DELETE' });
          EW.toast('Review deleted.');
          await reloadWorkspace();
        } catch (err) { EW.toast(err.message, 'error'); }
      });
    });
  }

  function renderPublicReviewsFeed() {
    const el = document.getElementById('cr-public-feed');
    if (!el) return;
    const list = crState.workspace?.publicReviews || [];
    if (!list.length) {
      el.innerHTML = `<div style="color:var(--text-muted);font-size:0.88rem;">No public Casting Company reviews posted yet.</div>`;
      return;
    }
    el.innerHTML = list.map(r => `
      <div style="padding:14px;border:1px solid var(--border-light);border-radius:14px;background:#FAF8F5;">
        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:4px;">
          <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;">
            <strong style="font-size:0.92rem;">${esc(r.companyName)}</strong>
            ${r.verifiedBadge ? '<span class="badge badge-approved" style="font-size:0.65rem;">✓ Verified</span>' : ''}
            ${r.city ? `<span style="font-size:0.75rem;color:var(--text-muted);">• ${esc(r.city)}</span>` : ''}
          </div>
          <span style="color:#D97706;font-weight:800;font-size:0.9rem;">${renderStars(r.rating)}</span>
        </div>
        ${r.headline ? `<div style="font-weight:700;font-size:0.88rem;margin-bottom:3px;">${esc(r.headline)}</div>` : ''}
        <div style="font-size:0.86rem;color:var(--text-body);">“${esc(r.reviewText)}”</div>
      </div>
    `).join('');
  }

  async function reloadWorkspace() {
    crState.workspace = await EW.api('/api/dashboard/company-reviews');
    crState.editingReviewId = null;
    const badge = document.getElementById('side-badge-company-reviews');
    if (badge) badge.textContent = crState.workspace.myReviewsCount ?? 0;
    await render(false);
  }

  async function render(fetchFresh = true) {
    crState.editingReviewId = null;
    const view = document.getElementById('dash-view');
    if (fetchFresh || !crState.workspace) {
      view.innerHTML = `<div class="card" style="padding:40px;text-align:center;"><div class="ew-spinner" style="margin:0 auto 10px;"></div><div>Loading Website Reviews...</div></div>`;
      crState.workspace = await EW.api('/api/dashboard/company-reviews');
    }

    const ws = crState.workspace;
    const badge = document.getElementById('side-badge-company-reviews');
    if (badge) badge.textContent = ws.myReviewsCount ?? 0;

    view.innerHTML = `
      <div class="dash-page-head">
        <div>
          <span class="badge badge-showcase" style="margin-bottom:6px;display:inline-block;">CASTING COMPANY FEEDBACK</span>
          <h2>Website Reviews (Casting Companies Reviews)</h2>
          <p class="dash-sub">Share your studio's review about Entertainment World. Published reviews appear on the <strong>Casting Registration page</strong> so new customers can see real feedback from existing studios.</p>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <a href="${esc(ws.landingPageUrl || '/dashboards/casting.html#casting-company-reviews')}" target="_blank" rel="noopener" class="btn btn-outline-dark btn-sm">View on Registration Page ↗</a>
        </div>
      </div>

      <div class="kpi-grid" style="grid-template-columns:repeat(4, minmax(0, 1fr));">
        <div class="kpi-card">
          <div class="kpi-label">Website Rating</div>
          <div class="kpi-val" style="color:#D97706;">★ ${Number(ws.overallAverageRating || 0).toFixed(1)}</div>
          <div class="kpi-sub">Across all casting studios</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">Public Studio Reviews</div>
          <div class="kpi-val">${Number(ws.totalPublicReviews || 0)}</div>
          <div class="kpi-sub">Live on registration page</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">Your Reviews</div>
          <div class="kpi-val">${Number(ws.myReviewsCount || 0)}</div>
          <div class="kpi-sub">${Number(ws.myPublishedCount || 0)} shown publicly</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">Reviewed Studios</div>
          <div class="kpi-val">${Number(ws.reviewedStudiosCount || 0)}</div>
          <div class="kpi-sub">Verified casting companies</div>
        </div>
      </div>

      <div id="cr-form-card" class="card" style="padding:22px;margin-bottom:20px;">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;margin-bottom:14px;">
          <div>
            <h3 id="cr-form-heading" style="margin:0;font-size:1.15rem;">Post Your Review About Entertainment World</h3>
            <div style="font-size:0.84rem;color:var(--text-muted);margin-top:3px;">
              Posting as <strong>${esc(ws.companyName || 'Your Studio')}</strong>${ws.verifiedBadge ? ' ✓' : ''}${ws.city ? ' • ' + esc(ws.city) : ''}
            </div>
          </div>
        </div>

        <form id="cr-website-review-form" style="display:grid;grid-template-columns:1fr 1fr;gap:14px;">
          <div>
            <label class="form-label" for="cr-rating">Your Star Rating *</label>
            <select id="cr-rating" class="form-select" required>
              <option value="5">★★★★★ (5 - Excellent)</option>
              <option value="4">★★★★☆ (4 - Very Good)</option>
              <option value="3">★★★☆☆ (3 - Good)</option>
              <option value="2">★★☆☆☆ (2 - Fair)</option>
              <option value="1">★☆☆☆☆ (1 - Needs Improvement)</option>
            </select>
          </div>
          <div>
            <label class="form-label" for="cr-highlight">What Stood Out Most?</label>
            <select id="cr-highlight" class="form-select">
              <option value="Overall Platform">Overall Platform</option>
              <option value="Talent Discovery">Talent Discovery</option>
              <option value="Audition Workflow">Audition Workflow</option>
              <option value="Project Promotion">Project Promotion</option>
              <option value="Investor & Compliance">Investor &amp; Compliance</option>
              <option value="Support & Verification">Support &amp; Verification</option>
            </select>
          </div>
          <div style="grid-column:1 / -1;">
            <label class="form-label" for="cr-headline">Review Headline</label>
            <input type="text" id="cr-headline" class="form-control" placeholder="e.g. Best platform for discovering verified pan-India talent">
          </div>
          <div style="grid-column:1 / -1;">
            <label class="form-label" for="cr-text">Your Review About This Website *</label>
            <textarea id="cr-text" class="form-textarea" rows="3" required placeholder="Share how Entertainment World helped your casting company discover artists, run auditions, or manage productions..."></textarea>
          </div>
          <div style="grid-column:1 / -1;display:flex;align-items:center;gap:14px;flex-wrap:wrap;">
            <label style="display:flex;align-items:center;gap:6px;font-size:13px;font-weight:600;margin:0;">
              <input type="checkbox" id="cr-published" checked> Show publicly under Casting Companies Reviews on the registration page
            </label>
            <button type="button" id="cr-cancel-edit-btn" class="btn btn-outline-dark btn-sm" style="display:none;">Cancel Edit</button>
            <button type="submit" id="cr-submit-btn" class="btn btn-primary btn-sm">Publish Website Review</button>
          </div>
        </form>
      </div>

      <div class="split-2" style="display:grid;grid-template-columns:1fr 1fr;gap:18px;align-items:start;">
        <div class="card" style="padding:22px;">
          <h3 style="margin:0 0 12px;font-size:1.1rem;">Your Studio's Website Reviews (${Number(ws.myReviewsCount || 0)})</h3>
          <div id="cr-my-reviews-list" style="display:grid;gap:12px;"></div>
        </div>
        <div class="card" style="padding:22px;">
          <h3 style="margin:0 0 12px;font-size:1.1rem;">Live on Casting Registration Page (${Number(ws.totalPublicReviews || 0)})</h3>
          <div id="cr-public-feed" style="display:grid;gap:10px;max-height:460px;overflow-y:auto;"></div>
        </div>
      </div>
    `;

    document.getElementById('cr-cancel-edit-btn')?.addEventListener('click', () => {
      crState.editingReviewId = null;
      render(false);
    });

    document.getElementById('cr-website-review-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      try {
        const isEditing = Boolean(crState.editingReviewId);
        const url = isEditing
          ? `/api/dashboard/company-reviews/${crState.editingReviewId}`
          : '/api/dashboard/company-reviews';
        await EW.api(url, {
          method: isEditing ? 'PUT' : 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            rating: Number(document.getElementById('cr-rating').value),
            highlightCategory: document.getElementById('cr-highlight').value,
            headline: document.getElementById('cr-headline').value,
            reviewText: document.getElementById('cr-text').value,
            published: Boolean(document.getElementById('cr-published').checked)
          })
        });
        EW.toast(isEditing ? 'Website review updated!' : 'Thank you! Your website review is now live on the registration page.');
        await reloadWorkspace();
      } catch (err) { EW.toast(err.message, 'error'); }
    });

    renderMyReviews();
    renderPublicReviewsFeed();
  }

  window.EW_CASTING_REVIEWS = { render };
})();
