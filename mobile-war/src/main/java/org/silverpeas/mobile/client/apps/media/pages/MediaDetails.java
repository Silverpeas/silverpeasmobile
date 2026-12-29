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
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.apps.media.pages.widgets.MediaItem;
import org.silverpeas.mobile.client.apps.media.resources.MediaMessages;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.shared.dto.media.*;

import org.silverpeas.mobile.client.apps.comments.pages.widgets.CommentsButton;

class MediaDetails extends FlowPanel {
  private final MediaMessages msg = GWT.create(MediaMessages.class);
  private final CommentsButton comments = new CommentsButton();

  MediaDetails(PageContent page, MediaDTO media, String type) {
    label(MediaItem.title(media), "gallery-title");
    if (media.getDescription() != null && !media.getDescription().trim().isEmpty()) {
      label(msg.description(), "gallery-section");
      label(media.getDescription(), "gallery-description");
    }
    label(msg.info(), "gallery-section");
    String site = null;
    if (media instanceof VideoStreamingDTO) {
      VideoStreamingDTO stream = (VideoStreamingDTO) media;
      site = host(stream.getHomepage());
      row(msg.source(), site);
      row(msg.duration(), stream.getDuration());
    } else {
      if (media instanceof PhotoDTO) {
        row(msg.filename(), media.getName());
      } else {
        row(msg.duration(), media instanceof VideoDTO ? ((VideoDTO) media).getDuration() :
            ((SoundDTO) media).getDuration());
        String name = media.getName();
        int dot = name == null ? -1 : name.lastIndexOf('.');
        row(msg.fileFormat(), dot >= 0 ? name.substring(dot + 1).toUpperCase() : media.getMimeType());
      }
      if (media.getSize() > 0) {
        long kb = Math.max(1, media.getSize() / 1024);
        row(msg.weight(), kb < 1024 ? msg.sizeK(String.valueOf(kb)) : msg.sizeM(String.valueOf(kb / 1024)));
      }
      if (media instanceof PhotoDTO) {
        PhotoDTO photo = (PhotoDTO) media;
        dimensions(photo.getSizeL(), photo.getSizeH());
      } else if (media instanceof VideoDTO) {
        VideoDTO video = (VideoDTO) media;
        dimensions(video.getWidth(), video.getHeight());
      }
    }
    row(msg.author(), media.getCreator());
    row(msg.created(), media.getCreationDate());
    if (media.getUpdateDate() != null && (media instanceof PhotoDTO ||
        !media.getUpdateDate().equals(media.getCreationDate()))) {
      row(msg.updated(), media.getUpdateDate() + (media.getUpdater() == null ? "" : " · " + media.getUpdater()));
    }
    if (site != null) {
      Anchor source = new Anchor(msg.openSource(site), ((VideoStreamingDTO) media).getHomepage(), "_blank");
      source.getElement().setAttribute("rel", "noopener noreferrer");
      source.setStyleName("gallery-source");
      add(source);
    }
    if (page.getApp().getApplicationInstance().getCommentable()) {
      comments.init(media.getId(), type, page.getPageTitle(), MediaItem.title(media),
          media.getCommentsNumber(), page.getApp().getApplicationInstance());
      add(comments);
    }
  }

  private static native String host(String url) /*-{
    try {
      var u = new $wnd.URL(url);
      return /^https?:$/.test(u.protocol) ? u.hostname.replace(/^www[.]/, "") : null;
    } catch (e) { return null; }
  }-*/;

  private void dimensions(int width, int height) {
    if (width > 0 && height > 0) row(msg.definition(), msg.dimensions(String.valueOf(width), String.valueOf(height)));
  }

  private void label(String text, String style) {
    Label label = new Label(text);
    label.setStyleName(style);
    add(label);
  }

  private void row(String name, String value) {
    if (value == null || value.isEmpty()) return;
    FlowPanel row = new FlowPanel();
    row.setStyleName("gallery-row");
    row.add(new Label(name));
    row.add(new Label(value));
    add(row);
  }

  void stop() {
    comments.stop();
  }
}
