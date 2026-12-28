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

import com.google.gwt.core.client.GWT;
import com.google.gwt.core.client.Scheduler;
import com.google.gwt.event.dom.client.KeyCodes;
import com.google.gwt.i18n.client.DateTimeFormat;
import com.google.gwt.safehtml.shared.SafeHtmlBuilder;
import com.google.gwt.uibinder.client.UiBinder;
import com.google.gwt.uibinder.client.UiField;
import com.google.gwt.user.client.Window;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.common.resources.SearchDefaults;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.common.network.rest.RestMethodCallbackOnlineOnly;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.shared.dto.ContentsTypes;
import org.silverpeas.mobile.shared.dto.search.ResultDTO;
import java.util.*;
import elemental2.dom.Element;
import jsinterop.base.Js;
import org.silverpeas.mobile.client.components.Snackbar;

import static org.silverpeas.mobile.client.pages.search.SearchRegistry.*;

public class SearchResultPage extends PageContent {
  interface Binder extends UiBinder<FlowPanel, SearchResultPage> {}
  private static final Binder binder = GWT.create(Binder.class);
  @UiField FlowPanel tabs, list, summary;
  @UiField Label count;
  @UiField TextBox input;
  @UiField Button submit, clear, filter;
  private final SearchModel model = new SearchModel();
  private final List<SearchModel.Hit> visible = new ArrayList<>();
  private String query = "", category = "";
  private int scrollTop, generation;
  private final int batch = SearchModel.positive(ResourcesManager.getParam("search.batch.size"),
      SearchDefaults.INSTANCE.batchSize());

  public SearchResultPage() {
    initWidget(binder.createAndBindUi(this));
    setPageTitle(msg.title());
    input.getElement().setAttribute("placeholder", msg.hint());
    input.getElement().setAttribute("enterkeyhint", "search");
    input.getElement().setAttribute("aria-label", msg.title());
    input.getElement().setAttribute("autocomplete", "off");
    Js.<Element>uncheckedCast(input.getElement()).addEventListener("input", e -> edit());
    input.addKeyDownHandler(e -> {
      if (e.getNativeKeyCode() == KeyCodes.KEY_ENTER) search();
    });
    submit.setHTML(icons.search().getText());
    submit.getElement().setAttribute("aria-label", msg.hint());
    submit.addClickHandler(e -> search());
    clear.setHTML(icons.directoryClear().getText());
    clear.getElement().setAttribute("aria-label", msg.clear());
    clear.addClickHandler(e -> {
      input.setText("");
      edit();
      focusQuery();
    });
    filter.addClickHandler(e -> new SearchFilters(model, () -> {
      category = "";
      render();
    }).show());
  }

  private final SearchHistory history = new SearchHistory();

  @Override public boolean requiresImmediateFocus() {
    return true;
  }

  public void open() {
    show();
    edit();
    focusQuery();
  }

  private void resetView() {
    tabs.setVisible(false);
    summary.setVisible(false);
    clear.setVisible(!input.getText().isEmpty());
    list.clear();
    scrollTop = 0;
    Window.scrollTo(0, 0);
  }

  private void edit() {
    generation++;
    resetView();
    String text = input.getText().trim();
    List<String> matches = history.matching(text);
    if (matches.isEmpty()) {
      if (text.isEmpty()) status("sr-welcome", msg.prompt(), msg.examples());
      return;
    }
    FlowPanel heading = new FlowPanel();
    heading.setStyleName("sr-recent-heading");
    heading.add(new Label(msg.recent()));
    if (text.isEmpty()) {
      Button erase = new Button();
      erase.setText(msg.clear());
      erase.addClickHandler(e -> forget(null));
      heading.add(erase);
    }
    list.add(heading);
    for (String term : matches) {
      FlowPanel row = new FlowPanel();
      row.setStyleName("sr-recent");
      Button recall = new Button();
      SafeHtmlBuilder html = new SafeHtmlBuilder();
      mark(html, term, text);
      recall.setHTML(html.toSafeHtml());
      recall.addClickHandler(e -> {
        input.setText(term);
        search();
      });
      Button remove = new Button();
      remove.setHTML(icons.directoryClear().getText());
      remove.getElement().setAttribute("aria-label", msg.forget(term));
      remove.addClickHandler(e -> forget(term));
      row.add(recall);
      row.add(remove);
      list.add(row);
    }
  }

  private void forget(String term) {
    if (!history.remove(term)) Snackbar.showWithCloseButton(msg.storageError(), Snackbar.INFO);
    edit();
    input.setFocus(true);
  }

  private void status(String style, String title, String detail) {
    FlowPanel panel = new FlowPanel();
    panel.setStyleName("sr-status " + style);
    panel.getElement().setAttribute("role", "status");
    panel.add(new Label(title));
    if (detail != null) panel.add(new Label(detail));
    list.add(panel);
  }

  public void focusQuery() {
    Window.scrollTo(0, 0);
    input.setFocus(true);
    input.selectAll();
  }

  private abstract class SearchCallback extends RestMethodCallbackOnlineOnly<List<ResultDTO>> {
    private final int token = generation;

    @Override protected boolean useGlobalActivity() {
      return false;
    }

    @Override public void onFailure(RestMethod method, Throwable error) {
      if (token != generation) return;
      resetView();
      super.onFailure(method, error);
    }
  }

  private void search() {
    String text = input.getText().trim();
    if (text.isEmpty()) {
      edit();
      focusQuery();
      return;
    }
    final int request = ++generation;
    category = "";
    input.setFocus(false);
    resetView();
    if (!history.add(text)) Snackbar.showWithCloseButton(msg.storageError(), Snackbar.INFO);
    status("sr-loading", msg.loading(), null);
    new SearchCallback() {
      @Override public void attempt() {
        super.attempt();
        ServicesLocator.getServiceSearch().search(text, this);
      }
      @Override public void onSuccess(RestMethod method, List<ResultDTO> results) {
        super.onSuccess(method, results);
        if (request != generation) return;
        Set<String> components = new HashSet<>();
        for (ResultDTO row : results) {
          if (SearchRegistry.resolve(row) != null) components.add(row.getComponentId());
        }
        new SearchCallback() {
          @Override public void attempt() {
            super.attempt();
            ServicesLocator.getServiceSearch().scope(text, components, this);
          }
          @Override public void onSuccess(RestMethod method, List<ResultDTO> scope) {
            super.onSuccess(method, scope);
            if (request != generation) return;
            query = text;
            model.space = model.app = model.period = model.since = "";
            model.scope.clear();
            for (ResultDTO entry : scope) model.scope.put(entry.getId(), entry);
            model.load(query, results);
            render();
          }
        }.attempt();
      }
    }.attempt();
  }

  private void render() {
    scrollTop = 0;
    if (isVisible() && isAttached()) Window.scrollTo(0, 0);
    Set<String> available = new HashSet<>();
    visible.clear();
    for (SearchModel.Hit hit : model.hits) {
      if (!model.matches(hit, model.space, model.app, model.since)) continue;
      available.add(hit.rule.label);
      if (category.isEmpty() || category.equals(hit.rule.label)) visible.add(hit);
    }
    tabs.clear();
    tabs.setVisible(available.size() > 1);
    tab("", msg.all());
    for (SearchRegistry rule : rules) {
      if (available.remove(rule.label)) tab(rule.label, rule.label);
    }
    int n = visible.size();
    count.setText(n == 1 ? msg.one() : msg.many(n));
    int active = (model.app.isEmpty() ? 0 : 1) + (model.space.isEmpty() ? 0 : 1) +
        (model.period.isEmpty() ? 0 : 1);
    filter.setText(msg.filter() + (active > 0 ? " (" + active + ")" : ""));
    summary.setVisible(n > 0 || active > 0);
    list.clear();
    if (n > 0) {
      append(0);
    } else {
      status("sr-none", msg.noResults(), active > 0 ? msg.empty() : msg.spelling());
      Button change = new Button();
      change.setStyleName("sr-change");
      change.setText(msg.changeQuery());
      change.addClickHandler(e -> {
        edit();
        focusQuery();
      });
      list.add(change);
    }
  }

  private void tab(String id, String label) {
    Button button = new Button();
    button.setText(label);
    button.getElement().setAttribute("aria-pressed", String.valueOf(category.equals(id)));
    button.addClickHandler(e -> { category = id; render(); });
    tabs.add(button);
    if (category.equals(id)) Scheduler.get().scheduleDeferred(() ->
        tabs.getElement().setScrollLeft(Math.max(0, button.getElement().getOffsetLeft() -
            (tabs.getOffsetWidth() - button.getOffsetWidth()) / 2)));
  }

  private void append(int start) {
    int end = start + Math.min(batch, visible.size() - start);
    for (int i = start; i < end; i++) list.add(row(visible.get(i)));
    if (end < visible.size()) {
      Button more = new Button();
      more.setStyleName("sr-more");
      more.setText(msg.more());
      more.addClickHandler(e -> { list.remove(more); append(end); });
      list.add(more);
    }
  }

  private Widget row(SearchModel.Hit hit) {
    ResultDTO row = hit.row;
    Button button = new Button();
    button.setStyleName("sr-row");
    SafeHtmlBuilder html = new SafeHtmlBuilder();
    String thumb = row.getThumbnailURL();
    boolean file = hit.rule.target == ContentsTypes.Attachment;
    boolean thumbnail = thumb != null && thumb.startsWith("/") && !thumb.startsWith("//")
        && !thumb.contains("\\");
    if (file || thumbnail) {
      // Use the same authenticated thumbnail route as the News list.
      String src = file ? GWT.getHostPageBaseURL() + "icons/files/file-type-" +
          fileIcon(row.getTitle()) + ".svg" : thumbnailUrl(thumb);
      html.appendHtmlConstant("<img alt=\"\" loading=\"lazy\" src=\"")
          .appendEscaped(src).appendHtmlConstant("\">");
    } else if (hit.rule.icon(row) != null) {
      html.appendHtmlConstant(hit.rule.icon(row).getText());
    }
    if (hit.rule.target == ContentsTypes.Component) button.addStyleName("sr-app");
    html.appendHtmlConstant("<span><strong>");
    mark(html, row.getTitle(), query);
    html.appendHtmlConstant("</strong>");
    if (row.getDescription() != null && !row.getDescription().isEmpty()) {
      html.appendHtmlConstant("<span class=\"sr-desc\">");
      mark(html, row.getDescription(), query);
      html.appendHtmlConstant("</span>");
    }
    ResultDTO origin = model.scope.get(row.getComponentId());
    String source = origin == null ? hit.rule.label : origin.getTitle();
    String date = format(row.getUpdateDate());
    html.appendHtmlConstant("<small>").appendEscaped(source);
    if (!date.isEmpty()) html.appendEscaped(" · " + date);
    html.appendHtmlConstant("</small></span>");
    button.setHTML(html.toSafeHtml());
    button.addClickHandler(e -> clickGesture(() -> hit.rule.open(row)));
    return button;
  }

  private static String thumbnailUrl(String url) {
    int route = url.indexOf("/OnlineFileServer/");
    int parameters = url.indexOf('?');
    if (route > 0 && parameters > route && url.contains("SourceFile=")) {
      return url.substring(0, route) + "/FileServer/thumbnail" + url.substring(parameters);
    }
    return url;
  }

  private void mark(SafeHtmlBuilder html, String text, String query) {
    String lower = text.toLowerCase(), needle = query.toLowerCase();
    int from = 0;
    if (!needle.isEmpty() && lower.length() == text.length()) {
      int at;
      while ((at = lower.indexOf(needle, from)) >= 0) {
        html.appendEscaped(text.substring(from, at)).appendHtmlConstant("<b>")
            .appendEscaped(text.substring(at, at + needle.length())).appendHtmlConstant("</b>");
        from = at + needle.length();
      }
    }
    html.appendEscaped(text.substring(from));
  }

  private static String format(String date) {
    if (date == null || date.isEmpty()) return "";
    if (date.equals(SearchModel.cutoff("1"))) return msg.today();
    if (date.equals(SearchModel.cutoff("2"))) return msg.yesterday();
    try {
      return localizedDate(DateTimeFormat.getFormat(SearchModel.ISO).parseStrict(date).getTime(),
          SpMobil.getUser().getLanguage());
    } catch (IllegalArgumentException ignored) {
      return "";
    }
  }

  private static native String localizedDate(double millis, String language) /*-{
    return new Date(millis).toLocaleDateString(language, {day:'numeric', month:'short', year:'numeric'});
  }-*/;

  private static String fileIcon(String title) {
    String ext = title.substring(title.lastIndexOf('.') + 1).toLowerCase();
    switch (ext) {
      case "pdf": case "zip": return ext;
      case "doc": case "docx": return "word";
      case "xls": case "xlsx": return "excel";
      case "ppt": case "pptx": return "powerpoint";
      case "odt": return "writer";
      case "ods": return "calc";
      case "odp": return "presentation";
      case "png": case "jpg": case "jpeg": case "gif": return "image";
      default: return "unknown";
    }
  }

  @Override public void hide() {
    scrollTop = Window.getScrollTop();
    super.hide();
  }

  // Page reparents the view after the slide transition. Restore only once attached.
  @Override protected void onLoad() {
    super.onLoad();
    Scheduler.get().scheduleDeferred(() -> {
      if (isAttached() && isVisible()) Window.scrollTo(0, scrollTop);
    });
  }
}
