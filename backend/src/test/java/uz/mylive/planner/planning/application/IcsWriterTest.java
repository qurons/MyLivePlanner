package uz.mylive.planner.planning.application;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class IcsWriterTest {

    @Test
    void timedEventsAreUtcAndLongLinesFoldAt75Octets() {
        String title = "Oʻzbekcha juda uzun vazifa nomi ".repeat(4);
        String ics = IcsWriter.write("Cal", List.of(new IcsWriter.Event("u1", title,
                LocalDate.of(2026, 12, 20), LocalTime.of(9, 0), 90, Instant.parse("2026-12-18T00:00:00Z"))),
                ZoneId.of("Asia/Tashkent"));
        assertThat(ics).contains("DTSTART:20261220T040000Z").contains("DTEND:20261220T053000Z");
        for (String line : ics.split("\r\n")) {
            assertThat(line.getBytes(StandardCharsets.UTF_8).length).isLessThanOrEqualTo(75);
        }
        assertThat(ics.replace("\r\n ", "")).contains("SUMMARY:" + title);
    }
}
