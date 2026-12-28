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

import elemental2.dom.Element;
import jsinterop.base.Js;
import com.google.gwt.safehtml.shared.SafeHtmlBuilder;
import com.google.gwt.user.client.Window;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.common.resources.SearchDefaults;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.shared.dto.search.ResultDTO;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.silverpeas.mobile.client.pages.search.SearchRegistry.*;

final class SearchPicker extends PageContent {
  private final FlowPanel list = new FlowPanel();
  private final TextBox input = new TextBox();
  private final List<Option> options = new ArrayList<>();
  private final List<Option> filtered = new ArrayList<>();
  private final String selected;
  private final Consumer<String> choose;
  private final int batch = SearchModel.positive(ResourcesManager.getParam("search.batch.size"),
      SearchDefaults.INSTANCE.batchSize());

  private static final class Option {
    final String id, name, context, key;
    final int count;
    final ResultDTO app;

    Option(String id, String name, String context, int count, ResultDTO app) {
      this.id = id;
      this.name = name;
      this.context = context;
      this.count = count;
      this.app = app;
      key = normalize(name + " " + context);
    }
  }

  SearchPicker(SearchModel model, boolean spaces, SearchModel.Counts counts, String selected,
      Consumer<String> choose) {
    this.selected = selected;
    this.choose = choose;
    FlowPanel panel = new FlowPanel();
    panel.setStyleName("sp-search sr-picker");
    initWidget(panel);
    setPageTitle(spaces ? msg.chooseSpace() : msg.chooseApp());
    FlowPanel search = new FlowPanel();
    search.setStyleName("sr-query");
    search.add(new HTML(icons.search().getText()));
    String hint = spaces ? msg.findSpace() : msg.findApp();
    input.getElement().setAttribute("placeholder", hint);
    input.getElement().setAttribute("aria-label", hint);
    Js.<Element>uncheckedCast(input.getElement()).addEventListener("input", e -> filter());
    search.add(input);
    Button clear = new Button();
    clear.setHTML(icons.directoryClear().getText());
    clear.getElement().setAttribute("aria-label", msg.clear());
    clear.addClickHandler(e -> {
      input.setText("");
      filter();
      input.setFocus(true);
    });
    search.add(clear);
    panel.add(search);
    panel.add(list);
    Map<String, Integer> values = spaces ? counts.spaces : counts.apps;
    for (Map.Entry<String, Integer> value : values.entrySet()) {
      ResultDTO row = model.scope.get(value.getKey());
      if (row == null) continue;
      options.add(new Option(row.getId(), row.getTitle(), model.context(row),
          value.getValue(), spaces ? null : row));
    }
    options.sort((a, b) -> a.key.compareTo(b.key));
    options.add(0, new Option("", spaces ? msg.allSpaces() : msg.allApps(), "",
        spaces ? counts.total : counts.inSpace, null));
    filter();
  }

  private static native String normalize(String value) /*-{
    return value.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
  }-*/;

  private void filter() {
    String term = normalize(input.getText().trim());
    filtered.clear();
    for (Option option : options) {
      if (option.key.contains(term)) filtered.add(option);
    }
    list.clear();
    if (filtered.isEmpty()) list.add(new Label(msg.noChoice()));
    else append(0);
    if (isAttached()) Window.scrollTo(0, 0);
  }

  private void append(int start) {
    int end = start + Math.min(batch, filtered.size() - start);
    for (int i = start; i < end; i++) {
      Option option = filtered.get(i);
      Button button = new Button();
      button.setStyleName("sr-row sr-app");
      button.getElement().setAttribute("aria-pressed", String.valueOf(selected.equals(option.id)));
      SafeHtmlBuilder html = new SafeHtmlBuilder();
      if (option.app != null) {
        html.appendHtmlConstant(SearchRegistry.resolve(option.app).icon(option.app).getText());
      }
      html.appendHtmlConstant("<span><strong>").appendEscaped(option.name)
          .appendHtmlConstant("</strong>");
      if (!option.context.isEmpty()) {
        html.appendHtmlConstant("<small>").appendEscaped(option.context).appendHtmlConstant("</small>");
      }
      html.appendHtmlConstant("</span><b>").append(option.count).appendHtmlConstant("</b>");
      button.setHTML(html.toSafeHtml());
      button.addClickHandler(e -> clickGesture(() -> {
        input.setFocus(false);
        choose.accept(option.id);
        back();
      }));
      list.add(button);
    }
    if (end < filtered.size()) {
      Button more = new Button();
      more.setStyleName("sr-more");
      more.setText(msg.more());
      more.addClickHandler(e -> { list.remove(more); append(end); });
      list.add(more);
    }
  }
}
