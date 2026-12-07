/**
 * CraveKart Lightweight Client i18n Dictionary (English / Hindi / Kannada)
 */
(function () {
    var DICT = {
        en: {
            nav_explore: 'Explore',
            nav_express: 'Express',
            nav_orders: 'My Orders',
            nav_cart: 'Cart',
            nav_signin: 'Sign In',
            nav_getstarted: 'Get Started',
            cta_browse: 'Browse Restaurants',
            cart_empty_title: 'Your cart is empty',
            orders_empty_title: 'No orders placed yet',
            mob_explore: 'Explore',
            mob_orders: 'Orders',
            mob_cart: 'Cart',
            mob_account: 'Account'
        },
        hi: {
            nav_explore: 'खोजें',
            nav_express: 'एक्सप्रेस',
            nav_orders: 'मेरे ऑर्डर',
            nav_cart: 'कार्ट',
            nav_signin: 'साइन इन',
            nav_getstarted: 'शुरू करें',
            cta_browse: 'रेस्टोरेंट देखें',
            cart_empty_title: 'आपका कार्ट खाली है',
            orders_empty_title: 'अभी तक कोई ऑर्डर नहीं',
            mob_explore: 'खोजें',
            mob_orders: 'ऑर्डर',
            mob_cart: 'कार्ट',
            mob_account: 'प्रोफ़ाइल'
        },
        kn: {
            nav_explore: 'ಅನ್ವೇಷಿಸಿ',
            nav_express: 'ಎಕ್ಸ್‌ಪ್ರೆಸ್',
            nav_orders: 'ನನ್ನ ಆರ್ಡರ್‌ಗಳು',
            nav_cart: 'ಕಾರ್ಟ್',
            nav_signin: 'ಸೈನ್ ಇನ್',
            nav_getstarted: 'ಪ್ರಾರಂಭಿಸಿ',
            cta_browse: 'ರೆಸ್ಟೋರೆಂಟ್‌ಗಳನ್ನು ನೋಡಿ',
            cart_empty_title: 'ನಿಮ್ಮ ಕಾರ್ಟ್ ಖಾಲಿಯಾಗಿದೆ',
            orders_empty_title: 'ಇನ್ನೂ ಯಾವುದೇ ಆರ್ಡರ್ ಇಲ್ಲ',
            mob_explore: 'ಅನ್ವೇಷಿಸಿ',
            mob_orders: 'ಆರ್ಡರ್‌',
            mob_cart: 'ಕಾರ್ಟ್',
            mob_account: 'ಖಾತೆ'
        }
    };

    window.setAppLanguage = function (lang) {
        if (!DICT[lang]) lang = 'en';
        localStorage.setItem('cravekart_lang', lang);
        var sel = document.getElementById('langSelect');
        if (sel) sel.value = lang;
        document.documentElement.lang = lang;
        document.querySelectorAll('[data-i18n]').forEach(function (el) {
            var key = el.getAttribute('data-i18n');
            if (DICT[lang][key]) el.textContent = DICT[lang][key];
        });
    };

    window.toggleThemeMode = function () {
        var cur = document.documentElement.getAttribute('data-theme') === 'dark' ? 'dark' : 'light';
        var next = cur === 'dark' ? 'light' : 'dark';
        document.documentElement.setAttribute('data-theme', next);
        localStorage.setItem('cravekart_theme', next);
        var btn = document.getElementById('themeToggleBtn');
        if (btn) btn.textContent = next === 'dark' ? '☀️' : '🌙';
    };

    document.addEventListener('DOMContentLoaded', function () {
        var savedTheme = localStorage.getItem('cravekart_theme');
        if (savedTheme === 'dark') {
            document.documentElement.setAttribute('data-theme', 'dark');
            var btn = document.getElementById('themeToggleBtn');
            if (btn) btn.textContent = '☀️';
        }
        var savedLang = localStorage.getItem('cravekart_lang') || 'en';
        if (savedLang && savedLang !== 'en') {
            window.setAppLanguage(savedLang);
        } else {
            var sel = document.getElementById('langSelect');
            if (sel) sel.value = 'en';
        }

        // Scroll-reveal animation respecting reduced-motion
        if (!window.matchMedia || !window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
            var cards = document.querySelectorAll('.sw-rest-card, .card, .trending-card');
            if ('IntersectionObserver' in window) {
                var obs = new IntersectionObserver(function (entries) {
                    entries.forEach(function (e) {
                        if (e.isIntersecting) {
                            e.target.classList.add('is-revealed');
                            obs.unobserve(e.target);
                        }
                    });
                }, { threshold: 0.06 });
                cards.forEach(function (c) {
                    c.classList.add('reveal-on-scroll');
                    obs.observe(c);
                });
            }
        }
    });

    // Global Celebration Confetti Burst for new order confirmation
    window.launchOrderConfetti = function () {
        if (window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
        var canvas = document.createElement('canvas');
        canvas.style.cssText = 'position:fixed;inset:0;width:100%;height:100%;pointer-events:none;z-index:4500';
        document.body.appendChild(canvas);
        canvas.width = window.innerWidth;
        canvas.height = window.innerHeight;
        var ctx = canvas.getContext('2d');
        var colors = ['#FF5200', '#16A34A', '#F59E0B', '#2563EB', '#EC4899'];
        var parts = [];
        for (var i = 0; i < 85; i++) {
            parts.push({
                x: canvas.width * (0.25 + Math.random() * 0.5),
                y: canvas.height * 0.3,
                vx: (Math.random() - 0.5) * 14,
                vy: (Math.random() - 1.1) * 12,
                size: 5 + Math.random() * 6,
                color: colors[i % colors.length],
                life: 80 + Math.random() * 40
            });
        }
        function tick() {
            ctx.clearRect(0, 0, canvas.width, canvas.height);
            var alive = false;
            parts.forEach(function (p) {
                if (p.life <= 0) return;
                alive = true;
                p.x += p.vx;
                p.y += p.vy;
                p.vy += 0.28;
                p.life--;
                ctx.globalAlpha = Math.max(0, p.life / 100);
                ctx.fillStyle = p.color;
                ctx.fillRect(p.x, p.y, p.size, p.size * 0.6);
            });
            if (alive) requestAnimationFrame(tick);
            else canvas.remove();
        }
        requestAnimationFrame(tick);
    };
})();
