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

import com.google.gwt.i18n.client.DateTimeFormat;
import com.google.gwt.user.datepicker.client.CalendarUtil;
import org.silverpeas.mobile.shared.dto.ContentsTypes;
import org.silverpeas.mobile.shared.dto.search.ResultDTO;

import java.util.*;

final class SearchModel {
  static final String ISO = "yyyy-MM-dd";
  final Map<String, ResultDTO> scope = new LinkedHashMap<>();
  final List<Hit> hits = new ArrayList<>();
  String space = "", app = "", since = "", period = "";


  static int positive(String value, int fallback) {
    try {
      int n = Integer.parseInt(value.trim());
      return n > 0 ? n : fallback;
    } catch (NumberFormatException ignored) {
      return fallback;
    }
  }

  static class Hit {
    final SearchRegistry rule;
    final ResultDTO row;
    final String app;
    final String space;

    Hit(SearchRegistry rule, ResultDTO row, String app, String space) {
      this.rule = rule;
      this.row = row;
      this.app = app;
      this.space = space;
    }
  }

  void load(String query, List<ResultDTO> results) {
    load(query, results, true);
  }

  void load(String query, List<ResultDTO> results, boolean includeNavigation) {
    hits.clear();
    paths.clear();
    for (ResultDTO row : results) {
      ResultDTO origin = scope.get(row.getComponentId());
      if (origin == null) continue;
      SearchRegistry rule = SearchRegistry.resolve(row);
      if (rule != null) hits.add(new Hit(rule, row, origin.getId(), origin.getComponentId()));
    }
    // A widget's filters apply to content, not to names in the global navigation tree.
    if (!includeNavigation) return;
    for (ResultDTO row : scope.values()) {
      SearchRegistry rule = SearchRegistry.resolve(row);
      if (rule == null || !row.getTitle().toLowerCase().contains(query.toLowerCase())) continue;
      boolean spaceRow = rule.target == ContentsTypes.Space;
      hits.add(new Hit(rule, row, spaceRow ? "" : row.getId(),
          spaceRow ? row.getId() : row.getComponentId()));
    }
  }

  // Scope and paths belong to this result page only. No global user or permissions cache.
  private final Map<String, List<String>> paths = new HashMap<>();

  private List<String> path(String id) {
    List<String> cached = paths.get(id);
    if (cached != null) return cached;
    List<String> ids = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    String current = id;
    while (scope.containsKey(current) && seen.add(current)) {
      ids.add(current);
      current = scope.get(current).getComponentId();
    }
    paths.put(id, ids);
    return ids;
  }

  boolean within(String id, String root) {
    return root.isEmpty() || path(id).contains(root);
  }

  String context(ResultDTO row) {
    List<String> ancestors = path(row.getComponentId());
    StringBuilder result = new StringBuilder();
    for (int i = ancestors.size() - 1; i >= 0; i--) {
      if (result.length() > 0) result.append(" › ");
      result.append(scope.get(ancestors.get(i)).getTitle());
    }
    return result.toString();
  }

  static final class Counts {
    final Map<String, Integer> spaces = new HashMap<>();
    final Map<String, Integer> apps = new HashMap<>();
    int total, inSpace;

    int selected(String app) {
      return app.isEmpty() ? inSpace : apps.getOrDefault(app, 0);
    }
  }

  // Changing the space resets the app. A space includes all its matching descendants.
  Counts counts(String space, String since) {
    Counts counts = new Counts();
    Map<String, Integer> direct = new HashMap<>();
    for (Hit hit : hits) {
      if (!matches(hit, "", "", since)) continue;
      counts.total++;
      direct.merge(hit.space, 1, Integer::sum);
      if (within(hit.space, space)) {
        counts.inSpace++;
        if (!hit.app.isEmpty()) counts.apps.merge(hit.app, 1, Integer::sum);
      }
    }
    for (Map.Entry<String, Integer> entry : direct.entrySet()) {
      for (String id : path(entry.getKey())) {
        counts.spaces.merge(id, entry.getValue(), Integer::sum);
      }
    }
    return counts;
  }

  static String cutoff(String period) {
    if (period.isEmpty()) return "";
    Date date = new Date();
    CalendarUtil.addDaysToDate(date, 1 - positive(period, 1));
    return DateTimeFormat.getFormat(ISO).format(date);
  }

  boolean matches(Hit hit, String space, String app, String since) {
    String date = hit.row.getCreationDate();
    return (app.isEmpty() || app.equals(hit.app)) && within(hit.space, space) &&
        (since.isEmpty() || date != null && date.compareTo(since) >= 0);
  }
}
