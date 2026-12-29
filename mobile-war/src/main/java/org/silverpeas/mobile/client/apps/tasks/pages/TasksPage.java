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

package org.silverpeas.mobile.client.apps.tasks.pages;

import org.silverpeas.mobile.client.components.SearchField;
import com.google.gwt.core.client.GWT;
import com.google.gwt.event.dom.client.ContextMenuEvent;
import com.google.gwt.i18n.client.DateTimeFormat;
import com.google.gwt.storage.client.Storage;
import com.google.gwt.user.client.Command;
import com.google.gwt.user.client.Event;
import com.google.gwt.user.client.Timer;
import com.google.gwt.user.client.ui.*;
import com.google.gwt.user.datepicker.client.CalendarUtil;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.tasks.events.app.*;
import org.silverpeas.mobile.client.apps.tasks.events.pages.*;
import org.silverpeas.mobile.client.apps.tasks.resources.TasksMessages;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.Notification;
import org.silverpeas.mobile.client.components.Snackbar;
import org.silverpeas.mobile.client.components.base.*;
import org.silverpeas.mobile.client.components.base.widgets.AddButton;
import org.silverpeas.mobile.shared.dto.TaskDTO;

import java.util.*;

public class TasksPage extends PageContent implements TasksPagesEventHandler {
  private final TasksMessages msg = GWT.create(TasksMessages.class);
  private final TextBox search = new TextBox();
  private final Button[] tabs = new Button[3];
  private final FlowPanel rows = new FlowPanel();
  private final AddButton create = new AddButton();
  private final List<TaskDTO> selected = new ArrayList<>();
  private List<TaskDTO> tasks = new ArrayList<>();
  private final DateTimeFormat iso = DateTimeFormat.getFormat("yyyy-MM-dd");
  private final String sortKey = "tasks.sort." + SpMobil.getUser().getId();
  private int filter;
  private final Button sortButton = new Button();
  private final FlowPanel sortPanel = new FlowPanel();
  private final String[] sorts = {msg.due(), msg.priority(), msg.progress(), msg.alpha()};
  private int sort;
  private boolean descending;
  private String today, tomorrow;
  private boolean ready;

  public TasksPage() {
    FlowPanel root = new FlowPanel();
    initWidget(root);
    root.setStyleName("task-browser");
    setPageTitle(msg.title());
    restoreSort();
    FlowPanel tools = new FlowPanel();
    tools.setStyleName("fav-tools task-tools");
    root.add(tools);
    search.getElement().setAttribute("type", "search");
    search.getElement().setAttribute("placeholder", msg.search());
    search.getElement().setAttribute("aria-label", msg.search());
    elemental2.dom.Element input = jsinterop.base.Js.uncheckedCast(search.getElement());
    input.addEventListener("input", e -> render());
    tools.add(SearchField.wrap(search));
    sortButton.setStyleName("task-sort-toggle");
    sortButton.addClickHandler(e -> showSort(!sortPanel.isVisible()));
    tools.add(sortButton);
    sortPanel.setStyleName("task-sort-panel");
    tools.add(sortPanel);
    for (int i = 0; i < sorts.length; i++) {
      final int index = i;
      addOption(sorts[i], () -> sort = index);
    }
    addOption(msg.ascending(), () -> descending = false).addStyleName("task-sort-asc");
    addOption(msg.descending(), () -> descending = true).addStyleName("task-sort-desc");
    showSort(false);
    FlowPanel bar = new FlowPanel();
    bar.setStyleName("task-tabs");
    root.add(bar);
    for (int i = 0; i < tabs.length; i++) {
      final int index = i;
      tabs[i] = new Button();
      tabs[i].addClickHandler(e -> { filter = index; render(); });
      bar.add(tabs[i]);
    }
    root.add(rows);
    create.setId("add-task");
    create.setCallback(() -> new TaskPage().show());
    EventBus.getInstance().addHandler(AbstractTasksPagesEvent.TYPE, this);
    reload();
  }

  private void restoreSort() {
    sort = TaskSettings.sortIndex();
    descending = TaskSettings.descending();
    try {
      Storage storage = Storage.getLocalStorageIfSupported();
      if (storage == null) return;
      String saved = storage.getItem(sortKey);
      boolean hasCriterion = saved != null && saved.matches("[0-3]");
      if (hasCriterion) sort = Integer.parseInt(saved);
      String direction = storage.getItem(sortKey + ".direction");
      // Older versions sorted priority and progress from highest to lowest.
      if (direction == null && hasCriterion) descending = sort == 2 || sort == 1;
      else if ("asc".equals(direction) || "desc".equals(direction)) descending = "desc".equals(direction);
    } catch (RuntimeException ignored) {
      // Storage can be disabled by the browser.
    }
  }

  private Button addOption(String label, Command change) {
    Button option = new Button();
    option.setText(label);
    option.addClickHandler(e -> {
      change.execute();
      showSort(false);
      render();
      try {
        Storage storage = Storage.getLocalStorageIfSupported();
        if (storage != null) {
          storage.setItem(sortKey, String.valueOf(sort));
          storage.setItem(sortKey + ".direction", descending ? "desc" : "asc");
        }
      } catch (RuntimeException ignored) {
        // The current view remains usable without persistent storage.
      }
    });
    sortPanel.add(option);
    return option;
  }

  private void showSort(boolean open) {
    sortPanel.setVisible(open);
    sortButton.getElement().setAttribute("aria-expanded", String.valueOf(open));
    sortButton.getElement().setAttribute("aria-label", msg.sort() + " " + sorts[sort] + ", " +
        (descending ? msg.descending() : msg.ascending()));
    for (int i = 0; i < sortPanel.getWidgetCount(); i++) {
      boolean active = i == sort || i == sorts.length + (descending ? 1 : 0);
      sortPanel.getWidget(i).getElement().setAttribute("aria-pressed", String.valueOf(active));
    }
  }

  @Override public void onPreviewNativeEvent(Event.NativePreviewEvent event) {
    super.onPreviewNativeEvent(event);
    if (sortPanel == null || !sortPanel.isVisible()) return;
    if (event.getTypeInt() == Event.ONKEYDOWN && event.getNativeEvent().getKeyCode() == 27) {
      showSort(false);
      sortButton.setFocus(true);
    } else if (event.getTypeInt() == Event.ONCLICK) {
      com.google.gwt.dom.client.Element target = event.getNativeEvent().getEventTarget().cast();
      if (!sortPanel.getElement().isOrHasChild(target) && !sortButton.getElement().isOrHasChild(target)) {
        showSort(false);
      }
    }
  }

  private void reload() { EventBus.getInstance().fireEvent(new TasksLoadEvent()); }

  @Override public void onTaskLoad(TasksLoadedEvent event) {
    Notification.activityStop();
    tasks = new ArrayList<>(event.getTasks());
    ready = true;
    clearSelection();
  }

  @Override public void onTaskCreated(TaskCreatedEvent event) { reload(); }
  @Override public void onTaskUpdated(TaskUpdatedEvent event) { reload(); }

  private int bucket(TaskDTO task) {
    if (task.getEndDate().isEmpty()) return 0;
    return task.getEndDate().compareTo(today) < 0 ? 1 : 2;
  }

  private int priority(TaskDTO t) { return t.getLevel() == 0 ? 0 : 4 - t.getLevel(); }

  private int compare(TaskDTO a, TaskDTO b) {
    int result = 0;
    if (sort == 0) {
      if (a.getEndDate().isEmpty() != b.getEndDate().isEmpty()) return a.getEndDate().isEmpty() ? 1 : -1;
      result = a.getEndDate().compareTo(b.getEndDate());
    } else if (sort == 1) result = priority(a) - priority(b);
    else if (sort == 2) result = a.getPercentCompleted() - b.getPercentCompleted();
    else result = a.getName().compareToIgnoreCase(b.getName());
    if (result == 0) return a.getName().compareToIgnoreCase(b.getName());
    return descending ? -result : result;
  }

  private void render() {
    Date now = new Date();
    today = iso.format(now);
    CalendarUtil.addDaysToDate(now, 1);
    tomorrow = iso.format(now);
    String query = search.getText().trim().toLowerCase();
    rows.clear();
    int[] counts = new int[3];
    tasks.sort(this::compare);
    for (TaskDTO t : tasks) {
      if (!(t.getName() + " " + t.getDelegator()).toLowerCase().contains(query)) continue;
      counts[0]++;
      int group = bucket(t);
      if (group != 0) counts[group]++;
      if (filter == 0 || filter == group) rows.add(new Row(t));
    }
    String[] labels = {msg.all(), msg.late(), msg.upcoming()};
    for (int i = 0; i < tabs.length; i++) {
      tabs[i].setText(labels[i] + " (" + counts[i] + ")");
      tabs[i].setStyleName("active", filter == i);
      tabs[i].getElement().setAttribute("aria-pressed", String.valueOf(filter == i));
    }
    if (rows.getWidgetCount() == 0) rows.add(new Label(msg.none()));
  }

  private class Row extends Button {
    private final TaskDTO task;
    private boolean held;
    private final Timer press = new Timer() {
      @Override public void run() {
        if (isAttached() && TasksPage.this.isVisible()) { held = true; toggle(); }
      }
    };

    Row(TaskDTO data) {
      task = data;
      setStyleName("task-row");
      span(task.getName(), "task-title");
      if ("private".equals(task.getClassification())) {
        span("", "task-lock").setAttribute("aria-label", msg.personal());
      }
      span(task.getDelegator(), "task-author");
      span(task.getPriority(), "task-prio p" + task.getLevel());
      String date = task.getEndDate();
      if (!date.isEmpty()) {
        String label = date.equals(today) ? msg.today() : date.equals(tomorrow) ? msg.tomorrow() :
            DateTimeFormat.getFormat(DateTimeFormat.PredefinedFormat.DATE_SHORT).format(iso.parse(date));
        span(label, bucket(task) == 1 ? "task-date overdue" : "task-date");
      }
      String value = task.getPercentCompleted() + "%";
      span("", "task-track").getStyle().setProperty("backgroundSize", value + " 100%");
      span(task.getPercentCompleted() + " %", "task-percent");
      if (!task.getExternalId().isEmpty()) { setEnabled(false); return; }
      addDomHandler(e -> e.preventDefault(), ContextMenuEvent.getType());
      addTouchStartHandler(e -> {
        held = false;
        press.cancel();
        if (task.getOwner() && !isSelectionMode() && e.getTouches().length() == 1) press.schedule(TaskSettings.selectionDelay());
      });
      addTouchMoveHandler(e -> press.cancel());
      addTouchCancelHandler(e -> press.cancel());
      addTouchEndHandler(e -> {
        press.cancel();
        if (held) e.preventDefault();
      });
      addMouseDownHandler(e -> held = false);
      addClickHandler(e -> {
        if (held) { held = false; return; }
        if (!isSelectionMode()) new TaskPage(task).show();
        else if (task.getOwner()) toggle();
      });
    }

    private com.google.gwt.dom.client.Element span(String value, String style) {
      com.google.gwt.dom.client.Element element = com.google.gwt.dom.client.Document.get().createSpanElement();
      element.setInnerText(value);
      element.setClassName(style);
      getElement().appendChild(element);
      return element;
    }

    private void toggle() {
      if (!selected.remove(task)) selected.add(task);
      setStyleName("task-selected", selected.contains(task));
      getElement().setAttribute("aria-pressed", String.valueOf(selected.contains(task)));
      setSelectionMode(!selected.isEmpty());
      header();
    }

    @Override protected void onUnload() { press.cancel(); super.onUnload(); }
  }

  private static class MenuEntry extends ActionItem {
    MenuEntry(String id, String label, Command command) {
      setId("task-" + id);
      Anchor anchor = new Anchor();
      anchor.setText(label);
      anchor.setHref("#");
      anchor.addClickHandler(e -> {
        e.preventDefault();
        ActionsMenu.close(getElement());
        command.execute();
      });
      HTMLPanel item = new HTMLPanel("li", "");
      item.add(anchor);
      initWidget(item);
    }
  }

  private void header() {
    if (!isVisible()) return;
    resetPageActions();
    PageHeader header = SpMobil.getMainPage().getHeader();
    header.closeMenuQVF();
    header.setSelectionLabel(isSelectionMode() ? msg.cancel() : null);
    showSort(false);
    sortButton.setEnabled(!isSelectionMode());
    search.setEnabled(!isSelectionMode());
    for (Button tab : tabs) tab.setEnabled(!isSelectionMode());
    if (!isSelectionMode()) {
      setPageTitle(msg.title());
      addActionShortcut(create);
      for (TaskDTO t : tasks) {
        if (t.getOwner() && t.getExternalId().isEmpty()) {
          addActionMenu(new MenuEntry("select", msg.select(), () -> { setSelectionMode(true); header(); }));
          break;
        }
      }
      return;
    }
    List<TaskDTO> selection = new ArrayList<>(selected);
    int count = selection.size();
    setPageTitle(count + " " + (count == 1 ? msg.oneSelected() : msg.selected()));
    if (count == 0) return;
    if (count == 1) addActionMenu(new MenuEntry("edit", msg.edit(), () -> {
      clearSelection();
      new TaskPage(selection.get(0)).show();
    }));
    String finish = count == 1 ? msg.finish() : msg.finishMany();
    addActionMenu(new MenuEntry("finish", finish, () ->
        confirm(selection, msg.confirmFinish(), finish, () -> TaskPage.finish(selection))));
    addActionMenu(new MenuEntry("priority", msg.changePriority(), () -> {
      clearSelection();
      new TaskPage(selection, true).show();
    }));
    addActionMenu(new MenuEntry("date", msg.changeDate(), () -> {
      clearSelection();
      new TaskPage(selection, false).show();
    }));
    addActionMenu(new MenuEntry("delete", msg.remove(), () ->
        confirm(selection, msg.deleteConfirmation(), msg.remove(),
            () -> EventBus.getInstance().fireEvent(new TasksDeleteEvent(selection)))).asDestructive());
  }

  private void confirm(List<TaskDTO> selection, String question, String label, Command action) {
    Snackbar.showStackedConfirmation(question, label, msg.cancel(), () -> {
      if (isVisible() && selected.equals(selection)) {
        clearSelection();
        action.execute();
      }
    }, null);
  }

  private void clearSelection() {
    selected.clear();
    setSelectionMode(false);
    render();
    header();
  }

  @Override public boolean canLeave() {
    if (sortPanel.isVisible()) { showSort(false); return false; }
    if (!isSelectionMode()) return true;
    clearSelection();
    return false;
  }

  @Override public void setVisible(boolean visible) {
    super.setVisible(visible);
    if (visible && ready) header();
  }

  @Override public void stop() {
    if (isSelectionMode()) SpMobil.getMainPage().getHeader().setSelectionLabel(null);
    EventBus.getInstance().removeHandler(AbstractTasksPagesEvent.TYPE, this);
    super.stop();
  }
}
