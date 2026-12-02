package org.potatodesigns.pyrofarmingutils.command;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.potatodesigns.pyrofarmingutils.message.MessageService;

public final class WateringCanCommand implements BasicCommand {
    public static final String LABEL = "pyrofarmingutils";
    public static final List<String> ALIASES = List.of("pfu");
    public static final String PERMISSION = "pyrofarmingutils.admin";

    private final Supplier<Function<String, ItemStack>> wateringCanItems;
    private final Supplier<List<String>> typeIds;
    private final Supplier<MessageService> messages;
    private final Consumer<CommandSender> reload;

    public WateringCanCommand(Supplier<Function<String, ItemStack>> wateringCanItems, Supplier<List<String>> typeIds,
                              Supplier<MessageService> messages, Consumer<CommandSender> reload) {
        this.wateringCanItems = wateringCanItems;
        this.typeIds = typeIds;
        this.messages = messages;
        this.reload = reload;
    }

    @Override
    public boolean canUse(CommandSender sender) {
        return true;
    }

    @Override
    public void execute(CommandSourceStack source, String[] arguments) {
        CommandSender sender = source.getSender();
        if (!mayExecuteAdmin(sender.hasPermission(PERMISSION))) {
            messages.get().send(sender, "command.no-permission");
            return;
        }

        if (arguments.length == 3 && arguments[0].equalsIgnoreCase("give") && wateringCanItems.get() == null) {
            messages.get().send(sender, "command.watering-module-unavailable");
            return;
        }
        ArgumentValidation validation = validateArguments(arguments, typeIds.get());
        if (validation == ArgumentValidation.INVALID_USAGE) {
            messages.get().send(sender, "command.usage", "label", LABEL, "player", "player", "type", "type");
            return;
        }
        if (validation == ArgumentValidation.RELOAD) {
            reload.accept(sender);
            return;
        }
        if (validation == ArgumentValidation.INVALID_TYPE) {
            messages.get().send(sender, "command.invalid-type", "type", arguments[2]);
            return;
        }

        Function<String, ItemStack> itemFactory = wateringCanItems.get();
        if (itemFactory == null) {
            messages.get().send(sender, "command.watering-module-unavailable");
            return;
        }
        Player target = Bukkit.getPlayerExact(arguments[1]);
        if (target == null) {
            messages.get().send(sender, "command.player-not-found");
            return;
        }
        ItemStack can;
        try {
            can = itemFactory.apply(arguments[2]);
        } catch (IllegalArgumentException exception) {
            messages.get().send(sender, "command.invalid-type", "type", arguments[2]);
            return;
        }
        Map<Integer, ItemStack> overflow = target.getInventory().addItem(can);
        overflow.values().forEach(item -> target.getWorld().dropItemNaturally(target.getLocation(), item));
        messages.get().send(sender, "command.give-success", "type", arguments[2], "target", target.getName());
    }

    @Override
    public Collection<String> suggest(CommandSourceStack source, String[] arguments) {
        boolean permitted = mayExecuteAdmin(source.getSender().hasPermission(PERMISSION));
        if (!permitted) {
            return List.of();
        }

        List<String> onlinePlayers = Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
        return suggestions(arguments, true, onlinePlayers, typeIds.get());
    }

    static List<String> suggestions(String[] arguments, boolean permitted, Collection<String> onlinePlayers,
                                    Collection<String> registeredTypes) {
        if (!permitted) {
            return List.of();
        }
        if (arguments.length == 0) {
            return List.of("give", "reload");
        }
        if (arguments.length == 1) {
            return prefixMatches(List.of("give", "reload"), arguments[0]);
        }
        if (!arguments[0].equalsIgnoreCase("give")) {
            return List.of();
        }
        if (arguments.length == 2) {
            return prefixMatches(onlinePlayers, arguments[1]);
        }
        if (arguments.length == 3) {
            return prefixMatches(registeredTypes, arguments[2]);
        }
        return List.of();
    }

    static ArgumentValidation validateArguments(String[] arguments, Collection<String> registeredTypes) {
        if (arguments.length == 1 && arguments[0].equalsIgnoreCase("reload")) {
            return ArgumentValidation.RELOAD;
        }
        if (arguments.length != 3 || !arguments[0].equalsIgnoreCase("give")) {
            return ArgumentValidation.INVALID_USAGE;
        }
        return registeredTypes.contains(arguments[2])
                ? ArgumentValidation.VALID
                : ArgumentValidation.INVALID_TYPE;
    }

    static boolean mayExecuteAdmin(boolean hasPermission) {
        return hasPermission;
    }

    private static List<String> prefixMatches(Collection<String> candidates, String partial) {
        String normalizedPartial = partial.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String candidate : candidates) {
            if (candidate.toLowerCase(Locale.ROOT).startsWith(normalizedPartial)) {
                matches.add(candidate);
            }
        }
        matches.sort(Comparator.comparing(value -> value.toLowerCase(Locale.ROOT)));
        return List.copyOf(matches);
    }

    enum ArgumentValidation {
        VALID,
        RELOAD,
        INVALID_USAGE,
        INVALID_TYPE
    }
}