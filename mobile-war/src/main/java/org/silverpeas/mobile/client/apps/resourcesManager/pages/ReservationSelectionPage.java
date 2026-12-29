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
import org.silverpeas.mobile.client.apps.resourcesManager.events.app.SaveReservationEvent;
import org.silverpeas.mobile.client.common.EventBus;

public class ReservationSelectionPage extends BookingPage {
  private final ReservationDTO draft;
  private final Map<String, List<ResourceDTO>> groups = new LinkedHashMap<>();
  private final Map<String, ResourceDTO> selected = new LinkedHashMap<>();
  private final Set<String> collapsed = new HashSet<>();
  private final TextBox query = search(msg.searchResource(), this::display);
  private final FlowPanel results = panel("bk-results");
  private final Button submit = button("", "bk-primary bk-sticky", this::submit);
  private final Label warning = label(msg.missing(), "bk-empty");
  private final int depth;

  public ReservationSelectionPage(ReservationDTO item, boolean fromDetail) {
    draft = item;
    depth = fromDetail ? 3 : 2;
    setPageTitle(msg.resourcesSelection());
    FlowPanel summary = panel("bk-row bk-summary");
    FlowPanel dates = panel("bk-grow");
    dates.add(label(day(start(item)), "bk-strong"));
    dates.add(label(range(item), ""));
    summary.add(dates);
    summary.add(icon(msg.changeSlot(), "bk-edit", this::back));
    body.add(summary);
    FlowPanel tools = panel("bk-tools");
    tools.add(SearchField.wrap(query));
    body.add(tools);
    body.add(warning);
    body.add(results);
    body.add(submit);
  }

  public int depth() { return depth; }
  public void ready() { update(); }

  public void setResources(List<ResourceDTO> resources) {
    Set<String> requested = new HashSet<>();
    if (draft.getResources() != null) {
      for (ResourceDTO res : draft.getResources()) requested.add(res.getId());
    }
    groups.clear();
    selected.clear();
    for (ResourceDTO res : resources) {
      groups.computeIfAbsent(res.getCategoryId(), k -> new ArrayList<>()).add(res);
      if (requested.contains(res.getId())) selected.put(res.getId(), res);
    }
    warning.setVisible(!groups.isEmpty() && requested.size() > selected.size());
    display();
    update();
  }

  private void update() {
    int count = selected.size();
    submit.setText(draft.getId() != null ? msg.save(String.valueOf(count)) :
        count == 1 ? msg.bookOne() : msg.book(String.valueOf(count)));
    submit.setEnabled(count > 0);
    submit.setVisible(!groups.isEmpty());
    draft.setResources(new ArrayList<>(selected.values()));
  }

  private void display() {
    results.clear();
    String key = query.getText().trim().toLowerCase();
    for (Map.Entry<String, List<ResourceDTO>> group : groups.entrySet()) {
      String id = group.getKey();
      List<ResourceDTO> matches = new ArrayList<>();
      for (ResourceDTO res : group.getValue()) {
        String desc = res.getDescription() == null ? "" : res.getDescription();
        if ((res.getName() + " " + desc + " " + res.getCategoryName()).toLowerCase().contains(key)) matches.add(res);
      }
      if (matches.isEmpty()) continue;
      FlowPanel rows = panel("bk-items");
      boolean open = !collapsed.contains(id) || !key.isEmpty();
      Button header = new Button();
      header.setText(matches.get(0).getCategoryName() + " (" + matches.size() + ")");
      header.setStyleName("bk-section bk-category");
      header.getElement().setAttribute("aria-expanded", String.valueOf(open));
      header.addClickHandler(e -> {
        boolean expand = !rows.isVisible();
        if (expand) collapsed.remove(id); else collapsed.add(id);
        rows.setVisible(expand);
        header.getElement().setAttribute("aria-expanded", String.valueOf(expand));
      });
      results.add(header);
      rows.setVisible(open);
      results.add(rows);
      for (ResourceDTO res : matches) rows.add(resourceRow(res));
    }
    if (results.getWidgetCount() == 0) {
      results.add(label(groups.isEmpty() ? msg.unavailable() : msg.noMatch(), "bk-empty"));
      if (groups.isEmpty()) results.add(button(msg.changeSlot(), "bk-more", this::back));
    }
  }

  private Widget resourceRow(ResourceDTO res) {
    FlowPanel line = panel("bk-row bk-resource");
    FlowPanel name = panel("bk-grow");
    name.add(label(res.getName(), "bk-strong"));
    String description = res.getDescription();
    if (description != null && !description.trim().isEmpty()) name.add(label(description, "bk-muted"));
    if ("A".equals(res.getReservationStatus())) name.add(label(msg.approval(), "bk-state bk-A"));
    line.add(name);
    line.add(label("", "bk-mark"));
    FocusPanel target = new FocusPanel(line);
    target.setStyleName("bk-target");
    target.getElement().setAttribute("role", "checkbox");
    Runnable refresh = () -> {
      boolean checked = selected.containsKey(res.getId());
      line.setStyleName("bk-selected", checked);
      target.getElement().setAttribute("aria-checked", String.valueOf(checked));
    };
    Runnable toggle = () -> {
      if (selected.remove(res.getId()) == null) selected.put(res.getId(), res);
      refresh.run();
      update();
    };
    activate(target, toggle);
    refresh.run();
    return target;
  }

  private void submit() {
    if (selected.isEmpty()) return;
    submit.setEnabled(false);
    SaveReservationEvent event = new SaveReservationEvent();
    event.setData(draft);
    EventBus.getInstance().fireEvent(event);
  }
}
