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

package org.silverpeas.mobile.client.common.navigation;

import com.google.gwt.user.client.Window;

/** Public Silverpeas context as seen by the browser, including any proxy prefix. */
public final class ApplicationContext {
  private ApplicationContext() {}

  public static String path() {
    return pathOf(Window.Location.getPath());
  }

  static String pathOf(String pathname) {
    int index = pathname.lastIndexOf("/spmobile/");
    return index < 0 ? "" : pathname.substring(0, index);
  }

  private static String origin() {
    return Window.Location.getProtocol() + "//" + Window.Location.getHost();
  }

  public static String absoluteLink(String link) {
    return resolve(origin(), path(), link);
  }

  static String resolve(String origin, String context, String link) {
    if (!link.startsWith("/") || link.startsWith("//")) return link;
    return origin + (hasPrefix(link, context) ? "" : context) + link;
  }

  static boolean hasPrefix(String url, String prefix) {
    return url.equals(prefix) || url.startsWith(prefix + "/") ||
        url.startsWith(prefix + "?") || url.startsWith(prefix + "#");
  }

  static String relativePath(String url, String origin, String context) {
    String path = hasPrefix(url, origin) ? url.substring(origin.length()) : url;
    return hasPrefix(path, context) ? path.substring(context.length()) : path;
  }

  static String relativePath(String url) {
    return relativePath(url, origin(), path());
  }

  static boolean contains(String url) {
    return (url.startsWith("/") && !url.startsWith("//")) || hasPrefix(url, origin() + path());
  }
}
