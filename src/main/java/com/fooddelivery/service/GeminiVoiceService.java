package com.fooddelivery.service;

import com.fooddelivery.dao.MenuDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.impl.MenuDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.model.MenuItem;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.util.AppConfig;
import com.fooddelivery.util.JsonUtil;
import com.fooddelivery.util.MiniJsonParser;
import jakarta.servlet.http.HttpSession;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Gemini-powered general conversational AI & CraveKart function-calling engine.
 * Supports:
 * 1) General-purpose AI intelligence (coding, jokes, science, movies, weather, everyday topics) with 0 DB overhead.
 * 2) Deep Bengaluru Kannada + Kanglish + Indian English understanding & automatic language matching.
 * 3) Native Gemini Function Calling backed by verified MySQL DAOs (restaurants, menus, cart, checkout, order tracking).
 * 4) Real-time SSE response streaming + Gemini Neural Indian English TTS (`gemini-3.8-flash-tts`).
 */
public class GeminiVoiceService {

    private static final String GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/";
    private static final String FALLBACK_FREE_MODEL = "gemini-3.5-flash-lite";
    private static final String SECONDARY_TOOL_MODEL = "gemini-flash-lite-latest";
    private static final String[] TTS_MODELS = {
            "gemini-3.8-flash-lite-tts",
            "gemini-3.8-flash-tts"
    };

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2))
            .build();

    private static final Map<String, Long> MODEL_COOLDOWN_UNTIL = new ConcurrentHashMap<>();
    private static final Map<String, TtsAudio> TTS_AUDIO_CACHE = new ConcurrentHashMap<>();

    public static final class TtsAudio {
        public final byte[] bytes;
        public final String mimeType;
        public TtsAudio(byte[] bytes, String mimeType) {
            this.bytes = bytes;
            this.mimeType = mimeType;
        }
    }

    public interface StreamListener {
        void onDelta(String textChunk);
    }

    public static final class AgentTurnResult {
        public String reply = "";
        public String spokenReply = "";
        public String uiStatus = "GENERAL_AI";
        public String engine = "nlu-mysql";
        public Restaurant restaurant;
        public MenuItem matchedItem;
        public int quantity = 1;
        public Integer cartCount;
        public String navigateUrl;
        public String loginUrl;
        public Integer orderId;
        public List<MenuItem> itemOptions = new ArrayList<>();
        public List<Restaurant> restaurantOptions = new ArrayList<>();
    }

    public static final class GeminiTurnOutcome {
        public VoiceOrderService.MatchResult matchResult;
        public boolean executePendingCartAdd;
        public int confirmQuantity = 1;
        public String aiReplyOverride;
        public String modelUsed;
        public boolean usedGemini;
    }

    private final VoiceOrderService deterministicFallback;
    private final RestaurantDAO restaurantDAO;
    private final MenuDAO menuDAO;

    public GeminiVoiceService() {
        this(new VoiceOrderService(), new RestaurantDAOImpl(), new MenuDAOImpl());
    }

    public GeminiVoiceService(VoiceOrderService fallback, RestaurantDAO restaurantDAO, MenuDAO menuDAO) {
        this.deterministicFallback = fallback;
        this.restaurantDAO = restaurantDAO;
        this.menuDAO = menuDAO;
    }

    private static boolean isModelAvailable(String model) {
        Long until = MODEL_COOLDOWN_UNTIL.get(model);
        return until == null || System.currentTimeMillis() >= until;
    }

    public boolean isAvailableNow() {
        return AppConfig.isGeminiConfigured()
                && (isModelAvailable(AppConfig.getGeminiModel()) || isModelAvailable(FALLBACK_FREE_MODEL));
    }

    public void warmUpConnectionsAsync() {
        String apiKey = AppConfig.getGeminiApiKey();
        if (apiKey.isEmpty()) return;
        Thread t = new Thread(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(GEMINI_BASE_URL + AppConfig.getGeminiModel()))
                        .timeout(Duration.ofSeconds(3))
                        .header("x-goog-api-key", apiKey)
                        .GET()
                        .build();
                HTTP.send(req, HttpResponse.BodyHandlers.discarding());
            } catch (Exception ignored) {}
        }, "ck-gemini-warmup");
        t.setDaemon(true);
        t.start();
    }

    /**
     * Runs a complete streaming-capable Gemini Agent turn with native Tool Calling (up to 3 rounds),
     * live weather lookup, Kanglish/Kannada/English auto-matching, and automatic deterministic fallback.
     */
    public AgentTurnResult runAgentTurn(String userMessage,
                                        VoiceSessionState state,
                                        HttpSession session,
                                        VoiceToolExecutor toolExecutor,
                                        String ctxPath,
                                        String returnPath,
                                        StreamListener streamListener) throws SQLException {
        if (state == null) state = new VoiceSessionState();
        AgentTurnResult result = new AgentTurnResult();

        String apiKey = AppConfig.getGeminiApiKey();
        if (apiKey.isEmpty()) {
            return null;
        }

        String systemPrompt = buildAgentSystemInstruction(state, session);
        boolean includeTools = needsCraveTools(userMessage, state);
        String toolsJson = includeTools ? buildToolDeclarationsJson() : "";
        List<String> contentsChain = new ArrayList<>();
        String userContextBlock = buildUserTurnWithCompactContext(userMessage, state, session, includeTools);
        contentsChain.add("{\"role\":\"user\",\"parts\":[{\"text\":" + JsonUtil.quote(userContextBlock) + "}]}");

        String primaryModel = AppConfig.getGeminiModel();
        String backupModel = includeTools ? SECONDARY_TOOL_MODEL : FALLBACK_FREE_MODEL;
        String activeModel = isModelAvailable(primaryModel) ? primaryModel
                : (isModelAvailable(backupModel) ? backupModel : (isModelAvailable(FALLBACK_FREE_MODEL) ? FALLBACK_FREE_MODEL : null));
        if (activeModel == null) {
            return null;
        }
        boolean fallbackTried = !activeModel.equalsIgnoreCase(primaryModel);

        VoiceToolExecutor.ToolOutcome richestTool = null;

        for (int round = 0; round < 4; round++) {
            StringBuilder payloadSb = new StringBuilder("{")
                    .append("\"systemInstruction\":{\"parts\":[{\"text\":").append(JsonUtil.quote(systemPrompt)).append("}]},")
                    .append("\"contents\":[").append(String.join(",", contentsChain)).append("],");
            if (!toolsJson.isEmpty()) {
                payloadSb.append("\"tools\":[").append(toolsJson).append("],");
            }
            payloadSb.append("\"generationConfig\":{\"temperature\":0.48,\"maxOutputTokens\":")
                    .append(includeTools ? 850 : 900);
            if (activeModel.contains("2.5")) {
                payloadSb.append(",\"thinkingConfig\":{\"thinkingBudget\":0}");
            }
            payloadSb.append("}}");
            String payload = payloadSb.toString();

            SseRoundOutput sseOut = invokeGeminiSseStream(apiKey, activeModel, payload, streamListener);
            if (sseOut == null && !fallbackTried) {
                String altModel = backupModel.equalsIgnoreCase(activeModel) ? primaryModel : backupModel;
                if (altModel != null && !altModel.equalsIgnoreCase(activeModel) && isModelAvailable(altModel)) {
                    fallbackTried = true;
                    activeModel = altModel;
                    payloadSb = new StringBuilder("{")
                            .append("\"systemInstruction\":{\"parts\":[{\"text\":").append(JsonUtil.quote(systemPrompt)).append("}]},")
                            .append("\"contents\":[").append(String.join(",", contentsChain)).append("],");
                    if (!toolsJson.isEmpty()) payloadSb.append("\"tools\":[").append(toolsJson).append("],");
                    payloadSb.append("\"generationConfig\":{\"temperature\":0.48,\"maxOutputTokens\":")
                            .append(includeTools ? 850 : 900);
                    if (activeModel.contains("2.5")) payloadSb.append(",\"thinkingConfig\":{\"thinkingBudget\":0}");
                    payloadSb.append("}}");
                    sseOut = invokeGeminiSseStream(apiKey, activeModel, payloadSb.toString(), streamListener);
                }
            }
            if (sseOut == null) {
                return null; // Caller will run deterministic fallback seamlessly
            }

            if (sseOut.functionCalls.isEmpty()) {
                result.reply = sseOut.accumulatedText.trim();
                result.spokenReply = buildSpokenSummary(result.reply);
                result.engine = "gemini:" + activeModel;
                if (richestTool != null) {
                    applyToolMetaToResult(result, richestTool);
                }
                return result;
            }

            // Record model's functionCall turn (preserving thoughtSignature cleanly for Gemini 2.5/3.5!)
            StringBuilder modelParts = new StringBuilder();
            StringBuilder funcParts = new StringBuilder();
            for (int i = 0; i < sseOut.functionCalls.size(); i++) {
                ParsedFunctionCall fc = sseOut.functionCalls.get(i);
                if (i > 0) {
                    modelParts.append(",");
                    funcParts.append(",");
                }
                modelParts.append(fc.rawPartJson);

                VoiceToolExecutor.ToolOutcome toolRes = toolExecutor.execute(
                        fc.name, fc.args, state, session, ctxPath, returnPath);
                richestTool = toolRes;

                funcParts.append("{\"functionResponse\":{\"name\":").append(JsonUtil.quote(fc.name));
                if (fc.callId != null && !fc.callId.isEmpty()) {
                    funcParts.append(",\"id\":").append(JsonUtil.quote(fc.callId));
                }
                funcParts.append(",\"response\":{\"result\":").append(toolRes.toolResponseJson).append("}}}");
            }
            contentsChain.add("{\"role\":\"model\",\"parts\":[" + modelParts + "]}");
            contentsChain.add("{\"role\":\"user\",\"parts\":[" + funcParts + "]}");
        }

        if (richestTool != null) {
            applyToolMetaToResult(result, richestTool);
            result.engine = "gemini:" + activeModel;
            if (result.reply.isEmpty()) {
                boolean hasKn = userMessage != null && userMessage.codePoints().anyMatch(cp -> cp >= 0x0C80 && cp <= 0x0CFF);
                if (!richestTool.itemOptions.isEmpty()) {
                    StringBuilder sb = new StringBuilder(hasKn
                            ? "ಈ ಆಯ್ಕೆಗಳು ಲಭ್ಯವಿವೆ ನೋಡಿ: "
                            : "Here are the matching options I found: ");
                    int lim = Math.min(4, richestTool.itemOptions.size());
                    for (int i = 0; i < lim; i++) {
                        MenuItem it = richestTool.itemOptions.get(i);
                        if (i > 0) sb.append(", ");
                        sb.append(it.getName()).append(" (₹").append(it.getPrice()).append(")");
                    }
                    sb.append(hasKn ? ". ಯಾವುದನ್ನು ಕಾರ್ಟ್‌ಗೆ ಹಾಕಲಿ?" : ". Which one should I add to your cart?");
                    result.reply = sb.toString();
                } else {
                    result.reply = hasKn ? "ಸರಿ, ಆಯ್ತು! ಮುಂದೆ ಏನು ಮಾಡೋಣ ಹೇಳಿ?" : "All set! Let me know what you'd like to do next.";
                }
                result.spokenReply = buildSpokenSummary(result.reply);
                if (streamListener != null) streamListener.onDelta(result.reply);
            }
            return result;
        }
        return null;
    }

    private static final class ParsedFunctionCall {
        final String name;
        final String callId;
        final Map<String, Object> args;
        final String rawPartJson;

        ParsedFunctionCall(String name, String callId, Map<String, Object> args, String rawPartJson) {
            this.name = name;
            this.callId = callId;
            this.args = args;
            this.rawPartJson = rawPartJson;
        }
    }

    private static final class SseRoundOutput {
        final String accumulatedText;
        final List<ParsedFunctionCall> functionCalls;

        SseRoundOutput(String accumulatedText, List<ParsedFunctionCall> functionCalls) {
            this.accumulatedText = accumulatedText;
            this.functionCalls = functionCalls;
        }
    }

    private SseRoundOutput invokeGeminiSseStream(String apiKey, String model, String payload, StreamListener listener) {
        try {
            String url = GEMINI_BASE_URL + model + ":streamGenerateContent?alt=sse";
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(14))
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();

            HttpResponse<Stream<String>> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofLines());
            int code = resp.statusCode();
            if (code == 429) {
                MODEL_COOLDOWN_UNTIL.put(model, System.currentTimeMillis() + 12_000L);
                System.err.println("[GeminiVoiceService] 429 rate-limit on model=" + model + ", failing over.");
                return null;
            }
            if (code < 200 || code >= 300) {
                System.err.println("[GeminiVoiceService] HTTP " + code + " on model=" + model);
                return null;
            }

            StringBuilder fullText = new StringBuilder();
            List<ParsedFunctionCall> calls = new ArrayList<>();

            try (Stream<String> lines = resp.body()) {
                lines.forEach(line -> {
                    if (line == null) return;
                    String trimmed = line.trim();
                    if (!trimmed.startsWith("data:")) return;
                    String jsonPart = trimmed.substring(5).trim();
                    if (jsonPart.isEmpty() || "[DONE]".equals(jsonPart)) return;

                    Map<String, Object> root = MiniJsonParser.parseObject(jsonPart);
                    List<Object> candidates = MiniJsonParser.asList(root.get("candidates"));
                    if (candidates == null || candidates.isEmpty()) return;
                    Map<String, Object> c0 = MiniJsonParser.asMap(candidates.get(0));
                    if (c0 == null) return;
                    Map<String, Object> content = MiniJsonParser.asMap(c0.get("content"));
                    if (content == null) return;
                    List<Object> parts = MiniJsonParser.asList(content.get("parts"));
                    if (parts == null) return;

                    for (Object pObj : parts) {
                        Map<String, Object> pMap = MiniJsonParser.asMap(pObj);
                        if (pMap == null) continue;

                        Object txtObj = pMap.get("text");
                        if (txtObj instanceof String) {
                            String delta = (String) txtObj;
                            if (!delta.isEmpty()) {
                                fullText.append(delta);
                                if (listener != null) listener.onDelta(delta);
                            }
                        }

                        Map<String, Object> fcMap = MiniJsonParser.asMap(pMap.get("functionCall"));
                        if (fcMap != null) {
                            String fname = MiniJsonParser.asString(fcMap.get("name"), "");
                            String callId = MiniJsonParser.asString(fcMap.get("id"), "");
                            String thoughtSig = MiniJsonParser.asString(pMap.get("thoughtSignature"), "");
                            Map<String, Object> argsMap = MiniJsonParser.asMap(fcMap.get("args"));
                            if (argsMap == null) argsMap = Collections.emptyMap();
                            if (!fname.isEmpty()) {
                                String rawFc = buildEchoedFunctionPartJson(fname, callId, argsMap, thoughtSig);
                                calls.add(new ParsedFunctionCall(fname, callId, argsMap, rawFc));
                            }
                        }
                    }
                });
            }

            if (fullText.length() == 0 && calls.isEmpty()) {
                return null;
            }
            return new SseRoundOutput(fullText.toString(), calls);
        } catch (Exception e) {
            return null;
        }
    }

    private static String buildEchoedFunctionPartJson(String name, String callId, Map<String, Object> args, String thoughtSig) {
        StringBuilder sb = new StringBuilder("{\"functionCall\":{\"name\":").append(JsonUtil.quote(name));
        if (callId != null && !callId.isEmpty()) {
            sb.append(",\"id\":").append(JsonUtil.quote(callId));
        }
        sb.append(",\"args\":").append(serializeMap(args)).append("}");
        if (thoughtSig != null && !thoughtSig.isEmpty()) {
            sb.append(",\"thoughtSignature\":").append(JsonUtil.quote(thoughtSig));
        }
        sb.append("}");
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static String serializeMap(Map<String, Object> map) {
        if (map == null || map.isEmpty()) return "{}";
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Object> e : map.entrySet()) {
            if (!first) sb.append(",");
            first = false;
            sb.append(JsonUtil.quote(e.getKey())).append(":").append(serializeAny(e.getValue()));
        }
        sb.append("}");
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static String serializeAny(Object v) {
        if (v == null) return "null";
        if (v instanceof Number || v instanceof Boolean) return String.valueOf(v);
        if (v instanceof Map) return serializeMap((Map<String, Object>) v);
        if (v instanceof List) {
            StringBuilder sb = new StringBuilder("[");
            List<?> list = (List<?>) v;
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append(serializeAny(list.get(i)));
            }
            sb.append("]");
            return sb.toString();
        }
        return JsonUtil.quote(String.valueOf(v));
    }

    private void applyToolMetaToResult(AgentTurnResult out, VoiceToolExecutor.ToolOutcome t) {
        out.uiStatus = t.uiStatus;
        out.restaurant = t.restaurant;
        out.matchedItem = t.matchedItem;
        out.quantity = t.quantity;
        out.cartCount = t.cartCount;
        out.navigateUrl = t.navigateUrl;
        out.loginUrl = t.loginUrl;
        out.orderId = t.orderId;
        if (t.itemOptions != null && !t.itemOptions.isEmpty()) {
            out.itemOptions = t.itemOptions;
        }
        if (t.restaurantOptions != null && !t.restaurantOptions.isEmpty()) {
            out.restaurantOptions = t.restaurantOptions;
        }
    }

    private static boolean needsCraveTools(String msg, VoiceSessionState state) {
        if (msg == null || msg.isBlank()) return false;
        String low = msg.toLowerCase(Locale.ROOT);
        // Pure general knowledge / jokes / coding queries never need food DB tools even if restaurant context exists
        boolean explicitGeneral = low.contains("joke") || low.contains("riddle") || low.contains("story")
                || low.contains("java") || low.contains("python") || low.contains("sql") || low.contains("program")
                || low.contains("code") || low.contains("inheritance") || low.contains("artificial intelligence")
                || low.contains("movie") || low.contains("explain") || low.contains("ಜೋಕ್") || low.contains("ಕಥೆ")
                || low.contains("ಜಾವಾ") || low.contains("ಪೈಥಾನ್") || low.contains("ಅರ್ಥಮಾಡಿಸಿ") || low.contains("ಅರ್ಥ");
        if (explicitGeneral && !low.contains("order") && !low.contains("cart") && !low.contains("food") && !low.contains("menu")) {
            return false;
        }
        String norm = VoiceOrderService.transliterateKannadaFoodTokens(msg).toLowerCase(Locale.ROOT);
        if (norm.contains("food") || norm.contains("hungry") || norm.contains("hasiv") || norm.contains("thinn")
                || norm.contains("tinn") || norm.contains("eat") || norm.contains("menu") || norm.contains("restaurant")
                || norm.contains("hotel") || norm.contains("cart") || norm.contains("order") || norm.contains("checkout")
                || norm.contains("biryani") || norm.contains("dosa") || norm.contains("idli") || norm.contains("pizza")
                || norm.contains("burger") || norm.contains("paneer") || norm.contains("chicken") || norm.contains("mutton")
                || norm.contains("ice cream") || norm.contains("spicy") || norm.contains("sweet") || norm.contains("light")
                || norm.contains("suggest") || norm.contains("recommend") || norm.contains("add") || norm.contains("remove")
                || norm.contains("rupayi") || norm.contains("rupees") || norm.contains("under") || norm.contains("olage")
                || norm.contains("nh1") || norm.contains("meghana") || norm.contains("zaza") || norm.contains("mtr")
                || norm.contains("truffles") || norm.contains("polar") || norm.contains("mcdonald") || norm.contains("vishnu")
                || norm.contains("coupon") || norm.contains("offer") || norm.contains("otp") || norm.contains("refund")
                || norm.contains("vip") || norm.contains("crave") || norm.contains("weather") || norm.contains("temperature")
                || norm.contains("rain") || norm.contains("ಹವಾಮಾನ") || norm.contains("ತಿನ್ನ") || norm.contains("ಊಟ")
                || norm.contains("ತಿಂಡಿ") || norm.contains("ಬಿಸಿ") || norm.contains("ರುಚಿ") || norm.contains("ಖಾರ")
                || norm.contains("ಸಿಹಿ") || norm.contains("ಹಸಿವು") || norm.contains("ಹಾಕು") || norm.contains("ಹಾಕಿ")
                || norm.contains("ತೋರಿಸು") || norm.contains("ತೋರಿಸಿ") || norm.contains("ಬೇಕ") || norm.contains("ಇನ್ನೊಂದು")
                || norm.contains("inondu") || norm.contains("innondu") || norm.contains("saaku") || norm.contains("beda")
                || norm.contains("ellide") || norm.contains("torisu") || norm.contains("haki") || norm.contains("madu")
                || norm.contains("confirm") || norm.contains("track")) {
            return true;
        }
        return state != null && (state.isAwaitingFinalOrderConfirm()
                || (!state.getLastPresentedItems().isEmpty() && (low.contains("yes") || low.contains("first") || low.contains("second") || low.contains("same") || low.contains("ಹೌದು"))));
    }

    private String buildAgentSystemInstruction(VoiceSessionState state, HttpSession session) {
        boolean loggedIn = session != null && session.getAttribute("loggedUser") != null;
        return "You are CraveKart AI — a warm, friendly everyday Bengaluru conversational companion with integrated CraveKart food tools.\n"
                + "RULES:\n"
                + "1. Answer ANY topic naturally (jokes, coding with clear valid examples, science, movies, weather, everyday chat). Never say you only do food, never bring up food or CraveKart during greetings or unrelated topics.\n"
                + "2. NATURAL BENGALURU KANNADA (HIGHEST PRIORITY): Match the user's exact script/language effortlessly:\n"
                + "   - If user speaks Kannada script (ಕನ್ನಡ): speak in crisp, warm EVERYDAY SPOKEN Bengaluru Kannada (e.g. 'ನಮಸ್ಕಾರ! ನಾನು ಚೆನ್ನಾಗಿದ್ದೀನಿ, ನೀವೇ ಹೇಗಿದ್ದೀರಾ? ಹೇಳಿ, ಏನು ಸಮಾಚಾರ?'). Sound like a relaxed local friend, NOT textbook prose. Use everyday verbs ('ಮಾಡೋಣ', 'ತೋರಿಸ್ತೀನಿ', 'ಕೇಳಿ', 'ಹಾಕಿದ್ದೇನೆ', 'ಸಖತ್ತಾಗಿದೆ', 'ಸ್ವಲ್ಪ ಖಾರ'). Vary greetings naturally and integrate English food/tech words cleanly.\n"
                + "   - If user writes Kanglish ('Nanage hasivu agide', 'Eradu dosa add madu'): reply naturally in conversational Kanglish/Kannada-English mix.\n"
                + "   - Keep simple greetings and direct confirmations brief (1-2 short natural sentences).\n"
                + "3. TOOLS & SAFETY: Never invent restaurants, dishes, prices, or order status; always use ₹ for Indian prices. Whenever the user asks for tasty/spicy/sweet/light food, recommendations, or says they want to eat ('ತಿನ್ನಬೇಕು', 'ಹಸಿವು', 'ಊಟ ಬೇಕು'), ALWAYS call recommend_food FIRST and ONLY name dishes returned by the tool! When the user mentions a specific dish name to add ('ಎರಡು ದೋಸೆ ಕಾರ್ಟ್‌ಗೆ ಹಾಕಿ', 'biryani add madu') that is NOT listed in lastShownOptions, ALWAYS call manage_cart(operation='ADD', dishQuery=...) to search the live MySQL database — NEVER say a dish is unavailable without calling manage_cart first! If manage_cart returns reason='MULTIPLE_MATCHES' or 'AMBIGUOUS_ITEMS', STOP calling tools immediately and ask the user in one concise sentence to pick from the returned options. Before placing an order, ALWAYS call order_and_checkout('PREPARE_CHECKOUT') first and only call CONFIRM_PLACE_ORDER after explicit user confirmation.\n"
                + "Auth=" + loggedIn + ", LangHint=" + state.getPreferredLanguage() + ".";
    }

    private String buildUserTurnWithCompactContext(String rawMessage, VoiceSessionState state, HttpSession session, boolean includeFoodCtx) {
        if (!includeFoodCtx) {
            List<String> turns = state.getRecentTurns();
            if (turns.isEmpty()) return rawMessage;
            StringBuilder sb = new StringBuilder();
            int start = Math.max(0, turns.size() - 4);
            sb.append("Recent chat:\n");
            for (int i = start; i < turns.size(); i++) {
                sb.append("  ").append(turns.get(i)).append("\n");
            }
            sb.append("User: ").append(rawMessage);
            return sb.toString();
        }
        StringBuilder sb = new StringBuilder();
        sb.append("[Context: ");
        if (state.getActiveRestaurantId() != null) {
            sb.append("activeRestaurant=").append(state.getActiveRestaurantId())
              .append(" (").append(state.getActiveRestaurantName()).append("); ");
        }
        if (state.getLastConfirmedOrAddedItem() != null) {
            sb.append("lastDishId=").append(state.getLastConfirmedOrAddedItem().getItemId())
              .append(" (").append(state.getLastConfirmedOrAddedItem().getName())
              .append(" ₹").append(state.getLastConfirmedOrAddedItem().getPrice()).append("); ");
        }
        if (!state.getLastPresentedItems().isEmpty()) {
            sb.append("lastShownOptions=[");
            for (int i = 0; i < Math.min(6, state.getLastPresentedItems().size()); i++) {
                MenuItem m = state.getLastPresentedItems().get(i);
                if (i > 0) sb.append(", ");
                sb.append("#").append(i + 1).append(" id=").append(m.getItemId())
                  .append(" ").append(m.getName()).append(" ₹").append(m.getPrice());
            }
            sb.append("]; ");
        }
        if (state.isAwaitingFinalOrderConfirm()) {
            sb.append("awaitingFinalOrderConfirmation=true (total ₹").append(state.getPendingCheckoutGrandTotal()).append("); ");
        }
        if (session != null && session.getAttribute("cartCount") instanceof Integer) {
            sb.append("sessionCartCount=").append(session.getAttribute("cartCount"));
        }
        sb.append("]\n");
        if (!state.getRecentTurns().isEmpty()) {
            sb.append("Recent conversation:\n");
            int start = Math.max(0, state.getRecentTurns().size() - 6);
            for (int i = start; i < state.getRecentTurns().size(); i++) {
                sb.append("  ").append(state.getRecentTurns().get(i)).append("\n");
            }
        }
        sb.append("Current customer message: ").append(rawMessage);
        return sb.toString();
    }

    private String buildToolDeclarationsJson() {
        return "{\"functionDeclarations\":["
                + "{\"name\":\"search_restaurants\",\"description\":\"Find approved CraveKart restaurants by name or cuisine (e.g. 'NH1 open madu', 'ZAZA', 'South Indian').\",\"parameters\":{\"type\":\"OBJECT\",\"properties\":{\"query\":{\"type\":\"STRING\"},\"cuisine\":{\"type\":\"STRING\"},\"openOnly\":{\"type\":\"BOOLEAN\"}}}},"
                + "{\"name\":\"get_restaurant_menu\",\"description\":\"Get real available menu items from a restaurant, optionally filtering by keyword, vegOnly, spicyOnly, maxPrice, or cheapestFirst.\",\"parameters\":{\"type\":\"OBJECT\",\"properties\":{\"restaurantId\":{\"type\":\"INTEGER\"},\"restaurantQuery\":{\"type\":\"STRING\"},\"filterKeyword\":{\"type\":\"STRING\"},\"vegOnly\":{\"type\":\"BOOLEAN\"},\"spicyOnly\":{\"type\":\"BOOLEAN\"},\"cheapestFirst\":{\"type\":\"BOOLEAN\"},\"maxPrice\":{\"type\":\"INTEGER\"}}}},"
                + "{\"name\":\"recommend_food\",\"description\":\"Recommend available dishes matching cravings (spicy, sweet, light, dinner, biryani, dosa), dietary filters, budget (maxPrice), or exclusions (excludeDish e.g. biryani).\",\"parameters\":{\"type\":\"OBJECT\",\"properties\":{\"craving\":{\"type\":\"STRING\"},\"restaurantQuery\":{\"type\":\"STRING\"},\"vegOnly\":{\"type\":\"BOOLEAN\"},\"nonVegOnly\":{\"type\":\"BOOLEAN\"},\"spicyOnly\":{\"type\":\"BOOLEAN\"},\"sweetOnly\":{\"type\":\"BOOLEAN\"},\"lightOnly\":{\"type\":\"BOOLEAN\"},\"maxPrice\":{\"type\":\"INTEGER\"},\"excludeDish\":{\"type\":\"STRING\"}}}},"
                + "{\"name\":\"manage_cart\",\"description\":\"View cart, add item(s), increment last item ('innondu add madu'), change quantity ('eradu beda ondu saaku'), decrement/remove ('ondu remove madu'), or clear cart.\",\"parameters\":{\"type\":\"OBJECT\",\"properties\":{\"operation\":{\"type\":\"STRING\",\"description\":\"VIEW | ADD | ADD_OR_INCREMENT | INCREMENT_LAST | SET_QTY | DECREMENT_OR_REMOVE | REMOVE | CLEAR\"},\"itemId\":{\"type\":\"INTEGER\"},\"ordinalIndex\":{\"type\":\"INTEGER\",\"description\":\"1-based index from lastShownOptions\"},\"dishQuery\":{\"type\":\"STRING\"},\"restaurantQuery\":{\"type\":\"STRING\"},\"quantity\":{\"type\":\"INTEGER\"},\"replaceCart\":{\"type\":\"BOOLEAN\"},\"specialInstructions\":{\"type\":\"STRING\"}},\"required\":[\"operation\"]}},"
                + "{\"name\":\"order_and_checkout\",\"description\":\"Track recent orders ('Nanna order ellide?'), prepare full itemized checkout summary ('Checkout madu'), or place confirmed COD order ONLY after customer confirms checkout summary.\",\"parameters\":{\"type\":\"OBJECT\",\"properties\":{\"operation\":{\"type\":\"STRING\",\"description\":\"TRACK_ORDERS | PREPARE_CHECKOUT | CONFIRM_PLACE_ORDER\"},\"paymentMethod\":{\"type\":\"STRING\",\"description\":\"COD | UPI\"}},\"required\":[\"operation\"]}},"
                + "{\"name\":\"get_cravekart_support\",\"description\":\"Fetch CraveKart coupons (CRAVE100, WELCOME50, FREEDEL), Delivery OTP policy, refund policy, or CraveOne VIP perks.\",\"parameters\":{\"type\":\"OBJECT\",\"properties\":{\"topic\":{\"type\":\"STRING\"}}}},"
                + "{\"name\":\"get_live_weather\",\"description\":\"Get real live current weather (temperature, condition, humidity, wind) for any city.\",\"parameters\":{\"type\":\"OBJECT\",\"properties\":{\"city\":{\"type\":\"STRING\"}},\"required\":[\"city\"]}}"
                + "]}";
    }

    /**
     * Produces clean, natural spoken text synchronized with displayed reply (summarizes fenced code blocks gracefully).
     */
    public static String buildSpokenSummary(String displayReply) {
        if (displayReply == null || displayReply.isBlank()) return "";
        String cleaned = displayReply;
        if (cleaned.contains("```")) {
            cleaned = cleaned.replaceAll("(?s)```.*?```", " I have shared the complete code right in the chat window. ");
        }
        cleaned = cleaned
                .replaceAll("\\*\\*([^*]+)\\*\\*", "$1")
                .replaceAll("\\*([^*]+)\\*", "$1")
                .replace("`", "")
                .replaceAll("(?m)^#+\\s*", "")
                .replaceAll("₹\\s*([0-9]+)(?:\\.00)?", "$1 rupees")
                .replace("×", " ")
                .replace("✓", "")
                .replace("✕", "")
                .replaceAll("\\s+", " ")
                .trim();
        if (cleaned.length() > 420) {
            int cut = cleaned.indexOf(". ", 260);
            if (cut > 0 && cut < 410) {
                cleaned = cleaned.substring(0, cut + 1);
            }
        }
        return cleaned;
    }

    // --- Backwards-compatible legacy structured JSON verifier (preserved cleanly for JUnit + offline calls) ---

    public GeminiTurnOutcome interpretWithGemini(String rawMessage,
                                                 Integer pageCtxRestId,
                                                 VoiceSessionState state,
                                                 Integer pendingConfirmItemId,
                                                 int pendingConfirmQty) throws SQLException {
        // Legacy wrapper delegates to new tool-calling engine cleanly when non-streaming interpret is invoked
        AgentTurnResult turnRes = runAgentTurn(rawMessage, state, null, new VoiceToolExecutor(), "", "/restaurants", null);
        if (turnRes == null) return null;
        GeminiTurnOutcome out = new GeminiTurnOutcome();
        VoiceOrderService.MatchResult mr = new VoiceOrderService.MatchResult();
        mr.setReply(turnRes.reply);
        mr.setSpokenReply(turnRes.spokenReply);
        mr.setRestaurant(turnRes.restaurant);
        mr.setMatchedItem(turnRes.matchedItem);
        mr.setQuantity(turnRes.quantity);
        mr.setItemOptions(turnRes.itemOptions);
        mr.setRestaurantOptions(turnRes.restaurantOptions);
        mr.setStatus(mapUiStatusToLegacyEnum(turnRes.uiStatus));
        out.matchResult = mr;
        out.usedGemini = true;
        out.modelUsed = turnRes.engine;
        return out;
    }

    private VoiceOrderService.Status mapUiStatusToLegacyEnum(String uiStatus) {
        if (uiStatus == null) return VoiceOrderService.Status.CLARIFY_SMALLTALK;
        switch (uiStatus) {
            case "CONFIRM_ITEM": return VoiceOrderService.Status.CONFIRM_ITEM;
            case "AMBIGUOUS_ITEMS": return VoiceOrderService.Status.AMBIGUOUS_ITEMS;
            case "SHOW_MENU": return VoiceOrderService.Status.SHOW_MENU;
            case "SUGGEST_FOOD": return VoiceOrderService.Status.SUGGEST_FOOD;
            case "ASK_RESTAURANT": return VoiceOrderService.Status.ASK_RESTAURANT;
            case "ASK_QUANTITY": return VoiceOrderService.Status.ASK_QUANTITY;
            case "CANCELLED": return VoiceOrderService.Status.CANCELLED;
            case "UNAVAILABLE": return VoiceOrderService.Status.UNAVAILABLE;
            default: return VoiceOrderService.Status.CLARIFY_SMALLTALK;
        }
    }

    public GeminiTurnOutcome applyVerifiedGeminiJson(String rawUserMsg,
                                                     String aiJsonText,
                                                     VoiceSessionState state,
                                                     List<Restaurant> approved,
                                                     Integer pendingConfirmItemId,
                                                     int pendingConfirmQty) throws SQLException {
        if (aiJsonText == null || aiJsonText.isBlank()) return null;
        String cleanJson = stripMarkdownFences(aiJsonText);

        String intent = upper(extractJsonString(cleanJson, "intent"));
        if (intent.isEmpty()) return null;

        Integer restId = extractJsonInt(cleanJson, "restaurantId");
        Integer itemId = extractJsonInt(cleanJson, "itemId");
        List<Integer> candIds = extractJsonIntArray(cleanJson, "candidateItemIds");
        Integer qtyObj = extractJsonInt(cleanJson, "quantity");
        int qty = (qtyObj != null && qtyObj >= 1 && qtyObj <= 20) ? qtyObj : Math.max(1, pendingConfirmQty);
        String aiReply = extractJsonString(cleanJson, "reply");
        String userLow = rawUserMsg != null ? rawUserMsg.toLowerCase(Locale.ROOT) : "";

        GeminiTurnOutcome out = new GeminiTurnOutcome();
        VoiceOrderService.MatchResult mr = new VoiceOrderService.MatchResult();
        mr.setQuantity(qty);

        switch (intent) {
            case "CONFIRM_ADD_CART": {
                if (pendingConfirmItemId == null || pendingConfirmItemId <= 0) {
                    if (itemId != null && itemId > 0) {
                        intent = "SELECT_ITEM";
                        break;
                    }
                    return null;
                }
                out.executePendingCartAdd = true;
                out.confirmQuantity = qty;
                return out;
            }
            case "CANCEL_DRAFT": {
                state.resetOrderDraft();
                mr.setStatus(VoiceOrderService.Status.CANCELLED);
                mr.setClearPendingConfirm(true);
                mr.setReply(!aiReply.isEmpty() ? aiReply : "No problem, I cleared that request.");
                out.matchResult = mr;
                return out;
            }
            case "SWITCH_RESTAURANT": {
                state.clearActiveRestaurant();
                state.setLastDishQuery(null);
                state.setQuantityDraft(null);
                state.getLastPresentedItems().clear();
                state.getExcludedItemIds().clear();
                List<Restaurant> topOpen = deterministicFallback.topOpenRestaurants(approved, 5);
                state.setLastRestaurantOptions(topOpen);
                mr.setStatus(VoiceOrderService.Status.ASK_RESTAURANT);
                mr.setClearPendingConfirm(true);
                mr.setRestaurantOptions(topOpen);
                mr.setReply(!aiReply.isEmpty() ? aiReply : "Sure! Which restaurant would you like to order from?");
                out.matchResult = mr;
                return out;
            }
            case "ASK_QUANTITY": {
                if (itemId == null || itemId <= 0) return null;
                MenuItem item = verifyMenuItem(itemId);
                if (item == null) return null;
                Restaurant r = deterministicFallback.findById(approved, item.getRestaurantId());
                if (r == null || !r.isOpen() || !item.isAvailable()) {
                    mr.setStatus(VoiceOrderService.Status.UNAVAILABLE);
                    mr.setReply("Sorry, " + item.getName() + " is currently unavailable.");
                    out.matchResult = mr;
                    return out;
                }
                state.setActiveRestaurant(r);
                state.setAwaitingQuantity(item, r);
                mr.setStatus(VoiceOrderService.Status.ASK_QUANTITY);
                mr.setClearPendingConfirm(true);
                mr.setRestaurant(r);
                mr.setMatchedItem(item);
                mr.setReply(!aiReply.isEmpty() ? sanitizeSpokenPriceIds(aiReply)
                        : ("Great choice — " + item.getName() + " is " + formatRupees(item.getPrice()) + ". How many would you like?"));
                out.matchResult = mr;
                return out;
            }
            case "SHOW_RESTAURANT": {
                Restaurant r = (restId != null && restId > 0) ? deterministicFallback.findById(approved, restId) : null;
                if (r == null) return null;
                state.setActiveRestaurant(r);
                List<MenuItem> avail = menuDAO.getMenuItemsByRestaurant(r.getRestaurantId(), true);
                List<MenuItem> top = avail.size() > 5 ? avail.subList(0, 5) : avail;
                state.setLastPresentedItems(top);
                mr.setStatus(VoiceOrderService.Status.SHOW_MENU);
                mr.setRestaurant(r);
                mr.setItemOptions(top);
                mr.setReply(!aiReply.isEmpty() ? sanitizeSpokenPriceIds(aiReply) : (r.getName() + " is ready! What dish sounds good?"));
                out.matchResult = mr;
                return out;
            }
            case "CLARIFY_AMBIGUITY":
            case "SUGGEST_FOOD": {
                List<MenuItem> verified = verifyCandidateList(candIds);
                if (itemId != null && itemId > 0) {
                    MenuItem extra = verifyMenuItem(itemId);
                    if (extra != null && verified.stream().noneMatch(m -> m.getItemId() == extra.getItemId())) {
                        verified.add(0, extra);
                    }
                }
                Restaurant r = (restId != null && restId > 0) ? deterministicFallback.findById(approved, restId) : null;
                if (r != null) state.setActiveRestaurant(r);
                if (!verified.isEmpty()) {
                    state.setLastPresentedItems(verified);
                    if (qty > 1) state.setQuantityDraft(qty);
                    mr.setStatus("SUGGEST_FOOD".equals(intent) ? VoiceOrderService.Status.SUGGEST_FOOD : VoiceOrderService.Status.AMBIGUOUS_ITEMS);
                    mr.setItemOptions(verified);
                } else {
                    if ("SUGGEST_FOOD".equals(intent)) state.setAwaitingPreference(true);
                    mr.setStatus("SUGGEST_FOOD".equals(intent) ? VoiceOrderService.Status.SUGGEST_FOOD : VoiceOrderService.Status.ASK_RESTAURANT);
                }
                mr.setRestaurant(r);
                mr.setReply(!aiReply.isEmpty() ? sanitizeSpokenPriceIds(aiReply) : "Which option would you like?");
                out.matchResult = mr;
                return out;
            }
            default:
                break;
        }

        if ("SELECT_ITEM".equals(intent)) {
            if (itemId == null || itemId <= 0) return null;
            MenuItem item = verifyMenuItem(itemId);
            if (item == null) return null;
            Restaurant r = deterministicFallback.findById(approved, item.getRestaurantId());
            if (r == null || !r.isOpen() || !item.isAvailable()) {
                mr.setStatus(VoiceOrderService.Status.UNAVAILABLE);
                mr.setMatchedItem(item);
                mr.setRestaurant(r);
                mr.setReply("Sorry, " + item.getName() + " is currently unavailable.");
                out.matchResult = mr;
                return out;
            }
            if (!passesDietarySafety(userLow, item)) return null;

            state.setActiveRestaurant(r);
            state.setAwaitingOptionReadout(false);
            state.clearAwaitingQuantity();
            state.setQuantityDraft(qty);
            state.rememberLastItem(item, r, qty);

            BigDecimal total = item.getPrice().multiply(BigDecimal.valueOf(qty));
            mr.setStatus(VoiceOrderService.Status.CONFIRM_ITEM);
            mr.setRestaurant(r);
            mr.setMatchedItem(item);
            mr.setQuantity(qty);
            mr.setReply("I found " + qty + " × " + item.getName() + " from " + r.getName()
                    + " (₹" + item.getPrice() + " each, total ₹" + total + "). Shall I add it to your cart?");
            mr.setSpokenReply(qty + " " + item.getName() + " from " + r.getName()
                    + ", coming to " + formatRupees(total) + ". Should I add it to your cart?");
            out.matchResult = mr;
            return out;
        }

        return null;
    }

    private MenuItem verifyMenuItem(int itemId) throws SQLException {
        MenuItem item = menuDAO.getMenuItemById(itemId);
        if (item == null) return null;
        Restaurant r = restaurantDAO.getRestaurantById(item.getRestaurantId());
        if (r == null || !r.isApproved()) return null;
        item.setRestaurantName(r.getName());
        return item;
    }

    private List<MenuItem> verifyCandidateList(List<Integer> ids) throws SQLException {
        List<MenuItem> out = new ArrayList<>();
        for (Integer id : ids) {
            if (id == null || id <= 0) continue;
            MenuItem m = verifyMenuItem(id);
            if (m != null && m.isAvailable()) out.add(m);
            if (out.size() >= 6) break;
        }
        return out;
    }

    private boolean passesDietarySafety(String userLow, MenuItem item) {
        String nameLow = item.getName() != null ? item.getName().toLowerCase(Locale.ROOT) : "";
        if ((userLow.contains("mutton") && !userLow.contains("chicken")) && nameLow.contains("chicken")) return false;
        if ((userLow.contains("chicken") && !userLow.contains("mutton")) && nameLow.contains("mutton")) return false;
        if ((userLow.contains("vegetarian") || userLow.matches(".*\\bthe veg one\\b.*") || userLow.matches(".*\\bmake it veg\\b.*"))
                && !item.isVeg()) {
            return false;
        }
        return true;
    }

    // --- Neural Indian English & Kannada Text-to-Speech (Streamed SSE + Fast Fallback) ---

    public byte[] synthesizeIndianSpeechWav(String rawText) {
        TtsAudio audio = synthesizeNaturalSpeechAudio(rawText, false);
        return (audio != null && "audio/wav".equals(audio.mimeType)) ? audio.bytes : null;
    }

    public TtsAudio synthesizeNaturalSpeechAudio(String rawText, boolean preferFast) {
        String clean = buildSpokenSummary(rawText);
        if (clean.isEmpty()) return null;
        if (clean.length() > 360) clean = clean.substring(0, 360);

        boolean hasKannadaScript = clean.codePoints().anyMatch(cp -> cp >= 0x0C80 && cp <= 0x0CFF);
        String cacheKey = (preferFast ? "fast:" : "hq:") + clean;
        TtsAudio cached = TTS_AUDIO_CACHE.get(cacheKey);
        if (cached != null) return cached;

        String apiKey = AppConfig.getGeminiApiKey();
        TtsAudio out = null;

        if (!preferFast && !apiKey.isEmpty()) {
            String ttsPrompt = hasKannadaScript
                    ? "Speak like a warm, natural everyday Bengaluru Kannada speaker at a smooth conversational pace, with natural pauses:\n" + clean
                    : "Speak like a warm, friendly Bengaluru Indian English speaker at a smooth conversational pace:\n" + clean;
            String payload = "{"
                    + "\"contents\":[{\"parts\":[{\"text\":" + JsonUtil.quote(ttsPrompt) + "}]}],"
                    + "\"generationConfig\":{"
                    + "\"responseModalities\":[\"AUDIO\"],"
                    + "\"speechConfig\":{\"voiceConfig\":{\"prebuiltVoiceConfig\":{\"voiceName\":\"Aoede\"}}}"
                    + "}"
                    + "}";

            for (String m : TTS_MODELS) {
                if (!isModelAvailable(m)) continue;
                byte[] wav = m.contains("3.") ? invokeGeminiTtsStreamedWav(apiKey, m, payload)
                        : invokeGeminiTts(apiKey, m, payload);
                if (wav != null && wav.length > 44) {
                    out = new TtsAudio(wav, "audio/wav");
                    break;
                }
            }
        }

        // Ultra-fast (~300ms) natural Kannada / Indian English fallback — prevents falling back to broken English desktop voice!
        if (out == null) {
            byte[] mp3 = fetchGoogleFastTtsAudio(clean, hasKannadaScript ? "kn" : "en-IN");
            if (mp3 != null && mp3.length > 100) {
                out = new TtsAudio(mp3, "audio/mpeg");
            }
        }

        if (out != null) {
            if (TTS_AUDIO_CACHE.size() >= 80) TTS_AUDIO_CACHE.clear();
            TTS_AUDIO_CACHE.put(cacheKey, out);
        }
        return out;
    }

    private byte[] invokeGeminiTtsStreamedWav(String apiKey, String model, String payload) {
        try {
            String url = GEMINI_BASE_URL + model + ":streamGenerateContent?alt=sse";
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofMillis(2800))
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();
            HttpResponse<Stream<String>> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofLines());
            int code = resp.statusCode();
            if (code == 429) {
                MODEL_COOLDOWN_UNTIL.put(model, System.currentTimeMillis() + 18_000L);
                System.err.println("[GeminiVoiceService] TTS SSE 429 on model=" + model);
                return null;
            }
            if (code < 200 || code >= 300) {
                System.err.println("[GeminiVoiceService] TTS SSE HTTP " + code + " on model=" + model);
                return null;
            }
            ByteArrayOutputStream pcmAll = new ByteArrayOutputStream(32768);
            final int[] sampleRateRef = {24000};
            final boolean[] hasRiff = {false};
            try (Stream<String> lines = resp.body()) {
                lines.forEach(line -> {
                    if (line == null) return;
                    String trimmed = line.trim();
                    if (!trimmed.startsWith("data:")) return;
                    String jsonPart = trimmed.substring(5).trim();
                    if (jsonPart.isEmpty() || "[DONE]".equals(jsonPart)) return;
                    String b64 = extractJsonString(jsonPart, "data");
                    if (b64.isEmpty()) return;
                    String mime = extractJsonString(jsonPart, "mimeType");
                    Matcher rm = Pattern.compile("rate=(\\d+)").matcher(mime);
                    if (rm.find()) {
                        try { sampleRateRef[0] = Integer.parseInt(rm.group(1)); } catch (NumberFormatException ignored) {}
                    }
                    byte[] raw = Base64.getMimeDecoder().decode(b64);
                    if (pcmAll.size() == 0 && raw.length >= 44 && raw[0] == 'R' && raw[1] == 'I' && raw[2] == 'F' && raw[3] == 'F') {
                        hasRiff[0] = true;
                        pcmAll.write(raw, 44, raw.length - 44);
                    } else {
                        pcmAll.write(raw, 0, raw.length);
                    }
                });
            }
            byte[] pcm = pcmAll.toByteArray();
            if (pcm.length == 0) return null;
            return wrapPcm16ToWav(pcm, sampleRateRef[0]);
        } catch (Exception e) {
            return null;
        }
    }

    private byte[] fetchGoogleFastTtsAudio(String text, String lang) {
        try {
            List<String> parts = new ArrayList<>();
            String remaining = text.trim();
            while (remaining.length() > 175) {
                int cut = remaining.lastIndexOf(' ', 175);
                if (cut < 40) cut = 175;
                parts.add(remaining.substring(0, cut).trim());
                remaining = remaining.substring(cut).trim();
            }
            if (!remaining.isEmpty()) parts.add(remaining);

            ByteArrayOutputStream combined = new ByteArrayOutputStream(16384);
            for (String chunk : parts) {
                String url = "https://translate.googleapis.com/translate_tts?ie=UTF-8&client=tw-ob&tl="
                        + URLEncoder.encode(lang, StandardCharsets.UTF_8)
                        + "&q=" + URLEncoder.encode(chunk, StandardCharsets.UTF_8);
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .timeout(Duration.ofMillis(2600))
                        .header("User-Agent", "Mozilla/5.0")
                        .GET()
                        .build();
                HttpResponse<byte[]> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofByteArray());
                if (resp.statusCode() == 200 && resp.body() != null && resp.body().length > 0) {
                    combined.write(resp.body(), 0, resp.body().length);
                } else {
                    return null;
                }
            }
            return combined.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    private byte[] invokeGeminiTts(String apiKey, String model, String payload) {
        try {
            String url = GEMINI_BASE_URL + model + ":generateContent";
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofMillis(5500))
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            int code = resp.statusCode();
            if (code == 429) {
                MODEL_COOLDOWN_UNTIL.put(model, System.currentTimeMillis() + 18_000L);
                System.err.println("[GeminiVoiceService] TTS 429 on model=" + model);
                return null;
            }
            if (code < 200 || code >= 300 || resp.body() == null) {
                System.err.println("[GeminiVoiceService] TTS HTTP " + code + " on model=" + model);
                return null;
            }
            return extractAudioWavFromEnvelope(resp.body());
        } catch (Exception e) {
            return null;
        }
    }

    static byte[] extractAudioWavFromEnvelope(String body) {
        if (body == null || body.isEmpty()) return null;
        String mime = extractJsonString(body, "mimeType");
        String b64 = extractJsonString(body, "data");
        if (b64.isEmpty()) return null;
        byte[] raw = Base64.getMimeDecoder().decode(b64);
        if (mime.toLowerCase(Locale.ROOT).contains("wav")
                || (raw.length >= 4 && raw[0] == 'R' && raw[1] == 'I' && raw[2] == 'F' && raw[3] == 'F')) {
            return raw;
        }
        int sampleRate = 24000;
        Matcher rm = Pattern.compile("rate=(\\d+)").matcher(mime);
        if (rm.find()) {
            try { sampleRate = Integer.parseInt(rm.group(1)); } catch (NumberFormatException ignored) {}
        }
        return wrapPcm16ToWav(raw, sampleRate);
    }

    static byte[] wrapPcm16ToWav(byte[] pcm, int sampleRate) {
        int byteRate = sampleRate * 2;
        int dataLen = pcm.length;
        int chunkSize = 36 + dataLen;
        byte[] wav = new byte[44 + dataLen];
        wav[0]='R'; wav[1]='I'; wav[2]='F'; wav[3]='F';
        writeLeInt(wav, 4, chunkSize);
        wav[8]='W'; wav[9]='A'; wav[10]='V'; wav[11]='E';
        wav[12]='f'; wav[13]='m'; wav[14]='t'; wav[15]=' ';
        writeLeInt(wav, 16, 16);
        writeLeShort(wav, 20, (short) 1);
        writeLeShort(wav, 22, (short) 1);
        writeLeInt(wav, 24, sampleRate);
        writeLeInt(wav, 28, byteRate);
        writeLeShort(wav, 32, (short) 2);
        writeLeShort(wav, 34, (short) 16);
        wav[36]='d'; wav[37]='a'; wav[38]='t'; wav[39]='a';
        writeLeInt(wav, 40, dataLen);
        System.arraycopy(pcm, 0, wav, 44, dataLen);
        return wav;
    }

    private static void writeLeInt(byte[] buf, int off, int v) {
        buf[off] = (byte) (v & 0xff);
        buf[off + 1] = (byte) ((v >> 8) & 0xff);
        buf[off + 2] = (byte) ((v >> 16) & 0xff);
        buf[off + 3] = (byte) ((v >> 24) & 0xff);
    }

    private static void writeLeShort(byte[] buf, int off, short v) {
        buf[off] = (byte) (v & 0xff);
        buf[off + 1] = (byte) ((v >> 8) & 0xff);
    }

    // --- Minimal Non-Recursive JSON Helpers ---

    private static String stripMarkdownFences(String raw) {
        String s = raw.trim();
        if (s.startsWith("```")) {
            s = s.replaceFirst("^```(?:json)?\\s*", "");
            s = s.replaceFirst("\\s*```$", "");
        }
        return s.trim();
    }

    static String extractJsonString(String json, String key) {
        if (json == null || key == null) return "";
        String needle = "\"" + key + "\"";
        int idx = json.indexOf(needle);
        while (idx != -1) {
            int pos = skipWs(json, idx + needle.length());
            if (pos < json.length() && json.charAt(pos) == ':') {
                int q1 = skipWs(json, pos + 1);
                if (q1 < json.length() && json.charAt(q1) == '"') {
                    return readJsonString(json, q1).trim();
                }
            }
            idx = json.indexOf(needle, idx + needle.length());
        }
        return "";
    }

    static Integer extractJsonInt(String json, String key) {
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(-?\\d+|null)");
        Matcher m = p.matcher(json);
        if (!m.find()) return null;
        String g = m.group(1);
        if ("null".equals(g)) return null;
        try { return Integer.parseInt(g); } catch (NumberFormatException e) { return null; }
    }

    static List<Integer> extractJsonIntArray(String json, String key) {
        List<Integer> out = new ArrayList<>();
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\\[([^\\]]*)\\]");
        Matcher m = p.matcher(json);
        if (!m.find()) return out;
        for (String part : m.group(1).split(",")) {
            String t = part.trim();
            if (t.matches("\\d+")) {
                try { out.add(Integer.parseInt(t)); } catch (NumberFormatException ignored) {}
            }
        }
        return out;
    }

    private static int skipWs(String s, int i) {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
        return i;
    }

    private static String readJsonString(String s, int openQuoteIdx) {
        StringBuilder sb = new StringBuilder();
        for (int i = openQuoteIdx + 1; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char next = s.charAt(++i);
                switch (next) {
                    case '"': sb.append('"'); break;
                    case '\\': sb.append('\\'); break;
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case '/': sb.append('/'); break;
                    default: sb.append(next);
                }
            } else if (c == '"') {
                return sb.toString();
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String sanitizeSpokenPriceIds(String s) {
        return s.replaceAll("\\bitemId\\s*[:=]?\\s*\\d+", "").replaceAll("\\s+", " ").trim();
    }

    private static String formatRupees(BigDecimal p) {
        if (p == null) return "0 rupees";
        return p.stripTrailingZeros().toPlainString() + " rupees";
    }

    private static String upper(String s) {
        return s == null ? "" : s.trim().toUpperCase(Locale.ROOT);
    }
}
