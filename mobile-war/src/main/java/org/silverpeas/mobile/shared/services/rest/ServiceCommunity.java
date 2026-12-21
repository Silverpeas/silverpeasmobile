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

import elemental2.core.Global;
import jsinterop.base.Js;
import jsinterop.base.JsPropertyMap;
import org.silverpeas.mobile.client.common.network.rest.RestCallback;

public class ServiceCommunity extends AbstractService {
  private final String url;

  public ServiceCommunity(String id) {
    url = "/silverpeas/services/mobile/community/" + encode(id);
  }

  public void details(RestCallback<JsPropertyMap<Object>> callback) {
    get(url, result -> Js.uncheckedCast(result), callback);
  }

  public void join(String charter, RestCallback<Void> callback) {
    JsPropertyMap<Object> data = JsPropertyMap.of();
    data.set("charter", charter);
    post(url + "/join", Global.JSON.stringify(Js.asAny(data)), result -> null, callback);
  }

  public void leave(int reason, String message, boolean contact, RestCallback<Void> callback) {
    JsPropertyMap<Object> data = JsPropertyMap.of();
    data.set("reason", reason);
    data.set("message", message);
    data.set("contactInFuture", contact);
    post(url + "/leave", Global.JSON.stringify(Js.asAny(data)), result -> null, callback);
  }
}
