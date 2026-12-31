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

package org.silverpeas.mobile.client.common.navigation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ApplicationContextTest {
  private static final String ORIGIN = "https://mobile.example.org:18445";

  @Test
  void normalizesContributionLinksOnlyWithinThePublicContext() {
    String link = "/Contribution/QUJD==?view=1";
    for (String context : new String[]{"", "/silverpeas", "/proxy/intranet"}) {
      assertEquals(link, ApplicationContext.relativePath(ORIGIN + context + link, ORIGIN, context));
      assertEquals(link, ApplicationContext.relativePath(context + link, ORIGIN, context));
      assertEquals(link, ApplicationContext.relativePath(link, ORIGIN, context));
    }
    assertEquals("/portal2" + link, ApplicationContext.relativePath("/portal2" + link, ORIGIN, "/portal"));
  }

  @Test
  void detectsPublicContext() {
    assertEquals("", ApplicationContext.pathOf("/spmobile/spmobil.jsp"));
    assertEquals("/silverpeas", ApplicationContext.pathOf("/silverpeas/spmobile/"));
    assertEquals("/proxy/intranet", ApplicationContext.pathOf("/proxy/intranet/spmobile/spmobil.jsp"));
  }

  @Test
  void keepsPortQueryAndFragmentWithoutDuplicatingContext() {
    String link = "/Topic/12?ComponentId=kmelia1#section";
    assertEquals(ORIGIN + "/portal" + link, ApplicationContext.resolve(ORIGIN, "/portal", link));
    assertEquals(ORIGIN + "/portal" + link, ApplicationContext.resolve(ORIGIN, "/portal", "/portal" + link));
    assertEquals(ORIGIN + link, ApplicationContext.resolve(ORIGIN, "", link));
    assertEquals(ORIGIN + "/portal?x=1", ApplicationContext.resolve(ORIGIN, "/portal", "/portal?x=1"));
  }

  @Test
  void preservesExternalLinksAndChecksSegmentBoundaries() {
    for (String link : new String[]{"https://example.org/a", "//example.org/a"}) {
      assertEquals(link, ApplicationContext.resolve(ORIGIN, "/portal", link));
    }
    assertFalse(ApplicationContext.hasPrefix(ORIGIN + "/portal2/", ORIGIN + "/portal"));
    assertFalse(ApplicationContext.hasPrefix("https://mobile.example.org.invalid/", "https://mobile.example.org"));
  }
}
