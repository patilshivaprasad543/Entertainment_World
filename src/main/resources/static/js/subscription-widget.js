(() => {
    const subRoot = document.getElementById('ew-subscription-root');
    const socialRoot = document.getElementById('ew-social-root');
    if (!subRoot && !socialRoot) return;

    let billingCycle = 'MONTHLY';
    let activeChatUserId = null;

    async function api(url, options = {}) {
        const res = await fetch(url, Object.assign({ credentials: 'same-origin', cache: 'no-store' }, options));
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Request failed (${res.status})`);
        }
        return res.json();
    }

    async function assertWidgetSessionRole(expectedRole) {
        if (!expectedRole) return;
        const sRes = await fetch('/api/auth/session', { credentials: 'same-origin', cache: 'no-store' });
        if (!sRes.ok) {
            throw new Error('Your login session expired. Please sign in again.');
        }
        const sData = await sRes.json().catch(() => null);
        const actual = String(sData?.role || '').toUpperCase();
        const exp = String(expectedRole || '').toUpperCase();
        const actualEff = actual === 'INFLUENCER' ? 'ACTOR' : actual;
        const expEff = exp === 'INFLUENCER' ? 'ACTOR' : exp;
        if (actual && exp && actualEff !== expEff) {
            throw new Error(`Your browser session switched to ${sData?.displayName || actual} in another tab. Refresh or sign in to this dashboard again (use an Incognito/separate profile for two roles at once).`);
        }
    }

    function esc(t) {
        const d = document.createElement('div');
        d.textContent = t ?? '';
        return d.innerHTML;
    }

    // ==================== MY SUBSCRIPTION ====================
    async function loadSubscriptions() {
        if (!subRoot) return;
        try {
            const data = await api('/api/subscriptions/my', { cache: 'no-store' });
            const active = data.activeSubscription;
            const plans = data.availablePlans || [];
            const history = data.history || [];
            const fmtLimit = (v) => {
                const n = Number(v);
                if (v === null || v === undefined || !Number.isFinite(n)) return '—';
                if (n < 0 || n >= 999999) return 'Unlimited';
                return n === 0 ? 'Locked (0)' : String(n);
            };
            const actFeats = Array.isArray(active?.features) ? active.features : [];

            subRoot.innerHTML = `
                <section class="panel-card" style="margin-top:1.5rem;">
                    <div class="panel-header">
                        <div>
                            <span class="module-tag">${esc(data.roleDisplayName)}</span>
                            <h2>My Subscription</h2>
                        </div>
                        <div class="btn-row" style="flex-wrap:wrap;gap:6px;">
                            <button type="button" id="ew-sub-m" class="btn-sm ${billingCycle === 'MONTHLY' ? 'btn-primary' : 'btn-secondary'}">Monthly</button>
                            <button type="button" id="ew-sub-q" class="btn-sm ${billingCycle === 'QUARTERLY' ? 'btn-primary' : 'btn-secondary'}">3 Months (5% OFF)</button>
                            <button type="button" id="ew-sub-h" class="btn-sm ${billingCycle === 'HALF_YEARLY' ? 'btn-primary' : 'btn-secondary'}">6 Months (10% OFF)</button>
                            <button type="button" id="ew-sub-a" class="btn-sm ${billingCycle === 'ANNUAL' ? 'btn-primary' : 'btn-secondary'}">Yearly (20% OFF)</button>
                        </div>
                    </div>
                    <div id="ew-sub-banner" class="status-banner" hidden></div>
                    ${active ? `
                        <div class="verification-item" style="margin-bottom:1rem;">
                            <div class="verification-meta">
                                <h3>Current Plan: ${esc(active.planName)} <span class="pill pill-APPROVED">${esc(active.tier)}</span></h3>
                                <p>Status: <strong>${esc(active.status)}</strong> &bull; Cycle: ${esc(active.billingCycle)} &bull; Valid until: ${esc(active.endDate)}</p>
                                <p>Limits: ${fmtLimit(active.usageLimit)} active items &bull; ${fmtLimit(active.teamAccountsLimit)} team accounts &bull; Invoice: ${esc(active.invoiceNumber)}</p>
                                ${actFeats.length ? `<ul style="margin:0.45rem 0 0;padding-left:1.1rem;font-size:0.82rem;color:#374151;display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:2px 14px;">${actFeats.map((f) => `<li>${esc(f)}</li>`).join('')}</ul>` : ''}
                            </div>
                            ${data.role !== 'VENDOR' && active.tier !== 'FREE' ? '<button type="button" id="ew-sub-cancel" class="btn-sm btn-danger">Cancel Plan</button>' : ''}
                        </div>
                    ` : ''}
                    <div class="dashboard-grid" id="ew-sub-plans-grid"></div>
                    <div style="margin-top:1.25rem;">
                        <h3 style="margin:0 0 0.65rem;">Subscription Billing History</h3>
                        <div class="table-wrap">
                            <table class="data-table">
                                <thead><tr><th>Invoice</th><th>Plan</th><th>Cycle</th><th>Total (incl. GST)</th><th>Status</th><th>Valid Until</th><th>PDF</th></tr></thead>
                                <tbody>
                                    ${history.length ? history.map((h, idx) => `
                                        <tr>
                                            <td><strong>${esc(h.invoiceNumber)}</strong></td>
                                            <td>${esc(h.planName)} (${esc(h.tier)})</td>
                                            <td>${esc(h.billingCycle)}</td>
                                            <td>₹${Number(h.totalPaid || 0).toLocaleString('en-IN')}</td>
                                            <td><span class="pill pill-${h.status === 'ACTIVE' ? 'APPROVED' : 'CANCELLED'}">${esc(h.status)}</span></td>
                                            <td>${esc(h.endDate)}</td>
                                            <td><button type="button" class="btn-sm btn-secondary ew-sub-inv-pdf" data-idx="${idx}">Download PDF</button></td>
                                        </tr>
                                    `).join('') : '<tr><td colspan="7">No subscription history yet.</td></tr>'}
                                </tbody>
                            </table>
                        </div>
                    </div>
                    <div id="ew-sub-rzp-history"></div>
                </section>
            `;

            if (window.EWRazorpay) {
                window.EWRazorpay.renderHistoryPanel(subRoot.querySelector('#ew-sub-rzp-history'), 'Razorpay Payment Receipts');
            }

            subRoot.querySelectorAll('.ew-sub-inv-pdf').forEach((btn) => {
                btn.addEventListener('click', () => {
                    const h = history[Number(btn.dataset.idx)];
                    if (!h || !window.EWInvoicePdf) return;
                    window.EWInvoicePdf.download({
                        ...h,
                        customerRole: data.roleDisplayName || data.role || ''
                    });
                });
            });

            const cycleSuffixMap = { MONTHLY: 'mo', QUARTERLY: '3 mo', HALF_YEARLY: '6 mo', ANNUAL: 'yr' };
            const cyclePrice = (p) => {
                const m = Number(p.monthlyPrice || 0);
                if (billingCycle === 'QUARTERLY') return Number(p.quarterlyPrice ?? (m * 3 * 0.95).toFixed(2));
                if (billingCycle === 'HALF_YEARLY') return Number(p.halfYearlyPrice ?? (m * 6 * 0.90).toFixed(2));
                if (billingCycle === 'ANNUAL') return Number(p.annualPrice ?? (m * 12 * 0.80).toFixed(2));
                return m;
            };
            const grid = subRoot.querySelector('#ew-sub-plans-grid');
            plans.forEach((p) => {
                const isCurrent = active && active.planId === p.id && active.status === 'ACTIVE' && String(active.billingCycle || 'MONTHLY').toUpperCase() === billingCycle;
                const price = cyclePrice(p);
                const taxPct = Number(p.taxPercent != null ? p.taxPercent : 18);
                const totalInclGst = Number((price * (1 + taxPct / 100)).toFixed(2));
                const card = document.createElement('article');
                card.className = 'studio-work-card';
                if (isCurrent) card.style.borderColor = '#22c55e';
                card.innerHTML = `
                    <span class="module-tag">${esc(p.tier)}</span>
                    <h3>${esc(p.planName)}</h3>
                    <p style="font-size:1.35rem; font-weight:800; color:#141219;">₹${price.toLocaleString('en-IN', { minimumFractionDigits: price % 1 ? 2 : 0, maximumFractionDigits: 2 })} <small style="font-size:0.8rem; color:#5c5966;">/${cycleSuffixMap[billingCycle] || 'mo'}${price > 0 && taxPct > 0 ? ' + GST' : ''}</small></p>
                    <p><small>Limit: ${fmtLimit(p.usageLimit)} | Team: ${fmtLimit(p.teamAccountsLimit)}${p.wishlistLimit !== null && p.wishlistLimit !== undefined ? ` | Wishlist: ${fmtLimit(p.wishlistLimit)}` : ''}${p.aiPracticeLimit !== null && p.aiPracticeLimit !== undefined ? ` | AI: ${fmtLimit(p.aiPracticeLimit)}/mo` : ''}</small></p>
                    <ul style="margin:0.4rem 0; padding-left:1rem; font-size:0.82rem; color:#4b4754;">
                        ${(p.features || []).map((f) => `<li>${esc(f)}</li>`).join('')}
                    </ul>
                `;
                const btn = document.createElement('button');
                btn.type = 'button';
                btn.className = `btn-sm ${isCurrent ? 'btn-secondary' : 'btn-primary'}`;
                btn.disabled = isCurrent;
                btn.textContent = isCurrent
                    ? 'Current Active Plan'
                    : (price > 0 ? `Pay ₹${totalInclGst.toLocaleString('en-IN')} via Razorpay` : `Activate ${p.tier}`);
                btn.addEventListener('click', async () => {
                    const banner = subRoot.querySelector('#ew-sub-banner');
                    try {
                        await assertWidgetSessionRole(data.role);
                        let activated;
                        if (totalInclGst > 0) {
                            if (!window.EWRazorpay) {
                                throw new Error('Razorpay Checkout utility is not loaded.');
                            }
                            const verifyRes = await window.EWRazorpay.checkout({
                                amount: totalInclGst,
                                currency: 'INR',
                                receipt: `sub_${p.id}_${billingCycle}`,
                                description: `${p.planName} (${billingCycle} incl. GST)`,
                                buttonEl: btn,
                                metadata: {
                                    moduleType: 'SUBSCRIPTION',
                                    planId: p.id,
                                    billingCycle
                                }
                            });
                            activated = verifyRes.fulfillmentResult || { planName: p.planName, invoiceNumber: verifyRes.paymentId };
                        } else {
                            activated = await api('/api/subscriptions/subscribe', {
                                method: 'POST',
                                headers: { 'Content-Type': 'application/json' },
                                body: JSON.stringify({ planId: p.id, billingCycle })
                            });
                        }
                        await loadSubscriptions();
                        window.dispatchEvent(new CustomEvent('ew:subscription-changed', { detail: activated }));
                        const b2 = subRoot.querySelector('#ew-sub-banner');
                        if (b2) {
                            b2.textContent = `Activated ${activated.planName || p.planName} (${activated.invoiceNumber || 'Paid'})!`;
                            b2.className = 'status-banner success';
                            b2.hidden = false;
                        }
                    } catch (err) {
                        if (err && err.cancelled) return;
                        if (banner) {
                            banner.textContent = err.message;
                            banner.className = 'status-banner error';
                            banner.hidden = false;
                        }
                    }
                });
                card.appendChild(btn);
                grid.appendChild(card);
            });

            subRoot.querySelector('#ew-sub-m')?.addEventListener('click', () => { billingCycle = 'MONTHLY'; loadSubscriptions(); });
            subRoot.querySelector('#ew-sub-q')?.addEventListener('click', () => { billingCycle = 'QUARTERLY'; loadSubscriptions(); });
            subRoot.querySelector('#ew-sub-h')?.addEventListener('click', () => { billingCycle = 'HALF_YEARLY'; loadSubscriptions(); });
            subRoot.querySelector('#ew-sub-a')?.addEventListener('click', () => { billingCycle = 'ANNUAL'; loadSubscriptions(); });
            subRoot.querySelector('#ew-sub-cancel')?.addEventListener('click', async () => {
                const banner = subRoot.querySelector('#ew-sub-banner');
                try {
                    await assertWidgetSessionRole(data.role);
                    await api('/api/subscriptions/cancel', { method: 'POST' });
                    await loadSubscriptions();
                    window.dispatchEvent(new CustomEvent('ew:subscription-changed', { detail: { cancelled: true } }));
                } catch (err) {
                    if (banner) {
                        banner.textContent = err.message;
                        banner.className = 'status-banner error';
                        banner.hidden = false;
                    }
                }
            });
            document.addEventListener('click', (e) => {
                const trigger = e.target.closest?.('[data-section="subscription"], [data-tab="subscription"], [data-view="subscription"], [data-page="subscription"]');
                if (trigger && subRoot) setTimeout(loadSubscriptions, 60);
            });
        } catch (err) {
            subRoot.innerHTML = `<section class="panel-card"><p class="brand-subtitle">${esc(err.message)}</p></section>`;
        }
    }

    // ==================== SOCIAL, CHAT, WISHLIST, SUPPORT ====================
    async function loadSocial() {
        if (!socialRoot) return;
        try {
            const [directory, wishlist, tickets] = await Promise.all([
                api('/api/platform/directory'),
                api('/api/platform/wishlist'),
                api('/api/platform/support')
            ]);

            socialRoot.innerHTML = `
                <section class="panel-card" style="margin-top:1.5rem;">
                    <div class="panel-header"><h2>Network, Chat, Wishlist &amp; Support</h2></div>
                    <div class="dashboard-grid">
                        <div class="studio-work-card">
                            <h3>Followers &amp; Directory</h3>
                            <div id="ew-dir-list" style="display:flex; flex-direction:column; gap:0.55rem; max-height:260px; overflow-y:auto;"></div>
                        </div>
                        <div class="studio-work-card">
                            <h3 id="ew-chat-heading">Shared Chat</h3>
                            <div id="ew-chat-box" style="min-height:140px; max-height:200px; overflow-y:auto; background:#faf8f5; border:1px solid #e7e2d9; border-radius:10px; padding:0.65rem; font-size:0.84rem; color:#141219;">
                                <p class="brand-subtitle">Select a user from Directory to start chatting.</p>
                            </div>
                            <form id="ew-chat-form" class="btn-row" style="margin-top:0.5rem;">
                                <input type="text" id="ew-chat-input" placeholder="Type message..." style="flex:1; padding:0.45rem 0.65rem; border-radius:8px; border:1px solid #d6d0c4; background:#fdfcfa; color:#141219;">
                                <button type="submit" class="btn-sm btn-primary">Send</button>
                            </form>
                        </div>
                        <div class="studio-work-card">
                            <h3>Saved Wishlist (${wishlist.length})</h3>
                            <div id="ew-wish-list" style="display:flex; flex-direction:column; gap:0.45rem; max-height:240px; overflow-y:auto;"></div>
                        </div>
                    </div>

                    <div style="margin-top:1.25rem; border-top:1px solid #e7e2d9; padding-top:1rem;">
                        <h3 style="margin:0 0 0.65rem;">Help &amp; Support Tickets</h3>
                        <form id="ew-ticket-form" class="form-grid" style="margin-bottom:0.85rem;">
                            <div class="field-group">
                                <label for="ew-tkt-sub">Subject</label>
                                <input type="text" id="ew-tkt-sub" placeholder="Issue or question" required>
                            </div>
                            <div class="field-group">
                                <label for="ew-tkt-desc">Description</label>
                                <input type="text" id="ew-tkt-desc" placeholder="Describe your issue" required>
                            </div>
                            <div style="display:flex; align-items:flex-end;">
                                <button type="submit" class="btn-sm btn-primary">Submit Ticket</button>
                            </div>
                        </form>
                        <div id="ew-ticket-list" style="font-size:0.84rem; color:#4b4754;">
                            ${tickets.length ? tickets.map((t) => `<p><strong>#${t.id} ${esc(t.subject)}</strong> <span class="pill pill-${t.status === 'RESOLVED' ? 'APPROVED' : 'PENDING'}">${esc(t.status)}</span> — ${esc(t.description)} ${t.adminResponse ? `<em>(Admin: ${esc(t.adminResponse)})</em>` : ''}</p>`).join('') : '<p class="brand-subtitle">No support tickets submitted.</p>'}
                        </div>
                    </div>
                </section>
            `;

            const dirEl = socialRoot.querySelector('#ew-dir-list');
            directory.forEach((u) => {
                const row = document.createElement('div');
                row.style.cssText = 'display:flex; justify-content:space-between; align-items:center; gap:0.5rem; padding:0.45rem; border-radius:8px; background:rgba(255,255,255,0.04);';
                row.innerHTML = `
                    <div style="font-size:0.82rem;">
                        <strong>${esc(u.organizationName || u.fullName)}</strong><br>
                        <small style="color:#9aa3bd;">${esc(u.roleDisplayName)} &bull; ${u.followersCount} followers</small>
                    </div>
                    <div class="btn-row"></div>
                `;
                const btns = row.querySelector('.btn-row');
                const fBtn = document.createElement('button');
                fBtn.type = 'button';
                fBtn.className = `btn-sm ${u.following ? 'btn-secondary' : 'btn-primary'}`;
                fBtn.textContent = u.following ? 'Unfollow' : 'Follow';
                fBtn.addEventListener('click', async () => {
                    await api(`/api/platform/follow/${u.id}`, { method: u.following ? 'DELETE' : 'POST' });
                    loadSocial();
                });
                const cBtn = document.createElement('button');
                cBtn.type = 'button';
                cBtn.className = 'btn-sm btn-secondary';
                cBtn.textContent = 'Chat';
                cBtn.addEventListener('click', () => openChat(u.id, u.organizationName || u.fullName));
                btns.appendChild(fBtn);
                btns.appendChild(cBtn);
                dirEl.appendChild(row);
            });

            const wishEl = socialRoot.querySelector('#ew-wish-list');
            if (!wishlist.length) {
                wishEl.innerHTML = '<p class="brand-subtitle">No saved items yet.</p>';
            } else {
                wishlist.forEach((w) => {
                    const row = document.createElement('div');
                    row.style.cssText = 'display:flex; justify-content:space-between; align-items:center; gap:0.5rem; padding:0.45rem; border-radius:8px; background:rgba(255,255,255,0.04); font-size:0.82rem;';
                    row.innerHTML = `<span><strong>${esc(w.title)}</strong> <small>(${esc(w.itemType)})</small></span>`;
                    const rm = document.createElement('button');
                    rm.type = 'button';
                    rm.className = 'btn-sm btn-danger';
                    rm.textContent = 'Remove';
                    rm.addEventListener('click', async () => {
                        await api(`/api/platform/wishlist/${w.id}`, { method: 'DELETE' });
                        loadSocial();
                    });
                    row.appendChild(rm);
                    wishEl.appendChild(row);
                });
            }

            socialRoot.querySelector('#ew-chat-form').addEventListener('submit', async (e) => {
                e.preventDefault();
                if (!activeChatUserId) return;
                const input = socialRoot.querySelector('#ew-chat-input');
                const text = input.value.trim();
                if (!text) return;
                await api('/api/platform/chat', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ recipientId: activeChatUserId, messageText: text })
                });
                input.value = '';
                openChat(activeChatUserId, socialRoot.querySelector('#ew-chat-heading').dataset.name || 'Chat');
            });

            socialRoot.querySelector('#ew-ticket-form').addEventListener('submit', async (e) => {
                e.preventDefault();
                await api('/api/platform/support', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        subject: socialRoot.querySelector('#ew-tkt-sub').value,
                        description: socialRoot.querySelector('#ew-tkt-desc').value
                    })
                });
                loadSocial();
            });
        } catch (err) {
            // ignore if unauthenticated
        }
    }

    async function openChat(userId, name) {
        activeChatUserId = userId;
        const heading = socialRoot.querySelector('#ew-chat-heading');
        if (heading) {
            heading.textContent = `Chat with ${name}`;
            heading.dataset.name = name;
        }
        const box = socialRoot.querySelector('#ew-chat-box');
        const msgs = await api(`/api/platform/chat/${userId}`);
        box.innerHTML = msgs.length
            ? msgs.map((m) => `<p style="margin:0.25rem 0;"><strong>${esc(m.senderName)}:</strong> ${esc(m.messageText)}</p>`).join('')
            : '<p class="brand-subtitle">No messages yet. Say hello!</p>';
        box.scrollTop = box.scrollHeight;
    }

    window.EWSubscriptionWidget = { reload: loadSubscriptions };
    loadSubscriptions();
    loadSocial();
})();
