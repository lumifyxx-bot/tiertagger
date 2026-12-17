package frosch.tiertagger;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Wertet die JSON-Antworten der Tierlisten aus. Gibt null zurück, wenn der Spieler dort nicht gelistet ist. */
public final class TierParser {
    private static final Pattern DIGITS = Pattern.compile("(\\d{1,2})$");

    private TierParser() {
    }

    public static int number(String tier) {
        Matcher m = DIGITS.matcher(tier);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    static int score(String tier, boolean retired) {
        int n = number(tier);
        if (n < 1 || n > 5) n = 6;
        String letters = tier.replaceAll("\\d+$", "").toUpperCase(Locale.ROOT);
        int p = letters.startsWith("H") ? 2 : letters.startsWith("M") ? 1 : 0;
        int s = (6 - n) * 10 + p;
        return retired ? s - 100 : s;
    }

    private static String str(JsonObject o, String key) {
        JsonElement v = o.get(key);
        if (v == null || v.isJsonNull() || !v.isJsonPrimitive()) return null;
        return v.getAsString();
    }

    private static int intOf(JsonObject o, String key, int fallback) {
        String s = str(o, key);
        if (s == null) return fallback;
        try {
            return (int) Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static void sort(List<TierEntry> entries) {
        entries.sort((a, b) -> {
            int c = Integer.compare(b.score(), a.score());
            return c != 0 ? c : a.modeKey().compareTo(b.modeKey());
        });
    }

    /** MCTiers und PvPTiers: GET /profile/<uuid>. */
    public static ListData parseStandard(String json) {
        JsonElement root = JsonParser.parseString(json);
        if (root == null || !root.isJsonObject()) return null;
        return fromProfile(root.getAsJsonObject());
    }

    /** SubTiers: POST /profile/bulk mit {"uuids":[...]}. */
    public static ListData parseSubtiers(String json, String plainUuid) {
        JsonElement root = JsonParser.parseString(json);
        if (root == null || !root.isJsonObject()) return null;
        JsonElement players = root.getAsJsonObject().get("players");
        if (players == null || !players.isJsonArray()) {
            throw new IllegalStateException("Unerwartete SubTiers-Antwort");
        }
        JsonArray array = players.getAsJsonArray();
        for (JsonElement e : array) {
            if (!e.isJsonObject()) continue;
            String uuid = str(e.getAsJsonObject(), "uuid");
            if (uuid != null && uuid.replace("-", "").equalsIgnoreCase(plainUuid)) {
                return fromProfile(e.getAsJsonObject());
            }
        }
        return null;
    }

    private static ListData fromProfile(JsonObject o) {
        JsonElement rankings = o.get("rankings");
        if (rankings == null || !rankings.isJsonObject()) return null;

        List<TierEntry> entries = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : rankings.getAsJsonObject().entrySet()) {
            if (!e.getValue().isJsonObject()) continue;
            JsonObject m = e.getValue().getAsJsonObject();
            String tier = str(m, "tier");
            String pos = str(m, "pos");
            if (tier == null || pos == null) continue;

            boolean retired = "true".equalsIgnoreCase(str(m, "retired"));
            String label = ("0".equals(pos) ? "HT" : "LT") + tier;

            String extra = null;
            String peakTier = str(m, "peak_tier");
            if (peakTier != null) {
                String peakPos = str(m, "peak_pos");
                String peak = ("0".equals(peakPos != null ? peakPos : pos) ? "HT" : "LT") + peakTier;
                if (!peak.equals(label)) extra = "Peak " + peak;
            }
            entries.add(new TierEntry(e.getKey(), label, retired, extra, score(label, retired)));
        }
        sort(entries);

        StringBuilder summary = new StringBuilder();
        String region = str(o, "region");
        if (region != null) summary.append(region);
        int points = intOf(o, "points", -1);
        if (points >= 0) {
            if (summary.length() > 0) summary.append(" · ");
            summary.append(points).append(" Punkte");
        }
        int overall = intOf(o, "overall", -1);
        if (overall > 0) {
            if (summary.length() > 0) summary.append(" · ");
            summary.append("Platz #").append(overall);
        }
        return new ListData(summary.toString(), entries);
    }

    /** PvPHQ: GET /api/ranked/<uuid mit Bindestrichen>. */
    public static ListData parseHq(String json) {
        JsonElement parsed = JsonParser.parseString(json);
        if (parsed == null || !parsed.isJsonObject()) return null;
        JsonObject root = parsed.getAsJsonObject();
        JsonElement dataEl = root.get("data");
        if (dataEl == null || !dataEl.isJsonObject()) return null;

        List<TierEntry> entries = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : dataEl.getAsJsonObject().entrySet()) {
            if (!e.getValue().isJsonObject()) continue;
            JsonObject m = e.getValue().getAsJsonObject();
            String tier = str(m, "grantedTier");
            if (tier == null) continue;
            int rating = intOf(m, "rating", -1);
            String extra = rating >= 0 ? rating + " Elo" : null;
            entries.add(new TierEntry(e.getKey(), tier, false, extra, score(tier, false)));
        }
        sort(entries);

        StringBuilder summary = new StringBuilder();
        String rank = str(root, "rank");
        if (rank != null) summary.append(rank);
        int pos = intOf(root, "globalPosition", -1);
        if (pos >= 0) {
            if (summary.length() > 0) summary.append(" · ");
            summary.append("Platz #").append(pos + 1);
        }
        return new ListData(summary.toString(), entries);
    }
}
