package com.aermini.stoper;

import org.bukkit.ChatColor;
import org.bukkit.configuration.ConfigurationSection;

import java.time.DateTimeException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.NavigableSet;
import java.util.TreeSet;

final class StopConfig {
    static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);
    final boolean enabled;
    final LocalTime time;
    final List<Announce> announces = new ArrayList<>();

    StopConfig(ConfigurationSection config) {
        if (!config.isBoolean("enabled")) {
            throw new IllegalArgumentException("enabled 需要填 true 或 false");
        }
        enabled = config.getBoolean("enabled");
        try {
            time = LocalTime.parse(config.getString("time", ""), CLOCK);
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("time 需要填 24 小时制的 'hh:mm:ss'");
        }
        if (config.contains("announces")) {
            ConfigurationSection rows = config.getConfigurationSection("announces");
            if (rows == null) {
                throw new IllegalArgumentException("announces 需要填播报配置");
            }
            for (String name : rows.getKeys(false)) {
                ConfigurationSection row = rows.getConfigurationSection(name);
                if (row == null || !row.isString("msg")) {
                    throw new IllegalArgumentException("announces." + name + ".msg 需要填播报文本");
                }
                announces.add(new Announce(row));
            }
        }
    }

    static final class Announce {
        final String message;
        final NavigableSet<Long> timeleft = new TreeSet<>();
        final List<ClockRule> times = new ArrayList<>();

        Announce(ConfigurationSection row) {
            message = ChatColor.translateAlternateColorCodes('&', row.getString("msg"));
            for (Object raw : list(row, "timeleft")) {
                try {
                    long seconds = Long.parseLong(String.valueOf(raw));
                    if (seconds < 0) {
                        throw new NumberFormatException();
                    }
                    timeleft.add(seconds);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException(row.getCurrentPath() + ".timeleft 需要填非负整数秒: " + raw);
                }
            }
            for (Object raw : list(row, "time")) {
                try {
                    times.add(ClockRule.parse(String.valueOf(raw)));
                } catch (IllegalArgumentException | DateTimeException e) {
                    throw new IllegalArgumentException(row.getCurrentPath() + ".time 无效: " + raw, e);
                }
            }
        }

        private static List<?> list(ConfigurationSection row, String key) {
            if (!row.contains(key)) {
                return Collections.emptyList();
            }
            if (!row.isList(key)) {
                throw new IllegalArgumentException(row.getCurrentPath() + "." + key + " 需要填列表");
            }
            return row.getList(key);
        }
    }
}
