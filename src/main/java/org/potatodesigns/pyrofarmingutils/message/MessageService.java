package org.potatodesigns.pyrofarmingutils.message;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class MessageService {
    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    private static final MiniMessage STRICT_MINI_MESSAGE = MiniMessage.builder().strict(true).build();
    private static final List<String> REQUIRED_KEYS = List.of(
            "interactions.collect-water.success",
            "interactions.collect-water.full-can",
            "interactions.water-station.empty-can",
            "interactions.water-station.full-station",
            "interactions.water-station.success",
            "interactions.single-item.stacked-can",
            "command.no-permission",
            "command.usage",
            "command.player-not-found",
            "command.invalid-type",
            "command.give-success",
            "command.watering-module-unavailable",
            "command.reload-success",
            "command.reload-warnings",
            "command.reload-error");
    private final ConfigurationSection selectedMessages;
    private final ConfigurationSection englishMessages;
    private final ConfigurationSection bundledEnglishMessages;

    public MessageService(ConfigurationSection selectedMessages, ConfigurationSection englishMessages,
                          ConfigurationSection bundledEnglishMessages) {
        this.selectedMessages = selectedMessages;
        this.englishMessages = englishMessages;
        this.bundledEnglishMessages = bundledEnglishMessages;
    }

    public MessageService(ConfigurationSection selectedMessages, ConfigurationSection englishMessages) {
        this(selectedMessages, englishMessages, englishMessages);
    }

    public MessageService(ConfigurationSection messages) {
        this(messages, messages, messages);
    }

    public static MessageService load(JavaPlugin plugin, String language, Consumer<String> warning) {
        YamlConfiguration bundledEnglish = loadBundledEnglish(plugin, warning);
        ConfigurationSection bundledMessages = bundledEnglish.getConfigurationSection("messages");
        YamlConfiguration english = loadLanguageFile(plugin, "en", warning);
        ConfigurationSection englishMessages = english == null
                ? bundledMessages : english.getConfigurationSection("messages");
        if (englishMessages == null) {
            warning.accept("languages/en.yml: required messages section is missing; bundled English messages will be used.");
            englishMessages = bundledMessages;
        }

        String languageCode = language == null ? "" : language.toLowerCase(java.util.Locale.ROOT);
        if (!languageCode.equals("en") && !languageCode.equals("es")) {
            warning.accept("config.yml: lang must be 'en' or 'es'; English will be used.");
            languageCode = "en";
        }

        YamlConfiguration selected = languageCode.equals("en") ? english : loadLanguageFile(plugin, languageCode, warning);
        ConfigurationSection selectedMessages = selected == null
                ? null : selected.getConfigurationSection("messages");
        if (languageCode.equals("es") && selectedMessages == null) {
            warning.accept("languages/es.yml: messages section is unavailable; English will be used.");
            selectedMessages = englishMessages;
        }

        for (String issue : validateLanguage("languages/en.yml", englishMessages, bundledMessages)) {
            warning.accept(issue);
        }
        if (languageCode.equals("es") && selectedMessages != null) {
            for (String issue : validateLanguage("languages/es.yml", selectedMessages, englishMessages)) {
                warning.accept(issue);
            }
        }
        return new MessageService(selectedMessages, englishMessages, bundledMessages);
    }

    public boolean isEnabled(String key) {
        String[] parts = key.split("\\.");
        for (int end = 1; end <= parts.length; end++) {
            String path = String.join(".", java.util.Arrays.copyOf(parts, end));
            Boolean selectedEnabled = enabledValue(selectedMessages, path);
            Boolean englishEnabled = enabledValue(englishMessages, path);
            Boolean bundledEnabled = enabledValue(bundledEnglishMessages, path);
            Boolean effectiveEnabled = selectedEnabled != null ? selectedEnabled
                    : englishEnabled != null ? englishEnabled : bundledEnabled;
            if (Boolean.FALSE.equals(effectiveEnabled)) {
                return false;
            }
        }
        return true;
    }

    public void send(CommandSender recipient, String key, String... replacements) {
        if (!isEnabled(key)) {
            return;
        }

        String text = value(selectedMessages, key, "text", null);
        if (text != null && !isValidMessage(text)) {
            text = null;
        }
        if (text == null) {
            text = value(englishMessages, key, "text", null);
        }
        if (text != null && !isValidMessage(text)) {
            text = null;
        }
        if (text == null) {
            text = value(bundledEnglishMessages, key, "text", "");
        }
        if (text.isBlank()) {
            return;
        }
        TagResolver[] placeholders = new TagResolver[replacements.length / 2];
        for (int index = 0; index + 1 < replacements.length; index += 2) {
            placeholders[index / 2] = Placeholder.unparsed(replacements[index], replacements[index + 1]);
        }
        var message = MINI_MESSAGE.deserialize(text, placeholders);
        boolean actionbar = booleanValue(selectedMessages, key, "actionbar",
                booleanValue(englishMessages, key, "actionbar",
                        booleanValue(bundledEnglishMessages, key, "actionbar", false)));
        if (actionbar) {
            recipient.sendActionBar(message);
        } else {
            recipient.sendMessage(message);
        }
    }

    public static List<String> validateLanguage(String path, ConfigurationSection messages,
                                                ConfigurationSection reference) {
        List<String> problems = new ArrayList<>();
        for (String key : REQUIRED_KEYS) {
            ConfigurationSection message = child(messages, key);
            if (message == null || !(message.get("text") instanceof String text) || text.isBlank()) {
                problems.add(path + ": messages." + key + ".text is required and must be non-empty text.");
                continue;
            }
            if (message.contains("enabled") && !(message.get("enabled") instanceof Boolean)) {
                problems.add(path + ": messages." + key + ".enabled must be true or false.");
            }
            if (message.contains("actionbar") && !(message.get("actionbar") instanceof Boolean)) {
                problems.add(path + ": messages." + key + ".actionbar must be true or false.");
            }
            try {
                STRICT_MINI_MESSAGE.deserialize(text,
                        Placeholder.unparsed("charges", "0"),
                        Placeholder.unparsed("capacity", "0"),
                        Placeholder.unparsed("water", "0"),
                        Placeholder.unparsed("label", "pyrofarmingutils"),
                        Placeholder.unparsed("player", "player"),
                        Placeholder.unparsed("type", "basic"),
                        Placeholder.unparsed("target", "player"),
                        Placeholder.unparsed("count", "0"));
            } catch (RuntimeException exception) {
                problems.add(path + ": messages." + key + ".text contains invalid MiniMessage syntax.");
            }
        }
        List<String> expectedKeys = messageKeys(reference);
        List<String> actualKeys = messageKeys(messages);
        for (String key : expectedKeys) {
            if (!actualKeys.contains(key)) {
                problems.add(path + ": messages." + key + " is missing; the English translation will be used.");
            }
        }
        for (String key : actualKeys) {
            if (!expectedKeys.contains(key)) {
                problems.add(path + ": messages." + key + " is not a supported translation key.");
            }
        }
        return List.copyOf(problems);
    }

    private static Boolean enabledValue(ConfigurationSection messages, String key) {
        ConfigurationSection section = child(messages, key);
        Object value = section == null ? null : section.get("enabled");
        return value instanceof Boolean enabled ? enabled : null;
    }

    private static String value(ConfigurationSection messages, String key, String property, String fallback) {
        ConfigurationSection section = child(messages, key);
        Object value = section == null ? null : section.get(property);
        return value instanceof String text ? text : fallback;
    }

    private static boolean booleanValue(ConfigurationSection messages, String key, String property,
                                        boolean fallback) {
        ConfigurationSection section = child(messages, key);
        Object value = section == null ? null : section.get(property);
        return value instanceof Boolean configured ? configured : fallback;
    }

    private static ConfigurationSection child(ConfigurationSection root, String path) {
        return root == null ? null : root.getConfigurationSection(path);
    }

    private static boolean isValidMessage(String text) {
        try {
            STRICT_MINI_MESSAGE.deserialize(text,
                    Placeholder.unparsed("charges", "0"),
                    Placeholder.unparsed("capacity", "0"),
                    Placeholder.unparsed("water", "0"),
                    Placeholder.unparsed("label", "pyrofarmingutils"),
                    Placeholder.unparsed("player", "player"),
                    Placeholder.unparsed("type", "basic"),
                    Placeholder.unparsed("target", "player"),
                    Placeholder.unparsed("count", "0"));
            return true;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private static YamlConfiguration loadLanguageFile(JavaPlugin plugin, String language,
                                                      Consumer<String> warning) {
        File file = new File(plugin.getDataFolder(), "languages/" + language + ".yml");
        YamlConfiguration configuration = new YamlConfiguration();
        try {
            configuration.load(file);
            return configuration;
        } catch (IOException | InvalidConfigurationException exception) {
            warning.accept("languages/" + language + ".yml: could not be loaded; English fallback will be used.");
            return null;
        }
    }

    private static YamlConfiguration loadBundledEnglish(JavaPlugin plugin, Consumer<String> warning) {
        YamlConfiguration configuration = new YamlConfiguration();
        InputStream input = plugin.getResource("languages/en.yml");
        if (input == null) {
            warning.accept("Bundled English language resource is missing.");
            return configuration;
        }
        try (InputStreamReader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            configuration.loadFromString(readAll(reader));
        } catch (IOException | InvalidConfigurationException exception) {
            warning.accept("Bundled languages/en.yml could not be parsed; messages may be unavailable.");
        }
        return configuration;
    }

    private static String readAll(InputStreamReader reader) throws IOException {
        StringBuilder text = new StringBuilder();
        char[] buffer = new char[2048];
        int read;
        while ((read = reader.read(buffer)) != -1) {
            text.append(buffer, 0, read);
        }
        return text.toString();
    }

    private static List<String> messageKeys(ConfigurationSection messages) {
        List<String> keys = new ArrayList<>();
        collectMessageKeys(messages, "", keys);
        return List.copyOf(keys);
    }

    private static void collectMessageKeys(ConfigurationSection section, String prefix, List<String> keys) {
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            ConfigurationSection child = section.getConfigurationSection(key);
            String path = prefix.isEmpty() ? key : prefix + "." + key;
            if (child != null) {
                if (child.contains("text")) {
                    keys.add(path);
                } else {
                    collectMessageKeys(child, path, keys);
                }
            }
        }
    }
}