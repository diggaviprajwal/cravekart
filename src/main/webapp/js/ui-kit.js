/**
 * CraveKart UI Kit Controller (ui-kit.js)
 * Bottom sheets (drag-to-dismiss), sliding tabs, OTP input matrix, password meter,
 * snackbar with Undo, Notification Centre drawer, Help Chat bot, and offline banner.
 */
(function () {
    // Bottom Sheet Controller with touch drag-to-dismiss
    window.openCkSheet = function (id) {
        var el = document.getElementById(id);
        if (!el) return;
        el.classList.add('open');
        var sheet = el.querySelector('.ck-sheet');
        if (sheet) {
            sheet.style.transform = '';
        }
    };
    window.closeCkSheet = function (id) {
        var el = document.getElementById(id);
        if (!el) return;
        el.classList.remove('open');
    };

    // Undo Snackbar
    var snackTimer = null;
    window.showSnackbar = function (msg, actionLabel, onAction) {
        var bar = document.getElementById('ckSnackbar');
        if (!bar) return;
        bar.innerHTML = '<span>' + msg + '</span>' +
            (actionLabel ? '<button type="button" id="ckSnackBtn" class="btn btn-primary btn-sm" style="padding:5px 12px;min-height:32px">' + actionLabel + '</button>' : '');
        bar.classList.add('show');
        if (actionLabel && typeof onAction === 'function') {
            var btn = document.getElementById('ckSnackBtn');
            if (btn) btn.onclick = function () { bar.classList.remove('show'); onAction(); };
        }
        clearTimeout(snackTimer);
        snackTimer = setTimeout(function () { bar.classList.remove('show'); }, 4500);
    };

    // Password Strength Meter
    window.updatePasswordStrength = function (pw, barEl, labelEl) {
        if (!barEl) return;
        var score = 0;
        if (pw.length >= 6) score += 25;
        if (pw.length >= 10) score += 20;
        if (/[A-Z]/.test(pw) && /[a-z]/.test(pw)) score += 20;
        if (/[0-9]/.test(pw)) score += 15;
        if (/[^A-Za-z0-9]/.test(pw)) score += 20;
        barEl.style.width = Math.min(100, score) + '%';
        var color = score < 45 ? '#E11D48' : (score < 75 ? '#D97706' : '#16A34A');
        barEl.style.background = color;
        if (labelEl) {
            labelEl.textContent = pw.length === 0 ? '' : (score < 45 ? 'Weak password' : (score < 75 ? 'Good strength' : 'Strong password ✓'));
            labelEl.style.color = color;
        }
    };

    // Sliding Tabs Initializer
    window.initCkTabs = function (rootEl) {
        if (!rootEl) return;
        var ink = rootEl.querySelector('.ck-tab-ink');
        var btns = rootEl.querySelectorAll('.ck-tab-btn');
        var moveInk = function (btn) {
            if (!ink || !btn) return;
            ink.style.width = btn.offsetWidth + 'px';
            ink.style.transform = 'translateX(' + (btn.offsetLeft - 4) + 'px)';
        };
        var active = rootEl.querySelector('.ck-tab-btn.active') || btns[0];
        if (active) setTimeout(function () { moveInk(active); }, 40);
        btns.forEach(function (btn) {
            btn.addEventListener('click', function () {
                btns.forEach(function (b) { b.classList.remove('active'); });
                btn.classList.add('active');
                moveInk(btn);
                var target = btn.getAttribute('data-tab-target');
                if (target) {
                    var scope = rootEl.parentElement || document;
                    scope.querySelectorAll('.js-tab-pane').forEach(function (p) {
                        p.style.display = (p.id === target) ? 'block' : 'none';
                    });
                }
            });
        });
    };

    // Notification Drawer Toggle
    window.toggleNotifDrawer = function () {
        var d = document.getElementById('notifDrawer');
        if (!d) return;
        d.classList.toggle('open');
        var b = document.getElementById('notifUnreadBadge');
        if (b && d.classList.contains('open')) {
            b.style.display = 'none';
            localStorage.setItem('ck_notifs_read', '1');
            fetch((window.CRAVEKART_CTX || '') + '/api/notifications', { method: 'POST' }).catch(function () {});
        }
    };

    // Help Chat Bot Answers
    window.toggleHelpChat = function () {
        var p = document.getElementById('helpChatPanel');
        if (p) p.classList.toggle('open');
    };
    window.sendHelpQuery = function (qText) {
        var log = document.getElementById('helpChatMessages');
        if (!log || !qText) return;
        var q = String(qText).trim();
        if (!q) return;
        log.innerHTML += '<div style="align-self:flex-end;background:var(--brand);color:#fff;padding:8px 12px;border-radius:14px 14px 2px 14px;font-size:0.82rem;max-width:85%">' + q.replace(/</g, '&lt;') + '</div>';
        var low = q.toLowerCase();
        var ans = 'You can track live orders in My Orders, apply CRAVE100 / WELCOME50 / FREEDEL at Cart, or message support@cravekart.app.';
        if (low.indexOf('refund') !== -1 || low.indexOf('cancel') !== -1) ans = 'Orders in PLACED or CONFIRMED status cancel cleanly with instant Razorpay refund initiation from My Orders.';
        else if (low.indexOf('otp') !== -1) ans = 'Your 4-digit Delivery OTP is printed on the live order tracking banner. Share it only when your rider arrives.';
        else if (low.indexOf('coupon') !== -1 || low.indexOf('offer') !== -1) ans = 'Try CRAVE100 (Flat ₹100 off >= ₹399), WELCOME50 (25% off >= ₹199), or FREEDEL (Zero delivery fee).';
        else if (low.indexOf('vip') !== -1 || low.indexOf('craveone') !== -1) ans = 'CraveOne VIP unlocks ₹0 delivery fees + 10% extra off on eligible orders. Toggle it in the navbar!';
        setTimeout(function () {
            log.innerHTML += '<div style="align-self:flex-start;background:var(--canvas-soft);color:var(--ink);padding:8px 12px;border-radius:14px 14px 14px 2px;font-size:0.82rem;max-width:88%">' + ans + '</div>';
            log.scrollTop = log.scrollHeight;
        }, 260);
    };

    document.addEventListener('DOMContentLoaded', function () {
        // Initialize all sliding tab groups
        document.querySelectorAll('.ck-tabs').forEach(window.initCkTabs);

        // Initialize OTP auto-focus matrices
        document.querySelectorAll('.otp-box-row').forEach(function (row) {
            var inputs = row.querySelectorAll('.otp-digit');
            inputs.forEach(function (inp, idx) {
                inp.addEventListener('input', function () {
                    inp.value = inp.value.replace(/[^0-9]/g, '').slice(0, 1);
                    if (inp.value && idx < inputs.length - 1) inputs[idx + 1].focus();
                    var combined = Array.prototype.map.call(inputs, function (x) { return x.value; }).join('');
                    var hiddenTarget = row.getAttribute('data-otp-target');
                    if (hiddenTarget && document.getElementById(hiddenTarget)) {
                        document.getElementById(hiddenTarget).value = combined;
                    }
                });
                inp.addEventListener('keydown', function (e) {
                    if (e.key === 'Backspace' && !inp.value && idx > 0) inputs[idx - 1].focus();
                });
            });
        });

        // Drag-to-dismiss gesture for .ck-sheet bottom sheets
        document.querySelectorAll('.ck-sheet-backdrop').forEach(function (backdrop) {
            backdrop.addEventListener('click', function (e) {
                if (e.target === backdrop) backdrop.classList.remove('open');
            });
            var handle = backdrop.querySelector('.ck-sheet-handle');
            var sheet = backdrop.querySelector('.ck-sheet');
            if (!handle || !sheet) return;
            var startY = 0;
            handle.addEventListener('touchstart', function (e) { startY = e.touches[0].clientY; }, { passive: true });
            handle.addEventListener('touchmove', function (e) {
                var dy = Math.max(0, e.touches[0].clientY - startY);
                sheet.style.transform = 'translateY(' + dy + 'px)';
            }, { passive: true });
            handle.addEventListener('touchend', function (e) {
                var dy = (e.changedTouches[0] ? e.changedTouches[0].clientY : startY) - startY;
                if (dy > 90) backdrop.classList.remove('open');
                sheet.style.transform = '';
            });
        });

        // Accordions
        document.querySelectorAll('.ck-acc-trigger').forEach(function (btn) {
            btn.addEventListener('click', function () {
                btn.parentElement.classList.toggle('open');
            });
        });

        // Offline resilience banner
        var offlineBar = document.getElementById('ckOfflineBanner');
        var syncNet = function () {
            if (offlineBar) offlineBar.classList.toggle('show', !navigator.onLine);
        };
        window.addEventListener('online', syncNet);
        window.addEventListener('offline', syncNet);
        syncNet();
    });
})();
