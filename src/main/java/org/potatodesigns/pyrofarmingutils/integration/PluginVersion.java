package org.potatodesigns.pyrofarmingutils.integration;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PluginVersion {
    private static final Pattern VERSION_PATTERN = Pattern.compile("^(\\d+)\\.(\\d+)\\.(\\d+)");

    private PluginVersion() {
    }

    public static boolean isAtLeast(String version, int major, int minor, int patch) {
        Matcher matcher = VERSION_PATTERN.matcher(version);
        if (!matcher.find()) {
            return false;
        }
        int[] actual = {Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)),
                Integer.parseInt(matcher.group(3))};
        int[] required = {major, minor, patch};
        for (int index = 0; index < actual.length; index++) {
            if (actual[index] != required[index]) {
                return actual[index] > required[index];
            }
        }
        return true;
    }
}