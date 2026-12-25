(() => {
  'use strict';

  const esc = (v) => window.EW ? window.EW.esc(v) : String(v ?? '');
  const money = (v) => window.EW ? window.EW.formatInr(v) : '₹' + Number(v || 0).toLocaleString('en-IN');

  const DEFAULT_CTX = {
    containerId: 'dash-view',
    apiPrefix: '/api/dashboard',
    projectsUrl: '/api/dashboard/projects?filter=ALL',
    topBannerHtml: null,
    requireApproved: null
  };
  let modCtx = { ...DEFAULT_CTX };
  function configure(next = {}) {
    modCtx = { ...DEFAULT_CTX, ...(next || {}) };
  }
  const getViewBox = () => document.getElementById(modCtx.containerId || 'dash-view');
  const resolveCoordUrl = (url) => {
    const u = String(url || '');
    if (u === '/api/dashboard/projects?filter=ALL') return modCtx.projectsUrl || u;
    const prefix = modCtx.apiPrefix || '/api/dashboard';
    if (prefix !== '/api/dashboard' && u.startsWith('/api/dashboard/')) {
      return prefix + u.slice('/api/dashboard'.length);
    }
    return u;
  };
  const cApi = (url, opts) => window.EW.api(resolveCoordUrl(url), opts);
  const ensureApproved = () => {
    if (typeof modCtx.requireApproved === 'function' && !modCtx.requireApproved()) {
      window.EW?.toast('Your account must be Approved by Admin before sending requests.', 'error');
      return false;
    }
    return true;
  };
  const opBadgeCls = (val) => {
    if (window.EW_OPS?.opBadge) return window.EW_OPS.opBadge(val);
    const v = String(val || '').toLowerCase();
    if (['selected', 'completed', 'signed', 'confirmed', 'offer_accepted', 'reimbursed', 'verified', 'accepted', 'committed', 'paid'].includes(v)) return 'badge-approved';
    if (['cancelled', 'terminated', 'closed', 'declined', 'rejected', 'offer_declined'].includes(v)) return 'badge-rejected';
    return 'badge-pending';
  };

  function launchRazorpayCheckout({ amountInr, description, receipt, metadata, buttonEl, onVerified }) {
    if (!window.EWRazorpay || typeof window.EWRazorpay.checkout !== 'function') {
      EW.toast('Razorpay checkout script is not loaded. Refresh the page and try again.', 'error');
      return;
    }
    window.EWRazorpay.checkout({
      amount: amountInr,
      currency: 'INR',
      description: description || 'Entertainment World Payment',
      receipt: String(receipt || 'EW-PAY').slice(0, 40),
      showMethodPicker: false,
      metadata: metadata || {},
      buttonEl,
      loadingText: 'Opening Razorpay...',
      onSuccess: async (verifyRes) => {
        try {
          await onVerified(verifyRes);
        } catch (err) {
          EW.toast(err?.message || 'Payment verified on Razorpay, but updating status failed.', 'error');
        }
      },
      onFailure: (err) => {
        EW.toast(err?.message || 'Razorpay payment failed.', 'error');
      },
      onDismiss: () => {
        EW.toast('Razorpay checkout closed. Request remains unchanged.', 'info');
      }
    });
  }

  function avatarHtml(logoUrl, name, size = 48) {
    const label = String(name || 'P').trim();
    const initials = label.split(/\s+/).slice(0, 2).map(w => w[0] || '').join('').toUpperCase() || 'P';
    if (logoUrl) {
      return `<img src="${esc(logoUrl)}" alt="${esc(label)}" style="width:${size}px; height:${size}px; border-radius:12px; object-fit:cover; border:1px solid var(--border-light); flex-shrink:0;" onerror="this.style.display='none'; if(this.nextElementSibling) this.nextElementSibling.style.display='grid';"><div style="display:none; width:${size}px; height:${size}px; border-radius:12px; background:linear-gradient(135deg,var(--crimson),#8B1D3B); color:#fff; font-weight:800; place-items:center; flex-shrink:0; font-size:${Math.round(size * 0.36)}px;">${esc(initials)}</div>`;
    }
    return `<div style="width:${size}px; height:${size}px; border-radius:12px; background:linear-gradient(135deg,var(--crimson),#8B1D3B); color:#fff; font-weight:800; display:grid; place-items:center; flex-shrink:0; font-size:${Math.round(size * 0.36)}px;">${esc(initials)}</div>`;
  }

  function renderVideoPlayerHtml(rawUrl) {
    const url = String(rawUrl || '').trim();
    if (!url) return '';
    const ytMatch = url.match(/(?:youtube\.com\/(?:watch\?v=|embed\/|shorts\/)|youtu\.be\/)([A-Za-z0-9_-]{6,})/i);
    if (ytMatch) {
      return `<iframe src="https://www.youtube.com/embed/${ytMatch[1]}" title="Event Video" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen style="width:100%;aspect-ratio:16/9;border:0;border-radius:10px;background:#000;"></iframe>`;
    }
    const vimeoMatch = url.match(/vimeo\.com\/(?:video\/)?(\d+)/i);
    if (vimeoMatch) {
      return `<iframe src="https://player.vimeo.com/video/${vimeoMatch[1]}" title="Event Video" allow="autoplay; fullscreen; picture-in-picture" allowfullscreen style="width:100%;aspect-ratio:16/9;border:0;border-radius:10px;background:#000;"></iframe>`;
    }
    const isDirect = /\.(mp4|webm|ogg|mov|m4v)(\?.*)?$/i.test(url) || url.startsWith('/api/organizer/media/') || url.startsWith('/uploads/');
    if (isDirect) {
      return `<video controls playsinline style="width:100%;max-height:340px;border-radius:10px;background:#000;" src="${esc(url)}"></video>`;
    }
    return `<div style="padding:12px;border-radius:10px;background:var(--bg-ivory);border:1px solid var(--border-light);display:flex;justify-content:space-between;align-items:center;gap:10px;">
      <span>🎬 External Event Video</span>
      <a href="${esc(url)}" target="_blank" rel="noopener noreferrer" class="btn btn-primary btn-sm">Watch Video ↗</a>
    </div>`;
  }

  function openHostedEventMediaModal({ title, subtitle = '', photos = [], videos = [], onBack = null }) {
    const cleanPhotos = (Array.isArray(photos) ? photos : []).filter(Boolean);
    const cleanVideos = (Array.isArray(videos) ? videos : []).filter(Boolean);
    document.getElementById('am-title').textContent = `${title || 'Event Media'} — Photos (${cleanPhotos.length}) & Videos (${cleanVideos.length})`;
    document.getElementById('am-body').innerHTML = `
      ${subtitle ? `<p style="font-size:0.84rem; color:var(--text-muted); margin:0 0 12px;">${esc(subtitle)}</p>` : ''}
      ${onBack ? `<div style="margin-bottom:12px;"><button type="button" id="ew-ev-media-back" class="btn btn-outline-dark btn-sm">← Back to Company Details</button></div>` : ''}
      ${cleanPhotos.length ? `
        <div style="margin-bottom:16px;">
          <h4 style="margin:0 0 8px;">Photos (${cleanPhotos.length})</h4>
          <div style="border-radius:12px; overflow:hidden; background:#14131B; border:1px solid var(--border-light); text-align:center;">
            <img id="ew-ev-active-photo" src="${esc(cleanPhotos[0])}" alt="${esc(title)}" style="width:100%; max-height:360px; object-fit:contain; display:block; margin:0 auto;">
          </div>
          <div style="display:flex; justify-content:space-between; align-items:center; margin:8px 0 6px; gap:8px; flex-wrap:wrap;">
            <span id="ew-ev-photo-counter" style="font-size:0.78rem; color:var(--text-muted); font-weight:600;">Photo 1 of ${cleanPhotos.length}</span>
            <a id="ew-ev-photo-open" href="${esc(cleanPhotos[0])}" target="_blank" rel="noopener noreferrer" class="btn btn-outline-dark btn-sm">Open Full Size ↗</a>
          </div>
          ${cleanPhotos.length > 1 ? `
            <div style="display:flex; gap:8px; overflow-x:auto; padding:4px 0;">
              ${cleanPhotos.map((u, i) => `
                <button type="button" class="ew-ev-thumb-pick" data-idx="${i}" data-url="${esc(u)}" style="padding:0; border:2px solid ${i === 0 ? 'var(--crimson)' : 'var(--border-light)'}; border-radius:8px; overflow:hidden; background:none; cursor:pointer; flex-shrink:0;">
                  <img src="${esc(u)}" alt="Thumb ${i + 1}" style="width:74px; height:56px; object-fit:cover; display:block;">
                </button>`).join('')}
            </div>` : ''}
        </div>` : ''}
      ${cleanVideos.length ? `
        <div>
          <h4 style="margin:0 0 8px;">Videos (${cleanVideos.length})</h4>
          <div style="display:grid; gap:10px;">
            ${cleanVideos.map((vUrl, idx) => `
              <div style="border:1px solid var(--border-light); border-radius:12px; padding:10px; background:var(--bg-ivory);">
                <div style="font-size:0.78rem; font-weight:700; margin-bottom:6px;">🎬 Video ${idx + 1}</div>
                ${renderVideoPlayerHtml(vUrl)}
              </div>`).join('')}
          </div>
        </div>` : ''}
      ${!cleanPhotos.length && !cleanVideos.length ? '<p style="color:var(--text-muted);">No photos or videos uploaded for this event yet.</p>' : ''}
    `;
    document.getElementById('artist-modal').classList.add('open');

    document.getElementById('ew-ev-media-back')?.addEventListener('click', () => {
      if (typeof onBack === 'function') onBack();
    });
    document.querySelectorAll('.ew-ev-thumb-pick').forEach((btn) => {
      btn.addEventListener('click', () => {
        const url = btn.dataset.url;
        const idx = Number(btn.dataset.idx);
        const stage = document.getElementById('ew-ev-active-photo');
        const link = document.getElementById('ew-ev-photo-open');
        const counter = document.getElementById('ew-ev-photo-counter');
        if (stage) stage.src = url;
        if (link) link.href = url;
        if (counter) counter.textContent = `Photo ${idx + 1} of ${cleanPhotos.length}`;
        document.querySelectorAll('.ew-ev-thumb-pick').forEach((x) => {
          x.style.borderColor = x === btn ? 'var(--crimson)' : 'var(--border-light)';
        });
      });
    });
  }

  function linkifyIfUrl(val) {
    const text = String(val || '').trim();
    if (!text) return '';
    const urlMatch = text.match(/https?:\/\/[^\s|]+/i);
    if (!urlMatch) return esc(text);
    const url = urlMatch[0];
    return esc(text).replace(esc(url), `<a href="${esc(url)}" target="_blank" rel="noopener noreferrer" style="color:var(--crimson); font-weight:600; text-decoration:underline;">${esc(url)} ↗</a>`);
  }

  function openAboutEventModal({ ev, companyName, organizerUserId, onCompanyDetails = null, onRequestEvent = null, onBack = null }) {
    const info = ev?.customerUpdateInfo || {};
    const title = ev?.eventName || ev?.title || info.eventNameAndType || 'Event Details';
    const photos = Array.isArray(ev?.photos) && ev.photos.length ? ev.photos : (ev?.imageUrl ? [ev.imageUrl] : []);
    const videos = Array.isArray(ev?.videos) ? ev.videos : [];
    const fields = [
      ['Event / Venue Name & Type', info.eventNameAndType || `${title}${ev?.eventType ? ` (${ev.eventType})` : ''}`],
      ['Date & Timings', info.dateAndTimings || (ev?.eventDate || ev?.date || '')],
      ['Location / Address / Link', info.venueOrLink || ev?.city || ev?.location || ''],
      ['Space & Setup Facilities', info.spaceFacilities],
      ['Technical & AV Facilities', info.technicalAvFacilities],
      ['Food & Hospitality', info.foodHospitality],
      ['Parking & Security', info.parkingSecurity],
      ['Extra Services / Updates', info.extraServicesUpdates],
      ['Contact Details', info.contactPerson],
      ['Tone & Format', info.formatNeeded]
    ].filter(([, val]) => Boolean(String(val || '').trim()));

    document.getElementById('am-title').textContent = `About Event — ${title}`;
    document.getElementById('am-body').innerHTML = `
      <div style="display:grid; gap:12px;">
        ${onBack ? `<div><button type="button" id="ew-about-ev-back" class="btn btn-outline-dark btn-sm">← Back to Company Details</button></div>` : ''}
        <div style="display:flex; gap:12px; align-items:center; flex-wrap:wrap; padding:12px; border-radius:12px; background:var(--bg-ivory); border:1px solid var(--border-light);">
          ${photos[0] ? `<img src="${esc(photos[0])}" alt="${esc(title)}" style="width:84px; height:64px; object-fit:cover; border-radius:8px; flex-shrink:0;">` : ''}
          <div style="flex:1; min-width:200px;">
            <div style="display:flex; gap:6px; align-items:center; flex-wrap:wrap; margin-bottom:4px;">
              ${ev?.eventType || ev?.category ? `<span class="badge badge-neutral">${esc(ev.eventType || ev.category)}</span>` : ''}
              ${ev?.status ? `<span class="badge ${EW_OPS.opBadge(ev.status)}">${esc(ev.status)}</span>` : ''}
              ${info.hasInfo ? `<span class="badge badge-approved">✓ Event &amp; Facility Info Provided</span>` : '<span class="badge badge-neutral">Standard Event Listing</span>'}
            </div>
            <strong style="font-size:1rem;">${esc(title)}</strong>
            <div style="font-size:0.8rem; color:var(--text-muted); margin-top:2px;">
              ${companyName ? `Hosted by <strong>${esc(companyName)}</strong> · ` : ''}📍 ${esc(ev?.city || ev?.location || 'India')} · 📅 ${esc(ev?.eventDate || ev?.date || 'TBD')}
              ${ev?.expectedGuests ? ` · 👥 ${ev.expectedGuests} Guests` : ''}
            </div>
          </div>
        </div>

        ${ev?.description ? `<p style="margin:0; font-size:0.86rem; color:var(--text-body); line-height:1.45;">${esc(ev.description)}</p>` : ''}

        ${info.extraServicesUpdates ? `
          <div style="padding:10px 12px; border-radius:10px; background:#FEF3C7; border:1px solid #F59E0B; font-size:0.84rem; color:#78350F;">
            <strong>🔔 Important Update &amp; Extra Services:</strong> ${esc(info.extraServicesUpdates)}
          </div>` : ''}

        <div style="display:grid; grid-template-columns:repeat(auto-fit, minmax(230px, 1fr)); gap:8px;">
          ${fields.map(([label, val]) => `
            <div style="padding:9px 11px; border:1px solid var(--border-light); border-radius:10px; background:#fff;">
              <div style="font-size:0.7rem; font-weight:700; color:var(--text-muted); text-transform:uppercase;">${esc(label)}</div>
              <div style="font-size:0.84rem; color:var(--text-dark); margin-top:3px; word-break:break-word;">${linkifyIfUrl(val)}</div>
            </div>`).join('')}
        </div>

        ${!info.hasInfo ? `<p style="margin:0; font-size:0.82rem; color:var(--text-muted); font-style:italic;">The event management team has not yet added custom facility or customer update details for this event. Showing standard event listing information above.</p>` : ''}

        ${info.formattedMessage ? `
          <div style="padding:10px 12px; border-radius:10px; background:var(--bg-ivory); border:1px solid var(--border-light);">
            <div style="display:flex; justify-content:space-between; align-items:center; gap:8px; margin-bottom:6px; flex-wrap:wrap;">
              <strong style="font-size:0.82rem;">Customer Brief (${esc(info.formatNeeded || 'WhatsApp Message')})</strong>
              <button type="button" id="ew-about-ev-copy" class="btn btn-outline-dark btn-sm">📋 Copy Brief</button>
            </div>
            <pre style="white-space:pre-wrap; font-family:inherit; font-size:0.8rem; margin:0; color:var(--text-dark);">${esc(info.formattedMessage)}</pre>
          </div>` : ''}

        <div style="display:flex; gap:8px; flex-wrap:wrap; justify-content:flex-end; margin-top:4px;">
          ${(photos.length || videos.length) ? `<button type="button" id="ew-about-ev-media" class="btn btn-outline-dark btn-sm">📷 Photos &amp; Videos (${photos.length}P · ${videos.length}V)</button>` : ''}
          ${onCompanyDetails && organizerUserId ? `<button type="button" id="ew-about-ev-company" class="btn btn-outline-dark btn-sm">Company Details</button>` : ''}
          ${onRequestEvent ? `<button type="button" id="ew-about-ev-req" class="btn btn-primary btn-sm">Send Request to Event →</button>` : ''}
        </div>
      </div>
    `;
    document.getElementById('artist-modal').classList.add('open');

    document.getElementById('ew-about-ev-back')?.addEventListener('click', () => onBack());
    document.getElementById('ew-about-ev-copy')?.addEventListener('click', async () => {
      try { await navigator.clipboard.writeText(info.formattedMessage || ''); EW.toast('Event information copied!'); } catch (_) { EW.toast('Ready to copy'); }
    });
    document.getElementById('ew-about-ev-media')?.addEventListener('click', () => {
      openHostedEventMediaModal({
        title,
        subtitle: `${ev?.eventType || ev?.category || 'Event'} · Hosted by ${companyName || ''}`,
        photos,
        videos,
        onBack: () => openAboutEventModal({ ev, companyName, organizerUserId, onCompanyDetails, onRequestEvent, onBack })
      });
    });
    document.getElementById('ew-about-ev-company')?.addEventListener('click', () => onCompanyDetails());
    document.getElementById('ew-about-ev-req')?.addEventListener('click', () => onRequestEvent());
  }

  function openAboutVendorItemModal({ item, itemKind = 'VENUE', companyName, vendorUid, onCompanyDetails = null, onRequestItem = null, onBack = null }) {
    const info = item?.customerUpdateInfo || {};
    const isVenue = String(itemKind).toUpperCase() === 'VENUE';
    const title = item?.venueName || item?.serviceName || item?.title || info.serviceOrVenueNameType || (isVenue ? 'Venue Details' : 'Service Package Details');
    const photos = Array.isArray(item?.photos) && item.photos.length ? item.photos : (item?.coverImageUrl || item?.imageUrl ? [item.coverImageUrl || item.imageUrl] : []);
    const videos = Array.isArray(item?.videos) ? item.videos : [];
    const fields = [
      [isVenue ? 'Venue / Stage Name & Type' : 'Service Package & Category', info.serviceOrVenueNameType || `${title} (${item?.venueType || item?.vendorCategory || item?.category || ''})`],
      ['Availability & Shift Timings', info.availabilityAndHours],
      [isVenue ? 'Location / Access / Maps Link' : 'Service Area / Base Location', info.locationAndMapOrCoverage || item?.address || item?.location || item?.city || ''],
      [isVenue ? 'Space, Seating & Crew Rooms' : 'Setup, Rigging & Crew Included', info.spaceAndSetupFacilities],
      [isVenue ? 'Technical, Power & AV Support' : 'Technical Specs, Power & Gear', info.technicalPowerAv],
      [isVenue ? 'Food & Crew Hospitality' : 'Crew Support & Hospitality', info.cateringAndCrewSupport],
      [isVenue ? 'Parking, Truck Bay & Security' : 'Logistics, Access & Security', info.parkingAccessSecurity],
      ['Booking Terms, Rates & Updates', info.bookingTermsAndUpdates],
      ['Site / Service Coordinator Contact', info.coordinatorContact],
      ['Brief Format', info.shareFormat]
    ].filter(([, val]) => Boolean(String(val || '').trim()));

    document.getElementById('am-title').textContent = `About ${isVenue ? 'Venue' : 'Service'} — ${title}`;
    document.getElementById('am-body').innerHTML = `
      <div style="display:grid; gap:12px;">
        ${onBack ? `<div><button type="button" id="ew-about-vnd-back" class="btn btn-outline-dark btn-sm">← Back to Company Details</button></div>` : ''}
        <div style="display:flex; gap:12px; align-items:center; flex-wrap:wrap; padding:12px; border-radius:12px; background:var(--bg-ivory); border:1px solid var(--border-light);">
          ${photos[0] ? `<img src="${esc(photos[0])}" alt="${esc(title)}" style="width:84px; height:64px; object-fit:cover; border-radius:8px; flex-shrink:0;">` : ''}
          <div style="flex:1; min-width:200px;">
            <div style="display:flex; gap:6px; align-items:center; flex-wrap:wrap; margin-bottom:4px;">
              <span class="badge badge-neutral">${esc(item?.venueType || item?.vendorCategory || item?.category || itemKind)}</span>
              ${info.hasInfo ? `<span class="badge badge-approved">✓ Facility &amp; Rate Info Provided</span>` : '<span class="badge badge-neutral">Standard Listing</span>'}
              ${(item?.pricePerDay || item?.price) ? `<span class="badge badge-approved">${money(item.pricePerDay || item.price)}${item.pricingUnit ? ' / ' + esc(item.pricingUnit) : '/day'}</span>` : ''}
            </div>
            <strong style="font-size:1rem;">${esc(title)}</strong>
            <div style="font-size:0.8rem; color:var(--text-muted); margin-top:2px;">
              ${companyName ? `Partner: <strong>${esc(companyName)}</strong> · ` : ''}📍 ${esc(item?.city || item?.location || item?.vendorCity || 'India')}
              ${item?.maxCapacity ? ` · 👥 Cap: ${item.minCapacity || 0}–${item.maxCapacity}` : ''}
            </div>
          </div>
        </div>

        ${item?.description ? `<p style="margin:0; font-size:0.86rem; color:var(--text-body); line-height:1.45;">${esc(item.description)}</p>` : ''}

        ${info.bookingTermsAndUpdates ? `
          <div style="padding:10px 12px; border-radius:10px; background:#FEF3C7; border:1px solid #F59E0B; font-size:0.84rem; color:#78350F;">
            <strong>📋 Terms, Pricing &amp; Recent Updates:</strong> ${esc(info.bookingTermsAndUpdates)}
          </div>` : ''}

        <div style="display:grid; grid-template-columns:repeat(auto-fit, minmax(230px, 1fr)); gap:8px;">
          ${fields.map(([label, val]) => `
            <div style="padding:9px 11px; border:1px solid var(--border-light); border-radius:10px; background:#fff;">
              <div style="font-size:0.7rem; font-weight:700; color:var(--text-muted); text-transform:uppercase;">${esc(label)}</div>
              <div style="font-size:0.84rem; color:var(--text-dark); margin-top:3px; word-break:break-word;">${linkifyIfUrl(val)}</div>
            </div>`).join('')}
        </div>

        ${!info.hasInfo ? `<p style="margin:0; font-size:0.82rem; color:var(--text-muted); font-style:italic;">The vendor has not yet added custom facility or client brief details for this listing. Standard profile &amp; catalog specifications are shown above.</p>` : ''}

        ${info.formattedMessage ? `
          <div style="padding:10px 12px; border-radius:10px; background:var(--bg-ivory); border:1px solid var(--border-light);">
            <div style="display:flex; justify-content:space-between; align-items:center; gap:8px; margin-bottom:6px; flex-wrap:wrap;">
              <strong style="font-size:0.82rem;">Production Vendor Brief (${esc(info.shareFormat || 'WhatsApp Quote / Brief')})</strong>
              <button type="button" id="ew-about-vnd-copy" class="btn btn-outline-dark btn-sm">📋 Copy Brief</button>
            </div>
            <pre style="white-space:pre-wrap; font-family:inherit; font-size:0.8rem; margin:0; color:var(--text-dark);">${esc(info.formattedMessage)}</pre>
          </div>` : ''}

        <div style="display:flex; gap:8px; flex-wrap:wrap; justify-content:flex-end; margin-top:4px;">
          ${(photos.length || videos.length) ? `<button type="button" id="ew-about-vnd-media" class="btn btn-outline-dark btn-sm">📷 Photos &amp; Videos (${photos.length}P · ${videos.length}V)</button>` : ''}
          ${onCompanyDetails && vendorUid ? `<button type="button" id="ew-about-vnd-company" class="btn btn-outline-dark btn-sm">Company Details</button>` : ''}
          ${onRequestItem ? `<button type="button" id="ew-about-vnd-req" class="btn btn-primary btn-sm">Send Request →</button>` : ''}
        </div>
      </div>
    `;
    document.getElementById('artist-modal').classList.add('open');

    document.getElementById('ew-about-vnd-back')?.addEventListener('click', () => onBack());
    document.getElementById('ew-about-vnd-copy')?.addEventListener('click', async () => {
      try { await navigator.clipboard.writeText(info.formattedMessage || ''); EW.toast('Vendor information copied!'); } catch (_) { EW.toast('Ready to copy'); }
    });
    document.getElementById('ew-about-vnd-media')?.addEventListener('click', () => {
      openHostedEventMediaModal({
        title,
        subtitle: `${item?.venueType || item?.vendorCategory || item?.category || itemKind} · Partner: ${companyName || ''}`,
        photos,
        videos,
        onBack: () => openAboutVendorItemModal({ item, itemKind, companyName, vendorUid, onCompanyDetails, onRequestItem, onBack })
      });
    });
    document.getElementById('ew-about-vnd-company')?.addEventListener('click', () => onCompanyDetails());
    document.getElementById('ew-about-vnd-req')?.addEventListener('click', () => onRequestItem());
  }

  async function openExplorePartnerModal(partnerUserId, partnerType, partnerName, onUpdated) {
    if (!partnerUserId) {
      EW.toast('Partner account reference not available.', 'error');
      return;
    }
    document.getElementById('am-title').textContent = `Company Works & Ratings — ${partnerName || 'Partner'}`;
    document.getElementById('am-body').innerHTML = '<p>Loading company profile, works &amp; ratings...</p>';
    document.getElementById('artist-modal').classList.add('open');

    const loadAndRender = async (preselectWork = null) => {
      const data = await cApi(`/api/dashboard/partners/${partnerUserId}/works?partnerType=${encodeURIComponent(partnerType || '')}`);
      const p = data.profile || {};
      const works = data.works || [];
      const revs = data.reviews || [];

      const workOptions = [
        `<option value="OVERALL::0::${esc(p.companyName || partnerName || 'Company')}">Overall Company (${esc(p.companyName || '')})</option>`,
        ...works.map(w => `<option value="${esc(w.workType)}::${w.workId || 0}::${esc(w.title)}" ${preselectWork && String(preselectWork.workId) === String(w.workId) && preselectWork.workType === w.workType ? 'selected' : ''}>${esc(w.workType)}: ${esc(w.title)}</option>`)
      ].join('');

      document.getElementById('am-body').innerHTML = `
        <div style="padding:14px; border:1px solid var(--border-light); border-radius:14px; background:var(--bg-ivory); margin-bottom:14px;">
          ${p.coverImageUrl ? `<img src="${esc(p.coverImageUrl)}" style="width:100%; height:130px; object-fit:cover; border-radius:10px; margin-bottom:10px;">` : ''}
          <div style="display:flex; gap:12px; align-items:center; flex-wrap:wrap;">
            ${avatarHtml(p.logoUrl, p.companyName || p.fullName, 58)}
            <div style="flex:1; min-width:180px;">
              <div style="display:flex; align-items:center; gap:8px; flex-wrap:wrap;">
                <strong style="font-size:1.08rem;">${esc(p.companyName || p.fullName)}</strong>
                ${p.verified ? '<span class="badge badge-approved">✓ Verified</span>' : ''}
              </div>
              <div style="font-size:0.82rem; color:var(--text-muted);">${esc(p.specialization || '')} · ${esc(p.city || 'India')}</div>
              <div style="font-size:0.82rem; color:#B45309; font-weight:700; margin-top:2px;">★ ${Number(data.avgRating || 0).toFixed(1)} / 5 (${data.ratingCount || 0} ratings · 💬 ${data.commentCount || 0} reviews)</div>
            </div>
          </div>
          ${p.bio ? `<p style="font-size:0.84rem; margin:10px 0 0;">${esc(p.bio)}</p>` : ''}
          ${p.aboutUs && p.aboutUs !== p.bio ? `<p style="font-size:0.82rem; color:var(--text-muted); margin:6px 0 0;">${esc(p.aboutUs)}</p>` : ''}
          <div style="display:grid; grid-template-columns:repeat(auto-fit,minmax(190px,1fr)); gap:6px; margin-top:10px; padding-top:10px; border-top:1px solid var(--border-light); font-size:0.78rem;">
            ${p.fullName ? `<div><strong>Representative:</strong> ${esc(p.fullName)}</div>` : ''}
            ${p.email ? `<div><strong>Email:</strong> ${esc(p.email)}</div>` : ''}
            ${p.phone ? `<div><strong>Contact:</strong> ${esc(p.phone)}</div>` : ''}
            ${(p.address || p.area || p.city) ? `<div><strong>Address:</strong> ${esc([p.address, p.area, p.city, p.state].filter(Boolean).join(', '))}</div>` : ''}
            ${p.socialLinks ? `<div><strong>Social:</strong> ${esc(p.socialLinks)}</div>` : ''}
          </div>
          ${p.website ? `<div style="font-size:0.78rem; margin-top:6px;"><a href="${esc(p.website)}" target="_blank" style="color:var(--crimson); font-weight:700;">${esc(p.website)} ↗</a></div>` : ''}
        </div>

        <h4 style="margin-bottom:8px;">Company Works &amp; Portfolio (${works.length})</h4>
        ${works.length ? `
          <div style="display:grid; grid-template-columns:repeat(auto-fill,minmax(215px,1fr)); gap:10px; margin-bottom:16px;">
            ${works.map((w, wIdx) => {
              const wPhotos = Array.isArray(w.photos) && w.photos.length ? w.photos : (w.imageUrl ? [w.imageUrl] : []);
              const wVideos = Array.isArray(w.videos) && w.videos.length ? w.videos : (w.videoUrl ? [w.videoUrl] : []);
              const hasMedia = wPhotos.length > 0 || wVideos.length > 0;
              return `
              <div style="border:1px solid var(--border-light); border-radius:12px; padding:10px; display:flex; flex-direction:column; gap:4px;">
                ${hasMedia ? `
                  <div class="exp-open-media-btn" data-widx="${wIdx}" title="Click to open photos &amp; videos" style="position:relative; cursor:pointer; border-radius:8px; overflow:hidden; background:#14131B;">
                    ${wPhotos[0] ? `<img src="${esc(wPhotos[0])}" style="width:100%; height:95px; object-fit:cover; display:block;">` : `<div style="width:100%; height:95px; display:grid; place-items:center; color:#fff; font-weight:700; font-size:0.82rem;">🎬 Play Video (${wVideos.length})</div>`}
                    <div style="position:absolute; bottom:5px; right:5px; display:flex; gap:4px;">
                      ${wPhotos.length ? `<span class="badge badge-neutral" style="background:rgba(15,23,42,0.84); color:#fff; font-size:0.66rem;">📷 ${wPhotos.length}</span>` : ''}
                      ${wVideos.length ? `<span class="badge badge-neutral" style="background:rgba(180,28,58,0.9); color:#fff; font-size:0.66rem;">🎬 ${wVideos.length}</span>` : ''}
                    </div>
                  </div>` : ''}
                ${wPhotos.length > 1 ? `<div style="display:flex; gap:4px; overflow-x:auto; margin-top:2px;">${wPhotos.slice(1, 5).map(u => `<img class="exp-open-media-btn" data-widx="${wIdx}" src="${esc(u)}" style="width:40px; height:32px; object-fit:cover; border-radius:5px; border:1px solid var(--border-light); cursor:pointer;">`).join('')}</div>` : ''}
                <div style="display:flex; justify-content:space-between; align-items:center; gap:6px;">
                  <span class="badge badge-neutral" style="font-size:0.68rem;">${esc(w.category || w.workType)}</span>
                  <span style="font-size:0.74rem; color:#B45309; font-weight:700;">★ ${Number(w.avgRating || 0).toFixed(1)} (${w.ratingCount || 0})</span>
                </div>
                <strong style="font-size:0.88rem;">${esc(w.title)}</strong>
                ${w.location || w.date ? `<div style="font-size:0.76rem; color:var(--text-muted);">${esc(w.location || '')} ${w.date ? '· ' + esc(w.date) : ''}</div>` : ''}
                ${w.price ? `<div style="font-size:0.78rem; font-weight:700; color:var(--crimson-dark);">${money(w.price)}</div>` : ''}
                ${w.description ? `<div style="font-size:0.76rem; color:var(--text-body);">${esc(w.description).slice(0, 90)}</div>` : ''}
                <div style="display:flex; gap:4px; margin-top:auto; flex-wrap:wrap;">
                  ${w.workType === 'EVENT' ? `<button type="button" class="btn btn-outline-dark btn-sm exp-about-event-btn" data-widx="${wIdx}" style="flex:1; font-size:0.72rem; padding:4px 8px;">About Event</button>` : ''}
                  ${(w.workType === 'VENUE' || w.workType === 'SERVICE') ? `<button type="button" class="btn btn-outline-dark btn-sm exp-about-vendor-item-btn" data-widx="${wIdx}" style="flex:1; font-size:0.72rem; padding:4px 8px;">${w.workType === 'VENUE' ? 'About Venue' : 'About Service'}</button>` : ''}
                  <button type="button" class="btn btn-outline-dark btn-sm exp-rate-work-btn" data-wt="${esc(w.workType)}" data-wid="${w.workId || 0}" data-title="${esc(w.title)}" style="flex:1; font-size:0.72rem; padding:4px 8px;">★ Rate This Work</button>
                </div>
              </div>`; }).join('')}
          </div>
        ` : '<p style="color:var(--text-muted); font-size:0.84rem; margin-bottom:14px;">No published venues, events, or project items listed yet — you can still rate &amp; review this company below.</p>'}

        <form id="partner-rate-form" style="padding:12px; background:var(--bg-ivory); border-radius:12px; display:grid; gap:8px; margin-bottom:14px;">
          <strong style="font-size:0.9rem;">Rate &amp; Review Work</strong>
          <div style="display:grid; grid-template-columns:1fr auto; gap:8px; align-items:center; flex-wrap:wrap;">
            <select id="pr-work-target" class="form-select">${workOptions}</select>
            <div style="display:flex; gap:4px;">
              ${[1, 2, 3, 4, 5].map(n => `<button type="button" class="btn btn-outline-dark btn-sm pr-star-btn" data-val="${n}" style="padding:4px 9px;">${n}★</button>`).join('')}
            </div>
          </div>
          <textarea id="pr-comment" class="form-textarea" rows="2" placeholder="Share feedback on this company's venue quality, execution, crew support, or past work..."></textarea>
          <div style="display:flex; justify-content:flex-end;">
            <button type="submit" class="btn btn-primary btn-sm">Submit Rating &amp; Comment</button>
          </div>
        </form>

        <h4 style="margin-bottom:8px;">Casting Reviews &amp; Comments (${revs.length})</h4>
        <div style="max-height:200px; overflow-y:auto; display:grid; gap:8px;">
          ${revs.length ? revs.map(r => `
            <div style="padding:9px 11px; border:1px solid var(--border-light); border-radius:10px; font-size:0.84rem;">
              <div style="display:flex; justify-content:space-between; gap:8px;">
                <strong>${esc(r.reviewerCompanyName)} <small style="color:var(--text-muted);">on ${esc(r.workTitle || r.workType)}</small></strong>
                ${r.rating ? `<span style="color:#B45309; font-weight:700;">${'★'.repeat(r.rating)} (${r.rating}/5)</span>` : ''}
              </div>
              ${r.commentText ? `<div style="margin-top:4px;">${esc(r.commentText)}</div>` : ''}
              <div style="font-size:0.72rem; color:var(--text-muted); margin-top:2px;">${esc(String(r.createdAt || '').replace('T', ' ').slice(0, 16))}</div>
            </div>`).join('') : '<p style="color:var(--text-muted); font-size:0.84rem;">No ratings yet. Be the first Casting Studio to review this partner!</p>'}
        </div>`;

      let selectedStars = 5;
      const paintStars = (val) => {
        selectedStars = val;
        document.querySelectorAll('.pr-star-btn').forEach(b => {
          const active = Number(b.dataset.val) <= val;
          b.style.background = active ? '#F59E0B' : '';
          b.style.color = active ? '#fff' : '';
          b.style.borderColor = active ? '#F59E0B' : '';
        });
      };
      paintStars(5);
      document.querySelectorAll('.pr-star-btn').forEach(b => b.addEventListener('click', () => paintStars(Number(b.dataset.val))));

      document.querySelectorAll('.exp-open-media-btn').forEach(el => el.addEventListener('click', () => {
        const w = works[Number(el.dataset.widx)];
        if (!w) return;
        const wPhotos = Array.isArray(w.photos) && w.photos.length ? w.photos : (w.imageUrl ? [w.imageUrl] : []);
        const wVideos = Array.isArray(w.videos) && w.videos.length ? w.videos : (w.videoUrl ? [w.videoUrl] : []);
        openHostedEventMediaModal({
          title: w.title,
          subtitle: `${w.category || w.workType} · ${p.companyName || partnerName || ''}`,
          photos: wPhotos,
          videos: wVideos,
          onBack: () => loadAndRender()
        });
      }));

      document.querySelectorAll('.exp-about-event-btn').forEach(b => b.addEventListener('click', () => {
        const w = works[Number(b.dataset.widx)];
        if (!w) return;
        openAboutEventModal({
          ev: { ...w, eventId: w.workId, eventName: w.title, eventType: w.category, eventDate: w.date, city: w.location },
          companyName: p.companyName || partnerName || '',
          organizerUserId: partnerUserId,
          onBack: () => loadAndRender()
        });
      }));

      document.querySelectorAll('.exp-about-vendor-item-btn').forEach(b => b.addEventListener('click', () => {
        const w = works[Number(b.dataset.widx)];
        if (!w) return;
        openAboutVendorItemModal({
          item: w,
          itemKind: w.workType,
          companyName: p.companyName || partnerName || '',
          vendorUid: partnerUserId,
          onBack: () => loadAndRender()
        });
      }));

      document.querySelectorAll('.exp-rate-work-btn').forEach(b => b.addEventListener('click', () => {
        const sel = document.getElementById('pr-work-target');
        const targetVal = `${b.dataset.wt}::${b.dataset.wid}::${b.dataset.title}`;
        if (sel) sel.value = targetVal;
        document.getElementById('pr-comment')?.focus();
      }));

      document.getElementById('partner-rate-form')?.addEventListener('submit', async (ev) => {
        ev.preventDefault();
        const rawTarget = document.getElementById('pr-work-target')?.value || 'OVERALL::0::Company';
        const [wt, widStr, ...restTitle] = rawTarget.split('::');
        const wTitle = restTitle.join('::');
        await cApi(`/api/dashboard/partners/${partnerUserId}/works/reviews`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            partnerType,
            workType: wt,
            workId: Number(widStr) > 0 ? Number(widStr) : null,
            workTitle: wTitle,
            rating: selectedStars,
            commentText: document.getElementById('pr-comment')?.value || ''
          })
        });
        EW.toast('Rating & review submitted!');
        await loadAndRender();
        if (typeof onUpdated === 'function') await onUpdated();
      });
    };

    try {
      await loadAndRender();
    } catch (err) {
      document.getElementById('am-body').innerHTML = `<p style="color:#9B1C1C;">${esc(err.message)}</p>`;
    }
  }

  async function loadProjectsDropdown(selectedId = '') {
    const projects = await cApi('/api/dashboard/projects?filter=ALL');
    return {
      projects,
      optionsHtml: (includeAll = true) =>
        (includeAll ? '<option value="">All Movie Projects</option>' : '') +
        projects.map(p => `<option value="${p.id}" ${String(p.id) === String(selectedId) ? 'selected' : ''}>${esc(p.projectTitle)} (${esc(p.genre || p.projectType)})</option>`).join('')
    };
  }

  // ==================== 10. PRODUCTION & EVENT COORDINATION ====================
  let evCoordState = { subTab: 'BROWSE', dirFilter: 'ALL', companyUserId: '', q: '', city: '', eventType: '' };

  async function renderEventCoordination() {
    const [{ projects, optionsHtml }, managers, hostedEvents, requests] = await Promise.all([
      loadProjectsDropdown(''),
      cApi('/api/dashboard/event-coordination/managers'),
      cApi('/api/dashboard/event-coordination/hosted-events'),
      cApi('/api/dashboard/event-coordination/requests')
    ]);

    const openHostedEventRequestModal = ({ presetEvent = null, manager = null }) => {
      if (!ensureApproved()) return;
      if (!projects.length) { EW.toast('Create a Movie Project first.', 'error'); return; }
      const availableEvents = presetEvent
        ? [presetEvent]
        : (manager && Array.isArray(manager.hostedEvents) ? manager.hostedEvents : []);
      if (!availableEvents.length) {
        EW.toast('This event management company has not published any hosted event yet. Select a hosted event to send a request.', 'error');
        return;
      }
      const targetCompanyName = presetEvent ? presetEvent.companyName : (manager?.companyName || 'Event Manager');
      const targetManagerId = presetEvent ? presetEvent.organizerUserId : manager?.userId;

      document.getElementById('am-title').textContent = presetEvent
        ? `Request Event — ${presetEvent.eventName}`
        : `Select Hosted Event (${targetCompanyName})`;
      document.getElementById('am-body').innerHTML = `
        <form id="ev-coord-form" style="display:grid; grid-template-columns:1fr 1fr; gap:12px;">
          <div style="grid-column:span 2; padding:10px 12px; background:var(--bg-ivory); border:1px solid var(--border-light); border-radius:10px;">
            <label class="form-label" style="margin-bottom:4px;">Targeted Hosted Event * <span style="font-weight:400;color:var(--text-muted);">(Requests are linked strictly to a hosted event, not a bare profile)</span></label>
            ${presetEvent ? `
              <input type="hidden" name="eventId" value="${presetEvent.eventId}">
              <div style="display:flex; align-items:center; gap:10px;">
                ${presetEvent.imageUrl ? `<img src="${esc(presetEvent.imageUrl)}" alt="${esc(presetEvent.eventName)}" style="width:56px;height:44px;object-fit:cover;border-radius:8px;">` : ''}
                <div>
                  <strong>${esc(presetEvent.eventName)}</strong>
                  <div style="font-size:0.78rem; color:var(--text-muted);">${esc(presetEvent.eventType)} · ${esc(presetEvent.city)} · ${esc(presetEvent.eventDate)} · By ${esc(targetCompanyName)}</div>
                </div>
              </div>
            ` : `
              <select name="eventId" class="form-select" required>
                <option value="">-- Choose a Hosted Event --</option>
                ${availableEvents.map(ev => `<option value="${ev.eventId}">${esc(ev.eventName)} (${esc(ev.eventType)} · ${esc(ev.city)} · ${esc(ev.eventDate)})</option>`).join('')}
              </select>
            `}
          </div>
          <div style="grid-column:span 2;">
            <label class="form-label">Your Movie Project *</label>
            <select name="projectId" class="form-select" required>${optionsHtml(false)}</select>
          </div>
          <div>
            <div style="display:flex; justify-content:space-between; align-items:center; gap:6px; margin-bottom:6px;">
              <label class="form-label" style="margin-bottom:0;">Request Type *</label>
              <button type="button" id="ev-custom-type-btn" class="btn btn-outline-dark btn-sm" style="padding:2px 8px; font-size:0.74rem; line-height:1.2;" title="Enter a custom request type">+ Custom</button>
            </div>
            <select id="ev-request-type-select" name="requestType" class="form-select">
              <option>Shooting Arrangement</option>
              <option>Venue Arrangement</option>
              <option>Production Meeting</option>
              <option>Full Event Support</option>
              <option value="__CUSTOM__">Custom (Enter your own)...</option>
            </select>
            <input type="text" id="ev-request-type-custom" class="form-control" maxlength="80" placeholder="Enter custom request type..." style="display:none;">
          </div>
          <div>
            <label class="form-label">Location Type *</label>
            <select id="ev-location-type-select" name="locationType" class="form-select" required>
              <option value="EVENT_OWN_LOCATION">Your Event Own Location</option>
              <option value="OUR_LAND">Our Land</option>
            </select>
          </div>
          <div id="ev-loc-event-own-box" style="grid-column:span 2; padding:10px 12px; background:#FFFBEB; border:1px solid #FDE68A; border-radius:10px; font-size:0.84rem; color:#92400E;">
            📍 <strong>Your Event Own Location:</strong> <span id="ev-loc-event-own-text">This request will ask Event Manager (<strong>${esc(targetCompanyName)}</strong>) to share their event location details${presetEvent?.city ? ` (${esc(presetEvent.city)})` : ''}.</span>
          </div>
          <div id="ev-loc-our-land-wrap" style="grid-column:span 2; display:none;">
            <label class="form-label">Casting Company Decided Location *</label>
            <input id="ev-location-input" name="location" class="form-control" maxlength="180" placeholder="Enter your casting company's decided location (e.g. Mumbai Film City, Studio 4)">
          </div>
          <div id="ev-booked-slots-banner" style="grid-column:span 2; padding:8px 10px; border-radius:8px; font-size:0.8rem; display:none;"></div>
          <div>
            <label class="form-label">Shooting Start Date</label>
            <input type="date" name="shootingStartDate" class="form-control" value="${esc(presetEvent?.eventDate || '')}">
          </div>
          <div>
            <label class="form-label">Shooting End Date</label>
            <input type="date" name="shootingEndDate" class="form-control">
          </div>
          <div>
            <label class="form-label">Meeting Date &amp; Time</label>
            <input type="datetime-local" name="meetingScheduledAt" class="form-control">
          </div>
          <div>
            <label class="form-label">Meeting Link / Venue</label>
            <input name="meetingLinkOrPlace" class="form-control" placeholder="Zoom link or office address">
          </div>
          <div style="grid-column:span 2;">
            <label class="form-label">Venue &amp; Arrangement Requirements *</label>
            <textarea name="venueRequirements" class="form-textarea" required placeholder="Describe sets, permits, crowd management, hospitality..."></textarea>
          </div>
          <div style="grid-column:span 2; padding:12px 14px; background:var(--bg-ivory); border:1px dashed rgba(139,26,26,0.28); border-radius:10px;">
            <label class="form-label" style="margin-bottom:4px;">📎 Arrangement Requirement PDF or Photos (Optional)</label>
            <input type="file" id="ev-setup-files" class="form-control" accept=".pdf,image/*" multiple onchange="const el=document.getElementById('ev-setup-files-list'); if(el){ const names=Array.from(this.files||[]).map(f=>f.name); el.textContent=names.length ? ('Selected: ' + names.join(', ')) : 'Attach arrangement PDFs, floor plans, or location setup photos.'; }">
            <div id="ev-setup-files-list" style="font-size:0.76rem; color:var(--text-muted); margin-top:4px;">Attach arrangement PDFs, floor plans, or location setup photos.</div>
          </div>
          <div style="grid-column:span 2;">
            <label class="form-label">Additional Project Notes</label>
            <textarea name="requirements" class="form-textarea" placeholder="Schedule expectations, safety, unit size..."></textarea>
          </div>
          <div id="ev-coord-calendar-box" style="grid-column:span 2;"></div>
          <div style="grid-column:span 2; display:flex; justify-content:flex-end; gap:8px;">
            <button type="button" onclick="closeArtistModal()" class="btn btn-outline-dark btn-sm">Cancel</button>
            <button type="submit" class="btn btn-primary">Send Request for Hosted Event →</button>
          </div>
        </form>`;
      document.getElementById('artist-modal').classList.add('open');

      const reqTypeSelect = document.getElementById('ev-request-type-select');
      const reqTypeCustomInput = document.getElementById('ev-request-type-custom');
      const reqTypeToggleBtn = document.getElementById('ev-custom-type-btn');
      let isCustomRequestType = false;

      const setCustomRequestTypeMode = (enableCustom) => {
        isCustomRequestType = Boolean(enableCustom);
        if (isCustomRequestType) {
          reqTypeSelect.style.display = 'none';
          reqTypeSelect.value = '__CUSTOM__';
          reqTypeCustomInput.style.display = '';
          reqTypeCustomInput.required = true;
          reqTypeToggleBtn.textContent = '← Presets';
          reqTypeToggleBtn.title = 'Switch back to preset request types';
          reqTypeCustomInput.focus();
        } else {
          reqTypeCustomInput.style.display = 'none';
          reqTypeCustomInput.required = false;
          reqTypeCustomInput.value = '';
          reqTypeSelect.style.display = '';
          if (reqTypeSelect.value === '__CUSTOM__') {
            reqTypeSelect.value = 'Shooting Arrangement';
          }
          reqTypeToggleBtn.textContent = '+ Custom';
          reqTypeToggleBtn.title = 'Enter a custom request type';
        }
      };

      reqTypeToggleBtn.addEventListener('click', () => setCustomRequestTypeMode(!isCustomRequestType));
      reqTypeSelect.addEventListener('change', () => {
        if (reqTypeSelect.value === '__CUSTOM__') {
          setCustomRequestTypeMode(true);
        }
      });

      const locTypeSelect = document.getElementById('ev-location-type-select');
      const locEventOwnBox = document.getElementById('ev-loc-event-own-box');
      const locEventOwnText = document.getElementById('ev-loc-event-own-text');
      const locOurLandWrap = document.getElementById('ev-loc-our-land-wrap');
      const locDecidedInput = document.getElementById('ev-location-input');
      const eventIdSelect = document.querySelector('#ev-coord-form select[name="eventId"]');
      const bookedSlotsBanner = document.getElementById('ev-booked-slots-banner');

      const getSelectedHostedEvent = () => presetEvent || availableEvents.find(x => String(x.eventId) === String(eventIdSelect?.value || ''));

      const renderBookedSlotsBanner = () => {
        if (!bookedSlotsBanner) return;
        const selectedEv = getSelectedHostedEvent();
        const slots = Array.isArray(selectedEv?.bookedSlots) ? selectedEv.bookedSlots : [];
        if (slots.length) {
          bookedSlotsBanner.style.display = '';
          bookedSlotsBanner.style.background = '#FFF7ED';
          bookedSlotsBanner.style.border = '1px solid #FED7AA';
          bookedSlotsBanner.style.color = '#9A3412';
          bookedSlotsBanner.innerHTML = `🔒 <strong>Currently Booked Slots:</strong> ${slots.map(s => `${esc(s.startDate)} → ${esc(s.endDate)}`).join(' · ')} <span style="display:block;font-size:0.74rem;margin-top:2px;">Choose dates outside these slots (or wait until marked Completed).</span>`;
        } else if (selectedEv) {
          bookedSlotsBanner.style.display = '';
          bookedSlotsBanner.style.background = '#ECFDF5';
          bookedSlotsBanner.style.border = '1px solid #A7F3D0';
          bookedSlotsBanner.style.color = '#065F46';
          bookedSlotsBanner.innerHTML = `✅ <strong>Slot Available:</strong> No active bookings currently block dates for this hosted event.`;
        } else {
          bookedSlotsBanner.style.display = 'none';
        }
      };

      const updateEventOwnLocationPrompt = () => {
        const selectedEv = getSelectedHostedEvent();
        const cityNote = selectedEv?.city ? ` (${esc(selectedEv.city)})` : '';
        locEventOwnText.innerHTML = `This request will ask Event Manager (<strong>${esc(targetCompanyName)}</strong>) to share their event location details${cityNote}.`;
        renderBookedSlotsBanner();
      };

      const syncLocationTypeUI = (focusInput = false) => {
        const isOurLand = locTypeSelect.value === 'OUR_LAND';
        if (isOurLand) {
          locEventOwnBox.style.display = 'none';
          locOurLandWrap.style.display = '';
          locDecidedInput.required = true;
          if (focusInput) locDecidedInput.focus();
        } else {
          locOurLandWrap.style.display = 'none';
          locDecidedInput.required = false;
          locEventOwnBox.style.display = '';
          updateEventOwnLocationPrompt();
        }
      };

      locTypeSelect.addEventListener('change', () => syncLocationTypeUI(true));
      eventIdSelect?.addEventListener('change', updateEventOwnLocationPrompt);
      syncLocationTypeUI(false);

      const evStartInput = document.querySelector('#ev-coord-form input[name="shootingStartDate"]');
      const evEndInput = document.querySelector('#ev-coord-form input[name="shootingEndDate"]');
      const evCalBox = document.getElementById('ev-coord-calendar-box');
      let evCalInstance = null;
      const mountOrRefreshEventCalendar = () => {
        if (!evCalBox || !window.EWAvailabilityCalendar) return;
        const selectedEv = getSelectedHostedEvent();
        const fetchFn = async (startIso, endIso) => {
          if (!selectedEv?.eventId) return [];
          const rows = await cApi(`/api/dashboard/event-coordination/hosted-events/${selectedEv.eventId}/availability?start=${startIso}&end=${endIso}`).catch(() => null);
          if (Array.isArray(rows)) return rows;
          const fallback = [];
          (Array.isArray(selectedEv.bookedSlots) ? selectedEv.bookedSlots : []).forEach((s) => {
            if (!s.startDate) return;
            const dEnd = s.endDate || s.startDate;
            let cur = new Date(s.startDate + 'T00:00:00');
            const limit = new Date(dEnd + 'T00:00:00');
            while (cur <= limit) {
              const iso = cur.toISOString().slice(0, 10);
              if (iso >= startIso && iso <= endIso) fallback.push({ date: iso, status: 'BOOKED', note: `Booked (${s.requestCode || ''})` });
              cur.setDate(cur.getDate() + 1);
            }
          });
          return fallback;
        };
        const calOpts = {
          title: selectedEv ? `Event Availability Calendar — ${selectedEv.eventName}` : 'Event Availability Calendar',
          subtitle: 'Green = Available (click to select dates) · Red = Already Booked',
          startInput: evStartInput,
          endInput: evEndInput,
          fetchMonthAvailability: fetchFn,
          onBlockedClick: (iso) => EW.toast(`${iso} is already booked for this event. Choose a green date.`, 'error')
        };
        if (evCalInstance) evCalInstance.refresh(calOpts);
        else evCalInstance = window.EWAvailabilityCalendar.mount(evCalBox, calOpts);
      };
      mountOrRefreshEventCalendar();
      eventIdSelect?.addEventListener('change', mountOrRefreshEventCalendar);

      document.getElementById('ev-coord-form').addEventListener('submit', async (ev) => {
        ev.preventDefault();
        const payload = Object.fromEntries(new FormData(ev.target).entries());
        if (isCustomRequestType || payload.requestType === '__CUSTOM__') {
          const customType = reqTypeCustomInput.value.trim();
          if (!customType) {
            EW.toast('Please enter a custom request type.', 'error');
            reqTypeCustomInput.focus();
            return;
          }
          payload.requestType = customType;
        }
        payload.locationType = locTypeSelect.value;
        if (payload.locationType === 'OUR_LAND') {
          const decidedLoc = locDecidedInput.value.trim();
          if (!decidedLoc) {
            EW.toast("Please enter your casting company's decided location.", 'error');
            locDecidedInput.focus();
            return;
          }
          payload.location = decidedLoc;
        } else {
          const selectedEv = presetEvent || availableEvents.find(x => Number(x.eventId) === Number(payload.eventId));
          payload.location = selectedEv?.city
            ? `${selectedEv.city} — Requested Event Manager to share location`
            : 'Requested Event Manager to share location';
        }
        payload.eventManagerUserId = Number(targetManagerId);
        payload.projectId = Number(payload.projectId);
        payload.eventId = Number(payload.eventId);
        payload.requireHostedEvent = true;
        if (!payload.eventId) {
          EW.toast('Please select a hosted event first.', 'error');
          return;
        }
        const selectedEv = getSelectedHostedEvent();
        const calRanges = evCalInstance?.getRanges ? evCalInstance.getRanges() : [];
        const reqRanges = calRanges.length
          ? calRanges
          : (payload.shootingStartDate ? [{ startDate: payload.shootingStartDate, endDate: payload.shootingEndDate || payload.shootingStartDate }] : []);
        for (const r of reqRanges) {
          if (r.startDate && r.endDate && r.endDate < r.startDate) {
            EW.toast('Shooting End Date cannot be before Shooting Start Date.', 'error');
            return;
          }
        }
        if (reqRanges.length) {
          payload.dateRanges = reqRanges;
          payload.shootingStartDate = reqRanges.map(r => r.startDate).sort()[0];
          payload.shootingEndDate = reqRanges.map(r => r.endDate).sort().slice(-1)[0];
        }
        const activeSlots = Array.isArray(selectedEv?.bookedSlots) ? selectedEv.bookedSlots : [];
        let conflictSlot = null;
        for (const r of reqRanges) {
          conflictSlot = activeSlots.find(s => r.endDate >= s.startDate && s.endDate >= r.startDate);
          if (conflictSlot) break;
        }
        if (conflictSlot) {
          EW.toast(`This slot is already booked (${conflictSlot.startDate} → ${conflictSlot.endDate}). Choose other dates or wait until it is marked Completed.`, 'error');
          return;
        }
        try {
          const created = await cApi('/api/dashboard/event-coordination/requests', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
          });
          const setupFilesInput = document.getElementById('ev-setup-files');
          const setupFiles = Array.from(setupFilesInput?.files || []);
          let uploadedCount = 0;
          if (created?.id && setupFiles.length) {
            for (const f of setupFiles) {
              const fd = new FormData();
              fd.append('file', f);
              await cApi(`/api/dashboard/event-coordination/requests/${created.id}/documents`, {
                method: 'POST',
                body: fd
              }).then(() => { uploadedCount++; }).catch(() => {});
            }
          }
          closeArtistModal();
          EW.toast(uploadedCount > 0
            ? `Request sent with ${uploadedCount} reference file(s) attached!`
            : 'Hosted event coordination request sent!');
          await renderEventCoordination();
        } catch (err) { EW.toast(err.message, 'error'); }
      });
    };

    const renderManagerCards = (list) => list.length ? list.map(m => {
      const hCount = (m.hostedEvents || []).length;
      return `
      <div class="card" style="padding:16px; display:flex; flex-direction:column; gap:8px;">
        <div style="display:flex; justify-content:space-between; align-items:flex-start; gap:10px;">
          <div style="display:flex; gap:10px; align-items:center; min-width:0;">
            ${avatarHtml(m.logoUrl, m.companyName || m.fullName, 48)}
            <div style="min-width:0;">
              <strong style="display:block; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">${esc(m.companyName)}</strong>
              <div style="font-size:0.8rem; color:var(--text-muted);">${esc(m.fullName)} · ${esc(m.city || 'India')}</div>
            </div>
          </div>
          ${m.verified ? '<span class="badge badge-approved">✓ Verified</span>' : '<span class="badge badge-neutral">Active</span>'}
        </div>
        <div style="display:flex; justify-content:space-between; font-size:0.78rem; color:#B45309; font-weight:700;">
          <span>★ ${Number(m.avgRating || 0).toFixed(1)} (${m.ratingCount || 0} ratings)</span>
          <span style="color:var(--crimson);">${hCount} Hosted Event${hCount === 1 ? '' : 's'}</span>
        </div>
        <div style="font-size:0.8rem;"><strong>Specialty:</strong> ${esc(m.specialization)}</div>
        <div style="font-size:0.8rem; color:var(--text-muted);">${esc(m.bio || '')}</div>
        ${hCount ? `<div style="font-size:0.76rem; padding:6px 8px; border-radius:8px; background:var(--bg-ivory); border:1px solid var(--border-light);"><strong>Hosted:</strong> ${(m.hostedEvents || []).slice(0, 2).map(he => esc(he.eventName)).join(', ')}${hCount > 2 ? ` +${hCount - 2} more` : ''}</div>` : `<div style="font-size:0.76rem; color:var(--text-muted); font-style:italic;">No hosted events published yet — profile requests disabled.</div>`}
        <div style="display:flex; gap:6px; margin-top:auto; flex-wrap:wrap;">
          <button type="button" class="btn btn-outline-dark btn-sm ev-explore-btn" data-uid="${m.userId}" data-name="${esc(m.companyName)}" style="flex:1;">Company Details</button>
          ${hCount ? `<button type="button" class="btn btn-primary btn-sm ev-select-event-req-btn" data-uid="${m.userId}" style="flex:1;">Select Event &amp; Request →</button>` : `<span class="badge badge-neutral" style="align-self:center;">0 Hosted Events</span>`}
        </div>
      </div>`;
    }).join('') : '<p style="color:var(--text-muted);">No event management companies matched your filter.</p>';

    const renderHostedEventCards = (list) => list.length ? list.map(ev => {
      const photos = Array.isArray(ev.photos) && ev.photos.length ? ev.photos : (ev.imageUrl ? [ev.imageUrl] : []);
      const videos = Array.isArray(ev.videos) ? ev.videos : [];
      return `
      <div class="card" style="padding:16px; display:flex; flex-direction:column; gap:8px;">
        ${(photos[0] || videos.length) ? `
          <div class="ev-media-open" data-event-id="${ev.eventId}" title="Click on photo to open all photos &amp; videos" style="position:relative; border-radius:10px; overflow:hidden; margin-bottom:2px; cursor:pointer; background:#14131B;">
            ${photos[0]
              ? `<img src="${esc(photos[0])}" alt="${esc(ev.eventName)}" style="width:100%; height:136px; object-fit:cover; display:block;">`
              : `<div style="width:100%; height:136px; display:grid; place-items:center; color:#fff; font-weight:700;">🎬 Click to Play Event Video (${videos.length})</div>`}
            <div style="position:absolute; bottom:6px; right:6px; display:flex; gap:4px;">
              ${photos.length ? `<span class="badge badge-neutral" style="background:rgba(15,23,42,0.85); color:#fff;">📷 ${photos.length} Photo${photos.length > 1 ? 's' : ''}</span>` : ''}
              ${videos.length ? `<span class="badge badge-neutral" style="background:rgba(180,28,58,0.92); color:#fff;">🎬 ${videos.length} Video${videos.length > 1 ? 's' : ''}</span>` : ''}
            </div>
          </div>` : ''}
        <div style="display:flex; justify-content:space-between; gap:6px; align-items:flex-start;">
          <span class="badge badge-neutral">${esc(ev.eventType)}</span>
          <span class="badge ${EW_OPS.opBadge(ev.status)}">${esc(ev.status)}</span>
        </div>
        <strong style="font-size:0.98rem;">${esc(ev.eventName)}</strong>
        <div style="font-size:0.8rem; color:var(--text-muted);">📍 ${esc(ev.city || 'India')} · 📅 ${esc(ev.eventDate || 'TBD')} · 👥 ${ev.expectedGuests || 0} Guests</div>
        <div style="font-size:0.8rem;">Hosted by <strong>${esc(ev.companyName)}</strong> <span style="color:#B45309;">(★ ${Number(ev.avgRating || 0).toFixed(1)})</span></div>
        ${ev.description ? `<div style="font-size:0.78rem; color:var(--text-muted);">${esc(ev.description).slice(0, 110)}</div>` : ''}
        ${Array.isArray(ev.bookedSlots) && ev.bookedSlots.length
          ? `<div style="font-size:0.74rem; color:#9A3412; background:#FFF7ED; border:1px solid #FED7AA; border-radius:8px; padding:4px 8px; font-weight:600;">🔒 Booked Slots: ${ev.bookedSlots.map(s => `${esc(s.startDate)} → ${esc(s.endDate)}`).join(', ')}</div>`
          : `<div style="font-size:0.74rem; color:#065F46; background:#ECFDF5; border:1px solid #A7F3D0; border-radius:8px; padding:4px 8px; font-weight:600;">✅ Slot Available for Booking</div>`}
        ${ev.customerUpdateInfo?.hasInfo ? `<div style="font-size:0.74rem; color:#065F46; background:#ECFDF5; border:1px solid #A7F3D0; border-radius:8px; padding:4px 8px; font-weight:600;">📋 Facilities &amp; Customer Info Updated ✓</div>` : ''}
        <div style="display:flex; gap:6px; margin-top:auto; flex-wrap:wrap;">
          <button type="button" class="btn btn-outline-dark btn-sm ev-about-event-btn" data-event-id="${ev.eventId}" style="flex:1;">About Event</button>
          <button type="button" class="btn btn-outline-dark btn-sm ev-company-details-btn" data-uid="${ev.organizerUserId}" data-name="${esc(ev.companyName)}" style="flex:1;">Company Details</button>
          <button type="button" class="btn btn-primary btn-sm ev-req-hosted-btn" data-event-id="${ev.eventId}" style="flex:1.3;">Send Request to Event →</button>
        </div>
      </div>`;
    }).join('') : '<p style="color:var(--text-muted);">No hosted events matched your filter.</p>';

    const eventTypes = Array.from(new Set(hostedEvents.map(e => e.eventType).filter(Boolean)));
    const showCompanies = evCoordState.dirFilter === 'ALL' || evCoordState.dirFilter === 'COMPANIES';
    const showEvents = evCoordState.dirFilter === 'ALL' || evCoordState.dirFilter === 'EVENTS';
    const activeTab = evCoordState.subTab || 'BROWSE';
    const payRows = requests.filter(r => Number(r.grandTotal || 0) > 0 || Number(r.paidAmount || 0) > 0);
    const totalQuoted = payRows.reduce((s, r) => s + Number(r.grandTotal || 0), 0);
    const totalPaid = payRows.reduce((s, r) => s + Number(r.paidAmount || 0), 0);
    const totalBal = Math.max(0, totalQuoted - totalPaid);

    getViewBox().innerHTML = (typeof modCtx.topBannerHtml === 'function' ? modCtx.topBannerHtml() : '') + `
      <div class="dash-page-head">
        <div>
          <h2>Production &amp; Event Manager Coordination</h2>
          <p class="dash-sub">Browse hosted events, track coordination requests, manage payments &amp; GST, and message event managers directly.</p>
        </div>
      </div>

      <div style="display:flex; gap:8px; flex-wrap:wrap; margin-bottom:14px;">
        <button type="button" class="btn btn-sm ${activeTab === 'BROWSE' ? 'btn-primary' : 'btn-outline-dark'} ev-main-tab" data-tab="BROWSE">🔍 Browse Events (${hostedEvents.length})</button>
        <button type="button" class="btn btn-sm ${activeTab === 'TRACK' ? 'btn-primary' : 'btn-outline-dark'} ev-main-tab" data-tab="TRACK">📍 Track Requests (${requests.length})</button>
        <button type="button" class="btn btn-sm ${activeTab === 'PAYMENTS' ? 'btn-primary' : 'btn-outline-dark'} ev-main-tab" data-tab="PAYMENTS">💳 Payments &amp; Transactions (${payRows.length})</button>
        <button type="button" class="btn btn-sm ${activeTab === 'MESSAGES' ? 'btn-primary' : 'btn-outline-dark'} ev-main-tab" data-tab="MESSAGES">💬 Direct Messages (${requests.length})</button>
      </div>

      <div class="card" style="padding:18px; margin-bottom:18px; ${activeTab === 'BROWSE' ? '' : 'display:none;'}">
        <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px; margin-bottom:10px;">
          <h3 style="margin:0;">Event Companies &amp; Hosted Events</h3>
          <button type="button" class="btn btn-outline-dark btn-sm"
            onclick="const p=document.getElementById('ev-filter-panel');const open=p.style.display==='none';p.style.display=open?'block':'none';this.textContent=open?'Hide Filter ▲':'Filter ▼';">Filter ▼</button>
        </div>
        <div style="display:flex; gap:8px; flex-wrap:wrap; align-items:center; margin-bottom:12px;">
          <button type="button" class="btn btn-sm ${evCoordState.dirFilter === 'ALL' ? 'btn-dark' : 'btn-outline-dark'} ev-dir-tab" data-dir="ALL">All (${managers.length} Companies · ${hostedEvents.length} Events)</button>
          <button type="button" class="btn btn-sm ${evCoordState.dirFilter === 'COMPANIES' ? 'btn-dark' : 'btn-outline-dark'} ev-dir-tab" data-dir="COMPANIES">Event Companies (${managers.length})</button>
          <button type="button" class="btn btn-sm ${evCoordState.dirFilter === 'EVENTS' ? 'btn-dark' : 'btn-outline-dark'} ev-dir-tab" data-dir="EVENTS">Hosted Events (${hostedEvents.length})</button>
          <select id="ev-dir-filter" class="form-select" style="max-width:210px;">
            <option value="ALL" ${evCoordState.dirFilter === 'ALL' ? 'selected' : ''}>Show: Companies &amp; Events</option>
              <option value="COMPANIES" ${evCoordState.dirFilter === 'COMPANIES' ? 'selected' : ''}>Event Companies Only</option>
            <option value="EVENTS" ${evCoordState.dirFilter === 'EVENTS' ? 'selected' : ''}>Hosted Events Only</option>
          </select>
        </div>
        <div id="ev-filter-panel" style="display:none; padding:12px 14px; border:1px solid var(--border-light); border-radius:12px; margin-bottom:14px;">
          <div style="display:flex; gap:10px; flex-wrap:wrap;">
            <select id="ev-company-filter" class="form-select" style="max-width:220px;">
              <option value="">All Event Companies</option>
              ${managers.map(m => `<option value="${m.userId}" ${String(evCoordState.companyUserId) === String(m.userId) ? 'selected' : ''}>${esc(m.companyName)} (${(m.hostedEvents || []).length})</option>`).join('')}
            </select>
            <select id="ev-type-filter" class="form-select" style="max-width:185px;">
              <option value="">All Event Types</option>
              ${eventTypes.map(t => `<option value="${esc(t)}" ${evCoordState.eventType === t ? 'selected' : ''}>${esc(t)}</option>`).join('')}
            </select>
            <input id="ev-mgr-q" class="form-control" style="max-width:230px;" value="${esc(evCoordState.q)}" placeholder="Company or event name...">
            <input id="ev-mgr-city" class="form-control" style="max-width:150px;" value="${esc(evCoordState.city)}" placeholder="City">
            <button type="button" id="ev-mgr-search-btn" class="btn btn-primary btn-sm">Apply Filter</button>
            <button type="button" id="ev-mgr-reset-btn" class="btn btn-outline-dark btn-sm">Reset</button>
          </div>
        </div>

        <div id="ev-companies-section" style="margin-bottom:20px; ${showCompanies ? '' : 'display:none;'}">
          <h4 style="margin:0 0 10px;">Event Management Companies (<span id="ev-mgr-count">${managers.length}</span>)</h4>
          <div id="ev-mgr-grid" style="display:grid; grid-template-columns:repeat(auto-fill,minmax(265px,1fr)); gap:12px;">
            ${renderManagerCards(managers)}
          </div>
        </div>

        <div id="ev-hosted-events-section" style="${showEvents ? '' : 'display:none;'}">
          <h4 style="margin:0 0 10px;">Hosted Events (<span id="ev-hosted-count">${hostedEvents.length}</span>)</h4>
          <div id="ev-hosted-grid" style="display:grid; grid-template-columns:repeat(auto-fill,minmax(265px,1fr)); gap:12px;">
            ${renderHostedEventCards(hostedEvents)}
          </div>
        </div>
      </div>

      <div id="ev-coord-requests-section" class="card" style="padding:18px; ${activeTab === 'TRACK' ? '' : 'display:none;'}">
        <h3 style="margin-bottom:12px;">Coordination Requests (${requests.length})</h3>
        ${requests.length ? `
          <style>
            .ew-coord-req-card {
              padding: 14px;
              border: 1px solid rgba(139, 26, 26, 0.16) !important;
              border-radius: 12px;
              background: #fffdf9 !important;
              color: #2b1414 !important;
            }
            .ew-coord-req-card strong { color: #2b1414; }
          </style>
          <div style="display:grid; gap:12px;">
            ${requests.map(r => {
              const st = String(r.status || '').toUpperCase();
              const grandAmt = Number(r.grandTotal || 0);
              const advAmt = Number(r.advanceAmount || 0);
              const paidAmt = Number(r.paidAmount || 0);
              const balAmt = Math.max(0, grandAmt - paidAmt);
              const paySt = String(r.paymentStatus || 'PENDING').toUpperCase();
              const cStatus = String(r.contractStatus || 'NONE').toUpperCase();
              const contractSigned = Boolean(r.contractSigned);
              const hasContract = cStatus !== 'NONE' && Boolean(r.contractId);
              const canCreateContract = !['REJECTED', 'CANCELLED'].includes(st) && grandAmt > 0 && !hasContract;
              const canSignContract = !['REJECTED', 'CANCELLED'].includes(st) && hasContract && !contractSigned;
              const canPay = !['REJECTED', 'CANCELLED'].includes(st) && grandAmt > 0 && balAmt > 0 && (st === 'QUOTED' || ['ACCEPTED', 'IN_PROGRESS', 'COMPLETED'].includes(st));
              const canMarkComplete = ['ACCEPTED', 'IN_PROGRESS'].includes(st) && (grandAmt <= 0 || balAmt <= 0);
              const datesText = r.shootingDatesSummary || ((r.shootingStartDate || 'TBD') + ' → ' + (r.shootingEndDate || 'TBD'));
              return `
              <div class="ew-coord-req-card">
                <div style="display:flex; justify-content:space-between; align-items:flex-start; gap:12px; flex-wrap:wrap;">
                  <div style="flex:1; min-width:260px;">
                    <div style="display:flex; align-items:center; gap:8px; flex-wrap:wrap;">
                      <strong style="font-size:0.96rem;">${esc(r.projectTitle)}</strong>
                      <span class="mono" style="font-size:0.78rem; color:var(--text-muted);">(${esc(r.requestCode)})</span>
                      ${r.locationType === 'OUR_LAND' ? '<span class="badge badge-neutral" style="font-size:0.68rem;">Our Land</span>' : (r.locationType === 'EVENT_OWN_LOCATION' ? '<span class="badge badge-showcase" style="font-size:0.68rem;">Event Own Location</span>' : '')}
                      <span class="badge ${EW_OPS.opBadge(r.status)}">${esc(r.status)}</span>
                      ${grandAmt > 0 ? `<span class="badge ${EW_OPS.opBadge(paySt)}">${esc(paySt)}</span>` : ''}
                      ${grandAmt > 0 ? (contractSigned
                        ? `<span class="badge badge-approved">📄 Contract Signed ✓</span>`
                        : (hasContract ? `<span class="badge badge-showcase">✍️ Sign Contract (${esc(r.contractNumber)})</span>` : `<span class="badge badge-neutral">📄 Contract Needed</span>`)) : ''}
                    </div>
                    <div style="font-size:0.83rem; color:var(--text-muted); margin-top:4px;">
                      ${r.hostedEventName ? `🎯 Event: <strong>${esc(r.hostedEventName)}</strong> (${esc(r.hostedEventType || '')}${r.hostedEventDate ? ' · ' + esc(r.hostedEventDate) : ''}) · ` : ''}
                      🏢 Manager: <strong>${esc(r.eventManagerOrg)}</strong> (${esc(r.eventManagerName)})
                    </div>
                    <div style="font-size:0.82rem; margin-top:4px;">
                      📋 <strong>${esc(r.requestType)}</strong> · 📆 <strong>${esc(datesText)}</strong> · 📍 ${esc(r.location)}
                    </div>
                    ${(r.venueRequirements || r.requirements || r.meetingScheduledAt || r.meetingLinkOrPlace) ? `
                      <div style="font-size:0.8rem; color:#475569; margin-top:4px;">
                        ${r.venueRequirements ? `<span>${esc(r.venueRequirements)}</span>` : ''}
                        ${r.requirements ? ` · <em>${esc(r.requirements)}</em>` : ''}
                        ${r.meetingScheduledAt ? ` · 📅 ${esc(r.meetingScheduledAt.replace('T', ' ').slice(0, 16))}` : ''}
                        ${r.meetingLinkOrPlace ? ` · 🔗 ${/^https?:\/\//i.test(r.meetingLinkOrPlace) ? `<a href="${esc(r.meetingLinkOrPlace)}" target="_blank" rel="noopener" style="color:var(--crimson);">${esc(r.meetingLinkOrPlace)} ↗</a>` : esc(r.meetingLinkOrPlace)}` : ''}
                      </div>` : ''}
                  </div>
                  <div style="display:flex; gap:8px; flex-wrap:wrap; align-items:center;">
                    ${canCreateContract ? `<button type="button" class="btn btn-dark btn-sm ev-create-contract-btn" data-id="${r.id}">📄 Create Contract</button>` : ''}
                    ${canSignContract ? `<button type="button" class="btn btn-primary btn-sm ev-sign-contract-btn" data-id="${r.id}">✍️ Sign Contract</button>` : ''}
                    ${canPay ? `<button type="button" class="btn btn-primary btn-sm ev-pay-btn" data-id="${r.id}">${st === 'QUOTED' ? 'Pay Advance / Full &amp; Accept' : 'Pay Balance / Full'}</button>` : ''}
                    <button type="button" class="btn btn-dark btn-sm ev-chat-btn" data-id="${r.id}" data-code="${esc(r.requestCode)}">Chat &amp; Docs (${(r.sharedDocuments || []).length})</button>
                    ${canMarkComplete ? `<button type="button" class="btn btn-outline-dark btn-sm ev-done-btn" data-id="${r.id}">Mark Complete</button>` : ''}
                  </div>
                </div>
                ${grandAmt > 0 ? `
                  <div style="margin-top:10px; padding:9px 12px; border-radius:9px; background:${st === 'QUOTED' ? '#fff7ed' : '#f0fdf4'}; border:1px solid ${st === 'QUOTED' ? '#fed7aa' : '#bbf7d0'}; font-size:0.82rem; display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:8px;">
                    <div>
                      <strong>💰 Quote:</strong> Total <strong>${money(grandAmt)}</strong> ·
                      Advance Required: <strong>${money(advAmt)}</strong> ·
                      Paid: <strong style="color:#059669;">${money(paidAmt)}</strong> ·
                      Balance: <strong style="color:var(--crimson);">${money(balAmt)}</strong>
                      ${r.quoteValidUntil ? ` · Valid: ${esc(r.quoteValidUntil)}` : ''}
                      ${r.quoteNotes ? ` · <em>${esc(r.quoteNotes)}</em>` : ''}
                    </div>
                    ${canPay
                      ? `<div style="display:flex; gap:6px; flex-wrap:wrap;">
                           ${st === 'QUOTED' && advAmt > 0 && advAmt < balAmt ? `<button type="button" class="btn btn-primary btn-sm ev-pay-btn" data-id="${r.id}" data-mode="ADVANCE">Pay Advance (${money(advAmt)}) &amp; Accept →</button>` : ''}
                           <button type="button" class="btn ${st === 'QUOTED' && advAmt > 0 && advAmt < balAmt ? 'btn-outline-dark' : 'btn-primary'} btn-sm ev-pay-btn" data-id="${r.id}" data-mode="FULL">${st === 'QUOTED' ? `Pay Full (${money(balAmt)}) &amp; Accept →` : `Pay Full Balance (${money(balAmt)}) →`}</button>
                         </div>`
                      : ''}
                  </div>` : `<div style="margin-top:6px; font-size:0.78rem; color:var(--text-muted);">⏳ Awaiting quote &amp; advance payment terms from Event Manager.</div>`}
              </div>`;
            }).join('')}
          </div>
        ` : '<p style="color:var(--text-muted);">No coordination requests sent yet.</p>'}
      </div>

      <div class="card" style="padding:18px; ${activeTab === 'PAYMENTS' ? '' : 'display:none;'}">
        <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px; margin-bottom:14px;">
          <div>
            <h3 style="margin:0;">💳 Event Coordination Payments &amp; Transactions</h3>
            <p class="dash-sub" style="margin:2px 0 0;">GST (18%) is calculated strictly on the amount you pay now.</p>
          </div>
          <div style="display:flex; gap:10px; flex-wrap:wrap;">
            <span class="badge badge-neutral" style="padding:6px 10px;">Total Quoted: <strong>${money(totalQuoted)}</strong></span>
            <span class="badge badge-approved" style="padding:6px 10px;">Paid: <strong>${money(totalPaid)}</strong></span>
            <span class="badge badge-rejected" style="padding:6px 10px;">Balance: <strong>${money(totalBal)}</strong></span>
          </div>
        </div>
        ${payRows.length ? `
          <div style="display:grid; gap:10px;">
            ${payRows.map(r => {
              const st = String(r.status || '').toUpperCase();
              const grandAmt = Number(r.grandTotal || 0);
              const advAmt = Number(r.advanceAmount || 0);
              const paidAmt = Number(r.paidAmount || 0);
              const balAmt = Math.max(0, grandAmt - paidAmt);
              const paySt = String(r.paymentStatus || 'PENDING').toUpperCase();
              const canPay = !['REJECTED', 'CANCELLED'].includes(st) && grandAmt > 0 && balAmt > 0 && (st === 'QUOTED' || ['ACCEPTED', 'IN_PROGRESS', 'COMPLETED'].includes(st));
              return `
                <div class="ew-coord-req-card" style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:12px;">
                  <div>
                    <div style="display:flex; gap:8px; align-items:center; flex-wrap:wrap;">
                      <strong>${esc(r.projectTitle)}</strong>
                      <span class="mono" style="font-size:0.78rem; color:var(--text-muted);">(${esc(r.requestCode)})</span>
                      <span class="badge ${EW_OPS.opBadge(paySt)}">${esc(paySt)}</span>
                    </div>
                    <div style="font-size:0.82rem; color:var(--text-muted); margin-top:4px;">
                      Event Manager: <strong>${esc(r.eventManagerOrg)}</strong> · Quoted: <strong>${money(grandAmt)}</strong> · Paid: <strong style="color:#059669;">${money(paidAmt)}</strong> · Balance: <strong style="color:var(--crimson);">${money(balAmt)}</strong>
                      ${r.razorpayPaymentId ? ` · Razorpay ID: <span class="mono">${esc(r.razorpayPaymentId)}</span>` : ''}
                    </div>
                  </div>
                  <div style="display:flex; gap:8px; flex-wrap:wrap;">
                    ${canPay && st === 'QUOTED' && advAmt > 0 && advAmt < balAmt ? `<button type="button" class="btn btn-primary btn-sm ev-pay-btn" data-id="${r.id}" data-mode="ADVANCE">Pay Advance (${money(advAmt)}) →</button>` : ''}
                    ${canPay ? `<button type="button" class="btn btn-outline-dark btn-sm ev-pay-btn" data-id="${r.id}" data-mode="FULL">${balAmt < grandAmt ? `Pay Balance (${money(balAmt)})` : `Pay Full (${money(balAmt)})`}</button>` : '<span class="badge badge-approved">Settled ✓</span>'}
                  </div>
                </div>`;
            }).join('')}
          </div>
        ` : '<p style="color:var(--text-muted);">No quotes or payment transactions yet. Once an Event Manager sends a quote, it will appear here.</p>'}
      </div>

      <div class="card" style="padding:18px; ${activeTab === 'MESSAGES' ? '' : 'display:none;'}">
        <h3 style="margin:0 0 12px;">💬 Direct Messages with Event Managers (${requests.length})</h3>
        ${requests.length ? `
          <div style="display:grid; gap:10px;">
            ${requests.map(r => `
              <div class="ew-coord-req-card" style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px;">
                <div>
                  <div style="display:flex; gap:8px; align-items:center; flex-wrap:wrap;">
                    <strong>${esc(r.eventManagerOrg)}</strong>
                    <span class="mono" style="font-size:0.78rem; color:var(--text-muted);">(${esc(r.requestCode)})</span>
                    <span class="badge ${EW_OPS.opBadge(r.status)}">${esc(r.status)}</span>
                  </div>
                  <div style="font-size:0.82rem; color:var(--text-muted); margin-top:3px;">
                    ${esc(r.projectTitle)} · ${esc(r.eventManagerName)} · ${esc(r.requestType)} · Docs: ${(r.sharedDocuments || []).length}
                  </div>
                </div>
                <button type="button" class="btn btn-primary btn-sm ev-chat-btn" data-id="${r.id}" data-code="${esc(r.requestCode)}">💬 Open Chat &amp; Docs (${(r.sharedDocuments || []).length})</button>
              </div>`).join('')}
          </div>
        ` : '<p style="color:var(--text-muted);">No Event Manager conversations yet. Send a request from Browse Events to start messaging.</p>'}
      </div>`;

    document.querySelectorAll('.ev-main-tab').forEach((btn) => {
      btn.addEventListener('click', () => {
        evCoordState.subTab = btn.dataset.tab || 'BROWSE';
        renderEventCoordination();
      });
    });

    let latestManagers = managers;
    let latestHostedEvents = hostedEvents;

    const bindSendBtns = () => {
      document.querySelectorAll('.ev-media-open').forEach(el => el.addEventListener('click', () => {
        const ev = latestHostedEvents.find(x => Number(x.eventId) === Number(el.dataset.eventId));
        if (!ev) return;
        const photos = Array.isArray(ev.photos) && ev.photos.length ? ev.photos : (ev.imageUrl ? [ev.imageUrl] : []);
        const videos = Array.isArray(ev.videos) ? ev.videos : [];
        openHostedEventMediaModal({
          title: ev.eventName,
          subtitle: `${ev.eventType || 'Event'} · 📍 ${ev.city || 'India'} · 📅 ${ev.eventDate || 'TBD'} · Hosted by ${ev.companyName}`,
          photos,
          videos
        });
      }));
      document.querySelectorAll('.ev-about-event-btn').forEach(b => b.addEventListener('click', () => {
        const ev = latestHostedEvents.find(x => Number(x.eventId) === Number(b.dataset.eventId));
        if (!ev) return;
        openAboutEventModal({
          ev,
          companyName: ev.companyName,
          organizerUserId: ev.organizerUserId,
          onCompanyDetails: () => openExplorePartnerModal(Number(ev.organizerUserId), 'EVENT_MANAGER', ev.companyName, renderEventCoordination),
          onRequestEvent: () => openHostedEventRequestModal({ presetEvent: ev })
        });
      }));
      document.querySelectorAll('.ev-explore-btn, .ev-company-details-btn').forEach(b => b.addEventListener('click', () => {
        openExplorePartnerModal(Number(b.dataset.uid), 'EVENT_MANAGER', b.dataset.name, renderEventCoordination);
      }));
      document.querySelectorAll('.ev-select-event-req-btn').forEach(b => b.addEventListener('click', () => {
        const mgr = latestManagers.find(m => Number(m.userId) === Number(b.dataset.uid));
        openHostedEventRequestModal({ manager: mgr });
      }));
      document.querySelectorAll('.ev-req-hosted-btn').forEach(b => b.addEventListener('click', () => {
        const ev = latestHostedEvents.find(x => Number(x.eventId) === Number(b.dataset.eventId));
        openHostedEventRequestModal({ presetEvent: ev });
      }));
    };
    bindSendBtns();

    const applyDirectoryFilter = async () => {
      evCoordState.dirFilter = document.getElementById('ev-dir-filter')?.value || 'ALL';
      document.querySelectorAll('.ev-dir-tab').forEach(x => {
        x.className = `btn btn-sm ${x.dataset.dir === evCoordState.dirFilter ? 'btn-dark' : 'btn-outline-dark'} ev-dir-tab`;
      });
      evCoordState.companyUserId = document.getElementById('ev-company-filter')?.value || '';
      evCoordState.eventType = document.getElementById('ev-type-filter')?.value || '';
      evCoordState.q = document.getElementById('ev-mgr-q')?.value.trim() || '';
      evCoordState.city = document.getElementById('ev-mgr-city')?.value.trim() || '';

      const mgrQs = new URLSearchParams();
      if (evCoordState.q) mgrQs.set('q', evCoordState.q);
      if (evCoordState.city) mgrQs.set('city', evCoordState.city);
      const evQs = new URLSearchParams();
      if (evCoordState.q) evQs.set('q', evCoordState.q);
      if (evCoordState.city) evQs.set('city', evCoordState.city);
      if (evCoordState.eventType) evQs.set('eventType', evCoordState.eventType);
      if (evCoordState.companyUserId) evQs.set('companyUserId', evCoordState.companyUserId);

      const [mgrRows, evRows] = await Promise.all([
        cApi(`/api/dashboard/event-coordination/managers?${mgrQs.toString()}`),
        cApi(`/api/dashboard/event-coordination/hosted-events?${evQs.toString()}`)
      ]);
      latestManagers = evCoordState.companyUserId
        ? mgrRows.filter(m => String(m.userId) === String(evCoordState.companyUserId))
        : mgrRows;
      latestHostedEvents = evRows;

      const compSec = document.getElementById('ev-companies-section');
      const evSec = document.getElementById('ev-hosted-events-section');
      if (compSec) compSec.style.display = (evCoordState.dirFilter === 'ALL' || evCoordState.dirFilter === 'COMPANIES') ? '' : 'none';
      if (evSec) evSec.style.display = (evCoordState.dirFilter === 'ALL' || evCoordState.dirFilter === 'EVENTS') ? '' : 'none';

      document.getElementById('ev-mgr-count').textContent = latestManagers.length;
      document.getElementById('ev-hosted-count').textContent = latestHostedEvents.length;
      document.getElementById('ev-mgr-grid').innerHTML = renderManagerCards(latestManagers);
      document.getElementById('ev-hosted-grid').innerHTML = renderHostedEventCards(latestHostedEvents);
      bindSendBtns();
    };

    document.getElementById('ev-mgr-search-btn')?.addEventListener('click', applyDirectoryFilter);
    document.getElementById('ev-dir-filter')?.addEventListener('change', applyDirectoryFilter);
    document.getElementById('ev-company-filter')?.addEventListener('change', applyDirectoryFilter);
    document.getElementById('ev-type-filter')?.addEventListener('change', applyDirectoryFilter);
    document.querySelectorAll('.ev-dir-tab').forEach(btn => btn.addEventListener('click', () => {
      const sel = document.getElementById('ev-dir-filter');
      if (sel) sel.value = btn.dataset.dir;
      document.querySelectorAll('.ev-dir-tab').forEach(x => {
        x.className = `btn btn-sm ${x.dataset.dir === btn.dataset.dir ? 'btn-dark' : 'btn-outline-dark'} ev-dir-tab`;
      });
      applyDirectoryFilter();
    }));
    document.getElementById('ev-mgr-reset-btn')?.addEventListener('click', () => {
      evCoordState = { dirFilter: 'ALL', companyUserId: '', q: '', city: '', eventType: '' };
      renderEventCoordination();
    });

    document.querySelectorAll('.ev-done-btn').forEach(b => b.addEventListener('click', async () => {
      await cApi(`/api/dashboard/event-coordination/requests/${b.dataset.id}/status`, {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status: 'COMPLETED' })
      });
      EW.toast('Marked request COMPLETED');
      await renderEventCoordination();
    }));

    const openCoordChat = async (reqId, code) => {
      const [msgs, allReqs] = await Promise.all([
        cApi(`/api/dashboard/event-coordination/requests/${reqId}/messages`),
        cApi('/api/dashboard/event-coordination/requests')
      ]);
      const reqObj = allReqs.find(x => String(x.id) === String(reqId));
      const docs = (reqObj && reqObj.sharedDocuments) || [];
      document.getElementById('am-title').textContent = `Coordination Room — ${code}`;
      document.getElementById('am-body').innerHTML = `
        <div style="margin-bottom:12px;">
          <strong>Shared Documents (${docs.length}):</strong>
          <div style="display:flex; gap:8px; flex-wrap:wrap; margin:6px 0;">
            ${docs.map((d, i) => `<a href="${esc(d)}" target="_blank" class="btn btn-outline-dark btn-sm">Document #${i + 1} ↗</a>`).join('') || '<span style="color:var(--text-muted); font-size:0.84rem;">No documents uploaded yet.</span>'}
          </div>
          <form id="ev-doc-upload-form" style="display:flex; gap:8px; margin-top:8px;">
            <input type="file" name="file" class="form-control" required>
            <button type="submit" class="btn btn-dark btn-sm">Upload Doc</button>
          </form>
        </div>
        <div style="max-height:240px; overflow-y:auto; padding:10px; background:#FAF7F2; border-radius:10px; margin-bottom:10px;">
          ${msgs.length ? msgs.map(m => `<div style="padding:8px; background:#fff; border-radius:8px; margin-bottom:6px;"><strong>${esc(m.senderName)}</strong> <span class="badge badge-neutral">${esc(m.senderRole)}</span><div>${esc(m.messageText)}</div></div>`).join('') : '<p style="color:var(--text-muted);">No messages yet.</p>'}
        </div>
        <form id="ev-msg-form" style="display:flex; gap:8px;">
          <input id="ev-msg-inp" class="form-control" required placeholder="Message event manager...">
          <button type="submit" class="btn btn-primary btn-sm">Send</button>
        </form>`;
      document.getElementById('artist-modal').classList.add('open');
      document.getElementById('ev-doc-upload-form').addEventListener('submit', async (ev) => {
        ev.preventDefault();
        await cApi(`/api/dashboard/event-coordination/requests/${reqId}/documents`, { method: 'POST', body: new FormData(ev.target) });
        EW.toast('Document shared!');
        await openCoordChat(reqId, code);
      });
      document.getElementById('ev-msg-form').addEventListener('submit', async (ev) => {
        ev.preventDefault();
        const txt = document.getElementById('ev-msg-inp').value.trim();
        if (!txt) return;
        await cApi(`/api/dashboard/event-coordination/requests/${reqId}/messages`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ messageText: txt })
        });
        await openCoordChat(reqId, code);
      });
    };

    document.querySelectorAll('.ev-chat-btn').forEach(b => b.addEventListener('click', () => openCoordChat(b.dataset.id, b.dataset.code)));

    const openEventQuotePayModal = (r, preferredMode = '') => {
      if (!r) return;
      const grandTotal = Number(r.grandTotal || 0);
      const alreadyPaid = Number(r.paidAmount || 0);
      const balance = Math.max(0, grandTotal - alreadyPaid);
      const advReq = Number(r.advanceAmount || 0);
      const isInitialAdvance = String(r.status || '').toUpperCase() === 'QUOTED' && alreadyPaid < advReq;
      const hasAdvanceOption = advReq > 0 && advReq < balance && alreadyPaid === 0;
      const initialMode = preferredMode === 'FULL'
        ? 'FULL'
        : (preferredMode === 'ADVANCE' && hasAdvanceOption ? 'ADVANCE' : (alreadyPaid > 0 || !hasAdvanceOption ? 'FULL' : 'ADVANCE'));
      const minPay = isInitialAdvance ? Math.min(balance, advReq) : 1;
      const defaultPay = initialMode === 'FULL' ? balance : Math.min(balance, advReq > 0 ? advReq : balance);
      const mgrName = `${r.eventManagerOrg || r.eventManagerName || 'Event Manager'} — ${r.hostedEventName || r.projectTitle || ''}`;

      document.getElementById('am-title').textContent = `${isInitialAdvance ? 'Pay Advance / Full & Accept' : 'Pay Balance / Full'} — ${r.requestCode}`;
      document.getElementById('am-body').innerHTML = `
        <form id="ev-quote-pay-form" style="display:grid; gap:12px;">
          <div style="padding:12px; border:1px solid var(--border-light); border-radius:12px; background:#faf8f5; font-size:0.86rem;">
            <div><strong>${esc(mgrName)}</strong></div>
            <div style="margin-top:4px; color:var(--text-muted);">
              Grand Total: <strong>${money(grandTotal)}</strong> ·
              Required Advance: <strong>${money(advReq)}</strong> ·
              Already Paid: <strong>${money(alreadyPaid)}</strong> ·
              Remaining Balance: <strong style="color:var(--crimson);">${money(balance)}</strong>
            </div>
            ${r.quoteNotes ? `<div style="margin-top:4px; font-size:0.8rem; color:#475569;">Event Manager Terms: ${esc(r.quoteNotes)}</div>` : ''}
          </div>
          <div>
            <label class="form-label">Payment Option *</label>
            <select id="evqp-type" class="form-select">
              ${hasAdvanceOption ? `<option value="ADVANCE" ${initialMode === 'ADVANCE' ? 'selected' : ''}>Advance Payment (${money(advReq)} — Accept Request)</option>` : ''}
              <option value="FULL" ${initialMode === 'FULL' ? 'selected' : ''}>Full Amount (${money(balance)} — Settle Complete Quote)</option>
              <option value="CUSTOM">Custom Amount (Min ${money(minPay)})</option>
            </select>
          </div>
          <div style="display:flex; gap:8px; flex-wrap:wrap;">
            ${hasAdvanceOption ? `<button type="button" class="btn btn-outline-dark btn-sm evqp-preset" data-mode="ADVANCE" data-val="${advReq}">Pay Advance (${money(advReq)})</button>` : ''}
            ${Math.round(balance * 0.5) >= minPay && Math.round(balance * 0.5) < balance ? `<button type="button" class="btn btn-outline-dark btn-sm evqp-preset" data-mode="CUSTOM" data-val="${Math.round(balance * 0.5)}">50% (${money(Math.round(balance * 0.5))})</button>` : ''}
            <button type="button" class="btn btn-outline-dark btn-sm evqp-preset" data-mode="FULL" data-val="${balance}">Pay Full Amount (${money(balance)})</button>
          </div>
          <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
            <div>
              <label class="form-label">Payment Amount Now (₹) *</label>
              <input type="number" id="evqp-amount" class="form-control" min="${minPay}" max="${balance}" step="0.01" required value="${defaultPay}">
            </div>
            <div>
              <label class="form-label">Payment Method</label>
              <select id="evqp-method" class="form-select">
                <option value="RAZORPAY">Razorpay (UPI / Card / NetBanking / Wallet)</option>
                <option value="UPI">Manual UPI / Instant Transfer Record</option>
                <option value="NETBANKING">NEFT / RTGS / NetBanking</option>
                <option value="BANK_TRANSFER">Corporate Bank Transfer</option>
              </select>
            </div>
          </div>
          <div id="evqp-rzp-hint" style="font-size:0.78rem; color:#0f766e; background:#f0fdfa; border:1px solid #99f6e4; border-radius:9px; padding:8px 10px;">
            Razorpay Checkout processes payment securely and automatically accepts the Event Coordination request upon verification.
          </div>
          <div>
            <label class="form-label">Payment Note (visible to Event Manager)</label>
            <input type="text" id="evqp-note" class="form-control" value="${initialMode === 'FULL' ? 'Full payment sent by Casting Studio' : 'Advance payment sent by Casting Studio'}">
          </div>
          <div style="padding:10px 12px;border:1px solid var(--border-light);border-radius:10px;background:#faf8f5;font-size:0.84rem;">
            <div style="display:flex;justify-content:space-between;"><span>Base Fee:</span><strong id="evqp-gst-base">${money(defaultPay)}</strong></div>
            <div style="display:flex;justify-content:space-between;"><span id="evqp-gst-label">GST (18% on ${money(defaultPay)}):</span><strong id="evqp-gst-tax">${money(Number((defaultPay * 0.18).toFixed(2)))}</strong></div>
            <div style="display:flex;justify-content:space-between;border-top:1px solid var(--border-light);padding-top:4px;margin-top:4px;color:var(--crimson);"><span>Total Payable (incl. GST):</span><strong id="evqp-gst-total">${money(Number((defaultPay * 1.18).toFixed(2)))}</strong></div>
          </div>
          <div style="display:flex; justify-content:flex-end; gap:8px; margin-top:4px;">
            <button type="button" class="btn btn-outline-dark btn-sm" onclick="closeArtistModal()">Cancel</button>
            <button type="submit" id="evqp-submit-btn" class="btn btn-primary btn-sm">Pay via Razorpay &amp; Accept</button>
          </div>
        </form>
      `;
      document.getElementById('artist-modal').classList.add('open');

      const typeSelect = document.getElementById('evqp-type');
      const amtInput = document.getElementById('evqp-amount');
      const noteInput = document.getElementById('evqp-note');
      const methodSelect = document.getElementById('evqp-method');
      const submitBtn = document.getElementById('evqp-submit-btn');
      const rzpHint = document.getElementById('evqp-rzp-hint');
      const syncBtn = () => {
        const payAmt = Number(amtInput?.value || 0);
        const gstTax = Number((payAmt * 0.18).toFixed(2));
        const gstTotal = Number((payAmt + gstTax).toFixed(2));
        const bEl = document.getElementById('evqp-gst-base');
        const lEl = document.getElementById('evqp-gst-label');
        const tEl = document.getElementById('evqp-gst-tax');
        const totEl = document.getElementById('evqp-gst-total');
        if (bEl) bEl.textContent = money(payAmt);
        if (lEl) lEl.textContent = `GST (18% on ${money(payAmt)}):`;
        if (tEl) tEl.textContent = money(gstTax);
        if (totEl) totEl.textContent = money(gstTotal);
        const method = methodSelect?.value || 'RAZORPAY';
        if (rzpHint) rzpHint.style.display = (method === 'RAZORPAY' && payAmt > 0) ? 'block' : 'none';
        if (submitBtn) {
          submitBtn.textContent = method === 'RAZORPAY'
            ? `Pay ${money(gstTotal)} via Razorpay →`
            : `Confirm & Record ${money(payAmt)}`;
        }
      };
      syncBtn();
      typeSelect?.addEventListener('change', () => {
        if (typeSelect.value === 'ADVANCE' && hasAdvanceOption) {
          amtInput.value = advReq;
          if (noteInput) noteInput.value = 'Advance payment sent by Casting Studio';
        } else if (typeSelect.value === 'FULL') {
          amtInput.value = balance;
          if (noteInput) noteInput.value = 'Full payment sent by Casting Studio';
        }
        syncBtn();
      });
      amtInput?.addEventListener('input', () => {
        if (typeSelect) typeSelect.value = Number(amtInput.value) >= balance ? 'FULL' : (hasAdvanceOption && Number(amtInput.value) === advReq ? 'ADVANCE' : 'CUSTOM');
        syncBtn();
      });
      methodSelect?.addEventListener('change', syncBtn);
      document.querySelectorAll('.evqp-preset').forEach(pBtn => pBtn.addEventListener('click', () => {
        amtInput.value = pBtn.dataset.val;
        if (typeSelect && pBtn.dataset.mode) typeSelect.value = pBtn.dataset.mode;
        if (noteInput && pBtn.dataset.mode === 'FULL') noteInput.value = 'Full payment sent by Casting Studio';
        if (noteInput && pBtn.dataset.mode === 'ADVANCE') noteInput.value = 'Advance payment sent by Casting Studio';
        syncBtn();
      }));

      const commitAdvancePayment = async ({ payAmt, method, note, razorpayPaymentId = '', razorpayOrderId = '' }) => {
        await cApi(`/api/dashboard/event-coordination/requests/${r.id}/pay-advance`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            advancePaidAmount: payAmt,
            paymentMethod: method,
            razorpayPaymentId,
            razorpayOrderId,
            note
          })
        });
        closeArtistModal();
        EW.toast(isInitialAdvance
          ? `${payAmt >= balance ? 'Full amount' : 'Advance'} ${money(payAmt)} paid via ${method}! Coordination request is now ACCEPTED.`
          : `Payment ${money(payAmt)} recorded via ${method}!`);
        await renderEventCoordination();
      };

      document.getElementById('ev-quote-pay-form')?.addEventListener('submit', async (ev) => {
        ev.preventDefault();
        const payAmt = Number(amtInput?.value || 0);
        const method = methodSelect?.value || 'RAZORPAY';
        const note = document.getElementById('evqp-note').value.trim();
        if (payAmt > 0 && method === 'RAZORPAY') {
          const gstTax = Number((payAmt * 0.18).toFixed(2));
          const gstTotal = Number((payAmt + gstTax).toFixed(2));
          launchRazorpayCheckout({
            amountInr: gstTotal,
            description: `${r.requestCode} — ${mgrName}${gstTax > 0 ? ' (incl. 18% GST)' : ''}`.slice(0, 200),
            receipt: r.requestCode || `PCR-${r.id}`,
            metadata: {
              moduleType: 'EVENT_COORDINATION_PAYMENT',
              referenceId: String(r.id),
              requestCode: String(r.requestCode || ''),
              baseAmount: payAmt,
              gstAmount: gstTax
            },
            buttonEl: submitBtn,
            onVerified: async (verifyRes) => {
              await commitAdvancePayment({
                payAmt,
                method: 'RAZORPAY',
                note,
                razorpayPaymentId: verifyRes?.paymentId || '',
                razorpayOrderId: verifyRes?.orderId || ''
              });
            }
          });
          return;
        }
        try {
          await commitAdvancePayment({ payAmt, method, note });
        } catch (err) {
          EW.toast(err.message, 'error');
        }
      });
    };

    document.querySelectorAll('.ev-create-contract-btn').forEach(b => b.addEventListener('click', async () => {
      b.disabled = true;
      try {
        await cApi(`/api/dashboard/event-coordination/requests/${b.dataset.id}/contract`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({})
        });
        EW.toast('Contract created! Please sign the contract to unlock payment.');
        await renderEventCoordination();
      } catch (err) {
        b.disabled = false;
        EW.toast(err.message || 'Could not create contract', 'error');
      }
    }));

    document.querySelectorAll('.ev-sign-contract-btn').forEach(b => b.addEventListener('click', async () => {
      b.disabled = true;
      try {
        await cApi(`/api/dashboard/event-coordination/requests/${b.dataset.id}/contract/sign`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({})
        });
        EW.toast('Contract signed! You can now proceed with advance payment.');
        await renderEventCoordination();
      } catch (err) {
        b.disabled = false;
        EW.toast(err.message || 'Could not sign contract', 'error');
      }
    }));

    document.querySelectorAll('.ev-pay-btn').forEach(b => b.addEventListener('click', () => {
      const r = requests.find(x => Number(x.id) === Number(b.dataset.id));
      openEventQuotePayModal(r, b.dataset.mode || '');
    }));
  }

  // ==================== 11. VENDOR COORDINATION & VENUES ====================
  let vcCoordState = { dirFilter: 'ALL', companyUserId: '', category: '', city: '', maxPrice: '', q: '' };

  async function renderVendorCoordination() {
    const viewBox = getViewBox();
    if (!viewBox) return;
    viewBox.innerHTML = `
      ${typeof modCtx.topBannerHtml === 'function' ? modCtx.topBannerHtml() : ''}
      <div class="card" style="padding:20px;">
        <h3 style="margin:0 0 8px;">Coordinate Vendors via Event Management</h3>
        <p style="margin:0;color:var(--text-muted);font-size:0.9rem;">Direct Vendor coordination is disabled. Send shoot or event coordination requests through <strong>Event Coordination</strong> so Event Organizers manage venues and service vendors for you.</p>
      </div>`;
    return;
  }

  async function _legacyRenderVendorCoordinationDisabled() {
    const [
      { optionsHtml },
      vendors,
      services,
      bookings,
      quotations,
      payments,
      venues,
      venueEnquiries,
      venueQuotations,
      venueBookings
    ] = await Promise.all([
      loadProjectsDropdown(''),
      cApi('/api/dashboard/vendor-coordination/vendors'),
      cApi('/api/dashboard/vendor-coordination/services').catch(() => []),
      cApi('/api/dashboard/vendor-coordination/bookings'),
      cApi('/api/dashboard/vendor-coordination/quotations'),
      cApi('/api/dashboard/vendor-coordination/payments'),
      cApi('/api/dashboard/vendor-coordination/venues').catch(() => []),
      cApi('/api/dashboard/vendor-coordination/venues/enquiries').catch(() => []),
      cApi('/api/dashboard/vendor-coordination/venues/quotations').catch(() => []),
      cApi('/api/dashboard/vendor-coordination/venues/bookings').catch(() => [])
    ]);

    const companyOptionsMap = new Map();
    vendors.forEach(v => {
      if (v.vendorId != null) companyOptionsMap.set(String(v.vendorId), v.businessName);
    });
    venues.forEach(v => {
      if (v.vendorUserId != null && !companyOptionsMap.has(String(v.vendorUserId))) {
        companyOptionsMap.set(String(v.vendorUserId), v.vendorCompanyName || v.venueName);
      }
    });

    const filterVenueList = (list) => list.filter(v => {
      if (vcCoordState.companyUserId && String(v.vendorUserId || '') !== String(vcCoordState.companyUserId)) return false;
      if (vcCoordState.category) {
        if (vcCoordState.category.startsWith('SVC:')) return false;
        const vt = vcCoordState.category.startsWith('VENUE:') ? vcCoordState.category.slice(6) : vcCoordState.category;
        if (!String(v.venueType || '').toLowerCase().includes(vt.toLowerCase())) return false;
      }
      if (vcCoordState.city && !String((v.city || '') + ' ' + (v.address || '')).toLowerCase().includes(vcCoordState.city.toLowerCase())) return false;
      if (vcCoordState.maxPrice && Number(v.pricePerDay || 0) > Number(vcCoordState.maxPrice)) return false;
      if (vcCoordState.q) {
        const hay = `${v.venueName || ''} ${v.venueType || ''} ${v.city || ''} ${v.vendorCompanyName || ''} ${v.description || ''}`.toLowerCase();
        if (!hay.includes(vcCoordState.q.toLowerCase())) return false;
      }
      return true;
    });

    const filterVendorList = (list) => list.filter(v => {
      if (vcCoordState.companyUserId && String(v.vendorId) !== String(vcCoordState.companyUserId)) return false;
      if (vcCoordState.category) {
        if (vcCoordState.category.startsWith('VENUE:')) return false;
        const cat = vcCoordState.category.startsWith('SVC:') ? vcCoordState.category.slice(4) : vcCoordState.category;
        const svcs = Array.isArray(v.services) ? v.services : [];
        const matchCat = String(v.vendorCategory || '').toLowerCase().includes(cat.toLowerCase())
          || svcs.some(s => String(s.vendorCategory || '').toLowerCase().includes(cat.toLowerCase()));
        if (!matchCat) return false;
      }
      if (vcCoordState.city && !String((v.city || '') + ' ' + (v.serviceAreas || '')).toLowerCase().includes(vcCoordState.city.toLowerCase())) return false;
      if (vcCoordState.maxPrice && Number(v.startingPrice || 0) > Number(vcCoordState.maxPrice)) return false;
      if (vcCoordState.q) {
        const svcs = Array.isArray(v.services) ? v.services : [];
        const hay = `${v.businessName || ''} ${v.vendorCategory || ''} ${v.aboutBusiness || ''} ${svcs.map(s => s.serviceName).join(' ')}`.toLowerCase();
        if (!hay.includes(vcCoordState.q.toLowerCase())) return false;
      }
      return true;
    });

    const filterServiceList = (list) => list.filter(s => {
      if (vcCoordState.companyUserId && String(s.vendorId) !== String(vcCoordState.companyUserId)) return false;
      if (vcCoordState.category) {
        if (vcCoordState.category.startsWith('VENUE:')) return false;
        const cat = vcCoordState.category.startsWith('SVC:') ? vcCoordState.category.slice(4) : vcCoordState.category;
        if (!String(s.vendorCategory || '').toLowerCase().includes(cat.toLowerCase())) return false;
      }
      if (vcCoordState.city && !String((s.location || '') + ' ' + (s.vendorCity || '')).toLowerCase().includes(vcCoordState.city.toLowerCase())) return false;
      if (vcCoordState.maxPrice && Number(s.price || 0) > Number(vcCoordState.maxPrice)) return false;
      if (vcCoordState.q) {
        const hay = `${s.serviceName || ''} ${s.description || ''} ${s.businessName || ''} ${s.vendorCategory || ''}`.toLowerCase();
        if (!hay.includes(vcCoordState.q.toLowerCase())) return false;
      }
      return true;
    });

    const filteredVenues = filterVenueList(venues);
    const filteredVendors = filterVendorList(vendors);
    const filteredServices = filterServiceList(services);

    const renderVendorCards = (list) => list.length ? list.map(v => {
      const svcs = Array.isArray(v.services) ? v.services : [];
      return `
      <div class="card" style="padding:16px; display:flex; flex-direction:column; gap:8px;">
        <div style="display:flex; justify-content:space-between; align-items:flex-start; gap:8px;">
          <div style="display:flex; gap:10px; align-items:center; min-width:0;">
            ${avatarHtml(v.logoUrl, v.businessName, 46)}
            <div style="min-width:0;">
              <strong style="display:block; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">${esc(v.businessName)}</strong>
              <div style="font-size:0.8rem; color:var(--text-muted);">${esc(v.vendorCategory)} · ${esc(v.city || 'India')}</div>
            </div>
          </div>
          <span class="badge badge-approved">From ${money(v.startingPrice)}</span>
        </div>
        <div style="display:flex; justify-content:space-between; font-size:0.78rem; color:#B45309; font-weight:700;">
          <span>★ ${Number(v.partnerRating || v.avgRating || 0).toFixed(1)} (${v.partnerRatingCount || v.reviewCount || 0} ratings)</span>
          <span style="color:var(--crimson);">${svcs.length} Service${svcs.length === 1 ? '' : 's'} · ${v.projectsCount || 0} Projects</span>
        </div>
        <div style="font-size:0.8rem; color:var(--text-muted);">${esc(v.aboutBusiness || '')}</div>
        ${svcs.length
          ? `<div style="font-size:0.76rem; padding:6px 8px; border-radius:8px; background:var(--bg-ivory); border:1px solid var(--border-light);"><strong>Published:</strong> ${svcs.slice(0, 2).map(s => esc(s.serviceName)).join(', ')}${svcs.length > 2 ? ` +${svcs.length - 2} more` : ''}</div>`
          : `<div style="font-size:0.76rem; color:var(--text-muted); font-style:italic;">No packages published yet — send custom brief if needed.</div>`}
        <div style="display:flex; gap:6px; margin-top:auto; flex-wrap:wrap;">
          <button type="button" class="btn btn-outline-dark btn-sm vnd-explore-btn" data-uid="${v.vendorId}" data-name="${esc(v.businessName)}" style="flex:1;">Company Details</button>
          <button type="button" class="btn btn-primary btn-sm vnd-enq-btn" data-id="${v.vendorId}" data-name="${esc(v.businessName)}" data-cat="${esc(v.vendorCategory)}" style="flex:1.15;">${svcs.length ? 'Select Service &amp; Request →' : 'Request Quote →'}</button>
        </div>
      </div>`; }).join('') : '<p style="color:var(--text-muted);">No matching service vendors found.</p>';

    const renderServiceCards = (list) => list.length ? list.map(s => {
      const photos = Array.isArray(s.photos) && s.photos.length ? s.photos : (s.imageUrl ? [s.imageUrl] : []);
      const videos = Array.isArray(s.videos) ? s.videos : [];
      return `
      <div class="card" style="padding:16px; display:flex; flex-direction:column; gap:8px;">
        ${(photos[0] || videos.length) ? `
          <div class="vc-svc-media-open" data-sid="${s.serviceId || s.id}" title="Click on photo to open all photos &amp; videos" style="position:relative; border-radius:10px; overflow:hidden; cursor:pointer; background:#14131B;">
            ${photos[0]
              ? `<img src="${esc(photos[0])}" alt="${esc(s.serviceName)}" style="width:100%; height:132px; object-fit:cover; display:block;">`
              : `<div style="width:100%; height:132px; display:grid; place-items:center; color:#fff; font-weight:700;">🎬 Click to Play Demo Video (${videos.length})</div>`}
            <div style="position:absolute; bottom:6px; right:6px; display:flex; gap:4px;">
              ${photos.length ? `<span class="badge badge-neutral" style="background:rgba(15,23,42,0.85); color:#fff;">📷 ${photos.length} Photo${photos.length > 1 ? 's' : ''}</span>` : ''}
              ${videos.length ? `<span class="badge badge-neutral" style="background:rgba(180,28,58,0.92); color:#fff;">🎬 ${videos.length} Video${videos.length > 1 ? 's' : ''}</span>` : ''}
            </div>
          </div>` : ''}
        <div style="display:flex; justify-content:space-between; gap:6px; align-items:flex-start;">
          <span class="badge badge-neutral">${esc(s.vendorCategory || 'Service')}</span>
          <span class="badge badge-approved">${money(s.price || 0)} / ${esc(s.pricingUnit || 'PER_DAY')}</span>
        </div>
        <strong style="font-size:0.96rem;">${esc(s.serviceName)}</strong>
        <div style="font-size:0.8rem; color:var(--text-muted);">📍 ${esc(s.location || s.vendorCity || 'India')}</div>
        <div style="font-size:0.8rem;">Provided by <strong>${esc(s.businessName)}</strong> <span style="color:#B45309;">(★ ${Number(s.avgRating || 0).toFixed(1)})</span></div>
        ${s.description ? `<div style="font-size:0.78rem; color:var(--text-muted);">${esc(s.description).slice(0, 100)}</div>` : ''}
        ${s.customerUpdateInfo?.hasInfo ? `<div style="font-size:0.74rem; color:#065F46; background:#ECFDF5; border:1px solid #A7F3D0; border-radius:8px; padding:4px 8px; font-weight:600;">📋 Facility &amp; Pricing Info Updated ✓</div>` : ''}
        <div style="display:flex; gap:6px; margin-top:auto; flex-wrap:wrap;">
          <button type="button" class="btn btn-outline-dark btn-sm vc-svc-about-btn" data-sid="${s.serviceId || s.id}" style="flex:1;">About Service</button>
          <button type="button" class="btn btn-outline-dark btn-sm vnd-explore-btn" data-uid="${s.vendorId}" data-name="${esc(s.businessName)}" style="flex:1;">Company Details</button>
          <button type="button" class="btn btn-primary btn-sm vc-svc-req-btn" data-sid="${s.serviceId || s.id}" style="flex:1.25;">Request Service →</button>
        </div>
      </div>`; }).join('') : '<p style="color:var(--text-muted);">No published service packages matched your filter.</p>';

    const renderVenueCards = (list) => list.length ? list.map(v => {
      const photos = Array.isArray(v.photos) && v.photos.length ? v.photos : (v.coverImageUrl ? [v.coverImageUrl] : []);
      const videos = Array.isArray(v.videos) ? v.videos : [];
      const perks = [
        v.parking ? 'Parking' : '',
        v.powerBackup ? 'Power Backup' : '',
        v.airConditioning ? 'AC' : '',
        v.changingRooms ? 'Changing Rooms' : '',
        v.generator ? 'Generator' : ''
      ].filter(Boolean).slice(0, 4);
      return `
        <div class="card" style="padding:16px; display:flex; flex-direction:column; gap:8px;">
          ${(photos[0] || videos.length) ? `
            <div class="vnu-media-open" data-vid="${v.id}" title="Click on photo to open all photos &amp; videos" style="position:relative; border-radius:10px; overflow:hidden; cursor:pointer; background:#14131B;">
              ${photos[0]
                ? `<img src="${esc(photos[0])}" alt="${esc(v.venueName)}" style="width:100%; height:132px; object-fit:cover; display:block;">`
                : `<div style="width:100%; height:132px; display:grid; place-items:center; color:#fff; font-weight:700;">🎬 Click to Play Venue Video (${videos.length})</div>`}
              <div style="position:absolute; bottom:6px; right:6px; display:flex; gap:4px;">
                ${photos.length ? `<span class="badge badge-neutral" style="background:rgba(15,23,42,0.85); color:#fff;">📷 ${photos.length} Photo${photos.length > 1 ? 's' : ''}</span>` : ''}
                ${videos.length ? `<span class="badge badge-neutral" style="background:rgba(180,28,58,0.92); color:#fff;">🎬 ${videos.length} Video${videos.length > 1 ? 's' : ''}</span>` : ''}
              </div>
            </div>` : ''}
          <div style="display:flex; justify-content:space-between; align-items:flex-start; gap:8px;">
            <div style="display:flex; gap:10px; align-items:center; min-width:0;">
              ${avatarHtml(v.vendorLogoUrl || photos[0], v.vendorCompanyName || v.venueName, 44)}
              <div style="min-width:0;">
                <strong>${esc(v.venueName)}</strong>
                <div style="font-size:0.8rem; color:var(--text-muted);">${esc(v.venueType || 'Shooting Location')} · ${esc(v.city || 'India')}</div>
                <div style="font-size:0.76rem; color:var(--text-muted);">Partner: ${esc(v.vendorCompanyName || 'Verified Venue Vendor')}</div>
              </div>
            </div>
            <span class="badge badge-approved">${money(v.pricePerDay || 0)}/day</span>
          </div>
          <div style="display:flex; justify-content:space-between; font-size:0.78rem; color:#B45309; font-weight:700;">
            <span>★ ${Number(v.avgRating || 0).toFixed(1)} (${v.ratingCount || 0} ratings · 💬 ${v.commentCount || 0})</span>
            <span style="color:var(--text-body); font-weight:600;">Cap: ${v.minCapacity || 0}–${v.maxCapacity || 'Flex'}</span>
          </div>
          ${perks.length ? `<div style="font-size:0.75rem; color:var(--text-muted);">${perks.map(p => `✓ ${esc(p)}`).join(' · ')}</div>` : ''}
          ${v.customerUpdateInfo?.hasInfo ? `<div style="font-size:0.74rem; color:#065F46; background:#ECFDF5; border:1px solid #A7F3D0; border-radius:8px; padding:4px 8px; font-weight:600;">📋 Venue &amp; Facility Info Updated ✓</div>` : ''}
          <div style="display:flex; gap:6px; margin-top:auto; flex-wrap:wrap;">
            <button type="button" class="btn btn-outline-dark btn-sm vnu-about-btn" data-vid="${v.id}" style="flex:1;">About Venue</button>
            ${v.vendorUserId ? `<button type="button" class="btn btn-outline-dark btn-sm vnu-explore-btn" data-uid="${v.vendorUserId}" data-name="${esc(v.vendorCompanyName || v.venueName)}" style="flex:1;">Company Details</button>` : ''}
            <button type="button" class="btn btn-primary btn-sm vnu-enq-btn" data-id="${v.id}" data-name="${esc(v.venueName)}" data-city="${esc(v.city || '')}" style="flex:1.2;">Request Venue →</button>
          </div>
        </div>`;
    }).join('') : '<p style="color:var(--text-muted);">No approved vendor venues matched your filters.</p>';

    const showCompanies = vcCoordState.dirFilter === 'ALL' || vcCoordState.dirFilter === 'COMPANIES';
    const showVenues = vcCoordState.dirFilter === 'ALL' || vcCoordState.dirFilter === 'VENUES';
    const showServices = vcCoordState.dirFilter === 'ALL' || vcCoordState.dirFilter === 'SERVICES';

    const venueTypesList = Array.from(new Set([
      'Shooting Location', 'Recording Studio', 'Photography Studio', 'Banquet Hall',
      'Convention Center', 'Auditorium', 'Resort', 'Outdoor Lawn', 'Function Hall',
      'Party Hall', 'Marriage Hall',
      ...venues.map(v => v.venueType).filter(Boolean)
    ]));
    const serviceCatsList = Array.from(new Set([
      'Production & Camera Services', 'Lighting & Equipment Rental', 'Video Editing & Post-Production',
      'Audio & Music Production', 'Art, Set, Costume & Makeup', 'Event & Logistics Services',
      'Equipment', 'Lighting', 'Camera', 'Costume', 'Makeup', 'Transportation', 'Accommodation',
      ...vendors.map(v => v.vendorCategory).filter(Boolean),
      ...services.map(s => s.vendorCategory).filter(Boolean)
    ]));

    getViewBox().innerHTML = (typeof modCtx.topBannerHtml === 'function' ? modCtx.topBannerHtml() : '') + `
      <div class="dash-page-head">
        <div>
          <h2>Vendor &amp; Venue Coordination</h2>
          <p class="dash-sub">Filter Vendor Companies, Shooting Venues &amp; Production Services in one place, inspect full facilities/photos/videos, select a venue or service, and schedule recce meetings &amp; quotes.</p>
        </div>
      </div>

      <div class="card" style="padding:18px; margin-bottom:18px;">
        <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px; margin-bottom:12px;">
          <h3 style="margin:0;">Vendor Companies, Venues &amp; Services</h3>
          <button type="button" class="btn btn-outline-dark btn-sm"
            onclick="const p=document.getElementById('vc-filter-panel');const open=p.style.display==='none';p.style.display=open?'block':'none';this.textContent=open?'Hide Filter ▲':'Filter ▼';">Filter ▼</button>
        </div>
        <div id="vc-filter-panel" style="display:none; padding:12px 14px; border:1px solid var(--border-light); border-radius:12px; margin-bottom:16px;">
          <div style="display:flex; gap:6px; flex-wrap:wrap; margin-bottom:10px;">
            <button type="button" class="btn btn-sm ${vcCoordState.dirFilter === 'ALL' ? 'btn-dark' : 'btn-outline-dark'} vc-dir-tab" data-dir="ALL">All (<span id="vc-tab-comp">${filteredVendors.length}</span> Companies · <span id="vc-tab-ven">${filteredVenues.length}</span> Venues · <span id="vc-tab-svc">${filteredServices.length}</span> Services)</button>
            <button type="button" class="btn btn-sm ${vcCoordState.dirFilter === 'COMPANIES' ? 'btn-dark' : 'btn-outline-dark'} vc-dir-tab" data-dir="COMPANIES">Vendor Companies (<span class="vc-tab-comp-only">${filteredVendors.length}</span>)</button>
            <button type="button" class="btn btn-sm ${vcCoordState.dirFilter === 'VENUES' ? 'btn-dark' : 'btn-outline-dark'} vc-dir-tab" data-dir="VENUES">Venues &amp; Locations (<span class="vc-tab-ven-only">${filteredVenues.length}</span>)</button>
            <button type="button" class="btn btn-sm ${vcCoordState.dirFilter === 'SERVICES' ? 'btn-dark' : 'btn-outline-dark'} vc-dir-tab" data-dir="SERVICES">Published Services (<span class="vc-tab-svc-only">${filteredServices.length}</span>)</button>
          </div>
          <div style="display:flex; gap:10px; flex-wrap:wrap;">
            <select id="vc-dir-filter" class="form-select" style="max-width:210px;">
              <option value="ALL" ${vcCoordState.dirFilter === 'ALL' ? 'selected' : ''}>All Companies, Venues &amp; Services</option>
              <option value="COMPANIES" ${vcCoordState.dirFilter === 'COMPANIES' ? 'selected' : ''}>Vendor Companies Only</option>
              <option value="VENUES" ${vcCoordState.dirFilter === 'VENUES' ? 'selected' : ''}>Venues &amp; Shooting Locations Only</option>
              <option value="SERVICES" ${vcCoordState.dirFilter === 'SERVICES' ? 'selected' : ''}>Published Services Only</option>
            </select>
            <select id="vc-company-filter" class="form-select" style="max-width:210px;">
              <option value="">All Vendor Companies</option>
              ${Array.from(companyOptionsMap.entries()).map(([uid, name]) => `<option value="${esc(uid)}" ${String(vcCoordState.companyUserId) === String(uid) ? 'selected' : ''}>${esc(name)}</option>`).join('')}
            </select>
            <select id="vc-cat" class="form-select" style="max-width:225px;">
              <option value="">All Venue &amp; Service Types</option>
              <optgroup label="Venues &amp; Shooting Locations">
                ${venueTypesList.map(t => `<option value="VENUE:${esc(t)}" ${vcCoordState.category === `VENUE:${t}` ? 'selected' : ''}>${esc(t)}</option>`).join('')}
              </optgroup>
              <optgroup label="Production Service Categories">
                ${serviceCatsList.map(c => `<option value="SVC:${esc(c)}" ${vcCoordState.category === `SVC:${c}` ? 'selected' : ''}>${esc(c)}</option>`).join('')}
              </optgroup>
            </select>
            <input id="vc-city" class="form-control" style="max-width:140px;" placeholder="City" value="${esc(vcCoordState.city)}">
            <input id="vc-max-price" type="number" min="0" class="form-control" style="max-width:145px;" placeholder="Max Price/Day (₹)" value="${esc(vcCoordState.maxPrice)}">
            <input id="vc-q" class="form-control" style="max-width:215px;" placeholder="Search company, venue or service..." value="${esc(vcCoordState.q)}">
            <button type="button" id="vc-search-btn" class="btn btn-primary btn-sm">Apply Filter</button>
            <button type="button" id="vc-reset-btn" class="btn btn-outline-dark btn-sm">Reset</button>
          </div>
        </div>

        <div id="vc-companies-section" style="${showCompanies ? '' : 'display:none;'} margin-bottom:18px;">
          <h4 style="margin:0 0 10px;">Vendor Companies (<span id="vc-mgr-count">${filteredVendors.length}</span>)</h4>
          <div id="vc-grid" style="display:grid; grid-template-columns:repeat(auto-fill,minmax(265px,1fr)); gap:12px;">
            ${renderVendorCards(filteredVendors)}
          </div>
        </div>

        <div id="vc-venues-section" style="${showVenues ? '' : 'display:none;'} margin-bottom:18px;">
          <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:8px; margin-bottom:10px;">
            <h4 style="margin:0;">Vendor Venues &amp; Shooting Locations (<span id="vv-count">${filteredVenues.length}</span>)</h4>
            <span class="badge badge-showcase">Synced with Venue Vendors Portal</span>
          </div>
          <div id="vv-grid" style="display:grid; grid-template-columns:repeat(auto-fill,minmax(270px,1fr)); gap:12px;">
            ${renderVenueCards(filteredVenues)}
          </div>
        </div>

        <div id="vc-services-section" style="${showServices ? '' : 'display:none;'}">
          <h4 style="margin:0 0 10px;">Published Vendor Service Packages (<span id="vc-svc-count">${filteredServices.length}</span>)</h4>
          <div id="vc-svc-grid" style="display:grid; grid-template-columns:repeat(auto-fill,minmax(265px,1fr)); gap:12px;">
            ${renderServiceCards(filteredServices)}
          </div>
        </div>
      </div>

      ${(venueEnquiries.length || venueQuotations.length || venueBookings.length) ? `
      <div class="card" style="padding:18px; margin-bottom:18px;">
        <h3 style="margin-bottom:12px;">Venue Enquiries, Quotations &amp; Bookings</h3>
        ${venueQuotations.length ? `
          <h4 style="margin:8px 0;">Venue Quotations (${venueQuotations.length})</h4>
          <div style="overflow-x:auto; margin-bottom:12px;">
            <table class="ew-table">
              <thead><tr><th>Quote Code</th><th>Venue</th><th>Total</th><th>Advance</th><th>Status</th><th>Action</th></tr></thead>
              <tbody>
                ${venueQuotations.map(q => {
                  const st = String(q.status || '').toUpperCase();
                  const paySt = String(q.paymentStatus || 'PENDING').toUpperCase();
                  const totalAmt = Number(q.totalAmount || q.grandTotal || 0);
                  const advAmt = Number(q.advanceAmount || 0);
                  const paidAmt = Number(q.paidAmount || 0);
                  const canRespond = !['REJECTED', 'DECLINED', 'CANCELLED', 'EXPIRED'].includes(st) && paySt !== 'PAID';
                  return `
                  <tr>
                    <td class="mono">${esc(q.quotationCode)}</td>
                    <td><strong>${esc(q.venueName)}</strong></td>
                    <td>${money(totalAmt)}</td>
                    <td>${money(advAmt)}${paidAmt > 0 ? `<br><small style="color:#059669;">Paid: ${money(paidAmt)}</small>` : ''}</td>
                    <td><span class="badge ${EW_OPS.opBadge(st)}">${esc(st)}</span>${paidAmt > 0 ? `<br><span class="badge ${EW_OPS.opBadge(paySt)}" style="margin-top:3px;">${esc(paySt)}</span>` : ''}</td>
                    <td style="display:flex; gap:6px; flex-wrap:wrap;">
                      ${canRespond ? `
                        <button type="button" class="btn btn-primary btn-sm vv-q-pay-open" data-id="${q.id}">${st === 'ACCEPTED' ? 'Pay Advance / Balance' : 'Confirm & Pay Advance'}</button>
                        ${st !== 'ON_HOLD' ? `<button type="button" class="btn btn-outline-dark btn-sm vv-q-resp" data-id="${q.id}" data-act="HOLD">Place on Hold</button>` : ''}
                        ${st !== 'ACCEPTED' ? `<button type="button" class="btn btn-outline-dark btn-sm vv-q-resp" data-id="${q.id}" data-act="DECLINE">Decline</button>` : ''}
                      ` : (paySt === 'PAID' ? '<span class="badge badge-approved">Paid ✓</span>' : '—')}
                    </td>
                  </tr>`;
                }).join('')}
              </tbody>
            </table>
          </div>` : ''}
        <div style="display:grid; grid-template-columns:1fr 1fr; gap:14px;">
          <div>
            <h4 style="margin-bottom:8px;">Venue Enquiries (${venueEnquiries.length})</h4>
            ${venueEnquiries.map(e => `
              <div style="padding:10px; border:1px solid var(--border-light); border-radius:10px; margin-bottom:6px; font-size:0.84rem;">
                <strong>${esc(e.enquiryCode)} — ${esc(e.venueName)}</strong> <span class="badge ${EW_OPS.opBadge(e.status)}">${esc(e.status)}</span>
                <div style="color:var(--text-muted);">${esc(e.eventName || '')} · Date: ${esc(e.dateRangesSummary || (e.eventDate + (e.eventEndDate ? ` → ${e.eventEndDate}` : '')))}</div>
                ${e.meetingScheduledAt || e.meetingLinkOrPlace ? `<div style="font-size:0.78rem; margin-top:2px;">${e.meetingScheduledAt ? `📅 Recce: ${esc(e.meetingScheduledAt.replace('T', ' ').slice(0, 16))} ` : ''}${e.meetingLinkOrPlace ? `🔗 ${linkifyIfUrl(e.meetingLinkOrPlace)}` : ''}</div>` : ''}
              </div>`).join('') || '<p style="color:var(--text-muted);">No venue enquiries yet.</p>'}
          </div>
          <div>
            <h4 style="margin-bottom:8px;">Venue Bookings (${venueBookings.length})</h4>
            ${venueBookings.map(b => `
              <div style="padding:10px; border:1px solid var(--border-light); border-radius:10px; margin-bottom:6px; font-size:0.84rem; display:flex; justify-content:space-between; align-items:center; gap:8px;">
                <div>
                  <strong>${esc(b.bookingCode)} — ${esc(b.venueName)}</strong> <span class="badge ${EW_OPS.opBadge(b.status)}">${esc(b.status)}</span>
                  <div style="color:var(--text-muted);">${esc(b.eventDate)} · ${money(b.totalAmount || 0)}</div>
                </div>
                ${b.status === 'PENDING' ? `<button type="button" class="btn btn-dark btn-sm vv-bk-confirm" data-id="${b.id}">Confirm</button>` : ''}
              </div>`).join('') || '<p style="color:var(--text-muted);">No venue bookings yet.</p>'}
          </div>
        </div>
      </div>` : ''}

      <div class="card" style="padding:18px; margin-bottom:18px;">
        <h3 style="margin-bottom:12px;">Compare Service Vendor Quotations (${quotations.length})</h3>
        ${quotations.length ? `
          <div style="overflow-x:auto;">
            <table class="ew-table">
              <thead><tr><th>Quote Code</th><th>Vendor</th><th>Service</th><th>Subtotal / Tax</th><th>Grand Total</th><th>Advance</th><th>Status</th><th>Action</th></tr></thead>
              <tbody>
                ${quotations.map(q => {
                  const st = String(q.status || '').toUpperCase();
                  const paySt = String(q.paymentStatus || 'PENDING').toUpperCase();
                  const subAmt = Number(q.subtotal ?? q.unitPrice ?? 0);
                  const taxAmt = Number(q.taxAmount || 0);
                  const grandAmt = Number(q.grandTotal || 0);
                  const advAmt = Number(q.advanceAmount ?? q.advanceRequired ?? 0);
                  const paidAmt = Number(q.paidAmount || 0);
                  const canAct = !['REJECTED', 'DECLINED', 'CANCELLED', 'EXPIRED'].includes(st) && paySt !== 'PAID';
                  return `
                  <tr>
                    <td class="mono">${esc(q.quotationCode)}</td>
                    <td><strong>${esc(q.vendorName)}</strong></td>
                    <td>${esc(q.serviceName)}<br><small style="color:var(--text-muted);">${esc(q.notes || q.termsAndConditions || '')}</small></td>
                    <td>${money(subAmt)} + ${money(taxAmt)}</td>
                    <td><strong>${money(grandAmt)}</strong></td>
                    <td>${money(advAmt)}${paidAmt > 0 ? `<br><small style="color:#059669;">Paid: ${money(paidAmt)}</small>` : ''}</td>
                    <td><span class="badge ${EW_OPS.opBadge(st)}">${esc(st)}</span>${paidAmt > 0 || st === 'ACCEPTED' ? `<br><span class="badge ${EW_OPS.opBadge(paySt)}" style="margin-top:3px;">${esc(paySt)}</span>` : ''}</td>
                    <td style="display:flex; gap:6px; flex-wrap:wrap;">
                      ${canAct ? `
                        <button type="button" class="btn btn-primary btn-sm vc-q-pay-open" data-id="${q.id}">${st === 'ACCEPTED' ? 'Pay Advance / Balance' : 'Confirm & Pay Advance'}</button>
                        ${st !== 'ON_HOLD' ? `<button type="button" class="btn btn-outline-dark btn-sm vc-q-resp" data-id="${q.id}" data-act="HOLD">Place on Hold</button>` : ''}
                        ${st !== 'ACCEPTED' ? `<button type="button" class="btn btn-outline-dark btn-sm vc-q-resp" data-id="${q.id}" data-act="DECLINE">Decline</button>` : ''}
                      ` : (paySt === 'PAID' ? '<span class="badge badge-approved">Paid ✓</span>' : '—')}
                    </td>
                  </tr>`;
                }).join('')}
              </tbody>
            </table>
          </div>
        ` : '<p style="color:var(--text-muted);">No quotations received yet. Select a service or send an enquiry above to receive proposals.</p>'}
      </div>

      <div style="display:grid; grid-template-columns:1fr 1fr; gap:18px;">
        <div class="card" style="padding:18px;">
          <h3 style="margin-bottom:12px;">Service Vendor Enquiries &amp; Bookings (${bookings.length})</h3>
          ${bookings.length ? bookings.map(b => `
            <div style="padding:10px; border:1px solid var(--border-light); border-radius:10px; margin-bottom:8px;">
              <strong>${esc(b.bookingCode)} — ${esc(b.vendorName)}</strong> <span class="badge ${EW_OPS.opBadge(b.status)}">${esc(b.status)}</span>
              <div style="font-size:0.8rem; color:var(--text-muted);">🎯 ${esc(b.serviceName || 'Custom Package')} (${esc(b.vendorCategory)}) · ${esc(b.eventName)} (${esc(b.eventDate)}${b.endDate ? ` → ${esc(b.endDate)}` : ''}) · ${money(b.agreedAmount || b.expectedBudget || 0)}</div>
              ${b.meetingScheduledAt || b.meetingLinkOrPlace ? `<div style="font-size:0.78rem; margin-top:2px;">${b.meetingScheduledAt ? `📅 Meet: ${esc(b.meetingScheduledAt.replace('T', ' ').slice(0, 16))} ` : ''}${b.meetingLinkOrPlace ? `🔗 ${linkifyIfUrl(b.meetingLinkOrPlace)}` : ''}</div>` : ''}
            </div>`).join('') : '<p style="color:var(--text-muted);">No vendor bookings yet.</p>'}
        </div>
        <div class="card" style="padding:18px;">
          <h3 style="margin-bottom:12px;">Vendor Payment Tracking (${payments.length})</h3>
          ${payments.length ? payments.map(p => `
            <div style="padding:10px; border:1px solid var(--border-light); border-radius:10px; margin-bottom:8px; display:flex; justify-content:space-between; align-items:center; gap:8px;">
              <div>
                <strong>${esc(p.transactionReference)}</strong> <span class="badge ${EW_OPS.opBadge(p.paymentStatus)}">${esc(p.paymentStatus)}</span>
                <div style="font-size:0.8rem; color:var(--text-muted);">Paid: ${money(p.paidAmount)} / Total: ${money(p.totalAmount)}</div>
              </div>
              <div style="display:flex;gap:6px;flex-wrap:wrap;">
                ${Number(p.paidAmount || 0) > 0 ? `<button type="button" class="btn btn-outline btn-sm vc-inv-btn" data-id="${p.id}">⬇ Invoice</button>` : ''}
                ${p.paymentStatus !== 'PAID' ? `<button type="button" class="btn btn-dark btn-sm vc-pay-btn" data-id="${p.id}" data-amt="${p.totalAmount}" data-paid="${p.paidAmount || 0}" data-adv="${p.advanceAmount || 0}">Pay Advance / Balance</button>` : ''}
              </div>
            </div>`).join('') : '<p style="color:var(--text-muted);">Confirmed bookings will appear here for payment tracking.</p>'}
        </div>
      </div>`;

    let latestVenues = filteredVenues;
    let latestVendors = filteredVendors;
    let latestServices = filteredServices;

    const openVenueRequestModal = (v) => {
      document.getElementById('am-title').textContent = `Request Shooting Venue — ${v.venueName}`;
      document.getElementById('am-body').innerHTML = `
        <form id="vv-enq-form" style="display:grid; gap:12px;">
          <div>
            <label class="form-label">Movie Project</label>
            <select name="projectId" class="form-select">${optionsHtml(false)}</select>
          </div>
          <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
            <div><label class="form-label">Shoot Start Date *</label><input type="date" name="eventDate" class="form-control" required value="${new Date(Date.now() + 7 * 86400000).toISOString().slice(0, 10)}"></div>
            <div><label class="form-label">Shoot End Date</label><input type="date" name="eventEndDate" class="form-control"></div>
          </div>
          <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
            <div><label class="form-label">Recce / Meeting Date &amp; Time</label><input type="datetime-local" name="meetingScheduledAt" class="form-control"></div>
            <div><label class="form-label">Recce Venue / Zoom Link</label><input type="text" name="meetingLinkOrPlace" class="form-control" placeholder="Zoom link or location address"></div>
          </div>
          <div>
            <label class="form-label">Expected Crew / Artists Count</label>
            <input type="number" name="guestCount" class="form-control" min="1" value="60">
          </div>
          <div>
            <label class="form-label">Schedule &amp; Space Requirements *</label>
            <textarea name="message" class="form-textarea" required placeholder="Mention shift timing, green rooms, generator/parking access, or set construction needs..."></textarea>
          </div>
          <div id="vv-enq-calendar-box"></div>
          <div style="display:flex; justify-content:flex-end; gap:8px;">
            <button type="button" onclick="closeArtistModal()" class="btn btn-outline-dark btn-sm">Cancel</button>
            <button type="submit" class="btn btn-primary">Send Venue Request →</button>
          </div>
        </form>`;
      document.getElementById('artist-modal').classList.add('open');
      let vvCalInstance = null;
      if (window.EWAvailabilityCalendar) {
        vvCalInstance = window.EWAvailabilityCalendar.mount(document.getElementById('vv-enq-calendar-box'), {
          title: `Venue Availability Calendar — ${v.venueName}`,
          subtitle: 'Green = Available (1st click Start, 2nd click End) · Red = Booked / Blocked',
          startInput: document.querySelector('#vv-enq-form input[name="eventDate"]'),
          endInput: document.querySelector('#vv-enq-form input[name="eventEndDate"]'),
          fetchMonthAvailability: (startIso, endIso) =>
            EW.api(`/api/public/venues/${v.id}/availability?start=${startIso}&end=${endIso}`),
          onBlockedClick: (iso) => EW.toast(`${iso} is already booked/blocked for ${v.venueName}.`, 'error')
        });
      }
      document.getElementById('vv-enq-form').addEventListener('submit', async (ev) => {
        ev.preventDefault();
        const payload = Object.fromEntries(new FormData(ev.target).entries());
        payload.requirementsNote = payload.message;
        const vvRanges = vvCalInstance?.getRanges ? vvCalInstance.getRanges() : [];
        if (vvRanges.length) {
          payload.dateRanges = vvRanges;
          payload.eventDate = vvRanges.map(r => r.startDate).sort()[0];
          payload.eventEndDate = vvRanges.map(r => r.endDate).sort().slice(-1)[0];
        }
        try {
          if (!ensureApproved()) return;
          await cApi(`/api/dashboard/vendor-coordination/venues/${v.id}/enquiries`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
          });
          closeArtistModal();
          EW.toast('Venue request sent! Reflected in the Venue Vendor Dashboard.');
          await renderVendorCoordination();
        } catch (err) { EW.toast(err.message, 'error'); }
      });
    };

    const bindVenueEnq = () => {
      document.querySelectorAll('.vnu-media-open').forEach(el => el.addEventListener('click', () => {
        const v = latestVenues.find(x => Number(x.id) === Number(el.dataset.vid));
        if (!v) return;
        const photos = Array.isArray(v.photos) && v.photos.length ? v.photos : (v.coverImageUrl ? [v.coverImageUrl] : []);
        const videos = Array.isArray(v.videos) ? v.videos : [];
        openHostedEventMediaModal({
          title: v.venueName,
          subtitle: `${v.venueType || 'Venue'} · 📍 ${v.city || 'India'} · Partner: ${v.vendorCompanyName || ''}`,
          photos,
          videos
        });
      }));
      document.querySelectorAll('.vnu-about-btn').forEach(b => b.addEventListener('click', () => {
        const v = latestVenues.find(x => Number(x.id) === Number(b.dataset.vid));
        if (!v) return;
        openAboutVendorItemModal({
          item: v,
          itemKind: 'VENUE',
          companyName: v.vendorCompanyName || v.venueName,
          vendorUid: v.vendorUserId,
          onCompanyDetails: v.vendorUserId ? () => openExplorePartnerModal(Number(v.vendorUserId), 'VENUE_VENDOR', v.vendorCompanyName || v.venueName, renderVendorCoordination) : null,
          onRequestItem: () => openVenueRequestModal(v)
        });
      }));
      document.querySelectorAll('.vnu-explore-btn').forEach(b => b.addEventListener('click', () => {
        openExplorePartnerModal(Number(b.dataset.uid), 'VENUE_VENDOR', b.dataset.name, renderVendorCoordination);
      }));
      document.querySelectorAll('.vnu-enq-btn').forEach(b => b.addEventListener('click', () => {
        const v = latestVenues.find(x => Number(x.id) === Number(b.dataset.id)) || { id: b.dataset.id, venueName: b.dataset.name, city: b.dataset.city };
        openVenueRequestModal(v);
      }));
    };
    bindVenueEnq();

    const launchVendorRazorpayPayment = launchRazorpayCheckout;

    const openQuotationConfirmPayModal = ({ isVenue = false, q }) => {
      if (!q) return;
      const grandTotal = Number(q.grandTotal ?? q.totalAmount ?? 0);
      const alreadyPaid = Number(q.paidAmount || 0);
      const balance = Math.max(0, grandTotal - alreadyPaid);
      const advRequested = Number(q.advanceAmount ?? q.advanceRequired ?? 0);
      const defaultPay = alreadyPaid > 0
        ? balance
        : (advRequested > 0 ? Math.min(balance, advRequested) : Math.round(balance * 0.5));
      const partyName = isVenue ? (q.venueName || 'Venue') : `${q.vendorName || 'Vendor'} — ${q.serviceName || ''}`;

      document.getElementById('am-title').textContent = `Confirm & Pay Advance — ${q.quotationCode}`;
      document.getElementById('am-body').innerHTML = `
        <form id="vc-quote-pay-form" style="display:grid; gap:12px;">
          <div style="padding:12px; border:1px solid var(--border-light); border-radius:12px; background:#faf8f5; font-size:0.86rem;">
            <div><strong>${esc(partyName)}</strong></div>
            <div style="margin-top:4px; color:var(--text-muted);">
              Grand Total: <strong>${money(grandTotal)}</strong> ·
              Requested Advance: <strong>${money(advRequested)}</strong> ·
              Already Paid: <strong>${money(alreadyPaid)}</strong> ·
              Remaining Balance: <strong style="color:var(--crimson);">${money(balance)}</strong>
            </div>
            ${q.notes ? `<div style="margin-top:4px; font-size:0.8rem; color:#475569;">Vendor Note: ${esc(q.notes)}</div>` : ''}
          </div>
          <div style="display:flex; gap:8px; flex-wrap:wrap;">
            ${advRequested > 0 && advRequested <= balance ? `<button type="button" class="btn btn-outline-dark btn-sm vcqp-preset" data-val="${advRequested}">Requested Advance (${money(advRequested)})</button>` : ''}
            <button type="button" class="btn btn-outline-dark btn-sm vcqp-preset" data-val="${Math.round(balance * 0.5)}">50% Advance (${money(Math.round(balance * 0.5))})</button>
            <button type="button" class="btn btn-outline-dark btn-sm vcqp-preset" data-val="${balance}">Full Balance (${money(balance)})</button>
            <button type="button" class="btn btn-outline-dark btn-sm vcqp-preset" data-val="0">Confirm Only (Pay ₹0 Now)</button>
          </div>
          <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
            <div>
              <label class="form-label">Payment Amount Now (₹) *</label>
              <input type="number" id="vcqp-amount" class="form-control" min="0" max="${balance}" step="0.01" required value="${defaultPay}">
            </div>
            <div>
              <label class="form-label">Payment Method</label>
              <select id="vcqp-method" class="form-select">
                <option value="RAZORPAY">Razorpay (UPI / Card / NetBanking / Wallet)</option>
                <option value="UPI">Manual UPI / Instant Transfer Record</option>
                <option value="NETBANKING">NEFT / RTGS / NetBanking</option>
                <option value="BANK_TRANSFER">Corporate Bank Transfer</option>
              </select>
            </div>
          </div>
          <div id="vcqp-rzp-hint" style="font-size:0.78rem; color:#0f766e; background:#f0fdfa; border:1px solid #99f6e4; border-radius:9px; padding:8px 10px;">
            Razorpay Checkout opens securely to process UPI, Cards, NetBanking, or Wallets and verifies payment before confirming.
          </div>
          <div>
            <label class="form-label">Confirmation / Payment Note (visible on Vendor Dashboard)</label>
            <input type="text" id="vcqp-note" class="form-control" value="Confirmed & advance payment initiated by Casting Studio">
          </div>
          <div style="display:flex; justify-content:space-between; gap:8px; flex-wrap:wrap; margin-top:4px;">
            <button type="button" id="vcqp-hold-btn" class="btn btn-outline-dark btn-sm">Place on Hold Instead</button>
            <div style="display:flex; gap:8px;">
              <button type="button" class="btn btn-outline-dark btn-sm" onclick="closeArtistModal()">Cancel</button>
              <button type="submit" id="vcqp-submit-btn" class="btn btn-primary btn-sm">Pay via Razorpay &amp; Confirm</button>
            </div>
          </div>
        </form>
      `;
      document.getElementById('artist-modal').classList.add('open');

      const amtInput = document.getElementById('vcqp-amount');
      const methodSelect = document.getElementById('vcqp-method');
      const submitBtn = document.getElementById('vcqp-submit-btn');
      const rzpHint = document.getElementById('vcqp-rzp-hint');

      const syncPayButtonLabel = () => {
        const payAmt = Number(amtInput?.value || 0);
        const method = methodSelect?.value || 'RAZORPAY';
        if (rzpHint) {
          rzpHint.style.display = (method === 'RAZORPAY' && payAmt > 0) ? 'block' : 'none';
        }
        if (!submitBtn) return;
        if (payAmt <= 0) {
          submitBtn.textContent = 'Confirm Booking (Pay ₹0 Now)';
        } else if (method === 'RAZORPAY') {
          submitBtn.textContent = `Pay ${money(payAmt)} via Razorpay →`;
        } else {
          submitBtn.textContent = `Confirm & Record ${money(payAmt)}`;
        }
      };
      syncPayButtonLabel();
      amtInput?.addEventListener('input', syncPayButtonLabel);
      methodSelect?.addEventListener('change', syncPayButtonLabel);

      document.querySelectorAll('.vcqp-preset').forEach((pBtn) => pBtn.addEventListener('click', () => {
        amtInput.value = pBtn.dataset.val;
        syncPayButtonLabel();
      }));

      const endpoint = isVenue
        ? `/api/dashboard/vendor-coordination/venues/quotations/${q.id}/respond`
        : `/api/dashboard/vendor-coordination/quotations/${q.id}/respond`;

      const commitQuotationConfirm = async ({ payAmt, method, note, razorpayPaymentId = '', razorpayOrderId = '' }) => {
        const fullNote = [note, razorpayPaymentId ? `Razorpay Ref: ${razorpayPaymentId}` : ''].filter(Boolean).join(' · ');
        await cApi(endpoint, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            action: 'CONFIRM_AND_PAY',
            advancePaidAmount: payAmt,
            paymentMethod: method,
            razorpayPaymentId,
            razorpayOrderId,
            note: fullNote
          })
        });
        closeArtistModal();
        EW.toast(payAmt > 0
          ? `Booking confirmed & ${money(payAmt)} payment recorded${razorpayPaymentId ? ` (${razorpayPaymentId})` : ''}!`
          : 'Booking confirmed!');
        await renderVendorCoordination();
      };

      document.getElementById('vcqp-hold-btn')?.addEventListener('click', async () => {
        const note = document.getElementById('vcqp-note').value.trim() || 'Placed on Hold by Casting Studio';
        await cApi(endpoint, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ action: 'HOLD', note })
        });
        closeArtistModal();
        EW.toast('Quotation placed on HOLD — synced to Vendor Dashboard.');
        await renderVendorCoordination();
      });

      document.getElementById('vc-quote-pay-form')?.addEventListener('submit', async (ev) => {
        ev.preventDefault();
        const payAmt = Number(amtInput?.value || 0);
        const method = methodSelect?.value || 'RAZORPAY';
        const note = document.getElementById('vcqp-note').value.trim();
        if (payAmt > 0 && method === 'RAZORPAY') {
          launchVendorRazorpayPayment({
            amountInr: payAmt,
            description: `${q.quotationCode} — ${partyName}`.slice(0, 200),
            receipt: q.quotationCode || `VQ-${q.id}`,
            metadata: {
              moduleType: isVenue ? 'VENUE_QUOTATION_PAYMENT' : 'VENDOR_QUOTATION_PAYMENT',
              referenceId: String(q.id),
              quotationId: String(q.id),
              quotationCode: String(q.quotationCode || '')
            },
            buttonEl: submitBtn,
            onVerified: async (verifyRes) => {
              await commitQuotationConfirm({
                payAmt,
                method: 'RAZORPAY',
                note,
                razorpayPaymentId: verifyRes?.paymentId || '',
                razorpayOrderId: verifyRes?.orderId || ''
              });
            }
          });
          return;
        }
        try {
          await commitQuotationConfirm({ payAmt, method, note });
        } catch (err) {
          EW.toast(err.message, 'error');
        }
      });
    };

    document.querySelectorAll('.vv-q-pay-open').forEach(b => b.addEventListener('click', () => {
      const q = venueQuotations.find(x => Number(x.id) === Number(b.dataset.id));
      openQuotationConfirmPayModal({ isVenue: true, q });
    }));

    document.querySelectorAll('.vv-q-resp').forEach(b => b.addEventListener('click', async () => {
      const act = b.dataset.act;
      const note = act === 'HOLD'
        ? prompt('Add a note for placing this venue quotation on Hold (shared with vendor):', 'Holding dates while finalizing schedule')
        : (act === 'ACCEPT' ? 'Accepted by Casting Studio' : 'Declined by Casting Studio');
      if (act === 'HOLD' && note === null) return;
      await cApi(`/api/dashboard/vendor-coordination/venues/quotations/${b.dataset.id}/respond`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ action: act, note })
      });
      EW.toast(act === 'HOLD' ? 'Venue quotation placed on HOLD!' : `Venue quotation ${act === 'ACCEPT' ? 'accepted' : 'declined'}!`);
      await renderVendorCoordination();
    }));

    document.querySelectorAll('.vv-bk-confirm').forEach(b => b.addEventListener('click', async () => {
      await cApi(`/api/dashboard/vendor-coordination/venues/bookings/${b.dataset.id}/confirm`, { method: 'POST' });
      EW.toast('Venue booking confirmed!');
      await renderVendorCoordination();
    }));

    const openServiceRequestModal = ({ vendor = null, presetService = null } = {}) => {
      const targetVendor = vendor || vendors.find(x => Number(x.vendorId) === Number(presetService?.vendorId));
      const vSvcs = Array.isArray(targetVendor?.services) && targetVendor.services.length
        ? targetVendor.services
        : (presetService ? [presetService] : []);
      const activeSvcId = presetService ? (presetService.serviceId || presetService.id) : (vSvcs[0]?.id || '');
      const hasSvcs = vSvcs.length > 0;
      document.getElementById('am-title').textContent = presetService
        ? `Request Service — ${presetService.serviceName}`
        : `Select Service & Request — ${targetVendor?.businessName || 'Vendor'}`;
      document.getElementById('am-body').innerHTML = `
        <form id="vc-enq-form" style="display:grid; gap:12px;">
          <div>
            <label class="form-label">Movie Project *</label>
            <select name="projectId" class="form-select">${optionsHtml(false)}</select>
          </div>
          ${hasSvcs ? `
            <div>
              <label class="form-label">Select Published Service Package *</label>
              <select name="serviceItemId" class="form-select" required>
                ${vSvcs.map(s => {
                  const sid = s.serviceId || s.id;
                  return `<option value="${sid}" ${String(sid) === String(activeSvcId) ? 'selected' : ''}>${esc(s.serviceName)} (${money(s.price || 0)}/${esc(s.pricingUnit || 'PER_DAY')})</option>`;
                }).join('')}
              </select>
            </div>` : ''}
          <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
            <div><label class="form-label">Shoot Start Date *</label><input type="date" name="eventDate" class="form-control" required value="${new Date(Date.now() + 7 * 86400000).toISOString().slice(0, 10)}"></div>
            <div><label class="form-label">End Date</label><input type="date" name="endDate" class="form-control"></div>
          </div>
          <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
            <div><label class="form-label">Meeting / Briefing Date &amp; Time</label><input type="datetime-local" name="meetingScheduledAt" class="form-control"></div>
            <div><label class="form-label">Meeting Link / Base Location</label><input type="text" name="meetingLinkOrPlace" class="form-control" placeholder="Zoom/Meet link or shoot location"></div>
          </div>
          <div>
            <label class="form-label">Estimated Budget (₹)</label>
            <input type="number" name="expectedBudget" class="form-control" min="0" value="${Number(presetService?.price || targetVendor?.startingPrice || 50000)}">
          </div>
          <div>
            <label class="form-label">Detailed Gear / Crew Requirements *</label>
            <textarea name="requirements" class="form-textarea" required placeholder="Specify camera/lighting gear, crew size, transport vehicles, or setup shift..."></textarea>
          </div>
          <div id="vc-enq-calendar-box"></div>
          <div style="display:flex; justify-content:flex-end; gap:8px;">
            <button type="button" onclick="closeArtistModal()" class="btn btn-outline-dark btn-sm">Cancel</button>
            <button type="submit" class="btn btn-primary">Send Request to Vendor →</button>
          </div>
        </form>`;
      document.getElementById('artist-modal').classList.add('open');
      const calVid = targetVendor?.vendorId || presetService?.vendorId;
      let vcCalInstance = null;
      if (calVid && window.EWAvailabilityCalendar) {
        vcCalInstance = window.EWAvailabilityCalendar.mount(document.getElementById('vc-enq-calendar-box'), {
          title: `Vendor Availability Calendar — ${targetVendor?.businessName || 'Vendor'}`,
          subtitle: 'Green = Available (1st click Start, 2nd click End) · Red = Booked / Blocked',
          startInput: document.querySelector('#vc-enq-form input[name="eventDate"]'),
          endInput: document.querySelector('#vc-enq-form input[name="endDate"]'),
          fetchMonthAvailability: (startIso, endIso) =>
            cApi(`/api/dashboard/vendor-coordination/vendors/${calVid}/availability?start=${startIso}&end=${endIso}`),
          onBlockedClick: (iso) => EW.toast(`${iso} is already booked/blocked for this vendor.`, 'error')
        });
      }
      document.getElementById('vc-enq-form').addEventListener('submit', async (ev) => {
        ev.preventDefault();
        if (!ensureApproved()) return;
        const payload = Object.fromEntries(new FormData(ev.target).entries());
        if (hasSvcs) payload.requireServiceSelection = true;
        const vcRanges = vcCalInstance?.getRanges ? vcCalInstance.getRanges() : [];
        if (vcRanges.length) {
          payload.dateRanges = vcRanges;
          payload.eventDate = vcRanges.map(r => r.startDate).sort()[0];
          payload.endDate = vcRanges.map(r => r.endDate).sort().slice(-1)[0];
        }
        const vid = targetVendor?.vendorId || presetService?.vendorId;
        try {
          await cApi(`/api/dashboard/vendor-coordination/enquiries/${vid}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
          });
          closeArtistModal();
          EW.toast('Vendor service request sent! Reflected in Vendor Dashboard.');
          await renderVendorCoordination();
        } catch (err) { EW.toast(err.message, 'error'); }
      });
    };

    const bindVendorEnq = () => {
      document.querySelectorAll('.vc-svc-media-open').forEach(el => el.addEventListener('click', () => {
        const s = latestServices.find(x => Number(x.serviceId || x.id) === Number(el.dataset.sid));
        if (!s) return;
        const photos = Array.isArray(s.photos) && s.photos.length ? s.photos : (s.imageUrl ? [s.imageUrl] : []);
        const videos = Array.isArray(s.videos) ? s.videos : [];
        openHostedEventMediaModal({
          title: s.serviceName,
          subtitle: `${s.vendorCategory || 'Service'} · Provided by ${s.businessName || ''}`,
          photos,
          videos
        });
      }));
      document.querySelectorAll('.vc-svc-about-btn').forEach(b => b.addEventListener('click', () => {
        const s = latestServices.find(x => Number(x.serviceId || x.id) === Number(b.dataset.sid));
        if (!s) return;
        openAboutVendorItemModal({
          item: s,
          itemKind: 'SERVICE',
          companyName: s.businessName,
          vendorUid: s.vendorId,
          onCompanyDetails: () => openExplorePartnerModal(Number(s.vendorId), 'SERVICE_VENDOR', s.businessName, renderVendorCoordination),
          onRequestItem: () => openServiceRequestModal({ presetService: s })
        });
      }));
      document.querySelectorAll('.vc-svc-req-btn').forEach(b => b.addEventListener('click', () => {
        const s = latestServices.find(x => Number(x.serviceId || x.id) === Number(b.dataset.sid));
        if (s) openServiceRequestModal({ presetService: s });
      }));
      document.querySelectorAll('.vnd-explore-btn').forEach(b => b.addEventListener('click', () => {
        openExplorePartnerModal(Number(b.dataset.uid), 'SERVICE_VENDOR', b.dataset.name, renderVendorCoordination);
      }));
      document.querySelectorAll('.vnd-enq-btn').forEach(b => b.addEventListener('click', () => {
        const v = latestVendors.find(x => Number(x.vendorId) === Number(b.dataset.id))
          || vendors.find(x => Number(x.vendorId) === Number(b.dataset.id))
          || { vendorId: b.dataset.id, businessName: b.dataset.name, vendorCategory: b.dataset.cat, services: [] };
        openServiceRequestModal({ vendor: v });
      }));
    };
    bindVendorEnq();

    const applyVendorDirectoryFilter = async () => {
      vcCoordState.dirFilter = document.getElementById('vc-dir-filter')?.value || 'ALL';
      vcCoordState.companyUserId = document.getElementById('vc-company-filter')?.value || '';
      vcCoordState.category = document.getElementById('vc-cat')?.value || '';
      vcCoordState.city = document.getElementById('vc-city')?.value.trim() || '';
      vcCoordState.maxPrice = document.getElementById('vc-max-price')?.value || '';
      vcCoordState.q = document.getElementById('vc-q')?.value.trim() || '';

      document.querySelectorAll('.vc-dir-tab').forEach(x => {
        x.className = `btn btn-sm ${x.dataset.dir === vcCoordState.dirFilter ? 'btn-dark' : 'btn-outline-dark'} vc-dir-tab`;
      });

      const isVenueCat = vcCoordState.category.startsWith('VENUE:');
      const isSvcCat = vcCoordState.category.startsWith('SVC:');
      const rawCat = isVenueCat ? vcCoordState.category.slice(6) : (isSvcCat ? vcCoordState.category.slice(4) : vcCoordState.category);

      const vQs = new URLSearchParams();
      if (!isVenueCat && rawCat) vQs.set('category', rawCat);
      if (vcCoordState.city) vQs.set('city', vcCoordState.city);
      if (vcCoordState.maxPrice) vQs.set('maxPrice', vcCoordState.maxPrice);
      if (vcCoordState.q) vQs.set('q', vcCoordState.q);

      const sQs = new URLSearchParams(vQs);
      if (vcCoordState.companyUserId) sQs.set('companyUserId', vcCoordState.companyUserId);

      const venQs = new URLSearchParams();
      if (!isSvcCat && rawCat) venQs.set('venueType', rawCat);
      if (vcCoordState.city) venQs.set('city', vcCoordState.city);
      if (vcCoordState.maxPrice) venQs.set('maxBudget', vcCoordState.maxPrice);
      if (vcCoordState.q) venQs.set('query', vcCoordState.q);

      const [vRows, sRows, venRows] = await Promise.all([
        isVenueCat ? Promise.resolve([]) : cApi(`/api/dashboard/vendor-coordination/vendors?${vQs.toString()}`),
        isVenueCat ? Promise.resolve([]) : cApi(`/api/dashboard/vendor-coordination/services?${sQs.toString()}`).catch(() => []),
        isSvcCat ? Promise.resolve([]) : cApi(`/api/dashboard/vendor-coordination/venues?${venQs.toString()}`).catch(() => [])
      ]);

      latestVendors = filterVendorList(vRows);
      latestServices = filterServiceList(sRows);
      latestVenues = filterVenueList(venRows);

      const compSec = document.getElementById('vc-companies-section');
      const venSec = document.getElementById('vc-venues-section');
      const svcSec = document.getElementById('vc-services-section');
      if (compSec) compSec.style.display = (vcCoordState.dirFilter === 'ALL' || vcCoordState.dirFilter === 'COMPANIES') ? '' : 'none';
      if (venSec) venSec.style.display = (vcCoordState.dirFilter === 'ALL' || vcCoordState.dirFilter === 'VENUES') ? '' : 'none';
      if (svcSec) svcSec.style.display = (vcCoordState.dirFilter === 'ALL' || vcCoordState.dirFilter === 'SERVICES') ? '' : 'none';

      const setTxt = (id, val) => { const el = document.getElementById(id); if (el) el.textContent = val; };
      setTxt('vc-mgr-count', latestVendors.length);
      setTxt('vv-count', latestVenues.length);
      setTxt('vc-svc-count', latestServices.length);
      setTxt('vc-tab-comp', latestVendors.length);
      setTxt('vc-tab-ven', latestVenues.length);
      setTxt('vc-tab-svc', latestServices.length);
      document.querySelectorAll('.vc-tab-comp-only').forEach(el => { el.textContent = latestVendors.length; });
      document.querySelectorAll('.vc-tab-ven-only').forEach(el => { el.textContent = latestVenues.length; });
      document.querySelectorAll('.vc-tab-svc-only').forEach(el => { el.textContent = latestServices.length; });

      document.getElementById('vc-grid').innerHTML = renderVendorCards(latestVendors);
      document.getElementById('vv-grid').innerHTML = renderVenueCards(latestVenues);
      document.getElementById('vc-svc-grid').innerHTML = renderServiceCards(latestServices);
      bindVenueEnq();
      bindVendorEnq();
    };

    document.getElementById('vc-search-btn')?.addEventListener('click', applyVendorDirectoryFilter);
    document.getElementById('vc-dir-filter')?.addEventListener('change', applyVendorDirectoryFilter);
    document.getElementById('vc-company-filter')?.addEventListener('change', applyVendorDirectoryFilter);
    document.getElementById('vc-cat')?.addEventListener('change', applyVendorDirectoryFilter);
    document.querySelectorAll('.vc-dir-tab').forEach(btn => btn.addEventListener('click', () => {
      const sel = document.getElementById('vc-dir-filter');
      if (sel) sel.value = btn.dataset.dir;
      applyVendorDirectoryFilter();
    }));
    document.getElementById('vc-reset-btn')?.addEventListener('click', () => {
      vcCoordState = { dirFilter: 'ALL', companyUserId: '', category: '', city: '', maxPrice: '', q: '' };
      renderVendorCoordination();
    });

    document.querySelectorAll('.vc-q-pay-open').forEach(b => b.addEventListener('click', () => {
      const q = quotations.find(x => Number(x.id) === Number(b.dataset.id));
      openQuotationConfirmPayModal({ isVenue: false, q });
    }));

    document.querySelectorAll('.vc-q-resp').forEach(b => b.addEventListener('click', async () => {
      const act = b.dataset.act;
      const note = act === 'HOLD'
        ? prompt('Add a note for placing this quotation on Hold (visible to vendor):', 'Placed on Hold while finalizing budget / dates')
        : (act === 'ACCEPT' ? 'Confirmed by Casting Studio' : 'Declined by Casting Studio');
      if (act === 'HOLD' && note === null) return;
      await cApi(`/api/dashboard/vendor-coordination/quotations/${b.dataset.id}/respond`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ action: act, note })
      });
      EW.toast(act === 'HOLD' ? 'Quotation placed on HOLD — reflected on Vendor Dashboard!' : `Quotation ${act === 'ACCEPT' ? 'accepted & booking confirmed' : 'declined'}`);
      await renderVendorCoordination();
    }));

    document.querySelectorAll('.vc-inv-btn').forEach(b => b.addEventListener('click', () => {
      const p = (payments || []).find(x => String(x.id) === String(b.dataset.id));
      if (!p || !window.EWInvoicePdf) return;
      window.EWInvoicePdf.download({
        invoiceNumber: p.transactionReference || `INV-VC-${p.id}`,
        title: p.title || p.vendorName || 'Casting Vendor Payment',
        billingCycle: p.paymentMethod || 'VENDOR_SETTLEMENT',
        amountPaid: Number(p.paidAmount || p.totalAmount || 0),
        totalPaid: Number(p.paidAmount || p.totalAmount || 0),
        status: p.paymentStatus || 'PAID',
        paymentReference: p.transactionReference || '',
        createdAt: p.paymentDate || p.createdAt || new Date().toISOString().slice(0, 10),
        customerName: p.vendorName || 'Vendor'
      });
    }));

    document.querySelectorAll('.vc-pay-btn').forEach(b => b.addEventListener('click', () => {
      const paymentId = b.dataset.id;
      const total = Number(b.dataset.amt || 0);
      const alreadyPaid = Number(b.dataset.paid || 0);
      const balance = Math.max(0, total - alreadyPaid);
      const adv = Number(b.dataset.adv || 0);
      const defaultPayNow = alreadyPaid === 0 && adv > 0 && adv <= balance ? adv : balance;

      document.getElementById('am-title').textContent = `Pay Advance / Balance (${money(balance)} Remaining)`;
      document.getElementById('am-body').innerHTML = `
        <form id="vc-trk-pay-form" style="display:grid; gap:12px;">
          <div style="padding:12px; border:1px solid var(--border-light); border-radius:12px; background:#faf8f5; font-size:0.86rem;">
            Total Amount: <strong>${money(total)}</strong> ·
            Already Paid: <strong>${money(alreadyPaid)}</strong> ·
            Remaining Balance: <strong style="color:var(--crimson);">${money(balance)}</strong>
          </div>
          <div style="display:flex; gap:8px; flex-wrap:wrap;">
            ${alreadyPaid === 0 && adv > 0 && adv <= balance ? `<button type="button" class="btn btn-outline-dark btn-sm vctp-preset" data-val="${adv}">Requested Advance (${money(adv)})</button>` : ''}
            <button type="button" class="btn btn-outline-dark btn-sm vctp-preset" data-val="${Math.round(balance * 0.5)}">50% Balance (${money(Math.round(balance * 0.5))})</button>
            <button type="button" class="btn btn-outline-dark btn-sm vctp-preset" data-val="${balance}">Full Balance (${money(balance)})</button>
          </div>
          <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
            <div>
              <label class="form-label">Pay Now (₹) *</label>
              <input type="number" id="vctp-amount" class="form-control" min="1" max="${balance}" step="0.01" required value="${defaultPayNow}">
            </div>
            <div>
              <label class="form-label">Payment Method</label>
              <select id="vctp-method" class="form-select">
                <option value="RAZORPAY">Razorpay (UPI / Card / NetBanking / Wallet)</option>
                <option value="UPI">Manual UPI / Instant Transfer Record</option>
                <option value="NETBANKING">NEFT / RTGS / NetBanking</option>
                <option value="BANK_TRANSFER">Corporate Bank Transfer</option>
              </select>
            </div>
          </div>
          <div style="padding:10px 12px;border:1px solid var(--border-light);border-radius:10px;background:#faf8f5;font-size:0.84rem;">
            <div style="display:flex;justify-content:space-between;"><span>Base Fee:</span><strong id="vctp-gst-base">${money(defaultPayNow)}</strong></div>
            <div style="display:flex;justify-content:space-between;"><span>GST (18% on Total ${money(total)}):</span><strong id="vctp-gst-tax">${alreadyPaid > 0 ? '₹0 (Already Paid)' : money(Number((total * 0.18).toFixed(2)))}</strong></div>
            <div style="display:flex;justify-content:space-between;border-top:1px solid var(--border-light);padding-top:4px;margin-top:4px;color:var(--crimson);"><span>Total Payable (incl. GST):</span><strong id="vctp-gst-total">${money(Number((defaultPayNow + (alreadyPaid > 0 ? 0 : total * 0.18)).toFixed(2)))}</strong></div>
          </div>
          <div style="display:flex; justify-content:flex-end; gap:8px; margin-top:4px;">
            <button type="button" class="btn btn-outline-dark btn-sm" onclick="closeArtistModal()">Cancel</button>
            <button type="submit" id="vctp-submit-btn" class="btn btn-primary btn-sm">Pay ${money(defaultPayNow)} via Razorpay →</button>
          </div>
        </form>
      `;
      document.getElementById('artist-modal').classList.add('open');

      const amtInput = document.getElementById('vctp-amount');
      const methodSelect = document.getElementById('vctp-method');
      const submitBtn = document.getElementById('vctp-submit-btn');
      const syncBtnLabel = () => {
        const payNow = Number(amtInput?.value || 0);
        const gstTax = alreadyPaid > 0 ? 0 : Number((total * 0.18).toFixed(2));
        const gstTotal = Number((payNow + gstTax).toFixed(2));
        const bEl = document.getElementById('vctp-gst-base');
        const tEl = document.getElementById('vctp-gst-tax');
        const totEl = document.getElementById('vctp-gst-total');
        if (bEl) bEl.textContent = money(payNow);
        if (tEl) tEl.textContent = alreadyPaid > 0 ? '₹0 (Already Paid)' : money(gstTax);
        if (totEl) totEl.textContent = money(gstTotal);
        const method = methodSelect?.value || 'RAZORPAY';
        if (!submitBtn) return;
        submitBtn.textContent = method === 'RAZORPAY'
          ? `Pay ${money(gstTotal)} via Razorpay →`
          : `Record ${money(payNow)} Payment`;
      };
      amtInput?.addEventListener('input', syncBtnLabel);
      methodSelect?.addEventListener('change', syncBtnLabel);
      document.querySelectorAll('.vctp-preset').forEach((pBtn) => pBtn.addEventListener('click', () => {
        amtInput.value = pBtn.dataset.val;
        syncBtnLabel();
      }));

      const commitTrackingPayment = async (payNow, method, razorpayPaymentId = '') => {
        const nextPaidTotal = Math.min(total, Math.max(0, alreadyPaid + payNow));
        const nextStatus = nextPaidTotal >= total && total > 0 ? 'PAID' : (nextPaidTotal > 0 ? 'PARTIALLY_PAID' : 'PENDING');
        await cApi(`/api/dashboard/vendor-coordination/payments/${paymentId}/pay`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            paidAmount: nextPaidTotal,
            paymentStatus: nextStatus,
            paymentMethod: method,
            razorpayPaymentId
          })
        });
        closeArtistModal();
        EW.toast(`Payment updated (${nextStatus}: ${money(nextPaidTotal)} / ${money(total)})${razorpayPaymentId ? ` · ${razorpayPaymentId}` : ''}!`);
        await renderVendorCoordination();
      };

      document.getElementById('vc-trk-pay-form')?.addEventListener('submit', async (ev) => {
        ev.preventDefault();
        const payNow = Number(amtInput?.value || 0);
        const method = methodSelect?.value || 'RAZORPAY';
        if (!(payNow > 0)) {
          EW.toast('Enter a valid payment amount greater than ₹0.', 'error');
          return;
        }
        if (method === 'RAZORPAY') {
          const gstTax = alreadyPaid > 0 ? 0 : Number((total * 0.18).toFixed(2));
          const gstTotal = Number((payNow + gstTax).toFixed(2));
          launchVendorRazorpayPayment({
            amountInr: gstTotal,
            description: `Vendor Settlement Payment #${paymentId}${gstTax > 0 ? ' (incl. 18% GST)' : ''}`.slice(0, 200),
            receipt: `PAY-${paymentId}`,
            metadata: {
              moduleType: 'VENDOR_PAYMENT_TRACKING',
              referenceId: String(paymentId),
              baseAmount: payNow,
              gstAmount: gstTax
            },
            buttonEl: submitBtn,
            onVerified: async (verifyRes) => {
              await commitTrackingPayment(payNow, 'RAZORPAY', verifyRes?.paymentId || '');
            }
          });
          return;
        }
        try {
          await commitTrackingPayment(payNow, method);
        } catch (err) {
          EW.toast(err.message, 'error');
        }
      });
    }));
  }

  // ==================== 12. PRODUCTION SCHEDULING & DAILY UPDATES ====================
  let schedProjFilter = '';
  async function renderProductionSchedule() {
    const [{ projects, optionsHtml }, schedData, availability] = await Promise.all([
      loadProjectsDropdown(schedProjFilter),
      EW.api(`/api/dashboard/production/schedule${schedProjFilter ? `?projectId=${schedProjFilter}` : ''}`),
      EW.api(`/api/dashboard/production/availability${schedProjFilter ? `?projectId=${schedProjFilter}` : ''}`)
    ]);

    const items = schedData.scheduleItems || [];
    const updates = schedData.dailyUpdates || [];

    document.getElementById('dash-view').innerHTML = `
      <div class="dash-page-head">
        <div>
          <h2>Production Scheduling, Locations &amp; Daily Updates</h2>
          <p class="dash-sub">Manage shooting calendar, locations, artist availability, crew coordination, daily progress updates, and completion tracking.</p>
        </div>
        <div style="display:flex; gap:10px; align-items:center;">
          <span class="badge badge-showcase">Overall Completion: ${schedData.overallCompletion || 0}%</span>
          <select id="sched-proj-filter" class="form-select" style="width:220px;">${optionsHtml(true)}</select>
        </div>
      </div>

      <div style="display:grid; grid-template-columns:1fr 1fr; gap:18px; margin-bottom:20px;">
        <div class="card" style="padding:18px;">
          <h3 style="margin-bottom:10px;">+ Add Shoot Schedule &amp; Location</h3>
          ${projects.length ? `
            <form id="prod-sched-form" style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
              <div style="grid-column:span 2;"><label class="form-label">Movie Project *</label><select name="projectId" class="form-select" required>${optionsHtml(false)}</select></div>
              <div><label class="form-label">Shoot Date *</label><input type="date" name="scheduleDate" class="form-control" required></div>
              <div><label class="form-label">Call / Wrap Time</label><div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;"><input name="callTime" class="form-control" value="07:00 AM"><input name="wrapTime" class="form-control" value="07:00 PM"></div></div>
              <div><label class="form-label">Scene / Sequence *</label><input name="sceneTitle" class="form-control" required placeholder="e.g. Scene 12 — Climax Chase"></div>
              <div><label class="form-label">Location Name *</label><input name="locationName" class="form-control" required placeholder="e.g. Ramoji Stage 4"></div>
              <div style="grid-column:span 2;"><label class="form-label">Crew &amp; Artist Availability Notes</label><input name="crewNotes" class="form-control" placeholder="Unit A + Stunt Crew + Lead Artists confirmed"></div>
              <div style="grid-column:span 2; display:flex; justify-content:flex-end;"><button type="submit" class="btn btn-primary btn-sm">Add Schedule Slot</button></div>
            </form>
          ` : '<p style="color:var(--text-muted);">Create a project first.</p>'}
        </div>

        <div class="card" style="padding:18px;">
          <h3 style="margin-bottom:10px;">+ Post Daily Production Update</h3>
          ${projects.length ? `
            <form id="prod-update-form" style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
              <div><label class="form-label">Movie Project *</label><select name="projectId" class="form-select" required>${optionsHtml(false)}</select></div>
              <div><label class="form-label">Update Date</label><input type="date" name="updateDate" class="form-control" value="${new Date().toISOString().slice(0, 10)}"></div>
              <div><label class="form-label">Scenes Completed</label><input name="scenesCompleted" class="form-control" placeholder="e.g. Scenes 10, 11, 12"></div>
              <div><label class="form-label">Project Completion %</label><input type="number" name="completionPercent" class="form-control" min="0" max="100" value="25"></div>
              <div><label class="form-label">Crew Attendance</label><input name="crewAttendance" class="form-control" value="100% On Set"></div>
              <div><label class="form-label">Artist Availability</label><input name="artistAvailabilityNotes" class="form-control" placeholder="All leads available"></div>
              <div style="grid-column:span 2;"><label class="form-label">Daily Summary &amp; Blockers</label><textarea name="summaryNotes" class="form-textarea" style="min-height:54px;" placeholder="Dailies logged, weather clear..."></textarea></div>
              <div style="grid-column:span 2; display:flex; justify-content:flex-end;"><button type="submit" class="btn btn-dark btn-sm">Log Daily Update</button></div>
            </form>
          ` : '<p style="color:var(--text-muted);">Create a project first.</p>'}
        </div>
      </div>

      <div class="card" style="padding:18px; margin-bottom:18px;">
        <h3 style="margin-bottom:10px;">Shooting Calendar &amp; Location Sheet (${items.length})</h3>
        ${items.length ? `
          <div style="overflow-x:auto;">
            <table class="ew-table">
              <thead><tr><th>Date &amp; Call</th><th>Movie Project</th><th>Scene &amp; Location</th><th>Crew / Availability</th><th>Completion</th><th>Status</th><th>Action</th></tr></thead>
              <tbody>
                ${items.map(s => `
                  <tr>
                    <td><strong>${esc(s.scheduleDate)}</strong><br><small>${esc(s.callTime)} – ${esc(s.wrapTime)}</small></td>
                    <td>${esc(s.projectTitle)}</td>
                    <td><strong>${esc(s.sceneTitle)}</strong><br><small>📍 ${esc(s.locationName)}</small></td>
                    <td><small>${esc(s.crewNotes || s.artistAvailabilitySummary || '—')}</small></td>
                    <td class="mono">${s.completionPercentage}%</td>
                    <td><span class="badge ${EW_OPS.opBadge(s.status)}">${esc(s.status)}</span></td>
                    <td>
                      ${s.status !== 'COMPLETED' ? `<button type="button" class="btn btn-primary btn-sm sched-complete-btn" data-id="${s.id}">Complete</button>` : '✓'}
                    </td>
                  </tr>`).join('')}
              </tbody>
            </table>
          </div>` : '<p style="color:var(--text-muted);">No shooting schedule items yet.</p>'}
      </div>

      <div style="display:grid; grid-template-columns:1fr 1fr; gap:18px;">
        <div class="card" style="padding:18px;">
          <h3 style="margin-bottom:10px;">Daily Production Updates (${updates.length})</h3>
          ${updates.map(u => `<div style="padding:10px; border-bottom:1px solid var(--border-light);"><strong>${esc(u.updateDate)} — ${esc(u.projectTitle)}</strong> (${u.completionPercent}%)<br><small>Scenes: ${esc(u.scenesCompleted)} · Crew: ${esc(u.crewAttendance)}</small><div style="font-size:0.84rem; margin-top:4px;">${esc(u.summaryNotes)}</div></div>`).join('') || '<p style="color:var(--text-muted);">No daily updates logged yet.</p>'}
        </div>
        <div class="card" style="padding:18px;">
          <h3 style="margin-bottom:10px;">Cast / Artist Availability (${availability.length})</h3>
          ${availability.map(a => `<div style="padding:8px 0; border-bottom:1px solid var(--border-light); display:flex; justify-content:space-between;"><span><strong>${esc(a.artistName)}</strong> (${esc(a.roleName)})</span><span class="badge ${EW_OPS.opBadge(a.applicationStatus)}">${esc(a.applicationStatus)}</span></div>`).join('') || '<p style="color:var(--text-muted);">Selected &amp; shortlisted cast availability appears here.</p>'}
        </div>
      </div>`;

    document.getElementById('sched-proj-filter')?.addEventListener('change', (e) => {
      schedProjFilter = e.target.value;
      renderProductionSchedule();
    });

    document.getElementById('prod-sched-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const payload = Object.fromEntries(new FormData(ev.target).entries());
      payload.projectId = Number(payload.projectId);
      await EW.api('/api/dashboard/production/schedule', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      });
      EW.toast('Schedule slot added!');
      await renderProductionSchedule();
    });

    document.getElementById('prod-update-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const payload = Object.fromEntries(new FormData(ev.target).entries());
      payload.projectId = Number(payload.projectId);
      payload.completionPercent = Number(payload.completionPercent || 0);
      await EW.api('/api/dashboard/production/updates', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      });
      EW.toast('Daily production update logged!');
      await renderProductionSchedule();
    });

    document.querySelectorAll('.sched-complete-btn').forEach(b => b.addEventListener('click', async () => {
      await EW.api(`/api/dashboard/production/schedule/${b.dataset.id}`, {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status: 'COMPLETED', completionPercentage: 100 })
      });
      EW.toast('Scene marked completed');
      await renderProductionSchedule();
    }));
  }

  // ==================== 13. PROJECT BUDGET MANAGEMENT ====================
  let budgetProjFilter = '';
  async function renderBudgetManagement() {
    const [{ projects, optionsHtml }, data] = await Promise.all([
      loadProjectsDropdown(budgetProjFilter),
      EW.api(`/api/dashboard/production/budget${budgetProjFilter ? `?projectId=${budgetProjFilter}` : ''}`)
    ]);

    document.getElementById('dash-view').innerHTML = `
      <div class="dash-page-head">
        <div>
          <h2>Project Budget Management</h2>
          <p class="dash-sub">Plan movie budget breakdowns by department, track allocated vs actual production expenses, and monitor remaining funds.</p>
        </div>
        <select id="bgt-proj-filter" class="form-select" style="width:240px;">${optionsHtml(true)}</select>
      </div>

      <div class="kpi-grid" style="grid-template-columns:repeat(4,1fr);">
        <div class="kpi-card"><div class="kpi-label">Total Estimated Budget</div><div class="kpi-val mono">${money(data.estimatedTotal)}</div></div>
        <div class="kpi-card"><div class="kpi-label">Allocated Breakdown</div><div class="kpi-val mono">${money(data.allocatedTotal)}</div></div>
        <div class="kpi-card"><div class="kpi-label">Actual Spent</div><div class="kpi-val mono" style="color:var(--crimson);">${money(data.spentTotal)}</div></div>
        <div class="kpi-card"><div class="kpi-label">Remaining Variance</div><div class="kpi-val mono" style="color:#0D7F44;">${money(data.remainingBudget)}</div></div>
      </div>

      <div class="card" style="padding:18px; margin-bottom:18px;">
        <h3 style="margin-bottom:10px;">+ Add Budget Line Item</h3>
        ${projects.length ? `
          <form id="bgt-item-form" style="display:grid; grid-template-columns:repeat(auto-fit,minmax(180px,1fr)); gap:10px;">
            <div><label class="form-label">Movie Project *</label><select name="projectId" class="form-select" required>${optionsHtml(false)}</select></div>
            <div><label class="form-label">Category</label><select name="category" class="form-select"><option>Cast</option><option>Crew</option><option>Equipment</option><option>Lighting &amp; Camera</option><option>Costume &amp; Makeup</option><option>Locations</option><option>Travel &amp; Accommodation</option><option>Post-Production</option><option>Marketing</option></select></div>
            <div><label class="form-label">Line Item *</label><input name="lineItemTitle" class="form-control" required placeholder="e.g. ARRI Alexa Mini Package"></div>
            <div><label class="form-label">Allocated (₹) *</label><input type="number" name="allocatedAmount" class="form-control" required min="0"></div>
            <div><label class="form-label">Spent (₹)</label><input type="number" name="spentAmount" class="form-control" min="0" value="0"></div>
            <div><label class="form-label">Notes</label><input name="notes" class="form-control" placeholder="Notes..."></div>
            <div style="grid-column:1/-1; display:flex; justify-content:flex-end;"><button type="submit" class="btn btn-primary btn-sm">Save Budget Item</button></div>
          </form>` : '<p style="color:var(--text-muted);">Create a project first.</p>'}
      </div>

      <div class="card" style="padding:18px;">
        <h3 style="margin-bottom:10px;">Budget Breakdown (${(data.items || []).length})</h3>
        ${(data.items || []).length ? `
          <table class="ew-table">
            <thead><tr><th>Project</th><th>Category</th><th>Line Item</th><th>Allocated</th><th>Spent</th><th>Notes</th><th>Action</th></tr></thead>
            <tbody>
              ${data.items.map(b => `
                <tr>
                  <td>${esc(b.projectTitle)}</td>
                  <td><span class="badge badge-neutral">${esc(b.category)}</span></td>
                  <td><strong>${esc(b.lineItemTitle)}</strong></td>
                  <td class="mono">${money(b.allocatedAmount)}</td>
                  <td class="mono">${money(b.spentAmount)}</td>
                  <td><small>${esc(b.notes)}</small></td>
                  <td><button type="button" class="btn btn-outline-dark btn-sm bgt-del-btn" data-id="${b.id}">Delete</button></td>
                </tr>`).join('')}
            </tbody>
          </table>` : '<p style="color:var(--text-muted);">No budget breakdown items added yet.</p>'}
      </div>`;

    document.getElementById('bgt-proj-filter')?.addEventListener('change', (e) => {
      budgetProjFilter = e.target.value;
      renderBudgetManagement();
    });
    document.getElementById('bgt-item-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const payload = Object.fromEntries(new FormData(ev.target).entries());
      payload.projectId = Number(payload.projectId);
      await EW.api('/api/dashboard/production/budget', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      });
      EW.toast('Budget line item added!');
      await renderBudgetManagement();
    });
    document.querySelectorAll('.bgt-del-btn').forEach(b => b.addEventListener('click', async () => {
      await EW.api(`/api/dashboard/production/budget/${b.dataset.id}`, { method: 'DELETE' });
      await renderBudgetManagement();
    }));
  }

  // ==================== 15. CENTRALIZED COMMUNICATION CENTER ====================
  let commRoleFilter = '';
  let activePartner = null;
  async function renderCommunicationCenter() {
    const [contacts, conversations] = await Promise.all([
      EW.api(`/api/dashboard/comms/contacts${commRoleFilter ? `?role=${commRoleFilter}` : ''}`),
      EW.api('/api/dashboard/comms/conversations')
    ]);

    document.getElementById('dash-view').innerHTML = `
      <div class="dash-page-head">
        <div>
          <h2>Centralized Communication Center</h2>
          <p class="dash-sub">Message Artists, Event Managers, Vendors, and Investors with attachment support &amp; conversation history.</p>
        </div>
        <button type="button" onclick="EW_OPS.renderMessages()" class="btn btn-outline-dark btn-sm">Open Artist Audition Invites Log</button>
      </div>

      <div style="display:grid; grid-template-columns:320px 1fr; gap:18px; align-items:start;">
        <div class="card" style="padding:16px;">
          <label class="form-label">Filter Role</label>
          <select id="cc-role-filter" class="form-select" style="margin-bottom:10px;">
            <option value="" ${commRoleFilter === '' ? 'selected' : ''}>All Stakeholders</option>
            <option value="ARTIST" ${commRoleFilter === 'ARTIST' ? 'selected' : ''}>Actors &amp; Influencers</option>
            <option value="ACTOR" ${commRoleFilter === 'ACTOR' ? 'selected' : ''}>Actors Only</option>
            <option value="INFLUENCER" ${commRoleFilter === 'INFLUENCER' ? 'selected' : ''}>Influencers Only</option>
            <option value="EVENT_MANAGEMENT" ${commRoleFilter === 'EVENT_MANAGEMENT' ? 'selected' : ''}>Event Managers</option>
            <option value="VENDOR" ${commRoleFilter === 'VENDOR' ? 'selected' : ''}>Vendors</option>
            <option value="INVESTOR" ${commRoleFilter === 'INVESTOR' ? 'selected' : ''}>Investors</option>
          </select>
          <div style="font-size:0.78rem; font-weight:800; color:var(--text-muted); margin-bottom:6px;">RECENT CONVERSATIONS (${conversations.length})</div>
          ${conversations.map(cv => `
            <div class="folder-item cc-pick" data-uid="${cv.partnerId}" data-name="${esc(cv.partnerName)} (${esc(cv.partnerRole)})">
              <div><strong>${esc(cv.partnerName)}</strong><div style="font-size:0.72rem; color:var(--text-muted);">${esc(cv.partnerRole)}</div></div>
              ${cv.unreadCount ? `<span class="badge badge-showcase">${cv.unreadCount}</span>` : ''}
            </div>`).join('')}
          <div style="font-size:0.78rem; font-weight:800; color:var(--text-muted); margin:12px 0 6px;">DIRECTORY (${contacts.length})</div>
          <div style="max-height:280px; overflow-y:auto;">
            ${contacts.map(u => `
              <div class="folder-item cc-pick" data-uid="${u.userId}" data-name="${esc(u.displayName)} (${esc(u.roleDisplay)})">
                <div><strong>${esc(u.displayName)}</strong><div style="font-size:0.72rem; color:var(--text-muted);">${esc(u.roleDisplay)} · ${esc(u.city || 'India')}</div></div>
              </div>`).join('')}
          </div>
        </div>

        <div class="card" style="padding:18px;" id="cc-thread-box">
          <p style="color:var(--text-muted);">Select an Artist, Event Manager, Vendor, or Investor on the left to start or resume a conversation.</p>
        </div>
      </div>`;

    const loadThread = async (uid, label) => {
      activePartner = { uid, label };
      const msgs = await EW.api(`/api/dashboard/comms/threads/${uid}`);
      document.getElementById('cc-thread-box').innerHTML = `
        <h3 style="margin-bottom:10px;">Conversation with ${esc(label)}</h3>
        <div style="max-height:320px; overflow-y:auto; padding:12px; background:#FAF7F2; border-radius:12px; margin-bottom:12px;">
          ${msgs.length ? msgs.map(m => `
            <div style="padding:8px 12px; background:#fff; border-radius:8px; margin-bottom:8px; border:1px solid var(--border-light);">
              <div style="display:flex; justify-content:space-between;"><strong>${esc(m.senderName || 'User')}</strong><small>${esc((m.sentAt || '').replace('T', ' ').slice(0, 16))}</small></div>
              <div style="margin-top:4px;">${esc(m.messageText)}</div>
            </div>`).join('') : '<p style="color:var(--text-muted);">No messages yet.</p>'}
        </div>
        <form id="cc-send-form" style="display:grid; gap:8px;">
          <textarea id="cc-msg-txt" class="form-textarea" style="min-height:60px;" required placeholder="Write message..."></textarea>
          <div style="display:flex; gap:8px; align-items:center; flex-wrap:wrap;">
            <input type="file" id="cc-att-file" class="form-control" style="max-width:260px;">
            <button type="submit" class="btn btn-primary btn-sm" style="margin-left:auto;">Send Message →</button>
          </div>
        </form>`;

      document.getElementById('cc-send-form').addEventListener('submit', async (ev) => {
        ev.preventDefault();
        let txt = document.getElementById('cc-msg-txt').value.trim();
        const fInput = document.getElementById('cc-att-file');
        if (fInput && fInput.files && fInput.files[0]) {
          const fd = new FormData();
          fd.append('file', fInput.files[0]);
          const up = await EW.api('/api/dashboard/comms/attachments', { method: 'POST', body: fd });
          txt += `\n[Attachment: ${up.fileName} -> ${up.url}]`;
        }
        await EW.api(`/api/dashboard/comms/threads/${uid}`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ messageText: txt })
        });
        await loadThread(uid, label);
      });
    };

    document.getElementById('cc-role-filter')?.addEventListener('change', (e) => {
      commRoleFilter = e.target.value;
      renderCommunicationCenter();
    });
    document.querySelectorAll('.cc-pick').forEach(el => el.addEventListener('click', () => loadThread(el.dataset.uid, el.dataset.name)));
    if (activePartner) {
      loadThread(activePartner.uid, activePartner.label).catch(() => {});
    }
  }

  // ==================== 17. NOTIFICATIONS CENTER ====================
  async function renderNotificationsCenter() {
    const ov = await EW.api('/api/dashboard/overview');
    const list = ov.notifications || [];
    document.getElementById('dash-view').innerHTML = `
      <div class="dash-page-head">
        <div>
          <h2>Notifications Center</h2>
          <p class="dash-sub">Real-time alerts across applications, auditions, fundraising approvals, event managers, and vendors.</p>
        </div>
        <button type="button" id="nc-read-all-btn" class="btn btn-outline-dark btn-sm">Mark All Read</button>
      </div>
      <div class="card" style="padding:18px;">
        ${list.length ? list.map(n => `
          <div style="padding:12px; border-bottom:1px solid var(--border-light); display:flex; justify-content:space-between; align-items:center; gap:10px;">
            <div>
              <strong>${esc(n.title)}</strong> ${!n.readFlag ? '<span class="badge badge-showcase">NEW</span>' : ''}
              <div style="font-size:0.86rem; color:var(--text-muted);">${esc(n.message)}</div>
            </div>
            <small>${esc((n.createdAt || '').replace('T', ' ').slice(0, 16))}</small>
          </div>`).join('') : '<p style="color:var(--text-muted);">No notifications yet.</p>'}
      </div>`;
    document.getElementById('nc-read-all-btn')?.addEventListener('click', async () => {
      await EW.api('/api/dashboard/notifications/read-all', { method: 'POST' });
      EW.toast('All notifications marked as read');
      await renderNotificationsCenter();
    });
  }

  // ==================== 19. STUDIO SETTINGS ====================
  async function renderSettingsSection() {
    const data = await EW.api('/api/dashboard/settings');
    const c = data.company || {};
    const prefs = data.preferences || {};

    document.getElementById('dash-view').innerHTML = `
      <div class="dash-page-head">
        <div>
          <h2>Studio Settings &amp; Preferences</h2>
          <p class="dash-sub">Configure Casting Studio defaults, visibility, notifications, and account preferences.</p>
        </div>
        <button type="button" onclick="openEditProfileModal()" class="btn btn-outline-dark btn-sm">✏️ Edit Studio Profile</button>
      </div>

      <div class="card" style="padding:20px; max-width:760px;">
        <form id="studio-settings-form" style="display:grid; gap:14px;">
          <label style="display:flex; align-items:center; gap:10px; font-weight:600;">
            <input type="checkbox" name="autoNotifyApplications" ${prefs.autoNotifyApplications !== false ? 'checked' : ''}>
            Automatically notify studio on new talent applications
          </label>
          <label style="display:flex; align-items:center; gap:10px; font-weight:600;">
            <input type="checkbox" name="publicStudioProfile" ${prefs.publicStudioProfile !== false ? 'checked' : ''}>
            Display verified Casting Studio profile &amp; showreels across partner dashboards
          </label>
          <div>
            <label class="form-label">Default Artist Agreement Payment Terms</label>
            <input name="defaultPaymentTerms" class="form-control" value="${esc(prefs.defaultPaymentTerms || '50% advance, 50% on wrap')}">
          </div>
          <div>
            <label class="form-label">Audition Reminder Lead Time (Hours)</label>
            <input type="number" name="auditionReminderHours" class="form-control" value="${prefs.auditionReminderHours || 24}">
          </div>
          <div style="font-size:0.84rem; color:var(--text-muted);">
            <strong>Verified Studio Email:</strong> ${esc(c.companyEmail)} · <strong>Status:</strong> ${esc(c.accountStatus)} · <strong>Pass:</strong> ${esc(c.activePassName || 'None')}
          </div>
          <div style="display:flex; justify-content:flex-end;">
            <button type="submit" class="btn btn-primary">Save Settings</button>
          </div>
        </form>
      </div>`;

    document.getElementById('studio-settings-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const f = ev.target;
      await EW.api('/api/dashboard/settings', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          autoNotifyApplications: f.elements.autoNotifyApplications.checked,
          publicStudioProfile: f.elements.publicStudioProfile.checked,
          defaultPaymentTerms: f.elements.defaultPaymentTerms.value.trim(),
          auditionReminderHours: Number(f.elements.auditionReminderHours.value || 24),
          defaultCurrency: 'INR'
        })
      });
      EW.toast('Studio settings updated!');
    });
  }

  window.EW_CASTING_MODULES = {
    configure,
    renderEventCoordination,
    renderVendorCoordination,
    renderProductionSchedule,
    renderBudgetManagement,
    renderCommunicationCenter,
    renderNotificationsCenter,
    renderSettingsSection
  };
})();
