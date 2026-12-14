package com.fooddelivery.service;

import com.fooddelivery.model.MenuItem;
import com.fooddelivery.model.Restaurant;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Per-HTTP-session conversational dialogue memory for CraveKart's real-time voice agent.
 * Tracks active restaurant context, presented option lists, exclusions, multi-turn slot filling,
 * and turn count so follow-up sentences, corrections, and references resolve naturally.
 */
public class VoiceSessionState implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer activeRestaurantId;
    private String activeRestaurantName;
    private String lastDishQuery;
    private Integer quantityDraft;
    private MenuItem selectedItemAwaitingQuantity;
    private Restaurant selectedRestaurantAwaitingQuantity;
    private MenuItem lastConfirmedOrAddedItem;
    private Restaurant lastConfirmedOrAddedRestaurant;
    private int lastAddedQuantity = 1;

    private boolean awaitingPreference;
    private boolean awaitingOptionReadout;
    private String lastClarifiedTopic;
    private String preferredLanguage = "AUTO"; // AUTO | EN | KANGLISH | KANNADA
    private String currentTopic = "GENERAL";
    private String pendingSpecialInstructions;
    private boolean awaitingFinalOrderConfirm;
    private Integer pendingCheckoutAddressId;
    private String pendingCheckoutPaymentMethod = "COD";
    private String pendingCheckoutGrandTotal;

    private final List<MenuItem> lastPresentedItems = new ArrayList<>();
    private final List<Restaurant> lastRestaurantOptions = new ArrayList<>();
    private final Set<Integer> excludedItemIds = new LinkedHashSet<>();
    private final List<String> recentTurns = new ArrayList<>();
    private int turnCounter = 0;

    public List<String> getRecentTurns() {
        return recentTurns;
    }

    public void appendConversationTurn(String speaker, String text) {
        if (text == null || text.isBlank()) return;
        String clean = text.replaceAll("\\s+", " ").trim();
        if (clean.length() > 320) clean = clean.substring(0, 320) + "...";
        recentTurns.add(speaker + ": " + clean);
        while (recentTurns.size() > 10) {
            recentTurns.remove(0);
        }
    }

    public String getPreferredLanguage() { return preferredLanguage; }
    public void setPreferredLanguage(String preferredLanguage) {
        if (preferredLanguage != null && !preferredLanguage.isBlank()) {
            this.preferredLanguage = preferredLanguage.trim().toUpperCase();
        }
    }
    public String getCurrentTopic() { return currentTopic; }
    public void setCurrentTopic(String currentTopic) {
        if (currentTopic != null && !currentTopic.isBlank()) {
            this.currentTopic = currentTopic.trim();
        }
    }
    public String getPendingSpecialInstructions() { return pendingSpecialInstructions; }
    public void setPendingSpecialInstructions(String s) { this.pendingSpecialInstructions = s; }

    public boolean isAwaitingFinalOrderConfirm() { return awaitingFinalOrderConfirm; }
    public Integer getPendingCheckoutAddressId() { return pendingCheckoutAddressId; }
    public String getPendingCheckoutPaymentMethod() { return pendingCheckoutPaymentMethod; }
    public String getPendingCheckoutGrandTotal() { return pendingCheckoutGrandTotal; }
    public void setPendingCheckout(int addressId, String paymentMethod, String grandTotal) {
        this.awaitingFinalOrderConfirm = true;
        this.pendingCheckoutAddressId = addressId;
        this.pendingCheckoutPaymentMethod = (paymentMethod != null && !paymentMethod.isBlank()) ? paymentMethod : "COD";
        this.pendingCheckoutGrandTotal = grandTotal;
    }
    public void clearPendingCheckout() {
        this.awaitingFinalOrderConfirm = false;
        this.pendingCheckoutAddressId = null;
        this.pendingCheckoutGrandTotal = null;
    }

    public int nextTurn() {
        return ++turnCounter;
    }

    public int getTurnCounter() {
        return turnCounter;
    }

    public Integer getActiveRestaurantId() {
        return activeRestaurantId;
    }

    public void setActiveRestaurant(Restaurant r) {
        if (r != null) {
            this.activeRestaurantId = r.getRestaurantId();
            this.activeRestaurantName = r.getName();
        }
    }

    public void clearActiveRestaurant() {
        this.activeRestaurantId = null;
        this.activeRestaurantName = null;
    }

    public String getActiveRestaurantName() {
        return activeRestaurantName;
    }

    public String getLastDishQuery() {
        return lastDishQuery;
    }

    public void setLastDishQuery(String lastDishQuery) {
        this.lastDishQuery = lastDishQuery;
    }

    public Integer getQuantityDraft() {
        return quantityDraft;
    }

    public void setQuantityDraft(Integer quantityDraft) {
        this.quantityDraft = quantityDraft;
    }

    public MenuItem getSelectedItemAwaitingQuantity() {
        return selectedItemAwaitingQuantity;
    }

    public Restaurant getSelectedRestaurantAwaitingQuantity() {
        return selectedRestaurantAwaitingQuantity;
    }

    public void setAwaitingQuantity(MenuItem item, Restaurant rest) {
        this.selectedItemAwaitingQuantity = item;
        this.selectedRestaurantAwaitingQuantity = rest;
    }

    public void clearAwaitingQuantity() {
        this.selectedItemAwaitingQuantity = null;
        this.selectedRestaurantAwaitingQuantity = null;
    }

    public MenuItem getLastConfirmedOrAddedItem() {
        return lastConfirmedOrAddedItem;
    }

    public Restaurant getLastConfirmedOrAddedRestaurant() {
        return lastConfirmedOrAddedRestaurant;
    }

    public int getLastAddedQuantity() {
        return lastAddedQuantity;
    }

    public void rememberLastItem(MenuItem item, Restaurant rest, int qty) {
        this.lastConfirmedOrAddedItem = item;
        this.lastConfirmedOrAddedRestaurant = rest;
        this.lastAddedQuantity = Math.max(1, qty);
    }

    public boolean isAwaitingPreference() {
        return awaitingPreference;
    }

    public void setAwaitingPreference(boolean awaitingPreference) {
        this.awaitingPreference = awaitingPreference;
    }

    public boolean isAwaitingOptionReadout() {
        return awaitingOptionReadout;
    }

    public void setAwaitingOptionReadout(boolean awaitingOptionReadout) {
        this.awaitingOptionReadout = awaitingOptionReadout;
    }

    public String getLastClarifiedTopic() {
        return lastClarifiedTopic;
    }

    public void setLastClarifiedTopic(String lastClarifiedTopic) {
        this.lastClarifiedTopic = lastClarifiedTopic;
    }

    public List<MenuItem> getLastPresentedItems() {
        return lastPresentedItems;
    }

    public void setLastPresentedItems(List<MenuItem> items) {
        this.lastPresentedItems.clear();
        if (items != null) {
            this.lastPresentedItems.addAll(items);
        }
    }

    public List<Restaurant> getLastRestaurantOptions() {
        return lastRestaurantOptions;
    }

    public void setLastRestaurantOptions(List<Restaurant> rests) {
        this.lastRestaurantOptions.clear();
        if (rests != null) {
            this.lastRestaurantOptions.addAll(rests);
        }
    }

    public Set<Integer> getExcludedItemIds() {
        return excludedItemIds;
    }

    public void excludeItemId(int itemId) {
        if (itemId > 0) {
            excludedItemIds.add(itemId);
        }
    }

    public void resetOrderDraft() {
        this.lastDishQuery = null;
        this.quantityDraft = null;
        this.selectedItemAwaitingQuantity = null;
        this.selectedRestaurantAwaitingQuantity = null;
        this.awaitingOptionReadout = false;
        this.awaitingPreference = false;
        this.lastClarifiedTopic = null;
        this.lastPresentedItems.clear();
        this.excludedItemIds.clear();
        clearPendingCheckout();
    }
}
