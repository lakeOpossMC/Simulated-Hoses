package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

import com.simibubi.create.compat.Mods;
import com.simibubi.create.content.logistics.stockTicker.StockKeeperRequestScreen.SearchSyncMode;
import com.simibubi.create.infrastructure.config.AllConfigs;
import org.jetbrains.annotations.Nullable;

// --- SEARCH SYNC WITH JEI --- //
final class RecipeViewerSearch {
    private RecipeViewerSearch() {
    }

    static boolean available() {
        return Mods.JEI.isLoaded() && runtime() != null;
    }

    static SearchSyncMode mode() {
        return AllConfigs.client().syncRecipeViewerSearch.get();
    }

    static boolean hasFocus() {
        final Object overlay = call(runtime(), "getIngredientListOverlay");
        return call(overlay, "hasKeyboardFocus") instanceof final Boolean focused && focused;
    }

    static String filterText() {
        return call(call(runtime(), "getIngredientFilter"), "getFilterText") instanceof final String text ? text : "";
    }

    static void setFilterText(final String text) {
        final Object filter = call(runtime(), "getIngredientFilter");
        if (filter == null) {
            return;
        }
        try {
            filter.getClass().getMethod("setFilterText", String.class).invoke(filter, text);
        } catch (final ReflectiveOperationException | RuntimeException ignored) {
        }
    }

    private static @Nullable Object runtime() {
        try {
            return Class.forName("com.simibubi.create.compat.jei.CreateJEI").getField("runtime").get(null);
        } catch (final ReflectiveOperationException | LinkageError | RuntimeException e) {
            return null;
        }
    }

    private static @Nullable Object call(@Nullable final Object target, final String method) {
        if (target == null) {
            return null;
        }
        try {
            return target.getClass().getMethod(method).invoke(target);
        } catch (final ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }
}
