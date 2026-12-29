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

package org.silverpeas.mobile.client.apps.resourcesManager.resources;

import com.google.gwt.i18n.client.Messages;

public interface ResourcesManagerMessages extends Messages {
  String title();
  String titleDetail();
  String addReservation();
  String event();
  String startDate();
  String endDate();
  String reason();
  String resourcesSelection();
  String resourcesBooked();
  String saved();
  String deleteReservation();
  String errorDateOrder();
  String errorEarlierDate();
  String errorNoResource();
  String deleteReservationConfirmation();
  String newReservation();
  String mine();
  String search();
  String filters();
  String allCategories();
  String allStatuses();
  String confirmed();
  String waiting();
  String refused();
  String partial(String value0, String value1);
  String ongoing();
  String today();
  String tomorrow();
  String dateLocale();
  String timePattern();
  String none();
  String noMatch();
  String more(String value0);
  String until(String value0);
  String information();
  String slot();
  String duration();
  String minutes(String value0);
  String hours(String value0);
  String chooseDate();
  String find();
  String required();
  String changeSlot();
  String searchResource();
  String approval();
  String unavailable();
  String book(String value0);
  String bookOne();
  String edit();
  String duplicate();
  String editTitle();
  String save(String value0);
  String conflict();
  String missing();
  String deleted();
  String notifyError();
  String invalid();
}
