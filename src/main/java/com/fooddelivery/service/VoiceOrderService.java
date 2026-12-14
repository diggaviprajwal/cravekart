package com.fooddelivery.service;

import com.fooddelivery.dao.MenuDAO;
import com.fooddelivery.dao.RestaurantDAO;
import com.fooddelivery.dao.impl.MenuDAOImpl;
import com.fooddelivery.dao.impl.RestaurantDAOImpl;
import com.fooddelivery.model.MenuItem;
import com.fooddelivery.model.Restaurant;
import com.fooddelivery.util.DBConnection;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Stateful, zero-cost, deterministic conversational NLU and MySQL food ordering engine
 * powering CraveKart's real-time two-way voice agent.
 * <p>
 * Understands full conversational sentences, dietary/spice suggestions, ordinal selections,
 * mid-flow corrections, exclusions ("not that one"), price comparisons ("what's cheaper"),
 * quantities, restaurant switching, and strict Menu/Restaurant MySQL truthfulness.
 */
public class VoiceOrderService {

    public enum Status {
        CONFIRM_ITEM,
        AMBIGUOUS_ITEMS,
        AMBIGUOUS_RESTAURANTS,
        SHOW_MENU,
        UNAVAILABLE,
        ASK_RESTAURANT,
        NOT_FOUND,
        SUGGEST_FOOD,
        ASK_OPTION_READOUT,
        ASK_QUANTITY,
        CANCELLED,
        CLARIFY_SMALLTALK
    }

    public static final class MatchResult {
        private Status status;
        private String reply;
        private String spokenReply;
        private Restaurant restaurant;
        private MenuItem matchedItem;
        private int quantity = 1;
        private boolean clearPendingConfirm;
        private List<MenuItem> itemOptions = Collections.emptyList();
        private List<Restaurant> restaurantOptions = Collections.emptyList();

        public Status getStatus() { return status; }
        public void setStatus(Status status) { this.status = status; }
        public String getReply() { return reply; }
        public void setReply(String reply) { this.reply = reply; }
        public String getSpokenReply() { return (spokenReply != null && !spokenReply.isBlank()) ? spokenReply : reply; }
        public void setSpokenReply(String spokenReply) { this.spokenReply = spokenReply; }
        public Restaurant getRestaurant() { return restaurant; }
        public void setRestaurant(Restaurant restaurant) { this.restaurant = restaurant; }
        public MenuItem getMatchedItem() { return matchedItem; }
        public void setMatchedItem(MenuItem matchedItem) { this.matchedItem = matchedItem; }
        public int getQuantity() { return quantity; }
        public void setQuantity(int quantity) { this.quantity = quantity; }
        public boolean isClearPendingConfirm() { return clearPendingConfirm; }
        public void setClearPendingConfirm(boolean clearPendingConfirm) { this.clearPendingConfirm = clearPendingConfirm; }
        public List<MenuItem> getItemOptions() { return itemOptions; }
        public void setItemOptions(List<MenuItem> itemOptions) { this.itemOptions = itemOptions; }
        public List<Restaurant> getRestaurantOptions() { return restaurantOptions; }
        public void setRestaurantOptions(List<Restaurant> restaurantOptions) { this.restaurantOptions = restaurantOptions; }
    }

    private static final long REST_CACHE_TTL_MS = 45_000L;
    private static volatile List<Restaurant> cachedApprovedRestaurants = null;
    private static volatile long cachedApprovedExpiresAt = 0L;

    // Mutually exclusive proteins/diets: never cross-match via fuzzy typos (e.g. mutton != chicken)
    private static final Set<String> EXCLUSIVE_PROTEINS = new HashSet<>(Arrays.asList(
            "chicken", "mutton", "egg", "paneer", "fish", "prawn", "prawns",
            "veg", "vegetarian", "vegan", "mushroom", "gobi", "aloo", "lamb", "keema", "soya", "soy"
    ));

    // Distinguishing style/portion modifiers: separate "Chicken Biryani" vs "Boneless Chicken Biryani" vs "Special"
    private static final Set<String> VARIANT_MODIFIERS = new HashSet<>(Arrays.asList(
            "boneless", "special", "dum", "fry", "roast", "family", "pack", "single",
            "full", "half", "mini", "jumbo", "combo", "double", "triple", "cheese",
            "butter", "garlic", "schezwan", "tandoori", "grilled", "crispy", "chocolate",
            "vanilla", "strawberry", "mango", "cold", "hot", "masala", "plain", "ghee", "hyderabadi", "andhra"
    ));

    // Generic cuisine words that describe a restaurant category rather than exact dish title words
    private static final Set<String> GENERIC_CATEGORY_NOUNS = new HashSet<>(Arrays.asList(
            "ice", "cream", "dessert", "desserts", "sweet", "sweets", "food", "snack", "snacks", "meal", "meals", "drink", "drinks"
    ));

    private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
            "please", "plz", "pls", "can", "you", "could", "would", "will", "shall", "me", "my", "the", "a", "an",
            "i", "want", "need", "like", "order", "add", "give", "get", "bring", "buy", "have", "having", "eat",
            "to", "in", "for", "of", "on", "with", "into", "and", "or", "but", "so", "then", "also",
            "some", "any", "something", "anything", "good",
            "cart", "basket", "food", "plate", "plates", "piece", "pieces", "item", "items", "dish", "dishes",
            "option", "options", "variety", "varieties", "quickly", "now", "hey", "hi", "hello", "feel", "feeling",
            "craving", "crave", "hungry", "love", "prefer", "think", "thinking", "maybe", "about", "how",
            "actually", "wait", "instead", "rather", "make", "it", "them", "that", "this", "one", "ones",
            "those", "these", "just", "only", "uh", "um", "okay", "ok", "sure", "yes", "yeah", "yep", "great", "perfect", "thanks", "thank",
            "madu", "madi", "haki", "haku", "torisu", "torsu", "beku", "saaku", "saku", "alli", "olage", "rupayi", "rs",
            "bere", "enadru", "yenadru", "nanage", "nanna", "nanu", "swalpa", "solpa", "guru", "machaa", "maga", "helu", "kodu", "banni"
    ));

    private static final Map<String, Integer> WORD_NUMBERS = new HashMap<>();
    private static final Map<String, Integer> ORDINAL_WORDS = new HashMap<>();
    private static final Map<String, String> SPEECH_TYPO_SYNONYMS = new ConcurrentHashMap<>();

    static {
        WORD_NUMBERS.put("one", 1);
        WORD_NUMBERS.put("two", 2);
        WORD_NUMBERS.put("three", 3);
        WORD_NUMBERS.put("four", 4);
        WORD_NUMBERS.put("five", 5);
        WORD_NUMBERS.put("six", 6);
        WORD_NUMBERS.put("seven", 7);
        WORD_NUMBERS.put("eight", 8);
        WORD_NUMBERS.put("nine", 9);
        WORD_NUMBERS.put("ten", 10);
        WORD_NUMBERS.put("couple", 2);
        WORD_NUMBERS.put("dozen", 12);
        WORD_NUMBERS.put("ondu", 1);
        WORD_NUMBERS.put("ondhu", 1);
        WORD_NUMBERS.put("eradu", 2);
        WORD_NUMBERS.put("yeradu", 2);
        WORD_NUMBERS.put("mooru", 3);
        WORD_NUMBERS.put("muuru", 3);
        WORD_NUMBERS.put("muru", 3);
        WORD_NUMBERS.put("naalku", 4);
        WORD_NUMBERS.put("nalku", 4);
        WORD_NUMBERS.put("aidu", 5);
        WORD_NUMBERS.put("aaru", 6);
        WORD_NUMBERS.put("elu", 7);
        WORD_NUMBERS.put("entu", 8);
        WORD_NUMBERS.put("ombattu", 9);
        WORD_NUMBERS.put("hattu", 10);

        ORDINAL_WORDS.put("first", 0);
        ORDINAL_WORDS.put("1st", 0);
        ORDINAL_WORDS.put("second", 1);
        ORDINAL_WORDS.put("2nd", 1);
        ORDINAL_WORDS.put("third", 2);
        ORDINAL_WORDS.put("3rd", 2);
        ORDINAL_WORDS.put("fourth", 3);
        ORDINAL_WORDS.put("4th", 3);
        ORDINAL_WORDS.put("fifth", 4);
        ORDINAL_WORDS.put("5th", 4);
        ORDINAL_WORDS.put("sixth", 5);
        ORDINAL_WORDS.put("6th", 5);

        // Common speech-to-text misspellings / spacing / Indian food variations
        SPEECH_TYPO_SYNONYMS.put("biriyani", "biryani");
        SPEECH_TYPO_SYNONYMS.put("biriani", "biryani");
        SPEECH_TYPO_SYNONYMS.put("briyani", "biryani");
        SPEECH_TYPO_SYNONYMS.put("biryanis", "biryani");
        SPEECH_TYPO_SYNONYMS.put("chiken", "chicken");
        SPEECH_TYPO_SYNONYMS.put("chikn", "chicken");
        SPEECH_TYPO_SYNONYMS.put("chikan", "chicken");
        SPEECH_TYPO_SYNONYMS.put("muton", "mutton");
        SPEECH_TYPO_SYNONYMS.put("panner", "paneer");
        SPEECH_TYPO_SYNONYMS.put("panir", "paneer");
        SPEECH_TYPO_SYNONYMS.put("icecreem", "ice cream");
        SPEECH_TYPO_SYNONYMS.put("icecream", "ice cream");
        SPEECH_TYPO_SYNONYMS.put("choco", "chocolate");
        SPEECH_TYPO_SYNONYMS.put("choclate", "chocolate");
        SPEECH_TYPO_SYNONYMS.put("chocolates", "chocolate");
        SPEECH_TYPO_SYNONYMS.put("polarbeer", "polar bear");
        SPEECH_TYPO_SYNONYMS.put("megana", "meghana");
        SPEECH_TYPO_SYNONYMS.put("meghna", "meghana");
        SPEECH_TYPO_SYNONYMS.put("mcdonalds", "mcdonald");
        SPEECH_TYPO_SYNONYMS.put("macdonald", "mcdonald");
        SPEECH_TYPO_SYNONYMS.put("macdonalds", "mcdonald");
        SPEECH_TYPO_SYNONYMS.put("dosas", "dosa");
        SPEECH_TYPO_SYNONYMS.put("dosai", "dosa");
        SPEECH_TYPO_SYNONYMS.put("pizzas", "pizza");
        SPEECH_TYPO_SYNONYMS.put("burgers", "burger");
        SPEECH_TYPO_SYNONYMS.put("coffees", "coffee");
        SPEECH_TYPO_SYNONYMS.put("coffe", "coffee");
        SPEECH_TYPO_SYNONYMS.put("coffeecold", "cold coffee");
        SPEECH_TYPO_SYNONYMS.put("noodles", "noodle");
        SPEECH_TYPO_SYNONYMS.put("momos", "momo");
        SPEECH_TYPO_SYNONYMS.put("waffles", "waffle");
        SPEECH_TYPO_SYNONYMS.put("sundaes", "sundae");
        SPEECH_TYPO_SYNONYMS.put("parotta", "paratha");
        SPEECH_TYPO_SYNONYMS.put("parota", "paratha");
        SPEECH_TYPO_SYNONYMS.put("alu", "aloo");
        SPEECH_TYPO_SYNONYMS.put("tiki", "tikki");
        SPEECH_TYPO_SYNONYMS.put("tikka", "tikka");
        SPEECH_TYPO_SYNONYMS.put("mogali", "mughal");
        SPEECH_TYPO_SYNONYMS.put("mugali", "mughal");
        SPEECH_TYPO_SYNONYMS.put("moghul", "mughal");
        SPEECH_TYPO_SYNONYMS.put("dam", "dum");
        SPEECH_TYPO_SYNONYMS.put("jyada", "zaza");
        SPEECH_TYPO_SYNONYMS.put("jada", "zaza");
        SPEECH_TYPO_SYNONYMS.put("zyada", "zaza");
        SPEECH_TYPO_SYNONYMS.put("sahi", "shahi");
        SPEECH_TYPO_SYNONYMS.put("autocart", "add to cart");
        SPEECH_TYPO_SYNONYMS.put("khara", "spicy");
        SPEECH_TYPO_SYNONYMS.put("kaara", "spicy");
        SPEECH_TYPO_SYNONYMS.put("sihi", "sweet");
    }

    private static final Pattern QTY_WORD_PATTERN = Pattern.compile(
            "\\b(\\d{1,2}|one|two|three|four|five|six|seven|eight|nine|ten|couple|dozen|ondu|ondhu|eradu|yeradu|mooru|muuru|muru|naalku|nalku|aidu|aaru|elu|entu|ombattu|hattu)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern EXPLICIT_QTY_MARKER_PATTERN = Pattern.compile(
            "\\b(?:make\\s+(?:it|them)|change\\s+(?:quantity|qty)\\s+to|qty|quantity|times|x)\\s+(\\d{1,2}|one|two|three|four|five|six|seven|eight|nine|ten|ondu|ondhu|eradu|yeradu|mooru|muuru|muru|naalku|aidu)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern ORDINAL_PATTERN = Pattern.compile(
            "\\b(?:(first|1st|second|2nd|third|3rd|fourth|4th|fifth|5th|sixth|6th|last)(?:\\s+one)?|(?:number|no|option|item)\\s+(\\d|one|two|three|four|five|six))\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern FROM_SPLIT_PATTERN = Pattern.compile(
            "\\b(?:from|at|in)\\s+(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern MENU_INTENT_PATTERN = Pattern.compile(
            "(?:show(?:\\s+me)?|open|view|see|read|what\\s+is\\s+(?:in|on))?\\s*(?:the\\s+)?menu\\s+(?:of|for|at|from)?\\s*(.+)$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern UNDER_PRICE_PATTERN = Pattern.compile(
            "\\b(?:under|below|less\\s+than|within|max)\\s+(?:rs\\.?|rupees)?\\s*(\\d{2,4})\\b", Pattern.CASE_INSENSITIVE);

    private final RestaurantDAO restaurantDAO;
    private final MenuDAO menuDAO;

    public VoiceOrderService() {
        this(new RestaurantDAOImpl(), new MenuDAOImpl());
    }

    public VoiceOrderService(RestaurantDAO restaurantDAO, MenuDAO menuDAO) {
        this.restaurantDAO = restaurantDAO;
        this.menuDAO = menuDAO;
    }

    /**
     * Stateless single-turn convenience overload (backwards-compatible with direct callers & unit tests).
     */
    public MatchResult interpret(String rawMessage, Integer contextRestaurantId) throws SQLException {
        VoiceSessionState tempState = new VoiceSessionState();
        return converse(rawMessage, contextRestaurantId, tempState, null, 1);
    }

    /**
     * Full stateful multi-turn conversational interpreter backed by MySQL DAOs and session dialogue state.
     */
    public MatchResult converse(String rawMessage, Integer pageContextRestaurantId,
                                VoiceSessionState state, Integer pendingConfirmItemId, int pendingConfirmQty) throws SQLException {
        if (state == null) state = new VoiceSessionState();
        int turn = state.nextTurn();
        MatchResult res = new MatchResult();
        String cleaned = preNormalizeSpeech(rawMessage);
        if (cleaned.isEmpty()) {
            res.setStatus(Status.CLARIFY_SMALLTALK);
            res.setReply("I'm listening — tell me what you feel like eating, or ask me for a suggestion!");
            return res;
        }

        List<Restaurant> approved = loadApprovedRestaurantsCached();
        if (approved.isEmpty()) {
            res.setStatus(Status.NOT_FOUND);
            res.setReply("No approved restaurants are available right now.");
            return res;
        }

        // Sync effective active restaurant from explicit session memory or current restaurant detail page
        Restaurant activeRest = null;
        if (state.getActiveRestaurantId() != null) {
            activeRest = findById(approved, state.getActiveRestaurantId());
        }
        if (activeRest == null && pageContextRestaurantId != null && pageContextRestaurantId > 0) {
            activeRest = findById(approved, pageContextRestaurantId);
            if (activeRest != null) state.setActiveRestaurant(activeRest);
        }

        // 1. Explicit abandonment / cancellation of current item draft
        if (isOrderDropIntent(cleaned)) {
            state.resetOrderDraft();
            res.setStatus(Status.CANCELLED);
            res.setClearPendingConfirm(true);
            res.setReply("No problem at all — I cleared that request. Just tell me whenever you'd like something else.");
            return res;
        }

        // 2. Switch / change restaurant explicitly
        if (isSwitchRestaurantIntent(cleaned)) {
            state.clearActiveRestaurant();
            state.setLastDishQuery(null);
            state.setQuantityDraft(null);
            state.getLastPresentedItems().clear();
            state.getExcludedItemIds().clear();
            state.setAwaitingOptionReadout(false);
            state.setAwaitingQuantity(null, null);
            List<Restaurant> topOpen = topOpenRestaurants(approved, 5);
            state.setLastRestaurantOptions(topOpen);
            res.setStatus(Status.ASK_RESTAURANT);
            res.setClearPendingConfirm(true);
            res.setRestaurantOptions(topOpen);
            StringBuilder rNames = new StringBuilder();
            for (int i = 0; i < Math.min(3, topOpen.size()); i++) {
                if (i > 0) rNames.append(i == Math.min(3, topOpen.size()) - 1 ? ", or " : ", ");
                rNames.append(topOpen.get(i).getName());
            }
            res.setReply("Sure, let's pick another place! Which restaurant would you like — for example " + rNames + "?");
            return res;
        }

        // 3. Answering "How many would you like?" after picking a dish option
        QuantityExtraction qtyInfo = extractConversationalQuantity(cleaned);
        if (state.getSelectedItemAwaitingQuantity() != null && qtyInfo.explicit
                && !containsNewDishWords(cleaned, approved, activeRest)) {
            MenuItem awaitedItem = state.getSelectedItemAwaitingQuantity();
            Restaurant awaitedRest = state.getSelectedRestaurantAwaitingQuantity();
            if (awaitedRest == null) awaitedRest = findById(approved, awaitedItem.getRestaurantId());
            state.clearAwaitingQuantity();
            return buildConfirmResult(awaitedItem, awaitedRest, qtyInfo.quantity, res, state, turn);
        }

        // 4. Answering "Would you like to hear the options?" OR bare "yes/tell me more" on an active option list
        if (!state.getLastPresentedItems().isEmpty()) {
            if (state.isAwaitingOptionReadout() && isYesHearOptions(cleaned)) {
                state.setAwaitingOptionReadout(false);
                List<MenuItem> opts = state.getLastPresentedItems();
                res.setStatus(Status.AMBIGUOUS_ITEMS);
                res.setRestaurant(activeRest);
                res.setQuantity(state.getQuantityDraft() != null ? state.getQuantityDraft() : 1);
                res.setItemOptions(opts);
                res.setReply(buildNumberedOptionsText(opts, false));
                res.setSpokenReply(buildNumberedOptionsText(opts, true));
                return res;
            }
            if (isYesHearOptions(cleaned)) {
                List<MenuItem> opts = state.getLastPresentedItems();
                res.setStatus(Status.AMBIGUOUS_ITEMS);
                res.setRestaurant(activeRest);
                res.setQuantity(state.getQuantityDraft() != null ? state.getQuantityDraft() : 1);
                res.setItemOptions(opts);
                res.setReply("Here are those options again: " + buildNumberedOptionsText(opts, false));
                res.setSpokenReply("Sure, here they are again. " + buildNumberedOptionsText(opts, true));
                return res;
            }
            if (state.isAwaitingOptionReadout() && isNegativeWord(cleaned)) {
                state.setAwaitingOptionReadout(false);
                res.setStatus(Status.CLARIFY_SMALLTALK);
                res.setRestaurant(activeRest);
                res.setReply("Got it. Which dish name or flavour would you prefer instead?");
                return res;
            }
        }

        // 5. "Add one more" (to pending confirmation OR most recently added/confirmed dish)
        if (isAddOneMoreIntent(cleaned)) {
            if (pendingConfirmItemId != null && pendingConfirmItemId > 0) {
                MenuItem pi = menuDAO.getMenuItemById(pendingConfirmItemId);
                if (pi != null) {
                    Restaurant pr = findById(approved, pi.getRestaurantId());
                    int newQty = Math.min(20, Math.max(1, pendingConfirmQty) + 1);
                    return buildConfirmResult(pi, pr, newQty, res, state, turn);
                }
            }
            if (state.getLastConfirmedOrAddedItem() != null) {
                MenuItem last = menuDAO.getMenuItemById(state.getLastConfirmedOrAddedItem().getItemId());
                if (last != null) {
                    Restaurant pr = findById(approved, last.getRestaurantId());
                    return buildConfirmResult(last, pr, 1, res, state, turn);
                }
            }
        }

        // 5b. "Same one" / "the same" -> recall previously selected/added dish
        if (isSameOneIntent(cleaned)) {
            MenuItem target = null;
            if (pendingConfirmItemId != null && pendingConfirmItemId > 0) {
                target = menuDAO.getMenuItemById(pendingConfirmItemId);
            } else if (state.getLastConfirmedOrAddedItem() != null) {
                target = menuDAO.getMenuItemById(state.getLastConfirmedOrAddedItem().getItemId());
            }
            if (target != null && target.isAvailable()) {
                Restaurant tr = findById(approved, target.getRestaurantId());
                int q = qtyInfo.explicit ? qtyInfo.quantity : Math.max(1, state.getLastAddedQuantity());
                return buildConfirmResult(target, tr, q, res, state, turn);
            }
            res.setStatus(Status.CLARIFY_SMALLTALK);
            res.setRestaurant(activeRest);
            res.setReply("We haven't confirmed a dish yet — tell me which item you want, and I'll queue it up!");
            return res;
        }

        // 6. Dietary / variant swap ("No, the veg one" / "make it veg")
        if (isVegSwapIntent(cleaned)) {
            MatchResult vegRes = handleVegSwap(activeRest, approved, state, pendingConfirmItemId, qtyInfo.explicit ? qtyInfo.quantity : pendingConfirmQty, turn);
            if (vegRes != null) return vegRes;
        }

        // 6b. Rejection / "No, not that one" / "I meant the other burger"
        if (isRejectionAlternativeIntent(cleaned)) {
            if (pendingConfirmItemId != null && pendingConfirmItemId > 0) {
                state.excludeItemId(pendingConfirmItemId);
            } else if (!state.getLastPresentedItems().isEmpty()) {
                state.excludeItemId(state.getLastPresentedItems().get(0).getItemId());
            } else if (state.getSelectedItemAwaitingQuantity() != null) {
                state.excludeItemId(state.getSelectedItemAwaitingQuantity().getItemId());
                state.clearAwaitingQuantity();
            }

            List<MenuItem> altPool = buildAlternativePool(cleaned, activeRest, state, approved);
            if (altPool.size() == 1) {
                MenuItem next = altPool.get(0);
                Restaurant nr = findById(approved, next.getRestaurantId());
                int q = state.getQuantityDraft() != null ? state.getQuantityDraft() : (pendingConfirmItemId != null ? pendingConfirmQty : 1);
                res.setClearPendingConfirm(true);
                return buildConfirmResult(next, nr, q, res, state, turn);
            }
            if (!altPool.isEmpty()) {
                List<MenuItem> capped = altPool.size() > 5 ? altPool.subList(0, 5) : altPool;
                state.setLastPresentedItems(capped);
                res.setStatus(Status.AMBIGUOUS_ITEMS);
                res.setClearPendingConfirm(true);
                res.setRestaurant(activeRest);
                res.setItemOptions(capped);
                res.setReply("Sorry about that! Here are the other options: " + buildNumberedOptionsText(capped, false));
                res.setSpokenReply("Sorry about that. Here are the other choices. " + buildNumberedOptionsText(capped, true));
                return res;
            }
        }

        // 7. Cheapest / lower price comparison ("What's cheaper?")
        if (isCheaperQueryIntent(cleaned)) {
            return handleCheapestQuery(cleaned, activeRest, approved, state, pendingConfirmItemId, pendingConfirmQty, turn);
        }

        // 8. Pure quantity update when an item is already awaiting confirmation, selected, or just ordered ("Yes, make it three", "Add 3")
        if (qtyInfo.explicit && isPureQuantityModification(cleaned)) {
            MenuItem targetPi = null;
            if (pendingConfirmItemId != null && pendingConfirmItemId > 0) {
                targetPi = menuDAO.getMenuItemById(pendingConfirmItemId);
            } else if (state.getLastConfirmedOrAddedItem() != null) {
                targetPi = menuDAO.getMenuItemById(state.getLastConfirmedOrAddedItem().getItemId());
            } else if (state.getLastPresentedItems().size() == 1) {
                targetPi = menuDAO.getMenuItemById(state.getLastPresentedItems().get(0).getItemId());
            }
            if (targetPi != null) {
                Restaurant pr = findById(approved, targetPi.getRestaurantId());
                return buildConfirmResult(targetPi, pr, qtyInfo.quantity, res, state, turn);
            }
            if (!state.getLastPresentedItems().isEmpty()) {
                state.setQuantityDraft(qtyInfo.quantity);
                res.setStatus(Status.AMBIGUOUS_ITEMS);
                res.setRestaurant(activeRest);
                res.setQuantity(qtyInfo.quantity);
                res.setItemOptions(state.getLastPresentedItems());
                res.setReply("Got it — quantity set to " + qtyInfo.quantity + ". Which option would you like: " + buildNumberedOptionsText(state.getLastPresentedItems(), false));
                res.setSpokenReply("Sure, I noted quantity " + qtyInfo.quantity + ". Which option would you like? " + buildNumberedOptionsText(state.getLastPresentedItems(), true));
                return res;
            }
        }

        // 9. Ordinal reference ("The second one", "first one", "number 2", "last one")
        Integer ordinalIdx = extractOrdinalIndex(cleaned, state.getLastPresentedItems().size());
        if (ordinalIdx != null && !state.getLastPresentedItems().isEmpty()) {
            List<MenuItem> pool = state.getLastPresentedItems();
            int safeIdx = Math.max(0, Math.min(pool.size() - 1, ordinalIdx));
            MenuItem chosen = menuDAO.getMenuItemById(pool.get(safeIdx).getItemId());
            if (chosen == null) chosen = pool.get(safeIdx);
            Restaurant chosenRest = findById(approved, chosen.getRestaurantId());
            if (!chosen.isAvailable() || (chosenRest != null && !chosenRest.isOpen())) {
                res.setStatus(Status.UNAVAILABLE);
                res.setReply("Sorry, " + chosen.getName() + " is currently unavailable. Want to pick another one?");
                return res;
            }
            if (chosenRest != null) state.setActiveRestaurant(chosenRest);
            state.setAwaitingOptionReadout(false);
            if (qtyInfo.explicit) {
                return buildConfirmResult(chosen, chosenRest, qtyInfo.quantity, res, state, turn);
            }
            // Natural conversational turn: ask quantity when choosing from options without stating a count
            state.setAwaitingQuantity(chosen, chosenRest);
            res.setStatus(Status.ASK_QUANTITY);
            res.setClearPendingConfirm(true);
            res.setRestaurant(chosenRest);
            res.setMatchedItem(chosen);
            String cleanName = chosen.getName();
            String dispPrice = formatDisplayPrice(chosen.getPrice());
            res.setReply("Great! " + cleanName + " (" + dispPrice + "). How many would you like?");
            res.setSpokenReply("Great choice, " + cleanName + " at " + formatSpokenRupees(chosen.getPrice()) + ". How many would you like?");
            return res;
        }
        // Ordinal on restaurant list
        Integer restOrdIdx = extractOrdinalIndex(cleaned, state.getLastRestaurantOptions().size());
        if (restOrdIdx != null && !state.getLastRestaurantOptions().isEmpty()) {
            Restaurant chosenRest = state.getLastRestaurantOptions().get(
                    Math.max(0, Math.min(state.getLastRestaurantOptions().size() - 1, restOrdIdx)));
            state.setActiveRestaurant(chosenRest);
            state.getLastRestaurantOptions().clear();
            if (state.getLastDishQuery() != null && !state.getLastDishQuery().isBlank()) {
                int q = state.getQuantityDraft() != null ? state.getQuantityDraft() : 1;
                return matchItemInRestaurantConversational(chosenRest, state.getLastDishQuery(), q, res, state, turn);
            }
            return introduceRestaurant(chosenRest, state, res);
        }

        // 10. Hunger / Suggest Food / Preference Q&A ("Hi, I am hungry. Can you suggest something good?", "spicy", "vegetarian")
        if (isSuggestionOrPreferenceTurn(cleaned, state, activeRest, approved)) {
            return handleFoodSuggestion(cleaned, activeRest, approved, state, turn);
        }

        // 11. Pure greeting / polite conversational small-talk (only when NO food/restaurant intent)
        if (isPureSmalltalk(cleaned)) {
            res.setStatus(Status.CLARIFY_SMALLTALK);
            if (activeRest != null) {
                res.setRestaurant(activeRest);
                res.setReply("Hey there! You're browsing " + activeRest.getName() + ". What dish sounds good today?");
            } else {
                res.setReply("Hi! I'm ready whenever you are. Tell me what you're craving, or say \"suggest something good\"!");
            }
            return res;
        }

        // 12. Narrowing inside currently presented ambiguous options (e.g. "The boneless one, and make it two")
        if (!state.getLastPresentedItems().isEmpty() && isReferenceOrModifierNarrowing(cleaned, state, approved)) {
            String narrowedQuery = cleanDishQuery(stripCorrectionPrefixes(cleaned), activeRest);
            if (!narrowedQuery.isEmpty()) {
                MenuSelectionResult narrow = selectMatchingItems(narrowedQuery, state.getLastPresentedItems());
                if (narrow.exactUnambiguous != null) {
                    MenuItem chosen = narrow.exactUnambiguous;
                    Restaurant cr = findById(approved, chosen.getRestaurantId());
                    int q = qtyInfo.explicit ? qtyInfo.quantity : (state.getQuantityDraft() != null ? state.getQuantityDraft() : 1);
                    state.setAwaitingOptionReadout(false);
                    return buildConfirmResult(chosen, cr, q, res, state, turn);
                }
                if (narrow.candidates.size() == 1) {
                    MenuItem chosen = narrow.candidates.get(0);
                    Restaurant cr = findById(approved, chosen.getRestaurantId());
                    int q = qtyInfo.explicit ? qtyInfo.quantity : (state.getQuantityDraft() != null ? state.getQuantityDraft() : 1);
                    state.setAwaitingOptionReadout(false);
                    return buildConfirmResult(chosen, cr, q, res, state, turn);
                }
                if (narrow.candidates.size() > 1) {
                    state.setLastPresentedItems(narrow.candidates);
                    if (qtyInfo.explicit) state.setQuantityDraft(qtyInfo.quantity);
                    return buildAmbiguousItemsResult(activeRest, narrow.candidates,
                            qtyInfo.explicit ? qtyInfo.quantity : 1, res, state, turn, narrowedQuery);
                }
            }
        }

        // 13. Clear awaiting preference/option flags once user moves into a concrete order/search
        state.setAwaitingPreference(false);
        state.setAwaitingOptionReadout(false);
        state.clearAwaitingQuantity();

        // Strip mid-conversation correction phrases ("Actually, make it mutton biryani" -> "mutton biryani")
        String orderPhrase = stripCorrectionPrefixes(cleaned);
        if (qtyInfo.explicit) {
            state.setQuantityDraft(qtyInfo.quantity);
        }
        int effectiveQty = qtyInfo.explicit ? qtyInfo.quantity : 1;
        res.setQuantity(effectiveQty);

        // 14. Explicit "Show menu of Meghana"
        Matcher menuMatcher = MENU_INTENT_PATTERN.matcher(orderPhrase);
        if (menuMatcher.find()) {
            String restHint = stripStopWords(menuMatcher.group(1));
            Restaurant target = findBestRestaurant(restHint, approved);
            if (target == null) target = activeRest;
            if (target == null) {
                List<Restaurant> topOpen = topOpenRestaurants(approved, 5);
                state.setLastRestaurantOptions(topOpen);
                res.setStatus(Status.ASK_RESTAURANT);
                res.setReply("Which restaurant's menu would you like to hear?");
                res.setRestaurantOptions(topOpen);
                return res;
            }
            state.setActiveRestaurant(target);
            return introduceRestaurant(target, state, res);
        }

        // 15. Split "... from/at/in <restaurant>"
        String itemPart = orderPhrase;
        String restPart = null;
        Matcher fromM = FROM_SPLIT_PATTERN.matcher(orderPhrase);
        if (fromM.find()) {
            restPart = fromM.group(1).trim().replaceAll("\\b(to\\s+(?:my\\s+)?cart|please)\\b", "").trim();
            itemPart = orderPhrase.substring(0, fromM.start()).trim();
        }
        itemPart = itemPart.replaceAll("\\b(to\\s+(?:my\\s+)?cart)\\b", "").trim();

        Restaurant explicitRest = null;
        if (restPart != null && !restPart.isEmpty()) {
            explicitRest = findBestRestaurant(restPart, approved);
            if (explicitRest == null) {
                res.setStatus(Status.NOT_FOUND);
                res.setRestaurantOptions(topOpenRestaurants(approved, 4));
                state.setLastRestaurantOptions(res.getRestaurantOptions());
                res.setReply("I couldn't find a kitchen called \"" + restPart + "\". Would you like me to suggest another open restaurant?");
                return res;
            }
            state.setActiveRestaurant(explicitRest);
        } else {
            // Check if the utterance itself is just a restaurant name ("Meghana", "Polar Bear") OR starts with one
            Restaurant wholeRest = findBestRestaurant(cleanDishQuery(itemPart, null), approved);
            if (wholeRest != null && isMostlyRestaurantName(itemPart, wholeRest)) {
                explicitRest = wholeRest;
                state.setActiveRestaurant(explicitRest);
                itemPart = "";
            } else {
                Restaurant prefixRest = findEmbeddedRestaurantPrefix(itemPart, approved);
                if (prefixRest != null) {
                    explicitRest = prefixRest;
                    state.setActiveRestaurant(prefixRest);
                }
            }
        }

        Restaurant targetRest = (explicitRest != null) ? explicitRest : activeRest;
        String dishQuery = cleanDishQuery(itemPart, targetRest);

        // User named ONLY a restaurant ("Meghana." or "I want to order something from Polar Bear.")
        if (dishQuery.isEmpty() && targetRest != null) {
            // Did they name a restaurant right after asking for a dish ("I want chicken biryani" -> "Meghana")?
            if (state.getLastDishQuery() != null && !state.getLastDishQuery().isBlank() && isBareRestaurantFollowup(cleaned, explicitRest)) {
                int rememberQty = state.getQuantityDraft() != null ? state.getQuantityDraft() : effectiveQty;
                return matchItemInRestaurantConversational(targetRest, state.getLastDishQuery(), rememberQty, res, state, turn);
            }
            state.setLastDishQuery(null);
            return introduceRestaurant(targetRest, state, res);
        }

        // Remember meaningful dish queries across turns (never store filler/yes/no words)
        if (!dishQuery.isEmpty() && !isYesHearOptions(dishQuery) && !isNegativeWord(dishQuery)) {
            state.setLastDishQuery(dishQuery);
        }

        if (targetRest != null) {
            MatchResult restMatch = matchItemInRestaurantConversational(targetRest, dishQuery, effectiveQty, res, state, turn);
            // If active restaurant didn't carry the new dish AND user did NOT name a restaurant in this turn, search across kitchens
            if (restMatch.getStatus() == Status.NOT_FOUND && explicitRest == null) {
                MatchResult globalTry = searchAcrossApprovedRestaurants(cleanDishQuery(itemPart, null), effectiveQty, approved, state, turn);
                if (globalTry.getStatus() != Status.NOT_FOUND) {
                    return globalTry;
                }
            }
            return restMatch;
        }

        // 16. Global search when no restaurant selected yet
        return searchAcrossApprovedRestaurants(dishQuery, effectiveQty, approved, state, turn);
    }

    /**
     * Backward-compatible 4-arg method preserved for existing callers.
     */
    public MatchResult matchItemInRestaurant(Restaurant rest, String rawDishQuery, int quantity, MatchResult out) throws SQLException {
        return matchItemInRestaurantConversational(rest, rawDishQuery, quantity, out, new VoiceSessionState(), 1);
    }

    private MatchResult matchItemInRestaurantConversational(Restaurant rest, String rawDishQuery, int quantity,
                                                            MatchResult out, VoiceSessionState state, int turn) throws SQLException {
        List<MenuItem> allItems = menuDAO.getMenuItemsByRestaurant(rest.getRestaurantId(), false);
        if (allItems.isEmpty()) {
            out.setStatus(Status.NOT_FOUND);
            out.setRestaurant(rest);
            out.setReply(rest.getName() + " has no menu items listed right now.");
            return out;
        }

        MenuSelectionResult selection = selectMatchingItems(rawDishQuery, allItems);
        if (selection.exactUnambiguous == null && selection.candidates.isEmpty() && rest.getName() != null) {
            String strippedRest = stripRestaurantWordsFromDish(rawDishQuery, rest.getName());
            if (!strippedRest.isEmpty() && !strippedRest.equals(rawDishQuery)) {
                selection = selectMatchingItems(strippedRest, allItems);
            }
        }
        // Smart category fallback: e.g. "Chocolate ice cream" at Polar Bear (Ice Cream/Desserts) -> strip "ice", "cream" and match "chocolate"
        if (selection.exactUnambiguous == null && selection.candidates.isEmpty()) {
            String withoutCat = stripGenericCategoryNouns(rawDishQuery);
            if (!withoutCat.isEmpty() && !withoutCat.equals(rawDishQuery)) {
                selection = selectMatchingItems(withoutCat, allItems);
            } else if (withoutCat.isEmpty() && !rawDishQuery.isBlank()) {
                // User asked for restaurant's signature category itself (e.g. "ice cream" at Polar Bear)
                return introduceRestaurant(rest, state, out);
            }
        }

        out.setRestaurant(rest);
        out.setQuantity(quantity);

        if (selection.exactUnambiguous != null) {
            return buildConfirmOrUnavailable(selection.exactUnambiguous, rest, quantity, out, state, turn);
        }

        if (!selection.candidates.isEmpty()) {
            List<MenuItem> availableCandidates = new ArrayList<>();
            for (MenuItem c : selection.candidates) {
                if (c.isAvailable() && !state.getExcludedItemIds().contains(c.getItemId())) {
                    availableCandidates.add(c);
                }
            }
            if (availableCandidates.isEmpty()) {
                for (MenuItem c : selection.candidates) {
                    if (c.isAvailable()) availableCandidates.add(c);
                }
            }
            if (availableCandidates.isEmpty()) {
                out.setStatus(Status.UNAVAILABLE);
                out.setMatchedItem(selection.candidates.get(0));
                out.setReply("Matching items at " + rest.getName() + " are currently unavailable.");
                return out;
            }
            if (availableCandidates.size() == 1) {
                return buildConfirmOrUnavailable(availableCandidates.get(0), rest, quantity, out, state, turn);
            }

            List<MenuItem> topOpts = availableCandidates.size() > 6 ? availableCandidates.subList(0, 6) : availableCandidates;
            state.setLastPresentedItems(topOpts);
            if (quantity > 1) state.setQuantityDraft(quantity);
            return buildAmbiguousItemsResult(rest, topOpts, quantity, out, state, turn, rawDishQuery);
        }

        out.setStatus(Status.NOT_FOUND);
        List<MenuItem> sampleAvail = menuDAO.getMenuItemsByRestaurant(rest.getRestaurantId(), true);
        List<MenuItem> topSample = sampleAvail.size() > 4 ? sampleAvail.subList(0, 4) : sampleAvail;
        if (!topSample.isEmpty() && state.getLastPresentedItems().isEmpty()) {
            state.setLastPresentedItems(topSample);
        }
        out.setItemOptions(topSample);
        out.setReply("I couldn't find \"" + rawDishQuery + "\" on " + rest.getName() + "'s menu. Would you like to hear what they have instead, or try another restaurant?");
        return out;
    }

    private MatchResult buildConfirmOrUnavailable(MenuItem item, Restaurant rest, int quantity,
                                                  MatchResult out, VoiceSessionState state, int turn) {
        if (!item.isAvailable()) {
            out.setStatus(Status.UNAVAILABLE);
            out.setMatchedItem(item);
            out.setReply("Sorry, " + item.getName() + " from " + rest.getName() + " is currently sold out.");
            return out;
        }
        if (!rest.isOpen()) {
            out.setStatus(Status.UNAVAILABLE);
            out.setMatchedItem(item);
            out.setReply(rest.getName() + " is closed at the moment.");
            return out;
        }
        return buildConfirmResult(item, rest, quantity, out, state, turn);
    }

    private MatchResult buildConfirmResult(MenuItem item, Restaurant rest, int quantity,
                                           MatchResult out, VoiceSessionState state, int turn) {
        int safeQty = Math.max(1, Math.min(20, quantity));
        if (rest != null) state.setActiveRestaurant(rest);
        state.setAwaitingOptionReadout(false);
        state.clearAwaitingQuantity();
        state.setQuantityDraft(safeQty);
        state.rememberLastItem(item, rest, safeQty);

        out.setStatus(Status.CONFIRM_ITEM);
        out.setRestaurant(rest);
        out.setMatchedItem(item);
        out.setQuantity(safeQty);

        BigDecimal total = item.getPrice().multiply(BigDecimal.valueOf(safeQty));
        String restName = (rest != null && rest.getName() != null) ? rest.getName() : item.getRestaurantName();
        String pluralItem = safeQty > 1 ? item.getName() : item.getName();

        String displayMsg = "I found " + safeQty + " × " + pluralItem + " from " + restName
                + " (₹" + item.getPrice() + " each, total ₹" + total + "). Shall I add it to your cart?";

        String spokenLead;
        switch (turn % 3) {
            case 0: spokenLead = "Perfect! "; break;
            case 1: spokenLead = "Got it! "; break;
            default: spokenLead = "Sounds good! "; break;
        }
        String spokenMsg = spokenLead + safeQty + " " + pluralItem + " from " + restName
                + ", coming to " + formatSpokenRupees(total) + ". Should I add "
                + (safeQty > 1 ? "them" : "that") + " to your cart?";
        out.setReply(displayMsg);
        out.setSpokenReply(spokenMsg);
        return out;
    }

    private MatchResult buildAmbiguousItemsResult(Restaurant rest, List<MenuItem> topOpts, int qty,
                                                  MatchResult out, VoiceSessionState state, int turn, String dishHint) {
        out.setRestaurant(rest);
        out.setQuantity(qty);
        out.setItemOptions(topOpts);
        state.setLastPresentedItems(topOpts);

        // If 3 or more options, offer natural two-step voice choice ("Would you like to hear the options?")
        if (topOpts.size() >= 3) {
            state.setAwaitingOptionReadout(true);
            out.setStatus(Status.ASK_OPTION_READOUT);
            String rName = (rest != null) ? rest.getName() : "multiple kitchens";
            String hintLabel = (dishHint != null && !dishHint.isBlank()) ? dishHint : "matching";
            String disp = "I found " + topOpts.size() + " matching " + hintLabel + " options at " + rName
                    + ". Say yes to hear them, or name the one you want!";
            String spoken = "I found " + topOpts.size() + " matching " + hintLabel + " options at " + rName
                    + ". Would you like to hear the options?";
            out.setReply(disp);
            out.setSpokenReply(spoken);
            return out;
        }

        // For crisp 2-option comparison, name them naturally right away!
        out.setStatus(Status.AMBIGUOUS_ITEMS);
        MenuItem a = topOpts.get(0);
        MenuItem b = topOpts.get(1);
        String rName = (rest != null) ? (" at " + rest.getName()) : "";
        String disp = "Which one" + rName + " would you prefer: " + a.getName() + " (₹" + a.getPrice() + ") or "
                + b.getName() + " (₹" + b.getPrice() + ")?";
        String spoken = "Sure! Would you prefer " + a.getName() + " for " + formatSpokenRupees(a.getPrice())
                + ", or " + b.getName() + " for " + formatSpokenRupees(b.getPrice()) + "?";
        out.setReply(disp);
        out.setSpokenReply(spoken);
        return out;
    }

    private MatchResult introduceRestaurant(Restaurant rest, VoiceSessionState state, MatchResult out) throws SQLException {
        state.setActiveRestaurant(rest);
        List<MenuItem> avail = menuDAO.getMenuItemsByRestaurant(rest.getRestaurantId(), true);
        List<MenuItem> featured = new ArrayList<>();
        for (MenuItem m : avail) {
            if (m.isBestseller()) featured.add(m);
        }
        if (featured.isEmpty()) featured = avail;
        List<MenuItem> top = featured.size() > 5 ? featured.subList(0, 5) : featured;
        state.setLastPresentedItems(top);
        out.setStatus(Status.SHOW_MENU);
        out.setRestaurant(rest);
        out.setItemOptions(top);
        if (avail.isEmpty()) {
            out.setReply(rest.getName() + " doesn't have any available items right now.");
            return out;
        }
        String cuisineLabel = (rest.getCuisineType() != null && !rest.getCuisineType().isBlank())
                ? rest.getCuisineType().split(",")[0].trim().toLowerCase(Locale.ROOT)
                : "specialties";
        String firstBest = top.get(0).getName();
        String secondBest = top.size() > 1 ? top.get(1).getName() : null;
        String disp = rest.getName() + " is ready (" + avail.size() + " dishes available, e.g. " + firstBest
                + (secondBest != null ? ", " + secondBest : "") + "). What would you like?";
        String spoken = "Sure, " + rest.getName() + " is ready! We have " + avail.size() + " " + cuisineLabel
                + " options including " + firstBest + (secondBest != null ? " and " + secondBest : "")
                + ". What would you like?";
        out.setReply(disp);
        out.setSpokenReply(spoken);
        return out;
    }

    private MatchResult handleFoodSuggestion(String cleaned, Restaurant activeRest, List<Restaurant> approved,
                                             VoiceSessionState state, int turn) throws SQLException {
        MatchResult out = new MatchResult();
        out.setRestaurant(activeRest);

        boolean wantsVeg = cleaned.contains("vegetarian") || cleaned.contains("veg food") || cleaned.matches(".*\\bveg\\b.*") && !cleaned.contains("non veg");
        boolean wantsNonVeg = cleaned.contains("non veg") || cleaned.contains("non vegetarian") || cleaned.contains("chicken") || cleaned.contains("mutton") || cleaned.contains("egg");
        boolean wantsSpicy = cleaned.contains("spicy") || cleaned.contains("hot") || cleaned.contains("masala") || cleaned.contains("andhra") || cleaned.contains("chilli");
        boolean wantsSweet = cleaned.contains("sweet") || cleaned.contains("dessert") || cleaned.contains("cake") || cleaned.contains("ice cream") || cleaned.contains("waffle");
        Integer maxPrice = extractMaxBudget(cleaned);

        boolean hasSpecificPref = wantsVeg || wantsNonVeg || wantsSpicy || wantsSweet || maxPrice != null;

        // First-turn open hunger request -> ask clarifying preference naturally!
        if (!hasSpecificPref && !state.isAwaitingPreference()) {
            state.setAwaitingPreference(true);
            out.setStatus(Status.SUGGEST_FOOD);
            if (activeRest != null) {
                out.setReply("Of course! At " + activeRest.getName() + ", are you in the mood for something spicy, vegetarian, non-vegetarian, or sweet?");
            } else {
                out.setReply("Of course! Are you looking for something spicy, vegetarian, non-vegetarian, or a sweet dessert?");
            }
            return out;
        }

        state.setAwaitingPreference(false);
        List<MenuItem> candidates = new ArrayList<>();
        String sql = "SELECT m.*, COALESCE(m.cuisine_tag, c.name, 'Specials') AS category_name, r.name AS rest_name "
                + "FROM menu_items m "
                + "JOIN restaurants r ON m.restaurant_id = r.restaurant_id "
                + "LEFT JOIN menu_categories c ON m.category_id = c.category_id "
                + "WHERE r.is_approved = TRUE AND COALESCE(r.status,'APPROVED') = 'APPROVED' "
                + "AND r.is_open = TRUE AND m.is_available = TRUE "
                + (activeRest != null ? "AND r.restaurant_id = ? " : "")
                + "ORDER BY " + (wantsSpicy ? "CASE WHEN UPPER(m.spice_level)='HOT' THEN 0 ELSE 1 END, " : "")
                + "m.is_bestseller DESC, r.rating DESC, m.price ASC LIMIT 80";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (activeRest != null) ps.setInt(1, activeRest.getRestaurantId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    MenuItem m = mapQuickMenuItem(rs);
                    if (state.getExcludedItemIds().contains(m.getItemId())) continue;
                    if (wantsVeg && !m.isVeg()) continue;
                    if (wantsNonVeg && m.isVeg()) continue;
                    if (maxPrice != null && m.getPrice().compareTo(BigDecimal.valueOf(maxPrice)) > 0) continue;
                    if (wantsSpicy) {
                        String spice = m.getSpiceLevel() != null ? m.getSpiceLevel().toUpperCase(Locale.ROOT) : "";
                        String lowName = m.getName().toLowerCase(Locale.ROOT);
                        if (lowName.contains("shikanji") || lowName.contains("cooler") || lowName.contains("latte")
                                || lowName.contains("coffee") || lowName.contains("shake") || lowName.contains("lemonade")) {
                            continue;
                        }
                        if (!"HOT".equals(spice) && !lowName.contains("spicy") && !lowName.contains("chilli")
                                && !lowName.contains("peri") && !lowName.contains("andhra")) {
                            continue;
                        }
                    }
                    if (wantsSweet) {
                        String txt = (m.getName() + " " + (m.getCategoryName() != null ? m.getCategoryName() : "")).toLowerCase(Locale.ROOT);
                        if (!txt.contains("chocolate") && !txt.contains("sundae") && !txt.contains("waffle")
                                && !txt.contains("cake") && !txt.contains("pastry") && !txt.contains("sweet")
                                && !txt.contains("jamun") && !txt.contains("dessert")) {
                            continue;
                        }
                    }
                    candidates.add(m);
                    if (candidates.size() >= 4) break;
                }
            }
        }

        if (candidates.isEmpty()) {
            // Relax slightly so customer always gets real available bestsellers
            List<MenuItem> fallback = activeRest != null
                    ? menuDAO.getMenuItemsByRestaurant(activeRest.getRestaurantId(), true)
                    : loadTopOpenBestsellers(4);
            candidates.addAll(fallback.size() > 4 ? fallback.subList(0, 4) : fallback);
        }

        if (candidates.isEmpty()) {
            out.setStatus(Status.NOT_FOUND);
            out.setReply("I couldn't find matching dishes right now. Tell me a dish name or restaurant to check!");
            return out;
        }

        state.setLastPresentedItems(candidates);
        out.setStatus(Status.SUGGEST_FOOD);
        out.setItemOptions(candidates);

        StringBuilder disp = new StringBuilder("Here are my top picks");
        if (activeRest != null) disp.append(" from ").append(activeRest.getName());
        disp.append(": ");
        StringBuilder spoken = new StringBuilder("Here are a few great picks");
        if (activeRest != null) spoken.append(" from ").append(activeRest.getName());
        spoken.append(". ");

        int showCount = Math.min(3, candidates.size());
        for (int i = 0; i < showCount; i++) {
            MenuItem mi = candidates.get(i);
            if (i > 0) disp.append(", ");
            disp.append((i + 1)).append(". ").append(mi.getName())
                    .append(" (").append(mi.getRestaurantName()).append(" · ₹").append(mi.getPrice()).append(")");
            spoken.append("Number ").append(i + 1).append(": ").append(mi.getName());
            if (activeRest == null && mi.getRestaurantName() != null) {
                spoken.append(" from ").append(mi.getRestaurantName());
            }
            spoken.append(" for ").append(formatSpokenRupees(mi.getPrice())).append(". ");
        }
        disp.append(". Pick any number or name a dish!");
        spoken.append("Which one sounds good to you?");
        out.setReply(disp.toString());
        out.setSpokenReply(spoken.toString());
        return out;
    }

    private MatchResult handleCheapestQuery(String cleaned, Restaurant activeRest, List<Restaurant> approved,
                                            VoiceSessionState state, Integer pendingItemId, int pendingQty, int turn) throws SQLException {
        MatchResult out = new MatchResult();
        List<MenuItem> pool = new ArrayList<>();
        for (MenuItem m : state.getLastPresentedItems()) {
            if (m.isAvailable() && !state.getExcludedItemIds().contains(m.getItemId())) pool.add(m);
        }
        if (pool.isEmpty() && activeRest != null) {
            pool.addAll(menuDAO.getMenuItemsByRestaurant(activeRest.getRestaurantId(), true));
        }
        if (pool.isEmpty()) {
            pool.addAll(loadTopOpenBestsellers(12));
        }
        if (pool.isEmpty()) {
            out.setStatus(Status.NOT_FOUND);
            out.setReply("Tell me which restaurant or dish you're looking at, and I'll find the lowest-priced option!");
            return out;
        }

        pool.sort(Comparator.comparing(MenuItem::getPrice));
        MenuItem cheapest = pool.get(0);
        Restaurant cheapRest = findById(approved, cheapest.getRestaurantId());
        state.setLastPresentedItems(pool.size() > 5 ? pool.subList(0, 5) : pool);
        int q = state.getQuantityDraft() != null ? state.getQuantityDraft() : (pendingItemId != null ? pendingQty : 1);
        out.setStatus(Status.CONFIRM_ITEM);
        out.setClearPendingConfirm(true);
        out.setRestaurant(cheapRest);
        out.setMatchedItem(cheapest);
        out.setQuantity(q);
        state.rememberLastItem(cheapest, cheapRest, q);
        if (cheapRest != null) state.setActiveRestaurant(cheapRest);

        String restLabel = (cheapRest != null ? cheapRest.getName() : cheapest.getRestaurantName());
        out.setReply(cheapest.getName() + " from " + restLabel + " is the cheapest option at ₹" + cheapest.getPrice()
                + ". Shall I set " + q + " of those for your cart?");
        out.setSpokenReply(cheapest.getName() + " from " + restLabel + " is the best price at "
                + formatSpokenRupees(cheapest.getPrice()) + ". Would you like " + (q > 1 ? q + " of those" : "that one") + "?");
        return out;
    }

    private List<MenuItem> buildAlternativePool(String cleaned, Restaurant activeRest,
                                                VoiceSessionState state, List<Restaurant> approved) throws SQLException {
        String nounHint = stripRejectionWords(cleaned);
        List<MenuItem> out = new ArrayList<>();
        if (!state.getLastPresentedItems().isEmpty()) {
            for (MenuItem m : state.getLastPresentedItems()) {
                if (m.isAvailable() && !state.getExcludedItemIds().contains(m.getItemId())) {
                    if (nounHint.isEmpty() || selectMatchingItems(nounHint, Collections.singletonList(m)).exactUnambiguous != null) {
                        out.add(m);
                    }
                }
            }
            if (!out.isEmpty()) return out;
        }

        Restaurant r = activeRest;
        if (r == null && state.getLastConfirmedOrAddedItem() != null) {
            r = findById(approved, state.getLastConfirmedOrAddedItem().getRestaurantId());
        }
        if (r != null) {
            List<MenuItem> menu = menuDAO.getMenuItemsByRestaurant(r.getRestaurantId(), true);
            String query = !nounHint.isEmpty() ? nounHint
                    : (state.getLastDishQuery() != null ? state.getLastDishQuery() : "");
            List<MenuItem> unexcluded = new ArrayList<>();
            for (MenuItem m : menu) {
                if (!state.getExcludedItemIds().contains(m.getItemId())) unexcluded.add(m);
            }
            if (!query.isEmpty()) {
                MenuSelectionResult sel = selectMatchingItems(query, unexcluded);
                if (sel.exactUnambiguous != null) return Collections.singletonList(sel.exactUnambiguous);
                if (!sel.candidates.isEmpty()) return sel.candidates;
            }
            if (state.getLastConfirmedOrAddedItem() != null && state.getLastConfirmedOrAddedItem().getName() != null) {
                String lastLow = state.getLastConfirmedOrAddedItem().getName().toLowerCase(Locale.ROOT);
                for (String typeWord : Arrays.asList("biryani", "burger", "dosa", "pizza", "sundae", "waffle", "wrap", "noodle", "momo")) {
                    if (lastLow.contains(typeWord)) {
                        MenuSelectionResult typeSel = selectMatchingItems(typeWord, unexcluded);
                        if (typeSel.exactUnambiguous != null) return Collections.singletonList(typeSel.exactUnambiguous);
                        if (!typeSel.candidates.isEmpty()) return typeSel.candidates;
                    }
                }
            }
            return unexcluded;
        }
        return out;
    }

    /**
     * Pure deterministic dish matcher extracted cleanly so it is both fast and directly unit-testable.
     */
    public static MenuSelectionResult selectMatchingItems(String rawDishQuery, List<MenuItem> menuItems) {
        MenuSelectionResult res = new MenuSelectionResult();
        String normQuery = normalizeForMatch(rawDishQuery);
        List<String> queryTokens = tokenizeMeaningful(normQuery);
        if (queryTokens.isEmpty()) {
            return res;
        }

        Set<String> queryProteins = extractIntersection(queryTokens, EXCLUSIVE_PROTEINS);
        Set<String> queryModifiers = extractIntersection(queryTokens, VARIANT_MODIFIERS);

        List<ScoredItem> scored = new ArrayList<>();
        for (MenuItem item : menuItems) {
            if (item == null || item.getName() == null) continue;
            String normItem = normalizeForMatch(item.getName());
            List<String> itemTokens = tokenizeMeaningful(normItem);
            if (itemTokens.isEmpty()) continue;

            // Include description tokens strictly as supporting dietary context (e.g. Meghana Special Boneless Biryani mentions "chicken biryani")
            String normDesc = item.getDescription() != null ? normalizeForMatch(item.getDescription()) : "";
            List<String> descTokens = tokenizeMeaningful(normDesc);
            List<String> combinedTokens = new ArrayList<>(itemTokens.size() + descTokens.size());
            combinedTokens.addAll(itemTokens);
            combinedTokens.addAll(descTokens);

            // GUARD 1: Mutually exclusive protein/diet check (never match chicken to mutton/egg)
            Set<String> itemNameProteins = extractIntersection(itemTokens, EXCLUSIVE_PROTEINS);
            if (!queryProteins.isEmpty()) {
                boolean proteinOverlap = true;
                for (String qp : queryProteins) {
                    if (!containsCanonicalOrCompound(itemTokens, qp)) {
                        // Also allow description confirmation ONLY if not contradicted by another protein AND diet flag agrees
                        boolean inDescSafe = !"veg".equals(qp) && containsCanonicalToken(descTokens, qp) && itemNameProteins.isEmpty();
                        if (!inDescSafe) {
                            proteinOverlap = false;
                            break;
                        }
                    }
                }
                if (!proteinOverlap) continue;

                boolean conflictingExtraProtein = false;
                for (String ip : itemNameProteins) {
                    if (!queryProteins.contains(ip) && ("chicken".equals(ip) || "mutton".equals(ip) || "egg".equals(ip) || "fish".equals(ip) || "prawn".equals(ip) || "prawns".equals(ip))) {
                        conflictingExtraProtein = true;
                        break;
                    }
                }
                if (conflictingExtraProtein) continue;
            }

            // GUARD 2: Explicit distinguishing modifier preservation (boneless / special / family pack / etc.)
            boolean missingExplicitModifier = false;
            for (String qm : queryModifiers) {
                if (!containsFuzzyToken(itemTokens, qm)) {
                    missingExplicitModifier = true;
                    break;
                }
            }
            if (missingExplicitModifier) continue;

            // Match query tokens primarily against dish name tokens (with secondary support from description if needed)
            int matchedCount = 0;
            int exactTokenHits = 0;
            for (String qt : queryTokens) {
                if (containsCanonicalToken(itemTokens, qt)) {
                    matchedCount++;
                    exactTokenHits++;
                } else if (containsFuzzyToken(itemTokens, qt)) {
                    matchedCount++;
                } else if (containsCanonicalToken(combinedTokens, qt)) {
                    matchedCount++;
                }
            }

            if (matchedCount < queryTokens.size()) {
                if (!(queryTokens.size() == 1 && matchedCount == 1)) {
                    continue;
                }
            }

            int extraDistinguishers = 0;
            for (String it : itemTokens) {
                if ((EXCLUSIVE_PROTEINS.contains(it) || VARIANT_MODIFIERS.contains(it))
                        && !containsFuzzyToken(queryTokens, it)) {
                    extraDistinguishers++;
                }
            }

            boolean fullStringExact = normItem.equals(normQuery);
            int score = exactTokenHits * 100 + matchedCount * 40 - extraDistinguishers * 45 - Math.max(0, itemTokens.size() - queryTokens.size()) * 8;
            if (fullStringExact) score += 1000;
            scored.add(new ScoredItem(item, score, extraDistinguishers, fullStringExact));
        }

        if (scored.isEmpty()) {
            return res;
        }

        scored.sort((a, b) -> {
            if (a.fullExact != b.fullExact) return a.fullExact ? -1 : 1;
            if (a.score != b.score) return Integer.compare(b.score, a.score);
            return a.item.getName().compareToIgnoreCase(b.item.getName());
        });

        ScoredItem best = scored.get(0);
        if (scored.size() == 1 || best.fullExact) {
            res.exactUnambiguous = best.item;
            return res;
        }

        if (best.extraDistinguishers == 0 && scored.get(1).extraDistinguishers > 0) {
            res.exactUnambiguous = best.item;
            return res;
        }

        for (ScoredItem s : scored) {
            res.candidates.add(s.item);
        }
        return res;
    }

    public static final class MenuSelectionResult {
        public MenuItem exactUnambiguous;
        public final List<MenuItem> candidates = new ArrayList<>();
    }

    private static final class ScoredItem {
        final MenuItem item;
        final int score;
        final int extraDistinguishers;
        final boolean fullExact;

        ScoredItem(MenuItem item, int score, int extraDistinguishers, boolean fullExact) {
            this.item = item;
            this.score = score;
            this.extraDistinguishers = extraDistinguishers;
            this.fullExact = fullExact;
        }
    }

    private MatchResult searchAcrossApprovedRestaurants(String dishQuery, int quantity, List<Restaurant> approved,
                                                        VoiceSessionState state, int turn) throws SQLException {
        MatchResult out = new MatchResult();
        out.setQuantity(quantity);

        String normQuery = normalizeForMatch(dishQuery);
        List<String> queryTokens = tokenizeMeaningful(normQuery);
        if (queryTokens.isEmpty()) {
            List<Restaurant> topOpen = topOpenRestaurants(approved, 5);
            state.setLastRestaurantOptions(topOpen);
            out.setStatus(Status.ASK_RESTAURANT);
            out.setReply("Which restaurant would you like to order from?");
            out.setRestaurantOptions(topOpen);
            return out;
        }

        Map<Integer, List<MenuItem>> byRest = new LinkedHashMap<>();
        String sql = "SELECT m.*, COALESCE(m.cuisine_tag, c.name, 'Specials') AS category_name, r.name AS rest_name "
                + "FROM menu_items m "
                + "JOIN restaurants r ON m.restaurant_id = r.restaurant_id "
                + "LEFT JOIN menu_categories c ON m.category_id = c.category_id "
                + "WHERE r.is_approved = TRUE AND COALESCE(r.status,'APPROVED') = 'APPROVED' AND r.is_open = TRUE";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                MenuItem m = mapQuickMenuItem(rs);
                byRest.computeIfAbsent(m.getRestaurantId(), k -> new ArrayList<>()).add(m);
            }
        }

        Map<Integer, Restaurant> restById = new HashMap<>();
        for (Restaurant r : approved) restById.put(r.getRestaurantId(), r);

        List<MenuItem> exactGlobal = new ArrayList<>();
        List<MenuItem> allGlobal = new ArrayList<>();

        for (Map.Entry<Integer, List<MenuItem>> entry : byRest.entrySet()) {
            MenuSelectionResult sel = selectMatchingItems(dishQuery, entry.getValue());
            if (sel.exactUnambiguous != null && sel.exactUnambiguous.isAvailable()) {
                exactGlobal.add(sel.exactUnambiguous);
                allGlobal.add(sel.exactUnambiguous);
            } else {
                for (MenuItem cand : sel.candidates) {
                    if (cand.isAvailable()) allGlobal.add(cand);
                }
            }
        }

        if (exactGlobal.size() == 1 && allGlobal.size() == 1) {
            MenuItem win = exactGlobal.get(0);
            Restaurant r = restById.get(win.getRestaurantId());
            if (r != null) {
                return buildConfirmResult(win, r, quantity, out, state, turn);
            }
        }

        if (!allGlobal.isEmpty()) {
            List<MenuItem> top = allGlobal.size() > 6 ? allGlobal.subList(0, 6) : allGlobal;
            state.setLastPresentedItems(top);
            if (quantity > 1) state.setQuantityDraft(quantity);
            if (top.size() >= 3) {
                // Group restaurant choices naturally so conversation feels smart ("Which restaurant or variety would you prefer?")
                Set<String> distinctRests = new LinkedHashSet<>();
                for (MenuItem m : top) {
                    if (m.getRestaurantName() != null) distinctRests.add(m.getRestaurantName());
                }
                List<String> rList = new ArrayList<>(distinctRests);
                if (rList.size() >= 2) {
                    state.setAwaitingOptionReadout(true);
                    out.setStatus(Status.ASK_OPTION_READOUT);
                    out.setItemOptions(top);
                    StringBuilder restAsk = new StringBuilder("I have ").append(dishQuery).append(" at ");
                    int lim = Math.min(3, rList.size());
                    for (int i = 0; i < lim; i++) {
                        if (i > 0) restAsk.append(i == lim - 1 ? ", and " : ", ");
                        restAsk.append(rList.get(i));
                    }
                    restAsk.append(". Which restaurant would you prefer, or say yes to hear the dishes?");
                    out.setReply(restAsk.toString());
                    out.setSpokenReply(restAsk.toString());
                    return out;
                }
            }
            out.setStatus(Status.AMBIGUOUS_ITEMS);
            out.setItemOptions(top);
            out.setReply("I found matching dishes across kitchens: " + buildNumberedOptionsText(top, false));
            out.setSpokenReply("I found a few options. " + buildNumberedOptionsText(top, true));
            return out;
        }

        out.setStatus(Status.NOT_FOUND);
        out.setReply("I couldn't find \"" + dishQuery + "\" in our open restaurants. Try saying a dish and restaurant, like \"chicken biryani from Meghana\".");
        return out;
    }

    public Restaurant findBestRestaurant(String restQuery, List<Restaurant> approved) {
        String normQ = normalizeForMatch(restQuery);
        List<String> qTokens = tokenizeMeaningful(normQ);
        if (qTokens.isEmpty()) return null;

        Restaurant best = null;
        int bestScore = 0;
        for (Restaurant r : approved) {
            if (r.getName() == null) continue;
            String normR = normalizeForMatch(r.getName());
            if (normR.equals(normQ)) return r;

            List<String> rTokens = tokenizeMeaningful(normR);
            int hits = 0;
            int exactHits = 0;
            for (String qt : qTokens) {
                if (containsCanonicalToken(rTokens, qt)) {
                    hits++;
                    exactHits++;
                } else if (containsFuzzyToken(rTokens, qt) || phoneticMatch(qt, normR)) {
                    hits++;
                }
            }
            if (hits == qTokens.size() || (normR.contains(normQ) && normQ.length() >= 3)) {
                int sc = exactHits * 100 + hits * 40 + (r.isOpen() ? 15 : 0) - Math.abs(rTokens.size() - qTokens.size()) * 5;
                if (normR.contains(normQ)) sc += 80;
                if (sc > bestScore) {
                    bestScore = sc;
                    best = r;
                }
            }
        }
        return best;
    }

    private Restaurant findEmbeddedRestaurantPrefix(String itemPart, List<Restaurant> approved) {
        String norm = normalizeForMatch(itemPart);
        List<String> tokens = tokenizeMeaningful(norm);
        if (tokens.size() < 2) return null;
        for (int len = Math.min(3, tokens.size() - 1); len >= 1; len--) {
            String candidate = String.join(" ", tokens.subList(0, len));
            Restaurant r = findBestRestaurant(candidate, approved);
            if (r != null) return r;
        }
        return null;
    }

    public List<Restaurant> loadApprovedRestaurantsCached() throws SQLException {
        long now = System.currentTimeMillis();
        List<Restaurant> snap = cachedApprovedRestaurants;
        if (snap != null && now < cachedApprovedExpiresAt) {
            return snap;
        }
        List<Restaurant> fresh = restaurantDAO.getApprovedRestaurants();
        cachedApprovedRestaurants = fresh;
        cachedApprovedExpiresAt = now + REST_CACHE_TTL_MS;
        return fresh;
    }

    private List<MenuItem> loadTopOpenBestsellers(int limit) throws SQLException {
        List<MenuItem> out = new ArrayList<>();
        String sql = "SELECT m.*, COALESCE(m.cuisine_tag, c.name, 'Specials') AS category_name, r.name AS rest_name "
                + "FROM menu_items m JOIN restaurants r ON m.restaurant_id = r.restaurant_id "
                + "LEFT JOIN menu_categories c ON m.category_id = c.category_id "
                + "WHERE r.is_approved = TRUE AND COALESCE(r.status,'APPROVED') = 'APPROVED' AND r.is_open = TRUE AND m.is_available = TRUE "
                + "ORDER BY m.is_bestseller DESC, r.rating DESC LIMIT ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapQuickMenuItem(rs));
            }
        }
        return out;
    }

    public Restaurant findById(List<Restaurant> list, int id) {
        for (Restaurant r : list) {
            if (r.getRestaurantId() == id) return r;
        }
        return null;
    }

    public List<Restaurant> topOpenRestaurants(List<Restaurant> approved, int limit) {
        List<Restaurant> out = new ArrayList<>();
        for (Restaurant r : approved) {
            if (r.isOpen()) {
                out.add(r);
                if (out.size() >= limit) break;
            }
        }
        return out;
    }

    // --- Spoken & Conversational Helper Matchers ---

    public static String transliterateKannadaFoodTokens(String raw) {
        if (raw == null) return "";
        boolean hasKn = false;
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if (ch >= '\u0C80' && ch <= '\u0CFF') { hasKn = true; break; }
        }
        if (!hasKn) return raw;
        return raw
                .replace("\u200C", "")
                .replace("ಇನ್ನೊಂದು", " innondu ")
                .replace("ಒಂದು", " ondu ")
                .replace("ಎರಡು", " eradu ")
                .replace("ಮೂರು", " mooru ")
                .replace("ನಾಲ್ಕು", " naalku ")
                .replace("ಐದು", " aidu ")
                .replace("ಆರು", " aaru ")
                .replace("ಮಸಾಲೆ ದೋಸೆ", " masala dosa ")
                .replace("ಮಸಾಲ ದೋಸೆ", " masala dosa ")
                .replace("ರವಾ ದೋಸೆ", " rava dosa ")
                .replace("ದೋಸೆ", " dosa ")
                .replace("ಬಿರಿಯಾನಿ", " biryani ")
                .replace("ಚಿಕನ್", " chicken ")
                .replace("ಮಟನ್", " mutton ")
                .replace("ಪನೀರ್", " paneer ")
                .replace("ಇಡ್ಲಿ", " idli ")
                .replace("ವಡೆ", " vada ")
                .replace("ಪೂರಿ", " poori ")
                .replace("ಪಿಜ್ಜಾ", " pizza ")
                .replace("ಬರ್ಗರ್", " burger ")
                .replace("ಐಸ್ ಕ್ರೀಮ್", " ice cream ")
                .replace("ಖಾರವಾಗಿರುವ", " spicy ")
                .replace("ಖಾರ", " spicy ")
                .replace("ಸಿಹಿ", " sweet ")
                .replace("ಕಾರ್ಟ್‌ಗೆ", " cart ")
                .replace("ಕಾರ್ಟ್ಗೆ", " cart ")
                .replace("ಕಾರ್ಟ್", " cart ")
                .replace("ಮೆನು", " menu ")
                .replace("ಆರ್ಡರ್", " order ")
                .replace("ಹಾಕಿ", " add ")
                .replace("ಸೇರಿಸಿ", " add ")
                .replace("ತೆಗೆಯಿರಿ", " remove ");
    }

    private static String preNormalizeSpeech(String raw) {
        if (raw == null) return "";
        String s = transliterateKannadaFoodTokens(raw).toLowerCase(Locale.ROOT).trim()
                .replace("'s", " s")
                .replace("\u2019s", " s")
                .replace("n't", " not")
                .replace("i'm", "i am")
                .replace("i'd", "i would")
                .replace("what's", "what is")
                .replace("let's", "let us")
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        s = s.replace("bone less", "boneless")
             .replace("polar beer", "polar bear")
             .replace("polar bare", "polar bear")
             .replace("mc donald", "mcdonald")
             .replace("mac donald", "mcdonald")
             .replace("aloo tiki", "aloo tikki")
             .replace("family pac ", "family pack ")
             .replace("masala dosai", "masala dosa");
        return s;
    }

    public static String normalizeForMatch(String input) {
        if (input == null) return "";
        String lower = preNormalizeSpeech(input);
        String[] rawTokens = lower.split("\\s+");
        List<String> mapped = new ArrayList<>(rawTokens.length);
        for (String tok : rawTokens) {
            if (tok.isEmpty()) continue;
            if ("s".equals(tok)) continue; // from stripped apostrophe-s e.g. "Meghana's" -> "meghana s"
            String syn = SPEECH_TYPO_SYNONYMS.getOrDefault(tok, tok);
            mapped.add(syn);
        }
        return String.join(" ", mapped).trim();
    }

    public static int extractQuantity(String normalizedText) {
        return extractConversationalQuantity(normalizedText).quantity;
    }

    private static final class QuantityExtraction {
        final int quantity;
        final boolean explicit;
        QuantityExtraction(int quantity, boolean explicit) {
            this.quantity = quantity;
            this.explicit = explicit;
        }
    }

    private static QuantityExtraction extractConversationalQuantity(String text) {
        if (text == null || text.isEmpty()) return new QuantityExtraction(1, false);
        text = transliterateKannadaFoodTokens(text);
        // 1. Check explicit quantity cues first: "make it two", "make them 3", "qty 2"
        Matcher expM = EXPLICIT_QTY_MARKER_PATTERN.matcher(text);
        if (expM.find()) {
            int val = parseQtyToken(expM.group(1));
            if (val > 0) return new QuantityExtraction(val, true);
        }

        // 2. Scan all number tokens, ignoring "one" when clearly used as pronoun ("the boneless one", "second one", "which one", "another one")
        Matcher m = QTY_WORD_PATTERN.matcher(text);
        int foundQty = -1;
        while (m.find()) {
            String tok = m.group(1).toLowerCase(Locale.ROOT);
            if ("one".equals(tok)) {
                String prefix = text.substring(0, m.start()).trim();
                String suffix = text.substring(m.end()).trim();
                if (suffix.isEmpty() || suffix.startsWith("please") || suffix.startsWith("and")) {
                    // If preceded by article/adjective ("the boneless one", "this one", "that one", "first one", "other one", "not one") -> PRONOUN!
                    if (prefix.matches(".*\\b(the|this|that|another|other|which|first|second|third|fourth|fifth|last|boneless|special|mutton|veg|choco|chocolate|cheaper|cheapest)\\s*$")) {
                        continue;
                    }
                    // Exception: standalone "one" when answering "How many?" IS quantity 1
                }
            }
            int v = parseQtyToken(tok);
            if (v > 0) {
                foundQty = v;
                // Keep scanning in case earlier token was filler and later is explicit ("the boneless one, make it two")
            }
        }
        if (foundQty > 0) return new QuantityExtraction(foundQty, true);
        return new QuantityExtraction(1, false);
    }

    private static int parseQtyToken(String tok) {
        if (tok == null) return -1;
        String low = tok.toLowerCase(Locale.ROOT);
        Integer w = WORD_NUMBERS.get(low);
        if (w != null) return Math.max(1, Math.min(20, w));
        try {
            int v = Integer.parseInt(low);
            if (v >= 1 && v <= 20) return v;
        } catch (NumberFormatException ignored) {}
        return -1;
    }

    private static Integer extractOrdinalIndex(String cleaned, int poolSize) {
        if (poolSize <= 0) return null;
        Matcher m = ORDINAL_PATTERN.matcher(cleaned);
        if (m.find()) {
            String ord = m.group(1);
            String num = m.group(2);
            if (ord != null) {
                String low = ord.toLowerCase(Locale.ROOT);
                if ("last".equals(low)) return poolSize - 1;
                Integer idx = ORDINAL_WORDS.get(low);
                if (idx != null) return idx;
            }
            if (num != null) {
                int v = parseQtyToken(num);
                if (v >= 1) return v - 1;
            }
        }
        return null;
    }

    private static boolean isOrderDropIntent(String s) {
        return (s.contains("do not want") || s.contains("dont want") || s.contains("never mind")
                || s.contains("forget it") || s.contains("drop it") || s.contains("drop that")
                || s.contains("cancel that") || s.contains("cancel it") || s.equals("nothing")
                || s.equals("stop ordering"))
                && !s.contains("my order");
    }

    private static boolean isSwitchRestaurantIntent(String s) {
        return s.contains("change the restaurant") || s.contains("change restaurant")
                || s.contains("switch restaurant") || s.contains("different restaurant")
                || s.contains("another restaurant") || s.contains("other restaurant")
                || s.contains("change kitchen") || s.contains("switch kitchen");
    }

    private static boolean isAddOneMoreIntent(String s) {
        return s.contains("add one more") || s.equals("one more") || s.equals("one more please") || s.contains("another one of that");
    }

    private static boolean isRejectionAlternativeIntent(String s) {
        return s.contains("not that") || s.contains("not this") || s.contains("the other ")
                || s.equals("other one") || s.equals("another one") || s.equals("something else")
                || s.contains("different one") || s.contains("wrong item");
    }

    private static boolean isCheaperQueryIntent(String s) {
        return s.contains("cheaper") || s.contains("cheapest") || s.contains("less expensive")
                || s.contains("lowest price") || s.contains("most affordable") || s.contains("budget option");
    }

    private static boolean isPureQuantityModification(String s) {
        String stripped = s.replaceAll("\\b(actually|wait|please|yes|yeah|yep|sure|ok|okay|add|set|make|it|them|change|quantity|qty|to|of|those|these|give|me|just|only|for)\\b", " ")
                .replaceAll(QTY_WORD_PATTERN.pattern(), " ")
                .replaceAll("\\s+", " ").trim();
        return stripped.isEmpty();
    }

    private static boolean isSameOneIntent(String s) {
        return s.contains("same one") || s.equals("same") || s.equals("the same")
                || s.contains("same dish") || s.contains("same item")
                || s.equals("repeat") || s.contains("same again");
    }

    private static boolean isVegSwapIntent(String s) {
        return s.contains("the veg one") || s.equals("veg one") || s.contains("make it veg")
                || s.contains("vegetarian one") || s.contains("veg option")
                || (s.contains("no") && s.contains("veg") && s.length() <= 24);
    }

    private MatchResult handleVegSwap(Restaurant activeRest, List<Restaurant> approved,
                                      VoiceSessionState state, Integer pendingConfirmItemId, int qty, int turn) throws SQLException {
        if (pendingConfirmItemId != null && pendingConfirmItemId > 0) {
            state.excludeItemId(pendingConfirmItemId);
        }
        Restaurant scopeRest = activeRest;
        if (scopeRest == null && state.getLastConfirmedOrAddedItem() != null) {
            scopeRest = findById(approved, state.getLastConfirmedOrAddedItem().getRestaurantId());
        }
        List<MenuItem> vegMatches = new ArrayList<>();
        String baseType = "";
        if (state.getLastConfirmedOrAddedItem() != null && state.getLastConfirmedOrAddedItem().getName() != null) {
            String n = state.getLastConfirmedOrAddedItem().getName().toLowerCase(Locale.ROOT);
            for (String kw : Arrays.asList("biryani", "burger", "dosa", "pizza", "waffle", "wrap", "noodle", "momo")) {
                if (n.contains(kw)) { baseType = kw; break; }
            }
        }
        if (scopeRest != null) {
            for (MenuItem m : menuDAO.getMenuItemsByRestaurant(scopeRest.getRestaurantId(), true)) {
                if (!m.isVeg() || state.getExcludedItemIds().contains(m.getItemId())) continue;
                if (baseType.isEmpty() || m.getName().toLowerCase(Locale.ROOT).contains(baseType)) {
                    vegMatches.add(m);
                }
            }
            if (vegMatches.isEmpty() && !baseType.isEmpty()) {
                for (MenuItem m : menuDAO.getMenuItemsByRestaurant(scopeRest.getRestaurantId(), true)) {
                    if (m.isVeg() && !state.getExcludedItemIds().contains(m.getItemId())) vegMatches.add(m);
                }
            }
        } else if (!state.getLastPresentedItems().isEmpty()) {
            for (MenuItem m : state.getLastPresentedItems()) {
                if (m.isVeg() && m.isAvailable() && !state.getExcludedItemIds().contains(m.getItemId())) vegMatches.add(m);
            }
        }
        if (vegMatches.isEmpty()) return null;

        MatchResult out = new MatchResult();
        out.setClearPendingConfirm(true);
        if (vegMatches.size() == 1) {
            Restaurant r = findById(approved, vegMatches.get(0).getRestaurantId());
            return buildConfirmResult(vegMatches.get(0), r, Math.max(1, qty), out, state, turn);
        }
        List<MenuItem> top = vegMatches.size() > 4 ? vegMatches.subList(0, 4) : vegMatches;
        state.setLastPresentedItems(top);
        out.setStatus(Status.AMBIGUOUS_ITEMS);
        out.setRestaurant(scopeRest);
        out.setQuantity(Math.max(1, qty));
        out.setItemOptions(top);
        out.setReply("Got it — here are the vegetarian options" + (scopeRest != null ? " at " + scopeRest.getName() : "") + ": " + buildNumberedOptionsText(top, false));
        out.setSpokenReply("Sure, let's switch to vegetarian. " + buildNumberedOptionsText(top, true));
        return out;
    }

    /**
     * Loads approved restaurants and relevant available MySQL menu items so Gemini NLU stays 100% database-grounded.
     */
    public GroundingData loadGroundingData(String rawMessage, Restaurant activeRest, VoiceSessionState state) throws SQLException {
        List<Restaurant> approved = loadApprovedRestaurantsCached();
        List<MenuItem> candidates = new ArrayList<>();
        if (activeRest != null) {
            candidates.addAll(menuDAO.getMenuItemsByRestaurant(activeRest.getRestaurantId(), true));
        } else {
            String norm = normalizeForMatch(rawMessage);
            List<String> toks = tokenizeMeaningful(norm);
            String sql = "SELECT m.*, COALESCE(m.cuisine_tag, c.name, 'Specials') AS category_name, r.name AS rest_name "
                    + "FROM menu_items m JOIN restaurants r ON m.restaurant_id = r.restaurant_id "
                    + "LEFT JOIN menu_categories c ON m.category_id = c.category_id "
                    + "WHERE r.is_approved = TRUE AND COALESCE(r.status,'APPROVED') = 'APPROVED' "
                    + "AND r.is_open = TRUE AND m.is_available = TRUE "
                    + "ORDER BY m.is_bestseller DESC, r.rating DESC";
            List<MenuItem> matched = new ArrayList<>();
            List<MenuItem> fallbackBest = new ArrayList<>();
            try (Connection conn = DBConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    MenuItem m = mapQuickMenuItem(rs);
                    if (fallbackBest.size() < 12) fallbackBest.add(m);
                    if (!toks.isEmpty()) {
                        String combined = normalizeForMatch(m.getName() + " " + m.getRestaurantName());
                        for (String t : toks) {
                            if (t.length() >= 3 && (combined.contains(t) || phoneticMatch(t, combined))) {
                                matched.add(m);
                                break;
                            }
                        }
                    }
                    if (matched.size() >= 28) break;
                }
            }
            candidates.addAll(matched.isEmpty() ? fallbackBest : matched);
        }
        if (state != null && !state.getLastPresentedItems().isEmpty()) {
            Set<Integer> seen = new HashSet<>();
            for (MenuItem m : candidates) seen.add(m.getItemId());
            for (MenuItem m : state.getLastPresentedItems()) {
                if (seen.add(m.getItemId())) candidates.add(m);
            }
        }
        return new GroundingData(approved, candidates);
    }

    public static final class GroundingData {
        public final List<Restaurant> approvedRestaurants;
        public final List<MenuItem> menuItems;
        public GroundingData(List<Restaurant> approvedRestaurants, List<MenuItem> menuItems) {
            this.approvedRestaurants = approvedRestaurants;
            this.menuItems = menuItems;
        }
    }

    private static boolean isYesHearOptions(String s) {
        return s.equals("yes") || s.equals("yeah") || s.equals("yep") || s.equals("sure")
                || s.equals("ok") || s.equals("okay") || s.contains("hear")
                || s.contains("read") || s.contains("tell me") || s.equals("go ahead") || s.equals("please");
    }

    private static boolean isNegativeWord(String s) {
        return s.equals("no") || s.equals("nope") || s.equals("no thanks") || s.equals("not really");
    }

    private static boolean isSuggestionOrPreferenceTurn(String s, VoiceSessionState state, Restaurant activeRest, List<Restaurant> approved) {
        if (s.contains("suggest") || s.contains("recommend") || s.contains("hungry")
                || s.contains("starving") || s.contains("what should i eat") || s.contains("what is good")
                || s.contains("anything good") || s.contains("surprise me") || s.contains("best dish")) {
            return true;
        }
        if (state.isAwaitingPreference()) {
            return s.contains("spicy") || s.contains("hot") || s.contains("veg") || s.contains("vegetarian")
                    || s.contains("non veg") || s.contains("sweet") || s.contains("dessert")
                    || s.contains("mild") || extractMaxBudget(s) != null;
        }
        return false;
    }

    private static boolean isPureSmalltalk(String s) {
        return s.equals("hi") || s.equals("hello") || s.equals("hey") || s.equals("hey there")
                || s.equals("hi there") || s.equals("good morning") || s.equals("good afternoon")
                || s.equals("good evening") || s.equals("thanks") || s.equals("thank you")
                || s.equals("ok thanks") || s.equals("how are you");
    }

    private boolean isReferenceOrModifierNarrowing(String s, VoiceSessionState state, List<Restaurant> approved) {
        if (s.matches(".*\\bthe\\s+[a-z]+\\s+one\\b.*")) return true;
        if (s.contains("make it ") && extractConversationalQuantity(s).explicit) {
            // Only treat as narrowing when remaining non-qty words match inside lastPresentedItems
            String q = cleanDishQuery(stripCorrectionPrefixes(s), null);
            if (!q.isEmpty() && !selectMatchingItems(q, state.getLastPresentedItems()).candidates.isEmpty()) {
                return true;
            }
            if (!q.isEmpty() && selectMatchingItems(q, state.getLastPresentedItems()).exactUnambiguous != null) {
                return true;
            }
        }
        return false;
    }

    private boolean containsNewDishWords(String cleaned, List<Restaurant> approved, Restaurant activeRest) {
        String q = cleanDishQuery(stripCorrectionPrefixes(cleaned), activeRest);
        return !q.isEmpty();
    }

    private boolean isMostlyRestaurantName(String itemPart, Restaurant rest) {
        Set<String> iToks = new HashSet<>(tokenizeMeaningful(normalizeForMatch(itemPart)));
        Set<String> rToks = new HashSet<>(tokenizeMeaningful(normalizeForMatch(rest.getName())));
        if (iToks.isEmpty() || rToks.isEmpty()) return false;
        int matched = 0;
        for (String it : iToks) {
            if (containsFuzzyToken(new ArrayList<>(rToks), it)) matched++;
        }
        return matched == iToks.size();
    }

    private boolean isBareRestaurantFollowup(String cleaned, Restaurant rest) {
        if (rest == null) return false;
        List<String> toks = tokenizeMeaningful(normalizeForMatch(cleaned));
        return toks.size() <= 3 && isMostlyRestaurantName(cleaned, rest);
    }

    private static String stripCorrectionPrefixes(String s) {
        return s.replaceAll("\\b(actually|wait|sorry|no|instead|rather|make\\s+it|change\\s+(?:that|it)\\s+to|i\\s+meant|give\\s+me|how\\s+about)\\b", " ")
                .replaceAll("\\s+", " ").trim();
    }

    private static String stripRejectionWords(String s) {
        return s.replaceAll("\\b(no|not|that|this|one|other|the|i|meant|wrong|item|something|else|different|another)\\b", " ")
                .replaceAll("\\s+", " ").trim();
    }

    private static String stripGenericCategoryNouns(String s) {
        List<String> kept = new ArrayList<>();
        for (String t : normalizeForMatch(s).split("\\s+")) {
            if (!t.isEmpty() && !GENERIC_CATEGORY_NOUNS.contains(t) && !STOP_WORDS.contains(t)) {
                kept.add(t);
            }
        }
        return String.join(" ", kept).trim();
    }

    private static Integer extractMaxBudget(String s) {
        Matcher m = UNDER_PRICE_PATTERN.matcher(s);
        if (m.find()) {
            try { return Integer.parseInt(m.group(1)); } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    private static String buildNumberedOptionsText(List<MenuItem> items, boolean spoken) {
        StringBuilder sb = new StringBuilder();
        int max = Math.min(5, items.size());
        for (int i = 0; i < max; i++) {
            MenuItem mi = items.get(i);
            if (spoken) {
                sb.append("Number ").append(i + 1).append(": ").append(mi.getName())
                        .append(" for ").append(formatSpokenRupees(mi.getPrice())).append(". ");
            } else {
                if (i > 0) sb.append(", ");
                sb.append((i + 1)).append(". ").append(mi.getName()).append(" (₹").append(mi.getPrice()).append(")");
            }
        }
        sb.append(spoken ? "Which one would you like?" : " — Pick a number or dish name!");
        return sb.toString().trim();
    }

    private static String formatDisplayPrice(BigDecimal p) {
        if (p == null) return "₹0";
        return "₹" + p.stripTrailingZeros().toPlainString();
    }

    private static String formatSpokenRupees(BigDecimal p) {
        if (p == null) return "0 rupees";
        String plain = p.stripTrailingZeros().toPlainString();
        if (plain.contains(".")) return plain + " rupees";
        return plain + " rupees";
    }

    private String stripRestaurantWordsFromDish(String dishQuery, String restaurantName) {
        Set<String> rToks = new HashSet<>(tokenizeMeaningful(normalizeForMatch(restaurantName)));
        List<String> out = new ArrayList<>();
        for (String t : tokenizeMeaningful(dishQuery)) {
            if (!rToks.contains(t)) out.add(t);
        }
        return String.join(" ", out).trim();
    }

    private String cleanDishQuery(String itemPart, Restaurant matchedRestaurant) {
        String s = normalizeForMatch(itemPart);
        s = QTY_WORD_PATTERN.matcher(s).replaceAll(" ");
        List<String> kept = new ArrayList<>();
        for (String t : s.split("\\s+")) {
            if (t.isEmpty() || STOP_WORDS.contains(t)) continue;
            kept.add(t);
        }
        return String.join(" ", kept).trim();
    }

    private static String stripStopWords(String s) {
        List<String> out = new ArrayList<>();
        for (String t : normalizeForMatch(s).split("\\s+")) {
            if (!t.isEmpty() && !STOP_WORDS.contains(t)) out.add(t);
        }
        return String.join(" ", out);
    }

    private static List<String> tokenizeMeaningful(String norm) {
        if (norm == null || norm.isEmpty()) return Collections.emptyList();
        List<String> list = new ArrayList<>();
        for (String t : norm.split("\\s+")) {
            if (!t.isEmpty() && !STOP_WORDS.contains(t)) {
                list.add(t);
            }
        }
        return list;
    }

    private static Set<String> extractIntersection(List<String> tokens, Set<String> dict) {
        Set<String> found = new HashSet<>();
        for (String t : tokens) {
            if (dict.contains(t)) found.add(t);
        }
        return found;
    }

    private static boolean containsCanonicalToken(List<String> tokens, String target) {
        for (String t : tokens) {
            if (t.equals(target) || (t.endsWith("s") && t.substring(0, t.length() - 1).equals(target))) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsCanonicalOrCompound(List<String> tokens, String target) {
        if (containsCanonicalToken(tokens, target)) return true;
        if (target.length() >= 4) {
            for (String t : tokens) {
                if (t.contains(target) && !(EXCLUSIVE_PROTEINS.contains(target) && EXCLUSIVE_PROTEINS.contains(t) && !target.equals(t))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean containsFuzzyToken(List<String> tokens, String target) {
        if (containsCanonicalOrCompound(tokens, target)) return true;
        int maxDist = target.length() >= 6 ? 2 : (target.length() >= 4 ? 1 : 0);
        String skelT = consonantSkeleton(target);
        for (String t : tokens) {
            if (maxDist > 0 && levenshtein(target, t) <= maxDist) {
                if (EXCLUSIVE_PROTEINS.contains(target) && EXCLUSIVE_PROTEINS.contains(t) && !target.equals(t)) {
                    continue;
                }
                return true;
            }
            if (skelT.length() >= 3 && skelT.equals(consonantSkeleton(t))) {
                return true;
            }
        }
        return false;
    }

    private static boolean phoneticMatch(String queryToken, String normalizedTarget) {
        String qSkel = consonantSkeleton(queryToken);
        if (qSkel.length() < 3) return false;
        for (String t : normalizedTarget.split("\\s+")) {
            if (qSkel.equals(consonantSkeleton(t))) return true;
        }
        return false;
    }

    private static String consonantSkeleton(String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        char prev = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 'a' || c > 'z') continue;
            if (i > 0 && (c == 'a' || c == 'e' || c == 'i' || c == 'o' || c == 'u' || c == 'h')) continue;
            if (c != prev) {
                sb.append(c);
                prev = c;
            }
        }
        return sb.toString();
    }

    public static int levenshtein(String a, String b) {
        int[] dp = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) dp[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int prev = dp[0];
            dp[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int tmp = dp[j];
                dp[j] = (a.charAt(i - 1) == b.charAt(j - 1))
                        ? prev
                        : 1 + Math.min(prev, Math.min(dp[j], dp[j - 1]));
                prev = tmp;
            }
        }
        return dp[b.length()];
    }

    public List<MenuItem> queryRecommendations(Restaurant activeRest, boolean vegOnly, boolean nonVegOnly,
                                               boolean spicyOnly, boolean sweetOnly, boolean lightOnly,
                                               Integer maxPrice, String excludeKeyword, int limit) throws SQLException {
        List<MenuItem> candidates = new ArrayList<>();
        String exclLow = excludeKeyword != null ? excludeKeyword.trim().toLowerCase(Locale.ROOT) : "";
        String sql = "SELECT m.*, COALESCE(m.cuisine_tag, c.name, 'Specials') AS category_name, r.name AS rest_name "
                + "FROM menu_items m "
                + "JOIN restaurants r ON m.restaurant_id = r.restaurant_id "
                + "LEFT JOIN menu_categories c ON m.category_id = c.category_id "
                + "WHERE r.is_approved = TRUE AND COALESCE(r.status,'APPROVED') = 'APPROVED' "
                + "AND r.is_open = TRUE AND m.is_available = TRUE "
                + (activeRest != null ? "AND r.restaurant_id = ? " : "")
                + "ORDER BY " + (spicyOnly ? "CASE WHEN UPPER(m.spice_level)='HOT' THEN 0 ELSE 1 END, " : "")
                + (lightOnly ? "m.calories ASC, " : "")
                + "m.is_bestseller DESC, r.rating DESC, m.price ASC LIMIT 90";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (activeRest != null) ps.setInt(1, activeRest.getRestaurantId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    MenuItem m = mapQuickMenuItem(rs);
                    String lowName = m.getName() != null ? m.getName().toLowerCase(Locale.ROOT) : "";
                    if (!exclLow.isEmpty() && lowName.contains(exclLow)) continue;
                    if (vegOnly && !m.isVeg()) continue;
                    if (nonVegOnly && m.isVeg()) continue;
                    if (maxPrice != null && m.getPrice().compareTo(BigDecimal.valueOf(maxPrice)) > 0) continue;
                    if (spicyOnly) {
                        String spice = m.getSpiceLevel() != null ? m.getSpiceLevel().toUpperCase(Locale.ROOT) : "";
                        if (lowName.contains("shikanji") || lowName.contains("cooler") || lowName.contains("latte")
                                || lowName.contains("coffee") || lowName.contains("shake") || lowName.contains("lemonade")) {
                            continue;
                        }
                        if (!"HOT".equals(spice) && !lowName.contains("spicy") && !lowName.contains("chilli")
                                && !lowName.contains("peri") && !lowName.contains("andhra")) {
                            continue;
                        }
                    }
                    if (sweetOnly) {
                        String txt = (lowName + " " + (m.getCategoryName() != null ? m.getCategoryName() : "")).toLowerCase(Locale.ROOT);
                        if (!txt.contains("chocolate") && !txt.contains("sundae") && !txt.contains("waffle")
                                && !txt.contains("cake") && !txt.contains("pastry") && !txt.contains("sweet")
                                && !txt.contains("jamun") && !txt.contains("dessert")) {
                            continue;
                        }
                    }
                    if (lightOnly) {
                        String txt = lowName + " " + (m.getCategoryName() != null ? m.getCategoryName().toLowerCase(Locale.ROOT) : "");
                        if (txt.contains("biryani") || txt.contains("family pack") || txt.contains("jumbo")) continue;
                    }
                    candidates.add(m);
                    if (candidates.size() >= Math.max(1, limit)) break;
                }
            }
        }
        return candidates;
    }

    private MenuItem mapQuickMenuItem(ResultSet rs) throws SQLException {
        MenuItem m = new MenuItem();
        m.setItemId(rs.getInt("item_id"));
        m.setRestaurantId(rs.getInt("restaurant_id"));
        m.setRestaurantName(rs.getString("rest_name"));
        m.setCategoryName(rs.getString("category_name"));
        m.setName(rs.getString("name"));
        m.setDescription(rs.getString("description"));
        m.setPrice(rs.getBigDecimal("price"));
        m.setVeg(rs.getBoolean("is_veg"));
        m.setAvailable(rs.getBoolean("is_available"));
        m.setBestseller(rs.getBoolean("is_bestseller"));
        try { m.setSpiceLevel(rs.getString("spice_level")); } catch (SQLException ignored) {}
        try { m.setImageUrl(rs.getString("image_url")); } catch (SQLException ignored) {}
        return m;
    }
}
