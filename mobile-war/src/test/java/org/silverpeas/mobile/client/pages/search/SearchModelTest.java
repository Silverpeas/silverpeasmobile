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

package org.silverpeas.mobile.client.pages.search;

import org.junit.jupiter.api.Test;
import org.silverpeas.mobile.shared.dto.search.ResultDTO;
import static org.junit.jupiter.api.Assertions.*;

class SearchModelTest {
  private final SearchModel model = new SearchModel();

  private void space(String id, String parent) {
    ResultDTO entry = new ResultDTO();
    entry.setComponentId(parent);
    model.scope.put(id, entry);
  }

  @Test void includesNestedSpacesAndStopsOnUnknownOrCyclicParents() {
    space("WA1", "WA0");
    space("WA2", "WA1");
    space("WA3", "WA2");
    assertTrue(model.within("WA3", "WA1"));
    assertTrue(model.within("WA2", "WA2"));
    assertFalse(model.within("WA1", "WA2"));
    space("WA1", "WA3");
    assertFalse(model.within("WA3", "WA4"));
  }

  @Test void combinesScopeAndApplicationAndExcludesUndatedHitsFromPeriods() {
    space("WA1", "WA0");
    var hit = new SearchModel.Hit(null, new ResultDTO(), "kmelia1", "WA1");
    assertTrue(model.matches(hit, "WA1", "kmelia1", ""));
    assertFalse(model.matches(hit, "WA1", "kmelia2", ""));
    assertFalse(model.matches(hit, "", "", "2026-01-01"));
  }

  @Test void taxonomyOnlySearchDoesNotAddEverySpaceToResults() {
    space("WA1", "WA0");
    model.scope.get("WA1").setTitle("Direction");
    model.load("", java.util.List.of(), false);
    assertTrue(model.hits.isEmpty());
  }

  @Test void widgetResultsRespectTheInclusiveCreationDateFilter() {
    ResultDTO row = new ResultDTO();
    row.setCreationDate("2026-12-30");
    row.setUpdateDate("2026-12-31");
    var hit = new SearchModel.Hit(null, row, "kmelia1", "WA1");
    assertTrue(model.matches(hit, "", "", "2026-12-30"));
    assertFalse(model.matches(hit, "", "", "2026-12-31"));
  }

  @Test void invalidSettingsFallBack() {
    assertEquals(25, SearchModel.positive("0", 25));
    assertEquals(25, SearchModel.positive("none", 25));
    assertEquals(8, SearchModel.positive(" 8 ", 25));
  }

  @Test void aggregatesOnlyMatchingBranchesAndDoesNotCountSpacesAsApps() {
    space("WA1", "WA0");
    space("WA2", "WA1");
    space("WA3", "WA0");
    space("WA4", "WA0");
    model.hits.add(new SearchModel.Hit(null, new ResultDTO(), "kmelia1", "WA2"));
    model.hits.add(new SearchModel.Hit(null, new ResultDTO(), "kmelia1", "WA2"));
    model.hits.add(new SearchModel.Hit(null, new ResultDTO(), "", "WA1"));
    model.hits.add(new SearchModel.Hit(null, new ResultDTO(), "kmelia2", "WA3"));
    var counts = model.counts("WA1", "");
    assertEquals(4, counts.total);
    assertEquals(3, counts.inSpace);
    assertEquals(java.util.Map.of("WA1", 3, "WA2", 2, "WA3", 1), counts.spaces);
    assertEquals(java.util.Map.of("kmelia1", 2), counts.apps);
    assertEquals(2, counts.selected("kmelia1"));
    assertEquals(0, model.counts("", "2026-01-01").total);
  }

  @Test void manyHomonymousAppsStayDistinct() {
    space("WA1", "WA0");
    model.scope.get("WA1").setTitle("Direction");
    for (int i = 2; i < 1002; i++) {
      String id = "WA" + i;
      space(id, "WA1");
      model.scope.get(id).setTitle("Agence " + i);
      ResultDTO app = new ResultDTO();
      app.setTitle("Documents");
      app.setComponentId(id);
      assertEquals("Direction › Agence " + i, model.context(app));
      model.hits.add(new SearchModel.Hit(null, app, "kmelia" + i, id));
    }
    assertEquals(1000, model.counts("WA1", "").apps.size());
    assertEquals(java.util.Map.of("kmelia42", 1), model.counts("WA42", "").apps);
  }
}
