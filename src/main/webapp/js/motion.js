/**
 * CraveKart Motion Engine (MOTION_SPEC.md)
 * Handles 60fps micro-interactions, FLIP reordering, ripples, tilt, parallax,
 * odometer count-up, sound/haptic feedback, circular dark-mode transition & Bezier cart arc.
 */
(function () {
    var prefersReduced = function () {
        return window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    };
    var isFinePointer = function () {
        return !window.matchMedia || window.matchMedia('(pointer: fine)').matches;
    };

    // Optional soft pop WebAudio synthesis + haptic vibration
    window.ckFeedback = function (type) {
        if (navigator.vibrate && !prefersReduced()) {
            try { navigator.vibrate(type === 'success' ? [14, 24, 18] : 10); } catch (e) {}
        }
        if (localStorage.getItem('cravekart_sound') === 'off') return;
        try {
            var AudioCtx = window.AudioContext || window.webkitAudioContext;
            if (!AudioCtx) return;
            var ctx = new AudioCtx();
            var osc = ctx.createOscillator();
            var gain = ctx.createGain();
            osc.type = 'sine';
            osc.frequency.setValueAtTime(type === 'success' ? 660 : 520, ctx.currentTime);
            osc.frequency.exponentialRampToValueAtTime(type === 'success' ? 880 : 320, ctx.currentTime + 0.08);
            gain.gain.setValueAtTime(0.06, ctx.currentTime);
            gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 0.09);
            osc.connect(gain);
            gain.connect(ctx.destination);
            osc.start();
            osc.stop(ctx.currentTime + 0.095);
        } catch (e) {}
    };

    window.toggleSoundPref = function () {
        var cur = localStorage.getItem('cravekart_sound') === 'off' ? 'off' : 'on';
        var next = cur === 'off' ? 'on' : 'off';
        localStorage.setItem('cravekart_sound', next);
        var btn = document.getElementById('soundToggleBtn');
        if (btn) btn.textContent = next === 'on' ? '🔊' : '🔇';
        if (next === 'on') window.ckFeedback('tap');
    };

    // Circular View-Transition Theme Reveal
    window.toggleThemeMode = function (evt) {
        var cur = document.documentElement.getAttribute('data-theme') === 'dark' ? 'dark' : 'light';
        var next = cur === 'dark' ? 'light' : 'dark';
        var applyTheme = function () {
            document.documentElement.setAttribute('data-theme', next);
            localStorage.setItem('cravekart_theme', next);
            var btn = document.getElementById('themeToggleBtn');
            if (btn) btn.textContent = next === 'dark' ? '☀️' : '🌙';
        };

        if (!document.startViewTransition || prefersReduced()) {
            applyTheme();
            return;
        }
        var x = window.innerWidth - 64;
        var y = 34;
        if (evt && typeof evt.clientX === 'number') {
            x = evt.clientX;
            y = evt.clientY;
        }
        var endRadius = Math.hypot(Math.max(x, window.innerWidth - x), Math.max(y, window.innerHeight - y));
        var transition = document.startViewTransition(applyTheme);
        transition.ready.then(function () {
            document.documentElement.animate(
                { clipPath: ['circle(0px at ' + x + 'px ' + y + 'px)', 'circle(' + endRadius + 'px at ' + x + 'px ' + y + 'px)'] },
                { duration: 480, easing: 'cubic-bezier(0.22, 1, 0.36, 1)', pseudoElement: '::view-transition-new(root)' }
            );
        }).catch(function () {});
    };

    // Heart Burst Particles
    window.spawnHeartBurst = function (originEl) {
        if (!originEl || prefersReduced()) return;
        var rect = originEl.getBoundingClientRect();
        var cx = rect.left + rect.width / 2;
        var cy = rect.top + rect.height / 2;
        var glyphs = ['❤️', '🧡', '✨', '🌶️'];
        for (var i = 0; i < 8; i++) {
            var p = document.createElement('span');
            p.className = 'heart-particle';
            p.textContent = glyphs[i % glyphs.length];
            var ang = (Math.PI * 2 * i) / 8;
            var dist = 24 + Math.random() * 20;
            p.style.left = cx + 'px';
            p.style.top = cy + 'px';
            p.style.setProperty('--dx', Math.round(Math.cos(ang) * dist) + 'px');
            p.style.setProperty('--dy', Math.round(Math.sin(ang) * dist - 14) + 'px');
            document.body.appendChild(p);
            setTimeout(function (el) { el.remove(); }, 720, p);
        }
        window.ckFeedback('tap');
    };

    // Curved Bezier Fly-to-Cart Arc
    window.flyCurveToCart = function (btnEl) {
        if (!btnEl || prefersReduced()) return;
        var cartTarget = document.querySelector('.cw-cart-pill') || document.querySelector('.mobile-tab-badge');
        if (!cartTarget) return;
        var s = btnEl.getBoundingClientRect();
        var t = cartTarget.getBoundingClientRect();
        var dot = document.createElement('div');
        dot.style.cssText = 'position:fixed;width:24px;height:24px;border-radius:50%;background:var(--brand-grad);color:#fff;font-size:12px;display:grid;place-items:center;z-index:4500;pointer-events:none;box-shadow:0 8px 18px rgba(255,82,0,0.45)';
        dot.textContent = '🍽';
        document.body.appendChild(dot);

        var sx = s.left + s.width / 2, sy = s.top + s.height / 2;
        var ex = t.left + t.width / 2, ey = t.top + t.height / 2;
        var cx = (sx + ex) / 2, cy = Math.min(sy, ey) - 110;
        var start = null;
        var dur = 520;
        function step(ts) {
            if (!start) start = ts;
            var p = Math.min(1, (ts - start) / dur);
            var inv = 1 - p;
            var x = inv * inv * sx + 2 * inv * p * cx + p * p * ex;
            var y = inv * inv * sy + 2 * inv * p * cy + p * p * ey;
            dot.style.left = (x - 12) + 'px';
            dot.style.top = (y - 12) + 'px';
            dot.style.transform = 'scale(' + (1.1 - p * 0.65) + ')';
            dot.style.opacity = String(1 - p * 0.2);
            if (p < 1) {
                requestAnimationFrame(step);
            } else {
                dot.remove();
                cartTarget.animate([{ transform: 'scale(1)' }, { transform: 'scale(1.16)' }, { transform: 'scale(1)' }], { duration: 280 });
            }
        }
        requestAnimationFrame(step);
        window.ckFeedback('tap');
    };

    // Odometer Count-Up
    window.animateCounter = function (el, targetVal, prefix, suffix) {
        if (!el) return;
        var startVal = parseFloat(String(el.textContent).replace(/[^0-9.\-]/g, '')) || 0;
        var endVal = Number(targetVal) || 0;
        var pfx = prefix || '';
        var sfx = suffix || '';
        if (prefersReduced()) {
            el.textContent = pfx + Math.round(endVal) + sfx;
            return;
        }
        var t0 = null;
        function frame(ts) {
            if (!t0) t0 = ts;
            var pr = Math.min(1, (ts - t0) / 420);
            var eased = 1 - Math.pow(1 - pr, 3);
            var val = startVal + (endVal - startVal) * eased;
            el.textContent = pfx + (Number.isInteger(endVal) ? Math.round(val) : val.toFixed(0)) + sfx;
            if (pr < 1) requestAnimationFrame(frame);
        }
        requestAnimationFrame(frame);
    };

    // FLIP Card Reorder Helper
    window.flipReorder = function (container, compareFn) {
        if (!container) return;
        var items = Array.prototype.slice.call(container.children).filter(function (c) {
            return c.classList.contains('sw-rest-card') || c.classList.contains('js-flip-card');
        });
        if (!items.length) return;
        var firstRects = new Map();
        items.forEach(function (el) { firstRects.set(el, el.getBoundingClientRect()); });
        items.sort(compareFn);
        items.forEach(function (el) { container.appendChild(el); });
        if (prefersReduced()) return;
        items.forEach(function (el, idx) {
            var f = firstRects.get(el);
            var l = el.getBoundingClientRect();
            var dx = f.left - l.left;
            var dy = f.top - l.top;
            if (dx || dy) {
                el.style.transform = 'translate(' + dx + 'px,' + dy + 'px)';
                el.style.transition = 'transform 0s';
                requestAnimationFrame(function () {
                    el.style.transition = 'transform 380ms cubic-bezier(0.22,1,0.36,1) ' + Math.min(idx * 25, 180) + 'ms';
                    el.style.transform = '';
                });
            }
        });
    };

    document.addEventListener('DOMContentLoaded', function () {
        // Sound button initial state
        var sBtn = document.getElementById('soundToggleBtn');
        if (sBtn) sBtn.textContent = localStorage.getItem('cravekart_sound') === 'off' ? '🔇' : '🔊';

        // Brand Splash Dismissal (once per session)
        var splash = document.getElementById('ckSplashCurtain');
        if (splash) {
            if (sessionStorage.getItem('ck_splash_seen') || prefersReduced()) {
                splash.remove();
            } else {
                sessionStorage.setItem('ck_splash_seen', '1');
                setTimeout(function () {
                    splash.classList.add('hide');
                    setTimeout(function () { splash.remove(); }, 760);
                }, 680);
            }
        }

        // Scroll Progress & Back-To-Top (rAF-throttled for 60fps smoothness)
        var bar = document.getElementById('scrollProgressBar');
        var topBtn = document.getElementById('backToTopBtn');
        var scrollTicking = false;
        window.addEventListener('scroll', function () {
            if (scrollTicking) return;
            scrollTicking = true;
            requestAnimationFrame(function () {
                scrollTicking = false;
                var docH = document.documentElement.scrollHeight - window.innerHeight;
                var pct = docH > 0 ? Math.min(100, (window.scrollY / docH) * 100) : 0;
                if (bar) bar.style.width = pct + '%';
                if (topBtn) topBtn.classList.toggle('visible', window.scrollY > 380);
            });
        }, { passive: true });

        // Global Ink Ripples on .btn and .ripple-host
        document.addEventListener('pointerdown', function (e) {
            if (prefersReduced()) return;
            var host = e.target.closest('.btn, .ripple-host');
            if (!host) return;
            var rect = host.getBoundingClientRect();
            var r = Math.max(rect.width, rect.height);
            var wave = document.createElement('span');
            wave.className = 'ripple-wave';
            wave.style.width = wave.style.height = r + 'px';
            wave.style.left = (e.clientX - rect.left - r / 2) + 'px';
            wave.style.top = (e.clientY - rect.top - r / 2) + 'px';
            host.appendChild(wave);
            setTimeout(function () { wave.remove(); }, 560);
        });

        // Delegated rAF-throttled Hero Parallax & Card 3D Tilt (zero per-card listener overhead)
        if (isFinePointer() && !prefersReduced()) {
            var moveTicking = false;
            var lastEvt = null;
            var activeTiltCard = null;
            document.addEventListener('mousemove', function (e) {
                lastEvt = e;
                if (moveTicking) return;
                moveTicking = true;
                requestAnimationFrame(function () {
                    moveTicking = false;
                    var ev = lastEvt;
                    if (!ev) return;
                    var hero = document.getElementById('heroSlider');
                    if (hero) {
                        var hr = hero.getBoundingClientRect();
                        if (hr.bottom > 0 && hr.top < window.innerHeight) {
                            var nx = (ev.clientX / window.innerWidth - 0.5) * 18;
                            var ny = (ev.clientY / window.innerHeight - 0.5) * 14;
                            hero.querySelectorAll('.hero-float-item').forEach(function (it, idx) {
                                var factor = (idx + 1) * 0.45;
                                it.style.transform = 'translate3d(' + (nx * factor).toFixed(1) + 'px,' + (ny * factor).toFixed(1) + 'px,0)';
                            });
                        }
                    }
                    var card = ev.target && ev.target.closest ? ev.target.closest('.sw-rest-card, .js-tilt-card') : null;
                    if (activeTiltCard && activeTiltCard !== card) {
                        activeTiltCard.style.transform = '';
                        activeTiltCard = null;
                    }
                    if (card) {
                        activeTiltCard = card;
                        var r = card.getBoundingClientRect();
                        var rx = ((ev.clientY - r.top) / r.height - 0.5) * -4.2;
                        var ry = ((ev.clientX - r.left) / r.width - 0.5) * 4.8;
                        card.style.transform = 'perspective(900px) rotateX(' + rx.toFixed(2) + 'deg) rotateY(' + ry.toFixed(2) + 'deg) translate3d(0,-5px,0)';
                    }
                });
            }, { passive: true });
            document.addEventListener('mouseleave', function () {
                if (activeTiltCard) { activeTiltCard.style.transform = ''; activeTiltCard = null; }
            });
        }
    });
})();
