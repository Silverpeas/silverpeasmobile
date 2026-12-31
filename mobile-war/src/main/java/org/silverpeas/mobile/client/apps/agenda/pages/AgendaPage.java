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

package org.silverpeas.mobile.client.apps.agenda.pages;

import com.google.gwt.core.client.GWT;
import com.google.gwt.dom.client.Document;
import com.google.gwt.dom.client.Element;
import com.google.gwt.i18n.client.DateTimeFormat;
import com.google.gwt.uibinder.client.UiBinder;
import com.google.gwt.uibinder.client.UiField;
import com.google.gwt.user.client.ui.*;
import com.google.gwt.user.datepicker.client.CalendarUtil;
import org.silverpeas.mobile.client.apps.agenda.events.app.CalendarLoadEvent;
import org.silverpeas.mobile.client.apps.agenda.events.pages.AbstractAgendaPagesEvent;
import org.silverpeas.mobile.client.apps.agenda.events.pages.AgendaPagesEventHandler;
import org.silverpeas.mobile.client.apps.agenda.events.pages.CalendarLoadedEvent;
import org.silverpeas.mobile.client.apps.agenda.pages.AgendaSettings.View;
import org.silverpeas.mobile.client.apps.agenda.resources.AgendaMessages;
import org.silverpeas.mobile.client.apps.favorites.pages.widgets.AddToFavoritesButton;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.app.App;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.client.components.base.widgets.AddButton;
import org.silverpeas.mobile.shared.dto.BaseDTO;
import org.silverpeas.mobile.shared.dto.ContentsTypes;
import org.silverpeas.mobile.shared.dto.almanach.CalendarDTO;
import org.silverpeas.mobile.shared.dto.almanach.CalendarEventDTO;
import org.silverpeas.mobile.shared.dto.navigation.ApplicationInstanceDTO;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AgendaPage extends PageContent implements AgendaPagesEventHandler {

  private static AgendaPageUiBinder uiBinder = GWT.create(AgendaPageUiBinder.class);
  @UiField(provided = true) protected AgendaMessages msg = GWT.create(AgendaMessages.class);
  @UiField HTMLPanel container;
  @UiField HTML introduction;
  @UiField ListBox calendarsList;
  @UiField Button month, week, planning, previous, period, next;
  @UiField FlowPanel grid, events;

  private final String[] months = {msg.january(), msg.february(), msg.march(), msg.april(),
      msg.may(), msg.june(), msg.july(), msg.august(), msg.september(), msg.october(),
      msg.november(), msg.december()};
  private final String[] days = {msg.monday(), msg.tuesday(), msg.wednesday(), msg.thursday(),
      msg.friday(), msg.saturday(), msg.sunday()};
  private final Map<Long, List<Occurrence>> byDay = new HashMap<>();
  private final Map<String, CalendarDTO> calendarsById = new HashMap<>();
  private ApplicationInstanceDTO instance;
  private List<CalendarDTO> calendars;
  private List<BaseDTO> allowedUsersAndGroups;
  private final AgendaSettings settings = new AgendaSettings();
  private final AgendaFormats formats = new AgendaFormats(msg);
  private View view = settings.initialView;
  private Date selected = today();
  private Date first, limit, gridStart, gridEnd;
  private boolean loading;
  private boolean actionsInstalled;

  interface AgendaPageUiBinder extends UiBinder<Widget, AgendaPage> {}

  public AgendaPage() {
    setPageTitle(msg.title());
    initWidget(uiBinder.createAndBindUi(this));
    container.getElement().setId("mobile-agenda");
    EventBus.getInstance().addHandler(AbstractAgendaPagesEvent.TYPE, this);
    calendarsList.getElement().setAttribute("aria-label", msg.calendarField());
    calendarsList.addChangeHandler(e -> render());
    month.addClickHandler(e -> switchView(View.MONTH));
    week.addClickHandler(e -> switchView(View.WEEK));
    planning.addClickHandler(e -> switchView(View.PLANNING));
    previous.addClickHandler(e -> move(-1));
    next.addClickHandler(e -> move(1));
    period.addClickHandler(e -> select(today()));
  }

  public void setAllowedUsersAndGroups(List<BaseDTO> users) {
    allowedUsersAndGroups = users;
  }

  public void setCalendars(List<CalendarDTO> list) {
    // Stable ordering, independent of the REST response order and the active filter.
    calendars = new ArrayList<>(list);
    calendars.sort((a, b) -> a.isMain() == b.isMain()
        ? a.getId().compareTo(b.getId()) : (a.isMain() ? -1 : 1));
    calendarsList.setVisible(list.size() > 1);
    calendarsList.addItem(msg.allCalendars(), "");
    for (CalendarDTO cal : calendars) {
      calendarsById.put(cal.getId(), cal);
      calendarsList.addItem(cal.getTitle(), cal.getId());
    }
    reload();
  }

  private void installActions() {
    if (!instance.getPersonnal()) {
      AddToFavoritesButton favorite = new AddToFavoritesButton();
      addActionMenu(favorite);
      favorite.init(instance.getId(), instance.getId(), ContentsTypes.Component.name(), getPageTitle());
      if (!instance.getRights().getWriter() && !instance.getRights().getPublisher()
          && !instance.getRights().getManager()) return;
    }
    if (calendars.isEmpty()) return;
    AddButton create = new AddButton();
    create.setId("create-event");
    create.setCallback(() -> {
      EditEventPage edit = new EditEventPage(settings);
      edit.setData(instance, calendars);
      edit.setAllowedUsersAndGroups(allowedUsersAndGroups);
      edit.initializeDate(AgendaFormats.DATE.format(selected), calendarsList.getSelectedValue(), this::reload);
      edit.show();
    });
    addActionShortcut(create);
  }

  private static Date today() {
    Date day = new Date();
    CalendarUtil.resetTime(day);
    return day;
  }

  private static Date plus(Date day, int count) {
    Date copy = new Date(day.getTime());
    CalendarUtil.addDaysToDate(copy, count);
    return copy;
  }

  public static Date startOfWeek(Date day) {
    return plus(day, -weekday(day));
  }

  private static int weekday(Date day) {
    return (day.getDay() + 6) % 7;
  }

  private String label(Date day) {
    String monthName = months[day.getMonth()];
    return msg.dayHeading(days[weekday(day)], String.valueOf(day.getDate()), monthName);
  }

  private void switchView(View target) {
    view = target;
    render();
  }

  private void move(int direction) {
    Date date = new Date(selected.getTime());
    if (view == View.WEEK) {
      CalendarUtil.addDaysToDate(date, direction * 7);
    } else {
      CalendarUtil.addMonthsToDate(date, direction);
    }
    select(date);
  }

  private void select(Date day) {
    selected = day;
    if (day.before(first) || !day.before(limit)) reload();
    else render();
  }

  // Fetch whole weeks, including the adjacent days shown in the monthly grid.
  private void reload() {
    first = plus(selected, 1 - selected.getDate());
    limit = new Date(first.getTime());
    CalendarUtil.addMonthsToDate(limit, 1);
    gridStart = startOfWeek(first);
    gridEnd = plus(limit, (7 - weekday(limit)) % 7);
    byDay.clear();
    loading = true;
    render();
    EventBus.getInstance().fireEvent(new CalendarLoadEvent(gridStart, gridEnd));
  }

  private String requestedEvent;

  public void setRequestedEvent(String requestedEvent) {
    this.requestedEvent = requestedEvent;
  }

  @Override
  public void onCalendarEventsLoaded(CalendarLoadedEvent event) {
    if (getApp() == null || event.getInstance() != instance) return;
    loading = false;
    byDay.clear();
    for (CalendarEventDTO dto : event.getEvents()) {
      CalendarDTO cal = calendarsById.get(dto.getCalendarId());
      if (cal == null) continue;
      Occurrence occurrence = new Occurrence(dto, cal);
      Date day = new Date(Math.max(gridStart.getTime(), occurrence.start.getTime()));
      CalendarUtil.resetTime(day);
      while (day.before(gridEnd) && day.before(occurrence.end)) {
        byDay.computeIfAbsent(day.getTime(), k -> new ArrayList<>()).add(occurrence);
        day = plus(day, 1);
      }
    }
    for (List<Occurrence> entries : byDay.values()) {
      entries.sort((a, b) -> a.start.compareTo(b.start));
    }
    render();
    if (!actionsInstalled) {
      installActions();
      actionsInstalled = true;
    }
    if (requestedEvent != null && isVisible()) {
      String id = requestedEvent;
      requestedEvent = null;
      for (CalendarEventDTO item : event.getEvents()) {
        CalendarDTO calendar = calendarsById.get(item.getCalendarId());
        if (calendar != null && item.getEventId().endsWith(id)) {
          EventPage detail = new EventPage();
          detail.setData(instance, item, calendar);
          detail.show();
          return;
        }
      }
    }
  }

  private String color(CalendarDTO calendar) {
    return settings.color(calendars.indexOf(calendar));
  }

  private static class Occurrence {
    final CalendarEventDTO dto;
    final CalendarDTO calendar;
    final Date start, end;

    Occurrence(CalendarEventDTO dto, CalendarDTO calendar) {
      this.dto = dto;
      this.calendar = calendar;
      DateTimeFormat format = dto.isOnAllDay() ? AgendaFormats.DATE : AgendaFormats.TIMESTAMP;
      start = format.parse(dto.getStartDate());
      end = format.parse(dto.getEndDate());
    }
  }

  private List<Occurrence> entries(Date day) {
    List<Occurrence> result = new ArrayList<>();
    String filter = calendarsList.getSelectedValue();
    List<Occurrence> values = byDay.get(day.getTime());
    if (values != null) {
      for (Occurrence item : values) {
        if (filter.isEmpty() || filter.equals(item.calendar.getId())) result.add(item);
      }
    }
    return result;
  }

  private void render() {
    month.getElement().setAttribute("aria-pressed", String.valueOf(view == View.MONTH));
    week.getElement().setAttribute("aria-pressed", String.valueOf(view == View.WEEK));
    planning.getElement().setAttribute("aria-pressed", String.valueOf(view == View.PLANNING));
    String nameOfMonth = months[selected.getMonth()];
    String title = nameOfMonth.substring(0, 1).toUpperCase() + nameOfMonth.substring(1);
    period.setText(msg.monthHeading(title, String.valueOf(selected.getYear() + 1900)));
    grid.clear();
    events.clear();
    grid.setVisible(view != View.PLANNING);
    boolean empty;
    if (view == View.PLANNING) {
      for (Date day = first; day.before(limit); day = plus(day, 1)) {
        List<Occurrence> items = entries(day);
        if (!items.isEmpty()) showDay(day, items);
      }
      empty = events.getWidgetCount() == 0;
    } else {
      for (String name : days) grid.add(new Label(name.substring(0, 1)));
      Date start = view == View.WEEK ? startOfWeek(selected) : gridStart;
      Date end = view == View.WEEK ? plus(start, 7) : gridEnd;
      for (Date day = start; day.before(end); day = plus(day, 1)) addDay(day);
      List<Occurrence> items = entries(selected);
      showDay(selected, items);
      empty = items.isEmpty();
    }
    if (!loading && empty) {
      Label message = new Label(msg.emptyPeriod());
      message.setStyleName("ag-empty");
      events.add(message);
    }
  }

  private static Element span(Element parent, String text) {
    Element child = Document.get().createSpanElement();
    child.setInnerText(text);
    parent.appendChild(child);
    return child;
  }

  private void addDay(Date day) {
    Button cell = new Button();
    cell.setText(String.valueOf(day.getDate()));
    if (day.getMonth() != selected.getMonth()) cell.addStyleName("ag-adjacent");
    if (day.equals(today())) cell.addStyleName("ag-today");
    cell.getElement().setAttribute("aria-pressed", String.valueOf(day.equals(selected)));
    List<Occurrence> items = entries(day);
    cell.getElement().setAttribute("aria-label", msg.dayCount(label(day), String.valueOf(items.size())));
    Element dots = span(cell.getElement(), "");
    // Show each calendar before repeating a color on busy days.
    List<String> markers = new ArrayList<>();
    for (Occurrence item : items) {
      String marker = color(item.calendar);
      if (!markers.contains(marker)) markers.add(marker);
      if (markers.size() >= settings.maxIndicators) break;
    }
    for (int i = 0; i < Math.min(items.size(), settings.maxIndicators); i++) {
      String marker = i < markers.size() ? markers.get(i) : color(items.get(i).calendar);
      span(dots, "").getStyle().setBackgroundColor(marker);
    }
    cell.addClickHandler(e -> select(day));
    grid.add(cell);
  }

  private void showDay(Date day, List<Occurrence> items) {
    Button heading = new Button();
    heading.setStyleName("ag-heading");
    heading.setText(label(day));
    if (view != View.PLANNING) {
      span(heading.getElement(), msg.today());
      heading.addClickHandler(e -> select(today()));
    } else {
      if (day.equals(today())) span(heading.getElement(), msg.today());
      heading.addClickHandler(e -> {
        view = View.WEEK;
        select(day);
      });
    }
    events.add(heading);
    for (Occurrence item : items) {
      Button row = new Button();
      row.setStyleName("ag-row");
      Element times = span(row.getElement(), "");
      if (item.dto.isOnAllDay()) {
        times.setInnerText(msg.dayLong());
      } else {
        times.setInnerText(formats.time.format(item.start.before(day) ? day : item.start));
        span(times, item.end.before(plus(day, 1)) ? formats.time.format(item.end) : msg.endOfDay());
      }
      Element info = span(row.getElement(), item.dto.getTitle());
      info.getStyle().setBorderColor(color(item.calendar));
      String location = item.dto.getLocation();
      if (location != null && !location.isEmpty()) span(info, location);
      if (calendars.size() > 1) span(info, item.calendar.getTitle());
      row.addClickHandler(e -> {
        EventPage detail = new EventPage();
        detail.setData(instance, item.dto, item.calendar);
        detail.setCalendarColor(color(item.calendar));
        detail.show();
      });
      events.add(row);
    }
  }

  @Override
  public void stop() {
    super.stop();
    EventBus.getInstance().removeHandler(AbstractAgendaPagesEvent.TYPE, this);
  }

  @Override
  public void setApp(final App app) {
    super.setApp(app);
    instance = app.getApplicationInstance();
    introduction.setHTML(app.getApplicationInstance().getIntroduction());
  }
}
