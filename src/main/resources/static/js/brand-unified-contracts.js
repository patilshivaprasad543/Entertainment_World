(() => {
    'use strict';

    const esc = (v) => String(v == null ? '' : v)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
    const inr = (v) => '₹' + Number(v || 0).toLocaleString('en-IN');

    function getBrandId() {
        return window.ewBrandPortal?.getBrandId ? window.ewBrandPortal.getBrandId() : 1;
    }

    async function api(path, opts = {}) {
        const brandId = getBrandId();
        const jwt = sessionStorage.getItem('ew_brand_jwt');
        const url = path.startsWith('/api/') ? path : `/api/v1/brand/${brandId}${path}`;
        const res = await fetch(url, {
            credentials: 'same-origin',
            ...opts,
            headers: {
                ...(opts.body instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
                ...(jwt ? { Authorization: 'Bearer ' + jwt } : {}),
                ...(opts.headers || {})
            }
        });
        const text = await res.text();
        let data = null;
        try { data = text ? JSON.parse(text) : null; } catch (_) { data = text; }
        if (!res.ok) throw new Error((data && (data.message || data.error || data.detail)) || ('Request failed (' + res.status + ')'));
        return data;
    }

    function showToast(msg, isErr) {
        let el = document.getElementById('uc-toast');
        if (!el) {
            el = document.createElement('div');
            el.id = 'uc-toast';
            el.style.cssText = 'position:fixed;bottom:24px;right:24px;z-index:99999;padding:12px 18px;border-radius:12px;font-weight:700;font-size:13.5px;color:#fff;box-shadow:0 12px 28px rgba(15,23,42,.28);';
            document.body.appendChild(el);
        }
        el.textContent = msg;
        el.style.background = isErr ? '#b91c1c' : '#047857';
        el.style.display = 'block';
        clearTimeout(el._t);
        el._t = setTimeout(() => { el.style.display = 'none'; }, 4200);
    }

    function injectModals() {
        if (document.getElementById('ucProofModal')) return;
        const wrap = document.createElement('div');
        wrap.innerHTML = `
            <!-- Milestones & Proof Modal -->
            <div id="ucProofModal" class="dh-modal-overlay" hidden>
                <div class="dh-modal-card" style="max-width:480px;width:95%;padding:24px;border-radius:18px;background:#fff;box-shadow:0 24px 60px rgba(15,23,42,.28);">
                    <div style="display:flex;justify-content:space-between;align-items:center;border-bottom:1px solid #e5e7eb;padding-bottom:10px;margin-bottom:14px;">
                        <h2 style="margin:0;font-size:18px;">Milestones &amp; Execution Proof</h2>
                        <button type="button" class="button secondary" data-close-uc="ucProofModal">✕</button>
                    </div>
                    <form id="ucProofForm" style="display:flex;flex-direction:column;gap:12px;">
                        <input type="hidden" id="ucProofCid">
                        <label class="field">Execution Proof Photo / Video URL<input id="ucProofUrl" placeholder="https://... or /uploads/..."></label>
                        <button type="submit" class="button">Approve Execution Proof &amp; Complete</button>
                    </form>
                </div>
            </div>

            <!-- Termination & Refund Calculator Modal -->
            <div id="ucRefundModal" class="dh-modal-overlay" hidden>
                <div class="dh-modal-card" style="max-width:480px;width:95%;padding:24px;border-radius:18px;background:#fff;box-shadow:0 24px 60px rgba(15,23,42,.28);">
                    <div style="display:flex;justify-content:space-between;align-items:center;border-bottom:1px solid #e5e7eb;padding-bottom:10px;margin-bottom:14px;">
                        <h2 style="margin:0;font-size:18px;">Termination &amp; Refund Calculator</h2>
                        <button type="button" class="button secondary" data-close-uc="ucRefundModal">✕</button>
                    </div>
                    <input type="hidden" id="ucRefCid">
                    <label class="field">Cancelled By
                        <select id="ucRefCancelledBy">
                            <option value="BRAND">Brand</option>
                            <option value="EVENT_COMPANY">Event Company (Postponed / Cancelled)</option>
                        </select>
                    </label>
                    <div id="ucRefResult" style="margin:14px 0;padding:12px;border-radius:12px;background:#fff1f2;border:1px solid #fecdd3;font-size:13px;"></div>
                    <div style="display:flex;justify-content:flex-end;gap:10px;">
                        <button type="button" class="button secondary" data-close-uc="ucRefundModal">Close</button>
                        <button type="button" id="ucConfirmCancelBtn" class="button" style="background:#b91c1c;">Confirm Cancel &amp; Apply Refund</button>
                    </div>
                </div>
            </div>
        `;
        document.body.appendChild(wrap);
    }

    async function switchPartyType(partyType) {
        const pt = String(partyType || 'PROFESSIONAL').toUpperCase();
        const ptInput = document.getElementById('ctPartyTypeInput');
        if (ptInput) ptInput.value = pt;

        document.querySelectorAll('.ct-party-tab').forEach(btn => {
            btn.className = 'button ct-party-tab ' + (btn.dataset.party === pt ? '' : 'secondary');
        });

        const label = document.getElementById('ctRecipientLabel');
        const sel = document.getElementById('contractTalentSelect');
        const tplSel = document.getElementById('contractTemplateSelect');
        const form = document.getElementById('contractEditorForm');
        const evWrap = document.getElementById('ctEventFieldsWrap');

        if (evWrap) evWrap.hidden = pt === 'PROFESSIONAL';
        if (document.getElementById('ctRecipientIdInput')) document.getElementById('ctRecipientIdInput').value = '';
        if (document.getElementById('ctRecipientNameInput')) document.getElementById('ctRecipientNameInput').value = '';
        if (document.getElementById('ctRecipientEmailInput')) document.getElementById('ctRecipientEmailInput').value = '';

        if (pt === 'PROFESSIONAL') {
            if (label) label.textContent = 'Assign Professional';
            if (tplSel) tplSel.value = 'SERVICE_AGREEMENT';
            if (form && !form.elements.contractId.value) {
                form.elements.title.value = 'Professional Service Agreement';
            }
            if (sel) {
                const talents = await api('/talents').catch(() => []);
                sel.innerHTML = '<option value="">Select a Professional...</option>' + (Array.isArray(talents) ? talents : []).map(t =>
                    `<option value="${esc(t.id)}" data-name="${esc(t.fullName)}" data-email="${esc(t.accountEmail || '')}">${esc(t.fullName)} · ${esc(t.category || 'Creator')}${t.accountEmail ? ' (' + esc(t.accountEmail) + ')' : ''}</option>`
                ).join('');
            }
        } else if (pt === 'EVENT_MANAGEMENT') {
            if (label) label.textContent = 'Assign Event Management Company';
            if (tplSel) tplSel.value = 'EVENT_MANAGEMENT_AGREEMENT';
            if (form && !form.elements.contractId.value) {
                form.elements.title.value = 'Event Management & Venue Agreement';
            }
            if (sel) {
                const companies = await api('/events-venues/companies').catch(() => []);
                sel.innerHTML = '<option value="">Select an Event Management Company...</option>' + (Array.isArray(companies) ? companies : []).map(c =>
                    `<option value="${esc(c.company_email)}" data-name="${esc(c.company_name)}" data-email="${esc(c.company_email)}" data-city="${esc(c.city || '')}">${esc(c.company_name)} (${esc(c.city || 'Pan-India')})</option>`
                ).join('');
            }
        } else if (pt === 'EVENT_SPONSORSHIP') {
            if (label) label.textContent = 'Assign Event / Event Company';
            if (tplSel) tplSel.value = 'EVENT_SPONSORSHIP_AGREEMENT';
            if (form && !form.elements.contractId.value) {
                form.elements.title.value = 'Event Sponsorship Agreement';
            }
            if (sel) {
                const [opps, companies] = await Promise.all([
                    api('/api/brand/sponsorships/opportunities').catch(() => []),
                    api('/events-venues/companies').catch(() => [])
                ]);
                const oppOpts = (Array.isArray(opps) ? opps : []).map(o =>
                    `<option value="${esc(o.opportunityCode)}" data-name="${esc(o.event_company_name)}" data-email="${esc(o.event_company_email)}" data-event="${esc(o.eventTitle + ' — ' + o.city)}">${esc(o.eventTitle)} (${esc(o.event_company_name)} · ${esc(o.city)})</option>`
                ).join('');
                const compOpts = (Array.isArray(companies) ? companies : []).map(c =>
                    `<option value="${esc(c.company_email)}" data-name="${esc(c.company_name)}" data-email="${esc(c.company_email)}">${esc(c.company_name)} (${esc(c.city || 'Pan-India')})</option>`
                ).join('');
                sel.innerHTML = '<option value="">Select an Event or Event Company...</option>' + oppOpts + compOpts;
            }
        }
    }

    async function openRefundCalc(contractId) {
        document.getElementById('ucRefCid').value = contractId;
        document.getElementById('ucRefundModal').hidden = false;
        await refreshRefundPreview();
    }

    async function refreshRefundPreview() {
        const cid = document.getElementById('ucRefCid').value;
        const by = document.getElementById('ucRefCancelledBy').value;
        const box = document.getElementById('ucRefResult');
        try {
            const res = await api(`/contracts/${cid}/calculate-refund`, {
                method: 'POST',
                body: JSON.stringify({ cancelledBy: by, confirm: false })
            });
            box.innerHTML = `
                <div><strong>Contract:</strong> ${esc(res.contractCode)} &bull; <strong>Days Left:</strong> ${res.daysLeft}</div>
                <div><strong>Rule Applied:</strong> ${esc(res.ruleApplied)}</div>
                <div style="margin-top:6px;font-size:15px;"><strong>Calculated Refund:</strong> <span style="color:#be123c;">${inr(res.refundAmount)}</span> (${res.refundPercent}% of advance)</div>
            `;
        } catch (err) {
            box.textContent = err.message;
        }
    }

    injectModals();

    document.getElementById('openNewContractBtn')?.addEventListener('click', () => {
        setTimeout(() => switchPartyType('PROFESSIONAL'), 60);
    });

    document.getElementById('contractTalentSelect')?.addEventListener('change', (e) => {
        const opt = e.target.selectedOptions?.[0];
        if (!opt) return;
        const recId = document.getElementById('ctRecipientIdInput');
        const recName = document.getElementById('ctRecipientNameInput');
        const recEmail = document.getElementById('ctRecipientEmailInput');
        const evInput = document.getElementById('ctEventNameInput');
        if (recId) recId.value = opt.value || '';
        if (recName) recName.value = opt.dataset.name || '';
        if (recEmail) recEmail.value = opt.dataset.email || '';
        if (evInput && opt.dataset.event) evInput.value = opt.dataset.event;
    });

    document.addEventListener('click', (e) => {
        const closeBtn = e.target.closest('[data-close-uc]');
        if (closeBtn) {
            const m = document.getElementById(closeBtn.dataset.closeUc);
            if (m) m.hidden = true;
            return;
        }
        const partyBtn = e.target.closest('.ct-party-tab');
        if (partyBtn) {
            switchPartyType(partyBtn.dataset.party);
            return;
        }
        const proofBtn = e.target.closest('.uc-proof-btn');
        if (proofBtn) {
            document.getElementById('ucProofCid').value = proofBtn.dataset.cid;
            document.getElementById('ucProofModal').hidden = false;
            return;
        }
        const refBtn = e.target.closest('.uc-refund-cancel-btn');
        if (refBtn) {
            openRefundCalc(refBtn.dataset.cid);
        }
    });

    document.getElementById('ucRefCancelledBy')?.addEventListener('change', refreshRefundPreview);

    document.getElementById('ucConfirmCancelBtn')?.addEventListener('click', async () => {
        const cid = document.getElementById('ucRefCid').value;
        const by = document.getElementById('ucRefCancelledBy').value;
        try {
            const res = await api(`/contracts/${cid}/calculate-refund`, {
                method: 'POST',
                body: JSON.stringify({ cancelledBy: by, confirm: true })
            });
            document.getElementById('ucRefundModal').hidden = true;
            showToast(`Contract ${res.contractCode} cancelled. Refund: ${inr(res.refundAmount)}.`);
            if (typeof window.loadContracts === 'function') window.loadContracts();
        } catch (err) { showToast(err.message, true); }
    });

    document.getElementById('ucProofForm')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const cid = document.getElementById('ucProofCid').value;
        try {
            await api(`/contracts/${cid}/approve-proof`, {
                method: 'POST',
                body: JSON.stringify({ executionProofUrl: document.getElementById('ucProofUrl').value.trim() })
            });
            document.getElementById('ucProofModal').hidden = true;
            showToast('Execution proof approved & contract completed!');
            if (typeof window.loadContracts === 'function') window.loadContracts();
        } catch (err) { showToast(err.message, true); }
    });
})();
