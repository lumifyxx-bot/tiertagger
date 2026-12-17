package frosch.tiertagger;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

public class FroschsTiertaggerClient implements ClientModInitializer {
    private static final SuggestionProvider<FabricClientCommandSource> PLAYERS =
            (context, builder) -> SharedSuggestionProvider.suggest(context.getSource().getOnlinePlayerNames(), builder);

    /** Wird von Taste oder Befehl gesetzt und im nächsten Tick geöffnet (nachdem sich der Chat geschlossen hat). */
    private static volatile PlayerTiers pending;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("froschstiertagger", "keybinds"));
        KeyMapping open = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.froschstiertagger.open", InputConstants.Type.KEYSYM, InputConstants.KEY_N, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            PlayerTiers p = pending;
            if (p != null && client.screen == null) {
                pending = null;
                client.setScreen(new TierScreen(p));
            }
            while (open.consumeClick()) {
                if (client.screen == null) openNearest(client);
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
                ClientCommandManager.literal("tiers")
                        .executes(context -> openNearest(Minecraft.getInstance()))
                        .then(ClientCommandManager.argument("player", StringArgumentType.word())
                                .suggests(PLAYERS)
                                .executes(context -> openByName(context.getSource(),
                                        StringArgumentType.getString(context, "player"))))));
    }

    private static int openNearest(Minecraft client) {
        if (client.player == null || client.level == null) return 0;
        Player self = client.player;
        Player best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Player other : client.level.players()) {
            if (other == self) continue;
            double d = other.distanceToSqr(self);
            if (d < bestDistance) {
                bestDistance = d;
                best = other;
            }
        }
        if (best == null) {
            self.displayClientMessage(
                    Component.literal("Kein Spieler in der Nähe. Nutze /tiers <Name>"), true);
            return 0;
        }
        pending = TierService.lookup(best.getName().getString(), best.getUUID(), false);
        return 1;
    }

    private static int openByName(FabricClientCommandSource source, String name) {
        Minecraft client = Minecraft.getInstance();
        UUID known = null;
        String exactName = name;
        if (client.level != null) {
            for (Player other : client.level.players()) {
                String otherName = other.getName().getString();
                if (otherName.equalsIgnoreCase(name)) {
                    known = other.getUUID();
                    exactName = otherName;
                    break;
                }
            }
        }
        if (known == null && !TierService.validName(name)) {
            source.sendError(Component.literal("Ungültiger Spielername: " + name));
            return 0;
        }
        pending = TierService.lookup(exactName, known, false);
        return 1;
    }
}
