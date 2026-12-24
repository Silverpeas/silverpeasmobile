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
 * Silverpeas's FLOSS exception, and it is also available here:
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
import org.silverpeas.mobile.client.common.network.rest.RestCallback;
import org.silverpeas.mobile.shared.dto.suggestionbox.IdeaDTO.*;

public class ServiceSuggestionBox extends AbstractService {
  private String base(String instance) {
    return "/silverpeas/services/ideas/" + encode(instance);
  }

  public void list(String instance, RestCallback<Listing> callback) {
    get(base(instance), Js::uncheckedCast, callback);
  }

  public void read(String instance, String id, RestCallback<Idea> callback) {
    get(base(instance) + "/" + encode(id), Js::uncheckedCast, callback);
  }

  private String ratingUrl(String instance, String id) {
    return "/silverpeas/services/rating/" + encode(instance) + "/Suggestion/" + encode(id);
  }

  public void rating(String instance, String id, RestCallback<Rating> callback) {
    get(ratingUrl(instance, id), Js::uncheckedCast, callback);
  }

  public void rate(String instance, String id, int value, RestCallback<Rating> callback) {
    // The core rating API removes the current user’s rating on an empty POST.
    post(ratingUrl(instance, id), value == 0 ? "" : String.valueOf(value), Js::uncheckedCast, callback);
  }

  public void create(String instance, Request request, RestCallback<Idea> callback) {
    post(base(instance), Global.JSON.stringify(Js.asAny(request)), Js::uncheckedCast, callback);
  }
}
