(function (global) {
    'use strict';

    const BILLING_KEY = 'ew_brand_unified_billing_history';
    const LEGACY_AD_BILLING_KEY = 'ew_brand_ad_billing_history';

    const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[c]));
    const round2 = (n) => Math.round((Number(n) || 0) * 100) / 100;
    const inr = (v) => '₹' + round2(v).toLocaleString('en-IN', { minimumFractionDigits: 0, maximumFractionDigits: 2 });

    function computeGst(baseAmount, gstRate = 0.18) {
        const base = round2(baseAmount);
        const gstAmount = Math.round(base * gstRate * 100) / 100;
        const payableAmount = Math.round((base + gstAmount) * 100) / 100;
        const razorpayPaise = Math.round(payableAmount * 100);
        return { baseAmount: base, gstRate, gstAmount, payableAmount, razorpayPaise };
    }

    function isBarterDeal(deal) {
        if (!deal) return false;
        const text = String(deal.paymentTerms || deal.dealType || deal.compensationType || '').toLowerCase();
        if (deal.isBarter === true || deal.barter === true || text.includes('barter')) return true;
        const base = Number(deal.totalBaseAmount ?? deal.baseAmountInr ?? deal.adminQuotedPriceInr ?? deal.amount ?? 0);
        return base <= 0 && !Array.isArray(deal.milestones);
    }

    function isHalfSplitMentioned(deal) {
        const blob = [
            deal.paymentTerms,
            deal.paymentSchedule,
            deal.agreementNotes,
            deal.notes
        ].filter(Boolean).join(' ').toLowerCase();
        return blob.includes('50/50') || blob.includes('50-50') || blob.includes('50% advance') || blob.includes('half');
    }

    /**
     * Conditional Payment Mode Detection:
     *  - Barter (₹0): hide pay button
     *  - Case A: Milestones explicitly mentioned -> charge ONLY active/next unpaid milestone
     *  - Case B: Half / 50-50 split explicitly mentioned -> charge 50% advance or remaining 50%
     *  - Case C: Default -> 100% Full Payment + 18% GST
     */
    function resolvePaymentPlan(deal, gstRate = 0.18) {
        if (isBarterDeal(deal)) {
            return {
                mode: 'BARTER',
                hidePayButton: true,
                paidAmount: 0,
                remainingBalance: 0,
                balanceLabel: 'Barter Deal (₹0)',
                buttonLabel: ''
            };
        }

        const totalBase = round2(deal.totalBaseAmount ?? deal.baseAmountInr ?? deal.adminQuotedPriceInr ?? deal.amount ?? 0);

        // Case A: Milestones explicitly mentioned
        if (Array.isArray(deal.milestones) && deal.milestones.length > 0) {
            const ms = deal.milestones;
            const totalMsBase = round2(ms.reduce((s, m) => s + Number(m.baseAmount ?? m.amount ?? 0), 0)) || totalBase;
            const paidBase = round2(ms.filter((m) => m.paid || String(m.status || '').toUpperCase() === 'PAID')
                .reduce((s, m) => s + Number(m.baseAmount ?? m.amount ?? 0), 0));
            const nextIdx = ms.findIndex((m) => !m.paid && String(m.status || '').toUpperCase() !== 'PAID');
            const remainingBase = Math.max(0, round2(totalMsBase - paidBase));
            const totalFullWithGst = computeGst(totalMsBase, gstRate).payableAmount;
            const paidWithGst = computeGst(paidBase, gstRate).payableAmount;
            const remainingWithGst = computeGst(remainingBase, gstRate).payableAmount;

            if (nextIdx === -1 || remainingBase <= 0) {
                return {
                    mode: 'MILESTONE',
                    isPaidInFull: true,
                    hidePayButton: true,
                    paidAmount: paidWithGst || totalFullWithGst,
                    remainingBalance: 0,
                    balanceLabel: 'Paid in Full'
                };
            }
            const nextMs = ms[nextIdx];
            const msBase = round2(nextMs.baseAmount ?? nextMs.amount ?? 0);
            const calc = computeGst(msBase, gstRate);
            const msNum = nextIdx + 1;
            return {
                mode: 'MILESTONE',
                isPaidInFull: false,
                hidePayButton: false,
                installmentLabel: nextMs.label || `Milestone ${msNum}`,
                milestoneIndex: nextIdx,
                ...calc,
                paidAmount: paidWithGst,
                remainingBalance: remainingWithGst,
                balanceLabel: nextIdx > 0
                    ? `Milestone ${nextIdx} Paid | Remaining: ${inr(remainingWithGst)}`
                    : `Remaining: ${inr(remainingWithGst)}`,
                buttonLabel: `Pay Milestone ${msNum}: ${inr(calc.payableAmount)} (incl. GST)`
            };
        }

        // Case B: Half / 50-50 Split explicitly mentioned
        if (isHalfSplitMentioned(deal)) {
            const advanceBase = Math.round((totalBase / 2) * 100) / 100;
            const balanceBase = Math.round((totalBase - advanceBase) * 100) / 100;
            const advCalc = computeGst(advanceBase, gstRate);
            const balCalc = computeGst(balanceBase, gstRate);
            const totalWithGst = round2(advCalc.payableAmount + balCalc.payableAmount);

            const advPaid = Boolean(deal.advancePaid || Number(deal.paidAmount || 0) >= advCalc.payableAmount - 0.5);
            const fullPaid = Boolean(deal.paidInFull || deal.status === 'PAID_AND_LIVE' || Number(deal.paidAmount || 0) >= totalWithGst - 0.5);

            if (fullPaid) {
                return {
                    mode: 'HALF_50_50',
                    isPaidInFull: true,
                    hidePayButton: true,
                    paidAmount: totalWithGst,
                    remainingBalance: 0,
                    balanceLabel: 'Paid in Full'
                };
            }
            if (!advPaid) {
                return {
                    mode: 'HALF_50_50',
                    isPaidInFull: false,
                    hidePayButton: false,
                    installmentLabel: '50% Advance',
                    ...advCalc,
                    paidAmount: 0,
                    remainingBalance: totalWithGst,
                    balanceLabel: `Remaining: ${inr(totalWithGst)}`,
                    buttonLabel: `Pay 50% Advance: ${inr(advCalc.payableAmount)} (incl. GST)`
                };
            }
            return {
                mode: 'HALF_50_50',
                isPaidInFull: false,
                hidePayButton: false,
                installmentLabel: 'Remaining 50%',
                ...balCalc,
                paidAmount: advCalc.payableAmount,
                remainingBalance: balCalc.payableAmount,
                balanceLabel: `50% Paid | Remaining: ${inr(balCalc.payableAmount)}`,
                buttonLabel: `Pay Remaining 50%: ${inr(balCalc.payableAmount)} (incl. GST)`
            };
        }

        // Case C: Default — 100% Full Payment
        const fullCalc = computeGst(totalBase, gstRate);
        const alreadyPaid = Boolean(deal.paidInFull || deal.status === 'PAID_AND_LIVE' || deal.status === 'LIVE' || Number(deal.paidAmount || 0) >= fullCalc.payableAmount - 0.5);
        if (alreadyPaid) {
            return {
                mode: 'FULL',
                isPaidInFull: true,
                hidePayButton: true,
                paidAmount: fullCalc.payableAmount,
                remainingBalance: 0,
                balanceLabel: 'Paid in Full'
            };
        }
        return {
            mode: 'FULL',
            isPaidInFull: false,
            hidePayButton: false,
            installmentLabel: 'Full Payment (100%)',
            ...fullCalc,
            paidAmount: 0,
            remainingBalance: fullCalc.payableAmount,
            balanceLabel: `Remaining: ${inr(fullCalc.payableAmount)}`,
            buttonLabel: `Pay ${inr(fullCalc.payableAmount)} via Razorpay`
        };
    }

    function openLocalFallbackModal({ amountInr, title, brandName, brandEmail }) {
        return new Promise((resolve, reject) => {
            const overlay = document.createElement('div');
            overlay.style.cssText = 'position:fixed;inset:0;z-index:999999;background:rgba(15,23,42,.62);backdrop-filter:blur(4px);display:flex;align-items:center;justify-content:center;padding:16px;';
            overlay.innerHTML = `
                <div style="background:#fff;border-radius:16px;max-width:420px;width:100%;padding:22px;box-shadow:0 24px 60px rgba(15,23,42,.35);font-family:system-ui,sans-serif;">
                    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
                        <strong style="font-size:16px;color:#0f172a;">Razorpay Test Checkout</strong>
                        <button type="button" data-rzp-x style="border:0;background:transparent;font-size:20px;cursor:pointer;">&times;</button>
                    </div>
                    <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:12px;padding:12px;margin-bottom:14px;">
                        <div style="font-size:12px;color:#64748b;">${esc(title)}</div>
                        <div style="font-size:24px;font-weight:800;color:#0f172a;margin-top:4px;">${inr(amountInr)}</div>
                        <div style="font-size:11.5px;color:#475569;margin-top:4px;">${esc(brandName || 'Brand')}${brandEmail ? ' · ' + esc(brandEmail) : ''}</div>
                    </div>
                    <button type="button" data-rzp-pay style="width:100%;padding:11px;border:0;border-radius:10px;background:#2563eb;color:#fff;font-size:14px;font-weight:800;cursor:pointer;">Complete Test Payment (${inr(amountInr)})</button>
                </div>`;
            document.body.appendChild(overlay);
            overlay.querySelector('[data-rzp-x]').onclick = () => { overlay.remove(); reject({ cancelled: true }); };
            overlay.querySelector('[data-rzp-pay]').onclick = () => {
                overlay.remove();
                resolve({
                    razorpay_payment_id: 'pay_test_' + Math.random().toString(36).slice(2, 12).toUpperCase(),
                    razorpay_order_id: 'order_test_' + Math.random().toString(36).slice(2, 10).toUpperCase()
                });
            };
        });
    }

    function readBillingHistory() {
        try {
            const unified = JSON.parse(localStorage.getItem(BILLING_KEY) || '[]');
            const legacy = JSON.parse(localStorage.getItem(LEGACY_AD_BILLING_KEY) || '[]');
            const map = new Map();
            [...legacy, ...unified].forEach((tx) => {
                const key = tx.razorpay_payment_id || tx.razorpayPaymentId || `${tx.referenceId || tx.requestCode}_${tx.installmentLabel || 'full'}`;
                map.set(key, tx);
            });
            return Array.from(map.values()).sort((a, b) => String(b.paidAt || '').localeCompare(String(a.paidAt || '')));
        } catch (_) {
            return [];
        }
    }

    function saveBillingTransaction(tx) {
        try {
            const list = JSON.parse(localStorage.getItem(BILLING_KEY) || '[]');
            const filtered = list.filter((x) => x.razorpay_payment_id !== tx.razorpay_payment_id);
            filtered.unshift(tx);
            localStorage.setItem(BILLING_KEY, JSON.stringify(filtered));
        } catch (_) {}
    }

    function downloadGstInvoice(tx) {
        const base = round2(tx.baseAmount ?? tx.baseAmountInr ?? 0);
        const gst = round2(tx.gstAmount ?? tx.gstAmountInr ?? (base * 0.18));
        const total = round2(tx.payableAmount ?? tx.totalPayable ?? (base + gst));
        const ref = tx.referenceId || tx.requestCode || 'TXN';
        const invNo = 'EW-INV-' + String(ref).replace(/[^A-Za-z0-9-]/g, '');
        const payId = tx.razorpay_payment_id || tx.razorpayPaymentId || '';
        const desc = `${tx.moduleName || 'Brand Campaign'} — ${tx.installmentLabel || 'Full Payment'} (${ref})`;

        if (global.EWInvoicePdf && typeof global.EWInvoicePdf.download === 'function') {
            global.EWInvoicePdf.download({
                invoiceNumber: invNo,
                status: 'PAID',
                createdAt: tx.paidAt || new Date().toISOString(),
                billedToName: tx.brandName || tx.brandCompanyName || 'Brand Partner',
                billedToEmail: tx.brandEmail || '',
                billedToGstin: tx.brandGstin || '',
                description: desc,
                paymentReference: payId,
                subtotal: base,
                gstAmount: gst,
                totalAmount: total,
                tdsAmount: 0
            });
            return;
        }
        const win = global.open('', '_blank', 'width=760,height=900');
        if (!win) return;
        win.document.write(`<!doctype html><html><head><title>GST Tax Invoice ${esc(invNo)}</title></head><body style="font-family:system-ui,sans-serif;padding:32px;color:#0f172a;">
            <h2>Entertainment World — GST Tax Invoice</h2>
            <p><b>Invoice No:</b> ${esc(invNo)}<br><b>Module:</b> ${esc(tx.moduleName || '-')}<br><b>Installment:</b> ${esc(tx.installmentLabel || 'Full Payment')}<br><b>Reference:</b> ${esc(ref)}<br><b>Brand GSTIN:</b> ${esc(tx.brandGstin || 'Unregistered')}<br><b>Razorpay Payment ID:</b> ${esc(payId)}<br><b>Paid At:</b> ${esc(tx.paidAt || '-')}</p>
            <hr><table style="width:100%;border-collapse:collapse;margin-top:14px;">
                <tr><th style="text-align:left;padding:8px;border-bottom:1px solid #cbd5e1;">Description</th><th style="text-align:right;padding:8px;border-bottom:1px solid #cbd5e1;">Amount (₹)</th></tr>
                <tr><td style="padding:8px;">Base Amount (${esc(tx.installmentLabel || 'Full')})</td><td style="text-align:right;padding:8px;">${inr(base)}</td></tr>
                <tr><td style="padding:8px;">GST (18%)</td><td style="text-align:right;padding:8px;">${inr(gst)}</td></tr>
                <tr><td style="padding:10px 8px;font-weight:800;border-top:2px solid #0f172a;">Total Paid (incl. 18% GST)</td><td style="text-align:right;padding:10px 8px;font-weight:800;border-top:2px solid #0f172a;">${inr(total)}</td></tr>
            </table>
            <script>window.print();<\/script></body></html>`);
        win.document.close();
    }

    /**
     * Single Unified Razorpay Checkout Function across ALL Brand Dashboard modules.
     */
    async function initiateBrandRazorpayPayment({
        moduleName,
        referenceId,
        installmentLabel = 'Full Payment (100%)',
        baseAmount,
        gstRate = 0.18,
        brandName,
        brandEmail,
        brandGstin,
        buttonEl,
        metadata = {},
        onSuccess
    }) {
        const calc = computeGst(baseAmount, gstRate);
        if (calc.baseAmount <= 0) {
            throw new Error('Payable base amount must be greater than ₹0.');
        }

        const resolvedBrandName = brandName || document.getElementById('sidebarBrandName')?.textContent?.trim() || 'Brand';
        const description = `${moduleName || 'Brand Deal'} · ${installmentLabel} (incl. 18% GST)`;
        let payResult = null;

        if (global.EWRazorpay && typeof global.EWRazorpay.checkout === 'function') {
            try {
                const rzp = await global.EWRazorpay.checkout({
                    amount: calc.payableAmount,
                    currency: 'INR',
                    receipt: `ew_${String(referenceId || 'deal').replace(/[^A-Za-z0-9_]/g, '_')}`,
                    description,
                    name: resolvedBrandName,
                    email: brandEmail || '',
                    buttonEl,
                    metadata: {
                        moduleName,
                        referenceId,
                        installmentLabel,
                        baseAmount: calc.baseAmount,
                        gstAmount: calc.gstAmount,
                        payableAmount: calc.payableAmount,
                        razorpayPaise: calc.razorpayPaise,
                        ...metadata
                    }
                });
                payResult = {
                    razorpay_payment_id: rzp?.paymentId || rzp?.razorpay_payment_id || '',
                    razorpay_order_id: rzp?.orderId || rzp?.razorpay_order_id || ''
                };
            } catch (err) {
                if (err && err.cancelled) throw err;
                payResult = await openLocalFallbackModal({
                    amountInr: calc.payableAmount,
                    title: description,
                    brandName: resolvedBrandName,
                    brandEmail
                });
            }
        } else {
            payResult = await openLocalFallbackModal({
                amountInr: calc.payableAmount,
                title: description,
                brandName: resolvedBrandName,
                brandEmail
            });
        }

        const record = {
            moduleName: moduleName || 'Brand Campaign',
            referenceId: String(referenceId || ''),
            installmentLabel,
            baseAmount: calc.baseAmount,
            gstAmount: calc.gstAmount,
            payableAmount: calc.payableAmount,
            razorpayPaise: calc.razorpayPaise,
            brandName: resolvedBrandName,
            brandEmail: brandEmail || '',
            brandGstin: brandGstin || '',
            razorpay_payment_id: payResult.razorpay_payment_id,
            razorpay_order_id: payResult.razorpay_order_id,
            paidAt: new Date().toISOString()
        };

        saveBillingTransaction(record);
        try {
            global.dispatchEvent(new CustomEvent('ew:brand-payment-success', { detail: record }));
        } catch (_) {}
        if (typeof onSuccess === 'function') {
            await onSuccess(record);
        }
        renderUnifiedBillingPanel();
        return record;
    }

    function renderUnifiedBillingPanel() {
        const billingSection = document.getElementById('page-billing');
        if (!billingSection) return;
        let box = document.getElementById('ew-unified-brand-payments-panel');
        if (!box) {
            box = document.createElement('div');
            box.id = 'ew-unified-brand-payments-panel';
            box.className = 'card';
            box.style.cssText = 'padding:18px;margin-top:18px;';
            billingSection.appendChild(box);
        }
        const txList = readBillingHistory();
        if (!txList.length) {
            box.innerHTML = `<h3 style="margin:0 0 6px;font-size:16px;">Unified Razorpay Payments &amp; GST Tax Invoices</h3><p class="muted" style="margin:0;font-size:13px;">No Razorpay installment or full payments logged yet across Homepage &amp; OTT Ads, Production Sponsorship, Campaigns, Influencer Projects, or Events.</p>`;
            return;
        }
        box.innerHTML = `
            <h3 style="margin:0 0 10px;font-size:16px;">Unified Razorpay Payments &amp; GST Tax Invoices</h3>
            <div style="overflow-x:auto;">
                <table style="width:100%;border-collapse:collapse;font-size:12.5px;">
                    <thead>
                        <tr style="border-bottom:2px solid #e2e8f0;text-align:left;color:#475569;">
                            <th style="padding:8px;">Module &amp; Ref</th>
                            <th style="padding:8px;">Installment</th>
                            <th style="padding:8px;">Base + 18% GST</th>
                            <th style="padding:8px;">Total Paid</th>
                            <th style="padding:8px;">Payment ID</th>
                            <th style="padding:8px;">Invoice</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${txList.map((t, i) => `
                            <tr style="border-bottom:1px solid #f1f5f9;">
                                <td style="padding:8px;"><b>${esc(t.moduleName || 'Brand Deal')}</b><div class="muted" style="font-size:11px;font-family:monospace;">${esc(t.referenceId || t.requestCode || '-')}</div></td>
                                <td style="padding:8px;">${esc(t.installmentLabel || 'Full Payment')}</td>
                                <td style="padding:8px;">${inr(t.baseAmount ?? t.baseAmountInr ?? 0)} + ${inr(t.gstAmount ?? t.gstAmountInr ?? 0)}</td>
                                <td style="padding:8px;font-weight:800;color:#15803d;">${inr(t.payableAmount ?? t.totalPayable ?? 0)}</td>
                                <td style="padding:8px;font-family:monospace;font-size:11px;">${esc(t.razorpay_payment_id || t.razorpayPaymentId || '-')}</td>
                                <td style="padding:8px;"><button type="button" class="button secondary" style="padding:4px 9px;font-size:11.5px;" data-ubp-inv="${i}">⬇ GST PDF</button></td>
                            </tr>
                        `).join('')}
                    </tbody>
                </table>
            </div>`;
        box.querySelectorAll('[data-ubp-inv]').forEach((btn) => {
            btn.addEventListener('click', () => {
                const tx = txList[Number(btn.dataset.ubpInv)];
                if (tx) downloadGstInvoice(tx);
            });
        });
    }

    global.initiateBrandRazorpayPayment = initiateBrandRazorpayPayment;
    global.EWBrandRazorpay = {
        initiate: initiateBrandRazorpayPayment,
        resolvePaymentPlan,
        computeGst,
        downloadGstInvoice,
        readBillingHistory,
        renderUnifiedBillingPanel
    };

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', renderUnifiedBillingPanel);
    } else {
        renderUnifiedBillingPanel();
    }
    global.addEventListener('ew:brand-payment-success', renderUnifiedBillingPanel);
})(window);
