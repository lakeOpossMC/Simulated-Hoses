package edn.lakeopossmc.simulatedhoses.client;

import com.simibubi.create.AllTags;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import com.simibubi.create.content.equipment.wrench.WrenchItem;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.foundation.gui.RemovedGuiUtils;
import com.simibubi.create.infrastructure.config.AllConfigs;
import com.simibubi.create.infrastructure.config.CClient;
import dev.ryanhcode.sable.Sable;
import edn.lakeopossmc.simulatedhoses.HoseItems;
import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import edn.lakeopossmc.simulatedhoses.auger.AugerStress;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugerBreakPacket;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugerPacket;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugerResizePacket;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugerShape;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugerWrenchPacket;
import edn.lakeopossmc.simulatedhoses.blocks.FlexibleAugerConnectorBlockEntity;
import net.createmod.catnip.lang.LangNumberFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// --- LOOKING AT AND TAKING DOWN FLEXIBLE AUGERS --- //
public final class FlexibleAugerClientHandler {
    private static final TagKey<Item> DESTROYS_ROPE = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("simulated", "destroys_rope"));
    private static final ResourceLocation CREATE_GOGGLE_LAYER = ResourceLocation.fromNamespaceAndPath("create", "goggle_info");
    private static final ResourceLocation GOGGLES = ResourceLocation.fromNamespaceAndPath("create", "goggles");

    //#region // --- INDICATORS --- //
    private static final int INDICATOR_INTERVAL = 100;
    private static final int ARMS = 3;
    private static final int PER_ARM = 20;
    private static final int LIFESPAN = 10;
    private static final float RADIUS_1 = 0.4F;
    private static final float RADIUS_2 = 0.32F;
    //#endregion

    @Nullable
    private static UUID hovered;
    private static int hoveredSegment = -1;
    private static boolean goggles;
    private static int hoverTicks;
    private static final Map<SegmentKey, Long> LAST_INDICATED = new HashMap<>();
    private static final int MAX_REMEMBERED = 256;

    private record SegmentKey(UUID auger, int segment) {
    }

    public static void register(final IEventBus modEventBus) {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> tick());
        NeoForge.EVENT_BUS.addListener(FlexibleAugerClientHandler::onClickInput);
        NeoForge.EVENT_BUS.addListener(FlexibleAugerClientHandler::onHighlight);
        NeoForge.EVENT_BUS.addListener(FlexibleAugerClientHandler::onRenderLayer);
        modEventBus.addListener((RegisterGuiLayersEvent event) ->
                event.registerAbove(VanillaGuiLayers.HOTBAR, SimulatedHosesMod.asResource("flexible_auger_goggles"), FlexibleAugerClientHandler::renderOverlay));
    }

    @Nullable
    public static UUID hovered() {
        return hovered;
    }

    private static void tick() {
        final Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && !minecraft.isPaused()) {
            hum(minecraft.level);
        }
        final UUID before = hovered;
        final int segmentBefore = hoveredSegment;
        hovered = null;
        hoveredSegment = -1;
        goggles = minecraft.player != null && GogglesItem.isWearingGoggles(minecraft.player);
        if (minecraft.player != null && minecraft.level != null && (goggles || worksOnAugers(minecraft.player.getMainHandItem()))) {
            final FlexibleAugerRenderer.Hit hit = findHovered(minecraft);
            if (hit != null) {
                hovered = hit.id();
                hoveredSegment = hit.segment();
            }
        }
        // * Each segment is its own thing to look at
        if (hovered == null || !hovered.equals(before) || hoveredSegment != segmentBefore) {
            hoverTicks = 0;
        }
        if (hovered == null) {
            return;
        }
        hoverTicks++;
        if (goggles && hoveredSegment >= 0 && !minecraft.isPaused()) {
            tickIndicators(minecraft.level, hovered, hoveredSegment);
        }
    }

    private static void tickIndicators(final ClientLevel level, final UUID auger, final int segment) {
        final long now = level.getGameTime();
        final SegmentKey key = new SegmentKey(auger, segment);
        final Long last = LAST_INDICATED.get(key);
        if (last != null && now - last < INDICATOR_INTERVAL && now >= last) {
            return;
        }
        if (LAST_INDICATED.size() >= MAX_REMEMBERED) {
            LAST_INDICATED.values().removeIf(time -> now - time >= INDICATOR_INTERVAL || now < time);
        }
        LAST_INDICATED.put(key, now);
        spawnIndicators(level, auger, segment);
    }

    @Nullable
    private static FlexibleAugerRenderer.Hit findHovered(final Minecraft minecraft) {
        final Vec3 eye = minecraft.player.getEyePosition();
        final double reach = minecraft.player.blockInteractionRange() + 1.0;
        final Vec3 target = eye.add(minecraft.player.getViewVector(1.0F).scale(reach));
        double nearest = reach * reach;
        final HitResult hit = minecraft.hitResult;
        if (hit != null && hit.getType() != HitResult.Type.MISS) {
            final Vec3 at = hit.getLocation();
            final Vector3d world = Sable.HELPER.projectOutOfSubLevel(minecraft.level, new Vector3d(at.x, at.y, at.z));
            nearest = Math.min(nearest, eye.distanceToSqr(world.x, world.y, world.z));
        }
        return FlexibleAugerRenderer.raycast(eye, target, nearest);
    }

    private static boolean worksOnAugers(final ItemStack stack) {
        return AllTags.AllItemTags.CHAIN_RIDEABLE.matches(stack) || stack.is(DESTROYS_ROPE) || stack.is(HoseItems.FLEXIBLE_AUGER.get());
    }

    public static boolean canConnect(final Level level, final BlockPos first, final BlockPos pos) {
        return !pos.equals(first)
                && level.getBlockEntity(first) instanceof FlexibleAugerConnectorBlockEntity
                && level.getBlockEntity(pos) instanceof FlexibleAugerConnectorBlockEntity
                && !FlexibleAugerRenderer.holds(first) && !FlexibleAugerRenderer.holds(pos);
    }

    //#region // --- TAKING DOWN --- //
    private static void onClickInput(final InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND || hovered == null) {
            return;
        }
        final Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        final ItemStack held = minecraft.player.getMainHandItem();
        if (held.is(HoseItems.FLEXIBLE_AUGER.get())) {
            PacketDistributor.sendToServer(new FlexibleAugerResizePacket(hovered, !minecraft.player.isShiftKeyDown()));
            event.setCanceled(true);
            event.setSwingHand(true);
            return;
        }
        if (held.getItem() instanceof WrenchItem && !minecraft.player.isShiftKeyDown()) {
            if (hoveredSegment >= 0) {
                PacketDistributor.sendToServer(new FlexibleAugerWrenchPacket(hovered, hoveredSegment));
            }
            event.setCanceled(true);
            event.setSwingHand(hoveredSegment >= 0);
            return;
        }
        final boolean wrench = AllTags.AllItemTags.CHAIN_RIDEABLE.matches(held) && minecraft.player.isShiftKeyDown();
        if (!wrench && !held.is(DESTROYS_ROPE)) {
            return;
        }
        PacketDistributor.sendToServer(new FlexibleAugerBreakPacket(hovered));
        hovered = null;
        event.setCanceled(true);
        event.setSwingHand(true);
    }

    private static void onHighlight(final RenderHighlightEvent.Block event) {
        if (hovered != null) {
            event.setCanceled(true);
        }
    }
    //#endregion

    //#region // --- GOGGLES --- //
    // * How the auger is turning
    private record Flow(float speed, float theoreticalSpeed, boolean forward) {
    }

    @Nullable
    private static Flow flow(final Level level, final FlexibleAugerRenderer.View view) {
        if (level.getBlockEntity(view.start()) instanceof final FlexibleAugerConnectorBlockEntity start) {
            return new Flow(start.getSpeed(), start.getTheoreticalSpeed(), start.flowsAway());
        }
        if (level.getBlockEntity(view.end()) instanceof final FlexibleAugerConnectorBlockEntity end) {
            return new Flow(end.getSpeed(), end.getTheoreticalSpeed(), !end.flowsAway());
        }
        return null;
    }

    private static void hum(final ClientLevel level) {
        final Vector3f center = new Vector3f();
        for (final FlexibleAugerRenderer.View view : FlexibleAugerRenderer.views()) {
            final float[] pose = view.drawn();
            if (pose == null) {
                continue;
            }
            final Flow flow = flow(level, view);
            if (flow == null || flow.speed() == 0.0F) {
                continue;
            }
            final int segments = (pose.length - FlexibleAugerPacket.ANCHORS) / 7;
            for (int i = 0; i < segments; i++) {
                FlexibleAugerRenderer.segmentPosition(pose, i, center);
                KineticHum.at(new Vec3(center.x, center.y, center.z), flow.speed());
            }
        }
    }

    // * The block behind the auger keeps its goggle information to itself while the auger is looked at
    private static void onRenderLayer(final RenderGuiLayerEvent.Pre event) {
        if (hovered != null && goggles && CREATE_GOGGLE_LAYER.equals(event.getName())) {
            event.setCanceled(true);
        }
    }

    private static void renderOverlay(final GuiGraphics graphics, final DeltaTracker delta) {
        final Minecraft minecraft = Minecraft.getInstance();
        if (hovered == null || hoveredSegment < 0 || !goggles || minecraft.options.hideGui || minecraft.level == null || minecraft.gameMode == null
                || minecraft.gameMode.getPlayerMode() == GameType.SPECTATOR) {
            return;
        }
        final FlexibleAugerRenderer.View view = FlexibleAugerRenderer.view(hovered);
        if (view == null) {
            return;
        }
        final List<Component> tooltip = new ArrayList<>();
        final double impact = AugerStress.segment();
        if (!Mth.equal(impact, 0.0)) {
            final Flow flow = flow(minecraft.level, view);
            final double stress = impact * Math.abs(flow != null ? flow.theoreticalSpeed() : 0.0F);
            tooltip.add(Component.literal("    ").append(Component.translatable("create.gui.goggles.kinetic_stats")));
            tooltip.add(Component.literal("    ").append(Component.translatable("create.tooltip.stressImpact").withStyle(ChatFormatting.GRAY)));
            tooltip.add(Component.literal("     ").append(Component.literal(LangNumberFormat.format(stress))
                    .append(Component.translatable("create.generic.unit.stress"))
                    .append(" ")
                    .append(Component.translatable("create.gui.goggles.at_current_speed").withStyle(ChatFormatting.DARK_GRAY))
                    .withStyle(ChatFormatting.AQUA)));
        }
        final List<ItemStack> contents = view.contents();
        final ItemStack carried = hoveredSegment < contents.size() ? contents.get(hoveredSegment) : ItemStack.EMPTY;
        if (!carried.isEmpty()) {
            tooltip.add(Component.literal("    ").append(Component.translatable("create.tooltip.chute.contains",
                    Component.translatable(carried.getDescriptionId()).getString(), carried.getCount()).withStyle(ChatFormatting.GREEN)));
        }
        if (tooltip.isEmpty()) {
            return;
        }

        int textWidth = 0;
        for (final FormattedText line : tooltip) {
            textWidth = Math.max(textWidth, minecraft.font.width(line));
        }
        final int boxHeight = 8 + (tooltip.size() > 1 ? 2 + (tooltip.size() - 1) * 10 : 0);
        final int width = graphics.guiWidth();
        final int height = graphics.guiHeight();
        final CClient config = AllConfigs.client();
        final int x = Math.min(width / 2 + config.overlayOffsetX.get(), width - textWidth - 20);
        final int y = Math.min(height / 2 + config.overlayOffsetY.get(), height - boxHeight - 20);

        final float fade = Mth.clamp((hoverTicks + delta.getGameTimeDeltaPartialTick(false)) / 24.0F, 0.0F, 1.0F);
        final boolean custom = config.overlayCustomColor.get();
        final int background = scaleAlpha(custom ? config.overlayBackgroundColor.get() : VANILLA_BACKGROUND, fade);
        final int borderTop = scaleAlpha(custom ? config.overlayBorderColorTop.get() : VANILLA_BORDER_TOP, fade);
        final int borderBottom = scaleAlpha(custom ? config.overlayBorderColorBot.get() : VANILLA_BORDER_BOTTOM, fade);

        graphics.pose().pushPose();
        if (fade < 1.0F) {
            graphics.pose().translate(Math.pow(1.0F - fade, 3) * Math.signum(config.overlayOffsetX.get() + 0.5F) * 8.0, 0.0, 0.0);
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 450.0F);
        graphics.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(GOGGLES)), x + 10, y - 16);
        graphics.pose().popPose();
        RemovedGuiUtils.drawHoveringText(graphics, tooltip, x, y, width, height, -1, background, borderTop, borderBottom, minecraft.font);
        graphics.pose().popPose();
    }

    private static final int VANILLA_BACKGROUND = 0xB4100010;
    private static final int VANILLA_BORDER_TOP = 0x505000FF;
    private static final int VANILLA_BORDER_BOTTOM = 0x5028007F;

    private static int scaleAlpha(final int color, final float scale) {
        final int alpha = Math.round(((color >>> 24) & 0xFF) * scale);
        return (alpha << 24) | (color & 0xFFFFFF);
    }

    private static void spawnIndicators(final ClientLevel level, final UUID id, final int segment) {
        final FlexibleAugerRenderer.View view = FlexibleAugerRenderer.view(id);
        if (view == null || view.drawn() == null) {
            return;
        }
        final Flow flow = flow(level, view);
        if (flow == null || flow.speed() == 0.0F) {
            return;
        }
        final IRotate.SpeedLevel speedLevel = IRotate.SpeedLevel.of(flow.speed());
        final float particleSpeed = Math.abs(speedLevel.getParticleSpeed());
        final float[] pose = view.drawn();
        if (segment >= (pose.length - FlexibleAugerPacket.ANCHORS) / 7) {
            return;
        }
        final Vector3f center = FlexibleAugerRenderer.segmentPosition(pose, segment, new Vector3f());
        final Quaternionf orientation = FlexibleAugerRenderer.segmentOrientation(pose, segment, new Quaternionf());
        final Vector3f axis = orientation.transform(new Vector3f(0.0F, flow.forward() ? 1.0F : -1.0F, 0.0F));
        final Vector3f side = orientation.transform(new Vector3f(1.0F, 0.0F, 0.0F));
        final float pitch = (float) FlexibleAugerShape.PITCH;
        final Vector3f origin = new Vector3f(center).fma(-pitch / 2.0F, axis);
        for (int arm = 0; arm < ARMS; arm++) {
            for (int p = 0; p < PER_ARM; p++) {
                Minecraft.getInstance().particleEngine.add(new AugerLineIndicatorParticle(level, origin, axis, side, pitch,
                        speedLevel.getColor(), particleSpeed, RADIUS_1, RADIUS_2, arm / (float) ARMS, LIFESPAN));
            }
        }
    }
    //#endregion

    private FlexibleAugerClientHandler() {
    }
}
