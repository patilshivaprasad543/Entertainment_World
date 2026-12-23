(() => {
  'use strict';

  const pad = (n) => String(n).padStart(2, '0');
  const toIso = (d) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;

  function escHtml(v) {
    return String(v ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function showWarn(warnEl, msg) {
    if (!warnEl) return;
    if (!msg) {
      warnEl.style.display = 'none';
      warnEl.textContent = '';
      return;
    }
    warnEl.style.display = 'block';
    warnEl.textContent = msg;
  }

  /**
   * Mounts an interactive Red (Booked) / Green (Available) month calendar inside containerEl.
   * Supports selecting 1 or multiple [Start Date -> End Date] ranges (e.g. 10->11 and 24->25)
   * via "+ Add Date Range", with 1st click = Start Date and 2nd click = End Date.
   */
  function mount(containerEl, initialOpts = {}) {
    if (!containerEl) return null;

    let opts = { ...initialOpts };
    const now = new Date();
    const todayIso = toIso(now);
    let viewYear = now.getFullYear();
    let viewMonth = now.getMonth();

    const initStart = opts.startInput?.value || '';
    const initEnd = opts.endInput?.value || '';
    if (initStart && /^\d{4}-\d{2}-\d{2}$/.test(initStart) && initStart >= todayIso) {
      const [y, m] = initStart.split('-').map(Number);
      viewYear = y;
      viewMonth = m - 1;
    }

    let entriesByDate = new Map();
    let ranges = [{ startDate: initStart, endDate: initEnd }];
    let activeIdx = 0;
    let pickTarget = 'start';
    let syncingInputs = false;

    containerEl.innerHTML = `
      <div class="ew-avail-cal-wrap" style="padding:12px 14px; border-radius:12px; border:1px solid #e2e8f0; background:#faf8f5; margin-top:4px;">
        <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:8px; margin-bottom:8px;">
          <div>
            <strong class="ew-cal-title" style="font-size:0.9rem; color:#0f172a;">${escHtml(opts.title || 'Availability Calendar')}</strong>
            <div class="ew-cal-sub" style="font-size:0.78rem; color:#64748b;">${escHtml(opts.subtitle || (opts.readOnly ? 'View available (green) and booked/unavailable (red) dates' : '1st click = Start Date · 2nd click = End Date · Extend with + Add Date Range'))}</div>
          </div>
          <div style="display:flex; align-items:center; gap:6px;">
            <button type="button" class="ew-cal-prev btn btn-outline-dark btn-sm btn-secondary" style="padding:4px 9px; font-size:0.8rem;">&larr;</button>
            <strong class="ew-cal-month" style="font-size:0.84rem; min-width:124px; text-align:center;"></strong>
            <button type="button" class="ew-cal-next btn btn-outline-dark btn-sm btn-secondary" style="padding:4px 9px; font-size:0.8rem;">&rarr;</button>
          </div>
        </div>
        <div class="ew-cal-ranges-panel" style="${opts.readOnly ? 'display:none;' : ''} padding:8px 10px; border-radius:9px; background:#fff; border:1px solid #e2e8f0; margin-bottom:9px;">
          <div style="display:flex; align-items:center; justify-content:space-between; flex-wrap:wrap; gap:6px; margin-bottom:6px;">
            <span class="ew-cal-step-hint" style="color:#0f766e; font-weight:700; font-size:0.76rem;">Range 1 — 1st click: Select Start Date</span>
            <div style="display:flex; gap:6px; align-items:center;">
              <button type="button" class="ew-cal-add-range" style="${opts.singleDate ? 'display:none;' : ''} padding:3px 9px; border-radius:7px; border:1px solid #0f766e; background:#f0fdfa; color:#0f766e; font-size:0.74rem; font-weight:700; cursor:pointer;">+ Add Date Range</button>
              <button type="button" class="ew-cal-clear" style="padding:3px 8px; border-radius:7px; border:1px solid #e2e8f0; background:#fff; color:#64748b; font-size:0.74rem; cursor:pointer;">Clear${opts.singleDate ? '' : ' All'}</button>
            </div>
          </div>
          <div class="ew-cal-ranges-list" style="display:flex; flex-wrap:wrap; gap:6px;"></div>
        </div>
        <div style="display:grid; grid-template-columns:repeat(7,1fr); gap:4px; text-align:center; font-size:0.72rem; font-weight:700; color:#64748b; margin-bottom:4px;">
          <span>Sun</span><span>Mon</span><span>Tue</span><span>Wed</span><span>Thu</span><span>Fri</span><span>Sat</span>
        </div>
        <div class="ew-cal-grid" style="display:grid; grid-template-columns:repeat(7,1fr); gap:4px;"></div>
        <div class="ew-cal-warn" style="display:none; margin-top:8px; padding:7px 10px; border-radius:8px; background:#fef2f2; border:1px solid #fecaca; color:#b91c1c; font-size:0.78rem; font-weight:600;"></div>
        <div style="display:flex; gap:14px; flex-wrap:wrap; align-items:center; margin-top:10px; font-size:0.76rem; color:#475569;">
          <span style="display:inline-flex; align-items:center; gap:5px;"><span style="width:11px; height:11px; border-radius:3px; background:#16a34a; display:inline-block;"></span> ${opts.readOnly ? 'Available' : 'Available (Click to select)'}</span>
          <span style="display:inline-flex; align-items:center; gap:5px;"><span style="width:11px; height:11px; border-radius:3px; background:#dc2626; display:inline-block;"></span> Booked / Unavailable</span>
          <span class="ew-cal-counts" style="margin-left:auto; font-weight:600;"></span>
        </div>
      </div>
    `;

    const titleEl = containerEl.querySelector('.ew-cal-title');
    const subEl = containerEl.querySelector('.ew-cal-sub');
    const monthEl = containerEl.querySelector('.ew-cal-month');
    const gridEl = containerEl.querySelector('.ew-cal-grid');
    const warnEl = containerEl.querySelector('.ew-cal-warn');
    const countsEl = containerEl.querySelector('.ew-cal-counts');
    const prevBtn = containerEl.querySelector('.ew-cal-prev');
    const nextBtn = containerEl.querySelector('.ew-cal-next');
    const addRangeBtn = containerEl.querySelector('.ew-cal-add-range');
    const clearBtn = containerEl.querySelector('.ew-cal-clear');
    const rangesListEl = containerEl.querySelector('.ew-cal-ranges-list');
    const stepHintEl = containerEl.querySelector('.ew-cal-step-hint');

    const isBookedStatus = (st) => {
      const s = String(st || '').toUpperCase();
      return s === 'BOOKED' || s === 'BLOCKED';
    };

    const hasBookedInRange = (sIso, eIso) => {
      for (const [bIso, bEnt] of entriesByDate.entries()) {
        if (bIso >= sIso && bIso <= eIso && isBookedStatus(bEnt.status)) {
          return true;
        }
      }
      return false;
    };

    const getNormalizedRanges = () => ranges
      .filter((r) => r && r.startDate)
      .map((r) => ({
        startDate: r.startDate,
        endDate: r.endDate && r.endDate >= r.startDate ? r.endDate : r.startDate
      }));

    const syncFormInputs = () => {
      const valid = getNormalizedRanges();
      syncingInputs = true;
      try {
        if (opts.startInput) {
          const minStart = valid.length ? valid.map((r) => r.startDate).sort()[0] : '';
          opts.startInput.value = minStart;
          opts.startInput.dispatchEvent(new Event('change', { bubbles: true }));
        }
        if (opts.endInput) {
          const maxEnd = valid.length ? valid.map((r) => r.endDate).sort().slice(-1)[0] : '';
          opts.endInput.value = maxEnd;
          opts.endInput.dispatchEvent(new Event('change', { bubbles: true }));
        }
      } finally {
        syncingInputs = false;
      }
      if (typeof opts.onRangesChange === 'function') {
        opts.onRangesChange(valid);
      }
    };

    const renderRangePills = () => {
      if (!rangesListEl) return;
      if (activeIdx >= ranges.length) activeIdx = Math.max(0, ranges.length - 1);
      rangesListEl.innerHTML = ranges.map((r, idx) => {
        const isActive = idx === activeIdx;
        const startActive = isActive && pickTarget === 'start';
        const endActive = isActive && pickTarget === 'end';
        const pillWrapStyle = isActive
          ? 'border:1.5px solid #9f1239; background:#fff1f2;'
          : 'border:1px solid #cbd5e1; background:#f8fafc;';
        const btnBase = 'padding:2px 6px; border-radius:5px; font-size:0.74rem; font-weight:700; cursor:pointer;';
        const startStyle = startActive
          ? `${btnBase} border:1px solid #9f1239; background:#9f1239; color:#fff;`
          : `${btnBase} border:1px solid #cbd5e1; background:#fff; color:#334155;`;
        const endStyle = endActive
          ? `${btnBase} border:1px solid #9f1239; background:#9f1239; color:#fff;`
          : `${btnBase} border:1px solid #cbd5e1; background:#fff; color:#334155;`;
        return `
          <div style="display:inline-flex; align-items:center; gap:5px; padding:4px 7px; border-radius:8px; ${pillWrapStyle} font-size:0.75rem;">
            <strong style="color:${isActive ? '#9f1239' : '#475569'};">R${idx + 1}:</strong>
            <button type="button" class="ew-cr-pick" data-idx="${idx}" data-target="start" style="${startStyle}" title="Click then pick Start Date">S: ${escHtml(r.startDate || '—')}</button>
            <span style="color:#64748b;">&rarr;</span>
            ${opts.endInput ? `<button type="button" class="ew-cr-pick" data-idx="${idx}" data-target="end" style="${endStyle}" title="Click then pick End Date">E: ${escHtml(r.endDate || '—')}</button>` : ''}
            ${ranges.length > 1 ? `<button type="button" class="ew-cr-remove" data-idx="${idx}" style="border:0; background:none; color:#dc2626; font-weight:800; cursor:pointer; padding:0 3px; font-size:0.86rem;" title="Remove range">&times;</button>` : ''}
          </div>
        `;
      }).join('');

      rangesListEl.querySelectorAll('.ew-cr-pick').forEach((btn) => btn.addEventListener('click', () => {
        activeIdx = Number(btn.dataset.idx);
        pickTarget = btn.dataset.target || 'start';
        drawGrid();
      }));
      rangesListEl.querySelectorAll('.ew-cr-remove').forEach((btn) => btn.addEventListener('click', () => {
        const idx = Number(btn.dataset.idx);
        if (ranges.length <= 1) return;
        ranges.splice(idx, 1);
        activeIdx = Math.min(activeIdx, ranges.length - 1);
        pickTarget = ranges[activeIdx]?.startDate && !ranges[activeIdx]?.endDate ? 'end' : 'start';
        syncFormInputs();
        drawGrid();
      }));

      if (stepHintEl) {
        const cur = ranges[activeIdx] || {};
        const label = `Range ${activeIdx + 1}`;
        if (!opts.endInput) {
          if (opts.singleDate) {
            stepHintEl.textContent = cur.startDate
              ? `Selected Date: ${cur.startDate} (click any green date to change)`
              : 'Click any green date to select';
          } else {
            stepHintEl.textContent = cur.startDate ? `${label} selected: ${cur.startDate} (click "+ Add Date Range" to add more)` : `${label} — Click a green date`;
          }
        } else if (pickTarget === 'end' && cur.startDate) {
          stepHintEl.textContent = `${label} — 2nd click: Select End Date (for 1-day, click same date)`;
        } else if (cur.startDate && cur.endDate) {
          const cnt = getNormalizedRanges().length;
          stepHintEl.textContent = `${cnt} Range${cnt > 1 ? 's' : ''} selected · Click "+ Add Date Range" to extend`;
        } else {
          stepHintEl.textContent = `${label} — 1st click: Select Start Date`;
        }
      }
    };

    const drawGrid = () => {
      const firstOfMonth = new Date(viewYear, viewMonth, 1);
      if (monthEl) {
        monthEl.textContent = firstOfMonth.toLocaleString('en-IN', { month: 'long', year: 'numeric' });
      }
      renderRangePills();
      if (!gridEl) return;
      gridEl.innerHTML = '';

      const firstDay = firstOfMonth.getDay();
      const daysInMonth = new Date(viewYear, viewMonth + 1, 0).getDate();
      for (let i = 0; i < firstDay; i++) {
        gridEl.appendChild(document.createElement('div'));
      }

      const validRanges = getNormalizedRanges();
      const multiMode = ranges.length > 1 || validRanges.length > 1;
      let greenCount = 0;
      let redCount = 0;
      let overlapWarn = false;

      for (let d = 1; d <= daysInMonth; d++) {
        const iso = `${viewYear}-${pad(viewMonth + 1)}-${pad(d)}`;
        const isPast = iso < todayIso;
        const entry = entriesByDate.get(iso);
        const booked = !isPast && entry && isBookedStatus(entry.status);

        // Find matching ranges for this cell
        const edgeTags = [];
        let inAnyRange = false;
        let isAnyEdge = false;
        if (!isPast) {
          ranges.forEach((r, idx) => {
            if (!r || !r.startDate) return;
            const s = r.startDate;
            const e = r.endDate && r.endDate >= s ? r.endDate : s;
            if (iso >= s && iso <= e) inAnyRange = true;
            const prefix = multiMode ? `${idx + 1}:` : '';
            if (iso === s && r.endDate && iso === r.endDate) {
              isAnyEdge = true;
              edgeTags.push(multiMode ? `S/E${idx + 1}` : 'Start/End');
            } else if (iso === s) {
              isAnyEdge = true;
              edgeTags.push(multiMode ? `S${idx + 1}` : 'Start');
            } else if (r.endDate && iso === r.endDate) {
              isAnyEdge = true;
              edgeTags.push(multiMode ? `E${idx + 1}` : 'End');
            }
          });
        }

        if (!isPast) {
          if (booked) redCount++;
          else greenCount++;
          if (booked && inAnyRange) overlapWarn = true;
        }

        const cell = document.createElement('button');
        cell.type = 'button';
        const tag = edgeTags.join(' ');
        cell.innerHTML = tag
          ? `<span style="display:block; line-height:1.1;">${d}</span><span style="display:block; font-size:0.58rem; line-height:1; opacity:0.95;">${escHtml(tag)}</span>`
          : String(d);

        let bg = 'rgba(148,163,184,0.12)';
        let color = '#94a3b8';
        let border = '1px solid transparent';
        let cursor = 'not-allowed';

        if (!isPast) {
          if (booked) {
            bg = '#fee2e2';
            color = '#b91c1c';
            border = '1px solid #f87171';
            cursor = 'not-allowed';
            const fmtNote = typeof opts.formatBookedNote === 'function'
              ? opts.formatBookedNote(entry)
              : (typeof window.EW_FORMAT_BOOKED_NOTE === 'function' ? window.EW_FORMAT_BOOKED_NOTE(entry) : (entry?.note || ''));
            cell.title = `${iso}: ${fmtNote || 'Unavailable'}`;
          } else if (isAnyEdge) {
            bg = '#15803d';
            color = '#ffffff';
            border = '2px solid #9f1239';
            cursor = 'pointer';
            cell.title = `${iso}: ${tag}`;
          } else if (inAnyRange) {
            bg = '#bbf7d0';
            color = '#14532d';
            border = '1px solid #16a34a';
            cursor = 'pointer';
            cell.title = `${iso}: Selected range`;
          } else {
            bg = '#dcfce7';
            color = '#15803d';
            border = '1px solid #4ade80';
            cursor = 'pointer';
            const cur = ranges[activeIdx] || {};
            cell.title = pickTarget === 'end' && cur.startDate
              ? `${iso}: Click to set Range ${activeIdx + 1} End Date`
              : `${iso}: Click to set Range ${activeIdx + 1} Start Date`;
          }
        } else {
          cell.disabled = true;
          cell.title = `${iso}: Past date`;
        }

        const weight = inAnyRange ? '800' : '600';
        cell.style.cssText = `padding:${tag ? '3px 2px' : '6px 4px'}; text-align:center; border-radius:7px; font-size:0.78rem; font-weight:${weight}; background:${bg}; color:${color}; border:${border}; cursor:${cursor}; min-height:31px;`;

        if (!isPast) {
          cell.addEventListener('click', () => {
            if (booked) {
              const fmtNote = typeof opts.formatBookedNote === 'function'
                ? opts.formatBookedNote(entry)
                : (typeof window.EW_FORMAT_BOOKED_NOTE === 'function' ? window.EW_FORMAT_BOOKED_NOTE(entry) : (entry?.note || ''));
              const msg = `⚠️ ${iso} — ${fmtNote || 'Unavailable'}. Pick a green date to avoid rejection.`;
              showWarn(warnEl, msg);
              if (typeof opts.onBlockedClick === 'function') opts.onBlockedClick(iso, entry);
              return;
            }
            showWarn(warnEl, '');
            if (opts.readOnly) {
              if (typeof opts.onDateSelect === 'function') opts.onDateSelect(iso);
              return;
            }
            if (!ranges[activeIdx]) ranges[activeIdx] = { startDate: '', endDate: '' };
            const cur = ranges[activeIdx];
            if (opts.endInput && pickTarget === 'end' && cur.startDate) {
              if (iso < cur.startDate) {
                cur.startDate = iso;
                cur.endDate = '';
                pickTarget = 'end';
              } else if (hasBookedInRange(cur.startDate, iso)) {
                showWarn(warnEl, `⚠️ Selected range ${cur.startDate} → ${iso} includes a booked (red) date. Pick a contiguous green range.`);
                return;
              } else {
                cur.endDate = iso;
                pickTarget = 'start';
              }
            } else {
              cur.startDate = iso;
              if (opts.endInput) {
                cur.endDate = '';
                pickTarget = 'end';
              } else {
                cur.endDate = iso;
                pickTarget = 'start';
              }
            }
            syncFormInputs();
            if (typeof opts.onDateSelect === 'function') opts.onDateSelect(iso);
            drawGrid();
          });
        }
        gridEl.appendChild(cell);
      }

      if (countsEl) {
        countsEl.textContent = `${greenCount} Available • ${redCount} Booked`;
      }
      if (overlapWarn) {
        showWarn(warnEl, '⚠️ One of your selected ranges overlaps with a booked (red) date. Choose green dates to avoid rejection.');
      } else {
        showWarn(warnEl, '');
      }
    };

    const loadAndDraw = async () => {
      const startIso = toIso(new Date(viewYear, viewMonth, 1));
      const endIso = toIso(new Date(viewYear, viewMonth + 1, 0));
      entriesByDate = new Map();
      if (typeof opts.fetchMonthAvailability === 'function') {
        try {
          const rows = await opts.fetchMonthAvailability(startIso, endIso);
          (Array.isArray(rows) ? rows : []).forEach((r) => {
            if (r && r.date) entriesByDate.set(String(r.date).slice(0, 10), r);
          });
        } catch (_) {
          // Graceful fallback
        }
      }
      drawGrid();
    };

    addRangeBtn?.addEventListener('click', () => {
      const last = ranges[ranges.length - 1];
      if (last && !last.startDate) {
        activeIdx = ranges.length - 1;
        pickTarget = 'start';
        showWarn(warnEl, `Please pick Start & End dates for Range ${activeIdx + 1} first.`);
        drawGrid();
        return;
      }
      ranges.push({ startDate: '', endDate: '' });
      activeIdx = ranges.length - 1;
      pickTarget = 'start';
      showWarn(warnEl, '');
      drawGrid();
    });

    clearBtn?.addEventListener('click', () => {
      ranges = [{ startDate: '', endDate: '' }];
      activeIdx = 0;
      pickTarget = 'start';
      showWarn(warnEl, '');
      syncFormInputs();
      drawGrid();
    });

    prevBtn?.addEventListener('click', () => {
      const minYear = now.getFullYear();
      const minMonth = now.getMonth();
      if (viewYear < minYear || (viewYear === minYear && viewMonth <= minMonth)) return;
      viewMonth -= 1;
      if (viewMonth < 0) { viewMonth = 11; viewYear -= 1; }
      loadAndDraw();
    });

    nextBtn?.addEventListener('click', () => {
      viewMonth += 1;
      if (viewMonth > 11) { viewMonth = 0; viewYear += 1; }
      loadAndDraw();
    });

    const handleManualInputChange = () => {
      if (syncingInputs) return;
      if (ranges.length === 1) {
        ranges[0].startDate = opts.startInput?.value || '';
        ranges[0].endDate = opts.endInput?.value || '';
      }
      drawGrid();
    };
    opts.startInput?.addEventListener('change', handleManualInputChange);
    opts.endInput?.addEventListener('change', handleManualInputChange);

    loadAndDraw();

    return {
      refresh(nextOpts = {}) {
        opts = { ...opts, ...nextOpts };
        if (titleEl && opts.title) titleEl.textContent = opts.title;
        if (subEl && opts.subtitle) subEl.textContent = opts.subtitle;
        loadAndDraw();
      },
      getRanges: getNormalizedRanges,
      redraw: drawGrid
    };
  }

  window.EWAvailabilityCalendar = { mount };
})();
