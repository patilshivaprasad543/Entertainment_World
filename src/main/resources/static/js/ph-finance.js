(function () {
  'use strict';

  const st = {
    txPage: 0,
    txFilters: {
      dateFrom: '', dateTo: '', status: 'ALL', faceRequestId: '',
      castingCompanyId: '', paymentMethod: 'ALL', minAmount: '', maxAmount: '', q: '',
      sortBy: 'dateTime', sortDir: 'desc'
    },
    activeFinanceReqId: null,
    activeFinanceTab: 'agreement'
  };

  function esc(v) {
    return window.EW ? EW.esc(v) : String(v ?? '').replace(/[&<>"']/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
  }
  function toast(msg, isErr) {
    if (window.EW?.toast) EW.toast(msg, isErr);
    else alert(msg);
  }
  async function api(url, opts) {
    if (window.EW?.api) return EW.api(url, opts);
    const res = await fetch(url, { credentials: 'same-origin', ...(opts || {}) });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.message || data.error || 'Request failed');
    return data;
  }
  function inr(v) {
    return '₹' + Number(v || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }
  function badgeCls(s) {
    const u = String(s || '').toUpperCase();
    if (['BOTH_ACCEPTED', 'PAID', 'FUNDS_CONFIRMED', 'RECEIVED_BY_ACTOR', 'CONFIRMED', 'RESOLVED', 'APPROVED'].includes(u)) return 'ph-pill-green';
    if (['FAILED', 'OVERDUE', 'CANCELLED', 'REFUNDED', 'REJECTED', 'NOT_RECEIVED_DISPUTED', 'OPEN'].includes(u)) return 'ph-pill-red';
    if (['PARTIALLY_REFUNDED', 'PH_ACCEPTED', 'CC_ACCEPTED', 'OFFLINE_PENDING_APPROVAL', 'UNDER_REVIEW', 'OFFER_ACCEPTED'].includes(u)) return 'ph-pill-blue';
    return 'ph-pill-amber';
  }
  function buildTxQuery() {
    const p = new URLSearchParams();
    Object.entries(st.txFilters).forEach(([k, v]) => {
      if (v !== '' && v != null) p.set(k, String(v));
    });
    p.set('page', String(st.txPage));
    p.set('size', '15');
    return p.toString();
  }

  // ==================== DEDICATED TRANSACTION HISTORY PAGE ====================
  async function renderTransactionHistory(root) {
    if (!root) return;
    root.innerHTML = '<div class="ph-card">Loading Production House Transaction History...</div>';
    try {
      const [data, directActorPayments, sponsorshipTxns] = await Promise.all([
        api('/api/production-house/transactions?' + buildTxQuery()),
        api('/api/ph/contact-release/direct-payments').catch(() => []),
        api('/api/v1/production/0/sponsorship-transactions').catch(() => [])
      ]);
      const sum = data.summary || {};
      const items = data.items || [];
      const opts = data.filterOptions || {};
      const qsExport = buildTxQuery();
      const actorPayList = Array.isArray(directActorPayments) ? directActorPayments : [];
      const actorPaidSum = actorPayList.reduce((acc, p) => acc + Number(p.paidAmount || p.grossAmount || 0), 0);
      const sponList = Array.isArray(sponsorshipTxns) ? sponsorshipTxns : [];
      const sponPaidSum = sponList.reduce((acc, p) => acc + Number(p.totalAmount || 0), 0);

      root.innerHTML = `
        <div class="ph-card">
          <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
            <div>
              <h2 style="margin:0 0 4px;">Transaction History &amp; Invoices</h2>
              <p style="margin:0;font-size:0.84rem;color:#94a3b8;">Track all Razorpay &amp; offline payments, refunds, credit notes, actor escrow pass-through invoices, and export filtered audit packs.</p>
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;">
              <a class="ph-btn-outline" style="text-decoration:none;" href="/api/production-house/transactions/export?format=csv&${qsExport}">⬇ Export CSV</a>
              <a class="ph-btn-outline" style="text-decoration:none;" href="/api/production-house/transactions/export?format=pdf&${qsExport}">⬇ Export PDF</a>
              <button type="button" class="ph-btn" onclick="window.PH_FINANCE.downloadZip()">📦 Download All Invoices (ZIP)</button>
            </div>
          </div>
        </div>

        <div class="ph-kpi-grid">
          <div class="ph-card" style="margin:0;"><div style="font-size:0.78rem;color:#94a3b8;">Total Paid</div><div style="font-size:1.5rem;font-weight:900;color:#34d399;margin-top:4px;">${inr(Number(sum.totalPaid || 0) + actorPaidSum + sponPaidSum)}</div></div>
          <div class="ph-card" style="margin:0;"><div style="font-size:0.78rem;color:#94a3b8;">Total Refunded</div><div style="font-size:1.5rem;font-weight:900;color:#93c5fd;margin-top:4px;">${inr(sum.totalRefunded)}</div></div>
          <div class="ph-card" style="margin:0;"><div style="font-size:0.78rem;color:#94a3b8;">Pending Payable</div><div style="font-size:1.5rem;font-weight:900;color:#fbbf24;margin-top:4px;">${inr(sum.pendingAmount)}</div></div>
          <div class="ph-card" style="margin:0;"><div style="font-size:0.78rem;color:#94a3b8;">Transactions Found</div><div style="font-size:1.5rem;font-weight:900;color:#f8fafc;margin-top:4px;">${Number(sum.transactionCount ?? items.length) + actorPayList.length + sponList.length}</div></div>
        </div>

        <div style="display:flex;justify-content:flex-end;margin-bottom:10px;">
          <button type="button" class="ph-btn-outline"
            onclick="const p=document.getElementById('txf-filter-panel');const open=p.style.display==='none';p.style.display=open?'block':'none';this.textContent=open?'Hide Filter ▲':'Filter ▼';">Filter ▼</button>
        </div>
        <div id="txf-filter-panel" class="ph-card" style="display:none;">
          <div class="ph-grid-3" style="margin-bottom:10px;">
            <div><label class="ph-lbl">Search (Txn / Invoice / Project)</label><input id="txf-q" class="ph-input" value="${esc(st.txFilters.q)}" placeholder="INV-EW-, pay_, project..."></div>
            <div><label class="ph-lbl">From Date</label><input id="txf-from" type="date" class="ph-input" value="${esc(st.txFilters.dateFrom)}"></div>
            <div><label class="ph-lbl">To Date</label><input id="txf-to" type="date" class="ph-input" value="${esc(st.txFilters.dateTo)}"></div>
            <div><label class="ph-lbl">Status</label>
              <select id="txf-status" class="ph-select">
                ${['ALL', 'CREATED', 'PENDING', 'PAID', 'FAILED', 'REFUNDED', 'PARTIALLY_REFUNDED'].map(s => `<option value="${s}" ${st.txFilters.status === s ? 'selected' : ''}>${s}</option>`).join('')}
              </select>
            </div>
            <div><label class="ph-lbl">Project / Face Request</label>
              <select id="txf-fr" class="ph-select">
                <option value="">All Projects</option>
                ${(opts.projects || []).map(p => `<option value="${p.id}" ${String(st.txFilters.faceRequestId) === String(p.id) ? 'selected' : ''}>${esc(p.label)}</option>`).join('')}
              </select>
            </div>
            <div><label class="ph-lbl">Casting Company</label>
              <select id="txf-cc" class="ph-select">
                <option value="">All Casting Companies</option>
                ${(opts.castingCompanies || []).map(c => `<option value="${c.id}" ${String(st.txFilters.castingCompanyId) === String(c.id) ? 'selected' : ''}>${esc(c.name)}</option>`).join('')}
              </select>
            </div>
            <div><label class="ph-lbl">Payment Method</label>
              <select id="txf-method" class="ph-select">
                ${['ALL', 'UPI', 'CARD', 'NETBANKING', 'WALLET', 'OFFLINE', 'RAZORPAY'].map(m => `<option value="${m}" ${st.txFilters.paymentMethod === m ? 'selected' : ''}>${m}</option>`).join('')}
              </select>
            </div>
            <div><label class="ph-lbl">Min Amount (INR)</label><input id="txf-min" type="number" class="ph-input" value="${esc(st.txFilters.minAmount)}" placeholder="0"></div>
            <div><label class="ph-lbl">Max Amount (INR)</label><input id="txf-max" type="number" class="ph-input" value="${esc(st.txFilters.maxAmount)}" placeholder="Any"></div>
          </div>
          <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
            <div style="display:flex;gap:8px;align-items:center;">
              <select id="txf-sortby" class="ph-select" style="width:auto;">
                <option value="dateTime" ${st.txFilters.sortBy === 'dateTime' ? 'selected' : ''}>Sort: Date</option>
                <option value="amount" ${st.txFilters.sortBy === 'amount' ? 'selected' : ''}>Sort: Amount</option>
                <option value="status" ${st.txFilters.sortBy === 'status' ? 'selected' : ''}>Sort: Status</option>
              </select>
              <select id="txf-sortdir" class="ph-select" style="width:auto;">
                <option value="desc" ${st.txFilters.sortDir === 'desc' ? 'selected' : ''}>Descending</option>
                <option value="asc" ${st.txFilters.sortDir === 'asc' ? 'selected' : ''}>Ascending</option>
              </select>
            </div>
            <div style="display:flex;gap:8px;">
              <button type="button" class="ph-btn-outline" onclick="window.PH_FINANCE.resetTxFilters()">Reset</button>
              <button type="button" class="ph-btn" onclick="window.PH_FINANCE.applyTxFilters()">Apply Filters</button>
            </div>
          </div>
        </div>

        <div class="ph-card" style="padding:16px 18px;">
          <h3 style="margin:0 0 12px;font-size:1rem;">Payments &amp; Invoices (${items.length})</h3>
          ${items.length ? `<div style="display:grid;gap:8px;">
            ${items.map((r, idx) => `
              <div class="ph-tx-row">
                <div class="ph-tx-row-head"
                  onclick="const d=document.getElementById('tx-more-${idx}');const o=d.style.display==='none';d.style.display=o?'block':'none';this.querySelector('.tx-more-btn').textContent=o?'Hide ▲':'More ▾';">
                  <div style="display:flex;align-items:center;gap:12px;min-width:0;">
                    <div style="width:40px;height:40px;border-radius:50%;background:#f9ebe0;color:#8b1a1a;display:flex;align-items:center;justify-content:center;font-weight:900;font-size:1rem;flex-shrink:0;">${esc((r.castingCompanyName || 'P')[0].toUpperCase())}</div>
                    <div style="min-width:0;">
                      <div style="font-weight:800;font-size:0.94rem;color:#2b1414;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(r.castingCompanyName || r.projectName)}</div>
                      <div style="font-size:0.76rem;color:#6e5250;">${esc(String(r.dateTime || '').replace('T', ' ').slice(0, 16))} · ${esc(r.projectName || '')}</div>
                    </div>
                  </div>
                  <div style="display:flex;align-items:center;gap:10px;flex-shrink:0;">
                    <div style="text-align:right;">
                      <div style="font-weight:900;font-size:0.98rem;color:#2b1414;">${inr(r.amount)}</div>
                      <div style="font-size:0.7rem;font-weight:800;color:${r.status === 'PAID' || r.status === 'FUNDS_CONFIRMED' ? '#166534' : '#92400e'};">${esc(r.status)}</div>
                    </div>
                    <span class="tx-more-btn ph-btn-outline" style="padding:5px 10px;font-size:0.74rem;">More ▾</span>
                  </div>
                </div>
                <div id="tx-more-${idx}" class="ph-tx-row-more" style="display:none;">
                  <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(170px,1fr));gap:6px;margin-bottom:10px;">
                    <div><strong>Request:</strong> ${esc(r.requestCode || '-')}</div>
                    <div><strong>Type:</strong> ${esc(r.transactionType || '-')}</div>
                    <div><strong>Method:</strong> ${esc(r.paymentMethod || '-')}</div>
                    <div><strong>Ref:</strong> <code>${esc(r.transactionRef || '-')}</code></div>
                    ${r.razorpayOrderId ? `<div><strong>Order ID:</strong> <code>${esc(r.razorpayOrderId)}</code></div>` : ''}
                    ${r.razorpayPaymentId ? `<div><strong>Payment ID:</strong> <code>${esc(r.razorpayPaymentId)}</code></div>` : ''}
                  </div>
                  <div style="display:flex;gap:8px;flex-wrap:wrap;">
                    ${r.invoiceId ? `<a class="ph-btn" style="padding:6px 12px;font-size:0.76rem;text-decoration:none;" href="/api/production-house/invoices/${r.invoiceId}/pdf">⬇ Download Invoice (${esc(r.invoiceNumber)})</a>` : ''}
                    ${r.creditNoteId ? `<a class="ph-btn-amber" style="padding:6px 12px;font-size:0.76rem;text-decoration:none;" href="/api/production-house/credit-notes/${r.creditNoteId}/pdf">⬇ Credit Note</a>` : ''}
                    <button type="button" class="ph-btn-outline" style="padding:6px 12px;font-size:0.76rem;" onclick="window.PH_FINANCE.openTxDetail('${esc(r.txKey)}')">Full Breakdown</button>
                  </div>
                </div>
              </div>
            `).join('')}
          </div>` : '<div style="text-align:center;color:#6e5250;padding:22px;">No transactions match your active filters.</div>'}

          ${data.totalPages > 1 ? `
            <div style="display:flex;justify-content:space-between;align-items:center;margin-top:12px;">
              <small style="color:#6e5250;">Page ${(data.page || 0) + 1} of ${data.totalPages} (${data.totalElements} records)</small>
              <div style="display:flex;gap:8px;">
                <button type="button" class="ph-btn-outline" ${data.page <= 0 ? 'disabled' : ''} onclick="window.PH_FINANCE.setTxPage(${(data.page || 0) - 1})">&larr; Prev</button>
                <button type="button" class="ph-btn-outline" ${(data.page + 1) >= data.totalPages ? 'disabled' : ''} onclick="window.PH_FINANCE.setTxPage(${(data.page || 0) + 1})">Next &rarr;</button>
              </div>
            </div>
          ` : ''}
        </div>

        <div class="ph-card" style="padding:16px 18px;margin-top:14px;">
          <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:12px;">
            <h3 style="margin:0;font-size:1rem;">Brand Sponsorship Payments (${sponList.length})</h3>
            <strong style="font-size:0.86rem;color:#8b1a1a;">Total: ${inr(sponPaidSum)}</strong>
          </div>
          ${sponList.length ? `<div style="overflow-x:auto;">
            <table style="width:100%;border-collapse:collapse;font-size:0.82rem;">
              <thead><tr style="text-align:left;border-bottom:1px solid rgba(139,26,26,0.14);color:#6e5250;">
                <th style="padding:8px;">Invoice / Ref #</th>
                <th style="padding:8px;">Project &amp; Brand</th>
                <th style="padding:8px;">Milestone</th>
                <th style="padding:8px;">Mode</th>
                <th style="padding:8px;">Base + GST</th>
                <th style="padding:8px;">Total Paid</th>
                <th style="padding:8px;">Date</th>
                <th style="padding:8px;">Status</th>
              </tr></thead>
              <tbody>
                ${sponList.map(t => `<tr style="border-bottom:1px solid rgba(139,26,26,0.08);">
                  <td style="padding:8px;"><strong>${esc(t.invoiceNumber || t.transactionId)}</strong><br><code style="font-size:0.72rem;color:#6e5250;">${esc(t.referenceNumber || '—')}</code></td>
                  <td style="padding:8px;"><strong>${esc(t.projectTitle)}</strong><br><span style="color:#6e5250;font-size:0.74rem;">${esc(t.counterpartyName || t.brandName || '')}</span></td>
                  <td style="padding:8px;">${esc(t.milestoneType)}</td>
                  <td style="padding:8px;">${esc(t.paymentMode)}</td>
                  <td style="padding:8px;">${inr(t.baseAmount)} + ${inr(t.gstAmount)}</td>
                  <td style="padding:8px;"><strong>${inr(t.totalAmount)}</strong></td>
                  <td style="padding:8px;">${esc(String(t.confirmedAt || '').slice(0, 10))}</td>
                  <td style="padding:8px;"><span style="background:#dcfce7;color:#166534;padding:3px 8px;border-radius:999px;font-weight:800;font-size:0.72rem;">${esc(t.status || 'CONFIRMED')}</span></td>
                </tr>`).join('')}
              </tbody>
            </table>
          </div>` : '<div style="text-align:center;color:#6e5250;padding:18px;">No confirmed sponsorship payments yet.</div>'}
        </div>

        <div class="ph-card" style="padding:16px 18px;">
          <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:12px;">
            <h3 style="margin:0;font-size:1rem;">Direct Actor Payments (${actorPayList.length})</h3>
            <strong style="font-size:0.86rem;color:#8b1a1a;">Total: ${inr(actorPaidSum)}</strong>
          </div>
          ${actorPayList.length ? `<div style="display:grid;gap:8px;">
            ${actorPayList.map((p, idx) => `
              <div class="ph-tx-row">
                <div class="ph-tx-row-head"
                  onclick="const d=document.getElementById('ap-more-${idx}');const o=d.style.display==='none';d.style.display=o?'block':'none';this.querySelector('.ap-more-btn').textContent=o?'Hide ▲':'More ▾';">
                  <div style="display:flex;align-items:center;gap:12px;min-width:0;">
                    <div style="width:40px;height:40px;border-radius:50%;background:#dcfce7;color:#166534;display:flex;align-items:center;justify-content:center;font-weight:900;font-size:1rem;flex-shrink:0;">${esc((p.actorName || 'A')[0].toUpperCase())}</div>
                    <div style="min-width:0;">
                      <div style="font-weight:800;font-size:0.94rem;color:#2b1414;">${esc(p.actorName)} <small style="font-weight:700;color:#8b1a1a;">(${esc(p.paymentStage)})</small></div>
                      <div style="font-size:0.76rem;color:#6e5250;">${esc(p.paymentDate || '-')} · ${esc(p.characterName || 'Actor')}</div>
                    </div>
                  </div>
                  <div style="display:flex;align-items:center;gap:10px;flex-shrink:0;">
                    <div style="text-align:right;">
                      <div style="font-weight:900;font-size:0.98rem;color:#2b1414;">${inr(p.paidAmount)}</div>
                      <div style="font-size:0.7rem;font-weight:800;color:#166534;">${esc(p.actorConfirmationStatus === 'RECEIVED' ? 'RECEIVED ✓' : p.status)}</div>
                    </div>
                    <span class="ap-more-btn ph-btn-outline" style="padding:5px 10px;font-size:0.74rem;">More ▾</span>
                  </div>
                </div>
                <div id="ap-more-${idx}" class="ph-tx-row-more" style="display:none;">
                  <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(160px,1fr));gap:6px;margin-bottom:10px;">
                    <div><strong>Code:</strong> <code>${esc(p.paymentCode)}</code></div>
                    <div><strong>Method:</strong> ${esc(p.paymentMethod || '-')}</div>
                    <div><strong>Reference ID:</strong> <code>${esc(p.referenceId || '-')}</code></div>
                    <div><strong>Gross:</strong> ${inr(p.grossAmount)}</div>
                    <div><strong>TDS:</strong> ${inr(p.tdsAmount)}</div>
                    <div><strong>Net Paid:</strong> <strong>${inr(p.paidAmount)}</strong></div>
                  </div>
                  <button type="button" class="ph-btn" style="padding:6px 12px;font-size:0.76rem;" onclick="window.PH_FINANCE.downloadDirectActorReceipt(${idx})">⬇ Download Invoice / Receipt</button>
                </div>
              </div>
            `).join('')}
          </div>` : '<div style="text-align:center;color:#6e5250;padding:18px;">No direct actor payments recorded yet.</div>'}
        </div>
      `;
      window.__phDirectActorPaymentsCache = actorPayList;
    } catch (err) {
      root.innerHTML = `<div class="ph-card" style="color:#fecaca;">Failed to load Transaction History: ${esc(err.message)}</div>`;
    }
  }

  async function openTxDetail(txKey) {
    try {
      const d = await api('/api/production-house/transactions/' + encodeURIComponent(txKey));
      const pr = d.paymentRequest || {};
      const inv = d.invoice;
      const rzp = d.razorpayTransaction;
      const sum = d.ledgerSummary || {};
      window.PH.openModal(`
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
          <h3 style="margin:0;">Transaction Detail — ${esc(txKey)}</h3>
          <button type="button" class="ph-btn-outline" onclick="window.PH.closeModal()">✕ Close</button>
        </div>
        <div class="ph-grid-2" style="margin-bottom:14px;">
          <div style="padding:12px;border:1px solid rgba(255,255,255,0.1);border-radius:12px;font-size:0.84rem;line-height:1.7;">
            <strong>Payment Breakdown</strong>
            <div>Actor Advances (Pass-Through): <strong>${inr(pr.actorAdvancesTotal)}</strong></div>
            <div>Casting Service Fee (${esc(pr.serviceFeeType)} ${esc(pr.serviceFeeRate)}): <strong>${inr(pr.serviceFeeAmount)}</strong></div>
            <div>GST (${esc(pr.gstRatePercent)}% · ${esc(pr.gstSupplyType)}): <strong>${inr(pr.gstAmount)}</strong></div>
            ${pr.gstSupplyType === 'IGST'
              ? `<small style="color:#94a3b8;">IGST: ${inr(pr.igstAmount)}</small>`
              : `<small style="color:#94a3b8;">CGST: ${inr(pr.cgstAmount)} · SGST: ${inr(pr.sgstAmount)}</small>`}
            <div style="margin-top:4px;font-size:1rem;color:#34d399;">Total Payable: <strong>${inr(pr.totalPayableAmount)}</strong></div>
          </div>
          <div style="padding:12px;border:1px solid rgba(255,255,255,0.1);border-radius:12px;font-size:0.84rem;line-height:1.7;">
            <strong>Gateway &amp; Ledger Summary</strong>
            <div>Razorpay Order ID: <code>${esc(rzp?.razorpayOrderId || pr.latestRazorpayOrderId || 'OFFLINE')}</code></div>
            <div>Payment / Ref ID: <code>${esc(rzp?.razorpayPaymentId || pr.latestRazorpayPaymentId || pr.offlineReferenceNo || '—')}</code></div>
            <div>Method: <strong>${esc(rzp?.paymentMethod || pr.latestPaymentMethod || '—')}</strong></div>
            <div>Request Held Escrow Balance: <strong>${inr(sum.balanceHeldByCastingCompany)}</strong></div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:8px;">
              <a class="ph-btn" style="text-decoration:none;padding:6px 10px;font-size:0.78rem;" href="/api/production-house/transactions/${encodeURIComponent(txKey)}/receipt-pdf">⬇ Payment Receipt PDF</a>
              ${inv ? `<a class="ph-btn-outline" style="text-decoration:none;padding:6px 10px;font-size:0.78rem;" href="/api/production-house/invoices/${inv.id}/pdf">⬇ Invoice ${esc(inv.invoiceNumber)}</a>` : ''}
            </div>
          </div>
        </div>
        ${(d.creditNotes || []).length ? `
          <div style="margin-bottom:12px;">
            <strong style="font-size:0.88rem;">Linked Credit Notes</strong>
            ${(d.creditNotes || []).map(cn => `
              <div style="padding:8px 10px;border:1px solid rgba(251,191,36,0.3);border-radius:10px;margin-top:6px;display:flex;justify-content:space-between;align-items:center;">
                <span><strong>${esc(cn.creditNoteNumber)}</strong> · ${inr(cn.totalCreditAmount)} · ${esc(cn.reason)}</span>
                <a class="ph-btn-amber" style="text-decoration:none;padding:4px 8px;font-size:0.75rem;" href="/api/production-house/credit-notes/${cn.id}/pdf">⬇ Credit Note PDF</a>
              </div>
            `).join('')}
          </div>` : ''}
        <div>
          <strong style="font-size:0.88rem;">Status &amp; Activity Timeline</strong>
          <div style="max-height:220px;overflow-y:auto;margin-top:6px;">
            ${(d.timeline || []).map(t => `
              <div style="padding:7px 10px;border-bottom:1px solid rgba(255,255,255,0.08);font-size:0.8rem;">
                <strong>${esc(t.actionType)}</strong> <small style="color:#94a3b8;">· ${esc(t.actorName)} · ${esc(String(t.createdAt).replace('T', ' ').slice(0, 16))}</small>
                <div style="color:#cbd5e1;">${esc(t.summary)}</div>
              </div>
            `).join('') || '<p style="color:#94a3b8;font-size:0.82rem;">No timeline events yet.</p>'}
          </div>
        </div>
      `);
    } catch (err) { toast(err.message, true); }
  }

  // ==================== FACE REQUEST FINANCE MODAL (PAYMENTS TAB) ====================
  async function openFaceRequestFinance(reqId, tab) {
    st.activeFinanceReqId = reqId;
    if (tab) st.activeFinanceTab = tab;
    try {
      const data = await api(`/api/production-house/face-requests/${reqId}/finance`);
      const agr = data.agreement || {};
      const pr = data.activePaymentRequest;
      const ledger = data.ledger || {};
      const lsum = ledger.summary || {};
      const t = st.activeFinanceTab;

      window.PH.openModal(`
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:12px;">
          <div>
            <h3 style="margin:0;">💳 Face Request Finance — ${esc(data.projectName)} (${esc(data.requestCode)})</h3>
            <small style="color:#94a3b8;">Agreement · Final Selection · Razorpay / Offline Payments · Escrow Ledger · Cancellation &amp; Disputes</small>
          </div>
          <button type="button" class="ph-btn-outline" onclick="window.PH.closeModal()">✕ Close</button>
        </div>

        <div class="ph-tabs">
          <button type="button" class="ph-tab ${t === 'agreement' ? 'active' : ''}" onclick="window.PH_FINANCE.openModalTab(${reqId}, 'agreement')">1. Agreement (${esc(agr.status)})</button>
          <button type="button" class="ph-tab ${t === 'payment' ? 'active' : ''}" onclick="window.PH_FINANCE.openModalTab(${reqId}, 'payment')">2. Payments ${pr ? '(' + esc(pr.status) + ')' : ''}</button>
          <button type="button" class="ph-tab ${t === 'history' ? 'active' : ''}" onclick="window.PH_FINANCE.openModalTab(${reqId}, 'history')">3. Transaction History</button>
          <button type="button" class="ph-tab ${t === 'ledger' ? 'active' : ''}" onclick="window.PH_FINANCE.openModalTab(${reqId}, 'ledger')">4. Escrow Ledger</button>
          <button type="button" class="ph-tab ${t === 'cancel' ? 'active' : ''}" onclick="window.PH_FINANCE.openModalTab(${reqId}, 'cancel')">5. Cancel / Disputes</button>
        </div>

        <div id="ph-fin-tab-body"></div>
      `);

      const body = document.getElementById('ph-fin-tab-body');
      if (t === 'agreement') renderAgreementTab(body, data);
      else if (t === 'payment') renderPaymentTab(body, data);
      else if (t === 'history') await renderScopedHistoryTab(body, reqId);
      else if (t === 'ledger') renderLedgerTab(body, data, lsum);
      else renderCancelDisputesTab(body, data);
    } catch (err) { toast(err.message, true); }
  }

  function renderAgreementTab(body, data) {
    const a = data.agreement || {};
    body.innerHTML = `
      <div style="padding:8px 12px;border-radius:10px;background:rgba(245,158,11,0.14);border:1px solid rgba(251,191,36,0.4);color:#fde68a;font-size:0.8rem;margin-bottom:12px;">
        ⚠ <strong>${esc(a.disclaimer || 'Sample terms. Please have these reviewed by a lawyer before use.')}</strong>
      </div>
      <div class="ph-grid-2" style="margin-bottom:12px;font-size:0.85rem;line-height:1.75;">
        <div style="padding:14px;border:1px solid rgba(255,255,255,0.1);border-radius:12px;">
          <div><strong>Agreement:</strong> ${esc(a.agreementCode)} (v${a.templateVersion})</div>
          <div><strong>Fee:</strong> ${a.feeType === 'FIXED' ? inr(a.feeValue) + ' Fixed' : esc(a.feeValue) + '%'} + ${esc(a.gstRatePercent)}% GST <span style="color:#34d399;font-weight:700;">(Finding Fee Only)</span></div>
          <div><strong>Payment Due:</strong> Within ${a.paymentDueDays} day(s)</div>
        </div>
        <div style="padding:14px;border:1px solid rgba(255,255,255,0.1);border-radius:12px;">
          <div><strong>Production House:</strong> ${a.phAccepted ? '✅ Accepted (' + esc(a.phAcceptedByName) + ')' : '⏳ Pending'}</div>
          <div><strong>Casting Company:</strong> ${a.ccAccepted ? '✅ Accepted (' + esc(a.ccAcceptedByName) + ')' : '⏳ Pending'}</div>
          <div><strong>Actor Fee:</strong> Paid directly by Production House (zero fee to actors)</div>
        </div>
      </div>
      <div style="padding:11px 14px;border:1px solid rgba(139,26,26,0.18);border-radius:10px;font-size:0.82rem;color:#cbd5e1;margin-bottom:14px;line-height:1.55;">
        <div>Production House pays the Casting Company's finding fee (+ GST) to unlock consenting actor contacts. Actor offers, advances, and shoot payments are handled directly between Production House and Actor.</div>
        <div style="margin-top:6px;"><strong>Actor Accountability &amp; Refund Clause:</strong> If an actor declines the Offer Letter or does not respond to the Production House's messages, the Casting Company is responsible for coordinating or replacing the candidate. In the worst case, the Casting Company must return the finding fee when the Production House raises a <strong>Request to Repay</strong>.</div>
      </div>
      <div style="display:flex;gap:10px;flex-wrap:wrap;justify-content:space-between;align-items:center;">
        <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
          <button type="button" class="ph-btn" onclick="window.PH_FINANCE.acceptAgreement(${data.faceRequestId})">${a.phAccepted ? '↻ Re-accept Agreement' : '✓ Accept Agreement'}</button>
          ${a.status === 'BOTH_ACCEPTED'
            ? '<span class="ph-pill ph-pill-green">✓ Accepted by Both Parties</span>'
            : '<span class="ph-pill ph-pill-amber">Waiting for both parties to accept</span>'}
        </div>
        <a class="ph-btn-outline" style="text-decoration:none;" href="/api/production-house/face-requests/${data.faceRequestId}/agreement/pdf">⬇ Download PDF</a>
      </div>`;
  }

  function renderPaymentTab(body, data) {
    const pr = data.activePaymentRequest;
    if (!pr) {
      body.innerHTML = `
        <div style="padding:16px;border:1px solid rgba(255,255,255,0.1);border-radius:12px;font-size:0.86rem;">
          ${data.selectedListSubmitted
            ? 'Final Selected List is submitted. Waiting for Casting Company to send the Payment Request with GST &amp; fee breakdown.'
            : 'Complete Step 1 (Both parties accept Agreement + Production House submits Final Selected List) before a Payment Request can be sent.'}
        </div>`;
      return;
    }
    const canPayOnline = ['SENT', 'PENDING', 'FAILED'].includes(String(pr.status || '').toUpperCase());
    const canOffline = canPayOnline;
    const inv = (data.invoices || [])[0];
    const rzpTxs = data.razorpayTransactions || [];
    body.innerHTML = `
      <div style="padding:14px;border:1px solid rgba(52,211,153,0.3);border-radius:12px;margin-bottom:14px;">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:10px;">
          <div>
            <strong style="font-size:1rem;">${esc(pr.paymentRequestCode)}</strong>
            <span class="ph-pill ${badgeCls(pr.status)}">${esc(pr.status)}</span>
            ${pr.fundsConfirmed ? '<span class="ph-pill ph-pill-green">✓ Receipt Confirmed</span>' : ''}
          </div>
          <small style="color:#94a3b8;">Due Date: ${esc(pr.dueDate || '—')}</small>
        </div>
        <div class="ph-grid-2" style="font-size:0.86rem;line-height:1.7;">
          <div>
            <div style="color:#93c5fd;font-size:0.8rem;margin-bottom:4px;">ℹ Actor Payments: <strong>Handled directly by your Production Company</strong></div>
            <div>Casting Finding Fee (${esc(pr.serviceFeeType)} ${esc(pr.serviceFeeRate)}): <strong>${inr(pr.serviceFeeAmount)}</strong></div>
            <div>GST (${esc(pr.gstRatePercent)}% · ${esc(pr.gstSupplyType)}): <strong>${inr(pr.gstAmount)}</strong></div>
          </div>
          <div>
            <div style="font-size:1.25rem;font-weight:900;color:#34d399;">Total Payable (Razorpay): ${inr(pr.totalPayableAmount)}</div>
            ${pr.latestRazorpayPaymentId ? `<div>Razorpay Payment ID: <code>${esc(pr.latestRazorpayPaymentId)}</code> (${esc(pr.latestPaymentMethod)})</div>` : ''}
            ${pr.offlineReferenceNo ? `<div>Offline Ref (${esc(pr.offlineMethod)}): <code>${esc(pr.offlineReferenceNo)}</code></div>` : ''}
            ${pr.actorPayoutDeadlineAt ? `<div style="color:#fde68a;">Actor Payout Deadline: ${esc(String(pr.actorPayoutDeadlineAt).replace('T', ' ').slice(0, 16))}</div>` : ''}
          </div>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:12px;">
          ${canPayOnline ? `<button type="button" class="ph-btn" onclick="window.PH_FINANCE.payViaRazorpay(${data.faceRequestId}, ${pr.id}, ${Number(pr.totalPayableAmount || 0)})">${pr.status === 'FAILED' ? '↻ Retry Payment (Razorpay)' : '💳 Pay Now via Razorpay'}</button>` : ''}
          ${inv ? `<a class="ph-btn" style="text-decoration:none;" href="/api/production-house/invoices/${inv.id}/pdf">⬇ Download Tax Invoice (${esc(inv.invoiceNumber)})</a>` : ''}
          ${['PAID', 'FUNDS_CONFIRMED'].includes(String(pr.status || '').toUpperCase()) ? `<button type="button" class="ph-btn-amber" onclick="window.PH_FINANCE.requestFeeRepay(${data.faceRequestId})">↩ Request to Repay Fee</button>` : ''}
        </div>
      </div>

      ${canOffline ? `
        <form id="ph-offline-pay-form" style="padding:14px;border:1px solid rgba(255,255,255,0.1);border-radius:12px;margin-bottom:14px;">
          <h4 style="margin:0 0 8px;">Alternative: Record Offline Payment (Bank Transfer / Cheque)</h4>
          <div class="ph-grid-2">
            <div><label class="ph-lbl">Method</label>
              <select name="method" class="ph-select">
                <option value="BANK_TRANSFER">Bank Transfer (NEFT / RTGS / IMPS)</option>
                <option value="CHEQUE">Cheque</option>
              </select>
            </div>
            <div><label class="ph-lbl">UTR / Cheque Reference No *</label><input name="referenceNo" class="ph-input" required placeholder="e.g., UTR99887766"></div>
            <div><label class="ph-lbl">Upload Receipt (PDF / JPG / PNG, Encrypted)</label><input type="file" name="receiptFile" accept=".pdf,.jpg,.jpeg,.png" class="ph-input"></div>
            <div><label class="ph-lbl">Notes</label><input name="note" class="ph-input" placeholder="Bank transfer details..."></div>
          </div>
          <div style="margin-top:10px;display:flex;justify-content:flex-end;">
            <button type="submit" class="ph-btn-outline">Submit Offline Receipt for Casting Approval</button>
          </div>
        </form>` : ''}

      <div>
        <h4 style="margin:0 0 8px;">Gateway Attempts (${rzpTxs.length})</h4>
        ${rzpTxs.length ? rzpTxs.map(tx => `
          <div style="padding:8px 10px;border:1px solid rgba(255,255,255,0.08);border-radius:10px;margin-bottom:6px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;font-size:0.8rem;">
            <div><strong>${esc(tx.internalTxnRef)}</strong> · Order: <code>${esc(tx.razorpayOrderId)}</code> ${tx.razorpayPaymentId ? '· Pay: <code>' + esc(tx.razorpayPaymentId) + '</code>' : ''}</div>
            <div><strong>${inr(tx.amountInr)}</strong> <span class="ph-pill ${badgeCls(tx.status)}">${esc(tx.status)}</span></div>
          </div>
        `).join('') : '<p style="font-size:0.82rem;color:#94a3b8;">No Razorpay checkout attempts yet.</p>'}
      </div>`;

    document.getElementById('ph-offline-pay-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        await api(`/api/production-house/payment-requests/${pr.id}/offline`, { method: 'POST', body: new FormData(ev.target) });
        toast('Offline payment receipt submitted securely to Casting Company.');
        await openFaceRequestFinance(data.faceRequestId, 'payment');
      } catch (err) { toast(err.message, true); }
    });
  }

  async function renderScopedHistoryTab(body, reqId) {
    const res = await api('/api/production-house/transactions?faceRequestId=' + encodeURIComponent(reqId));
    const items = res.items || [];
    body.innerHTML = items.length ? items.map(r => `
      <div style="padding:10px 12px;border:1px solid rgba(255,255,255,0.1);border-radius:10px;margin-bottom:8px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;font-size:0.82rem;">
        <div>
          <strong>${esc(r.transactionRef)}</strong> (${esc(r.transactionType)}) · ${esc(r.paymentMethod)}
          <div style="color:#94a3b8;">${esc(String(r.dateTime || '').replace('T', ' ').slice(0, 16))} · Razorpay: <code>${esc(r.razorpayPaymentId || r.razorpayOrderId || '—')}</code></div>
        </div>
        <div style="display:flex;gap:8px;align-items:center;">
          <strong>${inr(r.amount)}</strong>
          <span class="ph-pill ${badgeCls(r.status)}">${esc(r.status)}</span>
          ${r.invoiceId ? `<a class="ph-btn-outline" style="padding:4px 8px;text-decoration:none;font-size:0.75rem;" href="/api/production-house/invoices/${r.invoiceId}/pdf">⬇ ${esc(r.invoiceNumber)}</a>` : ''}
          ${r.creditNoteId ? `<a class="ph-btn-amber" style="padding:4px 8px;text-decoration:none;font-size:0.75rem;" href="/api/production-house/credit-notes/${r.creditNoteId}/pdf">⬇ ${esc(r.creditNoteNumber)}</a>` : ''}
        </div>
      </div>
    `).join('') : '<p style="color:#94a3b8;">No transactions recorded for this Face Request yet.</p>';
  }

  function renderLedgerTab(body, data, lsum) {
    const entries = (data.ledger && data.ledger.entries) || [];
    const aps = data.actorPayments || [];
    body.innerHTML = `
      <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:10px;">
        <strong>Face Request Escrow &amp; Tax Ledger</strong>
        <div style="display:flex;gap:8px;">
          <a class="ph-btn-outline" style="text-decoration:none;" href="/api/production-house/face-requests/${data.faceRequestId}/ledger/export?format=csv">⬇ Export CSV</a>
          <a class="ph-btn" style="text-decoration:none;" href="/api/production-house/face-requests/${data.faceRequestId}/ledger/export?format=pdf">⬇ Export PDF</a>
        </div>
      </div>
      <div class="ph-grid-2" style="margin-bottom:12px;font-size:0.84rem;line-height:1.7;">
        <div style="padding:10px;border:1px solid rgba(255,255,255,0.1);border-radius:10px;">
          <div>Received from Production House: <strong>${inr(lsum.receivedFromProductionHouse)}</strong></div>
          <div>Service Fee Collected: <strong>${inr(lsum.serviceFeeCollected)}</strong></div>
          <div>GST Collected: <strong>${inr(lsum.gstCollected)}</strong></div>
          <div>Refunded to PH: <strong>${inr(lsum.totalRefunded)}</strong></div>
        </div>
        <div style="padding:10px;border:1px solid rgba(255,255,255,0.1);border-radius:10px;">
          <div>Paid to Actors (Gross): <strong>${inr(lsum.totalPaidToActorsGross)}</strong></div>
          <div>TDS Deducted: <strong>${inr(lsum.totalTdsDeducted)}</strong></div>
          <div>Net Paid to Actors: <strong>${inr(lsum.totalPaidToActorsNet)}</strong></div>
          <div style="color:#fde68a;">Balance Held by Casting Co.: <strong>${inr(lsum.balanceHeldByCastingCompany)}</strong></div>
        </div>
      </div>
      <h4 style="margin:8px 0;">Actor Advance Disbursements &amp; Receipts (${aps.length})</h4>
      ${aps.map(a => `
        <div style="padding:9px 11px;border:1px solid rgba(255,255,255,0.08);border-radius:10px;margin-bottom:6px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;font-size:0.8rem;">
          <div>
            <strong>${esc(a.actorName)}</strong> (${esc(a.characterName)}) · Gross ${inr(a.grossAmount)} · TDS ${inr(a.tdsAmount)} · Net ${inr(a.paidAmount)}
            <div style="color:#94a3b8;">Booking: <strong>${esc(a.bookingStatus)}</strong> · Actor Confirms: <strong>${esc(a.actorConfirmationStatus)}</strong> ${a.referenceId ? '· Ref: ' + esc(a.referenceId) : ''}</div>
          </div>
          <div style="display:flex;gap:6px;align-items:center;">
            <span class="ph-pill ${badgeCls(a.status)}">${esc(a.status)}</span>
            ${a.adviceId ? `<a class="ph-btn-outline" style="padding:4px 8px;text-decoration:none;" href="/api/production-house/payment-advices/${a.adviceId}/pdf">⬇ Advice</a>` : ''}
            ${a.receiptFile ? `<a class="ph-btn-outline" style="padding:4px 8px;text-decoration:none;" target="_blank" href="/api/production-house/secure-receipts/${encodeURIComponent(a.receiptFile)}">📎 Receipt</a>` : ''}
          </div>
        </div>
      `).join('') || '<p style="color:#94a3b8;font-size:0.82rem;">No actor advance schedules yet.</p>'}
      <h4 style="margin:12px 0 6px;">Immutable Ledger Entries (${entries.length})</h4>
      ${entries.map(e => `
        <div style="padding:6px 10px;border-bottom:1px solid rgba(255,255,255,0.08);font-size:0.78rem;">
          <strong>${esc(e.entryCode)}</strong> · ${esc(e.entryType)} (${esc(e.direction)}) · Gross ${inr(e.grossAmount)} · Net ${inr(e.netAmount)} · ${esc(e.partyName)} · <small style="color:#94a3b8;">${esc(e.reason)}</small>
        </div>
      `).join('')}`;
  }

  function renderCancelDisputesTab(body, data) {
    const prev = data.cancellationPreview || {};
    const disputes = data.disputes || [];
    const cancelled = data.status === 'CANCELLED';
    body.innerHTML = `
      ${!cancelled ? `
        <form id="ph-cancel-req-form" style="padding:12px;border:1px solid rgba(248,113,113,0.35);border-radius:12px;margin-bottom:14px;">
          <h4 style="margin:0 0 6px;color:#fecaca;">Cancel Face Request &amp; Agreement Refund</h4>
          <p style="font-size:0.82rem;color:#cbd5e1;margin:0 0 8px;">${esc(prev.ruleApplied || '')} ${prev.hasPaidPayment ? 'Suggested Refund: <strong>' + inr(prev.suggestedTotalRefund) + '</strong>' : ''}</p>
          <input name="reason" class="ph-input" required placeholder="Required reason for cancelling this Face Request..." style="margin-bottom:8px;">
          <button type="submit" class="ph-btn-danger">Cancel Request &amp; Apply Refund Rule</button>
        </form>` : `<div style="padding:10px;border:1px solid rgba(248,113,113,0.35);border-radius:10px;margin-bottom:12px;color:#fecaca;">Face Request is CANCELLED.</div>`}

      <form id="ph-dispute-form" style="padding:12px;border:1px solid rgba(255,255,255,0.1);border-radius:12px;margin-bottom:12px;">
        <h4 style="margin:0 0 8px;">Raise a Payment / Refund Dispute</h4>
        <div class="ph-grid-2">
          <div><label class="ph-lbl">Dispute Type</label>
            <select name="disputeType" class="ph-select">
              <option value="PAYMENT_DISPUTE">Payment Dispute</option>
              <option value="REFUND_DISPUTE">Refund Dispute</option>
              <option value="FEE_DISPUTE">Service Fee / GST Dispute</option>
            </select>
          </div>
          <div><label class="ph-lbl">Attachment (optional, encrypted)</label><input type="file" name="attachment" accept=".pdf,.jpg,.jpeg,.png" class="ph-input"></div>
          <div style="grid-column:1/-1;"><label class="ph-lbl">Subject *</label><input name="subject" class="ph-input" required placeholder="Short summary of dispute"></div>
          <div style="grid-column:1/-1;"><label class="ph-lbl">Description *</label><textarea name="description" rows="2" class="ph-textarea" required></textarea></div>
        </div>
        <div style="margin-top:8px;display:flex;justify-content:flex-end;">
          <button type="submit" class="ph-btn-amber">Submit Dispute</button>
        </div>
      </form>

      <div>
        <h4 style="margin:0 0 8px;">Active Disputes (${disputes.length})</h4>
        ${disputes.map(d => `
          <div style="padding:10px;border:1px solid rgba(255,255,255,0.1);border-radius:10px;margin-bottom:8px;font-size:0.82rem;">
            <div style="display:flex;justify-content:space-between;"><strong>${esc(d.disputeCode)} — ${esc(d.subject)}</strong><span class="ph-pill ${badgeCls(d.status)}">${esc(d.status)}</span></div>
            <div style="color:#cbd5e1;margin:4px 0;">${esc(d.description)}</div>
            ${d.resolutionNote ? `<div style="color:#34d399;">Admin Resolution: ${esc(d.resolutionNote)}</div>` : ''}
          </div>
        `).join('') || '<p style="font-size:0.82rem;color:#94a3b8;">No disputes raised.</p>'}
      </div>`;

    document.getElementById('ph-cancel-req-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      if (!confirm('Confirm cancelling this Face Request and applying the agreement refund rule?')) return;
      try {
        const fd = new FormData(ev.target);
        await api(`/api/production-house/face-requests/${data.faceRequestId}/cancel`, {
          method: 'POST', headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ reason: fd.get('reason') })
        });
        toast('Face Request cancelled & refund processed.');
        await openFaceRequestFinance(data.faceRequestId, 'cancel');
      } catch (err) { toast(err.message, true); }
    });

    document.getElementById('ph-dispute-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        await api(`/api/production-house/face-requests/${data.faceRequestId}/disputes`, { method: 'POST', body: new FormData(ev.target) });
        toast('Dispute submitted to Admin & Casting Company.');
        await openFaceRequestFinance(data.faceRequestId, 'cancel');
      } catch (err) { toast(err.message, true); }
    });
  }

  window.PH_FINANCE = {
    renderTransactionHistory,
    openFaceRequestFinance,
    openTxDetail,
    openModalTab: (reqId, tab) => openFaceRequestFinance(reqId, tab),
    applyTxFilters: () => {
      st.txPage = 0;
      st.txFilters.q = document.getElementById('txf-q')?.value || '';
      st.txFilters.dateFrom = document.getElementById('txf-from')?.value || '';
      st.txFilters.dateTo = document.getElementById('txf-to')?.value || '';
      st.txFilters.status = document.getElementById('txf-status')?.value || 'ALL';
      st.txFilters.faceRequestId = document.getElementById('txf-fr')?.value || '';
      st.txFilters.castingCompanyId = document.getElementById('txf-cc')?.value || '';
      st.txFilters.paymentMethod = document.getElementById('txf-method')?.value || 'ALL';
      st.txFilters.minAmount = document.getElementById('txf-min')?.value || '';
      st.txFilters.maxAmount = document.getElementById('txf-max')?.value || '';
      st.txFilters.sortBy = document.getElementById('txf-sortby')?.value || 'dateTime';
      st.txFilters.sortDir = document.getElementById('txf-sortdir')?.value || 'desc';
      renderTransactionHistory(document.getElementById('ph-view-root'));
    },
    resetTxFilters: () => {
      st.txPage = 0;
      st.txFilters = { dateFrom: '', dateTo: '', status: 'ALL', faceRequestId: '', castingCompanyId: '', paymentMethod: 'ALL', minAmount: '', maxAmount: '', q: '', sortBy: 'dateTime', sortDir: 'desc' };
      renderTransactionHistory(document.getElementById('ph-view-root'));
    },
    setTxPage: (p) => { st.txPage = Math.max(0, p); renderTransactionHistory(document.getElementById('ph-view-root')); },
    downloadZip: () => {
      const p = new URLSearchParams();
      if (st.txFilters.dateFrom) p.set('dateFrom', st.txFilters.dateFrom);
      if (st.txFilters.dateTo) p.set('dateTo', st.txFilters.dateTo);
      window.location.href = '/api/production-house/invoices/export-zip?' + p.toString();
    },
    downloadDirectActorReceipt: (idx) => {
      const p = (window.__phDirectActorPaymentsCache || [])[idx];
      if (!p) return;
      const win = window.open('', '_blank', 'width=720,height=640');
      if (!win) { alert('Please allow pop-ups to download the receipt.'); return; }
      win.document.write(`<!DOCTYPE html><html><head><title>Receipt ${esc(p.paymentCode)}</title>
        <style>body{font-family:Arial,sans-serif;padding:28px;color:#2b1414;}h1{color:#8b1a1a;margin:0 0 4px;}table{width:100%;border-collapse:collapse;margin-top:18px;}td{padding:10px;border-bottom:1px solid #e5d5c8;font-size:14px;}.r{text-align:right;font-weight:700;}.foot{margin-top:24px;font-size:12px;color:#6e5250;}</style>
        </head><body>
        <h1>Payment Receipt / Invoice</h1>
        <div>Entertainment World · Direct Actor Payment</div>
        <table>
          <tr><td>Payment Code</td><td class="r">${esc(p.paymentCode)}</td></tr>
          <tr><td>Actor Name</td><td class="r">${esc(p.actorName)}</td></tr>
          <tr><td>Role</td><td class="r">${esc(p.characterName || '-')}</td></tr>
          <tr><td>Payment Stage</td><td class="r">${esc(p.paymentStage)}</td></tr>
          <tr><td>Date</td><td class="r">${esc(p.paymentDate || '-')}</td></tr>
          <tr><td>Method</td><td class="r">${esc(p.paymentMethod || '-')}</td></tr>
          <tr><td>Reference ID</td><td class="r">${esc(p.referenceId || '-')}</td></tr>
          <tr><td>Gross Amount</td><td class="r">${inr(p.grossAmount)}</td></tr>
          <tr><td>TDS Deducted</td><td class="r">${inr(p.tdsAmount)}</td></tr>
          <tr><td><strong>Net Paid</strong></td><td class="r" style="color:#8b1a1a;font-size:16px;">${inr(p.paidAmount)}</td></tr>
          <tr><td>Status</td><td class="r">${esc(p.actorConfirmationStatus === 'RECEIVED' ? 'Confirmed Received' : p.status)}</td></tr>
        </table>
        <div class="foot">This is a computer-generated payment receipt. Tax settings must be confirmed with your accountant before going live.</div>
        <script>setTimeout(()=>window.print(),300);<\/script></body></html>`);
      win.document.close();
    },
    requestFeeRepay: async (reqId) => {
      const reason = prompt(
        'Enter reason for Request to Repay Finding Fee (e.g., Actor declined offer letter / Actor not responding to messages):',
        'Actor declined offer letter or is not responding to messages — requesting return of finding fee.'
      );
      if (!reason || !reason.trim()) return;
      try {
        await api(`/api/production-house/face-requests/${reqId}/disputes`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            disputeType: 'FEE_REPAY_REQUEST',
            subject: 'Request to Repay Finding Fee',
            description: reason.trim()
          })
        });
        toast('Request to Repay Fee sent to Casting Company & Admin!');
        await openFaceRequestFinance(reqId, 'cancel');
      } catch (err) { toast(err?.message || 'Unable to submit Request to Repay Fee.', true); }
    },
    acceptAgreement: async (reqId) => {
      try {
        await api(`/api/production-house/face-requests/${reqId}/agreement/accept`, { method: 'POST' });
        toast('Agreement accepted!');
        window.PH?.refreshActiveSection?.().catch(() => {});
        await openFaceRequestFinance(reqId, 'agreement');
      } catch (err) { toast(err?.message || 'Unable to accept agreement.', true); }
    },
    submitFinalList: async (reqId) => {
      try {
        await api(`/api/production-house/face-requests/${reqId}/final-select`, {
          method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({})
        });
        toast('Final Selected List submitted to Casting Company!');
        window.PH?.refreshActiveSection?.().catch(() => {});
        await openFaceRequestFinance(reqId, 'payment');
      } catch (err) { toast(err?.message || 'Unable to submit Final Selected List.', true); }
    },
    payViaRazorpay: async (reqId, prId, amountInr) => {
      if (!window.EWRazorpay) { toast('Razorpay checkout library not loaded.', true); return; }
      try {
        await window.EWRazorpay.checkout({
          amount: amountInr,
          currency: 'INR',
          description: `Face Request #${reqId} — Contact Release Fee + GST`,
          metadata: { moduleType: 'FACE_REQUEST_PAYMENT', paymentRequestId: prId, faceRequestId: reqId },
          onSuccess: async () => {
            toast('Payment verified & invoice generated!');
            window.PH?.refreshActiveSection?.().catch(() => {});
            await openFaceRequestFinance(reqId, 'payment');
          },
          onFailure: async () => {
            await openFaceRequestFinance(reqId, 'payment');
          }
        });
      } catch (err) {
        if (!err || !err.cancelled) toast(err?.message || 'Payment not completed.', true);
        await openFaceRequestFinance(reqId, 'payment');
      }
    },
    requestConsents: async (reqId) => {
      if (!confirm('Confirm anti-bypass platform terms and request contact release consent from selected actors?')) return;
      try {
        const res = await api(`/api/ph/contact-release/${reqId}/request-consents`, {
          method: 'POST', headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ acceptAntiBypass: true })
        });
        toast(`Consent requested for ${res.requestedCount || 0} candidate(s).`);
        window.PH?.refreshActiveSection?.().catch(() => {});
      } catch (err) { toast(err.message, true); }
    },
    listReleasedContacts: (reqId) => api(`/api/ph/contact-release/released-contacts${reqId ? '?faceRequestId=' + reqId : ''}`),
    saveOffer: (payload, sendNow) => api(`/api/ph/contact-release/offers?sendNow=${sendNow ? 'true' : 'false'}`, {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload)
    }),
    recordDirectPayment: (payload) => api('/api/ph/contact-release/direct-payments', {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload)
    }),
    scheduleShoot: (payload) => api('/api/ph/contact-release/schedules', {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload)
    })
  };
})();
