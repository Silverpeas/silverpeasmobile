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

package org.silverpeas.mobile.client.apps.resourcesManager.pages;

import org.silverpeas.mobile.client.components.SearchField;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.shared.dto.reservations.*;
import java.util.*;
import org.silverpeas.mobile.client.apps.favorites.pages.widgets.AddToFavoritesButton;
import org.silverpeas.mobile.client.apps.resourcesManager.pages.widgets.AddReservationButton;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.network.rest.*;
import org.silverpeas.mobile.shared.dto.ContentsTypes;

public class ResourcesManagerPage extends BookingPage {
  private final List<ReservationDTO> data = new ArrayList<>();
  private final TextBox query = search(msg.search(), this::display);
  private final ListBox category = new ListBox(), state = new ListBox();
  private final FlowPanel results = panel("bk-results"), filters = panel("bk-filters");
  private final Label period = label("", "bk-period");
  private final Button more = button(msg.more(String.valueOf(windowDays())), "bk-more", this::more);
  private final Button filter = icon(msg.filters(), "bk-filter", () -> {
    filters.setVisible(!filters.isVisible());
    updateFilters();
  });
  private long until;
  private String instance;

  public void setData(List<ReservationDTO> list, long limit) {
    instance = getApp().getApplicationInstance().getId();
    String intro = getApp().getApplicationInstance().getIntroduction();
    if (intro != null && !intro.isEmpty()) {
      HTML introduction = new HTML(intro);
      introduction.setStyleName("app-introduction sp-wysiwyg");
      body.add(introduction);
    }
    body.add(label(msg.mine(), "bk-heading"));
    FlowPanel row = panel("bk-tools");
    row.add(SearchField.wrap(query));
    row.add(filter);
    body.add(row);
    filters.add(category);
    filters.add(state);
    category.getElement().setAttribute("aria-label", msg.allCategories());
    state.getElement().setAttribute("aria-label", msg.allStatuses());
    state.addItem(msg.allStatuses(), "");
    for (String code : new String[]{"V", "A", "R"}) state.addItem(status(code), code);
    category.addChangeHandler(e -> display());
    state.addChangeHandler(e -> display());
    filters.setVisible(false);
    body.add(filters);
    body.add(results);
    body.add(period);
    body.add(more);
    AddToFavoritesButton favorite = new AddToFavoritesButton();
    favorite.init(instance, instance, ContentsTypes.Component.name(), getPageTitle());
    addActionMenu(favorite);
    addActionShortcut(new AddReservationButton());
    append(list, limit);
  }

  private void updateFilters() {
    filter.getElement().setAttribute("aria-expanded", String.valueOf(filters.isVisible()));
    filter.setStyleName("bk-active", category.getSelectedIndex() > 0 || state.getSelectedIndex() > 0);
  }

  private void more() {
    long limit = until + windowDays() * 86400000L;
    new RestMethodCallbackOnlineOnly<List<ReservationDTO>>() {
      public void attempt() {
        super.attempt();
        more.setEnabled(false);
        ServicesLocator.getServiceResourcesManager().getMyReservations(instance, until, limit, this);
      }
      public void onSuccess(RestMethod method, List<ReservationDTO> list) {
        super.onSuccess(method, list);
        more.setEnabled(true);
        append(list, limit);
      }
      public void onFailure(RestMethod method, Throwable t) {
        more.setEnabled(true);
        super.onFailure(method, t);
      }
    }.attempt();
  }

  private void append(List<ReservationDTO> items, long limit) {
    until = limit;
    Set<String> ids = new HashSet<>();
    for (ReservationDTO r : items) ids.add(r.getId());
    data.removeIf(r -> ids.contains(r.getId()));
    data.addAll(items);
    refresh();
  }

  public void saved(ReservationDTO r) {
    data.removeIf(old -> old.getId().equals(r.getId()));
    data.add(r);
    refresh();
  }

  public void deleted(ReservationDTO r) {
    data.removeIf(old -> old.getId().equals(r.getId()));
    refresh();
  }

  private void refresh() {
    data.sort(Comparator.comparing(BookingPage::start));
    String current = category.getSelectedIndex() > 0 ? category.getSelectedValue() : "";
    category.clear();
    category.addItem(msg.allCategories(), "");
    Map<String, String> names = new LinkedHashMap<>();
    for (ReservationDTO r : data) for (ResourceDTO res : r.getResources()) {
      names.put(res.getCategoryId(), res.getCategoryName());
    }
    for (Map.Entry<String, String> entry : names.entrySet()) {
      category.addItem(entry.getValue(), entry.getKey());
      if (current.equals(entry.getKey())) category.setSelectedIndex(category.getItemCount() - 1);
    }
    period.setText(msg.until(day(new Date(until))));
    display();
  }

  private void display() {
    updateFilters();
    results.clear();
    String previous = "";
    String text = query.getText().trim().toLowerCase();
    Date now = new Date();
    Date tomorrow = new Date(now.getTime());
    tomorrow.setDate(tomorrow.getDate() + 1);
    for (ReservationDTO r : data) {
      Date a = start(r), b = end(r);
      if (!b.after(now) || (state.getSelectedIndex() > 0 && !state.getSelectedValue().equals(r.getStatus()))) continue;
      StringBuilder names = new StringBuilder();
      boolean match = category.getSelectedIndex() == 0;
      for (ResourceDTO res : r.getResources()) {
        if (names.length() > 0) names.append(" · ");
        names.append(res.getName());
        match |= category.getSelectedValue().equals(res.getCategoryId());
      }
      if (!match || !(r.getEvenement() + " " + names + " " +
          (r.getReason() == null ? "" : r.getReason())).toLowerCase().contains(text)) continue;
      String day = ISO.format(a);
      if (!previous.equals(day)) {
        String prefix = day.equals(ISO.format(now)) ? msg.today() :
            day.equals(ISO.format(tomorrow)) ? msg.tomorrow() : "";
        results.add(label(prefix.isEmpty() ? day(a) : prefix + " · " + formatDay(a.getTime(), msg.dateLocale(), true), "bk-section"));
        previous = day;
      }
      FlowPanel row = panel("bk-row");
      FlowPanel times = panel("bk-times");
      times.add(label(TIME.format(a), ""));
      times.add(label(TIME.format(b), ""));
      row.add(times);
      FlowPanel summary = panel("bk-grow");
      summary.add(label(r.getEvenement(), "bk-strong"));
      if (!day.equals(ISO.format(b))) summary.add(label(msg.until(day(b)), "bk-muted"));
      summary.add(label(names.toString(), "bk-muted"));
      if (!a.after(now)) summary.add(label(msg.ongoing(), "bk-state bk-live"));
      summary.add(statusLabel(r));
      row.add(summary);
      row.add(label("", "bk-chevron"));
      results.add(clickable(row, () -> {
        ReservationDetailPage page = new ReservationDetailPage();
        page.setData(r);
        page.show();
      }));
    }
    if (results.getWidgetCount() == 0) {
      boolean empty = text.isEmpty() && category.getSelectedIndex() == 0 && state.getSelectedIndex() == 0;
      results.add(label(empty ? msg.none() : msg.noMatch(), "bk-empty"));
      if (empty) results.add(button(msg.addReservation(), "bk-primary", () -> new ReservationPage().show()));
    }
  }
}
