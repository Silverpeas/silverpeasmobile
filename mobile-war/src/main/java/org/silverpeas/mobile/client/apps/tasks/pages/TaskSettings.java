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

package org.silverpeas.mobile.client.apps.tasks.pages;

import org.silverpeas.mobile.client.common.resources.ResourcesManager;

/** Defaults also support installations with an older mobileSettings.properties. */
final class TaskSettings {
  private TaskSettings() {}

  private static String value(String key) {
    return ResourcesManager.getParam("tasks." + key, "").trim();
  }

  private static int number(String key, int fallback) {
    try {
      return Integer.parseInt(value(key));
    } catch (NumberFormatException ignored) {
      return fallback;
    }
  }

  static int selectionDelay() {
    int delay = number("selection.delay", 400);
    return delay > 0 ? delay : 400;
  }

  static int progressStep(int progress) {
    int step = number("progress.step", 5);
    if (step <= 0 || 100 % step != 0) step = 5;
    // Do not round an existing desktop value when editing another field.
    return progress % step == 0 ? step : 1;
  }

  static int priority() {
    int level = number("default.priority", 2);
    return level >= 0 && level <= 3 ? level : 2;
  }

  static String classification() {
    return "public".equals(value("default.classification")) ? "public" : "private";
  }

  static int sortIndex() {
    switch (value("sort.default")) {
      case "priority": return 1;
      case "progress": return 2;
      case "name": return 3;
      default: return 0;
    }
  }

  static boolean descending() {
    return "desc".equals(value("sort.direction"));
  }
}
