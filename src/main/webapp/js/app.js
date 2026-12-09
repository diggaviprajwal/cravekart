(function () {
    window.showToast = function (message, type) {
        var container = document.getElementById('toast-container');
        if (!container) return;
        var toast = document.createElement('div');
        toast.className = 'cw-toast toast-item ' + (type || '');
        toast.setAttribute('role', 'status');
        toast.setAttribute('aria-live', 'polite');
        var msgSpan = document.createElement('span');
        msgSpan.textContent = message;
        var bar = document.createElement('div');
        bar.className = 'toast-bar';
        toast.appendChild(msgSpan);
        toast.appendChild(bar);
        container.appendChild(toast);
        setTimeout(function () {
            toast.style.opacity = '0';
            setTimeout(function () { toast.remove(); }, 250);
        }, 3200);
    };

    function escapeHtml(str) {
        return String(str || '').replace(/[&<>"']/g, function (m) {
            return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m];
        });
    }

    /* ---------------- Slow-Mo Video Hero Banner ---------------- */
    var currentSlide = 0;
    var slideTimer = null;
    var heroPaused = false;
    var SLIDE_DURATION = 6000;

    function syncSlideVideos() {
        var slides = document.querySelectorAll('.hero-slide');
        var nextIdx = slides.length ? (currentSlide + 1) % slides.length : 0;
        slides.forEach(function (slide, i) {
            var vid = slide.querySelector('video.hero-video-bg');
            if (!vid) return;
            vid.defaultPlaybackRate = 0.65;
            vid.playbackRate = 0.65;
            if (i === currentSlide || i === nextIdx) {
                if (vid.preload !== 'auto') vid.preload = 'auto';
            }
            if (i === currentSlide && !heroPaused) {
                var p = vid.play();
                if (p && typeof p.catch === 'function') p.catch(function () {});
            } else {
                vid.pause();
            }
        });
    }

    function restartSlideTimer() {
        clearInterval(slideTimer);
        if (heroPaused) return;
        slideTimer = setInterval(function () { nextHeroSlide(1); }, SLIDE_DURATION);
    }

    window.goToHeroSlide = function (index) {
        var slides = document.querySelectorAll('.hero-slide');
        var dots = document.querySelectorAll('.hero-dot');
        if (!slides.length) return;
        currentSlide = (index + slides.length) % slides.length;
        slides.forEach(function (s, i) { s.classList.toggle('active', i === currentSlide); });
        dots.forEach(function (d, i) {
            d.classList.remove('active');
            if (i === currentSlide) {
                void d.offsetWidth; // reset CSS progress animation smoothly
                d.classList.add('active');
            }
        });
        syncSlideVideos();
        restartSlideTimer();
    };

    window.nextHeroSlide = function (delta) {
        goToHeroSlide(currentSlide + delta);
    };

    window.toggleHeroMotion = function () {
        var slider = document.getElementById('heroSlider');
        var btn = document.getElementById('heroMotionToggle');
        heroPaused = !heroPaused;
        if (slider) slider.classList.toggle('is-paused', heroPaused);
        if (btn) btn.textContent = heroPaused ? '▶ Play Slow-Mo' : '⏸ Slow-Mo 0.65x';
        syncSlideVideos();
        if (heroPaused) clearInterval(slideTimer);
        else restartSlideTimer();
    };

    window.initHeroSlider = function () {
        var slider = document.getElementById('heroSlider');
        if (!slider) return;
        document.querySelectorAll('video.hero-video-bg').forEach(function (vid) {
            vid.defaultPlaybackRate = 0.65;
            vid.playbackRate = 0.65;
            vid.addEventListener('error', function () { vid.style.display = 'none'; });
        });
        syncSlideVideos();
        restartSlideTimer();
    };

    /* ---------------- Dynamic GPS & Draggable Map Location Picker ---------------- */
    var locPickerCtrl = null;
    var lastPinnedLoc = { city: 'Bengaluru', area: 'BTM Layout', lat: 12.9166, lng: 77.6101 };

    function updatePinnedModalFields(lat, lng, info) {
        lastPinnedLoc = {
            city: (info && info.city) ? info.city : 'Bengaluru',
            area: (info && info.area) ? info.area : 'Pinned Location',
            lat: Number(lat),
            lng: Number(lng)
        };
        var preview = document.getElementById('pinnedAddrPreview');
        var badge = document.getElementById('pinnedCoordsBadge');
        if (preview) preview.textContent = lastPinnedLoc.area + ', ' + lastPinnedLoc.city;
        if (badge) badge.textContent = Number(lat).toFixed(4) + ', ' + Number(lng).toFixed(4);

        var setVal = function (id, v) { var el = document.getElementById(id); if (el && v) el.value = v; };
        setVal('navPinLat', lat);
        setVal('navPinLng', lng);
        if (info) {
            setVal('navPinCity', info.city);
            setVal('navPinState', info.state);
            setVal('navPinPincode', info.pincode);
            setVal('navPinLandmark', info.area);
            var lineInput = document.getElementById('navPinLine1');
            if (lineInput && !lineInput.value.trim()) lineInput.value = info.line1 || info.area;
        }
    }

    function initLocationModalMap() {
        var mapEl = document.getElementById('locPickerMap');
        if (!mapEl || !window.MapService) return;
        var initLat = Number((document.getElementById('navPinLat') || {}).value) || 12.9166;
        var initLng = Number((document.getElementById('navPinLng') || {}).value) || 77.6101;
        if (!locPickerCtrl) {
            locPickerCtrl = window.MapService.initPinPicker('locPickerMap', {
                lat: initLat,
                lng: initLng,
                zoom: 15,
                onChange: function (lat, lng) {
                    var preview = document.getElementById('pinnedAddrPreview');
                    if (preview) preview.textContent = 'Resolving address...';
                    window.MapService.reverseGeocode(window.CRAVEKART_CTX || '', lat, lng)
                        .then(function (info) { updatePinnedModalFields(lat, lng, info); });
                }
            });
            window.MapService.reverseGeocode(window.CRAVEKART_CTX || '', initLat, initLng)
                .then(function (info) { updatePinnedModalFields(initLat, initLng, info); });
        } else {
            setTimeout(function () { locPickerCtrl.map.invalidateSize(); }, 120);
        }
    }

    window.openLocationModal = function () {
        var m = document.getElementById('locationModal');
        if (m) m.style.display = 'flex';
        initLocationModalMap();
    };
    window.closeLocationModal = function () {
        var m = document.getElementById('locationModal');
        if (m) m.style.display = 'none';
    };
    window.confirmPinnedLocation = function (ctx) {
        setAreaLocation(ctx, lastPinnedLoc.city, lastPinnedLoc.area, lastPinnedLoc.lat, lastPinnedLoc.lng);
    };

    window.setAreaLocation = function (ctx, city, area, lat, lng) {
        var body = new URLSearchParams({ ajax: '1', city: city, area: area, lat: lat, lng: lng });
        fetch(ctx + '/location', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/x-www-form-urlencoded',
                'X-Requested-With': 'XMLHttpRequest',
                'X-CSRF-Token': window.CRAVEKART_CSRF || ''
            },
            body: body.toString()
        }).then(function (r) { return r.json(); })
          .then(function (d) { if (d.ok) window.location.reload(); });
    };

    window.detectGpsLocation = function (ctx) {
        var msg = document.getElementById('gpsStatusMsg');
        if (!navigator.geolocation) {
            if (msg) msg.textContent = 'Geolocation is not supported by your browser.';
            return;
        }
        if (msg) msg.textContent = 'Detecting your live GPS coordinates...';
        navigator.geolocation.getCurrentPosition(function (pos) {
            var lat = pos.coords.latitude;
            var lng = pos.coords.longitude;
            if (locPickerCtrl) locPickerCtrl.setPoint(lat, lng);
            if (msg) msg.textContent = 'Resolving neighborhood address...';
            (window.MapService ? window.MapService.reverseGeocode(ctx, lat, lng) : Promise.reject())
                .then(function (info) {
                    updatePinnedModalFields(lat, lng, info);
                    if (msg) msg.textContent = 'Pinned: ' + info.area + ', ' + info.city + ' — click Confirm below or fine-tune pin.';
                }).catch(function () {
                    setAreaLocation(ctx, 'Bengaluru', 'GPS Location', lat, lng);
                });
        }, function () {
            if (msg) msg.textContent = 'Location permission denied. Drag the pin or search below.';
        }, { enableHighAccuracy: true, timeout: 8000 });
    };

    var CURATED_PLACES = [
        { city: 'Bengaluru', area: 'BTM Layout', lat: 12.9166, lng: 77.6101 },
        { city: 'Bengaluru', area: 'Koramangala', lat: 12.9352, lng: 77.6245 },
        { city: 'Bengaluru', area: 'Indiranagar', lat: 12.9784, lng: 77.6408 },
        { city: 'Bengaluru', area: 'HSR Layout', lat: 12.9121, lng: 77.6446 },
        { city: 'Bengaluru', area: 'Whitefield', lat: 12.9698, lng: 77.7499 },
        { city: 'Bengaluru', area: 'Jayanagar', lat: 12.9308, lng: 77.5838 },
        { city: 'Bengaluru', area: 'JP Nagar', lat: 12.9063, lng: 77.5857 },
        { city: 'Bengaluru', area: 'MG Road', lat: 12.9756, lng: 77.6066 },
        { city: 'Bengaluru', area: 'Electronic City', lat: 12.8452, lng: 77.6602 },
        { city: 'Bengaluru', area: 'Marathahalli', lat: 12.9592, lng: 77.6974 },
        { city: 'Mumbai', area: 'Bandra West', lat: 19.0596, lng: 72.8295 },
        { city: 'Mumbai', area: 'Andheri East', lat: 19.1136, lng: 72.8697 },
        { city: 'Mumbai', area: 'Lower Parel', lat: 18.9977, lng: 72.8300 },
        { city: 'Mumbai', area: 'Powai', lat: 19.1176, lng: 72.9060 },
        { city: 'Hyderabad', area: 'Hitech City', lat: 17.4435, lng: 78.3772 },
        { city: 'Hyderabad', area: 'Gachibowli', lat: 17.4401, lng: 78.3489 },
        { city: 'Hyderabad', area: 'Banjara Hills', lat: 17.4156, lng: 78.4347 },
        { city: 'Delhi NCR', area: 'Connaught Place', lat: 28.6315, lng: 77.2167 },
        { city: 'Delhi NCR', area: 'Saket', lat: 28.5245, lng: 77.2066 },
        { city: 'Delhi NCR', area: 'Gurugram CyberHub', lat: 28.4950, lng: 77.0895 }
    ];

    function renderPlaceButtons(ctx, list) {
        return list.map(function (p) {
            var safeArea = escapeHtml(p.area).replace(/'/g, "\\'");
            var safeCity = escapeHtml(p.city).replace(/'/g, "\\'");
            return '<button type="button" class="search-dd-item" style="width:100%;text-align:left;background:#fff;border:none;border-bottom:1px solid #E2E8F0;cursor:pointer;font-family:inherit" ' +
                'onclick="setAreaLocation(\'' + ctx + '\',\'' + safeCity + '\',\'' + safeArea + '\',' + p.lat + ',' + p.lng + ')">' +
                '<span>📍</span>' +
                '<div style="flex:1"><strong>' + escapeHtml(p.area) + '</strong><div class="muted" style="font-size:0.76rem">' + escapeHtml(p.subtitle || p.city) + '</div></div>' +
                '</button>';
        }).join('');
    }

    var locTimer = null;
    window.searchPlacesLive = function (ctx, query) {
        var box = document.getElementById('locSearchResults');
        if (!box) return;
        clearTimeout(locTimer);
        var q = (query || '').trim().toLowerCase();
        if (q.length < 2) {
            box.style.display = 'none';
            box.innerHTML = '';
            return;
        }
        var localMatches = CURATED_PLACES.filter(function (p) {
            return p.area.toLowerCase().indexOf(q) !== -1 || p.city.toLowerCase().indexOf(q) !== -1;
        }).slice(0, 5);
        if (localMatches.length) {
            box.innerHTML = renderPlaceButtons(ctx, localMatches);
            box.style.display = 'block';
        }
        locTimer = setTimeout(function () {
            var searchPromise = window.MapService
                ? window.MapService.searchPlaces(ctx, query.trim())
                : fetch('https://nominatim.openstreetmap.org/search?format=json&addressdetails=1&limit=5&q=' + encodeURIComponent(query.trim())).then(function (r) { return r.json(); });
            searchPromise
                .then(function (places) {
                    var remote = (places || []).map(function (p) {
                        var addr = p.address || {};
                        return {
                            area: addr.suburb || addr.neighbourhood || addr.road || addr.town || addr.city || (p.display_name || '').split(',')[0],
                            city: addr.city || addr.town || addr.state_district || addr.state || 'India',
                            subtitle: p.display_name,
                            lat: p.lat,
                            lng: p.lon
                        };
                    });
                    var merged = localMatches.concat(remote).slice(0, 6);
                    if (!merged.length) {
                        box.innerHTML = '<div class="muted" style="padding:12px">No matching locations found. Try BTM, Koramangala, Mumbai, or Delhi.</div>';
                    } else {
                        box.innerHTML = renderPlaceButtons(ctx, merged);
                    }
                    box.style.display = 'block';
                }).catch(function () {
                    if (!localMatches.length) {
                        box.innerHTML = '<div class="muted" style="padding:12px">No matching locations found. Pick a hub below.</div>';
                        box.style.display = 'block';
                    }
                });
        }, 260);
    };

    /* ---------------- AJAX Cart Controls ---------------- */
    function updateNavbarBadge(count) {
        document.querySelectorAll('.js-cart-count').forEach(function (el) { el.textContent = count; });
        var bar = document.getElementById('sticky-cart-bar');
        if (bar) bar.style.display = count > 0 ? 'flex' : 'none';
    }

    function sendCartRequest(ctx, params, onSuccess) {
        var body = new URLSearchParams(params);
        body.set('ajax', '1');
        fetch(ctx + '/cart', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/x-www-form-urlencoded',
                'X-Requested-With': 'XMLHttpRequest',
                'Accept': 'application/json'
            },
            body: body.toString()
        }).then(function (resp) {
            return resp.json().then(function (data) { return { status: resp.status, data: data }; });
        }).then(function (res) {
            if (res.status === 401 && res.data.loginUrl) {
                showToast('Please sign in to add items to your cart', 'error');
                var rel = window.location.pathname.indexOf(ctx) === 0
                    ? window.location.pathname.slice(ctx.length)
                    : window.location.pathname;
                var nextUrl = (rel || '/restaurants') + window.location.search;
                setTimeout(function () {
                    window.location.href = res.data.loginUrl + '?next=' + encodeURIComponent(nextUrl);
                }, 600);
                return;
            }
            if (res.status === 409 && res.data.code === 'DIFFERENT_RESTAURANT') {
                if (confirm('Your cart contains items from another restaurant. Clear existing cart and add this item?')) {
                    params.replace = 'true';
                    sendCartRequest(ctx, params, onSuccess);
                }
                return;
            }
            if (!res.data.ok) {
                showToast(res.data.error || 'Unable to update cart', 'error');
                return;
            }
            updateNavbarBadge(res.data.cartCount);
            if (onSuccess) onSuccess(res.data);
        }).catch(function () {
            showToast('Network error updating cart', 'error');
        });
    }

    function flyToCartAnim(srcEl) {
        if (typeof window.flyCurveToCart === 'function') {
            window.flyCurveToCart(srcEl);
            return;
        }
        var cartPill = document.querySelector('.cw-cart-pill');
        if (!srcEl || !cartPill || window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
        var s = srcEl.getBoundingClientRect();
        var t = cartPill.getBoundingClientRect();
        var dot = document.createElement('div');
        dot.style.cssText = 'position:fixed;z-index:9999;width:16px;height:16px;border-radius:50%;background:#FF5200;box-shadow:0 4px 12px rgba(255,82,0,0.5);pointer-events:none;transition:all 0.55s cubic-bezier(0.22,1,0.36,1);left:' + (s.left + s.width / 2) + 'px;top:' + (s.top + s.height / 2) + 'px';
        document.body.appendChild(dot);
        requestAnimationFrame(function () {
            dot.style.left = (t.left + t.width / 2) + 'px';
            dot.style.top = (t.top + t.height / 2) + 'px';
            dot.style.transform = 'scale(0.4)';
            dot.style.opacity = '0.2';
        });
        setTimeout(function () { dot.remove(); }, 600);
    }

    window.addToCartAjax = function (ctx, itemId, itemName, btnEl) {
        if (btnEl) flyToCartAnim(btnEl);
        sendCartRequest(ctx, { action: 'add', itemId: itemId, quantity: 1 }, function (data) {
            showToast('Added ' + itemName + ' to cart', 'success');
            if (typeof window.ckFeedback === 'function') window.ckFeedback('success');
            renderMenuControl(ctx, itemId, itemName, data.itemQty);
            updateStickySubtotal(data.cartCount, data.subtotal);
        });
    };

    window.changeMenuQty = function (ctx, itemId, itemName, delta, currentQty) {
        var nextQty = currentQty + delta;
        var action = nextQty <= 0 ? 'remove' : 'update';
        sendCartRequest(ctx, { action: action, itemId: itemId, quantity: nextQty }, function (data) {
            if (typeof window.ckFeedback === 'function') window.ckFeedback('tap');
            renderMenuControl(ctx, itemId, itemName, data.itemQty);
            updateStickySubtotal(data.cartCount, data.subtotal);
            if (nextQty <= 0) showToast('Removed ' + itemName, '');
        });
    };

    function renderMenuControl(ctx, itemId, itemName, qty) {
        var container = document.getElementById('menu-ctrl-' + itemId);
        if (!container) return;
        var safeName = itemName.replace(/'/g, "\\'");
        if (qty > 0) {
            container.innerHTML =
                '<div class="qty-stepper">' +
                '<button type="button" onclick="changeMenuQty(\'' + ctx + '\',' + itemId + ',\'' + safeName + '\',-1,' + qty + ')">-</button>' +
                '<span>' + qty + '</span>' +
                '<button type="button" onclick="changeMenuQty(\'' + ctx + '\',' + itemId + ',\'' + safeName + '\',1,' + qty + ')">+</button>' +
                '</div>';
        } else {
            container.innerHTML =
                '<button type="button" class="sw-add-btn" onclick="addToCartAjax(\'' + ctx + '\',' + itemId + ',\'' + safeName + '\',this)">ADD</button>';
        }
    }

    function updateStickySubtotal(count, subtotal) {
        var bar = document.getElementById('sticky-cart-bar');
        var countEl = document.getElementById('sticky-cart-items');
        var totalEl = document.getElementById('sticky-cart-total');
        if (countEl) countEl.textContent = count + (count === 1 ? ' item added' : ' items added');
        if (totalEl) {
            if (typeof window.animateCounter === 'function') {
                window.animateCounter(totalEl, Number(subtotal), '₹', '');
            } else {
                totalEl.textContent = '₹' + Number(subtotal).toFixed(2);
            }
        }
        if (bar) bar.style.display = count > 0 ? 'flex' : 'none';
    }

    window.updateCartPageQty = function (ctx, itemId, nextQty) {
        var action = nextQty <= 0 ? 'remove' : 'update';
        sendCartRequest(ctx, { action: action, itemId: itemId, quantity: nextQty }, function () {
            window.location.reload();
        });
    };

    var activeMenuCategory = 'ALL';
    window.setMenuCategory = function (cat, btn) {
        activeMenuCategory = cat || 'ALL';
        document.querySelectorAll('.js-menu-cat-chip').forEach(function (el) {
            el.classList.toggle('active', el === btn);
        });
        window.filterMenu();
    };

    window.filterMenu = function () {
        var vegOnly = document.getElementById('vegOnlyToggle') && document.getElementById('vegOnlyToggle').checked;
        var q = (document.getElementById('menuSearchInput') ? document.getElementById('menuSearchInput').value : '').toLowerCase();
        var visible = 0;
        document.querySelectorAll('.js-menu-card').forEach(function (card) {
            var isVeg = card.getAttribute('data-veg') === 'true';
            var name = (card.getAttribute('data-name') || '').toLowerCase();
            var cat = card.getAttribute('data-cat') || '';
            var matchVeg = !vegOnly || isVeg;
            var matchQ = !q || name.indexOf(q) !== -1;
            var matchCat = activeMenuCategory === 'ALL' || cat === activeMenuCategory;
            var show = matchVeg && matchQ && matchCat;
            card.style.display = show ? 'flex' : 'none';
            if (show) visible++;
        });
        var countLabel = document.getElementById('menuVisibleCount');
        if (countLabel) countLabel.textContent = visible + (visible === 1 ? ' dish' : ' dishes');
        var emptyEl = document.getElementById('menuEmptyState');
        if (emptyEl) emptyEl.style.display = visible === 0 ? 'block' : 'none';
    };

    /* ---------------- Smart Search, Recent History & Voice Search ---------------- */
    window.saveRecentSearch = function () {
        var input = document.getElementById('spotlightSearchInput');
        if (!input || !input.value.trim()) return;
        var rec = JSON.parse(localStorage.getItem('cwRecentSearches') || '[]');
        var q = input.value.trim();
        rec = [q].concat(rec.filter(function (x) { return x.toLowerCase() !== q.toLowerCase(); })).slice(0, 5);
        localStorage.setItem('cwRecentSearches', JSON.stringify(rec));
    };

    window.startVoiceSearch = function () {
        var SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition;
        var input = document.getElementById('spotlightSearchInput');
        if (!SpeechRec || !input) {
            showToast('Voice search requires Chrome / Edge SpeechRecognition', 'error');
            return;
        }
        var rec = new SpeechRec();
        rec.lang = 'en-IN';
        showToast('🎙️ Listening for dish or kitchen name...', '');
        rec.onresult = function (evt) {
            if (evt.results && evt.results[0] && evt.results[0][0]) {
                input.value = evt.results[0][0].transcript;
                input.dispatchEvent(new Event('input'));
                window.saveRecentSearch();
            }
        };
        rec.start();
    };

    window.initLiveSearch = function (ctx) {
        var input = document.getElementById('spotlightSearchInput');
        var dropdown = document.getElementById('searchDropdown');
        if (!input || !dropdown) return;
        var timer = null;

        function showEmptySuggestions() {
            var recent = JSON.parse(localStorage.getItem('cwRecentSearches') || '[]');
            var popular = ['Biryani', 'Pizza', 'Burger', 'Dosa', 'Waffle', 'Brownie'];
            var html = '';
            if (recent.length) {
                html += '<div class="search-dd-heading">Recent Searches</div><div style="padding:8px 12px;display:flex;gap:6px;flex-wrap:wrap">' +
                    recent.map(function (r) { return '<a href="' + ctx + '/restaurants?q=' + encodeURIComponent(r) + '" class="sw-chip" style="padding:4px 10px;font-size:0.78rem">🕒 ' + escapeHtml(r) + '</a>'; }).join('') +
                    '</div>';
            }
            html += '<div class="search-dd-heading">Popular Near You</div><div style="padding:8px 12px;display:flex;gap:6px;flex-wrap:wrap">' +
                popular.map(function (p) { return '<a href="' + ctx + '/restaurants?q=' + encodeURIComponent(p) + '" class="sw-chip" style="padding:4px 10px;font-size:0.78rem">🔥 ' + escapeHtml(p) + '</a>'; }).join('') +
                '</div>';
            dropdown.innerHTML = html;
            dropdown.style.display = 'block';
        }

        input.addEventListener('focus', function () {
            if (input.value.trim().length < 2) showEmptySuggestions();
        });

        input.addEventListener('input', function () {
            clearTimeout(timer);
            var q = input.value.trim();
            if (q.length < 2) {
                showEmptySuggestions();
                return;
            }
            timer = setTimeout(function () {
                fetch(ctx + '/api/search?q=' + encodeURIComponent(q))
                    .then(function (r) { return r.json(); })
                    .then(function (data) {
                        var html = '';
                        if (data.restaurants && data.restaurants.length) {
                            html += '<div class="search-dd-heading">Restaurants</div>';
                            data.restaurants.forEach(function (r) {
                                html += '<a href="' + ctx + '/restaurant?id=' + r.id + '" class="search-dd-item">' +
                                    '<img src="' + escapeHtml(r.image) + '" alt="">' +
                                    '<div style="flex:1"><strong>' + escapeHtml(r.name) + '</strong><div class="muted" style="font-size:0.78rem">' + escapeHtml(r.cuisine) + '</div></div>' +
                                    '<span class="rating-pill">' + r.rating + ' ★</span>' +
                                    '</a>';
                            });
                        }
                        if (data.dishes && data.dishes.length) {
                            html += '<div class="search-dd-heading">Dishes</div>';
                            data.dishes.forEach(function (d) {
                                html += '<div class="search-dd-item" style="display:flex;align-items:center;gap:10px">' +
                                    '<a href="' + ctx + '/restaurant?id=' + d.restaurantId + '&highlight=' + d.itemId + '#dish-' + d.itemId + '" style="display:flex;align-items:center;gap:10px;flex:1;color:inherit;text-decoration:none">' +
                                        '<img src="' + escapeHtml(d.image) + '" alt="">' +
                                        '<div style="flex:1"><strong>' + escapeHtml(d.name) + '</strong><div class="muted" style="font-size:0.78rem">at ' + escapeHtml(d.restaurantName) + '</div></div>' +
                                        '<strong>₹' + d.price + '</strong>' +
                                    '</a>' +
                                    '<button type="button" class="sw-add-btn" style="padding:4px 10px;font-size:0.74rem" onclick="event.stopPropagation();addToCartAjax(\'' + ctx + '\',' + d.itemId + ',\'' + escapeHtml(d.name).replace(/'/g, "\\'") + '\',this)">+ ADD</button>' +
                                    '</div>';
                            });
                        }
                        if (!html) {
                            html = '<div style="padding:14px;text-align:center" class="muted">No matching restaurants or dishes. <a href="' + ctx + '/restaurants" style="color:var(--brand);font-weight:700">Browse all</a></div>';
                        }
                        dropdown.innerHTML = html;
                        dropdown.style.display = 'block';
                    }).catch(function () {});
            }, 200);
        });

        document.addEventListener('click', function (e) {
            if (!dropdown.contains(e.target) && e.target !== input) {
                dropdown.style.display = 'none';
            }
        });
    };

    /* ---------------- Real-Time Interactive Map & WebSocket Tracker ---------------- */
    window.connectOrderTracker = function (ctx, orderId, initGeo) {
        var protocol = window.location.protocol === 'https:' ? 'wss://' : 'ws://';
        var tokenQuery = (initGeo && initGeo.shareToken) ? '&token=' + encodeURIComponent(initGeo.shareToken) : '';
        var wsTokenQuery = (initGeo && initGeo.shareToken) ? '?token=' + encodeURIComponent(initGeo.shareToken) : '';
        var wsUrl = protocol + window.location.host + ctx + '/ws/track/' + orderId + wsTokenQuery;
        var wsStatusEl = document.getElementById('ws-connection-label');

        var map = null;
        var riderMarker = null;
        var routeLine = null;
        var actualTrailLine = null;
        var currentRider = initGeo ? { lat: initGeo.riderLat, lng: initGeo.riderLng } : null;
        var remainingSeconds = (initGeo && initGeo.etaMins) ? Number(initGeo.etaMins) * 60 : 900;
        var animFrameId = null;

        function buildRiderHtml(bearing) {
            var rot = Number(bearing || 0).toFixed(1);
            return '<div style="background:#FF5200;color:#fff;width:40px;height:40px;border-radius:50%;display:grid;place-items:center;font-size:19px;border:3px solid #fff;box-shadow:0 4px 14px rgba(255,82,0,0.55);transform:rotate(' + rot + 'deg);transition:transform 0.35s ease">🛵</div>';
        }

        if (window.L && document.getElementById('liveOrderMap') && initGeo) {
            map = window.MapService
                ? window.MapService.createMap('liveOrderMap', initGeo.riderLat, initGeo.riderLng, 14)
                : L.map('liveOrderMap').setView([initGeo.riderLat, initGeo.riderLng], 14);
            if (!window.MapService) {
                L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', { attribution: '© OpenStreetMap contributors' }).addTo(map);
            }

            var restIcon = L.divIcon({ html: '<div style="font-size:26px;filter:drop-shadow(0 2px 5px rgba(0,0,0,0.45))">🍳</div>', className: '', iconSize: [28, 28] });
            var custIcon = L.divIcon({ html: '<div style="font-size:26px;filter:drop-shadow(0 2px 5px rgba(0,0,0,0.45))">🏠</div>', className: '', iconSize: [28, 28] });
            var riderIcon = L.divIcon({ html: buildRiderHtml(initGeo.bearing || 0), className: '', iconSize: [40, 40], iconAnchor: [20, 20] });

            L.marker([initGeo.restLat, initGeo.restLng], { icon: restIcon }).addTo(map).bindPopup('Restaurant Kitchen');
            L.marker([initGeo.custLat, initGeo.custLng], { icon: custIcon }).addTo(map).bindPopup('Customer Doorstep');
            riderMarker = L.marker([initGeo.riderLat, initGeo.riderLng], { icon: riderIcon, zIndexOffset: 500 }).addTo(map).bindPopup('Delivery Partner (Live)');
            actualTrailLine = L.polyline([[initGeo.riderLat, initGeo.riderLng]], { color: '#16A34A', weight: 3.5, dashArray: '6 6', opacity: 0.85 }).addTo(map);
            routeLine = L.polyline([
                [initGeo.restLat, initGeo.restLng],
                [initGeo.riderLat, initGeo.riderLng],
                [initGeo.custLat, initGeo.custLng]
            ], { color: '#FF5200', weight: 4.5, opacity: 0.85 }).addTo(map);

            if (window.MapService) {
                window.MapService.fetchRoute(ctx, initGeo.restLat, initGeo.restLng, initGeo.custLat, initGeo.custLng, 15, 50)
                    .then(function (r) {
                        if (r && r.ok && Array.isArray(r.geometry) && r.geometry.length > 1) {
                            initGeo.osrmRoute = r.geometry;
                            routeLine.setLatLngs(r.geometry);
                            map.fitBounds(routeLine.getBounds(), { padding: [38, 38] });
                        }
                    }).catch(function () {});
            } else {
                map.fitBounds(routeLine.getBounds(), { padding: [36, 36] });
            }
        }

        function animateRiderSmoothly(targetLat, targetLng, bearing) {
            if (!riderMarker) return;
            var startLat = currentRider ? currentRider.lat : targetLat;
            var startLng = currentRider ? currentRider.lng : targetLng;
            var brg = bearing !== undefined ? bearing : (window.MapService ? window.MapService.bearingDegrees(startLat, startLng, targetLat, targetLng) : 0);
            riderMarker.setIcon(L.divIcon({ html: buildRiderHtml(brg), className: '', iconSize: [40, 40], iconAnchor: [20, 20] }));
            if (animFrameId) cancelAnimationFrame(animFrameId);
            var startTs = performance.now();
            var duration = 650;
            function step(now) {
                var t = Math.min(1, (now - startTs) / duration);
                var lat = startLat + (targetLat - startLat) * t;
                var lng = startLng + (targetLng - startLng) * t;
                riderMarker.setLatLng([lat, lng]);
                currentRider = { lat: lat, lng: lng };
                if (t < 1) animFrameId = requestAnimationFrame(step);
            }
            animFrameId = requestAnimationFrame(step);
        }

        var lastGpsPacketAt = Date.now();
        var lastRerouteAt = 0;
        var currentOrderStatus = '';

        function markLiveSignalFresh() {
            lastGpsPacketAt = Date.now();
            var sigEl = document.getElementById('gpsSignalHint');
            if (sigEl && sigEl.dataset.stale === '1') {
                sigEl.dataset.stale = '0';
                sigEl.textContent = '🛰️ Live GPS telemetry locked · Updating every few seconds';
            }
        }

        function updateMapRider(lat, lng, distKm, etaMins, bearing) {
            markLiveSignalFresh();
            var rLat = Number(lat), rLng = Number(lng);
            if (!Number.isFinite(rLat) || !Number.isFinite(rLng)) return;
            if (riderMarker && initGeo) {
                animateRiderSmoothly(rLat, rLng, bearing);
            }
            if (actualTrailLine) {
                var trail = actualTrailLine.getLatLngs();
                var lastPt = trail.length ? trail[trail.length - 1] : null;
                if (!lastPt || Math.abs(lastPt.lat - rLat) > 0.00003 || Math.abs(lastPt.lng - rLng) > 0.00003) {
                    actualTrailLine.addLatLng([rLat, rLng]);
                    if (trail.length > 200) {
                        trail.shift();
                        actualTrailLine.setLatLngs(trail);
                    }
                }
            }
            if (map && typeof map.getBounds === 'function') {
                var bounds = map.getBounds();
                if (bounds && !bounds.pad(-0.1).contains([rLat, rLng])) {
                    map.panTo([rLat, rLng], { animate: true });
                }
            }
            if (map && routeLine && initGeo && window.MapService && (Date.now() - lastRerouteAt > 10000)) {
                lastRerouteAt = Date.now();
                var toPickup = (currentOrderStatus === 'PLACED' || currentOrderStatus === 'CONFIRMED' || currentOrderStatus === 'PREPARING' || currentOrderStatus === 'READY');
                var tgtLat = toPickup ? initGeo.restLat : initGeo.custLat;
                var tgtLng = toPickup ? initGeo.restLng : initGeo.custLng;
                window.MapService.fetchRoute(ctx, rLat, rLng, tgtLat, tgtLng, 15, 50)
                    .then(function (r) {
                        if (r && r.ok && Array.isArray(r.geometry) && r.geometry.length > 1) {
                            routeLine.setLatLngs(r.geometry);
                        }
                    }).catch(function () {});
            }
            var mapStats = document.getElementById('live-map-stats');
            if (mapStats && distKm !== undefined) {
                mapStats.textContent = distKm + ' km away • ~' + etaMins + ' mins';
            }
            if (etaMins !== undefined && !isNaN(etaMins)) {
                remainingSeconds = Math.max(0, Number(etaMins) * 60);
                var ringNum = document.getElementById('ringEtaNum');
                if (ringNum) ringNum.textContent = etaMins + 'm';
            }
        }

        window.recenterTrackingMap = function () {
            if (!map || !initGeo) return;
            var pts = [[initGeo.restLat, initGeo.restLng], [initGeo.custLat, initGeo.custLng]];
            if (currentRider) pts.push([currentRider.lat, currentRider.lng]);
            map.fitBounds(L.latLngBounds(pts), { padding: [40, 40] });
        };

        // 20s signal staleness check ("Rider is catching signal...")
        setInterval(function () {
            var sigEl = document.getElementById('gpsSignalHint');
            if (!sigEl) return;
            var inTransit = currentOrderStatus === 'PICKED_UP' || currentOrderStatus === 'OUT_FOR_DELIVERY' || currentOrderStatus === 'NEARBY';
            if (inTransit && (Date.now() - lastGpsPacketAt) > 20000) {
                sigEl.dataset.stale = '1';
                sigEl.textContent = '📡 Rider is catching signal… (Using last known GPS coordinate)';
            }
        }, 4000);

        // Smooth 1-second live ETA countdown ticker
        setInterval(function () {
            var countdownEl = document.getElementById('live-eta-countdown');
            if (!countdownEl) return;
            if (remainingSeconds > 0) remainingSeconds--;
            var m = Math.floor(remainingSeconds / 60);
            var s = remainingSeconds % 60;
            countdownEl.textContent = remainingSeconds === 0 ? 'Arrived!' : (m + 'm ' + (s < 10 ? '0' : '') + s + 's');
        }, 1000);

        function fetchSnapshot() {
            fetch(ctx + '/track?orderId=' + orderId + tokenQuery + '&format=json', { headers: { 'Accept': 'application/json' } })
                .then(function (r) { return r.json(); })
                .then(function (data) { if (data && data.ok) applyLiveOrderUpdate(data); })
                .catch(function () {});
        }

        function updateRouteVisualizer(orderStatus) {
            var progressMap = {
                'PLACED': 10, 'CONFIRMED': 22, 'PREPARING': 40, 'READY': 56,
                'PICKED_UP': 68, 'OUT_FOR_DELIVERY': 82, 'NEARBY': 94, 'DELIVERED': 100,
                'CANCELLED': 0, 'FAILED': 0
            };
            var etaMap = {
                'PLACED': 'Confirming with restaurant...',
                'CONFIRMED': 'Order confirmed · Finding nearest rider...',
                'PREPARING': 'Chef is preparing your fresh meal',
                'READY': 'Order packed & ready for pickup',
                'PICKED_UP': 'Rider picked up your food from kitchen',
                'OUT_FOR_DELIVERY': 'Delivery partner is riding to your doorstep',
                'NEARBY': 'Rider is <300m away · Keep your OTP ready!',
                'DELIVERED': 'Delivered! Enjoy your meal 🎉',
                'CANCELLED': 'Order cancelled',
                'FAILED': 'Order failed'
            };
            var pct = progressMap[orderStatus] !== undefined ? progressMap[orderStatus] : 15;
            var fill = document.getElementById('route-progress-fill');
            var rider = document.getElementById('route-rider-pin');
            var etaLabel = document.getElementById('live-eta-text');
            if (fill) fill.style.width = pct + '%';
            if (rider) rider.style.left = 'calc(' + pct + '% - 18px)';
            if (etaLabel) etaLabel.textContent = etaMap[orderStatus] || '';
            if (orderStatus === 'DELIVERED') remainingSeconds = 0;
        }

        function applyLiveOrderUpdate(data) {
            currentOrderStatus = data.orderStatus || currentOrderStatus;
            var badge = document.getElementById('live-order-status-badge');
            if (badge) {
                badge.textContent = data.orderStatus.replace(/_/g, ' ');
                badge.className = 'status-chip status-' + data.orderStatus;
            }
            var payBadge = document.getElementById('live-payment-status-badge');
            if (payBadge && data.paymentStatus) {
                payBadge.textContent = data.paymentStatus;
                payBadge.className = 'status-chip status-' + data.paymentStatus;
            }
            var cancelBtn = document.getElementById('trackCancelBtn');
            if (cancelBtn) {
                var canStillCancel = (data.orderStatus === 'PLACED' || data.orderStatus === 'CONFIRMED' || data.orderStatus === 'PREPARING');
                cancelBtn.style.display = canStillCancel ? '' : 'none';
            }
            if (data.orderStatus === 'CANCELLED') {
                var banner = document.getElementById('cancelledOrderBanner');
                if (banner) banner.style.display = '';
                var refundMsg = document.getElementById('cancelledRefundMsg');
                if (refundMsg && data.paymentStatus === 'REFUNDED') {
                    refundMsg.textContent = '✓ Full refund has been initiated to your original payment method.';
                }
                var simBtn = document.getElementById('simDeliveryBtn');
                if (simBtn) simBtn.style.display = 'none';
                var sentence = document.getElementById('liveStatusSentence');
                if (sentence) sentence.textContent = 'This order has been cancelled.';
                remainingSeconds = 0;
            }
            updateRouteVisualizer(data.orderStatus);
            if (data.riderLat && data.riderLng) {
                updateMapRider(data.riderLat, data.riderLng, data.distanceKm, data.etaMins, data.bearing);
            }

            var stages = ['PLACED', 'CONFIRMED', 'PREPARING', 'READY', 'PICKED_UP', 'OUT_FOR_DELIVERY', 'NEARBY', 'DELIVERED'];
            var idx = stages.indexOf(data.orderStatus);
            stages.forEach(function (st, i) {
                var el = document.getElementById('step-' + st);
                if (!el) return;
                el.classList.remove('done', 'current');
                if (data.orderStatus === 'CANCELLED' || data.orderStatus === 'FAILED') return;
                if (i < idx) el.classList.add('done');
                else if (i === idx) el.classList.add(st === 'DELIVERED' ? 'done' : 'current');
            });
            if (data.partner) {
                var pBox = document.getElementById('live-partner-box');
                if (pBox) {
                    pBox.innerHTML =
                        '<div style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap">' +
                        '<div><strong>' + escapeHtml(data.partner.name) + ' · <span style="color:var(--green-dark)">' + escapeHtml(data.partner.rating || '4.9') + ' ★</span></strong>' +
                        '<div class="muted">' + escapeHtml(data.partner.vehicle) + ' • ' + escapeHtml(data.partner.phone) + '</div></div>' +
                        '<div style="display:flex;gap:8px;align-items:center">' +
                        '<a href="tel:' + escapeHtml(data.partner.phone || '') + '" class="btn btn-outline btn-sm">📞 Call Rider</a>' +
                        '<span class="status-chip status-' + escapeHtml(data.partner.deliveryStatus) + '">' + escapeHtml(data.partner.deliveryStatus.replace(/_/g, ' ')) + '</span>' +
                        '</div></div>';
                }
            }
            if (data.history && Array.isArray(data.history)) {
                var listEl = document.getElementById('live-history-list');
                if (listEl) {
                    listEl.innerHTML = data.history.map(function (h) {
                        return '<div style="padding:10px 0;border-bottom:1px solid #E2E8F0;display:flex;justify-content:space-between;gap:12px">' +
                            '<div><strong>' + escapeHtml(h.status.replace(/_/g, ' ')) + '</strong><div class="muted">' + escapeHtml(h.remarks || '') + '</div></div>' +
                            '<span class="muted" style="white-space:nowrap">' + escapeHtml(h.changedAt) + '</span>' +
                            '</div>';
                    }).join('');
                }
            }
        }

        var sseSource = null;
        function startSseFallback() {
            if (sseSource || typeof EventSource === 'undefined') return;
            try {
                sseSource = new EventSource(ctx + '/api/track-stream?orderId=' + orderId + tokenQuery);
                sseSource.addEventListener('update', function (evt) {
                    var d = JSON.parse(evt.data);
                    updateMapRider(d.riderLat, d.riderLng, d.distanceKm, d.etaMins, d.bearing);
                    updateRouteVisualizer(d.orderStatus);
                });
            } catch (e) {}
        }

        try {
            var ws = new WebSocket(wsUrl);
            ws.onopen = function () { if (wsStatusEl) wsStatusEl.textContent = 'Live WebSocket Connected'; };
            ws.onmessage = function (evt) {
                try {
                    var msg = JSON.parse(evt.data);
                    if (msg.type === 'LOCATION') {
                        updateMapRider(msg.lat, msg.lng, msg.distanceKm, msg.etaMins, msg.bearing);
                    } else {
                        showToast('Live update: ' + (msg.remarks || msg.orderStatus), 'success');
                        fetchSnapshot();
                    }
                } catch (e) {}
            };
            ws.onclose = function () {
                if (wsStatusEl) wsStatusEl.textContent = 'SSE + Polling Active';
                startSseFallback();
            };
            ws.onerror = function () { startSseFallback(); };
        } catch (e) {
            startSseFallback();
        }

        fetchSnapshot();
        setInterval(fetchSnapshot, 5000);
        window._activeTrackGeo = initGeo;
        window._activeTrackMap = map;
    };

    var simRunning = false;
    window.startSimulatedDelivery = function (ctx, orderId) {
        if (simRunning) {
            showToast('Delivery simulation already in progress!', '');
            return;
        }
        var geo = window._activeTrackGeo;
        if (!geo) return;
        simRunning = true;
        showToast('🎬 Starting live route simulation along real roads...', 'success');

        var ptsPromise = (geo.osrmRoute && geo.osrmRoute.length >= 2)
            ? Promise.resolve(geo.osrmRoute)
            : (window.MapService
                ? window.MapService.fetchRoute(ctx, geo.restLat, geo.restLng, geo.custLat, geo.custLng, 15, 50).then(function (r) { return r.geometry || [[geo.restLat, geo.restLng], [geo.custLat, geo.custLng]]; })
                : Promise.resolve([[geo.restLat, geo.restLng], [geo.custLat, geo.custLng]]));

        ptsPromise.then(function (pts) {
            var totalSteps = 16;
            var sampled = [];
            for (var s = 0; s <= totalSteps; s++) {
                var idx = Math.min(pts.length - 1, Math.round((s / totalSteps) * (pts.length - 1)));
                sampled.push(pts[idx]);
            }
            var i = 0;
            function tick() {
                if (i >= sampled.length) { simRunning = false; return; }
                var p = sampled[i];
                var prev = i > 0 ? sampled[i - 1] : p;
                var brg = window.MapService ? window.MapService.bearingDegrees(prev[0], prev[1], p[0], p[1]) : 0;
                var pct = i / totalSteps;
                var st = null;
                var rem = '';
                if (i === 1) { st = 'PREPARING'; rem = 'Demo: Kitchen fired your order'; }
                else if (i === 3) { st = 'READY'; rem = 'Demo: Packed & awaiting pickup'; }
                else if (i === 5) { st = 'PICKED_UP'; rem = 'Demo: Rider picked up order'; }
                else if (i === 8) { st = 'OUT_FOR_DELIVERY'; rem = 'Demo: Riding along main road'; }
                else if (pct >= 0.85 && pct < 1.0) { st = 'NEARBY'; rem = 'Demo Geofence: <300m from doorstep!'; }
                else if (i === totalSteps) { st = 'DELIVERED'; rem = 'Demo: Delivered cleanly at doorstep!'; }

                var body = new URLSearchParams({ action: 'simulateStep', orderId: orderId, lat: p[0], lng: p[1], bearing: brg });
                if (st) body.set('status', st);
                if (rem) body.set('remark', rem);

                fetch(ctx + '/track', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/x-www-form-urlencoded', 'X-Requested-With': 'XMLHttpRequest' },
                    body: body.toString()
                }).catch(function () {});

                i++;
                if (i < sampled.length) setTimeout(tick, 1050);
                else simRunning = false;
            }
            tick();
        });
    };

    window.triggerOrderSos = function (ctx, orderId) {
        if (!confirm('Trigger emergency SOS alert for Order #' + orderId + '? CraveKart Safety Desk will be alerted immediately.')) return;
        var body = new URLSearchParams({ action: 'sos', orderId: orderId });
        fetch(ctx + '/track', {
            method: 'POST',
            headers: { 'Content-Type': 'application/x-www-form-urlencoded', 'X-Requested-With': 'XMLHttpRequest' },
            body: body.toString()
        }).then(function (r) { return r.json(); })
          .then(function (d) { showToast(d.message || 'SOS alert sent!', d.ok ? 'success' : 'error'); });
    };

    window.shareTrackingLink = function (ctx, orderId) {
        var body = new URLSearchParams({ action: 'refreshShare', orderId: orderId });
        fetch(ctx + '/track', {
            method: 'POST',
            headers: { 'Content-Type': 'application/x-www-form-urlencoded', 'X-Requested-With': 'XMLHttpRequest' },
            body: body.toString()
        }).then(function (r) { return r.json(); })
          .then(function (d) {
              if (d.ok && d.shareUrl) {
                  if (navigator.clipboard) navigator.clipboard.writeText(d.shareUrl).catch(function () {});
                  prompt('Expiring 12h live tracking link (copied to clipboard):', d.shareUrl);
              }
          });
    };

    /* ---------------- Delivery Partner Live GPS Broadcast (WebSocket + HTTP Fallback) ---------------- */
    window.pushRiderHop = function (ctx, orderId) {
        var body = new URLSearchParams({ action: 'updateLocation', orderId: orderId, mode: 'hop', ajax: '1' });
        fetch(ctx + '/delivery', {
            method: 'POST',
            headers: { 'Content-Type': 'application/x-www-form-urlencoded', 'X-Requested-With': 'XMLHttpRequest' },
            body: body.toString()
        }).then(function (r) { return r.json(); })
          .then(function (d) {
              if (d.ok) showToast('📡 Live GPS pushed! Rider is ' + d.distanceKm + ' km away (~' + d.etaMins + 'm)', 'success');
          });
    };

    var gpsWatchId = null;
    var gpsSocket = null;
    var lastGpsSentTs = 0;
    window.toggleLiveBrowserGps = function (ctx, orderId, btn) {
        if (!navigator.geolocation) {
            showToast('Geolocation unavailable in this browser', 'error');
            return;
        }
        if (gpsWatchId !== null) {
            navigator.geolocation.clearWatch(gpsWatchId);
            gpsWatchId = null;
            if (gpsSocket) { try { gpsSocket.close(); } catch (e) {} gpsSocket = null; }
            btn.textContent = '📡 Stream Live GPS (WS 3-5s)';
            showToast('Stopped live GPS streaming', '');
            return;
        }

        var protocol = window.location.protocol === 'https:' ? 'wss://' : 'ws://';
        try {
            gpsSocket = new WebSocket(protocol + window.location.host + ctx + '/ws/track/' + orderId);
        } catch (e) { gpsSocket = null; }

        btn.textContent = '🟢 Streaming GPS via WebSocket (Stop)';
        gpsWatchId = navigator.geolocation.watchPosition(function (pos) {
            var now = Date.now();
            if (now - lastGpsSentTs < 3000) return; // 3-5s cadence
            lastGpsSentTs = now;
            var lat = pos.coords.latitude;
            var lng = pos.coords.longitude;
            var hdg = pos.coords.heading || 0;

            if (gpsSocket && gpsSocket.readyState === 1) {
                gpsSocket.send(JSON.stringify({ type: 'GPS_UPDATE', orderId: orderId, lat: lat, lng: lng, bearing: hdg }));
                showToast('📡 WebSocket GPS ping streamed', 'success');
            } else {
                var body = new URLSearchParams({ action: 'updateLocation', orderId: orderId, lat: lat, lng: lng, ajax: '1' });
                fetch(ctx + '/delivery', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/x-www-form-urlencoded', 'X-Requested-With': 'XMLHttpRequest' },
                    body: body.toString()
                });
            }
        }, function () {
            showToast('GPS permission denied', 'error');
        }, { enableHighAccuracy: true, maximumAge: 3000 });
    };

    window.connectDispatchFeed = function (ctx) {
        var protocol = window.location.protocol === 'https:' ? 'wss://' : 'ws://';
        var wsUrl = protocol + window.location.host + ctx + '/ws/dispatch';
        var label = document.getElementById('dispatch-ws-label');
        try {
            var ws = new WebSocket(wsUrl);
            ws.onopen = function () { if (label) label.textContent = 'Live Dispatch Connected'; };
            ws.onmessage = function (evt) {
                try {
                    var data = JSON.parse(evt.data);
                    showToast('🔔 ' + (data.message || 'Live order update'), 'success');
                    setTimeout(function () { window.location.reload(); }, 1100);
                } catch (e) {}
            };
            ws.onclose = function () { if (label) label.textContent = 'Dispatch Offline'; };
        } catch (e) {}
    };

    /* ---------------- Near Me Clustered Map & Search This Area ---------------- */
    var nearMeMap = null;
    var nearMeCluster = null;

    window.toggleExploreView = function (mode) {
        var grid = document.getElementById('mainRestGrid');
        var shell = document.getElementById('nearMeMapShell');
        var btnList = document.getElementById('btnListView');
        var btnMap = document.getElementById('btnMapView');
        if (!grid || !shell) return;
        var isMap = mode === 'map';
        grid.style.display = isMap ? 'none' : 'grid';
        shell.style.display = isMap ? 'block' : 'none';
        if (btnList) btnList.classList.toggle('active', !isMap);
        if (btnMap) btnMap.classList.toggle('active', isMap);
        if (isMap) initNearMeMap(window.CRAVEKART_CTX || '');
    };

    function showMapMiniCard(ctx, r) {
        var card = document.getElementById('mapMiniCard');
        if (!card) return;
        var badge = r.serviceable
            ? '<span class="status-chip status-DELIVERED">' + r.etaMins + ' mins · ' + r.distanceKm + ' km</span>'
            : '<span class="out-of-range-pill">Outside Zone (' + r.distanceKm + ' km)</span>';
        card.innerHTML =
            '<img src="' + escapeHtml(r.imageUrl || '') + '" alt="" onerror="this.src=\'https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=400&q=80\'">' +
            '<div style="flex:1;min-width:0">' +
            '<div style="display:flex;justify-content:space-between;gap:6px;align-items:center">' +
            '<strong style="font-size:0.95rem;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">' + escapeHtml(r.name) + '</strong>' +
            '<span class="rating-pill">' + r.rating + ' ★</span></div>' +
            '<div class="muted" style="font-size:0.78rem;margin:2px 0 6px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">' + escapeHtml(r.cuisine) + '</div>' +
            '<div style="display:flex;justify-content:space-between;align-items:center;gap:6px">' + badge +
            '<a href="' + ctx + '/restaurant?id=' + r.id + '" class="btn btn-primary btn-sm" style="padding:5px 10px;font-size:0.76rem">Menu →</a></div></div>';
        card.style.display = 'flex';
    }

    function renderNearMeMarkers(ctx, list) {
        if (!nearMeMap || !window.L) return;
        if (nearMeCluster) {
            nearMeMap.removeLayer(nearMeCluster);
        }
        nearMeCluster = (typeof L.markerClusterGroup === 'function')
            ? L.markerClusterGroup({ maxClusterRadius: 45 })
            : L.layerGroup();

        list.forEach(function (r) {
            var color = !r.open ? '#64748B' : (r.serviceable ? '#FF5200' : '#DC2626');
            var icon = L.divIcon({
                html: '<div style="background:' + color + ';color:#fff;padding:4px 9px;border-radius:999px;font-size:11px;font-weight:800;white-space:nowrap;border:2px solid #fff;box-shadow:0 3px 10px rgba(0,0,0,0.3)">★ ' + r.rating + ' · ' + escapeHtml(r.name.split(' ')[0]) + '</div>',
                className: '',
                iconSize: [90, 26],
                iconAnchor: [45, 13]
            });
            var m = L.marker([r.lat, r.lng], { icon: icon });
            m.on('click', function () { showMapMiniCard(ctx, r); });
            nearMeCluster.addLayer(m);
        });
        nearMeMap.addLayer(nearMeCluster);
    }

    window.searchNearMeBounds = function (ctx) {
        if (!nearMeMap) return;
        var b = nearMeMap.getBounds();
        var url = (ctx || '') + '/api/map?action=nearby'
            + '&south=' + b.getSouth() + '&north=' + b.getNorth()
            + '&west=' + b.getWest() + '&east=' + b.getEast();
        fetch(url).then(function (r) { return r.json(); }).then(function (d) {
            if (!d.ok) return;
            renderNearMeMarkers(ctx, d.restaurants || []);
            showToast('Found ' + (d.restaurants || []).length + ' kitchens in visible map area', 'success');
        }).catch(function () {});
    };

    window.initNearMeMap = function (ctx) {
        var el = document.getElementById('nearMeMap');
        if (!el || !window.MapService || !window.L) return;
        var initLat = Number(el.getAttribute('data-user-lat')) || 12.9166;
        var initLng = Number(el.getAttribute('data-user-lng')) || 77.6101;
        if (!nearMeMap) {
            nearMeMap = window.MapService.createMap('nearMeMap', initLat, initLng, 13);
            var meIcon = L.divIcon({
                html: '<div style="background:#0F172A;color:#fff;width:28px;height:28px;border-radius:50%;display:grid;place-items:center;font-size:14px;border:3px solid #FF5200;box-shadow:0 3px 10px rgba(0,0,0,0.4)">📍</div>',
                className: '',
                iconSize: [28, 28]
            });
            L.marker([initLat, initLng], { icon: meIcon }).addTo(nearMeMap).bindPopup('Your Delivery Location');
            fetch((ctx || '') + '/api/map?action=nearby')
                .then(function (r) { return r.json(); })
                .then(function (d) { if (d.ok) renderNearMeMarkers(ctx, d.restaurants || []); });
        } else {
            setTimeout(function () { nearMeMap.invalidateSize(); }, 150);
        }
    };

    document.addEventListener('DOMContentLoaded', function () {
        initHeroSlider();
    });
})();
