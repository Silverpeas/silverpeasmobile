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
import com.google.gwt.core.client.Scheduler;
import com.google.gwt.user.client.Window;
import com.google.gwt.safehtml.shared.SafeHtmlUtils;
import com.google.gwt.dom.client.*;
import com.google.gwt.event.dom.client.ClickEvent;
import com.google.gwt.uibinder.client.UiBinder;
import com.google.gwt.uibinder.client.UiField;
import com.google.gwt.uibinder.client.UiHandler;
import com.google.gwt.user.client.Command;
import com.google.gwt.user.client.ui.Anchor;
import com.google.gwt.user.client.ui.Button;
import com.google.gwt.user.client.ui.FlowPanel;
import org.silverpeas.mobile.client.apps.documents.DocumentsApp;
import org.silverpeas.mobile.client.apps.news.pages.widgets.NewsSelection;
import org.silverpeas.mobile.client.apps.news.resources.NewsMessages;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.common.network.rest.RestMethodCallbackOnlineOnly;
import org.silverpeas.mobile.shared.dto.navigation.Apps;
import org.silverpeas.mobile.shared.dto.news.NewsDTO;
import java.util.List;
import com.google.gwt.user.client.ui.FocusPanel;
import com.google.gwt.user.client.ui.HTMLPanel;
import com.google.gwt.user.client.ui.Image;
import com.google.gwt.user.client.ui.Widget;
import org.silverpeas.mobile.client.apps.comments.pages.widgets.CommentsButton;
import org.silverpeas.mobile.client.apps.documents.events.app.DocumentsLoadAttachmentsEvent;
import org.silverpeas.mobile.client.apps.documents.events.app.DocumentsLoadPublicationEvent;
import org.silverpeas.mobile.client.apps.documents.events.pages.navigation.GedItemPublishedEvent;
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
    implements View, PublicationNavigationPagesEventHandler {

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
  private boolean embeddedContent;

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

  @UiField AuditTrail byline;
  @UiField FlowPanel articleNav;
  @UiField Button previousArticle, nextArticle;
  private static final NewsMessages newsMessages = GWT.create(NewsMessages.class);
  private NewsSelection selection;
  private boolean article;

  @UiHandler("previousArticle")
  void previous(ClickEvent event) {
    openAdjacent(-1);
  }

  @UiHandler("nextArticle")
  void next(ClickEvent event) {
    openAdjacent(1);
  }

  private void openAdjacent(int offset) {
    if (selection == null || !isVisible()) return;
    NewsSelection target = selection.adjacent(offset);
    if (target != null) ((DocumentsApp) getApp()).replaceArticle(target);
  }

  private void displayArticle() {
    container.addStyleName("news-article");
    showAuthor(publication.getCreationDate());
    if (contentDTO instanceof NewsSelection) {
      selectArticle((NewsSelection) contentDTO);
      return;
    }
    // A permalink, notification or home-page shortcut has no list context.
    PublicationDTO current = publication;
    new RestMethodCallbackOnlineOnly<List<NewsDTO>>() {
      @Override
      public void attempt() {
        super.attempt();
        ServicesLocator.getServiceNews().getNews(current.getInstanceId(), this);
      }

      @Override
      public void onSuccess(RestMethod method, List<NewsDTO> articles) {
        super.onSuccess(method, articles);
        if (publication != current || !isAttached()) return;
        for (int i = 0; i < articles.size(); i++) {
          if (current.getId().equals(articles.get(i).getId())) {
            selectArticle(new NewsSelection(articles, i));
            break;
          }
        }
      }
    }.attempt();
  }

  private void showAuthor(String date) {
    byline.setVisible(true);
    byline.setCreation(SafeHtmlUtils.fromTrustedString(
        SafeHtmlUtils.htmlEscape(publication.getCreator()) + "<br><span>" +
            SafeHtmlUtils.htmlEscape(date) + "</span>"), publication.getCreatorAvatar());
  }

  private void selectArticle(NewsSelection article) {
    selection = article;
    showAuthor(NewsSelection.date(article.current()));
    setNeighbor(previousArticle, newsMessages.previousArticle(), article.adjacent(-1));
    setNeighbor(nextArticle, newsMessages.nextArticle(), article.adjacent(1));
    articleNav.setVisible(previousArticle.isVisible() || nextArticle.isVisible());
  }

  private void setNeighbor(Button button, String label, NewsSelection neighbor) {
    button.setVisible(neighbor != null);
    if (neighbor != null) {
      button.setHTML("<strong>" + SafeHtmlUtils.htmlEscape(label) + "</strong><span>" +
          SafeHtmlUtils.htmlEscape(neighbor.current().getTitle()) + "</span>");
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
    filesButton.setVisible(false);
    buttonImport.setId("import");
    buttonDraftOut.setId("publish");
    edit.setId("edit");
    content.getStyle().setDisplay(Style.Display.NONE);
    EventBus.getInstance().addHandler(AbstractPublicationPagesEvent.TYPE, this);
  }

  @Override
  public void stop() {
    super.stop();
    comments.stop();
    EventBus.getInstance().removeHandler(AbstractPublicationPagesEvent.TYPE, this);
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
    article = ContentsTypes.News.name().equals(event.getType()) ||
        publication.getInstanceId().startsWith(Apps.quickinfo.name());
    if (refreshed) {
      EventBus.getInstance().fireEvent(new GedItemPublishedEvent(publication));
    }
    ErrorPage.location("contributionId", publication.getId(), publication.getInstanceId());
    this.notifiable = event.isNotifiable();
    filesButton.setVisible(false);
    embeddedContent = event.isAbleToStoreContent() && publication.getContent()
        && Boolean.parseBoolean(ResourcesManager.getParam("content.display.embedded"));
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
    Element previous = content.getElementsByTagName("iframe").getItem(0);
    if (previous != null) previous.removeFromParent();
    contentLink.setVisible(publication.getContent() && !embeddedContent);
    if (embeddedContent) {
      PublicationContentHelper.showContent(publication.getId(), publication.getInstanceId(), content);
    }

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
      edit.setCallback(this::editPublication);
      addActionMenu(edit);
    }
    if (publication.isRemovable()) {
      addActionMenu(new DeleteAction(this, publication.getInstanceId(), publication.getId(), false,
          msg.confirmPublication(publication.getName()), msg.removedPublication()));
    }
  }

  private void editPublication() {
    PublicationDTO current = publication;
    new EditMetadataPage(current, null, () -> {
      if (isVisible() && publication == current) refreshPublication(current.getId());
    }).show();
  }

  private Integer attachmentScroll;

  @Override
  protected void onLoad() {
    super.onLoad();
    if (attachmentScroll != null) {
      Scheduler.get().scheduleDeferred(() -> {
        if (isVisible() && isAttached() && getElement().getOffsetWidth() > 0 && attachmentScroll != null) {
          Window.scrollTo(0, attachmentScroll);
          attachmentScroll = null;
        }
      });
    }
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
    int count = event.getAttachments().size();
    filesButton.setVisible(embeddedContent && count > 0);
    if (embeddedContent && count > 0) {
      files.setText(count == 1 ? msg.file() : msg.files(count));
    }
    for (SimpleDocumentDTO attachment : event.getAttachments()) {
      attachment.setDownloadable(!publication.getNotAllowedDownloads().contains(attachment.getId()));
      Attachment a = new Attachment();
      a.setAttachment(attachment);
      PublicationDTO current = publication;
      a.openWith(() -> clickGesture(() -> {
        if (!isVisible() || publication != current) return;
        attachmentScroll = Window.getScrollTop();
        new FilePage(current, attachment, a, event.getShare() != 0, notifiable, () -> {
          if (isVisible() && publication == current) {
            EventBus.getInstance().fireEvent(new DocumentsLoadAttachmentsEvent(
                current.getId(), current.getInstanceId()));
          }
        }).show();
      }));
      attachments.add(a);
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

      if (article) {
        displayArticle();
      } else {
        auditTrail.setCreation(SafeHtmlUtils.fromTrustedString(msg.creation(
          SafeHtmlUtils.htmlEscape(publication.getCreationDate()),
          SafeHtmlUtils.htmlEscape(publication.getCreator()))), publication.getCreatorAvatar());
      }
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
