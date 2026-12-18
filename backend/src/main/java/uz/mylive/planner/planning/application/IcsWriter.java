package uz.mylive.planner.planning.application;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Minimal RFC 5545 writer: escaping, CRLF and 75-octet line folding. */
final class IcsWriter {

    record Event(String uid, String summary, LocalDate date, java.time.LocalTime start, Integer durationMin, Instant stamp) {}

    private static final DateTimeFormatter DATE = DateTimeFormatter.BASIC_ISO_DATE;
    private static final DateTimeFormatter UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    private IcsWriter() {}

    static String write(String calendarName, List<Event> events, ZoneId zone) {
        StringBuilder out = new StringBuilder();
        line(out, "BEGIN:VCALENDAR");
        line(out, "VERSION:2.0");
        line(out, "PRODID:-//My Live Planner//Calendar feed//EN");
        line(out, "CALSCALE:GREGORIAN");
        line(out, "METHOD:PUBLISH");
        line(out, "X-WR-CALNAME:" + escape(calendarName));
        line(out, "REFRESH-INTERVAL;VALUE=DURATION:PT1H");
        line(out, "X-PUBLISHED-TTL:PT1H");
        for (Event e : events) {
            line(out, "BEGIN:VEVENT");
            line(out, "UID:" + e.uid() + "@myliveplanner");
            line(out, "DTSTAMP:" + UTC.format(e.stamp()));
            if (e.start() == null) {
                line(out, "DTSTART;VALUE=DATE:" + DATE.format(e.date()));
                line(out, "DTEND;VALUE=DATE:" + DATE.format(e.date().plusDays(1)));
                line(out, "TRANSP:TRANSPARENT");
            } else {
                Instant start = e.date().atTime(e.start()).atZone(zone).toInstant();
                int minutes = e.durationMin() == null || e.durationMin() <= 0 ? 30 : e.durationMin();
                line(out, "DTSTART:" + UTC.format(start));
                line(out, "DTEND:" + UTC.format(start.plusSeconds(minutes * 60L)));
            }
            line(out, "SUMMARY:" + escape(e.summary()));
            line(out, "END:VEVENT");
        }
        line(out, "END:VCALENDAR");
        return out.toString();
    }

    static String escape(String s) {
        return s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,")
                .replace("\r\n", "\\n").replace("\n", "\\n").replace("\r", "");
    }

    /** Folds lines longer than 75 octets (UTF-8) with CRLF + space, never splitting a character. */
    static void line(StringBuilder out, String content) {
        int octets = 0;
        int i = 0;
        while (i < content.length()) {
            int cp = content.codePointAt(i);
            int len = new String(Character.toChars(cp)).getBytes(StandardCharsets.UTF_8).length;
            if (octets + len > 75) {
                out.append("\r\n ");
                octets = 1;
            }
            out.appendCodePoint(cp);
            octets += len;
            i += Character.charCount(cp);
        }
        out.append("\r\n");
    }
}
