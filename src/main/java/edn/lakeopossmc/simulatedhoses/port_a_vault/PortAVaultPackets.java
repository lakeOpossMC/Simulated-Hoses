package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import net.minecraft.world.item.crafting.Ingredient;

// --- PORT-A-VAULT PACKETS --- //
public final class PortAVaultPackets {

    public static void register(final RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToClient(Contents.TYPE, Contents.CODEC, PortAVaultPackets::onContents)
                .playToServer(Click.TYPE, Click.CODEC, PortAVaultPackets::onClick)
                .playToServer(Category.TYPE, Category.CODEC, PortAVaultPackets::onCategory)
                .playToServer(FillCrafting.TYPE, FillCrafting.CODEC, PortAVaultPackets::onFillCrafting)
                .playToServer(FillCutting.TYPE, FillCutting.CODEC, PortAVaultPackets::onFillCutting)
                .playToServer(RenameAnvil.TYPE, RenameAnvil.CODEC, PortAVaultPackets::onRenameAnvil)
                .playToServer(OpenWorn.TYPE, OpenWorn.CODEC, (packet, context) -> PortAVaultItem.openWorn(context.player()))
                .playToServer(WornHatch.TYPE, WornHatch.CODEC, (packet, context) -> {
                    if (context.player() instanceof final ServerPlayer player) {
                        VaultHatch.depositWorn(player, packet.entityId());
                    }
                })
                .playToClient(WornOpen.TYPE, WornOpen.CODEC, (packet, context) -> WornVaults.receive(packet))
                .playToClient(PressSound.TYPE, PressSound.CODEC, (packet, context) -> edn.lakeopossmc.simulatedhoses.port_a_vault.client.VaultPressSound.play(packet))
                .playToClient(FurnaceSound.TYPE, FurnaceSound.CODEC, (packet, context) -> edn.lakeopossmc.simulatedhoses.port_a_vault.client.VaultFurnaceSound.play(packet))
                .playToServer(Select.TYPE, Select.CODEC, PortAVaultPackets::onSelect)
                .playToServer(FrogAddress.TYPE, FrogAddress.CODEC, PortAVaultPackets::onFrogAddress)
                .playToClient(RequestStock.TYPE, RequestStock.CODEC, (packet, context) -> {
                    if (context.player().containerMenu instanceof final PortAVaultMenu menu && menu.containerId == packet.containerId()) {
                        menu.receiveRequestStock(packet.status(), packet.stock());
                    }
                })
                .playToServer(RequestOrder.TYPE, RequestOrder.CODEC, (packet, context) -> {
                    if (context.player().containerMenu instanceof final PortAVaultMenu menu && menu.containerId == packet.containerId()) {
                        menu.requestPackages(packet.order());
                    }
                })
                .playToClient(Refused.TYPE, Refused.CODEC, (packet, context) -> edn.lakeopossmc.simulatedhoses.port_a_vault.client.PortAVaultScreen.receive(packet))
                .playToClient(SendResult.TYPE, SendResult.CODEC, (packet, context) -> edn.lakeopossmc.simulatedhoses.port_a_vault.client.PortAVaultScreen.receive(packet))
                .playToClient(LogisticsSound.TYPE, LogisticsSound.CODEC, (packet, context) -> edn.lakeopossmc.simulatedhoses.port_a_vault.client.VaultFrogClient.receive(packet))
                .playToClient(WornLink.TYPE, WornLink.CODEC, (packet, context) -> edn.lakeopossmc.simulatedhoses.port_a_vault.client.VaultFrogClient.receive(packet))
                .playToClient(FrogSpit.TYPE, FrogSpit.CODEC, (packet, context) -> edn.lakeopossmc.simulatedhoses.port_a_vault.client.VaultFrogClient.receive(packet))
                .playToServer(Equip.TYPE, Equip.CODEC, (packet, context) -> {
                    if (context.player() instanceof final ServerPlayer player) {
                        PortAVaultBlock.tryEquip(player, packet.pos());
                    }
                });
    }

    private static void onContents(final Contents packet, final IPayloadContext context) {
        if (context.player().containerMenu instanceof final PortAVaultMenu menu && menu.containerId == packet.containerId()) {
            menu.receive(packet.contents(), packet.capacity(), packet.locked(), packet.categories());
        }
    }

    private static void onSelect(final Select packet, final IPayloadContext context) {
        final var menu = context.player().containerMenu;
        if (packet.slot() >= 0 && packet.slot() < menu.slots.size()) {
            final ItemStack stack = menu.getSlot(packet.slot()).getItem();
            if (stack.getItem() instanceof PortAVaultItem) {
                PortAVaultItem.select(stack, packet.index());
            }
        }
    }

    private static void onClick(final Click packet, final IPayloadContext context) {
        if (context.player().containerMenu instanceof final PortAVaultMenu menu && menu.containerId == packet.containerId()
                && packet.action() >= 0 && packet.action() < PortAVaultMenu.Action.values().length) {
            menu.handle(packet.item(), PortAVaultMenu.Action.values()[packet.action()]);
        }
    }

    private static void onCategory(final Category packet, final IPayloadContext context) {
        if (context.player().containerMenu instanceof final PortAVaultMenu menu && menu.containerId == packet.containerId()
                && packet.action() >= 0 && packet.action() < PortAVaultMenu.CategoryAction.values().length) {
            menu.handleCategory(PortAVaultMenu.CategoryAction.values()[packet.action()], packet.index(), packet.toEnd(), packet.name());
        }
    }

    private static void onFillCrafting(final FillCrafting packet, final IPayloadContext context) {
        if (context.player().containerMenu instanceof final PortAVaultMenu menu && menu.containerId == packet.containerId()) {
            menu.fillCraftingGrid(packet.ingredients(), packet.max());
            menu.broadcastChanges();
        }
    }

    // * JEI's recipe transfer
    private static void onFillCutting(final FillCutting packet, final IPayloadContext context) {
        if (context.player().containerMenu instanceof final PortAVaultMenu menu && menu.containerId == packet.containerId()) {
            menu.fillCutting(packet.recipe(), packet.max());
            menu.broadcastChanges();
        }
    }

    private static void onFrogAddress(final FrogAddress packet, final IPayloadContext context) {
        if (context.player().containerMenu instanceof final PortAVaultMenu menu && menu.containerId == packet.containerId()) {
            menu.setFrogAddress(packet.address(), packet.own());
            menu.broadcastChanges();
        }
    }

    public record RequestStock(int containerId, byte status, List<BigItemStack> stock) implements CustomPacketPayload {
        public static final Type<RequestStock> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_request_stock"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestStock> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, RequestStock::containerId,
                ByteBufCodecs.BYTE, RequestStock::status,
                BigItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()), RequestStock::stock,
                RequestStock::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Refused(int containerId) implements CustomPacketPayload {
        public static final Type<Refused> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_refused"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Refused> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Refused::containerId,
                Refused::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SendResult(int containerId, String problem) implements CustomPacketPayload {
        public static final Type<SendResult> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_send_result"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SendResult> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SendResult::containerId,
                ByteBufCodecs.STRING_UTF8, SendResult::problem,
                SendResult::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record RequestOrder(int containerId, PackageOrderWithCrafts order) implements CustomPacketPayload {
        public static final Type<RequestOrder> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_request_order"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestOrder> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, RequestOrder::containerId,
                PackageOrderWithCrafts.STREAM_CODEC, RequestOrder::order,
                RequestOrder::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record FrogAddress(int containerId, String address, boolean own) implements CustomPacketPayload {
        public static final Type<FrogAddress> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_frog_address"));
        public static final StreamCodec<RegistryFriendlyByteBuf, FrogAddress> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, FrogAddress::containerId,
                ByteBufCodecs.stringUtf8(VaultLogisticsData.MAX_ADDRESS * 4), FrogAddress::address,
                ByteBufCodecs.BOOL, FrogAddress::own,
                FrogAddress::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record LogisticsSound(int sound, double x, double y, double z) implements CustomPacketPayload {
        public static final Type<LogisticsSound> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_logistics_sound"));
        public static final StreamCodec<RegistryFriendlyByteBuf, LogisticsSound> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, LogisticsSound::sound,
                ByteBufCodecs.DOUBLE, LogisticsSound::x,
                ByteBufCodecs.DOUBLE, LogisticsSound::y,
                ByteBufCodecs.DOUBLE, LogisticsSound::z,
                LogisticsSound::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record WornLink(int entityId, double x, double y, double z) implements CustomPacketPayload {
        public static final Type<WornLink> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_worn_link"));
        public static final StreamCodec<RegistryFriendlyByteBuf, WornLink> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, WornLink::entityId,
                ByteBufCodecs.DOUBLE, WornLink::x,
                ByteBufCodecs.DOUBLE, WornLink::y,
                ByteBufCodecs.DOUBLE, WornLink::z,
                WornLink::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record FrogSpit(int entityId, ItemStack box, double x, double y, double z, boolean catching) implements CustomPacketPayload {
        public static final Type<FrogSpit> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_frog_spit"));
        public static final StreamCodec<RegistryFriendlyByteBuf, FrogSpit> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, FrogSpit::entityId,
                ItemStack.STREAM_CODEC, FrogSpit::box,
                ByteBufCodecs.DOUBLE, FrogSpit::x,
                ByteBufCodecs.DOUBLE, FrogSpit::y,
                ByteBufCodecs.DOUBLE, FrogSpit::z,
                ByteBufCodecs.BOOL, FrogSpit::catching,
                FrogSpit::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static void onRenameAnvil(final RenameAnvil packet, final IPayloadContext context) {
        if (context.player().containerMenu instanceof final PortAVaultMenu menu && menu.containerId == packet.containerId()) {
            menu.renameAnvil(packet.name());
            menu.broadcastChanges();
        }
    }

    public record RenameAnvil(int containerId, String name) implements CustomPacketPayload {
        public static final Type<RenameAnvil> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_rename_anvil"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RenameAnvil> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, RenameAnvil::containerId,
                ByteBufCodecs.stringUtf8(AnvilMenu.MAX_NAME_LENGTH * 4), RenameAnvil::name,
                RenameAnvil::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record FillCutting(int containerId, ResourceLocation recipe, boolean max) implements CustomPacketPayload {
        public static final Type<FillCutting> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_fill_cutting"));
        public static final StreamCodec<RegistryFriendlyByteBuf, FillCutting> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, FillCutting::containerId,
                ResourceLocation.STREAM_CODEC, FillCutting::recipe,
                ByteBufCodecs.BOOL, FillCutting::max,
                FillCutting::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record FillCrafting(int containerId, List<Ingredient> ingredients, boolean max) implements CustomPacketPayload {
        public static final Type<FillCrafting> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_fill_crafting"));
        public static final StreamCodec<RegistryFriendlyByteBuf, FillCrafting> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, FillCrafting::containerId,
                Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list(9)), FillCrafting::ingredients,
                ByteBufCodecs.BOOL, FillCrafting::max,
                FillCrafting::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Category(int containerId, int action, int index, boolean toEnd, String name) implements CustomPacketPayload {
        public static final Type<Category> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_category"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Category> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Category::containerId,
                ByteBufCodecs.VAR_INT, Category::action,
                ByteBufCodecs.VAR_INT, Category::index,
                ByteBufCodecs.BOOL, Category::toEnd,
                ByteBufCodecs.stringUtf8(PortAVaultMenu.MAX_CATEGORY_NAME * 4), Category::name,
                Category::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Contents(int containerId, VaultContents contents, int capacity, boolean locked, List<ItemStack> categories) implements CustomPacketPayload {
        public static final Type<Contents> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_contents"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Contents> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Contents::containerId,
                VaultContents.STREAM_CODEC, Contents::contents,
                ByteBufCodecs.VAR_INT, Contents::capacity,
                ByteBufCodecs.BOOL, Contents::locked,
                ItemStack.OPTIONAL_LIST_STREAM_CODEC, Contents::categories,
                Contents::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Click(int containerId, ItemStack item, int action) implements CustomPacketPayload {
        public static final Type<Click> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_click"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Click> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Click::containerId,
                ItemStack.OPTIONAL_STREAM_CODEC, Click::item,
                ByteBufCodecs.VAR_INT, Click::action,
                Click::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record OpenWorn() implements CustomPacketPayload {
        public static final Type<OpenWorn> TYPE = new Type<>(SimulatedHosesMod.asResource("open_port_a_vault"));
        public static final StreamCodec<RegistryFriendlyByteBuf, OpenWorn> CODEC = StreamCodec.unit(new OpenWorn());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record WornHatch(int entityId) implements CustomPacketPayload {
        public static final Type<WornHatch> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_worn_hatch"));
        public static final StreamCodec<RegistryFriendlyByteBuf, WornHatch> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, WornHatch::entityId,
                WornHatch::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Select(int slot, int index) implements CustomPacketPayload {
        public static final Type<Select> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_select"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Select> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Select::slot,
                ByteBufCodecs.VAR_INT, Select::index,
                Select::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Equip(BlockPos pos) implements CustomPacketPayload {
        public static final Type<Equip> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_equip"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Equip> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Equip::pos,
                Equip::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record PressSound(double x, double y, double z) implements CustomPacketPayload {
        public static final Type<PressSound> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_press_sound"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PressSound> CODEC = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, PressSound::x,
                ByteBufCodecs.DOUBLE, PressSound::y,
                ByteBufCodecs.DOUBLE, PressSound::z,
                PressSound::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record FurnaceSound(double x, double y, double z, int station) implements CustomPacketPayload {
        public static final int FURNACE = 0;
        public static final int SMOKER = 1;
        public static final int BLAST_FURNACE = 2;
        public static final Type<FurnaceSound> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_furnace_sound"));
        public static final StreamCodec<RegistryFriendlyByteBuf, FurnaceSound> CODEC = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, FurnaceSound::x,
                ByteBufCodecs.DOUBLE, FurnaceSound::y,
                ByteBufCodecs.DOUBLE, FurnaceSound::z,
                ByteBufCodecs.VAR_INT, FurnaceSound::station,
                FurnaceSound::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record WornOpen(int entityId, boolean open) implements CustomPacketPayload {
        public static final Type<WornOpen> TYPE = new Type<>(SimulatedHosesMod.asResource("port_a_vault_worn_open"));
        public static final StreamCodec<RegistryFriendlyByteBuf, WornOpen> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, WornOpen::entityId,
                ByteBufCodecs.BOOL, WornOpen::open,
                WornOpen::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private PortAVaultPackets() {
    }
}
