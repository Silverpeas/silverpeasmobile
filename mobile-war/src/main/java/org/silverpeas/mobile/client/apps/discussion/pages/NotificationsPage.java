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

import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.common.app.App;
import org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.Channel;
import org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.Preferences;

final class NotificationsPage extends DiscussionPage {
  private final Channel channel;
  private final FlowPanel form = new FlowPanel();
  private final ListBox mode = new ListBox();
  private final CheckBox desktop = new CheckBox(msg.desktopAlerts());
  private final Button save = button(msg.save(), this::save);
  private boolean originalDesktop;

  NotificationsPage(App app, String instance, Channel channel) {
    super(app, instance);
    this.channel = channel;
    title(msg.notifications() + " · # " + name(channel));
    form.setStyleName("discussion-preferences");
    form.add(new Label(msg.notifyChannel()));
    mode.getElement().setAttribute("aria-label", msg.notifyChannel());
    mode.addItem(msg.notifyAllMessages(), "ALL");
    mode.addItem(msg.notifyMentions(), "MENTIONS");
    mode.addItem(msg.notifyNone(), "NONE");
    form.add(mode);
    form.add(desktop);
    form.add(new Label(msg.pushHelp()));
    form.add(save);
    content.add(form);
  }

  @Override void clearData() {
    form.setVisible(false);
  }

  @Override void reload() {
    super.reload();
    clearData();
    this.<Preferences>call(cb -> service.preferences(instance, channel.id, cb), prefs -> {
      for (int i = 0; i < mode.getItemCount(); i++) {
        if (mode.getValue(i).equals(prefs.mode)) mode.setSelectedIndex(i);
      }
      originalDesktop = prefs.desktop;
      desktop.setValue(originalDesktop);
      status.setText("");
      enabled(true);
      form.setVisible(true);
    }, () -> {});
  }

  private void enabled(boolean value) {
    mode.setEnabled(value);
    desktop.setEnabled(value);
    save.setEnabled(value);
  }

  private void save() {
    enabled(false);
    status.setText("");
    Boolean change = desktop.getValue() == originalDesktop ? null : desktop.getValue();
    this.<Void>call(cb -> service.savePreferences(instance, channel.id, mode.getSelectedValue(), change, cb),
        ignored -> {
          originalDesktop = desktop.getValue();
          status.setText(msg.preferencesSaved());
        }, () -> enabled(true));
  }
}
