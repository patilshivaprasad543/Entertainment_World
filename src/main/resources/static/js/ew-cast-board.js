/**
 * Role-by-Role Character Breakdown & Cast Board (Kanban & Grid)
 * for Casting Company Dashboard.
 */
(() => {
  const ACTOR_ROLE_TYPES = [
    'Lead Actor / Hero',
    'Lead Actress / Heroine',
    'Fresh Face / Newcomer',
    'Senior Artist / Veteran',
    'Villain / Antagonist',
    'Comedian / Comedy Artist',
    'Side / Supporting Actor',
    'Character Artist',
    'Child Artist',
    'Action / Stunt Artist',
    'Romantic / Drama Actor',
    'Theatre / Stage Artist',
    'Cameo / Guest Artist',
    'Junior / Background Artist',
    'Voice-over / Dubbing Artist',
    'Dancer / Performer',
    'Item Dancer',
    'Model / Commercial Face'
  ];

  const STAGE_META = {
    OPEN: { label: 'Open', badge: 'badge-pending', accent: '#fbbf24', bg: 'rgba(251, 191, 36, 0.10)', border: 'rgba(251, 191, 36, 0.32)' },
    IN_AUDITION: { label: 'In Audition', badge: 'badge-approved', accent: '#38bdf8', bg: 'rgba(56, 189, 248, 0.10)', border: 'rgba(56, 189, 248, 0.32)' },
    LOCKED: { label: 'Locked / Cast', badge: 'badge-showcase', accent: '#b8ff00', bg: 'rgba(184, 255, 0, 0.10)', border: 'rgba(184, 255, 0, 0.34)' }
  };

  const cbState = {
    projects: [],
    selectedProjectId: null,
    board: null,
    viewMode: 'KANBAN', // KANBAN | GRID
    poolFilter: 'ALL',  // ALL | PROJECT_APP | SAVED | DIRECTORY
    poolQuery: '',
    dragPayload: null
  };

  const esc = (v) => (window.EW ? EW.esc(v) : String(v ?? ''));
  const formatInr = (v) => (window.EW ? EW.formatInr(v) : `₹${Number(v || 0).toLocaleString('en-IN')}`);

  function ensureStyles() {
    if (document.getElementById('ew-cast-board-style')) return;
    const style = document.createElement('style');
    style.id = 'ew-cast-board-style';
    style.textContent = `
      .cb-unified-box {
        background: #131b23;
        border: 1px solid rgba(255, 255, 255, 0.09);
        border-radius: 16px;
        overflow: hidden;
        box-shadow: 0 12px 30px rgba(0, 0, 0, 0.38);
      }
      .cb-pool-panel {
        background: #0f161e;
        border: none;
        border-bottom: 1px solid rgba(255, 255, 255, 0.08);
        padding: 14px 16px;
        display: flex;
        flex-direction: column;
        gap: 10px;
      }
      .cb-pool-bar-head {
        display: flex;
        justify-content: space-between;
        align-items: center;
        flex-wrap: wrap;
        gap: 10px;
      }
      .cb-pool-controls {
        display: flex;
        align-items: center;
        gap: 8px;
        flex-wrap: wrap;
      }
      .cb-pool-list {
        overflow-x: auto;
        overflow-y: hidden;
        display: flex;
        flex-direction: row;
        gap: 10px;
        padding-bottom: 4px;
        scrollbar-width: thin;
      }
      .cb-actor-chip {
        flex: 0 0 245px;
        display: flex;
        align-items: center;
        gap: 10px;
        padding: 8px 10px;
        border-radius: 12px;
        background: #131b23;
        border: 1px solid rgba(255, 255, 255, 0.10);
        cursor: grab;
        transition: transform 0.14s ease, box-shadow 0.14s ease, border-color 0.14s ease;
      }
      .cb-actor-chip:hover {
        border-color: var(--lime);
        box-shadow: 0 4px 14px rgba(184, 255, 0, 0.14);
        transform: translateY(-1px);
      }
      .cb-actor-chip.dragging {
        opacity: 0.48;
      }
      .cb-actor-avatar {
        width: 38px;
        height: 38px;
        border-radius: 10px;
        object-fit: cover;
        object-position: center top;
        flex-shrink: 0;
        border: 1px solid rgba(255, 255, 255, 0.14);
      }
      .cb-kanban-grid {
        display: grid;
        grid-template-columns: repeat(3, minmax(0, 1fr));
        gap: 0;
        align-items: stretch;
      }
      @media (max-width: 960px) {
        .cb-kanban-grid { grid-template-columns: 1fr; }
      }
      .cb-roles-grid {
        display: grid;
        grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
        gap: 14px;
        padding: 16px;
        align-items: start;
      }
      .cb-column {
        background: transparent;
        border: none;
        border-right: 1px solid rgba(255, 255, 255, 0.07);
        border-radius: 0;
        padding: 14px;
        min-height: 360px;
        display: flex;
        flex-direction: column;
        gap: 12px;
        transition: border-color 0.15s ease, background 0.15s ease;
      }
      .cb-column:last-child {
        border-right: none;
      }
      @media (max-width: 960px) {
        .cb-column {
          border-right: none;
          border-bottom: 1px solid rgba(255, 255, 255, 0.08);
        }
        .cb-column:last-child { border-bottom: none; }
      }
      .cb-column.cb-drop-active,
      .cb-role-card.cb-drop-active,
      .cb-pool-panel.cb-drop-active {
        background: rgba(163, 230, 53, 0.10) !important;
        box-shadow: inset 0 0 0 2px rgba(184, 255, 0, 0.45);
      }
      .cb-col-head {
        display: flex;
        justify-content: space-between;
        align-items: center;
        padding: 2px 2px 10px;
        border-bottom: 1px solid rgba(255, 255, 255, 0.08);
      }
      .cb-role-card {
        background: #FFFFFF;
        border: 1.5px solid var(--border-light);
        border-radius: 14px;
        padding: 14px;
        box-shadow: 0 3px 10px rgba(15, 23, 42, 0.04);
        display: flex;
        flex-direction: column;
        gap: 10px;
        transition: border-color 0.15s ease, box-shadow 0.15s ease;
      }
      .cb-role-card[draggable="true"] {
        cursor: grab;
      }
      .cb-role-progress {
        height: 6px;
        background: #ECE7DF;
        border-radius: 999px;
        overflow: hidden;
      }
      .cb-role-progress > div {
        height: 100%;
        border-radius: 999px;
        transition: width 0.25s ease;
      }
      .cb-assigned-dropzone {
        border: 1.5px dashed #D8D1C7;
        border-radius: 11px;
        padding: 8px;
        background: #FCFBF9;
        display: flex;
        flex-direction: column;
        gap: 7px;
        min-height: 54px;
      }
      .cb-assigned-row {
        background: #FFFFFF;
        border: 1px solid #E6E0D6;
        border-radius: 10px;
        padding: 8px 9px;
        display: flex;
        flex-direction: column;
        gap: 6px;
        cursor: grab;
      }
      .cb-mini-pill {
        font-size: 0.68rem;
        font-weight: 700;
        padding: 2px 7px;
        border-radius: 999px;
        border: 1px solid #DED8CE;
        background: #FFFFFF;
        color: #2B2735;
        cursor: pointer;
      }
      .cb-mini-pill:hover {
        border-color: var(--crimson);
        color: var(--crimson);
      }
      .cb-mini-pill.active {
        background: var(--crimson);
        border-color: var(--crimson);
        color: #FFFFFF;
      }
      .cb-kpi-strip {
        display: grid;
        grid-template-columns: repeat(5, minmax(0, 1fr));
        gap: 10px;
        margin-bottom: 16px;
      }
      @media (max-width: 960px) {
        .cb-kpi-strip { grid-template-columns: repeat(2, minmax(0, 1fr)); }
      }
      .cb-kpi-box {
        background: #FFFFFF;
        border: 1px solid var(--border-light);
        border-radius: 12px;
        padding: 11px 14px;
      }
      .cb-kpi-box .lbl {
        font-size: 0.72rem;
        font-weight: 700;
        text-transform: uppercase;
        letter-spacing: 0.04em;
        color: var(--text-muted);
      }
      .cb-kpi-box .val {
        font-size: 1.28rem;
        font-weight: 800;
        color: var(--text-dark);
        margin-top: 2px;
      }
    `;
    document.head.appendChild(style);
  }

  function formatBudgetRange(r) {
    const min = r.remuneration != null && r.remuneration !== '' ? Number(r.remuneration) : null;
    const max = r.remunerationMax != null && r.remunerationMax !== '' ? Number(r.remunerationMax) : null;
    const basis = r.remunerationBasis || 'Per project';
    if (min != null && max != null && max > min) {
      return `${formatInr(min)} – ${formatInr(max)} · ${esc(basis)}`;
    }
    if (min != null && min > 0) {
      return `${formatInr(min)} · ${esc(basis)}`;
    }
    if (max != null && max > 0) {
      return `Up to ${formatInr(max)} · ${esc(basis)}`;
    }
    return `Negotiable · ${esc(basis)}`;
  }

  function formatCandidateStatus(st) {
    const u = String(st || '').toUpperCase();
    if (['SELECTED', 'CONFIRMED', 'OFFER_ACCEPTED'].includes(u)) return { text: 'Cast / Locked', cls: 'badge-showcase' };
    if (u === 'INVITED' || u === 'AUDITION_INVITED') return { text: 'Audition Invited', cls: 'badge-approved' };
    if (u === 'AUDITION_COMPLETED') return { text: 'Auditioned', cls: 'badge-approved' };
    if (u === 'SHORTLISTED') return { text: 'Shortlisted', cls: 'badge-pending' };
    if (u === 'SAVED') return { text: 'Saved Artist', cls: 'badge-neutral' };
    if (u === 'DIRECTORY') return { text: 'Directory', cls: 'badge-neutral' };
    return { text: st || 'Applied', cls: 'badge-neutral' };
  }

  async function render(projectId = null) {
    ensureStyles();
    const view = document.getElementById('dash-view');
    if (view) {
      view.innerHTML = `<div class="card" style="padding:42px; text-align:center;"><div class="ew-spinner" style="margin:0 auto 12px;"></div><div style="font-weight:700;">Loading Character Breakdown &amp; Cast Board...</div></div>`;
    }

    const projects = await EW.api('/api/dashboard/projects?filter=ALL');
    cbState.projects = Array.isArray(projects) ? projects : [];

    if (!cbState.projects.length) {
      view.innerHTML = `
        <div class="dash-page-head">
          <div>
            <h2>Character Breakdown &amp; Cast Board</h2>
            <p class="dash-sub">Define character roles and drag shortlisted actors onto role slots.</p>
          </div>
          <button type="button" class="btn btn-primary btn-sm" onclick="switchSection('face-requests')">Incoming Face Requests &rarr;</button>
        </div>
        <div class="card" style="padding:40px; text-align:center;">
          <h3 style="margin-bottom:8px;">No Accepted Projects Yet</h3>
          <p style="color:var(--text-muted); margin-bottom:16px;">Projects appear automatically when you accept a Face Request from a Production House.</p>
          <button type="button" class="btn btn-primary" onclick="switchSection('face-requests')">Open Incoming Face Requests &rarr;</button>
        </div>`;
      return;
    }

    if (projectId && cbState.projects.some(p => Number(p.id) === Number(projectId))) {
      cbState.selectedProjectId = Number(projectId);
    } else if (!cbState.selectedProjectId || !cbState.projects.some(p => Number(p.id) === Number(cbState.selectedProjectId))) {
      cbState.selectedProjectId = Number(cbState.projects[0].id);
    }

    cbState.board = await EW.api(`/api/dashboard/projects/${cbState.selectedProjectId}/cast-board`);
    drawBoard();
  }

  function getFilteredPool() {
    const sourceList = cbState.poolFilter === 'REJECTED'
      ? (cbState.board?.rejectedPool || [])
      : (cbState.board?.talentPool || []);
    const q = (cbState.poolQuery || '').trim().toLowerCase();
    return sourceList.filter(a => {
      if (cbState.poolFilter !== 'ALL' && cbState.poolFilter !== 'REJECTED' && a.source !== cbState.poolFilter) return false;
      if (!q) return true;
      const hay = `${a.fullName || ''} ${a.category || ''} ${a.secondaryRoles || ''} ${a.city || ''} ${a.expertise || ''}`.toLowerCase();
      return hay.includes(q);
    });
  }

  function renderPoolChip(a) {
    const st = formatCandidateStatus(a.status);
    const imgUrl = EW.safeImg(a.avatarUrl, a.fullName);
    const payload = JSON.stringify({
      kind: 'ACTOR',
      applicationId: a.applicationId || null,
      artistId: a.artistId
    }).replace(/"/g, '&quot;');

    return `
      <div class="cb-actor-chip" draggable="true" ondragstart="EW_CAST_BOARD.onDragStart(event, ${payload})" ondragend="EW_CAST_BOARD.onDragEnd(event)">
        <img src="${imgUrl}" alt="${esc(a.fullName)}" class="cb-actor-avatar" onclick="openArtistModal(${a.artistId})" title="View portfolio">
        <div style="min-width:0; flex:1;">
          <div style="font-weight:700; font-size:0.86rem; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; cursor:pointer;" onclick="openArtistModal(${a.artistId})">${esc(a.fullName)}</div>
          <div style="font-size:0.74rem; color:var(--text-muted); white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">
            ${esc(a.category || 'Actor')} · ${a.age ? a.age + 'y' : ''} · ${esc(a.city || 'India')}
          </div>
          <div style="display:flex; gap:4px; align-items:center; flex-wrap:wrap; margin-top:4px;">
            <span class="badge ${st.cls}" style="font-size:0.64rem; padding:1px 6px;">${esc(st.text)}</span>
            ${(a.folderNames || []).slice(0, 1).map(fn => `<span class="badge badge-neutral" style="font-size:0.62rem; padding:1px 6px;">${esc(fn)}</span>`).join('')}
          </div>
        </div>
        <button type="button" class="btn btn-outline-dark btn-sm" style="padding:4px 8px; font-size:0.72rem; flex-shrink:0;" onclick="EW_CAST_BOARD.openAssignActorModal(${a.artistId}, ${a.applicationId || 'null'}, '${esc(a.fullName)}')" title="Assign to a character role">Assign</button>
      </div>`;
  }

  function renderAssignedCandidateRow(c, roleId) {
    const st = formatCandidateStatus(c.status);
    const imgUrl = EW.safeImg(c.avatarUrl, c.fullName);
    const payload = JSON.stringify({
      kind: 'ACTOR',
      applicationId: c.applicationId,
      artistId: c.artistId,
      fromRoleId: roleId,
      isLocked: ['SELECTED', 'CONFIRMED', 'OFFER_SENT', 'OFFER_ACCEPTED', 'CONTRACT_SIGNED'].includes(String(c.status || '').toUpperCase())
    }).replace(/"/g, '&quot;');
    const stUpper = String(c.status || '').toUpperCase();
    const isShortlisted = stUpper === 'SHORTLISTED' || stUpper === 'APPLIED' || stUpper === 'UNDER_REVIEW';
    const isInvited = stUpper === 'INVITED' || stUpper === 'AUDITION_INVITED' || stUpper === 'AUDITION_COMPLETED';
    const isLocked = ['SELECTED', 'CONFIRMED', 'OFFER_SENT', 'OFFER_ACCEPTED', 'CONTRACT_SIGNED'].includes(stUpper);

    return `
      <div class="cb-assigned-row" draggable="true" ondragstart="EW_CAST_BOARD.onDragStart(event, ${payload})" ondragend="EW_CAST_BOARD.onDragEnd(event)">
        <div style="display:flex; align-items:flex-start; gap:8px;">
          <img src="${imgUrl}" alt="${esc(c.fullName)}" style="width:34px; height:34px; border-radius:8px; object-fit:cover; object-position:center top; flex-shrink:0; cursor:pointer;" onclick="openArtistModal(${c.artistId})">
          <div style="min-width:0; flex:1;">
            <div style="font-weight:700; font-size:0.83rem; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; cursor:pointer;" onclick="openArtistModal(${c.artistId})">${esc(c.fullName)}</div>
            <div style="font-size:0.71rem; color:var(--text-muted); margin-bottom:4px;">${esc(c.city || 'India')} · ${c.age || '--'} yrs</div>
            <span class="badge ${st.cls}" style="font-size:0.64rem; padding:2px 6px;">${esc(st.text)}</span>
          </div>
          <button type="button" title="${isLocked ? 'Unlock & remove from role' : 'Remove from role'}" onclick="EW_CAST_BOARD.unassignCandidate(${c.applicationId}, ${isLocked})" style="border:none; background:none; color:#9B1C1C; font-weight:800; cursor:pointer; padding:0 4px; font-size:0.95rem; line-height:1;">&times;</button>
        </div>
        <div style="display:flex; gap:5px; flex-wrap:wrap; align-items:center;">
          ${isLocked ? `
            <span class="cb-mini-pill active" style="cursor:default;">🔒 Cast / Locked</span>
            <button type="button" class="cb-mini-pill" onclick="EW_CAST_BOARD.unlockCandidate(${c.applicationId}, ${roleId})">Unlock</button>
          ` : `
            <button type="button" class="cb-mini-pill ${isShortlisted ? 'active' : ''}" onclick="EW_CAST_BOARD.updateSlotStatus(${c.applicationId}, ${roleId}, 'SHORTLISTED')">Shortlist</button>
            <button type="button" class="cb-mini-pill ${isInvited ? 'active' : ''}" onclick="EW_CAST_BOARD.updateSlotStatus(${c.applicationId}, ${roleId}, 'INVITED')">In Audition</button>
            <button type="button" class="cb-mini-pill" onclick="EW_CAST_BOARD.updateSlotStatus(${c.applicationId}, ${roleId}, 'SELECTED')">Lock Cast</button>
          `}
          <button type="button" class="cb-mini-pill" style="color:#fda4af; border-color:rgba(251,113,133,0.38);" onclick="EW_CAST_BOARD.rejectCandidate(${c.applicationId}, ${isLocked})">Reject</button>
        </div>
      </div>`;
  }

  function renderRoleCard(r) {
    const stageKey = r.boardStage || 'OPEN';
    const meta = STAGE_META[stageKey] || STAGE_META.OPEN;
    const needed = Math.max(1, Number(r.artistsRequiredCount || 1));
    const castCount = Number(r.castCount || 0);
    const pct = Math.min(100, Math.round((castCount / needed) * 100));
    const roleDragPayload = JSON.stringify({ kind: 'ROLE', roleId: r.id }).replace(/"/g, '&quot;');
    const assigned = r.assignedCandidates || [];

    return `
      <div class="cb-role-card"
           draggable="true"
           ondragstart="EW_CAST_BOARD.onDragStart(event, ${roleDragPayload})"
           ondragend="EW_CAST_BOARD.onDragEnd(event)"
           ondragover="EW_CAST_BOARD.onDragOver(event)"
           ondragleave="EW_CAST_BOARD.onDragLeave(event)"
           ondrop="EW_CAST_BOARD.onDropOnRole(event, ${r.id})">
        <div style="display:flex; justify-content:space-between; align-items:flex-start; gap:8px;">
          <div style="min-width:0;">
            <div style="display:flex; align-items:center; gap:6px; flex-wrap:wrap; margin-bottom:4px;">
              <span class="badge ${meta.badge}" style="font-size:0.68rem;">${esc(meta.label)}</span>
              ${r.actorType ? `<span class="badge badge-neutral" style="font-size:0.68rem;">${esc(r.actorType)}</span>` : ''}
            </div>
            <h4 style="margin:0; font-size:1.02rem; color:var(--text-dark);">${esc(r.characterName)}</h4>
          </div>
          <div style="display:flex; gap:4px; flex-shrink:0;">
            <button type="button" class="btn btn-outline-dark btn-sm" style="padding:3px 7px; font-size:0.74rem;" onclick="EW_CAST_BOARD.openRoleModal(${r.id})" title="Edit Role">Edit</button>
            <button type="button" class="btn btn-outline-dark btn-sm" style="padding:3px 7px; font-size:0.74rem; color:#fda4af;" onclick="EW_CAST_BOARD.deleteRole(${r.id})" title="Delete Role">&times;</button>
          </div>
        </div>

        <div style="font-size:0.78rem; color:var(--text-muted); display:flex; flex-direction:column; gap:3px;">
          <div><strong>Fit:</strong> ${esc(r.genderPreference || 'Any')} · ${r.ageMin || 18}–${r.ageMax || 45} yrs · <strong>Need ${needed}</strong></div>
          <div><strong>Budget:</strong> <span style="color:var(--crimson-dark); font-weight:700;">${formatBudgetRange(r)}</span></div>
          ${r.requiredSkills ? `<div><strong>Skills:</strong> ${esc(r.requiredSkills)}</div>` : ''}
        </div>

        <div>
          <div style="display:flex; justify-content:space-between; font-size:0.73rem; font-weight:700; margin-bottom:4px;">
            <span>Slots Filled</span>
            <span style="color:${meta.accent};">${castCount} / ${needed} Cast (${assigned.length} assigned)</span>
          </div>
          <div class="cb-role-progress">
            <div style="width:${pct}%; background:${meta.accent};"></div>
          </div>
        </div>

        <div class="cb-assigned-dropzone">
          ${assigned.length
            ? assigned.map(c => renderAssignedCandidateRow(c, r.id)).join('')
            : `<div style="text-align:center; font-size:0.76rem; color:var(--text-muted); padding:10px 4px;">Drag an actor card here or click <strong>+ Assign</strong></div>`}
        </div>

        <div style="display:flex; justify-content:space-between; align-items:center; gap:6px; flex-wrap:wrap; padding-top:4px; border-top:1px solid var(--border-light);">
          <button type="button" class="btn btn-primary btn-sm" style="padding:4px 10px; font-size:0.75rem;" onclick="EW_CAST_BOARD.openAssignToRoleModal(${r.id})">+ Assign Actor</button>
          <select class="form-select" style="width:auto; padding:4px 24px 4px 8px; font-size:0.75rem; height:auto;" onchange="EW_CAST_BOARD.changeRoleStage(${r.id}, this.value)" aria-label="Role Stage">
            <option value="OPEN" ${stageKey === 'OPEN' ? 'selected' : ''}>Open</option>
            <option value="IN_AUDITION" ${stageKey === 'IN_AUDITION' ? 'selected' : ''}>In Audition</option>
            <option value="LOCKED" ${stageKey === 'LOCKED' ? 'selected' : ''}>Locked / Cast</option>
          </select>
        </div>
      </div>`;
  }

  function drawBoard() {
    const view = document.getElementById('dash-view');
    const b = cbState.board || { project: {}, roles: [], talentPool: [], summary: {} };
    const s = b.summary || {};
    const roles = b.roles || [];
    const pool = getFilteredPool();

    const byStage = {
      OPEN: roles.filter(r => (r.boardStage || 'OPEN') === 'OPEN'),
      IN_AUDITION: roles.filter(r => r.boardStage === 'IN_AUDITION'),
      LOCKED: roles.filter(r => r.boardStage === 'LOCKED')
    };

    const kanbanHtml = `
      <div class="cb-kanban-grid">
        ${['OPEN', 'IN_AUDITION', 'LOCKED'].map(stageKey => {
          const meta = STAGE_META[stageKey];
          const colRoles = byStage[stageKey] || [];
          return `
            <div class="cb-column"
                 ondragover="EW_CAST_BOARD.onDragOver(event)"
                 ondragleave="EW_CAST_BOARD.onDragLeave(event)"
                 ondrop="EW_CAST_BOARD.onDropOnColumn(event, '${stageKey}')">
              <div class="cb-col-head">
                <div style="display:flex; align-items:center; gap:8px;">
                  <span style="width:10px; height:10px; border-radius:999px; background:${meta.accent}; display:inline-block;"></span>
                  <strong style="font-size:0.92rem;">${esc(meta.label)}</strong>
                </div>
                <span class="badge ${meta.badge}">${colRoles.length}</span>
              </div>
              ${colRoles.length
                ? colRoles.map(renderRoleCard).join('')
                : `<div class="card" style="padding:20px; text-align:center; font-size:0.8rem; color:var(--text-muted); border-style:dashed;">Drop a character role card here to mark it <strong>${esc(meta.label)}</strong>.</div>`}
            </div>`;
        }).join('')}
      </div>`;

    const gridHtml = roles.length
      ? `<div class="cb-roles-grid">${roles.map(renderRoleCard).join('')}</div>`
      : `<div class="card" style="padding:36px; text-align:center;">No character roles defined for this project yet. Click <strong>+ Add Character Role</strong> to break down your cast.</div>`;

    view.innerHTML = `
      <div class="dash-page-head">
        <div>
          <h2>Character Breakdown &amp; Cast Board</h2>
          <p class="dash-sub">Define character roles with age &amp; budget range, then drag or assign actors straight into Open, Audition, or Locked slots.</p>
        </div>
        <div style="display:flex; gap:8px; align-items:center; flex-wrap:wrap;">
          <select class="form-select" style="width:230px;" onchange="EW_CAST_BOARD.selectProject(this.value)">
            ${cbState.projects.map(p => `<option value="${p.id}" ${Number(p.id) === Number(cbState.selectedProjectId) ? 'selected' : ''}>${esc(p.projectTitle)} (${esc(p.status)})</option>`).join('')}
          </select>
          <div style="display:inline-flex; border:1px solid var(--border-light); border-radius:10px; overflow:hidden; background:#fff;">
            <button type="button" class="btn btn-sm ${cbState.viewMode === 'KANBAN' ? 'btn-dark' : ''}" style="border-radius:0;" onclick="EW_CAST_BOARD.setViewMode('KANBAN')">Kanban</button>
            <button type="button" class="btn btn-sm ${cbState.viewMode === 'GRID' ? 'btn-dark' : ''}" style="border-radius:0;" onclick="EW_CAST_BOARD.setViewMode('GRID')">Grid</button>
          </div>
          <button type="button" class="btn btn-primary btn-sm" onclick="EW_CAST_BOARD.openRoleModal(null)">+ Add Character Role</button>
        </div>
      </div>

      <div class="cb-kpi-strip">
        <div class="cb-kpi-box"><div class="lbl">Total Roles</div><div class="val">${s.totalRoles ?? 0}</div></div>
        <div class="cb-kpi-box"><div class="lbl">Open Roles</div><div class="val" style="color:#fbbf24;">${s.openRoles ?? 0}</div></div>
        <div class="cb-kpi-box"><div class="lbl">In Audition</div><div class="val" style="color:#38bdf8;">${s.inAuditionRoles ?? 0}</div></div>
        <div class="cb-kpi-box"><div class="lbl">Locked / Cast</div><div class="val" style="color:#b8ff00;">${s.lockedRoles ?? 0}</div></div>
        <div class="cb-kpi-box"><div class="lbl">Cast Slots Filled</div><div class="val">${s.totalSlotsCast ?? 0} / ${s.totalSlotsRequired ?? 0}</div></div>
      </div>

      <div class="cb-unified-box">
        <div class="cb-pool-panel"
             ondragover="EW_CAST_BOARD.onDragOver(event)"
             ondragleave="EW_CAST_BOARD.onDragLeave(event)"
             ondrop="EW_CAST_BOARD.onDropOnPool(event)">
          <div class="cb-pool-bar-head">
            <div style="display:flex; align-items:center; gap:10px; flex-wrap:wrap;">
              <strong style="font-size:0.95rem; color:#f8fafc;">Talent Pool (${pool.length})</strong>
              <span style="font-size:0.74rem; color:var(--text-muted);">Drag any actor card straight into Open, In Audition, or Locked role slots below</span>
            </div>
            <div class="cb-pool-controls">
              <input class="form-control" style="width:200px; padding:6px 10px; font-size:0.8rem;" placeholder="Search actor, city, role..." value="${esc(cbState.poolQuery)}" oninput="EW_CAST_BOARD.setPoolQuery(this.value)">
              <select class="form-select" style="width:190px; padding:6px 10px; font-size:0.8rem;" onchange="EW_CAST_BOARD.setPoolFilter(this.value)">
                <option value="ALL" ${cbState.poolFilter === 'ALL' ? 'selected' : ''}>All Active Talent</option>
                <option value="PROJECT_APP" ${cbState.poolFilter === 'PROJECT_APP' ? 'selected' : ''}>Project Applicants</option>
                <option value="SAVED" ${cbState.poolFilter === 'SAVED' ? 'selected' : ''}>Saved Folder Artists</option>
                <option value="DIRECTORY" ${cbState.poolFilter === 'DIRECTORY' ? 'selected' : ''}>Actor Directory</option>
                <option value="REJECTED" ${cbState.poolFilter === 'REJECTED' ? 'selected' : ''}>Rejected Artists (${(b.rejectedPool || []).length})</option>
              </select>
            </div>
          </div>
          <div class="cb-pool-list" id="cb-pool-list">
            ${pool.length
              ? pool.map(renderPoolChip).join('')
              : `<div style="padding:10px 4px; font-size:0.82rem; color:var(--text-muted);">No matching actors in pool.</div>`}
          </div>
        </div>

        <div>
          ${cbState.viewMode === 'KANBAN' ? kanbanHtml : gridHtml}
        </div>
      </div>`;
  }

  function openRoleModal(roleId = null) {
    const roles = cbState.board?.roles || [];
    const existing = roleId ? roles.find(x => Number(x.id) === Number(roleId)) : null;
    const proj = cbState.board?.project || {};

    document.getElementById('am-title').textContent = existing
      ? `Edit Character Role — ${existing.characterName}`
      : `Add Character Role — ${proj.projectTitle || ''}`;

    document.getElementById('am-body').innerHTML = `
      <form id="cb-role-form" style="display:grid; grid-template-columns:1fr 1fr; gap:12px;">
        <div>
          <label class="form-label">Character / Role Name *</label>
          <input name="characterName" class="form-control" required placeholder="e.g. Vikram — Lead Hero" value="${esc(existing?.characterName || '')}">
        </div>
        <div>
          <label class="form-label">Actor Type</label>
          <select name="actorType" class="form-select">
            <option value="">Select Actor Type...</option>
            ${ACTOR_ROLE_TYPES.map(t => `<option value="${esc(t)}" ${existing?.actorType === t ? 'selected' : ''}>${esc(t)}</option>`).join('')}
          </select>
        </div>
        <div>
          <label class="form-label">Gender Preference</label>
          <select name="genderPreference" class="form-select">
            ${['Any', 'Male', 'Female', 'Non-Binary'].map(g => `<option ${existing?.genderPreference === g ? 'selected' : ''}>${g}</option>`).join('')}
          </select>
        </div>
        <div>
          <label class="form-label">Artists Needed (Count)</label>
          <input name="artistsRequiredCount" type="number" min="1" class="form-control" value="${existing?.artistsRequiredCount || 1}">
        </div>
        <div>
          <label class="form-label">Age Min</label>
          <input name="ageMin" type="number" min="1" max="90" class="form-control" value="${existing?.ageMin ?? 18}">
        </div>
        <div>
          <label class="form-label">Age Max</label>
          <input name="ageMax" type="number" min="1" max="95" class="form-control" value="${existing?.ageMax ?? 35}">
        </div>
        <div>
          <label class="form-label">Budget Min (₹)</label>
          <input name="remuneration" type="number" min="0" class="form-control" placeholder="e.g. 25000" value="${existing?.remuneration ?? ''}">
        </div>
        <div>
          <label class="form-label">Budget Max (₹)</label>
          <input name="remunerationMax" type="number" min="0" class="form-control" placeholder="e.g. 75000" value="${existing?.remunerationMax ?? ''}">
        </div>
        <div>
          <label class="form-label">Payment Basis</label>
          <select name="remunerationBasis" class="form-select">
            ${['Per project', 'Per day', 'Per episode'].map(b => `<option ${existing?.remunerationBasis === b ? 'selected' : ''}>${b}</option>`).join('')}
          </select>
        </div>
        <div>
          <label class="form-label">Cast Board Stage</label>
          <select name="boardStage" class="form-select">
            <option value="OPEN" ${(existing?.boardStage || 'OPEN') === 'OPEN' ? 'selected' : ''}>Open</option>
            <option value="IN_AUDITION" ${existing?.boardStage === 'IN_AUDITION' ? 'selected' : ''}>In Audition</option>
            <option value="LOCKED" ${existing?.boardStage === 'LOCKED' ? 'selected' : ''}>Locked / Cast</option>
          </select>
        </div>
        <div>
          <label class="form-label">Language</label>
          <input name="language" class="form-control" value="${esc(existing?.language || proj.projectLanguage || 'Hindi')}">
        </div>
        <div>
          <label class="form-label">Required Skills / Look</label>
          <input name="requiredSkills" class="form-control" placeholder="e.g. Action, Dance, Comedy timing" value="${esc(existing?.requiredSkills || '')}">
        </div>
        <div style="grid-column:span 2;">
          <label class="form-label">Character Brief / Notes</label>
          <textarea name="description" class="form-textarea" rows="3" placeholder="Personality, screen time, reference notes...">${esc(existing?.description || '')}</textarea>
        </div>
        <div style="grid-column:span 2; display:flex; justify-content:flex-end; gap:8px;">
          <button type="button" class="btn btn-outline-dark" onclick="closeArtistModal()">Cancel</button>
          <button type="submit" class="btn btn-primary">${existing ? 'Save Character Role' : 'Create Character Role'}</button>
        </div>
      </form>`;

    document.getElementById('artist-modal').classList.add('open');
    document.getElementById('cb-role-form').onsubmit = async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      const payload = Object.fromEntries(fd.entries());
      payload.roleTitle = payload.actorType ? `${payload.characterName} (${payload.actorType})` : payload.characterName;
      try {
        if (existing) {
          await EW.api(`/api/dashboard/requirements/${existing.id}`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
          });
          EW.toast('Character role updated.');
        } else {
          await EW.api(`/api/dashboard/projects/${cbState.selectedProjectId}/requirements`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
          });
          EW.toast('Character role added to Cast Board.');
        }
        closeArtistModal();
        await render(cbState.selectedProjectId);
      } catch (err) {
        EW.toast(err.message, 'error');
      }
    };
  }

  function openAssignToRoleModal(roleId) {
    const role = (cbState.board?.roles || []).find(r => Number(r.id) === Number(roleId));
    const pool = cbState.board?.talentPool || [];
    if (!role) return;

    document.getElementById('am-title').textContent = `Assign Actor → ${role.characterName}`;
    document.getElementById('am-body').innerHTML = `
      <form id="cb-assign-role-form" style="display:flex; flex-direction:column; gap:12px;">
        <div>
          <label class="form-label">Select Actor / Influencer</label>
          <select name="poolChoice" class="form-select" required>
            ${pool.map(a => `<option value="${a.applicationId || ''}|${a.artistId}">${esc(a.fullName)} — ${esc(a.category || 'Actor')} (${esc(a.city || 'India')}) [${esc(formatCandidateStatus(a.status).text)}]</option>`).join('')}
          </select>
        </div>
        <div>
          <label class="form-label">Initial Slot Status</label>
          <select name="slotStatus" class="form-select">
            <option value="SHORTLISTED">Shortlisted for Role</option>
            <option value="INVITED">In Audition / Screen Test</option>
            <option value="SELECTED">Locked / Final Cast</option>
          </select>
        </div>
        <div style="display:flex; justify-content:flex-end; gap:8px;">
          <button type="button" class="btn btn-outline-dark" onclick="closeArtistModal()">Cancel</button>
          <button type="submit" class="btn btn-primary">Assign to Role</button>
        </div>
      </form>`;

    if (!pool.length) {
      document.getElementById('am-body').innerHTML = `<p style="color:var(--text-muted);">No unassigned candidates in the pool right now. Search &amp; save actors from <strong>Talent &amp; Artist Mgmt</strong> first.</p>`;
    }

    document.getElementById('artist-modal').classList.add('open');
    const form = document.getElementById('cb-assign-role-form');
    if (form) {
      form.onsubmit = async (e) => {
        e.preventDefault();
        const fd = new FormData(e.target);
        const [appIdStr, artistIdStr] = String(fd.get('poolChoice') || '').split('|');
        await assignActor({
          applicationId: appIdStr ? Number(appIdStr) : null,
          artistId: Number(artistIdStr),
          actingRequirementId: roleId,
          slotStatus: fd.get('slotStatus')
        });
        closeArtistModal();
      };
    }
  }

  function openAssignActorModal(artistId, applicationId, fullName) {
    const roles = cbState.board?.roles || [];
    if (!roles.length) {
      EW.toast('Add at least one character role first.', 'error');
      return;
    }
    const lockedSt = new Set(['SELECTED', 'CONFIRMED', 'OFFER_SENT', 'OFFER_ACCEPTED', 'CONTRACT_SIGNED']);
    const existingApp = (cbState.board?.talentPool || []).concat(roles.flatMap(r => r.assignedCandidates || []))
      .find(x => (applicationId && Number(x.applicationId) === Number(applicationId)) || Number(x.artistId) === Number(artistId));
    const isAlreadyLocked = existingApp && lockedSt.has(String(existingApp.status || '').toUpperCase());

    document.getElementById('am-title').textContent = `Assign ${fullName} to Character Role`;
    document.getElementById('am-body').innerHTML = `
      <form id="cb-assign-actor-form" style="display:flex; flex-direction:column; gap:12px;">
        <div>
          <label class="form-label">Target Character Role</label>
          <select name="actingRequirementId" class="form-select" required>
            ${roles.map(r => `<option value="${r.id}">${esc(r.characterName)}${r.actorType ? ' (' + esc(r.actorType) + ')' : ''}</option>`).join('')}
          </select>
        </div>
        <div>
          <label class="form-label">Slot Status</label>
          <select name="slotStatus" class="form-select">
            <option value="SHORTLISTED" ${isAlreadyLocked ? '' : 'selected'}>Shortlisted for Role</option>
            <option value="INVITED">In Audition / Screen Test</option>
            <option value="SELECTED" ${isAlreadyLocked ? 'selected' : ''}>Locked / Final Cast</option>
          </select>
        </div>
        <div style="display:flex; justify-content:flex-end; gap:8px;">
          <button type="button" class="btn btn-outline-dark" onclick="closeArtistModal()">Cancel</button>
          <button type="submit" class="btn btn-primary">Assign</button>
        </div>
      </form>`;
    document.getElementById('artist-modal').classList.add('open');
    document.getElementById('cb-assign-actor-form').onsubmit = async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      await assignActor({
        applicationId: applicationId || null,
        artistId,
        actingRequirementId: Number(fd.get('actingRequirementId')),
        slotStatus: fd.get('slotStatus')
      });
      closeArtistModal();
    };
  }

  async function assignActor({ applicationId = null, artistId = null, actingRequirementId = null, slotStatus = null, allowUnlock = false }) {
    if (window.EW_HAS_ACTIVE_PASS && !window.EW_HAS_ACTIVE_PASS()) {
      window.openPassRequiredModal?.('Take a subscription pass to assign actors or invite them to auditions.');
      return;
    }
    try {
      const res = await EW.api(`/api/dashboard/projects/${cbState.selectedProjectId}/cast-board/assign`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ applicationId, artistId, actingRequirementId, slotStatus, allowUnlock })
      });
      if (slotStatus === 'SELECTED') {
        EW.toast(res.notified ? 'Actor locked for role & notification sent!' : 'Actor locked for role.');
      } else if (slotStatus === 'REJECTED') {
        EW.toast(res.notified ? 'Actor marked Rejected & notified.' : 'Actor marked Rejected.');
      } else if (slotStatus === 'INVITED') {
        EW.toast(res.notified ? 'Moved to In Audition & actor notified.' : 'Moved to In Audition.');
      } else {
        EW.toast(actingRequirementId ? (res.notified ? 'Actor assigned & notified.' : 'Actor assigned to character slot.') : 'Actor moved back to Talent Pool.');
      }
      cbState.board = await EW.api(`/api/dashboard/projects/${cbState.selectedProjectId}/cast-board`);
      drawBoard();
    } catch (err) {
      EW.toast(err.message, 'error');
    }
  }

  async function changeRoleStage(roleId, boardStage) {
    try {
      await EW.api(`/api/dashboard/requirements/${roleId}/board-stage`, {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ boardStage })
      });
      EW.toast(`Role moved to ${STAGE_META[boardStage]?.label || boardStage}.`);
      cbState.board = await EW.api(`/api/dashboard/projects/${cbState.selectedProjectId}/cast-board`);
      drawBoard();
    } catch (err) {
      EW.toast(err.message, 'error');
    }
  }

  async function deleteRole(roleId) {
    if (!confirm('Delete this character role from the project?')) return;
    try {
      await EW.api(`/api/dashboard/requirements/${roleId}`, { method: 'DELETE' });
      EW.toast('Character role removed.');
      cbState.board = await EW.api(`/api/dashboard/projects/${cbState.selectedProjectId}/cast-board`);
      drawBoard();
    } catch (err) {
      EW.toast(err.message, 'error');
    }
  }

  function onDragStart(e, payload) {
    e.stopPropagation();
    cbState.dragPayload = payload;
    if (e.dataTransfer) {
      e.dataTransfer.effectAllowed = 'move';
      e.dataTransfer.setData('text/plain', JSON.stringify(payload));
    }
    if (e.currentTarget && e.currentTarget.classList) {
      e.currentTarget.classList.add('dragging');
    }
  }

  function onDragEnd(e) {
    if (e.currentTarget && e.currentTarget.classList) {
      e.currentTarget.classList.remove('dragging');
    }
    document.querySelectorAll('.cb-drop-active').forEach(el => el.classList.remove('cb-drop-active'));
  }

  function onDragOver(e) {
    e.preventDefault();
    if (e.currentTarget && e.currentTarget.classList) {
      e.currentTarget.classList.add('cb-drop-active');
    }
  }

  function onDragLeave(e) {
    if (e.currentTarget && e.currentTarget.classList && !e.currentTarget.contains(e.relatedTarget)) {
      e.currentTarget.classList.remove('cb-drop-active');
    }
  }

  function readDragPayload(e) {
    if (cbState.dragPayload) return cbState.dragPayload;
    try {
      const raw = e.dataTransfer?.getData('text/plain');
      return raw ? JSON.parse(raw) : null;
    } catch (_) {
      return null;
    }
  }

  async function onDropOnRole(e, roleId) {
    e.preventDefault();
    e.stopPropagation();
    document.querySelectorAll('.cb-drop-active').forEach(el => el.classList.remove('cb-drop-active'));
    const data = readDragPayload(e);
    cbState.dragPayload = null;
    if (!data || data.kind !== 'ACTOR') return;
    if (Number(data.fromRoleId) === Number(roleId)) return;
    await assignActor({
      applicationId: data.applicationId || null,
      artistId: data.artistId || null,
      actingRequirementId: roleId
    });
  }

  async function onDropOnColumn(e, stageKey) {
    e.preventDefault();
    document.querySelectorAll('.cb-drop-active').forEach(el => el.classList.remove('cb-drop-active'));
    const data = readDragPayload(e);
    cbState.dragPayload = null;
    if (!data || data.kind !== 'ROLE' || !data.roleId) return;
    await changeRoleStage(data.roleId, stageKey);
  }

  async function onDropOnPool(e) {
    e.preventDefault();
    document.querySelectorAll('.cb-drop-active').forEach(el => el.classList.remove('cb-drop-active'));
    const data = readDragPayload(e);
    cbState.dragPayload = null;
    if (!data || data.kind !== 'ACTOR' || !data.fromRoleId || !data.applicationId) return;
    if (data.isLocked && !confirm('This actor is Cast / Locked. Unlock and move them back to the Talent Pool?')) return;
    await assignActor({
      applicationId: data.applicationId,
      artistId: data.artistId || null,
      actingRequirementId: null,
      slotStatus: 'SHORTLISTED',
      allowUnlock: !!data.isLocked
    });
  }

  window.EW_CAST_BOARD = {
    render,
    selectProject: (pid) => render(Number(pid)),
    setViewMode: (mode) => { cbState.viewMode = mode; drawBoard(); },
    setPoolFilter: (f) => { cbState.poolFilter = f; drawBoard(); },
    setPoolQuery: (q) => {
      cbState.poolQuery = q;
      const list = document.getElementById('cb-pool-list');
      if (list) {
        const pool = getFilteredPool();
        list.innerHTML = pool.length
          ? pool.map(renderPoolChip).join('')
          : `<div style="text-align:center; padding:24px 8px; font-size:0.82rem; color:var(--text-muted);">No matching actors in pool.</div>`;
      }
    },
    openRoleModal,
    openAssignToRoleModal,
    openAssignActorModal,
    changeRoleStage,
    deleteRole,
    updateSlotStatus: (applicationId, roleId, slotStatus, allowUnlock = false) => assignActor({ applicationId, actingRequirementId: roleId, slotStatus, allowUnlock }),
    unlockCandidate: (applicationId, roleId) => {
      if (!confirm('Unlock this actor and move them back to Shortlisted?')) return;
      return assignActor({ applicationId, actingRequirementId: roleId, slotStatus: 'SHORTLISTED', allowUnlock: true });
    },
    unassignCandidate: (applicationId, isLocked = false) => {
      if (isLocked && !confirm('This actor is Cast / Locked. Remove from this role and move back to Talent Pool?')) return;
      return assignActor({ applicationId, actingRequirementId: null, slotStatus: 'SHORTLISTED', allowUnlock: !!isLocked });
    },
    rejectCandidate: (applicationId, isLocked = false) => {
      if (isLocked && !confirm('Mark this Cast / Locked actor as Rejected?')) return;
      return assignActor({ applicationId, actingRequirementId: null, slotStatus: 'REJECTED', allowUnlock: !!isLocked });
    },
    onDragStart,
    onDragEnd,
    onDragOver,
    onDragLeave,
    onDropOnRole,
    onDropOnColumn,
    onDropOnPool
  };
})();
