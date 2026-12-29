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

package org.silverpeas.mobile.client.apps.notificationsbox;

import org.silverpeas.mobile.client.apps.navigation.events.app.external.*;
import org.silverpeas.mobile.client.apps.notificationsbox.pages.NotificationsBoxPage;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.app.App;
import org.silverpeas.mobile.shared.dto.ContentsTypes;

public class NotificationsBoxApp extends App implements NavigationEventHandler {
  public NotificationsBoxApp() {
    EventBus.getInstance().addHandler(AbstractNavigationEvent.TYPE, this);
  }

  @Override public void start() {}
  @Override public void stop() {}
  @Override public void appInstanceChanged(NavigationAppInstanceChangedEvent event) {}

  @Override public void showContent(NavigationShowContentEvent event) {
    if (ContentsTypes.NotificationsBox.name().equals(event.getContent().getType())) {
      NotificationsBoxPage page = new NotificationsBoxPage();
      setMainPage(page);
      page.show();
      page.load();
    }
  }
}
