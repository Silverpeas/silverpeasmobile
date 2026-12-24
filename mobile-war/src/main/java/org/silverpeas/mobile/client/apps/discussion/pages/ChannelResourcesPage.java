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

import org.silverpeas.mobile.client.common.resources.DiscussionConfig;
import com.google.gwt.user.client.Timer;
import com.google.gwt.user.client.ui.*;
import elemental2.dom.DomGlobal;
import org.silverpeas.mobile.client.common.app.App;
import org.silverpeas.mobile.client.common.navigation.LinksManager;
import org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.*;

import java.util.List;

final class ChannelResourcesPage extends DiscussionPage {
  enum Section { PEOPLE, PUBLICATIONS, FILES }

  private static final String DEFAULT_AVATAR = "/silverpeas/directory/jsp/icons/avatar.png";
  private final Channel channel;
  private final Section section;
  private final FlowPanel list = new FlowPanel();
  private final Timer presence = new Timer() {
    @Override public void run() {
      if (DomGlobal.document.hidden) schedule(DiscussionConfig.PRESENCE_MS);
      else participants();
    }
  };

  ChannelResourcesPage(App app, String instance, Channel channel, Section section, String label) {
    super(app, instance);
    this.channel = channel;
    this.section = section;
    title(label + " · # " + name(channel));
    list.setStyleName("discussion-resources");
    content.add(list);
  }

  @Override void clearData() {
    presence.cancel();
    list.clear();
  }

  @Override public void hide() {
    clearData();
    super.hide();
  }

  @Override public void stop() {
    clearData();
    super.stop();
  }

  @Override void reload() {
    super.reload();
    clearData();
    switch (section) {
      case PEOPLE:
        participants();
        break;
      case PUBLICATIONS:
        this.<List<Publication>>call(cb -> service.publications(instance, channel.id, cb), publications -> {
          for (Publication publication : publications) {
            Button link = button(publication.title, () ->
                LinksManager.navigateToPermalink("/silverpeas/Publication/" + publication.id));
            link.setStyleName("discussion-channel");
            list.add(link);
          }
          status.setText(publications.isEmpty() ? msg.noPublications() : "");
        }, () -> {});
        break;
      case FILES:
        this.<List<Attachment>>call(cb -> service.sharedFiles(instance, channel.id, cb), files -> {
          for (Attachment file : files) {
            FlowPanel row = new FlowPanel();
            row.setStyleName("discussion-message");
            addFile(row, file, false);
            if (row.getWidgetCount() > 0) list.add(row);
          }
          status.setText(list.getWidgetCount() == 0 ? msg.noFiles() : "");
        }, () -> {});
        break;
    }
  }

  private void participants() {
    this.<List<Participant>>call(cb -> service.participants(instance, channel.id, cb), people -> {
      list.clear();
      for (Participant person : people) {
        FlowPanel row = new FlowPanel();
        row.setStyleName("discussion-participant");
        row.add(avatar(person.avatar));
        FlowPanel details = new FlowPanel();
        details.add(new Label(person.name));
        Label state = new Label(person.connected ? msg.online() : msg.offline());
        state.setStyleName(person.connected ? "discussion-presence online" : "discussion-presence");
        details.add(state);
        row.add(details);
        list.add(row);
      }
      status.setText(people.isEmpty() ? msg.noParticipants() : "");
    }, () -> presence.schedule(DiscussionConfig.PRESENCE_MS));
  }

  static Image avatar(String path) {
    Image image = new Image();
    image.setAltText("");
    image.getElement().setAttribute("loading", "lazy");
    image.addErrorHandler(event -> {
      if (!image.getUrl().endsWith(DEFAULT_AVATAR)) image.setUrl(DEFAULT_AVATAR);
    });
    String url = path == null || path.isEmpty() ? DEFAULT_AVATAR : path;
    if (!url.startsWith("/silverpeas/") && !url.startsWith("https://") && !url.startsWith("http://")) {
      url = "/silverpeas" + (url.startsWith("/") ? url : "/" + url);
    }
    image.setUrl(url);
    return image;
  }
}
