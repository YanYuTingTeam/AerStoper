package com.aermini.stoper;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class AerStoper extends JavaPlugin {
    private static final String RELOAD = "aerstoper.reload";
    private StopSchedule schedule;
    private BukkitTask task;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings(null);
    }

    @Override
    public void onDisable() {
        cancelTimer();
    }

    private void cancelTimer() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        schedule = null;
    }

    private void loadSettings(CommandSender sender) {
        StopConfig config;
        try (Reader reader = Files.newBufferedReader(getDataFolder().toPath().resolve("config.yml"), StandardCharsets.UTF_8)) {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.load(reader);
            config = new StopConfig(yaml);
        } catch (IOException | InvalidConfigurationException | IllegalArgumentException e) {
            cancelTimer();
            String message = "配置读取失败，定时关服已暂停。" + e.getMessage();
            getLogger().warning(message);
            if (sender != null) {
                sender.sendMessage(ChatColor.RED + message);
            }
            return;
        }

        ZonedDateTime start = ZonedDateTime.now();
        boolean checked = schedule != null && schedule.checked(start.toEpochSecond());
        cancelTimer();
        if (config.enabled) {
            schedule = new StopSchedule(config, start, checked);
            task = getServer().getScheduler().runTaskTimer(this, this::tick, 1L, 10L);
        }
        if (sender != null) {
            sender.sendMessage(ChatColor.GREEN + "重载完成。下一次服务器关闭在 " + StopConfig.CLOCK.format(config.time));
        }
    }

    private void tick() {
        if (schedule.tick(Instant.now().getEpochSecond(), getServer()::broadcastMessage)) {
            cancelTimer();
            getLogger().info("已到关服时间，正在关闭服务器。");
            getServer().shutdown();
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(RELOAD)) {
            return true;
        }
        if (args.length != 1 || !"reload".equalsIgnoreCase(args[0])) {
            return false;
        }
        loadSettings(sender);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (sender.hasPermission(RELOAD) && args.length == 1 && "reload".startsWith(args[0].toLowerCase(Locale.ROOT))) {
            return Collections.singletonList("reload");
        }
        return Collections.emptyList();
    }
}
