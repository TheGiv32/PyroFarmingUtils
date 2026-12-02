package org.potatodesigns.pyrofarmingutils.configuration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;

public record GeneralConfiguration(String language, Map<String, Boolean> modules) {
    public static final List<String> MODULE_NAMES = List.of("watering-cans", "bush-replacements", "menu-icons");

    public GeneralConfiguration {
        modules = Map.copyOf(modules);
    }

    public boolean isModuleEnabled(String name) {
        return Boolean.TRUE.equals(modules.get(name));
    }

    public static LoadResult load(ConfigurationSection root) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        if (root == null) {
            return new LoadResult(null, List.of("config.yml: document root must be a mapping."), List.of());
        }

        Object languageValue = root.get("lang");
        String language = "en";
        if (languageValue instanceof String configuredLanguage
                && (configuredLanguage.equals("en") || configuredLanguage.equals("es"))) {
            language = configuredLanguage;
        } else if (languageValue == null) {
            warnings.add("config.yml: lang is missing; English will be used.");
        } else {
            warnings.add("config.yml: lang must be 'en' or 'es'; English will be used.");
        }

        ConfigurationSection moduleSection = root.getConfigurationSection("modules");
        if (moduleSection == null) {
            errors.add("config.yml: modules must be a section.");
            return new LoadResult(null, errors, warnings);
        }
        Map<String, Boolean> modules = new LinkedHashMap<>();
        for (String moduleName : MODULE_NAMES) {
            Object value = moduleSection.get(moduleName);
            if (!(value instanceof Boolean enabled)) {
                errors.add("config.yml: modules." + moduleName + " must be true or false.");
            } else {
                modules.put(moduleName, enabled);
            }
        }
        for (String configured : moduleSection.getKeys(false)) {
            if (!MODULE_NAMES.contains(configured)) {
                warnings.add("config.yml: modules." + configured + " is unknown and will be ignored.");
            }
        }
        if (!errors.isEmpty()) {
            return new LoadResult(null, errors, warnings);
        }
        return new LoadResult(new GeneralConfiguration(language, modules), errors, warnings);
    }

    public record LoadResult(GeneralConfiguration configuration, List<String> errors, List<String> warnings) {
        public LoadResult {
            errors = List.copyOf(errors);
            warnings = List.copyOf(warnings);
        }

        public boolean valid() {
            return errors.isEmpty() && configuration != null;
        }
    }
}