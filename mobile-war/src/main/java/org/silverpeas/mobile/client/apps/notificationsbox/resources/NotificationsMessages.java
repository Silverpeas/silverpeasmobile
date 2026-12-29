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

package org.silverpeas.mobile.client.apps.notificationsbox.resources;

import com.google.gwt.i18n.client.Messages;

public interface NotificationsMessages extends Messages {
  String delete();
  String markAsRead();
  String readOne();
  String deleteConfirmation();
  String deleteOne();
  String readAll();
  String confirmAll();
  String cancel();
  String select();
  String all();
  String loaded();
  String selected(int value);
  String one();
  String count(int value);
  String search();
  String filters();
  String status();
  String any();
  String read();
  String unread();
  String application();
  String apps();
  String reset();
  String results(int value);
  String result();
  String empty();
  String emptySent();
  String noMatch();
  String more();
  String today();
  String yesterday();
  String locale();
  String detail();
  String message();
  String open();
  String recipients();
  String noSubject();
  String sender();
  String sentByMe();
  String deleted();
  String done();
  String loading();
  String retry();
}
