/*
 * Copyright (C) 2000 - 2025 Silverpeas
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * As a special exception to the terms and conditions of version 3.0 of
 * the GPL, you may redistribute this Program in connection with Free/Libre
 * Open Source Software ("FLOSS") applications as described in Silverpeas's
 * FLOSS exception.  You should have received a copy of the text describing
 * the FLOSS exception, and it is also available here:
 * "https://www.silverpeas.org/legal/floss_exception.html"
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.silverpeas.mobile.client.apps.agenda.pages;

import org.junit.jupiter.api.Test;
import org.silverpeas.mobile.shared.dto.almanach.CalendarDTO;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AgendaSettingsTest {
  private AgendaSettings settings(Map<String, String> values) {
    return new AgendaSettings(key -> values.getOrDefault(key, ""));
  }

  @Test
  void appliesCalendarPreferences() {
    AgendaSettings options = settings(Map.of(
        "calendar.default.view", "week",
        "calendar.colors", "#112233, #abcdef",
        "calendar.max.event.indicators", "2",
        "calendar.default.start.time", "08:15",
        "calendar.default.end.time", "10:45"));
    assertEquals(AgendaSettings.View.WEEK, options.initialView);
    assertEquals("#abcdef", options.color(1));
    assertEquals("#112233", options.color(2));
    assertEquals(2, options.maxIndicators);
    assertEquals("2026-12-28T08:15", options.timedValue("2026-12-28", options.startTime));
    assertEquals("10:45", options.endTime);
  }

  @Test
  void handlesEmptyAndInvalidSettings() {
    AgendaSettings options = settings(Map.of(
        "calendar.colors", "unknown", "calendar.default.view", "invalid",
        "calendar.default.start.time", "10:00", "calendar.default.end.time", "09:00"));
    assertEquals(AgendaSettings.View.MONTH, options.initialView);
    assertEquals("var(--main-color)", options.color(1));
    assertEquals("", options.timedValue("2026-12-28", options.startTime));
    assertEquals(0, settings(Map.of("calendar.max.event.indicators", "0")).maxIndicators);
    assertEquals(AgendaSettings.View.PLANNING,
        settings(Map.of("calendar.default.view", "planning")).initialView);
  }

  @Test
  void keepsTheSourceComponentForAggregatedCalendars() {
    CalendarDTO calendar = new CalendarDTO();
    calendar.setId("cal1");
    assertEquals("current", calendar.getComponentInstanceId("current"));
    calendar.setUri("/custom/services/almanach/almanach4/cal1");
    assertEquals("almanach4", calendar.getComponentInstanceId("current"));
    calendar.setUri("https://example.org/services/usercalendar/userCalendar0_PCI/cal1/?lang=fr");
    assertEquals("userCalendar0_PCI", calendar.getComponentInstanceId("current"));
    calendar.setUri("/incomplete");
    assertEquals("current", calendar.getComponentInstanceId("current"));
  }
}
