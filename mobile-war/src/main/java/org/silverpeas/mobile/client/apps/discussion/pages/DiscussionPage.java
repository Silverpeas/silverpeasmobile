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

import com.google.gwt.core.client.GWT;
import com.google.gwt.safehtml.shared.SafeHtmlUtils;
import com.google.gwt.user.client.ui.Anchor;
import com.google.gwt.user.client.ui.HTMLPanel;
import org.silverpeas.mobile.client.components.base.ActionItem;
import org.silverpeas.mobile.client.components.base.ActionsMenu;
import com.google.gwt.user.client.ui.Image;
import com.google.gwt.user.client.ui.Button;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.media.pages.PhotoViewerPage;
import org.silverpeas.mobile.client.components.attachments.AttachmentsManager;
import org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.Attachment;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.Label;
import org.silverpeas.mobile.client.apps.discussion.resources.DiscussionMessages;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.app.App;
import org.silverpeas.mobile.client.common.network.rest.RestCallback;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.common.network.rest.RestMethodCallbackOnlineBackground;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.shared.dto.discussion.DiscussionDTO.Channel;
import org.silverpeas.mobile.shared.services.rest.ServiceDiscussion;

import java.util.function.Consumer;

abstract class DiscussionPage extends PageContent {
  final DiscussionMessages msg = GWT.create(DiscussionMessages.class);
  final ServiceDiscussion service = ServicesLocator.getServiceDiscussion();
  final FlowPanel content = new FlowPanel();
  final Label status = new Label();
  final String instance;
  private int generation;
  private boolean active;

  DiscussionPage(App app, String instance) {
    this.instance = instance;
    setApp(app);
    content.setStyleName("content ui-content ui-body-a discussion");
    initWidget(content);
    status.getElement().setAttribute("role", "status");
    status.setStyleName("discussion-status");
    content.add(status);
  }

  void title(String value) {
    setPageTitle(SafeHtmlUtils.htmlEscape(value == null || value.isEmpty() ? msg.title() : value));
  }

  String name(Channel channel) {
    return channel.name == null || channel.name.isEmpty() ? msg.general() : channel.name;
  }

  Button button(String text, Runnable action) {
    Button button = new Button();
    button.setText(text);
    button.addClickHandler(event -> action.run());
    return button;
  }

  static final class ChannelAction extends ActionItem {
    private final Anchor link = new Anchor();

    void setLabel(String label) {
      link.setText(label);
    }

    ChannelAction(String id, String label, Runnable action) {
      setId(id);
      HTMLPanel item = new HTMLPanel("li", "");
      setLabel(label);
      link.setStyleName("discussion-menu-link");
      link.addClickHandler(event -> {
        ActionsMenu.close(getElement());
        action.run();
      });
      item.add(link);
      initWidget(item);
    }
  }

  void actionIcon(Button button, String icon, String label) {
    button.setHTML("<svg aria-hidden='true' viewBox='0 0 24 24'><use href='/silverpeas/discussion/jsp/icons/discussion-icons.svg#"
        + icon + "'/></svg>" + SafeHtmlUtils.htmlEscape(label));
  }

  void addFile(FlowPanel card, Attachment file, boolean image) {
    if (file.url == null || !file.url.startsWith("/silverpeas/")) return;
    if (image) {
      Button open = button("", () -> {
        PhotoViewerPage viewer = new PhotoViewerPage();
        viewer.setApp(getApp());
        viewer.setPageTitle(SafeHtmlUtils.htmlEscape(file.name));
        viewer.addStyleName("discussion-photo-viewer");
        viewer.setDataPhoto(file.url);
        viewer.show();
        viewer.getElement().getStyle().setProperty("top", SpMobil.getMainPage().getHeaderHeight() + "px");
        viewer.getElement().getStyle().setProperty("bottom", SpMobil.getMainPage().getFooterHeight() + "px");
      });
      open.setStyleName("discussion-photo");
      Image preview = new Image(file.url);
      preview.setAltText(file.name);
      open.getElement().appendChild(preview.getElement());
      card.add(open);
      return;
    }
    Anchor link = new Anchor();
    link.setText(file.name);
    link.setHref(file.url);
    link.setTarget("_blank");
    link.getElement().setAttribute("rel", "noopener");
    if (file.id != null && (file.viewable || (file.metadata != null
        && file.metadata.capabilities != null && file.metadata.capabilities.viewable))) {
      String language = file.language != null ? file.language :
          (file.metadata != null ? file.metadata.language : null);
      FlowPanel row = new FlowPanel();
      row.setStyleName("discussion-actions discussion-document");
      row.add(link);
      Button view = button(msg.view(), () ->
          AttachmentsManager.viewDocument(file.id, language, file.name));
      actionIcon(view, "view", msg.view());
      view.getElement().setAttribute("aria-label", msg.view() + " " + file.name);
      row.add(view);
      card.add(row);
    } else {
      card.add(link);
    }
  }

  @Override
  public void setVisible(boolean visible) {
    super.setVisible(visible);
    if (visible) activate();
  }

  @Override
  protected void onLoad() {
    super.onLoad();
    // Returning to the first history entry can reattach it without setVisible(true).
    if (isVisible()) activate();
  }

  private void activate() {
    if (!active) {
      active = true;
      reload();
    }
  }

  void reload() {
    generation++;
    status.setText(msg.loading());
  }

  @Override
  public void hide() {
    active = false;
    generation++;
    super.hide();
  }

  @Override
  public void stop() {
    active = false;
    generation++;
    super.stop();
  }

  abstract void clearData();

  String invalidInput() {
    return msg.invalid();
  }

  Runnable whileActive(Runnable action) {
    int current = generation;
    return () -> {
      if (active && current == generation) action.run();
    };
  }

  // An old response must not repopulate a page after navigation or a revoked grant.
  <T> void call(Consumer<RestCallback<T>> request, Consumer<T> success, Runnable finish) {
    call(request, success, finish, true);
  }

  <T> void call(Consumer<RestCallback<T>> request, Consumer<T> success, Runnable finish,
      boolean currentResource) {
    call(request, success, finish, currentResource, () -> true);
  }

  <T> void call(Consumer<RestCallback<T>> request, Consumer<T> success, Runnable finish,
      boolean currentResource, java.util.function.BooleanSupplier relevant) {
    int current = generation;
    new RestMethodCallbackOnlineBackground<T>() {
      @Override public void attempt() {
        if (active && current == generation && relevant.getAsBoolean()) {
          super.attempt();
          request.accept(this);
        }
      }

      @Override public void onSuccess(RestMethod method, T value) {
        super.onSuccess(method, value);
        if (active && current == generation && relevant.getAsBoolean()) {
          finish.run();
          success.accept(value);
        }
      }

      @Override public void onFailure(RestMethod method, Throwable error) {
        if (!active || current != generation || !relevant.getAsBoolean()) {
          return;
        }
        if (method.getStatusCode() == 401) {
          super.onFailure(method, error);
          return;
        }
        finish.run();
        if (method.getStatusCode() == 403 || method.getStatusCode() == 404) {
          if (currentResource) {
            generation++;
            clearData();
          }
          status.setText(msg.denied());
        } else if (method.getStatusCode() == 409) {
          status.setText(msg.conflict());
        } else {
          status.setText(method.getStatusCode() == 400 && "POST".equals(method.getHTTPMethod())
              ? invalidInput() : msg.failure());
        }
      }
    }.attempt();
  }
}
