package edn.lakeopossmc.simulatedhoses.items;

import dev.ryanhcode.sable.Sable;
import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import edn.lakeopossmc.simulatedhoses.HoseFeedback;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAuger;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugers;
import edn.lakeopossmc.simulatedhoses.hose.HoseHolderBehavior;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

// --- FLEXIBLE AUGER --- //
public class FlexibleAugerItem extends Item {

    public FlexibleAugerItem(final Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(final UseOnContext context) {
        final BlockPos clicked = context.getClickedPos();
        final Level level = context.getLevel();
        final ItemStack stack = context.getItemInHand();
        final Player player = context.getPlayer();

        if (player != null && player.isShiftKeyDown()) {
            stack.remove(HoseDataComponents.HOSE_FIRST_CONNECTION);
            if (level instanceof final ServerLevel serverLevel) {
                final FlexibleAugers augers = FlexibleAugers.get(serverLevel);
                final FlexibleAuger auger = augers.at(clicked);
                if (auger != null) {
                    final boolean give = !player.hasInfiniteMaterials();
                    augers.remove(serverLevel, auger, false);
                    if (give) {
                        player.getInventory().placeItemBackInInventory(new ItemStack(this));
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }

        if (!FlexibleAuger.canHold(level.getBlockEntity(clicked))) {
            return super.useOn(context);
        }

        final BlockPos first = stack.get(HoseDataComponents.HOSE_FIRST_CONNECTION);
        if (first == null) {
            if (level instanceof final ServerLevel serverLevel && FlexibleAugers.get(serverLevel).at(clicked) != null) {
                this.fail(player, "occupied");
                return InteractionResult.SUCCESS;
            }
            stack.set(HoseDataComponents.HOSE_FIRST_CONNECTION, clicked);
            level.playSound(player, clicked, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.6F, 1.2F);
            return InteractionResult.SUCCESS;
        }

        stack.remove(HoseDataComponents.HOSE_FIRST_CONNECTION);

        if (level instanceof final ServerLevel serverLevel) {
            final double max = HoseHolderBehavior.maxHoseLength();
            if (Sable.HELPER.distanceSquaredWithSubLevels(level, first.getCenter(), clicked.getCenter()) >= max * max) {
                this.fail(player, "too_far");
                return InteractionResult.SUCCESS;
            }
            final FlexibleAugers augers = FlexibleAugers.get(serverLevel);
            if (augers.at(first) != null || augers.at(clicked) != null) {
                this.fail(player, "occupied");
                return InteractionResult.SUCCESS;
            }
            final String failure = augers.connect(serverLevel, first, clicked);
            if (failure != null) {
                this.fail(player, failure);
                return InteractionResult.SUCCESS;
            }
            if (player == null || !player.hasInfiniteMaterials()) {
                stack.shrink(1);
            }
            level.playSound(null, first, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.9F, 0.8F);
            level.playSound(null, clicked, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.9F, 0.8F);
        }
        return InteractionResult.SUCCESS;
    }

    private void fail(@Nullable final Player player, final String reason) {
        if (player instanceof final ServerPlayer serverPlayer) {
            HoseFeedback.showInvalidOperationMessage(serverPlayer, "item.simulatedhoses.flexible_auger." + reason);
        }
    }

    @Override
    public boolean isFoil(final ItemStack stack) {
        return stack.has(HoseDataComponents.HOSE_FIRST_CONNECTION) || super.isFoil(stack);
    }
}
