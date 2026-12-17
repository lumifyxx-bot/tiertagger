package frosch.tiertagger;

/** Ein Modus (z. B. Sword) mit dem Tier des Spielers darin. */
public record TierEntry(String modeKey, String tier, boolean retired, String extra, int score) {

    public String shown() {
        return (retired ? "R" : "") + tier;
    }

    public int color() {
        if (retired) return 0xFF8A8A8A;
        return switch (TierParser.number(tier)) {
            case 1 -> 0xFFFFC53D;
            case 2 -> 0xFFFF7A59;
            case 3 -> 0xFFC084FC;
            case 4 -> 0xFF60A5FA;
            case 5 -> 0xFF86EFAC;
            default -> 0xFFFFFFFF;
        };
    }
}
