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

import org.silverpeas.mobile.client.pages.error.ErrorPage;
import com.google.gwt.core.client.GWT;
import com.google.gwt.uibinder.client.UiBinder;
import com.google.gwt.uibinder.client.UiField;
import com.google.gwt.user.client.ui.HTML;
import com.google.gwt.safehtml.shared.SafeHtmlUtils;
import org.silverpeas.mobile.client.apps.documents.pages.widgets.EditButton;
import com.google.gwt.user.client.ui.HTMLPanel;
import com.google.gwt.user.client.ui.Widget;
import org.silverpeas.mobile.client.apps.documents.events.app.DocumentsLoadGedItemsEvent;
import org.silverpeas.mobile.client.apps.documents.events.app.DocumentsLoadPublicationEvent;
import org.silverpeas.mobile.client.apps.documents.events.pages.navigation.*;
import org.silverpeas.mobile.client.apps.documents.pages.widgets.AddFileButton;
import org.silverpeas.mobile.client.apps.documents.pages.widgets.ScanButton;
import org.silverpeas.mobile.client.apps.documents.pages.widgets.GedItem;
import org.silverpeas.mobile.client.apps.documents.pages.widgets.ShareButton;
import org.silverpeas.mobile.client.apps.documents.resources.DocumentsMessages;
import org.silverpeas.mobile.client.apps.favorites.pages.widgets.AddToFavoritesButton;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.Notification;
import org.silverpeas.mobile.client.common.app.View;
import org.silverpeas.mobile.client.components.UnorderedList;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.client.resources.ApplicationMessages;
import org.silverpeas.mobile.shared.dto.BaseDTO;
import org.silverpeas.mobile.shared.dto.ContentDTO;
import org.silverpeas.mobile.shared.dto.ContentsTypes;
import org.silverpeas.mobile.shared.dto.documents.PublicationDTO;
import org.silverpeas.mobile.shared.dto.documents.TopicDTO;

import java.util.List;

public class GedNavigationPage extends PageContent implements View, GedNavigationPagesEventHandler {

  private DocumentsMessages msg;

  @UiField HTMLPanel container;
  @UiField UnorderedList list;

  @UiField
  HTML introduction;

  private TopicDTO root;
  private GedNavigationPage parent;
  private boolean refreshOnReturn;
  private String rootTopicId, instanceId;
  private boolean dataLoaded = false;
  private AddToFavoritesButton buttonFavorite = new AddToFavoritesButton();

  private AddFileButton buttonImport = new AddFileButton();
  private ShareButton share = new ShareButton();

  private boolean canImport = false;
  private boolean personnal = false;

  private static GedNavigationPageUiBinder uiBinder = GWT.create(GedNavigationPageUiBinder.class);

  private ApplicationMessages globalMsg = GWT.create(ApplicationMessages.class);

  public void setPersonnal(boolean personnal) {
    this.personnal = personnal;
  }

  interface GedNavigationPageUiBinder extends UiBinder<Widget, GedNavigationPage> {
  }

  public GedNavigationPage() {
    msg = GWT.create(DocumentsMessages.class);
    initWidget(uiBinder.createAndBindUi(this));
    container.getElement().setId("edm");
    buttonImport.setId("import");
    EventBus.getInstance().addHandler(AbstractGedNavigationPagesEvent.TYPE, this);
  }

  @Override
  public void stop() {
    super.stop();
    EventBus.getInstance().removeHandler(AbstractGedNavigationPagesEvent.TYPE, this);
  }

  public void setTopicId(String rootTopicId) {
    Notification.activityStart();
    this.setRootTopicId(rootTopicId);
    setApplicationRoot(rootTopicId == null || "0".equals(rootTopicId));
    ErrorPage.location("folderId", rootTopicId == null ? "0" : rootTopicId, instanceId);
    if (rootTopicId == null) {
      introduction.setHTML(getApp().getApplicationInstance().getIntroduction());
    }
    EventBus.getInstance().fireEvent(new DocumentsLoadGedItemsEvent(instanceId, rootTopicId));
  }

  private void setCanImport(boolean canImport) {
    this.canImport = canImport;
  }

  public void setInstanceId(String instanceId) {
    this.instanceId = instanceId;
  }

  @Override
  public void onLoadedTopics(GedItemsLoadedEvent event) {
    if ((isVisible() && dataLoaded == false) || (isVisible() && event.isForceReload())) {
      setCanImport(event.isCanImport());
      Notification.activityStart();
      list.clear();
      if (dataLoaded) resetPageActions();
      List<BaseDTO> dataItems = event.getTopicsAndPublications();
      for (Object dataItem : dataItems) {
        if (dataItem instanceof TopicDTO && ((TopicDTO) dataItem).isRoot()) {
          if (personnal) {
            setPageTitle(globalMsg.myDocuments());
          } else {
            setPageTitle(SafeHtmlUtils.htmlEscape(((TopicDTO) dataItem).getName()));
            addActionMenu(buttonFavorite);
          }
          root = (TopicDTO) dataItem;
        } else {
          GedItem item = new GedItem();
          item.setData(dataItem);
          list.add(item);
        }
      }
      dataLoaded = true;

      if (root.getId() == null) {
        buttonFavorite.init(instanceId, instanceId, ContentsTypes.Component.name(), root.getName());
        buttonImport.init(instanceId, "0", false);
      } else {
        buttonFavorite.init(instanceId, root.getId(), ContentsTypes.Folder.name(), root.getName());
        buttonImport.init(instanceId, rootTopicId, false);
      }

      if (!personnal && root.isFolderCreationAllowed()) addFolderAction(true);
      if (canImport) {
        addActionShortcut(buttonImport);
        if (ScanButton.isEnabled()) {
          addActionMenu(new ScanButton(buttonImport));
        }
      }

      if (event.getSharing() > 0) {
        share.init(event.getSharing(), instanceId, root.getId(),"Node", "","");
        addActionMenu(share);
      }
      if (!personnal && root.isFolderEditionAllowed()) addFolderAction(false);
      if (root.isRemovable()) {
        addActionMenu(new DeleteAction(this, instanceId, root.getId(), true,
            msg.confirmFolder(root.getName()), msg.removedFolder()));
      }

      Notification.activityStop();
    }

  }

  @Override
  public void onGedItemClicked(GedItemClickEvent event) {
    if (isVisible()) {
      if (event.getGedItem() instanceof TopicDTO) {
        ErrorPage.interaction("selectFolder", ((TopicDTO) event.getGedItem()).getId());
        GedNavigationPage page = new GedNavigationPage();
        page.setApp(getApp());
        page.setInstanceId(instanceId);
        page.parent = this;
        page.setTopicId(((TopicDTO)event.getGedItem()).getId());
        page.setCanImport(canImport);
        page.show();
      } else if (event.getGedItem() instanceof PublicationDTO) {
        ErrorPage.interaction("selectPublication", ((PublicationDTO) event.getGedItem()).getId());
        PublicationPage page = new PublicationPage();
        page.setApp(getApp());
        page.setPageTitle(msg.publicationTitle());
        page.show();

        ContentDTO content = new ContentDTO();
        content.setId(((PublicationDTO) event.getGedItem()).getId());
        content.setType(ContentsTypes.Publication.toString());
        EventBus.getInstance().fireEvent(new DocumentsLoadPublicationEvent(content));
      }
    }
  }

  @Override
  public void onPublicationPublished(GedItemPublishedEvent event) {
    for (int i = 0; i < list.getCount(); i++) {
      GedItem item = (GedItem) list.getWidget(i);
      Object data = item.getData();
      if (data instanceof PublicationDTO) {
        if (event.getPublication().getId().equals(((PublicationDTO) data).getId())) {
          item.setPublicationName(event.getPublication().getName());
        }
      }
    }
  }

  public String getRootTopicId() {
    return rootTopicId;
  }

  public void setRootTopicId(String rootTopicId) {
    this.rootTopicId = rootTopicId;
  }

  void refreshItems() {
    EventBus.getInstance().fireEvent(new DocumentsLoadGedItemsEvent(instanceId, rootTopicId, true));
  }

  private void addFolderAction(boolean create) {
    EditButton action = new EditButton(create ? msg.createFolder() : msg.edit());
    action.setId(create ? "ged-create-folder" : "edit");
    action.setCallback(() -> new EditMetadataPage(instanceId, root, create, () -> {
      if (!create && parent != null) parent.refreshOnReturn = true;
      if (isVisible()) refreshItems();
    }).show());
    addActionMenu(action);
  }

  @Override
  public void setVisible(boolean visible) {
    super.setVisible(visible);
    if (visible && refreshOnReturn) {
      refreshOnReturn = false;
      refreshItems();
    }
  }
}
