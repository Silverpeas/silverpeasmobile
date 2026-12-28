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
import org.silverpeas.mobile.client.common.navigation.ApplicationContext;
import org.silverpeas.mobile.client.common.network.rest.RestCallback;
import org.silverpeas.mobile.shared.dto.DetailUserDTO;
import java.util.List;

public class ServiceProfile extends AbstractService {
  private final String path = ApplicationContext.path() + "/services/mobile/profile";

  public static class Profile {
    public DetailUserDTO user;
    public boolean avatar;
    public boolean password;
    public List<JsPropertyMap<Object>> fields;
  }

  public void load(RestCallback<Profile> callback) {
    post(path, "{}", raw -> {
      JsPropertyMap<Object> data = Js.cast(raw);
      Profile profile = new Profile();
      profile.user = DetailUserDTO.fromJSON(Js.cast(data.get("user")));
      profile.password = Boolean.TRUE.equals(data.get("password"));
      profile.avatar = Boolean.TRUE.equals(data.get("avatar"));
      profile.fields = mapArray(data.get("fields"), item -> item);
      return profile;
    }, callback);
  }

  public void save(JsPropertyMap<String> data, RestCallback<Void> callback) {
    put(path, Global.JSON.stringify(data), result -> null, callback);
  }

  public void status(String text, RestCallback<Void> callback) {
    put(path + "/status", Global.JSON.stringify(JsPropertyMap.of("status", text)), result -> null, callback);
  }

  public void password(String current, String next, RestCallback<Void> callback) {
    put(path + "/password", Global.JSON.stringify(JsPropertyMap.of("current", current, "next", next)),
        result -> null, callback);
  }

  public void removeAvatar(RestCallback<Void> callback) {
    delete(path + "/avatar", null, result -> null, callback);
  }
}
