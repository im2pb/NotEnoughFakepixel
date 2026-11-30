package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.config.features.Dungeons.ScoreAndSecrets;
import com.nef.notenoughfakepixel.utils.ModSounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.StringHelper;

final class DungeonScoreReminder {
    private static final String DEFAULT_MESSAGE = "300 Score!";
    private static final String EXTRA_POINTS = "[NEF] S+ may not be reached by secrets only, do crypts or restart";

    private boolean shown;
    private boolean announced;
    private boolean warned;

    void update(MinecraftClient client, DungeonScore score, ScoreAndSecrets settings) {
        if (score.total() >= 300) {
            if (settings.dungeonsSPlusNotifier && !shown) {
                shown = true;
                ModSounds.playAtPlayer(client, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 2.0F, 2.0F);
                client.inGameHud.setTitleTicks(0, 40, 0);
                client.inGameHud.setSubtitle(Text.empty());
                client.inGameHud.setTitle(Text.literal(DEFAULT_MESSAGE).formatted(Formatting.RED));
            }
            if (settings.dungeonsSPlusMessage && !announced) announced = sendParty(client, partyMessage(settings.dungeonsSPlusCustom));
        } else if (score.sPlusSecretTarget() == DungeonScore.INSUFFICIENT_POINTS && settings.dungeonsSPlusMessage && !warned) {
            warned = sendParty(client, EXTRA_POINTS);
        }
    }

    static String partyMessage(String custom) {
        String message = custom == null ? "" : StringHelper.stripInvalidChars(custom.replaceAll("\\s+", " ")).strip();
        return message.isEmpty() ? DEFAULT_MESSAGE : StringHelper.truncate(message, 252, false);
    }

    private static boolean sendParty(MinecraftClient client, String message) {
        var handler = client.getNetworkHandler();
        if (handler == null) return false;
        handler.sendChatCommand("pc " + message);
        return true;
    }

    void reset() {
        shown = announced = warned = false;
    }
}
