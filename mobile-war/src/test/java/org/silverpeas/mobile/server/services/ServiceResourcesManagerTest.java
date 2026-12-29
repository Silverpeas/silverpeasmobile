package org.silverpeas.mobile.server.services;

import org.junit.jupiter.api.Test;
import org.silverpeas.mobile.shared.dto.reservations.Errors;

import java.util.Date;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.*;

class ServiceResourcesManagerTest {
  @Test
  void preservesAfternoonAndNoon() {
    for (int hour : new int[]{0, 12, 14, 23}) {
      Date value = ServiceResourcesManager.parseDate("2026-03-10T" + (hour == 0 ? "00" : hour) + ":30");
      assertEquals(hour, value.toInstant().atZone(ZoneId.systemDefault()).getHour());
      assertEquals(value, ServiceResourcesManager.parseDate(String.valueOf(value.getTime())));
    }
  }

  @Test
  void rejectsInvalidBookingRanges() {
    Date now = new Date(500);
    Date start = new Date(900);
    Date end = new Date(1500);
    assertEquals(Errors.dateOrder.toString(), ServiceResourcesManager.dateError(start, start, now));
    assertEquals(Errors.dateOrder.toString(), ServiceResourcesManager.dateError(end, start, now));
    assertEquals(Errors.earlierDate.toString(), ServiceResourcesManager.dateError(now, end, start));
    assertEquals("", ServiceResourcesManager.dateError(start, end, now));
  }
}
