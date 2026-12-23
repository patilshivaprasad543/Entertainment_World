(() => {
    'use strict';

    const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[c]));

    const money = (v) => `₹${Number(v || 0).toLocaleString('en-IN')}`;

    const formatDt = (raw) => {
        const s = String(raw || '').trim();
        if (!s) return '';
        const d = /^\d{4}-\d{2}-\d{2}$/.test(s) ? new Date(`${s}T00:00:00`) : new Date(s);
        if (Number.isNaN(d.getTime())) return s.replace('T', ' ').slice(0, 16);
        const datePart = d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
        return /T\d{2}:\d{2}/.test(s)
            ? `${datePart}, ${d.toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit', hour12: true })}`
            : datePart;
    };

    function toast(msg) {
        const el = document.getElementById('ew-toast');
        if (!el) return;
        el.textContent = msg;
        el.hidden = false;
        clearTimeout(window.__ewProModToastTimer);
        window.__ewProModToastTimer = setTimeout(() => { el.hidden = true; }, 3000);
    }

    async function api(url, options = {}) {
        const res = await fetch(url, { credentials: 'same-origin', ...options });
        if (res.status === 401) {
            window.location.href = document.body.dataset.login || '/unified-login.html';
            throw new Error('Authentication required');
        }
        const ct = res.headers.get('content-type') || '';
        const data = ct.includes('application/json') ? await res.json().catch(() => ({})) : {};
        if (!res.ok) {
            throw new Error(data?.message || data?.error || `Request failed (${res.status})`);
        }
        return data;
    }

    function setBadge(id, count, hideWhenZero = true) {
        const el = document.getElementById(id);
        if (!el) return;
        const n = Number(count || 0);
        el.textContent = String(n);
        if (hideWhenZero) el.hidden = n <= 0;
    }

    function statusBadgeClass(status) {
        const s = String(status || '').toUpperCase();
        if (['ACCEPTED', 'CONFIRMED', 'COMPLETED', 'ATTENDED', 'PAID', 'APPROVED'].includes(s)) return 'accepted';
        if (['REJECTED', 'DECLINED', 'CANCELLED', 'BLOCKED'].includes(s)) return 'rejected';
        if (['ON_HOLD', 'RESCHEDULED', 'RESCHEDULE_REQUESTED', 'REVISION_REQUESTED', 'PARTIALLY_PAID'].includes(s)) return 'shortlisted';
        return 'pending';
    }

    const state = {
        scheduleFilter: 'ALL',
        selectedDate: '',
        notifFilter: 'ALL'
    };

    function fmtLocalIso(dt) {
        return `${dt.getFullYear()}-${String(dt.getMonth() + 1).padStart(2, '0')}-${String(dt.getDate()).padStart(2, '0')}`;
    }

    function expandDatesFromText(raw) {
        if (!raw) return [];
        const s = String(raw);
        const out = new Set();
        // Match explicit ISO dates
        const isoMatches = s.match(/\d{4}-\d{2}-\d{2}/g) || [];
        // Expand "YYYY-MM-DD to YYYY-MM-DD" range if present (using local date, not UTC toISOString)
        const rangeMatch = s.match(/(\d{4}-\d{2}-\d{2})\s*(?:to|–|-)\s*(\d{4}-\d{2}-\d{2})/i);
        if (rangeMatch) {
            const start = new Date(`${rangeMatch[1]}T00:00:00`);
            const end = new Date(`${rangeMatch[2]}T00:00:00`);
            if (!Number.isNaN(start.getTime()) && !Number.isNaN(end.getTime()) && end >= start) {
                const cur = new Date(start);
                let guard = 0;
                while (cur <= end && guard < 180) {
                    out.add(fmtLocalIso(cur));
                    cur.setDate(cur.getDate() + 1);
                    guard++;
                }
            }
        }
        isoMatches.forEach((d) => out.add(d));
        return Array.from(out).sort();
    }

    function toIsoDate(raw) {
        if (!raw) return '';
        const m = String(raw).match(/(\d{4}-\d{2}-\d{2})/);
        return m ? m[1] : '';
    }

    function fmtChipDate(iso) {
        if (!iso || !/^\d{4}-\d{2}-\d{2}$/.test(iso)) return iso || '';
        const dt = new Date(`${iso}T00:00:00`);
        if (Number.isNaN(dt.getTime())) return iso;
        return dt.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
    }

    function formatDateSummary(dates) {
        const sorted = Array.from(new Set((dates || []).filter(Boolean))).sort();
        if (!sorted.length) return 'TBD';
        if (sorted.length === 1) return fmtChipDate(sorted[0]);
        if (sorted.length <= 3) return sorted.map(fmtChipDate).join(', ');
        return `${fmtChipDate(sorted[0])} – ${fmtChipDate(sorted[sorted.length - 1])} (${sorted.length} days)`;
    }

    function findMatchingApp(rawTitle, appByProject) {
        if (!rawTitle || !appByProject) return null;
        const clean = String(rawTitle).trim().toLowerCase();
        if (appByProject.has(clean)) return appByProject.get(clean);
        const stripped = clean
            .replace(/\s*\([^)]*\)\s*$/, '')
            .replace(/\s*[—–-].*$/, '')
            .trim();
        if (stripped && appByProject.has(stripped)) return appByProject.get(stripped);
        for (const [k, v] of appByProject.entries()) {
            if (typeof k === 'string' && k.length >= 3 && (clean.startsWith(k) || stripped === k)) {
                return v;
            }
        }
        return null;
    }

    function recordCoversDateTitle(records, kinds, iso, title) {
        const needle = String(title || '')
            .replace(/\s*\([^)]*\)\s*$/, '')
            .replace(/\s*[—–-].*$/, '')
            .trim()
            .toLowerCase();
        if (!needle) return false;
        return records.some((r) => {
            if (!kinds.includes(r.kind) || !r.dates.includes(iso)) return false;
            const hay = String(
                r.s?.projectTitle || r.a?.title || r.b?.eventName || r.s?.eventName || ''
            ).trim().toLowerCase();
            return hay && (hay === needle || hay.includes(needle) || needle.includes(hay));
        });
    }

    function parseAvailabilityEntryParts(availRow) {
        const rawNote = String(availRow?.note || '').trim();
        const parts = rawNote ? rawNote.split(/\s*•\s*/).map((p) => p.trim()).filter(Boolean) : [];
        const src = String(availRow?.bookingSource || '').trim().toUpperCase();
        const isBooked = Boolean(availRow?.booked) || String(availRow?.effectiveStatus || '').toUpperCase() === 'BOOKED';

        if (!parts.length) {
            if (isBooked && src === 'MOVIE') return [{ cat: 'MOVIE', tag: 'Movie Shoot', title: 'Movie Shoot (Calendar Booked)', raw: rawNote }];
            if (isBooked && src === 'EVENT') return [{ cat: 'EVENT', tag: 'Event', title: 'Event Booking (Calendar Booked)', raw: rawNote }];
            if (isBooked && src === 'BRAND') return [{ cat: 'BRAND', tag: 'Brand Booking', title: 'Brand Collaboration (Calendar Booked)', raw: rawNote }];
            return [{ cat: 'MANUAL', tag: 'Blocked', title: 'Marked Busy / Blocked', raw: rawNote }];
        }

        return parts.map((part) => {
            let m;
            if ((m = part.match(/^Booked\s*\(\s*Movie\s*Shoot\s*\)\s*:\s*(.*)$/i))) {
                return { cat: 'MOVIE', tag: 'Movie Shoot', title: m[1].trim() || 'Movie Shoot', raw: part };
            }
            if ((m = part.match(/^Booked\s*\(\s*Event\s*\)\s*:\s*(.*)$/i))) {
                return { cat: 'EVENT', tag: 'Event', title: m[1].trim() || 'Event', raw: part };
            }
            if ((m = part.match(/^Booked\s*\(\s*(Brand[^)]*)\s*\)\s*:\s*(.*)$/i))) {
                return { cat: 'BRAND', tag: m[1].trim() || 'Brand Booking', title: m[2].trim() || 'Brand Booking', raw: part };
            }
            if (/^Booked\s*\(/i.test(part)) {
                const gm = part.match(/^Booked\s*\(\s*([^)]*)\s*\)\s*:\s*(.*)$/i);
                const lbl = gm ? gm[1].trim() : 'Booking';
                const ttl = gm ? (gm[2].trim() || lbl) : part;
                if (/movie|shoot|film|casting/i.test(lbl)) return { cat: 'MOVIE', tag: lbl, title: ttl, raw: part };
                if (/event/i.test(lbl)) return { cat: 'EVENT', tag: lbl, title: ttl, raw: part };
                if (/brand|campaign/i.test(lbl)) return { cat: 'BRAND', tag: lbl, title: ttl, raw: part };
            }
            if (isBooked && src === 'MOVIE') return { cat: 'MOVIE', tag: 'Movie Shoot', title: part, raw: part };
            if (isBooked && src === 'EVENT') return { cat: 'EVENT', tag: 'Event', title: part, raw: part };
            if (isBooked && src === 'BRAND') return { cat: 'BRAND', tag: 'Brand Booking', title: part, raw: part };
            return { cat: 'MANUAL', tag: 'Blocked', title: part, raw: part };
        });
    }

    // ==================== 1. MY SCHEDULE & SHOOTS ====================
    async function loadScheduleView() {
        const root = document.getElementById('pro-schedule-root');
        if (!root) return;
        const [shoots, apps, audInv, liveAuds, evAssign, avail] = await Promise.all([
            api('/api/professional/casting/shoot-schedules').catch(() => []),
            api('/api/professional/applications').catch(() => []),
            api('/api/professional/audition-invitations').catch(() => []),
            api('/api/professional/casting/auditions').catch(() => []),
            api('/api/professional/events/assignments').catch(() => ({ bookings: [], schedules: [] })),
            api('/api/professional/availability').catch(() => [])
        ]);

        const shootList = Array.isArray(shoots) ? shoots : [];
        const allApps = Array.isArray(apps) ? apps : [];
        const shootApps = allApps.filter((a) => {
            const st = String(a.status || '').toUpperCase();
            return ['SELECTED', 'CONFIRMED', 'OFFER_SENT', 'OFFER_ACCEPTED', 'BOOKED', 'SHOOTING', 'COMPLETED', 'IN_PROGRESS'].includes(st)
                || Boolean(a.selectedShootingDates || a.shootingDates);
        });
        const appByProject = new Map();
        allApps.forEach((a) => {
            if (a.projectId != null) appByProject.set(Number(a.projectId), a);
            if (a.title) appByProject.set(String(a.title).trim().toLowerCase(), a);
        });
        const activeAuds = [...(Array.isArray(audInv) ? audInv : []), ...(Array.isArray(liveAuds) ? liveAuds : [])]
            .filter((a) => !['DECLINED', 'CANCELLED', 'REJECTED'].includes(String(a.status || '').toUpperCase()));
        const evBookings = Array.isArray(evAssign?.bookings) ? evAssign.bookings : [];
        const evScheds = Array.isArray(evAssign?.schedules) ? evAssign.schedules : [];
        const availList = Array.isArray(avail) ? avail : [];
        const availDays = availList.filter((d) => String(d.status || '').toUpperCase() === 'AVAILABLE').length;
        const blockedDays = availList.filter((d) => String(d.status || '').toUpperCase() !== 'AVAILABLE').length;
        const availByDate = new Map();
        availList.forEach((d) => {
            const iso = toIsoDate(d.date || d.availableDate || d.calendarDate);
            if (iso) availByDate.set(iso, d);
        });

        // Build categorized date sets + date-filterable records
        const movieDatesSet = new Set();
        const audDatesSet = new Set();
        const eventDatesSet = new Set();
        const brandDatesSet = new Set();
        const records = [];

        shootList.forEach((s) => {
            const iso = toIsoDate(s.scheduleDate);
            if (iso) movieDatesSet.add(iso);
            const matchApp = (s.projectId != null ? appByProject.get(Number(s.projectId)) : null)
                || (s.projectTitle ? appByProject.get(String(s.projectTitle).trim().toLowerCase()) : null);
            records.push({ kind: 'shoot', dates: iso ? [iso] : [], s, matchApp });
        });

        shootApps.forEach((a) => {
            const dates = expandDatesFromText(a.selectedShootingDates || a.shootingDates || '');
            dates.forEach((d) => movieDatesSet.add(d));
            records.push({ kind: 'shootApp', dates, a });
        });

        activeAuds.forEach((a) => {
            const iso = toIsoDate(a.auditionDate);
            if (iso) audDatesSet.add(iso);
            records.push({ kind: 'audition', dates: iso ? [iso] : [], a });
        });

        evBookings.forEach((b) => {
            const iso = toIsoDate(b.eventDate);
            if (iso) eventDatesSet.add(iso);
            records.push({ kind: 'eventBooking', dates: iso ? [iso] : [], b });
        });

        evScheds.forEach((s) => {
            const iso = toIsoDate(s.scheduleDate);
            if (iso) eventDatesSet.add(iso);
            records.push({ kind: 'eventSched', dates: iso ? [iso] : [], s });
        });

        // Sync booked / blocked calendar entries from /api/professional/availability
        // so accepted movie shoots, event bookings, brand contracts & manual blocks
        // appear in both the date chips and the filtered schedule list!
        const groupedAvail = new Map();
        availList.forEach((d) => {
            if (String(d.status || '').toUpperCase() === 'AVAILABLE') return;
            const iso = toIsoDate(d.date || d.availableDate || d.calendarDate);
            if (!iso) return;
            const parts = parseAvailabilityEntryParts(d);
            parts.forEach((p) => {
                if (p.cat === 'MOVIE') {
                    movieDatesSet.add(iso);
                    if (recordCoversDateTitle(records, ['shoot', 'shootApp'], iso, p.title)) return;
                } else if (p.cat === 'EVENT') {
                    eventDatesSet.add(iso);
                    if (recordCoversDateTitle(records, ['eventBooking', 'eventSched'], iso, p.title)) return;
                } else if (p.cat === 'BRAND') {
                    brandDatesSet.add(iso);
                }
                const key = `${p.cat}::${p.tag}::${p.title.toLowerCase()}`;
                if (!groupedAvail.has(key)) {
                    groupedAvail.set(key, {
                        cat: p.cat,
                        tag: p.tag,
                        title: p.title,
                        dates: new Set()
                    });
                }
                groupedAvail.get(key).dates.add(iso);
            });
        });

        groupedAvail.forEach((g) => {
            const sortedDates = Array.from(g.dates).sort();
            if (g.cat === 'MOVIE') {
                records.push({
                    kind: 'bookedMovie',
                    dates: sortedDates,
                    tag: g.tag,
                    title: g.title,
                    matchApp: findMatchingApp(g.title, appByProject)
                });
            } else if (g.cat === 'EVENT') {
                records.push({
                    kind: 'bookedEvent',
                    dates: sortedDates,
                    tag: g.tag,
                    title: g.title
                });
            } else if (g.cat === 'BRAND') {
                records.push({
                    kind: 'bookedBrand',
                    dates: sortedDates,
                    tag: g.tag,
                    title: g.title
                });
            } else {
                records.push({
                    kind: 'calBlock',
                    dates: sortedDates,
                    tag: g.tag,
                    title: g.title
                });
            }
        });

        const movieDates = Array.from(movieDatesSet).sort();
        const audDates = Array.from(audDatesSet).sort();
        const eventDates = Array.from(eventDatesSet).sort();
        const brandDates = Array.from(brandDatesSet).sort();

        const isShootKind = (k) => k === 'shoot' || k === 'shootApp' || k === 'bookedMovie';
        const isAudKind = (k) => k === 'audition';
        const isEventKind = (k) => k === 'eventBooking' || k === 'eventSched' || k === 'bookedEvent';
        const isBrandKind = (k) => k === 'bookedBrand';

        const totalShoots = records.filter((r) => isShootKind(r.kind)).length;
        const totalAuds = records.filter((r) => isAudKind(r.kind)).length;
        const totalEvents = records.filter((r) => isEventKind(r.kind)).length;
        const totalBrands = records.filter((r) => isBrandKind(r.kind)).length;

        if (state.scheduleFilter === 'BRANDS' && totalBrands === 0) {
            state.scheduleFilter = 'ALL';
        }

        const selectedIso = state.selectedDate || '';
        const selectedMatches = selectedIso ? records.filter((r) => r.dates.includes(selectedIso)) : records;
        const selectedAvail = selectedIso ? availByDate.get(selectedIso) : null;

        setBadge('schedule-nav-badge', records.length);

        const showAll = state.scheduleFilter === 'ALL';
        const showShoots = showAll || state.scheduleFilter === 'SHOOTS';
        const showAuds = showAll || state.scheduleFilter === 'AUDITIONS';
        const showEvents = showAll || state.scheduleFilter === 'EVENTS';
        const showBrands = showAll || state.scheduleFilter === 'BRANDS';

        const fmtKv = (label, value, isLink) => {
            if (!value || value === '—') return '';
            if (isLink && /^https?:\/\//i.test(String(value).trim())) {
                const u = String(value).trim();
                return `<div class="ew-sched-kv"><span>${esc(label)}</span><a href="${esc(u)}" target="_blank" rel="noopener" class="ew-simple-link">${esc(u)}</a></div>`;
            }
            return `<div class="ew-sched-kv"><span>${esc(label)}</span><strong>${esc(value)}</strong></div>`;
        };

        const renderDateChips = (dates, cls) => dates.length
            ? dates.map((d) => `<button type="button" class="ew-sched-date-chip ${cls} ${selectedIso === d ? 'active' : ''}" data-pick-date="${esc(d)}">${esc(fmtChipDate(d))}</button>`).join('')
            : '<span class="ew-sched-date-none">None yet</span>';

        const renderModalForDate = (pickedIso) => {
            const labelDt = fmtChipDate(pickedIso);
            const dayMatches = records.filter((r) => r.dates.includes(pickedIso));
            const dayAvail = availByDate.get(pickedIso);
            const shootCnt = dayMatches.filter((r) => isShootKind(r.kind)).length;
            const audCnt = dayMatches.filter((r) => isAudKind(r.kind)).length;
            const evCnt = dayMatches.filter((r) => isEventKind(r.kind)).length;
            const brCnt = dayMatches.filter((r) => isBrandKind(r.kind)).length;
            const bookedTotal = shootCnt + audCnt + evCnt + brCnt;
            const isCalBlocked = dayAvail && String(dayAvail.status || '').toUpperCase() !== 'AVAILABLE';

            let statusBanner = '';
            if (bookedTotal > 0) {
                const breakdown = [
                    shootCnt ? `${shootCnt} Movie Shoot${shootCnt > 1 ? 's' : ''}` : '',
                    audCnt ? `${audCnt} Audition${audCnt > 1 ? 's' : ''}` : '',
                    evCnt ? `${evCnt} Event${evCnt > 1 ? 's' : ''}` : '',
                    brCnt ? `${brCnt} Brand Booking${brCnt > 1 ? 's' : ''}` : ''
                ].filter(Boolean).join(', ');
                statusBanner = `<div class="ew-sched-date-status is-busy">📅 <strong>${esc(labelDt)} is SCHEDULED</strong> — ${bookedTotal} item${bookedTotal === 1 ? '' : 's'} (${esc(breakdown)}).</div>`;
            } else if (isCalBlocked) {
                statusBanner = `<div class="ew-sched-date-status is-busy">⛔ <strong>${esc(labelDt)} is BLOCKED</strong> on your calendar${dayAvail.note ? ` — ${esc(dayAvail.note)}` : ''}.</div>`;
            } else {
                statusBanner = `<div class="ew-sched-date-status is-free">✓ <strong>${esc(labelDt)} has NO schedule</strong> — You are Free / Available.</div>`;
            }

            const cleanSearchTitle = (raw) => String(raw || '')
                .replace(/\s*\([^)]*\)\s*$/, '')
                .replace(/\s*[—–-].*$/, '')
                .trim();

            const cardLinkAttrs = (view, query = '', scope = '', scrollId = '') =>
                `data-card-view="${esc(view)}" data-card-query="${esc(query)}" data-card-scope="${esc(scope)}" data-card-scroll="${esc(scrollId)}" role="button" tabindex="0" title="Click to open related application"`;

            const dayCards = [];
            dayMatches.forEach((rec) => {
                if (rec.kind === 'shoot') {
                    const { s, matchApp } = rec;
                    const feeTxt = matchApp
                        ? (matchApp.remunerationNumeric != null && Number(matchApp.remunerationNumeric) > 0
                            ? money(matchApp.remunerationNumeric)
                            : (matchApp.budget || 'As per role call'))
                        : '';
                    const loc = [s.locationName || matchApp?.location || '', s.locationAddress || ''].filter(Boolean).join(' — ');
                    const searchQ = cleanSearchTitle(s.projectTitle || matchApp?.title || '');
                    dayCards.push(`
                        <article class="ew-sched-card is-shoot is-clickable" ${cardLinkAttrs('applications', searchQ, 'casting')}>
                            <div class="ew-sched-head">
                                <div class="ew-sched-title-wrap">
                                    <span class="ew-sched-type is-shoot">Shoot Call</span>
                                    <strong>${esc(s.projectTitle || 'Production')}</strong>
                                </div>
                                <span class="ew-badge ${statusBadgeClass(s.status)}">${esc(String(s.status || 'SCHEDULED').replaceAll('_', ' '))}</span>
                            </div>
                            <div class="ew-sched-kv-grid">
                                ${fmtKv('Studio', s.companyName || matchApp?.company || 'Casting Studio')}
                                ${fmtKv('Scene', s.sceneTitle || 'Shoot Day')}
                                ${matchApp ? fmtKv('Role', matchApp.roleName || matchApp.category || 'Actor') : ''}
                                ${fmtKv('Date & Time', `${formatDt(s.scheduleDate)} (${s.callTime || 'TBD'} – ${s.wrapTime || 'TBD'})`)}
                                ${fmtKv('Location', loc || 'TBD')}
                                ${matchApp ? fmtKv('Application Status', String(matchApp.status || '').replaceAll('_', ' ')) : ''}
                                ${feeTxt ? fmtKv('Fee / Budget', feeTxt) : ''}
                                ${matchApp?.appliedAt ? fmtKv('Applied On', formatDt(matchApp.appliedAtDateTime || matchApp.appliedAt)) : ''}
                            </div>
                            ${s.sceneNotes ? `<div class="ew-sched-note">${esc(s.sceneNotes)}</div>` : ''}
                            <div class="ew-sched-open-hint">Open Application &rarr;</div>
                        </article>`);
                } else if (rec.kind === 'shootApp') {
                    const a = rec.a;
                    const feeTxt = a.remunerationNumeric != null && Number(a.remunerationNumeric) > 0
                        ? money(a.remunerationNumeric)
                        : (a.budget || 'As per role call');
                    const shootDateTxt = a.selectedShootingDates || a.shootingDates || '';
                    const searchQ = cleanSearchTitle(a.title || '');
                    dayCards.push(`
                        <article class="ew-sched-card is-shoot is-clickable" ${cardLinkAttrs('applications', searchQ, 'casting')}>
                            <div class="ew-sched-head">
                                <div class="ew-sched-title-wrap">
                                    <span class="ew-sched-type is-shoot">Shoot App</span>
                                    <strong>${esc(a.title || 'Project')}</strong>
                                </div>
                                <span class="ew-badge ${statusBadgeClass(a.status)}">${esc(String(a.status || '').replaceAll('_', ' '))}</span>
                            </div>
                            <div class="ew-sched-kv-grid">
                                ${fmtKv('Studio', a.company || 'Casting Studio')}
                                ${fmtKv('Role', a.roleName || a.category || 'Actor')}
                                ${fmtKv('Location', a.location || 'TBD')}
                                ${fmtKv('Fee / Budget', feeTxt)}
                                ${shootDateTxt ? fmtKv('Shooting Dates', shootDateTxt) : ''}
                                ${fmtKv('Applied On', formatDt(a.appliedAtDateTime || a.appliedAt))}
                                ${a.updatedAtDateTime || a.updatedAt ? fmtKv('Updated', formatDt(a.updatedAtDateTime || a.updatedAt)) : ''}
                            </div>
                            ${a.coverMessage ? `<div class="ew-sched-note">${esc(a.coverMessage)}</div>` : ''}
                            <div class="ew-sched-open-hint">Open Application &rarr;</div>
                        </article>`);
                } else if (rec.kind === 'bookedMovie') {
                    const matchApp = rec.matchApp;
                    const feeTxt = matchApp
                        ? (matchApp.remunerationNumeric != null && Number(matchApp.remunerationNumeric) > 0
                            ? money(matchApp.remunerationNumeric)
                            : (matchApp.budget || 'As per role call'))
                        : '';
                    const searchQ = cleanSearchTitle(matchApp?.title || rec.title || '');
                    dayCards.push(`
                        <article class="ew-sched-card is-shoot is-clickable" ${cardLinkAttrs('applications', searchQ, 'casting')}>
                            <div class="ew-sched-head">
                                <div class="ew-sched-title-wrap">
                                    <span class="ew-sched-type is-shoot">${esc(rec.tag || 'Movie Shoot')}</span>
                                    <strong>${esc(rec.title)}</strong>
                                </div>
                                <span class="ew-badge accepted">BOOKED</span>
                            </div>
                            <div class="ew-sched-kv-grid">
                                ${fmtKv('Booked Date', labelDt)}
                                ${matchApp ? fmtKv('Studio', matchApp.company || 'Casting Studio') : ''}
                                ${matchApp ? fmtKv('Role', matchApp.roleName || matchApp.category || 'Actor') : ''}
                                ${matchApp?.location ? fmtKv('Location', matchApp.location) : ''}
                                ${feeTxt ? fmtKv('Fee / Budget', feeTxt) : ''}
                                ${matchApp?.status ? fmtKv('Application Status', String(matchApp.status).replaceAll('_', ' ')) : ''}
                                ${matchApp?.appliedAt ? fmtKv('Applied On', formatDt(matchApp.appliedAtDateTime || matchApp.appliedAt)) : ''}
                            </div>
                            <div class="ew-sched-open-hint">Open Application &rarr;</div>
                        </article>`);
                } else if (rec.kind === 'audition') {
                    const a = rec.a;
                    const searchQ = cleanSearchTitle(a.projectTitle || a.title || '');
                    dayCards.push(`
                        <article class="ew-sched-card is-audition is-clickable" ${cardLinkAttrs('audition-invitations', searchQ)}>
                            <div class="ew-sched-head">
                                <div class="ew-sched-title-wrap">
                                    <span class="ew-sched-type is-audition">Audition</span>
                                    <strong>${esc(a.projectTitle || a.title || 'Audition')}</strong>
                                </div>
                                <span class="ew-badge ${statusBadgeClass(a.status)}">${esc(String(a.status || '').replaceAll('_', ' '))}</span>
                            </div>
                            <div class="ew-sched-kv-grid">
                                ${fmtKv('Studio', a.companyName || a.studioName || 'Studio')}
                                ${a.roleName ? fmtKv('Role', a.roleName) : ''}
                                ${fmtKv('Date & Time', [formatDt(a.auditionDate), a.auditionTime || ''].filter(Boolean).join(' • '))}
                                ${fmtKv('Mode', a.auditionMode || 'Audition')}
                                ${fmtKv('Venue / Link', a.locationOrLink || 'TBD', true)}
                            </div>
                            <div class="ew-sched-open-hint">Open Audition &rarr;</div>
                        </article>`);
                } else if (rec.kind === 'eventBooking') {
                    const b = rec.b;
                    const searchQ = cleanSearchTitle(b.eventName || '');
                    dayCards.push(`
                        <article class="ew-sched-card is-event is-clickable" ${cardLinkAttrs('event-invitations', searchQ)}>
                            <div class="ew-sched-head">
                                <div class="ew-sched-title-wrap">
                                    <span class="ew-sched-type is-event">Event</span>
                                    <strong>${esc(b.eventName || 'Event')}</strong>
                                </div>
                                <span class="ew-badge ${statusBadgeClass(b.status)}">${esc(String(b.status || 'CONFIRMED').replaceAll('_', ' '))}</span>
                            </div>
                            <div class="ew-sched-kv-grid">
                                ${fmtKv('Booking Code', b.bookingCode || '')}
                                ${fmtKv('Date', formatDt(b.eventDate))}
                                ${fmtKv('Fee', money(b.offeredFee))}
                            </div>
                            <div class="ew-sched-open-hint">Open Event &rarr;</div>
                        </article>`);
                } else if (rec.kind === 'eventSched') {
                    const s = rec.s;
                    const searchQ = cleanSearchTitle(s.eventName || s.title || '');
                    dayCards.push(`
                        <article class="ew-sched-card is-event is-clickable" ${cardLinkAttrs('event-invitations', searchQ)}>
                            <div class="ew-sched-head">
                                <div class="ew-sched-title-wrap">
                                    <span class="ew-sched-type is-event">Call Time</span>
                                    <strong>${esc(s.title || 'Call Time')}</strong>
                                </div>
                                <span class="ew-badge accepted">CALL TIME</span>
                            </div>
                            <div class="ew-sched-kv-grid">
                                ${fmtKv('Event', s.eventName || 'Event')}
                                ${fmtKv('Date & Time', `${formatDt(s.scheduleDate)} (${s.startTime || ''} – ${s.endTime || ''})`)}
                            </div>
                            <div class="ew-sched-open-hint">Open Event &rarr;</div>
                        </article>`);
                } else if (rec.kind === 'bookedEvent') {
                    const searchQ = cleanSearchTitle(rec.title || '');
                    dayCards.push(`
                        <article class="ew-sched-card is-event is-clickable" ${cardLinkAttrs('event-invitations', searchQ)}>
                            <div class="ew-sched-head">
                                <div class="ew-sched-title-wrap">
                                    <span class="ew-sched-type is-event">${esc(rec.tag || 'Event')}</span>
                                    <strong>${esc(rec.title)}</strong>
                                </div>
                                <span class="ew-badge accepted">BOOKED</span>
                            </div>
                            <div class="ew-sched-kv-grid">
                                ${fmtKv('Event Date', labelDt)}
                                ${fmtKv('Source', 'Calendar Sync (Event Booking)')}
                            </div>
                            <div class="ew-sched-open-hint">Open Event &rarr;</div>
                        </article>`);
                } else if (rec.kind === 'bookedBrand') {
                    const searchQ = cleanSearchTitle(rec.title || '');
                    dayCards.push(`
                        <article class="ew-sched-card is-brand is-clickable" ${cardLinkAttrs('contracts', searchQ)}>
                            <div class="ew-sched-head">
                                <div class="ew-sched-title-wrap">
                                    <span class="ew-sched-type is-brand">${esc(rec.tag || 'Brand Booking')}</span>
                                    <strong>${esc(rec.title)}</strong>
                                </div>
                                <span class="ew-badge accepted">BOOKED</span>
                            </div>
                            <div class="ew-sched-kv-grid">
                                ${fmtKv('Booked Date', labelDt)}
                                ${fmtKv('Source', 'Calendar Sync (Brand Agreement)')}
                            </div>
                            <div class="ew-sched-open-hint">Open Contract &rarr;</div>
                        </article>`);
                } else if (rec.kind === 'calBlock') {
                    dayCards.push(`
                        <article class="ew-sched-card is-block is-clickable" ${cardLinkAttrs('profile', '', '', 'availability-calendar-panel')}>
                            <div class="ew-sched-head">
                                <div class="ew-sched-title-wrap">
                                    <span class="ew-sched-type is-block">Blocked</span>
                                    <strong>${esc(rec.title)}</strong>
                                </div>
                                <span class="ew-badge rejected">BLOCKED</span>
                            </div>
                            <div class="ew-sched-kv-grid">
                                ${fmtKv('Blocked Date', labelDt)}
                                ${fmtKv('Source', 'Manual Calendar Block')}
                            </div>
                            <div class="ew-sched-open-hint">Open Calendar &rarr;</div>
                        </article>`);
                }
            });

            const openCardDestination = (card) => {
                const view = card.dataset.cardView || '';
                const query = card.dataset.cardQuery || '';
                const scope = card.dataset.cardScope || '';
                const scrollId = card.dataset.cardScroll || '';
                if (!view) return;
                closeModal();
                const navBtn = document.querySelector(`.ew-nav-item[data-view="${view}"]`)
                    || document.querySelector(`[data-goto-view="${view}"]`);
                navBtn?.click();
                setTimeout(() => {
                    if (view === 'applications') {
                        if (scope) {
                            const tabBtn = document.querySelector(`[data-apps-scope="${scope}"]`);
                            tabBtn?.click();
                        }
                        const inp = document.getElementById('apps-unified-search');
                        if (inp) {
                            inp.value = query;
                            inp.dispatchEvent(new Event('input', { bubbles: true }));
                        }
                    } else if (view === 'audition-invitations') {
                        const inp = document.getElementById('audition-inv-search');
                        if (inp) {
                            inp.value = query;
                            inp.dispatchEvent(new Event('input', { bubbles: true }));
                        }
                    } else if (view === 'event-invitations') {
                        const inp = document.getElementById('merged-inv-search');
                        if (inp) {
                            inp.value = query;
                            inp.dispatchEvent(new Event('input', { bubbles: true }));
                        }
                    } else if (scrollId) {
                        document.getElementById(scrollId)?.scrollIntoView({ behavior: 'smooth', block: 'start' });
                    }
                }, 140);
            };

            let modal = document.getElementById('pro-sched-date-modal');
            if (!modal) {
                modal = document.createElement('div');
                modal.id = 'pro-sched-date-modal';
                modal.className = 'ew-sched-modal-backdrop';
                modal.setAttribute('role', 'dialog');
                modal.setAttribute('aria-modal', 'true');
                document.body.appendChild(modal);
            }
            const closeModal = () => {
                modal.hidden = true;
                document.body.classList.remove('ew-sched-modal-open');
            };
            modal.innerHTML = `
                <div class="ew-sched-modal-card" role="document">
                    <div class="ew-sched-modal-head">
                        <div>
                            <span class="ew-sched-modal-eyebrow">Schedule Details</span>
                            <h2>${esc(labelDt)}</h2>
                        </div>
                        <button type="button" class="ew-sched-modal-close" aria-label="Close schedule popout">&times;</button>
                    </div>
                    ${statusBanner}
                    <div class="ew-sched-modal-body">
                        ${dayCards.length ? dayCards.join('') : `<div class="ew-simple-app-empty">Nothing scheduled on <strong>${esc(labelDt)}</strong>.</div>`}
                    </div>
                    <div class="ew-sched-modal-foot">
                        <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-sched-modal-close>Close</button>
                    </div>
                </div>
            `;
            modal.hidden = false;
            document.body.classList.add('ew-sched-modal-open');
            modal.onclick = (e) => {
                if (e.target === modal) closeModal();
            };
            modal.querySelector('.ew-sched-modal-close')?.addEventListener('click', closeModal);
            modal.querySelector('[data-sched-modal-close]')?.addEventListener('click', closeModal);
            modal.querySelectorAll('.ew-sched-card.is-clickable').forEach((card) => {
                card.addEventListener('click', (e) => {
                    if (e.target.closest('a, button')) return;
                    openCardDestination(card);
                });
                card.addEventListener('keydown', (e) => {
                    if (e.key === 'Enter' || e.key === ' ') {
                        e.preventDefault();
                        openCardDestination(card);
                    }
                });
            });
            if (!window.__ewSchedEscBound) {
                window.__ewSchedEscBound = true;
                document.addEventListener('keydown', (e) => {
                    if (e.key === 'Escape') {
                        const m = document.getElementById('pro-sched-date-modal');
                        if (m && !m.hidden) {
                            m.hidden = true;
                            document.body.classList.remove('ew-sched-modal-open');
                        }
                    }
                });
            }
        };

        root.innerHTML = `
            <div class="ew-page-header">
                <div>
                    <h1>My Schedule &amp; Shoots</h1>
                    <p class="ew-page-subtitle">Click any date below or pick a date to view everything scheduled on that day.</p>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;">
                    <button type="button" id="pro-sched-edit-avail" class="ew-btn ew-btn-outline ew-btn-sm">Edit Calendar</button>
                    <button type="button" id="pro-sched-refresh" class="ew-btn ew-btn-primary ew-btn-sm">↻ Refresh</button>
                </div>
            </div>

            <div class="ew-sched-kpis">
                <div class="ew-inv-stat"><div class="ew-inv-stat-val">${totalShoots}</div><div class="ew-inv-stat-lbl">Shoots</div></div>
                <div class="ew-inv-stat"><div class="ew-inv-stat-val">${totalAuds}</div><div class="ew-inv-stat-lbl">Auditions</div></div>
                <div class="ew-inv-stat"><div class="ew-inv-stat-val">${totalEvents}</div><div class="ew-inv-stat-lbl">Events</div></div>
                <div class="ew-inv-stat"><div class="ew-inv-stat-val">${availDays} / ${blockedDays}</div><div class="ew-inv-stat-lbl">Avail / Blocked</div></div>
            </div>

            <div class="ew-sched-date-checker">
                <div class="ew-sched-picker-row">
                    <div class="ew-sched-picker-left">
                        <label for="pro-sched-date-pick">Check Date Availability</label>
                        <input type="date" id="pro-sched-date-pick" class="ew-input" value="${esc(selectedIso)}">
                        ${selectedIso ? '<button type="button" id="pro-sched-date-clear" class="ew-btn ew-btn-outline ew-btn-sm">Clear Date</button>' : ''}
                    </div>
                </div>
                <div class="ew-sched-dates-summary">
                    <div class="ew-sched-date-group">
                        <span class="ew-sched-date-grp-lbl is-shoot">🎬 Movie Shoot Dates (${movieDates.length}):</span>
                        <div class="ew-sched-date-chips">${renderDateChips(movieDates, 'is-shoot')}</div>
                    </div>
                    <div class="ew-sched-date-group">
                        <span class="ew-sched-date-grp-lbl is-audition">🎭 Audition Dates (${audDates.length}):</span>
                        <div class="ew-sched-date-chips">${renderDateChips(audDates, 'is-audition')}</div>
                    </div>
                    <div class="ew-sched-date-group">
                        <span class="ew-sched-date-grp-lbl is-event">🎉 Event Attending Dates (${eventDates.length}):</span>
                        <div class="ew-sched-date-chips">${renderDateChips(eventDates, 'is-event')}</div>
                    </div>
                    ${brandDates.length ? `
                    <div class="ew-sched-date-group">
                        <span class="ew-sched-date-grp-lbl is-brand">🏷 Brand Booking Dates (${brandDates.length}):</span>
                        <div class="ew-sched-date-chips">${renderDateChips(brandDates, 'is-brand')}</div>
                    </div>` : ''}
                </div>
            </div>
        `;

        const syncChipHighlight = (iso) => {
            root.querySelectorAll('[data-pick-date]').forEach((c) => {
                c.classList.toggle('active', c.dataset.pickDate === iso);
            });
            const inp = root.querySelector('#pro-sched-date-pick');
            if (inp) inp.value = iso;
        };

        root.querySelector('#pro-sched-date-pick')?.addEventListener('change', (ev) => {
            const d = ev.target.value || '';
            state.selectedDate = d;
            syncChipHighlight(d);
            if (d) renderModalForDate(d);
        });
        root.querySelector('#pro-sched-date-clear')?.addEventListener('click', () => {
            state.selectedDate = '';
            loadScheduleView();
        });
        root.querySelectorAll('[data-pick-date]').forEach((chip) => {
            chip.addEventListener('click', () => {
                const d = chip.dataset.pickDate || '';
                if (!d) return;
                state.selectedDate = d;
                syncChipHighlight(d);
                renderModalForDate(d);
            });
        });

        root.querySelector('#pro-sched-refresh')?.addEventListener('click', () => loadScheduleView());
        root.querySelector('#pro-sched-edit-avail')?.addEventListener('click', () => {
            document.querySelector('[data-view="profile"]')?.click();
            setTimeout(() => {
                document.getElementById('availability-calendar-panel')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
            }, 120);
        });
    }

    // ==================== 2. NOTIFICATIONS CENTER ====================
    async function loadNotificationsView() {
        const root = document.getElementById('pro-notifications-root');
        if (!root) return;
        const [modNotifs, castNotifs, anns] = await Promise.all([
            api('/api/module-notifications').catch(() => []),
            api('/api/professional/casting/notifications').catch(() => []),
            api('/api/platform/announcements').catch(() => [])
        ]);

        const items = [
            ...(Array.isArray(modNotifs) ? modNotifs : []).map((n) => ({
                source: 'MODULE',
                id: n.id,
                title: n.title || 'Alert',
                message: n.message || '',
                read: Boolean(n.readFlag),
                createdAt: n.createdAt || ''
            })),
            ...(Array.isArray(castNotifs) ? castNotifs : []).map((n) => ({
                source: 'CASTING',
                id: n.id,
                title: n.title || 'Casting Alert',
                message: n.message || '',
                read: Boolean(n.read ?? n.readFlag),
                createdAt: n.createdAt || ''
            })),
            ...(Array.isArray(anns) ? anns : []).map((a) => ({
                source: 'ANNOUNCEMENT',
                id: a.id,
                title: `Announcement: ${a.title || 'Platform Update'}`,
                message: a.message || '',
                read: true,
                createdAt: a.createdAt || ''
            }))
        ].sort((a, b) => String(b.createdAt).localeCompare(String(a.createdAt)));

        const unreadItems = items.filter((i) => !i.read && i.source !== 'ANNOUNCEMENT');
        setBadge('notifications-nav-badge', unreadItems.length);

        const filtered = items.filter((i) => {
            if (state.notifFilter === 'UNREAD') return !i.read;
            if (state.notifFilter === 'CASTING') return i.source === 'CASTING';
            if (state.notifFilter === 'PLATFORM') return i.source !== 'CASTING';
            return true;
        });

        root.innerHTML = `
            <div class="ew-page-header">
                <div>
                    <h1>Notifications Center</h1>
                    <p class="ew-page-subtitle">Unified alerts across casting studios, auditions, contracts, brand campaigns, and platform announcements</p>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;">
                    <button type="button" id="pn-mark-all" class="ew-btn ew-btn-primary ew-btn-sm" ${unreadItems.length ? '' : 'disabled'}>Mark All Read (${unreadItems.length})</button>
                    <button type="button" id="pn-refresh" class="ew-btn ew-btn-outline ew-btn-sm">Refresh</button>
                </div>
            </div>

            <div class="ew-chip-row" style="margin-bottom:16px;">
                <button type="button" class="ew-chip ${state.notifFilter === 'ALL' ? 'active' : ''}" data-nf="ALL">All (${items.length})</button>
                <button type="button" class="ew-chip ${state.notifFilter === 'UNREAD' ? 'active' : ''}" data-nf="UNREAD">Unread (${unreadItems.length})</button>
                <button type="button" class="ew-chip ${state.notifFilter === 'CASTING' ? 'active' : ''}" data-nf="CASTING">Casting &amp; Studios</button>
                <button type="button" class="ew-chip ${state.notifFilter === 'PLATFORM' ? 'active' : ''}" data-nf="PLATFORM">Events, Brands &amp; Platform</button>
            </div>

            <div class="ew-card-stack">
                ${filtered.map((n) => `
                    <article class="ew-panel" style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;flex-wrap:wrap;">
                        <div style="flex:1;min-width:220px;">
                            <div style="display:flex;gap:6px;align-items:center;flex-wrap:wrap;margin-bottom:4px;">
                                <span class="module-tag">${esc(n.source)}</span>
                                ${!n.read ? '<span class="ew-badge pending">NEW</span>' : ''}
                            </div>
                            <strong>${esc(n.title)}</strong>
                            <div class="ew-app-meta" style="margin-top:4px;">${esc(n.message)}</div>
                        </div>
                        <div style="display:flex;flex-direction:column;align-items:flex-end;gap:6px;">
                            <span class="ew-app-meta">${esc(formatDt(n.createdAt))}</span>
                            ${!n.read && n.source !== 'ANNOUNCEMENT' ? `<button type="button" class="ew-btn ew-btn-outline ew-btn-sm pn-read-one" data-src="${n.source}" data-id="${n.id}">Mark Read</button>` : ''}
                        </div>
                    </article>`).join('') || '<div class="ew-panel"><p class="ew-app-meta" style="margin:0;">No notifications match this filter.</p></div>'}
            </div>`;

        root.querySelector('#pn-refresh')?.addEventListener('click', () => loadNotificationsView());
        root.querySelectorAll('[data-nf]').forEach((c) => c.addEventListener('click', () => {
            state.notifFilter = c.dataset.nf;
            loadNotificationsView();
        }));
        root.querySelectorAll('.pn-read-one').forEach((b) => b.addEventListener('click', async () => {
            const url = b.dataset.src === 'CASTING'
                ? `/api/professional/casting/notifications/${b.dataset.id}/read`
                : `/api/module-notifications/${b.dataset.id}/read`;
            await api(url, { method: 'POST' });
            await loadNotificationsView();
        }));
        root.querySelector('#pn-mark-all')?.addEventListener('click', async () => {
            await Promise.all(unreadItems.map((n) => {
                const url = n.source === 'CASTING'
                    ? `/api/professional/casting/notifications/${n.id}/read`
                    : `/api/module-notifications/${n.id}/read`;
                return api(url, { method: 'POST' }).catch(() => {});
            }));
            toast('All notifications marked as read');
            await loadNotificationsView();
        });
    }

    // ==================== 5. SETTINGS -> CHANGE PASSWORD ====================
    function bindChangePasswordForm() {
        const form = document.getElementById('pro-change-password-form');
        if (!form || form.dataset.bound === '1') return;
        form.dataset.bound = '1';
        form.addEventListener('submit', async (ev) => {
            ev.preventDefault();
            const statusEl = document.getElementById('pro-pwd-status');
            const cur = document.getElementById('pro-pwd-current')?.value || '';
            const next = document.getElementById('pro-pwd-new')?.value || '';
            const conf = document.getElementById('pro-pwd-confirm')?.value || '';
            if (next.length < 6) {
                if (statusEl) statusEl.textContent = 'New password must be at least 6 characters.';
                return;
            }
            if (next !== conf) {
                if (statusEl) statusEl.textContent = 'New password and confirmation do not match.';
                return;
            }
            try {
                await api('/api/platform/profile/change-password', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ currentPassword: cur, newPassword: next })
                });
                form.reset();
                if (statusEl) statusEl.textContent = 'Password updated successfully.';
                toast('Password updated successfully!');
            } catch (err) {
                if (statusEl) statusEl.textContent = err.message || 'Could not update password.';
            }
        });
    }

    async function refreshBadges() {
        try {
            const [shoots, modNotifs, castNotifs] = await Promise.all([
                api('/api/professional/casting/shoot-schedules').catch(() => []),
                api('/api/module-notifications').catch(() => []),
                api('/api/professional/casting/notifications').catch(() => [])
            ]);
            setBadge('schedule-nav-badge', Array.isArray(shoots) ? shoots.length : 0);
            const unread = [
                ...(Array.isArray(modNotifs) ? modNotifs : []).filter((n) => !n.readFlag),
                ...(Array.isArray(castNotifs) ? castNotifs : []).filter((n) => !(n.read ?? n.readFlag))
            ].length;
            setBadge('notifications-nav-badge', unread);
        } catch {
            // ignore if unauthenticated
        }
    }

    function openBrandChat() {
        if (window.EWWorkflowChat?.openWith) {
            window.EWWorkflowChat.openWith();
        } else {
            document.getElementById('ew-wf-chat-btn')?.click();
        }
    }

    function onViewChange(viewName) {
        if (viewName === 'my-schedule') loadScheduleView().catch(() => {});
        else if (viewName === 'notifications') loadNotificationsView().catch(() => {});
        else if (viewName === 'settings') bindChangePasswordForm();
    }

    window.EW_PRO_MODULES = {
        onViewChange,
        refreshBadges,
        openBrandChat
    };

    document.addEventListener('DOMContentLoaded', () => {
        bindChangePasswordForm();
        refreshBadges();
    });
    if (document.readyState !== 'loading') {
        bindChangePasswordForm();
        refreshBadges();
    }
})();
