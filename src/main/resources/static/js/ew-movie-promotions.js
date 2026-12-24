/**
 * Movie Promotion Request to Influencer Module for Casting Company Dashboard.
 * Integrates with /api/dashboard/movie-promotions/* and window.EWRazorpay.checkout
 * for Campaign Escrow Funding (MOVIE_PROMO_ESCROW) and Urgent Boost (MOVIE_PROMO_BOOST = INR 999).
 */
(() => {
  const mpState = {
    subtab: 'directory',
    filters: { professionalType: 'ALL', q: '', niche: '', followerTier: 'ALL', minEngagement: '', language: '' },
    influencers: [],
    campaigns: [],
    requests: [],
    studioProjects: [],
    selectedCampaignId: null,
    selectedKeys: []
  };

  const infKey = (inf) => `${inf.influencerId ?? 0}:${inf.talentProfileId ?? ''}`;

  function getActiveCampaign() {
    const camps = mpState.campaigns || [];
    if (!camps.length) return null;
    return camps.find(c => Number(c.id) === Number(mpState.selectedCampaignId)) || camps[0];
  }

  function isAlreadyInvited(inf, campId) {
    if (!campId) return false;
    return (mpState.requests || []).some(r => {
      if (Number(r.campaignId) !== Number(campId)) return false;
      if (String(r.status || '').toUpperCase() === 'DECLINED') return false;
      const matchUser = Number(inf.influencerId || 0) !== 0 && Number(r.influencerId) === Number(inf.influencerId);
      const matchTalent = inf.talentProfileId && Number(r.talentProfileId) === Number(inf.talentProfileId);
      return matchUser || matchTalent;
    });
  }

  const esc = (v) => window.EW ? EW.esc(v) : String(v ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const inr = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');

  const PIPELINE_STEPS = [
    { key: 'REQUEST_SENT', label: 'Request Sent' },
    { key: 'ACCEPTED', label: 'Accepted' },
    { key: 'DRAFT_SUBMITTED', label: 'Draft Submitted' },
    { key: 'CHANGES_REQUESTED', label: 'Changes Requested' },
    { key: 'APPROVED_LIVE', label: 'Approved & Live' },
    { key: 'COMPLETED', label: 'Completed' }
  ];

  function statusBadge(st) {
    const s = String(st || '').toUpperCase();
    if (['COMPLETED', 'APPROVED_LIVE', 'ESCROW_FUNDED', 'RELEASED', 'BARTER_CONFIRMED'].includes(s)) return 'badge-approved';
    if (['DECLINED', 'CHANGES_REQUESTED', 'UNPAID'].includes(s)) return 'badge-rejected';
    return 'badge-pending';
  }

  function titleCase(str) {
    return String(str || '').trim().replace(/\b\w/g, ch => ch.toUpperCase());
  }

  function formatOfferType(ot) {
    const s = String(ot || '').toUpperCase();
    if (s === 'FIXED_PAID') return 'Fixed Paid';
    if (s === 'BARTER_PREMIERE') return 'Barter / Premiere';
    if (s === 'PAID_AFFILIATE') return 'Paid + Affiliate';
    return titleCase(s.replace(/_/g, ' '));
  }

  function formatCampaignLabel(c) {
    const title = titleCase(c.movieTitle || 'Campaign');
    const deliv = c.deliverableType ? ` (${c.deliverableType})` : '';
    const offer = c.offerType ? ` • ${formatOfferType(c.offerType)}` : '';
    const lang = c.targetLanguage ? ` • ${titleCase(c.targetLanguage)}` : '';
    return `${title}${deliv}${offer}${lang}`;
  }

  function tierLabel(tier) {
    switch (String(tier || '').toUpperCase()) {
      case 'MEGA': return 'Mega 1M+';
      case 'MACRO': return 'Macro 100K–1M';
      case 'MICRO': return 'Micro 10K–100K';
      default: return 'Nano <10K';
    }
  }

  async function fetchAllData() {
    const qs = new URLSearchParams();
    if (mpState.filters.professionalType && mpState.filters.professionalType !== 'ALL') qs.set('professionalType', mpState.filters.professionalType);
    if (mpState.filters.q) qs.set('q', mpState.filters.q);
    if (mpState.filters.niche) qs.set('niche', mpState.filters.niche);
    if (mpState.filters.followerTier && mpState.filters.followerTier !== 'ALL') qs.set('followerTier', mpState.filters.followerTier);
    if (mpState.filters.minEngagement) qs.set('minEngagement', mpState.filters.minEngagement);
    if (mpState.filters.language) qs.set('language', mpState.filters.language);

    const [influencers, campaigns, requests, projects] = await Promise.all([
      EW.api(`/api/dashboard/movie-promotions/influencers?${qs.toString()}`),
      EW.api('/api/dashboard/movie-promotions/campaigns'),
      EW.api('/api/dashboard/movie-promotions/requests'),
      EW.api('/api/dashboard/projects?filter=ALL').catch(() => [])
    ]);
    mpState.influencers = influencers || [];
    mpState.campaigns = campaigns || [];
    mpState.requests = requests || [];
    mpState.studioProjects = projects || [];
    if (mpState.campaigns.length && !mpState.campaigns.some(c => Number(c.id) === Number(mpState.selectedCampaignId))) {
      mpState.selectedCampaignId = mpState.campaigns[0].id;
    }

    const badge = document.getElementById('side-badge-movie-promos');
    if (badge) badge.textContent = mpState.requests.length;
  }

  function openCreateCampaignModal() {
    document.getElementById('am-title').textContent = 'Create Movie Promotion Campaign Brief';
    document.getElementById('am-body').innerHTML = `
      <form id="mp-create-campaign-form" style="display:grid; grid-template-columns:1fr 1fr; gap:12px;">
        <div>
          <label class="form-label">Link Existing Project (Optional)</label>
          <select id="mpc-project-id" class="form-select">
            <option value="">Standalone / Custom Movie Brief</option>
            ${mpState.studioProjects.map(p => `<option value="${p.id}" data-title="${esc(p.projectTitle)}">${esc(p.projectTitle)}</option>`).join('')}
          </select>
        </div>
        <div>
          <label class="form-label">Movie / Project Name *</label>
          <input id="mpc-title" class="form-control" required placeholder="e.g. Coastal Mystery">
        </div>
        <div>
          <label class="form-label">Poster / Media Kit Link</label>
          <input id="mpc-mediakit" type="url" class="form-control" placeholder="https://drive.google.com/...">
        </div>
        <div>
          <label class="form-label">Release / Audition Date</label>
          <input id="mpc-date" type="date" class="form-control">
        </div>
        <div style="grid-column:span 2;">
          <label class="form-label">Deliverable Types * <span style="font-weight:500;color:#6B7280;">(select one or more)</span></label>
          <div id="mpc-deliverables-wrap" style="display:flex; flex-wrap:wrap; gap:8px;">
            ${['Instagram Reel', 'YouTube Short', 'Trailer Reaction', 'Story Shoutout', 'Event Appearance'].map((opt, i) => `
              <label style="display:inline-flex; align-items:center; gap:6px; padding:6px 11px; border:1px solid #D1D5DB; border-radius:999px; background:#FFFFFF; cursor:pointer; font-size:0.8rem; font-weight:600; color:#374151;">
                <input type="checkbox" class="mpc-deliv-cb" value="${opt}" ${i === 0 ? 'checked' : ''} style="accent-color:#8B1A1A;">
                <span>${opt}</span>
              </label>`).join('')}
          </div>
        </div>
        <div>
          <label class="form-label">Target Language</label>
          <input id="mpc-lang" class="form-control" placeholder="e.g. Hindi, Kannada, Tamil">
        </div>
        <div>
          <label class="form-label">Target Region</label>
          <input id="mpc-region" class="form-control" placeholder="e.g. Pan-India / South / Mumbai">
        </div>
        <div>
          <label class="form-label">Offer Type *</label>
          <select id="mpc-offer-type" class="form-select" required>
            <option value="FIXED_PAID">Fixed Paid Fee (₹)</option>
            <option value="BARTER_PREMIERE">Barter / Premiere Invite</option>
            <option value="PAID_AFFILIATE">Paid + Affiliate</option>
          </select>
        </div>
        <div>
          <label class="form-label">Budget per Influencer (₹)</label>
          <input id="mpc-budget" type="number" min="0" class="form-control" value="15000">
        </div>
        <div>
          <label class="form-label">Mandatory Hashtags</label>
          <input id="mpc-hashtags" class="form-control" placeholder="#CoastalMystery #EntertainmentWorld">
        </div>
        <div>
          <label class="form-label">Contract Expiry Date</label>
          <input id="mpc-expiry" type="date" class="form-control">
        </div>
        <div style="grid-column:span 2;">
          <label class="form-label">Campaign Guidelines</label>
          <textarea id="mpc-guidelines" class="form-textarea" rows="2" placeholder="Visual style, audio sync, do's &amp; don'ts..."></textarea>
        </div>
        <div style="grid-column:span 2;">
          <label class="form-label">Script / Talking Points</label>
          <textarea id="mpc-talking" class="form-textarea" rows="2" placeholder="Key hooks, trailer drop call-to-action, release date mention..."></textarea>
        </div>
        <div style="grid-column:span 2; display:flex; justify-content:flex-end; gap:8px;">
          <button type="button" onclick="closeArtistModal()" class="btn btn-outline-dark btn-sm">Cancel</button>
          <button type="submit" class="btn btn-primary btn-sm">Save Promotion Campaign</button>
        </div>
      </form>`;
    document.getElementById('artist-modal').classList.add('open');

    document.getElementById('mpc-project-id')?.addEventListener('change', (ev) => {
      const opt = ev.target.selectedOptions[0];
      if (opt && opt.dataset.title && !document.getElementById('mpc-title').value.trim()) {
        document.getElementById('mpc-title').value = opt.dataset.title;
      }
    });

    document.getElementById('mp-create-campaign-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const pickedDeliverables = Array.from(document.querySelectorAll('.mpc-deliv-cb:checked')).map(cb => cb.value);
      if (!pickedDeliverables.length) {
        EW.toast('Please select at least one deliverable type.', 'error');
        return;
      }
      try {
        const saved = await EW.api('/api/dashboard/movie-promotions/campaigns', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            projectId: document.getElementById('mpc-project-id').value || null,
            movieTitle: document.getElementById('mpc-title').value.trim(),
            posterOrMediaKitUrl: document.getElementById('mpc-mediakit').value.trim(),
            releaseOrAuditionDate: document.getElementById('mpc-date').value || '',
            contractExpiryDate: document.getElementById('mpc-expiry').value || '',
            deliverableType: pickedDeliverables.join(', '),
            targetLanguage: document.getElementById('mpc-lang').value.trim(),
            targetRegion: document.getElementById('mpc-region').value.trim(),
            offerType: document.getElementById('mpc-offer-type').value,
            budgetPerInfluencer: Number(document.getElementById('mpc-budget').value || 0),
            mandatoryHashtags: document.getElementById('mpc-hashtags').value.trim(),
            guidelines: document.getElementById('mpc-guidelines').value.trim(),
            talkingPoints: document.getElementById('mpc-talking').value.trim()
          })
        });
        closeArtistModal();
        mpState.selectedCampaignId = saved.id;
        mpState.selectedKeys = [];
        mpState.subtab = 'directory';
        EW.toast(`Campaign "${saved.movieTitle}" saved! Select influencer(s) below to send direct invites.`);
        await render();
      } catch (err) { EW.toast(err.message, 'error'); }
    });
  }

  function openSendRequestModal(inf) {
    if (window.EW_HAS_ACTIVE_PASS && !window.EW_HAS_ACTIVE_PASS()) {
      window.openPassRequiredModal?.('Take a subscription pass before sending promotion requests to influencers.');
      return;
    }
    document.getElementById('am-title').textContent = `Request Promotion — ${inf.fullName}`;
    const camps = mpState.campaigns || [];
    const firstCamp = getActiveCampaign() || camps[0] || null;
    document.getElementById('am-body').innerHTML = `
      <form id="mp-send-req-form" style="display:grid; grid-template-columns:1fr 1fr; gap:12px;">
        <div style="grid-column:span 2; padding:10px 12px; border-radius:10px; background:var(--bg-ivory); font-size:0.84rem;">
          <strong>${esc(inf.fullName)}</strong> · ${esc(tierLabel(inf.followerTier))} (${Number(inf.followerCount || 0).toLocaleString('en-IN')} followers) · Engagement <strong>${esc(inf.engagementRate)}%</strong> · Niche: ${esc(inf.niche)}
        </div>
        <div style="grid-column:span 2;">
          <label class="form-label">Attach Promotion Campaign Brief (or customize below)</label>
          <select id="mpr-campaign-id" class="form-select">
            <option value="">Custom Movie Promotion Offer</option>
            ${camps.map(c => `<option value="${c.id}" ${firstCamp && Number(c.id) === Number(firstCamp.id) ? 'selected' : ''}>${esc(c.campaignCode)} — ${esc(c.movieTitle)} (${esc(c.deliverableType)}, ${inr(c.budgetPerInfluencer)})</option>`).join('')}
          </select>
        </div>
        <div>
          <label class="form-label">Movie / Project Title *</label>
          <input id="mpr-title" class="form-control" required value="${esc(firstCamp ? firstCamp.movieTitle : (mpState.studioProjects[0]?.projectTitle || ''))}" placeholder="e.g. Coastal Mystery">
        </div>
        <div>
          <label class="form-label">Deliverables *</label>
          <select id="mpr-deliverable" class="form-select">
            ${['Instagram Reel', 'YouTube Short', 'Trailer Reaction', 'Story Shoutout', 'Event Appearance'].map(d =>
              `<option value="${d}" ${firstCamp && firstCamp.deliverableType === d ? 'selected' : ''}>${d}</option>`).join('')}
          </select>
        </div>
        <div>
          <label class="form-label">Offer Type *</label>
          <select id="mpr-offer-type" class="form-select">
            <option value="FIXED_PAID" ${!firstCamp || firstCamp.offerType === 'FIXED_PAID' ? 'selected' : ''}>Fixed Paid Fee (₹)</option>
            <option value="BARTER_PREMIERE" ${firstCamp && firstCamp.offerType === 'BARTER_PREMIERE' ? 'selected' : ''}>Barter / Premiere Invite</option>
            <option value="PAID_AFFILIATE" ${firstCamp && firstCamp.offerType === 'PAID_AFFILIATE' ? 'selected' : ''}>Paid + Affiliate</option>
          </select>
        </div>
        <div>
          <label class="form-label">Proposed Payout (₹) *</label>
          <input id="mpr-amount" type="number" min="0" class="form-control" required value="${Number(firstCamp ? firstCamp.budgetPerInfluencer : (inf.baseRate || 10000))}">
        </div>
        <div>
          <label class="form-label">Mandatory Hashtags</label>
          <input id="mpr-hashtags" class="form-control" value="${esc(firstCamp ? firstCamp.mandatoryHashtags : '')}" placeholder="#MovieRelease">
        </div>
        <div>
          <label class="form-label">Poster / Media Kit URL</label>
          <input id="mpr-mediakit" type="url" class="form-control" value="${esc(firstCamp ? firstCamp.posterOrMediaKitUrl : '')}" placeholder="https://...">
        </div>
        <div>
          <label class="form-label">Contract Expiry Date</label>
          <input id="mpr-expiry" type="date" class="form-control" value="${esc(firstCamp ? (firstCamp.contractExpiryDate || '') : '')}">
        </div>
        <div style="grid-column:span 2;">
          <label class="form-label">Talking Points / Custom Offer Brief</label>
          <textarea id="mpr-brief" class="form-textarea" rows="3" placeholder="Share deliverables timeline, talking points &amp; creative guidelines...">${esc(firstCamp ? [firstCamp.guidelines, firstCamp.talkingPoints].filter(Boolean).join('\n') : '')}</textarea>
        </div>
        <div style="grid-column:span 2; padding:12px; border:1px solid #f59e0b; background:#fffbeb; border-radius:10px;">
          <label style="display:flex; align-items:center; gap:8px; cursor:pointer; font-size:0.86rem; font-weight:700;">
            <input type="checkbox" id="mpr-boost-chk">
            <span>★ Boost Campaign to Top of Influencer's Dashboard (₹999 via Razorpay)</span>
          </label>
          <div style="font-size:0.76rem; color:#92400e; margin-top:4px;">Pins this promotion request at the top of the influencer's inbox with an Urgent/Featured badge.</div>
        </div>
        <div style="grid-column:span 2; display:flex; justify-content:flex-end; gap:8px;">
          <button type="button" onclick="closeArtistModal()" class="btn btn-outline-dark btn-sm">Cancel</button>
          <button type="submit" class="btn btn-primary btn-sm">Send Promotion Request →</button>
        </div>
      </form>`;
    document.getElementById('artist-modal').classList.add('open');

    document.getElementById('mpr-campaign-id')?.addEventListener('change', (ev) => {
      const c = camps.find(x => String(x.id) === String(ev.target.value));
      if (!c) return;
      document.getElementById('mpr-title').value = c.movieTitle || '';
      document.getElementById('mpr-deliverable').value = c.deliverableType || 'Instagram Reel';
      document.getElementById('mpr-offer-type').value = c.offerType || 'FIXED_PAID';
      document.getElementById('mpr-amount').value = Number(c.budgetPerInfluencer || 0);
      document.getElementById('mpr-hashtags').value = c.mandatoryHashtags || '';
      document.getElementById('mpr-mediakit').value = c.posterOrMediaKitUrl || '';
      document.getElementById('mpr-expiry').value = c.contractExpiryDate || '';
      document.getElementById('mpr-brief').value = [c.guidelines, c.talkingPoints].filter(Boolean).join('\n');
    });

    document.getElementById('mp-send-req-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const btn = ev.target.querySelector('button[type="submit"]');
      const wantBoost = document.getElementById('mpr-boost-chk').checked;
      btn.disabled = true;
      try {
        const created = await EW.api('/api/dashboard/movie-promotions/requests', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            campaignId: document.getElementById('mpr-campaign-id').value || null,
            influencerId: inf.influencerId,
            talentProfileId: inf.talentProfileId,
            movieTitle: document.getElementById('mpr-title').value.trim(),
            deliverables: document.getElementById('mpr-deliverable').value,
            offerType: document.getElementById('mpr-offer-type').value,
            offerAmount: Number(document.getElementById('mpr-amount').value || 0),
            mandatoryHashtags: document.getElementById('mpr-hashtags').value.trim(),
            posterOrMediaKitUrl: document.getElementById('mpr-mediakit').value.trim(),
            contractExpiryDate: document.getElementById('mpr-expiry').value || '',
            customBrief: document.getElementById('mpr-brief').value.trim()
          })
        });
        if (wantBoost) {
          if (!window.EWRazorpay) throw new Error('Razorpay Checkout utility is not loaded.');
          try {
            await window.EWRazorpay.checkout({
              amount: 999,
              currency: 'INR',
              receipt: `mp_boost_${created.id}`,
              description: `Urgent Campaign Boost: ${created.movieTitle}`,
              buttonEl: btn,
              metadata: { moduleType: 'MOVIE_PROMO_BOOST', requestId: created.id }
            });
            EW.toast('Promotion request sent & boosted to top via Razorpay!');
          } catch (rzpErr) {
            if (rzpErr && rzpErr.cancelled) {
              EW.toast('Request sent! You can boost it anytime from the Requests tracker.');
            } else {
              EW.toast('Request sent, boost payment incomplete: ' + rzpErr.message, 'error');
            }
          }
        } else {
          EW.toast('Movie promotion request sent to influencer!');
        }
        closeArtistModal();
        mpState.subtab = 'tracker';
        await render();
      } catch (err) {
        EW.toast(err.message, 'error');
        btn.disabled = false;
      }
    });
  }

  function openReviewDeliverableModal(req) {
    document.getElementById('am-title').textContent = `Review Deliverable — ${req.requestCode} (${req.influencerName})`;
    document.getElementById('am-body').innerHTML = `
      <div style="display:grid; gap:12px;">
        <div style="padding:12px; border-radius:12px; background:var(--bg-ivory); font-size:0.86rem;">
          <div><strong>Movie:</strong> ${esc(req.movieTitle)} · <strong>Deliverable:</strong> ${esc(req.deliverables)}</div>
          <div><strong>Payout:</strong> ${inr(req.offerAmount)} (${esc(req.paymentStatus)}) · <strong>Status:</strong> ${esc(req.status)}</div>
          ${req.draftUrl ? `<div style="margin-top:6px;"><strong>Draft Video Link:</strong> <a href="${esc(req.draftUrl)}" target="_blank" rel="noopener noreferrer" style="color:var(--crimson);font-weight:700;">Preview Draft ↗</a></div>` : '<div style="margin-top:6px;color:var(--text-muted);">No draft video link submitted yet.</div>'}
          ${req.livePostUrl ? `<div style="margin-top:4px;"><strong>Live Post Link:</strong> <a href="${esc(req.livePostUrl)}" target="_blank" rel="noopener noreferrer" style="color:#047857;font-weight:700;">Open Live Post ↗</a></div>` : ''}
        </div>
        <div>
          <label class="form-label">Live Post URL (optional override / confirmation)</label>
          <input id="mpr-rev-live-url" type="url" class="form-control" value="${esc(req.livePostUrl || req.draftUrl || '')}" placeholder="https://instagram.com/reel/...">
        </div>
        <div>
          <label class="form-label">Post Reach / Views Count</label>
          <input id="mpr-rev-reach" type="number" min="0" class="form-control" value="${Number(req.postReachViews || 0)}">
        </div>
        <div>
          <label class="form-label">Revision Feedback (if requesting changes)</label>
          <textarea id="mpr-rev-notes" class="form-textarea" rows="2" placeholder="Specify caption edits, hashtag fix, or audio tweak...">${esc(req.revisionNotes || '')}</textarea>
        </div>
        <div style="display:flex; gap:8px; justify-content:flex-end; flex-wrap:wrap;">
          <button type="button" id="mpr-btn-revision" class="btn btn-outline-dark btn-sm">Request Revision</button>
          <button type="button" id="mpr-btn-approve-live" class="btn btn-primary btn-sm">Approve &amp; Release Payment</button>
          <button type="button" id="mpr-btn-complete" class="btn btn-dark btn-sm">Log Reach &amp; Mark Completed</button>
        </div>
      </div>`;
    document.getElementById('artist-modal').classList.add('open');

    document.getElementById('mpr-btn-revision')?.addEventListener('click', async () => {
      try {
        await EW.api(`/api/dashboard/movie-promotions/requests/${req.id}/request-revision`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ revisionNotes: document.getElementById('mpr-rev-notes').value.trim() })
        });
        closeArtistModal();
        EW.toast('Revision feedback sent to influencer.');
        await render();
      } catch (err) { EW.toast(err.message, 'error'); }
    });

    const handleApprove = async (completeFlag) => {
      try {
        await EW.api(`/api/dashboard/movie-promotions/requests/${req.id}/approve-release`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            livePostUrl: document.getElementById('mpr-rev-live-url').value.trim(),
            postReachViews: Number(document.getElementById('mpr-rev-reach').value || 0),
            complete: completeFlag
          })
        });
        closeArtistModal();
        EW.toast(completeFlag ? 'Campaign completed & payment released!' : 'Deliverable approved live & payment released!');
        await render();
      } catch (err) {
        if (err.status === 402) {
          EW.toast(err.message || 'Fund Razorpay Escrow first before releasing payment.', 'error');
        } else {
          EW.toast(err.message, 'error');
        }
      }
    };
    document.getElementById('mpr-btn-approve-live')?.addEventListener('click', () => handleApprove(false));
    document.getElementById('mpr-btn-complete')?.addEventListener('click', () => handleApprove(true));
  }

  async function fundEscrowRazorpay(req, btn) {
    if (!window.EWRazorpay) {
      EW.toast('Razorpay Checkout utility is not loaded.', 'error');
      return;
    }
    try {
      await window.EWRazorpay.checkout({
        amount: Number(req.offerAmount || 0),
        currency: 'INR',
        receipt: `mp_esc_${req.id}`,
        description: `Movie Promotion Escrow: ${req.movieTitle} (${req.influencerName})`,
        buttonEl: btn,
        metadata: { moduleType: 'MOVIE_PROMO_ESCROW', requestId: req.id }
      });
      EW.toast('Razorpay Escrow Funded! Funds will release upon final approval.');
      await render();
    } catch (err) {
      if (err && err.cancelled) return;
      EW.toast(err.message, 'error');
    }
  }

  async function boostRequestRazorpay(req, btn) {
    if (!window.EWRazorpay) {
      EW.toast('Razorpay Checkout utility is not loaded.', 'error');
      return;
    }
    try {
      await window.EWRazorpay.checkout({
        amount: 999,
        currency: 'INR',
        receipt: `mp_boost_${req.id}`,
        description: `Urgent Campaign Boost: ${req.movieTitle}`,
        buttonEl: btn,
        metadata: { moduleType: 'MOVIE_PROMO_BOOST', requestId: req.id }
      });
      EW.toast('Campaign Boosted (₹999 verified via Razorpay)!');
      await render();
    } catch (err) {
      if (err && err.cancelled) return;
      EW.toast(err.message, 'error');
    }
  }

  async function sendDirectCampaignInvites(targets, btn) {
    if (window.EW_HAS_ACTIVE_PASS && !window.EW_HAS_ACTIVE_PASS()) {
      window.openPassRequiredModal?.('Take a subscription pass before inviting influencers.');
      return;
    }
    const camp = getActiveCampaign();
    if (!camp) {
      EW.toast('Create a Promotion Campaign Brief first.', 'error');
      openCreateCampaignModal();
      return;
    }
    if (!targets || !targets.length) {
      EW.toast('Select at least one influencer to invite.', 'error');
      return;
    }
    const campLabel = formatCampaignLabel(camp);
    const targetDesc = targets.length === 1
      ? (targets[0].fullName || '1 creator')
      : `${targets.length} selected creator(s)`;
    if (!confirm(`Send promotion invitation to ${targetDesc}?\n\nProject / Campaign: ${campLabel}\nOffer Budget: ${inr(camp.budgetPerInfluencer)} per creator`)) {
      return;
    }
    const origText = btn ? btn.textContent : '';
    if (btn) { btn.disabled = true; btn.textContent = 'Sending...'; }
    try {
      const res = await EW.api(`/api/dashboard/movie-promotions/campaigns/${camp.id}/invite`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ targets })
      });
      mpState.selectedKeys = [];
      const n = Number(res.invitedCount || 0);
      const skipped = Number(res.skippedCount || 0);
      EW.toast(n > 0
        ? `Sent ${n} direct invitation${n > 1 ? 's' : ''} for "${camp.movieTitle}"${skipped > 0 ? ` (${skipped} already invited)` : ''}!`
        : 'Selected influencer(s) were already invited to this campaign.');
      await render();
    } catch (err) {
      EW.toast(err.message || 'Unable to send campaign invitation.', 'error');
      if (btn) { btn.disabled = false; btn.textContent = origText; }
    }
  }

  function renderHtml() {
    const reqs = mpState.requests || [];
    const camps = mpState.campaigns || [];
    const activeCamp = getActiveCampaign();
    const totalEscrow = reqs.filter(r => r.paymentStatus === 'ESCROW_FUNDED' || r.paymentStatus === 'RELEASED')
      .reduce((s, r) => s + Number(r.offerAmount || 0), 0);
    const liveCount = reqs.filter(r => r.status === 'APPROVED_LIVE' || r.status === 'COMPLETED').length;
    const totalReach = reqs.reduce((s, r) => s + Number(r.postReachViews || 0), 0);

    return `
      <div class="dash-page-head" style="display:flex; justify-content:space-between; align-items:center; gap:12px; flex-wrap:wrap; margin-bottom:14px;">
        <div>
          <h2 style="margin:0 0 2px; font-size:1.35rem; font-weight:700; color:#111827;">Movie Promotions / Influencers</h2>
          <p class="dash-sub" style="margin:0; font-size:0.84rem; color:#6B7280;">Invite creators, manage campaigns, and track live movie promotions.</p>
        </div>
        <button type="button" id="mp-open-create-camp-btn" class="btn btn-primary btn-sm" style="background:#8B1A1A !important; border-color:#8B1A1A !important; color:#FFFFFF !important; padding:8px 16px;">+ Create Promotion Campaign</button>
      </div>

      <div style="display:flex; flex-wrap:wrap; gap:8px; margin-bottom:16px; padding-bottom:14px; border-bottom:1px solid #E5E7EB; align-items:center;">
        <div style="display:inline-flex; align-items:center; gap:6px; padding:5px 11px; background:#FFFFFF; border:1px solid #E5E7EB; border-radius:999px; font-size:0.75rem; color:#6B7280;">
          <span>Active Briefs</span><strong style="color:#111827; font-size:0.82rem;">${camps.length}</strong>
        </div>
        <div style="display:inline-flex; align-items:center; gap:6px; padding:5px 11px; background:#FFFFFF; border:1px solid #E5E7EB; border-radius:999px; font-size:0.75rem; color:#6B7280;">
          <span>Promo Requests</span><strong style="color:#111827; font-size:0.82rem;">${reqs.length}</strong>
        </div>
        <div style="display:inline-flex; align-items:center; gap:6px; padding:5px 11px; background:#FFFFFF; border:1px solid #E5E7EB; border-radius:999px; font-size:0.75rem; color:#6B7280;">
          <span>Escrow / Paid</span><strong style="color:#111827; font-size:0.82rem;">${inr(totalEscrow)}</strong>
        </div>
        <div style="display:inline-flex; align-items:center; gap:6px; padding:5px 11px; background:#FFFFFF; border:1px solid #E5E7EB; border-radius:999px; font-size:0.75rem; color:#6B7280;">
          <span>Approved &amp; Live</span><strong style="color:#111827; font-size:0.82rem;">${liveCount}</strong>
        </div>
        <div style="display:inline-flex; align-items:center; gap:6px; padding:5px 11px; background:#FFFFFF; border:1px solid #E5E7EB; border-radius:999px; font-size:0.75rem; color:#6B7280;">
          <span>Post Reach</span><strong style="color:#111827; font-size:0.82rem;">${totalReach.toLocaleString('en-IN')}</strong>
        </div>
      </div>

      <div class="mp-tab-bar" role="tablist" style="display:flex; gap:20px; flex-wrap:wrap; border-bottom:1px solid #E5E7EB; margin-bottom:14px;">
        <button type="button" role="tab" class="mp-tab ${mpState.subtab === 'directory' ? 'active' : ''}" data-mp-tab="directory">Influencer Directory (${mpState.influencers.length})</button>
        <button type="button" role="tab" class="mp-tab ${mpState.subtab === 'tracker' ? 'active' : ''}" data-mp-tab="tracker">Promotion Requests &amp; Active Campaigns (${reqs.length})</button>
        <button type="button" role="tab" class="mp-tab ${mpState.subtab === 'campaigns' ? 'active' : ''}" data-mp-tab="campaigns">Campaign Briefs (${camps.length})</button>
      </div>

      ${mpState.subtab === 'directory' ? `
        <div class="card" style="padding:10px 14px; margin-bottom:12px;">
          <form id="mp-dir-filter-form">
            <div style="display:flex; align-items:center; gap:10px; flex-wrap:wrap; width:100%;">
              ${activeCamp ? `
                <select id="mp-active-camp-select" class="form-select" aria-label="Active campaign" style="width:auto; min-width:250px; max-width:400px; flex:1 1 250px;">
                  ${camps.map(c => `<option value="${c.id}" ${Number(c.id) === Number(activeCamp.id) ? 'selected' : ''}>${esc(formatCampaignLabel(c))}</option>`).join('')}
                </select>
              ` : `
                <span style="font-size:0.8rem; color:#6B7280;">No campaign brief yet — create one to enable direct invites.</span>
              `}
              <select id="mpf-prof-type" class="form-select" aria-label="Professional Type" style="width:auto; min-width:175px;" onchange="document.getElementById('mp-dir-filter-form')?.requestSubmit();">
                <option value="ALL" ${(mpState.filters.professionalType || 'ALL') === 'ALL' ? 'selected' : ''}>All (Actor &amp; Influencer)</option>
                <option value="INFLUENCER" ${mpState.filters.professionalType === 'INFLUENCER' ? 'selected' : ''}>Influencers Only</option>
                <option value="ACTOR" ${mpState.filters.professionalType === 'ACTOR' ? 'selected' : ''}>Actors Only</option>
              </select>
              ${activeCamp ? `<button type="button" id="mp-select-all-btn" class="btn btn-outline-dark btn-sm" style="padding:5px 11px; font-size:0.74rem;">Select All</button>` : ''}
              <button type="button" class="btn btn-outline-dark btn-sm" style="margin-left:auto; padding:5px 11px; font-size:0.74rem;" onclick="const box=document.getElementById('mp-more-filters');const open=box.style.display==='none';box.style.display=open?'grid':'none';this.textContent=open?'Filters ▲':'Filters ▼';">Filters ▼</button>
            </div>
            <div id="mp-more-filters" style="display:none; grid-template-columns:repeat(auto-fit, minmax(150px, 1fr)); gap:10px; align-items:end; margin-top:12px; padding-top:12px; border-top:1px solid #E5E7EB;">
              <div>
                <label class="form-label">Search</label>
                <input id="mpf-q" class="form-control" value="${esc(mpState.filters.q)}" placeholder="Creator name, city...">
              </div>
              <div>
                <label class="form-label">Niche / Genre</label>
                <input id="mpf-niche" class="form-control" value="${esc(mpState.filters.niche)}" placeholder="e.g. Lifestyle, Comedy">
              </div>
              <div>
                <label class="form-label">Follower Tier</label>
                <select id="mpf-tier" class="form-select">
                  <option value="ALL">All Tiers</option>
                  <option value="NANO" ${mpState.filters.followerTier === 'NANO' ? 'selected' : ''}>Nano (&lt;10K)</option>
                  <option value="MICRO" ${mpState.filters.followerTier === 'MICRO' ? 'selected' : ''}>Micro (10K–100K)</option>
                  <option value="MACRO" ${mpState.filters.followerTier === 'MACRO' ? 'selected' : ''}>Macro (100K–1M)</option>
                  <option value="MEGA" ${mpState.filters.followerTier === 'MEGA' ? 'selected' : ''}>Mega (1M+)</option>
                </select>
              </div>
              <div>
                <label class="form-label">Min Engagement %</label>
                <input id="mpf-eng" type="number" min="0" step="0.5" class="form-control" value="${esc(mpState.filters.minEngagement)}" placeholder="e.g. 3.0">
              </div>
              <div>
                <label class="form-label">Language</label>
                <input id="mpf-lang" class="form-control" value="${esc(mpState.filters.language)}" placeholder="e.g. Hindi, Kannada">
              </div>
              <div style="display:flex; gap:6px;">
                <button type="submit" class="btn btn-primary btn-sm" style="flex:1;">Apply</button>
                <button type="button" id="mpf-reset" class="btn btn-outline-dark btn-sm">Reset</button>
              </div>
            </div>
          </form>
        </div>

        ${activeCamp ? `
          <div id="mp-bulk-bar" style="display:${mpState.selectedKeys.length ? 'flex' : 'none'}; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:8px; padding:8px 14px; margin-bottom:12px; background:#FEF2F2; border:1px solid rgba(139,26,26,0.22); border-radius:10px;">
            <span id="mp-bulk-count" style="font-size:0.82rem; font-weight:600; color:#8B1A1A;">${mpState.selectedKeys.length} creator${mpState.selectedKeys.length === 1 ? '' : 's'} selected for &ldquo;${esc(titleCase(activeCamp.movieTitle || 'Campaign'))}&rdquo;</span>
            <div style="display:flex; gap:6px; align-items:center; flex-wrap:wrap;">
              <button type="button" id="mp-clear-sel-btn" class="btn btn-outline-dark btn-sm" style="padding:4px 10px; font-size:0.75rem;">Clear</button>
              <button type="button" id="mp-send-selected-btn" class="btn btn-primary btn-sm" style="padding:5px 12px; font-size:0.76rem;" ${mpState.selectedKeys.length ? '' : 'disabled'}>Send Invite to Selected (${mpState.selectedKeys.length})</button>
            </div>
          </div>` : ''}

        <div class="artists-grid">
          ${mpState.influencers.length ? mpState.influencers.map((inf, idx) => {
            const key = infKey(inf);
            const alreadyInvited = activeCamp ? isAlreadyInvited(inf, activeCamp.id) : false;
            const isChecked = !alreadyInvited && mpState.selectedKeys.includes(key);
            const roleText = inf.professionalType === 'ACTOR' ? 'Actor' : 'Influencer';
            const verifiedSvg = inf.verified
              ? `<svg style="width:14px;height:14px;color:#059669;flex-shrink:0;" viewBox="0 0 24 24" fill="currentColor" aria-label="Verified" title="Verified"><path d="M12 2l2.39 1.73 2.95-.34 1.15 2.74 2.74 1.15-.34 2.95L22 12l-1.11 2.77.34 2.95-2.74 1.15-1.15 2.74-2.95-.34L12 22l-2.39-1.73-2.95.34-1.15-2.74-2.74-1.15.34-2.95L2 12l1.11-2.77-.34-2.95 2.74-1.15 1.15-2.74 2.95.34L12 2zm-1.1 13.6l5.3-5.3-1.4-1.4-3.9 3.88-1.9-1.88-1.4 1.4 3.3 3.3z"/></svg>`
              : '';
            return `
            <div class="artist-card" style="${isChecked ? 'border:1.5px solid #8B1A1A !important;' : ''}">
              <div class="artist-cover-strip">
                <span class="showcase-ribbon">${esc(tierLabel(inf.followerTier))}</span>
                ${alreadyInvited ? '<span class="verified-corner">Invited</span>' : ''}
              </div>
              <div class="artist-identity-row">
                <div class="artist-avatar-frame">
                  <img src="${EW.safeImg(inf.photoUrl, inf.fullName)}" alt="${esc(inf.fullName)}">
                </div>
                <div class="artist-identity-meta">
                  <div class="artist-name-link" style="cursor:default; display:flex; align-items:center; gap:5px;">
                    <span style="overflow:hidden; text-overflow:ellipsis; white-space:nowrap;">${esc(inf.fullName)}</span>
                    ${verifiedSvg}
                  </div>
                  <div class="artist-role-sub">${esc(inf.niche || roleText)} · ${esc(inf.city || 'India')}</div>
                </div>
                ${activeCamp ? `
                  <label style="margin-left:auto; display:flex; align-items:center; gap:4px; font-size:0.74rem; font-weight:600; color:#4B5563; cursor:${alreadyInvited ? 'not-allowed' : 'pointer'}; opacity:${alreadyInvited ? '0.5' : '1'};">
                    <input type="checkbox" class="mp-inf-chk" data-mp-chk-key="${esc(key)}" ${isChecked ? 'checked' : ''} ${alreadyInvited ? 'disabled' : ''} style="accent-color:#8B1A1A;">
                    <span>Select</span>
                  </label>` : ''}
              </div>
              <div class="artist-body">
                <div class="artist-facts-row">
                  <span class="artist-fact-pill">${Number(inf.followerCount || 0).toLocaleString('en-IN')} followers</span>
                  <span class="artist-fact-pill">Engagement ${esc(inf.engagementRate)}%</span>
                  <span class="artist-fact-pill">Rate ${inr(inf.baseRate)}</span>
                </div>
                <div style="font-size:0.78rem; color:#6B7280;"><strong>Languages:</strong> ${esc(inf.languages || 'Multi')}</div>
                ${inf.bio ? `<div style="font-size:0.78rem; color:#374151;">${esc(inf.bio.length > 100 ? inf.bio.slice(0, 100) + '…' : inf.bio)}</div>` : ''}
                <div style="margin-top:auto; padding-top:8px; display:flex; gap:6px;">
                  ${activeCamp ? (
                    alreadyInvited
                      ? `<button type="button" class="btn btn-outline-dark btn-sm" style="flex:1;" disabled>Invited</button>
                         <button type="button" class="btn btn-outline-dark btn-sm" data-mp-tab="tracker">Track →</button>`
                      : `<button type="button" class="btn btn-primary btn-sm" style="flex:1;" data-mp-quick-idx="${idx}">Send Invite</button>
                         <button type="button" class="btn btn-outline-dark btn-sm" data-mp-req-idx="${idx}" title="Customize offer or boost">Custom</button>`
                  ) : `<button type="button" class="btn btn-primary btn-sm" style="width:100%;" data-mp-req-idx="${idx}">Request Promotion →</button>`}
                </div>
              </div>
            </div>`;
          }).join('') : '<div class="card" style="grid-column:1 / -1; padding:28px; text-align:center;">No influencers matched your current filters.</div>'}
        </div>
      ` : ''}

      ${mpState.subtab === 'tracker' ? `
        <div class="card" style="padding:18px;">
          <h3 style="margin-bottom:12px;">Promotion Requests &amp; Active Campaigns</h3>
          ${reqs.length ? `
            <div style="display:grid; gap:14px;">
              ${reqs.map((r, idx) => {
                const stepIdx = PIPELINE_STEPS.findIndex(s => s.key === r.status);
                return `
                  <div style="border:${r.isBoosted ? '2px solid #f59e0b' : '1px solid var(--border-light)'}; background:${r.isBoosted ? '#fffdf7' : '#fff'}; border-radius:14px; padding:16px;">
                    <div style="display:flex; justify-content:space-between; align-items:flex-start; flex-wrap:wrap; gap:10px;">
                      <div>
                        <div style="display:flex; gap:6px; flex-wrap:wrap; align-items:center;">
                          <span class="badge badge-neutral mono">${esc(r.requestCode)}</span>
                          ${r.isBoosted ? '<span class="badge" style="background:#f59e0b;color:#fff;">★ URGENT / BOOSTED (₹999)</span>' : ''}
                          <span class="badge ${statusBadge(r.status)}">${esc(String(r.status).replace(/_/g, ' '))}</span>
                          <span class="badge ${statusBadge(r.paymentStatus)}">${esc(String(r.paymentStatus).replace(/_/g, ' '))}</span>
                        </div>
                        <h4 style="margin:6px 0 2px;">${esc(r.movieTitle)} — ${esc(r.influencerName)} <small style="color:var(--text-muted);">(${esc(r.deliverables)})</small></h4>
                        <div style="font-size:0.8rem; color:var(--text-muted);">Offer: <strong>${inr(r.offerAmount)}</strong> (${esc(r.offerType)}) · Reach/Views: <strong>${Number(r.postReachViews || 0).toLocaleString('en-IN')}</strong></div>
                      </div>
                      <div style="display:flex; gap:6px; flex-wrap:wrap;">
                        ${(() => {
                          if (String(r.status || '').toUpperCase() !== 'REQUEST_SENT' || String(r.paymentStatus || '').toUpperCase() !== 'UNPAID') return '';
                          const createdMs = r.createdAt ? new Date(r.createdAt).getTime() : NaN;
                          const remMs = Number.isFinite(createdMs) ? (createdMs + 12 * 3600 * 1000) - Date.now() : (12 * 3600 * 1000);
                          if (remMs <= 0) return '';
                          const hrs = Math.floor(remMs / 3600000);
                          const mins = Math.floor((remMs % 3600000) / 60000);
                          return `<button type="button" class="btn btn-outline-dark btn-sm" style="color:#991B1B !important; border-color:#FECACA !important;" data-mp-undo-idx="${idx}" title="Withdraw invite (${hrs}h ${mins}m left)">Undo (${hrs}h ${mins}m)</button>`;
                        })()}
                        ${Number(r.offerAmount || 0) > 0 && r.paymentStatus === 'UNPAID' ? `<button type="button" class="btn btn-primary btn-sm" data-mp-escrow-idx="${idx}">Fund Escrow via Razorpay (${inr(r.offerAmount)})</button>` : ''}
                        ${!r.isBoosted ? `<button type="button" class="btn btn-outline-dark btn-sm" data-mp-boost-idx="${idx}">★ Boost (₹999)</button>` : ''}
                        <button type="button" class="btn btn-dark btn-sm" data-mp-review-idx="${idx}">Review Draft / Release</button>
                      </div>
                    </div>
                    <div style="display:grid; grid-template-columns:repeat(6, minmax(0, 1fr)); gap:5px; margin-top:10px;">
                      ${PIPELINE_STEPS.map((st, sIdx) => `
                        <div style="padding:5px 6px; border-radius:8px; font-size:0.7rem; font-weight:700; text-align:center; border:1px solid ${sIdx === stepIdx ? 'var(--crimson)' : (sIdx < stepIdx ? '#10b981' : '#e2e8f0')}; background:${sIdx === stepIdx ? 'var(--crimson)' : (sIdx < stepIdx ? '#ecfdf5' : '#f8fafc')}; color:${sIdx === stepIdx ? '#fff' : (sIdx < stepIdx ? '#065f46' : '#64748b')};">${esc(st.label)}</div>
                      `).join('')}
                    </div>
                    ${(r.draftUrl || r.livePostUrl || r.revisionNotes) ? `
                      <div style="margin-top:8px; font-size:0.8rem; display:flex; gap:14px; flex-wrap:wrap;">
                        ${r.draftUrl ? `<a href="${esc(r.draftUrl)}" target="_blank" rel="noopener noreferrer" style="color:var(--crimson);font-weight:700;">Draft Video ↗</a>` : ''}
                        ${r.livePostUrl ? `<a href="${esc(r.livePostUrl)}" target="_blank" rel="noopener noreferrer" style="color:#047857;font-weight:700;">Live Post ↗</a>` : ''}
                        ${r.revisionNotes ? `<span style="color:#991b1b;">Revision: ${esc(r.revisionNotes)}</span>` : ''}
                      </div>` : ''}
                  </div>`;
              }).join('')}
            </div>` : '<p style="color:var(--text-muted);">No movie promotion requests sent yet. Pick a creator from the Influencer Directory tab to send your first offer.</p>'}
        </div>
      ` : ''}

      ${mpState.subtab === 'campaigns' ? `
        <div style="display:grid; grid-template-columns:repeat(auto-fill, minmax(300px, 1fr)); gap:14px;">
          ${camps.length ? camps.map(c => `
            <div class="card" style="padding:16px; display:flex; flex-direction:column; gap:8px;">
              <div style="display:flex; justify-content:space-between; align-items:center;">
                <span class="badge badge-neutral mono">${esc(c.campaignCode)}</span>
                <span class="badge badge-approved">${esc(c.deliverableType)}</span>
              </div>
              <h4 style="margin:0;">${esc(c.movieTitle)}</h4>
              <div style="font-size:0.82rem; color:var(--text-muted);">
                Budget: <strong>${inr(c.budgetPerInfluencer)}</strong> · ${esc(c.offerType)} · ${esc(c.targetLanguage || 'Multi')} (${esc(c.targetRegion || 'Pan-India')})
              </div>
              ${c.releaseOrAuditionDate ? `<div style="font-size:0.78rem;"><strong>Release / Audition:</strong> ${esc(c.releaseOrAuditionDate)}</div>` : ''}
              ${c.mandatoryHashtags ? `<div style="font-size:0.78rem; color:var(--crimson-dark);">${esc(c.mandatoryHashtags)}</div>` : ''}
              ${c.talkingPoints ? `<div style="font-size:0.78rem; background:var(--bg-ivory); padding:8px; border-radius:8px;">${esc(c.talkingPoints)}</div>` : ''}
              <div style="display:flex; gap:8px; margin-top:auto;">
                ${c.posterOrMediaKitUrl ? `<a href="${esc(c.posterOrMediaKitUrl)}" target="_blank" rel="noopener noreferrer" class="btn btn-outline-dark btn-sm">Media Kit ↗</a>` : ''}
                <button type="button" class="btn btn-primary btn-sm" data-mp-use-camp-id="${c.id}" style="flex:1;">Select &amp; Invite Influencers →</button>
              </div>
            </div>
          `).join('') : '<div class="card" style="grid-column:1 / -1; padding:28px; text-align:center;">No movie promotion campaign briefs yet. Click "+ Create Promotion Campaign" above.</div>'}
        </div>
      ` : ''}
    `;
  }

  function bindEvents() {
    document.getElementById('mp-open-create-camp-btn')?.addEventListener('click', openCreateCampaignModal);
    document.getElementById('mp-inline-create-btn')?.addEventListener('click', openCreateCampaignModal);
    document.querySelectorAll('[data-mp-tab]').forEach(btn => {
      btn.addEventListener('click', () => {
        mpState.subtab = btn.dataset.mpTab;
        document.getElementById('dash-view').innerHTML = renderHtml();
        bindEvents();
      });
    });

    document.querySelectorAll('[data-mp-use-camp-id]').forEach(btn => {
      btn.addEventListener('click', () => {
        mpState.selectedCampaignId = Number(btn.dataset.mpUseCampId);
        mpState.selectedKeys = [];
        mpState.subtab = 'directory';
        document.getElementById('dash-view').innerHTML = renderHtml();
        bindEvents();
      });
    });

    document.getElementById('mp-active-camp-select')?.addEventListener('change', (ev) => {
      mpState.selectedCampaignId = Number(ev.target.value);
      mpState.selectedKeys = [];
      document.getElementById('dash-view').innerHTML = renderHtml();
      bindEvents();
    });

    const syncBulkBtn = () => {
      const bulkBar = document.getElementById('mp-bulk-bar');
      const bulkCnt = document.getElementById('mp-bulk-count');
      const bulkBtn = document.getElementById('mp-send-selected-btn');
      const n = mpState.selectedKeys.length;
      const camp = getActiveCampaign();
      const projName = camp ? titleCase(camp.movieTitle || 'Campaign') : '';
      if (bulkBar) bulkBar.style.display = n > 0 ? 'flex' : 'none';
      if (bulkCnt) bulkCnt.textContent = projName ? `${n} creator${n === 1 ? '' : 's'} selected for "${projName}"` : `${n} creator${n === 1 ? '' : 's'} selected`;
      if (bulkBtn) {
        bulkBtn.disabled = n === 0;
        bulkBtn.textContent = `Send Invite to Selected (${n})`;
      }
    };

    document.querySelectorAll('.mp-inf-chk').forEach(chk => {
      chk.addEventListener('change', () => {
        const k = chk.dataset.mpChkKey;
        if (chk.checked) {
          if (!mpState.selectedKeys.includes(k)) mpState.selectedKeys.push(k);
        } else {
          mpState.selectedKeys = mpState.selectedKeys.filter(x => x !== k);
        }
        const card = chk.closest('.artist-card');
        if (card) card.style.border = chk.checked ? '2px solid var(--crimson)' : '';
        syncBulkBtn();
      });
    });

    document.getElementById('mp-select-all-btn')?.addEventListener('click', () => {
      const active = getActiveCampaign();
      mpState.selectedKeys = (mpState.influencers || [])
        .filter(inf => !active || !isAlreadyInvited(inf, active.id))
        .map(infKey);
      document.getElementById('dash-view').innerHTML = renderHtml();
      bindEvents();
    });

    document.getElementById('mp-clear-sel-btn')?.addEventListener('click', () => {
      mpState.selectedKeys = [];
      document.getElementById('dash-view').innerHTML = renderHtml();
      bindEvents();
    });

    document.getElementById('mp-send-selected-btn')?.addEventListener('click', async (ev) => {
      const targets = (mpState.influencers || [])
        .filter(inf => mpState.selectedKeys.includes(infKey(inf)))
        .map(inf => ({ influencerId: inf.influencerId, talentProfileId: inf.talentProfileId }));
      await sendDirectCampaignInvites(targets, ev.currentTarget);
    });

    document.querySelectorAll('[data-mp-quick-idx]').forEach(btn => {
      btn.addEventListener('click', async () => {
        const inf = mpState.influencers[Number(btn.dataset.mpQuickIdx)];
        if (!inf) return;
        await sendDirectCampaignInvites([{ influencerId: inf.influencerId, talentProfileId: inf.talentProfileId }], btn);
      });
    });

    document.getElementById('mpf-prof-type')?.addEventListener('change', async (ev) => {
      mpState.filters.professionalType = ev.target.value || 'ALL';
      await render();
    });

    document.getElementById('mp-dir-filter-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      mpState.filters.professionalType = document.getElementById('mpf-prof-type')?.value || 'ALL';
      mpState.filters.q = document.getElementById('mpf-q').value.trim();
      mpState.filters.niche = document.getElementById('mpf-niche').value.trim();
      mpState.filters.followerTier = document.getElementById('mpf-tier').value;
      mpState.filters.minEngagement = document.getElementById('mpf-eng').value.trim();
      mpState.filters.language = document.getElementById('mpf-lang').value.trim();
      await render();
    });
    document.getElementById('mpf-reset')?.addEventListener('click', async () => {
      mpState.filters = { professionalType: 'ALL', q: '', niche: '', followerTier: 'ALL', minEngagement: '', language: '' };
      await render();
    });

    document.querySelectorAll('[data-mp-req-idx]').forEach(btn => {
      btn.addEventListener('click', () => openSendRequestModal(mpState.influencers[Number(btn.dataset.mpReqIdx)]));
    });
    document.querySelectorAll('[data-mp-review-idx]').forEach(btn => {
      btn.addEventListener('click', () => openReviewDeliverableModal(mpState.requests[Number(btn.dataset.mpReviewIdx)]));
    });
    document.querySelectorAll('[data-mp-undo-idx]').forEach(btn => {
      btn.addEventListener('click', async () => {
        const r = mpState.requests[Number(btn.dataset.mpUndoIdx)];
        if (!r) return;
        if (!confirm(`Withdraw promotion request ${r.requestCode} sent to ${r.influencerName}?`)) return;
        btn.disabled = true;
        try {
          await EW.api(`/api/dashboard/movie-promotions/requests/${r.id}`, { method: 'DELETE' });
          EW.toast(`Request ${r.requestCode} withdrawn.`);
          await render();
        } catch (err) {
          EW.toast(err.message || 'Unable to withdraw request.', 'error');
          btn.disabled = false;
        }
      });
    });

    document.querySelectorAll('[data-mp-escrow-idx]').forEach(btn => {
      btn.addEventListener('click', () => fundEscrowRazorpay(mpState.requests[Number(btn.dataset.mpEscrowIdx)], btn));
    });
    document.querySelectorAll('[data-mp-boost-idx]').forEach(btn => {
      btn.addEventListener('click', () => boostRequestRazorpay(mpState.requests[Number(btn.dataset.mpBoostIdx)], btn));
    });
  }

  async function render() {
    document.getElementById('dash-view').innerHTML = `
      <div class="card" style="padding:48px; text-align:center;">
        <div class="ew-spinner" style="margin:0 auto 12px;"></div>
        <div style="font-weight:700; color:var(--text-muted);">Loading Movie Promotions &amp; Influencers...</div>
      </div>`;
    await fetchAllData();
    document.getElementById('dash-view').innerHTML = renderHtml();
    bindEvents();
  }

  window.EW_MOVIE_PROMOS = { render };
})();
