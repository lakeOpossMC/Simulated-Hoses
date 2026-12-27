package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;

// --- PORT-A-VAULT SCREEN CHOICES --- //
public final class PortAVaultUiState {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Path FILE = FMLPaths.GAMEDIR.get().resolve("simulatedhoses_screen.properties");
    private static final String LOGISTICS_PAGE = "logisticsPage";
    private static final String SETTINGS_OPEN = "settingsOpen.";
    private static boolean loaded;
    private static int logisticsPage;
    private static final Set<String> SETTINGS_SHOWN = new HashSet<>();

    private PortAVaultUiState() {
    }

    public static int logisticsPage() {
        load();
        return logisticsPage;
    }

    public static void setLogisticsPage(final int page) {
        load();
        if (logisticsPage != page) {
            logisticsPage = page;
            save();
        }
    }

    public static boolean settingsOpen(final String panel) {
        load();
        return SETTINGS_SHOWN.contains(panel);
    }

    public static void setSettingsOpen(final String panel, final boolean open) {
        load();
        if (open ? SETTINGS_SHOWN.add(panel) : SETTINGS_SHOWN.remove(panel)) {
            save();
        }
    }

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        if (!Files.exists(FILE)) {
            return;
        }
        final Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(FILE)) {
            properties.load(reader);
        } catch (final IOException exception) {
            LOGGER.warn("Couldn't read {}", FILE, exception);
        }
        try {
            logisticsPage = Math.floorMod(Integer.parseInt(properties.getProperty(LOGISTICS_PAGE, "0")), 3);
        } catch (final NumberFormatException ignored) {
            logisticsPage = 0;
        }
        for (final String name : properties.stringPropertyNames()) {
            if (name.startsWith(SETTINGS_OPEN) && Boolean.parseBoolean(properties.getProperty(name))) {
                SETTINGS_SHOWN.add(name.substring(SETTINGS_OPEN.length()));
            }
        }
    }

    private static void save() {
        final Properties properties = new Properties();
        properties.setProperty(LOGISTICS_PAGE, Integer.toString(logisticsPage));
        for (final String panel : SETTINGS_SHOWN) {
            properties.setProperty(SETTINGS_OPEN + panel, "true");
        }
        try (Writer writer = Files.newBufferedWriter(FILE)) {
            properties.store(writer, "Simulated Hoses: Port-a-Vault screen choices");
        } catch (final IOException exception) {
            LOGGER.warn("Couldn't save {}", FILE, exception);
        }
    }
}
