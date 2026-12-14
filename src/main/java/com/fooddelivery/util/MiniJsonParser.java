package com.fooddelivery.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight zero-dependency recursive-descent JSON parser for Gemini API envelopes,
 * SSE stream deltas, Unicode Kannada/English text, and functionCall tool arguments.
 */
public final class MiniJsonParser {

    private final String src;
    private int pos;

    private MiniJsonParser(String src) {
        this.src = src != null ? src : "";
        this.pos = 0;
    }

    public static Object parse(String json) {
        if (json == null || json.isBlank()) return null;
        MiniJsonParser p = new MiniJsonParser(json);
        p.skipWs();
        if (p.pos >= p.src.length()) return null;
        return p.readValue();
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseObject(String json) {
        Object o = parse(json);
        return (o instanceof Map) ? (Map<String, Object>) o : new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> asMap(Object o) {
        return (o instanceof Map) ? (Map<String, Object>) o : null;
    }

    @SuppressWarnings("unchecked")
    public static List<Object> asList(Object o) {
        return (o instanceof List) ? (List<Object>) o : null;
    }

    public static String asString(Object o, String def) {
        if (o == null) return def;
        return String.valueOf(o);
    }

    public static Integer asInt(Object o) {
        if (o instanceof Number) return ((Number) o).intValue();
        if (o instanceof String) {
            try { return Integer.parseInt(((String) o).trim()); } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    public static Boolean asBool(Object o) {
        if (o instanceof Boolean) return (Boolean) o;
        if (o instanceof String) return Boolean.parseBoolean(((String) o).trim());
        return null;
    }

    private Object readValue() {
        skipWs();
        if (pos >= src.length()) return null;
        char c = src.charAt(pos);
        if (c == '{') return readObject();
        if (c == '[') return readArray();
        if (c == '"') return readString();
        if (c == 't' && src.startsWith("true", pos)) { pos += 4; return Boolean.TRUE; }
        if (c == 'f' && src.startsWith("false", pos)) { pos += 5; return Boolean.FALSE; }
        if (c == 'n' && src.startsWith("null", pos)) { pos += 4; return null; }
        return readNumber();
    }

    private Map<String, Object> readObject() {
        Map<String, Object> map = new LinkedHashMap<>();
        pos++; // '{'
        skipWs();
        while (pos < src.length()) {
            if (src.charAt(pos) == '}') { pos++; return map; }
            if (src.charAt(pos) == ',') { pos++; skipWs(); continue; }
            int iterStart = pos;
            String key = (src.charAt(pos) == '"') ? readString() : readUnquoted();
            skipWs();
            if (pos < src.length() && src.charAt(pos) == ':') pos++;
            Object val = readValue();
            if (!key.isEmpty()) map.put(key, val);
            skipWs();
            if (pos < src.length() && src.charAt(pos) == ',') pos++;
            if (pos == iterStart) pos++;
            skipWs();
        }
        return map;
    }

    private List<Object> readArray() {
        List<Object> list = new ArrayList<>();
        pos++; // '['
        skipWs();
        while (pos < src.length()) {
            if (src.charAt(pos) == ']') { pos++; return list; }
            if (src.charAt(pos) == ',') { pos++; skipWs(); continue; }
            int iterStart = pos;
            Object val = readValue();
            if (pos > iterStart) {
                list.add(val);
            } else {
                pos++;
            }
            skipWs();
            if (pos < src.length() && src.charAt(pos) == ',') pos++;
            skipWs();
        }
        return list;
    }

    private String readString() {
        pos++; // '"'
        StringBuilder sb = new StringBuilder();
        while (pos < src.length()) {
            char c = src.charAt(pos++);
            if (c == '"') return sb.toString();
            if (c == '\\' && pos < src.length()) {
                char esc = src.charAt(pos++);
                switch (esc) {
                    case '"': sb.append('"'); break;
                    case '\\': sb.append('\\'); break;
                    case '/': sb.append('/'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case 'u':
                        if (pos + 4 <= src.length()) {
                            String hex = src.substring(pos, pos + 4);
                            try {
                                sb.append((char) Integer.parseInt(hex, 16));
                                pos += 4;
                            } catch (NumberFormatException e) {
                                sb.append("\\u");
                            }
                        }
                        break;
                    default: sb.append(esc);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private String readUnquoted() {
        int start = pos;
        while (pos < src.length() && !Character.isWhitespace(src.charAt(pos)) && src.charAt(pos) != ':' && src.charAt(pos) != '}') {
            pos++;
        }
        return src.substring(start, pos);
    }

    private Number readNumber() {
        int start = pos;
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if ((c >= '0' && c <= '9') || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') {
                pos++;
            } else {
                break;
            }
        }
        String raw = src.substring(start, pos);
        if (raw.isEmpty()) return 0;
        try {
            if (raw.contains(".") || raw.contains("e") || raw.contains("E")) {
                return Double.parseDouble(raw);
            }
            long v = Long.parseLong(raw);
            return (v >= Integer.MIN_VALUE && v <= Integer.MAX_VALUE) ? (int) v : v;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void skipWs() {
        while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) {
            pos++;
        }
    }
}
