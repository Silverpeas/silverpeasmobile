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
import org.silverpeas.mobile.client.SpMobil;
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
import org.silverpeas.mobile.shared.services.rest.ServiceAlmanach;

import java.util.ArrayList;
import java.util.List;

public class AgendaApp extends App implements AgendaAppEventHandler, NavigationEventHandler {

  class ShowContent implements AgendaPagesEventHandler {

    private String contributionId;

    public ShowContent(String contributionId) {
      EventBus.getInstance().addHandler(AbstractAgendaPagesEvent.TYPE, this);
      this.contributionId = contributionId;
    }

    @Override
    public void onCalendarEventsLoaded(final CalendarLoadedEvent event) {
      EventBus.getInstance().removeHandler(AbstractAgendaPagesEvent.TYPE, this);
      for (CalendarEventDTO ev : getAppEvents()) {
        if (ev.getEventId().endsWith(contributionId)) {
          CalendarDTO cal = null;
          for (CalendarDTO ca : calendars) {
            if (ca.getId().equals(ev.getCalendarId())) {
              cal = ca;
              break;
            }
          }
          EventPage page = new EventPage();
          page.setData(getApplicationInstance(), ev, cal);
          page.show();
          break;
        }
      }
    }
  }

  private int requestId;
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
    if (event.getInstance().getType().equals(Apps.almanach.name()) || event.getInstance().getType().equals(Apps.userCalendar.name())) {
      setApplicationInstance(event.getInstance());

      AgendaPage page = new AgendaPage();
      page.setApplicationRoot(true);
      if (!event.getInstance().getPersonnal()) page.setPageTitle(event.getInstance().getLabel());
      loadUsersAndGroups(page);

      RestMethodCallbackOnlineOnly action = new RestMethodCallbackOnlineOnly<List<CalendarDTO>>() {
        @Override
        public void attempt() {
          super.attempt();
          calendarService().getCalendars(getApplicationInstance().getId(), this);
        }

        @Override
        public void onSuccess(final RestMethod method, final List<CalendarDTO> calendars) {
          super.onSuccess(method, calendars);
          AgendaApp.this.calendars = calendars;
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
          setApplicationInstance(app);
          NavigationAppInstanceChangedEvent e1 = new NavigationAppInstanceChangedEvent(getApplicationInstance());
          appInstanceChanged(e1);
          ShowContent sc = new ShowContent(getApplicationInstance().getExtraId());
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
    final int request = ++requestId;
    final ApplicationInstanceDTO instance = getApplicationInstance();
    getAppEvents().clear();
    if (calendars.isEmpty()) {
      EventBus.getInstance().fireEvent(new CalendarLoadedEvent(instance, appEvents));
      return;
    }
    RestMethodCallbackOnlineOnly<List<CalendarEventDTO>> action =
        new RestMethodCallbackOnlineOnly<List<CalendarEventDTO>>() {
      private final List<CalendarEventDTO> allEvents = new ArrayList<>();
      private final int retainUntil = calendars.size();
      private int callNumber;

      @Override
      public void attempt() {
        super.attempt();
        // Core uses the local date of each bound. Keep the displayed dates across UTC offsets.
        DateTimeFormat format = DateTimeFormat.getFormat("yyyy-MM-dd'T'00:00:00.000'Z'");
        String start = format.format(event.getStart());
        String end = format.format(event.getEnd());
        for (CalendarDTO cal : calendars) {
          String id = getCalendarInstanceId(cal);
          calendarService().getOccurrences(id, cal.getId(), start, end,
              SpMobil.getUser().getZone(), this);
        }
      }

      @Override
      public void onSuccess(final RestMethod method, final List<CalendarEventDTO> events) {
        super.onSuccess(method, events);
        if (request != requestId || instance != getApplicationInstance()) return;
        allEvents.addAll(events);
        getAppEvents().addAll(events);
        callNumber++;
        if (callNumber == retainUntil) {
          EventBus.getInstance().fireEvent(new CalendarLoadedEvent(getApplicationInstance(), allEvents));
        }
      }
    };
    action.attempt();

  }

  private ServiceAlmanach calendarService() {
    return getApplicationInstance().getPersonnal() ? ServicesLocator.getServiceUserCalendar()
        : ServicesLocator.getServiceAlmanach();
  }

  private String getCalendarInstanceId(CalendarDTO cal) {
    return cal.getComponentInstanceId(getApplicationInstance().getId());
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
        CalendarEventAttendeeDTO answer = new CalendarEventAttendeeDTO();
        answer.setId(attendee.getId());
        answer.setFullName(attendee.getFullName());
        answer.setPresenceStatus(attendee.getPresenceStatus());
        answer.setParticipationStatus(event.getStatus());
        calendarService().updateParticipation(currentAppId, event.getEvent().getCalendarId(), event.getEvent().getEventId(), event.getEvent().getOccurrenceId(), attendee.getId(), SpMobil.getUser().getZone(), answer, this);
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
        String id = event.getEvent().getCalendar().getId();
        calendarService().createEvent(getCalendarInstanceId(id), id, event.getEvent(), this);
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

