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

package org.silverpeas.mobile.client.apps.comments.resources;

import com.google.gwt.i18n.client.Messages;

public interface CommentsMessages extends Messages {

  String comments(String number);
  String commentsTitle();
  String comment();
  String noComment();

  String commentsPageTitle(String publicationTitle);
  String addComment();
  String deleteComment();

  String today();
  String yesterday();
  String more();
  String less();
  String edited();
  String unknown();
  String hint();
  String sent();
  String changed();
  String deleted();
  String failure();
  String retry();
  String empty();
  String selected();
  String copy();
  String copied();
  String profile();
  String edit();
  String editTitle();
  String remove();
  String cancel();
  String save();
  String search();
  String mine();
  String recent();
  String old();
  String sort();
  String reset();
  String none();
  String one();
  String results(String n);
  String send();
  String refresh();
  String actions();
}
