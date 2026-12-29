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

package org.silverpeas.mobile.server.services.helpers;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NotificationLinkTest {
  private static final String BASE = "http://localhost:8000/silverpeas/";
  private static final String LINK = BASE + "autoRedirect.jsp?domainId=0&goto=" +
      "%2FRkmelia%2Fkmelia1%2FsearchResult%3FType%3DPublication%26Id%3D1844";

  @Test
  void resolvesCommentAndPreservesOriginAndContext() {
    assertEquals(BASE + "Publication/1844", NotificationLink.forMobile(LINK));
    assertEquals("/proxy/sp/Publication/1844", NotificationLink.forMobile(
        LINK.replace(BASE, "/proxy/sp/").replace("Type%3DPublication%26Id%3D1844",
            "Id%3D1844%26Type%3DPublication")));
  }

  @Test
  void preservesOtherAndInvalidLinks() {
    assertNull(NotificationLink.forMobile(null));
    for (String link : new String[]{BASE + "Publication/1844", LINK.replace("1844", "bad"),
        LINK.replace("Publication", "Folder"), LINK.replace("Rkmelia", "Rgallery"),
        LINK + "%26Id%3D2", LINK + "%", LINK.replace("%2FRkmelia", "https%3A%2F%2Fother.org%2FRkmelia")}) {
      assertEquals(link, NotificationLink.forMobile(link));
    }
  }
}
