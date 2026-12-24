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

package org.silverpeas.mobile.shared.services.rest;

import org.silverpeas.mobile.client.common.navigation.ApplicationContext;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.common.resources.SearchDefaults;
import org.silverpeas.mobile.client.common.network.rest.RestCallback;
import org.silverpeas.mobile.shared.dto.search.ResultDTO;

import elemental2.core.Global;
import elemental2.core.JsArray;
import java.util.List;
import java.util.Set;


public class ServiceSearch extends AbstractService {

  private static final String SERVICES = ApplicationContext.path() + "/services/";

  public void scope(String query, Set<String> components, RestCallback<List<ResultDTO>> callback) {
    String base = SERVICES + "mobile/search/scope?query=" + encode(query);
    StringBuilder url = new StringBuilder(base);
    for (String id : components) url.append("&app=").append(encode(id));
    if (url.length() <= maxUrlLength()) {
      get(url.toString(), this::mapResults, callback);
    } else {
      JsArray<String> ids = new JsArray<>();
      for (String id : components) ids.push(id);
      post(base, Global.JSON.stringify(ids), this::mapResults, callback);
    }
  }

  private int maxUrlLength() {
    try {
      return Integer.parseInt(ResourcesManager.getParam("search.scope.url.length"));
    } catch (NumberFormatException ignored) {
      return SearchDefaults.INSTANCE.scopeUrlLength();
    }
  }

  public void search(String query, RestCallback<List<ResultDTO>> callback) {
    get(SERVICES + "search?query=" + encode(query),
            this::mapResults,
            callback);
  }

  public void search(String query, String spaceId, String axisValues,
      RestCallback<List<ResultDTO>> callback) {
    String url = SERVICES + "mobile/search?query=" + encode(query);
    if (!spaceId.isEmpty()) {
      url += "&spaceId=" + encode(spaceId);
    }
    if (!axisValues.isEmpty()) {
      url += "&axisValues=" + encode(axisValues);
    }
    get(url, this::mapResults, callback);
  }

  private List<ResultDTO> mapResults(Object result) {
    return mapArray(result, ResultDTO::fromJSON);
  }
}
