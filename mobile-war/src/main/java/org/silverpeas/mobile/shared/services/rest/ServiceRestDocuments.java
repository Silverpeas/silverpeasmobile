/*
 * Copyright (C) 2000 - 2026 Silverpeas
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

import elemental2.core.Global;
import jsinterop.base.Js;
import jsinterop.base.JsPropertyMap;
import org.silverpeas.mobile.client.common.network.rest.RestCallback;
import org.silverpeas.mobile.shared.dto.documents.SimpleDocumentDTO;

import java.util.List;

/**
 * Service pour gérer les requêtes liées aux documents.
 * @author svu
 */
public class ServiceRestDocuments extends AbstractService {

  private static final String PATH = "/silverpeas/services/documents";

  public void createFolder(String component, String parent, String name, String description,
      RestCallback<Boolean> callback) {
    JsPropertyMap<Object> attr = JsPropertyMap.of();
    attr.set("description", description);
    JsPropertyMap<Object> node = JsPropertyMap.of();
    node.set("text", name.trim());
    node.set("attr", attr);
    post("/silverpeas/services/folders/" + encode(component) + "/" + encode(parent),
        Global.JSON.stringify(Js.asAny(node)), result -> Js.asPropertyMap(result).has("id"), callback);
  }

  public void deleteFile(String component, String fileId, RestCallback<Boolean> callback) {
    delete(PATH + "/" + encode(component) + "/document/" + encode(fileId),
        null, this::asBoolean, callback);
  }

  /**
   * Retrieve documents of a given type for a specific resource and language.
   * @param componentId
   * @param resourceId
   * @param type
   * @param lang
   * @param callback
   */
  public void getDocumentsByType(
          String componentId,
          String resourceId,
          String type,
          String lang,
          RestCallback<List<SimpleDocumentDTO>> callback) {
    getDocumentsByType(componentId, resourceId, type, lang, false, callback);
  }

  public void getDocumentsByType(String componentId, String resourceId, String type, String lang,
      boolean viewIndicators, RestCallback<List<SimpleDocumentDTO>> callback) {
    String url = PATH + "/" +
            encode(componentId) + "/resource/" +
            encode(resourceId) + "/types/" +
            encode(type) + "/" +
            encode(lang) + (viewIndicators ? "/?viewIndicators=true" : "/");
    get(url, result -> mapArray(result, SimpleDocumentDTO::fromJSON), callback);
  }
}