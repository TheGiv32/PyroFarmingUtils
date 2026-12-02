package org.potatodesigns.pyrofarmingutils;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.potatodesigns.pyrofarmingutils.command.WateringCanCommand;
import org.potatodesigns.pyrofarmingutils.configuration.GeneralConfiguration;
import org.potatodesigns.pyrofarmingutils.configuration.ModuleConfigurationValidator;
import org.potatodesigns.pyrofarmingutils.configuration.ValidationReport;
import org.potatodesigns.pyrofarmingutils.integration.ItemsAdderIconResolver;
import org.potatodesigns.pyrofarmingutils.integration.PyroFarming132Adapter;
import org.potatodesigns.pyrofarmingutils.integration.PluginVersion;
import org.potatodesigns.pyrofarmingutils.listener.ItemsAdderBootstrapListener;
import org.potatodesigns.pyrofarmingutils.message.MessageService;
import org.potatodesigns.pyrofarmingutils.module.BushReplacementsModule;
import org.potatodesigns.pyrofarmingutils.module.MenuIconsModule;
import org.potatodesigns.pyrofarmingutils.module.WateringCansModule;

public class PyroFarmingUtilsPlugin extends JavaPlugin {
    private final AtomicBoolean activationQueued = new AtomicBoolean();
    private final Set<String> loggedProblems = new java.util.HashSet<>();
    private MessageService messages;
    private GeneralConfiguration generalConfiguration;
    private WateringCansModule wateringCansModule;
    private BushReplacementsModule bushReplacementsModule;
    private MenuIconsModule menuIconsModule;
    private ItemsAdderBootstrapListener itemsAdderBootstrapListener;
    private BukkitTask activationTask;

    @Override
    public void onEnable() {
        try {
            prepareDataFiles();
        } catch (IOException | RuntimeException exception) {
            getLogger().severe("Could not prepare plugin configuration files: " + errorDescription(exception));
        }
        messages = MessageService.load(this, "en", getLogger()::warning);
        registerAdministrativeCommand();
        applyConfiguration();
    }

    @Override
    public void onDisable() {
        closeModules();
        unregisterItemsAdderBootstrap();
        if (activationTask != null) {
            activationTask.cancel();
            activationTask = null;
        }
    }

    public void onItemsAdderLoaded() {
        if (!activationQueued.compareAndSet(false, true)) {
            return;
        }
        Runnable activate = () -> {
            activationQueued.set(false);
            activationTask = null;
            applyConfiguration();
        };
        if (Bukkit.isPrimaryThread()) {
            activate.run();
        } else {
            activationTask = getServer().getScheduler().runTask(this, activate);
        }
    }

    private void registerAdministrativeCommand() {
        WateringCanCommand command = new WateringCanCommand(
                () -> wateringCansModule == null ? null : wateringCansModule::createCommandItem,
                () -> wateringCansModule == null ? List.of() : wateringCansModule.typeIds(),
                () -> messages,
                this::reloadConfiguration);
        registerCommand(WateringCanCommand.LABEL, "PyroFarmingUtils administrative commands",
                WateringCanCommand.ALIASES, command);
    }

    private void reloadConfiguration(CommandSender sender) {
        if (!Bukkit.isPrimaryThread()) {
            getServer().getScheduler().runTask(this, () -> reloadConfiguration(sender));
            return;
        }
        ApplyResult result = applyConfiguration();
        if (!result.accepted()) {
            messages.send(sender, "command.reload-error");
        } else if (result.problemCount() > 0) {
            messages.send(sender, "command.reload-warnings", "count", Integer.toString(result.problemCount()));
        } else {
            messages.send(sender, "command.reload-success");
        }
    }

    private ApplyResult applyConfiguration() {
        ValidationReport report = new ValidationReport();
        YamlConfiguration generalFile;
        try {
            generalFile = loadYaml("config.yml");
        } catch (IOException | InvalidConfigurationException exception) {
            report.error("config.yml: could not be loaded as valid YAML: " + errorDescription(exception));
            logReport(report);
            return new ApplyResult(false, report.allProblems().size());
        }

        GeneralConfiguration.LoadResult generalResult = GeneralConfiguration.load(generalFile);
        report.addErrors(generalResult.errors());
        report.addWarnings(generalResult.warnings());
        if (!generalResult.valid()) {
            logReport(report);
            return new ApplyResult(false, report.allProblems().size());
        }
        GeneralConfiguration candidateGeneral = generalResult.configuration();
        MessageService candidateMessages = MessageService.load(this, candidateGeneral.language(), report::warning);

        YamlConfiguration wateringFile = null;
        YamlConfiguration bushFile = null;
        YamlConfiguration menuFile = null;
        boolean wateringValid = !candidateGeneral.isModuleEnabled("watering-cans");
        boolean bushValid = !candidateGeneral.isModuleEnabled("bush-replacements");
        boolean menuValid = !candidateGeneral.isModuleEnabled("menu-icons");

        if (candidateGeneral.isModuleEnabled("watering-cans")) {
            wateringFile = loadModule("watering-cans", report);
            wateringValid = wateringFile != null;
            if (wateringValid) {
                List<String> problems = ModuleConfigurationValidator.wateringCans(wateringFile);
                report.addErrors(problems);
                wateringValid = problems.isEmpty();
            }
        }
        if (candidateGeneral.isModuleEnabled("bush-replacements")) {
            bushFile = loadModule("bush-replacements", report);
            bushValid = bushFile != null;
            if (bushValid) {
                List<String> problems = ModuleConfigurationValidator.bushReplacements(bushFile);
                report.addErrors(problems);
                bushValid = problems.isEmpty();
            }
        }
        if (candidateGeneral.isModuleEnabled("menu-icons")) {
            menuFile = loadModule("menu-icons", report);
            menuValid = menuFile != null;
            if (menuValid) {
                List<String> problems = ModuleConfigurationValidator.menuIcons(menuFile);
                report.addErrors(problems);
                menuValid = problems.isEmpty();
            }
        }

        boolean bushFeatureEnabled = bushValid && bushFile != null
                && Boolean.TRUE.equals(bushFile.getConfigurationSection("fruit-replacement").get("enabled"));
        boolean needsFarming = candidateGeneral.isModuleEnabled("watering-cans") && wateringValid
                || candidateGeneral.isModuleEnabled("bush-replacements") && bushFeatureEnabled;
        PyroFarming132Adapter farming = needsFarming ? createFarmingAdapter(report) : null;

        WateringCansModule candidateWatering = null;
        if (candidateGeneral.isModuleEnabled("watering-cans") && wateringValid) {
            try {
                requireItemsAdderForWatering();
                candidateWatering = WateringCansModule.prepare(this,
                        wateringFile.getConfigurationSection("watering-cans"), farming, candidateMessages,
                        report::warning);
            } catch (RuntimeException | LinkageError exception) {
                report.warning("modules/watering-cans.yml: watering-cans module is unavailable: "
                        + errorDescription(exception));
            }
        }

        BushReplacementsModule candidateBush = null;
        if (candidateGeneral.isModuleEnabled("bush-replacements") && bushValid) {
            try {
                candidateBush = BushReplacementsModule.prepare(this,
                        bushFile.getConfigurationSection("fruit-replacement"), farming);
            } catch (RuntimeException | LinkageError exception) {
                report.warning("modules/bush-replacements.yml: bush-replacements module is unavailable: "
                        + errorDescription(exception));
            }
        }

        MenuIconsModule candidateMenu = null;
        if (candidateGeneral.isModuleEnabled("menu-icons") && menuValid) {
            try {
                candidateMenu = MenuIconsModule.prepare(this,
                        menuFile.getConfigurationSection("menu-icons"), report::warning);
            } catch (RuntimeException | LinkageError exception) {
                report.warning("modules/menu-icons.yml: menu-icons module is unavailable: "
                        + errorDescription(exception));
            }
        }

        messages = candidateMessages;
        generalConfiguration = candidateGeneral;
        boolean waterInstalled = installWateringModule(candidateWatering,
                candidateGeneral.isModuleEnabled("watering-cans"), wateringValid, report);
        installBushModule(candidateBush, candidateGeneral.isModuleEnabled("bush-replacements"), bushValid, report);
        installMenuModule(candidateMenu, candidateGeneral.isModuleEnabled("menu-icons"), menuValid, report);
        if (wateringCansModule != null && !waterInstalled) {
            wateringCansModule.updateMessages(candidateMessages);
        }
        updateItemsAdderBootstrap(wateringValid, menuValid, report);
        logReport(report);
        return new ApplyResult(true, report.allProblems().size());
    }

    private YamlConfiguration loadModule(String moduleName, ValidationReport report) {
        String path = "modules/" + moduleName + ".yml";
        try {
            return loadYaml(path);
        } catch (IOException | InvalidConfigurationException exception) {
            report.error(path + ": could not be loaded as valid YAML: " + errorDescription(exception));
            return null;
        }
    }

    private YamlConfiguration loadYaml(String relativePath) throws IOException, InvalidConfigurationException {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.load(new File(getDataFolder(), relativePath));
        return configuration;
    }

    private PyroFarming132Adapter createFarmingAdapter(ValidationReport report) {
        Plugin farming = getServer().getPluginManager().getPlugin("PyroFarming");
        Plugin pyroLib = getServer().getPluginManager().getPlugin("PyroLib");
        if (farming == null || !farming.isEnabled() || pyroLib == null || !pyroLib.isEnabled()) {
            report.warning("PyroFarming and PyroLib must both be enabled for watering cans and active bush replacements.");
            return null;
        }
        if (!farming.getDescription().getVersion().equals("1.3.2")
                || !pyroLib.getDescription().getVersion().equals("1.6.0")) {
            report.warning("PyroFarming 1.3.2 and PyroLib 1.6.0 are required for watering cans and active bush replacements.");
            return null;
        }
        try {
            return new PyroFarming132Adapter(farming, pyroLib);
        } catch (RuntimeException | LinkageError exception) {
            report.warning("PyroFarming integration is unavailable: " + errorDescription(exception));
            return null;
        }
    }

    private void requireItemsAdderForWatering() {
        Plugin itemsAdder = getServer().getPluginManager().getPlugin("ItemsAdder");
        if (itemsAdder == null || !itemsAdder.isEnabled()) {
            throw new IllegalStateException("ItemsAdder 4.0.18 or newer is required by watering cans.");
        }
        if (!PluginVersion.isAtLeast(itemsAdder.getDescription().getVersion(), 4, 0, 18)) {
            throw new IllegalStateException("ItemsAdder " + itemsAdder.getDescription().getVersion()
                    + " is incompatible; version 4.0.18 or newer is required.");
        }
    }

    private boolean installWateringModule(WateringCansModule candidate, boolean enabled,
                                          boolean configurationValid, ValidationReport report) {
        if (!enabled) {
            close(wateringCansModule);
            wateringCansModule = null;
            return false;
        }
        if (!configurationValid || candidate == null) {
            report.warning("watering-cans module was not replaced; the previous working instance is retained when available.");
            return false;
        }
        try {
            candidate.start();
            WateringCansModule previous = wateringCansModule;
            wateringCansModule = candidate;
            close(previous);
            return true;
        } catch (RuntimeException | LinkageError exception) {
            close(candidate);
            report.warning("watering-cans module could not start; the previous working instance is retained when available: "
                    + errorDescription(exception));
            return false;
        }
    }

    private void installBushModule(BushReplacementsModule candidate, boolean enabled,
                                   boolean configurationValid, ValidationReport report) {
        if (!enabled) {
            close(bushReplacementsModule);
            bushReplacementsModule = null;
            return;
        }
        if (!configurationValid || candidate == null) {
            report.warning("bush-replacements module was not replaced; the previous working instance is retained when available.");
            return;
        }
        try {
            candidate.start();
            BushReplacementsModule previous = bushReplacementsModule;
            bushReplacementsModule = candidate;
            close(previous);
        } catch (RuntimeException | LinkageError exception) {
            close(candidate);
            report.warning("bush-replacements module could not start; the previous working instance is retained when available: "
                    + errorDescription(exception));
        }
    }

    private void installMenuModule(MenuIconsModule candidate, boolean enabled,
                                   boolean configurationValid, ValidationReport report) {
        if (!enabled) {
            close(menuIconsModule);
            menuIconsModule = null;
            return;
        }
        if (!configurationValid || candidate == null) {
            report.warning("menu-icons module was not replaced; the previous working instance is retained when available.");
            return;
        }
        try {
            candidate.start();
            MenuIconsModule previous = menuIconsModule;
            menuIconsModule = candidate;
            close(previous);
        } catch (RuntimeException | LinkageError exception) {
            close(candidate);
            report.warning("menu-icons module could not start; the previous working instance is retained when available: "
                    + errorDescription(exception));
        }
    }

    private void updateItemsAdderBootstrap(boolean wateringConfigurationValid, boolean menuConfigurationValid,
                                           ValidationReport report) {
        boolean needsItemsAdder = generalConfiguration.isModuleEnabled("watering-cans")
                && wateringConfigurationValid;
        if (generalConfiguration.isModuleEnabled("menu-icons") && menuConfigurationValid
                && menuIconsModule != null && menuIconsModule.configuration().requiresItemsAdder()) {
            needsItemsAdder = true;
        }
        Plugin itemsAdder = getServer().getPluginManager().getPlugin("ItemsAdder");
        if (!needsItemsAdder || itemsAdder == null || !itemsAdder.isEnabled()) {
            unregisterItemsAdderBootstrap();
            return;
        }
        if (!PluginVersion.isAtLeast(itemsAdder.getDescription().getVersion(), 4, 0, 18)) {
            report.warning("ItemsAdder " + itemsAdder.getDescription().getVersion()
                    + " is incompatible; version 4.0.18 or newer is required.");
            unregisterItemsAdderBootstrap();
            return;
        }
        boolean ready;
        try {
            ready = ItemsAdderIconResolver.isReady();
        } catch (LinkageError error) {
            report.warning("ItemsAdder's load API is unavailable: " + errorDescription(error));
            ready = false;
        }
        if (ready) {
            unregisterItemsAdderBootstrap();
        } else if (itemsAdderBootstrapListener == null) {
            itemsAdderBootstrapListener = new ItemsAdderBootstrapListener(this);
            getServer().getPluginManager().registerEvents(itemsAdderBootstrapListener, this);
        }
    }

    private void unregisterItemsAdderBootstrap() {
        if (itemsAdderBootstrapListener != null) {
            HandlerList.unregisterAll(itemsAdderBootstrapListener);
            itemsAdderBootstrapListener = null;
        }
    }

    private void prepareDataFiles() throws IOException {
        Files.createDirectories(getDataFolder().toPath().resolve("modules"));
        Files.createDirectories(getDataFolder().toPath().resolve("languages"));
        for (String resource : List.of("config.yml", "modules/watering-cans.yml", "modules/bush-replacements.yml",
                "modules/menu-icons.yml", "languages/en.yml", "languages/es.yml")) {
            File target = new File(getDataFolder(), resource);
            if (!target.exists()) {
                saveResource(resource, false);
            }
        }
    }

    private void closeModules() {
        close(wateringCansModule);
        close(bushReplacementsModule);
        close(menuIconsModule);
        wateringCansModule = null;
        bushReplacementsModule = null;
        menuIconsModule = null;
    }

    private void close(AutoCloseable module) {
        if (module == null) {
            return;
        }
        try {
            module.close();
        } catch (Exception exception) {
            getLogger().warning("Could not stop a module cleanly: " + errorDescription(exception));
        }
    }

    private void logReport(ValidationReport report) {
        List<String> newProblems = new ArrayList<>();
        for (String error : report.errors()) {
            if (loggedProblems.add(error)) {
                newProblems.add("ERROR: " + error);
            }
        }
        for (String warning : report.warnings()) {
            if (loggedProblems.add(warning)) {
                newProblems.add("WARNING: " + warning);
            }
        }
        if (newProblems.isEmpty()) {
            return;
        }
        getLogger().warning("Configuration validation found " + newProblems.size() + " problem(s):");
        newProblems.forEach(problem -> getLogger().warning("- " + problem));
    }

    private static String errorDescription(Throwable exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }

    private record ApplyResult(boolean accepted, int problemCount) {
    }
}