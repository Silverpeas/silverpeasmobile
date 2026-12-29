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

package org.silverpeas.mobile.client.apps.media.pages;

import com.google.gwt.core.client.GWT;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;

import java.util.function.Function;

/** Resolve per-instance preferences when opening the viewer, after configuration is available. */
final class GalleryOptions {
  enum FullscreenMode { AUTO, NATIVE, CSS }
  final FullscreenMode fullscreenMode;
  final int maxZoom, doubleTapZoom, tapDelay, swipeDistance, moveDistance, slideDuration;

  static GalleryOptions load() {
    return new GalleryOptions(ResourcesManager::getParam, Defaults.INSTANCE);
  }

  static int downloadDelay() {
    return positive(ResourcesManager.getParam("gallery.download.delay"), Defaults.INSTANCE.downloadDelay());
  }

  GalleryOptions(Function<String, String> read, GallerySettings defaults) {
    String mode = read.apply("gallery.fullscreen.mode");
    fullscreenMode = parseMode(mode, defaults.fullscreenMode());
    maxZoom = positive(read.apply("gallery.zoom.max"), defaults.maxZoom());
    doubleTapZoom = Math.min(maxZoom,
        positive(read.apply("gallery.zoom.doubleTap"), defaults.doubleTapZoom()));
    tapDelay = positive(read.apply("gallery.gesture.doubleTap.delay"), defaults.tapDelay());
    swipeDistance = positive(read.apply("gallery.gesture.swipe.distance"), defaults.swipeDistance());
    moveDistance = Math.min(swipeDistance,
        positive(read.apply("gallery.gesture.move.distance"), defaults.moveDistance()));
    slideDuration = number(read.apply("gallery.slide.duration"), defaults.slideDuration(), 0);
  }

  private static FullscreenMode parseMode(String value, String fallback) {
    for (FullscreenMode mode : FullscreenMode.values()) {
      if (value != null && mode.name().equalsIgnoreCase(value.trim())) return mode;
    }
    return FullscreenMode.valueOf(fallback.toUpperCase(java.util.Locale.ROOT));
  }

  private static int positive(String value, int fallback) {
    return number(value, fallback, 1);
  }

  private static int number(String value, int fallback, int minimum) {
    if (value == null || value.trim().isEmpty()) return fallback;
    try {
      int parsed = Integer.parseInt(value.trim());
      return parsed >= minimum ? parsed : fallback;
    } catch (NumberFormatException ignored) {
      return fallback;
    }
  }

  private static final class Defaults {
    static final GallerySettings INSTANCE = GWT.create(GallerySettings.class);
  }
}
