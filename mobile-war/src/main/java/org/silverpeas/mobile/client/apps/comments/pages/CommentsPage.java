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

package org.silverpeas.mobile.client.apps.comments.pages;

import com.google.gwt.core.client.GWT;
import com.google.gwt.i18n.client.DateTimeFormat;
import com.google.gwt.user.client.Command;
import com.google.gwt.core.client.Scheduler;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.comments.resources.*;
import org.silverpeas.mobile.client.apps.contacts.pages.ContactPage;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.network.rest.*;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.components.*;
import org.silverpeas.mobile.client.components.base.*;
import org.silverpeas.mobile.shared.dto.DetailUserDTO;
import org.silverpeas.mobile.shared.dto.comments.CommentDTO;
import org.silverpeas.mobile.shared.dto.navigation.ApplicationInstanceDTO;
import java.util.*;
import java.util.function.IntConsumer;

public class CommentsPage extends PageContent {
  static final CommentsMessages msg = GWT.create(CommentsMessages.class);
  private static final CommentDefaults defaults = GWT.create(CommentDefaults.class);
  private final int pageSize = setting("pageSize", defaults.pageSize());
  private final int preview = setting("previewLength", defaults.previewLength());
  final int maxLength = setting("maxLength", defaults.maxLength());
  private final String id, type, component;
  final String title;
  private final IntConsumer count;
  private final java.util.function.Consumer<String> remember;
  private final boolean manager, writable;
  private final FlowPanel filters = panel("cm-filters");
  private final FlowPanel list = panel("cm-list");
  private final FlowPanel composer = panel("cm-compose");
  private final TextBox query = new TextBox();
  private final CheckBox mine = new CheckBox(msg.mine());
  private final ListBox sort = new ListBox();
  private final Label results = new Label();
  private final TextArea draft = new TextArea();
  private final Label counter = label("", "cm-muted");
  private final Button send = button("", this::post);
  private final Button search = button("", this::toggleFilters);
  private final List<CommentDTO> data = new ArrayList<>();
  private CommentDTO selected;
  private CommentRow selectedRow;
  private boolean saving;
  private final List<CommentDTO> matches = new ArrayList<>();
  private int displayed;
  private String key;

  public CommentsPage(String id, String type, String title, ApplicationInstanceDTO instance,
      IntConsumer count, boolean readOnly, String initial, java.util.function.Consumer<String> remember) {
    this.remember = remember;
    this.id = id;
    this.type = type;
    this.title = title;
    this.count = count;
    component = instance.getId();
    manager = instance.getRights() != null && instance.getRights().getManager()
        && Boolean.parseBoolean(ResourcesManager.getParam("comments.admin"));
    writable = !readOnly && !SpMobil.getUserProfile().isAnonymous()
        && !"GUEST".equalsIgnoreCase(SpMobil.getUserProfile().getAccessLevel());
    setPageTitle(msg.commentsTitle());
    FlowPanel body = panel("content ui-body-a cm cm-thread");
    initWidget(body);
    FlowPanel bar = panel("cm-line cm-title");
    bar.add(label(title, "cm-info"));
    search.setStyleName("cm-search");
    search.getElement().setAttribute("aria-label", msg.search());
    bar.add(search);
    body.add(bar);
    setupFilters();
    body.add(filters);
    body.add(list);
    draft.setVisibleLines(1);
    draft.getElement().setAttribute("placeholder", msg.hint());
    draft.getElement().setAttribute("aria-label", msg.hint());
    send.setStyleName("cm-send");
    send.getElement().setAttribute("aria-label", msg.send());
    draft.setText(initial);
    input(draft, () -> {
      remember.accept(draft.getText());
      resize();
    });
    body.addAttachHandler(e -> trackKeyboard(body.getElement(), e.isAttached()));
    elemental2.dom.Element scroll = jsinterop.base.Js.uncheckedCast(list.getElement());
    scroll.addEventListener("scroll", e -> appendIfNeeded());
    composer.add(draft);
    composer.add(send);
    composer.add(counter);
    composer.setVisible(false);
    body.add(composer);
    resize();
  }

  private void setupFilters() {
    query.getElement().setAttribute("type", "search");
    query.getElement().setAttribute("placeholder", msg.search());
    query.getElement().setAttribute("aria-label", msg.search());
    input(query, this::render);
    filters.add(SearchField.wrap(query));
    sort.addItem(msg.recent());
    sort.addItem(msg.old());
    sort.getElement().setAttribute("aria-label", msg.sort());
    sort.addChangeHandler(e -> render());
    mine.addValueChangeHandler(e -> render());
    filters.add(sort);
    filters.add(mine);
    FlowPanel line = panel("cm-line");
    line.add(results);
    line.add(button(msg.reset(), this::reset));
    filters.add(line);
    filters.setVisible(false);
  }

  private void toggleFilters() {
    filters.setVisible(!filters.isVisible());
    search.getElement().setAttribute("aria-expanded", String.valueOf(filters.isVisible()));
    if (filters.isVisible()) query.setFocus(true);
    else reset();
  }

  private void reset() {
    query.setText("");
    mine.setValue(false);
    sort.setSelectedIndex(0);
    render();
  }

  private void render() {
    displayed = 0;
    list.getElement().setScrollTop(0);
    draw();
  }

  private void draw() {
    selected = null;
    selectedRow = null;
    int scrollTop = list.getElement().getScrollTop();
    list.clear();
    matches.clear();
    key = query.getText().trim().toLowerCase();
    for (int i = 0; i < data.size(); i++) {
      CommentDTO c = data.get(sort.getSelectedIndex() == 0 ? i : data.size() - i - 1);
      if (mine.getValue() && !own(c)) continue;
      if (!key.isEmpty() && !CommentRow.author(c).toLowerCase().contains(key)
          && !safe(c.getText()).toLowerCase().contains(key)) continue;
      matches.add(c);
    }
    int total = matches.size();
    results.setText(total == 0 ? msg.none() : total == 1 ? msg.one() : msg.results(""+total));
    if (total == 0) list.add(label(data.isEmpty() ? msg.empty() : msg.none(), "cm-empty"));
    int target = Math.max(pageSize, displayed);
    displayed = 0;
    append(target);
    if (isVisible()) header();
    list.getElement().setScrollTop(scrollTop);
  }

  private void appendIfNeeded() {
    com.google.gwt.dom.client.Element el = list.getElement();
    int height = el.getClientHeight();
    if (height > 0 && displayed < matches.size() &&
        el.getScrollHeight() - el.getScrollTop() - height <= height * defaults.preloadPercent() / 100) {
      append(pageSize);
    }
  }

  private void append(int amount) {
    int end = displayed + Math.min(amount, matches.size() - displayed);
    String previous = displayed == 0 ? null : matches.get(displayed - 1).getCreationDate();
    while (displayed < end) {
      CommentDTO c = matches.get(displayed++);
      String date = safe(c.getCreationDate());
      if (!date.isEmpty() && !date.equals(previous)) list.add(label(day(date), "cm-day"));
      previous = date;
      list.add(new CommentRow(this, c, key, preview));
    }
    if (displayed < matches.size()) Scheduler.get().scheduleDeferred(this::appendIfNeeded);
  }

  @SuppressWarnings("deprecation")
  private String day(String value) {
    Date now = new Date();
    Date yesterday = new Date(now.getYear(), now.getMonth(), now.getDate() - 1);
    DateTimeFormat format = DateTimeFormat.getFormat(DateTimeFormat.PredefinedFormat.DATE_SHORT);
    if (value.equals(format.format(now))) return msg.today();
    if (value.equals(format.format(yesterday))) return msg.yesterday();
    for (String pattern : defaults.fallbackDatePatterns()) {
      DateTimeFormat f = DateTimeFormat.getFormat(pattern);
      if (value.equals(f.format(now))) return msg.today();
      if (value.equals(f.format(yesterday))) return msg.yesterday();
    }
    return value;
  }

  private boolean own(CommentDTO c) {
    return c.getAuthor() != null && SpMobil.getUser().getId().equals(c.getAuthor().getId());
  }

  void select(CommentDTO dto, CommentRow row) {
    if (saving) return;
    if (selectedRow != null) selectedRow.removeStyleName("cm-selected");
    selected = dto == selected ? null : dto;
    selectedRow = selected == null ? null : row;
    if (selectedRow != null) row.addStyleName("cm-selected");
    header();
  }

  private void header() {
    boolean choosing = selected != null;
    setSelectionMode(choosing);
    resetPageActions();
    SpMobil.getMainPage().getHeader().closeMenuQVF();
    SpMobil.getMainPage().getHeader().setSelectionLabel(choosing ? msg.cancel() : null);
    setPageTitle(choosing ? msg.selected() : msg.commentsTitle() + " (" + data.size() + ")");
    composer.setVisible(writable && !choosing);
    if (!choosing) resize();
    search.setEnabled(!choosing);
    filters.getElement().setPropertyBoolean("inert", choosing);
    if (!choosing) {
      addActionMenu(new MenuAction("cm-refresh", msg.refresh(), this::load));
      return;
    }
    CommentDTO c = selected;
    addActionMenu(new MenuAction("cm-copy", msg.copy(), () -> {
      select(null, null);
      copy(safe(c.getText()), () -> notifyUser(msg.copied()), () -> notifyUser(msg.failure()));
    }));
    if (c.getAuthor() != null && present(c.getAuthor().getId()))
      addActionMenu(new MenuAction("cm-profile", msg.profile(), () -> profile(c)));
    if (writable && (manager || own(c))) {
      addActionMenu(new MenuAction("cm-edit", msg.edit(), () -> {
        select(null, null);
        new CommentEditPage(this, c).show();
      }));
      addActionMenu(new MenuAction("cm-remove", msg.remove(), () ->
          Snackbar.showStackedConfirmation(msg.deleteComment(), msg.remove(), msg.cancel(),
              () -> remove(c), null)).asDestructive());
    }
  }

  @Override public boolean canLeave() {
    if (saving) return false;
    if (selected == null) return true;
    select(null, null);
    return false;
  }

  @Override public void setVisible(boolean visible) {
    super.setVisible(visible);
    if (visible && isVisible()) header();
  }

  // The keyboard may resize only the visual viewport, leaving the layout viewport unchanged.
  private static native void trackKeyboard(com.google.gwt.dom.client.Element panel, boolean attach) /*-{
    var viewport = $wnd.visualViewport || $wnd;
    if (attach) {
      panel.adjust = function() {
        var footer = $doc.getElementById("navigation-footer");
        var header = $doc.getElementById("header");
        var top = viewport.offsetTop || 0;
        var height = viewport.height || $wnd.innerHeight;
        var inset = Math.max(0, $wnd.innerHeight - height - top);
        panel.style.top = Math.max(top, header ? header.getBoundingClientRect().bottom : 0) + "px";
        panel.style.setProperty("--cm-keyboard", inset + "px");
        if (footer && footer.offsetHeight) panel.style.setProperty("--cm-footer", footer.offsetHeight + "px");
      };
      viewport.addEventListener("resize", panel.adjust);
      viewport.addEventListener("scroll", panel.adjust);
      panel.addEventListener("focusin", panel.adjust);
      panel.addEventListener("focusout", panel.adjust);
      panel.adjust();
    } else {
      viewport.removeEventListener("resize", panel.adjust);
      viewport.removeEventListener("scroll", panel.adjust);
      panel.removeEventListener("focusin", panel.adjust);
      panel.removeEventListener("focusout", panel.adjust);
      delete panel.adjust;
    }
  }-*/;

  private void resize() {
    draft.setHeight("auto");
    if (draft.isAttached()) draft.setHeight(draft.getElement().getScrollHeight() + "px");
    validate(draft, counter, send, maxLength);
    counter.setVisible(draft.getText().length() >= maxLength * defaults.counterPercent() / 100);
    if (saving) send.setEnabled(false);
  }

  static void validate(TextArea field, Label counter, Button submit, int max) {
    String value = field.getText();
    counter.setText(value.length() + " / " + max);
    counter.setStyleName(value.length() > max ? "cm-error" : "cm-muted");
    submit.setEnabled(!value.trim().isEmpty() && value.length() <= max);
  }

  static void input(Widget field, Runnable run) {
    elemental2.dom.Element element = jsinterop.base.Js.uncheckedCast(field.getElement());
    element.addEventListener("input", e -> run.run());
  }

  private abstract class Request<T> extends RestMethodCallbackOnlineOnly<T> {
    abstract void execute();
    abstract void success(T result);
    void failed() {}

    @Override public final void attempt() {
      if (saving) return;
      saving = true;
      draft.setReadOnly(true);
      super.attempt();
      execute();
    }

    private void finish() {
      saving = false;
      draft.setReadOnly(false);
      resize();
    }

    @Override public void onSuccess(RestMethod method, T result) {
      super.onSuccess(method, result);
      finish();
      success(result);
    }

    @Override public void onFailure(RestMethod method, Throwable error) {
      finish();
      failed();
      org.silverpeas.mobile.client.common.Notification.activityStop();
      notifyUser(msg.failure());
    }
  }

  public void load() {
    new Request<List<CommentDTO>>() {
      void execute() {
        ServicesLocator.getRestServiceComment().getAllComments(component, type, id, this);
      }
      void success(List<CommentDTO> items) {
        data.clear();
        if (items != null) data.addAll(items);
        // Core assigns monotonically increasing numeric identifiers, even for same-day entries.
        data.sort((a,b) -> Integer.compare(number(b.getId()), number(a.getId())));
        count.accept(data.size());
        render();
      }
      void failed() {
        if (data.isEmpty()) {
          list.clear();
          list.add(button(msg.retry(), CommentsPage.this::load));
        }
      }
    }.attempt();
  }

  private void post() {
    if (!writable || !send.isEnabled() || saving) return;
    CommentDTO dto = new CommentDTO();
    dto.setText(draft.getText().trim());
    dto.setAuthor(SpMobil.getUserProfile());
    dto.setComponentId(component);
    dto.setResourceId(id);
    dto.setResourceType(type);
    new Request<CommentDTO>() {
      void execute() {
        ServicesLocator.getRestServiceComment().saveNewComment(component, type, id, dto, this);
      }
      void success(CommentDTO result) {
        draft.setText("");
        remember.accept("");
        draft.setFocus(false);
        resize();
        if (result != null) data.add(0, result);
        count.accept(data.size());
        reset();
        notifyUser(msg.sent());
        if (result == null) load();
      }
    }.attempt();
  }

  void update(CommentDTO original, String text, Runnable done, Runnable failure) {
    CommentDTO dto = CommentDTO.fromJSON(original.toJSON());
    dto.setText(text);
    new Request<CommentDTO>() {
      void execute() {
        ServicesLocator.getRestServiceComment().updateComment(component, type, id, dto.getId(), dto, this);
      }
      void success(CommentDTO result) {
        data.set(data.indexOf(original), result == null ? dto : result);
        done.run();
        draw();
        notifyUser(msg.changed());
      }
      void failed() { failure.run(); }
    }.attempt();
  }

  private void remove(CommentDTO c) {
    new Request<Void>() {
      void execute() {
        ServicesLocator.getRestServiceComment().deleteComment(component, type, id, c.getId(), this);
      }
      void success(Void ignored) {
        data.remove(c);
        count.accept(data.size());
        draw();
        notifyUser(msg.deleted());
      }
    }.attempt();
  }

  void profile(CommentDTO c) {
    if (c.getAuthor() == null || !present(c.getAuthor().getId())) return;
    select(null, null);
    new Request<DetailUserDTO>() {
      void execute() {
        ServicesLocator.getServiceContact().getContact(c.getAuthor().getId(), this);
      }
      void success(DetailUserDTO user) {
        if (!isVisible() || user == null) return;
        ContactPage page = new ContactPage();
        page.setData(user);
        page.show();
      }
    }.attempt();
  }

  private static void notifyUser(String text) {
    Snackbar.show(text, Snackbar.DELAY, Snackbar.INFO);
  }

  private static native void copy(String text, Command ok, Command fail) /*-{
    var done = $entry(function(success) {
      var callback = success ? ok : fail;
      callback.@com.google.gwt.user.client.Command::execute()();
    });
    if (!$wnd.navigator.clipboard) return done(false);
    $wnd.navigator.clipboard.writeText(text).then(function(){ done(true); }, function(){ done(false); });
  }-*/;

  private static int number(String value) {
    try { return Integer.parseInt(value); }
    catch (NumberFormatException ignored) { return 0; }
  }

  private static int setting(String key, int fallback) {
    int value = number(ResourcesManager.getParam("comments." + key));
    return value > 0 ? value : fallback;
  }

  static String safe(String value) { return value == null ? "" : value; }
  static boolean present(String value) { return !safe(value).isEmpty(); }

  static Button button(String text, Runnable action) {
    Button b = new Button();
    b.setText(text);
    b.addClickHandler(e -> action.run());
    return b;
  }
  static FlowPanel panel(String style) {
    FlowPanel p = new FlowPanel();
    p.setStyleName(style);
    return p;
  }

  static Label label(String text, String style) {
    Label l = new Label(text);
    l.setStyleName(style);
    return l;
  }

  static class MenuAction extends ActionItem {
    MenuAction(String id, String label, Command command) {
      setId(id);
      HTMLPanel item = new HTMLPanel("li", "");
      Anchor anchor = new Anchor(label);
      anchor.setStyleName("");
      anchor.addClickHandler(event -> {
        ActionsMenu.close(getElement());
        command.execute();
      });
      item.add(anchor);
      initWidget(item);
    }
  }

}
