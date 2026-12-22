(function () {
  'use strict';

  const st = { tab: 'overdue', data: null };

  function esc(v) {
    return String(v ?? '').replace(/[&<>"']/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
  }
  function inr(v) {
    return '₹' + Number(v || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }
  async function api(url, opts) {
    const res = await fetch(url, { credentials: 'same-origin', ...(opts || {}) });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.message || data.error || 'Request failed');
    return data;
  }
  function toast(msg) {
    const t = document.getElementById('ew-toast');
    if (t) { t.textContent = msg; t.hidden = false; setTimeout(() => { t.hidden = true; }, 3200); }
    else alert(msg);
  }

  async function render() {
    const root = document.getElementById('adm-fr-finance-box');
    if (!root) return;
    root.innerHTML = '<div class="ew-panel">Loading Face Request Finance Governance Console...</div>';
    try {
      const d = await api('/api/admin/face-request-finance/overview');
      st.data = d;
      const overdue = d.overdueActorPayments || [];
      const disputes = d.disputes || [];
      const prs = d.paymentRequests || [];
      const invs = d.invoices || [];
      const failed = d.failedPayments || [];
      const wh = d.webhookLogs || [];
      const logs = d.activityLogs || [];
      const badge = document.getElementById('admin-fr-fin-badge');
      if (badge) badge.textContent = String(overdue.length + disputes.filter(x => x.status === 'OPEN').length);

      root.innerHTML = `
        <div class="ew-chip-row" style="margin-bottom:14px;">
          <button type="button" class="ew-chip ${st.tab === 'overdue' ? 'active' : ''}" onclick="window.ADM_FR_FIN.setTab('overdue')">Overdue Actors (${overdue.length})</button>
          <button type="button" class="ew-chip ${st.tab === 'templates' ? 'active' : ''}" onclick="window.ADM_FR_FIN.setTab('templates')">Templates &amp; Tax Settings</button>
          <button type="button" class="ew-chip ${st.tab === 'disputes' ? 'active' : ''}" onclick="window.ADM_FR_FIN.setTab('disputes')">Disputes (${disputes.length})</button>
          <button type="button" class="ew-chip ${st.tab === 'tx' ? 'active' : ''}" onclick="window.ADM_FR_FIN.setTab('tx')">Transactions &amp; Invoices (${prs.length})</button>
          <button type="button" class="ew-chip ${st.tab === 'logs' ? 'active' : ''}" onclick="window.ADM_FR_FIN.setTab('logs')">Failed &amp; Webhook Logs (${wh.length})</button>
          <button type="button" class="ew-chip ${st.tab === 'monthly' ? 'active' : ''}" onclick="window.ADM_FR_FIN.setTab('monthly')">Accountant Monthly Tax</button>
          <button type="button" class="ew-chip ${st.tab === 'anomalies' ? 'active' : ''}" onclick="window.ADM_FR_FIN.setTab('anomalies')">PC Anomaly Flags</button>
        </div>
        <div id="adm-fr-fin-inner"></div>`;

      const inner = document.getElementById('adm-fr-fin-inner');
      if (st.tab === 'overdue') renderOverdue(inner, overdue);
      else if (st.tab === 'templates') renderTemplatesAndTax(inner, d);
      else if (st.tab === 'disputes') renderDisputes(inner, disputes);
      else if (st.tab === 'tx') renderTxAndInvoices(inner, prs, invs);
      else if (st.tab === 'logs') renderLogs(inner, failed, wh, logs);
      else if (st.tab === 'anomalies') await renderAnomalies(inner);
      else await renderMonthly(inner);
    } catch (err) {
      root.innerHTML = `<div class="ew-panel" style="color:#b91c1c;">${esc(err.message)}</div>`;
    }
  }

  function renderOverdue(el, overdue) {
    el.innerHTML = `
      <div class="ew-panel">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
          <h3 style="margin:0;">Overdue Actor Payments (${overdue.length})</h3>
          <button type="button" class="ew-btn ew-btn-primary ew-btn-sm" onclick="window.ADM_FR_FIN.runOverdueCheck()">↻ Check Overdue SLA Now</button>
        </div>
        <div class="ew-table-wrap"><table class="ew-table">
          <thead><tr><th>Code</th><th>Project</th><th>Casting Studio</th><th>Production House</th><th>Actor</th><th>Gross</th><th>Due At</th></tr></thead>
          <tbody>
            ${overdue.length ? overdue.map(a => `<tr><td><strong>${esc(a.paymentCode)}</strong></td><td>${esc(a.projectName)}</td><td>${esc(a.castingCompanyName)}</td><td>${esc(a.productionHouseName)}</td><td>${esc(a.actorName)}</td><td>${inr(a.grossAmount)}</td><td style="color:#b91c1c;">${esc(String(a.dueAt || '').replace('T', ' ').slice(0, 16))}</td></tr>`).join('') : '<tr><td colspan="7">Zero overdue actor payments.</td></tr>'}
          </tbody>
        </table></div>
      </div>`;
  }

  function renderTemplatesAndTax(el, d) {
    const tax = d.taxSettings || {};
    const tpl = (d.agreementTemplates || [])[0] || {};
    el.innerHTML = `
      <div class="ew-panel" style="margin-bottom:14px;">
        <div style="padding:8px 12px;border-radius:8px;background:#fef3c7;color:#92400e;font-size:0.82rem;margin-bottom:10px;">
          ⚠ <strong>${esc(tax.taxNotice || 'Tax settings must be confirmed with your accountant before going live.')}</strong>
        </div>
        <h3 style="margin:0 0 10px;">GST, TDS &amp; Escrow Governance Settings</h3>
        <form id="adm-tax-form" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(190px,1fr));gap:10px;">
          <div><label class="ew-app-meta">GST Rate (%) on Service Fee</label><input name="gstRatePercent" type="number" step="0.01" class="ew-input" value="${esc(tax.gstRatePercent ?? 18)}"></div>
          <div><label class="ew-app-meta">TDS Enabled</label><select name="tdsEnabled" class="ew-select"><option value="true" ${tax.tdsEnabled ? 'selected' : ''}>Enabled</option><option value="false" ${!tax.tdsEnabled ? 'selected' : ''}>Disabled</option></select></div>
          <div><label class="ew-app-meta">TDS Rate (%) (With PAN)</label><input name="tdsRatePercent" type="number" step="0.01" class="ew-input" value="${esc(tax.tdsRatePercent ?? 10)}"></div>
          <div><label class="ew-app-meta">TDS Rate (%) (No PAN)</label><input name="tdsNoPanRatePercent" type="number" step="0.01" class="ew-input" value="${esc(tax.tdsNoPanRatePercent ?? 20)}"></div>
          <div><label class="ew-app-meta">TDS Threshold (INR, 0=Always)</label><input name="tdsThresholdInr" type="number" step="1" class="ew-input" value="${esc(tax.tdsThresholdInr ?? 30000)}"></div>
          <div><label class="ew-app-meta">Actor Payout Window (Days)</label><input name="actorPayoutDays" type="number" min="1" class="ew-input" value="${esc(tax.actorPayoutDays ?? 5)}"></div>
          <div><label class="ew-app-meta">Auto-Confirm on Razorpay Capture</label><select name="autoConfirmReceiptOnCapture" class="ew-select"><option value="false" ${!tax.autoConfirmReceiptOnCapture ? 'selected' : ''}>Manual CC Confirm</option><option value="true" ${tax.autoConfirmReceiptOnCapture ? 'selected' : ''}>Auto-Confirm</option></select></div>
          <div><label class="ew-app-meta">Platform GSTIN</label><input name="platformGstin" class="ew-input" value="${esc(tax.platformGstin || '')}"></div>
          <div><label class="ew-app-meta">Platform PAN</label><input name="platformPan" class="ew-input" value="${esc(tax.platformPan || '')}"></div>
          <div><label class="ew-app-meta">Platform State</label><input name="platformState" class="ew-input" value="${esc(tax.platformState || 'Karnataka')}"></div>
          <div><label class="ew-app-meta">Contact Release Fee Type</label><select name="contactReleaseFeeType" class="ew-select"><option value="FIXED" ${tax.contactReleaseFeeType !== 'PERCENTAGE' ? 'selected' : ''}>Fixed per Candidate (INR)</option><option value="PERCENTAGE" ${tax.contactReleaseFeeType === 'PERCENTAGE' ? 'selected' : ''}>Percentage (%)</option></select></div>
          <div><label class="ew-app-meta">Contact Release Fee Value</label><input name="contactReleaseFeeValue" type="number" step="0.01" class="ew-input" value="${esc(tax.contactReleaseFeeValue ?? 1500)}"></div>
          <div><label class="ew-app-meta">Replacement Window (Days)</label><input name="replacementWindowDays" type="number" min="1" class="ew-input" value="${esc(tax.replacementWindowDays ?? 7)}"></div>
          <div><label class="ew-app-meta">Declined Policy</label><select name="refundOrReplacementPolicy" class="ew-select"><option value="REPLACEMENT_OR_REFUND" ${tax.refundOrReplacementPolicy === 'REPLACEMENT_OR_REFUND' ? 'selected' : ''}>Replacement or Refund</option><option value="REPLACEMENT_ONLY" ${tax.refundOrReplacementPolicy === 'REPLACEMENT_ONLY' ? 'selected' : ''}>Replacement Only</option><option value="REFUND_ONLY" ${tax.refundOrReplacementPolicy === 'REFUND_ONLY' ? 'selected' : ''}>Refund Only</option></select></div>
          <div><label class="ew-app-meta">Default Offer Expiry (Days)</label><input name="defaultOfferExpiryDays" type="number" min="1" class="ew-input" value="${esc(tax.defaultOfferExpiryDays ?? 5)}"></div>
          <div><label class="ew-app-meta">Offer Expiry Reminder (Hours)</label><input name="offerExpiryReminderHours" type="number" min="1" class="ew-input" value="${esc(tax.offerExpiryReminderHours ?? 24)}"></div>
          <div><label class="ew-app-meta">Balance Reminder (Days)</label><input name="balanceReminderDays" type="number" min="1" class="ew-input" value="${esc(tax.balanceReminderDays ?? 2)}"></div>
          <div style="grid-column:1/-1;display:flex;justify-content:flex-end;"><button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">Save Tax &amp; SLA Settings</button></div>
        </form>
      </div>

      <div class="ew-panel">
        <div style="padding:8px 12px;border-radius:8px;background:#fef3c7;color:#92400e;font-size:0.82rem;margin-bottom:10px;">
          ⚠ <strong>Sample terms. Please have these reviewed by a lawyer before use.</strong>
        </div>
        <h3 style="margin:0 0 10px;">Active Agreement Template (v${esc(tpl.version || 1)})</h3>
        <form id="adm-tpl-form" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(190px,1fr));gap:10px;">
          <input type="hidden" name="id" value="${esc(tpl.id || '')}">
          <div><label class="ew-app-meta">Template Name</label><input name="templateName" class="ew-input" required value="${esc(tpl.templateName || 'Standard Agreement')}"></div>
          <div><label class="ew-app-meta">Service Fee Type</label><select name="feeType" class="ew-select"><option value="PERCENTAGE" ${tpl.feeType === 'PERCENTAGE' ? 'selected' : ''}>Percentage (%)</option><option value="FIXED" ${tpl.feeType === 'FIXED' ? 'selected' : ''}>Fixed Amount (INR)</option></select></div>
          <div><label class="ew-app-meta">Fee Value</label><input name="feeValue" type="number" step="0.01" class="ew-input" value="${esc(tpl.feeValue ?? 10)}"></div>
          <div><label class="ew-app-meta">PH Payment Due Days</label><input name="paymentDueDays" type="number" min="1" class="ew-input" value="${esc(tpl.paymentDueDays ?? 7)}"></div>
          <div><label class="ew-app-meta">Before Booking Advance Refund %</label><input name="beforeBookingAdvanceRefundPercent" type="number" step="0.01" class="ew-input" value="${esc(tpl.beforeBookingAdvanceRefundPercent ?? 100)}"></div>
          <div><label class="ew-app-meta">Before Booking Fee Refund %</label><input name="beforeBookingServiceFeeRefundPercent" type="number" step="0.01" class="ew-input" value="${esc(tpl.beforeBookingServiceFeeRefundPercent ?? 100)}"></div>
          <div><label class="ew-app-meta">After Accept Advance Refund %</label><input name="afterAcceptActorAdvanceRefundPercent" type="number" step="0.01" class="ew-input" value="${esc(tpl.afterAcceptActorAdvanceRefundPercent ?? 0)}"></div>
          <div><label class="ew-app-meta">After Accept Balance Refund %</label><input name="afterAcceptBalanceRefundPercent" type="number" step="0.01" class="ew-input" value="${esc(tpl.afterAcceptBalanceRefundPercent ?? 100)}"></div>
          <div style="grid-column:1/-1;display:flex;justify-content:flex-end;"><button type="submit" class="ew-btn ew-btn-primary ew-btn-sm">Save Agreement Template (New Version)</button></div>
        </form>
      </div>`;

    document.getElementById('adm-tax-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      await api('/api/admin/face-request-finance/tax-settings', {
        method: 'PUT', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(Object.fromEntries(new FormData(ev.target).entries()))
      });
      toast('Tax & SLA settings updated.');
      await render();
    });

    document.getElementById('adm-tpl-form')?.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      const body = Object.fromEntries(new FormData(ev.target).entries());
      const id = body.id;
      const url = id ? `/api/admin/face-request-finance/agreement-templates/${id}` : '/api/admin/face-request-finance/agreement-templates';
      await api(url, { method: id ? 'PUT' : 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) });
      toast('Agreement template saved.');
      await render();
    });
  }

  function renderDisputes(el, disputes) {
    el.innerHTML = `
      <div class="ew-panel">
        <h3 style="margin:0 0 10px;">Face Request Payment Disputes (${disputes.length})</h3>
        ${disputes.map(d => `
          <div style="padding:12px;border:1px solid #cbd5e1;border-radius:10px;margin-bottom:8px;">
            <div style="display:flex;justify-content:space-between;align-items:center;">
              <strong>${esc(d.disputeCode)} — ${esc(d.subject)}</strong>
              <span class="ew-badge neutral">${esc(d.status)}</span>
            </div>
            <div class="ew-app-meta">${esc(d.raisedByName)} (${esc(d.raisedByRole)}) · Type: ${esc(d.disputeType)}</div>
            <p style="margin:6px 0;">${esc(d.description)}</p>
            <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
              <button type="button" class="ew-btn ew-btn-outline ew-btn-sm" onclick="window.ADM_FR_FIN.inspectThread(${d.faceRequestId}, ${d.id})">💬 Inspect Request Messages</button>
              ${d.status !== 'RESOLVED' ? `<button type="button" class="ew-btn ew-btn-primary ew-btn-sm" onclick="window.ADM_FR_FIN.resolveDispute(${d.id})">Resolve Dispute</button>` : `<small style="color:#047857;">Resolved: ${esc(d.resolutionNote)}</small>`}
            </div>
            <div id="adm-dispute-thread-${d.id}" style="margin-top:8px;"></div>
          </div>
        `).join('') || '<p class="ew-app-meta">No disputes raised.</p>'}
      </div>`;
  }

  function renderTxAndInvoices(el, prs, invs) {
    el.innerHTML = `
      <div class="ew-panel" style="margin-bottom:14px;">
        <h3 style="margin:0 0 10px;">All Payment Requests (${prs.length})</h3>
        <div class="ew-table-wrap"><table class="ew-table">
          <thead><tr><th>Code</th><th>Project</th><th>PH → CC</th><th>Total</th><th>Status</th><th>Channel / Ref</th></tr></thead>
          <tbody>
            ${prs.map(p => `<tr><td><strong>${esc(p.paymentRequestCode)}</strong></td><td>${esc(p.projectName)}</td><td>${esc(p.productionHouseName)} → ${esc(p.castingCompanyName)}</td><td><strong>${inr(p.totalPayableAmount)}</strong></td><td>${esc(p.status)}</td><td>${esc(p.paymentChannel || '')} ${esc(p.latestRazorpayPaymentId || p.offlineReferenceNo || '')}</td></tr>`).join('') || '<tr><td colspan="6">None yet.</td></tr>'}
          </tbody>
        </table></div>
      </div>
      <div class="ew-panel">
        <h3 style="margin:0 0 10px;">All Tax Invoices (${invs.length})</h3>
        <div class="ew-table-wrap"><table class="ew-table">
          <thead><tr><th>Invoice #</th><th>Production House</th><th>Advances</th><th>Fee</th><th>GST</th><th>Total</th><th>PDF</th></tr></thead>
          <tbody>
            ${invs.map(i => `<tr><td><strong>${esc(i.invoiceNumber)}</strong></td><td>${esc(i.productionHouseName)}</td><td>${inr(i.actorAdvancesPassThrough)}</td><td>${inr(i.serviceFeeAmount)}</td><td>${inr(i.gstAmount)}</td><td><strong>${inr(i.totalAmount)}</strong></td><td><a class="ew-btn ew-btn-outline ew-btn-xs" style="text-decoration:none;" href="/api/admin/face-request-finance/invoices/${i.id}/pdf">⬇ PDF</a></td></tr>`).join('') || '<tr><td colspan="7">No invoices issued yet.</td></tr>'}
          </tbody>
        </table></div>
      </div>`;
  }

  function renderLogs(el, failed, wh, logs) {
    el.innerHTML = `
      <div class="ew-panel" style="margin-bottom:14px;">
        <h3 style="margin:0 0 10px;">Failed Gateway Payments (${failed.length}) &amp; Webhook Logs (${wh.length})</h3>
        <div class="ew-table-wrap"><table class="ew-table">
          <thead><tr><th>Received At</th><th>Event Key</th><th>Event</th><th>Order / Payment</th><th>Verified</th><th>Status</th></tr></thead>
          <tbody>
            ${wh.map(w => `<tr><td><small>${esc(String(w.receivedAt).replace('T', ' ').slice(0, 16))}</small></td><td><code>${esc(w.eventKey)}</code></td><td>${esc(w.eventName)}</td><td><small>${esc(w.razorpayOrderId)} / ${esc(w.razorpayPaymentId)}</small></td><td>${w.verifiedSignature ? '✓' : '✕'}</td><td>${esc(w.processingStatus)}</td></tr>`).join('') || '<tr><td colspan="6">No webhooks recorded yet.</td></tr>'}
          </tbody>
        </table></div>
      </div>
      <div class="ew-panel">
        <h3 style="margin:0 0 10px;">Immutable Financial Activity Log (${logs.length})</h3>
        <div style="max-height:260px;overflow-y:auto;">
          ${logs.map(l => `<div style="padding:6px 8px;border-bottom:1px solid #e2e8f0;font-size:0.8rem;"><strong>${esc(l.actionType)}</strong> (${esc(l.actorRole)} · ${esc(l.actorName)}) · ${esc(l.summary)} <small style="color:#64748b;">${esc(String(l.createdAt).replace('T', ' ').slice(0, 16))}</small></div>`).join('') || '<p>No logs yet.</p>'}
        </div>
      </div>`;
  }

  async function renderMonthly(el) {
    const now = new Date();
    const y = now.getFullYear();
    const m = now.getMonth() + 1;
    const rep = await api(`/api/admin/face-request-finance/monthly-summary?year=${y}&month=${m}`);
    el.innerHTML = `
      <div class="ew-panel">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:12px;">
          <h3 style="margin:0;">Monthly GST, TDS &amp; Payout Accountant Report (${y}-${String(m).padStart(2, '0')})</h3>
          <div style="display:flex;gap:8px;">
            <a class="ew-btn ew-btn-outline ew-btn-sm" style="text-decoration:none;" href="/api/admin/face-request-finance/monthly-summary?year=${y}&month=${m}&format=csv">⬇ Export CSV</a>
            <a class="ew-btn ew-btn-primary ew-btn-sm" style="text-decoration:none;" href="/api/admin/face-request-finance/monthly-summary?year=${y}&month=${m}&format=pdf">⬇ Export PDF</a>
          </div>
        </div>
        <div style="padding:8px 12px;border-radius:8px;background:#fef3c7;color:#92400e;font-size:0.82rem;margin-bottom:12px;">
          ⚠ <strong>${esc(rep.taxNotice)}</strong>
        </div>
        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:10px;">
          <div style="padding:12px;border:1px solid #cbd5e1;border-radius:10px;"><small>Invoiced Gross</small><div style="font-size:1.25rem;font-weight:800;">${inr(rep.totalInvoicedInr)}</div></div>
          <div style="padding:12px;border:1px solid #cbd5e1;border-radius:10px;"><small>Total GST Collected</small><div style="font-size:1.25rem;font-weight:800;">${inr(rep.totalGstInr)}</div><small>CGST ${inr(rep.totalCgstInr)} · SGST ${inr(rep.totalSgstInr)} · IGST ${inr(rep.totalIgstInr)}</small></div>
          <div style="padding:12px;border:1px solid #cbd5e1;border-radius:10px;"><small>TDS Deducted</small><div style="font-size:1.25rem;font-weight:800;">${inr(rep.totalTdsDeductedInr)}</div><small>Gross Actor Pay ${inr(rep.totalActorGrossInr)}</small></div>
          <div style="padding:12px;border:1px solid #cbd5e1;border-radius:10px;"><small>Refunded</small><div style="font-size:1.25rem;font-weight:800;">${inr(rep.totalRefundedInr)}</div></div>
        </div>
      </div>`;
  }

  window.ADM_FR_FIN = {
    render,
    setTab: (t) => { st.tab = t; render(); },
    runOverdueCheck: async () => {
      const r = await api('/api/admin/face-request-finance/check-overdue', { method: 'POST' });
      toast('SLA check completed. Escalated: ' + (r.escalatedCount || 0));
      await render();
    },
    resolveDispute: async (id) => {
      const resolutionNote = prompt('Enter Admin resolution note:', 'Verified and resolved.');
      if (resolutionNote === null) return;
      await api(`/api/admin/face-request-finance/disputes/${id}/resolve`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status: 'RESOLVED', resolutionNote })
      });
      toast('Dispute resolved.');
      await render();
    },
    inspectThread: async (faceRequestId, disputeId) => {
      const box = document.getElementById(`adm-dispute-thread-${disputeId}`);
      if (!box) return;
      const msgs = await api(`/api/admin/face-request-finance/face-requests/${faceRequestId}/messages`);
      box.innerHTML = `<div style="padding:10px;border-radius:8px;background:#f8fafc;border:1px solid #cbd5e1;max-height:220px;overflow-y:auto;">
        <strong style="font-size:0.82rem;">Audit Thread (${msgs.length} messages)</strong>
        ${msgs.map(m => `<div style="font-size:0.78rem;padding:4px 0;border-bottom:1px solid #e2e8f0;"><strong>${esc(m.senderName)}</strong> (${esc(m.senderRole)})${m.systemMessage ? ' [SYSTEM]' : ''}: ${esc(m.body)} <small style="color:#64748b;">${esc(String(m.sentAt).replace('T', ' ').slice(0, 16))}</small></div>`).join('') || '<p style="font-size:0.78rem;">No messages recorded on this request.</p>'}
      </div>`;
    }
  };

  async function renderAnomalies(el) {
    const flags = await api('/api/admin/contact-release/anomalies').catch(() => []);
    el.innerHTML = `
      <div class="ew-panel">
        <h3 style="margin:0 0 10px;">Flagged Production House Patterns (${flags.length})</h3>
        <div class="ew-table-wrap"><table class="ew-table">
          <thead><tr><th>Production House</th><th>Selected</th><th>Unpaid Selected</th><th>Released w/o Offer</th><th>Flag Reason</th></tr></thead>
          <tbody>
            ${flags.length ? flags.map(f => `<tr><td><strong>${esc(f.productionHouseName)}</strong></td><td>${f.selectedCount}</td><td style="color:#b91c1c;">${f.unpaidSelectedCount}</td><td>${f.releasedWithoutOfferCount}</td><td>${esc(f.reason)}</td></tr>`).join('') : '<tr><td colspan="5">No unusual patterns detected.</td></tr>'}
          </tbody>
        </table></div>
      </div>`;
  }
})();
