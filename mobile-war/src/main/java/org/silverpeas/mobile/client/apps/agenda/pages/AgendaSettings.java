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

import org.silverpeas.mobile.client.common.resources.ResourcesManager;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

final class AgendaSettings {
  enum View { MONTH, WEEK, PLANNING }

  final View initialView;
  final int maxIndicators;
  final String startTime;
  final String endTime;
  private final List<String> colors = new ArrayList<>();

  AgendaSettings() {
    this(ResourcesManager::getParam);
  }

  AgendaSettings(Function<String, String> read) {
    String view = read.apply("calendar.default.view").trim();
    initialView = "week".equalsIgnoreCase(view) ? View.WEEK :
        "planning".equalsIgnoreCase(view) ? View.PLANNING : View.MONTH;
    for (String value : read.apply("calendar.colors").split(",")) {
      String color = value.trim();
      if (color.matches("#[a-fA-F0-9]{6}") && !colors.contains(color)) colors.add(color);
    }
    String count = read.apply("calendar.max.event.indicators").trim();
    maxIndicators = count.matches("[0-9]{1,2}") ? Integer.parseInt(count) : colors.size();
    String start = read.apply("calendar.default.start.time").trim();
    String end = read.apply("calendar.default.end.time").trim();
    boolean valid = validTime(start) && validTime(end) && start.compareTo(end) < 0;
    startTime = valid ? start : "";
    endTime = valid ? end : "";
  }

  String timedValue(String day, String time) {
    return day.isEmpty() || time.isEmpty() ? "" : day + "T" + time;
  }

  private static boolean validTime(String value) {
    return value.matches("([01][0-9]|2[0-3]):[0-5][0-9]");
  }

  String color(int index) {
    return colors.isEmpty() ? "var(--main-color)" : colors.get(index % colors.size());
  }
}
