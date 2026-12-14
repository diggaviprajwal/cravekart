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
        if (window.CRAVEKART_CSRF) return Promise.resolve(window.CRAVEKART_CSRF);
        return fetch(ctx + '/api/voice-chat?action=session', { headers: { 'Accept': 'application/json' } })
            .then(function (r) { return r.json(); })
            .then(function (d) {
                if (d && d.csrfToken) window.CRAVEKART_CSRF = d.csrfToken;
                return window.CRAVEKART_CSRF || '';
            }).catch(function () { return ''; });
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
        return String(text || '')
            .replace(/₹\s*([0-9]+)(?:\.00)?/g, function (_, n) { return n + ' rupees'; })
            .replace(/×/g, ' ')
            .replace(/[✓✕]/g, '')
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

    function pickNaturalVoice(lang) {
        if (!window.speechSynthesis || typeof window.speechSynthesis.getVoices !== 'function') return null;
        var voices = window.speechSynthesis.getVoices() || [];
        if (!voices.length) return null;
        var best = null;
        var bestScore = -1;
        for (var i = 0; i < voices.length; i++) {
            var v = voices[i];
            var vLang = (v.lang || '').toLowerCase();
            var vName = (v.name || '').toLowerCase();
            var sc = 0;
            if (vLang === (lang || 'en-in').toLowerCase()) sc += 50;
            else if (vLang === 'en-in') sc += 45;
            else if (vLang.indexOf('en-gb') === 0 || vLang.indexOf('en-au') === 0) sc += 25;
            else if (vLang.indexOf('en') === 0) sc += 15;
            else continue;

            if (vName.indexOf('natural') !== -1 || vName.indexOf('online') !== -1) sc += 30;
            if (vName.indexOf('neerja') !== -1 || vName.indexOf('prabhat') !== -1 || vName.indexOf('heera') !== -1
                || vName.indexOf('ravi') !== -1 || vName.indexOf('rishi') !== -1 || vName.indexOf('veena') !== -1
                || vName.indexOf('google') !== -1) {
                sc += 25;
            }
            if (v.localService === false) sc += 10;
            if (sc > bestScore) {
                bestScore = sc;
                best = v;
            }
        }
        return best;
    }

    function splitIntoNaturalSentences(text) {
        var clean = formatForSpeech(text);
        if (!clean) return [];
        var raw = clean.match(/[^.!?]+(?:[.!?]+|$)/g) || [clean];
        var chunks = [];
        for (var i = 0; i < raw.length; i++) {
            var part = raw[i].trim();
            if (part) chunks.push(part);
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
        speechQueue = [];
        speechQueueDoneCb = null;
        if (speechStallTimer) { clearTimeout(speechStallTimer); speechStallTimer = null; }
        if (window.speechSynthesis && typeof window.speechSynthesis.cancel === 'function') {
            window.speechSynthesis.cancel();
        }
        if (convState === 'SPEAKING') convState = 'IDLE';
        if (activeSpeechBtn) {
            activeSpeechBtn.textContent = '🔊';
            activeSpeechBtn.title = 'Read aloud';
            activeSpeechBtn = null;
        }
    };

    function flushNextSpeechChunk(btn) {
        if (!speechQueue.length) {
            var doneCb = speechQueueDoneCb;
            speechQueueDoneCb = null;
            if (speechStallTimer) { clearTimeout(speechStallTimer); speechStallTimer = null; }
            if (btn && activeSpeechBtn === btn) {
                activeSpeechBtn.textContent = '🔊';
                activeSpeechBtn.title = 'Read aloud';
                activeSpeechBtn = null;
            }
            if (convState === 'SPEAKING') convState = 'IDLE';
            if (typeof doneCb === 'function') doneCb();
            return;
        }

        var sentence = speechQueue.shift();
        var utt = new window.SpeechSynthesisUtterance(sentence);
        utt.lang = voiceLang || 'en-IN';
        utt.rate = 1.02;
        utt.pitch = 1.0;
        var chosenVoice = pickNaturalVoice(utt.lang);
        if (chosenVoice) utt.voice = chosenVoice;

        var settled = false;
        function advance() {
            if (settled) return;
            settled = true;
            if (speechStallTimer) { clearTimeout(speechStallTimer); speechStallTimer = null; }
            flushNextSpeechChunk(btn);
        }
        utt.onend = advance;
        utt.onerror = advance;
        // Watchdog protects against Chrome Web Speech freeze so mic re-opens smoothly
        if (speechStallTimer) clearTimeout(speechStallTimer);
        speechStallTimer = setTimeout(advance, Math.max(4500, sentence.length * 110));
        window.speechSynthesis.speak(utt);
    }

    function speakText(text, btn, onComplete) {
        if (!window.speechSynthesis || typeof window.SpeechSynthesisUtterance !== 'function' || !text) {
            if (typeof onComplete === 'function') onComplete();
            return;
        }
        stopRecognitionCleanly();
        window.stopHelpSpeech();

        var chunks = splitIntoNaturalSentences(text);
        if (!chunks.length) {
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
        setVoiceHint(jarvisMode ? 'Speaking… (interrupt anytime by speaking or tapping mic)' : '');
        flushNextSpeechChunk(btn);
    }

    window.toggleHelpSpeak = function (btn) {
        if (!btn || !window.speechSynthesis || typeof window.SpeechSynthesisUtterance !== 'function') return;
        var text = btn.getAttribute('data-speak') || '';
        if (activeSpeechBtn === btn && window.speechSynthesis.speaking) {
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

    function appendBotBubble(text, actionsHtml, stopTurnAfter, spokenOverride) {
        var log = document.getElementById('helpChatMessages');
        if (!log) return;
        var speechContent = (spokenOverride && String(spokenOverride).trim()) ? spokenOverride : text;
        var speakCapable = window.speechSynthesis && typeof window.SpeechSynthesisUtterance === 'function';
        var speakBtn = speakCapable
            ? '<button type="button" class="help-chat-speak-btn" data-speak="' + escChatHtml(speechContent) + '" onclick="window.toggleHelpSpeak(this)" title="Listen aloud" aria-label="Listen aloud">🔊</button>'
            : '';
        log.innerHTML += '<div style="align-self:flex-start;background:var(--canvas-soft);color:var(--ink);padding:8px 12px;border-radius:14px 14px 14px 2px;font-size:0.82rem;max-width:88%">'
            + '<span>' + escChatHtml(text) + '</span>' + speakBtn
            + (actionsHtml ? ('<div class="help-chat-actions">' + actionsHtml + '</div>') : '')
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

    function renderVoiceBackendResponse(d) {
        if (!d) return;
        if (convState === 'THINKING') convState = 'IDLE';
        lastRequestedQty = d.quantity || lastRequestedQty || 1;
        awaitingCartConfirm = (d.status === 'CONFIRM_ITEM' || d.status === 'DIFFERENT_RESTAURANT');
        var ctx = detectAppCtx();
        var actions = '';
        var stopTurnAfter = false;

        if (d.status === 'NAVIGATE' && d.url) {
            stopTurnAfter = true;
            actions += '<a href="' + escChatHtml(d.url) + '" class="btn btn-primary btn-sm">Open Page →</a>';
            appendBotBubble(d.reply || 'Opening page...', actions, true, d.spokenReply);
            setTimeout(function () { window.location.href = d.url; }, jarvisMode ? 1100 : 250);
            return;
        }

        if (d.status === 'CONFIRM_ITEM' && d.item) {
            actions += '<button type="button" class="btn btn-primary btn-sm" onclick="window.confirmVoiceCartAdd(' + d.item.itemId + ',' + (d.quantity || 1) + ',false)">✓ Add to Cart</button>';
            actions += '<button type="button" class="btn btn-outline btn-sm" onclick="window.cancelVoicePending()">✕ Cancel</button>';
        } else if (d.status === 'DIFFERENT_RESTAURANT' && d.itemId) {
            actions += '<button type="button" class="btn btn-primary btn-sm" onclick="window.confirmVoiceCartAdd(' + d.itemId + ',' + (d.quantity || 1) + ',true)">Replace &amp; Add</button>';
            actions += '<button type="button" class="btn btn-outline btn-sm" onclick="window.cancelVoicePending()">Keep Current</button>';
        } else if (d.status === 'AUTH_REQUIRED' && d.loginUrl) {
            stopTurnAfter = true;
            try { localStorage.setItem('ck_voice_pending_login', '1'); } catch (e) {}
            actions += '<a href="' + escChatHtml(d.loginUrl) + '" class="btn btn-primary btn-sm">Sign In to Continue →</a>';
        } else if (d.status === 'ADDED') {
            syncCartBadges(d.cartCount);
            if (typeof window.showToast === 'function') window.showToast(d.reply, 'success');
            actions += '<a href="' + escChatHtml(ctx + '/cart') + '" class="btn btn-primary btn-sm">View Cart (' + (d.cartCount || 1) + ') →</a>';
            actions += '<a href="' + escChatHtml(ctx + '/checkout') + '" class="btn btn-outline btn-sm">Checkout</a>';
        } else if ((d.status === 'AMBIGUOUS_ITEMS' || d.status === 'SHOW_MENU' || d.status === 'SUGGEST_FOOD' || d.status === 'ASK_OPTION_READOUT') && Array.isArray(d.itemOptions)) {
            d.itemOptions.forEach(function (it) {
                actions += '<button type="button" class="btn btn-outline btn-sm" onclick="window.pickVoiceMenuItem(' + it.itemId + ',' + (d.quantity || 1) + ')">'
                    + escChatHtml(it.name) + ' · ₹' + escChatHtml(it.price) + '</button>';
            });
            if (d.status === 'SHOW_MENU' && d.restaurant) {
                actions += '<a href="' + escChatHtml(ctx + '/restaurant?id=' + d.restaurant.id) + '" class="btn btn-primary btn-sm">Open Menu →</a>';
            }
        } else if (Array.isArray(d.restaurantOptions) && d.restaurantOptions.length) {
            d.restaurantOptions.forEach(function (r) {
                actions += '<button type="button" class="btn btn-outline btn-sm" onclick="window.sendHelpQuery(' + JSON.stringify(r.name) + ')">'
                    + escChatHtml(r.name) + '</button>';
            });
        }
        appendBotBubble(d.reply || 'Sorry, I could not process that request.', actions, stopTurnAfter, d.spokenReply);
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
        if (clean.indexOf('refund') !== -1) {
            return 'Orders in PLACED or CONFIRMED status can be cancelled with an instant refund initiation from My Orders.';
        }
        if (clean === 'cancel' || clean === 'how to cancel order' || clean === 'cancel my order') {
            return 'If your food is still being placed or confirmed, you can cancel directly from My Orders for an instant refund.';
        }
        if (clean.indexOf('otp') !== -1) {
            return 'Your 4-digit Delivery OTP appears on the live tracking banner. Share it only when your rider arrives.';
        }
        if (clean.indexOf('coupon') !== -1 || clean.indexOf('offer') !== -1 || clean.indexOf('promo') !== -1 || clean.indexOf('discount') !== -1) {
            return 'You can use CRAVE100 for flat 100 rupees off above 399, WELCOME50 for 25 percent off above 199, or FREEDEL for zero delivery fee.';
        }
        if (clean.indexOf('vip') !== -1 || clean.indexOf('craveone') !== -1) {
            return 'CraveOne VIP gives you free delivery and 10 percent extra off on eligible orders.';
        }
        if (clean === 'help') {
            return 'You can ask about offers, OTP, or refunds — or speak naturally to explore restaurants and build your cart!';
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
            setVoiceHint('');
            appendBotBubble('Voice assistant paused. Click Voice AI or the mic anytime you want to talk again!', '', true);
            return;
        }

        // 1. Preserve FAQ answers cleanly (while allowing rich conversational sentences through to NLU)
        var faqAns = matchFaqAnswer(low);
        if (faqAns) {
            awaitingCartConfirm = false;
            setTimeout(function () { appendBotBubble(faqAns, '', false); }, 140);
            return;
        }

        // 2. Stateful Conversational NLU + MySQL Validation via /api/voice-chat
        convState = 'THINKING';
        var ctxRestId = getCurrentContextRestaurantId();
        var body = 'action=interpret&message=' + encodeURIComponent(q)
            + (ctxRestId ? ('&contextRestaurantId=' + encodeURIComponent(ctxRestId)) : '');
        voicePost(body)
            .then(renderVoiceBackendResponse)
            .catch(function () {
                convState = 'IDLE';
                appendBotBubble('Unable to check restaurant menus right now. Try browsing Kitchens or ask about Coupons, OTP, or Refunds.', '', false);
            });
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
