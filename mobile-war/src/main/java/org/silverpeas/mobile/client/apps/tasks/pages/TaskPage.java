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

import com.google.gwt.core.client.GWT;
import com.google.gwt.user.client.Command;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.tasks.events.app.TasksLoadEvent;
import org.silverpeas.mobile.client.apps.tasks.resources.TasksMessages;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.network.rest.RestCallback;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.components.Snackbar;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.client.components.userselection.UserSelectionPage;
import org.silverpeas.mobile.client.components.userselection.events.components.*;
import org.silverpeas.mobile.client.components.userselection.events.pages.AllowedUsersAndGroupsLoadedEvent;
import org.silverpeas.mobile.shared.dto.*;

import java.util.*;

public class TaskPage extends PageContent implements UserSelectionComponentEventHandler {
  private static final TasksMessages msg = GWT.create(TasksMessages.class);
  private final FlowPanel root = new FlowPanel();
  private final TextBox date = new TextBox();
  private final TextArea name = new TextArea();
  private final TextBox range = new TextBox();
  private final Label percent = new Label();
  private final FlowPanel people = new FlowPanel();
  private final Map<String, String> users = new LinkedHashMap<>();
  private final List<Button> actions = new ArrayList<>();
  private int level;
  private String classification;
  private static final String PICKER = "personalTask";

  public TaskPage() { this((TaskDTO) null); }

  private void init(String title) {
    initWidget(root);
    root.setStyleName("guard-unsaved fav-editor task-editor");
    setPageTitle(title);
  }

  public TaskPage(TaskDTO task) {
    boolean create = task == null;
    boolean owner = create || task.getOwner();
    init(create ? msg.create() : msg.edit());
    field(msg.nameField(), name);
    name.setText(create ? "" : task.getName());
    name.setEnabled(owner);
    root.add(percent);
    range.getElement().setAttribute("type", "range");
    int initialProgress = create ? 0 : task.getPercentCompleted();
    range.getElement().setAttribute("step", String.valueOf(TaskSettings.progressStep(initialProgress)));
    range.getElement().setAttribute("aria-label", msg.progress());
    range.setStyleName("task-slider");
    root.add(range);
    range.setText(String.valueOf(initialProgress));
    elemental2.dom.Element slider = jsinterop.base.Js.uncheckedCast(range.getElement());
    slider.addEventListener("input", e -> progress());
    progress();
    level = create ? TaskSettings.priority() : task.getLevel();
    classification = create ? TaskSettings.classification() : task.getClassification();
    priorities(owner);
    root.add(new Label(msg.privacy()));
    if ("private".equals(classification) || "public".equals(classification)) {
      choices(new String[]{msg.personal(), msg.shared()}, "private".equals(classification) ? 0 : 1,
          owner, i -> classification = i == 0 ? "private" : "public");
    } else {
      root.add(new Label(classification));
    }
    deadline(create ? "" : task.getEndDate(), owner);
    root.add(new Label(msg.people()));
    root.add(people);
    if (create) {
      users.put(SpMobil.getUser().getId(), (SpMobil.getUser().getFirstName() + " " +
          SpMobil.getUser().getLastName()).trim());
    } else {
      for (int i = 0; i < task.getAttendeeIds().length; i++) {
        users.put(task.getAttendeeIds()[i], task.getAttendeeNames()[i]);
      }
    }
    renderPeople();
    if (owner) {
      EventBus.getInstance().addHandler(AbstractUserSelectionComponentEvent.TYPE, this);
      action(msg.choose(), this::choosePeople, true);
      if (!create) action(msg.finish(), () -> Snackbar.showStackedConfirmation(msg.confirmFinish(),
          msg.finish(), msg.cancel(), () -> save(task, true), null), true);
    }
    action(create ? msg.actionCreate() : msg.save(), () -> save(task, false), false);
  }

  private void field(String label, Widget input) {
    root.add(new Label(label));
    input.getElement().setAttribute("aria-label", label);
    root.add(input);
  }

  private void progress() {
    percent.setText(msg.progress() + "   " + range.getText() + " %");
    range.getElement().getStyle().setProperty("backgroundSize", range.getText() + "% 100%");
  }

  private void action(String label, Command command, boolean secondary) {
    Button button = new Button();
    button.setText(label);
    if (secondary) button.setStyleName("task-secondary");
    button.addClickHandler(e -> command.execute());
    root.add(button);
    actions.add(button);
  }

  private void choices(String[] labels, int active, boolean enabled, java.util.function.IntConsumer select) {
    FlowPanel group = new FlowPanel();
    group.setStyleName("task-choices");
    root.add(group);
    for (int i = 0; i < labels.length; i++) {
      final int index = i;
      Button button = new Button();
      button.setText(labels[i]);
      button.setEnabled(enabled);
      button.getElement().setAttribute("aria-pressed", String.valueOf(i == active));
      button.addClickHandler(e -> {
        for (Widget item : group) item.getElement().setAttribute("aria-pressed", String.valueOf(item == button));
        select.accept(index);
      });
      group.add(button);
    }
  }

  private void priorities(boolean enabled) {
    root.add(new Label(msg.priority()));
    int[] levels = {3, 2, 1, 0};
    choices(new String[]{msg.low(), msg.medium(), msg.high(), msg.undefined()}, 3 - level,
        enabled, index -> level = levels[index]);
  }

  private void deadline(String value, boolean enabled) {
    date.getElement().setAttribute("type", "date");
    date.setText(value);
    date.setEnabled(enabled);
    field(msg.due(), date);
    if (enabled) action(msg.clearDate(), () -> date.setText(""), true);
  }

  private void renderPeople() {
    people.clear();
    for (String user : users.values()) people.add(new Label(user));
  }

  private void choosePeople() {
    busy(true);
    ServicesLocator.getServiceNotifications().getAllowedUsersAndGroups(null, null,
        new RestCallback<List<BaseDTO>>() {
          public void onFailure(RestMethod method, Throwable t) { busy(false); error(); }
          public void onSuccess(RestMethod method, List<BaseDTO> result) {
            busy(false);
            if (!isVisible()) return;
            List<BaseDTO> allowed = new ArrayList<>();
            for (BaseDTO entry : result) if (entry instanceof UserDTO) allowed.add(entry);
            UserSelectionPage picker = new UserSelectionPage();
            picker.setPageTitle(msg.people());
            picker.setContentId(PICKER);
            picker.setPreSelectedUsersIds(new ArrayList<>(users.keySet()));
            picker.show();
            picker.onAllowedUsersAndGroupsLoaded(new AllowedUsersAndGroupsLoadedEvent(allowed, true));
          }
        });
  }

  @Override public void onUsersAndGroupSelected(UsersAndGroupsSelectedEvent event) {
    if (!PICKER.equals(event.getContentId())) return;
    users.clear();
    for (BaseDTO entry : event.getUsersAndGroupsSelected()) {
      if (entry instanceof UserDTO) {
        UserDTO user = (UserDTO) entry;
        users.put(user.getId(), (user.getFirstName() + " " + user.getLastName()).trim());
      }
    }
    renderPeople();
  }

  @Override public void stop() {
    EventBus.getInstance().removeHandler(AbstractUserSelectionComponentEvent.TYPE, this);
    super.stop();
  }

  private void busy(boolean busy) {
    for (Button button : actions) button.setEnabled(!busy);
  }

  private static void error() {
    Snackbar.show(msg.failed(), Snackbar.DELAY, Snackbar.WARNING);
  }

  private static <T> RestCallback<T> callback(TaskPage page) {
    return new RestCallback<T>() {
      public void onFailure(RestMethod method, Throwable t) {
        if (page != null) page.busy(false);
        error();
      }
      public void onSuccess(RestMethod method, T result) {
        if (page != null && page.isVisible()) page.back();
        EventBus.getInstance().fireEvent(new TasksLoadEvent());
      }
    };
  }

  private void save(TaskDTO task, boolean close) {
    if (name.getText().trim().isEmpty() || users.isEmpty()) {
      Snackbar.show(msg.required(), Snackbar.DELAY, Snackbar.WARNING);
      return;
    }
    TaskDTO change = new TaskDTO();
    if (task != null) change.setId(task.getId());
    change.setName(name.getText().trim());
    change.setPercentCompleted(Integer.parseInt(range.getText()));
    change.setLevel(level);
    change.setEndDate(date.getText());
    if ("private".equals(classification) || "public".equals(classification)) {
      change.setClassification(classification);
    }
    change.setAttendeeIds(users.keySet().toArray(new String[0]));
    change.setComplete(close);
    busy(true);
    if (task == null) ServicesLocator.getServiceTasks().createTask(change, callback(this));
    else ServicesLocator.getServiceTasks().updateTask(change, callback(this));
  }

  public TaskPage(List<TaskDTO> selection, boolean priority) {
    init(priority ? msg.changePriority() : msg.changeDate());
    TaskDTO first = selection.get(0);
    if (priority) {
      level = first.getLevel();
      priorities(true);
    } else deadline(first.getEndDate(), true);
    action(msg.save(), () -> {
      busy(true);
      batch(selection, priority ? level : null, priority ? null : date.getText(), false, this);
    }, false);
  }

  static void finish(List<TaskDTO> selection) {
    batch(selection, null, null, true, null);
  }

  private static void batch(List<TaskDTO> selection, Integer priority, String date, boolean close, TaskPage page) {
    List<TaskDTO> changes = new ArrayList<>();
    for (TaskDTO task : selection) {
      TaskDTO change = new TaskDTO();
      change.setId(task.getId());
      change.setLevel(priority);
      change.setEndDate(date);
      change.setComplete(close);
      changes.add(change);
    }
    ServicesLocator.getServiceTasks().updateTasks(changes, callback(page));
  }
}
