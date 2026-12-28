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

package org.silverpeas.mobile.server.services;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ServiceMediaTest {
  @Test
  void usesTheConfiguredBatchSizeOrThePackagedDefault() {
    assertEquals(7, ServiceMedia.batchSize(" 7 "));
    for (String value : new String[]{null, "", "0", "-1", "abc", "99999999999"}) {
      assertEquals(25, ServiceMedia.batchSize(value));
    }
  }

  @Test
  void durationUsesElapsedTimeRatherThanLocalTime() {
    assertEquals("", ServiceMedia.formatDuration(-1));
    assertEquals("00:02", ServiceMedia.formatDuration(2));
    assertEquals("00:59", ServiceMedia.formatDuration(59));
    assertEquals("01:00", ServiceMedia.formatDuration(60));
    assertEquals("59:59", ServiceMedia.formatDuration(3599));
    assertEquals("1:00:00", ServiceMedia.formatDuration(3600));
    assertEquals("25:00:01", ServiceMedia.formatDuration(90001));
  }
}
