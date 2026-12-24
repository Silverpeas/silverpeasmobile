/*
 * Copyright (C) 2000 - 2026 Silverpeas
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
 * Silverpeas's FLOSS exception, and it is also available here:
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

package org.silverpeas.mobile.client.common.resources;

/** Shared interaction timings (milliseconds), distances (CSS pixels) and presentation limits. */
public final class UiConstants {
  private UiConstants() { }

  public static final int LONG_PRESS_MS = 400;
  public static final int TOUCH_SLOP_PX = 10;
  public static final int SCROLL_SETTLE_MS = 100;
  public static final int SEARCH_DEBOUNCE_MS = 350;
  public static final int SEARCH_PREVIEW_LENGTH = 180;
  public static final int SEARCH_CONTEXT_BEFORE = 60;
  public static final int SEARCH_CONTEXT_LENGTH = 80;
  public static final int SCROLL_END_MARGIN_PX = 50;
  public static final int VISIBILITY_CHECK_MS = 250;
  public static final int READ_VISIBLE_PX = 120;
  public static final double READ_VISIBLE_RATIO = 0.6;
  public static final int UPDATE_COALESCE_MS = 100;
  public static final int BUSY_RETRY_MS = 300;
  public static final int RATING_STARS = 5;
}
