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
import com.google.gwt.safehtml.shared.SafeHtmlUtils;
import com.google.gwt.dom.client.*;
import com.google.gwt.event.dom.client.ClickEvent;
import com.google.gwt.uibinder.client.UiBinder;
import com.google.gwt.uibinder.client.UiField;
import com.google.gwt.uibinder.client.UiHandler;
import com.google.gwt.user.client.Command;
import com.google.gwt.user.client.ui.Anchor;
import com.google.gwt.user.client.ui.FocusPanel;
import com.google.gwt.user.client.ui.HTMLPanel;
import com.google.gwt.user.client.ui.Image;
import com.google.gwt.user.client.ui.Widget;
import org.silverpeas.mobile.client.apps.comments.pages.widgets.CommentsButton;
import org.silverpeas.mobile.client.apps.documents.events.app.DocumentsLoadAttachmentsEvent;
import org.silverpeas.mobile.client.apps.documents.events.app.DocumentsLoadPublicationEvent;
import org.silverpeas.mobile.client.apps.documents.events.pages.navigation.GedItemPublishedEvent;
import org.silverpeas.mobile.client.apps.documents.events.app.DocumentsNextPublicationEvent;
import org.silverpeas.mobile.client.apps.documents.events.app.DocumentsPublishEvent;
import org.silverpeas.mobile.client.apps.documents.events.pages.publication.*;
import org.silverpeas.mobile.client.apps.documents.pages.widgets.*;
import org.silverpeas.mobile.client.apps.documents.resources.DocumentsMessages;
import org.silverpeas.mobile.client.apps.favorites.pages.widgets.AddToFavoritesButton;
import org.silverpeas.mobile.client.apps.news.pages.NewsEditPage;
import org.silverpeas.mobile.client.apps.notifications.pages.widgets.NotifyButton;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.Html5Utils;
import org.silverpeas.mobile.client.common.Notification;
import org.silverpeas.mobile.client.common.PublicationContentHelper;
import org.silverpeas.mobile.client.common.app.View;
import org.silverpeas.mobile.client.common.reconizer.swipe.SwipeEndEvent;
import org.silverpeas.mobile.client.common.reconizer.swipe.SwipeEndHandler;
import org.silverpeas.mobile.client.common.reconizer.swipe.SwipeEvent;
import org.silverpeas.mobile.client.common.reconizer.swipe.SwipeRecognizer;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.components.UnorderedList;
import org.silverpeas.mobile.client.components.AuditTrail;
import org.silverpeas.mobile.client.components.attachments.Attachment;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.client.components.base.widgets.SpeakButton;
import org.silverpeas.mobile.shared.dto.ContentDTO;
import org.silverpeas.mobile.shared.dto.ContentsTypes;
import org.silverpeas.mobile.shared.dto.documents.PublicationDTO;
import org.silverpeas.mobile.shared.dto.documents.SimpleDocumentDTO;
import org.silverpeas.mobile.shared.dto.notifications.NotificationDTO;

public class PublicationPage extends PageContent
    implements View, PublicationNavigationPagesEventHandler, SwipeEndHandler {

  private static PublicationPageUiBinder uiBinder = GWT.create(PublicationPageUiBinder.class);

  private PublicationDTO publication;
  private boolean notifiable;

  @UiField
  HeadingElement title, titleLinkedPublications;
  @UiField
  FocusPanel supercontainer;
  @UiField
  HTMLPanel container;
  @UiField
  UnorderedList attachments, linkedPublications;
  @UiField
  ParagraphElement desc, nbViews;
  @UiField
  AuditTrail auditTrail;
  @UiField
  Image vignette;
  @UiField
  CommentsButton comments;
  @UiField
  Anchor contentLink, files;
  @UiField
  DivElement content;

  @UiField
  HTMLPanel filesButton;

  @UiField(provided = true)
  protected DocumentsMessages msg;

  private NotifyButton notification = new NotifyButton();
  private AddToFavoritesButton favorite = new AddToFavoritesButton();

  private EditButton edit = new EditButton();

  private SpeakButton speak = new SpeakButton();

  private AddFileButton buttonImport = new AddFileButton();
  private DraftOutButton buttonDraftOut = new DraftOutButton();
  private ShareButton share = new ShareButton();
  private ContentDTO contentDTO = null;
  private boolean canImport = false;

  private SwipeRecognizer swipeRecognizer;

  @Override
  public void onSwipeEnd(SwipeEndEvent event) {
    if (!isVisible()) return;
    String direction = "";
    if (event.getDirection() == SwipeEvent.DIRECTION.RIGHT_TO_LEFT) {
      // next
      direction = "right";
    } /*else if (event.getDirection() == SwipeEvent.DIRECTION.LEFT_TO_RIGHT) {
      // previous
      direction = "left";
    }*/
    if (!direction.isEmpty()) {
      EventBus.getInstance().fireEvent(new DocumentsNextPublicationEvent(publication, direction));
    }
  }

  interface PublicationPageUiBinder extends UiBinder<Widget, PublicationPage> {}

  public PublicationPage() {
    msg = GWT.create(DocumentsMessages.class);
    initWidget(uiBinder.createAndBindUi(this));
    supercontainer.getElement().setAttribute("style","min-height:100vh;");
    container.getElement().setId("publication");
    attachments.getElement().setId("attachments");
    linkedPublications.getElement().setId("linkedPublications");
    vignette.addLoadHandler(event -> vignette.setVisible(true));
    vignette.addErrorHandler(event -> vignette.setVisible(false));
    content.setId("content");
    filesButton.getElement().setId("files");
    buttonImport.setId("import");
    buttonDraftOut.setId("publish");
    edit.setId("edit");
    content.getStyle().setDisplay(Style.Display.NONE);
    EventBus.getInstance().addHandler(AbstractPublicationPagesEvent.TYPE, this);
    EventBus.getInstance().addHandler(SwipeEndEvent.getType(), this);
  }

  @Override
  public void stop() {
    super.stop();
    comments.stop();
    EventBus.getInstance().removeHandler(AbstractPublicationPagesEvent.TYPE, this);
    EventBus.getInstance().removeHandler(SwipeEndEvent.getType(), this);
  }

  public String getPublicationId() {
    if (publication != null) return publication.getId();
    return contentDTO == null ? null : contentDTO.getId();
  }

  public void setContent(final ContentDTO content) {
    this.contentDTO = content;
  }

  private void setCanImport(boolean canImport) {
    this.canImport = canImport;
  }

  private void refreshPublication(String id) {
    // send event to controler for retrieve pub infos
    Notification.activityStart();

    ContentDTO content = new ContentDTO();
    content.setId(id);
    content.setType(ContentsTypes.Publication.name());
    EventBus.getInstance().fireEvent(new DocumentsLoadPublicationEvent(content, true));
  }

  @Override
  public void onLoadedPublication(PublicationLoadedEvent event) {
    if (!isVisible()) return;
    Notification.activityStop();
    attachments.clear();
    setCanImport(event.isCanImport());
    boolean refreshed = publication != null && publication.getId().equals(event.getPublication().getId());
    if (publication != null) resetPageActions();
    this.publication = event.getPublication();
    if (refreshed) {
      EventBus.getInstance().fireEvent(new GedItemPublishedEvent(publication));
    }
    ErrorPage.location("contributionId", publication.getId(), publication.getInstanceId());
    this.notifiable = event.isNotifiable();
    display(event.isCommentable(), event.isAbleToStoreContent(), event.getType());
    addActionMenu(favorite);
    if (event.isNotifiable()) {
      addActionMenu(notification);
    }

    if (event.getSharing() > 0) {
      share.init(event.getSharing(), event.getPublication().getInstanceId(),
              event.getPublication().getId(), "Publication", "", "");
      addActionMenu(share);
    }

    addSpeakingCapacity();
    files.setVisible(publication.getContent());
    if (Boolean.parseBoolean(ResourcesManager.getParam("content.display.embedded")) && publication.getContent()) {
      PublicationContentHelper.showContent(publication.getId(), publication.getInstanceId(), content);
      contentLink.setVisible(false);
    } else {
      contentLink.setVisible(publication.getContent());
      files.setVisible(false);
    }
    swipeRecognizer = new SwipeRecognizer(supercontainer);

    if (canImport) {
      buttonImport.init(event.getPublication().getInstanceId(), event.getPublication().getId(), true);
      addActionShortcut(buttonImport);
      if (!ContentsTypes.News.name().equals(event.getType()) &&
          ScanButton.isEnabled()) {
        addActionMenu(new ScanButton(buttonImport));
      }

      if (event.getType().equals(ContentsTypes.News.name())) {
        edit.setCallback(new Command() {
          @Override
          public void execute() {
            NewsEditPage page = new NewsEditPage();
            page.setApp(getApp());
            page.setPublication(event.getPublication());
            page.show();
          }
        });
        addActionMenu(edit);
      }
    }

    if (publication.isDraft() && event.isCanPublish()) {
      buttonDraftOut.setCallback(new Command() {
        @Override
        public void execute() {
          EventBus.getInstance().fireEvent(new DocumentsPublishEvent(publication));
        }
      });
      addActionMenu(buttonDraftOut);
    }
    if (publication.getEditableName() != null) {
      edit.setCallback(() -> editMetadata(null));
      addActionMenu(edit);
    }
    if (publication.isRemovable()) {
      addActionMenu(new DeleteAction(this, publication.getInstanceId(), publication.getId(), false,
          msg.confirmPublication(publication.getName()), msg.removedPublication()));
    }
  }

  private void editMetadata(SimpleDocumentDTO file) {
    PublicationDTO current = publication;
    new EditMetadataPage(current, file, () -> {
      if (isVisible() && publication == current) {
        if (file == null) {
          refreshPublication(current.getId());
        } else {
          EventBus.getInstance().fireEvent(new DocumentsLoadAttachmentsEvent(
              current.getId(), current.getInstanceId()));
        }
      }
    }).show();
  }

  private void addSpeakingCapacity() {
    if (Boolean.parseBoolean(ResourcesManager.getParam("speaking"))) {
      speak.setCallback(new Command() {
        @Override
        public void execute() {
          Element el = Document.get().getElementById("htmlContent");
          String mainText = "";
          if (el != null) {
            IFrameElement c = IFrameElement.as(el);
            mainText = c.getContentDocument().getBody().getInnerText().trim();
          }
          String[] text = {publication.getName(), publication.getDescription(), mainText};
          Html5Utils.readText(text, speak.getEndCallback());
        }
      });
      addActionShortcut(speak);
    }
  }

  @Override
  public void onLoadedPublicationAttachments(final PublicationAttachmentsLoadedEvent event) {
    if (!isVisible()) return;
    attachments.clear();
    files.setVisible(!event.getAttachments().isEmpty());
    for (SimpleDocumentDTO attachment : event.getAttachments()) {
      if (!publication.getNotAllowedDownloads().isEmpty()) {
        attachment.setDownloadable(true);
        for (String idNotAllowed : publication.getNotAllowedDownloads()) {
          if (idNotAllowed.equals(attachment.getId())) {
            attachment.setDownloadable(false);
          }
        }
      } else {
        attachment.setDownloadable(true);
      }
      Attachment a = new Attachment();
      a.setNotifiable(this.notifiable);
      a.setAttachment(attachment);
      a.setSharing(event.getShare());
      if (publication.getEditableFiles().contains(attachment.getId())) {
        a.enableEdit(msg.editFile(), () -> editMetadata(attachment));
      }
      if (publication.getRemovableFiles().contains(attachment.getId())) {
        PublicationDTO current = publication;
        a.enableRemoval(msg.deleteItem(), () -> DeleteAction.confirm(current.getInstanceId(),
            current.getId(), false, attachment.getId(), msg.confirmFile(attachment.getFileName()),
            msg.removedFile(), () -> {
              if (isVisible() && publication == current) {
                EventBus.getInstance().fireEvent(new DocumentsLoadAttachmentsEvent(
                    current.getId(), current.getInstanceId()));
              }
            }));
      }
      attachments.add(a);
    }
    if (event.getAttachments().isEmpty()) {
      files.setVisible(false);
    } else {
      if (event.getAttachments().size() > 1) {
        files.setText(msg.files(event.getAttachments().size()));
      } else {
        files.setText(msg.file());
      }
    }
  }

  @Override
  public void publishedPublication(PublicationPublishedEvent event) {
    title.setInnerText(event.getPublication().getName());
    publication.setName(event.getPublication().getName());
    setPageTitle(SafeHtmlUtils.htmlEscape(event.getPublication().getName()));
  }

  /**
   * Refresh view informations.
   */
  private void display(boolean commentable, boolean ableToStoreContent, String type) {
    if (isVisible()) {
      EventBus.getInstance().fireEvent(new DocumentsLoadAttachmentsEvent(publication.getId(), publication.getInstanceId()));
      setPageTitle(SafeHtmlUtils.htmlEscape(publication.getName()));
      title.setInnerText(publication.getName());
      desc.setInnerText(publication.getDescription());
      desc.getStyle().setProperty("whiteSpace", "pre-line");
      vignette.setVisible(false);
      String vignetteUrl = publication.getVignette();
      if (vignetteUrl != null && !vignetteUrl.trim().isEmpty()) {
        vignette.setUrl(vignetteUrl);
      } else {
        vignette.getElement().removeAttribute("src");
      }

      if (publication.getViewsNumber() == 0) {
        nbViews.setInnerHTML(msg.noview());
      } else if (publication.getViewsNumber() == 1) {
        nbViews.setInnerHTML(msg.view());
      } else {
        nbViews.setInnerHTML(msg.views(publication.getViewsNumber()));
      }

      auditTrail.setCreation(SafeHtmlUtils.fromTrustedString(msg.creation(
          SafeHtmlUtils.htmlEscape(publication.getCreationDate()),
          SafeHtmlUtils.htmlEscape(publication.getCreator()))), publication.getCreatorAvatar());
      if (publication.getUpdater() != null && !publication.getUpdater().trim().isEmpty()
          && publication.getUpdateDate() != null && !publication.getUpdateDate().trim().isEmpty()) {
        auditTrail.setLastUpdate(SafeHtmlUtils.fromTrustedString(msg.lastUpdate(
            SafeHtmlUtils.htmlEscape(publication.getUpdateDate()),
            SafeHtmlUtils.htmlEscape(publication.getUpdater()))), publication.getUpdaterAvatar());
      } else {
        auditTrail.setLastUpdate(null, null);
      }

      if (commentable) {
        String id = publication.getId();
        if (contentDTO != null && contentDTO.getContributionId() != null) {
          id = contentDTO.getContributionId();
        }
        comments.init(id, type, getPageTitle(), publication.getName(),
            publication.getCommentsNumber(), getApp().getApplicationInstance());
        comments.getElement().getStyle().clearDisplay();
      } else {
        comments.getElement().getStyle().setDisplay(Style.Display.NONE);
      }
      if (ableToStoreContent) {
        content.getStyle().clearDisplay();
      } else {
        content.getStyle().setDisplay(Style.Display.NONE);
      }
      // links
      linkedPublications.clear();
      boolean hasLinkedPublications = !ContentsTypes.News.name().equals(type)
          && publication.getLinkedPublications() != null
          && !publication.getLinkedPublications().isEmpty();
      titleLinkedPublications.getStyle().setDisplay(Style.Display.NONE);
      linkedPublications.setVisible(hasLinkedPublications);
      if (hasLinkedPublications) {
        titleLinkedPublications.setInnerText(msg.linkedPublicationsTitle());
        titleLinkedPublications.getStyle().clearDisplay();
        for (PublicationDTO linkedPublication : publication.getLinkedPublications()) {
          LinkedPublicationItem item = new LinkedPublicationItem();
          item.setData(linkedPublication);
          item.setApp(getApp());
          linkedPublications.add(item);
        }
      }
    }
    notification
        .init(publication.getInstanceId(), publication.getId(), NotificationDTO.TYPE_PUBLICATION,
            publication.getName(), getPageTitle());
    favorite
        .init(publication.getInstanceId(), publication.getId(), ContentsTypes.Publication.name(),
            publication.getName());
  }

  @UiHandler("contentLink")
  protected void showContent(ClickEvent event) {
    showPublicationContent(publication.getId(), publication.getInstanceId(), msg.content());
  }

  public static void showWebPageContent(String pubId, String appId, String title) {
    PublicationContentHelper.showContent(pubId, appId, title);
  }
  private static void showPublicationContent(String pubId, String appId, String title) {
    PublicationContentHelper.showContent(pubId, appId, title);
  }
}
