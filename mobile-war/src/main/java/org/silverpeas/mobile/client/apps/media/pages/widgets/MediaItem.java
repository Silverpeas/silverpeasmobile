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

package org.silverpeas.mobile.client.apps.media.pages.widgets;

import com.google.gwt.core.client.GWT;
import com.google.gwt.dom.client.ImageElement;
import com.google.gwt.dom.client.SpanElement;
import com.google.gwt.event.dom.client.ClickEvent;
import com.google.gwt.uibinder.client.UiBinder;
import com.google.gwt.uibinder.client.UiField;
import com.google.gwt.uibinder.client.UiHandler;
import com.google.gwt.user.client.ui.Anchor;
import com.google.gwt.user.client.ui.Composite;
import com.google.gwt.user.client.ui.HTMLPanel;
import com.google.gwt.user.client.ui.Widget;
import org.silverpeas.mobile.client.apps.media.events.pages.navigation.MediaItemClickEvent;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.navigation.ApplicationContext;
import org.silverpeas.mobile.shared.dto.media.*;

public class MediaItem extends Composite {

  private MediaDTO data;
  private static MediaItemUiBinder uiBinder = GWT.create(MediaItemUiBinder.class);
  @UiField Anchor link;
  @UiField ImageElement thumb;
  @UiField SpanElement detail, badge;
  @UiField HTMLPanel container;

  interface MediaItemUiBinder extends UiBinder<Widget, MediaItem> {
  }

  public MediaItem() {
    initWidget(uiBinder.createAndBindUi(this));
  }

  public static String title(MediaDTO item) {
    return item.getTitle() == null || item.getTitle().trim().isEmpty() ?
        (item.getName() == null ? "" : item.getName()) : item.getTitle();
  }

  public void setData(MediaDTO data) {
    this.data = data;
    link.setHref("#");
    link.setTitle(title(data));
    link.getElement().setAttribute("aria-label", title(data));
    thumb.setAlt("");
    thumb.setAttribute("loading", "lazy");
    detail.setInnerText(title(data));
    if (!(data instanceof PhotoDTO)) {
      String duration = data instanceof SoundDTO ? ((SoundDTO)data).getDuration() :
          data instanceof VideoDTO ? ((VideoDTO)data).getDuration() : ((VideoStreamingDTO)data).getDuration();
      badge.setInnerText(duration == null ? "" : duration);
      container.addStyleName(data instanceof SoundDTO ? "gallery-audio" : "gallery-video");
    }

    if (data instanceof PhotoDTO) {
      thumb.setSrc( ((PhotoDTO)data).getDataPhoto());
    } else if (data instanceof SoundDTO) {
      thumb.setSrc(ApplicationContext.path() + "/spmobile/icons/files/file-type-sound.svg");

    } else if (data instanceof VideoDTO) {
      String url = ApplicationContext.path() + "/services/";
      url += "gallery/" + ((VideoDTO) data).getInstance() + "/videos/" + ((VideoDTO) data).getId() + "/thumbnail/0";
      thumb.setSrc(url);
    } else if (data instanceof VideoStreamingDTO) {
      String url = ((VideoStreamingDTO) data).getUrlPoster();
      if (url == null || url.isEmpty()) {
        thumb.setSrc(ApplicationContext.path() + "/spmobile/icons/files/file-type-video-ondemand.svg");
      } else {
        thumb.setSrc(url);
      }
    }
  }

  @UiHandler("link")
  protected void onClick(ClickEvent event) {
    event.preventDefault();
    EventBus.getInstance().fireEvent(new MediaItemClickEvent(data));
  }
}
