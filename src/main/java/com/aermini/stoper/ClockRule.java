package com.aermini.stoper;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoField;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ClockRule {
    private static final Pattern FIELDS = Pattern.compile("hh|mm|ss");
    private final int period;
    private final int second;

    private ClockRule(int period, int second) {
        this.period = period;
        this.second = second;
    }

    static ClockRule parse(String value) {
        int split = value.indexOf('#');
        if (split < 1) {
            throw new IllegalArgumentException("需要 格式#时刻");
        }
        String format = value.substring(0, split);
        Matcher fields = FIELDS.matcher(format);
        DateTimeFormatterBuilder builder = new DateTimeFormatterBuilder();
        int end = 0;
        while (fields.find()) {
            builder.appendLiteral(format.substring(end, fields.start()));
            String field = fields.group();
            ChronoField unit = field.equals("hh") ? ChronoField.HOUR_OF_DAY
                    : field.equals("mm") ? ChronoField.MINUTE_OF_HOUR : ChronoField.SECOND_OF_MINUTE;
            builder.appendValue(unit, 2);
            end = fields.end();
        }
        if (end == 0) {
            throw new IllegalArgumentException("格式需要包含 hh, mm 或 ss");
        }
        builder.appendLiteral(format.substring(end));
        builder.parseDefaulting(ChronoField.HOUR_OF_DAY, 0).parseDefaulting(ChronoField.MINUTE_OF_HOUR, 0)
                .parseDefaulting(ChronoField.SECOND_OF_MINUTE, 0);
        LocalTime time = LocalTime.parse(value.substring(split + 1), builder.toFormatter(Locale.ROOT)
                .withResolverStyle(ResolverStyle.STRICT));
        int period = format.contains("hh") ? 86400 : format.contains("mm") ? 3600 : 60;
        return new ClockRule(period, time.toSecondOfDay());
    }

    boolean matches(ZonedDateTime from, long span) {
        int wait = Math.floorMod(second - from.toLocalTime().toSecondOfDay(), period);
        if (wait > span) {
            return false;
        }
        if (period != 86400 || wait + period <= span) {
            return true;
        }
        ZonedDateTime at = from.plusSeconds(wait);
        return at.equals(at.withEarlierOffsetAtOverlap());
    }

    static long nextStop(ZonedDateTime now, LocalTime time) {
        LocalDate date = now.toLocalDate();
        long today = date.atTime(time).atZone(now.getZone()).toEpochSecond();
        return today >= now.toEpochSecond() ? today : date.plusDays(1).atTime(time).atZone(now.getZone()).toEpochSecond();
    }
}
