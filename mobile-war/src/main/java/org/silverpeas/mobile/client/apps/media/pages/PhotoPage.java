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
import org.silverpeas.mobile.shared.dto.media.PhotoDTO;

import org.silverpeas.mobile.shared.dto.comments.CommentDTO;

public class PhotoPage extends PageContent {
  private final MediaMessages msg = GWT.create(MediaMessages.class);
  private final MediaDetails details;
  private final FlowPanel content = new FlowPanel();

  PhotoPage(GalleryViewer viewer, PhotoDTO photo) {
    setApp(viewer.getApp());
    initWidget(content);
    content.setStyleName("gallery-info");
    setPageTitle(msg.info());
    Image preview = new Image(GalleryViewer.preview(photo));
    preview.setAltText(MediaItem.title(photo));
    preview.addClickHandler(e -> back());
    content.add(preview);
    details = new MediaDetails(this, photo, CommentDTO.TYPE_PHOTO);
    content.add(details);
  }

  @Override
  public void stop() {
    details.stop();
    super.stop();
  }
}
