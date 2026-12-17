package frosch.tiertagger;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Anzeigename und Item-Symbol pro Spielmodus. Unbekannte Modi bekommen ein Papier-Symbol. */
public final class ModeInfo {
    private static final Map<String, ItemStack> ICONS = new HashMap<>();

    private ModeInfo() {
    }

    public static String normalize(String key) {
        return key.toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
    }

    public static String displayName(String rawKey) {
        String key = normalize(rawKey);
        return switch (key) {
            case "sword" -> "Sword";
            case "axe" -> "Axe";
            case "mace" -> "Mace";
            case "spear" -> "Spear";
            case "spear_mace" -> "Spear Mace";
            case "uhc" -> "UHC";
            case "vanilla", "crystal" -> "Vanilla";
            case "og_vanilla" -> "OG Vanilla";
            case "dia_crystal" -> "Diamond Vanilla";
            case "pot", "diamond_pot" -> "Pot";
            case "nethop", "neth_pot", "netherite_pot", "netherite_op" -> "NethPot";
            case "smp", "netherite_smp" -> "SMP";
            case "dia_smp", "diamond_smp" -> "Diamond SMP";
            case "minecart", "cart", "ht_cart", "carts", "minecarts" -> "Minecart";
            case "debuff" -> "Debuff";
            case "elytra" -> "Elytra";
            case "speed" -> "Speed";
            case "creeper" -> "Creeper";
            case "manhunt" -> "Manhunt";
            case "bow" -> "Bow";
            case "bed" -> "Bed";
            case "trident" -> "Trident";
            default -> prettify(key);
        };
    }

    private static String prettify(String key) {
        StringBuilder sb = new StringBuilder();
        for (String part : key.split("_")) {
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.length() == 0 ? key : sb.toString();
    }

    public static ItemStack icon(String rawKey) {
        String key = normalize(rawKey);
        return ICONS.computeIfAbsent(key, k -> new ItemStack(switch (k) {
            case "sword" -> Items.DIAMOND_SWORD;
            case "axe" -> Items.DIAMOND_AXE;
            case "mace", "spear_mace" -> Items.MACE;
            case "spear", "trident" -> Items.TRIDENT;
            case "uhc" -> Items.GOLDEN_APPLE;
            case "vanilla", "crystal" -> Items.END_CRYSTAL;
            case "og_vanilla" -> Items.OBSIDIAN;
            case "dia_crystal" -> Items.DIAMOND;
            case "pot", "diamond_pot" -> Items.SPLASH_POTION;
            case "nethop", "neth_pot", "netherite_pot", "netherite_op" -> Items.NETHERITE_INGOT;
            case "smp", "netherite_smp" -> Items.ENDER_PEARL;
            case "dia_smp", "diamond_smp" -> Items.DIAMOND_CHESTPLATE;
            case "minecart", "cart", "ht_cart", "carts", "minecarts" -> Items.TNT_MINECART;
            case "debuff" -> Items.FERMENTED_SPIDER_EYE;
            case "elytra" -> Items.ELYTRA;
            case "speed" -> Items.SUGAR;
            case "creeper" -> Items.CREEPER_HEAD;
            case "manhunt" -> Items.COMPASS;
            case "bow" -> Items.BOW;
            case "bed" -> Items.RED_BED;
            default -> Items.PAPER;
        }));
    }
}
