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

package org.silverpeas.mobile.shared.dto.notifications;

import jsinterop.base.Js;
import jsinterop.base.JsPropertyMap;
import java.util.ArrayList;
import java.util.List;

/** Client view of one page of the user's mailbox. */
public final class MailboxPage {
  public final List<Message> items = new ArrayList<>();
  public boolean more;
  public int unread;

  public static final class Message extends NotificationBoxDTO {
    public final String title, body, source, link, author;
    public final long time;
    public boolean read;

    public Message(JsPropertyMap<Object> json, boolean sent) {
      setIdNotif((long) Js.asDouble(json.get("id")));
      setSended(sent);
      String day = text(json, "day");
      // A Silvermail day has no time zone. Keep its calendar date when travelling.
      time = day.isEmpty() ? (long) Js.asDouble(json.get("time")) :
          (long) elemental2.core.JsDate.parse(day + "T00:00:00");
      title = text(json, "title");
      body = text(json, "body");
      source = text(json, "source");
      author = text(json, "author");
      link = text(json, "link");
      read = Boolean.TRUE.equals(json.get("read"));
    }

    private static String text(JsPropertyMap<Object> json, String key) {
      Object value = json.get(key);
      return value == null ? "" : value.toString().trim();
    }
  }
}
