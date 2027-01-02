(function () {
  'use strict';

  const st = { activeTab: 'agreement', financeData: null };

  function esc(v) { return window.EW ? EW.esc(v) : String(v ?? ''); }
  function toast(msg, isErr) { window.EW?.toast ? EW.toast(msg, isErr ? 'error' : 'success') : alert(msg); }
  function inr(v) { return '₹' + Number(v || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 }); }

  async function renderFinancePanel(reqId) {
    const host = document.getElementById('fr-cc-finance-box');
    if (!host) return;
    host.innerHTML = '<div class="card" style="padding:16px;">Loading Agreement, Payment Requests &amp; Ledger...</div>';
    try {
      const data = await EW.api(`/api/dashboard/face-requests/${reqId}/finance`);
      st.financeData = data;
      const agr = data.agreement || {};
      const pr = data.activePaymentRequest;
      const aps = data.actorPayments || [];
      const overdueCount = aps.filter(a => a.overdue).length;

      host.innerHTML = `
        <div class="card" style="padding:20px;margin-bottom:16px;">
          <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:12px;">
            <div>
              <h4 style="margin:0;">4. Agreement, Payment Request &amp; Ledger</h4>
              <small style="color:var(--text-muted);">Finding Fee + GST Only · Actor payments are handled directly by the Production Company</small>
            </div>
            <div style="display:flex;gap:6px;flex-wrap:wrap;">
              <button type="button" class="btn ${st.activeTab === 'agreement' ? 'btn-primary' : 'btn-outline-dark'} btn-sm" onclick="window.EW_FACE_FINANCE.switchTab(${reqId}, 'agreement')">Agreement (${esc(agr.status)})</button>
              <button type="button" class="btn ${st.activeTab === 'payments' ? 'btn-primary' : 'btn-outline-dark'} btn-sm" onclick="window.EW_FACE_FINANCE.switchTab(${reqId}, 'payments')">Payment Request ${pr ? '(' + esc(pr.status) + ')' : ''}</button>
              <button type="button" class="btn ${st.activeTab === 'ledger' ? 'btn-primary' : 'btn-outline-dark'} btn-sm" onclick="window.EW_FACE_FINANCE.switchTab(${reqId}, 'ledger')">Ledger &amp; Refunds</button>
            </div>
          </div>
          <div id="fr-cc-fin-inner"></div>
        </div>`;

      const inner = document.getElementById('fr-cc-fin-inner');
      if (st.activeTab === 'agreement') renderAgreement(inner, data);
      else if (st.activeTab === 'payments') renderPayments(inner, data);
      else renderLedgerAndCancel(inner, data);
    } catch (err) {
      host.innerHTML = `<div class="card" style="padding:16px;color:#f87171;">${esc(err.message)}</div>`;
    }
  }

  function renderAgreement(el, data) {
    const a = data.agreement || {};
    el.innerHTML = `
      <div style="padding:8px 12px;border-radius:10px;background:rgba(245,158,11,0.14);border:1px solid rgba(245,158,11,0.35);font-size:0.8rem;margin-bottom:10px;">
        ⚠ <strong>${esc(a.disclaimer || 'Sample terms. Please have these reviewed by a lawyer before use.')}</strong>
      </div>
      <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:10px;font-size:0.84rem;margin-bottom:10px;align-items:start;">
        <div style="padding:12px;border:1px solid var(--border-light);border-radius:10px;line-height:1.7;">
          <div><strong>Agreement:</strong> ${esc(a.agreementCode)} (v${a.templateVersion})</div>
          <div><strong>Fee:</strong> ${a.feeType === 'FIXED' ? inr(a.feeValue) : esc(a.feeValue) + '%'} + ${esc(a.gstRatePercent)}% GST (Finding Fee Only)</div>
          <div><strong>Actor Fee:</strong> Paid directly by Production House (zero fee to actors)</div>
        </div>
        <div style="padding:12px;border:1px solid var(--border-light);border-radius:10px;line-height:1.7;">
          <div><strong>Production House:</strong> ${a.phAccepted ? '✅ Accepted (' + esc(a.phAcceptedByName) + ')' : '⏳ Pending'}</div>
          <div><strong>Casting Company:</strong> ${a.ccAccepted ? '✅ Accepted (' + esc(a.ccAcceptedByName) + ')' : '⏳ Pending'}</div>
        </div>
      </div>
      <div style="padding:10px 12px;border:1px solid var(--border-light);border-radius:10px;font-size:0.81rem;margin-bottom:10px;line-height:1.55;">
        <strong>Actor Accountability &amp; Refund Clause:</strong> If an actor declines the Offer Letter or does not respond to the Production House's messages, the Casting Company is responsible for coordinating or replacing the candidate. In the worst case, the Casting Company must return the finding fee when the Production House submits a <strong>Request to Repay</strong>.
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
        <button type="button" class="btn btn-primary btn-sm" onclick="window.EW_FACE_FINANCE.acceptAgreement(${data.faceRequestId})">${a.ccAccepted ? '↻ Re-accept Agreement' : '✓ Accept Agreement'}</button>
        ${a.status === 'BOTH_ACCEPTED' ? '<span class="badge badge-approved">✓ Accepted by Both Parties</span>' : ''}
        <a class="btn btn-outline-dark btn-sm" style="text-decoration:none;" href="/api/dashboard/face-requests/${data.faceRequestId}/agreement/pdf">⬇ Agreement PDF</a>
      </div>`;
  }

  function renderPayments(el, data) {
    const a = data.agreement || {};
    const pr = data.activePaymentRequest;
    const inv = (data.invoices || [])[0];
    const canSend = a.status === 'BOTH_ACCEPTED' && (!pr || ['CANCELLED', 'REFUNDED'].includes(String(pr.status).toUpperCase()));
    el.innerHTML = `
      ${!pr ? `
        <div style="padding:12px;border:1px solid var(--border-light);border-radius:10px;">
          <p style="margin:0 0 8px;font-size:0.84rem;">
            ${a.status !== 'BOTH_ACCEPTED'
              ? '⏳ Both parties must accept the Agreement first.'
              : '✅ Both parties accepted the Agreement. Ready to calculate finding fee &amp; send Payment Request.'}
          </p>
          <button type="button" class="btn btn-primary btn-sm" ${canSend ? '' : 'disabled'} onclick="window.EW_FACE_FINANCE.sendPaymentRequest(${data.faceRequestId})">Calculate &amp; Send Payment Request</button>
        </div>
      ` : `
        <div style="padding:14px;border:1px solid var(--border-light);border-radius:10px;font-size:0.85rem;line-height:1.7;">
          <div style="display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;">
            <strong>${esc(pr.paymentRequestCode)}</strong>
            <span class="badge ${EW.badgeClass(pr.status)}">${esc(pr.status)}</span>
          </div>
          <div style="color:#93c5fd;font-size:0.8rem;margin-bottom:4px;">ℹ Actor Payments: <strong>Handled directly by Production Company</strong> (not charged through Casting Company)</div>
          <div>Casting Service / Finding Fee: <strong>${inr(pr.serviceFeeAmount)}</strong> · GST (${esc(pr.gstRatePercent)}% ${esc(pr.gstSupplyType)}): <strong>${inr(pr.gstAmount)}</strong></div>
          <div style="font-size:1.05rem;color:#34d399;">Total Payable to Casting Company: <strong>${inr(pr.totalPayableAmount)}</strong> (Due ${esc(pr.dueDate || '—')})</div>
          ${pr.latestRazorpayPaymentId ? `<div>Razorpay Payment ID: <code>${esc(pr.latestRazorpayPaymentId)}</code> (${esc(pr.latestPaymentMethod)})</div>` : ''}
          ${pr.offlineReferenceNo ? `<div>Offline ${esc(pr.offlineMethod)} Ref: <code>${esc(pr.offlineReferenceNo)}</code></div>` : ''}
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:10px;">
            ${(!pr.fundsConfirmed && (pr.status === 'PAID' || pr.status === 'OFFLINE_PENDING_APPROVAL'))
              ? `<button type="button" class="btn btn-primary btn-sm" onclick="window.EW_FACE_FINANCE.confirmReceipt(${data.faceRequestId}, ${pr.id})">✓ Confirm Funds Received</button>` : ''}
            ${pr.offlineReceiptFile ? `<a class="btn btn-outline-dark btn-sm" style="text-decoration:none;" target="_blank" href="/api/dashboard/face-requests/secure-receipts/${encodeURIComponent(pr.offlineReceiptFile)}">📎 View Receipt</a>` : ''}
            ${inv ? `<a class="btn btn-outline-dark btn-sm" style="text-decoration:none;" href="/api/dashboard/face-requests/invoices/${inv.id}/pdf">⬇ Invoice ${esc(inv.invoiceNumber)}</a>` : ''}
          </div>
        </div>`}`;
  }

  function renderActors(el, data) {
    const pr = data.activePaymentRequest;
    const aps = data.actorPayments || [];
    const auto = data.payoutAutomationStatus || {};
    el.innerHTML = `
      <div style="padding:10px 12px;border-radius:10px;background:rgba(59,130,246,0.12);border:1px solid rgba(96,165,250,0.35);font-size:0.8rem;margin-bottom:10px;">
        ℹ ${esc(auto.note || 'Manual actor payout recording enabled.')}
      </div>
      ${!pr || !pr.fundsConfirmed ? '<p style="color:#fbbf24;font-size:0.84rem;">🔒 Actor advance payouts unlock ONLY after Production House payment receipt is confirmed.</p>' : ''}
      ${aps.length ? aps.map(a => {
        const canPay = pr && pr.fundsConfirmed && ['PENDING', 'OVERDUE'].includes(String(a.status).toUpperCase());
        return `
        <div style="padding:12px;border:1px solid ${a.overdue ? '#ef4444' : 'var(--border-light)'};border-radius:10px;margin-bottom:10px;font-size:0.84rem;">
          <div style="display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;align-items:center;">
            <div>
              <strong>${esc(a.actorName)}</strong> (${esc(a.characterName)}) · Booking: <strong>${esc(a.bookingStatus)}</strong>
              <span class="badge ${EW.badgeClass(a.status)}">${esc(a.status)}</span>
              ${a.dueAt && ['PENDING', 'OVERDUE'].includes(String(a.status).toUpperCase())
                ? `<span style="margin-left:6px;font-size:0.78rem;font-weight:700;color:${a.hoursRemaining < 0 ? '#f87171' : '#fcd34d'};">${a.hoursRemaining < 0 ? 'OVERDUE by ' + Math.abs(a.hoursRemaining) + 'h' : a.hoursRemaining + 'h left to pay'}</span>` : ''}
            </div>
            <div>Gross: <strong>${inr(a.grossAmount)}</strong> · TDS: <strong>${inr(a.tdsAmount)}</strong> · Net: <strong>${inr(a.netPayableAmount)}</strong></div>
          </div>
          ${a.referenceId ? `<div style="font-size:0.78rem;color:var(--text-muted);margin-top:4px;">Paid via ${esc(a.paymentMethod)} · Ref: ${esc(a.referenceId)} · Actor Confirmation: <strong>${esc(a.actorConfirmationStatus)}</strong></div>` : ''}
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:8px;">
            ${canPay ? `<button type="button" class="btn btn-primary btn-sm" onclick="window.EW_FACE_FINANCE.openPayActor(${data.faceRequestId}, ${a.id}, ${a.grossAmount}, ${a.tdsAmount})">💸 Record Actor Payout</button>` : ''}
            ${a.adviceId ? `<a class="btn btn-outline-dark btn-sm" style="text-decoration:none;" href="/api/dashboard/face-requests/payment-advices/${a.adviceId}/pdf">⬇ Payment Advice PDF</a>` : ''}
            ${a.receiptFile ? `<a class="btn btn-outline-dark btn-sm" style="text-decoration:none;" target="_blank" href="/api/dashboard/face-requests/secure-receipts/${encodeURIComponent(a.receiptFile)}">📎 Receipt</a>` : ''}
            ${!['REPLACED', 'REFUNDED', 'CANCELLED'].includes(String(a.status).toUpperCase()) ? `<button type="button" class="btn btn-outline-dark btn-sm" style="color:#f87171;" onclick="window.EW_FACE_FINANCE.handleDropout(${data.faceRequestId}, ${a.id})">Actor Dropout</button>` : ''}
          </div>
        </div>`;
      }).join('') : '<p style="font-size:0.84rem;color:var(--text-muted);">Actor advance schedule is generated when Payment Receipt is confirmed.</p>'}`;
  }

  function renderLedgerAndCancel(el, data) {
    const lsum = (data.ledger && data.ledger.summary) || {};
    const entries = (data.ledger && data.ledger.entries) || [];
    const prev = data.cancellationPreview || {};
    const disputes = data.disputes || [];
    el.innerHTML = `
      <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:10px;">
        <div>
          <strong>Escrow Balance Held: <span style="color:#fbbf24;">${inr(lsum.balanceHeldByCastingCompany)}</span></strong>
          <small style="display:block;color:var(--text-muted);">Received ${inr(lsum.receivedFromProductionHouse)} · Fee ${inr(lsum.serviceFeeCollected)} · GST ${inr(lsum.gstCollected)} · Paid Actors ${inr(lsum.totalPaidToActorsGross)} (TDS ${inr(lsum.totalTdsDeducted)}) · Refunded ${inr(lsum.totalRefunded)}</small>
        </div>
        <div style="display:flex;gap:6px;flex-wrap:wrap;">
          <a class="btn btn-outline-dark btn-sm" style="text-decoration:none;" href="/api/dashboard/face-requests/${data.faceRequestId}/ledger/export?format=csv">⬇ CSV</a>
          <a class="btn btn-outline-dark btn-sm" style="text-decoration:none;" href="/api/dashboard/face-requests/${data.faceRequestId}/ledger/export?format=pdf">⬇ PDF</a>
          <button type="button" class="btn btn-outline-dark btn-sm" onclick="window.EW_FACE_FINANCE.addAdjustment(${data.faceRequestId})">+ Adjustment</button>
          ${data.status !== 'CANCELLED' ? `<button type="button" class="btn btn-outline-dark btn-sm" style="color:#f87171;" onclick="window.EW_FACE_FINANCE.cancelRequest(${data.faceRequestId}, ${Number(prev.suggestedTotalRefund || 0)})">Cancel &amp; Refund</button>` : ''}
        </div>
      </div>
      <div style="max-height:180px;overflow-y:auto;border:1px solid var(--border-light);border-radius:10px;padding:8px;font-size:0.78rem;margin-bottom:10px;">
        ${entries.map(e => `<div style="padding:4px 0;border-bottom:1px solid rgba(148,163,184,0.12);"><strong>${esc(e.entryType)}</strong> (${esc(e.direction)}) · Gross ${inr(e.grossAmount)} · TDS ${inr(e.tdsAmount)} · Net ${inr(e.netAmount)} · ${esc(e.reason)}</div>`).join('') || 'No ledger entries yet.'}
      </div>
      <div>
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px;">
          <strong>Disputes (${disputes.length})</strong>
          <button type="button" class="btn btn-outline-dark btn-sm" onclick="window.EW_FACE_FINANCE.raiseDispute(${data.faceRequestId})">+ Raise Dispute</button>
        </div>
        ${disputes.map(d => `<div style="padding:6px 8px;border:1px solid var(--border-light);border-radius:8px;margin-bottom:4px;font-size:0.78rem;"><strong>${esc(d.disputeCode)}</strong> (${esc(d.status)}): ${esc(d.subject)}</div>`).join('') || ''}
      </div>`;
  }

  window.EW_FACE_FINANCE = {
    renderFinancePanel,
    switchTab: (reqId, tab) => { st.activeTab = tab; renderFinancePanel(reqId); },
    acceptAgreement: async (reqId) => {
      await EW.api(`/api/dashboard/face-requests/${reqId}/agreement/accept`, { method: 'POST' });
      toast('Agreement accepted by Casting Company!');
      await window.EW_FACE_REQUESTS?.render?.();
    },
    sendPaymentRequest: async (reqId) => {
      const input = prompt('How much finding / service fee (INR, before GST) are you requesting?\n(Leave blank to auto-calculate from the Agreement)', '');
      if (input === null) return;
      const trimmed = input.trim();
      const payload = {};
      if (trimmed !== '') {
        const amt = Number(trimmed);
        if (!Number.isFinite(amt) || amt <= 0) {
          toast('Please enter a valid positive amount in INR.', true);
          return;
        }
        payload.serviceFeeAmount = amt;
      }
      await EW.api(`/api/dashboard/face-requests/${reqId}/payment-request`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload)
      });
      toast('Payment Request calculated & sent to Production House!');
      await window.EW_FACE_REQUESTS?.render?.();
    },
    confirmReceipt: async (reqId, prId) => {
      await EW.api(`/api/dashboard/face-requests/payment-requests/${prId}/confirm-receipt`, { method: 'POST' });
      toast('Receipt confirmed & Actor Advance schedule opened!');
      await window.EW_FACE_REQUESTS?.render?.();
    },
    openPayActor: async (reqId, apId, defaultGross, defaultTds) => {
      const method = prompt('Payment method (NEFT, IMPS, RTGS, UPI, CHEQUE):', 'NEFT');
      if (!method) return;
      const refId = prompt('Transaction / UTR Reference ID *:', 'UTR' + Date.now().toString().slice(-8));
      if (!refId) return;
      const gross = prompt('Gross Advance Amount (INR):', String(defaultGross || '0'));
      if (gross === null) return;
      const tds = prompt('TDS Deducted (INR, leave calculated or edit):', String(defaultTds || '0'));
      await EW.api(`/api/dashboard/face-requests/actor-payments/${apId}/pay`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ paymentMethod: method, referenceId: refId, grossAmount: gross, tdsAmount: tds })
      });
      toast('Actor advance payment recorded & Payment Advice PDF generated!');
      await renderFinancePanel(reqId);
    },
    handleDropout: async (reqId, apId) => {
      const mode = prompt('Actor Dropout: type REFUND to refund actor advance to Production House, or REPLACE to assign replacement artistId:', 'REFUND');
      if (!mode) return;
      const reason = prompt('Reason for actor dropout:', 'Actor schedule conflict / dropout');
      if (!reason) return;
      let replacementArtistId = null;
      if (mode.trim().toUpperCase() === 'REPLACE') {
        replacementArtistId = prompt('Enter replacement Artist Profile ID:', '');
        if (!replacementArtistId) return;
      }
      await EW.api(`/api/dashboard/face-requests/actor-payments/${apId}/dropout`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ action: mode.trim().toUpperCase(), reason, replacementArtistId })
      });
      toast('Actor dropout processed & recorded in ledger.');
      await renderFinancePanel(reqId);
    },
    addAdjustment: async (reqId) => {
      const direction = prompt('Adjustment direction (CREDIT or DEBIT):', 'CREDIT');
      if (!direction) return;
      const amount = prompt('Adjustment amount (INR):', '500');
      if (!amount) return;
      const reason = prompt('Required audit reason:', 'Bank fee / TDS correction');
      if (!reason) return;
      await EW.api(`/api/dashboard/face-requests/${reqId}/ledger/adjustment`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ direction, amount, reason })
      });
      toast('Immutable ledger adjustment added.');
      await renderFinancePanel(reqId);
    },
    cancelRequest: async (reqId, suggestedAmt) => {
      const reason = prompt('Cancellation reason (required):', 'Production schedule cancelled');
      if (!reason) return;
      await EW.api(`/api/dashboard/face-requests/${reqId}/cancel`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ reason, refundAmount: suggestedAmt > 0 ? suggestedAmt : null })
      });
      toast('Face Request cancelled & refund processed.');
      await renderFinancePanel(reqId);
    },
    raiseDispute: async (reqId) => {
      const subject = prompt('Dispute subject:', 'Payment / Escrow Clarification');
      if (!subject) return;
      const description = prompt('Dispute description:', '');
      if (!description) return;
      await EW.api(`/api/dashboard/face-requests/${reqId}/disputes`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ disputeType: 'PAYMENT_DISPUTE', subject, description })
      });
      toast('Dispute raised.');
      await renderFinancePanel(reqId);
    },
    sendContactReleasePaymentRequest: async (reqId) => {
      const dueDays = Number(prompt('Payment due in how many days?', '5') || '5');
      try {
        const res = await EW.api(`/api/casting/contact-release/${reqId}/payment-request`, {
          method: 'POST', headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ dueDays })
        });
        toast(`Contact Release Payment Request ${res.paymentRequestCode} sent for INR ${res.totalPayableAmount}`);
        await renderFinancePanel(reqId);
      } catch (err) { toast(err.message || 'Unable to send Contact Release Payment Request.'); }
    },
    listSelectedByProduction: (reqId) => EW.api(`/api/casting/contact-release/selected${reqId ? '?faceRequestId=' + reqId : ''}`),
    listFollowUpStatuses: (reqId) => EW.api(`/api/casting/contact-release/follow-up-statuses${reqId ? '?faceRequestId=' + reqId : ''}`)
  };
})();
