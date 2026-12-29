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

import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GalleryOptionsTest {
  private final GallerySettings defaults = new GallerySettings() {
    public int maxZoom() { return 5; }
    public int doubleTapZoom() { return 2; }
    public int tapDelay() { return 270; }
    public int moveDistance() { return 12; }
    public int swipeDistance() { return 48; }
    public String fullscreenMode() { return "auto"; }
    public int slideDuration() { return 250; }
    public int downloadDelay() { return 400; }
  };

  @Test
  void resolvesFullscreenMode() {
    for (String value : new String[]{"auto", " native ", "CSS", "", "invalid"}) {
      Map<String, String> values = Map.of("gallery.fullscreen.mode", value);
      String expected = value.isEmpty() || value.equals("invalid") ? "AUTO" : value.trim().toUpperCase();
      assertEquals(expected, new GalleryOptions(values::get, defaults).fullscreenMode.name());
    }
    assertEquals(GalleryOptions.FullscreenMode.AUTO, new GalleryOptions(k -> null, defaults).fullscreenMode);
  }

  @Test
  void appliesInstanceSettingsAndKeepsRelatedThresholdsConsistent() {
    Map<String, String> values = Map.of(
        "gallery.zoom.max", " 3 ", "gallery.zoom.doubleTap", "4",
        "gallery.gesture.doubleTap.delay", "320", "gallery.gesture.move.distance", "25",
        "gallery.gesture.swipe.distance", "20", "gallery.slide.duration", "0");
    GalleryOptions options = new GalleryOptions(values::get, defaults);
    assertEquals(3, options.maxZoom);
    assertEquals(3, options.doubleTapZoom);
    assertEquals(320, options.tapDelay);
    assertEquals(20, options.moveDistance);
    assertEquals(20, options.swipeDistance);
    assertEquals(0, options.slideDuration);
  }

  @Test
  void fallsBackForMissingOrInvalidValues() {
    Map<String, String> values = Map.of("gallery.zoom.max", "0",
        "gallery.gesture.doubleTap.delay", " ", "gallery.gesture.move.distance", "-1",
        "gallery.gesture.swipe.distance", "abc", "gallery.slide.duration", "-10");
    GalleryOptions options = new GalleryOptions(values::get, defaults);
    assertEquals(defaults.maxZoom(), options.maxZoom);
    assertEquals(defaults.doubleTapZoom(), options.doubleTapZoom);
    assertEquals(defaults.tapDelay(), options.tapDelay);
    assertEquals(defaults.moveDistance(), options.moveDistance);
    assertEquals(defaults.swipeDistance(), options.swipeDistance);
    assertEquals(defaults.slideDuration(), options.slideDuration);
  }
}
