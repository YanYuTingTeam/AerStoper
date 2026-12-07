package com.aermini.stoper;

import java.time.LocalTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class TimeText {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(timeleft|stoptime)#([^{}]+)\\}");

    static String render(String message, long left, LocalTime stop) {
        Matcher match = PLACEHOLDER.matcher(message);
        StringBuffer result = new StringBuffer();
        while (match.find()) {
            String format = match.group(2);
            String text;
            if (match.group(1).equals("stoptime")) {
                text = fields(format, stop.getHour(), stop.getMinute(), stop.getSecond());
            } else {
                boolean hours = format.contains("hh");
                long minutes = hours ? left / 60 % 60 : left / 60;
                long seconds = hours || format.contains("mm") ? left % 60 : left;
                text = fields(format, left / 3600, minutes, seconds);
            }
            match.appendReplacement(result, Matcher.quoteReplacement(text));
        }
        return match.appendTail(result).toString();
    }

    private static String fields(String format, long hours, long minutes, long seconds) {
        return format.replace("hh", pad(hours)).replace("mm", pad(minutes)).replace("ss", pad(seconds));
    }

    private static String pad(long value) {
        return value < 10 ? "0" + value : Long.toString(value);
    }
}
