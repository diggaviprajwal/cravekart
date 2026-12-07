(function () {
    'use strict';

    /**
     * CraveKart Frontend MapService
     * Wraps Leaflet + OpenStreetMap + Nominatim + OSRM behind a unified interface
     * so map/routing providers can be swapped in cravekart.properties without touching views.
     */
    var ctxPath = window.CRAVEKART_CTX || '';

    function getTileConfig() {
        return {
            url: 'https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',
            attribution: '© OpenStreetMap contributors'
        };
    }

    function createMap(elId, lat, lng, zoom) {
        var el = typeof elId === 'string' ? document.getElementById(elId) : elId;
        if (!el || !window.L) return null;
        var map = L.map(el, { scrollWheelZoom: false }).setView([lat || 12.9166, lng || 77.6101], zoom || 14);
        var cfg = getTileConfig();
        L.tileLayer(cfg.url, { attribution: cfg.attribution, maxZoom: 19 }).addTo(map);
        setTimeout(function () { map.invalidateSize(); }, 180);
        return map;
    }

    function parseAddressPayload(geo) {
        var addr = (geo && geo.address) ? geo.address : {};
        var lineParts = [];
        if (addr.house_number) lineParts.push(addr.house_number);
        if (addr.road) lineParts.push(addr.road);
        var area = addr.suburb || addr.neighbourhood || addr.residential || addr.road || addr.town || 'Current Location';
        var city = addr.city || addr.town || addr.state_district || addr.county || 'Bengaluru';
        var state = addr.state || 'Karnataka';
        var pincode = addr.postcode || '560001';
        var line1 = lineParts.length ? lineParts.join(', ') : (area + ', ' + city);
        return {
            ok: true,
            area: area,
            city: city,
            state: state,
            pincode: pincode,
            line1: line1,
            displayName: (geo && geo.display_name) ? geo.display_name : (area + ', ' + city)
        };
    }

    function reverseGeocode(ctx, lat, lng) {
        var base = ctx !== undefined ? ctx : ctxPath;
        return fetch(base + '/api/map?action=reverse&lat=' + encodeURIComponent(lat) + '&lon=' + encodeURIComponent(lng) + '&lng=' + encodeURIComponent(lng))
            .then(function (r) { return r.json(); })
            .then(function (geo) {
                if (geo && (geo.address || geo.display_name)) {
                    return parseAddressPayload(geo);
                }
                throw new Error('empty proxy');
            })
            .catch(function () {
                return fetch('https://nominatim.openstreetmap.org/reverse?format=json&addressdetails=1&lat=' + lat + '&lon=' + lng)
                    .then(function (r) { return r.json(); })
                    .then(parseAddressPayload)
                    .catch(function () {
                        return { ok: false, area: 'Pinned Spot', city: 'Bengaluru', state: 'Karnataka', pincode: '560001', line1: 'Pinned Location', displayName: 'Pinned Spot' };
                    });
            });
    }

    function searchPlaces(ctx, query) {
        var base = ctx !== undefined ? ctx : ctxPath;
        return fetch(base + '/api/map?action=geocode&q=' + encodeURIComponent(query))
            .then(function (r) { return r.json(); })
            .then(function (list) {
                if (Array.isArray(list) && list.length) return list;
                throw new Error('empty');
            })
            .catch(function () {
                return fetch('https://nominatim.openstreetmap.org/search?format=json&addressdetails=1&limit=5&countrycodes=in&q=' + encodeURIComponent(query))
                    .then(function (r) { return r.json(); })
                    .catch(function () { return []; });
            });
    }

    function fetchRoute(ctx, fromLat, fromLng, toLat, toLng, prepMins, radiusKm) {
        var base = ctx !== undefined ? ctx : ctxPath;
        var url = base + '/api/map?action=route'
            + '&fromLat=' + encodeURIComponent(fromLat)
            + '&fromLng=' + encodeURIComponent(fromLng)
            + '&toLat=' + encodeURIComponent(toLat)
            + '&toLng=' + encodeURIComponent(toLng)
            + '&prepMins=' + encodeURIComponent(prepMins || 15)
            + '&radiusKm=' + encodeURIComponent(radiusKm || 8.5);
        return fetch(url).then(function (r) { return r.json(); });
    }

    function initPinPicker(mapId, opts) {
        opts = opts || {};
        var map = createMap(mapId, opts.lat || 12.9166, opts.lng || 77.6101, opts.zoom || 15);
        if (!map) return null;

        var markerIcon = L.divIcon({
            html: '<div style="font-size:28px;line-height:1;filter:drop-shadow(0 3px 6px rgba(0,0,0,0.35))">' + (opts.emoji || '📍') + '</div>',
            className: '',
            iconSize: [28, 32],
            iconAnchor: [14, 30]
        });

        var marker = L.marker([opts.lat || 12.9166, opts.lng || 77.6101], {
            draggable: true,
            icon: markerIcon
        }).addTo(map);

        var radiusCircle = null;
        if (opts.radiusKm) {
            radiusCircle = L.circle([opts.lat || 12.9166, opts.lng || 77.6101], {
                radius: Number(opts.radiusKm) * 1000,
                color: '#FF5200',
                fillColor: '#FF5200',
                fillOpacity: 0.08,
                weight: 1.5
            }).addTo(map);
        }

        function handleMove(lat, lng) {
            if (radiusCircle) radiusCircle.setLatLng([lat, lng]);
            if (typeof opts.onChange === 'function') {
                opts.onChange(Number(lat).toFixed(6), Number(lng).toFixed(6));
            }
        }

        marker.on('dragend', function () {
            var pos = marker.getLatLng();
            handleMove(pos.lat, pos.lng);
        });
        map.on('click', function (e) {
            marker.setLatLng(e.latlng);
            handleMove(e.latlng.lat, e.latlng.lng);
        });

        return {
            map: map,
            marker: marker,
            radiusCircle: radiusCircle,
            setPoint: function (lat, lng, radiusKm) {
                var latlng = [Number(lat), Number(lng)];
                marker.setLatLng(latlng);
                map.setView(latlng, Math.max(map.getZoom(), 14));
                if (radiusCircle) {
                    radiusCircle.setLatLng(latlng);
                    if (radiusKm) radiusCircle.setRadius(Number(radiusKm) * 1000);
                }
            }
        };
    }

    function haversineKm(lat1, lng1, lat2, lng2) {
        var R = 6371;
        var dLat = (lat2 - lat1) * Math.PI / 180;
        var dLng = (lng2 - lng1) * Math.PI / 180;
        var a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
            + Math.cos(lat1 * Math.PI / 180) * Math.cos(lat2 * Math.PI / 180)
            * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return Math.round(R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)) * 10) / 10;
    }

    function bearingDegrees(lat1, lng1, lat2, lng2) {
        var toRad = Math.PI / 180;
        var phi1 = lat1 * toRad;
        var phi2 = lat2 * toRad;
        var dLambda = (lng2 - lng1) * toRad;
        var y = Math.sin(dLambda) * Math.cos(phi2);
        var x = Math.cos(phi1) * Math.sin(phi2) - Math.sin(phi1) * Math.cos(phi2) * Math.cos(dLambda);
        return (Math.atan2(y, x) * 180 / Math.PI + 360) % 360;
    }

    window.MapService = {
        createMap: createMap,
        reverseGeocode: reverseGeocode,
        searchPlaces: searchPlaces,
        fetchRoute: fetchRoute,
        initPinPicker: initPinPicker,
        haversineKm: haversineKm,
        bearingDegrees: bearingDegrees
    };
})();
