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

import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.apps.media.pages.widgets.MediaItem;
import org.silverpeas.mobile.shared.dto.media.*;

import org.silverpeas.mobile.shared.dto.comments.CommentDTO;

import org.silverpeas.mobile.client.common.app.App;
import org.silverpeas.mobile.client.common.navigation.ApplicationContext;
import org.silverpeas.mobile.shared.dto.notifications.NotificationDTO;
import java.util.ArrayList;
import java.util.List;

public final class MediaPlayerPage extends GalleryPage {
  private final List<MediaDTO> album;
  private final FlowPanel content = new FlowPanel();
  private final FlowPanel stage = new FlowPanel();
  private final Button previous = new Button();
  private final Button next = new Button();
  private final Label position = new Label();
  private MediaDetails details;
  private int index;

  public static void open(App app, List<MediaDTO> items, MediaDTO item) {
    MediaPlayerPage page = new MediaPlayerPage(items);
    page.setApp(app);
    page.setPageTitle(item instanceof SoundDTO ? page.msg.audio() :
        item instanceof VideoDTO ? page.msg.videoTitle() : page.msg.streamTitle());
    page.show();
    page.display(items.indexOf(item));
  }

  private MediaPlayerPage(List<MediaDTO> items) {
    album = new ArrayList<>(items);
    initWidget(content);
    content.setStyleName("gallery-info gallery-player");
    stage.setStyleName("gallery-player-stage");
    content.add(stage);
    if (album.size() > 1) {
      FlowPanel navigation = new FlowPanel();
      navigation.setStyleName("gallery-step");
      previous.setText(msg.previousMedia());
      next.setText(msg.nextMedia());
      previous.addClickHandler(e -> display(index - 1));
      next.addClickHandler(e -> display(index + 1));
      position.getElement().setAttribute("aria-live", "polite");
      navigation.add(previous);
      navigation.add(position);
      navigation.add(next);
      content.add(navigation);
    }
  }

  private void display(int target) {
    if (target < 0 || target >= album.size()) return;
    index = target;
    MediaDTO media = album.get(index);
    if (details != null) {
      details.stop();
      details.removeFromParent();
    }
    release();
    previous.setEnabled(index > 0);
    next.setEnabled(index + 1 < album.size());
    position.setText((index + 1) + " / " + album.size());
    String commentType;
    String notificationType;
    if (media instanceof PhotoDTO) {
      setPageTitle(msg.photoTitle());
      commentType = CommentDTO.TYPE_PHOTO;
      notificationType = NotificationDTO.TYPE_PHOTO;
      Image photo = new Image(GalleryViewer.preview((PhotoDTO) media));
      photo.setAltText(MediaItem.title(media));
      photo.addClickHandler(e -> {
        List<PhotoDTO> photos = new ArrayList<>();
        for (MediaDTO item : album) if (item instanceof PhotoDTO) photos.add((PhotoDTO) item);
        GalleryViewer.open(getApp(), photos, (PhotoDTO) media);
      });
      stage.add(photo);
    } else if (media instanceof VideoStreamingDTO) {
      setPageTitle(msg.streamTitle());
      commentType = CommentDTO.TYPE_STREAMING;
      notificationType = NotificationDTO.TYPE_STREAMING;
      String url = ((VideoStreamingDTO) media).getUrl();
      if (url == null || url.isEmpty()) {
        stage.add(new Label(msg.unavailable()));
      } else {
        Frame frame = new Frame();
        frame.setTitle(MediaItem.title(media));
        frame.getElement().setAttribute("allowfullscreen", "");
        frame.setUrl(url);
        stage.add(frame);
      }
    } else {
      boolean video = media instanceof VideoDTO;
      setPageTitle(video ? msg.videoTitle() : msg.audio());
      commentType = video ? CommentDTO.TYPE_VIDEO : CommentDTO.TYPE_SOUND;
      notificationType = video ? NotificationDTO.TYPE_VIDEO : NotificationDTO.TYPE_SOUND;
      String base = ApplicationContext.path() + "/services/gallery/" + media.getInstance() +
          (video ? "/videos/" : "/sounds/") + media.getId();
      HTMLPanel player = new HTMLPanel(video ? "<video playsinline></video>" : "<audio></audio>");
      player.setStyleName(video ? "gallery-movie" : "gallery-track-audio");
      com.google.gwt.dom.client.MediaElement element = player.getElement().getFirstChildElement().cast();
      element.setControls(true);
      element.setPreload("metadata");
      element.setAttribute("controlsList", "nodownload");
      element.setAttribute("aria-label", MediaItem.title(media));
      if (video) element.setAttribute("poster", base + "/thumbnail/0");
      element.setSrc(base + "/content");
      stage.add(player);
    }
    details = new MediaDetails(this, media, commentType);
    content.add(details);
    configureMenu(media, notificationType);
  }

  private void release() {
    pause(stage.getElement(), true);
    stage.clear();
  }

  private static native void pause(com.google.gwt.dom.client.Element stage, boolean release) /*-{
    var player = stage.querySelector("video,audio");
    if (player) {
      player.pause();
      if (release) { player.removeAttribute("src"); player.load(); }
    }
    var frame = stage.querySelector("iframe");
    if (frame && frame.hasAttribute("src")) {
      frame.dataset.source = frame.getAttribute("src");
      frame.removeAttribute("src");
    }
  }-*/;

  private static native void restore(com.google.gwt.dom.client.Element stage) /*-{
    var frame = stage.querySelector("iframe");
    if (frame && frame.dataset.source && !frame.hasAttribute("src")) frame.src = frame.dataset.source;
  }-*/;

  @Override
  public void setVisible(boolean visible) {
    super.setVisible(visible);
    if (visible) restore(stage.getElement());
    else pause(stage.getElement(), false);
  }

  @Override
  public void stop() {
    release();
    if (details != null) details.stop();
    super.stop();
  }
}
