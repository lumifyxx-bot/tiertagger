package frosch.tiertagger;

public enum TierList {
    MCTIERS("MCTiers", 0xFF4FC3F7),
    PVPTIERS("PvPTiers", 0xFFFF8A65),
    SUBTIERS("SubTiers", 0xFFBA68C8),
    PVPHQ("PvPHQ", 0xFFFFD54F);

    public final String title;
    public final int color;

    TierList(String title, int color) {
        this.title = title;
        this.color = color;
    }
}
