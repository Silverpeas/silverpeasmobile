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

package org.silverpeas.mobile.client.pages.search;

import com.google.gwt.user.client.Command;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.common.resources.SearchDefaults;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.shared.dto.search.ResultDTO;

import static org.silverpeas.mobile.client.pages.search.SearchRegistry.msg;

final class SearchFilters extends PageContent {
  private final Button spaces = new Button();
  private final Button apps = new Button();
  private String space, app;
  private SearchModel.Counts counts;
  private final ListBox dates = new ListBox();
  private final Button apply = new Button();
  private final SearchModel model;


  SearchFilters(SearchModel model, Command refresh) {
    this.model = model;
    space = model.space;
    app = model.app;
    FlowPanel panel = new FlowPanel();
    panel.setStyleName("sr-filters");
    initWidget(panel);
    setPageTitle(msg.filters());
    heading(panel, msg.scope());
    panel.add(spaces);
    panel.add(apps);
    spaces.addClickHandler(e -> new SearchPicker(model, true, counts, space, id -> {
      if (!space.equals(id)) app = "";
      space = id;
      update();
    }).show());
    apps.addClickHandler(e -> new SearchPicker(model, false, counts, app, id -> {
      app = id;
      updateLabels();
    }).show());
    heading(panel, msg.period());
    dates.addItem(msg.dates(), "");
    for (String preset : ResourcesManager.getParam("search.period.days",
        SearchDefaults.INSTANCE.periodDays()).split(",")) {
      int days = SearchModel.positive(preset, 0);
      if (days > 0) dates.addItem(msg.days(days), Integer.toString(days));
    }
    select(dates, model.period);
    field(panel, dates, msg.created());
    dates.addChangeHandler(e -> update());
    FlowPanel actions = new FlowPanel();
    actions.setStyleName("sr-actions");
    Button reset = new Button();
    reset.setText(msg.reset());
    reset.addClickHandler(e -> {
      space = app = "";
      dates.setSelectedIndex(0);
      update();
    });
    actions.add(reset);
    actions.add(apply);
    panel.add(actions);
    apply.addClickHandler(e -> {
      model.space = space;
      model.app = app;
      model.period = dates.getSelectedValue();
      model.since = SearchModel.cutoff(model.period);
      back();
      refresh.execute();
    });
    update();
  }

  private void update() {
    counts = model.counts(space, SearchModel.cutoff(dates.getSelectedValue()));
    updateLabels();
  }

  private void updateLabels() {
    label(spaces, msg.space(), space, msg.allSpaces());
    label(apps, msg.app(), app, msg.allApps());
    apply.setText(msg.apply(counts.selected(app)));
  }

  private void label(Button button, String title, String id, String all) {
    ResultDTO row = model.scope.get(id);
    button.setStyleName("sr-choice");
    button.setText(title + "\n" + (row == null ? all : row.getTitle()));
  }

  private static void select(ListBox box, String value) {
    box.setSelectedIndex(0);
    for (int i = 0; i < box.getItemCount(); i++) {
      if (value.equals(box.getValue(i))) box.setSelectedIndex(i);
    }
  }

  private static void heading(FlowPanel panel, String text) {
    Label title = new Label(text);
    title.setStyleName("sr-heading");
    panel.add(title);
  }

  private static void field(FlowPanel panel, ListBox box, String name) {
    panel.add(new Label(name));
    box.getElement().setAttribute("aria-label", name);
    panel.add(box);
  }
}
