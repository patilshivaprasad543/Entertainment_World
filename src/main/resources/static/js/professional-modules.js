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
        scheduleWindow: 'upcoming',
        lastScheduleTodayIso: '',
        lastSchedulePayload: null,
        selectedDate: '',
        notifFilter: 'ALL'
    };

    function getScheduleDateWindow() {
        const now = new Date();
        const today = new Date(now.getFullYear(), now.getMonth(), now.getDate());
        const targetYear = today.getFullYear();
        const targetMonth = today.getMonth() - 6;
        const maxDay = new Date(targetYear, targetMonth + 1, 0).getDate();
        const sixMonthsAgo = new Date(targetYear, targetMonth, Math.min(today.getDate(), maxDay));
        const yesterday = new Date(today.getFullYear(), today.getMonth(), today.getDate() - 1);
        return {
            todayIso: fmtLocalIso(today),
            yesterdayIso: fmtLocalIso(yesterday),
            sixMonthsAgoIso: fmtLocalIso(sixMonthsAgo)
        };
    }

    function isDateInScheduleWindow(iso, mode, win) {
        if (!iso) return false;
        if (mode === 'history') {
            return iso >= win.sixMonthsAgoIso && iso < win.todayIso;
        }
        return iso >= win.todayIso;
    }

    let midnightRolloverTimer = null;
    function scheduleMidnightRollover() {
        if (midnightRolloverTimer) clearTimeout(midnightRolloverTimer);
        const now = new Date();
        const nextMidnight = new Date(now.getFullYear(), now.getMonth(), now.getDate() + 1, 0, 0, 0, 500);
        const delayMs = Math.max(1000, nextMidnight.getTime() - now.getTime());
        midnightRolloverTimer = setTimeout(() => {
            midnightRolloverTimer = null;
            handleDateChangeIfNeeded(true);
            scheduleMidnightRollover();
        }, delayMs);
    }

    function handleDateChangeIfNeeded(force) {
        const { todayIso } = getScheduleDateWindow();
        if (!force && state.lastScheduleTodayIso === todayIso) return;
        state.lastScheduleTodayIso = todayIso;
        refreshBadges().catch(() => {});
        const schedPanel = document.querySelector('.ew-view[data-view-panel="my-schedule"]');
        if (schedPanel && schedPanel.classList.contains('active')) {
            loadScheduleView().catch(() => {});
        } else if (state.lastSchedulePayload) {
            renderScheduleView(state.lastSchedulePayload);
        }
    }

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
        state.lastSchedulePayload = { shoots, apps, audInv, liveAuds, evAssign, avail };
        state.lastScheduleTodayIso = getScheduleDateWindow().todayIso;
        renderScheduleView(state.lastSchedulePayload);
        scheduleMidnightRollover();
    }

    function renderScheduleView(payload) {
        const root = document.getElementById('pro-schedule-root');
        if (!root || !payload) return;
        const { shoots, apps, audInv, liveAuds, evAssign, avail } = payload;
        const win = getScheduleDateWindow();
        const mode = state.scheduleWindow === 'history' ? 'history' : 'upcoming';
        state.lastScheduleTodayIso = win.todayIso;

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
        const availDaysAll = availList.filter((d) => String(d.status || '').toUpperCase() === 'AVAILABLE').length;
        const blockedDaysAll = availList.filter((d) => String(d.status || '').toUpperCase() !== 'AVAILABLE').length;
        const availInWindow = availList.filter((d) => {
            const iso = toIsoDate(d.date || d.availableDate || d.calendarDate);
            return iso ? isDateInScheduleWindow(iso, mode, win) : false;
        });
        const availDays = availInWindow.filter((d) => String(d.status || '').toUpperCase() === 'AVAILABLE').length;
        const blockedDays = availInWindow.filter((d) => String(d.status || '').toUpperCase() !== 'AVAILABLE').length;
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
        const blockDatesSet = new Set();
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
        const findSourceKeyForPart = (availRow, part) => {
            const items = Array.isArray(availRow?.sourceItems) ? availRow.sourceItems : [];
            const rawLower = String(part?.raw || '').trim().toLowerCase();
            const titleLower = String(part?.title || '').trim().toLowerCase();
            if (items.length) {
                const exact = items.find((it) => String(it.label || '').trim().toLowerCase() === rawLower);
                if (exact?.sourceKey) return String(exact.sourceKey);
                if (titleLower) {
                    const byTitle = items.find((it) => String(it.label || '').toLowerCase().includes(titleLower));
                    if (byTitle?.sourceKey) return String(byTitle.sourceKey);
                }
                const byCat = items.find((it) => String(it.sourceType || '').toUpperCase() === String(part?.cat || '').toUpperCase());
                if (byCat?.sourceKey) return String(byCat.sourceKey);
            }
            return String(availRow?.sourceKey || '').trim();
        };

        availList.forEach((d) => {
            if (String(d.status || '').toUpperCase() === 'AVAILABLE') return;
            const iso = toIsoDate(d.date || d.availableDate || d.calendarDate);
            if (!iso) return;
            const sourceItems = Array.isArray(d.sourceItems) ? d.sourceItems : [];
            const extraRaw = String(d.extraNote || '').trim();
            let parts;
            if (sourceItems.length) {
                parts = sourceItems.map((it) => {
                    const parsed = parseAvailabilityEntryParts({ ...d, note: it.label || '', bookingSource: it.sourceType || d.bookingSource });
                    const p = parsed[0] || { cat: it.sourceType || 'MANUAL', tag: 'Booking', title: it.label || 'Booking', raw: it.label || '' };
                    return { ...p, _sourceKey: String(it.sourceKey || '').trim() };
                });
                if (extraRaw) {
                    parseAvailabilityEntryParts({ ...d, note: extraRaw, bookingSource: '' }).forEach((ep) => parts.push(ep));
                }
            } else {
                parts = parseAvailabilityEntryParts(d);
            }
            parts.forEach((p) => {
                const partSourceKey = p._sourceKey || findSourceKeyForPart(d, p);
                if (p.cat === 'MOVIE') {
                    movieDatesSet.add(iso);
                    if (recordCoversDateTitle(records, ['shoot', 'shootApp'], iso, p.title)) return;
                } else if (p.cat === 'EVENT') {
                    eventDatesSet.add(iso);
                    if (recordCoversDateTitle(records, ['eventBooking', 'eventSched'], iso, p.title)) return;
                } else if (p.cat === 'BRAND') {
                    brandDatesSet.add(iso);
                } else {
                    blockDatesSet.add(iso);
                }
                const key = `${p.cat}::${p.tag}::${p.title.toLowerCase()}`;
                if (!groupedAvail.has(key)) {
                    groupedAvail.set(key, {
                        cat: p.cat,
                        tag: p.tag,
                        title: p.title,
                        dates: new Set(),
                        sourceKeysByDate: {}
                    });
                }
                const g = groupedAvail.get(key);
                g.dates.add(iso);
                if (partSourceKey && !g.sourceKeysByDate[iso]) {
                    g.sourceKeysByDate[iso] = partSourceKey;
                }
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
                    sourceKeysByDate: g.sourceKeysByDate,
                    matchApp: findMatchingApp(g.title, appByProject)
                });
            } else if (g.cat === 'EVENT') {
                records.push({
                    kind: 'bookedEvent',
                    dates: sortedDates,
                    tag: g.tag,
                    title: g.title,
                    sourceKeysByDate: g.sourceKeysByDate
                });
            } else if (g.cat === 'BRAND') {
                records.push({
                    kind: 'bookedBrand',
                    dates: sortedDates,
                    tag: g.tag,
                    title: g.title,
                    sourceKeysByDate: g.sourceKeysByDate
                });
            } else {
                records.push({
                    kind: 'calBlock',
                    dates: sortedDates,
                    tag: g.tag,
                    title: g.title,
                    sourceKeysByDate: g.sourceKeysByDate
                });
            }
        });

        const allMovieDates = Array.from(movieDatesSet).sort();
        const allAudDates = Array.from(audDatesSet).sort();
        const allEventDates = Array.from(eventDatesSet).sort();
        const allBrandDates = Array.from(brandDatesSet).sort();
        const allBlockDates = Array.from(blockDatesSet).sort();

        const movieDates = allMovieDates.filter((d) => isDateInScheduleWindow(d, mode, win));
        const audDates = allAudDates.filter((d) => isDateInScheduleWindow(d, mode, win));
        const eventDates = allEventDates.filter((d) => isDateInScheduleWindow(d, mode, win));
        const brandDates = allBrandDates.filter((d) => isDateInScheduleWindow(d, mode, win));
        const blockDates = allBlockDates.filter((d) => isDateInScheduleWindow(d, mode, win));

        const isShootKind = (k) => k === 'shoot' || k === 'shootApp' || k === 'bookedMovie';
        const isAudKind = (k) => k === 'audition';
        const isEventKind = (k) => k === 'eventBooking' || k === 'eventSched' || k === 'bookedEvent';
        const isBrandKind = (k) => k === 'bookedBrand';
        const isBlockKind = (k) => k === 'calBlock';

        const upcomingRecords = records.filter((r) => r.dates.some((d) => isDateInScheduleWindow(d, 'upcoming', win)));
        const historyRecords = records.filter((r) => r.dates.some((d) => isDateInScheduleWindow(d, 'history', win)));
        const windowRecords = mode === 'history' ? historyRecords : upcomingRecords;

        const totalShoots = windowRecords.filter((r) => isShootKind(r.kind)).length;
        const totalAuds = windowRecords.filter((r) => isAudKind(r.kind)).length;
        const totalEvents = windowRecords.filter((r) => isEventKind(r.kind)).length;
        const totalBrands = windowRecords.filter((r) => isBrandKind(r.kind)).length;
        const totalBlocks = windowRecords.filter((r) => isBlockKind(r.kind)).length;

        if (state.scheduleFilter === 'BRANDS' && totalBrands === 0) state.scheduleFilter = 'ALL';
        if (state.scheduleFilter === 'BLOCKED' && totalBlocks === 0) state.scheduleFilter = 'ALL';

        const selectedIso = state.selectedDate || '';

        setBadge('schedule-nav-badge', upcomingRecords.length);

        const filteredWindowRecords = windowRecords.filter((r) => {
            if (state.scheduleFilter === 'SHOOTS') return isShootKind(r.kind);
            if (state.scheduleFilter === 'AUDITIONS') return isAudKind(r.kind);
            if (state.scheduleFilter === 'EVENTS') return isEventKind(r.kind);
            if (state.scheduleFilter === 'BRANDS') return isBrandKind(r.kind);
            if (state.scheduleFilter === 'BLOCKED') return isBlockKind(r.kind);
            return true;
        }).sort((a, b) => {
            const aDates = a.dates.filter((d) => isDateInScheduleWindow(d, mode, win));
            const bDates = b.dates.filter((d) => isDateInScheduleWindow(d, mode, win));
            const aKey = mode === 'history' ? (aDates[aDates.length - 1] || '') : (aDates[0] || '');
            const bKey = mode === 'history' ? (bDates[bDates.length - 1] || '') : (bDates[0] || '');
            return mode === 'history' ? bKey.localeCompare(aKey) : aKey.localeCompare(bKey);
        });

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
            : `<span class="ew-sched-date-none">${mode === 'history' ? 'No past dates in last 6 months' : 'No upcoming dates from today'}</span>`;

        const cleanSearchTitle = (raw) => String(raw || '')
            .replace(/\s*\([^)]*\)\s*$/, '')
            .replace(/\s*[—–-].*$/, '')
            .trim();

        const cardLinkAttrs = (view, query = '', scope = '', scrollId = '') =>
            `data-card-view="${esc(view)}" data-card-query="${esc(query)}" data-card-scope="${esc(scope)}" data-card-scroll="${esc(scrollId)}" role="button" tabindex="0" title="Click to open related application"`;

        const closedStatuses = new Set(['CANCELLED', 'CANCELED', 'REJECTED', 'DECLINED', 'COMPLETED']);

        const pickMatchingSourceKey = (rawKeys, cat) => {
            const tokens = String(rawKeys || '').split('|').map((t) => t.trim()).filter(Boolean);
            if (!tokens.length) return '';
            for (const t of tokens) {
                const up = t.toUpperCase();
                if (cat === 'MOVIE' && (up.startsWith('SHOOT:') || up.startsWith('MOVIE_OFFER:') || up.startsWith('MOVIE_CONTRACT:'))) return t;
                if (cat === 'EVENT' && (up.startsWith('EVENT_BK:') || up.startsWith('EVENT_SCH:'))) return t;
                if (cat === 'BRAND' && up.startsWith('BRAND_')) return t;
            }
            return tokens[0];
        };

        const resolveModifyMeta = (rec, fixedIso) => {
            const eligibleDates = (rec.dates || []).filter((d) => d >= win.todayIso).sort();
            if (fixedIso && fixedIso < win.todayIso) return null;
            const chosenDate = fixedIso || eligibleDates[0] || '';
            if (!chosenDate || chosenDate < win.todayIso) return null;
            const allowDatePick = !fixedIso && eligibleDates.length > 1;
            const base = {
                eligibleDates,
                oldDate: chosenDate,
                allowDatePick,
                startTime: '',
                endTime: '',
                hasTime: false,
                timeStartLabel: 'Start Time',
                timeEndLabel: 'End Time',
                note: '',
                isPersonalOverride: false,
                sourceType: '',
                sourceId: '',
                sourceKey: '',
                category: '',
                title: '',
                typeLabel: ''
            };

            if (rec.kind === 'shoot') {
                const s = rec.s;
                if (!s?.id || closedStatuses.has(String(s.status || '').toUpperCase())) return null;
                return {
                    ...base,
                    sourceType: 'SHOOT',
                    sourceId: String(s.id),
                    category: 'MOVIE',
                    title: s.projectTitle || 'Production Shoot',
                    typeLabel: 'Shoot Call',
                    hasTime: true,
                    timeStartLabel: 'Call Time',
                    timeEndLabel: 'Wrap Time',
                    startTime: s.callTime || '',
                    endTime: s.wrapTime || ''
                };
            }
            if (rec.kind === 'shootApp') {
                const availRow = availByDate.get(chosenDate);
                const sk = pickMatchingSourceKey(availRow?.sourceKey || '', 'MOVIE');
                return {
                    ...base,
                    sourceKey: sk || '',
                    category: 'MOVIE',
                    title: rec.a?.title || 'Movie Shoot',
                    typeLabel: 'Shoot App',
                    needsServerRestart: !sk
                };
            }
            if (rec.kind === 'audition') {
                const a = rec.a;
                if (!a?.id || closedStatuses.has(String(a.status || '').toUpperCase())) return null;
                return {
                    ...base,
                    sourceType: 'AUDITION',
                    sourceId: String(a.id),
                    category: 'MOVIE',
                    title: a.projectTitle || a.title || 'Audition',
                    typeLabel: 'Audition',
                    hasTime: true,
                    timeStartLabel: 'Audition Time',
                    timeEndLabel: '',
                    startTime: a.auditionTime || ''
                };
            }
            if (rec.kind === 'eventBooking') {
                const b = rec.b;
                if (!b?.id || closedStatuses.has(String(b.status || '').toUpperCase())) return null;
                return {
                    ...base,
                    sourceType: 'EVENT_BK',
                    sourceId: String(b.id),
                    category: 'EVENT',
                    title: b.eventName || 'Event Booking',
                    typeLabel: 'Event',
                    hasTime: true,
                    timeStartLabel: 'Start Time',
                    timeEndLabel: 'End Time',
                    startTime: b.startTime || '',
                    endTime: b.endTime || ''
                };
            }
            if (rec.kind === 'eventSched') {
                const s = rec.s;
                if (!s?.id || closedStatuses.has(String(s.status || '').toUpperCase())) return null;
                return {
                    ...base,
                    sourceType: 'EVENT_SCH',
                    sourceId: String(s.id),
                    category: 'EVENT',
                    title: s.title || s.eventName || 'Event Call Time',
                    typeLabel: 'Call Time',
                    hasTime: true,
                    timeStartLabel: 'Start Time',
                    timeEndLabel: 'End Time',
                    startTime: s.startTime || '',
                    endTime: s.endTime || ''
                };
            }
            if (rec.kind === 'bookedMovie') {
                const rawSk = rec.sourceKeysByDate?.[chosenDate] || availByDate.get(chosenDate)?.sourceKey || '';
                const sk = pickMatchingSourceKey(rawSk, 'MOVIE');
                return {
                    ...base,
                    sourceKey: sk || '',
                    category: 'MOVIE',
                    title: rec.title || 'Movie Shoot',
                    typeLabel: rec.tag || 'Movie Shoot',
                    needsServerRestart: !sk
                };
            }
            if (rec.kind === 'bookedEvent') {
                const rawSk = rec.sourceKeysByDate?.[chosenDate] || availByDate.get(chosenDate)?.sourceKey || '';
                const sk = pickMatchingSourceKey(rawSk, 'EVENT');
                return {
                    ...base,
                    sourceKey: sk || '',
                    category: 'EVENT',
                    title: rec.title || 'Event Booking',
                    typeLabel: rec.tag || 'Event',
                    needsServerRestart: !sk
                };
            }
            if (rec.kind === 'bookedBrand') {
                const rawSk = rec.sourceKeysByDate?.[chosenDate] || availByDate.get(chosenDate)?.sourceKey || '';
                const sk = pickMatchingSourceKey(rawSk, 'BRAND');
                return {
                    ...base,
                    sourceKey: sk || '',
                    category: 'BRAND',
                    title: rec.title || 'Brand Booking',
                    typeLabel: rec.tag || 'Brand Booking',
                    isPersonalOverride: /^BRAND_(DH|CP|HR|PITCH):/i.test(sk || ''),
                    needsServerRestart: !sk
                };
            }
            if (rec.kind === 'calBlock') {
                return {
                    ...base,
                    sourceType: 'CAL_BLOCK',
                    category: 'MANUAL',
                    title: rec.title || 'Blocked Date',
                    typeLabel: 'Blocked',
                    note: rec.title || ''
                };
            }
            return null;
        };

        const openModifyScheduleModal = (meta, initialMode = 'MODIFY_DATE') => {
            if (!meta) return;
            let activeMode = initialMode === 'CANCEL' ? 'CANCEL' : 'MODIFY_DATE';
            let modal = document.getElementById('pro-sched-modify-modal');
            if (!modal) {
                modal = document.createElement('div');
                modal.id = 'pro-sched-modify-modal';
                modal.className = 'ew-sched-modal-backdrop';
                modal.setAttribute('role', 'dialog');
                modal.setAttribute('aria-modal', 'true');
                modal.style.zIndex = '10002';
                document.body.appendChild(modal);
            }
            const closeModifyModal = () => {
                modal.hidden = true;
                const dateModal = document.getElementById('pro-sched-date-modal');
                if (!dateModal || dateModal.hidden) {
                    document.body.classList.remove('ew-sched-modal-open');
                }
            };
            const isManual = meta.sourceType === 'CAL_BLOCK';
            const currentDateField = meta.allowDatePick
                ? `<select id="psm-old-date" class="ew-input">${meta.eligibleDates.map((d) => `<option value="${esc(d)}" ${d === meta.oldDate ? 'selected' : ''}>${esc(fmtChipDate(d))} (${esc(d)})</option>`).join('')}</select>`
                : `<input type="text" id="psm-old-date-ro" class="ew-input" value="${esc(fmtChipDate(meta.oldDate))} (${esc(meta.oldDate)})" readonly><input type="hidden" id="psm-old-date" value="${esc(meta.oldDate)}">`;

            const timeFields = meta.hasTime ? `
                <div class="ew-sched-modify-row">
                    <div class="ew-sched-modify-field">
                        <label for="psm-start-time">${esc(meta.timeStartLabel)} (optional)</label>
                        <input type="text" id="psm-start-time" class="ew-input" value="${esc(meta.startTime)}" placeholder="e.g. 10:00 AM">
                    </div>
                    ${meta.timeEndLabel ? `
                    <div class="ew-sched-modify-field">
                        <label for="psm-end-time">${esc(meta.timeEndLabel)} (optional)</label>
                        <input type="text" id="psm-end-time" class="ew-input" value="${esc(meta.endTime)}" placeholder="e.g. 06:00 PM">
                    </div>` : ''}
                </div>` : '';

            const renderModalInner = () => {
                const isCancelMode = activeMode === 'CANCEL';
                const hintText = isCancelMode
                    ? (isManual
                        ? 'Removes this personal calendar block on the selected date.'
                        : 'Cancels / removes only this one program on the selected date. Any other programs scheduled on that same date remain unchanged, and this counterparty will be notified.')
                    : (isManual
                        ? 'Moves this personal calendar block to the new date.'
                        : meta.isPersonalOverride
                            ? 'Updates only your personal schedule slot for this campaign without affecting other programs on the same date, and notifies the brand.'
                            : 'Updates only this program\'s schedule date, keeps any other programs on the original date unchanged, syncs your Availability Calendar, and notifies the Studio / Organizer / Brand.');

                modal.innerHTML = `
                    <div class="ew-sched-modal-card" role="document" style="max-width:490px;">
                        <div class="ew-sched-modal-head">
                            <div>
                                <span class="ew-sched-modal-eyebrow">Upcoming &amp; Current Plan</span>
                                <h2>${isCancelMode ? 'Cancel This Program' : 'Modify Schedule Date'}</h2>
                            </div>
                            <button type="button" class="ew-sched-modal-close" aria-label="Close modify date dialog">&times;</button>
                        </div>
                        <div class="ew-subtabs" style="margin-bottom:4px;">
                            <button type="button" class="ew-subtab ${!isCancelMode ? 'active' : ''}" data-psm-mode="MODIFY_DATE">📅 Change Date</button>
                            <button type="button" class="ew-subtab ${isCancelMode ? 'active' : ''}" data-psm-mode="CANCEL">✕ Cancel This Slot</button>
                        </div>
                        <form id="psm-form" class="ew-sched-modify-form">
                            <div class="ew-sched-modify-summary">
                                <span class="ew-sched-type" style="width:fit-content;">${esc(meta.typeLabel)}</span>
                                <strong>${esc(meta.title)}</strong>
                            </div>
                            <div class="ew-sched-modify-field">
                                <label for="psm-old-date">${meta.allowDatePick ? (isCancelMode ? 'Which upcoming date do you want to cancel?' : 'Which upcoming date do you want to change?') : 'Current Schedule Date'}</label>
                                ${currentDateField}
                            </div>
                            ${isCancelMode ? '' : `
                            <div class="ew-sched-modify-field">
                                <label for="psm-new-date">New Date (today or future) *</label>
                                <input type="date" id="psm-new-date" class="ew-input" min="${esc(win.todayIso)}" value="${esc(meta.oldDate)}" required>
                            </div>
                            ${timeFields}`}
                            <div class="ew-sched-modify-field">
                                <label for="psm-reason">${isCancelMode ? 'Cancellation Reason (optional)' : (isManual ? 'Calendar Note (optional)' : 'Reason / Note for counterparty (optional)')}</label>
                                <textarea id="psm-reason" class="ew-input" rows="2" placeholder="${isCancelMode ? 'e.g. Event was cancelled, freeing this slot' : (isManual ? 'e.g. Personal travel' : 'e.g. Conflict with prior commitment, moving to new date')}">${esc(isCancelMode ? '' : meta.note)}</textarea>
                            </div>
                            <div class="${isCancelMode ? 'ew-sched-modify-err' : 'ew-sched-modify-hint'}" style="${isCancelMode ? 'font-weight:500;' : ''}">${esc(hintText)}</div>
                            <div id="psm-error" class="ew-sched-modify-err" hidden></div>
                            <div class="ew-sched-modal-foot" style="gap:8px;">
                                <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" data-psm-cancel>Close</button>
                                <button type="submit" id="psm-submit" class="ew-btn ${isCancelMode ? 'ew-btn-danger' : 'ew-btn-primary'} ew-btn-sm">${isCancelMode ? 'Confirm Cancel Slot' : 'Save New Date'}</button>
                            </div>
                        </form>
                    </div>
                `;
                modal.querySelector('.ew-sched-modal-close')?.addEventListener('click', closeModifyModal);
                modal.querySelector('[data-psm-cancel]')?.addEventListener('click', closeModifyModal);
                modal.querySelectorAll('[data-psm-mode]').forEach((b) => {
                    b.addEventListener('click', () => {
                        activeMode = b.dataset.psmMode === 'CANCEL' ? 'CANCEL' : 'MODIFY_DATE';
                        renderModalInner();
                    });
                });
                const oldSel = modal.querySelector('#psm-old-date');
                const newInp = modal.querySelector('#psm-new-date');
                if (oldSel && oldSel.tagName === 'SELECT' && newInp) {
                    oldSel.addEventListener('change', () => {
                        newInp.value = oldSel.value;
                    });
                }
                const form = modal.querySelector('#psm-form');
                const errEl = modal.querySelector('#psm-error');
                const submitBtn = modal.querySelector('#psm-submit');
                form?.addEventListener('submit', async (ev) => {
                    ev.preventDefault();
                    if (errEl) { errEl.hidden = true; errEl.textContent = ''; }
                    const oldDate = String(modal.querySelector('#psm-old-date')?.value || meta.oldDate).trim();
                    const newDate = String(modal.querySelector('#psm-new-date')?.value || '').trim();
                    const startTime = String(modal.querySelector('#psm-start-time')?.value || '').trim();
                    const endTime = String(modal.querySelector('#psm-end-time')?.value || '').trim();
                    const reason = String(modal.querySelector('#psm-reason')?.value || '').trim();

                    if (oldDate < win.todayIso) {
                        if (errEl) { errEl.textContent = 'Only upcoming and current dates can be modified.'; errEl.hidden = false; }
                        return;
                    }
                    if (!isCancelMode) {
                        if (!newDate) {
                            if (errEl) { errEl.textContent = 'Please select a new date.'; errEl.hidden = false; }
                            return;
                        }
                        if (newDate < win.todayIso) {
                            if (errEl) { errEl.textContent = 'New date must be today or a future date.'; errEl.hidden = false; }
                            return;
                        }
                    }

                    if (!meta.sourceType && !meta.sourceKey) {
                        if (errEl) {
                            errEl.textContent = 'The running server on port 8008 is using older backend classes. Please rebuild/restart Spring Boot in Eclipse STS, then refresh (Ctrl+F5) to save changes to this booking.';
                            errEl.hidden = false;
                        }
                        return;
                    }
                    if (submitBtn) { submitBtn.disabled = true; submitBtn.textContent = isCancelMode ? 'Cancelling...' : 'Saving...'; }
                    try {
                        const res = await api('/api/professional/schedule/modify-date', {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({
                                action: isCancelMode ? 'CANCEL' : 'MODIFY_DATE',
                                sourceType: meta.sourceType,
                                sourceId: meta.sourceId ? Number(meta.sourceId) : null,
                                sourceKey: meta.sourceKey,
                                category: meta.category,
                                title: meta.title,
                                oldDate,
                                newDate: isCancelMode ? '' : newDate,
                                startTime: isCancelMode ? '' : startTime,
                                endTime: isCancelMode ? '' : endTime,
                                reason
                            })
                        });
                        closeModifyModal();
                        const dateModal = document.getElementById('pro-sched-date-modal');
                        if (dateModal) {
                            dateModal.hidden = true;
                            document.body.classList.remove('ew-sched-modal-open');
                        }
                        state.selectedDate = '';
                        toast(res?.message || (isCancelMode ? 'Schedule slot cancelled.' : `Schedule date updated to ${fmtChipDate(newDate)}`));
                        await loadScheduleView();
                        if (typeof window.EWProReloadAvailability === 'function') {
                            window.EWProReloadAvailability();
                        }
                    } catch (err) {
                        if (errEl) {
                            errEl.textContent = err.message || 'Could not update schedule.';
                            errEl.hidden = false;
                        }
                        if (submitBtn) {
                            submitBtn.disabled = false;
                            submitBtn.textContent = isCancelMode ? 'Confirm Cancel Slot' : 'Save New Date';
                        }
                    }
                });
                if (!isCancelMode) setTimeout(() => newInp?.focus(), 40);
            };

            renderModalInner();
            modal.hidden = false;
            document.body.classList.add('ew-sched-modal-open');
            modal.onclick = (e) => {
                if (e.target === modal) closeModifyModal();
            };
        };

        const openCardDestination = (card) => {
            const view = card.dataset.cardView || '';
            const query = card.dataset.cardQuery || '';
            const scope = card.dataset.cardScope || '';
            const scrollId = card.dataset.cardScroll || '';
            if (!view) return;
            const dateModal = document.getElementById('pro-sched-date-modal');
            if (dateModal && !dateModal.hidden) {
                dateModal.hidden = true;
                document.body.classList.remove('ew-sched-modal-open');
            }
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

        const modifyMetaStore = new Map();
        let modifyMetaSeq = 0;

        const buildScheduleCardHtml = (rec, dateCtxIso, allowModify) => {
            const meta = allowModify ? resolveModifyMeta(rec, dateCtxIso) : null;
            let modifyBtnHtml = '';
            if (meta) {
                const key = `m${++modifyMetaSeq}`;
                modifyMetaStore.set(key, meta);
                modifyBtnHtml = `<div class="ew-sched-action-group">
                    <button type="button" class="ew-sched-modify-btn" data-modify-key="${key}" data-modify-mode="MODIFY_DATE">📅 Modify Date</button>
                    <button type="button" class="ew-sched-cancel-btn" data-modify-key="${key}" data-modify-mode="CANCEL">✕ Cancel Slot</button>
                </div>`;
            }
            const dateLabel = dateCtxIso
                ? fmtChipDate(dateCtxIso)
                : formatDateSummary(rec.dates.filter((d) => isDateInScheduleWindow(d, mode, win)));
            const footer = (hint) => `
                <div class="ew-sched-footer-row">
                    <div>${modifyBtnHtml}</div>
                    <div class="ew-sched-open-hint">${hint}</div>
                </div>`;

            if (rec.kind === 'shoot') {
                const { s, matchApp } = rec;
                const feeTxt = matchApp
                    ? (matchApp.remunerationNumeric != null && Number(matchApp.remunerationNumeric) > 0
                        ? money(matchApp.remunerationNumeric)
                        : (matchApp.budget || 'As per role call'))
                    : '';
                const loc = [s.locationName || matchApp?.location || '', s.locationAddress || ''].filter(Boolean).join(' — ');
                const searchQ = cleanSearchTitle(s.projectTitle || matchApp?.title || '');
                return `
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
                        ${footer('Open Application &rarr;')}
                    </article>`;
            }
            if (rec.kind === 'shootApp') {
                const a = rec.a;
                const feeTxt = a.remunerationNumeric != null && Number(a.remunerationNumeric) > 0
                    ? money(a.remunerationNumeric)
                    : (a.budget || 'As per role call');
                const shootDateTxt = a.selectedShootingDates || a.shootingDates || '';
                const searchQ = cleanSearchTitle(a.title || '');
                return `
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
                        ${footer('Open Application &rarr;')}
                    </article>`;
            }
            if (rec.kind === 'bookedMovie') {
                const matchApp = rec.matchApp;
                const feeTxt = matchApp
                    ? (matchApp.remunerationNumeric != null && Number(matchApp.remunerationNumeric) > 0
                        ? money(matchApp.remunerationNumeric)
                        : (matchApp.budget || 'As per role call'))
                    : '';
                const searchQ = cleanSearchTitle(matchApp?.title || rec.title || '');
                return `
                    <article class="ew-sched-card is-shoot is-clickable" ${cardLinkAttrs('applications', searchQ, 'casting')}>
                        <div class="ew-sched-head">
                            <div class="ew-sched-title-wrap">
                                <span class="ew-sched-type is-shoot">${esc(rec.tag || 'Movie Shoot')}</span>
                                <strong>${esc(rec.title)}</strong>
                            </div>
                            <span class="ew-badge accepted">BOOKED</span>
                        </div>
                        <div class="ew-sched-kv-grid">
                            ${fmtKv('Booked Date', dateLabel)}
                            ${matchApp ? fmtKv('Studio', matchApp.company || 'Casting Studio') : ''}
                            ${matchApp ? fmtKv('Role', matchApp.roleName || matchApp.category || 'Actor') : ''}
                            ${matchApp?.location ? fmtKv('Location', matchApp.location) : ''}
                            ${feeTxt ? fmtKv('Fee / Budget', feeTxt) : ''}
                            ${matchApp?.status ? fmtKv('Application Status', String(matchApp.status).replaceAll('_', ' ')) : ''}
                            ${matchApp?.appliedAt ? fmtKv('Applied On', formatDt(matchApp.appliedAtDateTime || matchApp.appliedAt)) : ''}
                        </div>
                        ${footer('Open Application &rarr;')}
                    </article>`;
            }
            if (rec.kind === 'audition') {
                const a = rec.a;
                const searchQ = cleanSearchTitle(a.projectTitle || a.title || '');
                return `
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
                        ${a.rescheduleReason ? `<div class="ew-sched-note">Reschedule Note: ${esc(a.rescheduleReason)}</div>` : ''}
                        ${footer('Open Audition &rarr;')}
                    </article>`;
            }
            if (rec.kind === 'eventBooking') {
                const b = rec.b;
                const searchQ = cleanSearchTitle(b.eventName || '');
                return `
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
                            ${b.startTime || b.endTime ? fmtKv('Time', `${b.startTime || 'TBD'} – ${b.endTime || 'TBD'}`) : ''}
                            ${fmtKv('Fee', money(b.offeredFee))}
                        </div>
                        ${footer('Open Event &rarr;')}
                    </article>`;
            }
            if (rec.kind === 'eventSched') {
                const s = rec.s;
                const searchQ = cleanSearchTitle(s.eventName || s.title || '');
                return `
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
                        ${footer('Open Event &rarr;')}
                    </article>`;
            }
            if (rec.kind === 'bookedEvent') {
                const searchQ = cleanSearchTitle(rec.title || '');
                return `
                    <article class="ew-sched-card is-event is-clickable" ${cardLinkAttrs('event-invitations', searchQ)}>
                        <div class="ew-sched-head">
                            <div class="ew-sched-title-wrap">
                                <span class="ew-sched-type is-event">${esc(rec.tag || 'Event')}</span>
                                <strong>${esc(rec.title)}</strong>
                            </div>
                            <span class="ew-badge accepted">BOOKED</span>
                        </div>
                        <div class="ew-sched-kv-grid">
                            ${fmtKv('Event Date', dateLabel)}
                            ${fmtKv('Source', 'Calendar Sync (Event Booking)')}
                        </div>
                        ${footer('Open Event &rarr;')}
                    </article>`;
            }
            if (rec.kind === 'bookedBrand') {
                const searchQ = cleanSearchTitle(rec.title || '');
                return `
                    <article class="ew-sched-card is-brand is-clickable" ${cardLinkAttrs('contracts', searchQ)}>
                        <div class="ew-sched-head">
                            <div class="ew-sched-title-wrap">
                                <span class="ew-sched-type is-brand">${esc(rec.tag || 'Brand Booking')}</span>
                                <strong>${esc(rec.title)}</strong>
                            </div>
                            <span class="ew-badge accepted">BOOKED</span>
                        </div>
                        <div class="ew-sched-kv-grid">
                            ${fmtKv('Booked Date', dateLabel)}
                            ${fmtKv('Source', 'Calendar Sync (Brand Agreement)')}
                        </div>
                        ${footer('Open Contract &rarr;')}
                    </article>`;
            }
            return `
                <article class="ew-sched-card is-block is-clickable" ${cardLinkAttrs('profile', '', '', 'availability-calendar-panel')}>
                    <div class="ew-sched-head">
                        <div class="ew-sched-title-wrap">
                            <span class="ew-sched-type is-block">Blocked</span>
                            <strong>${esc(rec.title)}</strong>
                        </div>
                        <span class="ew-badge rejected">BLOCKED</span>
                    </div>
                    <div class="ew-sched-kv-grid">
                        ${fmtKv('Blocked Date', dateLabel)}
                        ${fmtKv('Source', 'Manual Calendar Block')}
                    </div>
                    ${footer('Open Calendar &rarr;')}
                </article>`;
        };

        const bindCardInteractions = (container) => {
            if (!container) return;
            container.querySelectorAll('[data-modify-key]').forEach((btn) => {
                btn.addEventListener('click', (e) => {
                    e.stopPropagation();
                    e.preventDefault();
                    const meta = modifyMetaStore.get(btn.dataset.modifyKey);
                    if (meta) openModifyScheduleModal(meta, btn.dataset.modifyMode || 'MODIFY_DATE');
                });
            });
            container.querySelectorAll('.ew-sched-card.is-clickable').forEach((card) => {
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
        };

        const ensureEscBound = () => {
            if (window.__ewSchedEscBound) return;
            window.__ewSchedEscBound = true;
            document.addEventListener('keydown', (e) => {
                if (e.key === 'Escape') {
                    const mod = document.getElementById('pro-sched-modify-modal');
                    if (mod && !mod.hidden) {
                        mod.hidden = true;
                        const dm = document.getElementById('pro-sched-date-modal');
                        if (!dm || dm.hidden) document.body.classList.remove('ew-sched-modal-open');
                        return;
                    }
                    const m = document.getElementById('pro-sched-date-modal');
                    if (m && !m.hidden) {
                        m.hidden = true;
                        document.body.classList.remove('ew-sched-modal-open');
                    }
                }
            });
        };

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
                if (dayMatches.length >= 2 && pickedIso >= win.todayIso) {
                    statusBanner += `<div class="ew-sched-multi-tip">ℹ️ <strong>${dayMatches.length} programs scheduled on ${esc(labelDt)}:</strong> If one event is cancelled or needs rescheduling, use <strong>Modify Date</strong> or <strong>Cancel Slot</strong> on that specific card — the other ${dayMatches.length - 1} program${dayMatches.length - 1 === 1 ? '' : 's'} will stay on this date.</div>`;
                }
            } else if (isCalBlocked) {
                statusBanner = `<div class="ew-sched-date-status is-busy">⛔ <strong>${esc(labelDt)} is BLOCKED</strong> on your calendar${dayAvail.note ? ` — ${esc(dayAvail.note)}` : ''}.</div>`;
            } else {
                statusBanner = `<div class="ew-sched-date-status is-free">✓ <strong>${esc(labelDt)} has NO schedule</strong> — You are Free / Available.</div>`;
            }

            const canModifyInModal = pickedIso >= win.todayIso;
            const dayCards = dayMatches.map((rec) => buildScheduleCardHtml(rec, pickedIso, canModifyInModal));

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
            bindCardInteractions(modal);
            ensureEscBound();
        };

        const planCardsHtml = filteredWindowRecords
            .map((rec) => buildScheduleCardHtml(rec, '', mode === 'upcoming'))
            .join('');

        root.innerHTML = `
            <div class="ew-page-header">
                <div>
                    <h1>My Schedule &amp; Shoots</h1>
                    <p class="ew-page-subtitle">${mode === 'history'
                        ? `Previous shoot &amp; schedule history from ${esc(fmtChipDate(win.sixMonthsAgoIso))} to ${esc(fmtChipDate(win.yesterdayIso))} (last 6 months).`
                        : `Active &amp; upcoming schedules from ${esc(fmtChipDate(win.todayIso))} onwards. Automatically updates when the date changes.`}</p>
                </div>
                <div style="display:flex;gap:8px;flex-wrap:wrap;">
                    <button type="button" id="pro-sched-edit-avail" class="ew-btn ew-btn-outline ew-btn-sm">Edit Calendar</button>
                    <button type="button" id="pro-sched-refresh" class="ew-btn ew-btn-primary ew-btn-sm">↻ Refresh</button>
                </div>
            </div>

            <div class="ew-subtabs" id="pro-sched-window-tabs" role="tablist" aria-label="Schedule time window" style="margin-bottom:14px;">
                <button type="button" class="ew-subtab ${mode === 'upcoming' ? 'active' : ''}" role="tab" aria-selected="${mode === 'upcoming' ? 'true' : 'false'}" data-sched-window="upcoming">
                    Upcoming &amp; Current (${upcomingRecords.length})
                </button>
                <button type="button" class="ew-subtab ${mode === 'history' ? 'active' : ''}" role="tab" aria-selected="${mode === 'history' ? 'true' : 'false'}" data-sched-window="history">
                    Previous Shoot History · Last 6 Months (${historyRecords.length})
                </button>
            </div>

            <div class="ew-sched-kpis"${mode === 'history' ? ' style="grid-template-columns:repeat(3,minmax(0,1fr));"' : ''}>
                <div class="ew-inv-stat"><div class="ew-inv-stat-val">${totalShoots}</div><div class="ew-inv-stat-lbl">Shoots</div></div>
                <div class="ew-inv-stat"><div class="ew-inv-stat-val">${totalAuds}</div><div class="ew-inv-stat-lbl">Auditions</div></div>
                <div class="ew-inv-stat"><div class="ew-inv-stat-val">${totalEvents}</div><div class="ew-inv-stat-lbl">Events</div></div>
                ${mode === 'history' ? '' : `<div class="ew-inv-stat"><div class="ew-inv-stat-val">${availDays} / ${blockedDays}</div><div class="ew-inv-stat-lbl">Avail / Blocked</div></div>`}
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
                    ${blockDates.length ? `
                    <div class="ew-sched-date-group">
                        <span class="ew-sched-date-grp-lbl is-block">⛔ Blocked / Personal Dates (${blockDates.length}):</span>
                        <div class="ew-sched-date-chips">${renderDateChips(blockDates, 'is-block')}</div>
                    </div>` : ''}
                </div>
            </div>

            <div class="ew-sched-plans-wrap">
                <div class="ew-sched-plans-head">
                    <h2>${mode === 'history' ? 'Past Schedule Plans' : 'Upcoming &amp; Current Schedule Plans'}</h2>
                    <div class="ew-sched-tabs" role="tablist" aria-label="Filter schedule plans">
                        <button type="button" class="ew-sched-tab ${state.scheduleFilter === 'ALL' ? 'active' : ''}" data-sched-filter="ALL">All (${windowRecords.length})</button>
                        <button type="button" class="ew-sched-tab ${state.scheduleFilter === 'SHOOTS' ? 'active' : ''}" data-sched-filter="SHOOTS">Shoots (${totalShoots})</button>
                        <button type="button" class="ew-sched-tab ${state.scheduleFilter === 'AUDITIONS' ? 'active' : ''}" data-sched-filter="AUDITIONS">Auditions (${totalAuds})</button>
                        <button type="button" class="ew-sched-tab ${state.scheduleFilter === 'EVENTS' ? 'active' : ''}" data-sched-filter="EVENTS">Events (${totalEvents})</button>
                        ${totalBrands ? `<button type="button" class="ew-sched-tab ${state.scheduleFilter === 'BRANDS' ? 'active' : ''}" data-sched-filter="BRANDS">Brands (${totalBrands})</button>` : ''}
                        ${totalBlocks ? `<button type="button" class="ew-sched-tab ${state.scheduleFilter === 'BLOCKED' ? 'active' : ''}" data-sched-filter="BLOCKED">Blocked (${totalBlocks})</button>` : ''}
                    </div>
                </div>
                <div class="ew-sched-list">
                    ${planCardsHtml || `<div class="ew-simple-app-empty">${mode === 'history' ? 'No past schedule plans in the last 6 months.' : 'No upcoming or current schedule plans for this filter.'}</div>`}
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

        root.querySelectorAll('[data-sched-window]').forEach((btn) => {
            btn.addEventListener('click', () => {
                const next = btn.dataset.schedWindow === 'history' ? 'history' : 'upcoming';
                if (state.scheduleWindow === next) return;
                state.scheduleWindow = next;
                state.selectedDate = '';
                renderScheduleView(payload);
            });
        });

        root.querySelectorAll('[data-sched-filter]').forEach((btn) => {
            btn.addEventListener('click', () => {
                const next = btn.dataset.schedFilter || 'ALL';
                if (state.scheduleFilter === next) return;
                state.scheduleFilter = next;
                renderScheduleView(payload);
            });
        });

        bindCardInteractions(root.querySelector('.ew-sched-list'));
        ensureEscBound();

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
                type: n.type || '',
                referenceId: n.referenceId ?? n.relatedId ?? null,
                title: n.title || 'Alert',
                message: n.message || '',
                read: Boolean(n.readFlag),
                createdAt: n.createdAt || ''
            })),
            ...(Array.isArray(castNotifs) ? castNotifs : []).map((n) => ({
                source: 'CASTING',
                id: n.id,
                type: n.type || 'CASTING',
                referenceId: n.referenceId ?? n.relatedId ?? n.applicationId ?? null,
                title: n.title || 'Casting Alert',
                message: n.message || '',
                read: Boolean(n.read ?? n.readFlag),
                createdAt: n.createdAt || ''
            })),
            ...(Array.isArray(anns) ? anns : []).map((a) => ({
                source: 'ANNOUNCEMENT',
                id: a.id,
                type: 'ANNOUNCEMENT',
                referenceId: a.id,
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
                ${filtered.map((n, idx) => `
                    <article class="ew-panel pn-notif-card" data-pn-idx="${idx}" style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;flex-wrap:wrap;cursor:pointer;" title="Click to open application / item">
                        <div style="flex:1;min-width:220px;">
                            <div style="display:flex;gap:6px;align-items:center;flex-wrap:wrap;margin-bottom:4px;">
                                <span class="module-tag">${esc(n.source)}</span>
                                ${!n.read ? '<span class="ew-badge pending">NEW</span>' : ''}
                            </div>
                            <strong>${esc(n.title)}</strong>
                            <div class="ew-app-meta" style="margin-top:4px;">${esc(n.message)}</div>
                            <div style="font-size:0.75rem;color:#b91c1c;font-weight:700;margin-top:5px;">Open Application &rarr;</div>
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
        root.querySelectorAll('.pn-read-one').forEach((b) => b.addEventListener('click', async (ev) => {
            ev.stopPropagation();
            const url = b.dataset.src === 'CASTING'
                ? `/api/professional/casting/notifications/${b.dataset.id}/read`
                : `/api/module-notifications/${b.dataset.id}/read`;
            await api(url, { method: 'POST' });
            await loadNotificationsView();
        }));
        root.querySelectorAll('.pn-notif-card').forEach((card) => card.addEventListener('click', async () => {
            const item = filtered[Number(card.dataset.pnIdx)];
            if (!item) return;
            if (!item.read && item.source !== 'ANNOUNCEMENT' && item.id) {
                const url = item.source === 'CASTING'
                    ? `/api/professional/casting/notifications/${item.id}/read`
                    : `/api/module-notifications/${item.id}/read`;
                await api(url, { method: 'POST' }).catch(() => {});
            }
            if (window.EWNotifNavigate) window.EWNotifNavigate(item);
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
            const { todayIso } = getScheduleDateWindow();
            const upcomingShoots = (Array.isArray(shoots) ? shoots : []).filter((s) => {
                const iso = toIsoDate(s?.scheduleDate);
                return !iso || iso >= todayIso;
            });
            setBadge('schedule-nav-badge', upcomingShoots.length);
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
        state.lastScheduleTodayIso = getScheduleDateWindow().todayIso;
        scheduleMidnightRollover();
    });
    if (document.readyState !== 'loading') {
        bindChangePasswordForm();
        refreshBadges();
        state.lastScheduleTodayIso = getScheduleDateWindow().todayIso;
        scheduleMidnightRollover();
    }
    document.addEventListener('visibilitychange', () => {
        if (!document.hidden) handleDateChangeIfNeeded(false);
    });
    window.addEventListener('focus', () => handleDateChangeIfNeeded(false));
})();
