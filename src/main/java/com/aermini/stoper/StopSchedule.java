package com.aermini.stoper;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.zone.ZoneOffsetTransition;
import java.util.function.Consumer;

final class StopSchedule {
    private final StopConfig config;
    private final ZoneId zone;
    private final long stopAt;
    private long lastSecond;
    private boolean stopped;

    StopSchedule(StopConfig config, ZonedDateTime start, boolean checkedThisSecond) {
        this.config = config;
        zone = start.getZone();
        stopAt = ClockRule.nextStop(start, config.time);
        lastSecond = start.toEpochSecond() - (checkedThisSecond ? 0 : 1);
    }

    boolean checked(long second) {
        return lastSecond == second;
    }

    boolean tick(long now, Consumer<String> broadcast) {
        if (stopped || (now <= lastSecond && now < stopAt)) {
            return false;
        }
        boolean due = now >= stopAt;
        long end = Math.min(now, stopAt);
        if (end > lastSecond) {
            // 关服时只发送命中零秒的规则, 不再补报已经过期的正数倒计时.
            long first = due ? stopAt : lastSecond + 1;
            lastSecond = end;
            ZonedDateTime from = Instant.ofEpochSecond(first).atZone(zone);
            long left = stopAt - end;
            for (StopConfig.Announce row : config.announces) {
                Long threshold = row.timeleft.ceiling(left);
                boolean countdown = threshold != null && threshold <= stopAt - first;
                if (countdown || clockDue(row, from, end)) {
                    broadcast.accept(TimeText.render(row.message, left, config.time));
                }
            }
        }
        stopped = due;
        return due;
    }

    private boolean clockDue(StopConfig.Announce row, ZonedDateTime from, long end) {
        if (row.times.isEmpty()) {
            return false;
        }
        long first = from.toEpochSecond();
        long span = end - first;
        // 跨时区偏移切换时分段匹配, 跳过本地时钟上不存在的时刻.
        if (span > 0 && !from.getOffset().equals(zone.getRules().getOffset(Instant.ofEpochSecond(end)))) {
            ZoneOffsetTransition change = zone.getRules().nextTransition(from.toInstant());
            long split = change.getInstant().getEpochSecond();
            return clockDue(row, from, split - 1) || clockDue(row, change.getInstant().atZone(zone), end);
        }
        for (ClockRule clock : row.times) {
            if (clock.matches(from, span)) {
                return true;
            }
        }
        return false;
    }
}
