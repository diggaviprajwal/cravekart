package com.fooddelivery.service;

import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Enforces deterministic server-side order lifecycle transitions:
 * PLACED -> CONFIRMED -> PREPARING -> READY -> PICKED_UP -> OUT_FOR_DELIVERY -> NEARBY -> DELIVERED
 * plus terminal/exception states CANCELLED and FAILED.
 */
public final class OrderStateMachine {

    public enum State {
        PLACED, CONFIRMED, PREPARING, READY, PICKED_UP, OUT_FOR_DELIVERY, NEARBY, DELIVERED, CANCELLED, FAILED
    }

    private static final Map<State, Set<State>> TRANSITIONS = new LinkedHashMap<>();

    static {
        TRANSITIONS.put(State.PLACED, EnumSet.of(State.CONFIRMED, State.PREPARING, State.CANCELLED, State.FAILED));
        TRANSITIONS.put(State.CONFIRMED, EnumSet.of(State.PREPARING, State.READY, State.PICKED_UP, State.CANCELLED, State.FAILED));
        TRANSITIONS.put(State.PREPARING, EnumSet.of(State.READY, State.PICKED_UP, State.OUT_FOR_DELIVERY, State.CANCELLED, State.FAILED));
        TRANSITIONS.put(State.READY, EnumSet.of(State.PICKED_UP, State.OUT_FOR_DELIVERY, State.CANCELLED, State.FAILED));
        TRANSITIONS.put(State.PICKED_UP, EnumSet.of(State.OUT_FOR_DELIVERY, State.NEARBY, State.DELIVERED, State.FAILED));
        TRANSITIONS.put(State.OUT_FOR_DELIVERY, EnumSet.of(State.NEARBY, State.DELIVERED, State.FAILED));
        TRANSITIONS.put(State.NEARBY, EnumSet.of(State.DELIVERED, State.FAILED));
        TRANSITIONS.put(State.DELIVERED, EnumSet.noneOf(State.class));
        TRANSITIONS.put(State.CANCELLED, EnumSet.noneOf(State.class));
        TRANSITIONS.put(State.FAILED, EnumSet.of(State.CONFIRMED, State.CANCELLED));
    }

    private OrderStateMachine() {
    }

    public static boolean isValidState(String raw) {
        if (raw == null) return false;
        try {
            State.valueOf(raw.trim().toUpperCase());
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public static boolean canTransition(String fromRaw, String toRaw) {
        if (!isValidState(toRaw)) return false;
        if (fromRaw == null) return true;
        try {
            State from = State.valueOf(fromRaw.trim().toUpperCase());
            State to = State.valueOf(toRaw.trim().toUpperCase());
            if (from == to) return true;
            return TRANSITIONS.getOrDefault(from, Collections.emptySet()).contains(to);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public static int getProgressPercent(String status) {
        if (status == null) return 10;
        switch (status.trim().toUpperCase()) {
            case "PLACED": return 10;
            case "CONFIRMED": return 22;
            case "PREPARING": return 40;
            case "READY": return 56;
            case "PICKED_UP": return 68;
            case "OUT_FOR_DELIVERY": return 82;
            case "NEARBY": return 94;
            case "DELIVERED": return 100;
            default: return 0;
        }
    }

    public static String describeStatus(String status) {
        if (status == null) return "Updating...";
        switch (status.trim().toUpperCase()) {
            case "PLACED": return "Order received — confirming with restaurant";
            case "CONFIRMED": return "Restaurant accepted your order";
            case "PREPARING": return "Chef is freshly cooking your meal";
            case "READY": return "Order packed & ready for pickup";
            case "PICKED_UP": return "Rider picked up your order from kitchen";
            case "OUT_FOR_DELIVERY": return "Delivery partner is en route";
            case "NEARBY": return "Rider is < 300m away — keep your OTP handy!";
            case "DELIVERED": return "Delivered safely! Enjoy your meal 🎉";
            case "CANCELLED": return "Order cancelled";
            case "FAILED": return "Delivery / payment failed";
            default: return status.replace('_', ' ');
        }
    }
}
