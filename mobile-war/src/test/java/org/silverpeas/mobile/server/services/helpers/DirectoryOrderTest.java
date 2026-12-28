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
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DirectoryOrderTest {
  record Name(String last, String first, String id) {}

  @Test
  void sortsBeforePagingAndKeepsStableTies() {
    List<Name> names = new ArrayList<>(List.of(new Name("Zola", "A", "1"),
        new Name("Émile", "Anne", "3"), new Name("Emile", "Anne", "2"),
        new Name(null, "Bob", "4"), new Name("Émile", "Zoé", "5")));
    names.sort(DirectoryOrder.byName(Name::last, Name::first, Name::id));
    assertEquals(List.of("4", "2"), DirectoryOrder.slice(names, 0, 2).stream().map(Name::id).toList());
    assertEquals(List.of("3", "5"), DirectoryOrder.slice(names, 2, 2).stream().map(Name::id).toList());
    assertEquals("1", DirectoryOrder.slice(names, 4, Integer.MAX_VALUE).getFirst().id());
    assertTrue(DirectoryOrder.slice(names, 7, 2).isEmpty());
    assertEquals("E", DirectoryOrder.initial("Émile", null));
    assertEquals("B", DirectoryOrder.initial(" ", "Bob"));
  }
}
