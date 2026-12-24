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

package org.silverpeas.mobile.client.apps.discussion.pages;

import com.google.gwt.user.client.ui.Button;
import com.google.gwt.user.client.ui.FlowPanel;
import org.silverpeas.mobile.client.common.app.App;
import org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.Channel;
import org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.Pin;

import java.util.List;

class PinsPage extends DiscussionPage {
  private final Channel channel;
  private final FlowPanel list = new FlowPanel();

  PinsPage(App app, String instance, Channel channel) {
    super(app, instance);
    this.channel = channel;
    title(msg.pins() + " · # " + name(channel));
    content.add(list);
  }

  @Override void clearData() {
    list.clear();
  }

  @Override public void hide() {
    clearData();
    super.hide();
  }

  @Override void reload() {
    super.reload();
    clearData();
    this.<List<Pin>>call(cb -> service.pins(instance, channel.id, cb), pins -> {
      status.setText(pins.isEmpty() ? msg.noPins() : "");
      for (Pin pin : pins) {
        Button item = button(pin.author + "\n" + pin.excerpt,
            () -> new MessagesPage(getApp(), instance, channel, null, pin.id).show());
        item.setStyleName("discussion-channel discussion-pin-entry");
        list.add(item);
      }
    }, () -> {});
  }
}
