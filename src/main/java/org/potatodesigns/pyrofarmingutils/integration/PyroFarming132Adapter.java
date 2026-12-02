package org.potatodesigns.pyrofarmingutils.integration;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.Optional;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.potatodesigns.pyrofarmingutils.logic.BushFruitIdentity;
import org.potatodesigns.pyrofarmingutils.logic.WaterDoseCalculator;
import org.potatodesigns.pyrofarmingutils.logic.WaterTransfer;

/** Reflection boundary for the verified, obfuscated PyroFarming 1.3.2 internals. */
public final class PyroFarming132Adapter {
    private static final String FARMING_VERSION = "1.3.2";
    private static final String GROWSTATION_CLASS = "me.PyroFarming.g.e.a";
    private static final String INTERACT_LISTENER_CLASS = "me.PyroFarming.d.b.b";
    private static final String UPGRADE_CLASS = "me.PyroFarming.g.e.b.a";
    private static final String BUSH_BLOCK_CLASS = "me.PyroFarming.g.a.b";

    private final Class<?> growstationClass;
    private final Class<?> bushBlockClass;
    private final Method findStationMethod;
    private final Method findBushMethod;
    private final Method getWaterMethod;
    private final Method setWaterMethod;
    private final Method getCapacityMethod;
    private final Method getUpgradesMethod;
    private final Method getUpgradeBonusMethod;
    private final Object waterUpgrade;
    private final NamespacedKey bushFruitIdKey;
    private final NamespacedKey bushFruitValueKey;
    private final NamespacedKey bushFruitBushKey;

    public PyroFarming132Adapter(Plugin pyroFarming, Plugin pyroLib) {
        if (pyroFarming == null || !pyroFarming.isEnabled()) {
            throw new IllegalStateException("PyroFarming is not installed or enabled.");
        }
        if (!FARMING_VERSION.equals(pyroFarming.getDescription().getVersion())) {
            throw new IllegalStateException("Incompatible PyroFarming version: exactly "
                    + FARMING_VERSION + " is required; found " + pyroFarming.getDescription().getVersion() + ".");
        }
        if (pyroLib == null || !pyroLib.isEnabled()) {
            throw new IllegalStateException("PyroLib is not installed or enabled.");
        }
        if (!PluginVersion.isAtLeast(pyroLib.getDescription().getVersion(), 1, 4, 8)) {
            throw new IllegalStateException("PyroLib " + pyroLib.getDescription().getVersion()
                    + " is incompatible; version 1.4.8 or newer is required.");
        }

        try {
            ClassLoader loader = pyroFarming.getClass().getClassLoader();
            growstationClass = Class.forName(GROWSTATION_CLASS, false, loader);
            bushBlockClass = Class.forName(BUSH_BLOCK_CLASS, false, loader);
            Class<?> listenerClass = Class.forName(INTERACT_LISTENER_CLASS, false, loader);
            Class<?> upgradeClass = Class.forName(UPGRADE_CLASS, false, loader);

            findStationMethod = requireMethod(listenerClass, "a", Optional.class, true, Location.class);
            findBushMethod = requireMethod(bushBlockClass, "a", Optional.class, true, Location.class);
            getWaterMethod = requireMethod(growstationClass, "s", int.class, false);
            setWaterMethod = requireMethod(growstationClass, "b", void.class, false, int.class);
            getCapacityMethod = requireMethod(growstationClass, "v", int.class, false);
            getUpgradesMethod = requireMethod(growstationClass, "J", Map.class, false);
            Field waterUpgradeField = upgradeClass.getField("a");
            if (waterUpgradeField.getType() != upgradeClass
                    || !Modifier.isStatic(waterUpgradeField.getModifiers())
                    || !Modifier.isFinal(waterUpgradeField.getModifiers())) {
                throw new IllegalStateException("The internal water-upgrade field does not match PyroFarming 1.3.2.");
            }
            waterUpgrade = waterUpgradeField.get(null);
            if (!(waterUpgrade instanceof Enum<?> waterUpgradeEnum)
                    || !"WATER_UPGRADES".equals(waterUpgradeEnum.name())) {
                throw new IllegalStateException("The expected internal upgrade is not WATER_UPGRADES.");
            }
            getUpgradeBonusMethod = requireMethod(upgradeClass, "b", double.class, false, int.class);
            bushFruitIdKey = new NamespacedKey(pyroFarming, "HarvestId");
            bushFruitValueKey = new NamespacedKey(pyroFarming, "BushHarvestable");
            bushFruitBushKey = new NamespacedKey(pyroFarming, "BushID");
        } catch (ReflectiveOperationException | ClassCastException | LinkageError exception) {
            throw new IllegalStateException("Could not validate the PyroFarming 1.3.2 internal classes; "
                    + "the integration is unavailable.", exception);
        }
    }

    public boolean isBushBlock(Block block) {
        if (block == null) {
            return false;
        }
        Location location = block.getLocation();
        Material material = block.getType();
        if (material == Material.PLAYER_HEAD) {
            location.add(0, -1, 0);
        } else if (!material.name().contains("LEAVES")) {
            return false;
        }

        Object result = invoke(findBushMethod, null, location);
        if (!(result instanceof Optional<?> optional) || optional.isEmpty()) {
            return false;
        }
        if (!bushBlockClass.isInstance(optional.get())) {
            throw new IllegalStateException("PyroFarming returned an object that is not a bush block.");
        }
        return true;
    }

    public Optional<BushFruitIdentity> identifyBushFruit(ItemStack item) {
        if (item == null || item.getType() != Material.PLAYER_HEAD) {
            return Optional.empty();
        }
        var persistentData = item.getPersistentDataContainer();
        String harvestId = persistentData.get(bushFruitIdKey, PersistentDataType.STRING);
        Double harvestValue = persistentData.get(bushFruitValueKey, PersistentDataType.DOUBLE);
        String bushId = persistentData.get(bushFruitBushKey, PersistentDataType.STRING);
        return BushFruitIdentity.fromPyroMarkers(harvestId, bushId, harvestValue);
    }

    public NamespacedKey bushFruitHarvestIdKey() {
        return bushFruitIdKey;
    }

    public NamespacedKey bushFruitHarvestableKey() {
        return bushFruitValueKey;
    }

    public NamespacedKey bushFruitBushIdKey() {
        return bushFruitBushKey;
    }

    public Optional<Station> findStation(Location location) {
        Object result = invoke(findStationMethod, null, location);
        if (!(result instanceof Optional<?> optional) || optional.isEmpty()) {
            return Optional.empty();
        }
        Object station = optional.get();
        if (!growstationClass.isInstance(station)) {
            throw new IllegalStateException("PyroFarming returned an object that is not a Growstation.");
        }
        return Optional.of(new Station(station));
    }

    public int getWater(Station station) {
        return (int) invoke(getWaterMethod, station.instance);
    }

    public int getCapacity(Station station) {
        return (int) invoke(getCapacityMethod, station.instance);
    }

    public int calculateDose(Player player, Station station, int configuredBaseDose) {
        Object upgradesValue = invoke(getUpgradesMethod, station.instance);
        if (!(upgradesValue instanceof Map<?, ?> upgrades)) {
            throw new IllegalStateException("PyroFarming returned an invalid upgrades map.");
        }
        Object levelValue = upgrades.get(waterUpgrade);
        int level = levelValue instanceof Number number ? number.intValue() : 0;
        double bonus = ((Number) invoke(getUpgradeBonusMethod, waterUpgrade, level)).doubleValue();
        return WaterDoseCalculator.calculate(configuredBaseDose, bonus,
                player.hasPermission("cosmos.pyrofarming.boost"), player.isOp());
    }

    public WaterTransfer.Result planTransfer(Player player, Station station, int configuredBaseDose,
                                              int currentWater, int capacity) {
        int dose = calculateDose(player, station, configuredBaseDose);
        return WaterTransfer.calculate(currentWater, capacity, dose);
    }

    public void setWater(Station station, int amount) {
        invoke(setWaterMethod, station.instance, amount);
    }

    private static Object invoke(Method method, Object instance, Object... arguments) {
        try {
            return method.invoke(instance, arguments);
        } catch (IllegalAccessException | InvocationTargetException | IllegalArgumentException exception) {
            Throwable cause = exception instanceof InvocationTargetException targetException
                    ? targetException.getCause() : exception;
            throw new IllegalStateException("Access to PyroFarming 1.3.2 failed.", cause);
        }
    }

    private static Method requireMethod(Class<?> type, String name, Class<?> returnType,
                                        boolean isStatic, Class<?>... parameterTypes)
            throws NoSuchMethodException {
        Method method = type.getMethod(name, parameterTypes);
        if (method.getDeclaringClass() != type || method.getReturnType() != returnType
                || Modifier.isStatic(method.getModifiers()) != isStatic) {
            throw new IllegalStateException("La firma de " + type.getName() + "." + name
                    + " no coincide con PyroFarming 1.3.2.");
        }
        return method;
    }

    public static final class Station {
        private final Object instance;

        private Station(Object instance) {
            this.instance = instance;
        }
    }
}