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

    // Real-Time Two-Way Conversational Voice Agent (Web Speech API + Web Audio API Barge-In)
    var activeRecognition = null;
    var activeSpeechBtn = null;
    var awaitingCartConfirm = false;
    var lastRequestedQty = 1;
    var voiceLang = 'en-IN';
    var jarvisMode = false;
    var convState = 'IDLE'; // IDLE | LISTENING | THINKING | SPEAKING
    var recognitionGen = 0;
    var speechQueue = [];
    var speechQueueDoneCb = null;
    var speechStallTimer = null;
    var pauseSubmitTimer = null;
    var lastSubmittedText = '';
    var lastSubmittedAt = 0;
    var consecutiveErrors = 0;
    var consecutiveNoSpeech = 0;
    var aiVoiceEnabled = null;
    var activeTtsAudio = null;
    var activeTtsAbort = null;
    var activeTtsAborts = [];
    var speechPipelineGen = 0;
    var activePipeline = null;
    var ttsBlobCache = {};

    // Pre-warm SpeechSynthesis voice list on browsers where getVoices() loads asynchronously
    if (window.speechSynthesis && typeof window.speechSynthesis.getVoices === 'function') {
        try {
            window.speechSynthesis.getVoices();
            if ('onvoiceschanged' in window.speechSynthesis) {
                window.speechSynthesis.onvoiceschanged = function () {
                    window.speechSynthesis.getVoices();
                };
            }
        } catch (e) {}
    }

    // Web Audio API barge-in (interruption) monitor state
    var bargeInSupported = !!(navigator.mediaDevices && navigator.mediaDevices.getUserMedia && (window.AudioContext || window.webkitAudioContext));
    var bargeStream = null;
    var bargeAudioCtx = null;
    var bargeAnalyser = null;
    var bargeRafId = null;
    var bargeNoiseFloor = 0.015;
    var bargeSpeechFrames = 0;
    var speechStartedAt = 0;

    function detectAppCtx() {
        if (typeof window.CRAVEKART_CTX === 'string') return window.CRAVEKART_CTX;
        try {
            var m = window.location.pathname.match(/^(\/[^\/]+)/);
            if (m && m[1] === '/FoodDeliveryApp') return '/FoodDeliveryApp';
        } catch (e) {}
        return '';
    }

    function ensureCsrfSession() {
        var ctx = detectAppCtx();
        window.CRAVEKART_CTX = ctx;
        if (window.CRAVEKART_CSRF && aiVoiceEnabled !== null) return Promise.resolve(window.CRAVEKART_CSRF);
        return fetch(ctx + '/api/voice-chat?action=session', { headers: { 'Accept': 'application/json' } })
            .then(function (r) { return r.json(); })
            .then(function (d) {
                if (d && d.csrfToken) window.CRAVEKART_CSRF = d.csrfToken;
                if (d && typeof d.aiPowered === 'boolean') aiVoiceEnabled = d.aiPowered;
                return window.CRAVEKART_CSRF || '';
            }).catch(function () { return window.CRAVEKART_CSRF || ''; });
    }

    function voicePost(body) {
        return ensureCsrfSession().then(function (csrf) {
            var ctx = detectAppCtx();
            var hdrs = { 'Content-Type': 'application/x-www-form-urlencoded', 'Accept': 'application/json' };
            if (csrf) hdrs['X-CSRF-Token'] = csrf;
            return fetch(ctx + '/api/voice-chat', {
                method: 'POST',
                headers: hdrs,
                body: body
            }).then(function (r) { return r.json(); });
        });
    }

    function escChatHtml(str) {
        return String(str || '').replace(/[&<>"']/g, function (m) {
            return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m];
        });
    }

    function formatForSpeech(text) {
        var s = String(text || '');
        var hasKn = /[\u0C80-\u0CFF]/.test(s);
        if (s.indexOf('```') !== -1) {
            s = s.replace(/```[\s\S]*?```/g, hasKn ? ' ಕೋಡ್ ಅನ್ನು ಚಾಟ್‌ನಲ್ಲಿ ನೀಡಿದ್ದೇನೆ. ' : ' I have shared the code in the chat window. ');
            var openFence = s.indexOf('```');
            if (openFence !== -1) s = s.slice(0, openFence);
        }
        return s
            .replace(/\*\*([^*]+)\*\*/g, '$1')
            .replace(/\*([^*]+)\*/g, '$1')
            .replace(/`/g, '')
            .replace(/^#+\s*/gm, '')
            .replace(/₹\s*([0-9]+)(?:\.00)?/g, function (_, n) { return n + (hasKn ? ' ರೂಪಾಯಿ' : ' rupees'); })
            .replace(/×/g, ' ')
            .replace(/[✓✕•⭐🎉📍🍽️💰👉🚙🍛🫓😋🛵✨😄]/g, ' ')
            .replace(/·/g, ', ')
            .replace(/>=/g, 'at least ')
            .replace(/\s+/g, ' ')
            .trim();
    }

    function setVoiceHint(msg) {
        var el = document.getElementById('helpChatVoiceHint');
        if (!el) return;
        if (msg) {
            el.textContent = msg;
            el.classList.add('show');
        } else {
            el.textContent = '';
            el.classList.remove('show');
        }
    }

    function syncJarvisButton() {
        var btn = document.getElementById('helpVoiceAiToggle');
        if (!btn) return;
        btn.textContent = jarvisMode ? '🎙️ Voice AI: ON' : '🗣️ Voice AI: OFF';
        btn.style.background = jarvisMode ? '#FFFFFF' : 'rgba(255,255,255,0.2)';
        btn.style.color = jarvisMode ? '#EA580C' : '#FFFFFF';
    }

    function pickNaturalVoice(lang, text) {
        if (!window.speechSynthesis || typeof window.speechSynthesis.getVoices !== 'function') return null;
        var voices = window.speechSynthesis.getVoices() || [];
        if (!voices.length) return null;

        var wantKn = /[\u0C80-\u0CFF]/.test(text || '') || (lang || '').toLowerCase().indexOf('kn') === 0;
        var bestKn = null;
        var bestKnScore = -1;
        var bestIndian = null;
        var bestIndianScore = -1;
        var bestFallback = null;
        var bestFallbackScore = -1;

        for (var i = 0; i < voices.length; i++) {
            var v = voices[i];
            var vLang = (v.lang || '').toLowerCase().replace('_', '-');
            var vName = (v.name || '').toLowerCase();

            if (wantKn && (vLang === 'kn-in' || vLang.indexOf('kn') === 0 || vName.indexOf('kannada') !== -1 || vName.indexOf('sapna') !== -1 || vName.indexOf('gagan') !== -1)) {
                var ksc = 200;
                if (vName.indexOf('sapna') !== -1 || vName.indexOf('gagan') !== -1) ksc += 60;
                if (vName.indexOf('google') !== -1) ksc += 55;
                if (vName.indexOf('natural') !== -1 || vName.indexOf('online') !== -1) ksc += 45;
                if (ksc > bestKnScore) { bestKnScore = ksc; bestKn = v; }
                continue;
            }

            var isIndian = (vLang === 'en-in' || vLang.indexOf('en-in-') === 0
                || vName.indexOf('(india)') !== -1 || vName.indexOf('indian') !== -1
                || vName.indexOf('neerja') !== -1 || vName.indexOf('prabhat') !== -1
                || vName.indexOf('heera') !== -1 || vName.indexOf('ravi') !== -1
                || vName.indexOf('rishi') !== -1 || vName.indexOf('veena') !== -1
                || vName.indexOf('kalpana') !== -1 || vName.indexOf('hemant') !== -1);

            if (isIndian) {
                var isc = 100;
                if (vName.indexOf('neerja') !== -1 || vName.indexOf('prabhat') !== -1) isc += 60;
                if (vName.indexOf('google') !== -1) isc += 55;
                if (vName.indexOf('natural') !== -1 || vName.indexOf('online') !== -1) isc += 45;
                if (vName.indexOf('heera') !== -1 || vName.indexOf('ravi') !== -1 || vName.indexOf('rishi') !== -1 || vName.indexOf('veena') !== -1) isc += 30;
                if (v.localService === false) isc += 10;
                if (isc > bestIndianScore) {
                    bestIndianScore = isc;
                    bestIndian = v;
                }
                continue;
            }

            if (vLang.indexOf('en') !== 0) continue;
            var fsc = vLang.indexOf('en-gb') === 0 ? 40 : (vLang.indexOf('en-au') === 0 ? 30 : 15);
            if (vName.indexOf('natural') !== -1 || vName.indexOf('online') !== -1) fsc += 25;
            if (vName.indexOf('google') !== -1) fsc += 15;
            if (fsc > bestFallbackScore) {
                bestFallbackScore = fsc;
                bestFallback = v;
            }
        }
        return (wantKn && bestKn) ? bestKn : (bestIndian || bestFallback);
    }

    function splitIntoNaturalSentences(text, maxChunkLen) {
        var clean = formatForSpeech(text);
        if (!clean) return [];
        var raw = clean.match(/[^.!?\u0964\n]+(?:[.!?\u0964\n]+|$)/g) || [clean];
        var chunks = [];
        var limit = maxChunkLen || 175;
        for (var i = 0; i < raw.length; i++) {
            var part = raw[i].trim();
            if (!part) continue;
            if (part.length <= limit) {
                chunks.push(part);
            } else {
                var sub = part;
                while (sub.length > limit) {
                    var cut = sub.lastIndexOf(',', limit);
                    if (cut < 35) cut = sub.lastIndexOf(' ', limit);
                    if (cut < 35) cut = limit;
                    chunks.push(sub.slice(0, cut + 1).trim());
                    sub = sub.slice(cut + 1).trim();
                }
                if (sub) chunks.push(sub);
            }
        }
        return chunks.length ? chunks : [clean];
    }

    // Initialize Web Audio API microphone monitor so speaking interrupts TTS mid-sentence
    function initBargeInMonitor() {
        if (!bargeInSupported || bargeAnalyser) return;
        navigator.mediaDevices.getUserMedia({
            audio: { echoCancellation: true, noiseSuppression: true, autoGainControl: true }
        }).then(function (stream) {
            if (!jarvisMode) {
                stream.getTracks().forEach(function (t) { t.stop(); });
                return;
            }
            bargeStream = stream;
            var Ctx = window.AudioContext || window.webkitAudioContext;
            bargeAudioCtx = new Ctx();
            var src = bargeAudioCtx.createMediaStreamSource(stream);
            bargeAnalyser = bargeAudioCtx.createAnalyser();
            bargeAnalyser.fftSize = 512;
            src.connect(bargeAnalyser);
            runBargeInTick();
        }).catch(function () {
            bargeInSupported = false;
        });
    }

    function runBargeInTick() {
        if (!jarvisMode || !bargeAnalyser) {
            bargeRafId = null;
            return;
        }
        var data = new Uint8Array(bargeAnalyser.fftSize);
        bargeAnalyser.getByteTimeDomainData(data);
        var sumSq = 0;
        for (var i = 0; i < data.length; i++) {
            var norm = (data[i] - 128) / 128;
            sumSq += norm * norm;
        }
        var rms = Math.sqrt(sumSq / data.length);

        if (convState !== 'SPEAKING') {
            bargeNoiseFloor = bargeNoiseFloor * 0.92 + rms * 0.08;
            bargeSpeechFrames = 0;
        } else if (Date.now() - speechStartedAt > 420) {
            var threshold = Math.max(0.06, bargeNoiseFloor * 3.1);
            if (rms > threshold) {
                bargeSpeechFrames++;
                if (bargeSpeechFrames >= 4) {
                    // User interrupted assistant mid-sentence -> immediately stop TTS and listen
                    bargeSpeechFrames = 0;
                    window.stopHelpSpeech();
                    setVoiceHint('Listening… go ahead!');
                    startListeningSession(true);
                }
            } else {
                bargeSpeechFrames = Math.max(0, bargeSpeechFrames - 1);
            }
        }
        bargeRafId = setTimeout(runBargeInTick, 75);
    }

    function teardownBargeInMonitor() {
        if (bargeRafId) { clearTimeout(bargeRafId); bargeRafId = null; }
        bargeSpeechFrames = 0;
        if (bargeStream) {
            try { bargeStream.getTracks().forEach(function (t) { t.stop(); }); } catch (e) {}
            bargeStream = null;
        }
        if (bargeAudioCtx && typeof bargeAudioCtx.close === 'function') {
            try { bargeAudioCtx.close(); } catch (e) {}
        }
        bargeAudioCtx = null;
        bargeAnalyser = null;
    }

    window.stopHelpSpeech = function () {
        speechPipelineGen++;
        activePipeline = null;
        speechQueue = [];
        speechQueueDoneCb = null;
        if (speechStallTimer) { clearTimeout(speechStallTimer); speechStallTimer = null; }
        if (activeTtsAbort) {
            try { activeTtsAbort.abort(); } catch (e) {}
            activeTtsAbort = null;
        }
        while (activeTtsAborts.length) {
            var ac = activeTtsAborts.pop();
            try { ac.abort(); } catch (e) {}
        }
        if (activeTtsAudio) {
            try {
                activeTtsAudio.onended = null;
                activeTtsAudio.onerror = null;
                activeTtsAudio.pause();
                activeTtsAudio.currentTime = 0;
            } catch (e) {}
            activeTtsAudio = null;
        }
        if (window.speechSynthesis && typeof window.speechSynthesis.cancel === 'function') {
            window.speechSynthesis.cancel();
        }
        if (convState === 'SPEAKING') convState = 'IDLE';
        if (activeSpeechBtn) {
            activeSpeechBtn.textContent = '🔊';
            activeSpeechBtn.title = 'Listen aloud';
            activeSpeechBtn = null;
        }
    };

    function playAudioBlobUrl(blobUrl, btn, onComplete) {
        var settled = false;
        function finish() {
            if (settled) return;
            settled = true;
            if (activeTtsAudio === audio) activeTtsAudio = null;
            if (typeof onComplete === 'function') onComplete();
        }

        var audio = new Audio(blobUrl);
        activeTtsAudio = audio;
        convState = 'SPEAKING';
        speechStartedAt = Date.now();
        bargeSpeechFrames = 0;
        if (btn) {
            activeSpeechBtn = btn;
            btn.textContent = '⏹';
            btn.title = 'Stop speaking';
        }
        setVoiceHint(jarvisMode ? 'Speaking… interrupt anytime' : '');
        audio.onended = finish;
        audio.onerror = finish;
        var p = audio.play();
        if (p && typeof p.catch === 'function') {
            p.catch(finish);
        }
    }

    function playGeminiWavUrl(blobUrl, btn, onComplete) {
        playAudioBlobUrl(blobUrl, btn, function () {
            if (btn && activeSpeechBtn === btn) {
                activeSpeechBtn.textContent = '🔊';
                activeSpeechBtn.title = 'Listen aloud';
                activeSpeechBtn = null;
            }
            if (convState === 'SPEAKING') convState = 'IDLE';
            if (typeof onComplete === 'function') onComplete();
        });
    }

    function fetchTtsChunkUrl(sentence, fastFirst) {
        var clean = formatForSpeech(sentence);
        if (!clean) return Promise.resolve(null);
        var cKey = (fastFirst ? 'f:' : 'h:') + clean;
        if (ttsBlobCache[cKey]) return Promise.resolve(ttsBlobCache[cKey]);
        if (ttsBlobCache[clean]) return Promise.resolve(ttsBlobCache[clean]);

        var ac = (typeof window.AbortController === 'function') ? new window.AbortController() : null;
        if (ac) activeTtsAborts.push(ac);
        return ensureCsrfSession().then(function (csrf) {
            if (ac && ac.signal.aborted) return null;
            var ctx = detectAppCtx();
            var hdrs = { 'Content-Type': 'application/x-www-form-urlencoded' };
            if (csrf) hdrs['X-CSRF-Token'] = csrf;
            return fetch(ctx + '/api/voice-chat', {
                method: 'POST',
                headers: hdrs,
                signal: ac ? ac.signal : undefined,
                body: 'action=tts&text=' + encodeURIComponent(clean) + (fastFirst ? '&fast=1' : '')
            }).then(function (r) {
                if (r.status === 200) return r.blob();
                return null;
            }).then(function (blob) {
                if (ac && ac.signal.aborted) return null;
                if (blob && blob.size > 44) {
                    var url = URL.createObjectURL(blob);
                    ttsBlobCache[cKey] = url;
                    return url;
                }
                return null;
            }).catch(function () { return null; });
        });
    }

    function createSpeechPipeline(btn) {
        var pl = {
            gen: ++speechPipelineGen,
            chunks: [],
            idx: 0,
            playing: false,
            streamClosed: false,
            btn: btn || null,
            onFinish: null
        };
        activePipeline = pl;
        return pl;
    }

    function enqueuePipelineSentence(pl, sentence, preferFast) {
        var clean = formatForSpeech(sentence);
        if (!clean || !pl || pl.gen !== speechPipelineGen) return;
        var entry = { text: clean, promise: fetchTtsChunkUrl(clean, !!preferFast) };
        pl.chunks.push(entry);
        if (!pl.playing) pumpPipelineAudio(pl);
    }

    function finalizePipeline(pl, btn, onComplete) {
        if (!pl || pl.gen !== speechPipelineGen) {
            if (typeof onComplete === 'function') onComplete();
            return;
        }
        if (btn) pl.btn = btn;
        pl.streamClosed = true;
        pl.onFinish = onComplete || null;
        if (!pl.playing && pl.idx >= pl.chunks.length) {
            if (pl.btn && activeSpeechBtn === pl.btn) {
                activeSpeechBtn.textContent = '🔊';
                activeSpeechBtn.title = 'Listen aloud';
                activeSpeechBtn = null;
            }
            if (convState === 'SPEAKING') convState = 'IDLE';
            if (activePipeline === pl) activePipeline = null;
            if (typeof pl.onFinish === 'function') pl.onFinish();
        } else if (!pl.playing) {
            pumpPipelineAudio(pl);
        }
    }

    function pumpPipelineAudio(pl) {
        if (!pl || pl.gen !== speechPipelineGen || pl.playing) return;
        if (pl.idx >= pl.chunks.length) {
            if (pl.streamClosed) {
                if (pl.btn && activeSpeechBtn === pl.btn) {
                    activeSpeechBtn.textContent = '🔊';
                    activeSpeechBtn.title = 'Listen aloud';
                    activeSpeechBtn = null;
                }
                if (convState === 'SPEAKING') convState = 'IDLE';
                if (activePipeline === pl) activePipeline = null;
                if (typeof pl.onFinish === 'function') pl.onFinish();
            }
            return;
        }

        pl.playing = true;
        var entry = pl.chunks[pl.idx++];
        convState = 'SPEAKING';
        if (pl.btn) {
            activeSpeechBtn = pl.btn;
            pl.btn.textContent = '⏳';
            pl.btn.title = 'Preparing voice…';
        }
        if (jarvisMode) setVoiceHint('Preparing natural voice…');

        entry.promise.then(function (url) {
            if (pl.gen !== speechPipelineGen) return;
            if (url) {
                playAudioBlobUrl(url, pl.btn, function () {
                    if (pl.gen !== speechPipelineGen) return;
                    pl.playing = false;
                    pumpPipelineAudio(pl);
                });
            } else {
                speakBrowserSingleChunk(entry.text, pl.btn, function () {
                    if (pl.gen !== speechPipelineGen) return;
                    pl.playing = false;
                    pumpPipelineAudio(pl);
                });
            }
        });
    }

    function speakBrowserSingleChunk(sentence, btn, doneCb) {
        if (!window.speechSynthesis || typeof window.SpeechSynthesisUtterance !== 'function' || !sentence) {
            if (typeof doneCb === 'function') doneCb();
            return;
        }
        var utt = new window.SpeechSynthesisUtterance(sentence);
        var hasKn = /[\u0C80-\u0CFF]/.test(sentence);
        utt.lang = hasKn ? 'kn-IN' : (voiceLang || 'en-IN');
        utt.rate = 1.02;
        utt.pitch = 1.0;
        var chosenVoice = pickNaturalVoice(utt.lang, sentence);
        if (chosenVoice) utt.voice = chosenVoice;
        if (btn) {
            activeSpeechBtn = btn;
            btn.textContent = '⏹';
        }
        var settled = false;
        function adv() {
            if (settled) return;
            settled = true;
            if (speechStallTimer) { clearTimeout(speechStallTimer); speechStallTimer = null; }
            if (typeof doneCb === 'function') doneCb();
        }
        utt.onend = adv;
        utt.onerror = adv;
        if (speechStallTimer) clearTimeout(speechStallTimer);
        speechStallTimer = setTimeout(adv, Math.max(4500, sentence.length * 110));
        window.speechSynthesis.speak(utt);
    }

    function flushNextSpeechChunk(btn) {
        if (!speechQueue.length) {
            var doneCb = speechQueueDoneCb;
            speechQueueDoneCb = null;
            if (speechStallTimer) { clearTimeout(speechStallTimer); speechStallTimer = null; }
            if (btn && activeSpeechBtn === btn) {
                activeSpeechBtn.textContent = '🔊';
                activeSpeechBtn.title = 'Listen aloud';
                activeSpeechBtn = null;
            }
            if (convState === 'SPEAKING') convState = 'IDLE';
            if (typeof doneCb === 'function') doneCb();
            return;
        }

        var sentence = speechQueue.shift();
        speakBrowserSingleChunk(sentence, btn, function () { flushNextSpeechChunk(btn); });
    }

    function speakBrowserFallback(text, btn, onComplete) {
        if (!window.speechSynthesis || typeof window.SpeechSynthesisUtterance !== 'function' || !text) {
            if (btn && activeSpeechBtn === btn) {
                activeSpeechBtn.textContent = '🔊';
                activeSpeechBtn = null;
            }
            if (convState === 'SPEAKING') convState = 'IDLE';
            if (typeof onComplete === 'function') onComplete();
            return;
        }
        var chunks = splitIntoNaturalSentences(text, 175);
        if (!chunks.length) {
            if (convState === 'SPEAKING') convState = 'IDLE';
            if (typeof onComplete === 'function') onComplete();
            return;
        }
        convState = 'SPEAKING';
        speechStartedAt = Date.now();
        bargeSpeechFrames = 0;
        speechQueue = chunks;
        speechQueueDoneCb = onComplete || null;
        if (btn) {
            activeSpeechBtn = btn;
            btn.textContent = '⏹';
            btn.title = 'Stop speaking';
        }
        setVoiceHint(jarvisMode ? 'Speaking… interrupt anytime' : '');
        flushNextSpeechChunk(btn);
    }

    function speakText(text, btn, onComplete) {
        if (!text) {
            if (typeof onComplete === 'function') onComplete();
            return;
        }
        stopRecognitionCleanly();
        window.stopHelpSpeech();

        var clean = formatForSpeech(text);
        if (!clean) {
            if (typeof onComplete === 'function') onComplete();
            return;
        }

        var parts = splitIntoNaturalSentences(clean, 175);
        if (typeof window.Audio === 'function' && parts.length) {
            var pl = createSpeechPipeline(btn);
            for (var i = 0; i < parts.length; i++) {
                // Use consistent neural voice identity across all chunks; chunks pre-fetch in parallel!
                enqueuePipelineSentence(pl, parts[i], false);
            }
            finalizePipeline(pl, btn, onComplete);
            return;
        }

        speakBrowserFallback(clean, btn, onComplete);
    }

    window.toggleHelpSpeak = function (btn) {
        if (!btn) return;
        var text = btn.getAttribute('data-speak') || '';
        if (activeSpeechBtn === btn && (activeTtsAudio || activeTtsAbort || (window.speechSynthesis && window.speechSynthesis.speaking))) {
            window.stopHelpSpeech();
            return;
        }
        speakText(text, btn);
    };

    window.setHelpVoiceLang = function (lang) {
        if (lang) voiceLang = lang;
    };

    function stopRecognitionCleanly() {
        recognitionGen++;
        if (pauseSubmitTimer) { clearTimeout(pauseSubmitTimer); pauseSubmitTimer = null; }
        var micBtn = document.getElementById('helpChatMicBtn');
        if (micBtn) micBtn.classList.remove('listening');
        if (convState === 'LISTENING') convState = 'IDLE';
        if (activeRecognition) {
            var r = activeRecognition;
            activeRecognition = null;
            try { r.onend = null; r.onerror = null; r.onresult = null; r.abort(); } catch (e) {}
        }
    }

    function looksIncompleteClause(txt) {
        return /\b(and|or|with|from|to|at|for|of|the|make|plus)\s*$/i.test(String(txt || '').trim());
    }

    function submitSpokenUtterance(rawText, fromAutoSubmit) {
        var cleaned = String(rawText || '').trim();
        if (!cleaned) return;
        var now = Date.now();
        if (cleaned.toLowerCase() === lastSubmittedText.toLowerCase() && (now - lastSubmittedAt) < 1400) {
            return;
        }
        lastSubmittedText = cleaned;
        lastSubmittedAt = now;
        consecutiveErrors = 0;
        consecutiveNoSpeech = 0;

        var input = document.getElementById('helpChatInput');
        stopRecognitionCleanly();
        if (input && fromAutoSubmit) input.value = '';
        setVoiceHint(fromAutoSubmit ? 'Thinking…' : '');
        window.sendHelpQuery(cleaned);
    }

    function startListeningSession(autoSubmitOnFinal) {
        var SR = window.SpeechRecognition || window.webkitSpeechRecognition;
        var micBtn = document.getElementById('helpChatMicBtn');
        var input = document.getElementById('helpChatInput');
        if (!SR) {
            jarvisMode = false;
            syncJarvisButton();
            teardownBargeInMonitor();
            setVoiceHint('Live speech recognition is unsupported in this browser (works best in Chrome/Edge). Please type below.');
            if (input) input.focus();
            return;
        }
        stopRecognitionCleanly();
        try {
            window.stopHelpSpeech();
            var myGen = ++recognitionGen;
            var rec = new SR();
            rec.lang = voiceLang || 'en-IN';
            rec.interimResults = true;
            rec.continuous = !!autoSubmitOnFinal;
            rec.maxAlternatives = 1;
            activeRecognition = rec;
            convState = 'LISTENING';

            var finalizedSoFar = '';
            var latestFullTranscript = '';

            if (micBtn) micBtn.classList.add('listening');
            setVoiceHint(autoSubmitOnFinal
                ? 'Listening (' + rec.lang + ')… speak naturally anytime'
                : 'Listening (' + rec.lang + ')… speak now, then review & Send');

            function scheduleFlush(delayMs) {
                if (pauseSubmitTimer) clearTimeout(pauseSubmitTimer);
                pauseSubmitTimer = setTimeout(function () {
                    if (myGen !== recognitionGen) return;
                    var candidate = (finalizedSoFar || latestFullTranscript).trim();
                    if (candidate) {
                        submitSpokenUtterance(candidate, true);
                    }
                }, delayMs);
            }

            rec.onresult = function (evt) {
                if (myGen !== recognitionGen) return;
                consecutiveNoSpeech = 0;
                consecutiveErrors = 0;
                var finalPart = '';
                var interimPart = '';
                for (var i = 0; i < evt.results.length; i++) {
                    var seg = evt.results[i][0].transcript;
                    if (evt.results[i].isFinal) {
                        finalPart += seg + ' ';
                    } else {
                        interimPart += seg;
                    }
                }
                finalizedSoFar = finalPart.trim();
                latestFullTranscript = (finalPart + interimPart).trim();

                if (input && latestFullTranscript) {
                    input.value = latestFullTranscript;
                }

                if (autoSubmitOnFinal && latestFullTranscript) {
                    // Allow extra breathing room after conjunctions like "and" / "with" so multi-clause sentences stay intact
                    var baseDelay = finalizedSoFar && !interimPart
                        ? (looksIncompleteClause(finalizedSoFar) ? 1250 : 620)
                        : (looksIncompleteClause(latestFullTranscript) ? 1450 : 1100);
                    scheduleFlush(baseDelay);
                }
            };

            rec.onerror = function (evt) {
                if (myGen !== recognitionGen) return;
                var code = evt && evt.error ? evt.error : 'error';
                stopRecognitionCleanly();

                if (code === 'not-allowed' || code === 'service-not-allowed') {
                    jarvisMode = false;
                    syncJarvisButton();
                    teardownBargeInMonitor();
                    setVoiceHint('Microphone access denied. You can still type your order below.');
                    return;
                }
                if (code === 'audio-capture' && bargeStream) {
                    // Some audio drivers disallow dual mic capture; disable acoustic barge-in and recover SpeechRecognition
                    bargeInSupported = false;
                    teardownBargeInMonitor();
                    setTimeout(function () {
                        if (jarvisMode && convState === 'IDLE') startListeningSession(true);
                    }, 220);
                    return;
                }
                if (code === 'no-speech') {
                    if (autoSubmitOnFinal && jarvisMode) {
                        consecutiveNoSpeech++;
                        if (consecutiveNoSpeech <= 2) {
                            setVoiceHint('Listening… take your time');
                            setTimeout(function () {
                                if (jarvisMode && convState === 'IDLE') startListeningSession(true);
                            }, 250);
                        } else {
                            jarvisMode = false;
                            syncJarvisButton();
                            teardownBargeInMonitor();
                            setVoiceHint('');
                            appendBotBubble('I paused listening because it went quiet. Tap Voice AI anytime to continue!', '', true);
                        }
                    } else {
                        setVoiceHint('No speech heard — tap the mic whenever you are ready.');
                    }
                    return;
                }
                if (autoSubmitOnFinal && jarvisMode && consecutiveErrors < 2) {
                    consecutiveErrors++;
                    setTimeout(function () {
                        if (jarvisMode && convState === 'IDLE') startListeningSession(true);
                    }, 350);
                } else {
                    setVoiceHint('Voice paused (' + code + '). Tap mic or type below.');
                }
            };

            rec.onend = function () {
                if (myGen !== recognitionGen) return;
                if (micBtn) micBtn.classList.remove('listening');
                if (activeRecognition === rec) activeRecognition = null;
                if (convState === 'LISTENING') convState = 'IDLE';
                if (pauseSubmitTimer) { clearTimeout(pauseSubmitTimer); pauseSubmitTimer = null; }

                var pendingTxt = (finalizedSoFar || latestFullTranscript || (input ? input.value : '')).trim();
                if (autoSubmitOnFinal && pendingTxt) {
                    submitSpokenUtterance(pendingTxt, true);
                } else if (autoSubmitOnFinal && jarvisMode && convState === 'IDLE') {
                    // Natural continuous recovery while waiting on conversation turn
                    setTimeout(function () {
                        if (jarvisMode && convState === 'IDLE') startListeningSession(true);
                    }, 280);
                } else if (input && input.value.trim()) {
                    setVoiceHint('Captured! Edit if needed, then click Send.');
                    input.focus();
                } else {
                    setVoiceHint('');
                }
            };

            rec.start();
        } catch (err) {
            stopRecognitionCleanly();
            if (bargeStream) {
                bargeInSupported = false;
                teardownBargeInMonitor();
            }
            setVoiceHint('Unable to start microphone right now. Please type instead.');
        }
    }

    window.toggleJarvisVoiceMode = function () {
        var panel = document.getElementById('helpChatPanel');
        if (panel && !panel.classList.contains('open')) {
            panel.classList.add('open');
        }
        jarvisMode = !jarvisMode;
        syncJarvisButton();
        consecutiveNoSpeech = 0;
        consecutiveErrors = 0;

        if (!jarvisMode) {
            stopRecognitionCleanly();
            window.stopHelpSpeech();
            teardownBargeInMonitor();
            setVoiceHint('');
            return;
        }

        // Pre-warm natural en-IN voice selection & lightweight acoustic interruption monitor
        if (window.speechSynthesis && typeof window.speechSynthesis.getVoices === 'function') {
            window.speechSynthesis.getVoices();
        }
        initBargeInMonitor();

        var greet = awaitingCartConfirm
            ? 'Welcome back! Still waiting on your confirmation. Say yes to add it to your cart, or tell me what to change.'
            : 'Hi! I am your CraveKart food assistant. What are you in the mood for today?';
        appendBotBubble(greet, '', false);
    };

    window.toggleVoiceChatMic = function () {
        if (convState === 'SPEAKING') {
            // Tapping mic mid-reply cleanly interrupts TTS and starts listening
            window.stopHelpSpeech();
            startListeningSession(jarvisMode);
            return;
        }
        if (activeRecognition) {
            stopRecognitionCleanly();
            setVoiceHint('');
            return;
        }
        startListeningSession(jarvisMode);
    };

    function getCurrentContextRestaurantId() {
        try {
            if (window.location.pathname && window.location.pathname.indexOf('/restaurant') !== -1 &&
                window.location.pathname.indexOf('/restaurants') === -1) {
                var id = new URLSearchParams(window.location.search).get('id');
                if (id && /^\d+$/.test(id)) return id;
            }
        } catch (e) {}
        return '';
    }

    function appendUserBubble(text) {
        var log = document.getElementById('helpChatMessages');
        if (!log) return;
        log.innerHTML += '<div style="align-self:flex-end;background:var(--brand);color:#fff;padding:8px 12px;border-radius:14px 14px 2px 14px;font-size:0.82rem;max-width:85%">'
            + escChatHtml(text) + '</div>';
        log.scrollTop = log.scrollHeight;
    }

    var activeStreamAbort = null;
    var voiceLangHint = 'AUTO';
    var LANG_MODES = [
        { code: 'en-IN', hint: 'AUTO', label: 'IN·EN' },
        { code: 'en-IN', hint: 'KANGLISH', label: 'KN+EN' },
        { code: 'kn-IN', hint: 'KANNADA', label: 'ಕನ್ನಡ' }
    ];
    var langModeIdx = 0;

    window.cycleHelpVoiceLang = function () {
        langModeIdx = (langModeIdx + 1) % LANG_MODES.length;
        var chosen = LANG_MODES[langModeIdx];
        voiceLang = chosen.code;
        voiceLangHint = chosen.hint;
        var btn = document.getElementById('helpVoiceLangBtn');
        if (btn) btn.textContent = chosen.label;
        setVoiceHint('Voice language: ' + chosen.label);
        if (jarvisMode && convState === 'LISTENING') {
            startListeningSession(true);
        }
    };

    function formatChatMarkdown(raw) {
        var escaped = escChatHtml(raw || '');
        var codeBlocks = [];
        escaped = escaped.replace(/```([a-zA-Z0-9_+-]*)\n?([\s\S]*?)```/g, function (_, lang, code) {
            var token = '@@CODEBLOCK_' + codeBlocks.length + '@@';
            codeBlocks.push('<pre class="ck-ai-code"><code>' + code.trim() + '</code></pre>');
            return token;
        });
        escaped = escaped.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>');
        escaped = escaped.replace(/`([^`]+)`/g, '<code style="background:rgba(30,19,12,0.08);padding:1px 4px;border-radius:4px">$1</code>');
        escaped = escaped.replace(/\n/g, '<br>');
        for (var i = 0; i < codeBlocks.length; i++) {
            escaped = escaped.replace('@@CODEBLOCK_' + i + '@@', codeBlocks[i]);
        }
        return escaped;
    }

    function buildDishCardsHtml(items, qty) {
        if (!Array.isArray(items) || !items.length) return '';
        var html = '<div class="ck-ai-cards">';
        var max = Math.min(4, items.length);
        for (var i = 0; i < max; i++) {
            var it = items[i];
            var dot = it.veg ? '<span style="color:#16a34a">●</span>' : '<span style="color:#dc2626">▲</span>';
            var imgTag = it.imageUrl
                ? '<img class="ck-ai-dish-img" src="' + escChatHtml(it.imageUrl) + '" alt="" loading="lazy" onerror="this.style.display=\'none\'">'
                : '<div class="ck-ai-dish-img" style="display:grid;place-items:center;font-size:1rem">🍽️</div>';
            html += '<div class="ck-ai-dish-card">' + imgTag
                + '<div class="ck-ai-dish-meta">'
                + '<div class="ck-ai-dish-name">' + dot + ' ' + escChatHtml(it.name) + '</div>'
                + '<div class="ck-ai-dish-sub">' + escChatHtml(it.restaurantName || '') + ' · ₹' + escChatHtml(it.price) + '</div>'
                + '</div>'
                + '<button type="button" class="btn btn-primary btn-sm" style="padding:3px 9px;min-height:26px;font-size:0.7rem" onclick="window.confirmVoiceCartAdd(' + it.itemId + ',' + (qty || 1) + ',false)">+ Add</button>'
                + '</div>';
        }
        html += '</div>';
        return html;
    }

    function buildActionsAndCardsFromResponse(d) {
        var ctx = detectAppCtx();
        var actions = '';
        var cards = '';
        if (!d) return { actions: '', cards: '' };

        if (d.status === 'NAVIGATE' && d.url) {
            actions += '<a href="' + escChatHtml(d.url) + '" class="btn btn-primary btn-sm">Open Page →</a>';
        } else if (d.status === 'CONFIRM_ITEM' && d.item) {
            actions += '<button type="button" class="btn btn-primary btn-sm" onclick="window.confirmVoiceCartAdd(' + d.item.itemId + ',' + (d.quantity || 1) + ',false)">✓ Add to Cart</button>';
            actions += '<button type="button" class="btn btn-outline btn-sm" onclick="window.cancelVoicePending()">✕ Cancel</button>';
        } else if (d.status === 'DIFFERENT_RESTAURANT' && d.itemId) {
            actions += '<button type="button" class="btn btn-primary btn-sm" onclick="window.confirmVoiceCartAdd(' + d.itemId + ',' + (d.quantity || 1) + ',true)">Replace &amp; Add</button>';
            actions += '<button type="button" class="btn btn-outline btn-sm" onclick="window.cancelVoicePending()">Keep Current</button>';
        } else if (d.status === 'AUTH_REQUIRED' && d.loginUrl) {
            try { localStorage.setItem('ck_voice_pending_login', '1'); } catch (e) {}
            actions += '<a href="' + escChatHtml(d.loginUrl) + '" class="btn btn-primary btn-sm">Sign In to Continue →</a>';
        } else if (d.status === 'ADDED' || d.status === 'CART_VIEW') {
            actions += '<a href="' + escChatHtml(ctx + '/cart') + '" class="btn btn-primary btn-sm">View Cart (' + (d.cartCount != null ? d.cartCount : 1) + ') →</a>';
            actions += '<a href="' + escChatHtml(ctx + '/checkout') + '" class="btn btn-outline btn-sm">Checkout</a>';
        } else if (d.status === 'CHECKOUT_SUMMARY') {
            actions += '<button type="button" class="btn btn-primary btn-sm" onclick="window.sendHelpQuery(\'Yes confirm and place order\')">✓ Place COD Order</button>';
            actions += '<a href="' + escChatHtml(d.url || (ctx + '/checkout')) + '" class="btn btn-outline btn-sm">Pay with UPI / Card →</a>';
        } else if ((d.status === 'ORDER_PLACED' || d.status === 'ORDERS_VIEW') && d.url) {
            actions += '<a href="' + escChatHtml(d.url) + '" class="btn btn-primary btn-sm">Track Order Live →</a>';
        }

        if (Array.isArray(d.itemOptions) && d.itemOptions.length) {
            cards = buildDishCardsHtml(d.itemOptions, d.quantity || 1);
            if (d.restaurant && d.restaurant.id && d.status === 'SHOW_MENU') {
                actions += '<a href="' + escChatHtml(ctx + '/restaurant?id=' + d.restaurant.id) + '" class="btn btn-outline btn-sm">Open ' + escChatHtml(d.restaurant.name) + ' →</a>';
            }
        } else if (Array.isArray(d.restaurantOptions) && d.restaurantOptions.length) {
            d.restaurantOptions.forEach(function (r) {
                actions += '<button type="button" class="btn btn-outline btn-sm" onclick="window.sendHelpQuery(' + JSON.stringify('Open ' + r.name + ' menu') + ')">'
                    + escChatHtml(r.name) + '</button>';
            });
        }
        return { actions: actions, cards: cards };
    }

    function appendBotBubble(text, extraHtml, stopTurnAfter, spokenOverride) {
        var log = document.getElementById('helpChatMessages');
        if (!log) return;
        var speechContent = (spokenOverride && String(spokenOverride).trim()) ? spokenOverride : text;
        var speakCapable = (aiVoiceEnabled !== false) || (window.speechSynthesis && typeof window.SpeechSynthesisUtterance === 'function');
        var speakBtn = speakCapable
            ? '<button type="button" class="help-chat-speak-btn" data-speak="' + escChatHtml(speechContent) + '" onclick="window.toggleHelpSpeak(this)" title="Listen aloud" aria-label="Listen aloud">🔊</button>'
            : '';
        log.innerHTML += '<div style="align-self:flex-start;background:var(--canvas-soft);color:var(--ink);padding:9px 12px;border-radius:14px 14px 14px 2px;font-size:0.82rem;line-height:1.42;max-width:92%">'
            + '<span class="ck-ai-msg-text">' + formatChatMarkdown(text) + '</span>' + speakBtn
            + (extraHtml || '')
            + '</div>';
        log.scrollTop = log.scrollHeight;

        if (jarvisMode && speakCapable) {
            var allBtns = log.querySelectorAll('.help-chat-speak-btn');
            var latestBtn = allBtns.length ? allBtns[allBtns.length - 1] : null;
            speakText(speechContent, latestBtn, function () {
                if (jarvisMode && !stopTurnAfter) {
                    setTimeout(function () {
                        if (jarvisMode && convState === 'IDLE') startListeningSession(true);
                    }, 160);
                }
            });
        }
    }

    function syncCartBadges(cartCount) {
        if (typeof cartCount !== 'number') return;
        document.querySelectorAll('.js-cart-count').forEach(function (el) {
            el.textContent = String(cartCount);
        });
    }

    function renderVoiceBackendResponse(d, existingBubble, streamPipeline, queuedLen) {
        if (!d) return;
        if (convState === 'THINKING') convState = 'IDLE';
        lastRequestedQty = d.quantity || lastRequestedQty || 1;
        awaitingCartConfirm = (d.status === 'CONFIRM_ITEM' || d.status === 'DIFFERENT_RESTAURANT');
        if (typeof d.cartCount === 'number') syncCartBadges(d.cartCount);
        if (d.status === 'ADDED' && typeof window.showToast === 'function') window.showToast('Updated your cart!', 'success');
        if (d.status === 'ORDER_PLACED' && typeof window.showToast === 'function') window.showToast('Order placed! #' + d.orderId, 'success');

        var stopTurnAfter = (d.status === 'NAVIGATE' || d.status === 'AUTH_REQUIRED');
        var ui = buildActionsAndCardsFromResponse(d);
        var extraHtml = (ui.cards || '') + (ui.actions ? ('<div class="help-chat-actions">' + ui.actions + '</div>') : '');
        var speechContent = (d.spokenReply && String(d.spokenReply).trim()) ? d.spokenReply : (d.reply || '');
        var afterSpeech = function () {
            if (jarvisMode && !stopTurnAfter) {
                setTimeout(function () {
                    if (jarvisMode && convState === 'IDLE') startListeningSession(true);
                }, 140);
            }
        };

        if (existingBubble) {
            var log = document.getElementById('helpChatMessages');
            var speakBtnHtml = '<button type="button" class="help-chat-speak-btn" data-speak="' + escChatHtml(speechContent) + '" onclick="window.toggleHelpSpeak(this)" title="Listen aloud" aria-label="Listen aloud">🔊</button>';
            existingBubble.innerHTML = '<span class="ck-ai-msg-text">' + formatChatMarkdown(d.reply || '') + '</span>' + speakBtnHtml + extraHtml;
            if (log) log.scrollTop = log.scrollHeight;

            if (jarvisMode) {
                var btnEl = existingBubble.querySelector('.help-chat-speak-btn');
                if (streamPipeline && streamPipeline.gen === speechPipelineGen) {
                    // Enqueue only remaining unspoken tail beyond what delta streaming already queued!
                    var liveClean = formatForSpeech(d.reply || '');
                    var tail = (queuedLen && queuedLen > 0 && liveClean.length > queuedLen)
                        ? liveClean.slice(queuedLen).trim()
                        : (queuedLen === 0 ? speechContent : '');
                    if (tail) {
                        splitIntoNaturalSentences(tail, 175).forEach(function (part) {
                            enqueuePipelineSentence(streamPipeline, part, false);
                        });
                    }
                    finalizePipeline(streamPipeline, btnEl, afterSpeech);
                } else {
                    speakText(speechContent, btnEl, afterSpeech);
                }
            }
        } else {
            appendBotBubble(d.reply || 'Done!', extraHtml, stopTurnAfter, d.spokenReply);
        }

        if (d.status === 'NAVIGATE' && d.url) {
            setTimeout(function () { window.location.href = d.url; }, jarvisMode ? 1100 : 250);
        }
    }

    function streamVoiceTurn(q, ctxRestId) {
        var log = document.getElementById('helpChatMessages');
        if (!log) return;
        if (activeStreamAbort) {
            try { activeStreamAbort.abort(); } catch (e) {}
            activeStreamAbort = null;
        }
        window.stopHelpSpeech();

        var bubble = document.createElement('div');
        bubble.setAttribute('style', 'align-self:flex-start;background:var(--canvas-soft);color:var(--ink);padding:9px 12px;border-radius:14px 14px 14px 2px;font-size:0.82rem;line-height:1.42;max-width:92%');
        bubble.innerHTML = '<span class="ck-ai-msg-text"><span class="ck-ai-typing"><span></span><span></span><span></span></span></span>';
        log.appendChild(bubble);
        log.scrollTop = log.scrollHeight;

        var ac = (typeof window.AbortController === 'function') ? new window.AbortController() : null;
        activeStreamAbort = ac;
        var streamPipeline = (jarvisMode && typeof window.Audio === 'function') ? createSpeechPipeline(null) : null;
        var queuedOffset = 0;

        var ret = (window.location.pathname || '/restaurants') + (window.location.search || '');
        var body = 'action=stream&message=' + encodeURIComponent(q)
            + '&langHint=' + encodeURIComponent(voiceLangHint || 'AUTO')
            + '&returnPath=' + encodeURIComponent(ret)
            + (ctxRestId ? ('&contextRestaurantId=' + encodeURIComponent(ctxRestId)) : '');

        ensureCsrfSession().then(function (csrf) {
            if (ac && ac.signal.aborted) return;
            var ctx = detectAppCtx();
            var hdrs = { 'Content-Type': 'application/x-www-form-urlencoded', 'Accept': 'text/event-stream' };
            if (csrf) hdrs['X-CSRF-Token'] = csrf;

            return fetch(ctx + '/api/voice-chat', {
                method: 'POST',
                headers: hdrs,
                signal: ac ? ac.signal : undefined,
                body: body
            }).then(function (resp) {
                if (!resp.ok || !resp.body || typeof resp.body.getReader !== 'function') {
                    return voicePost(body.replace('action=stream', 'action=interpret')).then(function (d) {
                        renderVoiceBackendResponse(d, bubble, null, 0);
                    });
                }

                var reader = resp.body.getReader();
                var decoder = new TextDecoder('utf-8');
                var sseBuf = '';
                var streamedText = '';
                var textSpan = bubble.querySelector('.ck-ai-msg-text');

                function flushCompletedSentencesFromStream() {
                    if (!streamPipeline || streamPipeline.gen !== speechPipelineGen) return;
                    // Hold off queuing raw code fence text mid-stream
                    var fenceCount = (streamedText.match(/```/g) || []).length;
                    if (fenceCount % 2 === 1) return;
                    var cleanNow = formatForSpeech(streamedText);
                    if (cleanNow.length <= queuedOffset + 10) return;
                    var unread = cleanNow.slice(queuedOffset);
                    var m = unread.match(/^([\s\S]*?[.!?\u0964\n])(\s+|$)/);
                    if (m && m[1].trim().length >= 10) {
                        enqueuePipelineSentence(streamPipeline, m[1].trim(), false);
                        queuedOffset += m[0].length;
                    } else if (unread.length >= 65) {
                        var commaIdx = unread.lastIndexOf(',', 65);
                        if (commaIdx >= 25) {
                            enqueuePipelineSentence(streamPipeline, unread.slice(0, commaIdx + 1).trim(), false);
                            queuedOffset += commaIdx + 1;
                        }
                    }
                }

                function processEventBlock(block) {
                    var evtName = 'message';
                    var dataLines = [];
                    block.split(/\r?\n/).forEach(function (ln) {
                        if (ln.indexOf('event:') === 0) evtName = ln.slice(6).trim();
                        else if (ln.indexOf('data:') === 0) dataLines.push(ln.slice(5).trim());
                    });
                    if (!dataLines.length) return;
                    var dataStr = dataLines.join('\n');
                    try {
                        var parsed = JSON.parse(dataStr);
                        if (evtName === 'delta' && parsed && typeof parsed.text === 'string') {
                            streamedText += parsed.text;
                            if (textSpan) {
                                textSpan.innerHTML = formatChatMarkdown(streamedText);
                                log.scrollTop = log.scrollHeight;
                            }
                            flushCompletedSentencesFromStream();
                        } else if (evtName === 'done') {
                            renderVoiceBackendResponse(parsed, bubble, streamPipeline, queuedOffset);
                        }
                    } catch (e) {}
                }

                function pump() {
                    return reader.read().then(function (chunk) {
                        if (chunk.done) {
                            if (sseBuf.trim()) processEventBlock(sseBuf);
                            if (activeStreamAbort === ac) activeStreamAbort = null;
                            if (convState === 'THINKING') convState = 'IDLE';
                            return;
                        }
                        sseBuf += decoder.decode(chunk.value, { stream: true });
                        var parts = sseBuf.split(/\r?\n\r?\n/);
                        sseBuf = parts.pop() || '';
                        for (var i = 0; i < parts.length; i++) {
                            if (parts[i].trim()) processEventBlock(parts[i]);
                        }
                        return pump();
                    });
                }
                return pump();
            });
        }).catch(function (err) {
            if (activeStreamAbort === ac) activeStreamAbort = null;
            if (err && err.name === 'AbortError') return;
            convState = 'IDLE';
            renderVoiceBackendResponse({
                status: 'GENERAL_AI',
                reply: 'Sorry, I hit a quick network snag. Please try asking again!'
            }, bubble);
        });
    }

    window.confirmVoiceCartAdd = function (itemId, qty, replaceCart) {
        var ret = (window.location.pathname || '/restaurants') + (window.location.search || '');
        var body = 'action=confirm&itemId=' + encodeURIComponent(itemId)
            + '&quantity=' + encodeURIComponent(qty || 1)
            + '&replace=' + (replaceCart ? 'true' : 'false')
            + '&returnPath=' + encodeURIComponent(ret);
        voicePost(body)
            .then(renderVoiceBackendResponse)
            .catch(function () { appendBotBubble('Unable to update cart right now. Please try again.', '', false); });
    };

    window.pickVoiceMenuItem = function (itemId, qty) {
        voicePost('action=pickItem&itemId=' + encodeURIComponent(itemId) + '&quantity=' + encodeURIComponent(qty || 1))
            .then(renderVoiceBackendResponse)
            .catch(function () { appendBotBubble('Unable to load that menu item right now.', '', false); });
    };

    window.cancelVoicePending = function () {
        awaitingCartConfirm = false;
        voicePost('action=cancelPending')
            .then(renderVoiceBackendResponse)
            .catch(function () {});
    };

    window.toggleHelpChat = function () {
        var p = document.getElementById('helpChatPanel');
        if (!p) return;
        var willOpen = !p.classList.contains('open');
        p.classList.toggle('open');
        if (willOpen) {
            var inp = document.getElementById('helpChatInput');
            if (inp) setTimeout(function () { inp.focus(); }, 60);
        } else {
            jarvisMode = false;
            syncJarvisButton();
            stopRecognitionCleanly();
            window.stopHelpSpeech();
            teardownBargeInMonitor();
            setVoiceHint('');
        }
    };

    window.submitHelpChatForm = function (e) {
        if (e && e.preventDefault) e.preventDefault();
        var inp = document.getElementById('helpChatInput');
        if (!inp) return false;
        var val = inp.value.trim();
        if (!val) return false;
        inp.value = '';
        stopRecognitionCleanly();
        setVoiceHint('');
        window.sendHelpQuery(val);
        return false;
    };

    function matchFaqAnswer(low) {
        var clean = low.replace(/[^a-z0-9\s]/g, ' ').replace(/\s+/g, ' ').trim();
        if (clean === 'coupons' || clean === 'coupon' || clean === 'offers') {
            return 'You can use CRAVE100 for flat ₹100 off above ₹399, WELCOME50 for 25% off above ₹199, or FREEDEL for zero delivery fee.';
        }
        if (clean === 'delivery otp' || clean === 'otp') {
            return 'Your 4-digit Delivery OTP appears on the live tracking banner. Share it only when your rider arrives.';
        }
        if (clean === 'refunds' || clean === 'refund') {
            return 'Orders in PLACED or CONFIRMED status cancel cleanly from My Orders with an instant refund.';
        }
        return null;
    }

    window.sendHelpQuery = function (qText) {
        var log = document.getElementById('helpChatMessages');
        if (!log || !qText) return;
        var q = String(qText).trim();
        if (!q) return;

        appendUserBubble(q);
        var low = q.toLowerCase();

        // Voice-stop phrase exits two-way loop politely
        if (low === 'stop' || low === 'stop voice' || low === 'turn off voice' || low === 'quiet' || low === 'bye' || low === 'goodbye') {
            jarvisMode = false;
            syncJarvisButton();
            stopRecognitionCleanly();
            window.stopHelpSpeech();
            teardownBargeInMonitor();
            if (activeStreamAbort) { try { activeStreamAbort.abort(); } catch (e) {} activeStreamAbort = null; }
            setVoiceHint('');
            appendBotBubble('Voice assistant paused. Click Voice AI or the mic anytime you want to talk again!', '', true);
            return;
        }

        // Instant zero-latency answer ONLY for exact FAQ chip clicks
        var faqAns = matchFaqAnswer(low);
        if (faqAns) {
            awaitingCartConfirm = false;
            setTimeout(function () { appendBotBubble(faqAns, '', false); }, 100);
            return;
        }

        // Stream full Gemini General AI + Kanglish + CraveKart Tool Calling response via SSE
        convState = 'THINKING';
        streamVoiceTurn(q, getCurrentContextRestaurantId());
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
        window.addEventListener('beforeunload', function () {
            window.stopHelpSpeech();
            teardownBargeInMonitor();
        });
        syncNet();

        // Resume & revalidate any pending voice order saved before login redirect
        try {
            if (localStorage.getItem('ck_voice_pending_login') === '1' && document.getElementById('helpChatPanel')) {
                localStorage.removeItem('ck_voice_pending_login');
                fetch(detectAppCtx() + '/api/voice-chat?action=pending', {
                    headers: { 'Accept': 'application/json' }
                }).then(function (r) { return r.json(); }).then(function (d) {
                    if (d && d.hasPending) {
                        var p = document.getElementById('helpChatPanel');
                        if (p && !p.classList.contains('open')) p.classList.add('open');
                        renderVoiceBackendResponse(d);
                    }
                }).catch(function () {});
            }
        } catch (e) {}
    });
})();
