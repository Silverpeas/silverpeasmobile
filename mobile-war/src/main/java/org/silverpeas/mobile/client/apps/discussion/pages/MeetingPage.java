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

import com.google.gwt.event.dom.client.KeyCodes;
import org.silverpeas.mobile.client.common.resources.DiscussionConfig;
import com.google.gwt.user.client.ui.Button;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.Label;
import com.google.gwt.user.client.ui.TextBox;
import elemental2.dom.DomGlobal;
import elemental2.dom.URL;
import org.silverpeas.mobile.client.common.app.App;
import org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.Channel;

final class MeetingPage extends DiscussionPage {
  private final Channel channel;
  private final String threadId;
  private final Runnable created;
  private final TextBox meetingTitle = new TextBox();
  private final Button create = button(msg.create(), this::submit);

  MeetingPage(App app, String instance, Channel channel, String threadId, int invitees,
      Runnable created) {
    super(app, instance);
    this.channel = channel;
    this.threadId = threadId;
    this.created = created;
    title(msg.newMeeting());
    FlowPanel form = new FlowPanel();
    form.setStyleName("discussion-preferences discussion-meeting");
    form.add(new Label((threadId == null ? "# " : msg.thread() + " · # ") + name(channel)));
    meetingTitle.setMaxLength(DiscussionConfig.TITLE);
    meetingTitle.getElement().setAttribute("placeholder", msg.meetingTitle());
    meetingTitle.getElement().setAttribute("aria-label", msg.meetingTitle());
    meetingTitle.addKeyDownHandler(event -> {
      if (event.getNativeKeyCode() == KeyCodes.KEY_ENTER) submit();
    });
    form.add(meetingTitle);
    form.add(new Label(msg.invitees(Integer.toString(invitees))));
    form.add(create);
    content.add(form);
  }

  @Override void reload() {
    status.setText("");
  }

  @Override void clearData() {
    meetingTitle.setEnabled(false);
    create.setEnabled(false);
  }

  private void submit() {
    if (!create.isEnabled()) return;
    String title = meetingTitle.getText().trim();
    if (title.isEmpty()) {
      meetingTitle.setFocus(true);
      return;
    }
    clearData();
    status.setText(msg.loading());
    this.<String>call(cb -> service.createVisio(instance, channel.id, threadId, title, cb), href -> {
      created.run();
      back();
      URL url = MessageBody.resolveUrl(href);
      if ("https:".equals(url.protocol) || "http:".equals(url.protocol)) {
        DomGlobal.window.open(url.href, "_blank", "noopener,noreferrer");
      }
    }, () -> {
      meetingTitle.setEnabled(true);
      create.setEnabled(true);
    });
  }
}
