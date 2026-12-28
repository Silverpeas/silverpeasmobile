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

package org.silverpeas.mobile.client.apps.agenda.pages;

import com.google.gwt.i18n.client.DateTimeFormat;
import org.silverpeas.mobile.client.apps.agenda.resources.AgendaMessages;

import java.util.Date;

final class AgendaFormats {
  // REST representations are independent of the UI language.
  static final DateTimeFormat DATE = DateTimeFormat.getFormat("yyyy-MM-dd");
  static final DateTimeFormat TIMESTAMP = DateTimeFormat.getFormat("yyyy-MM-dd'T'HH:mmZZZ");

  final DateTimeFormat date;
  final DateTimeFormat time;
  private final AgendaMessages messages;

  AgendaFormats(AgendaMessages messages) {
    this.messages = messages;
    date = DateTimeFormat.getFormat(messages.datePattern());
    time = DateTimeFormat.getFormat(messages.timePattern());
  }

  String range(boolean allDay, Date start, Date end) {
    String first = date.format(start);
    String last = date.format(end);
    if (allDay) {
      return first.equals(last) ? first : messages.dateRange(first, last);
    }
    if (first.equals(last)) {
      return messages.timedDay(first, time.format(start), time.format(end));
    }
    return messages.timedRange(first, time.format(start), last, time.format(end));
  }
}
