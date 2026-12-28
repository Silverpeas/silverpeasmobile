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

import com.google.gwt.core.client.GWT;
import com.google.gwt.json.client.JSONArray;
import com.google.gwt.json.client.JSONParser;
import com.google.gwt.json.client.JSONString;
import com.google.gwt.storage.client.Storage;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.common.resources.SearchDefaults;

import java.util.ArrayList;
import java.util.List;

/** Only explicitly submitted terms are saved, never results or partial input. */
final class SearchHistory {
  private final String key = "spmobile.search.v1:" + GWT.getHostPageBaseURL() + ":" + SpMobil.getUser().getId();
  private final boolean enabled = Boolean.parseBoolean(ResourcesManager.getParam("search.history.enabled",
      String.valueOf(SearchDefaults.INSTANCE.historyEnabled())));
  private final int limit = SearchModel.positive(ResourcesManager.getParam("search.history.size"),
      SearchDefaults.INSTANCE.historySize());
  private final List<String> entries = new ArrayList<>();

  SearchHistory() {
    if (!enabled) return;
    try {
      Storage store = Storage.getLocalStorageIfSupported();
      String raw = store == null ? null : store.getItem(key);
      if (raw == null) return;
      JSONArray array = JSONParser.parseStrict(raw).isArray();
      if (array == null) return;
      for (int i = 0; i < array.size() && entries.size() < limit; i++) {
        JSONString value = array.get(i).isString();
        if (value == null) continue;
        String term = value.stringValue().trim();
        if (!term.isEmpty() && index(term) < 0) entries.add(term);
      }
    } catch (RuntimeException ignored) {
      // Unavailable storage or invalid data must not prevent a search.
    }
  }

  private int index(String term) {
    for (int i = 0; i < entries.size(); i++) {
      if (term.equalsIgnoreCase(entries.get(i))) return i;
    }
    return -1;
  }

  List<String> matching(String input) {
    String needle = input.toLowerCase();
    List<String> matches = new ArrayList<>();
    for (String term : entries) {
      if (term.toLowerCase().contains(needle)) matches.add(term);
    }
    return matches;
  }

  boolean add(String term) {
    if (!enabled) return true;
    int previous = index(term);
    if (previous >= 0) entries.remove(previous);
    entries.add(0, term);
    if (entries.size() > limit) entries.remove(limit);
    return save();
  }

  boolean remove(String term) {
    if (term == null) entries.clear();
    else entries.remove(term);
    return save();
  }

  private boolean save() {
    try {
      Storage store = Storage.getLocalStorageIfSupported();
      if (store == null) return false;
      if (entries.isEmpty()) store.removeItem(key);
      else {
        JSONArray array = new JSONArray();
        for (String term : entries) array.set(array.size(), new JSONString(term));
        store.setItem(key, array.toString());
      }
      return true;
    } catch (RuntimeException ignored) {
      return false;
    }
  }
}
