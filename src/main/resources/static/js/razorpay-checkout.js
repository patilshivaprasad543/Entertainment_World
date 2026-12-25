/**
 * Reusable Razorpay Standard Checkout Utility for Entertainment World
 * - Dynamically loads https://checkout.razorpay.com/v1/checkout.js
 * - Creates server-side orders via POST /api/payments/create-order
 * - Prefills logged-in user's real name, email, and contact
 * - Verifies cryptographic HMAC-SHA256 signature via POST /api/payments/verify
 * - Handles payment failures, modal dismissal, loading states, and toast alerts
 */
(function (global) {
    'use strict';

    const CHECKOUT_SCRIPT_URL = 'https://checkout.razorpay.com/v1/checkout.js';
    let scriptPromise = null;

    function esc(v) {
        return String(v == null ? '' : v)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function ensureToastContainer() {
        let el = document.getElementById('ew-rzp-toast');
        if (el) return el;
        el = document.createElement('div');
        el.id = 'ew-rzp-toast';
        el.setAttribute('role', 'status');
        el.setAttribute('aria-live', 'polite');
        el.style.cssText = [
            'position:fixed',
            'bottom:22px',
            'right:22px',
            'z-index:999999',
            'max-width:380px',
            'padding:12px 16px',
            'border-radius:12px',
            'font:600 13.5px/1.45 system-ui,-apple-system,Segoe UI,Roboto,sans-serif',
            'color:#fff',
            'box-shadow:0 12px 30px rgba(15,23,42,0.28)',
            'display:none',
            'transition:opacity .2s ease'
        ].join(';');
        document.body.appendChild(el);
        return el;
    }

    function notify(message, type = 'success') {
        const msg = String(message || '').trim();
        if (!msg) return;

        if (global.EW && typeof global.EW.toast === 'function') {
            global.EW.toast(msg, type === 'error' ? 'error' : 'success');
            return;
        }

        const toastEl = ensureToastContainer();
        toastEl.textContent = msg;
        toastEl.style.background = type === 'error'
            ? '#b91c1c'
            : (type === 'info' ? '#1e293b' : '#047857');
        toastEl.style.display = 'block';
        clearTimeout(toastEl._hideTimer);
        toastEl._hideTimer = setTimeout(() => {
            toastEl.style.display = 'none';
        }, 4500);
    }

    function normalizeRazorpayMethodKey(methodRaw) {
        const m = String(methodRaw || 'UPI').trim().toLowerCase();
        if (m.includes('card')) return 'card';
        if (m.includes('net') || m.includes('bank')) return 'netbanking';
        if (m.includes('wallet')) return 'wallet';
        return 'upi';
    }

    function openPaymentMethodModal({ amount, currency = 'INR', description, defaultMethod = 'UPI' }) {
        return new Promise((resolve) => {
            const existing = document.getElementById('ew-rzp-method-overlay');
            if (existing) existing.remove();

            const overlay = document.createElement('div');
            overlay.id = 'ew-rzp-method-overlay';
            overlay.setAttribute('role', 'dialog');
            overlay.setAttribute('aria-modal', 'true');
            overlay.style.cssText = [
                'position:fixed', 'inset:0', 'z-index:999990',
                'background:rgba(15,23,42,0.58)', 'backdrop-filter:blur(4px)',
                'display:flex', 'align-items:center', 'justify-content:center', 'padding:16px'
            ].join(';');

            const formattedAmt = Number(amount || 0).toLocaleString('en-IN', {
                minimumFractionDigits: Number.isInteger(Number(amount || 0)) ? 0 : 2,
                maximumFractionDigits: 2
            });

            if (!document.getElementById('ew-rzp-method-styles')) {
                const st = document.createElement('style');
                st.id = 'ew-rzp-method-styles';
                st.textContent = `
                    #ew-rzp-method-overlay .ew-rzp-card {
                        width: 100%; max-width: 440px;
                        background: #ffffff !important; color: #141219 !important;
                        border-radius: 18px; padding: 22px 24px;
                        border: 1px solid rgba(139, 26, 26, 0.14) !important;
                        box-shadow: 0 24px 60px rgba(15, 23, 42, 0.34);
                        font-family: system-ui, -apple-system, Segoe UI, Roboto, sans-serif;
                    }
                    #ew-rzp-method-overlay .ew-rzp-title { margin: 0; font-size: 1.18rem; font-weight: 800; color: #4a1414 !important; }
                    #ew-rzp-method-overlay .ew-rzp-summary {
                        background: #fdf6ec !important; border: 1px solid rgba(139, 26, 26, 0.16) !important;
                        border-radius: 12px; padding: 12px 14px; margin-bottom: 14px;
                    }
                    #ew-rzp-method-overlay .ew-rzp-desc { font-size: 0.85rem; color: #5c3a37 !important; }
                    #ew-rzp-method-overlay .ew-rzp-amt { margin-top: 4px; font-size: 1.35rem; font-weight: 900; color: #8b1a1a !important; }
                    #ew-rzp-method-overlay .ew-rzp-label { display: block; font-size: 0.82rem; font-weight: 700; color: #3d2422 !important; margin-bottom: 6px; }
                    #ew-rzp-method-overlay .ew-rzp-select {
                        width: 100%; padding: 10px 12px; border: 1px solid #cbd5e1 !important;
                        border-radius: 10px; font-size: 0.94rem;
                        background: #ffffff !important; color: #141219 !important; margin-bottom: 14px;
                    }
                    #ew-rzp-method-overlay .ew-rzp-hint { margin: 0 0 14px; font-size: 0.78rem; color: #6e5250 !important; }
                    #ew-rzp-method-overlay .ew-rzp-btn-x {
                        border: 1px solid #e2e8f0 !important; background: #fffdf9 !important; color: #4a1414 !important;
                        border-radius: 8px; padding: 4px 10px; cursor: pointer; font-size: 14px; font-weight: 700;
                    }
                    #ew-rzp-method-overlay .ew-rzp-btn-cancel {
                        padding: 10px 16px; border-radius: 10px; border: 1px solid #cbd5e1 !important;
                        background: #ffffff !important; color: #334155 !important; font-weight: 700; cursor: pointer;
                    }
                    #ew-rzp-method-overlay .ew-rzp-btn-go {
                        padding: 10px 18px; border-radius: 10px; border: none;
                        background: #8b1a1a !important; color: #ffffff !important; font-weight: 700; cursor: pointer;
                    }
                `;
                document.head.appendChild(st);
            }

            overlay.innerHTML = `
                <div class="ew-rzp-card">
                    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
                        <h3 class="ew-rzp-title">Select Payment Type</h3>
                        <button type="button" id="ew-rzp-m-close" class="ew-rzp-btn-x" aria-label="Close">✕</button>
                    </div>
                    <div class="ew-rzp-summary">
                        <div class="ew-rzp-desc">${esc(description || 'Entertainment World Payment')}</div>
                        <div class="ew-rzp-amt">${esc(currency)} ₹${esc(formattedAmt)}</div>
                    </div>
                    <label for="ew-rzp-method-select" class="ew-rzp-label">Choose Payment Method before Razorpay Checkout</label>
                    <select id="ew-rzp-method-select" class="ew-rzp-select">
                        <option value="UPI">UPI (GPay / PhonePe / Paytm)</option>
                        <option value="Card">Credit / Debit Card</option>
                        <option value="NetBanking">NetBanking</option>
                        <option value="Wallet">Wallets (Paytm / Amazon Pay / PhonePe)</option>
                    </select>
                    <p class="ew-rzp-hint">Powered by Razorpay Standard Checkout with HMAC-SHA256 verification.</p>
                    <div style="display:flex;justify-content:flex-end;gap:10px;">
                        <button type="button" id="ew-rzp-m-cancel" class="ew-rzp-btn-cancel">Cancel</button>
                        <button type="button" id="ew-rzp-m-go" class="ew-rzp-btn-go">Proceed to Razorpay →</button>
                    </div>
                </div>
            `;
            document.body.appendChild(overlay);

            const selectEl = overlay.querySelector('#ew-rzp-method-select');
            if (defaultMethod && Array.from(selectEl.options).some(o => o.value === defaultMethod)) {
                selectEl.value = defaultMethod;
            }

            const cleanup = (val) => {
                overlay.remove();
                resolve(val);
            };
            overlay.querySelector('#ew-rzp-m-close').addEventListener('click', () => cleanup(null));
            overlay.querySelector('#ew-rzp-m-cancel').addEventListener('click', () => cleanup(null));
            overlay.querySelector('#ew-rzp-m-go').addEventListener('click', () => cleanup(selectEl.value));
            overlay.addEventListener('click', (ev) => {
                if (ev.target === overlay) cleanup(null);
            });
        });
    }

    function loadCheckoutScript() {
        if (global.Razorpay) {
            return Promise.resolve(global.Razorpay);
        }
        if (scriptPromise) {
            return scriptPromise;
        }
        scriptPromise = new Promise((resolve, reject) => {
            const existing = document.querySelector(`script[src="${CHECKOUT_SCRIPT_URL}"]`);
            if (existing && global.Razorpay) {
                resolve(global.Razorpay);
                return;
            }
            const script = existing || document.createElement('script');
            script.src = CHECKOUT_SCRIPT_URL;
            script.async = true;
            script.onload = () => {
                if (global.Razorpay) {
                    resolve(global.Razorpay);
                } else {
                    scriptPromise = null;
                    reject(new Error('Razorpay Checkout SDK initialized incorrectly.'));
                }
            };
            script.onerror = () => {
                scriptPromise = null;
                reject(new Error('Unable to load Razorpay Checkout script. Check your internet connection.'));
            };
            if (!existing) {
                document.head.appendChild(script);
            }
        });
        return scriptPromise;
    }

    async function resolveUserPrefill(override = {}, portalRole = '') {
        const out = {
            name: override.name || '',
            email: override.email || '',
            contact: override.contact || ''
        };
        if (out.name && out.email) {
            return out;
        }

        try {
            if (global.EWAuth && typeof global.EWAuth.getReadySession === 'function') {
                const u = await global.EWAuth.getReadySession().catch(() => null);
                if (u) {
                    out.name = out.name || u.fullName || u.organizationName || '';
                    out.email = out.email || u.email || '';
                    out.contact = out.contact || u.phone || '';
                }
            }
        } catch (_) {
        }

        if (!out.email || !out.name) {
            try {
                const rawActive = sessionStorage.getItem('ew_active_user') || localStorage.getItem('ew_active_user');
                if (rawActive) {
                    const u = JSON.parse(rawActive);
                    out.name = out.name || u.fullName || u.brandName || u.organizationName || '';
                    out.email = out.email || u.email || '';
                    out.contact = out.contact || u.phone || '';
                }
            } catch (_) {
            }
        }

        if (!out.email) {
            try {
                const sessHeaders = portalRole ? { 'X-EW-Portal-Role': portalRole } : {};
                const res = await fetch('/api/auth/session', { credentials: 'same-origin', headers: sessHeaders });
                if (res.ok) {
                    const u = await res.json();
                    out.name = out.name || u.fullName || u.organizationName || '';
                    out.email = out.email || u.email || '';
                    out.contact = out.contact || u.phone || '';
                }
            } catch (_) {
            }
        }

        return out;
    }

    async function postJson(url, payload, extraHeaders = {}) {
        const headers = Object.assign({ 'Content-Type': 'application/json' }, extraHeaders || {});
        try {
            const brandJwt = sessionStorage.getItem('ew_brand_jwt');
            if (brandJwt) headers['Authorization'] = 'Bearer ' + brandJwt;
        } catch (_) {}
        const res = await fetch(url, {
            method: 'POST',
            credentials: 'same-origin',
            headers,
            body: JSON.stringify(payload || {})
        });
        const text = await res.text();
        let data = {};
        try {
            data = text ? JSON.parse(text) : {};
        } catch (_) {
            data = { message: text };
        }
        if (!res.ok) {
            throw new Error(data.message || data.error || data.detail || `Payment request failed (${res.status})`);
        }
        return data;
    }

    function setButtonBusy(btn, busy, busyLabel) {
        if (!btn || btn === document.body || btn === document.documentElement || btn.tagName === 'BODY' || btn.tagName === 'HTML') return;
        if (busy) {
            if (btn.dataset.rzpOrigText == null) {
                btn.dataset.rzpOrigText = btn.textContent;
            }
            btn.dataset.rzpOrigDisabled = String(!!btn.disabled);
            btn.disabled = true;
            if (busyLabel) btn.textContent = busyLabel;
        } else {
            btn.disabled = btn.dataset.rzpOrigDisabled === 'true';
            if (btn.dataset.rzpOrigText != null) {
                btn.textContent = btn.dataset.rzpOrigText;
            }
            delete btn.dataset.rzpOrigText;
            delete btn.dataset.rzpOrigDisabled;
        }
    }

    async function checkout(options = {}) {
        const btn = options.buttonEl || null;
        const onLoading = typeof options.onLoadingChange === 'function' ? options.onLoadingChange : () => {};
        const notifyLoading = (busy, label) => {
            setButtonBusy(btn, busy, label || options.loadingText || 'Processing Payment...');
            onLoading(busy, label || '');
        };

        let selectedMethod = options.paymentMethod || (options.metadata && options.metadata.paymentMethod) || '';
        if (!selectedMethod && options.showMethodPicker !== false) {
            selectedMethod = await openPaymentMethodModal({
                amount: options.amount,
                currency: options.currency || 'INR',
                description: options.description,
                defaultMethod: 'UPI'
            });
            if (!selectedMethod) {
                notify('Payment cancelled. No charge was made.', 'info');
                const cancelErr = new Error('Payment cancelled by user.');
                cancelErr.cancelled = true;
                throw cancelErr;
            }
        }
        selectedMethod = selectedMethod || 'UPI';

        let createdOrderId = null;
        let settled = false;

        const portalHeaders = options.portalRole ? { 'X-EW-Portal-Role': String(options.portalRole).trim().toUpperCase() } : {};
        try {
            notifyLoading(true, 'Creating Razorpay Order...');
            const reqMetadata = Object.assign({}, options.metadata || {}, { paymentMethod: selectedMethod });
            const [userPrefill, RazorpayCtor, order] = await Promise.all([
                resolveUserPrefill(options.prefill || {}, options.portalRole || ''),
                loadCheckoutScript(),
                postJson('/api/payments/create-order', {
                    amount: options.amount,
                    currency: options.currency || 'INR',
                    receipt: options.receipt || undefined,
                    metadata: reqMetadata
                }, portalHeaders)
            ]);

            createdOrderId = order.orderId;
            const mergedPrefill = {
                name: (options.prefill && options.prefill.name) || (order.prefill && order.prefill.name) || userPrefill.name || '',
                email: (options.prefill && options.prefill.email) || (order.prefill && order.prefill.email) || userPrefill.email || '',
                contact: (options.prefill && options.prefill.contact) || (order.prefill && order.prefill.contact) || userPrefill.contact || '',
                method: normalizeRazorpayMethodKey(selectedMethod)
            };

            notifyLoading(true, 'Complete Payment in Razorpay...');

            return await new Promise((resolve, reject) => {
                const rzp = new RazorpayCtor({
                    key: order.keyId,
                    amount: order.amount,
                    currency: order.currency || 'INR',
                    name: options.merchantName || 'Entertainment World',
                    description: options.description || 'Verified Platform Payment',
                    order_id: order.orderId,
                    prefill: mergedPrefill,
                    notes: {
                        internalTxnRef: order.internalTxnRef || '',
                        moduleType: order.moduleType || 'GENERAL'
                    },
                    theme: { color: '#be123c' },
                    modal: {
                        escape: true,
                        confirm_close: true,
                        ondismiss: () => {
                            if (settled) return;
                            settled = true;
                            notifyLoading(false);
                            notify('Payment modal dismissed. No charge was verified.', 'info');
                            postJson('/api/payments/failure', {
                                razorpay_order_id: createdOrderId,
                                reason: 'Checkout modal closed by user before completion.'
                            }, portalHeaders).catch(() => {});
                            if (typeof options.onDismiss === 'function') {
                                options.onDismiss(order);
                            }
                            const cancelErr = new Error('Payment cancelled by user.');
                            cancelErr.cancelled = true;
                            reject(cancelErr);
                        }
                    },
                    handler: async (response) => {
                        if (settled) return;
                        settled = true;
                        notifyLoading(true, 'Verifying Payment Signature...');
                        try {
                            const verifyRes = await postJson('/api/payments/verify', {
                                razorpay_order_id: response.razorpay_order_id,
                                razorpay_payment_id: response.razorpay_payment_id,
                                razorpay_signature: response.razorpay_signature
                            }, portalHeaders);
                            if (!verifyRes || !verifyRes.verified) {
                                throw new Error((verifyRes && verifyRes.message) || 'Payment signature verification failed.');
                            }
                            notifyLoading(false);
                            notify(`Payment verified (${verifyRes.paymentId}).`, 'success');
                            if (typeof options.onSuccess === 'function') {
                                await options.onSuccess(verifyRes);
                            }
                            if (typeof options.onVerified === 'function') {
                                await options.onVerified(verifyRes);
                            }
                            resolve(verifyRes);
                        } catch (verifyErr) {
                            notifyLoading(false);
                            notify(verifyErr.message || 'Payment verification failed.', 'error');
                            if (typeof options.onFailure === 'function') {
                                options.onFailure(verifyErr);
                            }
                            reject(verifyErr);
                        }
                    }
                });

                rzp.on('payment.failed', (failResp) => {
                    if (settled) return;
                    settled = true;
                    notifyLoading(false);
                    const errMeta = (failResp && failResp.error) || {};
                    const reason = errMeta.description || errMeta.reason || 'Razorpay payment failed.';
                    notify(`Payment failed: ${reason}`, 'error');
                    postJson('/api/payments/failure', {
                        razorpay_order_id: (errMeta.metadata && errMeta.metadata.order_id) || createdOrderId,
                        razorpay_payment_id: (errMeta.metadata && errMeta.metadata.payment_id) || '',
                        reason
                    }, portalHeaders).catch(() => {});
                    const err = new Error(reason);
                    err.failed = true;
                    err.details = errMeta;
                    if (typeof options.onFailure === 'function') {
                        options.onFailure(err);
                    }
                    reject(err);
                });

                rzp.open();
            });
        } catch (err) {
            notifyLoading(false);
            if (!err || !err.cancelled) {
                notify((err && err.message) || 'Unable to start Razorpay checkout.', 'error');
                if (typeof options.onFailure === 'function') {
                    options.onFailure(err);
                }
            }
            throw err;
        }
    }

    async function listMyTransactions() {
        const res = await fetch('/api/payments/my', { credentials: 'same-origin' });
        if (!res.ok) {
            throw new Error(`Unable to load Razorpay history (${res.status})`);
        }
        return res.json();
    }

    async function renderHistoryPanel(containerOrSelector, title = 'Razorpay Verified Payments') {
        const container = typeof containerOrSelector === 'string'
            ? document.querySelector(containerOrSelector)
            : containerOrSelector;
        if (!container) return;
        try {
            const rows = await listMyTransactions();
            container.innerHTML = `
                <div style="background:#fff;border:1px solid #e7e2d9;border-radius:14px;padding:16px;margin-top:16px;">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-bottom:10px;flex-wrap:wrap;">
                        <h3 style="margin:0;font-size:1rem;">${esc(title)} (${rows.length})</h3>
                        <span style="font-size:0.75rem;font-weight:700;color:#047857;background:#d1fae5;padding:3px 10px;border-radius:999px;">HMAC-SHA256 Verified</span>
                    </div>
                    <div style="overflow-x:auto;">
                        <table style="width:100%;border-collapse:collapse;font-size:0.84rem;">
                            <thead>
                                <tr style="text-align:left;border-bottom:1px solid #e7e2d9;color:#5c5966;">
                                    <th style="padding:8px;">Ref</th>
                                    <th style="padding:8px;">Module</th>
                                    <th style="padding:8px;">Razorpay Order / Payment</th>
                                    <th style="padding:8px;">Amount</th>
                                    <th style="padding:8px;">Status</th>
                                    <th style="padding:8px;">Invoice</th>
                                </tr>
                            </thead>
                            <tbody>
                                ${rows.length ? rows.map((r, idx) => `
                                    <tr style="border-bottom:1px solid #f3f0ea;">
                                        <td style="padding:8px;"><strong>${esc(r.internalTxnRef)}</strong></td>
                                        <td style="padding:8px;">${esc(r.moduleType)}</td>
                                        <td style="padding:8px;font-family:monospace;font-size:0.78rem;">
                                            <div>${esc(r.razorpayOrderId)}</div>
                                            ${r.razorpayPaymentId ? `<div style="color:#047857;">${esc(r.razorpayPaymentId)}</div>` : ''}
                                        </td>
                                        <td style="padding:8px;"><strong>₹${Number(r.amountInr || 0).toLocaleString('en-IN')}</strong></td>
                                        <td style="padding:8px;"><span style="padding:2px 8px;border-radius:999px;font-weight:700;font-size:0.72rem;background:${r.status === 'PAID' ? '#d1fae5;color:#065f46' : (r.status === 'CREATED' ? '#fef3c7;color:#92400e' : '#fee2e2;color:#991b1b')};">${esc(r.status)}</span></td>
                                        <td style="padding:8px;"><button type="button" data-rzp-dl-inv="${idx}" style="padding:4px 10px;border-radius:8px;border:1px solid #cbd5e1;background:#fff;color:#0f172a;font-size:0.75rem;font-weight:700;cursor:pointer;">⬇ Invoice</button></td>
                                    </tr>
                                `).join('') : '<tr><td colspan="6" style="padding:12px;text-align:center;color:#64748b;">No Razorpay transactions recorded yet.</td></tr>'}
                            </tbody>
                        </table>
                    </div>
                </div>`;
            container.querySelectorAll('[data-rzp-dl-inv]').forEach((btn) => {
                btn.addEventListener('click', async () => {
                    const r = rows[Number(btn.dataset.rzpDlInv)];
                    if (!r || !global.EWInvoicePdf) return;
                    const prefill = await resolveUserPrefill().catch(() => ({}));
                    global.EWInvoicePdf.download({
                        invoiceNumber: `INV-${r.internalTxnRef || r.id}`,
                        description: r.description || `${String(r.moduleType || 'Platform').replace(/_/g, ' ')} Payment`,
                        moduleType: r.moduleType || 'RAZORPAY',
                        billingCycle: 'RAZORPAY',
                        amountPaid: Number(r.amountInr || 0),
                        totalPaid: Number(r.amountInr || 0),
                        status: r.status || 'PAID',
                        paymentReference: r.razorpayPaymentId || r.razorpayOrderId || r.internalTxnRef,
                        createdAt: r.createdAt || new Date().toISOString().slice(0, 10),
                        customerName: prefill.name || 'Entertainment World Member',
                        customerEmail: prefill.email || ''
                    });
                });
            });
        } catch (err) {
            container.innerHTML = `<p style="color:#64748b;font-size:0.84rem;">${esc(err.message)}</p>`;
        }
    }

    global.EWRazorpay = {
        loadCheckoutScript,
        checkout,
        resolveUserPrefill,
        listMyTransactions,
        renderHistoryPanel,
        notify
    };
})(window);
