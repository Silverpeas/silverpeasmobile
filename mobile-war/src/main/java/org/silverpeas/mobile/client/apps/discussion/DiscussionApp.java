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

package org.silverpeas.mobile.client.apps.discussion;

import org.silverpeas.mobile.client.apps.discussion.pages.ChannelsPage;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.AbstractNavigationEvent;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.NavigationAppInstanceChangedEvent;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.NavigationShowContentEvent;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.app.App;
import org.silverpeas.mobile.shared.dto.navigation.Apps;
import org.silverpeas.mobile.shared.dto.navigation.ApplicationInstanceDTO;

public class DiscussionApp extends App {
  public DiscussionApp() {
    super(Apps.discussion.name());
    EventBus.getInstance().addHandler(AbstractNavigationEvent.TYPE, this);
  }

  @Override public void start() { }
  @Override public void stop() { }

  @Override
  public void appInstanceChanged(NavigationAppInstanceChangedEvent event) {
    if (Apps.discussion.name().equals(event.getInstance().getType())) {
      setApplicationInstance(event.getInstance());
      ChannelsPage page = new ChannelsPage(this);
      page.show();
    }
  }

  @Override
  public void showContent(NavigationShowContentEvent event) {
    String id = event.getContent().getInstanceId();
    String type = event.getContent().getType();
    if (id == null || !id.matches("discussion[0-9]+")) return;
    if ("Component".equals(type) || "DiscussionChannel".equals(type) || "DiscussionMessage".equals(type)) {
      ApplicationInstanceDTO instance = new ApplicationInstanceDTO();
      instance.setId(id);
      instance.setType(Apps.discussion.name());
      setApplicationInstance(instance);
      new ChannelsPage(this, type, event.getContent().getId()).show();
    }
  }
}
