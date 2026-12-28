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

import java.text.Collator;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

public final class DirectoryOrder {
  private DirectoryOrder() {}

  public static <T> Comparator<T> byName(Function<T, String> last, Function<T, String> first,
      Function<T, String> id) {
    Collator collator = Collator.getInstance(Locale.FRENCH);
    collator.setStrength(Collator.PRIMARY);
    return Comparator.<T, String>comparing(item -> name(last.apply(item), first.apply(item)), collator)
        .thenComparing(first, Comparator.nullsLast(collator)).thenComparing(id);
  }

  private static String name(String last, String first) {
    if (last != null && !last.isBlank()) return last.strip();
    return first == null || first.isBlank() ? "#" : first.strip();
  }

  public static String initial(String last, String first) {
    String value = Normalizer.normalize(name(last, first), Normalizer.Form.NFD);
    return value.substring(0, value.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
  }

  public static <T> List<T> slice(List<T> sorted, int offset, int size) {
    int start = Math.min(sorted.size(), Math.max(0, offset));
    return sorted.subList(start, start + Math.min(Math.max(0, size), sorted.size() - start));
  }
}
