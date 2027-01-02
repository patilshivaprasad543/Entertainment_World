(() => {
    'use strict';

    const $ = (sel) => document.querySelector(sel);
    const $$ = (sel) => Array.from(document.querySelectorAll(sel));

    function esc(v) {
        return String(v ?? '')
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function inr(v) {
        const n = Number(v || 0);
        return '₹' + n.toLocaleString('en-IN', {
            minimumFractionDigits: n % 1 !== 0 ? 2 : 0,
            maximumFractionDigits: 2
        });
    }

    function fmtCompact(v) {
        const n = Number(v || 0);
        if (n >= 1000000) return (n / 1000000).toFixed(2).replace(/\.00$/, '') + 'M';
        if (n >= 1000) return (n / 1000).toFixed(1).replace(/\.0$/, '') + 'K';
        return String(Math.round(n));
    }

    function getBrandId() {
        return window.ewBrandPortal?.getBrandId ? window.ewBrandPortal.getBrandId() : 1;
    }

    function parseDateMs(raw) {
        if (!raw) return 0;
        const d = new Date(String(raw).replace(' ', 'T'));
        return Number.isNaN(d.getTime()) ? 0 : d.getTime();
    }

    async function apiFetch(url) {
        const jwt = sessionStorage.getItem('ew_brand_jwt');
        const res = await fetch(url, {
            credentials: 'same-origin',
            headers: {
                'Content-Type': 'application/json',
                ...(jwt ? { Authorization: 'Bearer ' + jwt } : {})
            }
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return res.json();
    }

    const state = {
        channel: 'all', // 'all' | 'creator' | 'events'
        months: 6,
        selectedCity: 'Bengaluru',
        contracts: [],
        invoices: [],
        paymentsOverview: {},
        sponsorships: [],
        campaigns: [],
        pitches: [],
        videos: [],
        talents: [],
        reviews: [],
        promoAnalytics: {},
        customLogs: []
    };

    function customLogsKey() {
        return `ew_brand_analytics_logs_${getBrandId()}`;
    }

    function loadCustomLogs() {
        try {
            const raw = localStorage.getItem(customLogsKey());
            const arr = raw ? JSON.parse(raw) : [];
            state.customLogs = Array.isArray(arr) ? arr : [];
        } catch (_) {
            state.customLogs = [];
        }
    }

    function saveCustomLog(entry) {
        state.customLogs.unshift(entry);
        try {
            localStorage.setItem(customLogsKey(), JSON.stringify(state.customLogs.slice(0, 40)));
        } catch (_) {}
    }

    function buildSyncedRows() {
        const rows = [];
        const revMap = new Map();
        (state.reviews || []).forEach((r) => {
            const name = String(r.talentName || r.professionalName || '').toLowerCase();
            if (name) revMap.set(name, Number(r.rating || r.overallRating || 5));
        });

        // 1. Sync hired creators / contracts (e.g., EW-CON-0029)
        (state.contracts || []).forEach((c) => {
            const code = c.contractCode || `EW-CON-${c.id}`;
            const name = c.professionalName || c.counterpartyName || 'Creator';
            const pt = String(c.partyType || c.contractType || 'PROFESSIONAL').toUpperCase();
            const isEvent = pt === 'EVENT_SPONSORSHIP' || pt === 'EVENT_MANAGEMENT' || pt === 'EVENT_PRODUCTION';
            const spend = Number(c.paymentAmount || c.totalAmount || c.baseAmount || 0);
            const reach = Number(c.estimatedReach || c.reach || c.views || 0);
            const clicks = Number(c.clicks || 0);
            const leads = Number(c.leads || 0);
            const rating = revMap.get(name.toLowerCase()) || Number(c.rating || 0);
            rows.push({
                name: `${name} — ${code}`,
                type: isEvent ? 'events' : 'creator',
                typeLabel: isEvent ? 'Event Contract' : 'Creator Campaign',
                location: c.eventCity || c.city || 'Pan-India',
                reach,
                clicks,
                leads,
                spend,
                rating: rating > 0 ? rating.toFixed(1) : '—',
                dateRaw: c.countersignedAt || c.signedAt || c.createdAt || ''
            });
        });

        // 2. Sync booked / sponsored events
        (state.sponsorships || []).forEach((a, idx) => {
            const st = String(a.status || '').toUpperCase();
            if (['REJECTED', 'DECLINED', 'CANCELLED'].includes(st)) return;
            const spend = Number(a.agreedAmountInr || a.paidAmountInr || a.amountInr || 0);
            const reach = Number(a.expectedFootfall || a.footfall || 0);
            const clicks = Number(a.qrScans || 0);
            const leads = Number(a.leads || 0);
            const labelName = a.eventTitle || a.eventName || a.title;
            if (!labelName && spend <= 0) return;
            rows.push({
                name: labelName || (a.eventCompanyName ? `${a.eventCompanyName} Event` : 'Event Sponsorship'),
                type: 'events',
                typeLabel: 'Event Sponsorship',
                location: a.city || a.eventCity || 'Pan-India',
                reach,
                clicks,
                leads,
                spend,
                rating: Number(a.rating || 0) > 0 ? Number(a.rating).toFixed(1) : '—',
                dateRaw: a.updatedAt || a.createdAt || ''
            });
        });

        // 3. Sync brand campaigns without a contract row
        (state.campaigns || []).forEach((camp) => {
            const spend = Number(camp.budget || camp.totalEscrowAmount || 0);
            const reach = Number(camp.estimatedReach || camp.reach || camp.views || 0);
            const clicks = Number(camp.clicks || 0);
            const leads = Number(camp.applicantsCount || 0);
            rows.push({
                name: camp.title || `Campaign #${camp.id}`,
                type: 'creator',
                typeLabel: 'Brand Campaign',
                location: camp.location || camp.city || 'Pan-India',
                reach,
                clicks,
                leads,
                spend,
                rating: '—',
                dateRaw: camp.createdAt || ''
            });
        });

        // 4. Sync user-logged engagement metrics
        state.customLogs.forEach((log) => {
            rows.unshift({
                name: log.name,
                type: log.type,
                typeLabel: log.type === 'events' ? 'Events & Location' : 'Creator Campaign',
                location: log.city,
                reach: Number(log.reach || 0),
                clicks: Number(log.clicks || 0),
                leads: Number(log.leads || 0),
                spend: Number(log.spend || 0),
                rating: '5.0',
                dateRaw: log.createdAt || new Date().toISOString()
            });
        });

        // 7. Sync Production House Sponsorships (dedicated category slice)
        (state.sponsorshipTxns || []).forEach((st) => {
            const spend = Number(st.totalAmount || 0);
            if (spend <= 0) return;
            rows.push({
                name: `${st.projectTitle || 'Studio Project'} (${st.milestoneType || 'Sponsorship'})`,
                type: 'sponsorship',
                typeLabel: 'Production Sponsorship',
                location: 'Pan-India',
                reach: 0,
                clicks: 0,
                leads: 0,
                spend,
                rating: '—',
                dateRaw: st.confirmedAt || ''
            });
        });

        // 8. Sync Confirmed Influencer Project Payouts
        (state.onsiteTxns || []).forEach((ot) => {
            const spend = Number(ot.amount || 0);
            if (spend <= 0) return;
            rows.push({
                name: ot.purpose || `Influencer Project #${ot.projectId}`,
                type: 'creator',
                typeLabel: 'Influencer Project',
                location: 'Pan-India',
                reach: 0,
                clicks: 0,
                leads: 0,
                spend,
                rating: '—',
                dateRaw: ot.date || ''
            });
        });

        // 6. Sync Brand Promotions (InfluencerBrandPromotion & BrandPromotionRequest)
        const promoItems = Array.isArray(state.promoAnalytics?.items) ? state.promoAnalytics.items : [];
        promoItems.forEach((p) => {
            const eng = Number(p.likes || 0) + Number(p.comments || 0) + Number(p.shares || 0);
            const r = Number(p.reach || p.views || 0);
            rows.push({
                name: `${p.creatorName || 'Creator'} — ${p.title || 'Brand Promotion'}`,
                type: 'promotions',
                typeLabel: 'Brand Promotion',
                location: 'Social Channels',
                reach: r,
                clicks: eng,
                leads: Number(p.comments || 0),
                spend: Number(p.spend || 0),
                rating: revMap.get(String(p.creatorName || '').toLowerCase()) ? revMap.get(String(p.creatorName || '').toLowerCase()).toFixed(1) : '—',
                dateRaw: p.date || ''
            });
        });

        return rows;
    }

    function computeTotalSpend() {
        const promoSpend = Number(state.promoAnalytics?.totalSpend || 0);
        if (state.channel === 'promotions') return promoSpend;

        const ov = state.paymentsOverview || {};
        const paidPro = Number(ov.summary?.paidInr || 0);
        const invSpend = (state.invoices || []).reduce((s, inv) => {
            const sub = Number(inv.subtotal || 0);
            const gst = Number(inv.gstAmount || 0);
            const tds = sub <= 30000 ? 0 : Number(inv.tdsAmount || 0);
            return s + (sub + gst - tds);
        }, 0);
        const eventSpend = (state.sponsorships || []).reduce((s, a) => s + Number(a.paidAmountInr || a.agreedAmountInr || 0), 0);
        const combined = paidPro + invSpend + eventSpend + promoSpend;
        if (combined > 0) return combined;
        return (state.contracts || []).reduce((s, c) => s + Number(c.paymentAmount || c.totalAmount || 0), 0) + promoSpend;
    }

    function renderKPIs(allRows) {
        const ch = state.channel;
        const filtered = ch === 'all' ? allRows : allRows.filter((r) => r.type === ch);

        const videoViews = (state.videos || []).reduce((s, v) => s + Number(v.viewsCount || v.views || 0), 0);
        const promoReach = filtered.filter((r) => r.type === 'promotions').reduce((s, r) => s + Number(r.reach || 0), 0);
        const creatorReach = filtered.filter((r) => r.type === 'creator').reduce((s, r) => s + Number(r.reach || 0), 0) + videoViews + promoReach;
        const eventFootfall = filtered.filter((r) => r.type === 'events').reduce((s, r) => s + Number(r.reach || 0), 0);
        const totalClicks = filtered.reduce((s, r) => s + Number(r.clicks || 0), 0);
        const totalLeads = filtered.reduce((s, r) => s + Number(r.leads || 0), 0) + (state.pitches || []).length;
        const totalSpend = computeTotalSpend();

        if ($('#anKpiViews')) {
            if (ch === 'creator' || ch === 'promotions') $('#anKpiViews').textContent = fmtCompact(creatorReach);
            else if (ch === 'events') $('#anKpiViews').textContent = fmtCompact(eventFootfall);
            else $('#anKpiViews').textContent = `${fmtCompact(creatorReach)} / ${fmtCompact(eventFootfall)}`;
        }
        if ($('#anKpiClicks')) $('#anKpiClicks').textContent = fmtCompact(totalClicks);
        if ($('#anKpiLeads')) $('#anKpiLeads').textContent = fmtCompact(totalLeads);
        if ($('#anKpiSpend')) $('#anKpiSpend').textContent = inr(totalSpend);

        const activeCount = filtered.length;
        if ($('#anKpiViewsBadge')) $('#anKpiViewsBadge').textContent = activeCount > 0 ? `↑ ${activeCount} synced` : 'Live';
        if ($('#anKpiClicksBadge')) $('#anKpiClicksBadge').textContent = totalClicks > 0 ? '↑ Active' : 'Live';
        if ($('#anKpiLeadsBadge')) $('#anKpiLeadsBadge').textContent = totalLeads > 0 ? '↑ Active' : 'Live';
        if ($('#anKpiSpendBadge')) $('#anKpiSpendBadge').textContent = totalSpend > 0 ? '↑ Synced' : 'Live';
    }

    function renderLineChart(allRows) {
        const box = $('#anLineChartBox');
        if (!box) return;
        const monthsCount = Number($('#anDateRange')?.value || state.months || 6);
        const now = new Date();
        const buckets = [];
        const bucketMap = new Map();

        for (let i = monthsCount - 1; i >= 0; i--) {
            const d = new Date(now.getFullYear(), now.getMonth() - i, 1);
            const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
            const label = d.toLocaleDateString('en-IN', { month: 'short' });
            const item = { key, label, creatorVal: 0, eventVal: 0 };
            buckets.push(item);
            bucketMap.set(key, item);
        }

        const ch = state.channel;
        const rows = ch === 'all' ? allRows : allRows.filter((r) => r.type === ch);
        rows.forEach((r) => {
            const ms = parseDateMs(r.dateRaw) || Date.now();
            const d = new Date(ms);
            const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
            const b = bucketMap.get(key);
            if (!b) return;
            if (r.type === 'events') b.eventVal += Number(r.reach || 0) + Number(r.leads || 0);
            else b.creatorVal += Number(r.reach || 0) + Number(r.clicks || 0);
        });

        const seriesA = buckets.map((b) => Math.round(b.creatorVal / 100) / 10);
        const seriesB = buckets.map((b) => Math.round(b.eventVal / 100) / 10);
        const W = 320, H = 165, padX = 24, padY = 18;
        const maxY = Math.max(10, ...seriesA, ...seriesB);
        const stepX = buckets.length > 1 ? (W - padX * 2) / (buckets.length - 1) : 0;
        const toX = (i) => padX + i * stepX;
        const toY = (v) => H - padY - ((v / maxY) * (H - padY * 2));

        const buildPath = (arr) => arr.map((v, i) => `${i === 0 ? 'M' : 'L'} ${toX(i).toFixed(1)} ${toY(v).toFixed(1)}`).join(' ');
        const gridLines = [0.25, 0.5, 0.75, 1].map((f) => {
            const y = (H - padY - f * (H - padY * 2)).toFixed(1);
            return `<line x1="${padX}" y1="${y}" x2="${W - padX}" y2="${y}" stroke="#f1f5f9" stroke-width="1" />`;
        }).join('');

        const dotsA = seriesA.map((v, i) => `<circle cx="${toX(i).toFixed(1)}" cy="${toY(v).toFixed(1)}" r="3.5" fill="#b91c1c" stroke="#fff" stroke-width="1.5"><title>${buckets[i].label} Creator: ${v}K</title></circle>`).join('');
        const dotsB = seriesB.map((v, i) => `<circle cx="${toX(i).toFixed(1)}" cy="${toY(v).toFixed(1)}" r="3.5" fill="#f59e0b" stroke="#fff" stroke-width="1.5"><title>${buckets[i].label} Events: ${v}K</title></circle>`).join('');
        const xLabels = buckets.map((b, i) => `<text x="${toX(i).toFixed(1)}" y="${H - 2}" text-anchor="middle" font-size="10" font-weight="600" fill="#64748b">${esc(b.label)}</text>`).join('');

        box.innerHTML = `
            <svg viewBox="0 0 ${W} ${H}" style="width:100%;height:175px;display:block;overflow:visible">
                ${gridLines}
                <path d="${buildPath(seriesB)}" fill="none" stroke="#f59e0b" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" />
                <path d="${buildPath(seriesA)}" fill="none" stroke="#b91c1c" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" />
                ${dotsB}
                ${dotsA}
                ${xLabels}
            </svg>
        `;
    }

    function renderDonut(allRows) {
        const box = $('#anDonutBox');
        if (!box) return;
        const creatorCount = allRows.filter((r) => r.type === 'creator').length + (state.videos || []).length;
        const eventSponsorCount = (state.sponsorships || []).length;
        const eventContractCount = allRows.filter((r) => r.type === 'events').length;
        const pitchCount = (state.pitches || []).length;
        const invCount = (state.invoices || []).length;

        const rawCounts = [
            { label: 'Creator Videos', val: creatorCount, color: '#b91c1c' },
            { label: 'Sponsored Events', val: eventSponsorCount, color: '#dc2626' },
            { label: 'On-Ground Activations', val: eventContractCount, color: '#d97706' },
            { label: 'Live Appearances', val: pitchCount, color: '#f59e0b' },
            { label: 'Other', val: invCount, color: '#C7D2FE' }
        ];
        const total = rawCounts.reduce((s, c) => s + c.val, 0);
        const segments = rawCounts.map((c) => ({
            ...c,
            pct: total > 0 ? Math.round((c.val / total) * 100) : 0
        }));

        const r = 46, cx = 60, cy = 60, circ = 2 * Math.PI * r;
        let offset = 0;
        const arcs = total > 0
            ? segments.map((s) => {
                const len = (s.pct / 100) * circ;
                const el = `<circle cx="${cx}" cy="${cy}" r="${r}" fill="none" stroke="${s.color}" stroke-width="18" stroke-dasharray="${len.toFixed(2)} ${(circ - len).toFixed(2)}" stroke-dashoffset="${(-offset).toFixed(2)}" transform="rotate(-90 ${cx} ${cy})" />`;
                offset += len;
                return el;
            }).join('')
            : `<circle cx="${cx}" cy="${cy}" r="${r}" fill="none" stroke="#e2e8f0" stroke-width="18" />`;

        box.innerHTML = `
            <svg viewBox="0 0 120 120" style="width:124px;height:124px;flex-shrink:0">
                ${arcs}
                <text x="60" y="57" text-anchor="middle" font-size="14" font-weight="800" fill="#6e1111">${total > 0 ? '100%' : '0%'}</text>
                <text x="60" y="71" text-anchor="middle" font-size="8.5" font-weight="600" fill="#64748b">${total} items</text>
            </svg>
            <div class="an-donut-legend">
                ${segments.map((s) => `
                    <div class="an-donut-row">
                        <span><i class="an-dot" style="background:${s.color}"></i>${esc(s.label)}</span>
                        <strong>${s.pct}%</strong>
                    </div>
                `).join('')}
            </div>
        `;
    }

    function renderTopCampaigns(allRows) {
        const box = $('#anTopCampaignsBox');
        if (!box) return;
        const ch = state.channel;
        const rows = (ch === 'all' ? allRows : allRows.filter((r) => r.type === ch))
            .slice()
            .sort((a, b) => Number(b.spend || 0) - Number(a.spend || 0))
            .slice(0, 4);

        if (!rows.length) {
            box.innerHTML = `<div class="muted" style="font-size:13px;padding:12px 0">No active contracts or events yet.</div>`;
            return;
        }
        const maxSpend = Math.max(1000, ...rows.map((r) => Number(r.spend || 0)));

        box.innerHTML = rows.map((r) => {
            const pct = Math.max(15, Math.min(100, Math.round((Number(r.spend || 0) / maxSpend) * 100)));
            return `
                <div class="an-prog-item">
                    <div class="an-prog-top">
                        <span style="font-weight:700;color:#6e1111;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(r.name)}</span>
                        <strong style="color:#b91c1c;white-space:nowrap">${inr(r.spend)}</strong>
                    </div>
                    <div class="an-prog-track"><div class="an-prog-fill" style="width:${pct}%"></div></div>
                </div>
            `;
        }).join('');
    }

    function renderLocations(allRows) {
        const box = $('#anLocationGrid');
        if (!box) return;
        const cityMap = new Map();

        const ensureCity = (raw) => {
            const name = String(raw || '').trim();
            if (!name || name.toLowerCase() === 'pan-india') return null;
            const key = name.toLowerCase();
            if (!cityMap.has(key)) cityMap.set(key, { name, creatorCount: 0, footfall: 0, leads: 0 });
            return cityMap.get(key);
        };

        (state.talents || []).forEach((t) => {
            const c = ensureCity(t.city);
            if (c) c.creatorCount += 1;
        });

        allRows.forEach((r) => {
            const c = ensureCity(r.location);
            if (!c) return;
            if (r.type === 'events') c.footfall += Number(r.reach || 0);
            else c.creatorCount += 1;
            c.leads += Number(r.leads || 0);
        });

        const cities = [...cityMap.values()];
        if (!cities.length) {
            box.innerHTML = '<div class="muted" style="font-size:13px;padding:12px 0">No city engagement data yet. Click "+ Log City" to record location metrics.</div>';
            return;
        }
        const totalCreators = Math.max(1, cities.reduce((s, c) => s + c.creatorCount, 0));

        box.innerHTML = cities.map((c) => {
            const pct = Math.round((c.creatorCount / totalCreators) * 100);
            return `
                <div class="an-city-tile ${state.selectedCity === c.name ? 'active' : ''}" data-city="${esc(c.name)}">
                    <div class="an-city-name"><span>📍</span><span>${esc(c.name)}</span></div>
                    <div class="an-city-stat"><span>Creator Audience</span><strong>${pct}%</strong></div>
                    <div class="an-city-stat"><span>Event Footfall</span><strong>${fmtCompact(c.footfall)}</strong></div>
                    <div class="an-city-stat"><span>Local Leads</span><strong style="color:#b91c1c">${fmtCompact(c.leads)}</strong></div>
                </div>
            `;
        }).join('');

        box.querySelectorAll('.an-city-tile').forEach((tile) => {
            tile.onclick = () => {
                state.selectedCity = tile.dataset.city;
                renderLocations(allRows);
            };
        });
    }

    function renderPerfTable(allRows) {
        const tbody = $('#anPerfTableBody');
        if (!tbody) return;
        const ch = state.channel;
        const rows = ch === 'all' ? allRows : allRows.filter((r) => r.type === ch);

        if (!rows.length) {
            tbody.innerHTML = `<tr><td colspan="7" class="muted" style="text-align:center;padding:22px">No synced creator contracts or event bookings match this filter yet.</td></tr>`;
            return;
        }

        tbody.innerHTML = rows.map((r) => `
            <tr>
                <td><strong>${esc(r.name)}</strong></td>
                <td><span class="an-type-pill ${r.type === 'events' ? 'an-type-event' : 'an-type-creator'}">${esc(r.typeLabel)}</span></td>
                <td>📍 ${esc(r.location)}</td>
                <td>${fmtCompact(r.reach)}</td>
                <td><strong style="color:#b91c1c">${fmtCompact(r.leads)}</strong></td>
                <td><strong>${inr(r.spend)}</strong></td>
                <td><span style="color:#d97706;font-weight:800">${r.rating !== '—' ? '★ ' + esc(r.rating) : '—'}</span></td>
            </tr>
        `).join('');
    }

    function renderAll() {
        const allRows = buildSyncedRows();
        renderKPIs(allRows);
        renderLineChart(allRows);
        renderDonut(allRows);
        renderTopCampaigns(allRows);
        renderLocations(allRows);
        renderPerfTable(allRows);
    }

    async function loadAnalyticsData() {
        const brandId = getBrandId();
        loadCustomLogs();
        const [contractsRes, invoices, overview, sponsorships, campaigns, pitches, videos, talents, reviews, promoAnalytics, sponsorshipTxns, onsiteTxns] = await Promise.all([
            apiFetch(`/api/v1/brand/${brandId}/contracts?status=ALL&q=`).catch(() => ({ contracts: [] })),
            apiFetch(`/api/v1/brand/${brandId}/invoices`).catch(() => []),
            apiFetch('/api/v1/brand/payments/overview').catch(() => ({})),
            apiFetch('/api/brand/sponsorships/applications').catch(() => []),
            apiFetch(`/api/v1/brand/${brandId}/campaigns`).catch(() => []),
            apiFetch(`/api/v1/brand/${brandId}/pitches`).catch(() => []),
            apiFetch(`/api/v1/brand/${brandId}/videos`).catch(() => []),
            apiFetch(`/api/v1/brand/${brandId}/talents`).catch(() => []),
            apiFetch(`/api/v1/brand/${brandId}/reviews`).catch(() => []),
            apiFetch(`/api/v1/brand/${brandId}/promotions/analytics`).catch(() => ({})),
            apiFetch(`/api/v1/brand/${brandId}/sponsorship-transactions`).catch(() => []),
            apiFetch(`/api/v1/influencer-projects/brand/${brandId}/confirmed-transactions`).catch(() => [])
        ]);

        state.contracts = Array.isArray(contractsRes?.contracts) ? contractsRes.contracts : (Array.isArray(contractsRes) ? contractsRes : []);
        state.invoices = Array.isArray(invoices) ? invoices : [];
        state.paymentsOverview = overview || {};
        state.sponsorships = Array.isArray(sponsorships) ? sponsorships : [];
        state.campaigns = Array.isArray(campaigns) ? campaigns : [];
        state.pitches = Array.isArray(pitches) ? pitches : [];
        state.videos = Array.isArray(videos) ? videos : [];
        state.talents = Array.isArray(talents) ? talents : [];
        state.reviews = Array.isArray(reviews) ? reviews : [];
        state.promoAnalytics = promoAnalytics || {};
        state.sponsorshipTxns = Array.isArray(sponsorshipTxns) ? sponsorshipTxns : [];
        state.onsiteTxns = Array.isArray(onsiteTxns) ? onsiteTxns : [];

        renderAll();
    }

    function openLogModal(defaultCity) {
        const m = $('#anLogMetricsModal');
        if (!m) return;
        if (defaultCity && $('#anLogCity')) $('#anLogCity').value = defaultCity;
        if ($('#anModalStatus')) $('#anModalStatus').textContent = '';
        m.hidden = false;
    }

    function closeLogModal() {
        const m = $('#anLogMetricsModal');
        if (m) m.hidden = true;
    }

    function bindEvents() {
        $$('.an-pill').forEach((btn) => {
            btn.addEventListener('click', () => {
                $$('.an-pill').forEach((b) => b.classList.remove('active'));
                btn.classList.add('active');
                state.channel = btn.dataset.anChannel || 'all';
                renderAll();
            });
        });

        $('#anDateRange')?.addEventListener('change', (e) => {
            state.months = Number(e.target.value || 6);
            renderLineChart(buildSyncedRows());
        });

        $('#anOpenLogBtn')?.addEventListener('click', () => openLogModal());
        $('#anAddCityMetricBtn')?.addEventListener('click', () => openLogModal(state.selectedCity));
        $('#anModalClose')?.addEventListener('click', closeLogModal);
        $('#anModalCancel')?.addEventListener('click', closeLogModal);

        $('#anLogMetricsForm')?.addEventListener('submit', (e) => {
            e.preventDefault();
            const entry = {
                name: $('#anLogName')?.value?.trim() || 'Logged Campaign',
                type: $('#anLogType')?.value || 'creator',
                city: $('#anLogCity')?.value || 'Bengaluru',
                reach: Number($('#anLogReach')?.value || 0),
                clicks: Number($('#anLogClicks')?.value || 0),
                leads: Number($('#anLogLeads')?.value || 0),
                createdAt: new Date().toISOString()
            };
            saveCustomLog(entry);
            e.target.reset();
            if ($('#anModalStatus')) $('#anModalStatus').textContent = 'Engagement metrics saved & synced!';
            renderAll();
            setTimeout(closeLogModal, 500);
        });
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', bindEvents);
    } else {
        bindEvents();
    }

    window.ewBrandAnalytics = {
        load: loadAnalyticsData
    };
})();
