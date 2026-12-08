package com.example.cookingapp;

import java.text.SimpleDateFormat;
import java.text.ParseException;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ScheduleDates {
    static final TimeZone ZONE = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
    static final String[] MEALS = {"BREAKFAST", "LUNCH", "DINNER"};
    static final String[] MEAL_NAMES = {"Sáng", "Trưa", "Tối"};
    private ScheduleDates() { }
    static Calendar now() { return Calendar.getInstance(ZONE); }
    private static SimpleDateFormat format(String pattern) {
        SimpleDateFormat value = new SimpleDateFormat(pattern, Locale.ROOT);
        value.setTimeZone(ZONE); value.setLenient(false); return value;
    }
    static String day(Calendar date) { return format("yyyy-MM-dd").format(date.getTime()); }
    static Calendar day(String value) {
        try { Calendar result = now(); result.setTime(format("yyyy-MM-dd").parse(value)); return result; }
        catch (ParseException error) { throw new IllegalArgumentException("Ngày không hợp lệ", error); }
    }
    static String dateLabel(String value) { return format("dd/MM/yyyy").format(day(value).getTime()); }
    static String shortDate(Calendar value) { return format("dd/MM").format(value.getTime()); }
    static Calendar week(String date) {
        Calendar value = day(date); value.add(Calendar.DAY_OF_MONTH, -((value.get(Calendar.DAY_OF_WEEK) + 5) % 7)); return value;
    }
    static Calendar add(Calendar value, int days) { Calendar result = (Calendar)value.clone(); result.add(Calendar.DAY_OF_MONTH, days); return result; }
    static String stamp(String date, int minutes) {
        Calendar value = day(date); value.set(Calendar.HOUR_OF_DAY, minutes / 60); value.set(Calendar.MINUTE, minutes % 60);
        return format("yyyy-MM-dd'T'HH:mm:ssXXX").format(value.getTime());
    }
    static Calendar parse(String value) {
        if (value == null) return null;
        Matcher match = Pattern.compile("(\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2})(?:\\.(\\d+))?(Z|[+-]\\d{2}:?\\d{2})?").matcher(value);
        if (!match.matches()) return day(value.substring(0, 10));
        String fraction = match.group(2) == null ? "000" : (match.group(2) + "000").substring(0, 3);
        String zone = match.group(3) == null ? "+07:00" : match.group(3);
        if (zone.matches("[+-]\\d{4}")) zone = zone.substring(0, 3) + ":" + zone.substring(3);
        try {
            Date parsed = format("yyyy-MM-dd'T'HH:mm:ss.SSSXXX").parse(match.group(1) + "." + fraction + zone);
            Calendar result = now(); result.setTime(parsed); return result;
        } catch (ParseException error) { throw new IllegalArgumentException("Thời gian không hợp lệ", error); }
    }
    static int minutes(Calendar time) { return time.get(Calendar.HOUR_OF_DAY) * 60 + time.get(Calendar.MINUTE); }
    static String time(int minutes) { return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60); }
    static String time(String value) { return time(minutes(parse(value))); }
}
