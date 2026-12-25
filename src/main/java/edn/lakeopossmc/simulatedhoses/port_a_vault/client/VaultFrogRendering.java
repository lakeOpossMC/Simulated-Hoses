package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultBlock;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultDye;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SpriteShiftEntry;
import net.createmod.catnip.render.SpriteShifter;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import edn.lakeopossmc.simulatedhoses.client.HosePartialModels;

// --- THE LOGISTICS UPGRADE --- //
public final class VaultFrogRendering {
    private static final float HEAD_X = 8 / 16F;
    private static final float HEAD_Y = 15 / 16F;
    private static final float HEAD_Z = 6.5F / 16F;
    private static final float HEAD_TOP = 18.35F / 16F;
    private static final float TONGUE_X = 8 / 16F;
    private static final float TONGUE_Y = 14.5F / 16F;
    private static final float TONGUE_Z = 6 / 16F;
    private static final Vec3 TONGUE_PIVOT = new Vec3(TONGUE_X, TONGUE_Y, TONGUE_Z);
    private static final float TONGUE_LENGTH = 5.5F / 16F;
    private static final float REST_PITCH = 80;
    private static final float CARRY_DROP = 0.5F;
    private static final float HANG_DROP = 1.0625F;
    private static final float SWALLOWED = 4F / 16F;
    private static final ResourceLocation FROG_TEXTURE = SimulatedHosesMod.asResource("block/port_a_vault/port_a_frog");
    private static final Map<VaultDye, SpriteShiftEntry> DYED = new EnumMap<>(VaultDye.class);

    static {
        for (final VaultDye dye : VaultDye.values()) {
            if (dye != VaultDye.NONE) {
                DYED.put(dye, SpriteShifter.get(FROG_TEXTURE, SimulatedHosesMod.asResource("block/port_a_vault/dyed/port_a_frog_" + dye.getSerializedName())));
            }
        }
    }

    public record Pose(float yaw, float pitch) {
    }

    private VaultFrogRendering() {
    }

    public static void init() {
    }

    public static Pose render(final PoseStack ms, final MultiBufferSource buffer, final Supplier<VertexConsumer> frogBuffer, final BlockState state,
                              final int light, final int overlay, @Nullable final Vec3 target, final float progress, final ItemStack box,
                              final float open, final float face, final boolean catching, final boolean flat) {
        float headPitch = REST_PITCH;
        float frogYaw = 0;
        Vec3 end = TONGUE_PIVOT;
        if (target != null) {
            frogYaw = (float) (Mth.atan2(target.x - 0.5, target.z - 0.5) * Mth.RAD_TO_DEG) * face;
            end = rotateY(target.subtract(0.5, 0, 0.5), -frogYaw).add(0.5, 0, 0.5);
            final Vec3 first = end.subtract(TONGUE_PIVOT);
            headPitch = Mth.clamp((float) (Mth.atan2(first.y, first.horizontalDistance()) * Mth.RAD_TO_DEG) * 2, 60, 100);
        }
        final float pathLength = Math.max((float) end.distanceTo(TONGUE_PIVOT), 0.5F);
        final boolean spitting = progress >= 0 && target != null;
        final float reach = pathLength;
        float tongueLength = pathLength;
        float itemDistance = 0;
        float headOpen = 0;
        float scale = 0.25F + Math.max(progress, 0) * 0.75F;
        if (spitting && catching) {
            tongueLength *= (float) Math.pow(Math.max(0, 1 - progress * 1.25), 5);
            headOpen = 1 - (float) Math.min(1, Math.max(0, (Math.pow(progress * 1.5, 2) - 0.5) * 2));
            itemDistance = tongueLength;
            scale = (float) Math.max(0.5, 1 - progress * 1.25);
        } else if (spitting) {
            itemDistance = (float) Math.max(reach * Math.min(1, (progress - 0.25) * 3),
                    reach * Math.max(0, 1 - Math.pow((progress - 0.25) * 4 - 1, 4)));
            tongueLength *= (float) Math.max(0, 1 - Math.pow((progress * 1.25 - 0.25) * 4 - 1, 4));
            headOpen = (float) Math.max(0, 1 - Math.pow(progress * 1.25 * 2 - 1, 4));
        } else {
            tongueLength = 0;
        }
        final float pitch = Math.max(headPitch * headOpen, open * 60);
        final boolean resting = open * 0.25F > tongueLength;

        ms.pushPose();
        ms.translate(0.5F, 0, 0.5F);
        ms.mulPose(Axis.YP.rotationDegrees(frogYaw));
        ms.translate(-0.5F, 0, -0.5F);
        final SpriteShiftEntry dye = DYED.get(state.getValue(PortAVaultBlock.COLOR));
        finish(CachedBuffers.partial(HosePartialModels.PORT_A_VAULT_FROG_BODY, state), dye, light, overlay, flat).renderInto(ms, frogBuffer.get());
        final SuperByteBuffer head = CachedBuffers.partial(HosePartialModels.PORT_A_VAULT_FROG_HEAD, state)
                .translate(HEAD_X, HEAD_Y, HEAD_Z)
                .rotateXDegrees(-pitch)
                .translateBack(HEAD_X, HEAD_Y, HEAD_Z);
        finish(head, dye, light, overlay, flat).renderInto(ms, frogBuffer.get());
        if (resting && !spitting) {
            renderTongue(ms, frogBuffer, state, dye, light, overlay, flat, TONGUE_PIVOT, new Vec3(0, 0, 1), open * 0.25F);
        } else {
            renderTongue(ms, frogBuffer, state, dye, light, overlay, flat, TONGUE_PIVOT, end.subtract(TONGUE_PIVOT), Math.max(tongueLength, resting ? open * 0.25F : 0));
        }
        if (spitting) {
            final float distance = Mth.clamp(itemDistance, 0, pathLength);
            final Vec3 tip = TONGUE_PIVOT.add(end.subtract(TONGUE_PIVOT).normalize().scale(distance));
            if (!catching || distance > SWALLOWED) {
                renderPackage(ms, buffer, state, light, overlay, box, tip, distance / reach, scale);
            }
        }
        ms.popPose();
        return new Pose(frogYaw, pitch);
    }

    private static void renderTongue(final PoseStack ms, final Supplier<VertexConsumer> frogBuffer, final BlockState state, @Nullable final SpriteShiftEntry dye,
                                     final int light, final int overlay, final boolean flat, final Vec3 start, final Vec3 direction, final float length) {
        if (length <= 0.01F || direction.lengthSqr() < 1.0E-8) {
            return;
        }
        final float yaw = (float) (Mth.atan2(direction.x, direction.z) * Mth.RAD_TO_DEG);
        final float pitch = (float) (Mth.atan2(direction.y, direction.horizontalDistance()) * Mth.RAD_TO_DEG);
        final SuperByteBuffer tongue = CachedBuffers.partial(HosePartialModels.PORT_A_VAULT_FROG_TONGUE, state)
                .translate((float) (start.x - TONGUE_X), (float) (start.y - TONGUE_Y), (float) (start.z - TONGUE_Z))
                .translate(TONGUE_X, TONGUE_Y, TONGUE_Z)
                .rotateYDegrees(yaw)
                .rotateXDegrees(-pitch)
                .scale(1, 1, length / TONGUE_LENGTH)
                .translateBack(TONGUE_X, TONGUE_Y, TONGUE_Z);
        finish(tongue, dye, light, overlay, flat).renderInto(ms, frogBuffer.get());
    }

    private static Vec3 rotateY(final Vec3 vec, final float degrees) {
        final double angle = Math.toRadians(degrees);
        final double cos = Math.cos(angle);
        final double sin = Math.sin(angle);
        return new Vec3(vec.x * cos + vec.z * sin, vec.y, -vec.x * sin + vec.z * cos);
    }

    private static SuperByteBuffer finish(final SuperByteBuffer part, @Nullable final SpriteShiftEntry dye, final int light, final int overlay,
                                          final boolean flat) {
        if (dye != null) {
            part.shiftUV(dye);
        }
        part.light(light).overlay(overlay);
        return flat ? part.disableDiffuse() : part;
    }

    private static void renderPackage(final PoseStack ms, final MultiBufferSource buffer, final BlockState state, final int light, final int overlay,
                                      final ItemStack box, final Vec3 tip, final float along, final float scale) {
        if (box.isEmpty() || scale < 0.45F) {
            return;
        }
        final ResourceLocation key = BuiltInRegistries.ITEM.getKey(box.getItem());
        final PartialModel model = AllPartialModels.PACKAGES.get(key);
        final PartialModel rigging = AllPartialModels.PACKAGE_RIGGING.get(key);
        if (model == null || rigging == null) {
            return;
        }
        final float drop = Mth.lerp(Mth.clamp(along, 0, 1), CARRY_DROP, HANG_DROP);
        for (final PartialModel part : new PartialModel[]{model, rigging}) {
            CachedBuffers.partial(part, state)
                    .translate((float) tip.x - 0.5F, (float) tip.y - drop, (float) tip.z - 0.5F)
                    .center()
                    .scale(scale)
                    .uncenter()
                    .light(light)
                    .overlay(overlay)
                    .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        }
    }

    //#region // --- POINT TO CHAIN --- //
    public static float placedYaw(final float facingYRot) {
        return 180 - facingYRot;
    }

    public static Vec3 placedLocal(final Vec3 world, final net.minecraft.core.BlockPos pos, final float facingYRot) {
        final Vec3 offset = world.subtract(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        final double angle = Math.toRadians(-placedYaw(facingYRot));
        final double cos = Math.cos(angle);
        final double sin = Math.sin(angle);
        return new Vec3(offset.x * cos + offset.z * sin + 0.5, offset.y, -offset.x * sin + offset.z * cos + 0.5);
    }

    public static Vec3 headTop(final PoseStack ms, final Vec3 camera) {
        final Vector4f at = new Matrix4f(ms.last().pose()).transform(new Vector4f(0.5F, HEAD_TOP, HEAD_Z, 1));
        return new Vec3(at.x + camera.x, at.y + camera.y, at.z + camera.z);
    }

    public static Vec3 wornLocal(final PoseStack ms, final Vec3 world, final Vec3 camera) {
        final Matrix4f inverse = new Matrix4f(ms.last().pose()).invert();
        final Vector4f local = inverse.transform(new Vector4f((float) (world.x - camera.x), (float) (world.y - camera.y), (float) (world.z - camera.z), 1));
        return new Vec3(local.x, local.y, local.z);
    }
    //#endregion
}
