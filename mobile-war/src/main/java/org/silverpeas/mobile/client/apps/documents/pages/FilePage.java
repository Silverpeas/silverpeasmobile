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

package org.silverpeas.mobile.client.apps.documents.pages;

import com.google.gwt.core.client.GWT;
import com.google.gwt.dom.client.Element;
import com.google.gwt.core.client.Scheduler;
import com.google.gwt.safehtml.shared.SafeHtmlUtils;
import com.google.gwt.user.client.Command;
import com.google.gwt.user.client.ui.Anchor;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.Frame;
import com.google.gwt.user.client.ui.HTMLPanel;
import com.google.gwt.user.client.ui.Image;
import com.google.gwt.user.client.ui.Label;
import org.silverpeas.mobile.client.apps.documents.resources.DocumentsMessages;
import org.silverpeas.mobile.client.common.network.NetworkHelper;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.components.attachments.Attachment;
import org.silverpeas.mobile.client.components.attachments.AttachmentsManager;
import org.silverpeas.mobile.client.components.base.ActionItem;
import org.silverpeas.mobile.client.components.base.ActionsMenu;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.client.pages.error.ErrorPage;
import org.silverpeas.mobile.shared.dto.documents.PublicationDTO;
import org.silverpeas.mobile.shared.dto.documents.SimpleDocumentDTO;

final class FilePage extends PageContent {
  private static final DocumentsMessages msg = GWT.create(DocumentsMessages.class);
  private final FlowPanel body = new FlowPanel();
  private final SimpleDocumentDTO file;
  private final Attachment row;
  private final Label description = new Label();

  FilePage(PublicationDTO publication, SimpleDocumentDTO file, Attachment row,
      boolean share, boolean notify, Command refreshList) {
    this.file = file;
    this.row = row;
    initWidget(body);
    body.setStyleName("ged-file-page");
    ErrorPage.interaction("openAttachment", file.getId());
    updateTitle();
    if (file.isDownloadable()) {
      FileAction download = new FileAction("download", msg.downloadFile());
      row.configureDownload(download.link);
      addActionMenu(download);
      if (NativeFileShare.supports(file.getFileName(), file.getContentType())) {
        NativeFileShare nativeShare = new NativeFileShare(this, file, download.link.getHref());
        addActionMenu(new FileAction("share", msg.shareFileCopy(), nativeShare::start));
      }
    }
    if (share) {
      addActionMenu(new FileAction("link", msg.createFileLink(), row::shareFile));
    }
    if (notify) {
      addActionMenu(new FileAction("send", msg.notifyFile(), row::notifyFile));
    }
    if (publication.getEditableFiles().contains(file.getId())) {
      addActionMenu(new FileAction("edit", msg.edit(), () ->
          new EditMetadataPage(publication, file, () -> {
            row.refreshMetadata();
            if (isVisible()) updateTitle();
          }).show()));
    }
    if (publication.getRemovableFiles().contains(file.getId())) {
      addActionMenu(new FileAction("remove", msg.deleteItem(), () ->
          DeleteAction.confirm(publication.getInstanceId(), publication.getId(), false, file.getId(),
              msg.confirmFile(file.getFileName()), msg.removedFile(), () -> {
                if (isVisible()) back();
                refreshList.execute();
              })));
    }
  }

  private void updateTitle() {
    setPageTitle(SafeHtmlUtils.htmlEscape(row.getDisplayName()));
    description.setText(file.getDescription());
  }

  @Override
  protected void onLoad() {
    super.onLoad();
    // Page first attaches content to a hidden transition panel. Load the viewer only once visible.
    Scheduler.get().scheduleDeferred(() -> {
      if (!isAttached() || !isVisible() || body.getElement().getOffsetWidth() == 0) return;
      body.clear();
      if (file.isViewable() && NetworkHelper.isOnline()) {
        Label loading = new Label(msg.loadingFile());
        loading.getElement().setAttribute("role", "status");
        body.add(loading);
        Frame viewer = new Frame(AttachmentsManager.viewerUrl(file.getId(), file.getLang()));
        viewer.setTitle(row.getDisplayName());
        viewer.addLoadHandler(event -> {
          loading.removeFromParent();
          if (Boolean.parseBoolean(ResourcesManager.getParam("document.viewer.mobile.enabled", "true"))) {
            customizeViewer(viewer.getElement(), file.isDownloadable(),
                msg.enterViewerFullscreen(), msg.exitViewerFullscreen());
          }
        });
        body.add(viewer);
      } else {
        showDetails();
      }
    });
  }

  private static native void customizeViewer(Element frame, boolean downloadable,
      String enter, String exit) /*-{
    if ($wnd.spMobileViewer) $wnd.spMobileViewer(frame, downloadable, enter, exit);
  }-*/;

  private void showDetails() {
    FlowPanel details = new FlowPanel();
    details.setStyleName("ged-file-details");
    details.add(new Image(row.getIconUrl()));
    details.add(new Label(file.getFileName()));
    details.add(new Label(row.getSizeLabel()));
    details.add(description);
    details.add(new Label(msg.noFilePreview()));
    if (file.isDownloadable()) {
      Anchor download = new Anchor(msg.downloadFile());
      download.setStyleName("btn-validate ui-link");
      row.configureDownload(download);
      details.add(download);
    }
    body.add(details);
  }

  private static final class FileAction extends ActionItem {
    private final Anchor link;

    FileAction(String icon, String label) {
      setId("ged-file-" + icon);
      HTMLPanel item = new HTMLPanel("li", "");
      item.setStyleName("ged-file-action");
      link = new Anchor(label);
      link.setStyleName("ged-file-" + icon);
      link.addClickHandler(event -> ActionsMenu.close(getElement()));
      item.add(link);
      initWidget(item);
    }

    FileAction(String icon, String label, Command action) {
      this(icon, label);
      link.setHref("#");
      link.addClickHandler(event -> {
        event.preventDefault();
        action.execute();
      });
    }
  }
}
