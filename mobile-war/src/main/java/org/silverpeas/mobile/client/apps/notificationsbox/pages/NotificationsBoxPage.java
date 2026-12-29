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

package org.silverpeas.mobile.client.apps.notificationsbox.pages;

import org.silverpeas.mobile.client.components.SearchField;
import com.google.gwt.core.client.GWT;
import com.google.gwt.core.client.Scheduler;
import org.silverpeas.mobile.client.apps.notificationsbox.resources.NotificationsDefaults;
import com.google.gwt.event.dom.client.ContextMenuEvent;
import com.google.gwt.user.client.Timer;
import com.google.gwt.user.client.Window;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.common.PushNotificationsManager;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.network.rest.*;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.components.Snackbar;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.shared.dto.notifications.MailboxPage;
import org.silverpeas.mobile.shared.dto.notifications.MailboxPage.Message;
import org.silverpeas.mobile.shared.dto.notifications.NotificationBoxDTO;
import org.silverpeas.mobile.shared.services.rest.ServiceNotifications;
import java.util.*;

public class NotificationsBoxPage extends MailboxView {
  private final ServiceNotifications api = ServicesLocator.getServiceNotifications();
  private final Button inbox = button("", "", () -> switchTo(false));
  private final Button outbox = button(app.sended().asString(), "", () -> switchTo(true));
  private final TextBox query = new TextBox();
  private final FlowPanel filters = panel("nb-filters");
  private final ListBox state = new ListBox(), source = new ListBox();
  private final Button filter = button("", "nb-filter", () -> expand(!filters.isVisible()));
  private final Button reset = button(msg.reset(), "nb-reset", this::resetFilters);
  private final FlowPanel results = panel("nb-results");
  private final Button more = button(msg.more(), "nb-more", this::next);
  private final List<Message> items = new ArrayList<>(), matches = new ArrayList<>();
  private final Set<Message> selected = new LinkedHashSet<>();
  private final Set<String> sources = new HashSet<>();
  private final Set<Long> ids = new HashSet<>();
  private int page, unread, generation, scroll;
  private boolean sent, loading, hasMore, saving, failed;

  public NotificationsBoxPage() {
    setPageTitle(app.notifications());
    FlowPanel tabs = panel("nb-tabs");
    tabs.add(inbox);
    tabs.add(outbox);
    body.add(tabs);
    FlowPanel tools = panel("nb-tools");
    query.getElement().setAttribute("type", "search");
    query.getElement().setAttribute("placeholder", msg.search());
    query.getElement().setAttribute("aria-label", msg.search());
    elemental2.dom.Element input = jsinterop.base.Js.uncheckedCast(query.getElement());
    input.addEventListener("input", e -> render());
    filter.getElement().setAttribute("aria-label", msg.filters());
    tools.add(SearchField.wrap(query));
    tools.add(filter);
    body.add(tools);
    state.addItem(msg.any());
    state.addItem(msg.unread());
    state.addItem(msg.read());
    addFilter(state, msg.status());
    addFilter(source, msg.application());
    filters.add(reset);
    expand(false);
    body.add(filters);
    body.add(results);
    body.add(more);
  }

  private void resetFilters() {
    query.setText("");
    state.setSelectedIndex(0);
    source.setSelectedIndex(0);
    render();
  }

  private void addFilter(ListBox list, String title) {
    list.getElement().setAttribute("aria-label", title);
    list.addChangeHandler(e -> render());
    filters.add(label(title, "nb-label"));
    filters.add(list);
  }

  private void expand(boolean open) {
    filters.setVisible(open);
    filter.getElement().setAttribute("aria-expanded", String.valueOf(open));
    if (open && hasMore && !failed) next();
  }

  private void switchTo(boolean target) {
    if (sent == target || saving) return;
    sent = target;
    query.setText("");
    state.setSelectedIndex(0);
    filters.getWidget(0).setVisible(!sent);
    state.setVisible(!sent);
    expand(false);
    load();
  }

  public void load() {
    generation++;
    page = 0;
    loading = failed = false;
    hasMore = true;
    selected.clear();
    items.clear();
    ids.clear();
    sources.clear();
    source.clear();
    source.addItem(msg.apps(), "");
    next();
  }

  private void next() {
    if (loading || !hasMore || saving) return;
    final int ticket = generation;
    loading = true;
    failed = false;
    render();
    new RestMethodCallbackOnlineOnly<MailboxPage>() {
      @Override protected boolean useGlobalActivity() { return false; }
      @Override public void attempt() {
        if (ticket != generation) return;
        super.attempt();
        api.mailbox(sent, page + 1, this);
      }
      @Override public void onFailure(RestMethod method, Throwable t) {
        if (ticket != generation) return;
        loading = false;
        failed = true;
        render();
        super.onFailure(method, t);
      }
      @Override public void onSuccess(RestMethod method, MailboxPage data) {
        if (ticket != generation) return;
        super.onSuccess(method, data);
        page++;
        unread = data.unread;
        hasMore = data.more && !data.items.isEmpty();
        loading = false;
        for (Message item : data.items) {
          if (!ids.add(item.getIdNotif())) continue;
          items.add(item);
          if (!item.source.isEmpty() && sources.add(item.source)) source.addItem(item.source);
        }
        render();
      }
    }.attempt();
  }

  private void render() {
    boolean selecting = !selected.isEmpty();
    inbox.setText(unread > 0 ? msg.count(unread) : app.received().asString());
    inbox.setStyleName("nb-active", !sent);
    outbox.setStyleName("nb-active", sent);
    String q = query.getText().trim().toLowerCase();
    int status = state.getSelectedIndex();
    String from = source.getSelectedIndex() > 0 ? source.getSelectedValue() : "";
    boolean filtered = !q.isEmpty() || status > 0 || !from.isEmpty();
    filter.setStyleName("nb-active", status > 0 || !from.isEmpty());
    matches.clear();
    results.clear();
    for (Message item : items) {
      if (!from.isEmpty() && !item.source.equals(from)) continue;
      if (!sent && ((status == 1 && item.read) || (status == 2 && !item.read))) continue;
      if (!q.isEmpty() && !(item.title + " " + item.author + " " + item.source + " " +
          item.body).toLowerCase().contains(q)) continue;
      matches.add(item);
    }
    if (filtered && !matches.isEmpty()) results.add(label(matches.size() == 1 ?
        msg.result() : msg.results(matches.size()), "nb-summary"));
    String previous = "";
    for (Message item : matches) {
      String heading = day(item);
      if (!previous.equals(heading)) results.add(label(heading, "nb-section"));
      previous = heading;
      results.add(new Row(item));
    }
    if (matches.isEmpty() && !loading && !failed && !hasMore)
      results.add(label(filtered ? msg.noMatch() : sent ? msg.emptySent() : msg.empty(), "nb-empty"));
    more.setVisible(hasMore && !selecting);
    more.setEnabled(!loading);
    more.setText(loading ? msg.loading() : failed ? msg.retry() : msg.more());
    if (isVisible()) header();
    // Only scan further pages when explicitly searching or building filter choices.
    if (!selecting && !loading && !failed && hasMore && (filtered || filters.isVisible())) {
      next();
    }
  }

  private final class Row extends FocusPanel {
    private final Message item;
    private boolean held;
    private final Timer press = new Timer() {
      @Override public void run() {
        if (!isAttached() || !NotificationsBoxPage.this.isVisible() || saving || loading) return;
        held = true;
        toggle();
      }
    };

    Row(Message m) {
      item = m;
      setStyleName("nb-row");
      setStyleName("nb-new", !m.read);
      getElement().setAttribute("role", "button");
      FlowPanel line = panel("nb-line");
      line.add(portrait(m));
      FlowPanel text = panel("nb-text");
      FlowPanel top = panel("nb-top");
      top.add(label(author(m), "nb-author"));
      if (m.isSended()) top.add(label(date(m.time, msg.locale(), true), "nb-time"));
      text.add(top);
      text.add(label(title(m), "nb-subject"));
      if (!m.body.isEmpty()) text.add(label(m.body, "nb-preview"));
      source(text, m);
      line.add(text);
      setWidget(line);
      mark();
      addDomHandler(e -> e.preventDefault(), ContextMenuEvent.getType());
      addTouchStartHandler(e -> {
        held = false;
        press.cancel();
        if (e.getTouches().length() == 1 && !isSelectionMode()) press.schedule(delay());
      });
      addTouchMoveHandler(e -> press.cancel());
      addTouchCancelHandler(e -> press.cancel());
      addTouchEndHandler(e -> {
        press.cancel();
        if (held) e.preventDefault();
      });
      addMouseDownHandler(e -> held = false);
      addClickHandler(e -> {
        if (!held) activate();
        held = false;
      });
      addKeyDownHandler(e -> {
        if (e.getNativeKeyCode() == 13 || e.getNativeKeyCode() == 32) {
          e.preventDefault();
          activate();
        }
      });
    }

    private void activate() {
      if (saving || loading) return;
      if (isSelectionMode()) toggle();
      else open(item);
    }

    private void mark() {
      setStyleName("nb-selected", selected.contains(item));
      getElement().setAttribute("aria-pressed", String.valueOf(selected.contains(item)));
    }

    private void toggle() {
      if (saving) return;
      if (!selected.remove(item)) selected.add(item);
      mark();
      header();
    }

    @Override protected void onUnload() { press.cancel(); super.onUnload(); }
  }

  private int delay() {
    try {
      int value = Integer.parseInt(ResourcesManager.getParam("notifications.box.selection.delay").trim());
      if (value > 0) return value;
    } catch (NumberFormatException ignored) { }
    NotificationsDefaults defaults = GWT.create(NotificationsDefaults.class);
    return defaults.selectionDelay();
  }

  private void header() {
    boolean choosing = !selected.isEmpty();
    setSelectionMode(choosing);
    resetPageActions();
    SpMobil.getMainPage().getHeader().closeMenuQVF();
    SpMobil.getMainPage().getHeader().setSelectionLabel(choosing ? msg.cancel() : null);
    query.setEnabled(!choosing);
    filter.setEnabled(!choosing);
    reset.setVisible(!choosing);
    source.setEnabled(!choosing);
    state.setEnabled(!choosing);
    more.setVisible(hasMore && !choosing);
    int count = selected.size();
    setPageTitle(!choosing ? app.notifications() : count == 1 ? msg.one() : msg.selected(count));
    if (choosing) {
      List<Message> selection = new ArrayList<>(selected);
      List<Message> pending = new ArrayList<>();
      for (Message item : selection) if (!item.read) pending.add(item);
      if (!pending.isEmpty()) addActionMenu(new Menu("read", pending.size() == 1 ?
          msg.readOne() : msg.markAsRead(), () -> change(pending, false, false, null)));
      if (count < matches.size()) addActionMenu(new Menu("all", hasMore ? msg.loaded() : msg.all(), this::chooseAll));
      addActionMenu(new Menu("delete", msg.delete(), () -> confirmDelete(selection, null)));
    } else {
      if (!loading && !sent && unread > 0) addActionMenu(new Menu("read-all", msg.readAll(), () ->
          Snackbar.showStackedConfirmation(msg.confirmAll(), msg.readAll(), app.cancelBtnLabel(), () -> {
            if (isVisible() && !sent && !isSelectionMode()) change(new ArrayList<>(), false, true, null);
          }, () -> {})));
      if (!matches.isEmpty() && !loading) addActionMenu(new Menu("all", hasMore ? msg.loaded() : msg.all(), this::chooseAll));
    }
  }

  private void chooseAll() {
    selected.addAll(matches);
    render();
  }

  private void confirmDelete(List<Message> list, PageContent detail) {
    Snackbar.showStackedConfirmation(list.size() == 1 ? msg.deleteOne() : msg.deleteConfirmation(),
        msg.delete(), app.cancelBtnLabel(), () -> {
          if (detail == null ? isVisible() && selected.size() == list.size() && selected.containsAll(list) :
              detail.isVisible()) change(list, true, false, detail);
        }, () -> {});
  }

  private void open(Message m) {
    if (m.read) new Detail(m).show();
    else change(Collections.singletonList(m), false, false, null);
  }

  private void change(List<Message> list, boolean remove, boolean all, PageContent detail) {
    if (saving) return;
    saving = true;
    final int ticket = generation;
    final boolean opening = !all && !remove && !isSelectionMode();
    new RestMethodCallbackOnlineOnly<Void>() {
      @Override public void attempt() {
        if (ticket != generation) return;
        super.attempt();
        if (all) api.readAll(this);
        else if (remove && sent) api.delete(new ArrayList<NotificationBoxDTO>(list), this);
        else api.updateInbox(list, remove, this);
      }

      @Override public void onFailure(RestMethod method, Throwable t) {
        saving = false;
        super.onFailure(method, t);
      }

      @Override public void onSuccess(RestMethod method, Void result) {
        super.onSuccess(method, result);
        PushNotificationsManager.refresh();
        saving = false;
        if (ticket != generation) return;
        selected.clear();
        if (remove) {
          if (detail != null && detail.isVisible()) detail.back();
          load();
          Snackbar.show(msg.deleted(), Snackbar.DELAY, Snackbar.INFO);
          return;
        }
        for (Message item : all ? items : list) {
          if (!item.read) unread = Math.max(0, unread - 1);
          item.read = true;
        }
        if (all) unread = 0;
        render();
        if (opening) {
          if (isVisible()) new Detail(list.get(0)).show();
        } else Snackbar.show(msg.done(), Snackbar.DELAY, Snackbar.INFO);
      }
    }.attempt();
  }

  private final class Detail extends MailboxView {
    Detail(Message item) {
      setPageTitle(msg.detail());
      FlowPanel intro = panel("nb-card");
      FlowPanel line = panel("nb-line");
      line.add(portrait(item));
      FlowPanel sender = panel("nb-text");
      sender.add(label(author(item), "nb-author"));
      String when = date(item.time, msg.locale(), false);
      if (item.isSended()) when += " · " + date(item.time, msg.locale(), true);
      sender.add(label(when, "nb-time"));
      line.add(sender);
      intro.add(line);
      intro.add(label(title(item), "nb-title"));
      body.add(intro);
      if (item.isSended()) {
        FlowPanel recipients = panel("nb-recipients");
        body.add(recipients);
        new RestMethodCallbackOnlineOnly<String>() {
          @Override public void attempt() {
            super.attempt();
            api.recipients(item.getIdNotif(), this);
          }
          @Override public void onSuccess(RestMethod method, String names) {
            super.onSuccess(method, names);
            if (names != null && !names.isEmpty()) {
              recipients.add(label(msg.recipients(), "nb-section"));
              recipients.add(label(names, "nb-message"));
            }
          }
        }.attempt();
      }
      if (!item.body.isEmpty()) {
        body.add(label(msg.message(), "nb-section"));
        body.add(label(item.body, "nb-message"));
      }
      source(body, item);
      String url = link(item);
      if (!url.isEmpty()) body.add(button(msg.open(), "nb-primary", () ->
          org.silverpeas.mobile.client.common.navigation.LinksManager.navigateToPermalink(url)));
      addActionMenu(new Menu("delete", msg.delete(), () ->
          confirmDelete(Collections.singletonList(item), this)));
    }
  }

  @Override public boolean canLeave() {
    if (!isSelectionMode()) return true;
    selected.clear();
    render();
    return false;
  }

  @Override public void hide() {
    scroll = Window.getScrollTop();
    super.hide();
  }

  @Override public void setVisible(boolean visible) {
    super.setVisible(visible);
    if (visible && isVisible()) header();
  }

  @Override protected void onLoad() {
    super.onLoad();
    Scheduler.get().scheduleDeferred(() -> {
      if (isAttached() && isVisible()) Window.scrollTo(0, scroll);
    });
  }

  @Override public void stop() {
    generation++;
    super.stop();
  }
}
