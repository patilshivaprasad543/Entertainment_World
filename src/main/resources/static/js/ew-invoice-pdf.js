(() => {
    function esc(v) {
        return String(v ?? '')
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function fmtInr(val) {
        const num = Number(val || 0);
        return '₹' + num.toLocaleString('en-IN', {
            minimumFractionDigits: num % 1 !== 0 ? 2 : 0,
            maximumFractionDigits: 2
        });
    }

    function buildInvoiceHtml(inv) {
        const invoiceNo = inv.invoiceNumber || inv.reference || inv.bookingCode || inv.transactionReference || `DOC-${inv.id || '001'}`;
        const title = inv.planName || inv.title || inv.description || inv.serviceDetails || 'Entertainment World Transaction';
        const tier = inv.tier ? ` (${inv.tier})` : '';
        const statusRaw = String(inv.status || inv.paymentStatus || 'PAID').toUpperCase();
        const isPaid = ['PAID', 'ACTIVE', 'COMPLETED', 'CONFIRMED', 'SETTLED', 'RELEASED', 'VERIFIED', 'CAPTURED'].includes(statusRaw);
        const isFailed = ['FAILED', 'CANCELLED', 'DECLINED', 'ERROR'].includes(statusRaw);
        const statusDisplay = isPaid ? 'Completed / Paid' : (isFailed ? 'Failed' : 'Pending');

        const discount = Number(inv.discount ?? inv.discountAmount ?? 0);
        const subtotal = Number(inv.subtotal ?? inv.baseAmount ?? inv.amountPaid ?? inv.paidAmount ?? inv.totalPaid ?? inv.totalAmount ?? inv.amount ?? 0);
        const tax = Number(inv.taxAmount ?? inv.gstAmount ?? 0);
        const tds = Number(inv.tdsAmount ?? 0);
        const total = Number(inv.totalPaid ?? inv.totalAmount ?? inv.paidAmount ?? inv.amount ?? Math.max(0, subtotal - discount + tax));
        const taxableValue = Math.max(0, Number(inv.taxableValue ?? (subtotal - discount)));
        const gstRate = Number(inv.gstRate ?? (tax > 0 && taxableValue > 0 ? Math.round((tax / taxableValue) * 100) : (tax > 0 ? 18 : 0)));

        // Tax Invoice ONLY when amount > 0 AND tax is applicable (tax > 0)
        let docTypeLabel = inv.docTypeLabel || '';
        if (!docTypeLabel) {
            if (total <= 0) {
                docTypeLabel = 'Transaction Summary';
            } else if (tax <= 0) {
                docTypeLabel = isPaid ? 'Payment Confirmation' : 'Transaction Summary';
            } else {
                docTypeLabel = isPaid ? 'Tax Invoice' : 'Proforma Invoice';
            }
        }
        const isTaxInvoice = docTypeLabel === 'Tax Invoice';

        const brandName = inv.brandName || inv.issuerName || 'Entertainment World Platform Pvt. Ltd.';
        const brandGstin = inv.brandGstin || inv.issuerGstin || '29AABCE1234F1Z5';
        const billedToName = inv.customerName || inv.billedToName || 'Entertainment World Member';
        const billedToGstin = inv.customerGstin || inv.billedToGstin || '';
        const billedToAddress = inv.billedToAddress || inv.billingAddress || '';
        const sourceLabel = inv.sourceLabel || '';
        const payerName = inv.payerName || '';
        const advancePaidAmt = Number(inv.advancePaidAmount ?? 0);
        const pendingAmt = Number(inv.pendingAmount ?? 0);

        const issued = String(inv.createdAt || inv.paymentDateTime || inv.paymentDate || inv.startDate || new Date().toISOString().slice(0, 10)).replace('T', ' ').slice(0, 16);
        const period = (inv.startDate || inv.endDate)
            ? `${inv.startDate || '—'} to ${inv.endDate || '—'}`
            : (inv.scheduledSlot || inv.paymentType || 'Standard');
        const modType = String(inv.moduleType || inv.chargeType || '').toUpperCase();
        let itemSubtitle = inv.itemSubtitle || '';
        if (!itemSubtitle) {
            if (modType === 'BRAND_SUBSCRIPTION' || modType === 'SUBSCRIPTION') {
                itemSubtitle = `Subscription & Platform Access • Validity: ${period}`;
            } else if (modType === 'BRAND_INVITATION_PAYOUT' || modType === 'PAYOUT') {
                itemSubtitle = `Creator Invitation Payout${inv.campaignName ? ' • ' + inv.campaignName : ''}`;
            } else if (modType === 'BRAND_INVOICE' || modType === 'CAMPAIGN_PAYMENT') {
                itemSubtitle = `Campaign / Platform Service Charge${inv.campaignName ? ' • ' + inv.campaignName : ''}`;
            } else if (modType === 'CREDIT' || modType === 'CREDIT_NOTE') {
                itemSubtitle = `Credit Note Adjustment${inv.referenceInvoice ? ' • Ref: ' + inv.referenceInvoice : ''}`;
            } else if (modType === 'REFUND') {
                itemSubtitle = `Refund Settlement${inv.campaignName ? ' • ' + inv.campaignName : ''}`;
            } else {
                itemSubtitle = inv.categoryLabel || (inv.campaignName ? `Campaign: ${inv.campaignName}` : 'Verified Platform Record');
            }
        }
        const payRef = inv.paymentReference || inv.razorpayPaymentId || inv.transactionReference || inv.transactionReferenceUtr || '';

        const lineItems = Array.isArray(inv.lineItems) && inv.lineItems.length
            ? inv.lineItems
            : [{
                description: `${title}${tier}`,
                subtitle: itemSubtitle,
                qty: inv.qty || 1,
                rate: subtotal,
                taxableValue,
                gstRate,
                gstAmount: tax,
                total
            }];

        const taxLabel = tax > 0
            ? (inv.isInterstate ? `Tax (IGST ${gstRate}%)` : `Tax (CGST ${(gstRate / 2).toFixed(gstRate % 2 ? 1 : 0)}% + SGST ${(gstRate / 2).toFixed(gstRate % 2 ? 1 : 0)}%)`)
            : 'Tax (0% / Exempt)';

        return `<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    ${window.location?.origin ? `<base href="${esc(window.location.origin)}/">` : ''}
    <title>Invoice ${esc(invoiceNo)} — Entertainment World</title>
    <style>
        @page { size: A4; margin: 14mm; }
        * { box-sizing: border-box; -webkit-print-color-adjust: exact !important; print-color-adjust: exact !important; }
        body {
            margin: 0;
            font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
            color: #0f172a;
            background: #ffffff;
            line-height: 1.5;
        }
        .inv-sheet {
            max-width: 780px;
            margin: 0 auto;
            border: 1px solid #e2e8f0;
            border-radius: 14px;
            overflow: hidden;
            background: #ffffff;
        }
        .inv-header {
            background: linear-gradient(135deg, #0f172a 0%, #1e1b4b 60%, #4c0519 100%);
            color: #ffffff;
            padding: 28px 32px;
            display: flex;
            justify-content: space-between;
            align-items: flex-start;
            gap: 16px;
        }
        .inv-brand {
            display: flex;
            align-items: center;
            gap: 12px;
        }
        .inv-logo {
            width: 46px;
            height: 46px;
            border-radius: 50%;
            overflow: hidden;
            background: transparent;
            border: none;
            display: flex;
            align-items: center;
            justify-content: center;
        }
        .inv-logo img { width: 100%; height: 100%; object-fit: contain; display: block; border-radius: 50%; }
        .inv-brand-name { font-size: 18px; font-weight: 800; letter-spacing: 0.02em; }
        .inv-brand-sub { font-size: 11px; color: #cbd5e1; letter-spacing: 0.12em; text-transform: uppercase; margin-top: 2px; }
        .inv-badge-wrap { text-align: right; }
        .inv-doc-type {
            display: inline-block;
            padding: 5px 12px;
            border-radius: 999px;
            background: rgba(255, 255, 255, 0.14);
            border: 1px solid rgba(255, 255, 255, 0.25);
            font-size: 11px;
            font-weight: 700;
            letter-spacing: 0.1em;
            text-transform: uppercase;
        }
        .inv-number { font-size: 18px; font-weight: 800; margin-top: 8px; color: #fbbf24; }
        .inv-body { padding: 28px 32px; }
        .inv-meta-grid {
            display: grid;
            grid-template-columns: 1fr 1fr;
            gap: 18px;
            margin-bottom: 24px;
        }
        .inv-meta-box {
            background: #f8fafc;
            border: 1px solid #e2e8f0;
            border-radius: 10px;
            padding: 14px 16px;
        }
        .inv-meta-label {
            font-size: 10px;
            font-weight: 800;
            letter-spacing: 0.1em;
            text-transform: uppercase;
            color: #64748b;
            margin-bottom: 6px;
        }
        .inv-meta-row { font-size: 13px; color: #334155; margin: 3px 0; }
        .inv-meta-row strong { color: #0f172a; }
        .inv-status {
            display: inline-block;
            padding: 2px 10px;
            border-radius: 999px;
            font-size: 11px;
            font-weight: 700;
            background: ${isPaid ? '#dcfce7' : '#fef3c7'};
            color: ${isPaid ? '#166534' : '#92400e'};
            border: 1px solid ${isPaid ? '#86efac' : '#fde68a'};
        }
        .inv-table {
            width: 100%;
            border-collapse: collapse;
            margin-bottom: 22px;
        }
        .inv-table thead th {
            background: #f1f5f9;
            color: #475569;
            font-size: 11px;
            font-weight: 800;
            text-transform: uppercase;
            letter-spacing: 0.06em;
            padding: 11px 14px;
            text-align: left;
            border-top: 1px solid #e2e8f0;
            border-bottom: 1px solid #e2e8f0;
        }
        .inv-table thead th.num,
        .inv-table tbody td.num { text-align: right; }
        .inv-table tbody td {
            padding: 14px;
            font-size: 13.5px;
            border-bottom: 1px solid #f1f5f9;
            vertical-align: top;
        }
        .inv-item-sub { font-size: 12px; color: #64748b; margin-top: 3px; }
        .inv-summary-wrap {
            display: flex;
            justify-content: flex-end;
            margin-bottom: 24px;
        }
        .inv-summary {
            width: 310px;
            background: #f8fafc;
            border: 1px solid #e2e8f0;
            border-radius: 10px;
            padding: 14px 18px;
        }
        .inv-sum-row {
            display: flex;
            justify-content: space-between;
            font-size: 13px;
            color: #475569;
            padding: 5px 0;
        }
        .inv-sum-total {
            display: flex;
            justify-content: space-between;
            align-items: center;
            border-top: 2px solid #cbd5e1;
            margin-top: 8px;
            padding-top: 10px;
            font-size: 16px;
            font-weight: 800;
            color: #0f172a;
        }
        .inv-sum-total span:last-child { color: #be123c; font-size: 18px; }
        .inv-footer {
            background: #f8fafc;
            border-top: 1px solid #e2e8f0;
            padding: 16px 32px;
            display: flex;
            justify-content: space-between;
            align-items: center;
            font-size: 11.5px;
            color: #64748b;
            gap: 12px;
        }
    </style>
</head>
<body>
    <div class="inv-sheet">
        <div class="inv-header">
            <div class="inv-brand">
                <div class="inv-logo"><img src="/images/ew-logo.png" alt="Entertainment World"></div>
                <div>
                    <div class="inv-brand-name">Entertainment World</div>
                    <div class="inv-brand-sub">Official Platform Billing</div>
                </div>
            </div>
            <div class="inv-badge-wrap">
                <span class="inv-doc-type">${esc(docTypeLabel)}</span>
                <div class="inv-number">${esc(invoiceNo)}</div>
            </div>
        </div>
        <div class="inv-body">
            <div class="inv-meta-grid">
                <div class="inv-meta-box">
                    <div class="inv-meta-label">Issued By / Brand Details</div>
                    <div class="inv-meta-row"><strong>${esc(brandName)}</strong></div>
                    <div class="inv-meta-row">GSTIN: <strong>${esc(brandGstin || 'Unregistered')}</strong></div>
                    <div class="inv-meta-label" style="margin-top:10px">Billed To</div>
                    <div class="inv-meta-row"><strong>${esc(billedToName)}</strong></div>
                    ${billedToGstin ? `<div class="inv-meta-row">GSTIN: <strong>${esc(billedToGstin)}</strong></div>` : ''}
                    ${billedToAddress ? `<div class="inv-meta-row">${esc(billedToAddress)}</div>` : ''}
                    ${inv.customerEmail ? `<div class="inv-meta-row">${esc(inv.customerEmail)}</div>` : ''}
                    ${payerName ? `<div class="inv-meta-row">Payer / Client: <strong>${esc(payerName)}</strong></div>` : ''}
                </div>
                <div class="inv-meta-box">
                    <div class="inv-meta-label">${esc(docTypeLabel)} Details</div>
                    <div class="inv-meta-row">Document #: <strong>${esc(invoiceNo)}</strong></div>
                    <div class="inv-meta-row">Date: <strong>${esc(issued)}</strong></div>
                    ${sourceLabel ? `<div class="inv-meta-row">Category: <strong>${esc(sourceLabel)}</strong></div>` : ''}
                    ${payRef ? `<div class="inv-meta-row">Payment Ref: <strong>${esc(payRef)}</strong></div>` : ''}
                    ${inv.creditNoteRef ? `<div class="inv-meta-row">Credit Note Ref: <strong>${esc(inv.creditNoteRef)}</strong></div>` : ''}
                    <div class="inv-meta-row">Payment Status: <span class="inv-status">${esc(statusDisplay)}</span></div>
                </div>
            </div>

            <table class="inv-table">
                <thead>
                    <tr>
                        <th>Description</th>
                        <th class="num">Qty</th>
                        <th class="num">Rate</th>
                        <th class="num">Taxable Value</th>
                        <th class="num">GST</th>
                        <th class="num">Total</th>
                    </tr>
                </thead>
                <tbody>
                    ${lineItems.map((li) => `
                    <tr>
                        <td>
                            <strong>${esc(li.description || title)}</strong>
                            ${li.subtitle ? `<div class="inv-item-sub">${esc(li.subtitle)}</div>` : ''}
                        </td>
                        <td class="num">${esc(li.qty ?? 1)}</td>
                        <td class="num">${esc(fmtInr(li.rate ?? subtotal))}</td>
                        <td class="num">${esc(fmtInr(li.taxableValue ?? taxableValue))}</td>
                        <td class="num">${Number(li.gstAmount ?? tax) > 0 ? `${esc(li.gstRate ?? gstRate)}% (${esc(fmtInr(li.gstAmount ?? tax))})` : '0% (₹0)'}</td>
                        <td class="num"><strong>${esc(fmtInr(li.total ?? total))}</strong></td>
                    </tr>`).join('')}
                </tbody>
            </table>

            <div class="inv-summary-wrap">
                <div class="inv-summary">
                    <div class="inv-sum-row"><span>Subtotal</span><strong>${esc(fmtInr(subtotal))}</strong></div>
                    ${discount > 0 ? `<div class="inv-sum-row"><span>Discount</span><strong>-${esc(fmtInr(discount))}</strong></div>` : ''}
                    ${advancePaidAmt > 0 ? `<div class="inv-sum-row"><span>Advance Paid</span><strong>${esc(fmtInr(advancePaidAmt))}</strong></div>` : ''}
                    ${pendingAmt > 0 ? `<div class="inv-sum-row"><span>Balance Pending</span><strong>${esc(fmtInr(pendingAmt))}</strong></div>` : ''}
                    <div class="inv-sum-row"><span>${esc(taxLabel)}</span><strong>${esc(fmtInr(tax))}</strong></div>
                    ${tds > 0 ? `<div class="inv-sum-row"><span>TDS</span><strong>-${esc(fmtInr(tds))}</strong></div>` : ''}
                    <div class="inv-sum-total">
                        <span>Total</span>
                        <span>${esc(fmtInr(total))}</span>
                    </div>
                </div>
            </div>
        </div>
        <div class="inv-footer">
            <span>${isTaxInvoice ? 'Issued Tax Invoice (Read-Only) • Corrections via Credit Note only' : `${esc(docTypeLabel)} • Entertainment World`}</span>
            <span>Retained for statutory compliance</span>
        </div>
    </div>
</body>
</html>`;
    }

    function buildQrSvg(codeText) {
        const text = String(codeText || 'EW-PASS');
        const size = 21;
        let hash = 2166136261;
        for (let i = 0; i < text.length; i++) {
            hash ^= text.charCodeAt(i);
            hash = Math.imul(hash, 16777619);
        }
        const isFinder = (r, c) => (
            (r < 7 && c < 7)
            || (r < 7 && c >= size - 7)
            || (r >= size - 7 && c < 7)
        );
        const finderFill = (r, c, r0, c0) => {
            const lr = r - r0;
            const lc = c - c0;
            return lr === 0 || lr === 6 || lc === 0 || lc === 6 || (lr >= 2 && lr <= 4 && lc >= 2 && lc <= 4);
        };
        let rects = '';
        for (let r = 0; r < size; r++) {
            for (let c = 0; c < size; c++) {
                let on = false;
                if (r < 7 && c < 7) on = finderFill(r, c, 0, 0);
                else if (r < 7 && c >= size - 7) on = finderFill(r, c, 0, size - 7);
                else if (r >= size - 7 && c < 7) on = finderFill(r, c, size - 7, 0);
                else if (!isFinder(r, c)) {
                    const bit = (hash ^ (r * 31 + c * 17) ^ text.charCodeAt((r + c) % text.length)) & 1;
                    on = bit === 1;
                }
                if (on) {
                    rects += `<rect x="${c * 4}" y="${r * 4}" width="4" height="4" fill="#0f172a"/>`;
                }
            }
        }
        return `<svg width="84" height="84" viewBox="0 0 ${size * 4} ${size * 4}" style="background:#fff;padding:4px;border:1px solid #cbd5e1;border-radius:8px;">${rects}</svg>`;
    }

    function buildEventPassHtml(pass) {
        const ticketCode = pass.ticketCode || pass.bookingCode || `PASS-${pass.id || '001'}`;
        const title = pass.title || 'Entertainment World Event';
        const venue = pass.venueOrHost || 'Official Venue';
        const slot = pass.scheduledSlot || pass.date || 'Upcoming Schedule';
        const attendee = pass.attendeeName || 'Verified Guest';
        const attendeeEmail = pass.attendeeEmail || '';
        const attendeePhone = pass.attendeePhone || '';
        const guestCount = pass.guestCount || '';
        const entryNote = pass.entryNote || '';
        const extraMembers = String(pass.notes || '')
            .split('|')
            .map((s) => s.trim())
            .filter((s) => /^Member\s+\d+:/i.test(s));
        const parsedExtras = extraMembers.map((raw) => {
            const m = raw.match(/^Member\s+\d+:\s*([^(]+?)(?:\s*\((.*)\))?$/i);
            const name = m ? m[1].trim() : raw;
            const inner = m && m[2] ? m[2].split(',').map((p) => p.trim()).filter(Boolean) : [];
            const phone = inner[0] || '';
            const email = inner.find((p) => p.includes('@')) || '';
            const note = inner.filter((p, idx) => idx > 0 && p !== email).join(', ');
            return { name, phone, email, note };
        });
        const totalGuests = Math.max(1, Number(guestCount || 1), 1 + parsedExtras.length);
        const members = [{ name: attendee, phone: attendeePhone, email: attendeeEmail, note: entryNote }, ...parsedExtras];
        while (members.length < totalGuests) {
            members.push({ name: `Guest ${members.length + 1} (${attendee})`, phone: attendeePhone, email: '', note: '' });
        }
        const status = String(pass.status || 'CONFIRMED').toUpperCase();
        const priorityLevel = String(pass.priorityLevel || 'STANDARD').toUpperCase();
        const priorityLabel = pass.priorityLabel || (priorityLevel === 'VIP_PRIORITY' ? 'VIP Event Pass Priority' : (priorityLevel === 'EARLY_ACCESS' ? 'Premium Early Access Priority' : 'Standard Access'));
        const amount = Number(pass.amount || 0);
        const perPassAmount = amount > 0 ? amount / members.length : 0;

        return `<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <title>Event Pass ${esc(ticketCode)} — Entertainment World</title>
    <style>
        @page { size: A4; margin: 16mm; }
        * { box-sizing: border-box; -webkit-print-color-adjust: exact !important; print-color-adjust: exact !important; }
        body {
            margin: 0;
            font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
            color: #0f172a;
            background: #ffffff;
        }
        .pass-card {
            max-width: 720px;
            margin: 24px auto;
            border-radius: 16px;
            overflow: hidden;
            border: 1px solid #e2e8f0;
            box-shadow: 0 12px 30px rgba(15, 23, 42, 0.08);
            page-break-inside: avoid;
        }
        .pass-card.page-break { page-break-after: always; }
        .pass-head {
            background: linear-gradient(135deg, #0f172a 0%, #312e81 55%, #be123c 100%);
            color: #ffffff;
            padding: 26px 30px;
            display: flex;
            justify-content: space-between;
            align-items: center;
            gap: 16px;
        }
        .pass-pill {
            display: inline-block;
            padding: 4px 12px;
            border-radius: 999px;
            background: rgba(251, 191, 36, 0.2);
            border: 1px solid rgba(251, 191, 36, 0.5);
            color: #fbbf24;
            font-size: 11px;
            font-weight: 800;
            letter-spacing: 0.1em;
            text-transform: uppercase;
        }
        .pass-title { margin: 10px 0 4px; font-size: 24px; font-weight: 800; }
        .pass-venue { font-size: 13.5px; color: #e2e8f0; }
        .pass-code-box {
            text-align: right;
            background: rgba(255, 255, 255, 0.12);
            border: 1px solid rgba(255, 255, 255, 0.25);
            border-radius: 12px;
            padding: 12px 16px;
            min-width: 190px;
        }
        .pass-code-label { font-size: 10px; letter-spacing: 0.12em; text-transform: uppercase; color: #cbd5e1; }
        .pass-code-val { font-size: 18px; font-weight: 800; color: #fbbf24; margin-top: 4px; letter-spacing: 0.04em; }
        .pass-body {
            padding: 26px 30px;
            display: grid;
            grid-template-columns: repeat(2, 1fr);
            gap: 16px;
            background: #ffffff;
        }
        .pass-field {
            background: #f8fafc;
            border: 1px solid #e2e8f0;
            border-radius: 10px;
            padding: 12px 14px;
        }
        .pass-field-label {
            font-size: 10px;
            font-weight: 800;
            letter-spacing: 0.08em;
            text-transform: uppercase;
            color: #64748b;
            margin-bottom: 4px;
        }
        .pass-field-val { font-size: 14px; font-weight: 700; color: #0f172a; }
        .pass-tear {
            border-top: 2px dashed #cbd5e1;
            padding: 18px 30px;
            background: #f8fafc;
            display: flex;
            justify-content: space-between;
            align-items: center;
            font-size: 12px;
            color: #475569;
        }
        .pass-status {
            display: inline-block;
            padding: 4px 12px;
            border-radius: 999px;
            font-size: 11px;
            font-weight: 800;
            background: #dcfce7;
            color: #166534;
            border: 1px solid #86efac;
        }
    </style>
</head>
<body>
    ${members.map((mem, idx) => {
        const memCode = members.length > 1 ? `${ticketCode}-${idx + 1}` : ticketCode;
        const pageBreakCls = idx < members.length - 1 ? ' page-break' : '';
        const passLabel = members.length > 1
            ? `${priorityLabel} • Pass ${idx + 1} of ${members.length}`
            : `${priorityLabel} • Admit One`;
        return `
    <div class="pass-card${pageBreakCls}">
        <div class="pass-head">
            <div>
                <span class="pass-pill">${esc(passLabel)}</span>
                <h1 class="pass-title">${esc(title)}</h1>
                <div class="pass-venue">${esc(venue)}</div>
            </div>
            <div class="pass-code-box">
                <div class="pass-code-label">Ticket Pass Code</div>
                <div class="pass-code-val">${esc(memCode)}</div>
            </div>
        </div>
        <div class="pass-body">
            <div class="pass-field">
                <div class="pass-field-label">Attendee Name</div>
                <div class="pass-field-val">${esc(mem.name || attendee)}</div>
            </div>
            <div class="pass-field">
                <div class="pass-field-label">Date &amp; Time Slot</div>
                <div class="pass-field-val">${esc(slot)}</div>
            </div>
            <div class="pass-field">
                <div class="pass-field-label">Booking Reference</div>
                <div class="pass-field-val">${esc(pass.bookingCode || ticketCode)}</div>
            </div>
            <div class="pass-field">
                <div class="pass-field-label">Pass Amount</div>
                <div class="pass-field-val">${perPassAmount > 0 ? esc(fmtInr(perPassAmount)) : 'Complimentary / Free'}</div>
            </div>
            <div class="pass-field">
                <div class="pass-field-label">Priority Access Tier</div>
                <div class="pass-field-val">${esc(priorityLabel)}</div>
            </div>
            ${mem.email ? `
            <div class="pass-field">
                <div class="pass-field-label">Attendee Email</div>
                <div class="pass-field-val">${esc(mem.email)}</div>
            </div>` : ''}
            ${mem.phone ? `
            <div class="pass-field">
                <div class="pass-field-label">Contact Phone</div>
                <div class="pass-field-val">${esc(mem.phone)}</div>
            </div>` : ''}
            ${mem.note ? `
            <div class="pass-field" style="grid-column:1/-1;">
                <div class="pass-field-label">ID / Entry Note</div>
                <div class="pass-field-val">${esc(mem.note)}</div>
            </div>` : ''}
        </div>
        <div class="pass-tear">
            <div style="display:flex;align-items:center;gap:14px;">
                ${buildQrSvg(memCode)}
                <div>
                    <div style="font-weight:700;color:#0f172a;margin-bottom:2px;">Venue Check-In Verification</div>
                    <div>Present this pass at the venue entrance • Entertainment World</div>
                </div>
            </div>
            <span class="pass-status">${esc(status)}</span>
        </div>
    </div>`;
    }).join('')}
</body>
</html>`;
    }

    function buildSignedContractHtml(c) {
        const isTwoParty = Boolean(c.firstPartyName || c.secondPartyName || c.contractNumber || c.acceptedByFirstParty !== undefined || c.acceptedBySecondParty !== undefined);
        const fmtDt = (raw) => {
            const s = String(raw || '').trim();
            return s ? s.replace('T', ' ').replace(/\.\d+$/, '').slice(0, 19) : '';
        };

        if (isTwoParty) {
            const title = c.title || c.contractTitle || `Platform Agreement (${c.contractNumber || ''})`;
            const ctrNo = c.contractNumber || c.contractCode || '—';
            const status = String(c.status || c.contractStatus || 'ACTIVE').toUpperCase();
            const firstParty = c.firstPartyName || c.companyName || 'First Party';
            const secondParty = c.secondPartyName || c.signedBy || c.actorSignatureName || 'Second Party';
            const firstRole = c.firstPartyRole || 'First Party';
            const secondRole = c.secondPartyRole || 'Second Party';
            const firstEmail = c.firstPartyEmail || '';
            const secondEmail = c.secondPartyEmail || '';
            const firstSigned = Boolean(c.acceptedByFirstParty);
            const secondSigned = Boolean(c.acceptedBySecondParty);
            const firstSigAt = fmtDt(c.firstPartySignedAt || (firstSigned ? c.createdAt : ''));
            const secondSigAt = fmtDt(c.secondPartySignedAt || (secondSigned ? c.acceptedAt : ''));
            const firstSigName = c.firstPartySignatureName || firstParty;
            const secondSigName = c.secondPartySignatureName || secondParty;
            const firstSigImg = c.firstPartySignatureData || '';
            const secondSigImg = c.secondPartySignatureData || c.signedData || c.actorSignatureData || '';
            const amount = Number(c.agreedAmount ?? c.amount ?? c.compensationAmount ?? 0);
            const paidAmount = c.paidAmount !== undefined ? Number(c.paidAmount) : null;
            const pendingAmount = c.pendingAmount !== undefined ? Number(c.pendingAmount) : null;
            const bothSigned = firstSigned && secondSigned;
            const sigSummary = bothSigned ? 'BOTH PARTIES SIGNED' : (firstSigned || secondSigned ? 'PARTIALLY SIGNED (1/2)' : 'AWAITING SIGNATURES');
            const badgeBg = bothSigned ? '#dcfce7' : '#fef3c7';
            const badgeColor = bothSigned ? '#166534' : '#92400e';
            const scheduleText = (c.startDate || c.endDate)
                ? `${c.startDate || 'TBD'} → ${c.endDate || 'TBD'}`
                : (c.shootingDates || 'As scheduled');

            return `<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <title>${esc(title)} — Agreement</title>
    <style>
        @page { size: A4; margin: 15mm; }
        * { box-sizing: border-box; -webkit-print-color-adjust: exact !important; print-color-adjust: exact !important; }
        body { margin: 0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Arial, sans-serif; color: #0f172a; background: #fff; line-height: 1.5; }
        .doc { max-width: 780px; margin: 0 auto; border: 1px solid #cbd5e1; border-radius: 14px; overflow: hidden; }
        .doc-head { background: linear-gradient(135deg, #450a0a, #7f1d1d); color: #fff; padding: 24px 28px; display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; }
        .doc-badge { padding: 5px 12px; border-radius: 999px; background: ${badgeBg}; color: ${badgeColor}; font-size: 11px; font-weight: 800; letter-spacing: 0.06em; text-transform: uppercase; white-space: nowrap; }
        .doc-body { padding: 24px 28px; }
        .grid { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; margin-bottom: 16px; }
        .box { background: #fffaf5; border: 1px solid #ead8c5; border-radius: 10px; padding: 12px 14px; font-size: 13px; }
        .lbl { font-size: 10px; font-weight: 800; text-transform: uppercase; letter-spacing: 0.08em; color: #7c2d12; margin-bottom: 4px; }
        .terms { background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 10px; padding: 13px 15px; margin-bottom: 14px; font-size: 12.5px; white-space: pre-wrap; }
        .sig-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; border-top: 2px solid #ead8c5; padding-top: 18px; margin-top: 18px; }
        .sig-card { border: 1px solid #cbd5e1; border-radius: 10px; padding: 14px; background: #fff; }
        .sig-card.signed { border-color: #86efac; background: #f0fdf4; }
        .sig-img { max-height: 60px; max-width: 100%; border: 1px solid #cbd5e1; border-radius: 6px; padding: 4px; background: #fff; margin-top: 8px; display: block; }
        .pill { display: inline-block; padding: 2px 8px; border-radius: 999px; font-size: 10px; font-weight: 800; }
        .pill.ok { background: #dcfce7; color: #166534; }
        .pill.wait { background: #fef3c7; color: #92400e; }
    </style>
</head>
<body>
    <div class="doc">
        <div class="doc-head">
            <div>
                <div style="font-size:11px;letter-spacing:0.12em;text-transform:uppercase;color:#fde68a;">Entertainment World • Executed Contract Agreement</div>
                <h1 style="margin:6px 0 4px;font-size:21px;">${esc(title)}</h1>
                <div style="font-size:12px;color:#fed7aa;">Contract No: <strong>${esc(ctrNo)}</strong> &bull; Module: ${esc(c.relatedModule || c.contractType || 'PLATFORM')} &bull; Status: ${esc(status)}</div>
            </div>
            <span class="doc-badge">${esc(sigSummary)}</span>
        </div>
        <div class="doc-body">
            <div class="grid">
                <div class="box"><div class="lbl">First Party (${esc(firstRole)})</div><strong>${esc(firstParty)}</strong>${firstEmail ? `<div style="font-size:12px;color:#475569;">${esc(firstEmail)}</div>` : ''}</div>
                <div class="box"><div class="lbl">Second Party (${esc(secondRole)})</div><strong>${esc(secondParty)}</strong>${secondEmail ? `<div style="font-size:12px;color:#475569;">${esc(secondEmail)}</div>` : ''}</div>
                <div class="box"><div class="lbl">Agreed Amount</div><strong>${esc(fmtInr(amount))}</strong>${paidAmount !== null ? `<div style="font-size:12px;color:#166534;">Paid: ${esc(fmtInr(paidAmount))}${pendingAmount > 0 ? ` • Pending: ${esc(fmtInr(pendingAmount))}` : ''}</div>` : ''}</div>
                <div class="box"><div class="lbl">Schedule / Term</div><strong>${esc(scheduleText)}</strong>${c.createdAt ? `<div style="font-size:12px;color:#475569;">Created: ${esc(fmtDt(c.createdAt))}</div>` : ''}</div>
            </div>
            ${c.serviceDetails ? `<div class="terms"><div class="lbl">Scope of Work / Service Details</div><div>${esc(c.serviceDetails)}</div></div>` : ''}
            ${c.deliverables ? `<div class="terms"><div class="lbl">Deliverables</div><div>${esc(c.deliverables)}</div></div>` : ''}
            ${c.paymentTerms ? `<div class="terms"><div class="lbl">Payment Terms / Milestones</div><div>${esc(c.paymentTerms)}</div></div>` : ''}
            <div class="terms"><div class="lbl">Terms &amp; Conditions</div><div>${esc(c.termsAndConditions || c.conditions || 'Standard Entertainment World two-party service agreement terms apply.')}</div></div>
            ${c.terminationTerms ? `<div class="terms"><div class="lbl">Cancellation / Termination Policy</div><div>${esc(c.terminationTerms)}</div></div>` : ''}
            <div class="sig-grid">
                <div class="sig-card ${firstSigned ? 'signed' : ''}">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;">
                        <span class="lbl" style="margin:0;">First Party Signature</span>
                        <span class="pill ${firstSigned ? 'ok' : 'wait'}">${firstSigned ? 'SIGNED ✓' : 'PENDING'}</span>
                    </div>
                    <div style="font-size:15px;font-weight:800;margin-top:6px;">${esc(firstSigName)}</div>
                    <div style="font-size:11.5px;color:#475569;">${firstSigned ? `Signed on ${esc(firstSigAt || 'Recorded')}` : 'Awaiting digital signature / acceptance'}</div>
                    ${firstSigImg ? `<img src="${esc(firstSigImg)}" alt="First Party Signature" class="sig-img">` : ''}
                </div>
                <div class="sig-card ${secondSigned ? 'signed' : ''}">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;">
                        <span class="lbl" style="margin:0;">Second Party Signature</span>
                        <span class="pill ${secondSigned ? 'ok' : 'wait'}">${secondSigned ? 'SIGNED ✓' : 'PENDING'}</span>
                    </div>
                    <div style="font-size:15px;font-weight:800;margin-top:6px;">${esc(secondSigName)}</div>
                    <div style="font-size:11.5px;color:#475569;">${secondSigned ? `Signed on ${esc(secondSigAt || 'Recorded')}` : 'Awaiting digital signature / acceptance'}</div>
                    ${secondSigImg ? `<img src="${esc(secondSigImg)}" alt="Second Party Signature" class="sig-img">` : ''}
                </div>
            </div>
        </div>
    </div>
</body>
</html>`;
        }

        const title = c.title || c.contractTitle || 'Studio Artist Agreement';
        const studio = c.companyName || c.subtitle || 'Casting Studio';
        const project = c.projectTitle || 'Movie Project';
        const actor = c.signedBy || c.actorSignatureName || 'Artist';
        const signedAt = c.actorSignedAt ? String(c.actorSignedAt).replace('T', ' ').slice(0, 16) : new Date().toISOString().slice(0, 10);
        const amount = Number(c.amount ?? c.compensationAmount ?? 0);
        const sigImg = c.signedData || c.actorSignatureData || '';

        return `<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <title>${esc(title)} — Signed Contract</title>
    <style>
        @page { size: A4; margin: 16mm; }
        * { box-sizing: border-box; -webkit-print-color-adjust: exact !important; print-color-adjust: exact !important; }
        body { margin: 0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Arial, sans-serif; color: #0f172a; background: #fff; line-height: 1.55; }
        .doc { max-width: 760px; margin: 0 auto; border: 1px solid #cbd5e1; border-radius: 14px; overflow: hidden; }
        .doc-head { background: linear-gradient(135deg, #0f172a, #1e1b4b); color: #fff; padding: 26px 30px; display: flex; justify-content: space-between; align-items: center; }
        .doc-badge { padding: 4px 12px; border-radius: 999px; background: #dcfce7; color: #166534; font-size: 11px; font-weight: 800; letter-spacing: 0.08em; text-transform: uppercase; }
        .doc-body { padding: 26px 30px; }
        .grid { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; margin-bottom: 20px; }
        .box { background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 10px; padding: 12px 14px; font-size: 13px; }
        .lbl { font-size: 10px; font-weight: 800; text-transform: uppercase; letter-spacing: 0.08em; color: #64748b; margin-bottom: 4px; }
        .terms { background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 10px; padding: 14px 16px; margin-bottom: 22px; font-size: 13px; }
        .sig-box { border-top: 2px solid #e2e8f0; padding-top: 18px; display: flex; justify-content: space-between; align-items: flex-end; gap: 20px; }
        .sig-img { max-height: 70px; border: 1px solid #cbd5e1; border-radius: 8px; padding: 6px; background: #fff; }
    </style>
</head>
<body>
    <div class="doc">
        <div class="doc-head">
            <div>
                <div style="font-size:11px;letter-spacing:0.12em;text-transform:uppercase;color:#cbd5e1;">Entertainment World • Movie Contract</div>
                <h1 style="margin:6px 0 0;font-size:22px;">${esc(title)}</h1>
            </div>
            <span class="doc-badge">${esc(c.status || c.contractStatus || 'SIGNED')}</span>
        </div>
        <div class="doc-body">
            <div class="grid">
                <div class="box"><div class="lbl">Production Studio</div><strong>${esc(studio)}</strong><div>${esc(project)}</div></div>
                <div class="box"><div class="lbl">Artist / Professional</div><strong>${esc(actor)}</strong><div>Role: ${esc(c.roleName || 'Artist')}</div></div>
                <div class="box"><div class="lbl">Compensation</div><strong>${esc(fmtInr(amount))}</strong><div>${esc(c.paymentTerms || 'Standard terms')}</div></div>
                <div class="box"><div class="lbl">Shoot Schedule</div><strong>${esc(c.shootingDates || 'TBD')}</strong><div>Signed: ${esc(signedAt)}</div></div>
            </div>
            <div class="terms">
                <div class="lbl">Working Conditions &amp; Agreement Terms</div>
                <div>${esc(c.conditions || c.workingConditions || 'Standard Entertainment World artist production agreement terms apply.')}</div>
            </div>
            <div class="sig-box">
                <div>
                    <div class="lbl">Digitally Signed By</div>
                    <div style="font-size:16px;font-weight:800;">${esc(actor)}</div>
                    <div style="font-size:12px;color:#64748b;">Signed on ${esc(signedAt)}</div>
                </div>
                ${sigImg ? `<img src="${esc(sigImg)}" alt="Digital Signature" class="sig-img">` : ''}
            </div>
        </div>
    </div>
</body>
</html>`;
    }

    let lastPreviewHtml = '';
    let lastPreviewFile = 'EntertainmentWorld-Invoice.html';

    function triggerHtmlFileDownload(html, filename) {
        try {
            const blob = new Blob([html], { type: 'text/html;charset=utf-8' });
            const url = URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = url;
            a.download = filename;
            a.style.display = 'none';
            document.body.appendChild(a);
            a.click();
            setTimeout(() => {
                a.remove();
                URL.revokeObjectURL(url);
            }, 1500);
            return true;
        } catch (_) {
            return false;
        }
    }

    function sanitizeFilename(name) {
        return String(name || 'EntertainmentWorld-Invoice')
            .replace(/[^a-zA-Z0-9._-]+/g, '-')
            .replace(/^-+|-+$/g, '') || 'EntertainmentWorld-Invoice';
    }

    function ensurePreviewModal() {
        let wrap = document.getElementById('ew-invoice-preview-modal');
        if (wrap) return wrap;

        wrap = document.createElement('div');
        wrap.id = 'ew-invoice-preview-modal';
        wrap.hidden = true;
        wrap.setAttribute('role', 'dialog');
        wrap.setAttribute('aria-modal', 'true');
        wrap.setAttribute('aria-label', 'Invoice Preview');
        wrap.style.cssText = 'position:fixed;inset:0;z-index:10120;background:rgba(10,3,5,0.80);backdrop-filter:blur(8px);-webkit-backdrop-filter:blur(8px);display:none;align-items:center;justify-content:center;padding:18px;';
        wrap.innerHTML = `
            <div style="width:min(900px,100%);height:min(90vh,860px);display:flex;flex-direction:column;background:rgba(24,9,12,0.96);border:1px solid rgba(255,214,170,0.30);border-top:3px solid #dc2626;border-radius:16px;overflow:hidden;box-shadow:0 28px 72px rgba(0,0,0,0.68);">
                <div style="flex-shrink:0;display:flex;justify-content:space-between;align-items:center;gap:12px;padding:12px 18px;border-bottom:1px solid rgba(255,214,170,0.20);color:#ffffff;">
                    <div style="min-width:0;">
                        <strong id="ew-inv-prev-title" style="font-size:15px;color:#ffffff;display:block;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">Invoice Preview</strong>
                        <span style="font-size:11.5px;color:#fde68a;">Review invoice details below, download a copy, or click Print / Save as PDF</span>
                    </div>
                    <div style="display:flex;align-items:center;gap:8px;flex-shrink:0;flex-wrap:wrap;">
                        <button type="button" id="ew-inv-prev-download" style="padding:7px 14px;border-radius:9px;border:1px solid rgba(110,231,183,0.45);background:rgba(16,185,129,0.20);color:#d1fae5;font-size:12.5px;font-weight:700;cursor:pointer;">⬇ Download Invoice</button>
                        <button type="button" id="ew-inv-prev-print" style="padding:7px 14px;border-radius:9px;border:none;background:#dc2626;color:#ffffff;font-size:12.5px;font-weight:700;cursor:pointer;">🖨️ Print / Save PDF</button>
                        <button type="button" id="ew-inv-prev-close" style="padding:7px 13px;border-radius:9px;border:1px solid rgba(255,214,170,0.32);background:rgba(255,255,255,0.10);color:#fff7ed;font-size:12.5px;font-weight:700;cursor:pointer;">✕ Close</button>
                    </div>
                </div>
                <iframe id="ew-inv-prev-frame" title="Invoice Document" style="flex:1 1 auto;width:100%;height:100%;border:0;background:#ffffff;"></iframe>
            </div>
        `;
        document.body.appendChild(wrap);

        const closeModal = () => {
            wrap.hidden = true;
            wrap.style.display = 'none';
            const frame = document.getElementById('ew-inv-prev-frame');
            if (frame) frame.removeAttribute('srcdoc');
        };

        wrap.querySelector('#ew-inv-prev-close')?.addEventListener('click', closeModal);
        wrap.addEventListener('click', (e) => {
            if (e.target === wrap) closeModal();
        });
        document.addEventListener('keydown', (e) => {
            if (e.key === 'Escape' && !wrap.hidden) closeModal();
        });
        wrap.querySelector('#ew-inv-prev-download')?.addEventListener('click', () => {
            if (lastPreviewHtml) triggerHtmlFileDownload(lastPreviewHtml, lastPreviewFile);
        });
        wrap.querySelector('#ew-inv-prev-print')?.addEventListener('click', () => {
            const frame = document.getElementById('ew-inv-prev-frame');
            if (!frame || !frame.contentWindow) return;
            try {
                frame.contentWindow.focus();
                frame.contentWindow.print();
            } catch (_) {}
        });

        return wrap;
    }

    function printHtmlAsPdf(html, titleLabel = 'Document Preview', filenameHint = 'EntertainmentWorld-Document.html') {
        lastPreviewHtml = html;
        lastPreviewFile = sanitizeFilename(filenameHint) + (String(filenameHint).endsWith('.html') ? '' : '.html');
        const wrap = ensurePreviewModal();
        const titleEl = wrap.querySelector('#ew-inv-prev-title');
        const frame = wrap.querySelector('#ew-inv-prev-frame');
        if (titleEl) titleEl.textContent = titleLabel;
        wrap.hidden = false;
        wrap.style.display = 'flex';
        if (frame) {
            if ('srcdoc' in frame) {
                frame.srcdoc = html;
            } else {
                const doc = frame.contentWindow?.document;
                if (doc) {
                    doc.open();
                    doc.write(html);
                    doc.close();
                }
            }
        }
    }

    function previewInvoicePdf(inv) {
        const no = inv?.invoiceNumber || inv?.reference || inv?.bookingCode || 'Invoice';
        const label = inv?.docTypeLabel || 'Tax Invoice';
        printHtmlAsPdf(buildInvoiceHtml(inv || {}), `${label} — ${no}`, `EW-Invoice-${no}.html`);
    }

    function downloadInvoiceDirect(inv) {
        const no = inv?.invoiceNumber || inv?.reference || inv?.bookingCode || 'Invoice';
        const html = buildInvoiceHtml(inv || {});
        const ok = triggerHtmlFileDownload(html, `${sanitizeFilename(`EW-Invoice-${no}`)}.html`);
        if (!ok) previewInvoicePdf(inv);
        return ok;
    }

    function downloadInvoicePdf(inv) {
        previewInvoicePdf(inv);
    }

    function downloadEventPassPdf(pass) {
        const code = pass?.ticketCode || pass?.bookingCode || 'Event Pass';
        printHtmlAsPdf(buildEventPassHtml(pass || {}), `Event Pass — ${code}`, `EW-EventPass-${code}.html`);
    }

    function downloadSignedContractPdf(contract) {
        const title = contract?.title || contract?.contractTitle || 'Signed Agreement';
        printHtmlAsPdf(buildSignedContractHtml(contract || {}), `Signed Agreement — ${title}`, `EW-Agreement-${title}.html`);
    }

    window.EWInvoicePdf = {
        download: downloadInvoicePdf,
        preview: previewInvoicePdf,
        downloadDirect: downloadInvoiceDirect,
        downloadEventPass: downloadEventPassPdf,
        downloadSignedContract: downloadSignedContractPdf
    };
})();
