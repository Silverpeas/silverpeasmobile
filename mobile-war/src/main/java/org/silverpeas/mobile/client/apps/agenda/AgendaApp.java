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

package org.silverpeas.mobile.client.apps.agenda;

import com.google.gwt.core.client.GWT;
import com.google.gwt.i18n.client.DateTimeFormat;
import com.google.gwt.user.datepicker.client.CalendarUtil;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.agenda.events.TimeRange;
import org.silverpeas.mobile.client.apps.agenda.events.app.*;
import org.silverpeas.mobile.client.apps.agenda.events.pages.*;
import org.silverpeas.mobile.client.apps.agenda.pages.AgendaPage;
import org.silverpeas.mobile.client.apps.agenda.pages.EventPage;
import org.silverpeas.mobile.client.apps.agenda.resources.AgendaMessages;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.AbstractNavigationEvent;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.NavigationAppInstanceChangedEvent;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.NavigationEventHandler;
import org.silverpeas.mobile.client.apps.navigation.events.app.external.NavigationShowContentEvent;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.Notification;
import org.silverpeas.mobile.client.common.ServicesLocator;
import org.silverpeas.mobile.client.common.app.App;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.common.network.rest.RestMethodCallbackOnlineOnly;
import org.silverpeas.mobile.shared.dto.BaseDTO;
import org.silverpeas.mobile.shared.dto.ContentsTypes;
import org.silverpeas.mobile.shared.dto.UserDTO;
import org.silverpeas.mobile.shared.dto.almanach.CalendarDTO;
import org.silverpeas.mobile.shared.dto.almanach.CalendarEventAttendeeDTO;
import org.silverpeas.mobile.shared.dto.almanach.CalendarEventDTO;
import org.silverpeas.mobile.shared.dto.documents.DocumentType;
import org.silverpeas.mobile.shared.dto.documents.SimpleDocumentDTO;
import org.silverpeas.mobile.shared.dto.navigation.ApplicationInstanceDTO;
import org.silverpeas.mobile.shared.dto.navigation.Apps;
import org.silverpeas.mobile.shared.dto.reminder.ReminderDTO;

import org.silverpeas.mobile.client.common.navigation.PageHistory;
import org.silverpeas.mobile.client.components.base.PageContent;

import java.util.function.Consumer;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class AgendaApp extends App implements AgendaAppEventHandler, NavigationEventHandler {

  private AgendaMessages msg;
  private List<CalendarDTO> calendars = null;

  private List<CalendarEventDTO> appEvents = new ArrayList<>();

  public static final String EVENT_REMINDER_TYPE = "CalendarEvent";

  public AgendaApp(){
    super();
    msg = GWT.create(AgendaMessages.class);
    EventBus.getInstance().addHandler(AbstractAgendaAppEvent.TYPE, this);
    EventBus.getInstance().addHandler(AbstractNavigationEvent.TYPE, this);
  }

  public List<CalendarEventDTO> getAppEvents() {
    return appEvents;
  }

  public void start(){
    // always start
  }

  @Override
  public void stop() {
    // nevers stop
  }

  @Override
  public void appInstanceChanged(final NavigationAppInstanceChangedEvent event) {
    openAgenda(event, null, null);
  }

  private void openAgenda(NavigationAppInstanceChangedEvent event, String requestedEvent, PageContent source) {
    if (event.getInstance().getType().equals(Apps.almanach.name()) || event.getInstance().getType().equals(Apps.userCalendar.name())) {
      setApplicationInstance(event.getInstance());

      RestMethodCallbackOnlineOnly action = new RestMethodCallbackOnlineOnly<List<CalendarDTO>>() {
        @Override
        public void attempt() {
          super.attempt();
          if (getApplicationInstance().getType().equals(Apps.userCalendar.name())) {
            ServicesLocator.getServiceUserCalendar().getCalendars(getApplicationInstance().getId(), this);
          } else {
            ServicesLocator.getServiceAlmanach().getCalendars(getApplicationInstance().getId(), this);
          }
        }

        @Override
        public void onSuccess(final RestMethod method, final List<CalendarDTO> calendars) {
          super.onSuccess(method, calendars);
          if (source != null && !source.isVisible()) return;
          AgendaApp.this.calendars = calendars;
          if (source != null && requestedEvent != null) {
            loadCalendarEvents(new CalendarLoadEvent(null, TimeRange.weeks), items -> {
              if (!source.isVisible()) return;
              for (CalendarEventDTO item : items) {
                if (!item.getEventId().endsWith(requestedEvent)) continue;
                for (CalendarDTO calendar : calendars) {
                  if (calendar.getId().equals(item.getCalendarId())) {
                    EventPage detail = new EventPage();
                    detail.setData(event.getInstance(), item, calendar);
                    detail.show();
                    return;
                  }
                }
              }
              Notification.alert(msg.noEvent());
            });
            return;
          }
          AgendaPage page = new AgendaPage();
          page.setRequestedEvent(requestedEvent);
          page.setPageTitle(event.getInstance().getLabel());
          loadUsersAndGroups(page);
          page.setApp(AgendaApp.this);
          page.setCalendars(calendars);
          page.show();
        }
      };
      action.attempt();
    }
  }

  @Override
  public void showContent(final NavigationShowContentEvent event) {
    if (event.getContent().getInstanceId() != null) {
      if (!event.getContent().getInstanceId().startsWith(Apps.almanach.name())) return;
    }
    if (event.getContent().getType().equals("Component")) {
      super.showContent(event);
    } else if (event.getContent().getType().equals(ContentsTypes.CalendarEventOccurrence.name())) {
      openOccurrence(event.getContent().getId());
    } else if (event.getContent().getType().equals(ContentsTypes.Event.name())) {
      final String contributionId = event.getContent().getContributionId();
      PageHistory history = PageHistory.getInstance();
      PageContent current = history.size() == 0 ? null : history.getCurrent();
      PageContent source = current != null && current.getApp() != null &&
          Apps.discussion.name().equals(current.getApp().getAppName()) ? current : null;
      RestMethodCallbackOnlineOnly action = new RestMethodCallbackOnlineOnly<ApplicationInstanceDTO>() {

        @Override
        public void attempt() {
          ServicesLocator.getServiceNavigation()
              .getApp(null, contributionId, ContentsTypes.Event.name(), this);
        }

        @Override
        public void onSuccess(final RestMethod method,
            final ApplicationInstanceDTO app) {
          super.onSuccess(method, app);
          if (source != null && !source.isVisible()) return;
          setApplicationInstance(app);
          NavigationAppInstanceChangedEvent e1 = new NavigationAppInstanceChangedEvent(getApplicationInstance());
          openAgenda(e1, app.getExtraId(), source);
        }
      };
      action.attempt();
    }
  }

  private void openOccurrence(String permalink) {
    new RestMethodCallbackOnlineOnly<ApplicationInstanceDTO>() {
      @Override
      public void attempt() {
        ServicesLocator.getServiceNavigation()
            .getApp(null, permalink, ContentsTypes.CalendarEventOccurrence.name(), this);
      }

      @Override
      public void onSuccess(RestMethod method, ApplicationInstanceDTO app) {
        super.onSuccess(method, app);
        loadOccurrence(app);
      }
    }.attempt();
  }

  private void loadOccurrence(ApplicationInstanceDTO app) {
    new RestMethodCallbackOnlineOnly<List<CalendarDTO>>() {
      @Override
      public void attempt() {
        ServicesLocator.getServiceAlmanach().getCalendars(app.getId(), this);
      }

      @Override
      public void onSuccess(RestMethod method, List<CalendarDTO> appCalendars) {
        super.onSuccess(method, appCalendars);
        ServicesLocator.getServiceAlmanach().getOccurrence(app.getExtraId(),
            new RestMethodCallbackOnlineOnly<CalendarEventDTO>() {
              @Override
              public void onSuccess(RestMethod method, CalendarEventDTO occurrence) {
                super.onSuccess(method, occurrence);
                for (CalendarDTO calendar : appCalendars) {
                  if (calendar.getId().equals(occurrence.getCalendarId())) {
                    setApplicationInstance(app);
                    calendars = appCalendars;
                    EventPage page = new EventPage();
                    page.setData(app, occurrence, calendar);
                    page.show();
                    break;
                  }
                }
              }
            });
      }
    }.attempt();
  }

  @Override
  public void loadCalendarEvents(final CalendarLoadEvent event) {
    loadCalendarEvents(event, items ->
        EventBus.getInstance().fireEvent(new CalendarLoadedEvent(getApplicationInstance(), items)));
  }

  private void loadCalendarEvents(CalendarLoadEvent event, Consumer<List<CalendarEventDTO>> loaded) {
    getAppEvents().clear();

    RestMethodCallbackOnlineOnly action = new RestMethodCallbackOnlineOnly<List<CalendarEventDTO>>() {

      private int retainUntil = 1;
      private int callNumber = 0;
      private String currentAppId;
      private List<CalendarEventDTO> allEvents = new ArrayList<>();

      @Override
      public void attempt() {
        super.attempt();
        // Date format sample : 2019-03-24T23:00:00.000Z
        String startDateOfWindowTime;
        String endDateOfWindowTime;

        Date start = new Date();
        if (event.getRange().equals(TimeRange.weeks)) {
          DateTimeFormat formatter = DateTimeFormat.getFormat("EEE");
          String day = formatter.format(start);
          while (!day.equalsIgnoreCase("mon")) {
            CalendarUtil.addDaysToDate(start, -1);
            day = formatter.format(start);
          }
        } else if (event.getRange().equals(TimeRange.months)) {
          CalendarUtil.setToFirstDayOfMonth(start);
        }
        DateTimeFormat dtf = DateTimeFormat.getFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");
        startDateOfWindowTime = dtf.format(start);

        Date end = new Date();
        if (event.getRange().equals(TimeRange.weeks)) {
          CalendarUtil.addDaysToDate(end, 7*4+1); // for include last day
        } else if (event.getRange().equals(TimeRange.months)) {
          CalendarUtil.addMonthsToDate(end,12);
          CalendarUtil.addDaysToDate(end,1); // for include last day
        }
        endDateOfWindowTime = dtf.format(end);
        if (event.getCalendar() != null) {
          currentAppId = getCalendarInstanceId(event.getCalendar());
          if (getApplicationInstance().getType().equals(Apps.userCalendar.name())) {
            ServicesLocator.getServiceUserCalendar().getOccurrences(currentAppId, event.getCalendar().getId(), startDateOfWindowTime,
                            endDateOfWindowTime, SpMobil.getUser().getZone(), this);
          } else {
            ServicesLocator.getServiceAlmanach()
                .getOccurrences(currentAppId, event.getCalendar().getId(), startDateOfWindowTime,
                    endDateOfWindowTime, SpMobil.getUser().getZone(), this);
          }
        } else {
          //request all calendars on instance
          retainUntil = calendars.size();
          for (CalendarDTO cal : calendars) {
            currentAppId = getCalendarInstanceId(cal);
            if (getApplicationInstance().getType().equals(Apps.userCalendar.name())) {
              ServicesLocator.getServiceUserCalendar()
                  .getOccurrences(currentAppId, cal.getId(), startDateOfWindowTime,
                      endDateOfWindowTime, SpMobil.getUser().getZone(), this);
            } else {
              ServicesLocator.getServiceAlmanach()
                  .getOccurrences(currentAppId, cal.getId(), startDateOfWindowTime,
                      endDateOfWindowTime, SpMobil.getUser().getZone(), this);
            }
          }
          if (calendars.isEmpty()) {
            Notification.activityStop();
            loaded.accept(allEvents);
          }
        }
      }

      @Override
      public void onSuccess(final RestMethod method, final List<CalendarEventDTO> events) {
        super.onSuccess(method, events);

        allEvents.addAll(events);
        getAppEvents().addAll(events);
        callNumber++;
        if (callNumber == retainUntil) {
          loaded.accept(allEvents);
        }
      }
    };
    action.attempt();

  }

  private String getCalendarInstanceId(CalendarDTO cal) {
    String appId = cal.getUri();
    if (getApplicationInstance().getType().equals(Apps.userCalendar.name())) {
      appId = appId.replace("/silverpeas/services/usercalendar/", "");
      appId = appId.substring(0, appId.indexOf("/"));
    } else {
      appId = appId.replace("/silverpeas/services/almanach/", "");
      appId = appId.substring(0, appId.indexOf("/"));
    }
    return appId;
  }

  private String getCalendarInstanceId(String calendarId) {
    for (CalendarDTO cal : calendars) {
      if (cal.getId().equals(calendarId)) {
        return getCalendarInstanceId(cal);
      }
    }
    return null;
  }

  @Override
  public void loadReminders(final RemindersLoadEvent event) {
    String currentAppId = getCalendarInstanceId(event.getEvent().getCalendarId());

    RestMethodCallbackOnlineOnly action = new RestMethodCallbackOnlineOnly<List<ReminderDTO>>() {
      @Override
      public void attempt() {
        super.attempt();
        ServicesLocator.getServiceReminder()
            .getReminders(currentAppId, EVENT_REMINDER_TYPE, event.getEvent().getEventId(), this);
      }

      @Override
      public void onSuccess(final RestMethod method, final List<ReminderDTO> reminders) {
        super.onSuccess(method, reminders);
        RestMethodCallbackOnlineOnly action2 = new RestMethodCallbackOnlineOnly<List<String>>() {
          @Override
          public void attempt() {
            super.attempt();
            ServicesLocator.getServiceReminder().getPossibleDurations(currentAppId,
                EVENT_REMINDER_TYPE, event.getEvent().getEventId(), "NEXT_START_DATE_TIME", this);
          }

          @Override
          public void onSuccess(final RestMethod method, final List<String> durations) {
            super.onSuccess(method, durations);
            EventBus.getInstance().fireEvent(new RemindersLoadedEvent(reminders, durations));
          }
        };
        action2.attempt();
      }
    };
    action.attempt();
  }

  @Override
  public void updateReminder(final ReminderUpdateEvent event) {
    String currentAppId = getCalendarInstanceId(event.getEvent().getCalendarId());
    RestMethodCallbackOnlineOnly action = new RestMethodCallbackOnlineOnly<ReminderDTO>() {
      @Override
      public void attempt() {
        super.attempt();
        ServicesLocator.getServiceReminder().updateReminder(currentAppId, EVENT_REMINDER_TYPE,
            event.getEvent().getEventId(), event.getReminder().getId(), event.getReminder(), this);
      }

      @Override
      public void onSuccess(final RestMethod method, final ReminderDTO result) {
        super.onSuccess(method, result);
      }
    };
    action.attempt();
  }

  @Override
  public void createReminder(final ReminderCreateEvent event) {
    String currentAppId = getCalendarInstanceId(event.getEvent().getCalendarId());
    RestMethodCallbackOnlineOnly action = new RestMethodCallbackOnlineOnly<ReminderDTO>() {
      @Override
      public void attempt() {
        super.attempt();
        ServicesLocator.getServiceReminder().createReminder(currentAppId, EVENT_REMINDER_TYPE,
            event.getEvent().getEventId(), event.getReminder(), this);
      }

      @Override
      public void onSuccess(final RestMethod method, final ReminderDTO result) {
        super.onSuccess(method, result);
        EventBus.getInstance().fireEvent(new ReminderAddedEvent(result));
      }
    };
    action.attempt();
  }

  @Override
  public void deleteReminder(final ReminderDeleteEvent event) {
    String currentAppId = getCalendarInstanceId(event.getEvent().getCalendarId());
    RestMethodCallbackOnlineOnly action = new RestMethodCallbackOnlineOnly<Void>() {
      @Override
      public void attempt() {
        super.attempt();
        ServicesLocator.getServiceReminder().deleteReminder(currentAppId, EVENT_REMINDER_TYPE,
            event.getEvent().getEventId(), event.getReminder().getId(), this);
      }

      @Override
      public void onSuccess(final RestMethod method, final Void result) {
        super.onSuccess(method, result);
        EventBus.getInstance().fireEvent(new ReminderDeletedEvent());
      }
    };
    action.attempt();
  }

  @Override
  public void loadAttachments(final AttachmentsLoadEvent event) {
    String currentAppId = getCalendarInstanceId(event.getEvent().getCalendarId());

    RestMethodCallbackOnlineOnly action = new RestMethodCallbackOnlineOnly<List<SimpleDocumentDTO>>() {
      @Override
      public void attempt() {
        super.attempt();
        ServicesLocator.getRestServiceDocuments().getDocumentsByType(currentAppId, event.getEvent().getEventId(),
            DocumentType.attachment.name(), SpMobil.getUser().getLanguage(), this);
      }

      @Override
      public void onSuccess(final RestMethod method, final List<SimpleDocumentDTO> attachments) {
        super.onSuccess(method, attachments);
        EventBus.getInstance().fireEvent(new AttachmentsLoadedEvent(attachments));
      }
    };
    action.attempt();
  }

  @Override
  public void participation(final ParticipationEvent event) {

    String currentAppId = getCalendarInstanceId(event.getEvent().getCalendarId());
    RestMethodCallbackOnlineOnly action = new RestMethodCallbackOnlineOnly<CalendarEventDTO>() {
      @Override
      public void onSuccess(final RestMethod method, final CalendarEventDTO dto) {
        super.onSuccess(method, dto);
        EventBus.getInstance().fireEvent(new ParticipationUpdatedEvent(event.getStatus()));
      }

      @Override
      public void attempt() {
        super.attempt();
        CalendarEventAttendeeDTO attendee = getUserAttendee(event.getEvent().getAttendees());
        attendee.setParticipationStatus(event.getStatus());
        ServicesLocator.getServiceAlmanach().updateParticipation(currentAppId, event.getEvent().getCalendarId(), event.getEvent().getEventId(), event.getEvent().getOccurrenceId(), attendee.getId(), SpMobil.getUser().getZone(), attendee, this);
      }
    };
    action.attempt();
  }

  @Override
  public void createEvent(EventCreateEvent event) {
    RestMethodCallbackOnlineOnly action = new RestMethodCallbackOnlineOnly<CalendarEventDTO>() {
      @Override
      public void attempt() {
        super.attempt();
        ServicesLocator.getServiceAlmanach().createEvent(getApplicationInstance().getId(), event.getEvent().getCalendar().getId(), event.getEvent(), this);
      }

      @Override
      public void onSuccess(RestMethod method, CalendarEventDTO event) {
        super.onSuccess(method, event);
        EventBus.getInstance().fireEvent(new EventSavedEvent());
      }
    };
    action.attempt();
  }

  private CalendarEventAttendeeDTO getUserAttendee(final List<CalendarEventAttendeeDTO> attendees) {
    CalendarEventAttendeeDTO attendee = null;
    for (CalendarEventAttendeeDTO attendeeDTO : attendees) {
      if (attendeeDTO.getId().equals(SpMobil.getUser().getId())) {
        attendee = attendeeDTO;
        break;
      }
    }
    return attendee;
  }

  public void loadUsersAndGroups(AgendaPage page) {

    RestMethodCallbackOnlineOnly action = new RestMethodCallbackOnlineOnly<List<BaseDTO>>() {
      @Override
      public void attempt() {
        super.attempt();
        String appId = getApplicationInstance().getId();
        if (getApplicationInstance().getPersonnal()) appId = null;
        ServicesLocator.getServiceNotifications()
                .getAllowedUsersAndGroups(appId, null, this);
      }

      @Override
      public void onSuccess(final RestMethod method, final List<BaseDTO> baseDTOS) {
        super.onSuccess(method, baseDTOS);
        List<BaseDTO> users = new ArrayList<>();
        for (BaseDTO dto : baseDTOS) {
          if (dto instanceof UserDTO) {
            users.add(dto);
          }
        }
        page.setAllowedUsersAndGroups(users);
      }
    };
    action.attempt();
  }

}

