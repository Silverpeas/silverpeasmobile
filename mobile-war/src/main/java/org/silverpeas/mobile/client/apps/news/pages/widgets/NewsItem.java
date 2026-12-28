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

package org.silverpeas.mobile.client.apps.news.pages.widgets;

import com.google.gwt.core.client.GWT;
import com.google.gwt.safehtml.shared.SafeHtmlUtils;
import com.google.gwt.event.dom.client.ClickEvent;
import com.google.gwt.event.dom.client.ClickHandler;
import com.google.gwt.user.client.ui.Anchor;
import com.google.gwt.user.client.ui.Composite;
import com.google.gwt.user.client.ui.Widget;
import com.google.gwt.uibinder.client.UiBinder;
import com.google.gwt.uibinder.client.UiField;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.NavigationShowContentEvent;
import org.silverpeas.mobile.client.apps.news.resources.NewsMessages;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.resources.ApplicationMessages;
import org.silverpeas.mobile.shared.dto.news.NewsDTO;

import java.util.List;

public class NewsItem extends Composite implements ClickHandler {
  interface Binder extends UiBinder<Widget, NewsItem> {}
  private static final Binder binder = GWT.create(Binder.class);
  @UiField Anchor link;
  private static final NewsMessages labels = GWT.create(NewsMessages.class);
  private static final ApplicationMessages app = GWT.create(ApplicationMessages.class);
  private final List<NewsDTO> articles;
  private final int index;

  public NewsItem(List<NewsDTO> articles, int index) {
    this.articles = articles;
    this.index = index;
    NewsDTO data = articles.get(index);
    initWidget(binder.createAndBindUi(this));
    link.setHref("#");
    link.addClickHandler(this);
    String vignette = data.getVignette();
    String image = vignette == null || vignette.isEmpty() ? "" :
        "<img src='" + escape(vignette) + "' alt='' loading='lazy' decoding='async'/>";
    String status = data.getImportant() ? badge("featured", labels.featured()) : "";
    if (data.getManagable()) {
      if (data.getDraft()) status += badge("draft", app.draft());
      else if (data.isScheduled()) status += badge("scheduled", labels.scheduled());
      else if (data.isExpired()) status += badge("expired", labels.expired());
      else if (!data.getVisible()) status += badge("hidden", app.notVisible());
    }
    String title = escape(data.getTitle());
    link.setHTML(image + "<div class='news-row-summary'>" + status + "<h2 title='" + title +
        "'>" + title + "</h2><span class='news-date'>" +
        escape(NewsSelection.date(data)) + "</span></div>");
  }

  private static String escape(String text) {
    return text == null ? "" : SafeHtmlUtils.htmlEscape(text);
  }

  private static String badge(String style, String label) {
    return "<span class='news-badge " + style + "'>" + escape(label) + "</span>";
  }

  @Override
  public void onClick(ClickEvent event) {
    event.preventDefault();
    EventBus.getInstance().fireEvent(new NavigationShowContentEvent(new NewsSelection(articles, index)));
  }
}
