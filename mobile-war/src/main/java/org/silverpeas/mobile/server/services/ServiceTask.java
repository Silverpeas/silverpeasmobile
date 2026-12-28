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

package org.silverpeas.mobile.server.services;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.annotation.WebService;
import org.silverpeas.core.personalorganizer.model.Attendee;
import org.silverpeas.core.personalorganizer.model.ToDoHeader;
import org.silverpeas.core.personalorganizer.service.SilverpeasCalendar;
import org.silverpeas.core.util.ServiceProvider;
import org.silverpeas.core.web.rs.UserPrivilegeValidation;
import org.silverpeas.core.web.rs.annotation.Authorized;
import org.silverpeas.kernel.bundle.LocalizationBundle;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.mobile.shared.dto.TaskDTO;

import jakarta.transaction.Transactional;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.silverpeas.core.admin.user.model.User;

@WebService
@Authorized
@Path(ServiceTask.PATH)
public class ServiceTask extends AbstractRestWebService {

  @Context
  HttpServletRequest request;

  static final String PATH = "mobile/personalTask";
  private OrganizationController organizationController = OrganizationController.get();

  private LocalizationBundle todoMultilang = null;

  private LocalizationBundle getTodoMultiLang() {
    if (todoMultilang == null) {
      todoMultilang = ResourceLocator
          .getLocalizationBundle("org.silverpeas.todo.multilang.todo", getUser().getUserPreferences().getLanguage());
    }
    return todoMultilang;
  }

  @GET
  @Produces(MediaType.APPLICATION_JSON)
  @Path("all")
  public List<TaskDTO> loadTasks() {
    String me = getUser().getId();
    Map<String, ToDoHeader> tasks = new LinkedHashMap<>();
    // Keep tasks delegated to others visible even when the owner is not an attendee.
    getCalendar().getNotCompletedToDosForUser(me).forEach(t -> tasks.put(t.getId(), t));
    getCalendar().getOrganizerToDos(me).forEach(t -> tasks.put(t.getId(), t));
    if (tasks.isEmpty()) return Collections.emptyList();
    Map<String, List<Attendee>> assignments = getCalendar().getToDoAttendees(tasks.keySet());
    Set<String> ids = new HashSet<>();
    tasks.values().forEach(t -> ids.add(t.getDelegatorId()));
    assignments.values().forEach(list -> list.forEach(a -> ids.add(a.getUserId())));
    Map<String, String> names = new HashMap<>();
    for (User user : organizationController.getUserDetails(ids.toArray(new String[0]))) {
      if (user != null) names.put(user.getId(), user.getDisplayedName());
    }
    List<TaskDTO> result = new ArrayList<>();
    for (ToDoHeader todo : tasks.values()) {
      result.add(populate(todo, assignments.getOrDefault(todo.getId(), Collections.emptyList()), names));
    }
    return result;
  }

  private ToDoHeader accessible(String id, boolean ownerOnly) {
    if (id == null || !id.matches("[0-9]+")) throw new BadRequestException();
    ToDoHeader todo = getCalendar().getToDoHeader(id);
    String me = getUser().getId();
    if (todo == null || todo.getCompletedDate() != null ||
        (todo.getExternalId() != null && !todo.getExternalId().isEmpty()) ||
        (!me.equals(todo.getDelegatorId()) && (ownerOnly ||
          getCalendar().getToDoAttendees(id).stream().noneMatch(a -> me.equals(a.getUserId()))))) {
      throw new ForbiddenException();
    }
    return todo;
  }

  private void apply(ToDoHeader todo, TaskDTO task) {
    if (task.getLevel() != null) {
      if (task.getLevel() < 0 || task.getLevel() > 3) throw new BadRequestException();
      todo.getPriority().setValue(task.getLevel());
    }
    if (task.getEndDate() != null) {
      try {
        Date end = task.getEndDate().isEmpty() ? null : java.sql.Date.valueOf(LocalDate.parse(task.getEndDate()));
        todo.setEndDate(end);
        if (end == null) todo.setEndHour(null);
        if (end != null && todo.getStartDate() != null && todo.getEndDate().before(todo.getStartDate())) {
          throw new BadRequestException();
        }
      } catch (DateTimeParseException | java.text.ParseException e) {
        throw new BadRequestException();
      }
    }
    if (Boolean.TRUE.equals(task.getComplete())) {
      todo.setPercentCompleted(100);
      todo.setCompletedDate(new Date());
    }
  }

  private void save(ToDoHeader todo, TaskDTO task) {
    boolean create = todo.getId() == null;
    if (task.getPercentCompleted() < 0 || task.getPercentCompleted() > 100) throw new BadRequestException();
    todo.setPercentCompleted(task.getPercentCompleted());
    if (getUser().getId().equals(todo.getDelegatorId())) {
      if (task.getName() == null || task.getName().isBlank()) throw new BadRequestException();
      todo.setName(task.getName().trim());
      if (task.getClassification() != null) {
        if (!Set.of("private", "public").contains(task.getClassification())) throw new BadRequestException();
        todo.getClassification().setString(task.getClassification());
      }
      apply(todo, task);
      String[] users = task.getAttendeeIds();
      if (users == null && create) users = new String[]{getUser().getId()};
      if (users != null) {
        if (users.length == 0) throw new BadRequestException();
        users = Arrays.stream(users).distinct().toArray(String[]::new);
        for (String id : users) {
          if (id == null || !id.matches("[0-9]+") || organizationController.getUserDetail(id) == null)
            throw new BadRequestException();
        }
      }
      String id = todo.getId();
      if (create) id = getCalendar().addToDo(todo);
      else getCalendar().updateToDo(todo);
      if (users != null) getCalendar().setToDoAttendees(id, users);
      task.setId(id);
    } else {
      // Attendees can only report progress, as in the desktop editor.
      if (Boolean.TRUE.equals(task.getComplete())) throw new ForbiddenException();
      getCalendar().updateToDo(todo);
    }
  }

  @PUT
  @Transactional
  @Consumes(MediaType.APPLICATION_JSON)
  public void updateTask(TaskDTO task) {
    save(accessible(task.getId(), false), task);
  }

  @PUT
  @Path("batch")
  @Transactional
  @Consumes(MediaType.APPLICATION_JSON)
  public void updateTasks(List<TaskDTO> changes) {
    List<ToDoHeader> updates = new ArrayList<>();
    for (TaskDTO change : changes) {
      ToDoHeader todo = accessible(change.getId(), true);
      apply(todo, change);
      updates.add(todo);
    }
    updates.forEach(getCalendar()::updateToDo);
  }

  @DELETE
  @Transactional
  @Consumes(MediaType.APPLICATION_JSON)
  public void deleteTasks(List<TaskDTO> tasks) {
    for (TaskDTO task : tasks) accessible(task.getId(), true);
    for (TaskDTO task : tasks) getCalendar().removeToDo(task.getId());
  }

  @POST
  @Transactional
  @Produces(MediaType.APPLICATION_JSON)
  @Consumes(MediaType.APPLICATION_JSON)
  public TaskDTO createTask(TaskDTO task) {
    save(new ToDoHeader(task.getName(), getUser().getId()), task);
    return task;
  }

  private TaskDTO populate(ToDoHeader todo, List<Attendee> attendees, Map<String, String> names) {
    TaskDTO task = new TaskDTO();
    task.setOwner(getUser().getId().equals(todo.getDelegatorId()));
    task.setLevel(todo.getPriority().getValue());
    task.setClassification(todo.getClassification().getString());
    task.setAttendeeIds(attendees.stream().map(Attendee::getUserId).toArray(String[]::new));
    task.setAttendeeNames(attendees.stream().map(a -> names.getOrDefault(a.getUserId(), a.getUserId()))
        .toArray(String[]::new));
    task.setId(todo.getId());
    task.setName(todo.getName());
    task.setPercentCompleted(Math.max(0, todo.getPercentCompleted()));
    task.setPriority(getTodoMultiLang().getString("priorite" + task.getLevel()));
    task.setEndDate("");
    if (todo.getEndDate() != null) {
      task.setEndDate(new java.sql.Date(todo.getEndDate().getTime()).toLocalDate().toString());
    }
    task.setDelegator(names.getOrDefault(todo.getDelegatorId(), ""));
    task.setExternalId(Objects.toString(todo.getExternalId(), ""));
    return task;
  }

  private SilverpeasCalendar getCalendar() {
    return ServiceProvider.getService(SilverpeasCalendar.class);
  }

  @Override
  protected String getResourceBasePath() {
    return PATH;
  }

  @Override
  public String getComponentId() {
    return null;
  }

  @Override
  public void validateUserAuthorization(final UserPrivilegeValidation validation) {
  }

}
