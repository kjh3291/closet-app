package kr.ac.chungbuk.closet.ui;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/** API times are UTC (ISO 8601); everything shown to the user is Korea time. */
public final class KoreanTime {
    public static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter CLOCK =
            DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN).withZone(SEOUL);
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN).withZone(SEOUL);
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("M월 d일 a h:mm", Locale.KOREAN).withZone(SEOUL);
    private static final DateTimeFormatter FULL =
            DateTimeFormatter.ofPattern("yyyy년 M월 d일 a h:mm", Locale.KOREAN).withZone(SEOUL);

    private KoreanTime() {}

    /** Returns null for null, blank or unparsable values. */
    public static Instant parse(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            try {
                return OffsetDateTime.parse(value).toInstant();
            } catch (DateTimeParseException ignored) {
                return null;
            }
        }
    }

    /** "오전 9:09" */
    public static String clock(Instant time) {
        return CLOCK.format(time);
    }

    /** "12월 3일 목요일" */
    public static String date(Instant time) {
        return DATE.format(time);
    }

    /** "12월 10일 오후 11:59" */
    public static String dateTime(Instant time) {
        return DATE_TIME.format(time);
    }

    /** "2026년 12월 10일 오후 11:59" */
    public static String full(Instant time) {
        return FULL.format(time);
    }

    /** Today's date in Korea, e.g. "2026-12-03". The daily feedback limit uses this day. */
    public static String today() {
        return LocalDate.now(SEOUL).toString();
    }

    public static int month() {
        return LocalDate.now(SEOUL).getMonthValue();
    }
}
