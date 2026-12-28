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
import com.google.gwt.user.datepicker.client.CalendarUtil;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.news.resources.NewsMessages;
import org.silverpeas.mobile.shared.dto.ContentDTO;
import org.silverpeas.mobile.shared.dto.ContentsTypes;
import org.silverpeas.mobile.shared.dto.news.NewsDTO;

import java.util.Date;
import java.util.List;

/** Retain the order and contribution identifiers of the authorized list. */
public final class NewsSelection extends ContentDTO {
  private static final NewsMessages labels = GWT.create(NewsMessages.class);
  private final List<NewsDTO> articles;
  private final int index;

  public NewsSelection(List<NewsDTO> articles, int index) {
    this.articles = articles;
    this.index = index;
    NewsDTO article = current();
    setId(article.getId());
    setContributionId(article.getIdNews());
    setInstanceId(article.getInstanceId());
    setType(ContentsTypes.News.name());
  }

  public NewsDTO current() {
    return articles.get(index);
  }

  public NewsSelection adjacent(int offset) {
    int target = index + offset;
    return target < 0 || target >= articles.size() ? null : new NewsSelection(articles, target);
  }

  public static String date(NewsDTO item) {
    if (item.getDisplayTimestamp() == null) return item.getUpdateDate();
    long timestamp = Long.parseLong(item.getDisplayTimestamp());
    Date date = new Date(timestamp);
    Date today = new Date();
    String language = SpMobil.getUser().getLanguage();
    if (CalendarUtil.isSameDate(date, today)) return labels.today(format(timestamp, language, true));
    CalendarUtil.addDaysToDate(today, -1);
    if (CalendarUtil.isSameDate(date, today)) return labels.yesterday(format(timestamp, language, true));
    return format(timestamp, language, false);
  }

  private static native String format(double millis, String language, boolean time) /*-{
    var date = new Date(millis);
    if (time) return date.toLocaleTimeString(language, {hour:'2-digit', minute:'2-digit'});
    var options = {day:'numeric', month:'long'};
    if (date.getFullYear() !== new Date().getFullYear()) options.year = 'numeric';
    return date.toLocaleDateString(language, options);
  }-*/;
}
