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

import com.google.gwt.user.client.Command;
import org.silverpeas.mobile.client.apps.documents.pages.NativeFileShare;
import org.silverpeas.mobile.client.apps.documents.resources.DocumentsMessages;
import org.silverpeas.mobile.client.apps.favorites.pages.widgets.AddToFavoritesButton;
import org.silverpeas.mobile.client.apps.notifications.pages.widgets.NotifyButton;
import org.silverpeas.mobile.client.common.Html5Utils;
import org.silverpeas.mobile.client.common.navigation.ApplicationContext;
import org.silverpeas.mobile.client.common.navigation.LinksManager;
import org.silverpeas.mobile.client.components.base.ActionItem;
import org.silverpeas.mobile.client.components.base.ActionsMenu;
import org.silverpeas.mobile.shared.dto.ContentsTypes;
import java.util.ArrayList;
import java.util.List;

abstract class GalleryPage extends PageContent {
  final MediaMessages msg = GWT.create(MediaMessages.class);
  private final DocumentsMessages files = GWT.create(DocumentsMessages.class);
  private final List<ActionItem> actions = new ArrayList<>();

  private void menu(ActionItem action) {
    actions.add(action);
    addActionMenu(action);
  }

  void configureMenu(MediaDTO media, String type) {
    for (ActionItem action : actions) removeActionMenu(action);
    actions.clear();
    String title = MediaItem.title(media);
    AddToFavoritesButton favorite = new AddToFavoritesButton();
    favorite.init(media.getInstance(), media.getId(), ContentsTypes.Media.name(), title);
    menu(favorite);
    if (getApp().getApplicationInstance().getNotifiable()) {
      NotifyButton notify = new NotifyButton();
      notify.init(media.getInstance(), media.getId(), type, title, title);
      menu(notify);
    }
    String permalink = LinksManager.createMediaPermalink(media.getId());
    if (Html5Utils.canShare(title, title, permalink)) {
      menu(new Action("gallery-link", msg.shareLink(), () -> Html5Utils.share(title, title, permalink)));
    }
    if (media instanceof VideoStreamingDTO || !media.getDownload()) return;
    String url = ApplicationContext.path() + "/services/spmobile/MediaAction?action=view&id="
        + media.getId() + "&instanceId=" + media.getInstance();
    Action download = new Action("gallery-download", files.downloadFile(), null);
    download.link.setHref(url);
    download.link.getElement().setAttribute("download", media.getName());
    if (!(media instanceof PhotoDTO)) {
      download.link.addClickHandler(event -> {
        if (clicked) {
          event.preventDefault();
          return;
        }
        clicked = true;
        com.google.gwt.core.client.Scheduler.get().scheduleFixedDelay(() -> {
          clicked = false;
          return false;
        }, GalleryOptions.downloadDelay());
      });
    }
    menu(download);
    if (NativeFileShare.supports(media.getName(), media.getMimeType())) {
      NativeFileShare share = new NativeFileShare(this, media.getName(), media.getMimeType(), url, media.getDownload());
      menu(new Action("gallery-share", files.shareFileCopy(), share::start));
    }
  }

  static final class Action extends ActionItem {
    final Anchor link;
    Action(String id, String label, Command command) {
      setId(id);
      HTMLPanel item = new HTMLPanel("li", "");
      link = new Anchor(label, "#");
      link.setStyleName("");
      link.addClickHandler(event -> {
        ActionsMenu.close(getElement());
        if (command != null) {
          event.preventDefault();
          command.execute();
        }
      });
      item.add(link);
      initWidget(item);
    }
  }

}
