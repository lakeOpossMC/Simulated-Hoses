package edn.lakeopossmc.simulatedhoses.mixin;

import com.google.common.collect.Multimap;
import com.simibubi.create.content.logistics.packager.IdentifiedInventory;
import com.simibubi.create.content.logistics.packager.InventorySummary;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.content.logistics.packager.PackagingRequest;
import com.simibubi.create.content.logistics.packagerLink.LogisticsManager;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultListening;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

// * Vaults answering requests
@Mixin(value = LogisticsManager.class, remap = false)
public abstract class MixinLogisticsManager {
    @Inject(method = "createSummaryOfNetwork", at = @At("RETURN"))
    private static void simulatedhoses$vaultSummary(final UUID freqId, final CallbackInfoReturnable<InventorySummary> cir) {
        VaultListening.addStock(freqId, cir.getReturnValue());
    }

    @Inject(method = "getStockOf", at = @At("RETURN"), cancellable = true)
    private static void simulatedhoses$vaultStock(final UUID freqId, final ItemStack stack, final IdentifiedInventory ignoredHandler,
                                                  final CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(cir.getReturnValue() + VaultListening.stockOf(freqId, stack));
    }

    @Inject(method = "findPackagersForRequest", at = @At("RETURN"))
    private static void simulatedhoses$vaultPlan(final UUID freqId, final PackageOrderWithCrafts order, final IdentifiedInventory ignoredHandler,
                                                 final String address, final CallbackInfoReturnable<Multimap<PackagerBlockEntity, PackagingRequest>> cir) {
        VaultListening.plan(freqId, order, address, cir.getReturnValue());
    }

    @Inject(method = "performPackageRequests", at = @At("HEAD"))
    private static void simulatedhoses$vaultShip(final Multimap<PackagerBlockEntity, PackagingRequest> requests, final CallbackInfo ci) {
        VaultListening.ship(requests);
    }
}
