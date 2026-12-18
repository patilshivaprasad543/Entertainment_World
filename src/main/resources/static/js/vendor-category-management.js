(() => {
    const ALL_META = {
        VENUE: { icon: '🏛️', label: 'Auditoriums, Arenas & Event Venues', theme: '', unitLabel: 'Venues' },
        STUDIO: { icon: '🎬', label: 'Film Studios & Shooting Locations', theme: 'theme-blue', unitLabel: 'Studios' },
        PHOTOGRAPHY: { icon: '📷', label: 'Camera, Drone & Cinematography', theme: 'theme-pink', unitLabel: 'Packages' },
        MAKEUP: { icon: '💄', label: 'Makeup, SFX & Wardrobe', theme: 'theme-pink', unitLabel: 'Packages' },
        CATERING: { icon: '🍽️', label: 'Craft Services & Crew Catering', theme: 'theme-amber', unitLabel: 'Menus' },
        DECORATION: { icon: '🎭', label: 'Art Direction, Set & Stage Design', theme: '', unitLabel: 'Setups' },
        SOUND_LIGHTING: { icon: '🔊', label: 'Sound, Lighting & LED / AV', theme: 'theme-blue', unitLabel: 'Rigs' },
        FURNITURE_RENTAL: { icon: '🔧', label: 'Rigging, Tent & Equipment Rental', theme: 'theme-amber', unitLabel: 'Items' },
        TRANSPORTATION: { icon: '🚐', label: 'Vanity Vans & Crew Transport', theme: 'theme-emerald', unitLabel: 'Vehicles' },
        EVENT_PRODUCTION: { icon: '🏗️', label: 'Event Production & Security', theme: '', unitLabel: 'Packages' },
        PRINTING_INVITATIONS: { icon: '🖨️', label: 'Print, Branding & Event Passes', theme: 'theme-blue', unitLabel: 'Items' }
    };

    const CAT_SPEC_FIELDS = {
        VENUE_HALL: [
            { key: 'location', label: 'Location / Street Address', placeholder: 'e.g. Film City Road, Goregaon East' },
            { key: 'hallSizeSqft', label: 'Hall Size (sq. ft.)', type: 'number', placeholder: 'e.g. 5500' },
            { key: 'seatingCapacity', label: 'Seating Capacity', type: 'number', placeholder: 'e.g. 400' },
            { key: 'parkingSlots', label: 'Parking Slots', type: 'number', placeholder: 'e.g. 60' }
        ],
        CAMERA_GEAR: [
            { key: 'brandModel', label: 'Brand / Model', placeholder: 'e.g. ARRI Alexa Mini LF / RED V-Raptor' },
            { key: 'lensMount', label: 'Lens Mount', placeholder: 'e.g. PL Mount / LPL / EF / Sony E' },
            { key: 'accessories', label: 'Accessories Included', placeholder: 'e.g. Matte box, follow focus, 4x V-Lock batteries' },
            { key: 'securityDeposit', label: 'Security Deposit (₹)', type: 'number', placeholder: 'e.g. 25000' }
        ],
        SOUND_LIGHTING_AV: [
            { key: 'powerWatts', label: 'Rig Power (Watts / kVA)', placeholder: 'e.g. 12,000W Line Array / 125 kVA' },
            { key: 'avEquipment', label: 'LED Screen / Lighting Spec', placeholder: 'e.g. P3 12x8 LED Wall + 12 Moving Heads' },
            { key: 'channels', label: 'Mixer Channels / Microphones', placeholder: 'e.g. 32-Ch Digital Console + 6 Lapel Mics' },
            { key: 'operatorIncluded', label: 'Technician / Operator Included', placeholder: 'e.g. Yes (2 Sound & 1 Light Engineer)' }
        ],
        CATERING_CRAFT: [
            { key: 'cuisine', label: 'Cuisine', placeholder: 'e.g. South Indian, North Indian, Continental' },
            { key: 'pax', label: 'Pax (Min–Max Count)', placeholder: 'e.g. 50 – 500 Pax' },
            { key: 'pricePerPlate', label: 'Price Per Plate (₹)', type: 'number', placeholder: 'e.g. 450' },
            { key: 'dietOptions', label: 'Veg / Non-Veg / Live Counters', placeholder: 'e.g. Pure Veg + Non-Veg Craft Counter' }
        ],
        VANITY_TRANSPORT: [
            { key: 'vehicleType', label: 'Vehicle / Vanity Van Model', placeholder: 'e.g. 2-Door Luxury AC Vanity Van / Urbania' },
            { key: 'seatingOrRooms', label: 'Vanity Rooms / Seating', placeholder: 'e.g. 2 Private AC Suites + Washroom' },
            { key: 'chauffeurPermits', label: 'Chauffeur & Permits Included', placeholder: 'e.g. National Permit + Uniformed Driver' },
            { key: 'overtimeRate', label: 'Extra Hour / Km Rate (₹)', placeholder: 'e.g. ₹650/hr after 12h' }
        ],
        MAKEUP_STYLING: [
            { key: 'makeupStyle', label: 'Styling Specialty (Film HD / SFX / Wardrobe)', placeholder: 'e.g. Film HD, Prosthetic SFX, Period Styling' },
            { key: 'artistsCount', label: 'Artists & Hair Assistants', type: 'number', placeholder: 'e.g. 4' },
            { key: 'kitBrands', label: 'Pro Kit Brands', placeholder: 'e.g. MAC, Kryolan, Temptu Airbrush' },
            { key: 'touchupShifts', label: 'Shift / Touch-up Policy', placeholder: 'e.g. Full 12-hr On-Set Continuity Support' }
        ],
        STAGE_DECOR: [
            { key: 'decorTheme', label: 'Set / Floral Theme Style', placeholder: 'e.g. Period Palace / Modern Acoustic Stage' },
            { key: 'stageDimensions', label: 'Stage Dimensions (ft)', placeholder: 'e.g. 40x24 ft Box Truss' },
            { key: 'propsIncluded', label: 'Props & Backdrop Inclusions', placeholder: 'e.g. Custom Signage, Floral Arch, Carpet' },
            { key: 'setupLeadTime', label: 'Setup & Strike Time (hrs)', placeholder: 'e.g. 6 hrs Setup / 3 hrs Dismantle' }
        ],
        SECURITY_LOGISTICS: [
            { key: 'crewCount', label: 'Bouncers / Marshals Count', type: 'number', placeholder: 'e.g. 15' },
            { key: 'commsGear', label: 'Walkie-Talkies / CCTV / Barricades', placeholder: 'e.g. 20 UHF Walkies + 30 Crowd Barricades' },
            { key: 'shiftDuration', label: 'Shift Duration (Hours)', type: 'number', placeholder: 'e.g. 12' },
            { key: 'coverageScope', label: 'Gate & Vanity Security Scope', placeholder: 'e.g. Celebrity Escort, Perimeter & Basecamp Watch' }
        ],
        STUDIO_SPACE: [
            { key: 'floorAreaSqft', label: 'Shooting Floor Area (sq. ft.)', type: 'number', placeholder: 'e.g. 3200' },
            { key: 'cycWall', label: 'Cyclorama / Chroma Wall', placeholder: 'e.g. 24ft White Cyc + Green Screen' },
            { key: 'acAndPower', label: 'AC Tonnage & Power Supply', placeholder: 'e.g. 15 Ton Silent AC + 63A 3-Phase' },
            { key: 'greenRooms', label: 'Makeup & Dressing Rooms', type: 'number', placeholder: 'e.g. 3' }
        ],
        FURNITURE_ITEMS: [
            { key: 'itemType', label: 'Furniture / Tent Type', placeholder: 'e.g. Maharaja Chairs, Banquet Tables, German Hanger' },
            { key: 'availableQty', label: 'Available Stock Quantity', type: 'number', placeholder: 'e.g. 500' },
            { key: 'materialFinish', label: 'Material & Finish', placeholder: 'e.g. Gold Chiavari / Velvet Sofa / Waterproof' },
            { key: 'transportIncluded', label: 'Delivery & Pickup Included', placeholder: 'e.g. Yes within city limits' }
        ],
        PRINTING_DESIGN: [
            { key: 'printType', label: 'Print / Branding / Pass Type', placeholder: 'e.g. Film Posters, Sponsor Banners, VIP Wristbands, Lanyards' },
            { key: 'minOrderQty', label: 'Minimum Order Quantity', type: 'number', placeholder: 'e.g. 100' },
            { key: 'paperGsm', label: 'Paper GSM / Finish', placeholder: 'e.g. 350 GSM Matte Gold Foil' },
            { key: 'turnaroundDays', label: 'Delivery Turnaround (Days)', type: 'number', placeholder: 'e.g. 4' }
        ]
    };

    const MASTER_TO_LISTING_CAT = {
        VENUE: 'VENUE_HALL',
        STUDIO: 'STUDIO_SPACE',
        PHOTOGRAPHY: 'CAMERA_GEAR',
        SOUND_LIGHTING: 'SOUND_LIGHTING_AV',
        CATERING: 'CATERING_CRAFT',
        TRANSPORTATION: 'VANITY_TRANSPORT',
        MAKEUP: 'MAKEUP_STYLING',
        DECORATION: 'STAGE_DECOR',
        EVENT_PRODUCTION: 'SECURITY_LOGISTICS',
        FURNITURE_RENTAL: 'FURNITURE_ITEMS',
        PRINTING_INVITATIONS: 'PRINTING_DESIGN'
    };

    let pendingListingPhotos = [];
    let existingListingPhotos = [];

    const state = {
        overview: null,
        categories: [],
        activeCategory: null,
        bookings: []
    };

    const $ = (id) => document.getElementById(id);

    function esc(v) {
        return String(v == null ? '' : v)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;');
    }

    function money(v) {
        const n = Number(v || 0);
        return '₹' + n.toLocaleString('en-IN', { maximumFractionDigits: 0 });
    }

    async function api(url, opts = {}) {
        const res = await fetch(url, {
            credentials: 'same-origin',
            headers: { 'Content-Type': 'application/json', ...(opts.headers || {}) },
            ...opts
        });
        const ct = res.headers.get('content-type') || '';
        const data = ct.includes('application/json') ? await res.json().catch(() => ({})) : await res.text().catch(() => '');
        if (!res.ok) {
            const msg = (data && (data.message || data.error)) || `Request failed (${res.status})`;
            throw new Error(msg);
        }
        return data;
    }

    function switchToView(viewName) {
        document.querySelectorAll('.view-section').forEach((sec) => {
            sec.hidden = sec.id !== `view-${viewName}`;
        });
        document.querySelectorAll('#vendor-sidebar .nav-item').forEach((btn) => {
            btn.classList.toggle('active', btn.dataset.view === viewName);
        });
    }

    function renderSparkline(svgId, points, strokeColor, fillColor) {
        const svg = $(svgId);
        if (!svg) return;
        const vals = (points && points.length ? points : [0, 0, 0, 0, 0, 0]).map((v) => Number(v || 0));
        const max = Math.max(...vals, 1);
        const w = 280;
        const h = 76;
        const pad = 8;
        const coords = vals.map((v, i) => {
            const x = pad + (i * (w - pad * 2)) / Math.max(1, vals.length - 1);
            const y = h - pad - ((v / max) * (h - pad * 2));
            return [x, y];
        });
        const linePath = coords.map((p, i) => `${i === 0 ? 'M' : 'L'}${p[0].toFixed(1)},${p[1].toFixed(1)}`).join(' ');
        const areaPath = `${linePath} L${coords[coords.length - 1][0].toFixed(1)},${h} L${coords[0][0].toFixed(1)},${h} Z`;
        const dots = coords.map((p) => `<circle cx="${p[0].toFixed(1)}" cy="${p[1].toFixed(1)}" r="3.2" fill="${strokeColor}" stroke="#fff" stroke-width="1.5"/>`).join('');
        svg.innerHTML = `<path d="${areaPath}" fill="${fillColor}" opacity="0.22"/><path d="${linePath}" fill="none" stroke="${strokeColor}" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"/>${dots}`;
    }

    function statusPillClass(st) {
        const s = String(st || '').toUpperCase();
        if (s === 'CONFIRMED' || s === 'COMPLETED' || s === 'ACCEPTED' || s === 'ACTIVE' || s === 'PAID') return 'confirmed';
        if (s === 'IN_PROGRESS' || s === 'QUOTATION_SENT' || s === 'PARTIALLY_PAID' || s === 'ADVANCE_PAID') return 'progress';
        if (s === 'CANCELLED' || s === 'REJECTED') return 'cancelled';
        return 'pending';
    }

    function renderSidebarCategories(categories) {
        const host = $('mc-sidebar-categories');
        if (!host) return;
        host.innerHTML = categories.map((c) => {
            const meta = ALL_META[c.categoryKey] || { icon: '🧩', label: c.displayName };
            const badge = c.active ? '' : ' <small style="opacity:0.65;">(Paused)</small>';
            return `<button type="button" class="nav-item ew-nav-item mc-dyn-cat-btn" data-cat-key="${esc(c.categoryKey)}">
                <span>${meta.icon}</span><span>${esc(c.displayName)}${badge}</span>
            </button>`;
        }).join('');

        host.querySelectorAll('.mc-dyn-cat-btn').forEach((btn) => {
            btn.addEventListener('click', () => openCategoryWorkspace(btn.dataset.catKey));
        });
    }

    function openCategoryWorkspace(categoryKey) {
        if (categoryKey === 'VENUE') {
            if (window.EWVendorDashboard?.openSection) {
                window.EWVendorDashboard.openSection('venues');
            } else {
                switchToView('venues');
            }
            return;
        }
        const cat = state.categories.find((c) => c.categoryKey === categoryKey);
        if (!cat) return;
        state.activeCategory = cat;
        const meta = ALL_META[categoryKey] || { icon: '🧩', label: cat.displayName };
        $('mc-cat-view-title').textContent = `${meta.icon} ${cat.displayName}`;
        $('mc-cat-view-sub').textContent = cat.businessSubName || 'Manage packages, pricing, specs & availability';
        $('mc-cat-subname').value = cat.businessSubName || '';
        $('mc-cat-desc').value = cat.description || '';
        const pill = $('mc-cat-status-pill');
        pill.textContent = cat.active ? 'ACTIVE' : 'PAUSED';
        pill.className = `vp-status-pill ${cat.active ? 'confirmed' : 'pending'}`;
        $('mc-listing-form-card').hidden = true;
        const defaultVendorCat = MASTER_TO_LISTING_CAT[categoryKey] || 'VENUE_HALL';
        if ($('mc-l-vendor-category')) $('mc-l-vendor-category').value = defaultVendorCat;
        renderDynamicListingSpecFields(defaultVendorCat, {});
        switchToView('category-manager');
        document.querySelectorAll('#vendor-sidebar .mc-dyn-cat-btn').forEach((b) => {
            b.classList.toggle('active', b.dataset.catKey === categoryKey);
        });
        loadCategoryListings(categoryKey);
    }

    function renderListingPhotosPreview() {
        const box = $('mc-l-photos-preview');
        if (!box) return;
        const existingHtml = existingListingPhotos.map((u, idx) => `
            <div style="position:relative;width:72px;height:56px;border-radius:8px;overflow:hidden;border:1px solid #cbd5e1;">
                <img src="${esc(u)}" alt="Listing photo" style="width:100%;height:100%;object-fit:cover;">
                <button type="button" class="mc-rm-existing-photo" data-idx="${idx}" style="position:absolute;top:2px;right:2px;border:0;border-radius:999px;background:rgba(15,23,42,0.8);color:#fff;width:18px;height:18px;cursor:pointer;font-size:11px;line-height:1;">×</button>
            </div>`).join('');
        const pendingHtml = pendingListingPhotos.map((f, idx) => `
            <div style="position:relative;width:72px;height:56px;border-radius:8px;overflow:hidden;border:2px dashed #7C3AED;">
                <img src="${URL.createObjectURL(f)}" alt="${esc(f.name)}" style="width:100%;height:100%;object-fit:cover;">
                <button type="button" class="mc-rm-pending-photo" data-idx="${idx}" style="position:absolute;top:2px;right:2px;border:0;border-radius:999px;background:rgba(124,58,237,0.9);color:#fff;width:18px;height:18px;cursor:pointer;font-size:11px;line-height:1;">×</button>
            </div>`).join('');
        box.innerHTML = existingHtml + pendingHtml;
        box.querySelectorAll('.mc-rm-existing-photo').forEach((btn) => btn.addEventListener('click', () => {
            existingListingPhotos.splice(Number(btn.dataset.idx), 1);
            renderListingPhotosPreview();
        }));
        box.querySelectorAll('.mc-rm-pending-photo').forEach((btn) => btn.addEventListener('click', () => {
            pendingListingPhotos.splice(Number(btn.dataset.idx), 1);
            renderListingPhotosPreview();
        }));
    }

    function renderDynamicListingSpecFields(vendorCategoryKey, existingSpecs = {}) {
        const container = $('category-fields-container');
        if (!container) return;
        container.innerHTML = '';
        const resolvedKey = CAT_SPEC_FIELDS[vendorCategoryKey]
            ? vendorCategoryKey
            : (MASTER_TO_LISTING_CAT[vendorCategoryKey] || 'VENUE_HALL');
        const fields = CAT_SPEC_FIELDS[resolvedKey] || [];
        if (!fields.length) return;

        const heading = document.createElement('div');
        heading.className = 'field-group full';
        heading.style.marginBottom = '2px';
        heading.innerHTML = `<strong style="font-size:0.86rem;color:#7C3AED;">${esc(resolvedKey.replace(/_/g, ' '))} Specific Details</strong>`;
        container.appendChild(heading);

        fields.forEach((f) => {
            const val = existingSpecs && existingSpecs[f.key] != null ? existingSpecs[f.key] : '';
            const grp = document.createElement('div');
            grp.className = 'field-group';
            grp.innerHTML = `
                <label for="mc-spec-${esc(f.key)}">${esc(f.label)}</label>
                <input type="${esc(f.type || 'text')}" id="mc-spec-${esc(f.key)}" class="mc-cat-spec-input" data-spec-key="${esc(f.key)}" value="${esc(val)}" placeholder="${esc(f.placeholder || '')}">
            `;
            container.appendChild(grp);
        });
    }

    function openEditListing(item) {
        if (!item) return;
        const resolvedVendorCat = item.vendorCategory && CAT_SPEC_FIELDS[item.vendorCategory]
            ? item.vendorCategory
            : (MASTER_TO_LISTING_CAT[item.categoryKey] || 'VENUE_HALL');
        let specs = item.specifications || {};
        if ((!specs || !Object.keys(specs).length) && item.specsJson) {
            try { specs = JSON.parse(item.specsJson) || {}; } catch (_) { specs = {}; }
        }
        const matchedCat = state.categories.find((c) => c.categoryKey === item.categoryKey);
        if (matchedCat) state.activeCategory = matchedCat;
        switchToView('category-manager');

        $('mc-listing-form-title').textContent = `Edit Listing — ${item.title}`;
        $('mc-listing-submit-btn').textContent = 'Update Listing';
        $('mc-listing-id').value = item.id || '';
        $('mc-l-vendor-category').value = resolvedVendorCat;
        $('mc-l-title').value = item.title || '';
        $('mc-l-subtype').value = item.subType || '';
        $('mc-l-price').value = item.price != null ? item.price : '';
        $('mc-l-unit').value = item.pricingUnit || 'PER_DAY';
        $('mc-l-cap').value = item.capacityOrQty || 1;
        $('mc-l-city').value = item.city || '';
        $('mc-l-desc').value = item.description || '';

        pendingListingPhotos = [];
        existingListingPhotos = Array.isArray(item.photos) ? [...item.photos] : (() => {
            try { return JSON.parse(item.mediaUrlsJson || '[]') || []; } catch (_) { return []; }
        })();
        renderListingPhotosPreview();
        renderDynamicListingSpecFields(resolvedVendorCat, specs);
        $('mc-listing-form-card').hidden = false;
        $('mc-listing-form-card').scrollIntoView({ behavior: 'smooth' });
    }

    async function loadCategoryListings(categoryKey) {
        const container = $('mc-listings-container');
        if (!container) return;
        container.innerHTML = '<p style="color:#6E6A85;">Loading listings...</p>';
        try {
            const items = await api(`/api/vendor/multi/listings?categoryKey=${encodeURIComponent(categoryKey)}`);
            if (!items.length) {
                container.innerHTML = '<p style="color:#6E6A85;">No listings yet in this category. Click <strong>+ Add Listing</strong> to create your first package.</p>';
                return;
            }
            container.innerHTML = `<table class="vp-table">
                <thead><tr><th>Title &amp; Specifications</th><th>Vendor Category</th><th>City</th><th>Price</th><th>Photos</th><th>Actions</th></tr></thead>
                <tbody>
                    ${items.map((it) => {
                        const specs = it.specifications || (() => { try { return JSON.parse(it.specsJson || '{}') || {}; } catch (_) { return {}; } })();
                        const specPreview = Object.entries(specs).slice(0, 3).map(([k, v]) => `${k}: ${v}`).join(' · ');
                        const photoCount = Array.isArray(it.photos) ? it.photos.length : 0;
                        return `<tr>
                        <td><strong>${esc(it.title)}</strong><br><small style="color:#6E6A85;">${esc(it.description || '')}</small>${specPreview ? `<br><small style="color:#7C3AED;">${esc(specPreview)}</small>` : ''}</td>
                        <td><span class="vp-status-pill confirmed">${esc(it.vendorCategory || it.categoryKey || 'Standard')}</span></td>
                        <td>${esc(it.city || '-')}</td>
                        <td><strong>${money(it.price)}</strong> / ${esc(it.pricingUnit || 'PER_DAY')}</td>
                        <td>📷 ${photoCount}</td>
                        <td style="display:flex;gap:6px;flex-wrap:wrap;">
                            <button type="button" class="vp-btn-outline mc-edit-listing" data-id="${it.id}" style="padding:4px 10px;font-size:0.74rem;">Edit</button>
                            <button type="button" class="vp-btn-outline mc-del-listing" data-id="${it.id}" style="padding:4px 10px;font-size:0.74rem;color:#EF4444;border-color:#FECACA;">Delete</button>
                        </td>
                    </tr>`; }).join('')}
                </tbody>
            </table>`;

            container.querySelectorAll('.mc-edit-listing').forEach((btn) => {
                btn.addEventListener('click', () => {
                    const row = items.find((x) => String(x.id) === btn.dataset.id);
                    if (row) openEditListing(row);
                });
            });
            container.querySelectorAll('.mc-del-listing').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    if (!confirm('Delete this listing?')) return;
                    await api(`/api/vendor/multi/listings/${btn.dataset.id}`, { method: 'DELETE' });
                    await loadCategoryListings(categoryKey);
                    await loadOverview();
                });
            });
        } catch (err) {
            container.innerHTML = `<p style="color:#EF4444;">${esc(err.message)}</p>`;
        }
    }

    async function loadOverview() {
        const range = $('mc-overview-range')?.value || '30d';
        try {
            const data = await api(`/api/vendor/multi/overview?range=${encodeURIComponent(range)}`);
            state.overview = data;
            state.categories = data.categories || [];

            if ($('mc-sidebar-company')) $('mc-sidebar-company').textContent = data.businessName || 'Vendor Studio';
            if ($('mc-sidebar-avatar')) $('mc-sidebar-avatar').textContent = (data.businessName || 'EW').slice(0, 2).toUpperCase();
            if ($('mc-sidebar-status')) $('mc-sidebar-status').textContent = data.verificationStatus === 'PENDING_APPROVAL' ? 'Pending' : 'Active';
            if ($('mc-sidebar-code-pill')) $('mc-sidebar-code-pill').textContent = `${data.vendorCode || 'VND'} • Multi-Category`;
            if ($('mc-vendor-code-pill')) $('mc-vendor-code-pill').textContent = data.vendorCode || 'VND1001';

            const onboardScreen = $('mc-onboarding-screen');
            const dashContent = $('mc-dashboard-content');
            if (onboardScreen && dashContent) {
                const needsSetup = state.categories.length === 0;
                onboardScreen.hidden = !needsSetup;
                dashContent.hidden = needsSetup;
            }

            renderSidebarCategories(state.categories);

            // Category Overview Cards
            const cardsHost = $('mc-overview-category-cards');
            const stats = data.categoryCards || [];
            if (cardsHost) {
                cardsHost.innerHTML = stats.map((s) => {
                    const meta = ALL_META[s.categoryKey] || { icon: '🧩', theme: '', unitLabel: 'Items' };
                    return `<div class="vp-cat-card ${meta.theme}" data-open-cat="${esc(s.categoryKey)}">
                        <div class="vp-cat-icon">${meta.icon}</div>
                        <h4>${esc(s.displayName)}</h4>
                        <div class="vp-cat-count">${s.listingCount || 0} ${meta.unitLabel} • ${s.pendingCount || 0} Pending</div>
                        <span class="vp-cat-growth">${s.active ? '● Active' : '○ Paused'}</span>
                    </div>`;
                }).join('');
                cardsHost.querySelectorAll('.vp-cat-card').forEach((card) => {
                    card.addEventListener('click', () => openCategoryWorkspace(card.dataset.openCat));
                });
            }

            // KPIs & Trend Sparklines
            if ($('mc-kpi-bookings')) $('mc-kpi-bookings').textContent = data.totalBookings ?? 0;
            if ($('mc-kpi-earnings')) $('mc-kpi-earnings').textContent = money(data.totalEarnings || 0);
            fetchCombinedBookingRequests().catch(() => {});
            const trends = data.monthlyTrends || [];
            renderSparkline('mc-chart-bookings', trends.map((t) => t.bookings), '#e11d48', '#fda4af');
            renderSparkline('mc-chart-earnings', trends.map((t) => t.earnings), '#10b981', '#6ee7b7');

            // Recent Bookings
            const rbHost = $('mc-recent-bookings-list');
            const recent = data.recentBookings || [];
            if (rbHost) {
                if (!recent.length) {
                    rbHost.innerHTML = '<p style="color:#6E6A85;font-size:0.84rem;">No bookings yet. Your active categories are ready to receive enquiries from Event Organizers.</p>';
                } else {
                    rbHost.innerHTML = `<table class="vp-table">
                        <thead><tr><th>Event / Service</th><th>Category</th><th>Status</th><th>Amount</th></tr></thead>
                        <tbody>
                            ${recent.map((b) => `<tr>
                                <td><strong>${esc(b.serviceTitle)}</strong><br><small style="color:#6E6A85;">${esc(b.customerName)} • ${esc(b.eventDate || '')}</small></td>
                                <td>${esc(b.categoryName)}</td>
                                <td><span class="vp-status-pill ${statusPillClass(b.status)}">${esc(b.status)}</span></td>
                                <td><strong>${money(b.amount)}</strong></td>
                            </tr>`).join('')}
                        </tbody>
                    </table>`;
                }
            }

            // Verification Card
            const ver = data.verificationStatus || 'APPROVED';
            if ($('mc-verification-title')) {
                $('mc-verification-title').textContent = ver === 'APPROVED' ? 'Your Profile is Verified' : `Verification: ${ver}`;
            }
            if ($('mc-verification-sub')) {
                $('mc-verification-sub').textContent = ver === 'APPROVED'
                    ? 'All active categories are visible and ready to receive bookings.'
                    : 'Your account is under Admin review.';
            }

            // Populate Category Filters
            const bkCatFilter = $('mc-bk-cat-filter');
            if (bkCatFilter) {
                const prev = bkCatFilter.value;
                bkCatFilter.innerHTML = '<option value="">All Categories</option>' +
                    state.categories.map((c) => `<option value="${esc(c.categoryKey)}">${esc(c.displayName)}</option>`).join('');
                bkCatFilter.value = prev;
            }
            const allListFilter = $('mc-all-listings-cat-filter');
            if (allListFilter) {
                const prev = allListFilter.value;
                allListFilter.innerHTML = '<option value="">All Categories</option>' +
                    state.categories.map((c) => `<option value="${esc(c.categoryKey)}">${esc(c.displayName)}</option>`).join('');
                allListFilter.value = prev;
            }
        } catch (err) {
            console.warn('Multi-category overview load skipped:', err.message);
        }
    }

    function formatLinkInline(val) {
        const s = String(val || '').trim();
        if (!s) return '';
        const url = /^www\./i.test(s) ? 'https://' + s : s;
        return /^https?:\/\//i.test(url)
            ? `<a href="${esc(url)}" target="_blank" rel="noopener noreferrer" style="color:#be123c;font-weight:600;">${esc(s)} ↗</a>`
            : esc(s);
    }

    async function loadUnifiedBookings() {
        const host = $('mc-unified-bookings-table');
        if (!host) return;
        const cat = $('mc-bk-cat-filter')?.value || '';
        const st = $('mc-bk-status-filter')?.value || '';
        const q = $('mc-bk-search')?.value || '';
        const params = new URLSearchParams();
        if (cat) params.set('categoryKey', cat);
        if (st) params.set('status', st);
        if (q) params.set('q', q);

        try {
            const [rows, studios] = await Promise.all([
                api(`/api/vendor/multi/bookings?${params.toString()}`),
                (window.EWCastingShowcase ? window.EWCastingShowcase.fetchStudios(false).catch(() => []) : Promise.resolve([]))
            ]);
            state.bookings = rows;
            if (!rows.length) {
                host.innerHTML = '<p style="color:#6E6A85;">No bookings match the selected filters.</p>';
                return;
            }
            host.innerHTML = `<table class="vp-table">
                <thead><tr><th>Code</th><th>Category</th><th>Service</th><th>Client</th><th>Dates &amp; Meeting Details</th><th>Amount</th><th>Status</th><th>Update</th></tr></thead>
                <tbody>
                    ${rows.map((r) => {
                        const emailLower = String(r.customerEmail || '').trim().toLowerCase();
                        const studio = (studios || []).find((s) =>
                            String(s.companyEmail || '').trim().toLowerCase() === emailLower
                            || String(s.companyName || '').trim().toLowerCase() === String(r.customerName || '').trim().toLowerCase());
                        return `<tr>
                        <td><strong>${esc(r.bookingCode)}</strong>${studio ? '<br><span style="font-size:11px;color:#7C3AED;font-weight:700;">Casting Studio</span>' : ''}</td>
                        <td>${esc(r.categoryName)}</td>
                        <td><strong>${esc(r.serviceTitle)}</strong></td>
                        <td>${esc(r.customerName)}<br><small style="color:#6E6A85;">${esc(r.customerEmail || '')}</small>${studio ? `<br><button type="button" class="vp-btn-outline mc-open-studio-btn" data-sid="${studio.id}" style="padding:2px 8px;font-size:0.72rem;margin-top:4px;">Explore Company →</button>` : ''}</td>
                        <td>${esc(r.eventDate || '-')}${r.endDate ? ` → ${esc(r.endDate)}` : ''}${r.projectLocation ? `<br><small>📍 ${esc(r.projectLocation)}</small>` : ''}${r.meetingScheduledAt ? `<br><small>📅 Meet: ${esc(r.meetingScheduledAt.replace('T', ' ').slice(0, 16))}</small>` : ''}${r.meetingLinkOrPlace ? `<br><small>🔗 ${formatLinkInline(r.meetingLinkOrPlace)}</small>` : ''}${r.requirements ? `<br><small style="color:#475569;">${esc(r.requirements).slice(0, 90)}</small>` : ''}</td>
                        <td><strong>${money(r.amount)}</strong>${Number(r.advancePaid || 0) > 0 ? `<br><small style="color:#059669;">Paid: ${money(r.advancePaid)}</small>` : ''}<br><span class="vp-status-pill ${statusPillClass(r.paymentStatus)}" style="font-size:0.68rem;">${esc(r.paymentStatus || 'PENDING')}</span></td>
                        <td><span class="vp-status-pill ${statusPillClass(r.status)}">${esc(r.status)}</span></td>
                        <td>
                            ${(() => {
                                const st = String(r.status || '').toUpperCase();
                                const isTerminal = ['COMPLETED', 'CANCELLED', 'REJECTED', 'DECLINED'].includes(st);
                                const quoteSent = ['QUOTATION_SENT', 'ACCEPTED', 'ON_HOLD', 'CONFIRMED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED', 'REJECTED', 'DECLINED'].includes(st);
                                const selHtml = r.source !== 'LEGACY_BOOKING' ? `<select class="vp-range-select mc-bk-status-sel" data-src="${esc(r.source)}" data-id="${r.id}" ${isTerminal ? 'disabled' : ''} style="padding:4px 8px;font-size:0.76rem;">
                                    ${['ENQUIRY','PENDING','QUOTATION_SENT','ON_HOLD','CONFIRMED','IN_PROGRESS','COMPLETED','CANCELLED'].map((opt) =>
                                        `<option value="${opt}" ${r.status === opt ? 'selected' : ''}>${opt}</option>`
                                    ).join('')}
                                </select>` : '<small>Legacy</small>';
                                const qtnHtml = r.source === 'CATEGORY_BOOKING' ? `<button type="button" class="vp-btn-outline mc-send-cat-quote" data-id="${r.id}" ${quoteSent ? 'disabled' : ''} style="padding:4px 8px;font-size:0.74rem;margin-left:4px;">${quoteSent ? 'Quote Sent' : 'Send Quote'}</button><button type="button" class="vp-btn-outline mc-cat-chat-btn" data-id="${r.id}" data-title="${esc(r.bookingCode || r.serviceTitle || 'Booking')}" style="padding:4px 8px;font-size:0.74rem;margin-left:4px;">Chat</button>` : '';
                                const remBal = Number(r.remainingBalance != null ? r.remainingBalance : Math.max(0, Number(r.amount || 0) - Number(r.advancePaid || 0)));
                                const paySt = String(r.paymentStatus || '').toUpperCase();
                                const canRaiseBal = r.source !== 'LEGACY_BOOKING' && ['CONFIRMED', 'IN_PROGRESS'].includes(st) && remBal > 0 && paySt !== 'BALANCE_REQUESTED';
                                const balHtml = canRaiseBal
                                    ? `<button type="button" class="vp-btn-primary mc-raise-bal-btn" data-src="${esc(r.source)}" data-id="${r.id}" data-rem="${remBal}" style="padding:4px 8px;font-size:0.74rem;margin-left:4px;">Raise Balance (₹${remBal})</button>`
                                    : (paySt === 'BALANCE_REQUESTED' ? '<span style="display:inline-block;margin-left:4px;font-size:0.72rem;color:#D97706;font-weight:700;">Balance Requested</span>' : '');
                                const exec = r.execution;
                                const execLabel = exec ? `Staff (${exec.staffCount}) • ${exec.checklistDone}/${exec.checklistTotal}` : 'Staff & Checklist';
                                const opsHtml = r.source !== 'LEGACY_BOOKING' && !['CANCELLED', 'REJECTED', 'DECLINED'].includes(st)
                                    ? `<button type="button" class="vp-btn-outline mc-exec-btn" data-src="${esc(r.source)}" data-id="${r.id}" data-title="${esc(r.bookingCode || r.serviceTitle || 'Booking')}" style="padding:4px 8px;font-size:0.74rem;margin-left:4px;">${esc(execLabel)}</button>`
                                      + `<button type="button" class="vp-btn-outline mc-agr-btn" data-src="${esc(r.source)}" data-id="${r.id}" data-code="${esc(r.bookingCode || '')}" style="padding:4px 8px;font-size:0.74rem;margin-left:4px;">Agreement</button>`
                                    : '';
                                return selHtml + qtnHtml + balHtml + opsHtml;
                            })()}
                        </td>
                    </tr>`; }).join('')}
                </tbody>
            </table>`;

            host.querySelectorAll('.mc-open-studio-btn').forEach((btn) => {
                btn.addEventListener('click', () => {
                    if (window.EWCastingShowcase?.openStudioProfileById) {
                        window.EWCastingShowcase.openStudioProfileById(Number(btn.dataset.sid));
                    }
                });
            });

            host.querySelectorAll('.mc-bk-status-sel').forEach((sel) => {
                sel.addEventListener('change', async () => {
                    try {
                        await api(`/api/vendor/multi/bookings/${sel.dataset.src}/${sel.dataset.id}/status`, {
                            method: 'PATCH',
                            body: JSON.stringify({ status: sel.value })
                        });
                        await loadUnifiedBookings();
                        await loadOverview();
                    } catch (err) {
                        alert(err.message);
                    }
                });
            });

            host.querySelectorAll('.mc-send-cat-quote').forEach((btn) => {
                btn.addEventListener('click', () => {
                    const row = rows.find((x) => String(x.id) === btn.dataset.id && x.source === 'CATEGORY_BOOKING');
                    if (row) openCategoryQuoteModal(row);
                });
            });

            host.querySelectorAll('.mc-cat-chat-btn').forEach((btn) => {
                btn.addEventListener('click', () => openBookingChatModal(Number(btn.dataset.id), btn.dataset.title));
            });

            host.querySelectorAll('.mc-raise-bal-btn').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    const rem = Number(btn.dataset.rem || 0);
                    if (!confirm(`Raise balance payment request of ₹${rem.toLocaleString('en-IN')} to the client?`)) return;
                    btn.disabled = true;
                    btn.textContent = 'Sending...';
                    try {
                        await api(`/api/vendor/multi/bookings/${btn.dataset.src}/${btn.dataset.id}/raise-balance`, {
                            method: 'POST',
                            body: JSON.stringify({})
                        });
                        await loadUnifiedBookings();
                        await loadOverview();
                    } catch (err) {
                        btn.disabled = false;
                        btn.textContent = `Raise Balance (₹${rem})`;
                        alert(err.message);
                    }
                });
            });

            host.querySelectorAll('.mc-exec-btn').forEach((btn) => {
                btn.addEventListener('click', () => openBookingExecutionModal(btn.dataset.src, Number(btn.dataset.id), btn.dataset.title));
            });

            host.querySelectorAll('.mc-agr-btn').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    try {
                        const ag = await api('/api/vendor/multi/agreements/generate', {
                            method: 'POST',
                            body: JSON.stringify({ bookingSource: btn.dataset.src, bookingId: Number(btn.dataset.id) })
                        });
                        alert(`Agreement ${ag.agreementCode} ready (${ag.status})! Opening Agreements & E-Sign.`);
                        switchToView('agreements');
                        await loadAgreements();
                    } catch (err) { alert(err.message); }
                });
            });
        } catch (err) {
            host.innerHTML = `<p style="color:#EF4444;">${esc(err.message)}</p>`;
        }
    }

    async function openBookingChatModal(bookingId, title) {
        const modal = $('ew-modal');
        const mTitle = $('ew-modal-title');
        const mBody = $('ew-modal-body');
        if (!modal || !mBody) return;
        if (mTitle) mTitle.textContent = `Booking Chat • ${title}`;
        mBody.innerHTML = '<p style="color:#6E6A85;">Loading messages...</p>';
        modal.hidden = false;

        async function refreshThread() {
            try {
                const msgs = await api(`/api/category-vendors/bookings/${bookingId}/messages`);
                const listHtml = (msgs || []).length
                    ? msgs.map((m) => `<div style="padding:7px 10px;border-radius:8px;background:#f8fafc;margin-bottom:6px;"><strong>${esc(m.senderName || 'User')}:</strong> ${esc(m.message || '')}</div>`).join('')
                    : '<p style="color:#6E6A85;">No messages yet. Start the conversation below.</p>';
                mBody.innerHTML = `
                    <div id="mc-bchat-list" style="max-height:240px;overflow-y:auto;margin-bottom:10px;">${listHtml}</div>
                    <form id="mc-bchat-form" style="display:flex;gap:8px;">
                        <input type="text" id="mc-bchat-input" placeholder="Type message..." required style="flex:1;padding:8px 10px;border-radius:8px;border:1px solid #d6d0c4;">
                        <button type="submit" class="vp-btn-primary">Send</button>
                    </form>
                `;
                $('mc-bchat-form')?.addEventListener('submit', async (ev) => {
                    ev.preventDefault();
                    const txt = ($('mc-bchat-input')?.value || '').trim();
                    if (!txt) return;
                    await api(`/api/category-vendors/bookings/${bookingId}/messages`, {
                        method: 'POST',
                        body: JSON.stringify({ message: txt })
                    });
                    await refreshThread();
                });
            } catch (err) {
                mBody.innerHTML = `<p style="color:#EF4444;">${esc(err.message)}</p>`;
            }
        }
        await refreshThread();
    }

    async function loadUnifiedQuotations() {
        const host = $('mc-unified-quotations-table');
        if (!host) return;
        host.innerHTML = '<p style="color:#6E6A85;">Loading quotations...</p>';
        try {
            const rows = await api('/api/vendor/multi/quotations');
            if (!rows.length) {
                host.innerHTML = '<p style="color:#6E6A85;">No quotations sent yet.</p>';
                return;
            }
            host.innerHTML = `<table class="vp-table">
                <thead><tr><th>Code</th><th>Category</th><th>Service / Venue</th><th>Client</th><th>Event Date</th><th>Amount</th><th>Advance / Paid</th><th>Status</th><th>Actions</th></tr></thead>
                <tbody>
                    ${rows.map((q) => {
                        const hasCounter = q.source === 'VENUE_QUOTATION' && q.counterOfferAmount != null && Number(q.counterOfferAmount) > 0;
                        const pdfHref = q.pdfUrl || (q.source === 'VENUE_QUOTATION' ? `/api/vendor/quotations/${q.id}/pdf` : `/api/category-vendors/quotations/${q.id}/pdf`);
                        return `<tr>
                            <td><strong>${esc(q.quotationCode)}</strong></td>
                            <td>${esc(q.categoryName)}</td>
                            <td>${esc(q.serviceName)}</td>
                            <td>${esc(q.customerName)}</td>
                            <td>${esc(q.eventDate || '-')}</td>
                            <td><strong>${money(q.amount)}</strong>${hasCounter ? `<br><small style="color:#b45309;font-weight:700;">Counter: ${money(q.counterOfferAmount)}</small>` : ''}</td>
                            <td>Adv Req: ${money(q.advanceAmount || 0)}<br><small style="color:#059669;">Paid: ${money(q.paidAmount || 0)}</small> <span class="vp-status-pill ${statusPillClass(q.paymentStatus || 'PENDING')}" style="font-size:0.66rem;">${esc(q.paymentStatus || 'PENDING')}</span></td>
                            <td><span class="vp-status-pill ${statusPillClass(q.status)}">${esc(q.status)}</span></td>
                            <td style="white-space:nowrap;">
                                <a href="${pdfHref}" target="_blank" class="vp-btn-outline" style="padding:4px 8px;font-size:0.74rem;text-decoration:none;">PDF</a>
                                ${hasCounter ? `<button type="button" class="vp-btn-primary mc-q-cacc" data-id="${q.id}" style="padding:4px 8px;font-size:0.74rem;margin-left:4px;">Accept Counter</button>` : ''}
                            </td>
                        </tr>`;
                    }).join('')}
                </tbody>
            </table>`;
            host.querySelectorAll('.mc-q-cacc').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    try {
                        await api(`/api/vendor/quotations/${btn.dataset.id}/counteroffer-respond`, {
                            method: 'POST',
                            body: JSON.stringify({ decision: 'ACCEPT' })
                        });
                        await loadUnifiedQuotations();
                    } catch (err) { alert(err.message); }
                });
            });
        } catch (err) {
            host.innerHTML = `<p style="color:#EF4444;">${esc(err.message)}</p>`;
        }
    }

    async function loadInventory() {
        const host = $('mc-inventory-table');
        if (!host) return;
        const filterEl = $('mc-inv-cat-filter');
        if (filterEl && filterEl.options.length <= 1) {
            const invCats = ['SOUND_LIGHTING', 'FURNITURE_RENTAL', 'DECORATION', 'PHOTOGRAPHY', 'TRANSPORTATION', 'EVENT_PRODUCTION', 'PRINTING_INVITATIONS'];
            invCats.forEach((k) => {
                const opt = document.createElement('option');
                opt.value = k;
                opt.textContent = (ALL_META[k] || {}).label || k;
                filterEl.appendChild(opt);
            });
        }
        const cat = filterEl?.value || '';
        host.innerHTML = '<p style="color:#6E6A85;">Loading inventory...</p>';
        try {
            const [rows, alerts] = await Promise.all([
                api(`/api/vendor/multi/inventory${cat ? '?categoryKey=' + encodeURIComponent(cat) : ''}`),
                api('/api/vendor/multi/inventory/alerts').catch(() => [])
            ]);
            const alertHost = $('mc-inv-alerts');
            if (alertHost) {
                alertHost.innerHTML = (alerts || []).length
                    ? `<div class="vp-panel-card" style="background:${alerts.some((a) => a.severity === 'HIGH') ? '#FEF2F2' : '#FFFBEB'};border:1px solid ${alerts.some((a) => a.severity === 'HIGH') ? '#FECACA' : '#FDE68A'};padding:12px 16px;">
                        <strong style="color:${alerts.some((a) => a.severity === 'HIGH') ? '#B91C1C' : '#B45309'};">⚠️ Inventory Auto-Reserve &amp; Stock Alerts (${alerts.length})</strong>
                        <ul style="margin:6px 0 0 18px;font-size:0.84rem;color:#374151;">${alerts.map((a) => `<li>${esc(a.message)}</li>`).join('')}</ul>
                    </div>`
                    : '';
            }
            if (!rows.length) {
                host.innerHTML = '<p style="color:#6E6A85;">No inventory assets tracked yet. Add equipment, furniture, or fleet assets above.</p>';
                return;
            }
            host.innerHTML = `<table class="vp-table">
                <thead><tr><th>Asset</th><th>Category</th><th>Total / Avail / Reserved</th><th>Purchase Cost (Private)</th><th>Condition / Maint</th><th>Action</th></tr></thead>
                <tbody>
                    ${rows.map((i) => `<tr>
                        <td><strong>${esc(i.itemName)}</strong><br><small style="color:#6E6A85;">SKU: ${esc(i.sku || '-')}</small></td>
                        <td>${esc((ALL_META[i.categoryKey] || {}).label || i.categoryKey)}</td>
                        <td>${i.totalQuantity} / <strong style="color:#059669;">${i.availableQuantity}</strong> / ${i.reservedQuantity}</td>
                        <td>${money(i.purchaseCost)}</td>
                        <td>${esc(i.conditionStatus)} • ${esc(i.maintenanceStatus)}<br><small style="color:#6E6A85;">${esc(i.damageNotes || '')}</small></td>
                        <td style="white-space:nowrap;">
                            <button type="button" class="vp-btn-outline mc-edit-inv" data-id="${i.id}" style="padding:4px 10px;font-size:0.74rem;margin-right:4px;">Edit</button>
                            <button type="button" class="vp-btn-outline mc-del-inv" data-id="${i.id}" style="padding:4px 10px;font-size:0.74rem;color:#EF4444;">Remove</button>
                        </td>
                    </tr>`).join('')}
                </tbody>
            </table>`;
            host.querySelectorAll('.mc-edit-inv').forEach((btn) => {
                btn.addEventListener('click', () => {
                    const item = rows.find((x) => String(x.id) === btn.dataset.id);
                    if (!item) return;
                    if ($('mc-inv-id')) $('mc-inv-id').value = item.id;
                    if ($('mc-inv-cat')) $('mc-inv-cat').value = item.categoryKey || 'SOUND_LIGHTING';
                    if ($('mc-inv-name')) $('mc-inv-name').value = item.itemName || '';
                    if ($('mc-inv-sku')) $('mc-inv-sku').value = item.sku || '';
                    if ($('mc-inv-total')) $('mc-inv-total').value = item.totalQuantity || 1;
                    if ($('mc-inv-reserved')) $('mc-inv-reserved').value = item.reservedQuantity || 0;
                    if ($('mc-inv-cost')) $('mc-inv-cost').value = item.purchaseCost || 0;
                    if ($('mc-inv-cond')) $('mc-inv-cond').value = item.conditionStatus || 'GOOD';
                    if ($('mc-inv-maint')) $('mc-inv-maint').value = item.maintenanceStatus || 'READY';
                    if ($('mc-inv-notes')) $('mc-inv-notes').value = item.damageNotes || '';
                    $('mc-inv-form')?.scrollIntoView({ behavior: 'smooth' });
                });
            });
            host.querySelectorAll('.mc-del-inv').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    try {
                        await api(`/api/vendor/multi/inventory/${btn.dataset.id}`, { method: 'DELETE' });
                        await loadInventory();
                    } catch (err) { alert(err.message); }
                });
            });
        } catch (err) {
            host.innerHTML = `<p style="color:#EF4444;">${esc(err.message)}</p>`;
        }
    }

    async function loadPayments() {
        const host = $('mc-payments-summary');
        if (!host) return;
        try {
            const rows = await api('/api/vendor/multi/bookings');
            if (!rows.length) {
                host.innerHTML = '<p style="color:#6E6A85;">No booking payments recorded yet.</p>';
                return;
            }
            host.innerHTML = `<table class="vp-table">
                <thead><tr><th>Booking Code</th><th>Category</th><th>Client</th><th>Amount &amp; Paid</th><th>Transaction Ref</th><th>Booking Status</th><th>Payment Status</th></tr></thead>
                <tbody>
                    ${rows.map((r) => {
                        const paySt = String(r.paymentStatus || 'PENDING').toUpperCase();
                        const amt = Number(r.amount || 0);
                        const paid = paySt === 'PAID' && Number(r.advancePaid || 0) === 0 ? amt : Number(r.advancePaid || 0);
                        return `<tr>
                        <td><strong>${esc(r.bookingCode)}</strong></td>
                        <td>${esc(r.categoryName)}</td>
                        <td>${esc(r.customerName)}</td>
                        <td><strong>${money(amt)}</strong>${paid > 0 ? `<br><small style="color:#059669;">Paid: ${money(paid)}</small>` : ''}</td>
                        <td>${r.transactionReference ? `<span style="font-family:monospace;font-size:0.78rem;">${esc(r.transactionReference)}</span>${r.paymentMethod ? `<br><small style="color:#6E6A85;">${esc(r.paymentMethod)}</small>` : ''}` : '<span style="color:#6E6A85;">—</span>'}</td>
                        <td><span class="vp-status-pill ${statusPillClass(r.status)}">${esc(r.status)}</span></td>
                        <td><span class="vp-status-pill ${statusPillClass(paySt)}">${esc(paySt)}</span></td>
                    </tr>`;
                    }).join('')}
                </tbody>
            </table>`;
        } catch (err) {
            host.innerHTML = `<p style="color:#EF4444;">${esc(err.message)}</p>`;
        }
    }

    async function loadReviews() {
        const host = $('mc-reviews-list');
        if (!host) return;
        try {
            const rows = await api('/api/vendor/multi/reviews');
            if (!rows.length) {
                host.innerHTML = '<p style="color:#6E6A85;">No client reviews yet.</p>';
                return;
            }
            host.innerHTML = rows.map((r) => `<div style="padding:14px 0;border-bottom:1px solid #F3F0FF;">
                <strong>${'⭐'.repeat(Math.max(1, Math.min(5, r.rating || 5)))} ${esc(r.title || 'Client Review')}</strong>
                <p style="margin:4px 0;color:#4B5563;">${esc(r.comment || '')}</p>
                <small style="color:#6E6A85;">By ${esc(r.reviewerName)}</small>
                ${r.vendorReply ? `<div style="margin-top:8px;padding:8px 12px;border-left:3px solid #7C3AED;background:#FAF8FF;border-radius:6px;font-size:0.84rem;"><strong>Your Reply:</strong> ${esc(r.vendorReply)}</div>` : ''}
                <div style="margin-top:8px;display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
                    <input type="text" class="mc-rev-reply-inp" data-id="${r.id}" value="${esc(r.vendorReply || '')}" placeholder="Write a polite thank-you or response..." style="flex:1;min-width:220px;padding:6px 10px;border:1px solid #D1D5DB;border-radius:6px;font-size:0.84rem;">
                    <button type="button" class="vp-btn-outline mc-rev-reply-btn" data-id="${r.id}" style="padding:6px 12px;font-size:0.78rem;">${r.vendorReply ? 'Update Reply' : 'Post Reply'}</button>
                </div>
            </div>`).join('');
            host.querySelectorAll('.mc-rev-reply-btn').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    const inp = host.querySelector(`.mc-rev-reply-inp[data-id="${btn.dataset.id}"]`);
                    const reply = (inp?.value || '').trim();
                    if (!reply) { alert('Please enter a reply.'); return; }
                    btn.disabled = true;
                    try {
                        await api(`/api/vendor/multi/reviews/${btn.dataset.id}/reply`, {
                            method: 'POST',
                            body: JSON.stringify({ reply })
                        });
                        await loadReviews();
                    } catch (err) {
                        btn.disabled = false;
                        alert(err.message);
                    }
                });
            });
        } catch (err) {
            host.innerHTML = `<p style="color:#EF4444;">${esc(err.message)}</p>`;
        }
    }

    async function openBookingExecutionModal(src, bookingId, title) {
        const modal = $('ew-modal'), mTitle = $('ew-modal-title'), mBody = $('ew-modal-body');
        if (!modal || !mTitle || !mBody) return;
        mTitle.textContent = `Staff Assignment & Checklist • ${title}`;
        mBody.innerHTML = '<p style="color:#6E6A85;">Loading team &amp; checklist...</p>';
        modal.hidden = false;
        try {
            const ex = await api(`/api/vendor/multi/bookings/${src}/${bookingId}/execution`);
            const assignedSet = new Set((ex.assignedStaffIds || []).map(Number));
            const team = ex.availableTeam || [];
            const checklist = ex.checklist || [];
            mBody.innerHTML = `
                <form id="mc-exec-form" style="display:grid;gap:12px;">
                    <div>
                        <strong style="display:block;margin-bottom:6px;font-size:0.88rem;">Assign Team Staff</strong>
                        ${team.length ? team.map((m) => `
                            <label style="display:flex;align-items:center;gap:8px;padding:5px 8px;border:1px solid #E5E7EB;border-radius:6px;margin-bottom:4px;cursor:pointer;">
                                <input type="checkbox" class="mc-ex-staff" value="${m.id}" ${assignedSet.has(Number(m.id)) ? 'checked' : ''}>
                                <span><strong>${esc(m.fullName)}</strong> (${esc(m.role)})${m.phone ? ' • ' + esc(m.phone) : ''}</span>
                            </label>`).join('')
                        : '<p style="font-size:0.82rem;color:#6E6A85;">No team members yet. Add staff under Team Management.</p>'}
                    </div>
                    <div>
                        <strong style="display:block;margin-bottom:6px;font-size:0.88rem;">Event-Day Execution Checklist</strong>
                        ${checklist.map((c, idx) => `
                            <label style="display:flex;align-items:center;gap:8px;padding:5px 8px;background:#F9FAFB;border-radius:6px;margin-bottom:4px;cursor:pointer;">
                                <input type="checkbox" class="mc-ex-chk" data-idx="${idx}" data-step="${esc(c.step)}" ${c.done ? 'checked' : ''}>
                                <span>${esc(c.step)}</span>
                            </label>`).join('')}
                    </div>
                    <div>
                        <label style="display:block;margin-bottom:4px;font-size:0.84rem;font-weight:700;">Dispatch / Event Notes</label>
                        <textarea id="mc-ex-notes" rows="2" style="width:100%;padding:8px;border:1px solid #D1D5DB;border-radius:6px;">${esc(ex.notes || '')}</textarea>
                    </div>
                    <button type="submit" class="vp-btn-primary">Save Staff &amp; Checklist</button>
                </form>`;
            $('mc-exec-form')?.addEventListener('submit', async (ev) => {
                ev.preventDefault();
                const assignedStaffIds = Array.from(mBody.querySelectorAll('.mc-ex-staff:checked')).map((el) => Number(el.value));
                const nextChecklist = Array.from(mBody.querySelectorAll('.mc-ex-chk')).map((el) => ({
                    step: el.dataset.step,
                    done: el.checked
                }));
                await api(`/api/vendor/multi/bookings/${src}/${bookingId}/execution`, {
                    method: 'POST',
                    body: JSON.stringify({ assignedStaffIds, checklist: nextChecklist, notes: $('mc-ex-notes')?.value || '' })
                });
                modal.hidden = true;
                await loadUnifiedBookings();
            });
        } catch (err) {
            mBody.innerHTML = `<p style="color:#EF4444;">${esc(err.message)}</p>`;
        }
    }

    async function loadCombos() {
        const picker = $('mc-combo-cats-picker');
        const listEl = $('mc-combos-list');
        if (picker) {
            const cats = state.categories && state.categories.length
                ? state.categories
                : Object.entries(ALL_META).map(([k, v]) => ({ categoryKey: k, displayName: v.label }));
            picker.innerHTML = cats.map((c) => `
                <label style="display:inline-flex;align-items:center;gap:6px;padding:6px 10px;border:1px solid #E5E7EB;border-radius:8px;background:#fff;cursor:pointer;font-size:0.82rem;">
                    <input type="checkbox" name="mcComboCat" value="${esc(c.displayName || c.categoryKey)}">
                    <span>${esc(c.displayName || c.categoryKey)}</span>
                </label>`).join('');
        }
        if (!listEl) return;
        try {
            const combos = await api('/api/vendor/multi/combos');
            if (!combos.length) {
                listEl.innerHTML = '<p style="color:#6E6A85;">No combo packages created yet.</p>';
                return;
            }
            listEl.innerHTML = `<table class="vp-table">
                <thead><tr><th>Combo Package</th><th>Included Categories</th><th>Price</th><th>Status</th><th>Actions</th></tr></thead>
                <tbody>
                    ${combos.map((c) => `<tr>
                        <td><strong>${esc(c.packageName)}</strong><br><small style="color:#6E6A85;">${esc(c.description || '')}</small></td>
                        <td>${(c.includedCategories || []).map((x) => `<span class="vp-status-pill confirmed" style="margin:2px;">${esc(x)}</span>`).join('') || 'Custom'}</td>
                        <td><del style="color:#6E6A85;">${money(c.regularTotalPrice)}</del> <strong>${money(c.comboPrice)}</strong>${c.discountPercent > 0 ? `<br><small style="color:#059669;font-weight:700;">Save ${c.discountPercent}%</small>` : ''}</td>
                        <td><span class="vp-status-pill ${c.active ? 'confirmed' : 'pending'}">${c.active ? 'ACTIVE' : 'PAUSED'}</span></td>
                        <td style="white-space:nowrap;">
                            <button type="button" class="vp-btn-outline mc-combo-tog" data-id="${c.id}" style="padding:4px 8px;font-size:0.74rem;margin-right:4px;">${c.active ? 'Pause' : 'Activate'}</button>
                            <button type="button" class="vp-btn-outline mc-combo-del" data-id="${c.id}" style="padding:4px 8px;font-size:0.74rem;color:#EF4444;">Delete</button>
                        </td>
                    </tr>`).join('')}
                </tbody>
            </table>`;
            listEl.querySelectorAll('.mc-combo-tog').forEach((b) => b.addEventListener('click', async () => {
                await api(`/api/vendor/multi/combos/${b.dataset.id}/toggle`, { method: 'PATCH' });
                await loadCombos();
            }));
            listEl.querySelectorAll('.mc-combo-del').forEach((b) => b.addEventListener('click', async () => {
                await api(`/api/vendor/multi/combos/${b.dataset.id}`, { method: 'DELETE' });
                await loadCombos();
            }));
        } catch (err) { listEl.innerHTML = `<p style="color:#EF4444;">${esc(err.message)}</p>`; }
    }

    async function loadOffers() {
        const listEl = $('mc-offers-list');
        if (!listEl) return;
        try {
            const rows = await api('/api/vendor/multi/offers');
            if (!rows.length) {
                listEl.innerHTML = '<p style="color:#6E6A85;">No coupons or seasonal pricing rules yet.</p>';
                return;
            }
            listEl.innerHTML = `<table class="vp-table">
                <thead><tr><th>Type</th><th>Title / Code</th><th>Benefit / Adjustment</th><th>Dates</th><th>Status</th><th>Actions</th></tr></thead>
                <tbody>
                    ${rows.map((r) => `<tr>
                        <td><span class="vp-status-pill ${r.ruleType === 'COUPON' ? 'confirmed' : 'pending'}">${esc(r.ruleType)}</span></td>
                        <td><strong>${esc(r.title)}</strong>${r.code ? `<br><code style="background:#F3F4F6;padding:2px 6px;border-radius:4px;">${esc(r.code)}</code>` : ''}</td>
                        <td>${r.ruleType === 'COUPON'
                            ? `${r.discountPercent > 0 ? `${r.discountPercent}% OFF` : ''}${Number(r.flatDiscountAmount || 0) > 0 ? ` ₹${r.flatDiscountAmount} OFF` : ''}`
                            : `${r.priceAdjustmentPercent >= 0 ? '+' : ''}${r.priceAdjustmentPercent}% Seasonal`}</td>
                        <td>${esc(r.startDate || 'Any')} → ${esc(r.endDate || 'Any')}</td>
                        <td><span class="vp-status-pill ${r.active ? 'confirmed' : 'pending'}">${r.active ? 'ACTIVE' : 'PAUSED'}</span></td>
                        <td style="white-space:nowrap;">
                            <button type="button" class="vp-btn-outline mc-off-tog" data-id="${r.id}" style="padding:4px 8px;font-size:0.74rem;margin-right:4px;">${r.active ? 'Pause' : 'Activate'}</button>
                            <button type="button" class="vp-btn-outline mc-off-del" data-id="${r.id}" style="padding:4px 8px;font-size:0.74rem;color:#EF4444;">Delete</button>
                        </td>
                    </tr>`).join('')}
                </tbody>
            </table>`;
            listEl.querySelectorAll('.mc-off-tog').forEach((b) => b.addEventListener('click', async () => {
                await api(`/api/vendor/multi/offers/${b.dataset.id}/toggle`, { method: 'PATCH' });
                await loadOffers();
            }));
            listEl.querySelectorAll('.mc-off-del').forEach((b) => b.addEventListener('click', async () => {
                await api(`/api/vendor/multi/offers/${b.dataset.id}`, { method: 'DELETE' });
                await loadOffers();
            }));
        } catch (err) { listEl.innerHTML = `<p style="color:#EF4444;">${esc(err.message)}</p>`; }
    }

    async function loadAgreements() {
        const listEl = $('mc-agreements-list');
        if (!listEl) return;
        try {
            const rows = await api('/api/vendor/multi/agreements');
            if (!rows.length) {
                listEl.innerHTML = '<p style="color:#6E6A85;">No agreements generated yet. Open <strong>All Bookings</strong> and click <strong>Agreement</strong> on any booking to generate &amp; e-sign a contract.</p>';
                return;
            }
            listEl.innerHTML = `<table class="vp-table">
                <thead><tr><th>Agreement</th><th>Booking Ref</th><th>Client</th><th>Vendor Sign</th><th>Client Sign</th><th>Status</th><th>Actions</th></tr></thead>
                <tbody>
                    ${rows.map((a) => `<tr>
                        <td><strong>${esc(a.agreementCode)}</strong><br><small style="color:#6E6A85;">${esc(a.title)}</small></td>
                        <td>${esc(a.bookingCode)}</td>
                        <td>${esc(a.clientName || 'Client')}</td>
                        <td>${a.vendorSigned ? '<span class="vp-status-pill confirmed">Signed ✓</span>' : '<span class="vp-status-pill pending">Pending</span>'}</td>
                        <td>${a.clientSigned ? '<span class="vp-status-pill confirmed">Signed ✓</span>' : '<span class="vp-status-pill pending">Pending</span>'}</td>
                        <td><span class="vp-status-pill ${a.status === 'FULLY_EXECUTED' ? 'confirmed' : 'pending'}">${esc(a.status)}</span></td>
                        <td style="white-space:nowrap;">
                            ${!a.vendorSigned ? `<button type="button" class="vp-btn-primary mc-agr-sign" data-id="${a.id}" style="padding:4px 8px;font-size:0.74rem;margin-right:4px;">E-Sign Now</button>` : ''}
                            <a href="${esc(a.pdfUrl)}" target="_blank" class="vp-btn-outline" style="padding:4px 8px;font-size:0.74rem;text-decoration:none;">PDF</a>
                        </td>
                    </tr>`).join('')}
                </tbody>
            </table>`;
            listEl.querySelectorAll('.mc-agr-sign').forEach((b) => b.addEventListener('click', async () => {
                await api(`/api/vendor/multi/agreements/${b.dataset.id}/sign`, { method: 'POST' });
                await loadAgreements();
            }));
        } catch (err) { listEl.innerHTML = `<p style="color:#EF4444;">${esc(err.message)}</p>`; }
    }

    async function loadEventShowcases() {
        const grid = $('mc-event-showcases-grid');
        if (!grid) return;
        try {
            const posts = await api('/api/platform/event-posts?role=VENDOR');
            if (!posts || !posts.length) {
                grid.innerHTML = '<p style="color:#6E6A85;">No event showcase posts yet.</p>';
                return;
            }
            grid.innerHTML = posts.map((p) => {
                const mediaSrc = p.mediaUrl || p.videoUrl || '';
                const isVid = Boolean(p.videoUrl) || /\.(mp4|webm|ogg|mov|m4v)(\?.*)?$/i.test(mediaSrc);
                const mediaHtml = mediaSrc
                    ? (isVid
                        ? `<video controls style="width:100%;max-height:180px;border-radius:8px;background:#000;margin-bottom:8px;" src="${esc(mediaSrc)}"></video>`
                        : `<img src="${esc(mediaSrc)}" alt="${esc(p.title)}" style="width:100%;height:160px;object-fit:cover;border-radius:8px;margin-bottom:8px;">`)
                    : '';
                return `<article class="vp-panel-card">
                    ${mediaHtml}
                    <span class="vp-status-pill confirmed">${esc(p.postType || 'SHOWCASE')}</span>
                    <h3 style="margin:8px 0 4px;">${esc(p.title)}</h3>
                    <small style="color:#6E6A85;">By ${esc(p.organizerName || 'Event Manager')}${p.city ? ' • ' + esc(p.city) : ''}</small>
                    <p style="font-size:0.84rem;color:#374151;margin:8px 0;">${esc(p.description || '')}</p>
                    <button type="button" class="vp-btn-outline mc-ep-like" data-id="${p.id}" style="padding:4px 10px;font-size:0.76rem;">👍 Like (${Number(p.likesCount || 0)})</button>
                </article>`;
            }).join('');
            grid.querySelectorAll('.mc-ep-like').forEach((b) => b.addEventListener('click', async () => {
                await api(`/api/platform/event-posts/${b.dataset.id}/like`, { method: 'POST' });
                await loadEventShowcases();
            }));
        } catch (err) { grid.innerHTML = `<p style="color:#EF4444;">${esc(err.message)}</p>`; }
    }

    function openAddCategoryModal() {
        const modal = $('mc-add-category-modal');
        const grid = $('mc-available-categories-grid');
        const msg = $('mc-add-cat-msg');
        if (!modal || !grid) return;
        msg.textContent = '';
        const existing = new Set((state.categories || []).map((c) => c.categoryKey));
        const remaining = Object.entries(ALL_META).filter(([key]) => !existing.has(key));
        if (!remaining.length) {
            grid.innerHTML = '<p style="color:#059669;font-weight:600;">All 11 business categories are already enabled on your account!</p>';
        } else {
            grid.innerHTML = remaining.map(([key, meta]) => `
                <button type="button" class="vp-quick-btn mc-pick-new-cat" data-key="${key}">
                    <span style="font-size:1.2rem;">${meta.icon}</span>
                    <span>${esc(meta.label)}</span>
                </button>`).join('');
            grid.querySelectorAll('.mc-pick-new-cat').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    msg.textContent = 'Adding category...';
                    try {
                        await api('/api/vendor/multi/categories', {
                            method: 'POST',
                            body: JSON.stringify({ categoryKey: btn.dataset.key })
                        });
                        modal.hidden = true;
                        await loadOverview();
                        openCategoryWorkspace(btn.dataset.key);
                    } catch (err) {
                        msg.style.color = '#EF4444';
                        msg.textContent = err.message;
                    }
                });
            });
        }
        modal.hidden = false;
    }

    function bindEvents() {
        $('mc-overview-range')?.addEventListener('change', loadOverview);
        $('mc-open-add-category-btn')?.addEventListener('click', openAddCategoryModal);
        $('mc-hero-add-cat-btn')?.addEventListener('click', openAddCategoryModal);
        $('mc-promo-add-cat-btn')?.addEventListener('click', openAddCategoryModal);
        $('mc-close-add-cat-modal')?.addEventListener('click', () => { $('mc-add-category-modal').hidden = true; });

        $('mc-qa-add-service')?.addEventListener('click', () => {
            const nonVenue = state.categories.find((c) => c.categoryKey !== 'VENUE');
            if (nonVenue) {
                openCategoryWorkspace(nonVenue.categoryKey);
                $('mc-cat-open-add-listing')?.click();
            } else {
                switchToView('venues');
            }
        });

        const triggerCsv = async () => {
            try {
                const res = await fetch('/api/vendor/multi/analytics/export', { credentials: 'same-origin' });
                if (!res.ok) {
                    const errData = await res.json().catch(() => ({}));
                    throw new Error(errData.message || 'Report Export requires the Vendors Pro (₹2,499) subscription plan.');
                }
                const blob = await res.blob();
                const url = URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = url;
                a.download = 'vendor-analytics.csv';
                document.body.appendChild(a);
                a.click();
                a.remove();
                URL.revokeObjectURL(url);
                showBanner('CSV report downloaded.', 'success');
            } catch (err) {
                showBanner(err.message || 'Unable to download CSV report.', 'error');
            }
        };
        $('mc-qa-download-csv')?.addEventListener('click', triggerCsv);
        $('mc-pay-export-btn')?.addEventListener('click', triggerCsv);

        $('mc-global-search')?.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') {
                e.preventDefault();
                if ($('mc-bk-search')) $('mc-bk-search').value = e.target.value;
                switchToView('unified-bookings');
                loadUnifiedBookings();
            }
        });

        // Category workspace forms
        $('mc-l-vendor-category')?.addEventListener('change', (e) => {
            renderDynamicListingSpecFields(e.target.value, {});
        });
        $('mc-l-photos')?.addEventListener('change', (e) => {
            Array.from(e.target.files || []).forEach((f) => {
                if (existingListingPhotos.length + pendingListingPhotos.length < 12) pendingListingPhotos.push(f);
            });
            e.target.value = '';
            renderListingPhotosPreview();
        });
        $('mc-cat-open-add-listing')?.addEventListener('click', () => {
            $('mc-listing-id').value = '';
            $('mc-listing-form').reset();
            $('mc-listing-form-title').textContent = 'Add New Listing / Package';
            $('mc-listing-submit-btn').textContent = 'Save Listing';
            pendingListingPhotos = [];
            existingListingPhotos = [];
            renderListingPhotosPreview();
            const defaultCat = MASTER_TO_LISTING_CAT[state.activeCategory?.categoryKey] || 'VENUE_HALL';
            if ($('mc-l-vendor-category')) $('mc-l-vendor-category').value = defaultCat;
            renderDynamicListingSpecFields(defaultCat, {});
            $('mc-listing-form-card').hidden = false;
        });
        $('mc-listing-cancel-btn')?.addEventListener('click', () => {
            $('mc-listing-form-card').hidden = true;
        });

        $('mc-cat-details-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!state.activeCategory) return;
            await api(`/api/vendor/multi/categories/${state.activeCategory.id}`, {
                method: 'PUT',
                body: JSON.stringify({
                    businessSubName: $('mc-cat-subname').value.trim(),
                    description: $('mc-cat-desc').value.trim()
                })
            });
            await loadOverview();
            alert('Category details saved.');
        });

        $('mc-cat-toggle-btn')?.addEventListener('click', async () => {
            if (!state.activeCategory) return;
            const updated = await api(`/api/vendor/multi/categories/${state.activeCategory.id}/toggle`, { method: 'PATCH' });
            state.activeCategory = updated;
            await loadOverview();
            openCategoryWorkspace(updated.categoryKey);
        });

        $('mc-listing-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const listingId = $('mc-listing-id').value;
            const vendorCategory = $('mc-l-vendor-category')?.value || 'VENUE_HALL';
            const specifications = {};
            document.querySelectorAll('#category-fields-container .mc-cat-spec-input').forEach((inp) => {
                if (inp.value.trim()) specifications[inp.dataset.specKey] = inp.value.trim();
            });
            const saved = await api(listingId ? `/api/vendor/multi/listings/${listingId}` : '/api/vendor/multi/listings', {
                method: listingId ? 'PUT' : 'POST',
                body: JSON.stringify({
                    vendorCategory,
                    categoryKey: state.activeCategory?.categoryKey || vendorCategory,
                    title: $('mc-l-title').value.trim(),
                    subType: $('mc-l-subtype').value.trim(),
                    price: Number($('mc-l-price').value || 0),
                    pricingUnit: $('mc-l-unit').value,
                    capacityOrQty: Number($('mc-l-cap').value || 1),
                    city: $('mc-l-city').value.trim(),
                    description: $('mc-l-desc').value.trim(),
                    specifications,
                    specsJson: JSON.stringify(specifications),
                    photos: existingListingPhotos,
                    mediaUrlsJson: JSON.stringify(existingListingPhotos)
                })
            });
            if (pendingListingPhotos.length > 0 && saved?.id) {
                const fd = new FormData();
                pendingListingPhotos.forEach((f) => fd.append('files', f));
                await fetch(`/api/vendor/multi/listings/${saved.id}/photos`, {
                    method: 'POST',
                    credentials: 'same-origin',
                    body: fd
                });
            }
            pendingListingPhotos = [];
            existingListingPhotos = [];
            renderListingPhotosPreview();
            $('mc-listing-form').reset();
            $('mc-listing-id').value = '';
            $('mc-listing-form-card').hidden = true;
            await loadCategoryListings(saved?.categoryKey || state.activeCategory?.categoryKey);
            await loadOverview();
        });

        // Unified bookings filters
        ['mc-bk-cat-filter', 'mc-bk-status-filter'].forEach((id) => $(id)?.addEventListener('change', loadUnifiedBookings));
        $('mc-bk-search')?.addEventListener('input', loadUnifiedBookings);

        // Inventory form
        $('mc-inv-cat-filter')?.addEventListener('change', loadInventory);
        $('mc-inv-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const invId = ($('mc-inv-id')?.value || '').trim();
            try {
                await api(invId ? `/api/vendor/multi/inventory/${invId}` : '/api/vendor/multi/inventory', {
                    method: invId ? 'PUT' : 'POST',
                    body: JSON.stringify({
                        categoryKey: $('mc-inv-cat').value,
                        itemName: $('mc-inv-name').value.trim(),
                        sku: $('mc-inv-sku').value.trim(),
                        totalQuantity: Number($('mc-inv-total').value || 1),
                        reservedQuantity: Number($('mc-inv-reserved').value || 0),
                        purchaseCost: Number($('mc-inv-cost').value || 0),
                        conditionStatus: $('mc-inv-cond').value,
                        maintenanceStatus: $('mc-inv-maint').value,
                        damageNotes: $('mc-inv-notes').value.trim()
                    })
                });
                $('mc-inv-form').reset();
                if ($('mc-inv-id')) $('mc-inv-id').value = '';
                await loadInventory();
            } catch (err) { alert(err.message); }
        });

        // Load view data when clicking sidebar/topbar items
        document.addEventListener('click', (e) => {
            const nav = e.target.closest('[data-view], [data-jump]');
            if (!nav) return;
            const target = nav.dataset.view || nav.dataset.jump;
            if (target === 'venues' && window.EWVendorDashboard?.loadVenues) window.EWVendorDashboard.loadVenues();
            if (target === 'unified-bookings') loadUnifiedBookings();
            if (target === 'booking-requests') loadBookingRequests();
            if (target === 'all-listings') loadAllListings();
            if (target === 'unified-quotations') loadUnifiedQuotations();
            if (target === 'inventory') loadInventory();
            if (target === 'payments') loadPayments();
            if (target === 'reviews') loadReviews();
            if (target === 'combos') loadCombos();
            if (target === 'offers') loadOffers();
            if (target === 'agreements') loadAgreements();
            if (target === 'event-showcases') loadEventShowcases();
        });

        $('mc-combo-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const includedCategories = Array.from(document.querySelectorAll('input[name="mcComboCat"]:checked')).map((c) => c.value);
            try {
                await api('/api/vendor/multi/combos', {
                    method: 'POST',
                    body: JSON.stringify({
                        packageName: $('mc-combo-name').value.trim(),
                        regularTotalPrice: Number($('mc-combo-reg').value || 0),
                        comboPrice: Number($('mc-combo-price').value || 0),
                        validUntil: $('mc-combo-valid').value || null,
                        includedCategories,
                        description: $('mc-combo-desc').value.trim()
                    })
                });
                $('mc-combo-form').reset();
                await loadCombos();
            } catch (err) { alert(err.message); }
        });

        $('mc-offer-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await api('/api/vendor/multi/offers', {
                    method: 'POST',
                    body: JSON.stringify({
                        ruleType: $('mc-offer-type').value,
                        title: $('mc-offer-title').value.trim(),
                        code: $('mc-offer-code').value.trim(),
                        categoryKey: $('mc-offer-cat').value,
                        discountPercent: Number($('mc-offer-disc-pct').value || 0),
                        flatDiscountAmount: Number($('mc-offer-flat').value || 0),
                        priceAdjustmentPercent: Number($('mc-offer-season-pct').value || 0),
                        startDate: $('mc-offer-start').value || null,
                        endDate: $('mc-offer-end').value || null
                    })
                });
                $('mc-offer-form').reset();
                await loadOffers();
            } catch (err) { alert(err.message); }
        });

        $('mc-all-listings-cat-filter')?.addEventListener('change', loadAllListings);

        // Onboarding multi-category setup
        const onboardGrid = $('mc-onboard-grid');
        const onboardDyn = $('mc-onboard-dynamic-forms');
        if (onboardGrid && onboardDyn) {
            const syncOnboardForms = () => {
                const prev = {};
                onboardDyn.querySelectorAll('.mc-ob-inp').forEach((i) => { prev[`${i.dataset.cat}:${i.dataset.field}`] = i.value; });
                const checked = Array.from(onboardGrid.querySelectorAll('input[name="mcOnboardCat"]:checked')).map((c) => c.value);
                onboardDyn.innerHTML = checked.map((key) => {
                    const meta = ALL_META[key] || { icon: '🧩', label: key };
                    const subPrev = prev[`${key}:subName`] || '';
                    const descPrev = prev[`${key}:desc`] || '';
                    return `<div class="vp-panel-card" style="padding:12px 14px;border-color:rgba(225,29,72,0.25);">
                        <strong style="color:#e11d48;font-size:0.86rem;">${meta.icon} ${esc(meta.label)} Details</strong>
                        <div class="form-grid" style="margin-top:8px;">
                            <div class="field-group" style="margin:0;"><label style="font-size:0.76rem;">Wing / Sub-Business Name</label><input type="text" class="mc-ob-inp" data-cat="${key}" data-field="subName" value="${esc(subPrev)}" placeholder="e.g. Royal ${esc(meta.label)}"></div>
                            <div class="field-group" style="margin:0;"><label style="font-size:0.76rem;">Key Services / Specialties *</label><input type="text" class="mc-ob-inp" data-cat="${key}" data-field="desc" value="${esc(descPrev)}" placeholder="Describe your offerings..."></div>
                        </div>
                    </div>`;
                }).join('');
            };
            onboardGrid.addEventListener('change', syncOnboardForms);
        }

        $('mc-onboard-save-btn')?.addEventListener('click', async () => {
            const errBox = $('mc-onboard-error');
            errBox.hidden = true;
            const checked = Array.from(document.querySelectorAll('input[name="mcOnboardCat"]:checked')).map((c) => c.value);
            if (!checked.length) {
                errBox.textContent = 'Please select at least one business category to continue.';
                errBox.hidden = false;
                return;
            }
            const btn = $('mc-onboard-save-btn');
            btn.disabled = true;
            btn.textContent = 'Saving Categories...';
            try {
                for (const key of checked) {
                    const subName = document.querySelector(`.mc-ob-inp[data-cat="${key}"][data-field="subName"]`)?.value?.trim() || '';
                    const desc = document.querySelector(`.mc-ob-inp[data-cat="${key}"][data-field="desc"]`)?.value?.trim() || '';
                    await api('/api/vendor/multi/categories', {
                        method: 'POST',
                        body: JSON.stringify({ categoryKey: key, businessSubName: subName, description: desc })
                    });
                }
                await loadOverview();
            } catch (err) {
                errBox.textContent = err.message;
                errBox.hidden = false;
            } finally {
                btn.disabled = false;
                btn.textContent = 'Save Categories & Open My Dashboard →';
            }
        });
    }

    async function loadAllListings() {
        const host = $('mc-all-listings-table');
        if (!host) return;
        const cat = $('mc-all-listings-cat-filter')?.value || '';
        try {
            const [rows, catServices, regVenues] = await Promise.all([
                api(`/api/vendor/multi/listings${cat ? '?categoryKey=' + encodeURIComponent(cat) : ''}`),
                api('/api/category-vendors/services').catch(() => []),
                (!cat || cat === 'VENUE') ? api('/api/vendor/venues').catch(() => []) : Promise.resolve([])
            ]);
            const venuesHtml = regVenues.length ? `
                <div style="margin-bottom:20px;">
                    <h4 style="margin:0 0 10px;">Registered Venues &amp; Halls (${regVenues.length})</h4>
                    <table class="vp-table">
                        <thead><tr><th>Venue Name</th><th>Type &amp; Category</th><th>City / Location</th><th>Day Price</th><th>Status</th><th>Action</th></tr></thead>
                        <tbody>
                            ${regVenues.map((v) => `<tr>
                                <td><strong>${esc(v.venueName)}</strong></td>
                                <td>${esc(v.venueType || 'Venue')} • ${esc(v.venueCategory || 'Indoor')}</td>
                                <td>${esc(v.city || '-')}</td>
                                <td><strong>${money(v.pricePerDay || 0)}</strong> / Day</td>
                                <td><span class="vp-status-pill ${v.active ? 'confirmed' : 'pending'}">${v.active ? 'ACTIVE' : 'INACTIVE'}</span></td>
                                <td><button type="button" class="vp-btn-outline mc-open-venues-tab" style="padding:4px 10px;font-size:0.74rem;">Manage in Venues →</button></td>
                            </tr>`).join('')}
                        </tbody>
                    </table>
                </div>` : '';
            const multiHtml = rows.length ? `<table class="vp-table">
                <thead><tr><th>Category</th><th>Listing Title &amp; Specs</th><th>City</th><th>Price</th><th>Photos</th><th>Status</th><th>Action</th></tr></thead>
                <tbody>
                    ${rows.map((r) => {
                        const specs = r.specifications || (() => { try { return JSON.parse(r.specsJson || '{}') || {}; } catch (_) { return {}; } })();
                        const specPreview = Object.entries(specs).slice(0, 3).map(([k, v]) => `${k}: ${v}`).join(' · ');
                        const pLen = Array.isArray(r.photos) ? r.photos.length : 0;
                        return `<tr>
                        <td><strong>${esc(r.vendorCategory || r.categoryName)}</strong></td>
                        <td><strong>${esc(r.title)}</strong><br><small style="color:#6E6A85;">${esc(r.subType || '')}</small>${specPreview ? `<br><small style="color:#7C3AED;">${esc(specPreview)}</small>` : ''}</td>
                        <td>${esc(r.city || '-')}</td>
                        <td><strong>${money(r.price)}</strong> / ${esc(r.pricingUnit || 'PER_DAY')}</td>
                        <td>📷 ${pLen}</td>
                        <td><span class="vp-status-pill ${r.available ? 'confirmed' : 'pending'}">${r.available ? 'AVAILABLE' : 'PAUSED'}</span></td>
                        <td><button type="button" class="vp-btn-outline mc-all-edit-listing" data-id="${r.id}" style="padding:4px 10px;font-size:0.74rem;">Edit</button></td>
                    </tr>`; }).join('')}
                </tbody>
            </table>` : '<p style="color:#6E6A85;">No multi-category listings yet. Click any category in MY CATEGORIES to add listings.</p>';

            const catSvcHtml = catServices.length ? `
                <div style="margin-top:20px;">
                    <h4 style="margin:0 0 10px;">Production Service Packages — Photos, Videos &amp; Client Facility Information (${catServices.length})</h4>
                    <table class="vp-table">
                        <thead><tr><th>Category</th><th>Service Package</th><th>Price</th><th>Media</th><th>Client Info</th><th>Actions</th></tr></thead>
                        <tbody>
                            ${catServices.map((s) => {
                                const pCount = (s.photos || []).length;
                                const vCount = (s.videos || []).length;
                                return `<tr>
                                    <td>${esc(s.vendorCategory || s.category || 'Service')}</td>
                                    <td><strong>${esc(s.serviceName)}</strong><br><small style="color:#6E6A85;">${esc(s.location || '')}</small></td>
                                    <td><strong>${money(s.price)}</strong> / ${esc(s.pricingUnit || 'PER_DAY')}</td>
                                    <td>📷 ${pCount} · 🎬 ${vCount}</td>
                                    <td>${s.customerUpdateInfo?.hasInfo ? '<span class="vp-status-pill confirmed">Updated ✓</span>' : '<span class="vp-status-pill pending">Default</span>'}</td>
                                    <td style="display:flex;gap:6px;flex-wrap:wrap;">
                                        <button type="button" class="vp-btn-outline mc-svc-media-btn" data-sid="${s.id}" style="padding:4px 9px;font-size:0.75rem;">📷 Photos &amp; Videos</button>
                                        <button type="button" class="vp-btn-primary mc-svc-info-btn" data-sid="${s.id}" style="padding:4px 9px;font-size:0.75rem;">📋 Update Info</button>
                                    </td>
                                </tr>`;
                            }).join('')}
                        </tbody>
                    </table>
                </div>` : '';

            host.innerHTML = venuesHtml + multiHtml + catSvcHtml;
            host.querySelectorAll('.mc-open-venues-tab').forEach((b) => b.addEventListener('click', () => {
                if (window.EWVendorDashboard?.openSection) window.EWVendorDashboard.openSection('venues');
                else switchToView('venues');
            }));
            host.querySelectorAll('.mc-all-edit-listing').forEach((b) => b.addEventListener('click', () => {
                const r = rows.find((x) => String(x.id) === b.dataset.id);
                if (r) openEditListing(r);
            }));
            host.querySelectorAll('.mc-svc-media-btn').forEach((b) => b.addEventListener('click', () => {
                const s = catServices.find((x) => String(x.id) === b.dataset.sid);
                if (s) openServiceMediaModal(s, loadAllListings);
            }));
            host.querySelectorAll('.mc-svc-info-btn').forEach((b) => b.addEventListener('click', () => {
                const s = catServices.find((x) => String(x.id) === b.dataset.sid);
                if (s) openServiceClientInfoModal(s, loadAllListings);
            }));
        } catch (err) {
            host.innerHTML = `<p style="color:#EF4444;">${esc(err.message)}</p>`;
        }
    }

    async function fetchCombinedBookingRequests() {
        const [allBookings, venueEnquiries] = await Promise.all([
            api('/api/vendor/multi/bookings').catch(() => []),
            api('/api/vendor/enquiries').catch(() => [])
        ]);
        const bookingPendingStatuses = new Set(['NEW_REQUEST', 'PENDING', 'UNDER_REVIEW', 'ENQUIRY', 'NEW']);
        const enquiryPendingStatuses = new Set(['NEW', 'UNDER_REVIEW', 'PENDING']);

        const pendingBookings = (Array.isArray(allBookings) ? allBookings : []).filter((r) =>
            bookingPendingStatuses.has(String(r.status || '').toUpperCase()));

        const pendingEnquiries = (Array.isArray(venueEnquiries) ? venueEnquiries : [])
            .filter((e) => enquiryPendingStatuses.has(String(e.status || '').toUpperCase()))
            .map((e) => ({
                id: e.id,
                source: 'VENUE_ENQUIRY',
                bookingCode: e.enquiryCode || `ENQ-${e.id}`,
                categoryKey: 'VENUE',
                categoryName: 'Auditoriums, Arenas & Event Venues',
                serviceTitle: e.venueName || 'Venue Enquiry',
                venueId: e.venueId,
                customerName: e.customerName,
                customerEmail: e.customerEmail,
                customerMobile: e.customerMobile,
                eventName: e.eventName,
                eventType: e.eventType,
                guestCount: e.guestCount,
                eventDate: e.eventDate,
                endDate: e.eventEndDate,
                meetingScheduledAt: e.meetingScheduledAt,
                meetingLinkOrPlace: e.meetingLinkOrPlace,
                requirements: e.message,
                amount: Number(e.budget || 0),
                status: e.status || 'NEW'
            }));

        const rows = [...pendingEnquiries, ...pendingBookings];
        const enqBadge = $('enq-badge');
        if (enqBadge) {
            enqBadge.dataset.combinedCount = String(rows.length);
            enqBadge.textContent = String(rows.length);
            enqBadge.hidden = rows.length === 0;
        }
        return rows;
    }
    window.EWMCRefreshRequestsBadge = fetchCombinedBookingRequests;

    async function loadBookingRequests() {
        const host = $('mc-booking-requests-table');
        if (!host) return;
        try {
            const [rows, studios] = await Promise.all([
                fetchCombinedBookingRequests(),
                (window.EWCastingShowcase ? window.EWCastingShowcase.fetchStudios(false).catch(() => []) : Promise.resolve([]))
            ]);
            if (!rows.length) {
                host.innerHTML = '<p style="color:#6E6A85;">No pending booking requests right now.</p>';
                return;
            }
            host.innerHTML = `<table class="vp-table">
                <thead><tr><th>Code</th><th>Category</th><th>Service / Venue</th><th>Client</th><th>Dates &amp; Meeting Details</th><th>Budget / Amount</th><th>Status</th><th>Action</th></tr></thead>
                <tbody>
                    ${rows.map((r) => {
                        const st = String(r.status || '').toUpperCase();
                        const emailLower = String(r.customerEmail || '').trim().toLowerCase();
                        const studio = (studios || []).find((s) =>
                            String(s.companyEmail || '').trim().toLowerCase() === emailLower
                            || String(s.companyName || '').trim().toLowerCase() === String(r.customerName || '').trim().toLowerCase());
                        return `<tr>
                        <td><strong>${esc(r.bookingCode)}</strong>${r.source === 'VENUE_ENQUIRY' ? '<br><small style="color:#7C3AED;">Venue Enquiry</small>' : ''}</td>
                        <td>${esc(r.categoryName)}</td>
                        <td><strong>${esc(r.serviceTitle)}</strong>${r.eventName ? `<br><small>🎬 ${esc(r.eventName)}</small>` : ''}</td>
                        <td>${esc(r.customerName)}${r.customerEmail ? `<br><small style="color:#64748b;">${esc(r.customerEmail)}</small>` : ''}${studio ? `<br><button type="button" class="vp-btn-outline mc-req-studio-btn" data-sid="${studio.id}" style="padding:2px 8px;font-size:0.72rem;margin-top:4px;">Explore Company →</button>` : ''}</td>
                        <td>${esc(r.eventDate || '-')}${r.endDate ? ` → ${esc(r.endDate)}` : ''}${r.guestCount ? ` · ${r.guestCount} guests` : ''}${r.projectLocation ? `<br><small>📍 ${esc(r.projectLocation)}</small>` : ''}${r.meetingScheduledAt ? `<br><small>📅 Meet: ${esc(r.meetingScheduledAt.replace('T', ' ').slice(0, 16))}</small>` : ''}${r.meetingLinkOrPlace ? `<br><small>🔗 ${formatLinkInline(r.meetingLinkOrPlace)}</small>` : ''}${r.requirements ? `<br><small style="color:#475569;">${esc(r.requirements).slice(0, 90)}</small>` : ''}</td>
                        <td><strong>${money(r.amount)}</strong></td>
                        <td><span class="vp-status-pill ${statusPillClass(r.status)}">${esc(r.status)}</span></td>
                        <td style="display:flex;gap:6px;flex-wrap:wrap;">
                            ${r.source === 'CATEGORY_BOOKING' ? `<button type="button" class="vp-btn-primary mc-req-send-quote" data-id="${r.id}" style="padding:5px 10px;font-size:0.76rem;">Send Quote</button>` : ''}
                            ${r.source === 'VENUE_ENQUIRY' ? `
                                ${st !== 'UNDER_REVIEW' ? `<button type="button" class="vp-btn-outline mc-venq-review" data-id="${r.id}" style="padding:5px 9px;font-size:0.75rem;">Review</button>` : ''}
                                <button type="button" class="vp-btn-primary mc-venq-quote" data-id="${r.id}" style="padding:5px 10px;font-size:0.75rem;">Send Quote</button>
                                <button type="button" class="vp-btn-outline mc-venq-reject" data-id="${r.id}" style="padding:5px 9px;font-size:0.75rem;color:#dc2626;border-color:#fca5a5;">Reject</button>
                            ` : ''}
                            ${r.source !== 'CATEGORY_BOOKING' && r.source !== 'VENUE_ENQUIRY' ? `<button type="button" class="vp-btn-outline" data-jump="bookings" style="padding:5px 10px;font-size:0.76rem;">Manage Booking</button>` : ''}
                        </td>
                    </tr>`; }).join('')}
                </tbody>
            </table>`;

            host.querySelectorAll('.mc-req-studio-btn').forEach((btn) => {
                btn.addEventListener('click', () => {
                    if (window.EWCastingShowcase?.openStudioProfileById) {
                        window.EWCastingShowcase.openStudioProfileById(Number(btn.dataset.sid));
                    }
                });
            });
            host.querySelectorAll('.mc-req-send-quote').forEach((btn) => {
                btn.addEventListener('click', () => {
                    const row = rows.find((x) => String(x.id) === btn.dataset.id && x.source === 'CATEGORY_BOOKING');
                    if (row) openCategoryQuoteModal(row);
                });
            });
            host.querySelectorAll('.mc-venq-review').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    btn.disabled = true;
                    try {
                        await api(`/api/vendor/enquiries/${btn.dataset.id}`, {
                            method: 'PATCH',
                            body: JSON.stringify({ status: 'UNDER_REVIEW' })
                        });
                        await loadBookingRequests();
                    } catch (err) {
                        btn.disabled = false;
                        alert(err.message);
                    }
                });
            });
            host.querySelectorAll('.mc-venq-reject').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    btn.disabled = true;
                    try {
                        await api(`/api/vendor/enquiries/${btn.dataset.id}`, {
                            method: 'PATCH',
                            body: JSON.stringify({ status: 'REJECTED' })
                        });
                        await loadBookingRequests();
                    } catch (err) {
                        btn.disabled = false;
                        alert(err.message);
                    }
                });
            });
            host.querySelectorAll('.mc-venq-quote').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    const row = rows.find((x) => String(x.id) === btn.dataset.id && x.source === 'VENUE_ENQUIRY');
                    if (!row) return;
                    if (window.EWVendorDashboard?.openSection) {
                        await window.EWVendorDashboard.openSection('quotations');
                    } else {
                        switchToView('quotations');
                    }
                    const setVal = (id, val) => { const el = document.getElementById(id); if (el && val != null) el.value = val; };
                    setVal('qt-enq-id', row.id);
                    setVal('qt-venue', row.venueId || '');
                    setVal('qt-name', row.customerName || '');
                    setVal('qt-email', row.customerEmail || '');
                    setVal('qt-mobile', row.customerMobile || '');
                    setVal('qt-date', row.eventDate || '');
                    setVal('qt-rental', row.amount || 50000);
                    document.getElementById('qt-rental')?.dispatchEvent(new Event('input', { bubbles: true }));
                });
            });
        } catch (err) {
            host.innerHTML = `<p style="color:#EF4444;">${esc(err.message)}</p>`;
        }
    }

    function openServiceMediaModal(svc, onRefresh) {
        const modal = $('ew-modal'), title = $('ew-modal-title'), body = $('ew-modal-body');
        if (!modal || !title || !body) return;
        const render = (currentSvc) => {
            const photos = Array.isArray(currentSvc.photos) ? currentSvc.photos : [];
            const videos = Array.isArray(currentSvc.videos) ? currentSvc.videos : [];
            title.textContent = `Service Photos & Videos — ${currentSvc.serviceName}`;
            body.innerHTML = `
                <div style="display:grid;gap:14px;">
                    <form id="mc-svc-photo-upload" style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
                        <input type="file" id="mc-svc-photo-files" accept="image/*" multiple style="flex:1;">
                        <button type="submit" class="vp-btn-primary">Upload Photos</button>
                    </form>
                    <div style="display:flex;flex-wrap:wrap;gap:8px;">
                        ${photos.map((u) => {
                            const fn = u.split('/').pop();
                            return `<div style="position:relative;width:96px;height:76px;border-radius:8px;overflow:hidden;border:1px solid #cbd5e1;">
                                <img src="${esc(u)}" style="width:100%;height:100%;object-fit:cover;">
                                <button type="button" class="mc-svc-del-photo" data-fn="${esc(fn)}" style="position:absolute;top:2px;right:2px;border:0;border-radius:999px;background:rgba(15,23,42,0.8);color:#fff;width:20px;height:20px;cursor:pointer;">×</button>
                            </div>`;
                        }).join('') || '<small style="color:#6E6A85;">No service photos uploaded yet.</small>'}
                    </div>
                    <form id="mc-svc-video-upload" style="display:grid;grid-template-columns:1fr 1fr auto;gap:8px;align-items:center;">
                        <input type="file" id="mc-svc-video-files" accept="video/*" multiple>
                        <input type="url" id="mc-svc-video-link" placeholder="Or paste YouTube / Vimeo / MP4 URL">
                        <button type="submit" class="vp-btn-primary">Add Video</button>
                    </form>
                    <div style="display:flex;flex-wrap:wrap;gap:8px;">
                        ${videos.map((vUrl) => `<div style="padding:6px 10px;border:1px solid #cbd5e1;border-radius:8px;display:flex;align-items:center;gap:6px;background:#faf8f5;font-size:12px;">
                            <span>🎬 ${esc(vUrl.slice(-36))}</span>
                            <button type="button" class="mc-svc-del-video" data-target="${esc(vUrl)}" style="border:0;background:none;color:#EF4444;cursor:pointer;font-weight:700;">×</button>
                        </div>`).join('') || '<small style="color:#6E6A85;">No demo videos added yet.</small>'}
                    </div>
                </div>`;
            modal.hidden = false;
            body.querySelector('#mc-svc-photo-upload')?.addEventListener('submit', async (ev) => {
                ev.preventDefault();
                const files = Array.from(body.querySelector('#mc-svc-photo-files')?.files || []);
                if (!files.length) return alert('Select at least one image.');
                const fd = new FormData();
                files.forEach((f) => fd.append('files', f));
                const res = await fetch(`/api/category-vendors/services/${currentSvc.id}/photos`, { method: 'POST', credentials: 'include', body: fd });
                if (!res.ok) return alert('Photo upload failed.');
                const updated = await res.json();
                render(updated);
                if (typeof onRefresh === 'function') await onRefresh();
            });
            body.querySelectorAll('.mc-svc-del-photo').forEach((btn) => btn.addEventListener('click', async () => {
                const updated = await api(`/api/category-vendors/services/${currentSvc.id}/photos/${encodeURIComponent(btn.dataset.fn)}`, { method: 'DELETE' });
                render(updated);
                if (typeof onRefresh === 'function') await onRefresh();
            }));
            body.querySelector('#mc-svc-video-upload')?.addEventListener('submit', async (ev) => {
                ev.preventDefault();
                const files = Array.from(body.querySelector('#mc-svc-video-files')?.files || []);
                const url = body.querySelector('#mc-svc-video-link')?.value.trim() || '';
                if (!files.length && !url) return alert('Select a video file or enter a video URL.');
                const fd = new FormData();
                files.forEach((f) => fd.append('files', f));
                if (url) fd.append('videoUrl', url);
                const res = await fetch(`/api/category-vendors/services/${currentSvc.id}/videos`, { method: 'POST', credentials: 'include', body: fd });
                if (!res.ok) return alert('Video upload failed.');
                const updated = await res.json();
                render(updated);
                if (typeof onRefresh === 'function') await onRefresh();
            });
            body.querySelectorAll('.mc-svc-del-video').forEach((btn) => btn.addEventListener('click', async () => {
                const updated = await api(`/api/category-vendors/services/${currentSvc.id}/videos?target=${encodeURIComponent(btn.dataset.target)}`, { method: 'DELETE' });
                render(updated);
                if (typeof onRefresh === 'function') await onRefresh();
            }));
        };
        render(svc);
    }

    function openServiceClientInfoModal(svc, onRefresh) {
        const modal = $('ew-modal'), title = $('ew-modal-title'), body = $('ew-modal-body');
        if (!modal || !title || !body) return;
        const info = svc?.customerUpdateInfo || {};
        const formats = ['WhatsApp Quote / Brief', 'Email Rate Card', 'Production Checklist'];
        title.textContent = `Update Service Info — ${svc.serviceName}`;
        body.innerHTML = `
            <form id="mc-svc-ci-form" class="form-grid" style="gap:10px;">
                <div class="field-group"><label>Service / Package &amp; Category</label><input type="text" id="msci-name" value="${esc(info.serviceOrVenueNameType || `${svc.serviceName} (${svc.vendorCategory || svc.category || ''})`)}"></div>
                <div class="field-group"><label>Availability &amp; Shift Hours</label><input type="text" id="msci-hours" value="${esc(info.availabilityAndHours || '')}" placeholder="e.g., 6:00 AM – 10:00 PM | Overtime ₹.../hr"></div>
                <div class="field-group full"><label>Service Location / Outstation Coverage (+ Maps Link)</label><input type="text" id="msci-loc" value="${esc(info.locationAndMapOrCoverage || svc.location || '')}" placeholder="Warehouse address + outstation travel coverage"></div>
                <div class="field-group"><label>Setup, Rigging &amp; Crew Space Included</label><input type="text" id="msci-space" value="${esc(info.spaceAndSetupFacilities || '')}" placeholder="Crew team size, vanity/rig setup, backup unit"></div>
                <div class="field-group"><label>Technical Specs, Power &amp; Gear</label><input type="text" id="msci-tech" value="${esc(info.technicalPowerAv || '')}" placeholder="Camera/lighting specs, generator kVA, mics, LED pitch"></div>
                <div class="field-group"><label>Crew Hospitality / Meals / Transport</label><input type="text" id="msci-catering" value="${esc(info.cateringAndCrewSupport || '')}" placeholder="Crew refreshments included / travel carrier provided"></div>
                <div class="field-group"><label>Logistics, Truck Access &amp; Site Security</label><input type="text" id="msci-parking" value="${esc(info.parkingAccessSecurity || '')}" placeholder="Loading van access, operator insurance, gate pass"></div>
                <div class="field-group full"><label>Booking Terms, Rates &amp; Recent Updates</label><textarea id="msci-terms" rows="2" placeholder="Shift pricing, advance %, cancellation/fuel terms">${esc(info.bookingTermsAndUpdates || '')}</textarea></div>
                <div class="field-group"><label>Service Coordinator Contact</label><input type="text" id="msci-contact" value="${esc(info.coordinatorContact || '')}" placeholder="Coordinator Name, Phone/WhatsApp"></div>
                <div class="field-group"><label>Share Format</label><select id="msci-format">${formats.map((f) => `<option value="${esc(f)}"${(info.shareFormat || 'WhatsApp Quote / Brief') === f ? ' selected' : ''}>${esc(f)}</option>`).join('')}</select></div>
                <div class="btn-row full">
                    <button type="submit" class="vp-btn-primary">Save &amp; Publish Service Info</button>
                    <button type="button" id="msci-copy" class="vp-btn-outline">📋 Copy Brief</button>
                </div>
            </form>`;
        modal.hidden = false;
        const readP = () => ({
            serviceOrVenueNameType: body.querySelector('#msci-name')?.value.trim() || '',
            availabilityAndHours: body.querySelector('#msci-hours')?.value.trim() || '',
            locationAndMapOrCoverage: body.querySelector('#msci-loc')?.value.trim() || '',
            spaceAndSetupFacilities: body.querySelector('#msci-space')?.value.trim() || '',
            technicalPowerAv: body.querySelector('#msci-tech')?.value.trim() || '',
            cateringAndCrewSupport: body.querySelector('#msci-catering')?.value.trim() || '',
            parkingAccessSecurity: body.querySelector('#msci-parking')?.value.trim() || '',
            bookingTermsAndUpdates: body.querySelector('#msci-terms')?.value.trim() || '',
            coordinatorContact: body.querySelector('#msci-contact')?.value.trim() || '',
            shareFormat: body.querySelector('#msci-format')?.value || 'WhatsApp Quote / Brief'
        });
        body.querySelector('#msci-copy')?.addEventListener('click', async () => {
            const p = readP();
            const txt = Object.entries(p).filter(([k, v]) => k !== 'shareFormat' && v).map(([k, v]) => `${k}: ${v}`).join('\n');
            try { await navigator.clipboard.writeText(txt); } catch (_) {}
        });
        body.querySelector('#mc-svc-ci-form')?.addEventListener('submit', async (ev) => {
            ev.preventDefault();
            await api(`/api/category-vendors/services/${svc.id}/customer-info`, {
                method: 'PUT',
                body: JSON.stringify(readP())
            });
            modal.hidden = true;
            if (typeof onRefresh === 'function') await onRefresh();
        });
    }

    window.VCM_TOOLS = { openServiceMediaModal, openServiceClientInfoModal, openEditListing };

    function openCategoryQuoteModal(row) {
        const modal = $('ew-modal');
        const title = $('ew-modal-title');
        const body = $('ew-modal-body');
        if (!modal || !title || !body) return;
        title.textContent = `Send Quotation — ${row.bookingCode}`;
        const defaultDate = new Date(Date.now() + 7 * 86400000).toISOString().slice(0, 10);
        const rawReqAmt = Number(row.expectedBudget || 0) > 0 ? Number(row.expectedBudget) : Number(row.amount || 0);
        const baseAmt = rawReqAmt > 0 ? rawReqAmt : 25000;
        const defaultTax = Number((baseAmt * 0.03).toFixed(2));
        const defaultGrand = Number((baseAmt + defaultTax).toFixed(2));
        const defaultAdv = Math.round(defaultGrand * 0.25);
        const comboMatch = String(row.requirements || '').match(/Combo Selected:\s*([^.\n]+)/i);
        const defaultSvcName = comboMatch ? comboMatch[1].trim() : (row.serviceTitle || 'Service Package');
        body.innerHTML = `
            <form id="mc-cat-quote-form" class="form-grid">
                <div class="field-group"><label>Client Name</label><input type="text" id="mcq-client" value="${esc(row.customerName)}" required></div>
                <div class="field-group"><label>Service / Combo Name</label><input type="text" id="mcq-service" value="${esc(defaultSvcName)}" required></div>
                <div class="field-group"><label>Quoted Amount (₹) *</label><input type="number" id="mcq-price" min="1" step="0.01" value="${baseAmt}" required></div>
                <div class="field-group"><label>GST 3% (₹)</label><input type="number" id="mcq-tax" min="0" step="0.01" value="${defaultTax}"></div>
                <div class="field-group"><label>Advance Required (₹)</label><input type="number" id="mcq-advance" min="0" step="0.01" value="${defaultAdv}"></div>
                <div class="field-group"><label>Valid Until *</label><input type="date" id="mcq-valid" value="${defaultDate}" required></div>
                <div class="field-group full" id="mcq-total-preview" style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:8px 12px;font-size:0.86rem;font-weight:700;color:#0f172a;">Grand Total (incl. 3% GST): ₹${defaultGrand.toLocaleString('en-IN')}</div>
                <div class="field-group full"><label>Notes / Terms</label><input type="text" id="mcq-notes" value="${comboMatch ? 'Combo offer applied + 3% GST' : ''}" placeholder="Inclusions, schedule, advance terms..."></div>
                <div class="btn-row full"><button type="submit" class="vp-btn-primary">Send Quotation to Client</button></div>
            </form>
        `;
        modal.hidden = false;
        const priceEl = $('mcq-price');
        const taxEl = $('mcq-tax');
        const advEl = $('mcq-advance');
        const prevEl = $('mcq-total-preview');
        const syncCatQuoteTotals = (recalcTax) => {
            const p = Number(priceEl?.value || 0);
            if (recalcTax && taxEl && !taxEl.dataset.manual) {
                taxEl.value = String(Number((p * 0.03).toFixed(2)));
            }
            const t = Number(taxEl?.value || 0);
            const gt = Number((p + t).toFixed(2));
            if (prevEl) prevEl.textContent = `Grand Total (Base ₹${p.toLocaleString('en-IN')} + 3% GST ₹${t.toLocaleString('en-IN')}): ₹${gt.toLocaleString('en-IN')}`;
            if (recalcTax && advEl && !advEl.dataset.manual) {
                advEl.value = String(Math.round(gt * 0.25));
            }
        };
        priceEl?.addEventListener('input', () => syncCatQuoteTotals(true));
        taxEl?.addEventListener('input', () => { if (taxEl) taxEl.dataset.manual = '1'; syncCatQuoteTotals(false); });
        advEl?.addEventListener('input', () => { if (advEl) advEl.dataset.manual = '1'; });
        $('mc-cat-quote-form')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const submitBtn = e.target.querySelector('button[type="submit"]');
            if (submitBtn) { submitBtn.disabled = true; submitBtn.textContent = 'Sending...'; }
            try {
                await api('/api/category-vendors/quotations', {
                    method: 'POST',
                    body: JSON.stringify({
                        bookingId: row.id,
                        customerName: $('mcq-client').value.trim(),
                        customerEmail: row.customerEmail || '',
                        serviceName: $('mcq-service').value.trim(),
                        serviceDate: row.eventDate || null,
                        quantity: 1,
                        unitPrice: Number($('mcq-price').value || 0),
                        taxAmount: Number($('mcq-tax').value || 0),
                        advanceAmount: Number($('mcq-advance').value || 0),
                        validUntil: $('mcq-valid').value,
                        notes: $('mcq-notes').value.trim(),
                        status: 'SENT'
                    })
                });
                modal.hidden = true;
                await loadUnifiedBookings();
                await loadBookingRequests();
                await loadUnifiedQuotations();
                await loadOverview();
            } catch (err) {
                if (submitBtn) { submitBtn.disabled = false; submitBtn.textContent = 'Send Quotation to Client'; }
                alert(err.message);
            }
        });
    }

    function refreshActiveVendorViews() {
        if (document.hidden) return;
        fetchCombinedBookingRequests().catch(() => {});
        const modalOpen = $('ew-modal')?.hidden === false || $('mc-add-category-modal')?.hidden === false;
        const activeEl = document.activeElement;
        const isTyping = activeEl && /^(INPUT|TEXTAREA|SELECT)$/.test(activeEl.tagName)
            && !activeEl.closest('header, nav, #vendor-sidebar');
        if (modalOpen || isTyping) return;
        if ($('view-booking-requests') && !$('view-booking-requests').hidden) {
            loadBookingRequests();
        } else if ($('view-unified-bookings') && !$('view-unified-bookings').hidden) {
            loadUnifiedBookings();
        } else if ($('view-unified-quotations') && !$('view-unified-quotations').hidden) {
            loadUnifiedQuotations();
        } else if ($('view-enquiries') && !$('view-enquiries').hidden) {
            window.EWVendorDashboard?.loadEnquiries?.();
        } else if ($('view-bookings') && !$('view-bookings').hidden) {
            window.EWVendorDashboard?.loadBookings?.();
        } else if ($('view-overview') && !$('view-overview').hidden) {
            loadOverview();
            window.EWVendorDashboard?.loadOverview?.();
        }
    }

    document.addEventListener('DOMContentLoaded', () => {
        bindEvents();
        loadOverview();
        setInterval(() => refreshActiveVendorViews(), 8000);
        window.addEventListener('focus', () => refreshActiveVendorViews());
        document.addEventListener('visibilitychange', () => {
            if (!document.hidden) refreshActiveVendorViews();
        });
    });
})();
