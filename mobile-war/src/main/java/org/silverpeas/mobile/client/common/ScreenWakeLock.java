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

package org.silverpeas.mobile.client.common;

import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.common.storage.LocalStorageHelper;

public final class ScreenWakeLock {
  static final String KEY = "screen.wakelock";
  private static boolean available;
  private static boolean enabled;

  private ScreenWakeLock() {}

  public static void initialize() {
    available = Boolean.parseBoolean(ResourcesManager.getParam(KEY + ".enabled", "true"))
        && supported();
    if (available) {
      String stored = LocalStorageHelper.getInstance().load(KEY);
      enabled = Boolean.parseBoolean(stored == null
          ? ResourcesManager.getParam(KEY + ".default", "false") : stored);
      listen();
      update(enabled);
    }
  }

  public static boolean isAvailable() {
    return available;
  }

  public static boolean isEnabled() {
    return enabled;
  }

  public static void setEnabled(boolean value) {
    if (available) {
      enabled = value;
      LocalStorageHelper.getInstance().store(KEY, Boolean.toString(value));
      update(value);
    }
  }

  private static native boolean supported() /*-{
    return !!($wnd.navigator.wakeLock && $wnd.navigator.wakeLock.request);
  }-*/;

  private static native void listen() /*-{
    var lock = null;
    var pending = false;
    var wanted = false;
    function release(sentinel) {
      sentinel.release().then(null, function() {});
    }
    function refresh() {
      if (!wanted || $doc.visibilityState !== "visible") {
        if (lock) {
          release(lock);
          lock = null;
        }
      } else if (!lock && !pending) {
        pending = true;
        $wnd.navigator.wakeLock.request("screen").then(function(sentinel) {
          pending = false;
          // The page may have been hidden or the preference changed during the request.
          if (!wanted || $doc.visibilityState !== "visible") {
            release(sentinel);
            return;
          }
          lock = sentinel;
          sentinel.addEventListener("release", function() {
            if (lock === sentinel) lock = null;
          });
        }, function() {
          // Power saving or browser policy can deny the request. Retry on next visibility change.
          pending = false;
        });
      }
    }
    $doc.addEventListener("visibilitychange", refresh);
    @org.silverpeas.mobile.client.common.ScreenWakeLock::controller = function(value) {
      wanted = value;
      refresh();
    };
  }-*/;

  private static com.google.gwt.core.client.JavaScriptObject controller;

  private static native void update(boolean value) /*-{
    var apply = @org.silverpeas.mobile.client.common.ScreenWakeLock::controller;
    apply(value);
  }-*/;
}
