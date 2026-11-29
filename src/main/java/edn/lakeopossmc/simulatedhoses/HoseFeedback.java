package edn.lakeopossmc.simulatedhoses;

import com.simibubi.create.AllSoundEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

// --- INVALID OP FLASH FOR SERVER TRIGGERED MESSAGES --- //
public final class HoseFeedback {
    private static final List<ScheduledAction> scheduledActions = new ArrayList<>();

    private HoseFeedback() {
    }

    // * Shows red, flashes white with Create's deny sound, then settles back on red
    public static void showInvalidOperationMessage(final ServerPlayer player, final String langKey) {
        // * A new message replaces any flash still running for this player
        scheduledActions.removeIf(scheduled -> scheduled.player == player);
        player.displayClientMessage(Component.translatable(langKey).withStyle(ChatFormatting.RED), true);
        scheduledActions.add(new ScheduledAction(player, 2, () -> {
            player.displayClientMessage(Component.translatable(langKey).withStyle(ChatFormatting.WHITE), true);
            player.level().playSound(null, player.blockPosition(), AllSoundEvents.DENY.getMainEvent(), SoundSource.PLAYERS, 1.0F, 0.5F);
        }));
        scheduledActions.add(new ScheduledAction(player, 4, () ->
                player.displayClientMessage(Component.translatable(langKey).withStyle(ChatFormatting.RED), true)));
    }

    public static void onServerTick(final ServerTickEvent.Post event) {
        if (scheduledActions.isEmpty()) {
            return;
        }

        final Iterator<ScheduledAction> iterator = scheduledActions.iterator();
        while (iterator.hasNext()) {
            final ScheduledAction scheduled = iterator.next();
            if (scheduled.player.hasDisconnected()) {
                iterator.remove();
                continue;
            }
            if (--scheduled.ticksRemaining <= 0) {
                scheduled.action.run();
                iterator.remove();
            }
        }
    }

    private static final class ScheduledAction {
        final ServerPlayer player;
        int ticksRemaining;
        final Runnable action;

        ScheduledAction(final ServerPlayer player, final int ticksRemaining, final Runnable action) {
            this.player = player;
            this.ticksRemaining = ticksRemaining;
            this.action = action;
        }
    }
}
