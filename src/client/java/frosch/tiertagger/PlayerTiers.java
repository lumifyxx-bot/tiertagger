package frosch.tiertagger;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

public final class PlayerTiers {
    public volatile String name;
    public volatile UUID uuid;
    /** Gesetzt, wenn gar nichts geladen werden konnte (z. B. Spieler existiert nicht). */
    public volatile String fatal;
    public final long created = System.currentTimeMillis();

    private final Map<TierList, ListState> lists = new EnumMap<>(TierList.class);

    public PlayerTiers(String name) {
        this.name = name;
        for (TierList list : TierList.values()) {
            lists.put(list, new ListState());
        }
    }

    public ListState state(TierList list) {
        return lists.get(list);
    }

    boolean hasProblem() {
        if (fatal != null) return true;
        for (ListState state : lists.values()) {
            if (state.status() == ListState.Status.ERROR) return true;
        }
        return false;
    }
}
