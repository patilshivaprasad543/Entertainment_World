(() => {
    'use strict';

    const state = {
        companies: [],
        enquiries: [],
        promoVideos: [],
        activeTab: 'discover',
        cityFilter: '',
        specFilter: '',
        statusFilter: '',
        selectedCompany: null
    };

    const $ = (sel, root = document) => root.querySelector(sel);
    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');

    function getBrandId() {
        return window.ewBrandPortal?.getBrandId ? window.ewBrandPortal.getBrandId() : 1;
    }

    async function apiFetch(path, options = {}) {
        const brandId = getBrandId();
        const jwt = sessionStorage.getItem('ew_brand_jwt');
        const headers = {
            'Content-Type': 'application/json',
            ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}),
            ...(options.headers || {})
        };
        const res = await fetch(`/api/v1/brand/${brandId}${path}`, {
            credentials: 'same-origin',
            ...options,
            headers
        });
        if (res.status === 401) {
            window.location.href = '/brands-login.html';
            throw new Error('Authentication required');
        }
        const data = await res.json().catch(() => ({}));
        if (!res.ok) {
            throw new Error(data.message || data.detail || data.error || `Request failed (${res.status})`);
        }
        return data;
    }

    function switchTab(tab) {
        state.activeTab = tab;
        const discoverPanel = $('#evDiscoverPanel');
        const enquiriesPanel = $('#evEnquiriesPanel');
        const btnDiscover = $('#evTabDiscoverBtn');
        const btnEnquiries = $('#evTabEnquiriesBtn');
        if (discoverPanel) discoverPanel.hidden = tab !== 'discover';
        if (enquiriesPanel) enquiriesPanel.hidden = tab !== 'enquiries';
        if (btnDiscover) btnDiscover.className = tab === 'discover' ? 'button' : 'button secondary';
        if (btnEnquiries) btnEnquiries.className = tab === 'enquiries' ? 'button' : 'button secondary';
        if (tab === 'enquiries') {
            loadEnquiries();
        }
    }

    function updateFilterPills() {
        document.querySelectorAll('.ev-city-pill').forEach((btn) => {
            const active = (btn.dataset.city || '') === state.cityFilter;
            btn.className = 'ev-city-pill ' + (active ? 'button' : 'button secondary');
        });
        document.querySelectorAll('.ev-spec-pill').forEach((btn) => {
            const active = (btn.dataset.spec || '') === state.specFilter;
            btn.className = 'ev-spec-pill ' + (active ? 'button' : 'button secondary');
        });
    }

    async function loadCompanies() {
        const grid = $('#evCompaniesGrid');
        if (!grid) return;
        grid.innerHTML = '<div class="empty">Searching Event Management Companies...</div>';
        try {
            const q = ($('#evSearchInput')?.value || '').trim();
            const params = new URLSearchParams();
            if (q) params.set('q', q);
            if (state.cityFilter) params.set('city', state.cityFilter);
            if (state.specFilter) params.set('specialty', state.specFilter);
            const qs = params.toString() ? `?${params.toString()}` : '';
            const companies = await apiFetch(`/events-venues/companies${qs}`);
            state.companies = Array.isArray(companies) ? companies : [];
            renderCompanies();
        } catch (err) {
            grid.innerHTML = `<div class="empty">Could not load Event Management Companies: ${esc(err.message)}</div>`;
        }
    }

    function renderCompanies() {
        const grid = $('#evCompaniesGrid');
        if (!grid) return;
        if (!state.companies.length) {
            grid.innerHTML = '<div class="empty">No matching Event Management Companies found. Try clearing your city or specialty filters.</div>';
            return;
        }
        grid.innerHTML = state.companies.map((c, idx) => {
            const isConnected = String(c.connectionStatus || '').toLowerCase() === 'connected';
            const statusStyle = isConnected
                ? 'background:#dcfce7;color:#166534;border:1px solid #86efac;'
                : 'background:#fef3c7;color:#92400e;border:1px solid #fde68a;';
            const specsHtml = (c.specialties || []).slice(0, 5).map((s) =>
                `<span class="badge" style="font-size:11px;background:#f3f4f6;color:#374151">${esc(s)}</span>`
            ).join('');
            const ratingLabel = Number(c.ratingCount || 0) > 0
                ? `<span class="badge" style="background:#fef3c7;color:#92400e;font-size:11px">★ ${Number(c.averageRating).toFixed(1)} (${c.ratingCount})</span>`
                : `<span class="badge" style="background:#f3f4f6;color:#4b5563;font-size:11px">★ New</span>`;
            return `
                <article class="card" style="display:flex;flex-direction:column;justify-content:space-between;gap:12px">
                    <div>
                        <div class="card-top" style="align-items:flex-start;gap:10px">
                            <div>
                                <h3 style="margin:0 0 3px">${esc(c.company_name)}</h3>
                                <div class="muted" style="font-size:12px">✉ ${esc(c.company_email)}</div>
                                ${c.company_phone ? `<div class="muted" style="font-size:12px">📞 ${esc(c.company_phone)}</div>` : ''}
                            </div>
                            <div style="display:flex;flex-direction:column;align-items:flex-end;gap:4px">
                                <span class="badge" style="${statusStyle}font-size:11px;white-space:nowrap">${esc(c.connectionStatus || 'New Partner')}</span>
                                ${ratingLabel}
                            </div>
                        </div>
                        <div style="margin-top:10px;font-size:13px;color:#374151">
                            <div><strong>City / Service Areas:</strong> ${esc(c.serviceAreas || 'Pan-India')}</div>
                            <div style="margin-top:4px"><strong>Available Venues:</strong> <span class="badge">${Number(c.availableVenuesCount || 0)} Venues</span></div>
                        </div>
                        <p class="sub" style="margin:10px 0 8px;font-size:12.5px">${esc(c.aboutUs || '')}</p>
                        <div style="display:flex;flex-wrap:wrap;gap:6px">${specsHtml}</div>
                    </div>
                    <div class="card-actions" style="display:flex;gap:8px;flex-wrap:wrap;margin-top:6px">
                        <button type="button" class="button secondary ev-view-profile-btn" data-idx="${idx}" style="flex:1;min-width:110px">View Profile</button>
                        <button type="button" class="button ev-request-mgmt-btn" data-idx="${idx}" style="flex:1;min-width:155px">Request Event Management</button>
                    </div>
                </article>
            `;
        }).join('');

        grid.querySelectorAll('.ev-view-profile-btn').forEach((btn) => {
            btn.addEventListener('click', () => {
                const company = state.companies[Number(btn.dataset.idx)];
                if (company) openCompanyProfileModal(company);
            });
        });

        grid.querySelectorAll('.ev-enquire-venue-btn').forEach((btn) => {
            btn.addEventListener('click', () => {
                const company = state.companies[Number(btn.dataset.idx)];
                if (company) openEnquiryModal(company, 'Venue Booking Only');
            });
        });
        grid.querySelectorAll('.ev-request-mgmt-btn').forEach((btn) => {
            btn.addEventListener('click', () => {
                const company = state.companies[Number(btn.dataset.idx)];
                if (company) openEnquiryModal(company, 'Full Event Management');
            });
        });
    }

    async function loadPromoVideosForAttachment() {
        const box = $('#evPromoVideosAttachList');
        if (!box) return;
        try {
            const videos = await apiFetch('/videos');
            state.promoVideos = Array.isArray(videos) ? videos : [];
            if (!state.promoVideos.length) {
                box.innerHTML = '<div class="muted" style="font-size:12px">No promotional videos uploaded yet. You can add them under Promotional Videos in the sidebar.</div>';
                return;
            }
            box.innerHTML = state.promoVideos.map((v, idx) => `
                <label style="display:flex;align-items:center;gap:8px;font-size:12.5px;padding:4px 6px;border-radius:6px;background:#fff;border:1px solid #e5e7eb;cursor:pointer">
                    <input type="checkbox" name="attachedPromoVideoIdx" value="${idx}">
                    <span><strong>${esc(v.title)}</strong> <span class="muted">(${esc(v.category || 'Brand Promo')})</span></span>
                </label>
            `).join('');
        } catch (err) {
            box.innerHTML = `<div class="muted" style="font-size:12px">Could not load promotional videos: ${esc(err.message)}</div>`;
        }
    }

    function syncVenueDropdownVisibility() {
        const wrap = $('#evVenueSelectWrap');
        const selected = document.querySelector('#evEnquiryForm input[name="serviceType"]:checked')?.value || '';
        if (wrap) {
            wrap.hidden = !(selected === 'Venue Booking Only' || selected === 'Both (Venue + Event Management)');
        }
    }

    function closeCompanyProfileModal() {
        const m = $('#evCompanyProfileModal');
        if (m) m.hidden = true;
    }

    function openCompanyProfileModal(company) {
        state.selectedCompany = company;
        $('#evProfModalName').textContent = company.company_name;
        const ratingStr = Number(company.ratingCount || 0) > 0
            ? `★ ${Number(company.averageRating).toFixed(1)} (${company.ratingCount} reviews)`
            : '★ New Partner';
        $('#evProfModalSub').textContent = `${company.serviceAreas || 'Pan-India'} · ${ratingStr} · ${company.connectionStatus || 'New Partner'}`;

        const venuesHtml = (company.listedVenues || []).length
            ? `<div style="display:grid;gap:6px;margin-top:6px">${company.listedVenues.map((v) => `
                <div style="padding:8px 10px;border:1px solid #e5e7eb;border-radius:10px;background:#f9fafb;display:flex;justify-content:space-between;flex-wrap:wrap;gap:6px">
                    <div><strong>${esc(v.venueName)}</strong> <span class="muted">(${esc(v.venueCategory || 'Venue')})</span><div class="muted" style="font-size:12px">${esc(v.areaLocality ? v.areaLocality + ', ' : '')}${esc(v.city || '')}</div></div>
                    <div style="text-align:right;font-size:12px"><div>Cap: ${esc(v.maxCapacity || 'N/A')}</div><div>${v.pricePerDay ? '₹' + Number(v.pricePerDay).toLocaleString('en-IN') + '/day' : ''}</div></div>
                </div>`).join('')}</div>`
            : '<div class="muted" style="font-size:12.5px">No specific venues listed yet — custom venue sourcing available.</div>';

        const reviewsHtml = (company.recentReviews || []).length
            ? `<div style="display:grid;gap:6px;margin-top:6px">${company.recentReviews.map((r) => `
                <div style="padding:8px 10px;border:1px solid #fde68a;border-radius:10px;background:#fffbeb">
                    <strong>${esc(r.brandName)}</strong> · <span style="color:#b45309">${'★'.repeat(r.rating)}${'☆'.repeat(5 - r.rating)} (${r.rating}/5)</span>
                    ${r.feedback ? `<div class="muted" style="font-size:12px;margin-top:2px">${esc(r.feedback)}</div>` : ''}
                </div>`).join('')}</div>`
            : '<div class="muted" style="font-size:12.5px">No brand reviews yet.</div>';

        const budgetText = (company.budgetMin || company.budgetMax)
            ? `₹${Number(company.budgetMin || 0).toLocaleString('en-IN')} – ₹${Number(company.budgetMax || 0).toLocaleString('en-IN')}`
            : 'Custom / On Enquiry';

        $('#evProfModalBody').innerHTML = `
            <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:10px;padding:12px;border-radius:12px;background:#f9fafb;border:1px solid #e5e7eb">
                <div><strong>Official Email:</strong><br>${esc(company.company_email)}</div>
                <div><strong>Phone Number:</strong><br>${esc(company.company_phone || 'Not provided')}</div>
                <div><strong>City / Service Areas:</strong><br>${esc(company.serviceAreas || 'Pan-India')}</div>
                <div><strong>Typical Budget Range:</strong><br>${esc(budgetText)}</div>
                ${company.address ? `<div style="grid-column:1/-1"><strong>Office Address:</strong><br>${esc(company.address)}</div>` : ''}
                ${company.website ? `<div><strong>Website:</strong><br><a href="${esc(company.website)}" target="_blank" rel="noopener noreferrer">${esc(company.website)}</a></div>` : ''}
                ${company.socialLinks ? `<div><strong>Social Links:</strong><br>${esc(company.socialLinks)}</div>` : ''}
            </div>
            <div>
                <strong>About Company</strong>
                <p class="sub" style="margin:4px 0 0">${esc(company.aboutUs || '')}</p>
                ${company.bio ? `<p class="muted" style="margin:4px 0 0;font-size:12.5px">${esc(company.bio)}</p>` : ''}
            </div>
            <div>
                <strong>Specialties</strong>
                <div style="display:flex;flex-wrap:wrap;gap:6px;margin-top:6px">${(company.specialties || []).map((s) => `<span class="badge">${esc(s)}</span>`).join('')}</div>
            </div>
            <div>
                <strong>Available Venues (${Number(company.availableVenuesCount || 0)})</strong>
                ${venuesHtml}
            </div>
            <div>
                <strong>Brand Ratings &amp; Feedback</strong>
                ${reviewsHtml}
            </div>
        `;

        $('#evProfEnquireVenueBtn').onclick = () => { closeCompanyProfileModal(); openEnquiryModal(company, 'Venue Booking Only'); };
        $('#evProfRequestMgmtBtn').onclick = () => { closeCompanyProfileModal(); openEnquiryModal(company, 'Full Event Management'); };
        $('#evCompanyProfileModal').hidden = false;
    }

    function openEnquiryModal(company, defaultServiceType) {
        state.selectedCompany = company;
        const modal = $('#evEnquiryModal');
        const form = $('#evEnquiryForm');
        if (!modal || !form) return;

        form.reset();
        $('#evFormStatus').textContent = '';
        if ($('#evCustomEventTypeWrap')) $('#evCustomEventTypeWrap').hidden = true;
        if ($('#evCustomEventTypeInput')) $('#evCustomEventTypeInput').value = '';

        const now = new Date();
        const todayStr = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
        const nowTimeStr = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`;
        const startDateEl = form.elements.startDate;
        const endDateEl = form.elements.endDate;
        const startTimeEl = form.elements.startTime;
        const endTimeEl = form.elements.endTime;

        const build12HrSlots = () => {
            const slots = [];
            for (let h = 0; h < 24; h++) {
                for (const m of [0, 30]) {
                    const val = `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}`;
                    const ampm = h >= 12 ? 'PM' : 'AM';
                    const h12 = h % 12 === 0 ? 12 : h % 12;
                    const label = `${h12}:${String(m).padStart(2, '0')} ${ampm}`;
                    slots.push({ val, label });
                }
            }
            return slots;
        };
        const startTimeCustomEl = $('#evFormStartTimeCustom');
        const endTimeCustomEl = $('#evFormEndTimeCustom');

        const populateTimeSelect = (sel, defaultVal) => {
            if (!sel) return;
            const prev = sel.value || defaultVal;
            sel.innerHTML = build12HrSlots().map(s => `<option value="${s.val}">${s.label}</option>`).join('')
                + '<option value="__CUSTOM__">Custom (Enter manually)...</option>';
            if ([...sel.options].some(o => o.value === prev)) sel.value = prev;
        };
        populateTimeSelect(startTimeEl, '10:00');
        populateTimeSelect(endTimeEl, '18:00');
        if (startTimeCustomEl) startTimeCustomEl.hidden = true;
        if (endTimeCustomEl) endTimeCustomEl.hidden = true;

        const getEffectiveTime = (sel, customInp) => {
            if (!sel) return '';
            return sel.value === '__CUSTOM__' ? (customInp?.value || '') : sel.value;
        };

        const syncTimeConstraints = () => {
            const cur = new Date();
            const curDate = `${cur.getFullYear()}-${String(cur.getMonth() + 1).padStart(2, '0')}-${String(cur.getDate()).padStart(2, '0')}`;
            const curTime = `${String(cur.getHours()).padStart(2, '0')}:${String(cur.getMinutes()).padStart(2, '0')}`;
            if (startTimeEl) {
                const isCustom = startTimeEl.value === '__CUSTOM__';
                if (startTimeCustomEl) {
                    startTimeCustomEl.hidden = !isCustom;
                    startTimeCustomEl.required = isCustom;
                    if (isCustom) {
                        if (startDateEl?.value === curDate) {
                            startTimeCustomEl.min = curTime;
                            if (!startTimeCustomEl.value || startTimeCustomEl.value < curTime) startTimeCustomEl.value = curTime;
                        } else {
                            startTimeCustomEl.removeAttribute('min');
                            if (!startTimeCustomEl.value) startTimeCustomEl.value = '10:00';
                        }
                    }
                }
                const isToday = startDateEl?.value === curDate;
                [...startTimeEl.options].forEach((opt) => {
                    if (opt.value === '__CUSTOM__') { opt.disabled = false; return; }
                    opt.disabled = isToday && opt.value <= curTime;
                });
                if (!isCustom && startTimeEl.selectedOptions[0]?.disabled) {
                    const firstValid = [...startTimeEl.options].find((o) => !o.disabled && o.value !== '__CUSTOM__');
                    if (firstValid) startTimeEl.value = firstValid.value;
                }
                startTimeEl._ewSyncLabel?.();
            }
            if (endTimeEl) {
                const isCustomEnd = endTimeEl.value === '__CUSTOM__';
                const effStart = getEffectiveTime(startTimeEl, startTimeCustomEl);
                const isEndToday = endDateEl?.value === curDate;
                const sameDay = startDateEl?.value && endDateEl?.value && startDateEl.value === endDateEl.value;
                const minEnd = sameDay && effStart
                    ? (isEndToday && curTime > effStart ? curTime : effStart)
                    : (isEndToday ? curTime : '');
                if (endTimeCustomEl) {
                    endTimeCustomEl.hidden = !isCustomEnd;
                    endTimeCustomEl.required = isCustomEnd;
                    if (isCustomEnd) {
                        if (minEnd) {
                            endTimeCustomEl.min = minEnd;
                            if (!endTimeCustomEl.value || endTimeCustomEl.value < minEnd) endTimeCustomEl.value = minEnd;
                        } else {
                            endTimeCustomEl.removeAttribute('min');
                            if (!endTimeCustomEl.value) endTimeCustomEl.value = '18:00';
                        }
                    }
                }
                [...endTimeEl.options].forEach((opt) => {
                    if (opt.value === '__CUSTOM__') { opt.disabled = false; return; }
                    opt.disabled = Boolean(minEnd && opt.value <= minEnd);
                });
                if (!isCustomEnd && endTimeEl.selectedOptions[0]?.disabled) {
                    const firstValid = [...endTimeEl.options].find((o) => !o.disabled && o.value !== '__CUSTOM__');
                    if (firstValid) endTimeEl.value = firstValid.value;
                }
                endTimeEl._ewSyncLabel?.();
            }
        };
        if (startTimeCustomEl) startTimeCustomEl.onchange = syncTimeConstraints;
        if (endTimeCustomEl) endTimeCustomEl.onchange = syncTimeConstraints;

        if (startDateEl) {
            startDateEl.min = todayStr;
            if (!startDateEl.value || startDateEl.value < todayStr) startDateEl.value = todayStr;
            startDateEl.onchange = () => {
                if (startDateEl.value && startDateEl.value < todayStr) startDateEl.value = todayStr;
                if (endDateEl) {
                    endDateEl.min = startDateEl.value || todayStr;
                    if (endDateEl.value && endDateEl.value < endDateEl.min) endDateEl.value = endDateEl.min;
                }
                syncTimeConstraints();
            };
        }
        if (endDateEl) {
            endDateEl.min = startDateEl?.value || todayStr;
            if (!endDateEl.value || endDateEl.value < endDateEl.min) endDateEl.value = endDateEl.min;
            endDateEl.onchange = syncTimeConstraints;
        }
        if (startTimeEl) startTimeEl.onchange = syncTimeConstraints;
        if (endTimeEl) endTimeEl.onchange = syncTimeConstraints;

        const attachScrollableTimePicker = (sel) => {
            if (!sel || sel.dataset.ewScrollEnhanced) return;
            sel.dataset.ewScrollEnhanced = '1';
            const wrap = document.createElement('div');
            wrap.style.cssText = 'position:relative;width:100%;';
            sel.parentNode.insertBefore(wrap, sel);
            wrap.appendChild(sel);

            // Hide native select visually but keep it in layout for native form validation
            sel.style.cssText = 'position:absolute;inset:0;opacity:0;pointer-events:none;width:100%;height:100%;';

            const trigger = document.createElement('button');
            trigger.type = 'button';
            trigger.className = 'ew-time-scroll-trigger';
            trigger.style.cssText = 'width:100%;display:flex;align-items:center;justify-content:space-between;gap:8px;padding:10px 12px;border:1px solid #d6d3d1;border-radius:10px;background:#fff;color:#111827;font-family:inherit;font-size:14px;cursor:pointer;text-align:left;';
            const labelSpan = document.createElement('span');
            const iconSpan = document.createElement('span');
            iconSpan.textContent = '🕒 ▾';
            iconSpan.style.cssText = 'font-size:12px;color:#64748b;flex-shrink:0;';
            trigger.append(labelSpan, iconSpan);
            wrap.insertBefore(trigger, sel);

            const menu = document.createElement('div');
            menu.hidden = true;
            menu.style.cssText = 'position:absolute;left:0;right:0;top:calc(100% + 4px);max-height:220px;overflow-y:auto;overscroll-behavior:contain;background:#fff;border:1px solid #cbd5e1;border-radius:10px;box-shadow:0 12px 28px rgba(15,23,42,.14);padding:4px;z-index:60;';
            wrap.appendChild(menu);

            const syncTriggerLabel = () => {
                const opt = sel.selectedOptions[0] || sel.options[sel.selectedIndex];
                labelSpan.textContent = opt ? opt.textContent : 'Select time';
            };

            const renderMenu = () => {
                menu.innerHTML = '';
                [...sel.options].forEach((opt) => {
                    const item = document.createElement('button');
                    item.type = 'button';
                    item.textContent = opt.textContent;
                    item.disabled = opt.disabled;
                    const isSel = opt.value === sel.value;
                    item.style.cssText = `display:block;width:100%;text-align:left;padding:8px 10px;border:none;border-radius:7px;font-family:inherit;font-size:13.5px;cursor:${opt.disabled ? 'not-allowed' : 'pointer'};background:${isSel ? '#be123c' : 'transparent'};color:${opt.disabled ? '#94a3b8' : (isSel ? '#ffffff' : '#0f172a')};font-weight:${isSel ? '700' : '500'};`;
                    item.addEventListener('click', () => {
                        if (opt.disabled) return;
                        sel.value = opt.value;
                        sel.dispatchEvent(new Event('change', { bubbles: true }));
                        syncTriggerLabel();
                        menu.hidden = true;
                    });
                    menu.appendChild(item);
                });
                const activeBtn = menu.querySelector('button[style*="background:#be123c"]');
                if (activeBtn) activeBtn.scrollIntoView({ block: 'nearest' });
            };

            trigger.addEventListener('click', (e) => {
                e.stopPropagation();
                const willOpen = menu.hidden;
                document.querySelectorAll('.ew-time-scroll-menu-open').forEach((m) => {
                    m.hidden = true;
                    m.classList.remove('ew-time-scroll-menu-open');
                });
                if (willOpen) {
                    renderMenu();
                    menu.hidden = false;
                    menu.classList.add('ew-time-scroll-menu-open');
                }
            });

            // Allow mouse-wheel scrolling directly over the trigger to step through enabled times
            trigger.addEventListener('wheel', (e) => {
                e.preventDefault();
                const enabled = [...sel.options].filter((o) => !o.disabled && o.value !== '__CUSTOM__');
                if (!enabled.length) return;
                const curIdx = Math.max(0, enabled.findIndex((o) => o.value === sel.value));
                const nextIdx = Math.min(enabled.length - 1, Math.max(0, curIdx + (e.deltaY > 0 ? 1 : -1)));
                sel.value = enabled[nextIdx].value;
                sel.dispatchEvent(new Event('change', { bubbles: true }));
                syncTriggerLabel();
            }, { passive: false });

            document.addEventListener('click', (e) => {
                if (!wrap.contains(e.target)) {
                    menu.hidden = true;
                    menu.classList.remove('ew-time-scroll-menu-open');
                }
            });

            sel._ewSyncLabel = syncTriggerLabel;
            sel.addEventListener('change', syncTriggerLabel);
            syncTriggerLabel();
        };

        attachScrollableTimePicker(startTimeEl);
        attachScrollableTimePicker(endTimeEl);
        if (endTimeEl) endTimeEl.onchange = syncTimeConstraints;
        syncTimeConstraints();

        // Pre-fill ONLY the modal header & hidden inputs; NEVER alter the right-side Brand workspace sidebar
        $('#evModalCompanyName').textContent = company.company_name;
        $('#evModalCompanyEmail').textContent = `${company.company_email}${company.company_phone ? ' · ' + company.company_phone : ''}${company.serviceAreas ? ' · ' + company.serviceAreas : ''}`;
        $('#evFormCompanyName').value = company.company_name;
        $('#evFormCompanyEmail').value = company.company_email;

        if (company.city && $('#evFormPlaceLocality')) {
            $('#evFormPlaceLocality').value = company.area ? `${company.area}, ${company.city}` : company.city;
        }

        const radio = form.querySelector(`input[name="serviceType"][value="${defaultServiceType}"]`);
        if (radio) radio.checked = true;

        const venueSelect = $('#evListedVenueSelect');
        if (venueSelect) {
            const venues = Array.isArray(company.listedVenues) ? company.listedVenues : [];
            venueSelect.innerHTML = '<option value="">Specify preferred locality below instead</option>' +
                venues.map((v) => {
                    const label = `${v.venueName}${v.areaLocality ? ' — ' + v.areaLocality : ''}${v.city ? ', ' + v.city : ''}${v.maxCapacity ? ' (Cap: ' + v.maxCapacity + ')' : ''}`;
                    return `<option value="${esc(v.venueName)}">${esc(label)}</option>`;
                }).join('');
        }

        syncVenueDropdownVisibility();
        loadPromoVideosForAttachment();
        modal.hidden = false;
    }

    function closeEnquiryModal() {
        const modal = $('#evEnquiryModal');
        if (modal) modal.hidden = true;
    }

    async function loadEnquiries() {
        const listEl = $('#evMyEnquiriesList');
        try {
            const rows = await apiFetch('/events-venues/enquiries');
            state.enquiries = Array.isArray(rows) ? rows : [];
            updateEnquiryCounts(state.enquiries.length);
            renderTrackingTable();
            if (!listEl) return;

            if (!state.enquiries.length) {
                listEl.innerHTML = '<div class="empty">No Event &amp; Venue enquiries submitted yet. Discover Event Management Companies to send your first enquiry!</div>';
                return;
            }

            listEl.innerHTML = state.enquiries.map((e) => {
                const status = e.status || 'Enquiry Sent';
                const statusUpper = status.toUpperCase();
                let badgeStyle = 'background:#e0f2fe;color:#0369a1;';
                if (statusUpper.includes('QUOTE') || statusUpper.includes('NEGOTIAT')) badgeStyle = 'background:#fef3c7;color:#92400e;';
                else if (statusUpper.includes('APPROVED') || statusUpper.includes('ACCEPTED')) badgeStyle = 'background:#dcfce7;color:#166534;';
                else if (statusUpper.includes('DECLINED')) badgeStyle = 'background:#fee2e2;color:#991b1b;';

                const dates = e.startDate ? `${e.startDate}${e.endDate && e.endDate !== e.startDate ? ' to ' + e.endDate : ''}` : 'TBD';
                const timing = e.startTime ? `${e.startTime}${e.endTime ? ' – ' + e.endTime : ''}` : 'TBD';
                const isWaitingForCompany = statusUpper === 'ENQUIRY SENT';
                const canPay = statusUpper === 'APPROVED' || statusUpper === 'QUOTE RECEIVED' || statusUpper === 'QUOTE_SENT' || statusUpper === 'ACCEPTED';
                const basePayAmount = Number(e.quoteAmount || e.budgetAmount || 0);
                const payPlan = (!isWaitingForCompany && canPay && basePayAmount > 0 && window.EWBrandRazorpay)
                    ? window.EWBrandRazorpay.resolvePaymentPlan({
                        totalBaseAmount: basePayAmount,
                        paymentTerms: e.additionalNotes || e.quoteNotes || '',
                        paymentSchedule: e.rateUnit || ''
                    }, 0.18)
                    : null;
                const quoteHtml = e.quoteAmount || e.quoteNotes
                    ? `<div style="margin-top:8px;padding:10px;border-radius:10px;background:#fffbeb;border:1px solid #fde68a;font-size:13px">
                        ${e.quoteAmount ? `<strong>Quote:</strong> ${esc(e.currency || 'INR')} ${Number(e.quoteAmount).toLocaleString('en-IN')} (${esc(e.quoteUnit || e.rateUnit || 'Full Event')})` : ''}
                        ${e.quoteNotes ? `<div class="muted" style="margin-top:4px">${esc(e.quoteNotes)}</div>` : ''}
                       </div>`
                    : '';
                const videosHtml = (e.attachedPromoVideos || []).length
                    ? `<div style="margin-top:6px;font-size:12px"><strong>Attached Promo Videos:</strong> ${e.attachedPromoVideos.map((v) => esc(v.title)).join(', ')}</div>`
                    : '';

                return `
                    <article class="card">
                        <div class="card-top">
                            <div>
                                <div class="muted" style="font-size:11px;font-weight:700">${esc(e.enquiryCode)}</div>
                                <h3 style="margin:2px 0">${esc(e.company_name)}</h3>
                                <div class="muted" style="font-size:12px">${esc(e.company_email)} · ${esc(e.serviceType)}</div>
                            </div>
                            <span class="badge" style="${badgeStyle}">${esc(status)}</span>
                        </div>
                        <div style="margin-top:10px;font-size:13px;display:grid;gap:4px">
                            ${e.selectedVenueName ? `<div><strong>Selected Venue:</strong> ${esc(e.selectedVenueName)}</div>` : ''}
                            <div><strong>Place / Locality:</strong> ${esc(e.placeLocality || 'TBD')}</div>
                            <div><strong>Dates &amp; Timing:</strong> ${esc(dates)} · ${esc(timing)}${e.setupBufferHours ? ` (Buffer: ${esc(e.setupBufferHours)})` : ''}</div>
                            <div><strong>Target Budget:</strong> ${e.budgetAmount ? `${esc(e.currency || 'INR')} ${Number(e.budgetAmount).toLocaleString('en-IN')} (${esc(e.rateUnit || 'Full Event')})` : 'On Enquiry'}${e.expectedGuests ? ` · ${esc(e.expectedGuests)} Guests` : ''}</div>
                            ${(e.eventTypes || []).length ? `<div style="display:flex;flex-wrap:wrap;gap:6px;align-items:center;margin-top:2px"><strong>Event Type:</strong> ${e.eventTypes.map((t) => `<span class="badge" style="background:#fff1f2;color:#991b1b;border:1px solid #fecdd3;font-size:11.5px;padding:3px 9px">${esc(t)}</span>`).join('')}</div>` : ''}
                            ${(e.supportNeeded || []).length ? `<div><strong>Support Needed:</strong> ${e.supportNeeded.map(esc).join(', ')}</div>` : ''}
                            ${videosHtml}
                            ${e.additionalNotes ? `<div class="muted" style="font-size:12px;margin-top:4px"><strong>Notes:</strong> ${esc(e.additionalNotes)}</div>` : ''}
                        </div>
                        ${quoteHtml}
                        <div class="card-actions" style="margin-top:12px;display:flex;gap:8px;flex-wrap:wrap;align-items:center">
                            ${isWaitingForCompany ? `<span class="muted" style="font-size:12.5px;font-weight:600">Awaiting Event Company confirmation</span>` : ''}
                            ${(canPay && basePayAmount > 0 && (!payPlan || !payPlan.hidePayButton)) ? `<button type="button" class="button ev-pay-rzp-btn" data-code="${esc(e.enquiryCode)}" data-title="${esc(e.company_name || 'Event Booking')}" data-base="${basePayAmount}">${esc(payPlan?.buttonLabel || `Pay ₹${Math.round(basePayAmount * 1.18).toLocaleString('en-IN')} via Razorpay`)}</button>` : ''}
                        </div>
                    </article>
                `;
            }).join('');

            listEl.querySelectorAll('.ev-pay-rzp-btn').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    const code = btn.dataset.code;
                    const baseAmount = Number(btn.dataset.base || 0);
                    const title = btn.dataset.title || 'Event Booking';
                    btn.disabled = true;
                    try {
                        if (typeof window.initiateBrandRazorpayPayment === 'function') {
                            await window.initiateBrandRazorpayPayment({
                                moduleName: 'Events',
                                referenceId: code,
                                installmentLabel: 'Full Payment (100%)',
                                baseAmount,
                                gstRate: 0.18,
                                buttonEl: btn,
                                metadata: { enquiryCode: code, eventCompany: title },
                                onSuccess: async () => {
                                    await apiFetch(`/events-venues/enquiries/${encodeURIComponent(code)}/approve`, { method: 'POST' }).catch(() => {});
                                    await loadEnquiries();
                                }
                            });
                        } else {
                            await apiFetch(`/events-venues/enquiries/${encodeURIComponent(code)}/approve`, { method: 'POST' });
                            await loadEnquiries();
                        }
                    } catch (err) {
                        if (!(err && err.cancelled)) alert(err.message || 'Payment failed');
                        btn.disabled = false;
                    }
                });
            });
        } catch (err) {
            if (listEl) listEl.innerHTML = `<div class="empty">Could not load enquiries: ${esc(err.message)}</div>`;
        }
    }

    function updateStatusFilterPills() {
        document.querySelectorAll('.ev-status-pill').forEach((btn) => {
            const active = (btn.dataset.status || '') === state.statusFilter;
            btn.className = 'ev-status-pill ' + (active ? 'button' : 'button secondary');
        });
    }

    function renderTrackingTable() {
        const tbody = $('#evTrackingTableBody');
        if (!tbody) return;
        const filterVal = (state.statusFilter || '').toLowerCase();
        const filtered = state.enquiries.filter((e) => {
            if (!filterVal) return true;
            const st = String(e.status || '').trim().toLowerCase();
            if (filterVal === 'booked') return st === 'booked' || st === 'booking approved' || st === 'accepted';
            if (filterVal === 'quote received') return st === 'quote received' || st === 'negotiating' || st === 'negotiation requested';
            if (filterVal === 'cancelled') return st === 'cancelled' || st === 'declined';
            return st === filterVal;
        });

        if (!filtered.length) {
            tbody.innerHTML = '<tr><td colspan="8" style="padding:16px;text-align:center;color:#6b7280">No enquiries match this status filter yet.</td></tr>';
            return;
        }

        tbody.innerHTML = filtered.map((e) => {
            const st = e.status || 'Enquiry Sent';
            const stUpper = st.toUpperCase();
            let badgeStyle = 'background:#e0f2fe;color:#0369a1;';
            if (stUpper.includes('QUOTE') || stUpper.includes('NEGOTIAT')) badgeStyle = 'background:#fef3c7;color:#92400e;';
            else if (stUpper === 'BOOKED' || stUpper === 'BOOKING APPROVED' || stUpper === 'COMPLETED' || stUpper === 'ACCEPTED') badgeStyle = 'background:#dcfce7;color:#166534;';
            else if (stUpper === 'CANCELLED' || stUpper === 'DECLINED') badgeStyle = 'background:#fee2e2;color:#991b1b;';

            const ratingText = Number(e.companyRatingCount || 0) > 0
                ? `★ ${Number(e.companyAverageRating).toFixed(1)} (${e.companyRatingCount})`
                : '★ New';
            const dates = e.startDate ? `${e.startDate}${e.endDate && e.endDate !== e.startDate ? ' → ' + e.endDate : ''}` : 'TBD';
            const timing = e.startTime ? `${e.startTime}${e.endTime ? ' – ' + e.endTime : ''}` : 'TBD';
            const budgetStr = e.budgetAmount
                ? `${esc(e.currency || 'INR')} ${Number(e.budgetAmount).toLocaleString('en-IN')} (${esc(e.rateUnit || 'Full Event')})`
                : 'On Enquiry';
            const quoteStr = e.quoteAmount
                ? `<div style="margin-top:3px;color:#047857;font-weight:700">Quote: ${esc(e.currency || 'INR')} ${Number(e.quoteAmount).toLocaleString('en-IN')} (${esc(e.quoteUnit || e.rateUnit || 'Full Event')})</div>`
                : '';
            const acceptBtn = stUpper === 'QUOTE RECEIVED'
                ? `<button type="button" class="button ev-tbl-accept-quote" data-code="${esc(e.enquiryCode)}" style="padding:5px 10px;font-size:11.5px">Accept Quote</button>`
                : '';
            const completeBtn = (stUpper === 'BOOKED' || stUpper === 'BOOKING APPROVED' || stUpper === 'ACCEPTED')
                ? `<button type="button" class="button ev-tbl-complete" data-code="${esc(e.enquiryCode)}" style="padding:5px 10px;font-size:11.5px">Mark Completed</button>`
                : '';
            const cancelBtn = (stUpper !== 'COMPLETED' && stUpper !== 'CANCELLED' && stUpper !== 'DECLINED')
                ? `<button type="button" class="button secondary ev-tbl-cancel" data-code="${esc(e.enquiryCode)}" style="padding:5px 10px;font-size:11.5px;color:#b91c1c;border-color:#fecaca">Cancel</button>`
                : '';
            const actionRowHtml = (acceptBtn || completeBtn || cancelBtn)
                ? `<div style="margin-top:6px;display:flex;gap:5px;flex-wrap:wrap">${acceptBtn}${completeBtn}${cancelBtn}</div>`
                : '';

            const supportBadges = (e.supportNeeded || []).map((s) =>
                `<span class="badge" style="font-size:10.5px;background:#f3f4f6;color:#374151;margin:2px 2px 0 0">${esc(s)}</span>`
            ).join('');
            const videoLinks = (e.attachedPromoVideos || []).map((v) =>
                `<div style="margin-top:3px"><a href="${esc(v.videoUrl)}" target="_blank" rel="noopener noreferrer" style="color:#be123c;font-size:11.5px;font-weight:600">🎬 ${esc(v.title)}</a></div>`
            ).join('');

            let ratingCell = '<span class="muted" style="font-size:12px">Available after completion</span>';
            if (stUpper === 'COMPLETED') {
                if (e.rating) {
                    ratingCell = `<div style="font-weight:700;color:#b45309">${'★'.repeat(e.rating)}${'☆'.repeat(5 - e.rating)} (${e.rating}/5)</div>`
                        + (e.feedback ? `<div class="muted" style="font-size:11.5px;margin-top:2px">${esc(e.feedback)}</div>` : '');
                } else {
                    ratingCell = `<button type="button" class="button ev-tbl-rate-btn" data-code="${esc(e.enquiryCode)}" data-company="${esc(e.company_name)}" style="padding:5px 10px;font-size:11.5px">★ Rate &amp; Review</button>`;
                }
            }

            return `
                <tr style="border-bottom:1px solid #f3f4f6;vertical-align:top">
                    <td style="padding:10px 8px;white-space:nowrap">
                        <strong>${esc(e.enquiryCode)}</strong>
                        <div><button type="button" class="button secondary ev-copy-code" data-code="${esc(e.enquiryCode)}" style="padding:2px 7px;font-size:10.5px;margin-top:4px">Copy</button></div>
                    </td>
                    <td style="padding:10px 8px">
                        <div><strong>${esc(e.company_name)}</strong></div>
                        <div class="muted" style="font-size:11.5px">${esc(e.company_city || e.placeLocality || 'Pan-India')}</div>
                        <div style="font-size:11.5px;color:#b45309;font-weight:600;margin-top:2px">${esc(ratingText)}</div>
                    </td>
                    <td style="padding:10px 8px">
                        <div><strong>${esc(e.serviceType)}</strong></div>
                        ${(e.eventTypes || []).length ? `<div class="muted" style="font-size:11.5px">${e.eventTypes.map(esc).join(', ')}</div>` : ''}
                        <div style="font-size:11.5px;margin-top:2px">${esc(e.selectedVenueName ? e.selectedVenueName + ' · ' : '')}${esc(e.placeLocality || '')}</div>
                    </td>
                    <td style="padding:10px 8px;white-space:nowrap">
                        <div>${esc(dates)}</div>
                        <div class="muted" style="font-size:11.5px">${esc(timing)}</div>
                    </td>
                    <td style="padding:10px 8px">
                        <div style="font-size:12px">Budget: ${budgetStr}</div>
                        ${quoteStr}
                        ${actionRowHtml}
                    </td>
                    <td style="padding:10px 8px;max-width:220px">
                        <div>${supportBadges || '<span class="muted" style="font-size:11.5px">—</span>'}</div>
                        ${videoLinks}
                    </td>
                    <td style="padding:10px 8px"><span class="badge" style="${badgeStyle}">${esc(st)}</span></td>
                    <td style="padding:10px 8px">${ratingCell}</td>
                </tr>
            `;
        }).join('');

        tbody.querySelectorAll('.ev-copy-code').forEach((btn) => {
            btn.addEventListener('click', () => {
                navigator.clipboard?.writeText(btn.dataset.code || '').then(() => {
                    btn.textContent = 'Copied ✓';
                    setTimeout(() => { btn.textContent = 'Copy'; }, 1500);
                }).catch(() => {});
            });
        });

        tbody.querySelectorAll('.ev-tbl-accept-quote').forEach((btn) => {
            btn.addEventListener('click', async () => {
                btn.disabled = true;
                btn.textContent = 'Booking...';
                try {
                    await apiFetch(`/events-venues/enquiries/${encodeURIComponent(btn.dataset.code)}/approve`, { method: 'POST' });
                    await loadEnquiries();
                } catch (err) {
                    alert(err.message);
                    btn.disabled = false;
                    btn.textContent = 'Accept Quote';
                }
            });
        });

        tbody.querySelectorAll('.ev-tbl-complete').forEach((btn) => {
            btn.addEventListener('click', async () => {
                btn.disabled = true;
                btn.textContent = 'Completing...';
                try {
                    await apiFetch(`/events-venues/enquiries/${encodeURIComponent(btn.dataset.code)}/complete`, { method: 'POST' });
                    await loadEnquiries();
                } catch (err) {
                    alert(err.message);
                    btn.disabled = false;
                    btn.textContent = 'Mark Completed';
                }
            });
        });

        tbody.querySelectorAll('.ev-tbl-cancel').forEach((btn) => {
            btn.addEventListener('click', async () => {
                if (!window.confirm(`Cancel enquiry ${btn.dataset.code}?`)) return;
                btn.disabled = true;
                btn.textContent = 'Cancelling...';
                try {
                    await apiFetch(`/events-venues/enquiries/${encodeURIComponent(btn.dataset.code)}/cancel`, { method: 'POST' });
                    await loadEnquiries();
                } catch (err) {
                    alert(err.message);
                    btn.disabled = false;
                    btn.textContent = 'Cancel';
                }
            });
        });

        tbody.querySelectorAll('.ev-tbl-rate-btn').forEach((btn) => {
            btn.addEventListener('click', () => {
                openRateModal(btn.dataset.code, btn.dataset.company);
            });
        });
    }

    function setStarRatingUI(val) {
        $('#evRateValue').value = String(val);
        document.querySelectorAll('#evRateStars .ev-star-btn').forEach((b) => {
            const star = Number(b.dataset.star);
            b.style.color = star <= val ? '#f59e0b' : '#d1d5db';
        });
    }

    function openRateModal(enquiryCode, companyName) {
        $('#evRateEnquiryCode').value = enquiryCode;
        $('#evRateModalSub').textContent = `${companyName} · ${enquiryCode}`;
        $('#evRateFeedback').value = '';
        $('#evRateStatus').textContent = '';
        setStarRatingUI(5);
        $('#evRateModal').hidden = false;
    }

    function closeRateModal() {
        const m = $('#evRateModal');
        if (m) m.hidden = true;
    }

    function updateEnquiryCounts(count) {
        ['#sidebarEventVenueCount', '#ovEventVenueCount', '#evTabEnqCount'].forEach((sel) => {
            const el = $(sel);
            if (el) el.textContent = String(count);
        });
    }

    function bindEvents() {
        $('#evTabDiscoverBtn')?.addEventListener('click', () => switchTab('discover'));
        $('#evTabEnquiriesBtn')?.addEventListener('click', () => switchTab('enquiries'));
        $('#evRefreshEnquiriesBtn')?.addEventListener('click', () => loadEnquiries());

        $('#evSearchBtn')?.addEventListener('click', () => loadCompanies());
        let searchTimer = null;
        $('#evSearchInput')?.addEventListener('input', () => {
            clearTimeout(searchTimer);
            searchTimer = setTimeout(loadCompanies, 280);
        });
        $('#evSearchInput')?.addEventListener('search', () => {
            clearTimeout(searchTimer);
            loadCompanies();
        });
        $('#evSearchInput')?.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') {
                e.preventDefault();
                clearTimeout(searchTimer);
                loadCompanies();
            }
        });
        $('#evResetFiltersBtn')?.addEventListener('click', () => {
            if ($('#evSearchInput')) $('#evSearchInput').value = '';
            state.cityFilter = '';
            state.specFilter = '';
            updateFilterPills();
            loadCompanies();
        });

        document.querySelectorAll('.ev-city-pill').forEach((btn) => {
            btn.addEventListener('click', () => {
                state.cityFilter = btn.dataset.city || '';
                updateFilterPills();
                loadCompanies();
            });
        });
        document.querySelectorAll('.ev-spec-pill').forEach((btn) => {
            btn.addEventListener('click', () => {
                state.specFilter = btn.dataset.spec || '';
                updateFilterPills();
                loadCompanies();
            });
        });

        $('#evTableRefreshBtn')?.addEventListener('click', () => loadEnquiries());
        document.querySelectorAll('.ev-status-pill').forEach((btn) => {
            btn.addEventListener('click', () => {
                state.statusFilter = btn.dataset.status || '';
                updateStatusFilterPills();
                renderTrackingTable();
            });
        });

        document.querySelectorAll('#evRateStars .ev-star-btn').forEach((btn) => {
            btn.addEventListener('click', () => setStarRatingUI(Number(btn.dataset.star)));
        });
        $('#evRateCloseBtn')?.addEventListener('click', closeRateModal);
        $('#evRateCancelBtn')?.addEventListener('click', closeRateModal);
        $('#evRateForm')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const code = $('#evRateEnquiryCode').value;
            const rating = Number($('#evRateValue').value || 5);
            const feedback = $('#evRateFeedback').value.trim();
            const submitBtn = $('#evRateSubmitBtn');
            const statusEl = $('#evRateStatus');
            submitBtn.disabled = true;
            submitBtn.textContent = 'Saving...';
            statusEl.textContent = '';
            try {
                await apiFetch(`/events-venues/enquiries/${encodeURIComponent(code)}/rate`, {
                    method: 'POST',
                    body: JSON.stringify({ rating, feedback })
                });
                closeRateModal();
                await Promise.all([loadEnquiries(), loadCompanies()]);
            } catch (err) {
                statusEl.textContent = err.message;
            } finally {
                submitBtn.disabled = false;
                submitBtn.textContent = 'Submit Rating';
            }
        });

        $('#evModalCloseBtn')?.addEventListener('click', closeEnquiryModal);
        $('#evFormCancelBtn')?.addEventListener('click', closeEnquiryModal);
        $('#evEnquiryModal')?.addEventListener('click', (e) => {
            if (e.target.id === 'evEnquiryModal') closeEnquiryModal();
        });
        $('#evProfCloseBtn')?.addEventListener('click', closeCompanyProfileModal);
        $('#evCompanyProfileModal')?.addEventListener('click', (e) => {
            if (e.target.id === 'evCompanyProfileModal') closeCompanyProfileModal();
        });

        document.querySelectorAll('#evEnquiryForm input[name="serviceType"]').forEach((r) => {
            r.addEventListener('change', syncVenueDropdownVisibility);
        });

        $('#evEventTypeOtherChk')?.addEventListener('change', (e) => {
            const wrap = $('#evCustomEventTypeWrap');
            const inp = $('#evCustomEventTypeInput');
            if (wrap) wrap.hidden = !e.target.checked;
            if (!e.target.checked && inp) inp.value = '';
            if (e.target.checked && inp) inp.focus();
        });

        $('#evEnquiryForm')?.elements?.startDate?.addEventListener('change', (e) => {
            const endEl = $('#evEnquiryForm')?.elements?.endDate;
            if (!endEl) return;
            endEl.min = e.target.value || '';
            if (endEl.value && e.target.value && endEl.value < e.target.value) {
                endEl.value = e.target.value;
            }
        });

        $('#evEnquiryForm')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const form = e.currentTarget;
            const submitBtn = $('#evFormSubmitBtn');
            const statusEl = $('#evFormStatus');

            const now = new Date();
            const todayStr = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
            const startDateVal = form.elements.startDate.value;
            const endDateVal = form.elements.endDate.value;
            const startTimeVal = form.elements.startTime.value === '__CUSTOM__' ? ($('#evFormStartTimeCustom')?.value || '') : form.elements.startTime.value;
            const endTimeVal = form.elements.endTime.value === '__CUSTOM__' ? ($('#evFormEndTimeCustom')?.value || '') : form.elements.endTime.value;
            const nowTimeStr = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`;
            if (startDateVal && startDateVal === todayStr && startTimeVal && startTimeVal < nowTimeStr) {
                statusEl.textContent = 'Past time on today\'s date is blocked. Please choose a future Start Time.';
                return;
            }
            if (startDateVal && startDateVal < todayStr) {
                statusEl.textContent = 'Past dates are blocked. Please choose today or a future Start Date.';
                return;
            }
            if (startDateVal && endDateVal && endDateVal < startDateVal) {
                statusEl.textContent = 'End Date cannot be earlier than Start Date.';
                return;
            }
            if (startDateVal && endDateVal && startDateVal === endDateVal && startTimeVal && endTimeVal && endTimeVal <= startTimeVal) {
                statusEl.textContent = 'End Time must be later than Start Time for a single-day event.';
                return;
            }

            const checkedTypes = [...form.querySelectorAll('input[name="eventTypes"]:checked')].map((i) => i.value);
            if (!checkedTypes.length) {
                statusEl.textContent = 'Please select at least one Event type.';
                $('#evEventTypesPills')?.scrollIntoView({ behavior: 'smooth', block: 'center' });
                return;
            }
            const customOther = ($('#evCustomEventTypeInput')?.value || '').trim();
            if (checkedTypes.includes('Other') && !customOther) {
                statusEl.textContent = 'Please specify your custom event type.';
                $('#evCustomEventTypeInput')?.focus();
                return;
            }
            const eventTypes = checkedTypes.map((t) => (t === 'Other' ? customOther : t));
            const supportNeeded = [...form.querySelectorAll('input[name="supportNeeded"]:checked')].map((i) => i.value);
            const attachedPromoVideos = [...form.querySelectorAll('input[name="attachedPromoVideoIdx"]:checked')]
                .map((i) => state.promoVideos[Number(i.value)])
                .filter(Boolean)
                .map((v) => ({ title: v.title, category: v.category || 'Brand Promo', videoUrl: v.videoUrl }));

            const payload = {
                eventCompanyName: form.elements.eventCompanyName.value.trim(),
                eventCompanyEmail: form.elements.eventCompanyEmail.value.trim(),
                eventCompanyCity: state.selectedCompany?.city || '',
                serviceType: form.querySelector('input[name="serviceType"]:checked')?.value || '',
                selectedVenueName: form.elements.selectedVenueName?.value || '',
                eventTypes,
                placeLocality: form.elements.placeLocality.value.trim(),
                startDate: form.elements.startDate.value,
                endDate: form.elements.endDate.value,
                startTime: startTimeVal,
                endTime: endTimeVal,
                setupBufferHours: form.elements.setupBufferHours.value.trim(),
                expectedGuests: form.elements.expectedGuests.value ? Number(form.elements.expectedGuests.value) : null,
                budgetAmount: form.elements.budgetAmount.value ? Number(form.elements.budgetAmount.value) : null,
                currency: form.elements.currency.value,
                rateUnit: form.elements.rateUnit.value,
                supportNeeded,
                attachedPromoVideos,
                additionalNotes: form.elements.additionalNotes.value.trim()
            };

            submitBtn.disabled = true;
            submitBtn.textContent = 'Submitting...';
            statusEl.textContent = '';

            try {
                await apiFetch('/events-venues/enquiries', {
                    method: 'POST',
                    body: JSON.stringify(payload)
                });
                closeEnquiryModal();
                switchTab('enquiries');
                await loadCompanies();
            } catch (err) {
                statusEl.textContent = err.message;
            } finally {
                submitBtn.disabled = false;
                submitBtn.textContent = 'Submit Enquiry';
            }
        });
    }

    async function load() {
        updateFilterPills();
        await Promise.all([loadCompanies(), loadEnquiries()]);
    }

    bindEvents();
    // Preload enquiry count badge once brandId is ready
    setTimeout(() => {
        if (window.ewBrandPortal?.getBrandId) {
            apiFetch('/events-venues/enquiries').then((rows) => {
                if (Array.isArray(rows)) updateEnquiryCounts(rows.length);
            }).catch(() => {});
        }
    }, 1200);

    function openCreate() {
        const firstComp = (state.companies && state.companies[0]) || null;
        if (firstComp) {
            openEnquiryModal(firstComp, 'Full Event Management');
        } else {
            switchTab('discover');
            const el = document.getElementById('evCompanyList') || document.getElementById('page-events-venues');
            el?.scrollIntoView({ behavior: 'smooth', block: 'start' });
        }
    }

    window.ewEventsVenues = { load, loadCompanies, loadEnquiries, switchTab, openCreate };
})();
