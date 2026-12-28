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

package org.silverpeas.mobile.client.apps.favorites.resources;

import com.google.gwt.i18n.client.Messages;

public interface FavoritesMessages extends Messages {
  String addToFavoritesContent();
  String favoriteAdded();
  String deleteConfirmation(int count);
  String deleteOne();
  String select();
  String selected(int count);
  String oneSelected();
  String cancel();
  String expand();
  String collapse();
  String search();
  String empty();
  String none();
  String results(int count);
  String oneResult();
  String external();
  String create();
  String manage();
  String removeCategory();
  String confirmCategory();
  String edit();
  String editTitle();
  String move();
  String copy();
  String copied();
  String failed();
  String remove();
  String name();
  String description();
  String category();
  String address();
  String invalid();
  String required();
  String save();
  String add();
  String saved();
  String space();
  String application();
  String folder();
  String publication();
  String event();
  String choose();
  String partial(int count);
}
