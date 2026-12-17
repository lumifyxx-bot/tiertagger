package frosch.tiertagger;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/** Holt die Tiers live von den vier Webseiten. Alles läuft in Hintergrund-Threads. */
public final class TierService {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private static final String USER_AGENT = "FroschsTiertagger/1.0";
    private static final long CACHE_MS = 120_000L;
    private static final Pattern NAME = Pattern.compile("^[A-Za-z0-9_]{1,16}$");
    private static final Map<String, PlayerTiers> CACHE = new ConcurrentHashMap<>();
    private static final ExecutorService EXEC = Executors.newFixedThreadPool(6, r -> {
        Thread t = new Thread(r, "froschs-tiertagger");
        t.setDaemon(true);
        return t;
    });

    private TierService() {
    }

    private record Http(int status, String body) {
    }

    private interface Fetch {
        Http run() throws Exception;
    }

    private interface Parse {
        ListData apply(String body) throws Exception;
    }

    public static boolean validName(String name) {
        return NAME.matcher(name).matches();
    }

    /**
     * Startet (oder nutzt aus dem Cache) die Abfrage für einen Spieler. Kommt sofort zurück;
     * die Daten füllen sich nach und nach.
     *
     * @param known UUID, falls schon bekannt (Spieler in der Nähe), sonst null
     */
    public static PlayerTiers lookup(String name, UUID known, boolean force) {
        String key = name.toLowerCase(Locale.ROOT);
        PlayerTiers old = CACHE.get(key);
        if (!force && old != null && !old.hasProblem()
                && System.currentTimeMillis() - old.created < CACHE_MS) {
            return old;
        }

        PlayerTiers fresh = new PlayerTiers(name);
        CACHE.put(key, fresh);
        if (known == null && !validName(name)) {
            fresh.fatal = "Ungültiger Spielername";
            return fresh;
        }
        EXEC.execute(() -> start(fresh, known));
        return fresh;
    }

    private static void start(PlayerTiers p, UUID known) {
        UUID found = known;
        if (found == null) {
            try {
                found = resolveUuid(p);
            } catch (Exception e) {
                p.fatal = "Mojang/UUID-Dienst nicht erreichbar";
                return;
            }
            if (found == null) {
                p.fatal = "Spieler nicht gefunden";
                return;
            }
        }
        final UUID uuid = found;
        final String plain = uuid.toString().replace("-", "");
        p.uuid = uuid;

        run(p, TierList.MCTIERS, () -> get("https://mctiers.net/api/v2/profile/" + plain), TierParser::parseStandard);
        run(p, TierList.PVPTIERS, () -> get("https://pvptiers.com/api/profile/" + plain), TierParser::parseStandard);
        run(p, TierList.SUBTIERS,
                () -> post("https://subtiers.net/api/v2/profile/bulk", "{\"uuids\":[\"" + plain + "\"]}"),
                body -> TierParser.parseSubtiers(body, plain));
        run(p, TierList.PVPHQ, () -> get("https://pvphq.com/api/ranked/" + uuid), TierParser::parseHq);
    }

    private static void run(PlayerTiers p, TierList list, Fetch fetch, Parse parse) {
        EXEC.execute(() -> {
            ListState state = p.state(list);
            try {
                Http r = fetch.run();
                if (r.status() == 404) {
                    state.notFound();
                } else if (r.status() == 429) {
                    state.fail("Zu viele Anfragen (429)");
                } else if (r.status() < 200 || r.status() >= 300) {
                    state.fail("Fehler " + r.status());
                } else {
                    ListData data = parse.apply(r.body());
                    if (data == null) state.notFound();
                    else state.ready(data);
                }
            } catch (HttpTimeoutException e) {
                state.fail("Zeitüberschreitung");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                state.fail("Abgebrochen");
            } catch (Exception e) {
                state.fail("Fehler: " + e.getClass().getSimpleName());
            }
        });
    }

    private static UUID resolveUuid(PlayerTiers p) throws Exception {
        Exception last = null;
        try {
            Http r = get("https://api.mojang.com/users/profiles/minecraft/" + p.name);
            if (r.status() == 200) {
                JsonObject o = JsonParser.parseString(r.body()).getAsJsonObject();
                JsonElement n = o.get("name");
                if (n != null && n.isJsonPrimitive()) p.name = n.getAsString();
                return parseUuid(o.get("id").getAsString());
            }
            if (r.status() == 404 || r.status() == 204) return null;
        } catch (Exception e) {
            last = e;
        }

        Http r = get("https://playerdb.co/api/player/minecraft/" + p.name);
        if (r.status() == 200) {
            JsonObject player = JsonParser.parseString(r.body()).getAsJsonObject()
                    .getAsJsonObject("data").getAsJsonObject("player");
            JsonElement n = player.get("username");
            if (n != null && n.isJsonPrimitive()) p.name = n.getAsString();
            JsonElement id = player.has("raw_id") ? player.get("raw_id") : player.get("id");
            return parseUuid(id.getAsString());
        }
        if (r.status() == 404 || r.status() == 400) return null;
        throw last != null ? last : new IOException("Status " + r.status());
    }

    static UUID parseUuid(String text) {
        String s = text.replace("-", "");
        return new UUID(Long.parseUnsignedLong(s.substring(0, 16), 16),
                Long.parseUnsignedLong(s.substring(16), 16));
    }

    private static Http get(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(6))
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        return new Http(response.statusCode(), response.body());
    }

    private static Http post(String url, String json) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(6))
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        return new Http(response.statusCode(), response.body());
    }
}
