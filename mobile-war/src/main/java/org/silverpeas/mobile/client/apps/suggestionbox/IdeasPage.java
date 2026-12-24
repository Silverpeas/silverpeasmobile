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

package org.silverpeas.mobile.client.apps.suggestionbox;

import org.silverpeas.mobile.client.common.resources.UiConstants;
import com.google.gwt.core.client.GWT;
import com.google.gwt.i18n.client.NumberFormat;
import com.google.gwt.safehtml.shared.SafeHtmlBuilder;
import org.silverpeas.mobile.client.apps.favorites.pages.widgets.AddToFavoritesButton;
import org.silverpeas.mobile.client.components.base.widgets.SubscriptionButton;
import org.silverpeas.mobile.shared.dto.ContentsTypes;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.common.navigation.PageHistory;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.common.network.rest.RestMethodCallbackOnlineBackground;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.shared.dto.suggestionbox.IdeaDTO.*;
import com.google.gwt.safehtml.shared.SafeHtmlUtils;
import java.util.Collections;
import org.silverpeas.mobile.client.apps.comments.pages.widgets.CommentsButton;
import org.silverpeas.mobile.shared.dto.navigation.ApplicationInstanceDTO;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.app.App;
import org.silverpeas.mobile.client.components.base.widgets.AddButton;
import org.silverpeas.mobile.shared.services.rest.ServiceSuggestionBox;

final class IdeasPage extends PageContent {
  private final IdeaMessages msg = GWT.create(IdeaMessages.class);
  private final ServiceSuggestionBox service = ServicesLocator.getServiceSuggestionBox();
  private final FlowPanel content = new FlowPanel();
  private final Label loading = new Label(msg.loading());
  private final String instance;
  private final String id;
  private int generation;
  private final ApplicationInstanceDTO box;
  private CommentsButton comments;
  private AddButton add;
  private final AddToFavoritesButton favorite = new AddToFavoritesButton();

  IdeasPage(App app, String instance, String id) {
    this.instance = instance;
    this.box = app.getApplicationInstance();
    this.id = id;
    setApp(app);
    setPageTitle(msg.title());
    content.setStyleName("content ui-content ui-body-a idea-list");
    initWidget(content);
    if (id == null) {
      String label = box.getLabel();
      favorite.init(instance, instance, ContentsTypes.Component.name(),
          label == null || label.isEmpty() ? msg.title() : label);
      addActionMenu(favorite);
      SubscriptionButton subscription = new SubscriptionButton();
      subscription.init(instance);
      addActionMenu(subscription);
    }
  }

  @Override protected void onLoad() {
    super.onLoad();
    generation++;
    if (add != null) {
      removeActionShortcut(add);
      add = null;
    }
    content.clear();
    content.add(loading);
    if (id == null) {
      new Load<Listing>() {
        @Override public void attempt() {
          super.attempt();
          service.list(instance, this);
        }
        @Override void render(Listing list) { display(list); }
      }.attempt();
    } else {
      new Load<Idea>() {
        @Override public void attempt() {
          super.attempt();
          service.read(instance, id, this);
        }
        @Override void render(Idea idea) { display(idea); }
      }.attempt();
    }
  }

  private abstract class Load<T> extends RestMethodCallbackOnlineBackground<T> {
    final int ticket = generation;
    abstract void render(T result);
    boolean current() {
      return ticket == generation && PageHistory.getInstance().getCurrent() == IdeasPage.this;
    }
    @Override public void onSuccess(RestMethod method, T result) {
      if (!current()) return;
      content.remove(loading);
      render(result);
    }
    @Override public void onFailure(RestMethod method, Throwable error) {
      if (!current()) return;
      if (method.getStatusCode() == 401) {
        super.onFailure(method, error);
        return;
      }
      content.remove(loading);
      content.add(new Label(msg.unavailable()));
    }
  }

  private void display(Listing list) {
    String label = list.label == null || list.label.isEmpty() ? msg.title() : list.label;
    favorite.init(instance, instance, ContentsTypes.Component.name(), label);
    setPageTitle(SafeHtmlUtils.htmlEscape(label));
    if (list.writable) {
      Choice choice = new Choice();
      choice.id = instance;
      choice.label = list.label;
      add = new AddButton();
      add.setId("add-idea");
      add.getElement().setAttribute("title", msg.create());
      add.setCallback(() -> new CreateIdeaPage(Collections.singletonList(choice), null,
          (request, callback) -> service.create(instance, request, callback), () -> { }).show());
      addActionShortcut(add);
    }
    if (list.items.length == 0) content.add(new Label(msg.empty()));
    for (Idea idea : list.items) {
      Button row = new Button();
      String average = idea.ratingAverage > 0
          ? NumberFormat.getFormat("0.#").format(idea.ratingAverage) + " / " + UiConstants.RATING_STARS : msg.unrated();
      SafeHtmlBuilder html = new SafeHtmlBuilder();
      html.appendHtmlConstant("<span class='idea-title'>").appendEscaped(idea.title)
          .appendHtmlConstant("</span><span class='idea-meta'><span class='idea-author'>")
          .appendEscaped(idea.author == null ? "" : idea.author)
          .appendHtmlConstant("</span><span class='idea-score'><span aria-hidden='true'>★</span> ")
          .appendEscaped(average)
          .appendHtmlConstant("</span><span class='idea-count'><span class='idea-bubble' aria-hidden='true'></span>")
          .append(idea.commentCount)
          .appendHtmlConstant("</span></span>");
      row.setHTML(html.toSafeHtml());
      row.getElement().setAttribute("aria-label", idea.title + ", " + idea.author + ", " +
          msg.average() + " " + average + ", " + msg.commentCount() + " " + idea.commentCount);
      row.setStyleName("idea-row");
      row.addClickHandler(e -> new IdeasPage(getApp(), instance, idea.id).show());
      content.add(row);
    }
  }

  private void display(Idea idea) {
    FlowPanel card = new FlowPanel();
    card.setStyleName("idea-detail");
    Label title = new Label(idea.title);
    title.setStyleName("idea-title");
    card.add(title);
    card.add(new Label(idea.author));
    if (idea.pending) card.add(new Label(msg.pending()));
    card.add(new Label(plainText(idea.content)));
    content.add(card);
    if (idea.validated) {
      content.add(new IdeaFeedback(instance, id, idea.canParticipate));
      if (box.getRights() != null) {
        addComments(idea, box);
      } else {
        // A direct link from Discussion carries only the instance identifier.
        new Load<ApplicationInstanceDTO>() {
          @Override public void attempt() {
            super.attempt();
            ServicesLocator.getServiceNavigation().getApp(instance, id, "Suggestion", this);
          }
          @Override void render(ApplicationInstanceDTO dto) { addComments(idea, dto); }
        }.attempt();
      }
    }
  }

  private void addComments(Idea idea, ApplicationInstanceDTO dto) {
    comments = new CommentsButton();
    comments.init(id, "Suggestion", getPageTitle(), idea.title, idea.commentCount, dto);
    comments.setReadOnly(!idea.canParticipate);
    content.add(comments);
  }

  @Override protected void onUnload() {
    generation++;
    if (comments != null) {
      comments.stop();
      comments = null;
    }
    super.onUnload();
  }

  // Parse desktop rich text in an inert template. Only text reaches the live page.
  private static native String plainText(String html) /*-{
    var t = $doc.createElement('template');
    t.innerHTML = html || '';
    t.content.querySelectorAll('script,style').forEach(function(n) { n.remove(); });
    t.content.querySelectorAll('br,p,li,div,h1,h2,h3,tr').forEach(function(n) {
      n.appendChild($doc.createTextNode('\n'));
    });
    return t.content.textContent.trim();
  }-*/;
}
