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

package org.silverpeas.mobile.server.servlets;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PublicationContentServletTest {
  @Test
  void keepsDataColumnsAndStacksOnlyExplicitLayoutTables() {
    var doc = Jsoup.parseBodyFragment("""
        <table role="presentation"><tr><td>
          <table width="720"><tr><td colspan="2">Équipe</td></tr></table>
        </td></tr></table>
        <table><tr><td>Sans en-tête</td></tr></table>
        <table role="none"><tr><td>Atelier</td></tr></table>
        """);
    PublicationContentServlet.prepareTables(doc);
    assertEquals(2, doc.select("table.sp-layout").size());
    assertEquals(2, doc.select(".sp-table-scroll > table").size());
    assertEquals("Équipe", doc.select(".sp-layout .sp-table-scroll td[colspan=2]").text());
  }
}
