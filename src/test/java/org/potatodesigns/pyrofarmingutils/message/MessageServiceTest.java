package org.potatodesigns.pyrofarmingutils.message;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class MessageServiceTest {
    private static final List<String> MESSAGE_KEYS = List.of(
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

    @Test
    void everyConfiguredPlayerMessageIsEnabledByDefault() {
        ConfigurationSection defaults = defaultMessages();
        MessageService messages = new MessageService(defaults);

        for (String key : MESSAGE_KEYS) {
            ConfigurationSection message = defaults.getConfigurationSection(key);
            assertNotNull(message, key);
            assertFalse(message.getString("text", "").isBlank(), key);
            assertTrue(messages.isEnabled(key), key);
        }
    }

    @Test
    void disablingOneMessageDoesNotDisableOtherMessages() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("interactions.collect-water.success.enabled", false);
        yaml.set("interactions.collect-water.full-can.enabled", true);
        MessageService messages = new MessageService(yaml);

        assertFalse(messages.isEnabled("interactions.collect-water.success"));
        assertTrue(messages.isEnabled("interactions.collect-water.full-can"));
        assertTrue(messages.isEnabled("command.usage"));
    }

    @Test
    void disablingAGroupDisablesItsMessagesWithoutAffectingOtherGroups() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("interactions.water-station.enabled", false);
        MessageService messages = new MessageService(yaml);

        assertFalse(messages.isEnabled("interactions.water-station.empty-can"));
        assertFalse(messages.isEnabled("interactions.water-station.success"));
        assertTrue(messages.isEnabled("interactions.collect-water.success"));
        assertTrue(messages.isEnabled("command.usage"));
    }

    @Test
    void missingEnabledOptionDefaultsToEnabled() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.createSection("interactions.collect-water.success");

        assertTrue(new MessageService(yaml).isEnabled("interactions.collect-water.success"));
    }

    @Test
    void rebuiltMessageServiceUsesReloadedVisibilitySettings() {
        YamlConfiguration previous = new YamlConfiguration();
        previous.set("command.reload-success.enabled", true);
        previous.set("command.reload-error.enabled", true);
        MessageService previousMessages = new MessageService(previous);

        YamlConfiguration reloaded = new YamlConfiguration();
        reloaded.set("command.reload-success.enabled", false);
        reloaded.set("command.reload-error.enabled", true);
        MessageService reloadedMessages = new MessageService(reloaded);

        assertTrue(previousMessages.isEnabled("command.reload-success"));
        assertFalse(reloadedMessages.isEnabled("command.reload-success"));
        assertTrue(reloadedMessages.isEnabled("command.reload-error"));
    }

    @Test
    void actionBarUsesAdventureAndResolvesExistingPlaceholders() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("messages.status.enabled", true);
        yaml.set("messages.status.actionbar", true);
        yaml.set("messages.status.text", "<green>Water: <water>");
        MessageCapture recipient = new MessageCapture();

        new MessageService(yaml.getConfigurationSection("messages"))
                .send(recipient.sender(), "status", "water", "4");

        assertEquals(List.of("sendActionBar"), recipient.channels());
        assertEquals("Water: 4", recipient.plainTextMessages().getFirst());
    }

    @Test
    void falseOrMissingActionBarKeepsChatDelivery() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("messages.chat.enabled", true);
        yaml.set("messages.chat.actionbar", false);
        yaml.set("messages.chat.text", "<yellow>Chat message");
        yaml.set("messages.default.enabled", true);
        yaml.set("messages.default.text", "Default chat message");
        MessageCapture recipient = new MessageCapture();
        MessageService service = new MessageService(yaml.getConfigurationSection("messages"));

        service.send(recipient.sender(), "chat");
        service.send(recipient.sender(), "default");

        assertEquals(List.of("sendMessage", "sendMessage"), recipient.channels());
        assertEquals(List.of("Chat message", "Default chat message"), recipient.plainTextMessages());
    }

    @Test
    void disabledMessagesAreNotSentThroughEitherChannel() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("messages.chat-disabled.enabled", false);
        yaml.set("messages.chat-disabled.actionbar", false);
        yaml.set("messages.chat-disabled.text", "Not sent to chat");
        yaml.set("messages.actionbar-disabled.enabled", false);
        yaml.set("messages.actionbar-disabled.actionbar", true);
        yaml.set("messages.actionbar-disabled.text", "Not sent to action bar");
        MessageCapture recipient = new MessageCapture();
        MessageService service = new MessageService(yaml.getConfigurationSection("messages"));

        service.send(recipient.sender(), "chat-disabled");
        service.send(recipient.sender(), "actionbar-disabled");

        assertTrue(recipient.channels().isEmpty());
    }

    @Test
    void rebuiltMessageServiceUsesReloadedActionBarSetting() {
        YamlConfiguration previous = new YamlConfiguration();
        previous.set("messages.status.enabled", true);
        previous.set("messages.status.actionbar", true);
        previous.set("messages.status.text", "Status");
        YamlConfiguration reloaded = new YamlConfiguration();
        reloaded.set("messages.status.enabled", true);
        reloaded.set("messages.status.actionbar", false);
        reloaded.set("messages.status.text", "Status");
        MessageCapture recipient = new MessageCapture();

        new MessageService(previous.getConfigurationSection("messages")).send(recipient.sender(), "status");
        new MessageService(reloaded.getConfigurationSection("messages")).send(recipient.sender(), "status");

        assertEquals(List.of("sendActionBar", "sendMessage"), recipient.channels());
    }

    @Test
    void bundledLanguagesHaveTheSameRequiredKeysAndValidMiniMessage() {
        ConfigurationSection english = defaultMessages();
        ConfigurationSection spanish = loadLanguage("/languages/es.yml");

        assertTrue(MessageService.validateLanguage("languages/en.yml", english, english).isEmpty());
        assertTrue(MessageService.validateLanguage("languages/es.yml", spanish, english).isEmpty());
    }

    @Test
    void invalidSelectedTranslationFallsBackToEnglish() {
        YamlConfiguration selected = new YamlConfiguration();
        selected.set("messages.status.text", "<green>Broken");
        YamlConfiguration english = new YamlConfiguration();
        english.set("messages.status.text", "<green>English fallback</green>");
        MessageCapture recipient = new MessageCapture();

        new MessageService(selected.getConfigurationSection("messages"),
                english.getConfigurationSection("messages"), english.getConfigurationSection("messages"))
                .send(recipient.sender(), "status");

        assertEquals("English fallback", recipient.plainTextMessages().getFirst());
    }

    private static ConfigurationSection defaultMessages() {
        try (InputStreamReader reader = new InputStreamReader(
                MessageServiceTest.class.getResourceAsStream("/languages/en.yml"), StandardCharsets.UTF_8)) {
            return YamlConfiguration.loadConfiguration(reader).getConfigurationSection("messages");
        } catch (Exception exception) {
            throw new IllegalStateException("Could not load bundled English test language.", exception);
        }
    }

    private static ConfigurationSection loadLanguage(String resource) {
        try (InputStreamReader reader = new InputStreamReader(
                MessageServiceTest.class.getResourceAsStream(resource), StandardCharsets.UTF_8)) {
            return YamlConfiguration.loadConfiguration(reader).getConfigurationSection("messages");
        } catch (Exception exception) {
            throw new IllegalStateException("Could not load language test resource " + resource + ".", exception);
        }
    }

    private static final class MessageCapture implements InvocationHandler {
        private final List<String> channels = new ArrayList<>();
        private final List<Component> messages = new ArrayList<>();

        private CommandSender sender() {
            return (CommandSender) Proxy.newProxyInstance(
                    CommandSender.class.getClassLoader(), new Class<?>[]{CommandSender.class}, this);
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] arguments) {
            if ((method.getName().equals("sendMessage") || method.getName().equals("sendActionBar"))
                    && arguments != null && arguments.length > 0 && arguments[0] instanceof Component component) {
                channels.add(method.getName());
                messages.add(component);
            }
            return null;
        }

        private List<String> channels() {
            return List.copyOf(channels);
        }

        private List<String> plainTextMessages() {
            return messages.stream()
                    .map(PlainTextComponentSerializer.plainText()::serialize)
                    .toList();
        }
    }
}