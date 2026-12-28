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
import com.google.gwt.dom.client.*;
import com.google.gwt.event.dom.client.ChangeEvent;
import com.google.gwt.event.dom.client.ClickEvent;
import com.google.gwt.i18n.client.DateTimeFormat;
import com.google.gwt.regexp.shared.MatchResult;
import com.google.gwt.regexp.shared.RegExp;
import com.google.gwt.uibinder.client.UiBinder;
import com.google.gwt.uibinder.client.UiField;
import com.google.gwt.uibinder.client.UiHandler;
import com.google.gwt.user.client.ui.*;
import com.google.gwt.user.datepicker.client.CalendarUtil;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.agenda.events.app.*;
import org.silverpeas.mobile.client.apps.agenda.events.pages.*;
import org.silverpeas.mobile.client.apps.agenda.pages.widgets.*;
import org.silverpeas.mobile.client.apps.agenda.resources.AgendaMessages;
import org.silverpeas.mobile.client.apps.notifications.pages.widgets.NotifyButton;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.common.PublicationContentHelper;
import org.silverpeas.mobile.client.components.UnorderedList;
import org.silverpeas.mobile.client.components.attachments.Attachment;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.client.resources.ApplicationResources;
import org.silverpeas.mobile.shared.dto.almanach.*;
import org.silverpeas.mobile.shared.dto.documents.SimpleDocumentDTO;
import org.silverpeas.mobile.shared.dto.navigation.ApplicationInstanceDTO;
import org.silverpeas.mobile.shared.dto.notifications.NotificationDTO;
import org.silverpeas.mobile.shared.dto.reminder.ReminderDTO;

import java.util.Date;
import java.util.Iterator;

/**
 * @author svu
 */
public class EventPage  extends PageContent implements EventPagesEventHandler {
  private static EventPageUiBinder uiBinder = GWT.create(EventPageUiBinder.class);
  private ApplicationResources resources = GWT.create(ApplicationResources.class);

  @UiField(provided = true) protected AgendaMessages msg = null;

  @UiField
  HTMLPanel container;

  @UiField
  HeadingElement header;
  @UiField DivElement summary, placeRow, descriptionBlock;
  @UiField SpanElement calendarName;
  @UiField HTMLPanel response;
  @UiField RadioButton accept, maybe, decline;
  @UiField
  ParagraphElement description;

  @UiField
  SpanElement repeat, duration, frequency;

  @UiField
  DivElement reminder, location, dateEvent, reccurence, linkContainer;
  @UiField
  Anchor delete, link, content;
  @UiField
  ListBox reminderDurations;

  @UiField
  UnorderedList attachments, attendees;

  @UiField
  InlineHTML iconParticipants;
  private CalendarEventDTO event;
  private CalendarDTO calendar;
  private ReminderDTO reminderDTO;
  private ApplicationInstanceDTO instance;

  private final AgendaFormats formats;

  private NotifyButton notification = new NotifyButton();
  private AddReminderButton addReminder = new AddReminderButton();

  interface EventPageUiBinder extends UiBinder<Widget, EventPage> {
  }

  public EventPage() {
    msg = GWT.create(AgendaMessages.class);
    formats = new AgendaFormats(msg);
    setPageTitle(msg.titleEvent());
    initWidget(uiBinder.createAndBindUi(this));
    container.getElement().setId("event");
    dateEvent.setId("date-event");
    attachments.setId("attachments");
    iconParticipants.setHTML(resources.peoples().getText());
    EventBus.getInstance().addHandler(AbstractEventPagesEvent.TYPE, this);
  }

  void setCalendarColor(String color) {
    summary.getStyle().setBorderColor(color);
  }

  public void setData(ApplicationInstanceDTO instance, CalendarEventDTO event, CalendarDTO calendar) {
    EventBus.getInstance().fireEvent(new RemindersLoadEvent(event));
    EventBus.getInstance().fireEvent(new AttachmentsLoadEvent(event));
    this.event = event;
    this.calendar = calendar;
    this.instance = instance;

    calendarName.setInnerText(calendar.getTitle());

    if (event.getDescription() == null || event.getDescription().isEmpty()) {
      descriptionBlock.getStyle().setDisplay(Style.Display.NONE);
    }
    header.setInnerText(event.getTitle());
    description.setInnerText(event.getDescription());

    // location
    if (event.getLocation() == null || event.getLocation().isEmpty()) {
      placeRow.getStyle().setDisplay(Style.Display.NONE);
    } else {
      location.getStyle().setDisplay(Style.Display.BLOCK);
      location.setInnerText(event.getLocation());
    }

    DateTimeFormat parser = event.isOnAllDay() ? AgendaFormats.DATE : AgendaFormats.TIMESTAMP;
    Date start = parser.parse(event.getStartDate());
    Date end = parser.parse(event.getEndDate());
    if (event.isOnAllDay()) CalendarUtil.addDaysToDate(end, -1);
    dateEvent.setInnerText(formats.range(event.isOnAllDay(), start, end));

    // link
    for (CalendarEventAttributeDTO attr : event.getAttributes()) {
      if (attr.getName().equalsIgnoreCase("externalUrl")) {
        link.setHref(attr.getValue());
        link.setText(attr.getValue());
        linkContainer.getStyle().setDisplay(Style.Display.BLOCK);
        break;
      }
    }

    if (event.getRecurrence() == null) {
      reccurence.getStyle().setDisplay(Style.Display.NONE);
    } else {
      reccurence.getStyle().setDisplay(Style.Display.BLOCK);
      String frequencyLabel = "";

      if (event.getRecurrence().getFrequency().getTimeUnit().name().equalsIgnoreCase("DAY")) {
        frequencyLabel = msg.DAY();
      } else if (event.getRecurrence().getFrequency().getTimeUnit().name().equalsIgnoreCase("WEEK")) {
        frequencyLabel = msg.WEEK();
      } else if (event.getRecurrence().getFrequency().getTimeUnit().name().equalsIgnoreCase("MONTH")) {
        frequencyLabel = msg.MONTH();
      } else if (event.getRecurrence().getFrequency().getTimeUnit().name().equalsIgnoreCase("YEAR")) {
        frequencyLabel = msg.YEAR();
      }
      frequency.setInnerText(frequencyLabel);

      duration.setInnerText(""+event.getRecurrence().getFrequency().getInterval());
      if (event.getRecurrence().getEndDate() == null) {
        if (event.getRecurrence().getCount() == 0) {
          repeat.setInnerText(msg.NEVER());
        } else {
          repeat.setInnerText("" + event.getRecurrence().getCount());
        }
      } else {
        Date until = AgendaFormats.DATE.parse(event.getRecurrence().getEndDate());
        repeat.setInnerText(formats.date.format(until));
      }
    }

    if (event.getAttendees().isEmpty()) {
      attendees.getElement().getParentElement().getStyle().setDisplay(Style.Display.NONE);
    }
    for (CalendarEventAttendeeDTO attendee : event.getAttendees()) {
      if (attendee.getId().equals(SpMobil.getUser().getId())) {
        response.setVisible(true);
        updateAnswer(attendee.getParticipationStatus());
        accept.addClickHandler(e -> answer(ParticipationStatusDTO.ACCEPTED));
        maybe.addClickHandler(e -> answer(ParticipationStatusDTO.TENTATIVE));
        decline.addClickHandler(e -> answer(ParticipationStatusDTO.DECLINED));
      }

      AttendeeItem item = new AttendeeItem();
      item.setData(attendee);
      attendees.add(item);
    }

    if (this.event.getContent() == null || this.event.getContent().isEmpty()) {
      content.getElement().getParentElement().getStyle().setDisplay(Style.Display.NONE);
    }

    // actions
    addActionMenu(addReminder);
    notification.init(instance.getId(), event.getEventId(), NotificationDTO.TYPE_EVENT, event.getTitle(), getPageTitle());
    addActionMenu(notification);
  }

  @Override
  public void onRemindersLoaded(final RemindersLoadedEvent event) {
    reminderDurations.clear();
    for (String duration : event.getDurations()) {
      reminderDurations.addItem(formatDuration(duration), duration);
    }
    if (event.getDurations().isEmpty()) {
      removeActionMenu(addReminder);
      reminder.getStyle().setDisplay(Style.Display.NONE);
    } else if (!event.getReminders().isEmpty()) {
      reminderDTO = event.getReminders().get(0);
      selectDuration(reminderDTO.getDuration() + reminderDTO.getTimeUnit().name());
      reminder.getStyle().clearDisplay();
    } else {
      reminder.getStyle().setDisplay(Style.Display.NONE);
      addReminder.setVisible(true);
    }
  }

  private void selectDuration(String duration) {
    for (int i = 0; i < reminderDurations.getItemCount(); i++) {
      if (duration.equals(reminderDurations.getValue(i))) {
        reminderDurations.setSelectedIndex(i);
        return;
      }
    }
    // Core can exclude the preferred delay when the event is about to start.
    reminderDurations.setSelectedIndex(0);
  }

  private String formatDuration(String duration) {
    String[] parts = decodeDuration(duration);
    String amount = parts[0];
    if ("0".equals(amount)) return msg.ATTIME();
    boolean single = "1".equals(amount);
    switch (TimeUnitDTO.valueOf(parts[1])) {
      case MILLISECOND: return msg.beforeMilliseconds(amount);
      case SECOND: return msg.beforeSeconds(amount);
      case MINUTE: return msg.beforeMinutes(amount);
      case HOUR: return msg.beforeHours(amount);
      case DAY: return single ? msg.beforeDay() : msg.beforeDays(amount);
      case WEEK: return single ? msg.beforeWeek() : msg.beforeWeeks(amount);
      case MONTH: return single ? msg.beforeMonth() : msg.beforeMonths(amount);
      case YEAR: return single ? msg.beforeYear() : msg.beforeYears(amount);
      default: throw new IllegalArgumentException(duration);
    }
  }

  @Override
  public void onRemindersDeleted(final ReminderDeletedEvent event) {
    this.reminderDTO = null;
    reminder.getStyle().setDisplay(Style.Display.NONE);
    delete.setVisible(false);
    reminderDurations.setSelectedIndex(0);
    addReminder.setVisible(true);
  }

  @Override
  public void onAttachmentLoaded(final AttachmentsLoadedEvent event) {
    for (SimpleDocumentDTO attachment : event.getAttachments()) {
      Attachment item = new Attachment();
      item.setAttachment(attachment);
      attachments.add(item);
    }
  }

  @Override
  public void onRemindersAdding(final RemindersAddingEvent remindersAddingEvent) {
    if (this.isVisible() && reminderDurations.getItemCount() > 0) {
      reminder.getStyle().clearDisplay();

      selectDuration(ResourcesManager.getParam("calendar.default.reminder"));
      String[] d = decodeDuration(reminderDurations.getSelectedValue());

      ReminderDTO dto = new ReminderDTO();
      dto.setDuration(Integer.parseInt(d[0]));
      dto.setTimeUnit(TimeUnitDTO.valueOf(d[1]));
      dto.setProcessName("CalendarEventUserNotification");

      dto.setCanBeDeleted(true);
      dto.setCanBeModified(true);
      dto.setcProperty("NEXT_START_DATE_TIME");
      dto.setcId(instance.getId() + ":CalendarEvent:" + this.event.getEventId());

      this.reminderDTO = dto;
      EventBus.getInstance().fireEvent(new ReminderCreateEvent(this.event, this.reminderDTO));
      addReminder.setVisible(false);
      delete.setVisible(true);
    }
  }

  @Override
  public void onReminderAdded(final ReminderAddedEvent event) {
    this.reminderDTO = event.getReminder();
  }

  @Override
  public void onParticipationUpdated(final ParticipationUpdatedEvent event) {
    updateAnswer(event.getStatus());
    // update status
    Iterator<Widget> it = attendees.iterator();
    while (it.hasNext()) {
      Widget w = it.next();
      if (w instanceof AttendeeItem) {
          CalendarEventAttendeeDTO data = ((AttendeeItem)w).getData();
        if (data.getId().equals(SpMobil.getUser().getId())) {
          data.setParticipationStatus(event.getStatus());
          ((AttendeeItem)w).setData(data);
        }
      }
    }
  }

  private void updateAnswer(ParticipationStatusDTO status) {
    accept.setValue(status == ParticipationStatusDTO.ACCEPTED);
    maybe.setValue(status == ParticipationStatusDTO.TENTATIVE);
    decline.setValue(status == ParticipationStatusDTO.DECLINED);
  }

  private void answer(ParticipationStatusDTO status) {
    for (CalendarEventAttendeeDTO attendee : event.getAttendees()) {
      if (attendee.getId().equals(SpMobil.getUser().getId())) {
        updateAnswer(attendee.getParticipationStatus());
        if (attendee.getParticipationStatus() != status) {
          EventBus.getInstance().fireEvent(new ParticipationEvent(status, event));
        }
        break;
      }
    }
  }

  @UiHandler("content")
  protected void showContent(ClickEvent event) {
    //TODO : use content return by rest service
    showContent(this.event.getEventId(), this.instance.getId(), this.event.getTitle());
  }

  @UiHandler("delete")
  protected void deleteReminder(ClickEvent event) {
    EventBus.getInstance().fireEvent(new ReminderDeleteEvent(this.event, this.reminderDTO));
  }

  @UiHandler("reminderDurations")
  protected  void changeReminderDuration(ChangeEvent event) {
    String[] d = decodeDuration(reminderDurations.getSelectedValue());
    this.reminderDTO.setDuration(Integer.parseInt(d[0]));
    this.reminderDTO.setTimeUnit(TimeUnitDTO.valueOf(d[1]));
    EventBus.getInstance().fireEvent(new ReminderUpdateEvent(this.event, this.reminderDTO));
  }

  private String[] decodeDuration(String duration) {
    String[] result = new String[2];
    RegExp regExp = RegExp.compile("(\\d+)(.*)$");
    MatchResult r = regExp.exec(duration);
    result[0] = r.getGroup(1);
    result[1] = r.getGroup(2);
    return result;
  }

  public static void showContent(String eventId, String appId, String title) {
    PublicationContentHelper.showContent(eventId, appId, title);
  }

  @Override
  public void stop() {
    EventBus.getInstance().removeHandler(AbstractEventPagesEvent.TYPE, this);
    super.stop();
  }

}