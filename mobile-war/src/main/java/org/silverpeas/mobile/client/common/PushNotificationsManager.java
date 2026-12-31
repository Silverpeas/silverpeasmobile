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

import org.silverpeas.mobile.client.common.navigation.ApplicationContext;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.NavigationShowContentEvent;
import org.silverpeas.mobile.shared.dto.ContentDTO;
import org.silverpeas.mobile.shared.dto.ContentsTypes;

public final class PushNotificationsManager {
  private PushNotificationsManager() {}

  public static void start() {
    inject(SpMobil.getUser().getId(), ApplicationContext.path());
  }

  private static void inbox() {
    ContentDTO content = new ContentDTO();
    content.setType(ContentsTypes.NotificationsBox.toString());
    EventBus.getInstance().fireEvent(new NavigationShowContentEvent(content));
  }

  private static native void inject(String user, String context) /*-{
    $wnd.spPushUser = user;
    $wnd.spPushInbox = $entry(@org.silverpeas.mobile.client.common.PushNotificationsManager::inbox());
    if ($wnd.spPush) {
      $wnd.spPush.start(user);
    } else if (!$doc.getElementById("sp-push-init")) {
      var script = $doc.createElement("script");
      script.id = "sp-push-init";
      script.src = context + "/spmobile/app-init.js";
      script.onerror = function() { script.remove(); };
      $doc.head.appendChild(script);
    }
  }-*/;

  public static native void refresh() /*-{
    if ($wnd.spPush) $wnd.spPush.refresh();
  }-*/;

  public static native void configure(com.google.gwt.dom.client.Element panel) /*-{
    $wnd.spPushPanel = panel;
    if ($wnd.spPush) $wnd.spPush.render();
  }-*/;

  public static native void beforeLogout(Runnable next) /*-{
    if ($wnd.spUpdate) $wnd.spUpdate.stop();
    $wnd.spPushUser = null;
    var done = $entry(function() { next.@java.lang.Runnable::run()(); });
    if (!$wnd.spPush) { done(); return; }
    var timeout = new $wnd.Promise(function(resolve) { $wnd.setTimeout(resolve, 4000); });
    $wnd.Promise.race([$wnd.spPush.logout(), timeout]).then(done, done);
  }-*/;
}
