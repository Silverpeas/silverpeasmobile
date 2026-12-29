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

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/** Convert Kmelia comment redirects to the permalink understood by both mobile entry points. */
public final class NotificationLink {
  private NotificationLink() {
  }

  public static String forMobile(String link) {
    if (link == null || !link.contains("autoRedirect.jsp?")) return link;
    try {
      URI redirect = URI.create(link);
      String path = redirect.getRawPath();
      if (path == null || !path.endsWith("/autoRedirect.jsp") || redirect.getRawQuery() == null) {
        return link;
      }
      String target = parameter(redirect, "goto");
      if (target == null) return link;
      URI action = URI.create(target);
      if (action.isAbsolute() || action.getRawAuthority() != null ||
          !action.getRawPath().matches("/Rkmelia/kmelia[0-9]+/searchResult/?") ||
          !"Publication".equals(parameter(action, "Type"))) return link;
      String id = parameter(action, "Id");
      if (id != null && id.matches("[0-9]+")) {
        return redirect.resolve("Publication/" + id).toString();
      }
    } catch (IllegalArgumentException ignored) {
      // Preserve unsupported links without preventing the mailbox from loading.
    }
    return link;
  }

  private static String parameter(URI uri, String name) {
    String query = uri.getRawQuery();
    if (query == null) return null;
    String value = null;
    for (String part : query.split("&")) {
      if (part.startsWith(name + "=")) {
        if (value != null) return null;
        value = URLDecoder.decode(part.substring(name.length() + 1), StandardCharsets.UTF_8);
      }
    }
    return value;
  }
}
