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

import com.google.gwt.i18n.client.Messages;

public interface SearchMessages extends Messages {
  String title();
  String hint();
  String clear();
  String one();
  String many(int count);
  String empty();
  String all();
  String news();
  String blogs();
  String publications();
  String files();
  String folders();
  String events();
  String media();
  String albums();
  String ads();
  String surveys();
  String apps();
  String spaces();
  String filter();
  String filters();
  String scope();
  String space();
  String app();
  String allSpaces();
  String allApps();
  String period();
  String created();
  String dates();
  String days(int count);
  String reset();
  String apply(int count);
  String more();
  String today();
  String yesterday();
  String chooseSpace();
  String chooseApp();
  String findSpace();
  String findApp();
  String noChoice();
  String prompt();
  String examples();
  String recent();
  String forget(String query);
  String loading();
  String noResults();
  String spelling();
  String changeQuery();
  String storageError();
}
